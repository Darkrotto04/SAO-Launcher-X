#!/usr/bin/env python3
"""Pohon, semak, dan batu untuk dunia 3D (hasilnya di-commit di godot/nature).

Semua bentuk dibuat dari kode: batang bercabang, kartu gugus daun, cemara, dan batu besar.
Tiap pohon punya versi dekat dan versi jauh ("_far") yang jauh lebih ringan.
Warna titik: r = variasi warna, g = gelap di dalam mahkota (AO), b = ayunan angin.

Pakai: python3 tools/make_nature.py
"""
import json
import math
import os
import struct

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "godot", "nature")
UP = np.array([0.0, 1.0, 0.0])


def norm(v):
    return v / max(1e-9, float(np.linalg.norm(v)))


class Mesh:
    def __init__(self):
        self.v, self.n, self.uv, self.c, self.i = [], [], [], [], []

    def add(self, v, n, uv, c, idx):
        base = len(self.v)
        self.v += [tuple(map(float, x)) for x in v]
        self.n += [tuple(map(float, x)) for x in n]
        self.uv += [tuple(map(float, x)) for x in uv]
        self.c += [tuple(map(float, x)) for x in c]
        self.i += [int(base + k) for k in idx]


def tube(m: Mesh, pts, radii, seg, sway):
    """Tabung meruncing mengikuti titik-titik."""
    pts = [np.asarray(p, float) for p in pts]
    ref = np.array([1.0, 0.0, 0.0])
    vs, ns, uvs, cs = [], [], [], []
    length = 0.0
    for k, p in enumerate(pts):
        d = norm(pts[min(k + 1, len(pts) - 1)] - pts[max(k - 1, 0)])
        a = norm(ref - d * float(ref @ d))
        b = np.cross(d, a)
        ref = a
        if k:
            length += float(np.linalg.norm(p - pts[k - 1]))
        for s in range(seg + 1):
            t = s / seg * math.tau
            o = a * math.cos(t) + b * math.sin(t)
            vs.append(p + o * radii[k])
            ns.append(o)
            uvs.append((s / seg * max(1, round(radii[0] * 5)), length * 0.45))
            cs.append((0.5, 1.0, sway * k / len(pts), 1.0))
    idx = []
    w = seg + 1
    for k in range(len(pts) - 1):
        for s in range(seg):
            a0 = k * w + s
            idx += [a0, a0 + w, a0 + 1, a0 + 1, a0 + w, a0 + w + 1]
    m.add(vs, ns, uvs, cs, idx)


def bent(rng, start, d, length, n, wobble, lift=0.0):
    pts = [np.asarray(start, float)]
    d = norm(np.asarray(d, float))
    for _ in range(n):
        d = norm(d + rng.normal(0, wobble, 3) + UP * lift)
        pts.append(pts[-1] + d * length / n)
    return pts


def card(m: Mesh, pos, size, center, crown, rng, face=None, uv=(0, 0, 1, 1)):
    """Kartu gugus daun; normal keluar dari pusat mahkota supaya bayangannya lembut."""
    pos = np.asarray(pos, float)
    out = norm(pos - center)
    face = norm((face if face is not None else out) + rng.normal(0, 0.45, 3))
    r = norm(np.cross(UP if abs(face[1]) < 0.95 else np.array([1.0, 0, 0]), face))
    u = np.cross(face, r)
    t = rng.uniform(-0.7, 0.7)
    r, u = r * math.cos(t) + u * math.sin(t), u * math.cos(t) - r * math.sin(t)
    depth = min(1.0, float(np.linalg.norm((pos - center) / crown)))
    ao = 0.35 + 0.65 * depth ** 2
    ao *= 0.75 + 0.25 * min(1.0, max(0.0, (pos[1] - center[1]) / crown[1] * 0.5 + 0.6))
    tint = rng.uniform(0, 1)
    h = size * 0.5
    v = [pos - r * h - u * h, pos + r * h - u * h, pos + r * h + u * h, pos - r * h + u * h]
    n = [norm(out * 0.8 + norm(q - center) * 0.5 + face * 0.15) for q in v]
    a, b, c, d = uv
    m.add(v, n, [(a, d), (c, d), (c, b), (a, b)], [(tint, ao, 0.7 + 0.3 * tint, 1)] * 4, [0, 1, 2, 0, 2, 3])


