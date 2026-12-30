extends Node3D
## Monster Floor 2-3 (model buatan sendiri dari tools/make_mobs.py): kulit bertulang yang dianimasikan lewat
## kode. Boss memakai model yang sama dengan warna, zirah, mahkota, dan senjata sendiri (lihat BOSS).

const Weapons = preload("res://scripts/weapons.gd")
const Surf = preload("res://scripts/surf.gd")
const Trees = preload("res://scripts/trees.gd")
const DIR := "res://monsters/"

## file, tinggi model (m), gaya gerak, kekasaran, kuat butiran
const MOBS := {
	"bull": ["bull", 1.88, "quad", 0.85, 0.5], "toad": ["toad", 1.10, "hop", 0.35, 0.4], "lizard": ["lizard", 0.95, "crawl", 0.8, 1.0],
	"scorpion": ["scorpion", 1.80, "bug", 0.4, 0.4], "spider": ["spider", 1.35, "bug", 0.8, 0.5], "taurus": ["taurus", 2.20, "biped", 0.8, 0.4],
	"taurus_king": ["taurus", 2.20, "biped", 0.8, 0.4], "nepenthes": ["nepenthes", 2.10, "plant", 0.45, 0.3], "wisp": ["wisp", 2.10, "ghost", 0.4, 0.0],
	"gargoyle": ["gargoyle", 2.00, "biped", 0.95, 1.2], "golem": ["ice_golem", 2.45, "biped", 0.5, 1.0], "nerius": ["nerius", 3.55, "biped", 0.95, 0.8],
	# Floor 4
	"crab": ["crab", 1.05, "bug", 0.45, 0.6], "jelly": ["jelly", 2.10, "drift", 0.3, 0.0], "turtle": ["turtle", 1.55, "quad", 0.8, 0.8],
	"sahagin": ["sahagin", 1.95, "biped", 0.4, 0.5], "serpent": ["serpent", 2.20, "serpent", 0.35, 0.5], "thalassa": ["thalassa", 3.70, "kraken", 0.4, 0.4],
	# Floor 5
	"komodo": ["komodo", 1.40, "crawl", 0.75, 1.0], "banaspati": ["banaspati", 2.05, "ghost", 0.7, 0.3], "arwah": ["arwah", 2.10, "ghost", 0.95, 0.4],
	"dwarapala": ["dwarapala", 2.45, "biped", 0.95, 1.2], "magma": ["magma", 2.40, "biped", 0.95, 1.2], "malvegar": ["malvegar", 3.90, "biped", 0.6, 0.4],
	# Floor 6
	"wayang": ["wayang", 2.10, "biped", 0.45, 0.3], "lontar": ["lontar", 1.90, "book", 0.8, 0.3], "pasir": ["pasir", 2.65, "biped", 0.9, 1.0],
	"garuda": ["garuda", 2.15, "biped", 0.45, 0.3], "buto": ["buto", 2.45, "biped", 0.7, 0.6], "kala": ["kala", 4.10, "biped", 0.55, 0.5],
}
## Titik tempel zirah: kepala [tulang, puncak kepala, jari], bahu [tulang, posisi, jari, arah], punggung [[tulang, posisi, jari]...], tangan [tulang, posisi]
const ANCHOR := {
	"bull": {"head": ["Head", Vector3(0, 1.60, 1.08), 0.20], "sh": ["LegF?", Vector3(0.50, 1.22, 0.45), 0.27, Vector3(1, 0.5, 0)], "back": [["Chest", Vector3(0, 1.80, 0.38), 0.24], ["Root", Vector3(0, 1.56, -0.10), 0.30], ["Root", Vector3(0, 1.48, -0.55), 0.28]]},
	"toad": {"head": ["Head", Vector3(0, 1.00, 0.42), 0.15], "sh": ["LegB?", Vector3(0.62, 0.58, -0.36), 0.22, Vector3(1, 0.8, 0)], "back": [["Root", Vector3(0, 0.98, 0.0), 0.26], ["Root", Vector3(0, 0.95, -0.38), 0.26]]},
	"lizard": {"head": ["Head", Vector3(0, 0.83, 0.92), 0.13], "sh": ["LegF?", Vector3(0.34, 0.62, 0.42), 0.19, Vector3(1, 0.8, 0)], "back": [["Chest", Vector3(0, 0.78, 0.35), 0.24], ["Root", Vector3(0, 0.78, -0.10), 0.27], ["Root", Vector3(0, 0.76, -0.50), 0.22]]},
	"scorpion": {"head": ["Head", Vector3(0, 0.58, 0.40), 0.16], "sh": ["Claw?", Vector3(0.62, 0.60, 0.98), 0.17, Vector3(0.3, 1, 0)], "back": [["Root", Vector3(0, 0.60, 0.12), 0.28], ["Root", Vector3(0, 0.63, -0.30), 0.30]]},
	"spider": {"head": ["Head", Vector3(0, 0.78, 0.44), 0.15], "sh": ["Tail1", Vector3(0.40, 1.16, -0.62), 0.22, Vector3(1, 0.9, 0)], "back": [["Tail1", Vector3(0, 1.33, -0.52), 0.30], ["Tail1", Vector3(0, 1.28, -0.95), 0.24]]},
	"taurus": {"head": ["Head", Vector3(0, 2.10, 0.18), 0.16], "sh": ["Arm?", Vector3(0.52, 1.72, 0.0), 0.21, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.71, 0.80, 0.20)},
	"nepenthes": {"head": ["Lid", Vector3(0, 2.10, -0.02), 0.26], "sh": ["Chest", Vector3(0.42, 1.10, 0), 0.20, Vector3(1, 0.4, 0)], "back": []},
	"wisp": {"head": ["Head", Vector3(0, 1.68, 0.04), 0.14], "sh": ["Arm?", Vector3(0.26, 1.16, 0), 0.13, Vector3(0.8, 1, 0)], "back": [], "hand": Vector3(0.58, 0.74, 0.20)},
	"gargoyle": {"head": ["Head", Vector3(0, 1.80, 0.26), 0.13], "sh": ["Arm?", Vector3(0.39, 1.49, 0.08), 0.16, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.56, 0.60, 0.32)},
	"ice_golem": {"head": ["Head", Vector3(0, 2.27, 0.28), 0.20], "sh": ["Arm?", Vector3(0.78, 2.12, 0.0), 0.26, Vector3(0.6, 1, 0)], "back": [], "hand": Vector3(0.96, 0.52, 0.32)},
	"crab": {"head": ["Head", Vector3(0, 0.98, 0.44), 0.17], "sh": ["Claw?", Vector3(0.80, 0.96, 1.05), 0.20, Vector3(0.4, 1, 0)], "back": [["Root", Vector3(0, 1.02, 0.12), 0.34], ["Root", Vector3(0, 0.98, -0.25), 0.30]]},
	"jelly": {"head": ["Root", Vector3(0, 2.08, 0), 0.24], "sh": ["Root", Vector3(0.50, 1.80, 0), 0.20, Vector3(0.8, 1, 0)], "back": []},
	"turtle": {"head": ["Head", Vector3(0, 1.00, 1.16), 0.15], "sh": ["LegF?", Vector3(0.66, 0.62, 0.58), 0.24, Vector3(1, 0.6, 0)], "back": [["Root", Vector3(0, 1.40, 0.05), 0.34], ["Root", Vector3(0, 1.36, -0.42), 0.32]]},
	"sahagin": {"head": ["Head", Vector3(0, 1.84, 0.20), 0.15], "sh": ["Arm?", Vector3(0.38, 1.48, 0.03), 0.16, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.58, 0.62, 0.28)},
	"serpent": {"head": ["Head", Vector3(0, 2.02, 0.32), 0.14], "sh": ["Chest", Vector3(0.24, 0.78, 0.30), 0.18, Vector3(1, 0.7, 0)], "back": []},
	"thalassa": {"head": ["Head", Vector3(0, 3.38, 0.08), 0.24], "sh": ["Arm?", Vector3(0.50, 2.70, 0.02), 0.22, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.93, 1.42, 0.50)},
	"komodo": {"head": ["Head", Vector3(0, 1.28, 1.42), 0.17], "sh": ["LegF?", Vector3(0.44, 0.86, 0.58), 0.26, Vector3(1, 0.8, 0)], "back": [["Chest", Vector3(0, 1.10, 0.45), 0.30], ["Root", Vector3(0, 1.04, -0.15), 0.34], ["Root", Vector3(0, 1.02, -0.70), 0.30]]},
	"banaspati": {"head": ["Head", Vector3(0, 1.72, 0.10), 0.34], "sh": ["Head", Vector3(0.48, 1.40, 0.0), 0.18, Vector3(1, 0.6, 0)], "back": []},
	"arwah": {"head": ["Head", Vector3(0, 2.04, 0.02), 0.20], "sh": ["Root", Vector3(0.36, 1.60, 0.0), 0.18, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.77, 0.94, 0.50)},
	"dwarapala": {"head": ["Head", Vector3(0, 2.18, 0.10), 0.30], "sh": ["Arm?", Vector3(0.60, 1.66, 0.03), 0.22, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.83, 0.66, 0.38)},
	"magma": {"head": ["Head", Vector3(0, 2.18, 0.42), 0.20], "sh": ["Arm?", Vector3(0.80, 2.14, 0.06), 0.28, Vector3(0.6, 1, 0)], "back": [], "hand": Vector3(1.03, 0.56, 0.46)},
	"malvegar": {"head": ["Head", Vector3(0, 3.40, 0.05), 0.26], "sh": ["Arm?", Vector3(0.56, 2.74, 0.0), 0.20, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.92, 1.56, 0.50)},
	"wayang": {"head": ["Head", Vector3(0, 1.96, 0.05), 0.13], "sh": ["Arm?", Vector3(0.30, 1.56, 0.02), 0.13, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.465, 0.49, 0.28)},
	"lontar": {"head": ["Head", Vector3(0, 1.68, 0.05), 0.20], "sh": ["Head", Vector3(0.24, 1.50, 0.04), 0.14, Vector3(1, 0.7, 0)], "back": []},
	"pasir": {"head": ["Head", Vector3(0, 2.50, 0.10), 0.20], "sh": ["Arm?", Vector3(0.74, 2.12, 0.02), 0.25, Vector3(0.6, 1, 0)], "back": [], "hand": Vector3(0.95, 0.62, 0.32)},
	"garuda": {"head": ["Head", Vector3(0, 1.94, 0.15), 0.15], "sh": ["Arm?", Vector3(0.38, 1.54, 0.06), 0.16, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.54, 0.70, 0.30)},
	"buto": {"head": ["Head", Vector3(0, 2.24, 0.14), 0.28], "sh": ["Arm?", Vector3(0.64, 1.80, 0.03), 0.23, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(0.89, 0.66, 0.40)},
	"kala": {"head": ["Head", Vector3(0, 3.42, 0.10), 0.30], "sh": ["Arm?", Vector3(0.72, 2.80, 0.0), 0.28, Vector3(0.75, 1, 0)], "back": [], "hand": Vector3(1.10, 1.40, 0.54)},
	"nerius": {"head": ["Head", Vector3(0, 3.16, 0.14), 0.24], "sh": ["Arm?", Vector3(0.70, 2.62, 0.0), 0.30, Vector3(0.7, 1, 0)], "back": [], "hand": Vector3(1.22, 0.75, 0.42)},
}
## nama boss → tint (pengali kulit), zirah, tema senjata, senjata kanan/kiri, tingkat zirah, mahkota, pendar
const BOSS := {
	# Floor 2
	"Banteng Gemuruh": {"tint": "ffe8b0", "armor": "b8862e", "th": "GOLD", "pad": 2, "glow": "ffd83a"},
	"Katak Raja Kolam": {"tint": "b8ffa0", "armor": "c99a2e", "th": "GOLD", "pad": 1, "crown": 3},
	"Tanduk Baja": {"tint": "a8b4c8", "armor": "6b7484", "th": "STEEL", "pad": 3},
	"Kadal Batu Purba": {"tint": "d8d0c8", "armor": "7a746c", "th": "IRON", "pad": 3},
	"Kalajengking Merah": {"tint": "ff8a70", "armor": "8a2418", "th": "BLOOD", "pad": 2, "glow": "ff4a1e"},
	"Penguasa Puncak": {"tint": "ffc890", "armor": "a8682c", "th": "BRONZE", "pad": 2, "crown": 2},
	"Gargantua, Kadal Mesa": {"tint": "ff9a5a", "armor": "c98a2e", "th": "GOLD", "pad": 3, "crown": 3, "glow": "ff8a1e"},
	"Kalajengking Pasir": {"tint": "ffe09a", "armor": "b89a5a", "th": "BRONZE", "pad": 2},
	"Komandan Taurus": {"tint": "e8c8b0", "armor": "8e2a22", "th": "STEEL", "r": "Axe", "l": "Shield_Heater", "pad": 2, "crown": 1},
	"Ratu Kalajengking": {"tint": "c890ff", "armor": "5a2a78", "th": "SHADOW", "pad": 3, "crown": 3, "glow": "b44aff"},
	"Katak Racun": {"tint": "d890ff", "armor": "4a6a2a", "th": "MOSS", "pad": 2, "glow": "8aff3a"},
	"Kadal Lumpur": {"tint": "9aa068", "armor": "5a4a2a", "th": "MOSS", "pad": 2},
	"Hantu Kabut": {"tint": "a8e8ff", "armor": "5a7a8a", "th": "FROST", "pad": 2, "crown": 2, "glow": "6adcff"},
	"Banteng Hitam": {"tint": "50484e", "armor": "2a2a32", "th": "BLOOD", "pad": 3, "glow": "ff2a1e"},
	"Kepala Rampok Taurus": {"tint": "ffd0a0", "armor": "5a4030", "th": "IRON", "r": "Axe_Small", "l": "Axe_Small", "pad": 1},
	"Jenderal Taurus": {"tint": "c89a88", "armor": "a8321e", "th": "GOLD", "r": "Claymore", "l": "", "pad": 3, "crown": 2},
	"Kalajengking Kristal": {"tint": "c8a0ff", "armor": "8a6ad8", "th": "FROST", "pad": 2, "glow": "b48aff", "crystal": "b48aff"},
	"Penjaga Benteng Taurus": {"tint": "b8a8a0", "armor": "6b6f78", "th": "STEEL", "r": "Spear", "l": "Shield_Round", "pad": 3, "crown": 1},
	"Basilisk Permata": {"tint": "90ffe0", "armor": "3a8a7a", "th": "FROST", "pad": 2, "glow": "3affd0", "crystal": "5affd8"},
	"Nerakhan, Basilisk Kristal": {"tint": "b090ff", "armor": "5a3a9a", "th": "SHADOW", "pad": 3, "crown": 3, "glow": "a06aff", "crystal": "b07aff"},
	"Penjaga Gerbang Taurus": {"tint": "d8c0b0", "armor": "8a4a2a", "th": "BRONZE", "r": "Spear", "l": "Shield_Round_2", "pad": 2},
	"Taurus Berzirah": {"tint": "a89890", "armor": "9aa4b4", "th": "STEEL", "r": "Hammer_Double", "l": "", "pad": 3, "crown": 2},
	"Dukun Taurus": {"tint": "c8a0c8", "armor": "5a2a6b", "th": "SHADOW", "r": "Scythe", "l": "", "pad": 1, "crown": 2, "glow": "c04aff"},
	"Asterion, Raja Taurus": {"tint": "ff9078", "armor": "c98a1e", "th": "BLOOD", "r": "Axe_Double", "l": "Axe_Double", "pad": 3, "crown": 3, "glow": "ff3a14"},
	# Floor 3
	"Nepenthes Ratu": {"tint": "ffb0c8", "armor": "b83a6a", "th": "HONEY", "pad": 2, "crown": 3, "glow": "ff6aa8"},
	"Roh Lentera Tua": {"tint": "ffd890", "armor": "8a6a35", "th": "GOLD", "r": "Scythe", "pad": 1, "crown": 2, "glow": "ffc83a"},
	"Penjaga Pohon Menara": {"tint": "b0d890", "armor": "5a4a2a", "th": "MOSS", "pad": 3, "crown": 2},
	"Pemburu Kolam": {"tint": "90d8ff", "armor": "2a5a7a", "th": "FROST", "pad": 1},
	"Ratu Jaring Tebing": {"tint": "e0d0ff", "armor": "8a7ab8", "th": "STEEL", "pad": 2, "crown": 3, "glow": "c8a8ff"},
	"Gargoyle Penjaga Air": {"tint": "a0d0e8", "armor": "3a6a8a", "th": "FROST", "r": "Spear", "l": "Shield_Heater", "pad": 2, "crown": 1},
	"Roh Kabut Perak": {"tint": "d8e4f0", "armor": "9aa8b8", "th": "HOLY", "r": "Spear", "pad": 1, "crown": 2, "glow": "e8f4ff"},
	"Penenun Kabut": {"tint": "b0b0ff", "armor": "5a5aa8", "th": "SHADOW", "r": "Scythe", "pad": 2, "crown": 2, "glow": "8a8aff"},
	"Selenaria, Roh Bulan": {"tint": "f0e8ff", "armor": "c8b8f0", "th": "HOLY", "r": "Spear", "pad": 3, "crown": 3, "glow": "e0d0ff", "crystal": "d8c8ff"},
	"Gargoyle Es": {"tint": "c0e8ff", "armor": "6a9ab8", "th": "FROST", "r": "Hammer_Small", "pad": 2, "crystal": "8ae0ff"},
	"Golem Gletser": {"tint": "d0f0ff", "armor": "5a8aa8", "th": "FROST", "pad": 3, "crystal": "7ad8ff"},
	"Jantung Kristal": {"tint": "e0b8ff", "armor": "7a5aa8", "th": "FROST", "pad": 2, "crown": 3, "glow": "e08aff", "crystal": "e09aff"},
	"Laba-laba Sutra Hitam": {"tint": "707088", "armor": "2a2a3a", "th": "SHADOW", "pad": 2},
	"Nepenthes Jamur Busuk": {"tint": "a8c0a0", "armor": "4a5a3a", "th": "MOSS", "pad": 2, "glow": "5affa0"},
	"Ratu Sarang Laba-laba": {"tint": "ff9090", "armor": "6e1016", "th": "BLOOD", "pad": 3, "crown": 3, "glow": "ff2a3a"},
	"Golem Penjaga Gerbang": {"tint": "c8b8d8", "armor": "4a3a6a", "th": "SHADOW", "pad": 3, "crown": 1, "glow": "9a5aff"},
	"Penjaga Akar": {"tint": "b8c890", "armor": "5a4a2a", "th": "MOSS", "pad": 2, "crystal": "8aff6a"},
	"Golem Lumut Purba": {"tint": "90b878", "armor": "4a5a2a", "th": "MOSS", "pad": 3, "crown": 2, "crystal": "aaff5a"},
	# Floor 4
	"Kepiting Raja Koral": {"tint": "ffb0a0", "armor": "c98a2e", "th": "GOLD", "pad": 2, "crown": 3},
	"Ubur-ubur Biru": {"tint": "80c0ff", "armor": "3a6ab8", "th": "FROST", "pad": 1, "crown": 2, "glow": "5ab0ff"},
	"Cangkang Besi": {"tint": "8a94a8", "armor": "5a6474", "th": "STEEL", "pad": 3},
	"Penari Laguna": {"tint": "ffb0e8", "armor": "b86aa8", "th": "HOLY", "pad": 1, "crown": 3, "glow": "ff90dc"},
	"Kura-kura Teratai": {"tint": "b8ffb0", "armor": "4a8a5a", "th": "MOSS", "pad": 2, "crown": 2},
	"Pendeta Sahagin": {"tint": "c0a0ff", "armor": "5a3a8a", "th": "SHADOW", "r": "Scythe", "pad": 1, "crown": 2, "glow": "b070ff"},
	"Penombak Bakau": {"tint": "a0d890", "armor": "4a5a2a", "th": "MOSS", "r": "Spear", "l": "Shield_Round", "pad": 2},
	"Capit Lumpur": {"tint": "9a8868", "armor": "4a3a24", "th": "IRON", "pad": 2},
	"Ular Akar Bakau": {"tint": "90c070", "armor": "4a5a2a", "th": "MOSS", "pad": 2, "crown": 1, "glow": "a0ff4a"},
	"Perompak Sisik": {"tint": "d8c090", "armor": "6b4a2a", "th": "IRON", "r": "Axe_Small", "l": "Axe_Small", "pad": 1},
	"Ubur-ubur Palka": {"tint": "a0ffb0", "armor": "3a8a5a", "th": "MOSS", "pad": 1, "glow": "5aff8a"},
	"Juru Meriam Sahagin": {"tint": "b0b8c8", "armor": "4a5260", "th": "STEEL", "r": "Hammer_Double", "pad": 3},
	"Kapten Dagan": {"tint": "ff9a80", "armor": "c98a1e", "th": "GOLD", "r": "Claymore", "l": "", "pad": 3, "crown": 3, "glow": "ff5a2a"},
	"Penjaga Mutiara": {"tint": "f0e8ff", "armor": "b8b0d8", "th": "HOLY", "pad": 2, "crown": 2, "crystal": "f0e0ff"},
	"Kepiting Mutiara": {"tint": "e8e0ff", "armor": "a8a0c8", "th": "HOLY", "pad": 2, "glow": "e0d0ff", "crystal": "e8d8ff"},
	"Kura-kura Purba": {"tint": "b0a088", "armor": "6a5a3a", "th": "BRONZE", "pad": 3, "crown": 3},
	"Ular Petir": {"tint": "ffe890", "armor": "b8932e", "th": "GOLD", "pad": 2, "crown": 2, "glow": "ffe03a"},
	"Ubur-ubur Badai": {"tint": "b090ff", "armor": "5a3a9a", "th": "SHADOW", "pad": 1, "crown": 2, "glow": "b07aff"},
	"Ular Karang Hitam": {"tint": "606a80", "armor": "2a2a3a", "th": "BLOOD", "pad": 3, "glow": "ff3a4a"},
	"Raijura, Naga Badai": {"tint": "a0c8ff", "armor": "3a4a8a", "th": "FROST", "pad": 3, "crown": 3, "glow": "7ad0ff", "crystal": "8ae0ff"},
	"Penjaga Pasang": {"tint": "80b8d8", "armor": "2a5a7a", "th": "FROST", "pad": 3, "crown": 1},
	"Penyihir Pasang": {"tint": "90e0ff", "armor": "2a5a8a", "th": "FROST", "r": "Scythe", "pad": 1, "crown": 2, "glow": "5ae0ff"},
	"Ular Palung": {"tint": "7080c0", "armor": "2a2a5a", "th": "SHADOW", "pad": 2, "crown": 2, "glow": "6a7aff"},
	"Thalassa, Ratu Pasang": {"tint": "e8f8ff", "armor": "d8a02a", "th": "GOLD", "r": "Spear", "pad": 3, "glow": "5affee"},
	# Floor 5
	"Komodo Penjaga Desa": {"tint": "e0c8a8", "armor": "8a5a2a", "th": "BRONZE", "pad": 2},
	"Arwah Prajurit": {"tint": "d8d0ff", "armor": "5a5a7a", "th": "STEEL", "r": "Claymore", "pad": 2, "crown": 1, "glow": "b8a0ff"},
	"Moncong Arang": {"tint": "8a8088", "armor": "3a3438", "th": "BLOOD", "pad": 3, "glow": "ff4a1e"},
	"Banaspati Kuning": {"tint": "fff0a0", "armor": "c9a02e", "th": "GOLD", "pad": 1, "crown": 2, "glow": "ffe03a"},
	"Raksasa Belerang": {"tint": "ffe860", "armor": "a88a1e", "th": "GOLD", "pad": 2, "crystal": "fff04a", "glow": "e8ff3a"},
	"Komodo Belerang": {"tint": "f0e080", "armor": "9a8a2a", "th": "MOSS", "pad": 2, "glow": "d8ff3a", "crystal": "f4ff5a"},
	"Juru Kunci Makam": {"tint": "b8c8b0", "armor": "5a6a3a", "th": "MOSS", "r": "Scythe", "pad": 1, "crown": 2, "glow": "8aff6a"},
	"Arca Terkubur": {"tint": "e8c8a0", "armor": "8a6a3a", "th": "BRONZE", "r": "Hammer_Double", "pad": 2, "crown": 1},
	"Banaspati Sumur": {"tint": "a8e0ff", "armor": "3a6a8a", "th": "FROST", "pad": 1, "crown": 2, "glow": "4ab8ff"},
	"Mulut Kawah": {"tint": "ff9070", "armor": "5a2018", "th": "BLOOD", "pad": 2, "glow": "ff6a1e"},
	"Komodo Obsidian": {"tint": "706880", "armor": "2a2434", "th": "SHADOW", "pad": 3, "glow": "b44aff", "crystal": "8a5aff"},
	"Lidah Api": {"tint": "ffb090", "armor": "8a2a1a", "th": "GOLD", "pad": 1, "crown": 3, "glow": "ff7a1e"},
	"Agnirana, Raksasa Lahar": {"tint": "ffa080", "armor": "7a2a1a", "th": "GOLD", "r": "Hammer_Double", "l": "", "pad": 3, "crown": 3, "glow": "ff8a2a", "crystal": "ff6a2a"},
	"Dwarapala Kiri": {"tint": "d8e0e8", "armor": "6a7a8a", "th": "STEEL", "r": "Hammer_Double", "pad": 2, "crown": 2},
	"Dwarapala Kanan": {"tint": "f0d8b8", "armor": "a8782e", "th": "GOLD", "r": "Hammer_Double", "pad": 2, "crown": 2},
	"Pendeta Abu": {"tint": "e8d8c8", "armor": "8a3a2a", "th": "BLOOD", "r": "Scythe", "pad": 1, "crown": 3, "glow": "ff5a2a"},
	"Naga Kawah": {"tint": "d89070", "armor": "6a2a1a", "th": "BLOOD", "pad": 3, "crown": 3, "glow": "ff5a1e"},
	"Panglima Letusan": {"tint": "e8a890", "armor": "4a3a3a", "th": "IRON", "r": "Axe_Double", "pad": 3, "crown": 1, "glow": "ffa02a"},
	"Arwah Panglima": {"tint": "c8b8b8", "armor": "7a1a1a", "th": "GOLD", "r": "Claymore", "pad": 3, "crown": 3, "glow": "ff3a2a"},
	"Rangga Wesi, Senapati Kaldera": {"tint": "b8b0b8", "armor": "b8862e", "th": "GOLD", "r": "Claymore", "l": "Shield_Heater", "pad": 3, "crown": 3, "glow": "ff6a1e", "crystal": "ff5a1e"},
	"Penjaga Kenangan": {"tint": "c0b8d0", "armor": "4a4a6a", "th": "STEEL", "r": "Hammer_Double", "pad": 3, "crown": 1},
	"Tangis Tambora": {"tint": "c8c0e0", "armor": "3a3a5a", "th": "SHADOW", "r": "Scythe", "pad": 1, "crown": 2, "glow": "9a7aff"},
	"Komodo Purba": {"tint": "a89078", "armor": "5a4a3a", "th": "BRONZE", "pad": 3, "crown": 3, "glow": "ffb03a"},
	"Malvegar, Raja Abu": {"tint": "fff0e0", "armor": "c8902a", "th": "GOLD", "r": "Claymore", "pad": 2, "glow": "ff7a2a"},
	# Floor 6
	"Penjaga Bayang": {"tint": "9088b0", "armor": "3a3458", "th": "SHADOW", "r": "Spear", "l": "Shield_Round", "pad": 2, "crown": 1, "glow": "b07aff"},
	"Golem Tengah Hari": {"tint": "ffe8b0", "armor": "c9a02e", "th": "GOLD", "pad": 3, "crown": 2, "glow": "ffd83a"},
	"Dalang Tanpa Wajah": {"tint": "d8c8c0", "armor": "5a1a1a", "th": "BLOOD", "r": "Scythe", "pad": 2, "crown": 3, "glow": "ff3a4a"},
	"Buto Penebang": {"tint": "b8d090", "armor": "5a4a2a", "th": "MOSS", "r": "Axe_Double", "pad": 2, "crown": 1},
	"Garuda Karat": {"tint": "c89070", "armor": "6a3a20", "th": "BRONZE", "pad": 2, "crown": 2, "glow": "ffa04a"},
	"Senapati Kelir": {"tint": "ffe0a0", "armor": "a8281e", "th": "GOLD", "r": "Claymore", "l": "Shield_Heater", "pad": 3, "crown": 3},
	"Kitab Air Suci": {"tint": "b0e8ff", "armor": "3a7a9a", "th": "FROST", "pad": 1, "crown": 2, "glow": "5ad8ff"},
	"Garuda Telaga": {"tint": "90d0e0", "armor": "2a6a8a", "th": "FROST", "pad": 2, "crown": 2, "glow": "5ae8ff"},
	"Penjaga Tirta": {"tint": "b0c8d8", "armor": "4a7a8a", "th": "FROST", "pad": 3, "crown": 1, "glow": "6ae0ff", "crystal": "8ae8ff"},
	"Raja Pasir": {"tint": "ffd890", "armor": "b8862e", "th": "GOLD", "pad": 3, "crown": 3, "glow": "ffc03a"},
	"Garuda Gurun": {"tint": "ffd8a0", "armor": "a87a3a", "th": "BRONZE", "pad": 2, "crown": 2, "glow": "ffd05a"},
	"Buto Gurun": {"tint": "e8c090", "armor": "8a6a3a", "th": "BRONZE", "r": "Hammer_Double", "pad": 3, "crown": 1},
	"Candrakala, Patih Pasir Waktu": {"tint": "c8b0ff", "armor": "5a3a9a", "th": "SHADOW", "r": "Hammer_Double", "l": "", "pad": 3, "crown": 3, "glow": "c07aff", "crystal": "b88aff"},
	"Jilid Terlarang": {"tint": "a07090", "armor": "4a1a3a", "th": "BLOOD", "pad": 2, "crown": 2, "glow": "ff3a7a"},
	"Juru Tulis Bisu": {"tint": "c0c0d0", "armor": "2a2a3a", "th": "SHADOW", "r": "Scythe", "pad": 1, "crown": 2, "glow": "9a9aff"},
	"Ramalan Ketujuh": {"tint": "fff0c0", "armor": "c89a2e", "th": "HOLY", "pad": 2, "crown": 3, "glow": "fff08a"},
	"Lonceng Berjalan": {"tint": "d8b070", "armor": "a8782e", "th": "BRONZE", "pad": 3, "crown": 2, "glow": "5affe0"},
	"Buto Pengungkit": {"tint": "a8a0b8", "armor": "4a4a5a", "th": "STEEL", "r": "Claymore", "l": "", "pad": 3, "crown": 1, "glow": "5affe0"},
	"Garuda Penjaga Menara": {"tint": "b0b8e0", "armor": "4a5a8a", "th": "STEEL", "pad": 3, "crown": 3, "glow": "7ab0ff"},
	"Kalamakara, Mahapatih Jam": {"tint": "a08098", "armor": "b8862e", "th": "GOLD", "r": "Axe_Double", "l": "", "pad": 3, "crown": 3, "glow": "3affe0", "crystal": "4affe8"},
	"Penjaga Detik": {"tint": "a8e0d8", "armor": "2a5a5a", "th": "STEEL", "r": "Spear", "pad": 2, "crown": 2, "glow": "4affe8"},
	"Penjaga Menit": {"tint": "c8d0e8", "armor": "4a5a7a", "th": "STEEL", "pad": 3, "crown": 2, "glow": "7ad0ff"},
	"Penjaga Abad": {"tint": "d0a0a0", "armor": "6a2a2a", "th": "BLOOD", "r": "Hammer_Double", "pad": 3, "crown": 3, "glow": "ff5a3a"},
	"Batara Kala, Penelan Waktu": {"tint": "f0f4ff", "armor": "d8a02a", "th": "GOLD", "r": "Claymore", "pad": 2, "glow": "4affe8"},
	"Nerius, Raja Treant": {"tint": "ffe8c8", "armor": "8a6a2a", "th": "GOLD", "pad": 2, "crown": 3, "glow": "b0ff4a"},
}

const GLOW_SHADER := """
shader_type spatial;
render_mode unshaded;
uniform vec3 tint = vec3(1.0);
uniform float alpha = 1.0;
varying vec3 p;
void vertex() { p = VERTEX; }
void fragment() {
	float f = pow(1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0), 1.6);
	ALBEDO = COLOR.rgb * tint * (1.15 + 0.35 * sin(TIME * 2.6 + p.y * 5.0)) + f * 0.5 * tint;
	//ALPHA
}
"""

static var _mats := {}
static var _glow_sh := {}

var sk: Skeleton3D
var mesh_node: MeshInstance3D
var mob := ""
var style := "biped"
var body: Node3D
var k := 1.0
var lift := 0.0
var _b := {}
var _rest_y := 0.0

static func has(id: String) -> bool:
	return MOBS.has(id) and ResourceLoader.exists(DIR + str(MOBS[id][0]) + ".glb")

static func build(id: String, height: float, boss := "") -> Node3D:
	var r: Node3D = load("res://scripts/mob_rig.gd").new()
	r.call("_make", id, height, BOSS.get(boss, {}))
	return r

static func _glow_mat(tint: Color, clear: bool) -> ShaderMaterial:
	var key := "g%s%s" % [tint.to_html(), clear]
	if _mats.has(key):
		return _mats[key]
	if not _glow_sh.has(clear):
		var s := Shader.new()
		s.code = GLOW_SHADER.replace("//ALPHA", "ALPHA = clamp(0.42 + f * 0.6, 0.0, 0.95) * smoothstep(0.02, 0.55, p.y);" if clear else "")
		_glow_sh[clear] = s
	var m := ShaderMaterial.new()
	m.shader = _glow_sh[clear]
	m.set_shader_parameter("tint", Vector3(tint.r, tint.g, tint.b))
	_mats[key] = m
	return m

static func _skin(id: String, tint: Color, horn: bool) -> StandardMaterial3D:
	var key := "%s%s%s" % [id, tint.to_html(), horn]
	if _mats.has(key):
		return _mats[key]
	var d: Array = MOBS[id]
	var m := StandardMaterial3D.new()
	m.vertex_color_use_as_albedo = true
	m.albedo_color = tint
	m.roughness = 0.4 if horn else float(d[3])
	m.rim_enabled = true
	m.rim = 0.45
	m.rim_tint = 0.7
	if not horn and float(d[4]) > 0.0 and Surf.detail:
		m.normal_enabled = true
		m.normal_texture = Surf.tex("rock_n" if id in ["lizard", "gargoyle", "golem", "scorpion", "dwarapala", "magma", "komodo"] else "bark_n")
		m.normal_scale = float(d[4])
		m.uv1_scale = Vector3(1.4, 1.4, 1.4)
	_mats[key] = m
	return m

func _make(id: String, height: float, o: Dictionary) -> void:
	mob = id
	var d: Array = MOBS[id]
	style = d[2]
	body = (load(DIR + str(d[0]) + ".glb") as PackedScene).instantiate()
	add_child(body)
	k = height / float(d[1])
	body.scale = Vector3.ONE * k
	for n in body.find_children("*", "Skeleton3D", true, false):
		sk = n
	for n in body.find_children("*", "MeshInstance3D", true, false):
		mesh_node = n
	for i in sk.get_bone_count():
		_b[sk.get_bone_name(i)] = i
	_rest_y = sk.get_bone_rest(_b["Root"]).origin.y
	mesh_node.extra_cull_margin = 1.5
	var tint := Color.html(str(o.get("tint", "ffffff"))) * (1.25 if not o.is_empty() else 1.0)
	var gl := Color.html(str(o["glow"])) * 1.6 if o.has("glow") else Color(1.2, 1.2, 1.2)
	for i in mesh_node.mesh.get_surface_count():
		var nm := str(mesh_node.mesh.surface_get_material(i).resource_name)
		if nm == "Glow":
			mesh_node.set_surface_override_material(i, _glow_mat(tint if id in ["wisp", "jelly"] else gl, id in ["wisp", "jelly"]))
		else:
			mesh_node.set_surface_override_material(i, _skin(id, tint, nm == "Horn"))
	if id in ["wisp", "jelly", "arwah", "banaspati", "lontar"]:
		lift = 0.35
	if id == "nerius":
		_foliage()
	if o.is_empty():
		if id == "taurus":
			_weapon("R", "Axe", "IRON")
		elif id == "sahagin":
			_weapon("R", "Spear", "BRONZE")
		elif id == "dwarapala":
			_weapon("R", "Hammer_Double", "IRON")
		elif id == "wayang":
			_weapon("R", "Spear", "BRONZE")
		elif id == "buto":
			_weapon("R", "Hammer_Double", "BRONZE")
		return
	_dress(str(d[0]), o)

## Benda yang menempel ke tulang, posisi dalam ruang model.
func _put(bone: String, mesh: Mesh, m: Material, at: Vector3, basis := Basis.IDENTITY) -> void:
	if not _b.has(bone):
		return
	var a := sk.get_node_or_null("At_" + bone) as BoneAttachment3D
	if a == null:
		a = BoneAttachment3D.new()
		a.name = "At_" + bone
		a.bone_name = bone
		sk.add_child(a)
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	if m:
		mi.material_override = m
	a.add_child(mi)
	mi.transform = Transform3D(basis, at - sk.get_bone_global_rest(_b[bone]).origin)

func _along(dir: Vector3) -> Basis:
	return Basis(Quaternion(Vector3.UP, dir.normalized()))

func _spike(r: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = 0.0
	c.bottom_radius = r
	c.height = h
	c.radial_segments = 7
	c.rings = 1
	return c

func _torus(r: float, th: float) -> TorusMesh:
	var t := TorusMesh.new()
	t.inner_radius = r - th
	t.outer_radius = r + th
	t.rings = 20
	t.ring_segments = 6
	return t

func _dome(r: float, depth: float) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = depth
	s.is_hemisphere = true
	s.radial_segments = 16
	s.rings = 5
	return s

func _metal(c: Color, rough := 0.38) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.metallic = 0.65
	m.roughness = rough
	m.metallic_specular = 0.7
	m.rim_enabled = true
	m.rim = 0.4
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	return m

func _dress(file: String, o: Dictionary) -> void:
	var a: Dictionary = ANCHOR[file]
	var c := Color.html(str(o.get("armor", "8a8a8a")))
	var plate := _metal(c)
	var rim := _metal(c.lightened(0.45), 0.25)
	var steel := Weapons.mat(str(o["th"]), "edge")
	var pad := int(o.get("pad", 1))
	var sh: Array = a["sh"]
	for s in [1.0, -1.0]:
		var bone: String = str(sh[0]).replace("?", "L" if s > 0 else "R")
		var at: Vector3 = (sh[1] as Vector3) * Vector3(s, 1, 1)
		var up: Vector3 = ((sh[3] as Vector3) * Vector3(s, 1, 1)).normalized()
		var r: float = sh[2]
		for i in mini(pad, 2):
			var q := at - up * r * (0.35 + 0.35 * i)
			_put(bone, _dome(r * (1.05 + i * 0.14), r * 0.85), plate, q, _along(up))
			_put(bone, _torus(r * (1.05 + i * 0.14), r * 0.075), rim, q, _along(up))
		for i in pad:
			var sd := up.rotated(Vector3(1, 0, 0), (i - (pad - 1) * 0.5) * 0.6)
			_put(bone, _spike(r * 0.22, r * 1.25), steel, at + sd * r * 0.85, _along(sd))
	for bk in a["back"]:
		var r: float = bk[2]
		var at: Vector3 = bk[1]
		_put(bk[0], _dome(r, r * 0.55), plate, at - Vector3(0, r * 0.28, 0))
		_put(bk[0], _torus(r, r * 0.06), rim, at - Vector3(0, r * 0.28, 0))
		if pad >= 2:
			_put(bk[0], _spike(r * 0.2, r * 1.3), steel, at + Vector3(0, r * 0.55, -r * 0.1), _along(Vector3(0, 1, -0.3)))
			for s in [1.0, -1.0]:
				_put(bk[0], _spike(r * 0.14, r * 0.9), steel, at + Vector3(s * r * 0.75, r * 0.15, 0), _along(Vector3(s, 1, -0.2)))
		if o.has("crystal"):
			for s in [1.0, -1.0]:
				_crystal(bk[0], at + Vector3(s * r * 0.5, 0, -r * 0.5), Vector3(s * 0.5, 1, -0.6), r * 0.24, r * 2.2, str(o["crystal"]))
	var hd: Array = a["head"]
	var hr: float = hd[2]
	var top: Vector3 = hd[1]
	var crown := int(o.get("crown", 0))
	if crown > 0:
		var gold := _metal(Color.html("d8a02a") if crown == 3 else c.lightened(0.2), 0.25)
		_put(hd[0], _torus(hr, hr * 0.13), gold, top - Vector3(0, hr * 0.15, 0))
		var n := 5 + crown * 2
		for i in n:
			var an := i * TAU / n
			_put(hd[0], _spike(hr * 0.16, hr * (0.6 + 0.4 * crown * (1.0 if i % 2 == 0 else 0.6))), gold, top + Vector3(sin(an) * hr, hr * 0.32, cos(an) * hr), _along(Vector3(sin(an) * 0.3, 1, cos(an) * 0.3)))
	if o.has("crystal") and (a["back"] as Array).is_empty():
		for s in [1.0, -1.0]:
			var bone: String = str(sh[0]).replace("?", "L" if s > 0 else "R")
			for i in 3:
				_crystal(bone, (sh[1] as Vector3) * Vector3(s, 1, 1), Vector3(s * (0.4 + i * 0.35), 1, 0.5 - i * 0.5), float(sh[2]) * 0.25, float(sh[2]) * 2.6, str(o["crystal"]))
	if a.has("hand"):
		if str(o.get("r", "")) != "":
			_weapon("R", str(o["r"]), str(o["th"]))
		if str(o.get("l", "")) != "":
			_weapon("L", str(o["l"]), str(o["th"]))

func _crystal(bone: String, at: Vector3, dir: Vector3, r: float, h: float, hex: String) -> void:
	var cm := _spike(r, h)
	cm.bottom_radius = r
	cm.radial_segments = 5
	var key := "c" + hex
	if not _mats.has(key):
		var m := StandardMaterial3D.new()
		var c := Color.html(hex)
		m.albedo_color = Color(c.r, c.g, c.b)
		m.emission_enabled = true
		m.emission = c
		m.emission_energy_multiplier = 0.9
		m.roughness = 0.1
		_mats[key] = m
	_put(bone, cm, _mats[key], at + dir.normalized() * h * 0.4, _along(dir))

func _weapon(side: String, w: String, theme: String) -> void:
	var file := str(MOBS[mob][0])
	var at: Vector3 = ANCHOR[file].get("hand", Vector3.ZERO)
	if side == "R":
		at.x = -at.x
	var s := float(MOBS[mob][1]) / 1.9
	var node := Weapons.make(w, theme, s, "Mob_" + side)
	var bone := ("Fore" if _b.has("ForeL") else "Arm") + side
	if node == null or not _b.has(bone):
		return
	var a := BoneAttachment3D.new()
	a.bone_name = bone
	sk.add_child(a)
	var h := Node3D.new()
	a.add_child(h)
	h.position = at - sk.get_bone_global_rest(_b[bone]).origin
	if w.begins_with("Shield"):
		h.rotation = Vector3(0, 0.35 if side == "L" else -0.35, 0)
		h.position += Vector3(0, 0.12, 0.12) * s
	else:
		h.rotation = Vector3(1.15, 0, 0)
	h.add_child(node)

## Daun di mahkota dan bahu Nerius.
func _foliage() -> void:
	var m := Trees.mesh("oak", "bush_a")
	if m == null:
		return
	for q in [["Head", Vector3(0.9, 3.8, 0.05), 0.55], ["Head", Vector3(-0.9, 3.8, 0.05), 0.55], ["Head", Vector3(0.5, 4.1, 0.1), 0.6], ["Head", Vector3(-0.5, 4.1, 0.1), 0.6], ["Head", Vector3(0, 3.7, -0.2), 0.7],
			["Chest", Vector3(1.05, 3.0, -0.3), 0.5], ["Chest", Vector3(-1.05, 3.0, -0.3), 0.5], ["Chest", Vector3(0.4, 2.6, -0.5), 0.5], ["Chest", Vector3(-0.4, 2.6, -0.5), 0.5]]:
		_put(q[0], m, null, (q[1] as Vector3) - Vector3(0, 0.3, 0), Basis().scaled(Vector3.ONE * float(q[2])))

# ---------------------------------------------------------------------------
# Gerak
# ---------------------------------------------------------------------------

func _r(bone: String, e: Vector3) -> void:
	var i: int = _b.get(bone, -1)
	if i >= 0:
		sk.set_bone_pose_rotation(i, Quaternion.from_euler(e))

func _y(dy: float, dz := 0.0) -> void:
	var i: int = _b["Root"]
	var o := sk.get_bone_rest(i).origin
	sk.set_bone_pose_position(i, o + Vector3(0, dy, dz))

## Dipanggil monster.gd. w = seberapa jalan 0..1, wind = ayunan serang 0..1.
func animate(t: float, cyc: float, w: float, wind: float) -> void:
	match style:
		"quad":
			for q in [["FL", 0.0], ["BR", 0.35], ["FR", PI], ["BL", PI + 0.35]]:
				var s := sin(cyc * 0.8 + float(q[1]))
				_r("Leg" + q[0], Vector3(s * 0.62 * w, 0, 0))
				_r("Shin" + q[0], Vector3(maxf(0.0, cos(cyc * 0.8 + float(q[1]))) * 0.9 * w, 0, 0))
			_y(absf(sin(cyc * 0.8)) * 0.06 * w - wind * 0.06, wind * 0.35)
			_r("Root", Vector3(sin(cyc * 1.6) * 0.03 * w, 0, 0))
			_r("Chest", Vector3(wind * 0.18, 0, 0))
			_r("Head", Vector3(sin(t * 1.2) * 0.05 + wind * 0.75 - sin(clampf(wind, 0, 1) * PI) * 0.4, sin(t * 0.6) * 0.18 * (1.0 - w), 0))
			_r("Tail", Vector3(sin(t * 1.7) * 0.12 + 0.35 * w, 0, sin(t * 2.3) * 0.35))
		"hop":
			var h := maxf(0.0, sin(cyc * 0.9)) * w
			_y(h * 0.55 + wind * 0.25 + sin(t * 2.2) * 0.012, wind * 0.45)
			_r("Root", Vector3(-h * 0.25 + (1.0 - h) * 0.06 * w - wind * 0.3, 0, 0))
			_r("Head", Vector3(sin(t * 2.2) * 0.03 - wind * 0.35, sin(t * 0.5) * 0.15 * (1.0 - w), 0))
			for s in ["L", "R"]:
				var g := 1.0 if s == "L" else -1.0
				_r("LegB" + s, Vector3((h + wind) * 1.1, 0, g * h * 0.3))
				_r("LegF" + s, Vector3(-h * 0.7 - wind * 0.9, 0, g * h * 0.25))
		"crawl":
			var sw := sin(cyc * 1.1)
			_y(-0.01 + wind * 0.05, wind * 0.3)
			_r("Root", Vector3(0, sw * 0.12 * w, 0))
			_r("Chest", Vector3(-wind * 0.22, -sw * 0.24 * w, 0))
			_r("Head", Vector3(sin(t * 1.1) * 0.05 + wind * 0.45, sw * 0.12 * w + sin(t * 0.7) * 0.25 * (1.0 - w), 0))
			for i in 3:
				_r("Tail%d" % (i + 1), Vector3(0, sin(cyc * 1.1 - 0.8 * (i + 1)) * 0.28 * w + sin(t * 1.4 - i * 0.7) * 0.14, 0))
			for q in [["FL", 1.0, 0.0], ["BR", -1.0, 0.0], ["FR", -1.0, PI], ["BL", 1.0, PI]]:
				var a := sin(cyc * 1.1 + float(q[2]))
				var up := maxf(0.0, cos(cyc * 1.1 + float(q[2])))
				_r("Leg" + q[0], Vector3(0, -a * 0.45 * w * float(q[1]), up * 0.4 * w * float(q[1])))
		"bug":
			_y(sin(t * 2.0) * 0.02 + absf(sin(cyc * 1.6)) * 0.03 * w, wind * 0.25)
			_r("Root", Vector3(-wind * 0.12, sin(cyc * 1.6) * 0.03 * w, 0))
			for i in 4:
				for s in ["L", "R"]:
					var g := 1.0 if s == "L" else -1.0
					var ph := cyc * 1.6 + i * PI * 0.5 + (0.0 if s == "L" else PI)
					var lash := wind * 0.7 if mob == "spider" and i == 0 else 0.0
					_r("Bug%d%s" % [i, s], Vector3(0, -sin(ph) * 0.30 * w * g - lash * g * 0.5, (maxf(0.0, cos(ph)) * 0.28 * w + sin(t * 1.5 + i) * 0.02 + lash) * g))
			if mob == "crab":
				# kepiting berjalan menyamping sambil mengangkat capit
				_r("Head", Vector3(sin(t * 1.3) * 0.08, sin(t * 0.8) * 0.12, 0))
				for s in ["L", "R"]:
					var g := 1.0 if s == "L" else -1.0
					_r("Arm" + s, Vector3(-0.15 - wind * 0.9 + sin(t * 1.6 + g) * 0.08, -wind * 0.25 * g, 0))
					_r("Claw" + s, Vector3(-0.20 + sin(t * 2.1 + g) * 0.10 + sin(wind * PI) * 0.7, sin(t * 1.4) * 0.12 * g - wind * 0.4 * g, 0))
			elif mob == "scorpion":
				for i in 4:
					_r("Tail%d" % (i + 1), Vector3(sin(t * 1.6 - i * 0.5) * 0.06 + (-0.28 * sin(wind * PI) + 0.42 * wind) * (1.0 if i > 0 else 0.6), sin(t * 1.1 - i * 0.6) * 0.08, 0))
				for s in ["L", "R"]:
					var g := 1.0 if s == "L" else -1.0
					_r("Arm" + s, Vector3(-wind * 0.25 + sin(t * 1.3 + g) * 0.05, -wind * 0.35 * g, 0))
					_r("Claw" + s, Vector3(sin(t * 2.0 + g) * 0.05, sin(t * 1.7) * 0.10 * g - wind * 0.35 * g, 0))
			else:
				_r("Tail1", Vector3(sin(t * 1.8) * 0.06 - 0.08 * w + wind * 0.25, sin(cyc * 1.6) * 0.06 * w, 0))
				_r("Head", Vector3(-wind * 0.4 + sin(t * 1.4) * 0.05, 0, 0))
		"drift":
			# ubur-ubur: payung berdenyut, tentakel tertinggal di belakang
			var pulse := sin(t * 2.4)
			_y(lift + sin(t * 1.2) * 0.18 + maxf(0.0, pulse) * 0.10 + wind * 0.25, wind * 0.4)
			_r("Root", Vector3(0.30 * w + wind * 0.45, sin(t * 0.7) * 0.2, sin(t * 1.0) * 0.07))
			sk.set_bone_pose_scale(_b["Root"], Vector3(1.0 - pulse * 0.07, 1.0 + pulse * 0.06, 1.0 - pulse * 0.07))
			for i in 3:
				_r("Tail%d" % (i + 1), Vector3(0.22 * w + sin(t * 2.0 - i * 0.8) * 0.14 - wind * 0.5, 0, sin(t * 1.5 - i * 0.9) * 0.16))
		"serpent":
			var sl := sin(cyc * 1.2)
			_y(sin(t * 1.6) * 0.02, wind * 0.25)
			_r("Root", Vector3(0, sl * 0.10 * w, 0))
			_r("Chest", Vector3(0.18 * w + sin(t * 1.3) * 0.05 - sin(wind * PI) * 0.35 + wind * 0.35, -sl * 0.18 * w, sin(t * 0.9) * 0.10))
			_r("Neck", Vector3(-0.10 * w + sin(t * 1.3 - 0.7) * 0.08 + wind * 0.55, sin(t * 0.8) * 0.12, sin(t * 0.9 - 0.8) * 0.12))
			_r("Head", Vector3(-0.08 * w - sin(t * 1.3 - 1.2) * 0.10 - wind * 0.55, sin(t * 0.7) * 0.15 * (1.0 - w), 0))
			for i in 6:
				_r("Tail%d" % (i + 1), Vector3(0, sin(cyc * 1.2 - i * 0.9) * 0.34 * w + sin(t * 1.1 - i * 0.7) * 0.07, 0))
		"kraken":
			_y(sin(t * 1.3) * 0.06 + absf(sin(cyc * 0.6)) * 0.10 * w + wind * 0.15, wind * 0.2)
			_r("Root", Vector3(0.05 * w, sin(cyc * 0.6) * 0.08 * w, 0))
			_r("Chest", Vector3(sin(t * 1.3) * 0.03 + wind * 0.28 - sin(wind * PI) * 0.35, sin(t * 0.6) * 0.10 + wind * 0.3, 0))
			_r("Head", Vector3(sin(t * 1.1) * 0.04 - wind * 0.1, sin(t * 0.5) * 0.16, 0))
			for s in ["L", "R"]:
				var g := 1.0 if s == "L" else -1.0
				var hit := wind if s == "R" else wind * 0.6
				_r("Arm" + s, Vector3(sin(t * 1.2 + g) * 0.08 - hit * 2.2, 0, g * (0.10 + sin(t * 1.4) * 0.05 + hit * 0.25)))
				_r("Fore" + s, Vector3(-0.30 - hit * 0.7, 0, 0))
			for i in 8:
				var a := i * PI / 4.0 + PI / 8.0
				var axis := Vector3(cos(a), 0, -sin(a))
				var wave := sin(t * 1.6 + i * 1.1) * 0.12 + sin(cyc * 0.6 + i * PI) * 0.28 * w
				var lash := maxf(0.0, cos(a)) * wind * 0.9
				sk.set_bone_pose_rotation(_b["Ten%da" % i], Quaternion(axis, -maxf(wave, -0.05) - lash) * Quaternion(Vector3.UP, sin(t * 1.1 + i * 2.0) * 0.14))
				sk.set_bone_pose_rotation(_b["Ten%db" % i], Quaternion(axis, sin(t * 1.9 + i * 1.7) * 0.16 - lash * 0.7) * Quaternion(Vector3.UP, sin(t * 1.4 + i) * 0.22))
		"plant":
			_y(sin(t * 1.4) * 0.03 + absf(sin(cyc)) * 0.06 * w)
			_r("Root", Vector3(wind * 0.2, 0, sin(cyc) * 0.08 * w))
			_r("Chest", Vector3(sin(t * 1.1) * 0.06 + wind * 0.30, 0, sin(t * 0.9) * 0.07))
			_r("Lid", Vector3(-0.12 + sin(t * 1.7) * 0.10 - wind * 0.9, 0, 0))
			for s in ["L", "R"]:
				var g := 1.0 if s == "L" else -1.0
				_r("Arm" + s, Vector3(-wind * 1.0 + sin(t * 1.5 + g) * 0.12, -g * wind * 0.8, g * (sin(t * 1.2 + g) * 0.12 + wind * 0.4)))
				_r("Fore" + s, Vector3(-wind * 0.9 + sin(t * 1.9 + g) * 0.20, -g * wind * 0.5, g * sin(t * 1.6) * 0.18))
			for i in 5:
				_r("Bug%d" % i, Vector3(sin(cyc + i * 1.3) * 0.25 * w, sin(cyc * 0.7 + i) * 0.2 * w, 0))
		"book":
			# naskah terbang: lembar daun mengepak seperti sayap
			var fl := sin(t * (7.5 if w > 0.3 else 4.2))
			_y(lift + sin(t * 1.8) * 0.12 - fl * 0.05 + wind * 0.2, wind * 0.6)
			_r("Root", Vector3(0.25 * w + wind * 0.3 - sin(wind * PI) * 0.5, sin(t * 0.8) * 0.12, sin(t * 1.3) * 0.06))
			_r("Head", Vector3(sin(t * 1.5) * 0.05, sin(t * 0.9) * 0.18, 0))
			_r("Tail1", Vector3(0.30 * w + sin(t * 2.1) * 0.16, 0, sin(t * 1.6) * 0.18))
			_r("Tail2", Vector3(0.35 * w + sin(t * 2.1 - 0.8) * 0.26, 0, sin(t * 1.6 - 0.8) * 0.28))
			for s in ["L", "R"]:
				var g := 1.0 if s == "L" else -1.0
				_r("Arm" + s, Vector3(0, g * (0.15 - fl * 0.28 - wind * 1.0), g * (0.10 + fl * 0.30)))
		"ghost":
			_y(lift + sin(t * 1.8) * 0.12 + wind * 0.2, wind * 0.5)
			_r("Root", Vector3(0.28 * w + wind * 0.35, sin(t * 0.8) * 0.1, sin(t * 1.3) * 0.05))
			_r("Head", Vector3(-0.18 * w + sin(t * 1.5) * 0.06, sin(t * 0.9) * 0.15, sin(t * 1.1) * 0.08))
			_r("Tail1", Vector3(0.30 * w + sin(t * 2.1) * 0.16, 0, sin(t * 1.6) * 0.18))
			_r("Tail2", Vector3(0.35 * w + sin(t * 2.1 - 0.8) * 0.26, 0, sin(t * 1.6 - 0.8) * 0.28))
			for s in ["L", "R"]:
				var g := 1.0 if s == "L" else -1.0
				_r("Arm" + s, Vector3(-wind * 1.9 + sin(t * 1.7 + g) * 0.14, 0, g * (0.12 + sin(t * 1.4) * 0.12)))
		_:
			_biped(t, cyc, w, wind)

func _biped(t: float, cyc: float, w: float, wind: float) -> void:
	var heavy := mob in ["golem", "nerius", "magma", "dwarapala", "pasir", "buto", "kala"]
	var c := cyc * (0.55 if heavy else 0.75)
	var amp := (0.42 if heavy else 0.62) * w
	_y(absf(sin(c)) * 0.05 * w - 0.02 * w + sin(t * 1.5) * 0.008 - wind * 0.05, wind * 0.15)
	_r("Root", Vector3(0.05 * w + wind * 0.10, sin(c) * 0.06 * w, sin(c) * 0.03 * w))
	_r("Chest", Vector3(0.10 * w + sin(t * 1.5) * 0.02 + wind * 0.22 - sin(wind * PI) * 0.25, -sin(c) * 0.12 * w + wind * 0.35, 0))
	_r("Head", Vector3(-0.10 * w + sin(t * 1.1) * 0.04 - wind * 0.1, sin(t * 0.6) * 0.18 * (1.0 - w), 0))
	for s in ["L", "R"]:
		var ph := 0.0 if s == "L" else PI
		var g := 1.0 if s == "L" else -1.0
		var a := sin(c + ph)
		_r("Leg" + s, Vector3(-a * amp, 0, 0))
		_r("Shin" + s, Vector3(maxf(0.0, cos(c + ph)) * 0.95 * w * (0.6 if heavy else 1.0), 0, 0))
		# serangan: lengan kanan (golem & treant: keduanya) terangkat lalu menghantam
		var hit := wind if s == "R" or heavy else wind * 0.35
		_r("Arm" + s, Vector3(a * amp * 0.8 - hit * 2.3, 0, g * (0.08 + sin(t * 1.5) * 0.02 + hit * 0.15)))
		_r("Fore" + s, Vector3(-0.25 - 0.35 * w - hit * 0.7, 0, 0))
	if _b.has("WingL"):
		var f := sin(t * (7.0 if w > 0.3 else 1.4)) * (0.45 if w > 0.3 else 0.12) + wind * 0.6
		_r("WingL", Vector3(0, -0.35 + f * 0.4, 0.15 + f))
		_r("WingR", Vector3(0, 0.35 - f * 0.4, -0.15 - f))
		_r("Tail1", Vector3(sin(t * 1.6) * 0.1, sin(t * 1.9) * 0.25, 0))
