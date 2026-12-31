extends Node3D
## Ruang dalam bangunan kota (rumah kecil, rumah 2 lantai, Inn, Bar, toko, pandai besi, kuil, balai kota).
## Dipakai main.gd sebagai pengganti "world" selama pemain di dalam: menyediakan API yang sama
## (height_at, walkable, push_out, ...). Tampilan cutaway: dinding depan (sisi kamera) rendah.
## Perabot: KayKit Furniture Bits + Dungeon Remastered (CC0), diskalakan ke proporsi chibi.

const Village = preload("res://scripts/village.gd")
const Chars = preload("res://scripts/chars.gd")
const People = preload("res://scripts/people.gd")
const Vroid = preload("res://scripts/vroid.gd")
const Surf = preload("res://scripts/surf.gd")
const I := "res://assets/interior/"
const FS := 0.7          # skala perabot KayKit ke dunia chibi

const SIZES := {
	"home": Vector2(12, 9), "house2": Vector2(14, 13.4), "inn": Vector2(26, 18), "bar": Vector2(18, 12),
	"inn_upper": Vector2(26, 11), "inn_room": Vector2(8, 7), "bar_small": Vector2(12, 9), "villa": Vector2(20, 14),
	"shop": Vector2(12, 9), "smith": Vector2(14, 10), "church": Vector2(16, 20), "hall": Vector2(18, 14), "palace": Vector2(26, 24), "arena": Vector2(46, 38),
}
## Petugas di dalam bangunan → id NPC di launcher
const NIDS := {"shop": "ROLE:ALCHEMIST", "smith": "ROLE:SMITH", "church": "elder"}
const PALACE_CITIES := ["URBUS", "ARCHOS", "TIDEWATER", "DAHA", "TAMBORA", "SARANJANA"]
const TITLES := {
	"home": "Rumah Warga", "house2": "Rumah Besar", "inn": "Penginapan", "bar": "Bar & Kedai",
	"shop": "Toko", "smith": "Pandai Besi", "church": "Katedral", "hall": "Kediaman Pemimpin", "palace": "Istana",
	"inn_upper": "Penginapan · Lantai 2", "inn_room": "Kamar Penginapan", "bar_small": "Bar Kecil", "villa": "Villa", "arena": "Colosseum",
}

var floor_base := 0          # nomor kamar pertama di lantai ini (inn: 1, inn_upper: 11)
var room_no := 0

var kind := "home"
var city := "TOWN"
var W := 12.0
var H := 9.0
var hub := Vector3.ZERO
var gates: Array = []
var town = null
var is_interior := true
var minimap_tex: ImageTexture = null
var area := {}
var pond := {}
var dungeon_walls: Array = []
var solid_circles: Array = []
var interacts: Array = []
var quality := 1
var env: Environment
var upper := Rect2()          # lantai atas (tinggi UPPER_Y)
var stairs := Rect2()         # tangga (tinggi naik ke arah utara)
const UPPER_Y := 3.0
var spawn := Vector3.ZERO
var npcs: Array = []
var marks := {}               # id NPC -> Label3D tanda quest
var rng := RandomNumberGenerator.new()
var _scene_cache := {}
var _mats := {}

func build(k: String, city_id: String, seed_v: int, q: int, room := 0) -> void:
	room_no = room
	kind = k if SIZES.has(k) else "home"
	city = city_id
	quality = q
	Surf.detail = q >= 1
	rng.seed = seed_v
	var sz: Vector2 = SIZES[kind]
	W = sz.x
	H = sz.y
	area = {"name": TITLES[kind], "biome": "interior"}
	spawn = Vector3(0, 0, H * 0.5 - 1.6)
	if kind == "house2":
		upper = Rect2(-W * 0.5, -H * 0.5, W, 4.4)
		stairs = Rect2(W * 0.5 - 2.6, -H * 0.5 + 4.4, 2.2, 7.0)     # 10 anak tangga + bordes 1 m + 10 anak tangga (30 : 15)
	_environment()
	_room()
	match kind:
		"inn": _furnish_inn()
		"inn_upper": _furnish_inn_upper()
		"inn_room": _furnish_inn_room()
		"bar_small": _furnish_bar_small()
		"villa": _furnish_villa()
		"bar": _furnish_bar()
		"shop": _furnish_shop()
		"smith": _furnish_smith()
		"church": _furnish_church()
		"hall": _furnish_hall()
		"palace": _furnish_palace()
		"arena": _furnish_arena()
		"house2": _furnish_house2()
		_: _furnish_home()
	var exit_label := "Keluar"
	if kind == "inn_upper":
		exit_label = "Turun ke Lantai 1"
	elif kind == "inn_room":
		exit_label = "Keluar Kamar"
	elif kind == "villa":
		exit_label = "Keluar Villa"
	elif kind == "arena":
		exit_label = "Tinggalkan Arena"
	interacts.append({"pos": Vector3(0, 0, H * 0.5 - 0.5), "label": exit_label, "action": "exit"})
	_minimap()

# ---------------------------------------------------------------------------
# API dunia
# ---------------------------------------------------------------------------

func height_at(x: float, z: float) -> float:
	var p := Vector2(x, z)
	if stairs.size.x > 0.0 and stairs.has_point(p):
		var up := stairs.end.y - z
		return UPPER_Y * 0.5 * (clampf(up / 3.0, 0.0, 1.0) + clampf((up - 4.0) / 3.0, 0.0, 1.0))
	if upper.size.x > 0.0 and upper.has_point(p):
		return UPPER_Y
	return 0.0

func walkable(x: float, z: float) -> bool:
	if absf(x) > W * 0.5 - 0.5 or z < -H * 0.5 + 0.5 or z > H * 0.5 - 0.3:
		return false
	var p := Vector2(x, z)
	for r in dungeon_walls:
		if (r as Rect2).has_point(p):
			return false
	return true

func in_water(_x: float, _z: float) -> bool:
	return false

func add_solid(c: Array) -> void:
	solid_circles.append(c)

func blocked_by_solid(p: Vector2, radius: float) -> bool:
	for c in solid_circles:
		if p.distance_to(c[0]) < float(c[1]) + radius:
			return true
	return false

func push_out(p: Vector2, radius: float, _feet := 0.0) -> Vector2:
	var out := p
	for c in solid_circles:
		var cp: Vector2 = c[0]
		var d := out.distance_to(cp)
		var minr: float = float(c[1]) + radius
		if d < minr and d > 0.001:
			out = cp + (out - cp) / d * minr
	return out

var bodies: Array = []

func push_dynamic(p: Vector2, radius: float, _me: Node = null) -> Vector2:
	var out := p
	for n in npcs:
		var np: Node3D = n
		var vp := Vector2(np.position.x, np.position.z)
		var d := out.distance_to(vp)
		if d < radius + 0.45 and d > 0.001:
			out = vp + (out - vp) / d * (radius + 0.45)
	return out

func update_grass(_p: Vector3) -> void:
	pass

func spin_gates(_d: float) -> void:
	pass

# ---------------------------------------------------------------------------
# Ruangan
# ---------------------------------------------------------------------------

func _mat(c: Color, rough := 0.85, emit := 0.0) -> StandardMaterial3D:
	var key := "%s%s%s" % [c, rough, emit]
	if _mats.has(key):
		return _mats[key]
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	if c.a < 0.999:
		m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	if emit > 0.0:
		m.emission_enabled = true
		m.emission = Color(c.r, c.g, c.b)
		m.emission_energy_multiplier = emit
	_mats[key] = m
	return m

