extends RefCounted
## Data Floor 1-6 untuk dunia 3D. Sama dengan FieldRegions.kt (2D): nama, level, sub-zona, mini boss,
## boss utama, kolam, posisi di peta dunia (arah gerbang) dan tetangga.

const W := 420.0   # lebar area (m)
const H := 300.0   # panjang area (m)

## Statistik dasar monster (Bestiary): hp, atk, def, exp, gold, level dasar.
const MOBS := {
	"boar": {"name": "Wild Boar", "lv": 1, "hp": 60, "atk": 10, "def": 3, "exp": 20, "col": 15},
	"slime": {"name": "Blue Slime", "lv": 2, "hp": 75, "atk": 12, "def": 2, "exp": 28, "col": 18},
	"wolf": {"name": "Dire Wolf", "lv": 3, "hp": 95, "atk": 15, "def": 5, "exp": 40, "col": 25, "drop": "travel_boots", "chance": 0.05},
	"hornet": {"name": "Giant Hornet", "lv": 4, "hp": 110, "atk": 18, "def": 6, "exp": 55, "col": 30, "drop": "silver_ring", "chance": 0.06},
	"kobold": {"name": "Kobold Scout", "lv": 5, "hp": 140, "atk": 21, "def": 8, "exp": 70, "col": 40, "drop": "steel_rapier", "chance": 0.10},
	"treant": {"name": "Little Treant", "lv": 7, "hp": 200, "atk": 25, "def": 11, "exp": 110, "col": 60, "drop": "sage_pendant", "chance": 0.10},
	"chief": {"name": "Kobold Chieftain", "lv": 9, "hp": 380, "atk": 32, "def": 14, "exp": 260, "col": 180, "drop": "iron_helm", "chance": 0.35},
	# Floor 2 dan 3 ("f" = lantai, pengali lihat HARD)
	"bull": {"name": "Thunder Bull", "f": 2, "lv": 28, "hp": 800, "atk": 78, "def": 28, "exp": 820, "col": 420},
	"toad": {"name": "Mire Toad", "f": 2, "lv": 28, "hp": 700, "atk": 70, "def": 22, "exp": 760, "col": 380},
	"lizard": {"name": "Stone Lizard", "f": 2, "lv": 29, "hp": 880, "atk": 74, "def": 36, "exp": 880, "col": 440},
	"scorpion": {"name": "Red Scorpion", "f": 2, "lv": 30, "hp": 760, "atk": 88, "def": 30, "exp": 920, "col": 460},
	"taurus": {"name": "Taurus Warrior", "f": 2, "lv": 32, "hp": 1050, "atk": 95, "def": 40, "exp": 1150, "col": 600},
	"taurus_king": {"name": "Taurus King", "f": 2, "lv": 40, "hp": 3000, "atk": 130, "def": 55, "exp": 3500, "col": 2500},
	"nepenthes": {"name": "Nepenthes Raksasa", "f": 3, "lv": 48, "hp": 1500, "atk": 125, "def": 48, "exp": 1900, "col": 900},
	"wisp": {"name": "Roh Hutan", "f": 3, "lv": 49, "hp": 1250, "atk": 140, "def": 40, "exp": 1950, "col": 950},
	"spider": {"name": "Laba-laba Tebing", "f": 3, "lv": 50, "hp": 1450, "atk": 150, "def": 50, "exp": 2100, "col": 1000},
	"gargoyle": {"name": "Gargoyle Batu", "f": 3, "lv": 52, "hp": 1800, "atk": 145, "def": 70, "exp": 2300, "col": 1100},
	"dark_elf": {"name": "Peri Gelap", "f": 3, "lv": 54, "hp": 1700, "atk": 165, "def": 60, "exp": 2500, "col": 1250},
	"golem": {"name": "Golem Kristal", "f": 3, "lv": 56, "hp": 2300, "atk": 160, "def": 85, "exp": 2700, "col": 1350},
	"nerius": {"name": "Nerius, Raja Treant", "f": 3, "lv": 64, "hp": 6000, "atk": 210, "def": 90, "exp": 8000, "col": 6000},
	"crab": {"name": "Kepiting Karang", "f": 4, "lv": 70, "hp": 3200, "atk": 215, "def": 105, "exp": 3600, "col": 1600},
	"jelly": {"name": "Ubur-ubur Arus", "f": 4, "lv": 71, "hp": 2700, "atk": 240, "def": 75, "exp": 3700, "col": 1700},
	"turtle": {"name": "Kura-kura Karang", "f": 4, "lv": 73, "hp": 4300, "atk": 215, "def": 140, "exp": 4100, "col": 1850},
	"sahagin": {"name": "Prajurit Sahagin", "f": 4, "lv": 75, "hp": 3600, "atk": 260, "def": 105, "exp": 4500, "col": 2050},
	"serpent": {"name": "Ular Laut", "f": 4, "lv": 78, "hp": 4200, "atk": 275, "def": 115, "exp": 5000, "col": 2300},
	"thalassa": {"name": "Thalassa, Ratu Pasang", "f": 4, "lv": 86, "hp": 11000, "atk": 330, "def": 150, "exp": 15000, "col": 11000},
	"komodo": {"name": "Komodo Bara", "f": 6, "lv": 120, "hp": 9300, "atk": 530, "def": 220, "exp": 12000, "col": 5600},
	"arwah": {"name": "Arwah Abu", "f": 6, "lv": 124, "hp": 8300, "atk": 580, "def": 180, "exp": 13000, "col": 6000},
	"banaspati": {"name": "Banaspati", "f": 6, "lv": 126, "hp": 8600, "atk": 600, "def": 185, "exp": 13500, "col": 6200},
	"magma": {"name": "Raksasa Lava", "f": 6, "lv": 136, "hp": 13000, "atk": 620, "def": 300, "exp": 17000, "col": 7700},
	"dwarapala": {"name": "Dwarapala", "f": 6, "lv": 142, "hp": 14500, "atk": 670, "def": 350, "exp": 19000, "col": 8500},
	"malvegar": {"name": "Malvegar, Raja Abu", "f": 6, "lv": 158, "hp": 33000, "atk": 820, "def": 350, "exp": 63500, "col": 47500},
	"wayang": {"name": "Prajurit Wayang", "f": 5, "lv": 75, "hp": 3600, "atk": 240, "def": 115, "exp": 4200, "col": 1900},
	"garuda": {"name": "Garuda Tembaga", "f": 5, "lv": 80, "hp": 4100, "atk": 275, "def": 115, "exp": 5000, "col": 2200},
	"lontar": {"name": "Kitab Lontar", "f": 5, "lv": 86, "hp": 3900, "atk": 320, "def": 110, "exp": 5900, "col": 2600},
	"pasir": {"name": "Golem Jam Pasir", "f": 5, "lv": 93, "hp": 6500, "atk": 320, "def": 190, "exp": 7300, "col": 3200},
	"buto": {"name": "Buto Roda", "f": 5, "lv": 100, "hp": 7400, "atk": 370, "def": 190, "exp": 8800, "col": 3800},
	"kala": {"name": "Batara Kala, Penelan Waktu", "f": 5, "lv": 118, "hp": 19000, "atk": 490, "def": 245, "exp": 32500, "col": 24000},
}

