extends "res://scripts/town2.gd"
## Desa Floor 2-5. Satu pembuat desa untuk semuanya: jalan tanah bersilang, balai (pendopo), pasar kecil, penginapan,
## prasasti, dan ciri khas tiap desa dari VILLAGES (sawah berteras, sungai, laut, candi, ladang, kandang kuda).
## Nama desa diambil dari tempat kuno Nusantara. Arah f = sisi gerbang (+1 selatan, -1 utara); P(x, u) memakai u ke arah gerbang.

## gate = area lapangan tetangga; f = sisi gerbang; look = palet; homes = jenis rumah (0 joglo, 1 limasan, 2 uma lengge);
## back = ciri di belakang desa; left/right = ciri di samping; center = benda di alun-alun.
const VILLAGES := {
	"POHPITU": {"gate": "MESA", "f": -1, "look": "dry", "homes": [1, 1, 0], "back": "candi", "left": "corn", "right": "corn", "center": "beringin",
		"lore": "Poh Pitu pernah menjadi letak keraton Medang. Prasasti Mantyasih (907 M) dari Raja Balitung menyebut raja-raja terdahulu \"di Medang, di Poh Pitu\"."},
	"WATUGALUH": {"gate": "CANYON", "f": -1, "look": "dry", "homes": [1, 0, 2], "back": "sawah", "left": "corn", "right": "river", "center": "batu",
		"lore": "Watugaluh berarti batu permata. Di sinilah Mpu Sindok mendirikan ibu kota Medang di tepi Brantas setelah pindah dari Jawa Tengah ke Jawa Timur pada abad ke-10."},
	"TAMWLANG": {"gate": "MARSH", "f": 1, "look": "wet", "homes": [1, 0], "back": "sawah", "left": "bamboo", "right": "sawah", "center": "beringin",
		"lore": "Tamwlang disebut dalam Prasasti Turyan (929 M) sebagai keraton pertama Mpu Sindok di Jawa Timur, sebelum pindah ke Watugaluh."},
	"CANGGU": {"gate": "FALLS", "f": -1, "look": "lush", "homes": [0, 1], "back": "sawah", "left": "market", "right": "river", "center": "umbul",
		"lore": "Canggu adalah pelabuhan sungai Majapahit di Brantas. Pedagang dari jauh turun dari perahu di sini lalu berjalan kaki ke Wilwatikta."},
	"SIMPING": {"gate": "MOOR", "f": -1, "look": "lush", "homes": [0, 1], "back": "candi", "left": "bamboo", "right": "sawah", "center": "beringin",
		"lore": "Candi Simping adalah tempat pendharmaan Raden Wijaya, pendiri Majapahit. Ia dipuja di sini dalam wujud Harihara, gabungan Wisnu dan Siwa."},
	"KUDADU": {"gate": "FROST", "f": 1, "look": "cold", "homes": [1, 1, 2], "back": "sawah", "left": "bamboo", "right": "corn", "center": "obor", "fence": true,
		"lore": "Kepala desa Kudadu menyembunyikan Raden Wijaya yang dikejar pasukan Kediri. Setelah menjadi raja, ia membalas budi: Prasasti Kudadu (1294 M) menjadikan desa ini tanah bebas pajak."},
	"MINANGA": {"gate": "LAGOON", "f": -1, "look": "coast", "homes": [2, 1], "back": "sea", "left": "boats", "right": "palms", "center": "umbul",
		"lore": "Prasasti Kedukan Bukit (683 M) mencatat Dapunta Hyang berangkat dari Minanga membawa dua puluh ribu tentara. Perjalanan itu berakhir dengan berdirinya Sriwijaya."},
	"KOTAKAPUR": {"gate": "WRECK", "f": -1, "look": "coast", "homes": [1, 2], "back": "sea", "left": "palms", "right": "boats", "center": "prasasti",
		"lore": "Prasasti Kota Kapur (686 M) ditemukan di Pulau Bangka. Isinya kutukan Sriwijaya bagi siapa pun yang memberontak, dan berita keberangkatan pasukan ke Bhumi Jawa."},
	"MUARAJAMBI": {"gate": "PEARL", "f": 1, "look": "lush", "homes": [1, 2], "back": "bata", "left": "palms", "right": "river", "center": "beringin",
		"lore": "Muara Jambi di tepi Batanghari adalah salah satu kompleks candi bata terluas di Asia Tenggara. Dahulu ini pusat pendidikan Buddha tempat para biksu belajar."},
	"PEKAT": {"gate": "SULFUR", "f": -1, "look": "ash", "homes": [2, 1], "back": "buried", "left": "coffee", "right": "coffee", "center": "obor",
		"lore": "Pekat adalah kerajaan kecil di lereng barat Tambora. Letusan April 1815 melenyapkannya bersama kerajaan Tambora dalam semalam."},
	"SANGGAR": {"gate": "LAVA", "f": -1, "look": "ash", "homes": [2, 2, 0], "back": "candi", "left": "coffee", "right": "lava", "center": "umbul",
		"lore": "Raja Sanggar selamat dari letusan Tambora. Kesaksiannya tentang tiga tiang api yang bersatu di puncak gunung menjadi catatan mata yang paling dikenal."},
	"DOMPU": {"gate": "TEMPLES", "f": 1, "look": "ash", "homes": [2, 0], "back": "corn", "left": "horses", "right": "corn", "center": "beringin",
		"lore": "Dompu disebut dalam Sumpah Palapa Gajah Mada. Tanah ini terkenal dengan kudanya, dan menampung banyak pengungsi setelah Tambora meletus."},
}

