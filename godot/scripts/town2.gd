extends "res://scripts/town.gd"
## Kota Floor 2-5: Medang (kota batu pasir di dalam meja batu raksasa) Wilwatikta
## (kota besar dengan kanal melingkar, istana di teras utara, distrik niaga, arcane, dan pelabuhan),
## Sriwijaya (kota kanal di atas pulau dengan gondola yang bisa dinaiki),
## dan Tambora (kerajaan bertembok bata yang bangkit dari abu, dengan sungai lahar dan candi agung).

const Nusa = preload("res://scripts/nusa.gd")
const Biomes = preload("res://scripts/biomes.gd")

const RING_IN := 34.0       # kanal melingkar Wilwatikta: jari-jari dalam & luar
const RING_OUT := 42.0

func _custom() -> bool:
	return true

func _data() -> Dictionary:
	if id == "TAMBORA":
		return {"W": 480.0, "H": 400.0, "hub": Vector2(0, 40)}
	if id == "TIDEWATER":
		return {"W": 480.0, "H": 380.0, "hub": Vector2(0, 20)}
	if id == "ARCHOS":
		return {"W": 560.0, "H": 420.0, "hub": Vector2(0, 40)}
	return {"W": 430.0, "H": 330.0, "hub": Vector2(0, 6)}

func _layout_custom() -> void:
	if id == "TAMBORA":
		_layout_tambora()
	elif id == "TIDEWATER":
		_layout_tide()
	elif id == "ARCHOS":
		_layout_archos()
	else:
		_layout_urbus()

func _build_custom() -> void:
	if id == "TAMBORA":
		_build_tambora()
	elif id == "TIDEWATER":
		_build_tide()
	elif id == "ARCHOS":
		_build_archos()
	else:
		_build_urbus()

func palette() -> Dictionary:
	if id == "TAMBORA":
		return {"top": Color(0.36, 0.42, 0.56), "hor": Color(0.98, 0.72, 0.50), "sun": Color(1.0, 0.82, 0.58), "fog": Color(0.78, 0.62, 0.52), "fogd": 0.0032,
			"ga": Color(0.40, 0.38, 0.34), "gb": Color(0.54, 0.50, 0.44), "dirt": Color(0.50, 0.43, 0.38), "rock": Color(0.36, 0.33, 0.33), "sand": Color(0.60, 0.55, 0.50),
			"ta": Color(0.34, 0.38, 0.18), "tb": Color(0.54, 0.54, 0.26)}
	if id == "TIDEWATER":
		return {"top": Color(0.18, 0.50, 0.92), "hor": Color(0.80, 0.93, 0.96), "sun": Color(1.0, 0.93, 0.80), "fog": Color(0.78, 0.90, 0.95), "fogd": 0.0025,
			"ga": Color(0.34, 0.56, 0.26), "gb": Color(0.50, 0.68, 0.34), "dirt": Color(0.80, 0.74, 0.64), "rock": Color(0.72, 0.68, 0.62), "sand": Color(0.94, 0.86, 0.68)}
	if id == "ARCHOS":
		return {"top": Color(0.24, 0.52, 0.94), "hor": Color(0.86, 0.90, 0.92), "sun": Color(1.0, 0.95, 0.84), "fog": Color(0.84, 0.90, 0.95), "fogd": 0.0025,
			"ga": Color(0.30, 0.56, 0.22), "gb": Color(0.46, 0.66, 0.28), "dirt": Color(0.76, 0.73, 0.68), "rock": Color(0.70, 0.70, 0.72), "sand": Color(0.84, 0.78, 0.6)}
	return {"top": Color(0.28, 0.52, 0.88), "hor": Color(1.0, 0.84, 0.64), "sun": Color(1.0, 0.88, 0.70), "fog": Color(0.96, 0.80, 0.62), "fogd": 0.0035,
		"ga": Color(0.80, 0.60, 0.38), "gb": Color(0.90, 0.72, 0.46), "dirt": Color(0.80, 0.60, 0.42), "rock": Color(0.80, 0.44, 0.28), "sand": Color(0.90, 0.72, 0.50), "ground": "sand",
		"ta": Color(0.50, 0.50, 0.20), "tb": Color(0.72, 0.62, 0.28)}

func cobble() -> Color:
	if id == "TAMBORA":
		return Color(0.60, 0.55, 0.51)
	if id == "TIDEWATER":
		return Color(0.90, 0.83, 0.74)
	return Color(0.84, 0.82, 0.80) if id == "ARCHOS" else Color(0.88, 0.70, 0.50)

func _banner_color() -> Color:
	if id == "TAMBORA":
		return Color(0.66, 0.12, 0.10)
	if id == "TIDEWATER":
		return Color(0.08, 0.50, 0.58)
	return Color(0.16, 0.30, 0.66) if id == "ARCHOS" else Color(0.72, 0.24, 0.14)

func _roof_color() -> Color:
	if id == "TAMBORA":
		return Nusa.TERRA
	if id == "TIDEWATER":
		return Color(0.80, 0.42, 0.26)
	return Color(0.20, 0.34, 0.58) if id == "ARCHOS" else Color(0.70, 0.36, 0.22)

func _base_color() -> Color:
	if id == "TAMBORA":
		return Nusa.ANDESITE
	if id == "TIDEWATER":
		return Color(0.88, 0.82, 0.74)
	return Color(0.88, 0.87, 0.85) if id == "ARCHOS" else Color(0.86, 0.68, 0.48)

func _city_tree_kind() -> String:
	if id == "TAMBORA":
		return ["willow", "acacia", "palm", "dead"][rng.randi() % 4]
	if id == "TIDEWATER":
		return ["cypress", "oak", "palm", "cherry"][rng.randi() % 4]
	if id == "ARCHOS":
		return ["oak", "birch", "cherry", "oak"][rng.randi() % 4]
	return "palm" if rng.randf() < 0.75 else "acacia"

func _shape(p: Vector2, h: float) -> float:
	if id == "TIDEWATER":
		# pulau datar di tengah laut, jalan tembok ke tiga gerbang, dan pulau mercusuar
		var land := 1.0 - smoothstep(0.0, 1.6, _rect_dist(p, ISLE))
		for c in CAUSEWAYS:
			land = maxf(land, 1.0 - smoothstep(0.0, 2.0, _rect_dist(p, c)))
		for g in gate_pos:
			land = maxf(land, 1.0 - smoothstep(12.0, 16.0, p.distance_to(gate_pos[g])))
		for q in ISLETS:
			land = maxf(land, 1.0 - smoothstep(9.0, 15.0, p.distance_to(q)))
		return lerpf(-5.0, h * 0.25, land)
	if id == "URBUS":
		# dinding meja batu mengelilingi kota, terbuka di koridor gerbang
		var d := _rect_dist(p, Rect2(-160, -118, 320, 250))
		var cliff := smoothstep(4.0, 11.0, d) * (24.0 + _noise.get_noise_2d(p.x * 2.0, p.y * 2.0) * 14.0)
		if absf(p.x) < 200.0 and p.y < 0.0:
			cliff *= smoothstep(10.0, 18.0, absf(p.x))
		if p.x > 0.0:
			cliff *= smoothstep(10.0, 18.0, absf(p.y - 10.0))
		return h + cliff
	# Wilwatikta: kanal melingkar mengitari Alun-alun Agung
	var r := p.distance_to(hub)
	var ring := smoothstep(RING_IN - 1.2, RING_IN, r) * (1.0 - smoothstep(RING_OUT, RING_OUT + 1.2, r))
	return lerpf(h, -3.6, ring)

