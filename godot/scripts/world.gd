extends Node3D
## Dunia terbuka 3D satu area Floor 1: terrain heightmap + shader, air, rumput & bunga (chunk di sekitar pemain),
## pohon/batu/bangunan KayKit, landmark per area, gunung latar, awan, langit & cahaya, gerbang antar area.

const Areas = preload("res://scripts/areas.gd")
const TownScript = preload("res://scripts/town.gd")
const Trees = preload("res://scripts/trees.gd")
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
var pond := {}            # center: Vector2, rx, rz
var hub := Vector3.ZERO
var gates: Array = []     # {id, pos: Vector3, locked: bool, city: bool, node}
var spawn_points: Array = [] # {mob, level, pos, zone}
var boss_points: Array = []  # {stats, pos}
var solid_circles: Array = [] # [Vector2 pos, radius] rintangan untuk pemain & monster
var dungeon_walls: Array = []  # Rect2 (x,z) untuk labirin
var low_walls: Array = []      # [Rect2, tinggi puncak]: dinding teras yang bisa dilompati pemain
var quality := 1
var rng := RandomNumberGenerator.new()

var _noise := FastNoiseLite.new()
var _detail := FastNoiseLite.new()
var _grass_mesh: ArrayMesh
var _flower_meshes: Array = []
var _grass_mat: ShaderMaterial
var _flower_mat: ShaderMaterial
var _grass_chunks := {}
var _grass_center := Vector2i(99999, 99999)
var _scene_cache := {}
var env_node: WorldEnvironment
var sun: DirectionalLight3D
var terrain_body: StaticBody3D

# ---------------------------------------------------------------------------
# Bangun area
# ---------------------------------------------------------------------------

func build(id: String, q: int) -> void:
	area_id = id
	town = null
	if Areas.is_city(id):
		town = TownScript.new(self, id)
		area = Areas.city_area(id)
	else:
		area = Areas.AREAS[id]
	quality = q
	rng.seed = hash(id)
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
	_noise.seed = hash(id) & 0xffff
	_noise.noise_type = FastNoiseLite.TYPE_SIMPLEX_SMOOTH
	_noise.frequency = 0.0075
	_noise.fractal_octaves = 4
	_detail.seed = (hash(id) >> 3) & 0xffff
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
		_build_backdrop()
	else:
		_build_backdrop()
		_scatter_nature()
		_build_landmarks()
	_build_gates()
	finalize_solids()
	if town == null:
		_make_spawns()
	_make_minimap()
	_make_grass_resources()

func _setup_pond() -> void:
	pond = {}
	water_level = -1000.0
	if area.has("pond"):
		var p: Array = area["pond"]
		pond = {"c": Vector2((p[0] - 0.5) * W, (p[1] - 0.5) * H), "rx": p[2], "rz": p[3]}

func _place_gates() -> void:
	var me: Vector2 = Areas.MAP[area_id]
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
		if nb == "PASTURE":
			p = Vector3(W * 0.28, 0.0, -H * 0.5 + 20.0)
		if area["biome"] == "dungeon":
			p = Vector3(W * 0.5 - 14.0, 0.0, H * 0.35)
		if town and town.gate_pos.has(nb):
			var tg: Vector2 = town.gate_pos[nb]
			p = Vector3(tg.x, 0.0, tg.y)
		# hindari gerbang bertumpuk
		for g in gates:
			if (g["pos"] as Vector3).distance_to(p) < 30.0:
				p += Vector3(-d.y, 0, d.x) * 34.0
		gates.append({"id": nb, "pos": p, "locked": nb in locked, "city": not Areas.is_field(nb), "node": null})

# ---------------------------------------------------------------------------
# Tinggi tanah & jalan
# ---------------------------------------------------------------------------

func _seg_dist(p: Vector2, a: Vector2, b: Vector2) -> float:
	var ab := b - a
	var t: float = clamp((p - a).dot(ab) / max(ab.length_squared(), 0.001), 0.0, 1.0)
	return p.distance_to(a + ab * t)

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
	for iz in nz:
		var z := -H * 0.5 + iz * RES
		for ix in nx:
			var x := -W * 0.5 + ix * RES
			var p := Vector2(x, z)
			var h := _raw_height(x, z, biome, amp)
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
			# kolam / danau
			if not pond.is_empty():
				var c: Vector2 = pond["c"]
				var e := pow((x - c.x) / pond["rx"], 2.0) + pow((z - c.y) / pond["rz"], 2.0)
				if e < 1.6:
					var k2 := 1.0 - smoothstep(0.55, 1.15, e + _detail.get_noise_2d(x, z) * 0.12)
					h = lerp(h, water_level - 3.0, k2)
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
	h += pow(1.0 - smoothstep(0.0, 34.0, edge), 2.0) * 26.0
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
				h = maxf(h, float(br[1]))
	return h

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
		for wr in town.waters:
			if (wr[0] as Rect2).has_point(p) and height_at(x, z) < float(wr[1]) - 0.4:
				return true
		return false
	return water_level > -999.0 and height_at(x, z) < water_level - 0.4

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