func box(pos: Vector3, size: Vector3, c: Color, emit := 0.0, rot := 0.0) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = size
	var sk := Surf.guess("box", c) if emit <= 0.0 else ""
	if sk == "wood" and (size.y > maxf(size.x, size.z) or size.z > size.x * 1.5):
		sk = "woodv"
	bm.material = Surf.mat(sk, c) if sk != "" else _mat(c, 0.85, emit)
	mi.mesh = bm
	mi.position = pos + Vector3(0, size.y * 0.5, 0)
	mi.rotation.y = rot
	add_child(mi)
	return mi

func block(r: Rect2) -> void:
	dungeon_walls.append(r)

func _palette() -> Dictionary:
	match city:
		"FORTRESS": return {"wall": Color(0.5, 0.48, 0.47), "trim": Color(0.28, 0.22, 0.18), "floor": Color(0.4, 0.3, 0.22)}
		"SYLVARIA": return {"wall": Color(0.82, 0.86, 0.72), "trim": Color(0.4, 0.3, 0.18), "floor": Color(0.55, 0.42, 0.28)}
		"URBUS": return {"wall": Color(0.88, 0.70, 0.50), "trim": Color(0.45, 0.28, 0.17), "floor": Color(0.74, 0.54, 0.36)}
		"SARANJANA": return {"wall": Color(0.95, 0.92, 0.84), "trim": Color(0.72, 0.56, 0.24), "floor": Color(0.70, 0.62, 0.50)}
		"DAHA": return {"wall": Color(0.72, 0.56, 0.42), "trim": Color(0.16, 0.34, 0.36), "floor": Color(0.50, 0.35, 0.24)}
		"TAMBORA": return {"wall": Color(0.62, 0.44, 0.30), "trim": Color(0.36, 0.20, 0.12), "floor": Color(0.46, 0.32, 0.22)}
		"TIDEWATER": return {"wall": Color(0.95, 0.90, 0.84), "trim": Color(0.22, 0.36, 0.46), "floor": Color(0.62, 0.50, 0.40)}
		"ARCHOS": return {"wall": Color(0.92, 0.91, 0.90), "trim": Color(0.30, 0.34, 0.50), "floor": Color(0.60, 0.52, 0.46)}
		"PORT": return {"wall": Color(0.95, 0.92, 0.85), "trim": Color(0.3, 0.42, 0.55), "floor": Color(0.62, 0.48, 0.32)}
	if Village.has(city):
		return {"wall": Color(0.74, 0.60, 0.40), "trim": Color(0.38, 0.25, 0.15), "floor": Color(0.52, 0.38, 0.25)}
	return {"wall": Color(0.93, 0.88, 0.78), "trim": Color(0.42, 0.28, 0.18), "floor": Color(0.6, 0.44, 0.28)}

func _environment() -> void:
	env = Environment.new()
	env.background_mode = Environment.BG_COLOR
	env.background_color = Color(0.05, 0.04, 0.04)
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color = Color(0.85, 0.75, 0.62)
	env.ambient_light_energy = 0.55
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.tonemap_exposure = 0.72
	env.tonemap_white = 2.0
	env.glow_enabled = quality >= 1
	env.glow_intensity = 0.6
	var sun := DirectionalLight3D.new()
	sun.light_color = Color(1.0, 0.92, 0.8)
	sun.light_energy = 0.55
	sun.rotation_degrees = Vector3(-60, -30, 0)
	sun.shadow_enabled = quality >= 1
	add_child(sun)
	for k in 3:
		var l := OmniLight3D.new()
		l.light_color = Color(1.0, 0.78, 0.5)
		l.light_energy = 1.6
		l.omni_range = maxf(W, H) * 0.55
		l.shadow_enabled = quality >= 2 and k == 0
		l.position = Vector3(-W * 0.3 + k * W * 0.3, 3.4, -H * 0.1 + (k % 2) * H * 0.2)
		add_child(l)

func _room() -> void:
	var pal := _palette()
	var wall: Color = pal["wall"]
	var trim: Color = pal["trim"]
	var floor_c: Color = pal["floor"]
	var hgt := 5.5 if upper.size.x <= 0.0 else 7.8
	if kind in ["church", "palace"]:
		hgt = 9.0
	# lantai papan / batu
	if kind in ["church", "palace", "smith", "arena"] or city == "FORTRESS":
		var fl := box(Vector3(0, -0.2, 0), Vector3(W + 0.8, 0.2, H + 0.8), Color(0.55, 0.53, 0.5))
		(fl.mesh as BoxMesh).material = Surf.mat("ashlar" if kind in ["church", "palace"] else "flag", Color(0.62, 0.6, 0.57))
	else:
		var fw := box(Vector3(0, -0.2, 0), Vector3(W + 0.8, 0.2, H + 0.8), floor_c)
		(fw.mesh as BoxMesh).material = Surf.mat("woodv", floor_c.darkened(0.12))
	# dinding belakang & samping (tinggi), depan rendah (cutaway) dengan celah pintu
	box(Vector3(0, 0, -H * 0.5 - 0.2), Vector3(W + 0.8, hgt, 0.4), wall)
	box(Vector3(-W * 0.5 - 0.2, 0, 0), Vector3(0.4, hgt, H), wall)
	box(Vector3(W * 0.5 + 0.2, 0, 0), Vector3(0.4, hgt, H), wall)
	var side_w := (W - 2.4) * 0.5
	box(Vector3(-W * 0.5 + side_w * 0.5, 0, H * 0.5 + 0.2), Vector3(side_w, 0.9, 0.4), wall.darkened(0.1))
	box(Vector3(W * 0.5 - side_w * 0.5, 0, H * 0.5 + 0.2), Vector3(side_w, 0.9, 0.4), wall.darkened(0.1))
	box(Vector3(0, 0, H * 0.5 + 0.35), Vector3(2.4, 0.05, 0.5), Color(0.5, 0.3, 0.2))   # keset pintu
	# lambris kayu, tiang & balok
	box(Vector3(0, 0, -H * 0.5 + 0.02), Vector3(W, 1.1, 0.06), trim.lightened(0.15))
	for side in [-1.0, 1.0]:
		box(Vector3(side * (W * 0.5 - 0.02), 0, 0), Vector3(0.06, 1.1, H), trim.lightened(0.15))
	var posts := int(W / 3.0)
	for i in posts + 1:
		box(Vector3(-W * 0.5 + i * W / posts, 0, -H * 0.5 + 0.05), Vector3(0.3, hgt, 0.3), trim)
	for i in int(H / 3.0) + 1:
		for side in [-1.0, 1.0]:
			box(Vector3(side * (W * 0.5 - 0.05), 0, -H * 0.5 + i * 3.0), Vector3(0.3, hgt, 0.3), trim)
	box(Vector3(0, hgt - 0.35, -H * 0.5 + 0.1), Vector3(W, 0.35, 0.4), trim)
	# jendela bercahaya di dinding belakang & samping
	for i in int(W / 4.0):
		var wx := -W * 0.5 + 2.0 + i * 4.0
		box(Vector3(wx, 2.0, -H * 0.5 + 0.03), Vector3(1.3, 1.6, 0.05), Color(0.75, 0.9, 1.0), 1.3)
		box(Vector3(wx, 1.9, -H * 0.5 + 0.06), Vector3(1.6, 0.12, 0.12), trim)
		box(Vector3(wx, 2.75, -H * 0.5 + 0.06), Vector3(0.1, 0.1, 0.12), trim)
	for i in int(H / 4.0):
		for side in [-1.0, 1.0]:
			box(Vector3(side * (W * 0.5 - 0.03), 2.0, -H * 0.5 + 2.5 + i * 4.0), Vector3(0.05, 1.6, 1.3), Color(0.75, 0.9, 1.0), 1.3)
	block(Rect2(-W * 0.5 - 1, -H * 0.5 - 1, W + 2, 1.5))
	block(Rect2(-W * 0.5 - 1, -H * 0.5, 1.5, H + 1))
	block(Rect2(W * 0.5 - 0.5, -H * 0.5, 1.5, H + 1))
	block(Rect2(-W * 0.5, H * 0.5 - 0.2, side_w, 1.0))
	block(Rect2(W * 0.5 - side_w, H * 0.5 - 0.2, side_w, 1.0))
	if upper.size.x > 0.0:
		_upper_floor(trim, floor_c)

