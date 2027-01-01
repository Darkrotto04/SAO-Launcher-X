#!/usr/bin/env python3
"""Realistic weapon models for the 3D world (output committed in godot/weapons as R_*).

Sources are public, game-ready copies of Poly Haven models (CC0) and of Sketchfab models under
CC Attribution; titles, authors and licences are listed in godot/weapons/CREDITS.txt. This tool bakes
all node transforms, joins the meshes of one material and writes geometry-only GLB files: length 1
along +Y, flat side to +Z, the grip at the origin. Per material there are two textures:
  _a = colour, metal in the alpha channel (metal is brought to one brightness, so themes can tint it)
  _n = normal x/y, roughness in the blue channel

Usage: python3 tools/make_weapons.py <folder with the clones> [names]
  abossard/quarter-life, meemknight/gl3d, Chakapif/mon-jeu, and "drive": the unpacked Sketchfab downloads
  of the owner (FBX needs the bpy package, DAE needs pycollada)
"""
import io
import json
import os
import struct
import sys

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "godot", "weapons")
Q = "quarter-life/game/assets/props/"
M = "mon-jeu/assets/"
# name: (file, grip as a fraction of the length from the bottom, texture size, turn around the long axis in degrees)
SET = {
    "R_Arming": (M + "armes_heros/epee.glb", 0.145, 512, 0),
    "R_Estoc": (Q + "antique_estoc/antique_estoc.gltf", 0.185, 512, 0),
    "R_Katana": ("gl3d/resources/katana/antique_katana_01_1k.gltf", 0.25, 512, 0),
    "R_Zwei": (M + "armes_heros/epee_deux_mains.glb", 0.135, 512, 0),
    "R_Dagger": (M + "armes_heros/dague.glb", 0.25, 512, 0),
    "R_Mace": (Q + "ornate_medieval_mace/ornate_medieval_mace.gltf", 0.18, 512, 0),
    "R_Hammer": (Q + "ornate_war_hammer/ornate_war_hammer.gltf", 0.20, 512, 0),
    "R_Axe": (M + "armes_heros/hache.glb", 0.24, 512, 180),
    "R_Axe_Nordic": (M + "creatures/squelettes/hache-du-garde.glb", 0.24, 512, 0),
    "R_Axe_War": (M + "creatures/squelettes/hache-du-seigneur.glb", 0.34, 512, 0),
    "R_Staff": (M + "armes_heros/baton.glb", 0.42, 512, 0),
    "R_Bow": (M + "armes_heros/arc.glb", 0.50, 512, 0),
    "R_Kite": (Q + "kite_shield/kite_shield.gltf", 0.50, 512, 0),
    "R_Round": (M + "armes_heros/bouclier_rond.glb", 0.50, 512, 0),
}
# Sketchfab downloads from the owner's Drive: (model, grip, texture size, turn, options)
# options: tex = texture folder, pre = texture name prefix, obj = object names, one = first blade only, without the chain,
# flip = tip is at the bottom (number of the long axis), pca = not axis aligned, max = face limit
D = "drive/"
SET.update({
    "R_Silver": (D + "silver-great-sword/source/SilverGreatSword.fbx", 0.14, 512, 0, {"tex": D + "silver-great-sword/textures", "obj": ["SM_GreatSword_1.001"]}),
    "R_Skull": (D + "gold-skull-glory-sword/source/o/resault/GlorySword.fbx", 0.15, 512, 0, {"tex": D + "gold-skull-glory-sword/textures", "flip": 2}),
    "R_Harvester": (D + "sword-skull-harvester/source/o/Sword.fbx", 0.16, 512, 0, {"tex": D + "sword-skull-harvester/textures", "max": 9000}),
    "R_Demon": (D + "demonic-twinblades/source/o/resault/2BladesChain.fbx", 0.20, 512, 0, {"tex": D + "demonic-twinblades/textures", "one": True, "flip": 2}),
    "R_Scythe": (D + "devil-scythe/source/o/resault/Desolator.fbx", 0.38, 512, 0, {"tex": D + "devil-scythe/textures"}),
    "R_ElfBow": (D + "elven-assassin-set/source/o/resault/KatanaBow.fbx", 0.50, 512, 0, {"tex": D + "elven-assassin-set/textures", "pre": "Bow_", "obj": ["BowLP.002"], "pca": True}),
    "R_ElfDagger": (D + "elven-assassin-set/source/o/resault/KatanaBow.fbx", 0.25, 512, 0, {"tex": D + "elven-assassin-set/textures", "pre": "DefaultMaterial_", "obj": ["KnifeLP.001"], "pca": True}),
    "R_Snake": (D + "snake-wand/source/o/Wand.fbx", 0.22, 512, 0, {"tex": D + "snake-wand/textures", "max": 7000}),
    "R_Phoenix": (D + "wand-pheonixflare/source/o/model/model.dae", 0.30, 512, 0, {"tex": D + "wand-pheonixflare/textures"}),
    "R_Shock": (D + "castingstaff-shockrod/source/o/model/model.dae", 0.42, 512, 0, {"tex": D + "castingstaff-shockrod/textures"}),
    "R_Poleaxe": (D + "poleaxe-frenchflayer/source/o/model/model.dae", 0.30, 512, 0, {"tex": D + "poleaxe-frenchflayer/textures"}),
})
CT = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


