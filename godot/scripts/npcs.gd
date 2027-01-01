extends Node
## NPC dunia 3D: menempatkan semua pemberi quest dan petugas layanan (data dari launcher, session "npcs"),
## tanda quest di atas kepala, titik petik/tambang, dan cahaya pencarian. Model anime dimuat satu per satu
## saat pemain mendekat supaya kota yang ramai tetap lancar.

const Areas = preload("res://scripts/areas.gd")
const Chars = preload("res://scripts/chars.gd")
const People = preload("res://scripts/people.gd")

const LOAD_R := 46.0        # jarak memuat model
const HIDE_R := 70.0        # lebih jauh dari ini model disembunyikan
const HIDE := ["1H_Sword", "2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield",
	"2H_Staff", "1H_Wand", "Spellbook", "Spellbook_open", "1H_Crossbow", "2H_Crossbow", "Knife", "Knife_Offhand", "Throwable",
	"1H_Axe", "2H_Axe", "1H_Axe_Offhand", "Barbarian_Round_Shield", "Mug", "Knight_Helmet", "Mage_Hat"]
const MODEL := {"KNIGHT": "Knight", "SWORDSMAN": "Barbarian", "ASSASSIN": "Rogue_Hooded", "ARCHER": "Rogue", "MAGE": "Mage", "CLERIC": "Mage"}
## Node bahan per area: jenis → jumlah
const GATHER := {"PLAINS": ["herb", 12], "LAKE": ["herb", 10], "WOODS": ["herb", 10], "MINES": ["ore", 12], "LAIR": ["ore", 8],
	"PASTURE": ["herb", 12], "MESA": ["ore", 12], "MARSH": ["herb", 10], "VALLEY": ["herb", 12], "GORGE": ["ore", 12],
	"GLADE": ["herb", 12], "FALLS": ["herb", 10], "FROST": ["ore", 12], "ELFWOOD": ["herb", 10],
	"REEF": ["herb", 10], "LAGOON": ["herb", 14], "MANGROVE": ["herb", 12], "WRECK": ["ore", 12], "PEARL": ["ore", 12], "STORM": ["ore", 14],
	"ASHLAND": ["herb", 10], "SULFUR": ["ore", 14], "BURIED": ["herb", 12], "LAVA": ["ore", 14], "TEMPLES": ["herb", 12], "CALDERA": ["ore", 14],
	"SUNDIAL": ["herb", 12], "GEARWOOD": ["ore", 14], "KAMANDANU": ["herb", 14], "SANDS": ["ore", 14], "LIBRARY": ["herb", 12], "CLOCKS": ["ore", 14]}
const Floors = preload("res://scripts/floors.gd")
const RESPAWN := 40.0
## Bijih tambahan dari titik tambang, menurut lantai.
const BONUS_ORE := {1: ["iron_ore"], 2: ["iron_ore", "iron_ore", "mithril_ore"], 3: ["mithril_ore", "adamant_ore"], 4: ["adamant_ore", "celestial_ore"], 5: ["celestial_ore", "dragon_bone"], 6: ["star_iron", "star_iron", "primal_core"]}
## Tempat tetap tokoh tertentu: [titik, arah hadap]. Keenam penjaga Hidden Class berdiri agak jauh dari keramaian;
## Vaelen di dermaga, memandang laut.
const FIXED := {"PORT": {"hc_chrono": [Vector2(88.0, 30.2), 0.9]}, "TOWN": {"hc_aegis": [Vector2(-19.6, -44.8), -3.14]},
	"SYLVARIA": {"hc_night": [Vector2(-32.1, -26.8), 3.14]}, "FORTRESS": {"darkknight": [Vector2(-24.0, -38.8), -3.14]},
	"SARANJANA": {"hc_valkyrie": [Vector2(62.8, 27.2), 0.79]}}

var main: Node
var world: Node3D
var area := ""
var entries: Array = []        # {id, name, title, pos, rot, node, mark, label, look, cls, board}
var interacts: Array = []
var nodes: Array = []          # titik petik {kind, pos, node, back, it}
var pillars: Array = []        # cahaya pencarian {id, pos, node, it}
var _root: Node3D
var _load_t := 0.0
var _phase := 0.0

