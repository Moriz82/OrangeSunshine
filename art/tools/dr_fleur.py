"""Dr. Fleur: texture, Blockbench model and preview renders.

Writes
  art/models/dr_fleur.png          64x64 texture (palette-locked)
  art/models/dr_fleur.bbmodel      Blockbench "Modded Entity" model, texture embedded
  art/models/dr_fleur_preview.png  orthographic front / side / 3/4 / back renders + texture

Model space = Blockbench space: 1 unit = 1 texture pixel, Y up, feet at y=0,
the face looks north (-Z), the character's right side is +X (the Java
exporter mirrors X). Villager scale: body 8x12x6 at y 12..24, head pivot
(0, 24, 0), legs 4x12x4.

Only groups (bones) carry rotation. Cubes are never rotated, so the model
maps 1:1 onto vanilla ModelPart trees.

Code hooks for Plan 3 (eye tracking, blink):
  bone `eye` holds `iris` (4x4 plane). Move it +-1 px in x/y to look around.
  cube `eyelid` (hidden) covers the eye with the closed-lid texture; show it
  to blink. The full closed-eye disc face is also reserved at `blink_frame`
  in the texture (same size as the disc front), for a UV-swap blink instead.

Run: python -I art/tools/dr_fleur.py
"""
from __future__ import annotations

import base64
import json
import math
import sys
import uuid
from io import BytesIO
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
from oslib import ART, Palette, font, hex2rgb  # noqa: E402

OUT = ART / "models"
TEX_W, TEX_H = 64, 64


def C(h):
    return hex2rgb(h) + (255,)


# ------------------------------------------------------------------ colours
P = dict(
    pet=C("#ffd906"), pet_m=C("#ee9f01"), pet_d=C("#d89410"), pet_b=C("#c18714"), pet_bd=C("#a47518"),
    disc=C("#2c1b09"), disc2=C("#402810"), flor=C("#563f28"), flor2=C("#684e21"), rim=C("#857531"),
    rec=C("#304f12"), rec_l=C("#467230"), rec_d=C("#19350b"),
    scl=C("#efebea"), scl_s=C("#c6c6ce"), iris=C("#805c36"), iris_l=C("#b98a5a"), iris_d=C("#563f28"),
    pup=C("#000000"), glint=C("#ffffff"), lid=C("#121212"),
    coat=C("#efebea"), coat_l=C("#ffffff"), coat_s=C("#c6c6ce"), coat_d=C("#9a9aa8"),
    shirt=C("#a9c8ea"), shirt_s=C("#6797c7"), tie=C("#3f7fd0"), tie_d=C("#3051bb"),
    steth=C("#2c2c2c"), steel=C("#cdcdcd"), steel_d=C("#868686"), btn=C("#9a9aa8"),
    skin=C("#d2b492"), skin_l=C("#f3c4ac"), skin_d=C("#b4905a"), skin_k=C("#926248"),
    trou=C("#44413f"), trou_d=C("#2c2c2c"), shoe=C("#121212"), shoe_l=C("#3f3428"),
    clip=C("#3f7fd0"), clip_d=C("#3051bb"), clip_l=C("#5d8fde"), paper=C("#ffffff"), ink=C("#868686"),
    stem=C("#467230"), stem_d=C("#304f12"),
)


# ------------------------------------------------------------------ painters
# A painter gets (img, x, y, w, h) for one face region and paints it.
def solid(c, edge=None):
    def f(img, x, y, w, h):
        for j in range(h):
            for i in range(w):
                img.putpixel((x + i, y + j), c)
        if edge:
            for i in range(w):
                img.putpixel((x + i, y + h - 1), edge)
    return f


def grid(rows, legend):
    def f(img, x, y, w, h):
        for j, row in enumerate(rows[:h]):
            for i, ch in enumerate(row[:w]):
                if ch != ".":
                    img.putpixel((x + i, y + j), legend[ch])
    return f


