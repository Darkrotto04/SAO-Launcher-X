#!/usr/bin/env python3
"""Serigala realistis: godot/creatures/wolf.glb dari tools/models/wolf_src.glb (Quaternius, CC0).

Rangka dan animasi tetap; jalanya dilas, dihaluskan (Loop subdivision), diberi surai leher, ekor lebat, moncong,
dan mata bola. Data untuk shader bulu (godot/scripts/wolf.gd):
  COLOR  r = gelap (punggung), g = terang (perut, moncong), b = hidung/bibir, a = panjang bulu
  UV, UV2 = posisi pose dasar (x, y) dan (z, 0), dipakai pola bulu agar ikut kulit saat bergerak
Pakai: python3 tools/make_wolf.py
"""
import json
import os
import struct

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools/models/wolf_src.glb")
OUT = os.path.join(ROOT, "godot/creatures/wolf.glb")
NC = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}
DT = {5126: np.float32, 5125: np.uint32, 5123: np.uint16, 5121: np.uint8}


def load(path):
    b = open(path, "rb").read()
    n = struct.unpack("<I", b[12:16])[0]
    return json.loads(b[20:20 + n]), b[28 + n:]


def read(j, bn, i):
    a = j["accessors"][i]
    v = j["bufferViews"][a["bufferView"]]
    dt, nc = np.dtype(DT[a["componentType"]]), NC[a["type"]]
    off = v.get("byteOffset", 0) + a.get("byteOffset", 0)
    st = v.get("byteStride") or dt.itemsize * nc
    raw = np.frombuffer(bn, np.uint8, count=st * (a["count"] - 1) + dt.itemsize * nc, offset=off)
    out = np.stack([raw[k * st:k * st + dt.itemsize * nc] for k in range(a["count"])]).copy().view(dt).reshape(a["count"], nc)
    if a.get("normalized"):
        out = out.astype(np.float32) / np.iinfo(dt).max
    return out


def loop(X, F, crease=0.0):
    """Satu tingkat Loop subdivision untuk semua kolom X (posisi, bobot tulang, warna)."""
    E = np.sort(np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]), 1)
    U, inv, cnt = np.unique(E, axis=0, return_inverse=True, return_counts=True)
    inv = inv.reshape(3, -1).T
    n, m = len(X), len(U)
    opp = np.zeros((m, X.shape[1]))
    for k in range(3):
        np.add.at(opp, inv[:, k], X[F[:, (k + 2) % 3]])
    mid = X[U].sum(1)
    new_e = np.where((cnt == 2)[:, None], mid * 0.375 + opp * 0.125, mid * 0.5)
    deg = np.zeros(n)
    nb = np.zeros_like(X)
    for a, b in ((0, 1), (1, 0)):
        np.add.at(deg, U[:, a], 1)
        np.add.at(nb, U[:, a], X[U[:, b]])
    be = U[cnt != 2]
    bd, bn = np.zeros(n), np.zeros_like(X)
    for a, b in ((0, 1), (1, 0)):
        np.add.at(bd, be[:, a], 1)
        np.add.at(bn, be[:, a], X[be[:, b]])
    beta = np.where(deg == 3, 3 / 16.0, 3.0 / (8.0 * np.maximum(deg, 1)))[:, None] * (1 - crease)
    keep = X * (1 - deg[:, None] * beta) + nb * beta
    edge = bd == 2
    keep[edge] = X[edge] * 0.75 + bn[edge] * 0.125
    keep[bd > 2] = X[bd > 2]
    e = inv + n
    G = np.concatenate([np.stack([F[:, 0], e[:, 0], e[:, 2]], 1), np.stack([F[:, 1], e[:, 1], e[:, 0]], 1),
                        np.stack([F[:, 2], e[:, 2], e[:, 1]], 1), e])
    return np.concatenate([keep, new_e]), G


