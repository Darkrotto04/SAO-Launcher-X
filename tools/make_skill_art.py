#!/usr/bin/env python3
"""Ikon modern untuk HUD dunia 3D (digambar sendiri dengan numpy, tanpa aset luar).

Keluaran di godot/assets/icons/:
  sk_<ID>.png     ilustrasi tiap skill (ID dari Skills.kt): tebasan, bola api, petir, dan seterusnya, warna elemen
  <glyph>_s.png   ilustrasi per jenis glyph (skill dasar kelas, skill pet)
  atk_<kelas>_s.png, act_dodge.png, act_jump.png, act_fly.png, act_up.png, act_down.png
  hm_<menu>.png   ikon menu dua warna untuk ubin kaca
Dipanggil tools/godot_ci.sh (folder assets tidak di-commit).
"""
import os
import re
import sys
import zlib

import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "godot/assets/icons")
N = 288                     # digambar besar lalu diperkecil
OUTPX = 144
ax = np.linspace(-1, 1, N, dtype=np.float32)
X, Y = np.meshgrid(ax, -ax)     # y ke atas
R = np.hypot(X, Y)
A = np.arctan2(Y, X)


def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)], np.float32)


def sm(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def fbm(seed, f=3.0, o=4):
    r = np.random.default_rng(seed)
    v, amp, tot = np.zeros((N, N), np.float32), 1.0, 0
    for i in range(o):
        n = int(f * 2 ** i) + 2
        g = Image.fromarray((r.random((n, n)) * 255).astype(np.uint8)).resize((N, N), Image.BICUBIC)
        v += np.asarray(g, np.float32) / 255 * amp
        tot += amp
        amp *= 0.55
    return v / tot


class Art:
    def __init__(self, col, seed=0):
        self.c = hexc(col)
        self.w = np.clip(self.c * 0.35 + 0.65, 0, 1)
        self.seed = seed
        self.r = np.random.default_rng(seed)
        n = fbm(seed, 2.5)
        k = np.clip(1.15 - R, 0, 1) ** 1.4
        self.im = (self.c * 0.10 + 0.015)[None, None] + (self.c * 0.42)[None, None] * (k * (0.45 + 0.75 * n))[..., None]
        ray = 0.5 + 0.5 * np.sin(A * 9 + seed)
        self.im += self.c[None, None] * (ray * k * 0.10)[..., None]

    def add(self, m, col=None, k=1.0):
        self.im += (self.c if col is None else np.asarray(col))[None, None] * (m * k)[..., None]

    def over(self, m, col):
        m = np.clip(m, 0, 1)[..., None]
        self.im = self.im * (1 - m) + (np.asarray(col, np.float32) if np.ndim(col) < 3 else col) * m

    def glow(self, d, w=0.03, k=1.0, col=None):
        """d = jarak ke bentuk; inti putih, pinggir berwarna, pendar lebar."""
        self.add(np.exp(-np.maximum(d, 0) / (w * 5)) * 0.42 * k, col)
        self.add(np.exp(-(np.maximum(d, 0) / (w * 1.6)) ** 2) * 0.9 * k, col)
        self.add(np.exp(-(np.maximum(d, 0) / (w * 0.7)) ** 2) * 0.85 * k, self.w)

    def crescent(self, ang=0.0, r=0.72, sweep=2.3, w=0.16, cx=0.0, cy=0.0, k=1.0, col=None):
        """Tebasan sabit: tebal di tengah, meruncing di ujung, sisi luar tajam."""
        x, y = X - cx, Y - cy
        rr, a = np.hypot(x, y), np.arctan2(y, x) - ang
        a = (a + np.pi) % (2 * np.pi) - np.pi
        t = a / (sweep / 2)
        th = w * np.clip(1 - t * t, 0, 1) ** 0.8
        inn = (rr - (r - th)) / np.maximum(th, 1e-3)
        body = sm(0, 0.9, inn) * (rr < r) * (np.abs(t) < 1)
        edge = np.exp(-((rr - r) / 0.016) ** 2) * np.clip(1 - np.abs(t), 0, 1) ** 0.35 * (np.abs(t) < 1)
        out = np.exp(-np.maximum(rr - r, 0) / 0.05) * (rr >= r) * np.clip(1 - np.abs(t), 0, 1) ** 0.7
        streak = 0.75 + 0.25 * np.sin(rr * 90 + self.seed)
        self.add(body * streak * 0.95 * k, col)
        self.add(body ** 3 * 0.85 * k, self.w)
        self.add(edge * 1.1 * k, self.w)
        self.add(out * 0.55 * k, col)

    def line(self, p, q, w0=0.05, w1=0.0, k=1.0, col=None):
        p, q = np.array(p, np.float32), np.array(q, np.float32)
        d = q - p
        t = np.clip(((X - p[0]) * d[0] + (Y - p[1]) * d[1]) / (d @ d), 0, 1)
        dist = np.hypot(X - p[0] - d[0] * t, Y - p[1] - d[1] * t) - (w0 + (w1 - w0) * t)
        self.glow(dist, 0.022, k, col)

    def spark(self, n=16, rmin=0.2, rmax=0.95, k=1.0):
        for _ in range(n):
            a, rr = self.r.uniform(0, 6.28), self.r.uniform(rmin, rmax)
            s = self.r.uniform(0.008, 0.026)
            d = np.hypot(X - np.cos(a) * rr, Y - np.sin(a) * rr)
            self.add(np.exp(-(d / s) ** 2) * k, self.w)
            self.add(np.exp(-d / (s * 3)) * 0.35 * k)

    def burst(self, cx=0, cy=0, r=0.35, n=8, k=1.0):
        x, y = X - cx, Y - cy
        rr, a = np.hypot(x, y), np.arctan2(y, x)
        s = np.abs(np.cos(a * n / 2 + self.seed)) ** 14
        self.add(np.exp(-rr / (r * (0.25 + s * 0.9))) * 1.2 * k)
        self.add(np.exp(-(rr / (r * 0.35)) ** 2) * k, self.w)

    def poly(self, pts, fill, rim=0.8):
        """Segi banyak cembung bercahaya di tepi (duri, kristal, bilah)."""
        pts = np.array(pts, np.float32)
        d = np.full((N, N), -9.0, np.float32)
        c = pts.mean(0)
        for i in range(len(pts)):
            a, b = pts[i], pts[(i + 1) % len(pts)]
            n = np.array([b[1] - a[1], a[0] - b[0]])
            n /= np.linalg.norm(n) + 1e-6
            if (c - a) @ n > 0:
                n = -n
            d = np.maximum(d, (X - a[0]) * n[0] + (Y - a[1]) * n[1])
        m = sm(0.012, -0.012, d)
        shade = 0.55 + 0.45 * sm(-0.25, 0.25, (X - c[0]) * -0.7 + (Y - c[1]) * 0.7)
        self.over(m, np.asarray(fill)[None, None] * shade[..., None])
        self.add(np.exp(-(d / 0.016) ** 2) * rim, self.w)
        self.add(np.exp(-np.maximum(d, 0) / 0.05) * (d > 0) * 0.35 * rim)

    def done(self, frame=True):
        im = 1 - np.exp(-np.clip(self.im, 0, None) * 1.35)
        g = Image.fromarray((np.clip(im, 0, 1) * 255).astype(np.uint8))
        b = np.asarray(g.filter(ImageFilter.GaussianBlur(9)), np.float32) / 255
        im = 1 - (1 - im) * (1 - b * 0.35)
        if frame:
            im *= (1 - 0.55 * sm(0.72, 1.0, R))[..., None]
            im += (self.c * np.exp(-((R - 0.955) / 0.022) ** 2)[..., None]) * 0.8
        al = sm(0.995, 0.975, R)
        out = np.concatenate([np.clip(im, 0, 1), al[..., None]], -1)
        return Image.fromarray((out * 255).astype(np.uint8), "RGBA").resize((OUTPX, OUTPX), Image.LANCZOS)


# ---------------------------------------------------------------- keluarga ilustrasi

def slash(a, v):
    if v % 4 == 0:
        a.crescent(0.5, 0.80, 2.5, 0.24, -0.12, -0.16)
    elif v % 4 == 1:
        a.crescent(1.57, 0.85, 2.0, 0.26, 0, -0.42)
        a.crescent(1.57, 0.62, 1.7, 0.10, 0, -0.42, 0.6)
    elif v % 4 == 2:
        a.crescent(0.0, 0.82, 2.2, 0.24, -0.38, 0)
        a.crescent(0.12, 0.62, 1.8, 0.09, -0.34, 0, 0.6)
    else:
        a.crescent(2.2, 0.82, 2.4, 0.22, 0.14, -0.14)
    a.spark(14)


def cross(a, v):
    a.crescent(0.75, 0.95, 1.9, 0.18, -0.45, -0.45)
    a.crescent(2.4, 0.95, 1.9, 0.18, 0.45, -0.45)
    a.burst(0, 0.18, 0.32)
    a.spark(14)


def flurry(a, v):
    for i in range(6):
        t = 0.35 + i * 0.52 + a.r.uniform(-0.1, 0.1)
        s = a.r.uniform(-0.25, 0.25)
        d = np.array([np.cos(t), np.sin(t)]) * 0.92
        o = np.array([-np.sin(t), np.cos(t)]) * s
        a.line(-d + o, d + o, 0.030, 0.0, 0.62 if i % 2 else 0.9)
    a.burst(0, 0, 0.30, 10)
    a.spark(18)


def spin(a, v):
    for i in range(3):
        a.crescent(i * 2.094 + v * 0.4, 0.80, 1.95, 0.24, k=0.95)
        a.crescent(i * 2.094 + 0.7 + v * 0.4, 0.48, 1.6, 0.12, k=0.6)
    a.add(np.exp(-(R / 0.13) ** 2), a.w)
    a.spark(12)


def daggers(a, v):
    a.crescent(0.35, 0.98, 1.5, 0.13, -0.55, -0.35)
    a.crescent(0.20, 0.86, 1.5, 0.10, -0.42, -0.22, 0.8)
    a.crescent(2.80, 0.98, 1.5, 0.13, 0.55, -0.35)
    a.line((-0.7, 0.62), (0.7, -0.62), 0.016, 0.0, 0.7)
    a.spark(16)


def blade(a, ang, ln=0.95, w=0.115, cx=0, cy=0):
    c, s = np.cos(ang), np.sin(ang)
    f = lambda u, q: (cx + u * c - q * s, cy + u * s + q * c)
    a.poly([f(-0.18, -w), f(ln * 0.66, -w * 0.82), f(ln * 0.86, 0), f(ln * 0.66, w * 0.82), f(-0.18, w)], (0.62, 0.68, 0.78), 0.9)
    a.line(f(-0.12, 0), f(ln * 0.7, 0), 0.004, 0.0, 0.25)
    a.poly([f(-0.27, -0.27), f(-0.17, -0.27), f(-0.17, 0.27), f(-0.27, 0.27)], (0.75, 0.55, 0.20), 0.6)
    a.poly([f(-0.62, -0.055), f(-0.27, -0.055), f(-0.27, 0.055), f(-0.62, 0.055)], (0.22, 0.14, 0.12), 0.3)
    a.poly([f(-0.72, -0.08), f(-0.60, -0.08), f(-0.60, 0.08), f(-0.72, 0.08)], (0.75, 0.55, 0.20), 0.5)


def sword(a, v):
    a.crescent(0.75, 0.90, 2.3, 0.20, -0.10, -0.10)
    blade(a, 0.785, 1.0, 0.105, -0.12, -0.12)
    a.spark(10)


def fireball(a, v):
    n = fbm(a.seed + 5, 4, 5)
    u, q = (X + Y) * 0.707, (Y - X) * 0.707          # terbang ke kanan atas
    tail = sm(0.34 + 0.5 * n, 0.0, np.abs(q) * (1.0 + 0.6 * np.clip(-u, 0, 1)) + 0.10) * sm(0.35, -0.2, u) * sm(-1.25, -0.2, u + n * 0.5)
    a.add(tail * 1.5, (1.0, 0.36, 0.06))
    a.add(tail ** 3 * 1.8, (1.0, 0.82, 0.35))
    d = np.hypot(u - 0.28, q)
    a.add(np.exp(-(d / 0.30) ** 2) * 1.6, (1.0, 0.45, 0.10))
    a.add(sm(0.30, 0.10, d + n * 0.08) * 1.6, (1.0, 0.92, 0.62))
    a.spark(16)


def meteor(a, v):
    n = fbm(a.seed + 2, 4, 5)
    for cx, cy, s in [(-0.20, -0.10, 1.0), (0.42, 0.34, 0.55), (-0.55, 0.42, 0.42)]:
        u, q = ((X - cx) * -0.55 + (Y - cy) * 0.83) / s, ((X - cx) * 0.83 + (Y - cy) * 0.55) / s
        t = sm(0.30, 0.0, np.abs(q) * (1 + u * 0.6) + n * 0.10) * sm(-0.1, 0.1, u) * sm(1.6, 0.1, u)
        a.add(t * 1.2, (1.0, 0.40, 0.08))
        a.add(t ** 3, (1.0, 0.85, 0.4))
        d = np.hypot(u, q)
        a.over(sm(0.30, 0.26, d + n * 0.06), np.array([0.20, 0.09, 0.06])[None, None] * (0.4 + 1.6 * n[..., None]))
        a.add(np.exp(-((d - 0.27) / 0.05) ** 2) * 1.1, (1.0, 0.55, 0.15))
    a.add(np.exp(-((Y + 0.86) / 0.16) ** 2 - (X / 0.75) ** 2) * 1.3, (1.0, 0.5, 0.12))
    a.spark(14)


def ice(a, v):
    if v % 2 == 0:
        for i in range(6):
            t = i * np.pi / 3 + np.pi / 6
            d = np.array([np.cos(t), np.sin(t)])
            p = np.array([-d[1], d[0]])
            a.poly([d * 0.12 + p * 0.07, d * 0.55 + p * 0.10, d * 0.86, d * 0.55 - p * 0.10, d * 0.12 - p * 0.07], a.c * 0.55 + 0.25)
            for s in (-1, 1):
                a.line(d * 0.38, d * 0.62 + p * s * 0.22, 0.018, 0.0, 0.5)
        a.burst(0, 0, 0.22, 6)
    else:
        for x, h, l, w in [(-0.52, 0.10, -0.30, 0.15), (0.50, 0.18, 0.28, 0.16), (-0.22, 0.52, -0.12, 0.17), (0.20, 0.72, 0.10, 0.19), (-0.02, 0.30, 0.0, 0.20)]:
            a.poly([(x - w, -0.78), (x + l - w * 0.55, h * 0.45), (x + l, h), (x + l + w * 0.6, h * 0.35), (x + w, -0.78)], a.c * 0.5 + 0.28)
    a.add(np.exp(-((Y + 0.80) / 0.14) ** 2) * (R < 0.95) * 0.7)
    a.spark(18)


def spike(a, v):
    for x, h, l, w in [(-0.58, 0.02, -0.18, 0.17), (0.60, 0.10, 0.16, 0.17), (-0.28, 0.40, -0.10, 0.20), (0.30, 0.50, 0.08, 0.20), (0.0, 0.80, 0.02, 0.23)]:
        a.poly([(x - w, -0.80), (x + l, h), (x + w, -0.80)], np.array([0.40, 0.27, 0.17]) + a.r.uniform(-0.03, 0.05))
    a.add(np.exp(-((Y + 0.78) / 0.12) ** 2) * (R < 0.95) * 1.0)
    a.spark(12)


def bolt(a, v):
    r = np.random.default_rng(a.seed + 1)
    for j, k in ((0, 1.0), (1, 0.45), (2, 0.4)):
        x, y = r.uniform(-0.25, 0.25) + (j - 0.5) * 0.35 * (j > 0), 0.98
        p = (x, y)
        while y > -0.85:
            y -= r.uniform(0.16, 0.30)
            x = x * 0.6 + r.uniform(-0.30, 0.30) + (0.0 if j == 0 else (j - 1.5) * 0.35)
            a.line(p, (x, y), 0.022 if j == 0 else 0.008, 0.016 if j == 0 else 0.004, k)
            p = (x, y)
        if j == 0:
            a.burst(p[0], p[1], 0.42, 10)
    a.spark(12)


def wind(a, v):
    for i, (r, w) in enumerate([(0.86, 0.17), (0.60, 0.13), (0.36, 0.09)]):
        a.crescent(0.4 + i * 0.75 + v * 0.3, r, 2.9, w, 0.06 * i, -0.05 * i, 0.9 - i * 0.12)
    a.spark(10)


def lance(a, v):
    for s, k in ((0, 1.0), (-0.30, 0.35), (0.30, 0.35)):
        a.line((-0.75 + s, -0.75 - s), (0.62 + s, 0.62 - s), 0.030 * k + 0.004, 0.012 * k, k)
    a.poly([(0.42, 0.62), (0.82, 0.82), (0.62, 0.42), (0.40, 0.40)], (1.0, 0.95, 0.75))
    a.burst(0.62, 0.62, 0.30, 4)
    a.spark(14)


def holy(a, v):
    b = np.exp(-(X / 0.26) ** 2) * sm(-1.0, 0.7, Y)
    a.add(b * 0.9)
    a.add(np.exp(-(X / 0.09) ** 2) * sm(-0.9, 0.9, Y) * 0.8, a.w)
    for i in range(5):
        t = (i - 2) * 0.42
        a.add(np.exp(-(((X - np.tan(t) * (0.95 - Y) * 0.0 - np.sin(t) * (0.95 - Y)) / 0.05) ** 2)) * sm(-0.8, 0.9, Y) * 0.28)
    a.burst(0, -0.05, 0.36, 4)
    a.glow(np.abs(np.hypot(X, (Y + 0.62) * 2.6) - 0.55), 0.016, 0.7)
    a.spark(20)


def heal(a, v):
    a.add(np.exp(-(R / 0.55) ** 2) * 0.5)
    d = np.minimum(np.maximum(np.abs(X) - 0.15, np.abs(Y) - 0.50), np.maximum(np.abs(X) - 0.50, np.abs(Y) - 0.15))
    a.over(sm(0.015, -0.015, d - 0.02), a.w * 0.95)
    a.glow(np.maximum(d - 0.02, 0), 0.03, 0.8)
    for i in range(3):
        a.crescent(-1.57 + i * 2.094, 0.80, 1.4, 0.07, k=0.6)
    a.spark(18)


def aegis(a, v):
    pts = [(0, 0.78), (0.58, 0.55), (0.55, -0.10), (0.30, -0.55), (0, -0.80), (-0.30, -0.55), (-0.55, -0.10), (-0.58, 0.55)]
    a.poly(pts, a.c * 0.55 + 0.08, 1.2)
    a.poly([(x * 0.72, y * 0.72) for x, y in pts], a.c * 0.75 + 0.10, 0.7)
    a.add(np.exp(-np.abs(X) / 0.03) * (np.abs(Y) < 0.5) * 0.5, a.w)
    a.add(np.exp(-np.abs(Y - 0.12) / 0.03) * (np.abs(X) < 0.38) * 0.5, a.w)
    for i in range(2):
        a.crescent(0.6 + i * np.pi, 0.90, 1.9, 0.06, k=0.8)
    a.spark(10)


def rage(a, v):
    n = fbm(a.seed + 9, 4, 5)
    h = 0.55 - 1.1 * np.abs(X) ** 1.5 + 0.9 * (n - 0.45)
    f = sm(0.25, -0.35, Y - h) * sm(-1.0, -0.6, Y)
    a.add(f * 1.1)
    a.add(sm(0.05, -0.5, Y - h * 0.6) * f * 0.8, (1.0, 0.85, 0.5))
    for i, y in enumerate((0.20, -0.12, -0.44)):
        for s in (-1, 1):
            a.line((s * 0.36, y - 0.22), (0, y + 0.10), 0.040, 0.040, 0.85 - i * 0.15)
    a.spark(16)


def dash(a, v):
    for i in range(7):
        y = -0.55 + i * 0.18
        l = a.r.uniform(0.4, 0.9)
        a.line((-0.92, y), (-0.92 + l * 1.4, y), 0.004, 0.020, 0.45)
    a.crescent(0.0, 0.85, 1.9, 0.30, -0.25, 0)
    a.line((-0.75, 0.0), (0.75, 0.0), 0.0, 0.06, 0.9)
    a.burst(0.62, 0, 0.30, 6)


def poison(a, v):
    n = fbm(a.seed + 3, 3, 5)
    a.add(sm(0.35, 0.75, n + 0.35 - R * 0.55) * 0.9)
    for x, y, r in [(-0.30, 0.18, 0.24), (0.32, -0.02, 0.30), (-0.12, -0.42, 0.20), (0.22, 0.52, 0.15), (-0.55, -0.22, 0.13)]:
        d = np.hypot(X - x, Y - y)
        a.add(sm(r, r * 0.4, d) * 0.35)
        a.add(np.exp(-((d - r) / 0.022) ** 2) * 0.9, a.w)
        a.add(np.exp(-(np.hypot(X - x + r * 0.4, Y - y - r * 0.4) / (r * 0.22)) ** 2), (1, 1, 1))
    a.spark(12)


def arrow1(a, p, q, k=1.0, s=1.0):
    p, q = np.array(p), np.array(q)
    d = (q - p) / np.linalg.norm(q - p)
    n = np.array([-d[1], d[0]])
    a.line(p - d * 0.25, q, 0.0, 0.020 * s, k * 0.8)
    a.poly([q + d * 0.24 * s, q + n * 0.12 * s - d * 0.04, q - n * 0.12 * s - d * 0.04], (0.9, 0.95, 1.0), k)
    for i in range(3):
        b = p + d * (0.05 + i * 0.07) * s
        for t in (-1, 1):
            a.line(b, b - d * 0.13 * s + n * t * 0.11 * s, 0.013 * s, 0.0, k * 0.5)


def arrow(a, v):
    arrow1(a, (-0.62, -0.62), (0.50, 0.50))
    a.crescent(0.785, 0.92, 1.3, 0.10, -0.05, -0.05, 0.7)
    a.spark(12)


def arrow_rain(a, v):
    for x, y, s in [(-0.42, 0.10, 0.75), (0.05, -0.38, 1.0), (0.48, 0.18, 0.75), (-0.18, 0.55, 0.55), (0.62, -0.42, 0.55)]:
        arrow1(a, (x + 0.18 * s, y + 0.62 * s), (x, y), 0.9 * s, s)
    a.add(np.exp(-((Y + 0.78) / 0.10) ** 2 - (X / 0.7) ** 2) * 1.0)
    a.spark(10)


def dark(a, v):
    n = fbm(a.seed + 1, 3, 4)
    sw = 0.5 + 0.5 * np.sin(A * 3 + R * 9 + n * 4)
    a.add(sw * np.exp(-((R - 0.5) / 0.28) ** 2) * 0.9)
    a.over(sm(0.30, 0.22, R + n * 0.05), np.array([0.02, 0.0, 0.03]))
    a.add(np.exp(-((R - 0.28) / 0.030) ** 2) * 1.2, a.w)
    for i in range(3):
        a.crescent(i * 2.094 + 0.5, 0.85, 1.5, 0.15, k=0.8)
    a.spark(12)


def bash(a, v):
    for r, k in ((0.82, 0.8), (0.58, 0.6)):
        a.glow(np.abs(R - r - 0.03 * np.sin(A * 14 + a.seed)), 0.018, k)
    a.burst(0, 0, 0.62, 12, 1.1)
    aeg = [(0, 0.38), (0.30, 0.26), (0.26, -0.14), (0, -0.42), (-0.26, -0.14), (-0.30, 0.26)]
    a.poly(aeg, (0.55, 0.62, 0.75), 1.0)
    a.poly([(x * 0.55, y * 0.55) for x, y in aeg], a.c * 0.8, 0.6)
    a.spark(12)


def summon(a, v):
    for r in (0.84, 0.72, 0.34):
        a.glow(np.abs(R - r), 0.012, 0.8)
    for i in range(5):
        p, q = i * 2 * np.pi / 5 + np.pi / 2, (i + 2) * 2 * np.pi / 5 + np.pi / 2
        a.line((np.cos(p) * 0.72, np.sin(p) * 0.72), (np.cos(q) * 0.72, np.sin(q) * 0.72), 0.008, 0.008, 0.5)
    for i in range(12):
        t = i * np.pi / 6
        a.add(np.exp(-(np.hypot(X - np.cos(t) * 0.78, Y - np.sin(t) * 0.78) / 0.030) ** 2), a.w)
    a.burst(0, 0, 0.30, 4)


def deadeye(a, v):
    for r in (0.66, 0.36):
        a.glow(np.abs(R - r), 0.018, 0.9)
    for t in range(4):
        d = np.array([np.cos(t * np.pi / 2), np.sin(t * np.pi / 2)])
        a.line(d * 0.88, d * 0.46, 0.030, 0.006, 0.8)
    a.burst(0, 0, 0.26, 4)
    a.spark(8)


def palms(a, v):
    a.burst(0.12, 0.05, 0.55, 9)
    for i in range(3):
        a.crescent(0.2, 0.92 - i * 0.2, 1.5, 0.09, -0.3, 0, 0.85 - i * 0.2)
    a.poly([(-0.30, -0.24), (0.14, -0.28), (0.24, 0.0), (0.14, 0.28), (-0.30, 0.24)], (0.95, 0.72, 0.45), 0.9)
    for i in range(3):
        a.line((0.18, -0.14 + i * 0.14), (-0.06, -0.14 + i * 0.14), 0.008, 0.008, 0.3)


def taunt(a, v):
    for i in range(4):
        a.crescent(0.0, 0.35 + i * 0.19, 1.5, 0.07, -0.35, 0, 1.0 - i * 0.15)
        a.crescent(np.pi, 0.35 + i * 0.19, 1.5, 0.07, 0.35, 0, 1.0 - i * 0.15)
    a.burst(0, 0, 0.35, 8)


def vanish(a, v):
    n = fbm(a.seed + 4, 3, 5)
    for dx, k in ((-0.42, 0.25), (-0.20, 0.45), (0.10, 1.0)):
        d = np.minimum(np.hypot(X - dx, Y - 0.38) - 0.17, np.hypot((X - dx) / 0.9, np.clip(np.abs(Y + 0.22) - 0.28, 0, 9)) - 0.24)
        a.add(sm(0.04, -0.06, d + n * 0.10) * 0.75 * k)
        a.add(np.exp(-(d / 0.022) ** 2) * k, a.w)
    a.spark(14)


FAM = {"crossed_swords": cross, "sword": sword, "shield": aegis, "daggers": daggers, "fire": fireball, "arrow": arrow, "holy": holy, "spin": spin, "heal": heal,
       "wind_blade": wind, "fireball": fireball, "snowflake": ice, "stone_spike": spike, "lightning": bolt, "holy_lance": lance, "dark_rose": dark, "flurry": flurry,
       "rage": rage, "aegis": aegis, "taunt": taunt, "vanish": vanish, "poison": poison, "meteor": meteor, "summon": summon, "deadeye": deadeye, "arrow_rain": arrow_rain,
       "sanctuary": holy, "palms": palms, "shield_bash": bash, "holy_light": holy, "dash": dash, "slash": slash}
DEFCOL = {"crossed_swords": "7fb8ff", "sword": "8fc4ff", "shield": "5aa0ff", "daggers": "b070ff", "fire": "ff7a30", "arrow": "6fe08a", "holy": "ffd35a", "spin": "6fc8ff", "heal": "4fe08a",
          "wind_blade": "4fe8c8", "fireball": "ff7030", "snowflake": "6fd0ff", "stone_spike": "d8a060", "lightning": "a890ff", "holy_lance": "ffe07a", "dark_rose": "c04ad0", "flurry": "6fb8ff",
          "rage": "ff5a3a", "aegis": "5ab0ff", "taunt": "ffa53a", "vanish": "9a78ff", "poison": "8fe04a", "meteor": "ff6a28", "summon": "b478ff", "deadeye": "ff5a5a", "arrow_rain": "6fe08a",
          "sanctuary": "ffd86a", "palms": "ffb060", "shield_bash": "6fa8ff", "holy_light": "ffe08a", "dash": "5ad8ff"}


def family(name, el, cls, eff, radius):
    """Pilih ilustrasi dari nama & efek skill."""
    n = name.lower()
    for keys, f in ((("rain", "volley", "barrage"), "arrow_rain"), (("meteor", "comet", "inferno"), "meteor"), (("star", "stream", "flurry", "dance", "hundred"), "flurry"), (("cross", "twin"), "crossed_swords"),
                    (("spin", "whirl", "cyclone", "tornado", "howl"), "spin"), (("lance", "spear", "pierc"), "holy_lance"), (("smash", "quake", "slam"), "stone_spike"), (("bash", "charge"), "shield_bash"),
                    (("wall", "aegis", "guard", "barrier", "fortress"), "aegis"), (("ice", "frost", "blizzard", "glacial"), "snowflake"), (("thunder", "bolt", "chain", "volt"), "lightning"), (("vanish", "shadow step", "smoke"), "vanish"),
                    (("venom", "toxic", "poison"), "poison"), (("arc", "slash", "edge", "cut", "slant"), "slash")):
        if any(k in n for k in keys):
            return f
    if eff in ("HEAL",):
        return "heal"
    if eff in ("GUARD", "DEF_UP", "TAUNT_DEF"):
        return "aegis"
    if eff in ("ATK_UP", "BLESS"):
        return "rage"
    if eff.startswith("DASH"):
        return "dash"
    if eff == "POISON":
        return "poison"
    if cls == "ARCHER":
        return "arrow_rain" if radius > 0 else "arrow"
    if cls == "ASSASSIN":
        return "daggers"
    if cls == "SWORDSMAN":
        return "spin" if radius > 0 else "slash"
    return {"FIRE": "fireball", "ICE": "snowflake", "LIGHTNING": "lightning", "EARTH": "stone_spike", "HOLY": "holy_light", "SHADOW": "dark_rose", "WIND": "wind_blade"}.get(el, "slash")


# warna elemen lebih pekat daripada warna teks di Kotlin supaya hidup di ikon
ELCOL = {"WIND": "2fe0b8", "FIRE": "ff6a28", "ICE": "5ac8ff", "EARTH": "e8a24a", "LIGHTNING": "ffd92e", "HOLY": "ffcf4a", "SHADOW": "b070ff"}


# skill Hidden Class: ilustrasi dan warna kelasnya
HIDDEN = {"HC_AB1": ("slash", "9c5cff"), "HC_AB3": ("vanish", "9c5cff"), "HC_AB4": ("dark_rose", "7a3cff"), "HC_AE1": ("aegis", "ffcf4a"), "HC_AE2": ("dash", "ffcf4a"), "HC_AE3": ("spin", "ffcf4a"), "HC_AE4": ("holy", "ffdf7a"),
          "HC_CH1": ("holy_lance", "3ce4ff"), "HC_CH2": ("spin", "3ce4ff"), "HC_CH3": ("arrow_rain", "3ce4ff"), "HC_CH4": ("snowflake", "3ce4ff"), "HC_NI1": ("vanish", "ff3048"), "HC_NI2": ("spin", "ff3048"), "HC_NI3": ("rage", "ff3048"), "HC_NI4": ("daggers", "ff3048"),
          "HC_WE1": ("summon", "6c8cff"), "HC_WE2": ("holy_lance", "6c8cff"), "HC_WE3": ("meteor", "6c8cff"), "HC_WE4": ("summon", "9ab4ff"), "HC_VA1": ("flurry", "c8ecff"), "HC_VA2": ("lightning", "ffd86a"), "HC_VA3": ("wind_blade", "c8ecff"), "HC_VA4": ("sword", "ffd86a")}


def skills():
    src = open(os.path.join(ROOT, "app/src/main/java/com/aincrad/launcher/domain/model/Skills.kt"), encoding="utf-8").read()
    body = src[src.index("enum class ScrollSkill"):src.index("val isJob")]
    for m in re.finditer(r"^    ([A-Z][A-Z0-9_]+)\(\"([^\"]+)\", Element\.([A-Z]+), \d+, [\d_]+, [\d.]+f, ([\d.]+)f(.*)$", body, re.M):
        sid, name, el, rad, rest = m.groups()
        c = re.search(r"cls = CharClass\.([A-Z]+)", rest) or re.search(r"path = ScrollPath\.(ARCHER|MAGE|CLERIC)", rest)
        e = re.search(r"effect = JobEffect\.([A-Z_]+)", rest)
        yield sid, name, el, ELCOL.get(el, "7fb8ff"), c.group(1) if c else "", e.group(1) if e else "NONE", float(rad)


# ---------------------------------------------------------------- figur gerak & ikon menu

def capsule(p, q, r0, r1=None):
    r1 = r0 if r1 is None else r1
    p, q = np.array(p, np.float32), np.array(q, np.float32)
    d = q - p
    t = np.clip(((X - p[0]) * d[0] + (Y - p[1]) * d[1]) / max(float(d @ d), 1e-6), 0, 1)
    return np.hypot(X - p[0] - d[0] * t, Y - p[1] - d[1] * t) - (r0 + (r1 - r0) * t)


def smin(a, b, k=0.05):
    h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


def figure(j, s=1.0, ox=0.0, oy=0.0):
    g = lambda n: (j[n][0] * s + ox, j[n][1] * s + oy)
    d = np.hypot(X - g("head")[0], Y - g("head")[1]) - 0.115 * s
    d = np.minimum(d, capsule(g("neck"), g("hip"), 0.118 * s, 0.085 * s))
    for a, b, c in (("neck", "el", "hl"), ("neck", "er", "hr")):
        d = smin(d, smin(capsule(g(a), g(b), 0.060 * s, 0.050 * s), capsule(g(b), g(c), 0.050 * s, 0.036 * s), 0.02), 0.04 * s)
    for a, b, c in (("hip", "kl", "fl"), ("hip", "kr", "fr")):
        d = smin(d, smin(capsule(g(a), g(b), 0.080 * s, 0.060 * s), capsule(g(b), g(c), 0.058 * s, 0.036 * s), 0.02), 0.04 * s)
    return d


RUN = {"head": (0.36, 0.50), "neck": (0.24, 0.34), "hip": (-0.06, -0.06), "el": (0.44, 0.08), "hl": (0.62, 0.26), "er": (-0.08, 0.26), "hr": (-0.26, 0.04), "kl": (0.26, -0.18), "fl": (0.12, -0.52), "kr": (-0.30, -0.26), "fr": (-0.66, -0.34)}
LEAP = {"head": (0.12, 0.62), "neck": (0.08, 0.44), "hip": (-0.02, 0.04), "el": (0.32, 0.56), "hl": (0.46, 0.78), "er": (-0.22, 0.46), "hr": (-0.40, 0.66), "kl": (0.26, 0.02), "fl": (0.14, -0.28), "kr": (-0.18, -0.20), "fr": (-0.40, -0.42)}


def rgba(rgb, al):
    al = np.clip(al, 0, 1)
    return Image.fromarray((np.concatenate([np.clip(rgb, 0, 1), al[..., None]], -1) * 255).astype(np.uint8), "RGBA").resize((OUTPX, OUTPX), Image.LANCZOS)


def layer(items):
    """Gabungkan (alpha, warna) dari belakang ke depan."""
    rgb, al = np.zeros((N, N, 3), np.float32), np.zeros((N, N), np.float32)
    for m, col in items:
        m = np.clip(m, 0, 1)
        col = np.broadcast_to(np.asarray(col, np.float32), (N, N, 3))
        na = m + al * (1 - m)
        rgb = np.where(na[..., None] > 1e-4, (col * m[..., None] + rgb * (al * (1 - m))[..., None]) / np.maximum(na[..., None], 1e-4), rgb)
        al = na
    return rgba(rgb, al)


def grad(c0, c1, t):
    t = np.clip(t, 0, 1)[..., None]
    return hexc(c0) * (1 - t) + hexc(c1) * t


def act_dodge():
    it = []
    for i in range(6):
        y = 0.52 - i * 0.20
        l = [0.5, 0.8, 0.6, 0.9, 0.55, 0.7][i]
        d = capsule((-0.95, y), (-0.95 + l, y), 0.004, 0.022)
        it.append((sm(0.012, -0.006, d) * sm(-1.0, -0.2, X) * 0.7, hexc("5ad8ff")))
    for k, a in ((-0.34, 0.16), (-0.18, 0.34)):
        it.append((sm(0.012, -0.012, figure(RUN, 0.98, k + 0.10, 0)) * a, hexc("38b6ff")))
    d = figure(RUN, 0.98, 0.10, 0)
    it.append((np.exp(-np.maximum(d, 0) / 0.05) * 0.45, hexc("38b6ff")))
    it.append((sm(0.012, -0.012, d), grad("7fe4ff", "ffffff", (Y + X * 0.6 + 0.6) / 1.3)))
    return layer(it)


def act_jump():
    it = []
    for i in range(3):
        d = np.abs(np.hypot(X / (0.62 - i * 0.14), (Y + 0.66 - i * 0.10) / 0.13) - 1) * 0.11
        it.append((sm(0.030, 0.006, d) * (0.85 - i * 0.22), hexc("4fe8a0")))
    for x in (-0.30, 0.0, 0.30):
        d = capsule((x, -0.60), (x * 0.8, -0.60 + (0.36 if x else 0.22)), 0.020, 0.002)
        it.append((sm(0.010, -0.006, d) * 0.7, hexc("7fffc0")))
    d = figure(LEAP, 1.0, 0.0, 0.08)
    it.append((np.exp(-np.maximum(d, 0) / 0.05) * 0.45, hexc("2fd88a")))
    it.append((sm(0.012, -0.012, d), grad("7fffc4", "ffffff", (Y + 0.5) / 1.2)))
    return layer(it)


def act_fly():
    it = []
    for s in (-1, 1):
        for i in range(5):
            t = 0.95 - i * 0.24
            ln = 0.92 - i * 0.13
            p = (s * 0.10, -0.12 - i * 0.04)
            q = (s * (0.10 + np.cos(t) * ln * 0.95), -0.16 + np.sin(t) * ln * 0.95 - i * 0.05)
            d = capsule(p, q, 0.045, 0.085 - i * 0.008)
            it.append((sm(0.012, -0.012, d) * 0.95, grad("ffb63a", "fff3c8", (Y + 0.6 + i * 0.1) / 1.3)))
            it.append((np.exp(-(d / 0.012) ** 2) * 0.35, hexc("8a5a10")))
    d = np.hypot(X, Y + 0.10) - 0.12
    it.append((sm(0.012, -0.012, d), hexc("ffffff")))
    return layer(it)


SIT = {"head": (0.0, 0.42), "neck": (0.0, 0.24), "hip": (0.0, -0.26), "el": (0.26, 0.0), "hl": (0.36, -0.26), "er": (-0.26, 0.0), "hr": (-0.36, -0.26), "kl": (0.46, -0.36), "fl": (-0.12, -0.50), "kr": (-0.46, -0.36), "fr": (0.12, -0.52)}
GUARD = {"head": (-0.06, 0.52), "neck": (-0.06, 0.34), "hip": (-0.10, -0.08), "el": (0.16, 0.14), "hl": (0.32, 0.24), "er": (0.06, 0.06), "hr": (0.26, 0.10), "kl": (0.18, -0.26), "fl": (0.26, -0.62), "kr": (-0.36, -0.30), "fr": (-0.52, -0.62)}


def act_sit():
    d = figure(SIT, 1.0, 0.0, 0.10)
    ring = np.abs(np.hypot(X / 0.72, (Y + 0.46) / 0.15) - 1) * 0.13
    it = [(sm(0.030, 0.006, ring) * 0.75, hexc("4fe8a0")), (np.exp(-np.maximum(d, 0) / 0.05) * 0.45, hexc("2fd88a")), (sm(0.012, -0.012, d), grad("8fffd0", "ffffff", (Y + 0.5) / 1.1))]
    return layer(it)


def act_guard():
    d = figure(GUARD, 1.0)
    blade = capsule((0.30, 0.16), (0.62, 0.88), 0.040, 0.010)
    hilt = capsule((0.20, 0.30), (0.44, 0.19), 0.028)
    it = [(np.exp(-np.maximum(np.minimum(d, blade), 0) / 0.05) * 0.45, hexc("ff9a3a")), (sm(0.012, -0.012, d), grad("ffc27a", "ffffff", (Y + 0.6) / 1.2)), (sm(0.012, -0.012, blade), hexc("fff6e0")), (sm(0.012, -0.012, hilt), hexc("ffb63a"))]
    return layer(it)


def act_block():
    # sosok berlindung di balik perisai, serangan memantul
    d = figure(GUARD, 0.94, -0.16, 0.0)
    w = np.where(Y > 0.0, 0.30, 0.30 * np.sqrt(np.clip(1 - (Y / 0.62) ** 2, 0, 1)))
    sh = np.maximum(np.abs(X - 0.34) - w, np.maximum(Y - 0.46, -Y - 0.60))
    it = [(np.exp(-np.maximum(np.minimum(d, sh), 0) / 0.05) * 0.45, hexc("ffb63a")), (sm(0.012, -0.012, d) * 0.85, grad("ffd38a", "ffffff", (Y + 0.6) / 1.2))]
    it.append((sm(0.012, -0.012, sh), grad("e09a2a", "fff0c0", (Y + 0.6) / 1.1)))
    it.append((sm(0.012, -0.012, np.abs(sh + 0.07) - 0.018), hexc("8a5510")))
    for a in (-0.5, 0.0, 0.5):
        c, s = np.cos(a), np.sin(a)
        it.append((sm(0.012, -0.012, capsule((0.34 + 0.40 * c, 0.05 + 0.40 * s), (0.34 + 0.60 * c, 0.05 + 0.60 * s), 0.026, 0.004)), hexc("fff6d8")))
    return layer(it)


def act_stall():
    # tenda toko bergaris di atas meja
    it = []
    roof = np.maximum(np.abs(Y - 0.34) - 0.20, np.abs(X) - 0.52 - (0.54 - Y) * 0.35)
    table = np.minimum(box(0, -0.30, 0.56, 0.10, 0.05), np.minimum(box(-0.44, -0.52, 0.05, 0.16, 0.03), box(0.44, -0.52, 0.05, 0.16, 0.03)))
    posts = np.minimum(box(-0.50, 0.0, 0.03, 0.26, 0.02), box(0.50, 0.0, 0.03, 0.26, 0.02))
    goods = np.minimum(np.hypot(X + 0.24, Y + 0.08) - 0.13, np.minimum(np.hypot(X - 0.06, Y + 0.10) - 0.11, np.hypot(X - 0.30, Y + 0.09) - 0.12))
    al = np.minimum(np.minimum(roof, table), np.minimum(posts, goods))
    it.append((np.exp(-np.maximum(al, 0) / 0.05) * 0.45, hexc("ffb63a")))
    it.append((sm(0.012, -0.012, np.minimum(table, posts)), hexc("d89a5a")))
    it.append((sm(0.012, -0.012, goods), hexc("8ff0d0")))
    it.append((sm(0.012, -0.012, roof), hexc("fff4dc")))
    it.append((sm(0.012, -0.012, roof) * (np.sin(X * 15.5) > 0), hexc("ff6a4a")))
    return layer(it)


def act_cook():
    # kuali di atas api
    pot = np.maximum(np.hypot(X / 1.15, Y + 0.02) - 0.48, Y - 0.06)
    lid = box(0, 0.09, 0.62, 0.045, 0.04)
    fire = np.minimum(capsule((-0.24, -0.72), (-0.16, -0.52), 0.10, 0.02), np.minimum(capsule((0.0, -0.74), (0.02, -0.50), 0.13, 0.02), capsule((0.24, -0.72), (0.18, -0.52), 0.10, 0.02)))
    it = [(np.exp(-np.maximum(np.minimum(np.minimum(pot, lid), fire), 0) / 0.05) * 0.45, hexc("ff8a3a"))]
    it.append((sm(0.012, -0.012, fire), grad("ff5a2a", "ffe070", (Y + 0.8) / 0.35)))
    it.append((sm(0.012, -0.012, pot), grad("8a9ab0", "e4f0ff", (Y + 0.5) / 0.6)))
    it.append((sm(0.012, -0.012, lid), hexc("ffffff")))
    for x in (-0.22, 0.02, 0.26):
        it.append((sm(0.03, 0.0, np.abs(X - x - 0.05 * np.sin(Y * 12)) + np.maximum(np.abs(Y - 0.42) - 0.20, 0) - 0.02) * 0.85, hexc("ffffff")))
    return layer(it)


def chev(up):
    it = []
    for i in range(3):
        y = (-0.45 + i * 0.36) * (1 if up else -1)
        t = 0.24 * (1 if up else -1)
        d = np.minimum(capsule((-0.46, y - t), (0, y + t), 0.075), capsule((0.46, y - t), (0, y + t), 0.075))
        it.append((sm(0.012, -0.012, d) * (0.45 + i * 0.27), hexc("b8ffd8" if up else "a8e4ff")))
    return layer(it)


def box(cx, cy, w, h, r):
    qx, qy = np.abs(X - cx) - w + r, np.abs(Y - cy) - h + r
    return np.hypot(np.maximum(qx, 0), np.maximum(qy, 0)) + np.minimum(np.maximum(qx, qy), 0) - r


def menu():
    """Ikon menu: garis tebal membulat, dua warna (putih + aksen)."""
    f = lambda d: sm(0.014, -0.014, d)
    ring = lambda d, w=0.05: f(np.abs(d) - w)
    W = hexc("ffffff")
    out = {}

    def put(n, acc, items):
        c = hexc(acc)
        out[n] = layer([(m, W if k == "w" else (c if k == "a" else grad(acc, "ffffff", (Y + 1.1) / 2.4))) for m, k in items]), acc
    put("status", "5ac8ff", [(f(box(0, -0.62, 0.56, 0.30, 0.30) if True else 0) * (Y > -0.80), "g"), (f(np.hypot(X, Y - 0.30) - 0.34), "w")])
    gemd = np.maximum(np.abs(X) * 1.12 + np.abs(Y) * 0.62, np.abs(X) * 1.35) - 0.62
    put("frag", "9af0ff", [(f(gemd), "g"), (f(gemd) * (Y > 0.22 + np.abs(X) * 0.35), "w"), (f(np.minimum(capsule((-0.42, 0.34), (0, 0.18), 0.035), np.minimum(capsule((0.42, 0.34), (0, 0.18), 0.035), capsule((0, 0.18), (0, -0.9), 0.035)))) * (gemd < 0), "w")])
    # piala Hall of Fame
    cup = np.maximum(np.maximum(np.hypot(X / 0.50, (Y - 0.62) / 0.92) - 1, Y - 0.62), -Y - 0.34)
    grips = np.minimum(np.abs(np.hypot(X + 0.50, Y - 0.34) - 0.22), np.abs(np.hypot(X - 0.50, Y - 0.34) - 0.22)) - 0.055
    put("hall", "ffd24a", [(f(grips), "a"), (f(cup), "g"), (f(np.minimum(capsule((0, -0.25), (0, -0.52), 0.085), box(0, -0.64, 0.36, 0.10, 0.05))), "a"), (f(box(0, 0.62, 0.52, 0.06, 0.05)), "w")])
    star = lambda cx, cy, r: np.abs(X - cx) ** 0.55 + np.abs(Y - cy) ** 0.55 - r ** 0.55
    sd = np.minimum(capsule((-0.55, -0.55), (0.52, 0.52), 0.085, 0.07), np.minimum(capsule((-0.58, -0.14), (-0.14, -0.58), 0.075), capsule((-0.72, -0.72), (-0.55, -0.55), 0.09)))
    anv = np.minimum(np.maximum(np.abs(Y - 0.16) - 0.16, np.abs(X + 0.02) - 0.50 - 0.25 * (Y - 0.16)), np.minimum(box(0.0, -0.18, 0.18, 0.22, 0.04), box(0.0, -0.46, 0.44, 0.10, 0.05)))
    put("forge", "ff9a4a", [(f(anv), "g"), (f(box(0.0, 0.29, 0.50, 0.035, 0.03)), "w"), (sm(0.02, -0.02, star(0.10, 0.64, 0.30)), "a")])
    put("skills", "b48cff", [(f(sd), "w"), (sm(0.02, -0.02, star(0.55, -0.42, 0.34)), "a"), (sm(0.02, -0.02, star(-0.45, 0.50, 0.26)), "a")])
    put("questm", "ffc84a", [(f(box(0, -0.05, 0.54, 0.70, 0.16)), "g"), (f(box(0, 0.66, 0.24, 0.13, 0.08)), "w")] + [(f(capsule((-0.10, y), (0.32, y), 0.045)), "w") for y in (0.24, -0.08, -0.40)] + [(f(np.hypot(X + 0.30, Y - y) - 0.065), "w") for y in (0.24, -0.08, -0.40)])
    pin = smin(np.hypot(X, Y - 0.28) - 0.42, capsule((0, 0.10), (0, -0.62), 0.24, 0.02), 0.10)
    put("map", "4fe0a0", [(ring(np.hypot(X / 1.0, (Y + 0.66) / 0.34) * 0.5 - 0.30, 0.04), "a"), (f(pin), "w"), (f(np.hypot(X, Y - 0.28) - 0.17), "a")])
    put("bag", "ffa04a", [(ring(box(0, 0.42, 0.26, 0.34, 0.24), 0.055), "w"), (f(box(0, -0.16, 0.60, 0.56, 0.24)), "g"), (f(box(0, -0.30, 0.36, 0.20, 0.09)), "w"), (f(box(0, -0.12, 0.60, 0.035, 0.03)), "w")])
    horse = np.minimum(capsule((-0.30, -0.70), (0.02, 0.30), 0.30, 0.20), capsule((0.02, 0.32), (0.52, -0.06), 0.20, 0.115))
    horse = np.minimum(horse, capsule((-0.06, 0.42), (-0.02, 0.72), 0.085, 0.015))
    mane = np.minimum.reduce([capsule((-0.10 - i * 0.09, 0.52 - i * 0.24), (-0.38 - i * 0.07, 0.44 - i * 0.26), 0.075, 0.02) for i in range(4)])
    put("ride", "ff9c6a", [(f(mane), "a"), (f(horse) * (Y > -0.74), "w"), (f(np.hypot(X - 0.10, Y - 0.30) - 0.045), "a")])
    paw = np.minimum.reduce([np.hypot((X - cx) / 0.86, Y - cy) - r for cx, cy, r in ((-0.52, 0.12, 0.17), (-0.20, 0.46, 0.19), (0.20, 0.46, 0.19), (0.52, 0.12, 0.17))])
    pad = np.minimum(np.hypot(X / 1.12, Y + 0.26) - 0.36, np.minimum(np.hypot(X + 0.24, Y + 0.44) - 0.22, np.hypot(X - 0.24, Y + 0.44) - 0.22))
    put("pet", "7fdcff", [(f(paw), "a"), (f(pad), "w")])
    pp = lambda cx, cy, s: np.minimum(np.hypot(X - cx, Y - cy - 0.26 * s) - 0.21 * s, np.where(Y > cy - 0.52 * s, box(cx, cy - 0.38 * s, 0.34 * s, 0.32 * s, 0.24 * s), 1.0))
    put("team", "5ab4ff", [(f(pp(-0.46, 0.10, 0.85)), "a"), (f(pp(0.46, 0.10, 0.85)), "a"), (f(pp(0, -0.06, 1.35) - 0.05), "g"), (f(pp(0, -0.06, 1.28)), "w")])
    arc = lambda a0, a1: np.where((np.mod(np.arctan2(Y, X) - a0, 2 * np.pi) < (a1 - a0)), np.abs(np.hypot(X, Y) - 0.62) - 0.085, 1.0)
    tip = lambda a, d: capsule((0.62 * np.cos(a) + 0.20 * np.cos(a), 0.62 * np.sin(a) + 0.20 * np.sin(a)), (0.62 * np.cos(a) + 0.26 * np.cos(a + d), 0.62 * np.sin(a) + 0.26 * np.sin(a + d)), 0.10, 0.02)
    put("auto", "ffb63a", [(f(arc(0.35, 2.75)), "a"), (f(arc(3.49, 5.89)), "a"), (f(tip(2.85, 1.9)), "a"), (f(tip(5.99, 1.9)), "a"),
                           (f(np.minimum(capsule((-0.24, -0.26), (0.20, 0.18), 0.065, 0.05), capsule((-0.26, -0.02), (-0.02, -0.26), 0.055))), "w"), (f(np.minimum(capsule((0.24, -0.26), (-0.20, 0.18), 0.065, 0.05), capsule((0.26, -0.02), (0.02, -0.26), 0.055))), "w")])
    put("event", "ff6a9a", [(f(box(0, -0.30, 0.50, 0.38, 0.10)), "g"), (f(box(0, 0.20, 0.60, 0.15, 0.08)), "w"), (f(box(0, -0.18, 0.075, 0.52, 0.03)), "w"),
                            (ring(np.hypot((X + 0.22) * 0.85, (Y - 0.52) * 1.25) - 0.19, 0.05), "a"), (ring(np.hypot((X - 0.22) * 0.85, (Y - 0.52) * 1.25) - 0.19, 0.05), "a")])
    put("mall", "ffb63a", [(f(np.minimum(capsule((-0.74, 0.52), (-0.50, 0.52), 0.055), capsule((-0.50, 0.52), (-0.28, -0.28), 0.055))), "w"), (f(np.maximum(box(0.16, 0.12, 0.50, 0.30, 0.08), -(X * 0.95 + 0.42 + (0.12 - Y) * -0.25))), "g"),
                           (f(capsule((-0.28, -0.30), (0.52, -0.30), 0.055)), "w"), (f(np.hypot(X + 0.14, Y + 0.60) - 0.115), "w"), (f(np.hypot(X - 0.42, Y + 0.60) - 0.115), "w")])
    ar = lambda y, s: np.minimum(capsule((-0.52, y), (0.52, y), 0.075), np.minimum(capsule((s * 0.54, y), (s * 0.24, y + 0.26), 0.075), capsule((s * 0.54, y), (s * 0.24, y - 0.26), 0.075)))
    put("trade", "7fe06a", [(f(ar(0.32, 1)), "w"), (f(ar(-0.32, -1)), "a")])
    bub = np.minimum(box(-0.14, 0.16, 0.52, 0.38, 0.24), capsule((-0.40, -0.12), (-0.56, -0.44), 0.13, 0.01))
    bub2 = np.minimum(box(0.30, -0.26, 0.42, 0.30, 0.20), capsule((0.50, -0.46), (0.66, -0.74), 0.11, 0.01))
    put("social", "4fd0e8", [(f(bub2), "a"), (f(bub), "w")] + [(f(np.hypot(X + 0.14 - dx, Y - 0.16) - 0.065), "a") for dx in (-0.22, 0, 0.22)])
    teeth = 0.60 + 0.10 * np.tanh(np.cos(A * 8) * 3.5)
    put("settings", "a8b8d0", [(sm(0.02, -0.02, R - teeth), "g"), (f(R - 0.40), "w"), (f(R - 0.22), "a")])
    door = np.maximum(np.abs(box(-0.14, 0, 0.46, 0.64, 0.14)) - 0.055, -(box(0.36, 0, 0.18, 0.26, 0.0)))
    put("exit", "ff6a5a", [(f(door), "w"), (f(np.minimum(capsule((-0.06, 0), (0.70, 0), 0.07), np.minimum(capsule((0.72, 0), (0.44, 0.27), 0.07), capsule((0.72, 0), (0.44, -0.27), 0.07)))), "a")])
    return out


def main():
    os.makedirs(OUT, exist_ok=True)
    save = lambda im, n: im.save(os.path.join(OUT, n + ".png"), optimize=True)
    n = 0
    for g, c in DEFCOL.items():
        a = Art(c, zlib.crc32(g.encode()) % 997)
        FAM[g](a, 0)
        save(a.done(), g + "_s")
        n += 1
    cnt = {}
    for sid, name, el, col, cls, eff, rad in skills():
        f = family(name, el, cls, eff, rad)
        if sid in HIDDEN:
            f, col = HIDDEN[sid]
        v = cnt.get(f, 0)
        cnt[f] = v + 1
        a = Art(col, zlib.crc32(sid.encode()) % 997)
        FAM[f](a, v)
        save(a.done(), "sk_" + sid)
        n += 1
    assert sum(cnt.values()) >= 40, "Skills.kt tidak terbaca: %s" % cnt
    for c, col, f in (("swordsman", "ff8a4a", sword), ("knight", "4a9aff", sword), ("assassin", "b070ff", daggers), ("archer", "6fe08a", arrow), ("mage", "7a8aff", bolt), ("cleric", "ffd86a", lance)):
        a = Art(col, 11)
        f(a, 0)
        save(a.done(), "atk_%s_s" % c)
    # tombol serang mengikuti senjata: latar menyala + gambar perlengkapan (eq_*_g dari equip_art.py)
    for w, col, items in (("rapier", "c08aff", ["rapier"]), ("greatsword", "ff8a4a", ["greatsword"]), ("dual", "5ac8ff", ["sword", "sword"]), ("axe", "ff7a4a", ["axe"]),
                          ("mace", "ffd86a", ["mace"]), ("hammer", "ffb05a", ["hammer"]), ("whip", "ff6a7a", ["whip"]), ("fist", "ffb08a", [])):
        a = Art(col, 17)
        a.crescent(0.75, r=0.80, w=0.13) if items else palms(a, 0)
        im = a.done().convert("RGBA")
        for i, it in enumerate(items):
            g = Image.open(os.path.join(OUT, "eq_%s_g.png" % it)).convert("RGBA").resize((int(im.width * 0.74),) * 2, Image.LANCZOS)
            if i == 1:
                g = g.transpose(Image.FLIP_LEFT_RIGHT)
            im.alpha_composite(g, (int(im.width * 0.13), int(im.height * 0.13)))
        save(im, "atkw_%s_s" % w)
    for k, im in (("act_dodge", act_dodge()), ("act_jump", act_jump()), ("act_fly", act_fly()), ("act_sit", act_sit()), ("act_guard", act_guard()), ("act_stall", act_stall()), ("act_cook", act_cook()), ("act_block", act_block()), ("act_up", chev(True)), ("act_down", chev(False))):
        save(im, k)
    for k, (im, _) in menu().items():
        save(im, "hm_" + k)
    print("skill art:", n, cnt)


if __name__ == "__main__":
    main()
