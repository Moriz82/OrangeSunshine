"""Batch-1 item sprite definitions (16x16, light from top-left).

Every sprite is drawn here as code: ASCII grids for hand-placed pixels and a
few templates (flask, blotter, pile, pill) for families that share a shape.
build_sprites.py palette-locks and writes them. Nothing here touches disk.

Registry entry fields:
  id       item id the sprite belongs to (canonical OS id where one exists)
  out      output files (repo-relative). Existing ids: the texture file the
           current 1.21.11 model references, plus the orphan OS-named file
           when they differ. New ids: art/drafts/item/<id>.png
  source   "refined original" | "redrawn" | "new"
  before   (git ref, path) of the old texture for the before/after sheet
  note     what changed
"""
from __future__ import annotations

import math

from oslib import Sprite, hex2rgb, shift

TEX = "common/src/main/resources/assets/orangesunshine/textures/item/"
L16 = ("origin/1.16.5", "src/main/resources/assets/orangesunshine/textures/item/")
DRAFT = "art/drafts/item/"
REGISTRY: list[dict] = []


def C(h):
    return hex2rgb(h) + (255,)


def sprite(id, out, source, before=None, note="", variant=None):
    def deco(fn):
        REGISTRY.append(dict(id=id, out=out, source=source, before=before, note=note,
                             variant=variant, fn=fn, name=fn.__name__))
        return fn
    return deco


def l16(name):
    return (L16[0], L16[1] + name + ".png")


def base(name):
    return ("BASE", TEX + name + ".png")   # resolved to the merge-base with `remaster`


# ------------------------------------------------------------------ colours
W0, W1 = C("#ffffff"), C("#efebea")
K1, K2, K3 = C("#121212"), C("#2c2c2c"), C("#44413f")
GR = [C(h) for h in ("#5a595a", "#737373", "#868686", "#9a9aa8", "#b5b5b2", "#c6c6ce", "#cdcdcd")]

GLASS = dict(o=C("#6797c7"), s=C("#a9c8ea"), b=C("#c3d9de"), l=C("#efebea"), g=W0)
CORK = dict(o=C("#563f28"), d=C("#805c36"), m=C("#b98a5a"), l=C("#d2b492"))
ORANGE = dict(l=C("#ffd906"), m=C("#f47204"), m2=C("#ee9f01"), d=C("#aa4521"))
LSD = dict(l=C("#d46ac0"), m=C("#b83dba"), m2=C("#b83dba"), d=C("#7a2f78"))
OPIUM = dict(l=C("#926248"), m=C("#672a11"), m2=C("#5c3132"), d=C("#402810"))
CLEAR = dict(l=C("#f7efd4"), m=C("#eee3ab"), m2=C("#eee3ab"), d=C("#b8c470"))
SPIRIT = dict(l=C("#f7efd4"), m=C("#eee3ab"), m2=C("#d2b492"), d=C("#b4905a"))
SHADE = dict(l=C("#6b5235"), m=C("#3f3428"), m2=C("#2c1b09"), d=C("#121212"))

LEAF = [C(h) for h in ("#0c2715", "#19350b", "#304f12", "#467230", "#60873b", "#74a54b", "#8aaf36", "#d0e571")]
OLIVE = [C(h) for h in ("#2c1b09", "#434519", "#535c19", "#6e7326", "#8a9239", "#b8c470", "#c3c838")]
BROWN = [C(h) for h in ("#2c1b09", "#402810", "#563f28", "#805c36", "#9e7143", "#b98a5a", "#d2b492")]


# ------------------------------------------------------------------ templates
FLASK = [
    "......oooo......",
    ".....oKKKko.....",
    ".....okkkko.....",
    "......oNno......",
    "......oNno......",
    ".....oNNnno.....",
    "....oBBBBBBo....",
    "...oBBBBBBBBo...",
    "..oBBBBBBBBBBo..",
    "..oBBBBBBBBBBo..",
    "..oBBBBBBBBBBo..",
    "..oBBBBBBBBBBo..",
    "..oBBBBBBBBBBo..",
    "...oBBBBBBBBo...",
    "....oBBBBBBo....",
    ".....oooooo.....",
]


def flask(liquid=None, level=99, label=None, glass=GLASS, cork=CORK):
    """Round corked flask (the OS bottle). `level` = first liquid row."""
    s = Sprite()
    body = {}
    for y, row in enumerate(FLASK):
        for x, ch in enumerate(row):
            if ch == "o":
                s.put(x, y, cork["o"] if y <= 2 else glass["o"])
            elif ch == "K":
                s.put(x, y, cork["l"] if x == 6 else cork["m"])
            elif ch == "k":
                s.put(x, y, cork["d"] if x >= 8 else cork["m"])
            elif ch in "Nn":
                s.put(x, y, glass["l"] if ch == "N" and x == 7 else glass["s"] if ch == "n" else glass["b"])
            elif ch == "B":
                body.setdefault(y, []).append(x)
    last = max(body)
    for y, xs in body.items():
        x0, x1 = min(xs), max(xs)
        for x in xs:
            if liquid and y >= level:
                if y == last or x >= x1 - (1 if y < last - 1 else 0):
                    c = liquid["d"]
                elif x == x0 or y == level:
                    c = liquid["l"]
                elif (x + y) % 5 == 0:
                    c = liquid["m2"]
                else:
                    c = liquid["m"]
                if y == level and x == x1:
                    c = liquid["m"]
            else:
                c = glass["l"] if x == x0 else glass["s"] if x == x1 or y == last else glass["b"]
            s.put(x, y, c)
    if label:
        s.rect(5, 10, 10, 12, label[0])
        s.hline(6, 9, 11, label[1])
        s.hline(9, 10, 12, label[2])
        s.put(10, 10, label[2])
    for gx, gy in ((4, 8), (4, 9), (5, 7)):
        s.put(gx, gy, glass["g"])
    s.put(11, 12, glass["l"])
    return s


def sheet_uv(x, y, cx, cy, k):
    """Screen pixel -> sheet coords for a flat square sheet seen from above.
    k=1: square turned 45 degrees (diamond), k=2: 2:1 isometric."""
    px, py = x + 0.5 - cx, y + 0.5 - cy
    return (px + k * py) / 2, (k * py - px) / 2


def iso_sheet(art, L=8, cx=7.5, cy=3.0, k=2, thick=None, outline=None):
    """Flat square sheet, art(u, v) -> colour with u, v in [0, L).
    Optional 1 px thickness under the front edges."""
    s = Sprite()
    for y in range(16):
        for x in range(16):
            u, v = sheet_uv(x, y, cx, cy, k)
            if 0 <= u < L and 0 <= v < L:
                s.put(x, y, art(u, v))
    if thick:
        src = s.copy()
        for (x, y) in src.filled():
            if src.get(x, y + 1) is None:
                s.put(x, y + 1, thick)
    if outline:
        s.outline(fixed=outline)
    return s


def pile(ramp, width=11, height=6, cx=7.5, base_y=13, sparkle=None, seed=1, grain=0.0):
    """Powder heap: half-ellipse dome, lit from the top-left.
    ramp = [outline, dark, mid, light, highlight]."""
    s = Sprite()
    rx, ry = width / 2, height
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - cx) / rx, (base_y + 0.5 - (y + 0.5)) / ry
            if dy >= -0.01 and dx * dx + dy * dy <= 1.0 and y <= base_y:
                # normal of the dome, light from top-left
                nz = math.sqrt(max(0.0, 1 - dx * dx - dy * dy))
                lum = (-dx * 0.55 + dy * 0.45 + nz * 0.7)
                n = ((x * 73856093) ^ (y * 19349663) ^ seed) % 7
                lum += (n - 3) * grain
                c = ramp[1] if lum < 0.35 else ramp[2] if lum < 0.72 else ramp[3] if lum < 0.98 else ramp[4]
                s.put(x, y, c)
    if sparkle:
        for (x, y) in sparkle:
            if s.get(x, y) is not None:
                s.put(x, y, ramp[4])
    s.outline(fixed=ramp[0])
    return s


def round_pill(s, cx, cy, face, edge, shade, outline, rx=2.5, ry=1.5, depth=1, mark=None):
    """Round tablet seen at an angle: elliptical face, lit rim top-left,
    shaded rim bottom-right, `depth` px of tablet edge below. Use integer
    cx, cy and x.5 radii for a symmetric pixel ellipse."""
    pts = set()
    for y in range(16):
        for x in range(16):
            if ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2 <= 1.0:
                pts.add((x, y))
    for (x, y) in pts:
        for d in range(1, depth + 1):
            if (x, y + d) not in pts:
                s.put(x, y + d, edge)
    hi = shift(face, 0.4)
    for (x, y) in pts:
        c = face
        if (x, y + 1) not in pts or ((x + 1, y) not in pts and y + 0.5 > cy):
            c = shade
        s.put(x, y, c)
    top = min(y for _, y in pts)
    left = min(x for x, y in pts if y == top)
    s.put(left, top + 1, hi)
    s.put(left + 1, top, hi)
    for (x, y) in (mark or ()):
        s.put(x, y, shade)
    return pts


LIGHT = (-0.55, -0.62, 0.56)


