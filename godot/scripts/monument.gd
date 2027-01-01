extends RefCounted
## Bangunan pusat kota: air mancur batu bertingkat, Pelataran Teleport, dan Altar Simpan (titik login & bangkit).
## Bentuknya dibubut dari profil (pinggiran bermolding, mangkuk, kaki pilar), lalu digabung per bahan supaya ringan.

const Surf = preload("res://scripts/surf.gd")

const WATER := """
shader_type spatial;
render_mode cull_disabled, depth_draw_opaque;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 deep : source_color = vec3(0.025, 0.115, 0.135);
uniform vec3 shallow : source_color = vec3(0.17, 0.33, 0.34);
uniform float radius = 5.0;
uniform float inner = 1.0;
varying vec2 lp;
varying vec3 wp;
float field(vec2 p) {
	float r = length(p);
	// gelombang melingkar dari jatuhnya air, ditambah riak kecil
	float rings = sin((r - inner) * 9.0 - TIME * 5.5) * exp(-abs(r - inner) * 0.75);
	float n = texture(noise_tex, p * 0.16 + vec2(TIME * 0.031, TIME * 0.022)).r + texture(noise_tex, p * 0.29 - vec2(TIME * 0.027, TIME * 0.035)).r;
	return rings * 0.32 + n * 0.9;
}
void vertex() { lp = VERTEX.xz; wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	float h = field(lp);
	float e = 0.05;
	vec3 n = normalize(vec3((h - field(lp + vec2(e, 0.0))) * 1.6, 1.0, (h - field(lp + vec2(0.0, e))) * 1.6));
	NORMAL = normalize((VIEW_MATRIX * vec4(n, 0.0)).xyz);
	float r = length(lp);
	float fres = pow(1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0), 4.0);
	// jaring cahaya di dasar kolam
	float c1 = texture(noise_tex, wp.xz * 0.23 + n.xz * 0.16 + vec2(TIME * 0.02, 0.0)).r;
	float c2 = texture(noise_tex, wp.xz * 0.27 - n.xz * 0.16 - vec2(0.0, TIME * 0.024)).r;
	float caus = smoothstep(0.10, 0.0, abs(c1 - c2)) * 0.5;
	float foam = smoothstep(0.55, 0.05, abs(r - inner)) * smoothstep(0.48, 0.72, texture(noise_tex, lp * 0.7 + vec2(TIME * 0.12, -TIME * 0.09)).r);
	float edge = smoothstep(radius - 0.28, radius, r) * 0.35;
	vec3 col = mix(deep, shallow, clamp(0.30 + 0.5 * smoothstep(radius * 0.3, radius, r) + (h - 0.9) * 0.35, 0.0, 1.0));
	col += vec3(0.55, 0.80, 0.78) * caus * 0.28;
	ALBEDO = mix(col, vec3(0.92, 0.97, 1.0), clamp(foam * 0.8 + edge * 0.4, 0.0, 1.0));
	ALPHA = clamp(mix(0.80, 0.97, fres) + foam * 0.2, 0.0, 1.0);
	ROUGHNESS = mix(0.05, 0.5, foam);
	SPECULAR = 0.8;
}
"""

## Tirai air yang jatuh dari bibir mangkuk (UV.y 0 = atas, 1 = bawah).
const SHEET := """
shader_type spatial;
render_mode cull_disabled, depth_draw_never, shadows_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform float around = 10.0;
void fragment() {
	float t = UV.y;
	float fall = sqrt(t + 0.03);
	float a = texture(noise_tex, vec2(UV.x * around, fall * 0.55 - TIME * 0.55)).r;
	float b = texture(noise_tex, vec2(UV.x * around * 2.3 + 0.37, fall * 0.8 - TIME * 0.83)).r;
	float s = a * 0.55 + b * 0.45;
	float streak = smoothstep(mix(0.34, 0.50, t), mix(0.62, 0.72, t), s);
	ALBEDO = mix(vec3(0.62, 0.84, 0.90), vec3(1.0), streak);
	ALPHA = clamp(streak * mix(0.85, 0.62, t) + 0.12 * (1.0 - t), 0.0, 0.9) * smoothstep(0.0, 0.04, t + 0.02);
	ROUGHNESS = 0.12;
	SPECULAR = 0.7;
	EMISSION = vec3(0.35, 0.45, 0.5) * streak * 0.22;
}
"""

