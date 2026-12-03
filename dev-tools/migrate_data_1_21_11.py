#!/usr/bin/env python3
"""One-time converter: moves the data pack to the Minecraft 1.21.11 layout and JSON format.

Run it from the repository root with ``python3 -I dev-tools/migrate_data_1_21_11.py``.
Run ``./gradlew :common:compileJava`` first: the script reads the vanilla recipe serializer and
advancement trigger names from the NeoForm sources jar in ``common/build/moddev/artifacts``.

What it does:

1. Renames the pre-1.21 plural folders (``recipes`` to ``recipe``, ``tags/items`` to
   ``tags/item``, ...) in every namespace of every ``*/src/main/resources/data`` folder.
2. Rewrites recipe JSON: ingredients become item id strings or ``#tag`` strings,
   ``result.item`` becomes ``result.id``, ``result.nbt`` becomes ``result.components``, and
   the custom recipe types get the fields that their own ``MapCodec`` reads.
3. Rewrites loot tables (``set_nbt`` to ``set_custom_data``, item predicates) and
   advancements (icons, backgrounds, item predicates) to the 1.21 field names.
4. Parks data that cannot load yet in ``docs/parked-recipes`` (recipes) and
   ``docs/parked-data`` (other data), with the original JSON: recipes whose type has no
   registered serializer, data that names an item that is not registered, advancements whose
   trigger is not registered (and their children), and template pool elements whose
   structure template does not exist.
5. Prints a summary of counts.

It only converts the format. It adds no recipe, drop or other content.
"""

import json
import re
import shutil
import sys
import zipfile
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = "orangesunshine"
DATA_ROOTS = [ROOT / module / "src/main/resources/data" for module in ("common", "fabric", "neoforge")]
DATA = ROOT / "common/src/main/resources/data"
JAVA_SOURCES = ROOT / "common/src/main/java"
VANILLA_SOURCES_GLOB = "common/build/moddev/artifacts/vanilla-*-sources.jar"
PARKED_RECIPES = ROOT / "docs/parked-recipes"
PARKED_DATA = ROOT / "docs/parked-data"

# Pre-1.21 folder name -> 1.21 folder name, relative to a namespace folder.
FOLDER_RENAMES = [
    ("recipes", "recipe"),
    ("loot_tables", "loot_table"),
    ("advancements", "advancement"),
    ("structures", "structure"),
    ("predicates", "predicate"),
    ("item_modifiers", "item_modifier"),
    ("functions", "function"),
    ("tags/items", "tags/item"),
    ("tags/blocks", "tags/block"),
    ("tags/fluids", "tags/fluid"),
    ("tags/entity_types", "tags/entity_type"),
    ("tags/game_events", "tags/game_event"),
    ("tags/functions", "tags/function"),
]

# Ids that the data names but the mod does not register yet (found in the GameTest server log as
# "Unknown registry key" and "missing following references"). Plan 3 restores them.
# Blocks registered without a block item have no item id (the ores, the shroom blocks).
UNREGISTERED_ITEMS = {
    "orangesunshine:peyote_seeds",
    "orangesunshine:brown_shrooms",
    "orangesunshine:red_shrooms",
    "orangesunshine:phosphorus_ore",
    "orangesunshine:pyrolusite",
    "orangesunshine:salt_deposit",
    "orangesunshine:sulfur_ore",
}
UNREGISTERED_BLOCKS = {
    "orangesunshine:ayahuasca",
    "orangesunshine:peyote_plant",
    "orangesunshine:tobacco_plant",
    "orangesunshine:weed",
}

# Vanilla ids that Mojang renamed after the data was written (1.21.9 renamed the chain).
VANILLA_RENAMES = {"minecraft:chain": "minecraft:iron_chain"}

