extends "res://scripts/interior.gd"
## Medan Perang Guild: peta tiga jalur dengan sungai di tengah, dua markas di sudut yang berseberangan, hutan batu
## di antara jalur, dan menara penjaga. Peta simetris dua arah supaya kedua pihak setara.

const WorldGd = preload("res://scripts/world.gd")
const Nature := "res://nature/nature.glb"
const HALF := 74.0                       # setengah sisi medan
const BASE := Vector2(-56, 56)           # markas biru; markas merah di -BASE
## jalur dari markas biru ke markas merah
const LANES := {
	"top": [Vector2(-56, 56), Vector2(-56, -44), Vector2(-52, -52), Vector2(-44, -56), Vector2(56, -56)],
	"mid": [Vector2(-56, 56), Vector2(56, -56)],
	"bot": [Vector2(-56, 56), Vector2(44, 56), Vector2(52, 52), Vector2(56, 44), Vector2(56, -56)],
}
## letak menara sepanjang jalur (0 = markas biru), dari dalam ke luar
const TOWERS := {"top": [0.15, 0.27, 0.40], "mid": [0.16, 0.28, 0.40], "bot": [0.15, 0.27, 0.40]}
## gugusan batu di seperempat peta: pusat, jari-jari, sudut awal, sudut akhir; tiga seperempat lain adalah cerminnya
const ROCKS := [[Vector2(-38, 12), 7.0, 0.2, 2.9], [Vector2(-42, -10), 6.0, 3.4, 5.6], [Vector2(-25, -5), 6.5, 1.4, 3.9], [Vector2(-31, -27), 5.5, 0.1, 2.0], [Vector2(-20, 6), 3.0, 4.2, 6.6], [Vector2(-43, 29), 4.0, 3.0, 5.0]]
var _grid := {}

func build(_k: String, city_id: String, _seed_v: int, q: int, _room := 0) -> void:
	kind = "war"
	city = city_id
	quality = q
	Surf.detail = q >= 1
	W = HALF * 2.0
	H = HALF * 2.0
	area = {"name": "Medan Perang Guild", "biome": "interior"}
	hub = Vector3(BASE.x - 5.0, 0, BASE.y + 5.0)
	spawn = hub
	_environment()
	_ground()
	_rocks()
	for s in [1.0, -1.0]:
		_base(BASE * s, s > 0.0)
	interacts.append({"pos": Vector3(BASE.x - 10.0, 0, BASE.y + 10.0), "label": "Tinggalkan Medan", "action": "exit"})
	for c in solid_circles:
		var a := Vector2i(((c[0] as Vector2) - Vector2.ONE * (float(c[1]) + 1.5)) / 6.0)
		var b := Vector2i(((c[0] as Vector2) + Vector2.ONE * (float(c[1]) + 1.5)) / 6.0)
		for x in range(a.x - 1, b.x + 2):
			for y in range(a.y - 1, b.y + 2):
				var k := Vector2i(x, y)
				if not _grid.has(k):
					_grid[k] = []
				_grid[k].append(c)
	_paint()