## Tambah rintangan lingkaran [Vector2 pusat, jari-jari] ke daftar dan grid spasial.
func add_solid(c: Array) -> void:
	solid_circles.append(c)
	var p: Vector2 = c[0]
	var r: float = c[1]
	for gx in range(int(floor((p.x - r) / SOLID_CELL)), int(floor((p.x + r) / SOLID_CELL)) + 1):
		for gz in range(int(floor((p.y - r) / SOLID_CELL)), int(floor((p.y + r) / SOLID_CELL)) + 1):
			var k := Vector2i(gx, gz)
			if not _solid_grid.has(k):
				_solid_grid[k] = []
			_solid_grid[k].append(c)

func finalize_solids() -> void:
	pass

## Rintangan dengan jari-jari sampai 8 m tercakup oleh pencarian 3×3 sel.
func blocked_by_solid(p: Vector2, radius: float) -> bool:
	var k := Vector2i(int(floor(p.x / SOLID_CELL)), int(floor(p.y / SOLID_CELL)))
	for dz in range(-1, 2):
		for dx in range(-1, 2):
			var lst = _solid_grid.get(k + Vector2i(dx, dz))
			if lst == null:
				continue
			for c in lst:
				if p.distance_to(c[0]) < c[1] + radius:
					return true
	return false

## Dorong titik keluar dari rintangan terdekat (geser di sepanjang tepi, bukan berhenti total).
func push_out(p: Vector2, radius: float) -> Vector2:
	var out := p
	var k := Vector2i(int(floor(p.x / SOLID_CELL)), int(floor(p.y / SOLID_CELL)))
	for dz in range(-1, 2):
		for dx in range(-1, 2):
			var lst = _solid_grid.get(k + Vector2i(dx, dz))
			if lst == null:
				continue
			for c in lst:
				var cp: Vector2 = c[0]
				var d := out.distance_to(cp)
				var minr: float = c[1] + radius
				if d < minr and d > 0.001:
					out = cp + (out - cp) / d * minr
	return out

# ---------------------------------------------------------------------------
# Langit, cahaya, kabut (warna per area)
# ---------------------------------------------------------------------------

func _palette() -> Dictionary:
	if town:
		return town.palette()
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
			return {"top": Color(0.05, 0.05, 0.08), "hor": Color(0.12, 0.10, 0.10), "sun": Color(1.0, 0.72, 0.48), "fog": Color(0.10, 0.08, 0.07), "fogd": 0.02,
				"ga": Color(0.42, 0.40, 0.38), "gb": Color(0.48, 0.45, 0.42), "dirt": Color(0.40, 0.36, 0.32), "rock": Color(0.36, 0.34, 0.33), "sand": Color(0.5, 0.45, 0.4)}
		_:
			return {"top": Color(0.26, 0.52, 0.92), "hor": Color(0.74, 0.86, 0.96), "sun": Color(1.0, 0.95, 0.85), "fog": Color(0.76, 0.86, 0.94), "fogd": 0.0035,
				"ga": Color(0.36, 0.60, 0.20), "gb": Color(0.56, 0.70, 0.26), "dirt": Color(0.56, 0.46, 0.34), "rock": Color(0.52, 0.52, 0.50), "sand": Color(0.84, 0.78, 0.58)}

