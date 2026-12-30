#!/usr/bin/env python3
"""Pasang rangka pada model makhluk diam (CC0) untuk tunggangan & pet SAO World 3D.

Hasilnya di-commit ke godot/creatures/, jadi CI tidak perlu menjalankan skrip ini.
Pemakaian: make_creatures.py <folder glb sumber tanpa Draco> <folder keluaran>
Sumber (CC0): github.com/oosawak/cc0-monsters files/grab3d (dragon, crystal-dragon, griffin, phoenix, baby-dragon,
low-poly-unicorn; dibuat grab3d.com), disederhanakan dengan `gltf-transform weld/simplify/resize/dequantize`.

Tiap model: sendi ditulis dalam koordinat asli, model lalu diputar agar punggung searah +Z, dipusatkan, dan
diskalakan. Bobot = kebalikan jarak geodesik (menyusuri permukaan) ke tiap tulang, sehingga sayap yang
menempel ke badan tidak ikut kaki. Semua tulang tanpa rotasi istirahat: beast.gd menganimasikannya langsung.
"""
import colorsys
import os
import sys

import numpy as np
from PIL import Image
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import dijkstra

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_vroid import Glb, Vrm  # noqa: E402

# tulang: nama, induk, sendi. "_e" = ujung (bukan tulang, hanya penutup segmen)
SPEC = {
    "dragon": {"file": "dragon", "yaw": 33, "len": 2.9, "saddle": (-0.22, 0.12), "bones": [
        ("hips", None, (0.30, 1.35, -0.50)), ("spine", "hips", (-0.15, 1.50, 0.05)), ("chest", "spine", (-0.50, 1.60, 0.50)),
        ("neck1", "chest", (-0.60, 2.10, 0.85)), ("neck2", "neck1", (-0.50, 2.60, 1.00)), ("head", "neck2", (-0.25, 2.78, 1.20)), ("head_e", "head", (0.20, 2.45, 1.50)),
        ("tail1", "hips", (0.65, 1.15, -0.90)), ("tail2", "tail1", (1.20, 0.80, -1.30)), ("tail3", "tail2", (1.90, 0.50, -1.35)), ("tail4", "tail3", (2.40, 0.80, -1.28)), ("tail4_e", "tail4", (2.00, 1.35, -1.45)),
        ("wingL1", "chest", (0.05, 1.90, 0.30)), ("wingL2", "wingL1", (0.50, 3.45, 0.95)), ("wingL2_e", "wingL2", (1.90, 2.20, 0.50)),
        ("wingR1", "chest", (-0.62, 1.90, -0.02)), ("wingR2", "wingR1", (-1.35, 3.45, 0.15)), ("wingR2_e", "wingR2", (-2.20, 2.20, -0.80)),
        ("legFL1", "chest", (-0.10, 1.35, 0.50)), ("legFL2", "legFL1", (0.00, 0.75, 0.60)), ("legFL2_e", "legFL2", (-0.15, 0.20, 0.95)),
        ("legFR1", "chest", (-0.85, 1.35, 0.20)), ("legFR2", "legFR1", (-0.92, 0.75, 0.35)), ("legFR2_e", "legFR2", (-1.12, 0.20, 0.70)),
        ("legHL1", "hips", (0.50, 1.25, -0.25)), ("legHL2", "legHL1", (0.65, 0.80, -0.40)), ("legHL2_e", "legHL2", (0.86, 0.15, -0.60)),
        ("legHR1", "hips", (0.00, 1.25, -0.65)), ("legHR2", "legHR1", (-0.02, 0.75, -0.90)), ("legHR2_e", "legHR2", (0.05, 0.15, -1.08))]},
    "wyvern": {"file": "crystal-dragon", "yaw": 60, "len": 2.9, "saddle": (-0.45, 0.25), "ice": True, "bones": [
        ("hips", None, (0.40, 2.10, -0.30)), ("spine", "hips", (-0.40, 2.20, 0.20)), ("chest", "spine", (-1.00, 2.40, 0.55)),
        ("neck1", "chest", (-1.40, 3.00, 0.75)), ("neck2", "neck1", (-1.50, 3.60, 0.65)), ("head", "neck2", (-1.25, 4.10, 1.00)), ("head_e", "head", (-0.95, 3.75, 1.75)),
        ("tail1", "hips", (0.90, 1.70, -0.75)), ("tail2", "tail1", (1.50, 1.20, -1.00)), ("tail3", "tail2", (2.10, 0.75, -0.30)), ("tail4", "tail3", (2.20, 0.50, 1.00)), ("tail5", "tail4", (1.40, 0.30, 2.30)), ("tail5_e", "tail5", (0.10, 0.20, 2.95)),
        ("wingL1", "chest", (-0.50, 2.70, 0.72)), ("wingL2", "wingL1", (-0.10, 3.95, 1.95)), ("wingL2_e", "wingL2", (1.60, 2.30, 1.40)),
        ("wingR1", "chest", (-0.87, 2.70, 0.12)), ("wingR2", "wingR1", (-1.85, 4.10, -1.15)), ("wingR2_e", "wingR2", (-1.50, 2.20, -2.50)),
        ("legFL1", "chest", (-0.70, 1.90, 0.75)), ("legFL2", "legFL1", (-0.60, 1.10, 1.05)), ("legFL2_e", "legFL2", (-0.95, 0.20, 1.45)),
        ("legFR1", "chest", (-1.20, 1.90, 0.00)), ("legFR2", "legFR1", (-1.40, 1.10, -0.20)), ("legFR2_e", "legFR2", (-1.80, 0.20, 0.15)),
        ("legHL1", "hips", (0.50, 1.80, 0.20)), ("legHL2", "legHL1", (0.75, 1.10, 0.20)), ("legHL2_e", "legHL2", (0.88, 0.20, 0.28)),
        ("legHR1", "hips", (0.00, 1.80, -0.55)), ("legHR2", "legHR1", (-0.10, 1.10, -0.83)), ("legHR2_e", "legHR2", (0.20, 0.20, -0.92))]},
    "griffin": {"file": "griffin", "yaw": 43, "len": 2.3, "saddle": (0.10, 0.02), "bones": [
        ("hips", None, (0.60, 1.35, -0.40)), ("spine", "hips", (0.18, 1.45, 0.02)), ("chest", "spine", (-0.25, 1.60, 0.45)),
        ("neck1", "chest", (-0.30, 2.10, 0.65)), ("head", "neck1", (-0.22, 2.50, 0.90)), ("head_e", "head", (0.00, 2.40, 1.22)),
        ("tail1", "hips", (0.82, 1.25, -0.60)), ("tail2", "tail1", (1.15, 0.85, -0.80)), ("tail3", "tail2", (1.50, 0.50, -0.95)), ("tail3_e", "tail3", (1.88, 0.55, -1.12)),
        ("wingL1", "chest", (0.20, 1.95, 0.30)), ("wingL2", "wingL1", (0.70, 2.70, 0.72)), ("wingL2_e", "wingL2", (1.75, 1.40, 0.00)),
        ("wingR1", "chest", (-0.52, 1.95, -0.05)), ("wingR2", "wingR1", (-1.05, 2.75, 0.18)), ("wingR2_e", "wingR2", (-1.70, 1.00, -0.62)),
        ("legFL1", "chest", (0.05, 1.20, 0.60)), ("legFL2", "legFL1", (0.04, 0.70, 0.72)), ("legFL2_e", "legFL2", (-0.02, 0.15, 0.95)),
        ("legFR1", "chest", (-0.45, 1.20, 0.22)), ("legFR2", "legFR1", (-0.50, 0.70, 0.27)), ("legFR2_e", "legFR2", (-0.68, 0.15, 0.38)),
        ("legHL1", "hips", (0.70, 1.15, -0.12)), ("legHL2", "legHL1", (0.92, 0.68, -0.18)), ("legHL2_e", "legHL2", (1.05, 0.12, -0.18)),
        ("legHR1", "hips", (0.35, 1.15, -0.45)), ("legHR2", "legHR1", (0.38, 0.68, -0.60)), ("legHR2_e", "legHR2", (0.30, 0.12, -0.72))]},
    "phoenix": {"file": "phoenix", "yaw": 5, "len": 1.5, "saddle": (-0.2, 0.2), "bones": [
        ("hips", None, (-0.20, 0.75, 0.20)), ("chest", "hips", (-0.20, 1.20, 0.45)), ("neck1", "chest", (-0.18, 1.60, 0.40)), ("head", "neck1", (-0.15, 1.95, 0.42)), ("head_e", "head", (-0.10, 1.82, 0.70)),
        ("tail1", "hips", (-0.30, 0.60, -0.10)), ("tail2", "tail1", (-0.40, 0.40, -0.50)), ("tail2_e", "tail2", (-0.50, 0.35, -0.75)),
        ("wingL1", "chest", (0.02, 1.25, 0.38)), ("wingL2", "wingL1", (0.50, 1.60, 0.30)), ("wingL2_e", "wingL2", (1.10, 1.75, 0.18)),
        ("wingR1", "chest", (-0.42, 1.25, 0.28)), ("wingR2", "wingR1", (-0.80, 1.60, -0.02)), ("wingR2_e", "wingR2", (-1.10, 1.80, -0.42)),
        ("legHL1", "hips", (0.07, 0.65, 0.35)), ("legHL2", "legHL1", (0.07, 0.35, 0.36)), ("legHL2_e", "legHL2", (0.10, 0.10, 0.46)),
        ("legHR1", "hips", (-0.42, 0.65, 0.30)), ("legHR2", "legHR1", (-0.48, 0.32, 0.41)), ("legHR2_e", "legHR2", (-0.54, 0.10, 0.52))]},
    "baby_dragon": {"file": "baby-dragon", "yaw": 18, "len": 1.0, "saddle": (-0.05, 0.0), "bones": [
        ("hips", None, (-0.03, 0.07, -0.04)), ("chest", "hips", (-0.10, 0.17, 0.06)), ("neck1", "chest", (-0.10, 0.24, 0.08)), ("head", "neck1", (-0.10, 0.31, 0.09)), ("head_e", "head", (-0.09, 0.36, 0.14)),
        ("tail1", "hips", (0.06, 0.05, -0.08)), ("tail2", "tail1", (0.15, 0.04, -0.10)), ("tail2_e", "tail2", (0.25, 0.10, -0.14)),
        ("wingL1", "chest", (-0.01, 0.22, 0.03)), ("wingL2", "wingL1", (0.02, 0.262, 0.04)), ("wingL2_e", "wingL2", (0.11, 0.16, 0.01)),
        ("wingR1", "chest", (-0.165, 0.21, 0.00)), ("wingR2", "wingR1", (-0.20, 0.25, -0.02)), ("wingR2_e", "wingR2", (-0.25, 0.15, -0.15))]},
    "unicorn": {"file": "low-poly-unicorn", "yaw": 0, "len": 2.1, "saddle": (0.03, 0.02), "bones": [
        ("hips", None, (0.03, 1.20, -0.42)), ("chest", "hips", (0.03, 1.20, 0.48)), ("neck1", "chest", (0.03, 1.55, 0.65)), ("head", "neck1", (0.04, 2.00, 0.78)), ("head_e", "head", (0.05, 1.85, 1.00)),
        ("tail1", "hips", (0.00, 1.45, -0.62)), ("tail2", "tail1", (-0.05, 1.05, -0.95)), ("tail2_e", "tail2", (0.00, 0.40, -1.00)),
        ("legFL1", "chest", (0.20, 1.02, 0.65)), ("legFL2", "legFL1", (0.20, 0.55, 0.68)), ("legFL2_e", "legFL2", (0.24, 0.08, 0.72)),
        ("legFR1", "chest", (-0.13, 1.02, 0.55)), ("legFR2", "legFR1", (-0.14, 0.55, 0.60)), ("legFR2_e", "legFR2", (-0.16, 0.08, 0.58)),
        ("legHL1", "hips", (0.20, 1.05, -0.33)), ("legHL2", "legHL1", (0.23, 0.65, -0.52)), ("legHL2_e", "legHL2", (0.30, 0.08, -0.46)),
        ("legHR1", "hips", (-0.13, 1.05, -0.38)), ("legHR2", "legHR1", (-0.17, 0.65, -0.57)), ("legHR2_e", "legHR2", (-0.23, 0.08, -0.60))]},
}