# Recipes that parse but fail the 1.21 checks, with the reason. Plan 3 decides the fix.
RECIPES_THAT_CANNOT_LOAD = {
    "orangesunshine:bottle": "result count 8 is larger than the max stack size of orangesunshine:bottle (1)",
    "orangesunshine:molotov_cocktail":
        "result count 4 is larger than the max stack size of orangesunshine:molotov_cocktail (1)",
}

# Old item stack NBT keys -> 1.21 data components.
NBT_TO_COMPONENT = {"Damage": "minecraft:damage"}

# Recipe types whose "result" is a fluid (FluidIngredient or FluidModifyingResult).
FLUID_RESULT_TYPES = {"orangesunshine:fill_receptical", "orangesunshine:mashing", "orangesunshine:smelting_receptical"}

COUNTS = Counter()
PARKED = []  # (kind, path relative to the data folder, reason)


def main():
    rename_folders()
    serializers = registered_ids("RecipeSerializer", r"RecipeSerializer\.register\(|RECIPE_SERIALIZER")
    triggers = registered_ids("CriteriaTriggers", r"CriteriaTriggers\.register\(|TRIGGER_TYPE")
    migrate_recipes(serializers)
    migrate_loot_tables()
    migrate_advancements(triggers)
    migrate_template_pools()
    migrate_tags()
    write_parked_readmes()
    print_summary()


# --- 1. Folders ---------------------------------------------------------------------------

def rename_folders():
    for data_root in DATA_ROOTS:
        if not data_root.is_dir():
            continue
        for namespace in sorted(p for p in data_root.iterdir() if p.is_dir()):
            for old, new in FOLDER_RENAMES:
                source, target = namespace / old, namespace / new
                if not source.is_dir():
                    continue
                move_tree(source, target)
                COUNTS["folders renamed"] += 1
                print(f"renamed {source.relative_to(ROOT)} -> {target.name}")


def move_tree(source, target):
    """Moves every file of source into target (merging), then removes source."""
    for file in sorted(p for p in source.rglob("*") if p.is_file()):
        destination = target / file.relative_to(source)
        if destination.exists():
            sys.exit(f"conflict: {destination} already exists")
        destination.parent.mkdir(parents=True, exist_ok=True)
        file.rename(destination)
    shutil.rmtree(source)


# --- Registered ids -----------------------------------------------------------------------

def registered_ids(vanilla_class, mod_pattern):
    """Vanilla ids from the NeoForm sources jar plus mod ids registered in common/src/main/java."""
    ids = set()
    jars = sorted(ROOT.glob(VANILLA_SOURCES_GLOB))
    if jars:
        with zipfile.ZipFile(jars[-1]) as jar:
            name = next(n for n in jar.namelist() if n.endswith(f"/{vanilla_class}.java"))
            source = jar.read(name).decode("utf-8")
        ids |= {f"minecraft:{n}" for n in re.findall(r'\bregister\(\s*"([a-z0-9_/.]+)"', source)}
        print(f"{vanilla_class}: {len(ids)} vanilla ids from {jars[-1].name}")
    else:
        ids.add("minecraft:*")
        print(f"{vanilla_class}: no NeoForm sources jar, treating every minecraft: id as registered")
    for file in sorted(JAVA_SOURCES.rglob("*.java")):
        for line in file.read_text(encoding="utf-8").splitlines():
            if re.search(mod_pattern, line):
                ids |= {f"{MOD}:{n}" for n in re.findall(r'OrangeSunshine\.id\(\s*"([a-z0-9_/.]+)"', line)}
                ids |= set(re.findall(r'"([a-z0-9_.-]+:[a-z0-9_/.-]+)"', line))
    return ids


def is_registered(identifier, ids):
    return identifier in ids or ("minecraft:*" in ids and identifier.startswith("minecraft:"))


# --- JSON helpers -------------------------------------------------------------------------

def load(path):
    with path.open(encoding="utf-8") as f:
        return json.load(f)