func _build_environment() -> void:
	var pal := _palette()
	var sky_mat := ProceduralSkyMaterial.new()
	sky_mat.sky_top_color = pal["top"]
	sky_mat.sky_horizon_color = pal["hor"]
	sky_mat.ground_horizon_color = pal["hor"]
	sky_mat.ground_bottom_color = (pal["hor"] as Color).darkened(0.5)
	sky_mat.sun_angle_max = 30.0
	sky_mat.sky_curve = 0.12
	var sky := Sky.new()
	sky.sky_material = sky_mat
	var env := Environment.new()
	env.background_mode = Environment.BG_SKY if area["biome"] != "dungeon" else Environment.BG_COLOR
	env.background_color = pal["top"]
	env.sky = sky
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY if area["biome"] != "dungeon" else Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color = Color(0.35, 0.3, 0.28)
	env.ambient_light_energy = 0.9 if area["biome"] != "dungeon" else 0.5
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.tonemap_exposure = 0.95
	env.glow_enabled = quality >= 1
	env.glow_intensity = 0.7
	env.glow_bloom = 0.08
	env.fog_enabled = true
	env.fog_light_color = pal["fog"]
	env.fog_density = pal["fogd"]
	env.fog_sky_affect = 0.35
	env.adjustment_enabled = true
	env.adjustment_saturation = 1.12
	env.adjustment_contrast = 1.05
	env_node = WorldEnvironment.new()
	env_node.environment = env
	add_child(env_node)
	sun = DirectionalLight3D.new()
	sun.light_color = pal["sun"]
	sun.light_energy = 1.05 if area["biome"] != "dungeon" else 0.25
	sun.rotation_degrees = Vector3(-48.0, -35.0, 0.0)
	sun.shadow_enabled = quality >= 1
	sun.directional_shadow_max_distance = 70.0 if quality >= 2 else 45.0
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS
	sun.shadow_blur = 1.5
	add_child(sun)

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
			elif area["biome"] == "highland" or area["biome"] == "hive":
				s = 0.0
			# tepi gunung paling luar sedikit bersalju di semua area
			var edge: float = min(min(x + W * 0.5, W * 0.5 - x), min(z + H * 0.5, H * 0.5 - z))
			if area["biome"] != "dungeon" and edge < 10.0 and h > 20.0:
				s = max(s, 0.6)
			# pasir hanya di tepi kolam / danau
			var sand := 0.0
			if town:
				sand = town.sand(x, z)
				s = 0.0
			elif not pond.is_empty():
				var pc: Vector2 = pond["c"]
				var e := pow((x - pc.x) / pond["rx"], 2.0) + pow((z - pc.y) / pond["rz"], 2.0)
				sand = 1.0 - smoothstep(1.0, 1.45, e)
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
	var sh := Shader.new()
	sh.code = TERRAIN_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("grass_a", pal["ga"])
	mat.set_shader_parameter("grass_b", pal["gb"])
	mat.set_shader_parameter("dirt", pal["dirt"])
	mat.set_shader_parameter("rock", pal["rock"])
	mat.set_shader_parameter("sand", pal["sand"])
	mat.set_shader_parameter("snow", Color(0.94, 0.96, 1.0))
	mat.set_shader_parameter("water_level", water_level)
	mat.set_shader_parameter("noise_tex", _noise_texture(0.02, 7))
	mat.set_shader_parameter("dungeon", 1.0 if area["biome"] == "dungeon" else 0.0)
	mat.set_shader_parameter("paved_on", 1.0 if town else 0.0)
	if town:
		mat.set_shader_parameter("cobble", town.cobble())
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

const TERRAIN_SHADER := """
shader_type spatial;
uniform vec3 grass_a : source_color;
uniform vec3 grass_b : source_color;
uniform vec3 dirt : source_color;
uniform vec3 rock : source_color;
uniform vec3 sand : source_color;
uniform vec3 snow : source_color;
uniform float water_level;
uniform float dungeon;
uniform float paved_on = 0.0;
uniform vec3 cobble : source_color = vec3(0.75, 0.72, 0.66);
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
varying vec3 wpos;
varying vec3 wnorm;
void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wnorm = normalize((MODEL_MATRIX * vec4(NORMAL, 0.0)).xyz);
}
void fragment() {
	float n1 = texture(noise_tex, wpos.xz * 0.012).r;
	float n2 = texture(noise_tex, wpos.xz * 0.11).r;
	float n3 = texture(noise_tex, wpos.xz * 0.9).r;
	vec3 g = mix(grass_a, grass_b, smoothstep(0.35, 0.68, n1));
	g *= 0.82 + 0.36 * n3;
	float slope = 1.0 - wnorm.y;
	vec3 col = g;
	float pm = COLOR.r + (n2 - 0.5) * 0.5;
	vec3 path_col = dirt * (0.8 + 0.4 * n3);
	if (paved_on > 0.5) {
		vec2 cp = wpos.xz * 0.8;
		cp.x += step(1.0, mod(floor(cp.y), 2.0)) * 0.5;
		vec2 cell = floor(cp);
		vec2 f = fract(cp);
		float rnd = fract(sin(dot(cell, vec2(12.9898, 78.233))) * 43758.5453);
		float e = min(min(f.x, 1.0 - f.x), min(f.y, 1.0 - f.y));
		path_col = cobble * (0.8 + 0.3 * rnd) * mix(0.55, 1.0, smoothstep(0.02, 0.1, e)) * (0.9 + 0.2 * n2);
		pm = COLOR.r;
	}
	col = mix(col, path_col, smoothstep(0.25, 0.6, pm));
	col = mix(col, rock * (0.7 + 0.5 * n2), smoothstep(0.22, 0.42, slope + (n2 - 0.5) * 0.18));
	col = mix(col, sand * (0.9 + 0.2 * n3), clamp(COLOR.b + (n2 - 0.5) * 0.4, 0.0, 1.0));
	col = mix(col, snow * (0.92 + 0.1 * n3), smoothstep(0.35, 0.6, COLOR.g + (n2 - 0.5) * 0.3));
	if (dungeon > 0.5) {
		vec2 tile = fract(wpos.xz / 3.0);
		float grout = step(0.94, max(tile.x, tile.y));
		col = mix(vec3(0.46, 0.43, 0.40) * (0.75 + 0.4 * n2), vec3(0.18, 0.16, 0.15), grout);
	}
	ALBEDO = col;
	ROUGHNESS = 0.93;
	SPECULAR = 0.18;
}
"""

