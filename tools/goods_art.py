#!/usr/bin/env python3
"""Pictures for crafting materials, stones, ingredients and meals (Godot HUD icons `item_<good id>`).

Every picture is a stack of signed distance shapes that are shaded like small relief objects
(height from the distance, light from the top left). Output: godot/assets/icons/item_<id>.png, 128 px.
Run: python3 tools/goods_art.py
"""
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "godot", "assets", "icons")
N = 256
Y, X = np.mgrid[0:N, 0:N].astype(np.float32)
X = (X + 0.5) / N * 2 - 1
Y = 1 - (Y + 0.5) / N * 2
LIGHT = np.array([-0.45, 0.62, 0.64])


def hexc(h):
    return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)], np.float32)


def noise(seed, f):
    r = np.random.default_rng(seed)
    g = r.random((f + 1, f + 1)).astype(np.float32)
    return np.asarray(Image.fromarray(g).resize((N, N), Image.BICUBIC))


def ell(cx, cy, rx, ry, a=0.0):
    c, s = np.cos(a), np.sin(a)
    x, y = (X - cx) * c + (Y - cy) * s, -(X - cx) * s + (Y - cy) * c
    return (np.hypot(x / rx, y / ry) - 1) * min(rx, ry)


def poly(pts):
    """Convex polygon."""
    d = np.full_like(X, -9.0)
    n = len(pts)
    area = sum(pts[i][0] * pts[(i + 1) % n][1] - pts[(i + 1) % n][0] * pts[i][1] for i in range(n))
    for i in range(n):
        (x0, y0), (x1, y1) = pts[i], pts[(i + 1) % n]
        l = np.hypot(x1 - x0, y1 - y0)
        d = np.maximum(d, ((X - x0) * (y1 - y0) - (Y - y0) * (x1 - x0)) / l * np.sign(area))
    return d


def cap(p, q, r0, r1=None):
    r1 = r0 if r1 is None else r1
    dx, dy = q[0] - p[0], q[1] - p[1]
    t = np.clip(((X - p[0]) * dx + (Y - p[1]) * dy) / (dx * dx + dy * dy + 1e-9), 0, 1)
    return np.hypot(X - p[0] - dx * t, Y - p[1] - dy * t) - (r0 + (r1 - r0) * t)


def sub(a, b):
    return np.maximum(a, -b)


class Pic:
    def __init__(self, glow="ffffff"):
        self.rgb = np.zeros((N, N, 3), np.float32)
        self.al = np.zeros((N, N), np.float32)
        self.glow = hexc(glow)

    def add(self, d, col, bulge=0.25, gloss=0.35, tex=None, flat=False, alpha=1.0):
        """`bulge` = width of the rounded edge; `tex` = multiplier map."""
        a = np.clip(0.5 - d * N / 3.0, 0, 1) * alpha
        c = np.broadcast_to(hexc(col) if isinstance(col, str) else col, (N, N, 3)).copy()
        if not flat:
            t = np.clip(-d / bulge, 0, 1)
            h = np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1)) * bulge
            if tex is not None:
                h = h + (tex - 0.5) * 0.05
            gy, gx = np.gradient(h, 2.0 / N)
            n = np.stack([-gx, gy, np.ones_like(h)], -1)
            n /= np.linalg.norm(n, axis=-1, keepdims=True)
            dif = np.clip((n * LIGHT).sum(-1), 0, 1)
            half = (LIGHT + np.array([0, 0, 1])) / np.linalg.norm(LIGHT + np.array([0, 0, 1]))
            sp = np.clip((n * half).sum(-1), 0, 1) ** 40
            c = c * (0.34 + 0.86 * dif)[..., None]
            if tex is not None:
                c = c * (0.72 + 0.56 * tex)[..., None]
            c = c + sp[..., None] * gloss
        edge = np.clip(1 - np.abs(d) / 0.02, 0, 1) * 0.35
        c = c * (1 - edge[..., None])
        self.rgb = self.rgb * (1 - a[..., None]) + c * a[..., None]
        self.al = self.al + a * (1 - self.al)
        return self

    def save(self, name):
        im = Image.fromarray((self.al * 255).astype(np.uint8))
        from PIL import ImageFilter
        g = np.asarray(im.filter(ImageFilter.GaussianBlur(14))).astype(np.float32) / 255 * 0.55
        sh = np.asarray(Image.fromarray(np.roll((self.al * 255).astype(np.uint8), 10, 0)).filter(ImageFilter.GaussianBlur(7))).astype(np.float32) / 255 * 0.6
        rgb = np.zeros((N, N, 3), np.float32) + self.glow * 0.8
        al = g
        k = sh * (1 - 0)
        rgb = rgb * (1 - k[..., None])
        al = al + k * (1 - al)
        a = self.al[..., None]
        rgb = rgb * (1 - a) + self.rgb
        al = al * (1 - self.al) + self.al
        out = np.dstack([np.clip(rgb, 0, 1), np.clip(al, 0, 1)])
        Image.fromarray((out * 255).astype(np.uint8), "RGBA").resize((128, 128), Image.LANCZOS).save(os.path.join(OUT, "item_%s.png" % name))