def broad(seed, height=7.6, crown_r=3.3, trunk=0.34, limbs=6, cards=430, csize=1.5, far=False, base=0.42):
    rng = np.random.default_rng(seed)
    bark, leaf = Mesh(), Mesh()
    seg = 5 if far else 9
    tr = bent(rng, (0, -0.3, 0), (rng.normal(0, .06), 1, rng.normal(0, .06)), height * 0.72, 4 if far else 7, 0.07, 0.05)
    rad = [trunk * (1.55 if k == 0 else 1.0) * (1 - 0.72 * k / (len(tr) - 1)) for k in range(len(tr))]
    tube(bark, tr, rad, seg, 0.0)
    if not far:
        for k in range(5):   # akar
            a = k / 5 * math.tau + rng.uniform(-.3, .3)
            d = np.array([math.cos(a), 0, math.sin(a)])
            tube(bark, [d * trunk * 0.5 + UP * 0.55, d * trunk * 1.5 + UP * 0.12, d * trunk * 2.6 - UP * 0.2], [trunk * .45, trunk * .3, .04], 5, 0)
    center = np.array([tr[-1][0], height * (base + 1) * 0.5, tr[-1][2]])
    crown = np.array([crown_r, height * (1 - base) * 0.56, crown_r])
    tips = []
    for k in range(limbs):
        a = k / limbs * math.tau + rng.uniform(-.35, .35)
        t = rng.uniform(0.5, 0.95)
        q = t * (len(tr) - 1)
        s = tr[int(q)] * (1 - q % 1) + tr[min(int(q) + 1, len(tr) - 1)] * (q % 1)
        d = np.array([math.cos(a), rng.uniform(.35, .9), math.sin(a)])
        ln = crown_r * rng.uniform(.75, 1.0)
        lp = bent(rng, s, d, ln, 2 if far else 4, .16, .08)
        r0 = trunk * (1 - .72 * t) * .62
        tube(bark, lp, [r0 * (1 - .8 * j / (len(lp) - 1)) for j in range(len(lp))], 4 if far else 6, .25)
        tips.append(lp[-1])
        if not far:
            for _ in range(3):
                j = rng.integers(1, len(lp) - 1)
                d2 = norm(d + rng.normal(0, .6, 3))
                sp = bent(rng, lp[j], d2, ln * .55, 3, .2, .1)
                tube(bark, sp, [r0 * .4, r0 * .28, r0 * .16, .012], 4, .4)
                tips.append(sp[-1])
    # gumpalan daun: beberapa pusat supaya mahkota berlekuk, bukan bola
    lobes = [center + (p - center) * .92 for p in tips] + [center + UP * crown[1] * .55]
    n = int(cards * (.2 if far else 1.0))
    for k in range(n):
        lb = lobes[rng.integers(0, len(lobes))]
        q = lb + rng.normal(0, 1, 3) * np.array([.62, .5, .62]) * crown_r * .36
        e = (q - center) / (crown * 1.12)
        ln = float(np.linalg.norm(e))
        if ln > 1:
            q = center + (q - center) / ln
        card(leaf, q, csize * rng.uniform(.75, 1.2) * (1.9 if far else 1.0), center, crown, rng)
    return bark, leaf


