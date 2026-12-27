#!/usr/bin/env bash
# Ambil aset 3D CC0 (KayKit oleh Kay Lousberg) ke godot/assets/.
# Dijalankan di GitHub Actions sebelum impor Godot. Commit dikunci agar build bisa diulang.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/godot/assets"
TMP="${TMPDIR:-/tmp}/kaykit"
mkdir -p "$TMP" "$DEST/chars" "$DEST/enemies" "$DEST/props"

fetch() { # repo commit dir
  if [ ! -d "$TMP/$3/.git" ]; then
    git init -q "$TMP/$3"
    git -C "$TMP/$3" remote add origin "https://github.com/KayKit-Game-Assets/$1"
  fi
  git -C "$TMP/$3" fetch -q --depth 1 origin "$2"
  git -C "$TMP/$3" checkout -q FETCH_HEAD
}

fetch KayKit-Character-Pack-Adventures-1.0 672074b73ba276876a19e8816ecdc5241817ab47 adv
fetch KayKit-Character-Pack-Skeletons-1.0 15b62b9bad122f72926c10fb14d622c73819fa54 skel
fetch KayKit-Medieval-Hexagon-Pack-1.0 84fa4e91af6a88989be7c99e0891cede11f2ca38 hex

cp "$TMP"/adv/addons/kaykit_character_pack_adventures/Characters/gltf/{Knight,Barbarian,Mage,Rogue,Rogue_Hooded}.glb "$DEST/chars/"
cp "$TMP"/skel/addons/kaykit_character_pack_skeletons/Characters/gltf/{Skeleton_Minion,Skeleton_Warrior,Skeleton_Rogue,Skeleton_Mage}.glb "$DEST/enemies/"

SKA="$TMP/skel/addons/kaykit_character_pack_skeletons/Assets/gltf"
for w in Skeleton_Blade Skeleton_Axe Skeleton_Shield_Small_A Skeleton_Shield_Large_A; do
  cp "$SKA/$w.gltf" "$SKA/$w.bin" "$DEST/enemies/"
done
cp "$SKA/skeleton_texture.png" "$DEST/enemies/"
HEX="$TMP/hex/addons/kaykit_medieval_hexagon_pack/Assets/gltf"
# Dekorasi alam & properti (pohon, batu, bukit, gunung, tenda, pagar, peti, bendera)
for d in nature props; do
  mkdir -p "$DEST/props/$d"
  cp "$HEX/decoration/$d/"* "$DEST/props/$d/"
done
# Bangunan: hanya varian biru + netral (untuk desa, kincir, menara, tambang, reruntuhan)
mkdir -p "$DEST/props/buildings"
for f in "$HEX"/buildings/*/*; do
  b="$(basename "$f")"
  case "$b" in
    *_green.*|*_red.*|*_yellow.*) continue ;;
  esac
  cp "$f" "$DEST/props/buildings/"
done
cp "$TMP"/adv/addons/kaykit_character_pack_adventures/LICENSE.txt "$DEST/LICENSE_KayKit_Adventurers.txt"
cp "$TMP"/hex/addons/kaykit_medieval_hexagon_pack/LICENSE.txt "$DEST/LICENSE_KayKit_Hexagon.txt" 2>/dev/null || true
echo "3D assets ready: $(find "$DEST" -type f | wc -l) files, $(du -sh "$DEST" | cut -f1)"
