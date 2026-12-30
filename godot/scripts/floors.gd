extends RefCounted
## Data peta semua lantai Aincrad untuk PETA FLOOR dan WORLD MAP. Nama, level, posisi, dan jalur
## sama dengan WorldArea / WORLD_LINKS / AINCRAD_FLOORS di SaoWorldMapScreen.kt.

## nama, tema, level, warna daratan, posisi pulau di World Map (0..1), ukuran pulau
const FLOORS := [
	{"name": "Padang Awal", "theme": "4 kota, 8 area open world, dan Labirin Kobold.", "lv": "LV 1-36", "land": Color("7fb04a"), "at": Vector2(0.13, 0.74), "r": 1.0},
	{"name": "Urbus", "theme": "Kota Urbus, 6 area open world, dan Labirin Taurus.", "lv": "LV 30-52", "land": Color("cf9360"), "at": Vector2(0.38, 0.80), "r": 0.97},
	{"name": "Archos", "theme": "Archos Citadel, 6 area open world, dan Labirin Akar.", "lv": "LV 50-72", "land": Color("3f8a4a"), "at": Vector2(0.62, 0.72), "r": 0.94},
	{"name": "Tidewater", "theme": "Kota kanal bergondola, 6 area open world, dan Labirin Pasang.", "lv": "LV 70-92", "land": Color("4fa9cf"), "at": Vector2(0.40, 0.47), "r": 0.88},
	{"name": "Ashenreach", "theme": "Reruntuhan kota batu penuh relik kuno.", "lv": "LV 90-115", "land": Color("a08f86"), "at": Vector2(0.13, 0.37), "r": 0.84},
	{"name": "Cogspire", "theme": "Kastel teka-teki dan mesin jam raksasa.", "lv": "LV 115-145", "land": Color("8fa0ab"), "at": Vector2(0.37, 0.19), "r": 0.80},
	{"name": "Kahyangan Nirvana", "theme": "Pulau di atas awan: kuil emas, taman surga, dan Gerbang Nirvana.", "lv": "LV 145-200", "land": Color("f0dca0"), "at": Vector2(0.77, 0.30), "r": 1.35},
]

## id: [nama, level, posisi, kota?]
const NODES := {
	1: {
		"TOWN": ["Kota Dawnhold", "", Vector2(0.50, 0.84), true], "PORT": ["Pelabuhan Marisa", "", Vector2(0.86, 0.42), true],
		"FORTRESS": ["Benteng Ironcrest", "", Vector2(0.14, 0.50), true], "SYLVARIA": ["Desa Sylvaria", "", Vector2(0.54, 0.26), true],
		"PLAINS": ["Padang Verdant", "LV 1-6", Vector2(0.48, 0.62), false], "MINES": ["Bukit Tembaga", "LV 8-16", Vector2(0.80, 0.70), false],
		"RUINS": ["Reruntuhan Kuno", "LV 10-18", Vector2(0.30, 0.64), false], "LAKE": ["Danau Cermin", "LV 5-12", Vector2(0.66, 0.54), false],
		"HIVE": ["Sarang Tawon", "LV 16-26", Vector2(0.78, 0.50), false], "WOODS": ["Hutan Bisikan", "LV 12-22", Vector2(0.40, 0.42), false],
		"DUNGEON": ["Labirin Kobold", "LV 26-36", Vector2(0.14, 0.14), false], "LAIR": ["Dataran Kobold", "LV 20-30", Vector2(0.26, 0.20), false],
	},
	2: {
		"URBUS": ["Kota Urbus", "", Vector2(0.52, 0.84), true], "PASTURE": ["Padang Banteng", "LV 30-35", Vector2(0.50, 0.60), false],
		"MESA": ["Dataran Meja Batu", "LV 32-38", Vector2(0.22, 0.62), false], "CANYON": ["Ngarai Angin", "LV 35-41", Vector2(0.80, 0.66), false],
		"MARSH": ["Rawa Kabut", "LV 37-43", Vector2(0.80, 0.34), false], "VALLEY": ["Lembah Taran", "LV 39-45", Vector2(0.48, 0.38), false],
		"GORGE": ["Jurang Kristal", "LV 42-48", Vector2(0.20, 0.30), false], "LABYRINTH2": ["Labirin Taurus", "LV 46-52", Vector2(0.40, 0.12), false],
	},
	3: {
		"ARCHOS": ["Archos Citadel", "", Vector2(0.50, 0.52), true], "GLADE": ["Rimba Menara", "LV 50-55", Vector2(0.50, 0.88), false],
		"FALLS": ["Tebing Air Terjun", "LV 52-58", Vector2(0.84, 0.70), false], "MOOR": ["Padang Bulan", "LV 55-61", Vector2(0.16, 0.70), false],
		"FROST": ["Puncak Beku", "LV 57-63", Vector2(0.84, 0.30), false], "HOLLOW": ["Lembah Laba-laba", "LV 59-65", Vector2(0.18, 0.32), false],
		"ELFWOOD": ["Hutan Peri Gelap", "LV 61-67", Vector2(0.58, 0.18), false], "LABYRINTH3": ["Labirin Akar", "LV 66-72", Vector2(0.30, 0.10), false],
	},
	4: {
		"TIDEWATER": ["Kota Tidewater", "", Vector2(0.50, 0.52), true],
		"REEF": ["Karang Dangkal", "LV 70-75", Vector2(0.50, 0.88), false],
		"LAGOON": ["Laguna Teratai", "LV 72-78", Vector2(0.16, 0.70), false],
		"MANGROVE": ["Hutan Bakau", "LV 75-81", Vector2(0.18, 0.32), false],
		"WRECK": ["Teluk Kapal Karam", "LV 77-83", Vector2(0.84, 0.70), false],
		"PEARL": ["Lembah Mutiara", "LV 79-85", Vector2(0.84, 0.30), false],
		"STORM": ["Tebing Badai", "LV 82-88", Vector2(0.58, 0.18), false],
		"LABYRINTH4": ["Labirin Pasang", "LV 86-92", Vector2(0.30, 0.10), false],
	},
}

