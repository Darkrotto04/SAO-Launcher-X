extends RefCounted
## Data Floor 1 untuk dunia 3D. Sama dengan FieldRegions.kt (2D): nama, level, sub-zona, mini boss,
## boss utama, kolam, posisi di peta dunia (arah gerbang) dan tetangga.

const W := 420.0   # lebar area (m)
const H := 300.0   # panjang area (m)

## Statistik dasar monster Floor 1 (Bestiary.floor1): hp, atk, def, exp, gold, level dasar.
const MOBS := {
	"boar": {"name": "Wild Boar", "lv": 1, "hp": 60, "atk": 10, "def": 3, "exp": 20, "col": 15},
	"slime": {"name": "Blue Slime", "lv": 2, "hp": 75, "atk": 12, "def": 2, "exp": 28, "col": 18},
	"wolf": {"name": "Dire Wolf", "lv": 3, "hp": 95, "atk": 15, "def": 5, "exp": 40, "col": 25, "drop": "travel_boots", "chance": 0.05},
	"hornet": {"name": "Giant Hornet", "lv": 4, "hp": 110, "atk": 18, "def": 6, "exp": 55, "col": 30, "drop": "silver_ring", "chance": 0.06},
	"kobold": {"name": "Kobold Scout", "lv": 5, "hp": 140, "atk": 21, "def": 8, "exp": 70, "col": 40, "drop": "steel_rapier", "chance": 0.10},
	"treant": {"name": "Little Treant", "lv": 7, "hp": 200, "atk": 25, "def": 11, "exp": 110, "col": 60, "drop": "sage_pendant", "chance": 0.10},
	"chief": {"name": "Kobold Chieftain", "lv": 9, "hp": 380, "atk": 32, "def": 14, "exp": 260, "col": 180, "drop": "iron_helm", "chance": 0.35},
}

## Posisi di peta dunia (0..1) untuk arah gerbang.
const MAP := {
	"TOWN": Vector2(0.50, 0.84), "PORT": Vector2(0.86, 0.42), "FORTRESS": Vector2(0.14, 0.50), "SYLVARIA": Vector2(0.54, 0.26),
	"PLAINS": Vector2(0.48, 0.62), "MINES": Vector2(0.80, 0.70), "RUINS": Vector2(0.30, 0.64), "LAKE": Vector2(0.66, 0.54),
	"HIVE": Vector2(0.78, 0.50), "WOODS": Vector2(0.40, 0.42), "DUNGEON": Vector2(0.14, 0.14), "LAIR": Vector2(0.26, 0.20),
	"PASTURE": Vector2(0.30, -0.4),
}

const CITY_NAMES := {
	"TOWN": "Kota Dawnhold", "PORT": "Pelabuhan Marisa", "FORTRESS": "Benteng Ironcrest", "SYLVARIA": "Desa Sylvaria",
	"PASTURE": "Tangga Aincrad · Floor 2",
}

const LINKS := [
	["TOWN", "PLAINS"], ["PLAINS", "MINES"], ["MINES", "PORT"], ["PLAINS", "WOODS"], ["WOODS", "LAIR"], ["WOODS", "FORTRESS"],
	["PLAINS", "RUINS"], ["PLAINS", "LAKE"], ["LAKE", "PORT"], ["WOODS", "SYLVARIA"], ["SYLVARIA", "LAIR"], ["LAKE", "HIVE"],
	["LAIR", "DUNGEON"], ["LAIR", "PASTURE"],
]

