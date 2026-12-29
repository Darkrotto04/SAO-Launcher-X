extends "res://scripts/town.gd"
## Kota Floor 2 dan 3: Urbus (kota batu pasir di dalam meja batu raksasa) dan Archos Citadel
## (kota besar dengan kanal melingkar, istana di teras utara, distrik niaga, arcane, dan pelabuhan).

const RING_IN := 34.0       # kanal melingkar Archos: jari-jari dalam & luar
const RING_OUT := 42.0

func _custom() -> bool:
	return true

func _data() -> Dictionary:
	if id == "ARCHOS":
		return {"W": 560.0, "H": 420.0, "hub": Vector2(0, 40)}
	return {"W": 430.0, "H": 330.0, "hub": Vector2(0, 6)}

func _layout_custom() -> void:
	if id == "ARCHOS":
		_layout_archos()
	else:
		_layout_urbus()

func _build_custom() -> void:
	if id == "ARCHOS":
		_build_archos()
	else:
		_build_urbus()

func palette() -> Dictionary:
	if id == "ARCHOS":
		return {"top": Color(0.24, 0.52, 0.94), "hor": Color(0.86, 0.90, 0.92), "sun": Color(1.0, 0.95, 0.84), "fog": Color(0.84, 0.90, 0.95), "fogd": 0.0025,
			"ga": Color(0.30, 0.56, 0.22), "gb": Color(0.46, 0.66, 0.28), "dirt": Color(0.76, 0.73, 0.68), "rock": Color(0.70, 0.70, 0.72), "sand": Color(0.84, 0.78, 0.6)}
	return {"top": Color(0.28, 0.52, 0.88), "hor": Color(1.0, 0.84, 0.64), "sun": Color(1.0, 0.88, 0.70), "fog": Color(0.96, 0.80, 0.62), "fogd": 0.0035,
		"ga": Color(0.80, 0.60, 0.38), "gb": Color(0.90, 0.72, 0.46), "dirt": Color(0.80, 0.60, 0.42), "rock": Color(0.80, 0.44, 0.28), "sand": Color(0.90, 0.72, 0.50), "ground": "sand",
		"ta": Color(0.50, 0.50, 0.20), "tb": Color(0.72, 0.62, 0.28)}

func cobble() -> Color:
	return Color(0.84, 0.82, 0.80) if id == "ARCHOS" else Color(0.88, 0.70, 0.50)

func _banner_color() -> Color:
	return Color(0.16, 0.30, 0.66) if id == "ARCHOS" else Color(0.72, 0.24, 0.14)

func _roof_color() -> Color:
	return Color(0.20, 0.34, 0.58) if id == "ARCHOS" else Color(0.70, 0.36, 0.22)

func _base_color() -> Color:
	return Color(0.88, 0.87, 0.85) if id == "ARCHOS" else Color(0.86, 0.68, 0.48)

func _city_tree_kind() -> String:
	if id == "ARCHOS":
		return ["oak", "birch", "cherry", "oak"][rng.randi() % 4]
	return "palm" if rng.randf() < 0.75 else "acacia"

func _shape(p: Vector2, h: float) -> float:
	if id == "URBUS":
		# dinding meja batu mengelilingi kota, terbuka di koridor gerbang
		var d := _rect_dist(p, Rect2(-160, -118, 320, 250))
		var cliff := smoothstep(4.0, 11.0, d) * (24.0 + _noise.get_noise_2d(p.x * 2.0, p.y * 2.0) * 14.0)
		if absf(p.x) < 200.0 and p.y < 0.0:
			cliff *= smoothstep(10.0, 18.0, absf(p.x))
		if p.x > 0.0:
			cliff *= smoothstep(10.0, 18.0, absf(p.y - 10.0))
		return h + cliff
	# Archos: kanal melingkar mengitari Alun-alun Agung
	var r := p.distance_to(hub)
	var ring := smoothstep(RING_IN - 1.2, RING_IN, r) * (1.0 - smoothstep(RING_OUT, RING_OUT + 1.2, r))
	return lerpf(h, -3.6, ring)

# ===========================================================================
# URBUS
# ===========================================================================

