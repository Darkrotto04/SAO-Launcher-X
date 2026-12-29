#!/usr/bin/env python3
"""Tekstur lingkungan 3D (hasilnya di-commit di godot/textures).

Sumber: Poly Haven (CC0) lewat repo publik nginetechnologies/pack-zoo-polyhaven.nplugin.
Warna dinormalkan ke rata-rata tetap (MEAN) supaya shader bisa mengalikan dengan warna
palet kota/area; peta normal dikecilkan apa adanya.

Pakai: python3 tools/make_env_textures.py [folder unduhan]
"""
import os
import sys
import urllib.request

import numpy as np
from PIL import Image

BASE = "https://media.githubusercontent.com/media/nginetechnologies/pack-zoo-polyhaven.nplugin/HEAD/Assets/Source/PH_Materials"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "godot", "textures")
MEAN = 0.6
# nama keluaran: (sumber, ukuran, sisa warna asli 0-1, kontras)
SET = {
    "grass": ("Leafy_Grass", 1024, 0.35, 0.9),
    "forest": ("Forest_Ground_1", 1024, 0.3, 0.9),
    "dirt": ("Rocky_Trail_1", 1024, 0.5, 0.9),
    "sand": ("Coast_Sand_1", 512, 0.5, 0.8),
    "rock": ("Rock_Boulder_Dry", 1024, 0.5, 1.0),
    "cobble": ("Cobblestone_Floor_8", 1024, 0.7, 0.9),
    "ashlar": ("Rock_Tile_Floor", 512, 0.7, 0.9),
    "fieldstone": ("Castle_Wall_Slate", 512, 0.7, 0.9),
    "brick": ("Castle_Brick_1", 512, 0.6, 0.85),
    "sandstone": ("Sandstone_Blocks_5", 512, 0.6, 0.9),
    "plaster": ("Medieval_Wall_1", 512, 0.6, 0.6),
    "wood": ("Dark_Wooden_Planks", 512, 0.6, 1.1),
    "tile": ("Roof_9", 512, 0.6, 0.9),
    "slate": ("Grey_Roof_Tiles_2", 512, 0.6, 1.0),
    "shingle": ("Roof_Slate_2", 512, 0.6, 1.0),
    "flag": ("Monastery_Stone_Floor", 512, 0.6, 1.0),
    "bark": ("Bark_Willow_1", 512, 0.5, 0.9),
    "marble": ("Marble_1", 512, 0.6, 1.0),
}


def fetch(cache: str, name: str, kind: str) -> Image.Image:
    path = os.path.join(cache, f"T_{name}_{kind}.png")
    if not os.path.exists(path):
        urllib.request.urlretrieve(f"{BASE}/{name}/T_{name}_{kind}.png", path)
    return Image.open(path).convert("RGB")


def main() -> None:
    cache = sys.argv[1] if len(sys.argv) > 1 else "/tmp/ph"
    os.makedirs(cache, exist_ok=True)
    os.makedirs(OUT, exist_ok=True)
    for out, (src, size, keep, contrast) in SET.items():
        a = np.asarray(fetch(cache, src, "D").resize((size, size), Image.LANCZOS), np.float32) / 255.0
        lum = a.mean(axis=2, keepdims=True)
        # ratakan bercak besar supaya pengulangan tidak kelihatan
        small = Image.fromarray((np.clip(lum[..., 0], 0, 1) * 255).astype(np.uint8)).resize((4, 4), Image.BOX)
        big = np.asarray(small.resize((size, size), Image.BICUBIC), np.float32)[..., None] / 255.0
        lum_flat = lum / np.maximum(big, 0.02)
        lum_flat /= lum_flat.mean()
        chroma = a / np.maximum(lum, 0.02)
        chroma /= chroma.reshape(-1, 3).mean(axis=0)
        rel = np.power(np.maximum(lum_flat, 0.0), contrast) * (1.0 + (chroma - 1.0) * keep)
        rel /= rel.mean()
        Image.fromarray((np.clip(rel * MEAN, 0, 1) * 255).astype(np.uint8)).save(os.path.join(OUT, f"{out}_c.jpg"), quality=88)
        fetch(cache, src, "N").resize((size, size), Image.LANCZOS).save(os.path.join(OUT, f"{out}_n.jpg"), quality=90)
        print(out, src, size)


if __name__ == "__main__":
    main()
