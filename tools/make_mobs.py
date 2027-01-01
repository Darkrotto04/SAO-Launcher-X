#!/usr/bin/env python3
"""Monster Floor 2-6 (karya sendiri): badan organik dari gabungan halus elips/kapsul (SDF + marching cubes),
warna di vertex, rangka dan bobot kulit dihitung dari jarak ke tulang. Animasinya dibuat di mob_rig.gd.

Pemakaian: make_mobs.py godot/monsters [nama ...]
Sumbu: +Z depan, +Y atas. Semua tulang tanpa rotasi istirahat, jadi rotasi pose = sumbu model.
Bahan: Skin (warna vertex), Horn (tanduk, cakar, gigi), Glow (menyala).
"""
import json
import os
import struct
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fast_simplification  # noqa: E402
import sculpt  # noqa: E402
from make_boar import cap, ell, mesh, noise, smin  # noqa: E402

V3 = np.array


def ax(P):
    """Bentuk simetris kiri-kanan."""
    return np.stack([np.abs(P[..., 0]), P[..., 1], P[..., 2]], -1)


def box(P, c, r, k=0.04):
    q = np.abs(P - np.array(c)) - (np.array(r) - k)
    return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - k


def union(*ds, k=0.08):
    d = ds[0]
    for e in ds[1:]:
        d = smin(d, e, k)
    return d


def tube(pts, rad, m=8):
    """Tabung sepanjang titik-titik (tanduk, duri, kaki serangga)."""
    pts = [np.array(p, float) for p in pts]
    n = len(pts)
    V, F = [], []
    u = None
    for i, p in enumerate(pts):
        d = pts[min(i + 1, n - 1)] - pts[max(i - 1, 0)]
        d = d / max(np.linalg.norm(d), 1e-9)
        if u is None:
            u = np.cross(d, [0, 0, 1.0]) if abs(d[2]) < 0.9 else np.cross(d, [1.0, 0, 0])
        u = u - d * (u @ d)
        u = u / np.linalg.norm(u)
        w = np.cross(d, u)
        for k in range(m):
            a = k / m * 2 * np.pi
            V.append(p + (u * np.cos(a) + w * np.sin(a)) * rad[i])
    for i in range(n - 1):
        for k in range(m):
            a, b = i * m + k, i * m + (k + 1) % m
            F += [[a, b, a + m], [b, b + m, a + m]]
    c0, c1 = len(V), len(V) + 1
    V += [pts[0], pts[-1]]
    for k in range(m):
        F += [[c0, (k + 1) % m, k], [c1, (n - 1) * m + k, (n - 1) * m + (k + 1) % m]]
    return V3(V), V3(F)


def normals(V, F):
    N = np.zeros_like(V)
    fn = np.cross(V[F[:, 1]] - V[F[:, 0]], V[F[:, 2]] - V[F[:, 0]])
    for k in range(3):
        np.add.at(N, F[:, k], fn)
    return N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)


def curve(a, b, c, n=9):
    t = np.linspace(0, 1, n)[:, None]
    a, b, c = V3(a, float), V3(b, float), V3(c, float)
    return (1 - t) ** 2 * a + 2 * t * (1 - t) * b + t ** 2 * c


def lerp(a, b, t):
    t = np.clip(t, 0, 1)[:, None]
    return a * (1 - t) + np.array(b) * t


def crystal(at, d, r, h, m=6):
    d = V3(d, float) / np.linalg.norm(d)
    at = V3(at, float)
    return tube([at - d * h * 0.15, at + d * h * 0.7, at + d * h], [r, r * 0.85, 0.004], m)


class Mob:
    def __init__(self, step=0.045):
        self.bones = []          # [nama, induk, posisi, ujung, jari]
        self.parts = []          # [V, F, N, C, mat, bone|None, sumber]; sumber = {fn, col, kind, flow}
        self.step = step
        self.kind = "skin"       # butiran kulit (sculpt.KIND); tiap skin()/tube() boleh memakai miliknya sendiri
        self.horn = "horn"
        self.flow = sculpt.back_flow
        self.tris = 9000
        self.size = 1024
        self.gamma = 1.0         # palet lama ditulis lebih terang; dipekatkan saat dipanggang
        self.fur = None          # panjang bulu 0..1 per titik (lapis bulu dekat kamera)

    def bone(self, name, parent, at, end=None, r=0.1):
        self.bones.append([name, parent, V3(at, float), V3(end if end is not None else at, float), r])

    def skin(self, fn, lo, hi, col, step=None, kind=None, share=1.0, bone=None):
        """share = porsi segitiga bagian ini terhadap bagian lain."""
        v, f, n = mesh(fn, lo, hi, (step or self.step) * 0.72)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fnv * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        self.parts.append([v, f, n, np.clip(col(v, n), 0, 1), 0, bone, {"fn": fn, "col": col, "kind": kind, "share": share}])

    def tube(self, pts, rad, c, mat=1, bone=None, m=8, both=False, kind=None):
        for s in ((1, -1) if both else (1,)):
            q = [V3(p, float) * V3([s, 1, 1]) for p in pts]
            v, f = tube(q, rad, m)
            if s < 0:
                f = f[:, ::-1] if (np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]) * (v[f].mean(1) - v.mean(0))).sum() < 0 else f
            n = normals(v, f)
            b = bone.replace("?", "L" if s > 0 else "R") if bone else None
            self.parts.append([v, f, n, np.tile(np.array(c, float), (len(v), 1)), mat, b, {"kind": kind or self.horn, "keep": True}])

    def crystal(self, at, d, r, h, c, bone=None, mat=2, both=False):
        for s in ((1, -1) if both else (1,)):
            v, f = crystal(V3(at, float) * V3([s, 1, 1]), V3(d, float) * V3([s, 1, 1]), r, h)
            # sisi datar: vertex dipisah
            v2 = v[f].reshape(-1, 3)
            f2 = np.arange(len(v2)).reshape(-1, 3)
            b = bone.replace("?", "L" if s > 0 else "R") if bone else None
            shade = np.repeat(np.random.default_rng(3).uniform(0.7, 1.15, len(f)), 3)[:, None]
            self.parts.append([v2, f2, normals(v2, f2), np.tile(np.array(c, float), (len(v2), 1)) * shade, mat, b, {"kind": "plain", "keep": True}])

    def sheet(self, V, F, c, bone, kind=None):
        """Lembar tipis dua sisi (sayap)."""
        V, F = V3(V, float), V3(F)
        n = normals(V, F)
        c = np.array(c, float)
        C = np.tile(c, (len(V), 1)) if c.ndim == 1 else c
        self.parts.append([np.vstack([V, V]), np.vstack([F, F[:, ::-1] + len(V)]), np.vstack([n, -n]), np.vstack([C, C]), 0, bone, {"kind": kind, "keep": True}])

    def weights(self, v, only=None):
        W = np.zeros((len(v), len(self.bones)))
        for i, (nm, _, a, b, r) in enumerate(self.bones):
            if only and nm not in only:
                continue
            ab = b - a
            L = ab @ ab
            t = np.clip(((v - a) @ ab) / L, 0, 1) if L > 1e-9 else np.zeros(len(v))
            d = np.linalg.norm(v - (a + t[:, None] * ab), axis=1)
            W[:, i] = 1.0 / (np.maximum(d - r * 0.6, 0) + 0.02) ** 4
        k = min(4, len(self.bones))
        J = np.argsort(-W, axis=1)[:, :k]
        w = np.take_along_axis(W, J, 1)
        w /= w.sum(1, keepdims=True)
        w[w < 0.04] = 0
        w /= w.sum(1, keepdims=True)
        if k < 4:
            J = np.pad(J, ((0, 0), (0, 4 - k)))
            w = np.pad(w, ((0, 0), (0, 4 - k)))
        J[w == 0] = 0
        return J.astype(np.uint8), w.astype(np.float32)

    def _thin(self):
        """Kurangi segitiga bagian SDF sampai anggaran, lalu tempelkan lagi ke permukaan aslinya."""
        fixed = sum(len(p[1]) for p in self.parts if p[6].get("keep"))
        soft = [p for p in self.parts if not p[6].get("keep") and p[4] < 2]
        tot = sum(len(p[1]) * p[6].get("share", 1.0) for p in soft)
        room = max(self.tris - fixed, 2500)
        for p in self.parts:
            if p[6].get("keep"):
                continue
            want = int(room * len(p[1]) * p[6].get("share", 1.0) / tot) if p[4] < 2 and tot > 0 else 1500
            if want < len(p[1]):
                v, f = fast_simplification.simplify(p[0].astype(np.float32), p[1].astype(np.int32), target_count=max(want, 120), agg=4)
                v, f = v.astype(float), f.astype(int)
                for _ in range(3):
                    g, m = sculpt.grad(p[6]["fn"], v, 0.004)
                    v = v - g * np.clip(p[6]["fn"](v) / np.maximum(m, 0.4), -0.015, 0.015)[:, None]
                g, _ = sculpt.grad(p[6]["fn"], v, 0.007)
                p[0], p[1], p[2], p[3] = v, f, g, np.clip(p[6]["col"](v, g), 0, 1)

    def save(self, out):
        import xatlas
        from PIL import Image
        for p in self.parts:
            if len(p) < 7:
                p.append({"kind": self.horn if p[4] == 1 else None, "keep": True})
        cf = CONF.get(os.path.basename(out)[:-4])
        if cf:
            self.kind, self.horn, self.flow, self.tris = cf[0], cf[1], cf[2], cf[3]
            self.gamma = 1.55
            self.fur = FURF.get(os.path.basename(out)[:-4])
            for p in self.parts:
                if p[6]["kind"] == "horn":
                    p[6]["kind"] = cf[1]
            for p, k in zip([p for p in self.parts if p[6].get("fn") and p[4] < 2], cf[4:]):
                p[6]["kind"] = k
        self._thin()
        names = [b[0] for b in self.bones]
        blob = bytearray()
        j = {"asset": {"version": "2.0", "generator": "make_mobs.py"}, "scene": 0, "scenes": [{"nodes": [0]}],
             "nodes": [{"name": "Mob", "children": []}], "meshes": [{"name": "Body", "primitives": []}], "accessors": [], "bufferViews": [], "skins": [],
             "materials": [{"name": "Skin", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.85}},
                           {"name": "Glow", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.2}}]}

        def acc(a, typ, ct, target=None):
            while len(blob) % 4:
                blob.append(0)
            bv = {"buffer": 0, "byteOffset": len(blob), "byteLength": a.nbytes}
            if target:
                bv["target"] = target
            j["bufferViews"].append(bv)
            blob.extend(a.tobytes())
            d = {"bufferView": len(j["bufferViews"]) - 1, "componentType": ct, "count": a.shape[0], "type": typ}
            if typ == "VEC3":
                d["min"], d["max"] = a.min(0).tolist(), a.max(0).tolist()
            j["accessors"].append(d)
            return len(j["accessors"]) - 1

        tri = 0
        for mi, mats in enumerate(((0, 1), (2,))):
            ps = [p for p in self.parts if p[4] in mats]
            if not ps:
                continue
            off = 0
            Vs, Fs, Ns, Cs, Js, Ws, Pt = [], [], [], [], [], [], []
            for i, (v, f, n, c, _, b, src) in enumerate(ps):
                if b is None or isinstance(b, (list, tuple)):
                    J, w = self.weights(v, b)
                else:
                    J = np.zeros((len(v), 4), np.uint8)
                    J[:, 0] = names.index(b)
                    w = np.zeros((len(v), 4), np.float32)
                    w[:, 0] = 1
                Vs.append(v); Fs.append(f + off); Ns.append(n); Cs.append(c); Js.append(J); Ws.append(w)
                Pt.append(np.full(len(f), i))
                off += len(v)
            v, f, n, c, J, w, pt = np.vstack(Vs), np.vstack(Fs), np.vstack(Ns), np.vstack(Cs), np.vstack(Js), np.vstack(Ws), np.concatenate(Pt)
            tri += len(f)
            at = {}
            if mi == 0:
                atlas = xatlas.Atlas()
                atlas.add_mesh(v.astype(np.float32), f.astype(np.uint32), n.astype(np.float32))
                co, po = xatlas.ChartOptions(), xatlas.PackOptions()
                co.max_iterations = 2
                co.normal_deviation_weight = 1.4
                po.padding, po.resolution, po.bilinear = 3, self.size, True
                atlas.generate(co, po)
                vm, f, uv = atlas[0]
                v, n, c, J, w = v[vm], n[vm], c[vm], J[vm], w[vm]
                srcs = []
                for p in ps:
                    s = p[6]
                    srcs.append({"fn": s.get("fn"), "col": s.get("col"), "kind": s.get("kind") or self.kind, "flow": self.flow, "cols": c})
                a, m = sculpt.bake(v, n, uv, f, pt, srcs, self.size, self.gamma)
                base = out[:-4]
                Image.fromarray(a).save(base + "_a.webp", quality=88, method=6)
                Image.fromarray(m).save(base + "_n.webp", quality=90, method=6)
                at["TANGENT"] = acc(sculpt.tangents(v, n, uv, f).astype(np.float32), "VEC4", 5126, 34962)
                if self.fur:
                    fc = np.ones((len(v), 4), np.float32)
                    sdf = np.zeros(len(v))
                    sdf[np.unique(f[np.isin(pt, [i for i, p in enumerate(ps) if p[6].get("fn") and not p[6].get("kind")])])] = 1
                    fc[:, 3] = np.clip(self.fur(v) * sdf, 0, 1)
                    at["COLOR_0"] = acc(fc, "VEC4", 5126, 34962)
            else:
                uv = np.zeros((len(v), 2))
                at["COLOR_0"] = acc(c.astype(np.float32), "VEC3", 5126, 34962)
            v, n, uv, f = v.astype(np.float32), n.astype(np.float32), uv.astype(np.float32), f.astype(np.uint32)
            at.update({"POSITION": acc(v, "VEC3", 5126, 34962), "NORMAL": acc(n, "VEC3", 5126, 34962), "TEXCOORD_0": acc(uv, "VEC2", 5126, 34962),
                       "JOINTS_0": acc(J, "VEC4", 5121, 34962), "WEIGHTS_0": acc(w, "VEC4", 5126, 34962)})
            j["meshes"][0]["primitives"].append({"material": mi, "indices": acc(f.reshape(-1, 1), "SCALAR", 5125, 34963), "attributes": at})
        base = 2
        j["nodes"].append({"name": "Body", "mesh": 0, "skin": 0})
        ibm = []
        for i, (nm, par, at, _, _) in enumerate(self.bones):
            pa = self.bones[names.index(par)][2] if par else np.zeros(3)
            j["nodes"].append({"name": nm, "translation": [float(x) for x in at - pa]})
            m = np.eye(4, dtype=np.float32)
            m[:3, 3] = -at
            ibm.append(m.T.reshape(-1))
            if par:
                j["nodes"][base + names.index(par)].setdefault("children", []).append(base + i)
        j["nodes"][0]["children"] = [1] + [base + i for i, b in enumerate(self.bones) if not b[1]]
        j["skins"].append({"joints": [base + i for i in range(len(names))], "inverseBindMatrices": acc(np.array(ibm, np.float32), "MAT4", 5126), "skeleton": base})
        while len(blob) % 4:
            blob.append(0)
        j["buffers"] = [{"byteLength": len(blob)}]
        js = json.dumps(j, separators=(",", ":")).encode()
        js += b" " * (-len(js) % 4)
        with open(out, "wb") as fh:
            fh.write(struct.pack("<III", 0x46546C67, 2, 28 + len(js) + len(blob)) + struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(blob), 0x004E4942) + blob)
        print("%-10s %6d segitiga %4d KB %d tulang" % (os.path.basename(out)[:-4], tri, os.path.getsize(out) // 1024, len(names)))


def spots(v, f, seed, lo=0.1, hi=0.5):
    return np.clip((noise(v, f, seed) - lo) / (hi - lo), 0, 1)


def eyes(m, at, r, c, bone):
    """Mata menyala kiri-kanan."""
    for s in (1, -1):
        a = V3(at, float) * V3([s, 1, 1])
        v, f, n = mesh(lambda P: np.linalg.norm(P - a, axis=-1) - r, a - r * 1.5, a + r * 1.5, r * 0.55)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fnv * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        m.parts.append([v, f, n, np.tile(np.array(c, float), (len(v), 1)), 2, bone, {"kind": "plain", "keep": True}])


# ---------------------------------------------------------------- Floor 2

def quad_legs(m, front, back, hip, knee, foot, r):
    """Tulang empat kaki dua ruas: front/back = (x, z)."""
    for tag, (x, z), k in (("F", front, 1), ("B", back, -1)):
        for s, sd in ((1, "L"), (-1, "R")):
            m.bone("Leg" + tag + sd, "Root", (s * x, hip, z), (s * x, knee, z - 0.05 * k), r)
            m.bone("Shin" + tag + sd, "Leg" + tag + sd, (s * x, knee, z - 0.05 * k), (s * x, foot, z + 0.03), r * 0.7)


def bull():
    m = Mob(0.056)
    m.bone("Root", None, (0, 1.05, -0.3), (0, 1.05, -0.7), 0.45)
    m.bone("Chest", "Root", (0, 1.15, 0.15), (0, 1.25, 0.55), 0.5)
    m.bone("Head", "Chest", (0, 1.38, 0.86), (0, 1.12, 1.45), 0.24)
    m.bone("Tail", "Root", (0, 1.22, -1.06), (0, 0.55, -1.22), 0.05)
    quad_legs(m, (0.33, 0.50), (0.30, -0.78), 0.80, 0.42, 0.05, 0.16)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.22, 0.38), (0.52, 0.56, 0.60)), ell(Q, (0, 1.04, -0.35), (0.48, 0.48, 0.80)), k=0.28)
        d = smin(d, ell(Q, (0, 1.60, 0.40), (0.24, 0.24, 0.42)), 0.22)
        d = smin(d, ell(Q, (0, 1.32, 0.88), (0.30, 0.36, 0.34)), 0.2)
        d = smin(d, ell(Q, (0.28, 1.0, -0.80), (0.24, 0.40, 0.34)), 0.16)
        d = smin(d, ell(Q, (0.34, 0.95, 0.50), (0.22, 0.38, 0.28)), 0.14)
        for z, k in ((0.50, 1), (-0.78, -1)):
            x = 0.33 if k > 0 else 0.30
            leg = smin(cap(Q, (x, 0.80, z), (x, 0.42, z - 0.05 * k), 0.17, 0.095), cap(Q, (x, 0.42, z - 0.05 * k), (x, 0.10, z + 0.02), 0.09, 0.07), 0.06)
            leg = smin(leg, cap(Q, (x, 0.12, z + 0.02), (x, 0.05, z + 0.07), 0.085, 0.105), 0.03)
            d = smin(d, leg, 0.08)
        h = union(ell(Q, (0, 1.36, 1.10), (0.24, 0.26, 0.28)), cap(Q, (0, 1.28, 1.20), (0, 1.02, 1.50), 0.19, 0.125), ell(Q, (0, 1.00, 1.54), (0.145, 0.115, 0.09)), k=0.1)
        h = smin(h, cap(Q, (0.18, 1.46, 1.06), (0.42, 1.40, 0.98), 0.07, 0.04), 0.05)
        h = smin(h, ell(Q, (0.15, 1.44, 1.28), (0.08, 0.05, 0.09)), 0.04)
        d = smin(d, h, 0.12)
        d = smin(d, cap(P, (0, 1.22, -1.08), (0.03, 0.62, -1.24), 0.035, 0.02), 0.04)
        d = smin(d, ell(P, (0.03, 0.52, -1.25), (0.06, 0.13, 0.06)), 0.03)
        shag = np.clip((P[..., 1] - 1.1) * 2, 0, 1) * np.clip((P[..., 2] + 0.1) * 2, 0, 1) * np.clip((1.05 - P[..., 2]) * 5, 0, 1)
        return d + 0.022 * shag * np.sin(P[..., 0] * 32 + noise(P, 6, 2) * 3) * np.sin(P[..., 1] * 13 + P[..., 2] * 9) + 0.010 * noise(P, 9, 3)

    def col(v, n):
        c = lerp(np.tile([0.12, 0.075, 0.05], (len(v), 1)), [0.26, 0.16, 0.095], 0.5 + 0.5 * noise(v, 7, 4))
        mane = np.clip((v[:, 1] - 1.22) * 3, 0, 1) * np.clip((v[:, 2] + 0.05) * 3, 0, 1) * np.clip((1.12 - v[:, 2]) * 6, 0, 1)
        c = lerp(c, [0.62, 0.45, 0.16], mane * (0.75 + 0.25 * noise(v, 20, 6)))
        c = lerp(c, [0.05, 0.04, 0.045], np.clip((0.13 - v[:, 1]) * 30, 0, 1))
        return lerp(c, [0.20, 0.13, 0.12], np.clip((v[:, 2] - 1.46) * 14, 0, 1))
    m.skin(body, (-0.75, -0.06, -1.42), (0.75, 1.98, 1.75), col)
    m.tube(curve((0.17, 1.52, 1.04), (0.62, 1.48, 1.02), (0.60, 1.88, 1.40)), np.linspace(0.085, 0.006, 9), (0.86, 0.78, 0.58), 1, "Head", both=True)
    m.tube(curve((0.575, 1.72, 1.24), (0.61, 1.82, 1.32), (0.60, 1.89, 1.41), 4), [0.05, 0.04, 0.025, 0.004], (1.0, 0.85, 0.25), 2, "Head", both=True)
    eyes(m, (0.165, 1.38, 1.30), 0.032, (1.0, 0.75, 0.15), "Head")
    return m


def toad():
    m = Mob(0.046)
    m.bone("Root", None, (0, 0.55, -0.1), (0, 0.55, -0.45), 0.42)
    m.bone("Head", "Root", (0, 0.68, 0.30), (0, 0.72, 0.62), 0.38)
    m.bone("LegFL", "Root", (0.42, 0.45, 0.32), (0.56, 0.06, 0.52), 0.10)
    m.bone("LegFR", "Root", (-0.42, 0.45, 0.32), (-0.56, 0.06, 0.52), 0.10)
    m.bone("LegBL", "Root", (0.42, 0.42, -0.42), (0.74, 0.25, -0.10), 0.15)
    m.bone("LegBR", "Root", (-0.42, 0.42, -0.42), (-0.74, 0.25, -0.10), 0.15)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.55, -0.12), (0.58, 0.44, 0.66)), ell(Q, (0, 0.66, 0.40), (0.52, 0.34, 0.40)), k=0.2)
        d = smin(d, ell(Q, (0, 0.42, 0.44), (0.40, 0.26, 0.34)), 0.14)               # kantong suara
        d = smin(d, ell(Q, (0.27, 0.98, 0.42), (0.15, 0.15, 0.15)), 0.08)             # kelopak mata
        mouth = np.abs(P[..., 1] - 0.60 - 0.06 * np.cos(P[..., 0] * 5)) - 0.012
        d = np.where((P[..., 2] > 0.55), np.maximum(d, -np.maximum(mouth, np.abs(Q[..., 0]) - 0.42)), d)
        d = smin(d, union(cap(Q, (0.42, 0.42, 0.30), (0.60, 0.22, 0.34), 0.13, 0.09), cap(Q, (0.60, 0.22, 0.34), (0.56, 0.05, 0.52), 0.085, 0.06), k=0.05), 0.08)
        d = smin(d, union(ell(Q, (0.56, 0.38, -0.36), (0.22, 0.24, 0.36), 0.2), cap(Q, (0.66, 0.20, -0.58), (0.72, 0.08, 0.02), 0.11, 0.07), k=0.08), 0.08)
        for a in (-0.35, 0, 0.35):
            d = smin(d, cap(Q, (0.56, 0.05, 0.52), (0.56 + 0.16 * np.sin(a), 0.035, 0.52 + 0.17 * np.cos(a)), 0.045, 0.035), 0.03)
            d = smin(d, cap(Q, (0.72, 0.06, 0.02), (0.72 + 0.22 * np.sin(a + 0.2), 0.035, 0.02 + 0.22 * np.cos(a + 0.2)), 0.05, 0.035), 0.03)
        wart = np.maximum(noise(P, 13, 5) - 0.12, 0) * np.clip((P[..., 1] - 0.45) * 4, 0, 1)
        return d - 0.13 * wart

    def col(v, n):
        c = lerp(np.tile([0.10, 0.17, 0.06], (len(v), 1)), [0.24, 0.32, 0.10], 0.5 + 0.5 * noise(v, 5, 4))
        c = lerp(c, [0.42, 0.22, 0.30], np.clip((noise(v, 13, 5) - 0.16) * 7, 0, 1) * np.clip((v[:, 1] - 0.45) * 4, 0, 1))
        belly = np.clip((0.52 - v[:, 1]) * 5, 0, 1) * np.clip((v[:, 2] + 0.1) * 3, 0, 1) * np.clip(1.2 - np.abs(v[:, 0]) * 2.6, 0, 1)
        c = lerp(c, [0.74, 0.66, 0.34], belly)
        return lerp(c, [0.25, 0.04, 0.05], ((np.abs(v[:, 1] - 0.60 - 0.06 * np.cos(v[:, 0] * 5)) < 0.018) & (v[:, 2] > 0.55)).astype(float))
    m.skin(body, (-1.02, -0.05, -0.90), (1.02, 1.25, 0.95), col)
    eyes(m, (0.31, 1.02, 0.52), 0.085, (1.0, 0.72, 0.12), "Head")
    m.tube([(0.335, 0.97, 0.605), (0.34, 1.07, 0.60)], [0.018, 0.018], (0.02, 0.01, 0.02), 1, "Head", both=True)
    return m


