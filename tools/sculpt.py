#!/usr/bin/env python3
"""Rincian permukaan monster: butiran 3D (bulu, sisik, kitin, kulit kayu, batu, ...) dan pemanggangan tekstur.

Bentuk monster dihitung dari SDF, jadi tekstur bisa dipanggang langsung dari rumusnya: tiap texel diproyeksikan ke
permukaan SDF, lalu dihitung warna, normal halus + butiran, kekasaran, dan bayangan celah (AO).
Dipakai oleh make_mobs.py.
"""
import numpy as np
from scipy.ndimage import distance_transform_edt, map_coordinates

_R = np.random.default_rng(7)
_N = _R.uniform(-1, 1, (64, 64, 64)).astype(np.float32)
_O = _R.uniform(0.1, 0.9, (32, 32, 32, 3)).astype(np.float32)


def val(P, f, seed=0):
    """Derau nilai halus 3D, kira-kira -1..1."""
    q = np.asarray(P, np.float32).reshape(-1, 3) * f + np.array([seed * 7.31 + 200, seed * 3.17 + 200, seed * 5.77 + 200], np.float32)
    i = np.floor(q)
    t = q - i
    q = i + t * t * (3 - 2 * t)
    return map_coordinates(_N, q.T, order=1, mode="grid-wrap").reshape(np.shape(P)[:-1])


def fbm(P, f, seed=0, n=4, gain=0.5):
    a, s, v = 1.0, 0.0, 0.0
    for i in range(n):
        v = v + a * val(P, f * 2.03 ** i, seed + i)
        s += a
        a *= gain
    return v / s


def ridge(P, f, seed=0, n=3):
    a, s, v = 1.0, 0.0, 0.0
    for i in range(n):
        v = v + a * (1 - 2 * np.abs(val(P, f * 2.1 ** i, seed + i)))
        s += a
        a *= 0.5
    return v / s


def cells(P, f, seed=0):
    """Sel Voronoi: jarak ke pusat terdekat F1, selisih F2-F1 (0 di tepi), dan nomor acak sel."""
    sh = np.shape(P)[:-1]
    q = np.asarray(P, np.float32).reshape(-1, 3) * f + seed * 11.7 + 100
    i = np.floor(q).astype(int)
    u = q - i
    f1 = np.full(len(q), 9.0, np.float32)
    f2 = np.full(len(q), 9.0, np.float32)
    idn = np.zeros(len(q), np.float32)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                c = (i + [dx, dy, dz]) & 31
                o = _O[c[:, 0], c[:, 1], c[:, 2]]
                d = np.sqrt((((np.array([dx, dy, dz]) + o - u)) ** 2).sum(1)).astype(np.float32)
                near = d < f1
                f2 = np.where(near, f1, np.minimum(f2, d))
                idn = np.where(near, o[:, 0] * 7.7 % 1.0, idn)
                f1 = np.where(near, d, f1)
    return f1.reshape(sh), (f2 - f1).reshape(sh), idn.reshape(sh)


def unit(v):
    return v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)


def back_flow(P, n):
    """Arah rebah bulu hewan berkaki empat: ke belakang dan turun; di kaki lurus ke bawah."""
    leg = np.clip((0.75 - P[:, 1]) * 4, 0, 1)[:, None]
    d = np.array([0, -0.55, -1.0]) * (1 - leg) + np.array([0, -1.0, -0.1]) * leg
    return unit(d - n * (d * n).sum(1, keepdims=True))


def down_flow(P, n):
    d = np.tile([0.0, -1.0, -0.15], (len(P), 1))
    return unit(d - n * (d * n).sum(1, keepdims=True))


# Tiap jenis: f(P, n, flow) -> (tinggi dalam meter, pengali warna, kekasaran)

