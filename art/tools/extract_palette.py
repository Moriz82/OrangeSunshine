"""Extract the Orange Sunshine palette from the ORIGINAL textures.

Sources (read with `git show`, nothing is checked out):
  origin/1.16.5  src/main/resources/assets/orangesunshine/textures/{item,block}
  origin/1.12.2  src/main/resources/assets/orangesunshine/textures/{items,blocks}
Excluded: 1.12.2 `mod/` (ported Psychedelicraft art), GUIs, entity skins,
and the two oversized photo-like originals (cake_bar 448^2, codeine 320^2).

Method: every opaque pixel is counted, weighted k-means in CIE Lab picks
K cluster centres, each centre snaps to the nearest colour that really
occurs in the originals, near-duplicates (dE < 3.5) merge. Colours are then
grouped into hue families and sorted dark to light (ramps).

A few documented extensions are appended when the originals have no colour
for an approved real-world product (see EXTENSIONS). They are marked
"source": "extension" in the json. BLOCK_EXTENSIONS (vanilla stone greys for
ore bases) also carry "scope": "block" and are only used by block textures.

Usage: python -I art/tools/extract_palette.py [K]
"""
from __future__ import annotations

import colorsys
import json
import sys
from io import BytesIO

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, __import__("os").path.dirname(__file__))
from oslib import ART, LEGACY_TEX, font, git_blob, git_ls, hex2rgb, rgb2hex, srgb_to_lab  # noqa: E402

SOURCES = [
    ("origin/1.16.5", LEGACY_TEX + "/item"),
    ("origin/1.16.5", LEGACY_TEX + "/block"),
    ("origin/1.12.2", LEGACY_TEX + "/items"),
    ("origin/1.12.2", LEGACY_TEX + "/blocks"),
]
SKIP = {"cake_bar.png", "codeine.png"}

# Real-product colours the originals do not contain. Keep this list short.
EXTENSIONS = {
    "#ef8fb4": "2C-B pink tablet (approved: '2C-B Pills (pink)')",
    "#c95f8c": "2C-B pink tablet shadow",
    "#3f7fd0": "clipboard / prescription blue (Dr. Fleur, PERC-30 'M 30' blue)",
    "#a9c8ea": "Dr. Fleur shirt light blue",
}

# Block-only extensions (art batch 2). The four vanilla stone greys: the
# original psych_ore is drawn on exactly these, but k-means merged them into
# #737373 / #868686. Ore textures need them unmerged so the stone base matches
# the stone around the ore. Stored with "scope": "block" and left out of the
# ramps: Palette() ignores them (item sprites lock as before), Palette(block=True)
# adds them.
BLOCK_EXTENSIONS = {
    "#686868": "stone grey, darkest (vanilla stone, original psych_ore)",
    "#747474": "stone grey, dark (vanilla stone, original psych_ore)",
    "#7f7f7f": "stone grey, base (vanilla stone, original psych_ore)",
    "#8f8f8f": "stone grey, light (vanilla stone, original psych_ore)",
}


def collect():
    counts: dict[tuple, int] = {}
    files = []
    for ref, path in SOURCES:
        for p in git_ls(ref, path):
            if p.rsplit("/", 1)[-1] in SKIP:
                continue
            img = Image.open(BytesIO(git_blob(ref, p))).convert("RGBA")
            if img.width > 64 or img.height > 64:
                continue
            files.append(f"{ref}:{p}")
            a = np.array(img).reshape(-1, 4)
            for c in a[a[:, 3] >= 128][:, :3].tolist():
                t = tuple(c)
                counts[t] = counts.get(t, 0) + 1
    return counts, files


def kmeans(lab, w, k, iters=40, seed=7):
    rng = np.random.default_rng(seed)
    # k-means++ init, weighted
    idx = [int(rng.choice(len(lab), p=w / w.sum()))]
    for _ in range(k - 1):
        d = np.min(((lab[:, None, :] - lab[idx][None]) ** 2).sum(-1), axis=1) * w
        idx.append(int(rng.choice(len(lab), p=d / d.sum())))
    cen = lab[idx].copy()
    for _ in range(iters):
        lbl = ((lab[:, None, :] - cen[None]) ** 2).sum(-1).argmin(1)
        for j in range(k):
            m = lbl == j
            if m.any():
                cen[j] = (lab[m] * w[m, None]).sum(0) / w[m].sum()
    return cen, lbl


def family(rgb):
    r, g, b = [v / 255 for v in rgb]
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    hd = h * 360
    chroma = max(r, g, b) - min(r, g, b)
    if chroma < 0.09:
        return "neutral"
    if (hd < 50 or hd >= 345) and l < 0.42 and chroma < 0.45:
        return "brown"
    if hd >= 345 or hd < 15:
        return "red"
    if hd < 45:
        return "orange"
    if hd < 70:
        return "yellow"
    if hd < 165:
        return "green"
    if hd < 250:
        return "blue"
    if hd < 300:
        return "purple"
    return "pink"