func _environment() -> void:
	env = Environment.new()
	var sm := ShaderMaterial.new()
	var sh := Shader.new()
	sh.code = WorldGd.SKY_SHADER
	sm.shader = sh
	sm.set_shader_parameter("top", Color(0.10, 0.22, 0.42))
	sm.set_shader_parameter("hor", Color(0.60, 0.70, 0.74))
	sm.set_shader_parameter("low", Color(0.16, 0.24, 0.26))
	var sky := Sky.new()
	sky.sky_material = sm
	env.background_mode = Environment.BG_SKY
	env.sky = sky
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.reflected_light_source = Environment.REFLECTION_SOURCE_DISABLED
	env.ambient_light_color = Color(0.62, 0.72, 0.84)
	env.ambient_light_energy = 0.62
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.tonemap_exposure = 0.68
	env.tonemap_white = 2.2
	env.glow_enabled = quality >= 1
	env.glow_intensity = 0.6
	env.glow_hdr_threshold = 1.0
	env.fog_enabled = true
	env.fog_light_color = Color(0.46, 0.58, 0.62)
	env.fog_density = 0.0045
	var sun := DirectionalLight3D.new()
	sun.light_color = Color(1.0, 0.93, 0.80)
	sun.light_energy = 1.25
	sun.rotation_degrees = Vector3(-50, -30, 0)
	sun.shadow_enabled = quality >= 1
	sun.directional_shadow_max_distance = 50.0
	sun.shadow_blur = 1.5
	add_child(sun)
	var fill := DirectionalLight3D.new()
	fill.light_color = Color(0.66, 0.78, 0.95)
	fill.light_energy = 0.30
	fill.rotation_degrees = Vector3(-60, 150, 0)
	add_child(fill)

## Jarak ke jalur terdekat (m).
static func lane_dist(p: Vector2) -> float:
	var d := INF
	for k in LANES:
		var l: Array = LANES[k]
		for i in l.size() - 1:
			d = minf(d, p.distance_to(Geometry2D.get_closest_point_to_segment(p, l[i], l[i + 1])))
	return d

static func lane_len(k: String) -> float:
	var l: Array = LANES[k]
	var s := 0.0
	for i in l.size() - 1:
		s += (l[i] as Vector2).distance_to(l[i + 1])
	return s

## Titik pada jalur: t 0..1 dari markas biru, side = geser ke tepi jalur.
static func lane_at(k: String, t: float, side := 0.0) -> Vector2:
	var l: Array = LANES[k]
	var s := lane_len(k) * t
	for i in l.size() - 1:
		var a: Vector2 = l[i]
		var b: Vector2 = l[i + 1]
		var d := a.distance_to(b)
		if s <= d or i == l.size() - 2:
			var u := (b - a) / d
			return a + u * minf(s, d) + u.orthogonal() * side
		s -= d
	return l.back()

const GROUND := """
shader_type spatial;
uniform sampler2D stone : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D stone_n : repeat_enable, filter_linear_mipmap;
varying vec3 wp;
float hash(vec2 p) { return fract(sin(dot(p, vec2(41.3, 289.1))) * 4375.5); }
float vn(vec2 p) { vec2 i = floor(p); vec2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }
float seg(vec2 p, vec2 a, vec2 b) { vec2 v = b - a; float t = clamp(dot(p - a, v) / dot(v, v), 0.0, 1.0); return length(p - a - v * t); }
void vertex() { wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	vec2 p = wp.xz;
	float n = vn(p * 0.16) * 0.6 + vn(p * 0.7) * 0.4;
	float f = vn(p * 5.0) * 0.6 + vn(p * 13.0) * 0.4;
	vec3 grass = mix(vec3(0.16, 0.27, 0.10), vec3(0.30, 0.40, 0.16), n) * (0.72 + 0.55 * f);
	float d = min(seg(p, vec2(-56.0, 56.0), vec2(56.0, -56.0)), min(min(seg(p, vec2(-56.0, 56.0), vec2(-56.0, -44.0)), seg(p, vec2(-44.0, -56.0), vec2(56.0, -56.0))), min(seg(p, vec2(-56.0, 56.0), vec2(44.0, 56.0)), seg(p, vec2(56.0, 44.0), vec2(56.0, -56.0)))));
	d = min(d, min(seg(p, vec2(-56.0, -44.0), vec2(-44.0, -56.0)) , seg(p, vec2(44.0, 56.0), vec2(56.0, 44.0))));
	float lane = smoothstep(5.4, 3.6, d + (n - 0.5) * 2.6);
	vec3 st = texture(stone, p / 3.4).rgb / 0.6;
	vec3 road = vec3(0.50, 0.47, 0.40) * st * st;
	vec3 c = mix(grass, road, lane * 0.92);
	// markas
	float bb = length(p - vec2(-56.0, 56.0));
	float br = length(p - vec2(56.0, -56.0));
	float b = min(bb, br);
	float court = smoothstep(16.5, 15.5, b);
	c = mix(c, vec3(0.60, 0.60, 0.58) * st * st, court);
	vec3 team = bb < br ? vec3(0.10, 0.42, 1.0) : vec3(1.0, 0.16, 0.10);
	float rune = smoothstep(0.22, 0.08, abs(b - 14.0)) + smoothstep(0.16, 0.05, abs(b - 8.0));
	// sungai sepanjang garis antara dua sudut yang kosong
	float rv = abs(p.x - p.y) * 0.7071 + (vn(p * 0.22) - 0.5) * 3.0;
	float water = smoothstep(7.6, 6.4, rv) * (1.0 - smoothstep(66.0, 74.0, max(abs(p.x), abs(p.y))) * 0.0);
	float bank = smoothstep(10.0, 7.6, rv) * (1.0 - water);
	c = mix(c, vec3(0.44, 0.38, 0.25) * (0.8 + 0.4 * f), bank * (1.0 - lane * 0.7));
	float w1 = vn(p * 0.9 + vec2(TIME * 0.5, TIME * 0.35));
	float w2 = vn(p * 1.7 - vec2(TIME * 0.35, TIME * 0.6));
	vec3 wc = mix(vec3(0.05, 0.22, 0.25), vec3(0.14, 0.42, 0.42), w1 * w2 + 0.15 * n);
	wc += smoothstep(0.62, 0.80, w1 * 0.6 + w2 * 0.5) * 0.22;
	c = mix(c, wc, water * (1.0 - lane * 0.35));
	ALBEDO = c * 0.72;
	EMISSION = team * rune * 0.9;
	ROUGHNESS = mix(0.95, 0.25, water);
	SPECULAR = mix(0.15, 0.5, water);
}
"""