def k_fur(P, n, flow, s=1.0):
    def lic(f, st, k):
        v = 0
        for i in range(k):
            v = v + val(P - flow * st * i, f, 3)
        return v / k * 2.0
    a = lic(95 / s, 0.011 * s, 9)
    b = lic(30 / s, 0.022 * s, 8)
    h = 0.55 * b + 0.45 * a
    return h * 0.010 * s, 1.0 + 0.34 * a + 0.30 * b, 0.93 - 0.05 * a


def k_skin(P, n, flow, s=1.0):
    f1, e, _ = cells(P + 0.02 * fbm(P, 9, 2, 2)[..., None], 34 / s, 1)
    w = np.clip(e * 3.0, 0, 1)
    r = ridge(P * np.array([1.0, 1.0, 1.0]), 7 / s, 5, 3)
    p = fbm(P, 60 / s, 8, 2)
    return (w * 0.0028 + np.clip(-r, 0, 1) * -0.007 + p * 0.0008) * s, (0.80 + 0.22 * w) * (1 + 0.16 * r + 0.10 * p), 0.62 - 0.12 * w


def k_wet(P, n, flow, s=1.0):
    h, c, r = k_skin(P, n, flow, s * 1.3)
    f1, e, i = cells(P, 15 / s, 4)
    wart = np.clip(1 - f1 * 2.4, 0, 1) * (i > 0.45)
    return h + wart ** 1.5 * 0.016 * s, c * (1 + 0.28 * wart), 0.30 + 0.16 * (1 - wart)


def k_scale(P, n, flow, s=1.0):
    f1, e, i = cells(P * np.array([1, 1, 0.8]), 20 / s, 2)
    dome = np.clip(1 - f1 * f1 * 1.5, 0, 1)
    gap = np.clip(e * 5, 0, 1)
    rb = 0.5 + 0.5 * np.sin(f1 * 26)
    g = fbm(P, 70 / s, 3, 2)
    return (dome * 0.011 + gap * 0.007 + rb * 0.0008 + g * 0.0006) * s, (0.50 + 0.52 * gap) * (0.84 + 0.34 * i) * (1 + 0.08 * g), 0.52 - 0.16 * dome * gap


def k_chitin(P, n, flow, s=1.0):
    f1, e, i = cells(P, 46 / s, 3)
    pit = np.clip(1 - f1 * 3.4, 0, 1)
    g = fbm(P, 13 / s, 6, 3)
    sc = np.clip(1 - np.abs(val(P * np.array([1, 1, 0.2]), 30 / s, 9)) * 14, 0, 1)
    return (-pit * 0.0035 + g * 0.005 - sc * 0.0015) * s, (1 - 0.35 * pit) * (1 + 0.28 * g + 0.20 * sc), 0.30 + 0.20 * pit + 0.10 * g


def k_bark(P, n, flow, s=1.0):
    q = P + 0.05 * fbm(P, 5, 3, 2)[..., None]
    q = q * np.array([1.0, 0.20, 1.0])
    f1, e, i = cells(q, 15 / s, 5)
    crack = np.clip(e * 3.2, 0, 1)
    gr = ridge(P * np.array([1, 0.12, 1]), 42 / s, 2, 3)
    g = fbm(P, 24 / s, 1, 3)
    return (crack * 0.024 + gr * 0.005 + g * 0.004) * s, (0.30 + 0.72 * crack) * (0.86 + 0.28 * i) * (1 + 0.24 * gr), 0.95 - 0.06 * crack


def k_stone(P, n, flow, s=1.0):
    q = P + 0.04 * fbm(P, 4, 3, 3)[..., None]
    f1, e, i = cells(q, 5.5 / s, 8)
    crack = np.clip(e * 9, 0, 1)
    g = fbm(P, 9 / s, 1, 5, 0.62)
    f2, e2, _ = cells(P, 38 / s, 2)
    pit = np.clip(1 - f2 * 2.6, 0, 1) * (g < 0.1)
    return (crack * 0.012 + g * 0.018 - pit * 0.005) * s, (0.55 + 0.45 * crack) * (0.92 + 0.16 * i) * (1 + 0.46 * g) * (1 - 0.25 * pit), 0.90 - 0.08 * g


