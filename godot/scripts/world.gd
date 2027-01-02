extends Node3D
## Dunia terbuka 3D satu area Floor 1: terrain heightmap + shader, air, rumput & bunga (chunk di sekitar pemain),
## pohon/batu/bangunan KayKit, landmark per area, gunung latar, awan, langit & cahaya, gerbang antar area.

const Areas = preload("res://scripts/areas.gd")
const TownScript = preload("res://scripts/town.gd")
const Trees = preload("res://scripts/trees.gd")
const Surf = preload("res://scripts/surf.gd")
const Biomes = preload("res://scripts/biomes.gd")
const Town2 = preload("res://scripts/town2.gd")
const Village = preload("res://scripts/village.gd")
const Floors = preload("res://scripts/floors.gd")
const RES := 2.0
const KS := 7.5        # skala aset KayKit (1 unit heksa ≈ 7.5 m)
const GRASS_CHUNK := 16.0
const GRASS_RADIUS := 2

var area_id := "PLAINS"
var town = null           # town.gd bila area ini kota
var minimap_tex: ImageTexture = null
var area: Dictionary = {}
var W := Areas.W
var H := Areas.H
var nx := 0
var nz := 0
var heights := PackedFloat32Array()
var path_mask := PackedFloat32Array()
var water_level := -1000.0
var deck := {}            # dermaga danau yang bisa dipijak: {rect, y, y0, land}
var pond := {}            # center: Vector2, rx, rz
var hub := Vector3.ZERO
var gates: Array = []     # {id, pos: Vector3, locked: bool, city: bool, node}
var spawn_points: Array = [] # {mob, level, pos, zone}
var boss_points: Array = []  # {stats, pos}
var solid_circles: Array = [] # [Vector2 pos, radius] rintangan untuk pemain & monster
var dungeon_walls: Array = []  # Rect2 (x,z) untuk labirin
var pads: Array = []           # [Vector2 pusat, jari-jari, tinggi]: lantai bundar di atas tanah (pelataran, altar)
var checkpoint := Vector3.INF  # altar titik cek di depan ruang boss labirin
var altar := Vector3.INF       # Altar Simpan di lapangan
var low_walls: Array = []      # [Rect2, tinggi puncak]: dinding teras yang bisa dilompati pemain
var quality := 1
var rng := RandomNumberGenerator.new()

var _noise := FastNoiseLite.new()
var _detail := FastNoiseLite.new()
var _grass_mesh: ArrayMesh
var _flower_meshes: Array = []
var _grass_mat: ShaderMaterial
var _grass_far_mesh: ArrayMesh
var _grass_todo: Array = []
var _ground_mat: ShaderMaterial
var _flower_mat: ShaderMaterial
var _grass_chunks := {}
var _grass_center := Vector2i(99999, 99999)
var _scene_cache := {}
var env_node: WorldEnvironment
var sun: DirectionalLight3D
var kit_tint := Color(1, 1, 1)   # warna untuk bangunan berikutnya (diatur town.model)
var terrain_body: StaticBody3D

# ---------------------------------------------------------------------------
# Bangun area
# ---------------------------------------------------------------------------

func build(id: String, q: int) -> void:
	area_id = id
	town = null
	if Areas.is_city(id):
		town = (Village if Village.has(id) else load("res://scripts/kota_daha.gd") if id == "DAHA" else load("res://scripts/kota_saranjana.gd") if id == "SARANJANA" else Town2 if id in ["URBUS", "ARCHOS", "TIDEWATER", "TAMBORA"] else TownScript).new(self, id)
		area = Areas.city_area(id)
	else:
		area = Areas.AREAS[id]
		if area["biome"] == "dungeon":
			# pos dan boss diatur labyrinth.gd
			area = area.duplicate()
			area["zones"] = []
			area["bosses"] = []
	quality = q
	Surf.detail = q >= 1
	var skey := id + str(area.get("seed", ""))
	rng.seed = hash(skey)
	for c in get_children():
		c.queue_free()
	gates.clear(); spawn_points.clear(); boss_points.clear(); solid_circles.clear(); dungeon_walls.clear(); _solid_grid.clear()
	_grass_chunks.clear(); _grass_center = Vector2i(99999, 99999)
	W = Areas.W if area["biome"] != "dungeon" else 260.0
	H = Areas.H if area["biome"] != "dungeon" else 260.0
	if town:
		W = town.W
		H = town.H
	nx = int(W / RES) + 1
	nz = int(H / RES) + 1
	_noise.seed = hash(skey) & 0xffff
	_noise.noise_type = FastNoiseLite.TYPE_SIMPLEX_SMOOTH
	_noise.frequency = 0.0075
	_noise.fractal_octaves = 4
	_detail.seed = (hash(skey) >> 3) & 0xffff
	_detail.frequency = 0.03
	var hb: Array = area["hub"]
	hub = Vector3((hb[0] - 0.5) * W, 0.0, (hb[1] - 0.5) * H)
	if town:
		hub = Vector3(town.hub.x, 0.0, town.hub.y)
	_setup_pond()
	_place_gates()
	_build_paths_and_heights()
	hub.y = height_at(hub.x, hub.z)
	for g in gates:
		g["pos"].y = height_at(g["pos"].x, g["pos"].z)
	_build_environment()
	if town:
		town.build()
		for iz in nz:
			for ix in nx:
				path_mask[iz * nx + ix] = town.paved(-W * 0.5 + ix * RES, -H * 0.5 + iz * RES)
	_build_terrain_mesh()
	_build_water()
	if area["biome"] == "dungeon":
		_build_dungeon()
	elif town:
		_build_town_water()
		if id == "PORT" or town.sea_all:
			_build_open_sea()
		_build_backdrop()
	else:
		if sea_level > -900.0:
			_build_open_sea()
		_build_backdrop()
		_build_landmarks()
		_boss_camps()
		_scan_solids()
		_scatter_nature()
	if area["biome"] == "dungeon":
		_scan_solids()
	_build_gates()
	if town == null:
		_build_altar()
	finalize_solids()
	_nav_begin()
	if town == null:
		_make_spawns()
	_make_minimap()
	_make_grass_resources()
	_weather = Biomes.weather(self) if town == null else null
	if _weather:
		_weather_y = _weather.position.y
		add_child(_weather)

var _weather: CPUParticles3D = null
var _weather_y := 0.0

const Monument = preload("res://scripts/monument.gd")
const Tents = preload("res://scripts/tents.gd")
const SkillFx = preload("res://scripts/skillfx.gd")

## Altar Simpan di dekat kemah / pintu masuk area: tempat datar dan lapang yang paling dekat.
func _build_altar() -> void:
	var c := Vector2(hub.x, hub.z)
	for need in [2.9, 2.0]:
		for i in 260:
			var p := c + Vector2.from_angle(0.7 + i * 0.61) * (9.0 + i * 0.12)
			if not walkable(p.x, p.y) or in_water(p.x, p.y) or blocked_by_solid(p, need) or path_at(p.x, p.y) > 0.3:
				continue
			var lo := INF
			var hi := -INF
			for k in 8:
				var q := p + Vector2.from_angle(k * TAU / 8.0) * 2.6
				var h := height_at(q.x, q.y)
				lo = minf(lo, h)
				hi = maxf(hi, h)
				if not walkable(q.x, q.y):
					hi = INF
			if hi - lo > 0.7:
				continue
			altar = Vector3(p.x, hi - 0.1, p.y)
			var n := Monument.altar(self, p, altar.y)
			pads.append([p, 2.5, altar.y + 0.2])
			# rumput tidak tumbuh menembus lantai altar
			for iz in range(maxi(0, int((p.y - 3.4 + H * 0.5) / RES)), mini(nz - 1, int((p.y + 3.4 + H * 0.5) / RES) + 1) + 1):
				for ix in range(maxi(0, int((p.x - 3.4 + W * 0.5) / RES)), mini(nx - 1, int((p.x + 3.4 + W * 0.5) / RES) + 1) + 1):
					if Vector2(-W * 0.5 + ix * RES, -H * 0.5 + iz * RES).distance_to(p) < 3.4:
						path_mask[iz * nx + ix] = 1.0
			_spin = n.get_meta("spin")
			return

var _spin: Node3D = null

## Tempat pemain muncul: pelataran teleport di kota, di depan Altar Simpan di lapangan.
func spawn_at() -> Vector3:
	var p := Vector2(hub.x, hub.z)
	if town != null:
		p = town.spawn_at()
	elif checkpoint != Vector3.INF and str(Bridge.state.get("cp", "")) == area_id:
		p = Vector2(checkpoint.x, checkpoint.z) + Vector2(3.2, 0.0)
	elif altar != Vector3.INF:
		p = Vector2(altar.x, altar.z) + (p - Vector2(altar.x, altar.z)).normalized() * 3.4
	return Vector3(p.x, height_at(p.x, p.y), p.y)

func _setup_pond() -> void:
	pond = {}
	water_level = -1000.0
	if area.has("pond"):
		var p: Array = area["pond"]
		pond = {"c": Vector2((p[0] - 0.5) * W, (p[1] - 0.5) * H), "rx": p[2], "rz": p[3]}

func _place_gates() -> void:
	var me: Vector2 = Areas.MAP.get(area_id, Vector2(0.5, 0.5))
	var locked: Array = Bridge.session.get("locked", [])
	for nb in Areas.neighbors(area_id):
		var d: Vector2 = Areas.MAP.get(nb, me + Vector2(0, -1)) - me
		if d.length() < 0.001:
			d = Vector2(0, -1)
		d = d.normalized()
		var hx := W * 0.5 - 18.0
		var hz := H * 0.5 - 18.0
		var s: float = min(hx / max(abs(d.x), 0.0001), hz / max(abs(d.y), 0.0001))
		var p := Vector3(d.x * s, 0.0, d.y * s)
		var st = Areas.STAIRS.get(area_id + ">" + nb)
		if st != null:
			p = Vector3(st.x * W, 0.0, st.y * H - signf(st.y) * 24.0)
			d = Vector2(0, signf(st.y))
		if area["biome"] == "dungeon":
			p = Vector3(W * 0.5 - 14.0, 0.0, H * 0.35)
		if town and town.gate_pos.has(nb):
			var tg: Vector2 = town.gate_pos[nb]
			p = Vector3(tg.x, 0.0, tg.y)
		# hindari gerbang bertumpuk
		for g in gates:
			if (g["pos"] as Vector3).distance_to(p) < 30.0:
				p += Vector3(-d.y, 0, d.x) * 34.0
		gates.append({"id": nb, "pos": p, "locked": nb in locked, "city": not Areas.is_field(nb), "node": null, "stair": st != null})

# ---------------------------------------------------------------------------
# Tinggi tanah & jalan
# ---------------------------------------------------------------------------

func _seg_dist(p: Vector2, a: Vector2, b: Vector2) -> float:
	var ab := b - a
	var t: float = clamp((p - a).dot(ab) / max(ab.length_squared(), 0.001), 0.0, 1.0)
	return p.distance_to(a + ab * t)

## Area pesisir: laut di semua sisi, bukan gunung.
const COAST := ["reef", "wreck"]
var sea_level := -999.0

func _build_paths_and_heights() -> void:
	heights.resize(nx * nz)
	path_mask.resize(nx * nz)
	if town:
		for iz in nz:
			var tz := -H * 0.5 + iz * RES
			for ix in nx:
				var tx := -W * 0.5 + ix * RES
				heights[iz * nx + ix] = town.height(tx, tz)
				path_mask[iz * nx + ix] = town.paved(tx, tz)
		return
	var biome: String = area["biome"]
	var amp: float = area["amp"]
	if biome in COAST:
		sea_level = -amp * 0.8 - 1.0
	var segs: Array = []
	var h2 := Vector2(hub.x, hub.z)
	var flat: Array = [[h2, 26.0]]
	for z in area["zones"]:
		var zp := Vector2((z[1] - 0.5) * W, (z[2] - 0.5) * H)
		segs.append([h2, zp])
		flat.append([zp, 16.0])
	for g in gates:
		var gp := Vector2(g["pos"].x, g["pos"].z)
		segs.append([h2, gp])
		flat.append([gp, 14.0])
	for b in area["bosses"]:
		flat.append([Vector2((b[2] - 0.5) * W, (b[3] - 0.5) * H), 12.0 if b[4] == 1 else 22.0])
	if not pond.is_empty():
		# permukaan air sedikit di bawah tanah sekitar kolam
		water_level = _raw_height(pond["c"].x, pond["c"].y, biome, amp) - 1.2
	var cliffs := Biomes.RELIEF.has(biome)
	# celah tebing dari tiap kamp boss ke titik terbuka terdekat (jalan, zona, atau alun-alun)
	var clear_segs := segs.duplicate()
	if cliffs:
		for b in area["bosses"]:
			var bp := Vector2((b[2] - 0.5) * W, (b[3] - 0.5) * H)
			var best := Vector2(hub.x, hub.z)
			for z in area["zones"]:
				var zp := Vector2((z[1] - 0.5) * W, (z[2] - 0.5) * H)
				if zp.distance_to(bp) < best.distance_to(bp):
					best = zp
			clear_segs.append([bp, best])
	for iz in nz:
		var z := -H * 0.5 + iz * RES
		for ix in nx:
			var x := -W * 0.5 + ix * RES
			var p := Vector2(x, z)
			var h := _raw_height(x, z, biome, amp)
			if cliffs:
				var rl := Biomes.relief(biome, _noise, x, z)
				if rl > 0.05:
					# tebing hanya di luar jalan, zona, gerbang, kamp boss, dan danau
					var od := 999.0
					for s in clear_segs:
						od = minf(od, _seg_dist(p, s[0], s[1]) - 5.0)
					for f in flat:
						od = minf(od, p.distance_to(f[0]) - float(f[1]) * 1.7)
					if not pond.is_empty():
						od = minf(od, (Vector2((x - pond["c"].x) / pond["rx"], (z - pond["c"].y) / pond["rz"]).length() - 1.45) * float(pond["rz"]))
					h += rl * smoothstep(1.0, 9.0, od)
			if area_id == "FALLS" and not pond.is_empty():
				# dinding tebing di belakang air terjun
				var fz: float = pond["c"].y - float(pond["rz"]) * 1.05
				h = lerpf(h, maxf(h, 17.0), smoothstep(1.5, -1.5, z - fz + 1.0) * smoothstep(58.0, 48.0, absf(x - pond["c"].x)) * smoothstep(-30.0, -18.0, z - fz))
			# jalan tanah
			var pm := 0.0
			if biome != "dungeon":
				for s in segs:
					var a: Vector2 = s[0]
					var b: Vector2 = s[1]
					if x < min(a.x, b.x) - 8.0 or x > max(a.x, b.x) + 8.0 or z < min(a.y, b.y) - 8.0 or z > max(a.y, b.y) + 8.0:
						continue
					var wob := _detail.get_noise_2d(x * 0.6, z * 0.6) * 1.6
					var d := _seg_dist(p, a, b) + wob
					pm = max(pm, 1.0 - smoothstep(2.0, 4.2, d))
			# ratakan sekitar alun-alun, zona, gerbang, arena boss
			for f in flat:
				var dd: float = p.distance_to(f[0])
				var r: float = f[1]
				if dd < r * 1.6:
					var k := 1.0 - smoothstep(r * 0.7, r * 1.6, dd)
					var target := _raw_height(f[0].x, f[0].y, biome, amp * 0.4)
					h = lerp(h, target, k * 0.85)
			h = lerp(h, h * 0.75, pm)
			if sea_level > -900.0:
				# pantai: tepi peta turun ke laut, kecuali di sekitar gerbang
				h = maxf(h, sea_level + 1.3)
				var ed := minf(minf(x + W * 0.5, W * 0.5 - x), minf(z + H * 0.5, H * 0.5 - z)) + _noise.get_noise_2d(x * 1.5, z * 1.5) * 12.0
				var sk := 1.0 - smoothstep(10.0, 34.0, ed)
				for g in gates:
					sk *= smoothstep(12.0, 24.0, p.distance_to(Vector2(g["pos"].x, g["pos"].z)))
				h = lerpf(h, sea_level - 5.0, sk)
			# kolam / danau
			if not pond.is_empty():
				var c: Vector2 = pond["c"]
				var e := pow((x - c.x) / pond["rx"], 2.0) + pow((z - c.y) / pond["rz"], 2.0)
				if e < 1.6:
					var k2 := 1.0 - smoothstep(0.55, 1.15, e + _detail.get_noise_2d(x, z) * 0.12)
					h = lerp(h, water_level - 3.0, k2)
				# tanah di luar danau tidak boleh lebih rendah dari permukaan air
				if e > 1.2:
					h = maxf(h, water_level + 0.35 * smoothstep(1.2, 1.5, e) - maxf(e - 3.5, 0.0) * 1.5)
			heights[iz * nx + ix] = h
			path_mask[iz * nx + ix] = pm

func _raw_height(x: float, z: float, biome: String, amp: float) -> float:
	if biome == "dungeon":
		return 0.0
	var h := _noise.get_noise_2d(x, z) * amp + amp * 0.4
	h += _detail.get_noise_2d(x, z) * amp * 0.08
	if biome == "highland" or biome == "hive":
		# punggung bukit tajam
		h += pow(abs(_noise.get_noise_2d(x * 0.5 + 300.0, z * 0.5)), 1.5) * amp * 1.2
	if biome == "lair":
		# dataran tinggi bersalju di utara
		var north := 1.0 - smoothstep(-H * 0.5, -H * 0.15, z)
		h += north * 14.0
	# gunung di tepi peta (dinding alami)
	var edge: float = min(min(x + W * 0.5, W * 0.5 - x), min(z + H * 0.5, H * 0.5 - z))
	var rough := clampf(_noise.get_noise_2d(x * 2.6 + 90.0, z * 2.6) + 0.5, 0.0, 1.0)
	if biome in COAST:
		return h
	h += pow(1.0 - smoothstep(0.0, 26.0 + rough * 16.0, edge), 1.6) * (13.0 + rough * 17.0)
	return h

