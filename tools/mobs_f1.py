"""Monster Floor 1 dan banteng (karya sendiri), dengan anatomi yang mengikuti foto rujukan hewan aslinya.
Dipanggil dari make_mobs.py; lihat keterangan di sana.
"""
import numpy as np

import sculpt
from make_mobs import V3, Mob, ax, box, biped_bones, cap, curve, ell, eyes, lerp, noise, smin, tube, normals, union, hand

BACK, DOWN = sculpt.back_flow, sculpt.down_flow
fbm = sculpt.fbm


def sm(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def cut(d, e, k=0.02):
    """Pahat halus: kurangi d dengan e."""
    return -smin(-d, e, k)


def turn(P, c, yaw=0.0, pitch=0.0, roll=0.0):
    """Titik dalam kerangka bagian yang diputar di c."""
    q = P - V3(c)
    for a, (i, j) in ((yaw, (2, 0)), (pitch, (1, 2)), (roll, (0, 1))):
        if a:
            s, k = np.sin(a), np.cos(a)
            x, y = q[..., i] * k + q[..., j] * s, -q[..., i] * s + q[..., j] * k
            q = q.copy()
            q[..., i], q[..., j] = x, y
    return q


def legs(m, fx, fz, bx, bz, f, b, r=0.1):
    """Kaki tiga ruas. f = [bahu/siku, lutut, mata kaki, telapak], b = [pinggul, tempurung, tumit, telapak] masing-masing (y, dz)."""
    for s, sd in ((1, "L"), (-1, "R")):
        for tag, x, z, q, par in (("F", fx, fz, f, "Chest"), ("B", bx, bz, b, "Root")):
            p = [(s * x, y, z + dz) for y, dz in q]
            n = tag + sd
            m.bone("Leg" + n, par, p[0], p[1], r)
            m.bone("Shin" + n, "Leg" + n, p[1], p[2], r * 0.6)
            m.bone("Foot" + n, "Shin" + n, p[2], p[3], r * 0.5)


def hoof(Q, x, y, z, r):
    """Kuku belah dua."""
    d = union(cap(Q, (x - r * 0.45, y + r * 1.1, z), (x - r * 0.5, y + r * 0.25, z + r * 0.75), r * 0.62, r * 0.66),
              cap(Q, (x + r * 0.45, y + r * 1.1, z), (x + r * 0.5, y + r * 0.25, z + r * 0.75), r * 0.62, r * 0.66), k=r * 0.22)
    return np.maximum(d, -(Q[..., 1] - y))


def bristles(m, line, count, length, width, c1, c2, bone, seed=1, spread=0.05, lean=(0, 0.75, -0.65), mid=None):
    """Surai: bilah bulu kaku sepanjang garis punggung."""
    rng = np.random.default_rng(seed)
    line = V3(line, float)
    for i in range(count):
        t = (i + rng.random()) / count * (len(line) - 1)
        k = min(int(t), len(line) - 2)
        p = line[k] + (line[k + 1] - line[k]) * (t - k) + V3([rng.normal() * spread, -0.015, rng.normal() * 0.02])
        u = min(max((i + 0.5) / count, 0), 1)
        L = length * (0.55 + 0.75 * np.sin(np.pi * (0.15 + 0.75 * u))) * rng.uniform(0.7, 1.2)
        d = V3(lean, float) + V3([p[0] * 5 + rng.normal() * 0.16, rng.normal() * 0.10, rng.normal() * 0.14])
        d /= np.linalg.norm(d)
        q = [p, p + d * L * 0.5, p + d * L + V3([0, -0.12 * L, -0.18 * L])]
        v, f = tube(q, [width, width * 0.7, 0.002], 4)
        c = np.array(c1) + (np.array(c2) - np.array(c1)) * (np.linalg.norm(v - p, axis=1, keepdims=True) / L).clip(0, 1) ** 1.5
        b = bone if isinstance(bone, str) else bone(p)
        m.parts.append([v, f, normals(v, f), c, 1, b, {"kind": ("fur", 0.5), "keep": True}])


def ball(m, at, r, c, bone, kind="plain", mat=1, step=0.5, both=False, sq=(1, 1, 1)):
    from make_mobs import mesh
    for s in ((1, -1) if both else (1,)):
        a = V3(at, float) * V3([s, 1, 1])
        rr = r * V3(sq, float)
        v, f, n = mesh(lambda P: ell(P, a, rr), a - rr * 1.4 - 1e-3, a + rr * 1.4, r * step)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fnv * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        cc = c(v - a) if callable(c) else np.tile(np.array(c, float), (len(v), 1))
        b = bone.replace("?", "L" if s > 0 else "R")
        m.parts.append([v, f, n, cc, mat, b, {"kind": kind, "keep": True}])


def eyeball(m, at, r, iris, bone, look=(1, 0.1, 0.6), wide=False):
    """Bola mata basah dengan pupil gelap, iris, dan kilau."""
    L = V3(look, float)
    L /= np.linalg.norm(L)

    def one(s):
        k = L * V3([s, 1, 1])

        def col(d):
            a = (d / np.maximum(np.linalg.norm(d, axis=1, keepdims=True), 1e-9)) @ k
            if wide:                     # mata kuda: hampir seluruhnya gelap, pupil lonjong mendatar
                u = d / np.maximum(np.linalg.norm(d, axis=1, keepdims=True), 1e-9)
                y = u[:, 1] - k[1]
                z = np.linalg.norm(u - k, axis=1)
                c = np.tile([0.030, 0.018, 0.015], (len(d), 1))
                c = lerp(c, iris, sm(0.80, 0.62, z))
                c = lerp(c, [0.003, 0.003, 0.004], sm(0.05, -0.02, np.sqrt((y / 0.24) ** 2 + np.maximum(z * z - y * y, 0) / 0.46 ** 2) - 1.0))
                return lerp(c, [0.85, 0.88, 0.95], sm(0.15, 0.09, np.linalg.norm(u - (k + V3([0, 0.34, 0.20])) / np.linalg.norm(k + V3([0, 0.34, 0.20])), axis=1)))
            c = np.tile([0.05, 0.03, 0.025], (len(d), 1))
            c = lerp(c, iris, sm(0.55, 0.66, a))
            return lerp(c, [0.004, 0.004, 0.005], sm(0.86, 0.92, a))
        return col
    for s, sd in ((1, "L"), (-1, "R")):
        ball(m, V3(at, float) * V3([s, 1, 1]), r, one(s), bone, "eye", step=0.28)


# ---------------------------------------------------------------- babi hutan

def boar():
    """Babi hutan jantan: bahu tinggi bersurai, kepala baji, moncong berlempeng, taring melengkung, pinggul landai."""
    m = Mob(0.036)
    m.kind, m.flow, m.tris = (lambda P, n: [(w := np.clip(sm(1.08, 1.0, P[:, 2]) * sm(0.07, 0.11, P[:, 1]), 0, 1), "fur", 0.85), (1 - w, "skin", 0.6)]), BACK, 9500
    m.bone("Root", None, (0, 0.82, -0.22), (0, 0.82, -0.60), 0.26)
    m.bone("Chest", "Root", (0, 0.88, 0.08), (0, 0.92, 0.36), 0.30)
    m.bone("Head", "Chest", (0, 0.90, 0.60), (0, 0.68, 1.16), 0.15)
    m.bone("Jaw", "Head", (0, 0.72, 0.80), (0, 0.56, 1.12), 0.035)
    m.bone("EarL", "Head", (0.12, 1.03, 0.70), (0.19, 1.22, 0.66), 0.03)
    m.bone("EarR", "Head", (-0.12, 1.03, 0.70), (-0.19, 1.22, 0.66), 0.03)
    m.bone("Tail1", "Root", (0, 0.96, -0.82), (0, 0.78, -0.92), 0.03)
    m.bone("Tail2", "Tail1", (0, 0.78, -0.92), (0, 0.55, -0.94), 0.03)
    legs(m, 0.18, 0.33, 0.17, -0.58, [(0.66, 0.0), (0.33, 0.0), (0.12, 0.01), (0.03, 0.05)], [(0.72, 0.0), (0.53, 0.12), (0.34, -0.11), (0.03, -0.02)], 0.10)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.85, 0.20), (0.285, 0.36, 0.42)), ell(Q, (0, 0.80, -0.22), (0.265, 0.285, 0.46)), ell(Q, (0, 0.86, -0.56), (0.235, 0.27, 0.27)), k=0.16)
        d = smin(d, ell(Q, (0, 1.06, 0.20), (0.13, 0.22, 0.40)), 0.14)
        d = smin(d, cap(Q, (0, 0.93, 0.40), (0, 0.88, 0.70), 0.26, 0.185), 0.12)
        # bahu, paha
        d = smin(d, ell(Q, (0.20, 0.76, 0.33), (0.105, 0.26, 0.17), 0.15), 0.07)
        d = smin(d, ell(Q, (0.185, 0.74, -0.56), (0.115, 0.26, 0.20), -0.15), 0.08)
        f = union(cap(Q, (0.185, 0.62, 0.33), (0.175, 0.33, 0.33), 0.088, 0.047), cap(Q, (0.175, 0.33, 0.33), (0.175, 0.06, 0.345), 0.046, 0.036), ell(Q, (0.175, 0.33, 0.335), (0.045, 0.05, 0.05)), k=0.03)
        h = union(cap(Q, (0.18, 0.60, -0.48), (0.17, 0.36, -0.68), 0.095, 0.046), cap(Q, (0.17, 0.35, -0.69), (0.17, 0.06, -0.60), 0.044, 0.036), ell(Q, (0.17, 0.375, -0.70), (0.036, 0.05, 0.045)), k=0.03)
        d = smin(smin(d, f, 0.06), h, 0.06)
        d = smin(d, union(hoof(Q, 0.175, 0.0, 0.355, 0.052), hoof(Q, 0.17, 0.0, -0.595, 0.050), cap(Q, (0.205, 0.10, 0.315), (0.215, 0.065, 0.305), 0.016, 0.012), cap(Q, (0.20, 0.10, -0.645), (0.21, 0.065, -0.655), 0.016, 0.012), k=0.01), 0.018)
        # kepala: dahi, pipi, moncong panjang, lempeng hidung
        k = union(cap(Q, (0, 0.90, 0.70), (0, 0.735, 1.00), 0.165, 0.098), cap(Q, (0, 0.735, 1.00), (0, 0.665, 1.20), 0.096, 0.072), k=0.05)
        k = smin(k, ell(Q, (0.095, 0.80, 0.78), (0.085, 0.125, 0.14)), 0.05)
        k = smin(k, ell(Q, (0.085, 0.965, 0.80), (0.048, 0.030, 0.085), 0.45), 0.025)
        k = smin(k, ell(Q, (0.062, 0.68, 1.07), (0.050, 0.040, 0.075)), 0.03)             # bibir atas di atas taring
        disc = np.maximum(ell(Q, (0, 0.662, 1.235), (0.083, 0.072, 0.045), -0.25), -(P[..., 2] * 0 + 1))
        k = smin(k, disc, 0.016)
        k = cut(k, ell(Q, (0.033, 0.664, 1.285), (0.017, 0.022, 0.035)), 0.010)
        k = cut(k, ell(Q, (0.108, 0.885, 0.865), (0.030, 0.022, 0.030)), 0.02)            # rongga mata
        d = smin(d, k, 0.09)
        # telinga cekung
        e = turn(Q, (0.155, 1.12, 0.685), 0.55, 0.15, 0.42)
        ear = union(ell(e, (0, 0, 0), (0.060, 0.125, 0.030)), ell(e, (0, 0.06, 0), (0.030, 0.085, 0.020)), k=0.02)
        ear = cut(ear, ell(e, (0, 0.02, 0.030), (0.040, 0.10, 0.024)), 0.012)
        d = smin(d, ear, 0.022)
        d = smin(d, union(cap(P, (0, 0.97, -0.80), (0, 0.79, -0.92), 0.030, 0.018), cap(P, (0, 0.79, -0.92), (0, 0.58, -0.94), 0.018, 0.012), k=0.02), 0.03)
        return d + 0.006 * fbm(P, 9, 3, 2)

    def jaw(P):
        Q = ax(P)
        d = union(cap(Q, (0.045, 0.735, 0.80), (0.018, 0.585, 1.09), 0.058, 0.034), cap(Q, (0, 0.70, 0.84), (0, 0.575, 1.11), 0.060, 0.034), k=0.03)
        return d

    def col(v, n):
        g = fbm(v, 6, 3, 3)
        c = lerp(np.tile([0.075, 0.052, 0.038], (len(v), 1)), [0.19, 0.125, 0.078], 0.5 + 0.9 * g)
        c = lerp(c, [0.26, 0.19, 0.125], sm(0.72, 0.58, v[:, 1]) * sm(0.28, 0.1, np.abs(v[:, 0])) * 0.55)           # perut lebih terang
        c = lerp(c, [0.030, 0.024, 0.022], sm(0.98, 1.16, v[:, 1]) * sm(0.15, 0.05, np.abs(v[:, 0])) * sm(0.75, 0.5, v[:, 2]))
        c = lerp(c, [0.026, 0.021, 0.020], sm(0.46, 0.28, v[:, 1]))
        c = lerp(c, [0.30, 0.25, 0.20], sm(0.80, 0.90, v[:, 2]) * sm(1.06, 0.96, v[:, 2]) * sm(0.86, 0.72, v[:, 1]) * 0.55)   # pita abu moncong
        c = lerp(c, [0.16, 0.085, 0.075], sm(1.205, 1.235, v[:, 2]))
        c = lerp(c, [0.16, 0.09, 0.075], sm(0.02, 0.5, n[:, 2]) * (v[:, 1] > 1.08) * (v[:, 2] > 0.60) * (np.abs(v[:, 0]) > 0.11) * 0.8)
        return lerp(c, [0.012, 0.010, 0.010], sm(0.085, 0.05, v[:, 1]))
    m.skin(body, (-0.42, -0.02, -1.0), (0.42, 1.34, 1.32), col)
    m.skin(jaw, (-0.14, 0.50, 0.68), (0.14, 0.82, 1.18), lambda v, n: lerp(np.tile([0.13, 0.095, 0.070], (len(v), 1)), [0.28, 0.14, 0.13], sm(0.2, 0.8, n[:, 1])), 0.022, kind=("skin", 0.5), bone="Jaw")
    iv = (0.80, 0.72, 0.55)
    m.tube(curve((0.050, 0.60, 1.045), (0.125, 0.60, 1.10), (0.135, 0.775, 1.075), 8), np.linspace(0.021, 0.003, 8), iv, 1, "Jaw", 7, both=True)
    m.tube(curve((0.065, 0.675, 1.085), (0.120, 0.655, 1.125), (0.130, 0.725, 1.125), 6), np.linspace(0.018, 0.005, 6), iv, 1, "Head", 7, both=True)
    line = [(0, 1.06, 0.72), (0, 1.17, 0.52), (0, 1.27, 0.24), (0, 1.20, -0.10), (0, 1.10, -0.45)]
    bristles(m, line, 74, 0.19, 0.012, (0.020, 0.016, 0.016), (0.16, 0.11, 0.07), lambda p: "Head" if p[2] > 0.60 else "Chest" if p[2] > -0.02 else "Root", 3, 0.035)
    bristles(m, [(0, 0.66, -0.93), (0, 0.54, -0.94)], 9, 0.12, 0.008, (0.03, 0.02, 0.02), (0.10, 0.07, 0.05), "Tail2", 5, 0.012, (0, -1, -0.15))
    bristles(m, [(0.10, 0.66, 0.84), (0.12, 0.72, 0.70)], 9, 0.09, 0.007, (0.10, 0.07, 0.05), (0.25, 0.18, 0.12), "Head", 7, 0.01, (0.3, -0.8, -0.5))
    bristles(m, [(-0.10, 0.66, 0.84), (-0.12, 0.72, 0.70)], 9, 0.09, 0.007, (0.10, 0.07, 0.05), (0.25, 0.18, 0.12), "Head", 7, 0.01, (-0.3, -0.8, -0.5))
    eyeball(m, (0.113, 0.888, 0.868), 0.028, (0.30, 0.13, 0.03), "Head", (1, 0.15, 0.55))
    m.fur = lambda v: (0.30 + 0.70 * sm(0.80, 1.08, v[:, 1])) * sm(1.00, 0.86, v[:, 2]) * sm(0.10, 0.45, v[:, 1]) * np.where((v[:, 1] > 1.03) & (np.abs(v[:, 0]) > 0.10) & (v[:, 2] > 0.58), 0.25, 1.0) * sm(0.06, 0.13, np.linalg.norm(np.abs(v) - [0.113, 0.888, 0.868], axis=1))
    return m


