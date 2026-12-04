#!/usr/bin/env python3
"""
Generate assets/<namespace>/items/<id>.json for each mod item (MC 1.21.2+).

Vanilla expects item model definitions under assets/<namespace>/items/, each
referencing orangesunshine:item/<id> or a block model when no item model exists.
Re-run when PSItems / registerBlock items change.
"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA_ITEMS = ROOT / "common/src/main/java/moriz/orangesunshine/item/PSItems.java"
JAVA_BLOCKS = ROOT / "common/src/main/java/moriz/orangesunshine/block/PSBlocks.java"
ITEMS_DIR = ROOT / "common/src/main/resources/assets/orangesunshine/items"
MODELS_ITEM = ROOT / "common/src/main/resources/assets/orangesunshine/models/item"

# Item ids whose inventory model lives under models/block/ only (no models/item/<id>.json)
MODEL_OVERRIDES: dict[str, str] = {
    "ayahuasca_block": "orangesunshine:block/ayahuasca_stage0",
    "cut_poppy": "orangesunshine:block/cut_poppy_stage0",
    "mixing_table": "orangesunshine:block/mixing_table",
    "mortar_pestle": "orangesunshine:block/mortar_pestle",
    "san_pedro_plant": "orangesunshine:block/san_pedro_plant_stage0",
}

# Item tints: "tints" lists one tint source per model tintindex (item/generated: one per layerN).
# orangesunshine:fluid and orangesunshine:chemical are client/item/PSItemTintSources.
# They replace the 1.20 item color providers (old client/item/PSModelPredicates).
NO_TINT = {"type": "minecraft:constant", "value": -1}
DYE = {"type": "minecraft:dye", "default": -1}
FLUID = {"type": "orangesunshine:fluid"}
CHEMICAL = {"type": "orangesunshine:chemical"}
TINTS: dict[str, list[dict]] = {
    "harmonium": [DYE],
    "bottle": [DYE, FLUID],
    "molotov_cocktail": [NO_TINT, FLUID],
    "glass_chalice": [NO_TINT, FLUID],
    "stone_cup": [NO_TINT, FLUID],
    "wooden_mug": [NO_TINT, FLUID],
    "filled_bucket": [NO_TINT, FLUID],
    "filled_bowl": [NO_TINT, FLUID],
    "syringe": [NO_TINT, FLUID],
    "filled_glass_bottle": [FLUID],
}
# Smoking items with a lit "<id>_using" model. Vanilla's using_item condition (as on goat_horn)
# replaces the 1.20 "orangesunshine:using" model override, which 1.21.4+ ignores.
USING_ITEMS = {"joint", "peyote_joint", "cigarette"}
# Chemistry items get CHEMICAL on layer0 when their model is one of the grey compound_* templates.
# Items with their own colored texture (lysergic_acid) stay untinted.
CHEMICAL_ITEM = re.compile(r"new (?:CompoundItem|MixtureItem|EdibleCompoundItem)\(\s*\"([^\"]+)\"")
COMPOUND_TEMPLATE_PREFIX = "orangesunshine:item/compound_"


def tints_for(item_id: str, chemical_ids: set[str]) -> list[dict]:
    if item_id in TINTS:
        return TINTS[item_id]
    if item_id in chemical_ids:
        model_file = MODELS_ITEM / f"{item_id}.json"
        parent = json.loads(model_file.read_text(encoding="utf-8")).get("parent", "")
        if parent.startswith(COMPOUND_TEMPLATE_PREFIX):
            return [CHEMICAL]
    return []


def collect_item_ids() -> set[str]:
    items: set[str] = set()
    text = JAVA_ITEMS.read_text(encoding="utf-8")
    for m in re.finditer(r"\bregister\(\s*\"([^\"]+)\"", text):
        items.add(m.group(1))
    for m in re.finditer(r"new CompoundItem\(\s*\"([^\"]+)\"", text):
        items.add(m.group(1))
    for m in re.finditer(r"new MixtureItem\(\s*\"([^\"]+)\"", text):
        items.add(m.group(1))
    btext = JAVA_BLOCKS.read_text(encoding="utf-8")
    for m in re.finditer(r"registerBlock\(\s*\"([^\"]+)\"", btext):
        items.add(m.group(1))
    return items


def model_path_for(item_id: str) -> str:
    if item_id in MODEL_OVERRIDES:
        return MODEL_OVERRIDES[item_id]
    item_path = MODELS_ITEM / f"{item_id}.json"
    if not item_path.exists():
        raise FileNotFoundError(
            f"No models/item/{item_id}.json and no MODEL_OVERRIDES entry for {item_id!r}"
        )
    return f"orangesunshine:item/{item_id}"


def main() -> None:
    ids = sorted(collect_item_ids())
    chemical_ids = set(CHEMICAL_ITEM.findall(JAVA_ITEMS.read_text(encoding="utf-8")))
    ITEMS_DIR.mkdir(parents=True, exist_ok=True)
    for item_id in ids:
        model = model_path_for(item_id)
        data = {"model": {"type": "minecraft:model", "model": model}}
        tints = tints_for(item_id, chemical_ids)
        if tints:
            data["model"]["tints"] = tints
        if item_id in USING_ITEMS:
            data = {"model": {
                "type": "minecraft:condition",
                "property": "minecraft:using_item",
                "on_true": {"type": "minecraft:model", "model": f"{model}_using"},
                "on_false": data["model"],
            }}
        out = ITEMS_DIR / f"{item_id}.json"
        out.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {len(ids)} files under {ITEMS_DIR.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
