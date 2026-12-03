"""Build the review contact sheet for a batch.

Reads art/batches/batch-1.json (written by build_sprites.py), the new PNGs
from disk and the old textures from git, and writes
art/contact-sheets/batch-1.png:
  * every sprite at 1x and 8x on an inventory-slot grey, labelled
  * before -> after when an old texture exists (oversized originals are
    shown scaled down, marked with their real size)
  * new drafts in their own section

Usage: python -I art/tools/contact_sheet.py [batch-1]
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


def card(entry, base_ref):
    c = Image.new("RGBA", (CW, CH), CARD)
    d = ImageDraw.Draw(c)
    title = entry["id"] + (f"  [{entry['variant']}]" if entry.get("variant") else "")
    d.text((10, 6), title, fill=INK, font=font(14))
    d.text((CW - 10, 8), entry["source"], fill=DIM, font=font(11), anchor="ra")
    after = Image.open(REPO / entry["out"][0]).convert("RGBA")
    before = None
    if entry.get("before"):
        ref, path = entry["before"]
        before = git_image(base_ref if ref == "BASE" else ref, path)
    x = 10
    if entry["source"] != "new":
        c.alpha_composite(tile(before), (x, 28))
        d.text((x + 16 * K // 2 - 14, 16 * K + 40), "before", fill=DIM, font=font(11))
        x += 16 * K + 16 + 24 + 8
        d.text((x - 9, 28 + 16 * K // 2 - 8), ">", fill=INK, font=font(16))
        x += 4
    c.alpha_composite(tile(after), (x, 28))
    d.text((x + 16 * K // 2 - 10, 16 * K + 40), "after", fill=DIM, font=font(11))
    return c


def main(batch="batch-1"):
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