const RUNE := """
shader_type spatial;
render_mode unshaded, blend_add, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec3 col : source_color = vec3(0.35, 0.78, 1.0);
float ring(float r, float at, float w) { return smoothstep(w, w * 0.35, abs(r - at)); }
float hash(float n) { return fract(sin(n * 91.7) * 4375.5); }
float seg(vec2 p, vec2 a, vec2 b, float w) {
	vec2 d = b - a;
	float h = clamp(dot(p - a, d) / dot(d, d), 0.0, 1.0);
	return smoothstep(w, w * 0.3, length(p - a - d * h));
}
void fragment() {
	vec2 p = UV * 2.0 - 1.0;
	float r = length(p);
	float a = atan(p.y, p.x);
	float v = ring(r, 0.95, 0.018) + ring(r, 0.78, 0.012) + ring(r, 0.50, 0.012) + ring(r, 0.18, 0.012);
	// cincin aksara
	float k = (a / 6.28318 + 0.5 + TIME * 0.012) * 28.0;
	float id = floor(k);
	vec2 q = vec2(fract(k) - 0.5, (r - 0.865) / 0.075);
	if (abs(q.y) < 0.75) {
		float g = 0.0;
		for (int i = 0; i < 3; i++) {
			float h1 = hash(id + float(i) * 7.0);
			float h2 = hash(id * 1.7 + float(i) * 3.0);
			g += seg(q, vec2(h1 * 0.5 - 0.25, h2 - 0.5), vec2(h2 * 0.5 - 0.25, hash(id + float(i)) - 0.5), 0.09);
		}
		v += min(g, 1.0) * 0.9;
	}
	// dua segitiga berputar
	float t = TIME * 0.10;
	for (int j = 0; j < 2; j++) {
		for (int i = 0; i < 3; i++) {
			float a0 = t + float(j) * 3.14159 / 3.0 + float(i) * 2.0944;
			v += seg(p, vec2(cos(a0), sin(a0)) * 0.78, vec2(cos(a0 + 2.0944), sin(a0 + 2.0944)) * 0.78, 0.014) * 0.8;
		}
	}
	float pulse = 0.72 + 0.28 * sin(TIME * 1.7 - r * 6.0);
	ALBEDO = col * v * pulse * 1.25 + col * smoothstep(1.0, 0.0, r) * 0.10;
}
"""

## Pusaran ke dimensi lain: tiga lapis lengan spiral yang tersedot ke tengah, dengan warna aksen sebagai pembeda.
const PORTAL := """
shader_type spatial;
render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 col : source_color = vec3(0.30, 0.70, 1.0);
uniform vec3 accent : source_color = vec3(0.60, 0.45, 1.0);
uniform float speed = 1.0;
float arm(float r, float a, float arms, float twist, float t) {
	return 0.5 + 0.5 * sin(a * arms + log(r + 0.05) * twist + t);
}
void fragment() {
	vec2 p = UV * 2.0 - 1.0;
	float r = length(p);
	float a = atan(p.y, p.x);
	float t = TIME * speed;
	// koordinat terowongan: makin ke tengah makin jauh
	float depth = 0.30 / (r + 0.10);
	float u = a / 6.28318;
	float n1 = texture(noise_tex, vec2(u * 2.0 + depth * 0.35 + t * 0.05, depth * 0.55 + t * 0.22)).r;
	float n2 = texture(noise_tex, vec2(u * 3.0 - depth * 0.25 - t * 0.04, depth * 0.9 + t * 0.34)).r;
	float s1 = pow(arm(r, a, 3.0, 5.5, t * 1.9 + n1 * 3.2), 2.2);
	float s2 = pow(arm(r, a, 5.0, 7.5, t * 2.7 + n2 * 2.6), 3.5);
	float wind = smoothstep(0.52, 0.74, n1) * smoothstep(0.05, 0.4, r);
	vec3 c = mix(col * 0.10, col * 1.05, s1 * (0.45 + 0.75 * n2));
	c += accent * s2 * (0.35 + 0.8 * n1) * smoothstep(0.02, 0.35, r);
	c += mix(accent, vec3(1.0), 0.55) * wind * 0.45;
	// inti terang yang berdenyut, dan bintang yang tertarik masuk
	c += mix(col, vec3(1.0), 0.75) * exp(-r * r * 26.0) * (1.5 + 0.35 * sin(t * 2.3));
	vec2 g = vec2(u * 26.0 + floor(depth * 5.0 + t * 1.2) * 3.7, fract(depth * 5.0 + t * 1.2));
	float id = fract(sin(floor(g.x) * 57.3 + floor(depth * 5.0 + t * 1.2) * 13.1) * 4375.5);
	c += vec3(1.0) * step(0.86, id) * smoothstep(0.28, 0.0, length(vec2(fract(g.x) - 0.5, (g.y - 0.5) * 0.7))) * smoothstep(0.08, 0.35, r);
	c += mix(col, vec3(1.0), 0.6) * smoothstep(0.86, 1.0, r) * 0.9;
	ALBEDO = c;
	ALPHA = step(r, 1.0) * clamp(0.80 + s1 * 0.2, 0.0, 0.97);
}
"""

## Tiang cahaya portal: berkas halus mengalir ke atas sampai ke awan. Dari dekat bagian tengahnya bening supaya pusaran terlihat;
## dari jauh berkasnya sedikit melebar supaya letak portal tetap tampak.
const BEAM := """
shader_type spatial;
render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled, fog_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 col : source_color = vec3(0.35, 0.75, 1.0);
uniform vec3 accent : source_color = vec3(0.60, 0.45, 1.0);
uniform float height = 150.0;
uniform float gain = 1.0;
uniform float clear_to = 8.0;
varying float y;
varying float ang;
varying float dist;
void vertex() {
	y = VERTEX.y + height * 0.5;
	ang = atan(VERTEX.x, VERTEX.z) / 6.28318;
	dist = length((MODEL_MATRIX * vec4(0.0, 0.0, 0.0, 1.0)).xz - CAMERA_POSITION_WORLD.xz);
	VERTEX.xz *= 1.0 + clamp((dist - 40.0) * 0.0035, 0.0, 1.1);
}
void fragment() {
	float f = abs(dot(normalize(NORMAL), VIEW));
	float body = pow(f, 1.5);
	float rim = pow(1.0 - f, 2.0) * 0.9;
	float open = smoothstep(clear_to, clear_to + 6.0, y);
	float a = texture(noise_tex, vec2(ang * 5.0, y * 0.010 - TIME * 0.42)).r;
	float b = texture(noise_tex, vec2(ang * 9.0 + 0.4, y * 0.018 - TIME * 0.72)).r;
	float streak = smoothstep(0.46, 0.80, a * 0.6 + b * 0.4);
	// gelombang terang yang merambat naik
	float wave = pow(0.5 + 0.5 * sin(y * 0.16 - TIME * 3.4), 6.0);
	float fade = smoothstep(0.0, 1.2, y) * (1.0 - smoothstep(height * 0.55, height, y));
	float far = smoothstep(30.0, 140.0, dist);
	float v = mix(rim * 0.30, body * (0.20 + 0.20 * far), open) + streak * mix(0.30, 0.55 * body, open) + wave * body * open * 0.16;
	ALBEDO = mix(col, mix(accent, vec3(1.0), 0.45), clamp(streak * 0.75 + wave * 0.15, 0.0, 1.0)) * 1.25;
	ALPHA = clamp(v * fade * gain * 1.5, 0.0, 0.92);
}
"""

