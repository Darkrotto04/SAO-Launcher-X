extends RefCounted
## Data peta semua lantai Aincrad untuk PETA FLOOR dan WORLD MAP. Nama, level, posisi, dan jalur
## sama dengan WorldArea / WORLD_LINKS / AINCRAD_FLOORS di SaoWorldMapScreen.kt.

## nama, tema, level, warna daratan, posisi pulau di World Map (0..1), ukuran pulau
const FLOORS := [
	{"name": "Padang Awal", "theme": "4 kota, 8 area open world, dan Labirin Kobold.", "lv": "LV 1-36", "land": Color("7fb04a"), "at": Vector2(0.13, 0.74), "r": 1.0},
	{"name": "Medang", "theme": "Kota Medang, 3 desa, 6 area open world, dan Labirin Taurus.", "lv": "LV 30-52", "land": Color("cf9360"), "at": Vector2(0.38, 0.80), "r": 0.97},
	{"name": "Wilwatikta", "theme": "Wilwatikta, 3 desa, 6 area open world, dan Labirin Akar.", "lv": "LV 50-72", "land": Color("3f8a4a"), "at": Vector2(0.62, 0.72), "r": 0.94},
	{"name": "Sriwijaya", "theme": "Kota kanal bergondola, 3 kampung, 6 area open world, dan Labirin Pasang.", "lv": "LV 70-92", "land": Color("4fa9cf"), "at": Vector2(0.40, 0.47), "r": 0.88},
	{"name": "Tambora", "theme": "Kerajaan yang terkubur abu, 3 desa, 6 area open world, dan Labirin Kenangan.", "lv": "LV 90-115", "land": Color("a08f86"), "at": Vector2(0.13, 0.37), "r": 0.84},
	{"name": "Daha", "theme": "Kota waktu Raja Jayabaya, 3 desa, 6 area open world, dan Labirin Roda Waktu.", "lv": "LV 115-145", "land": Color("8fa0ab"), "at": Vector2(0.37, 0.19), "r": 0.80},
	{"name": "Kahyangan Dihyang", "theme": "Pulau di atas awan: kuil emas, taman surga, dan Gerbang Dihyang.", "lv": "LV 145-200", "land": Color("f0dca0"), "at": Vector2(0.77, 0.30), "r": 1.35},
]

## Dunia laut lepas di antara Floor 5 dan 7 (belum dibuka). Tidak memberi Fragment; hadiahnya item kualitas
## tinggi atau scroll skill peringkat Mythos.
const SEA := {"name": "Laut Selatan", "boss": "Nyi Roro Kidul", "at": Vector2(0.605, 0.425), "r": 0.92, "open": false}