const LINKS := [
	["TOWN", "PLAINS"], ["PLAINS", "MINES"], ["MINES", "PORT"], ["PLAINS", "WOODS"], ["WOODS", "LAIR"], ["WOODS", "FORTRESS"],
	["PLAINS", "RUINS"], ["PLAINS", "LAKE"], ["LAKE", "PORT"], ["WOODS", "SYLVARIA"], ["SYLVARIA", "LAIR"], ["LAKE", "HIVE"], ["LAIR", "DUNGEON"],
	["URBUS", "PASTURE"], ["URBUS", "CANYON"], ["PASTURE", "MESA"], ["PASTURE", "CANYON"], ["PASTURE", "VALLEY"], ["CANYON", "MARSH"],
	["VALLEY", "MARSH"], ["VALLEY", "GORGE"], ["MESA", "GORGE"], ["GORGE", "LABYRINTH2"],
	["ARCHOS", "GLADE"], ["ARCHOS", "FALLS"], ["ARCHOS", "MOOR"], ["GLADE", "FALLS"], ["GLADE", "MOOR"], ["FALLS", "FROST"],
	["MOOR", "HOLLOW"], ["FROST", "ELFWOOD"], ["HOLLOW", "ELFWOOD"], ["ELFWOOD", "LABYRINTH3"],
	["TIDEWATER", "REEF"], ["TIDEWATER", "LAGOON"], ["TIDEWATER", "WRECK"], ["REEF", "LAGOON"], ["REEF", "WRECK"], ["LAGOON", "MANGROVE"], ["WRECK", "PEARL"], ["MANGROVE", "STORM"], ["PEARL", "STORM"], ["STORM", "LABYRINTH4"],
]

## Lantai yang sudah punya dunia 3D.
const READY_3D := [1, 2, 3, 4]

static func floor_of(id: String) -> int:
	for f in NODES:
		if (NODES[f] as Dictionary).has(id):
			return f
	return 1

## Garis pantai pulau: poligon tak beraturan yang selalu sama untuk lantai n (jari-jari ±1).
static func coast(n: int, steps := 40) -> PackedVector2Array:
	var out := PackedVector2Array()
	for i in steps:
		var a := TAU * i / steps
		var r := 1.0 + 0.07 * sin(a * 3.0 + n * 1.7) + 0.05 * sin(a * 5.0 + n * 2.9) + 0.03 * sin(a * 9.0 + n * 0.8)
		out.append(Vector2(cos(a), sin(a)) * r)
	return out