def disc_front(closed=False):
    """Seed disc with one big human eye. Column 0 = character's right (+X)."""
    def f(img, x, y, w, h):
        for j in range(h):
            for i in range(w):
                r = math.hypot(i + 0.5 - 5, j + 0.5 - 5)
                if r > 5.0:
                    c = P["pet_d"]                      # corner = petal bases
                elif r > 4.3:
                    c = P["rim"] if (i + j) % 2 else P["flor2"]
                else:
                    c = P["flor"] if (i * 3 + j * 5) % 7 == 0 else P["disc"] if (i + j) % 3 else P["disc2"]
                img.putpixel((x + i, y + j), c)
        if closed:
            rows = ["..........", "..........", "..........", "..........", "..........",
                    "..LLLLLL..", "...L..L...", "..........", "..........", ".........."]
            for j, row in enumerate(rows):
                for i, ch in enumerate(row):
                    if ch == "L":
                        img.putpixel((x + i, y + j), P["lid"])
            return
        eye = ["..........",
               "..........",
               "..LLLLLL..",
               "..SssssS..",
               ".SssssssS.",
               ".SssssssS.",
               "..SssssS..",
               "...dddd...",
               "..........",
               ".........."]
        # sclera rows 3..6, upper lid line row 2, lower lid shade row 7
        leg = {"L": P["lid"], "S": P["scl_s"], "s": P["scl"], "d": P["flor2"]}
        for j, row in enumerate(eye):
            for i, ch in enumerate(row[:10]):
                if ch in leg:
                    img.putpixel((x + i, y + j), leg[ch])
    return f


def iris(img, x, y, w, h):
    rows = [".dd.", "dlid", "dpPd", ".dd."]
    leg = {"d": P["iris_d"], "l": P["iris_l"], "i": P["iris"], "p": P["pup"], "P": P["pup"]}
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x + i, y + j), leg[ch])
    img.putpixel((x + 1, y + 1), P["glint"])
    img.putpixel((x + 2, y + 1), P["iris"])
    img.putpixel((x + 1, y + 2), P["pup"])
    img.putpixel((x + 2, y + 2), P["pup"])