# ---------------------------------------------------------------------------
# Air
# ---------------------------------------------------------------------------

const WATER_SHADER := """
shader_type spatial;
render_mode blend_mix, cull_disabled, depth_draw_opaque;
uniform vec3 deep : source_color = vec3(0.05, 0.25, 0.42);
uniform vec3 shallow : source_color = vec3(0.25, 0.62, 0.72);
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
	vec3 nrm = normalize(vec3((n - 0.5) * 0.6, 1.0, (texture(noise_tex, uv2 + 0.3).r - 0.5) * 0.6));
	NORMAL = (VIEW_MATRIX * vec4(nrm, 0.0)).xyz;
	float fres = pow(1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0), 3.0);
	ALBEDO = mix(deep, shallow, n * 0.6);
	ALPHA = mix(0.72, 0.95, fres);
	METALLIC = 0.0;
	ROUGHNESS = 0.04;
	SPECULAR = 0.9;
	EMISSION = vec3(1.0) * smoothstep(0.72, 0.8, n) * 0.25;
}
"""

func _build_town_water() -> void:
	for wr in town.waters:
		var r: Rect2 = wr[0]
		var pm := PlaneMesh.new()
		pm.size = r.size
		pm.subdivide_width = clampi(int(r.size.x / 6.0), 2, 40)
		pm.subdivide_depth = clampi(int(r.size.y / 6.0), 2, 40)
		var sh := Shader.new()
		sh.code = WATER_SHADER
		var mat := ShaderMaterial.new()
		mat.shader = sh
		mat.set_shader_parameter("noise_tex", _noise_texture(0.03, 11))
		pm.material = mat
		var mi := MeshInstance3D.new()
		mi.mesh = pm
		mi.position = Vector3(r.get_center().x, float(wr[1]), r.get_center().y)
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
	sh.code = WATER_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("noise_tex", _noise_texture(0.03, 11))
	if area["biome"] == "hive":
		mat.set_shader_parameter("deep", Color(0.55, 0.32, 0.04))
		mat.set_shader_parameter("shallow", Color(0.95, 0.68, 0.18))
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
	add_child(n)
	if solid_r > 0.0:
		add_solid([Vector2(x, z), solid_r])
	return n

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
	# Batu
	var rocks := {}
	for r in ["rock_single_A", "rock_single_B", "rock_single_C", "rock_single_D", "rock_single_E"]:
		rocks[r] = []
	var rc := 70 if area["biome"] in ["highland", "hive", "lair", "ruins"] else 34
	for i in rc:
		var x := rng.randf_range(-W * 0.5 + 16.0, W * 0.5 - 16.0)
		var z := rng.randf_range(-H * 0.5 + 16.0, H * 0.5 - 16.0)
		if not _free_spot(x, z, 1.5):
			continue
		var key: String = rocks.keys()[rng.randi() % rocks.size()]
		var s := rng.randf_range(8.0, 22.0)
		rocks[key].append(_xf(x, z, s, rng.randf() * TAU, 0.1))
		if s > 14.0:
			add_solid([Vector2(x, z), s * 0.12])
	for k in rocks.keys():
		_multi(N + k + ".gltf", rocks[k])
	# Bukit kecil berpohon
	var hills := []
	for i in 10:
		var x := rng.randf_range(-W * 0.5 + 40.0, W * 0.5 - 40.0)
		var z := rng.randf_range(-H * 0.5 + 40.0, H * 0.5 - 40.0)
		if _free_spot(x, z, 8.0):
			hills.append(_xf(x, z, rng.randf_range(9.0, 14.0), rng.randf() * TAU, 0.6))
			add_solid([Vector2(x, z), 6.0])
	_multi(N + "hills_A_trees.gltf", hills.slice(0, hills.size() / 2))
	_multi(N + "hills_B_trees.gltf", hills.slice(hills.size() / 2))

## Jenis pohon sesuai bioma (acak berbobot).
func _tree_kind() -> String:
	var r := rng.randf()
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
	var water_c := Color(0.22, 0.5, 0.82)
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
				if r < 2.5 and dx * dx + dy * dy > rp * rp:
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
	if town == null:
		return false
	var p := Vector2(x, z)
	for br in town.bridges:
		if (br[0] as Rect2).grow(0.8).has_point(p):
			return true
	return false

## Dorong titik keluar dari warga kota (tidak bisa ditembus).
func push_dynamic(p: Vector2, radius: float) -> Vector2:
	if town == null:
		return p
	var out := p
	for v in town.villagers:
		var n: Node3D = v["node"]
		var vp := Vector2(n.position.x, n.position.z)
		var d := out.distance_to(vp)
		var minr := radius + 0.45
		if d < minr and d > 0.001:
			out = vp + (out - vp) / d * minr
	return out

