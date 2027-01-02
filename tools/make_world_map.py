#!/usr/bin/env python3
"""Peta dunia Nusantara lama: garis pantai asli, tiap lantai ditumpangkan di pulaunya dengan sambungan samar.

Garis pantai: Natural Earth 1:10m (domain publik) lewat paket npm world-atlas.
    npm pack world-atlas && tar xzf world-atlas-*.tgz      ->  package/land-10m.json
    python3 tools/make_world_map.py package/land-10m.json
Masukan lain: godot/maps/<area>.webp dan letak area di godot/maps/maps.json (buat dulu dengan make_maps.py).
Keluaran: godot/maps/world.webp dan kunci "world" di maps.json.

Jawa dan Sumbawa diperbesar terhadap pulau lain karena memuat empat lantai dan Tambora; bentuk pantainya tidak diubah.
"""
import json
import os
import sys

import cv2
import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_maps import OUT, noise          # noqa: E402

W, H = 3072, 1536

# gugus pulau: kotak lintang-bujur asal, titik acuan (bujur, lintang) -> piksel, skala px per derajat (x, y)
GROUPS = [
    ("sumatra", (94, 100.35, -6.2, 6.5), (105.8, -5.9), (668, 800), (64, 64)),
    ("sumatra", (100.35, 108.4, -6.05, 1.9), (105.8, -5.9), (668, 800), (64, 64)),
    ("malaya", (100.0, 104.6, 1.15, 7.5), (105.8, -5.9), (668, 800), (64, 64)),
    ("kalimantan", (108.5, 119.5, -4.25, 7.4), (114.0, -4.2), (1545, 735), (67, 67)),
    ("java", (105.0, 114.62, -8.95, -5.75), (109.85, -7.35), (1478, 1118), (190, 205)),
    ("bali", (114.42, 116.75, -9.0, -8.0), (115.55, -8.5), (2478, 1235), (72, 86)),
    ("sumbawa", (116.72, 119.22, -9.2, -8.0), (117.95, -8.55), (2768, 1150), (158, 190)),
    ("flores", (119.38, 123.1, -9.0, -8.0), (119.38, -8.5), (2975, 1190), (70, 70)),
    ("sumba", (118.9, 120.9, -10.4, -9.25), (119.9, -9.8), (2700, 1360), (80, 80)),
    ("timor", (123.3, 127.4, -10.5, -8.2), (125.2, -9.3), (2990, 1400), (62, 62)),
    ("sulawesi", (118.7, 125.4, -6.0, 2.0), (120.9, -2.0), (2160, 430), (64, 64)),
    ("maluku", (126.9, 129.2, -1.2, 2.6), (128.0, 0.7), (2590, 260), (62, 62)),
    ("seram", (125.9, 131.0, -4.0, -2.7), (128.4, -3.3), (2660, 560), (62, 62)),
    ("papua", (130.8, 141, -9, 0.2), (130.9, -0.9), (2860, 300), (62, 62)),
]
# lantai: pusat (bujur, lintang) di gugusnya, lebar gambar lantai (px)
FLOORS = {1: ("java", 106.85, -6.78, 560), 2: ("java", 109.10, -7.22, 470), 3: ("java", 111.10, -7.28, 540), 5: ("java", 113.10, -7.85, 520), 4: ("sumatra", 103.95, -3.20, 560), 6: ("sumbawa", 117.93, -8.56, 480)}
# deretan gunung: (gugus, titik-titik, tinggi)
RANGES = [("sumatra", [(95.6, 5.2), (97.6, 3.4), (99.3, 1.3), (100.5, -0.6), (101.9, -2.7), (103.5, -4.6), (104.6, -5.5)], 1.0),
          ("kalimantan", [(110.2, 0.9), (112.2, 1.3), (113.8, 1.8), (115.3, 3.0), (116.2, 5.0)], 0.8), ("kalimantan", [(112.4, -0.2), (113.0, 0.1), (113.6, -0.1)], 1.5), ("kalimantan", [(115.4, -3.4), (115.9, -2.0)], 0.5),
          ("java", [(105.9, -6.75), (107.4, -7.1), (108.4, -7.2), (109.9, -7.2), (110.45, -7.45), (111.2, -7.65), (112.6, -7.95), (113.4, -7.95), (114.2, -8.05)], 0.45),
          ("sulawesi", [(119.9, -5.2), (119.8, -3.2), (120.3, -1.5), (120.4, 0.6), (122.5, 0.8), (124.6, 1.2)], 0.9), ("sulawesi", [(121.5, -2.6), (122.0, -3.8)], 0.7),
          ("papua", [(133.0, -1.0), (136.0, -3.6), (140.0, -4.4)], 1.0), ("seram", [(127.5, -3.2), (130.0, -3.2)], 0.6), ("timor", [(123.9, -9.9), (126.5, -8.7)], 0.6), ("flores", [(119.8, -8.6), (122.8, -8.5)], 0.6)]