def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8") as f:
        json.dump(value, f, indent=2, ensure_ascii=False)
        f.write("\n")


def names_any(value, ids):
    """True if a string anywhere in the JSON value is one of ids."""
    if isinstance(value, dict):
        return any(names_any(v, ids) for v in value.values())
    if isinstance(value, list):
        return any(names_any(v, ids) for v in value)
    return isinstance(value, str) and value.lstrip("#") in ids


def rename_vanilla_ids(value):
    if isinstance(value, dict):
        return {k: rename_vanilla_ids(v) for k, v in value.items()}
    if isinstance(value, list):
        return [rename_vanilla_ids(v) for v in value]
    if isinstance(value, str):
        return VANILLA_RENAMES.get(value, value)
    return value


def park(kind, data_file, reason, parked_root):
    """Copies the original file to the parked folder. The caller removes or rewrites it."""
    data_root = next(root for root in DATA_ROOTS if data_file.is_relative_to(root))
    relative = data_file.relative_to(data_root)
    destination = parked_root / relative
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(data_file, destination)
    PARKED.append((kind, relative.as_posix(), reason))
    COUNTS[f"{kind} parked"] += 1


def snbt(value):
    """JSON value -> SNBT text. Strings that already hold SNBT pass through unchanged."""
    if isinstance(value, str):
        return value
    return to_snbt(value)


def to_snbt(value):
    if isinstance(value, dict):
        return "{" + ",".join(f"{snbt_key(k)}:{to_snbt(v)}" for k, v in value.items()) + "}"
    if isinstance(value, list):
        return "[" + ",".join(to_snbt(v) for v in value) + "]"
    if isinstance(value, bool):
        return "1b" if value else "0b"
    if isinstance(value, int):
        return str(value)
    if isinstance(value, float):
        return f"{value}d"
    return json.dumps(value)


def snbt_key(key):
    return key if re.fullmatch(r"[A-Za-z0-9_.+-]+", key) else json.dumps(key)


# --- 2. Recipes ---------------------------------------------------------------------------

def ingredient(value):
    """Old ingredient JSON -> item id string, "#tag" string or list of item ids."""
    if isinstance(value, str):
        return value
    if isinstance(value, list):
        values = [ingredient(v) for v in value]
        if len(values) == 1:
            return values[0]
        if any(v.startswith("#") for v in values):
            raise ValueError(f"ingredient list mixes tags and items: {value}")
        return values
    if isinstance(value, dict) and set(value) == {"item"}:
        return value["item"]
    if isinstance(value, dict) and set(value) == {"tag"}:
        return "#" + value["tag"]
    raise ValueError(f"unsupported ingredient: {value}")


def item_stack(value):
    """Old result JSON -> ItemStack codec JSON ({"id", "count", "components"})."""
    if isinstance(value, str):
        return {"id": value}
    stack = {"id": value.get("id", value.get("item"))}
    if stack["id"] is None:
        raise ValueError(f"item stack without item: {value}")
    for key, v in value.items():
        if key in ("id", "item"):
            continue
        if key == "nbt":
            nbt = json.loads(v) if isinstance(v, str) else v
            components = stack.setdefault("components", {})
            for nbt_key, nbt_value in nbt.items():
                if nbt_key not in NBT_TO_COMPONENT:
                    raise ValueError(f"no data component for item NBT {nbt_key}: {value}")
                components[NBT_TO_COMPONENT[nbt_key]] = nbt_value
        elif key == "components":
            stack.setdefault("components", {}).update(v)
        else:
            stack[key] = v
    return stack


def fluid_ingredient(value):
    """FluidIngredient: a fluid id or {"fluid", "level", "attributes"}.

    "attributes" stays an SNBT string (FluidIngredient decodes it with TagParser). A JSON object
    becomes SNBT: CompoundTag.CODEC would read the number 2 as a byte tag, and the game stores
    fluid attributes as int tags, so the ingredient would never match.
    """
    if isinstance(value, dict) and isinstance(value.get("attributes"), dict):
        value = dict(value, attributes=to_snbt(value["attributes"]))
    return value