class Gltf:
    def __init__(self, path):
        self.dir = os.path.dirname(path)
        raw = open(path, "rb").read()
        if raw[:4] == b"glTF":
            n = struct.unpack("<I", raw[12:16])[0]
            self.j = json.loads(raw[20:20 + n])
            self.buf = [raw[28 + n:]]
        else:
            self.j = json.loads(raw)
            self.buf = [open(os.path.join(self.dir, b["uri"]), "rb").read() for b in self.j["buffers"]]

    def view(self, i):
        v = self.j["bufferViews"][i]
        o = v.get("byteOffset", 0)
        return self.buf[v.get("buffer", 0)][o:o + v["byteLength"]], v.get("byteStride", 0)

    def acc(self, i):
        a = self.j["accessors"][i]
        raw, stride = self.view(a["bufferView"])
        dt, nc = np.dtype(CT[a["componentType"]]), NC[a["type"]]
        off, size = a.get("byteOffset", 0), dt.itemsize * nc
        if stride and stride != size:
            out = np.stack([np.frombuffer(raw, dt, nc, off + k * stride) for k in range(a["count"])])
        else:
            out = np.frombuffer(raw, dt, a["count"] * nc, off).reshape(a["count"], nc)
        out = out.astype(np.float64) if a["componentType"] == 5126 else out
        if a.get("normalized"):
            out = out / float(np.iinfo(dt).max)
        return out

    def image(self, tex):
        t = self.j["textures"][tex]
        src = t.get("source", t.get("extensions", {}).get("EXT_texture_webp", {}).get("source"))
        im = self.j["images"][src]
        if "uri" in im:
            return Image.open(os.path.join(self.dir, im["uri"]))
        return Image.open(io.BytesIO(self.view(im["bufferView"])[0]))

    def nodes(self):
        """(node name, mesh index, world matrix)"""
        out = []

        def walk(i, m):
            n = self.j["nodes"][i]
            if "matrix" in n:
                t = np.array(n["matrix"], float).reshape(4, 4).T
            else:
                x, y, z, w = n.get("rotation", [0, 0, 0, 1])
                r = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                              [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                              [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
                t = np.eye(4)
                t[:3, :3] = r * np.array(n.get("scale", [1, 1, 1]))
                t[:3, 3] = n.get("translation", [0, 0, 0])
            m = m @ t
            if "mesh" in n:
                out.append((n.get("name", ""), n["mesh"], m))
            for c in n.get("children", []):
                walk(c, m)
        for r in self.j["scenes"][self.j.get("scene", 0)]["nodes"]:
            walk(r, np.eye(4))
        return out


def normals(p, f):
    k = np.round(p / np.ptp(p, axis=0).max() * 1e5).astype(np.int64)
    _, inv = np.unique(k, axis=0, return_inverse=True)
    inv = inv.reshape(-1)
    fn = np.cross(p[f[:, 1]] - p[f[:, 0]], p[f[:, 2]] - p[f[:, 0]])
    un = fn / np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-20)
    # hard edges: split corners whose face differs by more than 50 degrees from the smooth normal
    sm = np.zeros((inv.max() + 1, 3))
    for s in range(3):
        np.add.at(sm, inv[f[:, s]], fn)
    sm /= np.maximum(np.linalg.norm(sm, axis=1, keepdims=True), 1e-20)
    cn = sm[inv[f]]
    hard = (cn * un[:, None]).sum(2) < 0.64
    cn[hard] = np.repeat(un[:, None], 3, 1)[hard]
    return cn


def load(path):
    g = Gltf(path)
    by = {}
    for _, mi, m in g.nodes():
        for pr in g.j["meshes"][mi]["primitives"]:
            p = g.acc(pr["attributes"]["POSITION"])
            p = np.hstack([p, np.ones((len(p), 1))]) @ m.T
            uv = g.acc(pr["attributes"]["TEXCOORD_0"]).astype(float)
            f = g.acc(pr["indices"]).reshape(-1, 3).astype(np.int64)
            if np.linalg.det(m[:3, :3]) < 0:
                f = f[:, ::-1]
            by.setdefault(pr.get("material", 0), []).append((p[:, :3], uv, f))
    parts = []
    for mat, l in by.items():
        o, P, U, F = 0, [], [], []
        for p, uv, f in l:
            P.append(p); U.append(uv); F.append(f + o); o += len(p)
        parts.append([mat, np.vstack(P), np.vstack(U), np.vstack(F)])
    return g, parts


class Folder:
    """Loose texture files next to an FBX or DAE, with the same interface as Gltf for textures()."""

    def __init__(self, root, opt):
        self.tex = {}
        d = os.path.join(root, opt["tex"])
        for k, words in {"baseColorTexture": ("base_color", "basecolor", "albedo"), "m": ("metallic",), "r": ("roughness",), "n": ("normal",)}.items():
            for f in sorted(os.listdir(d)):
                if f.startswith(opt.get("pre", "")) and any(w in f.lower() for w in words):
                    self.tex[k] = os.path.join(d, f)
        pb = {"baseColorTexture": {"index": "baseColorTexture"}, "metallicRoughnessTexture": {"index": "mr"}}
        self.j = {"materials": [{"pbrMetallicRoughness": pb, "normalTexture": {"index": "n"}}]}

    def image(self, key):
        Image.MAX_IMAGE_PIXELS = None
        if key == "mr":
            m, r = (Image.open(self.tex[k]).convert("L").resize((1024, 1024), Image.LANCZOS) for k in "mr")
            return Image.merge("RGB", (r, r, m))
        return Image.open(self.tex[key])


def load_other(path, opt):
    """Triangles of an FBX (through bpy, decimated there so the UVs survive) or a DAE."""
    if path.endswith(".dae"):
        import collada
        P, U, n = [], [], 0
        for geo in collada.Collada(path, ignore=[collada.common.DaeError]).scene.objects("geometry"):
            for pr in geo.primitives():
                t = pr.triangleset() if hasattr(pr, "triangleset") else pr
                P.append(t.vertex[t.vertex_index].reshape(-1, 3))
                U.append(t.texcoordset[0][t.texcoord_indexset[0]].reshape(-1, 2))
        p, u = np.vstack(P).astype(float), np.vstack(U).astype(float)
    else:
        import bpy
        bpy.ops.wm.read_factory_settings(use_empty=True)
        bpy.ops.wm.fbx_import(filepath=path)
        obs = [o for o in bpy.data.objects if o.type == "MESH" and o.name in opt.get("obj", [o.name])]
        tot = sum(len(f.vertices) - 2 for o in obs for f in o.data.polygons)
        for o in obs:
            if tot > opt.get("max", 9000):
                md = o.modifiers.new("d", "DECIMATE")
                md.ratio = opt.get("max", 9000) / tot
        dg = bpy.context.evaluated_depsgraph_get()
        P, U = [], []
        for o in obs:
            me = o.evaluated_get(dg).to_mesh()
            me.calc_loop_triangles()
            uv = me.uv_layers[0].data
            w = np.array(o.matrix_world)
            co = np.array([tuple(v.co) + (1.0,) for v in me.vertices]) @ w.T
            tri = [t for t in me.loop_triangles]
            ix = np.array([t.vertices[:] for t in tri])
            lp = np.array([t.loops[:] for t in tri])
            if np.linalg.det(w[:3, :3]) < 0:
                ix, lp = ix[:, ::-1], lp[:, ::-1]
            P.append(co[ix.reshape(-1), :3])
            U.append(np.array([tuple(uv[i].uv) for i in lp.reshape(-1)]))
        p, u = np.vstack(P), np.vstack(U)
    if "one" in opt:                            # two blades on a chain: keep the loose parts of one side
        import scipy.sparse as sp
        from scipy.sparse.csgraph import connected_components
        _, inv = np.unique(np.round(p, 4), axis=0, return_inverse=True)
        t = inv.reshape(-1, 3)
        g = sp.coo_matrix((np.ones(len(t) * 2), (np.r_[t[:, 0], t[:, 1]], np.r_[t[:, 1], t[:, 2]])), shape=(inv.max() + 1,) * 2)
        lab = connected_components(g, False)[1][t[:, 0]]
        tr = p.reshape(-1, 3, 3)
        keep = np.array([(lab == k).sum() > 150 and abs(tr[lab == k][..., 1].mean()) < 0.1 for k in range(lab.max() + 1)])[lab]
        sel = np.repeat(keep, 3)
        p, u = p[sel], u[sel]
    if opt.get("pca"):
        ax = np.linalg.svd(p - p.mean(0), full_matrices=False)[2][[1, 0, 2]]
        if np.linalg.det(ax) < 0:
            ax[2] *= -1
        p = (p - p.mean(0)) @ ax.T
    if "flip" in opt:
        f = np.array([-1.0, 1.0, 1.0])          # half a turn around the thin axis
        f[opt["flip"]] = -1
        p = p * f
    u[:, 1] = 1 - u[:, 1]
    return [[0, p, u, np.arange(len(p)).reshape(-1, 3)]]


def orient(name, parts, grip, turn):
    allp = np.vstack([p[1] for p in parts])
    ext = np.ptp(allp, axis=0)
    y, z = int(ext.argmax()), int(ext.argmin())
    if name == "R_Round":
        y = 1
    if name == "R_Katana":
        z = int(np.argsort(ext)[0])
    r = np.zeros((3, 3))
    r[0, 3 - y - z] = r[1, y] = r[2, z] = 1
    if np.linalg.det(r) < 0:
        r[0] *= -1
    a = np.radians(turn)
    r = np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]]) @ r
    allp = allp @ r.T
    lo, hi = allp.min(0), allp.max(0)
    o = (lo + hi) / 2
    o[1] = lo[1] + (hi[1] - lo[1]) * grip
    if name not in ("R_Kite", "R_Round"):       # the axis runs through the handle, not through the middle of the head
        near = allp[np.abs(allp[:, 1] - o[1]) < (hi[1] - lo[1]) * 0.06]
        if len(near) < 8:
            near = allp[allp[:, 1] < o[1] + (hi[1] - lo[1]) * 0.1]
        o[[0, 2]] = ((near.min(0) + near.max(0)) / 2)[[0, 2]]
    for p in parts:
        p[1] = (p[1] @ r.T - o) / (hi[1] - lo[1])