func height_at(x: float, z: float) -> float:
	if heights.size() < nx * nz or nx < 2:
		return 0.0
	var fx: float = clamp((x + W * 0.5) / RES, 0.0, nx - 1.001)
	var fz: float = clamp((z + H * 0.5) / RES, 0.0, nz - 1.001)
	var ix := int(fx)
	var iz := int(fz)
	var tx := fx - ix
	var tz := fz - iz
	var i := iz * nx + ix
	var h00 := heights[i]
	var h10 := heights[i + 1]
	var h01 := heights[i + nx]
	var h11 := heights[i + nx + 1]
	var h: float = lerpf(lerpf(h00, h10, tx), lerpf(h01, h11, tx), tz)
	if town:
		var p := Vector2(x, z)
		for br in town.bridges:
			if (br[0] as Rect2).has_point(p):
				var dy: float = br[1]
				if br.size() > 3:
					# jembatan lengkung [rect, tinggi ujung awal, tinggi lengkung, arah, tinggi ujung akhir]
					var r: Rect2 = br[0]
					var u: float = (x - r.position.x) / r.size.x if br[3] == "x" else (z - r.position.y) / r.size.y
					dy = lerpf(dy, br[4] if br.size() > 4 else dy, u) + float(br[2]) * sin(PI * u)
				h = maxf(h, dy)
		h = maxf(h, maxf(town.stair_y(x, z), town.apron_y(p)))
	if not deck.is_empty() and (deck["rect"] as Rect2).has_point(Vector2(x, z)):
		h = maxf(h, lerpf(deck["y0"], deck["y"], clampf((float(deck["land"]) - z) / 3.0, 0.0, 1.0)))
	for pd in pads:
		if (pd[0] as Vector2).distance_squared_to(Vector2(x, z)) < float(pd[1]) * float(pd[1]):
			h = maxf(h, pd[2])
	return h

## Ratakan tanah di sekitar p (jari-jari r, memudar sejauh `fade`) setinggi titik pusatnya. Dipanggil sebelum mesh tanah dibuat.
func flatten(p: Vector2, r: float, fade: float) -> void:
	var y := height_at(p.x, p.y)
	for iz in range(maxi(0, int((p.y - r - fade + H * 0.5) / RES)), mini(nz - 1, int((p.y + r + fade + H * 0.5) / RES) + 1) + 1):
		for ix in range(maxi(0, int((p.x - r - fade + W * 0.5) / RES)), mini(nx - 1, int((p.x + r + fade + W * 0.5) / RES) + 1) + 1):
			var d := Vector2(-W * 0.5 + ix * RES, -H * 0.5 + iz * RES).distance_to(p)
			var i := iz * nx + ix
			heights[i] = lerpf(y, heights[i], smoothstep(r, r + fade, d))

func path_at(x: float, z: float) -> float:
	var ix := clampi(int(round((x + W * 0.5) / RES)), 0, nx - 1)
	var iz := clampi(int(round((z + H * 0.5) / RES)), 0, nz - 1)
	return path_mask[iz * nx + ix]

func normal_at(x: float, z: float) -> Vector3:
	var hl := height_at(x - 1.0, z)
	var hr := height_at(x + 1.0, z)
	var hd := height_at(x, z - 1.0)
	var hu := height_at(x, z + 1.0)
	return Vector3(hl - hr, 2.0, hd - hu).normalized()

func in_water(x: float, z: float) -> bool:
	if town:
		var p := Vector2(x, z)
		var h := INF
		for wr in town.waters:
			var r: Rect2 = wr[0]
			if r.has_point(p):
				if h == INF:
					h = height_at(x, z)
				if h < float(wr[1]) - 0.4:
					return true
		# bibir kanal: celah sempit di kaki tembok, di luar bidang air tetapi di bawah permukaan jalan.
		# Dulu bisa diinjak, dan pemain yang terperosok ke sana tidak bisa naik lagi.
		for c in town.canals:
			if (c as Rect2).grow(1.8).has_point(p):
				if h == INF:
					h = height_at(x, z)
				if h < _canal_lip(c):
					return true
		return false
	if sea_level > -900.0 and height_at(x, z) < sea_level - 0.4:
		return true
	if pond.is_empty():
		return false
	var pc: Vector2 = pond["c"]
	# hanya di bidang air yang benar-benar digambar (lihat _build_water)
	if absf(x - pc.x) > pond["rx"] * 1.3 or absf(z - pc.y) > pond["rz"] * 1.3:
		return false
	return height_at(x, z) < water_level - 0.4

var _lips := {}
func _canal_lip(c: Rect2) -> float:
	if not _lips.has(c):
		var y := -INF
		for wr in town.waters:
			if (wr[0] as Rect2).has_point(c.get_center()):
				y = maxf(y, float(wr[1]))
		_lips[c] = y + 0.3
	return _lips[c]

## Titik bisa dilalui pemain/monster (dalam batas, bukan air dalam, bukan dinding labirin / batang pohon).
func walkable(x: float, z: float) -> bool:
	if abs(x) > W * 0.5 - 6.0 or abs(z) > H * 0.5 - 6.0:
		return false
	if in_water(x, z):
		return false
	var p := Vector2(x, z)
	for r in dungeon_walls:
		if (r as Rect2).has_point(p):
			return false
	return true

## Tinggi pijakan pemain: tanah, jembatan, atau puncak dinding teras.
func ground_at(x: float, z: float) -> float:
	var h := height_at(x, z)
	var p := Vector2(x, z)
	for lw in low_walls:
		if (lw[0] as Rect2).has_point(p):
			h = maxf(h, float(lw[1]))
	return h

## Puncak rintangan rendah tepat di bawah titik ini yang bisa dipijak dari ketinggian `feet` (-INF bila tidak ada).
func perch_at(x: float, z: float, feet: float) -> float:
	var best := -INF
	var p := Vector2(x, z)
	for c in _solid_grid.get(Vector2i(int(floor(x / SOLID_CELL)), int(floor(z / SOLID_CELL))), []):
		if c.size() > 4 and float(c[4]) <= feet + 0.3 and float(c[4]) > best and solid_push(c, p, 0.12) != p:
			best = c[4]
	return best

## Seperti walkable, tetapi dinding teras tidak dihitung (diatur lewat beda tinggi di ground_at).
func open_for_player(x: float, z: float) -> bool:
	if walkable(x, z):
		return true
	if low_walls.is_empty() or absf(x) > W * 0.5 - 6.0 or absf(z) > H * 0.5 - 6.0 or in_water(x, z):
		return false
	var p := Vector2(x, z)
	for r in dungeon_walls:
		if not (r as Rect2).has_point(p):
			continue
		var low := false
		for lw in low_walls:
			if lw[0] == r:
				low = true
				break
		if not low:
			return false
	return true

## Tangga, jalan, dan jembatan: selalu bisa dilalui tanpa melompat.
func easy_at(x: float, z: float) -> bool:
	if on_bridge(x, z) or town != null and town.on_stairs(Vector2(x, z)):
		return true
	return path_at(x, z) > 0.35

var _solid_grid := {}
const SOLID_CELL := 8.0

## Tambah rintangan ke grid spasial. c = [pusat, jari-jari] (lingkaran) atau
## [pusat, jari-jari luar, setengah ukuran: Vector2, putaran] (kotak). listed = tampil di peta & menahan kamera.
func add_solid(c: Array, listed := true) -> void:
	if listed:
		solid_circles.append(c)
	var p: Vector2 = c[0]
	var e := Vector2(c[1], c[1])
	if c.size() > 2 and c[2] != null:
		var cs := absf(cos(c[3]))
		var sn := absf(sin(c[3]))
		var hf: Vector2 = c[2]
		e = Vector2(hf.x * cs + hf.y * sn, hf.x * sn + hf.y * cs)
	for gx in range(int(floor((p.x - e.x) / SOLID_CELL)), int(floor((p.x + e.x) / SOLID_CELL)) + 1):
		for gz in range(int(floor((p.y - e.y) / SOLID_CELL)), int(floor((p.y + e.y) / SOLID_CELL)) + 1):
			var k := Vector2i(gx, gz)
			if not _solid_grid.has(k):
				_solid_grid[k] = []
			_solid_grid[k].append(c)

func finalize_solids() -> void:
	pass

## Titik p didorong keluar dari satu rintangan (tidak berubah bila tidak bersentuhan).
static func solid_push(c: Array, p: Vector2, radius: float) -> Vector2:
	var cp: Vector2 = c[0]
	var v := p - cp
	if c.size() < 3 or c[2] == null:
		var d := v.length()
		var minr: float = c[1] + radius
		return cp + v / d * minr if d < minr and d > 0.001 else p
	var cs := cos(c[3])
	var sn := sin(c[3])
	var l := Vector2(v.x * cs - v.y * sn, v.x * sn + v.y * cs)
	var hf: Vector2 = c[2]
	if absf(l.x) >= hf.x + radius or absf(l.y) >= hf.y + radius:
		return p
	var q := Vector2(clampf(l.x, -hf.x, hf.x), clampf(l.y, -hf.y, hf.y))
	if q == l:
		# di dalam kotak: keluar lewat sisi terdekat
		if hf.x - absf(l.x) < hf.y - absf(l.y):
			l.x = (hf.x + radius) * (1.0 if l.x >= 0.0 else -1.0)
		else:
			l.y = (hf.y + radius) * (1.0 if l.y >= 0.0 else -1.0)
	else:
		var g := l - q
		var gd := g.length()
		if gd >= radius:
			return p
		l = q + g / gd * radius
	return cp + Vector2(l.x * cs + l.y * sn, -l.x * sn + l.y * cs)

func blocked_by_solid(p: Vector2, radius: float) -> bool:
	for gz in range(int(floor((p.y - radius) / SOLID_CELL)), int(floor((p.y + radius) / SOLID_CELL)) + 1):
		for gx in range(int(floor((p.x - radius) / SOLID_CELL)), int(floor((p.x + radius) / SOLID_CELL)) + 1):
			var lst = _solid_grid.get(Vector2i(gx, gz))
			if lst == null:
				continue
			for c in lst:
				if solid_push(c, p, radius) != p:
					return true
	return false

## Dorong titik keluar dari rintangan (meluncur di sepanjang tepi, bukan berhenti total).
## feet = tinggi kaki: rintangan yang puncaknya sudah di bawah kaki tidak menghalangi (sedang dilompati).
func push_out(p: Vector2, radius: float, feet := -INF) -> Vector2:
	var out := p
	for gz in range(int(floor((p.y - radius) / SOLID_CELL)), int(floor((p.y + radius) / SOLID_CELL)) + 1):
		for gx in range(int(floor((p.x - radius) / SOLID_CELL)), int(floor((p.x + radius) / SOLID_CELL)) + 1):
			var lst = _solid_grid.get(Vector2i(gx, gz))
			if lst == null:
				continue
			for c in lst:
				if c.size() > 4 and feet > float(c[4]) - 0.3:
					continue
				out = solid_push(c, out, radius)
	return out

## Rintangan otomatis untuk benda bermatriks xf dan kotak lokal bb: hanya yang berdiri di tanah dan
## setinggi lutut ke atas (lantai, tangga, jalan, atap, dan lengkungan dilewati).
func auto_solid(bb: AABB, xf: Transform3D, round_ := false) -> void:
	var wb := xf * bb
	var c := wb.get_center()
	var hx := wb.size.x * 0.5
	var hz := wb.size.z * 0.5
	if maxf(hx, hz) < 0.05 or absf(c.x) > W * 0.5 or absf(c.z) > H * 0.5:
		return
	var top := wb.end.y
	var g := height_at(c.x, c.z)
	if wb.position.y > g + 0.9 or top < g + 0.7:
		return
	# teras / dinding penahan: puncaknya rata dengan tanah di salah satu sisi
	for q in [Vector2(hx + 0.8, 0), Vector2(-hx - 0.8, 0), Vector2(0, hz + 0.8), Vector2(0, -hz - 0.8)]:
		if top < height_at(c.x + q.x, c.z + q.y) + 0.6:
			return
	var pc := Vector2(c.x, c.z)
	var up := xf.basis.y.normalized()
	if round_ and up.y > 0.98:
		add_solid([pc, maxf(hx, hz), null, 0.0, top], false)
		return
	var half := Vector2(hx, hz)
	var rot := 0.0
	if up.y > 0.98:
		var bx := xf.basis.x
		half = Vector2(bx.length() * bb.size.x, xf.basis.z.length() * bb.size.z) * 0.5
		rot = atan2(-bx.z, bx.x)
	add_solid([pc, half.length(), half, rot, top], false)

## Telusuri benda satuan di bawah dunia (bukan MultiMesh) yang belum punya rintangan.
func _scan_solids() -> void:
	for n in get_children():
		if not (n is Node3D) or n.has_meta("solid") or str(n.name) in ["Terrain", "Mountains", "Clouds"]:
			continue
		var parts := []
		_collect_meshes(n, Transform3D.IDENTITY, parts)
		for pt in parts:
			var m: Mesh = pt[0]
			if m is PlaneMesh or m is QuadMesh:
				continue
			var bb := m.get_aabb()
			var ws := (pt[1] as Transform3D) * bb
			if maxf(ws.size.x, ws.size.z) > 16.0:
				continue
			auto_solid(bb, pt[1], m is CylinderMesh or m is SphereMesh or m is TorusMesh)

# --- Peta jalan: petak 2 m untuk mencari rute mengitari rintangan --------------------------------

const NAV_CELL := 2.0
var _nav: AStarGrid2D = null
var _nav_row := 0

const NAV_TIGHT := 5.0        # ongkos petak sempit (dekat air, tembok, atau benda): dipakai hanya bila perlu
var _nav_tight := PackedByteArray()
var _nav_hot := {}            # petak tempat pemain baru saja tersangkut -> ongkos semula

func _nav_begin() -> void:
	_nav = AStarGrid2D.new()
	_nav.region = Rect2i(0, 0, int(W / NAV_CELL), int(H / NAV_CELL))
	_nav.cell_size = Vector2(NAV_CELL, NAV_CELL)
	_nav.offset = Vector2(-W * 0.5 + NAV_CELL * 0.5, -H * 0.5 + NAV_CELL * 0.5)
	_nav.diagonal_mode = AStarGrid2D.DIAGONAL_MODE_ONLY_IF_NO_OBSTACLES
	_nav.default_compute_heuristic = AStarGrid2D.HEURISTIC_OCTILE
	_nav.default_estimate_heuristic = AStarGrid2D.HEURISTIC_OCTILE
	_nav.update()
	_nav_row = 0
	_nav_hot.clear()
	_nav_tight.resize(_nav.region.size.x * _nav.region.size.y)
	_nav_tight.fill(0)

## Isi beberapa baris petak; dicicil tiap frame setelah area dimuat.
func _nav_fill(rows: int) -> void:
	if _nav == null:
		return
	var rg := _nav.region.size
	while rows > 0 and _nav_row < rg.y:
		var z := -H * 0.5 + (_nav_row + 0.5) * NAV_CELL
		for ix in rg.x:
			var x := -W * 0.5 + (ix + 0.5) * NAV_CELL
			var bad := not walkable(x, z) or blocked_by_solid(Vector2(x, z), 0.5)
			var tight := false
			if not bad:
				var easy := path_at(x, z) > 0.35 or easy_at(x, z)
				var h := height_at(x, z)
				for o in [Vector2(1, 0), Vector2(-1, 0), Vector2(0, 1), Vector2(0, -1)]:
					var q := Vector2(x + o.x, z + o.y)
					if not walkable(q.x, q.y):
						tight = true
					elif not easy and absf(height_at(q.x, q.y) - h) > 0.95:
						# tebing memotong petak; sisi yang hanya menyentuh tepi cukup dihindari
						if o.x + o.y > 0.0:
							bad = true
							break
						tight = true
				if not bad and not tight:
					tight = blocked_by_solid(Vector2(x, z), 1.15)
			if bad:
				_nav.set_point_solid(Vector2i(ix, _nav_row))
			elif tight:
				_nav.set_point_weight_scale(Vector2i(ix, _nav_row), NAV_TIGHT)
				_nav_tight[_nav_row * rg.x + ix] = 1
		_nav_row += 1
		rows -= 1

## Tempat pemain tersangkut dibuat mahal sehingga rute berikutnya mencari jalan lain.
func nav_avoid(at: Vector3, dir: Vector3) -> void:
	if _nav == null:
		return
	for k in 3:
		var id := _nav_id(Vector2(at.x, at.z) + Vector2(dir.x, dir.z) * (0.8 + k * NAV_CELL))
		if not _nav.is_point_solid(id) and not _nav_hot.has(id):
			_nav_hot[id] = _nav.get_point_weight_scale(id)
			_nav.set_point_weight_scale(id, 40.0)

func nav_calm() -> void:
	for id in _nav_hot:
		_nav.set_point_weight_scale(id, float(_nav_hot[id]))
	_nav_hot.clear()

func _nav_id(p: Vector2) -> Vector2i:
	var rg := _nav.region.size
	return Vector2i(clampi(int((p.x + W * 0.5) / NAV_CELL), 0, rg.x - 1), clampi(int((p.y + H * 0.5) / NAV_CELL), 0, rg.y - 1))

func _nav_free(id: Vector2i) -> Vector2i:
	if not _nav.is_point_solid(id):
		return id
	for r in range(1, 12):
		var best := Vector2i(-1, -1)
		var bd := INF
		for dy in range(-r, r + 1):
			for dx in range(-r, r + 1):
				if maxi(absi(dx), absi(dy)) != r:
					continue
				var q := id + Vector2i(dx, dy)
				if _nav.is_in_boundsv(q) and not _nav.is_point_solid(q) and Vector2(dx, dy).length() < bd:
					bd = Vector2(dx, dy).length()
					best = q
		if best.x >= 0:
			return best
	return id

## Titik berdiri yang sah terdekat (titik muncul tidak boleh di dalam tembok atau benda).
func standable(p: Vector3) -> Vector3:
	if walkable(p.x, p.z) and not blocked_by_solid(Vector2(p.x, p.z), 0.3):
		return p
	if _nav == null:
		_nav_begin()
	_nav_fill(100000)
	var q := _nav.get_point_position(_nav_free(_nav_id(Vector2(p.x, p.z))))
	return Vector3(q.x, p.y, q.y)