func _build_backdrop() -> void:
	var mountains := ["mountain_A_grass_trees", "mountain_B_grass_trees", "mountain_C_grass_trees", "mountain_A_grass", "mountain_B"]
	var lists := {}
	for m in mountains:
		lists[m] = []
	var per := 13
	for side in 4:
		if area_id == "PORT" and side == 3:
			continue
		for i in per:
			var t := (i + rng.randf_range(0.1, 0.9)) / per
			var x := 0.0
			var z := 0.0
			var off := rng.randf_range(14.0, 46.0)
			if side == 0:
				x = -W * 0.5 + t * W
				z = -H * 0.5 - off
			elif side == 1:
				x = -W * 0.5 + t * W
				z = H * 0.5 + off
			elif side == 2:
				x = -W * 0.5 - off
				z = -H * 0.5 + t * H
			else:
				x = W * 0.5 + off
				z = -H * 0.5 + t * H
			var m: String = mountains[rng.randi() % mountains.size()]
			var s := rng.randf_range(28.0, 48.0)
			lists[m].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU).scaled(Vector3(s, s * rng.randf_range(0.8, 1.3), s)), Vector3(x, 4.0, z)))
	for m in mountains:
		_multi(N + m + ".gltf", lists[m], false)
	# Awan melayang
	var clouds := []
	for i in 16:
		var s := rng.randf_range(18.0, 34.0)
		clouds.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU).scaled(Vector3(s, s * 0.6, s)), Vector3(rng.randf_range(-W, W), rng.randf_range(70.0, 110.0), rng.randf_range(-H, H))))
	var cl := Node3D.new()
	cl.name = "Clouds"
	add_child(cl)
	for part in _mesh_parts(N + "cloud_big.gltf"):
		var mm := MultiMesh.new()
		mm.transform_format = MultiMesh.TRANSFORM_3D
		mm.mesh = part[0]
		mm.instance_count = clouds.size()
		for i in clouds.size():
			mm.set_instance_transform(i, clouds[i] * part[1])
		var mmi := MultiMeshInstance3D.new()
		mmi.multimesh = mm
		mmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		cl.add_child(mmi)

func _process(delta: float) -> void:
	if town:
		town.update(delta)
	var cl := get_node_or_null("Clouds")
	if cl:
		cl.position.x = fmod(cl.position.x + delta * 1.5 + W, W * 2.0) - W

# ---------------------------------------------------------------------------
# Landmark per area
# ---------------------------------------------------------------------------

func _zone_pos(i: int) -> Vector3:
	var z: Array = area["zones"][i]
	var x: float = (z[1] - 0.5) * W
	var zz: float = (z[2] - 0.5) * H
	return Vector3(x, height_at(x, zz), zz)

func _toon(c: Color, rough := 0.85) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	m.rim_enabled = true
	m.rim = 0.25
	return m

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
	match area["biome"]:
		"meadow":
			# Desa kecil berkincir di dekat kolam (seperti padang Perfect World)
			var c: Vector2 = pond["c"] if not pond.is_empty() else Vector2(h.x + 60.0, h.z - 40.0)
			place(B + "building_watermill_blue.gltf", c.x - pond.get("rx", 30.0) - 6.0, c.y, KS * 1.4, PI * 0.5, 7.0)
			place(B + "building_windmill_blue.gltf", h.x - 55.0, h.z - 35.0, KS * 1.6, 0.4, 7.0)
			for i in 4:
				place(B + ("building_home_A_blue.gltf" if i % 2 == 0 else "building_home_B_blue.gltf"), h.x + 38.0 + i * 13.0, h.z + 22.0 + (i % 2) * 10.0, KS, rng.randf() * TAU, 4.5)
			place(B + "building_grain.gltf", h.x + 40.0, h.z - 18.0, KS, 0.0, 4.0)
			place(B + "building_well_blue.gltf", h.x + 8.0, h.z + 10.0, KS * 0.8, 0.0, 1.8)
			for i in 6:
				place(PR + ("crate_A_big.gltf" if i % 2 == 0 else "barrel.gltf"), h.x + 30.0 + i * 3.0, h.z + 34.0, KS * 0.6, rng.randf() * TAU)
			place(PR + "wheelbarrow.gltf", h.x + 52.0, h.z + 30.0, KS * 0.7, 0.8)
		"lake":
			var c: Vector2 = pond["c"]
			# Dermaga kayu masuk ke danau
			var dock_mat := _toon(Color(0.52, 0.36, 0.22))
			var dz: float = c.y + pond["rz"] * 0.85
			for i in 9:
				_prim(BoxMesh.new(), dock_mat, Vector3(c.x - 20.0, water_level + 0.5, dz - i * 3.0), Vector3.ZERO, Vector3(5.0, 0.35, 2.6))
			for i in 5:
				_prim(CylinderMesh.new(), dock_mat, Vector3(c.x - 22.4, water_level - 0.5, dz - i * 6.0), Vector3.ZERO, Vector3(0.4, 3.0, 0.4))
			place(B + "building_tavern_blue.gltf", c.x - 26.0, dz + 14.0, KS * 1.2, PI, 6.0)
			place(B + "building_home_A_blue.gltf", c.x - 6.0, dz + 18.0, KS, PI, 4.5)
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
				place(N + "rock_single_D.gltf", z.x + cos(a) * 24.0, z.z + sin(a) * 18.0, 30.0, a, 2.5)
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
			place(N + "tree_single_B.gltf", h.x + 22.0, h.z - 18.0, 46.0, 0.6, 6.0)
			place(N + "tree_single_A.gltf", h.x - 26.0, h.z + 14.0, 30.0, 1.3, 4.0)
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
				place(PR + "tent.gltf", camp.x + cos(a) * 20.0, camp.z + sin(a) * 15.0, KS * 0.8, a + PI, 2.5)
			place(B + "building_barracks_blue.gltf", camp.x - 32.0, camp.z - 10.0, KS * 1.3, 0.4, 7.0)
			place(PR + "weaponrack.gltf", camp.x + 6.0, camp.z + 6.0, KS, 0.0)
			_campfire(camp.x, camp.z)
			_campfire(h.x + 10.0, h.z + 6.0)

