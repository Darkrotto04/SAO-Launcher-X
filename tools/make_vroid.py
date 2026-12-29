#!/usr/bin/env python3
"""Ubah model contoh VRoid (VRM 0.x, CC0) menjadi GLB ringan untuk SAO World 3D.

Keluaran (folder tujuan):
  body_<m|f>.glb, body_<m|f>_robe.glb   wajah + badan, 1 skin, rangka J_Bip saja, blend shape terpilih
  hair_<gaya>.glb                       rambut diam relatif ke tulang kepala (1 permukaan)
  ears_cat.glb                          telinga Beastkin
Semua model diputar 180 derajat agar menghadap +Z seperti model KayKit. Tekstur diperkecil; tekstur
rambut dan iris dijadikan abu-abu ternormalisasi supaya shader bisa memberi warna apa pun.
"""
import io
import json
import math
import os
import random
import struct
import sys

import numpy as np
from PIL import Image

CT = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}
FLIP = np.array([-1.0, 1.0, -1.0], np.float32)

# blend shape VRoid yang dipakai (nama pendek = akhiran nama asli setelah "Fcl_")
SHAPES = ["BRW_Angry", "BRW_Fun", "BRW_Joy", "BRW_Sorrow", "BRW_Surprised",
          "EYE_Angry", "EYE_Close", "EYE_Joy", "EYE_Sorrow", "EYE_Surprised",
          "MTH_Up", "MTH_Down", "MTH_Angry", "MTH_Fun", "MTH_Joy", "MTH_Sorrow", "MTH_Surprised", "MTH_A"]
# blend shape buatan sendiri: bentuk mata & wajah
CUSTOM = ["SAO_EyeTilt", "SAO_EyeBig", "SAO_FaceSlim", "SAO_FaceRound"]


class Vrm:
    def __init__(self, path):
        d = open(path, "rb").read()
        n = struct.unpack("<I", d[12:16])[0]
        self.j = json.loads(d[20:20 + n])
        self.b = d[28 + n:]
        lic = self.j["extensions"]["VRM"]["meta"].get("licenseName")
        if lic != "CC0":
            raise SystemExit("%s: lisensi bukan CC0 (%s)" % (path, lic))
        self.nodes = self.j["nodes"]
        self.par = {c: i for i, x in enumerate(self.nodes) for c in x.get("children", [])}
        self.names = [x.get("name", "") for x in self.nodes]

    def acc(self, i):
        a = self.j["accessors"][i]
        v = self.j["bufferViews"][a["bufferView"]]
        o = v.get("byteOffset", 0) + a.get("byteOffset", 0)
        t = np.dtype(CT[a["componentType"]])
        c = NC[a["type"]]
        st = v.get("byteStride", 0) or c * t.itemsize
        r = np.ndarray((a["count"], c), t, self.b, o, (st, t.itemsize)).copy()
        return r[:, 0] if c == 1 else r

    def pos(self, i):
        p = np.zeros(3)
        while i is not None:
            p += np.array(self.nodes[i].get("translation", [0, 0, 0]))
            i = self.par.get(i)
        return p

    def mesh(self, prefix):
        return next(m for m in self.j["meshes"] if m["name"].startswith(prefix))

    def skin_of(self, prefix):
        for x in self.nodes:
            if x.get("name", "").startswith(prefix) and "skin" in x:
                return self.j["skins"][x["skin"]]["joints"]
        raise KeyError(prefix)

    def image(self, mat):
        t = self.j["materials"][mat]["pbrMetallicRoughness"].get("baseColorTexture")
        if t is None:
            return None
        im = self.j["images"][self.j["textures"][t["index"]]["source"]]
        v = self.j["bufferViews"][im["bufferView"]]
        o = v.get("byteOffset", 0)
        return Image.open(io.BytesIO(self.b[o:o + v["byteLength"]])).convert("RGBA")


