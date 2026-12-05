"""Plan 3 Task 10 textures: restored crops and items.

Originals are copied from the 1.12.2 branch where they exist (rye, rye seed, Psilocybe cubensis
item and block, the grown rye crop). New drawings, in the batch-2 kit and block palette:
tomato seedlings (stages 0-4, which borrowed jimsonweed until now), young rye (stages 0-6), the
wild kava plant and the kava root item.

    PY=/Volumes/SillyM.2/Projects/.venvs/orangesunshine-art/bin/python
    $PY -I art/tools/task10.py                      # writes the textures
    $PY -I art/tools/task10.py --preview /tmp/t10.png
"""
from __future__ import annotations

import io
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from oslib import Palette, Sprite, git_blob, upscale  # noqa: E402
from blocks import H, leaf, stamp, solanaceae  # noqa: E402
from sprites import C  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "common/src/main/resources/assets/orangesunshine/textures"
OLD = "origin/1.12.2"
OLD_TEX = "src/main/resources/assets/orangesunshine/textures/"

# 1.12.2 originals: target -> source
ORIGINALS = {
    "item/rye.png": "items/rye.png",
    "item/rye_seed.png": "items/rye_seed.png",
    "item/mushroom_cubensis.png": "items/mushroom_cubensis.png",
    "block/mushroom_cubensis.png": "blocks/mushroom_crop.png",
    "block/rye_crop_stage7.png": "blocks/rye_crop.png",
}

# ----------------------------------------------------------------------------------------------
# tomatoes, stages 0-4 (own seedlings; tomato leaf greens, pinnate leaflets, hairy stem)
# ----------------------------------------------------------------------------------------------
TOM_LEAF = H("#1b3624", "#3d7d30", "#60873b")
TOM_BACK = H("#0c2715", "#304f12", "#467230")
TOM_HAIR = C("#8aaf36")


def tomatoes_young(stage):
    s = Sprite()
    solanaceae(s, stage, ramp=TOM_LEAF, back=TOM_BACK)
    # Tomato leaves are pinnate: small leaflets along each leaf, and a fuzzy light stem.
    h = (3, 5, 8, 10, 12)[stage]
    top = 15 - h
    for y in range(top + 2, 15, 3):
        s.put(6, y, TOM_HAIR)
    if stage >= 2:
        for (x, y, a) in ((3.0, 11.0, -100), (12.0, 10.0, 100), (4.0, 7.5, -110)):
            if y > top + 1:
                leaf(s, x, y, a, 1.6, 0.8, TOM_LEAF if a < 0 else TOM_BACK, shape="ovate")
    if stage == 4:
        stamp(s, 6, top, [".y.", "y.y"], {"y": C("#ffd906")})
    return s


# ----------------------------------------------------------------------------------------------
# rye, stages 0-6 (grass blades that tiller and shoot; stage 6 has green ears). Stage 7 is 1.12.2.
# ----------------------------------------------------------------------------------------------
RYE = H("#304f12", "#467230", "#74a54b")
RYE_EAR = H("#467230", "#8aaf36", "#c5c36b")


def rye_young(stage):
    s = Sprite()
    h = (3, 5, 7, 9, 11, 13, 14)[stage]
    top = 16 - h
    stems = (4, 7, 9, 12) if stage >= 2 else (6, 9)
    for i, x in enumerate(stems):
        lean = (-1, 0, 1, 1)[i % 4]
        ht = top + (i % 2)
        s.line(x, 15, x + lean, ht, RYE[1] if i % 2 else RYE[2])
        if stage >= 1:
            leaf(s, x + 0.5, 15 - h * 0.4, -60 if i % 2 == 0 else 60, 2.0 + 0.3 * stage, 0.6, RYE,
                 shape="lance", droop=0.3)
        if stage == 6:
            stamp(s, x + lean - 1, ht - 1, [".e.", "eEe", "eEe", ".e."],
                  {"e": RYE_EAR[1], "E": RYE_EAR[2]})
    return s