func _layout_urbus() -> void:
	wall_rect = Rect2(-150, -108, 300, 228)
	gate_pos["PASTURE"] = Vector2(0, -H * 0.5 + 16.0)
	gate_pos["CANYON"] = Vector2(W * 0.5 - 16.0, 10.0)
	wall_gaps = [["n", 0.0], ["e", 10.0]]
	terraces = [[Rect2(-150, 62, 300, 58), 5.0]]
	plazas = [[hub, 26.0], [Vector2(-86, 10), 12.0], [Vector2(0, 92), 14.0]]
	_street(gate_pos["PASTURE"], Vector2(0, 62), 9.0)
	_street(Vector2(0, 58), Vector2(0, 92), 8.0)
	_street(Vector2(-140, 10), gate_pos["CANYON"], 8.0)
	_street(Vector2(-86, -70), Vector2(-86, 50), 5.5)
	_street(Vector2(82, -70), Vector2(82, 50), 5.5)
	_street(Vector2(-86, -62), Vector2(82, -62), 5.5)
	_street(Vector2(-86, 44), Vector2(82, 44), 5.0)
	_street(Vector2(-125, 84), Vector2(125, 84), 5.0)
	_street(Vector2(-86, 56), Vector2(-86, 84), 5.0)
	_street(Vector2(-44, -62), Vector2(-44, 44), 4.5)
	_street(Vector2(42, -62), Vector2(42, 44), 4.5)
	_street(Vector2(-140, -62), Vector2(140, -62), 5.0)
	_street(Vector2(122, -62), Vector2(122, 10), 4.5)
	_street(Vector2(-126, -62), Vector2(-126, 44), 4.5)
	walk_points = [Vector2(0, -60), hub]
	reserved = [Vector2(-104, 28), Vector2(-104, -30), Vector2(100, -30), Vector2(-30, -78), Vector2(40, -44), Vector2(-46, -44), Vector2(100, 34), Vector2(40, 60), Vector2(40, 30)]

## Rumah batu pasir beratap datar bertingkat (menggantikan big_house di Urbus).
func big_house(x: float, z: float, rot: float, tint := Color(1, 1, 1), variant := -1) -> Vector2:
	if id != "URBUS":
		return super(x, z, rot, tint, variant)
	var small := variant >= 4
	var y := gy(x, z) - 0.4
	var b := Basis(Vector3.UP, rot)
	var o := b * Vector3(0, 0, 1)
	var wall_c: Color = [Color(0.86, 0.66, 0.46), Color(0.90, 0.74, 0.54), Color(0.80, 0.56, 0.38), Color(0.92, 0.80, 0.64)][rng.randi() % 4]
	var wood := Color(0.40, 0.27, 0.17)
	var bw := 7.0 if small else 9.0
	var d := 6.0 if small else 7.4
	var L := func(lx: float, ly: float, lz: float) -> Vector3:
		return Vector3(x, y, z) + b * Vector3(lx, ly, lz)
	var floors := [[bw, d, 3.8, 0.0, 0.0]]
	if not small:
		floors.append([bw * 0.72, d * 0.8, 3.2, -bw * 0.12, -0.5])
		if rng.randf() < 0.4:
			floors.append([bw * 0.4, d * 0.5, 2.6, -bw * 0.2, -0.8])
	var base := 0.0
	for f in floors:
		skin = "sandstone"
		box(L.call(f[3], base, f[4]), Vector3(f[0], f[2], f[1]), wall_c, rot)
		skin = "plain"
		# tembok pembatas atap
		for s in [-1.0, 1.0]:
			box(L.call(f[3], base + f[2], f[4] + s * (f[1] * 0.5 - 0.15)), Vector3(f[0], 0.55, 0.3), wall_c.darkened(0.12), rot)
			box(L.call(f[3] + s * (f[0] * 0.5 - 0.15), base + f[2], f[4]), Vector3(0.3, 0.55, f[1]), wall_c.darkened(0.12), rot)
		# ujung balok kayu
		var n := int(float(f[0]) / 1.3)
		for i in n:
			box(L.call(f[3] - f[0] * 0.5 + (i + 0.5) * f[0] / n, base + f[2] - 0.65, f[4] + f[1] * 0.5 + 0.2), Vector3(0.22, 0.22, 0.6), wood, rot)
		for s in [-1.0, 1.0]:
			if base > 0.0 or not small:
				window(L.call(f[3] + s * f[0] * 0.28, base + 1.3, f[4] + f[1] * 0.5), o, 0.8, 1.2, rot, wood)
		skin = ""
		base += float(f[2])
	skin = "woodv"
	box(L.call(0, 0.4, d * 0.5 + 0.05), Vector3(1.4, 2.4, 0.14), wood.lightened(0.05), rot)
	skin = "plain"
	box(L.call(0, 2.8, d * 0.5 + 0.1), Vector3(2.0, 0.3, 0.3), wood, rot)
	# tenda kain di atas pintu
	var cloth: Color = [Color(0.76, 0.22, 0.14), Color(0.90, 0.62, 0.20), Color(0.18, 0.45, 0.52)][rng.randi() % 3]
	_prim_batch("box", _unit_box, cloth, Transform3D(b * Basis(Vector3.RIGHT, 0.32) * Basis().scaled(Vector3(3.0, 0.08, 1.9)), L.call(0, 3.1, d * 0.5 + 0.95)))
	for s in [-1.0, 1.0]:
		cyl(L.call(s * 1.35, 0.2, d * 0.5 + 1.75), 0.05, 2.6, wood)
	cyl(L.call(bw * 0.36, 0.3, d * 0.5 + 0.55), 0.32, 0.8, Color(0.62, 0.32, 0.20))
	skin = ""
	w.call("add_solid", [Vector2(x, z), Vector2(bw, d).length() * 0.5, Vector2(bw, d) * 0.5, rot])
	var front: Vector3 = L.call(0, 0, d * 0.5 + 2.2)
	_footpath_to(Vector2(front.x, front.z))
	return Vector2(front.x, front.z)