def k_bone(P, n, flow, s=1.0):
    g = fbm(P * np.array([1, 0.35, 1]), 22 / s, 1, 4)
    cr = np.clip(1 - np.abs(val(P, 7 / s, 9)) * 16, 0, 1)
    return (g * 0.005 - cr * 0.004) * s, (1 + 0.28 * g) * (1 - 0.38 * cr), 0.62 - 0.1 * g


def k_cloth(P, n, flow, s=1.0):
    w = np.sin(P[..., 1] * 330 / s) * np.sin((P[..., 0] + P[..., 2]) * 330 / s)
    fo = fbm(P * np.array([1, 0.15, 1]), 12 / s, 2, 3)
    return (w * 0.0009 + fo * 0.010) * s, (1 + 0.07 * w) * (1 + 0.30 * fo), np.full(P.shape[:-1], 0.88)


def k_leaf(P, n, flow, s=1.0):
    """Kulit tanaman: urat menjalar dan bintik."""
    v = np.clip(1 - np.abs(val(P * np.array([1, 0.35, 1]), 11 / s, 4)) * 9, 0, 1)
    v2 = np.clip(1 - np.abs(val(P, 30 / s, 6)) * 8, 0, 1)
    g = fbm(P, 20 / s, 2, 3)
    return (v * 0.006 + v2 * 0.0018 + g * 0.003) * s, (1 - 0.20 * v) * (1 + 0.24 * g - 0.08 * v2), 0.46 + 0.14 * g


def k_metal(P, n, flow, s=1.0):
    g = fbm(P, 16 / s, 2, 4)
    f1, e, i = cells(P, 13 / s, 2)
    ham = np.clip(1 - f1 * 1.6, 0, 1)
    sc = np.clip(1 - np.abs(val(P * np.array([1, 0.3, 1]), 46 / s, 9)) * 18, 0, 1)
    return (-ham * 0.003 + g * 0.002 - sc * 0.0012) * s, (1 + 0.30 * g) * (1 + 0.22 * sc), 0.36 - 0.10 * g


def k_horn(P, n, flow, s=1.0):
    g = fbm(P * np.array([1, 1, 1]), 40 / s, 2, 3)
    rg = np.sin((P[..., 1] * 1.0 + P[..., 2] * 0.7 + P[..., 0] * 0.4) * 190 / s + g * 3)
    return (rg * 0.0011 + g * 0.0016) * s, (1 + 0.10 * rg) * (1 + 0.26 * g), 0.42 + 0.08 * g


def k_plain(P, n, flow, s=1.0):
    g = fbm(P, 24 / s, 2, 3)
    return g * 0.002 * s, 1 + 0.14 * g, np.full(P.shape[:-1], 0.6)


def k_feather(P, n, flow, s=1.0):
    """Bulu burung bertumpuk: helai memanjang dengan poros dan sisir halus."""
    f1, e, i = cells(P * np.array([1, 0.48, 1]), 17 / s, 6)
    gap = np.clip(e * 4, 0, 1)
    barb = val(P - flow * 0.01, 120 / s, 2) * 0.6 + val(P - flow * 0.02, 60 / s, 3) * 0.6
    sh = np.clip(1 - np.abs(val(P * np.array([1, 0.1, 1]), 44 / s, 5)) * 8, 0, 1)
    return (np.clip(1 - f1, 0, 1) * 0.012 + gap * 0.006 + barb * 0.0014) * s, (0.50 + 0.52 * gap) * (0.78 + 0.44 * i) * (1 + 0.20 * barb + 0.14 * sh), 0.62 - 0.14 * gap


def k_eye(P, n, flow, s=1.0):
    z = np.zeros(P.shape[:-1])
    return z, z + 1.0, z + 0.06


