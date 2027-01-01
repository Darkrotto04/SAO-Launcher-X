extends Node3D
## Koreografi dan efek tiap skill: petir, bola api beruntun, meteor, duri es/batu, pedang cahaya raksasa,
## hujan panah, tarian pedang, retakan gempa, dan seterusnya. Dipanggil player.gd lewat play() / support().
## Semua bentuk dibuat dari kode, berumur pendek, dan dibebaskan sendiri.
const Snd = preload("res://scripts/sound.gd")

const Chars = preload("res://scripts/chars.gd")
const Dance = preload("res://scripts/skilldance.gd")

var dance: RefCounted          # babak tambahan menurut level skill
var grow := 1.0                # besar efek menurut level skill yang sedang dilepas

var p: Node3D          # pemain
var fx: Node3D
var main: Node
var _live: Array = []  # {node, t, dur, up: Callable(node, k, delta)}
var _shaders := {}
var _noise: NoiseTexture2D
const MAX_LIVE := 130

## false = efek berjalan tanpa bunyi sendiri (pemanggilnya sudah membunyikan yang tepat)
var loud := true

func _snd(n: String, at: Vector3, db := 0.0, speed := 1.0) -> void:
	if loud:
		Snd.play(n, at, db, 0.07, speed)

func setup(player: Node3D, f: Node3D, m: Node) -> void:
	p = player
	fx = f
	main = m
	dance = Dance.new(self, player)
	var n := FastNoiseLite.new()
	n.frequency = 0.03
	_noise = NoiseTexture2D.new()
	_noise.width = 128
	_noise.height = 128
	_noise.seamless = true
	_noise.noise = n

func _process(delta: float) -> void:
	var i := 0
	while i < _live.size():
		var e: Dictionary = _live[i]
		e["t"] += delta
		var k: float = e["t"] / e["dur"]
		if not is_instance_valid(e["node"]) or k >= 1.0:
			if is_instance_valid(e["node"]):
				(e["node"] as Node).queue_free()
			_live.remove_at(i)
			continue
		if k >= 0.0 and (e["up"] as Callable).is_valid():
			(e["up"] as Callable).call(e["node"], k, delta)
		i += 1

func _add(n: Node3D, dur: float, up := Callable()) -> Node3D:
	if _live.size() >= MAX_LIVE:
		# yang tertua dibuang; efek panjang (tanah retak, batu) dipertahankan
		var at := 0
		while at < _live.size() - 1 and float(_live[at]["dur"]) > 3.0:
			at += 1
		var old: Dictionary = _live.pop_at(at)
		if is_instance_valid(old["node"]):
			(old["node"] as Node).queue_free()
	add_child(n)
	_live.append({"node": n, "t": 0.0, "dur": dur, "up": up})
	return n

# ---------------------------------------------------------------------------
# Bahan
# ---------------------------------------------------------------------------

const CODE := {
	# sabit cahaya: terang di tengah, memudar di tepi; prog menyapu dari pangkal ke ujung
	"arc": """shader_type spatial; render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform float prog = 0.0; uniform float a = 1.0;
void fragment() { float head = prog * 1.5; float s = smoothstep(head - 0.75, head - 0.1, UV.x) * (1.0 - smoothstep(head - 0.02, head, UV.x));
float w = pow(sin(clamp(UV.y, 0.0, 1.0) * 3.14159), 1.4); float core = smoothstep(0.55, 0.95, UV.y) * (1.0 - smoothstep(0.95, 1.0, UV.y));
ALBEDO = mix(col.rgb, vec3(1.0), core * 0.8) * 1.9; ALPHA = s * max(w * 0.75, core) * a; }""",
	# kolom api / cahaya: derau bergerak ke atas
	"pillar": """shader_type spatial; render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform sampler2D noise : repeat_enable; uniform float a = 1.0; uniform float speed = 2.0; uniform float rough = 1.0;
void fragment() { float n = texture(noise, vec2(UV.x * 3.0, UV.y * 1.2 + TIME * speed)).r; float h = 1.0 - UV.y * 2.0;
float m = mix(1.0, smoothstep(0.25, 0.75, n + 0.25 - h * 0.45), rough); float edge = pow(abs(dot(NORMAL, VIEW)), 1.2);
ALBEDO = mix(col.rgb, vec3(1.0, 1.0, 0.85), m * m * 0.4) * 1.9; ALPHA = m * edge * a * mix(0.5, 0.9, rough) * (1.0 - smoothstep(0.55, 1.0, h)); }""",
	# bola energi / ledakan
	"ball": """shader_type spatial; render_mode unshaded, blend_mix, cull_back, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform sampler2D noise : repeat_enable; uniform float a = 1.0; uniform float eat = 0.0;
void fragment() { float n = texture(noise, UV * vec2(2.0, 1.0) + vec2(TIME * 0.7, TIME * 0.4)).r; float f = pow(clamp(dot(NORMAL, VIEW), 0.0, 1.0), 0.8);
ALBEDO = mix(col.rgb, vec3(1.0, 1.0, 0.85), smoothstep(0.35, 0.85, n * f) * 0.85) * 1.9; ALPHA = a * f * smoothstep(eat - 0.1, eat + 0.15, n + 0.15); }""",
	# perisai: terang di tepi
	"dome": """shader_type spatial; render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform float a = 1.0;
void fragment() { float f = 1.0 - abs(dot(NORMAL, VIEW)); vec2 g = abs(fract(UV * vec2(18.0, 9.0) + vec2(floor(mod(UV.y * 9.0, 2.0)) * 0.5, 0.0)) - 0.5);
float hexa = smoothstep(0.40, 0.48, max(g.x, g.y)); ALBEDO = col.rgb * 1.6; ALPHA = a * (pow(f, 2.2) * 0.9 + hexa * 0.28 + 0.05); }""",
	# retakan / lingkaran sihir di tanah
	"ground": """shader_type spatial; render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform sampler2D noise : repeat_enable; uniform float a = 1.0; uniform float prog = 1.0; uniform float kind = 0.0;
void fragment() { vec2 q = UV * 2.0 - 1.0; float r = length(q); float ang = atan(q.y, q.x); float m = 0.0;
if (kind < 0.5) { float n = texture(noise, vec2(ang * 0.95, r * 0.35)).r; float spoke = abs(fract(ang * 1.4324 + (n - 0.5) * 1.1) - 0.5);
 float n2 = texture(noise, q * 0.6).r; m = (1.0 - smoothstep(0.0, 0.09 * (1.1 - r), 0.5 - spoke < 0.0 ? 1.0 : 0.5 - spoke)) + (1.0 - smoothstep(0.0, 0.035, abs(n2 - 0.5))) * 0.7; m *= 1.0 - smoothstep(prog * 0.8, prog, r); }
else { float t = TIME * 0.6; float ring = 1.0 - smoothstep(0.0, 0.03, abs(r - 0.94)); ring += 1.0 - smoothstep(0.0, 0.018, abs(r - 0.78)); ring += 1.0 - smoothstep(0.0, 0.015, abs(r - 0.4));
 float rune = step(0.55, fract((ang + t) * 3.8197)) * step(0.8, r) * step(r, 0.91); float star = 0.0;
 for (int i = 0; i < 3; i++) { float b = t + float(i) * 1.0472; star += 1.0 - smoothstep(0.0, 0.016, abs(abs(dot(q, vec2(cos(b), sin(b)))) - 0.39)); }
 m = ring + rune * 0.6 + star * step(r, 0.78) * 0.7; m *= step(r, prog); }
ALBEDO = mix(col.rgb, vec3(1.0), 0.08) * 1.9; ALPHA = clamp(m, 0.0, 1.0) * a * (1.0 - smoothstep(0.96, 1.0, r)); }""",
}

## Ukuran efek menurut level: benda kecil membesar penuh, area besar hanya sedikit (jangkauan damage tetap terbaca).
func _g(r: float) -> float:
	return r * (1.0 + (grow - 1.0) * clampf(3.0 / maxf(r, 0.1), 0.2, 1.0))

func _mat(kind: String, col: Color, extra := {}) -> ShaderMaterial:
	if not _shaders.has(kind):
		var s := Shader.new()
		s.code = CODE[kind]
		_shaders[kind] = s
	var m := ShaderMaterial.new()
	m.shader = _shaders[kind]
	m.set_shader_parameter("col", col)
	if kind in ["pillar", "ball", "ground"]:
		m.set_shader_parameter("noise", _noise)
	for k in extra:
		m.set_shader_parameter(k, extra[k])
	return m

func _solid_mat(col: Color, glow := 0.0, rough := 0.6) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = col
	m.roughness = rough
	if col.a < 1.0:
		m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	if glow > 0.0:
		m.emission_enabled = true
		m.emission = col
		m.emission_energy_multiplier = glow
	return m