func _build_urbus() -> void:
	var stone := Color(0.84, 0.62, 0.42)
	var pale := Color(0.94, 0.82, 0.64)
	var gold := Color(0.95, 0.74, 0.28)
	city_walls(stone, Color(0, 0, 0, 0), 10.0, true)
	terrace_edges(stone.darkened(0.08), [])
	# terrace_edges hanya untuk teras utara; teras Urbus di selatan: tepi menghadap utara
	_south_edge(Rect2(-150, 62, 300, 58), 5.0, stone.darkened(0.08), [0.0, -86.0])
	# alun-alun mosaik matahari
	var y := gy(hub.x, hub.y)
	for i in 16:
		var a := i * TAU / 16.0
		var p := Vector3(hub.x + cos(a) * 15.5, y - 0.24, hub.y + sin(a) * 15.5)
		skin = "plain"
		box(p, Vector3(9.0, 0.3, 1.5 if i % 2 == 0 else 0.7), [Color(0.80, 0.28, 0.16), gold][i % 2], -a)
	skin = ""
	fountain(hub.x, hub.y, 6.4, pale)
	var disc := TorusMesh.new()
	disc.inner_radius = 2.0
	disc.outer_radius = 2.5
	var dm := MeshInstance3D.new()
	disc.material = _mat(gold, 0.2, 0.6, 0.6)
	dm.mesh = disc
	dm.position = Vector3(hub.x, y + 8.2, hub.y)
	dm.rotation.x = PI * 0.5
	w.add_child(dm)
	spinners.append([dm, 0.5])
	for i in 8:
		var a := i * TAU / 8.0 + 0.39
		palm(hub.x + cos(a) * 24.0, hub.y + sin(a) * 24.0, 1.3)
		lamp(hub.x + cos(a + 0.39) * 21.0, hub.y + sin(a + 0.39) * 21.0, i % 2 == 0)
	# Istana Banteng di teras selatan: ziggurat bertanduk emas
	var py := gy(0, 108) - 0.5
	for i in 4:
		skin = "sandstone"
		box(Vector3(0, py + i * 7.0, 110), Vector3(48 - i * 9.5, 7.0, 18 - i * 3.4), [Color(0.72, 0.36, 0.24), Color(0.86, 0.60, 0.40), Color(0.72, 0.36, 0.24), pale][i])
		skin = "plain"
		box(Vector3(0, py + i * 7.0 + 6.6, 110), Vector3(48.8 - i * 9.5, 0.6, 18.8 - i * 3.4), gold.darkened(0.15))
		for k in 9 - i * 2:
			window(Vector3((k - (8 - i * 2) * 0.5) * 4.6, py + i * 7.0 + 2.4, 110 - (18 - i * 3.4) * 0.5), Vector3(0, 0, -1), 1.2, 2.4, PI, gold.darkened(0.3))
		skin = ""
	for s in [-1.0, 1.0]:
		cyl(Vector3(s * 19.0, py, 99.0), 1.3, 12.0, pale)
		cyl(Vector3(s * 19.0, py + 12.0, 99.0), 1.8, 0.8, gold)
		_fire(Vector3(s * 19.0, py + 13.2, 99.0), 0.7, true)
		# tanduk raksasa
		for k in 6:
			var t := k / 6.0
			cyl(Vector3(s * (4.0 + sin(t * 1.9) * 7.0), py + 28.4 + t * 9.0, 110), 1.3 * (1.0 - t * 0.85), 1.8, pale)
		banner(s * 12.0, 98.0, Color(0.72, 0.2, 0.12), 8.0)
	skin = "woodv"
	box(Vector3(0, py + 0.3, 100.9), Vector3(5.0, 4.0, 0.4), Color(0.36, 0.22, 0.14))
	skin = ""
	# pasar berkanopi di barat
	for i in 8:
		stall(-106 + (i % 4) * 8.0, 4 + (i / 4) * 10.0, 0.0, [Color(0.80, 0.25, 0.16), Color(0.93, 0.68, 0.24), Color(0.2, 0.5, 0.55), Color(0.55, 0.25, 0.5)][i % 4])
	# bengkel tempa
	var sm := big_house(-104, -30, PI * 0.5, Color(1, 1, 1), 1)
	cyl(Vector3(-113, gy(-113, -30), -36), 1.1, 11.0, Color(0.55, 0.36, 0.27))
	smoke(Vector3(-113, gy(-113, -30) + 11.4, -36))
	_fire(Vector3(-96, gy(-96, -22) + 0.9, -22), 0.6)
	box(Vector3(-96, gy(-96, -22), -22), Vector3(2.4, 0.9, 1.8), Color(1.0, 0.45, 0.1), 0.0, 2.6)
	# arena kecil & kandang banteng
	colosseum(112, 40, 21.0, 17.0, stone)
	paddock(112, -42, 13.0, 10.0)
	# menara jam matahari dan oase
	var oy := gy(-30, -78)
	cyl(Vector3(-30, oy - 0.3, -78), 6.5, 0.6, pale)
	cyl(Vector3(-30, oy + 0.1, -78), 5.8, 0.25, Color(0.2, 0.55, 0.75, 0.9), 0.2)
	for i in 7:
		var a := i * TAU / 7.0
		palm(-30 + cos(a) * 8.4, -78 + sin(a) * 8.4, rng.randf_range(0.9, 1.4))
	solid(-30, -78, 6.6)
	fill_streets(90, Color(1, 1, 1))
	for i in 26:
		var p := Vector2(rng.randf_range(-140, 140), rng.randf_range(-100, 112))
		tree_at("palm", p.x, p.y, rng.randf_range(0.8, 1.3))
	for i in 9:
		banner(-120 + i * 30.0, 58.0, Color(0.72, 0.24, 0.14), 6.0)
	# layanan
	interact(0, 97, "Istana Urbus · Quest Utama", "enter", "hall")
	interact(sm.x, sm.y, "Pandai Besi", "enter", "smith")
	var shop := big_house(-104, 28, PI * 0.5, Color(1, 1, 1), 0)
	interact(shop.x, shop.y, "Pasar · Toko", "enter", "shop")
	interact(hub.x + 10.0, hub.y, "Kristal Teleport", "npc", "", true, {"nid": "ROLE:TELEPORT"})
	interact(112, 18, "Colosseum", "npc", "", true, {"nid": "ROLE:GUARD"})
	interact(98, -42, "Kandang Banteng", "npc", "", true, {"nid": "ROLE:STABLE"})
	var i1 := big_house(-46, -44, PI, Color(1, 1, 1), 2)
	interact(i1.x, i1.y, "Penginapan Mesa", "enter", "inn", true, {"inn": 0})
	var i2 := big_house(100, 34 - 64, -PI * 0.5, Color(1, 1, 1), 3)
	interact(i2.x, i2.y, "Penginapan Angin Gurun", "enter", "inn", true, {"inn": 1})
	var b1 := big_house(40, -44, PI, Color(1, 1, 1), 0)
	interact(b1.x, b1.y, "Kedai Petualang · Tanduk Merah", "enter", "bar")
	var b2 := big_house(40, 30, 0.0, Color(1, 1, 1), 4)
	interact(b2.x, b2.y, "Bar Kecil · Kendi Tanah", "enter", "bar_small")

