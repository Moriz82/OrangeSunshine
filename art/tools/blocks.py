"""Batch-2 block textures: crops, plants and ores (16x16, light from the top-left).

Same conventions as sprites.py: every texture is drawn as code, palette-locked
by build_sprites.py (`--batch 2`, block palette with the vanilla stone greys)
and written under the file name the current model references. Nothing here
touches disk.

Plants are drawn for the vanilla `cross` / `crop` render: no outline (vanilla
plants have none), rooted on the bottom row, 3-4 tone ramps lit from the
top-left, binary alpha. Stems that continue into the block above (stacking
crops, two-block plants) leave the top edge on the same column.

Registry entry fields (as sprites.py, plus):
  family   plant / ore group for the contact sheet (one card per family)
  stage    stage index inside the family (None for single textures)
  model    block model (models/block/<model>.json) used for the mock render
"""
from __future__ import annotations

import math
import random

from oslib import Sprite, shift
from sprites import C, STEM, CUBE_CAP, CACTUS, W0, W1, balls, mushroom

BTEX = "common/src/main/resources/assets/orangesunshine/textures/block/"
REGISTRY: list[dict] = []


def block(name, id, family, source, note, stage=None, model=None, also=(), variant=None):
    """Register fn as the texture `name` (block/<name>.png). `also`: more file
    names that get the same image (Psychedelicraft-named duplicates)."""
    def deco(fn):
        out = [BTEX + n + ".png" for n in (name, *also)]
        REGISTRY.append(dict(id=id, out=out, source=source, before=("BASE", BTEX + name + ".png"),
                             note=note, variant=variant if variant is not None else
                             (f"{'top ' if family.endswith('_top') else ''}stage {stage}"
                              if stage is not None else None),
                             batch="2", fn=fn, name=name, family=family, stage=stage,
                             model=name if model is None and variant != "unused" else model))
        return fn
    return deco


def staged(names, id, family, source, notes, model=None, also=None):
    """Register one drawing function for every stage: fn(stage) -> Sprite."""
    def deco(fn):
        for i, n in enumerate(names):
            num = n[len(n.rstrip("0123456789")):]     # stage number from the file name
            block(n, id, family, source, notes[i], stage=int(num) if num else i,
                  model=(model[i] if isinstance(model, (list, tuple)) else model or n),
                  also=(also[i],) if also else ())(lambda i=i: fn(i))
        return fn
    return deco


# ======================================================================
#  drawing kit
# ======================================================================
def H(*hexes):
    return [C(h) for h in hexes]


LX, LY = -0.7071, -0.7071          # light direction on the texture (top-left)


def _width(shape, t):
    if shape == "round":
        return math.sqrt(max(0.0, 1 - (2 * t - 1) ** 2))
    if shape == "lance":
        return math.sin(math.pi * min(1.0, t ** 0.85)) * (1 - 0.25 * t)
    if shape == "broad":
        return math.sin(math.pi * min(1.0, t ** 0.62))
    if shape == "heart":
        return math.sin(math.pi * min(1.0, t ** 0.55)) * (0.75 + 0.25 * (t < 0.35))
    return math.sin(math.pi * min(1.0, t ** 0.75))           # ovate


def leaf(s, x, y, ang, ln, wd, ramp, rib=None, shape="ovate", droop=0.0, vein=None, keep=None,
         edge=True):
    """One leaf blade from its base (x, y) towards `ang` degrees (0 = up,
    90 = right). ramp = (dark, mid, light). The half that faces the top-left
    light is `light`, the other `mid`. With `edge` the blade's own lower and
    right border turns `dark`, so overlapping leaves stay separate.
    droop bends the blade towards the ground. `keep(x, y)` may veto pixels."""
    a = math.radians(ang)
    ux, uy = math.sin(a), -math.cos(a)
    nx, ny = -uy, ux
    lit_pos = (nx * LX + ny * LY) >= 0
    R = int(ln + wd + abs(droop) * ln + 2)
    dark, mid, light = ramp[0], ramp[1], ramp[2]
    layer = {}
    for py in range(int(y) - R, int(y) + R + 1):
        for px in range(int(x) - R, int(x) + R + 1):
            rx, ry = px + 0.5 - x, py + 0.5 - y
            t = (rx * ux + ry * uy) / ln
            for _ in range(3):
                dy = droop * ln * max(t, 0.0) ** 2
                t = (rx * ux + (ry - dy) * uy) / ln
            dy = droop * ln * max(t, 0.0) ** 2
            d = rx * nx + (ry - dy) * ny
            if not -0.05 <= t <= 1.0:
                continue
            w = wd * _width(shape, max(t, 0.0)) + 0.32
            if abs(d) > w:
                continue
            if keep and not keep(px, py):
                continue
            lit = (d >= 0) == lit_pos
            if rib is not None and abs(d) < 0.42 and 0.12 < t < 0.88 and ln >= 4:
                c = rib
            elif vein is not None and ln >= 5 and abs(abs(d) - w * 0.5) < 0.3 and 0.25 < t < 0.75 \
                    and int(t * ln) % 2 == 0:
                c = vein
            elif lit:
                c = light if t < 0.85 else mid
            else:
                c = mid
            layer[(px, py)] = c
    for (px, py), c in layer.items():
        if edge and c != rib and ((px, py + 1) not in layer or (px + 1, py) not in layer) \
                and (px, py - 1) in layer:
            c = dark
        s.put(px, py, c)
    return s


FAN7 = [(0, -7), (-3, -6), (3, -6), (-5, -4), (5, -4), (-5, -1), (5, -1)]


def fan(s, bx, by, ang, scale, ramp, n=7):
    """Palmate cannabis fan leaf as 1 px leaflets from the base (bx, by): the
    7-leaflet layout FAN7 (pointing up) scaled and turned by `ang` degrees.
    Thin leaflets keep open gaps, so the hand shape reads at 16 px. The
    centre and upper-left leaflets are lit, the right ones mid / dark."""
    dark, mid, light = ramp
    a = math.radians(ang)
    ca, sa = math.cos(a), math.sin(a)
    tips = FAN7[:n]
    for i in sorted(range(len(tips)), key=lambda i: -abs(tips[i][0])):
        dx, dy = tips[i][0] * scale, tips[i][1] * scale
        rx, ry = dx * ca - dy * sa, dx * sa + dy * ca
        pts = _line(bx, by, int(round(bx + rx)), int(round(by + ry)))
        for j, (x, y) in enumerate(pts):
            if i == 0:
                c = light
            elif rx < 0:
                c = light if i in (1, 3) else mid
            else:
                c = mid if i in (2, 4) else dark
            if j / max(1, len(pts) - 1) > 0.85 and len(pts) > 4:
                c = mid if c == light else dark
            s.put(x, y, c)
    return s


def _line(x0, y0, x1, y1):
    pts = []
    dx, dy = abs(x1 - x0), -abs(y1 - y0)
    sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
    err = dx + dy
    while True:
        pts.append((x0, y0))
        if x0 == x1 and y0 == y1:
            return pts
        e2 = 2 * err
        if e2 >= dy:
            err += dy
            x0 += sx
        if e2 <= dx:
            err += dx
            y0 += sy


def stem(s, pts, c, lit=None):
    """Polyline stem through pixel points. `lit`: colour for the pixel left of
    each vertical step (2 px wide stems: lit left, `c` right)."""
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        s.line(x0, y0, x1, y1, c)
        if lit is not None:
            s.line(x0 - 1, y0, x1 - 1, y1, lit)
    return s


def stamp(s, x, y, rows, legend):
    """Paint a small ASCII grid with its top-left at (x, y)."""
    s.grid(rows, legend, ox=x, oy=y)
    return s


def rng(seed):
    return random.Random(seed)


# ======================================================================
#  colours
# ======================================================================
CANNA = H("#21440e", "#3d7d30", "#60873b")          # weed_leaf item ramp (dark, mid, light)
CANNA_D = H("#19350b", "#304f12", "#467230")
STALK = H("#304f12", "#467230", "#60873b")
BUDS = H("#467230", "#74a54b", "#8aaf36")
PISTIL = C("#f47204")
PISTIL_W = C("#f7efd4")
FROST = C("#d0e571")

COCA = H("#21440e", "#4a933c", "#8aaf36")            # coca_leaf item ramp
COCA_D = H("#19350b", "#304f12", "#4a933c")
COCA_TWIG = H("#563f28", "#805c36", "#9e7143")
DRUPE = H("#8f0f29", "#ca2e11", "#fc0000")

TOBA = H("#304f12", "#4a933c", "#74a54b")            # tobacco item ramp, lighter (living leaf)
TOBA_D = H("#21440e", "#3d7d30", "#4a933c")
TOBA_RIB = C("#8cb182")
TOBA_PINK = H("#c95f8c", "#ef8fb4", "#f3c4ac")

SOIL = H("#402810", "#563f28")


# ======================================================================
#  Cannabis (weed_stage*, written to cannabis_stage* too)
# ======================================================================
WEED_NOTES = [
    "Seedling: two round cotyledons and the first pair of single serrated true leaves on a "
    "short stem.",
    "Young plant: stem with two nodes of 5-leaflet fan leaves (serrated, narrow leaflets), lit "
    "from the top-left.",
    "Vegetative bush: the wide OS silhouette kept, now built from real 7-leaflet fan leaves "
    "around a central stalk.",
    "Flowering: full-height plant, frosty light-green colas at the top and side branches with "
    "orange and white pistils. Stalk leaves the top edge so stacked blocks connect.",
]


@staged([f"weed_stage{i}" for i in range(4)], "cannabis", "cannabis", "refined original",
        WEED_NOTES, also=[f"cannabis_stage{i}" for i in range(4)])