func clear() -> void:
	entries.clear()
	interacts.clear()
	nodes.clear()
	pillars.clear()
	if is_instance_valid(_root):
		_root.queue_free()
	_root = null
	world = null

func enter(w: Node3D, area_id: String) -> void:
	clear()
	world = w
	area = area_id
	_root = Node3D.new()
	_root.name = "Npcs"
	world.add_child(_root)
	var all = Bridge.session.get("npcs", {})
	var list: Array = all.get(area_id, []) if all is Dictionary else []
	if world.get("town") != null:
		_place_city(list)
	else:
		_place_camp(list)
		_place_nodes()
	refresh()

func _ok(p: Vector2, r: float) -> bool:
	return not world.call("in_water", p.x, p.y) and not world.call("blocked_by_solid", p, r) and world.call("walkable", p.x, p.y)

func _place_city(list: Array) -> void:
	var hub3: Vector3 = world.get("hub")
	var hub := Vector2(hub3.x, hub3.z)
	var tw = world.get("town")
	var placed: Array = []
	for it in tw.interacts:
		placed.append(Vector2(it["pos"].x, it["pos"].z))
	var rng := RandomNumberGenerator.new()
	rng.seed = hash(area)
	var a := 0.4
	var pts: Array = []
	for g in tw.graph_pts:
		var d: float = (g as Vector2).distance_to(hub)
		if d > 26.0 and d < 120.0:
			pts.append(g)
	# pemimpin (dan Tetua di kota beristana) tinggal di dalam gedungnya: tandanya muncul di pintu
	var inside := {}
	for it in tw.interacts:
		if str(it.get("kind", "")) in ["hall", "palace"]:
			if str(it["kind"]) == "palace" or not inside.has("mayor_" + area.to_lower()):
				inside["mayor_" + area.to_lower()] = it
			if str(it["kind"]) == "palace":
				inside["elder"] = it
	var spots: Array = []
	for e in list:
		var id := str(e.get("id", ""))
		if inside.has(id):
			_add_door(e, inside[id])
			continue
		var fx: Array = (FIXED.get(area, {}) as Dictionary).get(id, [])
		if not fx.is_empty() and _ok(fx[0], 0.6):
			placed.append(fx[0])
			_add(e, fx[0], fx[1])
			continue
		# petugas layanan berdiri di tempat kerjanya; hanya pemandu, papan quest, dan yang tak punya tempat tetap di alun-alun
		var post := _post(tw, id, hub, placed, spots)
		if not post.is_empty():
			placed.append(post[0])
			spots.append(post[0])
			_add(e, post[0], post[1])
			continue
		var service := id == "elder" or id.begins_with("ROLE:") or bool(e.get("board", false)) or id.begins_with("mayor_")
		var spot := Vector2.INF
		if id == "ROLE:TELEPORT" and not (tw.tele as Dictionary).is_empty():
			# penjaga kristal berdiri di pelatarannya sendiri
			spot = tw.Monument._g(tw.tele["p"], tw.tele["dir"], Vector2(0.44, 0.30) * float(tw.tele["r"]))
		elif service or pts.is_empty():
			# petugas layanan mengelilingi alun-alun
			for tries in 90:
				var r := 13.0 + float(tries / 14) * 4.5
				var p := hub + Vector2(cos(a), sin(a)) * r
				a += 0.47
				if _ok(p, 1.3) and _free(p, placed, 4.6):
					spot = p
					break
		else:
			# warga pemberi quest tersebar di tepi jalan kota
			for tries in 60:
				var g: Vector2 = pts[rng.randi() % pts.size()]
				var p2 := g + Vector2.from_angle(rng.randf() * TAU) * 2.6
				if _ok(p2, 1.2) and _free(p2, placed, 13.0 if tries < 40 else 7.0):
					spot = p2
					break
		if spot == Vector2.INF:
			continue
		placed.append(spot)
		_add(e, spot, atan2(hub.x - spot.x, hub.y - spot.y) if service else rng.randf() * TAU)