## Dinding penahan teras yang tepinya menghadap utara (tangga di x tertentu).
func _south_edge(r: Rect2, th: float, c: Color, stairs: Array) -> void:
	var z := r.position.y
	var gaps := stairs.duplicate()
	gaps.sort()
	var cur := r.position.x
	for g in gaps + [r.end.x + 6.0]:
		var e: float = float(g) - 6.0
		if e - cur > 0.5:
			var mid := (cur + e) * 0.5
			var foot := gy(mid, z - 3.5) - 1.0
			box(Vector3(mid, foot, z), Vector3(e - cur, th + 2.2, 1.6), c)
			var n := int((e - cur) / 3.0)
			for i in n:
				var x := cur + (i + 0.5) * (e - cur) / n
				box(Vector3(x, gy(x, z + 2.6), z), Vector3(0.6, 1.1, 0.6), c.lightened(0.1))
			block_low(Rect2(cur, z - 0.8, e - cur, 1.6).grow(0.3), foot + th + 2.2)
		cur = float(g) + 6.0
		if g != r.end.x + 6.0:
			stair_rects.append(Rect2(float(g) - 5.8, z - 5.5, 11.6, 11.0))
			for i in 11:
				var t := i / 11.0
				var zz := z - 3.0 + t * 6.0
				box(Vector3(float(g), gy(float(g), zz) - 0.35, zz), Vector3(11.0, 0.5, 0.9), c.lightened(0.08))

# ===========================================================================
# ARCHOS CITADEL
# ===========================================================================

