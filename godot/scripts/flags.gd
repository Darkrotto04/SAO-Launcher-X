extends RefCounted
## Bendera kain yang berkibar: bendera tiang (ekor walet), panji gantung bertiang palang, dan umbul-umbul Jawa.
## Kain dilipat angin di vertex shader; tenunan, jahitan tepi, dan lambang kota digambar di fragment shader.

const Surf = preload("res://scripts/surf.gd")
const GOLD := Color(0.86, 0.66, 0.26)
## Lambang: 0 Surya delapan, 1 jangkar, 2 daun, 3 pedang silang, 4 tanduk banteng, 5 gunung api, 6 jam pasir
const EMBLEM := {"PORT": 1, "TIDEWATER": 1, "MINANGA": 1, "KOTAKAPUR": 1, "SYLVARIA": 2, "POHPITU": 2, "TAMWLANG": 2, "FORTRESS": 3, "LAIR": 3, "URBUS": 4, "WATUGALUH": 4, "PASTURE": 4,
	"TAMBORA": 5, "CALDERA": 5, "PEKAT": 5, "SANGGAR": 5, "DAHA": 6, "SUNDIAL": 6, "CLOCKS": 6}

const CODE := """
shader_type spatial;
render_mode cull_disabled, specular_disabled;
uniform vec3 cloth : source_color = vec3(0.1, 0.25, 0.6);
uniform vec3 gold : source_color = vec3(0.86, 0.66, 0.26);
uniform vec2 size = vec2(1.9, 1.25);
uniform int shape = 0;       // 0 bendera tiang, 1 panji gantung, 2 umbul-umbul
uniform int emblem = 0;
varying vec2 uv;
vec3 wave(vec2 q, float ph) {
	float gust = 0.72 + 0.28 * sin(TIME * 0.7 + ph * 0.5);
	float x = q.x * size.x, y = q.y * size.y;
	vec3 p = vec3(x, -y, 0.0);
	if (shape == 0) {
		float k = smoothstep(0.0, 0.45, q.x);
		float w = sin(x * 3.6 - TIME * 4.6 + y * 1.1 + ph) * 0.13 + sin(x * 7.3 - TIME * 7.1 - y * 2.3 + ph) * 0.045;
		p.z += w * k * gust + 0.10 * sin(TIME * 0.9 + ph) * q.x;
		p.x -= (0.10 + 0.05 * sin(x * 3.6 - TIME * 4.6)) * q.x * size.x * 0.6;
		p.y -= 0.16 * q.x * q.x * size.x * (1.25 - gust) * 1.6 + 0.02 * sin(x * 5.0 - TIME * 4.0) * k;
	} else if (shape == 1) {
		float k = q.y * q.y;
		p.z += (sin(y * 2.6 - TIME * 2.3 + x * 1.4 + ph) * 0.10 + sin(x * 9.0 + y * 1.5 + TIME * 1.3) * 0.022) * (k + 0.10) * gust + 0.10 * k * gust;
		p.z += 0.018 * sin(q.x * 25.0) * (0.3 + q.y);
		p.x += 0.03 * k * sin(TIME * 1.5 + ph);
	} else {
		float k = smoothstep(0.0, 0.9, q.x);
		p.z += (sin(x * 4.2 - TIME * 4.0 + y * 0.9 + ph) * 0.10 + sin(y * 2.2 - TIME * 3.0) * 0.06) * k * gust;
		p.x -= 0.12 * k * size.x * (1.1 - gust) * (1.0 + sin(y * 1.3 + TIME));
		// pangkal kain mengikuti lengkung bambu (rumus yang sama dengan pole())
		float h = size.y / 0.80;
		float t = (h * 0.98 - y) / (h + 0.5);
		p.x += 0.85 * pow(max(t - 0.62, 0.0) / 0.38, 2.0);
		p.y -= 0.25 * pow(max(t - 0.70, 0.0) / 0.30, 2.0);
	}
	return p;
}
void vertex() {
	uv = UV;
	float ph = (MODEL_MATRIX[3].x + MODEL_MATRIX[3].z) * 0.37;
	vec3 p = wave(UV, ph);
	vec3 a = wave(UV + vec2(0.02, 0.0), ph) - p, b = wave(UV + vec2(0.0, 0.02), ph) - p;
	VERTEX = p;
	NORMAL = normalize(cross(b, a));
}
float seg(vec2 p, vec2 a, vec2 b) { vec2 q = p - a, d = b - a; return length(q - d * clamp(dot(q, d) / dot(d, d), 0.0, 1.0)); }
// jarak ke lambang; p dalam satuan jari-jari, y ke atas
float crest(vec2 p) {
	if (emblem == 1) {
		float d = seg(p, vec2(0.0, 0.62), vec2(0.0, -0.78)) - 0.085;
		d = min(d, seg(p, vec2(-0.34, 0.36), vec2(0.34, 0.36)) - 0.075);
		d = min(d, abs(length(p - vec2(0.0, 0.76)) - 0.15) - 0.06);
		float r = abs(length(p - vec2(0.0, -0.08)) - 0.70) - 0.09;
		d = min(d, max(r, p.y + 0.26));
		d = min(d, min(seg(p, vec2(0.66, -0.20), vec2(0.50, -0.34)), seg(p, vec2(-0.66, -0.20), vec2(-0.50, -0.34))) - 0.12);
		return d;
	}
	if (emblem == 2) {
		vec2 q = vec2(abs(p.x), p.y);
		float d = length(q + vec2(0.42, 0.05)) - 0.95;
		d = max(d, -p.y - 0.72);
		float v = min(abs(p.x) - 0.03, abs(abs(p.x) * 0.9 - fract(p.y * 2.6) / 2.6) - 0.018);
		return min(max(d, -v), seg(p, vec2(0.0, -0.5), vec2(0.06, -0.98)) - 0.045);
	}
	if (emblem == 3) {
		float d = 9.0;
		for (int i = 0; i < 2; i++) {
			vec2 q = vec2(i == 0 ? p.x : -p.x, p.y);
			vec2 u = normalize(vec2(0.68, 0.75));
			vec2 l = vec2(dot(q, vec2(u.y, -u.x)), dot(q, u));
			float w = 0.085 * smoothstep(0.98, 0.62, l.y);
			d = min(d, max(abs(l.x) - w, max(l.y - 0.98, -l.y - 0.45)));
			d = min(d, max(abs(l.y + 0.46) - 0.05, abs(l.x) - 0.24));
			d = min(d, max(abs(l.x) - 0.045, max(l.y + 0.42, -l.y - 0.84)));
			d = min(d, length(l + vec2(0.0, 0.86)) - 0.08);
		}
		return d;
	}
	if (emblem == 4) {
		vec2 q = vec2(abs(p.x), p.y);
		float d = length(q * vec2(1.35, 1.0) - vec2(0.0, -0.24)) - 0.46;
		d = max(d, q.y - 0.16);
		float r = abs(length(q - vec2(0.42, 0.52)) - 0.44) - 0.10 * smoothstep(0.95, 0.1, q.y);
		d = min(d, max(r, max(-(q.x - 0.10), dot(q - vec2(0.42, 0.52), vec2(-0.45, 0.9)))));
		d = min(d, length((q - vec2(0.50, 0.02)) * vec2(0.8, 1.8)) - 0.16);
		return max(d, -(length(q - vec2(0.17, -0.10)) - 0.06));
	}
	if (emblem == 5) {
		float d = max(abs(p.x) - 0.16 - (0.18 - p.y) * 0.72, max(p.y - 0.18, -p.y - 0.72));
		d = max(d, -(max(abs(p.x + 0.06 * sin(p.y * 9.0)) - 0.05 - (0.18 - p.y) * 0.10, p.y - 0.3)));
		vec2 q = p - vec2(0.0, 0.48);
		float f = length(q * vec2(1.5, 0.9 - 0.35 * q.y)) - 0.28;
		return min(d, f);
	}
	if (emblem == 6) {
		vec2 q = vec2(abs(p.x), abs(p.y));
		float d = max(q.x - 0.06 - q.y * 0.62, q.y - 0.68);
		float glass = max(q.x + 0.05 - q.y * 0.62, q.y - 0.60);
		if (p.y > 0.28 || (p.y < 0.0 && p.y > -0.34)) d = max(d, -glass);
		return min(d, max(abs(q.y - 0.76) - 0.08, q.x - 0.56));
	}
	float a = atan(p.y, p.x), r = length(p);
	float ray = pow(abs(cos(a * 4.0)), 2.2);
	float d = r - (0.58 + 0.40 * ray);
	d = max(d, -(abs(r - 0.47) - 0.045));
	return d;
}
void fragment() {
	vec2 m = uv * size;
	float hang = 1.0;
	float ed;
	if (shape == 0) {
		float notch = (abs(uv.y - 0.5) * 2.0);
		float end = size.x * (0.74 + 0.26 * notch);
		ed = min(min(m.y, size.y - m.y), (end - m.x) * 0.92);
	} else if (shape == 1) {
		float end = size.y * (0.84 + 0.16 * (1.0 - abs(uv.x - 0.5) * 2.0));
		ed = min(min(m.x, size.x - m.x), (end - m.y) * 0.9);
	} else {
		float wd = size.x * mix(0.42, 1.0, smoothstep(0.0, 0.30, uv.y)) * (1.0 - 0.10 * abs(sin(m.y * 5.2)));
		ed = min(wd - m.x, size.y - m.y);
	}
	if (ed < 0.0) discard;
	vec3 n = normalize(FRONT_FACING ? NORMAL : -NORMAL);
	float weave = 0.5 + 0.5 * sin(m.x * 900.0) * sin(m.y * 900.0);
	float thin = smoothstep(0.006, 0.002, max(length(dFdx(m)), length(dFdy(m))));
	float stain = sin(m.x * 3.1 + sin(m.y * 2.3) * 2.0) * sin(m.y * 4.7 + 1.3);
	vec3 c = cloth * (0.96 + 0.07 * stain) * mix(1.0, 0.88 + 0.2 * weave, thin);
	c *= mix(1.0, 0.80, smoothstep(0.70, 1.0, shape == 0 ? uv.x : uv.y) * 0.6);
	float g = 0.0;
	float aa = fwidth(ed) + 0.0005;
	if (shape == 2) {
		// pita tumpal: segitiga berderet khas kain Jawa
		float b = fract(m.y / 0.42);
		float tri = smoothstep(-0.02, 0.02, (1.0 - b) * 0.9 - m.x / size.x - 0.06);
		c = mix(c, mix(gold * 0.95, cloth * 0.45, step(0.5, fract(m.y / 0.84))), tri * 0.85);
		g = smoothstep(0.055 + aa, 0.055, ed);
	} else {
		float band = shape == 0 ? 0.060 : 0.075;
		g = smoothstep(band + aa, band, ed);
		g = max(g, smoothstep(0.011 + aa, 0.011, abs(ed - band - 0.030)));
		vec2 o = shape == 0 ? vec2(m.x - size.x * 0.40, size.y * 0.5 - m.y) : vec2(m.x - size.x * 0.5, size.y * 0.42 - m.y);
		float rr = shape == 0 ? size.y * 0.29 : size.x * 0.32;
		float d = crest(o / rr) * rr;
		float da = fwidth(d) + 0.0008;
		g = max(g, smoothstep(da, -da, d));
		c *= mix(0.62, 1.0, smoothstep(0.0, 0.018, d + 0.004));       // bayangan bordir
	}
	c = mix(c, gold * (0.80 + 0.30 * sin(m.x * 420.0 + m.y * 420.0) * thin * 0.5), g);
	c *= 1.0 - 0.35 * smoothstep(0.0035, 0.0, abs(ed - 0.016)) * step(0.4, fract((m.x + m.y) * 60.0)) * thin;   // jahitan
	vec3 wn = (INV_VIEW_MATRIX * vec4(n, 0.0)).xyz;
	ALBEDO = c * (0.74 + 0.30 * abs(wn.y) + 0.14 * n.z);
	NORMAL = n;
	ROUGHNESS = 1.0;
}
void light() {
	// kain tipis: sisi yang membelakangi matahari ikut menyala lembut
	float l = dot(NORMAL, LIGHT);
	DIFFUSE_LIGHT += (max(l, 0.0) * 0.80 + max(-l, 0.0) * 0.34 + 0.08) * ATTENUATION * LIGHT_COLOR / PI;
}
"""
static var _shader: Shader = null
static var _mats := {}
static var _mesh := {}