def weed(stage):
    s = Sprite()
    if stage == 0:
        stamp(s, 4, 12, ["LL...MM", "LLL.MMM"], {"L": CANNA[2], "M": CANNA[1]})
        fan(s, 7, 12, -30, 0.5, CANNA, n=3)
        fan(s, 8, 12, 30, 0.5, CANNA, n=3)
        s.vline(7, 12, 15, STALK[1])
        return s
    if stage == 1:
        fan(s, 6, 12, -70, 0.75, CANNA, n=5)
        fan(s, 9, 12, 70, 0.75, CANNA, n=5)
        fan(s, 7, 8, 0, 0.65, CANNA, n=5)
        s.vline(7, 8, 15, STALK[1])
        return s
    if stage == 2:
        fan(s, 5, 13, -75, 0.85, CANNA_D)
        fan(s, 10, 13, 75, 0.85, CANNA_D)
        fan(s, 6, 9, -45, 0.7, CANNA, n=5)
        fan(s, 9, 9, 45, 0.7, CANNA, n=5)
        fan(s, 7, 6, 0, 0.8, CANNA)
        s.vline(7, 6, 15, STALK[1]); s.vline(8, 10, 15, STALK[0])
        s.hline(5, 7, 13, STALK[1]); s.hline(8, 10, 13, STALK[0])
        return s
    fan(s, 5, 13, -78, 0.9, CANNA_D)
    fan(s, 10, 13, 78, 0.9, CANNA_D)
    fan(s, 6, 9, -50, 0.7, CANNA, n=5)
    fan(s, 9, 9, 50, 0.7, CANNA, n=5)
    s.vline(7, 0, 15, STALK[1]); s.vline(8, 10, 15, STALK[0])
    s.hline(5, 7, 13, STALK[1]); s.hline(8, 10, 13, STALK[0])
    s.line(7, 8, 3, 5, STALK[1]); s.line(8, 8, 12, 5, STALK[0])
    cola(s, 5, 0, COLA_MAIN)
    cola(s, 2, 3, COLA_SIDE)
    cola(s, 11, 3, COLA_SIDE)
    return s


COLA_LEG = {"C": BUDS[2], "c": BUDS[1], "b": BUDS[0], "B": STALK[0], "f": FROST, "o": PISTIL,
            "w": PISTIL_W, "l": CANNA[2]}
COLA_MAIN = [
    "..f..",
    ".Cco.",
    "lfcbl",
    "oCcbB",
    ".Ccob",
    "wCfbB",
    "lCcob",
    ".ocbB",
    "..bB.",
]
COLA_SIDE = [
    ".f.",
    "Cco",
    "fcb",
    "oCb",
    "wcB",
    ".b.",
]


def cola(s, x, y, rows):
    """Flower cola stamp (top-left at x, y): lumpy calyx stack lit from the
    top-left, sugar-leaf tips, frost glints, orange and white pistils."""
    return stamp(s, x, y, rows, COLA_LEG)


# ======================================================================
#  Coca (crop model)
# ======================================================================
COCA_NOTES = [
    "Seedlings in the row: short reddish twigs with pairs of small oval coca leaves.",
    "Young shrubs: straight reddish-brown twigs, alternate oval leaves, lighter undersides.",
    "Bushy shrub: dense oval leaves on straight branches (the OS bushy block kept).",
    "Mature shrub with clusters of glossy red drupes along the branches, the OS red dots kept.",
]


@staged([f"coca_stage{i}" for i in range(4)], "coca", "coca", "refined original", COCA_NOTES)
def coca(stage):
    s = Sprite()
    h = (5, 9, 13, 15)[stage]
    ln = (2.0, 2.6, 3.0, 3.2)[stage]
    shrubs = [(3, 0), (8, 1), (12, 0)]
    r = rng(40 + stage)
    leaves = []
    for k, (px, dh) in enumerate(shrubs):
        top = 15 - h + dh + r.randint(0, 1)
        s.vline(px, top + 1, 15, COCA_TWIG[1])
        if stage >= 2:                                   # side twigs
            s.line(px, 12, px - 2, 9, COCA_TWIG[1])
            s.line(px, 10, px + 2, 7, COCA_TWIG[0])
        y = 14 - (stage == 0)
        side = 1 if k % 2 else -1
        while y > top:
            leaves.append((px + 0.5, y + 0.5, side * (48 + 12 * r.random()), ln, y))
            side = -side
            y -= 2 if stage else 1
        leaves.append((px + 0.5, top + 1.0, r.choice((-12, 12)), ln * 0.85, top))
    for i, (x, y, a, l, row) in enumerate(sorted(leaves, key=lambda t: t[4])):
        leaf(s, x, y, a, l, 0.95 + 0.1 * stage, COCA_D if i % 3 == 0 else COCA, shape="ovate", droop=0.05)
    if stage == 3:
        for (x, y) in ((3, 6), (8, 4), (12, 7), (5, 10), (10, 11), (1, 9), (14, 10)):
            stamp(s, x, y, ["rR", "dr"], {"r": DRUPE[1], "R": DRUPE[2], "d": DRUPE[0]})
    return s


# ======================================================================
#  Tobacco (cross, bottom + top)
# ======================================================================
TOB_NOTES = [
    "Seedling rosette: a few broad Nicotiana leaves flat on the ground.",
    "Young plant: broad pale-ribbed leaves spreading from a short stem.",
    "Large plant: huge drooping leaves, alternate, sessile, pale midribs.",
    "Full bottom block: thick stalk to the top edge, the biggest leaves low and drooping (the top "
    "block grows from here).",
]
TOBT_NOTES = [
    "Top block: stalk with smaller upper leaves narrowing to the tip.",
    "Top block: the flower panicle forms, green buds on branching stems.",
    "Top block: pink trumpet flowers open on the panicle (true N. tabacum pink).",
    "Top block: pink flowers and brown seed capsules, the plant is ready.",
]


@staged([f"tobacco_stage{i}" for i in range(4)], "tobacco", "tobacco", "refined original", TOB_NOTES)
def tobacco_bottom(stage):
    s = Sprite()
    if stage == 0:
        tob_leaf(s, 7.0, 14.5, -76, 4.2, 1.6, 0.18, TOBA_D)
        tob_leaf(s, 8.5, 14.5, 78, 3.8, 1.5, 0.18, TOBA)
        tob_leaf(s, 7.5, 14.5, -8, 2.8, 1.2, 0.0, TOBA)
        return s
    if stage == 1:
        s.vline(7, 8, 15, TOBA[1])
        tob_leaf(s, 7.0, 14.0, -70, 5.6, 2.1, 0.32, TOBA_D)
        tob_leaf(s, 8.5, 12.5, 66, 5.2, 2.0, 0.3, TOBA)
        tob_leaf(s, 7.0, 10.5, -42, 4.2, 1.6, 0.2, TOBA)
        tob_leaf(s, 7.5, 8.6, 6, 2.8, 1.2, 0.0, TOBA)
        return s
    if stage == 2:
        s.vline(7, 3, 15, TOBA[1]); s.vline(8, 6, 15, TOBA[0])
        tob_leaf(s, 7.0, 14.0, -74, 7.0, 2.6, 0.4, TOBA_D)
        tob_leaf(s, 8.5, 12.0, 72, 6.6, 2.5, 0.38, TOBA_D)
        tob_leaf(s, 7.0, 9.4, -52, 5.6, 2.2, 0.3, TOBA)
        tob_leaf(s, 8.5, 7.0, 46, 4.8, 1.9, 0.25, TOBA)
        tob_leaf(s, 7.5, 3.6, 4, 2.8, 1.2, 0.0, TOBA)
        return s
    s.vline(7, 0, 15, TOBA[1]); s.vline(8, 0, 15, TOBA[0])
    tob_leaf(s, 7.0, 14.2, -78, 7.6, 2.8, 0.42, TOBA_D)
    tob_leaf(s, 8.5, 12.0, 76, 7.4, 2.8, 0.42, TOBA_D)
    tob_leaf(s, 7.0, 8.8, -60, 6.6, 2.5, 0.35, TOBA)
    tob_leaf(s, 8.5, 6.2, 54, 6.0, 2.3, 0.3, TOBA)
    tob_leaf(s, 7.0, 3.0, -38, 4.6, 1.8, 0.2, TOBA)
    tob_leaf(s, 8.5, 1.0, 30, 3.6, 1.5, 0.1, TOBA)
    return s


def tob_leaf(s, x, y, a, ln, wd, droop, ramp):
    """Broad sessile Nicotiana leaf: wide elliptic blade, pale midrib."""
    leaf(s, x, y, a, ln, wd, ramp, rib=TOBA_RIB if ln >= 5 else None, shape="broad", droop=droop)


@staged([f"tobacco_top_stage{i}" for i in range(4)], "tobacco", "tobacco_top", "refined original",
        TOBT_NOTES)
def tobacco_top(stage):
    s = Sprite()
    top = 8 if stage == 0 else 4
    s.vline(7, top, 15, TOBA[1]); s.vline(8, top + 3, 15, TOBA[0])
    tob_leaf(s, 7.0, 14.6, -66, 5.4, 2.0, 0.3, TOBA_D)
    tob_leaf(s, 8.5, 12.4, 60, 4.8, 1.8, 0.26, TOBA)
    tob_leaf(s, 7.0, 10.0, -44, 3.6, 1.4, 0.14, TOBA)
    if stage == 0:
        tob_leaf(s, 7.5, 8.6, 4, 2.6, 1.1, 0.0, TOBA)
        return s
    stem(s, [(7, 7), (4, 4), (3, 2)], TOBA[1])
    stem(s, [(8, 6), (11, 3), (12, 2)], TOBA[0])
    stem(s, [(7, 5), (7, 1)], TOBA[1])
    stem(s, [(6, 6), (5, 4)], TOBA[1]); stem(s, [(9, 5), (10, 4)], TOBA[0])
    tips = [(3, 2), (12, 2), (7, 1), (5, 4), (10, 4)]
    for i, (x, y) in enumerate(tips):
        if stage == 1:
            stamp(s, x, y - 1, ["b", "B"], {"b": TOBA[2], "B": TOBA[1]})
        elif stage == 2 or i % 2 == 0:
            stamp(s, x - 1, y - 2, [".P.", "pPp", ".t."],
                  {"p": TOBA_PINK[0], "P": TOBA_PINK[1], "t": TOBA_PINK[2]})
        else:
            stamp(s, x, y - 1, ["c", "d"], {"c": C("#9e7143"), "d": C("#563f28")})
    return s