class Src(Vrm):
    """Pembaca GLB biasa (tanpa pemeriksaan metadata VRM)."""

    def __init__(self, path):
        import json
        import struct
        d = open(path, "rb").read()
        n = struct.unpack("<I", d[12:16])[0]
        self.j = json.loads(d[20:20 + n])
        self.b = d[28 + n:]

    def all(self):
        P, U, F, n, img = [], [], [], 0, None
        for m in self.j["meshes"]:
            for p in m["primitives"]:
                q = self.acc(p["attributes"]["POSITION"]).astype(float)
                P.append(q)
                U.append(self.acc(p["attributes"]["TEXCOORD_0"]).astype(float))
                F.append(self.acc(p["indices"]).astype(int) + n)
                n += len(q)
                img = img or self.image(p["material"])
        return np.concatenate(P), np.concatenate(U), np.concatenate(F).reshape(-1, 3), img


def seg_dist(P, a, b):
    ab = b - a
    t = np.clip(((P - a) @ ab) / max(ab @ ab, 1e-12), 0, 1)
    return np.linalg.norm(P - (a + t[:, None] * ab), axis=1)


def weights(V, T, bones):
    """Bobot per vertex gabungan (n × jumlah tulang)."""
    n = len(V)
    e = np.concatenate([T[:, [0, 1]], T[:, [1, 2]], T[:, [2, 0]]])
    e = np.unique(np.sort(e, 1), axis=0)
    e = e[e[:, 0] != e[:, 1]]
    ln = np.linalg.norm(V[e[:, 0]] - V[e[:, 1]], axis=1) + 1e-9
    pos = {b[0]: np.array(b[2], float) for b in bones}
    real = [b for b in bones if not b[0].endswith("_e")]
    size = np.ptp(V, 0).max()
    D = np.zeros((n, len(real)))
    for k, (name, _, _) in enumerate(real):
        kids = [c for c in bones if c[1] == name]
        main = next((c for c in kids if c[0].rstrip("0123456789_e") == name.rstrip("0123456789_e")), kids[0] if kids else None)
        a = pos[name]
        b = pos[main[0]] if main else a
        euc = seg_dist(V, a, b)
        seeds = {}
        for t in np.linspace(0, 1, 9):
            d = np.linalg.norm(V - (a * (1 - t) + b * t), axis=1)
            for i in np.argsort(d)[:8]:
                seeds[i] = euc[i]
        si = np.array(list(seeds))
        g = coo_matrix((np.concatenate([ln, np.array([seeds[i] for i in si]) * 0.5 + 1e-9]),
                        (np.concatenate([e[:, 0], np.full(len(si), n)]), np.concatenate([e[:, 1], si]))), (n + 1, n + 1))
        d = dijkstra(g, directed=False, indices=n)[:n]
        d[~np.isfinite(d)] = (euc[~np.isfinite(d)] + size)
        D[:, k] = d * 0.75 + euc * 0.25
    W = 1.0 / (D / size + 0.004) ** 5
    W /= W.sum(1, keepdims=True)
    # haluskan di permukaan
    A = coo_matrix((np.ones(len(e) * 2), (np.concatenate([e[:, 0], e[:, 1]]), np.concatenate([e[:, 1], e[:, 0]]))), (n, n)).tocsr()
    deg = np.maximum(np.asarray(A.sum(1)).reshape(-1), 1)
    for _ in range(6):
        W = 0.5 * W + 0.5 * (A @ W) / deg[:, None]
    return W, real