# ----------------------------------------------------------------------------------------------
# kava (Piper methysticum): jointed green canes, broad heart-shaped leaves
# ----------------------------------------------------------------------------------------------
KAVA = H("#0c2715", "#3d7d30", "#60873b")
KAVA_B = H("#0c2715", "#304f12", "#467230")
CANE = H("#304f12", "#5d8152")
NODE = C("#1b3624")


def kava_plant():
    s = Sprite()
    for (x0, x1, top) in ((5, 3, 3), (8, 8, 1), (10, 12, 4)):
        s.line(x0, 15, x1, top, CANE[1])
        for y in range(top + 3, 15, 4):
            t = (15 - y) / max(1, 15 - top)
            s.put(round(x0 + (x1 - x0) * t), y, NODE)
    for (x, y, a, side) in ((3, 4, -40, 0), (8, 2, 10, 1), (12, 5, 45, 1), (4, 9, -70, 0),
                            (11, 10, 70, 1), (7, 7, -15, 0)):
        leaf(s, x, y, a, 3.4, 2.6, KAVA if side == 0 else KAVA_B, shape="heart", droop=0.2)
    return s


# ----------------------------------------------------------------------------------------------
# kava root item: a knobbly pale brown rhizome chunk with root hairs
# ----------------------------------------------------------------------------------------------
ROOT_C = {"o": C("#44413f"), "d": C("#7e5e3f"), "m": C("#a1917a"), "l": C("#d5c5b1"), "h": C("#c18714")}


def kava_root():
    s = Sprite()
    stamp(s, 1, 3, [
        "......oo.....",
        ".....olmo....",
        "..oooolmmoo..",
        ".ollmmmmdmmo.",
        "olllmmdmmmmdo",
        "ollmmmmmmdmdo",
        "olmmdmmmmmddo",
        ".ommmmmddmddo",
        "..odmmdddddo.",
        "...oddddooo..",
        "....ooo......",
    ], ROOT_C)
    for (x, y) in ((3, 14), (6, 14), (10, 13), (13, 11), (14, 9)):
        s.put(x, y, ROOT_C["h"])
    return s


DRAWN = {
    **{f"block/tomatoes_stage{i}.png": (lambda i=i: tomatoes_young(i)) for i in range(5)},
    **{f"block/rye_crop_stage{i}.png": (lambda i=i: rye_young(i)) for i in range(7)},
    "block/kava_plant.png": kava_plant,
    "item/kava_root.png": kava_root,
}


def render():
    pal = Palette(block=True)
    out = {}
    for target, fn in DRAWN.items():
        img = pal.lock(fn().image())
        assert img.size == (16, 16) and pal.off_palette(img) == 0, target
        out[target] = img
    for target, source in ORIGINALS.items():
        blob = git_blob(OLD, OLD_TEX + source)
        if blob is None:
            raise SystemExit(f"missing {OLD}:{OLD_TEX}{source}")
        img = Image.open(io.BytesIO(blob)).convert("RGBA")
        # Binary alpha (art rule): the originals have a few soft edge pixels.
        alpha = img.getchannel("A").point(lambda a: 255 if a >= 128 else 0)
        img.putalpha(alpha)
        out[target] = img
    for target, img in out.items():
        alphas = {a for a, n in enumerate(img.getchannel("A").histogram()) if n}
        assert alphas <= {0, 255}, f"{target}: alpha {sorted(alphas)}"
    return out


def main(argv):
    out = render()
    if len(argv) >= 2 and argv[0] == "--preview":
        sheet = Image.new("RGBA", (len(out) * 16 * 8, 16 * 8), (96, 96, 96, 255))
        for i, img in enumerate(out.values()):
            sheet.alpha_composite(upscale(img, 8), (i * 128, 0))
        sheet.save(argv[1])
        print("\n".join(out))
        return
    for target, img in out.items():
        path = TEX / target
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
        print(path.relative_to(ROOT))


if __name__ == "__main__":
    main(sys.argv[1:])