## Petak lapang terdekat yang tersambung dengan alun-alun / titik muncul.
func safe_spot(p: Vector3) -> Vector3:
	if _nav == null:
		_nav_begin()
	_nav_fill(100000)
	var hubc := _nav_free(_nav_id(Vector2(hub.x, hub.z)))
	var id := _nav_id(Vector2(p.x, p.z))
	for r in 14:
		var best := Vector2i(-1, -1)
		var bd := INF
		for dy in range(-r, r + 1):
			for dx in range(-r, r + 1):
				if maxi(absi(dx), absi(dy)) != r:
					continue
				var q := id + Vector2i(dx, dy)
				var d := Vector2(dx, dy).length()
				if d < bd and _nav.is_in_boundsv(q) and not _nav.is_point_solid(q) and not _nav.get_id_path(q, hubc).is_empty():
					bd = d
					best = q
		if best.x >= 0:
			var g := _nav.get_point_position(best)
			return Vector3(g.x, p.y, g.y)
	return standable(p)

func _nav_clear(a: Vector2, b: Vector2) -> bool:
	var n := int(a.distance_to(b) / 0.8) + 1
	var w := _nav.region.size.x
	for i in n + 1:
		var id := _nav_id(a.lerp(b, float(i) / n))
		# garis lurus tidak boleh menyerempet petak sempit: di sana rute diikuti petak demi petak
		if _nav.is_point_solid(id) or _nav_tight[id.y * w + id.x] == 1 or _nav_hot.has(id):
			return false
	return true

## Rute dari from ke to yang mengitari rintangan. Kosong bila tidak ada rute sama sekali.
## Sel terbuka terdekat di luar kantong kecil tempat [ia] berada; kosong bila [ia] di wilayah luas.
func _nav_exits(ia: Vector2i) -> Array:
	var seen := {ia: true}
	var q: Array[Vector2i] = [ia]
	var i := 0
	while i < q.size():
		if q.size() > 300:
			return []
		for d in [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]:
			var n: Vector2i = q[i] + d
			if not seen.has(n) and _nav.is_in_boundsv(n) and not _nav.is_point_solid(n):
				seen[n] = true
				q.append(n)
		i += 1
	var out: Array = []
	for z in range(-7, 8):
		for x in range(-7, 8):
			var n := ia + Vector2i(x, z)
			if not seen.has(n) and _nav.is_in_boundsv(n) and not _nav.is_point_solid(n):
				out.append(n)
	out.sort_custom(func(a, b): return (a - ia).length_squared() < (b - ia).length_squared())
	return out.slice(0, 8)

func find_path(from: Vector3, to: Vector3) -> Array:
	if _nav == null:
		_nav_begin()
	_nav_fill(100000)
	var a := Vector2(from.x, from.z)
	var b := Vector2(to.x, to.z)
	var ib := _nav_id(b)
	var fb := _nav_free(ib)
	var ia := _nav_free(_nav_id(a))
	if ib == fb and _nav_clear(a, b):
		return [to]
	var pts := _nav.get_point_path(ia, fb, true)
	if not pts.is_empty() and pts[-1].distance_to(_nav.get_point_position(fb)) > NAV_CELL * 2.0:
		# berdiri di kantong sel yang terpisah (sela pagar, sudut gerbang): mulai dari jalan terdekat di luarnya
		for c in _nav_exits(ia):
			var alt := _nav.get_point_path(c, fb, false)
			if not alt.is_empty():
				pts = alt
				ia = c
				break
	if pts.is_empty():
		return []
	# luruskan: lompat ke titik terjauh yang terlihat langsung
	var out := []
	var cur := pts[0]
	var i := 0
	if _nav_id(a) != ia:
		out.append(Vector3(cur.x, 0, cur.y))
	while i < pts.size() - 1:
		var j := mini(i + 40, pts.size() - 1)
		while j > i + 1 and not _nav_clear(cur, pts[j]):
			j -= 1
		i = j
		cur = pts[i]
		out.append(Vector3(cur.x, 0, cur.y))
	if ib == fb and cur.distance_to(b) < NAV_CELL * 2.0:
		out.append(to)
	return out

# ---------------------------------------------------------------------------
# Langit, cahaya, kabut (warna per area)
# ---------------------------------------------------------------------------

func _palette() -> Dictionary:
	if town:
		return town.palette()
	var bp := Biomes.palette(area["biome"])
	if not bp.is_empty():
		return bp
	match area["biome"]:
		"lake":
			return {"top": Color(0.25, 0.5, 0.92), "hor": Color(0.72, 0.86, 0.98), "sun": Color(1.0, 0.96, 0.88), "fog": Color(0.75, 0.86, 0.96), "fogd": 0.0035,
				"ga": Color(0.36, 0.62, 0.24), "gb": Color(0.52, 0.70, 0.30), "dirt": Color(0.55, 0.45, 0.33), "rock": Color(0.52, 0.52, 0.5), "sand": Color(0.86, 0.80, 0.60)}
		"highland":
			return {"top": Color(0.32, 0.52, 0.85), "hor": Color(0.86, 0.80, 0.72), "sun": Color(1.0, 0.9, 0.76), "fog": Color(0.85, 0.78, 0.68), "fogd": 0.004,
				"ga": Color(0.48, 0.55, 0.26), "gb": Color(0.62, 0.58, 0.32), "dirt": Color(0.60, 0.38, 0.24), "rock": Color(0.58, 0.42, 0.33), "sand": Color(0.75, 0.62, 0.45)}
		"ruins":
			return {"top": Color(0.30, 0.32, 0.62), "hor": Color(0.88, 0.70, 0.78), "sun": Color(1.0, 0.82, 0.72), "fog": Color(0.70, 0.62, 0.78), "fogd": 0.006,
				"ga": Color(0.34, 0.50, 0.28), "gb": Color(0.44, 0.54, 0.34), "dirt": Color(0.50, 0.44, 0.40), "rock": Color(0.62, 0.60, 0.66), "sand": Color(0.70, 0.66, 0.58)}
		"forest":
			return {"top": Color(0.30, 0.52, 0.72), "hor": Color(0.62, 0.76, 0.66), "sun": Color(1.0, 0.95, 0.80), "fog": Color(0.52, 0.66, 0.52), "fogd": 0.009,
				"ga": Color(0.22, 0.44, 0.16), "gb": Color(0.32, 0.52, 0.20), "dirt": Color(0.42, 0.32, 0.22), "rock": Color(0.45, 0.46, 0.42), "sand": Color(0.6, 0.55, 0.42)}
		"hive":
			return {"top": Color(0.40, 0.58, 0.85), "hor": Color(0.98, 0.86, 0.62), "sun": Color(1.0, 0.88, 0.62), "fog": Color(0.96, 0.84, 0.60), "fogd": 0.005,
				"ga": Color(0.55, 0.60, 0.22), "gb": Color(0.70, 0.66, 0.26), "dirt": Color(0.72, 0.56, 0.28), "rock": Color(0.76, 0.62, 0.36), "sand": Color(0.86, 0.72, 0.40)}
		"lair":
			return {"top": Color(0.36, 0.50, 0.74), "hor": Color(0.82, 0.84, 0.88), "sun": Color(1.0, 0.94, 0.86), "fog": Color(0.80, 0.82, 0.86), "fogd": 0.005,
				"ga": Color(0.40, 0.50, 0.28), "gb": Color(0.52, 0.54, 0.34), "dirt": Color(0.50, 0.40, 0.30), "rock": Color(0.50, 0.50, 0.52), "sand": Color(0.72, 0.68, 0.6)}
		"dungeon":
			match str(area.get("tone", "")):
				"red":
					return {"top": Color(0.08, 0.03, 0.03), "hor": Color(0.16, 0.07, 0.05), "sun": Color(1.0, 0.6, 0.4), "fog": Color(0.15, 0.06, 0.04), "fogd": 0.018,
						"ga": Color(0.5, 0.3, 0.24), "gb": Color(0.5, 0.34, 0.28), "dirt": Color(0.5, 0.32, 0.26), "rock": Color(0.5, 0.28, 0.22), "sand": Color(0.6, 0.4, 0.3)}
				"tide":
					return {"top": Color(0.02, 0.05, 0.10), "hor": Color(0.05, 0.13, 0.20), "sun": Color(0.6, 0.85, 1.0), "fog": Color(0.03, 0.11, 0.17), "fogd": 0.018,
						"ga": Color(0.28, 0.40, 0.46), "gb": Color(0.32, 0.46, 0.52), "dirt": Color(0.28, 0.38, 0.44), "rock": Color(0.26, 0.38, 0.46), "sand": Color(0.4, 0.5, 0.54)}
				"clock":
					return {"top": Color(0.05, 0.06, 0.12), "hor": Color(0.12, 0.12, 0.24), "sun": Color(0.80, 0.84, 1.0), "fog": Color(0.09, 0.10, 0.19), "fogd": 0.016,
						"ga": Color(0.36, 0.36, 0.44), "gb": Color(0.42, 0.42, 0.50), "dirt": Color(0.34, 0.32, 0.38), "rock": Color(0.34, 0.33, 0.42), "sand": Color(0.45, 0.44, 0.5)}
				"ash":
					return {"top": Color(0.09, 0.05, 0.04), "hor": Color(0.20, 0.10, 0.07), "sun": Color(1.0, 0.70, 0.46), "fog": Color(0.16, 0.09, 0.07), "fogd": 0.017,
						"ga": Color(0.40, 0.36, 0.34), "gb": Color(0.46, 0.41, 0.38), "dirt": Color(0.38, 0.33, 0.30), "rock": Color(0.36, 0.32, 0.30), "sand": Color(0.5, 0.45, 0.4)}
				"root":
					return {"top": Color(0.03, 0.06, 0.04), "hor": Color(0.07, 0.13, 0.08), "sun": Color(0.7, 1.0, 0.7), "fog": Color(0.05, 0.11, 0.07), "fogd": 0.018,
						"ga": Color(0.34, 0.42, 0.32), "gb": Color(0.38, 0.46, 0.34), "dirt": Color(0.34, 0.38, 0.30), "rock": Color(0.34, 0.40, 0.32), "sand": Color(0.4, 0.45, 0.36)}
			return {"top": Color(0.05, 0.05, 0.08), "hor": Color(0.12, 0.10, 0.10), "sun": Color(1.0, 0.72, 0.48), "fog": Color(0.10, 0.08, 0.07), "fogd": 0.02,
				"ga": Color(0.42, 0.40, 0.38), "gb": Color(0.48, 0.45, 0.42), "dirt": Color(0.40, 0.36, 0.32), "rock": Color(0.36, 0.34, 0.33), "sand": Color(0.5, 0.45, 0.4)}
		_:
			return {"top": Color(0.26, 0.52, 0.92), "hor": Color(0.74, 0.86, 0.96), "sun": Color(1.0, 0.95, 0.85), "fog": Color(0.76, 0.86, 0.94), "fogd": 0.0035,
				"ga": Color(0.36, 0.60, 0.20), "gb": Color(0.56, 0.70, 0.26), "dirt": Color(0.56, 0.46, 0.34), "rock": Color(0.52, 0.52, 0.50), "sand": Color(0.84, 0.78, 0.58)}

## Langit gradasi dengan matahari. Sama dengan ProceduralSkyMaterial, tetapi pow() tidak pernah menerima 0:
## di GPU HP pow(0, 30) menghasilkan NaN pada arah tepat ke bawah, dan cahaya pantulnya menjadi bercak hitam
## di sisi bawah batu dan batang pohon.
const SKY_SHADER := """
shader_type sky;
render_mode use_debanding;
uniform vec4 top : source_color;
uniform vec4 hor : source_color;
uniform vec4 low : source_color;
uniform float halo = 0.866;
void sky() {
	float y = clamp(EYEDIR.y, -1.0, 1.0);
	vec3 c;
	if (y >= 0.0) {
		c = mix(top.rgb, hor.rgb, pow(clamp(1.0 - y, 0.002, 1.0), 5.0));
		if (LIGHT0_ENABLED) {
			float a = clamp(dot(LIGHT0_DIRECTION, EYEDIR), -1.0, 1.0);
			float rim = cos(LIGHT0_SIZE);
			vec3 s = LIGHT0_COLOR * LIGHT0_ENERGY;
			if (a > rim) {
				c = s;
			} else if (a > halo) {
				float k = clamp((a - halo) / max(rim - halo, 0.0001), 0.01, 1.0);
				c = mix(c, s, pow(k, 22.78));
			}
		}
	} else {
		c = mix(low.rgb, hor.rgb, pow(clamp(1.0 + y, 0.05, 1.0), 30.0));
	}
	COLOR = c * 1.4;
}
"""
static var _sky_shader: Shader

const AMB := 1.05
const FILL := 0.45

func _build_environment() -> void:
	var pal := _palette()
	if area.has("rift"):
		# dimensi lain: langit gelap berpendar dengan warna retakannya
		var k: Color = area["rift"]["col"]
		pal = pal.duplicate()
		pal["top"] = Color(k.r * 0.10, k.g * 0.10, k.b * 0.16).lerp(Color(0.05, 0.03, 0.12), 0.4)
		pal["hor"] = (pal["hor"] as Color).lerp(Color(k.r * 0.62, k.g * 0.62, k.b * 0.62), 0.75)
		pal["fog"] = (pal["fog"] as Color).lerp(Color(k.r * 0.55, k.g * 0.55, k.b * 0.55), 0.6)
		pal["sun"] = (pal["sun"] as Color).lerp(k.lightened(0.55), 0.35)
		pal["amb"] = maxf(float(pal.get("amb", 0.7)), 0.95)
	var sky_mat := ShaderMaterial.new()
	if _sky_shader == null:
		_sky_shader = Shader.new()
		_sky_shader.code = SKY_SHADER
	sky_mat.shader = _sky_shader
	sky_mat.set_shader_parameter("top", pal["top"])
	sky_mat.set_shader_parameter("hor", pal["hor"])
	sky_mat.set_shader_parameter("low", (pal["hor"] as Color).darkened(0.5))
	sky_mat.set_shader_parameter("halo", cos(deg_to_rad(30.0)))
	var sky := Sky.new()
	sky.sky_material = sky_mat
	var env := Environment.new()
	env.background_mode = Environment.BG_SKY if area["biome"] != "dungeon" else Environment.BG_COLOR
	env.background_color = pal["top"]
	env.sky = sky
	# Cahaya sekitar tidak diambil dari peta pantul langit: di GPU HP (Adreno) peta itu rusak di arah tertentu dan
	# memberi bercak hitam pekat di batu dan batang pohon. Gantinya warna rata ditambah lampu isi dari atas (di bawah).
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.reflected_light_source = Environment.REFLECTION_SOURCE_DISABLED
	var amb: Color = (pal["hor"] as Color).lerp(pal["top"], 0.55)
	amb = amb.lerp(Color(amb.get_luminance(), amb.get_luminance(), amb.get_luminance()), 0.4)
	env.ambient_light_color = Color(amb.r * AMB, amb.g * AMB, amb.b * AMB) if area["biome"] != "dungeon" else Color(0.55, 0.52, 0.56)
	env.ambient_light_energy = float(pal.get("amb", 0.7)) if area["biome"] != "dungeon" else 1.1
	if pal.has("night"):
		env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
		env.ambient_light_color = (pal["hor"] as Color).lerp(Color(0.6, 0.62, 0.7), 0.45)
		sky_mat.set_shader_parameter("halo", cos(deg_to_rad(4.0)))
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.tonemap_exposure = float(pal.get("exp", 0.62)) if area["biome"] != "dungeon" else 1.25
	env.tonemap_white = 2.2
	env.glow_enabled = quality >= 1
	env.glow_intensity = 0.5
	env.glow_bloom = 0.03
	env.glow_hdr_threshold = 1.1
	env.fog_enabled = true
	env.fog_light_color = pal["fog"]
	env.fog_density = pal["fogd"] * (0.55 if area["biome"] != "dungeon" else 1.0)
	env.fog_sky_affect = 0.35
	env.adjustment_enabled = true
	env.adjustment_saturation = float(pal.get("sat", 1.06))
	env.adjustment_contrast = 1.06
	if area.has("rift"):
		# dimensi lain: kabut dan cahaya memakai warna retakannya
		var rc: Color = area["rift"]["col"]
		env.fog_density *= 1.5
		env.fog_sky_affect = 0.75
		env.ambient_light_color = env.ambient_light_color.lerp(Color(0.75, 0.75, 0.8).lerp(rc, 0.35), 0.5)
	env_node = WorldEnvironment.new()
	env_node.environment = env
	add_child(env_node)
	sun = DirectionalLight3D.new()
	sun.light_color = pal["sun"]
	set_meta("sun_l", sun)
	sun.light_energy = float(pal.get("sune", 1.5)) if area["biome"] != "dungeon" else 0.25
	sun.rotation_degrees = Vector3(-48.0, -35.0, 0.0)
	sun.shadow_enabled = quality >= 1
	sun.directional_shadow_max_distance = 70.0 if quality >= 2 else 45.0
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS
	sun.shadow_blur = 1.5
	add_child(sun)
	if area["biome"] != "dungeon":
		var fill := DirectionalLight3D.new()
		fill.light_color = (pal["top"] as Color).lerp(Color(1, 1, 1), 0.35)
		fill.light_energy = env.ambient_light_energy * FILL
		fill.light_specular = 0.6      # sedikit kilau untuk logam, pengganti pantulan langit
		fill.rotation_degrees = Vector3(-62.0, 150.0, 0.0)
		fill.shadow_enabled = false
		fill.sky_mode = DirectionalLight3D.SKY_MODE_LIGHT_ONLY
		add_child(fill)

# ---------------------------------------------------------------------------
# Mesh terrain + tabrakan
# ---------------------------------------------------------------------------

func _noise_texture(freq: float, seed_v: int) -> NoiseTexture2D:
	var n := FastNoiseLite.new()
	n.seed = seed_v
	n.frequency = freq
	n.fractal_octaves = 4
	var t := NoiseTexture2D.new()
	t.width = 256
	t.height = 256
	t.seamless = true
	t.generate_mipmaps = true
	t.noise = n
	return t