static func emblem_of(id: String) -> int:
	return int(EMBLEM.get(id, 0))

static func cloth(size: Vector2, shape: int) -> ArrayMesh:
	var k := "c%s%d" % [size, shape]
	if _mesh.has(k):
		return _mesh[k]
	var nx: int = [22, 8, 6][shape]
	var ny: int = [9, 16, 30][shape]
	var v := PackedVector3Array()
	var n := PackedVector3Array()
	var t := PackedVector2Array()
	var ix := PackedInt32Array()
	for j in ny + 1:
		for i in nx + 1:
			var q := Vector2(float(i) / nx, float(j) / ny)
			v.append(Vector3(q.x * size.x, -q.y * size.y, 0))
			n.append(Vector3(0, 0, 1))
			t.append(q)
	for j in ny:
		for i in nx:
			var a := j * (nx + 1) + i
			ix.append_array([a, a + 1, a + nx + 1, a + 1, a + nx + 2, a + nx + 1])
	var arr := []
	arr.resize(Mesh.ARRAY_MAX)
	arr[Mesh.ARRAY_VERTEX] = v
	arr[Mesh.ARRAY_NORMAL] = n
	arr[Mesh.ARRAY_TEX_UV] = t
	arr[Mesh.ARRAY_INDEX] = ix
	var m := ArrayMesh.new()
	m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
	_mesh[k] = m
	return m

