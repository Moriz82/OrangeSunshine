"""Batch-3 textures: juniper wood set, machines and utility blocks, fluids.

Same conventions as blocks.py: every texture is drawn as code, palette-locked
by build_sprites.py (`--batch 3`: block palette plus the batch-3 copper and
red-cedar ramps, see extract_palette.BATCH3_EXTENSIONS) and written under the
file name the current model references. File names, sizes, frame counts and
.mcmeta files stay as they are. Nothing here touches disk.

Texture kinds (`kind`, checked by build_sprites.py):
  opaque       every pixel alpha 255 (full cubes, cube_all / orientable)
  cutout       alpha 0 or 255 only (leaves, doors, plants, lattice, models)
  translucent  partial alpha allowed: fluids (alpha as the originals) and the
               glass of the TRANSLUCENT-layer distillery and flask (and the
               mixing-table beaker, see batch-3.md)

UV-mapped model textures (distillery, flask, mixing table, mash tub, bottle
rack, tray, mortar, burner) are painted face by face: `faces()` reads the
block model JSON and returns every face's pixel rectangle, so the drawing
follows the model UVs exactly. Entity textures (boat, sign) use the vanilla
box-UV layout (`box_uv`).

Registry entry fields (as blocks.py, plus):
  size     texture size (w, h); animated textures: the whole strip
  kind     opaque / cutout / translucent
  frames   animation frame count (1 for still textures)
  mock     mock render: list of [model, [bx, by, bz], y rotation] or a
           special key ("boat", "chest_boat", "sign", "hanging_sign", "fluid")
  tint     fluids: the fluid colour the GUI multiplies the texture with
"""
from __future__ import annotations

import json
import math

import numpy as np
from PIL import Image

from blocks import rng
from oslib import REPO, Sprite, git_image, hex2rgb
from sprites import C

ASSETS = "common/src/main/resources/assets/orangesunshine/"
TEX = ASSETS + "textures/"
REGISTRY: list[dict] = []


def tex(path, id, family, source, note, kind, size=(16, 16), mock=None, variant=None, frames=1,
        tint=None, order=None):
    """Register fn as textures/<path>.png."""
    def deco(fn):
        out = TEX + path + ".png"
        REGISTRY.append(dict(id=id, name=path.removeprefix("block/"), out=[out], source=source,
                             before=("BASE", out), note=note, variant=variant, batch="3", fn=fn,
                             family=family, kind=kind, size=list(size), frames=frames, mock=mock,
                             tint=tint))
        return fn
    return deco


def original(path):
    """The texture this batch replaces (merge base of HEAD and remaster, so
    the drawing code never reads its own output)."""
    from contact_sheet import merge_base
    return git_image(merge_base(), TEX + path + ".png")


def to_img(s):
    return s.image() if hasattr(s, "image") else s


# ======================================================================
#  colours
# ======================================================================
def ramp(*hexes):
    return [C(h) for h in hexes]


# juniper bark: dark furrow .. weathered grey-tan
BARK = ramp("#2c1b09", "#402810", "#563f28", "#5c3132", "#6b5235", "#926248", "#8c6f5b", "#a1917a")
# red-cedar heartwood (planks, doors, boat, sign): seam, shadow, base, lit, highlight
CEDAR = ramp("#5c3132", "#926248", "#b18167", "#c7926d", "#dd9e7b")
SAPWOOD = ramp("#b4905a", "#d2b492", "#d5c5b1", "#dfcfc7")
# juniper foliage: blue-green scale leaves, darkest .. glaucous light
JUNI = ramp("#0c2715", "#1b3624", "#2f4a38", "#425d4b", "#5d7866", "#829d8b")
BERRY = ramp("#27014a", "#4e487f", "#6797c7", "#9a9aa8", "#c3d9de")
# oak-like workshop wood (drying table, mash tub, chest)
OAK = ramp("#402810", "#684e21", "#805c36", "#9e7143", "#b4905a", "#d2b492")
DARKWOOD = ramp("#2c1b09", "#402810", "#563f28", "#6b5235", "#805c36")
COPPER = ramp("#672a11", "#8e4818", "#b25a1e", "#d36b24", "#e8925a", "#f3c4ac")
STEEL = ramp("#2c2c2c", "#44413f", "#5a595a", "#737373", "#868686", "#9a9aa8", "#b5b5b2",
             "#cdcdcd", "#efebea")
IRON = ramp("#121212", "#2c2c2c", "#44413f", "#5a595a", "#737373")
ENAMEL = ramp("#9a9aa8", "#b5b5b2", "#c6c6ce", "#cdcdcd", "#efebea", "#ffffff")
VIOLET = ramp("#1d0036", "#27014a", "#360066", "#490188", "#5503a1", "#6802c4", "#8504fa", "#b009fb")
BRASS = ramp("#684e21", "#a47518", "#c18714", "#d89410", "#eee3ab")
GLASS = ramp("#6797c7", "#a9c8ea", "#b7d0ea", "#c3d9de", "#efebea", "#ffffff")
BLUE = ramp("#3051bb", "#3f7fd0", "#5172d7", "#5d8fde")
W = C("#ffffff")


def lerp_ramp(r, t):
    """Pick from a ramp by t in 0..1 (clamped)."""
    t = min(1.0, max(0.0, t))
    return r[min(len(r) - 1, int(t * len(r)))]


def periodic_noise(w, h, seed, octaves=((2, 1.0), (4, 0.5), (8, 0.25)), stretch=(1, 1)):
    """Tileable value noise in 0..1 built from integer-frequency waves."""
    r = rng(seed)
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    v = np.zeros((h, w))
    for f, a in octaves:
        for _ in range(3):
            kx = r.randint(0, f) * stretch[0]
            ky = r.randint(0, f) * stretch[1]
            if kx == 0 and ky == 0:
                kx = 1
            ph = r.random() * 2 * math.pi
            v += a * np.cos(2 * math.pi * (kx * xx / w + ky * yy / h) + ph)
    v -= v.min()
    return v / max(1e-9, v.max())


# ======================================================================
#  Juniper wood set
# ======================================================================
DOOR_MOCK = [["juniper_door_bottom_left", [0, 0, 0]], ["juniper_door_top_left", [0, 1, 0]]]
JUNIPER_MOCK = {"juniper_log": [["juniper_log", [0, 0, 0]], ["juniper_log", [0, 1, 0]]]}


def bark(seed=4):
    """Juniper bark: long narrow fibrous strips that overlap like shingles
    (each strip segment starts lit under the dark, lifted end of the one
    above), reddish-brown and grey weathered tones, dark furrows. Tiles both
    ways."""
    r = rng(seed)
    s = Sprite()
    widths = [2, 3, 2, 1, 3, 2, 3]
    tones = [(3, 5), (4, 5), (3, 5), (2, 4), (4, 6), (3, 5), (4, 5)]   # (base, lit) BARK indices
    x0 = 0
    for i, wd in enumerate(widths):
        base, lit = tones[i]
        breaks = sorted(r.sample(range(16), r.randint(1, 3)))
        for y in range(16):
            seg = sum(1 for b in breaks if b <= y)
            b_tone = base if seg % 2 == 0 else (base + 1 if base < 4 else 2)
            top = y in breaks                          # first row of a segment: lit
            end = (y + 1) % 16 in breaks               # last row: lifted, shadowed end
            for k in range(wd):
                c = BARK[b_tone]
                if k == 0 and wd > 1:
                    c = BARK[lit]
                elif k == wd - 1 and wd > 2:
                    c = BARK[max(1, b_tone - 1)]
                if top and k == 0:
                    c = BARK[lit] if lit != 6 else BARK[7]
                if end and k == wd - 1:
                    c = BARK[0]
                elif end and k == 0:
                    c = BARK[1]
                s.put((x0 + k) % 16, y, c)
        x0 += wd
        if i % 2 == 1 or wd == 3:                      # furrow after some strips
            for y in range(16):
                if s.get((x0 - 1) % 16, y) not in (BARK[0], BARK[1]) and (y * 7 + i) % 5:
                    s.put((x0 - 1) % 16, y, BARK[1] if y % 3 else BARK[0])
    for _ in range(14):                                # fibre dashes
        x, y = r.randint(0, 15), r.randint(0, 15)
        for k in range(r.randint(2, 3)):
            c = s.get(x, (y + k) % 16)
            if c in (BARK[3], BARK[4]):
                s.put(x, (y + k) % 16, BARK[2])
    return s


@tex("block/juniper_log", "juniper_log", "juniper", "refined original",
     "Juniper bark: long narrow fibrous strips in reddish-brown with grey weathered ridges, dark "
     "furrows between them and a few lifted strip ends (the shaggy, peeling bark of Juniperus). "
     "Tiles in both directions (log side and juniper_wood).",
     "opaque", mock=[["juniper_log", [0, 0, 0]], ["juniper_log", [0, 1, 0]]])
def juniper_log():
    return bark()


def lobe_rho(x, y, lobes=0.2):
    """Normalised radius of the 4-lobed (fluted) trunk section of the
    original: 1.0 at the rim, lobes towards the corners, notches at the
    middle of each edge."""
    dx, dy = x + 0.5 - 8, y + 0.5 - 8
    d = math.hypot(dx, dy)
    th = math.atan2(dy, dx)
    rim = 8.3 * (1 - lobes * math.cos(4 * th)) + 0.55 * math.sin(3 * th + 0.7)
    if x in (0, 15) or y in (0, 15):
        return max(1.01, d / rim)
    return d / rim


def log_top(outer, sap, heart, rings, pith, seed=5, dry=False):
    """End grain of the fluted juniper trunk: outer (bark or stripped
    surface) in the corner notches, a cream sapwood band, red-cedar
    heartwood with growth rings, a dark pith."""
    r = rng(seed)
    s = Sprite()
    for y in range(16):
        for x in range(16):
            rho = lobe_rho(x + 0.4, y + 0.3) if x not in (0, 15) and y not in (0, 15) else 2.0
            if rho > 1.0:
                c = outer[(x * 3 + y * 5 + r.randint(0, 2)) % len(outer)]
            elif rho > 0.8:
                c = sap[1] if rho < 0.9 else sap[0]
                if (x + y) % 4 == 0 and rho < 0.9:
                    c = sap[0]
            else:
                ring = int(rho * 6.5 + 0.3 * math.sin(math.atan2(y - 8, x - 8) * 3))
                c = heart[1] if ring % 2 else heart[2]
                if ring in rings:
                    c = heart[0]
            if rho < 0.12:
                c = pith
            s.put(x, y, c)
    if dry:                                        # radial drying checks
        for x, y in ((8, 2), (8, 3), (12, 9), (13, 9), (4, 11)):
            s.put(x, y, heart[0])
    return s


@tex("block/juniper_log_top", "juniper_log", "juniper", "refined original",
     "Log end: the 4-lobed fluted juniper trunk of the original, dark shaggy bark in the corner "
     "notches, a thin cream sapwood band, pink-red heartwood with growth rings and a dark pith.",
     "opaque", variant="top", mock=[["juniper_log", [0, 0, 0]], ["juniper_log", [0, 1, 0]]])
def juniper_log_top():
    return log_top([BARK[1], BARK[2], BARK[4], BARK[3]], SAPWOOD,
                   [CEDAR[1], CEDAR[2], CEDAR[3]], {2, 4}, BARK[2])


