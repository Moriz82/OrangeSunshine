"""Mock in-game renders of Minecraft block models for the review sheets.

Reads the mod's block model JSON (models/block/<name>.json), follows the
parent chain (the few vanilla parents the plants and ores use are written out
below, so no Minecraft jar is needed), resolves the texture variables, builds
the element quads (element rotation with rescale, face UV and UV rotation) and
draws them with oslib.raster (orthographic, no perspective). Approximate on
purpose: no ambient occlusion, no biome tint, no random offset. Good enough to
judge how a texture reads in its cross / crop / custom model.
"""
from __future__ import annotations

import json
import math

import numpy as np
from PIL import Image

from oslib import REPO, raster

ASSETS = REPO / "common/src/main/resources/assets"

# Vanilla parents used by the batch-2 models (geometry only).
_PLANE = {"shade": False}
VANILLA = {
    "block/block": {"textures": {}},
    "block/cross": {"textures": {"particle": "#cross"}, "elements": [
        dict(_PLANE, **{"from": [0.8, 0, 8], "to": [15.2, 16, 8],
                        "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True},
                        "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#cross"},
                                  "south": {"uv": [0, 0, 16, 16], "texture": "#cross"}}}),
        dict(_PLANE, **{"from": [8, 0, 0.8], "to": [8, 16, 15.2],
                        "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True},
                        "faces": {"west": {"uv": [0, 0, 16, 16], "texture": "#cross"},
                                  "east": {"uv": [0, 0, 16, 16], "texture": "#cross"}}}),
    ]},
    "block/crop": {"textures": {"particle": "#crop"}, "elements": [
        dict(_PLANE, **{"from": [4, -1, 0], "to": [4, 15, 16],
                        "faces": {"west": {"uv": [0, 0, 16, 16], "texture": "#crop"},
                                  "east": {"uv": [16, 0, 0, 16], "texture": "#crop"}}}),
        dict(_PLANE, **{"from": [12, -1, 0], "to": [12, 15, 16],
                        "faces": {"west": {"uv": [0, 0, 16, 16], "texture": "#crop"},
                                  "east": {"uv": [16, 0, 0, 16], "texture": "#crop"}}}),
        dict(_PLANE, **{"from": [0, -1, 4], "to": [16, 15, 4],
                        "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#crop"},
                                  "south": {"uv": [0, 0, 16, 16], "texture": "#crop"}}}),
        dict(_PLANE, **{"from": [0, -1, 12], "to": [16, 15, 12],
                        "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#crop"},
                                  "south": {"uv": [0, 0, 16, 16], "texture": "#crop"}}}),
    ]},
    "block/cube_all": {"textures": {"particle": "#all"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16],
         "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#all"}
                   for f in ("down", "up", "north", "south", "east", "west")}}]},
}

# Vanilla parents used by the batch-3 models (wood set, machines). Door and
# trapdoor geometry is approximate (face UVs as vanilla, no cullfaces).
_CUBE = ("down", "up", "north", "south", "east", "west")
VANILLA.update({
    "block/thin_block": {"textures": {}},
    "block/leaves": {"textures": {"particle": "#all"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16],
         "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#all", "tintindex": 0} for f in _CUBE}}]},
    "block/cube_column": {"textures": {"particle": "#side"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16],
         "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#end" if f in ("up", "down") else "#side"}
                   for f in _CUBE}}]},
    "block/cube_column_horizontal": {"textures": {"particle": "#side"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16],
         "faces": {"down": {"uv": [0, 0, 16, 16], "texture": "#side", "rotation": 180},
                   "up": {"uv": [0, 0, 16, 16], "texture": "#side"},
                   "north": {"uv": [0, 0, 16, 16], "texture": "#end"},
                   "south": {"uv": [0, 0, 16, 16], "texture": "#end"},
                   "west": {"uv": [0, 0, 16, 16], "texture": "#side", "rotation": 270},
                   "east": {"uv": [0, 0, 16, 16], "texture": "#side", "rotation": 90}}}]},
    "block/orientable": {"textures": {"particle": "#front"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16],
         "faces": {f: {"uv": [0, 0, 16, 16], "texture": {"down": "#bottom", "up": "#top",
                                                           "north": "#front"}.get(f, "#side")}
                   for f in _CUBE}}]},
    "block/door_bottom_left": {"textures": {"particle": "#bottom"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 3],
         "faces": {"down": {"uv": [16, 13, 0, 16], "texture": "#bottom"},
                   "north": {"uv": [3, 0, 0, 16], "texture": "#bottom"},
                   "south": {"uv": [0, 0, 16, 16], "texture": "#bottom"},
                   "west": {"uv": [0, 0, 3, 16], "texture": "#bottom"},
                   "east": {"uv": [3, 0, 0, 16], "texture": "#bottom"}}}]},
    "block/door_top_left": {"textures": {"particle": "#top"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 3],
         "faces": {"up": {"uv": [16, 13, 0, 16], "texture": "#top"},
                   "north": {"uv": [16, 0, 0, 16], "texture": "#top"},
                   "south": {"uv": [0, 0, 16, 16], "texture": "#top"},
                   "west": {"uv": [0, 0, 3, 16], "texture": "#top"},
                   "east": {"uv": [3, 0, 0, 16], "texture": "#top"}}}]},
    "block/template_trapdoor_bottom": {"textures": {"particle": "#texture"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 3, 16],
         "faces": {"down": {"uv": [0, 0, 16, 16], "texture": "#texture"},
                   "up": {"uv": [0, 0, 16, 16], "texture": "#texture"},
                   **{f: {"uv": [0, 16, 16, 13], "texture": "#texture"}
                      for f in ("north", "south", "west", "east")}}}]},
    "block/template_trapdoor_open": {"textures": {"particle": "#texture"}, "elements": [
        {"from": [0, 0, 13], "to": [16, 16, 16],
         "faces": {"down": {"uv": [0, 13, 16, 16], "texture": "#texture"},
                   "up": {"uv": [0, 16, 16, 13], "texture": "#texture"},
                   "north": {"uv": [0, 0, 16, 16], "texture": "#texture"},
                   "south": {"uv": [16, 0, 0, 16], "texture": "#texture"},
                   "west": {"uv": [16, 0, 13, 16], "texture": "#texture", "rotation": 90},
                   "east": {"uv": [13, 0, 16, 16], "texture": "#texture", "rotation": 270}}}]},
})

NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0),
           "up": (0, 1, 0), "down": (0, -1, 0)}


def _key(ref):
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", "", ref)
    return ns, path


def load_model(ref):
    """Model dict with the parent chain merged (elements from the nearest
    model that has them, textures child over parent)."""
    ns, path = _key(ref if ":" in ref or ref.startswith("block/") else "orangesunshine:block/" + ref)
    if ns == "minecraft":
        m = json.loads(json.dumps(VANILLA[path]))
    else:
        m = json.loads((ASSETS / ns / "models" / (path + ".json")).read_text())
    if "parent" in m:
        p = load_model(m["parent"])
        tex = dict(p.get("textures", {}))
        tex.update(m.get("textures", {}))
        m["textures"] = tex
        if "elements" not in m:
            m["elements"] = p.get("elements", [])
    return m


def texture(ref):
    ns, path = _key(ref)
    p = ASSETS / ns / "textures" / (path + ".png")
    return Image.open(p).convert("RGBA")


def _resolve(tex, v):
    seen = 0
    while v.startswith("#") and seen < 8:
        v = tex.get(v[1:], v)
        seen += 1
    return v


def _rot(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def model_faces(ref, offset=(0, 0, 0), roty=0):
    """Quads for oslib.raster: (pts, uvs, normal, texture array, shade)."""
    m = load_model(ref)
    tex = m.get("textures", {})
    out = []
    cache = {}
    R_state = _rot("y", -roty)
    for e in m.get("elements", []):
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        quads = {
            "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
        }
        rot = e.get("rotation")
        for f, fd in e.get("faces", {}).items():
            ref_t = _resolve(tex, fd.get("texture", ""))
            if ref_t.startswith("#") or not ref_t:
                continue
            if ref_t not in cache:
                cache[ref_t] = np.array(texture(ref_t))
            pts = np.array(quads[f], dtype=float)
            nrm = np.array(NORMALS[f], dtype=float)
            if rot and rot.get("angle"):
                o = np.array(rot["origin"], dtype=float)
                R = _rot(rot["axis"], rot["angle"])
                q = pts - o
                if rot.get("rescale"):
                    k = 1 / math.cos(math.radians(abs(rot["angle"])))
                    sc = np.array([k if a != rot["axis"] else 1.0 for a in "xyz"])
                    q = q * sc
                pts = q @ R.T + o
                nrm = R @ nrm
            pts = (pts - 8) @ R_state.T + 8 + np.array(offset, dtype=float) * 16
            nrm = R_state @ nrm
            u1, v1, u2, v2 = fd.get("uv", [0, 0, 16, 16])
            uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
            k = (fd.get("rotation", 0) // 90) % 4
            uvs = [uvs[(i - k) % 4] for i in range(4)]
            th, tw = cache[ref_t].shape[:2]
            uvs = np.array(uvs, dtype=float) * np.array([tw / 16, th / 16])
            out.append((pts, uvs, nrm, cache[ref_t], e.get("shade", True)))
    return out


def soil_texture():
    """Plain soil block for under the plants (own pixels, palette browns)."""
    from oslib import hex2rgb
    cols = [hex2rgb(h) for h in ("#402810", "#563f28", "#6b5235", "#805c36")]
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = (x * 7 + y * 13 + (x * y) % 5) % 9
            im.putpixel((x, y), cols[0 if v < 2 else 1 if v < 6 else 2 if v < 8 else 3] + (255,))
    return im


def scene(items, fwd=(-0.62, -0.5, 0.6), k=5, ground=True):
    """items: (model ref, (bx, by, bz) block offset[, y rotation]). Returns the
    cropped render. A soil block is put under every item at by == 0 (once per
    column)."""
    faces = []
    soil = np.array(soil_texture())
    cols = set()
    for it in items:
        ref, off = it[0], it[1]
        faces += model_faces(ref, off, roty=it[2] if len(it) > 2 else 0)
        if ground and off[1] == 0 and (off[0], off[2]) not in cols:
            cols.add((off[0], off[2]))
            for pts, uvs, nrm, _, sh in model_faces("block/cube_all", (off[0], -1, off[2])):
                faces.append((pts, uvs, nrm, soil, sh))
    img = raster([(p - np.array([8.0, 0.0, 8.0]), u, n, t, s) for p, u, n, t, s in faces],
                 fwd, k=k, size=(int(48 * k), int(64 * k)), ground=int(20 * k))
    bbox = img.getbbox()
    return img.crop(bbox) if bbox else img