# ---------------------------------------------------------------- banteng

def bull():
    """Banteng guntur: punuk berotot, gelambir, kepala lebar berjambul, tanduk lebar berujung emas."""
    m = Mob(0.05)
    m.kind, m.flow, m.tris = (lambda P, n: [(w := np.clip(sm(1.46, 1.38, P[:, 2]) * sm(0.10, 0.16, P[:, 1]), 0, 1), "fur", 0.9), (1 - w, "skin", 0.9)]), BACK, 10000
    m.bone("Root", None, (0, 1.10, -0.30), (0, 1.10, -0.80), 0.38)
    m.bone("Chest", "Root", (0, 1.22, 0.10), (0, 1.26, 0.50), 0.42)
    m.bone("Head", "Chest", (0, 1.36, 0.88), (0, 1.02, 1.42), 0.18)
    m.bone("Jaw", "Head", (0, 1.12, 1.10), (0, 0.94, 1.40), 0.05)
    m.bone("EarL", "Head", (0.18, 1.40, 1.02), (0.42, 1.34, 0.96), 0.03)
    m.bone("EarR", "Head", (-0.18, 1.40, 1.02), (-0.42, 1.34, 0.96), 0.03)
    m.bone("Tail1", "Root", (0, 1.34, -1.06), (0, 0.90, -1.16), 0.04)
    m.bone("Tail2", "Tail1", (0, 0.90, -1.16), (0, 0.45, -1.17), 0.04)
    legs(m, 0.27, 0.46, 0.25, -0.78, [(0.92, 0.0), (0.50, 0.0), (0.17, 0.0), (0.04, 0.07)], [(0.98, 0.0), (0.74, 0.16), (0.50, -0.14), (0.04, -0.02)], 0.15)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.16, 0.30), (0.40, 0.46, 0.52)), ell(Q, (0, 1.08, -0.28), (0.385, 0.39, 0.60)), ell(Q, (0, 1.18, -0.74), (0.325, 0.33, 0.34)), k=0.2)
        d = smin(d, ell(Q, (0, 1.56, 0.34), (0.17, 0.22, 0.36)), 0.18)
        d = smin(d, cap(Q, (0, 1.34, 0.56), (0, 1.32, 0.96), 0.32, 0.20), 0.14)
        d = smin(d, ell(Q, (0, 0.90, 0.70), (0.065, 0.24, 0.26), 0.3), 0.10)                 # gelambir
        d = smin(d, ell(Q, (0.28, 1.08, 0.46), (0.15, 0.36, 0.23), 0.12), 0.08)
        d = smin(d, ell(Q, (0.24, 1.02, -0.76), (0.16, 0.36, 0.28), -0.15), 0.10)
        d = smin(d, ell(Q, (0.27, 1.30, -0.78), (0.07, 0.07, 0.11)), 0.08)                   # tulang pinggul
        f = union(cap(Q, (0.28, 0.86, 0.46), (0.27, 0.50, 0.46), 0.125, 0.068), cap(Q, (0.27, 0.50, 0.46), (0.27, 0.09, 0.465), 0.066, 0.054), ell(Q, (0.27, 0.50, 0.47), (0.066, 0.075, 0.07)), ell(Q, (0.27, 0.17, 0.465), (0.058, 0.05, 0.058)), k=0.04)
        h = union(cap(Q, (0.25, 0.82, -0.62), (0.25, 0.53, -0.90), 0.135, 0.066), cap(Q, (0.25, 0.51, -0.92), (0.25, 0.09, -0.805), 0.064, 0.054), ell(Q, (0.25, 0.55, -0.94), (0.05, 0.075, 0.06)), ell(Q, (0.25, 0.17, -0.81), (0.056, 0.05, 0.056)), k=0.04)
        d = smin(smin(d, f, 0.08), h, 0.08)
        d = smin(d, union(hoof(Q, 0.27, 0.0, 0.47, 0.082), hoof(Q, 0.25, 0.0, -0.80, 0.080), k=0.01), 0.02)
        k = union(cap(Q, (0, 1.40, 1.00), (0, 1.20, 1.28), 0.185, 0.145), cap(Q, (0, 1.20, 1.28), (0, 1.02, 1.48), 0.14, 0.118), ell(Q, (0, 1.00, 1.515), (0.128, 0.088, 0.062), -0.4), k=0.05)
        k = smin(k, ell(Q, (0.12, 1.18, 1.10), (0.075, 0.15, 0.14)), 0.05)
        k = smin(k, ell(Q, (0.135, 1.405, 1.13), (0.060, 0.038, 0.085), 0.4), 0.03)
        k = smin(k, ell(Q, (0.15, 1.53, 0.99), (0.08, 0.06, 0.07)), 0.05)                    # pangkal tanduk
        k = cut(k, ell(Q, (0.060, 1.025, 1.565), (0.030, 0.026, 0.035)), 0.014)
        k = cut(k, ell(Q, (0.158, 1.335, 1.185), (0.036, 0.028, 0.036)), 0.02)
        d = smin(d, k, 0.10)
        e = turn(Q, (0.31, 1.385, 0.985), 0.25, 0.0, -1.35)
        ear = cut(ell(e, (0, 0, 0), (0.062, 0.145, 0.032)), ell(e, (0, 0.01, 0.034), (0.040, 0.115, 0.026)), 0.012)
        d = smin(d, ear, 0.03)
        d = smin(d, union(cap(P, (0, 1.36, -1.04), (0, 0.92, -1.17), 0.042, 0.024), cap(P, (0, 0.92, -1.17), (0, 0.56, -1.17), 0.022, 0.018), k=0.03), 0.05)
        rib = np.sin(P[..., 2] * 30 - P[..., 1] * 6) * sm(0.62, 0.80, P[..., 1]) * sm(1.34, 1.1, P[..., 1]) * sm(-0.62, -0.4, P[..., 2]) * sm(0.16, 0.0, P[..., 2])
        return d - 0.005 * rib + 0.008 * fbm(P, 7, 3, 2)

    def jaw(P):
        Q = ax(P)
        return union(cap(Q, (0.06, 1.12, 1.10), (0.03, 0.955, 1.40), 0.085, 0.050), cap(Q, (0, 1.08, 1.14), (0, 0.945, 1.42), 0.080, 0.052), k=0.04)

    def col(v, n):
        g = fbm(v, 4, 3, 3)
        c = lerp(np.tile([0.050, 0.032, 0.026], (len(v), 1)), [0.135, 0.078, 0.046], 0.5 + 0.9 * g)
        mane = sm(1.20, 1.50, v[:, 1]) * sm(-0.10, 0.18, v[:, 2]) * sm(1.24, 1.08, v[:, 2])
        c = lerp(c, [0.46, 0.27, 0.060], mane * np.clip(0.75 + 0.7 * fbm(v, 9, 6, 2), 0, 1))
        c = lerp(c, [0.18, 0.11, 0.07], sm(0.84, 0.68, v[:, 1]) * sm(0.3, 0.1, np.abs(v[:, 0])) * 0.7)
        c = lerp(c, [0.030, 0.022, 0.022], sm(0.60, 0.36, v[:, 1]))
        c = lerp(c, [0.20, 0.13, 0.11], sm(1.36, 1.50, v[:, 2]) * 0.8)
        c = lerp(c, [0.055, 0.035, 0.036], sm(1.52, 1.56, v[:, 2]))
        return lerp(c, [0.014, 0.012, 0.014], sm(0.13, 0.08, v[:, 1]))
    m.skin(body, (-0.55, -0.02, -1.30), (0.55, 1.90, 1.64), col)
    m.skin(jaw, (-0.20, 0.86, 0.98), (0.20, 1.26, 1.50), lambda v, n: lerp(np.tile([0.10, 0.065, 0.05], (len(v), 1)), [0.24, 0.12, 0.11], sm(0.2, 0.8, n[:, 1])), 0.032, kind=("skin", 0.8), bone="Jaw")
    hx = curve((0.16, 1.55, 0.98), (0.66, 1.52, 0.96), (0.66, 1.90, 1.34), 14)
    rg = np.linspace(0, 1, 14)
    m.tube(hx, 0.080 * (1 - rg) ** 0.75 + 0.004, (0.50, 0.42, 0.30), 1, "Head", 9, both=True)
    m.tube(hx[9:] + V3([0, 0, 0.002]), (0.080 * (1 - rg) ** 0.75 + 0.004)[9:] * 1.10, (1.0, 0.70, 0.16), 2, "Head", 8, both=True)
    gold, tip = (0.34, 0.18, 0.04), (0.78, 0.52, 0.13)
    bristles(m, [(0, 1.56, 1.10), (0, 1.70, 0.78), (0, 1.80, 0.42), (0, 1.62, 0.02)], 90, 0.24, 0.018, gold, tip, lambda p: "Head" if p[2] > 0.84 else "Chest", 3, 0.085)
    bristles(m, [(0, 1.50, 1.13), (0, 1.56, 1.02)], 26, 0.20, 0.016, gold, tip, "Head", 9, 0.06, (0, -0.35, 1.0))
    bristles(m, [(0, 0.72, 0.62), (0, 0.66, 0.80)], 16, 0.16, 0.012, (0.05, 0.03, 0.02), (0.16, 0.09, 0.05), "Chest", 5, 0.02, (0, -1, 0.1))
    bristles(m, [(0, 0.62, -1.17), (0, 0.52, -1.17)], 22, 0.26, 0.014, (0.05, 0.03, 0.03), (0.50, 0.30, 0.07), "Tail2", 6, 0.02, (0, -1, -0.1))
    eyeball(m, (0.158, 1.335, 1.182), 0.033, (0.85, 0.45, 0.05), "Head", (1, 0.1, 0.55))
    m.fur = lambda v: np.clip(0.20 + 0.8 * sm(1.15, 1.45, v[:, 1]) * sm(-0.1, 0.18, v[:, 2]), 0, 1) * sm(1.34, 1.16, v[:, 2]) * sm(0.16, 0.6, v[:, 1]) * np.where(np.abs(v[:, 0]) > 0.24, np.where((v[:, 2] > 0.86), 0.2, 1.0), 1.0)
    return m


# ---------------------------------------------------------------- tawon raksasa