func _campfire(x: float, z: float) -> void:
	var y := height_at(x, z)
	var log_mat := _toon(Color(0.36, 0.22, 0.12))
	for i in 4:
		var cm := CylinderMesh.new(); cm.top_radius = 0.18; cm.bottom_radius = 0.18; cm.height = 1.6
		_prim(cm, log_mat, Vector3(x, y + 0.2, z), Vector3(PI * 0.5, i * PI * 0.25, 0))
	var fire := CPUParticles3D.new()
	fire.amount = 40
	fire.lifetime = 0.9
	fire.emission_shape = CPUParticles3D.EMISSION_SHAPE_SPHERE
	fire.emission_sphere_radius = 0.35
	fire.direction = Vector3.UP
	fire.spread = 18.0
	fire.initial_velocity_min = 1.2
	fire.initial_velocity_max = 2.4
	fire.gravity = Vector3(0, 1.0, 0)
	fire.scale_amount_min = 0.25
	fire.scale_amount_max = 0.5
	var qm := QuadMesh.new()
	qm.size = Vector2(0.6, 0.6)
	var fm := StandardMaterial3D.new()
	fm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	fm.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
	fm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	fm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	fm.vertex_color_use_as_albedo = true
	fm.albedo_color = Color(1.0, 0.55, 0.15)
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

func _build_dungeon() -> void:
	var cells := 10
	var cs := W / cells
	var seed_rng := RandomNumberGenerator.new()
	seed_rng.seed = 7171
	var visited := {}
	var open := {}  # "x,y,dir" dinding terbuka
	var stack := [Vector2i(cells - 1, cells - 2)]
	visited[stack[0]] = true
	var dirs := [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]
	while not stack.is_empty():
		var cur: Vector2i = stack[-1]
		var opts := []
		for d in dirs:
			var nb: Vector2i = cur + d
			if nb.x >= 0 and nb.y >= 0 and nb.x < cells and nb.y < cells and not visited.has(nb):
				opts.append(nb)
		if opts.is_empty():
			stack.pop_back()
			continue
		var nxt: Vector2i = opts[seed_rng.randi() % opts.size()]
		open[_edge_key(cur, nxt)] = true
		visited[nxt] = true
		stack.append(nxt)
	# Ruang boss: dua baris teratas terbuka
	for y in 2:
		for x in cells:
			if x < cells - 1: open[_edge_key(Vector2i(x, y), Vector2i(x + 1, y))] = true
			if y == 0: open[_edge_key(Vector2i(x, 0), Vector2i(x, 1))] = true
	# pintu ruang boss di tengah
	open[_edge_key(Vector2i(cells / 2, 1), Vector2i(cells / 2, 2))] = true
	var wall_mat := StandardMaterial3D.new()
	wall_mat.albedo_color = Color(0.62, 0.56, 0.48)
	wall_mat.albedo_texture = _noise_texture(0.06, 3)
	wall_mat.uv1_triplanar = true
	wall_mat.uv1_scale = Vector3(0.15, 0.15, 0.15)
	wall_mat.roughness = 0.95
	var wh := 9.0
	var th := 2.0
	var boxes := []
	for y in cells:
		for x in cells:
			var c := Vector2i(x, y)
			var x0 := -W * 0.5 + x * cs
			var z0 := -H * 0.5 + y * cs
			# dinding timur & selatan tiap sel + tepi
			if x == cells - 1 or not open.has(_edge_key(c, c + Vector2i(1, 0))):
				if not (x == cells - 1 and y == cells - 2):  # pintu masuk timur
					boxes.append(Rect2(x0 + cs - th * 0.5, z0 - th * 0.5, th, cs + th))
			if y == cells - 1 or not open.has(_edge_key(c, c + Vector2i(0, 1))):
				boxes.append(Rect2(x0 - th * 0.5, z0 + cs - th * 0.5, cs + th, th))
			if x == 0:
				boxes.append(Rect2(x0 - th * 0.5, z0 - th * 0.5, th, cs + th))
			if y == 0:
				boxes.append(Rect2(x0 - th * 0.5, z0 - th * 0.5, cs + th, th))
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
		fm.albedo_color = Color(1.0, 0.7, 0.3)
		sm.material = fm
		flame.mesh = sm
		flame.position = p
		add_child(flame)
		if lit < 14:
			var l := OmniLight3D.new()
			l.light_color = Color(1.0, 0.62, 0.3)
			l.light_energy = 2.4
			l.omni_range = 16.0
			l.position = p
			add_child(l)
			lit += 1
	# Takhta boss
	var throne := _toon(Color(0.5, 0.1, 0.1))
	_prim(BoxMesh.new(), throne, Vector3(0, 1.5, -H * 0.5 + 8.0), Vector3.ZERO, Vector3(8.0, 3.0, 3.0))
	var boss_light := OmniLight3D.new()
	boss_light.light_color = Color(1.0, 0.3, 0.2)
	boss_light.light_energy = 3.0
	boss_light.omni_range = 30.0
	boss_light.position = Vector3(0, 6.0, -H * 0.5 + 20.0)
	add_child(boss_light)