def ice(img):
    """Biru-ungu kristal → putih es untuk Snow Wyvern."""
    a = np.asarray(img.convert("RGB")).astype(np.float32) / 255
    l = a @ np.array([0.35, 0.45, 0.20], np.float32)
    purple = np.clip((a[..., 0] - a[..., 1]) * 3.0, 0, 1)[..., None]
    l = np.clip((l / np.percentile(l, 97)) ** 0.62, 0, 1)[..., None]
    body = np.array([0.30, 0.42, 0.58]) * (1 - l) + np.array([0.93, 0.97, 1.0]) * l
    crys = np.array([0.10, 0.42, 0.72]) * (1 - l) + np.array([0.62, 0.93, 1.0]) * l
    return Image.fromarray((np.clip(body * (1 - purple) + crys * purple, 0, 1) * 255).astype(np.uint8), "RGB").convert("RGBA")


def white(img):
    """Sayap griffin → putih keunguan untuk Pegasus."""
    a = np.asarray(img.convert("RGB")).astype(np.float32) / 255
    l = np.clip((a @ np.array([0.45, 0.45, 0.10], np.float32)) * 1.15, 0, 1)[..., None] ** 0.7
    c = np.array([0.42, 0.42, 0.62]) * (1 - l) + np.array([1.0, 0.99, 1.0]) * l
    return Image.fromarray((np.clip(c, 0, 1) * 255).astype(np.uint8), "RGB").convert("RGBA")