def eyelid(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            img.putpixel((x + i, y + j), P["disc"] if j < 2 else P["disc2"])
    for i in range(1, w - 1):
        img.putpixel((x + i, y + 2), P["lid"])
    img.putpixel((x + 2, y + 3), P["lid"]); img.putpixel((x + 5, y + 3), P["lid"])


def petal(front=True):
    def f(img, x, y, w, h):
        mid, side, base = (P["pet"], P["pet_m"], P["pet_d"]) if front else (P["pet_m"], P["pet_d"], P["pet_b"])
        rows = [".M.", "MMS", "MMS", "MMS", "SMS", "BBB"]
        leg = {"M": mid, "S": side, "B": base}
        for j, row in enumerate(rows[:h]):
            for i, ch in enumerate(row[:w]):
                if ch != ".":
                    img.putpixel((x + i, y + j), leg[ch])
        if front:
            img.putpixel((x + 1, y + 1), C("#f7efd4"))
    return f


def receptacle(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            c = P["rec"] if (i + j) % 3 else P["rec_l"]
            if (i * 5 + j * 3) % 7 == 0:
                c = P["rec_d"]
            img.putpixel((x + i, y + j), c)


def coat_front(img, x, y, w, h):
    rows = [            # col 0 = character's right; k stethoscope, b shirt, t/T tie, S lapel
        "ckbtTbkc",
        "ckSbTbkc",
        "ckcSTSkc",
        "ckccTckc",
        "ckccdckc",
        "ckccdckc",
        "cccBdckc",
        "cSSSdckc",
        "cccBdckc",
        "ccccdccc",
        "cccBdccc",
        "ccccdccc",
    ]
    leg = {"c": P["coat"], "S": P["coat_s"], "b": P["shirt"], "t": P["tie"], "T": P["tie_d"],
           "k": P["steth"], "d": P["coat_s"], "B": P["btn"], "p": P["coat_d"], "s": P["steel"]}
    grid(rows, leg)(img, x, y, w, h)


def coat_back(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            c = P["coat"]
            if i == w // 2:
                c = P["coat_s"]
            if j == 0:
                c = P["steth"] if 1 <= i <= w - 2 else P["coat_s"]
            img.putpixel((x + i, y + j), c)


def coat_side(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            img.putpixel((x + i, y + j), P["coat_s"] if i == w - 1 or j == h - 1 else P["coat"])
    img.putpixel((x, y), P["steth"])


def skirt_front(img, x, y, w, h):
    rows = ["ccccdccc", "cSScdcSS", "ccccdBcc", "ccccdccc", "ccccdccc", "ccccdccc", "SSSSSSSS"]
    grid(rows, {"c": P["coat"], "d": P["coat_s"], "p": P["coat_d"], "B": P["btn"], "S": P["coat_s"]})(img, x, y, w, h)


def skirt_back(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            c = P["coat_s"] if (i == w // 2 and j >= 2) or j == h - 1 else P["coat"]
            img.putpixel((x + i, y + j), c)


def leg_face(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            c = P["trou"] if j < h - 2 else (P["shoe_l"] if j == h - 2 and i == 0 else P["shoe"])
            if j < h - 2 and i == w - 1:
                c = P["trou_d"]
            img.putpixel((x + i, y + j), c)


def sleeve(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            c = P["coat"] if i < w - 1 else P["coat_s"]
            img.putpixel((x + i, y + j), c)


def cuff(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            edge = i in (0, w - 1) or j in (0, h - 1)
            img.putpixel((x + i, y + j), P["coat_s"] if edge else P["skin_d"])


def fist(knuckles=False):
    def f(img, x, y, w, h):
        for j in range(h):
            for i in range(w):
                img.putpixel((x + i, y + j), P["skin_l"] if j == 0 else P["skin"])
        if knuckles:
            for i in range(w):
                img.putpixel((x + i, y + h // 2), P["skin_k"] if i % 1 == 0 else P["skin"])
    return f


def clipboard_front(img, x, y, w, h):
    for j in range(h):
        for i in range(w):
            edge = i in (0, w - 1) or j in (0, h - 1)
            c = P["clip"] if edge else P["paper"]
            if not edge and j >= 2 and j % 2 == 0 and i < w - 2:
                c = P["ink"]
            img.putpixel((x + i, y + j), c)
    img.putpixel((x, y), P["clip_l"])


# ------------------------------------------------------------------ model description
def U(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "orangesunshine/dr_fleur/" + name))


class Cube:
    def __init__(self, name, frm, to, paint, inflate=0.0, visible=True, share=None, skip=()):
        self.name, self.frm, self.to, self.paint = name, list(frm), list(to), paint
        self.inflate, self.visible, self.share, self.skip = inflate, visible, share, set(skip)


class Bone:
    def __init__(self, name, origin, rotation=(0, 0, 0), children=()):
        self.name, self.origin, self.rotation, self.children = name, list(origin), list(rotation), list(children)


def face_sizes(c):
    dx, dy, dz = (c.to[i] - c.frm[i] for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}


def build_model():
    pet_f, pet_b = petal(True), petal(False)
    s = lambda c: solid(c)   # noqa: E731
    head_c = (0, 30.0)
    petals_front = []
    petals_back = []
    for i in range(12):
        petals_front.append(Bone(f"petal_f{i}", [0, head_c[1], -2.75], [-16, 0, 30 * i], [
            Cube(f"petal_f{i}_c", [-1.5, head_c[1] + 4, -2.75], [1.5, head_c[1] + 10, -2.75],
                 {"north": pet_f, "south": pet_b}, share=None if i == 0 else "petal_f0_c",
                 skip=("east", "west", "up", "down"))]))
        petals_back.append(Bone(f"petal_b{i}", [0, head_c[1], -1.75], [-8, 0, 15 + 30 * i], [
            Cube(f"petal_b{i}_c", [-1.5, head_c[1] + 4.5, -1.75], [1.5, head_c[1] + 10.5, -1.75],
                 {"north": pet_b, "south": pet_b}, share=None if i == 0 else "petal_b0_c",
                 skip=("east", "west", "up", "down"))]))

    disc_side = solid(P["flor2"])
    head = Bone("head", [0, 24, 0], children=[
        Cube("stem", [-1, 22, -1], [1, 27, 1], {f: solid(P["stem"]) for f in ("north", "south", "east", "west")},
             skip=("up", "down")),
        Cube("receptacle", [-3.5, 26.5, -1], [3.5, 33.5, 1.5],
             {"north": receptacle, "south": receptacle, "east": receptacle, "west": receptacle,
              "up": receptacle, "down": receptacle}),
        Cube("disc", [-5, 25, -4], [5, 35, -1],
             {"north": disc_front(False), "south": solid(P["rec"]), "east": disc_side, "west": disc_side,
              "up": disc_side, "down": disc_side}),
        Bone("eye", [0, 30.0, -4], children=[
            Cube("iris", [-2, 28, -4.05], [2, 32, -4.05], {"north": iris}, skip=("south", "east", "west", "up", "down")),
            Cube("eyelid", [-4, 28, -4.1], [4, 32, -4.1], {"north": eyelid}, visible=False,
                 skip=("south", "east", "west", "up", "down")),
        ]),
        Bone("petals_front", [0, head_c[1], -2.75], children=petals_front),
        Bone("petals_back", [0, head_c[1], -1.75], children=petals_back),
    ])
    body = Bone("body", [0, 24, 0], children=[
        Cube("torso", [-4, 12, -3], [4, 24, 3],
             {"north": coat_front, "south": coat_back, "east": coat_side, "west": coat_side,
              "up": s(P["coat"]), "down": s(P["coat_s"])}),
        Cube("coat_skirt", [-4, 6, -3], [4, 12, 3],
             {"north": skirt_front, "south": skirt_back, "east": coat_side, "west": coat_side,
              "down": s(P["trou_d"])}, inflate=0.5, skip=("up",)),
        Cube("stethoscope", [-3, 14.5, -3.5], [-1.5, 16, -3],
             {f: s(P["steel"]) for f in ("north", "south", "east", "west", "up", "down")}),
    ])
    sleeve_faces = {"north": sleeve, "south": sleeve, "east": sleeve, "west": sleeve,
                    "up": s(P["coat"]), "down": cuff}
    fist_faces = lambda k: {f: fist(k and f == "north") for f in ("north", "south", "east", "west", "up", "down")}  # noqa: E731
    right_arm = Bone("right_arm", [6, 22, 0], [10, 0, 12], [
        Cube("right_upper", [4, 15, -2], [8, 24, 2], sleeve_faces),
        Bone("right_forearm", [6, 16, 0], [116, -24, 0], [
            Cube("right_lower", [4, 10, -2], [8, 16, 2], sleeve_faces, share="left_lower"),
            Cube("right_hand", [4.25, 6.5, -1.75], [7.75, 10, 1.75], fist_faces(True)),
            Bone("right_thumb", [6, 8.5, -1.75], [-126, 0, 0], [
                Cube("thumb", [5, 8.0, -2.75], [7, 12.0, -0.75],
                     {f: solid(P["skin_l"]) for f in ("north", "south", "east", "west", "up")}, skip=("down",)),
            ]),
        ]),
    ])
    left_arm = Bone("left_arm", [-6, 22, 0], [8, 0, 0], [
        Cube("left_upper", [-8, 15, -2], [-4, 24, 2], sleeve_faces, share="right_upper"),
        Bone("left_forearm", [-6, 16, 0], [88, -6, 0], [
            Cube("left_lower", [-8, 10, -2], [-4, 16, 2], sleeve_faces),
            Cube("left_hand", [-7.75, 6.5, -1.75], [-4.25, 10, 1.75], fist_faces(False), share="right_hand"),
            Bone("clipboard", [-6, 8.5, 0], [-25, 0, 0], [
                Cube("board", [-9, 6.5, -2.25], [-2, 16.5, -1.75],
                     {"north": clipboard_front, "south": s(P["clip_d"]), "east": s(P["clip_d"]),
                      "west": s(P["clip_d"]), "up": s(P["clip"]), "down": s(P["clip_d"])}),
                Cube("clip", [-6.5, 15.5, -2.75], [-4.5, 17, -1.75],
                     {f: s(P["steel"]) for f in ("north", "south", "east", "west", "up", "down")}),
            ]),
        ]),
    ])
    right_leg = Bone("right_leg", [2, 12, 0], children=[
        Cube("right_leg_c", [0, 0, -2], [4, 12, 2],
             {"north": leg_face, "south": leg_face, "east": leg_face, "west": leg_face,
              "up": s(P["trou"]), "down": s(P["shoe"])})])
    left_leg = Bone("left_leg", [-2, 12, 0], children=[
        Cube("left_leg_c", [-4, 0, -2], [0, 12, 2], {}, share="right_leg_c")])
    return [head, body, right_arm, left_arm, right_leg, left_leg]


# ------------------------------------------------------------------ texture packing
def walk(nodes, parents=()):
    for n in nodes:
        if isinstance(n, Bone):
            yield from walk(n.children, parents + (n,))
        else:
            yield n, parents


def pack_and_paint(roots):
    img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    uv: dict[str, dict] = {}
    shelf_x, shelf_y, shelf_h = 0, 0, 0
    reserved = {}

    def alloc(w, h):
        nonlocal shelf_x, shelf_y, shelf_h
        if shelf_x + w > TEX_W:
            shelf_x, shelf_y, shelf_h = 0, shelf_y + shelf_h, 0
        if shelf_y + h > TEX_H:
            raise RuntimeError("texture full")
        r = (shelf_x, shelf_y)
        shelf_x += w
        shelf_h = max(shelf_h, h)
        return r

    cubes = sorted(((c, p) for c, p in walk(roots) if not c.share),
                   key=lambda t: -max(math.ceil(v) for v in face_sizes(t[0])["north"]))
    order = ["north", "south", "east", "west", "up", "down"]
    for c, _ in cubes:
        sizes = face_sizes(c)
        uv[c.name] = {}
        for f in order:
            if f in c.skip:
                continue
            w, h = sizes[f]
            pw, ph = max(1, math.ceil(w)), max(1, math.ceil(h))
            x, y = alloc(pw, ph)
            uv[c.name][f] = [x, y, x + (w if w > 0 else 1), y + (h if h > 0 else 1)]
            painter = c.paint.get(f)
            if painter:
                painter(img, x, y, pw, ph)
    # reserved: closed-eye disc front for a UV-swap blink
    x, y = alloc(10, 10)
    disc_front(True)(img, x, y, 10, 10)
    reserved["blink_frame"] = [x, y, x + 10, y + 10]
    for c, _ in walk(roots):
        if c.share:
            uv[c.name] = uv[c.share]
    return img, uv, reserved


# ------------------------------------------------------------------ bbmodel
def to_bbmodel(roots, uv, tex_png: bytes):
    elements, outliner = [], []

    def cube_json(c):
        faces = {}
        for f in ("north", "east", "south", "west", "up", "down"):
            if f in c.skip:
                faces[f] = {"uv": [0, 0, 0, 0], "texture": None}
            else:
                faces[f] = {"uv": uv[c.name][f], "texture": 0}
        return {"name": c.name, "box_uv": False, "rescale": False, "locked": False,
                "render_order": "default", "allow_mirror_modeling": True,
                "from": c.frm, "to": c.to, "autouv": 0, "color": 0, "inflate": c.inflate,
                "origin": [0, 0, 0], "visibility": c.visible, "faces": faces, "type": "cube",
                "uuid": U(c.name)}

    def node(n):
        if isinstance(n, Cube):
            elements.append(cube_json(n))
            return U(n.name)
        return {"name": n.name, "origin": n.origin, "rotation": n.rotation, "color": 0,
                "uuid": U("bone/" + n.name), "export": True, "mirror_uv": False, "isOpen": False,
                "locked": False, "visibility": True, "autouv": 0,
                "children": [node(ch) for ch in n.children]}

    outliner = [node(r) for r in roots]
    return {
        "meta": {"format_version": "4.5", "model_format": "modded_entity", "box_uv": False},
        "name": "dr_fleur",
        "model_identifier": "dr_fleur",
        "modded_entity_version": "1.17",
        "modded_entity_flip_y": True,
        "visible_box": [2, 4, 1.5],
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "timeline_setups": [],
        "unhandled_root_fields": {},
        "resolution": {"width": TEX_W, "height": TEX_H},
        "elements": elements,
        "outliner": outliner,
        "textures": [{
            "path": "", "name": "dr_fleur.png", "folder": "", "namespace": "", "id": "0",
            "group": "", "width": TEX_W, "height": TEX_H, "uv_width": TEX_W, "uv_height": TEX_H,
            "particle": False, "use_as_default": True, "layers_enabled": False, "sync_to_project": "",
            "render_mode": "default", "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop",
            "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True,
            "saved": True, "uuid": U("texture"), "relative_path": "dr_fleur.png",
            "source": "data:image/png;base64," + base64.b64encode(tex_png).decode()}],
        "animations": [],
    }


# ------------------------------------------------------------------ renderer (reads the .bbmodel)
def rot_matrix(r):
    ax, ay, az = (math.radians(v) for v in r)
    rx = np.array([[1, 0, 0], [0, math.cos(ax), -math.sin(ax)], [0, math.sin(ax), math.cos(ax)]])
    ry = np.array([[math.cos(ay), 0, math.sin(ay)], [0, 1, 0], [-math.sin(ay), 0, math.cos(ay)]])
    rz = np.array([[math.cos(az), -math.sin(az), 0], [math.sin(az), math.cos(az), 0], [0, 0, 1]])
    return rz @ ry @ rx          # THREE.js Euler order 'ZYX', as Blockbench uses


def faces_world(model):
    els = {e["uuid"]: e for e in model["elements"]}
    out = []

    def visit(n, chain):
        if isinstance(n, str):
            e = els[n]
            if not e.get("visibility", True):
                return
            infl = e.get("inflate", 0)
            x0, y0, z0 = (v - infl for v in e["from"])
            x1, y1, z1 = (v + infl for v in e["to"])
            quads = {
                "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            }
            normals = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0),
                       "up": (0, 1, 0), "down": (0, -1, 0)}
            for f, q in quads.items():
                fd = e["faces"].get(f)
                if not fd or fd.get("texture") is None:
                    continue
                pts = np.array(q, dtype=float)
                nrm = np.array(normals[f], dtype=float)
                for (o, R) in chain:              # innermost first
                    pts = (pts - o) @ R.T + o
                    nrm = R @ nrm
                u1, v1, u2, v2 = fd["uv"]
                uvs = np.array([(u1, v1), (u2, v1), (u2, v2), (u1, v2)], dtype=float)
                out.append((pts, uvs, nrm, e["name"]))
            return
        R = rot_matrix(n.get("rotation", [0, 0, 0]))
        o = np.array(n["origin"], dtype=float)
        for ch in n["children"]:
            visit(ch, [(o, R)] + chain)

    for n in model["outliner"]:
        visit(n, [])
    return out


def render(model, tex: Image.Image, fwd, k=8, size=(330, 400), ground=12):
    tex_a = np.array(tex.convert("RGBA"))
    th, tw = tex_a.shape[:2]
    f = np.array(fwd, dtype=float)
    f /= np.linalg.norm(f)
    up = np.array([0.0, 1.0, 0.0])
    up = up - f * (up @ f)
    up /= np.linalg.norm(up)
    right = np.cross(f, up)
    W, H = size
    img = np.zeros((H, W, 4), dtype=np.uint8)
    zbuf = np.full((H, W), np.inf)
    light = np.array([-0.45, 0.8, -0.4])
    light /= np.linalg.norm(light)
    cx, cy = W / 2, H - ground - 2
    for pts, uvs, nrm, name in faces_world(model):
        if nrm @ f >= 0:
            continue                                     # back face
        sx = cx + (pts @ right) * k
        sy = cy - (pts @ up) * k
        dz = pts @ f
        shade = 0.8 + 0.2 * max(0.0, float(nrm @ light))
        for tri in ((0, 1, 2), (0, 2, 3)):
            X, Y, Z, T = sx[list(tri)], sy[list(tri)], dz[list(tri)], uvs[list(tri)]
            den = (Y[1] - Y[2]) * (X[0] - X[2]) + (X[2] - X[1]) * (Y[0] - Y[2])
            if abs(den) < 1e-9:
                continue
            xa, xb = int(max(0, math.floor(X.min()))), int(min(W - 1, math.ceil(X.max())))
            ya, yb = int(max(0, math.floor(Y.min()))), int(min(H - 1, math.ceil(Y.max())))
            if xa > xb or ya > yb:
                continue
            gx, gy = np.meshgrid(np.arange(xa, xb + 1) + 0.5, np.arange(ya, yb + 1) + 0.5)
            l0 = ((Y[1] - Y[2]) * (gx - X[2]) + (X[2] - X[1]) * (gy - Y[2])) / den
            l1 = ((Y[2] - Y[0]) * (gx - X[2]) + (X[0] - X[2]) * (gy - Y[2])) / den
            l2 = 1 - l0 - l1
            m = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
            if not m.any():
                continue
            z = l0 * Z[0] + l1 * Z[1] + l2 * Z[2]
            u = l0 * T[0, 0] + l1 * T[1, 0] + l2 * T[2, 0]
            v = l0 * T[0, 1] + l1 * T[1, 1] + l2 * T[2, 1]
            # sample texel centres: nudge inside the face rectangle
            umin, umax = T[:, 0].min(), T[:, 0].max()
            vmin, vmax = T[:, 1].min(), T[:, 1].max()
            ui = np.clip(np.floor(np.clip(u, umin + 1e-4, umax - 1e-4)).astype(int), 0, tw - 1)
            vi = np.clip(np.floor(np.clip(v, vmin + 1e-4, vmax - 1e-4)).astype(int), 0, th - 1)
            texel = tex_a[vi, ui]
            sub = zbuf[ya:yb + 1, xa:xb + 1]
            m &= texel[..., 3] >= 128
            m &= z < sub - 1e-6
            if not m.any():
                continue
            col = texel[..., :3].astype(float) * shade
            region = img[ya:yb + 1, xa:xb + 1]
            region[m, :3] = np.clip(col[m], 0, 255).astype(np.uint8)
            region[m, 3] = 255
            sub[m] = z[m]
    return Image.fromarray(img, "RGBA")


def preview(model, tex, path):
    views = [("front", (0, -0.12, 1)), ("side (right)", (-1, -0.12, 0)),
             ("3/4", (-0.62, -0.3, 0.73)), ("back", (0, -0.12, -1))]
    panels = [(label, render(model, tex, v)) for label, v in views]
    tex_big = tex.resize((TEX_W * 5, TEX_H * 5), Image.NEAREST)
    W = sum(p.width for _, p in panels) + tex_big.width + 16 * 6
    H = max(p.height for _, p in panels) + 60
    sheet = Image.new("RGBA", (W, H), (217, 207, 192, 255))
    d = ImageDraw.Draw(sheet)
    d.text((16, 8), "Dr. Fleur (art/models/dr_fleur.bbmodel) - own orthographic renders, 8 px per model unit",
           fill=(30, 25, 20), font=font(14))
    x = 16
    for label, p in panels:
        d.rectangle([x, 34, x + p.width - 1, 34 + p.height - 1], fill=(206, 196, 180, 255))
        d.line([x, 34 + p.height - 14, x + p.width - 1, 34 + p.height - 14], fill=(160, 150, 135), width=1)
        sheet.alpha_composite(p, (x, 34))
        d.text((x + 4, 38), label, fill=(30, 25, 20), font=font(13))
        x += p.width + 16
    checker = Image.new("RGBA", tex_big.size, (190, 182, 170, 255))
    for yy in range(0, tex_big.height, 10):
        for xx in range(0, tex_big.width, 10):
            if (xx // 10 + yy // 10) % 2:
                checker.paste((170, 162, 150, 255), (xx, yy, xx + 10, yy + 10))
    checker.alpha_composite(tex_big)
    sheet.alpha_composite(checker, (x, 34))
    d.text((x + 4, 34 + tex_big.height + 4), "texture 64x64 (5x)", fill=(30, 25, 20), font=font(13))
    sheet.save(path)


def main():
    roots = build_model()
    img, uv, reserved = pack_and_paint(roots)
    img = Palette().lock(img)
    OUT.mkdir(parents=True, exist_ok=True)
    img.save(OUT / "dr_fleur.png")
    buf = BytesIO()
    img.save(buf, "PNG")
    model = to_bbmodel(roots, uv, buf.getvalue())
    model["unhandled_root_fields"] = {}
    (OUT / "dr_fleur.bbmodel").write_text(json.dumps(model, indent=1) + "\n")
    (OUT / "dr_fleur_uv.json").write_text(json.dumps({"reserved": reserved, "faces": uv}, indent=1) + "\n")
    # preview from the file just written
    model2 = json.loads((OUT / "dr_fleur.bbmodel").read_text())
    src = model2["textures"][0]["source"].split(",", 1)[1]
    tex = Image.open(BytesIO(base64.b64decode(src))).convert("RGBA")
    preview(model2, tex, OUT / "dr_fleur_preview.png")
    print(f"{len(model2['elements'])} cubes, texture {TEX_W}x{TEX_H}, blink frame at {reserved['blink_frame']}")


if __name__ == "__main__":
    main()
