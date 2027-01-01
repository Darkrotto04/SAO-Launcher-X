extends RefCounted
## Kota 3D Floor 1 (Sunda Land, Benteng Tumapel, Desa Tarik, Pelabuhan Hujung Galuh), mengikuti
## concept art pemilik. Menyediakan bentuk tanah (teras, kanal, pantai), jalan berbatu, air,
## jembatan, dinding, lalu membangun bangunan, dekorasi, warga yang berjalan dan titik layanan.
##
## Koordinat: x = timur, z = selatan (sama dengan minimap). Pusat kota = (0, 0).

const B := "res://assets/props/buildings/"
const N := "res://assets/props/nature/"
const PR := "res://assets/props/props/"
const KS := 7.5
const Chars = preload("res://scripts/chars.gd")
const People = preload("res://scripts/people.gd")
const Trees = preload("res://scripts/trees.gd")
const Surf = preload("res://scripts/surf.gd")
const Monument = preload("res://scripts/monument.gd")
const Guards = preload("res://scripts/guards.gd")

const CITY_DATA := {
	"TOWN": {"W": 520.0, "H": 250.0, "hub": Vector2(0, 14)},
	"FORTRESS": {"W": 520.0, "H": 270.0, "hub": Vector2(0, 20)},
	"SYLVARIA": {"W": 520.0, "H": 270.0, "hub": Vector2(10, 18)},
	"PORT": {"W": 340.0, "H": 450.0, "hub": Vector2(-10, 40)},
}

## Bukit villa berkontur (3 teras + tangga) di luar tembok kota.
## side "e": u ke timur mulai x0; side "n": u ke utara mulai z0. vc = pusat sepanjang tepi, ve = posisi jalan masuk.
const HILL := {
	"TOWN": {"side": "e", "o": 160.0, "D": 72.0, "L": 176.0, "vc": 0.0, "ve": 14.0},
	"FORTRESS": {"side": "e", "o": 160.0, "D": 72.0, "L": 166.0, "vc": 12.0, "ve": 20.0},
	"SYLVARIA": {"side": "e", "o": 160.0, "D": 72.0, "L": 176.0, "vc": 0.0, "ve": 12.0},
	"PORT": {"side": "n", "o": -140.0, "D": 57.0, "L": 112.0, "vc": -4.0, "ve": -20.0},
}
const HILL_STEP := 3.2

var w: Node3D                 # world.gd
var id := "TOWN"
var W := 320.0
var H := 250.0
var hub := Vector2.ZERO
var waters: Array = []        # [Rect2, level]
var bridges: Array = []       # lengkung: [Rect2, tinggi ujung, tinggi lengkung, arah jalan "x"/"z"]; dermaga datar: [Rect2, tinggi lantai]
var streets: Array = []       # [Vector2 a, Vector2 b, half_width]
var plazas: Array = []        # [Vector2 c, radius]
var terraces: Array = []      # [Rect2, height]  (tepi: dinding penahan, kecuali celah tangga)
var canals: Array = []        # [Rect2] tanah diturunkan
var sand_zone := Rect2()      # pantai
var interacts: Array = []     # {pos: Vector3, label: String, action: String}
var gate_pos := {}            # tetangga -> Vector2
var wall_rect := Rect2()      # dinding kota (kosong = tanpa dinding)
var wall_gaps: Array = []     # [side ("n","s","w","e"), coord]
var boats: Array = []         # Node3D, bergoyang
var spinners: Array = []      # [Node3D, speed]
var flyers: Array = []        # {node, c: Vector3, r, speed, t}
var villagers: Array = []     # {node, anim, target: Vector3, speed, wait}
var walk_points: Array = []   # Vector2
var guards: Guards = null     # penjaga gerbang dan regu patroli
var rng := RandomNumberGenerator.new()
var footpaths: Array = []     # [Vector2 a, Vector2 b, half_width] jalan setapak ke rumah
var player_pos := Vector3(99999, 0, 99999)
var graph_pts: Array = []     # Vector2: titik jalan untuk warga
var graph_adj: Array = []     # Array[int] tetangga tiap titik
var _tree_xf := {}            # jenis pohon -> Array[[x, z, skala, rot]]
var hill := {}
var hill_rect := Rect2()
var villa_spots: Array = []   # [Vector2 pusat, rot, nomor, u_strip]
var reserved: Array = []      # Vector2: lahan bangunan khusus (Inn/Bar) yang tidak boleh diisi rumah biasa

var sea_all := false          # laut di semua sisi peta (pulau)
var lava := false             # "air" kota ini adalah lahar
var bare := false             # gunung di cakrawala tanpa hutan pinus
var rim := [26.0, 24.0, 2.0]  # lereng tepi peta: lebar, tinggi, kelengkungan
var inner_rect := Rect2()     # batas rumah fill_streets (kosong = dari dinding / tepi peta)

var _mats := {}
var _batches := {}            # key -> {mesh, xforms: Array}
var _noise := FastNoiseLite.new()

func _init(world: Node3D, city_id: String) -> void:
	w = world
	id = city_id
	var d: Dictionary = _data()
	W = d["W"]
	H = d["H"]
	hub = d["hub"]
	rng.seed = hash(id) + 77
	_noise.seed = hash(id) & 0xfff
	_noise.frequency = 0.012
	if _custom():
		_layout_custom()
		return
	match id:
		"FORTRESS": _layout_ironcrest()
		"SYLVARIA": _layout_sylvaria()
		"PORT": _layout_marisa()
		_: _layout_dawnhold()
	match id:
		"FORTRESS": reserved = [Vector2(30, 52), Vector2(-58, 30), Vector2(40, -8)]
		"SYLVARIA": reserved = [Vector2(60, 0), Vector2(40, 34), Vector2(-70, 30), Vector2(-15, 60)]
		"PORT": reserved = [Vector2(-50, 30), Vector2(-95, 25), Vector2(-20, 90)]
		_: reserved = [Vector2(26, 40), Vector2(70, -10)]
	_layout_hill()

# ===========================================================================
# Tata letak (dipanggil sebelum terrain dibangun)
# ===========================================================================

func _data() -> Dictionary:
	return CITY_DATA.get(id, CITY_DATA["TOWN"])

## Kota Floor 2-3 (town2.gd) mengganti fungsi-fungsi ini.
func _custom() -> bool:
	return false

func _layout_custom() -> void:
	pass

func _build_custom() -> void:
	pass

func _shape(_p: Vector2, h: float) -> float:
	return h

func _street(a: Vector2, b: Vector2, width := 7.0) -> void:
	streets.append([a, b, width * 0.5])

func _layout_dawnhold() -> void:
	wall_rect = Rect2(-130, -100, 260, 196)
	gate_pos["PLAINS"] = Vector2(0, H * 0.5 - 14.0)
	wall_gaps = [["s", 0.0]]
	terraces = [[Rect2(-130, -100, 260, 58), 6.0]]
	canals = [Rect2(-130, -24, 190, 8), Rect2(-54, -24, 8, 120)]
	for c in canals:
		waters.append([c, -1.2])
	plazas = [[hub, 24.0], [Vector2(-22, 52), 11.0], [Vector2(0, -66), 16.0]]
	_street(Vector2(0, 96), Vector2(0, -42), 9.0)       # jalan utama dari gerbang selatan
	_street(Vector2(0, -42), Vector2(0, -70), 10.0)     # tangga agung ke katedral
	_street(Vector2(-125, 14), Vector2(125, 14), 7.0)   # jalan timur-barat
	_street(Vector2(-80, -42), Vector2(-80, -68), 6.0)  # tangga istana
	_street(Vector2(0, 14), Vector2(-22, 52), 5.0)
	_street(Vector2(-22, 52), Vector2(-95, 60), 5.0)
	_street(Vector2(40, 14), Vector2(70, 50), 5.0)
	_street(Vector2(-80, -48), Vector2(85, -48), 5.0)   # jalan teras
	bridges = [[Rect2(-6, -28, 12, 16), 0.05, 0.9, "z"], [Rect2(-58, 8, 16, 12), 0.05, 0.9, "x"], [Rect2(-58, 49, 16, 14), 0.05, 0.9, "x"], [Rect2(-84.5, -28, 9, 16), 0.05, 0.9, "z"]]
	walk_points = [Vector2(0, 80), Vector2(0, 30), Vector2(-40, 14), Vector2(60, 14), Vector2(100, 14), Vector2(-22, 52),
		Vector2(-90, 58), Vector2(55, 40), Vector2(20, -2), Vector2(-20, -2), Vector2(-100, 14)]

func _layout_ironcrest() -> void:
	wall_rect = Rect2(-125, -70, 250, 175)
	gate_pos["WOODS"] = Vector2(0, H * 0.5 - 14.0)
	wall_gaps = [["s", 0.0]]
	terraces = [[Rect2(-125, -70, 250, 34), 9.0]]
	plazas = [[hub, 20.0], [Vector2(-75, 55), 12.0]]
	_street(Vector2(0, 106), Vector2(0, -36), 9.0)
	_street(Vector2(0, -36), Vector2(0, -64), 9.0)
	_street(Vector2(-120, 20), Vector2(120, 20), 7.0)
	_street(Vector2(-75, 20), Vector2(-75, 70), 6.0)
	_street(Vector2(40, 20), Vector2(82, 52), 6.0)
	_street(Vector2(-100, -42), Vector2(100, -42), 5.0)
	walk_points = [Vector2(0, 90), Vector2(0, 40), Vector2(-50, 20), Vector2(50, 20), Vector2(-75, 55), Vector2(-100, 20),
		Vector2(100, 20), Vector2(25, 0), Vector2(-25, 0), Vector2(60, 40)]

func _layout_sylvaria() -> void:
	wall_rect = Rect2(-125, -105, 250, 205)
	gate_pos["WOODS"] = Vector2(0, H * 0.5 - 14.0)
	gate_pos["LAIR"] = Vector2(-W * 0.5 + 14.0, -30.0)
	wall_gaps = [["s", 0.0], ["w", -30.0]]
	canals = [Rect2(-46, -140, 12, 280)]
	waters.append([canals[0], -1.0])
	plazas = [[hub, 16.0], [Vector2(10, -42), 26.0]]
	_street(Vector2(0, 100), hub, 6.0)
	_street(hub, Vector2(10, -30), 6.0)
	_street(Vector2(-W * 0.5 + 14.0, -30), Vector2(-125, -30), 5.0)
	_street(Vector2(-125, -30), Vector2(-20, -30), 5.0)
	_street(Vector2(-110, 12), Vector2(110, 12), 5.0)
	_street(hub, Vector2(78, 62), 4.5)
	_street(Vector2(40, -30), Vector2(80, -62), 4.5)
	bridges = [[Rect2(-51, -36, 22, 12), 0.05, 1.0, "x"], [Rect2(-51, 6, 22, 12), 0.05, 1.0, "x"], [Rect2(-51, 56, 22, 10), 0.05, 1.0, "x"]]
	walk_points = [Vector2(0, 85), Vector2(10, 18), Vector2(-80, 12), Vector2(80, 12), Vector2(10, -25), Vector2(-90, -30),
		Vector2(70, 55), Vector2(60, -50), Vector2(-20, 12), Vector2(30, 40)]

func _layout_marisa() -> void:
	wall_rect = Rect2()
	gate_pos["MINES"] = Vector2(-40, H * 0.5 - 14.0)
	gate_pos["LAKE"] = Vector2(-W * 0.5 + 14.0, 0.0)
	terraces = [[Rect2(-170, -135, 105, 270), 6.0]]
	sand_zone = Rect2(38, -100, 60, 235)
	waters.append([Rect2(62, -240, 200, 480), -1.0])
	plazas = [[hub, 18.0], [Vector2(-110, -10), 12.0]]
	_street(Vector2(-40, H * 0.5 - 14.0), Vector2(-40, 122), 6.0)
	_street(Vector2(-40, 122), Vector2(-40, 60), 6.0)
	_street(Vector2(-40, 60), hub, 6.0)
	_street(Vector2(-156, 0), Vector2(-65, 0), 6.0)
	_street(Vector2(-65, 0), Vector2(55, 30), 6.0)
	_street(hub, Vector2(50, 60), 5.0)
	_street(Vector2(-65, -50), Vector2(30, -50), 5.0)
	_street(Vector2(-65, 60), Vector2(-150, 60), 5.0)
	_street(Vector2(30, -50), Vector2(110, -95), 4.0)
	# dermaga = jembatan di atas air laut
	bridges = [[Rect2(55, 24, 75, 8), 0.6], [Rect2(95, 24, 8, 50), 0.6], [Rect2(122, 0, 8, 32), 0.6], [Rect2(55, 70, 50, 7), 0.6]]
	walk_points = [Vector2(-40, 100), Vector2(-10, 40), Vector2(30, 30), Vector2(80, 28), Vector2(-110, 0), Vector2(-110, 60),
		Vector2(0, -50), Vector2(40, -10), Vector2(-60, 60), Vector2(20, 60)]

## Titik bukit (u menjauhi kota, v sepanjang tepi) ke koordinat dunia.
func hp(u: float, v: float) -> Vector2:
	if str(hill.get("side", "e")) == "n":
		return Vector2(v, float(hill["o"]) - u)
	return Vector2(float(hill["o"]) + u, v)

func _hill_r(u0: float, u1: float, v0: float, v1: float) -> Rect2:
	var a := hp(u0, v0)
	var b := hp(u1, v1)
	return Rect2(minf(a.x, b.x), minf(a.y, b.y), absf(b.x - a.x), absf(b.y - a.y))

func _layout_hill() -> void:
	hill = HILL.get(id, {})
	if hill.is_empty():
		return
	var D: float = hill["D"]
	var L: float = hill["L"]
	var vc: float = hill["vc"]
	var ve: float = hill["ve"]
	var ds := D / 3.0
	hill_rect = _hill_r(0.0, D, vc - L * 0.5, vc + L * 0.5)
	# 3 teras bertingkat (tinggi menumpuk)
	for i in 3:
		terraces.append([_hill_r(i * ds, D, vc - L * 0.5, vc + L * 0.5), HILL_STEP])
	# jalan masuk dari kota + jalan di tiap teras
	if hill["side"] == "e":
		if wall_rect.size.x > 0.0:
			wall_gaps.append(["e", ve])
		_street(Vector2(wall_rect.end.x - 8.0 if wall_rect.size.x > 0.0 else 100.0, ve), hp(1.0, ve), 7.0)
	else:
		_street(Vector2(ve, -50.0), hp(1.0, ve), 6.0)
	for i in 3:
		var us := i * ds + 3.2
		_street(hp(us, vc - L * 0.5 + 6.0), hp(us, vc + L * 0.5 - 6.0), 5.0)
		_street(hp(i * ds - 2.0, ve), hp(us, ve), 5.0)
	# jalan jauh di ujung (tangga kedua)
	var vf := vc + L * 0.5 - 12.0
	for i in range(1, 3):
		_street(hp(i * ds - 2.0, vf), hp(i * ds + 3.2, vf), 4.0)
	# 10 kapling villa: 4 + 3 + 3
	var per := [4, 3, 3]
	var num := 1
	for i in 3:
		var cands := []
		var v := vc - L * 0.5 + 14.0
		while v <= vc + L * 0.5 - 14.0:
			if absf(v - ve) >= 17.0 and absf(v - vf) >= 17.0:
				cands.append(v)
			v += 24.0
		var n: int = per[i]
		for k in n:
			var idx := int(round(float(k) * float(cands.size() - 1) / float(maxi(n - 1, 1))))
			var cv: float = cands[clampi(idx, 0, cands.size() - 1)]
			var center := hp(i * ds + 11.0, cv)
			var face := hp(i * ds, cv) - hp(i * ds + 1.0, cv)   # menghadap ke kota (turun)
			villa_spots.append([center, atan2(face.x, face.y), num, i * ds])
			reserved.append(center)
			num += 1
	walk_points.append(hp(4.0, ve))
	walk_points.append(hp(ds + 4.0, vc))

# ===========================================================================
# Bentuk tanah & jalan
# ===========================================================================

func _rect_dist(p: Vector2, r: Rect2) -> float:
	var dx: float = maxf(maxf(r.position.x - p.x, p.x - r.end.x), 0.0)
	var dz: float = maxf(maxf(r.position.y - p.y, p.y - r.end.y), 0.0)
	return sqrt(dx * dx + dz * dz)

func height(x: float, z: float) -> float:
	var p := Vector2(x, z)
	var h := _noise.get_noise_2d(x, z) * 0.6
	for t in terraces:
		var r: Rect2 = t[0]
		var d := _rect_dist(p, r)
		h += float(t[1]) * (1.0 - smoothstep(0.0, 2.5, d))
	match id:
		"FORTRESS":
			# tebing gunung di belakang kastil
			h += pow(1.0 - smoothstep(-H * 0.5, -H * 0.5 + 60.0, z), 1.6) * 40.0
		"SYLVARIA":
			h += _noise.get_noise_2d(x * 0.5 + 99.0, z * 0.5) * 2.0
			# bukit tebing air terjun di utara
			h += (1.0 - smoothstep(-H * 0.5 + 10.0, -H * 0.5 + 34.0, z)) * 16.0 * (1.0 - smoothstep(0.0, 1.0, absf(x + 40.0) / 160.0))
		"PORT":
			# pantai turun ke laut di timur, tanjung mercusuar di timur laut
			var sea := smoothstep(50.0, 95.0, x)
			var cape := (1.0 - smoothstep(-80.0, -55.0, z)) * (1.0 - smoothstep(120.0, 150.0, x))
			h = lerpf(h, -5.0, sea * (1.0 - cape))
			h += cape * 9.0 * smoothstep(60.0, 100.0, x)
	h = _shape(p, h)
	for c in canals:
		var r2: Rect2 = c
		var dc := _rect_dist(p, r2)
		h = lerpf(h, -3.6, 1.0 - smoothstep(0.0, 1.2, dc))
	# gunung di tepi peta (kecuali laut Hujung Galuh di timur)
	var edge: float = minf(minf(x + W * 0.5, W * 0.5 - x), minf(z + H * 0.5, H * 0.5 - z))
	if id == "PORT":
		edge = minf(minf(x + W * 0.5, z + H * 0.5), H * 0.5 - z)
		if x > 60.0:
			edge = 99.0
	var mount := pow(1.0 - smoothstep(0.0, float(rim[0]), edge), float(rim[2])) * float(rim[1])
	if rim[2] < 2.0:
		mount *= 1.0 + _noise.get_noise_2d(x * 1.6 + 7.0, z * 1.6) * 0.9
	if sea_all:
		mount = 0.0      # kota pulau: laut di semua sisi
	if mount > 0.0:
		# lereng gunung dibuka di sekitar gerbang supaya lingkarannya bisa diinjak
		for g in gate_pos:
			mount *= smoothstep(6.0, 15.0, p.distance_to(gate_pos[g]))
	h += mount
	return h

func _seg_paved(p: Vector2, list: Array, best: float) -> float:
	for st in list:
		var a: Vector2 = st[0]
		var b: Vector2 = st[1]
		var hw: float = st[2]
		var m := hw + 1.0
		if p.x < minf(a.x, b.x) - m or p.x > maxf(a.x, b.x) + m or p.y < minf(a.y, b.y) - m or p.y > maxf(a.y, b.y) + m:
			continue
		var ab := b - a
		var t: float = clampf((p - a).dot(ab) / maxf(ab.length_squared(), 0.001), 0.0, 1.0)
		var d := p.distance_to(a + ab * t)
		best = maxf(best, 1.0 - smoothstep(hw - 0.6, hw + 0.6, d))
		if best >= 1.0:
			return 1.0
	return best

func paved(x: float, z: float) -> float:
	var p := Vector2(x, z)
	if _on_court(p) or on_stairs(p) or _near_apron(p):
		return 1.0
	var best := _seg_paved(p, streets, 0.0)
	if best >= 1.0:
		return 1.0
	best = _seg_paved(p, footpaths, best)
	for pl in plazas:
		var d2: float = p.distance_to(pl[0])
		best = maxf(best, 1.0 - smoothstep(float(pl[1]) - 0.8, float(pl[1]) + 0.8, d2))
	return best

func sand(x: float, z: float) -> float:
	if sand_zone.size.x <= 0.0:
		return 0.0
	return 1.0 - smoothstep(0.0, 7.0, _rect_dist(Vector2(x, z), sand_zone.grow(-5.0)) + _noise.get_noise_2d(x * 3.0, z * 3.0) * 11.0)

func palette() -> Dictionary:
	match id:
		"FORTRESS":
			return {"top": Color(0.32, 0.42, 0.6), "hor": Color(0.74, 0.76, 0.8), "sun": Color(1.0, 0.9, 0.78), "fog": Color(0.7, 0.72, 0.76), "fogd": 0.006,
				"ga": Color(0.36, 0.46, 0.26), "gb": Color(0.46, 0.5, 0.3), "dirt": Color(0.34, 0.33, 0.33), "rock": Color(0.4, 0.4, 0.42), "sand": Color(0.6, 0.56, 0.5)}
		"SYLVARIA":
			return {"top": Color(0.3, 0.55, 0.78), "hor": Color(0.7, 0.84, 0.72), "sun": Color(1.0, 0.95, 0.8), "fog": Color(0.6, 0.74, 0.6), "fogd": 0.006,
				"ga": Color(0.25, 0.5, 0.18), "gb": Color(0.38, 0.58, 0.22), "dirt": Color(0.5, 0.4, 0.28), "rock": Color(0.5, 0.5, 0.46), "sand": Color(0.62, 0.56, 0.42)}
		"PORT":
			return {"top": Color(0.22, 0.52, 0.92), "hor": Color(0.78, 0.9, 0.98), "sun": Color(1.0, 0.95, 0.85), "fog": Color(0.8, 0.9, 0.97), "fogd": 0.0025,
				"ga": Color(0.38, 0.62, 0.24), "gb": Color(0.55, 0.7, 0.3), "dirt": Color(0.66, 0.62, 0.56), "rock": Color(0.55, 0.52, 0.48), "sand": Color(0.92, 0.84, 0.62)}
		_:
			return {"top": Color(0.28, 0.54, 0.92), "hor": Color(0.9, 0.86, 0.76), "sun": Color(1.0, 0.93, 0.8), "fog": Color(0.86, 0.88, 0.9), "fogd": 0.003,
				"ga": Color(0.38, 0.62, 0.22), "gb": Color(0.55, 0.7, 0.28), "dirt": Color(0.74, 0.7, 0.62), "rock": Color(0.75, 0.72, 0.66), "sand": Color(0.84, 0.78, 0.6)}