func _edge_key(a: Vector2i, b: Vector2i) -> String:
	var p := a if (a.x < b.x or (a.x == b.x and a.y < b.y)) else b
	var q := b if p == a else a
	return "%d,%d-%d,%d" % [p.x, p.y, q.x, q.y]

# ---------------------------------------------------------------------------
# Gerbang (portal berputar + label tujuan)
# ---------------------------------------------------------------------------

func _hub_flags() -> void:
	if area["biome"] == "dungeon":
		return
	for i in 4:
		var a := i * TAU / 4.0 + PI * 0.25
		place(PR + "flag_blue.gltf", hub.x + cos(a) * 14.0, hub.z + sin(a) * 14.0, KS * 0.9, a)

func _build_gates() -> void:
	_hub_flags()
	for g in gates:
		var root := Node3D.new()
		root.position = g["pos"]
		add_child(root)
		var col := Color(1.0, 0.3, 0.3) if g["locked"] else (Color(1.0, 0.82, 0.3) if g["city"] else Color(0.35, 0.85, 1.0))
		var mat := StandardMaterial3D.new()
		mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		mat.albedo_color = col
		mat.emission_enabled = true
		mat.emission = col
		mat.emission_energy_multiplier = 2.0
		var ring := MeshInstance3D.new()
		var tm := TorusMesh.new()
		tm.inner_radius = 2.6
		tm.outer_radius = 3.0
		tm.material = mat
		ring.mesh = tm
		ring.rotation.x = PI * 0.5
		ring.position.y = 3.2
		ring.name = "Ring"
		root.add_child(ring)
		var disc := MeshInstance3D.new()
		var cm := CylinderMesh.new()
		cm.top_radius = 3.4; cm.bottom_radius = 3.4; cm.height = 0.08
		var dm := StandardMaterial3D.new()
		dm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		dm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		dm.albedo_color = Color(col.r, col.g, col.b, 0.35)
		cm.material = dm
		disc.mesh = cm
		disc.position.y = 0.1
		root.add_child(disc)
		var pillar := MeshInstance3D.new()
		var pc := CylinderMesh.new()
		pc.top_radius = 2.4; pc.bottom_radius = 2.6; pc.height = 9.0
		var pm := StandardMaterial3D.new()
		pm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		pm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		pm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
		pm.cull_mode = BaseMaterial3D.CULL_DISABLED
		pm.albedo_color = Color(col.r, col.g, col.b, 0.18)
		pc.material = pm
		pillar.mesh = pc
		pillar.position.y = 4.5
		root.add_child(pillar)
		var label := Label3D.new()
		label.text = (Bridge.t("Terkunci") + " · " if g["locked"] else "") + Areas.display_name(g["id"])
		label.billboard = BaseMaterial3D.BILLBOARD_ENABLED
		label.font_size = 96
		label.pixel_size = 0.012
		label.outline_size = 18
		label.modulate = col.lightened(0.3)
		label.position.y = 7.4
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
				r.rotation.z += delta * 1.4

# ---------------------------------------------------------------------------
# Titik muncul monster & boss
# ---------------------------------------------------------------------------