# ===========================================================================
# URBUS
# ===========================================================================

func _layout_urbus() -> void:
	bare = true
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

## Rumah batu pasir beratap datar bertingkat (menggantikan big_house di Medang).
func big_house(x: float, z: float, rot: float, tint := Color(1, 1, 1), variant := -1) -> Vector2:
	if id == "TAMBORA":
		if variant < 0:
			variant = rng.randi() % 6
		return Nusa.house(self, x, z, rot, rng.randi() % 3 if variant >= 4 else variant % 2, variant < 4, rng)
	if id == "TIDEWATER":
		# rumah pastel kota kanal
		tint = [Color(1.30, 0.62, 0.52), Color(1.30, 0.98, 0.45), Color(0.62, 0.95, 1.25), Color(1.25, 0.72, 0.90), Color(0.70, 1.15, 0.85), Color(1.2, 1.15, 1.05)][rng.randi() % 6]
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
	# terrace_edges hanya untuk teras utara; teras Medang di selatan: tepi menghadap utara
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
	interact(0, 97, "Istana Medang · Raja Balitung", "enter", "palace")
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
	interact(0, -104, "Istana Wilwatikta · Raja Hayam Wuruk", "enter", "palace")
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

# ===========================================================================
# TIDEWATER
# ===========================================================================

const ISLE := Rect2(-185, -140, 370, 280)
const CAUSEWAYS := [Rect2(-7, 130, 14, 60), Rect2(-240, 13, 60, 14), Rect2(180, 13, 60, 14)]
const ISLETS := [Vector2(206, 146), Vector2(-208, -146), Vector2(-206, 128)]
const SEA := -1.3
const CANAL_X := [-131.0, -61.0, 61.0, 131.0]
const CANAL_Z := [-37.0, 90.0]
## Dermaga gondola: [nama, titik di darat, jalur kanal (x, z), titik perahu]
const DOCKS := [
	["Alun-alun Pasang", Vector2(50.5, 34), Vector2(61, 34), Vector2(56.2, 34)],
	["Istana Pasang", Vector2(-50.5, -60), Vector2(-61, -60), Vector2(-56.2, -60)],
	["Pasar Terapung", Vector2(16, 80.5), Vector2(16, 90), Vector2(16, 86.2)],
	["Dermaga Barat", Vector2(-122.5, 36), Vector2(-131, 36), Vector2(-127.6, 36)],
	["Colosseum Laut", Vector2(122.5, -88), Vector2(131, -88), Vector2(127.6, -88)],
]
var gondolas: Array = []     # {node, pts, i, speed}

func _layout_tide() -> void:
	gate_pos["REEF"] = Vector2(0, H * 0.5 - 16.0)
	gate_pos["LAGOON"] = Vector2(-W * 0.5 + 16.0, 20.0)
	gate_pos["WRECK"] = Vector2(W * 0.5 - 16.0, 20.0)
	sea_all = true
	inner_rect = Rect2(-174, -130, 348, 260)
	waters.append([Rect2(-W * 0.5, -H * 0.5, W, H), SEA])
	canals = [Rect2(-68, -146, 14, 292), Rect2(54, -146, 14, 292), Rect2(-136, -146, 10, 292), Rect2(126, -146, 10, 292), Rect2(-191, -44, 382, 14), Rect2(-191, 84, 382, 12)]
	plazas = [[hub, 27.0], [Vector2(0, -76), 19.0], [Vector2(-97, 20), 10.0], [Vector2(97, 20), 10.0], [Vector2(156, -84), 8.0]]
	_street(gate_pos["REEF"], Vector2(0, -100), 9.0)
	_street(gate_pos["LAGOON"], gate_pos["WRECK"], 8.0)
	_street(Vector2(-97, -122), Vector2(-97, 128), 6.5)
	_street(Vector2(97, -122), Vector2(97, 128), 6.5)
	_street(Vector2(-160, -122), Vector2(-160, 128), 5.5)
	_street(Vector2(160, -72), Vector2(160, 128), 5.5)
	_street(Vector2(-174, -72), Vector2(174, -72), 6.5)
	_street(Vector2(-174, 58), Vector2(-74, 58), 5.0)
	_street(Vector2(74, 58), Vector2(174, 58), 5.0)
	_street(Vector2(-174, 114), Vector2(174, 114), 5.5)
	_street(Vector2(0, 62), Vector2(-46, 62), 5.0)
	_street(Vector2(0, 62), Vector2(46, 62), 5.0)
	for d in DOCKS:
		var a: Vector2 = d[1]
		_street(a, a + (a - (d[2] as Vector2)).normalized() * 7.0, 3.0)
	# jembatan lengkung di setiap persilangan jalan dan kanal
	for st in streets:
		var a: Vector2 = st[0]
		var b: Vector2 = st[1]
		var hw: float = float(st[2]) + 0.6
		for c in canals:
			var r: Rect2 = c
			if absf(a.y - b.y) < 0.1 and r.size.y > r.size.x:
				if minf(a.x, b.x) < r.position.x - 3.0 and maxf(a.x, b.x) > r.end.x + 3.0:
					bridges.append([Rect2(r.position.x - 4.0, a.y - hw, r.size.x + 8.0, hw * 2.0), 0.05, 2.1, "x"])
			elif absf(a.x - b.x) < 0.1 and r.size.x > r.size.y:
				if minf(a.y, b.y) < r.position.y - 3.0 and maxf(a.y, b.y) > r.end.y + 3.0:
					bridges.append([Rect2(a.x - hw, r.position.y - 4.0, hw * 2.0, r.size.y + 8.0), 0.05, 2.1, "z"])
	walk_points = [hub, Vector2(0, 100)]
	reserved = [Vector2(-32, 70), Vector2(32, 72), Vector2(26, -56), Vector2(-28, -56), Vector2(-112, -8), Vector2(-112, 44), Vector2(112, -8), Vector2(112, 44), Vector2(-80, 72), Vector2(80, 72), Vector2(-144, 4), Vector2(144, 4), Vector2(156, -108), Vector2(-150, -104), Vector2(36, 114), Vector2(-36, 114)]