func _mi(mesh: Mesh, mat: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	return mi

func _gy(x: float, z: float) -> float:
	return float((p.get("world") as Node).call("height_at", x, z))

func _on_ground(at: Vector3) -> Vector3:
	return Vector3(at.x, _gy(at.x, at.z), at.z)

func _flash(at: Vector3, col: Color, energy := 5.0, reach := 9.0, dur := 0.25) -> void:
	var l := OmniLight3D.new()
	l.light_color = col
	l.light_energy = energy
	l.omni_range = reach
	l.position = at
	_add(l, dur, func(n, k, _d): (n as OmniLight3D).light_energy = energy * (1.0 - k))

# ---------------------------------------------------------------------------
# Bentuk efek
# ---------------------------------------------------------------------------

static var _arc_meshes := {}

## Sabit tebasan: busur [span] rad, lebar relatif terhadap jari-jari 1.
static func _arc_mesh(span: float, thick := 0.42) -> ArrayMesh:
	var key := "%.2f|%.2f" % [span, thick]
	if _arc_meshes.has(key):
		return _arc_meshes[key]
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLE_STRIP)
	var n := 28
	for i in n + 1:
		var u := float(i) / n
		var a := (u - 0.5) * span
		var w := thick * sin(clampf(u, 0.02, 0.98) * PI)
		var d := Vector3(sin(a), 0, cos(a))
		st.set_uv(Vector2(u, 0))
		st.add_vertex(d * (1.0 - w))
		st.set_uv(Vector2(u, 1))
		st.add_vertex(d)
	_arc_meshes[key] = st.commit()
	return _arc_meshes[key]

## Tebasan: roll = kemiringan bidang (0 mendatar, PI/2 tegak), dir 1/-1 = arah ayun.
func cut(at: Vector3, yaw: float, roll: float, r: float, col: Color, span := 3.4, dur := 0.26, dir := 1.0) -> void:
	_snd("slash_big" if r > 2.6 else "swing_%d" % (1 + randi() % 3), at, -2.0)
	r = _g(r)
	var mat := _mat("arc", col)
	var mi := _mi(_arc_mesh(span, snappedf(0.42 * clampf(3.0 / maxf(r, 0.1), 0.42, 1.0), 0.03)), mat)
	mi.basis = Basis(Vector3.UP, yaw) * Basis(Vector3(0, 0, 1), roll) * Basis().scaled(Vector3(r * dir, r, r))
	mi.position = at
	_add(mi, dur, func(_n, k, _d):
		mat.set_shader_parameter("prog", k)
		mat.set_shader_parameter("a", 1.0 - k * k * 0.6))

## Gelombang sabit yang melesat dari [from] ke [to].
func wave(from: Vector3, to: Vector3, col: Color, r: float, roll := 0.0, cb := Callable()) -> void:
	_snd("slash_big", from, -3.0)
	r = _g(r)
	var mat := _mat("arc", col, {"prog": 0.72})
	var mi := _mi(_arc_mesh(2.4, 0.5), mat)
	var yaw := atan2(to.x - from.x, to.z - from.z)
	mi.basis = Basis(Vector3.UP, yaw) * Basis(Vector3(0, 0, 1), roll) * Basis().scaled(Vector3(r, r, r))
	mi.position = from
	var dur := clampf(from.distance_to(to) / 26.0, 0.12, 0.7)
	_add(mi, dur + 0.02, func(n, k, _d): (n as Node3D).position = from.lerp(to, k))
	_after(dur, cb)

## Petir bergerigi dari atas ke bawah (dua pita bersilang, inti putih), kilat, dan percikan tanah.
func bolt(at: Vector3, col := Color(0.65, 0.8, 1.0), h := 16.0, w := 0.5) -> void:
	_snd("thunder_%d" % (1 + randi() % 2), at, -1.0)
	w *= grow
	var top := at + Vector3(randf_range(-2.5, 2.5), h, randf_range(-2.5, 2.5))
	_zap(top, at, col, w, 0.34, 9)
	for k in 2:
		var u := randf_range(0.3, 0.7)
		var a := top.lerp(at, u)
		_zap(a, a + Vector3(randf_range(-3, 3), -h * 0.22, randf_range(-3, 3)), col, w * 0.45, 0.24, 5)
	_flash(at + Vector3(0, 2.0, 0), col, 9.0, 14.0, 0.28)
	crack(at, 2.4, col, 0.7)
	fx.call("burst", at + Vector3(0, 0.3, 0), Color(0.85, 0.92, 1.0), 16, 8.0)

func _zap(a: Vector3, b: Vector3, col: Color, w: float, dur: float, seg: int) -> void:
	var im := ImmediateMesh.new()
	var mat := StandardMaterial3D.new()
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.cull_mode = BaseMaterial3D.CULL_DISABLED
	mat.vertex_color_use_as_albedo = true
	mat.disable_fog = true
	var mi := _mi(im, mat)
	var length := a.distance_to(b)
	var draw := func():
		var pts: Array = [a]
		for i in range(1, seg):
			pts.append(a.lerp(b, float(i) / seg) + Vector3(randf_range(-1, 1), randf_range(-0.4, 0.4), randf_range(-1, 1)) * length * 0.05)
		pts.append(b)
		im.clear_surfaces()
		for lay in [[w * 2.6, Color(col.r, col.g, col.b, 0.32)], [w, Color(col.r, col.g, col.b, 0.9)], [w * 0.4, Color(1, 1, 1, 1)]]:
			for side in [Vector3(1, 0, 0), Vector3(0, 0, 1), Vector3(0, 1, 0)]:
				if side.y > 0.5 and absf((b - a).normalized().y) > 0.7:
					continue
				im.surface_begin(Mesh.PRIMITIVE_TRIANGLE_STRIP)
				for i in pts.size():
					var ww: float = lay[0] * 0.5 * (1.0 - 0.45 * i / pts.size())
					im.surface_set_color(lay[1])
					im.surface_add_vertex(pts[i] - side * ww)
					im.surface_set_color(lay[1])
					im.surface_add_vertex(pts[i] + side * ww)
				im.surface_end()
	draw.call()
	var st := [0]
	_add(mi, dur, func(_n, k, _d):
		# berkedip: bentuk diacak ulang beberapa kali
		var s := int(k * 5.0)
		if s != st[0]:
			st[0] = s
			draw.call()
		mat.albedo_color = Color(1, 1, 1, (1.0 - k) * (0.55 if s % 2 == 1 else 1.0)))

## Kolom api / cahaya.
func pillar(at: Vector3, r: float, h: float, col: Color, dur := 0.8, rough := 1.0) -> void:
	if loud:
		Snd.elem(Snd.tint(col), at, 2.0)
	r = _g(r)
	h *= sqrt(grow)
	for q in [[1.0, 1.0], [0.55, 1.25]]:
		var cm := CylinderMesh.new()
		cm.top_radius = r * q[0] * (1.25 if rough > 0.5 else 1.0)
		cm.bottom_radius = r * q[0]
		cm.height = h * q[1]
		cm.cap_top = false
		cm.cap_bottom = false
		cm.radial_segments = 20
		var mat := _mat("pillar", col if q[0] == 1.0 else col.lightened(0.5), {"rough": rough, "speed": 2.4 if rough > 0.5 else 0.8})
		var mi := _mi(cm, mat)
		mi.position = at + Vector3(0, h * q[1] * 0.5, 0)
		_add(mi, dur, func(n, k, _d):
			var g := smoothstep(0.0, 0.18, k)
			(n as Node3D).scale = Vector3(1.0 - 0.35 * k, g, 1.0 - 0.35 * k)
			mat.set_shader_parameter("a", 1.0 - smoothstep(0.6, 1.0, k)))
	_flash(at + Vector3(0, 1.5, 0), col, 5.0, r * 3.0 + 5.0, dur)

## Ledakan bola yang mengembang lalu termakan derau.
func boom(at: Vector3, r: float, col: Color, dur := 0.45) -> void:
	if loud:
		Snd.elem(Snd.tint(col), at, r)
	r = _g(r)
	var sm := SphereMesh.new()
	sm.radius = 1.0
	sm.height = 2.0
	sm.radial_segments = 20
	sm.rings = 10
	var mat := _mat("ball", col)
	var mi := _mi(sm, mat)
	mi.position = at
	_add(mi, dur, func(n, k, _d):
		(n as Node3D).scale = Vector3.ONE * maxf(0.05, r * (1.0 - pow(1.0 - k, 3.0)))
		mat.set_shader_parameter("eat", k * 0.95))
	_flash(at, col, 7.0, r * 3.0 + 4.0, dur)
	fx.call("burst", at, col, clampi(int(10 + r * 4), 10, 30), 4.0 + r * 1.6)

## Bola sihir melesat (api, es, cahaya, bayangan) dengan ekor partikel.
func ball(from: Vector3, to: Vector3, r: float, col: Color, arc: float, cb := Callable(), speed := 22.0) -> void:
	_snd("cast_magic", from, -3.0)
	r = _g(r)
	var sm := SphereMesh.new()
	sm.radius = r
	sm.height = r * 2.0
	sm.radial_segments = 14
	sm.rings = 7
	var mi := _mi(sm, _mat("ball", col))
	mi.position = from
	var t := CPUParticles3D.new()
	t.amount = 22
	t.lifetime = 0.38
	t.local_coords = false
	t.gravity = Vector3(0, 1.5, 0)
	t.spread = 180.0
	t.initial_velocity_max = 0.8
	t.scale_amount_min = r * 0.8
	t.scale_amount_max = r * 1.5
	var cv := Curve.new()
	cv.add_point(Vector2(0, 1))
	cv.add_point(Vector2(1, 0))
	t.scale_amount_curve = cv
	var pm := SphereMesh.new()
	pm.radius = 0.5
	pm.height = 1.0
	pm.radial_segments = 6
	pm.rings = 3
	pm.material = fx.call("_unlit", Color(col.r, col.g * 0.85, col.b * 0.8, 0.55))
	t.mesh = pm
	mi.add_child(t)
	var dur := clampf(from.distance_to(to) / speed, 0.12, 0.9)
	_add(mi, dur + 0.02, func(n, k, _d):
		var q := from.lerp(to, k)
		q.y += sin(k * PI) * arc
		(n as Node3D).position = q)
	_after(dur, cb)