## Pita angin yang berpilin naik mengelilingi portal (UV.x sepanjang pita, UV.y lebar).
const WIND := """
shader_type spatial;
render_mode unshaded, blend_add, cull_disabled, depth_draw_never, shadows_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 col : source_color = vec3(0.60, 0.45, 1.0);
uniform float phase = 0.0;
uniform float pale = 0.35;
void fragment() {
	float s = UV.x;
	float head = fract(TIME * 0.22 + phase);
	float d = fract(head - s);
	float tail = smoothstep(0.55, 0.0, d);
	float n = texture(noise_tex, vec2(s * 5.0 - TIME * 0.5, UV.y * 0.5 + phase)).r;
	float edge = 1.0 - abs(UV.y * 2.0 - 1.0);
	float ends = smoothstep(0.0, 0.08, s) * smoothstep(1.0, 0.85, s);
	ALBEDO = mix(col, vec3(1.0), pale) * tail * ends * pow(edge, 1.4) * smoothstep(0.30, 0.65, n) * 0.85;
}
"""

static var _noise: NoiseTexture2D

static func noise() -> NoiseTexture2D:
	if _noise == null:
		var n := FastNoiseLite.new()
		n.seed = 5
		n.frequency = 0.022
		n.fractal_octaves = 3
		_noise = NoiseTexture2D.new()
		_noise.noise = n
		_noise.seamless = true
		_noise.width = 256
		_noise.height = 256
	return _noise

static func smat(code: String, p := {}) -> ShaderMaterial:
	var s := Shader.new()
	s.code = code
	var m := ShaderMaterial.new()
	m.shader = s
	if code.contains("noise_tex"):
		m.set_shader_parameter("noise_tex", noise())
	for k in p:
		m.set_shader_parameter(k, p[k])
	return m

static func glow(c: Color, e := 2.4) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = 0.12
	m.emission_enabled = true
	m.emission = c
	m.emission_energy_multiplier = e
	return m

static func metal(c: Color) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.metallic = 0.75
	m.roughness = 0.32
	return m

## Benda putar dari profil [jari-jari, tinggi]; tiap ruas profil punya normal sendiri sehingga tepi molding tajam.
static func lathe(prof: Array, seg := 40) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var n := 0
	var len_ := 0.0
	for i in prof.size() - 1:
		len_ += (prof[i + 1] as Vector2).distance_to(prof[i])
	var run := 0.0
	for i in prof.size() - 1:
		var a: Vector2 = prof[i]
		var b: Vector2 = prof[i + 1]
		var d := b - a
		if d.length() < 0.0001:
			continue
		var nr := Vector2(d.y, -d.x).normalized()
		var v0 := run / len_
		run += d.length()
		var v1 := run / len_
		for k in seg + 1:
			var t := k * TAU / seg
			var c := Vector3(cos(t), 0, sin(t))
			var nm := (c * nr.x + Vector3(0, nr.y, 0)).normalized()
			for e in [[a, v0], [b, v1]]:
				var q: Vector2 = e[0]
				st.set_normal(nm)
				st.set_uv(Vector2(float(k) / seg, e[1]))
				st.add_vertex(c * q.x + Vector3(0, q.y, 0))
		for k in seg:
			var o := n + k * 2
			for x in [o, o + 2, o + 1, o + 2, o + 3, o + 1]:
				st.add_index(x)
		n += (seg + 1) * 2
	return st.commit()

static func P(l: Array) -> Array:
	var out := []
	for i in range(0, l.size(), 2):
		out.append(Vector2(l[i], l[i + 1]))
	return out

## Pengumpul bentuk per bahan.
class Bag:
	var by := {}
	func add(mesh: Mesh, xf: Transform3D, m: Material) -> void:
		if not by.has(m):
			by[m] = SurfaceTool.new()
		(by[m] as SurfaceTool).append_from(mesh, 0, xf)
	func flush(root: Node3D) -> void:
		for m in by:
			var mi := MeshInstance3D.new()
			mi.mesh = (by[m] as SurfaceTool).commit()
			mi.material_override = m
			root.add_child(mi)

static func _at(p: Vector3, b := Basis.IDENTITY) -> Transform3D:
	return Transform3D(b, p)

static func _fx(root: Node3D, mesh: Mesh, m: Material, xf: Transform3D) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = m
	mi.transform = xf
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	root.add_child(mi)
	return mi

static func _disc(r: float) -> PlaneMesh:
	var p := PlaneMesh.new()
	p.size = Vector2(r, r) * 2.0
	return p