## Jembatan batu melengkung; tinggi pijakan dihitung sama di world.height_at.
func _arch(br: Array, c: Color) -> void:
	var r: Rect2 = br[0]
	var along_x: bool = br[3] == "x"
	var L: float = r.size.x if along_x else r.size.y
	var wd: float = r.size.y if along_x else r.size.x
	var m := r.get_center()
	var n := 14
	for i in n:
		var u0 := float(i) / n
		var u1 := float(i + 1) / n
		var y0 := float(br[1]) + float(br[2]) * sin(PI * u0)
		var y1 := float(br[1]) + float(br[2]) * sin(PI * u1)
		var at := (u0 + u1) * 0.5 * L - L * 0.5
		var ang := atan2(y1 - y0, L / n)
		var sl := L / n / cos(ang) + 0.08
		var ym := (y0 + y1) * 0.5
		var b := Basis(Vector3(0, 0, 1), ang) if along_x else Basis(Vector3(1, 0, 0), -ang)
		var add := func(side: float, y: float, w2: float, h2: float, col: Color) -> void:
			var o := Vector3(m.x + at, y, m.y + side) if along_x else Vector3(m.x + side, y, m.y + at)
			var sz := Vector3(sl, h2, w2) if along_x else Vector3(w2, h2, sl)
			_prim_batch("box", _unit_box, col, Transform3D(b * Basis().scaled(sz), o + Vector3(0, h2 * 0.5, 0)))
		add.call(0.0, ym - 0.5, wd, 0.5, c)
		for s in [-1.0, 1.0]:
			add.call(s * (wd * 0.5 - 0.2), ym - 0.75, 0.42, 1.65, c.lightened(0.05))
			skin = "plain"
			add.call(s * (wd * 0.5 - 0.2), ym + 0.9, 0.6, 0.14, c.lightened(0.18))
			skin = ""
	for s in [-1.0, 1.0]:
		for e in [-1.0, 1.0]:
			var p := m + (Vector2(e * (L * 0.5 - 0.3), s * (wd * 0.5 - 0.2)) if along_x else Vector2(s * (wd * 0.5 - 0.2), e * (L * 0.5 - 0.3)))
			box(Vector3(p.x, -0.3, p.y), Vector3(0.7, 1.9, 0.7), c.lightened(0.05))
			sph(Vector3(p.x, 1.85, p.y), Vector3(0.34, 0.34, 0.34), c.lightened(0.18))

## Tembok dermaga sepanjang satu garis, terputus di jembatan, kanal lain, dan jalan tembok.
func _quay(strip: Rect2, c: Color) -> void:
	var along_x := strip.size.x > strip.size.y
	var lo: float = strip.position.x if along_x else strip.position.y
	var hi: float = strip.end.x if along_x else strip.end.y
	var cuts := []
	for q in canals:
		cuts.append(q)
	for q in CAUSEWAYS:
		cuts.append((q as Rect2).grow(-1.5))
	for q in bridges:
		cuts.append((q[0] as Rect2).grow(-0.4))
	var iv := []
	for q in cuts:
		var r: Rect2 = q
		if r.intersects(strip):
			iv.append(Vector2(r.position.x, r.end.x) if along_x else Vector2(r.position.y, r.end.y))
	iv.sort_custom(func(a: Vector2, b: Vector2) -> bool: return a.x < b.x)
	iv.append(Vector2(hi, hi))
	var cur := lo
	for v in iv:
		var e: float = minf(v.x, hi)
		if e - cur > 0.4:
			var m := (cur + e) * 0.5
			var ln := e - cur
			var sc := strip.get_center()
			if along_x:
				box(Vector3(m, -3.4, sc.y), Vector3(ln, 3.7, 1.3), c)
				block(Rect2(cur, strip.position.y, ln, strip.size.y))
			else:
				box(Vector3(sc.x, -3.4, m), Vector3(1.3, 3.7, ln), c)
				block(Rect2(strip.position.x, cur, strip.size.x, ln))
			# tiang tambat
			for k in int(ln / 9.0):
				var t := cur + 4.5 + k * 9.0
				var p := Vector2(t, sc.y) if along_x else Vector2(sc.x, t)
				cyl(Vector3(p.x, 0.2, p.y), 0.16, 0.7, Color(0.20, 0.22, 0.26))
				sph(Vector3(p.x, 0.95, p.y), Vector3(0.24, 0.16, 0.24), Color(0.20, 0.22, 0.26))
		cur = maxf(cur, v.y)

## Gondola hitam bertepi emas: haluan tinggi bergerigi, bangku merah.
func gondola_node() -> Node3D:
	var root := Node3D.new()
	root.set_meta("solid", true)
	w.add_child(root)
	var hm := MeshInstance3D.new()
	hm.mesh = _hull(9.0, 1.7, 0.7)
	hm.position.y = 0.05
	hm.set_surface_override_material(0, _mat(Color(0.06, 0.07, 0.10), 0.25))
	hm.set_surface_override_material(1, _mat(Color(0.36, 0.22, 0.13), 0.7))
	root.add_child(hm)
	var gold := _mat(Color(0.95, 0.76, 0.30), 0.3, 0.15, 0.7)
	var red := _mat(Color(0.70, 0.10, 0.14), 0.8)
	var add := func(size: Vector3, at: Vector3, m: Material, rx := 0.0) -> void:
		var bm := BoxMesh.new()
		bm.size = size
		bm.material = m
		var mi := MeshInstance3D.new()
		mi.mesh = bm
		mi.position = at
		mi.rotation.x = rx
		root.add_child(mi)
	add.call(Vector3(0.07, 1.7, 0.30), Vector3(0, 2.1, 4.35), gold, 0.18)
	for i in 5:
		add.call(Vector3(0.06, 0.12, 0.42), Vector3(0, 1.55 + i * 0.27, 4.55 + i * 0.05), gold)
	add.call(Vector3(1.05, 0.30, 0.70), Vector3(0, 0.40, -0.55), red)
	add.call(Vector3(1.05, 0.62, 0.14), Vector3(0, 0.72, -0.95), red, -0.2)
	add.call(Vector3(1.10, 0.08, 0.18), Vector3(0, 1.05, -1.02), gold, -0.2)
	add.call(Vector3(0.95, 0.24, 0.45), Vector3(0, 0.36, 1.1), red)
	# pendayung di buritan
	var pp: Dictionary = People.load_person("gondolier %d" % (gondolas.size() * 7 + rng.randi() % 5), "Rogue", ["1H_Sword", "2H_Sword", "1H_Sword_Offhand", "1H_Crossbow", "2H_Crossbow", "Knife", "Knife_Offhand", "Throwable"], 1.75)
	if pp["root"] != null:
		var pr: Node3D = pp["root"]
		pr.position = Vector3(0, 0.62, -2.9)
		root.add_child(pr)
		Chars.play_any(pp["anim"], ["Idle"])
	var oar := MeshInstance3D.new()
	var om := CylinderMesh.new()
	om.top_radius = 0.035
	om.bottom_radius = 0.05
	om.height = 4.6
	om.material = _mat(Color(0.62, 0.45, 0.27))
	oar.mesh = om
	oar.position = Vector3(0.62, 0.7, -2.7)
	oar.rotation = Vector3(0.5, 0, 0.42)
	root.add_child(oar)
	root.set_meta("oar", oar)
	return root

## Jalur kanal antar dermaga (indeks DOCKS): titik-titik di air.
func gondola_path(from: int, to: int) -> PackedVector2Array:
	var g := AStar2D.new()
	var ids := {}
	var put := func(p: Vector2) -> int:
		if not ids.has(p):
			ids[p] = ids.size()
			g.add_point(ids[p], p)
		return ids[p]
	var lines := []
	for x in CANAL_X:
		lines.append([true, x])
	for z in CANAL_Z:
		lines.append([false, z])
	for l in lines:
		var on := []
		if l[0]:
			for z in CANAL_Z:
				on.append(Vector2(l[1], z))
		else:
			for x in CANAL_X:
				on.append(Vector2(x, l[1]))
		for d in DOCKS:
			var q: Vector2 = d[2]
			if (q.x if l[0] else q.y) == float(l[1]):
				on.append(q)
		on.sort_custom(func(a: Vector2, b: Vector2) -> bool: return a.y < b.y if l[0] else a.x < b.x)
		for i in on.size() - 1:
			g.connect_points(put.call(on[i]), put.call(on[i + 1]))
	var out := PackedVector2Array([DOCKS[from][3]])
	out.append_array(g.get_point_path(ids[DOCKS[from][2]], ids[DOCKS[to][2]]))
	out.append(DOCKS[to][3])
	# belokan ditumpulkan supaya gondola tidak berputar di tempat
	var sm := PackedVector2Array([out[0]])
	for i in range(1, out.size() - 1):
		var a := out[i - 1]
		var b := out[i]
		var c := out[i + 1]
		if absf((b - a).normalized().dot((c - b).normalized())) > 0.99:
			sm.append(b)
			continue
		var k0 := b + (a - b).limit_length(minf(5.0, a.distance_to(b) * 0.5))
		var k1 := b + (c - b).limit_length(minf(5.0, c.distance_to(b) * 0.5))
		for j in 5:
			var u := j / 4.0
			sm.append(k0.lerp(b, u).lerp(b.lerp(k1, u), u))
	sm.append(out[-1])
	return sm

