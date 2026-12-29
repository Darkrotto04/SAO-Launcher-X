#!/usr/bin/env bash
# Ambil model contoh VRoid (CC0, VRoid Project / pixiv) lalu ubah jadi GLB ringan di godot/assets/vroid/.
# Sumber: https://github.com/madjin/vrm-samples (commit dikunci). Lisensi CC0 tertulis di metadata tiap file .vrm.
# Bila gagal, game memakai model KayKit seperti sebelumnya.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
COMMIT=e16eb187100149a315ad92c3c9968f1d5baa6c7d
TMP="${TMPDIR:-/tmp}/vroid"
mkdir -p "$TMP" "$ROOT/godot/assets/vroid"
if [ ! -d "$TMP/.git" ]; then
  git init -q "$TMP"
  git -C "$TMP" remote add origin https://github.com/madjin/vrm-samples
fi
for n in Sakurada_Fumiriya HairSample_Male Sendagaya_Shibu Sendagaya_Shino HairSample_Female; do
  [ -s "$TMP/$n.vrm" ] && continue
  if ! git -C "$TMP" cat-file -e "$COMMIT^{commit}" 2>/dev/null; then
    git -C "$TMP" fetch -q --depth 1 --filter=blob:none origin "$COMMIT"
  fi
  git -C "$TMP" show "$COMMIT:vroid/beta/$n.vrm" > "$TMP/$n.vrm.part"
  mv "$TMP/$n.vrm.part" "$TMP/$n.vrm"
done
python3 -c "import numpy, PIL" 2>/dev/null || python3 -m pip install --quiet numpy pillow || python3 -m pip install --quiet --break-system-packages numpy pillow
python3 "$ROOT/tools/make_vroid.py" "$TMP" "$ROOT/godot/assets/vroid"