const LOOKS := {
	"dry": {"pal": {"top": Color(0.28, 0.52, 0.88), "hor": Color(1.0, 0.86, 0.66), "sun": Color(1.0, 0.90, 0.72), "fog": Color(0.94, 0.82, 0.64), "fogd": 0.0035,
			"ga": Color(0.62, 0.56, 0.28), "gb": Color(0.76, 0.66, 0.36), "dirt": Color(0.74, 0.58, 0.42), "rock": Color(0.76, 0.46, 0.32), "sand": Color(0.86, 0.70, 0.50),
			"ta": Color(0.46, 0.50, 0.20), "tb": Color(0.70, 0.62, 0.28)}, "path": Color(0.80, 0.64, 0.46), "trees": ["acacia", "acacia", "palm", "willow"]},
	"wet": {"pal": {"top": Color(0.34, 0.52, 0.66), "hor": Color(0.78, 0.84, 0.78), "sun": Color(1.0, 0.94, 0.82), "fog": Color(0.70, 0.78, 0.72), "fogd": 0.004,
			"ga": Color(0.28, 0.48, 0.20), "gb": Color(0.42, 0.58, 0.26), "dirt": Color(0.50, 0.40, 0.30), "rock": Color(0.48, 0.47, 0.42), "sand": Color(0.60, 0.52, 0.40)},
			"path": Color(0.60, 0.50, 0.40), "trees": ["willow", "oak", "palm", "dark"]},
	"lush": {"pal": {"top": Color(0.24, 0.52, 0.92), "hor": Color(0.86, 0.90, 0.88), "sun": Color(1.0, 0.95, 0.82), "fog": Color(0.80, 0.88, 0.88), "fogd": 0.003,
			"ga": Color(0.30, 0.56, 0.20), "gb": Color(0.46, 0.66, 0.26), "dirt": Color(0.60, 0.46, 0.32), "rock": Color(0.56, 0.54, 0.50), "sand": Color(0.76, 0.66, 0.48)},
			"path": Color(0.70, 0.58, 0.45), "trees": ["oak", "palm", "willow", "cherry"]},
	"cold": {"pal": {"top": Color(0.34, 0.54, 0.84), "hor": Color(0.88, 0.92, 0.96), "sun": Color(1.0, 0.95, 0.88), "fog": Color(0.82, 0.88, 0.94), "fogd": 0.003,
			"ga": Color(0.36, 0.52, 0.32), "gb": Color(0.54, 0.64, 0.44), "dirt": Color(0.52, 0.44, 0.36), "rock": Color(0.58, 0.60, 0.64), "sand": Color(0.70, 0.68, 0.62)},
			"path": Color(0.66, 0.60, 0.54), "trees": ["pine", "pine", "birch", "oak"]},
	"coast": {"pal": {"top": Color(0.18, 0.50, 0.92), "hor": Color(0.80, 0.93, 0.96), "sun": Color(1.0, 0.94, 0.82), "fog": Color(0.78, 0.90, 0.95), "fogd": 0.0025,
			"ga": Color(0.36, 0.58, 0.26), "gb": Color(0.54, 0.68, 0.34), "dirt": Color(0.80, 0.70, 0.54), "rock": Color(0.66, 0.62, 0.56), "sand": Color(0.95, 0.87, 0.68)},
			"path": Color(0.88, 0.78, 0.60), "trees": ["palm", "palm", "palm", "oak"]},
	"ash": {"pal": {"top": Color(0.36, 0.42, 0.56), "hor": Color(0.98, 0.74, 0.52), "sun": Color(1.0, 0.84, 0.60), "fog": Color(0.78, 0.64, 0.54), "fogd": 0.0035,
			"ga": Color(0.38, 0.40, 0.28), "gb": Color(0.54, 0.52, 0.36), "dirt": Color(0.46, 0.40, 0.36), "rock": Color(0.36, 0.33, 0.33), "sand": Color(0.58, 0.53, 0.48),
			"ta": Color(0.34, 0.40, 0.18), "tb": Color(0.54, 0.54, 0.26)}, "path": Color(0.56, 0.50, 0.46), "trees": ["willow", "acacia", "dead", "palm"]},
}

const WATER := -1.3
const RIVER := Rect2(88, -125, 11, 250)
const LAND := Rect2(-120, -70, 240, 150)     # daratan desa pantai (u, bukan z)

var v: Dictionary
var f := 1.0
var flats: Array = []        # [Rect2] lahan yang diratakan

static func has(city: String) -> bool:
	return VILLAGES.has(city)

func P(x: float, u: float) -> Vector2:
	return Vector2(x, u * f)

## Persegi dalam koordinat u (belakang ke gerbang) menjadi Rect2 dunia.
func R(x: float, u: float, wd: float, dp: float) -> Rect2:
	return Rect2(x, u * f if f > 0.0 else -(u + dp), wd, dp)

func _data() -> Dictionary:
	v = VILLAGES[id]
	f = float(v["f"])
	return {"W": 310.0, "H": 250.0, "hub": Vector2.ZERO}

func _look() -> Dictionary:
	return LOOKS[v["look"]]

func palette() -> Dictionary:
	return _look()["pal"]

func cobble() -> Color:
	return _look()["path"]

func _banner_color() -> Color:
	return Color(0.72, 0.16, 0.12)

func _roof_color() -> Color:
	return Nusa.TERRA

func _base_color() -> Color:
	return Nusa.ANDESITE

func _city_tree_kind() -> String:
	var k: Array = _look()["trees"]
	return k[rng.randi() % k.size()]

func lamp(x: float, z: float, light := false) -> void:
	Nusa.obor(self, x, z, light)

func banner(x: float, z: float, c: Color, hgt := 6.0) -> void:
	Nusa.umbul(self, x, z, c, hgt + 1.0)

func big_house(x: float, z: float, rot: float, _tint := Color(1, 1, 1), variant := -1) -> Vector2:
	var k: Array = v["homes"]
	return Nusa.house(self, x, z, rot, int(k[rng.randi() % k.size()]), variant < 4 and variant >= 0 or rng.randf() < 0.25, rng)