## Gerakkan perahu ke titik berikutnya; true bila sampai di titik itu.
func gondola_move(n: Node3D, to: Vector2, speed: float, delta: float) -> bool:
	var t := Time.get_ticks_msec() / 1000.0
	var p := Vector2(n.position.x, n.position.z)
	var d := to - p
	if d.length() > 0.05:
		n.rotation.y = lerp_angle(n.rotation.y, atan2(d.x, d.y), clampf(delta * 2.2, 0.0, 1.0))
	p = p.move_toward(to, speed * delta)
	n.position = Vector3(p.x, SEA + 0.18 + sin(t * 1.3 + p.x * 0.1) * 0.05, p.y)
	n.rotation.z = sin(t * 1.1 + p.y * 0.1) * 0.025
	var oar: Node3D = n.get_meta("oar")
	oar.rotation.x = 0.5 + sin(t * 2.2) * 0.35
	return p.distance_to(to) < 0.1

func update(delta: float) -> void:
	super(delta)
	for g in gondolas:
		var pts: Array = g["pts"]
		if gondola_move(g["node"], pts[g["i"]], g["speed"], delta):
			g["i"] = (int(g["i"]) + 1) % pts.size()

func _dome(x: float, y: float, z: float, r: float, c: Color, gold: Color) -> void:
	cyl(Vector3(x, y, z), r * 0.96, r * 0.55, Color(0.94, 0.91, 0.86))
	for i in 10:
		var a := i * TAU / 10.0
		box(Vector3(x + cos(a) * r * 0.96, y + r * 0.1, z + sin(a) * r * 0.96), Vector3(0.12, r * 0.34, r * 0.18), Color(0.25, 0.42, 0.52), -a)
	cyl(Vector3(x, y + r * 0.55, z), r * 1.04, 0.35, gold)
	sph(Vector3(x, y + r * 0.55, z), Vector3(r, r * 1.05, r), c)
	cyl(Vector3(x, y + r * 1.55, z), r * 0.16, r * 0.4, Color(0.94, 0.91, 0.86))
	cone(Vector3(x, y + r * 1.95, z), r * 0.2, r * 0.5, gold)