def rig(src, spec):
    P, U, F, img = Src(src).all()
    key = np.round(P / (np.ptp(P, 0).max() * 1e-4)).astype(int)
    _, first, inv = np.unique(key, axis=0, return_index=True, return_inverse=True)
    inv = inv.reshape(-1)
    V, T = P[first], inv[F]
    W, real = weights(V, T, spec["bones"])
    # putar, pusatkan di pelana, skala: panjang pinggul..kepala = len
    y = np.radians(spec["yaw"])
    R = np.array([[np.cos(y), 0, np.sin(y)], [0, 1, 0], [-np.sin(y), 0, np.cos(y)]])
    pos = {b[0]: np.array(b[2], float) for b in spec["bones"]}
    c = np.array([spec["saddle"][0], P[:, 1].min(), spec["saddle"][1]])
    hx = (R @ (pos["head_e"] - c))[2] - (R @ (pos["hips"] - c))[2]
    s = spec["len"] / hx if spec["file"] != "baby-dragon" else spec["len"] / np.ptp(P[:, 1])
    f = lambda q: ((q - c) @ R.T) * s
    return {"P": f(P), "U": U, "F": F, "inv": inv, "W": W, "real": real, "pos": {k: f(v) for k, v in pos.items()},
            "img": ice(img) if spec.get("ice") else img}