func _layout_archos() -> void:
	wall_rect = Rect2(-205, -160, 410, 320)
	gate_pos["GLADE"] = Vector2(0, H * 0.5 - 14.0)
	gate_pos["FALLS"] = Vector2(W * 0.5 - 14.0, 40.0)
	gate_pos["MOOR"] = Vector2(-W * 0.5 + 14.0, 40.0)
	wall_gaps = [["s", 0.0], ["e", 40.0], ["w", 40.0]]
	terraces = [[Rect2(-205, -160, 410, 100), 8.0]]
	plazas = [[hub, 30.0], [Vector2(0, -84), 20.0], [Vector2(-130, 40), 13.0], [Vector2(130, 40), 13.0], [Vector2(0, 124), 13.0]]
	waters.append([Rect2(hub.x - RING_OUT - 1.0, hub.y - RING_OUT - 1.0, RING_OUT * 2.0 + 2.0, RING_OUT * 2.0 + 2.0), -1.3])
	# kolam pelabuhan di barat daya
	canals = [Rect2(-190, 104, 78, 40)]
	waters.append([canals[0], -1.3])
	_street(Vector2(0, H * 0.5 - 14.0), Vector2(0, -60), 11.0)
	_street(Vector2(0, -56), Vector2(0, -96), 11.0)
	_street(gate_pos["MOOR"], gate_pos["FALLS"], 9.0)
	_street(Vector2(-130, -48), Vector2(-130, 96), 7.0)
	_street(Vector2(130, -48), Vector2(130, 130), 7.0)
	_street(Vector2(-190, 92), Vector2(190, 92), 7.0)
	_street(Vector2(-190, -44), Vector2(190, -44), 7.0)
	_street(Vector2(-180, -84), Vector2(180, -84), 6.0)
	_street(Vector2(-66, -44), Vector2(-66, 92), 5.0)
	_street(Vector2(66, -44), Vector2(66, 92), 5.0)
	_street(Vector2(-100, -56), Vector2(-100, -84), 6.0)
	_street(Vector2(100, -56), Vector2(100, -84), 6.0)
	var a := RING_IN - 2.5
	var l := RING_OUT - RING_IN + 5.0
	bridges = [[Rect2(-7, hub.y - a - l, 14, l), 0.7], [Rect2(-7, hub.y + a, 14, l), 0.7], [Rect2(hub.x - a - l, 34, l, 12), 0.7], [Rect2(hub.x + a, 34, l, 12), 0.7]]
	walk_points = [hub, Vector2(0, 100)]
	reserved = [Vector2(-160, 12), Vector2(-160, 66), Vector2(-98, 12), Vector2(-98, 68), Vector2(160, 8), Vector2(160, 70), Vector2(98, 12), Vector2(98, 70), Vector2(-36, 116), Vector2(36, 116), Vector2(-160, -24), Vector2(160, -24), Vector2(-40, -26), Vector2(40, -26)]

## Menara bundar putih beratap biru dengan cincin emas.
func _spire(x: float, z: float, r: float, h: float, stone: Color, roof: Color, gold: Color) -> void:
	var y := gy(x, z) - 1.0
	cyl(Vector3(x, y, z), r, h, stone)
	for k in int(h / 7.0):
		cyl(Vector3(x, y + 5.0 + k * 7.0, z), r * 1.06, 0.5, gold)
		for i in 4:
			var a := i * PI * 0.5 + 0.4
			box(Vector3(x + cos(a) * r, y + 6.6 + k * 7.0, z + sin(a) * r), Vector3(0.18, 1.9, 0.8), Color(0.32, 0.42, 0.55), -a)
	cyl(Vector3(x, y + h, z), r * 1.2, 1.0, stone.darkened(0.06))
	cone(Vector3(x, y + h + 1.0, z), r * 1.3, r * 3.6, roof)
	cyl(Vector3(x, y + h + r * 3.5, z), 0.12, 2.6, gold, 1.0)

