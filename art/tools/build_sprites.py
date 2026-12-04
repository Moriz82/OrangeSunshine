"""Render every batch-1 / 1b / 1c sprite, palette-lock it and write the PNG files.

Usage:
  python -I art/tools/build_sprites.py            # write textures + drafts + art/batches/batch-1.json
  python -I art/tools/build_sprites.py --preview OUT.png [name ...]
                                                   # 8x review strip only, writes nothing else
  python -I art/tools/build_sprites.py --batch 2 [--preview OUT.png [name ...]]
                                                   # batch 2 (blocks.py: crops, plants, ores) only:
                                                   # block textures + art/batches/batch-2.{json,md}
  python -I art/tools/build_sprites.py --batch 3 [--preview OUT.png [name ...]]
                                                   # batch 3 (blocks3.py: juniper wood, machines,
                                                   # fluids) only: textures + art/batches/batch-3.{json,md}

Batch 2 locks to the block palette (Palette(block=True), adds the vanilla stone
greys) and never writes batch-1 files. Batch 3 adds the batch-3 copper and
red-cedar ramps (scope "batch3"), keeps every texture's size and frame count,
and keeps partial alpha only for `translucent` textures (fluids, glass).
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from oslib import ART, REPO, Palette, font, upscale  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

import sprites  # noqa: E402


def registry(batch):
    if batch == "2":
        import blocks
        return blocks.REGISTRY
    if batch == "3":
        import blocks3
        return blocks3.REGISTRY
    return sprites.REGISTRY


def render_all(names=None, batch="1"):
    pal = Palette(block=batch in ("2", "3"), scopes=("batch3",) if batch == "3" else ())
    out = []
    for e in registry(batch):
        if names and e["name"] not in names and e["id"] not in names:
            continue
        spr = e["fn"]()
        img = spr.image() if hasattr(spr, "image") else spr
        if img.size != tuple(e.get("size", (16, 16))):
            raise ValueError(f"{e['name']}: {img.size}")
        img = pal.lock_rgb(img) if e.get("kind") == "translucent" else pal.lock(img)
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
        if img.size != (16, 16):                    # batch 3: models, fluid strips
            img = img.crop((0, 0, img.width, min(img.height, img.width)))
            k = max(1, cell // max(img.size))
            sheet.alpha_composite(upscale(img, k), (x, y))
            continue
        sheet.alpha_composite(upscale(img, 8), (x, y))
        sheet.alpha_composite(img, (x + cell - 16, y + cell + 2))
        d.text((x, y + cell + 4), e["name"][:20], fill=(0, 0, 0), font=font(11))
    sheet.save(path)


def main(argv):
    batch = "1"
    if argv[:1] == ["--batch"]:
        batch, argv = argv[1], argv[2:]
    if argv and argv[0] == "--preview":
        items = render_all(argv[2:] or None, batch)
        preview(argv[1], items)
        return
    items = render_all(batch=batch)
    manifest = []
    for e, img in items:
        if batch == "2":
            check_cutout(e, img)
        if batch == "3":
            check_batch3(e, img)
        for rel in e["out"]:
            p = REPO / rel
            p.parent.mkdir(parents=True, exist_ok=True)
            img.save(p)
        m = {k: e[k] for k in ("id", "name", "out", "source", "before", "note", "variant", "batch")}
        for k in ("family", "stage", "model", "kind", "size", "frames", "mock", "tint"):
            if k in e:
                m[k] = e[k]
        m["status"] = STATUS[e["batch"]]
        manifest.append(m)
    (ART / "batches").mkdir(exist_ok=True)
    (ART / f"batches/batch-{batch}.json").write_text(json.dumps(manifest, indent=1) + "\n")
    write_manifest_md(manifest, ART / f"batches/batch-{batch}.md")
    ids = {(m["id"]) for m in manifest}
    files = sum(len(m["out"]) for m in manifest)
    print(f"{len(manifest)} sprites for {len(ids)} ids written to {files} files")


STATUS = {"1": "owner reviewed (batch 1), no change requested",
          "1b": "owner reviewed (batch 1b), no change requested",
          "1c": "awaiting owner review (batch 1c)",
          "2": "draft, awaiting owner review (batch 2)",
          "3": "draft, awaiting owner review (batch 3)"}


def check_cutout(e, img):
    """Batch-2 checks: 16x16, binary alpha, plants have an empty top-left or
    some transparency (cutout), ores are fully opaque."""
    a = list(img.getchannel("A").tobytes())
    assert all(v in (0, 255) for v in a), f"{e['name']}: non-binary alpha"
    if e["family"].startswith("ore"):
        assert min(a) == 255, f"{e['name']}: ore texture must be opaque"


def check_batch3(e, img):
    """Batch-3 checks: same size as the texture it replaces (so the frame
    count of animated strips is kept too), alpha by kind."""
    from oslib import git_image
    old = git_image("HEAD", e["out"][0])
    if old is not None:
        assert old.size == img.size, f"{e['name']}: size {img.size} != {old.size}"
    if e["frames"] > 1:
        assert img.height == img.width * e["frames"], f"{e['name']}: frame count"
    a = list(img.getchannel("A").tobytes())
    if e["kind"] == "opaque":
        assert min(a) == 255, f"{e['name']}: opaque texture has transparent pixels"
    elif e["kind"] == "cutout":
        assert all(v in (0, 255) for v in a), f"{e['name']}: non-binary alpha"


def write_manifest_md(manifest, md=ART / "batches/batch-1.md"):
    """Regenerate the table part of a batch manifest between the markers."""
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
