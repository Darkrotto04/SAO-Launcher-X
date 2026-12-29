extends RefCounted
## Tokoh dunia 3D dengan model anime (vroid.gd): NPC kota, NPC dalam ruangan, dan boss.
## Tokoh bernama punya tampilan tetap di sini; warga lain diacak tetap dari namanya.

const Vroid = preload("res://scripts/vroid.gd")
const Chars = preload("res://scripts/chars.gd")

const HAIRS := ["1C1C22", "5D3A1A", "E8C66A", "C9CED6", "B3261E", "2F6FD6", "F48FB1", "2E7D32", "3B2A20", "7A4B2A"]
const EYES := ["2E7BE0", "2BB3A0", "8D5524", "C2185B", "7E57C2", "F9A825"]
const CLOTHS := ["22262E", "1E3A6B", "8E1B1B", "2E5E3A", "6B5A44", "5B2A86", "B8860B", "00838F"]
const SKINS := ["FFE3CF", "FFE3CF", "F1C27D", "FFE3CF", "E0A878"]

## Sebagian nama (dicari di label NPC) → tampilan
const NAMED := {
	"Garran": {"gender": "MALE", "hair": "5D3A1A", "eye": "8D5524", "outfit": "8E1B1B", "style": "SPIKY", "eyeStyle": "SHARP", "face": "OVAL"},
	"Maera": {"gender": "FEMALE", "hair": "E8C66A", "eye": "2BB3A0", "outfit": "E8E8EC", "style": "LONG", "expression": "SMILE"},
	"Nyx": {"gender": "FEMALE", "hair": "3A2A5A", "eye": "C2185B", "outfit": "22262E", "style": "PONYTAIL", "eyeStyle": "CAT"},
	"Zarek": {"gender": "MALE", "hair": "1C1C22", "eye": "C2185B", "outfit": "15151B", "style": "SPIKY", "eyeStyle": "SHARP", "expression": "ANGRY"},
	"Lyrien": {"gender": "FEMALE", "race": "ELF", "hair": "C9E8B0", "eye": "2BB3A0", "outfit": "2E5E3A", "style": "PONYTAIL"},
	"Selwyn": {"gender": "MALE", "race": "ELF", "hair": "C9CED6", "eye": "7E57C2", "outfit": "5B2A86", "style": "MEDIUM", "eyeStyle": "SLEEPY"},
	"Helmar": {"gender": "MALE", "hair": "C9CED6", "eye": "2E7BE0", "outfit": "1E3A6B", "style": "SHORT", "eyeStyle": "SHARP", "face": "ROUND"},
	"Guru Kelas": {"gender": "MALE", "hair": "3B2A20", "eye": "8D5524", "outfit": "1E3A6B", "style": "MEDIUM", "expression": "SMILE"},
	"Pemandu Dunia": {"gender": "FEMALE", "hair": "1C1C22", "eye": "8D5524", "outfit": "E8E8EC", "style": "LONG", "expression": "SMILE"},
	"Penjaga": {"gender": "MALE", "hair": "5D3A1A", "eye": "2E7BE0", "outfit": "22262E", "style": "SHORT", "eyeStyle": "SHARP"},
	"Kandang": {"gender": "FEMALE", "hair": "7A4B2A", "eye": "2E7D32", "outfit": "6B5A44", "style": "TWIN_TAILS", "expression": "GRIN"},
	"Pendeta": {"gender": "FEMALE", "hair": "C9CED6", "eye": "2E7BE0", "outfit": "E8E8EC", "style": "LONG", "expression": "SMILE"},
	"Pandai Besi": {"gender": "MALE", "race": "DWARF", "hair": "7A4B2A", "eye": "8D5524", "outfit": "6B5A44", "style": "SHORT", "skin": "F1C27D"},
}