## id: [nama, level, posisi, kota?]
const NODES := {
	1: {
		"TOWN": ["Kota Sundapura", "", Vector2(0.50, 0.84), true], "PORT": ["Pelabuhan Hujung Galuh", "", Vector2(0.86, 0.42), true],
		"FORTRESS": ["Benteng Tumapel", "", Vector2(0.14, 0.50), true], "SYLVARIA": ["Desa Tarik", "", Vector2(0.54, 0.26), true],
		"PLAINS": ["Padang Verdant", "LV 1-6", Vector2(0.48, 0.62), false], "MINES": ["Bukit Tembaga", "LV 8-16", Vector2(0.80, 0.70), false],
		"RUINS": ["Reruntuhan Kuno", "LV 10-18", Vector2(0.30, 0.64), false], "LAKE": ["Danau Cermin", "LV 5-12", Vector2(0.66, 0.54), false],
		"HIVE": ["Sarang Tawon", "LV 16-26", Vector2(0.78, 0.50), false], "WOODS": ["Hutan Bisikan", "LV 12-22", Vector2(0.40, 0.42), false],
		"DUNGEON": ["Labirin Kobold", "LV 26-36", Vector2(0.14, 0.14), false], "LAIR": ["Dataran Kobold", "LV 20-30", Vector2(0.26, 0.20), false],
	},
	2: {
		"URBUS": ["Kota Medang", "", Vector2(0.52, 0.84), true], "PASTURE": ["Padang Banteng", "LV 30-35", Vector2(0.50, 0.60), false],
		"MESA": ["Dataran Meja Batu", "LV 32-38", Vector2(0.22, 0.62), false], "CANYON": ["Ngarai Angin", "LV 35-41", Vector2(0.80, 0.66), false],
		"MARSH": ["Rawa Kabut", "LV 37-43", Vector2(0.80, 0.34), false], "VALLEY": ["Lembah Taran", "LV 39-45", Vector2(0.48, 0.38), false],
		"GORGE": ["Jurang Kristal", "LV 42-48", Vector2(0.20, 0.30), false], "LABYRINTH2": ["Labirin Taurus", "LV 46-52", Vector2(0.40, 0.12), false],
		"POHPITU": ["Desa Poh Pitu", "", Vector2(0.16, 0.84), true],
		"WATUGALUH": ["Desa Watugaluh", "", Vector2(0.80, 0.88), true],
		"TAMWLANG": ["Desa Tamwlang", "", Vector2(0.78, 0.13), true],
	},
	3: {
		"ARCHOS": ["Wilwatikta", "", Vector2(0.50, 0.52), true], "GLADE": ["Rimba Menara", "LV 50-55", Vector2(0.50, 0.88), false],
		"FALLS": ["Tebing Air Terjun", "LV 52-58", Vector2(0.84, 0.70), false], "MOOR": ["Padang Bulan", "LV 55-61", Vector2(0.16, 0.70), false],
		"FROST": ["Puncak Beku", "LV 57-63", Vector2(0.84, 0.30), false], "HOLLOW": ["Lembah Laba-laba", "LV 59-65", Vector2(0.18, 0.32), false],
		"ELFWOOD": ["Hutan Peri Gelap", "LV 61-67", Vector2(0.58, 0.18), false], "LABYRINTH3": ["Labirin Akar", "LV 66-72", Vector2(0.30, 0.10), false],
		"CANGGU": ["Desa Canggu", "", Vector2(0.78, 0.90), true],
		"SIMPING": ["Desa Simping", "", Vector2(0.18, 0.90), true],
		"KUDADU": ["Desa Kudadu", "", Vector2(0.80, 0.13), true],
	},
	4: {
		"TIDEWATER": ["Kota Sriwijaya", "", Vector2(0.50, 0.52), true],
		"REEF": ["Karang Dangkal", "LV 70-75", Vector2(0.50, 0.88), false],
		"LAGOON": ["Laguna Teratai", "LV 72-78", Vector2(0.16, 0.70), false],
		"MANGROVE": ["Hutan Bakau", "LV 75-81", Vector2(0.18, 0.32), false],
		"WRECK": ["Teluk Kapal Karam", "LV 77-83", Vector2(0.84, 0.70), false],
		"PEARL": ["Lembah Mutiara", "LV 79-85", Vector2(0.84, 0.30), false],
		"STORM": ["Tebing Badai", "LV 82-88", Vector2(0.58, 0.18), false],
		"LABYRINTH4": ["Labirin Pasang", "LV 86-92", Vector2(0.30, 0.10), false],
		"MINANGA": ["Kampung Minanga", "", Vector2(0.18, 0.90), true],
		"KOTAKAPUR": ["Kampung Kota Kapur", "", Vector2(0.78, 0.90), true],
		"MUARAJAMBI": ["Kampung Muara Jambi", "", Vector2(0.80, 0.13), true],
	},
	5: {
		"TAMBORA": ["Kota Tambora", "", Vector2(0.50, 0.52), true],
		"ASHLAND": ["Padang Abu", "LV 90-95", Vector2(0.50, 0.88), false],
		"SULFUR": ["Kawah Belerang", "LV 93-99", Vector2(0.16, 0.70), false],
		"BURIED": ["Desa Terkubur", "LV 96-102", Vector2(0.18, 0.32), false],
		"LAVA": ["Sungai Lahar", "LV 100-106", Vector2(0.84, 0.70), false],
		"TEMPLES": ["Candi Seribu Arca", "LV 103-109", Vector2(0.84, 0.30), false],
		"CALDERA": ["Kaldera Tambora", "LV 107-113", Vector2(0.58, 0.18), false],
		"LABYRINTH5": ["Labirin Kenangan", "LV 110-115", Vector2(0.30, 0.10), false],
		"PEKAT": ["Desa Pekat", "", Vector2(0.18, 0.90), true],
		"SANGGAR": ["Desa Sanggar", "", Vector2(0.78, 0.90), true],
		"DOMPU": ["Desa Dompu", "", Vector2(0.80, 0.13), true],
	},
	6: {
		"DAHA": ["Kota Daha", "", Vector2(0.50, 0.52), true],
		"SUNDIAL": ["Padang Bayang", "LV 115-120", Vector2(0.50, 0.88), false],
		"GEARWOOD": ["Hutan Roda Gigi", "LV 118-125", Vector2(0.16, 0.70), false],
		"KAMANDANU": ["Telaga Kamandanu", "LV 122-129", Vector2(0.18, 0.32), false],
		"SANDS": ["Gurun Waktu", "LV 126-133", Vector2(0.84, 0.70), false],
		"LIBRARY": ["Pustaka Ramalan", "LV 130-137", Vector2(0.84, 0.30), false],
		"CLOCKS": ["Menara Candrasengkala", "LV 134-141", Vector2(0.58, 0.18), false],
		"LABYRINTH6": ["Labirin Roda Waktu", "LV 138-145", Vector2(0.30, 0.10), false],
		"MAMENANG": ["Desa Mamenang", "", Vector2(0.18, 0.90), true],
		"HANTANG": ["Desa Hantang", "", Vector2(0.78, 0.90), true],
		"JARING": ["Desa Jaring", "", Vector2(0.80, 0.13), true],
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
	["TAMBORA", "ASHLAND"], ["TAMBORA", "SULFUR"], ["TAMBORA", "LAVA"], ["ASHLAND", "SULFUR"], ["ASHLAND", "LAVA"], ["SULFUR", "BURIED"], ["LAVA", "TEMPLES"], ["BURIED", "CALDERA"], ["TEMPLES", "CALDERA"], ["CALDERA", "LABYRINTH5"],
	["POHPITU", "MESA"], ["WATUGALUH", "CANYON"], ["TAMWLANG", "MARSH"],
	["CANGGU", "FALLS"], ["SIMPING", "MOOR"], ["KUDADU", "FROST"],
	["MINANGA", "LAGOON"], ["KOTAKAPUR", "WRECK"], ["MUARAJAMBI", "PEARL"],
	["PEKAT", "SULFUR"], ["SANGGAR", "LAVA"], ["DOMPU", "TEMPLES"],
	["DAHA", "SUNDIAL"], ["DAHA", "GEARWOOD"], ["DAHA", "SANDS"], ["SUNDIAL", "GEARWOOD"], ["SUNDIAL", "SANDS"], ["GEARWOOD", "KAMANDANU"], ["SANDS", "LIBRARY"], ["KAMANDANU", "CLOCKS"], ["LIBRARY", "CLOCKS"], ["CLOCKS", "LABYRINTH6"], ["MAMENANG", "GEARWOOD"], ["HANTANG", "SANDS"], ["JARING", "LIBRARY"],
]

## Lantai yang sudah punya dunia 3D.
const READY_3D := [1, 2, 3, 4, 5, 6]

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