func _build_terrain_mesh() -> void:
	var pal := _palette()
	var verts := PackedVector3Array()
	var norms := PackedVector3Array()
	var cols := PackedColorArray()
	var idx := PackedInt32Array()
	verts.resize(nx * nz); norms.resize(nx * nz); cols.resize(nx * nz)
	var snow: bool = area["biome"] == "lair"
	var white: bool = area["biome"] == "snow"
	for iz in nz:
		var z := -H * 0.5 + iz * RES
		for ix in nx:
			var x := -W * 0.5 + ix * RES
			var i := iz * nx + ix
			var h := heights[i]
			verts[i] = Vector3(x, h, z)
			var hl := heights[i - 1] if ix > 0 else h
			var hr := heights[i + 1] if ix < nx - 1 else h
			var hd := heights[i - nx] if iz > 0 else h
			var hu := heights[i + nx] if iz < nz - 1 else h
			norms[i] = Vector3(hl - hr, 2.0 * RES, hd - hu).normalized()
			var s := 0.0
			if snow:
				s = clamp((h - 13.0) / 6.0, 0.0, 1.0)
			elif white:
				s = 1.0 - path_mask[i] * 0.75
			elif area["biome"] == "highland" or area["biome"] == "hive":
				s = 0.0
			# pasir hanya di tepi kolam / danau
			var sand := 0.0
			if town:
				sand = town.sand(x, z)
				s = 0.0
			elif not pond.is_empty():
				var pc: Vector2 = pond["c"]
				var e := pow((x - pc.x) / pond["rx"], 2.0) + pow((z - pc.y) / pond["rz"], 2.0)
				sand = 1.0 - smoothstep(1.0, 1.45, e)
			if sea_level > -900.0:
				sand = maxf(sand, 0.55 + 0.45 * (1.0 - smoothstep(sea_level + 1.5, sea_level + 4.5, height_at(x, z))))
			cols[i] = Color(path_mask[i], s, sand, 1.0)
	for iz in nz - 1:
		for ix in nx - 1:
			var a := iz * nx + ix
			idx.append_array([a, a + 1, a + nx, a + 1, a + nx + 1, a + nx])
	var arr := []
	arr.resize(Mesh.ARRAY_MAX)
	arr[Mesh.ARRAY_VERTEX] = verts
	arr[Mesh.ARRAY_NORMAL] = norms
	arr[Mesh.ARRAY_COLOR] = cols
	arr[Mesh.ARRAY_INDEX] = idx
	var mesh := ArrayMesh.new()
	mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
	var mat := _terrain_material(pal)
	_ground_mat = mat
	mesh.surface_set_material(0, mat)
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.name = "Terrain"
	add_child(mi)
	# Tabrakan (kamera & raycast)
	terrain_body = StaticBody3D.new()
	terrain_body.collision_layer = 1
	var shape := HeightMapShape3D.new()
	shape.map_width = nx
	shape.map_depth = nz
	shape.map_data = heights
	var cs := CollisionShape3D.new()
	cs.shape = shape
	cs.scale = Vector3(RES, 1.0, RES)
	terrain_body.add_child(cs)
	add_child(terrain_body)

## Rumput palet dibuat sedikit lebih gelap dan kalem supaya terasa alami.
func _natural(c: Color) -> Color:
	var g := c.get_luminance()
	return Color(lerpf(c.r, g, 0.12) * 0.8, lerpf(c.g, g, 0.12) * 0.8, lerpf(c.b, g, 0.12) * 0.72)

func _terrain_material(pal: Dictionary) -> ShaderMaterial:
	var sh := Shader.new()
	sh.code = TERRAIN_SHADER.replace("//DEFS", ("#define BUMP\n" if quality >= 1 else "") + ("#define DUNGEON\n" if area["biome"] == "dungeon" else ""))
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("grass_a", _natural(pal["ga"]))
	mat.set_shader_parameter("grass_b", _natural(pal["gb"]))
	mat.set_shader_parameter("dirt", pal["dirt"])
	mat.set_shader_parameter("rock", pal["rock"])
	mat.set_shader_parameter("sand", pal["sand"])
	mat.set_shader_parameter("snow", Color(0.86, 0.89, 0.95))
	mat.set_shader_parameter("noise_tex", _noise_texture(0.02, 7))
	mat.set_shader_parameter("paved_on", 1.0 if town else 0.0)
	var ground: String = "forest" if area["biome"] in ["forest", "ruins", "lair"] or area_id == "SYLVARIA" else "grass"
	mat.set_shader_parameter("grass_t", Surf.tex(ground + "_c"))
	mat.set_shader_parameter("dirt_t", Surf.tex("dirt_c"))
	mat.set_shader_parameter("rock_t", Surf.tex("rock_c"))
	mat.set_shader_parameter("sand_t", Surf.tex("sand_c"))
	ground = str(pal.get("ground", ground))
	var pave: String = "flag" if area["biome"] == "dungeon" else "cobble"
	mat.set_shader_parameter("pave_t", Surf.tex(pave + "_c"))
	mat.set_shader_parameter("pave_n", Surf.tex(pave + "_n"))
	mat.set_shader_parameter("rock_n", Surf.tex("rock_n"))
	mat.set_shader_parameter("dirt_n", Surf.tex("dirt_n"))
	if town:
		var cb: Color = town.cobble()
		mat.set_shader_parameter("cobble", Color(cb.r * 0.68, cb.g * 0.68, cb.b * 0.68))
	return mat

const TERRAIN_SHADER := """
shader_type spatial;
//DEFS
uniform vec3 grass_a : source_color;
uniform vec3 grass_b : source_color;
uniform vec3 dirt : source_color;
uniform vec3 rock : source_color;
uniform vec3 sand : source_color;
uniform vec3 snow : source_color;
uniform float paved_on = 0.0;
uniform vec3 cobble : source_color = vec3(0.6, 0.58, 0.52);
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform sampler2D grass_t : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D dirt_t : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D rock_t : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D sand_t : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D pave_t : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D pave_n : repeat_enable, filter_linear_mipmap;
uniform sampler2D rock_n : repeat_enable, filter_linear_mipmap;
uniform sampler2D dirt_n : repeat_enable, filter_linear_mipmap;
varying vec3 wpos;
varying vec3 wnorm;
vec3 tx(sampler2D t, vec2 uv) {
	vec3 c = texture(t, uv).rgb / 0.6;
	return c * c;
}
void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wnorm = normalize((MODEL_MATRIX * vec4(NORMAL, 0.0)).xyz);
}
void fragment() {
	vec2 p = wpos.xz;
	vec3 n = normalize(wnorm);
	vec3 bump = vec3(0.0);
#ifdef DUNGEON
	float n2 = texture(noise_tex, p * 0.03).r;
	vec3 col = vec3(0.46, 0.43, 0.40) * tx(pave_t, p / 4.2) * (0.6 + 0.7 * n2);
	float wet = smoothstep(0.52, 0.66, n2);
	ROUGHNESS = mix(0.9, 0.35, wet);
	SPECULAR = 0.4;
#ifdef BUMP
	vec3 pn = texture(pave_n, p / 4.2).xyz * 2.0 - 1.0;
	bump = vec3(pn.x, 0.0, pn.y);
#endif
#else
	float n1 = texture(noise_tex, p * 0.006).r;
	float n2 = texture(noise_tex, p * 0.05).r;
	vec3 g = mix(grass_a, grass_b, smoothstep(0.3, 0.7, n1 * 0.6 + n2 * 0.4));
	// dua skala tekstur supaya pengulangan tidak terlihat dari jauh
	vec2 far_uv = vec2(p.x * 0.83 + p.y * 0.55, p.y * 0.83 - p.x * 0.55) / 19.0;
	vec3 gt = tx(grass_t, p / 3.4) * 0.6 + tx(grass_t, far_uv) * 0.4;
	vec3 col = g * gt * (0.72 + 0.5 * n2);
	vec3 dt = tx(dirt_t, p / 3.0);
	// tanah gundul di sela rumput
	col = mix(col, dirt * 0.62 * dt, smoothstep(0.64, 0.8, n2 + (gt.g - 1.0) * 0.12) * 0.55 * (1.0 - paved_on * 0.6));
	float slope = 1.0 - n.y;
	float pave = 0.0;
	if (paved_on > 0.5) {
		pave = smoothstep(0.35, 0.6, COLOR.r + (gt.g - 1.0) * 0.12);
		vec3 pc = cobble * tx(pave_t, p / 3.2) * (0.72 + 0.5 * n2);
		pc = mix(pc, g * 0.7, smoothstep(0.68, 0.82, n2) * 0.35);
		col = mix(col, pc, pave);
	} else {
		pave = smoothstep(0.25, 0.6, COLOR.r + (n2 - 0.5) * 0.5);
		col = mix(col, dirt * 0.78 * dt * (0.75 + 0.45 * n2), pave);
	}
	float rk = smoothstep(0.2, 0.36, slope + (n2 - 0.5) * 0.16) * (1.0 - pave * paved_on);
	vec2 ruv = (slope < 0.3 ? p : (abs(n.x) > abs(n.z) ? wpos.zy : wpos.xy)) / 7.0;
	vec3 rc = rock * 0.8 * tx(rock_t, ruv) * (0.7 + 0.55 * n2);
	col = mix(col, rc, rk);
	float sd = clamp(COLOR.b * 1.2 + (n2 - 0.5) * 0.4, 0.0, 1.0) * (1.0 - pave * paved_on);
	col = mix(col, sand * 0.82 * tx(sand_t, p / 4.0), sd);
	float sn = smoothstep(0.35, 0.6, COLOR.g + (n2 - 0.5) * 0.4) * smoothstep(0.62, 0.35, slope);
	col = mix(col, snow * (0.9 + 0.15 * n2), sn);
	ROUGHNESS = 0.93;
	SPECULAR = 0.2;
#ifdef BUMP
	vec3 rn = texture(rock_n, ruv).xyz * 2.0 - 1.0;
	vec3 dn = paved_on > 0.5 ? texture(pave_n, p / 3.2).xyz * 2.0 - 1.0 : texture(dirt_n, p / 3.0).xyz * 2.0 - 1.0;
	bump = vec3(dn.x, 0.0, dn.y) * pave * (1.0 - rk) + vec3(rn.x, rn.y * 0.4, rn.y) * rk;
	bump *= 1.0 - sn * 0.7;
#endif
#endif
	ALBEDO = col;
	NORMAL = normalize((VIEW_MATRIX * vec4(normalize(n + bump * 0.9), 0.0)).xyz);
}
"""

# ---------------------------------------------------------------------------
# Air
# ---------------------------------------------------------------------------

const WATER_SHADER := """
shader_type spatial;
render_mode blend_mix, cull_disabled, depth_draw_opaque;
uniform vec3 deep : source_color = vec3(0.03, 0.15, 0.22);
uniform vec3 shallow : source_color = vec3(0.12, 0.36, 0.40);
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
varying vec3 wpos;
void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	VERTEX.y += sin(TIME * 1.2 + wpos.x * 0.3) * 0.04 + cos(TIME * 0.9 + wpos.z * 0.25) * 0.04;
}
void fragment() {
	vec2 uv1 = wpos.xz * 0.05 + vec2(TIME * 0.02, TIME * 0.013);
	vec2 uv2 = wpos.xz * 0.08 - vec2(TIME * 0.017, -TIME * 0.021);
	float n = texture(noise_tex, uv1).r * 0.5 + texture(noise_tex, uv2).r * 0.5;
	float e = 0.006;
	float nx = texture(noise_tex, uv1 + vec2(e, 0.0)).r * 0.5 + texture(noise_tex, uv2 + vec2(e, 0.0)).r * 0.5;
	float nz = texture(noise_tex, uv1 + vec2(0.0, e)).r * 0.5 + texture(noise_tex, uv2 + vec2(0.0, e)).r * 0.5;
	vec3 nrm = normalize(vec3((n - nx) * 5.0, 1.0, (n - nz) * 5.0));
	NORMAL = (VIEW_MATRIX * vec4(nrm, 0.0)).xyz;
	float fb = 1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0);
	float fres = fb * fb * fb;
	ALBEDO = mix(deep, shallow, n * 0.6);
	ALPHA = mix(0.72, 0.95, fres);
	METALLIC = 0.0;
	ROUGHNESS = 0.04;
	SPECULAR = 0.9;
	EMISSION = vec3(1.0) * smoothstep(0.74, 0.82, n) * 0.12;
}
"""

const LAVA_SHADER := """
shader_type spatial;
render_mode cull_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
varying vec3 wpos;
void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	VERTEX.y += sin(TIME * 0.6 + wpos.x * 0.2) * 0.05;
}
void fragment() {
	vec2 uv = wpos.xz * 0.045 + vec2(TIME * 0.004, TIME * 0.016);
	float a = texture(noise_tex, uv).r;
	float b = texture(noise_tex, uv * 2.7 + a * 0.12).r;
	float crust = smoothstep(0.42, 0.60, a * 0.6 + b * 0.4);
	vec3 hot = mix(vec3(1.0, 0.18, 0.02), vec3(1.0, 0.72, 0.20), smoothstep(0.50, 0.28, a * 0.6 + b * 0.4));
	ALBEDO = mix(vec3(0.02), vec3(0.07, 0.05, 0.05), crust);
	EMISSION = hot * (1.0 - crust * 0.94) * (1.35 + 0.15 * sin(TIME * 1.3 + a * 9.0));
	ROUGHNESS = 0.85;
}
"""

func _is_lava() -> bool:
	return (town != null and town.lava) or str(area.get("biome", "")) in ["lava", "caldera"]

func _build_town_water() -> void:
	for wr in town.waters:
		var r: Rect2 = wr[0]
		var pm := PlaneMesh.new()
		pm.size = r.size
		pm.subdivide_width = clampi(int(r.size.x / 6.0), 2, 40)
		pm.subdivide_depth = clampi(int(r.size.y / 6.0), 2, 40)
		var sh := Shader.new()
		sh.code = LAVA_SHADER if _is_lava() else WATER_SHADER
		var mat := ShaderMaterial.new()
		mat.shader = sh
		mat.set_shader_parameter("noise_tex", _noise_texture(0.03, 11))
		pm.material = mat
		var mi := MeshInstance3D.new()
		mi.mesh = pm
		mi.position = Vector3(r.get_center().x, float(wr[1]), r.get_center().y)
		mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		add_child(mi)

## Laut lepas di luar peta Pelabuhan Hujung Galuh.
func _build_open_sea() -> void:
	var level := sea_level
	var best := 1.0 if town == null else 0.0
	for wr in (town.waters if town else []):
		if (wr[0] as Rect2).get_area() > best:
			best = (wr[0] as Rect2).get_area()
			level = float(wr[1])
	if best <= 0.0:
		return
	var pm := PlaneMesh.new()
	pm.size = Vector2(700.0, H + 700.0)
	var sh := Shader.new()
	sh.code = LAVA_SHADER if _is_lava() else WATER_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("noise_tex", _noise_texture(0.03, 11))
	pm.material = mat
	var mi := MeshInstance3D.new()
	mi.mesh = pm
	mi.position = Vector3(W * 0.5 + 350.0 - 2.0, level - 0.12, 0)
	if area_id != "PORT":
		pm.size = Vector2(3000.0, 3000.0)
		mi.position = Vector3(0, level - 0.12, 0)
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(mi)

func _build_water() -> void:
	if pond.is_empty():
		return
	var pm := PlaneMesh.new()
	pm.size = Vector2(pond["rx"] * 2.6, pond["rz"] * 2.6)
	pm.subdivide_width = 24
	pm.subdivide_depth = 24
	var sh := Shader.new()
	sh.code = LAVA_SHADER if _is_lava() else WATER_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("noise_tex", _noise_texture(0.03, 11))
	if area["biome"] == "hive":
		mat.set_shader_parameter("deep", Color(0.55, 0.32, 0.04))
		mat.set_shader_parameter("shallow", Color(0.95, 0.68, 0.18))
	var wp := _palette()
	if wp.has("deep"):
		mat.set_shader_parameter("deep", wp["deep"])
		mat.set_shader_parameter("shallow", wp["shallow"])
	pm.material = mat
	var mi := MeshInstance3D.new()
	mi.mesh = pm
	mi.position = Vector3(pond["c"].x, water_level, pond["c"].y)
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(mi)

# ---------------------------------------------------------------------------
# Aset KayKit
# ---------------------------------------------------------------------------

func _scene(path: String) -> PackedScene:
	if _scene_cache.has(path):
		return _scene_cache[path]
	var ps: PackedScene = null
	if ResourceLoader.exists(path):
		ps = load(path)
	_scene_cache[path] = ps
	return ps

## Bagian mesh di dalam scene glTF: [[Mesh, Transform3D relatif], ...]
func _mesh_parts(path: String) -> Array:
	var key := path + "#parts"
	if _scene_cache.has(key):
		return _scene_cache[key]
	var parts := []
	var ps := _scene(path)
	if ps:
		var inst := ps.instantiate()
		_collect_meshes(inst, Transform3D.IDENTITY, parts)
		inst.free()
	_scene_cache[key] = parts
	return parts

func _collect_meshes(n: Node, xf: Transform3D, out: Array) -> void:
	var t := xf
	if n is Node3D:
		t = xf * (n as Node3D).transform
	if n is MeshInstance3D and (n as MeshInstance3D).mesh:
		out.append([(n as MeshInstance3D).mesh, t])
	for c in n.get_children():
		_collect_meshes(c, t, out)

## Banyak salinan satu model dalam satu draw (MultiMesh per bagian mesh).
func _multi(path: String, xforms: Array, shadows := true) -> void:
	if xforms.is_empty():
		return
	for part in _mesh_parts(path):
		var mm := MultiMesh.new()
		mm.transform_format = MultiMesh.TRANSFORM_3D
		mm.mesh = part[0]
		mm.instance_count = xforms.size()
		for i in xforms.size():
			mm.set_instance_transform(i, (xforms[i] as Transform3D) * (part[1] as Transform3D))
		var mmi := MultiMeshInstance3D.new()
		mmi.multimesh = mm
		mmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if shadows and quality >= 1 else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		add_child(mmi)