def hornet():
    """Tawon raksasa: kepala jingga bermata majemuk dan rahang gunting, dada berbulu, pinggang ramping, perut beruas, sengat."""
    m = Mob(0.030)
    m.tris, m.flow = 9000, BACK
    m.kind = lambda P, n: [(w := sm(0.34, 0.26, np.linalg.norm((P - V3([0, 1.02, 0.02])) * V3([1, 1, 0.8]), axis=1)), ("fur"), 0.45), (1 - w, "chitin", 0.75)]
    m.bone("Root", None, (0, 1.02, 0.0), (0, 1.02, 0.16), 0.24)
    m.bone("Head", "Root", (0, 1.04, 0.28), (0, 1.02, 0.50), 0.18)
    m.bone("JawL", "Head", (0.07, 0.90, 0.50), (0.05, 0.84, 0.66), 0.03)
    m.bone("JawR", "Head", (-0.07, 0.90, 0.50), (-0.05, 0.84, 0.66), 0.03)
    m.bone("AntL", "Head", (0.05, 1.14, 0.50), (0.20, 1.34, 0.66), 0.01)
    m.bone("AntR", "Head", (-0.05, 1.14, 0.50), (-0.20, 1.34, 0.66), 0.01)
    m.bone("Tail1", "Root", (0, 1.00, -0.30), (0, 0.98, -0.62), 0.22)
    m.bone("Tail2", "Tail1", (0, 0.96, -0.66), (0, 0.88, -0.96), 0.20)
    m.bone("Tail3", "Tail2", (0, 0.87, -0.98), (0, 0.76, -1.26), 0.10)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Wing" + sd, "Root", (s * 0.14, 1.20, 0.06), (s * 0.3, 1.22, 0.06), 0.01)
        m.bone("Wind" + sd, "Root", (s * 0.14, 1.17, -0.08), (s * 0.3, 1.18, -0.08), 0.01)

    def seg(z):
        """Ruas perut: pelat bertumpang, makin ke ujung makin kecil."""
        t = np.clip((-0.34 - z) / 0.90, 0, 1)
        u = (t * 6) % 1.0
        return 0.014 * u ** 2 * (t > 0) * (t < 0.99)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.03, 0.06), (0.205, 0.215, 0.245)), ell(Q, (0, 1.00, -0.15), (0.165, 0.17, 0.13)), k=0.05)
        d = smin(d, ell(Q, (0.12, 1.13, 0.06), (0.07, 0.06, 0.12)), 0.03)                     # tegula
        ab = turn(P, (0, 0.97, -0.34), pitch=-0.20)
        a = ell(ab, (0, -0.02, -0.36), (0.235, 0.225, 0.42))
        a = smin(a, cap(ab, (0, -0.02, -0.55), (0, -0.05, -0.90), 0.135, 0.030), 0.10)
        a = a - seg(P[..., 2] - 0.18 * (P[..., 1] - 0.95))
        d = smin(d, cap(P, (0, 1.00, -0.24), (0, 0.985, -0.40), 0.050, 0.060), 0.03)
        d = smin(d, a, 0.02)
        h = union(ell(Q, (0, 1.03, 0.43), (0.200, 0.190, 0.120)), ell(Q, (0, 0.93, 0.48), (0.120, 0.090, 0.085)), k=0.05)
        h = cut(h, np.abs(P[..., 1] - 0.945 - 0.10 * Q[..., 0]) + 0.5 * np.abs(P[..., 2] - 0.56) - 0.012, 0.010)
        d = smin(d, h, 0.02)
        return smin(d, cap(P, (0, 1.03, 0.22), (0, 1.03, 0.36), 0.07, 0.07), 0.03)

    def col(v, n):
        org, blk, yel = [0.62, 0.20, 0.018], [0.022, 0.011, 0.007], [0.62, 0.25, 0.020]
        t = (-0.34 - (v[:, 2] - 0.18 * (v[:, 1] - 0.95))) / 0.90
        u = (t * 6) % 1.0
        band = sm(0.42, 0.52, u + 0.10 * np.cos(np.arctan2(v[:, 0], v[:, 1] - 0.93) * 2))
        ab = lerp(np.tile(blk, (len(v), 1)), yel, band)
        ab = lerp(ab, [0.36, 0.12, 0.02], sm(0.80, 0.92, t))
        th = lerp(np.tile(blk, (len(v), 1)), [0.10, 0.045, 0.018], 0.5 + fbm(v, 9, 3, 3))
        c = np.where((v[:, 2] < -0.31)[:, None], ab, th)
        hd = lerp(np.tile(org, (len(v), 1)), yel, sm(0.96, 0.88, v[:, 1]))
        hd = lerp(hd, [0.10, 0.04, 0.02], sm(0.045, 0.0, np.linalg.norm((v - V3([0, 1.16, 0.50])) * V3([1, 1, 0.5]), axis=1) - 0.0) * 0.9)
        return np.where((v[:, 2] > 0.315)[:, None], hd, c)
    m.skin(body, (-0.32, 0.55, -1.38), (0.32, 1.36, 0.66), col)
    # mata majemuk berbentuk ginjal
    def eye(d):
        g = np.sin(d[:, 1] * 260) * np.sin(d[:, 0] * 200 + d[:, 2] * 200)
        return lerp(np.tile([0.055, 0.018, 0.012], (len(d), 1)), [0.20, 0.06, 0.03], sm(-0.02, 0.10, d[:, 1]) * 0.8 + 0.2 * (g > 0))
    for s, sd in ((1, "L"), (-1, "R")):
        ball(m, (s * 0.155, 1.06, 0.465), 0.10, eye, "Head", "eye", step=0.26, sq=(0.62, 1.20, 0.72))
    for x, y in ((0.0, 1.195), (0.030, 1.165), (-0.030, 1.165)):
        ball(m, (x, y, 0.49), 0.014, (0.02, 0.01, 0.01), "Head", "eye")
    dk = (0.10, 0.035, 0.015)
    m.tube(curve((0.085, 0.885, 0.52), (0.135, 0.845, 0.66), (0.012, 0.835, 0.72), 7), [0.036, 0.040, 0.036, 0.030, 0.024, 0.016, 0.004], dk, 1, "Jaw?", 7, both=True, kind="chitin")
    m.tube([(0.075, 0.845, 0.66), (0.045, 0.840, 0.655), (0.030, 0.838, 0.64)], [0.016, 0.012, 0.003], dk, 1, "Jaw?", 5, both=True, kind="chitin")
    m.tube(np.vstack([[(0.045, 1.12, 0.52)], curve((0.085, 1.24, 0.585), (0.15, 1.36, 0.70), (0.25, 1.26, 0.86), 7)]), [0.016, 0.014, 0.017, 0.018, 0.018, 0.017, 0.015, 0.006], (0.30, 0.10, 0.015), 1, "Ant?", 6, both=True, kind="chitin")
    m.tube(curve((0, 0.775, -1.24), (0, 0.72, -1.36), (0, 0.63, -1.47), 6), [0.030, 0.024, 0.018, 0.013, 0.008, 0.002], (0.045, 0.02, 0.012), 1, "Tail3", 7, kind="chitin")
    # kaki menggantung, tiga pasang beruas
    for i, (z, kx, ky, kz, fx, fy, fz, tx, ty, tz) in enumerate(((0.15, 0.30, 0.80, 0.34, 0.27, 0.56, 0.44, 0.24, 0.42, 0.56), (0.02, 0.38, 0.78, 0.02, 0.36, 0.50, -0.06, 0.33, 0.30, -0.02), (-0.12, 0.34, 0.80, -0.34, 0.38, 0.46, -0.52, 0.34, 0.20, -0.66))):
        for s, sd in ((1, "L"), (-1, "R")):
            k = V3([s, 1, 1])
            a, b, e, t = V3((0.11, 0.88, z)) * k, V3((kx, ky, kz)) * k, V3((fx, fy, fz)) * k, V3((tx, ty, tz)) * k
            m.bone("Bug%d%s" % (i, sd), "Root", a, b, 0.01)
            m.bone("Bun%d%s" % (i, sd), "Bug%d%s" % (i, sd), b, t, 0.01)
            m.tube([a, a * 0.5 + b * 0.5 + V3([0, 0.02, 0]), b], [0.034, 0.042, 0.026], (0.06, 0.025, 0.014), 1, "Bug%d%s" % (i, sd), 7, kind="chitin")
            m.tube([b, b * 0.6 + e * 0.4, e], [0.026, 0.030, 0.018], (0.26, 0.085, 0.014), 1, "Bun%d%s" % (i, sd), 7, kind="chitin")
            m.tube([e, e * 0.5 + t * 0.5, t, t + V3([s * 0.03, -0.04, 0.03])], [0.017, 0.013, 0.011, 0.003], (0.42, 0.16, 0.02), 1, "Bun%d%s" % (i, sd), 6, kind="chitin")
    m.fur = lambda v: sm(0.33, 0.25, np.linalg.norm((v - V3([0, 1.02, 0.02])) * V3([1, 1, 0.8]), axis=1)) * 0.9
    return m


# ---------------------------------------------------------------- slime

def slime():
    """Slime: gumpalan lendir bertetes; inti, gelembung, dan tulang mangsa di dalamnya. Kulitnya digambar shader lendir."""
    m = Mob(0.050)
    m.tris, m.kind = 7000, "plain"
    m.bone("Root", None, (0, 0.05, 0), (0, 0.15, 0), 0.9)
    m.bone("Chest", "Root", (0, 0.42, 0), (0, 0.55, 0), 0.42)
    m.bone("Head", "Chest", (0, 0.82, 0.02), (0, 1.0, 0.02), 0.34)

    def body(P):
        r = np.linalg.norm(P[..., [0, 2]], axis=-1)
        a = np.arctan2(P[..., 0], P[..., 2])
        d = ell(P, (0, 0.50, 0), (0.66, 0.56, 0.66))
        d = smin(d, ell(P, (0, 0.86, -0.02), (0.36, 0.32, 0.36)), 0.22)
        foot = 0.84 + 0.085 * np.sin(a * 5 + 0.7) + 0.05 * np.sin(a * 9)
        d = smin(d, np.maximum(ell(P, (0, 0.05, 0), (1, 0.16, 1)) + (1 - foot) * 0.9, -1), 0.20)
        for i in range(7):                                                                    # lelehan di sisi badan
            t = i * 2.399
            s, c = np.sin(t), np.cos(t)
            h = 0.62 + 0.16 * np.sin(i * 1.9)
            d = smin(d, cap(P, (0.50 * s, h, 0.50 * c), (0.66 * s, h - 0.34, 0.66 * c), 0.045, 0.080), 0.07)
        return np.maximum(d, -P[..., 1] - 0.0) + 0.012 * fbm(P, 3.2, 3, 2) + 0 * r
    m.skin(body, (-1.1, -0.06, -1.1), (1.1, 1.30, 1.1), lambda v, n: np.tile([0.5, 0.5, 0.5], (len(v), 1)))
    # inti dan isi perut: ditandai bahan menyala supaya shader lendir menutupinya
    from make_mobs import mesh
    def put(fn, lo, hi, step, c, bone):
        v, f, n = mesh(fn, lo, hi, step)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fnv * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        m.parts.append([v, f, n, np.clip(c(v, n), 0, 1), 2, bone, {"kind": "plain", "keep": True}])
    put(lambda P: ell(P, (0, 0.56, -0.04), (0.20, 0.19, 0.20)) + 0.03 * fbm(P, 9, 1, 2), (-0.3, 0.25, -0.35), (0.3, 0.85, 0.3), 0.032, lambda v, n: lerp(np.tile([0.55, 0.75, 1.0], (len(v), 1)), [1, 1, 1], sm(0.5, 0.75, v[:, 1])), "Chest")
    return m


# ---------------------------------------------------------------- treant

def treant():
    """Treant muda: batang keriput berwajah, mata dan mulut berlubang menyala, tangan dahan berjari ranting, kaki akar."""
    m = Mob(0.046)
    m.tris, m.flow, m.kind, m.horn = 11000, DOWN, ("bark", 0.85), ("bark", 0.45)
    biped_bones(m, 0.72, (0, 1.30, 0.06), (0.36, 1.32, 0.0), (0.66, 0.96, 0.02), (0.76, 0.56, 0.20), 0.20, (0.28, 0.38, 0.06), (0.32, 0.08, 0.04), (0, 1.72, 0.08), 0.32, 0.10, 0.14)

    def body(P):
        Q = ax(P)
        tw = P.copy()
        a = (P[..., 1] - 0.7) * 0.55
        tw[..., 0], tw[..., 2] = P[..., 0] * np.cos(a) - P[..., 2] * np.sin(a), P[..., 0] * np.sin(a) + P[..., 2] * np.cos(a)
        d = union(cap(P, (0, 0.62, 0), (0.02, 1.18, 0.02), 0.27, 0.29), cap(P, (0.02, 1.18, 0.02), (-0.02, 1.80, 0.00), 0.29, 0.20), k=0.12)
        ang = np.arctan2(tw[..., 0], tw[..., 2])
        d = d - 0.030 * np.abs(np.sin(ang * 4.0 + 0.6 * np.sin(P[..., 1] * 5))) + 0.014
        # patahan batang di puncak
        d = np.maximum(d, P[..., 1] - 1.84 - 0.10 * np.sin(P[..., 0] * 17) * np.cos(P[..., 2] * 15))
        for p, q, r1, r2 in (((0.08, 1.68, 0), (0.36, 2.06, -0.04), 0.11, 0.045), ((-0.08, 1.66, 0), (-0.30, 2.12, 0.02), 0.11, 0.045), ((0, 1.72, -0.08), (0.04, 2.16, -0.24), 0.09, 0.04)):
            d = smin(d, cap(P, p, q, r1, r2), 0.06)
        # alis kayu, pipi, hidung patahan dahan
        d = smin(d, cap(Q, (0.05, 1.545, 0.285), (0.20, 1.62, 0.19), 0.050, 0.040), 0.035)
        d = smin(d, cap(P, (0.0, 1.46, 0.27), (0.01, 1.38, 0.42), 0.055, 0.030), 0.035)
        d = smin(d, cap(Q, (0.10, 1.30, 0.29), (0.20, 1.40, 0.22), 0.045, 0.04), 0.04)
        d = cut(d, ell(Q, (0.115, 1.505, 0.325), (0.062, 0.042, 0.10), 0.0), 0.014)
        my = 1.245 + 0.030 * np.sin(P[..., 0] * 24) - 0.25 * Q[..., 0] ** 2
        d = cut(d, np.maximum(np.abs(P[..., 1] - my) - 0.038, np.maximum(Q[..., 0] - 0.19, 0.16 - P[..., 2])), 0.014)
        # lengan dahan
        d = smin(d, union(cap(Q, (0.24, 1.34, 0), (0.44, 1.30, 0.0), 0.115, 0.095), cap(Q, (0.44, 1.30, 0.0), (0.66, 0.96, 0.02), 0.090, 0.070), cap(Q, (0.66, 0.96, 0.02), (0.76, 0.56, 0.20), 0.075, 0.085), ell(Q, (0.66, 0.97, 0.01), (0.10, 0.09, 0.09)), k=0.05), 0.08)
        # kaki akar
        d = smin(d, union(cap(Q, (0.16, 0.68, 0), (0.28, 0.38, 0.06), 0.17, 0.115), cap(Q, (0.28, 0.38, 0.06), (0.32, 0.10, 0.04), 0.115, 0.12), k=0.06), 0.09)
        for dx, dz in ((0.10, 0.34), (0.32, 0.16), (-0.10, 0.28), (0.24, -0.20), (-0.04, -0.28)):
            d = smin(d, union(cap(Q, (0.32, 0.13, 0.04), (0.32 + dx * 0.6, 0.075, 0.04 + dz * 0.6), 0.085, 0.055), cap(Q, (0.32 + dx * 0.6, 0.075, 0.04 + dz * 0.6), (0.32 + dx, 0.018, 0.04 + dz), 0.055, 0.016), k=0.03), 0.05)
        return d + 0.016 * fbm(P, 6, 2, 3)

    def col(v, n):
        g = fbm(v, 5, 4, 3)
        c = lerp(np.tile([0.12, 0.072, 0.042], (len(v), 1)), [0.27, 0.185, 0.115], 0.5 + 0.9 * g)
        moss = sm(0.05, 0.45, n[:, 1] + 0.55 * fbm(v, 7, 9, 3)) * sm(0.05, 0.3, v[:, 1])
        c = lerp(c, lerp(np.tile([0.060, 0.110, 0.022], (len(v), 1)), [0.17, 0.25, 0.05], 0.5 + fbm(v, 30, 2, 2)), moss * 0.92)
        c = lerp(c, [0.05, 0.035, 0.025], sm(0.16, 0.0, v[:, 1]) * 0.6)
        wood = (v[:, 1] > 1.74) * (np.abs(v[:, 0]) < 0.20) * (n[:, 1] > 0.5)
        c = lerp(c, [0.42, 0.28, 0.15], wood * (0.7 + 0.3 * np.sin(np.linalg.norm(v[:, [0, 2]], axis=1) * 130)))
        Q = ax(v)
        hole = np.minimum(ell(Q, (0.115, 1.505, 0.325), (0.075, 0.055, 0.12)), np.maximum(np.abs(v[:, 1] - 1.235) - 0.058, np.maximum(Q[:, 0] - 0.20, 0.10 - v[:, 2])))
        return lerp(c, [0.025, 0.012, 0.008], sm(0.01, -0.012, hole) * (v[:, 2] < 0.30))
    m.skin(body, (-1.08, -0.02, -0.50), (1.08, 2.24, 0.62), col)
    tw = (0.15, 0.10, 0.06)
    for p, q, r in (((0.76, 0.58, 0.20), (0.80, 0.24, 0.40), 0.036), ((0.80, 0.58, 0.18), (1.00, 0.28, 0.30), 0.034), ((0.72, 0.56, 0.24), (0.62, 0.26, 0.42), 0.034), ((0.78, 0.58, 0.14), (0.92, 0.26, 0.08), 0.030)):
        m.tube(curve(p, (V3(p) + V3(q)) / 2 + V3([0.05, 0.02, 0.03]), q, 6), np.linspace(r, 0.004, 6), tw, 1, "Fore?", 6, both=True)
    for p, q in (((0.34, 2.02, -0.04), (0.60, 2.16, 0.06)), ((0.33, 2.02, -0.04), (0.42, 2.34, -0.10)), ((-0.28, 2.08, 0.02), (-0.56, 2.20, -0.04)), ((-0.28, 2.08, 0.02), (-0.22, 2.38, 0.12)), ((0.04, 2.12, -0.22), (0.14, 2.36, -0.38)), ((0.04, 2.12, -0.22), (-0.14, 2.34, -0.36))):
        m.tube(curve(p, (V3(p) + V3(q)) / 2 + V3([0, 0.06, 0]), q, 5), np.linspace(0.036, 0.008, 5), tw, 1, "Head", 6)
    for p, q in (((0.44, 1.34, -0.02), (0.56, 1.62, -0.12)), ((0.58, 1.10, -0.02), (0.80, 1.24, -0.08)), ((0.14, 1.06, -0.27), (0.26, 1.22, -0.46))):
        m.tube(curve(p, (V3(p) + V3(q)) / 2, q, 4), np.linspace(0.030, 0.005, 4), tw, 1, "Arm?" if p[0] > 0.4 else "Chest", 5, both=True)
    # jamur payung
    for at, r, b in (((-0.27, 0.98, 0.12), 0.085, "Root"), ((-0.25, 0.87, 0.17), 0.060, "Root"), ((0.28, 1.10, -0.10), 0.075, "Chest"), ((0.44, 1.41, 0.05), 0.060, "ArmL")):
        ball(m, at, r, lambda d: lerp(np.tile([0.60, 0.50, 0.36], (len(d), 1)), [0.58, 0.16, 0.07], sm(0.0, 0.02, d[:, 1])), b, "leaf", sq=(1, 0.42, 1))
    # bara hijau di rongga mata dan mulut
    for s in (1, -1):
        ball(m, (s * 0.115, 1.505, 0.235), 0.034, (0.75, 1.0, 0.25), "Head", "plain", 2)
    ball(m, (0, 1.235, 0.17), 0.10, (0.45, 0.85, 0.12), "Head", "plain", 2, sq=(1.5, 0.30, 0.5))
    # gigi kayu
    for i in range(7):
        x = (i - 3) * 0.055
        up = i % 2 == 0
        m.tube([(x, 1.285 if up else 1.195, 0.262 - 0.5 * x * x), (x, 1.235, 0.275 - 0.5 * x * x)], [0.018, 0.003], (0.30, 0.20, 0.12), 1, "Head", 5)
    return m