func _build_tide() -> void:
	var stone := Color(0.88, 0.83, 0.76)
	var white := Color(0.95, 0.93, 0.89)
	var pink := Color(0.93, 0.74, 0.68)
	var gold := Color(0.95, 0.76, 0.30)
	var teal := Color(0.16, 0.52, 0.56)
	for br in bridges:
		_arch(br, stone)
	for c in canals:
		var r: Rect2 = (c as Rect2).intersection(ISLE)
		if r.size.x > r.size.y:
			_quay(Rect2(r.position.x, r.position.y - 1.3, r.size.x, 1.3), stone.darkened(0.12))
			_quay(Rect2(r.position.x, r.end.y, r.size.x, 1.3), stone.darkened(0.12))
		else:
			_quay(Rect2(r.position.x - 1.3, r.position.y, 1.3, r.size.y), stone.darkened(0.12))
			_quay(Rect2(r.end.x, r.position.y, 1.3, r.size.y), stone.darkened(0.12))
	for q in [Rect2(ISLE.position.x, ISLE.position.y - 0.2, ISLE.size.x, 1.3), Rect2(ISLE.position.x, ISLE.end.y - 1.1, ISLE.size.x, 1.3), Rect2(ISLE.position.x - 0.2, ISLE.position.y, 1.3, ISLE.size.y), Rect2(ISLE.end.x - 1.1, ISLE.position.y, 1.3, ISLE.size.y)]:
		_quay(q, stone.darkened(0.12))
	# pagar batu dan lampu di jalan tembok
	for i in 3:
		var r: Rect2 = CAUSEWAYS[i]
		for s in [0.0, 1.0]:
			if i == 0:
				var x: float = r.position.x + 0.6 + (r.size.x - 1.2) * s
				box(Vector3(x, -3.2, 154.0), Vector3(0.8, 4.1, 26.0), stone)
				lamp(x, 147.0, false)
				lamp(x, 161.0, false)
			else:
				var z: float = r.position.y + 0.6 + (r.size.y - 1.2) * s
				var x0 := -199.0 if i == 1 else 199.0
				box(Vector3(x0, -3.2, z), Vector3(26.0, 4.1, 0.8), stone)
				lamp(x0 - 7.0, z, false)
				lamp(x0 + 7.0, z, false)
	# gapura kota di ujung jalan tembok
	for q in [[Vector2(0, 139), false], [Vector2(-184, 20), true], [Vector2(184, 20), true]]:
		var p: Vector2 = q[0]
		for s in [-1.0, 1.0]:
			var c2 := p + (Vector2(0, s * 7.5) if q[1] else Vector2(s * 7.5, 0))
			box(Vector3(c2.x, -1.0, c2.y), Vector3(3.2, 12.0, 3.2), pink)
			box(Vector3(c2.x, 11.0, c2.y), Vector3(3.8, 0.7, 3.8), white)
			_pyramid(Vector3(c2.x, 11.7, c2.y), Basis(), Vector3(4.2, 3.4, 4.2), _roof_color())
		box(Vector3(p.x, 7.6, p.y), Vector3(2.0, 2.6, 13.0) if q[1] else Vector3(13.0, 2.6, 2.0), pink)
		box(Vector3(p.x, 10.2, p.y), Vector3(2.5, 0.5, 13.0) if q[1] else Vector3(13.0, 0.5, 2.5), white)
	# --- Alun-alun Pasang
	fountain(hub.x, hub.y, 7.0, white)
	for i in 8:
		var a := i * TAU / 8.0 + 0.39
		var p: Vector2 = hub + Vector2(cos(a), sin(a)) * 24.0
		if i % 2 == 0:
			lamp(p.x, p.y, true)
		else:
			banner(p.x, p.y, _banner_color(), 7.0)
	# --- Istana Pasang: serambi bertiang, tembok merah muda berpola, menara dan kubah
	var y := gy(0, -118) - 0.6
	box(Vector3(0, y, -120), Vector3(72, 5.4, 22), white.darkened(0.04))
	skin = "plain"
	box(Vector3(0, y + 5.4, -119), Vector3(76, 9.0, 24), pink)
	for i in 38:
		for k in 5:
			if (i + k) % 2 == 0:
				box(Vector3(-37.0 + i * 2.0, y + 6.0 + k * 1.7, -106.96), Vector3(1.0, 0.85, 0.1), white)
	skin = ""
	box(Vector3(0, y + 14.4, -119), Vector3(77, 0.7, 25), white)
	for i in 26:
		cone(Vector3(-37.5 + i * 3.0, y + 15.1, -107.0), 0.55, 1.7, white)
	for i in 19:
		var x := -36.0 + i * 4.0
		cyl(Vector3(x, y, -107.6), 0.48, 4.2, white)
		sph(Vector3(x, y + 4.3, -107.6), Vector3(0.7, 0.4, 0.7), white)
		if i < 18 and absf(x + 2.0) > 3.0:
			box(Vector3(x + 2.0, y + 0.6, -109.1), Vector3(2.0, 3.6, 0.2), Color(0.18, 0.24, 0.32))
		if i < 18 and i % 2 == 0:
			window(Vector3(x + 2.0, y + 7.0, -107.0), Vector3(0, 0, 1), 1.6, 4.4, 0.0, white)
	skin = "woodv"
	box(Vector3(0, y + 0.6, -108.9), Vector3(4.6, 4.4, 0.4), Color(0.30, 0.18, 0.12))
	skin = ""
	for s in [-1.0, 1.0]:
		_spire(s * 38.0, -107.0, 3.2, 20.0, pink, teal, gold)
		_spire(s * 38.0, -131.0, 3.2, 24.0, pink, teal, gold)
	_dome(0, y + 15.0, -120, 8.5, teal, gold)
	for s in [-1.0, 1.0]:
		_dome(s * 20.0, y + 15.0, -120, 5.0, teal, gold)
	# --- Menara lonceng
	var cy := gy(27, -56) - 0.6
	skin = "brick"
	box(Vector3(27, cy, -57), Vector3(7.0, 34.0, 7.0), Color(0.78, 0.44, 0.34))
	skin = ""
	for sx in [-1.0, 1.0]:
		for sz in [-1.0, 1.0]:
			box(Vector3(27 + sx * 2.9, cy + 34.0, -57 + sz * 2.9), Vector3(1.2, 6.0, 1.2), white)
	box(Vector3(27, cy + 33.4, -57), Vector3(8.0, 0.7, 8.0), white)
	box(Vector3(27, cy + 40.0, -57), Vector3(8.0, 0.8, 8.0), white)
	sph(Vector3(27, cy + 36.0, -57), Vector3(1.3, 1.5, 1.3), gold)
	_pyramid(Vector3(27, cy + 40.8, -57), Basis(), Vector3(8.0, 11.0, 8.0), teal)
	sph(Vector3(27, cy + 52.0, -57), Vector3(0.6, 0.6, 0.6), gold, 0.8)
	# --- Basilika berkubah lima
	var by := gy(32, 72) - 0.5
	skin = "marble"
	box(Vector3(32, by, 73), Vector3(24, 9.5, 15), white)
	skin = ""
	for i in 5:
		var x := 22.6 + i * 4.7
		cyl(Vector3(x, by, 65.2), 0.5, 5.4, [teal, pink][i % 2])
		sph(Vector3(x, by + 9.0, 65.6), Vector3(2.2, 2.2, 0.5), gold.lightened(0.1))
	_dome(32, by + 9.5, 73, 4.6, gold.darkened(0.1), gold)
	for q in [Vector2(-8, -3.5), Vector2(8, -3.5), Vector2(-8, 3.5), Vector2(8, 3.5)]:
		_dome(32 + q.x, by + 9.5, 73 + q.y, 2.5, teal, gold)
	# --- Pasar: aula berlengkung dan kios, rakit pedagang di kanal
	for i in 10:
		stall(-46 + (i % 5) * 7.4, 68 + (i / 5) * 8.0, 0.0, [Color(0.10, 0.52, 0.60), Color(0.95, 0.80, 0.34), Color(0.90, 0.42, 0.36), Color(0.96, 0.92, 0.84), Color(0.45, 0.70, 0.45)][i % 5])
	for i in 8:
		var x := (-46.0 + i * 6.4) if i < 5 else (30.0 + (i - 5) * 7.0)
		if absf(x) < 8.0:
			continue
		_raft(x, 93.6, i)
	# --- Colosseum Laut, taman istana barat, galangan kapal
	colosseum(156, -109, 22.0, 18.0, stone)
	greenhouse(-150, -104)
	for i in 5:
		cypress(-176.0 + i * 11.0, -132.0, 1.3)
	lighthouse(206, 146)
	for q in ISLETS:
		if q != Vector2(206, 146):
			for i in 5:
				var a := i * TAU / 5.0
				palm(q.x + cos(a) * 5.0, q.y + sin(a) * 5.0, 1.3)
	# kapal berlabuh di laut
	for q in [[-214, -60, 0.2, 1.7, Color(0.95, 0.93, 0.86), 3], [212, -56, 3.0, 1.6, Color(0.10, 0.50, 0.58), 3], [-90, 166, 1.4, 1.4, Color(0.86, 0.36, 0.28), 2], [96, 168, -1.5, 1.5, Color(0.95, 0.93, 0.86), 2], [0, -168, 1.6, 1.7, Color(0.95, 0.80, 0.34), 3], [212, 78, 0.4, 1.2, Color(0.95, 0.93, 0.86), 1]]:
		boat(q[0], q[1], q[2], q[3], q[4], q[5])
	# --- Dermaga gondola
	for i in DOCKS.size():
		var d: Array = DOCKS[i]
		var a: Vector2 = d[1]
		var bt: Vector2 = d[3]
		var dir := (bt - a).normalized()
		var m := a.lerp(bt, 0.52)
		var wood := Color(0.48, 0.36, 0.25)
		var side := Vector2(-dir.y, dir.x)
		skin = "woodv"
		box(Vector3(m.x, 0.32, m.y), Vector3(4.4, 0.2, 4.0) if absf(dir.x) > 0.5 else Vector3(4.0, 0.2, 4.4), wood)
		skin = ""
		for s in [-1.0, 1.0]:
			var p: Vector2 = bt + side * float(s) * 5.4
			for k in 6:
				cyl(Vector3(p.x, SEA - 0.8 + k * 0.7, p.y), 0.14, 0.7, [teal, white][k % 2])
			sph(Vector3(p.x, SEA + 3.5, p.y), Vector3(0.24, 0.24, 0.24), gold, 0.4)
		interact(a.x, a.y, "Gondola · " + Bridge.t(str(d[0])), "dock", "", true, {"dock": i})
	# gondola yang lalu-lalang
	var loops := [
		[Vector2(64, -40), Vector2(64, 87), Vector2(-64, 87), Vector2(-64, -40)],
		[Vector2(133, 87), Vector2(133, -40), Vector2(64, -40), Vector2(64, 87)],
		[Vector2(-133, -40), Vector2(-133, 87), Vector2(-64, 87), Vector2(-64, -40)],
	]
	if int(w.get("quality")) >= 1:
		loops.append([Vector2(64, 87), Vector2(-64, 87), Vector2(-64, -40), Vector2(64, -40)])
		loops.append([Vector2(-58, -132), Vector2(-58, 132), Vector2(-64, 132), Vector2(-64, -132)])
	for i in loops.size():
		var g := gondola_node()
		var pts: Array = loops[i]
		var p: Vector2 = (pts[0] as Vector2).lerp(pts[1], rng.randf_range(0.1, 0.9))
		g.position = Vector3(p.x, SEA, p.y)
		gondolas.append({"node": g, "pts": pts, "i": 1, "speed": rng.randf_range(2.2, 3.2)})
	# --- layanan
	interact(0, -103.5, "Istana Pasang · Dapunta Hyang", "enter", "palace")
	interact(32, 63, "Basilika Mutiara", "npc", "", true, {"nid": "ROLE:TEMPLE"})
	interact(hub.x + 12.0, hub.y, "Kristal Teleport", "npc", "", true, {"nid": "ROLE:TELEPORT"})
	interact(156, -87, "Colosseum", "npc", "", true, {"nid": "ROLE:GUARD"})
	interact(-34, 61, "Bank Aincrad", "npc", "", true, {"nid": "ROLE:BANK"})
	var hl := big_house(-112, -8, PI * 0.5, Color(1, 1, 1), 1)
	interact(hl.x, hl.y, "Balai Kota", "enter", "hall")
	var s1 := big_house(112, 44, -PI * 0.5, Color(1, 1, 1), 1)
	interact(s1.x, s1.y, "Pandai Besi", "enter", "smith")
	var s2 := big_house(-112, 44, PI * 0.5, Color(1, 1, 1), 3)
	interact(s2.x, s2.y, "Pasar · Toko", "enter", "shop")
	var i1 := big_house(112, -8, -PI * 0.5, Color(1, 1, 1), 2)
	interact(i1.x, i1.y, "Penginapan Laguna", "enter", "inn", true, {"inn": 0})
	var i2 := big_house(-80, 72, PI, Color(1, 1, 1), 0)
	interact(i2.x, i2.y, "Penginapan Lentera Air", "enter", "inn", true, {"inn": 1})
	var b1 := big_house(80, 72, PI, Color(1, 1, 1), 3)
	interact(b1.x, b1.y, "Bar Besar · Jangkar Emas", "enter", "bar")
	var b2 := big_house(-28, -57, PI, Color(1, 1, 1), 4)
	interact(b2.x, b2.y, "Bar Kecil · Gelas Pasang", "enter", "bar_small")
	fill_streets(100, Color(1, 1, 1))
	var tp := []
	for i in 46:
		tp.append(Vector2(rng.randf_range(-178, 178), rng.randf_range(-132, 132)))
	trees(tp, 5.0, 7.5)