func _build_archos() -> void:
	var stone := Color(0.90, 0.89, 0.87)
	var roof := Color(0.18, 0.32, 0.60)
	var gold := Color(0.95, 0.76, 0.30)
	city_walls(stone, roof, 11.0)
	terrace_edges(stone.darkened(0.08), [Vector2(0, -60), Vector2(-100, -60), Vector2(100, -60)])
	# --- Alun-alun Agung: kanal melingkar, air mancur langit, menara teleport
	for i in 72:
		var a := i * TAU / 72.0
		for q in [[RING_IN - 0.6, 1.0], [RING_OUT + 0.6, 1.0]]:
			var p := hub + Vector2(cos(a), sin(a)) * float(q[0])
			if on_bridge_line(p):
				continue
			box(Vector3(p.x, -1.8, p.y), Vector3(3.8, 2.9, 1.0), stone.darkened(0.08), -a + PI * 0.5)
	_bridge_decks(stone)
	fountain(hub.x, hub.y, 9.0, stone, true)
	for i in 12:
		var a := i * TAU / 12.0 + 0.26
		var p := hub + Vector2(cos(a), sin(a)) * 26.5
		if i % 2 == 0:
			lamp(p.x, p.y, i % 4 == 0)
		else:
			banner(p.x, p.y, Color(0.16, 0.30, 0.66), 7.0)
	for i in 16:
		var a := i * TAU / 16.0 + 0.1
		cherry(hub.x + cos(a) * 49.0, hub.y + sin(a) * 49.0, 1.1)
	# --- Istana Kerajaan di teras utara
	var cy := gy(0, -128) - 1.0
	skin = "marble"
	box(Vector3(0, cy, -132), Vector3(62, 20, 26), stone)
	box(Vector3(0, cy, -116), Vector3(30, 14, 10), stone)
	skin = ""
	gable(Vector3(0, cy + 20.0, -132), Basis(), 62.0, 26.0, 12.0, stone, roof, gold)
	gable(Vector3(0, cy + 14.0, -116), Basis(Vector3.UP, PI * 0.5), 10.0, 30.0, 8.0, stone, roof, gold)
	for q in [[-31.0, -119.0, 4.4, 34.0], [31.0, -119.0, 4.4, 34.0], [-31.0, -146.0, 3.6, 30.0], [31.0, -146.0, 3.6, 30.0], [-15.0, -112.0, 2.6, 24.0], [15.0, -112.0, 2.6, 24.0], [0.0, -140.0, 6.0, 52.0], [-50.0, -128.0, 3.2, 22.0], [50.0, -128.0, 3.2, 22.0]]:
		_spire(q[0], q[1], q[2], q[3], stone, roof, gold)
	for s in [-1.0, 1.0]:
		for i in 4:
			window(Vector3(s * (6.0 + i * 6.4 + (9.0 if i > 0 else 0.0)), cy + 7.0, -119.0 + (8.0 if i == 0 else 0.0)), Vector3(0, 0, 1), 2.0, 5.0, 0.0, gold)
		# air terjun kerajaan di kedua sisi
		var wx: float = s * 78.0
		var by := {"rock_a": [], "rock_b": [], "rock_c": []}
		for i in 7:
			for lv in 3:
				var sc := rng.randf_range(4.0, 5.2)
				by[["rock_a", "rock_b", "rock_c"][(i + lv) % 3]].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(sc, sc, sc)), Vector3(wx + (i - 3) * 4.6, gy(wx, -146) - 1.0 + lv * 5.4 - (1.4 if i == 3 and lv == 2 else 0.0), -148 - lv * 1.6)))
			solid(wx + (i - 3) * 4.6, -148, 4.4)
		w.call("_place_rocks", by)
		waterfall(wx, -143.4, 5.0, gy(wx, -146) + 14.0, gy(wx, -140) - 0.2)
		cyl(Vector3(wx, gy(wx, -138) - 0.2, -137.0), 8.0, 0.5, stone.darkened(0.1))
		cyl(Vector3(wx, gy(wx, -138) + 0.12, -137.0), 7.3, 0.25, Color(0.25, 0.60, 0.85, 0.9), 0.25)
		solid(wx, -137, 8.0)
	skin = "woodv"
	box(Vector3(0, cy + 0.9, -110.9), Vector3(6.0, 7.0, 0.4), Color(0.34, 0.20, 0.13))
	skin = "plain"
	box(Vector3(0, cy + 0.9, -110.8), Vector3(7.0, 7.6, 0.25), gold.darkened(0.1))
	skin = ""
	for i in 10:
		var x := -90.0 + i * 20.0
		if absf(x) > 12.0:
			banner(x, -66.0, Color(0.16, 0.30, 0.66), 8.0)
		cypress(-186.0 + i * 41.0, -72.0, 1.2)
	# Guild Citadel & Hall of Champions
	for q in [[-150.0, -122.0, Color(0.40, 0.18, 0.20)], [150.0, -122.0, Color(0.20, 0.36, 0.30)]]:
		var gx: float = q[0]
		var y := gy(gx, q[1]) - 1.0
		skin = "ashlar"
		box(Vector3(gx, y, q[1]), Vector3(34, 13, 20), stone.darkened(0.12))
		skin = ""
		gable(Vector3(gx, y + 13.0, q[1]), Basis(), 34.0, 20.0, 9.0, stone.darkened(0.12), q[2], gold)
		for s in [-1.0, 1.0]:
			_spire(gx + s * 17.0, float(q[1]) + 9.0, 2.6, 19.0, stone.darkened(0.06), q[2], gold)
			for i in 2:
				window(Vector3(gx + s * (5.0 + i * 5.5), y + 5.0, float(q[1]) + 10.0), Vector3(0, 0, 1), 1.8, 3.6, 0.0, gold)
		skin = "woodv"
		box(Vector3(gx, y + 0.9, float(q[1]) + 10.05), Vector3(4.0, 5.0, 0.3), Color(0.34, 0.20, 0.13))
		skin = ""
	# --- Distrik Niaga (barat): bank berkubah, balai lelang bermenara jam, pasar, bengkel
	var by2 := gy(-160, 12) - 0.5
	skin = "marble"
	box(Vector3(-160, by2, 8), Vector3(20, 9, 16), stone)
	skin = ""
	for i in 5:
		cyl(Vector3(-168.0 + i * 4.0, by2, 17.4), 0.7, 8.4, stone)
	box(Vector3(-160, by2 + 8.4, 16.6), Vector3(21, 1.2, 4.4), stone.darkened(0.05))
	sph(Vector3(-160, by2 + 9.0, 8), Vector3(7.0, 6.0, 7.0), gold.darkened(0.05))
	var ay := gy(-160, 68) - 0.5
	skin = "brick"
	box(Vector3(-160, ay, 70), Vector3(22, 10, 13), Color(0.66, 0.40, 0.32))
	skin = ""
	gable(Vector3(-160, ay + 10.0, 70), Basis(), 22.0, 13.0, 6.5, Color(0.80, 0.72, 0.62), roof, Color(0.35, 0.24, 0.16))
	box(Vector3(-172, ay, 66), Vector3(5.0, 22.0, 5.0), Color(0.70, 0.46, 0.38))
	_pyramid(Vector3(-172, ay + 22.0, 66), Basis(), Vector3(6.4, 7.0, 6.4), roof)
	for s in [-1.0, 1.0]:
		cyl(Vector3(-172 + s * 0.0, ay + 17.0, 66), 0.01, 0.01, gold)
		sph(Vector3(-172, ay + 18.6, 66 + s * 2.5), Vector3(1.7, 1.7, 0.12), Color(0.98, 0.95, 0.86), 0.5)
	for i in 12:
		stall(-118 + (i % 4) * 8.6, 60 + (i / 4) * 9.0, 0.0, [Color(0.82, 0.24, 0.20), Color(0.95, 0.80, 0.30), Color(0.22, 0.46, 0.80), Color(0.30, 0.62, 0.36)][i % 4])
	# --- Distrik Arcane & Iman (timur): Menara Akademi, Kuil Cahaya, kristal melayang
	_spire(160, 6, 8.0, 46.0, Color(0.80, 0.80, 0.90), Color(0.34, 0.20, 0.58), gold)
	for i in 3:
		var a := i * TAU / 3.0 + 0.5
		_spire(160 + cos(a) * 13.0, 6 + sin(a) * 13.0, 2.6, 22.0 + i * 5.0, Color(0.80, 0.80, 0.90), Color(0.34, 0.20, 0.58), gold)
	for i in 5:
		var a := i * TAU / 5.0
		var pm := PrismMesh.new()
		pm.size = Vector3(1.6, 4.0, 1.6)
		pm.material = _mat(Color(0.65, 0.45, 1.0, 0.9), 0.1, 2.0)
		var mi := MeshInstance3D.new()
		mi.mesh = pm
		mi.position = Vector3(160 + cos(a) * 20.0, gy(160, 6) + 16.0 + (i % 2) * 4.0, 6 + sin(a) * 20.0)
		w.add_child(mi)
		spinners.append([mi, 0.8])
	var ty := gy(160, 70) - 0.5
	skin = "marble"
	box(Vector3(160, ty, 72), Vector3(26, 1.6, 20), stone.lightened(0.05))
	box(Vector3(160, ty + 1.6, 74), Vector3(16, 9.0, 12), Color(0.95, 0.94, 0.90))
	skin = ""
	for i in 6:
		for s in [-1.0, 1.0]:
			cyl(Vector3(149.5 + i * 4.2, ty + 1.6, 72 + s * 8.6), 0.75, 8.6, Color(0.96, 0.95, 0.92))
	box(Vector3(160, ty + 10.2, 72), Vector3(25, 1.3, 19.4), stone)
	gable(Vector3(160, ty + 11.5, 72), Basis(Vector3.UP, PI * 0.5), 19.4, 25.0, 6.0, stone, Color(0.92, 0.78, 0.42), gold)
	# --- Pelabuhan & dermaga kapal udara (barat daya)
	var hr: Rect2 = canals[0]
	for e in [[Vector3(hr.get_center().x, -1.8, hr.position.y - 0.5), Vector3(hr.size.x, 2.9, 1.0)], [Vector3(hr.end.x + 0.5, -1.8, hr.get_center().y), Vector3(1.0, 2.9, hr.size.y)], [Vector3(hr.position.x - 0.5, -1.8, hr.get_center().y), Vector3(1.0, 2.9, hr.size.y)], [Vector3(hr.get_center().x, -1.8, hr.end.y + 0.5), Vector3(hr.size.x, 2.9, 1.0)]]:
		box(e[0], e[1], stone.darkened(0.1))
	boat(-166, 126, 0.4, 0.9, Color(0.90, 0.92, 0.98))
	boat(-134, 122, -0.7, 0.7, Color(0.80, 0.30, 0.24))
	_airship(Vector3(-100, 34, 130), 26.0, 0.10)
	_airship(Vector3(60, 62, -40), 120.0, 0.05)
	# --- Lapangan latihan & gerbang agung (selatan)
	for i in 5:
		var p := Vector2(116 + (i % 3) * 8.0, 118 + (i / 3) * 9.0)
		var yy := gy(p.x, p.y)
		cyl(Vector3(p.x, yy, p.y), 0.14, 1.9, Color(0.45, 0.31, 0.2))
		box(Vector3(p.x, yy + 1.2, p.y), Vector3(1.4, 0.16, 0.16), Color(0.45, 0.31, 0.2))
		sph(Vector3(p.x, yy + 2.1, p.y), Vector3(0.3, 0.34, 0.3), Color(0.80, 0.66, 0.42))
		solid(p.x, p.y, 0.5)
	colosseum(150, 128, 24.0, 19.0, stone.darkened(0.06))
	fill_streets(66, Color(1.05, 1.05, 1.08))
	var tp := []
	for i in 60:
		tp.append(Vector2(rng.randf_range(-195, 195), rng.randf_range(-50, 150)))
	trees(tp, 5.5, 8.5)
	# --- layanan
	interact(0, -104, "Istana Kerajaan · Quest Utama", "enter", "church")
	interact(-150, -108, "Guild Citadel", "enter", "hall")
	interact(hub.x + 13.0, hub.y, "Kristal Teleport", "npc", "", true, {"nid": "ROLE:TELEPORT"})
	interact(-160, 23, "Bank Aincrad", "npc", "", true, {"nid": "ROLE:BANK"})
	interact(160, 58, "Kuil Cahaya", "npc", "", true, {"nid": "ROLE:TEMPLE"})
	interact(150, 105, "Colosseum", "npc", "", true, {"nid": "ROLE:GUARD"})
	interact(-112, 100, "Dermaga Kapal Udara", "npc", "", true, {"nid": "ROLE:AIRSHIP"})
	var s1 := big_house(-98, 12, PI * 0.5, Color(1, 1, 1), 1)
	interact(s1.x, s1.y, "Pandai Besi", "enter", "smith")
	var s2 := big_house(-160, -24, PI, Color(1, 1, 1), 3)
	interact(s2.x, s2.y, "Pasar · Toko", "enter", "shop")
	var i1 := big_house(36, 116, PI, Color(1, 1, 1), 2)
	interact(i1.x, i1.y, "Penginapan Mahkota", "enter", "inn", true, {"inn": 0})
	var i2 := big_house(98, 12, -PI * 0.5, Color(1, 1, 1), 0)
	interact(i2.x, i2.y, "Penginapan Bintang Arcane", "enter", "inn", true, {"inn": 1})
	var b1 := big_house(-36, 116, PI, Color(1, 1, 1), 3)
	interact(b1.x, b1.y, "Bar Besar · Naga Langit", "enter", "bar")
	var b2 := big_house(40, -26, PI, Color(1, 1, 1), 4)
	interact(b2.x, b2.y, "Bar Kecil · Cawan Perak", "enter", "bar_small")