def optional_fluid_ingredient(value):
    """OptionalFluidIngredient: an ingredient, or {"receptical": ingredient, "fluid": fluid ingredient}."""
    if isinstance(value, dict) and "fluid" in value:
        rest = {k: v for k, v in value.items() if k not in ("fluid", "receptical")}
        converted = {}
        if "receptical" in value:
            converted["receptical"] = ingredient(value["receptical"])
        elif rest:
            converted["receptical"] = ingredient(rest)
        converted["fluid"] = fluid_ingredient(value["fluid"])
        return converted
    return ingredient(value)


def convert_recipe(recipe):
    kind = recipe["type"]
    out = dict(recipe)
    if "key" in out:
        out["key"] = {k: ingredient(v) for k, v in out["key"].items()}
    if "ingredient" in out:
        out["ingredient"] = ingredient(out["ingredient"])
    if "ingredients" in out:
        convert = optional_fluid_ingredient if kind == "orangesunshine:shapeless_fluid" else ingredient
        out["ingredients"] = [convert(v) for v in out["ingredients"]]
    if "receptical" in out:
        out["receptical"] = ingredient(out["receptical"])
    if kind == "orangesunshine:smelting_receptical":
        # SmeltingFluidRecipe: "input" fluid, optional "item" ingredient, FluidModifyingResult.
        if "item" in out:
            out["item"] = ingredient(out["item"])
        out["input"] = fluid_ingredient(out["input"])
        if "result" in out["result"]:
            out["result"] = dict(out["result"], result=item_stack(out["result"]["result"]))
    elif kind in FLUID_RESULT_TYPES:
        out["result"] = fluid_ingredient(out["result"])
        if "base_fluid" in out:
            out["base_fluid"] = fluid_ingredient(out["base_fluid"])
    elif "result" in out:
        out["result"] = item_stack(out["result"])
    if "output" in out:
        out["output"] = item_stack(out["output"])
    if kind == "orangesunshine:drying" and "cookingtime" in out:
        # DryingRecipe.Serializer reads "cookingTime" (camel case), unlike vanilla cooking recipes.
        out = {("cookingTime" if k == "cookingtime" else k): v for k, v in out.items()}
    return out


def migrate_recipes(serializers):
    for data_root in DATA_ROOTS:
        for recipe_dir in sorted(data_root.glob("*/recipe")):
            for file in sorted(recipe_dir.rglob("*.json")):
                COUNTS["recipe files before"] += 1
                recipe = load(file)
                kind = recipe.get("type", "")
                if not is_registered(kind, serializers):
                    park("recipe", file, f"type {kind} has no registered serializer", PARKED_RECIPES)
                    file.unlink()
                    continue
                if names_any(recipe, UNREGISTERED_ITEMS):
                    park("recipe", file, "names an unregistered item", PARKED_RECIPES)
                    file.unlink()
                    continue
                recipe_id = file.relative_to(recipe_dir).with_suffix("").as_posix()
                recipe_id = f"{recipe_dir.parent.name}:{recipe_id}"
                if recipe_id in RECIPES_THAT_CANNOT_LOAD:
                    park("recipe", file, RECIPES_THAT_CANNOT_LOAD[recipe_id], PARKED_RECIPES)
                    file.unlink()
                    continue
                if kind == "orangesunshine:smelting_receptical" and "item" not in recipe:
                    # Since 1.21.2 a cooking recipe needs a non-empty ingredient, and the serializer
                    # builds an empty one when "item" is missing (it throws while recipes load).
                    park("recipe", file, "smelting_receptical without an item ingredient", PARKED_RECIPES)
                    file.unlink()
                    continue
                converted = rename_vanilla_ids(convert_recipe(recipe))
                if converted != recipe:
                    save(file, converted)
                    COUNTS["recipes converted"] += 1
    COUNTS["recipe files after"] = sum(1 for _ in (DATA / MOD / "recipe").rglob("*.json"))