SKY = (1490, 330)            # Kota Melayang Nirwana di atas gunung pusat Kalimantan
SARAN = (1850, 700)          # Saranjana, pulau kecil di tenggara Kalimantan
SEA = (1400, 1420)           # Laut Selatan


def lands(path):
    """Semua ring luar Natural Earth sebagai daftar titik (bujur, lintang)."""
    j = json.load(open(path))
    sc, tr = np.array(j["transform"]["scale"]), np.array(j["transform"]["translate"])
    arcs = [np.cumsum(np.array(a, float), 0) * sc + tr for a in j["arcs"]]

    def ring(r):
        out = []
        for i in r:
            a = arcs[i] if i >= 0 else arcs[~i][::-1]
            out.append(a if not out else a[1:])
        return np.concatenate(out)
    res = []
    for g in j["objects"]["land"]["geometries"]:
        for p in ([g["arcs"]] if g["type"] == "Polygon" else g["arcs"]):
            r = ring(p[0])
            if r[:, 0].max() > 93 and r[:, 0].min() < 142 and r[:, 1].max() > -12 and r[:, 1].min() < 9:
                res.append(r)
    return res


def to_px(g, lon, lat):
    _, _, (a, b), (x, y), (sx, sy) = next(q for q in GROUPS if q[0] == g)
    return np.stack([x + (np.asarray(lon, float) - a) * sx, y - (np.asarray(lat, float) - b) * sy], -1)


