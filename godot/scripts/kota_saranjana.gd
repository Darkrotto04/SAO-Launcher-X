extends "res://scripts/town2.gd"
## Saranjana (rahasia Floor 6): kota gaib berlapis emas dari cerita rakyat Kalimantan Selatan, hanya tampak bagi mereka
## yang menamatkan Tambora. Boulevard cahaya dari gerbang selatan ke istana, dua telaga cermin, menara emas,
## jalan lingkar, dan rumah bubungan tinggi beratap pirus.

const GOLDEN := Color(0.96, 0.80, 0.40)
const IVORY := Color(0.95, 0.92, 0.84)
const JADE := Color(0.12, 0.46, 0.46)
const GLOW := Color(1.0, 0.86, 0.52)
const PALACE := Vector2(0, -122)

func _data() -> Dictionary:
	return {"W": 460.0, "H": 400.0, "hub": Vector2(0, 34)}

func palette() -> Dictionary:
	return {"top": Color(0.20, 0.24, 0.58), "hor": Color(1.0, 0.78, 0.62), "sun": Color(1.0, 0.86, 0.62), "fog": Color(0.94, 0.80, 0.70), "fogd": 0.0024,
		"ga": Color(0.26, 0.50, 0.36), "gb": Color(0.42, 0.62, 0.44), "dirt": Color(0.86, 0.78, 0.62), "rock": Color(0.66, 0.60, 0.62), "sand": Color(0.94, 0.86, 0.68),
		"deep": Color(0.10, 0.30, 0.44), "shallow": Color(0.36, 0.72, 0.74)}

func _shape(_p: Vector2, h: float) -> float:
	return h

func cobble() -> Color:
	return Color(0.94, 0.88, 0.74)

func _banner_color() -> Color:
	return JADE

func _roof_color() -> Color:
	return JADE

func _base_color() -> Color:
	return IVORY

func _city_tree_kind() -> String:
	return ["cherry", "willow", "cherry", "palm"][rng.randi() % 4]

## Lentera melayang: tiang ramping dan bola cahaya.
func lamp(x: float, z: float, light := false) -> void:
	var y := gy(x, z)
	skin = "plain"
	cyl(Vector3(x, y, z), 0.10, 3.0, GOLDEN)
	cyl(Vector3(x, y, z), 0.28, 0.30, IVORY)
	sph(Vector3(x, y + 3.6, z), Vector3(0.42, 0.42, 0.42), GLOW, 2.4)
	cyl(Vector3(x, y + 3.5, z), 0.62, 0.08, GOLDEN)
	skin = ""
	if light and int(w.get("quality")) >= 1:
		var l := OmniLight3D.new()
		l.light_color = GLOW
		l.light_energy = 1.6
		l.omni_range = 12.0
		l.position = Vector3(x, y + 3.6, z)
		w.add_child(l)

func banner(x: float, z: float, c: Color, hgt := 6.0) -> void:
	Nusa.umbul(self, x, z, c, hgt + 1.5)