def lizard():
    m = Mob(0.05)
    m.bone("Root", None, (0, 0.52, -0.1), (0, 0.52, -0.45), 0.30)
    m.bone("Chest", "Root", (0, 0.54, 0.15), (0, 0.56, 0.5), 0.3)
    m.bone("Head", "Chest", (0, 0.62, 0.68), (0, 0.60, 1.25), 0.18)
    m.bone("Tail1", "Root", (0, 0.52, -0.62), (0, 0.44, -1.05), 0.18)
    m.bone("Tail2", "Tail1", (0, 0.44, -1.05), (0, 0.34, -1.5), 0.12)
    m.bone("Tail3", "Tail2", (0, 0.34, -1.5), (0, 0.24, -2.0), 0.07)
    for tag, z in (("F", 0.42), ("B", -0.45)):
        for s, sd in ((1, "L"), (-1, "R")):
            m.bone("Leg" + tag + sd, "Chest" if tag == "F" else "Root", (s * 0.26, 0.48, z), (s * 0.60, 0.34, z), 0.11)
            m.bone("Shin" + tag + sd, "Leg" + tag + sd, (s * 0.60, 0.34, z), (s * 0.64, 0.05, z + 0.12), 0.08)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.54, 0.22), (0.34, 0.27, 0.56)), ell(Q, (0, 0.52, -0.36), (0.36, 0.28, 0.50)), k=0.2)
        d = smin(d, cap(Q, (0, 0.52, -0.7), (0, 0.42, -1.15), 0.21, 0.14), 0.12)
        d = smin(d, cap(Q, (0, 0.42, -1.15), (0, 0.22, -2.0), 0.14, 0.03), 0.08)
        h = union(ell(Q, (0, 0.66, 0.92), (0.22, 0.18, 0.26)), cap(Q, (0, 0.64, 1.05), (0, 0.58, 1.38), 0.15, 0.09), ell(Q, (0.12, 0.76, 1.0), (0.07, 0.06, 0.12)), k=0.07)
        d = smin(d, smin(h, cap(Q, (0, 0.58, 0.55), (0, 0.64, 0.86), 0.21, 0.17), 0.08), 0.1)
        for z in (0.42, -0.45):
            leg = union(cap(Q, (0.24, 0.48, z), (0.60, 0.36, z), 0.14, 0.10), cap(Q, (0.60, 0.36, z), (0.64, 0.07, z + 0.10), 0.10, 0.075), k=0.06)
            for a in (-0.45, 0, 0.45):
                leg = smin(leg, cap(Q, (0.64, 0.05, z + 0.10), (0.64 + 0.16 * np.sin(a), 0.035, z + 0.10 + 0.17 * np.cos(a)), 0.045, 0.028), 0.03)
            d = smin(d, leg, 0.08)
        # sisik batu: pelat bersudut di punggung
        r = np.clip((P[..., 1] - 0.50) * 6, 0, 1)
        cell = np.maximum(np.abs(np.sin(P[..., 2] * 11 + noise(P, 3, 1))), np.abs(np.sin(P[..., 0] * 13 + P[..., 2] * 4)))
        d = d - 0.028 * r * np.clip(cell - 0.55, 0, 1) * 2
        return d + 0.008 * noise(P, 15, 7)

    def col(v, n):
        c = lerp(np.tile([0.34, 0.15, 0.09], (len(v), 1)), [0.52, 0.28, 0.16], 0.5 + 0.5 * noise(v, 6, 4))
        cell = np.maximum(np.abs(np.sin(v[:, 2] * 11 + noise(v, 3, 1))), np.abs(np.sin(v[:, 0] * 13 + v[:, 2] * 4)))
        c = lerp(c, [0.42, 0.38, 0.36], np.clip((v[:, 1] - 0.55) * 6, 0, 1) * np.clip((cell - 0.6) * 4, 0, 1))
        return lerp(c, [0.72, 0.56, 0.38], np.clip((0.42 - v[:, 1]) * 5, 0, 1) * np.clip(1.3 - np.abs(v[:, 0]) * 4, 0, 1))
    m.skin(body, (-0.95, -0.05, -2.1), (0.95, 1.05, 1.55), col)
    for i in range(9):
        z = 0.62 - i * 0.24
        y = 0.80 - max(0, i - 4) * 0.075
        s = 1 - abs(i - 3) * 0.09
        m.tube([(0, y - 0.08, z), (0, y + 0.10 * s, z - 0.03), (0, y + 0.24 * s, z - 0.10)], [0.075 * s, 0.05 * s, 0.004], (0.50, 0.46, 0.44), 1, "Chest" if i < 3 else ("Root" if i < 5 else ("Tail1" if i < 7 else "Tail2")), 5)
    m.tube(curve((0.13, 0.80, 0.86), (0.20, 0.90, 0.72), (0.22, 0.98, 0.50), 5), np.linspace(0.05, 0.004, 5), (0.80, 0.72, 0.60), 1, "Head", both=True)
    eyes(m, (0.165, 0.735, 1.08), 0.03, (1.0, 0.55, 0.05), "Head")
    return m


def bug_leg(m, name, root, knee, foot, r, c, both=True, parent="Root"):
    for s, sd in ((1, "L"), (-1, "R")):
        k = V3([s, 1, 1])
        a, b, e = V3(root, float) * k, V3(knee, float) * k, V3(foot, float) * k
        m.bone(name + sd, parent, a, a, 0.01)
        mid = (a + b) / 2 + V3([0, 0.05, 0])
        m.tube([a, mid, b, (b + e) / 2 + V3([s * 0.05, 0.04, 0]), e], [r, r * 1.05, r * 0.85, r * 0.6, 0.012], c, 1, name + sd, 7)
        m.tube([b - V3([0, 0.03, 0]), b + V3([0, 0.02, 0])], [r * 1.15, r * 1.1], [x * 0.6 for x in c], 1, name + sd, 7)


def scorpion():
    m = Mob(0.046)
    red, dark = (0.42, 0.07, 0.04), (0.14, 0.03, 0.03)
    m.bone("Root", None, (0, 0.42, 0), (0, 0.42, -0.4), 0.3)
    m.bone("Head", "Root", (0, 0.42, 0.35), (0, 0.42, 0.55), 0.2)
    tail = [(0, 0.50, -0.72), (0, 0.72, -1.08), (0, 1.12, -1.20), (0, 1.48, -1.02), (0, 1.66, -0.66)]
    for i in range(4):
        m.bone("Tail%d" % (i + 1), "Root" if i == 0 else "Tail%d" % i, tail[i], tail[i + 1], 0.13)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.28, 0.42, 0.42), (s * 0.66, 0.50, 0.70), 0.09)
        m.bone("Claw" + sd, "Arm" + sd, (s * 0.66, 0.50, 0.70), (s * 0.56, 0.46, 1.20), 0.15)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.42, 0.25), (0.40, 0.19, 0.42)), ell(Q, (0, 0.44, -0.30), (0.38, 0.22, 0.50)), k=0.1)
        seg = np.abs(np.sin((P[..., 2] + 0.05) * 13))
        d = d + 0.02 * np.where(P[..., 2] < 0.15, np.clip(0.35 - seg, 0, 1) * 2, 0)
        for i in range(4):
            c = (V3(tail[i]) * 0.5 + V3(tail[i + 1]) * 0.5)
            d = smin(d, cap(Q, V3(tail[i]) * 0.8 + c * 0.2, V3(tail[i + 1]) * 0.8 + c * 0.2, 0.15 - i * 0.012, 0.13 - i * 0.012), 0.025)
        d = smin(d, ell(Q, (0, 1.68, -0.56), (0.14, 0.15, 0.18)), 0.04)
        arm = union(cap(Q, (0.26, 0.42, 0.40), (0.64, 0.52, 0.62), 0.08, 0.085), cap(Q, (0.64, 0.52, 0.62), (0.62, 0.50, 0.82), 0.08, 0.10), k=0.03)
        claw = union(ell(Q, (0.60, 0.48, 0.98), (0.17, 0.13, 0.24)), cap(Q, (0.70, 0.48, 1.10), (0.60, 0.47, 1.44), 0.085, 0.02), cap(Q, (0.50, 0.48, 1.12), (0.52, 0.47, 1.40), 0.065, 0.018), k=0.04)
        return union(d, arm, claw, k=0.04) + 0.006 * noise(P, 14, 3)

    def col(v, n):
        c = lerp(np.tile(red, (len(v), 1)), [0.62, 0.16, 0.06], 0.5 + 0.5 * noise(v, 5, 2))
        c = lerp(c, dark, np.clip(0.4 - np.abs(np.sin((v[:, 2] + 0.05) * 13)), 0, 1) * 2 * (v[:, 2] < 0.15) * (v[:, 1] < 0.7))
        c = lerp(c, [0.72, 0.38, 0.16], np.clip((0.36 - v[:, 1]) * 8, 0, 1))
        return lerp(c, dark, np.clip((v[:, 2] - 1.22) * 6, 0, 1))
    m.skin(body, (-0.95, 0.12, -1.45), (0.95, 1.95, 1.55), col)
    m.tube(curve((0, 1.72, -0.45), (0, 1.78, -0.20), (0, 1.52, -0.10), 7), np.linspace(0.075, 0.004, 7), (1.0, 0.45, 0.1), 2, "Tail4")
    for i, z in enumerate((0.34, 0.12, -0.12, -0.36)):
        dz = (0.34, 0.10, -0.16, -0.42)[i]
        bug_leg(m, "Bug%d" % i, (0.30, 0.42, z), (0.76, 0.66, z + dz * 0.6), (1.10, 0.02, z + dz), 0.05, (0.34, 0.07, 0.04))
    for x, z, r in ((0.09, 0.60, 0.035), (0.20, 0.52, 0.026)):
        eyes(m, (x, 0.56, z), r, (1.0, 0.8, 0.2), "Head")
    return m


def spider():
    m = Mob(0.05)
    m.bone("Root", None, (0, 0.62, 0.1), (0, 0.62, 0.3), 0.3)
    m.bone("Head", "Root", (0, 0.60, 0.42), (0, 0.56, 0.62), 0.16)
    m.bone("Tail1", "Root", (0, 0.66, -0.12), (0, 0.86, -0.75), 0.45)

    def body(P):
        Q = ax(P)
        d = ell(Q, (0, 0.62, 0.22), (0.32, 0.24, 0.38))
        d = smin(d, ell(Q, (0, 0.60, 0.54), (0.22, 0.19, 0.20)), 0.08)
        d = smin(d, ell(Q, (0, 0.86, -0.70), (0.52, 0.50, 0.66), -0.2), 0.07)
        d = smin(d, cap(Q, (0.09, 0.52, 0.66), (0.08, 0.36, 0.74), 0.075, 0.05), 0.04)
        hair = np.sin(P[..., 0] * 40 + noise(P, 5, 1) * 3) * np.sin(P[..., 1] * 34 + P[..., 2] * 22)
        return d + 0.010 * hair + 0.012 * noise(P, 8, 2)

    def col(v, n):
        c = lerp(np.tile([0.06, 0.05, 0.075], (len(v), 1)), [0.17, 0.14, 0.18], 0.5 + 0.5 * noise(v, 8, 4))
        # pola jam pasir di punggung perut
        a = np.abs(v[:, 0]) - 0.06 - 0.16 * np.abs(np.sin((v[:, 2] + 0.70) * 5.0))
        c = lerp(c, [0.70, 0.10, 0.12], (np.clip(-a * 24, 0, 1)) * (v[:, 1] > 1.02) * (v[:, 2] < -0.2))
        ring = np.clip((np.sin(v[:, 2] * 18) - 0.6) * 3, 0, 1) * (v[:, 2] < -0.3) * (np.abs(v[:, 0]) > 0.3)
        return lerp(c, [0.42, 0.38, 0.46], ring * 0.8)
    m.skin(body, (-0.7, 0.22, -1.5), (0.7, 1.52, 0.95), col)
    m.tube(curve((0.08, 0.38, 0.73), (0.09, 0.26, 0.80), (0.05, 0.16, 0.74), 5), np.linspace(0.04, 0.004, 5), (0.85, 0.80, 0.70), 1, "Head", both=True)
    for i, (z, dz) in enumerate(((0.42, 0.70), (0.26, 0.26), (0.10, -0.28), (-0.04, -0.75))):
        bug_leg(m, "Bug%d" % i, (0.24, 0.62, z), (0.86, 1.28 - 0.08 * (i % 2), z + dz * 0.55), (1.42, 0.02, z + dz), 0.058, (0.11, 0.09, 0.12))
    for x, y, r in ((0.05, 0.70, 0.036), (0.13, 0.71, 0.026), (0.07, 0.62, 0.022), (0.16, 0.63, 0.018)):
        eyes(m, (x, y, 0.71 - x * 0.45), r, (1.0, 0.15, 0.1), "Head")
    return m


def hand(Q, w, d, r, side=(1, 0, 0), curl=0.5):
    """Tangan berjari setengah menggenggam di pergelangan w, arah jari d."""
    w, d, sd = V3(w, float), V3(d, float), V3(side, float)
    d = d / np.linalg.norm(d)
    nrm = np.cross(sd, d)
    h = ell(Q, w + d * r * 0.55, (r * 0.92, r * 0.80, r * 0.72))
    for i in range(4):
        b = w + d * r * (1.05 - 0.10 * abs(i - 1.3)) + sd * (i - 1.5) * r * 0.46
        m = b + d * r * 0.62 + nrm * r * 0.25 * curl
        e = m + d * r * 0.28 * (1 - curl) + nrm * r * 0.62 * curl
        h = smin(h, union(cap(Q, b, m, r * 0.27, r * 0.24), cap(Q, m, e, r * 0.24, r * 0.18), k=r * 0.10), r * 0.14)
    t = w + d * r * 0.35 + nrm * r * 0.55 - sd * r * 0.45
    return smin(h, union(cap(Q, w + d * r * 0.2 - sd * r * 0.4, t, r * 0.34, r * 0.28), cap(Q, t, t + d * r * 0.55 + sd * r * 0.20, r * 0.27, r * 0.18), k=r * 0.1), r * 0.16)


def biped_bones(m, hip, neck, sh, elbow, wrist, lx, knee, ank, head_end, torso=0.3, arm=0.13, leg=0.15):
    m.bone("Root", None, (0, hip, 0), (0, hip + 0.05, 0), torso * 0.9)
    m.bone("Chest", "Root", (0, hip + (neck[1] - hip) * 0.42, 0), (0, neck[1] - 0.1, neck[2] * 0.5), torso)
    m.bone("Head", "Chest", neck, head_end, 0.18)
    for s, sd in ((1, "L"), (-1, "R")):
        k = V3([s, 1, 1])
        m.bone("Arm" + sd, "Chest", V3(sh, float) * k, V3(elbow, float) * k, arm)
        m.bone("Fore" + sd, "Arm" + sd, V3(elbow, float) * k, V3(wrist, float) * k, arm)
        m.bone("Leg" + sd, "Root", (s * lx, hip - 0.05, 0), V3(knee, float) * k, leg)
        m.bone("Shin" + sd, "Leg" + sd, V3(knee, float) * k, V3(ank, float) * k, leg * 0.8)


def taurus():
    """Prajurit taurus: badan berotot, kepala banteng, sabuk & cawat, kaki berkuku. Tinggi 2.2 m."""
    m = Mob(0.05)
    sh, el, wr = (0.46, 1.62, 0.0), (0.66, 1.24, -0.04), (0.70, 0.88, 0.14)
    kn, an = (0.24, 0.56, 0.12), (0.25, 0.10, 0.0)
    biped_bones(m, 1.02, (0, 1.76, 0.10), sh, el, wr, 0.20, kn, an, (0, 1.80, 0.50), 0.32, 0.12, 0.16)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.46, 0.02), (0.44, 0.34, 0.27)), ell(Q, (0, 1.14, 0.02), (0.29, 0.27, 0.22)), k=0.14)
        d = smin(d, ell(Q, (0.18, 1.50, 0.20), (0.20, 0.15, 0.12)), 0.05)                 # dada
        d = smin(d, ell(Q, (0, 1.72, -0.06), (0.32, 0.22, 0.24)), 0.12)                   # punuk
        d = smin(d, ell(Q, (0.47, 1.62, 0.0), (0.19, 0.18, 0.19)), 0.07)                  # bahu
        d = smin(d, union(cap(Q, sh, el, 0.15, 0.115), cap(Q, el, wr, 0.13, 0.08), ell(Q, (0.71, 0.80, 0.17), (0.085, 0.11, 0.10)), k=0.05), 0.05)
        d = smin(d, union(cap(Q, (0.18, 0.98, 0), kn, 0.20, 0.125), cap(Q, kn, (0.25, 0.30, -0.08), 0.12, 0.085), cap(Q, (0.25, 0.30, -0.08), an, 0.08, 0.075), cap(Q, (0.25, 0.10, 0.02), (0.25, 0.05, 0.09), 0.10, 0.115), k=0.05), 0.07)
        belly = np.abs(np.sin(P[..., 1] * 17)) * np.clip(1 - np.abs(P[..., 1] - 1.18) * 5, 0, 1) * np.clip(P[..., 2] * 6, 0, 1) * np.clip(1 - Q[..., 0] * 6, 0, 1)
        d = d - 0.018 * belly
        h = union(ell(Q, (0, 1.90, 0.24), (0.20, 0.20, 0.22)), cap(Q, (0, 1.84, 0.34), (0, 1.70, 0.58), 0.15, 0.10), ell(Q, (0, 1.69, 0.61), (0.115, 0.085, 0.07)), k=0.08)
        h = smin(h, cap(Q, (0.17, 1.95, 0.18), (0.36, 1.90, 0.12), 0.055, 0.03), 0.04)
        d = smin(d, h, 0.09)
        d = smin(d, cap(P, (0, 1.05, -0.2), (0.05, 0.55, -0.34), 0.03, 0.02), 0.04)
        mane = np.clip((P[..., 1] - 1.55) * 4, 0, 1) * np.clip((0.12 - P[..., 2]) * 6, 0, 1)
        return d + 0.02 * mane * np.sin(P[..., 0] * 36 + noise(P, 5, 1) * 3) + 0.007 * noise(P, 12, 3)

    def cloth(P):
        Q = ax(P)
        belt = np.maximum(ell(Q, (0, 1.05, 0.02), (0.345, 0.30, 0.285)), np.abs(P[..., 1] - 1.03) - 0.055)
        flap = box(P, (0, 0.80, 0.27), (0.14, 0.24, 0.025), 0.02)
        back = box(P, (0, 0.82, -0.25), (0.17, 0.22, 0.025), 0.02)
        return np.minimum(np.minimum(belt, flap), back)

    def col(v, n):
        c = lerp(np.tile([0.24, 0.12, 0.07], (len(v), 1)), [0.38, 0.21, 0.12], 0.5 + 0.5 * noise(v, 6, 4))
        c = lerp(c, [0.10, 0.055, 0.04], np.clip((v[:, 1] - 1.62) * 5, 0, 1) * np.clip((0.14 - v[:, 2]) * 7, 0, 1))
        c = lerp(c, [0.13, 0.075, 0.05], np.clip((0.55 - v[:, 1]) * 3, 0, 1))
        c = lerp(c, [0.04, 0.03, 0.03], np.clip((0.13 - v[:, 1]) * 30, 0, 1))
        return lerp(c, [0.30, 0.17, 0.15], np.clip((v[:, 2] - 0.54) * 12, 0, 1) * (v[:, 1] > 1.5))
    m.skin(body, (-0.95, -0.06, -0.55), (0.95, 2.2, 0.78), col)
    m.skin(cloth, (-0.45, 0.5, -0.4), (0.45, 1.15, 0.4), lambda v, n: lerp(np.tile([0.22, 0.05, 0.05], (len(v), 1)), [0.45, 0.32, 0.12], (np.abs(v[:, 1] - 1.03) < 0.07).astype(float)))
    m.tube(curve((0.14, 2.02, 0.20), (0.52, 2.02, 0.14), (0.44, 2.36, 0.40)), np.linspace(0.07, 0.005, 9), (0.86, 0.80, 0.66), 1, "Head", both=True)
    m.tube([(0.05 * np.cos(a), 1.625 + 0.05 * np.sin(a), 0.675) for a in np.linspace(0, 2 * np.pi, 11)], [0.012] * 11, (0.95, 0.7, 0.2), 1, "Head", 5)
    eyes(m, (0.145, 1.92, 0.40), 0.026, (1.0, 0.35, 0.08), "Head")
    return m


# ---------------------------------------------------------------- Floor 3