## Satu model (bangunan / landmark) di posisi dunia, berdiri di tanah, plus tabrakan lingkaran.
func place(path: String, x: float, z: float, scale_v: float, rot_y: float = 0.0, solid_r: float = -1.0, sink: float = 0.0) -> Node3D:
	var ps := _scene(path)
	if ps == null:
		return null
	var n: Node3D = ps.instantiate()
	n.position = Vector3(x, height_at(x, z) - sink, z)
	n.rotation.y = rot_y
	n.scale = Vector3.ONE * scale_v
	if path.begins_with(B):
		Surf.apply_kit(n, kit_tint)
	add_child(n)
	_seat(n, path, x, z, scale_v, rot_y)
	if solid_r > 0.0:
		n.set_meta("solid", true)
		var bb := AABB()
		var first := true
		for pt in _mesh_parts(path):
			var pb: AABB = (pt[1] as Transform3D) * (pt[0] as Mesh).get_aabb()
			bb = pb if first else bb.merge(pb)
			first = false
		var hf := Vector2(bb.size.x, bb.size.z) * 0.5 * scale_v
		if first or solid_r < 2.5 or maxf(hf.x, hf.y) > solid_r * 1.8:
			add_solid([Vector2(x, z), solid_r])
		else:
			var o := Basis(Vector3.UP, rot_y) * (bb.get_center() * scale_v)
			hf *= 0.94
			add_solid([Vector2(x + o.x, z + o.z), hf.length(), hf, rot_y])
	return n

## Dudukkan benda di tanah miring: perkakas kecil rebah mengikuti lereng, bangunan mendapat pondasi batu di sisi yang rendah.
func _seat(n: Node3D, path: String, x: float, z: float, s: float, rot: float) -> void:
	var hf := Vector2.ZERO
	for pt in _mesh_parts(path):
		var bb: AABB = (pt[1] as Transform3D) * (pt[0] as Mesh).get_aabb()
		hf = hf.max(Vector2(maxf(absf(bb.position.x), absf(bb.end.x)), maxf(absf(bb.position.z), absf(bb.end.z))) * s)
	if hf.x < 0.05 or hf.x > 14.0:
		return
	var b := Basis(Vector3.UP, rot)
	var h := []
	for q in [Vector2(-1, -1), Vector2(1, -1), Vector2(1, 1), Vector2(-1, 1)]:
		var o := b * Vector3(q.x * hf.x, 0, q.y * hf.y)
		h.append(height_at(x + o.x, z + o.z))
	var lo: float = h.min()
	var y := height_at(x, z)
	if maxf(hf.x, hf.y) < 2.2:
		if town != null or path.begins_with(B):
			return
		var ux := (b * Vector3(hf.x * 2.0, (h[1] + h[2] - h[0] - h[3]) * 0.5, 0)).normalized()
		var uz := (b * Vector3(0, (h[2] + h[3] - h[0] - h[1]) * 0.5, hf.y * 2.0)).normalized()
		var up := uz.cross(ux).normalized().slerp(Vector3.UP, 0.25).normalized()
		ux = (ux - up * ux.dot(up)).normalized()
		n.basis = Basis(ux, up, ux.cross(up)).scaled_local(Vector3.ONE * s)
		n.position.y = minf(n.position.y, (h[0] + h[1] + h[2] + h[3]) * 0.25) - 0.03
	elif path.begins_with(B) and lo < y - 0.12 and hf.x < 9.0:
		var t := y - lo + 0.5
		var bm := BoxMesh.new()
		bm.size = Vector3(hf.x * 1.86, t, hf.y * 1.86)
		var mi := MeshInstance3D.new()
		mi.mesh = bm
		mi.material_override = Surf.mat("fieldstone", Color(0.62, 0.60, 0.56))
		mi.position = Vector3(x, y - t * 0.5 + 0.02, z)
		mi.rotation.y = rot
		mi.set_meta("solid", true)
		add_child(mi)

func _xf(x: float, z: float, s: float, rot: float, sink := 0.0) -> Transform3D:
	var b := Basis(Vector3.UP, rot).scaled(Vector3(s, s, s))
	return Transform3D(b, Vector3(x, height_at(x, z) - sink, z))

func _free_spot(x: float, z: float, clearance: float) -> bool:
	if not walkable(x, z):
		return false
	if path_at(x, z) > 0.15:
		return false
	var p := Vector2(x, z)
	if p.distance_to(Vector2(hub.x, hub.z)) < 30.0:
		return false
	for g in gates:
		if p.distance_to(Vector2(g["pos"].x, g["pos"].z)) < 16.0:
			return false
	for zn in area["zones"]:
		if p.distance_to(Vector2((zn[1] - 0.5) * W, (zn[2] - 0.5) * H)) < 10.0:
			return false
	if normal_at(x, z).y < 0.82:
		return false
	return not blocked_by_solid(p, clearance)

# ---------------------------------------------------------------------------
# Alam: pohon, batu, semak, gunung latar, awan
# ---------------------------------------------------------------------------

const N := "res://assets/props/nature/"
const B := "res://assets/props/buildings/"
const PR := "res://assets/props/props/"

func _scatter_nature() -> void:
	var density: float = area["trees"]
	var by_kind := {}
	var count := int(260 * density)
	var forest := _detail
	var tries := 0
	var placed := 0
	while placed < count and tries < count * 8:
		tries += 1
		var x := rng.randf_range(-W * 0.5 + 20.0, W * 0.5 - 20.0)
		var z := rng.randf_range(-H * 0.5 + 20.0, H * 0.5 - 20.0)
		# hutan berkelompok
		if forest.get_noise_2d(x * 0.35, z * 0.35) < (0.05 if density < 1.0 else -0.35):
			continue
		if not _free_spot(x, z, 2.5):
			continue
		var kind := _tree_kind()
		var sc := rng.randf_range(0.9, 1.45)
		if not by_kind.has(kind):
			by_kind[kind] = []
		by_kind[kind].append(_xf(x, z, sc, rng.randf() * TAU, 0.15))
		add_solid([Vector2(x, z), 0.55 * sc])
		placed += 1
	for k in by_kind:
		Trees.multi(self, k, by_kind[k], quality >= 1)
	# Semak di tepi hutan
	var bushes := []
	for i in int(170 * clampf(density, 0.3, 1.3)):
		var x := rng.randf_range(-W * 0.5 + 16.0, W * 0.5 - 16.0)
		var z := rng.randf_range(-H * 0.5 + 16.0, H * 0.5 - 16.0)
		if forest.get_noise_2d(x * 0.35, z * 0.35) < -0.15 or not _free_spot(x, z, 1.0):
			continue
		bushes.append(_xf(x, z, rng.randf_range(0.7, 1.5), rng.randf() * TAU, 0.1))
	Trees.multi(self, "bush", [] if area["biome"] in ["snow", "mesa", "moon", "elfwood", "pearl", "storm", "reef", "wreck", "ash", "sulfur", "buried", "lava", "temples", "caldera", "sands", "clocks"] else bushes, false)
	# Batu besar, sering bergerombol
	var rocks := {"rock_a": [], "rock_b": [], "rock_c": [], "rock_s": []}
	var big := ["rock_a", "rock_b", "rock_c"]
	var rc := 80 if area["biome"] in ["highland", "hive", "lair", "ruins", "mesa", "crystal", "snow", "falls", "storm", "pearl", "ash", "sulfur", "lava", "caldera", "clocks"] else 40
	for i in rc:
		var x := rng.randf_range(-W * 0.5 + 16.0, W * 0.5 - 16.0)
		var z := rng.randf_range(-H * 0.5 + 16.0, H * 0.5 - 16.0)
		if not _free_spot(x, z, 2.5):
			continue
		var s := rng.randf_range(0.8, 2.6)
		rocks[big[rng.randi() % 3]].append(_xf(x, z, s, rng.randf() * TAU, 0.25 * s))
		add_solid([Vector2(x, z), s * 0.85])
		for k in rng.randi_range(1, 4):
			var a := rng.randf() * TAU
			var d := s + rng.randf_range(0.2, 1.6)
			var q := Vector2(x + cos(a) * d, z + sin(a) * d)
			if path_at(q.x, q.y) < 0.3:
				rocks["rock_s"].append(_xf(q.x, q.y, rng.randf_range(0.2, 0.55), rng.randf() * TAU, 0.05))
	_place_rocks(rocks)

func _place_rocks(rocks: Dictionary) -> void:
	var rk: Color = _palette()["rock"]
	var moss := 0.15 if area["biome"] in ["highland", "hive", "crystal"] else (0.9 if area["biome"] in ["forest", "giantwood", "marsh"] else (0.0 if area["biome"] in ["mesa", "snow", "steppe", "reef", "wreck", "pearl", "storm", "ash", "sulfur", "buried", "lava", "caldera"] else 0.55))
	# batu duduk di tanah: ikut titik terendah di sekelilingnya, dan sepertiga badannya terbenam
	for k in rocks:
		for i in (rocks[k] as Array).size():
			var xf: Transform3D = rocks[k][i]
			var s := xf.basis.get_scale().x
			var low := INF
			for a in 8:
				var q := Vector2.from_angle(a * TAU / 8.0) * s * 0.75
				low = minf(low, height_at(xf.origin.x + q.x, xf.origin.z + q.y))
			xf.origin.y = minf(xf.origin.y, low - s * (0.38 if k != "rock_s" else 0.2))
			rocks[k][i] = xf
		Trees.rocks(self, k, rocks[k], Color(rk.r * 1.1, rk.g * 1.1, rk.b * 1.1), moss, quality >= 1)

## Jenis pohon sesuai bioma (acak berbobot).
func _tree_kind() -> String:
	var r := rng.randf()
	if not Biomes.palette(area["biome"]).is_empty():
		return Biomes.tree_kind(area["biome"], r)
	match area["biome"]:
		"highland": return "pine" if r < 0.7 else "autumn"
		"ruins": return "dark" if r < 0.5 else ("oak" if r < 0.8 else "autumn")
		"forest": return "dark" if r < 0.4 else ("oak" if r < 0.7 else "pine")
		"hive": return "autumn" if r < 0.6 else "oak"
		"lair": return "pine" if r < 0.8 else "dark"
		"lake": return "oak" if r < 0.6 else ("birch" if r < 0.85 else "cherry")
	return "oak" if r < 0.7 else ("birch" if r < 0.9 else "pine")

## Peta kecil: gambar seluruh area (rumput berbayang bukit, jalan, air, pasir, bangunan, pohon, tembok).
func _make_minimap() -> void:
	var mw := 224
	var mh := maxi(32, int(mw * H / W))
	var img := Image.create(mw, mh, false, Image.FORMAT_RGBA8)
	var pal := _palette()
	var grass_a: Color = pal["ga"]
	var grass_b: Color = pal["gb"]
	var path_c: Color = town.cobble() if town else pal["dirt"]
	var sand_c: Color = pal["sand"]
	var rock_c: Color = pal["rock"]
	var water_c := Color(0.95, 0.40, 0.12) if _is_lava() else Color(0.22, 0.5, 0.82)
	var light := Vector3(-0.6, 0.8, -0.5).normalized()
	for py in mh:
		var z := (py + 0.5) / mh * H - H * 0.5
		for px in mw:
			var x := (px + 0.5) / mw * W - W * 0.5
			var c := grass_a.lerp(grass_b, clampf(_detail.get_noise_2d(x * 0.5, z * 0.5) * 0.8 + 0.5, 0.0, 1.0))
			var n := normal_at(x, z)
			if n.y < 0.78:
				c = c.lerp(rock_c, 0.7)
			if area["biome"] == "dungeon":
				c = Color(0.42, 0.4, 0.38)
			var sd := 0.0
			if town:
				sd = town.sand(x, z)
			if sd > 0.4:
				c = sand_c
			if path_at(x, z) > 0.4:
				c = path_c if not town else path_c.darkened(0.05)
			if in_water(x, z):
				c = water_c
			else:
				c = c * clampf(0.55 + n.dot(light) * 0.6, 0.5, 1.15)
			c.a = 0.82
			img.set_pixel(px, py, c)
	var sx := mw / W
	var sz := mh / H
	var roof := Color(0.3, 0.45, 0.68)
	if town:
		match area_id:
			"FORTRESS": roof = Color(0.3, 0.3, 0.34)
			"SYLVARIA": roof = Color(0.38, 0.5, 0.3)
			"PORT": roof = Color(0.72, 0.4, 0.3)
	for so in solid_circles:
		var p: Vector2 = so[0]
		var r: float = so[1]
		var cx := int((p.x + W * 0.5) * sx)
		var cy := int((p.y + H * 0.5) * sz)
		var rp := maxi(1, int(r * sx))
		var col := Color(0.12, 0.3, 0.12, 0.9) if r < 2.5 else roof
		if r >= 2.5:
			col.a = 0.95
		for dy in range(-rp, rp + 1):
			for dx in range(-rp, rp + 1):
				if (so.size() < 3 or so[2] == null) and dx * dx + dy * dy > rp * rp:
					continue
				if so.size() > 2 and so[2] != null and solid_push(so, p + Vector2(dx / sx, dy / sz), 0.0) == p + Vector2(dx / sx, dy / sz):
					continue
				var qx := cx + dx
				var qy := cy + dy
				if qx >= 0 and qy >= 0 and qx < mw and qy < mh:
					img.set_pixel(qx, qy, col)
	for wr in dungeon_walls:
		var rr: Rect2 = wr
		var x0 := clampi(int((rr.position.x + W * 0.5) * sx), 0, mw - 1)
		var x1 := clampi(int((rr.end.x + W * 0.5) * sx), 0, mw - 1)
		var y0 := clampi(int((rr.position.y + H * 0.5) * sz), 0, mh - 1)
		var y1 := clampi(int((rr.end.y + H * 0.5) * sz), 0, mh - 1)
		for yy in range(y0, y1 + 1):
			for xx in range(x0, x1 + 1):
				img.set_pixel(xx, yy, Color(0.86, 0.82, 0.72, 0.95))
	minimap_tex = ImageTexture.create_from_image(img)

func on_bridge(x: float, z: float) -> bool:
	if not deck.is_empty() and (deck["rect"] as Rect2).grow(0.8).has_point(Vector2(x, z)):
		return true
	if town == null:
		return false
	var p := Vector2(x, z)
	for br in town.bridges:
		if (br[0] as Rect2).grow(0.8).has_point(p):
			return true
	return false

## Orang, monster, dan tunggangan yang tidak boleh ditembus; diisi main.gd tiap frame: [Vector2, jari-jari, Node].
var bodies: Array = []

func push_dynamic(p: Vector2, radius: float, me: Node = null) -> Vector2:
	var out := p
	for b in bodies:
		if b[2] == me:
			continue
		var d := out.distance_to(b[0])
		var minr: float = radius + b[1]
		if d < minr and d > 0.001:
			out = b[0] + (out - b[0]) / d * minr
	return out

## Pegunungan di luar peta: jaring kasar bersambung dari tepi peta dengan punggung gunung bersalju,
## hutan cemara di lereng bawah, dan kubah awan yang bergerak.
func _build_backdrop() -> void:
	var step := 12.0
	var reach := 264.0
	var x0 := -W * 0.5 - reach
	var z0 := -H * 0.5 - reach
	var cx := int((W + reach * 2.0) / step) + 1
	var cz := int((H + reach * 2.0) / step) + 1
	var ridge := FastNoiseLite.new()
	ridge.seed = hash(area_id) & 0xfff
	ridge.noise_type = FastNoiseLite.TYPE_SIMPLEX_SMOOTH
	ridge.fractal_type = FastNoiseLite.FRACTAL_RIDGED
	ridge.fractal_octaves = 4
	ridge.frequency = 0.0055
	var tall := 1.0
	match area["biome"]:
		"meadow", "lake": tall = 0.75
		"highland", "lair", "snow", "crystal": tall = 1.3
		"steppe", "moon", "marsh": tall = 0.75
	var hs := PackedFloat32Array()
	hs.resize(cx * cz)
	var sea := area_id == "PORT"
	for iz in cz:
		for ix in cx:
			var x := x0 + ix * step
			var z := z0 + iz * step
			var qx := clampf(x, -W * 0.5 + 1.0, W * 0.5 - 1.0)
			var qz := clampf(z, -H * 0.5 + 1.0, H * 0.5 - 1.0)
			var d := Vector2(x - qx, z - qz).length()
			var h := height_at(qx, qz) - (1.2 if d < 0.5 else 0.0)
			if d > 0.5:
				var s := smoothstep(0.0, 130.0, d)
				var m := (12.0 + (ridge.get_noise_2d(x, z) * 0.5 + 0.5) * 78.0 * smoothstep(30.0, 200.0, d)) * tall
				h = lerpf(h, m, s)
			if sea and x > W * 0.5 - 60.0:
				h = minf(h, lerpf(h, -8.0, clampf((x - W * 0.5 + 60.0) / 50.0, 0.0, 1.0)))
			if (town and town.sea_all) or sea_level > -900.0:
				# laut di semua sisi, hanya beberapa pulau karang di kejauhan
				h = -12.0
				if d > 90.0:
					h += maxf(0.0, ridge.get_noise_2d(x * 1.4, z * 1.4) - 0.1) * 95.0 * smoothstep(90.0, 170.0, d) * (1.0 - smoothstep(200.0, 255.0, d))
			hs[iz * cx + ix] = h
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var remap := {}
	var pines := []
	var snow_h: float = {"lair": 34.0, "snow": -40.0, "mesa": 900.0, "marsh": 900.0, "web": 900.0, "elfwood": 900.0, "steppe": 80.0, "reef": 900.0, "lagoon": 900.0, "mangrove": 900.0, "wreck": 900.0, "pearl": 900.0, "storm": 900.0, "ash": 900.0, "sulfur": 900.0, "buried": 900.0, "lava": 900.0, "temples": 900.0, "caldera": 900.0, "sundial": 60.0, "gearwood": 900.0, "kamandanu": 60.0, "sands": 900.0, "library": 900.0, "clocks": 40.0}.get(area["biome"], 58.0)
	if town and (town.sea_all or town.bare or (Village.has(area_id) and area_id != "KUDADU")):
		snow_h = 900.0
	var add := func(ix: int, iz: int) -> int:
		var k := iz * cx + ix
		if not remap.has(k):
			var h := hs[k]
			var hl := hs[k - 1] if ix > 0 else h
			var hr := hs[k + 1] if ix < cx - 1 else h
			var hd := hs[k - cx] if iz > 0 else h
			var hu := hs[k + cx] if iz < cz - 1 else h
			st.set_normal(Vector3(hl - hr, 2.0 * step, hd - hu).normalized())
			st.set_color(Color(0, clampf((h - snow_h) / 26.0, 0.0, 1.0), 0))
			st.add_vertex(Vector3(x0 + ix * step, h, z0 + iz * step))
			remap[k] = remap.size()
		return remap[k]
	for iz in cz - 1:
		for ix in cx - 1:
			var x := x0 + ix * step
			var z := z0 + iz * step
			if x >= -W * 0.5 and x + step <= W * 0.5 and z >= -H * 0.5 and z + step <= H * 0.5:
				continue
			var a: int = add.call(ix, iz)
			var b: int = add.call(ix + 1, iz)
			var c: int = add.call(ix, iz + 1)
			var d: int = add.call(ix + 1, iz + 1)
			for v in [a, b, c, b, d, c]:
				st.add_index(v)
			var h := hs[iz * cx + ix]
			var out := maxf(absf(x) - W * 0.5, absf(z) - H * 0.5)
			if h > 2.0 and h < 46.0 and out > 4.0 and out < 170.0 and rng.randf() < 0.34:
				for j in 2:
					var fx := rng.randf()
					var fz := rng.randf()
					var hy := lerpf(lerpf(h, hs[iz * cx + ix + 1], fx), lerpf(hs[(iz + 1) * cx + ix], hs[(iz + 1) * cx + ix + 1], fx), fz)
					var s := rng.randf_range(1.2, 2.2)
					pines.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU).scaled(Vector3(s, s, s)), Vector3(x + fx * step, hy - 0.8, z + fz * step)))
	var mi := MeshInstance3D.new()
	mi.mesh = st.commit()
	mi.name = "Mountains"
	mi.material_override = _ground_mat
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(mi)
	if area["biome"] in ["mesa", "pearl", "storm", "ash", "sulfur", "buried", "lava", "temples", "caldera", "sands"] or (town and town.bare):
		pines.clear()
	Trees.far_only(self, {"hive": "autumn", "reef": "oak", "lagoon": "oak", "mangrove": "dark", "steppe": "autumn", "snow": "snowpine", "elfwood": "violet", "moon": "silver", "web": "dark"}.get(area["biome"], "pine"), pines)
	_build_clouds()