def stripped_wood(seed=8, pale=False):
    """Peeled juniper: fluted surface with reddish heartwood and cream
    sapwood streaks along a slightly twisting grain. Tiles both ways."""
    r = rng(seed)
    s = Sprite()
    base = [CEDAR[1], CEDAR[2], CEDAR[3]] if not pale else [SAPWOOD[0], SAPWOOD[1], SAPWOOD[2]]
    flute = [0, 0, 1, 1, 2, 2, 2, 1, 0, 0, 1, 2, 2, 1, 1, 0]          # broad flute shading per column

    def tw(y):                                                         # gentle periodic grain twist
        return int(round(0.8 * math.sin(2 * math.pi * y / 16)))
    for y in range(16):
        for x in range(16):
            c = base[flute[(x + tw(y)) % 16]]
            s.put(x, y, c)
    for x0 in (3, 11):                                                 # flute grooves
        for y in range(16):
            s.put((x0 + tw(y)) % 16, y, CEDAR[0] if not pale else CEDAR[1])
    for x0, y0, ln in ((6, 0, 9), (14, 5, 7), (1, 9, 6), (9, 12, 8)):      # sapwood streaks
        for k in range(ln):
            y = (y0 + k) % 16
            s.put((x0 + tw(y)) % 16, y, SAPWOOD[1] if not pale else SAPWOOD[3])
    for _ in range(18):                                                # fibre dashes
        x, y = r.randint(0, 15), r.randint(0, 15)
        for k in range(r.randint(2, 3)):
            yy = (y + k) % 16
            c = s.get(x, yy)
            if c in base:
                s.put(x, yy, base[max(0, base.index(c) - 1)])
    return s


@tex("block/stripped_juniper_log", "stripped_juniper_log", "juniper", "refined original",
     "Peeled juniper wood: was flat dark brown, now the real colour of stripped juniper (red-cedar "
     "heartwood with cream sapwood streaks), fluted along a slightly twisting grain. Also the "
     "stripped wood block and the hanging-sign particle.",
     "opaque", mock=[["stripped_juniper_log", [0, 0, 0]]])
def stripped_juniper_log():
    return stripped_wood()


@tex("block/stripped_juniper_log_top", "stripped_juniper_log", "juniper", "refined original",
     "End grain without bark: the same lobed section, the corner notches now show the peeled "
     "surface, cream sapwood band, heartwood rings, pith.",
     "opaque", variant="top", mock=[["stripped_juniper_log", [0, 0, 0]]])
def stripped_juniper_log_top():
    return log_top([CEDAR[1], CEDAR[2], CEDAR[1]], SAPWOOD,
                   [CEDAR[1], CEDAR[2], CEDAR[3]], {2, 4}, CEDAR[0])


@tex("block/pale_stripped_juniper_log_top", "stripped_juniper_log", "juniper", "refined original",
     "Not referenced by any model. Kept as the paler, seasoned variant of the stripped end grain: "
     "faded heartwood, radial drying checks.",
     "opaque", variant="unused")
def pale_stripped_juniper_log_top():
    return log_top([SAPWOOD[0], SAPWOOD[1], SAPWOOD[0]], [SAPWOOD[1], SAPWOOD[2], SAPWOOD[3]],
                   [CEDAR[2], CEDAR[3], CEDAR[4]], {2, 4}, CEDAR[1], dry=True)


def planks(wood=CEDAR, seed=21, joints=((10,), (4, 13), (7,), (2, 11)), streak=1):
    """Vanilla plank layout: four 4-px boards, a dark seam under each,
    staggered butt joints, long grain lines, one sapwood streak and a knot."""
    r = rng(seed)
    seam, dark, base, lit, hi = wood
    s = Sprite()
    for b in range(4):
        y0 = b * 4
        for y in range(y0, y0 + 4):
            for x in range(16):
                c = base
                if y == y0:
                    c = lit
                if y == y0 + 3:
                    c = seam
                s.put(x, y, c)
        for jx in joints[b]:                       # butt joint: dark end, lit start
            for y in range(y0, y0 + 3):
                s.put(jx, y, seam)
                s.put((jx + 1) % 16, y, lit)
        for _ in range(5):                         # grain lines
            y = y0 + r.randint(0, 2)
            x = r.randint(0, 15)
            for k in range(r.randint(3, 7)):
                xx = (x + k) % 16
                if s.get(xx, y) in (base, lit):
                    s.put(xx, y, dark)
        for _ in range(2):
            y = y0 + r.randint(0, 2)
            x = r.randint(0, 15)
            for k in range(r.randint(2, 4)):
                xx = (x + k) % 16
                if s.get(xx, y) in (base, lit):
                    s.put(xx, y, hi)
    if streak is not None:                         # sapwood streak on one board
        y0 = streak * 4
        for x in range(1, 7):
            s.put(x, y0 + 1, SAPWOOD[1])
        s.put(7, y0 + 1, SAPWOOD[0])
    s.put(12, 9, seam); s.put(13, 9, dark); s.put(11, 9, dark); s.put(12, 10, dark)   # small knot
    return s


@tex("block/juniper_planks", "juniper_planks", "juniper", "refined original",
     "Red-cedar planks (juniper heartwood is pink-red): the original salmon colour kept, vanilla "
     "four-board layout with dark seams, staggered butt joints, long grain, one cream sapwood "
     "streak and a small knot.",
     "opaque", mock=[["juniper_planks", [0, 0, 0]], ["juniper_planks", [1, 0, 0]]])
def juniper_planks():
    return planks()


def foliage(seed, holes=0.24):
    """Juniper spray foliage for the vanilla leaves cube: dense tufts of
    blue-green scale leaves with transparent gaps (cutout), lit from the
    top-left, fine dark scale texture inside the tufts."""
    n = periodic_noise(16, 16, seed, octaves=((3, 0.7), (6, 1.0), (8, 0.8)))
    cut = np.quantile(n, holes)
    filled = n >= cut
    s = Sprite()
    r = rng(seed + 1)
    for y in range(16):
        for x in range(16):
            if not filled[y, x]:
                continue
            up = not filled[(y - 1) % 16, x]
            lf = not filled[y, (x - 1) % 16]
            dn = not filled[(y + 1) % 16, x]
            rt = not filled[y, (x + 1) % 16]
            depth = n[y, x]
            c = JUNI[3] if depth > 0.62 else JUNI[2]
            if up or lf:
                c = JUNI[5] if (up and lf) else JUNI[4]
            elif dn or rt:
                c = JUNI[1]
            elif (x * 7 + y * 3 + r.randint(0, 3)) % 6 == 0:
                c = JUNI[1]                            # scale texture
            elif (x + 2 * y) % 7 == 0:
                c = JUNI[4]
            s.put(x, y, c)
    for _ in range(9):                             # lit spray tips (short diagonal branchlets)
        x, y = r.randint(0, 15), r.randint(0, 15)
        for k in range(3):
            xx, yy = (x + k) % 16, (y - k) % 16
            if s.get(xx, yy) is not None:
                s.put(xx, yy, JUNI[5] if k == 2 else JUNI[4])
    return s


@tex("block/juniper_leaves", "juniper_leaves", "juniper", "refined original",
     "Juniper foliage: dense sprays of tiny blue-green scale leaves (was plain dark green), lit "
     "top-left, small cutout gaps like vanilla leaves. Full colour: the leaves "
     "model has tintindex 0, but no block colour provider is registered, so the tint is white.",
     "cutout", mock=[["juniper_leaves", [0, 0, 0]], ["juniper_leaves", [1, 0, 0]]])
def juniper_leaves():
    return foliage(31)


def berry(s, x, y, big=True):
    """Juniper 'berry' (seed cone): dark blue with a pale waxy bloom."""
    if big:
        s.put(x, y, BERRY[3]); s.put(x + 1, y, BERRY[2])
        s.put(x, y + 1, BERRY[2]); s.put(x + 1, y + 1, BERRY[1])
        if s.get(x + 1, y + 2) is not None:
            s.put(x + 1, y + 2, JUNI[0])
    else:
        s.put(x, y, BERRY[2])


@tex("block/fruiting_juniper_leaves", "fruiting_juniper_leaves", "juniper", "refined original",
     "The same foliage with juniper 'berries' (fleshy seed cones): dark blue with a pale powdery "
     "bloom, 2x2 and single, scattered in the sprays.",
     "cutout", mock=[["fruiting_juniper_leaves", [0, 0, 0]], ["juniper_leaves", [1, 0, 0]]])
def fruiting_juniper_leaves():
    s = foliage(31)
    for x, y, big in ((2, 2, True), (9, 3, True), (13, 8, True), (4, 11, True), (10, 12, True),
                      (6, 6, True), (14, 1, False), (1, 7, False), (12, 14, False), (8, 9, False)):
        if s.get(x, y) is not None:
            berry(s, x % 15, y % 15, big)
    return s


@tex("block/juniper_sapling", "juniper_sapling", "juniper", "refined original",
     "Young juniper: the original windswept silhouette (curved reddish trunk, wide flat crown) "
     "kept, the crown redrawn as tufts of blue-green scale-leaf sprays with lit tops.",
     "cutout", mock=[["juniper_sapling", [0, 0, 0]]])
def juniper_sapling():
    org = original("block/juniper_sapling")
    s = Sprite()
    trunk = set()
    for y in range(16):
        for x in range(16):
            r, g, b, a = org.getpixel((x, y))
            if a < 128:
                continue
            if r > g and y >= 8:
                trunk.add((x, y))
            s.put(x, y, JUNI[2])
    for (x, y) in trunk:
        left = (x - 1, y) not in trunk
        s.put(x, y, BARK[5] if left else BARK[3])
    crown = [(x, y) for (x, y) in s.filled() if (x, y) not in trunk]
    cs = set(crown)
    for (x, y) in crown:
        up = (x, y - 1) not in cs and (x, y - 1) not in trunk
        lf = (x - 1, y) not in cs
        dn = (x, y + 1) not in cs and (x, y + 1) not in trunk
        c = JUNI[2]
        if up:
            c = JUNI[5] if lf else JUNI[4]
        elif lf:
            c = JUNI[3]
        elif dn:
            c = JUNI[1]
        elif (x * 5 + y * 3) % 7 == 0:
            c = JUNI[1]
        s.put(x, y, c)
    return s


def wood_frame(mask, wood=CEDAR, seed=41, panel=None):
    """Door / trapdoor joinery from an alpha mask: stiles and rails in
    red cedar, grain along each member, a dark edge round every opening."""
    r = rng(seed)
    s = Sprite()
    seam, dark, base, lit, hi = wood
    for y in range(16):
        for x in range(16):
            if not mask[y][x]:
                continue
            c = base
            if (x * 3 + y * 7 + r.randint(0, 2)) % 9 == 0:
                c = dark
            s.put(x, y, c)
    for y in range(16):
        for x in range(16):
            if not mask[y][x]:
                continue
            hole_r = x < 15 and not mask[y][x + 1]
            hole_d = y < 15 and not mask[y + 1][x]
            hole_l = x > 0 and not mask[y][x - 1]
            hole_u = y > 0 and not mask[y - 1][x]
            if hole_r or hole_d:
                s.put(x, y, lit)                   # lit inner edge facing down/right openings
            if hole_l or hole_u:
                s.put(x, y, seam)                  # shadowed edge of the opening
            if x in (0, 15) or y in (0, 15):
                s.put(x, y, dark if x == 15 or y == 15 else lit)
    return s