static func _box(s: Vector3) -> BoxMesh:
	var b := BoxMesh.new()
	b.size = s
	return b

## Kristal bersisi enam, runcing di kedua ujung.
static func gem(r: float, h: float) -> ArrayMesh:
	return lathe([Vector2(0.001, -h * 0.5), Vector2(r, -h * 0.16), Vector2(r * 0.92, h * 0.14), Vector2(0.001, h * 0.5)], 6)

static func _root(w: Node3D, p: Vector3, name: String) -> Node3D:
	var root := Node3D.new()
	root.name = name
	root.position = p
	root.set_meta("solid", true)      # tabrakannya diatur sendiri, bukan ditebak dari bentuk
	w.add_child(root)
	return root

# ---------------------------------------------------------------- air mancur

## r = jari-jari kolam. crystal = puncaknya kristal bercahaya.
static func fountain(w: Node3D, x: float, z: float, y: float, r: float, stone: Color, crystal := false) -> Node3D:
	var root := _root(w, Vector3(x, y, z), "Fountain")
	var q := int(w.get("quality"))
	var bag := Bag.new()
	var seg := 32 if r < 4.0 else 56
	# batu dicerahkan sedikit agar uratnya terlihat, bagian dalam kolam lebih gelap dan basah
	var body := Surf.mat("ashlar", stone.lerp(Color(0.80, 0.77, 0.71), 0.45), false, 0.12)
	var carved := Surf.mat("marble", stone.lerp(Color(0.86, 0.83, 0.77), 0.55))
	var wet := Surf.mat("flag", stone.lerp(Color(0.30, 0.44, 0.46), 0.6))
	var top := 0.92          # tinggi bibir kolam
	# undakan, dinding kolam bermolding, bibir tebal
	bag.add(lathe(P([r + 1.15, -0.5, r + 1.15, 0.13, r + 0.62, 0.13, r + 0.62, 0.27, r + 0.12, 0.27]), seg), _at(Vector3.ZERO), body)
	bag.add(lathe(P([r + 0.12, 0.27, r + 0.10, 0.34, r - 0.02, 0.40, r - 0.04, 0.66, r + 0.06, 0.72]), seg), _at(Vector3.ZERO), body)
	bag.add(lathe(P([r + 0.06, 0.72, r + 0.17, 0.76, r + 0.20, 0.82, r + 0.17, top - 0.02, r + 0.10, top, r - 0.42, top, r - 0.48, top - 0.05, r - 0.48, 0.70]), seg), _at(Vector3.ZERO), carved)
	bag.add(lathe(P([r - 0.48, 0.70, r - 0.52, 0.16, 0.0, 0.16]), seg), _at(Vector3.ZERO), wet)
	# pilar pendek di sekeliling dinding, dengan bola batu
	var posts := 8 if r > 4.0 else 6
	for i in posts:
		var a := i * TAU / posts + PI / posts
		var c := Vector3(cos(a) * (r - 0.12), 0, sin(a) * (r - 0.12))
		bag.add(_box(Vector3(0.62, 0.94, 0.62)), _at(c + Vector3(0, 0.58, 0), Basis(Vector3.UP, -a)), carved)
		bag.add(lathe(P([0.0, 1.05, 0.24, 1.05, 0.24, 1.10, 0.12, 1.16, 0.20, 1.24, 0.27, 1.36, 0.25, 1.48, 0.15, 1.60, 0.0, 1.64]), 14), _at(c), carved)
	# kaki, mangkuk besar, leher, mangkuk kecil, puncak
	var k := r / 7.0
	var h1 := 1.0 + 1.75 * k      # tinggi bibir mangkuk besar
	var r1 := r * 0.44
	var h2 := h1 + 1.55 * k
	var r2 := r * 0.20
	bag.add(lathe(P([r1 * 0.52, 0.16, r1 * 0.52, 0.55, r1 * 0.42, 0.66, r1 * 0.30, 0.74, r1 * 0.22, 0.95, r1 * 0.24, 0.55 * h1 + 0.2, r1 * 0.20, h1 - 0.62 * k, r1 * 0.32, h1 - 0.50 * k]), 28), _at(Vector3.ZERO), carved)
	bag.add(lathe(P([r1 * 0.30, h1 - 0.52 * k, r1 * 0.62, h1 - 0.42 * k, r1 * 0.88, h1 - 0.22 * k, r1 * 0.98, h1 - 0.06 * k, r1 * 1.03, h1, r1 * 0.98, h1 + 0.05, r1 * 0.90, h1 + 0.03, r1 * 0.84, h1 - 0.12 * k, r1 * 0.5, h1 - 0.24 * k, 0.0, h1 - 0.26 * k]), seg), _at(Vector3.ZERO), carved)
	bag.add(lathe(P([r2 * 0.80, h1 - 0.26 * k, r2 * 0.66, h1 + 0.12 * k, r2 * 0.36, h1 + 0.28 * k, r2 * 0.30, h1 + 0.62 * k, r2 * 0.42, h1 + 0.80 * k, r2 * 0.28, h1 + 0.98 * k, r2 * 0.30, h2 - 0.34 * k]), 22), _at(Vector3.ZERO), carved)
	bag.add(lathe(P([r2 * 0.28, h2 - 0.36 * k, r2 * 0.72, h2 - 0.24 * k, r2 * 1.0, h2 - 0.04 * k, r2 * 1.04, h2, r2 * 0.96, h2 + 0.04, r2 * 0.86, h2 - 0.02, r2 * 0.5, h2 - 0.14 * k, 0.0, h2 - 0.15 * k]), 30), _at(Vector3.ZERO), carved)
	if not crystal:
		bag.add(lathe(P([r2 * 0.34, h2 - 0.16 * k, r2 * 0.20, h2 + 0.16 * k, r2 * 0.16, h2 + 0.30 * k, r2 * 0.34, h2 + 0.44 * k, r2 * 0.38, h2 + 0.58 * k, r2 * 0.22, h2 + 0.74 * k, r2 * 0.10, h2 + 0.84 * k, 0.0, h2 + 0.88 * k]), 18), _at(Vector3.ZERO), carved)
	bag.flush(root)
	# permukaan air di tiga tingkat
	for e in [[r - 0.47, 0.76, r1 * 1.12], [r1 * 0.88, h1 - 0.02, r2 * 1.12], [r2 * 0.90, h2 - 0.03, r2 * 0.30]]:
		_fx(root, lathe([Vector2(float(e[0]), 0), Vector2(0.001, 0)], seg), smat(WATER, {"radius": e[0], "inner": e[2]}), _at(Vector3(0, e[1], 0)))
	# tirai air dari bibir mangkuk, melengkung ke luar seperti jatuh sungguhan
	for e in [[r1 * 1.02, h1 + 0.03, 0.78, 0.40 * k, 26.0 * k + 8.0], [r2 * 1.03, h2 + 0.02, h1, 0.26 * k, 14.0 * k + 5.0]]:
		var pr := []
		for i in 9:
			var t := i / 8.0
			pr.append(Vector2(float(e[0]) + float(e[3]) * sqrt(t), lerpf(e[1], e[2], t)))
		_fx(root, lathe(pr, seg), smat(SHEET, {"around": roundf(float(e[4]) * 0.35)}), _at(Vector3.ZERO))
	if crystal:
		var c := _fx(root, gem(0.62 * k + 0.2, 3.0 * k + 0.6), glow(Color(0.42, 0.80, 1.0), 1.7), _at(Vector3(0, h2 + 1.9 * k + 0.3, 0)))
		root.set_meta("spin", c)
		if q >= 1:
			var l := OmniLight3D.new()
			l.light_color = Color(0.5, 0.85, 1.0)
			l.light_energy = 2.0
			l.omni_range = 15.0
			l.position = Vector3(0, h2 + 2.0 * k, 0)
			root.add_child(l)
	if q >= 1:
		# semburan puncak dan percik di kaki tirai
		var drop := QuadMesh.new()
		drop.size = Vector2(0.10, 0.22)
		var dm := StandardMaterial3D.new()
		dm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		dm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		dm.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
		dm.albedo_texture = _drop_tex()
		dm.albedo_color = Color(0.88, 0.96, 1.0, 0.62)
		dm.vertex_color_use_as_albedo = true
		drop.material = dm
		var jet := CPUParticles3D.new()
		jet.amount = 110 if q >= 2 else 56
		jet.lifetime = 0.95
		jet.direction = Vector3.UP
		jet.spread = 11.0
		jet.initial_velocity_min = 2.6 + 1.4 * k
		jet.initial_velocity_max = 3.4 + 1.8 * k
		jet.gravity = Vector3(0, -9.8, 0)
		jet.scale_amount_min = 0.6
		jet.scale_amount_max = 1.5
		jet.mesh = drop
		jet.position = Vector3(0, h2 + (0.86 * k if not crystal else 0.05), 0)
		if not crystal:
			root.add_child(jet)
		var sp := CPUParticles3D.new()
		sp.amount = 130 if q >= 2 else 60
		sp.lifetime = 0.5
		sp.emission_shape = CPUParticles3D.EMISSION_SHAPE_RING
		sp.emission_ring_axis = Vector3.UP
		sp.emission_ring_radius = r1 * 1.02 + 0.44 * k
		sp.emission_ring_inner_radius = r1 * 1.02 + 0.30 * k
		sp.emission_ring_height = 0.02
		sp.direction = Vector3.UP
		sp.spread = 42.0
		sp.initial_velocity_min = 0.7
		sp.initial_velocity_max = 1.9
		sp.gravity = Vector3(0, -9.0, 0)
		sp.scale_amount_min = 0.4
		sp.scale_amount_max = 1.0
		sp.mesh = drop
		sp.position = Vector3(0, 0.78, 0)
		root.add_child(sp)
	return root