def balls(s, items, ramp, light=LIGHT, bias=0.0, mask=None):
    """Shade overlapping ellipsoids. items: (cx, cy, rx, ry, z0[, ramp]).
    The highest surface owns the pixel, so crevices between lumps fall
    into the dark end of the ramp. ramp: dark -> light."""
    L = light
    n = math.sqrt(sum(v * v for v in L))
    L = tuple(v / n for v in L)
    for y in range(16):
        for x in range(16):
            best = None
            for it in items:
                cx, cy, rx, ry, z0 = it[:5]
                dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
                q = 1 - dx * dx - dy * dy
                if q < 0:
                    continue
                h = math.sqrt(q)
                z = z0 + h * min(rx, ry)
                if best is None or z > best[0]:
                    best = (z, dx, dy, h, it[5] if len(it) > 5 else ramp)
            if best is None or (mask and not mask(x, y)):
                continue
            _, dx, dy, h, rp = best
            lum = dx * L[0] + dy * L[1] + h * L[2] + bias
            i = int((lum + 0.25) / 1.25 * len(rp))
            s.put(x, y, rp[max(0, min(len(rp) - 1, i))])
    return s


def stick(s, p0, p1, width, colour, steps=200):
    """Straight stick from p0 to p1. width(t) in pixels, colour(t, d) with
    d in [-1, 1] across the stick; for a bottom-left -> top-right stick
    d < 0 is the upper-left (lit) half."""
    (x0, y0), (x1, y1) = p0, p1
    L = math.hypot(x1 - x0, y1 - y0)
    ux, uy = (x1 - x0) / L, (y1 - y0) / L
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - x0, y + 0.5 - y0
            t = (px * ux + py * uy) / L
            if not 0 <= t <= 1:
                continue
            d = px * -uy + py * ux     # signed distance from the axis
            w = width(t)
            if abs(d) <= w / 2:
                s.put(x, y, colour(t, d / max(w / 2, 0.01)))
    return s


# ======================================================================
#  LSD / ALD-52
# ======================================================================
@sprite("orangesunshine_bottle", [TEX + "orangesunshine_bottle.png"], "refined original",
        l16("orangesunshine_bottle"),
        "Same corked flask and orange liquid. Clean glass outline, tan cork, one top-left glint, "
        "smooth liquid ramp instead of noise. 1.21.11 id ald52 now points at this texture.")
def orangesunshine_bottle():
    return flask(ORANGE, level=8)


@sprite("lsd_bottle", [TEX + "lsd_bottle.png"], "refined original", l16("lsd_bottle"),
        "Same flask. Liquid toned from neon magenta to a faint violet tint (real LSD solution is "
        "near clear). 1.21.11 id lsd25 now points at this texture.")
def lsd_bottle():
    return flask(LSD, level=8)