## Lantai 2 (balkon dalam) + tangga + pagar; sisi depan balkon terbuka hanya di tangga.
func _upper_floor(trim: Color, floor_c: Color) -> void:
	var r := upper
	box(Vector3(r.get_center().x, UPPER_Y - 0.3, r.get_center().y), Vector3(r.size.x, 0.3, r.size.y), floor_c.darkened(0.08))
	for i in int(r.size.x / 3.0) + 1:
		box(Vector3(r.position.x + i * 3.0, 0, r.end.y - 0.15), Vector3(0.3, UPPER_Y, 0.3), trim)
	# dinding di bawah balkon (tidak bisa masuk ke kolong)
	box(Vector3(r.get_center().x - 1.3, 0, r.end.y - 0.3), Vector3(r.size.x - 2.6, UPPER_Y - 0.3, 0.2), trim.lightened(0.25))
	block(Rect2(r.position.x, r.end.y - 0.6, r.size.x - (stairs.size.x + 0.4), 0.7))
	# pagar balkon
	var rail_end := stairs.position.x - 0.2
	box(Vector3((r.position.x + rail_end) * 0.5, UPPER_Y, r.end.y - 0.1), Vector3(rail_end - r.position.x, 0.12, 0.12), trim)
	box(Vector3((r.position.x + rail_end) * 0.5, UPPER_Y + 0.9, r.end.y - 0.1), Vector3(rail_end - r.position.x, 0.12, 0.12), trim)
	for i in int((rail_end - r.position.x) / 0.8):
		box(Vector3(r.position.x + 0.4 + i * 0.8, UPPER_Y, r.end.y - 0.1), Vector3(0.08, 0.9, 0.08), trim)
	# tangga kayu
	var cx := stairs.get_center().x
	for i in 20:
		var z := stairs.end.y - 0.15 - i * 0.3 - (1.0 if i >= 10 else 0.0)
		box(Vector3(cx, 0, z), Vector3(stairs.size.x, UPPER_Y * (i + 1) / 20.0, 0.31), floor_c.lightened(0.05 if i % 2 == 0 else 0.0))
	box(Vector3(cx, 0, stairs.end.y - 3.5), Vector3(stairs.size.x, UPPER_Y * 0.5, 1.02), floor_c.lightened(0.08))
	for k in [[0.0, 3.0, 0.0, 1.5], [3.0, 4.0, 1.5, 1.5], [4.0, 7.0, 1.5, 3.0]]:
		# pegangan miring mengikuti anak tangga
		var ln: float = k[1] - k[0]
		var rise: float = k[3] - k[2]
		var rz: float = stairs.end.y - (k[0] + k[1]) * 0.5
		for q in int(ceil(ln / 0.6)) + 1:
			var u := clampf(q * 0.6 / ln, 0.0, 1.0)
			box(Vector3(stairs.position.x - 0.1, k[2] + rise * u, stairs.end.y - k[0] - ln * u), Vector3(0.08, 0.95, 0.08), trim)
		var rail := MeshInstance3D.new()
		var rm := BoxMesh.new()
		rm.size = Vector3(0.12, 0.12, sqrt(ln * ln + rise * rise) + 0.06)
		rail.mesh = rm
		var mt := StandardMaterial3D.new()
		mt.albedo_color = trim
		rail.material_override = mt
		rail.position = Vector3(stairs.position.x - 0.1, (k[2] + k[3]) * 0.5 + 0.98, rz)
		rail.rotation.x = atan2(rise, ln)
		add_child(rail)
	block(Rect2(stairs.position.x - 0.4, stairs.position.y, 0.3, stairs.size.y))

# ---------------------------------------------------------------------------
# Perabot
# ---------------------------------------------------------------------------

func _scene(path: String) -> PackedScene:
	if not _scene_cache.has(path):
		_scene_cache[path] = load(path) if ResourceLoader.exists(path) else null
	return _scene_cache[path]

## Taruh model KayKit (nama tanpa ekstensi). solid = jari-jari tabrakan (m).
func put(model_name: String, x: float, z: float, rot := 0.0, s := 1.0, solid := 0.0, y := -1.0) -> Node3D:
	var path := I + model_name + ".gltf"
	if not ResourceLoader.exists(path):
		path = I + model_name + ".glb"
	var ps := _scene(path)
	if ps == null:
		return null
	var n: Node3D = ps.instantiate()
	n.position = Vector3(x, height_at(x, z) if y < 0.0 else y, z)
	n.rotation.y = rot
	n.scale = Vector3.ONE * FS * s
	add_child(n)
	if solid > 0.0:
		add_solid([Vector2(x, z), solid])
	return n

## Tokoh launcher (nama, jabatan, tampilan) dengan id nid di kota ini; kosong bila tidak ada.
func _who(nid: String) -> Dictionary:
	var all = Bridge.session.get("npcs", {})
	for e in (all.get(city, []) if all is Dictionary else []):
		if str(e.get("id", "")) == nid:
			return e
	return {}

func npc(model: String, x: float, z: float, rot: float, label: String, action: String, tint := Color(1, 1, 1), lift := 0.0, nid := "") -> void:
	var over := {}
	var title := ""
	if nid == "":
		nid = str(NIDS.get(kind, ""))
	var who := _who(nid) if nid.begins_with("mayor_") or kind == "hall" or (nid == "elder" and kind == "palace") else {}
	if not who.is_empty():
		label = str(who.get("name", label))
		title = str(who.get("title", ""))
		var lk = who.get("look", {})
		if lk is Dictionary:
			over = (lk as Dictionary).duplicate()
	var d: Dictionary = People.load_person(label, model, ["1H_Sword", "2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield",
		"2H_Staff", "1H_Wand", "Spellbook", "Spellbook_open", "1H_Crossbow", "2H_Crossbow", "Knife", "Knife_Offhand", "Throwable",
		"1H_Axe", "2H_Axe", "1H_Axe_Offhand", "Barbarian_Round_Shield", "Knight_Helmet", "Mage_Hat", "Knight_Cape", "Mage_Cape", "Rogue_Cape", "Barbarian_Cape", "Mug"], 1.75, over)
	if d["root"] == null:
		return
	var root := Node3D.new()
	root.add_child(d["root"])
	root.position = Vector3(x, height_at(x, z) + lift, z)
	root.rotation.y = rot
	add_child(root)
	if tint != Color(1, 1, 1):
		Chars.tint(d["meshes"], tint)
	Chars.play_any(d["anim"], ["Idle", "Idle_B"])
	npcs.append(root)
	interacts.append({"pos": Vector3(root.position.x, 0, root.position.z) + Vector3(sin(rot), 0, cos(rot)) * 1.6, "label": label, "action": action, "who": label, "model": model, "nid": nid})
	if not who.is_empty():
		interacts[-1]["ent"] = {"id": nid, "name": label, "title": title, "cls": str(who.get("cls", "KNIGHT")), "look": over, "board": false}
	var l := Label3D.new()
	l.text = Bridge.t(label) + ("\n" + title if title != "" else "")
	l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	l.fixed_size = true
	l.pixel_size = 0.0008
	l.font_size = 46
	l.outline_size = 12
	l.modulate = Color(1.0, 0.92, 0.6)
	l.position = root.position + Vector3(0, 2.3, 0)
	add_child(l)
	if nid != "" and action == "npc":
		var mk := Label3D.new()
		mk.billboard = BaseMaterial3D.BILLBOARD_ENABLED
		mk.fixed_size = true
		mk.pixel_size = 0.0008
		mk.font_size = 120
		mk.outline_size = 28
		mk.position = root.position + Vector3(0, 3.4, 0)
		add_child(mk)
		marks[nid] = mk

