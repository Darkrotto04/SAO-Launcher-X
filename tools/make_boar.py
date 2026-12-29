#!/usr/bin/env python3
"""Babi hutan boss (karya sendiri): bentuk organik dari gabungan halus elips (SDF + marching cubes), warna di vertex.

Pemakaian: make_boar.py godot/monsters/boar.glb  → node Body, Head, Leg0-3 (poros di sendi) + Tusk.
"""
import json
import os
import struct
import sys

import numpy as np
from skimage.measure import marching_cubes



def ell(P, c, r, pitch=0.0):
    q = P - np.array(c)
    if pitch:
        s, k = np.sin(pitch), np.cos(pitch)
        q = np.stack([q[..., 0], q[..., 1] * k - q[..., 2] * s, q[..., 1] * s + q[..., 2] * k], -1)
    r = np.array(r)
    k0 = np.linalg.norm(q / r, axis=-1)
    k1 = np.linalg.norm(q / (r * r), axis=-1)
    return k0 * (k0 - 1.0) / np.maximum(k1, 1e-6)


def cap(P, a, b, ra, rb):
    a, b = np.array(a), np.array(b)
    ab = b - a
    t = np.clip(((P - a) @ ab) / (ab @ ab), 0, 1)
    return np.linalg.norm(P - (a + t[..., None] * ab), axis=-1) - (ra + (rb - ra) * t)


def smin(a, b, k):
    h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


def noise(P, f, seed):
    r = np.random.default_rng(seed)
    v = 0
    for _ in range(5):
        d = r.normal(size=3)
        v = v + np.sin(P @ d * f + r.uniform(0, 6.28))
    return v / 5


def mesh(fn, lo, hi, step):
    ax = [np.arange(l, h, step) for l, h in zip(lo, hi)]
    G = np.stack(np.meshgrid(*ax, indexing="ij"), -1)
    D = fn(G)
    v, f, n, _ = marching_cubes(D, 0.0, spacing=(step,) * 3)
    v = v + np.array(lo)
    e = 0.004
    g = np.stack([fn(v + np.eye(3)[i] * e) - fn(v - np.eye(3)[i] * e) for i in range(3)], -1)
    g /= np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-9)
    return v, f, g


def body(P):
    d = ell(P, (0, 1.02, 0.28), (0.50, 0.56, 0.62))          # bahu berpunuk
    d = smin(d, ell(P, (0, 0.92, -0.42), (0.43, 0.44, 0.66)), 0.25)
    d = smin(d, ell(P, (0, 1.42, 0.18), (0.16, 0.22, 0.52)), 0.22)  # surai
    d = smin(d, ell(P, (0, 0.98, 0.78), (0.34, 0.40, 0.34)), 0.2)
    for s in (-1, 1):
        d = smin(d, ell(P, (s * 0.30, 0.78, 0.36), (0.20, 0.34, 0.24)), 0.14)
        d = smin(d, ell(P, (s * 0.28, 0.78, -0.66), (0.20, 0.36, 0.28)), 0.14)
    d = smin(d, cap(P, (0, 1.05, -1.02), (0, 0.72, -1.22), 0.04, 0.02), 0.05)
    # bulu kasar: garis-garis searah punggung
    fur = np.sin(P[..., 0] * 46 + noise(P, 5, 1) * 3) * np.sin(P[..., 2] * 9 + P[..., 1] * 11 + noise(P, 4, 2) * 2)
    return d + 0.010 * fur * np.clip((P[..., 1] - 0.5) * 2, 0, 1.4) + 0.012 * noise(P, 9, 3)


HEAD = np.array([0, 1.02, 0.98])