func _ground() -> void:
	var mi := MeshInstance3D.new()
	var pm := PlaneMesh.new()
	pm.size = Vector2(HALF * 2.0 + 90.0, HALF * 2.0 + 90.0)
	mi.mesh = pm
	var sh := Shader.new()
	sh.code = GROUND
	var m := ShaderMaterial.new()
	m.shader = sh
	m.set_shader_parameter("stone", Surf.tex("flag_c"))
	m.set_shader_parameter("stone_n", Surf.tex("flag_n"))
	mi.material_override = m
	add_child(mi)

## Batu besar tidak beraturan, satu bentuk dipakai berulang dengan putaran dan ukuran berbeda.
func _boulder(seed_v: int) -> ArrayMesh:
	var sm := SphereMesh.new()
	sm.radius = 1.0
	sm.height = 2.0
	sm.radial_segments = 14
	sm.rings = 8
	var arr := sm.get_mesh_arrays()
	var v: PackedVector3Array = arr[Mesh.ARRAY_VERTEX]
	var nz := FastNoiseLite.new()
	nz.seed = seed_v
	nz.frequency = 0.55
	for i in v.size():
		var d := v[i].normalized()
		var k := 1.0 + 0.34 * nz.get_noise_3dv(d * 2.0) + 0.16 * nz.get_noise_3dv(d * 5.0)
		# bidang patah
		for ax in [Vector3(0.7, 0.5, 0.5).normalized(), Vector3(-0.6, 0.62, -0.5).normalized(), Vector3(0.2, 0.3, -0.93).normalized()]:
			k = minf(k, 0.86 / maxf(d.dot(ax), 0.01))
		v[i] = d * k
	arr[Mesh.ARRAY_VERTEX] = v
	var st := SurfaceTool.new()
	st.create_from_arrays(arr)
	st.generate_normals()
	return st.commit()