def mask_of(img):
    return [[img.getpixel((x, y))[3] >= 128 for x in range(16)] for y in range(16)]


@tex("block/juniper_door_top", "juniper_door", "juniper", "refined original",
     "Upper door half in red cedar: the original four glazing openings (cutout) and frame kept, "
     "grain along stiles and rails, lit and shadowed edges round each opening.",
     "cutout", variant="top", mock=DOOR_MOCK)
def juniper_door_top():
    m = mask_of(original("block/juniper_door_top"))
    s = wood_frame(m)
    for y in range(16):                            # vertical grain on the stiles and mullion
        for x in (2, 13, 7):
            if m[y][x] and m[y][x + 1] and 1 < y < 14 and not (8 <= y <= 9):
                s.put(x + (1 if x == 7 else 0), y, CEDAR[3])
    return s


@tex("block/juniper_door_bottom", "juniper_door", "juniper", "refined original",
     "Lower door half: solid red-cedar frame and a raised centre panel (bevelled, lit top-left), "
     "the original centre square kept as the panel, a small black iron latch.",
     "opaque", variant="bottom", mock=DOOR_MOCK)
def juniper_door_bottom():
    seam, dark, base, lit, hi = CEDAR
    s = planks(CEDAR, seed=43, joints=((), (), (), ()), streak=None)
    for y in range(16):                            # stiles: vertical boards
        for x in (0, 1, 14, 15):
            s.put(x, y, lit if x in (0, 14) else base)
        s.put(2, y, seam)
        s.put(13, y, dark)
    for x in range(2, 14):                         # top and bottom rails
        s.put(x, 0, lit); s.put(x, 1, base); s.put(x, 2, seam)
        s.put(x, 13, lit); s.put(x, 14, base); s.put(x, 15, dark)
    for y in range(3, 13):                         # raised panel with bevels
        for x in range(3, 13):
            c = base
            if x == 3 or y == 3:
                c = hi
            elif x == 12 or y == 12:
                c = dark
            elif x == 4 or y == 4:
                c = lit
            elif x == 11 or y == 11:
                c = CEDAR[1]
            elif (x + y * 2) % 7 == 0:
                c = CEDAR[1]
            s.put(x, y, c)
    for y in range(6, 10):                         # inner field (the original centre square)
        for x in range(6, 10):
            s.put(x, y, lit if (x == 6 or y == 6) else base)
    s.put(12, 1, IRON[1]); s.put(13, 1, IRON[3]); s.put(12, 2, IRON[0])   # latch
    return s


@tex("block/juniper_trapdoor", "juniper_trapdoor", "juniper", "refined original",
     "Red-cedar trapdoor: the original 2x2 openings (cutout) with rounded corners kept, frame "
     "and centre cross with grain, lit and shadowed edges.",
     "cutout", mock=[["juniper_trapdoor_bottom", [0, 0, 0]], ["juniper_trapdoor_open", [1, 0, 0]]])
def juniper_trapdoor():
    return wood_frame(mask_of(original("block/juniper_trapdoor")))