class Glb:
    def __init__(self):
        self.bin = bytearray()
        self.j = {"asset": {"version": "2.0", "generator": "SAO make_vroid.py"}, "scene": 0, "scenes": [{"nodes": []}],
                  "nodes": [], "meshes": [], "materials": [], "textures": [], "images": [], "samplers": [{"magFilter": 9729, "minFilter": 9987}],
                  "accessors": [], "bufferViews": []}

    def view(self, data):
        while len(self.bin) % 4:
            self.bin.append(0)
        self.j["bufferViews"].append({"buffer": 0, "byteOffset": len(self.bin), "byteLength": len(data)})
        self.bin += data
        return len(self.j["bufferViews"]) - 1

    def accessor(self, arr, typ, mm=False):
        arr = np.ascontiguousarray(arr)
        ct = {np.dtype(np.float32): 5126, np.dtype(np.uint32): 5125, np.dtype(np.uint16): 5123, np.dtype(np.uint8): 5121}[arr.dtype]
        a = {"bufferView": self.view(arr.tobytes()), "componentType": ct, "count": len(arr), "type": typ}
        if mm:
            a["min"] = [float(x) for x in arr.min(0)]
            a["max"] = [float(x) for x in arr.max(0)]
        self.j["accessors"].append(a)
        return len(self.j["accessors"]) - 1

    def material(self, name, img, alpha=False, double=True):
        b = io.BytesIO()
        if alpha:
            img.save(b, "PNG", optimize=True)
            mime = "image/png"
        else:
            img.convert("RGB").save(b, "JPEG", quality=90)
            mime = "image/jpeg"
        self.j["images"].append({"bufferView": self.view(b.getvalue()), "mimeType": mime, "name": name})
        self.j["textures"].append({"source": len(self.j["images"]) - 1, "sampler": 0})
        m = {"name": name, "doubleSided": double, "pbrMetallicRoughness": {
            "baseColorTexture": {"index": len(self.j["textures"]) - 1}, "metallicFactor": 0.0, "roughnessFactor": 0.9}}
        if alpha:
            m["alphaMode"] = "MASK"
        self.j["materials"].append(m)
        return len(self.j["materials"]) - 1

    def prim(self, p, mat):
        at = {"POSITION": self.accessor(p["pos"].astype(np.float32), "VEC3", True),
              "NORMAL": self.accessor(p["nrm"].astype(np.float32), "VEC3"),
              "TEXCOORD_0": self.accessor(p["uv"].astype(np.float32), "VEC2")}
        if "joints" in p:
            at["JOINTS_0"] = self.accessor(p["joints"].astype(np.uint8), "VEC4")
            at["WEIGHTS_0"] = self.accessor(p["weights"].astype(np.float32), "VEC4")
        idx = p["idx"]
        out = {"attributes": at, "indices": self.accessor(idx.astype(np.uint16 if len(p["pos"]) < 65535 else np.uint32), "SCALAR"), "material": mat}
        if p.get("morphs"):
            out["targets"] = [{"POSITION": self.accessor(m.astype(np.float32), "VEC3", True)} for m in p["morphs"]]
        return out

    def save(self, path):
        self.j["buffers"] = [{"byteLength": len(self.bin)}]
        js = json.dumps(self.j, separators=(",", ":")).encode()
        js += b" " * (-len(js) % 4)
        bn = bytes(self.bin) + b"\0" * (-len(self.bin) % 4)
        with open(path, "wb") as f:
            f.write(struct.pack("<III", 0x46546C67, 2, 28 + len(js) + len(bn)))
            f.write(struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(bn), 0x004E4942) + bn)
        print("  %s %d KB" % (os.path.basename(path), os.path.getsize(path) // 1024))


def shrink(img, size):
    return img.resize((size, size), Image.LANCZOS) if max(img.size) > size else img


def gray(img, pct=97.0, lift=0.0):
    """Abu-abu ternormalisasi (piksel terang = 1), alpha tetap."""
    a = np.asarray(img).astype(np.float32) / 255.0
    l = a[..., :3] @ np.array([0.299, 0.587, 0.114], np.float32)
    ok = a[..., 3] > 0.5
    top = np.percentile(l[ok], pct) if ok.any() else 1.0
    l = np.clip(l / max(top, 0.05), 0, 1) * (1 - lift) + lift
    out = np.stack([l, l, l, a[..., 3]], -1)
    return Image.fromarray((out * 255).astype(np.uint8), "RGBA")


def take(v, p, morph_idx=None):
    """Satu primitive dipadatkan (hanya vertex yang dipakai), diputar menghadap +Z."""
    idx = v.acc(p["indices"]).astype(np.int64)
    u, inv = np.unique(idx, return_inverse=True)
    at = p["attributes"]
    o = {"pos": v.acc(at["POSITION"])[u] * FLIP, "nrm": v.acc(at["NORMAL"])[u] * FLIP, "uv": v.acc(at["TEXCOORD_0"])[u], "idx": inv.reshape(-1)}
    if "JOINTS_0" in at:
        o["j"] = v.acc(at["JOINTS_0"])[u].astype(np.int64)
        o["w"] = v.acc(at["WEIGHTS_0"])[u].astype(np.float32)
    if morph_idx is not None:
        o["morphs"] = [v.acc(p["targets"][k]["POSITION"])[u] * FLIP for k in morph_idx]
    return o


def cat(ps):
    n = 0
    out = {k: [] for k in ps[0]}
    for p in ps:
        for k in out:
            out[k].append(p[k] + n if k == "idx" else p[k])
        n += len(p["pos"])
    return {k: np.concatenate(x) for k, x in out.items()}


def bump(d, r):
    return np.clip(1 - d / r, 0, 1) ** 2 * (3 - 2 * np.clip(1 - d / r, 0, 1))


def custom_morphs(pos, eye, head):
    """Bentuk mata (miring, besar) dan wajah (tirus, bulat) dari posisi vertex."""
    q = pos - head
    tilt = np.zeros_like(q)
    big = np.zeros_like(q)
    for s in (-1.0, 1.0):
        c = np.array([abs(eye[0]) * s * 1.85, eye[1], q[:, 2].max()])
        dx, dy = q[:, 0] - c[0], q[:, 1] - c[1]
        side = (q[:, 0] * s) > 0
        d = np.sqrt((dx / 1.25) ** 2 + dy ** 2)
        k = bump(d, 0.062) * side * (q[:, 2] > 0.03)
        tilt[:, 1] += k * (dx * s) * 0.42
        big[:, 0] += k * dx * 0.10
        big[:, 1] += k * dy * 0.26
    lower = np.clip((0.055 - q[:, 1]) / 0.09, 0, 1) * np.clip((q[:, 2] + 0.03) / 0.05, 0, 1)
    slim = np.zeros_like(q)
    slim[:, 0] = -q[:, 0] * lower * 0.16
    slim[:, 1] = -np.clip((0.0 - q[:, 1]) / 0.045, 0, 1) * np.clip(q[:, 2] / 0.05, 0, 1) * 0.006
    rnd = np.zeros_like(q)
    rnd[:, 0] = q[:, 0] * np.clip((0.06 - q[:, 1]) / 0.07, 0, 1) * np.clip((q[:, 2] + 0.03) / 0.05, 0, 1) * 0.10
    rnd[:, 1] = np.clip((0.0 - q[:, 1]) / 0.045, 0, 1) * np.clip(q[:, 2] / 0.05, 0, 1) * 0.007
    return [tilt, big, slim, rnd]


FACE_NAMES = [("FaceBrow", "Brow"), ("FaceMouth", "Mouth"), ("EyeIris", "Iris"), ("EyeHighlight", "Highlight"), ("EyeWhite", "White"),
              ("FaceEyelash", "Lash"), ("FaceEyeline", "Line"), ("Face_00_SKIN", "FaceSkin")]
BODY_NAMES = [("Body_00_SKIN", "BodySkin"), ("Tops", "Tops"), ("Bottoms", "Bottoms"), ("Shoes", "Shoes"), ("HairBack", "HairBack")]


def key_of(name, table):
    for a, b in table:
        if a in name:
            return b
    return None


def make_body(v, out, hair_from=None):
    bip = [i for i, n in enumerate(v.names) if n.startswith("J_Bip") and not n.endswith("_end")]
    order = {n: k for k, n in enumerate(bip)}
    g = Glb()
    head_i = v.names.index("J_Bip_C_Head")
    head = v.pos(head_i) * FLIP
    eye = (v.pos(v.names.index("J_Adj_L_FaceEye")) - v.pos(head_i)) * FLIP

    def ancestor(i):
        while i not in order:
            if i not in v.par:
                return head_i     # bobot nol / tulang akar
            i = v.par[i]
        return i

    def reskin(p, joints, legs):
        """Bobot tulang sekunder (rok, dada, tudung) dipindah ke tulang J_Bip."""
        J, W = p.pop("j"), p.pop("w")
        n = len(J)
        dense = np.zeros((n, len(bip)), np.float32)
        for c in range(4):
            for jn in np.unique(J[:, c]):
                m = J[:, c] == jn
                node = joints[jn]
                nm = v.names[node]
                if "Skirt" in nm and legs:
                    leg = order[v.names.index("J_Bip_%s_UpperLeg" % ("L" if "_L_" in nm else "R"))]
                    hip = order[v.names.index("J_Bip_C_Hips")]
                    depth = np.clip((v.pos(v.names.index("J_Bip_C_Hips"))[1] + 0.02 - p["pos"][m, 1]) / 0.35, 0, 1) * 0.62
                    dense[np.where(m)[0], leg] += W[m, c] * depth
                    dense[np.where(m)[0], hip] += W[m, c] * (1 - depth)
                else:
                    dense[np.where(m)[0], order[ancestor(node)]] += W[m, c]
        top = np.argsort(-dense, axis=1)[:, :4]
        w = np.take_along_axis(dense, top, 1)
        w /= np.maximum(w.sum(1, keepdims=True), 1e-6)
        p["joints"], p["weights"] = top, w
        return p

    # rangka
    for i in bip:
        g.j["nodes"].append({"name": v.names[i], "translation": [float(x) for x in np.array(v.nodes[i].get("translation", [0, 0, 0])) * FLIP]})
    for i in bip:
        ch = [order[c] for c in v.nodes[i].get("children", []) if c in order]
        if ch:
            g.j["nodes"][order[i]]["children"] = ch
    root = order[v.names.index("J_Bip_C_Hips")]
    ibm = np.tile(np.eye(4, dtype=np.float32), (len(bip), 1, 1))
    for k, i in enumerate(bip):
        ibm[k, 3, :3] = -(v.pos(i) * FLIP)
    g.j["skins"] = [{"joints": list(range(len(bip))), "skeleton": root, "inverseBindMatrices": g.accessor(ibm.reshape(-1, 16), "MAT4")}]

    # wajah
    fm = v.mesh("Face")
    names = fm["primitives"][0]["extras"]["targetNames"]
    pick = [next(k for k, n in enumerate(names) if n.endswith("Fcl_" + s)) for s in SHAPES]
    joints = v.skin_of("Face")
    groups = {}
    for p in fm["primitives"]:
        k = key_of(v.j["materials"][p["material"]]["name"], FACE_NAMES)
        if k:
            q = reskin(take(v, p, pick), joints, False)
            q["morphs"] += custom_morphs(q["pos"], eye, head)
            groups.setdefault(k, []).append((q, p["material"]))
    prims = []
    for k, lst in groups.items():
        mat = lst[0][1]
        img = v.image(mat)
        alpha = k in ("Brow", "Lash", "Line", "Highlight", "Iris")
        img = shrink(img, 1024 if k == "FaceSkin" else 256 if k in ("Brow", "Lash", "Line", "White", "Highlight") else 512)
        if k == "Iris":
            img = gray(img, 90.0)
        mi = g.material(k, img, alpha)
        for q, _ in lst:
            prims.append(g.prim(q, mi))
    g.j["meshes"].append({"name": "Face", "primitives": prims, "extras": {"targetNames": SHAPES + CUSTOM}, "weights": [0.0] * len(SHAPES + CUSTOM)})

    # badan
    bm = v.mesh("Body")
    joints = v.skin_of("Body")
    groups = {}
    for p in bm["primitives"]:
        k = key_of(v.j["materials"][p["material"]]["name"], BODY_NAMES)
        if k:
            groups.setdefault(k, []).append((reskin(take(v, p), joints, True), v, p["material"]))
    if "HairBack" not in groups and hair_from is not None:
        hv, dy = hair_from, None
        hh = hv.pos(hv.names.index("J_Bip_C_Head")) * FLIP
        jn = hv.skin_of("Body")
        for p in hv.mesh("Body")["primitives"]:
            if "HairBack" in hv.j["materials"][p["material"]]["name"]:
                q = take(hv, p)
                q["pos"] = (q["pos"] - hh) * 1.03 + head
                q.pop("j"), q.pop("w")
                q["joints"] = np.zeros((len(q["pos"]), 4), np.int64)
                q["joints"][:, 0] = order[head_i]
                q["weights"] = np.tile(np.array([1, 0, 0, 0], np.float32), (len(q["pos"]), 1))
                groups["HairBack"] = [(q, hv, p["material"])]
    prims = []
    for k, lst in groups.items():
        q = cat([x[0] for x in lst])
        img = lst[0][1].image(lst[0][2])
        img = shrink(img, 1024 if k in ("BodySkin", "Tops") else 512)
        if k == "HairBack":
            img = gray(img)
        prims.append(g.prim(q, g.material(k, img, k != "BodySkin")))
    g.j["meshes"].append({"name": "Body", "primitives": prims})
    n = len(g.j["nodes"])
    g.j["nodes"] += [{"name": "Face", "mesh": 0, "skin": 0}, {"name": "Body", "mesh": 1, "skin": 0}]
    g.j["nodes"].append({"name": "VRoid", "children": [root, n, n + 1]})
    g.j["scenes"][0]["nodes"] = [n + 2]
    g.save(out)


def hair_prims(v, keep=None):
    head = v.pos(v.names.index("J_Bip_C_Head")) * FLIP
    res = []
    for k, p in enumerate(v.mesh("Hair001")["primitives"]):
        q = take(v, p)
        q.pop("j", None), q.pop("w", None)
        q["pos"] = q["pos"] - head
        if keep is None or keep(q):
            res.append((q, p["material"]))
    return res


def static_glb(out, name, parts):
    """parts: [(nama material, prim, gambar, alpha)]"""
    g = Glb()
    pr = [g.prim(q, g.material(mn, img, al)) for mn, q, img, al in parts]
    g.j["meshes"].append({"name": name, "primitives": pr})
    g.j["nodes"].append({"name": name, "mesh": 0})
    g.j["scenes"][0]["nodes"] = [0]
    g.save(out)


# --- rambut buatan sendiri (jabrik, kuncir) ------------------------------------------------

def strand_texture():
    """Tekstur helai: garis halus memanjang + pita kilau, abu-abu."""
    rnd = np.random.RandomState(7)
    w, h = 256, 512
    x = np.zeros(w)
    for f in (9, 17, 31, 53, 90):
        x += np.sin(np.arange(w) / w * math.tau * f + rnd.rand() * 6) / (f ** 0.35)
    x = (x - x.min()) / (x.max() - x.min())
    t = np.linspace(0, 1, h)[:, None]
    base = 0.60 + 0.25 * x[None, :] + 0.12 * np.sin(t * math.pi)
    shine = np.exp(-((t - 0.36 - 0.03 * x[None, :]) / 0.075) ** 2) * (0.35 + 0.5 * x[None, :]) * 0.45
    l = np.clip(base + shine - 0.16 * np.clip((0.12 - t) / 0.12, 0, 1), 0, 1)
    a = (np.stack([l, l, l], -1) * 255).astype(np.uint8)
    return Image.fromarray(a, "RGB").convert("RGBA")


def strand(root, nrm, d0, d1, length, width, thick, seg=7, belly=0.35):
    """Helai runcing: kurva dari arah d0 ke d1, penampang lensa 6 titik, lebar mengecil ke ujung."""
    d0 = d0 / np.linalg.norm(d0)
    if np.linalg.norm(d1) < 2.5:
        d1 = d1 / np.linalg.norm(d1)
    pts = [np.array(root, float)]
    for i in range(seg):
        t = (i + 0.5) / seg
        d = d0 * (1 - t) + d1 * t          # d1 panjang = cepat membelok
        pts.append(pts[-1] + d / np.linalg.norm(d) * length / seg)
    pos, nn, uv, idx = [], [], [], []
    ring = 6
    for i, p in enumerate(pts):
        t = i / seg
        tan = pts[min(i + 1, seg)] - pts[max(i - 1, 0)]
        tan /= np.linalg.norm(tan)
        up = nrm - tan * (nrm @ tan)
        if np.linalg.norm(up) < 1e-3:
            up = np.cross(tan, [1, 0, 0])
        up /= np.linalg.norm(up)
        side = np.cross(tan, up)
        k = (0.62 + 0.38 * math.sin(min(t / belly, 1) * math.pi / 2)) * (1 - max(0.0, (t - belly) / (1 - belly)) ** 1.5)
        k = max(k, 0.012)
        for r in range(ring):
            a = math.tau * r / ring
            off = side * math.cos(a) * width * 0.5 * k + up * math.sin(a) * thick * 0.5 * k * (1.0 if math.sin(a) > 0 else 0.45)
            pos.append(p + off)
            m = side * math.cos(a) * 0.55 + up * math.sin(a)
            nn.append(m / np.linalg.norm(m))
            uv.append([0.5 + 0.5 * math.cos(a), t])
    for i in range(seg):
        for r in range(ring):
            a, b = i * ring + r, i * ring + (r + 1) % ring
            c, d = a + ring, b + ring
            idx += [a, b, c, b, d, c]
    q = {"pos": np.array(pos, np.float32), "nrm": np.array(nn, np.float32), "uv": np.array(uv, np.float32), "idx": np.array(idx, np.int64)}
    # arah segitiga dipastikan menghadap keluar
    t = q["pos"][q["idx"].reshape(-1, 3)]
    fn = np.cross(t[:, 1] - t[:, 0], t[:, 2] - t[:, 0])
    if (fn * q["nrm"][q["idx"].reshape(-1, 3)[:, 0]]).sum() < 0:
        q["idx"] = q["idx"].reshape(-1, 3)[:, ::-1].reshape(-1)
    return q


SKULL_C = np.array([0.0, 0.112, -0.002])
SKULL_R = np.array([0.100, 0.100, 0.112])


def on_skull(theta, phi, lift=0.0):
    """theta = derajat dari ubun-ubun, phi = derajat dari depan (+ = kiri karakter)."""
    t, p = math.radians(theta), math.radians(phi)
    d = np.array([math.sin(t) * math.sin(p), math.cos(t), math.sin(t) * math.cos(p)])
    n = d / SKULL_R
    n /= np.linalg.norm(n)
    return SKULL_C + d * SKULL_R + n * lift, n


def spiky():
    """Duri untuk rambut jabrik: tertanam di volume rambut "medium", mengalir ke belakang-atas."""
    rnd = random.Random(11)
    out = []
    up, back = np.array([0, 1.0, 0]), np.array([0, 0, -1.0])
    c, rad = np.array([0.0, 0.120, -0.006]), np.array([0.094, 0.104, 0.108])

    def add(theta, phi, n_out, rise, ln, w):
        t, p = math.radians(theta + rnd.uniform(-4, 4)), math.radians(phi + rnd.uniform(-6, 6))
        d = np.array([math.sin(t) * math.sin(p), math.cos(t), math.sin(t) * math.cos(p)])
        n = d / rad
        n /= np.linalg.norm(n)
        # sisir utama: ke belakang dan menjauhi belahan
        comb = back * 0.75 + np.array([d[0] * 1.5, 0, 0]) + up * rise
        d0 = n * n_out + comb * 0.6
        d1 = n * (n_out * 0.55) + comb + np.array([rnd.uniform(-0.2, 0.2), 0, 0])
        out.append(strand(c + d * rad, n, d0, d1, ln * rnd.uniform(0.85, 1.2), w * rnd.uniform(0.9, 1.12), 0.036, seg=6, belly=0.28))

    for theta, a0, a1, cnt, no, rise, ln, w in (
            (16, 30, 330, 5, 0.42, 0.55, 0.115, 0.056), (36, 60, 300, 7, 0.40, 0.28, 0.125, 0.058), (54, 80, 280, 7, 0.38, 0.00, 0.125, 0.056),
            (72, 92, 268, 7, 0.36, -0.40, 0.115, 0.052), (90, 105, 255, 6, 0.34, -0.85, 0.105, 0.048), (106, 118, 242, 5, 0.30, -1.5, 0.085, 0.042)):
        for i in range(cnt):
            add(theta, a0 + (a1 - a0) * (i + 0.5) / cnt, no, rise, ln, w)
    # dua duri terangkat di garis poni
    for phi, sx in ((-24, -0.35), (16, 0.30)):
        r, n = on_skull(20, phi, 0.026)
        out.append(strand(r, n, up * 0.8 + n * 0.4 + np.array([sx, 0, 0.35]), up * 0.05 + np.array([sx * 1.6, 0, 0.35]), 0.085, 0.040, 0.022, seg=6, belly=0.3))
    return cat(out)


def pony_tail():
    rnd = random.Random(5)
    out = []
    root = np.array([0, 0.175, -0.125])
    for i in range(15):
        a = math.tau * i / 15
        o = np.array([math.cos(a) * 0.014, math.sin(a) * 0.012, 0])
        n = np.array([math.cos(a), math.sin(a) * 0.5, -0.6])
        n /= np.linalg.norm(n)
        out.append(strand(root + o, n, np.array([math.cos(a) * 0.30, 0.05 + 0.15 * math.sin(a), -0.8]),
                          np.array([math.cos(a) * 0.04, -3.2, 0.10 - 0.25 * rnd.random()]), rnd.uniform(0.32, 0.40), 0.046, 0.028, seg=10, belly=0.45))
    # pengikat
    tie = strand(root + np.array([0, -0.004, 0.014]), np.array([0, 1.0, 0]), np.array([0, 0.3, -1.0]), np.array([0, 0.25, -1.0]), 0.034, 0.052, 0.046, seg=3, belly=0.99)
    return cat(out), tie


def main():
    src, dst = sys.argv[1], sys.argv[2]
    os.makedirs(dst, exist_ok=True)
    v = {n: Vrm(os.path.join(src, n + ".vrm")) for n in
         ("Sakurada_Fumiriya", "HairSample_Male", "Sendagaya_Shibu", "Sendagaya_Shino", "HairSample_Female")}
    fumi, hm, shibu, shino, hf = (v[n] for n in v)
    make_body(fumi, dst + "/body_m.glb")
    make_body(hm, dst + "/body_m_robe.glb", fumi)
    make_body(shibu, dst + "/body_f.glb")
    make_body(hf, dst + "/body_f_robe.glb", shibu)

    def hair(name, model, keep=None):
        ps = hair_prims(model, keep)
        img = shrink(gray(model.image(ps[0][1])), 512)
        static_glb("%s/hair_%s.glb" % (dst, name), "Hair", [("Hair", cat([p for p, _ in ps]), img, True)])
        return ps, img

    # telinga kucing pada contoh rambut wanita dipisah untuk ras Beastkin
    def is_ear(q):
        c = (q["pos"].min(0) + q["pos"].max(0)) / 2
        return q["pos"][:, 1].max() > 0.236 and abs(c[0]) > 0.03

    short, short_img = hair("short", fumi)
    medium, medium_img = hair("medium", hm)
    # jepit rambut (3 potong kecil di pelipis) dipisah: hanya tampil pada perempuan
    def is_clip(q):
        lo, hi = q["pos"].min(0), q["pos"].max(0)
        return len(q["pos"]) < 80 and lo[0] > 0.05 and lo[1] > 0.09 and hi[1] < 0.16 and (hi - lo).max() < 0.04

    clip = hair_prims(shibu, is_clip)
    ps = hair_prims(shibu, lambda q: not is_clip(q))
    img = shrink(gray(shibu.image(ps[0][1])), 512)
    parts = [("Hair", cat([p for p, _ in ps]), img, True)]
    if clip:
        parts.append(("HairClip", cat([p for p, _ in clip]), shrink(gray(shibu.image(clip[0][1])), 128), True))
    static_glb(dst + "/hair_shoulder.glb", "Hair", parts)
    print("clip", len(clip))
    hair("long", shino)
    hair("twin_tails", hf, lambda q: not is_ear(q))
    ears = hair_prims(hf, is_ear)
    if ears:
        static_glb(dst + "/ears_cat.glb", "Ears", [("Hair", cat([p for p, _ in ears]), shrink(gray(hf.image(ears[0][1])), 256), True)])
    tex = strand_texture()
    dark = Image.fromarray((np.asarray(tex).astype(np.float32) * np.array([0.70, 0.70, 0.70, 1.0])).astype(np.uint8), "RGBA")
    static_glb(dst + "/hair_spiky.glb", "Hair", [("Hair", cat([p for p, _ in medium]), medium_img, True), ("HairSpike", spiky(), dark, True)])
    tail, tie = pony_tail()
    static_glb(dst + "/hair_ponytail.glb", "Hair", [("Hair", cat([p for p, _ in short]), short_img, True), ("HairTail", tail, tex, True),
                                                   ("Tie", tie, Image.new("RGBA", (8, 8), (200, 60, 80, 255)), False)])
    print("vroid OK")


if __name__ == "__main__":
    main()