def textures(name, g, mat, size):
    m = g.j["materials"][mat]
    pb = m.get("pbrMetallicRoughness", {})

    def arr(t, mode="RGB"):
        return np.asarray(g.image(t["index"]).convert(mode).resize((size, size), Image.LANCZOS), float) / 255

    col = arr(pb["baseColorTexture"]) if "baseColorTexture" in pb else np.ones((size, size, 3)) * np.array(pb.get("baseColorFactor", [1, 1, 1, 1])[:3]) ** (1 / 2.2)
    mr = arr(pb["metallicRoughnessTexture"]) if "metallicRoughnessTexture" in pb else np.ones((size, size, 3))
    metal = mr[..., 2] * pb.get("metallicFactor", 1.0)
    rough = mr[..., 1] * pb.get("roughnessFactor", 1.0)
    nor = arr(m["normalTexture"]) if "normalTexture" in m else np.ones((size, size, 3)) * [0.5, 0.5, 1]
    lum = col.mean(2)
    if name == "R_Zwei":            # the source marks no metal: bright grey parts are steel
        metal = np.clip((lum - 0.30) / 0.2, 0, 1) * np.clip((0.12 - np.ptp(col, axis=2)) / 0.05, 0, 1)
        rough = np.where(metal > 0.5, np.minimum(rough, 0.42), rough)
    if name == "R_Kite_0":          # worn red paint on white looks like blood: even, lightly mottled paint instead
        red = np.clip((col[..., 0] - col[..., 1:].max(2)) * 4, 0, 1)[..., None]
        col = col * (1 - red) + (0.50 + 0.35 * col[..., :1]) * np.array([0.80, 0.86, 1.0]) * red
        col = np.clip(0.55 + (col - 0.75) * 0.55, 0, 1)
    w = metal > 0.5
    if w.sum() > size:
        k = np.clip(0.42 / max(lum[w].mean(), 0.05), 0.6, 4.0)
        col = np.clip(col * (1 + (k - 1) * metal[..., None]), 0, 1)
    a = np.dstack([col, np.clip(metal, 0.02, 1)])
    n = np.dstack([nor[..., :2], rough])
    Image.fromarray((a * 255 + 0.5).astype(np.uint8), "RGBA").save(os.path.join(OUT, name + "_a.webp"), quality=90, exact=True)
    Image.fromarray((n * 255 + 0.5).astype(np.uint8), "RGB").save(os.path.join(OUT, name + "_n.webp"), quality=92)