## Tempat kerja tiap petugas: [jenis pintu atau id layanan yang dicari berurutan, true = memakai lapak sendiri di dekatnya].
const POSTS := {
	"ROLE:SMITH": [["smith"], false], "ROLE:MERCHANT": [["shop"], false], "ROLE:ALCHEMIST": [["shop"], true], "ROLE:AUCTION": [["shop"], true],
	"ROLE:BANK": [["ROLE:BANK", "shop"], true], "ROLE:STABLE": [["pad", "ROLE:STABLE"], false], "ROLE:PET": [["pad", "ROLE:STABLE"], false],
	"ROLE:GUARD": [["ROLE:GUARD", "gate"], false], "ROLE:CLASS": [["ROLE:GUARD", "hall"], false], "ROLE:TAVERN": [["bar", "bar_small"], false], "ROLE:MAIL": [["inn"], false],
	"ROLE:TEMPLE": [["ROLE:TEMPLE", "church", "inn"], false], "ROLE:AIRSHIP": [["ROLE:AIRSHIP"], false], "ROLE:GUILD": [["hall"], false], "elder": [["elder", "church", "hall"], false]}

func _anchor(tw, key: String, hub: Vector2) -> Vector2:
	if key == "pad":
		var best := Vector2.INF
		for p in tw.pads:
			var c: Vector2 = p[0]
			var hf: Vector2 = p[1]
			# sisi pagar yang menghadap alun-alun
			var q := hub.clamp(c - hf, c + hf)
			q = c + (q - c).limit_length(hf.length()) + (hub - c).normalized() * 1.6
			if best == Vector2.INF or q.distance_to(hub) < best.distance_to(hub):
				best = q
		return best
	if key == "gate":
		var gb := Vector2.INF
		for g in world.get("gates"):
			var gp := Vector2(g["pos"].x, g["pos"].z)
			var inn := gp + (hub - gp).normalized() * 9.0
			if gb == Vector2.INF or inn.distance_to(hub) < gb.distance_to(hub):
				gb = inn
		return gb
	for it in tw.interacts:
		if str(it.get("nid", "")) == key or str(it.get("kind", "")) == key:
			return Vector2(it["pos"].x, it["pos"].z)
	return Vector2.INF

## [titik, arah hadap] di dekat tempat kerjanya, atau [] bila tidak ada.
func _post(tw, id: String, hub: Vector2, placed: Array, spots: Array) -> Array:
	if not POSTS.has(id):
		return []
	for key in POSTS[id][0]:
		var at := _anchor(tw, str(key), hub)
		if at == Vector2.INF:
			continue
		var own: bool = POSTS[id][1] and key != id      # lapak sendiri di deretan pasar
		# arah menjauhi bangunan: jumlah arah yang terhalang, dibalik
		var push := Vector2.ZERO
		for i in 16:
			var d := Vector2.from_angle(i * TAU / 16.0)
			if world.call("blocked_by_solid", at + d * 3.2, 0.4):
				push -= d
		if push.length() < 0.5:
			push = hub - at
		push = push.normalized()
		for tight in [false, true]:
			var r := 6.5 if own else 2.2
			while r < (48.0 if own else 16.0):
				var n := 20 if own else 14
				for i in n:
					# mulai dari samping pintu, sejajar dinding
					var k := (i + 1) / 2 * (1 if i % 2 == 0 else -1)
					var p := at + push.rotated(PI * 0.5 + k * TAU / n) * r
					if not _ok(p, 2.1 if own else 1.0) or not _free(p, spots, 6.5 if own else 3.4) or not _free(p, placed, 1.7 if not own else 4.0):
						continue
					if tw.road_bite(p, Vector2(1.7, 1.2) if own else Vector2(0.6, 0.6), 0.0) > (0.0 if own else 0.5) + (1.6 if tight else 0.0):
						continue
					var clear := true
					if not own:
						for t in [0.35, 0.7]:
							clear = clear and not world.call("blocked_by_solid", at.lerp(p, t), 0.25)
					var face: float = atan2(push.x, push.y)
					if own:
						face = _to_road(tw, p, hub)
					var dir := Vector2(sin(face), cos(face))
					# lapak tidak menutup jalan setapak ke pintu; di depan petugas ada ruang untuk pembeli
					if own and _on_footpath(tw, p, 1.9):
						continue
					if clear and _ok(p + dir * 1.6, 0.5) and (tight or _ok(p + dir * 4.0, 0.5)):
						return [p, face]
				r += 1.1
	return []

