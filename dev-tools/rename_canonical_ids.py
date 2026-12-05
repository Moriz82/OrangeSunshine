#!/usr/bin/env python3
"""One-time converter: renames the 1.20.1 (R) ids to the canonical 1.16.5 ids of feature spec
section 14 in ``common/src/main/resources``.

Run it from any directory with ``python3 -I dev-tools/rename_canonical_ids.py``. It is
idempotent: a second run changes nothing. It prints every file that it renames, deletes or
rewrites.

What it does:

1. Rewrites id references in every JSON file:

   * Assets: ``orangesunshine:item/<old>`` model and texture references use the item table
     (with the ``<old>_using`` variants), ``orangesunshine:block/<old>`` references use the
     block table, and plain ``orangesunshine:<old>`` strings use the item table.
   * Lang files: ``item.orangesunshine.<old>`` and ``block.orangesunshine.<old>`` keys (and
     keys that continue with ``.``) use the item and block tables. The values stay.
   * Data: block tags and the ``block``, ``blocks`` and ``Name`` fields (loot table
     conditions, configured features) use the block table. Other strings use the item table,
     except ``parent`` (an advancement id), ``type`` and ``fluid``. Tag references (``#...``)
     stay.

2. Renames files: item definitions, item models and item textures by the item table,
   blockstates, block models, block textures and block loot tables by the block table, and the
   recipe files that feature spec section 9.2 renames (``RECIPES``). Other recipe ids stay,
   also when they are named after an old item id (``joint``, ``ergot``,
   ``drying_table/coca_leaves``, ...), because section 9.2 keeps them. When the canonical file
   already exists, the R copy is deleted if it is a texture (the canonical texture is reused)
   or if it is JSON with the same content after step 1. Different JSON content stops the
   script.

Item ids ``ayahuasca_block``, ``peyote`` and ``tobacco`` stay: only their blocks get new ids.
Advancement file names stay, so advancement ids and player progress do not change.
The tables are the R rows of ``moriz.orangesunshine.registry.PSAliases``. Removed content
(psych gear, molotov cocktail, iron drying table) is not handled here.
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "common/src/main/resources"
MOD = "orangesunshine"
ASSETS = RESOURCES / "assets" / MOD
DATA = RESOURCES / "data"

ITEMS = {
    "cannabis_buds": "weed_bud",
    "cannabis_leaf": "weed_leaf",
    "cannabis_seeds": "weed_seeds",
    "dried_cannabis_buds": "dried_weed_bud",
    "dried_cannabis_leaf": "dried_weed_leaf",
    "joint": "weed_joint",
    "coca_leaves": "coca_leaf",
    "lsd25": "lsd_bottle",
    "ald52": "orangesunshine_bottle",
    "ergot": "ergorot_infected_wheat",
    "red_magic_mushrooms": "red_shrooms",
    "brown_magic_mushrooms": "brown_shrooms",
}
BLOCKS = {
    "cannabis": "weed",
    "tobacco": "tobacco_plant",
    "peyote": "peyote_plant",
    "ayahuasca_block": "ayahuasca",
}
# Recipe ids (paths under data/orangesunshine/recipe) that feature spec section 9.2 renames.
RECIPES = {
    "drying_table/brown_magic_mushrooms": "drying_table/brown_shrooms",
    "drying_table/red_magic_mushrooms": "drying_table/red_shrooms",
}
# Item model and texture names: the item ids and the "using" model of the joint.
ITEM_ASSETS = {**ITEMS, **{f"{old}_using": f"{new}_using" for old, new in ITEMS.items()}}

BLOCK_KEYS = {"block", "blocks", "Name"}
SKIPPED_DATA_KEYS = {"parent", "type", "fluid"}
TEXTURE_SUFFIXES = (".png", ".png.mcmeta")

changed = []


def report(message):
    changed.append(message)
    print(message)


def rename_id(value, table):
    """Returns the renamed ``orangesunshine:<id>`` string, or the value if it is not in the table."""
    prefix = MOD + ":"
    if value.startswith(prefix) and value[len(prefix):] in table:
        return prefix + table[value[len(prefix):]]
    return value


def rename_asset_ref(value):
    for folder, table in (("item/", ITEM_ASSETS), ("block/", BLOCKS)):
        prefix = f"{MOD}:{folder}"
        if value.startswith(prefix) and value[len(prefix):] in table:
            return prefix + table[value[len(prefix):]]
    return rename_id(value, ITEMS)


def rename_lang_key(key):
    for kind, table in (("item", ITEMS), ("block", BLOCKS)):
        prefix = f"{kind}.{MOD}."
        if key.startswith(prefix):
            rest = key[len(prefix):]
            name, dot, tail = rest.partition(".")
            if name in table:
                return prefix + table[name] + dot + tail
    return key


def rewrite_strings(text, rename_value, rename_key=None):
    """Rewrites the JSON string tokens of ``text`` and keeps all other characters.

    ``rename_value(value, key)`` gets each string value with the name of the object field that
    holds it (an array value gets the field that holds the array). ``rename_key(key)`` gets
    each object key.
    """
    out = []
    stack = []  # [kind, current key] per open object or array
    expect_key = False
    i = 0
    while i < len(text):
        c = text[i]
        if c == '"':
            j = i + 1
            while text[j] != '"':
                j += 2 if text[j] == "\\" else 1
            raw = text[i:j + 1]
            value = json.loads(raw)
            if expect_key and stack and stack[-1][0] == "{":
                stack[-1][1] = value
                new = rename_key(value) if rename_key else value
            else:
                key = stack[-1][1] if stack else None
                new = rename_value(value, key)
            out.append(raw if new == value else json.dumps(new, ensure_ascii=False))
            i = j + 1
            continue
        if c == "{":
            stack.append(["{", None])
            expect_key = True
        elif c == "[":
            stack.append(["[", stack[-1][1] if stack else None])
        elif c in "}]":
            stack.pop()
        elif c == ",":
            expect_key = bool(stack) and stack[-1][0] == "{"
        elif c == ":":
            expect_key = False
        out.append(c)
        i += 1
    return "".join(out)


def data_renamer(path):
    relative = path.relative_to(DATA).as_posix()
    if "/tags/block/" in f"/{relative}":
        return lambda value, key: value if value.startswith("#") else rename_id(value, BLOCKS)

    def rename(value, key):
        if value.startswith("#") or key in SKIPPED_DATA_KEYS:
            return value
        return rename_id(value, BLOCKS if key in BLOCK_KEYS else ITEMS)

    return rename


def rewrite_json_files():
    for path in sorted(RESOURCES.rglob("*.json")):
        text = path.read_text(encoding="utf-8")
        if path.is_relative_to(DATA):
            new = rewrite_strings(text, data_renamer(path))
        elif path.parent.name == "lang":
            new = rewrite_strings(text, lambda value, key: value, rename_lang_key)
        elif path.is_relative_to(ASSETS):
            new = rewrite_strings(text, lambda value, key: rename_asset_ref(value))
        else:
            continue
        if new != text:
            path.write_text(new, encoding="utf-8")
            report(f"rewrote {path.relative_to(ROOT)}")


def move(source, target):
    if not source.exists():
        return
    if target.exists():
        if source.name.endswith(TEXTURE_SUFFIXES):
            source.unlink()
            report(f"deleted {source.relative_to(ROOT)} (reusing {target.relative_to(ROOT)})")
            return
        if json.loads(source.read_text(encoding="utf-8")) != json.loads(target.read_text(encoding="utf-8")):
            sys.exit(f"{source.relative_to(ROOT)} and {target.relative_to(ROOT)} differ; merge them by hand")
        source.unlink()
        report(f"deleted {source.relative_to(ROOT)} (same as {target.relative_to(ROOT)})")
        return
    source.rename(target)
    report(f"renamed {source.relative_to(ROOT)} -> {target.relative_to(ROOT)}")


def rename_files():
    for old, new in ITEMS.items():
        move(ASSETS / "items" / f"{old}.json", ASSETS / "items" / f"{new}.json")
    for old, new in ITEM_ASSETS.items():
        move(ASSETS / "models/item" / f"{old}.json", ASSETS / "models/item" / f"{new}.json")
        for suffix in TEXTURE_SUFFIXES:
            move(ASSETS / "textures/item" / f"{old}{suffix}", ASSETS / "textures/item" / f"{new}{suffix}")
    for old, new in BLOCKS.items():
        move(ASSETS / "blockstates" / f"{old}.json", ASSETS / "blockstates" / f"{new}.json")
        move(ASSETS / "models/block" / f"{old}.json", ASSETS / "models/block" / f"{new}.json")
        for suffix in TEXTURE_SUFFIXES:
            move(ASSETS / "textures/block" / f"{old}{suffix}", ASSETS / "textures/block" / f"{new}{suffix}")
        move(DATA / MOD / "loot_table/blocks" / f"{old}.json", DATA / MOD / "loot_table/blocks" / f"{new}.json")
    for old, new in RECIPES.items():
        move(DATA / MOD / "recipe" / f"{old}.json", DATA / MOD / "recipe" / f"{new}.json")


def main():
    rewrite_json_files()
    rename_files()
    print(f"{len(changed)} changes" if changed else "nothing to change")


if __name__ == "__main__":
    main()