def nepenthes():
    """Tanaman kantong raksasa: kantong bertotol, bibir merah bergigi, tutup, sulur pencambuk, kaki akar."""
    m = Mob(0.05)
    m.bone("Root", None, (0, 0.35, 0), (0, 0.9, 0), 0.4)
    m.bone("Chest", "Root", (0, 0.95, 0), (0, 1.45, 0.05), 0.42)
    m.bone("Lid", "Chest", (0, 1.62, -0.36), (0, 2.02, 0.05), 0.12)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.38, 0.72, 0), (s * 0.95, 1.15, 0.12), 0.05)
        m.bone("Fore" + sd, "Arm" + sd, (s * 0.95, 1.15, 0.12), (s * 1.25, 0.62, 0.55), 0.05)
    for i in range(5):
        a = i / 5 * 2 * np.pi + 0.3
        m.bone("Bug%d" % i, "Root", (0.2 * np.sin(a), 0.25, 0.2 * np.cos(a)), (0.6 * np.sin(a), 0.04, 0.6 * np.cos(a)), 0.07)

    def body(P):
        r = np.linalg.norm(P[..., [0, 2]], axis=-1)
        d = union(ell(P, (0, 0.78, 0), (0.50, 0.52, 0.48)), ell(P, (0, 1.30, 0.03), (0.40, 0.46, 0.38)), k=0.2)
        lip = np.sqrt((np.linalg.norm((P - V3([0, 1.62, 0.06]))[..., [0, 2]] * V3([1, 1.05]), axis=-1) - 0.36) ** 2 + (P[..., 1] - 1.62 - 0.12 * P[..., 2]) ** 2) - 0.085
        d = smin(d, lip, 0.05)
        d = np.maximum(d, -ell(P, (0, 1.70, 0.06), (0.29, 0.62, 0.28)))
        rib = np.cos(np.arctan2(P[..., 0], P[..., 2]) * 8) * np.clip((1.45 - P[..., 1]) * 4, 0, 1)
        d = d - 0.02 * rib
        for i in range(5):
            a = i / 5 * 2 * np.pi + 0.3
            s, c = np.sin(a), np.cos(a)
            d = smin(d, union(cap(P, (0.18 * s, 0.32, 0.18 * c), (0.52 * s, 0.14, 0.52 * c), 0.13, 0.08), cap(P, (0.52 * s, 0.14, 0.52 * c), (0.86 * s, 0.03, 0.86 * c), 0.08, 0.02), k=0.05), 0.09)
        return d + 0.010 * noise(P, 9, 3) + 0 * r

    def lid(P):
        c = V3([0, 1.98, 0.02])
        d = np.abs(ell(P, c, (0.40, 0.16, 0.44), -0.35)) - 0.025
        d = np.maximum(d, -(P[..., 1] - 1.93 + 0.2 * P[..., 2]))
        return smin(d, cap(P, (0, 1.55, -0.40), (0, 1.94, -0.34), 0.055, 0.04), 0.06)

    def col(v, n):
        c = lerp(np.tile([0.14, 0.26, 0.07], (len(v), 1)), [0.36, 0.46, 0.13], np.clip(v[:, 1] - 0.4, 0, 1))
        c = lerp(c, [0.48, 0.07, 0.09], spots(v, 9, 6, 0.05, 0.3) * np.clip((v[:, 1] - 0.5) * 2, 0, 1))
        c = lerp(c, [0.62, 0.05, 0.10], np.clip((v[:, 1] - 1.50) * 9, 0, 1))
        inside = (v[:, 1] < 1.62) & (np.linalg.norm(v[:, [0, 2]] - V3([0, 0.06]), axis=1) < 0.30) & (v[:, 1] > 1.05)
        c = np.where(inside[:, None], np.array([0.22, 0.02, 0.05]), c)
        return lerp(c, [0.20, 0.13, 0.07], np.clip((0.32 - v[:, 1]) * 6, 0, 1))
    m.skin(body, (-0.98, -0.05, -0.98), (0.98, 1.85, 0.98), col)
    m.skin(lid, (-0.55, 1.4, -0.6), (0.55, 2.25, 0.6), lambda v, n: lerp(np.tile([0.24, 0.36, 0.10], (len(v), 1)), [0.60, 0.10, 0.12], spots(v, 8, 2, 0.0, 0.3)))
    for i in range(14):
        a = i / 14 * 2 * np.pi
        p = V3([0.36 * np.sin(a), 1.68 + 0.04 * np.cos(a), 0.06 + 0.34 * np.cos(a)])
        m.tube([p, p + V3([-0.05 * np.sin(a), 0.07, -0.05 * np.cos(a)]), p + V3([-0.14 * np.sin(a), 0.12, -0.14 * np.cos(a)])], [0.032, 0.022, 0.003], (0.90, 0.86, 0.66), 1, "Chest", 5)
    for s in (1, -1):
        pts = np.vstack([curve((s * 0.36, 0.72, 0), (s * 0.70, 1.35, 0.0), (s * 0.95, 1.15, 0.12), 7), curve((s * 0.95, 1.15, 0.12), (s * 1.18, 0.98, 0.25), (s * 1.25, 0.60, 0.55), 7)[1:]])
        v, f = tube(pts, np.linspace(0.075, 0.04, 13), 8)
        m.parts.append([v, f, normals(v, f), np.tile([0.17, 0.30, 0.08], (len(v), 1)), 0, None])
        m.tube(curve((s * 1.25, 0.62, 0.55), (s * 1.30, 0.45, 0.66), (s * 1.20, 0.36, 0.84), 5), [0.06, 0.10, 0.085, 0.045, 0.004], (0.62, 0.08, 0.14), 1, "Fore" + ("L" if s > 0 else "R"))
    return m


def wisp():
    """Roh hutan: badan tetes cahaya berekor, topeng kayu, tanduk ranting berdaun."""
    m = Mob(0.05)
    m.bone("Root", None, (0, 0.95, 0), (0, 1.1, 0), 0.25)
    m.bone("Head", "Root", (0, 1.28, 0.02), (0, 1.52, 0.05), 0.22)
    m.bone("Tail1", "Root", (0, 0.80, -0.05), (0, 0.45, -0.18), 0.16)
    m.bone("Tail2", "Tail1", (0, 0.45, -0.18), (0, 0.05, -0.42), 0.08)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.22, 1.08, 0), (s * 0.55, 0.80, 0.14), 0.05)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.0, 0), (0.27, 0.32, 0.24)), ell(Q, (0, 1.44, 0.03), (0.24, 0.25, 0.23)), k=0.1)
        d = smin(d, cap(P, (0, 0.85, -0.03), (0, 0.42, -0.20), 0.21, 0.11), 0.1)
        d = smin(d, cap(P, (0, 0.42, -0.20), (0, 0.02, -0.45), 0.11, 0.015), 0.06)
        d = smin(d, union(cap(Q, (0.20, 1.10, 0), (0.46, 0.92, 0.06), 0.075, 0.055), cap(Q, (0.46, 0.92, 0.06), (0.60, 0.70, 0.20), 0.06, 0.02), k=0.04), 0.05)
        return d + 0.014 * np.sin(P[..., 1] * 16 + P[..., 0] * 5)
    m.skin(body, (-0.72, -0.03, -0.55), (0.72, 1.78, 0.4), lambda v, n: lerp(np.tile([0.10, 0.62, 0.62], (len(v), 1)), [0.62, 1.0, 0.80], np.clip(v[:, 1] * 0.75, 0, 1)))
    m.parts[-1][4] = 2

    def mask(P):
        d = np.abs(ell(P, (0, 1.42, 0.05), (0.235, 0.26, 0.255))) - 0.018
        d = np.maximum(d, -(P[..., 2] - 0.10))
        Q = ax(P)
        return np.maximum(d, -ell(Q, (0.095, 1.46, 0.28), (0.052, 0.07, 0.2)))
    m.skin(mask, (-0.35, 1.1, 0.05), (0.35, 1.75, 0.4), lambda v, n: lerp(np.tile([0.50, 0.38, 0.22], (len(v), 1)), [0.78, 0.68, 0.48], 0.5 + 0.5 * noise(v * V3([3, 1, 1]), 9, 2)), 0.03)
    m.parts[-1][5] = "Head"
    for a, b, c in (((0.12, 1.62, 0.02), (0.24, 1.88, -0.02), (0.44, 2.04, 0.02)), ((0.23, 1.82, 0.0), (0.20, 1.98, 0.02), (0.26, 2.14, 0.06)), ((0.33, 1.94, 0.0), (0.46, 1.92, 0.05), (0.56, 1.98, 0.10))):
        m.tube(curve(a, b, c, 6), np.linspace(0.036, 0.008, 6), (0.34, 0.24, 0.14), 1, "Head", 6, both=True)
    rng = np.random.default_rng(2)
    for p in ((0.44, 2.04, 0.02), (0.26, 2.14, 0.06), (0.56, 1.98, 0.10), (0.30, 1.94, 0.0)):
        for k in range(3):
            d = rng.normal(size=3)
            d /= np.linalg.norm(d)
            p0 = V3(p)
            m.tube([p0, p0 + d * 0.07, p0 + d * 0.15], [0.006, 0.034, 0.003], (0.25, 0.58, 0.16), 0, "Head", 4, both=True)
    return m


def wing(m, sd, root, tips, c1, c2):
    """Sayap kelelawar: tulang jari + selaput."""
    s = 1 if sd == "L" else -1
    k = V3([s, 1, 1])
    root = V3(root, float) * k
    el = V3(tips[0], float) * k
    m.tube([root, (root + el) / 2 + V3([0, 0.05, 0]), el], [0.05, 0.045, 0.04], c1, 0, "Wing" + sd, 6)
    V, F, C = [], [], []
    rows = []
    for t in tips[1:]:
        e = V3(t, float) * k
        q = curve(el, (el + e) / 2 + V3([s * 0.06, 0.10, 0]), e, 6)
        m.tube(q, np.linspace(0.032, 0.006, 6), c1, 0, "Wing" + sd, 5)
        rows.append(q)
    rows.append(curve(el, (el + root) / 2, root - V3([0, 0.35, 0]), 6))
    for r in rows:
        for p in r:
            V.append(p)
            C.append(np.array(c2) * (0.8 + 0.4 * np.random.default_rng(len(V)).random()))
    for i in range(len(rows) - 1):
        for q in range(5):
            a, b = i * 6 + q, (i + 1) * 6 + q
            F += [[a, b, a + 1], [b, b + 1, a + 1]]
    m.sheet(V, F, C, "Wing" + sd)


def gargoyle():
    m = Mob(0.05)
    sh, el, wr = (0.36, 1.40, 0.08), (0.55, 1.02, 0.02), (0.56, 0.68, 0.26)
    kn, an = (0.30, 0.52, 0.26), (0.28, 0.12, -0.06)
    biped_bones(m, 0.86, (0, 1.50, 0.20), sh, el, wr, 0.17, kn, an, (0, 1.62, 0.46), 0.26, 0.09, 0.12)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Wing" + sd, "Chest", (s * 0.16, 1.40, -0.16), (s * 0.5, 1.8, -0.35), 0.04)
    m.bone("Tail1", "Root", (0, 0.82, -0.16), (0, 0.42, -0.62), 0.06)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.26, 0.06), (0.32, 0.28, 0.23)), ell(Q, (0, 0.96, 0.0), (0.21, 0.24, 0.18)), k=0.12)
        d = smin(d, ell(Q, (0.14, 1.30, 0.22), (0.16, 0.12, 0.09)), 0.04)
        d = smin(d, union(ell(Q, (0.36, 1.40, 0.08), (0.14, 0.14, 0.14)), cap(Q, sh, el, 0.11, 0.075), cap(Q, el, wr, 0.085, 0.06), ell(Q, (0.56, 0.61, 0.31), (0.075, 0.08, 0.09)), k=0.05), 0.05)
        d = smin(d, union(cap(Q, (0.15, 0.84, 0), kn, 0.155, 0.09), cap(Q, kn, an, 0.09, 0.06), cap(Q, an, (0.28, 0.04, 0.16), 0.065, 0.05), k=0.04), 0.06)
        h = union(ell(Q, (0, 1.64, 0.28), (0.17, 0.18, 0.18)), cap(Q, (0, 1.58, 0.34), (0, 1.50, 0.50), 0.12, 0.08), cap(Q, (0.14, 1.66, 0.24), (0.34, 1.76, 0.12), 0.06, 0.012), ell(Q, (0.075, 1.68, 0.42), (0.07, 0.03, 0.05)), k=0.05)
        d = smin(d, h, 0.07)
        d = smin(d, cap(P, (0, 0.86, -0.12), (0, 0.42, -0.62), 0.075, 0.035), 0.06)
        d = smin(d, cap(P, (0, 0.42, -0.62), (0, 0.50, -0.92), 0.035, 0.02), 0.03)
        # pahatan batu: retakan dan bidang kasar
        crack = np.clip(0.06 - np.abs(noise(P, 7, 9)), 0, 1)
        return d + 0.18 * crack * 0.12 + 0.012 * noise(P, 11, 3)

    def col(v, n):
        c = lerp(np.tile([0.24, 0.25, 0.28], (len(v), 1)), [0.46, 0.47, 0.50], 0.5 + 0.5 * noise(v, 5, 4))
        c = lerp(c, [0.09, 0.09, 0.11], np.clip((0.07 - np.abs(noise(v, 7, 9))) * 16, 0, 1))
        return lerp(c, [0.22, 0.30, 0.15], np.clip(n[:, 1] * 1.6 - 0.7, 0, 1) * spots(v, 6, 5, -0.1, 0.3) * 0.8)
    m.skin(body, (-0.75, -0.05, -1.05), (0.75, 1.95, 0.7), col)
    for sd in ("L", "R"):
        wing(m, sd, (0.14, 1.40, -0.16), [(0.55, 1.98, -0.42), (1.45, 1.92, -0.70), (1.42, 1.28, -0.74), (1.05, 0.86, -0.62)], (0.30, 0.31, 0.34), (0.26, 0.24, 0.28))
    m.tube(curve((0.09, 1.78, 0.26), (0.16, 1.98, 0.22), (0.10, 2.10, 0.02), 6), np.linspace(0.042, 0.004, 6), (0.16, 0.16, 0.18), 1, "Head", both=True)
    for k in (-1, 0, 1):
        m.tube([(0.56 + k * 0.045, 0.56, 0.36), (0.56 + k * 0.05, 0.47, 0.44)], [0.024, 0.003], (0.12, 0.12, 0.14), 1, "Fore?", 5, both=True)
        m.tube([(0.28 + k * 0.05, 0.05, 0.18), (0.28 + k * 0.06, 0.02, 0.28)], [0.026, 0.003], (0.12, 0.12, 0.14), 1, "Shin?", 5, both=True)
    eyes(m, (0.075, 1.655, 0.445), 0.024, (1.0, 0.5, 0.08), "Head")
    return m


def golem():
    m = Mob(0.062)
    sh, el, wr = (0.66, 1.86, 0.05), (0.92, 1.30, 0.05), (0.95, 0.72, 0.22)
    kn, an = (0.34, 0.52, 0.06), (0.36, 0.12, 0.0)
    biped_bones(m, 0.98, (0, 1.98, 0.22), sh, el, wr, 0.28, kn, an, (0, 2.10, 0.42), 0.42, 0.2, 0.2)

    def body(P):
        Q = ax(P)
        k = 0.05
        d = union(box(Q, (0, 1.66, 0.0), (0.58, 0.40, 0.38), 0.14), box(Q, (0, 1.10, 0.0), (0.36, 0.28, 0.28), 0.12), k=0.1)
        d = smin(d, box(Q, (0, 2.08, 0.28), (0.21, 0.19, 0.21), 0.08), k)
        d = smin(d, box(Q, (0, 2.16, 0.42), (0.20, 0.05, 0.10), 0.04), 0.03)
        d = smin(d, box(Q, (0.70, 1.92, 0.02), (0.26, 0.24, 0.27), 0.10), k)
        d = smin(d, union(cap(Q, sh, el, 0.17, 0.13), box(Q, (0.95, 0.98, 0.12), (0.21, 0.32, 0.22), 0.10), box(Q, (0.96, 0.60, 0.22), (0.20, 0.17, 0.21), 0.08), k=k), k)
        d = smin(d, union(cap(Q, (0.26, 0.96, 0), kn, 0.21, 0.16), box(Q, (0.35, 0.34, 0.02), (0.20, 0.26, 0.21), 0.09), box(Q, (0.36, 0.09, 0.08), (0.22, 0.10, 0.29), 0.06), k=k), k)
        facet = np.abs(noise(P, 5.5, 4))
        crack = np.clip(0.07 - np.abs(noise(P, 6.5, 9)), 0, 1)
        return d + 0.045 * facet + 0.25 * crack

    def col(v, n):
        c = lerp(np.tile([0.25, 0.31, 0.40], (len(v), 1)), [0.50, 0.58, 0.68], 0.5 + 0.5 * noise(v, 4, 4))
        c = lerp(c, [0.20, 0.75, 0.95], np.clip((0.055 - np.abs(noise(v, 6.5, 9))) * 26, 0, 1))
        return lerp(c, [0.86, 0.91, 0.97], np.clip(n[:, 1] * 2 - 1.1, 0, 1) * 0.7)
    m.skin(body, (-1.28, -0.06, -0.62), (1.28, 2.42, 0.78), col)
    ice = (0.45, 0.88, 1.0)
    for at, d, r, h, b in (((0.74, 2.10, -0.02), (0.35, 1, -0.1), 0.12, 0.62, "Chest"), ((0.56, 2.08, -0.16), (0.1, 1, -0.35), 0.10, 0.48, "Chest"), ((0.90, 2.02, 0.10), (0.9, 0.8, 0.1), 0.08, 0.40, "Chest"),
                           ((0.22, 1.98, -0.30), (0.2, 1, -0.7), 0.13, 0.66, "Chest"), ((1.10, 1.05, 0.0), (1, 0.4, -0.2), 0.08, 0.36, "Fore?")):
        m.crystal(at, d, r, h, ice, b, both=True)
    m.crystal((0, 1.66, 0.32), (0, 0.1, 1), 0.17, 0.20, (0.3, 0.95, 1.0), "Chest")
    eyes(m, (0.10, 2.09, 0.49), 0.034, (0.3, 0.95, 1.0), "Head")
    return m


def nerius():
    """Raja Treant: batang raksasa berlengan dahan, kaki akar, mahkota ranting, janggut lumut. Tinggi ~3.6 m."""
    m = Mob(0.075)
    sh, el, wr = (0.62, 2.40, 0.05), (1.10, 1.72, 0.0), (1.20, 0.92, 0.35)
    kn, an = (0.44, 0.62, 0.10), (0.52, 0.10, 0.05)
    biped_bones(m, 1.20, (0, 2.62, 0.18), sh, el, wr, 0.30, kn, an, (0, 2.95, 0.35), 0.5, 0.18, 0.22)

    def bark(P):
        a = np.arctan2(P[..., 0], P[..., 2])
        return np.abs(np.sin(a * 7 + noise(P, 2.2, 1) * 2.4 + P[..., 1] * 0.8))

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 2.10, 0.0), (0.62, 0.66, 0.46)), ell(Q, (0, 1.45, 0.0), (0.44, 0.60, 0.38)), k=0.25)
        d = smin(d, ell(Q, (0, 2.78, 0.20), (0.33, 0.42, 0.32)), 0.14)
        d = smin(d, union(cap(Q, sh, el, 0.24, 0.16), cap(Q, el, wr, 0.17, 0.13), k=0.08), 0.12)
        for t in (-0.5, 0.0, 0.5):
            d = smin(d, cap(Q, wr, (1.22 + 0.16 * t, 0.56, 0.52 + 0.10 * np.cos(t)), 0.085, 0.03), 0.05)
        d = smin(d, union(cap(Q, (0.28, 1.20, 0), kn, 0.28, 0.20), cap(Q, kn, an, 0.20, 0.17), k=0.08), 0.12)
        for a in (-0.9, 0.1, 1.0, 2.3):
            d = smin(d, cap(Q, an, (0.52 + 0.42 * np.sin(a), 0.03, 0.05 + 0.42 * np.cos(a)), 0.13, 0.03), 0.07)
        d = smin(d, ell(Q, (0.13, 2.94, 0.44), (0.13, 0.055, 0.09)), 0.05)
        d = smin(d, cap(Q, (0, 2.82, 0.48), (0, 2.68, 0.64), 0.075, 0.05), 0.05)
        d = np.maximum(d, -ell(Q, (0, 2.50, 0.50), (0.17, 0.05, 0.14)))
        return d + 0.045 * (1 - bark(P)) + 0.02 * noise(P, 7, 3)

    def col(v, n):
        b = bark(v)
        c = lerp(np.tile([0.10, 0.065, 0.04], (len(v), 1)), [0.36, 0.25, 0.15], b * (0.7 + 0.3 * noise(v, 5, 4)))
        c = lerp(c, [0.22, 0.32, 0.10], np.clip(n[:, 1] * 1.8 - 0.4, 0, 1) * spots(v, 3.5, 5, -0.3, 0.2))
        return lerp(c, [0.45, 0.85, 0.25], np.clip((0.10 - b) * 12, 0, 1) * spots(v, 2.0, 8, 0.1, 0.4))
    m.skin(body, (-1.62, -0.06, -0.72), (1.62, 3.32, 0.95), col)
    wood = (0.24, 0.16, 0.10)
    for a, b, c in (((0.16, 3.06, 0.12), (0.42, 3.55, 0.0), (0.92, 3.86, 0.05)), ((0.40, 3.42, 0.05), (0.36, 3.80, 0.10), (0.52, 4.16, 0.16)), ((0.64, 3.70, 0.04), (0.96, 3.62, 0.12), (1.22, 3.72, 0.24)), ((0.08, 3.12, 0.0), (0.10, 3.60, -0.10), (0.22, 3.98, -0.16)),
                    ((0.60, 2.62, -0.10), (0.85, 3.0, -0.25), (1.10, 3.16, -0.30)), ((0.45, 2.55, -0.25), (0.60, 2.95, -0.50), (0.72, 3.12, -0.68))):
        m.tube(curve(a, b, c, 7), np.linspace(0.085, 0.012, 7), wood, 0, "Head" if a[1] > 2.9 else "Chest", 7, both=True)
    rng = np.random.default_rng(5)
    for i in range(26):
        a = rng.uniform(-1.1, 1.1)
        p = V3([0.27 * np.sin(a), 2.46 + rng.uniform(-0.05, 0.06), 0.20 + 0.29 * np.cos(a)])
        L = rng.uniform(0.35, 0.85) * (1.1 - abs(a) * 0.5)
        m.tube([p, p + V3([0, -L * 0.5, 0.06]), p + V3([rng.uniform(-0.05, 0.05), -L, 0.02])], [0.05, 0.035, 0.004], np.array([0.20, 0.30, 0.10]) * rng.uniform(0.8, 1.3), 0, "Head", 5)
    eyes(m, (0.135, 2.86, 0.485), 0.05, (0.7, 1.0, 0.2), "Head")
    return m


# ---------------------------------------------------------------- Floor 4

def crab():
    """Kepiting karang: tempurung lebar berkoral, capit besar, delapan kaki."""
    m = Mob(0.05)
    m.bone("Root", None, (0, 0.62, 0), (0, 0.62, -0.2), 0.5)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.56, 0.62, 0.42), (s * 0.92, 0.72, 0.78), 0.12)
        m.bone("Claw" + sd, "Arm" + sd, (s * 0.92, 0.72, 0.78), (s * 0.66, 0.74, 1.35), 0.2)
    m.bone("Head", "Root", (0, 0.70, 0.52), (0, 0.80, 0.62), 0.12)

    def body(P):
        Q = ax(P)
        d = ell(Q, (0, 0.66, 0.02), (0.82, 0.34, 0.60))
        d = smin(d, ell(Q, (0, 0.50, 0.06), (0.66, 0.24, 0.50)), 0.10)
        d = smin(d, ell(Q, (0, 0.62, 0.50), (0.36, 0.17, 0.16)), 0.08)
        for i in range(5):                                                         # duri tepi tempurung
            a = 0.35 + i * 0.38
            d = smin(d, cap(Q, (0.76 * np.sin(a), 0.70, 0.52 * np.cos(a)), (0.94 * np.sin(a), 0.74, 0.66 * np.cos(a)), 0.07, 0.018), 0.05)
        d = smin(d, union(cap(Q, (0.56, 0.60, 0.42), (0.92, 0.72, 0.76), 0.12, 0.11), cap(Q, (0.92, 0.72, 0.76), (0.84, 0.74, 0.98), 0.11, 0.16), k=0.05), 0.05)
        d = smin(d, ell(Q, (0.76, 0.76, 1.10), (0.25, 0.22, 0.30)), 0.06)
        lower = cap(Q, (0.66, 0.68, 1.28), (0.46, 0.68, 1.60), 0.10, 0.02)
        upper = cap(Q, (0.84, 0.80, 1.30), (0.56, 0.80, 1.70), 0.14, 0.025)
        d = smin(d, smin(lower, upper, 0.01), 0.05)
        bump = np.maximum(noise(P, 11, 5) - 0.05, 0) * np.clip((P[..., 1] - 0.62) * 5, 0, 1)
        return d - 0.09 * bump

    def col(v, n):
        c = lerp(np.tile([0.62, 0.16, 0.10], (len(v), 1)), [0.88, 0.36, 0.18], 0.5 + 0.5 * noise(v, 5, 4))
        c = lerp(c, [0.18, 0.42, 0.46], np.clip((v[:, 1] - 0.80) * 5, 0, 1) * spots(v, 4, 3, -0.1, 0.35))
        c = lerp(c, [0.95, 0.80, 0.62], np.clip((0.52 - v[:, 1]) * 5, 0, 1))
        return lerp(c, [0.16, 0.05, 0.06], np.clip((v[:, 2] - 1.42) * 6, 0, 1))
    m.skin(body, (-1.25, 0.1, -0.85), (1.25, 1.12, 1.80), col)
    for i, (z, fz) in enumerate(((0.28, 0.62), (0.05, 0.16), (-0.20, -0.32), (-0.40, -0.80))):
        bug_leg(m, "Bug%d" % i, (0.58, 0.56, z), (1.05, 0.86, (z + fz) * 0.55), (1.32, 0.02, fz), 0.075, (0.78, 0.30, 0.16))
    rng = np.random.default_rng(4)
    for x, z, h in ((0.30, -0.10, 0.44), (-0.22, 0.10, 0.34), (-0.42, -0.22, 0.40), (0.06, -0.32, 0.50)):   # koral di punggung
        for k in range(5):
            a, t = rng.uniform(0, 6.28), rng.uniform(0.15, 0.5)
            q = V3([x, 0.92, z])
            e = q + V3([np.sin(a) * t * h, h * rng.uniform(0.7, 1.1), np.cos(a) * t * h])
            m.tube([q, (q + e) / 2 + V3([0, 0.03, 0]), e], [0.055, 0.042, 0.030], (0.98, 0.45, 0.55) if k % 2 else (0.98, 0.72, 0.40), 0, "Root", 6)
    for s in (1, -1):
        m.tube([(s * 0.13, 0.72, 0.56), (s * 0.17, 0.96, 0.66)], [0.035, 0.03], (0.80, 0.34, 0.20), 0, "Head", 6)
    eyes(m, (0.175, 1.00, 0.67), 0.062, (0.25, 0.95, 1.0), "Head")
    return m