def blotter_sheet(print_fn, paper=W1, perf=None, edge=None, L=6.5, tab=6.5 / 3, cx=8.0, cy=1.0, k=1):
    """Perforated blotter sheet (OS diamond silhouette, 3x3 tabs).
    Perforation = 1 px line where the tab index changes towards the
    bottom-right neighbour."""
    perf = perf or C("#c6c6ce")
    edge = edge or C("#9a9aa8")
    s = iso_sheet(print_fn, L=L, cx=cx, cy=cy, k=k, thick=edge)
    cell = {}
    for y in range(16):
        for x in range(16):
            u, v = sheet_uv(x, y, cx, cy, k)
            if 0 <= u < L and 0 <= v < L:
                cell[(x, y)] = (int(u // tab), int(v // tab))
    for (x, y), c in cell.items():
        nb = [cell.get((x + 1, y)), cell.get((x, y + 1))]
        if any(n is not None and n != c for n in nb):
            col = s.get(x, y)
            s.put(x, y, perf if col == paper else shift(col, -0.2))
    # top-left edges catch the light
    for (x, y) in list(cell):
        if (x - 1, y) not in cell or (x, y - 1) not in cell:
            if (x + 1, y) in cell and (x, y + 1) in cell:
                s.put(x, y, shift(s.get(x, y), 0.25))
    s.outline(fixed=C("#5a595a"))
    return s


@sprite("blotter", [TEX + "blotter.png"], "refined original", l16("blotter"),
        "Blank blotter sheet kept as a flat diamond sheet. Now a clean diamond (sheet turned 45 degrees, taller than the old 2:1 one so the print reads at 1x) with perforated "
        "tabs and paper thickness on the front edges.")
def blotter():
    return blotter_sheet(lambda u, v: W1)


@sprite("lsd_blotter", [TEX + "lsd_blotter.png"], "refined original", l16("lsd_blotter"),
        "Keeps the original blue / yellow / red / green print, redrawn as a centred print across "
        "perforated tabs.")
def lsd_blotter():
    cols = [C("#ffd906"), C("#ca2e11"), C("#4a933c"), C("#3051bb")]

    def pr(u, v):
        r = math.hypot(u - 3.25, v - 3.25)
        return cols[min(3, int(r / 1.0))]
    return blotter_sheet(pr)


@sprite("orangesunshine_blotter", [TEX + "orangesunshine_blotter.png"], "refined original",
        l16("orangesunshine_blotter"),
        "Orange sheet kept. Printed sun in the middle (yellow disc, orange rays) over perforated tabs.")
def orangesunshine_blotter():
    def pr(u, v):
        r = math.hypot(u - 3.25, v - 3.25)
        ang = math.atan2(v - 3.25, u - 3.25)
        if r < 1.5:
            return C("#ffd906")
        if r < 2.9 and math.cos(ang * 4) > 0.0:
            return C("#ee9f01")
        return C("#f47204")
    return blotter_sheet(pr)


# ======================================================================
#  Cannabis
# ======================================================================
def cannabis_leaf(ramp, droop=0.0, rib=None):
    """Seven-leaflet palmate leaf. ramp: outline-dark -> light (>= 5)."""
    s = Sprite()
    bx, by = 7.5, 11.6
    leaflets = [(0, 10.4, 1.55), (-33, 9.0, 1.45), (33, 9.0, 1.45),
                (-66, 7.0, 1.2), (66, 7.0, 1.2), (-100, 4.3, 0.9), (100, 4.3, 0.9)]
    for ang, ln, wd in leaflets:
        a = math.radians(ang + (droop * ang / 66 if ang else 0))
        ux, uy = math.sin(a), -math.cos(a)
        for y in range(16):
            for x in range(16):
                px, py = x + 0.5 - bx, y + 0.5 - by
                t = (px * ux + py * uy) / ln
                if not 0.06 < t <= 1.0:
                    continue
                d = px * -uy + py * ux
                w = wd * math.sin(math.pi * min(1.0, t ** 0.75)) + 0.25
                if abs(d) > w:
                    continue
                # serration: notch the edge every other step
                if abs(d) > w - 0.55 and int(t * ln * 1.4) % 2 == 1 and t < 0.92:
                    continue
                lit = (-uy * -0.7 + ux * -0.7) * d     # >0 = this half faces the light
                if abs(d) < 0.45 and 0.12 < t < 0.85:
                    c = rib or ramp[3]
                elif lit > 0.15:
                    c = ramp[3] if t > 0.25 else ramp[2]
                else:
                    c = ramp[2] if t > 0.25 else ramp[1]
                s.put(x, y, c)
    s.vline(7, 12, 14, ramp[1])
    s.put(8, 12, ramp[1])
    s.outline(fixed=ramp[0])
    return s


@sprite("weed_leaf", [TEX + "cannabis_leaf.png", TEX + "weed_leaf.png"], "refined original",
        l16("weed_leaf"),
        "Same seven-leaflet cannabis leaf. Each leaflet now has a lit half, a shaded half, a "
        "midrib and serrated edges. One dark-green outline.")
def weed_leaf():
    return cannabis_leaf([C("#0c2715"), C("#21440e"), C("#3d7d30"), C("#60873b")], rib=C("#74a54b"))


@sprite("dried_weed_leaf", [TEX + "dried_cannabis_leaf.png", TEX + "dried_weed_leaf.png"],
        "refined original", l16("dried_weed_leaf"),
        "Same leaf shape as weed_leaf, drooping, in cured olive-khaki instead of the muddy original.")
def dried_weed_leaf():
    return cannabis_leaf([C("#2c1b09"), C("#535c19"), C("#6e7326"), C("#8a9239")], droop=14,
                         rib=C("#b8c470"))


BUD = [C(h) for h in ("#19350b", "#304f12", "#467230", "#60873b", "#74a54b", "#8aaf36")]
BUD_DRY = [C(h) for h in ("#2c1b09", "#434519", "#535c19", "#6e7326", "#8a9239", "#b8c470")]


def bud(ramp, pistil, pistil_d, frost, outline):
    s = Sprite()
    lumps = [(7.6, 3.4, 1.9, 2.2, 0.0), (6.4, 6.0, 2.6, 2.4, 0.2), (9.4, 6.4, 2.3, 2.3, 0.0),
             (5.4, 9.0, 2.6, 2.6, 0.3), (8.8, 9.4, 2.9, 2.6, 0.4), (7.0, 11.8, 2.6, 2.0, 0.1),
             (10.8, 10.4, 1.8, 2.0, 0.0)]
    balls(s, lumps, ramp)
    # sugar-leaf tips sticking out of the cola
    for (x, y) in ((3, 7), (2, 6), (12, 8), (13, 7), (11, 4)):
        s.put(x, y, ramp[2])
    s.put(7, 14, ramp[1]); s.put(7, 13, ramp[1]); s.put(8, 13, ramp[0])
    for (x, y) in ((6, 4), (9, 5), (4, 8), (10, 8), (7, 10), (11, 11), (5, 11), (8, 7)):
        s.put(x, y, pistil)
    for (x, y) in ((7, 5), (10, 9), (6, 12), (4, 10)):
        s.put(x, y, pistil_d)
    for (x, y) in ((7, 2), (5, 5), (8, 8), (4, 9), (6, 9)):
        s.put(x, y, frost)
    s.outline(fixed=outline)
    return s


@sprite("weed_bud", [TEX + "cannabis_buds.png", TEX + "weed_bud.png"], "refined original",
        l16("weed_bud"),
        "Was a flat olive blob. Now a lumpy cola of calyx clusters lit from the top-left, orange "
        "pistils, white trichome frost and sugar-leaf tips.")
def weed_bud():
    return bud(BUD, C("#ee9f01"), C("#aa4521"), C("#cce7bd"), C("#0c2715"))


@sprite("dried_weed_bud", [TEX + "dried_cannabis_buds.png", TEX + "dried_weed_bud.png"],
        "refined original", l16("dried_weed_bud"),
        "Was a grey-brown rock. Now the same cola as weed_bud, cured: olive-khaki, rust pistils, "
        "heavier frost.")
def dried_weed_bud():
    return bud(BUD_DRY, C("#c18714"), C("#672a11"), C("#eee3ab"), C("#2c1b09"))


@sprite("weed_seeds", [TEX + "cannabis_seeds.png", TEX + "weed_seeds.png"], "refined original",
        l16("weed_seeds"),
        "Scattered dots replaced by five real cannabis seeds: grey-brown ovals with darker tiger "
        "mottling and a top-left shine.")
def weed_seeds():
    s = Sprite()
    ramp = [C("#3f3428"), C("#563f28"), C("#776958"), C("#a1917a"), C("#d5c5b1")]
    seeds = [(4.0, 4.0), (11.5, 3.6), (7.6, 8.2), (3.6, 12.2), (11.8, 11.8)]
    for i, (cx, cy) in enumerate(seeds):
        balls(s, [(cx, cy, 1.5, 2.0 if i % 2 else 1.8, 0)], ramp)
        s.put(int(cx), int(cy + 0.6), ramp[1])
    s.outline(fixed=C("#2c1b09"))
    return s


def joint_shape(paper, tip, lit=False):
    s = Sprite()

    def col(t, d):
        if t < 0.2:
            return tip[1] if d > 0.2 else tip[0]
        if t > 0.93:
            return paper[2]
        c = paper[1] if d > 0.25 else paper[0]
        return c

    stick(s, (2.2, 13.8), (13.4, 2.6), lambda t: 1.9 + 1.2 * t, col)
    # herb showing through the paper
    for (x, y) in ((7, 8), (9, 6), (10, 6), (8, 8)):
        if s.get(x, y) is not None:
            s.put(x, y, paper[3])
    s.put(13, 2, paper[2]); s.put(14, 1, paper[2])           # twisted end
    if lit:
        for (x, y), c in (((12, 3), C("#ca2e11")), ((13, 3), C("#f47204")), ((12, 2), C("#f47204")),
                          ((13, 2), C("#ffd906")), ((14, 1), C("#9a9aa8")), ((12, 4), C("#868686"))):
            s.put(x, y, c)
    s.outline(fixed=C("#44413f"))
    return s


JOINT_PAPER = [W1, C("#c6c6ce"), C("#b5b5b2"), C("#8aaf36")]
CRUTCH = [C("#d2b492"), C("#b4905a")]


@sprite("joint", [TEX + "joint.png"], "refined original", l16("joint"),
        "Same diagonal joint. Now a cone with a tan crutch at the mouth end, white paper with "
        "green herb showing through, and a twisted tip.")
def joint():
    return joint_shape(JOINT_PAPER, CRUTCH)


@sprite("joint", [TEX + "joint_using.png"], "refined original", base("joint_using"),
        "Lit variant of joint: ember and ash at the twisted end.", variant="using")
def joint_using():
    return joint_shape(JOINT_PAPER, CRUTCH, lit=True)


@sprite("weed_extract", [TEX + "weed_extract.png"], "redrawn", l16("weed_extract"),
        "Was a yellow puddle in a grey dish. Now true-to-life shatter: a glassy amber slab with "
        "highlights on a square of parchment.")
def weed_extract():
    paper = iso_sheet(lambda u, v: C("#f7efd4") if (u + v) % 4 > 0.6 else C("#eee3ab"),
                      L=7.0, cx=8.0, cy=4.5, k=2, thick=C("#d2b492"))
    s = paper
    amber = [C("#a47518"), C("#c18714"), C("#d89410"), C("#ee9f01"), C("#ffd906")]
    slab = [
        "................",
        "................",
        "................",
        "................",
        "......bcc.......",
        "....bcddcc......",
        "...bcdccdcc.....",
        "...cdcecdddc....",
        "....cddddcdd....",
        ".....cddddd.....",
        "......add.......",
    ]
    s.grid(slab, {"a": amber[0], "b": amber[4], "c": amber[3], "d": amber[2], "e": W0})
    s.put(5, 6, W0)
    s.outline(fixed=C("#805c36"))
    return s


@sprite("hash_muffin", [TEX + "hash_muffin.png"], "refined original", l16("hash_muffin"),
        "Same muffin. Domed golden-brown top with green-brown hash flecks, pleated paper cup.")
def hash_muffin():
    s = Sprite()
    top = [C("#563f28"), C("#805c36"), C("#9e7143"), C("#b4905a"), C("#d2b492")]
    balls(s, [(7.6, 6.6, 6.2, 4.4, 0)], top, mask=lambda x, y: y <= 8)
    cup = [C("#9a9aa8"), C("#c6c6ce"), C("#efebea")]
    for y in range(9, 15):
        inset = (y - 9) // 3
        for x in range(2 + inset, 14 - inset):
            c = cup[2] if x % 2 == 0 else cup[1]
            if x >= 12 - inset:
                c = cup[0] if x % 2 else cup[1]
            s.put(x, y, c)
    for (x, y) in ((5, 5), (9, 4), (11, 6), (6, 7), (8, 6), (4, 7)):
        s.put(x, y, C("#535c19"))
    s.put(5, 3, C("#eee3ab"))
    s.outline(fixed=C("#3f3428"))
    return s


@sprite("cake_bar", [TEX + "cake_bar.png"], "redrawn", l16("cake_bar"),
        "448x448 photo-like original redrawn at 16x16: white disposable vape pen with a dark "
        "mouthpiece, amber oil window and the black wordmark hinted by two pixels.")
def cake_bar():
    s = Sprite()
    body = [C("#efebea"), C("#cdcdcd"), C("#9a9aa8")]

    def col(t, d):
        if t > 0.86:
            return K2 if d > 0 else K3
        if 0.30 < t < 0.44:
            return C("#ee9f01") if d < 0.1 else C("#c18714")
        if d < -0.3:
            return W0
        return body[1] if d > 0.35 else body[0]

    stick(s, (2.0, 14.0), (13.6, 2.4), lambda t: 3.0 if t < 0.9 else 2.2, col)
    s.put(8, 8, K1); s.put(9, 7, K1)
    s.outline(fixed=C("#5a595a"))
    return s


# ======================================================================
#  Glassware: bong, rig
# ======================================================================
BONG = [
    "................",
    "....lgs.........",
    "....lgs.........",
    "....lgs.........",
    "....lgs.........",
    "....lgs.........",
    "....lgs.....MMm.",
    "...lgggs....kmk.",
    "..lgggggs...gs..",
    ".lgggggggsgs....",
    ".lggggggggs.....",
    ".lggggggggs.....",
    ".lgggggggss.....",
    ".lggggggsss.....",
    "................",
    "................",
]


def bong(water):
    s = Sprite()
    leg = {"l": GLASS["l"], "g": GLASS["b"], "s": GLASS["s"], "M": GR[5], "m": GR[2], "k": K3}
    s.grid(BONG, leg)
    if water:
        for y in range(10, 14):
            for x in range(1, 11):
                c = s.get(x, y)
                if c is not None and c != GLASS["l"]:
                    s.put(x, y, C("#3f7fd0") if y == 10 else C("#3051bb") if c == GLASS["s"] else C("#5d8fde"))
    s.put(5, 2, W0); s.put(2, 10, W0); s.put(2, 11, W0)
    s.outline(fixed=GLASS["o"])
    return s


@sprite("bong", [TEX + "empty_bong.png"], "refined original", l16("empty_bong"),
        "Same beaker bong. Glass now has a body tint, lit left edge and glints. Steel bowl on the "
        "downstem.", variant="empty")
def empty_bong():
    return bong(False)


@sprite("bong", [TEX + "filled_bong.png"], "refined original", l16("filled_bong"),
        "Filled variant of the refined bong: water in the beaker base.", variant="filled")
def filled_bong():
    return bong(True)


RIG = [
    "................",
    "...lgs..........",
    "....lgs.........",
    ".....lg.........",
    ".....lg.........",
    ".....lg.........",
    ".....lg.........",
    "....lggs........",
    "...lggggs.......",
    "..lggggggs.qqq..",
    "..lggggggsgsqq..",
    "..lgggggggs.Qq..",
    "...lggggss......",
    "....lssss.......",
    "................",
    "................",
]


def rig(water):
    s = Sprite()
    s.grid(RIG, {"l": GLASS["l"], "g": GLASS["b"], "s": GLASS["s"], "q": W1, "Q": W0})
    if water:
        for y in range(10, 14):
            for x in range(2, 11):
                c = s.get(x, y)
                if c is not None and c != GLASS["l"]:
                    s.put(x, y, C("#3f7fd0") if y == 10 else C("#3051bb") if c == GLASS["s"] else C("#5d8fde"))
    s.put(4, 9, W0); s.put(3, 10, W0)
    s.outline(fixed=GLASS["o"])
    return s


@sprite("rig", [TEX + "empty_rig.png"], "redrawn", l16("empty_rig"),
        "Was a flat gravy-boat shape. Now a real mini dab rig: egg chamber, bent neck and "
        "mouthpiece, side joint with a quartz banger.", variant="empty")
def empty_rig():
    return rig(False)


@sprite("rig", [TEX + "filled_rig.png"], "redrawn", l16("filled_rig"),
        "Filled variant of the redrawn rig: water in the chamber.", variant="filled")
def filled_rig():
    return rig(True)


@sprite("smoking_pipe", [TEX + "smoking_pipe.png"], "refined original", l16("smoking_pipe"),
        "Same briar pipe. Bowl with charred rim, wood grain, lit top-left, black vulcanite stem.")
def smoking_pipe():
    s = Sprite()
    wood = {"a": C("#b98a5a"), "b": C("#9e7143"), "c": C("#805c36"), "d": C("#563f28"),
            "e": C("#402810"), "r": C("#2c1b09"), "k": K1, "s": K2, "h": C("#5a595a")}
    s.grid([
        "................",
        "................",
        "................",
        "........abbbbc..",
        "........arrrrd..",
        "........abbbcd..",
        "........abbcbd..",
        "........abbbcd..",
        "..hs....abcbcd..",
        ".hssk...bbbccd..",
        "..ssskkbbcccdd..",
        "....sssbcccdd...",
        ".........ddd....",
        "................",
    ], wood)
    s.outline(fixed=C("#2c1b09"))
    return s


# ======================================================================
#  Opium, codeine, morphine
# ======================================================================
for _n, _lvl, _txt in ((0, 99, "empty"), (1, 12, "a small amount of"), (2, 10, "half full of"),
                       (3, 7, "full of")):
    def _mk(n=_n, lvl=_lvl):
        return flask(OPIUM if lvl < 99 else None, level=lvl)
    _mk.__name__ = f"opium_bottle_{_n}"
    sprite(f"opium_bottle_{_n}", [TEX + f"opium_bottle{_n}.png"], "refined original",
           l16(f"opium_bottle{_n}"),
           f"Same corked flask, {_txt} opium. Liquid changed from purple-grey to the real "
           "dark red-brown of raw opium / laudanum; clean fill steps 0-3.")(_mk)


@sprite("codeine", [TEX + "codeine.png"], "redrawn", l16("codeine"),
        "320x320 cartoon original redrawn at 16x16: white double-stacked foam cup with purple "
        "codeine syrup at the rim. No brand text.")
def codeine():
    s = Sprite()
    foam = [C("#9a9aa8"), C("#c6c6ce"), C("#efebea"), W0]
    lean = [C("#7a2f78"), C("#b83dba"), C("#d46ac0")]
    for y in range(4, 15):
        half = 6.0 - (y - 4) * 0.21
        x0, x1 = round(7.5 - half + 0.01), round(7.5 + half - 0.01) - 1
        for x in range(x0, x1 + 1):
            c = foam[2]
            if x <= x0 + 1:
                c = foam[3]
            elif x == x1:
                c = foam[0]
            elif x >= x1 - 2:
                c = foam[1]
            s.put(x, y, c)
    s.hline(5, 10, 1, foam[2])                         # back rim
    s.hline(3, 4, 2, foam[3]); s.hline(5, 10, 2, lean[2]); s.hline(11, 12, 2, foam[1])
    s.put(2, 3, foam[3]); s.hline(3, 10, 3, lean[1]); s.hline(11, 12, 3, lean[0]); s.put(13, 3, foam[0])
    s.hline(3, 5, 4, W0)                                # front rim highlight
    s.hline(2, 13, 8, foam[1]); s.put(2, 8, foam[2]); s.put(13, 8, foam[0])
    s.hline(3, 9, 9, W0)
    s.outline(fixed=C("#5a595a"))
    return s


@sprite("morphine_bottle", [TEX + "morphine_bottle.png"], "refined original", l16("morphine_bottle"),
        "Same flask, now with clear pale solution and a white pharmacy label (grey print lines).")
def morphine_bottle():
    return flask(CLEAR, level=8, label=(W1, GR[3], GR[2]))


# ======================================================================
#  Coca, cocaine
# ======================================================================
@sprite("coca_leaf", [TEX + "coca_leaves.png", TEX + "coca_leaf.png"], "refined original",
        l16("coca_leaf"),
        "Same diagonal leaf, true Erythroxylum coca look: smooth oval blade, midrib and the two "
        "curved lines either side of it that mark a real coca leaf.")
def coca_leaf():
    s = Sprite()
    ramp = [C("#21440e"), C("#4a933c"), C("#659440"), C("#8aaf36"), C("#baec29")]
    ux, uy = 0.7071, -0.7071
    cx, cy, ln, wd = 7.6, 8.4, 6.4, 3.3
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - cx, y + 0.5 - cy
            t = (px * ux + py * uy) / ln
            d = px * -uy + py * ux
            if abs(t) > 1:
                continue
            w = wd * math.sqrt(max(0, 1 - t * t)) * (1 - 0.15 * t)
            if abs(d) <= w:
                c = ramp[2] if d > 0 else ramp[3]
                if abs(abs(d) - w * 0.55) < 0.35 and abs(t) < 0.75:
                    c = ramp[1] if d > 0 else ramp[2]
                if abs(d) < 0.42:
                    c = ramp[4]
                s.put(x, y, c)
    s.put(2, 14, ramp[0]); s.put(3, 13, ramp[1])
    s.outline(fixed=ramp[0])
    return s


@sprite("coca_seeds", [TEX + "coca_seeds.png"], "redrawn", l16("coca_seeds"),
        "Brown specks replaced by what coca is sown from: small glossy red coca drupes.")
def coca_seeds():
    s = Sprite()
    ramp = [C("#5c1724"), C("#8f0f29"), C("#ca2e11"), C("#fc0000"), C("#f3c4ac")]
    for (cx, cy) in ((4.6, 5.0), (10.2, 4.2), (7.4, 9.4), (3.8, 11.6), (11.4, 11.0)):
        balls(s, [(cx, cy, 1.7, 2.1, 0)], ramp)
    for (x, y) in ((4, 2), (10, 1), (7, 6)):
        s.put(x, y, C("#4a6f40"))
    s.outline(fixed=C("#2c1b09"))
    return s


@sprite("coca_mulch", [TEX + "coca_mulch.png"], "refined original", l16("coca_mulch"),
        "Same green heap, now chopped leaf pieces with visible fragments instead of noise.")
def coca_mulch():
    s = pile([C("#21440e"), C("#4a6f40"), C("#659440"), C("#8aaf36"), C("#baec29")],
             width=13, height=8, grain=0.09, seed=5)
    for (x, y) in ((5, 9), (8, 7), (10, 10), (6, 12), (9, 11), (4, 11)):
        s.put(x, y, C("#304f12"))
    for (x, y) in ((6, 8), (9, 9), (11, 12)):
        s.put(x, y, C("#d0e571"))
    return s


COKE = [C("#737373"), C("#b5b5b2"), C("#cdcdcd"), C("#efebea"), W0]


@sprite("cocaine_powder", [TEX + "cocaine_powder.png"], "refined original", l16("cocaine_powder"),
        "Same white heap. Smooth dome lit from the top-left, crystalline glints, neutral grey "
        "outline.")
def cocaine_powder():
    return pile(COKE, width=13, height=8, sparkle=[(5, 8), (8, 7), (10, 10), (4, 11)])


@sprite("cocaine_dust", [TEX + "cocaine_dust.png"], "refined original", l16("cocaine_dust"),
        "Same small pinch of powder, now a clean little dome with one glint plus loose grains.")
def cocaine_dust():
    s = pile(COKE, width=7, height=4, base_y=12, sparkle=[(6, 10)])
    for (x, y) in ((2, 12), (12, 13), (13, 11)):
        s.put(x, y, COKE[3])
    return s


@sprite("cocaine_rock", [TEX + "cocaine_rock.png"], "refined original", l16("cocaine_rock"),
        "Same rocks, now off-white angular chunks (crack cocaine is waxy and off-white) with "
        "hard faceted shading.")
def cocaine_rock():
    s = Sprite()
    leg = {"a": W0, "b": C("#f7efd4"), "c": C("#dfcfc7"), "d": C("#d5c5b1"), "e": C("#a1917a")}
    s.grid([
        "................",
        "................",
        "................",
        "......abb.......",
        ".....abbbc......",
        "....abbbccd.....",
        "...abbbcccdd....",
        "...bbbccccdd....",
        "...bbcccddde....",
        "....ccdddee.....",
        "...........ab...",
        "..ab......abbc..",
        ".abbc....abccdd.",
        ".bccdd...bccdde.",
        "..dde.....ddee..",
        "................",
    ], leg)
    s.outline(fixed=C("#776958"))
    return s


# ======================================================================
#  Tobacco, nicotine
# ======================================================================
def broad_leaf(ramp, rib, vein, outline):
    s = Sprite()
    ux, uy = 0.7071, -0.7071
    cx, cy, ln, wd = 8.0, 8.0, 7.2, 4.1
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - cx, y + 0.5 - cy
            t = (px * ux + py * uy) / ln
            d = px * -uy + py * ux
            if abs(t) > 1:
                continue
            tt = (t + 1) / 2
            w = wd * math.sin(math.pi * tt ** 0.85) * (1.0 if tt < 0.96 else 0.6)
            if abs(d) <= w:
                c = ramp[2] if d > 0 else ramp[3]
                if abs(d) < 0.45:
                    c = rib
                elif int((t * ln - abs(d) * 0.9) * 0.75) % 2 == 0 and abs(d) < w - 0.8 and abs(t) < 0.8:
                    c = vein if d < 0 else ramp[1]
                s.put(x, y, c)
    s.put(1, 14, rib); s.put(2, 13, rib)
    s.outline(fixed=outline)
    return s


@sprite("tobacco", [TEX + "tobacco.png"], "refined original", l16("tobacco"),
        "Same diagonal leaf, now the broad Nicotiana blade with a pale midrib and paired "
        "lateral veins.")
def tobacco():
    return broad_leaf([C("#19350b"), C("#304f12"), C("#3d7d30"), C("#4a933c")], C("#8cb182"),
                      C("#60873b"), C("#0c2715"))


@sprite("dried_tobacco", [TEX + "dried_tobacco.png"], "redrawn", l16("dried_tobacco"),
        "Was a dark mottled leaf. Now a cured (flue-cured) tobacco leaf: golden-brown blade, "
        "same shape as tobacco.")
def dried_tobacco():
    return broad_leaf([C("#402810"), C("#805c36"), C("#a47518"), C("#c18714")], C("#d2b492"),
                      C("#d89410"), C("#2c1b09"))


@sprite("tobacco_seeds", [TEX + "tobacco_seeds.png"], "refined original", l16("tobacco_seeds"),
        "Scattered dots kept but gathered into a small heap of tiny brown seeds (real tobacco "
        "seed is dust-fine).")
def tobacco_seeds():
    s = pile([C("#2c1b09"), C("#402810"), C("#563f28"), C("#805c36"), C("#b98a5a")], width=11,
             height=5, grain=0.12, seed=3)
    for (x, y) in ((2, 13), (13, 12), (12, 14), (3, 11)):
        s.put(x, y, C("#563f28"))
    return s


def cig(lit=False):
    s = Sprite()

    def col(t, d):
        if t < 0.3:
            base = C("#d89410") if d < 0.2 else C("#a47518")
            return C("#ee9f01") if (round(t * 40) % 3 == 0 and d < 0.2) else base
        if t > 0.95:
            return C("#805c36")
        return W0 if d < -0.2 else W1 if d < 0.4 else C("#c6c6ce")

    stick(s, (2.4, 13.6), (13.2, 2.8), lambda t: 2.2, col)
    if lit:
        for (x, y), c in (((12, 3), C("#ca2e11")), ((13, 3), C("#f47204")), ((12, 2), C("#868686")),
                          ((13, 2), C("#9a9aa8")), ((11, 4), C("#b5b5b2"))):
            s.put(x, y, c)
    s.outline(fixed=C("#44413f"))
    return s


@sprite("cigarette", [TEX + "cigarette.png"], "refined original", l16("cigarette"),
        "Same diagonal cigarette, now with a speckled cork-tipped filter, white paper with a "
        "shaded underside and tobacco showing at the open end.")
def cigarette():
    return cig()


@sprite("cigarette", [TEX + "cigarette_using.png"], "refined original", base("cigarette_using"),
        "Lit variant: ember and ash.", variant="using")
def cigarette_using():
    return cig(True)


@sprite("nic", [TEX + "nic.png"], "redrawn", l16("nic"),
        "Was a yellow blob. Now a real nicotine e-liquid dropper bottle: translucent plastic, "
        "amber liquid, black child-proof cap, white label.")
def nic():
    s = Sprite()
    leg = {"k": K2, "K": K3, "h": C("#5a595a"), "t": GR[4], "p": C("#f7efd4"), "a": C("#ee9f01"),
           "A": C("#c18714"), "d": C("#a47518"), "w": W1, "g": GR[2], "l": W0}
    s.grid([
        "................",
        ".......t........",
        ".......t........",
        "......htK.......",
        ".....hkkkK......",
        ".....hkkkK......",
        ".....hkkkK......",
        "....pppppp......",
        "....paaaaA......",
        "....lwwwwg......",
        "....lwggwg......",
        "....lwwwwg......",
        "....laaaAd......",
        "....paaaAd......",
        "................",
    ], leg)
    s.outline(fixed=C("#44413f"))
    return s


# ======================================================================
#  Mushrooms
# ======================================================================
STEM = [C("#a1917a"), C("#d5c5b1"), C("#efebea"), W0]
CUBE_CAP = [C("#672a11"), C("#926248"), C("#b98a5a"), C("#d89410"), C("#d2b492")]


def mushroom(s, cx, top, cap_rx, cap_ry, stem_h, stem_w, cap_ramp, stem=STEM, bruise=None):
    sx0 = int(cx - stem_w / 2 + 0.5)
    for y in range(top + int(cap_ry), top + int(cap_ry) + stem_h):
        for i in range(stem_w):
            x = sx0 + i
            c = stem[3] if i == 0 else stem[1] if i == stem_w - 1 else stem[2]
            s.put(x, y, c)
    if bruise:
        s.put(sx0 + stem_w - 1, top + int(cap_ry) + stem_h - 1, bruise)
    balls(s, [(cx, top + cap_ry, cap_rx, cap_ry, 0)], cap_ramp, mask=lambda x, y: y < top + cap_ry + 0.6)
    for x in range(int(cx - cap_rx + 0.6), int(cx + cap_rx + 0.5)):
        y = int(top + cap_ry + 0.6)
        if s.get(x, y - 1) is not None:
            s.put(x, y, C("#3f3428"))                     # gills under the cap edge


@sprite("brown_shrooms", [TEX + "brown_magic_mushrooms.png", TEX + "brown_shrooms.png"],
        "refined original", l16("brown_shrooms"),
        "Was a single orange cap. Now two Psilocybe cubensis: caramel caps with a darker centre, "
        "dark gills, tall white stems with a blue bruise at the base.")
def brown_shrooms():
    s = Sprite()
    mushroom(s, 10.0, 4, 3.4, 2.4, 7, 2, CUBE_CAP, bruise=C("#6797c7"))
    mushroom(s, 5.0, 1, 3.9, 2.8, 9, 2, CUBE_CAP, bruise=C("#6797c7"))
    s.put(5, 2, C("#926248")); s.put(4, 2, C("#926248"))
    s.outline(fixed=C("#3f3428"))
    return s


@sprite("red_shrooms", [TEX + "red_magic_mushrooms.png", TEX + "red_shrooms.png"],
        "refined original", l16("red_shrooms"),
        "Same red cap, now a true Amanita muscaria: domed scarlet cap with white warts, white "
        "stem with a ring and a bulb base.")
def red_shrooms():
    s = Sprite()
    cap = [C("#5c1724"), C("#8f0f29"), C("#ca2e11"), C("#fc0000"), C("#f47204")]
    mushroom(s, 7.5, 1, 6.2, 4.2, 9, 3, cap)
    s.hline(6, 9, 8, STEM[1]); s.hline(5, 10, 8, STEM[2])          # ring
    s.rect(6, 13, 9, 14, STEM[1]); s.put(5, 14, STEM[1]); s.put(10, 14, STEM[0]); s.put(6, 13, STEM[3])
    for (x, y) in ((4, 3), (7, 2), (10, 3), (5, 5), (9, 5), (12, 5), (2, 5)):
        if s.get(x, y) is not None:
            s.put(x, y, W1)
    s.outline(fixed=C("#2c1b09"))
    return s


@sprite("dried_brown_shrooms", [TEX + "dried_brown_shrooms.png"], "refined original",
        l16("dried_brown_shrooms"),
        "Was a 3 px speck. Now a small heap of dried cubensis: shrivelled tan caps, twisted grey "
        "stems with blue-grey staining.")
def dried_brown_shrooms():
    s = Sprite()
    leg = {"b": C("#d2b492"), "c": C("#b4905a"), "d": C("#805c36"), "e": C("#563f28"),
           "s": C("#d5c5b1"), "S": C("#a1917a"), "t": C("#776958"), "q": C("#6797c7")}
    s.grid([
        "................",
        "................",
        "......bbc.......",
        "....bbcccd......",
        "...bccdccdd.....",
        "...cddedddee....",
        "....eeeeeee.....",
        "......sS........",
        "......sSt.......",
        ".......sS...bc..",
        ".......sSt.bccd.",
        "..bc....sS.cdde.",
        ".bccd...sSq.eSs.",
        ".cdde....qq.sS..",
        "..eSsS......Sq..",
        "................",
    ], leg)
    s.outline(fixed=C("#2c1b09"))
    return s


@sprite("dried_red_shrooms", [TEX + "dried_red_shrooms.png"], "refined original",
        l16("dried_red_shrooms"),
        "Was a 3 px speck. Now dried Amanita cap pieces: curled dark orange-red chips with a few "
        "faded warts.")
def dried_red_shrooms():
    s = Sprite()
    leg = {"a": C("#d46d49"), "b": C("#aa4521"), "c": C("#8f0f29"), "d": C("#5c1724"),
           "w": C("#d5c5b1"), "g": C("#d2b492")}
    s.grid([
        "................",
        "................",
        "................",
        "...aabbb........",
        "..abbwbbc.......",
        "..abbbbbcd......",
        "..bcbccccd......",
        "...ggggggd......",
        "........aabbb...",
        ".......abwbbbc..",
        ".......abbbcccd.",
        "..ab...bccccccd.",
        ".abwc...gggggg..",
        ".bccd...........",
        "..gg............",
        "................",
    ], leg)
    s.outline(fixed=C("#2c1b09"))
    return s


# ======================================================================
#  Cacti
# ======================================================================
CACTUS = [C("#2f4a38"), C("#425d4b"), C("#5d7866"), C("#829d8b"), C("#a3b3a1")]


@sprite("peyote", [TEX + "peyote.png"], "refined original", l16("peyote"),
        "Same round button, now Lophophora williamsii: low blue-green dome with ribs, white "
        "wool tufts instead of spines and a pink flower on top.")
def peyote():
    s = Sprite()
    lobes = [(7.5, 9.8, 6.6, 4.6, 0)]
    balls(s, lobes, CACTUS, mask=lambda x, y: y <= 14)
    for y in range(16):                 # ribs: radial grooves from the crown
        for x in range(16):
            if s.get(x, y) is None:
                continue
            a = math.atan2((y + 0.5 - 6.6) * 1.4, x + 0.5 - 7.5)
            if y > 6 and abs(math.sin(a * 3.5)) < 0.22:
                s.put(x, y, CACTUS[0] if x > 7 else CACTUS[1])
    for (x, y) in ((4, 8), (11, 8), (7, 9), (3, 11), (12, 11), (9, 12), (6, 12)):
        s.put(x, y, W1)
    s.put(7, 5, C("#ef8fb4")); s.put(8, 5, C("#c95f8c")); s.put(7, 4, C("#ef8fb4")); s.put(8, 6, C("#f3c4ac"))
    s.outline(fixed=C("#1b3624"))
    return s


@sprite("san_pedro", [TEX + "san_pedro.png"], "refined original", l16("san_pedro"),
        "Same column, now Echinopsis pachanoi: blue-green ribbed stem with areoles and short "
        "spines, a domed growing tip.")
def san_pedro():
    s = Sprite()
    for y in range(2, 15):
        for x in range(4, 12):
            rib = (x - 4) % 3
            c = CACTUS[3] if rib == 0 else CACTUS[2] if rib == 1 else CACTUS[1]
            if x >= 10:
                c = CACTUS[1] if rib else CACTUS[0]
            if x == 4:
                c = CACTUS[4]
            s.put(x, y, c)
    for x in range(5, 11):
        s.put(x, 1, CACTUS[3] if x < 8 else CACTUS[2])
    for y in (3, 6, 9, 12):
        for x in (4, 7, 10):
            yy = y + (1 if x == 7 else 0)
            s.put(x, yy, C("#d5c5b1"))
            s.put(x + 1 if x < 10 else x, yy - 1, C("#563f28"))
    s.hline(4, 11, 14, CACTUS[0])
    s.outline(fixed=C("#1b3624"))
    return s


# ======================================================================
#  Party drugs, rolling paper
# ======================================================================
@sprite("mdma", [TEX + "mdma.png"], "refined original", l16("mdma"),
        "Same purple pressed pill, now a thick round tablet in three-quarter view with an "
        "embossed logo and a lit rim.")
def mdma():
    s = Sprite()
    round_pill(s, 8, 7, C("#b83dba"), C("#7a2f78"), C("#99618e"), None, rx=5.5, ry=4.5, depth=2)
    for (x, y) in ((5, 6), (5, 7), (5, 8), (6, 6), (7, 7), (8, 6), (9, 6), (9, 7), (9, 8)):
        s.put(x, y, C("#7a2f78"))
    for (x, y) in ((6, 5), (8, 5), (10, 7)):
        s.put(x, y, C("#d46ac0"))
    s.outline(fixed=C("#360066"))
    return s


@sprite("rolling_paper", [TEX + "rolling_paper.png"], "redrawn", l16("rolling_paper"),
        "Was a grey checker sheet. Now a real booklet of rolling papers: brown card cover with a "
        "white leaf sticking out.")
def rolling_paper():
    s = Sprite()
    leg = {"W": W0, "w": W1, "g": GR[5], "a": C("#b98a5a"), "b": C("#9e7143"), "c": C("#805c36"),
           "d": C("#563f28"), "o": C("#ee9f01"), "O": C("#c18714")}
    s.grid([
        "................",
        "................",
        "................",
        "....WWWWWW......",
        "...WWwwwwwww....",
        "..wwwwwwwwwwg...",
        "..ggggggggggg...",
        ".aaaaaaaaaaaab..",
        ".bccccccccccdd..",
        ".bcooOccccccdd..",
        ".bcOOOccccccdd..",
        ".bccccccccccdd..",
        ".ddddddddddddd..",
        "................",
    ], leg)
    s.outline(fixed=C("#2c1b09"))
    return s


# ======================================================================
#  NEW (approved synthetic chains, not registered yet) -> art/drafts/item
# ======================================================================
PSYCH = [C("#27014a"), C("#5503a1"), C("#8504fa"), C("#b009fb"), C("#d407d9")]


@sprite("psych_dust", [DRAFT + "psych_dust.png"], "new",
        note="Shared material from psych ore: violet heap in the OS psych-ore purple with "
             "pink-white glitter.")
def psych_dust():
    s = pile(PSYCH, width=13, height=7, grain=0.05, seed=9,
             sparkle=[(5, 9), (8, 8), (10, 11), (6, 12), (11, 9)])
    for (x, y) in ((7, 10), (4, 11), (9, 12)):
        s.put(x, y, C("#ef8fb4"))
    return s


@sprite("sunshine_spirit", [DRAFT + "sunshine_spirit.png"], "new",
        note="Shared material from the distillery: tall corked spirit bottle, pale gold "
             "distillate, plain paper label with an orange sun mark (OS identity).")
def sunshine_spirit():
    s = Sprite()
    leg = {"c": CORK["m"], "C": CORK["l"], "d": CORK["d"], "l": GLASS["l"], "g": GLASS["b"],
           "s": GLASS["s"], "a": C("#f7efd4"), "b": C("#eee3ab"), "e": C("#d2b492"), "f": C("#b4905a"),
           "w": W1, "o": C("#f47204"), "y": C("#ffd906"), "W": W0}
    s.grid([
        "................",
        "......Ccd.......",
        "......Ccd.......",
        "......lgs.......",
        "......lgs.......",
        ".....lggs.......",
        "....lgggss......",
        "....abbbef......",
        "....Wbbbef......",
        "....wwwwwe......",
        "....wwoyww......",
        "....wwyoww......",
        "....wwwwwe......",
        "....abbbef......",
        "....abbeef......",
        "................",
    ], leg)
    s.outline(fixed=GLASS["o"])
    for y in (1, 2):
        for x in (5, 9):
            if s.get(x, y) == GLASS["o"]:
                s.put(x, y, CORK["o"])
    s.hline(6, 8, 0, CORK["o"])
    return s


@sprite("rift_salt", [DRAFT + "rift_salt.png"], "new",
        note="Rare reality-rift drop: cluster of cubic salt crystals with a violet-teal rift "
             "sheen on the facets.")
def rift_salt():
    s = Sprite()
    big = ["...TT...", ".TTTTTT.", "LTTTTTTR", "LLLTTRRR", "LLLLRRRR", "LLLLRRRR", "LLLLRRRR",
           ".LLLRRR.", "...LR..."]
    small = ["..TT..", "TTTTTT", "LLTTRR", "LLLRRR", "LLLRRR", ".LLRR."]
    leg = {"T": W1, "L": C("#c3d9de"), "R": C("#6b587c")}
    s.grid(big, leg, 5, 1)
    s.grid(small, leg, 1, 8)
    s.grid(small, leg, 9, 9)
    for (x, y) in ((8, 1), (6, 2), (3, 8), (11, 9)):
        s.put(x, y, W0)
    for (x, y), c in (((10, 6), C("#b009fb")), ((11, 7), C("#d407d9")), ((6, 7), C("#5d8fde")),
                      ((2, 11), C("#5d8fde")), ((13, 12), C("#b009fb"))):
        s.put(x, y, c)
    s.outline(fixed=C("#360066"))
    return s


@sprite("crystal_meth", [DRAFT + "crystal_meth.png"], "new",
        note="Street product (meth): colourless glass-like shards with a faint blue cast, hard "
             "facet light and glints, as the real product looks.")
def crystal_meth():
    s = Sprite()
    leg = {"a": W0, "b": C("#efebea"), "c": C("#c3d9de"), "d": C("#a9c8ea"), "e": C("#6797c7")}
    s.grid([
        "................",
        "........a.......",
        ".......abc......",
        "......abccd.....",
        ".....abbccd.....",
        ".....abccdd.....",
        "...a..bccde.a...",
        "..abc.bcdde.bc..",
        ".abccd.cde.abcd.",
        ".abccde.d..bccd.",
        "..bcdde...abccde",
        "..bcde.a..bccde.",
        "...de.abc..cde..",
        "......bcdd......",
        ".......de.......",
        "................",
    ], leg)
    s.outline(fixed=C("#4e487f"))
    return s


def baggie(content, zip_col=C("#ca2e11")):
    """Small clear zip bag lying flat, `content` = [outline, dark, mid, light, highlight]."""
    s = Sprite()
    bag, bag_l = C("#c6c6ce"), W1
    s.rect(4, 2, 11, 13, bag)
    s.hline(4, 11, 2, zip_col); s.hline(4, 11, 3, W1)
    s.vline(4, 4, 13, bag_l)
    for (x, y) in ((9, 5), (10, 6), (8, 5), (6, 7)):
        s.put(x, y, W0)
    for y in range(8, 14):
        for x in range(5, 11):
            if y >= 9 + abs(x - 7.5) * 0.6 or y >= 12:
                c = content[3] if x < 7 else content[2]
                if y == 13 or x == 10:
                    c = content[1]
                s.put(x, y, c)
    s.put(7, 9, content[4]); s.put(6, 10, content[4])
    s.outline(fixed=C("#5a595a"))
    return s


@sprite("fentanyl_powder", [DRAFT + "fentanyl_powder.png"], "new",
        note="Street product (fentanyl): off-white powder in a small clear zip baggie, as it is "
             "sold. Baggie keeps it apart from the cocaine heap.")
def fentanyl_powder():
    return baggie([C("#776958"), C("#b5b5b2"), C("#dfcfc7"), C("#efebea"), W0])


@sprite("wet_joint", [DRAFT + "wet_joint.png"], "new",
        note="Street product (PCP): the refined joint dipped in Angel Wash, paper stained "
             "brown-amber with a wet sheen and a drip.")
def wet_joint():
    paper = [C("#d2b492"), C("#b4905a"), C("#9e7143"), C("#805c36")]
    s = joint_shape(paper, CRUTCH)
    for (x, y) in ((9, 5), (8, 6), (6, 8)):
        s.put(x, y, C("#f7efd4"))
    s.put(10, 8, C("#c18714")); s.put(10, 9, C("#a47518"))
    return s


@sprite("angel_dust", [DRAFT + "angel_dust.png"], "new",
        note="Street product (PCP powder): off-white crystalline powder in an opened folded "
             "paper bindle.")
def angel_dust():
    s = iso_sheet(lambda u, v: W1 if (u > 1 and v > 1) else C("#cdcdcd"), L=7.6, cx=8.0, cy=3.0, k=2,
                  thick=C("#9a9aa8"))
    heap = pile([C("#776958"), C("#d5c5b1"), C("#dfcfc7"), C("#f7efd4"), W0], width=7, height=4,
                base_y=9, sparkle=[(7, 7)])
    for (x, y) in heap.filled():
        if heap.get(x, y) != C("#776958"):
            s.put(x, y, heap.get(x, y))
    s.outline(fixed=C("#5a595a"))
    return s


@sprite("nbome_blotter", [DRAFT + "nbome_blotter.png"], "new",
        note="Street product (25B-NBOMe, provisional id): blotter sheet like lsd_blotter but a "
             "dark print (black / acid-green stripes) so it is not mistaken for LSD.")
def nbome_blotter():
    def pr(u, v):
        r = math.hypot(u - 3.25, v - 3.25)
        return C("#ffd906") if r < 0.9 else C("#1bc35d") if r < 2.1 else K2
    return blotter_sheet(pr)


@sprite("flakka_gravel", [DRAFT + "flakka_gravel.png"], "new",
        note="Street product (flakka): small white-pink crystal chunks like aquarium gravel, the "
             "real 'gravel' look.")
def flakka_gravel():
    s = Sprite()
    ramp = [C("#99618e"), C("#dfcfc7"), C("#f3c4ac"), W1, W0]
    rocks = [(4.0, 6.0), (8.2, 4.6), (11.6, 7.0), (6.2, 9.4), (10.0, 10.6), (3.6, 11.6), (7.6, 12.8),
             (12.4, 12.4)]
    for i, (cx, cy) in enumerate(rocks):
        balls(s, [(cx, cy, 1.7 + (i % 2) * 0.4, 1.5, 0)], ramp[:4], bias=-0.05)
    for (x, y) in ((3, 5), (8, 4), (6, 9), (10, 10)):
        s.put(x, y, W0)
    s.outline(fixed=C("#7a2f78"))
    return s


@sprite("black_tar", [DRAFT + "black_tar.png"], "new",
        note="Street product (heroin): sticky glossy black-brown tar lump on a square of foil.")
def black_tar():
    s = iso_sheet(lambda u, v: C("#cdcdcd") if (int(u * 1.3) + int(v * 0.7)) % 3 else C("#b5b5b2"),
                  L=7.2, cx=8.0, cy=5.0, k=2, thick=C("#868686"))
    tar = [C("#121212"), C("#2c1b09"), C("#3f3428"), C("#563f28"), C("#9e7143")]
    lump = Sprite()
    balls(lump, [(7.6, 8.0, 4.0, 3.0, 0), (10.0, 9.0, 2.4, 2.0, 0.2), (5.6, 9.4, 2.2, 1.8, 0)], tar)
    for (x, y) in lump.filled():
        s.put(x, y, lump.get(x, y))
    s.put(6, 6, W0); s.put(7, 6, C("#d2b492"))
    s.outline(fixed=C("#44413f"))
    return s


@sprite("two_cb_pills", [DRAFT + "two_cb_pills.png"], "new",
        note="Street product (2C-B): pink pressed tablets, as approved ('2C-B Pills (pink)'). "
             "Three tablets, centre score line.")
def two_cb_pills():
    s = Sprite()
    pink = (C("#ef8fb4"), C("#c95f8c"), C("#d46ac0"))
    for (cx, cy) in ((5, 5), (11, 8), (6, 12)):
        round_pill(s, cx, cy, pink[0], pink[1], pink[2], None, rx=3.5, ry=2.8, depth=1)
        s.put(int(cx) - 1, int(cy), pink[1]); s.put(int(cx), int(cy), pink[1]); s.put(int(cx) + 1, int(cy), pink[1])
    s.outline(fixed=C("#7a2f78"))
    return s


# ---- prescription (Dr. Fleur trades, pharmacy loot) -------------------------------
@sprite("oxycodone", [DRAFT + "oxycodone.png"], "new",
        note="Prescription: amber pharmacy vial with a white child-proof cap and a white "
             "label, the real look of dispensed oxycodone.")
def oxycodone():
    s = Sprite()
    leg = {"w": W1, "W": W0, "g": GR[5], "G": GR[3], "a": C("#ee9f01"), "b": C("#d89410"),
           "c": C("#c18714"), "d": C("#a47518"), "e": C("#aa4521"), "l": W1, "t": GR[3], "p": C("#3f7fd0")}
    s.grid([
        "................",
        "................",
        "....WwwwwwgG....",
        "....WwgwgwgG....",
        "....GGGGGGGG....",
        "....abbbbbcd....",
        "....awwwwwwe....",
        "....awpwtwwe....",
        "....awttttwe....",
        "....awtttwwe....",
        "....awwwwwwe....",
        "....abbbbcce....",
        "....abbbbcde....",
        "....abbbccde....",
        "................",
        "................",
    ], leg)
    s.outline(fixed=C("#672a11"))
    return s


@sprite("perc_30", [DRAFT + "perc_30.png"], "new",
        note="Prescription / counterfeit press: light-blue round 30 mg tablets, the real "
             "'M 30' look hinted by a dark imprint.")
def perc_30():
    s = Sprite()
    blue = (C("#a9c8ea"), C("#6797c7"), C("#5d8fde"))
    for (cx, cy) in ((6, 6), (10, 11)):
        round_pill(s, cx, cy, blue[0], blue[1], blue[2], None, rx=4.5, ry=3.5, depth=1)
        s.put(int(cx) - 1, int(cy), C("#3051bb")); s.put(int(cx), int(cy) - 1, C("#3051bb"))
        s.put(int(cx) + 1, int(cy), C("#3051bb"))
    s.outline(fixed=C("#3051bb"))
    return s


@sprite("valium", [DRAFT + "valium.png"], "new",
        note="Prescription (diazepam): round yellow 5 mg tablets with the real V-shaped cut-out.")
def valium():
    s = Sprite()
    yel = (C("#eee3ab"), C("#bfab1c"), C("#c3c838"))
    for (cx, cy) in ((6, 6), (10, 11)):
        round_pill(s, cx, cy, yel[0], yel[1], yel[2], None, rx=4.5, ry=3.5, depth=1)
        x, y = int(cx), int(cy)
        for (dx, dy) in ((-2, -1), (-1, 0), (0, 1), (1, 0), (2, -1)):
            s.put(x + dx, y + dy, None)          # the real V-shaped cut-out
    s.outline(fixed=C("#5c561d"))
    return s


@sprite("xanax", [DRAFT + "xanax.png"], "new",
        note="Prescription (alprazolam 2 mg): the white four-segment scored 'bar'.")
def xanax():
    s = Sprite()
    for x in range(2, 14):
        for y in range(6, 10):
            c = W1
            if y == 6 or x == 2:
                c = W0
            if y == 9 or x == 13:
                c = GR[4]
            if x in (5, 8, 11) and 6 < y < 9:
                c = GR[3]
            s.put(x, y, c)
    s.hline(3, 13, 10, GR[3])
    s.put(2, 6, None); s.put(13, 6, None); s.put(2, 9, None); s.put(13, 9, None)
    s.outline(fixed=C("#5a595a"))
    return s


@sprite("steroids", [DRAFT + "steroids.png"], "new",
        note="Prescription: injectable steroid vial (no PsychonautWiki page): glass vial, "
             "aluminium crimp cap, grey stopper, amber oil, white label.")
def steroids():
    s = Sprite()
    leg = {"m": GR[5], "M": W1, "n": GR[3], "k": GR[1], "l": GLASS["l"], "g": GLASS["b"], "s": GLASS["s"],
           "a": C("#ee9f01"), "b": C("#d89410"), "c": C("#c18714"), "w": W1, "t": GR[3], "r": C("#ca2e11")}
    s.grid([
        "................",
        "................",
        "......MmmMn.....",
        "......mmmmn.....",
        ".......kkk......",
        ".......lgs......",
        ".....lggggs.....",
        ".....lggggs.....",
        ".....wwwwww.....",
        ".....wrrrww.....",
        ".....wttwtw.....",
        ".....wwwwww.....",
        ".....laabcs.....",
        ".....lbbbcs.....",
        "................",
        "................",
    ], leg)
    s.outline(fixed=C("#5a595a"))
    return s


# ---- intermediates (approved chain steps) ----------------------------------------
@sprite("shade_oil", [DRAFT + "shade_oil.png"], "new",
        note="Heroin-chain intermediate: the OS corked flask holding a near-black brown oil.")
def shade_oil():
    return flask(SHADE, level=9)


def vial(liquid, cap=(K2, K3), level=7):
    s = Sprite()
    for y in range(2, 5):
        for x in range(6, 10):
            s.put(x, y, cap[1] if x == 6 or y == 2 else cap[0])
    for y in range(5, 14):
        for x in range(6, 10):
            if y >= level:
                c = liquid["l"] if x == 6 else liquid["d"] if x == 9 or y == 13 else liquid["m"]
            else:
                c = GLASS["l"] if x == 6 else GLASS["s"] if x == 9 else GLASS["b"]
            s.put(x, y, c)
    s.put(7, 6, W0); s.put(7, 8, W0)
    s.outline(fixed=GLASS["o"])
    for x in range(5, 11):
        if s.get(x, 1) == GLASS["o"]:
            s.put(x, 1, K1)
    return s


@sprite("angel_wash", [DRAFT + "angel_wash.png"], "new",
        note="PCP-chain intermediate: screw-cap glass vial with a yellowish solvent wash "
             "(real liquid PCP is yellow-tinted).")
def angel_wash():
    return vial(dict(l=C("#f7efd4"), m=C("#eee3ab"), d=C("#bfab1c")))


@sprite("bitter_ink", [DRAFT + "bitter_ink.png"], "new",
        note="25B-chain intermediate: squat square ink bottle with a black cap and blue-black "
             "ink.")
def bitter_ink():
    s = Sprite()
    leg = {"k": K2, "K": K3, "l": GLASS["l"], "g": GLASS["b"], "s": GLASS["s"], "a": C("#3051bb"),
           "b": C("#4e487f"), "c": C("#1d0036"), "W": W0, "w": W1, "t": GR[3]}
    s.grid([
        "................",
        "................",
        "................",
        "................",
        "......KkkK......",
        "......kkkk......",
        "......lggs......",
        "...lgggggggs....",
        "...laaaaaabc....",
        "...Wwwwwwwbc....",
        "...lwttwtwbc....",
        "...lwwwwwwbc....",
        "...labbbbbcc....",
        "...lbbbcccc.....",
        "................",
    ], leg)
    s.outline(fixed=C("#360066"))
    return s


@sprite("glassmelt_base", [DRAFT + "glassmelt_base.png"], "new",
        note="Meth-chain intermediate: Erlenmeyer flask of cloudy milky-blue base.")
def glassmelt_base():
    s = Sprite()
    for y in range(2, 14):
        if y < 7:
            x0, x1 = 6, 9
        else:
            half = 2 + (y - 7) * 0.75
            x0, x1 = round(7.5 - half), round(7.5 + half) - 1
        for x in range(x0, x1 + 1):
            if y >= 8:
                c = C("#efebea") if x == x0 else C("#a9c8ea") if x >= x1 - 1 else C("#c3d9de")
                if y == 8:
                    c = W0 if x < 8 else C("#efebea")
            else:
                c = GLASS["l"] if x == x0 else GLASS["s"] if x == x1 else GLASS["b"]
            s.put(x, y, c)
    s.hline(5, 10, 2, GLASS["l"])
    s.put(5, 10, W0); s.put(6, 9, W0)
    s.outline(fixed=GLASS["o"])
    return s


@sprite("shard_slurry", [DRAFT + "shard_slurry.png"], "new",
        note="Meth-chain intermediate: shallow glass crystallising dish with wet clear shards "
             "settling in liquid.")
def shard_slurry():
    s = Sprite()
    cx, cy = 8.0, 7.5
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - cx, y + 0.5 - cy
            outer = (px / 7.0) ** 2 + (py / 3.3) ** 2 <= 1
            inner = (px / 5.6) ** 2 + ((py - 0.3) / 2.3) ** 2 <= 1
            wall = abs(px) < 7.0 and 0 <= py <= 3.6 and ((px / 7.0) ** 2 + ((py - 3.6) / 3.3) ** 2 <= 1 or py < 0.1)
            if inner:
                s.put(x, y, C("#a9c8ea") if py < 0.8 else C("#6797c7"))
            elif outer:
                s.put(x, y, GLASS["l"] if px < 0 and py < 0.5 else GLASS["b"])
            elif wall:
                s.put(x, y, GLASS["s"] if px > -5.5 else GLASS["b"])
    for (x, y), c in (((5, 7), W0), ((6, 7), C("#efebea")), ((6, 8), C("#c3d9de")), ((9, 6), W0),
                      ((10, 7), C("#efebea")), ((10, 6), C("#c3d9de")), ((8, 8), W0), ((11, 8), C("#c3d9de")),
                      ((4, 8), C("#c3d9de"))):
        s.put(x, y, c)
    s.put(2, 6, W0)
    s.outline(fixed=GLASS["o"])
    return s


@sprite("void_paste", [DRAFT + "void_paste.png"], "new",
        note="Fentanyl-chain intermediate: small open glass jar of dark violet-black paste "
             "with a rift-purple sheen.")
def void_paste():
    s = Sprite()
    leg = {"l": GLASS["l"], "g": GLASS["b"], "s": GLASS["s"], "a": C("#6802c4"), "b": C("#360066"),
           "c": C("#1d0036"), "d": C("#b009fb"), "W": W0}
    s.grid([
        "................",
        "................",
        "................",
        "................",
        "....lggggggs....",
        "...lddaaaabbs...",
        "...labbbbbccs...",
        "...lWbbbbbccs...",
        "...labbbbbccs...",
        "...lbbbbbcccs...",
        "...labbbbcccs...",
        "...lbbbbcccss...",
        "....sssssss.....",
        "................",
    ], leg)
    s.outline(fixed=C("#27014a"))
    return s


@sprite("fizz_grit", [DRAFT + "fizz_grit.png"], "new",
        note="Flakka-chain intermediate: coarse sugary grit heap with pink-violet fizz specks.")
def fizz_grit():
    s = pile([C("#99618e"), C("#cdcdcd"), C("#efebea"), C("#f7efd4"), W0], width=13, height=6,
             grain=0.16, seed=11)
    for (x, y) in ((5, 10), (8, 9), (10, 11), (4, 12), (7, 12), (11, 10)):
        s.put(x, y, C("#d46ac0") if (x + y) % 2 else C("#b009fb"))
    return s


@sprite("rose_dust", [DRAFT + "rose_dust.png"], "new",
        note="2C-B-chain intermediate: rose-pink powder heap with one rose petal on top.")
def rose_dust():
    s = pile([C("#7a2f78"), C("#c95f8c"), C("#d46ac0"), C("#ef8fb4"), C("#f3c4ac")], width=13,
             height=7, grain=0.05, seed=4)
    for (x, y), c in (((7, 7), C("#df1264")), ((8, 7), C("#d0158d")), ((7, 8), C("#d0158d")),
                      ((6, 7), C("#df1264"))):
        s.put(x, y, c)
    return s


@sprite("pill_binder", [DRAFT + "pill_binder.png"], "new",
        note="Street-press material: pale lilac-grey pressed binder brick with powder on its "
             "faces.")
def pill_binder():
    s = Sprite()
    leg = {"T": C("#dfcfc7"), "L": C("#c6c6ce"), "R": C("#99618e"), "W": W0}
    s.grid([
        "................",
        "................",
        "................",
        "......TTTT......",
        "...TTTTTTTTTT...",
        ".LTTTTTTTTTTTTR.",
        ".LLLTTTTTTTTRRR.",
        ".LLLLLTTTTRRRRR.",
        ".LLLLLLLRRRRRRR.",
        ".LLLLLLLRRRRRRR.",
        ".LLLLLLLRRRRRRR.",
        "..LLLLLLRRRRRR..",
        "....LLLLRRRR....",
        "......LLRR......",
        "................",
    ], leg)
    for (x, y) in ((5, 4), (9, 5), (3, 9), (5, 11), (12, 8), (7, 4)):
        s.put(x, y, W0)
    s.outline(fixed=C("#4e487f"))
    return s
