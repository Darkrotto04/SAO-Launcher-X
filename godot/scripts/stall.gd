extends Node3D
## Toko pribadi: pemain duduk di belakang tikar dagangan. Pengunjung NPC datang satu per satu,
## melihat-lihat, lalu launcher (WorkDesk.kt) memutuskan apakah mereka membeli.

const People = preload("res://scripts/people.gd")
const Chars = preload("res://scripts/chars.gd")
const HIDE := ["1H_Sword", "2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield", "2H_Staff", "1H_Wand", "Spellbook", "Spellbook_open", "1H_Crossbow", "2H_Crossbow",
	"Knife", "Knife_Offhand", "Throwable", "1H_Axe", "2H_Axe", "1H_Axe_Offhand", "Barbarian_Round_Shield", "Knight_Helmet", "Mage_Hat", "Mug"]
const NO := ["Hmm, lain kali saja", "Harganya lumayan juga", "Cuma lihat-lihat dulu", "Aku pikir-pikir dulu ya"]
const YES := ["Aku ambil ini!", "Wah, ini yang kucari!", "Harganya cocok, aku beli"]

var main: Node
var live := false
var _root: Node3D
var _fwd := Vector3.FORWARD
var _area := ""
var _wait := 0.0
var _guests: Array = []      # kumpulan pengunjung yang dipakai ulang
var _g: Dictionary = {}      # pengunjung yang sedang datang
var _goods: Array = []
var _sign: Label3D

## Buka toko di tempat pemain duduk. false = belum bisa.
func open(data: Dictionary) -> bool:
	var p: Node3D = main.get("player")
	if not bool(p.get("resting")) or not bool(main.call("in_safe_zone", p.position)):
		main.hud.work.note(Bridge.t("Duduk dulu di kota atau zona aman untuk membuka toko"), false)
		return false
	close(true)
	live = true
	_area = str(main.get("area_id"))
	var yaw: float = p.get("yaw")
	_fwd = Vector3(sin(yaw), 0, cos(yaw))
	_root = Node3D.new()
	_root.position = p.position
	_root.rotation.y = yaw
	main.get("world").add_child(_root)
	_build(str(data.get("name", "")))
	_fill(data.get("items", []))
	_wait = randf_range(3.0, 6.0)
	main.hud.toast(Bridge.t("Toko dibuka. Pengunjung akan datang selama kamu duduk"))
	return true

func close(quiet := false) -> void:
	if not live:
		return
	live = false
	if is_instance_valid(_root):
		_root.queue_free()
	_root = null
	_goods.clear()
	if not _g.is_empty() and is_instance_valid(_g["node"]):
		(_g["node"] as Node3D).visible = false
	_g = {}
	if not quiet:
		main.hud.toast(Bridge.t("Toko ditutup. Barang tetap tersimpan di etalase"))

func _mat(c: Color, rough := 0.85) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	return m

func _add(mesh: Mesh, pos: Vector3, mat: Material, rot := Vector3.ZERO) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	mi.position = pos
	mi.rotation = rot
	_root.add_child(mi)
	return mi

func _cyl(r0: float, r1: float, h: float, seg := 12) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = r1
	c.bottom_radius = r0
	c.height = h
	c.radial_segments = seg
	c.rings = 1
	return c

func _box(s: Vector3) -> BoxMesh:
	var b := BoxMesh.new()
	b.size = s
	return b

func _gy(local: Vector3) -> float:
	var q := _root.transform * local
	return float(main.get("world").call("height_at", q.x, q.z)) - _root.position.y