func _on_footpath(tw, p: Vector2, gap: float) -> bool:
	for f in tw.footpaths:
		if Geometry2D.get_closest_point_to_segment(p, f[0], f[1]).distance_to(p) < float(f[2]) + gap:
			return true
	return false

## Lapak menghadap jalan terdekat.
func _to_road(tw, p: Vector2, hub: Vector2) -> float:
	var best := hub
	var bd := 60.0
	for st in tw.streets:
		var q := Geometry2D.get_closest_point_to_segment(p, st[0], st[1])
		if q.distance_to(p) < bd and q.distance_to(p) > 0.6:
			bd = q.distance_to(p)
			best = q
	return atan2(best.x - p.x, best.y - p.y)

func _free(p: Vector2, placed: Array, r: float) -> bool:
	for q in placed:
		if (q as Vector2).distance_to(p) < r:
			return false
	return true

func _place_camp(list: Array) -> void:
	var hub3: Vector3 = world.get("hub")
	var hub := Vector2(hub3.x, hub3.z)
	var a := 0.9
	for e in list:
		for tries in 30:
			var p := hub + Vector2(cos(a), sin(a)) * (6.0 + tries * 0.4)
			a += 0.7
			if _ok(p, 1.0):
				_add(e, p, atan2(hub.x - p.x, hub.y - p.y))
				break

func _add(e: Dictionary, spot: Vector2, rot: float) -> void:
	var p := Vector3(spot.x, world.call("height_at", spot.x, spot.y), spot.y)
	var board := bool(e.get("board", false))
	var holder := Node3D.new()
	holder.position = p
	holder.rotation.y = rot
	_root.add_child(holder)
	world.call("add_solid", [spot, 0.6 if not board else 1.0])
	var lab := _label(str(e.get("name", "")) + ("" if board else "\n" + str(e.get("title", ""))), 40, Color(1.0, 0.92, 0.6))
	lab.position = Vector3(0, 2.75 if board else 2.35, 0)
	holder.add_child(lab)
	var mk := _label("", 120, Color(1, 0.85, 0.2))
	mk.outline_size = 28
	mk.position = Vector3(0, 3.5, 0)
	holder.add_child(mk)
	if board:
		_board(holder)
	if str(e.get("id", "")) in ["ROLE:AUCTION", "ROLE:BANK", "ROLE:ALCHEMIST"]:
		_booth(holder, str(e["id"]).substr(5))
	var ent := {"id": str(e.get("id", "")), "name": str(e.get("name", "")), "title": str(e.get("title", "")), "pos": p, "holder": holder, "node": holder if board else null,
		"mark": "", "label": lab, "mk": mk, "look": e.get("look", {}), "cls": str(e.get("cls", "KNIGHT")), "board": board}
	entries.append(ent)
	var front := spot + Vector2(sin(rot), cos(rot)) * 1.5
	interacts.append({"pos": Vector3(front.x, p.y, front.y), "label": ent["name"], "action": "npc", "nid": ent["id"], "ent": ent})

## Tokoh yang tinggal di dalam gedung: hanya tanda quest di atas pintunya.
func _add_door(e: Dictionary, it: Dictionary) -> void:
	var h := Node3D.new()
	h.position = it["pos"]
	_root.add_child(h)
	var mk := _label("", 120, Color(1, 0.85, 0.2))
	mk.outline_size = 28
	mk.position = Vector3(0.0 if str(e.get("id", "")) != "elder" else 0.9, 5.6, 0)
	h.add_child(mk)
	var ent := {"id": str(e.get("id", "")), "name": str(e.get("name", "")), "title": str(e.get("title", "")), "pos": it["pos"], "holder": h, "node": h,
		"mark": "", "label": _label("", 8, Color(1, 1, 1)), "mk": mk, "look": {}, "cls": "KNIGHT", "board": true, "door": true}
	h.add_child(ent["label"])
	entries.append(ent)

func _label(t: String, size: int, col: Color) -> Label3D:
	var l := Label3D.new()
	l.text = t
	l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	l.fixed_size = true
	l.pixel_size = 0.0008
	l.font_size = size
	l.outline_size = 12
	l.modulate = col
	return l

