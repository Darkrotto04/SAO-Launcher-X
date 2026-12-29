#!/usr/bin/env python3
"""Siapkan model boss (CC0) untuk godot/monsters/. Hasilnya di-commit; CI tidak menjalankan skrip ini.

Pemakaian: make_monsters.py <keluaran> <werewolf.glb> <golem.glb> <forest.glb> <folder tekstur forest>
werewolf & golem: github.com/oosawak/cc0-monsters files/vrm, lebih dulu
  `gltf-transform simplify --ratio 0.045 --error 0.01` lalu `resize --width 1024 --height 1024`.
forest: files/converted/forest-monster + tekstur dari files/opengameart/forest-monster (CDmir, CC0).
"""
import io
import json
import os
import struct
import sys

from PIL import Image


def read(p):
    d = open(p, "rb").read()
    n = struct.unpack("<I", d[12:16])[0]
    return json.loads(d[20:20 + n]), d[28 + n:]


def compact(j, blob, extra):
    """Tulis ulang buffer hanya dengan bufferView yang dipakai; extra = {indeks gambar: bytes}."""
    used = set()

    def use(i):
        if i is not None:
            used.add(i)
    acc = set()
    for m in j["meshes"]:
        for p in m["primitives"]:
            acc |= set(p["attributes"].values()) | {p["indices"]}
    for s in j.get("skins", []):
        acc.add(s["inverseBindMatrices"])
    for a in j.get("animations", []):
        for s in a["samplers"]:
            acc |= {s["input"], s["output"]}
    acc = sorted(acc)
    amap = {a: i for i, a in enumerate(acc)}
    j["accessors"] = [j["accessors"][a] for a in acc]
    for m in j["meshes"]:
        for p in m["primitives"]:
            p["attributes"] = {k: amap[v] for k, v in p["attributes"].items()}
            p["indices"] = amap[p["indices"]]
    for s in j.get("skins", []):
        s["inverseBindMatrices"] = amap[s["inverseBindMatrices"]]
    for a in j.get("animations", []):
        for s in a["samplers"]:
            s["input"], s["output"] = amap[s["input"]], amap[s["output"]]
    for a in j["accessors"]:
        use(a.get("bufferView"))
    out, views, vmap = bytearray(), [], {}
    for v in sorted(used):
        bv = dict(j["bufferViews"][v])
        o = bv.get("byteOffset", 0)
        while len(out) % 4:
            out.append(0)
        bv["byteOffset"], bv["buffer"] = len(out), 0
        out += blob[o:o + bv["byteLength"]]
        vmap[v] = len(views)
        views.append(bv)
    for a in j["accessors"]:
        if "bufferView" in a:
            a["bufferView"] = vmap[a["bufferView"]]
    for i, data in extra.items():
        while len(out) % 4:
            out.append(0)
        j["images"][i] = {"mimeType": "image/jpeg" if data[:2] == b"\xff\xd8" else "image/png", "bufferView": len(views), "name": j["images"][i].get("name", "t%d" % i)}
        views.append({"buffer": 0, "byteOffset": len(out), "byteLength": len(data)})
        out += data
    while len(out) % 4:
        out.append(0)
    j["bufferViews"], j["buffers"] = views, [{"byteLength": len(out)}]
    return j, bytes(out)


def write(p, j, blob):
    js = json.dumps(j, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    with open(p, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, 28 + len(js) + len(blob)))
        f.write(struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(blob), 0x004E4942) + blob)


def jpg(im, size, q=88):
    im = im.convert("RGB")
    im.thumbnail((size, size), Image.LANCZOS)
    b = io.BytesIO()
    im.save(b, "JPEG", quality=q)
    return b.getvalue()


def biped(src, dst):
    j, b = read(src)
    j.pop("animations", None)
    j.pop("extensions", None)
    j.pop("extensionsUsed", None)
    m = j["materials"][0]
    pbr = m["pbrMetallicRoughness"]
    img = lambda t: j["textures"][t["index"]]["source"]
    get = lambda i: Image.open(io.BytesIO(b[j["bufferViews"][j["images"][i]["bufferView"]].get("byteOffset", 0):][:j["bufferViews"][j["images"][i]["bufferView"]]["byteLength"]]))
    base, nrm = get(img(pbr["baseColorTexture"])), get(img(m["normalTexture"]))
    j["images"] = [{"name": "base"}, {"name": "normal"}]
    j["textures"] = [{"source": 0, "sampler": 0}, {"source": 1, "sampler": 0}]
    j["samplers"] = [{}]
    j["materials"] = [{"name": "Body", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.85}, "normalTexture": {"index": 1}}]
    write(dst, *compact(j, b, {0: jpg(base, 1024), 1: jpg(nrm, 1024, 84)}))


def forest(src, tex, dst):
    j, b = read(src)
    drop = [i for i, m in enumerate(j["meshes"]) if m["name"].startswith("Circle")]
    for n in j["nodes"]:
        if n.get("mesh") in drop:
            n.pop("mesh")
            n.pop("skin", None)
    keep = [i for i in range(len(j["meshes"])) if i not in drop]
    j["meshes"] = [j["meshes"][i] for i in keep]
    for n in j["nodes"]:
        if "mesh" in n:
            n["mesh"] = keep.index(n["mesh"])
    for m in j["meshes"]:
        for p in m["primitives"]:
            p["attributes"] = {k: v for k, v in p["attributes"].items() if k not in ("TEXCOORD_1", "TEXCOORD_2")}
            p["material"] = 0 if m["name"] == "Plane.002" else 1
    j["images"] = [{"name": "skin"}, {"name": "normal"}, {"name": "tree"}]
    j["samplers"] = [{}]
    j["textures"] = [{"source": i, "sampler": 0} for i in range(3)]
    j["materials"] = [
        {"name": "Body", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.9}, "normalTexture": {"index": 1}},
        {"name": "Leaf", "alphaMode": "MASK", "alphaCutoff": 0.4, "doubleSided": True, "pbrMetallicRoughness": {"baseColorTexture": {"index": 2}, "metallicFactor": 0.0, "roughnessFactor": 1.0}}]
    t = Image.open(os.path.join(tex, "tree.png")).convert("RGBA")
    t.thumbnail((512, 512))
    tb = io.BytesIO()
    t.save(tb, "PNG", optimize=True)
    write(dst, *compact(j, b, {0: jpg(Image.open(os.path.join(tex, "forest-monster-skin1.png")), 1024), 1: jpg(Image.open(os.path.join(tex, "forest-monster-norm.png")), 1024, 84), 2: tb.getvalue()}))


if __name__ == "__main__":
    out, wolf, golem, fo, tex = sys.argv[1:6]
    os.makedirs(out, exist_ok=True)
    biped(wolf, os.path.join(out, "werewolf.glb"))
    biped(golem, os.path.join(out, "golem.glb"))
    forest(fo, tex, os.path.join(out, "forest.glb"))