## Pengali kesulitan per lantai: hp, atk, def, hadiah (sama dengan HARD_* di FieldEngine.kt).
const HARD := {1: [1.0, 1.0, 1.0, 1.0], 2: [1.2, 1.15, 1.1, 1.2], 3: [1.45, 1.3, 1.2, 1.45], 4: [1.7, 1.45, 1.3, 1.7], 5: [1.95, 1.6, 1.4, 1.95], 6: [2.25, 1.75, 1.5, 2.25]}

## Posisi di peta dunia (0..1) untuk arah gerbang.
const MAP := {
	"TOWN": Vector2(0.50, 0.84), "PORT": Vector2(0.86, 0.42), "FORTRESS": Vector2(0.14, 0.50), "SYLVARIA": Vector2(0.54, 0.26),
	"PLAINS": Vector2(0.48, 0.62), "MINES": Vector2(0.80, 0.70), "RUINS": Vector2(0.30, 0.64), "LAKE": Vector2(0.66, 0.54),
	"HIVE": Vector2(0.78, 0.50), "WOODS": Vector2(0.40, 0.42), "DUNGEON": Vector2(0.14, 0.14), "LAIR": Vector2(0.26, 0.20),
	"URBUS": Vector2(0.52, 0.84), "PASTURE": Vector2(0.50, 0.60), "MESA": Vector2(0.22, 0.62), "CANYON": Vector2(0.80, 0.66),
	"MARSH": Vector2(0.80, 0.34), "VALLEY": Vector2(0.48, 0.38), "GORGE": Vector2(0.20, 0.30), "LABYRINTH2": Vector2(0.40, 0.12),
	"ARCHOS": Vector2(0.50, 0.52), "GLADE": Vector2(0.50, 0.88), "FALLS": Vector2(0.84, 0.70), "MOOR": Vector2(0.16, 0.70),
	"FROST": Vector2(0.84, 0.30), "HOLLOW": Vector2(0.18, 0.32), "ELFWOOD": Vector2(0.58, 0.18), "LABYRINTH3": Vector2(0.30, 0.10),
	"TIDEWATER": Vector2(0.50, 0.52), "REEF": Vector2(0.50, 0.88), "LAGOON": Vector2(0.16, 0.70), "WRECK": Vector2(0.84, 0.70),
	"MANGROVE": Vector2(0.18, 0.32), "PEARL": Vector2(0.84, 0.30), "STORM": Vector2(0.58, 0.18), "LABYRINTH4": Vector2(0.30, 0.10),
	"TAMBORA": Vector2(0.50, 0.52), "ASHLAND": Vector2(0.50, 0.88), "SULFUR": Vector2(0.16, 0.70), "LAVA": Vector2(0.84, 0.70), "BURIED": Vector2(0.18, 0.32), "TEMPLES": Vector2(0.84, 0.30), "CALDERA": Vector2(0.58, 0.18), "LABYRINTH5": Vector2(0.30, 0.10),
	"DAHA": Vector2(0.50, 0.52), "SUNDIAL": Vector2(0.50, 0.88), "GEARWOOD": Vector2(0.16, 0.70), "SANDS": Vector2(0.84, 0.70), "KAMANDANU": Vector2(0.18, 0.32), "LIBRARY": Vector2(0.84, 0.30), "CLOCKS": Vector2(0.58, 0.18), "LABYRINTH6": Vector2(0.30, 0.10), "MAMENANG": Vector2(0.18, 0.90), "HANTANG": Vector2(0.78, 0.90), "JARING": Vector2(0.80, 0.13),
	# desa Floor 2-5
	"SARANJANA": Vector2(0.56, 0.05),
	"POHPITU": Vector2(0.16, 0.84),
	"WATUGALUH": Vector2(0.80, 0.88),
	"TAMWLANG": Vector2(0.78, 0.13),
	"CANGGU": Vector2(0.78, 0.90),
	"SIMPING": Vector2(0.18, 0.90),
	"KUDADU": Vector2(0.80, 0.13),
	"MINANGA": Vector2(0.18, 0.90),
	"KOTAKAPUR": Vector2(0.78, 0.90),
	"MUARAJAMBI": Vector2(0.80, 0.13),
	"PEKAT": Vector2(0.18, 0.90),
	"SANGGAR": Vector2(0.78, 0.90),
	"DOMPU": Vector2(0.80, 0.13),
}

const CITY_NAMES := CITIES

## Tangga antar lantai: posisi gerbang (fraksi peta, 0.5 = tepi) di area asal menuju area tujuan.
const STAIRS := {
	"LAIR>PASTURE": Vector2(0.28, -0.5), "PASTURE>LAIR": Vector2(-0.26, 0.5),
	"GORGE>GLADE": Vector2(-0.16, -0.5), "GLADE>GORGE": Vector2(-0.20, 0.5),
	"ELFWOOD>REEF": Vector2(0.10, -0.5), "REEF>ELFWOOD": Vector2(-0.20, 0.5),
	"STORM>ASHLAND": Vector2(0.10, -0.5), "ASHLAND>STORM": Vector2(-0.20, 0.5),
	"HOLLOW>SUNDIAL": Vector2(-0.12, -0.5), "SUNDIAL>HOLLOW": Vector2(-0.20, 0.5),
	"CALDERA>SARANJANA": Vector2(0.10, -0.5),
}