## biome: meadow / lake / highland / forest / hive / lair / dungeon
const AREAS := {
	"PLAINS": {
		"name": "Padang Verdant", "lv": [1, 6], "biome": "meadow", "amp": 5.0, "trees": 0.5, "flowers": 1.0,
		"mood": "Padang hijau berangin dengan kincir tua dan kolam jernih.",
		"zones": [["Padang Rumput", 0.45, 0.66, "boar", 0.05], ["Tepi Kolam", 0.72, 0.42, "slime", 0.45], ["Bukit Angin", 0.24, 0.30, "wolf", 0.85]],
		"bosses": [["Raja Babi Hutan", "boar", 0.58, 0.80, 1, "u_boar_tusk"], ["Slime Raksasa", "slime", 0.80, 0.55, 1, "u_slime_core"], ["Serigala Padang", "wolf", 0.14, 0.22, 1, "u_gale_fang"]],
		"pond": [0.72, 0.30, 40.0, 26.0], "hub": [0.5, 0.5],
	},
	"LAKE": {
		"name": "Danau Cermin", "lv": [5, 12], "biome": "lake", "amp": 4.0, "trees": 0.6, "flowers": 0.8,
		"mood": "Danau luas sebening cermin, dermaga kayu dan rawa bakau.",
		"zones": [["Pantai Cermin", 0.22, 0.84, "slime", 0.05], ["Rawa Bakau", 0.80, 0.80, "slime", 0.5], ["Tebing Tawon", 0.84, 0.22, "hornet", 0.9]],
		"bosses": [["Slime Kristal", "slime", 0.10, 0.92, 1, "u_mirror_veil"], ["Ratu Lumpur", "slime", 0.90, 0.90, 1, "u_mud_mail"], ["Penjaga Tebing", "hornet", 0.70, 0.10, 1, "u_tide_bow"]],
		"pond": [0.45, 0.48, 95.0, 62.0], "hub": [0.5, 0.88],
	},
	"MINES": {
		"name": "Bukit Tembaga", "lv": [8, 16], "biome": "highland", "amp": 13.0, "trees": 0.35, "flowers": 0.2,
		"mood": "Bukit berbatu kemerahan, rel tambang dan gua bijih tembaga.",
		"zones": [["Lereng Tembaga", 0.28, 0.40, "kobold", 0.05], ["Celah Serigala", 0.50, 0.78, "wolf", 0.45], ["Tambang Dalam", 0.70, 0.40, "kobold", 0.8]],
		"bosses": [["Mandor Kobold", "kobold", 0.18, 0.20, 1, "u_foreman_pick"], ["Serigala Tembaga", "wolf", 0.36, 0.90, 1, "u_copper_greaves"], ["Penambang Gila", "kobold", 0.62, 0.20, 1, "u_lantern_charm"], ["Bronzefang, Raja Tambang", "chief", 0.86, 0.84, 2, "u_bronzefang_crown"]],
		"hub": [0.45, 0.5],
	},
	"RUINS": {
		"name": "Reruntuhan Kuno", "lv": [10, 18], "biome": "ruins", "amp": 9.0, "trees": 0.6, "flowers": 0.4,
		"mood": "Pilar runtuh, kristal liar ungu dan kuil peradaban lama.",
		"zones": [["Halaman Pilar", 0.62, 0.38, "treant", 0.05], ["Makam Sunyi", 0.55, 0.80, "wolf", 0.45], ["Kuil Runtuh", 0.32, 0.62, "treant", 0.8]],
		"bosses": [["Treant Lumut", "treant", 0.70, 0.20, 1, "u_moss_shield"], ["Serigala Hantu", "wolf", 0.66, 0.90, 1, "u_ghost_cloak"], ["Golem Pilar", "treant", 0.30, 0.84, 1, "u_pillar_hammer"], ["Eldroot, Treant Purba", "treant", 0.13, 0.42, 2, "u_eldroot_staff"]],
		"hub": [0.42, 0.45],
	},
	"WOODS": {
		"name": "Hutan Bisikan", "lv": [12, 22], "biome": "forest", "amp": 7.0, "trees": 2.6, "flowers": 0.3,
		"mood": "Hutan lebat yang berbisik, dengan Pohon Tua raksasa di tengahnya.",
		"zones": [["Rimba Serigala", 0.28, 0.30, "wolf", 0.15], ["Hutan Treant", 0.72, 0.34, "treant", 0.55], ["Lembah Babi Besi", 0.50, 0.78, "boar", 0.9]],
		"bosses": [["Alpha Serigala", "wolf", 0.18, 0.45, 1, "u_alpha_pelt"], ["Treant Berbisik", "treant", 0.84, 0.50, 1, "u_whisper_bow"], ["Babi Taring Besi", "boar", 0.40, 0.90, 1, "u_ironhide_boots"]],
		"hub": [0.5, 0.5],
	},
	"HIVE": {
		"name": "Sarang Tawon", "lv": [16, 26], "biome": "hive", "amp": 10.0, "trees": 0.5, "flowers": 0.9,
		"mood": "Tebing kuning penuh sarang tawon raksasa dan aliran madu.",
		"zones": [["Padang Madu", 0.30, 0.62, "hornet", 0.1], ["Gua Lilin", 0.60, 0.28, "slime", 0.5], ["Takhta Ratu", 0.76, 0.72, "hornet", 0.9]],
		"bosses": [["Tawon Baja", "hornet", 0.18, 0.80, 1, "u_steel_wing"], ["Slime Madu", "slime", 0.48, 0.14, 1, "u_honey_helm"], ["Ratu Tawon", "hornet", 0.86, 0.86, 1, "u_queen_stinger"]],
		"hub": [0.45, 0.5],
	},
	"LAIR": {
		"name": "Dataran Kobold", "lv": [20, 30], "biome": "lair", "amp": 9.0, "trees": 0.45, "flowers": 0.2,
		"mood": "Dataran tinggi kobold: kemah, api unggun dan tebing salju di utara.",
		"zones": [["Kamp Kobold", 0.45, 0.58, "kobold", 0.1], ["Kandang Serigala", 0.72, 0.80, "wolf", 0.5], ["Tebing Salju", 0.55, 0.14, "wolf", 0.9]],
		"bosses": [["Kapten Kobold", "kobold", 0.36, 0.70, 1, "u_captain_shield"], ["Pawang Serigala", "wolf", 0.92, 0.80, 1, "u_tamer_whip"], ["Dukun Kobold", "kobold", 0.40, 0.10, 1, "u_shaman_mask"]],
		"hub": [0.5, 0.5],
	},
	"DUNGEON": {
		"name": "Labirin Kobold", "lv": [26, 36], "biome": "dungeon", "amp": 0.0, "trees": 0.0, "flowers": 0.0,
		"mood": "Labirin batu. Kobold Overlord menunggu di ruang utara.",
		"zones": [["Lorong Luar", 0.50, 0.75, "kobold", 0.2], ["Lorong Tengah", 0.45, 0.55, "kobold", 0.55], ["Ruang Penjaga", 0.50, 0.38, "kobold", 0.9]],
		"bosses": [["Kobold Overlord", "chief", 0.5, 0.08, 2, "u_overlord_cleaver"]],
		"hub": [0.9, 0.85],
	},
}