func _board(h: Node3D) -> void:
	var wood := StandardMaterial3D.new()
	wood.albedo_color = Color(0.42, 0.28, 0.17)
	var paper := StandardMaterial3D.new()
	paper.albedo_color = Color(0.95, 0.9, 0.76)
	for d in [[Vector3(-1.0, 1.1, 0), Vector3(0.14, 2.2, 0.14), wood], [Vector3(1.0, 1.1, 0), Vector3(0.14, 2.2, 0.14), wood], [Vector3(0, 1.45, 0), Vector3(2.1, 1.2, 0.1), wood],
			[Vector3(0, 2.25, 0), Vector3(2.5, 0.12, 0.6), wood], [Vector3(-0.6, 1.5, 0.07), Vector3(0.5, 0.7, 0.02), paper], [Vector3(0.05, 1.4, 0.07), Vector3(0.55, 0.8, 0.02), paper], [Vector3(0.7, 1.55, 0.07), Vector3(0.45, 0.55, 0.02), paper]]:
		var mi := MeshInstance3D.new()
		var b := BoxMesh.new()
		b.size = d[1]
		b.material = d[2]
		mi.mesh = b
		mi.position = d[0]
		h.add_child(mi)

## Lapak di belakang juru lelang (panji merah, podium, peti barang) atau petugas gudang (panji biru, peti besi, emas).
func _booth(h: Node3D, kind: String) -> void:
	var auction := kind == "AUCTION"
	var Surf = load("res://scripts/surf.gd")
	var wood: Material = Surf.mat("wood", Color(0.46, 0.31, 0.19))
	var dark: Material = Surf.mat("wood", Color(0.30, 0.20, 0.13))
	var iron := _m(Color(0.30, 0.32, 0.36), 0.0, 0.4)
	iron.metallic = 0.6
	var gold := _m(Color(0.95, 0.74, 0.28), 0.0, 0.28)
	gold.metallic = 0.7
	var cloth := _m(Color(0.62, 0.10, 0.12) if auction else Color(0.16, 0.42, 0.26) if kind == "ALCHEMIST" else Color(0.12, 0.26, 0.52), 0.0, 0.9)
	var list: Array = [[Vector3(-1.35, 1.5, -0.95), Vector3(0.12, 3.0, 0.12), dark], [Vector3(1.35, 1.5, -0.95), Vector3(0.12, 3.0, 0.12), dark], [Vector3(0, 2.95, -0.95), Vector3(3.1, 0.13, 0.13), dark],
		[Vector3(0, 1.95, -0.95), Vector3(2.3, 1.85, 0.05), cloth], [Vector3(0, 1.08, -0.93), Vector3(2.3, 0.10, 0.06), gold], [Vector3(0, 2.80, -0.93), Vector3(2.3, 0.06, 0.06), gold]]
	if auction:
		list += [[Vector3(1.2, 0.55, 0.15), Vector3(0.75, 1.1, 0.6), wood], [Vector3(1.2, 1.13, 0.15), Vector3(0.9, 0.08, 0.72), dark], [Vector3(1.12, 1.21, 0.15), Vector3(0.16, 0.08, 0.16), dark], [Vector3(1.36, 1.26, 0.2), Vector3(0.10, 0.10, 0.26), dark],
			[Vector3(-1.25, 0.32, 0.0), Vector3(0.75, 0.64, 0.75), wood], [Vector3(-1.3, 0.88, -0.05), Vector3(0.5, 0.48, 0.5), wood], [Vector3(-1.25, 0.66, 0.0), Vector3(0.80, 0.05, 0.80), dark]]
	elif kind == "ALCHEMIST":
		# meja ramuan berisi botol warna-warni
		list += [[Vector3(1.25, 0.45, 0.0), Vector3(1.15, 0.90, 0.6), wood], [Vector3(1.25, 0.93, 0.0), Vector3(1.25, 0.07, 0.7), dark], [Vector3(-1.25, 0.45, 0.0), Vector3(1.15, 0.90, 0.6), wood], [Vector3(-1.25, 0.93, 0.0), Vector3(1.25, 0.07, 0.7), dark]]
		var cols := [Color(0.95, 0.25, 0.30), Color(0.30, 0.55, 1.0), Color(0.35, 0.90, 0.45), Color(1.0, 0.75, 0.25)]
		for i in 10:
			var glass := _m(cols[i % 4], 0.35, 0.15)
			var bx := (0.85 + (i % 5) * 0.20) * (1.0 if i < 5 else -1.0)
			list.append([Vector3(bx, 1.07, 0.05 - (i % 2) * 0.16), Vector3(0.12, 0.20, 0.12), glass])
			list.append([Vector3(bx, 1.21, 0.05 - (i % 2) * 0.16), Vector3(0.05, 0.09, 0.05), dark])
	else:
		list += [[Vector3(1.2, 0.34, 0.05), Vector3(1.05, 0.62, 0.7), dark], [Vector3(1.2, 0.74, 0.05), Vector3(1.10, 0.20, 0.75), wood], [Vector3(0.85, 0.42, 0.06), Vector3(0.09, 0.86, 0.80), iron], [Vector3(1.55, 0.42, 0.06), Vector3(0.09, 0.86, 0.80), iron], [Vector3(1.2, 0.58, 0.43), Vector3(0.18, 0.22, 0.06), gold],
			[Vector3(-1.2, 0.45, 0.0), Vector3(0.95, 0.90, 0.6), wood], [Vector3(-1.2, 0.93, 0.0), Vector3(1.05, 0.07, 0.7), dark]]
		for i in 6:
			list.append([Vector3(-1.45 + (i % 3) * 0.24, 1.0 + (i / 3) * 0.07, 0.05 - (i / 3) * 0.06), Vector3(0.20, 0.07 + 0.05 * (i % 2), 0.12), gold])
	for d in list:
		var mi := MeshInstance3D.new()
		var b := BoxMesh.new()
		b.size = d[1]
		b.material = d[2]
		mi.mesh = b
		mi.position = d[0]
		h.add_child(mi)