static var _dt: ImageTexture
static func _drop_tex() -> ImageTexture:
	if _dt == null:
		var im := Image.create(16, 16, false, Image.FORMAT_RGBA8)
		for y in 16:
			for x in 16:
				var d := Vector2(x - 7.5, y - 7.5).length() / 7.5
				im.set_pixel(x, y, Color(1, 1, 1, pow(clampf(1.0 - d, 0.0, 1.0), 1.3)))
		_dt = ImageTexture.create_from_image(im)
	return _dt

# ---------------------------------------------------------------- pelataran teleport

const PAD := 0.36      # tinggi lantai pelataran di atas tanah

## Pelataran bundar dengan gerbang cincin raksasa, tiang kristal, dan lingkaran aksara menyala. dir = arah hadap (ke alun-alun).
static func court(w: Node3D, p: Vector2, y: float, dir: Vector2, r: float, stone: Color, accent := Color(0.34, 0.76, 1.0)) -> Node3D:
	var root := _root(w, Vector3(p.x, y, p.y), "TeleportCourt")
	root.rotation.y = atan2(dir.x, dir.y)      # +Z menghadap alun-alun
	var q := int(w.get("quality"))
	var k := r / 9.0
	var bag := Bag.new()
	var body := Surf.mat("ashlar", stone.lerp(Color(0.76, 0.74, 0.70), 0.4))
	var floor_ := Surf.mat("flag", stone.lerp(Color(0.80, 0.79, 0.76), 0.5))
	var carved := Surf.mat("marble", stone.lerp(Color(0.88, 0.87, 0.84), 0.6))
	var gold := metal(Color(0.86, 0.66, 0.28))
	var light := glow(accent, 2.6)
	bag.add(lathe(P([r + 0.9, -1.2, r + 0.9, PAD * 0.5, r, PAD * 0.5, r, PAD]), 64), _at(Vector3.ZERO), body)
	bag.add(lathe(P([r, PAD, r * 0.80, PAD]), 64), _at(Vector3.ZERO), carved)
	bag.add(lathe(P([r * 0.80, PAD, 0.0, PAD]), 64), _at(Vector3.ZERO), floor_)
	for e in [r * 0.80, r - 0.12]:
		bag.add(lathe(P([float(e) + 0.05, PAD, float(e) + 0.05, PAD + 0.025, float(e) - 0.05, PAD + 0.025, float(e) - 0.05, PAD]), 64), _at(Vector3.ZERO), gold)
	# gerbang cincin di sisi belakang, di atas tiga undakan
	var gz := -r * 0.42
	var gr := 3.5 * k
	for i in 3:
		bag.add(_box(Vector3((6.6 - i * 1.0) * k, 0.24, (3.2 - i * 0.7) * k)), _at(Vector3(0, PAD + 0.12 + i * 0.24, gz)), carved if i == 2 else body)
	var cy := PAD + 0.72 + gr
	var torus := TorusMesh.new()
	torus.inner_radius = gr
	torus.outer_radius = gr + 0.62 * k
	torus.rings = 56
	torus.ring_segments = 10
	var up := Basis(Vector3.RIGHT, PI * 0.5)
	bag.add(torus, _at(Vector3(0, cy, gz), up * Basis().scaled(Vector3(1, 1.25, 1))), carved)
	var inlay := TorusMesh.new()
	inlay.inner_radius = gr + 0.22 * k
	inlay.outer_radius = gr + 0.40 * k
	inlay.rings = 56
	inlay.ring_segments = 6
	bag.add(inlay, _at(Vector3(0, cy, gz), up * Basis().scaled(Vector3(1, 4.4, 1))), gold)
	for i in 12:
		var a := i * TAU / 12.0
		var c := Vector3(cos(a), sin(a), 0) * (gr + 0.31 * k)
		bag.add(_box(Vector3(0.95, 0.42, 0.98) * k), _at(Vector3(0, cy, gz) + c, Basis(Vector3.BACK, a)), carved)
		bag.add(gem(0.15 * k, 0.5 * k), _at(Vector3(0, cy, gz) + c + Vector3(0, 0, 0.52 * k), Basis(Vector3.BACK, a - PI * 0.5)), light)
	# penopang di kedua sisi cincin
	for s in [-1.0, 1.0]:
		bag.add(_box(Vector3(1.15, 2.7, 1.5) * k), _at(Vector3(s * (gr + 0.35 * k), PAD + 1.35 * k, gz)), body)
		bag.add(_box(Vector3(1.45, 0.24, 1.8) * k), _at(Vector3(s * (gr + 0.35 * k), PAD + 2.8 * k, gz)), carved)
		w.call("add_solid", [_g(p, dir, Vector2(s * (gr + 0.35 * k), gz)), 1.0 * k])
	for x in [-0.7, 0.0, 0.7]:
		w.call("add_solid", [_g(p, dir, Vector2(x * gr, gz)), 1.0 * k])
	# mahkota di puncak cincin
	bag.add(gem(0.55 * k, 2.4 * k), _at(Vector3(0, cy + gr + 1.75 * k, gz)), light)
	# tiang kristal mengelilingi pelataran, bagian depan terbuka
	for i in 6:
		var a := deg_to_rad([38.0, 78.0, 118.0, -38.0, -78.0, -118.0][i])
		var c := Vector3(sin(a), 0, cos(a)) * (r - 0.75)
		var b := Basis(Vector3.UP, a)
		bag.add(_box(Vector3(1.0, 0.5, 1.0) * k), _at(c + Vector3(0, PAD + 0.25 * k, 0), b), body)
		bag.add(lathe(P([0.40, 0.5, 0.40, 0.62, 0.30, 0.70, 0.24, 2.5, 0.34, 2.62, 0.34, 2.78, 0.0, 2.78]), 8), _at(c + Vector3(0, PAD, 0), b * Basis().scaled(Vector3.ONE * k)), carved)
		bag.add(lathe(P([0.36, 2.36, 0.36, 2.46]), 8), _at(c + Vector3(0, PAD, 0), b * Basis().scaled(Vector3.ONE * k)), gold)
		bag.add(gem(0.26 * k, 1.15 * k), _at(c + Vector3(0, PAD + 3.55 * k, 0), b), light)
		w.call("add_solid", [_g(p, dir, Vector2(c.x, c.z)), 0.6 * k])
	bag.flush(root)
	_fx(root, _disc(gr * 0.98), smat(PORTAL, {"col": accent, "accent": accent.lerp(Color(0.62, 0.45, 1.0) if accent.b > accent.r else Color(1.0, 0.25, 0.35), 0.7)}), _at(Vector3(0, cy, gz), Basis(Vector3.RIGHT, PI * 0.5)))
	_fx(root, _disc(r * 0.55), smat(RUNE, {"col": accent}), _at(Vector3(0, PAD + 0.03, r * 0.22)))
	var beam := CylinderMesh.new()
	beam.top_radius = 0.9 * k
	beam.bottom_radius = 0.9 * k
	beam.height = 110.0
	beam.cap_top = false
	beam.cap_bottom = false
	beam.radial_segments = 20
	_fx(root, beam, smat(BEAM, {"col": accent, "accent": accent.lightened(0.4), "height": 110.0, "clear_to": 0.0, "gain": 1.1}), _at(Vector3(0, cy + gr + 55.0, gz))).name = "Beam"
	if q >= 1:
		var l := OmniLight3D.new()
		l.light_color = accent.lightened(0.3)
		l.light_energy = 2.4
		l.omni_range = 16.0 * k
		l.position = Vector3(0, cy, gz + 2.5)
		root.add_child(l)
	return root