def main(k=120):
    counts, files = collect()
    cols = np.array(list(counts.keys()), dtype=np.float64)
    w = np.array(list(counts.values()), dtype=np.float64)
    lab = srgb_to_lab(cols)
    cen, lbl = kmeans(lab, np.sqrt(w), k)   # sqrt: rare accent colours still count
    picked = {}
    for j in range(k):
        m = lbl == j
        if not m.any():
            continue
        sub = np.where(m)[0]
        best = sub[((lab[sub] - cen[j]) ** 2).sum(-1).argmin()]
        picked[tuple(int(v) for v in cols[best])] = int(w[m].sum())
    # anchors: k-means averages away the extremes, keep the real lightest and
    # darkest original colours (glints and deepest shadows)
    lum = cols @ np.array([0.299, 0.587, 0.114])
    for i in (int(lum.argmax()), int(lum.argmin())):
        picked.setdefault(tuple(int(v) for v in cols[i]), int(w[i]))
    # merge near duplicates
    final: list[tuple[tuple, int]] = []
    for c, n in sorted(picked.items(), key=lambda t: -t[1]):
        cl = srgb_to_lab(np.array(c, dtype=np.float64))
        dup = None
        for i, (f, fn) in enumerate(final):
            if np.sqrt(((srgb_to_lab(np.array(f, dtype=np.float64)) - cl) ** 2).sum()) < 3.5:
                dup = i
                break
        if dup is None:
            final.append((c, n))
        else:
            final[dup] = (final[dup][0], final[dup][1] + n)
    colors = [{"hex": rgb2hex(c), "family": family(c), "pixels": n, "source": "original"} for c, n in final]
    for h, why in EXTENSIONS.items():
        colors.append({"hex": h, "family": family(hex2rgb(h)), "pixels": 0, "source": "extension", "why": why})
    order = ["neutral", "brown", "red", "orange", "yellow", "green", "blue", "purple", "pink"]
    colors.sort(key=lambda c: (order.index(c["family"]),
                               float(srgb_to_lab(np.array(hex2rgb(c["hex"]), dtype=np.float64))[0])))
    ramps = {f: [c["hex"] for c in colors if c["family"] == f] for f in order}
    for h, why in BLOCK_EXTENSIONS.items():
        colors.append({"hex": h, "family": family(hex2rgb(h)), "pixels": 0, "source": "extension",
                       "scope": "block", "why": why})
    data = {
        "name": "Orange Sunshine original palette",
        "method": f"weighted k-means (k={k}, sqrt pixel weights) in CIE Lab, centres snapped to real original colours, dE<3.5 merged",
        "light_direction": "top-left",
        "source_files": len(files),
        "sources": [f"{r}:{p}" for r, p in SOURCES],
        "excluded": ["1.12.2 textures/mod (Psychedelicraft port)", "cake_bar.png 448^2", "codeine.png 320^2", "GUI and entity textures"],
        "colors": colors,
        "ramps": ramps,
        "block_ramps": {"stone": list(BLOCK_EXTENSIONS)},
    }
    out = ART / "palette"
    out.mkdir(parents=True, exist_ok=True)
    (out / "os_palette.json").write_text(json.dumps(data, indent=1) + "\n")
    swatch(data, out / "os_palette.png")
    print(f"{len(files)} source textures, {len(counts)} unique colours -> {len(colors)} palette colours")


def swatch(data, path):
    sw, pad, lab_w = 22, 4, 70
    rows = {f: v for f, v in data["ramps"].items() if v}
    rows.update({f"{f} (block)": v for f, v in data.get("block_ramps", {}).items()})
    fams = list(rows)
    width = lab_w + max(len(rows[f]) for f in fams) * (sw + 2) + pad * 2
    img = Image.new("RGBA", (width, len(fams) * (sw + 14) + 26), (32, 30, 28, 255))
    d = ImageDraw.Draw(img)
    d.text((pad, 4), "Orange Sunshine palette (from 1.16.5 + 1.12.2 originals; * = extension, "
           "(block) = ore textures only)", fill=(240, 230, 210), font=font(11))
    ext = {c["hex"] for c in data["colors"] if c["source"] == "extension"}
    for r, f in enumerate(fams):
        y = 24 + r * (sw + 14)
        d.text((pad, y + 5), f, fill=(240, 230, 210), font=font(11))
        for i, h in enumerate(rows[f]):
            x = lab_w + i * (sw + 2)
            d.rectangle([x, y, x + sw - 1, y + sw - 1], fill=hex2rgb(h))
            if h in ext:
                d.text((x + 7, y + sw), "*", fill=(255, 200, 80), font=font(10))
    img.save(path)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 120)