def normals(P, F, inv):
    n = np.zeros((inv.max() + 1, 3))
    fn = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]])
    for k in range(3):
        np.add.at(n, inv[F[:, k]], fn)
    n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-12)
    return n[inv]


def save(out, name, parts, bones, pos):
    """parts: [(nama material, r, daftar segitiga, bobot per vertex ke `bones`)]"""
    g = Glb()
    idx = {b[0]: i for i, b in enumerate(bones)}
    for b in bones:
        par = b[1]
        g.j["nodes"].append({"name": b[0], "translation": [float(x) for x in pos[b[0]] - (pos[par] if par else 0)]})
    for b in bones:
        if b[1]:
            g.j["nodes"][idx[b[1]]].setdefault("children", []).append(idx[b[0]])
    ibm = np.tile(np.eye(4, dtype=np.float32), (len(bones), 1, 1))
    for i, b in enumerate(bones):
        ibm[i, 3, :3] = -pos[b[0]]
    g.j["skins"] = [{"joints": list(range(len(bones))), "skeleton": 0, "inverseBindMatrices": g.accessor(ibm.reshape(-1, 16), "MAT4")}]
    prims = []
    for mat, r, F, W, off in parts:
        u, q = np.unique(F, return_inverse=True)
        w = W[r["inv"][u]]
        top = np.argsort(-w, axis=1)[:, :4]
        ww = np.take_along_axis(w, top, 1)
        ww /= np.maximum(ww.sum(1, keepdims=True), 1e-9)
        im = r["img"].convert("RGB")
        im.thumbnail((1024, 1024), Image.LANCZOS)
        prims.append(g.prim({"pos": off(r["P"][u]), "nrm": normals(r["P"], r["F"], r["inv"])[u], "uv": r["U"][u], "idx": q.reshape(-1), "joints": top, "weights": ww}, g.material(mat, im, False, True)))
    g.j["meshes"].append({"name": name, "primitives": prims})
    n = len(g.j["nodes"])
    g.j["nodes"] += [{"name": "Mesh", "mesh": 0, "skin": 0}, {"name": name, "children": [0, n]}]
    g.j["scenes"][0]["nodes"] = [n + 1]
    g.save(os.path.join(out, name + ".glb"))