static func cloth_mat(c: Color, size: Vector2, shape: int, emblem: int) -> ShaderMaterial:
	var k := "%s%s%d%d" % [c, size, shape, emblem]
	if not _mats.has(k):
		if _shader == null:
			_shader = Shader.new()
			_shader.code = CODE
		var m := ShaderMaterial.new()
		m.shader = _shader
		m.set_shader_parameter("cloth", c)
		# kain emas: lambang dan tepi merah tua supaya tetap terbaca
		m.set_shader_parameter("gold", Color(0.46, 0.08, 0.08) if c.r > 0.75 and c.g > 0.5 else GOLD)
		m.set_shader_parameter("size", size)
		m.set_shader_parameter("shape", shape)
		m.set_shader_parameter("emblem", emblem)
		_mats[k] = m
	return _mats[k]

static func _metal(c: Color, rough: float) -> StandardMaterial3D:
	var k := "m%s" % c
	if not _mats.has(k):
		var m := StandardMaterial3D.new()
		m.albedo_color = c
		m.metallic = 0.55
		m.roughness = rough
		m.rim_enabled = true
		m.rim = 0.3
		_mats[k] = m
	return _mats[k]

## Tiang: umpak batu berundak, batang kayu meruncing bergelang besi, pucuk tombak emas. kind 1 menambah palang dan tali.
static func pole(h: float, kind: int) -> ArrayMesh:
	var k := "p%.1f%d" % [h, kind]
	if _mesh.has(k):
		return _mesh[k]
	var S := []
	for i in 4:
		var st := SurfaceTool.new()
		st.begin(Mesh.PRIMITIVE_TRIANGLES)
		S.append(st)
	var put := func(s: int, m: Mesh, p: Vector3, b := Basis.IDENTITY) -> void:
		(S[s] as SurfaceTool).append_from(m, 0, Transform3D(b, p))
	var cyl := func(r0: float, r1: float, hh: float, seg := 12) -> CylinderMesh:
		var c := CylinderMesh.new()
		c.bottom_radius = r0
		c.top_radius = r1
		c.height = hh
		c.radial_segments = seg
		c.rings = 1
		return c
	var ball := func(r: float) -> SphereMesh:
		var s := SphereMesh.new()
		s.radius = r
		s.height = r * 2.0
		s.radial_segments = 12
		s.rings = 6
		return s
	# 0 batu, 1 kayu, 2 besi, 3 emas
	if kind != 2:
		put.call(0, cyl.call(0.42, 0.40, 0.42, 8), Vector3(0, -0.03, 0))
		put.call(0, cyl.call(0.31, 0.27, 0.22, 8), Vector3(0, 0.28, 0))
		put.call(0, cyl.call(0.21, 0.16, 0.12, 8), Vector3(0, 0.44, 0))
	else:
		put.call(0, cyl.call(0.24, 0.17, 0.36, 8), Vector3(0, 0.06, 0))
	if kind == 2:
		# bambu beruas yang melengkung di pucuk
		var prev := Vector3(0, 0.1, 0)
		var n := 14
		for i in n:
			var t := (i + 1.0) / n
			var q := Vector3(0.85 * pow(maxf(t - 0.62, 0.0) / 0.38, 2.0), 0.1 + (h + 0.5) * t - 0.25 * pow(maxf(t - 0.70, 0.0) / 0.30, 2.0), 0)
			var d := q - prev
			var b := Basis(Quaternion(Vector3.UP, d.normalized()))
			var r := lerpf(0.052, 0.014, t)
			put.call(1, cyl.call(r * 1.06, r, d.length() * 1.03, 8), (prev + q) * 0.5, b)
			put.call(2, cyl.call(r * 1.25, r * 1.25, 0.025, 8), q, b)
			prev = q
	else:
		put.call(1, cyl.call(0.062, 0.042, h - 0.4), Vector3(0, 0.4 + (h - 0.4) * 0.5, 0))
		for y in [0.56, 1.5, h - 0.12]:
			put.call(2, cyl.call(0.074, 0.074, 0.07), Vector3(0, y, 0))
		put.call(3, cyl.call(0.05, 0.075, 0.06), Vector3(0, h + 0.03, 0))
		put.call(3, ball.call(0.085), Vector3(0, h + 0.12, 0))
		put.call(3, cyl.call(0.05, 0.022, 0.06), Vector3(0, h + 0.21, 0))
		put.call(3, cyl.call(0.022, 0.055, 0.10, 6), Vector3(0, h + 0.28, 0), Basis().scaled(Vector3(1, 1, 0.4)))
		put.call(3, cyl.call(0.055, 0.002, 0.24, 6), Vector3(0, h + 0.45, 0), Basis().scaled(Vector3(1, 1, 0.4)))
	if kind == 0:
		# tali pengerek dan cincin
		put.call(2, cyl.call(0.008, 0.008, h - 1.3, 5), Vector3(0.075, 1.2 + (h - 1.3) * 0.5, 0))
		for i in 4:
			put.call(2, cyl.call(0.070, 0.070, 0.022), Vector3(0, h - 0.22 - i * 0.40, 0))
	elif kind == 1:
		var side := Basis(Vector3(0, 0, 1), PI * 0.5)
		put.call(1, cyl.call(0.034, 0.034, 1.62), Vector3(0, h - 0.30, 0.10), side)
		for s in [-1.0, 1.0]:
			put.call(3, ball.call(0.055), Vector3(s * 0.83, h - 0.30, 0.10))
			var d := Vector3(s * 0.70, h - 0.28, 0.10) - Vector3(0, h + 0.02, 0.05)
			put.call(2, cyl.call(0.010, 0.010, d.length(), 5), Vector3(0, h + 0.02, 0.05) + d * 0.5, Basis(Quaternion(Vector3.UP, d.normalized())))
	var out := ArrayMesh.new()
	var mats: Array = [Surf.mat("ashlar", Color(0.62, 0.60, 0.56), true), Surf.mat("wood", Color(0.44, 0.29, 0.17) if kind != 2 else Color(0.72, 0.62, 0.32), true), _metal(Color(0.16, 0.15, 0.15), 0.5), _metal(GOLD, 0.3)]
	for i in 4:
		var c: int = out.get_surface_count()
		(S[i] as SurfaceTool).commit(out)
		if out.get_surface_count() > c:
			out.surface_set_material(c, mats[i])
	_mesh[k] = out
	return out