def jelly():
    """Ubur-ubur arus: payung tembus cahaya, tepi berenda, tentakel panjang."""
    m = Mob(0.045)
    m.bone("Root", None, (0, 1.62, 0), (0, 1.85, 0), 0.5)
    m.bone("Tail1", "Root", (0, 1.30, 0), (0, 0.95, 0), 0.22)
    m.bone("Tail2", "Tail1", (0, 0.95, 0), (0, 0.45, 0), 0.16)
    m.bone("Tail3", "Tail2", (0, 0.45, 0), (0, 0.05, 0), 0.10)

    def bell(P):
        r = np.sqrt(P[..., 0] ** 2 + P[..., 2] ** 2)
        a = np.arctan2(P[..., 0], P[..., 2])
        d = ell(P, (0, 1.50, 0), (0.66, 0.60, 0.66))
        d = np.maximum(d, -ell(P, (0, 1.36, 0), (0.58, 0.50, 0.58)))
        d = np.maximum(d, 1.36 + 0.05 * np.cos(a * 10) - P[..., 1])
        return d + 0.012 * np.cos(a * 10) * np.clip(r * 2, 0, 1)
    m.skin(bell, (-0.8, 1.2, -0.8), (0.8, 2.2, 0.8), lambda v, n: lerp(np.tile([0.16, 0.42, 0.95], (len(v), 1)), [0.75, 0.55, 1.0], np.clip((v[:, 1] - 1.35) * 1.4, 0, 1) * (0.7 + 0.3 * noise(v, 5, 2))))
    m.parts[-1][4] = 2

    def heart(P):
        d = ell(P, (0, 1.52, 0), (0.26, 0.24, 0.26))
        for k in range(4):
            a = k * np.pi / 2 + 0.4
            d = smin(d, ell(P, (0.20 * np.sin(a), 1.56, 0.20 * np.cos(a)), (0.14, 0.12, 0.14)), 0.05)
        return d
    m.skin(heart, (-0.5, 1.2, -0.5), (0.5, 1.85, 0.5), lambda v, n: np.tile([1.0, 0.62, 0.85], (len(v), 1)))
    m.parts[-1][4] = 2
    m.parts[-1][5] = "Root"
    for k in range(12):                                                            # tentakel halus di tepi
        a = k * np.pi / 6
        x, z = np.sin(a), np.cos(a)
        L = 1.05 + 0.25 * ((k * 7) % 3)
        pts = [(x * (0.58 + 0.07 * np.sin(q * 5 + k)), 1.38 - q * L, z * (0.58 + 0.07 * np.sin(q * 5 + k))) for q in np.linspace(0, 1, 8)]
        m.tube(pts, np.linspace(0.026, 0.006, 8), (0.45, 0.75, 1.0), 2, None, 5)
    for k in range(4):                                                             # lengan mulut berenda
        a = k * np.pi / 2 + 0.7
        x, z = np.sin(a), np.cos(a)
        pts = [(x * (0.16 + 0.05 * np.sin(q * 9 + k)), 1.40 - q * 1.18, z * (0.16 + 0.05 * np.cos(q * 8 + k))) for q in np.linspace(0, 1, 10)]
        m.tube(pts, 0.075 * (1 - np.linspace(0, 1, 10) * 0.8) * (1 + 0.35 * np.sin(np.linspace(0, 22, 10))), (0.95, 0.60, 0.95), 2, None, 7)
    return m


def turtle():
    """Kura-kura karang: tempurung gunung berlumut dan berkoral, paruh tajam."""
    m = Mob(0.055)
    m.bone("Root", None, (0, 0.72, -0.1), (0, 0.72, -0.5), 0.6)
    m.bone("Head", "Root", (0, 0.70, 0.78), (0, 0.80, 1.35), 0.18)
    m.bone("Tail1", "Root", (0, 0.45, -0.95), (0, 0.30, -1.35), 0.08)
    for tag, z in (("F", 0.55), ("B", -0.62)):
        for s, sd in ((1, "L"), (-1, "R")):
            m.bone("Leg" + tag + sd, "Root", (s * 0.52, 0.50, z), (s * 0.78, 0.10, z + 0.10), 0.18)

    def body(P):
        Q = ax(P)
        shell = ell(Q, (0, 0.78, -0.12), (0.86, 0.62, 0.98))
        shell = np.maximum(shell, 0.52 - P[..., 1])
        # sekat tempurung
        cx = np.abs(np.sin(P[..., 0] * 4.4)) ; cz = np.abs(np.sin(P[..., 2] * 4.0 + 0.6 * np.round(P[..., 0] * 1.4)))
        shell = shell + 0.045 * np.clip(0.22 - np.minimum(cx, cz), 0, 1) * 4 * np.clip((P[..., 1] - 0.6) * 5, 0, 1)
        d = smin(shell, ell(Q, (0, 0.50, -0.10), (0.78, 0.22, 0.90)), 0.05)
        d = smin(d, cap(Q, (0, 0.58, 0.70), (0, 0.74, 1.05), 0.21, 0.18), 0.06)
        h = union(ell(Q, (0, 0.82, 1.20), (0.21, 0.20, 0.27)), cap(Q, (0, 0.80, 1.36), (0, 0.70, 1.56), 0.13, 0.045), ell(Q, (0.12, 0.93, 1.22), (0.09, 0.05, 0.12)), k=0.05)
        d = smin(d, h, 0.07)
        for z in (0.55, -0.62):
            leg = cap(Q, (0.50, 0.50, z), (0.80, 0.13, z + 0.08), 0.21, 0.16)
            for a in (-0.4, 0, 0.4):
                leg = smin(leg, cap(Q, (0.80, 0.08, z + 0.12), (0.80 + 0.2 * np.sin(a), 0.045, z + 0.12 + 0.2 * np.cos(a)), 0.07, 0.03), 0.04)
            d = smin(d, leg, 0.07)
        d = smin(d, cap(P, (0, 0.48, -0.95), (0, 0.28, -1.40), 0.10, 0.02), 0.06)
        return d + 0.014 * noise(P, 9, 3)

    def col(v, n):
        sh = np.clip((v[:, 1] - 0.55) * 8, 0, 1) * np.clip((0.88 - v[:, 2]) * 8, 0, 1)
        c = lerp(np.tile([0.24, 0.40, 0.32], (len(v), 1)), [0.42, 0.56, 0.38], 0.5 + 0.5 * noise(v, 7, 4))
        k = np.minimum(np.abs(np.sin(v[:, 0] * 4.4)), np.abs(np.sin(v[:, 2] * 4.0 + 0.6 * np.round(v[:, 0] * 1.4))))
        shell = lerp(np.tile([0.13, 0.12, 0.12], (len(v), 1)), [0.44, 0.33, 0.22], np.clip(k * 3 - 0.3, 0, 1))
        shell = lerp(shell, [0.20, 0.46, 0.30], np.clip(n[:, 1] * 1.6 - 0.6, 0, 1) * spots(v, 4, 6, -0.1, 0.3))
        return lerp(c, [0, 0, 0], 0 * sh) * (1 - sh[:, None]) + shell * sh[:, None]
    m.skin(body, (-1.12, -0.05, -1.5), (1.12, 1.50, 1.70), col)
    rng = np.random.default_rng(8)
    for x, z, h, c in ((0.28, -0.45, 0.60, (0.95, 0.42, 0.50)), (-0.34, -0.10, 0.52, (0.98, 0.70, 0.35)), (0.16, 0.22, 0.38, (0.55, 0.42, 0.85)), (-0.16, -0.66, 0.48, (0.95, 0.42, 0.50))):
        for k in range(6):
            a, t = rng.uniform(0, 6.28), rng.uniform(0.1, 0.5)
            y = 1.26 - 0.25 * (x * x + z * z)
            q = V3([x, y, z])
            e = q + V3([np.sin(a) * t * h, h * rng.uniform(0.6, 1.1), np.cos(a) * t * h])
            m.tube([q, (q + e) / 2 + V3([0, 0.04, 0]), e], [0.06, 0.048, 0.034], c, 0, "Root", 6)
    for i in range(3):
        m.tube([(0.80 + (i - 1) * 0.08, 0.06, 0.80), (0.82 + (i - 1) * 0.10, 0.03, 0.92)], [0.03, 0.004], (0.85, 0.80, 0.65), 1, "LegF?", 5, both=True)
    eyes(m, (0.165, 0.875, 1.33), 0.035, (0.35, 1.0, 0.85), "Head")
    return m


def sahagin():
    """Sahagin: prajurit ikan bersirip, rahang bergigi, tangan berselaput."""
    m = Mob(0.05)
    sh, el, wr = (0.34, 1.42, 0.04), (0.55, 1.05, 0.02), (0.58, 0.72, 0.22)
    kn, an = (0.24, 0.48, 0.16), (0.25, 0.12, -0.02)
    biped_bones(m, 0.86, (0, 1.50, 0.12), sh, el, wr, 0.16, kn, an, (0, 1.66, 0.42), 0.26, 0.09, 0.12)
    m.bone("Tail1", "Root", (0, 0.80, -0.16), (0, 0.40, -0.62), 0.07)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.22, 0.02), (0.31, 0.32, 0.23)), ell(Q, (0, 0.92, 0.0), (0.22, 0.24, 0.18)), k=0.12)
        d = smin(d, union(ell(Q, (0.35, 1.40, 0.03), (0.13, 0.12, 0.13)), cap(Q, sh, el, 0.10, 0.075), cap(Q, el, wr, 0.09, 0.055), ell(Q, (0.58, 0.64, 0.25), (0.06, 0.08, 0.09)), k=0.05), 0.05)
        d = smin(d, union(cap(Q, (0.15, 0.84, 0), kn, 0.145, 0.09), cap(Q, kn, an, 0.095, 0.055), cap(Q, an, (0.28, 0.035, 0.24), 0.07, 0.05), k=0.04), 0.06)
        h = union(ell(Q, (0, 1.66, 0.18), (0.20, 0.20, 0.27)), cap(Q, (0, 1.62, 0.34), (0, 1.56, 0.56), 0.15, 0.085), k=0.06)
        mouth = np.maximum(np.abs(P[..., 1] - 1.535 - 0.10 * (P[..., 2] - 0.3)) - 0.016, 0.30 - P[..., 2])
        h = np.maximum(h, -mouth)
        d = smin(d, h, 0.07)
        d = smin(d, cap(P, (0, 0.82, -0.14), (0, 0.42, -0.62), 0.09, 0.03), 0.06)
        scale = np.abs(np.sin(P[..., 1] * 26 + np.sin(P[..., 0] * 20) * 0.8))
        return d + 0.007 * scale

    def col(v, n):
        c = lerp(np.tile([0.05, 0.26, 0.34], (len(v), 1)), [0.12, 0.50, 0.50], 0.5 + 0.5 * noise(v, 6, 4))
        c = lerp(c, [0.72, 0.82, 0.62], np.clip(n[:, 2] * 2 - 0.7, 0, 1) * np.clip(1 - np.abs(v[:, 0]) * 4.5, 0, 1) * ((v[:, 1] > 0.72) & (v[:, 1] < 1.5)))
        return lerp(c, [0.95, 0.45, 0.20], np.clip((0.045 - np.abs(noise(v, 5, 9))) * 14, 0, 1) * 0.6 * np.clip(-n[:, 2] + 0.4, 0, 1))
    m.skin(body, (-0.78, -0.05, -0.80), (0.78, 1.98, 0.78), col)
    fin = np.array([0.95, 0.42, 0.22])
    # sirip punggung dan kepala
    rows, F = [], []
    prof = [(1.78, 0.36, 0.05), (1.90, 0.10, 0.34), (1.72, -0.12, 0.42), (1.40, -0.20, 0.34), (1.10, -0.20, 0.24), (0.84, -0.18, 0.10)]
    for y, z, L in prof:
        dy = L * (0.75 if y > 1.6 else 0.35)
        rows += [(0, y, z), (0, y + dy, z - L * 0.75)]
    for i in range(len(prof) - 1):
        F += [[2 * i, 2 * i + 1, 2 * i + 2], [2 * i + 1, 2 * i + 3, 2 * i + 2]]
    C = np.array([fin * (0.55 if i % 2 == 0 else 1.0) for i in range(len(rows))])
    m.sheet(rows[:6], F[:4], C[:6], "Head")
    m.sheet(rows[4:], [[a - 4 for a in f] for f in F[4:]], C[4:], "Chest")
    for s, sd in ((1, "L"), (-1, "R")):
        m.sheet([(s * 0.18, 1.70, 0.16), (s * 0.44, 1.92, -0.02), (s * 0.50, 1.70, -0.06), (s * 0.40, 1.50, 0.0), (s * 0.17, 1.55, 0.16)], [[0, 1, 2], [0, 2, 3], [0, 3, 4]], [fin * 0.6, fin, fin, fin, fin * 0.6], "Head")
        m.sheet([(s * 0.58, 1.02, 0.0), (s * 0.82, 0.98, -0.18), (s * 0.60, 0.74, 0.18)], [[0, 1, 2]], [fin * 0.6, fin, fin * 0.7], "Fore" + sd)
        for k in (-1, 0, 1):
            m.tube([(s * (0.58 + k * 0.035), 0.60, 0.29), (s * (0.58 + k * 0.05), 0.50, 0.36)], [0.022, 0.003], (0.9, 0.88, 0.75), 1, "Fore" + sd, 5)
        for k in range(4):
            z = 0.36 + k * 0.06
            m.tube([(s * (0.125 - k * 0.018), 1.585, z), (s * (0.12 - k * 0.018), 1.525, z + 0.01)], [0.014, 0.002], (0.96, 0.94, 0.86), 1, "Head", 4)
    m.sheet([(0, 0.50, -0.52), (0, 0.72, -0.98), (0, 0.42, -0.84), (0, 0.10, -0.96), (0, 0.34, -0.56)], [[0, 1, 2], [0, 2, 4], [4, 2, 3]], [fin * 0.6, fin, fin * 0.8, fin, fin * 0.6], "Tail1")
    eyes(m, (0.165, 1.715, 0.33), 0.042, (1.0, 0.85, 0.15), "Head")
    return m


def serpent():
    """Ular laut: leher tegak seperti kobra, badan melingkar di tanah, sirip layar."""
    m = Mob(0.05)
    m.bone("Root", None, (0, 0.30, 0.10), (0, 0.30, -0.3), 0.3)
    m.bone("Chest", "Root", (0, 0.42, 0.30), (0, 1.00, 0.36), 0.22)
    m.bone("Neck", "Chest", (0, 1.05, 0.34), (0, 1.65, 0.20), 0.20)
    m.bone("Head", "Neck", (0, 1.78, 0.22), (0, 1.84, 0.80), 0.18)
    path = [V3(p) for p in ((0, 0.26, 0.10), (0.42, 0.24, -0.30), (0.10, 0.22, -0.85), (-0.42, 0.19, -1.25), (-0.08, 0.15, -1.80), (0.36, 0.11, -2.20), (0.30, 0.10, -2.70))]
    for i in range(1, len(path)):
        m.bone("Tail%d" % i, "Root" if i == 1 else "Tail%d" % (i - 1), path[i - 1], path[i], 0.22 - i * 0.025)

    def body(P):
        d = cap(P, (0, 0.30, 0.12), (0, 0.55, 0.38), 0.27, 0.26)
        d = smin(d, cap(P, (0, 0.55, 0.38), (0, 1.10, 0.36), 0.26, 0.23), 0.10)
        d = smin(d, cap(P, (0, 1.10, 0.36), (0, 1.74, 0.20), 0.23, 0.17), 0.10)
        r = 0.27
        for i in range(1, len(path)):
            r2 = max(0.04, 0.27 - i * 0.038)
            d = smin(d, cap(P, path[i - 1], path[i], r, r2), 0.10)
            r = r2
        Q = ax(P)
        h = union(ell(Q, (0, 1.86, 0.34), (0.20, 0.17, 0.26)), cap(Q, (0, 1.86, 0.46), (0, 1.80, 0.86), 0.15, 0.085), ell(Q, (0.11, 1.97, 0.42), (0.07, 0.05, 0.13)), k=0.05)
        jaw = cap(Q, (0, 1.70, 0.36), (0, 1.62, 0.76), 0.10, 0.055)
        h = smin(h, jaw, 0.03)
        d = smin(d, h, 0.08)
        ring = np.abs(np.sin(P[..., 1] * 13 + P[..., 2] * 9))
        return d + 0.012 * ring + 0.006 * noise(P, 13, 3)

    def col(v, n):
        c = lerp(np.tile([0.04, 0.14, 0.36], (len(v), 1)), [0.06, 0.42, 0.62], 0.5 + 0.5 * noise(v, 5, 4))
        c = lerp(c, [0.75, 0.88, 0.82], np.clip(n[:, 2] * 2 - 0.8, 0, 1) * (v[:, 1] > 0.35) * (v[:, 1] < 1.72) * np.clip(1 - np.abs(v[:, 0]) * 5, 0, 1))
        return lerp(c, [0.20, 0.95, 0.95], np.clip((0.05 - np.abs(noise(v, 4, 9))) * 14, 0, 1) * 0.8)
    m.skin(body, (-0.90, -0.03, -2.85), (0.90, 2.18, 1.02), col)
    fin = np.array([0.20, 0.85, 0.90])
    for s in (1, -1):
        m.sheet([(s * 0.14, 1.92, 0.22), (s * 0.55, 2.22, 0.0), (s * 0.62, 1.92, -0.05), (s * 0.55, 1.62, 0.02), (s * 0.15, 1.70, 0.20)], [[0, 1, 2], [0, 2, 3], [0, 3, 4]], [fin * 0.4, fin, fin, fin, fin * 0.4], "Head")
        for z in (0.80, 0.70, 0.60):
            m.tube([(s * 0.075, 1.76, z), (s * 0.075, 1.68, z + 0.01)], [0.018, 0.003], (0.95, 0.95, 0.9), 1, "Head", 5)
    back = [(1.96, 0.16, "Head"), (1.60, 0.00, "Neck"), (1.20, 0.10, "Neck"), (0.80, 0.12, "Chest")]
    for (y, z, b), (y2, z2, _) in zip(back, back[1:]):
        m.sheet([(0, y, z), (0, y + 0.16, z - 0.34), (0, y2, z2), (0, y2 + 0.14, z2 - 0.32)], [[0, 1, 2], [1, 3, 2]], [fin * 0.4, fin, fin * 0.4, fin], b)
    for i in range(2, 6):
        a, b = path[i - 1], path[i]
        m.sheet([a + V3([0, 0.18, 0]), a + V3([0, 0.46 - i * 0.03, -0.1]), b + V3([0, 0.12, 0]), b + V3([0, 0.36 - i * 0.03, -0.1])], [[0, 1, 2], [1, 3, 2]], [fin * 0.4, fin, fin * 0.4, fin], "Tail%d" % i)
    e = path[-1]
    m.sheet([e, e + V3([0.0, 0.42, -0.45]), e + V3([0, 0.08, -0.30]), e + V3([0, -0.06, -0.55])], [[0, 1, 2], [0, 2, 3]], [fin * 0.5, fin, fin * 0.8, fin], "Tail6")
    m.tube(curve((0.10, 2.0, 0.28), (0.18, 2.20, 0.12), (0.16, 2.34, -0.18), 6), np.linspace(0.042, 0.004, 6), (0.85, 0.90, 0.85), 1, "Head", both=True)
    eyes(m, (0.145, 1.93, 0.52), 0.036, (1.0, 0.80, 0.15), "Head")
    return m


def thalassa():
    """Thalassa, Ratu Pasang: ratu laut bertopeng karang di atas delapan tentakel. Tinggi ~3.7 m."""
    m = Mob(0.07)
    sh, el, wr = (0.46, 2.62, 0.02), (0.82, 2.10, 0.06), (0.92, 1.52, 0.42)
    m.bone("Root", None, (0, 1.10, 0), (0, 1.30, 0), 0.55)
    m.bone("Chest", "Root", (0, 1.80, 0), (0, 2.45, 0.02), 0.36)
    m.bone("Head", "Chest", (0, 2.86, 0.06), (0, 3.25, 0.14), 0.24)
    for s, sd in ((1, "L"), (-1, "R")):
        k = V3([s, 1, 1])
        m.bone("Arm" + sd, "Chest", V3(sh) * k, V3(el) * k, 0.13)
        m.bone("Fore" + sd, "Arm" + sd, V3(el) * k, V3(wr) * k, 0.12)
    legs = []
    for i in range(8):
        a = i * np.pi / 4 + np.pi / 8
        dx, dz = np.sin(a), np.cos(a)
        w = 0.35 if i % 2 else -0.35
        pts = [V3([dx * 0.35, 1.00, dz * 0.35]), V3([dx * 0.95, 0.62, dz * 0.95]), V3([dx * 1.40 + dz * w * 0.4, 0.20, dz * 1.40 - dx * w * 0.4]), V3([dx * 1.90 + dz * w, 0.12, dz * 1.90 - dx * w]), V3([dx * 2.10 + dz * w * 2.0, 0.30, dz * 2.10 - dx * w * 2.0])]
        legs.append(pts)
        m.bone("Ten%da" % i, "Root", pts[0], pts[1], 0.20)
        m.bone("Ten%db" % i, "Ten%da" % i, pts[1], pts[3], 0.13)

    def body(P):
        Q = ax(P)
        d = ell(P, (0, 1.12, 0), (0.62, 0.42, 0.62))
        d = smin(d, ell(Q, (0, 1.62, 0), (0.30, 0.42, 0.25)), 0.22)
        d = smin(d, ell(Q, (0, 2.36, 0.0), (0.40, 0.42, 0.27)), 0.18)
        d = smin(d, ell(Q, (0.17, 2.40, 0.20), (0.18, 0.16, 0.13)), 0.05)
        d = smin(d, cap(Q, (0, 2.66, 0.0), (0, 2.92, 0.06), 0.14, 0.12), 0.07)
        d = smin(d, ell(Q, (0, 3.10, 0.10), (0.22, 0.28, 0.24)), 0.06)
        d = smin(d, union(cap(Q, sh, el, 0.14, 0.10), cap(Q, el, wr, 0.105, 0.075), ell(Q, (0.93, 1.44, 0.47), (0.08, 0.10, 0.10)), k=0.05), 0.07)
        for pts in legs:
            r = 0.27
            t = None
            for q in range(1, 5):
                r2 = [0.27, 0.20, 0.145, 0.09, 0.03][q]
                c = cap(P, pts[q - 1], pts[q], r, r2)
                t = c if t is None else smin(t, c, 0.10)
                r = r2
            d = smin(d, t, 0.10)
        return d + 0.010 * noise(P, 8, 3)

    def col(v, n):
        c = lerp(np.tile([0.06, 0.14, 0.34], (len(v), 1)), [0.10, 0.42, 0.56], 0.5 + 0.5 * noise(v, 3, 4))
        up = np.clip((v[:, 1] - 1.55) * 3, 0, 1)
        c = lerp(c, [0.52, 0.72, 0.78], up)
        c = lerp(c, [0.92, 0.55, 0.62], np.clip(-n[:, 1] * 2 - 0.6, 0, 1) * (v[:, 1] < 1.0))
        return lerp(c, [0.25, 1.0, 0.95], np.clip((0.045 - np.abs(noise(v, 3.2, 9))) * 14, 0, 1) * 0.7)
    m.skin(body, (-2.65, -0.03, -2.65), (2.65, 3.50, 2.65), col)

    def mask(P):
        d = np.abs(ell(P, (0, 3.10, 0.11), (0.245, 0.31, 0.26))) - 0.022
        d = np.maximum(d, -(P[..., 2] - 0.14))
        return np.maximum(d, -ell(ax(P), (0.095, 3.13, 0.34), (0.065, 0.035, 0.2)))
    m.skin(mask, (-0.4, 2.7, 0.08), (0.4, 3.5, 0.5), lambda v, n: lerp(np.tile([0.86, 0.80, 0.66], (len(v), 1)), [0.98, 0.94, 0.86], 0.5 + 0.5 * noise(v, 9, 2)), 0.032)
    m.parts[-1][5] = "Head"
    # rok pelat kerang tiga lapis menutup pangkal tentakel
    for lay, (y0, r0, y1, r1, c0, c1) in enumerate(((1.30, 0.52, 0.66, 1.10, (0.05, 0.16, 0.32), (0.10, 0.36, 0.52)), (1.52, 0.42, 0.92, 0.92, (0.10, 0.34, 0.46), (0.24, 0.66, 0.72)), (1.74, 0.31, 1.22, 0.70, (0.80, 0.62, 0.26), (1.0, 0.86, 0.50)))):
        N, V, F, C = 48, [], [], []
        for i in range(N + 1):
            a = i / N * 2 * np.pi
            w = abs(np.sin(a * 6 + lay * np.pi / 2))
            for q, (y, r) in enumerate(((y0, r0), ((y0 + y1) / 2 + 0.06, (r0 + r1) / 2 + 0.05), (y1 + 0.16 * (1 - w), r1 * (0.92 + 0.08 * w)))):
                V.append((r * np.sin(a), y, r * np.cos(a)))
                C.append(np.array(c0) * (1 - q / 2) + np.array(c1) * (q / 2) * (0.75 + 0.25 * w))
        for i in range(N):
            for q in range(2):
                k = i * 3 + q
                F += [[k, k + 1, k + 3], [k + 1, k + 4, k + 3]]
        m.sheet(V, F, C, "Root")
    # mahkota karang, rambut tentakel, kerah kerang, pelat dada
    for i in range(9):
        a = (i - 4) * 0.36
        h = 0.62 - abs(i - 4) * 0.07
        p0 = V3([0.23 * np.sin(a), 3.32, 0.10 + 0.21 * np.cos(a)])
        m.tube([p0, p0 + V3([np.sin(a) * h * 0.25, h * 0.55, 0.0]), p0 + V3([np.sin(a) * h * 0.55, h, -0.05])], [0.055, 0.042, 0.008], (0.98, 0.50, 0.45) if i % 2 else (1.0, 0.80, 0.45), 1, "Head", 6)
    for i in range(14):
        a = np.pi * 0.42 + i * (np.pi * 1.16) / 13
        p0 = V3([0.20 * np.sin(a), 3.22, 0.08 + 0.21 * np.cos(a)])
        L = 1.15 + 0.3 * ((i * 5) % 3)
        o = V3([np.sin(a), 0, np.cos(a)])
        m.tube([p0, p0 + o * 0.16 - V3([0, L * 0.3, 0]), p0 + o * (0.22 + 0.05 * np.sin(i)) - V3([0, L * 0.7, 0]), p0 + o * 0.34 - V3([0, L, 0])], [0.085, 0.075, 0.05, 0.008], (0.10, 0.55, 0.62) if i % 2 else (0.16, 0.34, 0.66), 0, "Head", 6)
    for i in range(11):
        a = -1.9 + i * 0.38
        p0 = V3([0.30 * np.sin(a), 2.70, 0.24 * np.cos(a)])
        m.tube([p0, p0 + V3([np.sin(a) * 0.22, 0.24, np.cos(a) * 0.16]), p0 + V3([np.sin(a) * 0.42, 0.42, np.cos(a) * 0.30])], [0.10, 0.085, 0.01], (0.96, 0.86, 0.80), 1, "Chest", 5)
    m.crystal((0, 2.42, 0.36), (0, 0.1, 1), 0.10, 0.16, (0.3, 1.0, 0.95), "Chest")
    def plate(P):
        Q = ax(P)
        d = union(ell(Q, (0, 2.36, 0.0), (0.40, 0.42, 0.27)), ell(Q, (0.17, 2.40, 0.20), (0.18, 0.16, 0.13)), ell(Q, (0, 1.90, 0.0), (0.32, 0.30, 0.25)), k=0.10)
        rib = np.abs(np.sin(np.arctan2(Q[..., 0], np.abs(P[..., 2]) + 0.05) * 7))
        return np.maximum(np.abs(d - 0.035) - 0.03 - 0.012 * rib, np.maximum(P[..., 1] - 2.60, 1.70 - P[..., 1]))
    m.skin(plate, (-0.6, 1.6, -0.5), (0.6, 2.7, 0.5), lambda v, n: lerp(np.tile([0.10, 0.40, 0.50], (len(v), 1)), [0.95, 0.78, 0.42], np.clip(np.abs(np.sin(np.arctan2(np.abs(v[:, 0]), np.abs(v[:, 2]) + 0.05) * 7)) * 1.6 - 0.8, 0, 1)), 0.04)
    m.parts[-1][5] = "Chest"
    eyes(m, (0.095, 3.13, 0.32), 0.038, (0.3, 1.0, 0.95), "Head")
    return m