## Rumah bubungan tinggi Banjar: panggung putih, atap pirus curam, dan tepi emas.
func big_house(x: float, z: float, rot: float, _tint := Color(1, 1, 1), variant := -1) -> Vector2:
	var big := variant < 4 and variant >= 0 or (variant < 0 and rng.randf() < 0.6)
	var site := off_road(Vector2(x, z), Vector2(5.0, 4.4) if big else Vector2(3.9, 3.7), rot)
	x = site.x
	z = site.y
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(x, gy(x, z) - 0.3, z)
	var L := func(lx: float, ly: float, lz: float) -> Vector3:
		return o + b * Vector3(lx, ly, lz)
	var bw := 9.0 if big else 6.8
	var d := 7.4 if big else 6.0
	var roof: Color = [JADE, JADE.lightened(0.08), Color(0.16, 0.36, 0.54), Color(0.52, 0.30, 0.44)][rng.randi() % 4]
	skin = "marble"
	for sx in [-1.0, 0.0, 1.0]:
		for sz in [-1.0, 1.0]:
			cyl(L.call(sx * bw * 0.42, 0, sz * d * 0.40), 0.26, 1.3, IVORY)
	skin = "wood"
	box(L.call(0, 1.15, 0), Vector3(bw + 1.2, 0.3, d + 1.4), Color(0.56, 0.38, 0.24), rot)
	skin = "plaster"
	box(L.call(0, 1.45, -0.4), Vector3(bw, 3.0, d - 1.4), IVORY, rot)
	skin = "plain"
	var fz := (d - 1.4) * 0.5 - 0.4
	box(L.call(0, 1.45, fz + 0.06), Vector3(1.4, 2.3, 0.12), Color(0.34, 0.20, 0.14), rot)
	for sx in [-1.0, 1.0]:
		box(L.call(sx * bw * 0.30, 2.3, fz + 0.06), Vector3(1.3, 1.4, 0.1), GLOW, rot, 0.9)
		box(L.call(sx * bw * 0.30, 2.15, fz + 0.1), Vector3(1.6, 0.12, 0.16), GOLDEN, rot)
		box(L.call(sx * (bw * 0.5 + 0.3), 1.45, d * 0.5 + 0.2), Vector3(0.24, 3.0, 0.24), GOLDEN, rot)
	box(L.call(0, 4.4, 0), Vector3(bw + 1.0, 0.18, d + 1.2), GOLDEN, rot)
	skin = ""
	Nusa.frust(self, L.call(0, 4.5, 0), b, Vector3(bw + 2.0, 1.0, d + 2.0), 0.66, 0.66, roof, "tile")
	Nusa.frust(self, L.call(0, 5.5, 0), b, Vector3((bw + 2.0) * 0.66, 4.6 if big else 3.6, (d + 2.0) * 0.66), 0.80, 0.05, roof.darkened(0.06), "tile")
	skin = "plain"
	box(L.call(0, 10.0 if big else 9.0, 0), Vector3((bw + 2.0) * 0.54, 0.22, 0.26), GOLDEN, rot)
	for i in 3:
		box(L.call(0, 0, d * 0.5 + 1.0 + i * 0.42), Vector3(1.9, 1.15 - i * 0.36, 0.44), IVORY.darkened(0.08), rot)
	skin = ""
	w.call("add_solid", [Vector2(x, z), 6.0, Vector2(bw * 0.5 + 0.4, d * 0.5 + 0.5), rot])
	var f: Vector3 = L.call(0, 0, d * 0.5 + 3.0)
	_footpath_to(Vector2(f.x, f.z) + Vector2(b.z.x, b.z.z))
	return Vector2(f.x, f.z)

## Menara emas bertingkat dengan cincin cahaya.
func _menara(x: float, z: float, r: float, h: float, tiers := 4) -> void:
	var y := gy(x, z) - 0.5
	skin = "marble"
	cyl(Vector3(x, y, z), r * 1.35, 1.6, IVORY.darkened(0.06))
	var rr := r
	var hh := h / tiers
	for i in tiers:
		skin = "marble"
		cyl(Vector3(x, y + 1.6, z), rr, hh, IVORY.darkened(0.02 * i))
		skin = "plain"
		for k in 8:
			var a := k * TAU / 8.0 + i * 0.2
			box(Vector3(x + cos(a) * rr * 0.98, y + 1.6 + hh * 0.30, z + sin(a) * rr * 0.98), Vector3(0.14, hh * 0.44, rr * 0.30), GLOW, -a, 1.3)
		cyl(Vector3(x, y + 1.6 + hh - 0.25, z), rr * 1.16, 0.4, GOLDEN)
		y += hh
		rr *= 0.80
	skin = "plain"
	sph(Vector3(x, y + 1.7, z), Vector3(rr * 1.2, rr * 1.35, rr * 1.2), GOLDEN)
	cone(Vector3(x, y + 1.7 + rr * 1.1, z), rr * 0.4, rr * 3.0, GOLDEN)
	sph(Vector3(x, y + 1.7 + rr * 4.2, z), Vector3(0.5, 0.5, 0.5), GLOW, 3.0)
	skin = ""
	w.call("add_solid", [Vector2(x, z), r * 1.35])

# ---------------------------------------------------------------------------
# Tata letak
# ---------------------------------------------------------------------------

func _layout_custom() -> void:
	rim = [34.0, 13.0, 1.5]
	gate_pos["CALDERA"] = Vector2(0, H * 0.5 - 16.0)
	wall_rect = Rect2(-186, -166, 372, 326)
	plazas = [[hub, 28.0], [Vector2(0, -78), 20.0]]
	# dua telaga cermin mengapit boulevard
	canals = [Rect2(-46, -52, 26, 52), Rect2(20, -52, 26, 52)]
	for c in canals:
		waters.append([(c as Rect2).grow(1.0), -0.9])
	_street(gate_pos["CALDERA"], Vector2(0, -96), 11.0)
	_street(Vector2(-170, hub.y), Vector2(170, hub.y), 8.0)
	_street(Vector2(-120, -78), Vector2(120, -78), 6.5)
	_street(Vector2(-150, 104), Vector2(150, 104), 6.0)
	for x in [-120.0, -66.0, 66.0, 120.0]:
		_street(Vector2(x, -78), Vector2(x, 104), 5.6)
	_street(Vector2(-160, -78), Vector2(-160, 104), 5.0)
	_street(Vector2(160, -78), Vector2(160, 104), 5.0)
	_street(Vector2(-160, -78), Vector2(-118, -78), 5.0)
	_street(Vector2(118, -78), Vector2(160, -78), 5.0)
	walk_points = [hub, Vector2(0, 104)]
	reserved = [Vector2(-44, 62), Vector2(44, 62), Vector2(-88, 14), Vector2(88, 14), Vector2(-88, 58), Vector2(88, 58), Vector2(-94, -44), Vector2(94, -44),
		Vector2(-34, 84), Vector2(34, 84), Vector2(-140, -120), Vector2(140, -112), Vector2(140, -84), Vector2(140, -70), Vector2(128, -74), Vector2(-60, -124), Vector2(60, -124)]
	# pandangan dari gerbang ke istana tetap terbuka
	for i in 9:
		for s in [-1.0, 1.0]:
			reserved.append(Vector2(s * 15.0, -96.0 + i * 24.0))