# ---------------------------------------------------------------- kobold

def _kobold(chief):
    """Kobold: manusia-kadal bermoncong, badan bungkuk bersisik, ekor, jubah kulit/zirah, kaki berjari cakar."""
    m = Mob(0.040)
    m.tris, m.flow, m.horn = (13000 if chief else 11000), DOWN, "horn"
    m.kind = ("scale", 0.55)
    W = 1.16 if chief else 1.0
    sh, el, wr = (0.27 * W, 1.16, 0.04), (0.40 * W, 0.88, -0.02), (0.42 * W, 0.66, 0.16)
    kn, an = (0.19 * W, 0.44, 0.15), (0.18 * W, 0.17, -0.08)
    biped_bones(m, 0.72, (0, 1.26, 0.12), sh, el, wr, 0.13 * W, kn, an, (0, 1.36, 0.42), 0.20, 0.07, 0.10)
    m.bone("Jaw", "Head", (0, 1.28, 0.24), (0, 1.22, 0.46), 0.03)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Foot" + sd, "Shin" + sd, V3(an) * V3([s, 1, 1]), (s * 0.19 * W, 0.03, 0.10), 0.05)
        m.bone("Ear" + sd, "Head", (s * 0.11, 1.42, 0.16), (s * 0.30, 1.52, 0.02), 0.03)
    tl = [(0, 0.72, -0.12), (0, 0.56, -0.38), (0, 0.42, -0.62), (0, 0.40, -0.90)]
    for i in range(3):
        m.bone("Tail%d" % (i + 1), "Root" if i == 0 else "Tail%d" % i, tl[i], tl[i + 1], 0.07 - i * 0.015)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.04, 0.03), (0.215 * W, 0.215, 0.165 * W)), ell(Q, (0, 0.80, 0.02), (0.160 * W, 0.19, 0.145 * W)), k=0.10)
        d = smin(d, ell(Q, (0.10 * W, 1.10, 0.13 * W), (0.105, 0.075, 0.055)), 0.03)
        d = smin(d, ell(Q, (0.10, 1.16, -0.06), (0.14, 0.09, 0.10)), 0.06)
        d = smin(d, cap(Q, (0, 1.16, 0.06), (0, 1.32, 0.17), 0.110 * W, 0.085), 0.06)
        d = smin(d, union(ell(Q, sh, (0.090, 0.095, 0.090)), cap(Q, sh, el, 0.070 * W, 0.048), cap(Q, el, wr, 0.058 * W, 0.038), ell(Q, V3(el) * 0.55 + V3(wr) * 0.45, (0.055, 0.07, 0.055)), k=0.03), 0.04)
        d = smin(d, union(cap(Q, (0.12 * W, 0.70, 0), kn, 0.115 * W, 0.068), cap(Q, kn, an, 0.066, 0.038), ell(Q, V3(kn) * 0.55 + V3(an) * 0.45 + V3([0, 0.02, -0.03]), (0.05, 0.08, 0.05)), cap(Q, an, (0.185 * W, 0.045, 0.05), 0.040, 0.040), k=0.035), 0.05)
        # jari tangan dan kaki
        hx = V3(wr)
        d = smin(d, ell(Q, hx + V3([0.0, -0.045, 0.02]), (0.045, 0.055, 0.035)), 0.02)
        for i, a in enumerate((-0.030, 0.0, 0.030)):
            b = hx + V3([a * 0.9, -0.085, 0.030])
            d = smin(d, union(cap(Q, b, b + V3([a * 0.2, -0.055, 0.020]), 0.018, 0.015), cap(Q, b + V3([a * 0.2, -0.055, 0.020]), b + V3([a * 0.2, -0.085, -0.015 + 0.05]), 0.015, 0.012), k=0.01), 0.012)
        for a in (-0.07, 0.0, 0.07):
            d = smin(d, union(cap(Q, (0.185 * W, 0.045, 0.04), (0.185 * W + a * 0.8, 0.045, 0.14), 0.032, 0.026), cap(Q, (0.185 * W + a * 0.8, 0.045, 0.14), (0.185 * W + a * 1.1, 0.022, 0.215), 0.026, 0.018), k=0.015), 0.02)
        for i in range(3):
            d = smin(d, cap(P, tl[i], tl[i + 1], (0.095, 0.068, 0.045)[i], (0.068, 0.045, 0.010)[i]), 0.03)
        # kepala kadal-anjing
        h = union(ell(Q, (0, 1.40, 0.19), (0.115, 0.105, 0.135)), cap(Q, (0, 1.375, 0.27), (0, 1.315, 0.475), 0.080, 0.050), ell(Q, (0.040, 1.335, 0.485), (0.030, 0.026, 0.030)), k=0.035)
        h = smin(h, cap(Q, (0.040, 1.455, 0.325), (0.100, 1.480, 0.190), 0.026, 0.032), 0.018)
        h = smin(h, ell(Q, (0.085, 1.345, 0.20), (0.045, 0.060, 0.07)), 0.03)
        h = cut(h, ell(Q, (0.083, 1.425, 0.285), (0.024, 0.021, 0.026)), 0.012)
        h = cut(h, ell(Q, (0.026, 1.345, 0.520), (0.009, 0.010, 0.014)), 0.006)
        d = smin(d, h, 0.04)
        e = turn(Q, (0.215, 1.475, 0.085), 0.55, 0.0, -0.95)
        ear = cut(ell(e, (0, 0, 0), (0.046, 0.135, 0.024)), ell(e, (0, 0.0, 0.024), (0.030, 0.110, 0.018)), 0.008)
        d = smin(d, ear, 0.02)
        ab = np.abs(np.sin(P[..., 1] * 26)) * sm(0.98, 0.9, P[..., 1]) * sm(0.66, 0.74, P[..., 1]) * sm(0.05, 0.12, P[..., 2])
        return d - 0.006 * ab + 0.004 * fbm(P, 12, 3, 2)

    def jaw(P):
        Q = ax(P)
        return union(cap(Q, (0.045, 1.315, 0.25), (0.015, 1.255, 0.455), 0.036, 0.024), cap(Q, (0, 1.30, 0.28), (0, 1.25, 0.46), 0.042, 0.026), k=0.02)
    base, hi, bel = ([0.20, 0.055, 0.030], [0.36, 0.13, 0.055], [0.52, 0.34, 0.19]) if chief else ([0.085, 0.105, 0.050], [0.19, 0.21, 0.085], [0.46, 0.40, 0.22])

    def col(v, n):
        c = lerp(np.tile(base, (len(v), 1)), hi, 0.5 + 0.9 * fbm(v, 6, 3, 3))
        c = lerp(c, np.array(base) * 0.45, sm(0.15, 0.5, np.sin(v[:, 1] * 24 + 3 * fbm(v, 4, 7, 2)) * sm(0.02, -0.06, v[:, 2])) * 0.8)
        c = lerp(c, bel, sm(0.10, 0.6, n[:, 2]) * sm(0.13, 0.05, np.abs(v[:, 0])) * sm(0.52, 0.66, v[:, 1]) * sm(1.34, 1.2, v[:, 1]))
        c = lerp(c, bel, sm(1.335, 1.30, v[:, 1]) * (v[:, 2] > 0.22) * 0.8)
        c = lerp(c, [0.42, 0.16, 0.12], sm(0.1, 0.5, n[:, 2]) * (np.abs(v[:, 0]) > 0.15) * (v[:, 1] > 1.40) * 0.7)
        return c
    m.skin(body, (-0.58 * W, -0.02, -0.98), (0.58 * W, 1.68, 0.58), col, share=1.3)
    m.skin(jaw, (-0.12, 1.18, 0.18), (0.12, 1.38, 0.52), lambda v, n: lerp(np.tile(bel, (len(v), 1)), [0.35, 0.08, 0.08], sm(0.2, 0.7, n[:, 1])), 0.02, kind=("scale", 0.35), bone="Jaw")
    iv, dk = (0.78, 0.72, 0.56), (0.10, 0.08, 0.06)
    for i in range(5):
        z = 0.30 + i * 0.040
        x = 0.062 - i * 0.0085
        m.tube([(x, 1.325 - i * 0.010, z), (x, 1.285 - i * 0.010, z + 0.004)], [0.009, 0.001], iv, 1, "Head", 5, both=True)
        m.tube([(x * 0.85, 1.285 - i * 0.008, z), (x * 0.85, 1.318 - i * 0.008, z + 0.002)], [0.008, 0.001], iv, 1, "Jaw", 5, both=True)
    for a in (-0.07, 0.0, 0.07):
        m.tube(curve((0.185 * W + a * 1.1, 0.030, 0.205), (0.185 * W + a * 1.2, 0.040, 0.250), (0.185 * W + a * 1.2, 0.004, 0.275), 4), [0.015, 0.012, 0.008, 0.001], dk, 1, "Foot?", 5, both=True)
    hc = curve((0.060, 1.475, 0.13), (0.14, 1.66 if chief else 1.60, 0.06), (0.10, 1.80 if chief else 1.66, -0.10), 7)
    m.tube(hc, np.linspace(0.030, 0.004, 7), iv if chief else (0.40, 0.34, 0.25), 1, "Head", 7, both=True)
    for i in range(9):
        y, z, b = [(1.50, 0.06, "Head"), (1.40, -0.03, "Chest"), (1.28, -0.10, "Chest"), (1.15, -0.155, "Chest"), (1.00, -0.15, "Chest"), (0.86, -0.145, "Root"), (0.74, -0.19, "Tail1"), (0.62, -0.38, "Tail1"), (0.50, -0.58, "Tail2")][i]
        q = (1.0 - abs(i - 2) * 0.08) * (1.25 if chief else 1.0)
        m.tube([(0, y - 0.02, z + 0.02), (0, y + 0.02 * q, z - 0.035 * q), (0, y + 0.035 * q, z - 0.10 * q)], [0.030 * q, 0.018 * q, 0.002], np.array(base) * 0.8, 1, b, 6)
    eyeball(m, (0.083, 1.428, 0.282), 0.024, (1.0, 0.62, 0.05) if not chief else (1.0, 0.25, 0.03), "Head", (0.7, 0.1, 1.0))

    # pakaian: rompi kulit, sabuk, cawat; kepala suku memakai zirah pelat dan jubah bulu
    def vest(P):
        Q = ax(P)
        s = union(ell(Q, (0, 1.04, 0.03), (0.215 * W, 0.215, 0.165 * W)), ell(Q, (0, 0.80, 0.02), (0.160 * W, 0.19, 0.145 * W)), ell(Q, (0.10 * W, 1.10, 0.13 * W), (0.105, 0.075, 0.055)), ell(Q, (0.10, 1.16, -0.06), (0.14, 0.09, 0.10)), k=0.09)
        t = 0.030 if chief else 0.022
        d = np.abs(s - t) - 0.011
        d = np.maximum(d, P[..., 1] - 1.185 - 0.25 * np.maximum(Q[..., 0] - 0.10, 0) + 0.9 * np.maximum(P[..., 2] - 0.02, 0) * (Q[..., 0] < 0.11))
        d = np.maximum(d, 0.80 - P[..., 1])
        return np.maximum(d, -(np.linalg.norm((Q - V3([0.30 * W, 1.12, 0.03])) * V3([0.6, 1, 1]), axis=-1) - 0.115))

    def skirt(P):
        Q = ax(P)
        a = np.arctan2(P[..., 0], P[..., 2])
        r = np.linalg.norm(P[..., [0, 2]] * V3([1 / W, 1.08]), axis=-1)
        R = 0.185 + 0.20 * np.clip(0.80 - P[..., 1], 0, 0.5) + 0.012 * np.sin(a * 9)
        d = np.abs(r - R) - 0.011
        low = (0.50 if chief else 0.56) + 0.030 * np.sin(a * 7) + 0.05 * (np.abs(np.sin(a)) > 0.85)
        return np.maximum(np.maximum(d, P[..., 1] - 0.82), low - P[..., 1]) + 0 * Q[..., 0]

    def belt(P):
        r = np.linalg.norm(P[..., [0, 2]] * V3([1 / W, 1.08]), axis=-1)
        d = np.maximum(np.abs(r - 0.196) - 0.014, np.abs(P[..., 1] - 0.815) - 0.028)
        return union(d, box(P, (0, 0.815, 0.196), (0.045, 0.040, 0.018), 0.012), k=0.004)
    lea, led = np.array([0.15, 0.080, 0.042]), np.array([0.27, 0.16, 0.085])
    if chief:
        m.skin(vest, (-0.34, 0.74, -0.28), (0.34, 1.30, 0.30), lambda v, n: lerp(np.tile([0.20, 0.19, 0.19], (len(v), 1)), [0.62, 0.38, 0.12], sm(0.83, 0.815, v[:, 1]) + 0.9 * (np.abs(np.abs(v[:, 0]) - 0.115) < 0.010) * (v[:, 2] > 0)), 0.024, kind=("metal", 0.8), share=0.5)
    else:
        m.skin(vest, (-0.30, 0.74, -0.26), (0.30, 1.30, 0.28), lambda v, n: lerp(np.tile(lea, (len(v), 1)), led, 0.5 + 0.8 * fbm(v, 11, 2, 3)) * (1 - 0.55 * ((np.abs(v[:, 0]) < 0.006) & (v[:, 2] > 0)))[:, None], 0.022, kind=("skin", 0.6), share=0.5)
    m.skin(skirt, (-0.40, 0.42, -0.36), (0.40, 0.84, 0.36), lambda v, n: lerp(np.tile([0.20, 0.035, 0.030] if chief else [0.13, 0.085, 0.055], (len(v), 1)), [0.42, 0.10, 0.06] if chief else [0.24, 0.17, 0.10], 0.5 + 0.8 * fbm(v, 9, 5, 3)), 0.022, kind="cloth", share=0.5)
    m.skin(belt, (-0.30, 0.76, -0.30), (0.30, 0.87, 0.30), lambda v, n: lerp(np.tile([0.07, 0.04, 0.025], (len(v), 1)), [0.60, 0.42, 0.16], ((np.abs(v[:, 0]) < 0.06) & (v[:, 2] > 0.1)).astype(float)), 0.020, kind=("metal", 0.5), share=0.35)
    # gelang tangan, pelindung bahu
    gl = (0.34, 0.24, 0.12) if chief else (0.13, 0.075, 0.045)
    a, b = V3(el), V3(wr)
    for t, r in ((0.45, 0.058), (0.62, 0.054), (0.79, 0.050)):
        p = a + (b - a) * t
        d = (b - a) / np.linalg.norm(b - a)
        m.tube([p - d * 0.022, p - d * 0.016, p + d * 0.016, p + d * 0.022], [r * W - 0.010, r * W, r * W, r * W - 0.010], gl, 1, "Fore?", 10, both=True, kind=("metal", 0.5) if chief else ("skin", 0.5))
    for s, sd in ((1, "L"), (-1, "R")):
        c0 = V3(sh) * V3([s, 1, 1]) + V3([s * 0.02, 0.035, 0])
        from make_mobs import mesh
        for k in range(3 if chief else 2):
            cc, rr = c0 + V3([s * 0.022 * k, -0.050 * k, 0]), V3([0.125, 0.085, 0.125]) * (1 + 0.06 * k) * (1.12 if chief else 1.0)
            fn = lambda P, cc=cc, rr=rr: np.maximum(np.abs(ell(P, cc, rr)) - 0.009, cc[1] + 0.005 - P[..., 1])
            v, f, n = mesh(fn, cc - rr * 1.2, cc + rr * 1.2, 0.030)
            fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
            if (fnv * n[f[:, 0]]).sum() < 0:
                f = f[:, ::-1]
            m.parts.append([v, f, n, lerp(np.tile([0.20, 0.19, 0.19] if chief else lea, (len(v), 1)), [0.62, 0.38, 0.12] if chief else led, sm(cc[1] + 0.022, cc[1] + 0.008, v[:, 1])), 1, "Arm" + sd, {"kind": ("metal", 0.6) if chief else ("skin", 0.6), "keep": True}])
        if chief:
            for k in range(3):
                d = V3([s * (0.5 + 0.35 * k), 1.0 - 0.25 * k, 0.1 * (k - 1)])
                d /= np.linalg.norm(d)
                m.tube([c0 + d * 0.085, c0 + d * 0.15, c0 + d * 0.22], [0.024, 0.014, 0.002], iv, 1, "Arm" + sd, 6)
    if chief:
        line = [(0.24, 1.26, 0.02), (0.14, 1.34, -0.08), (0, 1.36, -0.12), (-0.14, 1.34, -0.08), (-0.24, 1.26, 0.02)]
        bristles(m, line, 90, 0.20, 0.016, (0.09, 0.06, 0.045), (0.42, 0.34, 0.26), "Chest", 4, 0.02, (0, -0.35, -0.9))
        bristles(m, line, 60, 0.15, 0.015, (0.09, 0.06, 0.045), (0.36, 0.28, 0.20), "Chest", 8, 0.02, (0, 0.45, -0.7))
    return m