# ---------------------------------------------------------------- Floor 5

EMBER = (1.0, 0.42, 0.08)


def komodo():
    """Komodo bara: kadal raksasa berkulit arang, gelambir tebal, sirip bara di punggung."""
    m = Mob(0.055)
    m.bone("Root", None, (0, 0.72, -0.1), (0, 0.72, -0.60), 0.38)
    m.bone("Chest", "Root", (0, 0.76, 0.25), (0, 0.80, 0.70), 0.36)
    m.bone("Head", "Chest", (0, 0.95, 0.95), (0, 1.08, 1.85), 0.20)
    m.bone("Tail1", "Root", (0, 0.68, -0.90), (0, 0.55, -1.50), 0.22)
    m.bone("Tail2", "Tail1", (0, 0.55, -1.50), (0, 0.38, -2.15), 0.15)
    m.bone("Tail3", "Tail2", (0, 0.38, -2.15), (0, 0.22, -2.85), 0.08)
    for tag, z in (("F", 0.58), ("B", -0.60)):
        for s, sd in ((1, "L"), (-1, "R")):
            m.bone("Leg" + tag + sd, "Chest" if tag == "F" else "Root", (s * 0.34, 0.66, z), (s * 0.74, 0.50, z), 0.16)
            m.bone("Shin" + tag + sd, "Leg" + tag + sd, (s * 0.74, 0.50, z), (s * 0.80, 0.06, z + 0.14), 0.11)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 0.76, 0.35), (0.42, 0.36, 0.70)), ell(Q, (0, 0.70, -0.45), (0.45, 0.36, 0.66)), k=0.22)
        d = smin(d, cap(Q, (0, 0.70, -0.95), (0, 0.54, -1.55), 0.29, 0.20), 0.14)
        d = smin(d, cap(Q, (0, 0.54, -1.55), (0, 0.20, -2.85), 0.20, 0.03), 0.10)
        d = smin(d, cap(Q, (0, 0.86, 0.80), (0, 1.05, 1.32), 0.27, 0.19), 0.12)
        d = smin(d, ell(Q, (0, 0.78, 1.08), (0.17, 0.17, 0.24)), 0.10)
        h = union(ell(Q, (0, 1.12, 1.45), (0.22, 0.16, 0.26)), cap(Q, (0, 1.12, 1.55), (0, 1.06, 1.98), 0.155, 0.10), ell(Q, (0.13, 1.23, 1.50), (0.07, 0.06, 0.13)), k=0.07)
        mouth = np.maximum(np.abs(P[..., 1] - 1.045 + 0.03 * (P[..., 2] - 1.4)) - 0.014, 1.50 - P[..., 2])
        d = smin(d, np.maximum(h, -mouth), 0.08)
        for z in (0.58, -0.60):
            leg = union(cap(Q, (0.32, 0.66, z), (0.74, 0.52, z), 0.20, 0.15), cap(Q, (0.74, 0.52, z), (0.80, 0.10, z + 0.12), 0.15, 0.105), k=0.08)
            for a in (-0.6, -0.2, 0.2, 0.6):
                leg = smin(leg, cap(Q, (0.80, 0.07, z + 0.12), (0.80 + 0.22 * np.sin(a), 0.05, z + 0.12 + 0.24 * np.cos(a)), 0.058, 0.035), 0.03)
            d = smin(d, leg, 0.10)
        bead = np.abs(np.sin(P[..., 0] * 30) * np.sin(P[..., 1] * 28) * np.sin(P[..., 2] * 26))
        fold = np.abs(np.sin(P[..., 2] * 17 + P[..., 1] * 6)) * np.clip(1.2 - np.abs(P[..., 2] - 0.95) * 2.2, 0, 1)
        return d - 0.012 * bead + 0.018 * fold

    def col(v, n):
        c = lerp(np.tile([0.13, 0.11, 0.11], (len(v), 1)), [0.27, 0.23, 0.21], 0.5 + 0.5 * noise(v, 5, 4))
        c = lerp(c, [0.44, 0.38, 0.32], np.clip((0.55 - v[:, 1]) * 4, 0, 1) * np.clip(1.4 - np.abs(v[:, 0]) * 3, 0, 1))
        return lerp(c, [0.95, 0.34, 0.06], np.clip((0.05 - np.abs(noise(v, 4.5, 9))) * 18, 0, 1) * np.clip(v[:, 1] * 1.6 - 0.3, 0, 1))
    m.skin(body, (-1.15, -0.05, -2.95), (1.15, 1.45, 2.15), col)
    for i in range(12):
        z = 0.95 - i * 0.27
        y = (1.16 if z > 0.8 else 1.10 if z > -0.7 else 1.02 - (-0.7 - z) * 0.22) - (0.02 if z < 0 else 0)
        q = 1 - abs(i - 4) * 0.075
        m.crystal((0, y - 0.05, z), (0, 1, -0.55), 0.085 * q, 0.34 * q, EMBER, "Chest" if z > 0.1 else "Root" if z > -0.9 else "Tail1" if z > -1.5 else "Tail2")
    for z in (0.58, -0.60):
        for a in (-0.6, -0.2, 0.2, 0.6):
            p = V3([0.80 + 0.24 * np.sin(a), 0.055, z + 0.12 + 0.26 * np.cos(a)])
            m.tube([p, p + V3([0.10 * np.sin(a), -0.03, 0.12 * np.cos(a)])], [0.034, 0.004], (0.10, 0.09, 0.09), 1, ("ShinF?" if z > 0 else "ShinB?"), 5, both=True)
    for k in range(6):
        z = 1.62 + k * 0.065
        m.tube([(0.125 - k * 0.010, 1.07, z), (0.125 - k * 0.010, 0.985, z + 0.015)], [0.018, 0.003], (0.95, 0.90, 0.80), 1, "Head", 4, both=True)
    m.tube([(0, 1.03, 1.95), (0, 1.01, 2.18), (0.06, 1.03, 2.34)], [0.020, 0.014, 0.003], (1.0, 0.55, 0.15), 2, "Head", 5, both=True)
    eyes(m, (0.175, 1.21, 1.60), 0.036, (1.0, 0.65, 0.05), "Head")
    return m


def banaspati():
    """Banaspati: tengkorak raksasa bertaring dengan rambut api, melayang."""
    m = Mob(0.045)
    m.bone("Root", None, (0, 1.05, 0), (0, 1.15, 0), 0.45)
    m.bone("Head", "Root", (0, 0.95, 0.05), (0, 1.55, 0.10), 0.5)
    m.bone("Jaw", "Head", (0, 0.86, 0.0), (0, 0.66, 0.42), 0.18)
    m.bone("Tail1", "Root", (0, 0.70, -0.15), (0, 0.35, -0.40), 0.16)
    m.bone("Tail2", "Tail1", (0, 0.35, -0.40), (0, 0.02, -0.75), 0.08)

    def skull(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.32, 0.0), (0.50, 0.46, 0.50)), ell(Q, (0, 1.02, 0.24), (0.32, 0.26, 0.30)), k=0.12)
        d = smin(d, cap(Q, (0.06, 1.42, 0.46), (0.36, 1.50, 0.34), 0.085, 0.07), 0.05)
        d = smin(d, ell(Q, (0.32, 1.10, 0.28), (0.13, 0.10, 0.16)), 0.05)
        d = np.maximum(d, -ell(Q, (0.19, 1.28, 0.50), (0.125, 0.115, 0.20)))
        d = np.maximum(d, -ell(Q, (0.04, 1.08, 0.55), (0.045, 0.085, 0.14)))
        d = np.maximum(d, 0.86 - P[..., 1] + 0.05 * np.abs(np.sin(P[..., 0] * 24)))
        return d + 0.010 * np.abs(noise(P, 9, 3)) + 0.14 * np.clip(0.05 - np.abs(noise(P, 3.6, 8)), 0, 1)
    bone = lambda v, n: lerp(lerp(np.tile([0.50, 0.43, 0.36], (len(v), 1)), [0.80, 0.74, 0.62], 0.5 + 0.5 * noise(v, 7, 4)), [0.10, 0.07, 0.06], np.clip((v[:, 1] - 1.45) * 2.6, 0, 1) * 0.85 + np.clip((0.045 - np.abs(noise(v, 3.6, 8))) * 26, 0, 1))
    m.skin(skull, (-0.7, 0.75, -0.65), (0.7, 1.9, 0.75), bone)
    m.parts[-1][5] = "Head"

    def jaw(P):
        Q = ax(P)
        d = union(cap(Q, (0.36, 0.92, 0.02), (0.25, 0.68, 0.32), 0.075, 0.085), cap(Q, (0.25, 0.68, 0.32), (0, 0.64, 0.50), 0.085, 0.10), k=0.05)
        return d + 0.008 * noise(P, 9, 3)
    m.skin(jaw, (-0.6, 0.45, -0.2), (0.6, 1.1, 0.75), bone)
    m.parts[-1][5] = "Jaw"
    white = (0.92, 0.86, 0.72)
    for i in range(6):
        a = 0.09 + i * 0.17
        x, z = 0.29 * np.sin(a * 1.3), 0.22 + 0.32 * np.cos(a * 1.3)
        m.tube([(x, 0.90, z), (x, 0.79, z + 0.01)], [0.040, 0.026], white, 1, "Head", 6, both=True)
        m.tube([(x * 0.95, 0.70, z - 0.03), (x * 0.95, 0.80, z - 0.02)], [0.038, 0.024], white, 1, "Jaw", 6, both=True)
    m.tube(curve((0.20, 0.88, 0.50), (0.25, 0.72, 0.62), (0.29, 0.56, 0.58), 6), np.linspace(0.055, 0.005, 6), white, 1, "Head", 7, both=True)
    m.tube(curve((0.24, 0.68, 0.42), (0.36, 0.86, 0.56), (0.40, 1.04, 0.50), 6), np.linspace(0.05, 0.005, 6), white, 1, "Jaw", 7, both=True)
    m.skin(lambda P: ell(P, (0, 1.18, 0.10), (0.34, 0.30, 0.34)), (-0.4, 0.8, -0.3), (0.4, 1.55, 0.5), lambda v, n: np.tile([1.0, 0.30, 0.04], (len(v), 1)), 0.09)
    m.parts[-1][4] = 2
    m.parts[-1][5] = "Head"
    eyes(m, (0.19, 1.28, 0.42), 0.075, (1.0, 0.85, 0.25), "Head")
    # rambut api
    rng = np.random.default_rng(5)
    for i in range(34):
        a = rng.uniform(-2.5, 2.5)
        e = rng.uniform(0.15, 1.2)
        o = V3([np.sin(a) * np.cos(e), np.sin(e), -np.cos(a) * np.cos(e) * 0.8 - 0.1])
        p0 = V3([0, 1.32, -0.02]) + o * V3([0.44, 0.40, 0.44])
        L = rng.uniform(0.45, 0.85) * (0.75 + 0.5 * np.sin(e))
        sw = rng.normal(size=3) * 0.10
        p1 = p0 + o * L * 0.35 + V3([0, L * 0.25, -L * 0.08]) + sw
        p2 = p0 + o * L * 0.45 + V3([0, L * 0.85, -L * 0.30]) - sw
        m.tube([p0, p1, p2], [0.10, 0.085, 0.006], (1.0, 0.36 + 0.3 * rng.random(), 0.05), 2, "Head", 6)
    for i in range(12):
        a = i / 12 * 2 * np.pi
        p0 = V3([0.24 * np.sin(a), 0.80, -0.10 + 0.20 * np.cos(a)])
        p1 = V3([0.17 * np.sin(a), 0.42, -0.36 + 0.13 * np.cos(a)])
        p2 = V3([0.06 * np.sin(a * 2), 0.05 + 0.12 * (i % 3), -0.72])
        m.tube([p0, p1, p2], [0.085, 0.07, 0.005], (1.0, 0.30 + 0.05 * (i % 4), 0.04), 2, "Tail1" if i % 2 else "Tail2", 5)
    return m


def arwah():
    """Arwah abu: kerudung kafan compang-camping, dada tulang membara, tangan tulang panjang."""
    m = Mob(0.05)
    m.bone("Root", None, (0, 1.05, 0), (0, 1.2, 0), 0.3)
    m.bone("Head", "Root", (0, 1.62, 0.06), (0, 1.88, 0.12), 0.24)
    m.bone("Tail1", "Root", (0, 0.85, -0.04), (0, 0.45, -0.18), 0.28)
    m.bone("Tail2", "Tail1", (0, 0.45, -0.18), (0, 0.0, -0.40), 0.22)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.30, 1.48, 0), (s * 0.72, 1.05, 0.40), 0.09)

    def shroud(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.80, 0.02), (0.25, 0.28, 0.27)), ell(Q, (0, 1.42, 0.0), (0.36, 0.22, 0.24)), k=0.12)
        d = smin(d, cap(P, (0, 1.35, 0), (0, 0.55, -0.12), 0.26, 0.36), 0.14)
        d = smin(d, cap(Q, (0.28, 1.46, 0.0), (0.58, 1.10, 0.26), 0.12, 0.17), 0.08)
        a = np.arctan2(P[..., 0], P[..., 2] + 0.1)
        d = d + 0.035 * np.sin(a * 9 + P[..., 1] * 3) * np.clip(1.5 - P[..., 1], 0.1, 1)
        hollow = np.minimum(ell(P, (0, 1.80, 0.26), (0.175, 0.215, 0.24)), ell(P, (0, 1.16, 0.28), (0.15, 0.24, 0.26)))
        hem = 0.20 + 0.17 * np.sin(a * 5) + 0.10 * np.sin(a * 11 + 1)
        d = np.maximum(np.abs(d) - 0.022, -hollow)
        d = np.maximum(d, hem - P[..., 1])
        cuff = np.linalg.norm(Q - V3([0.62, 1.05, 0.30]), axis=-1) - 0.17
        return np.maximum(d, -cuff)

    def col(v, n):
        c = lerp(np.tile([0.14, 0.13, 0.14], (len(v), 1)), [0.33, 0.31, 0.30], 0.5 + 0.5 * noise(v, 4, 4))
        c = lerp(c, [0.10, 0.08, 0.09], np.clip(1 - v[:, 1] * 1.4, 0, 1) * 0.8)
        return lerp(c, [1.0, 0.36, 0.06], np.clip((0.40 + 0.1 * noise(v, 9, 2) - v[:, 1]) * 6, 0, 1) * np.clip(noise(v, 12, 7) * 3, 0, 1))
    m.skin(shroud, (-0.95, -0.12, -0.7), (0.95, 2.2, 0.75), col)

    def face(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.84, 0.10), (0.145, 0.16, 0.15)), ell(Q, (0, 1.72, 0.17), (0.09, 0.09, 0.09)), k=0.05)
        return np.maximum(d, -ell(Q, (0.06, 1.84, 0.25), (0.043, 0.045, 0.09)))
    m.skin(face, (-0.25, 1.55, -0.1), (0.25, 2.1, 0.4), lambda v, n: np.tile([0.62, 0.56, 0.48], (len(v), 1)), 0.03)
    m.parts[-1][5] = "Head"
    eyes(m, (0.06, 1.84, 0.20), 0.034, (1.0, 0.55, 0.12), "Head")
    m.skin(lambda P: ell(P, (0, 1.18, 0.02), (0.13, 0.20, 0.10)), (-0.2, 0.9, -0.2), (0.2, 1.45, 0.2), lambda v, n: np.tile([1.0, 0.34, 0.06], (len(v), 1)), 0.05)
    m.parts[-1][4] = 2
    m.parts[-1][5] = "Root"
    bone = (0.70, 0.64, 0.54)
    for i in range(4):
        y = 1.36 - i * 0.10
        m.tube(curve((0.015, y, 0.20), (0.17, y + 0.03, 0.20), (0.18, y + 0.05, 0.0), 6), [0.022] * 6, bone, 1, "Root", 5, both=True)
    m.tube([(0, 1.44, 0.20), (0, 1.00, 0.19)], [0.026, 0.018], bone, 1, "Root", 5)
    m.tube([(0.56, 1.12, 0.24), (0.76, 0.96, 0.46)], [0.040, 0.030], bone, 1, "Arm?", 6, both=True)
    for k in range(4):
        x = 0.70 + k * 0.045
        m.tube([(0.76, 0.96, 0.46), (x + 0.02, 0.90, 0.60), (x + 0.03, 0.78, 0.68)], [0.026, 0.020, 0.004], bone, 1, "Arm?", 5, both=True)
    return m