KIND = {k[2:]: v for k, v in globals().items() if k.startswith("k_")}


def detail(kind, P, n, flow):
    """kind: nama, (nama, skala), atau fungsi (P, n) -> [(bobot, nama, skala), ...]."""
    if callable(kind):
        H, C, R, W = 0, 0, 0, 0
        for w, k, s in kind(P, n):
            w = np.broadcast_to(w, P.shape[:-1])
            if not np.any(w > 0.003):
                continue
            h, c, r = KIND[k](P, n, flow, s)
            H, C, R, W = H + w * h, C + w * c, R + w * r, W + w
        W = np.maximum(W, 1e-6)
        return H / W, C / W, R / W
    k, s = (kind, 1.0) if isinstance(kind, str) else kind
    return KIND[k](P, n, flow, s)


def grad(fn, P, e=0.005):
    g = np.stack([fn(P + np.eye(3)[i] * e) - fn(P - np.eye(3)[i] * e) for i in range(3)], -1)
    return unit(g), np.linalg.norm(g, axis=-1) / (2 * e)


def raster(uv, F, size):
    """Nomor segitiga dan koordinat barisentrik tiap texel."""
    T = np.full((size, size), -1, np.int32)
    B = np.zeros((size, size, 2), np.float32)
    q = uv * size - 0.5
    for t, (a, b, c) in enumerate(F):
        A, U, V = q[a], q[b] - q[a], q[c] - q[a]
        det = U[0] * V[1] - U[1] * V[0]
        if abs(det) < 1e-9:
            continue
        pts = q[[a, b, c]]
        x0, y0 = np.maximum(np.floor(pts.min(0)).astype(int) - 1, 0)
        x1, y1 = np.minimum(np.ceil(pts.max(0)).astype(int) + 2, size)
        X, Y = np.meshgrid(np.arange(x0, x1), np.arange(y0, y1))
        dx, dy = X - A[0], Y - A[1]
        u = (dx * V[1] - dy * V[0]) / det
        v = (dy * U[0] - dx * U[1]) / det
        pad = 0.9 / max(np.sqrt(abs(det)), 1.0)
        ok = (u >= -pad) & (v >= -pad) & (u + v <= 1 + pad)
        strict = (u >= 0) & (v >= 0) & (u + v <= 1)
        cur = T[y0:y1, x0:x1]
        put = ok & ((cur < 0) | strict)
        cur[put] = t
        B[y0:y1, x0:x1][put] = np.stack([u, v], -1)[put]
    return T, B


def tangents(V, N, uv, F):
    T = np.zeros_like(V)
    S = np.zeros_like(V)
    e1, e2 = V[F[:, 1]] - V[F[:, 0]], V[F[:, 2]] - V[F[:, 0]]
    d1, d2 = uv[F[:, 1]] - uv[F[:, 0]], uv[F[:, 2]] - uv[F[:, 0]]
    r = d1[:, 0] * d2[:, 1] - d2[:, 0] * d1[:, 1]
    r = np.where(np.abs(r) < 1e-12, 1e-12, r)
    t = (e1 * d2[:, 1:2] - e2 * d1[:, 1:2]) / r[:, None]
    s = (e2 * d1[:, 0:1] - e1 * d2[:, 0:1]) / r[:, None]
    for k in range(3):
        np.add.at(T, F[:, k], t)
        np.add.at(S, F[:, k], s)
    T = T - N * (T * N).sum(1, keepdims=True)
    bad = np.linalg.norm(T, axis=1) < 1e-9
    T[bad] = np.cross(N[bad], [0.3, 0.9, 0.1])
    T = unit(T)
    w = np.where((np.cross(N, T) * S).sum(1) < 0, -1.0, 1.0)
    return np.hstack([T, w[:, None]])