func _sea() -> bool:
	return str(v["back"]) == "sea"

func _river() -> bool:
	return str(v["right"]) in ["river", "lava"]

# ---------------------------------------------------------------------------
# Tata letak
# ---------------------------------------------------------------------------

func _layout_custom() -> void:
	gate_pos[v["gate"]] = P(0, H * 0.5 - 16.0)
	sea_all = _sea()
	lava = str(v["right"]) == "lava"
	rim = [32.0, 13.0, 1.5]
	bare = str(v["look"]) in ["dry", "ash"]
	var jx := rng.randf_range(-6, 6)
	var ju := rng.randf_range(-5, 5)
	if _sea():
		waters.append([Rect2(-W * 0.5, -H * 0.5, W, H), WATER])
	elif _river():
		canals = [RIVER]
		waters.append([RIVER.grow(1.5), LAHAR if lava else WATER])
	plazas = [[hub, 17.0]]
	_street(gate_pos[v["gate"]], P(0, 6), 6.5)
	_street(P(0, 0), P(jx * 0.6, -58), 5.5)
	_street(Vector2(-112, 0), Vector2(122 if _river() else 112, 0), 6.0)
	_street(P(-74, 50 + ju), P(74, 50 - ju), 4.6)
	_street(P(-74, -42 - ju), P(74, -42 + ju), 4.6)
	_street(P(-62 + jx, -46), P(-62 - jx, 56), 4.4)
	_street(P(62 + jx, -46), P(62 - jx, 56), 4.4)
	if _river():
		bridges.append([Rect2(RIVER.position.x - 4.0, -3.7, RIVER.size.x + 8.0, 7.4), 0.05, 1.7, "x"])
	if _sea():
		for x in [-34.0, 34.0]:
			var pr := R(x - 2.2, -112, 4.4, 50)
			bridges.append([pr, 0.6])
			_street(P(x, -44), P(x, -62), 4.0)
	walk_points = [hub, P(0, 50)]
	reserved = [P(-28, -21), P(28, -21), P(-28, 25), P(28, 25), P(-24, 70), Vector2(-92, P(0, -22).y)]
	inner_rect = R(-80, -56, 160, 142)
	flats = [R(-132, -112, 264, 52), R(-132, -50, 50, 100), R(82, -50, 50, 100), Rect2(-20, -20, 40, 40)]

func _shape(p: Vector2, h: float) -> float:
	if _sea():
		var q := Vector2(p.x, p.y * f)
		var land := 1.0 - smoothstep(0.0, 11.0, _rect_dist(q, LAND) + _noise.get_noise_2d(p.x * 2.5, p.y * 2.5) * 3.0)
		land = maxf(land, 1.0 - smoothstep(0.0, 3.0, _rect_dist(q, Rect2(-9, 60, 18, 50))))
		land = maxf(land, 1.0 - smoothstep(12.0, 17.0, p.distance_to(gate_pos[v["gate"]])))
		return lerpf(-5.0, h * 0.35 + 0.1, land)
	# perbukitan landai di luar inti desa; lahan garapan dan tepi sungai tetap rata
	var roll := smoothstep(46.0, 100.0, p.length()) * (_noise.get_noise_2d(p.x * 1.1 + 40.0, p.y * 1.1) + 0.45) * 5.0
	for r in flats:
		roll *= smoothstep(0.0, 14.0, _rect_dist(p, r))
	if _river():
		roll *= smoothstep(0.0, 12.0, _rect_dist(p, RIVER))
	return h + maxf(roll, 0.0)

func sand(x: float, z: float) -> float:
	if not _sea():
		return 0.0
	var q := Vector2(x, z * f)
	return smoothstep(-13.0, -3.0, _rect_dist(q, LAND.grow(-14.0)) - 14.0)

# ---------------------------------------------------------------------------
# Bangunan & ladang
# ---------------------------------------------------------------------------