const K_SWORD := ["Knight", ["1H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield"]]
const K_SHIELD := ["Knight", ["1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "2H_Sword"]]
const K_AXE := ["Barbarian", ["1H_Axe_Offhand", "Barbarian_Round_Shield", "1H_Axe", "Mug"]]
const K_KNIFE := ["Rogue", ["1H_Crossbow", "2H_Crossbow", "Throwable"]]
const K_STAFF := ["Mage", ["Spellbook", "Spellbook_open", "1H_Wand", "Mage_Hat"]]

## Boss Floor 1 (nama di areas.gd) → [senjata, tampilan]. Boss hewan tampil sebagai wujud manusianya.
const BOSS := {
	"Raja Babi Hutan": [K_AXE, {"race": "BEASTKIN", "hair": "5D3A1A", "eye": "F9A825", "outfit": "6B3A1E", "style": "SPIKY", "skin": "E0A878"}],
	"Slime Raksasa": [K_STAFF, {"gender": "FEMALE", "hair": "59B8FF", "eye": "2BB3A0", "outfit": "2F8FE0", "style": "TWIN_TAILS", "skin": "D6ECFF", "eyeStyle": "ROUND", "expression": "GRIN"}],
	"Serigala Padang": [K_KNIFE, {"race": "BEASTKIN", "hair": "9AA3AE", "eye": "F9A825", "outfit": "3D4650", "style": "SPIKY", "eyeStyle": "CAT"}],
	"Slime Kristal": [K_STAFF, {"gender": "FEMALE", "hair": "B8F0FF", "eye": "7E57C2", "outfit": "4FC3F7", "style": "LONG", "skin": "E2F4FF", "eyeStyle": "SLEEPY"}],
	"Ratu Lumpur": [K_STAFF, {"gender": "FEMALE", "hair": "6B4A2E", "eye": "8BC34A", "outfit": "5A4632", "style": "SHOULDER", "skin": "D9B48F", "eyeStyle": "SHARP"}],
	"Penjaga Tebing": [K_KNIFE, {"gender": "FEMALE", "hair": "E8C66A", "eye": "C2185B", "outfit": "2A2A33", "style": "PONYTAIL", "eyeStyle": "SHARP"}],
	"Mandor Kobold": [K_AXE, {"race": "BEASTKIN", "hair": "7A4B2A", "eye": "F9A825", "outfit": "6B5A44", "style": "SHORT", "skin": "C68642"}],
	"Serigala Tembaga": [K_KNIFE, {"race": "BEASTKIN", "gender": "FEMALE", "hair": "C8743A", "eye": "2BB3A0", "outfit": "7A3E1E", "style": "PONYTAIL", "eyeStyle": "CAT"}],
	"Penambang Gila": [K_AXE, {"race": "BEASTKIN", "hair": "8A8F98", "eye": "B3261E", "outfit": "3B3F46", "style": "SPIKY", "expression": "GRIN", "skin": "C68642"}],
	"Bronzefang, Raja Tambang": [K_AXE, {"race": "DEMON", "hair": "C77B30", "eye": "F9A825", "outfit": "7A4A1A", "style": "SPIKY", "skin": "C68642"}],
	"Treant Lumut": [K_STAFF, {"race": "ELF", "hair": "5E8C3A", "eye": "F9A825", "outfit": "3E5A2A", "style": "MEDIUM", "skin": "C9D8A8"}],
	"Serigala Hantu": [K_KNIFE, {"race": "BEASTKIN", "hair": "E6ECF5", "eye": "59B8FF", "outfit": "2B3A55", "style": "SPIKY", "skin": "E2ECFF", "eyeStyle": "CAT"}],
	"Golem Pilar": [K_SHIELD, {"hair": "9A948A", "eye": "2BB3A0", "outfit": "6E6A62", "style": "SHORT", "skin": "CFC8BC", "face": "ROUND"}],
	"Eldroot, Treant Purba": [K_STAFF, {"race": "DEMON", "hair": "3E6B2A", "eye": "8BC34A", "outfit": "2E4A22", "style": "LONG", "skin": "BFCF9E"}],
	"Alpha Serigala": [K_KNIFE, {"race": "BEASTKIN", "hair": "3A3F4A", "eye": "B3261E", "outfit": "22262E", "style": "SPIKY", "eyeStyle": "CAT"}],
	"Treant Berbisik": [K_STAFF, {"race": "ELF", "gender": "FEMALE", "hair": "8FBF5A", "eye": "7E57C2", "outfit": "4A6B35", "style": "LONG", "skin": "D8E4BE", "eyeStyle": "SLEEPY"}],
	"Babi Taring Besi": [K_AXE, {"race": "BEASTKIN", "hair": "4A4F58", "eye": "F9A825", "outfit": "4A4F58", "style": "SHORT", "skin": "E0A878"}],
	"Tawon Baja": [K_KNIFE, {"gender": "MALE", "hair": "D8B02A", "eye": "1C1C22", "outfit": "3A3A42", "style": "SPIKY", "eyeStyle": "SHARP"}],
	"Slime Madu": [K_STAFF, {"gender": "FEMALE", "hair": "FFC23D", "eye": "8D5524", "outfit": "E09A1A", "style": "SHOULDER", "skin": "FFE9C4", "expression": "SMILE"}],
	"Ratu Tawon": [K_SWORD, {"gender": "FEMALE", "hair": "E8C020", "eye": "C2185B", "outfit": "1C1C22", "style": "LONG", "eyeStyle": "SHARP"}],
	"Kapten Kobold": [K_SHIELD, {"race": "BEASTKIN", "hair": "5D3A1A", "eye": "2E7BE0", "outfit": "1E3A6B", "style": "MEDIUM", "skin": "C68642"}],
	"Pawang Serigala": [K_KNIFE, {"race": "BEASTKIN", "gender": "FEMALE", "hair": "7A4B2A", "eye": "2E7D32", "outfit": "5A3A22", "style": "TWIN_TAILS", "eyeStyle": "CAT"}],
	"Dukun Kobold": [K_STAFF, {"race": "BEASTKIN", "gender": "FEMALE", "hair": "6A3E9E", "eye": "8BC34A", "outfit": "4A2A6B", "style": "SHOULDER", "skin": "C68642"}],
	"Kobold Overlord": [K_SWORD, {"race": "DEMON", "hair": "8E1B1B", "eye": "FFB300", "outfit": "2A0E12", "style": "SPIKY", "skin": "D09A70"}],
}

static func look_for(name: String, over := {}) -> Dictionary:
	var lk := {}
	for k in NAMED:
		if name.contains(k):
			lk = (NAMED[k] as Dictionary).duplicate()
			break
	if lk.is_empty():
		var r := RandomNumberGenerator.new()
		r.seed = hash(name)
		var female := r.randf() < 0.5
		var styles: Array = ["SHOULDER", "LONG", "PONYTAIL", "TWIN_TAILS", "MEDIUM"] if female else ["SHORT", "MEDIUM", "SPIKY", "SHORT", "MEDIUM"]
		lk = {"gender": "FEMALE" if female else "MALE", "style": styles[r.randi() % styles.size()], "hair": HAIRS[r.randi() % HAIRS.size()],
			"eye": EYES[r.randi() % EYES.size()], "outfit": CLOTHS[r.randi() % CLOTHS.size()], "skin": SKINS[r.randi() % SKINS.size()],
			"eyeStyle": ["ROUND", "SHARP", "SLEEPY", "ROUND"][r.randi() % 4], "face": ["ROUND", "OVAL", "SLIM"][r.randi() % 3],
			"expression": ["SMILE", "NEUTRAL", "SMILE", "GRIN"][r.randi() % 4], "tall": r.randf_range(0.95, 1.03)}
	for k in over:
		lk[k] = over[k]
	return lk

## Tokoh damai: sama dengan Chars.load_model, tetapi memakai model anime bila tersedia.
static func load_person(name: String, model: String, hide: Array, height: float, over := {}) -> Dictionary:
	if not Vroid.available():
		return Chars.load_model("res://assets/chars/%s.glb" % model, hide, height)
	var d: Dictionary = Vroid.build({"model": model, "hide": hide}, "MAGE" if model == "Mage" else "CITIZEN", look_for(name, over), height)
	if d["root"]:
		Vroid.of(d["root"]).set("npc", true)
		Vroid.of(d["root"]).call("show_cape", false)
	return d

static func has_boss(name: String) -> bool:
	return Vroid.available() and BOSS.has(name)

static func load_boss(name: String, height: float) -> Dictionary:
	var e: Array = BOSS[name]
	var lk: Dictionary = (e[1] as Dictionary).duplicate()
	lk["height"] = height
	if not lk.has("expression"):
		lk["expression"] = "ANGRY"
	if not lk.has("eyeStyle"):
		lk["eyeStyle"] = "SHARP"
	var d: Dictionary = Vroid.build({"model": e[0][0], "hide": e[0][1]}, "MAGE" if e[0][0] == "Mage" else "BOSS", lk, height)
	if d["root"]:
		Vroid.of(d["root"]).set("npc", true)
		# boss berzirah penuh tanpa helm (wajah tetap terlihat); penyihir tetap berjubah
		if e[0][0] != "Mage":
			var r: String = ["LEGENDARY", "MYTH", "EPIC"][absi(name.hash()) % 3]
			Vroid.of(d["root"]).call("set_gear", {"ARMOR": r, "BOOTS": r}, [], "FIGHTER")
	return d