# --- 3. Loot tables -----------------------------------------------------------------------

def enchantment_predicate(value):
    out = {}
    enchantments = value.get("enchantments", value.get("enchantment"))
    if enchantments is not None:
        out["enchantments"] = enchantments
    if "levels" in value:
        out["levels"] = value["levels"]
    return out


def item_predicate(value):
    """Pre-1.20.5 item predicate -> 1.21 item predicate (items, count, components, predicates)."""
    known = {"item", "items", "tag", "count", "enchantments", "stored_enchantments", "nbt", "components", "predicates"}
    unknown = set(value) - known
    if unknown:
        raise ValueError(f"unsupported item predicate keys {sorted(unknown)}: {value}")
    out = {}
    items = []
    if "item" in value:
        items.append(value["item"])
    if "items" in value:
        items += value["items"] if isinstance(value["items"], list) else [value["items"]]
    if "tag" in value:
        if items:
            raise ValueError(f"item predicate has items and a tag: {value}")
        out["items"] = "#" + value["tag"]
    elif items:
        out["items"] = items[0] if len(items) == 1 else items
    if "count" in value:
        out["count"] = value["count"]
    if "components" in value:
        out["components"] = value["components"]
    predicates = dict(value.get("predicates", {}))
    if "enchantments" in value:
        predicates["minecraft:enchantments"] = [enchantment_predicate(e) for e in value["enchantments"]]
    if "stored_enchantments" in value:
        predicates["minecraft:stored_enchantments"] = [enchantment_predicate(e) for e in value["stored_enchantments"]]
    if "nbt" in value:
        predicates["minecraft:custom_data"] = snbt(value["nbt"])
    if predicates:
        out["predicates"] = predicates
    if out != value:
        COUNTS["item predicates converted"] += 1
    return out


def convert_loot(node):
    if isinstance(node, list):
        return [convert_loot(v) for v in node]
    if not isinstance(node, dict):
        return node
    node = {k: convert_loot(v) for k, v in node.items()}
    if node.get("function") == "minecraft:set_nbt":
        # set_custom_data writes the minecraft:custom_data component, where the mod keeps fluids.
        converted = {"function": "minecraft:set_custom_data", "tag": snbt(node["tag"])}
        if "conditions" in node:
            converted["conditions"] = node["conditions"]
        node = converted
        COUNTS["set_nbt -> set_custom_data"] += 1
    elif node.get("function") in ("minecraft:copy_nbt", "minecraft:looting_enchant"):
        raise ValueError(f"unsupported loot function {node['function']}")
    if node.get("condition") == "minecraft:match_tool" and "predicate" in node:
        node["predicate"] = item_predicate(node["predicate"])
    if node.get("condition") == "minecraft:random_chance_with_looting":
        raise ValueError("unsupported condition minecraft:random_chance_with_looting")
    if node.get("type") == "minecraft:loot_table" and "name" in node:
        node = {("value" if k == "name" else k): v for k, v in node.items()}
    return node


def drop_unregistered_entries(entries):
    """Removes entries that name an unregistered item. Empty alternatives/groups disappear."""
    kept = []
    for entry in entries:
        if "children" in entry:
            children = drop_unregistered_entries(entry["children"])
            if not children:
                continue
            entry = dict(entry, children=children)
        elif names_any(entry, UNREGISTERED_ITEMS):
            COUNTS["loot entries parked"] += 1
            continue
        kept.append(entry)
    return kept