def dwarapala():
    """Dwarapala: arca batu penjaga gerbang, gempal, bermata bulat, bertaring, bermahkota ikal."""
    m = Mob(0.055)
    sh, el, wr = (0.56, 1.52, 0.05), (0.86, 1.12, 0.05), (0.84, 0.74, 0.32)
    kn, an = (0.38, 0.52, 0.16), (0.38, 0.12, 0.0)
    biped_bones(m, 0.88, (0, 1.68, 0.12), sh, el, wr, 0.28, kn, an, (0, 1.95, 0.22), 0.42, 0.16, 0.20)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.38, 0.02), (0.50, 0.36, 0.34)), ell(Q, (0, 1.02, 0.12), (0.48, 0.36, 0.42)), k=0.14)
        d = smin(d, union(ell(Q, (0.56, 1.52, 0.03), (0.20, 0.18, 0.20)), cap(Q, sh, el, 0.17, 0.15), cap(Q, el, wr, 0.15, 0.115), k=0.07), 0.07)
        d = smin(d, hand(Q, wr, (0.0, -0.80, 0.45), 0.135, (0.25, 0.42, 0.87), 0.9), 0.03)
        d = smin(d, union(cap(Q, (0.26, 0.86, 0.02), kn, 0.25, 0.20), cap(Q, kn, an, 0.20, 0.15), box(Q, (0.39, 0.09, 0.08), (0.15, 0.10, 0.24), 0.07), k=0.07), 0.08)
        for i in range(4):
            d = smin(d, cap(Q, (0.27 + i * 0.085, 0.065, 0.30 - 0.02 * i), (0.265 + i * 0.092, 0.050, 0.42 - 0.025 * i), 0.050, 0.046), 0.02)
        h = union(ell(Q, (0, 1.94, 0.12), (0.32, 0.32, 0.31)), ell(Q, (0.14, 1.86, 0.36), (0.12, 0.09, 0.10)), ell(Q, (0, 1.92, 0.44), (0.085, 0.075, 0.09)), cap(Q, (0.05, 2.06, 0.38), (0.25, 2.11, 0.30), 0.05, 0.045), k=0.04)
        mouth = ell(Q, (0, 1.77, 0.44), (0.17, 0.045, 0.14))
        h = np.maximum(h, -mouth)
        d = smin(d, h, 0.07)
        belt = np.maximum(np.abs(ell(Q, (0, 0.98, 0.10), (0.52, 0.50, 0.46))) - 0.035, np.abs(P[..., 1] - 0.84) - 0.06)
        d = np.minimum(d, belt)
        crack = np.clip(0.05 - np.abs(noise(P, 5.0, 9)), 0, 1)
        return d + 0.014 * np.abs(noise(P, 14, 4)) + 0.22 * crack

    def col(v, n):
        c = lerp(np.tile([0.11, 0.105, 0.105], (len(v), 1)), [0.25, 0.24, 0.23], 0.5 + 0.5 * noise(v, 5, 4))
        c = lerp(c, [0.42, 0.40, 0.38], np.clip(n[:, 1] * 2 - 0.9, 0, 1) * 0.8)
        c = lerp(c, [0.13, 0.17, 0.06], spots(v, 4, 6, 0.25, 0.6) * np.clip(1.3 - v[:, 1] * 0.7, 0, 1) * 0.8)
        return lerp(c, [1.0, 0.38, 0.06], np.clip((0.035 - np.abs(noise(v, 5.0, 9))) * 34, 0, 1))
    m.skin(body, (-1.12, -0.05, -0.6), (1.12, 2.38, 0.85), col)
    st, gd = (0.20, 0.19, 0.185), (0.62, 0.50, 0.26)
    # ikal rambut, mahkota, anting, kalung, gelang
    for lay, (y, r, k) in enumerate(((2.10, 0.30, 13), (2.20, 0.24, 11), (2.29, 0.15, 7))):
        for i in range(k):
            a = i / k * 2 * np.pi + lay * 0.3
            if np.cos(a) > 0.8 and lay == 0:
                continue
            p = V3([r * np.sin(a), y, 0.10 + r * np.cos(a)])
            o = V3([np.sin(a), 0.4, np.cos(a)])
            m.tube([p - o * 0.03, p + o * 0.05, p + o * 0.09], [0.075, 0.07, 0.01], st, 1, "Head", 6)
    m.tube([(0, 2.30, 0.08), (0, 2.42, 0.06), (0, 2.50, 0.04)], [0.13, 0.10, 0.01], gd, 1, "Head", 8)
    ring = lambda c, r, t, rx=1.0, rz=1.0, k=14: [V3(c) + V3([r * rx * np.sin(i / k * 2 * np.pi), 0, r * rz * np.cos(i / k * 2 * np.pi)]) for i in range(k + 1)]
    m.tube(ring((0, 2.08, 0.11), 0.325, 0), [0.036] * 15, gd, 1, "Head", 6)
    m.tube(ring((0, 1.62, 0.08), 0.34, 0, 1.15, 0.95), [0.050] * 15, gd, 1, "Chest", 6)
    for q in (0.0, 0.35, 0.7):
        m.tube([(0.36 * np.sin(q), 1.60, 0.08 + 0.33 * np.cos(q)), (0.38 * np.sin(q), 1.46, 0.12 + 0.36 * np.cos(q))], [0.055, 0.008], gd, 1, "Chest", 5, both=q > 0)
    m.tube([(0.33, 1.90, 0.12), (0.36, 1.76, 0.12), (0.34, 1.66, 0.13)], [0.04, 0.075, 0.03], gd, 1, "Head", 7, both=True)
    m.tube([(0.87, 0.93, 0.18), (0.86, 0.85, 0.24)], [0.155, 0.150], gd, 1, "Fore?", 9, both=True)
    m.tube([(0.67, 1.37, 0.05), (0.72, 1.30, 0.05)], [0.205, 0.200], gd, 1, "Arm?", 9, both=True)
    # cawat bermotif
    V = [(-0.17, 0.90, 0.50), (0.17, 0.90, 0.50), (-0.20, 0.55, 0.50), (0.20, 0.55, 0.50), (0, 0.32, 0.46)]
    m.sheet(V, [[0, 2, 1], [1, 2, 3], [2, 4, 3]], np.array([[0.48, 0.16, 0.10], [0.48, 0.16, 0.10], [0.62, 0.30, 0.12], [0.62, 0.30, 0.12], [0.75, 0.58, 0.25]]), "Root")
    for x in (0.045, 0.115):
        m.tube([(x, 1.81, 0.48), (x, 1.745, 0.50)], [0.028, 0.018], (0.80, 0.76, 0.68), 1, "Head", 5, both=True)
    m.tube(curve((0.15, 1.76, 0.46), (0.19, 1.85, 0.52), (0.17, 1.93, 0.52), 5), np.linspace(0.032, 0.004, 5), (0.85, 0.80, 0.70), 1, "Head", 6, both=True)
    for s in (1, -1):
        a = V3([s * 0.135, 1.99, 0.39])
        v, f, n = mesh(lambda P: np.linalg.norm(P - a, axis=-1) - 0.082, a - 0.13, a + 0.13, 0.035)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        if (fnv * n[f[:, 0]]).sum() < 0:
            f = f[:, ::-1]
        m.parts.append([v, f, n, np.tile(np.array([0.80, 0.77, 0.70]), (len(v), 1)), 1, "Head"])
    eyes(m, (0.140, 1.985, 0.455), 0.034, (1.0, 0.45, 0.08), "Head")
    return m


def magma():
    """Raksasa lava: kerak basal hitam retak di atas inti menyala."""
    m = Mob(0.062)
    sh, el, wr = (0.72, 1.88, 0.10), (1.06, 1.32, 0.12), (1.04, 0.70, 0.36)
    kn, an = (0.34, 0.50, 0.12), (0.36, 0.12, 0.0)
    biped_bones(m, 0.92, (0, 1.96, 0.34), sh, el, wr, 0.28, kn, an, (0, 2.04, 0.60), 0.46, 0.22, 0.2)

    def shape(P, g):
        Q = ax(P)
        d = union(ell(Q, (0, 1.70, 0.02), (0.68, 0.50, 0.46)), ell(Q, (0, 1.12, 0.02), (0.40, 0.36, 0.32)), k=0.16)
        d = smin(d, ell(Q, (0, 2.02, 0.42), (0.23, 0.20, 0.25)), 0.08)
        d = smin(d, union(ell(Q, (0.76, 1.94, 0.06), (0.30, 0.28, 0.30)), cap(Q, sh, el, 0.20, 0.17), cap(Q, el, wr, 0.20, 0.25), ell(Q, (1.03, 0.58, 0.42), (0.27, 0.23, 0.27)), k=0.08), 0.08)
        d = smin(d, union(cap(Q, (0.26, 0.92, 0), kn, 0.24, 0.19), cap(Q, kn, an, 0.20, 0.18), box(Q, (0.37, 0.10, 0.10), (0.21, 0.11, 0.30), 0.07), k=0.07), 0.08)
        return d + g

    def crust(P):
        n1 = noise(P, 3.4, 9)
        gap = np.clip(0.085 - np.abs(n1), 0, 1) * 1.6
        jaw = ell(ax(P), (0, 1.93, 0.64), (0.13, 0.045, 0.12))
        return np.maximum(shape(P, 0.0) + gap + 0.045 * np.abs(noise(P, 6, 4)), -jaw)
    m.skin(crust, (-1.45, -0.06, -0.70), (1.45, 2.40, 0.95), lambda v, n: lerp(lerp(np.tile([0.085, 0.075, 0.08], (len(v), 1)), [0.24, 0.21, 0.21], 0.5 + 0.5 * noise(v, 5, 4)), [1.0, 0.30, 0.04], np.clip((0.10 - np.abs(noise(v, 3.4, 9))) * 16, 0, 1) * 0.9))
    m.skin(lambda P: shape(P, 0.075), (-1.45, -0.06, -0.70), (1.45, 2.40, 0.95), lambda v, n: lerp(np.tile([1.0, 0.24, 0.03], (len(v), 1)), [1.0, 0.70, 0.15], np.clip(noise(v, 5, 2), 0, 1)), 0.09)
    m.parts[-1][4] = 2
    rock = (0.12, 0.105, 0.11)
    rng = np.random.default_rng(8)
    for i in range(16):
        a = rng.uniform(-1.2, 1.2)
        p = V3([0.62 * np.sin(a), 1.88 + 0.22 * np.cos(a), -0.28 + rng.uniform(-0.12, 0.1)])
        m.crystal(p, V3([np.sin(a) * 0.8, 1, -0.7]) + rng.normal(size=3) * 0.15, rng.uniform(0.08, 0.14), rng.uniform(0.30, 0.62), rock if i % 3 else EMBER, "Chest", 1 if i % 3 else 2)
    for at, d in (((1.24, 0.95, 0.20), (1, 0.6, -0.2)), ((1.22, 1.18, 0.05), (1, 0.8, -0.3)), ((0.98, 2.12, 0.0), (0.8, 1, -0.1)), ((0.80, 2.18, 0.05), (0.3, 1, 0))):
        m.crystal(at, d, 0.10, 0.42, rock, "Fore?" if at[1] < 1.5 else "Chest", 1, both=True)
    eyes(m, (0.10, 2.07, 0.62), 0.042, (1.0, 0.85, 0.30), "Head")
    return m


def malvegar():
    """Malvegar, Raja Abu: raja berwajah tengkorak dengan mahkota susun, praba emas, dan jubah abu."""
    m = Mob(0.06)
    sh, el, wr = (0.52, 2.62, 0.02), (0.86, 2.10, 0.06), (0.92, 1.62, 0.46)
    kn, an = (0.26, 0.85, 0.12), (0.26, 0.15, 0.0)
    biped_bones(m, 1.55, (0, 2.82, 0.05), sh, el, wr, 0.22, kn, an, (0, 3.10, 0.14), 0.34, 0.12, 0.16)
    bone = (0.66, 0.60, 0.50)
    gold = (0.92, 0.70, 0.24)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 2.40, 0.0), (0.42, 0.42, 0.27)), ell(Q, (0, 1.90, 0.0), (0.28, 0.36, 0.22)), k=0.12)
        d = smin(d, union(ell(Q, (0.52, 2.64, 0.0), (0.17, 0.15, 0.17)), cap(Q, sh, el, 0.105, 0.085), cap(Q, el, wr, 0.095, 0.065), k=0.05), 0.06)
        d = smin(d, cap(Q, (0, 2.72, 0.02), (0, 2.96, 0.06), 0.11, 0.10), 0.05)
        core = ell(P, (0, 2.36, 0.26), (0.17, 0.26, 0.18))
        return np.maximum(d + 0.02 * np.abs(noise(P, 9, 4)), -core)
    m.skin(body, (-1.15, 1.45, -0.45), (1.15, 3.1, 0.75), lambda v, n: lerp(lerp(np.tile([0.20, 0.18, 0.19], (len(v), 1)), [0.44, 0.40, 0.38], 0.5 + 0.5 * noise(v, 5, 4)), [1.0, 0.32, 0.05], np.clip((0.04 - np.abs(noise(v, 4.5, 9))) * 26, 0, 1)))
    m.skin(lambda P: ell(P, (0, 2.36, 0.10), (0.15, 0.24, 0.11)), (-0.25, 2.0, -0.1), (0.25, 2.7, 0.3), lambda v, n: np.tile([1.0, 0.40, 0.06], (len(v), 1)), 0.05)
    m.parts[-1][4] = 2
    m.parts[-1][5] = "Chest"
    for i in range(5):
        y = 2.60 - i * 0.115
        m.tube(curve((0.0, y - 0.03, 0.31), (0.17, y, 0.33), (0.30, y + 0.05, 0.16), 7), [0.030] * 7, bone, 1, "Chest", 6, both=True)

    def skull(P):
        Q = ax(P)
        d = union(ell(Q, (0, 3.16, 0.06), (0.215, 0.22, 0.225)), ell(Q, (0, 3.00, 0.17), (0.13, 0.13, 0.13)), k=0.07)
        d = smin(d, cap(Q, (0.03, 3.19, 0.27), (0.16, 3.24, 0.21), 0.04, 0.035), 0.03)
        d = np.maximum(d, -ell(Q, (0.082, 3.13, 0.28), (0.056, 0.050, 0.10)))
        d = np.maximum(d, -ell(Q, (0.018, 3.05, 0.31), (0.022, 0.036, 0.06)))
        mouth = np.maximum(np.abs(P[..., 1] - 2.955) - 0.012, 0.18 - P[..., 2])
        teeth = np.maximum(np.maximum(np.abs(np.sin(P[..., 0] * 62)) - 0.0, 0) * -0.006, 0)
        return np.maximum(d, -mouth) + teeth
    m.skin(skull, (-0.35, 2.78, -0.25), (0.35, 3.5, 0.45), lambda v, n: lerp(np.tile([0.52, 0.46, 0.38], (len(v), 1)), [0.82, 0.76, 0.64], 0.5 + 0.5 * noise(v, 9, 4)), 0.03)
    m.parts[-1][5] = "Head"
    eyes(m, (0.082, 3.13, 0.235), 0.040, (1.0, 0.50, 0.08), "Head")
    # janggut abu
    for i in range(11):
        a = (i - 5) * 0.20
        p = V3([0.115 * np.sin(a * 1.3), 2.90, 0.12 + 0.14 * np.cos(a)])
        m.tube([p, p + V3([0.02 * np.sin(a), -0.22, 0.09]), p + V3([-0.02 * np.sin(a) * 2, -0.52 + 0.05 * abs(i - 5), 0.07])], [0.040, 0.034, 0.004], (0.58, 0.55, 0.53), 0, "Head", 5)
    # mahkota susun (makuta)
    rings = [(3.28, 0.255, 0.05), (3.40, 0.225, 0.042), (3.52, 0.180, 0.038), (3.63, 0.130, 0.032)]
    for y, r, t in rings:
        k = 18
        m.tube([(r * np.sin(i / k * 2 * np.pi), y, 0.05 + r * np.cos(i / k * 2 * np.pi)) for i in range(k + 1)], [t] * (k + 1), gold, 1, "Head", 6)
    m.tube([(0, 3.24, 0.05), (0, 3.42, 0.05), (0, 3.62, 0.05), (0, 3.82, 0.05), (0, 4.02, 0.05)], [0.235, 0.20, 0.13, 0.06, 0.004], (0.34, 0.09, 0.08), 1, "Head", 14)
    for i in range(9):
        a = (i - 4) * 0.42
        p = V3([0.26 * np.sin(a), 3.30, 0.05 + 0.26 * np.cos(a)])
        h = 0.34 - 0.035 * abs(i - 4)
        m.tube([p, p + V3([np.sin(a) * 0.05, h * 0.5, np.cos(a) * 0.05]), p + V3([np.sin(a) * 0.02, h, 0])], [0.055, 0.060, 0.004], gold, 1, "Head", 5)
    m.crystal((0, 3.36, 0.30), (0, 0.15, 1), 0.055, 0.09, EMBER, "Head")
    # praba: lidah api emas di belakang punggung
    for i in range(17):
        a = (i - 8) * 0.205
        L = 1.15 - 0.022 * (i - 8) ** 2 + (0.16 if i % 2 == 0 else 0)
        o = V3([np.sin(a), np.cos(a), 0])
        p0 = V3([0, 2.46, -0.34]) + o * 0.34
        sd = V3([np.cos(a), -np.sin(a), 0]) * 0.10 * np.sign(a + 1e-6)
        m.tube([p0, p0 + o * L * 0.45 + sd, p0 + o * L * 0.8 - sd * 0.5, p0 + o * L], [0.085, 0.105, 0.055, 0.004], gold if i % 2 == 0 else (0.72, 0.20, 0.10), 1, "Chest", 5)
    k = 20
    m.tube([(0.36 * np.sin(i / k * 2 * np.pi), 2.46 + 0.36 * np.cos(i / k * 2 * np.pi), -0.32) for i in range(k + 1)], [0.055] * (k + 1), gold, 1, "Chest", 6)
    # kalung, kelat bahu, gelang, sabuk
    k = 16
    for y, r, t in ((2.70, 0.27, 0.060), (2.62, 0.35, 0.050)):
        m.tube([(r * 1.15 * np.sin(i / k * 2 * np.pi), y - 0.05 * np.cos(i / k * 2 * np.pi), r * 0.85 * np.cos(i / k * 2 * np.pi)) for i in range(k + 1)], [t] * (k + 1), gold, 1, "Chest", 6)
    m.tube([(0.66, 2.44, 0.03), (0.70, 2.36, 0.04)], [0.135, 0.13], gold, 1, "Arm?", 10, both=True)
    m.tube([(0.66, 2.46, 0.03), (0.80, 2.66, 0.0), (0.78, 2.84, -0.02)], [0.05, 0.075, 0.004], gold, 1, "Arm?", 5, both=True)
    m.tube([(0.90, 1.80, 0.32), (0.91, 1.70, 0.40)], [0.105, 0.10], gold, 1, "Fore?", 10, both=True)
    m.tube([(0.33 * np.sin(i / k * 2 * np.pi), 1.72, 0.27 * np.cos(i / k * 2 * np.pi)) for i in range(k + 1)], [0.065] * (k + 1), gold, 1, "Root", 6)
    m.crystal((0, 1.72, 0.30), (0, 0, 1), 0.10, 0.14, EMBER, "Root")
    for f in range(4):
        x = 0.86 + f * 0.045
        m.tube([(0.92, 1.62, 0.46), (x, 1.52, 0.56), (x + 0.01, 1.38, 0.60)], [0.036, 0.028, 0.004], bone, 1, "Fore?", 5, both=True)
    # jubah abu berlapis dengan ujung membara
    N = 40
    for lay, (y0, y1, r0, r1, c0, c1) in enumerate(((1.72, 0.05, 0.30, 0.86, (0.30, 0.09, 0.08), (0.16, 0.13, 0.13)), (1.72, 0.55, 0.33, 0.70, (0.46, 0.36, 0.18), (0.26, 0.22, 0.22)), (1.74, 1.10, 0.35, 0.56, (0.62, 0.46, 0.20), (0.42, 0.14, 0.09)))):
        V, C, F = [], [], []
        for i in range(N + 1):
            a = i / N * 2 * np.pi
            w = 0.5 + 0.5 * np.sin(a * 10 + lay * 1.7)
            for q, u in enumerate((0, 0.35, 0.7, 1.0)):
                r = r0 + (r1 - r0) * u ** 0.8 + 0.045 * u * np.sin(a * 10 + lay)
                y = y0 + (y1 - y0) * u + (0.20 * w * (1 if lay else 0.5) if q == 3 else 0)
                V.append((r * np.sin(a), y, r * np.cos(a) * 0.92))
                C.append(np.array(c0) * (1 - u) + np.array(c1) * u if q < 3 else np.array((1.0, 0.36, 0.07)) * (0.45 + 0.55 * (1 - w)))
        for i in range(N):
            for q in range(3):
                b = i * 4 + q
                F += [[b, b + 1, b + 4], [b + 1, b + 5, b + 4]]
        m.sheet(V, F, C, "Root")
    # mantel punggung
    V, C, F = [], [], []
    for i in range(13):
        a = np.pi + (i - 6) * 0.19
        for q, u in enumerate((0, 0.3, 0.65, 1.0)):
            r = 0.40 + 0.75 * u
            V.append((r * 1.15 * np.sin(a) * (1 + 0.05 * np.sin(i * 2.1)), 2.70 - 2.55 * u + (0.16 * (i % 2) if q == 3 else 0), r * np.cos(a) * 0.85 + 0.04 * np.sin(i * 1.7)))
            C.append(np.array((0.34, 0.08, 0.07)) * (1 - u) + np.array((0.15, 0.12, 0.13)) * u if q < 3 else np.array((1.0, 0.34, 0.06)) * (0.5 + 0.5 * (i % 2)))
    for i in range(12):
        for q in range(3):
            b = i * 4 + q
            F += [[b, b + 1, b + 4], [b + 1, b + 5, b + 4]]
    m.sheet(V, F, C, "Chest")
    return m


# ---------------------------------------------------------------- Floor 6: kuningan, waktu, dan ramalan

BRASS = (0.62, 0.41, 0.14)
COPPER = (0.62, 0.32, 0.17)
TIMEGLOW = (0.35, 0.95, 0.90)


def basis(n):
    n = V3(n, float) / np.linalg.norm(n)
    u = np.cross([0, 1.0, 0], n) if abs(n[1]) < 0.9 else np.cross([1.0, 0, 0], n)
    u /= np.linalg.norm(u)
    return u, np.cross(n, u), n


def ring(c, n, r, k=18, r2=None):
    u, v, _ = basis(n)
    return [V3(c, float) + u * r * np.sin(i / k * 2 * np.pi) + v * (r2 or r) * np.cos(i / k * 2 * np.pi) for i in range(k + 1)]


def gear(m, c, n, r, teeth, th, col, bone, mat=1, both=False, hub=None):
    """Roda gigi: cakram bergigi berlubang jari-jari, menghadap n."""
    for s in ((1, -1) if both else (1,)):
        k = V3([s, 1, 1])
        cc, nn = V3(c, float) * k, V3(n, float) * k
        u, v, w = basis(nn)
        P, F = [], []
        N = teeth * 4
        for i in range(N):
            a = (i + 0.5) / N * 2 * np.pi
            ro = r if i % 4 in (1, 2) else r * 0.82
            for q, z in ((ro, th / 2), (ro, -th / 2), (r * 0.56, th / 2), (r * 0.56, -th / 2)):
                P.append(cc + (u * np.sin(a) + v * np.cos(a)) * q + w * z)
        for i in range(N):
            a, b = i * 4, (i + 1) % N * 4
            F += [[a, b, a + 2], [b, b + 2, a + 2], [a + 1, a + 3, b + 1], [b + 1, a + 3, b + 3], [a, a + 1, b], [b, a + 1, b + 1], [a + 2, b + 2, a + 3], [b + 2, b + 3, a + 3]]
        P, F = V3(P), V3(F)
        V = P[F].reshape(-1, 3)
        F2 = np.arange(len(V)).reshape(-1, 3)
        fn = np.cross(V[1::3] - V[0::3], V[2::3] - V[0::3])
        mid = V.reshape(-1, 3, 3).mean(1) - cc
        ax_ = mid @ w
        rad = mid - np.outer(ax_, w)
        rl = np.linalg.norm(rad, axis=1)
        want = np.where((np.abs(ax_) > th * 0.4)[:, None], np.outer(np.sign(ax_), w), rad * np.where(rl > r * 0.65, 1, -1)[:, None])
        flip = (fn * want).sum(1) < 0
        F2[flip] = F2[flip][:, ::-1]
        nrm = np.repeat(np.where(flip[:, None], -fn, fn), 3, axis=0)
        nrm = nrm / np.maximum(np.linalg.norm(nrm, axis=1, keepdims=True), 1e-9)
        b = bone.replace("?", "L" if s > 0 else "R")
        m.parts.append([V, F2, nrm, np.tile(np.array(col, float), (len(V), 1)), mat, b])
        for i in range(4 if r > 0.12 else 0):
            a = i / 4 * np.pi * 2
            d = u * np.sin(a) + v * np.cos(a)
            m.tube([cc, cc + d * r * 0.62], [r * 0.10, r * 0.08], col, mat, b, 5)
        m.tube([cc - w * th * 0.9, cc + w * th * 0.9], [r * 0.22, r * 0.18], hub or col, 2 if hub else mat, b, 10)