func candle_light(x: float, y: float, z: float, energy := 1.2) -> void:
	var l := OmniLight3D.new()
	l.light_color = Color(1.0, 0.72, 0.42)
	l.light_energy = energy
	l.omni_range = 4.5
	l.position = Vector3(x, y, z)
	add_child(l)

func fireplace(x: float, z: float) -> void:
	var stone := Color(0.55, 0.52, 0.5)
	box(Vector3(x, 0, z), Vector3(2.8, 2.2, 1.0), stone)
	box(Vector3(x, 0.2, z + 0.3), Vector3(1.6, 1.2, 0.5), Color(0.1, 0.07, 0.05))
	box(Vector3(x, 2.2, z - 0.1), Vector3(1.4, 3.0, 0.8), stone.darkened(0.08))
	box(Vector3(x, 2.15, z + 0.2), Vector3(3.0, 0.2, 1.2), Color(0.42, 0.28, 0.18))
	var fire := CPUParticles3D.new()
	fire.amount = 22
	fire.lifetime = 0.7
	fire.emission_shape = CPUParticles3D.EMISSION_SHAPE_BOX
	fire.emission_box_extents = Vector3(0.5, 0.05, 0.15)
	fire.direction = Vector3.UP
	fire.spread = 12.0
	fire.initial_velocity_min = 0.8
	fire.initial_velocity_max = 1.4
	fire.gravity = Vector3(0, 0.5, 0)
	fire.scale_amount_min = 0.15
	fire.scale_amount_max = 0.3
	var sm := SphereMesh.new()
	sm.radius = 0.5
	sm.height = 1.0
	sm.radial_segments = 6
	sm.rings = 3
	var fm := StandardMaterial3D.new()
	fm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	fm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	fm.albedo_color = Color(1.0, 0.55, 0.15)
	sm.material = fm
	fire.mesh = sm
	fire.position = Vector3(x, 0.35, z + 0.35)
	add_child(fire)
	candle_light(x, 1.0, z + 1.0, 2.2)
	add_solid([Vector2(x, z), 1.5])

func _furnish_home() -> void:
	put("rug_oval_A", 0, 0.5, 0.0, 1.0)
	put("bed_single_A", -W * 0.5 + 1.4, -H * 0.5 + 1.6, PI * 0.5, 1.0, 1.1)
	put("cabinet_small_decorated", -W * 0.5 + 0.6, -H * 0.5 + 3.4, PI * 0.5, 1.0, 0.5)
	put("table_small", 1.5, 0.0, 0.0, 1.0, 0.8)
	put("chair_A_wood", 1.5, 1.0, PI, 1.0, 0.35)
	put("chair_A_wood", 0.6, 0.0, PI * 0.5, 1.0, 0.35)
	put("lamp_table", 1.5, 0.0, 0.0, 1.0, 0.0, 0.7)
	put("shelf_B_large_decorated", 2.5, -H * 0.5 + 0.4, 0.0, 1.0, 0.6, 1.4)
	put("pictureframe_large_A", -1.0, -H * 0.5 + 0.25, 0.0, 1.0, 0.0, 2.2)
	put("cactus_medium_A", W * 0.5 - 0.8, H * 0.5 - 1.4, 0.0, 1.0, 0.4)
	fireplace(W * 0.5 - 1.8, -H * 0.5 + 0.6)
	put("barrel_small", -W * 0.5 + 0.8, H * 0.5 - 1.5, 0.0, 0.9, 0.5)
	npc(["Rogue", "Mage", "Barbarian"][rng.randi() % 3], -2.0, 1.0, 0.8, "Warga", "talk")

func _furnish_house2() -> void:
	put("rug_rectangle_stripes_A", 0, 1.2, 0.0, 1.2)
	put("couch_pillows", -2.5, 0.6, PI, 1.0, 1.0)
	put("table_low", -2.5, 2.2, 0.0, 1.0, 0.7)
	put("armchair_pillows", -4.6, 2.0, PI * 0.5, 1.0, 0.6)
	put("table_medium_long", 2.5, 1.5, 0.0, 1.0, 1.2)
	for k in 2:
		put("chair_B_wood", 1.6 + k * 1.8, 2.6, PI, 1.0, 0.35)
		put("chair_B_wood", 1.6 + k * 1.8, 0.4, 0.0, 1.0, 0.35)
	put("lamp_standing", -W * 0.5 + 0.7, H * 0.5 - 1.2, 0.0, 1.0, 0.3)
	fireplace(-W * 0.5 + 1.8, upper.end.y + 0.6)
	# lantai atas: kamar tidur
	var y := UPPER_Y
	put("bed_double_A", -W * 0.5 + 2.0, -H * 0.5 + 1.8, 0.0, 1.0, 0.0, y)
	put("bed_single_B", 0.0, -H * 0.5 + 1.6, 0.0, 1.0, 0.0, y)
	put("cabinet_medium_decorated", 2.6, -H * 0.5 + 0.5, 0.0, 1.0, 0.0, y)
	put("rug_oval_B", -1.5, -H * 0.5 + 2.6, 0.0, 1.0, 0.0, y + 0.02)
	add_solid([Vector2(-W * 0.5 + 2.0, -H * 0.5 + 1.8), 1.2])
	add_solid([Vector2(0.0, -H * 0.5 + 1.6), 0.9])
	npc("Mage", 2.0, 3.2, PI * 0.8, "Pemilik Rumah", "talk")

## Pintu kamar bernomor di dinding belakang (10 pintu).
func _room_doors(first: int) -> void:
	var pal := _palette()
	var n := 10
	var step := (W - 2.0) / n
	for i in n:
		var x := -W * 0.5 + 1.0 + step * (i + 0.5)
		var num := first + i
		box(Vector3(x, 0, -H * 0.5 + 0.06), Vector3(1.3, 2.3, 0.12), (pal["trim"] as Color).lightened(0.1))
		box(Vector3(x, 0, -H * 0.5 + 0.12), Vector3(1.1, 2.15, 0.06), Color(0.5, 0.32, 0.2))
		box(Vector3(x + 0.38, 1.0, -H * 0.5 + 0.18), Vector3(0.12, 0.12, 0.06), Color(0.95, 0.8, 0.35), 0.6)
		var l := Label3D.new()
		l.text = str(num)
		l.font_size = 64
		l.pixel_size = 0.006
		l.outline_size = 10
		l.modulate = Color(1.0, 0.88, 0.5)
		l.position = Vector3(x, 2.6, -H * 0.5 + 0.2)
		add_child(l)
		interacts.append({"pos": Vector3(x, 0, -H * 0.5 + 1.0), "label": "Kamar %d" % num, "action": "room", "room": num})

