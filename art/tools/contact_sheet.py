"""Build the review contact sheet for a batch.

Reads art/batches/batch-1.json (written by build_sprites.py), the new PNGs
from disk and the old textures from git, and writes
art/contact-sheets/batch-1.png:
  * every sprite at 1x and 8x on an inventory-slot grey, labelled
  * before -> after when an old texture exists (oversized originals are
    shown scaled down, marked with their real size)
  * new drafts in their own section

Usage: python -I art/tools/contact_sheet.py [batch-1]
       python -I art/tools/contact_sheet.py batch-1b

batch-1b shows only the sprites whose `batch` is "1b" (the owner redo
round). Its "before" is the batch-1 version of the same file at
BATCH1_COMMIT, or the original texture when batch 1 did not touch it. Sheet
items get one wide card with their four depletion stages in a row, and the
Dr. Fleur front view is shown before and after the arm change.
"""
from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
from oslib import ART, REPO, font, git_image, upscale  # noqa: E402

SLOT = (139, 139, 139, 255)
BG = (40, 37, 34, 255)
CARD = (58, 54, 50, 255)
INK = (238, 228, 208)
DIM = (160, 150, 136)
K = 8
CW, CH = 2 * (16 * K + 16 + 24) + 40, 16 * K + 62
TW = 16 * K + 16 + 24                     # width of one 8x + 1x tile
BATCH1_COMMIT = "73a990e2"                # art: batch 1 sprites, palette, Dr. Fleur model


def merge_base():
    try:
        return subprocess.run(["git", "-C", str(REPO), "merge-base", "HEAD", "remaster"], check=True,
                              capture_output=True, text=True).stdout.strip()
    except subprocess.CalledProcessError:
        return "HEAD"