def normals(P, F):
    N = np.zeros_like(P)
    fn = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]])
    for k in range(3):
        np.add.at(N, F[:, k], fn)
    return N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def main():
    j, bn = load(SRC)
    joints = [j["nodes"][k]["name"] for k in j["skins"][0]["joints"]]
    nb = len(joints)
    P, W, L, F, eyes = [], [], [], [], []
    for p in j["meshes"][0]["primitives"]:
        name = j["materials"][p["material"]]["name"]
        pos = read(j, bn, p["attributes"]["POSITION"]).astype(float)
        jt = read(j, bn, p["attributes"]["JOINTS_0"]).astype(int)
        wt = read(j, bn, p["attributes"]["WEIGHTS_0"]).astype(float)
        d = np.zeros((len(pos), nb))
        for k in range(4):
            np.add.at(d, (np.arange(len(pos)), jt[:, k]), wt[:, k])
        ix = read(j, bn, p["indices"]).reshape(-1, 3).astype(int) + sum(len(q) for q in P)
        lab = {"Main": (0, 0), "Main_Light": (1, 0), "Nose": (0, 1), "Eyes_Black": (0, 0)}[name]
        if name.startswith("Eyes"):
            for s in (-1, 1):
                eyes.append(pos[pos[:, 0] * s > 0].mean(0))
        P.append(pos); W.append(d); L.append(np.tile(lab, (len(pos), 1))); F.append(ix)
    P, W, L, F = np.concatenate(P), np.concatenate(W), np.concatenate(L).astype(float), np.concatenate(F)
    # las: titik di posisi sama jadi satu (warna = rata-rata, sehingga batas bulu melebur)
    _, first, inv = np.unique(np.round(P, 4), axis=0, return_index=True, return_inverse=True)
    inv = inv.reshape(-1)
    cnt = np.bincount(inv)[:, None]
    LL = np.zeros((len(first), 2)); np.add.at(LL, inv, L)
    X = np.concatenate([P[first], W[first], LL / cnt], 1)
    F = inv[F]
    F = F[(F[:, 0] != F[:, 1]) & (F[:, 1] != F[:, 2]) & (F[:, 2] != F[:, 0])]
    print("las:", len(X), "titik", len(F), "segitiga; tulang", nb)
    X, F = loop(X, F, 0.35)      # satu tingkat cukup: helai bulu digambar shader, bukan jala
    P, W, L = X[:, :3], X[:, 3:3 + nb], X[:, 3 + nb:]
    part = {k: sum((W[:, i] for i, n in enumerate(joints) if n.startswith(k)), np.zeros(len(P))) for k in ("Head", "Ear", "Neck", "Tail", "Torso", "Back", "Front")}
    N = normals(P, F)
    x, y, z = P.T
    leg = smooth(1.35, 0.75, y) * (np.abs(x) > 0.08)
    ruff = part["Neck"] * (0.55 + 0.45 * smooth(0.6, -0.4, N[:, 1])) + 0.35 * smooth(0.6, 1.25, z) * (part["Torso"] + part["Front"]) * smooth(1.1, 1.5, y)
    tailb = part["Tail"] * smooth(-1.35, -1.8, z) * smooth(-3.0, -2.6, z)
    P = P + N * (0.075 * np.clip(ruff, 0, 1) + 0.055 * tailb - 0.02 * leg)[:, None]
    # panjang bulu: surai & ekor panjang, kaki & muka pendek, hidung tidak berbulu
    muzzle = part["Head"] * smooth(2.0, 2.3, z)
    fur = 0.55 + 0.45 * np.clip(ruff + tailb, 0, 1) - 0.38 * leg - 0.35 * part["Head"] - 0.35 * part["Ear"]
    fur = np.clip(fur, 0.1, 1) * (1 - np.clip(L[:, 1] * 1.6, 0, 1)) * (1 - 0.7 * muzzle)
    dark = smooth(0.15, 0.85, N[:, 1]) * smooth(1.35, 1.75, y) * (1 - 0.65 * part["Head"])
    dark = np.maximum(dark, 0.85 * part["Tail"] * smooth(-2.5, -2.85, z))
    dark = np.maximum(dark, 0.6 * part["Ear"] * smooth(0.3, -0.3, N[:, 2]))
    # garis gelap di pangkal hidung sampai dahi dan di sekitar mata, pipi terang
    dark = np.maximum(dark, 0.7 * part["Head"] * smooth(0.45, 0.9, N[:, 1]) * smooth(0.16, 0.05, np.abs(x)))
    for c in eyes:
        dark = np.maximum(dark, 0.85 * smooth(0.17, 0.08, np.linalg.norm(P - c, axis=1)))
    light = np.clip(L[:, 0], 0, 1) * 0.75 + 0.55 * smooth(0.0, -0.8, N[:, 1]) + 0.35 * leg
    light = np.clip(light * (1 - 0.7 * dark), 0, 1)
    C = np.clip(np.stack([dark, light, L[:, 1], fur], 1), 0, 1)
    N = normals(P, F)
    top = np.argsort(-W, 1)[:, :4]
    tw = np.take_along_axis(W, top, 1); tw /= np.maximum(tw.sum(1, keepdims=True), 1e-9)

    b = bytearray(bn[:j["buffers"][0]["byteLength"]])

    def view(data):
        while len(b) % 4:
            b.append(0)
        j["bufferViews"].append({"buffer": 0, "byteOffset": len(b), "byteLength": len(data)})
        b.extend(data)
        return len(j["bufferViews"]) - 1

    def acc(a, typ, mm=False, norm=False):
        ct = {np.dtype(v): k for k, v in DT.items()}[a.dtype]
        o = {"bufferView": view(np.ascontiguousarray(a).tobytes()), "componentType": ct, "count": len(a), "type": typ}
        if norm:
            o["normalized"] = True
        if mm:
            o["min"], o["max"] = a.min(0).astype(float).tolist(), a.max(0).astype(float).tolist()
        j["accessors"].append(o)
        return len(j["accessors"]) - 1

    def prim(P, N, F, C, J, W, mat):
        f = np.float32
        return {"attributes": {"POSITION": acc(P.astype(f), "VEC3", True), "NORMAL": acc(N.astype(f), "VEC3"),
                               "TEXCOORD_0": acc(P[:, :2].astype(f), "VEC2"),
                               "TEXCOORD_1": acc(np.stack([P[:, 2], P[:, 2] * 0], 1).astype(f), "VEC2"),
                               "COLOR_0": acc(C.astype(f), "VEC4"),
                               "JOINTS_0": acc(J.astype(np.uint8), "VEC4"), "WEIGHTS_0": acc(W.astype(f), "VEC4")},
                "indices": acc(F.reshape(-1).astype(np.uint16), "SCALAR"), "material": mat}

    # mata: bola kecil di soket; r = pupil, g = iris, b = tepi kelopak
    head = joints.index("Head")
    ep, en, ec, ef = [], [], [], []
    for c in eyes:
        s = np.sign(c[0])
        ax = np.array([s * 0.80, 0.16, 0.58]); ax /= np.linalg.norm(ax)
        u = np.cross([0, 1, 0], ax); u /= np.linalg.norm(u); v = np.cross(ax, u)
        base, seg, ring = sum(len(q) for q in ep), 16, 9
        pts, col = [], []
        for r in range(ring + 1):
            th = np.pi * 0.62 * r / ring
            for k in range(seg):
                ph = 2 * np.pi * k / seg
                pts.append(np.cos(th) * ax + np.sin(th) * (np.cos(ph) * u + np.sin(ph) * v))
                deg = np.degrees(th)
                col.append([float(deg < 20), float(20 <= deg < 45), float(deg >= 45 or (v[1] * np.sin(ph) * np.sin(th) > 0.42)), 0])
        pts = np.array(pts)
        f = [[base + r * seg + k, base + (r + 1) * seg + k, base + (r + 1) * seg + (k + 1) % seg] for r in range(ring) for k in range(seg)]
        f += [[base + r * seg + k, base + (r + 1) * seg + (k + 1) % seg, base + r * seg + (k + 1) % seg] for r in range(ring) for k in range(seg)]
        ep.append(c - ax * 0.040 + pts * np.array([1.0, 0.86, 1.0]) * 0.066); en.append(pts); ec.append(np.array(col)); ef.append(np.array(f))
    ep, en, ec, ef = map(np.concatenate, (ep, en, ec, ef))
    j["materials"] = [{"name": "Fur", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.9}},
                      {"name": "Eyes", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.1}}]
    J = np.zeros((len(ep), 4)); J[:, 0] = head
    WW = np.zeros((len(ep), 4)); WW[:, 0] = 1
    j["meshes"][0]["primitives"] = [prim(P, N, F, C, top, tw, 0), prim(ep, en, ef, ec, J, WW, 1)]
    # buang data jala lama: susun ulang buffer hanya dengan accessor yang dipakai
    used = []
    for p in j["meshes"][0]["primitives"]:
        used += list(p["attributes"].values()) + [p["indices"]]
    used.append(j["skins"][0]["inverseBindMatrices"])
    for a in j["animations"]:
        for s in a["samplers"]:
            used += [s["input"], s["output"]]
    used = sorted(set(used))
    old = bytes(b)
    data = {i: read(j, old, i) for i in used if not j["accessors"][i].get("normalized")}
    raw = {i: dict(j["accessors"][i]) for i in used}
    b = bytearray(); j["bufferViews"] = []; mp = {}; accs = []
    for i in used:
        a = raw[i]
        assert i in data, "accessor ternormalisasi"
        a.pop("byteOffset", None); a["bufferView"] = view(data[i].tobytes())
        mp[i] = len(accs); accs.append(a)
    j["accessors"] = accs
    for p in j["meshes"][0]["primitives"]:
        p["attributes"] = {k: mp[v] for k, v in p["attributes"].items()}; p["indices"] = mp[p["indices"]]
    j["skins"][0]["inverseBindMatrices"] = mp[j["skins"][0]["inverseBindMatrices"]]
    for a in j["animations"]:
        for s in a["samplers"]:
            s["input"], s["output"] = mp[s["input"]], mp[s["output"]]
    j["buffers"] = [{"byteLength": len(b)}]
    j["asset"]["generator"] = "SAO make_wolf.py"
    js = json.dumps(j, separators=(",", ":")).encode(); js += b" " * (-len(js) % 4)
    b.extend(b"\0" * (-len(b) % 4))
    with open(OUT, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, 28 + len(js) + len(b)))
        f.write(struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(b), 0x004E4942) + bytes(b))
    print("tulis", os.path.relpath(OUT, ROOT), os.path.getsize(OUT) // 1024, "KB;", len(P), "titik", len(F), "segitiga")


if __name__ == "__main__":
    main()