## Rakit pedagang: papan, tumpukan buah, dan payung kain.
func _raft(x: float, z: float, i: int) -> void:
	skin = "woodv"
	box(Vector3(x, SEA + 0.05, z), Vector3(4.6, 0.35, 2.6), Color(0.50, 0.37, 0.25))
	skin = "plain"
	var c: Color = [Color(0.90, 0.42, 0.36), Color(0.10, 0.52, 0.60), Color(0.95, 0.80, 0.34), Color(0.96, 0.92, 0.84)][i % 4]
	cyl(Vector3(x, SEA + 0.4, z), 0.06, 2.6, Color(0.62, 0.45, 0.27))
	cone(Vector3(x, SEA + 2.6, z), 2.1, 0.9, c)
	for k in 6:
		var fc: Color = [Color(0.95, 0.55, 0.15), Color(0.85, 0.18, 0.16), Color(0.50, 0.72, 0.24)][(k + i) % 3]
		sph(Vector3(x - 1.6 + (k % 3) * 1.6, SEA + 0.62, z - 0.7 + (k / 3) * 1.4), Vector3(0.55, 0.35, 0.42), fc)
	skin = ""

# ===========================================================================
# TAMBORA
# ===========================================================================

const LAHAR := -1.5

func lamp(x: float, z: float, light := false) -> void:
	if id == "TAMBORA":
		Nusa.obor(self, x, z, light)
	else:
		super(x, z, light)

func banner(x: float, z: float, c: Color, hgt := 6.0) -> void:
	if id == "TAMBORA":
		Nusa.umbul(self, x, z, c, hgt + 1.5)
	else:
		super(x, z, c, hgt)

func _layout_tambora() -> void:
	lava = true
	bare = true
	gate_pos["ASHLAND"] = Vector2(0, H * 0.5 - 16.0)
	gate_pos["SULFUR"] = Vector2(-W * 0.5 + 16.0, 40.0)
	gate_pos["LAVA"] = Vector2(W * 0.5 - 16.0, 40.0)
	# dua sungai lahar turun dari gunung di utara
	canals = [Rect2(-113, -200, 11, 400), Rect2(102, -200, 11, 400)]
	for c in canals:
		var r: Rect2 = c
		waters.append([r.grow(1.5), LAHAR])
	wall_rect = Rect2(-190, -172, 380, 334)
	plazas = [[hub, 30.0], [Vector2(0, -72), 20.0], [Vector2(-60, 40), 9.0], [Vector2(60, 40), 9.0], [Vector2(150, -76), 9.0]]
	_street(gate_pos["ASHLAND"], Vector2(0, -88), 8.5)
	_street(gate_pos["SULFUR"], gate_pos["LAVA"], 8.0)
	_street(Vector2(-172, -40), Vector2(172, -40), 6.0)
	_street(Vector2(-172, 110), Vector2(172, 110), 6.0)
	_street(Vector2(-60, -60), Vector2(-60, 146), 6.0)
	_street(Vector2(60, -60), Vector2(60, 146), 6.0)
	_street(Vector2(-150, -150), Vector2(-150, 146), 5.5)
	_street(Vector2(150, -72), Vector2(150, 146), 5.5)
	for st in streets:
		var a: Vector2 = st[0]
		var b: Vector2 = st[1]
		if absf(a.y - b.y) > 0.1:
			continue
		for c in canals:
			var r: Rect2 = c
			if minf(a.x, b.x) < r.position.x - 3.0 and maxf(a.x, b.x) > r.end.x + 3.0:
				var hw: float = float(st[2]) + 0.6
				bridges.append([Rect2(r.position.x - 4.0, a.y - hw, r.size.x + 8.0, hw * 2.0), 0.05, 1.8, "x"])
	walk_points = [hub, Vector2(0, 110)]
	reserved = [Vector2(-82, 8), Vector2(82, 72), Vector2(-82, 72), Vector2(82, 8), Vector2(-30, 126), Vector2(30, 126), Vector2(-82, -16), Vector2(-30, -14), Vector2(30, -14), Vector2(-32, 86), Vector2(32, 86), Vector2(150, -108), Vector2(-172, -100), Vector2(-130, -100), Vector2(0, -130), Vector2(-50, -110), Vector2(50, -110)]

func _brick_wall(a: Vector2, b: Vector2) -> void:
	var d := (b - a).normalized()
	var n := maxi(1, int(a.distance_to(b) / 12.0))
	wall(a, b, 6.5, 2.4, Nusa.BRICK)
	for i in n + 1:
		var p := a.lerp(b, float(i) / n)
		var y := gy(p.x, p.y)
		var rot := atan2(d.x, d.y)
		skin = "ashlar"
		box(Vector3(p.x, y - 0.4, p.y), Vector3(3.2, 7.8, 2.2), Nusa.ANDESITE.lightened(0.12), rot)
		box(Vector3(p.x, y + 7.4, p.y), Vector3(3.7, 0.4, 2.7), Nusa.ANDESITE.lightened(0.24), rot)
		skin = ""
		Nusa.ratna(self, Vector3(p.x, y + 7.8, p.y), 0.75, Nusa.ANDESITE.lightened(0.2))