def bake(V, N, uv, F, part, parts, size, gamma=1.0):
    """parts: daftar dict(fn, col, kind, flow, cols). part = nomor bagian tiap segitiga. Kembali: gambar warna, gambar normal+kekasaran."""
    T, B = raster(uv, F, size)
    on = T >= 0
    ti = T[on]
    u, v = B[on][:, :1], B[on][:, 1:]
    w0 = 1 - u - v
    f = F[ti]
    mix = lambda A: A[f[:, 0]] * w0 + A[f[:, 1]] * u + A[f[:, 2]] * v
    P, Ni = mix(V), unit(mix(N))
    Tg = tangents(V, N, uv, F)
    Ti = unit(mix(Tg[:, :3]))
    Bi = np.cross(Ni, Ti) * Tg[f[:, 0], 3:4]
    C = np.zeros_like(P)
    M = np.zeros_like(P)
    Ro = np.zeros(len(P))
    pt = part[ti]
    for i, d in enumerate(parts):
        q = np.where(pt == i)[0]
        for k in range(0, len(q), 120000):
            z = q[k:k + 120000]
            p, n = P[z].astype(float), Ni[z]
            ao = np.ones(len(z))
            if d.get("fn"):
                fn = d["fn"]
                for _ in range(2):
                    g, m = grad(fn, p)
                    p = p - g * np.clip(fn(p) / np.maximum(m, 0.4), -0.02, 0.02)[:, None]
                n, _ = grad(fn, p)
                oc = 0
                for j, h in enumerate((0.02, 0.05, 0.11, 0.20)):
                    oc = oc + np.clip(h - fn(p + n * h), 0, h) / h * 0.62 ** j
                ao = np.clip(1 - 0.62 * oc, 0.22, 1)
                # tonjolan lebih terang, lekukan lebih gelap
                cav = (fn(p + n * 0.0) + sum(fn(p + t * 0.02) + fn(p - t * 0.02) for t in (Ti[z], Bi[z]))) / 0.02
                ao = ao * np.clip(1 + 0.16 * np.clip(cav, -1.6, 1.2), 0.7, 1.2)
            fl = d["flow"](p, n)
            kd = d["kind"]
            e = 0.003
            t1 = unit(Ti[z] - n * (Ti[z] * n).sum(1, keepdims=True))
            t2 = np.cross(n, t1)
            h0, c, r = detail(kd, p, n, fl)
            h1 = detail(kd, p + t1 * e, n, fl)[0]
            h2 = detail(kd, p + t2 * e, n, fl)[0]
            nn = unit(n - t1 * np.clip((h1 - h0) / e, -1.5, 1.5)[:, None] - t2 * np.clip((h2 - h0) / e, -1.5, 1.5)[:, None])
            base = d["col"](p, n) if d.get("col") else mix(d["cols"])[z]
            C[z] = np.clip(base, 0, 1) * np.clip(c, 0.1, 1.9)[:, None] * ao[:, None]
            Ro[z] = np.clip(r + (1 - ao) * 0.15, 0.04, 1)
            M[z] = np.stack([(nn * Ti[z]).sum(1), (nn * Bi[z]).sum(1), (nn * Ni[z]).sum(1)], -1)
    M = unit(np.stack([M[:, 0], M[:, 1], np.maximum(M[:, 2], 0.15)], -1))
    col = np.zeros((size, size, 3))
    nor = np.zeros((size, size, 3))
    # warna linear -> sRGB
    c = np.clip(C, 0, 1) ** gamma
    col[on] = np.where(c <= 0.0031308, c * 12.92, 1.055 * np.maximum(c, 1e-6) ** (1 / 2.4) - 0.055)
    nor[on] = np.stack([M[:, 0] * 0.5 + 0.5, M[:, 1] * 0.5 + 0.5, Ro], -1)
    idx = distance_transform_edt(~on, return_distances=False, return_indices=True)
    return (col[idx[0], idx[1]] * 255).astype(np.uint8), (nor[idx[0], idx[1]] * 255).astype(np.uint8)