## Titik lokal (x ke kanan, z ke arah hadap) ke koordinat dunia.
static func _g(p: Vector2, dir: Vector2, l: Vector2) -> Vector2:
	return p + Vector2(dir.y, -dir.x) * l.x + dir * l.y

## Altar Simpan di lapangan: alas bundar kecil dengan kristal melayang. Mendekatinya menyimpan titik bangkit.
static func altar(w: Node3D, p: Vector2, y: float, accent := Color(0.40, 0.86, 1.0)) -> Node3D:
	var root := _root(w, Vector3(p.x, y, p.y), "SaveAltar")
	var bag := Bag.new()
	var body := Surf.mat("ashlar", Color(0.62, 0.62, 0.60), false, 0.35)
	var carved := Surf.mat("marble", Color(0.80, 0.80, 0.78))
	bag.add(lathe(P([2.7, -0.8, 2.7, 0.10, 2.3, 0.10, 2.3, 0.20, 0.0, 0.20]), 32), _at(Vector3.ZERO), body)
	bag.add(lathe(P([0.75, 0.20, 0.75, 0.42, 0.55, 0.52, 0.38, 0.62, 0.34, 1.15, 0.58, 1.30, 0.62, 1.42, 0.0, 1.42]), 8), _at(Vector3.ZERO), carved)
	for i in 4:
		var a := i * TAU / 4.0 + PI / 4.0
		var c := Vector3(cos(a), 0, sin(a)) * 1.95
		bag.add(lathe(P([0.24, 0.20, 0.20, 0.32, 0.13, 1.15, 0.20, 1.22, 0.0, 1.30]), 6), _at(c), carved)
		bag.add(gem(0.11, 0.42), _at(c + Vector3(0, 1.62, 0)), glow(accent, 2.2))
	bag.flush(root)
	var c := _fx(root, gem(0.34, 1.3), glow(accent, 2.4), _at(Vector3(0, 2.35, 0)))
	root.set_meta("spin", c)
	_fx(root, _disc(1.9), smat(RUNE, {"col": accent}), _at(Vector3(0, 0.23, 0)))
	var beam := CylinderMesh.new()
	beam.top_radius = 0.35
	beam.bottom_radius = 0.35
	beam.height = 24.0
	beam.cap_top = false
	beam.cap_bottom = false
	beam.radial_segments = 14
	_fx(root, beam, smat(BEAM, {"col": accent, "accent": accent.lightened(0.4), "height": 24.0, "clear_to": 0.0}), _at(Vector3(0, 14.6, 0))).name = "Beam"
	w.call("add_solid", [p, 0.85])
	return root