## Bidang yang mengikuti lekuk tanah di sekitar at.
func _drape(at: Vector3, r: float) -> ArrayMesh:
	var n := clampi(int(r * 1.6), 4, 14)
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for iz in n + 1:
		for ix in n + 1:
			var u := float(ix) / n
			var v := float(iz) / n
			var x := (u * 2.0 - 1.0) * r
			var z := (v * 2.0 - 1.0) * r
			st.set_uv(Vector2(u, v))
			st.add_vertex(Vector3(x, _gy(at.x + x, at.z + z) - at.y + 0.14, z))
	for iz in n:
		for ix in n:
			var a := iz * (n + 1) + ix
			for k in [a, a + 1, a + n + 1, a + 1, a + n + 2, a + n + 1]:
				st.add_index(k)
	return st.commit()

## Retakan bercahaya + bongkahan tanah terangkat (gempa).
func crack(at: Vector3, r: float, col: Color, dur := 1.1) -> void:
	_snd("earth", at, -4.0)
	r = _g(r)
	var mat := _mat("ground", col)
	var mi := _mi(_drape(at, r), mat)
	mi.position = at
	_add(mi, dur, func(_n, k, _d):
		mat.set_shader_parameter("prog", minf(k * 6.0, 1.0))
		mat.set_shader_parameter("a", 1.0 - smoothstep(0.45, 1.0, k)))

func quake(at: Vector3, r: float, col: Color) -> void:
	_snd("earth", at, 1.0)
	crack(at, r, col, 1.3)
	fx.call("ring", at, col, r, 0.4)
	_after(0.1, func(): fx.call("ring", at, col.lightened(0.3), r * 1.25, 0.5))
	var stone := Dance.Surf.rock(Color(0.50, 0.46, 0.43), 0.0)
	for i in 11:
		var a := randf() * TAU
		var d := r * randf_range(0.25, 0.85)
		var q := _on_ground(at + Vector3(cos(a) * d, 0, sin(a) * d))
		var mi := _mi(Dance._slab(i % 4), stone)
		mi.position = q
		mi.scale = Vector3.ONE * randf_range(0.14, 0.40)
		var v := randf_range(3.5, 6.5)
		var spin := Vector3(randf(), randf(), randf()).normalized()
		_add(mi, 0.75, func(n, k, dl):
			(n as Node3D).position = q + Vector3(cos(a), 0, sin(a)) * k * 0.8 + Vector3(0, v * k - 7.0 * k * k, 0)
			(n as Node3D).rotate(spin, dl * 8.0))
	dust(at, r * 0.6, Color(0.62, 0.55, 0.45, 0.5))
	main.call("shake", 0.5)

func dust(at: Vector3, r: float, col: Color, dur := 0.9, amount := 22) -> void:
	var t := CPUParticles3D.new()
	t.one_shot = true
	t.emitting = true
	t.amount = amount
	t.lifetime = dur
	t.explosiveness = 0.92
	t.emission_shape = CPUParticles3D.EMISSION_SHAPE_RING
	t.emission_ring_axis = Vector3.UP
	t.emission_ring_radius = r
	t.emission_ring_inner_radius = r * 0.2
	t.emission_ring_height = 0.3
	t.direction = Vector3.UP
	t.spread = 70.0
	t.gravity = Vector3(0, 0.6, 0)
	t.initial_velocity_min = 0.6
	t.initial_velocity_max = 2.2
	t.scale_amount_min = 0.9
	t.scale_amount_max = 2.2
	var qm := QuadMesh.new()
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
	m.vertex_color_use_as_albedo = true
	m.albedo_texture = _soft()
	qm.material = m
	t.mesh = qm
	var g := Gradient.new()
	g.set_color(0, col)
	g.set_color(1, Color(col.r, col.g, col.b, 0.0))
	t.color_ramp = g
	t.position = at + Vector3(0, 0.4, 0)
	_add(t, dur + 0.1)

static var _soft_tex: GradientTexture2D
static func _soft() -> GradientTexture2D:
	if _soft_tex == null:
		_soft_tex = GradientTexture2D.new()
		_soft_tex.width = 64
		_soft_tex.height = 64
		_soft_tex.fill = GradientTexture2D.FILL_RADIAL
		_soft_tex.fill_from = Vector2(0.5, 0.5)
		_soft_tex.fill_to = Vector2(1.0, 0.5)
		var g := Gradient.new()
		g.set_color(0, Color(1, 1, 1, 1))
		g.set_color(1, Color(1, 1, 1, 0))
		_soft_tex.gradient = g
	return _soft_tex

## Duri runcing menyembul dari tanah (es tembus cahaya atau batu).
func spike(at: Vector3, h: float, ice: bool, delay := 0.0) -> void:
	_snd("ice_2" if ice else "earth", at, -2.0)
	var cm := CylinderMesh.new()
	cm.top_radius = 0.0
	cm.bottom_radius = h * 0.17
	cm.height = h
	cm.radial_segments = 5
	cm.rings = 1
	var mat := _solid_mat(Color(0.6, 0.85, 1.0, 0.82), 0.7, 0.1) if ice else _solid_mat(Color(0.46, 0.38, 0.3))
	var mi := _mi(cm, mat)
	var g := _on_ground(at)
	mi.rotation = Vector3(randf_range(-0.35, 0.35), randf() * TAU, randf_range(-0.35, 0.35))
	mi.position = g - Vector3(0, h, 0)
	_add(mi, 1.1 + delay, func(n, k, _d):
		var t: float = k * (1.1 + delay) - delay
		var up := smoothstep(0.0, 0.12, t) - smoothstep(0.75, 1.1, t)
		(n as Node3D).position = g + Vector3(0, h * (up - 0.55), 0))
	if not ice:
		_after(delay, func(): fx.call("burst", g + Vector3(0, 0.3, 0), Color(0.6, 0.5, 0.38), 6, 4.0))

## Lingkaran sihir berputar di tanah.
func circle(at: Vector3, r: float, col: Color, dur := 1.0) -> void:
	_snd("charge", at, -12.0, 1.3)
	var mat := _mat("ground", col, {"kind": 1.0})
	var mi := _mi(_drape(at, r), mat)
	mi.position = at
	_add(mi, dur, func(_n, k, _d):
		mat.set_shader_parameter("prog", smoothstep(0.0, 0.25, k))
		mat.set_shader_parameter("a", 1.0 - smoothstep(0.7, 1.0, k)))

## Kubah pelindung di sekitar pemain.
func dome(col: Color, r := 1.6, dur := 1.6) -> void:
	_snd("buff", p.position if p else Vector3.ZERO, -3.0)
	var sm := SphereMesh.new()
	sm.radius = 1.0
	sm.height = 2.0
	var mat := _mat("dome", col)
	var mi := _mi(sm, mat)
	_add(mi, dur, func(n, k, _d):
		(n as Node3D).position = p.position + Vector3(0, 1.0, 0)
		(n as Node3D).scale = Vector3.ONE * r * (0.4 + 0.6 * smoothstep(0.0, 0.2, k))
		mat.set_shader_parameter("a", 1.0 - smoothstep(0.55, 1.0, k)))

## Partikel naik mengelilingi pemain (aura buff).
func aura(col: Color, dur := 1.2) -> void:
	_snd("buff", p.position if p else Vector3.ZERO, -6.0)
	var t := CPUParticles3D.new()
	t.amount = 34
	t.lifetime = 0.8
	t.emission_shape = CPUParticles3D.EMISSION_SHAPE_RING
	t.emission_ring_axis = Vector3.UP
	t.emission_ring_radius = 1.0
	t.emission_ring_inner_radius = 0.6
	t.emission_ring_height = 0.2
	t.direction = Vector3.UP
	t.spread = 8.0
	t.gravity = Vector3(0, 2.0, 0)
	t.initial_velocity_min = 2.0
	t.initial_velocity_max = 4.0
	t.scale_amount_min = 0.6
	t.scale_amount_max = 1.2
	var bm := BoxMesh.new()
	bm.size = Vector3(0.05, 0.45, 0.05)
	bm.material = fx.call("_unlit", col)
	t.mesh = bm
	_add(t, dur, func(n, k, _d):
		(n as Node3D).position = p.position
		if k > 0.45:
			(n as CPUParticles3D).emitting = false)