const LINKS := [
	["TOWN", "PLAINS"], ["PLAINS", "MINES"], ["MINES", "PORT"], ["PLAINS", "WOODS"], ["WOODS", "LAIR"], ["WOODS", "FORTRESS"],
	["PLAINS", "RUINS"], ["PLAINS", "LAKE"], ["LAKE", "PORT"], ["WOODS", "SYLVARIA"], ["SYLVARIA", "LAIR"], ["LAKE", "HIVE"],
	["LAIR", "DUNGEON"], ["LAIR", "PASTURE"],
	["URBUS", "PASTURE"], ["URBUS", "CANYON"], ["PASTURE", "MESA"], ["PASTURE", "CANYON"], ["PASTURE", "VALLEY"], ["CANYON", "MARSH"],
	["VALLEY", "MARSH"], ["VALLEY", "GORGE"], ["MESA", "GORGE"], ["GORGE", "LABYRINTH2"], ["GORGE", "GLADE"],
	["ARCHOS", "GLADE"], ["ARCHOS", "FALLS"], ["ARCHOS", "MOOR"], ["GLADE", "FALLS"], ["GLADE", "MOOR"], ["FALLS", "FROST"],
	["MOOR", "HOLLOW"], ["FROST", "ELFWOOD"], ["HOLLOW", "ELFWOOD"], ["ELFWOOD", "LABYRINTH3"],
	["ELFWOOD", "REEF"], ["TIDEWATER", "REEF"], ["TIDEWATER", "LAGOON"], ["TIDEWATER", "WRECK"], ["REEF", "LAGOON"], ["REEF", "WRECK"], ["LAGOON", "MANGROVE"], ["WRECK", "PEARL"], ["MANGROVE", "STORM"], ["PEARL", "STORM"], ["STORM", "LABYRINTH4"],
	["STORM", "ASHLAND"], ["TAMBORA", "ASHLAND"], ["TAMBORA", "SULFUR"], ["TAMBORA", "LAVA"], ["ASHLAND", "SULFUR"], ["ASHLAND", "LAVA"], ["SULFUR", "BURIED"], ["LAVA", "TEMPLES"], ["BURIED", "CALDERA"], ["TEMPLES", "CALDERA"], ["CALDERA", "LABYRINTH5"],
	["POHPITU", "MESA"], ["WATUGALUH", "CANYON"], ["TAMWLANG", "MARSH"],
	["CANGGU", "FALLS"], ["SIMPING", "MOOR"], ["KUDADU", "FROST"],
	["MINANGA", "LAGOON"], ["KOTAKAPUR", "WRECK"], ["MUARAJAMBI", "PEARL"],
	["PEKAT", "SULFUR"], ["SANGGAR", "LAVA"], ["DOMPU", "TEMPLES"],
	["HOLLOW", "SUNDIAL"], ["CALDERA", "SARANJANA"], ["DAHA", "SUNDIAL"], ["DAHA", "GEARWOOD"], ["DAHA", "SANDS"], ["SUNDIAL", "GEARWOOD"], ["SUNDIAL", "SANDS"], ["GEARWOOD", "KAMANDANU"], ["SANDS", "LIBRARY"], ["KAMANDANU", "CLOCKS"], ["LIBRARY", "CLOCKS"], ["CLOCKS", "LABYRINTH6"], ["MAMENANG", "GEARWOOD"], ["HANTANG", "SANDS"], ["JARING", "LIBRARY"],
]

