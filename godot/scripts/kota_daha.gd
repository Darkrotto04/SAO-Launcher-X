extends "res://scripts/town2.gd"
## Kota Daha (Floor 5): ibu kota Kediri zaman Raja Jayabaya yang ditata seperti muka jam. Menara jam besar berdiri di
## pusat, kanal melingkar dengan kincir air, dua jalan lingkar, dua belas jalan jari-jari, dan keraton di arah jam 12.
## Sudut memakai derajat searah jarum jam dari utara: at(derajat, jari-jari).

const Daha = preload("res://scripts/daha.gd")

const C_IN := 40.0       # kanal melingkar
const C_OUT := 49.0
const R1 := 64.0         # jalan lingkar dalam
const R2 := 116.0        # jalan lingkar luar
const WALL := 150.0
const KERATON := 37.0    # setengah sudut kompleks keraton di utara

var gears := {}

func at(deg: float, r: float) -> Vector2:
	var a := deg_to_rad(deg)
	return hub + Vector2(sin(a), -cos(a)) * r

func deg_of(p: Vector2) -> float:
	return rad_to_deg(atan2(p.x - hub.x, -(p.y - hub.y)))

func _data() -> Dictionary:
	return {"W": 500.0, "H": 420.0, "hub": Vector2(0, 30)}

func palette() -> Dictionary:
	return {"top": Color(0.22, 0.42, 0.82), "hor": Color(1.0, 0.82, 0.66), "sun": Color(1.0, 0.90, 0.72), "fog": Color(0.88, 0.80, 0.76), "fogd": 0.0026,
		"ga": Color(0.32, 0.52, 0.20), "gb": Color(0.50, 0.62, 0.28), "dirt": Color(0.66, 0.56, 0.46), "rock": Color(0.56, 0.52, 0.50), "sand": Color(0.78, 0.70, 0.56)}

func cobble() -> Color:
	return Color(0.78, 0.68, 0.58)

func _banner_color() -> Color:
	return Color(0.12, 0.38, 0.42)

func _roof_color() -> Color:
	return Nusa.TERRA

func _base_color() -> Color:
	return Nusa.ANDESITE

func _city_tree_kind() -> String:
	return ["oak", "cherry", "willow", "palm", "autumn"][rng.randi() % 5]

func lamp(x: float, z: float, light := false) -> void:
	Nusa.obor(self, x, z, light)

func banner(x: float, z: float, c: Color, hgt := 6.0) -> void:
	Nusa.umbul(self, x, z, c, hgt + 1.5)

## Rumah joglo/limasan Kediri; sebagian memasang roda gigi berputar di dindingnya.
func big_house(x: float, z: float, rot: float, _tint := Color(1, 1, 1), variant := -1) -> Vector2:
	if variant < 0:
		variant = rng.randi() % 6
	var d := Nusa.house(self, x, z, rot, variant % 2, variant < 4, rng)
	if rng.randf() < 0.45:
		var b := Basis(Vector3.UP, rot)
		var y := gy(x, z)
		var s := 1.0 if rng.randf() < 0.5 else -1.0
		var p := Vector3(x, y + 2.1, z) + b * Vector3(s * (5.4 if variant < 4 else 4.2), 0, 0)
		Daha.gear(gears, p, b * Basis(Vector3.UP, PI * 0.5), 1.15, 0.24, Daha.BRASS, 0.6 * s, 14)
		Daha.gear(gears, p + b * Vector3(0.05 * s, -0.95, 1.45), b * Basis(Vector3.UP, PI * 0.5), 0.68, 0.22, Daha.COPPER, -1.0 * s, 10)
	return d

# ---------------------------------------------------------------------------
# Tata letak
# ---------------------------------------------------------------------------