func _furnish_inn() -> void:
	floor_base = 1
	_room_doors(1)
	# meja resepsionis (rendah) + pemilik di panggung kecil di belakangnya
	var cx := -W * 0.5 + 4.0
	box(Vector3(cx, 0, 2.0), Vector3(5.0, 0.75, 0.8), Color(0.45, 0.3, 0.18))
	box(Vector3(cx, 0.75, 2.0), Vector3(5.2, 0.1, 1.0), Color(0.55, 0.38, 0.22))
	box(Vector3(cx, 0, 0.8), Vector3(5.0, 0.35, 1.4), Color(0.5, 0.34, 0.2))
	block(Rect2(cx - 2.5, 1.6, 5.0, 0.8))
	put("candle_triple", cx - 2.0, 2.0, 0.0, 1.0, 0.0, 0.86)
	candle_light(cx - 2.0, 1.4, 2.0)
	put("shelf_small_candles", cx, -0.3, 0.0, 1.0, 0.0, 0.35)
	npc("Rogue", cx, 0.8, 0.0, "Resepsionis · Menginap", "desk", Color(1.1, 1.0, 0.85), 0.35)
	# ruang makan
	for k in 4:
		var tx := -1.0 + (k % 2) * 5.0
		var tz := 1.0 + int(k / 2) * 3.0
		put("table_medium_tablecloth_decorated_B", tx, tz, 0.0, 0.8, 0.9)
		put("stool", tx - 1.0, tz, 0.0, 1.0, 0.3)
		put("stool", tx + 1.0, tz, 0.0, 1.0, 0.3)
	fireplace(W * 0.5 - 1.6, 3.5)
	put("rug_rectangle_B", 1.5, 5.6, 0.0, 1.4)
	put("barrel_large_decorated", W * 0.5 - 1.0, H * 0.5 - 1.4, 0.0, 0.6, 0.6)
	put("lamp_standing", -W * 0.5 + 0.8, H * 0.5 - 1.2, 0.0, 1.0, 0.3)
	# tangga ke lantai 2
	var sx := W * 0.5 - 2.4
	var sz := -H * 0.5 + 4.5
	for i in 7:
		box(Vector3(sx, i * 0.4, sz + 2.4 - i * 0.6), Vector3(2.4, 0.4, 0.6), Color(0.55, 0.4, 0.25))
	add_solid([Vector2(sx, sz + 0.8), 1.4])
	interacts.append({"pos": Vector3(sx - 1.0, 0, sz + 3.6), "label": "Naik ke Lantai 2", "action": "enter", "kind": "inn_upper", "seed": 2})
	var sign := Label3D.new()
	sign.text = Bridge.t("Lantai 2 · Kamar 11-20")
	sign.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	sign.font_size = 40
	sign.pixel_size = 0.006
	sign.outline_size = 8
	sign.position = Vector3(sx, 3.4, sz + 1.5)
	add_child(sign)
	npc("Rogue", 2.0, 4.6, PI, "Pengelana · Rumor", "rumor", Color(0.9, 1.0, 1.1))

func _furnish_inn_upper() -> void:
	floor_base = 11
	_room_doors(11)
	put("rug_rectangle_stripes_B", 0, 0.5, 0.0, 2.6)
	for i in 4:
		put("lamp_standing", -W * 0.5 + 3.0 + i * 6.5, H * 0.5 - 1.3, 0.0, 1.0, 0.3)
		put("cactus_small_A", -W * 0.5 + 6.0 + i * 6.5, H * 0.5 - 1.3, 0.0, 1.0, 0.3)
	put("armchair_pillows", -W * 0.5 + 1.2, 1.5, PI * 0.5, 1.0, 0.6)
	put("table_low", -W * 0.5 + 2.6, 1.5, 0.0, 0.8, 0.5)

func _furnish_inn_room() -> void:
	put("rug_oval_B", 0.3, 0.4, 0.0, 1.0)
	put("bed_double_A", -W * 0.5 + 1.8, -H * 0.5 + 1.6, 0.0, 1.0, 1.2)
	interacts.append({"pos": Vector3(-W * 0.5 + 1.8, 0, -H * 0.5 + 3.2), "label": "Tidur di Ranjang", "action": "sleep"})
	put("chest", W * 0.5 - 1.0, -H * 0.5 + 1.0, PI, 0.8, 0.6)
	interacts.append({"pos": Vector3(W * 0.5 - 1.4, 0, -H * 0.5 + 2.2), "label": "Peti Penyimpanan", "action": "storage"})
	put("cabinet_small_decorated", W * 0.5 - 0.5, 1.0, -PI * 0.5, 1.0, 0.5)
	put("table_small", 1.2, 0.6, 0.0, 0.8, 0.6)
	put("chair_A_wood", 1.2, 1.5, PI, 1.0, 0.3)
	put("lamp_table", 1.2, 0.6, 0.0, 1.0, 0.0, 0.56)
	candle_light(0.0, 2.0, 0.0, 1.4)
	var l := Label3D.new()
	l.text = Bridge.t("Kamar") + " %d" % room_no
	l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	l.font_size = 48
	l.pixel_size = 0.007
	l.outline_size = 8
	l.position = Vector3(0, 3.4, -H * 0.5 + 0.3)
	add_child(l)