func _build_tambora() -> void:
	var red := Color(0.66, 0.12, 0.10)
	var stone := Nusa.ANDESITE.lightened(0.12)
	for br in bridges:
		_arch(br, stone)
	for c in canals:
		var r: Rect2 = (c as Rect2)
		_quay(Rect2(r.position.x - 1.3, r.position.y, 1.3, r.size.y), Nusa.ANDESITE.darkened(0.15))
		_quay(Rect2(r.end.x, r.position.y, 1.3, r.size.y), Nusa.ANDESITE.darkened(0.15))
		if int(w.get("quality")) >= 1:
			for i in 6:
				var l := OmniLight3D.new()
				l.light_color = Color(1.0, 0.42, 0.14)
				l.light_energy = 2.2
				l.omni_range = 20.0
				l.position = Vector3(r.get_center().x, 2.2, -150.0 + i * 60.0)
				w.add_child(l)
	# --- Tembok bata dengan gapura belah di tiga gerbang
	var x0 := wall_rect.position.x
	var x1 := wall_rect.end.x
	var z0 := wall_rect.position.y
	var z1 := wall_rect.end.y
	for zz in [z0, z1]:
		var cuts := [x0, -116.0, -99.0, 99.0, 116.0, x1]
		if zz == z1:
			cuts = [x0, -116.0, -99.0, -9.5, 9.5, 99.0, 116.0, x1]
		for i in range(0, cuts.size(), 2):
			_brick_wall(Vector2(cuts[i], zz), Vector2(cuts[i + 1], zz))
	for xx in [x0, x1]:
		_brick_wall(Vector2(xx, z0), Vector2(xx, 30.5))
		_brick_wall(Vector2(xx, 49.5), Vector2(xx, z1))
	Nusa.bentar(self, 0, z1, 0.0, 1.45, Nusa.BRICK, 10.0)
	Nusa.bentar(self, x0, 40, PI * 0.5, 1.45, Nusa.BRICK, 10.0)
	Nusa.bentar(self, x1, 40, PI * 0.5, 1.45, Nusa.BRICK, 10.0)
	for s in [-1.0, 1.0]:
		Biomes._arca_base(w, self, s * 9.5, z1 + 7.0, 0.0, 3.6)
	for zz in [z0, z1]:
		for xx in [x0, x1]:
			Nusa.candi(self, xx, zz, 7.5, PI if zz == z0 else 0.0, Nusa.ANDESITE.lightened(0.06), 4)
	# --- Alun-alun: keris raksasa, beringin kembar, umbul-umbul
	Nusa.keris(self, hub.x, hub.y, 17.0)
	for s in [-1.0, 1.0]:
		Nusa.beringin(self, s * 21.0, hub.y - 15.0, 4.2)
	for i in 12:
		var a := i * TAU / 12.0 + 0.26
		var p: Vector2 = hub + Vector2(cos(a), sin(a)) * 27.0
		if i % 3 == 0:
			lamp(p.x, p.y, true)
		else:
			banner(p.x, p.y, red if i % 2 == 0 else Color(0.92, 0.70, 0.24), 7.0)
	# --- Pendopo kembar di depan keraton
	Nusa.pendopo(self, -30, -14, 0.0, 22.0, 16.0)
	Nusa.pendopo(self, 30, -14, 0.0, 22.0, 16.0)
	# --- Candi agung berteras dengan empat candi pendamping
	Nusa.bentar(self, 0, -56, 0.0, 1.1, Nusa.BRICK, 12.0)
	var y := gy(0, -130) - 0.6
	skin = "ashlar"
	for i in 3:
		box(Vector3(0, y, -134), Vector3(66.0 - i * 8.0, 1.0 + i * 0.9, 52.0 - i * 8.0), Nusa.ANDESITE.lightened(0.04 * i))
	skin = ""
	block(Rect2(-33, -160, 66, 52))
	for i in 9:
		skin = "ashlar"
		box(Vector3(0, y, -107.4 - (8 - i) * 0.75 + 5.0), Vector3(9.0, 0.35 + (8 - i) * 0.32, 0.8), Nusa.ANDESITE.lightened(0.16))
		skin = ""
	block(Rect2(-5, -110, 10, 8.5))
	var lift_c := func(cx: float, cz: float, s: float, tiers: int) -> void:
		# candi berdiri di atas teras setinggi 2,8 m
		var before := {}
		for k in _batches:
			before[k] = (_batches[k]["xf"] as Array).size()
		Nusa.candi(self, cx, cz, s, 0.0, Nusa.ANDESITE, tiers)
		for k in _batches:
			var xf: Array = _batches[k]["xf"]
			for q in range(int(before.get(k, 0)), xf.size()):
				var tr: Transform3D = xf[q]
				tr.origin.y += 2.5
				xf[q] = tr
	lift_c.call(0.0, -138.0, 24.0, 7)
	for s in [-1.0, 1.0]:
		lift_c.call(s * 21.0, -122.0, 9.0, 4)
		lift_c.call(s * 21.0, -148.0, 9.0, 4)
		Biomes._arca_base(w, self, s * 8.5, -99.0, 0.0, 4.2)
		Nusa.candi(self, s * 50.0, -110.0, 12.0, 0.0, Nusa.ANDESITE.lightened(0.05), 5)
		for i in 4:
			Nusa.stupa(self, s * (44.0 + i * 8.0), -148.0, 2.6)
	for i in 6:
		for s in [-1.0, 1.0]:
			lamp(s * 13.0, -62.0 - i * 7.0, i % 3 == 0)
	# --- Pasar di barat daya, padepokan tabib dan resi di tenggara
	for i in 10:
		stall(-46 + (i % 5) * 7.2, 80 + (i / 5) * 9.0, 0.0, [red, Color(0.92, 0.70, 0.24), Color(0.36, 0.22, 0.14), Color(0.90, 0.86, 0.76), Color(0.28, 0.40, 0.30)][i % 5])
	Nusa.candi(self, 32, 88, 9.0, PI, Nusa.ANDESITE.lightened(0.1), 4)
	for i in 4:
		Nusa.stupa(self, 18.0 + i * 9.0, 100.0 if i in [0, 3] else 76.0, 1.5)
	# --- Kampung galian di barat laut: rumah tertimbun, gundukan abu, perancah
	var ash := Color(0.54, 0.50, 0.47)
	for q in [Vector2(-174, -128), Vector2(-170, -100), Vector2(-176, -72), Vector2(-132, -136), Vector2(-129, -112), Vector2(-133, -84), Vector2(-128, -62)]:
		Nusa.buried(self, q.x, q.y, rng.randf() * TAU, rng.randi() % 2, ash)
	for q in [Vector2(-162, -114), Vector2(-138, -98), Vector2(-164, -84)]:
		var yy := gy(q.x, q.y)
		skin = "plain"
		var bam := Color(0.72, 0.60, 0.34)
		for sx in [-1.0, 1.0]:
			for sz in [-1.0, 1.0]:
				cyl(Vector3(q.x + sx * 1.6, yy - 0.2, q.y + sz * 1.2), 0.07, 4.6, bam)
		for k in 2:
			box(Vector3(q.x, yy + 1.9 + k * 2.0, q.y), Vector3(3.8, 0.1, 2.8), bam.darkened(0.15))
		skin = ""
	# --- Gelanggang dan bengkel empu di timur laut
	colosseum(150, -110, 21.0, 18.0, Nusa.ANDESITE.lightened(0.05))
	# --- layanan
	interact(0, -98.0, "Istana Candi Agung · Raja Muda", "enter", "palace")
	interact(32, 80.5, "Candi Tabib", "npc", "", true, {"nid": "ROLE:TEMPLE"})
	interact(hub.x + 14.0, hub.y + 4.0, "Kristal Teleport", "npc", "", true, {"nid": "ROLE:TELEPORT"})
	interact(150, -84, "Gelanggang", "npc", "", true, {"nid": "ROLE:GUARD"})
	interact(-30, -3.5, "Bank Aincrad", "npc", "", true, {"nid": "ROLE:BANK"})
	var hl := big_house(-82, 8, PI * 0.5, Color(1, 1, 1), 0)
	interact(hl.x, hl.y, "Balai Kota", "enter", "hall")
	var s1 := big_house(82, 72, -PI * 0.5, Color(1, 1, 1), 1)
	interact(s1.x, s1.y, "Besalen Empu Keris", "enter", "smith")
	smoke(Vector3(86, 8.5, 72))
	var s2 := big_house(-82, 72, PI * 0.5, Color(1, 1, 1), 1)
	interact(s2.x, s2.y, "Pasar · Toko", "enter", "shop")
	var i1 := big_house(82, 8, -PI * 0.5, Color(1, 1, 1), 0)
	interact(i1.x, i1.y, "Penginapan Beringin", "enter", "inn", true, {"inn": 0})
	var i2 := big_house(-30, 126, PI, Color(1, 1, 1), 0)
	interact(i2.x, i2.y, "Penginapan Kaki Gunung", "enter", "inn", true, {"inn": 1})
	var b1 := big_house(30, 126, PI, Color(1, 1, 1), 1)
	interact(b1.x, b1.y, "Kedai Besar · Wedang Bara", "enter", "bar")
	var b2 := big_house(-82, -16, PI * 0.5, Color(1, 1, 1), 5)
	interact(b2.x, b2.y, "Kedai Kecil · Kopi Abu", "enter", "bar_small")
	fill_streets(112, Color(1, 1, 1))
	var tp := []
	for i in 64:
		tp.append(Vector2(rng.randf_range(-182, 182), rng.randf_range(-164, 154)))
	trees(tp, 5.0, 7.5)
	Biomes.volcano(w, Vector2(-30, -H * 0.5 - 205.0), 210.0, 190.0, Color(0.92, 0.68, 0.50), 0.38)

