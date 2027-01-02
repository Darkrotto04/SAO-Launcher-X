#!/usr/bin/env bash
# CI: ambil aset 3D + Godot 4.5.1, impor proyek, uji jalan (--smoke), lalu stage ke app/godot-assets.
# SAO_SHOTS=<dir> + xvfb: ikut ambil tangkapan layar tiap area (renderer OpenGL).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
bash tools/fetch_3d_assets.sh
# karakter anime (VRoid CC0); bila gagal game memakai model KayKit
bash tools/fetch_vroid.sh || echo "::warning::model VRoid tidak tersedia, memakai KayKit"
# ikon HUD bergambar (dibuat dari kode, tidak di-commit karena assets/ di-ignore)
python3 -c "import PIL" 2>/dev/null || python3 -m pip install --quiet pillow || python3 -m pip install --quiet --break-system-packages pillow
python3 tools/make_hud_icons.py
python3 tools/make_skill_art.py
python3 tools/goods_art.py
GD="${RUNNER_TEMP:-/tmp}/godot"
if [ ! -x "$GD/godot" ]; then
  mkdir -p "$GD"
  curl -sSL -o "$GD/g.zip" https://github.com/godotengine/godot/releases/download/4.5.1-stable/Godot_v4.5.1-stable_linux.x86_64.zip
  unzip -q -o "$GD/g.zip" -d "$GD"
  mv "$GD"/Godot_v4.5.1-stable_linux.x86_64 "$GD/godot"
  chmod +x "$GD/godot"
fi
G="$GD/godot"
echo "::group::Godot import"
"$G" --headless --path godot --import 2>&1 | tail -40 || true
echo "::endgroup::"
echo "::group::Smoke test"
set +e
"$G" --headless --path godot --quit-after 6000 -- --smoke > smoke.log 2>&1
set -e
cat smoke.log | grep -v "^$" | tail -80
echo "::endgroup::"
if grep -qE "SCRIPT ERROR|Parse Error|Failed to load script|Invalid call|Invalid access|Invalid get index|Invalid set index" smoke.log; then
  echo "::error::GDScript error di smoke test"; grep -nE -A3 "SCRIPT ERROR|Parse Error|Failed to load" smoke.log | head -60; exit 1
fi
grep -q "SMOKE OK" smoke.log || { echo "::error::smoke test tidak selesai"; exit 1; }
if [ -n "${SAO_SHOTS:-}" ]; then
  mkdir -p "$SAO_SHOTS"
  set +e
  timeout 900 xvfb-run -a -s "-screen 0 1280x720x24" "$G" --path godot --rendering-driver opengl3 --rendering-method gl_compatibility \
    --resolution 1280x720 --quit-after 9000 -- --smoke > shots.log 2>&1
  set -e
  grep -E "SMOKE|SHADER ERROR|SCRIPT ERROR|ERROR" shots.log | head -60 || true
  ls -la "$SAO_SHOTS" || true
fi
# Potret 3D kelas (16 sudut, WebP) untuk layar akun/pembuatan karakter di launcher.
# Butuh layar virtual (xvfb); tanpa itu launcher memakai avatar 2D.
if command -v xvfb-run > /dev/null; then
  BAKE_DIR="$PWD/world-char3d"
  rm -rf "$BAKE_DIR"; mkdir -p "$BAKE_DIR"
  set +e
  SAO_BAKE="$BAKE_DIR" xvfb-run -a -s "-screen 0 1280x720x24" "$G" --path godot --rendering-driver opengl3 --rendering-method gl_compatibility \
    --resolution 640x480 --quit-after 20000 -- --bake > bake.log 2>&1
  set -e
  grep -E "BAKE|SCRIPT ERROR|Parse Error" bake.log | head -20 || true
  ls "$BAKE_DIR" | wc -l
  # mode pratinjau Change Look (3D)
  set +e
  SAO_BAKE="" xvfb-run -a -s "-screen 0 1280x720x24" "$G" --path godot --rendering-driver opengl3 --rendering-method gl_compatibility \
    --resolution 1280x720 --quit-after 1500 -- --preview > preview.log 2>&1
  set -e
  set +e
  SAO_BAKE="" xvfb-run -a -s "-screen 0 1280x720x24" "$G" --path godot --rendering-driver opengl3 --rendering-method gl_compatibility \
    --resolution 1280x720 --quit-after 1500 -- --creator >> preview.log 2>&1
  set -e
  # mode potret akun (render ulang gambar akun di launcher)
  set +e
  SAO_BAKE="${RUNNER_TEMP:-/tmp}/portraits" xvfb-run -a -s "-screen 0 1280x720x24" "$G" --path godot --rendering-driver opengl3 --rendering-method gl_compatibility \
    --resolution 640x480 --quit-after 3000 -- --portraits >> preview.log 2>&1
  set -e
  grep -q "PORTRAITS OK" preview.log || { echo "::error::mode potret akun tidak selesai"; exit 1; }
  grep -E "PREVIEW OK|SCRIPT ERROR|Parse Error" preview.log | head -10 || true
  if grep -qE "SCRIPT ERROR|Parse Error" preview.log; then echo "::error::GDScript error di mode pratinjau"; grep -A3 -E "SCRIPT ERROR|Parse Error" preview.log | head -30; exit 1; fi
  if [ -n "${SAO_SHOTS:-}" ]; then
    mkdir -p "$SAO_SHOTS/bake"; cp "$BAKE_DIR"/*_0.webp "$BAKE_DIR"/*_4.webp "$SAO_SHOTS/bake/" 2>/dev/null || true
  fi
fi
python3 tools/stage_godot.py
python3 tools/make_world_packs.py "$G" world-out "$PWD/world-char3d"
# uji dari paket, persis seperti di HP (--main-pack + --packs)
T="$(mktemp -d)"
for f in world-out/*.pck.gz; do gunzip -c "$f" > "$T/$(basename "$f" .gz)"; done
ls "$T"/*.pck | grep -v "/core-" > "$T/list.txt"
set +e
(cd "$T" && timeout 600 "$G" --headless --main-pack "$T"/core-*.pck --quit-after 6000 -- "--packs=$T/list.txt" --smoke --areas=TOWN,PLAINS) > packs.log 2>&1
set -e
grep -E "PACKS|SMOKE OK" packs.log || true
if ! grep -q "PACKS OK" packs.log || ! grep -q "SMOKE OK" packs.log || grep -qE "PACKS gagal|SCRIPT ERROR|Parse Error|Failed to load" packs.log; then
  echo "::error::dunia 3D gagal berjalan dari paket"; grep -vE "^$" packs.log | tail -40; exit 1
fi
rm -rf "$T"