## Villa sewaan: ruang tamu, dapur, kamar tidur, kamar mandi, peti pribadi.
func _furnish_villa() -> void:
	# sekat kamar tidur (kiri belakang) & kamar mandi (kanan belakang)
	box(Vector3(-W * 0.5 + 7.0, 0, -H * 0.5 + 2.5), Vector3(0.25, 2.6, 5.0), Color(0.92, 0.88, 0.8))
	block(Rect2(-W * 0.5 + 6.85, -H * 0.5, 0.3, 5.0))
	box(Vector3(W * 0.5 - 5.0, 0, -H * 0.5 + 2.2), Vector3(0.25, 2.6, 4.4), Color(0.92, 0.88, 0.8))
	block(Rect2(W * 0.5 - 5.15, -H * 0.5, 0.3, 4.4))
	# kamar tidur
	put("rug_rectangle_stripes_A", -W * 0.5 + 3.5, -H * 0.5 + 3.0, 0.0, 1.0)
	put("bed_double_A", -W * 0.5 + 2.2, -H * 0.5 + 1.6, 0.0, 1.0, 1.2)
	interacts.append({"pos": Vector3(-W * 0.5 + 2.4, 0, -H * 0.5 + 3.4), "label": "Tidur di Ranjang", "action": "sleep"})
	put("cabinet_medium_decorated", -W * 0.5 + 5.6, -H * 0.5 + 0.6, 0.0, 1.0, 0.5)
	put("lamp_standing", -W * 0.5 + 0.8, -H * 0.5 + 4.2, 0.0, 1.0, 0.2)
	put("chest_gold", -W * 0.5 + 5.8, -H * 0.5 + 4.0, -PI * 0.5, 0.8, 0.6)
	interacts.append({"pos": Vector3(-W * 0.5 + 5.0, 0, -H * 0.5 + 4.6), "label": "Peti Penyimpanan", "action": "storage"})
	# kamar mandi
	box(Vector3(W * 0.5 - 2.4, 0, -H * 0.5 + 1.4), Vector3(3.2, 0.6, 1.8), Color(0.95, 0.95, 0.97))
	box(Vector3(W * 0.5 - 2.4, 0.45, -H * 0.5 + 1.4), Vector3(2.8, 0.2, 1.4), Color(0.45, 0.75, 0.95), 0.4)
	block(Rect2(W * 0.5 - 4.0, -H * 0.5 + 0.5, 3.2, 1.8))
	interacts.append({"pos": Vector3(W * 0.5 - 2.4, 0, -H * 0.5 + 3.0), "label": "Berendam Air Hangat", "action": "bath"})
	# dapur (kanan depan)
	box(Vector3(W * 0.5 - 0.6, 0, 1.0), Vector3(1.0, 0.85, 5.0), Color(0.5, 0.36, 0.24))
	box(Vector3(W * 0.5 - 0.6, 0.85, 1.0), Vector3(1.1, 0.08, 5.1), Color(0.85, 0.82, 0.76))
	block(Rect2(W * 0.5 - 1.2, -1.5, 1.2, 5.0))
	put("bottle_A_green", W * 0.5 - 0.6, 0.0, 0.0, 1.0, 0.0, 0.93)
	put("bottle_C_brown", W * 0.5 - 0.6, 1.6, 0.0, 1.0, 0.0, 0.93)
	put("shelf_small_candles", W * 0.5 - 0.2, 3.0, -PI * 0.5, 1.0, 0.0, 1.5)
	interacts.append({"pos": Vector3(W * 0.5 - 2.0, 0, 1.0), "label": "Dapur · Masak", "action": "cook"})
	put("table_medium_long", W * 0.5 - 4.5, 1.0, PI * 0.5, 1.0, 0.8)
	for k in 2:
		put("chair_A_wood", W * 0.5 - 5.4, 0.2 + k * 1.6, PI * 0.5, 1.0, 0.3)
		put("chair_A_wood", W * 0.5 - 3.6, 0.2 + k * 1.6, -PI * 0.5, 1.0, 0.3)
	# ruang tamu
	put("rug_oval_A", -2.0, 2.0, 0.0, 1.3)
	put("couch_pillows", -2.0, 0.4, 0.0, 1.0, 0.8)
	put("table_low", -2.0, 2.0, 0.0, 1.0, 0.4)
	put("armchair_pillows", -4.6, 2.4, PI * 0.5, 1.0, 0.5)
	put("shelf_B_large_decorated", -W * 0.5 + 0.4, 2.2, PI * 0.5, 1.0, 0.5)
	put("pictureframe_large_A", 0.0, -H * 0.5 + 0.2, 0.0, 1.0, 0.0, 1.4)
	fireplace(1.5, -H * 0.5 + 0.6)
	for k in 3:
		candle_light(-W * 0.5 + 3.0 + k * 7.0, 2.2, 0.5, 1.2)

func _furnish_bar_small() -> void:
	box(Vector3(-W * 0.5 + 3.2, 0, -H * 0.5 + 2.4), Vector3(5.0, 0.8, 0.8), Color(0.42, 0.27, 0.16))
	box(Vector3(-W * 0.5 + 3.2, 0.8, -H * 0.5 + 2.4), Vector3(5.2, 0.1, 1.0), Color(0.55, 0.36, 0.2))
	box(Vector3(-W * 0.5 + 3.2, 0, -H * 0.5 + 1.2), Vector3(5.0, 0.35, 1.2), Color(0.48, 0.32, 0.19))
	block(Rect2(-W * 0.5 + 0.7, -H * 0.5 + 2.0, 5.0, 0.8))
	put("keg", -W * 0.5 + 1.2, -H * 0.5 + 0.8, 0.0, 0.45, 0.0)
	put("keg_decorated", -W * 0.5 + 3.4, -H * 0.5 + 0.8, 0.0, 0.45, 0.0)
	for k in 3:
		put("stool", -W * 0.5 + 1.6 + k * 1.5, -H * 0.5 + 3.3, 0.0, 1.0, 0.0)
	npc("Barbarian", -W * 0.5 + 3.2, -H * 0.5 + 1.2, 0.0, "Pemilik Bar · Pesan Minuman", "food_small", Color(1.0, 0.95, 0.9), 0.35)
	for k in 2:
		put("table_small_decorated_A", 2.0, -1.0 + k * 3.0, 0.0, 1.0, 0.7)
		put("chair", 1.0, -1.0 + k * 3.0, PI * 0.5, 1.0, 0.3)
		put("chair", 3.0, -1.0 + k * 3.0, -PI * 0.5, 1.0, 0.3)
	fireplace(W * 0.5 - 1.6, -H * 0.5 + 0.6)
	put("barrel_small_stack", W * 0.5 - 1.0, H * 0.5 - 1.4, 0.0, 0.7, 0.7)

func _furnish_bar() -> void:
	# meja bar panjang + rak minuman + tong
	box(Vector3(0, 0, -H * 0.5 + 2.6), Vector3(W * 0.55, 0.8, 0.9), Color(0.4, 0.26, 0.15))
	box(Vector3(0, 0.8, -H * 0.5 + 2.6), Vector3(W * 0.57, 0.1, 1.1), Color(0.55, 0.36, 0.2))
	box(Vector3(0, 0, -H * 0.5 + 1.6), Vector3(W * 0.55, 0.35, 1.1), Color(0.48, 0.32, 0.19))
	block(Rect2(-W * 0.275, -H * 0.5 + 2.1, W * 0.55, 1.0))
	for k in 5:
		put("stool", -W * 0.22 + k * W * 0.11, -H * 0.5 + 3.6, 0.0, 1.0, 0.0)
	for k in 3:
		put("keg_decorated", -W * 0.18 + k * W * 0.18, -H * 0.5 + 0.9, 0.0, 0.55, 0.0)
	for k in 6:
		put(["bottle_A_brown", "bottle_A_green", "bottle_B_green", "bottle_C_brown"][k % 4], -1.5 + k * 0.6, -H * 0.5 + 2.6, 0.0, 1.0, 0.0, 0.92)
	put("wall_shelves", W * 0.3, -H * 0.5 + 0.3, 0.0, 0.8, 0.0, 0.0)
	npc("Barbarian", 0.0, -H * 0.5 + 1.6, 0.0, "Bartender · Pesan Makanan", "food", Color(1.1, 0.95, 0.85), 0.35)
	# meja pengunjung
	for k in 4:
		var tx := -W * 0.32 + (k % 2) * W * 0.25
		var tz := 0.6 + int(k / 2) * 2.8
		put("table_small_decorated_A", tx, tz, 0.0, 1.0, 0.7)
		put("chair", tx - 1.0, tz, PI * 0.5, 1.0, 0.3)
		put("chair", tx + 1.0, tz, -PI * 0.5, 1.0, 0.3)
		candle_light(tx, 1.3, tz, 0.8)
	# panggung pemusik
	box(Vector3(W * 0.5 - 2.6, 0, 1.5), Vector3(4.0, 0.4, 4.0), Color(0.5, 0.32, 0.2))
	add_solid([Vector2(W * 0.5 - 2.6, 1.5), 1.6])
	npc("Mage", W * 0.5 - 2.6, 1.5, -PI * 0.5, "Pemusik · Dengarkan", "bard", Color(1.1, 0.9, 1.15))
	put("banner_triple_yellow", -W * 0.5 + 0.3, -1.0, PI * 0.5, 0.6, 0.0, 1.5)
	put("barrel_small_stack", -W * 0.5 + 1.0, H * 0.5 - 1.5, 0.0, 0.7, 0.8)
	npc("Rogue", -W * 0.5 + 2.2, 3.6, 0.6, "Papan Rumor", "rumor")

