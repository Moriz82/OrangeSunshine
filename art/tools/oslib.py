"""Shared helpers for Orange Sunshine art tools.

Pure Pillow + numpy. No network, no extra packages.
Conventions:
  * Sprites are 16x16 RGBA, binary alpha (0 or 255).
  * Light comes from the top-left.
  * Every colour is locked to the Orange Sunshine palette (art/palette/os_palette.json).
"""
from __future__ import annotations

import json
import math
import subprocess
from io import BytesIO
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ART = Path(__file__).resolve().parents[1]          # <repo>/art
REPO = ART.parent                                  # <repo>
ITEM_TEX = REPO / "common/src/main/resources/assets/orangesunshine/textures/item"
DRAFT_ITEM = ART / "drafts/item"
PALETTE_JSON = ART / "palette/os_palette.json"
LEGACY_TEX = "src/main/resources/assets/orangesunshine/textures"

# ---------------------------------------------------------------- colour math

def hex2rgb(h: str) -> tuple[int, int, int]:
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rgb2hex(c) -> str:
    return "#%02x%02x%02x" % tuple(int(v) for v in c[:3])


def srgb_to_lab(rgb: np.ndarray) -> np.ndarray:
    """rgb: (...,3) uint8/float 0..255 -> CIE Lab (D65)."""
    c = np.asarray(rgb, dtype=np.float64) / 255.0
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    m = np.array([[0.4124564, 0.3575761, 0.1804375],
                  [0.2126729, 0.7151522, 0.0721750],
                  [0.0193339, 0.1191920, 0.9503041]])
    xyz = c @ m.T
    xyz /= np.array([0.95047, 1.0, 1.08883])
    e = 216 / 24389
    k = 24389 / 27
    f = np.where(xyz > e, np.cbrt(xyz), (k * xyz + 16) / 116)
    L = 116 * f[..., 1] - 16
    a = 500 * (f[..., 0] - f[..., 1])
    b = 200 * (f[..., 1] - f[..., 2])
    return np.stack([L, a, b], axis=-1)


def shift(c, amount: float):
    """Lighten (amount>0) or darken (amount<0) with a small hue shift:
    shadows lean cool/purple, highlights lean warm, like the OS originals."""
    r, g, b = [float(v) for v in c[:3]]
    if amount >= 0:
        r, g, b = r + (255 - r) * amount, g + (255 - g) * amount * 0.95, b + (255 - b) * amount * 0.8
    else:
        a = -amount
        r, g, b = r * (1 - a * 1.05), g * (1 - a), b * (1 - a * 0.8)
    return tuple(int(max(0, min(255, round(v)))) for v in (r, g, b)) + (255,)


# ---------------------------------------------------------------- palette