func _many(mesh: Mesh, mat: Material, xf: Array) -> void:
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.mesh = mesh
	mm.instance_count = xf.size()
	for i in xf.size():
		mm.set_instance_transform(i, xf[i])
	var mi := MultiMeshInstance3D.new()
	mi.multimesh = mm
	mi.material_override = mat
	add_child(mi)

func _rocks() -> void:
	var r := RandomNumberGenerator.new()
	r.seed = 21
	var xf := [[], [], []]
	var bush := []
	var put := func(p: Vector2, s: float, h: float, solid_r: float) -> void:
		var b := Basis(Vector3.UP, r.randf() * TAU).scaled(Vector3(s, h, s * r.randf_range(0.85, 1.15)))
		xf[r.randi() % 3].append(Transform3D(b, Vector3(p.x, h * 0.35, p.y)))
		if solid_r > 0.0:
			add_solid([p, solid_r])
		if r.randf() < 0.55:
			var q := p + Vector2.from_angle(r.randf() * TAU) * s * 0.9
			bush.append(Transform3D(Basis(Vector3.UP, r.randf() * TAU).scaled(Vector3(1.1, 0.8, 1.1) * r.randf_range(0.6, 1.1)), Vector3(q.x, 0.25, q.y)))
	for c in ROCKS:
		var n := maxi(2, int(float(c[1]) * (float(c[3]) - float(c[2])) / 2.3))
		for i in n + 1:
			var a := lerpf(c[2], c[3], float(i) / n)
			var p: Vector2 = (c[0] as Vector2) + Vector2.from_angle(a) * float(c[1])
			# cermin terhadap jalur tengah dan terhadap sungai
			for q in [p, Vector2(-p.y, -p.x), Vector2(p.y, p.x), -p]:
				if lane_dist(q) > 6.2:
					put.call(q, r.randf_range(1.9, 2.6), r.randf_range(2.0, 3.6), 1.75)
	# tebing batu di tepi medan
	var m := HALF - 3.0
	var s := -m
	while s < m:
		for e in [Vector2(s, -m), Vector2(s, m), Vector2(-m, s), Vector2(m, s)]:
			put.call(e + Vector2(r.randf_range(-1.0, 1.0), r.randf_range(-1.0, 1.0)), r.randf_range(3.4, 5.2), r.randf_range(4.0, 8.5), 0.0)
			put.call((e as Vector2) * 1.10 + Vector2(r.randf_range(-2.0, 2.0), r.randf_range(-2.0, 2.0)), r.randf_range(5.0, 8.0), r.randf_range(8.0, 15.0), 0.0)
		s += 4.6
	for k in 3:
		_many(_boulder(11 + k * 7), Surf.rock(Color(0.36, 0.38, 0.36), 0.75), xf[k])
	var gm := StandardMaterial3D.new()
	gm.albedo_color = Color(0.09, 0.17, 0.06)
	gm.roughness = 1.0
	_many(_boulder(40), gm, bush)

## Markas: pelataran berundak, kolam pemulih di belakang, dan tiang bercahaya.
func _base(c: Vector2, blue: bool) -> void:
	var col := Color(0.25, 0.60, 1.0) if blue else Color(1.0, 0.30, 0.22)
	var away := c.normalized()
	for i in 10:
		var a := i * TAU / 10.0
		var p := c + Vector2.from_angle(a) * 15.0
		if lane_dist(p) < 5.5:
			continue
		box(Vector3(p.x, 0, p.y), Vector3(1.3, 0.6, 1.3), Color(0.55, 0.55, 0.54))
		box(Vector3(p.x, 0.6, p.y), Vector3(0.8, 4.2, 0.8), Color(0.66, 0.66, 0.64))
		box(Vector3(p.x, 4.8, p.y), Vector3(1.2, 0.35, 1.2), Color(0.55, 0.55, 0.54))
		box(Vector3(p.x, 5.2, p.y), Vector3(0.42, 0.7, 0.42), col, 2.4)
		add_solid([p, 0.9])
	var f := c + away * 9.0
	var mi := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = 4.6
	cm.bottom_radius = 4.9
	cm.height = 0.24
	var m := StandardMaterial3D.new()
	m.albedo_color = Color(col.r * 0.16 + 0.05, col.g * 0.16 + 0.06, col.b * 0.16 + 0.07)
	m.roughness = 0.15
	m.emission_enabled = true
	m.emission = col
	m.emission_energy_multiplier = 0.10
	cm.material = m
	mi.mesh = cm
	mi.position = Vector3(f.x, 0.05, f.y)
	add_child(mi)
	for k in 2:
		var ri := MeshInstance3D.new()
		var tm := TorusMesh.new()
		tm.outer_radius = 4.7 - k * 1.9
		tm.inner_radius = tm.outer_radius - 0.16
		tm.rings = 40
		tm.ring_segments = 4
		var rm := StandardMaterial3D.new()
		rm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		rm.albedo_color = col.lightened(0.25)
		tm.material = rm
		ri.mesh = tm
		ri.position = Vector3(f.x, 0.19, f.y)
		ri.scale.y = 0.3
		add_child(ri)