def pine(seed, height=9.0, r=2.5, whorls=13, far=False):
    rng = np.random.default_rng(seed)
    bark, leaf = Mesh(), Mesh()
    tr = bent(rng, (0, -0.3, 0), (0, 1, 0), height, 3 if far else 6, .02, .1)
    tube(bark, tr, [.3 * (1.4 if k == 0 else 1) * (1 - .93 * k / (len(tr) - 1)) for k in range(len(tr))], 5 if far else 8, 0)
    W = 7 if far else whorls
    for w in range(W):
        t = w / (W - 1)
        y = height * (.16 + .8 * t)
        rr = r * (1 - t) ** .85 + .28
        k_n = (5 if far else 8) if t < .75 else 5
        for k in range(k_n):
            a = k / k_n * math.tau + w * .7 + rng.uniform(-.2, .2)
            d = np.array([math.cos(a), 0, math.sin(a)])
            side = np.array([-math.sin(a), 0, math.cos(a)])
            ln = rr * rng.uniform(.85, 1.12)
            wd = (ln * .46 + .18) * (1.35 if far else 1.0)
            droop = .16 + .34 * (1 - t)
            p0 = UP * (y + .1)
            p1 = d * ln * .55 + UP * (y - ln * droop * .35)
            p2 = d * ln + UP * (y - ln * droop + ln * .05)
            tint = rng.uniform(0, 1)
            vs, ns, uv, cs = [], [], [], []
            rows = [(p0, .0, .55), (p1, .55, .8), (p2, 1., 1.)] if not far else [(p0, 0., .55), (p2, 1., 1.)]
            for p, v, ao in rows:
                for s in (-1, 0, 1):
                    fold = -abs(s) * wd * .32
                    vs.append(p + side * s * wd + UP * fold)
                    ns.append(norm(UP * .8 + d * .7 + side * s * .5))
                    uv.append((.5 + s * .5, 1 - v))
                    cs.append((tint, ao, .3 + .5 * v, 1))
            idx = []
            for q in range(len(rows) - 1):
                for s in range(2):
                    b = q * 3 + s
                    idx += [b, b + 1, b + 3, b + 1, b + 4, b + 3]
            leaf.add(vs, ns, uv, cs, idx)
    return bark, leaf


def bush(seed, r=.9, cards=70):
    rng = np.random.default_rng(seed)
    leaf = Mesh()
    c = np.array([0, r * .35, 0])
    crown = np.array([r, r * .75, r])
    for _ in range(cards):
        d = norm(rng.normal(0, 1, 3))
        d[1] = abs(d[1]) * .9 - .1
        card(leaf, c + d * crown * rng.uniform(.5, .95), rng.uniform(.6, .9) * r * .95, c - UP * .3, crown, rng)
    return Mesh(), leaf


def palm(seed, height=7.0, fronds=13):
    rng = np.random.default_rng(seed)
    bark, leaf = Mesh(), Mesh()
    tr = bent(rng, (0, -0.3, 0), (.22, 1, .1), height, 8, .03, .06)
    tube(bark, tr, [.3 if k == 0 else .19 - .06 * k / 8 for k in range(9)], 8, 0)
    top = tr[-1]
    for k in range(fronds):
        a = k * 2.4 + rng.uniform(-.2, .2)
        d = np.array([math.cos(a), 0, math.sin(a)])
        side = np.array([-math.sin(a), 0, math.cos(a)])
        rise, ln, tint = rng.uniform(-.1, .75), rng.uniform(2.6, 3.3), rng.uniform(0, 1)
        vs, ns, uv, cs, idx = [], [], [], [], []
        for q in range(5):
            t = q / 4
            p = top + d * ln * (t - .12 * t * t) + UP * (rise * ln * t - (1.1 + rise * .7) * ln * .62 * t * t)
            for s in (-1, 0, 1):
                vs.append(p + side * s * .62 - UP * abs(s) * .26)
                ns.append(norm(UP + d * .5 * t + side * s * .5))
                uv.append((.5 + .5 * s, 1 - t))
                cs.append((tint, .6 + .4 * t, .2 + .6 * t, 1))
            if q:
                for s in range(2):
                    b = (q - 1) * 3 + s
                    idx += [b, b + 1, b + 3, b + 1, b + 4, b + 3]
        leaf.add(vs, ns, uv, cs, idx)
    return bark, leaf


def cypress(seed, height=6.6, r=.95, cards=150):
    rng = np.random.default_rng(seed)
    bark, leaf = Mesh(), Mesh()
    tube(bark, [(0, -.3, 0), (0, .5, 0), (0, height * .8, 0)], [.2, .15, .03], 6, 0)
    for _ in range(cards):
        t = rng.uniform(0, 1) ** .8
        w = r * (math.sin(min(1, t * 2.4 + .25) * math.pi / 2)) * (1 - t) ** .55
        a = rng.uniform(0, math.tau)
        d = np.array([math.cos(a), 0, math.sin(a)])
        y = .45 + t * (height - 1.1)
        p = d * w * rng.uniform(.65, 1) + UP * y
        side = np.array([-math.sin(a), 0, math.cos(a)])
        u = norm(UP + d * .22 + side * rng.uniform(-.25, .25))
        s, h = rng.uniform(.3, .45), rng.uniform(.9, 1.3)
        n = norm(d + UP * .25)
        tint, ao = rng.uniform(0, 1), .55 + .45 * t
        leaf.add([p - side * s, p + side * s, p + side * s + u * h, p - side * s + u * h], [n] * 4, [(0, 1), (1, 1), (1, 0), (0, 0)], [(tint, ao, .3 * t, 1)] * 4, [0, 1, 2, 0, 2, 3])
    return bark, leaf