func _furnish_shop() -> void:
	box(Vector3(0, 0, -0.8), Vector3(5.0, 0.75, 0.8), Color(0.45, 0.3, 0.18))
	box(Vector3(0, 0.75, -0.8), Vector3(5.2, 0.1, 1.0), Color(0.55, 0.38, 0.22))
	box(Vector3(0, 0, -1.9), Vector3(5.0, 0.35, 1.2), Color(0.5, 0.34, 0.2))
	block(Rect2(-2.5, -1.3, 5.0, 1.0))
	for k in 3:
		put("shelf_B_large_decorated", -W * 0.5 + 2.0 + k * 3.6, -H * 0.5 + 0.35, 0.0, 1.0, 0.0, 0.0)
		put("shelf_B_large_decorated", -W * 0.5 + 2.0 + k * 3.6, -H * 0.5 + 0.35, 0.0, 1.0, 0.0, 1.4)
	put("crates_stacked", W * 0.5 - 1.2, 2.0, 0.0, 0.7, 0.9)
	put("chest_gold", -W * 0.5 + 1.2, 2.5, PI * 0.5, 0.7, 0.6)
	put("coin_stack_large", 1.6, -0.8, 0.0, 1.0, 0.0, 0.86)
	npc("Rogue", 0.0, -1.9, 0.0, "Pedagang · Toko", "npc", Color(1.1, 1.05, 0.9), 0.35)

func _furnish_smith() -> void:
	fireplace(-W * 0.5 + 2.0, -H * 0.5 + 0.6)
	box(Vector3(-W * 0.5 + 2.0, 0.3, -H * 0.5 + 1.4), Vector3(1.6, 0.5, 0.6), Color(1.0, 0.45, 0.1), 3.0)
	box(Vector3(0.5, 0, -1.0), Vector3(0.6, 0.7, 0.6), Color(0.35, 0.3, 0.28))
	box(Vector3(0.5, 0.7, -1.0), Vector3(1.4, 0.35, 0.6), Color(0.3, 0.3, 0.32))
	add_solid([Vector2(0.5, -1.0), 0.8])
	for k in 3:
		put(["sword_shield", "sword_shield_gold", "sword_shield"][k], W * 0.5 - 0.4, -H * 0.5 + 1.8 + k * 2.0, -PI * 0.5, 0.7, 0.0, 1.2)
	put("barrel_large", W * 0.5 - 1.2, H * 0.5 - 1.6, 0.0, 0.5, 0.6)
	put("trunk_large_A", -W * 0.5 + 1.2, 2.0, PI * 0.5, 0.7, 0.7)
	npc("Barbarian", 0.5, -2.0, 0.0, "Pandai Besi · Tempa", "npc", Color(1.0, 0.9, 0.85))

func _furnish_church() -> void:
	var gold := Color(0.95, 0.78, 0.3)
	box(Vector3(0, 0, -H * 0.5 + 2.0), Vector3(5.0, 0.6, 3.0), Color(0.85, 0.83, 0.8))
	box(Vector3(0, 0.6, -H * 0.5 + 1.6), Vector3(2.2, 1.0, 1.0), gold, 0.3)
	box(Vector3(0, 3.0, -H * 0.5 + 0.05), Vector3(3.4, 4.6, 0.06), Color(0.6, 0.45, 0.95), 1.8)   # jendela kaca patri
	box(Vector3(0, 7.6, -H * 0.5 + 0.05), Vector3(1.6, 1.6, 0.06), Color(1.0, 0.75, 0.35), 2.0)
	add_solid([Vector2(0, -H * 0.5 + 2.0), 2.6])
	for row in 6:
		for side in [-1.0, 1.0]:
			box(Vector3(side * 3.6, 0, -H * 0.5 + 6.0 + row * 2.0), Vector3(4.6, 0.5, 0.7), Color(0.45, 0.3, 0.18))
			box(Vector3(side * 3.6, 0.5, -H * 0.5 + 6.3 + row * 2.0), Vector3(4.6, 0.6, 0.12), Color(0.45, 0.3, 0.18))
			block(Rect2(side * 3.6 - 2.3, -H * 0.5 + 5.6 + row * 2.0, 4.6, 0.9))
	box(Vector3(0, 0, 0), Vector3(2.2, 0.02, H - 2.0), Color(0.7, 0.15, 0.18))
	for k in 4:
		put("candle_triple", (-1.0 if k % 2 == 0 else 1.0) * 2.0, -H * 0.5 + 1.5 + int(k / 2) * 1.2, 0.0, 1.0, 0.0, 0.6)
	candle_light(0, 2.0, -H * 0.5 + 2.5, 2.0)
	npc("Mage", 0.0, -H * 0.5 + 3.4, 0.0, "Pendeta · Quest", "npc", Color(1.15, 1.15, 1.1))

## Prajurit pengawal di dalam gedung pemimpin.
func _sentry(x: float, z: float, rot: float) -> void:
	var d: Dictionary = Vroid.build({"model": "Knight", "hide": ["2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Round_Shield", "Spike_Shield"]}, "KNIGHT",
		People.look_for("%s pengawal %d" % [city, int(x * 3.0 + z)], {"gender": "MALE", "body": "MUSCULAR", "style": "SHORT", "beard": "NONE", "expression": "NEUTRAL"}), 1.85)
	if d["root"] == null:
		return
	var root := Node3D.new()
	root.add_child(d["root"])
	root.position = Vector3(x, 0, z)
	root.rotation.y = rot
	add_child(root)
	var vr = Vroid.of(d["root"])
	if vr:
		vr.set("npc", true)
		vr.call("set_gear", {"ARMOR": "EPIC", "BOOTS": "EPIC", "GLOVES": "EPIC", "HEAD": "EPIC"}, [], "KNIGHT")
	Chars.play_any(d["anim"], ["Idle", "Idle_B"])
	npcs.append(root)

## Kursi kebesaran berundak untuk pemimpin. s = ukuran.
func _throne(z: float, s: float, cloth: Color) -> void:
	var gold := Color(0.95, 0.76, 0.30)
	for i in 3:
		box(Vector3(0, i * 0.2, z), Vector3(7.0 - i * 1.4, 0.2, 4.6 - i * 0.9) * Vector3(s, 1, s), Color(0.74, 0.70, 0.64).lightened(0.05 * i))
	var y := 0.6
	box(Vector3(0, y, z - 0.7 * s), Vector3(1.9, 0.6, 1.1) * s, gold.darkened(0.1), 0.1)
	box(Vector3(0, y + 0.6 * s, z - 0.7 * s), Vector3(1.6, 0.18, 1.0) * s, cloth)
	box(Vector3(0, y + 0.6 * s, z - 1.25 * s), Vector3(1.8, 2.3, 0.22) * s, gold.darkened(0.05), 0.1)
	box(Vector3(0, y + 0.9 * s, z - 1.12 * s), Vector3(1.4, 1.7, 0.08) * s, cloth)
	for sx in [-1.0, 1.0]:
		box(Vector3(sx * 0.95 * s, y + 0.6 * s, z - 0.75 * s), Vector3(0.24, 0.5, 1.0) * s, gold)
		box(Vector3(sx * 0.95 * s, y + 2.8 * s, z - 1.25 * s), Vector3(0.3, 0.5, 0.3) * s, gold, 0.3)
	box(Vector3(0, y + 2.9 * s, z - 1.25 * s), Vector3(0.9, 0.7, 0.24) * s, gold, 0.3)