## Warna batu jalan (dipakai shader).
func cobble() -> Color:
	match id:
		"FORTRESS": return Color(0.36, 0.35, 0.36)
		"SYLVARIA": return Color(0.55, 0.47, 0.35)
		"PORT": return Color(0.7, 0.66, 0.6)
	return Color(0.8, 0.76, 0.68)

# ===========================================================================
# Bantuan membangun
# ===========================================================================

## Bahan untuk benda berikutnya ("" = ditebak dari warna, "plain" = polos).
var skin := ""

func _skinned(shape: String, c: Color, emit: float, size: Vector3) -> String:
	if emit > 0.0:
		return ""
	var k := skin if skin != "" else Surf.guess(shape, c)
	if k == "plain":
		return ""
	if k == "tile" and skin == "" and id == "SYLVARIA":
		return "shingle"
	if k == "wood" and size.y > maxf(size.x, size.z):
		return "woodv"
	if skin == "" and shape == "box" and maxf(size.x, maxf(size.y, size.z)) < 0.9 and k != "wood":
		return ""
	return k

func _mat(c: Color, rough := 0.85, emit := 0.0, metal := 0.0) -> StandardMaterial3D:
	var key := "%s|%s|%s|%s" % [c, rough, emit, metal]
	if _mats.has(key):
		return _mats[key]
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	m.metallic = metal
	if c.a < 0.999:
		m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	if emit > 0.0:
		m.emission_enabled = true
		m.emission = Color(c.r, c.g, c.b)
		m.emission_energy_multiplier = emit
	_mats[key] = m
	return m

func gy(x: float, z: float) -> float:
	return w.call("height_at", x, z)

## Tambah salinan mesh ke batch (MultiMesh) — sedikit draw call untuk banyak benda.
func _batch(key: String, mesh: Mesh, xf: Transform3D) -> void:
	if not _batches.has(key):
		_batches[key] = {"mesh": mesh, "xf": []}
	(_batches[key]["xf"] as Array).append(xf)

func _flush() -> void:
	for k in _batches:
		var b: Dictionary = _batches[k]
		var xfs: Array = b["xf"]
		var mm := MultiMesh.new()
		mm.transform_format = MultiMesh.TRANSFORM_3D
		mm.mesh = b["mesh"]
		mm.instance_count = xfs.size()
		for i in xfs.size():
			mm.set_instance_transform(i, xfs[i])
		var mmi := MultiMeshInstance3D.new()
		mmi.multimesh = mm
		w.add_child(mmi)
	_batches.clear()

var _unit_box: BoxMesh
var _unit_cyl: CylinderMesh
var _unit_cone: CylinderMesh
var _unit_sph: SphereMesh

func _units() -> void:
	_unit_box = BoxMesh.new()
	_unit_cyl = CylinderMesh.new()
	_unit_cyl.radial_segments = 14
	_unit_cyl.rings = 1
	_unit_cyl.top_radius = 0.5
	_unit_cyl.bottom_radius = 0.5
	_unit_cyl.height = 1.0  # bawaan Godot 2.0: tanpa ini semua tiang dan menara dua kali lebih tinggi
	_unit_cone = CylinderMesh.new()
	_unit_cone.radial_segments = 14
	_unit_cone.rings = 1
	_unit_cone.top_radius = 0.001
	_unit_cone.bottom_radius = 0.5
	_unit_cone.height = 1.0
	_unit_sph = SphereMesh.new()
	_unit_sph.radial_segments = 14
	_unit_sph.rings = 8
	_unit_sph.radius = 0.5
	_unit_sph.height = 1.0

## Kotak berwarna (pusat bawah di pos), dibatch per warna.
func box(pos: Vector3, size: Vector3, c: Color, rot := 0.0, emit := 0.0) -> void:
	_prim_batch("box", _unit_box, c, Transform3D(Basis(Vector3.UP, rot) * Basis().scaled(size), pos + Vector3(0, size.y * 0.5, 0)), emit)

func _prim_batch(kind: String, unit: Mesh, c: Color, xf: Transform3D, emit := 0.0) -> void:
	var sk := _skinned(kind, c, emit, xf.basis.get_scale())
	var key := "%s%s%s%s" % [kind, c, emit, sk]
	var mesh: Mesh
	if _batches.has(key):
		mesh = _batches[key]["mesh"]
	else:
		mesh = unit.duplicate()
		(mesh as PrimitiveMesh).material = _mat(c, 0.08, 0.0, 0.35) if sk == "glass" else Surf.mat(sk, c, kind in ["cyl", "cone"]) if sk != "" else _mat(c, 0.85, emit)
	_batch(key, mesh, xf)

func cyl(pos: Vector3, r: float, h: float, c: Color, emit := 0.0) -> void:
	_prim_batch("cyl", _unit_cyl, c, Transform3D(Basis().scaled(Vector3(r * 2.0, h, r * 2.0)), pos + Vector3(0, h * 0.5, 0)), emit)

func cone(pos: Vector3, r: float, h: float, c: Color, emit := 0.0) -> void:
	_prim_batch("cone", _unit_cone, c, Transform3D(Basis().scaled(Vector3(r * 2.0, h, r * 2.0)), pos + Vector3(0, h * 0.5, 0)), emit)

func sph(pos: Vector3, r: Vector3, c: Color, emit := 0.0) -> void:
	_prim_batch("sph", _unit_sph, c, Transform3D(Basis().scaled(r * 2.0), pos), emit)

## Model KayKit di tanah, dengan warna opsional (dikalikan).
func model(path: String, x: float, z: float, s: float, rot := 0.0, solid := -1.0, tint := Color(1, 1, 1), y_off := 0.0) -> Node3D:
	if solid >= 3.0 and solid <= 9.0 and path.begins_with(B):
		var half := _foot(path, s, solid)
		var q := off_road(Vector2(x, z), half, rot)
		if q != Vector2(x, z):
			_moved.append([Vector2(x, z), q - Vector2(x, z), half.length() + 5.0])
			x = q.x
			z = q.y
	w.set("kit_tint", tint)
	var n: Node3D = w.call("place", path, x, z, s, rot, solid, -y_off)
	w.set("kit_tint", Color(1, 1, 1))
	if solid >= 4.0 and path.begins_with(B):
		_footpath_to(Vector2(x, z))
	if n and tint != Color(1, 1, 1):
		_tint(n, tint)
	return n

## Setengah ukuran alas model kota.
func _foot(path: String, s: float, r: float) -> Vector2:
	var e := Vector2.ZERO
	for pt in w.call("_mesh_parts", path):
		var bb: AABB = (pt[1] as Transform3D) * (pt[0] as Mesh).get_aabb()
		e = e.max(Vector2(maxf(absf(bb.position.x), absf(bb.end.x)), maxf(absf(bb.position.z), absf(bb.end.z))) * s)
	return e if e.x > 0.5 else Vector2(r, r) * 0.8

func _tint(n: Node, c: Color) -> void:
	if n is MeshInstance3D:
		var mi := n as MeshInstance3D
		if mi.mesh:
			for i in mi.mesh.get_surface_count():
				var m := mi.get_active_material(i)
				if m is StandardMaterial3D:
					var key := "tint%s%s" % [m.get_instance_id(), c]
					if not _mats.has(key):
						var d: StandardMaterial3D = m.duplicate()
						d.albedo_color = d.albedo_color * c
						_mats[key] = d
					mi.set_surface_override_material(i, _mats[key])
	for ch in n.get_children():
		_tint(ch, c)

# --- Bangunan tidak memakan jalan ---------------------------------------------------------------

## Jarak ruas a-b (koordinat lokal) ke kotak setengah ukuran h yang berpusat di nol.
static func _seg_box(a: Vector2, b: Vector2, h: Vector2) -> float:
	var r := Rect2(-h, h * 2.0)
	if r.has_point(a) or r.has_point(b):
		return 0.0
	var c := [Vector2(-h.x, -h.y), Vector2(h.x, -h.y), Vector2(h.x, h.y), Vector2(-h.x, h.y)]
	var best := INF
	for i in 4:
		var p: Vector2 = c[i]
		var q: Vector2 = c[(i + 1) % 4]
		if Geometry2D.segment_intersects_segment(a, b, p, q) != null:
			return 0.0
		best = minf(best, Geometry2D.get_closest_point_to_segment(p, a, b).distance_to(p))
	for e in [a, b]:
		best = minf(best, (e as Vector2).distance_to((e as Vector2).clamp(-h, h)))
	return best

## Seberapa dalam (m) kotak bangunan masuk ke jalan, alun-alun, pelataran, atau tangga. 0 = bebas.
func road_bite(p: Vector2, half: Vector2, rot: float) -> float:
	var out := 0.0
	var rad := half.length()
	var inv := func(q: Vector2) -> Vector2:
		var d := q - p
		return Vector2(d.x * cos(rot) - d.y * sin(rot), d.x * sin(rot) + d.y * cos(rot))
	for st in streets:
		var hw: float = st[2]
		if Geometry2D.get_closest_point_to_segment(p, st[0], st[1]).distance_to(p) > rad + hw:
			continue
		out = maxf(out, hw - _seg_box(inv.call(st[0]), inv.call(st[1]), half))
	var spots := plazas.duplicate()
	if not tele.is_empty():
		spots.append([tele["p"], float(tele["r"]) + 1.2])
	for pl in spots:
		if (pl[0] as Vector2).distance_to(p) < rad + float(pl[1]):
			var c: Vector2 = inv.call(pl[0])
			out = maxf(out, float(pl[1]) - c.distance_to(c.clamp(-half, half)))
	for sr in stairs:
		if (sr["rect"] as Rect2).grow(rad).has_point(p):
			var c: Vector2 = p.clamp((sr["rect"] as Rect2).position, (sr["rect"] as Rect2).end)
			var l: Vector2 = inv.call(c)
			out = maxf(out, 2.0 - l.distance_to(l.clamp(-half, half)))
	return out

## Lahan bangunan yang sudah dipakai: [titik, jari-jari].
var _lots: Array = []
## Bangunan yang digeser: [titik asal, geseran]; dipakai interact() supaya pintunya ikut pindah.
var _moved: Array = []
const ROAD_GAP := 0.4

func _lot_ok(p: Vector2, half: Vector2, rot: float) -> bool:
	if road_bite(p, half + Vector2.ONE * ROAD_GAP, rot) > 0.05:
		return false
	for l in _lots:
		if (l[0] as Vector2).distance_to(p) < float(l[1]) + half.length() * 0.78:
			return false
	return true

## Titik terdekat untuk bangunan sebesar `half` supaya tidak memotong jalan. Boleh mepet, tidak boleh memakan badan jalan.
## Titik asal dipakai bila sudah bebas atau tidak ada lahan kosong dalam `far` meter.
func off_road(p: Vector2, half: Vector2, rot: float, far := 34.0) -> Vector2:
	var best := p
	if (not streets.is_empty() or not plazas.is_empty()) and not _lot_ok(p, half, rot):
		var inside := wall_rect.size.x > 0.0 and wall_rect.has_point(p)
		var keep := half.length() * 0.9
		var found := false
		var d := 0.5
		while d <= far and not found:
			var n := int(clampf(d * 3.0, 12.0, 32.0))
			for i in n:
				var q := p + Vector2.from_angle(i * TAU / n) * d
				if inside and not wall_rect.grow(-half.length() - 1.0).has_point(q) or not _lot_ok(q, half, rot):
					continue
				if w.call("blocked_by_solid", q, keep) or not _dry(q, half.length()) or absf(gy(q.x, q.y) - gy(p.x, p.y)) > 1.2:
					continue
				best = q
				found = true
				break
			d += 0.5
		if not found:
			push_warning("tidak ada lahan bebas jalan di %s untuk bangunan %s" % [id, p.round()])
	_lots.append([best, half.length() * 0.78])
	return best

func _dry(p: Vector2, r: float) -> bool:
	for i in 8:
		var q := p + Vector2.from_angle(i * TAU / 8.0) * r
		if w.call("in_water", q.x, q.y) or not w.call("walkable", q.x, q.y):
			return false
	return true

## tall > 0 = tinggi rintangan dari tanah; yang rendah bisa dilompati pemain.
func solid(x: float, z: float, r: float, tall := 0.0) -> void:
	w.call("add_solid", [Vector2(x, z), r] if tall <= 0.0 else [Vector2(x, z), r, null, 0.0, gy(x, z) + tall])

func block(r: Rect2) -> void:
	(w.get("dungeon_walls") as Array).append(r)

## Dinding teras: menghalangi warga & monster, tetapi pemain bisa melompat ke atasnya (top = tinggi puncak).
func block_low(r: Rect2, top: float) -> void:
	block(r)
	(w.get("low_walls") as Array).append([r, top])

func interact(x: float, z: float, label: String, action := "npc", kind := "", marker := true, extra := {}) -> void:
	for m in _moved:
		if (m[0] as Vector2).distance_to(Vector2(x, z)) < float(m[2]):
			x += (m[1] as Vector2).x
			z += (m[1] as Vector2).y
			break
	var p := Vector3(x, gy(x, z), z)
	var it := {"pos": p, "label": label, "action": action, "kind": kind, "seed": int(absf(x) * 131.0 + absf(z) * 17.0)}
	it.merge(extra)
	interacts.append(it)
	if not marker:
		return
	# penanda layanan: kristal kecil melayang + label
	var mi := MeshInstance3D.new()
	var pm := PrismMesh.new()
	pm.size = Vector3(0.6, 1.0, 0.6)
	pm.material = _mat(Color(0.4, 0.9, 1.0), 0.2, 2.0)
	mi.mesh = pm
	mi.position = p + Vector3(0, 3.2, 0)
	mi.rotation.z = PI
	w.add_child(mi)
	spinners.append([mi, 1.5])
	var l := Label3D.new()
	l.text = Bridge.t(label)
	l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	l.fixed_size = true
	l.pixel_size = 0.0008
	l.font_size = 48
	l.outline_size = 12
	l.modulate = Color(0.85, 0.95, 1.0)
	l.position = p + Vector3(0, 4.2, 0)
	w.add_child(l)

# ---------------------------------------------------------------------------
# Komponen arsitektur
# ---------------------------------------------------------------------------

## Dinding lurus sejajar sumbu dari a ke b dengan merlon; ikut menutup jalan (tabrakan).
func wall(a: Vector2, b: Vector2, h: float, thick: float, c: Color) -> void:
	var horizontal := absf(b.x - a.x) > absf(b.y - a.y)
	var length := a.distance_to(b)
	if length < 0.5:
		return
	var mid := (a + b) * 0.5
	var base := minf(gy(a.x, a.y), gy(b.x, b.y)) - 1.0
	var size := Vector3(length, h + 1.0, thick) if horizontal else Vector3(thick, h + 1.0, length)
	box(Vector3(mid.x, base, mid.y), size, c)
	var top := base + h + 1.0
	var n := int(length / 2.4)
	for i in n:
		var t := (i + 0.5) / n
		var p := a.lerp(b, t)
		var ms := Vector3(1.3, 1.1, thick + 0.2) if horizontal else Vector3(thick + 0.2, 1.1, 1.3)
		if i % 2 == 0:
			box(Vector3(p.x, top, p.y), ms, c.darkened(0.05))
	var r := Rect2(mid.x - size.x * 0.5, mid.y - size.z * 0.5, size.x, size.z).grow(0.4)
	block(r)

func tower(x: float, z: float, r: float, h: float, c: Color, roof: Color, torch := false) -> void:
	var y := gy(x, z) - 1.0
	cyl(Vector3(x, y, z), r, h + 1.0, c)
	cyl(Vector3(x, y + h + 1.0, z), r * 1.15, 1.2, c.darkened(0.08))
	if roof.a > 0.0:
		cone(Vector3(x, y + h + 2.2, z), r * 1.25, r * 2.2, roof)
	else:
		for k in 8:
			var a := k * TAU / 8.0
			box(Vector3(x + cos(a) * r * 1.05, y + h + 2.2, z + sin(a) * r * 1.05), Vector3(1.1, 1.0, 1.1), c, -a)
		if torch and w.get("quality") >= 1:
			_fire(Vector3(x, y + h + 2.4, z), 0.5, false)
	solid(x, z, r + 0.4)

## Dinding kota persegi dengan menara sudut, menara sela, dan celah gerbang + gerbang menara.
func city_walls(c: Color, roof: Color, h := 9.0, torch := false) -> void:
	if wall_rect.size.x <= 0.0:
		return
	var r := wall_rect
	var corners := [r.position, Vector2(r.end.x, r.position.y), r.end, Vector2(r.position.x, r.end.y)]
	var sides := {"n": [corners[0], corners[1]], "e": [corners[1], corners[2]], "s": [corners[3], corners[2]], "w": [corners[0], corners[3]]}
	for side in sides:
		var a: Vector2 = sides[side][0]
		var b: Vector2 = sides[side][1]
		var gaps := []
		for g in wall_gaps:
			if g[0] == side:
				gaps.append(float(g[1]))
		gaps.sort()
		var cur := a
		var horizontal: bool = side == "n" or side == "s"
		for gc in gaps:
			var gp := Vector2(gc, a.y) if horizontal else Vector2(a.x, gc)
			var off := Vector2(7.0, 0) if horizontal else Vector2(0, 7.0)
			wall(cur, gp - off, h, 2.6, c)
			_gatehouse(gp, horizontal, h, c, roof, torch)
			cur = gp + off
		wall(cur, b, h, 2.6, c)
		# menara sela
		var seg_len := a.distance_to(b)
		var nt := int(seg_len / 62.0)
		for i in range(1, nt):
			var p := a.lerp(b, float(i) / nt)
			var near_gap := false
			for gc in gaps:
				var gp2 := Vector2(gc, a.y) if horizontal else Vector2(a.x, gc)
				if p.distance_to(gp2) < 14.0:
					near_gap = true
			if not near_gap:
				tower(p.x, p.y, 3.2, h + 3.0, c, roof, torch)
	for k in corners:
		var cp: Vector2 = k
		tower(cp.x, cp.y, 4.5, h + 6.0, c, roof, torch)

func _gatehouse(p: Vector2, horizontal: bool, h: float, c: Color, roof: Color, torch: bool) -> void:
	var off := Vector2(8.5, 0) if horizontal else Vector2(0, 8.5)
	for s in [-1.0, 1.0]:
		var q: Vector2 = p + off * s
		tower(q.x, q.y, 3.6, h + 5.0, c, roof, torch)
	var y := gy(p.x, p.y)
	var size := Vector3(14.0, 3.0, 3.4) if horizontal else Vector3(3.4, 3.0, 14.0)
	box(Vector3(p.x, y + h - 1.0, p.y), size, c.darkened(0.06))
	# spanduk kota di atas gerbang
	var bc := _banner_color()
	box(Vector3(p.x, y + h - 4.0, p.y), Vector3(2.2, 3.2, 3.6) if horizontal else Vector3(3.6, 3.2, 2.2), bc)

func _banner_color() -> Color:
	match id:
		"FORTRESS": return Color(0.5, 0.1, 0.1)
		"SYLVARIA": return Color(0.15, 0.45, 0.2)
		"PORT": return Color(0.75, 0.3, 0.2)
	return Color(0.9, 0.72, 0.25)

## Dinding penahan di tepi teras, dengan celah tangga.
func terrace_edges(c: Color, stairs: Array) -> void:
	for t in terraces:
		var r: Rect2 = t[0]
		if hill_rect.size.x > 0.0 and hill_rect.grow(0.5).encloses(r):
			continue   # bukit villa punya dinding & tangga sendiri
		var th: float = t[1]
		# hanya tepi yang menghadap kota (bukan tepi peta)
		var edges := []
		if r.end.y < H * 0.5 - 30.0:
			edges.append([Vector2(r.position.x, r.end.y), Vector2(r.end.x, r.end.y)])
		if r.end.x < W * 0.5 - 30.0:
			edges.append([Vector2(r.end.x, r.position.y), Vector2(r.end.x, r.end.y)])
		for e in edges:
			var a: Vector2 = e[0]
			var b: Vector2 = e[1]
			var horizontal := absf(b.x - a.x) > absf(b.y - a.y)
			var gaps := []
			for s in stairs:
				var sp: Vector2 = s
				var on := absf(sp.y - a.y) < 4.0 if horizontal else absf(sp.x - a.x) < 4.0
				if on:
					gaps.append(sp.x if horizontal else sp.y)
			gaps.sort()
			var cur := a
			for g in gaps:
				var gp := Vector2(g, a.y) if horizontal else Vector2(a.x, g)
				var off := Vector2(6.0, 0) if horizontal else Vector2(0, 6.0)
				_retaining(cur, gp - off, th, c, horizontal)
				_stairs(gp, c)
				cur = gp + off
			_retaining(cur, b, th, c, horizontal)

func _retaining(a: Vector2, b: Vector2, th: float, c: Color, horizontal: bool) -> void:
	var length := a.distance_to(b)
	if length < 0.5:
		return
	var mid := (a + b) * 0.5
	var base := th * 0.0 - 1.0
	var size := Vector3(length, th + 2.2, 1.6) if horizontal else Vector3(1.6, th + 2.2, length)
	var foot := gy(mid.x, mid.y + (3.0 if horizontal else 0.0)) + base
	box(Vector3(mid.x, foot, mid.y), size, c)
	# pagar batu di atas
	var n := int(length / 3.0)
	for i in n:
		var p := a.lerp(b, (i + 0.5) / n)
		box(Vector3(p.x, gy(p.x, p.y - (2.0 if horizontal else 0.0)), p.y), Vector3(0.6, 1.1, 0.6), c.lightened(0.1))
	block_low(Rect2(mid.x - size.x * 0.5, mid.y - size.z * 0.5, size.x, size.z).grow(0.3), foot + size.y)

var stair_rects: Array = []

func on_stairs(p: Vector2) -> bool:
	for r in stair_rects:
		if (r as Rect2).has_point(p):
			return true
	return false