func _layout_custom() -> void:
	rim = [34.0, 13.0, 1.5]
	gate_pos["SUNDIAL"] = Vector2(0, H * 0.5 - 16.0)
	gate_pos["GEARWOOD"] = Vector2(-W * 0.5 + 16.0, hub.y)
	gate_pos["SANDS"] = Vector2(W * 0.5 - 16.0, hub.y)
	waters.append([Rect2(hub - Vector2.ONE * (C_OUT + 1.0), Vector2.ONE * (C_OUT + 1.0) * 2.0), -1.3])
	plazas = [[hub, 28.0], [at(0, 88), 22.0], [at(45, 90), 23.0], [at(315, 90), 15.0]]
	_street(at(180, 20), gate_pos["SUNDIAL"], 9.0)
	_street(at(270, 20), gate_pos["GEARWOOD"], 8.5)
	_street(at(90, 20), gate_pos["SANDS"], 8.5)
	_street(at(0, 20), at(0, 84), 8.5)
	for d in [60, 120, 150, 210, 240, 300]:
		_street(at(d, R1), at(d, R2 + (20.0 if d in [120, 240] else 0.0)), 5.5)
	var l := C_OUT - C_IN + 8.0
	var m := (C_IN + C_OUT) * 0.5
	for s in [-1.0, 1.0]:
		bridges.append([Rect2(hub.x - 4.9, hub.y + s * m - l * 0.5, 9.8, l), 0.05, 1.2, "z"])
		bridges.append([Rect2(hub.x + s * m - l * 0.5, hub.y - 4.9, l, 9.8), 0.05, 1.2, "x"])
	walk_points = [hub, at(180, 90)]
	reserved = []

func _shape(p: Vector2, h: float) -> float:
	var r := p.distance_to(hub)
	var ring := smoothstep(C_IN - 1.2, C_IN, r) * (1.0 - smoothstep(C_OUT, C_OUT + 1.2, r))
	return lerpf(h, -3.6, ring)

func _ring_paved(p: Vector2) -> float:
	var r := p.distance_to(hub)
	var a := 1.0 - smoothstep(2.9, 4.1, absf(r - R1))
	if absf(deg_of(p)) > KERATON:
		a = maxf(a, 1.0 - smoothstep(2.6, 3.8, absf(r - R2)))
	return a

func paved(x: float, z: float) -> float:
	var a := _ring_paved(Vector2(x, z))
	return a if a >= 1.0 else maxf(a, super(x, z))

func road_bite(p: Vector2, half: Vector2, rot: float) -> float:
	var out := super(p, half, rot)
	for q in [[R1, 3.4, 0.0], [R2, 3.1, KERATON]]:
		if absf(deg_of(p)) < float(q[2]):
			continue
		for ix in 5:
			for iz in 5:
				var o := Basis(Vector3.UP, rot) * Vector3((ix * 0.5 - 1.0) * half.x, 0, (iz * 0.5 - 1.0) * half.y)
				out = maxf(out, float(q[1]) - absf((p + Vector2(o.x, o.z)).distance_to(hub) - float(q[0])))
	return out

func _near_path(p: Vector2, margin: float) -> bool:
	var r := p.distance_to(hub)
	if absf(r - R1) < 3.6 + margin or (absf(r - R2) < 3.3 + margin and absf(deg_of(p)) > KERATON):
		return true
	return super(p, margin)

# ---------------------------------------------------------------------------
# Bangunan
# ---------------------------------------------------------------------------