# ======================================================================
#  Coffea (cross, bottom stage0..7 + top stage0..3)
# ======================================================================
COFFEE = H("#19350b", "#385d2a", "#4f8350")
COFFEE_B = H("#0c2715", "#304f12", "#467230")
GLOSS = C("#729562")
WOOD = H("#3f3428", "#563f28", "#6b5235")
CHERRY_G = H("#467230", "#74a54b", "#8aaf36")
CHERRY_Y = H("#aa4521", "#ee9f01", "#ffd906")
CHERRY_R = H("#5c1724", "#8f0f29", "#ca2e11")
BLOSSOM = {"w": W0, "W": W1, "y": C("#eee3ab")}

COFFEA_NOTES = [
    "Seedling ('butterfly' stage): short woody stem with two round cotyledons.",
    "Young shrub: two pairs of glossy dark-green elliptic leaves on a woody stem.",
    "Shrub: horizontal side branches start, leaf pairs held flat, a gloss pixel on each leaf.",
    "Full bottom block: stem to the top edge, three tiers of side branches with leaf pairs.",
    "Flowering (texture present, not used by the current blockstate): white jasmine-like "
    "flower clusters at the leaf axils.",
    "Green cherries clustered along the branches (unused by the current blockstate).",
    "Cherries ripening green to yellow and red (unused by the current blockstate).",
    "Ripe red coffee cherries along every branch (unused by the current blockstate).",
]
COFFEAT_NOTES = [
    "Top block: the leader shoot continues with small glossy leaf pairs.",
    "Top block: full crown, white flower clusters at the axils.",
    "Top block: green cherries along the branches.",
    "Top block: ripe red cherries (also the potted coffea texture).",
]


def coffee_tier(s, y, reach, ramp=COFFEE, side_len=2.6):
    """One pair of plagiotropic side branches at row y with leaf pairs."""
    s.line(7, y, 7 - reach, y + 1, WOOD[2])
    s.line(8, y, 8 + reach, y + 1, WOOD[1])
    for k, x in enumerate(range(7 - reach + 1, 7, 2)):
        leaf(s, x + 0.5, y + 0.5, -150, side_len * 0.8, 0.9, ramp, shape="ovate", droop=-0.05)
        leaf(s, x + 0.5, y + 1.0, -30, side_len, 1.0, ramp, shape="ovate", droop=0.1)
    for k, x in enumerate(range(8 + reach - 1, 8, -2)):
        leaf(s, x + 0.5, y + 0.5, 150, side_len * 0.8, 0.9, COFFEE_B, shape="ovate", droop=-0.05)
        leaf(s, x + 0.5, y + 1.0, 30, side_len, 1.0, COFFEE_B, shape="ovate", droop=0.1)
    leaf(s, 7 - reach + 0.5, y + 1.0, -84, side_len, 1.0, ramp, shape="ovate", droop=0.15)
    leaf(s, 8 + reach + 0.5, y + 1.5, 84, side_len, 1.0, COFFEE_B, shape="ovate", droop=0.15)


def gloss(s, ramp=COFFEE):
    for (x, y) in s.filled():
        if s.get(x, y) == ramp[2] and s.get(x - 1, y) is None and (x + y) % 3 == 0:
            s.put(x, y, GLOSS)


def coffee_fruit(s, spots, kind, seed):
    r = rng(seed)
    for (x, y) in spots:
        if kind == "flower":
            stamp(s, x - 1, y - 1, [".w.", "wyW", ".W."], BLOSSOM)
            continue
        for (dx, dy) in ((0, 0), (1, 0), (0, 1)):
            if kind == "mix":
                rp = r.choice((CHERRY_G, CHERRY_Y, CHERRY_R, CHERRY_R))
            else:
                rp = {"green": CHERRY_G, "red": CHERRY_R}[kind]
            s.put(x + dx, y + dy, rp[2] if (dx, dy) == (0, 0) else rp[1])
        s.put(x + 1, y + 1, (CHERRY_R if kind != "green" else CHERRY_G)[0])


COFFEE_SPOTS = [(3, 5), (11, 5), (5, 9), (10, 9), (2, 12), (12, 12)]
COFFEE_TOP_SPOTS = [(4, 4), (10, 4), (3, 9), (11, 9), (6, 12), (9, 12)]


@staged([f"coffea_stage{i}" for i in range(8)], "coffea", "coffea", "redrawn", COFFEA_NOTES)
def coffea_bottom(stage):
    s = Sprite()
    if stage == 0:
        s.vline(7, 12, 15, WOOD[2])
        leaf(s, 7.0, 12.5, -70, 2.8, 1.3, COFFEE, shape="round", edge=False)
        leaf(s, 8.0, 12.5, 70, 2.8, 1.3, COFFEE_B, shape="round", edge=False)
        return s
    if stage == 1:
        s.vline(7, 7, 15, WOOD[2])
        for (y, a, l) in ((12.5, 62, 3.6), (9.0, 48, 3.0)):
            leaf(s, 7.0, y, -a, l, 1.3, COFFEE, shape="ovate", droop=0.1)
            leaf(s, 8.0, y, a, l, 1.3, COFFEE_B, shape="ovate", droop=0.1)
        leaf(s, 7.5, 7.5, 0, 2.0, 0.8, COFFEE, shape="ovate")
        gloss(s)
        return s
    if stage == 2:
        s.vline(7, 3, 15, WOOD[2]); s.vline(8, 8, 15, WOOD[1])
        coffee_tier(s, 10, 5)
        coffee_tier(s, 6, 3, side_len=2.2)
        leaf(s, 7.5, 3.5, 0, 2.2, 0.8, COFFEE, shape="ovate")
        gloss(s)
        return s
    s.vline(7, 0, 15, WOOD[2]); s.vline(8, 0, 15, WOOD[1])
    coffee_tier(s, 11, 6)
    coffee_tier(s, 7, 5)
    coffee_tier(s, 3, 4, side_len=2.3)
    leaf(s, 7.0, 0.8, -30, 2.0, 0.8, COFFEE, shape="ovate")
    gloss(s)
    if stage >= 4:
        coffee_fruit(s, COFFEE_SPOTS, ("flower", "green", "mix", "red")[stage - 4], 70 + stage)
    return s


@staged([f"coffea_top_stage{i}" for i in range(4)], "coffea", "coffea_top", "redrawn", COFFEAT_NOTES)
def coffea_top(stage):
    s = Sprite()
    if stage == 0:
        s.vline(7, 8, 15, WOOD[2]); s.vline(8, 11, 15, WOOD[1])
        coffee_tier(s, 12, 4, side_len=2.4)
        leaf(s, 7.0, 9.5, -40, 2.4, 1.0, COFFEE, shape="ovate")
        leaf(s, 8.0, 9.5, 40, 2.4, 1.0, COFFEE_B, shape="ovate")
        leaf(s, 7.5, 8.5, 0, 1.8, 0.7, COFFEE, shape="ovate")
        gloss(s)
        return s
    s.vline(7, 1, 15, WOOD[2]); s.vline(8, 5, 15, WOOD[1])
    coffee_tier(s, 12, 6)
    coffee_tier(s, 8, 5)
    coffee_tier(s, 4, 3, side_len=2.2)
    leaf(s, 7.5, 1.5, 0, 2.0, 0.8, COFFEE, shape="ovate")
    gloss(s)
    coffee_fruit(s, COFFEE_TOP_SPOTS, ("flower", "green", "red")[stage - 1], 90 + stage)
    return s


# ======================================================================
#  Hop (cross)
# ======================================================================
HOP = H("#19350b", "#304f12", "#467230")
HOP_L = H("#21440e", "#3d7d30", "#60873b")
BINE = H("#304f12", "#4a6f40")
CONE = {"C": C("#d0e571"), "c": C("#b8c470"), "k": C("#8a9239"), "s": C("#4a6f40")}
HOPLEAF_L = [".l...", "lLl.l", ".lLLl", "..mLm", "...m."]
HOPLEAF_R = [r[::-1] for r in HOPLEAF_L]
HOP_NOTES = [
    "Shoot: a young bine with two small heart-shaped leaves.",
    "Climbing bine twining up, opposite 3-lobed coarse leaves.",
    "Bine to the top edge (stacks connect), several leaf pairs, curled growing tip.",
    "Hop cones: pale yellow-green papery strobiles hanging in clusters from the leaf axils.",
]


def hop_leaf(s, x, y, right, ramp=HOP_L):
    rows = HOPLEAF_R if right else HOPLEAF_L
    stamp(s, x, y, rows, {"l": ramp[2], "L": ramp[1], "m": ramp[0]} if not right else
          {"l": ramp[1], "L": ramp[2], "m": ramp[0]})