func _build_custom() -> void:
	for c in canals:
		var r: Rect2 = c
		for q in [Rect2(r.position.x - 1.2, r.position.y - 1.2, r.size.x + 2.4, 1.2), Rect2(r.position.x - 1.2, r.end.y, r.size.x + 2.4, 1.2), Rect2(r.position.x - 1.2, r.position.y, 1.2, r.size.y), Rect2(r.end.x, r.position.y, 1.2, r.size.y)]:
			_quay(q, IVORY)
		for i in 9:
			var p := Vector2(rng.randf_range(r.position.x + 3, r.end.x - 3), rng.randf_range(r.position.y + 4, r.end.y - 4))
			skin = "plain"
			cyl(Vector3(p.x, -0.86, p.y), 0.8, 0.05, Color(0.24, 0.52, 0.32))
			if i % 2 == 0:
				sph(Vector3(p.x, -0.66, p.y), Vector3(0.36, 0.26, 0.36), Color(0.98, 0.66, 0.78), 0.4)
			skin = ""
	# --- tembok gading rendah dengan menara emas di sudut dan gapura cahaya
	var x0 := wall_rect.position.x
	var x1 := wall_rect.end.x
	var z0 := wall_rect.position.y
	var z1 := wall_rect.end.y
	for seg in [[Vector2(x0, z0), Vector2(x1, z0)], [Vector2(x0, z0), Vector2(x0, z1)], [Vector2(x1, z0), Vector2(x1, z1)], [Vector2(x0, z1), Vector2(-11, z1)], [Vector2(11, z1), Vector2(x1, z1)]]:
		wall(seg[0], seg[1], 6.0, 2.0, IVORY.darkened(0.05))
	for xx in [x0, x1]:
		for zz in [z0, z1]:
			_menara(xx, zz, 5.0, 20.0, 4)
	for s in [-1.0, 1.0]:
		_menara(s * 13.5, z1, 4.2, 18.0, 3)
		_menara(s * 58.0, -100.0, 5.6, 34.0, 5)
	_menara(142, -122, 6.5, 40.0, 5)
	skin = "plain"
	box(Vector3(0, gy(0, z1) + 11.5, z1), Vector3(22, 1.6, 2.6), GOLDEN)
	box(Vector3(0, gy(0, z1) + 13.1, z1), Vector3(9, 2.6, 1.2), IVORY)
	sph(Vector3(0, gy(0, z1) + 16.6, z1), Vector3(1.3, 1.3, 1.3), GLOW, 2.6)
	skin = ""
	# --- alun-alun: air mancur kristal dan lingkaran lentera
	fountain(hub.x, hub.y, 6.0, IVORY, true)
	for i in 16:
		var a := i * TAU / 16.0 + 0.2
		var p := hub + Vector2(cos(a), sin(a)) * 25.0
		if i % 2 == 0:
			lamp(p.x, p.y, i % 4 == 0)
		elif absf(p.x) > 7.0 and absf(p.y - hub.y) > 6.0:
			cherry(p.x, p.y, 0.8)
	for i in 9:
		for s in [-1.0, 1.0]:
			lamp(s * 7.6, -70.0 + i * 9.0, i % 3 == 0)
	for i in 4:
		for s in [-1.0, 1.0]:
			lamp(s * 7.6, 74.0 + i * 18.0, i % 2 == 0)
			banner(s * 9.4, 82.0 + i * 18.0, JADE if i % 2 == 0 else GOLDEN, 7.0)
	_istana()
	# --- layanan
	colosseum(-140, -120, 19.0, 17.0, IVORY)
	interact(-140, -96, "Gelanggang", "npc", "", true, {"nid": "ROLE:GUARD"})
	_dome(140, gy(140, -112), -84, 9.0, JADE, GOLDEN)
	w.call("add_solid", [Vector2(140, -84), 9.4])
	interact(128, -84, "Kuil Cahaya", "npc", "", true, {"nid": "ROLE:TEMPLE"})
	for e in [[-88, 14, "Bengkel Emas Halus", "smith", {}], [88, 14, "Pasar · Toko", "shop", {}], [-88, 58, "Penginapan Selubung", "inn", {"inn": 0}], [88, 58, "Penginapan Embun", "inn", {"inn": 1}],
			[-44, 62, "Kedai Besar · Wadai Emas", "bar", {}], [44, 62, "Kedai Kecil · Teh Cahaya", "bar_small", {}]]:
		var p := Vector2(e[0], e[1])
		var dr := big_house(p.x, p.y, atan2(hub.x - p.x, hub.y - p.y) if absf(p.x) < 60.0 else (PI * 0.5 if p.x < 0.0 else -PI * 0.5), Color(1, 1, 1), 0)
		interact(dr.x, dr.y, str(e[2]), "enter", str(e[3]), true, e[4])
		if str(e[3]) == "smith":
			smoke(Vector3(p.x, 10.5, p.y))
	interact(-30.0, hub.y + 7.0, "Gudang Kota", "npc", "", true, {"nid": "ROLE:BANK"})
	interact(hub.x - 9.0, hub.y + 10.0, "Prasasti", "lore", "", false, {"text": "Orang pesisir Kalimantan Selatan bercerita tentang Saranjana, kota gemerlap yang tidak ada di peta. Kadang cahayanya tampak dari laut, lalu lenyap saat fajar."})
	fill_streets(86, Color(1, 1, 1))
	var tp := []
	for i in 90:
		tp.append(Vector2(rng.randf_range(-212, 212), rng.randf_range(-184, 184)))
	trees(tp, 5.0, 7.5)