func _build_custom() -> void:
	var red := Color(0.70, 0.14, 0.11)
	var stone := Nusa.ANDESITE.lightened(0.10)
	_gate()
	if bool(v.get("fence", false)):
		var r := R(-128, -110, 256, 200)
		_palisade(Vector2(r.position.x, P(0, 90).y), P(-8, 90))
		_palisade(P(8, 90), Vector2(r.end.x, P(0, 90).y))
	_center(red, stone)
	# --- Balai desa dan bangunan layanan menghadap alun-alun
	var pz := P(0, -22).y
	Nusa.pendopo(self, -93, pz, PI * 0.5, 16.0, 12.0)
	_fields.append(Rect2(-101, pz - 10.0, 16, 20))
	footpaths.append([Vector2(-93, 2.0 * signf(pz)), Vector2(-93, pz - 6.5 * signf(pz)), 1.3])
	for e in [[-28.0, -21.0, "Balai Desa", "hall", {}], [28.0, -21.0, "Penginapan Desa", "inn", {"inn": 0}], [-28.0, 25.0, "Warung Kelontong", "shop", {}], [28.0, 25.0, "Bengkel Pandai Besi", "smith", {}]]:
		var p := P(e[0], e[1])
		var d := big_house(p.x, p.y, atan2(-p.x, -p.y), Color(1, 1, 1), 0)
		interact(d.x, d.y, str(e[2]), "enter", str(e[3]), true, e[4])
		var n := (hub - p).normalized()
		footpaths.append([d, hub + (p - hub).normalized() * 16.0, 1.2])
		if str(e[3]) == "smith":
			smoke(Vector3(p.x - n.x * 2.0, gy(p.x, p.y) + 8.0, p.y - n.y * 2.0))
	var bp := P(-24, 70)
	var bd := big_house(bp.x, bp.y, PI * 0.5, Color(1, 1, 1), 5)
	interact(bd.x, bd.y, "Warung Kopi", "enter", "bar_small")
	var kp := P(10, -7)
	interact(kp.x, kp.y, "Kristal Teleport", "npc", "", true, {"nid": "ROLE:TELEPORT"})
	_teleport_crystal(kp)
	for i in 5:
		var q := P(9.0 + i * 0.0, 26.0 + i * 5.6) if i % 2 == 0 else P(-9.0, 26.0 + i * 5.6)
		stall(q.x, q.y, PI * 0.5, [red, Color(0.92, 0.72, 0.26), Color(0.30, 0.48, 0.34), Color(0.90, 0.86, 0.76), Color(0.26, 0.40, 0.56)][i])
	# --- ciri khas
	_side(str(v["left"]), -1.0)
	_side(str(v["right"]), 1.0)
	_back(str(v["back"]), stone)
	fill_streets(28, Color(1, 1, 1))
	_yards(int([14, 26, 34][clampi(int(w.get("quality")), 0, 2)]))
	for i in 5:
		var a := i * TAU / 5.0 + 0.3
		var q := hub + Vector2(cos(a), sin(a)) * 16.0
		lamp(q.x, q.y, i % 2 == 0)
	# --- pepohonan: rapat di luar desa, jarang di dalam
	var tp := []
	for i in 130:
		var q := Vector2(rng.randf_range(-138, 138), rng.randf_range(-112, 112))
		if _sea() and _rect_dist(Vector2(q.x, q.y * f), LAND.grow(-3.0)) > 0.0:
			continue
		if q.length() < 30.0 or absf(q.x) < 80.0 and absf(q.y) < 60.0 and i % 3 != 0 or _in_field(q, 3.0):
			continue
		tp.append(q)
	trees(tp, 5.0, 8.0)
	if str(v["look"]) == "ash":
		Biomes.volcano(w, Vector2(-40 if v["gate"] != "LAVA" else 60, -H * 0.5 - 430.0), 290.0, 300.0, Color(0.80, 0.66, 0.54), 0.42)

## Isi halaman: sumur, kebun sayur berpagar, tumpukan kayu, gentong, dan jemuran kain.
func _yards(count: int) -> void:
	var placed: Array = []
	for t in count * 14:
		if placed.size() >= count:
			return
		var p := Vector2(rng.randf_range(-78, 78), P(0, rng.randf_range(-54, 80)).y)
		if p.length() < 21.0 or paved(p.x, p.y) > 0.02 or _near_path(p, 2.6) or w.call("blocked_by_solid", p, 3.4) or w.call("in_water", p.x, p.y):
			continue
		var near := false
		for q in placed:
			if p.distance_to(q) < 9.0:
				near = true
		if near:
			continue
		placed.append(p)
		_yard(p, placed.size() % 5)

func _yard(p: Vector2, kind: int) -> void:
	var y := gy(p.x, p.y)
	var wood := Color(0.44, 0.31, 0.20)
	match kind:
		0:
			# kebun sayur
			_bamboo_fence(p + Vector2(-2.6, -2.0), p + Vector2(2.6, -2.0))
			_bamboo_fence(p + Vector2(-2.6, 2.0), p + Vector2(2.6, 2.0))
			skin = "plain"
			for i in 3:
				var z := p.y - 1.2 + i * 1.2
				box(Vector3(p.x, y - 0.25, z), Vector3(4.6, 0.45, 0.75), Color(0.36, 0.26, 0.18))
				for k in 7:
					sph(Vector3(p.x - 2.0 + k * 0.67, y + 0.32, z), Vector3.ONE * rng.randf_range(0.20, 0.30), [Color(0.36, 0.66, 0.26), Color(0.62, 0.76, 0.34), Color(0.70, 0.24, 0.20)][i])
			skin = ""
		1:
			# sumur beratap
			skin = "ashlar"
			cyl(Vector3(p.x, y - 0.3, p.y), 1.15, 1.2, Nusa.ANDESITE.lightened(0.14))
			skin = "plain"
			cyl(Vector3(p.x, y + 0.86, p.y), 0.92, 0.06, Color(0.10, 0.20, 0.26))
			for s in [-1.0, 1.0]:
				cyl(Vector3(p.x + s * 1.25, y - 0.2, p.y), 0.10, 2.9, wood)
			_beam(Vector3(p.x - 1.25, y + 2.2, p.y), Vector3(p.x + 1.25, y + 2.2, p.y), 0.07, wood)
			cyl(Vector3(p.x, y + 1.0, p.y), 0.02, 1.2, Color(0.80, 0.70, 0.50))
			cyl(Vector3(p.x, y + 0.95, p.y), 0.18, 0.32, wood.lightened(0.15))
			skin = ""
			Nusa.frust(self, Vector3(p.x, y + 2.6, p.y), Basis(), Vector3(3.4, 1.1, 2.6), 0.55, 0.08, Nusa.THATCH, "shingle")
		2:
			# tumpukan kayu bakar dan gentong air
			skin = "plain"
			for r in 3:
				for k in 5 - r:
					_beam(Vector3(p.x - 1.0 + k * 0.42 + r * 0.21, y + 0.18 + r * 0.36, p.y - 0.8), Vector3(p.x - 1.0 + k * 0.42 + r * 0.21, y + 0.18 + r * 0.36, p.y + 0.8), 0.20, wood.lightened(0.08 * ((k + r) % 3)))
			for k in 3:
				var q := Vector3(p.x + 1.9 + 0.35 * (k % 2), y + 0.45, p.y - 0.8 + k * 0.85)
				sph(q, Vector3(0.45, 0.55, 0.45), Color(0.62, 0.34, 0.22))
				cyl(q + Vector3(0, 0.42, 0), 0.26, 0.16, Color(0.52, 0.28, 0.18))
			skin = ""
			solid(p.x + 0.4, p.y, 1.7)
		3:
			# jemuran kain batik
			skin = "plain"
			for s in [-1.0, 1.0]:
				cyl(Vector3(p.x + s * 2.6, y - 0.3, p.y), 0.07, 2.6, Color(0.70, 0.60, 0.34))
			_beam(Vector3(p.x - 2.6, y + 2.1, p.y), Vector3(p.x + 2.6, y + 2.1, p.y), 0.03, Color(0.80, 0.70, 0.50))
			for k in 4:
				box(Vector3(p.x - 1.9 + k * 1.27, y + 0.75, p.y), Vector3(1.05, 1.35, 0.04), [Color(0.44, 0.26, 0.16), Color(0.86, 0.74, 0.52), Color(0.18, 0.24, 0.42), Color(0.66, 0.18, 0.14)][(k + int(absf(p.x))) % 4])
				box(Vector3(p.x - 1.9 + k * 1.27, y + 0.95, p.y), Vector3(1.06, 0.14, 0.05), Color(0.92, 0.80, 0.50))
			skin = ""
		_:
			# pisang di pojok halaman
			skin = "plain"
			for k in 3:
				var a := k * 2.1
				var b := Vector3(p.x + cos(a) * 0.9, y - 0.1, p.y + sin(a) * 0.9)
				var h := 2.2 + 0.5 * k
				cyl(b, 0.16, h, Color(0.62, 0.66, 0.36))
				for m in 7:
					var aa := m * TAU / 7.0 + k
					_prim_batch("cone", _unit_cone, Color(0.40, 0.66, 0.24).lightened(0.06 * (m % 3)), Transform3D(Basis(Vector3(sin(aa), 0, -cos(aa)), -1.15) * Basis().scaled(Vector3(0.42, 2.3, 0.10)), b + Vector3(cos(aa) * 0.95, h + 0.25, sin(aa) * 0.95)))
			skin = ""
			solid(p.x, p.y, 1.2)