# ======================================================================
#  canvas, model faces, box UV
# ======================================================================
class Canvas:
    """RGBA pixel canvas of any size (numpy), for model and entity textures
    and for translucent pixels (Sprite keeps alpha binary)."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.a = np.zeros((h, w, 4), dtype=np.uint8)

    def put(self, x, y, c, alpha=255):
        if c is not None and 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x, :3] = c[:3]
            self.a[y, x, 3] = alpha

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h and self.a[y, x, 3]:
            return tuple(int(v) for v in self.a[y, x, :3]) + (255,)
        return None

    def fill(self, rect, fn, alpha=255):
        """fn(i, j, w, h) -> colour, (colour, alpha) or None for every pixel
        of rect (x0, y0, x1, y1), i, j local to the rect."""
        x0, y0, x1, y1 = rect
        w, h = x1 - x0, y1 - y0
        for j in range(h):
            for i in range(w):
                c = fn(i, j, w, h)
                if c is None:
                    continue
                if len(c) == 2:
                    self.put(x0 + i, y0 + j, c[0], c[1])
                else:
                    self.put(x0 + i, y0 + j, c, alpha)

    def image(self):
        return Image.fromarray(self.a, "RGBA")


def model_faces(model, size):
    """Every face of models/block/<model>.json as (element index, element
    name, face, pixel rect (x0, y0, x1, y1)) for a texture of `size`."""
    import mcrender
    m = mcrender.load_model(model)
    tw, th = size
    out = []
    for i, e in enumerate(m.get("elements", [])):
        for f, fd in e["faces"].items():
            u1, v1, u2, v2 = fd.get("uv", [0, 0, 16, 16])
            r = (round(min(u1, u2) * tw / 16), round(min(v1, v2) * th / 16),
                 round(max(u1, u2) * tw / 16), round(max(v1, v2) * th / 16))
            if r[2] > r[0] and r[3] > r[1]:
                out.append((i, e.get("name", ""), f, r))
    return out


def box_uv(u, v, w, h, d):
    """Vanilla ModelPart box UV layout: face -> pixel rect. 'top' and
    'bottom' are the w x d faces, 'left'/'front'/'right'/'back' the side
    strip from left to right."""
    return {"top": (u + d, v, u + d + w, v + d), "bottom": (u + d + w, v, u + d + 2 * w, v + d),
            "left": (u, v + d, u + d, v + d + h), "front": (u + d, v + d, u + d + w, v + d + h),
            "right": (u + d + w, v + d, u + 2 * d + w, v + d + h),
            "back": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h)}


def boards(wood, seed, horizontal=True, pitch=4, joints=True):
    """Plank material for a face: boards `pitch` px wide along the long axis,
    lit leading edge, dark seam, grain dashes, staggered butt joints."""
    r = rng(seed)
    seam, dark, base, lit, hi = wood
    grain = {}

    def fn(i, j, w, h):
        a, b = (i, j) if horizontal else (j, i)              # a: along the board, b: across
        L = w if horizontal else h
        k, q = divmod(b, pitch)
        if q == pitch - 1:
            return seam
        if joints and L > 12:
            jx = (k * 11 + 5) % max(6, L - 3) + 2
            if a == jx:
                return seam
            if a == jx + 1:
                return lit
        if q == 0:
            return lit
        key = (k, q)
        if key not in grain:
            grain[key] = [r.randint(0, max(1, L - 1)) for _ in range(max(1, L // 7))]
        for g in grain[key]:
            if 0 <= a - g < 3:
                return dark
        return base
    return fn


def edge_shade(fn, dark, lit):
    """Wrap a face material: top / left row lit, bottom / right row dark."""
    def g(i, j, w, h):
        if j == h - 1 or i == w - 1:
            return dark
        if j == 0 or i == 0:
            return lit
        return fn(i, j, w, h)
    return g


def solid(c):
    return lambda i, j, w, h: c


# ======================================================================
#  Juniper entities: boat, chest boat, sign, hanging sign (vanilla box UV)
# ======================================================================
def paint_boxes(c, faces, wood_fn):
    for rect, fn in faces:
        c.fill(rect, fn)


def boat_canvas(size):
    """Juniper boat in red-cedar planks on the vanilla 1.21 boat layout:
    bottom 28x16x3, back 18x6x2, front 16x6x2, two sides 28x6x2, paddles
    (handle 2x2x18 and blade 1x6x7 share their texture offset)."""
    c = Canvas(*size)
    seam, dark, base, lit, hi = CEDAR
    jobs = []
    for i, (u, v, w, h, d) in enumerate(((0, 0, 28, 16, 3), (0, 19, 18, 6, 2), (0, 27, 16, 6, 2),
                                         (0, 35, 28, 6, 2), (0, 43, 28, 6, 2))):
        f = box_uv(u, v, w, h, d)
        for name, rect in f.items():
            rw, rh = rect[2] - rect[0], rect[3] - rect[1]
            if name in ("front", "back") and rw >= 16:
                fn = boards(CEDAR, 60 + i, horizontal=True, pitch=4 if rh >= 12 else 3)
            elif name in ("top", "bottom"):
                fn = edge_shade(boards(CEDAR, 70 + i, horizontal=rw >= rh, pitch=3, joints=False),
                                dark, hi)
            else:                                        # end grain of the planks
                fn = (lambda i, j, w, h: lit if (i + j) % 3 == 0 else base if j % 3 else seam)
            jobs.append((rect, fn))
    for v0 in (0, 20):                                   # paddles
        handle = box_uv(62, v0, 2, 2, 18)
        for name, rect in handle.items():
            jobs.append((rect, lambda i, j, w, h: SAPWOOD[2] if (i + j) % 5 == 0 else
                         SAPWOOD[1] if (w > h and j == 0) or (h > w and i == 0) else SAPWOOD[0]))
        blade = box_uv(62, v0, 1, 6, 7)
        for name, rect in blade.items():
            jobs.append((rect, edge_shade(lambda i, j, w, h: lit if (i * 2 + j) % 6 == 0 else base,
                                          seam, hi)))
    paint_boxes(c, jobs, None)
    return c


BOAT_NOTE = ("Juniper boat on the vanilla boat layout: hull boards in red cedar along each "
             "face (lit leading edge, dark seam, grain, staggered butt joints), plank end "
             "grain on the thin faces, pale sapwood paddle handles with cedar blades.")


@tex("entity/boat/juniper", "juniper_boat", "juniper_entity", "refined original", BOAT_NOTE,
     "cutout", size=(128, 64), mock="boat")
def boat_juniper():
    return boat_canvas((128, 64)).image()


@tex("entity/chest_boat/juniper", "juniper_chest_boat", "juniper_entity", "refined original",
     BOAT_NOTE + " The chest stays a normal oak chest (as on every vanilla chest boat): oak "
     "boards, dark interior, iron latch.",
     "cutout", size=(128, 128), mock="chest_boat")
def chest_boat_juniper():
    c = boat_canvas((128, 128))
    seam, dark, base, lit, hi = OAK[0], OAK[2], OAK[3], OAK[4], OAK[5]
    oak = [seam, dark, base, lit, hi]
    for (u, v, w, h, d) in ((0, 76, 12, 8, 12), (0, 59, 12, 4, 12)):
        f = box_uv(u, v, w, h, d)
        for name, rect in f.items():
            if (v == 59 and name == "bottom") or (v == 76 and name == "top"):
                c.fill(rect, lambda i, j, w, h: DARKWOOD[0] if 0 < i < w - 1 and 0 < j < h - 1
                       else DARKWOOD[2])                 # chest interior
            else:
                c.fill(rect, edge_shade(boards(oak, 90 + v, horizontal=True, pitch=4, joints=False),
                                        OAK[0], OAK[5]))
    lock = box_uv(0, 59, 2, 4, 1)
    for name, rect in lock.items():
        c.fill(rect, lambda i, j, w, h: STEEL[7] if j == 0 else STEEL[5] if i == 0 else STEEL[3])
    return c.image()


@tex("entity/signs/juniper", "juniper_sign", "juniper_entity", "refined original",
     "Sign board in red-cedar planks (three boards, vanilla sign layout), the post in juniper "
     "bark.",
     "cutout", size=(64, 32), mock="sign")
def sign_juniper():
    c = Canvas(64, 32)
    seam, dark, base, lit, hi = CEDAR
    board = box_uv(0, 0, 24, 12, 2)
    for name, rect in board.items():
        if name in ("front", "back"):
            c.fill(rect, boards(CEDAR, 101 if name == "front" else 102, pitch=4))
        else:
            c.fill(rect, lambda i, j, w, h: lit if (i + j) % 4 == 0 else base)
    bk = to_img(bark()).convert("RGBA")
    stick = box_uv(0, 14, 2, 14, 2)
    for name, rect in stick.items():
        c.fill(rect, lambda i, j, w, h, r=rect: bk.getpixel(((r[0] + i) % 16, (r[1] + j) % 16)))
    return c.image()


@tex("entity/signs/hanging/juniper", "juniper_hanging_sign", "juniper_entity", "refined original",
     "Hanging sign in stripped juniper (vanilla hanging signs use the stripped log): board and "
     "top beam with fluted reddish grain and cream sapwood streaks, dark chain holes, iron "
     "chains (shapes of the original kept).",
     "cutout", size=(64, 32), mock="hanging_sign")
def hanging_sign_juniper():
    org = original("entity/signs/hanging/juniper")
    c = Canvas(64, 32)
    sw = to_img(stripped_wood()).convert("RGBA")
    for y in range(32):
        for x in range(64):
            r, g, b, a = org.getpixel((x, y))
            if a < 128:
                continue
            if b > r + 8:                                # chain / chain-hole pixels
                lum = (r + g + b) / 3
                col = IRON[1] if lum < 60 else IRON[3] if lum < 90 else STEEL[5]
                if y < 6:
                    col = DARKWOOD[0]                     # holes in the beam
                c.put(x, y, col)
            else:
                # stripped-wood material turned so the grain runs along board and beam
                c.put(x, y, sw.getpixel(((y + (5 if y >= 12 else 0)) % 16, x % 16)))
    for rect in (box_uv(0, 12, 14, 10, 2)["front"], box_uv(0, 12, 14, 10, 2)["back"]):
        x0, y0, x1, y1 = rect                            # board edges
        for x in range(x0, x1):
            c.put(x, y0, CEDAR[3]); c.put(x, y1 - 1, CEDAR[0])
        for y in range(y0, y1):
            c.put(x0, y, CEDAR[3]); c.put(x1 - 1, y, CEDAR[0])
    return c.image()


# ======================================================================
#  Drying tables (orientable cube: top, side = front, bottom)
# ======================================================================
DRY_MOCK = [["drying_table", [0, 0, 0]]]
IRON_MOCK = [["iron_drying_table", [0, 0, 0]]]
HERB = ramp("#3b5235", "#5e6338", "#6a865a", "#8a9239")


def slat_top(frame):
    """Drying surface seen from above: a 2 px frame (`frame` ramp: dark,
    base, lit) round four oak slats with dark gaps between them."""
    s = Sprite()
    for y in range(16):
        for x in range(16):
            if x < 2 or x > 13 or y < 2 or y > 13:
                c = frame[1]
                if x == 0 or y == 0:
                    c = frame[2]
                if x == 15 or y == 15:
                    c = frame[0]
                s.put(x, y, c)
                continue
            k = (x - 2) % 3
            if k == 2:
                c = OAK[0]                                # gap
            else:
                c = OAK[4] if k == 0 else OAK[3]
                if y == 2:
                    c = OAK[5] if k == 0 else OAK[4]      # slat end under the frame shadow
                if (x * 5 + y * 3) % 11 == 0:
                    c = OAK[2]                            # grain
            s.put(x, y, c)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):    # corner joints (dowels)
        pass
    return s


@tex("block/drying_table_top", "drying_table", "drying_table", "refined original",
     "Herb drying table top: a dark oak frame round four oak slats with open gaps between them, "
     "so air reaches what dries on it (the original oak planks and dark beams kept as the "
     "frame).",
     "opaque", variant="top", mock=DRY_MOCK)
def drying_table_top():
    return slat_top([OAK[0], OAK[1], OAK[2]])


def table_side(s, y0=0, legs=OAK, herbs=True):
    """Side of the drying table from row y0 down: slat ends, apron rail,
    corner legs, open dark frame with bundles of herbs hung up to dry, a low
    stretcher rail."""
    h = 16 - y0
    for y in range(y0, 16):
        for x in range(16):
            s.put(x, y, DARKWOOD[0] if (x + y) % 5 else DARKWOOD[1])    # shaded interior
    for x in range(16):                                  # slat ends of the top
        s.put(x, y0, OAK[4] if (x - 2) % 3 != 2 else OAK[0])
        s.put(x, y0 + 1, OAK[2])
        for y in (y0 + 2, y0 + 3):                       # apron rail
            s.put(x, y, OAK[3] if y == y0 + 2 else OAK[2])
        s.put(x, y0 + 4, OAK[0])
        r1 = 16 - max(3, h // 4)
        s.put(x, r1, OAK[3]); s.put(x, r1 + 1, OAK[1])  # stretcher rail
    for y in range(y0 + 1, 16):                          # legs
        s.put(0, y, legs[3]); s.put(1, y, legs[2])
        s.put(14, y, legs[3]); s.put(15, y, legs[1])
    if herbs:                                            # herb bundles tied to the apron
        for x0 in (4, 8, 11):
            top = y0 + 5
            s.put(x0, top, SAPWOOD[1])                   # twine
            for j, w in enumerate((1, 2, 3, 3, 2)):
                for i in range(w):
                    xx = x0 - (w - 1) // 2 + i
                    c = HERB[2] if i == 0 else HERB[1] if i < w - 1 else HERB[0]
                    if j == 4 and i == w - 1:
                        c = HERB[3]
                    s.put(xx, top + 1 + j, c)
    return s


@tex("block/drying_table_side", "drying_table", "drying_table", "refined original",
     "Side and front: slat ends of the top, an oak apron rail, corner legs, a low stretcher, and "
     "in the open frame three bundles of herbs tied up to dry (was a plain plank panel).",
     "opaque", variant="side", mock=DRY_MOCK)
def drying_table_side():
    return table_side(Sprite())


def underside(frame, boards_ramp, legs):
    s = Sprite()
    fn = boards(boards_ramp, 133, horizontal=False, pitch=4, joints=False)
    for y in range(16):
        for x in range(16):
            s.put(x, y, fn(x, y, 16, 16))
    for x in range(16):                                  # two battens
        for y in (5, 10):
            s.put(x, y, frame[2]); s.put(x, y + 1, frame[0])
    for x, y in ((0, 0), (14, 0), (0, 14), (14, 14)):    # leg ends (end grain)
        s.put(x, y, legs[3]); s.put(x + 1, y, legs[2])
        s.put(x, y + 1, legs[2]); s.put(x + 1, y + 1, legs[1])
    return s


@tex("block/drying_table_bottom", "drying_table", "drying_table", "refined original",
     "Underside: oak boards with two battens and the end grain of the four legs in the corners.",
     "opaque", variant="bottom", mock=DRY_MOCK)
def drying_table_bottom():
    return underside([OAK[0], OAK[1], OAK[3]], [OAK[0], OAK[1], OAK[2], OAK[3], OAK[4]], OAK)


@tex("block/drying_table", "drying_table", "drying_table", "refined original",
     "Not referenced by any model (the model uses _top, _side, _bottom). Kept as a lower side "
     "view with the original transparent top four rows: the side design from row 4 down.",
     "cutout", variant="unused")
def drying_table_unused():
    return table_side(Sprite(), y0=4)


GALV = ramp("#5a595a", "#868686", "#9a9aa8", "#b5b5b2", "#cdcdcd", "#efebea")


@tex("block/iron_drying_table", "iron_drying_table", "iron_drying_table", "refined original",
     "Galvanised steel version (side): angle-steel legs and rails with rivets, the oak slat ends "
     "of the drying surface under the top rail, and a louvred steel panel (the original white "
     "sheet and louvres kept). Note: the model's front still uses drying_table_side, see model "
     "changes.",
     "opaque", variant="side", mock=IRON_MOCK)
def iron_drying_table():
    s = Sprite()
    for y in range(16):
        for x in range(16):
            s.put(x, y, GALV[3])
    for x in range(16):
        s.put(x, 0, GALV[5]); s.put(x, 1, GALV[3]); s.put(x, 2, GALV[1])     # top angle rail
        s.put(x, 3, OAK[4] if (x - 2) % 3 != 2 else OAK[0])                 # slat ends
        s.put(x, 4, OAK[2])
        s.put(x, 5, GALV[4]); s.put(x, 6, GALV[1])                          # tray rail
        for y in range(7, 14):                                              # louvres
            k = (y - 7) % 2
            s.put(x, y, GALV[4] if k == 0 else GALV[0] if 3 <= x <= 12 else GALV[2])
        s.put(x, 14, GALV[3]); s.put(x, 15, GALV[1])                         # bottom rail
    for y in range(16):                                                     # angle legs
        s.put(0, y, GALV[5]); s.put(1, y, GALV[2])
        s.put(14, y, GALV[4]); s.put(15, y, GALV[0])
    for x, y in ((0, 1), (15, 1), (0, 14), (15, 14), (7, 1), (8, 14)):        # rivets
        s.put(x, y, GALV[0] if x != 0 else GALV[1])
    return s


@tex("block/iron_drying_table_top", "iron_drying_table", "iron_drying_table", "refined original",
     "Top: the same open oak slats, now held in a galvanised steel frame with a rivet at each "
     "corner.",
     "opaque", variant="top", mock=IRON_MOCK)
def iron_drying_table_top():
    s = slat_top([GALV[0], GALV[3], GALV[5]])
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        s.put(x, y, GALV[1])
    return s


@tex("block/iron_drying_table_bottom", "iron_drying_table", "iron_drying_table", "refined original",
     "Underside: galvanised steel sheet with pressed louvre slots and the four angle-steel leg "
     "ends.",
     "opaque", variant="bottom", mock=IRON_MOCK)
def iron_drying_table_bottom():
    s = Sprite()
    for y in range(16):
        for x in range(16):
            s.put(x, y, GALV[3] if (x + y * 3) % 13 else GALV[2])
    for y in (3, 6, 9, 12):
        for x in range(3, 13):
            s.put(x, y, GALV[0]); s.put(x, y + 1, GALV[5])
    for x, y in ((0, 0), (14, 0), (0, 14), (14, 14)):
        s.put(x, y, GALV[5]); s.put(x + 1, y, GALV[2]); s.put(x, y + 1, GALV[2]); s.put(x + 1, y + 1, GALV[0])
    return s


# ======================================================================
#  Fridge (orientable): white enamel lab fridge
# ======================================================================
FRIDGE_MOCK = [["fridge", [0, 0, 0]]]


def enamel_panel(plinth=True):
    s = Sprite()
    for y in range(16):
        for x in range(16):
            c = ENAMEL[4]
            if 3 <= x <= 5:
                c = ENAMEL[5]                            # soft vertical sheen
            if x >= 13:
                c = ENAMEL[3]
            if (x * 7 + y * 11) % 23 == 0:
                c = ENAMEL[3]
            s.put(x, y, c)
    for i in range(16):
        s.put(i, 0, ENAMEL[5]); s.put(0, i, ENAMEL[5])
        s.put(15, i, ENAMEL[1]); s.put(i, 15, ENAMEL[1])
    if plinth:
        for x in range(16):
            s.put(x, 14, STEEL[2]); s.put(x, 15, STEEL[1])
    return s


@tex("block/fridge_front", "fridge", "fridge", "refined original",
     "Lab fridge door: white enamel with a soft sheen, the door gap round the edge, the long "
     "dark handle of the original on the right, a small digital thermometer display, and a dark "
     "kick plate with vent slots.",
     "opaque", variant="front", mock=FRIDGE_MOCK)
def fridge_front():
    s = enamel_panel()
    for x in range(1, 15):                               # door gap
        s.put(x, 13, ENAMEL[0])
    for y in range(1, 13):
        s.put(1, y, ENAMEL[5]); s.put(14, y, ENAMEL[1])
    for y in range(2, 12):                               # handle with mounts
        s.put(12, y, STEEL[3]); s.put(13, y, STEEL[1])
    for y in (2, 11):
        s.put(11, y, STEEL[4])
    s.put(12, 3, STEEL[6])
    for x in range(3, 7):                                # thermometer display
        s.put(x, 2, STEEL[0]); s.put(x, 3, STEEL[0])
    s.put(4, 2, C("#0ed145")); s.put(5, 2, C("#0ed145")); s.put(4, 3, C("#1bc35d"))
    for x in range(2, 14, 2):                            # kick-plate slots
        s.put(x, 14, STEEL[0])
    return s


@tex("block/fridge_side", "fridge", "fridge", "refined original",
     "Fridge side: white enamel panel with a soft sheen, lit top-left edges and the dark "
     "plinth that runs round the base.",
     "opaque", variant="side", mock=FRIDGE_MOCK)
def fridge_side():
    return enamel_panel()


@tex("block/fridge_top", "fridge", "fridge", "refined original",
     "Fridge top: white enamel with the condenser vent grille along the back edge.",
     "opaque", variant="top", mock=FRIDGE_MOCK)
def fridge_top():
    s = enamel_panel(plinth=False)
    for x in range(2, 14):
        for y in (11, 13):
            s.put(x, y, STEEL[1] if x % 2 == 0 else STEEL[3])
        s.put(x, 12, ENAMEL[2])
    return s


@tex("block/fridge_bottom", "fridge", "fridge", "refined original",
     "Fridge underside: dark steel base plate (the original grey kept darker), compressor vent "
     "grille and four rubber feet.",
     "opaque", variant="bottom", mock=FRIDGE_MOCK)
def fridge_bottom():
    s = Sprite()
    for y in range(16):
        for x in range(16):
            s.put(x, y, STEEL[2] if (x * 3 + y * 5) % 11 else STEEL[3])
    for i in range(16):
        s.put(i, 0, STEEL[4]); s.put(0, i, STEEL[4]); s.put(15, i, STEEL[1]); s.put(i, 15, STEEL[1])
    for y in range(5, 11):
        for x in range(4, 12):
            s.put(x, y, STEEL[0] if y % 2 else STEEL[3])
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        s.put(x, y, IRON[0]); s.put(x + 1, y, IRON[1]); s.put(x, y + 1, IRON[1]); s.put(x + 1, y + 1, IRON[0])
    return s


# ======================================================================
#  Compound extractor / compressor (orientable): violet enamel cabinets
# ======================================================================
def cabinet(screws=True):
    """Violet enamel steel panel in a bright violet frame (the original's
    neon frame and dark interior), lit top-left, screws in the corners."""
    s = Sprite()
    for y in range(16):
        for x in range(16):
            c = VIOLET[1]
            if (x * 5 + y * 9) % 17 == 0:
                c = VIOLET[2]
            if 2 <= x <= 3 and 1 <= y <= 14:
                c = VIOLET[2]                            # sheen
            s.put(x, y, c)
    for i in range(16):
        s.put(i, 0, VIOLET[7]); s.put(0, i, VIOLET[7])
        s.put(i, 15, VIOLET[4]); s.put(15, i, VIOLET[4])
    for i in range(1, 15):
        s.put(i, 1, VIOLET[6]); s.put(1, i, VIOLET[6])
        s.put(i, 14, VIOLET[3]); s.put(14, i, VIOLET[3])
    s.put(0, 0, VIOLET[7]); s.put(15, 15, VIOLET[3])
    if screws:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            s.put(x, y, STEEL[6])
    return s


def fan_grille(s):
    """Round fan grille (the original's centred star): chrome rim, radial
    spokes, dark blades behind, violet hub."""
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d > 5.6:
                continue
            ang = math.atan2(y - cy, x - cx)
            if d > 4.7:
                c = STEEL[6] if (x - cx) + (y - cy) < 0 else STEEL[2]
            elif d < 1.6:
                c = VIOLET[6] if (x < cx and y < cy) else VIOLET[5]
            else:
                spoke = abs(((ang / (2 * math.pi) * 8) % 1) - 0.5) > 0.36
                blade = ((ang / (2 * math.pi) * 5 + d * 0.12) % 1) < 0.45
                c = STEEL[4] if spoke else (IRON[2] if blade else IRON[0])
            s.put(x, y, c)
    s.put(6, 6, VIOLET[7])
    return s


def gauge(s, cx, cy, needle, red_zone=False):
    """Round analogue dial (the original's rays as tick marks): chrome bezel,
    white face, black ticks, red needle."""
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= 3.6:
                s.put(x, y, ENAMEL[4] if d < 2.9 else (STEEL[7] if (x - cx) + (y - cy) < 0 else STEEL[3]))
    for ang in (200, 245, 290, 335):                     # ticks, lower left to lower right
        a = math.radians(ang)
        s.put(int(round(cx + 2.2 * math.cos(a))), int(round(cy + 2.2 * math.sin(a))), IRON[1])
    if red_zone:
        s.put(int(round(cx + 2)), int(round(cy)), C("#ca2e11"))
    a = math.radians(needle)
    s.put(int(round(cx)), int(round(cy)), IRON[0])
    s.put(int(round(cx + 1.4 * math.cos(a))), int(round(cy + 1.4 * math.sin(a))), C("#fc0000"))
    return s


def cabinet_side(needle, red_zone):
    s = cabinet()
    for y in (4, 6):                                     # louvre vents
        for x in range(4, 12):
            s.put(x, y, IRON[0]); s.put(x, y - 1, VIOLET[5])
    return gauge(s, 7.5, 10.5, needle, red_zone)


EXT_MOCK = [["compound_extractor", [0, 0, 0]]]
COMP_MOCK = [["compound_compressor", [0, 0, 0]]]


@tex("block/compound_extractor_side", "compound_extractor", "compound_extractor", "refined original",
     "Violet enamel steel cabinet (the original neon frame and dark violet panel kept): screws, "
     "louvred vents and a round temperature dial whose ticks echo the original's rays.",
     "opaque", variant="side", mock=EXT_MOCK)
def compound_extractor_side():
    return cabinet_side(300, False)


@tex("block/compound_extractor_top", "compound_extractor", "compound_extractor", "refined original",
     "Top: the original centred star as an exhaust fan grille (chrome rim, spokes, dark blades, "
     "violet hub) in the violet cabinet frame.",
     "opaque", variant="top", mock=EXT_MOCK)
def compound_extractor_top():
    return fan_grille(cabinet())


@tex("block/compound_extractor_bottom", "compound_extractor", "compound_extractor", "refined original",
     "Underside: the same fan grille as the top (air intake), as in the original.",
     "opaque", variant="bottom", mock=EXT_MOCK)
def compound_extractor_bottom():
    return fan_grille(cabinet())


def window(s):
    """Inspection window: chrome bezel, dark smoked glass with a highlight."""
    for y in range(2, 14):
        for x in range(2, 14):
            s.put(x, y, VIOLET[0] if (x + y) % 7 else IRON[0])
    for i in range(2, 14):
        s.put(i, 2, STEEL[7]); s.put(2, i, STEEL[7]); s.put(i, 13, STEEL[3]); s.put(13, i, STEEL[3])
    s.put(3, 3, STEEL[5]); s.put(4, 3, STEEL[4])
    return s


def extractor_front(on):
    s = window(cabinet())
    glass, hi = STEEL[5], STEEL[8]
    for x in range(4, 12):                               # horizontal condenser tube
        s.put(x, 4, hi if x < 7 else glass)
        s.put(x, 6, STEEL[3])
        s.put(x, 5, (C("#baec29") if x % 2 else C("#ffd906")) if on else STEEL[2])
    for y in (4, 5, 6):                                  # clamps at both ends
        s.put(3, y, STEEL[7]); s.put(12, y, STEEL[4])
    s.put(5, 7, glass); s.put(5, 8, glass)               # adapter down into the flask
    flask = {(x, y) for y in range(8, 13) for x in range(4, 11)
             if math.hypot(x - 7, (y - 10.5) * 1.1) <= 2.8}
    for (x, y) in flask:
        liquid = y >= 10
        if liquid:
            c = (C("#ffd906") if (x + y) % 3 else C("#ee9f01")) if on else C("#a47518")
        else:
            c = VIOLET[0]
        if math.hypot(x - 7, (y - 10.5) * 1.1) > 2.0:
            c = hi if (x < 7 and y < 10) else glass       # glass wall
        s.put(x, y, c)
    for x in range(4, 11):                               # heating mantle
        s.put(x, 13 if x in (4, 10) else 12 if False else 13, IRON[1])
    for x in range(5, 10):
        s.put(x, 12, (C("#f47204") if x % 2 else C("#fc0000")) if on else IRON[1])
    s.put(11, 12, C("#fc0000") if on else IRON[2])       # power lamp
    return s


@tex("block/compound_extractor_front", "compound_extractor", "compound_extractor", "refined original",
     "Front: an inspection window in the violet cabinet. Behind smoked glass the original layout "
     "now reads as real glassware: a horizontal glass condenser in clamps (the dark bar) over a "
     "round-bottom flask with amber extract sitting in a black heating mantle (the dark dome). "
     "Off state.",
     "opaque", variant="front", mock=EXT_MOCK)
def compound_extractor_front():
    return extractor_front(False)


@tex("block/extractor_front_on", "compound_extractor", "compound_extractor", "refined original",
     "Not referenced by any model or blockstate (no lit state yet). The running extractor: the "
     "mantle glows red-orange, the extract boils bright yellow and yellow-green distillate runs "
     "through the condenser (the original's rainbow liquid and flame, toned to real colours), "
     "red power lamp.",
     "opaque", variant="front, on (unused)", mock=None)
def extractor_front_on():
    return extractor_front(True)


@tex("block/compound_compressor_side", "compound_compressor", "compound_compressor", "refined original",
     "Same violet cabinet as the extractor, the dial is a pressure gauge with a red zone.",
     "opaque", variant="side", mock=COMP_MOCK)
def compound_compressor_side():
    return cabinet_side(330, True)


@tex("block/compound_compressor_top", "compound_compressor", "compound_compressor", "refined original",
     "Top: fan grille in the violet cabinet frame (shared design with the extractor, as in the "
     "original).",
     "opaque", variant="top", mock=COMP_MOCK)
def compound_compressor_top():
    return fan_grille(cabinet())


@tex("block/compound_compressor_bottom", "compound_compressor", "compound_compressor", "refined original",
     "Underside: fan grille, as the top.",
     "opaque", variant="bottom", mock=COMP_MOCK)
def compound_compressor_bottom():
    return fan_grille(cabinet())


@tex("block/compound_compressor_front", "compound_compressor", "compound_compressor", "refined original",
     "Front: inspection window showing a pellet press. The original dark bar is the steel "
     "crossbeam with bolt heads, a chrome piston rod drives the platen down onto the dark round "
     "die block (the original dome) with a white pellet in it.",
     "opaque", variant="front", mock=COMP_MOCK)
def compound_compressor_front():
    s = window(cabinet())
    for x in range(4, 12):                               # crossbeam
        s.put(x, 4, STEEL[6]); s.put(x, 5, STEEL[3])
    for x in (4, 11):
        s.put(x, 4, STEEL[8]); s.put(x, 5, STEEL[5])     # bolt heads
    for y in range(6, 9):                                # piston rod
        s.put(7, y, STEEL[8]); s.put(8, y, STEEL[4])
    for x in range(5, 11):                               # platen
        s.put(x, 9, STEEL[6] if x < 8 else STEEL[4])
    for y in range(10, 13):                              # die block (dome)
        for x in range(4, 12):
            if abs(x - 7.5) <= 1.5 + (y - 10) * 1.2:
                s.put(x, y, IRON[2] if x < 7 else IRON[1])
    s.put(7, 10, W); s.put(8, 10, ENAMEL[3])             # pellet
    for x in range(3, 13):
        s.put(x, 12, IRON[0])
    return s


# ======================================================================
#  Small utility blocks
# ======================================================================
@tex("block/glitch", "glitch", "glitch", "refined original",
     "Glitch block (set by a reality rift, emissive): the original pure white kept as the base, "
     "torn by horizontal scanline slices with red / cyan colour fringes and a few dead black "
     "pixels, so it reads as a rendering error in the world.",
     "opaque", mock=[["glitch", [0, 0, 0]]])
def glitch():
    s = Sprite()
    for y in range(16):
        for x in range(16):
            s.put(x, y, W)
    r = rng(77)
    for y, x0, ln, sh in ((2, 3, 9, 2), (5, 0, 16, -3), (6, 6, 7, 1), (10, 2, 12, 3), (13, 8, 8, -2)):
        for i in range(ln):
            x = (x0 + i) % 16
            s.put(x, y, ENAMEL[2] if i % 3 else ENAMEL[3])
        s.put((x0 + sh) % 16, y, C("#fc0000")); s.put((x0 + ln + sh) % 16, y, C("#5d8fde"))
        s.put((x0 + sh + 1) % 16, y, C("#ef8fb4")); s.put((x0 + ln + sh - 1) % 16, y, C("#a9c8ea"))
    for x, y in ((12, 3), (4, 9), (9, 15), (1, 12)):
        s.put(x, y, IRON[0])
    for x in range(10, 14):
        s.put(x, 8, IRON[1] if x % 2 else C("#b009fb"))
    return s


@tex("block/lattice", "lattice", "lattice", "refined original",
     "Garden trellis: the original diagonal lattice and its openings kept, now as crossed "
     "wooden laths. The laths running up to the right lie on top (lit), the others pass under "
     "them (shadowed where they cross).",
     "cutout", mock=[["lattice", [0, 0, 0]], ["lattice", [0, 0, 0], 90]])
def lattice():
    m = mask_of(original("block/lattice"))
    s = Sprite()
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            ur = m[(y - 1) % 16][(x + 1) % 16] or m[(y + 1) % 16][(x - 1) % 16]
            ul = m[(y - 1) % 16][(x - 1) % 16] or m[(y + 1) % 16][(x + 1) % 16]
            if ur and not ul:
                c = OAK[4]                                # top lath "/"
            elif ul and not ur:
                c = OAK[2]                                # under lath "\"
            else:
                c = OAK[3]
            if not m[(y + 1) % 16][x] or not m[y][(x + 1) % 16]:
                c = OAK[1] if c != OAK[4] else OAK[3]
            if not m[(y - 1) % 16][x] and c == OAK[4]:
                c = OAK[5]
            s.put(x, y, c)
    return s


@tex("block/rift_jar", "rift_jar", "rift_jar", "refined original",
     "Not referenced by a model (the block renders the rift_jar entity model, the item uses the "
     "vanilla glass bottle). Kept as a jar sprite in the original layout: cork lid, clear glass "
     "with a highlight, a band of dark red rift fluid and a gold wax seal.",
     "cutout", variant="unused", mock=None)
def rift_jar():
    m = mask_of(original("block/rift_jar"))
    s = Sprite()
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            if y <= 3:
                c = OAK[4] if y == 2 else OAK[3]          # cork
                if x in (5, 10) or (y == 3 and x == 10):
                    c = OAK[2]
            elif 8 <= y <= 10 and x >= 5:
                c = C("#8f0f29") if (x + y) % 3 else C("#ca2e11")
                if x >= 11:
                    c = BRASS[3] if y == 9 else BRASS[2]  # wax seal
                if y == 8 and x < 11:
                    c = C("#9e4254")
            else:
                c = GLASS[3]
                if x <= 5:
                    c = GLASS[5] if y in (4, 5, 11, 12) else GLASS[4]
                if x >= 10 or y in (7, 14):
                    c = GLASS[1]
            s.put(x, y, c)
    return s


@tex("block/mortar_pestle", "mortar_pestle", "mortar_pestle", "refined original",
     "Grey granite mortar and pestle (the model maps everything to the top-left 6x6 pixels): "
     "speckled stone, polished lighter rim row, the original grey kept.",
     "cutout", mock=[["mortar_pestle", [0, 0, 0]]])
def mortar_pestle():
    s = Sprite()
    r = rng(91)
    speck = [STEEL[1], STEEL[2], STEEL[3], STEEL[3], STEEL[4], STEEL[4], STEEL[5], STEEL[6]]
    for y in range(6):
        for x in range(6):
            c = speck[r.randint(0, len(speck) - 1)]
            if y == 0:
                c = STEEL[6] if x % 2 else STEEL[5]
            s.put(x, y, c)
    s.put(2, 3, IRON[1]); s.put(4, 1, IRON[1]); s.put(1, 5, STEEL[7])
    return s


@tex("block/burner_base_top", "bunsen_burner", "burner", "refined original",
     "Gas burner plate: black cast iron with the original concentric rings as a brass burner "
     "crown (a ring of dark flame ports round a centre cap), lit rim and side edges.",
     "cutout", mock=[["bunsen_burner", [0, 0, 0]]])
def burner_base_top():
    org = original("block/burner_base_top")
    m = mask_of(org)
    s = Sprite()
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            d = math.hypot(x - 7.5, y - 7.5)
            edge = x in (1, 14) or y in (1, 14)
            if edge:
                c = IRON[3] if (x == 1 or y == 1) else IRON[1]
            elif d < 1.3:
                c = BRASS[3] if x <= 7 and y <= 7 else BRASS[2]
            elif d < 2.2:
                c = IRON[0]
            elif d < 3.4:
                ang = math.degrees(math.atan2(y - 7.5, x - 7.5)) % 45
                c = IRON[0] if ang < 14 else (BRASS[3] if x + y < 15 else BRASS[1])
            elif d < 4.2:
                c = IRON[1]
            else:
                c = IRON[2] if (x + y) % 6 else IRON[3]
                if x == 2 or y == 2:
                    c = IRON[4]
            s.put(x, y, c)
    return s


@tex("block/burner_leg", "bunsen_burner", "burner", "refined original",
     "Burner legs (the model uses the top-left 4x3 pixels): black cast iron, lit front edge.",
     "cutout", mock=[["bunsen_burner", [0, 0, 0]]])
def burner_leg():
    s = Sprite()
    for y in range(3):
        for x in range(4):
            s.put(x, y, IRON[3] if x == 1 or y == 0 else IRON[1])
    s.put(0, 0, IRON[4])
    return s


# ======================================================================
#  UV-mapped model textures: paint each model face rect, keep the
#  original pixels (and alpha mask) everywhere else
# ======================================================================
def h2(x, y, seed=0):
    """Deterministic hash noise 0..1 for pixel (x, y)."""
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def uv_canvas(path, size):
    org = np.array(original(path).convert("RGBA"))
    c = Canvas(*size)
    c.a[:] = org
    return c, org


def paint_rect(c, org, rect, fn, keep_mask=True):
    """fn(i, j, w, h, x, y) -> colour or None, for every pixel of rect that
    is opaque in the original (keep_mask) or for all of them."""
    x0, y0, x1, y1 = rect
    w, h = x1 - x0, y1 - y0
    for j in range(h):
        for i in range(w):
            x, y = x0 + i, y0 + j
            if keep_mask and org[y, x, 3] < 128:
                continue
            col = fn(i, j, w, h, x, y)
            if col is not None and len(col) == 2:          # (colour, alpha)
                c.put(x, y, col[0], col[1])
            elif col is not None:
                c.put(x, y, col)


# ---------------- copper still: distillery and flask ----------------
def hammered(cop=COPPER, rivets=True, soot=False):
    """Hammered copper sheet: dimples (lit upper left, dark lower right),
    lit top / left edge, dark bottom / right edge, rivets on big faces."""
    def fn(i, j, w, h, x, y):
        if j == 0 or i == 0:
            return cop[4]
        if j == h - 1 or i == w - 1:
            return cop[0]
        if j == 1 or i == 1:
            if w > 4 and h > 4:
                return cop[3]
        if j == h - 2 or i == w - 2:
            if w > 4 and h > 4:
                return cop[1]
        if rivets and w >= 16 and h >= 16:
            on_row = j in (2, h - 3) and (i - 2) % 5 == 0 and 2 <= i <= w - 3
            on_col = i in (2, w - 3) and (j - 2) % 5 == 0 and 2 <= j <= h - 3
            if on_row or on_col:
                return cop[5] if (i + j) % 2 == 0 else cop[4]
        if soot:
            d = math.hypot((i - w / 2) / w, (j - h / 2) / h)
            if d < 0.30 + 0.08 * h2(x, y, 7):
                return IRON[1] if h2(x, y, 3) < 0.6 else cop[0]
            if d < 0.40:
                return cop[0] if h2(x, y, 5) < 0.6 else cop[1]
        n = h2(x // 2, y // 2, 11)                       # 2 px hammer dimples
        if n < 0.16:
            return cop[3] if (x + y) % 2 == 0 else cop[2]
        if n > 0.86:
            return cop[1]
        return cop[2]
    return fn


def pipe(cop=COPPER, along_x=False, joints=16):
    """Copper pipe seen from the side: lit stripe a third of the way across,
    dark far edge, a soldered joint every `joints` pixels."""
    def fn(i, j, w, h, x, y):
        a, b, n = (i, j, h) if along_x else (j, i, w)
        if joints and a % joints in (joints - 2, joints - 1):
            return cop[4] if a % joints == joints - 2 else cop[0]
        t = b / max(1, n - 1)
        return cop[3] if t < 0.2 else cop[5] if t < 0.4 else cop[2] if t < 0.75 else cop[1]
    return fn


def glass_window(boiler, rect_of_glass, seed):
    """Sight glass in a polished brass bezel, returns (colour, alpha). The
    pane was fully transparent in the original (alpha 0 with white glare
    specks), it is now pale glass at alpha 56 so the TRANSLUCENT layer tints
    what is behind it. Opaque-ish on top of it: a diagonal glare, the
    original specks as condensation drops, and in the boiler a level of
    amber wash (alpha 200) with a lit surface line."""
    gx0, gy0, gx1, gy1 = rect_of_glass
    gw, gh = gx1 - gx0, gy1 - gy0
    level = gy0 + int(gh * 0.55)

    def fn(x, y, speck):
        if x in (gx0, gx1 - 1) or y in (gy0, gy1 - 1):
            return BRASS[4] if (x == gx0 or y == gy0) else BRASS[2], 255
        u, v = x - gx0, y - gy0
        if boiler and y >= level:
            if y == level:
                return BRASS[3], 230
            return (BRASS[1] if h2(x, y, seed) < 0.9 else C("#ee9f01")), 200
        if 0 <= (u + v) - gh // 3 < 2:
            return GLASS[5], 170                            # glare
        if (u + v) - gh // 3 == 4:
            return GLASS[4], 130
        if speck:
            return GLASS[4], 150                            # condensation drop
        return GLASS[3], 56
    return fn


def copper_still(path, models):
    size = (128, 128)
    c, org = uv_canvas(path, size)
    copper = lambda x, y: org[y, x, 3] >= 128 and int(org[y, x, 0]) > int(org[y, x, 2]) + 40
    done = set()
    for model in models:
        for idx, name, f, r in model_faces(model, size):
            if r in done:
                continue
            done.add(r)
            x0, y0, x1, y1 = r
            glass = [(x, y) for y in range(y0, y1) for x in range(x0, x1)
                     if org[y, x, 3] >= 128 and not copper(x, y)]   # white bezel of a window
            if name == "condenser":
                fn = pipe(along_x=False) if (x1 - x0) < (y1 - y0) else \
                    (lambda i, j, w, h, x, y: IRON[0] if 2 <= i <= w - 3 and 2 <= j <= h - 3 else
                     COPPER[4] if i + j < w // 2 else COPPER[1])          # open pipe end
            elif name == "neck":
                fn = pipe(along_x=False, joints=0)
            elif name == "base" and f == "down":
                fn = hammered(rivets=False, soot=True)
            elif name == "cap" and f == "up":
                def fn(i, j, w, h, x, y):                                 # domed lid with vapour outlet
                    d = math.hypot(i - (w - 1) / 2, j - (h - 1) / 2)
                    if d < 2.5:
                        return IRON[0] if d < 1.6 else COPPER[1]
                    if d < 3.5:
                        return COPPER[5] if i + j < w else COPPER[3]
                    return hammered(rivets=False)(i, j, w, h, x, y) if d < w / 2 - 2 else \
                        (COPPER[4] if i + j < w else COPPER[1])
            else:
                fn = hammered(rivets=(name == "base"))
            paint_rect(c, org, r, fn)
            if glass and len(glass) > 20:
                xs = [p[0] for p in glass]; ys = [p[1] for p in glass]
                g = (min(xs), min(ys), max(xs) + 1, max(ys) + 1)
                win = glass_window(name.startswith("lower"), g, idx)
                for y in range(g[1], g[3]):
                    for x in range(g[0], g[2]):
                        col, alpha = win(x, y, org[y, x, 3] >= 128)
                        c.put(x, y, col, alpha)
    return c.image()


STILL_NOTE = ("Hammered copper with lit and shadowed seams and rivet rows on the big panels, "
              "sight glasses in polished brass bezels: the clear panes of the original are now pale "
              "glass (partial alpha, the block renders TRANSLUCENT) with a glare streak and the "
              "original white specks as condensation drops")


@tex("block/distillery", "distillery", "distillery", "refined original",
     "Copper pot still. " + STILL_NOTE + ", the boiler glasses show a level of amber wash. "
     "Soot on the base plate over the fire, the domed lid with its vapour outlet, the condenser "
     "arm as a soldered copper pipe.",
     "translucent", size=(128, 128),
     mock=[["distillery_connected", [0, 0, 0]], ["distillery_disconnected", [1.4, 0, 0]]])
def distillery():
    return copper_still("block/distillery", ["distillery_connected", "distillery_disconnected"])


@tex("block/flask", "flask", "flask", "refined original",
     "Copper receiver flask, same build as the distillery. " + STILL_NOTE + ", the lower glasses "
     "show the collected amber distillate.",
     "translucent", size=(128, 128), mock=[["flask", [0, 0, 0]]])
def flask():
    return copper_still("block/flask", ["flask"])


# ---------------- mixing table: magnetic stirrer hotplate ----------------
def mixing_paint(idx, f, rect, org):
    blue = [C("#27014a"), BLUE[0], BLUE[1], BLUE[2], BLUE[3]]

    def enamel(i, j, w, h, x, y):
        if j == 0 or i == 0:
            return blue[4]
        if j == h - 1 or i == w - 1:
            return blue[1]
        return blue[2] if h2(x, y, 31) > 0.08 else blue[3]

    if idx == 0:                                         # hotplate: aluminium rim, ceramic top
        if f != "up":
            return lambda i, j, w, h, x, y: STEEL[6] if j == 0 else STEEL[4]
        def plate(i, j, w, h, x, y):
            ring = min(i, j, w - 1 - i, h - 1 - j)
            if ring == 0:
                return STEEL[7] if i == 0 or j == 0 else STEEL[3]
            if ring < 4:
                return STEEL[5] if (ring == 1 and (i == 1 or j == 1)) else STEEL[4] if h2(x, y, 3) > 0.2 else STEEL[5]
            if ring == 4:
                return STEEL[3]
            return ENAMEL[4] if h2(x, y, 9) > 0.12 else ENAMEL[3]
        return plate
    if idx in (1, 6):                                    # blue enamel body, sloped control panel
        if f == "down":
            return lambda i, j, w, h, x, y: STEEL[1] if (i + j) % 7 else STEEL[2]
        if idx == 6 and f == "up":
            def panel(i, j, w, h, x, y):
                if 2 <= i <= w - 3 and 2 <= j <= 6:       # temperature display window
                    if j in (2, 6) or i in (2, w - 3):
                        return IRON[2]
                    return C("#ca2e11") if (i + j) % 2 and j == 4 else IRON[0]
                return enamel(i, j, w, h, x, y)
            return panel
        return enamel
    if idx in (2, 3, 4, 5):                              # rubber feet
        return lambda i, j, w, h, x, y: IRON[1] if f != "up" else IRON[2]
    if idx in (7, 10):                                   # knobs: black, white pointer
        if f == "up":
            return lambda i, j, w, h, x, y: W if (i == 1 and j < 3) else IRON[2] if i + j < 3 else IRON[1]
        return lambda i, j, w, h, x, y: IRON[2] if j == 0 else IRON[0]
    if idx == 8:
        return lambda i, j, w, h, x, y: C("#fc0000") if f == "up" else C("#ca2e11")
    if idx == 9:
        return lambda i, j, w, h, x, y: C("#0ed145") if f == "up" else C("#1bc35d")
    if 11 <= idx <= 18:                                  # beaker glass: rim, edges, base
        def glassedge(i, j, w, h, x, y):
            if org[y, x, 3] < 128:
                return GLASS[3], 64                       # pane: pale glass, partial alpha
            if j == 0:
                return W
            if j == h - 1:
                return GLASS[1]
            if i == 0:
                return GLASS[5]
            return GLASS[3] if i < w - 1 else GLASS[2]
        return glassedge
    if idx == 19:                                        # beaker bottom with PTFE stir bar
        def base(i, j, w, h, x, y):
            ring = min(i, j, w - 1 - i, h - 1 - j)
            if ring == 0:
                return GLASS[2]
            if f == "up" and abs(i - j) <= 1 and 4 <= i <= w - 5:
                return W if i - j <= 0 else ENAMEL[2]
            return GLASS[4] if ring == 1 else GLASS[3]
        return base
    return None


@tex("block/mixing_table", "mixing_table", "mixing_table", "refined original",
     "Lab magnetic stirrer hotplate: blue enamel body and sloped control panel (the original "
     "blue kept) with a small red temperature display, black knobs with white pointers (were "
     "teal), red and green pilot lamps, an aluminium-rimmed white ceramic hot plate, and the "
     "octagonal glass beaker: white rim, pale glass edges, a glass base with a white PTFE stir "
     "bar. The beaker panes were alpha 0, they are now pale glass at alpha 64: opaque frosted "
     "glass in the current SOLID layer, tinted see-through glass if the block moves to "
     "TRANSLUCENT (see model changes).",
     "translucent", size=(128, 128), mock=[["mixing_table", [0, 0, 0]]])
def mixing_table():
    size = (128, 128)
    c, org = uv_canvas("block/mixing_table", size)
    for idx, name, f, r in model_faces("mixing_table", size):
        fn = mixing_paint(idx, f, r, org)
        if fn is not None:
            paint_rect(c, org, r, fn, keep_mask=not 11 <= idx <= 18)
    return c.image()


# ---------------- wooden vat (mash tub) ----------------
@tex("block/wooden_vat", "wooden_vat", "wooden_vat", "refined original",
     "Oak mash tub: vertical staves with dark seams and grain, three iron hoops at the original "
     "rows (the separate ring elements use the top hoop rows), a darker damp inside with a mash "
     "stain line, a board floor, and the stave tops as end grain round the open rim. The unused "
     "top-left block copies the floor.",
     "cutout", size=(128, 64), mock=[["wooden_vat", [0, 0, 0]]])
def wooden_vat():
    size = (128, 64)
    c, org = uv_canvas("block/wooden_vat", size)
    seam, dark, base, lit, hi = OAK[0], OAK[1], OAK[2], OAK[3], OAK[4]

    def staves(inside):
        def fn(i, j, w, h, x, y):
            k, q = divmod(i, 4)
            if q == 3:
                return seam
            if not inside and (y in (34, 39, 44) or y in (35, 40, 45)):
                hoop = y in (34, 39, 44)
                return (IRON[4] if hoop else IRON[1]) if (i % 9) else STEEL[5]   # hoop with a rivet
            if not inside and y in (36, 41, 46):
                return dark                               # hoop shadow
            col = lit if q == 0 else base
            if h2(k, j // 3, 17 + inside) < 0.25 and q == 1:
                col = dark                                # grain
            if inside:
                col = {lit: base, base: dark, dark: seam}.get(col, col)
                if j >= h - 5:
                    col = DARKWOOD[1] if j > h - 5 else DARKWOOD[3]    # damp mash line
            return col
        return fn

    def floor(i, j, w, h, x, y):
        k, q = divmod(j, 4)
        if q == 3:
            return DARKWOOD[0]
        col = DARKWOOD[3] if q == 0 else DARKWOOD[2]
        if h2(i // 3, k, 23) < 0.2:
            col = DARKWOOD[1]
        return col

    def rim(i, j, w, h, x, y):
        if i in (0, w - 1) or j in (0, h - 1):
            return hi if (i + j) % 4 else seam            # stave end grain
        return None

    paint_rect(c, org, (32, 32, 64, 48), staves(False))
    paint_rect(c, org, (0, 32, 32, 48), staves(True))
    paint_rect(c, org, (32, 0, 64, 32), floor)
    paint_rect(c, org, (0, 0, 32, 32), floor, keep_mask=False)
    paint_rect(c, org, (64, 0, 96, 32), rim)
    return c.image()


# ---------------- bottle rack ----------------
@tex("block/bottle_rack", "bottle_rack", "bottle_rack", "refined original",
     "Dark-stained oak wine rack: side walls of vertical boards with grain and lit front "
     "edges, shelves as boards running along the rack with a dark groove that cradles the "
     "bottles. The unused lavender patch of the original is kept (it becomes opaque in the "
     "palette lock).",
     "cutout", size=(64, 64), mock=[["bottle_rack", [0, 0, 0]]])
def bottle_rack():
    size = (64, 64)
    c, org = uv_canvas("block/bottle_rack", size)
    wood = [DARKWOOD[0], DARKWOOD[1], DARKWOOD[2], DARKWOOD[3], DARKWOOD[4]]
    wall = edge_shade(boards(wood, 141, horizontal=False, pitch=4, joints=False), wood[0], wood[4])
    shelf_b = boards(wood, 142, horizontal=False, pitch=5, joints=False)

    def shelf(i, j, w, h, x, y):
        if i == w // 2:
            return wood[0]                                # bottle groove
        if i == w // 2 - 1:
            return wood[1]
        if j == 0:
            return wood[4]
        return shelf_b(i, j, w, h)
    for idx, name, f, r in model_faces("bottle_rack", size):
        w, h = r[2] - r[0], r[3] - r[1]
        if "wall" in name:
            fn = (lambda i, j, w, h, x, y: wall(i, j, w, h)) if min(w, h) > 1 else \
                (lambda i, j, w, h, x, y: wood[4] if (i + j) % 5 else wood[3])
        elif f in ("up", "down") and min(w, h) > 1:
            fn = shelf if f == "up" else (lambda i, j, w, h, x, y: shelf_b(i, j, w, h))
        else:
            fn = lambda i, j, w, h, x, y: wood[4] if (i + j) % 4 else wood[3]
        paint_rect(c, org, r, fn)
    return c.image()


# ---------------- tray ----------------
@tex("block/tray", "tray", "tray", "refined original",
     "Dark steel drying tray: a perforated sheet (a grid of dark holes) with a soft sheen, "
     "lit rolled edges and steel handles (the original dark grey kept).",
     "cutout", size=(64, 64), mock=[["tray", [0, 0, 0]]])
def tray():
    size = (64, 64)
    c, org = uv_canvas("block/tray", size)
    for idx, name, f, r in model_faces("tray", size):
        w, h = r[2] - r[0], r[3] - r[1]
        if name == "base" and f == "up":
            def fn(i, j, w, h, x, y):
                if i in (0, w - 1) or j in (0, h - 1):
                    return STEEL[2]
                if i % 2 == 1 and j % 2 == 1 and 1 < i < w - 2 and 1 < j < h - 2:
                    return IRON[0]                         # perforation
                return STEEL[2] if (i + j) % 7 else STEEL[3]
        elif name == "base":
            fn = lambda i, j, w, h, x, y: STEEL[1] if (i * 3 + j) % 5 else STEEL[2]
        elif "handle" in name:
            fn = lambda i, j, w, h, x, y: STEEL[6]
        else:
            fn = lambda i, j, w, h, x, y, f=f: STEEL[5] if f == "up" else STEEL[3] if f != "down" else STEEL[1]
        paint_rect(c, org, r, fn)
    return c.image()


# ======================================================================
#  Fluids: block/fluid/<name>_still (16x512, 32 frames) and _flow
#  (32x1024, 32 frames of 32x32). Every runtime use multiplies the texture
#  by the fluid colour (FluidBoxRenderer: GUI tanks, flask and mash tub
#  contents), so the textures are neutral grey ramps and the tint gives the
#  hue. Wine, ketchup and tomato juice are tinted orange in code: their
#  textures carry a red correction so texture x tint is the real red.
# ======================================================================
def _palette_ramps():
    from oslib import PALETTE_JSON
    return json.loads(PALETTE_JSON.read_text())["batch3_ramps"]


_PR = _palette_ramps()
FLUID_GREY = [C(h) for h in _PR["fluid_grey"]]


def grey_ramp(level, spread=(0.88, 0.94, 1.0, 1.05)):
    """Four neutral greys round `level` (0..1), snapped to fluid_grey."""
    out = []
    for f in spread:
        v = min(255, round(255 * level * f))
        out.append(min(FLUID_GREY + [W], key=lambda c: abs(c[0] - v)))
    return out


# name: (main tint, true colour in the tank, motion, ramp, seed, note)
FLUIDS = {
    "beer": ("#feaa08", "#e0a020", "bubbles", grey_ramp(0.91), 1,
             "lager: soft ripples with carbonation bubbles rising"),
    "cider": ("#edc13b", "#e8c060", "bubbles", grey_ramp(0.97), 2,
              "sparkling cider: lighter, finer bubbles"),
    "clear": ("#ffffff", "#e6eef0", "ripple", grey_ramp(0.93, (0.9, 0.95, 1.0, 1.05)), 3,
              "clear spirit: faint ripples only, nearly invisible (alpha kept)"),
    "coffee": ("#a77d55", "#4a2c18", "sheen", grey_ramp(0.38), 4,
               "black coffee: dark, slow swirl with a lit sheen"),
    "ketchup": ("#ffaa08", "#a8180e", "thick", [C(h) for h in _PR["fluid_ketchup"]], 5,
                "ketchup: opaque, very slow broad folds"),
    "mead": ("#e9ae3b", "#d89a2a", "ripple", grey_ramp(0.91), 6,
             "mead: honey-gold, slow ripples with glints"),
    "rice_wine": ("#cac4b2", "#cac4b2", "cloudy", grey_ramp(0.97, (0.86, 0.93, 1.0, 1.04)), 7,
                  "sake / rice wine: cloudy, drifting milky swirls"),
    "rum_mature": ("#feaa08", "#8a4a14", "ripple", grey_ramp(0.50), 8,
                   "dark aged rum: deep amber-brown, ripples with glints"),
    "rum_semi_mature": ("#feaa08", "#c8862e", "ripple", grey_ramp(0.79), 9,
                        "young rum: lighter amber, ripples"),
    "slurry": ("#704e21", "#6e4c22", "specks", grey_ramp(0.98, (0.80, 0.90, 1.0, 1.0)), 10,
               "mash slurry: thick, slow, with drifting grain sediment"),
    "tea": ("#9bab62", "#9ba050", "ripple", grey_ramp(1.0, (0.86, 0.93, 1.0, 1.0)), 11,
            "green tea: clear, gentle ripples"),
    "tomato_juice": ("#ffaa08", "#b8281c", "specks", [C(h) for h in _PR["fluid_tomato_juice"]], 12,
                     "tomato juice: slow ripples with drifting pulp"),
    "wine": ("#feaa08", "#5a0f1c", "ripple", [C(h) for h in _PR["fluid_wine"]], 13,
             "red wine: deep red, ripples with glints"),
}


def fluid_alpha(path):
    a = np.array(original(path).convert("RGBA"))[..., 3]
    return int(np.median(a))


def _waves(seed, motion):
    r = rng(500 + seed)
    if motion == "thick":
        base = [(1, 1, 1), (-1, 1, 1), (1, 0, 1)]
    elif motion == "cloudy":
        base = [(1, 2, 1), (-2, 1, 1), (2, 2, 2), (-1, -2, 1)]
    else:
        base = [(1, 2, 1), (-2, 1, 1), (2, -1, 2), (3, 2, 2)]
    return [(kx, ky, kt, 1.0 / (1 + n * 0.6), r.random() * 6.283) for n, (kx, ky, kt) in enumerate(base)]


def fluid_frame(name, t, w, period, flow):
    """One frame (t of 32) as (w x w) list of ramp indices 0..3 (or 4 for
    the feature colour). Still: tileable cosine ripples (period 16 px in x
    and y, 32 frames in time) plus moving features. Flow: the same field
    stretched into vertical streaks that scroll down 1 px per frame."""
    tint, true, motion, ramp, seed, note = FLUIDS[name]
    waves = _waves(seed, motion)
    out = [[0] * w for _ in range(w)]
    lo = 0.36 if motion in ("thick", "specks") else 0.30
    for y in range(w):
        for x in range(w):
            if flow:
                yy = y - t                                   # scroll down 1 px per frame
                v = sum(a * math.cos(2 * math.pi * (2 * kx * x / period + ky * yy / period) + ph)
                        for kx, ky, kt, a, ph in waves)
                v += 0.5 * math.cos(2 * math.pi * (3 * x / period) + seed)  # streak columns
            else:
                v = sum(a * math.cos(2 * math.pi * (kx * x / period + ky * y / period + kt * t / 32) + ph)
                        for kx, ky, kt, a, ph in waves)
            tot = sum(a for *_, a, _ in waves) + (0.5 if flow else 0)
            q = (v / tot + 1) / 2                           # 0..1
            if motion == "thick":
                idx = 1 if q < 0.45 else 2
                if q < 0.2:
                    idx = 0
            else:
                idx = 0 if q < lo else 1 if q < 0.55 else 2 if q < 0.82 else 3
            out[y][x] = idx
    r = rng(900 + seed)
    if motion == "bubbles":                               # rise 0.5 px per frame, loop in 32
        n = 5 if name == "beer" else 7
        for b in range(n):
            bx, by = r.randrange(w), r.randrange(w)
            step = (t // 2) if not flow else t
            yy = (by - step) % w if not flow else (by + step) % w
            xx = (bx + (1 if (t // 8 + b) % 2 else 0)) % w
            out[yy][xx] = 3
            out[(yy + 1) % w][xx] = max(out[(yy + 1) % w][xx], 2)
    if motion == "specks":                                # drift 0.5 px per frame diagonally
        n = 7 if name == "slurry" else 6
        for b in range(n):
            bx, by = r.randrange(w), r.randrange(w)
            if flow:
                xx, yy = bx, (by + t) % w
            else:
                xx, yy = (bx + t // 2) % w, (by + t // 2) % w
            out[yy][xx] = 0
            if name == "tomato_juice":
                out[yy][(xx + 1) % w] = 3                  # pulp fleck
    if motion == "sheen":                                 # slow lit band crossing diagonally
        for y in range(w):
            for x in range(w):
                d = (x + y - (t * w // 16)) % w if not flow else (y - t) % w
                if d in (0, 1) and out[y][x] >= 1:
                    out[y][x] = 3 if d == 0 else 2
    return out


def fluid_texture(name, flow):
    path = f"block/fluid/{name}_{'flow' if flow else 'still'}"
    w = 32 if flow else 16
    alpha = fluid_alpha(path)
    ramp = FLUIDS[name][3]
    c = Canvas(w, w * 32)
    for t in range(32):
        fr = fluid_frame(name, t, w, w, flow)
        for y in range(w):
            for x in range(w):
                c.put(x, t * w + y, ramp[fr[y][x]], alpha)
    return c.image()


def _fluid_note(name, flow):
    tint, true, motion, ramp, seed, note = FLUIDS[name]
    red = name in ("wine", "ketchup", "tomato_juice")
    s = (f"{note[0].upper() + note[1:]}. " +
         ("Red-corrected texture (the code tints it orange " + tint + "), texture x tint = "
          if red else "Neutral grey texture, the runtime tint " + tint + " gives the colour, about ")
         + true + ". Alpha kept from the original.")
    if flow:
        s += (" Flow: the same material in vertical streaks scrolling down 1 px per frame "
              "(32 frames loop). Not used at runtime (getFlowTexture returns the still texture).")
    else:
        s += " 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still."
    return s


def _register_fluids():
    for name in FLUIDS:
        for flow in (False, True):
            kind = "flow" if flow else "still"
            path = f"block/fluid/{name}_{kind}"
            tex(path, f"fluid_{name}", "fluid", "refined original", _fluid_note(name, flow),
                "translucent", size=(32, 1024) if flow else (16, 512), frames=32,
                tint=FLUIDS[name][0], variant=kind, mock="fluid")(
                (lambda n, f: lambda: fluid_texture(n, f))(name, flow))


_register_fluids()
