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
fetch KayKit-Furniture-Bits-1.0 96d5930a8dbdb363409bbc2d3341718b00e17c9c furn
fetch KayKit-Dungeon-Remastered-1.0 b0ca9bd96a8072ab36a3a5464f00ed1e06a16d07 dun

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
# Interior rumah, Inn, Bar, toko (perabot + properti dungeon)
mkdir -p "$DEST/interior"
cp "$TMP"/furn/addons/kaykit_furniture_bits/Assets/gltf/* "$DEST/interior/"
DUN="$TMP/dun/addons/kaykit_dungeon_remastered/Assets/gltf"
for n in keg keg_decorated barrel_large barrel_large_decorated barrel_small barrel_small_stack table_long table_long_decorated_A \
  table_long_tablecloth table_long_tablecloth_decorated_A table_medium_tablecloth table_medium_tablecloth_decorated_B table_small_decorated_A \
  stool chair candle_lit candle_triple torch_mounted shelf_large shelf_small_candles shelves chest chest_gold crates_stacked \
  box_large box_small_decorated box_stacked bottle_A_brown bottle_A_green bottle_B_green bottle_C_brown plate_food_A plate_food_B \
  plate_stack sword_shield sword_shield_gold wall_shelves bed_decorated bed_frame coin_stack_large coin_stack_medium \
  trunk_large_A trunk_medium_B pillar_decorated banner_patternA_red banner_patternB_blue banner_shield_green banner_triple_yellow; do
  if [ -f "$DUN/$n.gltf.glb" ]; then cp "$DUN/$n.gltf.glb" "$DEST/interior/$n.glb"; else cp "$DUN/$n.glb" "$DEST/interior/$n.glb"; fi
done
cp "$TMP"/adv/addons/kaykit_character_pack_adventures/LICENSE.txt "$DEST/LICENSE_KayKit_Adventurers.txt"
cp "$TMP"/hex/addons/kaykit_medieval_hexagon_pack/LICENSE.txt "$DEST/LICENSE_KayKit_Hexagon.txt" 2>/dev/null || true
echo "3D assets ready: $(find "$DEST" -type f | wc -l) files, $(du -sh "$DEST" | cut -f1)"