def head(P):
    d = ell(P, (0, 1.00, 1.12), (0.27, 0.29, 0.36))
    d = smin(d, cap(P, (0, 0.92, 1.30), (0, 0.80, 1.78), 0.20, 0.135), 0.12)
    d = smin(d, ell(P, (0, 0.79, 1.83), (0.155, 0.135, 0.06)), 0.03)          # moncong
    d = smin(d, cap(P, (0, 0.76, 1.30), (0, 0.67, 1.64), 0.12, 0.075), 0.05)  # rahang
    for s in (-1, 1):
        d = np.maximum(d, -ell(P, (s * 0.062, 0.80, 1.90), (0.035, 0.045, 0.05)))
        d = smin(d, ell(P, (s * 0.15, 1.12, 1.30), (0.085, 0.06, 0.10)), 0.05)  # alis
        ear = ell(P, (s * 0.25, 1.32, 0.98), (0.10, 0.21, 0.045), -0.35)
        d = smin(d, ear, 0.05)
    return d + 0.007 * noise(P, 16, 5)


def leg(P, front):
    k = 1 if front else -1
    d = cap(P, (0, 0.60, 0), (0, 0.32, -0.05 * k), 0.155, 0.085)
    d = smin(d, cap(P, (0, 0.32, -0.05 * k), (0, 0.10, 0.02), 0.080, 0.062), 0.05)
    hoof = np.maximum(cap(P, (0, 0.10, 0.03), (0, 0.03, 0.09), 0.075, 0.095), -P[..., 1] + 0.005)
    d = smin(d, hoof, 0.02)
    return d


def colour(v, kind):
    n = 0.5 + 0.5 * noise(v, 14, 8)
    lo, hi = np.array([0.055, 0.032, 0.020]), np.array([0.21, 0.120, 0.068])
    c = lo + (hi - lo) * n[:, None]
    if kind == "body":
        t = np.clip((v[:, 1] - 1.28) / 0.22, 0, 1)[:, None]
        c = c * (1 - t) + np.array([0.022, 0.014, 0.010]) * t                 # surai gelap
        b = np.clip((0.66 - v[:, 1]) / 0.25, 0, 1)[:, None]
        c = c * (1 - 0.35 * b) + np.array([0.24, 0.16, 0.10]) * 0.35 * b
    if kind == "head":
        t = np.clip((v[:, 2] - 1.70) / 0.12, 0, 1)[:, None]
        c = c * (1 - t) + np.array([0.33, 0.13, 0.11]) * t
        for s in (-1, 1):
            e = np.linalg.norm(v - np.array([s * 0.205, 1.06, 1.36]), axis=1)
            c = np.where(e[:, None] < 0.045, np.array([1.0, 0.35, 0.02]), c)
    if kind == "leg":
        t = np.clip((0.12 - v[:, 1]) / 0.03, 0, 1)[:, None]
        c = c * (1 - t) + np.array([0.015, 0.012, 0.010]) * t
    return np.clip(c, 0, 1)