func walkable(x: float, z: float) -> bool:
	return absf(x) < HALF - 7.0 and absf(z) < HALF - 7.0

func _near(p: Vector2) -> Array:
	return _grid.get(Vector2i(p / 6.0), [])

func blocked_by_solid(p: Vector2, radius: float) -> bool:
	for c in _near(p):
		if p.distance_to(c[0]) < float(c[1]) + radius:
			return true
	return false

func push_out(p: Vector2, radius: float, _feet := 0.0) -> Vector2:
	var out := p
	for c in _near(p):
		var d := out.distance_to(c[0])
		var minr: float = float(c[1]) + radius
		if d < minr and d > 0.001:
			out = (c[0] as Vector2) + (out - (c[0] as Vector2)) / d * minr
	return out

## Bangunan perang (menara, inti) ikut menjadi rintangan; hancur = dihapus.
func wall(c: Array, on: bool) -> void:
	for x in range(int((c[0].x - 4.0) / 6.0) - 1, int((c[0].x + 4.0) / 6.0) + 2):
		for y in range(int((c[0].y - 4.0) / 6.0) - 1, int((c[0].y + 4.0) / 6.0) + 2):
			var k := Vector2i(x, y)
			if on:
				if not _grid.has(k):
					_grid[k] = []
				_grid[k].append(c)
			elif _grid.has(k):
				(_grid[k] as Array).erase(c)

func push_dynamic(p: Vector2, radius: float, me: Node = null) -> Vector2:
	var out := p
	for b in bodies:
		if b[2] == me and me != null:
			continue
		var d := out.distance_to(b[0])
		var minr: float = float(b[1]) + radius * 0.8
		if d < minr and d > 0.001:
			out = out.lerp((b[0] as Vector2) + (out - (b[0] as Vector2)) / d * minr, 0.5)
	return out

func _paint() -> void:
	var n := 168
	var img := Image.create(n, n, false, Image.FORMAT_RGBA8)
	for py in n:
		for px in n:
			var p := Vector2((px + 0.5) / n - 0.5, (py + 0.5) / n - 0.5) * HALF * 2.0
			var c := Color(0.20, 0.32, 0.14)
			if absf(p.x - p.y) * 0.7071 < 7.0:
				c = Color(0.12, 0.38, 0.42)
			if lane_dist(p) < 4.4:
				c = Color(0.62, 0.56, 0.44)
			if p.distance_to(BASE) < 15.0:
				c = Color(0.28, 0.44, 0.70)
			elif p.distance_to(-BASE) < 15.0:
				c = Color(0.66, 0.30, 0.26)
			if blocked_by_solid(p, 0.2) or not walkable(p.x, p.y):
				c = Color(0.13, 0.17, 0.14)
			c.a = 0.92
			img.set_pixel(px, py, c)
	minimap_tex = ImageTexture.create_from_image(img)