## Istana Saranjana: tiga teras gading, balairung beratap bubungan tinggi, kubah pirus, dan dua menara pengapit.
func _istana() -> void:
	var z := PALACE.y
	var y := gy(0, z) - 0.5
	skin = "marble"
	for i in 3:
		box(Vector3(0, y, z), Vector3(62.0 - i * 7.0, 1.0 + i * 0.8, 40.0 - i * 5.0), IVORY.darkened(0.08 - 0.03 * i))
	for i in 7:
		box(Vector3(0, y, z + 15.4 + (6 - i) * 0.9), Vector3(14, 0.5 + i * 0.33, 1.0), IVORY)
	skin = "plaster"
	box(Vector3(0, y + 2.6, z - 2.0), Vector3(38, 9.0, 20), IVORY)
	skin = "marble"
	for i in 8:
		var x := (i - 3.5) * 5.2
		cyl(Vector3(x, y + 2.6, z + 11.0), 0.6, 8.4, IVORY.lightened(0.03))
	skin = "plain"
	for i in 8:
		var x := (i - 3.5) * 5.2
		cyl(Vector3(x, y + 2.7, z + 11.0), 0.85, 0.4, GOLDEN)
		cyl(Vector3(x, y + 10.4, z + 11.0), 0.85, 0.5, GOLDEN)
	box(Vector3(0, y + 11.0, z + 4.0), Vector3(43, 0.7, 17), GOLDEN)
	for i in 7:
		var x := (i - 3) * 5.2
		box(Vector3(x, y + 3.4, z + 8.06), Vector3(2.4, 5.6, 0.14), GLOW if i != 3 else Color(0.34, 0.20, 0.14), 0.0, 1.1 if i != 3 else 0.0)
	skin = ""
	Nusa.frust(self, Vector3(0, y + 11.7, z), Basis.IDENTITY, Vector3(46, 3.0, 30), 0.62, 0.62, JADE, "tile")
	Nusa.frust(self, Vector3(0, y + 14.7, z), Basis.IDENTITY, Vector3(28.5, 11.0, 18.6), 0.78, 0.05, JADE.darkened(0.06), "tile")
	skin = "plain"
	box(Vector3(0, y + 25.5, z), Vector3(23, 0.5, 0.6), GOLDEN)
	for s in [-1.0, 1.0]:
		cone(Vector3(s * 11.2, y + 25.8, z), 0.4, 3.4, GOLDEN)
	sph(Vector3(0, y + 27.6, z), Vector3(1.5, 1.5, 1.5), GLOW, 2.8)
	skin = ""
	for s in [-1.0, 1.0]:
		_dome(s * 25.0, y + 2.0, z + 4.0, 5.4, JADE, GOLDEN)
	w.call("add_solid", [Vector2(0, z), 36.0, Vector2(31, 20), 0.0])
	interact(0, z + 24.5, "Istana Saranjana · Sang Ratu", "enter", "palace")