def wayang():
    """Prajurit wayang kuningan: badan ramping, lengan panjang, hidung lancip, gelung menjulang, kunci putar di punggung."""
    m = Mob(0.04)
    sh, el, wr = (0.27, 1.50, 0.02), (0.42, 1.02, 0.02), (0.46, 0.56, 0.24)
    kn, an = (0.15, 0.50, 0.08), (0.15, 0.10, 0.0)
    biped_bones(m, 0.92, (0, 1.58, 0.03), sh, el, wr, 0.12, kn, an, (0, 1.86, 0.10), 0.2, 0.06, 0.09)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.38, 0.0), (0.24, 0.20, 0.13)), ell(Q, (0, 1.10, 0.0), (0.12, 0.18, 0.095)), ell(Q, (0, 0.90, 0.0), (0.19, 0.13, 0.13)), k=0.08)
        d = smin(d, union(cap(Q, sh, el, 0.058, 0.044), cap(Q, el, wr, 0.046, 0.036), ell(Q, (0.465, 0.49, 0.28), (0.045, 0.075, 0.05)), k=0.03), 0.04)
        d = smin(d, union(cap(Q, (0.12, 0.88, 0), kn, 0.095, 0.062), cap(Q, kn, an, 0.062, 0.045), cap(Q, (0.15, 0.05, -0.04), (0.16, 0.045, 0.20), 0.055, 0.040), k=0.03), 0.05)
        d = smin(d, cap(P, (0, 1.52, 0.02), (0, 1.66, 0.08), 0.055, 0.05), 0.03)
        h = union(ell(Q, (0, 1.80, 0.06), (0.105, 0.125, 0.13)), cap(P, (0, 1.79, 0.15), (0, 1.70, 0.40), 0.052, 0.010), cap(P, (0, 1.70, 0.12), (0, 1.66, 0.22), 0.045, 0.022), k=0.04)
        return smin(d, h, 0.03)

    def col(v, n):
        c = lerp(np.tile([0.24, 0.14, 0.05], (len(v), 1)), [0.52, 0.34, 0.12], 0.5 + 0.5 * noise(v, 6, 4))
        c = lerp(c, [0.20, 0.44, 0.38], spots(v, 5, 8, 0.25, 0.6) * 0.55)
        c = lerp(c, [0.12, 0.08, 0.06], np.clip((0.03 - np.abs(np.sin(v[:, 1] * 38) * 0.5)) * 30, 0, 1) * (np.abs(v[:, 0]) < 0.25) * (v[:, 1] < 1.3) * (v[:, 1] > 1.02))
        return lerp(c, [0.90, 0.82, 0.62], np.clip((v[:, 1] - 1.66) * 14, 0, 1) * np.clip((v[:, 2] - 0.05) * 14, 0, 1) * 0.85)
    m.skin(body, (-0.62, -0.03, -0.30), (0.62, 2.0, 0.48), col, 0.028)
    red, gold = (0.55, 0.10, 0.08), (0.92, 0.70, 0.24)
    # gelung: lengkung besar dari dahi ke belakang, berukir
    for i, (r0, w) in enumerate(((0.30, 0.055), (0.22, 0.045), (0.15, 0.035))):
        q = [(0, 1.94 + r0 * 0.55 * np.sin(a) + 0.05, -0.02 - r0 * 0.65 * (1 - np.cos(a))) for a in np.linspace(0, 3.6, 12)]
        m.tube(q, np.linspace(w, 0.008, 12), gold if i % 2 == 0 else red, 1, "Head", 7)
    m.tube(ring((0, 1.89, 0.05), (0, 1, 0), 0.125, 16), [0.022] * 17, gold, 1, "Head", 6)
    for i in range(5):
        a = (i - 2) * 0.5
        p0 = V3([0.13 * np.sin(a), 1.90, 0.05 + 0.13 * np.cos(a)])
        m.tube([p0, p0 + V3([0, 0.05, 0.01]), p0 + V3([0, 0.13 - 0.015 * abs(i - 2), 0])], [0.026, 0.028, 0.003], gold, 1, "Head", 5)
    # praba kecil di punggung, kalung, gelang, sendi roda gigi
    for i in range(7):
        a = (i - 3) * 0.42
        o = V3([np.sin(a), np.cos(a), 0])
        m.tube([V3([0, 1.40, -0.14]) + o * 0.12, V3([0, 1.40, -0.17]) + o * 0.30, V3([0, 1.42, -0.18]) + o * (0.46 - 0.02 * abs(i - 3))], [0.040, 0.048, 0.004], gold if i % 2 else red, 1, "Chest", 5)
    m.tube(ring((0, 1.50, 0.02), (0, 1, 0.1), 0.15, 14, 0.12), [0.028] * 15, gold, 1, "Chest", 6)
    gear(m, (0.285, 1.50, 0.02), (1, 0.1, 0.2), 0.095, 9, 0.05, BRASS, "Arm?", both=True)
    gear(m, (0.44, 1.02, 0.03), (1, 0, 0.1), 0.070, 8, 0.04, COPPER, "Fore?", both=True)
    gear(m, (0.19, 0.50, 0.08), (1, 0, 0), 0.080, 8, 0.045, COPPER, "Shin?", both=True)
    gear(m, (0, 1.33, 0.135), (0, 0, 1), 0.105, 10, 0.04, BRASS, "Chest", hub=TIMEGLOW)
    # kunci putar
    m.tube([(0, 1.22, -0.10), (0, 1.22, -0.34)], [0.028, 0.024], COPPER, 1, "Chest", 7)
    for s in (1, -1):
        m.tube(ring((s * 0.085, 1.22, -0.35), (0, 0, 1), 0.075, 12), [0.022] * 13, BRASS, 1, "Chest", 5)
    # dodot: kain panjang bermotif
    V, C, F = [], [], []
    N = 18
    for i in range(N + 1):
        a = i / N * 2 * np.pi
        for q, u in enumerate((0, 0.5, 1.0)):
            r = 0.16 + 0.12 * u + 0.018 * u * np.sin(a * 6)
            V.append((r * 1.1 * np.sin(a), 0.98 - 0.42 * u - (0.10 * np.cos(a) if u == 1.0 else 0), r * np.cos(a) * 0.9))
            C.append(np.array(red if (i // 2) % 2 else (0.22, 0.12, 0.09)) * (1 - 0.3 * u) if q < 2 else np.array(gold))
    for i in range(N):
        for q in range(2):
            b = i * 3 + q
            F += [[b, b + 1, b + 3], [b + 1, b + 4, b + 3]]
    m.sheet(V, F, C, "Root")
    m.tube(ring((0, 0.98, 0), (0, 1, 0), 0.175, 16, 0.145), [0.032] * 17, gold, 1, "Root", 6)
    eyes(m, (0.055, 1.825, 0.165), 0.020, TIMEGLOW, "Head")
    return m


def lontar():
    """Kitab lontar hidup: naskah daun lontar yang mengembang seperti sayap, bermata satu, berekor pita."""
    m = Mob(0.045)
    m.bone("Root", None, (0, 1.10, 0), (0, 1.25, 0), 0.3)
    m.bone("Head", "Root", (0, 1.20, 0.05), (0, 1.60, 0.10), 0.3)
    m.bone("Tail1", "Root", (0, 0.85, -0.05), (0, 0.45, -0.15), 0.12)
    m.bone("Tail2", "Tail1", (0, 0.45, -0.15), (0, 0.0, -0.35), 0.08)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Arm" + sd, "Root", (s * 0.12, 1.15, 0.0), (s * 0.85, 1.15, 0.0), 0.2)
    leaf, dark, gold = (0.82, 0.70, 0.45), (0.36, 0.22, 0.11), (0.92, 0.70, 0.24)

    def slab(c, d, up, L, W, T, colr, bone, mat=0, lines=True):
        d, up = V3(d, float) / np.linalg.norm(d), V3(up, float)
        up = up - d * (up @ d)
        up /= np.linalg.norm(up)
        w = np.cross(d, up)
        P = [V3(c, float) + d * a * L / 2 + w * b * W / 2 + up * e * T / 2 for a in (-1, 1) for b in (-1, 1) for e in (-1, 1)]
        V, F, Nn = [], [], []
        for q, nn in (((0, 1, 3, 2), -d), ((4, 6, 7, 5), d), ((0, 4, 5, 1), -w), ((2, 3, 7, 6), w), ((0, 2, 6, 4), -up), ((1, 5, 7, 3), up)):
            b = len(V)
            V += [P[i] for i in q]
            Nn += [nn] * 4
            tri = [[b, b + 1, b + 2], [b, b + 2, b + 3]]
            if np.cross(V[b + 1] - V[b], V[b + 2] - V[b]) @ nn < 0:
                tri = [t[::-1] for t in tri]
            F += tri
        m.parts.append([V3(V), V3(F), V3(Nn), np.tile(np.array(colr, float), (len(V), 1)), mat, bone])
        if lines:
            for i in range(3):
                o = V3(c, float) + w * (i - 1) * W * 0.27 + up * (T / 2 + 0.004)
                m.tube([o - d * L * 0.42, o + d * L * 0.42], [0.007, 0.007], dark, 1, bone, 3)
    # lembar-lembar daun mengembang ke kiri dan kanan
    for s, sd in ((1, "L"), (-1, "R")):
        for i in range(9):
            a = -0.75 + i * 0.20
            d = V3([s * np.cos(a), np.sin(a), -0.16 - 0.04 * i])
            c = V3([s * 0.10, 1.18, -0.02 - 0.012 * i]) + d * 0.46
            k = 0.9 + 0.12 * (i % 3)
            slab(c, d, (0, 0.05, 1), 0.92 - 0.03 * abs(i - 4), 0.155, 0.022, tuple(x * k for x in leaf), "Arm" + sd)
            tip = c + d * (0.46 - 0.015 * abs(i - 4))
            m.tube([tip - d * 0.03, tip + d * 0.02], [0.05, 0.02], gold, 1, "Arm" + sd, 6)
    # papan jati berukir di tengah + bingkai emas
    def board(P):
        Q = ax(P)
        d = box(Q, (0, 1.20, 0.05), (0.21, 0.42, 0.085), 0.05)
        d = np.maximum(d, -(np.linalg.norm(P - V3([0, 1.26, 0.20]), axis=-1) - 0.165))
        return d + 0.010 * np.abs(np.sin(P[..., 0] * 40) * np.sin(P[..., 1] * 36))
    m.skin(board, (-0.32, 0.70, -0.12), (0.32, 1.72, 0.24), lambda v, n: lerp(np.tile([0.26, 0.13, 0.07], (len(v), 1)), [0.46, 0.26, 0.13], 0.5 + 0.5 * noise(v * V3([1, 0.3, 1]), 9, 4)), 0.03)
    m.parts[-1][5] = "Head"
    m.tube(ring((0, 1.26, 0.135), (0, 0, 1), 0.185, 20), [0.026] * 21, gold, 1, "Head", 6)
    gear(m, (0, 1.26, 0.09), (0, 0, 1), 0.165, 12, 0.03, BRASS, "Head")
    v, f, n = mesh(lambda P: np.linalg.norm(P - V3([0, 1.26, 0.13]), axis=-1) - 0.10, V3([-0.15, 1.1, 0.0]), V3([0.15, 1.42, 0.28]), 0.03)
    fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
    f = f[:, ::-1] if (fnv * n[f[:, 0]]).sum() < 0 else f
    pup = np.clip((0.045 - np.hypot(v[:, 0], v[:, 1] - 1.26)) * 60, 0, 1)
    m.parts.append([v, f, n, lerp(np.tile(np.array(TIMEGLOW), (len(v), 1)), [0.02, 0.10, 0.12], pup), 2, "Head"])
    for y in (0.80, 1.60):
        m.tube([(-0.24, y, 0.06), (0, y, 0.15), (0.24, y, 0.06)], [0.035, 0.045, 0.035], gold, 1, "Head", 6)
    m.tube([(0, 1.62, 0.06), (0, 1.74, 0.06), (0, 1.88, 0.05)], [0.10, 0.075, 0.004], gold, 1, "Head", 8)
    for a in (-0.6, 0.6):
        m.tube([(0.16 * np.sign(a), 1.62, 0.05), (0.27 * np.sign(a), 1.72, 0.05), (0.24 * np.sign(a), 1.86, 0.03)], [0.045, 0.05, 0.004], gold, 1, "Head", 6)
    # pita ekor bertulis dan uncal
    for i in range(5):
        x = (i - 2) * 0.085
        L = 0.75 - 0.10 * abs(i - 2)
        V, C, F = [], [], []
        for q in range(9):
            u = q / 8
            y = 0.80 - L * u
            z = -0.02 - 0.32 * u * u + 0.05 * np.sin(u * 6 + i)
            for e in (-1, 1):
                V.append((x + e * 0.034 + 0.05 * np.sin(u * 5 + i * 1.3) * u, y, z))
                C.append(np.array((0.55, 0.10, 0.08) if i % 2 == 0 else leaf) * (1 - 0.3 * u) if q % 3 else np.array(gold))
        for q in range(8):
            b = q * 2
            F += [[b, b + 1, b + 2], [b + 1, b + 3, b + 2]]
        m.sheet(V, F, C, "Tail1")
        m.crystal((x + 0.05 * np.sin(5 + i * 1.3), 0.80 - L, -0.34 + 0.05 * np.sin(6 + i)), (0, -1, 0), 0.025, 0.09, TIMEGLOW, "Tail2")
    return m


def pasir():
    """Golem jam pasir: dua gelembung kaca berisi pasir menyala, dijepit rangka batu dan kuningan."""
    m = Mob(0.055)
    sh, el, wr = (0.66, 1.92, 0.02), (0.92, 1.34, 0.05), (0.94, 0.78, 0.28)
    kn, an = (0.32, 0.46, 0.08), (0.34, 0.10, 0.0)
    biped_bones(m, 0.86, (0, 2.10, 0.05), sh, el, wr, 0.26, kn, an, (0, 2.36, 0.12), 0.40, 0.18, 0.18)
    stone = lambda v, n: lerp(lerp(np.tile([0.28, 0.22, 0.14], (len(v), 1)), [0.54, 0.44, 0.29], 0.5 + 0.5 * noise(v, 5, 4)), [0.22, 0.16, 0.10], np.clip((0.04 - np.abs(noise(v, 5.5, 9))) * 24, 0, 1))

    def frame(P):
        Q = ax(P)
        rr = np.hypot(P[..., 0], P[..., 2])
        plate = lambda y, h, r: np.maximum(np.abs(P[..., 1] - y) - h, rr - r) - 0.02
        d = np.minimum(plate(2.06, 0.075, 0.47), plate(0.86, 0.085, 0.43))
        for x, z in ((0.36, 0.20), (0.36, -0.20)):
            d = np.minimum(d, cap(Q, (x, 0.88, z), (x, 2.04, z), 0.045, 0.045) - 0.018 * np.abs(np.sin(P[..., 1] * 16)))
        d = smin(d, box(Q, (0.70, 1.94, 0.02), (0.24, 0.20, 0.25), 0.09), 0.05)
        d = smin(d, union(cap(Q, sh, el, 0.15, 0.115), box(Q, (0.94, 1.02, 0.14), (0.18, 0.29, 0.19), 0.09), box(Q, (0.95, 0.66, 0.30), (0.17, 0.15, 0.19), 0.07), k=0.05), 0.05)
        d = smin(d, union(cap(Q, (0.25, 0.84, 0), kn, 0.17, 0.14), box(Q, (0.33, 0.30, 0.02), (0.17, 0.22, 0.18), 0.08), box(Q, (0.34, 0.085, 0.08), (0.19, 0.09, 0.27), 0.06), k=0.05), 0.05)
        h = union(box(Q, (0, 2.32, 0.10), (0.20, 0.17, 0.19), 0.07), box(Q, (0, 2.40, 0.24), (0.21, 0.045, 0.09), 0.035), k=0.04)
        d = np.minimum(d, h)
        return d + 0.022 * np.abs(noise(P, 6, 4)) + 0.18 * np.clip(0.045 - np.abs(noise(P, 5.5, 9)), 0, 1)
    m.skin(frame, (-1.22, -0.05, -0.60), (1.22, 2.60, 0.70), stone)
    # pasir menyala: kerucut di bawah, sisa di atas, dan aliran tipis
    m.tube([(0, 0.96, 0), (0, 1.02, 0), (0, 1.20, 0), (0, 1.34, 0)], [0.24, 0.265, 0.14, 0.012], (1.0, 0.72, 0.22), 2, "Root", 16)
    m.tube([(0, 1.30, 0), (0, 1.52, 0)], [0.018, 0.018], (1.0, 0.85, 0.40), 2, "Root", 6)
    m.tube([(0, 1.50, 0), (0, 1.62, 0), (0, 1.76, 0), (0, 1.80, 0)], [0.03, 0.15, 0.255, 0.02], (1.0, 0.66, 0.18), 2, "Chest", 16)
    # rusuk kaca kebiruan dan cincin kuningan
    prof = [(0.95, 0.20), (1.02, 0.29), (1.15, 0.305), (1.30, 0.20), (1.43, 0.065), (1.47, 0.06), (1.60, 0.20), (1.75, 0.305), (1.88, 0.29), (1.97, 0.20)]
    for i in range(12):
        a = i / 12 * 2 * np.pi
        m.tube([(r * np.sin(a), y, r * np.cos(a)) for y, r in prof], [0.011] * len(prof), (0.62, 0.86, 0.92), 1, "Chest" if i % 2 else "Root", 4)
    for y, r, t in ((0.96, 0.33, 0.045), (1.45, 0.11, 0.055), (1.96, 0.34, 0.045), (1.15, 0.31, 0.014), (1.75, 0.31, 0.014)):
        m.tube(ring((0, y, 0), (0, 1, 0), r, 20), [t] * 21, BRASS, 1, "Chest" if y > 1.4 else "Root", 6)
    gear(m, (0.96, 1.94, 0.02), (1, 0.1, 0), 0.20, 10, 0.07, BRASS, "Arm?", both=True)
    gear(m, (1.12, 1.02, 0.14), (1, 0, 0), 0.15, 9, 0.06, COPPER, "Fore?", both=True)
    m.tube(ring((0, 2.52, 0.10), (0, 1, 0), 0.17, 14), [0.030] * 15, BRASS, 1, "Head", 6)
    for i in range(6):
        a = i / 6 * 2 * np.pi
        m.tube([(0.17 * np.sin(a), 2.52, 0.10 + 0.17 * np.cos(a)), (0.19 * np.sin(a), 2.66, 0.10 + 0.19 * np.cos(a))], [0.035, 0.004], BRASS, 1, "Head", 5)
    eyes(m, (0.095, 2.325, 0.285), 0.034, (1.0, 0.78, 0.25), "Head")
    return m


def garuda():
    """Garuda tembaga: burung perkasa bersayap bilah logam, berparuh bengkok, bermahkota."""
    m = Mob(0.045)
    sh, el, wr = (0.34, 1.46, 0.06), (0.52, 1.10, 0.0), (0.54, 0.76, 0.24)
    kn, an = (0.24, 0.52, 0.16), (0.22, 0.14, -0.04)
    biped_bones(m, 0.88, (0, 1.56, 0.12), sh, el, wr, 0.16, kn, an, (0, 1.78, 0.28), 0.27, 0.08, 0.11)
    for s, sd in ((1, "L"), (-1, "R")):
        m.bone("Wing" + sd, "Chest", (s * 0.16, 1.46, -0.16), (s * 0.7, 1.9, -0.30), 0.04)
    m.bone("Tail1", "Root", (0, 0.86, -0.16), (0, 0.50, -0.70), 0.08)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.30, 0.05), (0.31, 0.31, 0.25)), ell(Q, (0, 0.98, 0.0), (0.21, 0.24, 0.19)), k=0.12)
        d = smin(d, union(ell(Q, (0.35, 1.46, 0.05), (0.13, 0.13, 0.13)), cap(Q, sh, el, 0.095, 0.070), cap(Q, el, wr, 0.075, 0.055), k=0.05), 0.05)
        d = smin(d, union(cap(Q, (0.15, 0.86, 0), kn, 0.155, 0.095), cap(Q, kn, an, 0.075, 0.050), k=0.04), 0.06)
        d = smin(d, cap(P, (0, 1.50, 0.08), (0, 1.74, 0.16), 0.125, 0.115), 0.06)
        h = union(ell(Q, (0, 1.80, 0.18), (0.145, 0.15, 0.165)), cap(Q, (0.04, 1.87, 0.28), (0.12, 1.90, 0.22), 0.035, 0.03), k=0.04)
        d = smin(d, h, 0.05)
        scale = np.abs(np.sin(P[..., 0] * 26 + np.sin(P[..., 1] * 30) * 0.8) * np.sin(P[..., 1] * 24))
        return d - 0.012 * scale

    def col(v, n):
        c = lerp(np.tile([0.34, 0.16, 0.08], (len(v), 1)), [0.66, 0.36, 0.18], 0.5 + 0.5 * noise(v, 6, 4))
        c = lerp(c, [0.18, 0.46, 0.40], spots(v, 5, 6, 0.2, 0.55) * 0.6)
        return lerp(c, [0.86, 0.62, 0.24], np.clip(v[:, 2] * 5 - 0.6, 0, 1) * np.clip(1.5 - np.abs(v[:, 1] - 1.25) * 3, 0, 1) * 0.7)
    m.skin(body, (-0.72, -0.02, -0.40), (0.72, 2.02, 0.50), col, 0.034)
    gold = (0.92, 0.70, 0.24)
    m.tube(curve((0, 1.82, 0.32), (0, 1.84, 0.50), (0, 1.66, 0.55), 7), np.linspace(0.075, 0.004, 7), gold, 1, "Head", 8)
    m.tube([(0, 1.745, 0.31), (0, 1.72, 0.42)], [0.045, 0.006], (0.70, 0.46, 0.14), 1, "Head", 7)
    m.tube(ring((0, 1.92, 0.15), (0, 1, 0.15), 0.135, 14), [0.024] * 15, gold, 1, "Head", 6)
    for i in range(7):
        a = (i - 3) * 0.5
        p0 = V3([0.13 * np.sin(a), 1.93, 0.14 + 0.13 * np.cos(a)])
        m.tube([p0, p0 + V3([0.01 * np.sin(a), 0.07, 0]), p0 + V3([0.02 * np.sin(a), 0.20 - 0.025 * abs(i - 3), -0.02])], [0.028, 0.032, 0.003], gold, 1, "Head", 5)
    m.crystal((0, 1.95, 0.29), (0, 0.4, 1), 0.030, 0.06, TIMEGLOW, "Head")
    # sayap: dua lapis bilah logam pada tulang berengsel roda gigi
    for s, sd in ((1, "L"), (-1, "R")):
        k = V3([s, 1, 1])
        a0, a1, a2 = V3([0.16, 1.46, -0.16]), V3([0.66, 2.00, -0.30]), V3([1.42, 1.84, -0.42])
        m.tube([a0 * k, a1 * k, a2 * k], [0.060, 0.055, 0.020], COPPER, 1, "Wing" + sd, 7)
        for lay, (n0, L0, L1, wd, c) in enumerate(((13, 0.55, 1.10, 0.075, COPPER), (11, 0.30, 0.55, 0.070, (0.24, 0.50, 0.44)), (9, 0.18, 0.28, 0.060, gold))):
            for i in range(n0):
                t = i / (n0 - 1)
                p = a0 * (1 - t * 2) + a1 * t * 2 if t < 0.5 else a1 * (2 - t * 2) + a2 * (t * 2 - 1)
                L = L0 + (L1 - L0) * t
                d = V3([0.10 + 0.85 * t ** 1.6, -1.0 + 0.55 * t ** 2, -0.18])
                d /= np.linalg.norm(d)
                q = p + V3([0, 0, 0.022 * lay])
                sd2 = V3([0, 0, 1.0])
                w = np.cross(d, sd2)
                w /= np.linalg.norm(w)
                V = [q - w * wd * 0.5, q + w * wd * 0.5, q + d * L * 0.75 - w * wd * 0.62, q + d * L * 0.75 + w * wd * 0.62, q + d * L]
                shade = 0.8 + 0.35 * (i % 2)
                m.sheet([x * k for x in V], [[0, 2, 1], [1, 2, 3], [2, 4, 3]], [np.array(c) * shade] * 2 + [np.array(c) * shade * 1.1] * 2 + [np.array(gold)], "Wing" + sd)
    gear(m, (0.66, 2.00, -0.27), (0, 0, 1), 0.10, 9, 0.05, BRASS, "Wing?", both=True, hub=TIMEGLOW)
    gear(m, (0.24, 1.46, -0.20), (0.3, 0, -1), 0.12, 10, 0.05, BRASS, "Chest", both=True)
    gear(m, (0, 1.36, 0.30), (0, 0.15, 1), 0.10, 10, 0.04, BRASS, "Chest", hub=TIMEGLOW)
    for i in range(7):
        a = (i - 3) * 0.22
        d = V3([np.sin(a), -0.45, -np.cos(a)])
        d /= np.linalg.norm(d)
        p = V3([0.03 * (i - 3), 0.92, -0.14])
        w = V3([np.cos(a), 0, np.sin(a)]) * 0.05
        L = 0.85 - 0.05 * abs(i - 3)
        m.sheet([p - w * 0.7, p + w * 0.7, p + d * L * 0.8 - w * 1.3, p + d * L * 0.8 + w * 1.3, p + d * L], [[0, 2, 1], [1, 2, 3], [2, 4, 3]], [np.array(COPPER)] * 2 + [np.array((0.24, 0.50, 0.44))] * 2 + [np.array(gold)], "Tail1")
    for q in (-0.5, 0, 0.5):
        m.tube([(0.22, 0.10, 0.0), (0.22 + 0.10 * q, 0.06, 0.13), (0.22 + 0.14 * q, 0.01, 0.23)], [0.040, 0.034, 0.004], gold, 1, "Shin?", 6, both=True)
        m.tube([(0.54, 0.74, 0.26), (0.54 + 0.07 * q, 0.67, 0.34), (0.54 + 0.08 * q, 0.57, 0.36)], [0.032, 0.026, 0.004], gold, 1, "Fore?", 5, both=True)
    m.tube([(0.22, 0.10, -0.02), (0.22, 0.02, -0.14)], [0.036, 0.004], gold, 1, "Shin?", 5, both=True)
    eyes(m, (0.095, 1.835, 0.295), 0.028, (1.0, 0.80, 0.20), "Head")
    return m