## Tangga luar ruang: tiap anak tangga lebar injakan 30 cm dan tinggi 15 cm, bordes 1,2 m paling lambat tiap 10 anak tangga.
const TREAD := 0.30
const RISER := 0.15
const LANDING := 1.2
const STAIR_TOP := 2.6     # pelataran rata di atas, menutup lereng tanah teras
## Tangga teras tiap kota: [titik di tepi teras, arah turun].
const STAIR_AT := {
	"TOWN": [[Vector2(0, -42), Vector2(0, 1)], [Vector2(-80, -42), Vector2(0, 1)]],
	"FORTRESS": [[Vector2(0, -36), Vector2(0, 1)], [Vector2(-70, -36), Vector2(0, 1)]],
	"PORT": [[Vector2(-65, 0), Vector2(1, 0)], [Vector2(-65, 60), Vector2(1, 0)], [Vector2(-65, -50), Vector2(1, 0)]],
	"URBUS": [[Vector2(0, 62), Vector2(0, -1)], [Vector2(-86, 62), Vector2(0, -1)]],
	"ARCHOS": [[Vector2(0, -60), Vector2(0, 1)], [Vector2(-100, -60), Vector2(0, 1)], [Vector2(100, -60), Vector2(0, 1)]],
}
var stairs: Array = []     # {p, out, side, hw, y0, y1, len, segs: [[s0, s1, ya, yb]], rect}

## Ukur semua tangga dari tinggi tanah di atas dan di kakinya.
func fit_stairs() -> void:
	for e in STAIR_AT.get(id, []):
		_fit_stair(e[0], e[1], 5.5)
	if hill.is_empty():
		return
	var ds: float = float(hill["D"]) / 3.0
	var ve: float = hill["ve"]
	var vf: float = float(hill["vc"]) + float(hill["L"]) * 0.5 - 12.0
	var out := (hp(-1.0, 0.0) - hp(0.0, 0.0)).normalized()
	for i in 3:
		_fit_stair(hp(i * ds, ve), out, 4.9)
		if i > 0:
			_fit_stair(hp(i * ds, vf), out, 4.9)

func _fit_stair(p: Vector2, out: Vector2, hw: float) -> void:
	var side := Vector2(-out.y, out.x)
	var y1 := -INF
	for k in [-0.8, 0.0, 0.8]:
		var q: Vector2 = p - out * (STAIR_TOP + 0.4) + side * hw * k
		y1 = maxf(y1, gy(q.x, q.y))
	y1 += 0.02
	# panjang tangga menentukan letak kaki, letak kaki menentukan tingginya: cukup dua putaran
	var ln := 10.0
	var y0 := 0.0
	var n := 1
	var segs := []
	for turn in 3:
		var f := p + out * (ln + 0.3)
		y0 = gy(f.x, f.y) + 0.02
		n = maxi(1, int(round((y1 - y0) / RISER)))
		var rise := (y1 - y0) / n
		var flights := int(ceil(n / 10.0))
		segs = [[-STAIR_TOP, 0.0, y1, y1]]
		var at := 0.0
		var y := y1
		var left := n
		for fl in flights:
			var m := int(ceil(float(left) / (flights - fl)))
			left -= m
			segs.append([at, at + m * TREAD, y, y - m * rise])
			at += m * TREAD
			y -= m * rise
			if fl < flights - 1:
				segs.append([at, at + LANDING, y, y])
				at += LANDING
		ln = at
	var a := p - out * STAIR_TOP - side * hw
	var b := p + out * ln + side * hw
	var r := Rect2(Vector2(minf(a.x, b.x), minf(a.y, b.y)), (b - a).abs())
	stairs.append({"p": p, "out": out, "side": side, "hw": hw, "y0": y0, "y1": y1, "len": ln, "segs": segs, "rect": r, "rise": (y1 - y0) / n})
	stair_rects.append(r.grow_individual(0.6 * absf(out.x), 0.6 * absf(out.y), 0.6 * absf(out.x), 0.6 * absf(out.y)))

## Tinggi permukaan tangga di titik ini, -INF bila bukan di tangga.
func stair_y(x: float, z: float) -> float:
	var p := Vector2(x, z)
	for st in stairs:
		if (st["rect"] as Rect2).has_point(p):
			var s: float = (p - (st["p"] as Vector2)).dot(st["out"])
			for g in st["segs"]:
				if s <= g[1]:
					return lerpf(g[2], g[3], clampf((s - g[0]) / maxf(g[1] - g[0], 0.001), 0.0, 1.0))
			return st["y0"]
	return -INF

func _stair_at(p: Vector2) -> Dictionary:
	for st in stairs:
		if (st["p"] as Vector2).distance_to(p) < 3.0:
			return st
	return {}

## Gambar satu tangga: anak tangga penuh sampai tanah, pinggiran injakan terang, tembok sandaran miring, dan tiang ujung.
func _stairs(p: Vector2, c: Color) -> void:
	var st := _stair_at(p)
	if st.is_empty():
		return
	var o: Vector2 = st["out"]
	var side: Vector2 = st["side"]
	var hw: float = st["hw"]
	var along_x := absf(o.x) > 0.5
	var foot: float = st["y0"] - 1.2
	var slab := func(s0: float, s1: float, top: float, w0: float, col: Color, thick: float) -> void:
		var q: Vector2 = p + o * (s0 + s1) * 0.5
		var l := s1 - s0
		box(Vector3(q.x, top - thick, q.y), Vector3(l, thick, w0) if along_x else Vector3(w0, thick, l), col)
	var body := c.lightened(0.04)
	var edge := c.lightened(0.20)
	for g in st["segs"]:
		if is_equal_approx(g[2], g[3]):
			slab.call(g[0], g[1], g[2] - 0.05, hw * 2.0, body, g[2] - 0.05 - foot)
			slab.call(g[0], g[1] + 0.03, g[2], hw * 2.0 - 0.7, edge, 0.06)
		else:
			var m := int(round((g[1] - g[0]) / TREAD))
			var rise: float = (g[2] - g[3]) / m
			for k in m:
				var top: float = g[2] - (k + 1) * rise
				slab.call(g[0] + k * TREAD, g[0] + (k + 1) * TREAD, top - 0.04, hw * 2.0, body, top - 0.04 - foot)
				slab.call(g[0] + k * TREAD, g[0] + (k + 1) * TREAD + 0.03, top, hw * 2.0 - 0.7, edge, 0.05)
		# tembok sandaran di kedua sisi mengikuti kemiringan
		var dy: float = g[3] - g[2]
		var l: float = g[1] - g[0]
		for e in [-1.0, 1.0]:
			var q: Vector2 = p + o * (g[0] + g[1]) * 0.5 + side * e * (hw - 0.18)
			var bz := Vector3(o.x * l, dy, o.y * l)
			var bx := Vector3(side.x, 0, side.y)
			var mid: float = (g[2] + g[3]) * 0.5
			if bx.cross(bz).y > 0.0:
				bx = -bx
			_prim_batch("box", _unit_box, c.darkened(0.06), Transform3D(Basis(bx * 0.36, Vector3(0, 1.3, 0), bz), Vector3(q.x, mid + 0.25, q.y)))
			_prim_batch("box", _unit_box, edge, Transform3D(Basis(bx * 0.52, Vector3(0, 0.12, 0), bz), Vector3(q.x, mid + 0.95, q.y)))
	for e in [-1.0, 1.0]:
		for s in [[-STAIR_TOP, st["y1"]], [st["len"], st["y0"]]]:
			var q: Vector2 = p + o * float(s[0]) + side * e * (hw - 0.18)
			box(Vector3(q.x, float(s[1]) - 0.6, q.y), Vector3(0.8, 2.0, 0.8), c)
			box(Vector3(q.x, float(s[1]) + 1.4, q.y), Vector3(1.0, 0.16, 1.0), edge)

func fountain(x: float, z: float, r: float, stone: Color, crystal := false) -> void:
	var n := Monument.fountain(w, x, z, gy(x, z), r, stone, crystal)
	if n.has_meta("spin"):
		spinners.append([n.get_meta("spin"), 0.6])
	solid(x, z, r + 0.3)

## Letak Pelataran Teleport tiap kota & desa: lahan kosong di dekat alun-alun (dicari dengan uji ruang, lihat CLAUDE.md).
const TELE := {
	"TOWN": Vector2(-31, 25), "PORT": Vector2(-35, 31), "FORTRESS": Vector2(24, 37), "SYLVARIA": Vector2(-14, -2), "URBUS": Vector2(25, 31), "ARCHOS": Vector2(41, 74),
	"TIDEWATER": Vector2(32, 35), "TAMBORA": Vector2(35, -2), "DAHA": Vector2(22, 11), "SARANJANA": Vector2(21, 64),
	"POHPITU": Vector2(36, 10), "WATUGALUH": Vector2(-33, -12), "TAMWLANG": Vector2(35, 13), "CANGGU": Vector2(-13, 22), "SIMPING": Vector2(-12, -22), "KUDADU": Vector2(-12, -22),
	"MINANGA": Vector2(13, 23), "KOTAKAPUR": Vector2(-12, -22), "MUARAJAMBI": Vector2(14, -20), "PEKAT": Vector2(-12, -22), "SANGGAR": Vector2(-13, 22), "DOMPU": Vector2(31, 11),
	"MAMENANG": Vector2(-12, -22), "HANTANG": Vector2(17, 30), "JARING": Vector2(-12, -22)}
var tele := {}      # {p, dir, r}: pelataran teleport; juga titik login dan bangkit

func _teleport_court() -> void:
	if not TELE.has(id):
		return
	var p: Vector2 = TELE[id]
	var r := 7.0 if load("res://scripts/village.gd").has(id) else 9.0
	var dir := (hub - p).normalized()
	tele = {"p": p, "dir": dir, "r": r}
	w.call("flatten", p, r + 1.2, 4.0)
	var y := gy(p.x, p.y)
	(w.get("pads") as Array).append([p, r + 0.4, y + Monument.PAD])
	Monument.court(w, p, y, dir, r, Color(0.60, 0.58, 0.54), Color(1.0, 0.62, 0.26) if lava else Color(0.34, 0.76, 1.0))
	footpaths.append([p + dir * r, hub - dir * 9.0, 2.0])
	# penanda di dekat gerbang, supaya tidak menutupi kamera pemain yang baru muncul
	var q := p - dir * (r - 3.4)
	interact(q.x, q.y, "Pelataran Teleport", "npc", "", true, {"nid": "ROLE:TELEPORT"})

## Tempat pemain muncul saat login, teleport, atau bangkit: di pelataran, menghadap alun-alun.
func spawn_at() -> Vector2:
	return tele["p"] + tele["dir"] * float(tele["r"]) * 0.62 if not tele.is_empty() else hub + Vector2(0, 30)

## Ujung jembatan mengikuti tinggi tanah di kedua sisinya, dan dermaga datar diberi titian landai dari darat.
func fit_bridges() -> void:
	var ramps := []
	for br in bridges:
		var r: Rect2 = br[0]
		var ax: bool = str(br[3]) == "x" if br.size() > 3 else r.size.x > r.size.y
		var ends: Array = []
		for e in [0.0, 1.0]:
			ends.append(Vector2(r.position.x - 0.5 + e * (r.size.x + 1.0), r.get_center().y) if ax else Vector2(r.get_center().x, r.position.y - 0.5 + e * (r.size.y + 1.0)))
		if br.size() > 3:
			br[1] = gy(ends[0].x, ends[0].y) + 0.03
			br.append(gy(ends[1].x, ends[1].y) + 0.03)
			continue
		for e in 2:
			var q: Vector2 = ends[e]
			var on_other := false
			for o in bridges:
				on_other = on_other or o != br and (o[0] as Rect2).grow(1.0).has_point(q)
			if on_other or w.call("in_water", q.x, q.y):
				continue
			var ln := 3.2
			var sgn := -1.0 if e == 0 else 1.0
			var far := q + (Vector2(ln, 0) if ax else Vector2(0, ln)) * sgn
			var h := gy(far.x, far.y) + 0.03
			var rr := Rect2(r.end.x if e == 1 else r.position.x - ln, r.position.y, ln, r.size.y) if ax else Rect2(r.position.x, r.end.y if e == 1 else r.position.y - ln, r.size.x, ln)
			ramps.append([rr, float(br[1]) if e == 1 else h, 0.0, "x" if ax else "z", h if e == 1 else float(br[1])])
	bridges.append_array(ramps)

func stall(x: float, z: float, rot: float, awning: Color) -> void:
	var y := gy(x, z)
	var d := Vector2(cos(rot), sin(rot))
	var s := Vector2(-d.y, d.x)
	for cx in [-1.0, 1.0]:
		for cz in [-1.0, 1.0]:
			var q: Vector2 = Vector2(x, z) + d * 1.4 * cx + s * 1.0 * cz
			box(Vector3(q.x, y, q.y), Vector3(0.18, 2.6, 0.18), Color(0.4, 0.27, 0.16))
	box(Vector3(x, y + 0.9, z), Vector3(3.2, 0.2, 2.0), Color(0.55, 0.38, 0.22), -rot)
	box(Vector3(x, y + 1.1, z), Vector3(2.6, 0.5, 1.4), [Color(0.85, 0.3, 0.2), Color(0.95, 0.75, 0.2), Color(0.4, 0.7, 0.3), Color(0.6, 0.4, 0.8)][rng.randi() % 4], -rot)
	box(Vector3(x, y + 2.6, z), Vector3(3.6, 0.15, 2.6), awning, -rot)
	box(Vector3(x, y + 2.75, z), Vector3(3.6, 0.15, 0.8), awning.lightened(0.35), -rot)
	solid(x, z, 1.8, 2.9)

func lamp(x: float, z: float, light := false) -> void:
	var y := gy(x, z)
	var iron := Color(0.13, 0.13, 0.15)
	cyl(Vector3(x, y - 0.2, z), 0.2, 0.55, iron)
	cyl(Vector3(x, y, z), 0.075, 3.5, iron)
	cyl(Vector3(x, y + 2.9, z), 0.11, 0.12, iron)
	box(Vector3(x, y + 3.45, z), Vector3(0.42, 0.08, 0.42), iron)
	box(Vector3(x, y + 3.53, z), Vector3(0.28, 0.46, 0.28), Color(1.0, 0.82, 0.5), 0.0, 1.6)
	for k in 4:
		box(Vector3(x + (0.16 if k % 2 == 0 else -0.16), y + 3.53, z + (0.16 if k < 2 else -0.16)), Vector3(0.05, 0.46, 0.05), iron)
	cone(Vector3(x, y + 3.98, z), 0.34, 0.34, iron)
	if light:
		var l := OmniLight3D.new()
		l.light_color = Color(1.0, 0.8, 0.5)
		l.light_energy = 1.0
		l.omni_range = 9.0
		l.position = Vector3(x, y + 3.8, z)
		w.add_child(l)

const Flags = preload("res://scripts/flags.gd")
func banner(x: float, z: float, c: Color, hgt := 6.0) -> void:
	Flags.put(w, Vector3(x, gy(x, z), z), 0.0, c, hgt * 0.92, 1, Flags.emblem_of(id))

func cypress(x: float, z: float, s := 1.0) -> void:
	tree_at("cypress", x, z, s)

func cherry(x: float, z: float, s := 1.0) -> void:
	tree_at("cherry", x, z, 0.85 * s)

func palm(x: float, z: float, s := 1.0) -> void:
	tree_at("palm", x, z, s)

## Pohon prosedural (lihat trees.gd); dikumpulkan lalu digambar sekaligus di akhir build().
func tree_at(kind: String, x: float, z: float, sc: float) -> void:
	if not _tree_xf.has(kind):
		_tree_xf[kind] = []
	# ditanam di akhir build(): pohon di jalan / jalan setapak / dalam bangunan dibuang
	(_tree_xf[kind] as Array).append([x, z, sc, rng.randf() * TAU])

func _city_tree_kind() -> String:
	var r := rng.randf()
	match id:
		"FORTRESS": return "pine" if r < 0.75 else "dark"
		"SYLVARIA": return "oak" if r < 0.45 else ("dark" if r < 0.8 else "birch")
		"PORT": return "oak" if r < 0.8 else "birch"
	return "oak" if r < 0.75 else "birch"

func trees(positions: Array, s_min := 6.0, s_max := 9.0) -> void:
	for p in positions:
		var q: Vector2 = p
		tree_at(_city_tree_kind(), q.x, q.y, rng.randf_range(s_min, s_max) / 6.5)

func _fire(p: Vector3, size: float, light := true) -> void:
	var fire := CPUParticles3D.new()
	fire.amount = 24
	fire.lifetime = 0.7
	fire.emission_shape = CPUParticles3D.EMISSION_SHAPE_SPHERE
	fire.emission_sphere_radius = size * 0.5
	fire.direction = Vector3.UP
	fire.spread = 15.0
	fire.initial_velocity_min = 1.0 * size * 2.0
	fire.initial_velocity_max = 2.0 * size * 2.0
	fire.gravity = Vector3(0, 1.0, 0)
	fire.scale_amount_min = 0.3 * size
	fire.scale_amount_max = 0.6 * size
	var qm := SphereMesh.new()
	qm.radius = 0.5
	qm.height = 1.0
	qm.radial_segments = 6
	qm.rings = 3
	var fm := StandardMaterial3D.new()
	fm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	fm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	fm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	fm.vertex_color_use_as_albedo = true
	qm.material = fm
	fire.mesh = qm
	var grad := Gradient.new()
	grad.set_color(0, Color(1.0, 0.85, 0.35, 1.0))
	grad.set_color(1, Color(0.9, 0.2, 0.05, 0.0))
	fire.color_ramp = grad
	fire.position = p
	w.add_child(fire)
	if light:
		var l := OmniLight3D.new()
		l.light_color = Color(1.0, 0.6, 0.25)
		l.light_energy = 2.0
		l.omni_range = 10.0 * size
		l.position = p + Vector3(0, 0.6, 0)
		w.add_child(l)

func smoke(p: Vector3) -> void:
	if w.get("quality") < 1:
		return
	var s := CPUParticles3D.new()
	s.amount = 18
	s.lifetime = 4.0
	s.direction = Vector3.UP
	s.spread = 10.0
	s.initial_velocity_min = 1.2
	s.initial_velocity_max = 2.0
	s.gravity = Vector3(0.6, 0.3, 0)
	s.scale_amount_min = 0.8
	s.scale_amount_max = 1.8
	var sm := SphereMesh.new()
	sm.radius = 0.5
	sm.height = 1.0
	sm.radial_segments = 6
	sm.rings = 3
	sm.material = _mat(Color(0.25, 0.24, 0.24, 0.35), 1.0)
	s.mesh = sm
	s.position = p
	w.add_child(s)

func water_wheel(x: float, z: float, rot: float, r := 4.0) -> void:
	var root := Node3D.new()
	root.position = Vector3(x, gy(x, z) + r * 0.6, z)
	root.rotation.y = rot
	w.add_child(root)
	var wheel := Node3D.new()
	root.add_child(wheel)
	var wood := _mat(Color(0.42, 0.28, 0.16))
	for k in 12:
		var a := k * TAU / 12.0
		var mi := MeshInstance3D.new()
		var bm := BoxMesh.new()
		bm.size = Vector3(0.25, r * 2.0, 0.35)
		bm.material = wood
		mi.mesh = bm
		mi.rotation.z = a
		wheel.add_child(mi)
		var pad := MeshInstance3D.new()
		var pb := BoxMesh.new()
		pb.size = Vector3(0.9, 0.2, 1.6)
		pb.material = wood
		pad.mesh = pb
		pad.position = Vector3(cos(a) * r, sin(a) * r, 0)
		pad.rotation.z = a
		wheel.add_child(pad)
	spinners.append([wheel, -0.6, "z"])

func colosseum(x: float, z: float, rx: float, rz: float, c: Color) -> void:
	var y := gy(x, z)
	var n := 40
	for tier in 2:
		for i in n:
			var a := i * TAU / n
			var p := Vector2(x + cos(a) * rx, z + sin(a) * rz)
			var yy := y + tier * 6.0 - 1.0
			box(Vector3(p.x, yy, p.y), Vector3(1.4, 4.6, 1.6), c, -a)
		# lengkungan atas tiap tingkat (balok antar pilar)
		for i in n:
			var a := (i + 0.5) * TAU / n
			var p := Vector2(x + cos(a) * rx, z + sin(a) * rz)
			box(Vector3(p.x, y + tier * 6.0 + 3.6, p.y), Vector3(1.0, 1.4, TAU * maxf(rx, rz) / n + 0.6), c.darkened(0.06), -a)
	# bangku penonton bertingkat
	for k in 5:
		var s := 1.0 - k * 0.11
		var mi := MeshInstance3D.new()
		var tm := TorusMesh.new()
		tm.inner_radius = 0.82
		tm.outer_radius = 1.0
		tm.rings = 40
		tm.ring_segments = 4
		tm.material = _mat(c.darkened(0.12 + k * 0.03))
		mi.mesh = tm
		mi.position = Vector3(x, y + 9.0 - k * 1.6, z)
		mi.scale = Vector3(rx * s, 1.6, rz * s)
		w.add_child(mi)
	cyl(Vector3(x, y - 0.4, z), 1.0, 0.5, Color(0.85, 0.75, 0.55))
	var floor_mi := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = 1.0
	cm.bottom_radius = 1.0
	cm.height = 0.3
	cm.radial_segments = 32
	cm.material = _mat(Color(0.86, 0.76, 0.56))
	floor_mi.mesh = cm
	floor_mi.position = Vector3(x, y, z)
	floor_mi.scale = Vector3(rx * 0.5, 1.0, rz * 0.5)
	w.add_child(floor_mi)
	for k in 6:
		var a := k * TAU / 6.0
		banner(x + cos(a) * rx, z + sin(a) * rz, _banner_color(), 15.0)
	solid(x, z, maxf(rx, rz) + 1.0)

## Tali/batang di antara dua titik (silinder tipis).
func rope(a: Vector3, b: Vector3, r: float, c: Color, parent: Node3D = null) -> void:
	var d := b - a
	var length := d.length()
	if length < 0.01:
		return
	var y := d / length
	var x := y.cross(Vector3.UP if absf(y.y) < 0.95 else Vector3.RIGHT).normalized()
	var z := x.cross(y)
	var xf := Transform3D(Basis(x * r * 2.0, y * length, z * r * 2.0), (a + b) * 0.5)
	if parent:
		var mi := MeshInstance3D.new()
		var cm := _unit_cyl.duplicate() as CylinderMesh
		cm.radial_segments = 5
		cm.material = _mat(c, 0.9)
		mi.mesh = cm
		mi.transform = xf
		parent.add_child(mi)
	else:
		_prim_batch("rope", _unit_cyl, c, xf)

var _hull_cache := {}