def ore(rock, vein, glow, seed):
    p = Pic(glow)
    t = noise(seed, 9) * 0.6 + noise(seed + 1, 26) * 0.4
    body = poly([(-0.80, -0.50), (-0.66, 0.18), (-0.20, 0.64), (0.36, 0.56), (0.78, 0.08), (0.70, -0.52), (0.1, -0.70)])
    p.add(body, rock, 0.45, 0.1, t)
    r = np.random.default_rng(seed)
    for (cx, cy, s) in [(-0.36, 0.10, 0.22), (0.16, 0.28, 0.20), (0.40, -0.16, 0.24), (-0.10, -0.32, 0.26), (-0.52, -0.30, 0.13)]:
        a = r.random() * 3
        pts = [(cx + np.cos(a + i * 2 * np.pi / 5) * s * (0.8 + 0.4 * r.random()), cy + np.sin(a + i * 2 * np.pi / 5) * s * (0.8 + 0.4 * r.random())) for i in range(5)]
        p.add(poly(pts), vein, 0.10, 0.9)
    return p


def gem(col, hi, glow, opal=False):
    p = Pic(glow)
    out = [(-0.62, 0.30), (-0.34, 0.66), (0.34, 0.66), (0.62, 0.30), (0.46, -0.30), (0.0, -0.74), (-0.46, -0.30)]
    base = hexc(col)
    if opal:
        h = noise(4, 5)[..., None]
        k = noise(9, 6)[..., None]
        base = hexc("dff6ff") * (1 - h * 0.7) + hexc("ff9ad8") * h * 0.5 + hexc("6affd8") * k * 0.35
    p.add(poly(out), base, 0.16, 0.5)
    mid = [(x * 0.58, y * 0.52 + 0.10) for x, y in out]
    n = len(out)
    for i in range(n):
        j = (i + 1) % n
        a = np.arctan2((out[i][1] + out[j][1]) / 2, (out[i][0] + out[j][0]) / 2)
        sh = 0.75 + 0.45 * np.cos(a - 2.2)
        p.add(poly([out[i], out[j], mid[j], mid[i]]), np.clip(base * sh, 0, 1), 1, 0, flat=True, alpha=0.9)
    p.add(poly(mid), np.clip(base * 0.55 + hexc(hi) * 0.5, 0, 1), 0.5, 0.2, flat=True, alpha=0.95)
    p.add(poly([(-0.26, 0.42), (-0.02, 0.44), (-0.20, 0.10), (-0.32, 0.18)]), "ffffff", flat=True, alpha=0.7)
    return p