class Palette:
    """The OS palette. Colours scoped "block" (the vanilla stone greys for ore
    bases, see extract_palette.BLOCK_EXTENSIONS) are only included with
    block=True, so item sprites lock exactly as before they were added.
    Colours with any other scope (batch 3: "batch3", the copper and red-cedar
    ramps) are only included when that scope is listed in `scopes`, so the
    batch-1 and batch-2 locks do not change."""

    def __init__(self, path: Path = PALETTE_JSON, block: bool = False, scopes: tuple = ()):
        data = json.loads(Path(path).read_text())
        self.data = data
        self.hexes = [c["hex"] for c in data["colors"]
                      if c.get("scope") is None or (block and c["scope"] == "block") or c["scope"] in scopes]
        self.rgb = np.array([hex2rgb(h) for h in self.hexes], dtype=np.uint8)
        self.lab = srgb_to_lab(self.rgb)
        self.ramps = data["ramps"]

    def ramp(self, name: str) -> list[tuple]:
        return [hex2rgb(h) + (255,) for h in self.ramps[name]]

    def nearest(self, rgb) -> tuple:
        lab = srgb_to_lab(np.array(rgb[:3], dtype=np.float64))
        i = int(np.argmin(((self.lab - lab) ** 2).sum(-1)))
        return tuple(int(v) for v in self.rgb[i]) + (255,)

    def lock(self, img: Image.Image) -> Image.Image:
        """Snap every opaque pixel to the nearest palette colour (Lab distance).
        Alpha becomes binary (threshold 128)."""
        a = np.array(img.convert("RGBA"))
        opaque = a[..., 3] >= 128
        out = np.zeros_like(a)
        if opaque.any():
            px = a[opaque][:, :3]
            uniq, inv = np.unique(px, axis=0, return_inverse=True)
            lab = srgb_to_lab(uniq)
            d = ((lab[:, None, :] - self.lab[None, :, :]) ** 2).sum(-1)
            idx = d.argmin(1)
            out[opaque, :3] = self.rgb[idx][inv.reshape(-1)]
            out[opaque, 3] = 255
        return Image.fromarray(out, "RGBA")

    def lock_rgb(self, img: Image.Image) -> Image.Image:
        """Like lock(), but the alpha channel is kept as drawn (translucent
        textures: fluids, glass). Fully transparent pixels become (0, 0, 0, 0)."""
        a = np.array(img.convert("RGBA"))
        alpha = a[..., 3].copy()
        solid = a.copy()
        solid[..., 3] = 255
        out = np.array(self.lock(Image.fromarray(solid, "RGBA")))
        out[..., 3] = alpha
        out[alpha == 0] = 0
        return Image.fromarray(out, "RGBA")

    def off_palette(self, img: Image.Image) -> int:
        a = np.array(img.convert("RGBA"))
        px = a[a[..., 3] > 0][:, :3]
        s = {tuple(c) for c in self.rgb.tolist()}
        return sum(1 for c in px.tolist() if tuple(c) not in s)


# ---------------------------------------------------------------- sprite canvas

class Sprite:
    """A 16x16 (or WxH) pixel canvas with small drawing helpers."""

    def __init__(self, w: int = 16, h: int = 16):
        self.w, self.h = w, h
        self.px: list[list] = [[None] * w for _ in range(h)]

    # basic ops ------------------------------------------------------------
    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y][x]
        return None

    def put(self, x, y, c):
        if c is not None and len(c) == 3:
            c = tuple(c) + (255,)
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = c

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, c)

    def hline(self, x0, x1, y, c):
        self.rect(min(x0, x1), y, max(x0, x1), y, c)

    def vline(self, x, y0, y1, c):
        self.rect(x, min(y0, y1), x, max(y0, y1), c)

    def line(self, x0, y0, x1, y1, c):
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx + dy
        while True:
            self.put(x0, y0, c)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def ellipse(self, cx, cy, rx, ry, c):
        for y in range(self.h):
            for x in range(self.w):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0:
                    self.put(x, y, c)

    def grid(self, rows: list[str], legend: dict, ox: int = 0, oy: int = 0):
        """Paint an ASCII grid. '.' and ' ' are transparent/no-op."""
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in ". ":
                    continue
                self.put(ox + i, oy + j, legend[ch])

    def filled(self):
        return [(x, y) for y in range(self.h) for x in range(self.w) if self.px[y][x] is not None]

    def copy(self):
        s = Sprite(self.w, self.h)
        s.px = [row[:] for row in self.px]
        return s

    def map(self, fn):
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x] is not None:
                    self.px[y][x] = fn(x, y, self.px[y][x])

    # finishing passes -------------------------------------------------------
    def outline(self, darken: float = 0.55, fixed=None, corners: bool = False):
        """Selective outline: each empty pixel touching the silhouette gets a
        darkened copy of the neighbouring fill (or `fixed`)."""
        src = [row[:] for row in self.px]
        nb = ((1, 0), (-1, 0), (0, 1), (0, -1))
        if corners:
            nb = nb + ((1, 1), (-1, -1), (1, -1), (-1, 1))
        for y in range(self.h):
            for x in range(self.w):
                if src[y][x] is not None:
                    continue
                touch = [src[y + b][x + a] for a, b in nb
                         if 0 <= x + a < self.w and 0 <= y + b < self.h and src[y + b][x + a] is not None]
                if touch:
                    if fixed is not None:
                        self.px[y][x] = fixed
                    else:
                        darkest = min(touch, key=lambda c: sum(c[:3]))
                        self.px[y][x] = shift(darkest, -darken)

    def shade_edges(self, light: float = 0.18, dark: float = 0.22, only=None):
        """Top-left light: pixels whose top or left neighbour is empty get
        lighter, pixels whose bottom or right neighbour is empty get darker."""
        src = [row[:] for row in self.px]
        for y in range(self.h):
            for x in range(self.w):
                c = src[y][x]
                if c is None or (only is not None and c not in only):
                    continue
                up = y == 0 or src[y - 1][x] is None
                lf = x == 0 or src[y][x - 1] is None
                dn = y == self.h - 1 or src[y + 1][x] is None
                rt = x == self.w - 1 or src[y][x + 1] is None
                if (up or lf) and not (dn or rt):
                    self.px[y][x] = shift(c, light)
                elif (dn or rt) and not (up or lf):
                    self.px[y][x] = shift(c, -dark)

    def image(self) -> Image.Image:
        img = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        for y in range(self.h):
            for x in range(self.w):
                c = self.px[y][x]
                if c is not None:
                    img.putpixel((x, y), tuple(c[:3]) + (255,))
        return img