## Pedang cahaya raksasa jatuh menancap di tanah.
func giant_sword(at: Vector3, h: float, col: Color, cb := Callable(), lean := 0.0) -> void:
	_snd("slash_big", at, 3.0, 0.7)
	h = _g(h)
	var root := Node3D.new()
	var glow := _solid_mat(col.lightened(0.35), 2.2, 0.2)
	var gold := _solid_mat(Color(1.0, 0.8, 0.35), 0.9, 0.3)
	var blade := PrismMesh.new()
	blade.size = Vector3(h * 0.13, h * 0.12, h * 0.03)
	var tip := _mi(blade, glow)
	tip.rotation.x = PI
	tip.position.y = h * 0.06
	root.add_child(tip)
	for q in [[Vector3(h * 0.13, h * 0.62, h * 0.03), h * 0.43, glow], [Vector3(h * 0.4, h * 0.05, h * 0.06), h * 0.76, gold], [Vector3(h * 0.05, h * 0.2, h * 0.05), h * 0.88, gold]]:
		var bm := BoxMesh.new()
		bm.size = q[0]
		var mi := _mi(bm, q[2])
		mi.position.y = q[1]
		root.add_child(mi)
	root.rotation = Vector3(lean, randf() * TAU, 0)
	var from := at + Vector3(0, h * 2.2 + 4.0, 0)
	root.position = from
	var fall := 0.26
	_add(root, 1.3, func(n, k, _d):
		var t: float = k * 1.3
		var u := minf(t / fall, 1.0)
		(n as Node3D).position = from.lerp(at - Vector3(0, h * 0.18, 0), u * u)
		(n as Node3D).scale = Vector3.ONE * (1.0 - smoothstep(0.85, 1.0, k)))
	_after(fall, cb)

## Hujan panah di lingkaran r.
func arrow_rain(at: Vector3, r: float, n: int, sec: float, fire := false) -> void:
	_snd("arrows", at, 0.0)
	for i in n:
		_after(sec * i / n, func():
			var a := randf() * TAU
			var d := sqrt(randf()) * r
			var q := _on_ground(at + Vector3(cos(a) * d, 0, sin(a) * d))
			_arrow(q + Vector3(-2.0, 13.0, -1.0), q, 0.22, Color(1.0, 0.55, 0.2) if fire else Color(0.8, 1.0, 0.75)))

func _arrow(from: Vector3, to: Vector3, dur: float, col: Color, w := 0.05) -> void:
	var cm := CylinderMesh.new()
	cm.top_radius = w
	cm.bottom_radius = w
	cm.height = 1.5 + w * 14.0
	cm.radial_segments = 5
	var mi := _mi(cm, fx.call("_unlit", col))
	var dir := (to - from).normalized()
	mi.basis = Basis(Quaternion(Vector3.UP, dir))
	mi.position = from
	_add(mi, dur + 0.25, func(nd, k, _d): (nd as Node3D).position = from.lerp(to, minf(k * (dur + 0.25) / dur, 1.0)))
	_after(dur, func(): fx.call("burst", to + Vector3(0, 0.2, 0), col, 5, 3.0))

## Angin puting beliung mengelilingi titik (atau pemain bila follow).
func tornado(at: Vector3, r: float, col: Color, dur: float, follow := false) -> void:
	_snd("wind", at, 2.0, 0.75)
	for i in 5:
		var mat := _mat("arc", col, {"prog": 0.78})
		var mi := _mi(_arc_mesh(5.2, 0.3), mat)
		var rr := r * (0.45 + 0.14 * i)
		var spin := 13.0 - i * 1.4
		var h := 0.4 + i * 0.75
		var a0 := randf() * TAU
		_add(mi, dur, func(n, k, _d):
			var c: Vector3 = p.position if follow else at
			(n as Node3D).position = c + Vector3(0, h, 0)
			(n as Node3D).basis = Basis(Vector3.UP, a0 + spin * dur * k) * Basis(Vector3(1, 0, 0), 0.14) * Basis().scaled(Vector3.ONE * rr)
			mat.set_shader_parameter("a", smoothstep(0.0, 0.12, k) * (1.0 - smoothstep(0.75, 1.0, k))))

## Butiran salju / kelopak berputar di area.
func flakes(at: Vector3, r: float, col: Color, dur: float, amount := 70, spinr := 5.0) -> void:
	var t := CPUParticles3D.new()
	t.amount = amount
	t.lifetime = 1.1
	t.preprocess = 0.4
	t.emission_shape = CPUParticles3D.EMISSION_SHAPE_RING
	t.emission_ring_axis = Vector3.UP
	t.emission_ring_radius = r
	t.emission_ring_inner_radius = 0.4
	t.emission_ring_height = 4.0
	t.direction = Vector3(1, -0.4, 0)
	t.spread = 60.0
	t.gravity = Vector3(0, -3.0, 0)
	t.orbit_velocity_min = 0.0
	t.tangential_accel_min = spinr
	t.tangential_accel_max = spinr * 1.6
	t.initial_velocity_min = 2.0
	t.initial_velocity_max = 5.0
	t.angle_max = 360.0
	t.angular_velocity_max = 240.0
	t.scale_amount_min = 0.07
	t.scale_amount_max = 0.18
	var bm := PrismMesh.new()
	bm.size = Vector3(1, 1, 0.15)
	bm.material = fx.call("_unlit", col)
	t.mesh = bm
	t.position = at + Vector3(0, 2.4, 0)
	_add(t, dur + 0.9, func(n, k, _d):
		if k * (dur + 0.9) > dur:
			(n as CPUParticles3D).emitting = false)

func _after(t: float, cb: Callable) -> void:
	if cb.is_valid():
		p.call("_later", maxf(t, 0.0), cb)

# ---------------------------------------------------------------------------
# Gerak badan
# ---------------------------------------------------------------------------

func _pose(names: Array, speed := 1.3, blend := 0.06) -> void:
	Chars.play_any(p.get("anim"), names, blend, speed, true)

func _swing(i: int, speed := 1.7) -> void:
	var combo: Array = p.get("cdata")["combo"]
	_pose([combo[i % combo.size()]], speed)
	p.call("_class_trail", 1.4)

func _fwd() -> Vector3:
	return Vector3(sin(p.get("yaw")), 0, cos(p.get("yaw")))

func _chest() -> Vector3:
	return p.position + Vector3(0, 1.1 + float(p.call("seat_y")), 0)

## Tebasan pemain ke-i (sudut bidang bergantian) sambil mengayun.
func _slash_at(i: int, r: float, col: Color, speed := 1.8) -> void:
	_swing(i, speed)
	var rolls := [0.7, -0.7, 0.05, 1.45, -0.25, 1.0, -1.1, 0.35]
	cut(_chest() + _fwd() * 0.4, p.get("yaw"), rolls[i % rolls.size()], r, col, 3.6, 0.27, 1.0 if i % 2 == 0 else -1.0)

## Melompat lalu menghujam: cb dipanggil saat mendarat.
func _plunge(cb: Callable, up := 9.5) -> void:
	p.set("airborne", true)
	p.set("jump_v", up)
	p.set("jump_h", 0.02)
	_pose(["2H_Melee_Attack_Chop", "1H_Melee_Attack_Jump_Chop", "1H_Melee_Attack_Chop"], 1.45)
	p.set("iframe", maxf(p.get("iframe"), 0.8))
	_after(up * 2.0 / 24.0, cb)

## Bergeser cepat ke dekat titik (untuk tarian pedang / sergapan).
func _step_to(to: Vector3, dur := 0.12) -> void:
	var d := Vector3(to.x - p.position.x, 0, to.z - p.position.z)
	if d.length() < 0.4:
		return
	p.set("dodge_dir", d.normalized())
	p.set("dodge_t", dur)
	p.set("dodge_spd", d.length() / dur)
	p.set("iframe", maxf(p.get("iframe"), dur + 0.15))
	p.call("face_point", to + d.normalized())

# ---------------------------------------------------------------------------
# Skill penyerang. c = {target, center, r (m), col, hit: Callable(bagian)} ; hit(n) = 1/n damage total.
# ---------------------------------------------------------------------------

## Sambungan ke target tambahan: peluru cahaya dari tangan (jarak jauh) atau tebasan melompat dari target utama (jarak dekat).
func branch(to: Node3D, from: Node3D, col: Color, melee: bool) -> void:
	var goal := to.position + Vector3(0, float(to.get("height")) * 0.55, 0)
	if melee:
		var a := atan2(goal.x - p.position.x, goal.z - p.position.z)
		cut(goal, a, randf_range(-0.9, 0.9), 2.2, col.lightened(0.25), 2.6, 0.28)
		boom(goal, 0.8, col, 0.25)
		return
	var st: Vector3 = _chest() + _fwd() * 0.6 + Vector3(0, 0.3, 0)
	ball(st, goal, 0.20, col.lightened(0.2), randf_range(-1.4, 1.6), func(): boom(goal, 0.9, col, 0.28), 30.0)