func _load(e: Dictionary) -> void:
	var over: Dictionary = (e["look"] as Dictionary).duplicate()
	var d: Dictionary = People.load_person(str(e["id"]), str(MODEL.get(e["cls"], "Knight")), HIDE, 1.8, over)
	var n: Node3D = d["root"]
	if n == null:
		n = Node3D.new()
	(e["holder"] as Node3D).add_child(n)
	e["node"] = n
	Chars.play_any(d["anim"], ["Idle", "Idle_B"])

# ---------------------------------------------------------------- tanda quest

const MARK_COL := {"!": Color(1.0, 0.82, 0.15), "?": Color(0.45, 0.8, 1.0), "ok": Color(0.45, 1.0, 0.5)}

## Tanda dari launcher ("!", "?", "ok"), disesuaikan dengan progres quest yang baru saja tercapai di sini.
func refresh() -> void:
	var m = Bridge.session.get("marks", {})
	var marks: Dictionary = (m as Dictionary).duplicate() if m is Dictionary else {}
	for q in main.get("quests"):
		if int(q.get("prog", 0)) >= int(q.get("count", 1)):
			marks[str(q.get("giver", ""))] = "ok"
	for e in entries:
		var k := str(marks.get(e["id"], ""))
		e["mark"] = k
		var mk: Label3D = e["mk"]
		mk.text = "?" if k == "ok" else k
		mk.modulate = MARK_COL.get(k, Color(1, 1, 1))
	# tanda di atas NPC dalam ruangan yang sedang dimasuki
	var wd = main.get("world")
	if wd != null and is_instance_valid(wd) and wd.get("is_interior") == true:
		for id in wd.marks:
			var k2 := str(marks.get(id, ""))
			(wd.marks[id] as Label3D).text = "?" if k2 == "ok" else k2
			(wd.marks[id] as Label3D).modulate = MARK_COL.get(k2, Color(1, 1, 1))
	_sync_pillars()

func pos_of(id: String) -> Vector3:
	for i in interacts:
		if str(i.get("nid", "")) == id:
			return i["pos"]
	for e in entries:
		if e["id"] == id:
			return e["pos"]
	return Vector3.INF

# ---------------------------------------------------------------- titik petik & cahaya pencarian