def rock(seed, sub=3, squash=(1.0, .72, .9)):
    """Batu besar: bola ikosa dipotong bidang acak lalu diberi derau."""
    rng = np.random.default_rng(seed)
    g = (1 + 5 ** .5) / 2
    V = [norm(np.array(p, float)) for p in [(-1, g, 0), (1, g, 0), (-1, -g, 0), (1, -g, 0), (0, -1, g), (0, 1, g), (0, -1, -g), (0, 1, -g), (g, 0, -1), (g, 0, 1), (-g, 0, -1), (-g, 0, 1)]]
    F = [(0, 11, 5), (0, 5, 1), (0, 1, 7), (0, 7, 10), (0, 10, 11), (1, 5, 9), (5, 11, 4), (11, 10, 2), (10, 7, 6), (7, 1, 8), (3, 9, 4), (3, 4, 2), (3, 2, 6), (3, 6, 8), (3, 8, 9), (4, 9, 5), (2, 4, 11), (6, 2, 10), (8, 6, 7), (9, 8, 1)]
    for _ in range(sub):
        cache, nf = {}, []

        def mid(a, b):
            k = (min(a, b), max(a, b))
            if k not in cache:
                V.append(norm(V[a] + V[b]))
                cache[k] = len(V) - 1
            return cache[k]
        for a, b, c in F:
            x, y, z = mid(a, b), mid(b, c), mid(c, a)
            nf += [(a, x, z), (b, y, x), (c, z, y), (x, y, z)]
        F = nf
    P = np.array(V)
    planes = [(norm(rng.normal(0, 1, 3) * np.array([1, .8, 1])), rng.uniform(.58, .86)) for _ in range(11)]
    for n, d in planes:
        over = P @ n - d
        P -= np.outer(np.maximum(over, 0) * .93, n)
    for f, amp in ((2.3, .05), (5.1, .022), (10.0, .01)):
        ph = rng.uniform(0, 6, 3)
        P *= 1 + amp * (np.sin(P[:, [0]] * f + ph[0]) + np.sin(P[:, [1]] * f * 1.3 + ph[1]) + np.sin(P[:, [2]] * f * .9 + ph[2]))
    P *= np.array(squash)
    P[:, 1] -= P[:, 1].min() + .12
    N = np.zeros_like(P)
    Fa = np.array(F)
    fn = np.cross(P[Fa[:, 1]] - P[Fa[:, 0]], P[Fa[:, 2]] - P[Fa[:, 0]])
    for k in range(3):
        np.add.at(N, Fa[:, k], fn)
    N /= np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)
    m = Mesh()
    m.add(P, N, P[:, [0, 2]], [(1, 1, 1, 1)] * len(P), Fa[:, [0, 2, 1]].ravel())
    return m, Mesh()