# ===========================================================================
# Lahan garapan (dipakai desa dan pinggiran kota Daha)
# ===========================================================================

var _fields: Array = []

func _in_field(p: Vector2, m: float) -> bool:
	for r in _fields:
		if (r as Rect2).grow(m).has_point(p):
			return true
	return false

## Rumpun padi: bilah daun yang mekar ke luar.
var _tufts := {}

func _tuft(c: Color) -> Mesh:
	var key := c.to_html()
	if _tufts.has(key):
		return _tufts[key]
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in 9:
		var a := i * 2.4
		var d := Vector3(cos(a), 0, sin(a))
		var sd := Vector3(-sin(a), 0, cos(a)) * 0.045
		var out := 0.14 + 0.05 * (i % 4)
		var b0 := d * 0.05
		var m := d * out * 0.7 + Vector3(0, 0.62, 0)
		var t := d * out * 2.1 + Vector3(0, 0.96 - 0.10 * (i % 3), 0)
		for q in [[b0 - sd, 0.62], [m - sd, 0.9], [b0 + sd, 0.62], [b0 + sd, 0.62], [m - sd, 0.9], [m + sd, 0.9], [m - sd, 0.9], [t, 1.2], [m + sd, 0.9]]:
			st.set_normal((Vector3.UP + d * 0.4).normalized())
			st.set_color(Color(c.r * q[1], c.g * q[1], c.b * q[1]))
			st.add_vertex(q[0])
	var mt := StandardMaterial3D.new()
	mt.vertex_color_use_as_albedo = true
	mt.vertex_color_is_srgb = true
	mt.cull_mode = BaseMaterial3D.CULL_DISABLED
	mt.roughness = 0.9
	st.set_material(mt)
	_tufts[key] = st.commit()
	return _tufts[key]

## Sawah berteras: tiap teras lebih tinggi ke arah belakang (dir), berpematang tanah, berair, dan ditanami padi.
func _sawah(r: Rect2, dir: Vector2, levels: int) -> void:
	_fields.append(r)
	var along_x := absf(dir.y) > 0.5
	var depth: float = (r.size.y if along_x else r.size.x) / levels
	var length: float = r.size.x if along_x else r.size.y
	var mud := Color(0.42, 0.32, 0.22)
	var cols := maxi(2, int(length / 17.0))
	for k in levels:
		var h := 0.5 + k * 0.72
		for c in cols:
			var t := (c + 0.5) / cols
			var ctr: Vector2
			if along_x:
				ctr = Vector2(r.position.x + length * t, (r.position.y if dir.y > 0.0 else r.end.y) + signf(dir.y) * depth * (k + 0.5))
			else:
				ctr = Vector2((r.position.x if dir.x > 0.0 else r.end.x) + signf(dir.x) * depth * (k + 0.5), r.position.y + length * t)
			var sz := Vector2(length / cols, depth) if along_x else Vector2(depth, length / cols)
			var y := -0.9
			skin = "plain"
			box(Vector3(ctr.x, y, ctr.y), Vector3(sz.x, h - y - 0.06, sz.y), mud.lightened(0.04 * ((k + c) % 3)))
			skin = "glass"
			var ripe := (c * 3 + k * 5) % 4 == 0
			box(Vector3(ctr.x, h - 0.06, ctr.y), Vector3(sz.x - 0.9, 0.05, sz.y - 0.9), Color(0.40, 0.55, 0.60) if not ripe else Color(0.56, 0.50, 0.30))
			skin = "plain"
			# pematang
			for s in [-1.0, 1.0]:
				box(Vector3(ctr.x, h - 0.2, ctr.y + s * (sz.y * 0.5 - 0.22)), Vector3(sz.x, 0.38, 0.45), Color(0.40, 0.46, 0.22))
				box(Vector3(ctr.x + s * (sz.x * 0.5 - 0.22), h - 0.2, ctr.y), Vector3(0.45, 0.38, sz.y), Color(0.40, 0.46, 0.22))
			var green: Color = Color(0.86, 0.74, 0.28) if ripe else [Color(0.42, 0.72, 0.22), Color(0.52, 0.78, 0.28), Color(0.34, 0.64, 0.24)][(c + k) % 3]
			var step := 1.15 if int(w.get("quality")) >= 1 else 1.7
			var nx := int((sz.x - 1.4) / step)
			var nz := int((sz.y - 1.2) / step)
			for i in nx + 1:
				for j in nz + 1:
					var px := ctr.x - (sz.x - 1.4) * 0.5 + i * (sz.x - 1.4) / maxi(nx, 1)
					var pz := ctr.y - (sz.y - 1.2) * 0.5 + j * (sz.y - 1.2) / maxi(nz, 1)
					var hh := rng.randf_range(0.55, 0.85) * (1.2 if ripe else 1.0)
					_batch("tuft" + green.to_html(), _tuft(green), Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(1.0, hh * 1.25, 1.0)), Vector3(px, h - 0.05, pz)))
			skin = ""