func _build(title: String) -> void:
	var red := _mat(Color(0.62, 0.13, 0.12))
	var gold := _mat(Color(0.86, 0.66, 0.24), 0.6)
	var wood := _mat(Color(0.42, 0.27, 0.15))
	var y := _gy(Vector3(0, 0, 1.25)) + 0.03
	# tikar dagangan dengan tepi emas
	_add(_box(Vector3(2.3, 0.03, 1.15)), Vector3(0, y, 1.25), gold)
	_add(_box(Vector3(2.16, 0.035, 1.01)), Vector3(0, y + 0.004, 1.25), red)
	for i in 7:
		_add(_box(Vector3(0.10, 0.037, 0.10)), Vector3(-0.9 + i * 0.3, y + 0.005, 1.68), gold, Vector3(0, PI / 4, 0))
	# payung besar berlapis di belakang pedagang, bergaris merah dan krem
	var px := Vector3(-0.95, _gy(Vector3(-0.95, 0, -0.55)), -0.55)
	_add(_cyl(0.035, 0.03, 3.0, 8), px + Vector3(0, 1.5, 0), wood)
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var n := 16
	for i in n:
		var a0 := i * TAU / n
		var a1 := (i + 1) * TAU / n
		var c := Color(0.72, 0.16, 0.14) if i % 2 == 0 else Color(0.96, 0.89, 0.74)
		var top := Vector3(0, 0.52, 0)
		var b0 := Vector3(cos(a0), 0, sin(a0)) * 1.55
		var b1 := Vector3(cos(a1), 0, sin(a1)) * 1.55
		var d := Vector3(0, -0.20, 0)
		for v in [top, b0, b1, b0, b0 + d, b1 + d, b0, b1 + d, b1]:
			st.set_color(c)
			st.add_vertex(v)
	st.generate_normals()
	var um := _mat(Color.WHITE)
	um.vertex_color_use_as_albedo = true
	um.vertex_color_is_srgb = true
	_add(st.commit(), px + Vector3(0.55, 2.55, 0.35), um, Vector3(0.10, 0, -0.16))
	_add(_cyl(0.05, 0.0, 0.16, 8), px + Vector3(0.63, 3.13, 0.38), gold)
	# peti simpanan di samping
	var cx := Vector3(1.0, _gy(Vector3(1.0, 0, 0.1)), 0.1)
	_add(_box(Vector3(0.62, 0.34, 0.42)), cx + Vector3(0, 0.17, 0), wood)
	_add(_box(Vector3(0.66, 0.10, 0.46)), cx + Vector3(0, 0.38, 0), _mat(Color(0.34, 0.21, 0.12)))
	_add(_box(Vector3(0.10, 0.14, 0.03)), cx + Vector3(0, 0.33, 0.235), gold)
	# papan nama
	var sp := Vector3(1.38, _gy(Vector3(1.38, 0, 1.25)), 1.25)
	_add(_cyl(0.03, 0.03, 1.0, 8), sp + Vector3(0, 0.5, 0), wood)
	_sign = Label3D.new()
	_sign.text = title if title != "" else Bridge.t("Toko") + " " + str(main.get("player").get("display"))
	_sign.font_size = 46
	_sign.outline_size = 14
	_sign.pixel_size = 0.0052
	_sign.modulate = Color(1.7, 1.35, 0.6)
	_sign.outline_modulate = Color(0.16, 0.06, 0.0, 0.95)
	_sign.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	_sign.position = Vector3(0, 3.55, 0)
	_root.add_child(_sign)
	_add(_box(Vector3(0.62, 0.34, 0.05)), sp + Vector3(0, 1.0, 0), wood, Vector3(0, -0.25, 0))
	var coin := _add(_cyl(0.11, 0.11, 0.02, 20), sp + Vector3(-0.01, 1.0, 0.04), gold, Vector3(PI / 2, 0, 0))
	coin.rotation = Vector3(PI / 2, -0.25, 0)

## Barang di atas tikar: gambar barangnya, berdiri sedikit miring ke arah pembeli.
func _fill(items: Array) -> void:
	for g in _goods:
		if is_instance_valid(g):
			g.queue_free()
	_goods.clear()
	if _root == null:
		return
	var y := _gy(Vector3(0, 0, 1.25)) + 0.05
	for i in mini(items.size(), 12):
		var e: Dictionary = items[i]
		var t: Texture2D = main.hud.work.call("_icon_of", e)
		if t == null:
			continue
		var s := Sprite3D.new()
		s.texture = t
		s.pixel_size = 0.30 / maxf(t.get_width(), 1.0)
		s.shaded = false
		s.alpha_cut = SpriteBase3D.ALPHA_CUT_DISCARD
		s.texture_filter = BaseMaterial3D.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS
		s.position = Vector3(-0.88 + (i % 6) * 0.35, y + 0.14, 1.45 if i < 6 else 1.08)
		s.rotation.x = -0.55
		_root.add_child(s)
		_goods.append(s)