func _build_custom() -> void:
	var teal := Color(0.12, 0.40, 0.44)
	var red := Color(0.66, 0.14, 0.11)
	var gold := Color(0.92, 0.72, 0.26)
	var stone := Nusa.ANDESITE.lightened(0.16)
	for br in bridges:
		_arch(br, stone)
	# --- tepi kanal
	for i in 96:
		var d := i * 360.0 / 96.0
		for r in [C_IN - 0.5, C_OUT + 0.5]:
			var p := at(d, r)
			var skip := false
			for br in bridges:
				if (br[0] as Rect2).grow(-0.4).has_point(p):
					skip = true
			if not skip:
				skin = "ashlar"
				var ln: float = TAU * r / 96.0 + 0.25
				box(Vector3(p.x, -3.4, p.y), Vector3(ln, 3.75, 1.1), stone.darkened(0.12), -deg_to_rad(d))
				skin = ""
				w.call("add_solid", [p, ln * 0.6, Vector2(ln * 0.5, 0.55), -deg_to_rad(d)])
	# --- menara jam besar di pusat, angka menyala di lantai alun-alun
	Daha.tower(self, gears, hub.x, hub.y, 12.0, 40.0, 0.0, 5)
	for i in 12:
		var d := i * 30.0
		var big := i % 3 == 0
		var p := at(d, 23.0)
		skin = "plain"
		box(Vector3(p.x, gy(p.x, p.y) - 0.05, p.y), Vector3(0.9 if big else 0.5, 0.14, 3.6 if big else 2.2), Daha.TEAL, -deg_to_rad(d), 1.3)
		skin = ""
		var q := at(d + 15.0, 30.0)
		if i % 2 == 0:
			lamp(q.x, q.y, i % 4 == 0)
		else:
			banner(q.x, q.y, [teal, red, gold][(i / 2) % 3], 7.0)
	# --- kincir air di kanal
	for d in [30, 75, 135, 160, 205, 245, 285, 330]:
		var p := at(d, C_IN + 3.4)
		water_wheel(p.x, p.y, -deg_to_rad(d) + PI * 0.5, 3.6)
	# --- tembok kota melingkar dengan dua belas menara penanda jam
	for i in 120:
		var d := i * 3.0 + 1.5
		var skip := false
		for g in [90.0, 180.0, 270.0]:
			if absf(d - g) < 4.4:
				skip = true
		if skip:
			continue
		var p := at(d, WALL)
		var y := gy(p.x, p.y) - 0.6
		var ln: float = TAU * WALL / 120.0 + 0.5
		var rot := -deg_to_rad(d)
		skin = "brick"
		box(Vector3(p.x, y, p.y), Vector3(ln, 6.4, 1.9), Nusa.BRICK, rot)
		skin = "ashlar"
		box(Vector3(p.x, y, p.y), Vector3(ln, 1.2, 2.4), Nusa.ANDESITE.lightened(0.1), rot)
		box(Vector3(p.x, y + 6.4, p.y), Vector3(ln, 0.45, 2.5), stone, rot)
		skin = ""
		w.call("add_solid", [p, ln * 0.6, Vector2(ln * 0.5, 1.2), rot])
		if i % 2 == 0:
			Nusa.ratna(self, Vector3(p.x, y + 6.85, p.y), 0.6, stone)
	for i in 12:
		var d := i * 30.0
		if i in [3, 6, 9]:
			continue
		var p := at(d, WALL)
		Daha.tower(self, gears, p.x, p.y, 4.6, 11.0, -deg_to_rad(d), 3)
	Nusa.bentar(self, hub.x, hub.y + WALL, 0.0, 1.5, Nusa.BRICK, 10.5)
	Nusa.bentar(self, hub.x - WALL, hub.y, PI * 0.5, 1.5, Nusa.BRICK, 10.5)
	Nusa.bentar(self, hub.x + WALL, hub.y, PI * 0.5, 1.5, Nusa.BRICK, 10.5)
	for s in [-1.0, 1.0]:
		Biomes._arca_base(w, self, s * 10.0, hub.y + WALL + 8.0, 0.0, 3.6)
		Daha.gong(self, s * 13.0, hub.y + WALL - 12.0, PI, 1.4)
	_keraton(teal, red, gold, stone)
	# --- gelanggang (jam 1.30) dan panggung kelir (jam 10.30)
	var cp := at(45, 91)
	colosseum(cp.x, cp.y, 19.0, 17.0, Nusa.ANDESITE.lightened(0.08))
	var ga := at(45, 69.5)
	interact(ga.x, ga.y, "Gelanggang", "npc", "", true, {"nid": "ROLE:GUARD"})
	var sp := at(315, 96)
	Daha.stage(w, self, sp.x, sp.y, atan2(hub.x - sp.x, hub.y - sp.y), 1.1)
	# --- layanan di tengah tiap juring, menghadap menara
	for e in [[105, "Balai Kota", "hall", {}, 0], [135, "Besalen Roda Gigi", "smith", {}, 1], [165, "Penginapan Dua Belas", "inn", {"inn": 1}, 0], [195, "Pasar · Toko", "shop", {}, 1],
			[225, "Kedai Besar · Wedang Jam", "bar", {}, 0], [255, "Penginapan Jarum Panjang", "inn", {"inn": 0}, 1], [285, "Kedai Kecil · Kopi Detik", "bar_small", {}, 5]]:
		var p := at(float(e[0]), 83.0)
		var h := big_house(p.x, p.y, atan2(hub.x - p.x, hub.y - p.y), Color(1, 1, 1), int(e[4]))
		interact(h.x, h.y, str(e[1]), "enter", str(e[2]), true, e[3])
		footpaths.append([h, at(float(e[0]), R1 + 3.0), 1.4])
		if str(e[2]) == "smith":
			smoke(Vector3(p.x, 8.5, p.y))
	var tp := at(75, 88)
	Nusa.candi(self, tp.x, tp.y, 9.5, atan2(hub.x - tp.x, hub.y - tp.y), Nusa.ANDESITE.lightened(0.1), 4)
	var ti := at(75, 78)
	interact(ti.x, ti.y, "Candi Tabib", "npc", "", true, {"nid": "ROLE:TEMPLE"})
	for i in 12:
		var q := at(188.0 + (i % 6) * 5.4, 71.0 + (i / 6) * 24.0)
		if not _near_path(q, 1.5) and not w.call("blocked_by_solid", q, 2.0):
			stall(q.x, q.y, deg_to_rad(188.0 + (i % 6) * 5.4), [red, gold, teal, Color(0.90, 0.86, 0.76)][i % 4])
	_ring_houses()
	# --- sawah berteras dan lumbung di luar tembok
	for sx in [-1.0, 1.0]:
		for q in [[-112.0, 58.0, -1.0], [104.0, 58.0, 1.0]]:
			var x0 := 158.0 if sx > 0.0 else -216.0
			_sawah(Rect2(x0, q[0], 58.0, q[1]), Vector2(sx, 0), 4)
			var bz: float = q[0] + (q[1] + 10.0 if q[2] < 0.0 else -10.0)
			Nusa.house(self, sx * 184.0, bz, PI if q[2] < 0.0 else 0.0, 2, false, rng)
	# --- taman dan pepohonan
	for i in 18:
		var p := at(i * 20.0 + 10.0, 56.5)
		if not _near_path(p, 1.0):
			cherry(p.x, p.y, 0.8)
	var tr := []
	for i in 110:
		var p := at(rng.randf() * 360.0, rng.randf_range(70.0, 144.0) if i % 3 != 0 else rng.randf_range(158.0, 200.0))
		if not _in_field(p, 3.0) and absf(p.x) < W * 0.5 - 12.0 and absf(p.y) < H * 0.5 - 12.0:
			tr.append(p)
	trees(tr, 5.0, 7.5)
	Daha.flush(w, gears)