var _fields: Array = []

func _in_field(p: Vector2, m: float) -> bool:
	for r in _fields:
		if (r as Rect2).grow(m).has_point(p):
			return true
	return false

## Gapura desa: dua pilar batu dengan umbul-umbul dan pagar bambu pendek.
func _gate() -> void:
	var g := P(0, 91)
	Nusa.bentar(self, g.x, g.y, 0.0, 0.72, Nusa.BRICK, 8.5)
	for s in [-1.0, 1.0]:
		banner(s * 10.5, P(0, 86).y, Color(0.72, 0.16, 0.12), 6.0)
		banner(s * 13.5, P(0, 97).y, Color(0.92, 0.72, 0.26), 5.0)
		if not bool(v.get("fence", false)):
			_bamboo_fence(Vector2(s * 9.5, g.y), Vector2(s * (9.0 if _sea() else 44.0), g.y))

func _bamboo_fence(a: Vector2, b: Vector2) -> void:
	var ln := a.distance_to(b)
	if ln < 1.0:
		return
	var n := int(ln / 1.7)
	var c := Color(0.72, 0.62, 0.36)
	skin = "plain"
	for i in n + 1:
		var p := a.lerp(b, float(i) / n)
		cyl(Vector3(p.x, gy(p.x, p.y) - 0.3, p.y), 0.07, 1.6, c.darkened(0.1 * (i % 2)))
		if i < n:
			var q := a.lerp(b, float(i + 1) / n)
			for h in [0.55, 1.05]:
				_beam(Vector3(p.x, gy(p.x, p.y) + h, p.y), Vector3(q.x, gy(q.x, q.y) + h, q.y), 0.05, c)
	skin = ""

## Batang lurus di antara dua titik (bambu, tali jemuran, batang padi kering).
func _beam(a: Vector3, b: Vector3, r: float, c: Color) -> void:
	var d := b - a
	var up := d.normalized()
	var x := up.cross(Vector3(0.3, 0.1, 1.0)).normalized()
	var bs := Basis(x, up, x.cross(up))
	_prim_batch("cyl", _unit_cyl, c, Transform3D(bs * Basis().scaled(Vector3(r, d.length(), r)), (a + b) * 0.5))

func _teleport_crystal(p: Vector2) -> void:
	var y := gy(p.x, p.y)
	skin = "ashlar"
	cyl(Vector3(p.x, y - 0.3, p.y), 1.5, 0.6, Nusa.ANDESITE.lightened(0.15))
	cyl(Vector3(p.x, y + 0.3, p.y), 1.0, 0.35, Nusa.ANDESITE.lightened(0.25))
	skin = ""