def main():
    src, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    R = {}
    for name, sp in SPEC.items():
        r = R[name] = rig(os.path.join(src, sp["file"] + ".glb"), sp)
        if name != "unicorn":
            save(out, name, [("Body", r, r["F"], r["W"], lambda p: p)], r["real"], r["pos"])
        top = r["P"][(abs(r["P"][:, 0]) < 0.16) & (abs(r["P"][:, 2]) < 0.16) & (r["P"][:, 1] < r["pos"]["chest"][1] * 1.35)][:, 1].max()
        print("    %s punggung %.2f m, tinggi %.2f, lebar %.2f, panjang %.2f" % (name, top, np.ptp(r["P"][:, 1]), np.ptp(r["P"][:, 0]), np.ptp(r["P"][:, 2])))
    # unicorn & pegasus (badan unicorn tanpa tanduk + sayap griffin)
    un, gr = R["unicorn"], dict(R["griffin"])
    gr["img"] = white(gr["img"])
    save(out, "unicorn", [("Body", un, un["F"], un["W"], lambda p: p)], un["real"], un["pos"])
    V = un["P"][un["F"]].mean(1)
    k = un["pos"]["head"][1]
    horn = (V[:, 1] > k + 0.10) & (V[:, 2] > un["pos"]["head"][2] + 0.17)
    names = [b[0] for b in gr["real"]]
    wi = [names.index(x) for x in ("wingL1", "wingL2", "wingR1", "wingR2")]
    ww = gr["W"][:, wi].sum(1)[gr["inv"]]
    WF = gr["F"][(ww[gr["F"]] > 0.55).all(1)]
    bones = list(un["real"]) + [("wingL1", "chest", None), ("wingL2", "wingL1", None), ("wingR1", "chest", None), ("wingR2", "wingR1", None)]
    # Pose dasar griffin memuntir badan, jadi kedua sayapnya tidak setangkup. Satu sayap saja yang dipakai:
    # diputar supaya merentang ke samping dan sedikit ke belakang, lalu dicerminkan untuk sisi lain.
    n0 = len(un["real"])
    Wu = np.concatenate([un["W"], np.zeros((len(un["W"]), 4))], 1)
    side = gr["W"][:, wi[2:]].sum(1)[gr["inv"]] > gr["W"][:, wi[:2]].sum(1)[gr["inv"]]
    F1 = WF[side[WF].all(1)]
    root, elbow = gr["pos"]["wingR1"], gr["pos"]["wingR2"]
    q = gr["P"][np.unique(F1)] - root
    ctr = q.mean(0)
    a = np.arctan2(ctr[2], -ctr[0]) - np.arctan2(-np.sin(np.radians(24)), np.cos(np.radians(24)))
    Ry = np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])
    if abs(np.degrees(np.arctan2((Ry @ ctr)[2], -(Ry @ ctr)[0])) + 24) > 1:
        Ry = Ry.T
    sh = un["pos"]["chest"] + np.array([0, 0.24, -0.20])
    pos = dict(un["pos"])
    parts = [("Body", un, un["F"][~horn], Wu, lambda p: p)]
    for sd, tag, k in ((-1, "R", 2), (1, "L", 0)):
        at = sh + np.array([sd * 0.13, 0, 0])
        mv = lambda p, sd=sd, at=at: ((np.atleast_2d(p) - root) @ Ry.T) * 0.95 * np.array([-sd, 1, 1]) + at
        r1 = dict(gr, P=mv(gr["P"]), F=gr["F"] if sd < 0 else gr["F"][:, ::-1])
        W1 = np.zeros((len(gr["W"]), n0 + 4))
        W1[:, n0 + k:n0 + k + 2] = gr["W"][:, wi[2:]] + 1e-9
        parts.append(("Wing", r1, F1 if sd < 0 else F1[:, ::-1], W1, lambda p: p))
        pos["wing%s1" % tag], pos["wing%s2" % tag] = at, mv(elbow)[0]
    save(out, "pegasus", parts, bones, pos)


if __name__ == "__main__":
    main()