## Keraton ramalan di arah jam 12: gapura, pendopo kembar, bangsal agung, gunungan emas, dan candi leluhur.
func _keraton(teal: Color, _red: Color, gold: Color, stone: Color) -> void:
	var z := hub.y
	Nusa.bentar(self, 0, z - 74.0, 0.0, 1.0, Nusa.BRICK, 11.0)
	for s in [-1.0, 1.0]:
		Nusa.pendopo(self, s * 27.0, z - 88.0, 0.0, 18.0, 13.0)
		Daha.gunungan(w, Vector3(s * 14.0, gy(s * 14.0, z - 104.0) - 0.1, z - 104.0), 9.0, -s * 0.25)
		w.call("add_solid", [Vector2(s * 14.0, z - 104.0), 3.6, Vector2(3.4, 0.5), -s * 0.25])
		for i in 3:
			lamp(s * 7.5, z - 80.0 - i * 9.0, i == 1)
		for i in 3:
			banner(s * (22.0 + i * 8.0), z - 77.0, teal if i % 2 == 0 else gold, 7.0)
		Nusa.beringin(self, s * 50.0, z - 92.0, 3.6)
		Daha.gong(self, s * 10.5, z - 95.0, 0.0, 1.1)
	# bangsal agung bertingkat
	var zz := z - 122.0
	var y := gy(0, zz) - 0.6
	skin = "ashlar"
	box(Vector3(0, y, zz), Vector3(44, 1.4, 26), stone)
	box(Vector3(0, y + 1.4, zz), Vector3(38, 0.8, 21), stone.lightened(0.08))
	for i in 4:
		box(Vector3(0, y, zz + 13.4 + (3 - i) * 0.6), Vector3(12, 0.55 + i * 0.42, 0.65), stone.lightened(0.12))
	skin = "woodv"
	box(Vector3(0, y + 2.2, zz - 1.0), Vector3(30, 5.0, 14), Nusa.TEAK.lightened(0.05))
	for i in 8:
		var x := -17.5 + i * 5.0
		box(Vector3(x, y + 2.2, zz + 9.0), Vector3(0.6, 5.2, 0.6), Nusa.TEAK.darkened(0.1))
	skin = "plain"
	for i in 8:
		var x := -17.5 + i * 5.0
		box(Vector3(x, y + 3.0, zz + 9.0), Vector3(0.72, 0.25, 0.72), gold)
		box(Vector3(x, y + 6.6, zz + 9.0), Vector3(0.72, 0.25, 0.72), gold)
	for i in 5:
		var x := -11.0 + i * 5.5
		box(Vector3(x, y + 2.4, zz + 6.05), Vector3(2.4, 3.9, 0.16), Color(1.0, 0.78, 0.42) if i != 2 else Color(0.34, 0.20, 0.12), 0.0, 0.7 if i != 2 else 0.0)
		box(Vector3(x, y + 6.3, zz + 6.1), Vector3(3.0, 0.3, 0.3), gold)
	skin = ""
	Nusa.joglo_roof(self, Vector3(0, y + 7.4, zz - 0.5), 0.0, 42.0, 24.0, Nusa.TERRA, 1.25)
	Daha.dial(self, gears, Vector3(0, y + 11.6, zz + 8.2), Basis(Vector3.RIGHT, -0.35), 2.6)
	w.call("add_solid", [Vector2(0, zz), 25.0, Vector2(22, 13), 0.0])
	interact(0, zz + 16.5, "Keraton Ramalan · Prabu Jayabaya", "enter", "palace")
	interact(-27.0, z - 79.5, "Gudang Kota", "npc", "", true, {"nid": "ROLE:BANK"})