func _center(red: Color, stone: Color) -> void:
	var y := gy(0, 0)
	match str(v["center"]):
		"beringin":
			Nusa.beringin(self, 0, 0, 3.6)
		"batu":
			# watu galuh: batu besar berurat permata
			for i in 7:
				var a := i * TAU / 7.0
				var rr := 0.0 if i == 0 else 2.3
				var s := 2.6 if i == 0 else 1.0 + 0.35 * (i % 3)
				sph(Vector3(cos(a) * rr, y + s * 0.5, sin(a) * rr), Vector3(s, s * (1.5 if i == 0 else 0.9), s * 0.85), Color(0.46, 0.44, 0.48).lightened(0.04 * (i % 3)))
			skin = "plain"
			for i in 9:
				var a := i * 2.4
				var hh := 0.7 + 0.42 * (i % 4)
				var p := Vector3(cos(a) * (1.3 + 0.5 * (i % 3)), y + 1.4 + 0.45 * (i % 5), sin(a) * (1.2 + 0.5 * (i % 3)))
				_prim_batch("cone", _unit_cone, Color(0.35, 0.95, 0.85), Transform3D(Basis(Vector3(sin(a), 0, -cos(a)), -0.8) * Basis().scaled(Vector3(0.32, hh * 1.7, 0.32)), p), 1.4)
			skin = ""
			solid(0, 0, 3.6)
		"prasasti":
			skin = "ashlar"
			for i in 3:
				cyl(Vector3(0, y - 0.3 + i * 0.4, 0), 4.0 - i * 0.9, 0.7, Color(0.88, 0.85, 0.78).darkened(0.05 * i))
			cyl(Vector3(0, y + 1.0, 0), 0.85, 5.6, Nusa.ANDESITE.darkened(0.1))
			cone(Vector3(0, y + 6.6, 0), 0.85, 1.4, Nusa.ANDESITE)
			skin = "plain"
			for i in 9:
				box(Vector3(0, y + 2.0 + i * 0.44, 0), Vector3(1.24, 0.07, 1.24), Color(0.92, 0.76, 0.36), 0.0, 0.5)
			skin = ""
			solid(0, 0, 4.0)
		"obor":
			skin = "ashlar"
			for i in 3:
				cyl(Vector3(0, y - 0.3 + i * 0.35, 0), 3.4 - i * 0.7, 0.6, stone.darkened(0.05 * i))
			cyl(Vector3(0, y + 0.9, 0), 1.3, 0.9, stone.lightened(0.1))
			skin = ""
			_fire(Vector3(0, y + 1.9, 0), 1.5)
			solid(0, 0, 3.4)
		_:
			skin = "ashlar"
			for i in 2:
				cyl(Vector3(0, y - 0.3 + i * 0.4, 0), 3.6 - i * 1.0, 0.7, stone.lightened(0.06 * i))
			skin = ""
			Nusa.ratna(self, Vector3(0, y + 0.9, 0), 1.5, stone.lightened(0.15))
			solid(0, 0, 3.6)
			for i in 8:
				var a := i * TAU / 8.0 + 0.2
				banner(cos(a) * 6.0, sin(a) * 6.0, red if i % 2 == 0 else Color(0.92, 0.72, 0.26), 6.5)
	# batu bertulis di tepi alun-alun
	var q := P(-11, -8)
	var yq := gy(q.x, q.y)
	skin = "ashlar"
	box(Vector3(q.x, yq - 0.2, q.y), Vector3(2.0, 0.5, 1.2), stone, atan2(-q.x, -q.y))
	box(Vector3(q.x, yq + 0.3, q.y), Vector3(1.4, 2.1, 0.45), stone.darkened(0.12), atan2(-q.x, -q.y))
	skin = "plain"
	for i in 5:
		var o := Basis(Vector3.UP, atan2(-q.x, -q.y)) * Vector3(0, 0, 0.24)
		box(Vector3(q.x, yq + 0.7 + i * 0.3, q.y) + o, Vector3(1.0 - 0.1 * (i % 2), 0.07, 0.04), Color(0.90, 0.78, 0.44), atan2(-q.x, -q.y), 0.4)
	skin = ""
	var fr := q + (hub - q).normalized() * 1.8
	interact(fr.x, fr.y, "Prasasti", "lore", "", false, {"text": str(v["lore"])})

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

## Ladang jagung atau kebun kopi: guludan tanah dengan tanaman berjajar.
func _crops(r: Rect2, kind: String) -> void:
	_fields.append(r)
	var rows := int(r.size.x / 2.6)
	for i in rows:
		var x := r.position.x + (i + 0.5) * r.size.x / rows
		var n := int(r.size.y / 6.0)
		for j in n:
			var z := r.position.y + (j + 0.5) * r.size.y / n
			skin = "plain"
			box(Vector3(x, gy(x, z) - 0.35, z), Vector3(1.3, 0.55, r.size.y / n + 0.05), Color(0.42, 0.30, 0.20) if kind != "coffee" else Color(0.30, 0.25, 0.22))
			skin = ""
		var m := int(r.size.y / (1.7 if kind == "corn" else 2.6))
		for j in m:
			var z := r.position.y + (j + 0.5) * r.size.y / m
			var y := gy(x, z) + 0.15
			skin = "plain"
			if kind == "corn":
				var hh := rng.randf_range(1.6, 2.2)
				cyl(Vector3(x, y, z), 0.05, hh, Color(0.46, 0.60, 0.22))
				cone(Vector3(x, y + hh - 0.1, z), 0.12, 0.5, Color(0.88, 0.76, 0.40))
				for k in 4:
					var a := k * 1.6 + j
					_prim_batch("cone", _unit_cone, Color(0.40, 0.62, 0.20).lightened(0.05 * (k % 2)), Transform3D(Basis(Vector3(sin(a), 0, -cos(a)), -0.85) * Basis().scaled(Vector3(0.13, 1.1, 0.05)), Vector3(x + cos(a) * 0.35, y + 0.5 + k * 0.32, z + sin(a) * 0.35)))
			else:
				cyl(Vector3(x, y, z), 0.07, 0.9, Color(0.34, 0.24, 0.16))
				for k in 3:
					sph(Vector3(x + (k - 1) * 0.22, y + 0.85 + 0.28 * (k % 2), z + 0.12 * (k - 1)), Vector3(0.62, 0.55, 0.62), Color(0.16, 0.36, 0.14).lightened(0.05 * k))
				for k in 4:
					sph(Vector3(x + cos(k * 1.7) * 0.6, y + 0.8 + 0.12 * k, z + sin(k * 1.7) * 0.6), Vector3.ONE * 0.09, Color(0.80, 0.14, 0.10))
			skin = ""