func on_bridge_line(p: Vector2) -> bool:
	for br in bridges:
		if (br[0] as Rect2).grow(0.8).has_point(p):
			return true
	return false

## Kapal udara: lambung kapal di bawah balon bergaris, berputar pelan di langit.
func _airship(c: Vector3, radius: float, speed: float) -> void:
	var root := Node3D.new()
	root.set_meta("solid", true)
	w.add_child(root)
	var bal := SphereMesh.new()
	bal.radius = 4.2
	bal.height = 8.4
	bal.material = _mat(Color(0.90, 0.88, 0.82), 0.8)
	var bm := MeshInstance3D.new()
	bm.mesh = bal
	bm.scale = Vector3(1.0, 0.95, 2.5)
	bm.position.y = 8.5
	root.add_child(bm)
	for i in 5:
		var tm := TorusMesh.new()
		var r := 4.25 * sqrt(maxf(0.05, 1.0 - pow((i - 2) / 2.9, 2.0)))
		tm.inner_radius = r - 0.12
		tm.outer_radius = r + 0.16
		tm.material = _mat(Color(0.16, 0.30, 0.66) if i % 2 == 0 else Color(0.95, 0.76, 0.3), 0.5)
		var t := MeshInstance3D.new()
		t.mesh = tm
		t.rotation.x = PI * 0.5
		t.position = Vector3(0, 8.5, (i - 2) * 3.6)
		root.add_child(t)
	var hull := MeshInstance3D.new()
	hull.mesh = _hull(13.0, 3.6, 2.4)
	hull.position.y = 1.0
	root.add_child(hull)
	for s in [-1.0, 1.0]:
		for z in [-4.0, 0.0, 4.0]:
			rope(Vector3(s * 1.5, 2.0, z), Vector3(s * 2.8, 6.6, z * 1.2), 0.05, Color(0.5, 0.4, 0.28), root)
	flyers.append({"node": root, "c": c, "r": radius, "speed": speed, "t": rng.randf() * TAU, "wings": []})
