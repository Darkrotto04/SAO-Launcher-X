#!/usr/bin/env python3
"""Buat patch delta (bsdiff) dari APK lama -> APK baru + update.json.

Format .saop:  "SAOPATCH" | newSize(i64) | ctrlLen(i64) | diffLen(i64) | zlib(ctrl) | zlib(diff) | zlib(extra)
ctrl = rangkaian triple int64 big-endian (x, y, z) seperti bspatch.
Patch diberi nama menurut SHA-256 APK lama sehingga aplikasi tahu patch mana yang cocok.
"""
import hashlib, json, os, struct, sys, zlib
import bsdiff4.core as core

def sha(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""): h.update(b)
    return h.hexdigest()

def main():
    new, version, code, outdir = sys.argv[1], sys.argv[2], int(sys.argv[3]), sys.argv[4]
    olds = sys.argv[5:]
    os.makedirs(outdir, exist_ok=True)
    nb = open(new, "rb").read()
    info = {"version": version, "versionCode": code, "sha256": sha(new), "size": len(nb), "apk": "SAO-Launcher-X.apk", "patches": {}}
    wj = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app", "godot-assets", "world.json")
    if os.path.exists(wj): info["world"] = json.load(open(wj))
    for old in olds:
        if not os.path.exists(old): continue
        osha = sha(old)
        if osha == info["sha256"] or osha in info["patches"]: continue
        ob = open(old, "rb").read()
        ctrl, diff, extra = core.diff(ob, nb)
        flat = []
        if isinstance(ctrl, (bytes, bytearray)):
            # bsdiff4 baru: kontrol sudah dalam format offtin (int64 little-endian, bit tanda di byte ke-8)
            for i in range(0, len(ctrl), 8):
                v = int.from_bytes(bytes(ctrl[i:i + 7]) + bytes([ctrl[i + 7] & 0x7F]), "little")
                flat.append(-v if ctrl[i + 7] & 0x80 else v)
        else:
            for c in ctrl:
                if isinstance(c, (tuple, list)): flat.extend(c)
                else: flat.append(c)
        assert sum(flat[0::3]) + sum(flat[1::3]) == len(nb), "kontrol patch tidak valid"
        assert len(flat) % 3 == 0
        cb = struct.pack(">%dq" % len(flat), *flat)
        zc, zd, ze = zlib.compress(cb, 9), zlib.compress(diff, 9), zlib.compress(extra, 9)
        name = f"patch-{osha[:16]}.saop"
        with open(os.path.join(outdir, name), "wb") as f:
            f.write(b"SAOPATCH" + struct.pack(">qqq", len(nb), len(zc), len(zd)) + zc + zd + ze)
        size = os.path.getsize(os.path.join(outdir, name))
        print(f"{old}: patch {size/1e6:.1f} MB (full {len(nb)/1e6:.1f} MB)")
        if size < len(nb) * 0.8:
            info["patches"][osha] = {"name": name, "size": size}
        else:
            os.remove(os.path.join(outdir, name))
    with open(os.path.join(outdir, "update.json"), "w") as f: json.dump(info, f)

main()