## Pita berpilin naik: r = jari-jari, h = tinggi, putaran = banyak lilitan.
static func _helix(r: float, h: float, turns: float, wide: float) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var n := 72
	for i in n + 1:
		var u := float(i) / n
		var a := u * turns * TAU
		var rr := r * (1.0 - 0.35 * u)
		var c := Vector3(cos(a) * rr, u * h, sin(a) * rr)
		for e in [0.0, 1.0]:
			st.set_normal(Vector3(cos(a), 0, sin(a)))
			st.set_uv(Vector2(u, e))
			st.add_vertex(c + Vector3(0, (e - 0.5) * wide, 0))
	for i in n:
		for k in [0, 2, 1, 1, 2, 3]:
			st.add_index(i * 2 + k)
	return st.commit()

## Portal antar area di titik asal `root` (hadap +Z). col = warna tujuan, accent = warna pusarannya.
## wild = labirin yang belum ditaklukkan: pusaran kedua berlawanan arah, angin berlapis, dan percikan merah.
static func gate(root: Node3D, col: Color, accent: Color, locked: bool, q: int, wild := false) -> void:
	var bag := Bag.new()
	var body := Surf.mat("ashlar", Color(0.58, 0.57, 0.55), false, 0.35)
	var carved := Surf.mat("marble", Color(0.72, 0.71, 0.69))
	var trim := metal(col.lerp(Color(0.80, 0.70, 0.45), 0.6).darkened(0.15))
	var light := glow(col, 1.9)
	bag.add(lathe(P([3.9, -0.9, 3.9, 0.07, 3.45, 0.07, 3.45, 0.15, 0.0, 0.15]), 48), _at(Vector3.ZERO), body)
	bag.add(lathe(P([3.30, 0.15, 3.30, 0.175, 3.16, 0.175, 3.16, 0.15]), 48), _at(Vector3.ZERO), trim)
	var cy := 3.45
	var gr := 2.55
	var up := Basis(Vector3.RIGHT, PI * 0.5)
	var torus := TorusMesh.new()
	torus.inner_radius = gr
	torus.outer_radius = gr + 0.46
	torus.rings = 48
	torus.ring_segments = 10
	bag.add(torus, _at(Vector3(0, cy, 0), up * Basis().scaled(Vector3(1, 1.3, 1))), carved)
	for s in [-1.0, 1.0]:
		bag.add(_box(Vector3(0.95, 1.75, 1.1)), _at(Vector3(s * 1.95, 0.95, 0), Basis(Vector3.BACK, s * 0.42)), body)
	bag.flush(root)
	# cincin aksara berputar
	var spin := Node3D.new()
	spin.name = "Ring"
	spin.position.y = cy
	root.add_child(spin)
	var rb := Bag.new()
	var inlay := TorusMesh.new()
	inlay.inner_radius = gr + 0.14
	inlay.outer_radius = gr + 0.32
	inlay.rings = 48
	inlay.ring_segments = 6
	rb.add(inlay, _at(Vector3.ZERO, up * Basis().scaled(Vector3(1, 4.6, 1))), trim)
	for i in 10:
		var a := i * TAU / 10.0
		var c := Vector3(cos(a), sin(a), 0) * (gr + 0.23)
		for z in [-0.40, 0.40]:
			rb.add(gem(0.11 if i % 2 else 0.16, 0.40 if i % 2 else 0.62), _at(c + Vector3(0, 0, z), Basis(Vector3.BACK, a - PI * 0.5)), light)
	rb.flush(spin)
	_fx(root, _disc(gr * 1.01), smat(PORTAL, {"col": col, "accent": accent, "speed": 0.35 if locked else 2.4 if wild else 1.0}), _at(Vector3(0, cy, 0), Basis(Vector3.RIGHT, PI * 0.5))).name = "Vortex"
	var red := col.r > 0.95 and col.g < 0.15
	if wild:
		for s in [[1.38, 0.55, -1.5], [1.75, -0.55, 1.1]]:
			_fx(root, _disc(gr * float(s[0])), smat(PORTAL, {"col": Color(0.35, 0.02, 0.05) if red else col.darkened(0.7), "accent": col, "speed": s[2]}), _at(Vector3(0, cy, s[1]), Basis(Vector3.RIGHT, PI * 0.5))).name = "Wind"
		for i in 5:
			_fx(root, _helix(5.2 + i * 0.5, 10.0 + i * 2.2, 2.6 + i * 0.3, 0.62), smat(WIND, {"col": (Color(1.0, 0.03, 0.02) if i % 2 else Color(1.0, 0.16, 0.04)) if red else (col if i % 2 else accent), "phase": i * 0.23, "pale": 0.0}), _at(Vector3(0, 0.2, 0), Basis(Vector3.UP, i * TAU / 5.0))).name = "Wind"
	_fx(root, _disc(3.1), smat(RUNE, {"col": col}), _at(Vector3(0, 0.19, 0)))
	var h := 150.0
	var beam := CylinderMesh.new()
	beam.top_radius = 1.9
	beam.bottom_radius = 3.1
	beam.height = h
	beam.cap_top = false
	beam.cap_bottom = false
	beam.radial_segments = 28
	beam.rings = 6
	_fx(root, beam, smat(BEAM, {"col": col, "accent": accent, "height": h, "clear_to": 6.5, "gain": 0.55 if locked else 1.0}), _at(Vector3(0, h * 0.5, 0))).name = "Beam"
	if locked:
		return
	for i in 3:
		_fx(root, _helix(3.5 - i * 0.25, 7.5 + i * 1.6, 1.6 + i * 0.35, 0.42), smat(WIND, {"col": (Color(1.0, 0.05, 0.03) if red else col) if wild else accent, "phase": i * 0.37, "pale": 0.0 if wild else 0.35}), _at(Vector3(0, 0.3, 0), Basis(Vector3.UP, i * TAU / 3.0))).name = "Wind"
	if q >= 1:
		var sp := CPUParticles3D.new()
		sp.amount = 26
		sp.lifetime = 3.2
		sp.preprocess = 3.0
		sp.emission_shape = CPUParticles3D.EMISSION_SHAPE_RING
		sp.emission_ring_axis = Vector3.UP
		sp.emission_ring_radius = 3.0
		sp.emission_ring_inner_radius = 1.4
		sp.emission_ring_height = 0.2
		sp.direction = Vector3.UP
		sp.spread = 4.0
		sp.gravity = Vector3(0, 0.8, 0)
		sp.initial_velocity_min = 1.2
		sp.initial_velocity_max = 2.8
		sp.scale_amount_min = 0.5
		sp.scale_amount_max = 1.2
		var qm := QuadMesh.new()
		qm.size = Vector2(0.07, 0.22)
		var pm := StandardMaterial3D.new()
		pm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		pm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		pm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
		pm.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
		pm.albedo_color = col.lerp(Color(1, 1, 1), 0.4)
		qm.material = pm
		sp.mesh = qm
		sp.position.y = 0.3
		root.add_child(sp)