## Skill id dengan level c.lv (1-4). Level 2-4 menambah babak gerak baru dan membesarkan efek (skilldance.gd).
func play(id: String, c: Dictionary) -> void:
	var lv := clampi(int(c.get("lv", 1)), 1, 4)
	grow = Dance.GROW[lv]
	if id == "BLACK_ROSE":
		var sec: float = dance.call("requiem", lv, maxf(c["r"], 4.0), Color(0.62, 0.25, 0.95), c["hit"])
		p.set("busy", sec)
		p.set("cast_t", sec)
		return
	if lv <= 1:
		_choreo(id, c)
		return
	var st := Dance.style(id, bool(c.get("melee", true)))
	var share: float = Dance.SHARE[lv]
	var hit: Callable = c["hit"]
	c = c.duplicate()
	c["hit"] = func(n: float): hit.call(n / (1.0 - share))
	var bonus := func(part: float): hit.call(1.0 / maxf(share * part, 0.001))
	var tg = c["target"]
	var at := _on_ground(p.position if bool(c.get("self", false)) else c["center"])
	var aim := func() -> Vector3:
		if is_instance_valid(tg):
			return tg.position + Vector3(0, float(tg.get("height")) * 0.55, 0)
		return at + Vector3(0, 0.8, 0)
	var r := maxf(c["r"], 2.8)
	var col: Color = c["col"]
	if id in Dance.LEAD:
		# pembuka: putaran dan pusaran tebasan, lalu skill utamanya
		var open := 0.22 + 0.13 * lv
		p.set("busy", open + 0.1)
		p.set("cast_t", open + 0.1)
		dance.call("_twirl", col, r * 0.5 + 1.5)
		for i in lv + 1:
			_after(0.24 + 0.09 * i, func():
				dance.call("ghost", col, 0.45, Vector3(sin(i * 2.1), 0.2, cos(i * 2.1)) * 1.5)
				_slash_at(i + 2, 3.0 + 0.3 * i, col, 2.4)
				bonus.call(1.0 / (lv + 1)))
		_after(open, func():
			if not is_instance_valid(c["target"]):
				c["target"] = null
			var b := _choreo(id, c)
			if lv >= 3:
				_after(b + 0.02, func():
					var g := _on_ground(p.position)
					pillar(g, r * 0.3, 7.0 + lv, col, 0.9)
					dance.call("_star", g, r * 1.2, col, 4 + lv)))
		return
	var b := _choreo(id, c)
	if st == "MAGIC":
		dance.call("orbs", lv, Dance.element(id, col)[1], b + 0.1)
	elif lv >= 3:
		for i in lv:
			_after(b * (i + 0.5) / lv, func(): dance.call("ghost", col, 0.38))
	var more := Dance.length(st, lv)
	p.set("busy", b + more)
	p.set("cast_t", b + more)
	_after(b, func(): dance.call("encore", st, id, lv, at, r, col, aim, bonus))