def write(name, g, parts, size):
    blob, views, accs, prims, mats = bytearray(), [], [], [], []

    def acc(a, ct, ty, target, mm=False):
        while len(blob) % 4:
            blob.append(0)
        views.append({"buffer": 0, "byteOffset": len(blob), "byteLength": a.nbytes, "target": target})
        blob.extend(a.tobytes())
        d = {"bufferView": len(views) - 1, "componentType": ct, "count": int(a.size if ty == "SCALAR" else len(a)), "type": ty}
        if mm:
            d["min"], d["max"] = a.min(0).tolist(), a.max(0).tolist()
        accs.append(d)
        return len(accs) - 1

    for mat, p, uv, f in parts:
        cn = normals(p, f)
        v = np.hstack([p[f].reshape(-1, 3), cn.reshape(-1, 3), uv[f].reshape(-1, 2)]).astype(np.float32)
        u, inv = np.unique(np.round(v, 5), axis=0, return_inverse=True)
        u = u.astype(np.float32)
        tn = name if len(parts) == 1 else "%s_%d" % (name, len(mats))
        textures(tn, g, mat, size)
        mats.append({"name": tn})
        prims.append({"attributes": {"POSITION": acc(u[:, :3], 5126, "VEC3", 34962, True), "NORMAL": acc(u[:, 3:6], 5126, "VEC3", 34962), "TEXCOORD_0": acc(u[:, 6:8], 5126, "VEC2", 34962)},
                      "indices": acc(inv.reshape(-1).astype(np.uint32), 5125, "SCALAR", 34963), "material": len(mats) - 1})
    while len(blob) % 4:
        blob.append(0)
    j = {"asset": {"version": "2.0", "generator": "make_weapons.py"}, "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"name": name, "mesh": 0}],
         "meshes": [{"name": name, "primitives": prims}], "materials": mats, "accessors": accs, "bufferViews": views, "buffers": [{"byteLength": len(blob)}]}
    js = json.dumps(j, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    with open(os.path.join(OUT, name + ".glb"), "wb") as o:
        o.write(struct.pack("<4sII", b"glTF", 2, 28 + len(js) + len(blob)) + struct.pack("<I4s", len(js), b"JSON") + js + struct.pack("<I4s", len(blob), b"BIN\0") + bytes(blob))


def main():
    for name, (path, grip, size, turn, *opt) in SET.items():
        if sys.argv[2:] and name not in sys.argv[2:]:
            continue
        if opt:
            g, parts = Folder(sys.argv[1], opt[0]), load_other(os.path.join(sys.argv[1], path), opt[0])
        else:
            g, parts = load(os.path.join(sys.argv[1], path))
        orient(name, parts, grip, turn)
        write(name, g, parts, size)
        ext = np.ptp(np.vstack([p[1] for p in parts]), axis=0)
        print(name, sum(len(p[3]) for p in parts), "faces", np.round(ext, 3), os.path.getsize(os.path.join(OUT, name + ".glb")) // 1024, "KB", len(parts), "mat")


if __name__ == "__main__":
    main()
