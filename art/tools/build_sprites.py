"""Render every batch-1 / 1b / 1c sprite, palette-lock it and write the PNG files.

Usage:
  python -I art/tools/build_sprites.py            # write textures + drafts + art/batches/batch-1.json
  python -I art/tools/build_sprites.py --preview OUT.png [name ...]
                                                   # 8x review strip only, writes nothing else
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from oslib import ART, REPO, Palette, font, upscale  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

import sprites  # noqa: E402


def render_all(names=None):
    pal = Palette()
    out = []
    for e in sprites.REGISTRY:
        if names and e["name"] not in names and e["id"] not in names:
            continue
        spr = e["fn"]()
        img = spr.image() if hasattr(spr, "image") else spr
        if img.size != (16, 16):
            raise ValueError(f"{e['name']}: {img.size}")
        img = pal.lock(img)
        assert pal.off_palette(img) == 0
        out.append((e, img))
    return out


def preview(path, items):
    cols = 8
    cell = 16 * 8
    rows = (len(items) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (cell + 12) + 8, rows * (cell + 34) + 8), (139, 139, 139, 255))
    d = ImageDraw.Draw(sheet)
    for i, (e, img) in enumerate(items):
        x = 8 + (i % cols) * (cell + 12)
        y = 8 + (i // cols) * (cell + 34)
        sheet.alpha_composite(upscale(img, 8), (x, y))
        sheet.alpha_composite(img, (x + cell - 16, y + cell + 2))
        d.text((x, y + cell + 4), e["name"][:20], fill=(0, 0, 0), font=font(11))
    sheet.save(path)


def main(argv):
    if argv and argv[0] == "--preview":
        items = render_all(argv[2:] or None)
        preview(argv[1], items)
        return
    items = render_all()
    manifest = []
    for e, img in items:
        for rel in e["out"]:
            p = REPO / rel
            p.parent.mkdir(parents=True, exist_ok=True)
            img.save(p)
        m = {k: e[k] for k in ("id", "name", "out", "source", "before", "note", "variant", "batch")}
        m["status"] = STATUS[e["batch"]]
        manifest.append(m)
    (ART / "batches").mkdir(exist_ok=True)
    (ART / "batches/batch-1.json").write_text(json.dumps(manifest, indent=1) + "\n")
    write_manifest_md(manifest)
    ids = {(m["id"]) for m in manifest}
    print(f"{len(manifest)} sprite files for {len(ids)} ids written")


STATUS = {"1": "owner reviewed (batch 1), no change requested",
          "1b": "owner reviewed (batch 1b), no change requested",
          "1c": "awaiting owner review (batch 1c)"}


def write_manifest_md(manifest):
    """Regenerate the table part of art/batches/batch-1.md between the markers."""
    md = ART / "batches/batch-1.md"
    start, end = "<!-- sprites:start -->", "<!-- sprites:end -->"
    rows = ["| File | Id | Source | Round | What changed | Status |", "|---|---|---|---|---|---|"]
    for m in manifest:
        files = "<br>".join(f"`{o}`" for o in m["out"])
        ident = m["id"] + (f" ({m['variant']})" if m.get("variant") else "")
        rows.append(f"| {files} | `{ident}` | {m['source']} | {m['batch']} | {m['note']} | {m['status']} |")
    table = "\n".join(rows)
    text = md.read_text() if md.exists() else f"{start}\n{end}\n"
    pre, rest = text.split(start, 1)
    _, post = rest.split(end, 1)
    md.write_text(f"{pre}{start}\n{table}\n{end}{post}")


if __name__ == "__main__":
    main(sys.argv[1:])