const CLOUD_SHADER := """
shader_type spatial;
render_mode unshaded, cull_disabled, depth_draw_never, fog_disabled, shadows_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 lit : source_color = vec3(1.0);
uniform vec3 shade : source_color = vec3(0.6, 0.66, 0.76);
uniform float cover = 0.5;
varying vec3 dir;
void vertex() {
	dir = normalize(VERTEX);
}
float fbm(vec2 p) {
	return texture(noise_tex, p).r * 0.62 + texture(noise_tex, p * 3.1 + 0.37).r * 0.26 + texture(noise_tex, p * 8.7 + 0.11).r * 0.12;
}
void fragment() {
	vec3 d = normalize(dir);
	vec2 uv = d.xz / (d.y + 0.16) * 0.085 + vec2(TIME * 0.0009, TIME * 0.0004);
	float n = fbm(uv);
	float a = smoothstep(cover, cover + 0.17, n);
	float toward = fbm(uv + vec2(0.012, -0.016));
	float light = clamp(0.62 + (n - toward) * 5.0 - (n - cover) * 0.9, 0.0, 1.0);
	ALBEDO = mix(shade, lit, light) * 1.7;
	ALPHA = a * smoothstep(0.03, 0.2, d.y) * 0.93;
}
"""

func _build_clouds() -> void:
	var pal := _palette()
	var sm := SphereMesh.new()
	sm.radius = 1.0
	sm.height = 1.0
	sm.is_hemisphere = true
	sm.radial_segments = 24
	sm.rings = 8
	var sh := Shader.new()
	sh.code = CLOUD_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.render_priority = -10
	mat.set_shader_parameter("noise_tex", _noise_texture(0.012, 21))
	mat.set_shader_parameter("lit", (pal["hor"] as Color).lerp(pal["sun"], 0.12).lightened(0.08) if pal.has("night") or float(pal.get("sune", 1.5)) < 1.0 else Color(1, 1, 1).lerp(pal["sun"], 0.5))
	mat.set_shader_parameter("shade", (pal["top"] as Color).lerp(pal["hor"], 0.65).darkened(0.12))
	mat.set_shader_parameter("cover", 0.44 if area["biome"] in ["ruins", "lair", "forest"] or area_id == "FORTRESS" else 0.52)
	sm.material = mat
	var mi := MeshInstance3D.new()
	mi.mesh = sm
	mi.name = "Clouds"
	mi.scale = Vector3.ONE * 700.0
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(mi)

func _process(delta: float) -> void:
	if _spin:
		_spin.rotate_y(0.8 * get_process_delta_time())
	if _weather:
		var vc := get_viewport().get_camera_3d()
		if vc:
			if area["biome"] == "storm":
				Biomes.storm_tick(self, delta)
			_weather.position = vc.global_position - vc.global_transform.basis.z * 10.0 + Vector3(0, _weather_y, 0)
	_nav_fill(3)
	if town:
		town.update(delta)
	var cl := get_node_or_null("Clouds") as Node3D
	var cam := get_viewport().get_camera_3d()
	if cl and cam:
		cl.global_position = cam.global_position - Vector3(0, 40.0, 0)

# ---------------------------------------------------------------------------
# Landmark per area
# ---------------------------------------------------------------------------

## Rumah bertekstur di area liar, memakai pembuat rumah kota.
func _cottages(style: String, list: Array) -> void:
	var t: RefCounted = TownScript.new(self, style)
	t.call("_units")
	for q in list:
		t.call("big_house", q[0], q[1], q[2], Color(1, 1, 1), q[3])
	t.call("_flush")

func _zone_pos(i: int) -> Vector3:
	var z: Array = area["zones"][i]
	var x: float = (z[1] - 0.5) * W
	var zz: float = (z[2] - 0.5) * H
	return Vector3(x, height_at(x, zz), zz)

func _toon(c: Color, rough := 0.85) -> Material:
	var kind := Surf.guess("box", c)
	if kind != "":
		return Surf.mat(kind, c)
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	m.rim_enabled = true
	m.rim = 0.25
	return m

## Dermaga lurus dari tepi selatan danau di garis x. Tepi dicari dari tinggi tanah, jadi selalu menyambung ke daratan.
func _lake_pier(x: float) -> void:
	var pc: Vector2 = pond["c"]
	var z: float = pc.y
	var shore := z
	while z < pc.y + float(pond["rz"]) * 1.4:
		z += 0.5
		if height_at(x, z) > water_level + 0.12:
			shore = z
			break
	var land := shore + 3.5
	var far := shore - 27.0
	var y := water_level + 0.75
	var y0 := height_at(x, land) + 0.04
	var hw := 2.4
	var n := int(ceil((land - far) / 0.6))
	deck = {"rect": Rect2(x - hw, far, hw * 2.0, land - far), "y": y, "y0": y0, "land": land}
	# rumput tidak tumbuh di lantai dermaga
	for iz in range(int((far - 1.0 + H * 0.5) / RES), int((land + 1.0 + H * 0.5) / RES) + 2):
		for ix in range(int((x - hw - 1.0 + W * 0.5) / RES), int((x + hw + 1.0 + W * 0.5) / RES) + 2):
			path_mask[clampi(iz, 0, nz - 1) * nx + clampi(ix, 0, nx - 1)] = 1.0
	var t := _town_kit()
	var wood := Color(0.52, 0.36, 0.22)
	t.set("skin", "woodv")
	for i in n:
		var pz := land - (i + 0.5) * 0.6
		t.call("box", Vector3(x, height_at(x, pz) - 0.12, pz), Vector3(hw * 2.0, 0.12, 0.54), wood.lightened(0.05 * (i % 3)))
	for e in [-1.0, 1.0]:
		var px: float = x + e * (hw - 0.12)
		t.call("box", Vector3(px, y - 0.36, (shore + far) * 0.5), Vector3(0.22, 0.24, shore - far), wood.darkened(0.2))
		var k := 0
		var pz := shore - 0.6
		while pz > far:
			var bed := height_raw(px, pz)
			t.call("cyl", Vector3(px, bed - 0.8, pz), 0.17, y - bed + 1.9, wood.darkened(0.12))
			solid_pile(Vector2(px, pz))
			if pz - 5.0 > far:
				for d in [0.45, 0.85]:
					t.call("box", Vector3(px, y + d, pz - 2.5), Vector3(0.07, 0.07, 5.0), Color(0.80, 0.70, 0.50))
			pz -= 5.0
			k += 1
	t.set("skin", "")
	Biomes._done(self, t)

func height_raw(x: float, z: float) -> float:
	var d := deck
	deck = {}
	var h := height_at(x, z)
	deck = d
	return h

func solid_pile(p: Vector2) -> void:
	add_solid([p, 0.2], false)

func _town_kit() -> RefCounted:
	return Biomes._town(self)

func _prim(mesh: PrimitiveMesh, mat: Material, pos: Vector3, rot := Vector3.ZERO, sc := Vector3.ONE) -> MeshInstance3D:
	mesh.material = mat
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.position = pos
	mi.rotation = rot
	mi.scale = sc
	add_child(mi)
	return mi

func _build_landmarks() -> void:
	var h := hub
	Biomes.landmarks(self)
	match area["biome"]:
		"meadow":
			# Desa kecil berkincir di dekat kolam (seperti padang Perfect World)
			var c: Vector2 = pond["c"] if not pond.is_empty() else Vector2(h.x + 60.0, h.z - 40.0)
			place(B + "building_watermill_blue.gltf", c.x - pond.get("rx", 30.0) - 6.0, c.y, KS * 1.4, PI * 0.5, 7.0)
			place(B + "building_windmill_blue.gltf", h.x - 55.0, h.z - 35.0, KS * 1.6, 0.4, 7.0)
			var homes := []
			for i in 4:
				homes.append([h.x + 38.0 + i * 14.0, h.z + 24.0 + (i % 2) * 12.0, PI + rng.randf_range(-0.5, 0.5), [4, 5, 0, 4][i]])
			_cottages("TOWN", homes)
			place(B + "building_grain.gltf", h.x + 40.0, h.z - 18.0, KS, 0.0, 4.0)
			place(B + "building_well_blue.gltf", h.x + 8.0, h.z + 10.0, KS * 0.8, 0.0, 1.8)
			for i in 6:
				place(PR + ("crate_A_big.gltf" if i % 2 == 0 else "barrel.gltf"), h.x + 30.0 + i * 3.0, h.z + 34.0, KS * 0.6, rng.randf() * TAU)
			place(PR + "wheelbarrow.gltf", h.x + 52.0, h.z + 30.0, KS * 0.7, 0.8)
		"lake":
			var c: Vector2 = pond["c"]
			# Dermaga kayu: pangkalnya di darat, ujungnya masuk ke danau, bisa dipijak
			var dz: float = c.y + pond["rz"] * 0.85
			_lake_pier(c.x - 14.0)
			place(B + "building_tavern_blue.gltf", c.x - 26.0, dz + 14.0, KS * 1.2, PI, 6.0)
			_cottages("PORT", [[c.x - 6.0, dz + 18.0, PI, 5], [c.x + 8.0, dz + 22.0, PI - 0.3, 4]])
			place(B + "building_tower_A_blue.gltf", c.x + pond["rx"] * 0.9, c.y - pond["rz"] * 0.9, KS * 1.3, 0.0, 4.0)
		"highland":
			var z := _zone_pos(2)
			place(B + "building_mine_blue.gltf", z.x + 14.0, z.z - 16.0, KS * 1.6, 0.6, 8.0)
			place(B + "building_lumbermill_blue.gltf", h.x - 30.0, h.z + 18.0, KS * 1.2, 0.0, 6.0)
			# Rel tambang
			var rail := _toon(Color(0.35, 0.3, 0.28), 0.6)
			for i in 14:
				var rx := z.x + 6.0 - i * 4.0
				var rz := z.z - 8.0 + i * 2.2
				_prim(BoxMesh.new(), rail, Vector3(rx, height_at(rx, rz) + 0.1, rz), Vector3(0, 0.5, 0), Vector3(3.0, 0.15, 0.4))
			for i in 8:
				var a := i * TAU / 8.0
				_place_rocks({["rock_a", "rock_b", "rock_c"][i % 3]: [_xf(z.x + cos(a) * 24.0, z.z + sin(a) * 18.0, 3.0, a, 0.6)]})
				add_solid([Vector2(z.x + cos(a) * 24.0, z.z + sin(a) * 18.0), 2.6])
		"ruins":
			# Pilar runtuh, kuil hancur, kristal ungu
			var stone := _toon(Color(0.78, 0.76, 0.82))
			var crystal := StandardMaterial3D.new()
			crystal.albedo_color = Color(0.7, 0.45, 1.0, 0.85)
			crystal.emission_enabled = true
			crystal.emission = Color(0.6, 0.3, 1.0)
			crystal.emission_energy_multiplier = 1.4
			crystal.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
			crystal.roughness = 0.15
			var z0 := _zone_pos(0)
			for i in 12:
				var a := i * TAU / 12.0
				var px := z0.x + cos(a) * 22.0
				var pz := z0.z + sin(a) * 16.0
				var ph := rng.randf_range(3.0, 10.0) if i % 3 != 0 else 12.0
				var cm := CylinderMesh.new()
				cm.top_radius = 0.9; cm.bottom_radius = 1.1; cm.height = ph
				_prim(cm, stone, Vector3(px, height_at(px, pz) + ph * 0.5, pz))
				add_solid([Vector2(px, pz), 1.3])
			var z2 := _zone_pos(2)
			place(B + "building_destroyed.gltf", z2.x, z2.z - 14.0, KS * 2.0, 0.3, 8.0)
			place(B + "building_castle_blue.gltf", z2.x - 28.0, z2.z - 26.0, KS * 0.9, 0.8, 8.0, 1.5)
			for i in 26:
				var x := rng.randf_range(-W * 0.4, W * 0.4)
				var zz := rng.randf_range(-H * 0.4, H * 0.4)
				if not _free_spot(x, zz, 1.0):
					continue
				var pm := PrismMesh.new()
				pm.size = Vector3(1.2, rng.randf_range(2.0, 5.0), 1.2)
				_prim(pm, crystal, Vector3(x, height_at(x, zz) + pm.size.y * 0.45, zz), Vector3(rng.randf_range(-0.3, 0.3), rng.randf() * TAU, rng.randf_range(-0.3, 0.3)))
		"forest":
			# Pohon Tua raksasa di tengah hutan
			Trees.multi(self, "giant", [_xf(h.x + 22.0, h.z - 18.0, 4.2, 0.6, 0.5), _xf(h.x - 26.0, h.z + 14.0, 2.8, 1.3, 0.4)], quality >= 1)
			add_solid([Vector2(h.x + 22.0, h.z - 18.0), 4.4])
			add_solid([Vector2(h.x - 26.0, h.z + 14.0), 2.9])
			var shroom_cap := _toon(Color(0.85, 0.2, 0.18))
			var shroom_stem := _toon(Color(0.95, 0.92, 0.84))
			for i in 40:
				var x := rng.randf_range(-W * 0.45, W * 0.45)
				var z := rng.randf_range(-H * 0.45, H * 0.45)
				if not _free_spot(x, z, 0.5):
					continue
				var s := rng.randf_range(0.6, 1.6)
				var y := height_at(x, z)
				var st := CylinderMesh.new(); st.top_radius = 0.12 * s; st.bottom_radius = 0.16 * s; st.height = 0.6 * s
				_prim(st, shroom_stem, Vector3(x, y + 0.3 * s, z))
				var cap := SphereMesh.new(); cap.radius = 0.4 * s; cap.height = 0.4 * s; cap.is_hemisphere = true
				_prim(cap, shroom_cap, Vector3(x, y + 0.6 * s, z))
		"hive":
			# Sarang tawon raksasa: kerucut lilin bertingkat dengan lubang gelap
			var wax := _toon(Color(0.86, 0.62, 0.22))
			var hole := _toon(Color(0.2, 0.12, 0.05))
			for i in 7:
				var zp := _zone_pos(i % 3)
				var x := zp.x + rng.randf_range(-30.0, 30.0)
				var z := zp.z + rng.randf_range(-24.0, 24.0)
				var y := height_at(x, z)
				var s := rng.randf_range(0.8, 1.5)
				for k in 5:
					var tm := TorusMesh.new()
					tm.inner_radius = (3.2 - k * 0.55) * s
					tm.outer_radius = (4.6 - k * 0.6) * s
					_prim(tm, wax, Vector3(x, y + 1.0 + k * 1.6 * s, z))
				for k in 4:
					var hm := SphereMesh.new(); hm.radius = 0.6 * s; hm.height = 1.0 * s
					var a := k * TAU / 4.0
					_prim(hm, hole, Vector3(x + cos(a) * 3.6 * s, y + 2.2 * s, z + sin(a) * 3.6 * s))
				add_solid([Vector2(x, z), 4.6 * s])
		"lair":
			var camp := _zone_pos(0)
			for i in 8:
				var a := i * TAU / 8.0
				tent(camp.x + cos(a) * 20.0, camp.z + sin(a) * 15.0, atan2(-cos(a), -sin(a)), 2, rng.randf_range(0.95, 1.2))
			place(B + "building_barracks_blue.gltf", camp.x - 32.0, camp.z - 10.0, KS * 1.3, 0.4, 7.0)
			place(PR + "weaponrack.gltf", camp.x + 6.0, camp.z + 6.0, KS, 0.0)
			_campfire(camp.x, camp.z)
			_campfire(h.x + 10.0, h.z + 6.0)