def kobold():
    return _kobold(False)


def chief():
    return _kobold(True)


# ---------------------------------------------------------------- Floor 2

def taurus():
    """Prajurit taurus: kepala banteng bertanduk, badan berotot bersurai, kaki hewan berkuku belah, zirah kulit dan pelat bahu."""
    m = Mob(0.046)
    m.tris, m.flow = 14000, DOWN

    def kind(P, n):
        f = np.clip(sm(1.56, 1.72, P[:, 1]) * sm(0.26, 0.06, P[:, 2]) + sm(0.92, 0.74, P[:, 1]) * sm(0.10, 0.16, P[:, 1]) * (np.abs(P[:, 0]) < 0.50), 0, 1)
        return [(f, "fur", 0.8), (1 - f, "skin", 0.9)]
    m.kind = kind
    sh, el, wr = (0.43, 1.60, 0.0), (0.62, 1.22, -0.05), (0.67, 0.90, 0.12)
    kn, an = (0.25, 0.64, 0.17), (0.25, 0.30, -0.12)
    biped_bones(m, 1.02, (0, 1.74, 0.10), sh, el, wr, 0.18, kn, an, (0, 1.80, 0.52), 0.30, 0.11, 0.15)
    m.bone("Jaw", "Head", (0, 1.70, 0.30), (0, 1.60, 0.52), 0.04)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Foot" + sd, "Shin" + sd, V3(an) * V3([s, 1, 1]), (s * 0.25, 0.04, -0.02), 0.07)
        m.bone("Ear" + sd, "Head", (s * 0.15, 1.90, 0.18), (s * 0.34, 1.86, 0.12), 0.03)
    m.bone("Tail1", "Root", (0, 1.04, -0.20), (0, 0.74, -0.30), 0.03)
    m.bone("Tail2", "Tail1", (0, 0.74, -0.30), (0, 0.46, -0.32), 0.03)
    m.bone("Tail3", "Tail2", (0, 0.46, -0.32), (0, 0.30, -0.32), 0.02)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.44, 0.00), (0.36, 0.30, 0.235)), ell(Q, (0, 1.12, 0.01), (0.245, 0.24, 0.190)), ell(Q, (0, 0.98, 0.0), (0.255, 0.15, 0.195)), k=0.11)
        d = smin(d, ell(Q, (0.155, 1.49, 0.165), (0.165, 0.115, 0.095)), 0.028)                # dada
        d = smin(d, ell(Q, (0.20, 1.36, -0.14), (0.16, 0.20, 0.10)), 0.05)                     # punggung
        d = smin(d, ell(Q, (0, 1.70, -0.04), (0.27, 0.19, 0.21)), 0.10)                        # punuk
        d = smin(d, cap(Q, (0.14, 1.66, 0.0), (0.38, 1.64, 0.0), 0.13, 0.10), 0.06)
        for i, y in enumerate((1.30, 1.205, 1.11)):                                            # perut kotak
            d = smin(d, ell(Q, (0.062, y, 0.185 - i * 0.008), (0.060, 0.046, 0.030)), 0.012)
        d = smin(d, ell(Q, (0.19, 1.17, 0.10), (0.055, 0.14, 0.07)), 0.03)
        arm = union(ell(Q, (0.44, 1.59, 0.0), (0.165, 0.165, 0.165)), cap(Q, sh, el, 0.125, 0.085), ell(Q, (0.545, 1.42, 0.045), (0.085, 0.13, 0.085)), ell(Q, (0.545, 1.40, -0.055), (0.075, 0.13, 0.07)),
                    cap(Q, el, wr, 0.095, 0.060), ell(Q, (0.645, 1.12, 0.0), (0.085, 0.125, 0.085)), k=0.035)
        d = smin(d, arm, 0.05)
        d = smin(d, hand(Q, wr, (0.10, -0.95, 0.30), 0.085, (0.25, 0.25, 0.95)), 0.03)
        lg = union(cap(Q, (0.16, 0.98, 0), kn, 0.190, 0.110), ell(Q, (0.20, 0.84, 0.10), (0.125, 0.22, 0.12)), ell(Q, (0.19, 0.84, -0.09), (0.11, 0.19, 0.10)),
                   cap(Q, kn, an, 0.100, 0.056), ell(Q, (0.25, 0.53, 0.02), (0.085, 0.14, 0.095)), cap(Q, an, (0.25, 0.10, -0.03), 0.056, 0.050), k=0.04)
        d = smin(d, lg, 0.06)
        d = smin(d, hoof(Q, 0.25, 0.0, -0.01, 0.092), 0.025)
        h = union(ell(Q, (0, 1.86, 0.24), (0.165, 0.165, 0.190)), cap(Q, (0, 1.82, 0.34), (0, 1.695, 0.545), 0.130, 0.092), ell(Q, (0, 1.675, 0.575), (0.103, 0.072, 0.050), -0.4), k=0.05)
        h = smin(h, ell(Q, (0.105, 1.755, 0.27), (0.060, 0.115, 0.11)), 0.04)
        h = smin(h, ell(Q, (0.105, 1.925, 0.365), (0.060, 0.030, 0.065), 0.4), 0.025)
        h = smin(h, ell(Q, (0.125, 1.985, 0.20), (0.065, 0.055, 0.06)), 0.04)
        h = cut(h, ell(Q, (0.120, 1.880, 0.400), (0.032, 0.024, 0.032)), 0.016)
        h = cut(h, ell(Q, (0.050, 1.695, 0.622), (0.024, 0.020, 0.028)), 0.010)
        d = smin(d, h, 0.07)
        e = turn(Q, (0.255, 1.895, 0.155), 0.30, 0.0, -1.25)
        d = smin(d, cut(ell(e, (0, 0, 0), (0.050, 0.120, 0.026)), ell(e, (0, 0.0, 0.028), (0.032, 0.095, 0.020)), 0.010), 0.025)
        d = smin(d, union(cap(P, (0, 1.05, -0.17), (0, 0.76, -0.30), 0.034, 0.022), cap(P, (0, 0.76, -0.30), (0, 0.42, -0.32), 0.020, 0.015), k=0.02), 0.04)
        return d + 0.005 * fbm(P, 9, 3, 2)

    def jaw(P):
        Q = ax(P)
        return union(cap(Q, (0.05, 1.715, 0.30), (0.025, 1.620, 0.525), 0.062, 0.040), cap(Q, (0, 1.69, 0.33), (0, 1.612, 0.535), 0.060, 0.042), k=0.03)

    def col(v, n):
        g = fbm(v, 5, 3, 3)
        c = lerp(np.tile([0.115, 0.058, 0.034], (len(v), 1)), [0.235, 0.125, 0.072], 0.5 + 0.9 * g)
        c = lerp(c, [0.33, 0.20, 0.13], sm(0.1, 0.7, n[:, 2]) * sm(0.24, 0.10, np.abs(v[:, 0])) * sm(1.02, 1.12, v[:, 1]) * sm(1.58, 1.45, v[:, 1]) * 0.6)
        mane = sm(1.56, 1.74, v[:, 1]) * sm(0.22, 0.04, v[:, 2])
        c = lerp(c, [0.030, 0.018, 0.014], mane)
        c = lerp(c, [0.055, 0.032, 0.022], sm(0.84, 0.60, v[:, 1]) * (np.abs(v[:, 0]) < 0.50))
        c = lerp(c, [0.17, 0.10, 0.085], sm(0.50, 0.58, v[:, 2]) * (v[:, 1] > 1.5))
        return lerp(c, [0.016, 0.013, 0.013], sm(0.14, 0.09, v[:, 1]))
    m.skin(body, (-0.90, -0.02, -0.42), (0.90, 2.12, 0.70), col, share=1.4)
    m.skin(jaw, (-0.16, 1.54, 0.20), (0.16, 1.80, 0.60), lambda v, n: lerp(np.tile([0.10, 0.06, 0.045], (len(v), 1)), [0.26, 0.10, 0.10], sm(0.2, 0.8, n[:, 1])), 0.028, kind=("skin", 0.7), bone="Jaw")
    iv = (0.56, 0.47, 0.33)
    rg = np.linspace(0, 1, 13)
    m.tube(curve((0.13, 1.995, 0.19), (0.56, 1.98, 0.14), (0.45, 2.36, 0.40), 13), 0.066 * (1 - rg) ** 0.75 + 0.004, iv, 1, "Head", 9, both=True)
    m.tube([(0.046 * np.cos(a), 1.625 + 0.046 * np.sin(a), 0.635) for a in np.linspace(0, 2 * np.pi, 13)], [0.010] * 13, (0.70, 0.46, 0.14), 1, "Head", 6, kind=("metal", 0.4))
    bk, tp = (0.025, 0.016, 0.013), (0.13, 0.075, 0.045)
    bristles(m, [(0, 2.02, 0.30), (0, 2.02, 0.10), (0, 1.90, -0.12), (0, 1.66, -0.24), (0, 1.44, -0.26)], 90, 0.20, 0.015, bk, tp, lambda p: "Head" if p[1] > 1.84 else "Chest", 3, 0.06, (0, 0.35, -0.9))
    bristles(m, [(0, 1.60, 0.50), (0, 1.60, 0.40)], 16, 0.18, 0.012, bk, tp, "Jaw", 5, 0.02, (0, -1, 0.05))
    bristles(m, [(0, 0.46, -0.32), (0, 0.38, -0.32)], 20, 0.17, 0.012, bk, tp, "Tail3", 6, 0.015, (0, -1, -0.1))
    for s in (1, -1):
        bristles(m, [(s * 0.25, 0.27, -0.10), (s * 0.25, 0.17, -0.04)], 22, 0.11, 0.011, bk, tp, "Foot" + ("L" if s > 0 else "R"), 8, 0.035, (s * 0.2, -1, -0.15))
    eyeball(m, (0.120, 1.882, 0.398), 0.030, (0.90, 0.16, 0.02), "Head", (0.8, 0.05, 1.0))

    def strap(P):
        q = P - V3([0.0, 1.36, 0.0])
        t = np.abs(q @ (V3([0.62, 0.78, 0.0]))) - 0.040
        s = union(ell(ax(P), (0, 1.44, 0.00), (0.36, 0.30, 0.235)), ell(ax(P), (0, 1.12, 0.01), (0.245, 0.24, 0.190)), ell(ax(P), (0.155, 1.49, 0.165), (0.165, 0.115, 0.095)), ell(ax(P), (0.20, 1.36, -0.14), (0.16, 0.20, 0.10)), k=0.08)
        d = np.maximum(np.maximum(np.abs(s - 0.020) - 0.011, t), np.maximum(P[..., 1] - 1.68, 1.02 - P[..., 1]))
        return d

    def belt(P):
        s = ell(ax(P), (0, 1.00, 0.0), (0.262, 0.30, 0.205))
        d = np.maximum(np.abs(s - 0.018) - 0.016, np.abs(P[..., 1] - 1.00) - 0.050)
        return union(d, np.maximum(ell(P, (0, 1.00, 0.225), (0.085, 0.085, 0.026)), -1), k=0.006)

    def skirt(P):
        a = np.arctan2(P[..., 0], P[..., 2])
        r = np.linalg.norm(P[..., [0, 2]] * V3([0.80, 1.0]), axis=-1)
        R = 0.205 + 0.26 * np.clip(0.98 - P[..., 1], 0, 0.5)
        seg = np.abs(((a / (2 * np.pi) * 12 + 0.5) % 1.0) - 0.5)
        d = np.maximum(np.maximum(np.abs(r - R) - 0.011, P[..., 1] - 0.985), 0.66 + 0.05 * np.cos(a * 2) - P[..., 1])
        return np.maximum(d, (seg - 0.455) * r * 0.5)
    lea, led, brz = [0.085, 0.045, 0.026], [0.19, 0.105, 0.055], [0.50, 0.31, 0.11]
    lc = lambda v, n: lerp(np.tile(lea, (len(v), 1)), led, 0.5 + 0.8 * fbm(v, 11, 2, 3))
    m.skin(strap, (-0.48, 0.98, -0.34), (0.48, 1.72, 0.34), lc, 0.026, kind=("skin", 0.6), share=0.4)
    m.skin(skirt, (-0.52, 0.56, -0.42), (0.52, 1.02, 0.42), lambda v, n: lerp(lc(v, n), brz, sm(0.735, 0.72, v[:, 1] - 0.05 * np.cos(np.arctan2(v[:, 0], v[:, 2]) * 2)) * 0.9), 0.022, kind=("skin", 0.6), share=0.5)
    m.skin(belt, (-0.34, 0.90, -0.30), (0.34, 1.10, 0.30), lambda v, n: lerp(lc(v, n) * 0.7, brz, sm(0.095, 0.085, np.linalg.norm(v[:, :2] - [0, 1.0], axis=1)) * (v[:, 2] > 0.15)), 0.022, kind=("metal", 0.6), share=0.35)
    a, b = V3(el), V3(wr)
    d = (b - a) / np.linalg.norm(b - a)
    m.tube([a + d * 0.10, a + d * 0.11, a + d * 0.19, a + d * 0.27, a + d * 0.28], [0.085, 0.102, 0.094, 0.080, 0.064], lea, 1, "Fore?", 12, both=True, kind=("skin", 0.6))
    for t in (0.125, 0.255):
        m.tube([a + d * (t - 0.012), a + d * (t - 0.008), a + d * (t + 0.008), a + d * (t + 0.012)], [0.088, 0.106 - t * 0.06, 0.106 - t * 0.06, 0.080], brz, 1, "Fore?", 12, both=True, kind=("metal", 0.5))
    # pelat bahu kanan bertumpuk
    from make_mobs import mesh
    for k in range(3):
        cc, rr = V3([-0.46 - 0.030 * k, 1.645 - 0.060 * k, 0.0]), V3([0.195, 0.150, 0.195]) * (1 + 0.05 * k)
        v, f, n = mesh(lambda P: np.maximum(np.abs(ell(P, cc, rr)) - 0.012, cc[1] - 0.01 - P[..., 1]), cc - rr * 1.2, cc + rr * 1.2, 0.040)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fnv * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        m.parts.append([v, f, n, lerp(np.tile([0.15, 0.14, 0.14], (len(v), 1)), brz, sm(cc[1] + 0.028, cc[1] + 0.008, v[:, 1])), 1, "ArmR", {"kind": ("metal", 0.8), "keep": True}])
    m.tube([(-0.50, 1.76, 0.0), (-0.57, 1.86, 0.0), (-0.66, 1.93, 0.0)], [0.036, 0.022, 0.003], iv, 1, "ArmR", 7)
    m.fur = lambda v: np.clip(sm(1.56, 1.74, v[:, 1]) * sm(0.22, 0.05, v[:, 2]) + 0.5 * sm(0.84, 0.64, v[:, 1]) * sm(0.14, 0.3, v[:, 1]), 0, 1) * (np.abs(v[:, 0]) < 0.40)
    return m