func _choreo(id: String, c: Dictionary) -> float:
	var col: Color = c["col"]
	var r: float = maxf(c["r"], 2.4)
	var hit: Callable = c["hit"]
	var tg: Node3D = c["target"]
	var at: Vector3 = _on_ground(c["center"])
	var aim := func() -> Vector3:
		if tg and is_instance_valid(tg):
			return tg.position + Vector3(0, float(tg.get("height")) * 0.55, 0)
		return at + Vector3(0, 0.8, 0)
	var hand := func() -> Vector3: return _chest() + _fwd() * 0.6 + Vector3(0, 0.3, 0)
	var fire := Color(1.0, 0.45, 0.12)
	var ice := Color(0.55, 0.85, 1.0)
	var light := Color(1.0, 0.80, 0.30)
	var volt := Color(0.32, 0.58, 1.0)
	var dark := Color(0.62, 0.25, 0.95)
	var wind := Color(0.38, 1.0, 0.62)
	var busy := 0.7
	match id:
		# ---- skill dasar tiap job
		"BASIC_SWORDSMAN":
			# lima tebasan lalu melompat dan menghujam: tanah retak bergelombang
			busy = 1.75
			for i in 5:
				_after(0.13 * i, func():
					_slash_at(i, 3.0, col, 2.1)
					hit.call(9))
			_after(0.7, func(): _plunge(func():
				var q := _on_ground(p.position + _fwd() * 1.6)
				quake(q, 6.0, col)
				cut(_chest() + _fwd(), p.get("yaw"), PI * 0.5, 4.2, col.lightened(0.3), 2.8, 0.3)
				hit.call(2.25)))
		"BASIC_KNIGHT":
			# hantam perisai, tebas, lalu putaran bercahaya
			busy = 1.25
			_pose(["Block_Attack", "1H_Melee_Attack_Stab"], 1.7)
			dome(col, 1.4, 0.6)
			_after(0.18, func():
				boom(_chest() + _fwd() * 1.2, 1.3, col, 0.3)
				hit.call(4))
			_after(0.38, func():
				_slash_at(1, 3.0, col)
				hit.call(4))
			_after(0.62, func():
				_pose(["2H_Melee_Attack_Spinning", "2H_Melee_Attack_Spin"], 1.2)
				for k in 2:
					cut(_chest() - Vector3(0, 0.2 - k * 0.4, 0), float(p.get("yaw")) + k * PI, 0.06, 5.4, col, 5.6, 0.42)
				crack(_on_ground(p.position), 5.0, col, 0.9)
				hit.call(2))
		"BASIC_ASSASSIN":
			# muncul-hilang di empat sisi target lalu tusukan akhir
			busy = 1.0
			for i in 4:
				_after(0.13 * i, func():
					var o: Vector3 = aim.call()
					dust(p.position, 0.4, Color(0.25, 0.1, 0.4, 0.6), 0.5, 8)
					var a := i * TAU * 0.4 + float(p.get("yaw"))
					_step_to(o + Vector3(sin(a), 0, cos(a)) * 1.7, 0.08)
					_slash_at(i, 2.0, col, 2.4)
					hit.call(7))
			_after(0.62, func():
				var o: Vector3 = aim.call()
				p.call("face_point", o)
				_pose(["Dualwield_Melee_Attack_Stab"], 1.9)
				for k in 2:
					cut(o, p.get("yaw"), 0.8 if k == 0 else -0.8, 2.6, col.lightened(0.2), 3.0, 0.32)
				boom(o, 1.5, dark, 0.35)
				hit.call(2.33))
		"BASIC_ARCHER":
			# tiga gelombang panah melebar
			busy = 1.1
			for w in 3:
				_after(0.26 * w, func():
					_pose(["2H_Ranged_Shoot"], 2.2)
					var o: Vector3 = hand.call()
					var t: Vector3 = aim.call()
					for k in 5:
						var dir := (t - o).rotated(Vector3.UP, (k - 2) * 0.13)
						_arrow(o, o + dir, 0.24, Color(0.75, 1.0, 0.6), 0.035)
					_after(0.24, func(): hit.call(3)))
		"BASIC_MAGE":
			# hujan bola api beruntun, diakhiri bola besar
			busy = 1.3
			_pose(["Spellcast_Long", "Spellcast_Raise"], 1.5)
			circle(at, r, fire, 1.5)
			for i in 7:
				_after(0.22 + 0.11 * i, func():
					var a := i * 2.4
					var q := _on_ground(at + Vector3(cos(a), 0, sin(a)) * r * (0.25 + 0.08 * i))
					ball(q + Vector3(-3.0, 12.0, -2.0), q, 0.42, fire, 0.0, func():
						boom(q + Vector3(0, 0.4, 0), 1.7, fire, 0.35)
						hit.call(14), 30.0))
			_after(1.05, func():
				ball(at + Vector3(-4.0, 16.0, -3.0), at, 1.1, fire, 0.0, func():
					boom(at + Vector3(0, 0.8, 0), r * 0.9, fire, 0.55)
					crack(at, r, fire)
					main.call("shake", 0.45)
					hit.call(2), 30.0))
		"BASIC_CLERIC":
			busy = 0.9
			_pose(["Spellcast_Raise"], 1.6)
			circle(p.position, 6.0, light, 1.3)
			pillar(p.position, 1.5, 7.0, light, 1.0, 0.25)
			flakes(p.position, 4.0, Color(1.0, 0.95, 0.7), 0.6, 40, 2.0)
			_after(0.4, func():
				fx.call("ring", p.position, light, 6.0, 0.5)
				hit.call(1))
		# ---- gulungan sihir
		"GALE_BLADE":
			for i in 3:
				_after(0.16 * i, func():
					_swing(i, 2.0)
					wave(hand.call(), aim.call(), wind, 1.7, [0.7, -0.7, 0.0][i], func(): hit.call(3)))
			busy = 0.8
		"FIREBALL":
			for i in 3:
				_after(0.18 * i, func():
					_pose(["Spellcast_Shoot", "1H_Melee_Attack_Slice_Horizontal"], 2.0)
					ball(hand.call(), aim.call(), 0.36 + 0.14 * i, fire, 1.0 + i * 0.4, func():
						boom(aim.call(), r * (0.45 + 0.27 * i), fire, 0.45)
						hit.call(3)))
			_after(0.95, func(): crack(at, r * 0.9, fire))
			busy = 0.8
		"FROST_NOVA":
			_pose(["Spellcast_Raise", "Cheer"], 1.9)
			circle(p.position, r, ice, 1.2)
			flakes(p.position, r * 0.8, Color(0.8, 0.95, 1.0), 0.8)
			_after(0.35, func():
				for ring in 3:
					var n := 7 + ring * 5
					for k in n:
						var a := k * TAU / n + ring * 0.3
						spike(p.position + Vector3(cos(a), 0, sin(a)) * r * (0.32 + 0.3 * ring), randf_range(1.1, 1.9) + ring * 0.25, true, ring * 0.09)
				fx.call("ring", p.position, ice, r, 0.45)
				_flash(_chest(), ice, 6.0, 12.0, 0.4)
				hit.call(1))
			busy = 0.9
		"STONE_SPIKE":
			_pose(["Unarmed_Melee_Attack_Kick", "1H_Melee_Attack_Chop"], 1.5)
			var from := p.position
			_after(0.22, func():
				main.call("shake", 0.3)
				for i in 7:
					var q := from.lerp(at, (i + 1) / 8.0)
					spike(q, 0.9 + i * 0.12, false, i * 0.05)
				_after(0.38, func():
					for k in 8:
						var a := k * TAU / 8.0
						spike(at + Vector3(cos(a), 0, sin(a)) * r * 0.55, 1.9, false)
					spike(at, 3.2, false)
					quake(at, r, Color(0.9, 0.65, 0.35))
					hit.call(1)))
			busy = 0.9
		"THUNDER_STRIKE":
			# langit menggelap, petir kecil di sekeliling lalu sambaran utama
			_pose(["Spellcast_Raise", "Cheer"], 1.7)
			circle(at, r, volt, 1.4)
			dust(at + Vector3(0, 9.0, 0), r * 0.8, Color(0.16, 0.18, 0.28, 0.75), 1.3, 26)
			for i in 5:
				_after(0.3 + 0.1 * i, func():
					var a := i * 2.5
					bolt(_on_ground(at + Vector3(cos(a), 0, sin(a)) * r * 0.75), volt, 13.0, 0.3)
					hit.call(12))
			_after(0.92, func():
				bolt(at, volt, 18.0, 0.95)
				bolt(at, volt, 18.0, 0.6)
				boom(at + Vector3(0, 0.5, 0), r * 0.7, volt, 0.4)
				crack(at, r, volt, 1.4)
				main.call("shake", 0.55)
				hit.call(1.72))
			busy = 1.1
		"HOLY_LANCE", "CL_PURIFY":
			_pose(["Throw", "Spellcast_Shoot"], 1.8)
			circle(_on_ground(aim.call()), 2.2, light, 1.0)
			_after(0.28, func():
				var o: Vector3 = hand.call() + Vector3(0, 1.6, 0)
				_arrow(o, aim.call(), 0.2, light, 0.14)
				_after(0.2, func():
					boom(aim.call(), 1.8, light, 0.4)
					pillar(_on_ground(aim.call()), 0.9, 9.0, light, 0.9, 0.2)
					hit.call(1)))
		# ---- Swordsman
		"SW_VARC":
			_pose(["2H_Melee_Attack_Chop"], 1.9)
			_after(0.2, func():
				cut(_chest() + _fwd() * 0.8, p.get("yaw"), PI * 0.5, 3.4, wind, 3.2, 0.3)
				wave(hand.call(), aim.call(), wind, 1.8, PI * 0.5, func(): hit.call(1)))
		"SW_HSQUARE":
			# empat tebasan membentuk persegi
			busy = 1.0
			for i in 4:
				_after(0.17 * i, func():
					p.set("yaw", float(p.get("yaw")) + PI * 0.5)
					_swing(i, 2.1)
					cut(_chest(), p.get("yaw"), 0.05, r, col, 2.6, 0.35)
					hit.call(4))
			_after(0.75, func(): fx.call("ring", p.position, col, r, 0.4))
		"SW_SONIC", "KN_CHARGE":
			var cc := light if id == "KN_CHARGE" else Color(0.6, 0.85, 1.0)
			_pose(["1H_Melee_Attack_Stab" if id == "KN_CHARGE" else "2H_Melee_Attack_Stab"], 1.9)
			var o0 := _chest()
			_step_to(aim.call() - _fwd() * 1.5, 0.2)
			for k in 5:
				_after(0.04 * k, func(): fx.call("ring", p.position + Vector3(0, 0.9, 0), cc, 1.1, 0.25))
			_after(0.2, func():
				_zap(o0, _chest(), cc, 0.5, 0.3, 3)
				boom(aim.call(), 1.9, cc, 0.35)
				crack(_on_ground(aim.call()), 2.6, cc)
				if id == "KN_CHARGE":
					pillar(_on_ground(aim.call()), 1.0, 7.0, light, 0.7, 0.2)
				main.call("shake", 0.35)
				hit.call(1))
		"SW_OCTAVE", "AS_THOUSAND":
			# rentetan tebasan ke satu musuh
			var n := 8 if id == "SW_OCTAVE" else 14
			var gap := 0.1 if n == 8 else 0.07
			var sc := Color(0.7, 0.9, 1.0) if n == 8 else dark
			busy = n * gap + 0.35
			for i in n:
				_after(gap * i, func():
					if i % 2 == 0 or n == 8:
						_swing(i, 2.8)
					if n > 8 and i % 3 == 0:
						var a := i * 1.9
						_step_to(aim.call() + Vector3(sin(a), 0, cos(a)) * 1.6, 0.06)
						p.call("face_point", aim.call())
					cut(aim.call() + Vector3(randf_range(-0.4, 0.4), randf_range(-0.4, 0.5), 0), float(p.get("yaw")) + randf_range(-0.5, 0.5), randf_range(-1.5, 1.5), 1.9, sc, 2.8, 0.22, 1.0 if i % 2 == 0 else -1.0)
					hit.call(n))
			_after(n * gap + 0.05, func(): boom(aim.call(), 2.0, sc, 0.35))
		"SW_STARBURST":
			# tarian dua warna di tengah kerumunan, 16 tebasan, ditutup ledakan bintang
			busy = 1.9
			circle(at, r, Color(0.4, 0.75, 1.0), 1.9)
			for i in 16:
				_after(0.09 * i, func():
					if i % 4 == 0:
						var a := i * 1.3
						_step_to(at + Vector3(sin(a), 0, cos(a)) * r * 0.45, 0.08)
					_swing(i, 3.0)
					var sc := Color(0.45, 0.8, 1.0) if i % 2 == 0 else Color(1.0, 0.85, 0.45)
					cut(_chest(), float(p.get("yaw")) + i * 0.8, [0.7, -0.7, 0.1, 1.3][i % 4], 3.2, sc, 3.4, 0.25, 1.0 if i % 2 == 0 else -1.0)
					hit.call(24))
			_after(1.5, func():
				_pose(["2H_Melee_Attack_Spinning"], 1.4)
				for k in 8:
					var a := k * TAU / 8.0
					wave(_chest(), _chest() + Vector3(sin(a), 0, cos(a)) * r, Color(0.5, 0.85, 1.0), 1.3, PI * 0.5)
				boom(_chest(), r * 0.6, Color(0.5, 0.8, 1.0), 0.5)
				main.call("shake", 0.45)
				hit.call(3))
		"SW_TEMPEST":
			# berputar di dalam badai pedang
			busy = 1.6
			_pose(["2H_Melee_Attack_Spin"], 1.6)
			tornado(p.position, r * 0.8, wind, 1.5, true)
			dust(p.position, r * 0.6, Color(0.7, 0.8, 0.7, 0.4), 1.2)
			for i in 7:
				_after(0.2 * i, func():
					cut(_chest() + Vector3(0, randf_range(-0.4, 0.5), 0), i * 1.7, 0.08, r * 0.75, wind, 5.4, 0.36)
					hit.call(7))
		# ---- Knight
		"KN_BASH":
			_pose(["Block_Attack", "1H_Melee_Attack_Stab"], 1.8)
			_step_to(aim.call() - _fwd() * 1.4, 0.12)
			_after(0.2, func():
				boom(aim.call(), 1.6, Color(1.0, 0.8, 0.45), 0.3)
				fx.call("ring", aim.call(), Color(1.0, 0.85, 0.5), 2.4, 0.3)
				for k in 4:
					var a := k * TAU / 4.0
					fx.call("burst", aim.call() + Vector3(cos(a) * 0.5, 1.0, sin(a) * 0.5), Color(1.0, 0.95, 0.4), 4, 2.0)
				main.call("shake", 0.3)
				hit.call(1))
		"KN_SMASH":
			busy = 1.2
			_plunge(func():
				quake(p.position, r, Color(1.0, 0.7, 0.35))
				for k in 10:
					var a := k * TAU / 10.0
					spike(p.position + Vector3(cos(a), 0, sin(a)) * r * 0.75, 1.3, false, 0.05)
				hit.call(1))
		"KN_ROAR":
			_pose(["Cheer"], 1.7)
			for k in 4:
				_after(0.13 * k, func(): fx.call("ring", _chest(), Color(1.0, 0.5, 0.25), r * (0.4 + 0.2 * k), 0.4))
			aura(Color(1.0, 0.5, 0.25))
			_after(0.3, func():
				main.call("shake", 0.4)
				hit.call(1))
		"KN_JUDGE":
			_pose(["Spellcast_Raise", "Cheer"], 1.7)
			busy = 1.0
			circle(at, r, light, 1.5)
			for k in 4:
				_after(0.25 + 0.08 * k, func():
					var a := k * TAU / 4.0 + 0.4
					giant_sword(_on_ground(at + Vector3(cos(a), 0, sin(a)) * r * 0.65), 2.6, light, func(): hit.call(12)))
			_after(0.72, func(): giant_sword(at, 8.0, light, func():
				quake(at, r, light)
				pillar(at, 1.6, 11.0, light, 0.9, 0.2)
				hit.call(1.5)))
		# ---- Assassin
		"AS_BACKSTAB", "AS_STEP":
			dust(p.position, 0.6, Color(0.2, 0.08, 0.35, 0.7), 0.6, 14)
			var f: Vector3 = aim.call() - p.position
			f.y = 0.0
			_step_to(p.position + f + f.normalized() * 1.5, 0.12)
			_after(0.16, func():
				p.call("face_point", aim.call())
				_pose(["Dualwield_Melee_Attack_Stab"], 2.2)
				dust(p.position, 0.5, Color(0.2, 0.08, 0.35, 0.6), 0.5, 10)
				cut(aim.call(), p.get("yaw"), PI * 0.5 if id == "AS_BACKSTAB" else 0.6, 2.2, dark, 3.0, 0.3)
				if id == "AS_STEP":
					cut(aim.call(), p.get("yaw"), -0.6, 2.2, Color(1.0, 0.35, 0.5), 3.0, 0.32, -1.0)
				boom(aim.call(), 1.1, dark, 0.3)
				hit.call(1))
		"AS_VENOM":
			var ven := Color(0.45, 1.0, 0.3)
			for i in 2:
				_after(0.16 * i, func():
					_swing(i, 2.2)
					cut(aim.call(), p.get("yaw"), 0.7 - 1.4 * i, 1.9, ven, 2.8, 0.28)
					hit.call(2))
			_after(0.36, func():
				dust(_on_ground(aim.call()), 1.2, Color(0.35, 0.8, 0.2, 0.5), 1.1)
				boom(aim.call(), 1.2, ven, 0.4))
		"AS_SMOKE":
			_pose(["Throw"], 2.0)
			_after(0.22, func():
				for k in 3:
					dust(p.position, r * (0.35 + 0.25 * k), Color(0.3, 0.28, 0.36, 0.8), 1.5, 26)
				boom(p.position + Vector3(0, 0.5, 0), 2.0, dark, 0.35)
				hit.call(1))
		"AS_FAN":
			busy = 0.9
			_pose(["Dualwield_Melee_Attack_Slice", "Throw"], 1.6)
			for w in 2:
				_after(0.15 + 0.22 * w, func():
					for k in 12:
						var a := (k + 0.5 * w) * TAU / 12.0
						_arrow(_chest(), _on_ground(p.position + Vector3(sin(a), 0, cos(a)) * r) + Vector3(0, 0.6, 0), 0.22, Color(0.85, 0.9, 1.0), 0.03)
					cut(_chest(), p.get("yaw"), 0.0, 2.2, Color(0.8, 0.85, 1.0), 5.6, 0.3)
					_after(0.16, func(): hit.call(2)))
		"AS_DEATHMARK":
			_pose(["Spellcast_Shoot", "Throw"], 1.6)
			circle(at, r, Color(1.0, 0.15, 0.3), 1.3)
			for k in 3:
				_after(0.3 + 0.12 * k, func(): cut(at + Vector3(0, 1.2, 0), k * 1.05, 1.2 - k * 1.2, r * 0.7, Color(0.9, 0.15, 0.4), 3.4, 0.3))
			_after(0.75, func():
				boom(at + Vector3(0, 1.0, 0), r * 0.65, dark, 0.45)
				crack(at, r, Color(1.0, 0.15, 0.35))
				dust(at, r * 0.5, Color(0.25, 0.05, 0.25, 0.6))
				hit.call(1))
			busy = 0.9
		# ---- Mage
		"MG_MISSILE":
			for i in 4:
				_after(0.1 * i, func():
					if i % 2 == 0:
						_pose(["Spellcast_Shoot"], 2.4)
					ball(hand.call() + Vector3(0, 0.3 * (i % 2), 0), aim.call(), 0.22, Color(0.55, 0.6, 1.0), [1.2, -0.4, 2.0, 0.4][i], func():
						boom(aim.call(), 0.9, Color(0.55, 0.6, 1.0), 0.28)
						hit.call(4)))
		"MG_PILLAR":
			_pose(["Spellcast_Raise"], 1.7)
			circle(at, r, fire, 1.0)
			for k in 3:
				_after(0.35 + 0.16 * k, func():
					pillar(at, r * (0.35 + 0.18 * k), 6.0 + 1.5 * k, fire, 0.75)
					fx.call("burst", at + Vector3(0, 0.5, 0), fire, 18, 8.0)
					hit.call(3))
			_after(0.7, func(): crack(at, r, fire))
			busy = 0.9
		"MG_LANCE":
			_pose(["Spellcast_Shoot"], 1.7)
			for i in 3:
				_after(0.12 + 0.1 * i, func():
					_arrow(hand.call() + Vector3((i - 1) * 0.7, 0.8, 0), aim.call(), 0.2, ice, 0.09)
					_after(0.2, func():
						boom(aim.call(), 1.0, ice, 0.3)
						hit.call(3)))
			_after(0.6, func():
				for k in 6:
					var a := k * TAU / 6.0
					spike(aim.call() + Vector3(cos(a), 0, sin(a)) * 1.1, 1.4, true))
		"MG_CHAIN":
			_pose(["Spellcast_Shoot"], 1.7)
			_after(0.2, func():
				var prev: Vector3 = hand.call()
				var list: Array = main.call("monsters_near", at, r)
				if tg and is_instance_valid(tg):
					list.erase(tg)
					list.push_front(tg)
				for i in mini(list.size(), 8):
					var q: Vector3 = (list[i] as Node3D).position + Vector3(0, float(list[i].get("height")) * 0.6, 0)
					var o := prev
					_after(0.09 * i, func():
						_zap(o, q, volt, 0.4, 0.45, 6)
						_flash(q, volt, 5.0, 7.0)
						fx.call("burst", q, volt, 10, 6.0))
					prev = q
				_after(0.18, func(): hit.call(2))
				_after(0.5, func():
					bolt(at, volt, 14.0, 0.5)
					hit.call(2)))
			busy = 0.9
		"MG_METEOR":
			busy = 1.3
			_pose(["Spellcast_Long", "Spellcast_Raise"], 1.4)
			circle(at, r, fire, 1.6)
			for i in 5:
				_after(0.3 + 0.12 * i, func():
					var a := i * 2.6
					var q := _on_ground(at + Vector3(cos(a), 0, sin(a)) * r * 0.75)
					ball(q + Vector3(-4, 14, -3), q, 0.5, fire, 0.0, func():
						boom(q, 1.8, fire, 0.35)
						hit.call(12), 28.0))
			_after(0.85, func(): ball(at + Vector3(-9, 24, -7), at, 2.1, fire, 0.0, func():
				boom(at + Vector3(0, 1.0, 0), r, fire, 0.7)
				quake(at, r * 1.1, fire)
				pillar(at, r * 0.4, 7.0, fire, 0.9)
				main.call("shake", 0.8)
				hit.call(1.72), 32.0))
		"MG_BLIZZARD":
			busy = 1.4
			_pose(["Spellcast_Long", "Spellcast_Raise"], 1.5)
			circle(p.position, r, ice, 2.2)
			flakes(p.position, r, Color(0.85, 0.95, 1.0), 1.7, 130, 9.0)
			tornado(p.position, r, ice, 1.8)
			for i in 6:
				_after(0.25 + 0.22 * i, func():
					for k in 5:
						var a := randf() * TAU
						var q := p.position + Vector3(cos(a), 0, sin(a)) * r * sqrt(randf())
						spike(q, randf_range(1.0, 2.2), true)
					hit.call(6))
		# ---- Archer
		"AR_POWER", "AR_PIERCE":
			var pc := wind if id == "AR_POWER" else volt
			_pose(["2H_Ranged_Aiming", "2H_Ranged_Shoot"], 1.4)
			fx.call("ring", hand.call(), pc, 0.9, 0.3)
			_after(0.3, func():
				_pose(["2H_Ranged_Shoot"], 2.0)
				var o: Vector3 = hand.call()
				var t: Vector3 = aim.call()
				_arrow(o, t + (t - o).normalized() * 4.0, 0.2, pc, 0.1)
				if id == "AR_PIERCE":
					_zap(o, t + (t - o).normalized() * 6.0, volt, 0.35, 0.4, 7)
				for k in 3:
					_after(0.05 * k, func(): fx.call("ring", o.lerp(t, 0.3 + k * 0.3), pc, 0.8, 0.25))
				_after(0.16, func():
					boom(t, 1.4, pc, 0.35)
					hit.call(1)))
		"AR_MULTI":
			for w in 2:
				_after(0.24 * w, func():
					_pose(["2H_Ranged_Shoot"], 2.2)
					var o: Vector3 = hand.call()
					for k in 5:
						var a := k * TAU / 5.0 + w
						_arrow(o, _on_ground(at + Vector3(cos(a), 0, sin(a)) * r * 0.6) + Vector3(0, 0.7, 0), 0.25, wind, 0.045)
					_after(0.25, func(): hit.call(2)))
			busy = 0.8
		"AR_SNARE":
			_pose(["2H_Ranged_Shoot"], 1.8)
			_after(0.15, func():
				_arrow(hand.call(), aim.call(), 0.2, Color(0.85, 0.75, 0.45), 0.05)
				_after(0.2, func():
					var g := _on_ground(aim.call())
					circle(g, 2.0, Color(0.55, 0.85, 0.35), 1.6)
					for k in 7:
						var a := k * TAU / 7.0
						spike(g + Vector3(cos(a), 0, sin(a)) * 1.2, 1.1, false, 0.03 * k)
					hit.call(1)))
		"AR_STORM":
			busy = 1.2
			_pose(["2H_Ranged_Shoot"], 1.4)
			_after(0.12, func():
				for k in 5:
					_arrow(hand.call(), p.position + Vector3((k - 2) * 1.2, 14, 0) + _fwd() * 3.0, 0.3, wind, 0.045))
			circle(at, r, wind, 2.0)
			_after(0.45, func(): arrow_rain(at, r, 46, 1.2))
			for i in 5:
				_after(0.65 + 0.25 * i, func(): hit.call(5))
		"AR_PHOENIX":
			busy = 0.9
			_pose(["2H_Ranged_Aiming", "2H_Ranged_Shoot"], 1.3)
			aura(fire, 0.8)
			_after(0.35, func():
				_pose(["2H_Ranged_Shoot"], 1.8)
				_phoenix(hand.call(), at + Vector3(0, 1.0, 0), fire, func():
					boom(at + Vector3(0, 1.0, 0), r, fire, 0.6)
					pillar(at, r * 0.45, 9.0, fire, 1.0)
					crack(at, r, fire)
					main.call("shake", 0.5)
					hit.call(1)))
		# ---- Cleric
		"CL_SMITE":
			_pose(["Spellcast_Shoot"], 1.8)
			_after(0.2, func():
				var g := _on_ground(aim.call())
				pillar(g, 0.8, 10.0, light, 0.7, 0.15)
				bolt(g, light, 14.0, 0.35)
				boom(aim.call(), 1.2, light, 0.3)
				hit.call(1))
		"CL_NOVA":
			_pose(["Spellcast_Raise"], 1.8)
			circle(p.position, r, light, 1.1)
			_after(0.32, func():
				boom(_chest(), r * 0.85, light, 0.5)
				for k in 10:
					var a := k * TAU / 10.0
					_arrow(_chest(), _on_ground(p.position + Vector3(cos(a), 0, sin(a)) * r) + Vector3(0, 0.5, 0), 0.2, light, 0.06)
				fx.call("ring", p.position, light, r, 0.45)
				hit.call(1))
		"CL_CROSS":
			busy = 1.3
			_pose(["Spellcast_Long", "Spellcast_Raise"], 1.5)
			circle(p.position, r, light, 1.8)
			_after(0.4, func():
				for k in 4:
					var dir := _fwd().rotated(Vector3.UP, k * PI * 0.5)
					for i in 5:
						_after(0.06 * i, func(): pillar(_on_ground(p.position + dir * r * (0.2 + 0.19 * i)), 0.75, 6.5 - i * 0.5, light, 0.9, 0.2))
				hit.call(2)
				_after(0.45, func():
					pillar(p.position, 1.8, 12.0, light, 0.9, 0.2)
					main.call("shake", 0.35)
					hit.call(2)))
		_:
			# skill tanpa koreografi khusus: menurut jenisnya
			_pose([p.get("cdata")["skill"], p.get("cdata")["combo"][0]], 1.3)
			if c["r"] > 0.0:
				circle(at, r, col, 1.0)
				_after(0.35, func():
					boom(at + Vector3(0, 0.8, 0), r * 0.8, col, 0.45)
					crack(at, r, col)
					hit.call(1))
			else:
				_after(0.2, func():
					wave(hand.call(), aim.call(), col, 1.6, 0.4, func():
						boom(aim.call(), 1.2, col, 0.3)
						hit.call(1)))
	p.set("busy", busy)
	p.set("cast_t", busy)
	return busy