def tile(img: Image.Image | None, note=None):
    """8x view plus 1x view in slot squares."""
    t = Image.new("RGBA", (16 * K + 16 + 24, 16 * K + 8), (0, 0, 0, 0))
    d = ImageDraw.Draw(t)
    d.rectangle([0, 0, 16 * K + 7, 16 * K + 7], fill=SLOT)
    d.rectangle([16 * K + 14, 0, 16 * K + 14 + 17, 17], fill=SLOT)
    if img is None:
        d.text((16, 16 * K // 2 - 6), note or "no old texture", fill=(60, 60, 60), font=font(12))
        return t
    if img.size != (16, 16):
        big = img.copy()
        big.thumbnail((16 * K, 16 * K), Image.LANCZOS)
        t.alpha_composite(big, (4 + (16 * K - big.width) // 2, 4 + (16 * K - big.height) // 2))
        small = img.copy()
        small.thumbnail((16, 16), Image.LANCZOS)
        t.alpha_composite(small, (16 * K + 15, 1))
        d.text((6, 16 * K - 10), note or f"orig {img.width}x{img.height}, scaled", fill=(30, 30, 30), font=font(11))
        return t
    t.alpha_composite(upscale(img, K), (4, 4))
    t.alpha_composite(img, (16 * K + 15, 1))
    return t


def before_image(entry, base_ref, batch):
    if batch == "batch-1b":
        img = git_image(BATCH1_COMMIT, entry["out"][0])
        if img is not None:
            return img, "batch 1"
    if entry.get("before"):
        ref, path = entry["before"]
        img = git_image(base_ref if ref == "BASE" else ref, path)
        if img is not None:
            return img, "before"
    return None, None


def card(entry, base_ref, batch="batch-1"):
    c = Image.new("RGBA", (CW, CH), CARD)
    d = ImageDraw.Draw(c)
    title = entry["id"] + (f"  [{entry['variant']}]" if entry.get("variant") else "")
    d.text((10, 6), title, fill=INK, font=font(14))
    d.text((CW - 10, 8), entry["source"], fill=DIM, font=font(11), anchor="ra")
    after = Image.open(REPO / entry["out"][0]).convert("RGBA")
    before, label = before_image(entry, base_ref, batch)
    x = 10
    if entry["source"] != "new" or before is not None:
        c.alpha_composite(tile(before), (x, 28))
        d.text((x + 16 * K // 2 - 14, 16 * K + 40), label or "before", fill=DIM, font=font(11))
        x += 16 * K + 16 + 24 + 8
        d.text((x - 9, 28 + 16 * K // 2 - 8), ">", fill=INK, font=font(16))
        x += 4
    c.alpha_composite(tile(after), (x, 28))
    d.text((x + 16 * K // 2 - 10, 16 * K + 40), "after", fill=DIM, font=font(11))
    return c


def stage_card(sheet_id, entries):
    """One wide card: the four depletion stages of a blotter sheet in a row."""
    stages = sorted((e for e in entries if e["id"] == sheet_id and (e.get("variant") or "").startswith("stage")),
                    key=lambda e: e["variant"])
    c = Image.new("RGBA", (2 * CW + 12, CH), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), f"{sheet_id}  [item = stage1, then stage2..4]", fill=INK, font=font(14))
    for i, e in enumerate(stages):
        x = 10 + i * (TW + 18)
        c.alpha_composite(tile(Image.open(REPO / e["out"][0]).convert("RGBA")), (x, 28))
        tabs = (16, 12, 8, 4)[i] if i < 4 else "?"
        d.text((x + 16 * K // 2 - 26, 16 * K + 40), f"{e['variant']}: {tabs} tabs", fill=DIM, font=font(11))
    return c


def fleur_card():
    """Dr. Fleur front view, batch 1 vs now (crop of the preview render)."""
    box = (16, 34, 346, 434)
    old = git_image(BATCH1_COMMIT, "art/models/dr_fleur_preview.png")
    new = Image.open(ART / "models/dr_fleur_preview.png").convert("RGBA")
    c = Image.new("RGBA", (2 * CW + 12, 400 + 50), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), "Dr. Fleur: right arm lowered and swung out, thumbs-up at chest height beside the head",
           fill=INK, font=font(14))
    for i, (img, lab) in enumerate(((old, "batch 1"), (new, "batch 1b"))):
        if img is not None:
            c.alpha_composite(img.crop(box), (10 + i * 360, 28))
        d.text((10 + i * 360 + 150, 432), lab, fill=DIM, font=font(11))
    return c


def main_1b():
    entries = [e for e in json.loads((ART / "batches/batch-1.json").read_text()) if e.get("batch") == "1b"]
    base_ref = merge_base()
    sheet_ids = sorted({e["id"] for e in entries if (e.get("variant") or "").startswith("stage")})
    singles = [e for e in entries if not (e.get("variant") or "").startswith("stage")]
    redone = [e for e in singles if before_image(e, base_ref, "batch-1b")[0] is not None]
    new = [e for e in singles if e not in redone]
    cols, pad = 4, 12
    width = cols * (CW + pad) + pad
    blocks = [("Redone: before = batch-1 version (commit " + BATCH1_COMMIT + ") or the original texture",
               [card(e, base_ref, "batch-1b") for e in redone], 1),
              ("New ids (art/drafts/item): blotter sheet items (stage1 image)",
               [card(e, base_ref, "batch-1b") for e in new], 1),
              ("Blotter sheet depletion stages (art/drafts/item/<id>_stage1..4)",
               [stage_card(s, entries) for s in sheet_ids], 2),
              ("Dr. Fleur (art/models/dr_fleur.bbmodel)", [fleur_card()], 2)]
    height = 70
    for _, cards, span in blocks:
        per_row = cols // span
        rows = [cards[i:i + per_row] for i in range(0, len(cards), per_row)]
        height += 36 + sum(max(c.height for c in r) + pad for r in rows)
    sheet = Image.new("RGBA", (width, height + 10), BG)
    d = ImageDraw.Draw(sheet)
    d.text((pad, 12), "Orange Sunshine remaster - art batch 1b (owner redo round) - awaiting owner review",
           fill=INK, font=font(20))
    d.text((pad, 40), f"{len(entries)} sprite files redone or new. Each sprite at 8x and 1x on slot grey. "
           "16x16, light from top-left, locked to art/palette/os_palette.json.", fill=DIM, font=font(12))
    y = 70
    for title, cards, span in blocks:
        d.text((pad, y + 8), title, fill=(255, 200, 110), font=font(15))
        y += 36
        per_row = cols // span
        for i in range(0, len(cards), per_row):
            row = cards[i:i + per_row]
            for j, c in enumerate(row):
                sheet.alpha_composite(c, (pad + j * span * (CW + pad), y))
            y += max(c.height for c in row) + pad
    out = ART / "contact-sheets/batch-1b.png"
    sheet.convert("RGB").save(out, optimize=True)
    print(f"{out.relative_to(REPO)}: {sheet.width}x{sheet.height}, {len(redone)} redone, {len(new)} new, "
          f"{len(sheet_ids)} stage strips")


def main(batch="batch-1"):
    if batch == "batch-1b":
        return main_1b()
    entries = json.loads((ART / "batches" / f"{batch}.json").read_text())
    base_ref = merge_base()
    sections = [("Existing ids: refined / redrawn (written to the 1.21.11 texture paths)",
                 [e for e in entries if e["source"] != "new"]),
                ("New drafts (approved synthetic chains, art/drafts/item, not registered yet)",
                 [e for e in entries if e["source"] == "new"])]
    cols = 4
    pad = 12
    height = 70
    for _, es in sections:
        height += 36 + ((len(es) + cols - 1) // cols) * (CH + pad)
    sheet = Image.new("RGBA", (cols * (CW + pad) + pad, height + 10), BG)
    d = ImageDraw.Draw(sheet)
    ids = {e["id"] for e in entries}
    d.text((pad, 12), f"Orange Sunshine remaster - art {batch} - awaiting owner review", fill=INK, font=font(20))
    d.text((pad, 40), f"{len(entries)} sprite files, {len(ids)} item ids. Each sprite at 8x and 1x on slot grey. "
           "16x16, light from top-left, locked to art/palette/os_palette.json. Before = original texture from git.",
           fill=DIM, font=font(12))
    y = 70
    for title, es in sections:
        d.text((pad, y + 8), title, fill=(255, 200, 110), font=font(15))
        y += 36
        for i, e in enumerate(es):
            cx = pad + (i % cols) * (CW + pad)
            cy = y + (i // cols) * (CH + pad)
            sheet.alpha_composite(card(e, base_ref), (cx, cy))
        y += ((len(es) + cols - 1) // cols) * (CH + pad)
    out = ART / "contact-sheets" / f"{batch}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.convert("RGB").save(out, optimize=True)
    print(f"{out.relative_to(REPO)}: {sheet.width}x{sheet.height}, {len(entries)} cards")


if __name__ == "__main__":
    main(*sys.argv[1:])