func _process(delta: float) -> void:
	if not live:
		return
	var p: Node3D = main.get("player")
	if str(main.get("area_id")) != _area or _root == null or not is_instance_valid(_root) or not bool(p.get("resting")) or p.position.distance_to(_root.position) > 1.5:
		close()
		return
	if _g.is_empty():
		_wait -= delta
		if _wait <= 0.0:
			_arrive()
		return
	var n: Node3D = _g["node"]
	if not is_instance_valid(n):
		_g = {}
		return
	var goal: Vector3 = _g["goal"]
	var to := Vector2(goal.x - n.position.x, goal.z - n.position.z)
	match str(_g["st"]):
		"come", "go":
			if to.length() < 0.15:
				if _g["st"] == "go":
					n.visible = false
					_g = {}
					_wait = randf_range(7.0, 16.0)
					return
				_g["st"] = "look"
				_g["t"] = randf_range(2.0, 3.5)
				Chars.play_any(_g["anim"], ["Idle"], 0.25)
				return
			var v := to.normalized() * minf(1.5 * delta, to.length())
			n.position.x += v.x
			n.position.z += v.y
			n.position.y = float(main.get("world").call("height_at", n.position.x, n.position.z))
			n.rotation.y = lerp_angle(n.rotation.y, atan2(to.x, to.y), 1.0 - exp(-8.0 * delta))
		"look":
			var f: Vector3 = p.position - n.position
			n.rotation.y = lerp_angle(n.rotation.y, atan2(f.x, f.z), 1.0 - exp(-6.0 * delta))
			_g["t"] = float(_g["t"]) - delta
			if float(_g["t"]) <= 0.0 and not Bridge.service_busy:
				_g["st"] = "ask"
				_g["t"] = 6.0
				main.call("work_send", "visit", {"mode": "STALL"})
		"ask":
			_g["t"] = float(_g["t"]) - delta
			if float(_g["t"]) <= 0.0:
				_leave()
		"talk":
			_g["t"] = float(_g["t"]) - delta
			if float(_g["t"]) <= 0.0:
				_leave()

func _arrive() -> void:
	var w: Node = main.get("world")
	var front := _root.position + _fwd * 2.35
	var side := Vector3(_fwd.z, 0, -_fwd.x)
	var stand := front + side * randf_range(-0.6, 0.6)
	var from := Vector3.INF
	for i in 12:
		var a := randf_range(-1.1, 1.1)
		var q := front + (_fwd * cos(a) + side * sin(a)) * randf_range(7.0, 11.0)
		q = w.call("standable", q)
		var clear := Vector2(q.x - front.x, q.z - front.z).length() > 4.0
		for k in 8:
			var m := q.lerp(stand, k / 8.0)
			clear = clear and bool(w.call("walkable", m.x, m.z)) and not bool(w.call("blocked_by_solid", Vector2(m.x, m.z), 0.3))
		if clear:
			from = q
			break
	if from == Vector3.INF:
		_wait = 4.0
		return
	var i := randi() % 4
	while _guests.size() < 4:
		_guests.append({})
	if (_guests[i] as Dictionary).is_empty() or not is_instance_valid(_guests[i]["node"]):
		var d: Dictionary = People.load_person("pembeli %d %d" % [i, randi() % 999], ["Knight", "Barbarian", "Mage", "Rogue"][i], HIDE, randf_range(1.62, 1.82))
		if d["root"] == null:
			_wait = 10.0
			return
		var r := Node3D.new()
		r.add_child(d["root"])
		add_child(r)
		var l := Label3D.new()
		l.font_size = 40
		l.outline_size = 12
		l.pixel_size = 0.0045
		l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
		l.position.y = 2.12
		r.add_child(l)
		_guests[i] = {"node": r, "anim": d["anim"], "say": l}
	_g = {"node": _guests[i]["node"], "anim": _guests[i]["anim"], "say": _guests[i]["say"], "st": "come", "goal": stand, "from": from, "t": 0.0}
	var n: Node3D = _g["node"]
	n.position = from
	n.position.y = float(w.call("height_at", from.x, from.z))
	n.visible = true
	(_g["say"] as Label3D).text = ""
	Chars.play_any(_g["anim"], ["Walking_A", "Walking_B", "Running_A"])

func _leave() -> void:
	(_g["say"] as Label3D).text = ""
	_g["st"] = "go"
	_g["goal"] = _g["from"]
	Chars.play_any(_g["anim"], ["Walking_A", "Walking_B", "Running_A"], 0.25)

## Jawaban launcher untuk kunjungan (dan perubahan isi etalase).
func reply(r: Dictionary) -> void:
	if not live or str(r.get("mode", "")) != "STALL":
		return
	_fill(r.get("items", []))
	if str(r.get("op", "")) != "visit" or _g.is_empty() or str(_g["st"]) != "ask":
		return
	var l: Label3D = _g["say"]
	if r.get("sold") is Dictionary:
		l.text = "%s\n%s" % [str(r["sold"]["who"]), Bridge.t(YES[randi() % YES.size()])]
		l.modulate = Color(1.5, 1.4, 0.8)
		main.get("fx").call("number", main.get("player").position + Vector3(0, 2.0, 0), "+%d Gold" % int(r["sold"]["g"]), 4)
	else:
		l.text = (str(r.get("visitor", "")) + "\n" if str(r.get("visitor", "")) != "" else "") + Bridge.t(NO[randi() % NO.size()])
		l.modulate = Color(1.3, 1.3, 1.3)
	_g["st"] = "talk"
	_g["t"] = 2.6
	if (r.get("items", []) as Array).is_empty():
		main.hud.toast(Bridge.t("Semua barang terjual"))