## Rumah walikota atau kepala desa: ruang tamu besar, kursi pemimpin, meja musyawarah, dua pengawal.
func _furnish_hall() -> void:
	var cloth := Color(0.62, 0.12, 0.12)
	_throne(-H * 0.5 + 2.6, 0.75, cloth)
	block(Rect2(-2.7, -H * 0.5, 5.4, 3.6))
	box(Vector3(0, 0, 1.4), Vector3(2.2, 0.02, H - 5.0), cloth)
	for sx in [-1.0, 1.0]:
		put("table_long_tablecloth_decorated_A", sx * 5.2, 1.0, 0.0, 0.8, 1.2)
		for k in 3:
			put("chair", sx * 6.5, -0.4 + k * 1.4, -sx * PI * 0.5, 1.0, 0.3)
		put("banner_patternA_red", sx * 4.0, -H * 0.5 + 0.3, 0.0, 0.7, 0.0, 1.2)
		put("shelf_B_large_decorated", sx * (W * 0.5 - 0.4), -2.6, -sx * PI * 0.5, 1.0, 0.5, 1.4)
		put("candle_triple", sx * 2.4, -H * 0.5 + 1.4, 0.0, 1.0, 0.0, 0.4)
		_sentry(sx * 3.6, -H * 0.5 + 3.4, 0.0)
	candle_light(0, 2.4, -H * 0.5 + 3.4, 2.2)
	put("trunk_large_A", W * 0.5 - 1.2, H * 0.5 - 1.6, 0.0, 0.7, 0.7)
	put("cactus_medium_A", -W * 0.5 + 1.0, H * 0.5 - 1.4, 0.0, 1.0, 0.4)
	# kota beristana: rajanya di istana, balai ini diurus juru tulis atau komandan guild
	var nid := "mayor_" + city.to_lower()
	if city in PALACE_CITIES:
		nid = "ROLE:GUILD" if city == "ARCHOS" else "ROLE:MAIL"
	npc("Knight", 0.0, -H * 0.5 + 4.2, 0.0, "Pemimpin", "npc", Color(1, 1, 1), 0.0, nid)

## Balairung raja: karpet panjang, tiang bertingkat, singgasana emas, pengawal, dan Tetua di sisi kanan.
func _furnish_palace() -> void:
	var gold := Color(0.95, 0.76, 0.30)
	var cloth: Color = {"DAHA": Color(0.10, 0.36, 0.38), "TIDEWATER": Color(0.14, 0.30, 0.56), "SARANJANA": Color(0.88, 0.80, 0.60), "TAMBORA": Color(0.40, 0.12, 0.10)}.get(city, Color(0.62, 0.12, 0.12))
	var stone := Color(0.78, 0.75, 0.70) if city != "TAMBORA" else Color(0.50, 0.48, 0.47)
	_throne(-H * 0.5 + 3.2, 1.25, cloth)
	block(Rect2(-4.6, -H * 0.5, 9.2, 5.4))
	box(Vector3(0, 0, 2.6), Vector3(3.2, 0.02, H - 7.0), cloth)
	for sx in [-1.0, 1.0]:
		box(Vector3(sx * 1.75, 0, 2.6), Vector3(0.18, 0.03, H - 7.0), gold, 0.2)
		for k in 4:
			var z := -H * 0.5 + 6.5 + k * 4.6
			box(Vector3(sx * 6.4, 0, z), Vector3(1.5, 0.6, 1.5), stone.darkened(0.1))
			box(Vector3(sx * 6.4, 0.6, z), Vector3(0.95, 7.0, 0.95), stone)
			box(Vector3(sx * 6.4, 1.4, z), Vector3(1.05, 0.25, 1.05), gold, 0.2)
			box(Vector3(sx * 6.4, 6.4, z), Vector3(1.15, 0.35, 1.15), gold, 0.2)
			add_solid([Vector2(sx * 6.4, z), 0.85])
			candle_light(sx * 5.6, 3.0, z, 0.9)
			put("banner_patternA_red" if city != "TIDEWATER" else "banner_patternB_blue", sx * (W * 0.5 - 0.3), z, -sx * PI * 0.5, 0.8, 0.0, 1.6)
		for k in 2:
			_sentry(sx * 4.3, -H * 0.5 + 7.6 + k * 5.0, -sx * PI * 0.5)
		put("chest_gold", sx * 3.2, -H * 0.5 + 1.4, 0.0, 0.8, 0.0, 0.2)
	for k in 5:
		box(Vector3((k - 2) * 2.2, 4.6, -H * 0.5 + 0.06), Vector3(1.5, 3.4, 0.06), [Color(1.0, 0.78, 0.40), cloth.lightened(0.3)][k % 2], 1.1)
	candle_light(0, 3.4, -H * 0.5 + 5.0, 3.0)
	npc("Knight", 0.0, -H * 0.5 + 6.0, 0.0, "Raja", "npc", Color(1, 1, 1), 0.0, "mayor_" + city.to_lower())
	npc("Mage", 3.6, -H * 0.5 + 5.6, -0.35, "Tetua · Quest Utama", "npc", Color(1, 1, 1), 0.0, "elder")

# ---------------------------------------------------------------------------

## Arena Colosseum: pasir, pilar batu, obor, dan spanduk; satu boss dipanggil oleh main.gd.
func _furnish_arena() -> void:
	box(Vector3(0, 0.0, 0), Vector3(W - 0.6, 0.03, H - 0.6), Color(0.50, 0.40, 0.27))
	var stone := Color(0.50, 0.46, 0.41)
	for i in 14:
		var a := i * TAU / 14.0
		var p := Vector2(cos(a) * (W * 0.5 - 2.2), sin(a) * (H * 0.5 - 2.2))
		if p.y > H * 0.5 - 5.0 and absf(p.x) < 5.0:
			continue
		box(Vector3(p.x, 0, p.y), Vector3(1.5, 0.5, 1.5), stone.darkened(0.12))
		box(Vector3(p.x, 0.5, p.y), Vector3(1.0, 3.4, 1.0), stone)
		box(Vector3(p.x, 3.9, p.y), Vector3(1.5, 0.4, 1.5), stone.lightened(0.08))
		box(Vector3(p.x, 4.3, p.y), Vector3(0.4, 0.4, 0.4), Color(1.0, 0.55, 0.15), 3.0)
		add_solid([p, 1.0])
		if i % 4 == 0:
			candle_light(p.x, 4.8, p.y, 2.0)
	spawn = Vector3(0, 0, H * 0.5 - 4.0)

func _minimap() -> void:
	var mw := 160
	var mh := maxi(32, int(mw * H / W))
	var img := Image.create(mw, mh, false, Image.FORMAT_RGBA8)
	var pal := _palette()
	for py in mh:
		for px in mw:
			var x := (px + 0.5) / mw * W - W * 0.5
			var z := (py + 0.5) / mh * H - H * 0.5
			var c: Color = (pal["floor"] as Color)
			if height_at(x, z) > 0.1:
				c = c.lightened(0.2)
			if not walkable(x, z):
				c = (pal["wall"] as Color).darkened(0.3)
			if blocked_by_solid(Vector2(x, z), 0.0):
				c = Color(0.3, 0.22, 0.16)
			c.a = 0.85
			img.set_pixel(px, py, c)
	minimap_tex = ImageTexture.create_from_image(img)