## Burung api: badan bola + sepasang sayap sabit yang mengepak.
func _phoenix(from: Vector3, to: Vector3, col: Color, cb: Callable) -> void:
	var yaw := atan2(to.x - from.x, to.z - from.z)
	var dur := clampf(from.distance_to(to) / 17.0, 0.25, 1.1)
	ball(from, to, 0.7, col, 1.5, Callable(), 17.0)
	for s in [-1.0, 1.0]:
		var mat := _mat("arc", col, {"prog": 0.75})
		var mi := _mi(_arc_mesh(2.2, 0.75), mat)
		_add(mi, dur, func(n, k, _d):
			var q := from.lerp(to, k)
			q.y += sin(k * PI) * 1.5
			var flap := sin(k * 22.0) * 0.45
			(n as Node3D).basis = Basis(Vector3.UP, yaw) * Basis(Vector3(0, 0, 1), s * flap) * Basis(Vector3.UP, s * PI * 0.5) * Basis().scaled(Vector3(2.0, 2.0, 2.6))
			(n as Node3D).position = q)
	_after(dur, cb)

# ---------------------------------------------------------------------------
# Skill pendukung (tanpa damage)
# ---------------------------------------------------------------------------

## Hiasan tambahan gulungan tingkat tinggi: lingkaran sihir, pilar cahaya, dan untuk tingkat Dewa cincin emas beruntun.
func tier_glow(tier: int, at: Vector3, col: Color) -> void:
	var g := _on_ground(at)
	circle(g, 2.6 + tier * 0.7, col.lightened(0.2), 1.3)
	if tier >= 4:
		pillar(g, 1.1, 9.0, col.lightened(0.3), 1.0, 0.2)
	if tier >= 5:
		var gold := Color(1.0, 0.82, 0.36)
		for k in 3:
			_after(0.18 * k, func(): fx.call("ring", g + Vector3(0, 0.2, 0), gold, 3.0 + k * 2.4, 0.6))
		_after(0.35, func():
			pillar(g, 2.2, 16.0, gold, 1.2, 0.2)
			flakes(g, 4.0, gold, 1.4, 60, 3.0)
			main.call("shake", 0.45))