def scorpion():
    """Kalajengking padang pasir: pelat punggung bertumpang, pedipalpus bercapit gembung, ekor beruas lima dengan kantong bisa."""
    m = Mob(0.036)
    m.tris, m.kind, m.horn = 12000, ("chitin", 1.0), ("chitin", 0.8)
    m.bone("Root", None, (0, 0.42, 0), (0, 0.42, -0.4), 0.3)
    m.bone("Head", "Root", (0, 0.44, 0.34), (0, 0.44, 0.60), 0.16)
    tail = [(0, 0.46, -0.78), (0, 0.66, -1.08), (0, 1.02, -1.24), (0, 1.40, -1.10), (0, 1.64, -0.78)]
    for i in range(4):
        m.bone("Tail%d" % (i + 1), "Root" if i == 0 else "Tail%d" % i, tail[i], tail[i + 1], 0.11)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.26, 0.40, 0.44), (s * 0.66, 0.50, 0.74), 0.07)
        m.bone("Claw" + sd, "Arm" + sd, (s * 0.66, 0.48, 0.76), (s * 0.58, 0.46, 1.30), 0.13)

    def body(P):
        Q = ax(P)
        d = ell(Q, (0, 0.43, 0.36), (0.300, 0.150, 0.330))                                     # kepala-dada
        d = d + 0.010 * np.clip(1 - np.abs(Q[..., 0] - 0.05 - 0.25 * np.abs(P[..., 2] - 0.4)) * 30, 0, 1) * (P[..., 1] > 0.45)
        for i in range(7):                                                                    # pelat perut
            z = 0.10 - i * 0.125
            w = 0.335 - 0.020 * abs(i - 2.2) ** 1.5
            e = ell(Q, (0, 0.43, z), (w, 0.165 + 0.012 * (3 - abs(i - 3)), 0.105), -0.16)
            d = smin(d, e, 0.016)
        for i in range(4):
            a, b = V3(tail[i]), V3(tail[i + 1])
            u = (b - a) / np.linalg.norm(b - a)
            r = 0.118 - i * 0.010
            s1 = union(cap(Q, a + u * 0.05, b - u * 0.05, r * 0.92, r), ell(Q, b - u * 0.06, (r * 1.10,) * 3), k=0.02)
            s1 = smin(s1, cap(Q, a + u * 0.06 + V3([0.06, 0, 0]), b - u * 0.05 + V3([0.075, 0, 0]), 0.030, 0.038), 0.015)     # rusuk memanjang
            d = smin(d, s1, 0.010)
        d = smin(d, ell(Q, (0, 1.685, -0.655), (0.105, 0.110, 0.150), 0.35), 0.014)
        for c0, c1, r0, r1 in (((0.22, 0.39, 0.46), (0.42, 0.42, 0.52), 0.060, 0.070), ((0.42, 0.42, 0.52), (0.64, 0.52, 0.60), 0.068, 0.080), ((0.64, 0.52, 0.60), (0.66, 0.49, 0.80), 0.076, 0.066)):
            d = smin(d, cap(Q, c0, c1, r0, r1), 0.016)
        claw = ell(Q, (0.635, 0.475, 0.945), (0.150, 0.118, 0.185))
        claw = smin(claw, cap(Q, (0.715, 0.475, 1.04), (0.685, 0.470, 1.26), 0.064, 0.046), 0.03)
        claw = smin(claw, cap(Q, (0.685, 0.470, 1.26), (0.590, 0.465, 1.43), 0.046, 0.012), 0.02)
        claw = smin(claw, ell(Q, (0.635, 0.56, 0.93), (0.07, 0.04, 0.13)), 0.03)
        thumb = union(cap(Q, (0.545, 0.475, 1.07), (0.500, 0.465, 1.24), 0.050, 0.038), cap(Q, (0.500, 0.465, 1.24), (0.560, 0.462, 1.40), 0.038, 0.010), k=0.02)
        d = np.minimum(d, union(claw, thumb, k=0.010))
        ch = union(cap(Q, (0.060, 0.42, 0.62), (0.060, 0.40, 0.76), 0.052, 0.040), cap(Q, (0.060, 0.40, 0.76), (0.035, 0.365, 0.83), 0.030, 0.010), k=0.02)
        return smin(d, ch, 0.014) + 0.004 * fbm(P, 16, 3, 2)

    def col(v, n):
        g = fbm(v, 5, 2, 3)
        c = lerp(np.tile([0.17, 0.022, 0.014], (len(v), 1)), [0.34, 0.062, 0.022], 0.5 + 0.9 * g)
        c = lerp(c, [0.050, 0.012, 0.012], sm(0.35, 0.9, np.abs(np.sin((v[:, 2] - 0.10) * 25.1))) * 0.0 + sm(0.50, 0.62, v[:, 1]) * sm(0.16, 0.02, np.abs(v[:, 0])) * (v[:, 2] < 0.7) * (v[:, 2] > -0.8) * 0.75)
        c = lerp(c, [0.44, 0.22, 0.085], sm(0.38, 0.30, v[:, 1]))
        c = lerp(c, [0.040, 0.010, 0.010], sm(1.16, 1.34, v[:, 2]))
        c = lerp(c, [0.060, 0.014, 0.012], sm(1.40, 1.66, v[:, 1]) * (v[:, 2] < -0.4) * 0.8)
        return c
    m.skin(body, (-0.90, 0.18, -1.42), (0.90, 1.84, 1.48), col)
    m.tube(curve((0, 1.72, -0.54), (0, 1.80, -0.30), (0, 1.56, -0.16), 9), [0.060, 0.054, 0.046, 0.038, 0.030, 0.022, 0.014, 0.008, 0.002], (0.035, 0.010, 0.010), 1, "Tail4", 9)
    m.tube(curve((0, 1.72, -0.20), (0, 1.66, -0.165), (0, 1.56, -0.16), 4), [0.018, 0.015, 0.010, 0.003], (0.75, 1.0, 0.15), 2, "Tail4", 7)
    for i, z in enumerate((0.40, 0.24, 0.07, -0.11)):
        for s, sd in ((1, "L"), (-1, "R")):
            k = V3([s, 1, 1])
            dz = (0.34, 0.12, -0.16, -0.46)[i]
            pts = [V3(q, float) * k for q in ((0.24, 0.36, z), (0.44, 0.52, z + dz * 0.25), (0.78, 0.60, z + dz * 0.60), (0.96, 0.28, z + dz * 0.85), (1.10, 0.015, z + dz * 1.05))]
            m.bone("Bug%d%s" % (i, sd), "Root", pts[0], pts[0], 0.01)
            cc = (0.20, 0.034, 0.018)
            for a, b, r0, r1 in zip(pts[:-1], pts[1:], (0.052, 0.050, 0.038, 0.026), (0.046, 0.040, 0.026, 0.004)):
                q = (a + b) / 2 + V3([0, 0.02, 0])
                m.tube([a, a * 0.85 + q * 0.15, q, b * 0.9 + q * 0.1, b], [r0 * 0.75, r0, r0 * 1.08, r1 * 1.1, r1 * 0.8], cc, 1, "Bug%d%s" % (i, sd), 8)
                for h in range(3):
                    p = a + (b - a) * (0.25 + 0.25 * h)
                    m.tube([p, p + V3([0.02 * s, 0.075 - 0.05 * (h % 2) * 2, 0.02])], [0.006, 0.001], (0.30, 0.12, 0.05), 1, "Bug%d%s" % (i, sd), 3)
    eyeball(m, (0.040, 0.570, 0.46), 0.030, (0.02, 0.01, 0.01), "Head", (0.5, 0.8, 0.5))
    for x, y, z, r in ((0.165, 0.525, 0.585, 0.016), (0.195, 0.510, 0.555, 0.013), (0.135, 0.530, 0.615, 0.013)):
        ball(m, (x, y, z), r, (1.0, 0.45, 0.08), "Head", "eye", 2, both=True)
    return m


def owl():
    """Burung hantu (pet): cakram wajah, mata besar, jambul telinga, sayap berbulu dua ruas, ekor kipas, kaki bercakar."""
    m = Mob(0.030)
    m.tris, m.flow, m.kind, m.horn = 8000, DOWN, ("feather", 0.55), ("feather", 0.45)
    m.bone("Root", None, (0, 0.42, 0), (0, 0.55, 0), 0.20)
    m.bone("Head", "Root", (0, 0.74, 0.03), (0, 0.92, 0.05), 0.18)
    m.bone("Tail1", "Root", (0, 0.26, -0.14), (0, 0.06, -0.34), 0.06)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Wing" + sd, "Root", (s * 0.19, 0.62, -0.02), (s * 0.50, 0.66, -0.04), 0.03)
        m.bone("Tip" + sd, "Wing" + sd, (s * 0.50, 0.66, -0.04), (s * 0.92, 0.62, -0.10), 0.02)
        m.bone("Leg" + sd, "Root", (s * 0.09, 0.24, 0.04), (s * 0.09, 0.06, 0.08), 0.03)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.46, 0.0), (0.215, 0.27, 0.205), 0.12), ell(Q, (0, 0.60, 0.02), (0.19, 0.17, 0.18)), k=0.06)
        h = union(ell(Q, (0, 0.84, 0.02), (0.205, 0.165, 0.175)), ell(Q, (0.090, 0.835, 0.125), (0.105, 0.115, 0.070)), k=0.04)
        h = cut(h, ell(Q, (0.088, 0.838, 0.225), (0.070, 0.074, 0.050)), 0.030)
        h = smin(h, cap(Q, (0.025, 0.90, 0.185), (0.125, 0.975, 0.125), 0.022, 0.030), 0.02)
        h = smin(h, cap(Q, (0.125, 0.965, 0.06), (0.185, 1.10, 0.02), 0.040, 0.008), 0.03)
        d = smin(d, h, 0.05)
        d = smin(d, cap(Q, (0.090, 0.28, 0.03), (0.092, 0.13, 0.06), 0.060, 0.036), 0.03)
        return d + 0.003 * fbm(P, 14, 2, 2)

    def col(v, n):
        g = fbm(v, 8, 2, 3)
        c = lerp(np.tile([0.11, 0.060, 0.030], (len(v), 1)), [0.25, 0.150, 0.075], 0.5 + 0.9 * g)
        front = sm(0.0, 0.5, n[:, 2]) * sm(0.19, 0.10, np.abs(v[:, 0])) * (v[:, 1] < 0.72)
        bars = 0.5 + 0.5 * np.sin(v[:, 1] * 95 + 2.5 * np.cos(v[:, 0] * 42))
        c = lerp(c, [0.62, 0.48, 0.31], front * (0.45 + 0.55 * sm(0.25, 0.6, bars)))
        r = np.linalg.norm((ax(v) - V3([0.088, 0.838, 0.0]))[:, :2], axis=1)
        f = (v[:, 2] > 0.09) * (v[:, 1] > 0.70)
        c = lerp(c, [0.66, 0.53, 0.37], f * sm(0.118, 0.095, r))
        c = lerp(c, [0.045, 0.025, 0.014], f * np.clip(1 - np.abs(r - 0.113) * 70, 0, 1))
        return lerp(c, [0.05, 0.028, 0.016], sm(0.98, 1.06, v[:, 1]))
    m.skin(body, (-0.32, 0.06, -0.32), (0.32, 1.16, 0.32), col)
    eyeball(m, (0.088, 0.838, 0.168), 0.050, (1.0, 0.50, 0.03), "Head", (0.22, 0.0, 1.0))
    ball(m, (0, 0.795, 0.205), 0.030, (0.16, 0.12, 0.07), "Head", "horn", sq=(0.8, 1.2, 1.0))
    m.tube(curve((0, 0.800, 0.215), (0, 0.775, 0.262), (0, 0.735, 0.235), 5), [0.024, 0.022, 0.016, 0.009, 0.002], (0.15, 0.11, 0.06), 1, "Head", 7, kind="horn")
    # bulu sayap dan ekor: bilah bertumpuk
    def quill(p, d, L, w, c, bone, up):
        p, d, up = V3(p, float), V3(d, float), V3(up, float)
        d = d / np.linalg.norm(d)
        sd = np.cross(d, up)
        sd /= np.linalg.norm(sd)
        V, F = [], []
        for i, (t, k) in enumerate(((0, 0.35), (0.25, 0.9), (0.6, 1.0), (0.85, 0.75), (1.0, 0.12))):
            q = p + d * L * t - up * 0.10 * L * t * t
            V += [q - sd * w * k, q + up * w * 0.16, q + sd * w * k]
            if i:
                a = (i - 1) * 3
                F += [[a, a + 3, a + 1], [a + 1, a + 3, a + 4], [a + 1, a + 4, a + 2], [a + 2, a + 4, a + 5]]
        V = V3(V)
        t = np.repeat([0, 0.25, 0.6, 0.85, 1.0], 3)[:, None]
        band = 0.5 + 0.5 * np.sin(t * 20)
        m.sheet(V, F, np.array(c) * (0.55 + 0.75 * band), bone, kind=("feather", 0.3))
    a, b = [0.17, 0.095, 0.048], [0.27, 0.165, 0.085]
    for s, sd in ((1, "L"), (-1, "R")):
        k = V3([s, 1, 1])
        m.tube([V3((0.14, 0.62, -0.01)) * k, V3((0.32, 0.665, -0.01)) * k, V3((0.50, 0.66, -0.03)) * k], [0.060, 0.050, 0.036], a, 1, "Wing" + sd, 8)
        m.tube([V3((0.50, 0.66, -0.03)) * k, V3((0.72, 0.655, -0.05)) * k, V3((0.90, 0.62, -0.09)) * k], [0.036, 0.026, 0.008], a, 1, "Tip" + sd, 8)
        for i in range(8):
            t = i / 7
            quill(V3((0.18 + 0.33 * t, 0.645, -0.03)) * k, V3((0.10 + 0.22 * t, -0.10, -1.0)) * k, 0.34 + 0.05 * t, 0.045, a if i % 2 else b, "Wing" + sd, (0, 1, 0))
        for i in range(8):
            t = i / 7
            quill(V3((0.52 + 0.37 * t, 0.645 - 0.02 * t, -0.05 - 0.03 * t)) * k, V3((0.32 + 1.5 * t * t, -0.08, -1.0 + 0.55 * t)) * k, 0.38 + 0.06 * np.sin(t * 3), 0.040, a if i % 2 else b, "Tip" + sd, (0, 1, 0))
        for i in range(9):
            t = i / 8
            quill(V3((0.17 + 0.62 * t, 0.682 - 0.01 * t, -0.005 - 0.04 * t)) * k, V3((0.10 + 0.5 * t, -0.02, -1.0)) * k, 0.20, 0.046, b, ("Wing" if t < 0.5 else "Tip") + sd, (0, 1, 0))
        for a0 in (-0.5, 0.0, 0.5):
            m.tube(curve(V3((0.092, 0.11, 0.065)) * k, V3((0.092 + 0.05 * a0, 0.10, 0.12)) * k, V3((0.092 + 0.08 * a0, 0.035, 0.145)) * k, 5), [0.018, 0.016, 0.012, 0.007, 0.001], (0.30, 0.20, 0.08), 1, "Leg" + sd, 6, kind="horn")
    for i in range(7):
        t = (i - 3) / 3
        quill((0.05 * t, 0.30, -0.15), (0.42 * t, -0.75, -0.85), 0.34 - 0.04 * abs(t), 0.045, a if i % 2 else b, "Tail1", (0, 0.75, -0.6))
    return m