def migrate_loot_tables():
    for data_root in DATA_ROOTS:
        for file in sorted(data_root.glob("*/loot_table/**/*.json")):
            COUNTS["loot tables"] += 1
            table = load(file)
            if names_any(table, UNREGISTERED_BLOCKS):
                park("loot_table", file, "names an unregistered block (file removed)", PARKED_DATA)
                file.unlink()
                continue
            if names_any(table, UNREGISTERED_ITEMS):
                pools = []
                for pool in table.get("pools", []):
                    entries = drop_unregistered_entries(pool.get("entries", []))
                    if entries:
                        pools.append(dict(pool, entries=entries))
                if not pools:
                    park("loot_table", file, "only drops an unregistered item (file removed)", PARKED_DATA)
                    file.unlink()
                    continue
                park("loot_table", file, "pool entries name an unregistered item (entries removed)", PARKED_DATA)
                table = dict(table, pools=pools)
            converted = rename_vanilla_ids(convert_loot(table))
            if converted != load(file):
                save(file, converted)
                COUNTS["loot tables converted"] += 1


# --- 3b. Advancements ---------------------------------------------------------------------

def advancement_icon(icon):
    stack = {"id": icon.get("id", icon.get("item"))}
    if "count" in icon:
        stack["count"] = icon["count"]
    components = dict(icon.get("components", {}))
    nbt = icon.get("nbt", icon.get("tag"))
    if nbt is not None:
        components["minecraft:custom_data"] = snbt(nbt)
    if components:
        stack["components"] = components
    return stack


def advancement_background(background):
    """1.21.5+ backgrounds are texture ids without the textures/ prefix and .png suffix."""
    match = re.fullmatch(r"([a-z0-9_.-]+):textures/(.+)\.png", background)
    return f"{match.group(1)}:{match.group(2)}" if match else background


def convert_advancement(advancement):
    out = dict(advancement)
    if "display" in out:
        display = dict(out["display"])
        display["icon"] = advancement_icon(display["icon"])
        if "background" in display:
            display["background"] = advancement_background(display["background"])
        out["display"] = display
    criteria = {}
    for name, criterion in out.get("criteria", {}).items():
        criterion = dict(criterion)
        conditions = dict(criterion.get("conditions", {}))
        if "items" in conditions and isinstance(conditions["items"], list):
            conditions["items"] = [item_predicate(p) for p in conditions["items"]]
        if isinstance(conditions.get("item"), dict):
            conditions["item"] = item_predicate(conditions["item"])
        if conditions:
            criterion["conditions"] = conditions
        criteria[name] = criterion
    if criteria:
        out["criteria"] = criteria
    return out


def migrate_advancements(triggers):
    files = {}
    for data_root in DATA_ROOTS:
        for file in sorted(data_root.glob("*/advancement/**/*.json")):
            namespace = file.relative_to(data_root).parts[0]
            path = file.relative_to(data_root / namespace / "advancement").with_suffix("").as_posix()
            files[f"{namespace}:{path}"] = file
    COUNTS["advancements"] = len(files)
    advancements = {key: load(file) for key, file in files.items()}

    reasons = {}
    for key, advancement in advancements.items():
        unknown = sorted({c["trigger"] for c in advancement.get("criteria", {}).values()
                          if not is_registered(c["trigger"], triggers)})
        if unknown:
            reasons[key] = "trigger " + ", ".join(unknown) + " is not registered"
    changed = True
    while changed:
        changed = False
        for key, advancement in advancements.items():
            parent = advancement.get("parent")
            if key not in reasons and parent in reasons:
                reasons[key] = f"parent {parent} is parked"
                changed = True

    for key, file in files.items():
        if key in reasons:
            park("advancement", file, reasons[key], PARKED_DATA)
            file.unlink()
            continue
        converted = rename_vanilla_ids(convert_advancement(advancements[key]))
        if converted != advancements[key]:
            save(file, converted)
            COUNTS["advancements converted"] += 1


# --- 3c. Template pools -------------------------------------------------------------------