def plate(p, rim="e8e2d4", y=-0.30):
    p.add(ell(0, y, 0.90, 0.42), rim, 0.12, 0.5)
    return p.add(ell(0, y + 0.03, 0.72, 0.31), "cfc7b4", 0.08, 0.2)


def bowl(p, col="a8452e", fill="d98a3a"):
    b = np.maximum(ell(0, 0.02, 0.82, 0.78), Y - 0.02)
    p.add(b, col, 0.35, 0.5)
    p.add(ell(0, 0.02, 0.82, 0.24), "f0e6d2", 0.06, 0.4)
    return p.add(ell(0, 0.02, 0.72, 0.18), fill, 0.2, 0.3)


def leaf(p, x, y, a, s=0.24, col="4fae4a"):
    return p.add(ell(x, y, s, s * 0.42, a), col, 0.08, 0.2).add(cap((x - np.cos(a) * s * 0.8, y - np.sin(a) * s * 0.8), (x + np.cos(a) * s * 0.8, y + np.sin(a) * s * 0.8), 0.010), "2f7a30", flat=True)


def cup(p, col, tea):
    p.add(sub(ell(0.56, -0.12, 0.30, 0.28), ell(0.56, -0.12, 0.18, 0.17)), col, 0.06, 0.5)
    b = np.maximum(np.maximum(np.abs(X) - 0.56 - (Y - 0.3) * 0.10, Y - 0.30), -0.62 - Y)
    p.add(b, col, 0.30, 0.6).add(ell(0, 0.30, 0.58, 0.17), "f4eedf", 0.05, 0.4)
    p.add(ell(0, 0.30, 0.48, 0.12), tea, 0.1, 0.4)
    for x in (-0.18, 0.10):
        p.add(np.abs(X - x - 0.06 * np.sin(Y * 11)) + np.maximum(np.abs(Y - 0.66) - 0.20, 0) - 0.022, "ffffff", flat=True, alpha=0.45)
    return p