def bine(s, top):
    """Twining hop bine: a 1 px stem swinging around column 7-8."""
    for y in range(15, top - 1, -1):
        x = 7 + (1 if (y // 2) % 2 else 0)
        s.put(x, y, BINE[1] if x == 7 else BINE[0])


@staged([f"hop_stage{i}" for i in range(4)], "hop", "hop", "redrawn", HOP_NOTES)
def hop(stage):
    s = Sprite()
    if stage == 0:
        bine(s, 11)
        hop_leaf(s, 4, 11, False); hop_leaf(s, 8, 12, True)
        return s
    top = (0, 5, 0, 0)[stage]
    bine(s, top)
    rows = (6, 10) if stage == 1 else (2, 6, 10)
    for i, y in enumerate(rows):
        hop_leaf(s, 3, y + (i % 2), False)
        hop_leaf(s, 9, y + 1 - (i % 2), True, HOP)
    if stage >= 2:
        hop_leaf(s, 2, 12, False, HOP); hop_leaf(s, 10, 12, True, HOP)
    if stage == 1:
        s.put(6, 4, BINE[1]); s.put(6, 3, BINE[0])
    if stage == 3:
        for (x, y) in ((5, 4), (10, 7), (4, 9), (11, 2), (8, 12), (2, 6)):
            stamp(s, x, y, [".s.", "CcC", "ckc", ".c."], CONE)
    return s


# ======================================================================
#  Jimsonweed / belladonna / tomatoes (Solanaceae, shared early stages)
# ======================================================================
SOLA = H("#1b3624", "#3b5235", "#5d8152")
SOLA_B = H("#0c2715", "#2a441c", "#4a6f40")
SOLA_STEM = H("#3b5235", "#5d8152")
DATURA = {"w": W0, "W": W1, "g": C("#c6c6ce"), "t": C("#8cb182"), "k": C("#4a6f40")}
JIMSON_NOTES = [
    "Seedling: two narrow cotyledons on a short stem (stages 0-4 are shared with belladonna and "
    "tomatoes).",
    "First true leaf: ovate, dull green, on a long petiole above the cotyledons.",
    "Young plant: alternate ovate leaves spreading from a pale green stem.",
    "Taller young plant: three alternate leaves and a leaf bud at the tip.",
    "Bushy young plant forking at the top (last stage shared with tomatoes).",
    "Datura habit: forked stems, large coarsely toothed leaves (shared with belladonna).",
    "Closed green flower buds stand upright in the forks (shared with belladonna).",
    "Jimsonweed in flower: white trumpet flowers open upright in the forks, a spiny green "
    "thorn-apple capsule.",
]


def solanaceae(s, stage, ramp=SOLA, back=SOLA_B):
    """Shared young plant body, stage 0..6."""
    h = (3, 5, 8, 10, 12, 14, 15)[stage]
    top = 15 - h
    if stage <= 4:
        s.vline(7, top + 1, 15, SOLA_STEM[1])
    leaf(s, 7.0, 13.5, -78, 2.6 + 0.3 * min(stage, 2), 0.7, ramp, shape="lance")
    leaf(s, 8.0, 13.5, 78, 2.6 + 0.3 * min(stage, 2), 0.7, back, shape="lance")
    if stage == 0:
        return
    if stage < 4:
        # young plant: alternate single leaves on long petioles, spreading
        nodes = [(12.0, 4.2, 70), (9.5, 4.6, 64), (7.0, 4.6, 58), (4.5, 3.8, 48)][:stage + 1]
        for i, (y, l, a) in enumerate(nodes):
            if y < top + 1:
                continue
            side = -1 if i % 2 == 0 else 1
            leaf(s, 7.0 if side < 0 else 8.0, y, side * a, l, 1.5, ramp if side < 0 else back,
                 shape="ovate", droop=0.25)
    else:
        for i, (y, l, a) in enumerate([(12.5, 4.4, 72), (9.5, 4.2, 60)]):
            wd = 1.4 + 0.15 * stage
            leaf(s, 7.0, y, -a, l + 1.0, wd, ramp if i % 2 else back, shape="ovate", droop=0.2)
            leaf(s, 8.0, y - 1, a, l + 1.0, wd, back if i % 2 else ramp, shape="ovate", droop=0.2)
    if stage >= 4:
        # dichotomous fork: two thin stems, small leaves at the forks
        fy = 7
        s.vline(7, fy, 15, SOLA_STEM[1])
        s.line(7, fy, 4, top + 3, SOLA_STEM[1]); s.line(8, fy, 11, top + 3, SOLA_STEM[0])
        leaf(s, 4.0, top + 4.5, -70, 2.8, 1.1, ramp, shape="ovate", droop=0.15)
        leaf(s, 12.0, top + 4.5, 70, 2.8, 1.1, back, shape="ovate", droop=0.15)
        leaf(s, 7.0, fy + 0.5, -20, 2.2, 0.9, ramp, shape="ovate")
        if stage >= 5:
            s.line(4, top + 3, 2, top, SOLA_STEM[1]); s.line(4, top + 3, 5, top, SOLA_STEM[1])
            s.line(11, top + 3, 13, top, SOLA_STEM[0]); s.line(11, top + 3, 10, top, SOLA_STEM[0])
            leaf(s, 2.0, top + 2.0, -60, 2.0, 0.8, ramp, shape="ovate")
            leaf(s, 13.5, top + 2.0, 60, 2.0, 0.8, back, shape="ovate")
    else:
        leaf(s, 7.5, top + 1.5, 0, 1.8, 0.7, ramp, shape="ovate")


def toothed(s, ramp):
    """Notch every third pixel of the leaf rim (coarse Datura teeth)."""
    for (x, y) in s.filled():
        if s.get(x, y) in (ramp[0],) and (x * 3 + y) % 4 == 0 and s.get(x, y + 1) is None:
            s.put(x, y, None)


@staged([f"jimsonweed_stage{i}" for i in range(8)], "jimsonweed", "jimsonweed", "redrawn", JIMSON_NOTES)
def jimsonweed(stage):
    s = Sprite()
    solanaceae(s, min(stage, 6))
    if stage >= 5:
        toothed(s, SOLA)
        toothed(s, SOLA_B)
    if stage == 6:
        for (x, y) in ((4, 0), (9, 0), (7, 4)):
            stamp(s, x, y, ["t", "t", "t", "k"], DATURA)
    if stage == 7:
        for (x, y) in ((3, 0), (9, 0)):
            stamp(s, x, y, ["wWWg", ".wW.", ".wg.", ".t..", ".k.."], DATURA)
        stamp(s, 6, 3, [".k.k.", "kTtTk", ".tTt.", "kttTk", ".k.k."], dict(DATURA, T=C("#5d8152")))
    return s


BELLA = {"p": C("#5c3132"), "P": C("#99618e"), "k": C("#121212"), "K": C("#2c2c2c"),
         "h": C("#9a9aa8"), "g": C("#4a6f40")}
BELLA_NOTE = ("Belladonna ripe: the stage-6 body with drooping dull purple-brown bell flowers and "
              "glossy black berries sitting on green star calyces.")


@block("belladonna_stage7", "belladonna", "belladonna", "redrawn", BELLA_NOTE, stage=7)
def belladonna7():
    s = Sprite()
    solanaceae(s, 6, ramp=H("#1b3624", "#385d2a", "#4f8350"), back=SOLA_B)
    for (x, y) in ((1, 1), (13, 1), (7, 5)):
        stamp(s, x, y, [".g.", "PPP", "Ppp", "p.p"], BELLA)
    for (x, y) in ((4, 2), (10, 2), (3, 8), (11, 8), (6, 10)):
        stamp(s, x, y, ["g.g", "gKg", "KhK", ".kk"], BELLA)
    return s


TOM = H("#8f0f29", "#ca2e11", "#fc0000")
TOM_G = H("#467230", "#74a54b", "#8aaf36")
TOM_O = H("#aa4521", "#f47204", "#ee9f01")
TOM_NOTES = [
    "Tomato in flower: the shared young body with yellow star flower trusses and the first small "
    "green fruits.",
    "Green tomatoes swelling, the first ones turning orange.",
    "Ripe red tomatoes in clusters, a light glint on each fruit.",
]


def tomato_fruit(s, x, y, ramp, big=True):
    if big:
        stamp(s, x, y, [".g.", "mLm", "mmd", ".d."],
              {"g": C("#304f12"), "L": ramp[2], "m": ramp[1], "d": ramp[0]})
        s.put(x + 1, y + 1, C("#f3c4ac"))
    else:
        stamp(s, x, y, ["Lm", "md"], {"L": ramp[2], "m": ramp[1], "d": ramp[0]})


@staged([f"tomatoes_stage{i}" for i in (5, 6, 7)], "tomatoes", "tomatoes", "redrawn", TOM_NOTES)
def tomatoes(k):
    s = Sprite()
    solanaceae(s, 6, ramp=H("#1b3624", "#3d7d30", "#60873b"), back=H("#0c2715", "#304f12", "#467230"))
    spots = [(2, 6), (10, 4), (5, 10), (11, 10), (7, 2)]
    for i, (x, y) in enumerate(spots):
        if k == 0:
            if i % 2 == 0:
                stamp(s, x, y, [".y.", "yoy", ".y."], {"y": C("#ffd906"), "o": C("#ee9f01")})
            else:
                tomato_fruit(s, x, y, TOM_G, big=False)
        elif k == 1:
            tomato_fruit(s, x, y, TOM_O if i == 1 else TOM_G, big=i % 2 == 0)
        else:
            tomato_fruit(s, x, y, TOM, big=True)
    return s


# ======================================================================
#  Kratom (crop)
# ======================================================================
KRATOM = H("#0c2715", "#304f12", "#3d7d30")
KRATOM_B = H("#0c2715", "#21440e", "#304f12")
RED_VEIN = C("#9e4254")
KRATOM_FLOWER = {"y": C("#ffd906"), "o": C("#ee9f01"), "d": C("#c18714")}
KRATOM_NOTES = [
    "Seedlings: two small Mitragyna seedlings with a pair of glossy leaves each.",
    "Sapling: thin woody stem, opposite ovate pointed leaves.",
    "Young tree: large glossy dark leaves in opposite pairs, red midribs (red-vein kratom).",
    "Mature: big leaves with red veins and two yellow globular flower heads, Mitragyna's "
    "typical pom-pom flowers.",
]


@staged([f"kratom_stage{i}" for i in range(4)], "kratom", "kratom", "redrawn", KRATOM_NOTES)
def kratom(stage):
    s = Sprite()
    if stage == 0:
        for x in (4, 11):
            s.vline(x, 12, 15, WOOD[2])
            leaf(s, x + 0.0, 12.5, -55, 2.6, 1.1, KRATOM, shape="ovate", droop=0.1)
            leaf(s, x + 1.0, 12.5, 55, 2.6, 1.1, KRATOM_B, shape="ovate", droop=0.1)
        return s
    top = (0, 7, 3, 0)[stage]
    s.vline(7, top + 1, 15, WOOD[2]); s.vline(8, top + 5, 15, WOOD[1])
    pairs = {1: [(12.5, 4.0, 1.6), (9.0, 3.4, 1.4)],
             2: [(13.0, 5.4, 2.0), (9.0, 4.8, 1.9), (5.5, 3.8, 1.5)],
             3: [(13.5, 6.4, 2.3), (9.5, 5.8, 2.2), (5.5, 4.8, 1.9), (2.5, 3.4, 1.4)]}[stage]
    for i, (y, l, w) in enumerate(pairs):
        a = 70 - 10 * i
        rib = RED_VEIN if stage >= 2 else None
        leaf(s, 7.0, y, -a, l, w, KRATOM, rib=rib, shape="ovate", droop=0.22)
        leaf(s, 8.0, y - 0.5, a, l, w, KRATOM_B, rib=rib, shape="ovate", droop=0.22)
    leaf(s, 7.5, top + 1.5, 0, 2.2, 0.8, KRATOM, shape="ovate")
    if stage == 3:
        for (x, y) in ((3, 2), (11, 1)):
            stamp(s, x, y, [".y.", "yoy", ".d."], KRATOM_FLOWER)
            s.put(x + 1, y + 3, WOOD[2])
    return s


# ======================================================================
#  Salvia divinorum (crop)
# ======================================================================
SALVIA = H("#304f12", "#4a933c", "#74a54b")
SALVIA_B = H("#21440e", "#3d7d30", "#4a933c")
SALVIA_STEM = H("#467230", "#74a54b")
SALVIA_FL = {"w": W0, "W": W1, "v": C("#7a2f78"), "V": C("#99618e"), "g": C("#74a54b")}
SALVIA_NOTES = [
    "Rooted cuttings: square green stems with one pair of soft ovate leaves each.",
    "Young plants: bright green, large opposite toothed leaves.",
    "Bushy and sprawling: big soft leaves, pale square stems.",
    "In flower: an arching spike of white corollas in violet calyces (keeps the old purple).",
]


@staged([f"salvia_stage{i}" for i in range(4)], "salvia", "salvia", "redrawn", SALVIA_NOTES)
def salvia(stage):
    s = Sprite()
    plants = [(4, 0), (11, 1)] if stage < 2 else [(3, 1), (8, 0), (12, 2)]
    for k, (x, dh) in enumerate(plants):
        h = (4, 8, 11, 12)[stage] - dh
        top = 15 - h
        s.vline(x, top + 1, 15, SALVIA_STEM[1] if k % 2 == 0 else SALVIA_STEM[0])
        y = 14.0
        i = 0
        while y > top + 0.5:
            l = (2.4, 3.2, 3.6, 3.8)[stage] - 0.2 * i
            w = (1.2, 1.5, 1.7, 1.8)[stage]
            leaf(s, x + 0.0, y, -62 + 6 * i, l, w, SALVIA if k % 2 == 0 else SALVIA_B, shape="ovate",
                 droop=0.18)
            leaf(s, x + 1.0, y - 0.5, 62 - 6 * i, l, w, SALVIA_B, shape="ovate", droop=0.18)
            y -= 3.2
            i += 1
        leaf(s, x + 0.5, top + 1.0, 0, 1.8, 0.8, SALVIA, shape="ovate")
    if stage == 3:
        stem(s, [(8, 3), (9, 1), (11, 0), (13, 1)], SALVIA_STEM[0])
        for (x, y) in ((8, 1), (10, 0), (12, 1), (13, 3)):
            stamp(s, x, y, ["W", "v"] if (x + y) % 2 else ["w", "V"], SALVIA_FL)
    return s


# ======================================================================
#  Cacti: peyote, San Pedro (cross)
# ======================================================================
WOOL = C("#efebea")
SPINE = C("#563f28")
PEY_PINK = {"p": C("#ef8fb4"), "P": C("#c95f8c"), "c": C("#f3c4ac"), "y": C("#ffd906")}
PEYOTE_NOTES = [
    "Seedling: a tiny blue-green Lophophora button at the soil line.",
    "Young button: low dome, the first wool tufts on the ribs.",
    "Mature button: ribbed blue-green dome with white wool tufts instead of spines (same look as "
    "the approved peyote item).",
    "Flowering: the pink flower opens in the woolly crown, a small pup at the side.",
]


def peyote_button(s, cx, rx, ry, tufts=True, base=15):
    balls(s, [(cx, base + 0.6, rx, ry, 0)], CACTUS, mask=lambda x, y: y <= base)
    crown = base + 0.6 - ry
    for (x, y) in s.filled():
        if abs(x + 0.5 - cx) > rx + 0.2 or y < crown - 0.5:
            continue
        a = math.atan2((y + 0.5 - crown) * 1.6, x + 0.5 - cx)
        if y > crown + 0.6 and abs(math.sin(a * 3.0)) < 0.2 and rx > 2.5:
            s.put(x, y, CACTUS[0] if x + 0.5 > cx else CACTUS[1])
    if tufts and rx > 2.5:
        for dx in (-rx * 0.55, 0.0, rx * 0.55):
            x = int(cx + dx)
            y = int(crown + 0.6 + abs(dx) * 0.4)
            if s.get(x, y) is not None:
                s.put(x, y, WOOL)


@staged([f"peyote_plant_stage{i}" for i in range(4)], "peyote", "peyote", "refined original",
        PEYOTE_NOTES)
def peyote_plant(stage):
    s = Sprite()
    if stage == 0:
        peyote_button(s, 8.0, 1.6, 1.4, tufts=False)
        return s
    if stage == 1:
        peyote_button(s, 8.0, 3.2, 2.4)
        return s
    if stage == 2:
        peyote_button(s, 8.0, 5.4, 3.8)
        return s
    peyote_button(s, 2.5, 2.0, 1.6, tufts=False)
    peyote_button(s, 8.5, 6.0, 4.2)
    stamp(s, 7, 8, [".p.", "pyP", "cPc"], PEY_PINK)
    return s


SANPEDRO_NOTES = [
    "Column segment (the look of every lower segment, tiles top to bottom): blue-green Echinopsis "
    "pachanoi stem, rib ridges and grooves, woolly areoles with short brown spines.",
    "New growth: a fresh-green growing tip rises from the segment below.",
    "The tip reaches half height, domed crown with crowded woolly areoles.",
    "Full top segment: domed crown and a large white night flower with a hairy tube.",
]
SP_RIB = [CACTUS[4], CACTUS[3], CACTUS[2], CACTUS[1], CACTUS[3], CACTUS[2], CACTUS[1], CACTUS[0]]
SP_FRESH = [C("#bacdb7"), C("#8cb182"), C("#729562"), C("#5d8152"), C("#8cb182"), C("#729562"),
            C("#5d8152"), C("#425d4b")]


def sanpedro_column(s, top, crown=False, fresh_rows=0):
    for y in range(top, 16):
        width_cut = 0
        if crown:
            width_cut = {0: 2, 1: 1}.get(y - top, 0)
        for i in range(width_cut, 8 - width_cut):
            x = 4 + i
            ramp = SP_FRESH if y - top < fresh_rows else SP_RIB
            s.put(x, y, ramp[i])
    # areoles on the ridges (x 5 and 8, 11 at the edge), period 4 rows -> tiles
    for x, off in ((5, 0), (8, 2), (11, 1)):
        for y in range(off, 16, 4):
            if y >= top + (2 if crown else 0) and s.get(x, y) is not None:
                s.put(x, y, WOOL if x != 11 else C("#d5c5b1"))
                if s.get(x + 1, y - 1) is not None or x == 11:
                    pass
                if 0 <= y - 1 and s.get(x - 1, y - 1) is not None:
                    s.put(x - 1, y - 1, SPINE)
    if crown:
        for x in (6, 8, 9):
            s.put(x, top, WOOL)


@staged([f"san_pedro_plant_stage{i}" for i in range(4)], "san_pedro", "san_pedro", "refined original",
        SANPEDRO_NOTES)
def san_pedro_plant(stage):
    s = Sprite()
    if stage == 0:
        sanpedro_column(s, 0)
        return s
    if stage == 1:
        sanpedro_column(s, 10, crown=True, fresh_rows=4)
        return s
    if stage == 2:
        sanpedro_column(s, 5, crown=True, fresh_rows=4)
        return s
    sanpedro_column(s, 2, crown=True, fresh_rows=3)
    stamp(s, 8, 0, [".wWw.", "wWwWw", ".Wtw.", "..t..", "..h.."],
          {"w": W0, "W": W1, "t": C("#8cb182"), "h": C("#563f28")})
    return s


# ======================================================================
#  Morning glory: cross plant, runner (connection), lattice
# ======================================================================
MG = H("#21440e", "#3d7d30", "#60873b")
MG_B = H("#19350b", "#304f12", "#4a933c")
MG_STEM = H("#4a6f40", "#74a54b")
MG_FL = {"B": C("#5d8fde"), "b": C("#3051bb"), "l": C("#a9c8ea"), "w": W0, "y": C("#ffd906"),
         "g": C("#74a54b"), "p": C("#b7d0ea")}
HEART = ["LL.Lm", "LLLmm", ".Lmm.", "..m.."]
HEART_S = ["L.m", "LLm", ".m."]
FLOWER_F = [".Bb.", "BlwB", "BwyB", ".bb."]      # open flower, face on
FLOWER_S = ["lB", "Bb", ".g"]                    # funnel, side on
BUD = ["p", "p", "g"]
MG_NOTES = [
    "Seedling: the butterfly-shaped, deeply notched cotyledons of Ipomoea.",
    "Young vine: twining stem with heart-shaped leaves.",
    "Climbing vine, more heart leaves, pale twisted flower buds and a curled tip.",
    "In flower: sky-blue funnel flowers with a white throat and yellow centre (Heavenly Blue).",
]


def heart(s, x, y, ramp=MG, mirror=False, small=False):
    rows = HEART_S if small else HEART
    if mirror:
        rows = [r[::-1] for r in rows]
        leg = {"L": ramp[1], "m": ramp[0]} if not small else {"L": ramp[1], "m": ramp[0]}
    else:
        leg = {"L": ramp[2], "m": ramp[1]}
    stamp(s, x, y, rows, leg)


def twine(s, x0, top, bottom=15, phase=0, ramp=MG_STEM):
    for y in range(bottom, top - 1, -1):
        x = x0 + (1 if ((y + phase) // 2) % 2 else 0)
        s.put(x, y, ramp[1] if x == x0 else ramp[0])


@staged([f"morning_glory_stage{i}" for i in range(4)], "morning_glory", "morning_glory", "redrawn",
        MG_NOTES, model=[f"morning_glory_stage_{i}" for i in range(4)])
def morning_glory(stage):
    s = Sprite()
    if stage == 0:
        s.vline(7, 13, 15, MG_STEM[1])
        stamp(s, 3, 10, ["L.L...m.m", "LLL...mmm", ".LLL.mmm.", "...L.m..."],
              {"L": MG[2], "m": MG[1]})
        return s
    if stage == 1:
        twine(s, 7, 6)
        heart(s, 2, 9); heart(s, 9, 11, mirror=True); heart(s, 4, 5, small=True)
        heart(s, 9, 6, MG_B, mirror=True, small=True)
        return s
    twine(s, 7, 1)
    s.put(9, 1, MG_STEM[0]); s.put(9, 0, MG_STEM[1]); s.put(8, 0, MG_STEM[0])
    heart(s, 1, 11); heart(s, 10, 12, MG_B, mirror=True); heart(s, 2, 6); heart(s, 9, 7, mirror=True)
    heart(s, 3, 2, small=True); heart(s, 10, 3, MG_B, mirror=True, small=True)
    if stage == 2:
        stamp(s, 5, 9, BUD, MG_FL); stamp(s, 12, 1, BUD, MG_FL)
        return s
    stamp(s, 0, 8, FLOWER_F, MG_FL)
    stamp(s, 11, 3, FLOWER_F, MG_FL)
    stamp(s, 5, 0, FLOWER_F, MG_FL)
    stamp(s, 12, 9, FLOWER_S, MG_FL)
    return s


MG_CONN_NOTE = ("Runner that reaches to the next lattice: rows 8-15 are the side view (stem with "
                "heart leaves and one open flower), rows 6-7 the top view, rows 0-5 only feed "
                "the particles (two leaves and a flower).")


@block("morning_glory_connection", "morning_glory", "morning_glory", "redrawn", MG_CONN_NOTE,
       variant="connection")
def morning_glory_connection():
    s = Sprite()
    for x in range(16):                                  # side view runner
        y = 12 + (1 if (x // 3) % 2 else 0)
        s.put(x, y, MG_STEM[1] if y == 12 else MG_STEM[0])
    heart(s, 1, 8, small=False); heart(s, 9, 13, MG_B, mirror=True, small=True)
    heart(s, 6, 9, small=True); heart(s, 12, 9, mirror=True, small=True)
    stamp(s, 3, 13, ["lB", "Bb"], MG_FL)
    stamp(s, 14, 10, ["l", "B"], MG_FL)
    for x in range(16):                                  # top view strip, rows 6-7
        s.put(x, 6 + (x // 4) % 2, MG_STEM[1])
        if x % 5 == 2:
            s.put(x, 7 - (x // 4) % 2, MG[2])
    heart(s, 1, 1, small=True); heart(s, 9, 2, mirror=True, small=True)
    stamp(s, 5, 1, FLOWER_F, MG_FL)
    return s


MGL_NOTES = [
    "Lattice, just planted: one twining stem per face with a few small heart leaves.",
    "More heart leaves climbing the lattice.",
    "Dense leaf cover, the lattice still shows through.",
    "Dense cover with sky-blue flowers (white throat, yellow centre).",
]


def lattice_halves(s, draw):
    """Lattice foliage: columns 0-7 are the east face, 8-15 the west face,
    6-9 also the narrow north/south/top faces. Stems tile top to bottom."""
    draw(s, 0)
    draw(s, 8)


@staged([f"morning_glory_lattice_{i}" for i in range(4)], "morning_glory", "morning_glory_lattice",
        "redrawn", MGL_NOTES)
def morning_glory_lattice(stage):
    s = Sprite()

    def half(s, ox):
        twine(s, ox + 3, 0, phase=ox // 2)
        spots = [(0, 1), (4, 4), (0, 8), (4, 11), (1, 13)]
        n = (2, 3, 5, 5)[stage]
        for i, (x, y) in enumerate(spots[:n]):
            heart(s, ox + x, y, MG if i % 2 == 0 else MG_B, mirror=x > 2, small=stage == 0)
        if stage >= 2:
            heart(s, ox + 2, 6, MG, small=True); heart(s, ox + 4, 0, MG_B, mirror=True, small=True)
        if stage == 3:
            stamp(s, ox + 3, 2, FLOWER_F, MG_FL)
            stamp(s, ox + 0, 10, FLOWER_F, MG_FL)
    lattice_halves(s, half)
    return s


# ======================================================================
#  Wine grape lattice
# ======================================================================
VINE = H("#3f3428", "#563f28", "#805c36")
GRAPE_LEAF = H("#21440e", "#3d7d30", "#659440")
GRAPE_LEAF_B = H("#19350b", "#304f12", "#4a933c")
YOUNG = H("#467230", "#8aaf36", "#b8c470")
GLEAF = [".l..l.", "lLlLll", ".lLLm.", "lLmmmm", "..mm.."]
GRAPES_P = {"s": C("#563f28"), "P": C("#6b587c"), "p": C("#4e487f"), "b": C("#1d0036")}
GRAPES_G = {"s": C("#563f28"), "P": C("#b8c470"), "p": C("#8aaf36"), "b": C("#467230")}
BUNCH = [".s..", "pPpb", "Ppbp", ".pPb", "..p."]
BUNCH_S = [".s.", "pPp", ".pb"]
GRAPE_NOTES = [
    "Dormant vine: woody brown canes on the lattice with swelling buds.",
    "Bud break: young bronze-green leaves and the first tendrils.",
    "Full canopy: 5-lobed grape leaves, small green grape bunches.",
    "Harvest: dark blue-black wine grapes with a pale bloom, hanging in bunches.",
]


def gleaf(s, x, y, ramp, mirror=False):
    rows = [r[::-1] for r in GLEAF] if mirror else GLEAF
    stamp(s, x, y, rows, {"l": ramp[2], "L": ramp[1], "m": ramp[0]})


@staged([f"wine_grape_lattice_{i}" for i in range(4)], "wine_grapes", "wine_grape_lattice", "redrawn",
        GRAPE_NOTES)
def wine_grape_lattice(stage):
    s = Sprite()

    def half(s, ox):
        cx = ox + 3
        for y in range(16):                              # woody cane, tiles vertically
            x = cx + (1 if (y // 5) % 2 else 0)
            s.put(x, y, VINE[2] if stage == 0 else VINE[1])
            s.put(x + 1, y, VINE[0])
        if stage == 0:
            for y in (2, 7, 12):
                s.put(cx - 1, y, C("#9e7143")); s.put(cx + 2, y + 2, C("#b98a5a"))
            s.line(cx + 1, 9, cx + 4, 7, VINE[1])
            return
        if stage == 1:
            for (x, y, m) in ((0, 1, False), (3, 6, True), (0, 11, False)):
                stamp(s, ox + x, y, ["lL.", "LLm", ".m."] if not m else [".Ll", "mLL", ".m."],
                      {"l": YOUNG[2], "L": YOUNG[1], "m": YOUNG[0]})
            s.line(cx + 2, 12, cx + 4, 10, YOUNG[1]); s.put(cx + 4, 9, YOUNG[2])
            return
        gleaf(s, ox + 0, 0, GRAPE_LEAF); gleaf(s, ox + 2, 5, GRAPE_LEAF_B, mirror=True)
        gleaf(s, ox + 0, 10, GRAPE_LEAF); gleaf(s, ox + 3, 12, GRAPE_LEAF_B, mirror=True)
        leg = GRAPES_G if stage == 2 else GRAPES_P
        if stage == 2:
            stamp(s, ox + 4, 1, BUNCH_S, leg); stamp(s, ox + 1, 7, BUNCH_S, leg)
        else:
            stamp(s, ox + 4, 0, BUNCH, leg); stamp(s, ox + 0, 6, BUNCH, leg)
            stamp(s, ox + 4, 10, BUNCH_S, leg)
    lattice_halves(s, half)
    return s


# ======================================================================
#  Agave (custom model: agave_fan), agave_flower, agave_leaves
# ======================================================================
AGAVE = [C("#2f4a38"), C("#425d4b"), C("#5d7866"), C("#829d8b"), C("#a3b3a1")]
TOOTH = C("#563f28")
AGAVE_FAN_NOTE = ("Blue agave leaf for the agave model: the top half (rows 0-7) is one leaf with "
                  "its spine at row 0, the bottom half the same leaf upside down (the model shows "
                  "it rotated 180 degrees). Glaucous blue-green, pale keel, darker rim with small "
                  "brown marginal teeth, dark terminal spine. The model squeezes 16 px into 5 "
                  "units, so the broad base reads as a long pointed leaf. Rows 5-10, columns 5-10 "
                  "(the core cube) are solid leaf base.")


@block("agave_fan", "agave", "agave", "redrawn", AGAVE_FAN_NOTE, model="agave_stage5")
def agave_fan():
    s = Sprite()
    for y in range(8):                    # top half: tip at row 0, base at row 7
        half = 0.5 + y * 0.95             # half width
        for x in range(16):
            d = abs(x + 0.5 - 8.0)
            if d > half:
                continue
            if d < 0.9:
                c = AGAVE[4]
            elif d < half * 0.55:
                c = AGAVE[3]
            elif d < half - 0.8:
                c = AGAVE[2] if x < 8 else AGAVE[1]
            else:
                c = AGAVE[1] if x < 8 else AGAVE[0]
            s.put(x, y, c)
            s.put(x, 15 - y, c)
    for y in (2, 4, 6):                   # marginal teeth
        half = 0.5 + y * 0.95
        for x in (int(8.0 - half), int(8.0 + half - 0.01)):
            s.put(x, y, TOOTH); s.put(x, 15 - y, TOOTH)
    for y in (0,):
        s.put(7, y, TOOTH); s.put(8, y, TOOTH); s.put(7, 15 - y, TOOTH); s.put(8, 15 - y, TOOTH)
    return s


AGAVE_FLOWER_MASK = [
    ".####...####....",
    "######..####....",
    "##############..",
    "##############..",
    "##############..",
] + ["######.........."] * 8 + ["................"] * 3
AGAVE_FLOWER_NOTE = ("Not referenced by any current model. Kept UV-compatible with the old file "
                     "(same opaque regions): columns 0-5 are the green flower stalk (asparagus-like "
                     "spike with bract scales), the top-right block the yellow flower clusters.")


@block("agave_flower", "agave", "agave", "redrawn", AGAVE_FLOWER_NOTE, model=None, variant="unused")
def agave_flower():
    s = Sprite()
    stalk = [C("#3d7d30"), C("#4a933c"), C("#74a54b"), C("#8aaf36")]
    yel = [C("#c18714"), C("#d89410"), C("#ffd906"), C("#eee3ab")]
    for y, row in enumerate(AGAVE_FLOWER_MASK):
        for x, ch in enumerate(row):
            if ch != "#":
                continue
            if x <= 5 and (y >= 1 or x <= 4):
                c = stalk[2] if x <= 1 else stalk[1] if x <= 3 else stalk[0]
                if (y + x) % 4 == 0 and 0 < x < 5:
                    c = C("#a1917a")                    # dry bract scale
                if x == 0:
                    c = stalk[3]
            else:
                c = yel[(x * 3 + y * 5) % 4] if (x + y) % 3 else yel[2]
                if y == 4 or x == 13:
                    c = yel[0]
                if (x + 2 * y) % 5 == 0:
                    c = stalk[1]                        # green flower bases between the clusters
            s.put(x, y, c)
    return s


AGAVE_LEAVES_NOTE = ("Not referenced by any current model. Full-square agave leaf surface for a "
                     "leaves/cube use: glaucous blue-green with long fibre streaks, now fully "
                     "opaque (the old file had 26 half-transparent pixels).")


@block("agave_leaves", "agave", "agave", "redrawn", AGAVE_LEAVES_NOTE, model=None, variant="unused")
def agave_leaves():
    s = Sprite()
    r = rng(17)
    cols = [r.choice((1, 2, 2, 3, 3, 4)) for _ in range(16)]
    for x in range(16):
        for y in range(16):
            i = cols[x]
            if (y + x * 5) % 7 == 0:
                i = max(0, i - 1)
            if (y * 3 + x) % 11 == 0:
                i = min(4, i + 1)
            s.put(x, y, AGAVE[i])
    return s


# ======================================================================
#  Ayahuasca (cross)
# ======================================================================
AYA = H("#21440e", "#467230", "#60873b")
AYA_B = H("#19350b", "#304f12", "#4a6f40")
LIANA = H("#3f3428", "#6b5235", "#805c36")
AYA_FL = {"p": C("#ef8fb4"), "c": C("#f3c4ac"), "y": C("#ffd906")}
AYA_NOTES = [
    "Sprout: a short twisted woody liana (Banisteriopsis caapi) with two pairs of opposite leaves.",
    "Young liana: the twisted stems arch outwards, opposite ovate pointed leaves.",
    "Spreading vine mass, low and wide like the OS original, now opaque leaves (binary alpha).",
    "Flowering: small pale pink flower clusters among the leaves.",
]


def liana(s, x0, y0, x1, y1, phase=0.0):
    """Two strands twisting round each other from (x0, y0) to (x1, y1)."""
    n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
    for i in range(n + 1):
        t = i / n
        x = x0 + (x1 - x0) * t
        y = y0 + (y1 - y0) * t
        w = 0.8 * math.sin(t * math.pi * 3 + phase)
        s.put(int(x + w), int(y), LIANA[2])
        s.put(int(x - w), int(y), LIANA[1])


@staged([f"ayahuasca_stage{i}" for i in range(4)], "ayahuasca", "ayahuasca", "refined original",
        AYA_NOTES)
def ayahuasca(stage):
    s = Sprite()
    if stage == 0:
        liana(s, 7.5, 15, 7.5, 10)
        for (y, a) in ((12.5, 64), (10.5, 40)):
            leaf(s, 7.0, y, -a, 2.6, 1.0, AYA, shape="ovate", droop=0.1)
            leaf(s, 8.5, y, a, 2.6, 1.0, AYA_B, shape="ovate", droop=0.1)
        return s
    reach = (0, 5, 7, 7)[stage]
    top = (0, 7, 4, 3)[stage]
    liana(s, 7.5, 15, 7.5 - reach * 0.6, top, 0.0)
    liana(s, 8.5, 15, 8.5 + reach * 0.7, top + 2, 1.5)
    if stage >= 2:
        liana(s, 6.5, 14, 1.0, 9, 0.7)
        liana(s, 9.5, 14, 14.5, 10, 2.1)
    r = rng(60 + stage)
    pts = [(7.5 - reach * 0.6 * t, 15 - (15 - top) * t) for t in (0.35, 0.65, 0.95)] + \
          [(8.5 + reach * 0.7 * t, 15 - (13 - top) * t) for t in (0.4, 0.7, 1.0)]
    if stage >= 2:
        pts += [(6.5 - 5.5 * t, 14 - 5 * t) for t in (0.5, 1.0)] + [(9.5 + 5 * t, 14 - 4 * t) for t in (0.5, 1.0)]
    for i, (x, y) in enumerate(pts):
        l = 2.2 + 0.4 * stage
        leaf(s, x, y, -55 - 25 * r.random(), l, 1.0, AYA if i % 2 else AYA_B, shape="ovate", droop=0.15)
        leaf(s, x + 1, y, 55 + 25 * r.random(), l, 1.0, AYA_B if i % 2 else AYA, shape="ovate", droop=0.15)
    if stage == 3:
        for (x, y) in ((3, 4), (11, 6), (6, 1), (13, 2)):
            stamp(s, x, y, [".p.", "pyc", ".c."], AYA_FL)
    return s


# ======================================================================
#  Mushrooms (cross, single texture)
# ======================================================================
@block("brown_shrooms", "brown_shrooms", "shrooms", "refined original",
       "Was a single orange cap. Now a cluster of three Psilocybe cubensis on the ground: caramel "
       "caps with a darker centre, dark gills, white stems with blue bruising at the base (matches "
       "the approved brown_shrooms item).")
def brown_shrooms_block():
    s = Sprite()
    mushroom(s, 3.5, 12, 1.8, 1.4, 3, 1, CUBE_CAP)
    mushroom(s, 11.0, 9, 2.8, 2.0, 5, 2, CUBE_CAP, bruise=C("#6797c7"))
    mushroom(s, 6.5, 6, 3.4, 2.4, 8, 2, CUBE_CAP, bruise=C("#6797c7"))
    return s


@block("red_shrooms", "red_shrooms", "shrooms", "refined original",
       "Same red cap, now a true Amanita muscaria: domed scarlet cap with white warts, white stem "
       "with a skirt-like ring and bulb base, plus a young egg-shaped button beside it (matches "
       "the approved red_shrooms item).")
def red_shrooms_block():
    s = Sprite()
    cap = [C("#5c1724"), C("#8f0f29"), C("#ca2e11"), C("#fc0000"), C("#f47204")]
    mushroom(s, 8.5, 3, 5.4, 3.4, 9, 3, cap)
    s.hline(7, 9, 9, STEM[1]); s.hline(6, 10, 10, STEM[2])
    s.rect(7, 14, 10, 15, STEM[1]); s.put(6, 15, STEM[1]); s.put(11, 15, STEM[0]); s.put(7, 14, STEM[3])
    for (x, y) in ((5, 4), (8, 3), (11, 4), (6, 6), (10, 6), (13, 6), (4, 6)):
        if s.get(x, y) is not None:
            s.put(x, y, W1)
    balls(s, [(2.5, 13.8, 1.6, 1.6, 0)], cap)
    s.put(2, 15, STEM[2]); s.put(3, 15, STEM[1]); s.put(2, 13, W1)
    return s


# ======================================================================
#  Cut poppy (cross)
# ======================================================================
POPPY_LEAF = H("#425d4b", "#5d7866", "#829d8b")
POPPY_LEG = {"R": C("#fc0000"), "r": C("#ca2e11"), "d": C("#8f0f29"), "k": C("#1d0036"),
             "P": C("#a3b3a1"), "p": C("#829d8b"), "q": C("#5d7866"), "c": C("#425d4b"),
             "w": W0, "W": W1, "b": C("#9e7143"), "B": C("#805c36"), "y": C("#d2b492")}
POPPY_NOTES = [
    "In bloom: scarlet Papaver cup with a dark basal blotch, glaucous grey-green clasping leaves "
    "(the OS red poppy kept).",
    "Petals falling: two loose red petals, the blue-green seed pod with its crown shows.",
    "Cut: the pod is scored top to bottom and white latex beads up on the cuts.",
    "Ready: the latex has dried to brown streaks on the pod, ready to collect with a bottle.",
]
POD = ["ccc.", "pPPq", "pPPq", "pPqq", ".pq."]


@staged([f"cut_poppy_stage{i}" for i in range(4)], "cut_poppy", "cut_poppy", "refined original",
        POPPY_NOTES)
def cut_poppy(stage):
    s = Sprite()
    s.vline(7, 5, 15, POPPY_LEAF[1]); s.vline(8, 9, 15, POPPY_LEAF[0])
    leaf(s, 7.0, 14.5, -70, 4.4, 1.5, POPPY_LEAF, shape="lance", droop=0.2)
    leaf(s, 8.0, 13.5, 66, 4.2, 1.4, POPPY_LEAF, shape="lance", droop=0.2)
    leaf(s, 7.0, 10.5, -40, 3.0, 1.0, POPPY_LEAF, shape="lance", droop=0.1)
    if stage == 0:
        stamp(s, 4, 0, ["..RRrr..", ".RRRrrr.", "RRkRrkrd", ".RRkkrd.", "..rccr.."], POPPY_LEG)
        return s
    stamp(s, 6, 1, POD, POPPY_LEG)
    if stage == 1:
        stamp(s, 3, 3, ["Rr", "rd", ".d"], POPPY_LEG)
        stamp(s, 11, 5, ["rR", "dr"], POPPY_LEG)
        return s
    for y in (2, 3, 4):
        s.put(7, y, POPPY_LEG["c"])
    if stage == 2:
        for (x, y) in ((7, 3), (8, 4), (6, 2), (9, 3)):
            s.put(x, y, POPPY_LEG["w"])
        s.put(8, 6, POPPY_LEG["W"])
    else:
        for (x, y) in ((7, 3), (7, 4), (8, 2), (8, 3), (6, 4), (9, 4)):
            s.put(x, y, POPPY_LEG["B"] if (x + y) % 2 else POPPY_LEG["b"])
        s.put(7, 6, POPPY_LEG["B"])
    return s


# ======================================================================
#  Ores (cube_all, opaque)
# ======================================================================
STONE = [C("#686868"), C("#747474"), C("#7f7f7f"), C("#8f8f8f")]
SOCKET = C("#5a595a")


def stone_base(seed=7):
    """Own tileable stone in the four vanilla stone greys (same share of each
    grey as vanilla stone, own pattern): wrapped noise, stretched sideways."""
    r = rng(seed)
    raw = [[r.random() for _ in range(16)] for _ in range(16)]
    val = [[0.0] * 16 for _ in range(16)]
    k = [(-2, 0, 0.6), (-1, 0, 1.0), (0, 0, 1.2), (1, 0, 1.0), (2, 0, 0.6), (0, -1, 0.8), (0, 1, 0.8),
         (-1, -1, 0.4), (1, 1, 0.4), (-1, 1, 0.3), (1, -1, 0.3), (-3, 0, 0.2), (3, 0, 0.2)]
    for y in range(16):
        for x in range(16):
            val[y][x] = sum(w * raw[(y + dy) % 16][(x + dx) % 16] for dx, dy, w in k)
    flat = sorted(v for row in val for v in row)
    cuts = [flat[int(256 * f)] for f in (0.07, 0.35, 0.80)]
    s = Sprite()
    for y in range(16):
        for x in range(16):
            v = val[y][x]
            s.put(x, y, STONE[sum(v >= c for c in cuts)])
    return s


def ore(clusters, legend, seed=7, socket=True):
    """Stone base plus mineral clusters (small grids). Stone right of / below
    a cluster pixel darkens (socket), left of / above lightens, as vanilla."""
    s = stone_base(seed)
    mask = set()
    for (x, y, rows) in clusters:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    mask.add(((x + i) % 16, (y + j) % 16))
                    s.put((x + i) % 16, (y + j) % 16, legend[ch])
    if socket:
        for (x, y) in list(mask):
            for dx, dy, c in ((1, 0, SOCKET), (0, 1, SOCKET), (-1, 0, STONE[3]), (0, -1, STONE[3])):
                p = ((x + dx) % 16, (y + dy) % 16)
                if p not in mask:
                    s.put(p[0], p[1], c)
    return s


SULFUR = {"d": C("#857531"), "m": C("#bfab1c"), "l": C("#ffd906"), "g": C("#eee3ab")}


@block("sulfur_ore", "sulfur_ore", "ore", "redrawn",
       "Vanilla-style ore on the own stone base: native sulfur as bright lemon-yellow crystal "
       "clusters with hard facets (pale glint top-left, olive-brown shadow facet), darker stone "
       "socket below each cluster.")
def sulfur_ore():
    xtal = [".gl.", "glmd", "lmdd", ".md."]
    small = ["gl", "md"]
    return ore([(2, 2, xtal), (10, 1, small), (9, 7, xtal), (2, 10, small), (12, 12, small),
                (5, 12, [".gl", "lmd", "md."])], SULFUR, seed=11)


PHOS = {"d": C("#729562"), "m": C("#bacdb7"), "l": C("#cce7bd"), "g": W1}


@block("phosphorus_ore", "phosphorus_ore", "ore", "redrawn",
       "Phosphate rock: pale greenish-cream rounded phosphorite nodules (apatite green tint), a "
       "white glint on each, grey-green shadow side, in the own stone base.")
def phosphorus_ore():
    nod = [".gl.", "glmm", "lmmd", ".md."]
    small = ["gm", "md"]
    return ore([(1, 3, nod), (9, 1, small), (10, 8, nod), (3, 11, small), (13, 13, small),
                (6, 7, ["gm.", "mmd"])], PHOS, seed=12)


PYRO = {"k": C("#121212"), "d": C("#2c2c2c"), "m": C("#44413f"), "g": C("#9a9aa8"), "G": C("#c6c6ce")}


@block("pyrolusite", "pyrolusite", "ore", "redrawn",
       "Pyrolusite (manganese dioxide): sooty black-grey radiating masses with steel-grey "
       "metallic glints, and the typical black dendrites branching through the stone.")
def pyrolusite():
    mass = [".Gm.", "gmdk", "mddk", ".dk."]
    dendrite_a = ["k...", ".k.k", "..kd", ".k.."]
    dendrite_b = ["..k", ".kd", "k..", ".k."]
    return ore([(2, 2, mass), (10, 9, mass), (11, 1, dendrite_a), (2, 10, dendrite_b),
                (7, 6, ["gd", "dk"]), (13, 14, ["dk"])], PYRO, seed=13)


HALITE = {"w": W0, "l": W1, "m": C("#dfcfc7"), "p": C("#f3c4ac"), "d": C("#ccafa5")}


@block("salt_deposit", "salt_deposit", "ore", "redrawn",
       "Rock salt: pale pinkish-white halite cubes (square faces, lit top-left edge, rosy shadow "
       "edge), a few intergrown, set in the own stone base.")
def salt_deposit():
    cube3 = ["wll", "lmp", "lpd"]
    cube2 = ["wl", "ld"]
    twin = ["wll.", "lmpl", "lpdd", ".ldd"]
    return ore([(2, 1, cube3), (10, 2, cube2), (8, 8, twin), (1, 10, cube2), (12, 13, cube2),
                (5, 13, cube3)], HALITE, seed=14)


PSYCH = {"M": C("#d407d9"), "p": C("#8504fa"), "g": C("#ef8fb4"), "d": C("#490188")}
PSYCH_MASK = [
    "................",
    "................",
    "....M.......Mp..",
    ".......pM.......",
    "................",
    ".....Mp...pM....",
    "...MMppp..Mp.M..",
    "............pp..",
    ".Mp.....Mp..pM..",
    ".......pMpp.....",
    "....M...........",
    "...........Mp...",
    "......p.pppppp..",
    "...pM.pp.pp.....",
    "......pM........",
    "................",
]


@block("psych_ore", "psych_ore", "ore", "refined original",
       "Same fictional mineral and the same fleck layout as the OS original, now on the own stone "
       "base: magenta flecks lit, violet flecks shaded, a pink glint on the top-left fleck of each "
       "group and a deep-violet socket under it.")
def psych_ore():
    s = stone_base(15)
    mask = {(x, y): ch for y, row in enumerate(PSYCH_MASK) for x, ch in enumerate(row) if ch != "."}
    for (x, y), ch in mask.items():
        c = PSYCH[ch]
        if (x - 1, y) not in mask and (x, y - 1) not in mask and ch == "M":
            c = PSYCH["g"]
        s.put(x, y, c)
    for (x, y) in mask:
        if (x, y + 1) not in mask and y < 15:
            s.put(x, y + 1, PSYCH["d"] if (x + y) % 2 else SOCKET)
    return s