## Lambung kapal melengkung (penampang elips, haluan runcing, buritan rata, sisi naik di ujung).
func _hull(length: float, width: float, depth: float) -> ArrayMesh:
	var key := "%s|%s|%s" % [length, width, depth]
	if _hull_cache.has(key):
		return _hull_cache[key]
	var ns := 18
	var nr := 10
	var rings := []
	for i in ns + 1:
		var t := float(i) / ns
		var hw := width * 0.5 * pow(sin(PI * clampf(t * 0.92 + 0.08, 0.0, 1.0)), 0.55)
		if t > 0.72:
			hw *= lerpf(1.0, 0.06, pow((t - 0.72) / 0.28, 1.3))
		if t < 0.06:
			hw = maxf(hw, width * 0.33)
		var top := 0.5 + 1.4 * pow(absf(t - 0.45) * 2.0, 2.2)
		var d := depth * (0.55 + 0.45 * sin(PI * t))
		var ring := []
		for j in nr + 1:
			var th := -PI * 0.5 + PI * float(j) / nr
			ring.append(Vector3(hw * sin(th), top - (top + d) * cos(th), (t - 0.5) * length))
		rings.append(ring)
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in ns:
		for j in nr:
			var a: Vector3 = rings[i][j]
			var b: Vector3 = rings[i][j + 1]
			var c: Vector3 = rings[i + 1][j]
			var e: Vector3 = rings[i + 1][j + 1]
			st.add_vertex(a); st.add_vertex(c); st.add_vertex(b)
			st.add_vertex(b); st.add_vertex(c); st.add_vertex(e)
	# buritan (transom) dan geladak
	var r0: Array = rings[0]
	var cen0 := Vector3(0, r0[0].y - 0.6, r0[0].z)
	for j in nr:
		st.add_vertex(cen0); st.add_vertex(r0[j]); st.add_vertex(r0[j + 1])
	st.generate_normals()
	var am := ArrayMesh.new()
	st.commit(am)
	am.surface_set_material(0, _mat(Color(0.42, 0.27, 0.16), 0.8))
	var dk := SurfaceTool.new()
	dk.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in ns:
		var l0: Vector3 = rings[i][0]
		var r1: Vector3 = rings[i][nr]
		var l1: Vector3 = rings[i + 1][0]
		var r2: Vector3 = rings[i + 1][nr]
		var dy := -0.35
		l0.y = 0.55 + dy; r1.y = 0.55 + dy; l1.y = 0.55 + dy; r2.y = 0.55 + dy
		dk.add_vertex(l0); dk.add_vertex(r1); dk.add_vertex(l1)
		dk.add_vertex(r1); dk.add_vertex(r2); dk.add_vertex(l1)
	dk.generate_normals()
	dk.commit(am)
	am.surface_set_material(1, _mat(Color(0.7, 0.55, 0.36), 0.9))
	_hull_cache[key] = am
	return am

var _sail_mat: ShaderMaterial

func _sail_material(c: Color) -> ShaderMaterial:
	var m := ShaderMaterial.new()
	var sh := Shader.new()
	sh.code = """
shader_type spatial;
render_mode cull_disabled;
uniform vec3 col : source_color;
void vertex() {
	float bx = 1.0 - pow(UV.x * 2.0 - 1.0, 2.0);
	float by = 1.0 - pow(UV.y * 2.0 - 1.0, 2.0);
	VERTEX.z += bx * by * 0.9 + sin(TIME * 2.0 + UV.y * 5.0) * 0.06 * bx;
}
void fragment() {
	float stripe = step(0.5, fract(UV.x * 3.0));
	ALBEDO = col * (0.9 + 0.1 * stripe);
	ROUGHNESS = 0.95;
	BACKLIGHT = col * 0.4;
}
"""
	m.shader = sh
	m.set_shader_parameter("col", c)
	return m

## Kapal layar: lambung melengkung, geladak, kastil buritan berjendela, tiang & layar menggembung,
## tali-temali, bendera, sarang gagak, haluan bertiang (bowsprit), kemudi, jendela meriam.
## masts = 0 → perahu dayung.
func boat(x: float, z: float, rot: float, s := 1.0, sail := Color(0.95, 0.93, 0.86), masts := -1) -> void:
	var root := Node3D.new()
	root.position = Vector3(x, -1.0, z)
	root.rotation.y = rot
	root.scale = Vector3.ONE * s
	w.add_child(root)
	if masts < 0:
		masts = 2 if s >= 1.4 else 1
	var L := 12.0 if masts > 0 else 5.0
	var Wd := 3.8 if masts > 0 else 1.8
	var hull_mi := MeshInstance3D.new()
	hull_mi.mesh = _hull(L, Wd, 1.6 if masts > 0 else 0.7)
	root.add_child(hull_mi)
	var wood := Color(0.42, 0.27, 0.16)
	var trim := Color(0.85, 0.7, 0.3)
	var add_box := func(pos: Vector3, size: Vector3, c: Color, emit: float) -> void:
		var mi := MeshInstance3D.new()
		var bm := BoxMesh.new()
		bm.size = size
		bm.material = _mat(c, 0.85, emit)
		mi.mesh = bm
		mi.position = pos
		root.add_child(mi)
	if masts == 0:
		for k in 2:
			add_box.call(Vector3(0, 0.45, -0.8 + k * 1.6), Vector3(1.5, 0.1, 0.35), Color(0.6, 0.45, 0.28), 0.0)
		rope(Vector3(-0.8, 0.5, 0), Vector3(-2.2, -0.2, 0.6), 0.04, wood, root)
		rope(Vector3(0.8, 0.5, 0), Vector3(2.2, -0.2, 0.6), 0.04, wood, root)
		boats.append(root)
		return
	# kastil buritan + jendela bercahaya
	var sz := -L * 0.5 + 1.6
	add_box.call(Vector3(0, 1.4, sz), Vector3(Wd * 0.7, 1.6, 2.8), wood.lightened(0.05), 0.0)
	add_box.call(Vector3(0, 2.3, sz), Vector3(Wd * 0.75, 0.15, 3.0), Color(0.62, 0.48, 0.3), 0.0)
	for k in 3:
		add_box.call(Vector3(-0.8 + k * 0.8, 1.5, sz - 1.45), Vector3(0.45, 0.5, 0.05), Color(1.0, 0.85, 0.45), 1.6)
	add_box.call(Vector3(0, 0.95, -L * 0.5 + 0.2), Vector3(Wd * 0.72, 0.12, 0.1), trim, 0.0)
	# jendela meriam di sisi lambung
	for sd in [-1.0, 1.0]:
		for k in 4:
			var pz := -L * 0.22 + k * 1.6
			add_box.call(Vector3(sd * Wd * 0.47, 0.25, pz), Vector3(0.08, 0.35, 0.45), Color(0.12, 0.08, 0.05), 0.0)
		add_box.call(Vector3(sd * Wd * 0.46, 0.62, 0), Vector3(0.06, 0.1, L * 0.7), trim, 0.0)
	# pagar geladak
	for sd in [-1.0, 1.0]:
		for k in 9:
			var pz := -L * 0.32 + k * 1.0
			add_box.call(Vector3(sd * Wd * 0.43, 0.85, pz), Vector3(0.08, 0.6, 0.08), wood, 0.0)
		add_box.call(Vector3(sd * Wd * 0.43, 1.15, -L * 0.32 + 4.0), Vector3(0.1, 0.08, 8.2), wood, 0.0)
	# haluan: bowsprit + patung kecil
	var bow := Vector3(0, 1.6, L * 0.5 - 0.3)
	rope(bow, bow + Vector3(0, 1.4, 3.6), 0.12, wood, root)
	add_box.call(bow + Vector3(0, -0.4, 0.4), Vector3(0.4, 0.6, 0.6), trim, 0.2)
	# kemudi
	add_box.call(Vector3(0, -0.4, -L * 0.5 - 0.15), Vector3(0.15, 1.6, 0.8), wood.darkened(0.15), 0.0)
	# tiang, tiang layar (yard), layar menggembung, bendera, sarang gagak
	var mast_z := [L * 0.12, -L * 0.18] if masts >= 2 else [0.0]
	var tops := []
	for mi_z in mast_z:
		var mz: float = mi_z
		var mh := 11.0 if mz == mast_z[0] else 9.5
		rope(Vector3(0, 0.2, mz), Vector3(0, mh, mz), 0.16, wood, root)
		tops.append(Vector3(0, mh, mz))
		for k in 2:
			var yy := 3.8 + k * 3.6
			var span := 5.2 - k * 1.2
			rope(Vector3(-span * 0.5, yy + 2.6, mz), Vector3(span * 0.5, yy + 2.6, mz), 0.08, wood, root)
			var sail_mi := MeshInstance3D.new()
			var pm := PlaneMesh.new()
			pm.size = Vector2(span * 0.95, 2.8)
			pm.orientation = PlaneMesh.FACE_Z
			pm.subdivide_width = 6
			pm.subdivide_depth = 4
			pm.material = _sail_material(sail)
			sail_mi.mesh = pm
			sail_mi.position = Vector3(0, yy + 1.15, mz + 0.15)
			root.add_child(sail_mi)
		var nest := MeshInstance3D.new()
		var nc := CylinderMesh.new()
		nc.top_radius = 0.55
		nc.bottom_radius = 0.45
		nc.height = 0.5
		nc.material = _mat(wood)
		nest.mesh = nc
		nest.position = Vector3(0, mh - 1.2, mz)
		root.add_child(nest)
		var fl := Flags.hang(root, Vector2(1.5, 0.85), 0, _banner_color(), Flags.emblem_of(id))
		fl.position = Vector3(0.03, mh + 0.75, mz)
	# tali-temali: puncak tiang ke haluan, buritan dan sisi kapal
	var rope_c := Color(0.55, 0.45, 0.32)
	for t in tops:
		var tp: Vector3 = t
		rope(tp, bow + Vector3(0, 1.2, 3.4), 0.03, rope_c, root)
		rope(tp, Vector3(0, 2.4, -L * 0.5 + 0.5), 0.03, rope_c, root)
		for sd in [-1.0, 1.0]:
			for k in 3:
				rope(tp - Vector3(0, 1.4, 0), Vector3(sd * Wd * 0.45, 1.1, tp.z - 1.0 + k * 1.0), 0.025, rope_c, root)
	var lantern := OmniLight3D.new()
	lantern.light_color = Color(1.0, 0.8, 0.45)
	lantern.light_energy = 1.0
	lantern.omni_range = 6.0
	lantern.position = Vector3(0, 3.0, -L * 0.5)
	root.add_child(lantern)
	boats.append(root)

func lighthouse(x: float, z: float) -> void:
	var y := gy(x, z)
	for i in 6:
		cyl(Vector3(x, y + i * 3.0, z), 2.6 - i * 0.18, 3.0, Color(0.95, 0.95, 0.92) if i % 2 == 0 else Color(0.8, 0.2, 0.18))
	cyl(Vector3(x, y + 18.0, z), 1.8, 0.5, Color(0.2, 0.2, 0.22))
	cyl(Vector3(x, y + 18.5, z), 1.3, 2.2, Color(1.0, 0.9, 0.55, 0.85), 3.0)
	cone(Vector3(x, y + 20.7, z), 1.8, 2.4, Color(0.2, 0.2, 0.22))
	var beam_root := Node3D.new()
	beam_root.position = Vector3(x, y + 19.6, z)
	w.add_child(beam_root)
	var beam := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = 0.4
	cm.bottom_radius = 5.0
	cm.height = 60.0
	var bm := StandardMaterial3D.new()
	bm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	bm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	bm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	bm.cull_mode = BaseMaterial3D.CULL_DISABLED
	bm.albedo_color = Color(1.0, 0.95, 0.7, 0.12)
	cm.material = bm
	beam.mesh = cm
	beam.rotation.z = PI * 0.5
	beam.position = Vector3(30.0, 0, 0)
	beam_root.add_child(beam)
	spinners.append([beam_root, 0.5])
	var l := OmniLight3D.new()
	l.light_color = Color(1.0, 0.9, 0.6)
	l.light_energy = 2.0
	l.omni_range = 14.0
	l.position = Vector3(x, y + 19.5, z)
	w.add_child(l)
	solid(x, z, 3.0)

## Dermaga: papan kayu, tiang pancang di bawah papan, pagar setinggi pinggang chibi
## (tiang tiap 3 m) dengan dua tali tambang; tidak ada pagar di sambungan antar dermaga.
func _on_court(p: Vector2, m := 0.0) -> bool:
	return not tele.is_empty() and p.distance_to(tele["p"]) < float(tele["r"]) + 1.0 + m

## Titian papan dari darat naik ke dermaga.
func _ramp(br: Array) -> void:
	var r: Rect2 = br[0]
	var ax: bool = br[3] == "x"
	var ln: float = r.size.x if ax else r.size.y
	var ang := atan2(float(br[4]) - float(br[1]), ln)
	var b := Basis(Vector3(0, 0, 1), ang) if ax else Basis(Vector3(1, 0, 0), -ang)
	for i in 3:
		var t := (i + 0.5) / 3.0
		var o := Vector3(r.position.x + ln * t, lerpf(br[1], br[4], t) - 0.12, r.get_center().y) if ax else Vector3(r.get_center().x, lerpf(br[1], br[4], t) - 0.12, r.position.y + ln * t)
		var sz := Vector3(ln / 3.0 - 0.05, 0.22, r.size.y) if ax else Vector3(r.size.x, 0.22, ln / 3.0 - 0.05)
		_prim_batch("box", _unit_box, Color(0.55, 0.4, 0.25).darkened(0.08 * (i % 2)), Transform3D(b * Basis().scaled(sz), o))

func pier(r: Rect2) -> void:
	var deck := Color(0.55, 0.4, 0.25)
	var deck_y := 0.6
	var horizontal := r.size.x > r.size.y
	var length := r.size.x if horizontal else r.size.y
	var n := int(length / 1.2)
	for i in n:
		var t := (i + 0.5) / n
		var p := Vector2(r.position.x + r.size.x * t, r.position.y + r.size.y * 0.5) if horizontal else Vector2(r.position.x + r.size.x * 0.5, r.position.y + r.size.y * t)
		var sz := Vector3(1.1, 0.22, r.size.y) if horizontal else Vector3(r.size.x, 0.22, 1.1)
		box(Vector3(p.x, deck_y - 0.22, p.y), sz, deck.darkened(0.08 * (i % 2)))
	# tiang pancang di bawah papan (tidak muncul di atas lantai)
	var piles := int(length / 4.0)
	for i in piles + 1:
		var t := float(i) / maxi(piles, 1)
		for side in [0.0, 1.0]:
			var p := Vector2(r.position.x + r.size.x * t, r.position.y + r.size.y * side) if horizontal else Vector2(r.position.x + r.size.x * side, r.position.y + r.size.y * t)
			cyl(Vector3(p.x, -4.0, p.y), 0.2, 4.0 + deck_y - 0.24, Color(0.35, 0.25, 0.16))
	# pagar: tiang pendek + 2 tali tambang
	var post_h := 1.05
	var rope_c := Color(0.78, 0.66, 0.45)
	for side in [0.0, 1.0]:
		var count := int(length / 3.0)
		var prev := Vector3.ZERO
		var has_prev := false
		for i in count + 1:
			var t := float(i) / maxi(count, 1)
			var p := Vector2(r.position.x + r.size.x * t, r.position.y + r.size.y * side) if horizontal else Vector2(r.position.x + r.size.x * side, r.position.y + r.size.y * t)
			# dalam/menempel dermaga lain = sambungan: tanpa tiang & tali
			var joint := false
			for br in bridges:
				var o: Rect2 = br[0]
				if o != r and o.grow(0.6).has_point(p):
					joint = true
			if joint:
				has_prev = false
				continue
			var base := Vector3(p.x, deck_y, p.y)
			cyl(base, 0.09, post_h, Color(0.4, 0.28, 0.17))
			sph(base + Vector3(0, post_h, 0), Vector3(0.22, 0.12, 0.22), Color(0.4, 0.28, 0.17))
			if has_prev:
				for hgt in [0.5, 0.95]:
					var a: Vector3 = prev + Vector3(0, hgt, 0)
					var b: Vector3 = base + Vector3(0, hgt, 0)
					var mid := (a + b) * 0.5 - Vector3(0, 0.12, 0)
					rope(a, mid, 0.035, rope_c)
					rope(mid, b, 0.035, rope_c)
			prev = base
			has_prev = true
	# pagar memblok jalan keluar samping (tidak jatuh ke laut), kecuali di sambungan dermaga
	var thick := 0.4
	for side in [0.0, 1.0]:
		var run_start := -1.0
		var steps := int(length / 0.5)
		for i in steps + 1:
			var d := minf(i * 0.5, length)
			var p := Vector2(r.position.x + d, r.position.y + r.size.y * side) if horizontal else Vector2(r.position.x + r.size.x * side, r.position.y + d)
			var joint := false
			for br in bridges:
				var o: Rect2 = br[0]
				if o != r and o.grow(0.6).has_point(p):
					joint = true
			var last := i == steps
			if not joint and run_start < 0.0:
				run_start = d
			if (joint or last) and run_start >= 0.0:
				var e := d if last and not joint else d - 0.5
				if e > run_start:
					var a := Vector2(r.position.x + run_start, r.position.y + r.size.y * side) if horizontal else Vector2(r.position.x + r.size.x * side, r.position.y + run_start)
					if horizontal:
						block(Rect2(a.x, a.y - thick * 0.5, e - run_start, thick))
					else:
						block(Rect2(a.x - thick * 0.5, a.y, thick, e - run_start))
				run_start = -1.0

func greenhouse(x: float, z: float) -> void:
	var y := gy(x, z)
	box(Vector3(x, y, z), Vector3(9.0, 4.0, 6.0), Color(0.75, 0.92, 0.95, 0.45))
	var pm := PrismMesh.new()
	pm.size = Vector3(9.4, 2.4, 6.2)
	pm.material = _mat(Color(0.7, 0.9, 0.95, 0.45), 0.1)
	var mi := MeshInstance3D.new()
	mi.mesh = pm
	mi.position = Vector3(x, y + 5.2, z)
	w.add_child(mi)
	for i in 4:
		box(Vector3(x - 3.6 + i * 2.4, y, z - 2.8), Vector3(0.12, 4.0, 0.12), Color(0.9, 0.9, 0.9))
	for i in 6:
		sph(Vector3(x - 3.0 + i * 1.2, y + 0.6, z), Vector3(0.7, 0.7, 0.7), Color(0.3, 0.6, 0.25).lerp(Color(0.9, 0.4, 0.6), float(i % 3) / 3.0))
	solid(x, z, 4.5)

var pads: Array = []      # kandang hewan: [titik tengah, setengah ukuran]; penjaganya berdiri di depan pagar (npcs.gd)

## Kota atau desa tanpa kandang mendapat satu di tepi jalan, di lahan datar yang masih kosong.
func _ensure_paddock() -> void:
	if not pads.is_empty() or interacts.any(func(it): return str(it.get("nid", "")) == "ROLE:STABLE"):
		return
	var h3: Vector3 = w.get("hub")
	var hub := Vector2(h3.x, h3.z)
	for half in [Vector2(8.0, 6.0), Vector2(6.0, 5.0)]:
		var r := 34.0
		while r < 175.0:
			for i in 28:
				var p := hub + Vector2.from_angle(i * TAU / 28.0 + r) * r
				var lot: Vector2 = half + Vector2(1.0, 1.0)
				if wall_rect.size.x > 0.0 and not wall_rect.grow(-half.length() - 1.5).has_point(p):
					continue
				if not _lot_ok(p, lot, 0.0) or road_bite(p, lot + Vector2.ONE * 9.0, 0.0) <= 0.0 or not _dry(p, half.length() + 1.0) or _on_court(p, half.length() + 2.0):
					continue
				if w.call("blocked_by_solid", p, half.length() + 0.6):
					continue
				var lo := INF
				var hi := -INF
				for c in [Vector2(-1, -1), Vector2(1, -1), Vector2(1, 1), Vector2(-1, 1), Vector2.ZERO]:
					var y := gy(p.x + c.x * half.x, p.y + c.y * half.y)
					lo = minf(lo, y)
					hi = maxf(hi, y)
				if hi - lo > 0.7:
					continue
				_lots.append([p, half.length() * 0.78])
				paddock(p.x, p.y, half.x, half.y)
				w.call("add_solid", [p, half.length(), half, 0.0, gy(p.x, p.y) + 1.3])
				return
			r += 4.0
	push_warning("tidak ada lahan kandang di %s" % id)

func paddock(x: float, z: float, rw: float, rd: float) -> void:
	pads.append([Vector2(x, z), Vector2(rw, rd)])
	var wood := Color(0.5, 0.35, 0.2)
	var y0 := gy(x, z)
	var pts := [Vector2(x - rw, z - rd), Vector2(x + rw, z - rd), Vector2(x + rw, z + rd), Vector2(x - rw, z + rd)]
	for i in 4:
		var a: Vector2 = pts[i]
		var b: Vector2 = pts[(i + 1) % 4]
		var n := int(a.distance_to(b) / 2.5)
		for k in n + 1:
			var p := a.lerp(b, float(k) / n)
			box(Vector3(p.x, gy(p.x, p.y), p.y), Vector3(0.2, 1.3, 0.2), wood)
		var mid := (a + b) * 0.5
		var horizontal := absf(b.x - a.x) > 0.1
		for rail in [0.55, 1.05]:
			box(Vector3(mid.x, gy(mid.x, mid.y) + rail, mid.y), Vector3(a.distance_to(b), 0.12, 0.1) if horizontal else Vector3(0.1, 0.12, a.distance_to(b)), wood)
	# kuda sederhana
	for i in 3:
		var hx := x + rng.randf_range(-rw * 0.6, rw * 0.6)
		var hz := z + rng.randf_range(-rd * 0.6, rd * 0.6)
		_horse(hx, hz, rng.randf() * TAU, ["HORSE", "PONY", "HORSE"][i])
	solid(x, z, minf(rw, rd))

var animals: Array = []       # kuda kandang: [node, pewaktu, sudut tujuan]

func _horse(x: float, z: float, rot: float, kind: String) -> void:
	var n: Node3D = load("res://scripts/beast.gd").new()
	w.add_child(n)
	n.set_meta("solid", true)
	n.call("build", kind)
	n.position = Vector3(x, gy(x, z), z)
	n.rotation.y = rot
	n.set("_t", randf() * 20.0)
	n.call("animate", 0.05, false)
	animals.append([n, randf() * 6.0, rot])