## Rumah warga di kedua sisi jalan lingkar.
func _ring_houses() -> void:
	var n := 0
	for i in 10:
		var base := 30.0 + i * 30.0
		for e in [[7.5, R2 - 11.0, true], [15.0, R2 - 11.5, true], [22.5, R2 - 11.0, true], [6.5, R2 + 11.0, false], [14.0, R2 + 11.5, false], [22.0, R2 + 11.0, false], [5.0, 84.0, true], [25.0, 84.0, true]]:
			var d: float = base + float(e[0])
			var r: float = e[1]
			if (r > 100.0 and absf(wrapf(d, -180.0, 180.0)) < KERATON + 6.0) or absf(wrapf(d - 45.0, -180.0, 180.0)) < 17.0 or absf(wrapf(d - 315.0, -180.0, 180.0)) < 17.0:
				continue
			var p := at(d, r)
			if paved(p.x, p.y) > 0.02 or w.call("blocked_by_solid", p, 5.6):
				continue
			# rumah menghadap jalan lingkar terdekat
			var out := (p - hub).normalized()
			var face := out if r > 100.0 and bool(e[2]) else -out
			if road_bite(p, Vector2(5.0, 4.6), atan2(face.x, face.y)) > 1.5:
				continue
			var small := (n + i) % 3 == 0
			var door := big_house(p.x, p.y, atan2(face.x, face.y), Color(1, 1, 1), 4 + n % 2 if small else n % 4)
			interact(door.x, door.y, "Rumah" if small else "Rumah Besar", "enter", "home" if small else "house2", false)
			footpaths.append([door, door + face * 4.0, 1.0])
			n += 1
			if n % 3 == 0:
				var lp := at(d + 3.6, (R2 if r > 100.0 else R1) + (4.6 if r < R2 and r < 100.0 else -4.4 if r < R2 else 4.4))
				if not w.call("blocked_by_solid", lp, 0.6):
					lamp(lp.x, lp.y, false)
