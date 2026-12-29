extends RefCounted
## Tokoh dunia 3D dengan model anime (vroid.gd): NPC kota dan NPC dalam ruangan (boss: boss_rig.gd).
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