## Kuda kandang hidup: merumput, menoleh, sesekali berputar di tempat. Hanya yang dekat dengan pemain.
func _update_animals(delta: float) -> void:
	for a in animals:
		var n: Node3D = a[0]
		if n.position.distance_squared_to(player_pos) > 3600.0:
			continue
		a[1] = float(a[1]) - delta
		if float(a[1]) <= 0.0:
			a[1] = randf_range(5.0, 12.0)
			n.set("graze", randf() < 0.55)
			if randf() < 0.4:
				a[2] = n.rotation.y + randf_range(-1.1, 1.1)
		var off := angle_difference(n.rotation.y, float(a[2]))
		var turn := absf(off) > 0.05
		n.set("hurry", 0.0)
		if turn:
			n.rotation.y += signf(off) * minf(absf(off), delta * 0.5)
		n.call("animate", delta, turn)

## Naga sederhana yang terbang memutar di langit (Tumapel).
func dragon_flyer(center: Vector3, radius: float, speed: float, c: Color) -> void:
	var root := Node3D.new()
	w.add_child(root)
	var mat := _mat(c, 0.6)
	var body := MeshInstance3D.new()
	var cap := CapsuleMesh.new()
	cap.radius = 0.9
	cap.height = 6.0
	cap.material = mat
	body.mesh = cap
	body.rotation.x = PI * 0.5
	root.add_child(body)
	var head := MeshInstance3D.new()
	var hs := SphereMesh.new()
	hs.radius = 0.8
	hs.height = 1.4
	hs.material = mat
	head.mesh = hs
	head.position = Vector3(0, 0.4, 3.4)
	root.add_child(head)
	var tail := MeshInstance3D.new()
	var tc := CylinderMesh.new()
	tc.top_radius = 0.05
	tc.bottom_radius = 0.5
	tc.height = 5.0
	tc.material = mat
	tail.mesh = tc
	tail.rotation.x = -PI * 0.5
	tail.position = Vector3(0, 0, -5.0)
	root.add_child(tail)
	var wings := []
	for s in [-1.0, 1.0]:
		var piv := Node3D.new()
		piv.position = Vector3(s * 0.7, 0.4, 0.4)
		root.add_child(piv)
		var wm := MeshInstance3D.new()
		var pm := PrismMesh.new()
		pm.size = Vector3(7.0, 0.1, 4.0)
		pm.material = _mat(c.darkened(0.2), 0.7)
		wm.mesh = pm
		wm.position = Vector3(s * 3.5, 0, 0)
		piv.add_child(wm)
		wings.append(piv)
	flyers.append({"node": root, "c": center, "r": radius, "speed": speed, "t": rng.randf() * TAU, "wings": wings})

func waterfall(x: float, z: float, width: float, top: float, bottom: float) -> void:
	var qm := QuadMesh.new()
	qm.size = Vector2(width, top - bottom)
	var sh := Shader.new()
	sh.code = """
shader_type spatial;
render_mode unshaded, cull_disabled, blend_mix;
uniform sampler2D n : repeat_enable, filter_linear;
void fragment() {
	float v = texture(n, vec2(UV.x * 2.0, UV.y * 1.5 - TIME * 1.2)).r;
	ALBEDO = mix(vec3(0.55, 0.78, 0.95), vec3(1.0), smoothstep(0.55, 0.8, v));
	ALPHA = 0.82;
}
"""
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("n", w.call("_noise_texture", 0.05, 21))
	qm.material = mat
	var mi := MeshInstance3D.new()
	mi.mesh = qm
	mi.position = Vector3(x, (top + bottom) * 0.5, z)
	w.add_child(mi)
	if w.get("quality") >= 1:
		var mist := CPUParticles3D.new()
		mist.amount = 30
		mist.lifetime = 2.0
		mist.emission_shape = CPUParticles3D.EMISSION_SHAPE_BOX
		mist.emission_box_extents = Vector3(width * 0.5, 0.5, 1.0)
		mist.direction = Vector3.UP
		mist.initial_velocity_min = 0.5
		mist.initial_velocity_max = 1.5
		mist.gravity = Vector3.ZERO
		mist.scale_amount_min = 1.0
		mist.scale_amount_max = 2.2
		var sm := SphereMesh.new()
		sm.radius = 0.5
		sm.height = 1.0
		sm.radial_segments = 6
		sm.rings = 3
		sm.material = _mat(Color(1, 1, 1, 0.25), 1.0)
		mist.mesh = sm
		mist.position = Vector3(x, bottom + 0.5, z + 1.5)
		w.add_child(mist)

var _unit_prism: PrismMesh

func _roof_color() -> Color:
	match id:
		"FORTRESS": return Color(0.25, 0.27, 0.32)
		"SYLVARIA": return Color(0.36, 0.40, 0.24)
		"PORT": return Color(0.66, 0.34, 0.23)
	return Color(0.24, 0.38, 0.48)

func _base_color() -> Color:
	match id:
		"FORTRESS": return Color(0.45, 0.44, 0.45)
		"SYLVARIA": return Color(0.60, 0.56, 0.47)
		"PORT": return Color(0.92, 0.9, 0.84)
	return Color(0.86, 0.82, 0.74)

## Jendela berbingkai kayu dengan kaca gelap, palang, ambang, dan daun jendela (opsional).
## p = tengah bawah jendela di permukaan dinding; o = arah keluar dinding.
func window(p: Vector3, o: Vector3, ww: float, hh: float, rot: float, frame: Color, shutter := Color(0, 0, 0, 0)) -> void:
	var r := Vector3(o.z, 0, -o.x)
	box(p - Vector3(0, 0.08, 0) + o * 0.02, Vector3(ww + 0.24, hh + 0.16, 0.12), frame, rot)
	skin = "glass"
	box(p + o * 0.07, Vector3(ww, hh, 0.06), Color(0.30, 0.36, 0.42), rot)
	skin = "plain"
	box(p + o * 0.1, Vector3(0.07, hh, 0.05), frame, rot)
	box(p + Vector3(0, hh * 0.52, 0) + o * 0.1, Vector3(ww, 0.07, 0.05), frame, rot)
	skin = ""
	box(p - Vector3(0, 0.2, 0) + o * 0.14, Vector3(ww + 0.4, 0.12, 0.28), frame.lightened(0.08), rot)
	if shutter.a > 0.0:
		skin = "woodv"
		for s in [-1.0, 1.0]:
			box(p + r * s * (ww * 0.5 + 0.12 + ww * 0.24) + o * 0.05, Vector3(ww * 0.48, hh + 0.05, 0.08), shutter, rot)
		skin = ""

## Atap pelana: dinding segitiga + dua bidang genteng yang menjorok, papan tepi, dan bubungan.
## Bubungan sejajar sumbu X lokal b.
func gable(c: Vector3, b: Basis, length: float, depth: float, h: float, wall_c: Color, roof: Color, trim: Color, over := 0.7) -> void:
	if _unit_prism == null:
		_unit_prism = PrismMesh.new()
	var keep := skin
	skin = "plaster" if wall_c.v > 0.6 else "fieldstone"
	_prim_batch("prism", _unit_prism, wall_c, Transform3D(b * Basis(Vector3.UP, PI * 0.5).scaled(Vector3(length, h, depth)), c + Vector3(0, h * 0.5, 0)))
	var ang := atan2(h, depth * 0.5)
	var run := Vector2(depth * 0.5, h).length() + over
	var kind := Surf.guess("prism", roof)
	if id == "SYLVARIA":
		kind = "shingle"
	for s in [-1.0, 1.0]:
		var tilt := Basis(Vector3.RIGHT, ang * s)
		var mid := Vector3(0, h - sin(ang) * run * 0.5 + 0.1, s * cos(ang) * run * 0.5)
		skin = kind
		_prim_batch("box", _unit_box, roof, Transform3D(b * tilt * Basis().scaled(Vector3(length + over * 1.6, 0.2, run)), c + b * mid))
		skin = "wood"
		for e in [-1.0, 1.0]:
			_prim_batch("box", _unit_box, trim, Transform3D(b * tilt * Basis().scaled(Vector3(0.14, 0.34, run + 0.04)), c + b * (mid + Vector3(e * (length * 0.5 + over * 0.8), -0.02, 0))))
	skin = "plain"
	_prim_batch("box", _unit_box, roof.darkened(0.25), Transform3D(b * Basis().scaled(Vector3(length + over * 1.6, 0.22, 0.34)), c + Vector3(0, h + 0.17, 0)))
	skin = keep

var _pyr: ArrayMesh

## Atap limas bersisi empat (alas di c).
func _pyramid(c: Vector3, b: Basis, size: Vector3, roof: Color) -> void:
	if _pyr == null:
		var st := SurfaceTool.new()
		st.begin(Mesh.PRIMITIVE_TRIANGLES)
		var p := [Vector3(-0.5, 0, -0.5), Vector3(0.5, 0, -0.5), Vector3(0.5, 0, 0.5), Vector3(-0.5, 0, 0.5)]
		for k in 4:
			var q0: Vector3 = p[k]
			var q1: Vector3 = p[(k + 1) % 4]
			st.set_normal(-(q1 - q0).cross(Vector3(0, 1, 0) - q0).normalized())
			for v in [q0, q1, Vector3(0, 1, 0)]:
				st.add_vertex(v)
		_pyr = st.commit()
	var kind: String = "shingle" if id == "SYLVARIA" else Surf.guess("pyr", roof)
	if kind == "":
		kind = "shingle"
	var key := "pyr%s" % roof
	if not _batches.has(key):
		var m: ArrayMesh = _pyr.duplicate()
		m.surface_set_material(0, Surf.mat(kind, roof))
		_batch(key, m, Transform3D(b * Basis().scaled(size), c))
	else:
		_batch(key, _batches[key]["mesh"], Transform3D(b * Basis().scaled(size), c))

func chimney(p: Vector3, h: float, c: Color, rot: float) -> void:
	skin = "brick"
	box(p, Vector3(0.85, h, 0.85), c, rot)
	box(p + Vector3(0, h, 0), Vector3(1.1, 0.22, 1.1), c.darkened(0.1), rot)
	skin = "plain"
	cyl(p + Vector3(0, h + 0.2, 0), 0.16, 0.45, Color(0.42, 0.24, 0.17))
	skin = ""

## Rumah prosedural bertekstur. variant 0-3 = rumah besar 2 lantai, 4-5 = pondok 1 lantai (-1 = acak
## rumah besar). Depan rumah = arah +Z lokal (diputar rot). Mengembalikan posisi depan pintu.
func big_house(x: float, z: float, rot: float, tint := Color(1, 1, 1), variant := -1) -> Vector2:
	if variant < 0:
		variant = rng.randi() % 4
	var site := off_road(Vector2(x, z), Vector2(5.3, 4.3) if variant < 4 else Vector2(4.4, 3.8), rot)
	x = site.x
	z = site.y
	tint = tint.lerp(Color(1, 1, 1), 0.6)
	var y := gy(x, z) - 0.3
	var b := Basis(Vector3.UP, rot)
	var o := b * Vector3(0, 0, 1)
	var L := func(lx: float, ly: float, lz: float) -> Vector3:
		return Vector3(x, y, z) + b * Vector3(lx, ly, lz)
	var base_c := _base_color() * tint
	base_c = base_c.darkened([0.0, 0.08][rng.randi() % 2])
	var roof := _roof_color().darkened([0.0, 0.12, 0.24][rng.randi() % 3])
	var beam: Color = [Color(0.30, 0.20, 0.13), Color(0.24, 0.17, 0.12), Color(0.36, 0.26, 0.17)][rng.randi() % 3]
	var pl_list := [Color(0.90, 0.86, 0.76), Color(0.88, 0.78, 0.62), Color(0.82, 0.82, 0.78), Color(0.86, 0.72, 0.60)]
	if id == "FORTRESS":
		pl_list = [Color(0.62, 0.60, 0.57), Color(0.68, 0.62, 0.54)]
	var plaster: Color = (pl_list[rng.randi() % pl_list.size()] as Color) * tint
	var shut: Color = [Color(0.22, 0.34, 0.30), Color(0.42, 0.18, 0.15), Color(0.24, 0.30, 0.42), Color(0.36, 0.26, 0.17)][rng.randi() % 4]
	var stone_skin: String = "plaster" if id == "TIDEWATER" else "fieldstone" if id in ["FORTRESS", "SYLVARIA"] else "sandstone"
	var bw := rng.randf_range(8.0, 10.0)
	var d := rng.randf_range(6.5, 7.5)
	if variant >= 4:
		bw = rng.randf_range(6.6, 8.2)
		d = rng.randf_range(5.6, 6.4)
	var flowers := [Color(0.85, 0.3, 0.4), Color(0.95, 0.75, 0.25), Color(0.55, 0.45, 0.85)]
	var back := -o
	var side := b * Vector3(1, 0, 0)
	var body := func(ly: float, sx: float, h: float, sz: float, c: Color, sk: String) -> void:
		skin = sk
		box(L.call(0, ly, 0), Vector3(sx, h, sz), c, rot)
		skin = ""
	match variant:
		0:
			# rumah kayu-plester: lantai atas menjorok dengan rangka balok
			body.call(0.0, bw, 3.4, d, base_c, stone_skin)
			body.call(3.4, bw + 0.8, 0.32, d + 0.8, beam, "wood")
			body.call(3.7, bw + 0.6, 3.0, d + 0.6, plaster, "plaster")
			for f in [1.0, -1.0]:
				var fz: float = f * (d * 0.5 + 0.33)
				for i in 5:
					box(L.call(-bw * 0.5 - 0.2 + i * (bw + 0.4) / 4.0, 3.7, fz), Vector3(0.26, 3.0, 0.14), beam, rot)
				for ly in [5.15, 6.45]:
					box(L.call(0, ly, fz), Vector3(bw + 0.6, 0.22, 0.13), beam, rot)
				# balok silang
				for i in [0, 3]:
					var cx: float = -bw * 0.5 - 0.2 + (i + 0.5) * (bw + 0.4) / 4.0
					skin = "wood"
					_prim_batch("box", _unit_box, beam, Transform3D(b * Basis(Vector3(0, 0, 1), (0.62 if i == 0 else -0.62)) * Basis().scaled(Vector3(2.4, 0.2, 0.12)), L.call(cx, 4.5, fz)))
					skin = ""
			for f in [-1.0, 1.0]:
				for i in 4:
					box(L.call(f * (bw * 0.5 + 0.33), 3.7, -d * 0.5 - 0.2 + i * (d + 0.4) / 3.0), Vector3(0.14, 3.0, 0.26), beam, rot)
			gable(L.call(0, 6.7, 0), b, bw + 0.6, d + 0.6, 3.4, plaster, roof, beam)
			chimney(L.call(bw * 0.28, 7.4, -d * 0.18), 3.4, Color(0.55, 0.36, 0.28), rot)
			for i in 3:
				var lx := -bw * 0.31 + i * bw * 0.31
				window(L.call(lx, 5.35 - 0.95, d * 0.5 + 0.3), o, 0.95, 1.15, rot, beam)
				skin = "wood"
				box(L.call(lx, 3.95, d * 0.5 + 0.62), Vector3(1.3, 0.26, 0.32), beam.lightened(0.1), rot)
				skin = ""
				sph(L.call(lx, 4.28, d * 0.5 + 0.62), Vector3(0.58, 0.2, 0.2), Color(0.16, 0.30, 0.12))
				for q in 3:
					sph(L.call(lx - 0.35 + q * 0.35, 4.44, d * 0.5 + 0.68), Vector3(0.1, 0.1, 0.1), flowers[(i + q) % 3])
		1:
			# rumah batu atap limas dengan balkon kayu
			body.call(0.0, bw, 3.3, d, base_c.darkened(0.08), stone_skin)
			body.call(3.3, bw + 0.2, 0.3, d + 0.2, base_c.lightened(0.05), "marble")
			body.call(3.6, bw - 0.1, 2.8, d - 0.1, plaster, "plaster")
			skin = "ashlar"
			for k in 4:
				for q in 8:
					box(L.call((-1.0 if k % 2 == 0 else 1.0) * (bw * 0.5 - 0.1), q * 0.8, (-1.0 if k < 2 else 1.0) * (d * 0.5 - 0.1)), Vector3(0.75 if q % 2 == 0 else 0.55, 0.74, 0.55 if q % 2 == 0 else 0.75), base_c.darkened(0.02), rot)
			skin = ""
			body.call(6.35, bw + 0.9, 0.25, d + 0.9, beam, "wood")
			_pyramid(L.call(0, 6.55, 0), b, Vector3(bw + 1.5, 3.6, d + 1.5), roof)
			box(L.call(0, 3.3, d * 0.5 + 0.75), Vector3(bw * 0.62, 0.22, 1.5), beam, rot)
			for i in 9:
				box(L.call(-bw * 0.3 + i * bw * 0.075, 3.5, d * 0.5 + 1.42), Vector3(0.09, 0.95, 0.09), beam, rot)
			box(L.call(0, 4.42, d * 0.5 + 1.42), Vector3(bw * 0.62, 0.12, 0.16), beam, rot)
			for s in [-1.0, 1.0]:
				skin = "wood"
				_prim_batch("box", _unit_box, beam, Transform3D(b * Basis(Vector3(1, 0, 0), 0.8) * Basis().scaled(Vector3(0.2, 1.8, 0.2)), L.call(s * bw * 0.26, 2.75, d * 0.5 + 0.6)))
				skin = ""
				window(L.call(s * bw * 0.33, 4.15, d * 0.5 - 0.05), o, 1.0, 1.4, rot, beam, shut)
			skin = "woodv"
			box(L.call(0, 3.55, d * 0.5), Vector3(1.3, 2.3, 0.1), shut, rot)
			skin = ""
			chimney(L.call(-bw * 0.3, 6.2, 0), 3.6, base_c.darkened(0.15), rot)
		2:
			# rumah menara: badan 2 lantai + menara bundar beratap kerucut
			body.call(0.0, bw, 6.2, d, base_c, stone_skin)
			body.call(3.1, bw + 0.24, 0.28, d + 0.24, base_c.lightened(0.1), "marble")
			gable(L.call(0, 6.2, 0), b, bw, d, 3.0, base_c, roof, beam)
			var tc: Vector3 = L.call(-bw * 0.5, 0, d * 0.5)
			skin = stone_skin
			cyl(tc, 2.0, 8.8, base_c.darkened(0.04))
			skin = "marble"
			cyl(tc + Vector3(0, 3.1, 0), 2.1, 0.28, base_c.lightened(0.1))
			cyl(tc + Vector3(0, 8.6, 0), 2.25, 0.35, base_c.lightened(0.1))
			skin = ""
			cone(tc + Vector3(0, 8.9, 0), 2.7, 4.4, roof.darkened(0.08))
			sph(tc + Vector3(0, 13.4, 0), Vector3(0.18, 0.18, 0.18), Color(0.85, 0.65, 0.25))
			for k in 3:
				var a2 := rot + PI * 0.25 - 0.9 + k * 0.9
				var od := Vector3(sin(a2), 0, cos(a2))
				window(tc + od * 1.98 + Vector3(0, 2.0 + k * 2.1, 0), od, 0.7, 1.1, a2, beam)
			for i in 2:
				var lx := bw * 0.08 + i * bw * 0.28
				window(L.call(lx, 4.0, d * 0.5), o, 1.0, 1.35, rot, beam, shut)
			chimney(L.call(bw * 0.3, 6.6, -d * 0.2), 3.4, base_c.darkened(0.15), rot)
		3:
			# rumah bata kota: garis batu, atap curam, jendela loteng, dua cerobong
			var brick := Color(0.60, 0.41, 0.33) * tint
			if id == "FORTRESS":
				brick = Color(0.44, 0.40, 0.40) * tint
			elif id == "SYLVARIA":
				brick = Color(0.52, 0.41, 0.3) * tint
			body.call(0.0, bw + 0.2, 0.9, d + 0.2, base_c.darkened(0.1), "ashlar")
			body.call(0.9, bw, 5.1, d, brick, "brick")
			body.call(3.2, bw + 0.16, 0.24, d + 0.16, base_c, "marble")
			body.call(5.9, bw + 0.5, 0.32, d + 0.5, base_c, "marble")
			gable(L.call(0, 6.2, 0), b, bw, d, 3.9, brick, roof, base_c, 0.45)
			for i in 3:
				var lx := -bw * 0.31 + i * bw * 0.31
				window(L.call(lx, 3.85, d * 0.5), o, 0.95, 1.5, rot, base_c.lightened(0.1), shut)
				if i != 1:
					# jendela loteng
					skin = "plaster"
					box(L.call(lx, 7.0, d * 0.5 - 1.3), Vector3(1.5, 1.5, 1.7), plaster, rot)
					skin = ""
					window(L.call(lx, 7.25, d * 0.5 - 0.46), o, 0.75, 0.95, rot, base_c.lightened(0.1))
					gable(L.call(lx, 8.5, d * 0.5 - 1.3), b * Basis(Vector3.UP, PI * 0.5), 1.7, 1.5, 0.75, plaster, roof, base_c, 0.25)
			for s in [-1.0, 1.0]:
				chimney(L.call(s * bw * 0.4, 7.0, 0), 4.2, brick.darkened(0.12), rot)
		4:
			# pondok batu: dinding batu lapang, atap curam, beranda kecil
			body.call(0.0, bw, 3.2, d, base_c.darkened(0.06), "fieldstone")
			body.call(3.1, bw + 0.3, 0.2, d + 0.3, beam, "wood")
			gable(L.call(0, 3.3, 0), b, bw, d, 3.5, plaster, roof, beam, 0.8)
			chimney(L.call(-bw * 0.36, 3.6, -d * 0.1), 4.4, base_c.darkened(0.18), rot)
			gable(L.call(0, 2.85, d * 0.5 + 0.8), b * Basis(Vector3.UP, PI * 0.5), 1.7, 2.4, 1.1, plaster, roof, beam, 0.25)
			for s in [-1.0, 1.0]:
				box(L.call(s * 1.05, 0.2, d * 0.5 + 1.5), Vector3(0.2, 2.7, 0.2), beam, rot)
		_:
			# pondok kayu-plester dengan rangka balok dan kap kayu bakar
			body.call(0.0, bw + 0.1, 0.9, d + 0.1, base_c.darkened(0.1), "fieldstone")
			body.call(0.9, bw, 2.5, d, plaster, "plaster")
			for f in [1.0, -1.0]:
				for i in 5:
					box(L.call(-bw * 0.5 + 0.1 + i * (bw - 0.2) / 4.0, 0.9, f * (d * 0.5 + 0.03)), Vector3(0.22, 2.5, 0.12), beam, rot)
				box(L.call(0, 3.2, f * (d * 0.5 + 0.03)), Vector3(bw, 0.24, 0.14), beam, rot)
				for i in 3:
					box(L.call(f * (bw * 0.5 + 0.03), 0.9, -d * 0.5 + 0.1 + i * (d - 0.2) / 2.0), Vector3(0.12, 2.5, 0.22), beam, rot)
			gable(L.call(0, 3.4, 0), b, bw, d, 3.0, plaster, roof, beam, 0.8)
			chimney(L.call(bw * 0.3, 4.2, -d * 0.2), 3.3, Color(0.52, 0.36, 0.29), rot)
			for q in 9:
				skin = "plain"
				_prim_batch("cyl", _unit_cyl, Color(0.42, 0.30, 0.2), Transform3D(b * Basis(Vector3(1, 0, 0), PI * 0.5) * Basis().scaled(Vector3(0.28, 1.0, 0.28)), L.call(bw * 0.5 + 0.7 + (q % 3) * 0.29, 0.5 + (q / 3) * 0.27, -d * 0.2)))
				skin = ""
	# lantai bawah (semua varian): pintu berbingkai, kanopi, anak tangga, jendela, lentera
	for s in [-1.0, 1.0]:
		if not (variant == 2 and s < 0.0):
			window(L.call(s * bw * 0.31, 1.25, d * 0.5), o, 1.05, 1.2, rot, beam, shut)
		window(L.call(s * bw * 0.25, 1.35, -d * 0.5), back, 0.95, 1.1, rot + PI, beam)
		if variant != 2 or s > 0.0:
			window(L.call(s * bw * 0.5, 1.35, 0), side * s, 0.95, 1.1, rot + PI * 0.5 * s, beam)
			if variant < 4:
				window(L.call(s * (bw * 0.5 + (0.3 if variant == 0 else 0.0)), 4.3, 0), side * s, 0.95, 1.2, rot + PI * 0.5 * s, beam)
	skin = "wood"
	box(L.call(0, 0.3, d * 0.5 + 0.02), Vector3(1.75, 2.62, 0.16), beam, rot)
	skin = "woodv"
	box(L.call(0, 0.3, d * 0.5 + 0.08), Vector3(1.35, 2.4, 0.12), Color(0.42, 0.28, 0.17), rot)
	skin = "plain"
	for ly in [0.75, 2.05]:
		box(L.call(-0.2, ly, d * 0.5 + 0.15), Vector3(0.9, 0.09, 0.03), Color(0.12, 0.12, 0.13), rot)
	sph(L.call(0.5, 1.35, d * 0.5 + 0.18), Vector3(0.07, 0.07, 0.07), Color(0.75, 0.58, 0.25))
	skin = ""
	if variant != 1 and variant != 4:
		var tilt := Transform3D(b * Basis(Vector3.RIGHT, 0.45) * Basis().scaled(Vector3(2.3, 0.14, 1.25)), L.call(0, 3.0, d * 0.5 + 0.55))
		skin = Surf.guess("prism", roof)
		_prim_batch("box", _unit_box, roof, tilt)
		skin = ""
	box(L.call(1.25, 2.2, d * 0.5 + 0.28), Vector3(0.24, 0.36, 0.24), Color(1.0, 0.8, 0.45), rot, 1.2)
	skin = "ashlar"
	box(L.call(0, 0.0, d * 0.5 + 0.75), Vector3(2.2, 0.42, 1.5), base_c.darkened(0.12), rot)
	box(L.call(0, 0.0, d * 0.5 + 1.2), Vector3(2.6, 0.24, 1.6), base_c.darkened(0.12), rot)
	skin = ""
	w.call("add_solid", [Vector2(x, z), Vector2(bw, d).length() * 0.5, Vector2(bw, d) * 0.5, rot])
	if variant == 2:
		var tc2: Vector3 = L.call(-bw * 0.5, 0, d * 0.5)
		solid(tc2.x, tc2.z, 2.1)
	var front: Vector3 = L.call(0, 0, d * 0.5 + 1.6)
	_footpath_to(Vector2(front.x, front.z) + (Vector2(front.x, front.z) - Vector2(x, z)).normalized() * 1.0)
	return Vector2(front.x, front.z)