func _make_spawns() -> void:
	var lv: Array = area["lv"]
	for zi in area["zones"].size():
		var z: Array = area["zones"][zi]
		var level := int(round(lerp(float(lv[0]), float(lv[1]), z[4])))
		var c := _zone_pos(zi)
		var n := 8
		for i in n:
			var tries := 0
			while tries < 20:
				tries += 1
				var a := rng.randf() * TAU
				var r := rng.randf_range(6.0, 26.0)
				var x := c.x + cos(a) * r
				var zz := c.z + sin(a) * r * 0.8
				if walkable(x, zz) and not blocked_by_solid(Vector2(x, zz), 1.0):
					spawn_points.append({"mob": z[3], "level": level + rng.randi_range(-1, 1), "pos": Vector3(x, height_at(x, zz), zz), "zone": z[0]})
					break
	for b in area["bosses"]:
		var x: float = (b[2] - 0.5) * W
		var zz: float = (b[3] - 0.5) * H
		var level := int(lv[1]) + (2 if b[4] == 2 else 0)
		var st := Areas.boss_stats(b[1], b[0], level, b[4], b[5])
		boss_points.append({"stats": st, "pos": Vector3(x, height_at(x, zz), zz)})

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
	vec3 c = mix(base_col * 0.55, tip_col * (0.85 + 0.3 * var_), vh);
	ALBEDO = c;
	ROUGHNESS = 0.9;
	BACKLIGHT = vec3(0.25, 0.35, 0.1) * vh;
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
	for i in 5:
		var a := r.randf() * TAU
		var off := Vector3(r.randf_range(-0.25, 0.25), 0, r.randf_range(-0.25, 0.25))
		var w := r.randf_range(0.05, 0.09)
		var h := r.randf_range(0.45, 0.9)
		var side := Vector3(cos(a), 0, sin(a)) * w
		var lean := Vector3(-sin(a), 0, cos(a)) * r.randf_range(0.05, 0.18)
		st.set_uv(Vector2(0, 0)); st.add_vertex(off - side)
		st.set_uv(Vector2(1, 0)); st.add_vertex(off + side)
		st.set_uv(Vector2(0.5, 1)); st.add_vertex(off + Vector3(0, h, 0) + lean)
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
	_grass_mat.set_shader_parameter("base_col", pal["ga"])
	_grass_mat.set_shader_parameter("tip_col", (pal["gb"] as Color).lightened(0.15))
	_grass_mesh.surface_set_material(0, _grass_mat)
	_flower_meshes.clear()
	var fsh := Shader.new()
	fsh.code = FLOWER_SHADER
	for c in [Color(0.45, 0.6, 1.0), Color(1.0, 0.85, 0.2), Color(1.0, 0.95, 0.95), Color(0.95, 0.45, 0.7)]:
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
	if c == _grass_center:
		return
	_grass_center = c
	var want := {}
	for dz in range(-GRASS_RADIUS, GRASS_RADIUS + 1):
		for dx in range(-GRASS_RADIUS, GRASS_RADIUS + 1):
			want[c + Vector2i(dx, dz)] = true
	for k in _grass_chunks.keys():
		if not want.has(k):
			for n in _grass_chunks[k]:
				(n as Node).queue_free()
			_grass_chunks.erase(k)
	for k in want.keys():
		if not _grass_chunks.has(k):
			_grass_chunks[k] = _build_grass_chunk(k)

func _build_grass_chunk(k: Vector2i) -> Array:
	var r := RandomNumberGenerator.new()
	r.seed = hash(k) ^ hash(area_id)
	var x0 := k.x * GRASS_CHUNK
	var z0 := k.y * GRASS_CHUNK
	var per := 1100 if quality >= 2 else (650 if quality == 1 else 260)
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
		if town and (blocked_by_solid(Vector2(x, z), 0.2) or on_bridge(x, z)):
			continue
		var y := height_at(x, z)
		if water_level > -999.0 and y < water_level + 0.3:
			continue
		var nrm := normal_at(x, z)
		if nrm.y < 0.8:
			continue
		var s := r.randf_range(0.7, 1.35)
		var b := Basis(Vector3.UP, r.randf() * TAU).scaled(Vector3(s, s * r.randf_range(0.8, 1.3), s))
		xfs.append(Transform3D(b, Vector3(x, y - 0.05, z)))
		# bunga berkelompok
		if flowers > 0.0 and i % 4 == 0:
			var fn := _detail.get_noise_2d(x * 2.0, z * 2.0)
			if fn > 0.32 - flowers * 0.12:
				var ci := int(abs(_detail.get_noise_2d(x * 0.3 + 99.0, z * 0.3)) * 8.0) % 4
				for j in 3:
					var fx := x + r.randf_range(-0.5, 0.5)
					var fz := z + r.randf_range(-0.5, 0.5)
					fls[ci].append(Transform3D(Basis(Vector3.UP, r.randf() * TAU).scaled(Vector3.ONE * r.randf_range(0.8, 1.3)), Vector3(fx, height_at(fx, fz), fz)))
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