## biome: meadow / lake / highland / forest / hive / lair / dungeon
## "RIFT" (event dunia) ditambahkan saat berjalan oleh rift.gd.
static var AREAS: Dictionary = {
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
		"mood": "Labirin batu. Kobold Overlord menunggu di balik pintu besar.",
		"zones": [["Lorong Luar", 0.50, 0.75, "kobold", 0.2], ["Lorong Tengah", 0.45, 0.55, "kobold", 0.55], ["Ruang Penjaga", 0.50, 0.38, "kobold", 0.9]],
		"bosses": [["Penjaga Labirin", "kobold", 0.30, 0.75, 1, "u_maze_key"], ["Sentinel Kobold", "kobold", 0.65, 0.55, 1, "u_sentinel_plate"], ["Penyihir Kobold", "kobold", 0.29, 0.37, 1, "u_hex_rod"], ["Kobold Overlord", "chief", 0.5, 0.08, 2, "u_overlord_cleaver"]],
		"hub": [0.925, 0.85],
	},
	# ----------------------------------------------------------- Floor 2: Medang
	"PASTURE": {
		"name": "Padang Banteng", "lv": [30, 35], "biome": "steppe", "amp": 6.0, "trees": 0.45, "flowers": 0.9, "grass": 1.0,
		"mood": "Padang ilalang emas berangin, peternakan tua dan Tangga Aincrad dari Floor 1.",
		"zones": [["Padang Ilalang", 0.42, 0.70, "bull", 0.05], ["Kolam Ternak", 0.74, 0.40, "toad", 0.45], ["Bukit Tanduk", 0.24, 0.30, "bull", 0.9]],
		"bosses": [["Banteng Gemuruh", "bull", 0.56, 0.84, 1, "u_thunder_horn"], ["Katak Raja Kolam", "toad", 0.86, 0.52, 1, "u_toad_crown"], ["Tanduk Baja", "bull", 0.12, 0.20, 1, "u_steelhorn_axe"]],
		"pond": [0.74, 0.28, 34.0, 21.0], "hub": [0.52, 0.52],
	},
	"MESA": {
		"name": "Dataran Meja Batu", "lv": [32, 38], "biome": "mesa", "amp": 5.0, "trees": 0.35, "flowers": 0.1, "grass": 0.35,
		"mood": "Bukit meja merah menjulang, debu berputar dan sisik kadal berkilat di bawah matahari.",
		"zones": [["Kaki Tebing", 0.62, 0.70, "lizard", 0.05], ["Padang Batu Merah", 0.34, 0.74, "scorpion", 0.5], ["Puncak Meja", 0.36, 0.30, "lizard", 0.9]],
		"bosses": [["Kadal Batu Purba", "lizard", 0.74, 0.82, 1, "u_stonescale_mail"], ["Kalajengking Merah", "scorpion", 0.22, 0.86, 1, "u_red_stinger"], ["Penguasa Puncak", "lizard", 0.22, 0.20, 1, "u_summit_boots"], ["Gargantua, Kadal Mesa", "lizard", 0.84, 0.22, 2, "u_mesa_crown"]],
		"hub": [0.55, 0.50],
	},
	"CANYON": {
		"name": "Ngarai Angin", "lv": [35, 41], "biome": "mesa", "amp": 6.0, "trees": 0.3, "flowers": 0.1, "grass": 0.3,
		"mood": "Ngarai berangin: lengkung batu raksasa, dasar sungai kering dan jembatan tali.",
		"zones": [["Pasir Berbisik", 0.30, 0.70, "scorpion", 0.1], ["Jalur Prajurit", 0.70, 0.66, "taurus", 0.5], ["Dasar Ngarai", 0.62, 0.24, "scorpion", 0.9]],
		"bosses": [["Kalajengking Pasir", "scorpion", 0.16, 0.82, 1, "u_sand_quiver"], ["Komandan Taurus", "taurus", 0.86, 0.80, 1, "u_taurus_hammer"], ["Ratu Kalajengking", "scorpion", 0.78, 0.12, 1, "u_scorpion_whip"]],
		"hub": [0.46, 0.48],
	},
	"MARSH": {
		"name": "Rawa Kabut", "lv": [37, 43], "biome": "marsh", "amp": 3.5, "trees": 1.0, "flowers": 0.25, "grass": 0.8,
		"mood": "Rawa gelap berkabut, titian kayu lapuk, pohon mati dan kunang-kunang.",
		"zones": [["Tepi Rawa", 0.26, 0.76, "toad", 0.1], ["Bakau Mati", 0.76, 0.74, "lizard", 0.5], ["Jantung Kabut", 0.70, 0.22, "toad", 0.9]],
		"bosses": [["Katak Racun", "toad", 0.12, 0.86, 1, "u_venom_orb"], ["Kadal Lumpur", "lizard", 0.88, 0.86, 1, "u_mudscale_vest"], ["Hantu Kabut", "toad", 0.86, 0.12, 1, "u_mist_robe"]],
		"pond": [0.50, 0.26, 50.0, 27.0], "hub": [0.44, 0.50],
	},
	"VALLEY": {
		"name": "Lembah Taran", "lv": [39, 45], "biome": "steppe", "amp": 7.0, "trees": 0.8, "flowers": 1.0, "grass": 1.0,
		"mood": "Lembah ladang gandum, kincir angin dan desa Taran yang diduduki pasukan taurus.",
		"zones": [["Ladang Taran", 0.40, 0.72, "bull", 0.1], ["Desa Runtuh", 0.72, 0.46, "taurus", 0.5], ["Kamp Taurus", 0.30, 0.24, "taurus", 0.9]],
		"bosses": [["Banteng Hitam", "bull", 0.20, 0.84, 1, "u_blackhide_boots"], ["Kepala Rampok Taurus", "taurus", 0.88, 0.56, 1, "u_taran_amulet"], ["Jenderal Taurus", "taurus", 0.16, 0.14, 1, "u_general_cleaver"]],
		"hub": [0.52, 0.54],
	},
	"GORGE": {
		"name": "Jurang Kristal", "lv": [42, 48], "biome": "crystal", "amp": 8.0, "trees": 0.45, "flowers": 0.2, "grass": 0.6,
		"mood": "Jurang batu ungu penuh kristal raksasa yang berdenyut cahaya, dijaga benteng taurus.",
		"zones": [["Celah Kristal", 0.66, 0.72, "scorpion", 0.1], ["Benteng Tanduk", 0.30, 0.66, "taurus", 0.5], ["Gua Permata", 0.64, 0.26, "lizard", 0.9]],
		"bosses": [["Kalajengking Kristal", "scorpion", 0.82, 0.84, 1, "u_crystal_earring"], ["Penjaga Benteng Taurus", "taurus", 0.16, 0.80, 1, "u_horn_shield"], ["Basilisk Permata", "lizard", 0.80, 0.14, 1, "u_gem_staff"], ["Nerakhan, Basilisk Kristal", "lizard", 0.14, 0.26, 2, "u_nerakhan_bow"]],
		"hub": [0.48, 0.48],
	},
	"LABYRINTH2": {
		"name": "Labirin Taurus", "lv": [46, 52], "biome": "dungeon", "tone": "red", "amp": 0.0, "trees": 0.0, "flowers": 0.0, "grass": 0.0,
		"mood": "Labirin batu merah bergema derap kaki. Asterion menunggu di balik pintu besar.",
		"zones": [["Lorong Luar", 0.55, 0.75, "taurus", 0.2], ["Lorong Tengah", 0.45, 0.55, "taurus", 0.55], ["Ruang Penjaga", 0.55, 0.35, "taurus", 0.9]],
		"bosses": [["Penjaga Gerbang Taurus", "taurus", 0.25, 0.75, 1, "u_gatekeeper_helm"], ["Taurus Berzirah", "taurus", 0.65, 0.55, 1, "u_bull_plate"], ["Dukun Taurus", "taurus", 0.25, 0.35, 1, "u_taurus_tome"], ["Asterion, Raja Taurus", "taurus_king", 0.5, 0.08, 2, "u_asterion_axe"]],
		"hub": [0.925, 0.85],
	},
	"GLADE": {
		"name": "Rimba Menara", "lv": [50, 55], "biome": "giantwood", "amp": 6.0, "trees": 1.6, "flowers": 0.7, "grass": 1.0,
		"mood": "Pohon setinggi menara menutup langit, berkas cahaya menembus kanopi dan Tangga Aincrad dari Floor 2.",
		"zones": [["Akar Raksasa", 0.40, 0.72, "nepenthes", 0.05], ["Hutan Bercahaya", 0.74, 0.42, "wisp", 0.45], ["Mahkota Rimba", 0.26, 0.28, "nepenthes", 0.9]],
		"bosses": [["Nepenthes Ratu", "nepenthes", 0.18, 0.84, 1, "u_nectar_charm"], ["Roh Lentera Tua", "wisp", 0.88, 0.54, 1, "u_wisp_lantern"], ["Penjaga Pohon Menara", "nepenthes", 0.12, 0.16, 1, "u_towerbark_mail"]],
		"hub": [0.52, 0.52],
	},
	"FALLS": {
		"name": "Tebing Air Terjun", "lv": [52, 58], "biome": "falls", "amp": 7.0, "trees": 0.9, "flowers": 0.7, "grass": 1.0,
		"mood": "Tebing bertingkat, air terjun raksasa bergemuruh, pelangi di kabut percikan.",
		"zones": [["Kolam Bawah", 0.34, 0.72, "spider", 0.1], ["Teras Tebing", 0.70, 0.66, "gargoyle", 0.5], ["Puncak Air Terjun", 0.62, 0.24, "spider", 0.9]],
		"bosses": [["Pemburu Kolam", "spider", 0.16, 0.84, 1, "u_spray_boots"], ["Ratu Jaring Tebing", "spider", 0.86, 0.82, 1, "u_cliffweb_bow"], ["Gargoyle Penjaga Air", "gargoyle", 0.80, 0.12, 1, "u_gargoyle_helm"]],
		"pond": [0.46, 0.27, 42.0, 24.0], "hub": [0.46, 0.50],
	},
	"MOOR": {
		"name": "Padang Bulan", "lv": [55, 61], "biome": "moon", "amp": 6.0, "trees": 0.4, "flowers": 1.0, "grass": 1.0,
		"mood": "Padang perak berkabut di bawah bulan abadi, lingkaran batu kuno dan bunga malam bercahaya.",
		"zones": [["Padang Kabut", 0.62, 0.72, "wisp", 0.1], ["Lingkaran Batu", 0.34, 0.64, "dark_elf", 0.5], ["Bukit Purnama", 0.40, 0.26, "wisp", 0.9]],
		"bosses": [["Roh Kabut Perak", "wisp", 0.78, 0.84, 1, "u_moonstone_ring"], ["Pemanah Bulan Sabit", "dark_elf", 0.18, 0.80, 1, "u_lunar_dagger"], ["Penenun Kabut", "wisp", 0.24, 0.14, 1, "u_moor_robe"], ["Selenaria, Roh Bulan", "wisp", 0.82, 0.20, 2, "u_selenaria_staff"]],
		"hub": [0.54, 0.48],
	},
	"FROST": {
		"name": "Puncak Beku", "lv": [57, 63], "biome": "snow", "amp": 9.0, "trees": 0.7, "flowers": 0.0, "grass": 0.12,
		"mood": "Puncak salju berangin, pilar es berkilau dan reruntuhan menara penyihir es.",
		"zones": [["Lereng Salju", 0.36, 0.74, "gargoyle", 0.1], ["Gua Es", 0.72, 0.56, "golem", 0.5], ["Menara Es Runtuh", 0.40, 0.24, "golem", 0.9]],
		"bosses": [["Gargoyle Es", "gargoyle", 0.16, 0.84, 1, "u_frost_mace"], ["Golem Gletser", "golem", 0.88, 0.70, 1, "u_glacier_shield"], ["Jantung Kristal", "golem", 0.20, 0.12, 1, "u_crystal_core"]],
		"hub": [0.52, 0.52],
	},
	"HOLLOW": {
		"name": "Lembah Laba-laba", "lv": [59, 65], "biome": "web", "amp": 7.0, "trees": 1.5, "flowers": 0.3, "grass": 0.6,
		"mood": "Lembah remang penuh jaring raksasa, jamur bercahaya biru dan kepompong menggantung.",
		"zones": [["Lorong Jaring", 0.64, 0.72, "spider", 0.1], ["Kebun Jamur", 0.30, 0.62, "nepenthes", 0.5], ["Sarang Induk", 0.62, 0.24, "spider", 0.9]],
		"bosses": [["Laba-laba Sutra Hitam", "spider", 0.84, 0.84, 1, "u_silk_cloak"], ["Nepenthes Jamur Busuk", "nepenthes", 0.14, 0.78, 1, "u_venom_whip"], ["Ratu Sarang Laba-laba", "spider", 0.84, 0.12, 1, "u_broodmother_eye"]],
		"hub": [0.46, 0.46],
	},
	"ELFWOOD": {
		"name": "Hutan Peri Gelap", "lv": [61, 67], "biome": "elfwood", "amp": 7.0, "trees": 1.9, "flowers": 0.8, "grass": 0.9,
		"mood": "Hutan ungu abadi, lentera peri gelap dan benteng bayangan di balik kabut.",
		"zones": [["Tepi Hutan Ungu", 0.40, 0.74, "dark_elf", 0.1], ["Pos Penjaga", 0.74, 0.50, "golem", 0.5], ["Benteng Bayangan", 0.36, 0.26, "dark_elf", 0.9]],
		"bosses": [["Ksatria Bayangan", "dark_elf", 0.14, 0.86, 1, "u_darkelf_sword"], ["Pemanah Senyap", "dark_elf", 0.90, 0.62, 1, "u_shadow_quiver"], ["Golem Penjaga Gerbang", "golem", 0.16, 0.14, 1, "u_elfwood_boots"], ["Komandan Kalvorn", "dark_elf", 0.80, 0.18, 2, "u_kalvorn_plate"]],
		"hub": [0.52, 0.54],
	},
	"LABYRINTH3": {
		"name": "Labirin Akar", "lv": [66, 72], "biome": "dungeon", "tone": "root", "amp": 0.0, "trees": 0.0, "flowers": 0.0, "grass": 0.0,
		"mood": "Labirin batu berlumut dililit akar raksasa. Nerius menunggu di balik pintu besar.",
		"zones": [["Lorong Luar", 0.55, 0.75, "golem", 0.2], ["Lorong Tengah", 0.45, 0.55, "dark_elf", 0.55], ["Ruang Penjaga", 0.55, 0.35, "golem", 0.9]],
		"bosses": [["Penjaga Akar", "golem", 0.25, 0.75, 1, "u_root_helm"], ["Druid Peri Gelap", "dark_elf", 0.65, 0.55, 1, "u_druid_tome"], ["Golem Lumut Purba", "golem", 0.25, 0.35, 1, "u_moss_mail"], ["Nerius, Raja Treant", "nerius", 0.5, 0.08, 2, "u_nerius_staff"]],
		"hub": [0.925, 0.85],
	},
	# ----------------------------------------------------------- Floor 4: Sriwijaya
	"REEF": {
		"name": "Karang Dangkal", "lv": [70, 76], "biome": "reef", "amp": 4.0, "trees": 0.35, "flowers": 0.3, "grass": 0.35,
		"mood": "Pantai karang dangkal berair biru kehijauan, pohon kelapa, dan Tangga Aincrad dari Floor 3.",
		"zones": [["Pantai Koral", 0.40, 0.74, "crab", 0.05], ["Laguna Biru", 0.74, 0.44, "jelly", 0.45], ["Gua Kerang", 0.26, 0.28, "crab", 0.9]],
		"bosses": [["Kepiting Raja Koral", "crab", 0.18, 0.84, 1, "u_coral_shield"], ["Ubur-ubur Biru", "jelly", 0.88, 0.56, 1, "u_jelly_orb"], ["Cangkang Besi", "crab", 0.12, 0.14, 1, "u_ironshell_mail"]],
		"pond": [0.62, 0.24, 46.0, 28.0], "hub": [0.52, 0.52],
	},
	"LAGOON": {
		"name": "Laguna Teratai", "lv": [73, 80], "biome": "lagoon", "amp": 4.0, "trees": 0.8, "flowers": 0.9, "grass": 1.0,
		"mood": "Laguna tenang penuh teratai raksasa, rumpun bambu, dan kuil air di atas panggung batu.",
		"zones": [["Kolam Teratai", 0.64, 0.74, "jelly", 0.1], ["Tepian Bambu", 0.32, 0.64, "turtle", 0.5], ["Kuil Air", 0.64, 0.20, "sahagin", 0.9]],
		"bosses": [["Penari Laguna", "jelly", 0.84, 0.84, 1, "u_lagoon_ring"], ["Kura-kura Teratai", "turtle", 0.14, 0.78, 1, "u_lotus_plate"], ["Pendeta Sahagin", "sahagin", 0.86, 0.14, 1, "u_tide_staff"]],
		"pond": [0.36, 0.28, 50.0, 28.0], "hub": [0.52, 0.50],
	},
	"MANGROVE": {
		"name": "Hutan Bakau", "lv": [77, 84], "biome": "mangrove", "amp": 3.0, "trees": 1.5, "flowers": 0.3, "grass": 0.8,
		"mood": "Hutan bakau berakar tunjang, air payau gelap, dan kunang-kunang di antara kabut pasang.",
		"zones": [["Akar Tunjang", 0.62, 0.72, "sahagin", 0.1], ["Lumpur Pasang", 0.30, 0.60, "crab", 0.5], ["Sarang Ular", 0.62, 0.24, "serpent", 0.9]],
		"bosses": [["Penombak Bakau", "sahagin", 0.82, 0.84, 1, "u_mangrove_sword"], ["Capit Lumpur", "crab", 0.14, 0.76, 1, "u_mudclaw_mace"], ["Ular Akar Bakau", "serpent", 0.84, 0.12, 1, "u_mangrove_whip"]],
		"pond": [0.36, 0.28, 44.0, 26.0], "hub": [0.50, 0.48],
	},
	"WRECK": {
		"name": "Teluk Kapal Karam", "lv": [81, 88], "biome": "wreck", "amp": 5.0, "trees": 0.3, "flowers": 0.2, "grass": 0.5,
		"mood": "Teluk berkabut tempat puluhan kapal karam. Harta mereka dijaga perompak sahagin.",
		"zones": [["Pantai Bangkai", 0.38, 0.74, "sahagin", 0.1], ["Palka Tenggelam", 0.70, 0.66, "jelly", 0.5], ["Haluan Emas", 0.36, 0.26, "sahagin", 0.9]],
		"bosses": [["Perompak Sisik", "sahagin", 0.16, 0.84, 1, "u_corsair_dagger"], ["Ubur-ubur Palka", "jelly", 0.88, 0.80, 1, "u_hold_core"], ["Juru Meriam Sahagin", "sahagin", 0.14, 0.14, 1, "u_cannoneer_helm"], ["Kapten Dagan", "sahagin", 0.82, 0.18, 2, "u_dagan_claymore"]],
		"pond": [0.60, 0.30, 40.0, 24.0], "hub": [0.50, 0.50],
	},
	"PEARL": {
		"name": "Lembah Mutiara", "lv": [85, 92], "biome": "pearl", "amp": 6.0, "trees": 0.0, "flowers": 0.3, "grass": 0.4,
		"mood": "Dasar laut yang mengering: kerang raksasa bermutiara, menara koral, dan hutan rumput laut.",
		"zones": [["Dasar Kering", 0.38, 0.72, "turtle", 0.1], ["Taman Koral", 0.72, 0.58, "crab", 0.5], ["Istana Kerang", 0.36, 0.24, "turtle", 0.9]],
		"bosses": [["Penjaga Mutiara", "turtle", 0.16, 0.84, 1, "u_pearl_amulet"], ["Kepiting Mutiara", "crab", 0.90, 0.70, 1, "u_pearl_bow"], ["Kura-kura Purba", "turtle", 0.12, 0.14, 1, "u_ancient_shell"]],
		"hub": [0.52, 0.50],
	},
	"STORM": {
		"name": "Tebing Badai", "lv": [89, 96], "biome": "storm", "amp": 7.0, "trees": 0.3, "flowers": 0.0, "grass": 0.7,
		"mood": "Tebing hitam disambar petir tanpa henti. Hujan deras, menara penangkal petir, dan ombak di kejauhan.",
		"zones": [["Lereng Hujan", 0.40, 0.74, "serpent", 0.1], ["Menara Petir", 0.74, 0.50, "jelly", 0.5], ["Puncak Guntur", 0.36, 0.26, "serpent", 0.9]],
		"bosses": [["Ular Petir", "serpent", 0.14, 0.86, 1, "u_thunder_dagger"], ["Ubur-ubur Badai", "jelly", 0.90, 0.62, 1, "u_storm_robe"], ["Ular Karang Hitam", "serpent", 0.16, 0.14, 1, "u_blackreef_boots"], ["Raijura, Naga Badai", "serpent", 0.80, 0.18, 2, "u_raijura_staff"]],
		"hub": [0.52, 0.54],
	},
	"LABYRINTH4": {
		"name": "Labirin Pasang", "lv": [94, 102], "biome": "dungeon", "tone": "tide", "amp": 0.0, "trees": 0.0, "flowers": 0.0, "grass": 0.0,
		"mood": "Labirin karang biru yang bergema suara ombak. Thalassa menunggu di balik pintu besar.",
		"zones": [["Lorong Luar", 0.55, 0.75, "turtle", 0.2], ["Lorong Tengah", 0.45, 0.55, "sahagin", 0.55], ["Ruang Penjaga", 0.55, 0.35, "serpent", 0.9]],
		"bosses": [["Penjaga Pasang", "turtle", 0.25, 0.75, 1, "u_tideguard_shield"], ["Penyihir Pasang", "sahagin", 0.65, 0.55, 1, "u_tidemage_orb"], ["Ular Palung", "serpent", 0.25, 0.35, 1, "u_abyss_mail"], ["Thalassa, Ratu Pasang", "thalassa", 0.5, 0.08, 2, "u_thalassa_greatsword"]],
		"hub": [0.925, 0.85],
	},
	# ----------------------------------------------------------- Floor 6: Tambora
	"ASHLAND": {
		"name": "Padang Abu", "lv": [120, 127], "biome": "ash", "amp": 5.0, "trees": 0.5, "flowers": 0.0, "grass": 0.15,
		"mood": "Dataran abu kelabu di kaki gunung. Atap rumah tersembul dari timbunan, Tangga Aincrad dari Floor 4 berakhir di sini.",
		"zones": [["Bukit Abu", 0.40, 0.74, "komodo", 0.05], ["Atap Terpendam", 0.74, 0.46, "arwah", 0.45], ["Ladang Arang", 0.26, 0.28, "komodo", 0.9]],
		"bosses": [["Komodo Penjaga Desa", "komodo", 0.18, 0.84, 1, "u_ash_ring"], ["Arwah Prajurit", "arwah", 0.88, 0.58, 1, "u_ghost_sword"], ["Moncong Arang", "komodo", 0.12, 0.14, 1, "u_charhide_vest"]],
		"hub": [0.52, 0.52],
	},
	"SULFUR": {
		"name": "Kawah Belerang", "lv": [125, 132], "biome": "sulfur", "amp": 6.0, "trees": 0.25, "flowers": 0.0, "grass": 0.1,
		"mood": "Danau asam biru kehijauan di tengah tambang belerang. Uap kuning mengepul dari celah batu.",
		"zones": [["Tepi Danau Asam", 0.64, 0.74, "banaspati", 0.1], ["Tambang Belerang", 0.32, 0.64, "komodo", 0.5], ["Cerobong Asap", 0.64, 0.20, "banaspati", 0.9]],
		"bosses": [["Banaspati Kuning", "banaspati", 0.84, 0.84, 1, "u_sulfur_orb"], ["Komodo Belerang", "komodo", 0.14, 0.78, 1, "u_acid_dagger"], ["Raksasa Belerang", "magma", 0.86, 0.14, 1, "u_brimstone_mace"]],
		"pond": [0.36, 0.28, 50.0, 28.0], "hub": [0.52, 0.50],
	},
	"BURIED": {
		"name": "Desa Terkubur", "lv": [130, 138], "biome": "buried", "amp": 3.0, "trees": 0.35, "flowers": 0.0, "grass": 0.2,
		"mood": "Desa yang tertimbun letusan dan baru tergali separuh. Penghuninya masih menjaga rumah mereka.",
		"zones": [["Gang Terpendam", 0.62, 0.72, "arwah", 0.1], ["Balai Runtuh", 0.30, 0.60, "dwarapala", 0.5], ["Makam Kampung", 0.62, 0.24, "arwah", 0.9]],
		"bosses": [["Juru Kunci Makam", "arwah", 0.82, 0.84, 1, "u_gravekeeper_staff"], ["Arca Terkubur", "dwarapala", 0.14, 0.76, 1, "u_buried_shield"], ["Banaspati Sumur", "banaspati", 0.84, 0.12, 1, "u_well_amulet"]],
		"hub": [0.50, 0.48],
	},
	"LAVA": {
		"name": "Sungai Lahar", "lv": [136, 144], "biome": "lava", "amp": 5.0, "trees": 0.2, "flowers": 0.0, "grass": 0.0,
		"mood": "Aliran lahar membelah tiang-tiang basal hitam. Panasnya membuat udara bergetar.",
		"zones": [["Tepi Lahar", 0.38, 0.74, "magma", 0.1], ["Batu Apung", 0.70, 0.66, "banaspati", 0.5], ["Tiang Basal", 0.36, 0.26, "magma", 0.9]],
		"bosses": [["Mulut Kawah", "magma", 0.16, 0.84, 1, "u_crater_plate"], ["Lidah Api", "banaspati", 0.88, 0.80, 1, "u_flame_bow"], ["Komodo Obsidian", "komodo", 0.14, 0.14, 1, "u_obsidian_boots"], ["Agnirana, Raksasa Lahar", "magma", 0.82, 0.18, 2, "u_agnirana_mace"]],
		"pond": [0.60, 0.30, 40.0, 24.0], "hub": [0.50, 0.50],
	},
	"TEMPLES": {
		"name": "Candi Seribu Arca", "lv": [142, 150], "biome": "temples", "amp": 4.0, "trees": 0.25, "flowers": 0.0, "grass": 0.3,
		"mood": "Ratusan candi kecil mengelilingi candi induk. Arca penjaganya hidup kembali oleh abu.",
		"zones": [["Halaman Luar", 0.38, 0.72, "dwarapala", 0.1], ["Taman Arca", 0.72, 0.58, "arwah", 0.5], ["Pelataran Agung", 0.36, 0.24, "dwarapala", 0.9]],
		"bosses": [["Dwarapala Kiri", "dwarapala", 0.16, 0.84, 1, "u_left_guard_helm"], ["Pendeta Abu", "arwah", 0.90, 0.70, 1, "u_ashpriest_robe"], ["Dwarapala Kanan", "dwarapala", 0.12, 0.14, 1, "u_right_guard_mail"]],
		"hub": [0.52, 0.50],
	},
	"CALDERA": {
		"name": "Kaldera Tambora", "lv": [148, 156], "biome": "caldera", "amp": 8.0, "trees": 0.1, "flowers": 0.0, "grass": 0.0,
		"mood": "Bibir kaldera yang masih menyala. Pasukan Raja Abu berkemah di atas kawah.",
		"zones": [["Bibir Kawah", 0.40, 0.74, "magma", 0.1], ["Kolam Api", 0.74, 0.50, "komodo", 0.5], ["Takhta Letusan", 0.36, 0.26, "magma", 0.9]],
		"bosses": [["Naga Kawah", "komodo", 0.14, 0.86, 1, "u_kawah_whip"], ["Panglima Letusan", "magma", 0.90, 0.62, 1, "u_eruption_axe"], ["Arwah Panglima", "arwah", 0.16, 0.14, 1, "u_warlord_ring"], ["Rangga Wesi, Senapati Kaldera", "dwarapala", 0.80, 0.18, 2, "u_ranggawesi_greatsword"]],
		"pond": [0.57, 0.32, 34.0, 20.0], "hub": [0.52, 0.54],
	},
	"LABYRINTH5": {
		"name": "Labirin Kenangan", "lv": [154, 162], "biome": "dungeon", "tone": "ash", "amp": 0.0, "trees": 0.0, "flowers": 0.0, "grass": 0.0,
		"mood": "Lorong candi yang menyimpan ingatan kerajaan. Malvegar menunggu di balik pintu besar.",
		"zones": [["Lorong Luar", 0.55, 0.75, "arwah", 0.2], ["Lorong Tengah", 0.45, 0.55, "dwarapala", 0.55], ["Ruang Penjaga", 0.55, 0.35, "magma", 0.9]],
		"bosses": [["Penjaga Kenangan", "dwarapala", 0.25, 0.75, 1, "u_memory_shield"], ["Tangis Tambora", "arwah", 0.65, 0.55, 1, "u_weeping_orb"], ["Komodo Purba", "komodo", 0.25, 0.35, 1, "u_primal_mail"], ["Malvegar, Raja Abu", "malvegar", 0.5, 0.08, 2, "u_malvegar_staff"]],
		"hub": [0.925, 0.85],
	},
	# ----------------------------------------------------------- Floor 5: Daha
	"SUNDIAL": {
		"name": "Padang Bayang", "lv": [75, 82], "biome": "sundial", "amp": 5.0, "trees": 0.6, "flowers": 0.5, "grass": 0.8,
		"mood": "Padang rumput dengan jam matahari raksasa. Bayangannya bergerak mundur, dan jalan darat dari Floor 3 berakhir di sini.",
		"zones": [["Lingkar Jam", 0.40, 0.74, "wayang", 0.05], ["Batu Penunjuk", 0.74, 0.46, "garuda", 0.45], ["Panggung Kelir", 0.26, 0.28, "wayang", 0.9]],
		"bosses": [["Penjaga Bayang", "wayang", 0.18, 0.84, 1, "u_shadow_ring"], ["Golem Tengah Hari", "pasir", 0.88, 0.58, 1, "u_noon_sword"], ["Dalang Tanpa Wajah", "wayang", 0.12, 0.14, 1, "u_dalang_vest"]],
		"hub": [0.52, 0.52],
	},
	"GEARWOOD": {
		"name": "Hutan Roda Gigi", "lv": [80, 88], "biome": "gearwood", "amp": 5.0, "trees": 1.0, "flowers": 0.4, "grass": 1.0,
		"mood": "Hutan jati yang tumbuh menembus mesin tua. Roda gigi raksasa masih berputar di antara akar.",
		"zones": [["Akar Berputar", 0.64, 0.74, "garuda", 0.1], ["Poros Tua", 0.32, 0.64, "buto", 0.5], ["Sarang Tembaga", 0.64, 0.20, "garuda", 0.9]],
		"bosses": [["Buto Penebang", "buto", 0.84, 0.84, 1, "u_feller_axe"], ["Garuda Karat", "garuda", 0.14, 0.78, 1, "u_rust_bow"], ["Senapati Kelir", "wayang", 0.86, 0.14, 1, "u_kelir_helm"]],
		"hub": [0.52, 0.50],
	},
	"KAMANDANU": {
		"name": "Telaga Kamandanu", "lv": [86, 95], "biome": "kamandanu", "amp": 3.0, "trees": 0.8, "flowers": 0.9, "grass": 1.0,
		"mood": "Telaga suci tempat Raja Jayabaya bersemadi. Airnya memantulkan hari yang belum terjadi.",
		"zones": [["Tepi Telaga", 0.62, 0.74, "lontar", 0.1], ["Taman Teratai", 0.30, 0.66, "garuda", 0.5], ["Undakan Semadi", 0.64, 0.20, "lontar", 0.9]],
		"bosses": [["Kitab Air Suci", "lontar", 0.84, 0.84, 1, "u_holy_orb"], ["Garuda Telaga", "garuda", 0.14, 0.78, 1, "u_lake_dagger"], ["Penjaga Tirta", "pasir", 0.86, 0.14, 1, "u_tirta_shield"]],
		"pond": [0.36, 0.30, 52.0, 30.0], "hub": [0.52, 0.50],
	},
	"SANDS": {
		"name": "Gurun Waktu", "lv": [93, 102], "biome": "sands", "amp": 7.0, "trees": 0.15, "flowers": 0.0, "grass": 0.0,
		"mood": "Gurun dari pasir jam yang tumpah. Jam pasir raksasa berdiri miring dan kota lama terkubur di bawahnya.",
		"zones": [["Bukit Pasir Emas", 0.38, 0.74, "pasir", 0.1], ["Kaca Pecah", 0.70, 0.62, "buto", 0.5], ["Leher Jam", 0.36, 0.26, "pasir", 0.9]],
		"bosses": [["Raja Pasir", "pasir", 0.16, 0.84, 1, "u_sandking_plate"], ["Garuda Gurun", "garuda", 0.88, 0.80, 1, "u_dune_whip"], ["Buto Gurun", "buto", 0.14, 0.14, 1, "u_dune_mace"], ["Candrakala, Patih Pasir Waktu", "pasir", 0.82, 0.18, 2, "u_candrakala_mace"]],
		"hub": [0.50, 0.50],
	},
	"LIBRARY": {
		"name": "Pustaka Ramalan", "lv": [100, 109], "biome": "library", "amp": 4.0, "trees": 0.7, "flowers": 0.3, "grass": 0.6,
		"mood": "Perpustakaan lontar yang runtuh. Kitab ramalan Jayabaya terbang keluar dari rak dan memburu pembacanya.",
		"zones": [["Rak Luar", 0.38, 0.72, "lontar", 0.1], ["Lorong Naskah", 0.72, 0.58, "wayang", 0.5], ["Ruang Baca Raja", 0.36, 0.24, "lontar", 0.9]],
		"bosses": [["Jilid Terlarang", "lontar", 0.16, 0.84, 1, "u_forbidden_staff"], ["Juru Tulis Bisu", "wayang", 0.90, 0.70, 1, "u_scribe_robe"], ["Ramalan Ketujuh", "lontar", 0.12, 0.14, 1, "u_prophecy_amulet"]],
		"hub": [0.52, 0.50],
	},
	"CLOCKS": {
		"name": "Menara Candrasengkala", "lv": [107, 116], "biome": "clocks", "amp": 8.0, "trees": 0.3, "flowers": 0.0, "grass": 0.2,
		"mood": "Dataran tinggi berisi menara jam. Loncengnya berdentang tiap kali seseorang di Aincrad naik tingkat.",
		"zones": [["Halaman Lonceng", 0.40, 0.74, "buto", 0.1], ["Jembatan Jarum", 0.74, 0.50, "wayang", 0.5], ["Puncak Bandul", 0.36, 0.26, "buto", 0.9]],
		"bosses": [["Lonceng Berjalan", "pasir", 0.14, 0.86, 1, "u_bell_shield"], ["Buto Pengungkit", "buto", 0.90, 0.62, 1, "u_lever_greatsword"], ["Garuda Penjaga Menara", "garuda", 0.16, 0.14, 1, "u_tower_boots"], ["Kalamakara, Mahapatih Jam", "buto", 0.80, 0.18, 2, "u_mahapatih_axe"]],
		"hub": [0.52, 0.54],
	},
	"LABYRINTH6": {
		"name": "Labirin Roda Waktu", "lv": [114, 122], "biome": "dungeon", "tone": "clock", "amp": 0.0, "trees": 0.0, "flowers": 0.0, "grass": 0.0,
		"mood": "Lorong di dalam jam semesta. Batara Kala menunggu di balik pintu besar, menelan detik demi detik.",
		"zones": [["Lorong Detik", 0.55, 0.75, "wayang", 0.2], ["Lorong Menit", 0.45, 0.55, "lontar", 0.55], ["Lorong Abad", 0.55, 0.35, "buto", 0.9]],
		"bosses": [["Penjaga Detik", "wayang", 0.25, 0.75, 1, "u_second_dagger"], ["Penjaga Menit", "pasir", 0.65, 0.55, 1, "u_minute_mail"], ["Penjaga Abad", "buto", 0.25, 0.35, 1, "u_century_ring"], ["Batara Kala, Penelan Waktu", "kala", 0.5, 0.08, 2, "u_kala_greatsword"]],
		"hub": [0.925, 0.85],
	},
}