static func is_field(id: String) -> bool:
	return AREAS.has(id)

## Kota Floor 1 yang punya versi 3D.
const CITIES := {
	"TOWN": "Kota Dawnhold", "PORT": "Pelabuhan Marisa", "FORTRESS": "Benteng Ironcrest", "SYLVARIA": "Desa Sylvaria",
}

static func is_city(id: String) -> bool:
	return CITIES.has(id)

## Data area untuk kota (bentuknya sama dengan AREAS agar world.gd bisa memakainya).
static func city_area(id: String) -> Dictionary:
	return {
		"name": CITIES[id], "lv": [1, 1], "biome": "city", "amp": 0.0, "trees": 0.0,
		"flowers": 0.8 if id == "SYLVARIA" else 0.5, "mood": "Zona aman · kota", "zones": [], "bosses": [], "hub": [0.5, 0.5],
	}

static func neighbors(id: String) -> Array:
	var out := []
	for l in LINKS:
		if l[0] == id:
			out.append(l[1])
		elif l[1] == id:
			out.append(l[0])
	return out

static func display_name(id: String) -> String:
	var n: String = AREAS[id]["name"] if AREAS.has(id) else str(CITY_NAMES.get(id, id))
	var tree := Engine.get_main_loop() as SceneTree
	if tree and tree.root.has_node("Bridge"):
		return tree.root.get_node("Bridge").call("t", n)
	return n

## Statistik monster setara level (rumus sama dengan FieldEngine.scaledRaw).
static func mob_stats(mob: String, level: int) -> Dictionary:
	var b: Dictionary = MOBS.get(mob, MOBS["boar"])
	var bonus: int = max(0, level - int(b["lv"]))
	return {
		"id": mob, "name": b["name"], "level": max(level, 1),
		"hp": int(b["hp"] * (1.0 + bonus * 0.2)), "atk": int(b["atk"] * (1.0 + bonus * 0.1)),
		"def": int(b["def"] * (1.0 + bonus * 0.08)), "exp": int(b["exp"] * (1.0 + bonus * 0.3)),
		"col": int(b["col"] * (1.0 + bonus * 0.18)),
		"drop": b.get("drop", ""), "dropChance": b.get("chance", 0.0), "boss": 0,
	}

## Boss: rank 1 = mini boss (HP ×6), rank 2 = boss utama (HP ×16) — sama dengan FieldEngine.bossDef.
static func boss_stats(mob: String, name: String, level: int, rank: int, drop: String) -> Dictionary:
	var s := mob_stats(mob, level)
	s["name"] = name
	s["boss"] = rank
	s["drop"] = drop
	if rank == 2:
		s["hp"] *= 16; s["atk"] = int(s["atk"] * 1.8); s["def"] = int(s["def"] * 1.5); s["exp"] *= 15; s["col"] *= 15
		s["dropChance"] = 0.35
	else:
		s["hp"] *= 6; s["atk"] = int(s["atk"] * 1.4); s["def"] = int(s["def"] * 1.25); s["exp"] *= 5; s["col"] *= 5
		s["dropChance"] = 0.15
	return s