def template_exists(location):
    namespace, path = location.split(":", 1) if ":" in location else ("minecraft", location)
    if namespace == "minecraft":
        return True
    return any((data_root / namespace / "structure" / f"{path}.nbt").is_file() for data_root in DATA_ROOTS)


def migrate_template_pools():
    for data_root in DATA_ROOTS:
        for file in sorted(data_root.glob("*/worldgen/template_pool/**/*.json")):
            COUNTS["template pools"] += 1
            pool = load(file)
            kept, missing = [], []
            for element in pool.get("elements", []):
                location = element.get("element", {}).get("location")
                if isinstance(location, str) and not template_exists(location):
                    missing.append(location)
                else:
                    kept.append(element)
            if missing:
                park("template_pool", file, "elements name missing structure templates: " + ", ".join(missing),
                     PARKED_DATA)
                COUNTS["template pool elements parked"] += len(missing)
                save(file, dict(pool, elements=kept))


# --- 3d. Tags -------------------------------------------------------------------------------

def migrate_tags():
    """Renames changed vanilla ids. Entries for unregistered items become optional entries."""
    for data_root in DATA_ROOTS:
        for file in sorted(data_root.glob("*/tags/**/*.json")):
            COUNTS["tag files"] += 1
            tag = load(file)
            values = []
            for value in tag.get("values", []):
                value = rename_vanilla_ids(value)
                entry_id = value if isinstance(value, str) else value.get("id", "")
                if isinstance(value, str) and entry_id in UNREGISTERED_ITEMS:
                    value = {"id": entry_id, "required": False}
                    COUNTS["tag entries made optional"] += 1
                values.append(value)
            converted = dict(tag, values=values) if "values" in tag else tag
            if converted != tag:
                save(file, converted)
                COUNTS["tag files converted"] += 1


# --- 4/5. Parked notes and summary --------------------------------------------------------

def write_parked_readmes():
    recipes = [p for p in PARKED if p[0] == "recipe"]
    other = [p for p in PARKED if p[0] != "recipe"]
    if recipes:
        write_readme(PARKED_RECIPES, recipes, [
            "# Parked recipes",
            "",
            "dev-tools/migrate_data_1_21_11.py moved these recipes out of the data pack. They keep",
            "their original (pre-1.21) JSON. Their recipe type has no registered serializer, they",
            "name an item that is not registered, or they fail a 1.21 check (see the reason).",
            "Plan 3 restores the machines (compound compressor, compound extractor, drying table,",
            "fridge) and the missing items, then converts and restores these files.",
        ])
    if other:
        write_readme(PARKED_DATA, other, [
            "# Parked data",
            "",
            "dev-tools/migrate_data_1_21_11.py could not keep this data loadable on 1.21.11. Each",
            "file here is the original (pre-1.21) JSON. Parked advancements were removed from the data",
            "pack. A loot table was removed when it names an unregistered block or only drops an",
            "unregistered item. Otherwise only the named entries were removed from the migrated loot",
            "table or template pool. Plan 3 restores the missing triggers, blocks, items and",
            "structure references.",
        ])


def write_readme(folder, entries, header):
    folder.mkdir(parents=True, exist_ok=True)
    lines = header + ["", "| File (under <module>/src/main/resources/data) | Reason |", "|---|---|"]
    lines += [f"| {path} | {reason} |" for _, path, reason in sorted(entries, key=lambda e: e[1])]
    (folder / "README.md").write_text("\n".join(lines) + "\n", encoding="utf-8")


def print_summary():
    print()
    print("Summary")
    for key in sorted(COUNTS):
        print(f"  {key}: {COUNTS[key]}")
    reasons = Counter(reason for kind, _, reason in PARKED if kind == "recipe")
    for reason, count in sorted(reasons.items()):
        print(f"  recipes parked, {reason}: {count}")
    print(f"EXPECTED_RECIPE_COUNT = {COUNTS['recipe files after']}")


if __name__ == "__main__":
    main()
