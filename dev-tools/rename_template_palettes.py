#!/usr/bin/env python3
"""One-time converter: renames the ``psychedelicraft:`` ids in the village structure templates to
the canonical ``orangesunshine:`` ids (ruling P3-R38, feature spec section 14).

Run it from any directory with ``python3 -I dev-tools/rename_template_palettes.py``. Add
``--check`` to only list the ids that would change (exit status 1 when one would). The script is
idempotent: a second run changes nothing. It prints every file that it rewrites.

The templates (``data/orangesunshine/structure/**/*.nbt``) are gzip-compressed NBT. Block state
names in the ``palette`` (and ``palettes``) lists use the block table, the block alias rows of
``moriz.orangesunshine.registry.PSAliases``. Every other ``psychedelicraft:`` string (block entity
ids, items in block entity data) uses the item table. An id that no table renames only gets the
new namespace. Without the rename the game loads those blocks as air.
"""

import gzip
import io
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STRUCTURES = ROOT / "common/src/main/resources/data/orangesunshine/structure"
OLD = "psychedelicraft:"
NEW = "orangesunshine:"

# The block and item rows of PSAliases (R renames and L12 crop blocks).
BLOCKS = {
    "cannabis": "weed",
    "tobacco": "tobacco_plant",
    "peyote": "peyote_plant",
    "ayahuasca_block": "ayahuasca",
    "iron_drying_table": "drying_table",
    "weed_crop": "weed",
    "coca_crop": "coca",
    "tobacco_crop": "tobacco_plant",
    "peyote_crop": "peyote_plant",
    "san_pedro_crop": "san_pedro_plant",
    "ayahuasca_crop": "ayahuasca",
    "red_mushroom_crop": "red_shrooms",
    "brown_mushroom_crop": "brown_shrooms",
}
ITEMS = {
    "cannabis_buds": "weed_bud",
    "cannabis_leaf": "weed_leaf",
    "cannabis_seeds": "weed_seeds",
    "dried_cannabis_buds": "dried_weed_bud",
    "dried_cannabis_leaf": "dried_weed_leaf",
    "joint": "weed_joint",
    "coca_leaves": "coca_leaf",
    "iron_drying_table": "drying_table",
}

# NBT tag ids.
END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)
SIMPLE = {BYTE: ">b", SHORT: ">h", INT: ">i", LONG: ">q", FLOAT: ">f", DOUBLE: ">d"}
ARRAYS = {BYTE_ARRAY: ">b", INT_ARRAY: ">i", LONG_ARRAY: ">q"}


class Reader:
    def __init__(self, data):
        self.buf = io.BytesIO(data)

    def unpack(self, fmt):
        size = struct.calcsize(fmt)
        return struct.unpack(fmt, self.buf.read(size))[0]

    def string(self):
        length = self.unpack(">H")
        return self.buf.read(length).decode("utf-8")

    def payload(self, tag):
        if tag in SIMPLE:
            return self.unpack(SIMPLE[tag])
        if tag in ARRAYS:
            count = self.unpack(">i")
            return [self.unpack(ARRAYS[tag]) for _ in range(count)]
        if tag == STRING:
            return self.string()
        if tag == LIST:
            element = self.unpack(">b")
            count = self.unpack(">i")
            return (element, [self.payload(element) for _ in range(count)])
        if tag == COMPOUND:
            entries = []
            while True:
                child = self.unpack(">b")
                if child == END:
                    return entries
                name = self.string()
                entries.append((child, name, self.payload(child)))
        raise ValueError(f"unknown NBT tag {tag}")


def write_string(out, value):
    data = value.encode("utf-8")
    out.write(struct.pack(">H", len(data)))
    out.write(data)


def write_payload(out, tag, value):
    if tag in SIMPLE:
        out.write(struct.pack(SIMPLE[tag], value))
    elif tag in ARRAYS:
        out.write(struct.pack(">i", len(value)))
        for item in value:
            out.write(struct.pack(ARRAYS[tag], item))
    elif tag == STRING:
        write_string(out, value)
    elif tag == LIST:
        element, items = value
        out.write(struct.pack(">b", element))
        out.write(struct.pack(">i", len(items)))
        for item in items:
            write_payload(out, element, item)
    elif tag == COMPOUND:
        for child, name, payload in value:
            out.write(struct.pack(">b", child))
            write_string(out, name)
            write_payload(out, child, payload)
        out.write(struct.pack(">b", END))
    else:
        raise ValueError(f"unknown NBT tag {tag}")


def rename(value, table):
    path = value[len(OLD):]
    return NEW + table.get(path, path)


def convert(tag, value, in_palette, changes):
    """Returns the payload with every psychedelicraft: string renamed, and records each change."""
    if tag == STRING and value.startswith(OLD):
        new = rename(value, BLOCKS if in_palette else ITEMS)
        changes.add((value, new))
        return new
    if tag == LIST:
        element, items = value
        return (element, [convert(element, item, in_palette, changes) for item in items])
    if tag == COMPOUND:
        result = []
        for child, name, payload in value:
            palette = in_palette or name in ("palette", "palettes")
            # Only a palette entry's Name is a block id. Its Properties stay as they are.
            if in_palette and child == STRING and name != "Name":
                result.append((child, name, payload))
                continue
            result.append((child, name, convert(child, payload, palette, changes)))
        return result
    return value


def main(argv):
    check = "--check" in argv
    pending = False
    for path in sorted(STRUCTURES.rglob("*.nbt")):
        raw = path.read_bytes()
        reader = Reader(gzip.decompress(raw))
        root_tag = reader.unpack(">b")
        root_name = reader.string()
        root = reader.payload(root_tag)
        changes = set()
        converted = convert(root_tag, root, False, changes)
        if not changes:
            continue
        pending = True
        relative = path.relative_to(ROOT)
        for old, new in sorted(changes):
            print(f"{relative}: {old} -> {new}")
        if check:
            continue
        out = io.BytesIO()
        out.write(struct.pack(">b", root_tag))
        write_string(out, root_name)
        write_payload(out, root_tag, converted)
        path.write_bytes(gzip.compress(out.getvalue(), mtime=0))
        print(f"rewrote {relative}")
    return 1 if check and pending else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