# ---------------------------------------------------------------- tunggangan dan pet (godot/creatures, nama tulang mengikuti beast.gd)

def _locks(m, roots, tips, count, r, c1, c2, seed, bone=None, sag=0.10, wave=0.03, seg=7):
    """Helai rambut panjang (surai, ekor): dari garis roots ke garis tips."""
    rng = np.random.default_rng(seed)
    R, T = V3(roots, float), V3(tips, float)

    def at(L, t):
        k = min(int(t * (len(L) - 1)), len(L) - 2)
        return L[k] + (L[k + 1] - L[k]) * (t * (len(L) - 1) - k)
    for i in range(count):
        t = (i + rng.random()) / count
        a, b = at(R, t), at(T, t)
        a = a + rng.normal(size=3) * 0.010
        b = a + (b - a) * rng.uniform(0.72, 1.12) + rng.normal(size=3) * 0.035
        pts = curve(a, (a + b) / 2 + V3([rng.normal() * sag * 0.5, sag, rng.normal() * sag * 0.3]), b, seg)
        ph = rng.uniform(0, 6)
        pts = pts + np.stack([np.sin(np.linspace(0, 5, seg) + ph), np.zeros(seg), np.cos(np.linspace(0, 4, seg) + ph)], 1) * wave * np.linspace(0, 1, seg)[:, None]
        q = np.linspace(0, 1, seg)
        v, f = tube(pts, r * (0.55 + 0.9 * np.sin(np.pi * (0.25 + 0.72 * q))) * (1 - q ** 3) + 0.001, 4)
        k = np.repeat(q, 4)
        k = np.concatenate([k, [0, 1]])[:, None]
        m.parts.append([v, f, normals(v, f), np.array(c1) * (1 - k) + np.array(c2) * k * rng.uniform(0.75, 1.2), 1, bone, {"kind": ("fur", 0.45), "keep": True}])


HEAD_O, HEAD_A, HEAD_U = V3([0, 1.985, 1.00], float), V3([0, -0.72, 0.694], float), V3([0, 0.694, 0.72], float)
HEAD_K = (0.87, 1.11, 1.10)           # panjang, tebal, lebar: muka pendek dengan rahang dalam
EYE = (0.185, 0.030, 0.0835)          # sepanjang muka, ke arah dahi, ke samping


def _face(P):
    """Koordinat muka: jarak dari tengkuk ke moncong, tinggi ke arah dahi, jarak ke samping."""
    q = P - HEAD_O
    return q @ HEAD_A / HEAD_K[0], q @ HEAD_U / HEAD_K[1], np.abs(P[..., 0]) / HEAD_K[2]


def _horse_head(P):
    """Kepala kuda: dahi lebar, rahang bulat dalam, batang hidung lurus, lubang hidung dan bibir jelas, kelopak mata."""
    from scipy.interpolate import PchipInterpolator as PI
    t, u, x = _face(P)
    F = np.stack([x, u, t], -1)
    k = (-0.08, 0.00, 0.08, 0.16, 0.24, 0.32, 0.40, 0.48, 0.55, 0.60, 0.635)
    tc = np.clip(t, k[0], k[-1])
    up = PI(k, (0.045, 0.070, 0.088, 0.090, 0.080, 0.069, 0.058, 0.050, 0.043, 0.027, 0.005))(tc)
    dn = PI(k, (-0.060, -0.105, -0.155, -0.186, -0.184, -0.148, -0.105, -0.083, -0.079, -0.070, -0.048))(tc)
    hw = PI(k, (0.055, 0.074, 0.090, 0.093, 0.080, 0.064, 0.053, 0.049, 0.053, 0.048, 0.026))(tc)
    mid, h = (up + dn) / 2 + 0.012, (up - dn) / 2
    v = (u - mid) / h
    w = hw * (1 - 0.30 * np.clip(-v, 0, 1.2) ** 1.3 - 0.10 * np.clip(v, 0, 1.2) ** 2)
    r = (np.abs(x / w) ** 2.35 + np.abs(v) ** 2.35 + 1e-9) ** (1 / 2.35)
    d = (r - 1) * np.minimum(w, h) * 0.80
    d = np.maximum(d, np.maximum(-0.085 - t, t - 0.640) * 0.9)
    d = smin(d, ell(F, (0.050, -0.078, 0.185), (0.038, 0.094, 0.098)), 0.022)                 # otot rahang
    d = smin(d, cap(F, (0.074, 0.000, 0.215), (0.056, -0.006, 0.375), 0.012, 0.007), 0.016)   # rusuk pipi
    d = smin(d, cap(F, (0.020, 0.064, 0.30), (0.016, 0.046, 0.47), 0.020, 0.018), 0.020)      # tulang hidung
    d = smin(d, ell(F, (0.031, 0.012, 0.560), (0.029, 0.035, 0.046)), 0.016)                  # cuping hidung
    d = smin(d, ell(F, (0.000, -0.020, 0.606), (0.040, 0.034, 0.030)), 0.018)                 # bibir atas
    d = smin(d, ell(F, (0.000, -0.069, 0.566), (0.031, 0.018, 0.040)), 0.012)                 # bibir bawah
    d = smin(d, ell(F, (0.000, -0.078, 0.518), (0.025, 0.015, 0.038)), 0.022)                 # dagu
    line = np.abs(u + 0.044 + 0.10 * (0.60 - t))
    d = cut(d, np.maximum(np.maximum(line - 0.0026, 0.480 - t), -0.0075 - d), 0.004)                                 # belahan mulut
    n = ell(F, (0.060, 0.013, 0.556), (0.026, 0.0185, 0.0235))
    d = cut(d, n, 0.007)                                                                      # lubang hidung
    d = cut(d, cap(F, (0.061, 0.022, 0.548), (0.056, 0.032, 0.520), 0.006, 0.002), 0.006)
    e = F - V3([EYE[2], EYE[1], EYE[0]])
    d = smin(d, cap(F, (0.070, 0.062, 0.140), (0.080, 0.052, 0.208), 0.019, 0.013), 0.018)    # tulang alis
    d = smin(d, ell(e, (-0.006, 0, 0), (0.027, 0.032, 0.039)), 0.012)                         # kelopak
    a = np.sqrt((e[..., 2] / 0.0275) ** 2 + ((e[..., 1] + 0.10 * e[..., 2]) / 0.0165) ** 2) - 1
    d = cut(d, np.maximum(a * 0.0165, -0.004 - e[..., 0]), 0.004)                            # celah mata
    d = cut(d, ell(F, (0.088, 0.070, 0.092), (0.020, 0.020, 0.030)), 0.020)                   # cekung di atas mata
    q = turn(ax(P), (0.056, 2.120, 1.000), 0.18, -0.20, -0.14)                                # telinga
    ear = ell(q, (0, 0, 0), (0.034 , 0.098, 0.028))
    ear = np.maximum(ear, q[..., 1] * 0.55 + np.abs(q[..., 0]) * 0.83 - 0.052)
    ear = cut(ear, ell(q, (0, 0.006, 0.026), (0.021, 0.074, 0.021)), 0.006)
    return smin(d, ear, 0.016)