static func is_field(id: String) -> bool:
	return AREAS.has(id)

## Kota yang punya versi 3D.
const CITIES := {
	"TOWN": "Kota Sunda Land", "PORT": "Pelabuhan Hujung Galuh", "FORTRESS": "Benteng Tumapel", "SYLVARIA": "Desa Tarik",
	"URBUS": "Kota Medang", "ARCHOS": "Wilwatikta", "TIDEWATER": "Kota Sriwijaya", "TAMBORA": "Kota Tambora", "DAHA": "Kota Daha",
	"POHPITU": "Desa Poh Pitu", "WATUGALUH": "Desa Watugaluh", "TAMWLANG": "Desa Tamwlang",
	"CANGGU": "Desa Canggu", "SIMPING": "Desa Simping", "KUDADU": "Desa Kudadu",
	"MINANGA": "Kampung Minanga", "KOTAKAPUR": "Kampung Kota Kapur", "MUARAJAMBI": "Kampung Muara Jambi",
	"PEKAT": "Desa Pekat", "SANGGAR": "Desa Sanggar", "DOMPU": "Desa Dompu",
	"MAMENANG": "Desa Mamenang", "HANTANG": "Desa Hantang", "JARING": "Desa Jaring", "SARANJANA": "Saranjana",
}

## Desa kecil (bukan kota utama).
static func is_village(id: String) -> bool:
	var n: String = str(CITIES.get(id, ""))
	return id != "SYLVARIA" and (n.begins_with("Desa ") or n.begins_with("Kampung "))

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
	var hd: Array = HARD[int(b.get("f", 1))]
	return {
		"id": mob, "name": b["name"], "level": max(level, 1), "floor": int(b.get("f", 1)),
		"hp": int(b["hp"] * (1.0 + bonus * 0.2) * hd[0]), "atk": int(b["atk"] * (1.0 + bonus * 0.1) * hd[1]),
		"def": int(b["def"] * (1.0 + bonus * 0.08) * hd[2]), "exp": int(b["exp"] * (1.0 + bonus * 0.3) * hd[3]),
		"col": int(b["col"] * (1.0 + bonus * 0.18) * hd[3]),
		"drop": b.get("drop", ""), "dropChance": b.get("chance", 0.0), "boss": 0,
	}