func support(id: String, eff: String, col: Color, lv := 1) -> void:
	Snd.play("heal" if eff == "HEAL" else ("summon" if eff == "SUMMON" else "buff"), p.position, 0.0)
	loud = false
	_after(0.8, func(): loud = true)
	p.set("busy", 0.6)
	grow = Dance.GROW[clampi(lv, 1, 4)]
	if lv >= 2:
		dance.call("orbs", lv, col, 0.9 + 0.2 * lv)
	if lv >= 3:
		for k in lv - 1:
			_after(0.1 * k, func(): dance.call("sky_circle", p.position + Vector3(0, 2.6 + 0.9 * k, 0), 1.7 - 0.35 * k, col, 1.5, 1.0 - 2.0 * (k % 2)))
	if lv >= 4:
		_after(0.3, func():
			pillar(p.position, 1.5, 12.0, col, 1.2, 0.2)
			fx.call("ring", p.position, col, 6.0, 0.6))
	var light := Color(1.0, 0.80, 0.30)
	match id:
		"SW_CRY":
			_pose(["Cheer"], 1.6)
			aura(Color(1.0, 0.4, 0.2), 1.6)
			for k in 3:
				_after(0.14 * k, func(): fx.call("ring", _chest(), Color(1.0, 0.45, 0.2), 2.0 + k * 1.4, 0.4))
			main.call("shake", 0.25)
		"KN_WALL":
			_pose(["Block", "Blocking"], 1.2)
			dome(Color(1.0, 0.85, 0.45), 1.7, 2.0)
			circle(p.position, 2.6, light, 1.4)
		"KN_AEGIS", "CL_REVIVE":
			_pose(["Cheer", "Spellcast_Raise"], 1.4)
			dome(light, 2.0, 2.4)
			pillar(p.position, 1.4, 10.0, light, 1.4, 0.2)
			circle(p.position, 4.0, light, 1.9)
			flakes(p.position, 2.5, Color(1.0, 0.97, 0.8), 1.2, 50, 2.0)
		"MG_SHIELD":
			_pose(["Spellcast_Raise"], 1.6)
			dome(Color(0.45, 0.75, 1.0), 1.8, 2.2)
			flakes(p.position, 1.8, Color(0.6, 0.85, 1.0), 0.8, 30, 6.0)
		"AR_HAWK":
			_pose(["2H_Ranged_Aiming", "Cheer"], 1.4)
			tornado(p.position, 1.8, Color(0.6, 1.0, 0.7), 1.0, true)
			circle(p.position + Vector3(0, 2.6, 0), 0.9, Color(0.7, 1.0, 0.6), 1.3)
			aura(Color(0.6, 1.0, 0.6))
		"CL_HEAL":
			_pose(["Spellcast_Raise"], 1.6)
			circle(p.position, 2.4, Color(0.5, 1.0, 0.6), 1.3)
			pillar(p.position, 1.0, 5.0, Color(0.55, 1.0, 0.65), 1.0, 0.25)
			aura(Color(0.6, 1.0, 0.65))
		"CL_BLESS":
			_pose(["Spellcast_Raise"], 1.5)
			pillar(p.position, 1.2, 8.0, light, 1.2, 0.2)
			circle(p.position, 3.0, light, 1.6)
			aura(light, 1.5)
		_:
			_pose(["Spellcast_Raise", "Cheer"], 1.4)
			circle(p.position, 2.6, col, 1.3)
			if eff in ["DEF_UP", "GUARD"]:
				dome(col, 1.7, 1.8)
			else:
				aura(col)