# ---------------------------------------------------------------- git helpers

def git_blob(ref: str, path: str) -> bytes | None:
    try:
        return subprocess.run(["git", "-C", str(REPO), "show", f"{ref}:{path}"],
                              check=True, capture_output=True).stdout
    except subprocess.CalledProcessError:
        return None


def git_image(ref: str, path: str) -> Image.Image | None:
    b = git_blob(ref, path)
    return Image.open(BytesIO(b)).convert("RGBA") if b else None


def git_ls(ref: str, path: str) -> list[str]:
    out = subprocess.run(["git", "-C", str(REPO), "ls-tree", "-r", "--name-only", ref, "--", path],
                         check=True, capture_output=True, text=True).stdout
    return [l for l in out.splitlines() if l.endswith(".png")]


# ---------------------------------------------------------------- 3D preview

def raster(faces, fwd, k=8, size=(330, 400), ground=12, light=(-0.45, 0.8, -0.4), flat=0.8):
    """Orthographic z-buffered render of textured quads (no perspective).
    faces: (pts 4x3 model units, uvs 4x2 texels, normal, texture RGBA array[, shade]).
    Back faces are culled, alpha is cut out at 128. shade=False faces get no
    directional light (Minecraft `"shade": false`)."""
    f = np.array(fwd, dtype=float)
    f /= np.linalg.norm(f)
    up = np.array([0.0, 1.0, 0.0])
    up = up - f * (up @ f)
    up /= np.linalg.norm(up)
    right = np.cross(f, up)
    W, H = size
    img = np.zeros((H, W, 4), dtype=np.uint8)
    zbuf = np.full((H, W), np.inf)
    light = np.array(light, dtype=float)
    light /= np.linalg.norm(light)
    cx, cy = W / 2, H - ground - 2
    for face in faces:
        pts, uvs, nrm, tex_a = face[:4]
        lit = face[4] if len(face) > 4 else True
        th, tw = tex_a.shape[:2]
        if nrm @ f >= 0:
            continue                                     # back face
        sx = cx + (pts @ right) * k
        sy = cy - (pts @ up) * k
        dz = pts @ f
        shade = flat + (1 - flat) * max(0.0, float(nrm @ light)) if lit else 1.0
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


# ---------------------------------------------------------------- presentation

def font(size: int = 12):
    return ImageFont.load_default(size=size)


def upscale(img: Image.Image, k: int) -> Image.Image:
    return img.resize((img.width * k, img.height * k), Image.NEAREST)


def checker(w: int, h: int, cell: int = 8, a=(214, 208, 198), b=(196, 189, 178)) -> Image.Image:
    im = Image.new("RGBA", (w, h), a + (255,))
    d = ImageDraw.Draw(im)
    for y in range(0, h, cell):
        for x in range(0, w, cell):
            if (x // cell + y // cell) % 2:
                d.rectangle([x, y, x + cell - 1, y + cell - 1], fill=b + (255,))
    return im