func _bamboo_grove(c: Vector2) -> void:
	skin = "plain"
	for i in 13:
		var a := i * 2.4
		var r := 0.35 * sqrt(float(i)) * 1.3
		var b0 := Vector3(c.x + cos(a) * r, gy(c.x, c.y) - 0.3, c.y + sin(a) * r)
		var lean := Vector3(cos(a), 0, sin(a)) * rng.randf_range(0.8, 2.2)
		var h := rng.randf_range(7.5, 11.0)
		var mid := b0 + Vector3(0, h * 0.6, 0) + lean * 0.35
		var tip := b0 + Vector3(0, h, 0) + lean
		var g := Color(0.42, 0.58, 0.22).lerp(Color(0.72, 0.66, 0.30), rng.randf())
		_beam(b0, mid, 0.10, g)
		_beam(mid, tip, 0.07, g.lightened(0.06))
		for k in 6:
			var q := mid.lerp(tip, 0.1 + k * 0.18)
			var aa := a + k * 2.1
			_prim_batch("cone", _unit_cone, Color(0.40, 0.62, 0.22).lightened(0.05 * (k % 3)), Transform3D(Basis(Vector3(sin(aa), 0, -cos(aa)), -1.9) * Basis().scaled(Vector3(0.42, 1.9, 0.16)), q + Vector3(cos(aa), -0.25, sin(aa)) * 0.75))
	skin = ""
	solid(c.x, c.y, 1.5)

## Lumbung padi kecil dan tumpukan jerami.
func _barn(p: Vector2, rot: float) -> void:
	Nusa.house(self, p.x, p.y, rot, 2, false, rng)
	for i in 3:
		var a := rot + 1.2 + i * 0.9
		var q := p + Vector2(cos(a), sin(a)) * 6.0
		var y := gy(q.x, q.y)
		skin = "plain"
		cyl(Vector3(q.x, y - 0.2, q.y), 1.0, 1.2, Color(0.86, 0.72, 0.36))
		cone(Vector3(q.x, y + 1.0, q.y), 1.25, 1.3, Color(0.80, 0.64, 0.30))
		skin = ""

func _side(kind: String, s: float) -> void:
	# lahan samping: di luar x = ±82, di kedua sisi jalan silang
	var x0 := 84.0 if s > 0.0 else -126.0
	match kind:
		"corn", "coffee":
			_crops(R(x0, 12, 40, 34), kind)
			if s > 0.0:
				_crops(R(x0, -46, 40, 34), kind)
			_barn(P(s * 100.0, 60), PI)
		"sawah":
			_sawah(R(x0, 9, 42, 42), Vector2(s, 0), 3)
			_sawah(R(x0, -50, 42, 40), Vector2(s, 0), 3)
			_barn(P(s * 98.0, 64), PI)
		"bamboo":
			for i in 9:
				var q := P(s * (92.0 + (i % 3) * 14.0) + rng.randf_range(-3, 3), 16.0 + (i / 3) * 15.0 + rng.randf_range(-3, 3))
				_bamboo_grove(q)
				_fields.append(Rect2(q - Vector2(3, 3), Vector2(6, 6)))
			_barn(P(s * 98.0, 68), PI)
		"horses":
			var c := P(s * 104.0, 32)
			paddock(c.x, c.y, 17.0, 14.0)
			_fields.append(Rect2(c - Vector2(19, 16), Vector2(38, 32)))
			_barn(P(s * 98.0, 64), PI)
			interact(P(s * 104.0, 11).x, P(0, 11).y, "Kandang Kuda", "npc", "", true, {"nid": "ROLE:STABLE"})
		"market":
			for i in 12:
				var q := P(s * (88.0 + (i % 4) * 8.0), 16.0 + (i / 4) * 11.0)
				stall(q.x, q.y, 0.0, [Color(0.70, 0.14, 0.11), Color(0.92, 0.72, 0.26), Color(0.30, 0.48, 0.34), Color(0.90, 0.86, 0.76), Color(0.26, 0.40, 0.56)][i % 5])
			_fields.append(R(x0, 8, 42, 40))
		"palms", "boats":
			for i in 14:
				palm(s * rng.randf_range(86, 114), P(0, rng.randf_range(-58, 66)).y, rng.randf_range(0.9, 1.3))
			if kind == "boats":
				for i in 3:
					_beached(P(s * (92.0 + i * 9.0), 34.0 - i * 7.0), 0.5 + i * 0.7)
				_racks(P(s * 96.0, 54.0))
		"river", "lava":
			_river_side(kind)

func _river_side(kind: String) -> void:
	for br in bridges:
		_arch(br, Nusa.ANDESITE.lightened(0.12))
	var hot := kind == "lava"
	var rock := Color(0.24, 0.21, 0.21) if hot else Color(0.50, 0.49, 0.47)
	for i in 34:
		var e := -1.0 if i % 2 == 0 else 1.0
		var z := -108.0 + i * 6.4 + rng.randf_range(-2, 2)
		if absf(z) < 8.0:
			continue
		var x := RIVER.get_center().x + e * (RIVER.size.x * 0.5 + rng.randf_range(0.2, 1.4))
		var sc := rng.randf_range(0.7, 1.7)
		sph(Vector3(x, gy(x, z) + 0.1, z), Vector3(sc, sc * 0.75, sc * 1.2), rock.lightened(0.05 * (i % 3)))
	if hot and int(w.get("quality")) >= 1:
		for i in 4:
			var l := OmniLight3D.new()
			l.light_color = Color(1.0, 0.42, 0.14)
			l.light_energy = 2.0
			l.omni_range = 18.0
			l.position = Vector3(RIVER.get_center().x, 2.0, -90.0 + i * 60.0)
			w.add_child(l)
	# seberang jembatan: candi kecil penjaga sungai
	Nusa.candi(self, 118, P(0, -20).y, 9.0, -PI * 0.5, Nusa.BRICK if str(v["back"]) == "bata" else Nusa.ANDESITE.lightened(0.05), 4)
	Nusa.stupa(self, 112, P(0, 14).y, 1.8)
	Nusa.stupa(self, 122, P(0, 16).y, 1.8)
	if not hot:
		# dermaga perahu di tepi sungai
		var dz := P(0, 30).y
		for i in 3:
			boat(RIVER.get_center().x + 1.5, dz + (i - 1) * 9.0, 0.0, 1.0, Color(0.95, 0.93, 0.86), 0)
		skin = "wood"
		box(Vector3(RIVER.position.x - 2.0, gy(RIVER.position.x - 4.0, dz) - 0.3, dz), Vector3(5.0, 0.5, 26.0), Color(0.52, 0.37, 0.23))
		skin = "plain"
		for i in 6:
			cyl(Vector3(RIVER.position.x + 0.3, -2.5, dz - 12.0 + i * 4.8), 0.16, 3.7, Color(0.36, 0.25, 0.16))
			box(Vector3(RIVER.position.x - 2.6, gy(RIVER.position.x - 4.0, dz) + 0.2, dz - 10.0 + i * 4.0), Vector3(1.0, 0.9, 1.0), Color(0.62, 0.46, 0.28), 0.3 * i)
		skin = ""