## Elite (Floor 2+): lebih besar, HP ×2,2, hadiah ×2.
static func make_elite(s: Dictionary) -> Dictionary:
	s["elite"] = true
	s["hp"] = int(s["hp"] * 2.2)
	s["exp"] = int(s["exp"] * 2)
	s["col"] = int(s["col"] * 2)
	return s

## Boss: rank 1 = mini boss (HP ×6), rank 2 = boss utama (HP ×16) — sama dengan FieldEngine.bossDef.
static func boss_stats(mob: String, name: String, level: int, rank: int, drop: String) -> Dictionary:
	var s := mob_stats(mob, level)
	s["name"] = name
	s["boss"] = rank
	s["drop"] = drop
	if rank == 2:
		s["hp"] *= 16; s["atk"] = int(s["atk"] * 1.8); s["def"] = int(s["def"] * 1.5); s["exp"] *= 15; s["col"] *= 15
		s["dropChance"] = 0.35
		if mob in ["taurus_king", "nerius", "thalassa", "malvegar", "kala"]:
			s["final"] = 3 if mob == "taurus_king" else 4      # jumlah fase
			s["hp"] = int(s["hp"] * 1.5)
			s["atk"] = int(s["atk"] * 1.2)
	else:
		s["hp"] *= 6; s["atk"] = int(s["atk"] * 1.4); s["def"] = int(s["def"] * 1.25); s["exp"] *= 5; s["col"] *= 5
		s["dropChance"] = 0.15
	return s