## Rumah berderet di sepanjang garis.
## Lahan kosong terdekat dari alun-alun untuk gedung pemimpin kota (jari-jari rad bebas halangan, jalan, dan air).
func leader_site(rad: float, rmin := 26.0, rmax := 80.0) -> Vector2:
	var r := rmin
	while r < rmax:
		for i in 40:
			var p := hub + Vector2.from_angle(i * TAU / 40.0 + r) * r
			if absf(p.x) > W * 0.5 - 40.0 or absf(p.y) > H * 0.5 - 40.0 or w.call("blocked_by_solid", p, rad):
				continue
			var ok := true
			var y0 := gy(p.x, p.y)
			for k in 12:
				for m in [0.55, 1.0]:
					var q: Vector2 = p + Vector2.from_angle(k * TAU / 12.0) * rad * m
					if paved(q.x, q.y) > 0.02 or w.call("in_water", q.x, q.y) or absf(gy(q.x, q.y) - y0) > 0.9:
						ok = false
				for rv in reserved:
					if (rv as Vector2).distance_to(p) < rad + 7.0:
						ok = false
			if ok:
				return p
		r += 3.0
	return Vector2.INF

## Gedung walikota: dua lantai bertiang batu, menara jam di tengah, dan halaman berpanji. Menghadap alun-alun.
func manor(label: String, wall_c: Color, roof: Color, trim: Color) -> void:
	var p := leader_site(13.0)
	if p == Vector2.INF:
		push_warning("tidak ada lahan gedung walikota di " + id)
		return
	var rot := atan2(hub.x - p.x, hub.y - p.y)
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(p.x, gy(p.x, p.y) - 0.4, p.y)
	var L := func(x: float, y: float, z: float) -> Vector3:
		return o + b * Vector3(x, y, z)
	var stone := Color(0.74, 0.72, 0.68)
	var gold := Color(0.95, 0.76, 0.30)
	skin = "ashlar"
	box(L.call(0, 0, 0), Vector3(21, 1.2, 14), stone, rot)
	for i in 3:
		box(L.call(0, 0, 7.3 + i * 0.5), Vector3(6.0, 1.0 - i * 0.3, 0.6), stone.lightened(0.08), rot)
	skin = "plaster"
	box(L.call(0, 1.2, -0.8), Vector3(18, 7.2, 10), wall_c, rot)
	skin = "wood"
	box(L.call(0, 4.6, -0.8), Vector3(18.3, 0.35, 10.3), trim, rot)
	skin = "woodv"
	for x in [-9.0, -4.6, 4.6, 9.0]:
		box(L.call(x, 1.2, 4.25), Vector3(0.45, 7.2, 0.3), trim, rot)
	skin = "ashlar"
	for x in [-5.4, -1.9, 1.9, 5.4]:
		cyl(L.call(x, 1.2, 6.2), 0.42, 5.2, stone.lightened(0.12))
		box(L.call(x, 1.2, 6.2), Vector3(1.1, 0.4, 1.1), stone, rot)
		box(L.call(x, 6.2, 6.2), Vector3(1.1, 0.35, 1.1), stone, rot)
	box(L.call(0, 6.5, 5.4), Vector3(13.4, 0.5, 3.2), stone.lightened(0.05), rot)
	skin = "plain"
	box(L.call(0, 7.0, 6.9), Vector3(13.4, 0.9, 0.16), trim, rot)
	for x in [-6.6, -3.3, 3.3, 6.6]:
		for y in [2.3, 5.6]:
			box(L.call(x, y, 4.25), Vector3(1.5, 1.7, 0.1), Color(1.0, 0.86, 0.56), rot, 0.6)
			box(L.call(x, y - 0.15, 4.3), Vector3(1.8, 0.14, 0.2), trim, rot)
	box(L.call(0, 1.2, 4.3), Vector3(2.4, 3.4, 0.16), Color(0.30, 0.18, 0.12), rot)
	box(L.call(0, 4.55, 4.36), Vector3(3.0, 0.3, 0.2), gold, rot)
	skin = ""
	_pyramid(L.call(0, 8.4, -0.8), b, Vector3(20.5, 4.2, 12.4), roof)
	# menara jam
	skin = "plaster"
	box(L.call(0, 8.0, 0.4), Vector3(4.4, 7.0, 4.4), wall_c.darkened(0.04), rot)
	skin = "plain"
	box(L.call(0, 14.9, 0.4), Vector3(5.0, 0.35, 5.0), trim, rot)
	box(L.call(0, 12.0, 2.64), Vector3(2.4, 2.4, 0.12), Color(0.96, 0.93, 0.84), rot, 0.3)
	box(L.call(0, 13.1, 2.74), Vector3(0.14, 1.0, 0.08), Color(0.1, 0.1, 0.12), rot)
	box(L.call(0.35, 13.1, 2.74), Vector3(0.7, 0.14, 0.08), Color(0.1, 0.1, 0.12), rot)
	skin = ""
	_pyramid(L.call(0, 15.25, 0.4), b, Vector3(5.8, 5.0, 5.8), roof.darkened(0.08))
	cone(L.call(0, 20.0, 0.4), 0.25, 1.4, gold)
	w.call("add_solid", [p, 12.4, Vector2(10.5, 7.0), rot])
	for s in [-1.0, 1.0]:
		var q: Vector3 = L.call(s * 8.5, 0, 9.4)
		banner(q.x, q.z, _banner_color(), 7.0)
		q = L.call(s * 3.9, 0, 9.4)
		lamp(q.x, q.z, s > 0.0)
	var dr: Vector3 = L.call(0, 0, 10.2)
	interact(dr.x, dr.z, label, "enter", "hall")
	footpaths.append([Vector2(dr.x, dr.z), hub + (p - hub).normalized() * 14.0, 1.8])

func houses(points: Array, tint := Color(1, 1, 1), s := KS) -> void:
	for p in points:
		var q: Vector3 = p   # x, z, rot
		if rng.randf() < 0.4:
			var door := big_house(q.x, q.y, q.z, tint)
			interact(door.x, door.y, "Rumah Besar", "enter", "house2", false)
		else:
			var dd := big_house(q.x, q.y, q.z, tint, 4 + rng.randi() % 2)
			interact(dd.x, dd.y, "Rumah", "enter", "home", false)
		_footpath_to(Vector2(q.x, q.y))

## Jalan setapak dari jalan terdekat ke depan rumah.
func _footpath_to(house: Vector2) -> void:
	var best_d := 1e9
	var best_p := Vector2.ZERO
	var best_hw := 3.0
	for st in streets:
		var a: Vector2 = st[0]
		var b: Vector2 = st[1]
		var ab := b - a
		var t: float = clampf((house - a).dot(ab) / maxf(ab.length_squared(), 0.001), 0.0, 1.0)
		var q := a + ab * t
		var d := house.distance_to(q)
		if d < best_d:
			best_d = d
			best_p = q
			best_hw = st[2]
	if best_d > 40.0 or best_d < best_hw + 1.0:
		return
	var dir := (house - best_p).normalized()
	footpaths.append([best_p + dir * (best_hw - 0.3), house - dir * 2.6, 1.0])

## Isi tepi jalan dengan rumah menghadap jalan (kota terasa ramai), plus lampu jalan.
func fill_streets(count: int, tint: Color, s := KS) -> void:
	var placed := 0
	var tries := 0
	var inner := wall_rect.grow(-9.0) if wall_rect.size.x > 0.0 else Rect2(-W * 0.5 + 30.0, -H * 0.5 + 30.0, W - 60.0 - (W * 0.5 - 40.0 if id == "PORT" else 0.0), H - 60.0)
	if inner_rect.size.x > 0.0:
		inner = inner_rect
	while placed < count and tries < count * 25:
		tries += 1
		var st: Array = streets[rng.randi() % streets.size()]
		var a: Vector2 = st[0]
		var b: Vector2 = st[1]
		var hw: float = st[2]
		if a.distance_to(b) < 12.0:
			continue
		var t := rng.randf_range(0.1, 0.9)
		var dir := (b - a).normalized()
		var side := Vector2(-dir.y, dir.x) * (1.0 if rng.randf() < 0.5 else -1.0)
		var p := a.lerp(b, t) + side * (hw + rng.randf_range(6.5, 9.0))
		if not inner.has_point(p):
			continue
		if paved(p.x, p.y) > 0.02 or w.call("in_water", p.x, p.y):
			continue
		var near_water := false
		for c in canals:
			if _rect_dist(p, c) < 6.0:
				near_water = true
		if near_water or w.call("blocked_by_solid", p, 5.0):
			continue
		var taken := hill_rect.grow(8.0).has_point(p)
		for sr in stairs:
			taken = taken or (sr["rect"] as Rect2).grow(9.0).has_point(p)
		for rv in reserved:
			if p.distance_to(rv) < 12.0:
				taken = true
		if taken:
			continue
		var rot := atan2(-side.x, -side.y)
		if road_bite(p, Vector2(5.3, 4.3), rot) > 2.5:
			continue
		if rng.randf() < 0.45:
			var door := big_house(p.x, p.y, rot, tint)
			interact(door.x, door.y, "Rumah Besar", "enter", "house2", false)
			footpaths.append([a.lerp(b, t) + side * (hw - 0.3), door, 1.1])
		else:
			var dd := big_house(p.x, p.y, rot, tint, 4 + rng.randi() % 2)
			interact(dd.x, dd.y, "Rumah", "enter", "home", false)
			footpaths.append([a.lerp(b, t) + side * (hw - 0.3), dd, 1.0])
		placed += 1
		if placed % 3 == 0:
			var lp := a.lerp(b, t) + side * (hw + 0.8)
			lamp(lp.x, lp.y, false)

# ===========================================================================
# Bangun (dipanggil setelah terrain siap)
# ===========================================================================

func build() -> void:
	_units()
	fit_bridges()
	fit_stairs()
	_teleport_court()
	match "" if _custom() else id:
		"": _build_custom()
		"FORTRESS": _build_ironcrest()
		"SYLVARIA": _build_sylvaria()
		"PORT": _build_marisa()
		_: _build_dawnhold()
	_build_hill()
	_auto_solids()
	_ensure_paddock()
	_flush()
	for k in _tree_xf:
		var xfs := []
		for t in _tree_xf[k]:
			var tx: float = t[0]
			var tz: float = t[1]
			var sc: float = t[2]
			if _on_court(Vector2(tx, tz), 2.5) or paved(tx, tz) > 0.02 or w.call("in_water", tx, tz) or w.call("blocked_by_solid", Vector2(tx, tz), 0.8 * sc):
				continue
			if _near_path(Vector2(tx, tz), 2.0 + sc):
				continue
			xfs.append(Transform3D(Basis(Vector3.UP, float(t[3])).scaled(Vector3.ONE * sc), Vector3(tx, gy(tx, tz) - 0.15, tz)))
			solid(tx, tz, 0.55 * sc)
		Trees.multi(w, k, xfs, int(w.get("quality")) >= 1)
	_build_graph()
	_spawn_villagers()
	guards = Guards.new()
	guards.setup(self)

## Semua kotak, tiang, dan benda satuan kota yang berdiri di tanah tidak bisa ditembus.
func _auto_solids() -> void:
	for k in _batches:
		var b: Dictionary = _batches[k]
		var m: Mesh = b["mesh"]
		var bb := m.get_aabb()
		for xf in b["xf"]:
			w.call("auto_solid", bb, xf, str(k).begins_with("cyl"))
	w.call("_scan_solids")
	# pintu dan loket digeser ke titik terdekat yang bisa diinjak
	for it in interacts:
		var ip: Vector3 = it["pos"]
		var q := Vector2(ip.x, ip.z)
		for k in 4:
			q = w.call("push_out", q, 0.7)
		it["pos"] = Vector3(q.x, gy(q.x, q.y), q.y)

## Dinding penahan bukit (sisi rendah) dengan celah tangga, kapling villa, dan Kantor Villa.
func _build_hill() -> void:
	if hill.is_empty():
		return
	var D: float = hill["D"]
	var L: float = hill["L"]
	var vc: float = hill["vc"]
	var ve: float = hill["ve"]
	var ds := D / 3.0
	var vf := vc + L * 0.5 - 12.0
	var stone: Color = (palette()["rock"] as Color).lightened(0.15)
	for i in 3:
		var u := i * ds
		var gaps := [ve]
		if i > 0:
			gaps.append(vf)
		gaps.sort()
		var cur := vc - L * 0.5
		for g in gaps:
			_hill_wall(u, cur, float(g) - 5.5, stone, i)
			_stairs(hp(u, float(g)), stone)
			cur = float(g) + 5.5
		_hill_wall(u, cur, vc + L * 0.5, stone, i)
	# dinding ujung bukit (tiap tingkat)
	for i in 3:
		for vend in [vc - L * 0.5, vc + L * 0.5]:
			var a := hp(i * ds, vend)
			var b := hp(D, vend)
			var mid := (a + b) * 0.5
			var out := hp((i + 0.5) * ds, vend + (-3.0 if vend < vc else 3.0))
			var vertical: bool = str(hill["side"]) == "e"
			var len := D - i * ds
			var size := Vector3(len, HILL_STEP + 1.6, 1.4) if vertical else Vector3(1.4, HILL_STEP + 1.6, len)
			box(Vector3(mid.x, gy(out.x, out.y) + i * HILL_STEP - 0.6, mid.y), size, stone.darkened(0.05 * i))
			block(Rect2(mid.x - size.x * 0.5, mid.y - size.z * 0.5, size.x, size.z).grow(0.2))
	# kapling villa
	for sp in villa_spots:
		var c: Vector2 = sp[0]
		var rot: float = sp[1]
		var n: int = sp[2]
		var tint: Color = [Color(1.05, 1.0, 0.95), Color(0.95, 1.0, 1.08), Color(1.08, 0.98, 0.9)][n % 3]
		var door := big_house(c.x, c.y, rot, tint)
		interact(door.x, door.y, "Villa %d" % n, "villa", "villa", false, {"villa": n})
		var fwd := Vector2(sin(rot), cos(rot))
		var side := Vector2(fwd.y, -fwd.x)
		var y := gy(c.x, c.y)
		# pagar tanaman di sisi & belakang kapling, kolam di taman belakang
		for sgn in [-1.0, 1.0]:
			var a: Vector2 = c + side * sgn * 11.0 + fwd * 4.0
			var b: Vector2 = c + side * sgn * 11.0 - fwd * 12.0
			var mid: Vector2 = (a + b) * 0.5
			box(Vector3(mid.x, gy(mid.x, mid.y), mid.y), Vector3(0.8, 1.0, 16.0), Color(0.25, 0.5, 0.25), rot)
		var back := c - fwd * 12.0
		box(Vector3(back.x, gy(back.x, back.y), back.y), Vector3(22.0, 1.0, 0.8), Color(0.25, 0.5, 0.25), rot)
		var pool := c - fwd * 8.6
		box(Vector3(pool.x, y - 0.25, pool.y), Vector3(7.0, 0.35, 3.0), Color(0.85, 0.82, 0.75), rot)
		box(Vector3(pool.x, y - 0.18, pool.y), Vector3(6.2, 0.35, 2.3), Color(0.25, 0.6, 0.85), rot, 0.4)
		lamp(door.x + side.x * 2.2, door.y + side.y * 2.2, false)
		var sign := Label3D.new()
		sign.text = "VILLA %d" % n
		sign.billboard = BaseMaterial3D.BILLBOARD_ENABLED
		sign.font_size = 40
		sign.pixel_size = 0.01
		sign.outline_size = 8
		sign.modulate = Color(1.0, 0.9, 0.6)
		sign.position = Vector3(door.x, gy(door.x, door.y) + 3.4, door.y)
		w.add_child(sign)
	# Kantor Villa di kaki bukit, menghadap jalan masuk
	var off := hp(-14.0, ve - 12.0) if hill["side"] == "e" else hp(-14.0, ve - 12.0)
	var face := hp(-14.0, ve) - off
	var odoor := big_house(off.x, off.y, atan2(face.x, face.y), Color(1.0, 0.95, 0.85))
	interact(odoor.x, odoor.y, "Kantor Villa", "villa_desk", "", true)
	# pohon taman di bukit
	for k in 14:
		var tu := rng.randf_range(2.0, D - 4.0)
		var tv := rng.randf_range(vc - L * 0.5 + 4.0, vc + L * 0.5 - 4.0)
		var tp := hp(tu, tv)
		tree_at(_city_tree_kind(), tp.x, tp.y, rng.randf_range(0.8, 1.2))

## Dinding penahan di tepi teras ke-i (u tetap) dari v0 ke v1, diukur dari sisi bawah.
func _hill_wall(u: float, v0: float, v1: float, c: Color, level: int) -> void:
	if v1 - v0 < 0.5:
		return
	var a := hp(u, v0)
	var b := hp(u, v1)
	var mid := (a + b) * 0.5
	var low := hp(u - 2.5, (v0 + v1) * 0.5)
	var base := gy(low.x, low.y) - 0.6
	var vertical: bool = str(hill["side"]) == "e"
	var size := Vector3(1.4, HILL_STEP + 0.9, v1 - v0) if vertical else Vector3(v1 - v0, HILL_STEP + 0.9, 1.4)
	box(Vector3(mid.x, base, mid.y), size, c.darkened(0.05 * level))
	var n := int((v1 - v0) / 3.0)
	for k in n:
		var p := hp(u + 0.4, v0 + (k + 0.5) * (v1 - v0) / n)
		box(Vector3(p.x, gy(p.x, p.y), p.y), Vector3(0.6, 1.0, 0.6), c.lightened(0.1))
	block_low(Rect2(mid.x - size.x * 0.5, mid.y - size.z * 0.5, size.x, size.z).grow(0.2), base + size.y)

func _near_path(p: Vector2, margin: float) -> bool:
	for lst in [streets, footpaths]:
		for st in lst:
			var a: Vector2 = st[0]
			var b: Vector2 = st[1]
			var ab := b - a
			var t: float = clampf((p - a).dot(ab) / maxf(ab.length_squared(), 0.001), 0.0, 1.0)
			if p.distance_to(a + ab * t) < float(st[2]) + margin:
				return true
	return false

