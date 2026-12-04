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
       python -I art/tools/contact_sheet.py batch-1c
       python -I art/tools/contact_sheet.py batch-2
       python -I art/tools/contact_sheet.py batch-3

batch-1b shows only the sprites whose `batch` is "1b" (the owner redo
round). Its "before" is the batch-1 version of the same file at
BATCH1_COMMIT, or the original texture when batch 1 did not touch it. Sheet
items get one wide card with their four depletion stages in a row, and the
Dr. Fleur front view is shown before and after the arm change.

batch-1c shows the owner's round-2 changes: every blotter sheet at 8x (the
two owner reference photos as thumbnails beside their sheets), the 16 tab
states of each printed sheet in a row at 4x, and the single tabs and
rolling_paper at 8x and 1x next to their batch-1b version (BATCH1B_COMMIT).
The reference photos are read from REFS and are not copied into the repo.

batch-2 (block textures: crops, plants, ores) writes art/batches/batch-2.png:
one card per plant family with every stage in a row. Per stage: the original
texture (4x and 1x, from git at the merge base), the new texture (8x and 1x)
and a mock in-game render of the block model that uses it (mcrender.py:
cross / crop / custom model JSON, orthographic, no AO or tint). Two-block
plants show the top texture on the grown bottom block, ores a 2x2x2 cluster.

batch-3 (juniper wood, machines, fluids) writes art/batches/batch-3.png: one
card per model family, per texture the original (4x + 1x, big textures
fitted) and the new texture (8x + 1x or fitted), then one mock render per
distinct model set. Entity textures (boat, chest boat, signs) get an
approximate box render. Fluids get one row each: the original frame 0 and
its tinted GUI tank, the new tank, still frames 0/8/16/24, flow frames 0/16
and two frames multiplied by the runtime tint.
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
BATCH1B_COMMIT = "e75e09a0"               # art: batch 1b redo
REFS = Path("/Volumes/SillyM.2/Projects/OrangeSunshine/.superpowers/research/references/blotters")
SHEET_REFS = {"lsd_blotter_sheet": "lsd_bicycle_day_ref.jpg",
              "orangesunshine_blotter_sheet": "orangesunshine_sun_ref.png"}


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
    prev = {"batch-1b": (BATCH1_COMMIT, "batch 1"), "batch-1c": (BATCH1B_COMMIT, "batch 1b")}.get(batch)
    if prev:
        img = git_image(prev[0], entry["out"][0])
        if img is not None:
            return img, prev[1]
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