def buto():
    """Buto Roda: raksasa buncit bertaring dengan mesin roda gigi di perut dan bahu."""
    m = Mob(0.055)
    sh, el, wr = (0.60, 1.62, 0.05), (0.92, 1.18, 0.05), (0.90, 0.76, 0.34)
    kn, an = (0.36, 0.50, 0.14), (0.36, 0.12, 0.0)
    biped_bones(m, 0.88, (0, 1.76, 0.14), sh, el, wr, 0.28, kn, an, (0, 2.06, 0.26), 0.44, 0.16, 0.20)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 1.46, 0.0), (0.52, 0.36, 0.34)), ell(Q, (0, 1.10, 0.14), (0.50, 0.42, 0.46)), k=0.14)
        d = smin(d, ell(Q, (0.20, 1.52, 0.24), (0.22, 0.15, 0.13)), 0.05)
        d = smin(d, union(ell(Q, (0.60, 1.62, 0.03), (0.21, 0.20, 0.20)), cap(Q, sh, el, 0.165, 0.14), cap(Q, el, wr, 0.15, 0.11), k=0.07), 0.07)
        d = smin(d, hand(Q, wr, (0.0, -0.80, 0.45), 0.130, (0.25, 0.42, 0.87), 0.9), 0.03)
        d = smin(d, union(cap(Q, (0.26, 0.86, 0.02), kn, 0.24, 0.18), cap(Q, kn, an, 0.18, 0.13), box(Q, (0.37, 0.08, 0.08), (0.15, 0.09, 0.23), 0.07), k=0.07), 0.08)
        for i in range(4):
            d = smin(d, cap(Q, (0.25 + i * 0.085, 0.060, 0.29 - 0.02 * i), (0.245 + i * 0.092, 0.048, 0.40 - 0.025 * i), 0.050, 0.044), 0.02)
        h = union(ell(Q, (0, 2.02, 0.16), (0.28, 0.28, 0.28)), ell(Q, (0, 1.90, 0.32), (0.21, 0.13, 0.17)), ell(Q, (0, 2.00, 0.46), (0.085, 0.07, 0.08)), cap(Q, (0.04, 2.13, 0.40), (0.22, 2.19, 0.32), 0.05, 0.04), ell(Q, (0.29, 2.02, 0.12), (0.05, 0.10, 0.07)), k=0.04)
        h = np.maximum(h, -ell(Q, (0, 1.87, 0.47), (0.16, 0.040, 0.12)))
        d = smin(d, h, 0.07)
        hole = np.maximum(np.hypot(P[..., 0], P[..., 1] - 1.12) - 0.25, 0.38 - P[..., 2])
        return np.maximum(d, -hole) + 0.012 * np.abs(noise(P, 8, 4))

    def col(v, n):
        c = lerp(np.tile([0.17, 0.065, 0.055], (len(v), 1)), [0.34, 0.14, 0.10], 0.5 + 0.5 * noise(v, 4, 4))
        c = lerp(c, [0.52, 0.28, 0.18], np.clip(v[:, 2] * 3 - 0.6, 0, 1) * np.clip(1.4 - np.abs(v[:, 1] - 1.15) * 2.4, 0, 1) * 0.6)
        c = lerp(c, [0.10, 0.07, 0.06], np.clip((v[:, 1] - 2.14) * 8, 0, 1) * np.clip(1 - (v[:, 2] - 0.1) * 3, 0, 1))
        return lerp(c, [0.12, 0.08, 0.07], (np.hypot(v[:, 0], v[:, 1] - 1.12) < 0.255) * (v[:, 2] > 0.33) * 0.8)
    m.skin(body, (-1.18, -0.05, -0.55), (1.18, 2.42, 0.85), col)
    gold = (0.92, 0.70, 0.24)
    # mesin perut
    m.tube(ring((0, 1.12, 0.56), (0, 0, 1), 0.27, 22), [0.045] * 23, BRASS, 1, "Root", 7)
    gear(m, (0.07, 1.20, 0.47), (0, 0, 1), 0.155, 11, 0.06, BRASS, "Root", hub=TIMEGLOW)
    gear(m, (-0.11, 1.03, 0.50), (0, 0, 1), 0.120, 9, 0.06, COPPER, "Root", hub=(1.0, 0.75, 0.25))
    gear(m, (0.13, 0.98, 0.49), (0, 0, 1), 0.085, 8, 0.05, (0.60, 0.58, 0.54), "Root")
    gear(m, (0.66, 1.76, 0.02), (0.8, 1, 0), 0.24, 11, 0.09, COPPER, "Arm?", both=True)
    gear(m, (1.02, 1.18, 0.05), (1, 0, 0), 0.15, 9, 0.07, BRASS, "Fore?", both=True)
    for i in range(3):
        m.tube([(0.16 + i * 0.13, 1.68 - i * 0.05, -0.28), (0.17 + i * 0.14, 1.96 - i * 0.10, -0.40), (0.17 + i * 0.14, 2.10 - i * 0.12, -0.42)], [0.055, 0.050, 0.065], COPPER, 1, "Chest", 8, both=True)
    # taring, rambut gimbal, anting, sabuk, cawat
    white = (0.90, 0.84, 0.70)
    m.tube(curve((0.13, 1.85, 0.45), (0.17, 1.97, 0.54), (0.15, 2.09, 0.52), 6), np.linspace(0.042, 0.004, 6), white, 1, "Head", 7, both=True)
    m.tube(curve((0.07, 1.90, 0.49), (0.08, 1.82, 0.54), (0.08, 1.75, 0.53), 5), np.linspace(0.030, 0.004, 5), white, 1, "Head", 6, both=True)
    rng = np.random.default_rng(6)
    for i in range(30):
        a = rng.uniform(0.9, 5.4)
        p0 = V3([0.24 * np.sin(a), 2.16 + rng.uniform(-0.05, 0.10), 0.12 + 0.24 * np.cos(a)])
        o = V3([np.sin(a), 0, np.cos(a)])
        L = rng.uniform(0.35, 0.65)
        m.tube([p0, p0 + o * 0.12 + V3([0, 0.04, 0]), p0 + o * 0.17 - V3([0, L * 0.5, 0]), p0 + o * 0.13 - V3([0, L, 0])], [0.055, 0.050, 0.042, 0.008], (0.10, 0.07, 0.06) if i % 4 else (0.40, 0.10, 0.07), 1, "Head" if i % 2 else "Chest", 5)
    m.tube(ring((0, 2.20, 0.15), (0, 1, 0.1), 0.275, 18), [0.034] * 19, gold, 1, "Head", 6)
    for i in range(5):
        a = (i - 2) * 0.42
        p0 = V3([0.27 * np.sin(a), 2.22, 0.15 + 0.27 * np.cos(a)])
        m.tube([p0, p0 + V3([0, 0.08, 0.01]), p0 + V3([0, 0.21 - 0.03 * abs(i - 2), 0])], [0.050, 0.055, 0.004], gold, 1, "Head", 5)
    m.tube(ring((0, 1.70, 0.08), (0, 1, 0.15), 0.36, 18, 0.32), [0.050] * 19, gold, 1, "Chest", 6)
    m.tube(ring((0, 0.80, 0.07), (0, 1, 0), 0.46, 22, 0.41), [0.060] * 23, BRASS, 1, "Root", 7)
    V = [(-0.20, 0.80, 0.50), (0.20, 0.80, 0.50), (-0.24, 0.46, 0.48), (0.24, 0.46, 0.48), (0, 0.24, 0.43)]
    m.sheet(V, [[0, 2, 1], [1, 2, 3], [2, 4, 3]], np.array([[0.12, 0.30, 0.34], [0.12, 0.30, 0.34], [0.18, 0.42, 0.44], [0.18, 0.42, 0.44], [0.85, 0.65, 0.25]]), "Root")
    m.sheet([(x, y, -0.36 - (0.80 - y) * 0.15) for x, y, _ in V], [[0, 1, 2], [1, 3, 2], [2, 3, 4]], np.array([[0.12, 0.30, 0.34]] * 5), "Root")
    m.tube([(0.90, 0.96, 0.22), (0.895, 0.86, 0.28)], [0.150, 0.145], gold, 1, "Fore?", 10, both=True)
    for s in (1, -1):
        a = V3([s * 0.115, 2.08, 0.40])
        v, f, n = mesh(lambda P: np.linalg.norm(P - a, axis=-1) - 0.068, a - 0.11, a + 0.11, 0.03)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        f = f[:, ::-1] if (fnv * n[f[:, 0]]).sum() < 0 else f
        m.parts.append([v, f, n, np.tile(np.array([0.92, 0.86, 0.60]), (len(v), 1)), 1, "Head"])
    eyes(m, (0.118, 2.075, 0.455), 0.028, (1.0, 0.30, 0.08), "Head")
    return m


def kala():
    """Batara Kala, Penelan Waktu: raja raksasa bermahkota dengan jam semesta berputar di punggungnya."""
    m = Mob(0.06)
    sh, el, wr = (0.66, 2.60, 0.02), (1.06, 2.06, 0.06), (1.10, 1.52, 0.46)
    kn, an = (0.34, 0.85, 0.14), (0.34, 0.16, 0.0)
    biped_bones(m, 1.48, (0, 2.80, 0.10), sh, el, wr, 0.27, kn, an, (0, 3.14, 0.24), 0.42, 0.16, 0.20)
    gold = (0.94, 0.72, 0.26)

    def body(P):
        Q = ax(P)
        d = union(ell(Q, (0, 2.38, 0.0), (0.58, 0.46, 0.36)), ell(Q, (0, 1.84, 0.06), (0.42, 0.42, 0.34)), k=0.14)
        d = smin(d, ell(Q, (0.23, 2.50, 0.24), (0.27, 0.18, 0.15)), 0.05)
        for y in (2.12, 1.94, 1.76):
            d = smin(d, ell(Q, (0.11, y, 0.33), (0.11, 0.08, 0.06)), 0.03)
        d = smin(d, union(ell(Q, (0.68, 2.62, 0.0), (0.25, 0.23, 0.24)), cap(Q, sh, el, 0.19, 0.15), cap(Q, el, wr, 0.165, 0.11), ell(Q, (1.10, 1.42, 0.52), (0.13, 0.14, 0.15)), k=0.07), 0.07)
        d = smin(d, union(cap(Q, (0.25, 1.46, 0.0), kn, 0.25, 0.18), cap(Q, kn, an, 0.18, 0.12), box(Q, (0.36, 0.09, 0.14), (0.17, 0.10, 0.32), 0.07), k=0.07), 0.08)
        d = smin(d, cap(P, (0, 2.70, 0.04), (0, 2.98, 0.12), 0.20, 0.18), 0.08)
        h = union(ell(Q, (0, 3.12, 0.12), (0.29, 0.30, 0.29)), ell(Q, (0, 2.96, 0.27), (0.23, 0.17, 0.20)), ell(Q, (0, 3.08, 0.43), (0.09, 0.075, 0.09)), cap(Q, (0.04, 3.23, 0.37), (0.24, 3.30, 0.28), 0.055, 0.045), k=0.045)
        h = np.maximum(h, -ell(Q, (0, 2.93, 0.44), (0.18, 0.075, 0.16)))
        d = smin(d, h, 0.07)
        crack = np.clip(0.04 - np.abs(noise(P, 3.4, 9)), 0, 1)
        return d + 0.012 * np.abs(noise(P, 8, 4)) + 0.20 * crack

    def col(v, n):
        c = lerp(np.tile([0.09, 0.11, 0.17], (len(v), 1)), [0.21, 0.24, 0.34], 0.5 + 0.5 * noise(v, 4, 4))
        c = lerp(c, [0.40, 0.42, 0.50], np.clip(v[:, 2] * 3 - 0.6, 0, 1) * np.clip(1.4 - np.abs(v[:, 1] - 2.1) * 1.8, 0, 1) * 0.4)
        return lerp(c, TIMEGLOW, np.clip((0.028 - np.abs(noise(v, 3.4, 9))) * 40, 0, 1))
    m.skin(body, (-1.42, -0.05, -0.55), (1.42, 3.55, 0.85), col)
    white = (0.94, 0.88, 0.72)
    m.tube(curve((0.17, 2.90, 0.42), (0.25, 3.03, 0.56), (0.24, 3.24, 0.52), 7), np.linspace(0.060, 0.005, 7), white, 1, "Head", 8, both=True)
    m.tube(curve((0.10, 3.00, 0.47), (0.12, 2.86, 0.56), (0.12, 2.72, 0.54), 6), np.linspace(0.045, 0.004, 6), white, 1, "Head", 7, both=True)
    for i in range(3):
        m.tube([(0.02 + i * 0.045, 2.995, 0.50 - i * 0.01), (0.02 + i * 0.045, 2.945, 0.51 - i * 0.01)], [0.022, 0.012], white, 1, "Head", 5, both=True)
        m.tube([(0.02 + i * 0.045, 2.865, 0.49 - i * 0.01), (0.02 + i * 0.045, 2.915, 0.50 - i * 0.01)], [0.022, 0.010], white, 1, "Head", 5, both=True)
    m.skin(lambda P: ell(P, (0, 2.93, 0.30), (0.15, 0.07, 0.12)), (-0.22, 2.8, 0.1), (0.22, 3.05, 0.5), lambda v, n: np.tile(np.array([0.30, 1.0, 0.92]), (len(v), 1)), 0.04)
    m.parts[-1][4] = 2
    m.parts[-1][5] = "Head"
    for s in (1, -1):
        a = V3([s * 0.125, 3.17, 0.36])
        v, f, n = mesh(lambda P: np.linalg.norm(P - a, axis=-1) - 0.080, a - 0.13, a + 0.13, 0.034)
        fnv = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        f = f[:, ::-1] if (fnv * n[f[:, 0]]).sum() < 0 else f
        m.parts.append([v, f, n, np.tile(np.array([0.95, 0.90, 0.66]), (len(v), 1)), 1, "Head"])
    eyes(m, (0.130, 3.165, 0.425), 0.036, (1.0, 0.24, 0.06), "Head")
    # rambut api hitam ke belakang
    rng = np.random.default_rng(12)
    for i in range(40):
        a = rng.uniform(1.0, 5.3)
        p0 = V3([0.27 * np.sin(a), 3.22 + rng.uniform(-0.1, 0.12), 0.10 + 0.27 * np.cos(a)])
        o = V3([np.sin(a), 0, np.cos(a) - 0.4])
        L = rng.uniform(0.5, 1.0)
        m.tube([p0, p0 + o * 0.16 + V3([0, 0.03, 0]), p0 + o * 0.28 - V3([0, L * 0.5, 0]), p0 + o * 0.22 - V3([0, L, 0])], [0.075, 0.068, 0.055, 0.006], (0.07, 0.06, 0.09) if i % 5 else (0.16, 0.42, 0.44), 1, "Head" if i % 2 else "Chest", 5)
    # makuta susun
    for y, r, t in ((3.34, 0.30, 0.055), (3.46, 0.26, 0.046), (3.58, 0.205, 0.040), (3.70, 0.145, 0.034)):
        m.tube(ring((0, y, 0.10), (0, 1, 0), r, 20), [t] * 21, gold, 1, "Head", 6)
    m.tube([(0, 3.30, 0.10), (0, 3.48, 0.10), (0, 3.70, 0.10), (0, 3.92, 0.10), (0, 4.14, 0.10)], [0.275, 0.235, 0.150, 0.070, 0.004], (0.10, 0.30, 0.34), 1, "Head", 14)
    for i in range(11):
        a = (i - 5) * 0.38
        p0 = V3([0.305 * np.sin(a), 3.36, 0.10 + 0.305 * np.cos(a)])
        h = 0.36 - 0.03 * abs(i - 5)
        m.tube([p0, p0 + V3([np.sin(a) * 0.05, h * 0.5, np.cos(a) * 0.05]), p0 + V3([np.sin(a) * 0.02, h, 0])], [0.055, 0.062, 0.004], gold, 1, "Head", 5)
    m.crystal((0, 3.42, 0.40), (0, 0.15, 1), 0.065, 0.10, TIMEGLOW, "Head")
    # jam semesta di punggung: cincin angka, jarum, dan roda gigi
    C = V3([0, 2.62, -0.50])
    for r, t, c in ((1.36, 0.060, gold), (1.12, 0.035, COPPER), (0.52, 0.045, gold)):
        m.tube(ring(C, (0, 0, 1), r, 40), [t] * 41, c, 1, "Chest", 6)
    gear(m, C + V3([0, 0, -0.06]), (0, 0, 1), 1.52, 24, 0.07, (0.40, 0.27, 0.12), "Chest")
    for i in range(12):
        a = i / 12 * 2 * np.pi
        o = V3([np.sin(a), np.cos(a), 0])
        big = i % 3 == 0
        m.tube([C + o * 1.16, C + o * (1.33 if big else 1.27)], [0.055 if big else 0.032, 0.045 if big else 0.026], TIMEGLOW, 2, "Chest", 5)
        sw = V3([np.cos(a), -np.sin(a), 0]) * 0.10
        m.tube([C + o * 1.44, C + o * 1.60 + sw, C + o * (1.88 if big else 1.74)], [0.085, 0.080, 0.005], gold if big else (0.16, 0.42, 0.44), 1, "Chest", 5)
    for a, L, t in ((0.55, 1.05, 0.045), (-1.15, 0.80, 0.060)):
        o = V3([np.sin(a), np.cos(a), 0])
        m.tube([C + V3([0, 0, 0.05]) - o * 0.15, C + V3([0, 0, 0.05]) + o * L * 0.75, C + V3([0, 0, 0.05]) + o * L], [t, t, 0.005], (1.0, 0.86, 0.45), 2, "Chest", 5)
    gear(m, C + V3([0.78, -0.62, 0.04]), (0, 0, 1), 0.30, 12, 0.06, BRASS, "Chest", both=False)
    gear(m, C + V3([-0.80, -0.55, 0.04]), (0, 0, 1), 0.24, 10, 0.06, COPPER, "Chest", both=False)
    # perhiasan: kalung, kelat bahu, gelang, sabuk roda gigi
    m.tube(ring((0, 2.74, 0.06), (0, 1, 0.2), 0.40, 20, 0.34), [0.065] * 21, gold, 1, "Chest", 7)
    for i in range(5):
        a = (i - 2) * 0.42
        p0 = V3([0.42 * np.sin(a), 2.70 - 0.05 * np.cos(a), 0.06 + 0.36 * np.cos(a)])
        m.tube([p0, p0 + V3([0.02 * np.sin(a), -0.10, 0.03]), p0 + V3([0.02 * np.sin(a), -0.24, 0.04])], [0.060, 0.070, 0.006], gold if i % 2 == 0 else (0.16, 0.50, 0.52), 1, "Chest", 6)
    m.tube([(0.86, 2.36, 0.03), (0.92, 2.26, 0.04)], [0.205, 0.198], gold, 1, "Arm?", 11, both=True)
    gear(m, (0.80, 2.72, 0.0), (0.8, 1, 0), 0.30, 12, 0.10, BRASS, "Arm?", both=True, hub=TIMEGLOW)
    m.tube([(1.08, 1.80, 0.30), (1.09, 1.66, 0.38)], [0.160, 0.150], gold, 1, "Fore?", 11, both=True)
    m.tube(ring((0, 1.52, 0.05), (0, 1, 0), 0.44, 22, 0.38), [0.080] * 23, gold, 1, "Root", 7)
    gear(m, (0, 1.52, 0.44), (0, 0, 1), 0.21, 12, 0.07, BRASS, "Root", hub=TIMEGLOW)
    m.tube([(0.36, 0.52, 0.06), (0.36, 0.40, 0.05)], [0.175, 0.165], gold, 1, "Shin?", 11, both=True)
    # dodot berlapis
    N = 36
    for lay, (y1, r1, c0, c1, ce) in enumerate(((0.62, 0.66, (0.07, 0.20, 0.24), (0.10, 0.30, 0.34), gold), (0.98, 0.58, (0.36, 0.10, 0.08), (0.50, 0.16, 0.10), gold))):
        V, Cc, F = [], [], []
        for i in range(N + 1):
            a = i / N * 2 * np.pi
            for q, u in enumerate((0, 0.35, 0.7, 1.0)):
                r = 0.40 + (r1 - 0.40) * u ** 0.8 + 0.035 * u * np.sin(a * 9 + lay)
                dip = -0.22 * max(np.cos(a), 0) ** 6 * u
                V.append((r * np.sin(a), 1.52 + (y1 - 1.52) * u + dip + (0.05 * np.sin(a * 18) if q == 3 else 0), r * np.cos(a) * 0.92 + 0.03))
                Cc.append(np.array(c0) * (1 - u) + np.array(c1) * u if q < 3 else np.array(ce))
        for i in range(N):
            for q in range(3):
                b = i * 4 + q
                F += [[b, b + 1, b + 4], [b + 1, b + 5, b + 4]]
        m.sheet(V, F, Cc, "Root")
    for f in range(4):
        x = 1.03 + f * 0.05
        m.tube([(x, 1.40, 0.58), (x + 0.01, 1.30, 0.66), (x + 0.01, 1.20, 0.66)], [0.045, 0.036, 0.005], (0.10, 0.10, 0.12), 1, "Fore?", 5, both=True)
    return m


ALL = {f.__name__: f for f in (bull, toad, lizard, scorpion, spider, taurus, nepenthes, wisp, gargoyle, golem, nerius, crab, jelly, turtle, sahagin, serpent, thalassa, komodo, banaspati, arwah, dwarapala, magma, malvegar, wayang, lontar, pasir, garuda, buto, kala)}
NAMES = {"golem": "ice_golem", "hornet": "hornet2"}   # golem.glb dan hornet.glb dipakai boss Floor 1 (boss_rig.gd)

BACK, DOWN = sculpt.back_flow, sculpt.down_flow


def shell(P, n):
    """Kura-kura: cangkang bertulang di atas, kulit bersisik di kaki dan kepala."""
    f = np.clip((P[:, 1] - 0.78) * 9, 0, 1) * np.clip((0.95 - P[:, 2]) * 8, 0, 1)
    return [(f, "bone", 2.2), (1 - f, "scale", 0.8)]


def _st(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


FURF = {
    "spider": lambda v: 0.45 + 0.55 * _st(-0.2, -0.5, v[:, 2]),
}
## nama berkas -> butiran kulit, butiran tanduk/tabung, arah bulu, jumlah segitiga, [butiran tiap bagian SDF menurut urutan]
CONF = {
    "toad": ["wet", "horn", BACK, 8000], "lizard": [("scale", 1.0), "horn", BACK, 9000],
    "spider": [("fur", 0.8), ("fur", 0.45), BACK, 9500],
    "nepenthes": ["leaf", "horn", DOWN, 9000], "wisp": ["bark", "bark", DOWN, 6000, ("bark", 0.6)], "gargoyle": ["stone", "horn", DOWN, 10000],
    "ice_golem": [("stone", 1.2), "horn", DOWN, 10000], "nerius": [("bark", 1.5), "bark", DOWN, 12000],
    "crab": ["chitin", "chitin", BACK, 9500], "jelly": ["wet", "wet", DOWN, 7000], "turtle": ["scale", "horn", BACK, 9500, shell],
    "sahagin": [("scale", 0.6), "horn", DOWN, 9500], "serpent": [("scale", 0.9), "horn", DOWN, 9500], "thalassa": [("scale", 0.8), "horn", DOWN, 15000, None, "bone", ("scale", 1.0)],
    "komodo": [("scale", 1.0), "horn", BACK, 10000], "banaspati": ["bone", "bone", DOWN, 8000], "arwah": ["cloth", "bone", DOWN, 9000, "cloth", "bone"],
    "dwarapala": [("stone", 0.9), "stone", DOWN, 11000], "magma": [("stone", 1.3), "stone", DOWN, 11000], "malvegar": ["skin", "metal", DOWN, 14000, "stone", "bone"],
    "wayang": [("skin", 0.6), "metal", DOWN, 11000], "lontar": [("bark", 0.5), "metal", DOWN, 9000], "pasir": [("stone", 1.0), "metal", DOWN, 11000],
    "garuda": ["feather", "metal", DOWN, 12000], "buto": ["skin", "metal", DOWN, 12000], "kala": [("skin", 1.3), "metal", DOWN, 15000],
}

if __name__ == "__main__":
    import mobs_f1
    ALL.update(mobs_f1.ALL)
    out = sys.argv[1]
    if out.rstrip("/").endswith("creatures"):       # tunggangan dan pet: make_mobs.py godot/creatures [horse pony unicorn pegasus fox]
        for n in (sys.argv[2:] or mobs_f1.BEASTS):
            mobs_f1.BEASTS[n]().save(os.path.join(out, "r_" + n + ".glb"))
        sys.exit()
    for n in (sys.argv[2:] or ALL):
        ALL[n]().save(os.path.join(out, NAMES.get(n, n) + ".glb"))