def _equine(kind):
    """Kuda: dada dalam, leher berotot, kepala kering, kaki bersendi jelas, surai dan ekor berhelai. Ukuran asli (m)."""
    m = Mob(0.044)
    m.tris, m.flow, m.size = 27000, BACK, 2048
    m.kind = lambda P, n: [(w := np.clip(sm(0.46, 0.38, _face(P)[0]) * sm(0.08, 0.13, P[:, 1]), 0, 1), "fur", 0.38), (1 - w, "skin", 0.5)]
    if kind in ("unicorn", "pegasus"):        # bulu putih: gurat halus saja supaya tidak tampak berbintik
        m.kind = lambda P, n: [(0.30, "fur", 0.38), (0.30 * sm(0.40, 0.50, _face(P)[0]), "skin", 0.5), (0.70 - 0.30 * sm(0.40, 0.50, _face(P)[0]), "plain", 1.0)]
    pal = {"horse": ([0.075, 0.030, 0.013], [0.175, 0.078, 0.034], [0.014, 0.010, 0.009], [0.016, 0.011, 0.010], [0.060, 0.040, 0.030]),
           "pony": ([0.33, 0.175, 0.060], [0.54, 0.32, 0.130], [0.52, 0.42, 0.28], [0.72, 0.62, 0.44], [0.90, 0.82, 0.66]),
           "unicorn": ([0.66, 0.66, 0.72], [0.86, 0.86, 0.90], [0.50, 0.46, 0.56], [0.48, 0.40, 0.72], [0.82, 0.74, 0.95]),
           "pegasus": ([0.62, 0.64, 0.70], [0.88, 0.89, 0.92], [0.46, 0.47, 0.54], [0.70, 0.72, 0.80], [0.95, 0.95, 0.98])}[kind]
    b = m.bone
    b("hips", None, (0, 1.26, -0.50), (0, 1.24, -0.72), 0.24)
    b("spine", "hips", (0, 1.26, -0.18), (0, 1.24, 0.10), 0.27)
    b("chest", "spine", (0, 1.24, 0.26), (0, 1.26, 0.48), 0.26)
    b("neck1", "chest", (0, 1.36, 0.60), (0, 1.60, 0.80), 0.16)
    b("neck2", "neck1", (0, 1.62, 0.82), (0, 1.90, 0.99), 0.12)
    b("head", "neck2", (0, 1.96, 1.03), (0, 1.62, 1.42), 0.09)
    b("tail1", "hips", (0, 1.42, -0.84), (0, 1.16, -1.00), 0.05)
    b("tail2", "tail1", (0, 1.16, -1.00), (0, 0.86, -1.06), 0.05)
    b("tail3", "tail2", (0, 0.86, -1.06), (0, 0.50, -1.07), 0.05)
    for s, sd in ((1, "L"), (-1, "R")):
        b("legF%s1" % sd, "chest", (s * 0.155, 1.02, 0.43), (s * 0.145, 0.56, 0.47), 0.085)
        b("legF%s2" % sd, "legF%s1" % sd, (s * 0.145, 0.55, 0.47), (s * 0.145, 0.20, 0.47), 0.045)
        b("legF%s3" % sd, "legF%s2" % sd, (s * 0.145, 0.19, 0.47), (s * 0.145, 0.03, 0.55), 0.045)
        b("legH%s1" % sd, "hips", (s * 0.145, 1.14, -0.60), (s * 0.155, 0.88, -0.50), 0.13)
        b("legH%s2" % sd, "legH%s1" % sd, (s * 0.155, 0.87, -0.50), (s * 0.145, 0.58, -0.81), 0.075)
        b("legH%s3" % sd, "legH%s2" % sd, (s * 0.145, 0.57, -0.82), (s * 0.145, 0.03, -0.68), 0.045)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.17, 0.02), (0.265, 0.285, 0.54)), ell(Q, (0, 1.17, 0.44), (0.225, 0.315, 0.27)), ell(Q, (0, 1.235, -0.52), (0.245, 0.265, 0.34)), k=0.16)
        d = smin(d, ell(Q, (0, 1.43, 0.34), (0.060, 0.125, 0.27)), 0.12)
        d = smin(d, ell(Q, (0.085, 1.40, -0.60), (0.11, 0.10, 0.22)), 0.07)
        N = P * V3([1.35, 1, 1])
        d = smin(d, cap(N, (0, 1.30, 0.56), (0, 1.66, 0.84), 0.215, 0.150), 0.12)
        d = smin(d, cap(N, (0, 1.66, 0.84), (0, 1.94, 1.01), 0.150, 0.112), 0.08)
        d = smin(d, ell(Q, (0.075, 1.16, 0.64), (0.085, 0.13, 0.09)), 0.05)                   # otot dada
        d = smin(d, ell(Q, (0.155, 1.12, 0.42), (0.085, 0.29, 0.155), 0.18), 0.07)
        d = smin(d, ell(Q, (0.145, 1.10, -0.60), (0.115, 0.31, 0.235), -0.12), 0.08)
        f = union(cap(Q, (0.155, 0.96, 0.44), (0.145, 0.60, 0.465), 0.084, 0.047), ell(Q, (0.145, 0.545, 0.475), (0.050, 0.062, 0.052)), cap(Q, (0.145, 0.54, 0.468), (0.145, 0.21, 0.468), 0.036, 0.031),
                  ell(Q, (0.145, 0.185, 0.470), (0.040, 0.044, 0.046)), cap(Q, (0.145, 0.18, 0.475), (0.145, 0.085, 0.525), 0.036, 0.040), k=0.028)
        h = union(cap(Q, (0.155, 0.92, -0.52), (0.145, 0.62, -0.775), 0.110, 0.050), ell(Q, (0.145, 0.585, -0.825), (0.039, 0.080, 0.056), -0.3), cap(Q, (0.145, 0.56, -0.82), (0.145, 0.21, -0.755), 0.040, 0.033),
                  ell(Q, (0.145, 0.185, -0.745), (0.040, 0.044, 0.046)), cap(Q, (0.145, 0.18, -0.74), (0.145, 0.085, -0.69), 0.036, 0.040), k=0.028)
        d = smin(smin(d, f, 0.06), h, 0.06)
        for z in (0.545, -0.670):                                                             # kuku
            k = cap(Q, (0.145, 0.085, z - 0.012), (0.145, 0.012, z + 0.018), 0.050, 0.066)
            d = smin(d, np.maximum(k, -P[..., 1]), 0.010)
        d = smin(d, _horse_head(P), 0.05)
        d = smin(d, cap(P, (0, 1.42, -0.80), (0, 1.20, -0.96), 0.045, 0.028), 0.04)
        return d + 0.004 * fbm(P, 7, 3, 2)

    def col(v, n):
        g = fbm(v, 4, 3, 3)
        c = lerp(np.tile(pal[0], (len(v), 1)), pal[1], 0.55 + 0.8 * g + 0.2 * n[:, 1])
        t, u, x = _face(v)
        on = (v[:, 1] > 1.42) * (v[:, 2] > 0.95)                                               # hanya kepala
        pts = np.maximum(sm(0.66, 0.44, v[:, 1]), sm(0.40, 0.54, t + 0.03 * g) * on)
        c = lerp(c, pal[2], pts * (0.95 if kind != "pony" else 0.6))
        if kind == "horse":                                                                   # bintang putih di dahi, garis tipis ke hidung
            w = sm(0.030, 0.020, x + 0.16 * np.abs(t - 0.19)) + sm(0.011, 0.006, x + 0.004 * np.sin(t * 40)) * (t > 0.18) * sm(0.47, 0.42, t)
            c = lerp(c, [0.72, 0.70, 0.66], np.clip(w, 0, 1) * (u > 0.02) * on)
        if kind in ("unicorn", "pegasus"):
            c = lerp(c, [0.40, 0.30, 0.33], sm(0.47, 0.60, t + 0.05 * g) * on * 0.75)
        dark = [0.020, 0.014, 0.013] if kind in ("horse", "pony") else [0.16, 0.12, 0.14]
        rim = np.linalg.norm((np.stack([t - EYE[0], (u - EYE[1]) * 1.25], 1)), axis=1)
        c = lerp(c, dark, sm(0.044, 0.030, rim) * (x > 0.055) * on * 0.90)                       # kulit kelopak
        c = lerp(c, [0.060, 0.018, 0.018], sm(0.024, 0.012, np.linalg.norm(np.stack([t - 0.553, (u - 0.012) * 0.8], 1), axis=1)) * (x > 0.030) * on)
        lip = np.abs(u + 0.044 + 0.10 * (0.60 - t))
        c = lerp(c, dark, sm(0.007, 0.003, lip) * sm(0.455, 0.48, t) * on * 0.9)
        ear = sm(2.05, 2.08, v[:, 1]) * sm(0.35, 0.75, n[:, 2]) * (v[:, 2] > 0.97)
        c = lerp(c, np.array(pal[2]) * 0.8, ear * 0.7)
        hoofc = {"horse": [0.035, 0.028, 0.024], "pony": [0.20, 0.14, 0.09]}.get(kind, [0.60, 0.46, 0.20])
        return lerp(c, hoofc, sm(0.100, 0.085, v[:, 1]))
    # kepala memakai kisi halus sendiri dari medan yang sama; keduanya bertumpang tipis di leher
    m.skin(body, (-0.36, -0.01, -1.06), (0.36, 2.06, 0.965), col, step=0.030)
    m.skin(body, (-0.17, 1.44, 0.925), (0.17, 2.30, 1.58), col, step=0.0085, share=0.26)
    # surai: lapis dalam yang rapat, lalu helai panjang; jambul di dahi; ekor
    NK, TL = ("chest", "neck1", "neck2", "head"), ("hips", "tail1", "tail2", "tail3")
    crest = [(0.0, 1.545, 0.36), (0.0, 1.76, 0.64), (0.0, 1.99, 0.86), (0.0, 2.105, 0.985)]
    _locks(m, crest, [(0.135, 1.42, 0.40), (0.165, 1.52, 0.70), (0.145, 1.74, 0.94), (0.105, 1.93, 1.02)], 70, 0.0135, np.array(pal[3]) * 0.7, pal[3], 2, NK, 0.060, 0.008, 5)
    _locks(m, crest, [(0.185, 1.25, 0.42), (0.225, 1.32, 0.74), (0.190, 1.56, 0.98), (0.130, 1.80, 1.04)], 96, 0.0095, pal[3], pal[4], 3, NK, 0.085, 0.016, 6)
    _locks(m, crest[1:], [(-0.120, 1.62, 0.68), (-0.120, 1.82, 0.88), (-0.095, 1.97, 0.99)], 44, 0.0095, pal[3], pal[4], 5, NK, 0.060, 0.010, 5)
    _locks(m, [(-0.030, 2.105, 1.015), (0.030, 2.105, 1.015)], [(-0.050, 1.900, 1.205), (0.055, 1.880, 1.215)], 26, 0.0075, pal[3], pal[4], 6, "head", 0.045, 0.008, 5)
    _locks(m, [(-0.035, 1.43, -0.83), (0, 1.45, -0.84), (0.035, 1.43, -0.83)], [(-0.085, 0.42, -1.06), (0, 0.36, -1.12), (0.085, 0.42, -1.06)], 74, 0.0150, pal[3], pal[4], 8, TL, 0.0, 0.034, 8)
    _locks(m, [(-0.02, 1.38, -0.86), (0.02, 1.38, -0.86)], [(-0.07, 0.72, -1.14), (0.07, 0.72, -1.14)], 26, 0.0140, pal[3], pal[4], 9, TL, 0.0, 0.026, 7)
    eye = HEAD_O + HEAD_A * EYE[0] * HEAD_K[0] + HEAD_U * EYE[1] * HEAD_K[1] + V3([EYE[2] * HEAD_K[2], 0, 0])
    eyeball(m, eye, 0.0235, {"horse": (0.085, 0.035, 0.012), "pony": (0.11, 0.055, 0.018), "unicorn": (0.12, 0.09, 0.30)}.get(kind, (0.05, 0.09, 0.22)), "head", (1, -0.02, 0.30), wide=True)
    if kind == "unicorn":
        q = np.linspace(0, 1, 26)
        a = HEAD_O + HEAD_A * 0.115 + HEAD_U * 0.090
        e = a + V3([0, 0.47, 0.36])
        v, f = tube(a + (e - a) * q[:, None], 0.030 * (1 - q) ** 0.8 * (1 + 0.16 * np.sin(q * 60)) + 0.001, 10)
        m.parts.append([v, f, normals(v, f), np.tile([0.95, 0.80, 0.42], (len(v), 1)) * (0.75 + 0.35 * (np.sin((v[:, 1:2] - 2.0) * 106) > 0)), 2, "head", {"kind": "plain", "keep": True}])
    return m


def horse():
    return _equine("horse")


def pony():
    return _equine("pony")


def unicorn():
    return _equine("unicorn")


def pegasus():
    return _equine("pegasus")


def fox():
    """Rubah: badan ramping, moncong runcing, telinga besar, kaus kaki hitam, ekor lebat berujung putih. Tinggi telinga 1 satuan."""
    m = Mob(0.024)
    m.tris, m.flow = 9000, BACK
    m.kind = lambda P, n: [(w := sm(0.94, 0.90, P[:, 2]), "fur", 0.62), (1 - w, "skin", 0.4)]
    b = m.bone
    b("hips", None, (0, 0.56, -0.28), (0, 0.55, -0.42), 0.12)
    b("spine", "hips", (0, 0.57, -0.10), (0, 0.57, 0.08), 0.12)
    b("chest", "spine", (0, 0.56, 0.16), (0, 0.56, 0.30), 0.12)
    b("neck1", "chest", (0, 0.62, 0.38), (0, 0.72, 0.52), 0.09)
    b("head", "neck1", (0, 0.76, 0.58), (0, 0.70, 0.90), 0.08)
    tl = [(0, 0.58, -0.46), (0, 0.50, -0.68), (0, 0.42, -0.92), (0, 0.38, -1.18)]
    for i in range(3):
        b("tail%d" % (i + 1), "hips" if i == 0 else "tail%d" % i, tl[i], tl[i + 1], 0.07)
    for s, sd in ((1, "L"), (-1, "R")):
        b("legF%s1" % sd, "chest", (s * 0.075, 0.48, 0.27), (s * 0.072, 0.28, 0.27), 0.05)
        b("legF%s2" % sd, "legF%s1" % sd, (s * 0.072, 0.27, 0.27), (s * 0.072, 0.07, 0.28), 0.03)
        b("legF%s3" % sd, "legF%s2" % sd, (s * 0.072, 0.065, 0.28), (s * 0.072, 0.02, 0.33), 0.03)
        b("legH%s1" % sd, "hips", (s * 0.075, 0.52, -0.33), (s * 0.078, 0.36, -0.27), 0.07)
        b("legH%s2" % sd, "legH%s1" % sd, (s * 0.078, 0.35, -0.27), (s * 0.075, 0.20, -0.42), 0.04)
        b("legH%s3" % sd, "legH%s2" % sd, (s * 0.075, 0.195, -0.425), (s * 0.075, 0.02, -0.36), 0.03)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.56, 0.20), (0.115, 0.150, 0.20)), ell(Q, (0, 0.575, -0.06), (0.105, 0.120, 0.26)), ell(Q, (0, 0.570, -0.32), (0.112, 0.125, 0.16)), k=0.08)
        d = smin(d, cap(Q, (0, 0.61, 0.32), (0, 0.74, 0.54), 0.115, 0.085), 0.07)
        d = smin(d, ell(Q, (0.070, 0.50, 0.25), (0.050, 0.12, 0.075)), 0.04)
        d = smin(d, ell(Q, (0.072, 0.48, -0.32), (0.058, 0.13, 0.10), -0.1), 0.04)
        f = union(cap(Q, (0.073, 0.42, 0.27), (0.071, 0.26, 0.27), 0.040, 0.024), cap(Q, (0.071, 0.26, 0.27), (0.071, 0.06, 0.28), 0.023, 0.020), cap(Q, (0.071, 0.032, 0.285), (0.071, 0.026, 0.33), 0.026, 0.022), k=0.015)
        h = union(cap(Q, (0.077, 0.39, -0.28), (0.074, 0.215, -0.41), 0.050, 0.023), cap(Q, (0.074, 0.20, -0.425), (0.074, 0.05, -0.375), 0.021, 0.020), cap(Q, (0.074, 0.030, -0.37), (0.074, 0.026, -0.32), 0.026, 0.022), k=0.015)
        d = np.minimum(smin(d, f, 0.03), 9)
        d = smin(d, h, 0.03)
        k = union(ell(Q, (0, 0.775, 0.60), (0.098, 0.082, 0.105)), cap(Q, (0, 0.750, 0.68), (0, 0.708, 0.90), 0.048, 0.022), ell(Q, (0.060, 0.735, 0.60), (0.055, 0.050, 0.075)), k=0.035)
        k = smin(k, ell(Q, (0, 0.716, 0.920), (0.018, 0.015, 0.014)), 0.006)
        k = cut(k, ell(Q, (0.047, 0.787, 0.690), (0.014, 0.011, 0.014)), 0.008)
        d = smin(d, k, 0.045)
        e = turn(Q, (0.070, 0.905, 0.565), 0.20, -0.12, -0.22)
        d = smin(d, cut(ell(e, (0, 0, 0), (0.050, 0.108, 0.022)), ell(e, (0, 0.0, 0.020), (0.034, 0.086, 0.016)), 0.008), 0.016)
        for i in range(3):
            d = smin(d, cap(P, tl[i], tl[i + 1], (0.040, 0.090, 0.095)[i], (0.090, 0.095, 0.022)[i]), 0.04)
        return d + 0.004 * fbm(P, 12, 3, 2)

    def col(v, n):
        g = fbm(v, 9, 3, 3)
        c = lerp(np.tile([0.36, 0.105, 0.020], (len(v), 1)), [0.58, 0.200, 0.045], 0.5 + 0.9 * g)
        c = lerp(c, [0.24, 0.060, 0.015], sm(0.66, 0.72, v[:, 1]) * (v[:, 2] < 0.3) * 0.5)
        w = np.maximum(sm(0.50, 0.43, v[:, 1]) * sm(0.07, 0.03, np.abs(v[:, 0])) * (v[:, 2] > -0.3) * (v[:, 2] < 0.45), sm(0.745, 0.715, v[:, 1] + 0.16 * np.maximum(v[:, 2] - 0.66, 0)) * (v[:, 2] > 0.50))
        w = np.maximum(w, sm(0.64, 0.58, v[:, 1]) * sm(0.34, 0.40, v[:, 2]))
        c = lerp(c, [0.80, 0.74, 0.66], np.clip(w, 0, 1))
        c = lerp(c, [0.84, 0.80, 0.74], sm(-0.96, -1.03, v[:, 2] + 0.05 * g))
        c = lerp(c, [0.030, 0.020, 0.018], sm(0.27, 0.19, v[:, 1]) * (v[:, 2] > -0.5))
        c = lerp(c, [0.040, 0.025, 0.022], sm(0.90, 0.96, v[:, 1]) * (n[:, 2] < 0.3))
        return lerp(c, [0.014, 0.012, 0.012], sm(0.905, 0.915, v[:, 2]))
    m.skin(body, (-0.22, -0.01, -1.24), (0.22, 1.05, 0.97), col)
    eyeball(m, (0.046, 0.788, 0.687), 0.0145, (0.80, 0.42, 0.04), "head", (0.7, 0.05, 1.0))
    m.fur = lambda v: (0.35 + 0.65 * np.maximum(sm(-0.50, -0.66, v[:, 2]), sm(0.30, 0.42, v[:, 2]) * sm(0.60, 0.50, v[:, 2]))) * sm(0.66, 0.58, v[:, 2]) * sm(0.28, 0.45, v[:, 1] + (v[:, 2] < -0.5) * 1.0)
    return m


ALL = {f.__name__: f for f in (boar, bull, hornet, slime, treant, kobold, chief, taurus, scorpion, owl)}
BEASTS = {f.__name__: f for f in (horse, pony, unicorn, pegasus, fox)}