## Graf jalan untuk warga: titik tiap 4 m di sepanjang jalan, terhubung berurutan dan di persimpangan.
func _build_graph() -> void:
	graph_pts.clear()
	graph_adj.clear()
	for st in streets:
		var a: Vector2 = st[0]
		var b: Vector2 = st[1]
		var n := maxi(1, int(a.distance_to(b) / 4.0))
		var prev := -1
		for i in n + 1:
			var p := a.lerp(b, float(i) / n)
			if w.call("blocked_by_solid", p, 0.8) or not w.call("walkable", p.x, p.y):
				prev = -1
				continue
			var idx := graph_pts.size()
			graph_pts.append(p)
			graph_adj.append([])
			if prev >= 0:
				(graph_adj[prev] as Array).append(idx)
				(graph_adj[idx] as Array).append(prev)
			prev = idx
	var count := graph_pts.size()
	for i in count:
		var pi: Vector2 = graph_pts[i]
		for j in range(i + 1, count):
			var pj: Vector2 = graph_pts[j]
			if pi.distance_to(pj) < 4.5 and not (graph_adj[i] as Array).has(j):
				(graph_adj[i] as Array).append(j)
				(graph_adj[j] as Array).append(i)

# ---------------------------------------------------------------------------
# Kota Sunda Land: katedral putih-emas di teras utara, kanal & jembatan, air mancur,
# Colosseum timur, pandai besi & kincir air barat, kandang & rumah kaca tenggara.
# ---------------------------------------------------------------------------

func _build_dawnhold() -> void:
	var stone := Color(0.9, 0.88, 0.82)
	var gold := Color(0.95, 0.75, 0.28)
	var roof := Color(0.25, 0.48, 0.52)
	city_walls(stone, Color(0.25, 0.45, 0.55), 9.0)
	terrace_edges(stone.darkened(0.08), [Vector2(0, -42), Vector2(-80, -42)])
	# Katedral agung
	model(B + "building_church_blue.gltf", 0, -72, KS * 2.6, 0.0, 14.0, Color(1.15, 1.12, 1.05))
	for sx in [-1.0, 1.0]:
		var x: float = 15.0 * sx
		var y := gy(x, -64)
		cyl(Vector3(x, y, -64), 2.4, 26.0, stone)
		for k in 4:
			cyl(Vector3(x, y + 6.0 + k * 5.0, -64), 2.6, 0.5, gold)
		cone(Vector3(x, y + 26.0, -64), 2.9, 12.0, roof)
		cyl(Vector3(x, y + 38.0, -64), 0.15, 3.0, gold, 1.5)
		solid(x, -64, 2.8)
	var cy := gy(0, -60)
	cyl(Vector3(0, cy + 14.0, -57.5), 2.6, 0.2, Color(1.0, 0.8, 0.35), 2.0)   # jendela mawar
	# Balai kota / istana di teras barat laut
	model(B + "building_castle_blue.gltf", -82, -76, KS * 1.25, 0.0, 14.0, Color(1.12, 1.1, 1.05))
	model(B + "building_church_blue.gltf", 86, -74, KS * 1.3, 0.0, 7.0, Color(1.1, 1.06, 1.0))
	# Air mancur & plaza
	fountain(hub.x, hub.y, 7.0, stone)
	fountain(-22, 52, 3.5, stone)
	for k in 8:
		var a := k * TAU / 8.0 + 0.2
		lamp(hub.x + cos(a) * 20.0, hub.y + sin(a) * 20.0, k % 2 == 0)
	for k in 6:
		var a := k * TAU / 6.0
		cherry(hub.x + cos(a) * 29.0, hub.y + sin(a) * 25.0, 1.0)
	# kanal: tepi batu
	for c in canals:
		var r: Rect2 = c
		var bank := stone.darkened(0.12)
		if r.size.x > r.size.y:
			_curb(Rect2(r.position.x, r.position.y - 1.0, r.size.x, 1.0), bank)
			_curb(Rect2(r.position.x, r.end.y, r.size.x, 1.0), bank)
		else:
			_curb(Rect2(r.position.x - 1.0, r.position.y, 1.0, r.size.y), bank)
			_curb(Rect2(r.end.x, r.position.y, 1.0, r.size.y), bank)
	_bridge_decks(stone)
	# Pandai besi + kincir air di kanal
	model(B + "building_blacksmith_blue.gltf", -96, 30, KS * 1.3, PI * 0.5, 6.0)
	smoke(Vector3(-96, gy(-96, 30) + 10.0, 30))
	_fire(Vector3(-90, gy(-90, 34) + 1.2, 34), 0.6)
	model(B + "building_watermill_blue.gltf", -66, 72, KS * 1.2, -PI * 0.5, 6.0)
	water_wheel(-56.5, 72, PI * 0.5, 3.6)
	# Colosseum timur
	colosseum(92, 28, 26.0, 21.0, Color(0.88, 0.84, 0.74))
	# Pasar
	for i in 6:
		stall(34 + (i % 3) * 7.0, -4 + (i / 3) * 9.0, 0.0, [Color(0.85, 0.25, 0.2), Color(0.95, 0.8, 0.3), Color(0.25, 0.5, 0.8)][i % 3])
	model(B + "building_market_blue.gltf", 52, -16, KS * 1.1, PI, 6.0)
	model(B + "building_tavern_blue.gltf", -38, -6, KS * 1.15, 0.0, 6.0)
	# Rumah
	houses([Vector3(-110, -2, 0.0), Vector3(-96, -8, 0.4), Vector3(-80, 2, -0.2), Vector3(-112, 50, 1.5), Vector3(-100, 80, 1.2),
		Vector3(-80, 84, 0.3), Vector3(-30, 82, 0.0), Vector3(-14, 72, 0.6), Vector3(18, 76, -0.4), 
		Vector3(56, 60, 0.9), Vector3(108, -20, 0.0), Vector3(40, -30, 0.2)], Color(1.08, 1.05, 1.0))
	model(B + "building_tavern_blue.gltf", -30, -30, KS * 1.1, 0.0, 6.0, Color(1.05, 0.98, 0.9))
	fill_streets(28, Color(1.08, 1.05, 1.0))
	# Tenggara: kandang kuda & rumah kaca
	model(B + "building_barracks_blue.gltf", 100, 78, KS * 0.9, PI, 5.0)
	paddock(76, 78, 11.0, 8.0)
	greenhouse(44, 80)
	# Pohon: cemara di teras, sakura di kota
	for x in [-115, -60, -40, 30, 50, 112]:
		cypress(float(x), -52.0, 1.1)
	for p in [Vector2(-120, 40), Vector2(-75, 40), Vector2(10, 40), Vector2(64, 86), Vector2(118, 0), Vector2(-118, 88), Vector2(30, 60)]:
		cherry(p.x, p.y, rng.randf_range(0.9, 1.3))
	var out := []
	for i in 40:
		var a := rng.randf() * TAU
		var p := Vector2(cos(a) * rng.randf_range(140, 150), sin(a) * rng.randf_range(108, 118))
		out.append(p)
	trees(out)
	for k in 10:
		banner(-120 + k * 26.0, -46.0, Color(0.9, 0.75, 0.25), 7.0)
	interact(0, -50, "Katedral · Quest Utama", "enter", "church")
	interact(-96, 20, "Pandai Besi", "enter", "smith")
	interact(40, 10, "Pasar · Toko", "enter", "shop")
	interact(92, 52, "Colosseum", "npc", "", true, {"nid": "ROLE:GUARD"})
	interact(-82, -55, "Istana Walikota", "enter", "hall")
	interact(-38, 6, "Penginapan Fajar", "enter", "inn", true, {"inn": 0})
	interact(-29.5, -13.5, "Bar Besar · Kedai Naga Emas", "enter", "bar")
	var d_inn2 := big_house(26, 40, 2.4, Color(1.08, 1.05, 1.0))
	interact(d_inn2.x, d_inn2.y, "Penginapan Bulan Perak", "enter", "inn", true, {"inn": 1})
	var d_bar2 := big_house(70, -10, 1.8, Color(1.08, 1.05, 1.0))
	interact(d_bar2.x, d_bar2.y, "Bar Kecil · Cangkir Kayu", "enter", "bar_small")

func _bridge_decks(c: Color) -> void:
	for br in bridges:
		if br.size() > 3:
			_arch(br, c)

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
		var y0 := lerpf(br[1], br[4], u0) + float(br[2]) * sin(PI * u0)
		var y1 := lerpf(br[1], br[4], u1) + float(br[2]) * sin(PI * u1)
		var at := (u0 + u1) * 0.5 * L - L * 0.5
		var ang := atan2(y1 - y0, L / n)
		var sl := L / n / cos(ang) + 0.08
		var ym := (y0 + y1) * 0.5
		var b := Basis(Vector3(0, 0, 1), ang) if along_x else Basis(Vector3(1, 0, 0), -ang)
		var add := func(side: float, y: float, w2: float, h2: float, col: Color) -> void:
			var o := Vector3(m.x + at, y, m.y + side) if along_x else Vector3(m.x + side, y, m.y + at)
			var sz := Vector3(sl, h2, w2) if along_x else Vector3(w2, h2, sl)
			_prim_batch("box", _unit_box, col, Transform3D(b * Basis().scaled(sz), o + Vector3(0, h2 * 0.5, 0)))
		skin = "flag"
		add.call(0.0, ym - 0.5, wd, 0.5, c.darkened(0.16))
		skin = "ashlar"
		for s in [-1.0, 1.0]:
			add.call(s * (wd * 0.5 - 0.2), ym - 0.75, 0.42, 1.65, c.lightened(0.05))
			skin = "plain"
			add.call(s * (wd * 0.5 - 0.2), ym + 0.9, 0.6, 0.14, c.lightened(0.18))
			skin = ""
	for s in [-1.0, 1.0]:
		for e in [-1.0, 1.0]:
			var p := m + (Vector2(e * (L * 0.5 - 0.3), s * (wd * 0.5 - 0.2)) if along_x else Vector2(s * (wd * 0.5 - 0.2), e * (L * 0.5 - 0.3)))
			var yb: float = br[1] if e < 0.0 else br[4]
			box(Vector3(p.x, yb - 0.5, p.y), Vector3(0.7, 1.9, 0.7), c.lightened(0.05))
			sph(Vector3(p.x, yb + 1.62, p.y), Vector3(0.34, 0.34, 0.34), c.lightened(0.18))

## Lantai batu di sisi luar tembok kanal. Tanah di petak peta menurun sampai 3 m di luar tepi kanal, sehingga ada parit
## di belakang tembok; lantai ini menutupnya rata dengan tanah dan ikut dihitung sebagai pijakan (world.height_at).
const APRON := 3.4
var aprons: Array = []     # [Rect2, tinggi awal, tinggi akhir, memanjang sumbu x]
var _apron_grid := {}      # petak 4 m -> aprons yang menyentuhnya

func apron_y(p: Vector2) -> float:
	if aprons.is_empty():
		return -INF
	for a in _apron_grid.get(Vector2i(floori(p.x / 4.0), floori(p.y / 4.0)), []):
		var r: Rect2 = a[0]
		if r.has_point(p):
			return lerpf(a[1], a[2], (p.x - r.position.x) / r.size.x if a[3] else (p.y - r.position.y) / r.size.y)
	return -INF

func _near_apron(p: Vector2) -> bool:
	for o in [Vector2.ZERO, Vector2(1.2, 0), Vector2(-1.2, 0), Vector2(0, 1.2), Vector2(0, -1.2)]:
		if apron_y(p + o) > -INF:
			return true
	return false

func _apron(strip: Rect2, from: float, to: float, along_x: bool, c: Color) -> void:
	# sisi darat = sisi yang tanahnya tinggi 5 m dari tembok
	var half: float = (strip.size.y if along_x else strip.size.x) * 0.5
	var sc := strip.get_center()
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var made := false
	var t := from
	while t < to - 0.1:
		var e := minf(t + 4.0, to)
		var m := (t + e) * 0.5
		var best := 0.0
		var by := -INF
		for sd in [-1.0, 1.0]:
			var q: Vector2 = Vector2(m, sc.y + sd * (half + 5.0)) if along_x else Vector2(sc.x + sd * (half + 5.0), m)
			var y: float = w.call("height_at", q.x, q.y)
			var wet := false
			for cn in canals:
				wet = wet or (cn as Rect2).has_point(q)
			if not wet and y > by:
				by = y
				best = sd
		if best != 0.0 and by > -1.2:
			var r: Rect2 = Rect2(t, sc.y + (half if best > 0.0 else -half - APRON), e - t, APRON) if along_x else Rect2(sc.x + (half if best > 0.0 else -half - APRON), t, APRON, e - t)
			# tinggi di kedua ujung supaya ruas bersambung rata mengikuti tanah
			var ys := []
			for tt in [t, e]:
				var y: float = w.call("height_at", tt, sc.y + best * (half + 5.0)) if along_x else w.call("height_at", sc.x + best * (half + 5.0), tt)
				ys.append((y if absf(y - by) < 1.5 else by) + 0.03)
			aprons.append([r, ys[0], ys[1], along_x])
			for gx in range(floori(r.position.x / 4.0), floori(r.end.x / 4.0) + 1):
				for gz in range(floori(r.position.y / 4.0), floori(r.end.y / 4.0) + 1):
					var gk := Vector2i(gx, gz)
					if not _apron_grid.has(gk):
						_apron_grid[gk] = []
					_apron_grid[gk].append(aprons[-1])
			made = true
			var yb: float = ys[1] if along_x else ys[0]
			var yd: float = ys[0] if along_x else ys[1]
			var v := [Vector3(r.position.x, ys[0], r.position.y), Vector3(r.end.x, yb, r.position.y), Vector3(r.end.x, ys[1], r.end.y), Vector3(r.position.x, yd, r.end.y)]
			st.set_normal(Vector3.UP)
			for k in [0, 1, 2, 0, 2, 3]:
				st.add_vertex(v[k])
			# sisi bawah sampai ke dasar supaya tidak terlihat celah
			for k in 4:
				var a0: Vector3 = v[k]
				var b0: Vector3 = v[(k + 1) % 4]
				var dn := Vector3(0, -4.0, 0)
				st.set_normal((b0 - a0).cross(dn).normalized() * -1.0)
				for q2 in [a0, a0 + dn, b0 + dn, a0, b0 + dn, b0]:
					st.add_vertex(q2)
		t = e
	if made:
		var mi := MeshInstance3D.new()
		mi.mesh = st.commit()
		mi.material_override = Surf.mat("ashlar", c.lightened(0.06))
		mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		w.add_child(mi)

## Tepi batu kanal setinggi pinggang, terputus di jembatan dan persilangan kanal.
func _curb(strip: Rect2, c: Color) -> void:
	var along_x := strip.size.x > strip.size.y
	var iv: Array = []
	for q in canals + bridges.map(func(b: Array) -> Rect2: return (b[0] as Rect2).grow(-0.4)):
		var r: Rect2 = q
		if r.grow(-0.1).intersects(strip):
			iv.append(Vector2(r.position.x, r.end.x) if along_x else Vector2(r.position.y, r.end.y))
	iv.sort_custom(func(a: Vector2, b: Vector2) -> bool: return a.x < b.x)
	var hi: float = strip.end.x if along_x else strip.end.y
	iv.append(Vector2(hi, hi))
	var cur: float = strip.position.x if along_x else strip.position.y
	for v in iv:
		var ln: float = minf(v.x, hi) - cur
		if ln > 0.4:
			var m := cur + ln * 0.5
			var sc := strip.get_center()
			box(Vector3(m, -1.6, sc.y) if along_x else Vector3(sc.x, -1.6, m), Vector3(ln, 2.3, strip.size.y) if along_x else Vector3(strip.size.x, 2.3, ln), c)
			_apron(strip, cur, cur + ln, along_x, c)
		cur = maxf(cur, v.y)

# ---------------------------------------------------------------------------
# Benteng Tumapel: batu gelap, kastil di tebing utara, alun-alun kristal biru,
# bengkel tempa barat, Colosseum batu timur, sarang naga, obor di menara, naga terbang.
# ---------------------------------------------------------------------------

func _build_ironcrest() -> void:
	var stone := Color(0.42, 0.42, 0.45)
	var dark := Color(0.3, 0.3, 0.33)
	city_walls(stone, Color(0, 0, 0, 0), 11.0, true)
	terrace_edges(dark, [Vector2(0, -36), Vector2(-70, -36)])
	model(B + "building_castle_blue.gltf", 0, -66, KS * 2.0, 0.0, 18.0, Color(0.55, 0.55, 0.62))
	for sx in [-1.0, 1.0]:
		tower(30.0 * sx, -58.0, 4.0, 22.0, dark, Color(0.2, 0.22, 0.3), false)
	banner(-12, -44, Color(0.5, 0.1, 0.1), 9.0)
	banner(12, -44, Color(0.5, 0.1, 0.1), 9.0)
	fountain(hub.x, hub.y, 6.0, dark, true)
	for k in 8:
		var a := k * TAU / 8.0
		var px := hub.x + cos(a) * 17.0
		var pz := hub.y + sin(a) * 17.0
		cyl(Vector3(px, gy(px, pz), pz), 0.5, 2.2, dark)
		if w.get("quality") >= 1 and k % 2 == 0:
			_fire(Vector3(px, gy(px, pz) + 2.4, pz), 0.45, k % 4 == 0)
	# Bengkel tempa: cerobong, api, asap, kincir
	model(B + "building_blacksmith_blue.gltf", -88, 10, KS * 1.5, PI * 0.5, 7.0, Color(0.6, 0.58, 0.6))
	cyl(Vector3(-100, gy(-100, 0), 0), 1.6, 16.0, dark)
	smoke(Vector3(-100, gy(-100, 0) + 16.5, 0))
	_fire(Vector3(-80, gy(-80, 16) + 1.0, 16), 0.9)
	box(Vector3(-80, gy(-80, 16), 16), Vector3(3.0, 1.0, 2.0), Color(1.0, 0.45, 0.1), 0.0, 3.0)
	water_wheel(-112, 30, 0.0, 4.0)
	model(B + "building_lumbermill_blue.gltf", -98, 40, KS * 1.1, 0.0, 6.0, Color(0.6, 0.58, 0.6))
	# Pasar tenda
	for i in 5:
		stall(-90 + i * 7.0, 62, 0.0, [Color(0.7, 0.6, 0.4), Color(0.5, 0.15, 0.12), Color(0.35, 0.45, 0.35)][i % 3])
	# Colosseum di batu (timur)
	colosseum(88, 44, 24.0, 20.0, stone)
	# Rumah kayu gelap
	houses([Vector3(-40, -10, 0.0), Vector3(-30, 70, 0.4),
		Vector3(20, 80, 1.2), Vector3(-110, 80, 0.8), Vector3(-50, 88, 0.0), Vector3(55, 80, -0.6), Vector3(105, -10, 0.0)], Color(0.65, 0.62, 0.62))
	model(B + "building_tavern_blue.gltf", -30, 40, KS * 1.2, 0.5, 6.0, Color(0.7, 0.66, 0.64))
	fill_streets(24, Color(0.65, 0.62, 0.62))
	model(B + "building_barracks_blue.gltf", 60, -12, KS * 1.1, PI, 6.0, Color(0.6, 0.58, 0.6))
	# Sarang naga di teras timur laut
	var nx := 92.0
	var nz := -54.0
	var ny := gy(nx, nz)
	for k in 14:
		var a := k * TAU / 14.0
		box(Vector3(nx + cos(a) * 6.0, ny, nz + sin(a) * 6.0), Vector3(5.0, 0.8, 0.9), Color(0.35, 0.25, 0.15), -a + 0.6)
	for k in 3:
		sph(Vector3(nx - 1.5 + k * 1.5, ny + 0.7, nz), Vector3(0.8, 1.1, 0.8), [Color(0.6, 0.2, 0.15), Color(0.3, 0.45, 0.3), Color(0.7, 0.6, 0.3)][k], 0.3)
	_dragon_statue(nx + 10.0, nz + 2.0)
	solid(nx, nz, 7.0)
	dragon_flyer(Vector3(0, 70, -60), 90.0, 0.25, Color(0.45, 0.25, 0.2))
	dragon_flyer(Vector3(40, 55, 0), 120.0, -0.18, Color(0.3, 0.32, 0.35))
	# pinus di lereng
	var pines := []
	for i in 50:
		var a := rng.randf() * TAU
		pines.append(Vector2(cos(a) * rng.randf_range(138, 152), sin(a) * rng.randf_range(115, 128)))
	trees(pines, 5.0, 8.0)
	interact(0, -46, "Kastil Tumapel · Walikota", "enter", "hall")
	interact(-82, 22, "Bengkel Tempa", "enter", "smith")
	interact(-80, 55, "Pasar", "enter", "shop")
	interact(88, 68, "Colosseum", "npc", "", true, {"nid": "ROLE:GUARD"})
	interact(80, -48, "Sarang Naga · Kandang", "npc", "", true, {"nid": "ROLE:STABLE"})
	interact(-30, 52, "Bar Besar · Palu Besi", "enter", "bar")
	var inn_door := big_house(40, -8, PI, Color(0.75, 0.72, 0.72))
	interact(inn_door.x, inn_door.y, "Penginapan Bara", "enter", "inn", true, {"inn": 0})
	var i_inn2 := big_house(30, 52, 0.2, Color(0.75, 0.72, 0.72))
	interact(i_inn2.x, i_inn2.y, "Penginapan Tebing", "enter", "inn", true, {"inn": 1})
	var i_bar2 := big_house(-58, 30, 0.6, Color(0.75, 0.72, 0.72))
	interact(i_bar2.x, i_bar2.y, "Bar Kecil · Bara Api", "enter", "bar_small")

func _dragon_statue(x: float, z: float) -> void:
	var y := gy(x, z)
	var c := Color(0.35, 0.35, 0.38)
	box(Vector3(x, y, z), Vector3(4.0, 1.5, 4.0), c.darkened(0.1))
	sph(Vector3(x, y + 4.0, z), Vector3(2.4, 3.6, 2.2), c)
	sph(Vector3(x, y + 7.4, z + 1.0), Vector3(1.2, 1.2, 1.8), c)
	cone(Vector3(x - 0.5, y + 7.8, z + 0.6), 0.25, 1.4, c.darkened(0.2))
	cone(Vector3(x + 0.5, y + 7.8, z + 0.6), 0.25, 1.4, c.darkened(0.2))
	for s in [-1.0, 1.0]:
		var xf := Transform3D(Basis(Vector3.FORWARD, 0.6 * s).scaled(Vector3(6.0, 0.2, 3.0)), Vector3(x + 3.0 * s, y + 5.6, z - 0.5))
		_prim_batch("box", _unit_box, c.darkened(0.1), xf)
	solid(x, z, 2.6)