def make():
    A = {}
    A["iron_ore"] = ore("6a6660", "c9d2da", "cfe0ff", 1)
    A["mithril_ore"] = ore("4c5a6a", "9ee4ff", "8fdcff", 2)
    A["adamant_ore"] = ore("3a4a42", "56e0a0", "6affc0", 3)
    A["celestial_ore"] = ore("3c3a66", "b9a4ff", "b090ff", 4)
    A["star_iron"] = ore("2c2a30", "ff9a4a", "ff8a3a", 5)
    p = Pic("fff0d0")
    for a, b in (((-0.50, -0.50), (0.50, 0.50)),):
        p.add(np.minimum(cap(a, b, 0.15), np.minimum(np.minimum(ell(0.44, 0.62, 0.2, 0.2), ell(0.64, 0.42, 0.2, 0.2)), np.minimum(ell(-0.44, -0.62, 0.2, 0.2), ell(-0.64, -0.42, 0.2, 0.2)))), "efe2c4", 0.18, 0.3, noise(7, 12))
    A["dragon_bone"] = p
    p = Pic("ff6a5a")
    p.add(ell(0, 0, 0.66, 0.66), "3a1420", 0.6, 0.2, noise(11, 10))
    p.add(ell(0, 0, 0.40, 0.40), "ff5a3a", 0.4, 0.6).add(ell(-0.04, 0.06, 0.20, 0.20), "ffe08a", 0.2, 0.5)
    for i in range(6):
        a = i * np.pi / 3 + 0.3
        p.add(cap((np.cos(a) * 0.36, np.sin(a) * 0.36), (np.cos(a) * 0.62, np.sin(a) * 0.62), 0.035, 0.01), "ffb04a", 0.05, 0.5)
    A["primal_core"] = p
    p = Pic("ffd8a0")
    p.add(ell(-0.56, 0, 0.26, 0.56), "8a5a34", 0.14, 0.2).add(np.maximum(np.abs(X) - 0.56, np.abs(Y) - 0.56), "a8703f", 0.5, 0.15, noise(21, 14)).add(ell(0.56, 0, 0.26, 0.56), "c08a54", 0.10, 0.2)
    p.add(sub(ell(0.56, 0, 0.17, 0.38), ell(0.56, 0, 0.12, 0.29)), "6a4224", flat=True)
    for x in (-0.25, 0.10):
        p.add(np.maximum(np.abs(X - x) - 0.035, np.abs(Y) - 0.57), "e8cf9a", 0.03, 0.2)
    A["leather"] = p
    p = Pic("f0d8ff")
    p.add(np.maximum(np.abs(X) - 0.20, np.abs(Y) - 0.74), "8a5a34", 0.1, 0.2)
    for s in (-1, 1):
        p.add(ell(0, s * 0.56, 0.50, 0.16), "b07a48", 0.1, 0.3)
    p.add(np.maximum(np.abs(X) - 0.44 + 0.08 * Y * Y, np.abs(Y) - 0.46), "d9a8ff", 0.4, 0.7, 0.5 + 0.5 * np.sin(Y * 46 + X * 5))
    p.add(cap((0.40, -0.30), (0.74, -0.62), 0.022), "d9a8ff", 0.02, 0.4)
    A["silk"] = p
    A["ruby"] = gem("e0203a", "ff9aa4", "ff4a5a")
    A["opal"] = gem("c8ecff", "ffffff", "b8f0ff", True)
    # bahan masak
    p = Pic("fff4d8")
    p.add(np.maximum(ell(0, -0.10, 0.68, 0.66), Y - 0.30), "c9a56a", 0.4, 0.1, noise(31, 30)).add(ell(0, 0.30, 0.52, 0.20), "fbf6ea", 0.2, 0.2, noise(33, 50))
    p.add(ell(0, 0.42, 0.34, 0.16), "fffdf4", 0.2, 0.2, noise(34, 50)).add(np.maximum(np.abs(Y - 0.14) - 0.035, np.abs(X) - 0.60), "8a5a2a", 0.03, 0.1)
    A["rice"] = p
    p = Pic("fff0d8")
    p.add(ell(-0.26, -0.08, 0.38, 0.50, 0.2), "f0d8b8", 0.45, 0.4).add(ell(0.28, -0.14, 0.38, 0.50, -0.2), "fbeeda", 0.45, 0.5)
    A["egg"] = p
    p = Pic("ffb08a")
    p.add(ell(-0.20, -0.30, 0.46, 0.34), "b8502a", 0.35, 0.1, noise(41, 40)).add(ell(0.26, -0.34, 0.42, 0.30), "e0a42a", 0.3, 0.1, noise(42, 40))
    p.add(cap((-0.40, 0.10), (0.34, 0.50), 0.13, 0.03), "d8281e", 0.13, 0.9).add(cap((-0.40, 0.10), (-0.58, 0.16), 0.035), "4a8a30", 0.03, 0.2)
    for i in range(5):
        a = i * 2 * np.pi / 5 + 0.3
        p.add(ell(0.44 + np.cos(a) * 0.15, 0.06 + np.sin(a) * 0.15, 0.13, 0.055, a), "7a4420", 0.05, 0.2)
    A["spice"] = p
    p = Pic("ffd060")
    p.add(np.maximum(ell(0, -0.16, 0.62, 0.62), Y - 0.28), "f0a020", 0.45, 0.9).add(np.maximum(np.abs(X) - 0.44, np.abs(Y - 0.34) - 0.08), "fff0c8", 0.06, 0.3)
    p.add(cap((0.10, 0.40), (0.50, 0.86), 0.045), "a8703a", 0.04, 0.2).add(np.maximum(np.abs(X) - 0.34, np.abs(Y + 0.18) - 0.20), "fff4d8", 0.05, 0.1)
    p.add(poly([(np.cos(i * np.pi / 3) * 0.13, -0.18 + np.sin(i * np.pi / 3) * 0.13) for i in range(6)]), "e08a10", 0.05, 0.3)
    A["honey"] = p
    p = Pic("ffb0a0")
    p.add(cap((0.0, -0.58), (0.0, 0.05), 0.20, 0.15), "f4e8d4", 0.2, 0.2).add(np.maximum(ell(0, 0.0, 0.72, 0.62), -0.04 - Y), "c8432e", 0.4, 0.5)
    for x, y, r in ((-0.34, 0.20, 0.10), (0.06, 0.38, 0.13), (0.40, 0.16, 0.09)):
        p.add(ell(x, y, r, r * 0.8), "fbeadb", 0.06, 0.2)
    A["mushroom"] = p
    p = Pic("ffb0a0")
    p.add(ell(0.02, -0.02, 0.74, 0.54, 0.25), "f2d4c4", 0.2, 0.3).add(ell(0.02, -0.02, 0.62, 0.42, 0.25), "c83a3a", 0.3, 0.5, noise(51, 9))
    for k in (-0.2, 0.05, 0.28):
        p.add(cap((-0.34 + k, 0.10 - k * 0.2), (0.12 + k, 0.20 - k * 0.3), 0.020, 0.008), "f6c8ba", flat=True, alpha=0.8)
    p.add(ell(-0.36, -0.12, 0.14, 0.12), "fff4e8", 0.06, 0.4)
    A["meat"] = p
    p = Pic("a0e0ff")
    p.add(poly([(0.40, 0.0), (0.82, 0.36), (0.72, 0.0), (0.82, -0.36)]), "4a90b8", 0.1, 0.4).add(ell(0.06, 0.32, 0.26, 0.12, -0.2), "4a90b8", 0.08, 0.3)
    p.add(ell(-0.12, 0, 0.62, 0.34), "7cc4e0", 0.34, 0.8, 0.5 + 0.5 * np.sin(X * 34) * np.sin(Y * 34)).add(ell(-0.52, 0.06, 0.07, 0.07), "ffffff", 0.04, 0.3).add(ell(-0.53, 0.06, 0.035, 0.035), "101820", flat=True)
    p.add(np.abs(np.hypot(X + 0.62, Y) - 0.36) + np.maximum(np.abs(Y) - 0.2, 0) + np.maximum(-X - 0.5, 0) * 9 - 0.012, "3a7898", flat=True, alpha=0.8)
    A["fish"] = p
    # masakan
    p = plate(Pic("ffe0a0"))
    p.add(ell(0, -0.14, 0.60, 0.26), "fffaf0", 0.16, 0.3).add(ell(-0.16, -0.02, 0.22, 0.17), "ffb020", 0.17, 0.9).add(ell(0.22, -0.10, 0.20, 0.15), "ffc040", 0.15, 0.9)
    A["food_telur"] = leaf(p, 0.42, 0.12, 0.6)
    p = plate(Pic("ffd8b0"))
    for x, y, c in ((-0.34, -0.12, "b8764a"), (0.30, -0.16, "a8643a"), (0.0, 0.02, "c88a5a"), (-0.08, -0.28, "9a5a34")):
        p.add(cap((x, y - 0.14), (x, y), 0.07), "ecd6b8", 0.06, 0.2).add(np.maximum(ell(x, y, 0.25, 0.22), y - Y), c, 0.18, 0.5)
    A["food_jamur"] = leaf(p, 0.34, 0.16, 0.9)
    A["drink_teh"] = leaf(cup(Pic("d0ffb0"), "6fae6a", "b88a2a"), 0.06, 0.32, 0.3, 0.16)
    p = plate(Pic("ffc080"))
    p.add(np.maximum(ell(0, -0.26, 0.52, 0.58), -0.30 - Y), "d8802a", 0.4, 0.2, noise(61, 46)).add(ell(0.02, 0.26, 0.34, 0.16, 0.1), "fffaf0", 0.12, 0.3).add(ell(0.02, 0.30, 0.14, 0.10), "ffb020", 0.1, 0.9)
    for x, y in ((-0.56, -0.24), (-0.40, -0.40)):
        p.add(ell(x, y, 0.13, 0.11), "e04030", 0.08, 0.6)
    A["food_goreng"] = leaf(p, 0.52, -0.26, 0.4, 0.2)
    p = bowl(Pic("a0e0ff"), "3a6a9a", "f0c060")
    p.add(ell(-0.16, 0.10, 0.34, 0.14, 0.15), "8cc8e0", 0.13, 0.6).add(poly([(0.14, 0.12), (0.42, 0.34), (0.38, 0.06)]), "5a9cc0", 0.06, 0.4).add(ell(0.44, 0.0, 0.10, 0.06), "ff8a3a", 0.05, 0.4)
    A["food_sup"] = leaf(p, -0.46, 0.06, 0.2, 0.15)
    p = plate(Pic("ffb080"))
    for k in range(3):
        x = -0.34 + k * 0.34
        p.add(cap((x - 0.22, -0.62), (x + 0.26, 0.74), 0.025), "d8b070", 0.02, 0.2)
        for j in range(4):
            t = 0.28 + j * 0.2
            p.add(ell(x - 0.22 + 0.48 * t, -0.62 + 1.36 * t, 0.15, 0.12, 0.3), "8a3e1a", 0.11, 0.6, noise(70 + k * 4 + j, 30))
    A["food_sate"] = p
    A["drink_jamu"] = cup(Pic("ffd060"), "b86a3a", "f0b020")
    p = bowl(Pic("ff9a6a"), "4a3020", "7a3416")
    for i, (x, y) in enumerate(((-0.34, 0.10), (0.02, 0.18), (0.34, 0.08), (-0.10, 0.02))):
        p.add(ell(x, y, 0.23, 0.17, 0.2 * i), "6a2a14", 0.14, 0.5, noise(80 + i, 30))
    A["food_rendang"] = leaf(leaf(p, 0.14, 0.30, 0.9, 0.18), -0.46, 0.22, 2.2, 0.16)
    p = bowl(Pic("ff8a3a"), "8a1e1e", "f08020")
    p.add(np.minimum(cap((-0.10, 0.14), (0.52, 0.66), 0.07), np.minimum(ell(0.50, 0.74, 0.1, 0.1), ell(0.61, 0.62, 0.1, 0.1))), "fbf0d8", 0.07, 0.4)
    p.add(ell(-0.20, 0.14, 0.34, 0.24), "b8481e", 0.22, 0.8, noise(90, 26)).add(ell(0.34, 0.04, 0.12, 0.08), "ffd04a", 0.06, 0.5)
    A["food_gulai"] = leaf(p, -0.48, 0.28, 2.0, 0.18)
    p = plate(Pic("ffe070"), "4f9a46")
    p.add(np.maximum(poly([(-0.44, -0.24), (0.44, -0.24), (0.05, 0.80), (-0.05, 0.80)]), ell(0, 0.1, 9, 9)), "ffc62a", 0.34, 0.3, noise(95, 50)).add(np.maximum(poly([(-0.14, 0.52), (0.14, 0.52), (0.0, 0.92)]), -9 + X * 0), "3f8f3f", 0.1, 0.3)
    for i, (x, c) in enumerate(((-0.62, "a8401e"), (-0.38, "fffaf0"), (-0.10, "e04030"), (0.16, "8ac04a"), (0.42, "b8602a"), (0.64, "ffb43a"))):
        p.add(ell(x, -0.34 - 0.10 * (1 - abs(x)), 0.15, 0.12), c, 0.11, 0.5)
    A["food_tumpeng"] = p
    return A


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    a = make()
    for k, v in a.items():
        v.save(k)
        if k.startswith(("food_", "drink_")):
            v.save(k + "_g")        # also used as buff icon
    print("goods:", len(a))