## Kamp di tiap titik boss: api unggun, tenda dan rak senjata untuk kobold, lingkaran batu dan tulang untuk hewan.
func _boss_camps() -> void:
	var bone := _toon(Color(0.86, 0.82, 0.72))
	var stake := _toon(Color(0.36, 0.25, 0.16))
	for b in area["bosses"]:
		var x: float = (b[2] - 0.5) * W
		var z: float = (b[3] - 0.5) * H
		var den: bool = b[1] in ["kobold", "chief"]
		var ring := 15.0 if b[4] == 1 else 20.0
		var rocks := {"rock_a": [], "rock_b": [], "rock_c": []}
		for i in 9:
			var a := i * TAU / 9.0 + rng.randf_range(-0.15, 0.15)
			var q := Vector2(x + cos(a) * ring, z + sin(a) * ring)
			if not walkable(q.x, q.y) or path_at(q.x, q.y) > 0.2 or blocked_by_solid(q, 1.5):
				continue
			var y := height_at(q.x, q.y)
			if den and i % 3 == 0:
				tent(q.x, q.y, atan2(-cos(a), -sin(a)), 2, rng.randf_range(0.9, 1.15))
			elif den and i % 3 == 1:
				place(PR + "weaponrack.gltf", q.x, q.y, KS * 0.9, a)
			elif i % 2 == 0:
				var s := rng.randf_range(0.9, 1.7)
				rocks[["rock_a", "rock_b", "rock_c"][i % 3]].append(_xf(q.x, q.y, s, a, 0.25 * s))
				add_solid([q, s * 0.85])
			else:
				# tiang runcing dengan tulang
				for k in 3:
					var cm := CylinderMesh.new()
					cm.top_radius = 0.02
					cm.bottom_radius = 0.13
					cm.height = 2.4
					_prim(cm, stake if den else bone, Vector3(q.x + (k - 1) * 0.6, y + 1.0, q.y), Vector3(rng.randf_range(-0.25, 0.25), 0, (k - 1) * 0.25))
		_place_rocks(rocks)
		if den:
			_campfire(x + 5.0, z + 3.0)

## Tenda (lihat tents.gd); dilewati bila lahannya terlalu miring atau di atas jalan.
func tent(x: float, z: float, rot: float, kind: int, s := 1.0) -> void:
	var lo := INF
	var hi := -INF
	for i in 8:
		var q := Vector2.from_angle(i * TAU / 8.0) * 2.0 * s
		var h := height_at(x + q.x, z + q.y)
		lo = minf(lo, h)
		hi = maxf(hi, h)
	if hi - lo > 1.9 * s or path_at(x, z) > 0.3 or in_water(x, z):
		return
	Tents.pitch(self, x, z, rot, kind, s)

func _campfire(x: float, z: float) -> void:
	var y := height_at(x, z)
	Tents.hearth(self, x, z)
	var fire := CPUParticles3D.new()
	fire.amount = 46
	fire.lifetime = 0.9
	fire.emission_shape = CPUParticles3D.EMISSION_SHAPE_SPHERE
	fire.emission_sphere_radius = 0.35
	fire.direction = Vector3.UP
	fire.spread = 18.0
	fire.initial_velocity_min = 1.2
	fire.initial_velocity_max = 2.4
	fire.gravity = Vector3(0, 1.0, 0)
	fire.scale_amount_min = 0.7
	fire.scale_amount_max = 1.5
	var qm := QuadMesh.new()
	qm.size = Vector2(0.6, 0.6)
	var fm := StandardMaterial3D.new()
	fm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	fm.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
	fm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	fm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	fm.vertex_color_use_as_albedo = true
	fm.albedo_color = Color(1.0, 0.55, 0.15)
	fm.albedo_texture = SkillFx._soft()
	qm.material = fm
	fire.mesh = qm
	var grad := Gradient.new()
	grad.set_color(0, Color(1.0, 0.85, 0.3, 1.0))
	grad.set_color(1, Color(0.9, 0.2, 0.05, 0.0))
	fire.color_ramp = grad
	fire.position = Vector3(x, y + 0.4, z)
	add_child(fire)
	var light := OmniLight3D.new()
	light.light_color = Color(1.0, 0.6, 0.25)
	light.light_energy = 2.2
	light.omni_range = 9.0
	light.position = Vector3(x, y + 1.5, z)
	add_child(light)
	add_solid([Vector2(x, z), 1.0])

# ---------------------------------------------------------------------------
# Labirin Kobold (labirin acak berbenih, dinding batu, obor, ruang boss di utara)
# ---------------------------------------------------------------------------

const Labyrinth = preload("res://scripts/labyrinth.gd")
var door_node: Node3D = null      # pintu besar ruang boss
var door_open := true
var run := {}                     # keadaan kunjungan labirin ini (main.dungeon_run)

func _build_dungeon() -> void:
	var cells := Labyrinth.N
	var cs := Labyrinth.CS
	var seed_rng := RandomNumberGenerator.new()
	seed_rng.seed = int(Labyrinth.SEED.get(area_id, 7171))
	var tone := str(area.get("tone", ""))
	var open: Dictionary = Labyrinth.layout(area_id)["open"]
	var wall_mat := Surf.mat("fieldstone", {"red": Color(0.56, 0.38, 0.32), "root": Color(0.46, 0.50, 0.42), "tide": Color(0.38, 0.52, 0.60), "ash": Color(0.48, 0.44, 0.42), "clock": Color(0.52, 0.49, 0.52)}.get(tone, Color(0.66, 0.60, 0.53)))
	var wh := 9.0
	var th := 2.0
	var boxes := []
	for y in cells:
		for x in cells:
			var c := Vector2i(x, y)
			var x0 := -W * 0.5 + x * cs
			var z0 := -H * 0.5 + y * cs
			# dinding timur & selatan tiap sel + tepi
			if x == cells - 1 or not open.has(Labyrinth.edge(c, c + Vector2i(1, 0))):
				if not (x == cells - 1 and y == cells - 2):  # pintu masuk timur
					boxes.append(Rect2(x0 + cs - th * 0.5, z0 - th * 0.5, th, cs + th))
			if y == cells - 1 or not open.has(Labyrinth.edge(c, c + Vector2i(0, 1))):
				boxes.append(Rect2(x0 - th * 0.5, z0 + cs - th * 0.5, cs + th, th))
			if x == 0:
				boxes.append(Rect2(x0 - th * 0.5, z0 - th * 0.5, th, cs + th))
			if y == 0:
				boxes.append(Rect2(x0 - th * 0.5, z0 - th * 0.5, cs + th, th))
	boxes.append_array(Labyrinth.jambs(area_id, th))
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	var bm := BoxMesh.new()
	bm.material = wall_mat
	mm.mesh = bm
	mm.instance_count = boxes.size()
	for i in boxes.size():
		var r: Rect2 = boxes[i]
		dungeon_walls.append(r.grow(0.6))
		var b := Basis().scaled(Vector3(r.size.x, wh, r.size.y))
		mm.set_instance_transform(i, Transform3D(b, Vector3(r.position.x + r.size.x * 0.5, wh * 0.5, r.position.y + r.size.y * 0.5)))
	var mmi := MultiMeshInstance3D.new()
	mmi.multimesh = mm
	add_child(mmi)
	# Obor bercahaya (lampu terbatas untuk ponsel)
	var lit := 0
	for i in boxes.size():
		if i % 5 != 0:
			continue
		var r: Rect2 = boxes[i]
		var p := Vector3(r.position.x + r.size.x * 0.5, 4.5, r.position.y + r.size.y * 0.5)
		var flame := MeshInstance3D.new()
		var sm := SphereMesh.new(); sm.radius = 0.25; sm.height = 0.5
		var fm := StandardMaterial3D.new()
		fm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		fm.albedo_color = {"root": Color(0.55, 1.0, 0.45), "tide": Color(0.3, 0.85, 1.0), "clock": Color(0.40, 1.0, 0.92), "ash": Color(1.0, 0.52, 0.16), "red": Color(1.0, 0.45, 0.2)}.get(tone, Color(1.0, 0.7, 0.3))
		sm.material = fm
		flame.mesh = sm
		flame.position = p
		add_child(flame)
		if lit < 14:
			var l := OmniLight3D.new()
			l.light_color = {"root": Color(0.5, 1.0, 0.45), "tide": Color(0.35, 0.8, 1.0), "clock": Color(0.40, 0.95, 0.90), "ash": Color(1.0, 0.50, 0.20), "red": Color(1.0, 0.42, 0.2)}.get(tone, Color(1.0, 0.62, 0.3))
			l.light_energy = 2.4
			l.omni_range = 16.0
			l.position = p
			add_child(l)
			lit += 1
	if tone == "root":
		_dungeon_roots(boxes, seed_rng)
	elif tone == "tide":
		_dungeon_corals(boxes, seed_rng)
	elif tone == "ash":
		_dungeon_embers(boxes, seed_rng)
	elif tone == "clock":
		load("res://scripts/daha.gd").dungeon(self, boxes, seed_rng)
	# Titik cek di depan pintu besar ruang boss (di sisi, tidak menutup jalan)
	var dr := Labyrinth.door_at(area_id)
	var cq: Vector2 = Labyrinth.center(Labyrinth.layout(area_id)["door"]) + (dr["a"] as Vector2) * cs * 0.30
	checkpoint = Vector3(cq.x, height_at(cq.x, cq.y), cq.y)
	Monument.altar(self, cq, checkpoint.y)
	pads.append([cq, 2.5, checkpoint.y + 0.2])
	# Takhta boss di ujung ruang, menghadap pintu
	var hr := Labyrinth.hall_rect()
	var hc := hr.get_center()
	var back: Vector2 = dr["n"]
	var tp := hc + back * (Vector2(absf(back.x), absf(back.y)).dot(hr.size) * 0.5 - 6.0)
	var ty := atan2(back.x, back.y)
	var throne := _toon(Color(0.5, 0.1, 0.1))
	for e in [[Vector3(0, 0.4, 0), Vector3(12.0, 0.8, 7.0)], [Vector3(0, 1.0, 0.6), Vector3(9.0, 0.5, 5.0)], [Vector3(0, 2.0, 0.8), Vector3(4.0, 1.6, 3.0)], [Vector3(0, 4.6, 2.0), Vector3(4.6, 6.4, 0.8)], [Vector3(-2.2, 3.0, 0.8), Vector3(0.7, 0.8, 3.0)], [Vector3(2.2, 3.0, 0.8), Vector3(0.7, 0.8, 3.0)]]:
		_prim(BoxMesh.new(), throne if (e[1] as Vector3).x < 8.0 else wall_mat, Vector3(tp.x, 0, tp.y) + Basis(Vector3.UP, ty) * (e[0] as Vector3), Vector3(0, ty, 0), e[1])
	add_solid([tp, 5.0])
	var bcol := Color(0.5, 1.0, 0.3) if tone == "root" else Color(0.3, 0.8, 1.0) if tone == "tide" else Color(1.0, 0.48, 0.16) if tone == "ash" else Color(0.4, 1.0, 0.9) if tone == "clock" else Color(1.0, 0.3, 0.2)
	door_open = bool(run.get("open", false))
	door_node = Labyrinth.build_door(self, area_id, bcol, door_open)
	if not door_open:
		dungeon_walls.append(Labyrinth.block_rect(area_id))
	if bool(run.get("done", false)):
		_exit_gate(false)
	var boss_light := OmniLight3D.new()
	boss_light.light_color = Color(0.5, 1.0, 0.3) if tone == "root" else Color(0.3, 0.8, 1.0) if tone == "tide" else Color(1.0, 0.48, 0.16) if tone == "ash" else Color(0.4, 1.0, 0.9) if tone == "clock" else Color(1.0, 0.3, 0.2)
	boss_light.light_energy = 3.0
	boss_light.omni_range = 30.0
	boss_light.position = Vector3(hc.x, 7.0, hc.y)
	boss_light.omni_range = 46.0
	add_child(boss_light)

## Pintu ruang boss dibuka dengan kunci: daun berayun, jalan terbuka untuk semua.
func unlock_door() -> void:
	if door_open:
		return
	door_open = true
	Labyrinth.swing(door_node)
	var br := Labyrinth.block_rect(area_id)
	dungeon_walls.erase(br)
	if _nav:
		_nav_fill(100000)
		var a := _nav_id(br.position - Vector2.ONE * 2.0)
		var b := _nav_id(br.end + Vector2.ONE * 2.0)
		for iy in range(a.y, b.y + 1):
			for ix in range(a.x, b.x + 1):
				var q := _nav.get_point_position(Vector2i(ix, iy))
				_nav.set_point_solid(Vector2i(ix, iy), not walkable(q.x, q.y) or blocked_by_solid(q, 0.5))

## Portal keluar labirin di ruang boss, terbuka setelah final boss kalah.
func _exit_gate(live := true) -> void:
	var out: String = Areas.neighbors(area_id)[0]
	var c := Labyrinth.hall_rect().get_center()
	var n: Vector2 = Labyrinth.door_at(area_id)["n"]
	var p := c - n * 14.0
	gates.append({"id": out, "pos": Vector3(p.x, height_at(p.x, p.y), p.y), "locked": false, "city": false, "node": null, "stair": false, "exit": true})
	if live:
		_make_gate(gates[-1])

## Relief candi dan urat bara di dinding labirin Floor 5.
func _dungeon_embers(boxes: Array, r: RandomNumberGenerator) -> void:
	var pts := []
	var niche := []
	var glow := []
	var heads := []
	for b in boxes:
		var rc: Rect2 = b
		var along_x := rc.size.x > rc.size.y
		var along := Vector3(1, 0, 0) if along_x else Vector3(0, 0, 1)
		var half: float = maxf(rc.size.x, rc.size.y) * 0.5
		var mid := Vector3(rc.get_center().x, 0, rc.get_center().y)
		var thick: float = minf(rc.size.x, rc.size.y) * 0.5
		var n := int(half * 2.0 / 7.0)
		for i in n:
			var o := along * ((i + 0.5) * half * 2.0 / n - half)
			for s in [-1.0, 1.0]:
				var side: Vector3 = Vector3(along.z, 0, along.x) * s
				var bs := Basis(Vector3.UP, atan2(side.x, side.z))
				var at: Vector3 = mid + o + side * (thick + 0.10)
				if (i + int(s)) % 2 == 0:
					niche.append(Transform3D(bs * Basis().scaled(Vector3(2.2, 3.0, 0.5)), at + Vector3(0, 2.6, 0)))
					glow.append(Transform3D(bs * Basis().scaled(Vector3(1.1, 2.0, 0.1)), at + Vector3(0, 2.4, 0) + side * 0.26))
					heads.append(Transform3D(bs * Basis().scaled(Vector3(1.3, 0.9, 0.7)), at + Vector3(0, 4.4, 0) + side * 0.10))
				elif r.randf() < 0.5:
					pts.append(Transform3D(Basis(Vector3.UP, r.randf() * TAU) * Basis().scaled(Vector3.ONE * r.randf_range(0.5, 1.1)), mid + o + side * (thick + 0.5)))
	var bm := BoxMesh.new()
	bm.material = Surf.mat("ashlar", Color(0.58, 0.52, 0.48))
	Biomes.many(self, bm, niche, false)
	var gm := BoxMesh.new()
	gm.material = Biomes._mat(Color(1.0, 0.42, 0.12), 0.9)
	Biomes.many(self, gm, glow, false)
	var sm := SphereMesh.new()
	sm.radius = 0.5
	sm.height = 1.0
	sm.radial_segments = 12
	sm.rings = 6
	sm.material = Surf.mat("ashlar", Color(0.62, 0.56, 0.52))
	Biomes.many(self, sm, heads, false)
	Biomes.many(self, Biomes.crystal_mesh(Color(1.0, 0.36, 0.09), 0.9), pts, false)

## Koral menyala di kaki dinding labirin Floor 4.
func _dungeon_corals(boxes: Array, r: RandomNumberGenerator) -> void:
	var by := {}
	for b in boxes:
		var rc: Rect2 = b
		var along := Vector3(1, 0, 0) if rc.size.x > rc.size.y else Vector3(0, 0, 1)
		var half: float = maxf(rc.size.x, rc.size.y) * 0.5
		for i in 5:
			if r.randf() < 0.35:
				continue
			var side := Vector3(along.z, 0, along.x) * (1.15 if r.randf() < 0.5 else -1.15)
			var at := Vector3(rc.get_center().x, 0, rc.get_center().y) + side + along * r.randf_range(-half, half)
			at.y = 0.0 if r.randf() < 0.65 else r.randf_range(2.0, 7.0)
			var key := "%d|%s" % [r.randi() % 4, Biomes.CORAL[r.randi() % Biomes.CORAL.size()]]
			if not by.has(key):
				by[key] = []
			var s := r.randf_range(0.7, 1.7)
			var bs := Basis(Vector3.UP, r.randf() * TAU) if at.y < 0.1 else Basis(Quaternion(Vector3.UP, (side.normalized() + Vector3(0, 0.6, 0)).normalized()))
			by[key].append(Transform3D(bs * Basis().scaled(Vector3.ONE * s), at))
	for key in by:
		var k: PackedStringArray = str(key).split("|")
		var m := Biomes.coral_mesh(int(k[0]), Color.html(k[1]))
		(m.surface_get_material(0) as StandardMaterial3D).emission_energy_multiplier = 0.45
		Biomes.many(self, m, by[key], false)

## Akar raksasa yang melilit dinding labirin Floor 3.
func _dungeon_roots(boxes: Array, r: RandomNumberGenerator) -> void:
	var st := CylinderMesh.new()
	st.top_radius = 0.5
	st.bottom_radius = 0.5
	st.height = 1.0
	st.radial_segments = 7
	st.rings = 1
	var m := StandardMaterial3D.new()
	m.albedo_color = Color(0.34, 0.26, 0.18)
	m.albedo_texture = Surf.tex("bark_c")
	m.roughness = 0.95
	st.material = m
	var xfs := []
	for b in boxes:
		if r.randf() < 0.45:
			continue
		var rc: Rect2 = b
		var along := Vector3(1, 0, 0) if rc.size.x > rc.size.y else Vector3(0, 0, 1)
		var side := Vector3(along.z, 0, along.x) * (1.25 if r.randf() < 0.5 else -1.25)
		var c := Vector3(rc.get_center().x, 0, rc.get_center().y) + side
		var half: float = maxf(rc.size.x, rc.size.y) * 0.5
		var prev := c - along * half + Vector3(0, r.randf_range(0.0, 2.0), 0)
		for i in 7:
			var nx3 := c + along * (-half + half * 2.0 * (i + 1) / 7.0) + Vector3(0, r.randf_range(0.5, 8.0), 0)
			var d := nx3 - prev
			var th := r.randf_range(0.35, 0.75)
			xfs.append(Transform3D(Basis(Quaternion(Vector3.UP, d.normalized())) * Basis().scaled(Vector3(th, d.length() * 1.06, th)), (prev + nx3) * 0.5))
			prev = nx3
	Biomes.many(self, st, xfs, false)