# ---------------------------------------------------------------------------
# Desa Tarik: Pohon Dunia raksasa, sungai + air terjun di utara, jembatan kayu,
# pagar kayu runcing, menara jaga, rumah berlumut, amfiteater batu, kandang.
# ---------------------------------------------------------------------------

func _palisade(a: Vector2, b: Vector2) -> void:
	var n := int(a.distance_to(b) / 0.9)
	for i in n:
		var p := a.lerp(b, (i + 0.5) / n)
		var hh := 4.0 + (i % 3) * 0.3
		var y := gy(p.x, p.y) - 0.5
		cyl(Vector3(p.x, y, p.y), 0.42, hh, Color(0.45, 0.3, 0.17))
		cone(Vector3(p.x, y + hh, p.y), 0.42, 0.9, Color(0.5, 0.35, 0.2))
	var horizontal := absf(b.x - a.x) > absf(b.y - a.y)
	var mid := (a + b) * 0.5
	var size := Vector2(a.distance_to(b), 1.2) if horizontal else Vector2(1.2, a.distance_to(b))
	block(Rect2(mid - size * 0.5, size).grow(0.3))

func _build_sylvaria() -> void:
	var wood := Color(0.48, 0.33, 0.2)
	# pagar kayu runcing dengan gerbang
	var r := wall_rect
	var corners := [r.position, Vector2(r.end.x, r.position.y), r.end, Vector2(r.position.x, r.end.y)]
	_palisade(corners[0], corners[1])
	_palisade(corners[1], Vector2(r.end.x, float(HILL["SYLVARIA"]["ve"]) - 7.0))
	_palisade(Vector2(r.end.x, float(HILL["SYLVARIA"]["ve"]) + 7.0), corners[2])
	_palisade(corners[3], Vector2(-7, r.end.y))
	_palisade(Vector2(7, r.end.y), corners[2])
	_palisade(corners[0], Vector2(r.position.x, -37))
	_palisade(Vector2(r.position.x, -23), corners[3])
	for g in [Vector3(0, r.end.y, 0), Vector3(r.position.x, -30, 1), Vector3(r.end.x, float(HILL["SYLVARIA"]["ve"]), 1)]:
		var horizontal: bool = g.z == 0
		for s in [-1.0, 1.0]:
			var px: float = g.x + (8.0 * s if horizontal else 0.0)
			var pz: float = g.y + (0.0 if horizontal else 8.0 * s)
			var y := gy(px, pz)
			for c4 in 4:
				var off := Vector2(1.2 * (1 if c4 % 2 == 0 else -1), 1.2 * (1 if c4 < 2 else -1))
				cyl(Vector3(px + off.x, y, pz + off.y), 0.25, 8.0, wood)
			box(Vector3(px, y + 6.5, pz), Vector3(3.6, 0.3, 3.6), wood)
			cone(Vector3(px, y + 8.0, pz), 2.8, 2.6, Color(0.35, 0.5, 0.25))
			solid(px, pz, 2.2)
		var gy0 := gy(g.x, g.y)
		box(Vector3(g.x, gy0 + 5.2, g.y), Vector3(14.0, 1.0, 1.0) if horizontal else Vector3(1.0, 1.0, 14.0), wood)
	# Pohon Dunia
	var tx := 10.0
	var tz := -48.0
	var ty := gy(tx, tz)
	Trees.multi(w, "giant", [Transform3D(Basis(Vector3.UP, 0.7).scaled(Vector3.ONE * 7.6), Vector3(tx, ty - 0.6, tz))], int(w.get("quality")) >= 1)
	for k in 6:
		var a := k * TAU / 6.0 + 0.3
		box(Vector3(tx + cos(a) * 9.0, ty + 14.0 + k * 2.0, tz + sin(a) * 9.0), Vector3(5.0, 0.4, 5.0), wood, -a)
		lamp(tx + cos(a) * 11.0, tz + sin(a) * 11.0, k % 3 == 0)
	model(B + "building_home_B_blue.gltf", tx + 9.0, tz + 9.0, KS * 1.4, 0.6, 0.0, Color(0.85, 1.0, 0.8))
	solid(tx, tz, 10.0)
	# sungai: tepi batu, air terjun utara
	waterfall(-40, -H * 0.5 + 22.0, 12.0, 16.0, -1.0)
	for i in 24:
		var z := -120.0 + i * 10.0
		for sx in [-48.0, -32.0]:
			sph(Vector3(sx + rng.randf_range(-1, 1), gy(sx, z) - 0.2, z), Vector3(1.8, 1.0, 2.6), Color(0.5, 0.5, 0.48))
	_bridge_decks(wood)
	# Plaza air mancur
	fountain(hub.x, hub.y, 4.5, Color(0.6, 0.6, 0.56))
	for k in 6:
		var a := k * TAU / 6.0
		lamp(hub.x + cos(a) * 14.0, hub.y + sin(a) * 14.0, k % 3 == 0)
	# rumah berlumut & toko
	var moss := Color(0.82, 1.0, 0.75)
	houses([Vector3(-80, -60, 0.2), Vector3(-95, -10, 1.6), Vector3(-100, 60, 1.0), Vector3(-80, 85, 0.0),
		Vector3(95, 40, 0.4), Vector3(30, 80, 0.8)], moss)
	model(B + "building_blacksmith_blue.gltf", -80, 0, KS * 1.2, PI * 0.5, 6.0, Color(0.85, 0.9, 0.8))
	water_wheel(-47, 42, PI * 0.5, 3.4)
	model(B + "building_watermill_blue.gltf", -58, 42, KS, -PI * 0.5, 5.0, moss)
	model(B + "building_market_blue.gltf", 82, 18, KS * 1.1, PI, 6.0, moss)
	for i in 4:
		stall(60 + i * 6.0, 40, 0.3, [Color(0.4, 0.6, 0.3), Color(0.85, 0.8, 0.55), Color(0.6, 0.4, 0.25)][i % 3])
	model(B + "building_tower_A_blue.gltf", -108, -88, KS * 1.3, 0.0, 4.0, Color(0.8, 0.85, 0.75))
	manor("Balai Kepala Suku", Color(0.86, 0.88, 0.76), Color(0.30, 0.46, 0.26), Color(0.36, 0.26, 0.16))
	fill_streets(18, moss)
	# Amfiteater batu
	var ax := 80.0
	var az := -66.0
	for k in 5:
		for i in 14:
			var a := PI * 0.1 + i * PI * 0.8 / 13.0
			var rad := 8.0 + k * 2.4
			box(Vector3(ax + cos(a) * rad, gy(ax, az) + k * 0.6, az - sin(a) * rad), Vector3(2.4, 0.6, 1.8), Color(0.6, 0.6, 0.56), a)
	for k in 4:
		cyl(Vector3(ax - 12.0 + k * 8.0, gy(ax, az), az - 20.0), 0.8, 5.0, Color(0.6, 0.6, 0.56))
	solid(ax, az - 10.0, 12.0)
	# Kandang kuda
	model(B + "building_lumbermill_blue.gltf", 100, 82, KS * 0.9, PI, 5.0, moss)
	paddock(76, 78, 11.0, 8.0)
	# Hutan rapat di sekitar desa
	var forest := []
	for i in 90:
		var a := rng.randf() * TAU
		forest.append(Vector2(cos(a) * rng.randf_range(135, 155), sin(a) * rng.randf_range(112, 130)))
	for i in 18:
		var p := Vector2(rng.randf_range(-115, 115), rng.randf_range(-95, 95))
		if paved(p.x, p.y) < 0.1 and absf(p.x + 40.0) > 12.0 and p.distance_to(Vector2(tx, tz)) > 30.0 and not w.call("blocked_by_solid", p, 4.0):
			forest.append(p)
	trees(forest, 7.0, 11.0)
	# kunang-kunang
	if w.get("quality") >= 1:
		var ff := CPUParticles3D.new()
		ff.amount = 80
		ff.lifetime = 5.0
		ff.emission_shape = CPUParticles3D.EMISSION_SHAPE_BOX
		ff.emission_box_extents = Vector3(110, 3, 90)
		ff.direction = Vector3.UP
		ff.spread = 180.0
		ff.initial_velocity_min = 0.1
		ff.initial_velocity_max = 0.5
		ff.gravity = Vector3.ZERO
		ff.scale_amount_min = 0.08
		ff.scale_amount_max = 0.15
		var sm := SphereMesh.new()
		sm.radius = 0.5
		sm.height = 1.0
		sm.radial_segments = 6
		sm.rings = 3
		sm.material = _mat(Color(0.8, 1.0, 0.4), 0.2, 4.0)
		ff.mesh = sm
		ff.position = Vector3(0, gy(0, 0) + 2.5, 0)
		w.add_child(ff)
	interact(tx, tz + 14.0, "Pohon Dunia · Tetua", "npc", "", true, {"nid": "elder"})
	interact(-80, 12, "Pandai Besi", "enter", "smith")
	interact(70, 30, "Pasar · Toko Ramuan", "enter", "shop")
	var s_inn := big_house(60, 0, PI * 1.5, moss)
	interact(s_inn.x, s_inn.y, "Penginapan Daun Perak", "enter", "inn", true, {"inn": 0})
	var s_bar := big_house(40, 34, PI, moss)
	interact(s_bar.x, s_bar.y, "Bar Besar · Embun Pagi", "enter", "bar")
	var s_inn2 := big_house(-70, 30, 0.5, moss)
	interact(s_inn2.x, s_inn2.y, "Penginapan Akar Tua", "enter", "inn", true, {"inn": 1})
	var s_bar2 := big_house(-15, 60, 1.2, moss)
	interact(s_bar2.x, s_bar2.y, "Bar Kecil · Kunang", "enter", "bar_small")
	interact(ax, az + 4.0, "Amfiteater", "npc", "", true, {"nid": "ROLE:GUARD"})

# ---------------------------------------------------------------------------
# Pelabuhan Hujung Galuh: kota bertingkat di barat, pantai & laut timur, dermaga kayu dan
# kapal, mercusuar di tanjung, pasar ikan, palem, air terjun kecil di tebing.
# ---------------------------------------------------------------------------

func _build_marisa() -> void:
	var stone := Color(0.78, 0.74, 0.66)
	terrace_edges(stone.darkened(0.08), [Vector2(-65, 0), Vector2(-65, 60), Vector2(-65, -50)])
	fountain(hub.x, hub.y, 4.5, stone)
	for k in 6:
		var a := k * TAU / 6.0
		lamp(hub.x + cos(a) * 15.0, hub.y + sin(a) * 15.0, k % 3 == 0)
	for p in [Vector2(-25, 25), Vector2(5, 60), Vector2(30, 10), Vector2(44, 50), Vector2(46, -20), Vector2(40, 90), Vector2(-30, 70)]:
		palm(p.x, p.y, rng.randf_range(0.9, 1.2))
	for i in 10:
		palm(rng.randf_range(42, 60), rng.randf_range(-90, 120), rng.randf_range(0.8, 1.2))
	for br in bridges:
		if br.size() > 3:
			_ramp(br)
		else:
			pier(br[0])
	boat(112, 48, 0.0, 1.0, Color(0.96, 0.94, 0.86), 2)
	boat(84, 54, PI * 0.5, 1.0, Color(0.9, 0.5, 0.4), 0)
	boat(142, 14, 0.0, 1.6, Color(0.96, 0.94, 0.86), 2)
	boat(72, 84, PI * 0.5, 1.0, Color(0.85, 0.85, 0.8), 0)
	boat(165, -60, 0.8, 1.2, Color(0.85, 0.3, 0.25), 1)
	boat(100, 0, 0.0, 1.0, Color(0.9, 0.9, 0.85), 0)
	lighthouse(132, -100)
	waterfall(-150, -112, 6.0, 20.0, 4.0)
	# pasar ikan & toko
	for i in 6:
		stall(20 + (i % 3) * 7.0, 20 + (i / 3) * 8.0, 0.2, [Color(0.85, 0.3, 0.25), Color(0.95, 0.95, 0.9), Color(0.3, 0.55, 0.8)][i % 3])
	model(B + "building_market_blue.gltf", 10, -20, KS * 1.1, PI * 0.5, 6.0)
	model(B + "building_tavern_blue.gltf", -30, 0, KS * 1.2, PI * 0.5, 6.0)
	model(B + "building_blacksmith_blue.gltf", -32, -59, KS * 1.2, 0.0, 6.0)
	smoke(Vector3(-32, gy(-32, -59) + 9.0, -59))
	# rumah bertingkat di barat (teras atas) & bawah
	houses([Vector3(-90, -60, 0.0), Vector3(-110, -40, 1.4), Vector3(-130, -15, 0.6), Vector3(-130, 30, 0.3),
		Vector3(-100, 80, 0.8), Vector3(-135, 90, 0.0), Vector3(0, -60, 2.8),
		Vector3(20, -90, 0.2), Vector3(-60, -95, 0.5)], Color(1.05, 1.0, 0.95))
	model(B + "building_tower_A_blue.gltf", -150, -40, KS * 1.1, 0.0, 4.0)
	manor("Rumah Walikota", Color(0.96, 0.93, 0.86), Color(0.20, 0.42, 0.62), Color(0.28, 0.38, 0.50))
	fill_streets(24, Color(1.05, 1.0, 0.95))
	# kandang
	model(B + "building_barracks_blue.gltf", -130, 110, KS * 0.8, 0.0, 5.0)
	paddock(-105, 110, 10.0, 7.0)
	# peti & tong di dermaga
	for i in 8:
		box(Vector3(62.0 + i * 1.6, 0.6, 30.6 - (i % 2) * 1.2), Vector3(1.1, 1.1, 1.1), Color(0.55, 0.4, 0.25))
	var hill_trees := []
	for i in 40:
		hill_trees.append(Vector2(rng.randf_range(-165, -140), rng.randf_range(-125, 125)))
		hill_trees.append(Vector2(rng.randf_range(-160, 40), rng.randf_range(118, 130)))
	trees(hill_trees, 6.0, 9.0)
	interact(-30, 12, "Penginapan Camar", "enter", "inn", true, {"inn": 0})
	interact(-30, -42, "Pandai Besi", "enter", "smith")
	interact(28, 40, "Pasar Ikan · Toko", "enter", "shop")
	var m_bar := big_house(-50, 30, PI * 0.5, Color(1.05, 1.0, 0.95))
	interact(m_bar.x, m_bar.y, "Bar Besar · Jangkar Emas", "enter", "bar")
	var m_inn2 := big_house(-95, 25, 1.2, Color(1.05, 1.0, 0.95))
	interact(m_inn2.x, m_inn2.y, "Penginapan Mercusuar", "enter", "inn", true, {"inn": 1})
	var m_bar2 := big_house(-20, 90, 0.4, Color(1.05, 1.0, 0.95))
	interact(m_bar2.x, m_bar2.y, "Bar Kecil · Ombak", "enter", "bar_small")
	interact(70, 28, "Dermaga · Kapal", "npc", "", true, {"nid": "ROLE:TELEPORT"})
	interact(118, -92, "Mercusuar", "rumor")

# ===========================================================================
# Warga & animasi
# ===========================================================================

func _spawn_villagers() -> void:
	var count: int = [6, 10, 16][clampi(int(w.get("quality")), 0, 2)]
	var models := ["Knight", "Barbarian", "Mage", "Rogue", "Rogue_Hooded"]
	var elves := id == "SYLVARIA"
	if elves:
		# penduduk asli Tarik: elf (telinga runcing, pakaian hijau-krem hutan)
		models = ["Rogue", "Mage", "Rogue", "Mage"]
	for i in count:
		var mname: String = models[i % models.size()]
		var d: Dictionary = People.load_person("%s warga %d" % [id, i], mname, ["1H_Sword", "2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield",
			"2H_Staff", "1H_Wand", "Spellbook", "Spellbook_open", "1H_Crossbow", "2H_Crossbow", "Knife", "Knife_Offhand", "Throwable",
			"1H_Axe", "2H_Axe", "1H_Axe_Offhand", "Barbarian_Round_Shield", "Knight_Helmet", "Mage_Hat", "Mug"], rng.randf_range(1.6, 1.85), {"race": "ELF"} if elves else {})
		if d["root"] == null:
			continue
		var root := Node3D.new()
		root.add_child(d["root"])
		w.add_child(root)
		if elves:
			Chars.tint(d["meshes"], [Color(0.75, 1.15, 0.8), Color(0.95, 1.1, 0.7), Color(1.1, 1.05, 0.85), Color(0.7, 1.0, 0.95)][i % 4])
			_elf_ears(d["root"])
		else:
			Chars.tint(d["meshes"], Color(rng.randf_range(0.7, 1.2), rng.randf_range(0.7, 1.2), rng.randf_range(0.7, 1.2)))
		if graph_pts.is_empty():
			root.queue_free()
			continue
		var gi := rng.randi() % graph_pts.size()
		var start: Vector2 = graph_pts[gi]
		root.position = Vector3(start.x, gy(start.x, start.y), start.y)
		var v := {"node": root, "anim": d["anim"], "at": gi, "prev": -1, "to": gi, "speed": rng.randf_range(1.2, 1.7), "wait": rng.randf_range(0.0, 3.0), "side": rng.randf_range(-1.2, 1.2)}
		villagers.append(v)
		Chars.play_any(d["anim"], ["Idle"])

## Telinga elf runcing pada tulang kepala model KayKit.
func _elf_ears(root: Node) -> void:
	if root.has_meta("vroid"):
		return
	var sk: Skeleton3D = null
	for c in root.find_children("*", "Skeleton3D", true, false):
		sk = c
		break
	if sk == null or sk.find_bone("head") < 0:
		return
	var ba := BoneAttachment3D.new()
	ba.bone_name = "head"
	sk.add_child(ba)
	var skin := _mat(Color(1.0, 0.82, 0.68), 0.7)
	for sd in [-1.0, 1.0]:
		var mi := MeshInstance3D.new()
		var cm := CylinderMesh.new()
		cm.top_radius = 0.0
		cm.bottom_radius = 0.13
		cm.height = 0.6
		cm.radial_segments = 6
		cm.rings = 1
		cm.material = skin
		mi.mesh = cm
		mi.scale = Vector3(1.0, 1.0, 0.45)
		mi.position = Vector3(sd * 0.62, 0.62, -0.02)
		mi.rotation = Vector3(0.0, 0.0, -sd * 1.05)
		ba.add_child(mi)

func update(delta: float) -> void:
	var t := Time.get_ticks_msec() / 1000.0
	_update_animals(delta)
	if guards:
		guards.update(delta, player_pos)
	for s in spinners:
		var n: Node3D = s[0]
		if s.size() > 2 and s[2] == "z":
			n.rotation.z += delta * float(s[1])
		else:
			n.rotation.y += delta * float(s[1])
	for b in boats:
		var bn: Node3D = b
		bn.position.y = -1.0 + sin(t * 1.1 + bn.position.x * 0.1) * 0.18
		bn.rotation.z = sin(t * 0.9 + bn.position.z * 0.1) * 0.05
	for f in flyers:
		f["t"] += delta * float(f["speed"])
		var a: float = f["t"]
		var c: Vector3 = f["c"]
		var r: float = f["r"]
		var n2: Node3D = f["node"]
		n2.position = c + Vector3(cos(a) * r, sin(a * 2.0) * 6.0, sin(a) * r)
		var dir := Vector3(-sin(a), 0, cos(a)) * signf(float(f["speed"]))
		n2.rotation.y = atan2(dir.x, dir.z)
		for wg in f["wings"]:
			var wn: Node3D = wg
			wn.rotation.z = sin(t * 3.0) * 0.6 * (1.0 if wn.position.x > 0 else -1.0)
	for v in villagers:
		var n3: Node3D = v["node"]
		if v["wait"] > 0.0:
			v["wait"] -= delta
			Chars.play_any(v["anim"], ["Idle"], 0.3)
			continue
		var tp: Vector2 = graph_pts[int(v["to"])]
		var target := Vector3(tp.x, 0, tp.y)
		var to := target - n3.position
		to.y = 0.0
		if to.length() < 0.5:
			# sampai di titik: pilih tetangga berikutnya (jangan balik kecuali buntu)
			var here := int(v["to"])
			var nbs: Array = graph_adj[here]
			var choices := []
			for nb in nbs:
				if int(nb) != int(v["prev"]):
					choices.append(nb)
			if choices.is_empty():
				choices = nbs.duplicate()
			v["prev"] = here
			if choices.is_empty():
				v["wait"] = 2.0
			else:
				v["to"] = int(choices[rng.randi() % choices.size()])
			if rng.randf() < 0.06:
				v["wait"] = rng.randf_range(2.0, 5.0)
			continue
		var dir := to.normalized()
		var step := dir * float(v["speed"]) * delta
		var np := Vector2(n3.position.x + step.x, n3.position.z + step.z)
		# berhenti bila pemain atau warga lain menghalangi di depan
		var blocked := Vector2(player_pos.x, player_pos.z).distance_to(np) < 1.1
		for bd in w.get("bodies"):
			if bd[2] != n3 and (bd[0] as Vector2).distance_to(np) < 0.4 + float(bd[1]) and ((bd[0] as Vector2) - Vector2(n3.position.x, n3.position.z)).dot(Vector2(dir.x, dir.z)) > 0.0:
				blocked = true
				break
		if not blocked:
			for o in villagers:
				if is_same(o, v):
					continue
				var on: Node3D = o["node"]
				var op := Vector2(on.position.x, on.position.z)
				if op.distance_to(np) < 0.9 and (op - Vector2(n3.position.x, n3.position.z)).dot(Vector2(dir.x, dir.z)) > 0.0:
					blocked = true
					break
		if blocked or w.call("blocked_by_solid", np, 0.35) or not w.call("walkable", np.x, np.y):
			v["wait"] = 0.4
			v["stuck"] = int(v.get("stuck", 0)) + 1
			if int(v["stuck"]) > 3 and int(v["prev"]) >= 0:
				# berbalik arah agar dua warga yang berpapasan tidak macet
				var back := int(v["prev"])
				v["prev"] = v["to"]
				v["to"] = back
				v["stuck"] = 0
			n3.rotation.y = lerp_angle(n3.rotation.y, atan2(dir.x, dir.z), clampf(delta * 6.0, 0.0, 1.0))
			continue
		v["stuck"] = 0
		n3.position.x = np.x
		n3.position.z = np.y
		n3.position.y = gy(np.x, np.y)
		n3.rotation.y = lerp_angle(n3.rotation.y, atan2(dir.x, dir.z), clampf(delta * 6.0, 0.0, 1.0))
		Chars.play_any(v["anim"], ["Walking_A", "Walking_B"], 0.25)