func _place_nodes() -> void:
	if not GATHER.has(area):
		return
	var kind: String = GATHER[area][0]
	var rng := RandomNumberGenerator.new()
	rng.seed = hash(area + kind)
	var W: float = world.get("W")
	var H: float = world.get("H")
	var hub3: Vector3 = world.get("hub")
	var hub := Vector2(hub3.x, hub3.z)
	for i in int(GATHER[area][1]):
		for tries in 40:
			var p := Vector2(rng.randf_range(-0.42, 0.42) * W, rng.randf_range(-0.42, 0.42) * H)
			if i < 5:
				p = hub + Vector2.from_angle(rng.randf() * TAU) * rng.randf_range(16.0, 60.0)
			if not _ok(p, 0.9):
				continue
			var n := _herb() if kind == "herb" else _ore()
			n.position = Vector3(p.x, world.call("height_at", p.x, p.y), p.y)
			_root.add_child(n)
			var it := {"pos": n.position, "label": "Herbal" if kind == "herb" else "Bijih Tembaga", "action": "gather"}
			var g := {"kind": kind, "pos": n.position, "node": n, "back": 0.0, "it": it}
			it["g"] = g
			nodes.append(g)
			interacts.append(it)
			break

func _m(c: Color, emit := 0.0, rough := 0.7) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	if emit > 0.0:
		m.emission_enabled = true
		m.emission = c
		m.emission_energy_multiplier = emit
	return m

func _herb() -> Node3D:
	var n := Node3D.new()
	var leaf := _m(Color(0.25, 0.62, 0.28))
	var bud := _m(Color(0.65, 1.0, 0.6), 1.6)
	for i in 7:
		var mi := MeshInstance3D.new()
		var c := CylinderMesh.new()
		c.top_radius = 0.0
		c.bottom_radius = 0.09
		c.height = 0.7
		c.radial_segments = 5
		c.material = leaf
		mi.mesh = c
		var a := i * TAU / 7.0
		mi.position = Vector3(cos(a) * 0.16, 0.3, sin(a) * 0.16)
		mi.rotation = Vector3(sin(a) * 0.5, 0, -cos(a) * 0.5)
		n.add_child(mi)
	for i in 3:
		var s := MeshInstance3D.new()
		var sm := SphereMesh.new()
		sm.radius = 0.07
		sm.height = 0.14
		sm.radial_segments = 8
		sm.rings = 4
		sm.material = bud
		s.mesh = sm
		s.position = Vector3(cos(i * 2.1) * 0.12, 0.62 + i * 0.05, sin(i * 2.1) * 0.12)
		n.add_child(s)
	return n

func _ore() -> Node3D:
	var n := Node3D.new()
	var rock := _m(Color(0.42, 0.38, 0.36), 0.0, 0.95)
	var cop := _m(Color(1.0, 0.55, 0.25), 0.9, 0.3)
	for i in 4:
		var mi := MeshInstance3D.new()
		var s := SphereMesh.new()
		s.radius = 0.42 - i * 0.06
		s.height = s.radius * 1.5
		s.radial_segments = 6
		s.rings = 3
		s.material = rock
		mi.mesh = s
		mi.position = Vector3(cos(i * 1.9) * 0.3, 0.18, sin(i * 1.9) * 0.3)
		mi.rotation = Vector3(i, i * 2.0, 0)
		n.add_child(mi)
	for i in 5:
		var c := MeshInstance3D.new()
		var p := PrismMesh.new()
		p.size = Vector3(0.14, 0.42, 0.14)
		p.material = cop
		c.mesh = p
		c.position = Vector3(cos(i * 1.3) * 0.28, 0.42, sin(i * 1.3) * 0.28)
		c.rotation = Vector3(sin(i * 1.3) * 0.6, i, -cos(i * 1.3) * 0.6)
		n.add_child(c)
	return n

func gather(g: Dictionary) -> void:
	if float(g["back"]) > 0.0:
		return
	g["back"] = RESPAWN
	(g["node"] as Node3D).visible = false
	interacts.erase(g["it"])
	main.get("fx").call("burst", (g["pos"] as Vector3) + Vector3(0, 0.6, 0), Color(0.6, 1.0, 0.6) if g["kind"] == "herb" else Color(1.0, 0.65, 0.3), 18, 4.0)
	Bridge.report_event({"gather": g["kind"]})
	if Bridge.bag_add("herb" if g["kind"] == "herb" else "copper_ore", 1):
		main.call("feed", "+1 " + Bridge.t("Herbal" if g["kind"] == "herb" else "Bijih Tembaga"))
	# bonus menurut lantai: bijih tempa dari tambang, bahan masak dari semak herbal
	var pool: Array = BONUS_ORE.get(Floors.floor_of(area), ["iron_ore"]) if g["kind"] == "ore" else ["mushroom", "spice", "honey", "mushroom", "spice"]
	if randf() < (0.65 if g["kind"] == "ore" else 0.45):
		var x: String = pool[randi() % pool.size()]
		if Bridge.bag_add(x, 1):
			main.call("feed", "+1 " + Bridge.item_name(x))
	main.call("quest_progress", "GATHER", str(g["kind"]))