def sheet_card(entry):
    """A sheet at 8x and 1x, with the owner reference photo beside it."""
    img = Image.open(REPO / entry["out"][0]).convert("RGBA")
    c = Image.new("RGBA", (2 * CW + 12, CH + 40), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), entry["id"], fill=INK, font=font(14))
    c.alpha_composite(tile(img), (10, 28))
    d.text((10 + 16 * K // 2 - 10, 16 * K + 40), "sheet", fill=DIM, font=font(11))
    ref = SHEET_REFS.get(entry["id"])
    if ref and (REFS / ref).exists():
        photo = Image.open(REFS / ref).convert("RGBA")
        photo.thumbnail((16 * K + 30, 16 * K + 30), Image.LANCZOS)
        c.alpha_composite(photo, (TW + 40, 28))
        d.text((TW + 40, 28 + photo.height + 4), f"owner reference: {ref}", fill=DIM, font=font(11))
    else:
        d.text((TW + 40, 60), "no reference photo (own design)", fill=DIM, font=font(12))
    return c


def states_strip(sheet_id, entries, scale=4):
    """All tab states of one printed sheet, 16 -> 1, at `scale`x and 1x."""
    states = sorted((e for e in entries if e["id"] == sheet_id and (e.get("variant") or "").startswith("tabs_")),
                    key=lambda e: -int(e["variant"].split("_")[1]))
    w = 16 * scale + 10
    c = Image.new("RGBA", (len(states) * w + 20, 16 * scale + 70), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), f"{sheet_id}_tabs_16 .. _tabs_1  ({scale}x, 1x below)", fill=INK, font=font(14))
    for i, e in enumerate(states):
        img = Image.open(REPO / e["out"][0]).convert("RGBA")
        x = 10 + i * w
        d.rectangle([x, 28, x + 16 * scale - 1, 28 + 16 * scale - 1], fill=SLOT)
        c.alpha_composite(upscale(img, scale), (x, 28))
        d.rectangle([x, 28 + 16 * scale + 4, x + 17, 28 + 16 * scale + 21], fill=SLOT)
        c.alpha_composite(img, (x + 1, 28 + 16 * scale + 5))
        d.text((x + 22, 28 + 16 * scale + 8), e["variant"].split("_")[1], fill=DIM, font=font(11))
    return c


def main_1c():
    entries = [e for e in json.loads((ART / "batches/batch-1.json").read_text()) if e.get("batch") == "1c"]
    base_ref = merge_base()
    sheets = [e for e in entries if e["id"].endswith("_sheet") and not e.get("variant")]
    printed = [e["id"] for e in sheets if any(x["id"] == e["id"] and x.get("variant") for x in entries)]
    singles = [e for e in entries if not e["id"].endswith("_sheet")]
    pad = 12
    width = 4 * (CW + pad) + pad
    blocks = [("Blotter sheets at 8x and 1x, owner reference photos beside the two printed designs",
               [sheet_card(e) for e in sheets], 2),
              ("Tab states per printed sheet: one tab per use, torn bottom-right first, rows right to left",
               [states_strip(s, entries) for s in printed], 4),
              ("Single tabs and rolling_paper: batch 1b version > batch 1c (8x and 1x)",
               [card(e, base_ref, "batch-1c") for e in singles], 1)]
    height = 70
    for _, cards, span in blocks:
        per_row = 4 // span
        rows = [cards[i:i + per_row] for i in range(0, len(cards), per_row)]
        height += 36 + sum(max(c.height for c in r) + pad for r in rows)
    sheet = Image.new("RGBA", (width, height + 10), BG)
    d = ImageDraw.Draw(sheet)
    d.text((pad, 12), "Orange Sunshine remaster - art batch 1c (owner round 2: blotters, rolling paper) - "
           "awaiting owner review", fill=INK, font=font(20))
    d.text((pad, 40), f"{len(entries)} sprite files. 16x16, light from top-left, locked to "
           "art/palette/os_palette.json. Sheets drawn from scratch in the style of the references "
           "(no tracing, no downscaling).", fill=DIM, font=font(12))
    y = 70
    for title, cards, span in blocks:
        d.text((pad, y + 8), title, fill=(255, 200, 110), font=font(15))
        y += 36
        per_row = 4 // span
        for i in range(0, len(cards), per_row):
            row = cards[i:i + per_row]
            for j, c in enumerate(row):
                sheet.alpha_composite(c, (pad + j * span * (CW + pad), y))
            y += max(c.height for c in row) + pad
    out = ART / "contact-sheets/batch-1c.png"
    sheet.convert("RGB").save(out, optimize=True)
    print(f"{out.relative_to(REPO)}: {sheet.width}x{sheet.height}, {len(sheets)} sheets, "
          f"{len(printed)} state strips, {len(singles)} singles")


# ---------------------------------------------------------------- batch 2

COL = TW + 14                             # one stage column on a batch-2 card
CROSS_VIEW = (-0.2, -0.45, 0.87)          # mock camera directions (mcrender.scene)
DIAG_VIEW = (-0.62, -0.5, 0.6)
FAMILIES = {                              # family: (title, model / blockstate note)
    "cannabis": ("Cannabis (weed_stage0-3, also cannabis_stage0-3)",
                 "cross; ages 3-15 use stage 3; stacks, mock stage 3 shows 2 blocks"),
    "coca": ("Coca", "crop model, ages 0-3"),
    "tobacco": ("Tobacco, bottom block", "cross; ages 3-7 use stage 3"),
    "tobacco_top": ("Tobacco, top block", "cross; mock on a grown bottom block"),
    "coffea": ("Coffea, bottom block",
               "cross; blockstate uses stages 0-3 only (4-7 drawn, see model changes)"),
    "coffea_top": ("Coffea, top block", "cross; mock on a grown bottom block"),
    "hop": ("Hop", "cross, ages 0-3"),
    "jimsonweed": ("Jimsonweed (Datura)", "cross, 8 stages"),
    "belladonna": ("Belladonna, ripe stage", "cross; stages 0-6 reuse jimsonweed textures"),
    "tomatoes": ("Tomatoes, stages 5-7", "cross; stages 0-4 reuse jimsonweed textures"),
    "kratom": ("Kratom", "crop model"),
    "salvia": ("Salvia divinorum", "crop model"),
    "peyote": ("Peyote", "cross (block also has a BER, see model changes)"),
    "san_pedro": ("San Pedro", "mock with the san_pedro_plant models (blockstate uses peyote "
                  "models now); stage 0 is a full segment, stacked below"),
    "morning_glory": ("Morning glory and runner", "cross stages + connection runner (east)"),
    "morning_glory_lattice": ("Morning glory on lattice", "lattice multipart, mock: north + east side"),
    "wine_grape_lattice": ("Wine grape on lattice", "lattice multipart, mock: north + east side"),
    "agave": ("Agave", "agave_stage5 custom model; flower and leaves are not referenced"),
    "ayahuasca": ("Ayahuasca (Banisteriopsis caapi)", "cross"),
    "shrooms": ("Mushrooms", "cross"),
    "cut_poppy": ("Cut poppy", "cross"),
    "ore": ("Ores", "cube_all; mock: 2x2x2 cluster, own stone in the vanilla stone greys"),
}


def mock_items(e):
    """Model placements for the mock render of one batch-2 entry, or None."""
    m, fam, st = e.get("model"), e["family"], e.get("stage")
    if not m:
        return None
    if fam == "ore":
        return [(m, (x, y, z)) for x in (0, 1) for y in (0, 1) for z in (0, 1)]
    if fam in ("tobacco_top", "coffea_top"):
        return [(fam.replace("_top", "_stage3"), (0, 0, 0)), (m, (0, 1, 0))]
    if fam == "cannabis" and st == 3:
        return [(m, (0, 0, 0)), (m, (0, 1, 0))]
    if fam == "san_pedro":
        return [("san_pedro_plant_stage0", (0, 0, 0)), (m, (0, 1, 0))]
    if fam.endswith("_lattice"):
        return [(m, (0, 0, 0), 0), (m, (0, 0, 0), 90)]
    if e.get("variant") == "connection":
        return [("morning_glory_stage_3", (0, 0, 0)), (m, (0, 0, 0))]
    return [(m, (0, 0, 0))]


def mock_label(e):
    m = e.get("model")
    if not m:
        return "no model uses it"
    try:
        par = json.loads((REPO / "common/src/main/resources/assets/orangesunshine/models/block"
                          / f"{m}.json").read_text()).get("parent", "")
    except FileNotFoundError:
        return "model missing"
    base = par.split(":")[-1]
    kind = base.split("/")[-1] if base in ("block/cross", "block/crop", "block/cube_all") else "custom"
    if e["family"].endswith("_lattice"):
        kind += ", approx.: uvlock ignored"
    return f"{m} ({kind})" if len(m) + len(kind) < 29 else kind


def family_card(fam, entries, base_ref):
    import mcrender
    title, note = FAMILIES[fam]
    mocks = []
    for e in entries:
        items = mock_items(e)
        k = 3 if fam == "ore" else 4
        # cross planes read best seen along a block axis (both planes at 45
        # degrees), crop and custom models from the block diagonal
        lab = mock_label(e)
        fwd = CROSS_VIEW if lab == "cross" or lab.endswith("(cross)") else DIAG_VIEW
        mocks.append(mcrender.scene(items, fwd=fwd, k=k, ground=fam != "ore") if items else None)
    mh = max((m.height for m in mocks if m is not None), default=40)
    w = len(entries) * COL + 16
    c = Image.new("RGBA", (max(w, 2 * CW + 12), 28 + 18 + 16 * 4 + 14 + 16 * K + 26 + mh + 30), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), title, fill=INK, font=font(14))
    d.text((c.width - 10, 8), note, fill=DIM, font=font(11), anchor="ra")
    for i, (e, mock) in enumerate(zip(entries, mocks)):
        x = 10 + i * COL
        y = 28
        d.text((x, y), e["name"], fill=INK, font=font(11))
        y += 16
        old = git_image(base_ref, e["before"][1]) if e.get("before") else None
        d.rectangle([x, y, x + 16 * 4 + 7, y + 16 * 4 + 7], fill=SLOT)
        if old is not None:
            o16 = old if old.size == (16, 16) else old.resize((16, 16), Image.NEAREST)
            c.alpha_composite(upscale(o16, 4), (x + 4, y + 4))
            d.rectangle([x + 16 * 4 + 14, y, x + 16 * 4 + 31, y + 17], fill=SLOT)
            c.alpha_composite(o16, (x + 16 * 4 + 15, y + 1))
            d.text((x + 16 * 4 + 14, y + 24), "before" + ("" if old.size == (16, 16) else
                                                          f" ({old.width}x{old.height})"),
                   fill=DIM, font=font(11))
        else:
            d.text((x + 6, y + 30), "no original", fill=(60, 60, 60), font=font(11))
        y += 16 * 4 + 14
        c.alpha_composite(tile(Image.open(REPO / e["out"][0]).convert("RGBA")), (x, y))
        y += 16 * K + 12
        d.text((x, y), e.get("variant") or "", fill=DIM, font=font(11))
        y += 14
        if mock is not None:
            d.rectangle([x, y, x + TW - 8, y + mh + 8], fill=SLOT)
            c.alpha_composite(mock, (x + (TW - 8 - mock.width) // 2, y + mh + 4 - mock.height))
        d.text((x, y + mh + 12), "mock: " + mock_label(e), fill=DIM, font=font(10))
    return c


def main_2():
    entries = json.loads((ART / "batches/batch-2.json").read_text())
    base_ref = merge_base()
    fams = []
    for e in entries:
        if e["family"] not in fams:
            fams.append(e["family"])
    cards = [family_card(f, [e for e in entries if e["family"] == f], base_ref) for f in fams]
    pad = 12
    width = 4 * (CW + pad) + pad
    rows, row, used = [], [], 0          # pack cards left to right
    for c in cards:
        if row and used + c.width + pad > width - pad:
            rows.append(row)
            row, used = [], 0
        row.append(c)
        used += c.width + pad
    rows.append(row)
    height = 76 + sum(max(c.height for c in r) + pad for r in rows)
    sheet = Image.new("RGBA", (width, height + 10), BG)
    d = ImageDraw.Draw(sheet)
    files = sum(len(e["out"]) for e in entries)
    d.text((pad, 12), "Orange Sunshine remaster - art batch 2 (crops, plants, ores) - draft, awaiting owner review",
           fill=INK, font=font(20))
    d.text((pad, 40), f"{len(entries)} sprites written to {files} texture files. Per stage: original 4x + 1x, "
           "new 8x + 1x on slot grey, mock in-game render of the block model (orthographic, no AO or tint). "
           "16x16, cutout alpha 0/255, light from the top-left, locked to art/palette/os_palette.json.",
           fill=DIM, font=font(12))
    y = 70
    for r in rows:
        x = pad
        for c in r:
            sheet.alpha_composite(c, (x, y))
            x += c.width + pad
        y += max(c.height for c in r) + pad
    out = ART / "batches/batch-2.png"
    sheet.convert("RGB").save(out, optimize=True)
    print(f"{out.relative_to(REPO)}: {sheet.width}x{sheet.height}, {len(cards)} family cards, "
          f"{len(entries)} sprites")


# ---------------------------------------------------------------- batch 3

B3_FAMILIES = {                           # family: (title, model / render note)
    "juniper": ("Juniper wood blocks", "logs, planks, leaves (cutout, no colour provider), sapling, "
                "door, trapdoor"),
    "juniper_entity": ("Juniper boat, chest boat, sign, hanging sign",
                       "entity textures (vanilla box UV); mocks are approximate box renders"),
    "drying_table": ("Drying table", "orientable cube: top, side (= front), bottom"),
    "iron_drying_table": ("Iron drying table", "orientable cube; front still uses drying_table_side"),
    "fridge": ("Fridge", "orientable cube; mock shows the front (north)"),
    "compound_extractor": ("Compound extractor", "orientable cube; extractor_front_on is not used"),
    "compound_compressor": ("Compound compressor", "orientable cube"),
    "distillery": ("Distillery", "128x128 UV model, TRANSLUCENT layer; mock: connected + disconnected"),
    "flask": ("Flask", "128x128 UV model, TRANSLUCENT layer"),
    "mixing_table": ("Mixing table", "128x128 UV model, SOLID layer now (see model changes)"),
    "wooden_vat": ("Wooden vat (mash tub)", "128x64, CUTOUT; also mash_tub_edge, placed_drink"),
    "bottle_rack": ("Bottle rack", "64x64 UV model"),
    "tray": ("Tray", "64x64 UV model"),
    "mortar_pestle": ("Mortar and pestle", "uses the top-left 6x6 only"),
    "burner": ("Bunsen burner", "burner_base_top + burner_leg"),
    "lattice": ("Lattice", "cutout; also under the batch-2 grape and morning glory lattices"),
    "rift_jar": ("Rift jar", "not referenced by a model"),
    "glitch": ("Glitch block", "cube_all, emissive"),
}
MOCK_W = 260                               # width of one mock column on a batch-3 card


def fit(img, box, up=True):
    """Nearest-neighbour fit of img into a box x box square (integer scale up,
    scale down for big textures). Animated strips show frame 0."""
    if img.height > img.width * 2:
        img = img.crop((0, 0, img.width, img.width))
    k = max(1, box // max(img.size)) if up else 1
    out = img.resize((img.width * k, img.height * k), Image.NEAREST)
    if max(out.size) > box:
        f = box / max(out.size)
        out = out.resize((max(1, int(out.width * f)), max(1, int(out.height * f))), Image.NEAREST)
    return out


def tile3(img):
    """New texture: 8x (16x16) or fitted into 128 px, plus 1x."""
    if img.size == (16, 16):
        return tile(img)
    t = Image.new("RGBA", (TW, 16 * K + 8), (0, 0, 0, 0))
    d = ImageDraw.Draw(t)
    d.rectangle([0, 0, 16 * K + 7, 16 * K + 7], fill=SLOT)
    big = fit(img, 16 * K)
    t.alpha_composite(big, (4 + (16 * K - big.width) // 2, 4 + (16 * K - big.height) // 2))
    small = fit(img, 17, up=False) if max(img.size) <= 17 else img.crop((0, 0, 16, 16)) if img.height > img.width * 2 else None
    if small is not None:
        d.rectangle([16 * K + 14, 0, 16 * K + 31, 17], fill=SLOT)
        t.alpha_composite(small, (16 * K + 15, 1))
    d.text((6, 16 * K - 10), f"{img.width}x{img.height}" + (" fitted" if img.size != (16, 16) else ""),
           fill=(30, 30, 30), font=font(11))
    return t


def _uv(r, W, H):
    return [r[0] * 16 / W, r[1] * 16 / H, r[2] * 16 / W, r[3] * 16 / H]


def box_element(frm, to, uvbox, W, H, faces=None):
    """Model element for an entity box: faces map box_uv rects (default:
    north = front, south = back, west = left, east = right, up = top,
    down = bottom)."""
    from blocks3 import box_uv
    m = box_uv(*uvbox)
    faces = faces or {"north": "front", "south": "back", "west": "left", "east": "right",
                      "up": "top", "down": "bottom"}
    return {"from": frm, "to": to,
            "faces": {f: {"uv": _uv(m[r], W, H), "texture": "#t"} for f, r in faces.items()
                      if m[r][2] > m[r][0] and m[r][3] > m[r][1]}}


def entity_mock(kind, tex_ref):
    """Approximate box render of an entity texture (boat, chest boat, sign,
    hanging sign) through a throwaway model in mcrender.VANILLA."""
    import mcrender
    W, H = {"boat": (128, 64), "chest_boat": (128, 128), "sign": (64, 32), "hanging_sign": (64, 32)}[kind]
    el = []
    if kind in ("boat", "chest_boat"):
        lying = {"up": "front", "down": "back", "north": "top", "south": "bottom",
                 "west": "left", "east": "right"}
        el.append(box_element([0, 0, 0], [28, 3, 16], (0, 0, 28, 16, 3), W, H, lying))
        el.append(box_element([0, 3, -2], [28, 9, 0], (0, 35, 28, 6, 2), W, H))
        el.append(box_element([0, 3, 16], [28, 9, 18], (0, 43, 28, 6, 2), W, H,
                              {"south": "front", "north": "back", "up": "top", "east": "left",
                               "west": "right"}))
        along_z = {"west": "front", "east": "back", "up": "top", "north": "left", "south": "right"}
        el.append(box_element([-2, 3, -2], [0, 9, 18], (0, 19, 18, 6, 2), W, H, along_z))
        el.append(box_element([28, 3, 0], [30, 9, 16], (0, 27, 16, 6, 2), W, H,
                              {"east": "front", "west": "back", "up": "top", "north": "left",
                               "south": "right"}))
        if kind == "chest_boat":
            el.append(box_element([4, 3, 2], [16, 11, 14], (0, 76, 12, 8, 12), W, H,
                                  {"east": "front", "north": "left", "south": "right", "up": "top",
                                   "west": "back"}))
            el.append(box_element([4, 11, 2], [16, 15, 14], (0, 59, 12, 4, 12), W, H,
                                  {"east": "front", "north": "left", "south": "right", "up": "top",
                                   "west": "back"}))
            el.append(box_element([16, 8, 7], [17, 12, 9], (0, 59, 2, 4, 1), W, H,
                                  {"east": "front", "north": "left", "south": "right", "up": "top"}))
    elif kind == "sign":
        el.append(box_element([-4, 14, 7], [20, 26, 9], (0, 0, 24, 12, 2), W, H))
        el.append(box_element([7, 0, 7], [9, 14, 9], (0, 14, 2, 14, 2), W, H))
    else:
        el.append(box_element([0, 14, 6], [16, 16, 10], (0, 0, 16, 2, 4), W, H))
        el.append(box_element([1, 0, 7], [15, 10, 9], (0, 12, 14, 10, 2), W, H))
        for x in (2, 11):
            el.append(box_element([x, 10, 8], [x + 3, 14, 8], (0, 6, 3, 6, 0), W, H,
                                  {"north": "front", "south": "back"}))
    key = "block/_b3_" + kind
    mcrender.VANILLA[key] = {"textures": {"t": tex_ref}, "elements": el}
    return mcrender.scene([("minecraft:" + key, (0, 0, 0))], k=4, ground=False)


def mock_render(mock, tex_ref):
    import mcrender
    if isinstance(mock, str):
        return entity_mock(mock, tex_ref)
    items = [(m[0], tuple(m[1]), m[2]) if len(m) > 2 else (m[0], tuple(m[1])) for m in mock]
    k = 7
    img = mcrender.scene(items, k=k, ground=False)
    while (img.width > MOCK_W - 12 or img.height > 220) and k > 1:
        k -= 1
        img = mcrender.scene(items, k=k, ground=False)
    if img.width > MOCK_W - 12 or img.height > 220:
        img = fit(img, min(MOCK_W - 12, 220), up=False)
    return img


def b3_card(fam, entries, base_ref):
    title, note = B3_FAMILIES[fam]
    mocks, seen = [], set()
    for e in entries:
        m = e.get("mock")
        if m and repr(m) not in seen:
            seen.add(repr(m))
            ref = "orangesunshine:" + e["out"][0].split("/textures/")[1][:-4]
            mocks.append((m if isinstance(m, str) else " + ".join(sorted({x[0] for x in m})),
                          mock_render(m, ref)))
    mh = max((m.height for _, m in mocks), default=0)
    w = 16 + len(entries) * COL + len(mocks) * MOCK_W
    hgt = 28 + 16 + 16 * 4 + 14 + 16 * K + 40
    c = Image.new("RGBA", (max(w, CW + 12), max(hgt, mh + 64)), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), title, fill=INK, font=font(14))
    d.text((c.width - 10, 8), note, fill=DIM, font=font(11), anchor="ra")
    for i, e in enumerate(entries):
        x, y = 10 + i * COL, 28
        d.text((x, y), e["name"].split("/")[-1], fill=INK, font=font(11))
        y += 16
        old = git_image(base_ref, e["before"][1]) if e.get("before") else None
        d.rectangle([x, y, x + 16 * 4 + 7, y + 16 * 4 + 7], fill=SLOT)
        if old is not None:
            o = fit(old, 16 * 4)
            c.alpha_composite(o, (x + 4 + (64 - o.width) // 2, y + 4 + (64 - o.height) // 2))
            if old.size == (16, 16):
                d.rectangle([x + 16 * 4 + 14, y, x + 16 * 4 + 31, y + 17], fill=SLOT)
                c.alpha_composite(old, (x + 16 * 4 + 15, y + 1))
            d.text((x + 16 * 4 + 14, y + 24), "before" + ("" if old.size == (16, 16) else
                                                          f" ({old.width}x{old.height})"),
                   fill=DIM, font=font(11))
        y += 16 * 4 + 14
        c.alpha_composite(tile3(Image.open(REPO / e["out"][0]).convert("RGBA")), (x, y))
        y += 16 * K + 12
        d.text((x, y), (e.get("variant") or "") + f"  {e['kind']}", fill=DIM, font=font(11))
    x0 = 10 + len(entries) * COL
    for j, (lab, m) in enumerate(mocks):
        x = x0 + j * MOCK_W
        d.rectangle([x, 28, x + MOCK_W - 10, 28 + mh + 8], fill=SLOT)
        c.alpha_composite(m, (x + (MOCK_W - 10 - m.width) // 2, 28 + mh + 4 - m.height))
        d.text((x, 28 + mh + 14), "mock: " + lab[:40], fill=DIM, font=font(10))
    return c


def tinted(img, tint):
    import numpy as np
    a = np.array(img.convert("RGBA")).astype(float)
    t = [int(tint[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    a[..., :3] *= t
    return Image.fromarray(a.round().astype("uint8"), "RGBA")


def tank(still, tint, w=18, h=52):
    """GUI tank mock: the still texture (frame 0) repeated in a dark slot,
    multiplied by the fluid colour (as FluidBoxRenderer does)."""
    fr = tinted(still.crop((0, 0, 16, 16)), tint)
    t = Image.new("RGBA", (w + 2, h + 2), (55, 55, 55, 255))
    inner = Image.new("RGBA", (w, h), (139, 139, 139, 255))
    lay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for yy in range(0, h, 16):
        for xx in range(0, w, 16):
            lay.paste(fr, (xx, h - 16 - yy))
    inner.alpha_composite(lay)
    t.paste(inner, (1, 1))
    return t.resize((t.width * 3, t.height * 3), Image.NEAREST)


def fluid_card(entries, base_ref):
    names = []
    for e in entries:
        n = e["name"].split("/")[-1].rsplit("_", 1)[0]
        if n not in names:
            names.append(n)
    rowh = 170
    width = 10 + 230 + 80 + 4 * 72 + 2 * 72 + 2 * 80 + 40
    c = Image.new("RGBA", (width, 34 + len(names) * rowh), CARD)
    d = ImageDraw.Draw(c)
    d.text((10, 6), "Fluids (block/fluid/*_still 16x512, *_flow 32x1024, 32 frames each)", fill=INK, font=font(14))
    d.text((width - 10, 8), "tank = frame 0 x runtime tint, 3x; frames at 4x (still) / 2x (flow)",
           fill=DIM, font=font(11), anchor="ra")
    for r, n in enumerate(names):
        es = {e["variant"]: e for e in entries if e["name"].split("/")[-1].rsplit("_", 1)[0] == n}
        st, fl = es["still"], es["flow"]
        y = 34 + r * rowh
        new_s = Image.open(REPO / st["out"][0]).convert("RGBA")
        new_f = Image.open(REPO / fl["out"][0]).convert("RGBA")
        old_s = git_image(base_ref, st["before"][1])
        d.text((10, y), f"{n}", fill=INK, font=font(13))
        d.text((10, y + 18), f"tint {st['tint']}", fill=DIM, font=font(11))
        x = 10
        # before: frame 0 at 4x and its tank
        if old_s is not None:
            c.alpha_composite(Image.new("RGBA", (72, 72), SLOT), (x, y + 36))
            c.alpha_composite(old_s.crop((0, 0, 16, 16)).resize((64, 64), Image.NEAREST), (x + 4, y + 40))
            c.alpha_composite(tank(old_s, st["tint"]), (x + 80, y + 4))
            d.text((x, y + 112), "before + tank", fill=DIM, font=font(11))
        x = 10 + 230
        c.alpha_composite(tank(new_s, st["tint"]), (x, y + 4))
        d.text((x, y + 172 - 14), "tank", fill=DIM, font=font(11))
        x += 80
        for i, t in enumerate((0, 8, 16, 24)):
            c.alpha_composite(Image.new("RGBA", (72, 72), SLOT), (x + i * 72, y + 4))
            c.alpha_composite(new_s.crop((0, t * 16, 16, t * 16 + 16)).resize((64, 64), Image.NEAREST),
                              (x + i * 72 + 4, y + 8))
            d.text((x + i * 72, y + 80), f"still f{t}", fill=DIM, font=font(10))
        x += 4 * 72
        for i, t in enumerate((0, 16)):
            c.alpha_composite(Image.new("RGBA", (72, 72), SLOT), (x + i * 72, y + 4))
            c.alpha_composite(new_f.crop((0, t * 32, 32, t * 32 + 32)).resize((64, 64), Image.NEAREST),
                              (x + i * 72 + 4, y + 8))
            d.text((x + i * 72, y + 80), f"flow f{t}", fill=DIM, font=font(10))
        for i, t in enumerate((0, 16)):          # tinted frames
            c.alpha_composite(tinted(new_s.crop((0, t * 16, 16, t * 16 + 16)), st["tint"])
                              .resize((64, 64), Image.NEAREST), (x - 4 * 72 + i * 72 + 4, y + 96))
            d.text((x - 4 * 72 + i * 72, y + 162), f"x tint f{t}", fill=DIM, font=font(10))
    return c


def main_3():
    entries = json.loads((ART / "batches/batch-3.json").read_text())
    base_ref = merge_base()
    fams = []
    for e in entries:
        if e["family"] not in fams:
            fams.append(e["family"])
    cards = [b3_card(f, [e for e in entries if e["family"] == f], base_ref) for f in fams if f != "fluid"]
    cards.append(fluid_card([e for e in entries if e["family"] == "fluid"], base_ref))
    pad = 12
    width = max(4 * (CW + pad) + pad, max(c.width for c in cards) + 2 * pad)
    rows, row, used = [], [], 0
    for c in cards:
        if row and used + c.width + pad > width - pad:
            rows.append(row)
            row, used = [], 0
        row.append(c)
        used += c.width + pad
    rows.append(row)
    height = 76 + sum(max(c.height for c in r) + pad for r in rows)
    sheet = Image.new("RGBA", (width, height + 10), BG)
    d = ImageDraw.Draw(sheet)
    d.text((pad, 12), "Orange Sunshine remaster - art batch 3 (juniper wood, machines, fluids) - draft, "
           "awaiting owner review", fill=INK, font=font(20))
    d.text((pad, 40), f"{len(entries)} textures. Per texture: original 4x + 1x (big textures fitted), new 8x + 1x "
           "(big textures fitted, frame 0 of animations), and a mock render of the model (orthographic, no AO, "
           "tint or translucency: alpha is cut at 128). Locked to art/palette/os_palette.json (batch3 scope).",
           fill=DIM, font=font(12))
    y = 70
    for r in rows:
        x = pad
        for c in r:
            sheet.alpha_composite(c, (x, y))
            x += c.width + pad
        y += max(c.height for c in r) + pad
    out = ART / "batches/batch-3.png"
    sheet.convert("RGB").save(out, optimize=True)
    print(f"{out.relative_to(REPO)}: {sheet.width}x{sheet.height}, {len(cards)} cards, {len(entries)} textures")


def main(batch="batch-1"):
    if batch == "batch-3":
        return main_3()
    if batch == "batch-2":
        return main_2()
    if batch == "batch-1b":
        return main_1b()
    if batch == "batch-1c":
        return main_1c()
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