## Perahu ditarik ke pasir.
func _beached(p: Vector2, rot: float) -> void:
	var mi := MeshInstance3D.new()
	mi.mesh = _hull(5.0, 1.8, 0.7)
	mi.position = Vector3(p.x, gy(p.x, p.y) + 0.35, p.y)
	mi.rotation = Vector3(0, rot, 0.16)
	w.add_child(mi)
	solid(p.x, p.y, 1.9)

## Para-para penjemur ikan dan jaring.
func _racks(p: Vector2) -> void:
	skin = "plain"
	for i in 3:
		var z := p.y + (i - 1) * 4.0
		var y := gy(p.x, z)
		for s in [-1.0, 1.0]:
			cyl(Vector3(p.x + s * 3.0, y - 0.3, z), 0.08, 2.2, Color(0.66, 0.54, 0.32))
		_beam(Vector3(p.x - 3.0, y + 1.8, z), Vector3(p.x + 3.0, y + 1.8, z), 0.05, Color(0.66, 0.54, 0.32))
		for k in 9:
			_prim_batch("cone", _unit_cone, Color(0.74, 0.70, 0.66), Transform3D(Basis(Vector3(1, 0, 0), PI) * Basis().scaled(Vector3(0.13, 0.55, 0.05)), Vector3(p.x - 2.6 + k * 0.65, y + 1.45, z)))
	skin = ""

func _back(kind: String, stone: Color) -> void:
	match kind:
		"sawah":
			_sawah(R(-66, -104, 60, 42), Vector2(0, -f), 4)
			_sawah(R(8, -104, 58, 42), Vector2(0, -f), 4)
			_barn(P(-80, -74), 0.0 if f < 0.0 else PI)
		"corn":
			_crops(R(-66, -102, 56, 38), "corn")
			_crops(R(10, -102, 56, 38), "corn")
			_barn(P(-80, -74), 0.0)
			_barn(P(80, -74), 0.0)
		"candi", "bata":
			var c := Nusa.BRICK if kind == "bata" else Nusa.ANDESITE.lightened(0.04)
			var face := 0.0 if f > 0.0 else PI
			_fields.append(R(-60, -108, 120, 46))
			Nusa.bentar(self, 0, P(0, -61).y, 0.0, 0.7, Nusa.BRICK, 7.0)
			var m := P(0, -88)
			_street_stone(P(0, -62), P(0, -78))
			Nusa.candi(self, m.x, m.y, 16.0 if kind == "candi" else 18.0, face, c, 5)
			for s in [-1.0, 1.0]:
				var q := P(s * 25.0, -84)
				Nusa.candi(self, q.x, q.y, 9.0, face, c.lightened(0.04), 4)
				var a := P(s * 6.5, -71)
				Biomes._arca_base(w, self, a.x, a.y, face, 2.8)
				for i in 3:
					var t := P(s * (36.0 + i * 8.0), -76.0 - (i % 2) * 14.0)
					Nusa.stupa(self, t.x, t.y, 2.0, c)
		"buried":
			_fields.append(R(-66, -108, 132, 46))
			var ash := Color(0.54, 0.50, 0.47)
			for i in 11:
				var q := P(-58.0 + i * 11.6, -72.0 - (i * 7 % 3) * 13.0)
				Nusa.buried(self, q.x, q.y, rng.randf() * TAU, i % 2, ash)
			for i in 6:
				var q := P(-50.0 + i * 20.0, -66.0 - (i % 2) * 16.0)
				lamp(q.x, q.y, i % 3 == 0)
		"sea":
			for br in bridges:
				pier(br[0])
			for s in [-1.0, 1.0]:
				for i in 3:
					var b := P(s * 34.0 + (8.0 if i % 2 == 0 else -8.0), -84.0 - i * 9.0)
					boat(b.x, b.y, rng.randf_range(-0.3, 0.3), 1.0 if i < 2 else 1.2, [Color(0.82, 0.30, 0.20), Color(0.95, 0.90, 0.78), Color(0.90, 0.70, 0.28)][i], 0 if i == 0 else 1)
			_racks(P(0, -60))
			_beached(P(-58, -58), 0.4)
			_beached(P(56, -58), -0.7)

func _street_stone(a: Vector2, b: Vector2) -> void:
	skin = "ashlar"
	var n := int(a.distance_to(b) / 2.0)
	for i in n:
		var p := a.lerp(b, (i + 0.5) / n)
		box(Vector3(p.x, gy(p.x, p.y) - 0.42, p.y), Vector3(4.4, 0.5, 1.85), Nusa.ANDESITE.lightened(0.14 + 0.04 * (i % 2)))
	skin = ""
