#!/usr/bin/env bash
# Hewan beranimasi Quaternius (CC0, opengameart.org) untuk tunggangan & pet di dunia 3D.
# Tidak di-commit: diunduh saat build. File FBX diberi nama sederhana di godot/assets/animals/<nama>.fbx.
# Gagal unduh = dunia 3D memakai makhluk prosedural (beast.gd) seperti sebelumnya.
set -u
OUT="godot/assets/animals"
TMP="$(mktemp -d)"
mkdir -p "$OUT"
URLS=(
  "https://opengameart.org/sites/default/files/Farm%20Animals%20by%20%40Quaternius.zip"
  "https://opengameart.org/sites/default/files/Animal%20Pack%20Vol.2%20by%20%40Quaternius.zip"
)
i=0
for u in "${URLS[@]}"; do
  i=$((i+1))
  if curl -fsSL --retry 3 -o "$TMP/p$i.zip" "$u"; then
    unzip -qo "$TMP/p$i.zip" -d "$TMP/p$i" || echo "animals: unzip gagal $u"
    echo "animals: $(unzip -Z1 "$TMP/p$i.zip" | grep -ic '\.fbx$') fbx dari $u"
    unzip -Z1 "$TMP/p$i.zip" | grep -i '\.fbx$' | head -20
  else
    echo "animals: unduh gagal $u"
  fi
done
for key in horse wolf fox dog cat eagle cow pig sheep llama pug piranha deer stag; do
  f=$(find "$TMP" -iname "*.fbx" | grep -i "/[^/]*${key}[^/]*\.fbx$" | grep -vi "_old\|backup" | head -1)
  if [ -n "$f" ]; then
    cp "$f" "$OUT/$key.fbx"
    tex="$(dirname "$f")"
    find "$tex" -maxdepth 1 -iname "*.png" -exec cp {} "$OUT/" \; 2>/dev/null
  fi
done
ls -la "$OUT"
rm -rf "$TMP"
exit 0
