#!/usr/bin/env python3
"""Salin proyek Godot yang sudah diimpor (godot/) ke world-stage/ untuk dikemas menjadi paket dunia
(tools/make_world_packs.py). Dunia 3D tidak ikut di APK: aplikasi mengunduhnya sendiri (WorldPack.kt).

Yang dibuang: cache editor, file sumber aset yang sudah punya hasil impor (.glb/.gltf/.png
dengan file .import di sebelahnya) dan .bin glTF. Runtime Godot memuat hasil impor di
.godot/imported lewat file .import, jadi paket cukup memuat itu saja.
"""
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "godot")
DST = os.path.join(ROOT, "world-stage")
SKIP_DIRS = {os.path.join(".godot", d) for d in ("editor", "shader_cache", "exported")}


def main() -> int:
    if not os.path.exists(os.path.join(SRC, ".godot", "imported")):
        print("godot/.godot/imported tidak ada: jalankan impor Godot dulu", file=sys.stderr)
        return 1
    if os.path.exists(DST):
        shutil.rmtree(DST)
    total = 0
    count = 0
    for base, dirs, files in os.walk(SRC):
        rel_base = os.path.relpath(base, SRC)
        dirs[:] = [d for d in dirs if os.path.normpath(os.path.join(rel_base, d)) not in SKIP_DIRS]
        for f in files:
            rel = os.path.normpath(os.path.join(rel_base, f))
            if f == ".gitignore" or f.endswith(".bin") and not rel.startswith(".godot"):
                continue
            if os.path.exists(os.path.join(base, f + ".import")):
                continue  # sumber aset: diganti hasil impor
            out = os.path.join(DST, rel)
            os.makedirs(os.path.dirname(out), exist_ok=True)
            if rel.startswith(os.path.join(".godot", "imported")) and f.endswith(".md5"):
                continue  # hanya dipakai editor
            if f.endswith(".s3tc.ctex"):
                continue  # format GPU desktop; ponsel memakai .etc2.ctex
            if f.endswith(".import"):
                with open(os.path.join(base, f), encoding="utf-8") as src:
                    lines = [ln for ln in src if not ln.startswith("path.s3tc=")]
                with open(out, "w", encoding="utf-8") as dst:
                    dst.writelines(lines)
            else:
                shutil.copy2(os.path.join(base, f), out)
            total += os.path.getsize(out)
            count += 1
    print(f"staged {count} files, {total / 1e6:.1f} MB -> {DST}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