# ---------------------------------------------------------------------------
# Gerbang (portal berputar + label tujuan)
# ---------------------------------------------------------------------------

const Flags = preload("res://scripts/flags.gd")
func _hub_flags() -> void:
	if area["biome"] == "dungeon":
		return
	for i in 4:
		var a := i * TAU / 4.0 + PI * 0.25
		var p := Vector2(hub.x + cos(a) * 14.0, hub.z + sin(a) * 14.0)
		var c := Color(0.10, 0.24, 0.58)
		if town != null:
			c = town.call("_banner_color")
		Flags.put(self, Vector3(p.x, height_at(p.x, p.y), p.y), 0.35 - a * 0.1, c, 5.2, 0, Flags.emblem_of(area_id))

func _build_gates() -> void:
	_hub_flags()
	for g in gates:
		_make_gate(g)

func _make_gate(g: Dictionary) -> void:
	if bool(g.get("stair", false)):
		Biomes.stair_gate(self, g)
	var root := Node3D.new()
	root.position = g["pos"]
	add_child(root)
	# warna = jenis tujuan: kota emas, lapangan biru, antar lantai ungu, terkunci merah; aksen = warna pusaran
	var col := Color(1.0, 0.70, 0.26)
	var acc := Color(0.35, 0.90, 0.80)
	# labirin: putih bila sudah pernah ditaklukkan; merah dengan pusaran dimensi dan angin kencang bila belum
	var lab: bool = Areas.AREAS.has(g["id"]) and str(Areas.AREAS[g["id"]]["biome"]) == "dungeon"
	var wild := false
	if g["locked"]:
		col = Color(0.52, 0.50, 0.58)
		acc = Color(0.36, 0.34, 0.44)
	elif lab:
		var hl = Bridge.session.get("hall")
		wild = not (hl is Dictionary and (hl as Dictionary).has(g["id"]))
		col = Color(1.0, 0.10, 0.08) if wild else Color(0.86, 0.94, 1.0)
		acc = Color(1.0, 0.32, 0.16) if wild else Color(0.58, 0.80, 1.0)
	elif bool(g.get("stair", false)):
		col = Color(0.60, 0.42, 1.0)
		acc = Color(1.0, 0.55, 0.85)
	elif not g["city"]:
		col = Color(0.22, 0.68, 1.0)
		acc = Color(0.55, 0.48, 1.0)
	if g.has("col"):
		col = g["col"]
		acc = (g["col"] as Color).lerp(Color.WHITE, 0.45)
		wild = not g.get("exit", false)
	var to_hub: Vector3 = hub - (g["pos"] as Vector3)
	root.rotation.y = atan2(to_hub.x, to_hub.z)
	Monument.gate(root, col, acc, bool(g["locked"]), quality, wild)
	var label := Label3D.new()
	label.text = (Bridge.t("Terkunci") + " · " if g["locked"] else Bridge.t("Portal keluar") + " · " if g.get("exit", false) else "") + Areas.display_name(g["id"]) + ("\n" + str(g["sub"]) if g.has("sub") else "\n" + Bridge.t("Belum ditaklukkan") if wild else "")
	label.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	label.font_size = 96
	label.pixel_size = 0.012
	label.outline_size = 18
	label.modulate = col.lightened(0.3)
	label.position.y = 8.0
	label.no_depth_test = false
	root.add_child(label)
	var light := OmniLight3D.new()
	light.light_color = col
	light.light_energy = 1.6
	light.omni_range = 10.0
	light.position.y = 3.0
	root.add_child(light)
	g["node"] = root

func spin_gates(delta: float) -> void:
	for g in gates:
		var n: Node3D = g["node"]
		if n:
			var r := n.get_node_or_null("Ring")
			if r:
				r.rotation.z += delta * (0.25 if g["locked"] else 0.7)

# ---------------------------------------------------------------------------
# Titik muncul monster & boss
# ---------------------------------------------------------------------------

func _make_spawns() -> void:
	if area["biome"] == "dungeon":
		Labyrinth.fill(self, area_id, int(run.get("seed", 1)), quality)
		return
	var lv: Array = area["lv"]
	for zi in area["zones"].size():
		var z: Array = area["zones"][zi]
		var level := int(round(lerp(float(lv[0]), float(lv[1]), z[4])))
		var c := _zone_pos(zi)
		var n: int = [9, 13, 15][quality]
		for i in n:
			var tries := 0
			while tries < 20:
				tries += 1
				var a := rng.randf() * TAU
				var r := rng.randf_range(4.0, 28.0)
				var x := c.x + cos(a) * r
				var zz := c.z + sin(a) * r * 0.8
				if walkable(x, zz) and not blocked_by_solid(Vector2(x, zz), 1.0):
					spawn_points.append({"mob": z[3], "level": level + rng.randi_range(-1, 1), "pos": Vector3(x, height_at(x, zz), zz), "zone": z[0], "elite": rng.randf() < float({2: 0.10, 3: 0.14, 4: 0.16, 5: 0.18, 6: 0.20}.get(Floors.floor_of(area_id), 0.0))})
					break
	for b in area["bosses"]:
		var x: float = (b[2] - 0.5) * W
		var zz: float = (b[3] - 0.5) * H
		var level := int(lv[1]) + (2 if b[4] == 2 else 0)
		var st := Areas.boss_stats(b[1], b[0], level, b[4], b[5])
		boss_points.append({"stats": st, "pos": Vector3(x, height_at(x, zz), zz)})
		# anak buah di sekeliling kamp boss
		var pack: int = [5, 8, 10][quality] + (3 if b[4] == 2 else 0)
		for i in pack:
			for t in 12:
				var a := (i + rng.randf_range(-0.3, 0.3)) * TAU / pack
				var r := rng.randf_range(5.5, 13.0) * (1.4 if b[4] == 2 else 1.0)
				var q := Vector2(x + cos(a) * r, zz + sin(a) * r)
				if walkable(q.x, q.y) and not blocked_by_solid(q, 0.8):
					var mob: String = {"chief": "kobold", "taurus_king": "taurus", "nerius": "golem", "thalassa": "sahagin", "malvegar": "arwah", "kala": "wayang"}.get(b[1], str(b[1]))
					spawn_points.append({"mob": mob, "level": level - 1 + rng.randi_range(-1, 1), "pos": Vector3(q.x, height_at(q.x, q.y), q.y), "zone": b[0]})
					break

# ---------------------------------------------------------------------------
# Rumput & bunga (chunk di sekitar pemain, bergoyang ditiup angin)
# ---------------------------------------------------------------------------

const GRASS_SHADER := """
shader_type spatial;
render_mode cull_disabled, diffuse_lambert_wrap, specular_disabled;
uniform vec3 base_col : source_color;
uniform vec3 tip_col : source_color;
uniform float wind = 1.0;
varying float vh;
varying vec3 wp;
void vertex() {
	vh = UV.y;
	wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float s = sin(TIME * 1.7 + wp.x * 0.32 + wp.z * 0.21) * 0.6 + sin(TIME * 3.3 + wp.x * 1.1 + wp.z * 0.7) * 0.18;
	VERTEX.x += s * wind * vh * vh * 0.28;
	VERTEX.z += s * wind * vh * vh * 0.16;
	NORMAL = vec3(0.0, 1.0, 0.0);
}
void fragment() {
	float var_ = fract(sin(dot(floor(wp.xz * 0.5), vec2(12.9898, 78.233))) * 43758.5453);
	NORMAL = normalize((VIEW_MATRIX * vec4(0.0, 1.0, 0.0, 0.0)).xyz);
	vec3 tip = mix(tip_col, tip_col * vec3(1.35, 1.12, 0.7), step(0.8, fract(UV.x * 7.3 + var_)));
	vec3 c = mix(base_col * 0.42, tip * (0.8 + 0.4 * fract(UV.x * 3.7 + var_)), vh);
	ALBEDO = c;
	ROUGHNESS = 0.9;
	BACKLIGHT = c * 0.5 * vh;
}
"""

const FLOWER_SHADER := """
shader_type spatial;
render_mode cull_disabled, diffuse_lambert_wrap;
uniform vec3 petal : source_color;
varying float vh;
void vertex() {
	vh = UV.y;
	vec3 wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float s = sin(TIME * 1.5 + wp.x * 0.4 + wp.z * 0.3);
	VERTEX.x += s * vh * 0.12;
	NORMAL = vec3(0.0, 1.0, 0.0);
}
void fragment() {
	// sisi belakang membalik normal ke bawah (bunga jadi hitam): selalu pakai arah atas
	NORMAL = normalize((VIEW_MATRIX * vec4(0.0, 1.0, 0.0, 0.0)).xyz);
	ALBEDO = mix(vec3(0.18, 0.4, 0.12), petal, step(0.75, vh));
	ROUGHNESS = 0.8;
	EMISSION = petal * step(0.75, vh) * 0.12;
}
"""

func _blade_clump() -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var r := RandomNumberGenerator.new()
	r.seed = 99
	for i in (9 if quality >= 2 else 6):
		var a := r.randf() * TAU
		var off := Vector3(r.randf_range(-0.34, 0.34), 0, r.randf_range(-0.34, 0.34))
		var w := r.randf_range(0.022, 0.042)
		var h := r.randf_range(0.28, 0.72)
		var side := Vector3(cos(a), 0, sin(a)) * w
		var lean := Vector3(-sin(a), 0, cos(a)) * r.randf_range(0.08, 0.34)
		# helai melengkung: dua ruas
		var mid := off + Vector3(0, h * 0.55, 0) + lean * 0.3
		var tip := off + Vector3(0, h, 0) + lean
		var u := r.randf()
		st.set_uv(Vector2(u, 0)); st.add_vertex(off - side)
		st.set_uv(Vector2(u, 0)); st.add_vertex(off + side)
		st.set_uv(Vector2(u, 0.55)); st.add_vertex(mid - side * 0.75)
		st.set_uv(Vector2(u, 0)); st.add_vertex(off + side)
		st.set_uv(Vector2(u, 0.55)); st.add_vertex(mid + side * 0.75)
		st.set_uv(Vector2(u, 0.55)); st.add_vertex(mid - side * 0.75)
		st.set_uv(Vector2(u, 0.55)); st.add_vertex(mid - side * 0.75)
		st.set_uv(Vector2(u, 0.55)); st.add_vertex(mid + side * 0.75)
		st.set_uv(Vector2(u, 1)); st.add_vertex(tip)
	return st.commit()

func _far_clump() -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var r := RandomNumberGenerator.new()
	r.seed = 98
	for i in 5:
		var a := r.randf() * TAU
		var off := Vector3(r.randf_range(-0.34, 0.34), 0, r.randf_range(-0.34, 0.34))
		var side := Vector3(cos(a), 0, sin(a)) * r.randf_range(0.045, 0.07)
		var lean := Vector3(-sin(a), 0, cos(a)) * r.randf_range(0.08, 0.3)
		var u := r.randf()
		st.set_uv(Vector2(u, 0)); st.add_vertex(off - side)
		st.set_uv(Vector2(u, 0)); st.add_vertex(off + side)
		st.set_uv(Vector2(u, 1)); st.add_vertex(off + Vector3(0, r.randf_range(0.32, 0.66), 0) + lean)
	return st.commit()

func _flower_mesh() -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	# batang
	st.set_uv(Vector2(0, 0)); st.add_vertex(Vector3(-0.02, 0, 0))
	st.set_uv(Vector2(1, 0)); st.add_vertex(Vector3(0.02, 0, 0))
	st.set_uv(Vector2(0.5, 0.7)); st.add_vertex(Vector3(0, 0.45, 0))
	# lima kelopak mengembang ke atas
	var c := Vector3(0, 0.45, 0)
	for k in 5:
		var a := k * TAU / 5.0
		for q in [c, c + Vector3(cos(a - 0.5) * 0.09, 0.05, sin(a - 0.5) * 0.09), c + Vector3(cos(a + 0.5) * 0.09, 0.05, sin(a + 0.5) * 0.09),
				c + Vector3(cos(a - 0.5) * 0.09, 0.05, sin(a - 0.5) * 0.09), c + Vector3(cos(a) * 0.14, 0.07, sin(a) * 0.14), c + Vector3(cos(a + 0.5) * 0.09, 0.05, sin(a + 0.5) * 0.09)]:
			st.set_uv(Vector2(0, 1))
			st.add_vertex(q)
	return st.commit()

func _make_grass_resources() -> void:
	if area["biome"] == "dungeon":
		return
	var pal := _palette()
	_grass_mesh = _blade_clump()
	var sh := Shader.new()
	sh.code = GRASS_SHADER
	_grass_mat = ShaderMaterial.new()
	_grass_mat.shader = sh
	_grass_mat.set_shader_parameter("base_col", _natural(pal.get("ta", pal["ga"])))
	_grass_mat.set_shader_parameter("tip_col", _natural(pal.get("tb", pal["gb"])).lightened(0.08))
	_grass_mesh.surface_set_material(0, _grass_mat)
	_grass_far_mesh = _far_clump()
	_grass_far_mesh.surface_set_material(0, _grass_mat)
	_grass_todo.clear()
	_flower_meshes.clear()
	var fsh := Shader.new()
	fsh.code = FLOWER_SHADER
	for c in pal.get("petals", [Color(0.45, 0.6, 1.0), Color(1.0, 0.85, 0.2), Color(1.0, 0.95, 0.95), Color(0.95, 0.45, 0.7)]):
		var m := _flower_mesh()
		var fm := ShaderMaterial.new()
		fm.shader = fsh
		fm.set_shader_parameter("petal", c)
		m.surface_set_material(0, fm)
		_flower_meshes.append(m)

func update_grass(p: Vector3) -> void:
	if _grass_mesh == null:
		return
	var c := Vector2i(int(floor(p.x / GRASS_CHUNK)), int(floor(p.z / GRASS_CHUNK)))
	var first := _grass_chunks.is_empty()
	if c != _grass_center:
		_grass_center = c
		var rad := GRASS_RADIUS + (1 if quality >= 2 else 0)
		_grass_todo.clear()
		var want := {}
		for dz in range(-rad, rad + 1):
			for dx in range(-rad, rad + 1):
				want[c + Vector2i(dx, dz)] = true
		for k in _grass_chunks.keys():
			if not want.has(k):
				for n in _grass_chunks[k]:
					(n as Node).queue_free()
				_grass_chunks.erase(k)
			else:
				_grass_lod(k)
		for k in want.keys():
			if not _grass_chunks.has(k):
				_grass_todo.append(k)
		_grass_todo.sort_custom(func(a, b): return (a - c).length_squared() < (b - c).length_squared())
	# satu petak per frame supaya tidak tersendat saat berjalan
	var budget := _grass_todo.size() if first else 1
	while budget > 0 and not _grass_todo.is_empty():
		var k: Vector2i = _grass_todo.pop_front()
		_grass_chunks[k] = _build_grass_chunk(k)
		_grass_lod(k)
		budget -= 1

## Petak dekat memakai rumpun rapat, petak jauh rumpun ringan.
func _grass_lod(k: Vector2i) -> void:
	var near := absi(k.x - _grass_center.x) <= 1 and absi(k.y - _grass_center.y) <= 1
	var mmi := _grass_chunks[k][0] as MultiMeshInstance3D
	var m := _grass_mesh if near else _grass_far_mesh
	if mmi.multimesh.mesh != m:
		mmi.multimesh.mesh = m

func _build_grass_chunk(k: Vector2i) -> Array:
	var r := RandomNumberGenerator.new()
	r.seed = hash(k) ^ hash(area_id)
	var x0 := k.x * GRASS_CHUNK
	var z0 := k.y * GRASS_CHUNK
	var per := 1100 if quality >= 2 else (650 if quality == 1 else 260)
	per = int(per * float(area.get("grass", 1.0)))
	var tallg := float(_palette().get("gh", 1.0)) if not town else 1.0
	var xfs := []
	var fls := [[], [], [], []]
	var flowers: float = area["flowers"]
	for i in per:
		var x := x0 + r.randf() * GRASS_CHUNK
		var z := z0 + r.randf() * GRASS_CHUNK
		if abs(x) > W * 0.5 - 4.0 or abs(z) > H * 0.5 - 4.0:
			continue
		if path_at(x, z) > 0.35 or in_water(x, z):
			continue
		if town and (blocked_by_solid(Vector2(x, z), 0.2) or on_bridge(x, z) or town.sand(x, z) > 0.45):
			continue
		var y := height_at(x, z)
		if water_level > -999.0 and y < water_level + 0.3:
			continue
		var nrm := normal_at(x, z)
		if nrm.y < 0.8:
			continue
		var s := r.randf_range(0.7, 1.35)
		var b := Basis(Vector3.UP, r.randf() * TAU).scaled(Vector3(s, s * r.randf_range(0.8, 1.3) * tallg, s))
		xfs.append(Transform3D(b, Vector3(x, y - 0.05, z)))
		# bunga berkelompok
		if flowers > 0.0 and i % 4 == 0:
			var fn := _detail.get_noise_2d(x * 2.0, z * 2.0)
			if fn > 0.32 - flowers * 0.12:
				var ci := int(abs(_detail.get_noise_2d(x * 0.3 + 99.0, z * 0.3)) * 8.0) % 4
				for j in 3:
					var fx := x + r.randf_range(-0.5, 0.5)
					var fz := z + r.randf_range(-0.5, 0.5)
					fls[ci].append(Transform3D(Basis(Vector3.UP, r.randf() * TAU).scaled(Vector3.ONE * r.randf_range(0.5, 0.85)), Vector3(fx, height_at(fx, fz), fz)))
	var nodes := []
	nodes.append(_mm_node(_grass_mesh, xfs))
	for ci in 4:
		if not fls[ci].is_empty():
			nodes.append(_mm_node(_flower_meshes[ci], fls[ci]))
	return nodes

func _mm_node(mesh: Mesh, xfs: Array) -> MultiMeshInstance3D:
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.mesh = mesh
	mm.instance_count = xfs.size()
	for i in xfs.size():
		mm.set_instance_transform(i, xfs[i])
	var n := MultiMeshInstance3D.new()
	n.multimesh = mm
	n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(n)
	return n