func _sync_pillars() -> void:
	if world == null or world.get("town") != null:
		return
	var want := {}
	for q in main.get("quests"):
		if str(q.get("type", "")) == "FIND" and str(q.get("area", "")) == area and int(q.get("prog", 0)) < int(q.get("count", 1)):
			want[str(q["target"])] = q
	for i in range(pillars.size() - 1, -1, -1):
		if not want.has(pillars[i]["id"]):
			(pillars[i]["node"] as Node3D).queue_free()
			interacts.erase(pillars[i]["it"])
			pillars.remove_at(i)
	for id in want:
		var have := false
		for p in pillars:
			if p["id"] == id:
				have = true
		if have:
			continue
		var q: Dictionary = want[id]
		var c := Vector2((float(q.get("sx", 0.5)) - 0.5) * float(world.get("W")), (float(q.get("sy", 0.5)) - 0.5) * float(world.get("H")))
		var spot := c
		for tries in 60:
			spot = c + Vector2.from_angle(tries * 0.9) * tries * 0.7
			if _ok(spot, 0.8):
				break
		var n := Node3D.new()
		n.position = Vector3(spot.x, world.call("height_at", spot.x, spot.y), spot.y)
		_root.add_child(n)
		var mat := StandardMaterial3D.new()
		mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		mat.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
		mat.cull_mode = BaseMaterial3D.CULL_DISABLED
		mat.albedo_color = Color(1.0, 0.8, 0.3, 0.35)
		for k in 2:
			var mi := MeshInstance3D.new()
			var cy := CylinderMesh.new()
			cy.top_radius = 0.5 - k * 0.25
			cy.bottom_radius = 0.9 - k * 0.45
			cy.height = 26.0
			cy.radial_segments = 16
			cy.cap_top = false
			cy.cap_bottom = false
			cy.material = mat
			mi.mesh = cy
			mi.position.y = 13.0
			mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
			n.add_child(mi)
		var it := {"pos": n.position, "label": str(q.get("title", "")), "action": "find", "find": id}
		interacts.append(it)
		pillars.append({"id": id, "pos": n.position, "node": n, "it": it})

func find(id: String) -> void:
	Bridge.report_event({"find": id})
	main.get("fx").call("burst", main.get("player").position + Vector3(0, 1.0, 0), Color(1.0, 0.85, 0.4), 30, 6.0)
	main.call("quest_progress", "FIND", id)

# ---------------------------------------------------------------- tiap frame

func update(delta: float, pp: Vector3) -> void:
	if world == null:
		return
	_phase += delta
	_load_t -= delta
	var best: Dictionary = {}
	var bd := LOAD_R
	for e in entries:
		var d: float = (e["pos"] as Vector3).distance_to(pp)
		var h: Node3D = e["holder"]
		h.visible = d < HIDE_R or e["mark"] != ""
		(e["label"] as Label3D).visible = d < 26.0
		var mk: Label3D = e["mk"]
		mk.visible = e["mark"] != "" and d < 90.0
		mk.position.y = (3.45 if d < 26.0 else 3.0) + sin(_phase * 3.0) * 0.12
		if e["node"] == null:
			if d < bd:
				bd = d
				best = e
		elif not e["board"]:
			(e["node"] as Node3D).visible = d < HIDE_R
	if _load_t <= 0.0 and not best.is_empty():
		_load_t = 0.22
		_load(best)
	for g in nodes:
		if float(g["back"]) > 0.0:
			g["back"] = float(g["back"]) - delta
			if float(g["back"]) <= 0.0:
				(g["node"] as Node3D).visible = true
				interacts.append(g["it"])