## kind 0 bendera tiang, 1 panji gantung, 2 umbul-umbul. p = titik di tanah.
static func put(world: Node3D, p: Vector3, rot: float, c: Color, h: float, kind: int, emblem := 0) -> Node3D:
	var root := Node3D.new()
	root.name = "Flag"
	root.position = p
	root.rotation.y = rot
	world.add_child(root)
	var pm := MeshInstance3D.new()
	pm.mesh = pole(h, kind)
	pm.visibility_range_end = 150.0
	root.add_child(pm)
	var size: Vector2 = [Vector2(1.95, 1.25), Vector2(1.40, 2.60 if h > 5.0 else 2.1), Vector2(0.80, h * 0.80)][kind]
	var cm := hang(root, size, kind, c, emblem)
	cm.position = [Vector3(0.06, h - 0.20, 0), Vector3(-0.70, h - 0.33, 0.10), Vector3(0.05, h * 0.98, 0)][kind]
	if world.has_method("add_solid"):
		world.call("add_solid", [Vector2(p.x, p.z), 0.34 if kind != 2 else 0.20], false)
	return root

## Kain saja, misalnya untuk puncak tiang kapal.
static func hang(parent: Node3D, size: Vector2, shape: int, c: Color, emblem: int) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = cloth(size, shape)
	mi.material_override = cloth_mat(c, size, shape, emblem)
	mi.extra_cull_margin = 0.8
	mi.visibility_range_end = 130.0
	parent.add_child(mi)
	return mi