def tusk(s, big):
    pts, r = [], []
    for t in np.linspace(0, 1, 12):
        a = t * 1.9
        pts.append(np.array([s * (0.12 + 0.17 * np.sin(a * 0.9)), 0.70 + big * 0.34 * (1 - np.cos(a)), 1.60 + big * 0.20 * np.sin(a)]))
        r.append(0.052 * (1 - t) ** 0.8 + 0.003)
    V, F = [], []
    m = 10
    for i, p in enumerate(pts):
        d = pts[min(i + 1, 11)] - pts[max(i - 1, 0)]
        d /= np.linalg.norm(d)
        u = np.cross(d, [0, 0, 1.0]); u /= np.linalg.norm(u)
        w = np.cross(d, u)
        for k in range(m):
            a = k / m * 2 * np.pi
            V.append(p + (u * np.cos(a) + w * np.sin(a)) * r[i])
    for i in range(11):
        for k in range(m):
            a, b = i * m + k, i * m + (k + 1) % m
            F += [[a, a + m, b], [b, a + m, b + m]]
    V, F = np.array(V), np.array(F)
    N = np.zeros_like(V)
    fn = np.cross(V[F[:, 1]] - V[F[:, 0]], V[F[:, 2]] - V[F[:, 0]])
    for k in range(3):
        np.add.at(N, F[:, k], fn)
    N /= np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)
    c = np.array([pts[i // m] for i in range(len(V))])
    if ((V - c) * N).sum() < 0:
        N, F = -N, F[:, ::-1]
    return V, F, N


def main(out):
    parts = []

    def add(name, v, f, n, c, pivot, mat):
        # arah segitiga harus sama dengan normal
        fn = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fn * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        parts.append((name, (v - pivot).astype(np.float32), f.astype(np.uint32), n.astype(np.float32), c.astype(np.float32), pivot, mat))

    v, f, n = mesh(body, (-0.75, 0.2, -1.4), (0.75, 1.85, 1.25), 0.046)
    add("Body", v, f, n, colour(v, "body"), np.zeros(3), 0)
    v, f, n = mesh(head, (-0.5, 0.45, 0.7), (0.5, 1.65, 2.0), 0.031)
    add("Head", v, f, n, colour(v, "head"), HEAD, 0)
    for s in (-1, 1):
        for b in (1.0, 0.6):
            v, f, n = tusk(s, b)
            v = v + np.array([0, 0, 0.0 if b == 1.0 else -0.14])
            add("Tusk%d%d" % (s > 0, b == 1.0), v, f, n, np.tile([0.80, 0.72, 0.55], (len(v), 1)), HEAD, 1)
    for i, (x, z) in enumerate([(-0.30, 0.42), (0.30, 0.42), (-0.28, -0.72), (0.28, -0.72)]):
        v, f, n = mesh(lambda P, q=i: leg(P, q < 2), (-0.22, -0.02, -0.25), (0.22, 0.8, 0.25), 0.036)
        add("Leg%d" % i, v + np.array([x, 0, z]), f, n, colour(v, "leg"), np.array([x, 0.60, z]), 0)

    j = {"asset": {"version": "2.0", "generator": "make_boar.py"}, "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"name": "Boar", "children": []}], "meshes": [], "accessors": [], "bufferViews": [],
         "materials": [{"name": "Fur", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.9}}, {"name": "Tusk", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.35}}]}
    blob = bytearray()

    def acc(a, typ, ct, target):
        while len(blob) % 4:
            blob.append(0)
        j["bufferViews"].append({"buffer": 0, "byteOffset": len(blob), "byteLength": a.nbytes, "target": target})
        blob.extend(a.tobytes())
        d = {"bufferView": len(j["bufferViews"]) - 1, "componentType": ct, "count": a.shape[0], "type": typ}
        if typ == "VEC3" and target == 34962:
            d["min"], d["max"] = a.min(0).tolist(), a.max(0).tolist()
        j["accessors"].append(d)
        return len(j["accessors"]) - 1
    tri = 0
    for name, v, f, n, c, pivot, mat in parts:
        tri += len(f)
        j["meshes"].append({"name": name, "primitives": [{"material": mat, "attributes": {"POSITION": acc(v, "VEC3", 5126, 34962), "NORMAL": acc(n, "VEC3", 5126, 34962), "COLOR_0": acc(c, "VEC3", 5126, 34962)},
                                                         "indices": acc(f.reshape(-1, 1), "SCALAR", 5125, 34963)}]})
        j["nodes"][0]["children"].append(len(j["nodes"]))
        j["nodes"].append({"name": name, "mesh": len(j["meshes"]) - 1, "translation": [float(x) for x in pivot]})
    while len(blob) % 4:
        blob.append(0)
    j["buffers"] = [{"byteLength": len(blob)}]
    js = json.dumps(j, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    with open(out, "wb") as fh:
        fh.write(struct.pack("<III", 0x46546C67, 2, 28 + len(js) + len(blob)) + struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(blob), 0x004E4942) + blob)
    print("boar: %d segitiga, %d KB" % (tri, os.path.getsize(out) // 1024))


if __name__ == "__main__":
    main(sys.argv[1])