def write_glb(path, items):
    j = {"asset": {"version": "2.0", "generator": "make_nature.py"}, "scene": 0, "scenes": [{"nodes": []}], "nodes": [], "meshes": [],
         "materials": [{"name": "bark"}, {"name": "leaf", "doubleSided": True}], "accessors": [], "bufferViews": [], "buffers": [{}]}
    blob = bytearray()

    def acc(arr, ctype, typ, target, minmax=False, normalized=False):
        while len(blob) % 4:
            blob.append(0)
        raw = arr.tobytes()
        j["bufferViews"].append({"buffer": 0, "byteOffset": len(blob), "byteLength": len(raw), "target": target})
        blob.extend(raw)
        a = {"bufferView": len(j["bufferViews"]) - 1, "componentType": ctype, "count": len(arr), "type": typ}
        if minmax:
            a["min"], a["max"] = arr.min(0).tolist(), arr.max(0).tolist()
        if normalized:
            a["normalized"] = True
        j["accessors"].append(a)
        return len(j["accessors"]) - 1

    for name, meshes in items:
        prims = []
        for mat, m in enumerate(meshes):
            if not m.i:
                continue
            prims.append({"material": mat, "indices": acc(np.array(m.i, np.uint32).reshape(-1, 1), 5125, "SCALAR", 34963), "attributes": {
                "POSITION": acc(np.array(m.v, np.float32), 5126, "VEC3", 34962, True),
                "NORMAL": acc(np.array(m.n, np.float32), 5126, "VEC3", 34962),
                "TEXCOORD_0": acc(np.array(m.uv, np.float32), 5126, "VEC2", 34962),
                "COLOR_0": acc((np.clip(np.array(m.c), 0, 1) * 255).astype(np.uint8), 5121, "VEC4", 34962, normalized=True)}})
        j["meshes"].append({"name": name, "primitives": prims})
        j["nodes"].append({"name": name, "mesh": len(j["meshes"]) - 1})
        j["scenes"][0]["nodes"].append(len(j["nodes"]) - 1)
        print(f"{name:14s} segitiga={sum(len(m.i) for m in meshes) // 3}")
    while len(blob) % 4:
        blob.append(0)
    j["buffers"][0]["byteLength"] = len(blob)
    js = json.dumps(j, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    with open(path, "wb") as f:
        f.write(struct.pack("<4sII", b"glTF", 2, 12 + 8 + len(js) + 8 + len(blob)))
        f.write(struct.pack("<I4s", len(js), b"JSON") + js + struct.pack("<I4s", len(blob), b"BIN\0") + bytes(blob))


def bleed(im):
    """Isi warna di luar tepi daun supaya mipmap tidak bergaris gelap."""
    a = np.asarray(im, np.float32)
    rgb, al = a[..., :3] * (a[..., 3:] / 255), a[..., 3:] / 255
    acc_c, acc_a = rgb.copy(), al.copy()
    for r in (2, 6, 16, 40):
        c = np.stack([np.asarray(Image.fromarray(rgb[..., k].clip(0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r)), np.float32) for k in range(3)], -1)
        w = np.asarray(Image.fromarray((al[..., 0] * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r)), np.float32)[..., None] / 255
        miss = acc_a < .5
        acc_c = np.where(miss & (w > .01), c, acc_c)
        acc_a = np.where(miss & (w > .01), w, acc_a)
    col = acc_c / np.maximum(acc_a, .01)
    return Image.fromarray(np.concatenate([col, al * 255], -1).clip(0, 255).astype(np.uint8), "RGBA")


def leaf_texture(path, size=512, ss=3):
    """Gugus daun lebar bertulang di ranting (abu-abu hangat, diwarnai shader)."""
    rng = np.random.default_rng(5)
    S = size * ss
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    leaves = []

    def twig(p, a, ln, w, depth):
        d = ImageDraw.Draw(im)
        n = 7
        q = np.array(p, float)
        for k in range(n):
            a += rng.normal(0, .09)
            q2 = q + np.array([math.cos(a), math.sin(a)]) * ln / n
            d.line([tuple(q), tuple(q2)], fill=(92, 76, 60, 255), width=max(2, int(w * (1 - k / n) + 2)))
            q = q2
            if k >= 1:
                for s in (-1, 1):
                    if depth and rng.random() < .55:
                        twig(q, a + s * rng.uniform(.5, 1.0), ln * rng.uniform(.35, .55), w * .5, depth - 1)
                    leaves.append((q.copy(), a + s * rng.uniform(.5, 1.25), rng.uniform(.07, .105) * S))
        leaves.append((q.copy(), a, .1 * S))

    for a0 in (-1.57, -2.25, -.9, -2.9, -.25, 1.3, 2.2):
        twig((S * .5, S * (.62)), a0 + rng.normal(0, .1), S * rng.uniform(.3, .4), S * .008, 1)
    rng.shuffle(leaves)
    for k, (p, a, ln) in enumerate(leaves):
        end = p + np.array([math.cos(a), math.sin(a)]) * ln
        if min(p.min(), end.min()) < S * .03 or max(p.max(), end.max()) > S * .97:
            continue
        lit = .55 + .45 * k / len(leaves)
        v = int(205 * lit * rng.uniform(.85, 1.12))
        warm = rng.uniform(.9, 1.08)
        dirv, sidev = np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])
        prof = [(0, 0), (.12, .1), (.3, .2), (.5, .225), (.7, .17), (.88, .075), (1, 0)]
        for sgn, sh in ((1, 1.0), (-1, .84)):
            pts = [tuple(p + dirv * ln * t) for t, _ in prof] + [tuple(p + dirv * ln * t + sidev * sgn * ln * w) for t, w in reversed(prof)]
            c = min(255, int(v * sh))
            ImageDraw.Draw(im).polygon(pts, fill=(min(255, int(c * warm)), c, int(c * .86), 255))
        d = ImageDraw.Draw(im)
        d.line([tuple(p), tuple(p + dirv * ln * .95)], fill=(min(255, v + 34),) * 2 + (int(v * .95), 255), width=max(1, ss))
        for t in (.25, .42, .6):
            for sgn in (1, -1):
                w = np.interp(t + .1, [q[0] for q in prof], [q[1] for q in prof]) * .85
                d.line([tuple(p + dirv * ln * t), tuple(p + dirv * ln * (t + .14) + sidev * sgn * ln * w)], fill=(min(255, v + 18), min(255, v + 18), v, 255), width=max(1, ss // 2))
    bleed(im.resize((size, size), Image.LANCZOS)).save(path, optimize=True)


def pine_texture(path, size=512, ss=3):
    """Ranting cemara berjarum: pangkal di bawah, ujung di atas."""
    rng = np.random.default_rng(9)
    S = size * ss
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    def needles(p, a, ln, w0, depth):
        d = ImageDraw.Draw(im)
        q = np.array(p, float)
        n = int(ln / (S * .0075))
        for k in range(n):
            t = k / n
            q = q + np.array([math.cos(a), math.sin(a)]) * ln / n
            for s in (-1, 1):
                b = a + s * rng.uniform(.5, .85)
                l2 = S * .058 * (1 - .45 * t) * rng.uniform(.75, 1.15)
                v = int(rng.uniform(95, 215) * (.75 + .25 * t))
                d.line([tuple(q), tuple(q + np.array([math.cos(b), math.sin(b)]) * l2)], fill=(int(v * .93), v, int(v * .9), 255), width=max(2, int(S * .0036)))
        d.line([tuple(p), tuple(q)], fill=(104, 84, 64, 255), width=max(2, int(w0)))

    base = np.array([S * .5, S * .985])
    for t in np.linspace(.05, .88, 13):
        y = S * (.985 - .93 * t)
        ln = S * .46 * (math.sin(min(1, t * 1.9 + .25) * math.pi / 2) * (1 - t) ** .6 + .08)
        for s in (-1, 1):
            needles((S * .5, y), -math.pi / 2 + s * rng.uniform(.8, .98), ln * 1.12, S * .005, 0)
    needles(base, -math.pi / 2, S * .93, S * .012, 0)
    bleed(im.resize((size, size), Image.LANCZOS)).save(path, optimize=True)


def main():
    os.makedirs(OUT, exist_ok=True)
    leaf_texture(os.path.join(OUT, "leaf.png"))
    pine_texture(os.path.join(OUT, "pine.png"))
    items = []
    for name, kw in {
        "broad_a": dict(seed=11), "broad_b": dict(seed=23, height=6.6, crown_r=3.5, limbs=7, base=.36),
        "tall_a": dict(seed=31, height=8.8, crown_r=2.1, trunk=.2, limbs=8, cards=300, csize=1.2, base=.34),
        "old_a": dict(seed=47, height=9.4, crown_r=4.2, trunk=.6, limbs=8, cards=560, csize=1.7, base=.42),
    }.items():
        items += [(name, broad(**kw)), (name + "_far", broad(far=True, **kw))]
    items.append(("giant", broad(seed=5, height=9.0, crown_r=4.6, trunk=.75, limbs=11, cards=2400, csize=.85, base=.4)))
    for name, kw in {"pine_a": dict(seed=3), "pine_b": dict(seed=8, height=7.4, r=2.9, whorls=11)}.items():
        items += [(name, pine(**kw)), (name + "_far", pine(far=True, **kw))]
    items += [("palm", palm(3)), ("cypress", cypress(4))]
    items += [("bush_a", bush(2)), ("bush_b", bush(4, 1.1, 85)), ("rock_a", rock(1)), ("rock_b", rock(2, squash=(1.2, .6, .85))), ("rock_c", rock(6, squash=(.8, 1.05, .75))), ("rock_s", rock(9, 2))]
    write_glb(os.path.join(OUT, "nature.glb"), items)


if __name__ == "__main__":
    main()