def land_mask(rings, ss=2):
    m = np.zeros((H * ss, W * ss), np.uint8)
    only = {}
    for g, (x0, x1, y0, y1), (a, b), (px, py), (sx, sy) in GROUPS:
        lay = np.zeros_like(m)
        for r in rings:
            if r[:, 0].max() < x0 or r[:, 0].min() > x1 or r[:, 1].max() < y0 or r[:, 1].min() > y1:
                continue
            if g == "kalimantan" and len(r) < 400 and r[:, 0].min() > 115.7 and r[:, 1].max() < -2.9:
                continue            # tempat Saranjana
            if g == "kalimantan" and r[:, 0].min() > 118.5 and r[:, 1].max() < 2.5:
                continue            # Sulawesi punya gugus sendiri
            q = np.stack([px + (r[:, 0] - a) * sx, py - (r[:, 1] - b) * sy], 1) * ss
            cv2.fillPoly(lay, [np.clip(q, -30000, 30000).round().astype(np.int32)], 255, cv2.LINE_AA)
        box = np.zeros_like(m)
        p, q = (px + (x0 - a) * sx) * ss, (px + (x1 - a) * sx) * ss
        u, v = (py - (y1 - b) * sy) * ss, (py - (y0 - b) * sy) * ss
        cv2.rectangle(box, (int(p), int(u)), (int(q), int(v)), 255, -1)
        lay = np.minimum(lay, box)
        only[g] = np.maximum(only.get(g, 0), lay)
        m = np.maximum(m, lay)
    down = lambda a: cv2.resize(a, (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    return down(m), {k: down(v) for k, v in only.items()}


def terrain(land):
    """Tanah: dataran hijau, hutan, dan deretan gunung dengan bayangan bukit."""
    di = cv2.distanceTransform((land > 0.5).astype(np.uint8), cv2.DIST_L2, 5)
    e = noise(H, W, 170, 3) * 0.16 + noise(H, W, 40, 4) * 0.13 + noise(H, W, 12, 5) * 0.06
    rng = np.random.default_rng(4)
    for g, pts, amp in RANGES:
        line = np.zeros((H, W), np.uint8)
        q = to_px(g, *zip(*pts))
        cv2.polylines(line, [q.round().astype(np.int32)], False, 255, 2)
        d = cv2.distanceTransform(255 - line, cv2.DIST_L2, 5)
        s = 46 if g != "java" else 34
        e += amp * np.exp(-(d / s) ** 2) * (0.62 + 0.55 * noise(H, W, 30, 9))
        for i in range(len(q) - 1):                                        # kerucut gunung api
            for _ in range(2):
                c = q[i] + (q[i + 1] - q[i]) * rng.random() + rng.normal(size=2) * 9
                Y, X = np.ogrid[0:H, 0:W]
                r = np.sqrt((X - c[0]) ** 2 + (Y - c[1]) ** 2)
                e += amp * 0.9 * np.clip(1 - r / rng.uniform(20, 34), 0, 1) ** 1.5
    e *= np.clip(di / 26, 0, 1)
    f = cv2.GaussianBlur(e.astype(np.float32), (0, 0), 1.5)
    gy, gx = np.gradient(f)
    g = noise(H, W, 46, 31)
    col = np.array([66, 132, 104], np.float32) + (g * 20)[..., None] * np.array([0.5, 1.0, 0.9], np.float32)
    wood = np.clip(noise(H, W, 90, 33) * 2.2 + 0.5, 0, 1)[..., None]
    col = col * (1 - wood) + (np.array([48, 98, 62], np.float32) + (noise(H, W, 7, 34) * 20)[..., None]) * wood
    rock = np.clip((f - 0.42) * 3.4, 0, 1)[..., None]
    col = col * (1 - rock) + (np.array([104, 124, 132], np.float32) + (noise(H, W, 9, 35) * 16)[..., None]) * rock
    top = np.clip((f - 1.05) * 5, 0, 1)[..., None]
    col = col * (1 - top) + np.array([206, 212, 216], np.float32) * top
    col += ((-gx - gy) * 760)[..., None]
    sand = np.clip(1 - (di + noise(H, W, 30, 36) * 4) / 9, 0, 1)[..., None]
    return col * (1 - sand) + np.array([156, 206, 228], np.float32) * sand, di


def put_floor(out, core, n, meta, land):
    """Tumpangkan area-area lantai; batas area dan batas lantai melebur halus."""
    g, lon, lat, wr = FLOORS[n]
    cx, cy = to_px(g, lon, lat)
    hr = wr * 1012 / 1500
    Y, X = np.mgrid[0:H, 0:W].astype(np.float32)
    nx, ny = noise(H, W, 70, n * 5 + 1) * 26, noise(H, W, 70, n * 5 + 2) * 26
    ids = list(meta["floors"][str(n)])
    D, S = [], []
    for i in ids:
        u, v, hw, hh = meta["floors"][str(n)][i]
        ax, ay = cx + (u - 0.5) * wr, cy + (v - 0.5) * hr
        rx, ry = hw * wr, hh * hr
        D.append(((np.abs(X + nx - ax) / rx) ** 2.4 + (np.abs(Y + ny - ay) / ry) ** 2.4) ** (1 / 2.4))
        im = cv2.imread(f"{OUT}/{i}.webp")
        im = cv2.resize(im, (max(8, int(rx * 2)), max(8, int(ry * 2))), interpolation=cv2.INTER_AREA)
        S.append(cv2.remap(im, (X - ax + im.shape[1] / 2).astype(np.float32), (Y - ay + im.shape[0] / 2).astype(np.float32), cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101).astype(np.float32))
    D = np.stack(D)
    dm = D.min(0)
    w = np.exp(-(D - dm) * 3.6)
    w /= w.sum(0)
    img = sum(s * k[..., None] for s, k in zip(S, w))
    a = np.clip((1.42 - dm) / 0.62, 0, 1)
    a = a * a * (3 - 2 * a) * 0.90
    a = (cv2.GaussianBlur(a, (0, 0), 10) * np.clip(cv2.GaussianBlur(land, (0, 0), 3) * 1.4 - 0.4, 0, 1))[..., None]
    out[:] = out * (1 - a) + img * a
    core[:] = np.maximum(core, a[..., 0])
    return [cx / W, cy / H, wr / W / 2, hr / H / 2]


def water(land):
    """Laut: dangkal kehijauan dekat pantai, biru di tengah, satu garis buih tipis."""
    d = cv2.distanceTransform((land < 0.5).astype(np.uint8), cv2.DIST_L2, 5)
    n = noise(H, W, 220, 77)
    t = np.clip(d / 150 + n * 0.16, 0, 1)[..., None]
    s = np.array([150, 150, 70], np.float32) * (1 - t) ** 2 + np.array([104, 68, 26], np.float32) * (1 - (1 - t) ** 2)
    s += (noise(H, W, 34, 78) * 6 + noise(H, W, 9, 79) * 3)[..., None]
    f = np.exp(-((d - 4.5) / 2.2) ** 2) * (0.55 + 0.6 * noise(H, W, 26, 80)) + 0.22 * np.exp(-((d - 13) / 3.0) ** 2)
    return s + np.clip(f, 0, 1)[..., None] * 80


class Ink:
    """Kanvas kecil untuk melukis bangunan: poligon halus di atas lapis transparan."""
    def __init__(self, w, h, ss=3):
        self.w, self.h, self.s = w, h, ss
        self.c = np.zeros((h * ss, w * ss, 3), np.float32)
        self.a = np.zeros((h * ss, w * ss), np.float32)

    def fill(self, p, c, a=1.0, lit=False, clip=None):
        p = np.array(p, float)
        m = np.zeros(self.a.shape, np.uint8)
        cv2.fillPoly(m, [(p * self.s).round().astype(np.int32)], 255, cv2.LINE_AA)
        k = m.astype(np.float32) / 255 * a
        if clip is not None:
            k = k * clip
        c = np.array(c, np.float32)
        if lit:                      # sisi kiri terang, kanan gelap
            x0, x1 = p[:, 0].min() * self.s, p[:, 0].max() * self.s
            sh = 1.18 - 0.62 * np.clip((np.arange(self.w * self.s) - x0) / max(x1 - x0, 1), 0, 1)
            c = c * sh[None, :, None]
        self.c = self.c * (1 - k[..., None]) + c * k[..., None]
        self.a = np.maximum(self.a, k)

    def oval(self, x, y, a, b, c, **k):
        t = np.linspace(0, 2 * np.pi, 60, endpoint=False)
        self.fill(np.stack([x + np.cos(t) * a, y + np.sin(t) * b], 1), c, **k)

    def done(self):
        f = lambda q: cv2.resize(q, (self.w, self.h), interpolation=cv2.INTER_AREA)
        return f(self.c), f(self.a)[..., None]


def candi(k, x, y, s, body, roof, tip, n=4):
    """Candi bertingkat kecil dengan atap tumpang dan puncak runcing."""
    for i in range(n):
        b = 30 * s * (1 - i * 0.84 / n)
        k.fill([(x - b, y), (x + b, y), (x + b * 0.9, y - 15 * s), (x - b * 0.9, y - 15 * s)], body, lit=True)
        k.fill([(x - b * 1.16, y - 12 * s), (x + b * 1.16, y - 12 * s), (x + b * 0.68, y - 20 * s), (x - b * 0.68, y - 20 * s)], roof, lit=True)
        y -= 18 * s
    k.fill([(x - 6 * s, y), (x + 6 * s, y), (x, y - 36 * s)], tip)


def cloud(box, X, Y, puffs, rng):
    edge = np.clip(np.minimum(X, X.max() - X) / 40, 0, 1)[..., None]
    for cx, cy, sx, n, al in puffs:
        for _ in range(n):
            c, d, r = cx + rng.normal() * sx * 0.55, cy + rng.normal() * 8, rng.uniform(10, 24)
            p = np.exp(-(((X - c) / (r * 1.5)) ** 2 + ((Y - d) / (r * 0.72)) ** 2))[..., None] * al * edge
            box[:] = box * (1 - p) + np.array([250, 247, 242], np.float32) * (1.0 - 0.10 * (Y[..., None] - d > 4)) * p


def tower(img):
    """Nirwana: gunung di pusat Kalimantan, di atasnya Kota Melayang, dan menara candi 100 tingkat menjulang dari kota itu."""
    w, h = 420, 560
    k = Ink(w, h)
    cx = w / 2
    # batu pulau melayang meruncing ke bawah
    rng = np.random.default_rng(5)
    y = 330.0
    R = 138.0
    low = [(cx - R, y)] + [(cx - R + 2 * R * i / 14, y + (1 - abs(i / 7 - 1)) ** 0.75 * 96 * rng.uniform(0.72, 1.1) + 6) for i in range(1, 14)] + [(cx + R, y)]
    k.fill(low, (92, 104, 122), lit=True)
    for i in range(16):                                            # urat batu
        x = cx + rng.uniform(-0.8, 0.8) * R
        L = (1 - abs(x - cx) / R) * 70
        k.fill([(x - 3, y + 4), (x + 3, y + 4), (x + rng.uniform(-3, 3), y + 4 + L)], (66, 76, 92), 0.55)
    k.oval(cx, y, R, 27, (66, 140, 96))
    k.oval(cx, y - 2, R * 0.90, 21, (150, 176, 186))
    for x in (-112, -78, 86, 118):                                 # air terjun dari tepi pulau
        q = 78 + rng.uniform(-10, 24)
        k.fill([(cx + x - 2.6, y + 8), (cx + x + 2.6, y + 8), (cx + x + 4.5, y + q), (cx + x - 4.5, y + q)], (250, 244, 226), 0.75)
    gold, tile, tip = (92, 176, 226), (120, 92, 66), (150, 226, 255)
    for x, yy, s in ((-112, -4, 0.50), (112, -4, 0.50), (-88, -12, 0.62), (88, -12, 0.62), (-62, 2, 0.60), (62, 2, 0.60), (-46, -14, 0.9), (46, -14, 0.9)):
        candi(k, cx + x, y + yy, s, (196, 210, 222), tile if abs(x) != 46 else (60, 130, 196), tip)
    # menara: badan berundak rapat, tiap 10 tingkat satu pelataran emas
    yy, r = y + 2.0, 39.0
    for i in range(40):
        hh = 6.4 - i * 0.045
        k.fill([(cx - r, yy), (cx + r, yy), (cx + r * 0.985, yy - hh), (cx - r * 0.985, yy - hh)], (134, 166, 196) if i % 2 else (112, 146, 180), lit=True)
        o = 1.20 if i % 4 == 0 else 1.10
        k.fill([(cx - r * o, yy - hh + 2.2), (cx + r * o, yy - hh + 2.2), (cx + r * 0.95, yy - hh - 0.8), (cx - r * 0.95, yy - hh - 0.8)], gold if i % 4 == 0 else (84, 70, 58), lit=True)
        for q in range(-2, 3):
            k.fill([(cx + q * r * 0.36 - 1.0, yy - 1.2), (cx + q * r * 0.36 + 1.0, yy - 1.2), (cx + q * r * 0.36 + 1.0, yy - hh + 2.4), (cx + q * r * 0.36 - 1.0, yy - hh + 2.4)], (120, 214, 255), 0.85)
        yy -= hh
        r *= 0.974
    k.oval(cx, yy - 7, r * 0.80, 10, gold)                          # stupa puncak
    k.fill([(cx - 4, yy - 14), (cx + 4, yy - 14), (cx, yy - 52)], tip)
    c, a = k.done()
    x0, y0 = SKY[0] - w // 2, SKY[1] - 330
    Y, X = np.mgrid[0:h, 0:w].astype(np.float32)
    top = max(0, -y0)
    box = img[y0 + top:y0 + h, x0:x0 + w].copy()
    X, Y, c, a = X[top:], Y[top:], c[top:], a[top:]
    sh = np.exp(-(((X - cx - 20) / 120) ** 2 + ((Y - 500) / 24) ** 2) * 1.2)[..., None]
    box *= (1 - 0.34 * sh)
    beam = np.exp(-((X - cx) / (5 + (Y - 420).clip(0) * 0.10)) ** 2) * np.clip((Y - 405) / 20, 0, 1) * np.clip((500 - Y) / 26, 0, 1)
    box[:] = box * (1 - beam[..., None] * 0.6) + np.array([220, 250, 255], np.float32) * beam[..., None] * 0.6     # jalan cahaya dari puncak gunung
    gl = np.exp(-(((X - cx) / 125) ** 2 + ((Y - 210) / 135) ** 2) * 1.5)
    gl = (np.clip(gl - 0.04, 0, 1) * 0.50)[..., None]
    box[:] = box * (1 - gl) + np.array([186, 232, 255], np.float32) * gl
    cloud(box, X, Y, [(cx, 372, 190, 46, 0.30)], np.random.default_rng(8))
    box[:] = box * (1 - a) + c * a
    cloud(box, X, Y, [(cx - 70, 356, 110, 20, 0.34), (cx + 80, 362, 110, 20, 0.34), (cx + 10, 190, 80, 7, 0.22)], np.random.default_rng(9))
    img[y0 + top:y0 + h, x0:x0 + w] = box


def sea_palace(img):
    """Istana Laut Selatan: kompleks istana yang tampak samar di bawah permukaan laut."""
    w, h = 420, 190
    k = Ink(w, h)
    k.oval(w / 2, 150, 150, 24, (96, 118, 60))
    for x, y, s in ((-118, 146, 0.55), (118, 146, 0.55), (-82, 150, 0.8), (82, 150, 0.8), (-44, 154, 1.05), (44, 154, 1.05), (0, 158, 1.55)):
        candi(k, w / 2 + x, y, s, (196, 206, 120), (120, 190, 190), (200, 255, 250))
    c, a = k.done()
    c, a = cv2.GaussianBlur(c, (0, 0), 0.9), cv2.GaussianBlur(a, (0, 0), 0.9)[..., None]
    x0, y0 = SEA[0] - w // 2, SEA[1] - 110
    h = min(h, H - y0)
    box = img[y0:y0 + h, x0:x0 + w]
    Y, X = np.mgrid[0:h, 0:w].astype(np.float32)
    g = np.exp(-(((X - w / 2) / 150) ** 2 + ((Y - 105) / 62) ** 2) ** 1.5)[..., None] * 0.55
    box[:] = box * (1 - g) + np.array([150, 158, 44], np.float32) * g
    box[:] = box * (1 - a[:h] * 0.55) + c[:h] * a[:h] * 0.55
    for i in range(5):                          # riak di permukaan
        y = 40 + i * 30 + 5 * np.sin(X[0] / 26 + i * 2)
        r = np.exp(-((Y - y[None, :]) / 1.3) ** 2) * np.exp(-((X - w / 2) / 130) ** 2)
        box += (r * 42)[..., None]


def saranjana(img):
    """Saranjana: pulau kecil dengan kota modern bercahaya."""
    w, h = 300, 250
    ink = Ink(w, h)
    fill = ink.fill
    rng = np.random.default_rng(12)
    t = np.linspace(0, 2 * np.pi, 120, endpoint=False)
    rad = 1 + 0.10 * np.sin(3 * t + 1) + 0.06 * np.sin(5 * t) + 0.03 * np.sin(11 * t + 2)
    ring = lambda s, dy=0: np.stack([w / 2 + np.cos(t) * rad * 112 * s, 158 + dy + np.sin(t) * rad * 56 * s], 1)
    fill(ring(1.0), (158, 210, 232))
    fill(ring(0.93), (74, 148, 104))
    fill(ring(0.74), (186, 192, 196))
    town = np.zeros(ink.a.shape, np.uint8)
    cv2.fillPoly(town, [(ring(0.74) * ink.s).round().astype(np.int32)], 1)
    for k in range(-3, 4):                      # jalan
        fill([(w / 2 + k * 24 - 60, 158 + 30), (w / 2 + k * 24 - 56, 158 + 30), (w / 2 + k * 24 + 62, 158 - 30), (w / 2 + k * 24 + 58, 158 - 30)], (150, 156, 162), 0.7, clip=town)
    T = []
    for _ in range(64):
        a, r = rng.uniform(0, 2 * np.pi), np.sqrt(rng.random()) * 0.72
        T.append((w / 2 + np.cos(a) * r * 108, 158 + np.sin(a) * r * 50, r))
    T.append((w / 2, 156, -0.35))
    for x, y, r in sorted(T, key=lambda q: q[1]):
        hh = (1 - r) ** 1.5 * 96 + rng.uniform(10, 22)
        bw = rng.uniform(4.0, 7.0) + (3 if r < 0 else 0)
        c = np.array([[222, 206, 176], [232, 226, 214], [206, 178, 138], [190, 214, 236]][rng.integers(4)], float)
        fill([(x - bw, y), (x, y + bw * 0.5), (x, y + bw * 0.5 - hh), (x - bw, y - hh)], c * 1.02)
        fill([(x, y + bw * 0.5), (x + bw, y), (x + bw, y - hh), (x, y + bw * 0.5 - hh)], c * 0.70)
        fill([(x - bw, y - hh), (x, y - hh - bw * 0.5), (x + bw, y - hh), (x, y - hh + bw * 0.5)], np.minimum(c * 1.15, 255))
        for q in np.arange(6, hh - 4, 5.0):     # baris jendela
            fill([(x - bw * 0.85, y - q + 0.4), (x - bw * 0.12, y + bw * 0.38 - q), (x - bw * 0.12, y + bw * 0.38 - q - 1.9), (x - bw * 0.85, y - q - 1.5)], (150, 120, 70), 0.75)
            fill([(x + bw * 0.12, y + bw * 0.38 - q), (x + bw * 0.85, y - q + 0.4), (x + bw * 0.85, y - q - 1.5), (x + bw * 0.12, y + bw * 0.38 - q - 1.9)], (120, 210, 250), 0.65)
        if r < 0:
            fill([(x - 2, y - hh), (x + 2, y - hh), (x, y - hh - 34)], (200, 236, 255))
    lay, a = ink.done()
    x0, y0 = SARAN[0] - w // 2, SARAN[1] - 158
    box = img[y0:y0 + h, x0:x0 + w]
    Y, X = np.mgrid[0:h, 0:w].astype(np.float32)
    sh = np.exp(-(((X - w / 2) / 140) ** 2 + ((Y - 160) / 74) ** 2) ** 2)[..., None]
    box[:] = box * (1 - sh * 0.75) + np.array([196, 196, 96], np.float32) * sh * 0.75      # perairan dangkal
    box[:] = box * (1 - a) + lay * a


def main(path):
    with open(f"{OUT}/maps.json", encoding="utf-8") as f:
        meta = json.load(f)
    land, only = land_mask(lands(path))
    out, di = terrain(land)
    core = np.zeros((H, W), np.float32)
    reg = {n: put_floor(out, core, n, meta, only[FLOORS[n][0]]) for n in FLOORS}
    s = water(land)
    # paparan Sunda dan perairan dangkal di antara pulau tampak lebih terang, palung selatan lebih gelap
    shelf = cv2.GaussianBlur(land, (0, 0), 95)
    shelf = np.clip(shelf * 2.1 - 0.12, 0, 0.75)
    Y, X = np.mgrid[0:H, 0:W].astype(np.float32)
    north = np.clip((1180 - Y + noise(H, W, 300, 51) * 60) / 160, 0, 1) * np.clip((2150 - X) / 400, 0, 1)
    k = (shelf * north)[..., None] * 0.55
    s = s * (1 - k) + np.array([158, 150, 66], np.float32) * k
    deep = (np.clip((Y - 1250) / 260, 0, 1) * 0.45)[..., None]
    s = s * (1 - deep) + np.array([74, 52, 12], np.float32) * deep
    sh = cv2.GaussianBlur(np.roll(np.roll(land, 10, 0), 6, 1), (0, 0), 7)
    s *= (1 - 0.36 * sh[..., None])
    img = out * land[..., None] + s * (1 - land[..., None])
    sea_palace(img)
    tower(img)
    saranjana(img)
    # bingkai peta lama: tepi sedikit menggelap, warna agak hangat
    vg = np.clip(1 - ((X / W - 0.5) ** 2 * 1.1 + (Y / H - 0.5) ** 2 * 0.9), 0.55, 1)[..., None]
    img = np.clip(img * vg * np.array([0.95, 1.0, 1.03], np.float32), 0, 255).astype(np.uint8)
    cv2.imwrite(f"{OUT}/world.webp", img, [cv2.IMWRITE_WEBP_QUALITY, 84])
    # letak kota dan area; yang jatuh di laut ditarik ke daratan
    pts = {}
    inner = cv2.erode((land > 0.5).astype(np.uint8), np.ones((9, 9), np.uint8))
    for n, r in reg.items():
        for i, q in meta["floors"][str(n)].items():
            p = np.array([r[0] + (q[0] - 0.5) * 2 * r[2], r[1] + (q[1] - 0.5) * 2 * r[3]])
            c = np.array(r[:2])
            for _ in range(60):
                x, y = int(p[0] * W), int(p[1] * H)
                if inner[min(max(y, 0), H - 1), min(max(x, 0), W - 1)]:
                    break
                p = p + (c - p) * 0.05
            pts[i] = [round(float(p[0]), 4), round(float(p[1]), 4)]
    at = lambda p: [round(p[0] / W, 4), round(p[1] / H, 4)]
    old = lambda g, x, y: at(to_px(g, x, y))
    meta["world"] = {"floors": {str(n): [round(float(v), 4) for v in r] for n, r in reg.items()}, "pts": pts, "sea": at(SEA), "sky": at(SKY), "saranjana": at(SARAN),
                     "names": [["SWARNADWIPA", *old("sumatra", 99.6, 1.9), 47], ["TANJUNGNAGARA", *old("kalimantan", 115.0, -0.35), 0], ["JAWADWIPA", *at((1010, 1290)), 12], ["SULAWESI", *old("sulawesi", 120.6, -2.5), 0], ["SUNDA", *at((1010, 640)), 0]]}
    with open(f"{OUT}/maps.json", "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, separators=(",", ":"))
    print("world.webp", os.path.getsize(f"{OUT}/world.webp") // 1024, "KB")


if __name__ == "__main__":
    main(sys.argv[1])
