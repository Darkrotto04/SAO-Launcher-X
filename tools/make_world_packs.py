#!/usr/bin/env python3
"""Kemas dunia 3D (world-stage/) menjadi beberapa paket yang diunduh aplikasi sedikit demi sedikit.

  python3 tools/make_world_packs.py <godot> <folder hasil> [folder potret char3d]

- Isi dibagi menurut folder asalnya, lalu menurut hash nama berkas, jadi perubahan kecil hanya mengganti satu atau dua paket.
- Nama paket memuat hash isinya: paket yang sama tidak pernah diunggah atau diunduh dua kali.
- Hasil: <folder hasil>/*.gz dan app/godot-assets/world.json (daftar paket milik versi aplikasi ini).
"""
import collections, gzip, hashlib, json, os, re, shutil, subprocess, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STAGE = os.path.join(ROOT, "world-stage")
APK = os.path.join(ROOT, "app", "godot-assets")
PART = 12 << 20           # ukuran sasaran satu paket


def source_of() -> dict:
    """berkas hasil impor -> berkas sumbernya"""
    out = {}
    for base, _, files in os.walk(STAGE):
        for f in files:
            if f.endswith(".import"):
                rel = os.path.relpath(os.path.join(base, f), STAGE)
                for p in re.findall(r'"res://(\.godot/imported/[^"]+)"', open(os.path.join(base, f), encoding="utf-8").read()):
                    out[p] = rel[:-len(".import")]
    return out


def group(src: str) -> str:
    d = src.split("/")
    if len(d) == 1 or d[0] in ("scripts", ".godot", "addons"):
        return "core"
    if d[0] == "assets" and len(d) > 2:
        return "assets_" + d[1]
    return d[0]


def main() -> int:
    godot, out = sys.argv[1], os.path.abspath(sys.argv[2])
    char3d = sys.argv[3] if len(sys.argv) > 3 else ""
    shutil.rmtree(out, ignore_errors=True)
    os.makedirs(out)
    src = source_of()
    groups = collections.defaultdict(list)
    for base, _, files in os.walk(STAGE):
        for f in files:
            rel = os.path.relpath(os.path.join(base, f), STAGE)
            if rel.startswith(".godot/imported/") and rel not in src:
                continue          # sisa impor lama, sumbernya sudah tidak ada
            s = src.get(rel, rel[:-len(".import")] if rel.endswith(".import") else rel)
            groups[group(s)].append((rel, s, os.path.getsize(os.path.join(base, f))))
    packs = collections.defaultdict(list)
    for g, items in groups.items():
        n = 1
        while g != "core" and sum(i[2] for i in items) / n > PART:
            n *= 2
        for rel, s, _ in items:
            k = int(hashlib.sha256(s.encode()).hexdigest()[:8], 16) % n
            packs[f"{g}-{k}" if n > 1 else g].append(rel)
    lst = os.path.join(out, "list.txt")
    with open(lst, "w") as fh:
        for name in sorted(packs):
            fh.write(f"P\t{out}/{name}.pck\n")
            for rel in sorted(packs[name]):
                fh.write(f"F\tres://{rel}\t{STAGE}/{rel}\n")
    r = subprocess.run([godot, "--headless", "--script", os.path.join(ROOT, "tools", "pack_world.gd")],
                       env={**os.environ, "SAO_PACK_LIST": lst}, capture_output=True, text=True, cwd=out)
    if "PACK OK" not in r.stdout:
        print(r.stdout[-2000:], r.stderr[-2000:])
        return 1
    os.remove(lst)
    os.makedirs(APK, exist_ok=True)
    if char3d and os.path.isdir(char3d):
        names = sorted(n for n in os.listdir(char3d) if n.endswith(".webp"))
        with zipfile.ZipFile(os.path.join(out, "char3d.zip"), "w", zipfile.ZIP_STORED) as z:
            for n in names:
                z.writestr(zipfile.ZipInfo(n, (2020, 1, 1, 0, 0, 0)), open(os.path.join(char3d, n), "rb").read())
        # wajah kelas ikut di APK: dipakai HUD layar utama sebelum dunia diunduh
        heads = os.path.join(APK, "char3d")
        shutil.rmtree(heads, ignore_errors=True)
        os.makedirs(heads)
        for n in names:
            if n.endswith("_head.webp"):
                shutil.copy2(os.path.join(char3d, n), heads)
    man = []
    for f in sorted(os.listdir(out)):
        p = os.path.join(out, f)
        b = open(p, "rb").read()
        h = hashlib.sha256(b).hexdigest()
        stem, ext = os.path.splitext(f)
        name = f"{stem}-{h[:16]}{ext}"
        z = gzip.compress(b, 9, mtime=0)
        open(os.path.join(out, name + ".gz"), "wb").write(z)
        os.remove(p)
        man.append({"n": stem, "f": name, "sha": h, "size": len(b), "gz": len(z)})
    json.dump({"packs": man}, open(os.path.join(APK, "world.json"), "w"), separators=(",", ":"))
    for m in man:
        print(f"{m['f']:48s} {m['size'] / 1e6:7.1f} MB  unduh {m['gz'] / 1e6:6.1f} MB")
    print(f"PAKET {len(man)}, unduhan {sum(m['gz'] for m in man) / 1e6:.0f} MB, terpasang {sum(m['size'] for m in man) / 1e6:.0f} MB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
