extends RefCounted
## Enam senjata khas Hidden Class, seluruhnya dibuat di sini: bilah +Y, genggaman di titik asal, ukuran dalam meter.
## Bahan: logam berurat (METAL), energi mengalir (FLOW), dan cincin yang berputar sendiri (SPIN di shader).

## bentuk -> panjang seluruhnya (m)
const LEN := {"Sig_Abyssal": 1.78, "Sig_Aegis": 2.10, "Sig_Chrono": 1.52, "Sig_Nightfall": 0.56, "Sig_Weaver": 0.46, "Sig_Valkyrie": 2.02}
const COL := {"Sig_Abyssal": Color(0.56, 0.24, 1.0), "Sig_Aegis": Color(1.0, 0.78, 0.30), "Sig_Chrono": Color(0.20, 0.88, 1.0), "Sig_Nightfall": Color(1.0, 0.10, 0.18), "Sig_Weaver": Color(0.36, 0.52, 1.0), "Sig_Valkyrie": Color(1.0, 0.86, 0.42)}

const METAL := "shader_type spatial;
render_mode cull_disabled;
uniform vec4 col : source_color = vec4(0.7);
uniform float metal = 1.0;
uniform float rough = 0.3;
uniform vec4 glow : source_color = vec4(0.0);
uniform vec4 spin = vec4(0.0);      // sumbu (xyz) dan kecepatan putar
uniform vec3 pivot = vec3(0.0);
varying vec3 p;
float h(vec3 q) { return fract(sin(dot(q, vec3(12.99, 78.23, 37.72))) * 43758.5); }
float n(vec3 q) { vec3 i = floor(q); vec3 f = fract(q); f = f * f * (3.0 - 2.0 * f);
	return mix(mix(mix(h(i), h(i + vec3(1, 0, 0)), f.x), mix(h(i + vec3(0, 1, 0)), h(i + vec3(1, 1, 0)), f.x), f.y),
		mix(mix(h(i + vec3(0, 0, 1)), h(i + vec3(1, 0, 1)), f.x), mix(h(i + vec3(0, 1, 1)), h(i + vec3(1, 1, 1)), f.x), f.y), f.z); }
vec3 turn(vec3 v, vec3 a, float t) { return v * cos(t) + cross(a, v) * sin(t) + a * dot(a, v) * (1.0 - cos(t)); }
void vertex() {
	p = VERTEX;
	if (spin.w != 0.0) {
		vec3 a = normalize(spin.xyz);
		VERTEX = pivot + turn(VERTEX - pivot, a, TIME * spin.w);
		NORMAL = turn(NORMAL, a, TIME * spin.w);
	}
}
void fragment() {
	// urat tempa memanjang dan goresan halus
	float grain = n(p * vec3(60.0, 9.0, 60.0));
	float vein = n(p * vec3(26.0, 20.0, 26.0) + grain * 1.6);
	vec3 c = col.rgb * (0.80 + 0.30 * vein) * (0.92 + 0.14 * grain);
	float rim = pow(1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0), 3.0);
	ALBEDO = c;
	// dunia game tidak memakai pantulan langit, jadi kilau logam dihitung sendiri: cakrawala terang, tanah gelap
	vec3 nn = FRONT_FACING ? NORMAL : -NORMAL;
	vec3 r = reflect(-VIEW, nn);
	float sky = smoothstep(-0.35, 0.75, r.y + (vein - 0.5) * 0.25 * rough);
	float line = smoothstep(0.10, 0.0, abs(r.y - 0.12 - r.x * 0.35)) * (1.0 - rough);
	vec3 env = mix(vec3(0.05, 0.05, 0.07), vec3(0.80, 0.88, 1.0), sky) + line * 0.8;
	METALLIC = metal * 0.45;
	ROUGHNESS = clamp(rough + (vein - 0.5) * 0.22, 0.05, 1.0);
	EMISSION = glow.rgb * glow.a * (0.10 + rim * 0.9) + c * (0.04 + env * metal * 0.62);
	NORMAL = nn;
}"

const FLOW := "shader_type spatial;
render_mode unshaded, cull_disabled, shadows_disabled;
uniform vec4 col : source_color = vec4(1.0);
uniform float gain = 1.4;
uniform vec4 spin = vec4(0.0);
uniform vec3 pivot = vec3(0.0);
varying vec3 p;
vec3 turn(vec3 v, vec3 a, float t) { return v * cos(t) + cross(a, v) * sin(t) + a * dot(a, v) * (1.0 - cos(t)); }
void vertex() {
	p = VERTEX;
	if (spin.w != 0.0) { vec3 a = normalize(spin.xyz); VERTEX = pivot + turn(VERTEX - pivot, a, TIME * spin.w); }
}
void fragment() {
	float f = 0.5 + 0.5 * sin(p.y * 14.0 - TIME * 3.4 + sin(p.x * 30.0 + TIME) * 1.2);
	float k = 0.72 + 0.28 * sin(TIME * 2.1);
	ALBEDO = mix(col.rgb, vec3(1.0), 0.12 + 0.42 * f * f) * gain * (0.75 + 0.35 * f) * k;
}"

static var _sh := {}

static func _shader(code: String) -> Shader:
	if not _sh.has(code):
		var s := Shader.new()
		s.code = code
		_sh[code] = s
	return _sh[code]

static func metal(c: Color, rough := 0.28, m := 1.0, glow := Color(0, 0, 0, 0), spin := Vector4.ZERO, pivot := Vector3.ZERO) -> ShaderMaterial:
	var o := ShaderMaterial.new()
	o.shader = _shader(METAL)
	o.set_shader_parameter("col", c)
	o.set_shader_parameter("rough", rough)
	o.set_shader_parameter("metal", m)
	o.set_shader_parameter("glow", glow)
	o.set_shader_parameter("spin", spin)
	o.set_shader_parameter("pivot", pivot)
	return o

static func flow(c: Color, gain := 1.4, spin := Vector4.ZERO, pivot := Vector3.ZERO) -> ShaderMaterial:
	var o := ShaderMaterial.new()
	o.shader = _shader(FLOW)
	o.set_shader_parameter("col", c)
	o.set_shader_parameter("gain", gain)
	o.set_shader_parameter("spin", spin)
	o.set_shader_parameter("pivot", pivot)
	return o

# ---------------------------------------------------------------- pembentuk

## Kumpulan segitiga per bahan.
class Bin:
	var k := 1.0
	var st := {}
	var mats := {}
	func bag(name: String, mat: Material) -> SurfaceTool:
		if not st.has(name):
			var s := SurfaceTool.new()
			s.begin(Mesh.PRIMITIVE_TRIANGLES)
			st[name] = s
			mats[name] = mat
		return st[name]
	func tri(s: SurfaceTool, a: Vector3, b: Vector3, c: Vector3) -> void:
		var n := (c - a).cross(b - a)
		if n.length_squared() < 1e-14:
			return
		n = n.normalized()
		for v in [a, b, c]:
			s.set_normal(n)
			s.add_vertex(v * k)
	func quad(s: SurfaceTool, a: Vector3, b: Vector3, c: Vector3, d: Vector3) -> void:
		tri(s, a, b, c)
		tri(s, a, c, d)
	func mesh() -> ArrayMesh:
		var out := ArrayMesh.new()
		for n in st:
			(st[n] as SurfaceTool).index()
			(st[n] as SurfaceTool).commit(out)
			out.surface_set_material(out.get_surface_count() - 1, mats[n])
		return out

## Bilah: daftar irisan [y, pusat x, setengah lebar kiri, setengah lebar kanan, setengah tebal]. Kedua sisi tajam.
static func _blade(b: Bin, s: SurfaceTool, secs: Array, xf := Transform3D.IDENTITY) -> void:
	var ring := func(q: Array) -> Array:
		var y: float = q[0]
		var c: float = q[1]
		var l: float = q[2]
		var r: float = q[3]
		var t: float = q[4]
		var pts := [Vector2(-l, 0), Vector2(-l * 0.62, t * 0.82), Vector2(-l * 0.20, t), Vector2(r * 0.20, t), Vector2(r * 0.62, t * 0.82), Vector2(r, 0)]
		var o := []
		for p in pts:
			o.append(xf * Vector3(c + p.x, y, p.y))
		for i in range(4, 0, -1):
			o.append(xf * Vector3(c + pts[i].x, y, -pts[i].y))
		return o
	var prev: Array = ring.call(secs[0])
	for j in range(1, prev.size() - 1):
		b.tri(s, prev[0], prev[j + 1], prev[j])
	for i in range(1, secs.size()):
		var now: Array = ring.call(secs[i])
		for j in now.size():
			var e := (j + 1) % now.size()
			b.quad(s, prev[j], prev[e], now[e], now[j])
		prev = now
	for j in range(1, prev.size() - 1):
		b.tri(s, prev[0], prev[j], prev[j + 1])

## Pelat dari garis tepi (searah jarum jam atau sebaliknya). [bev] = lebar serongan, [sharp] = tepinya setajam pisau.
static func _plate(b: Bin, s: SurfaceTool, poly: PackedVector2Array, t: float, bev: float, sharp: bool, xf := Transform3D.IDENTITY) -> void:
	if Geometry2D.is_polygon_clockwise(poly):
		poly.reverse()
	var n := poly.size()
	var inn := PackedVector2Array()
	for i in n:
		var a := poly[(i - 1 + n) % n]
		var c := poly[(i + 1) % n]
		var d1 := (poly[i] - a).normalized()
		var d2 := (c - poly[i]).normalized()
		var nr := Vector2(-d1.y - d2.y, d1.x + d2.x)
		var ln := nr.length()
		inn.append(poly[i] + (nr / maxf(ln, 0.3)) * bev * minf(2.0 / maxf(ln, 0.9), 1.5))
	var tr := Geometry2D.triangulate_polygon(inn)
	var oz := 0.0 if sharp else t * 0.62
	for sd in [1.0, -1.0]:
		for i in range(0, tr.size(), 3):
			var p0 := inn[tr[i]]
			var p1 := inn[tr[i + 1]]
			var p2 := inn[tr[i + 2]]
			b.tri(s, xf * Vector3(p0.x, p0.y, t * sd), xf * Vector3(p1.x, p1.y, t * sd), xf * Vector3(p2.x, p2.y, t * sd))
		for i in n:
			var e := (i + 1) % n
			b.quad(s, xf * Vector3(poly[i].x, poly[i].y, oz * sd), xf * Vector3(poly[e].x, poly[e].y, oz * sd), xf * Vector3(inn[e].x, inn[e].y, t * sd), xf * Vector3(inn[i].x, inn[i].y, t * sd))
	if not sharp:
		for i in n:
			var e := (i + 1) % n
			b.quad(s, xf * Vector3(poly[i].x, poly[i].y, -oz), xf * Vector3(poly[e].x, poly[e].y, -oz), xf * Vector3(poly[e].x, poly[e].y, oz), xf * Vector3(poly[i].x, poly[i].y, oz))

## Tabung mengikuti titik-titik; [rad] = jari-jari tiap titik, [flat] = pipih di sumbu z.
static func _tube(b: Bin, s: SurfaceTool, pts: Array, rad: Array, seg := 10, flat := 1.0) -> void:
	var prev: Array = []
	for i in pts.size():
		var d: Vector3 = ((pts[mini(i + 1, pts.size() - 1)] as Vector3) - (pts[maxi(i - 1, 0)] as Vector3)).normalized()
		var z := Vector3(0, 0, 1)
		if absf(d.z) > 0.9:
			z = Vector3(1, 0, 0)
		var x := d.cross(z).normalized()
		z = x.cross(d).normalized()
		var now := []
		for j in seg:
			var a := j * TAU / seg
			now.append((pts[i] as Vector3) + (x * cos(a) + z * sin(a) * flat) * float(rad[i]))
		if i > 0:
			for j in seg:
				b.quad(s, prev[j], prev[(j + 1) % seg], now[(j + 1) % seg], now[j])
		else:
			for j in range(1, seg - 1):
				b.tri(s, now[0], now[j + 1], now[j])
		prev = now
	for j in range(1, seg - 1):
		b.tri(s, prev[0], prev[j], prev[j + 1])

static func _ring(b: Bin, s: SurfaceTool, c: Vector3, r: float, t: float, bas := Basis.IDENTITY, seg := 40, flat := 1.0) -> void:
	for i in seg:
		for j in 6:
			var q := []
			for o in [[0, 0], [1, 0], [1, 1], [0, 1]]:
				var a: float = (i + o[0]) * TAU / seg
				var e: float = (j + o[1]) * TAU / 6.0
				q.append(c + bas * (Vector3(cos(a), sin(a), 0) * (r + cos(e) * t) + Vector3(0, 0, sin(e) * t * flat)))
			b.quad(s, q[0], q[1], q[2], q[3])

static func _ball(b: Bin, s: SurfaceTool, c: Vector3, r: Vector3, seg := 12) -> void:
	for i in seg:
		for j in seg / 2:
			var q := []
			for o in [[0, 0], [1, 0], [1, 1], [0, 1]]:
				var a: float = (i + o[0]) * TAU / seg
				var e: float = -PI * 0.5 + (j + o[1]) * PI / (seg / 2)
				q.append(c + Vector3(cos(a) * cos(e), sin(e), sin(a) * cos(e)) * r)
			b.quad(s, q[0], q[3], q[2], q[1])

## Kristal bersegi enam, lancip di kedua ujung.
static func _gem(b: Bin, s: SurfaceTool, lo: Vector3, hi: Vector3, r: float, flat := 1.0) -> void:
	_tube(b, s, [lo, lo.lerp(hi, 0.28), lo.lerp(hi, 0.62), hi], [0.0005, r, r * 0.86, 0.0005], 6, flat)

static func _wrap(b: Bin, s: SurfaceTool, y0: float, y1: float, r: float, turns: int) -> void:
	# lilitan gagang: pita kulit menyilang
	for d in [1.0, -1.0]:
		var pts := []
		var rad := []
		for i in turns * 10 + 1:
			var t := float(i) / (turns * 10)
			var a: float = t * turns * TAU * d
			pts.append(Vector3(cos(a) * r, lerpf(y0, y1, t), sin(a) * r))
			rad.append(0.0042)
		_tube(b, s, pts, rad, 5)

# ---------------------------------------------------------------- keenam senjata

static var _done := {}

static func mesh(form: String, length: float) -> ArrayMesh:
	var key := "%s|%.3f" % [form, length]
	if _done.has(key):
		return _done[key]
	var b := Bin.new()
	b.k = length / float(LEN[form])
	match form:
		"Sig_Abyssal": _abyssal(b)
		"Sig_Aegis": _aegis(b)
		"Sig_Chrono": _chrono(b)
		"Sig_Nightfall": _nightfall(b)
		"Sig_Weaver": _weaver(b)
		"Sig_Valkyrie": _valkyrie(b)
	_done[key] = b.mesh()
	return _done[key]

## Eclipse Runeblade: bilah hitam terbelah dua, inti void menyala di celahnya, piringan gerhana sebagai pelindung.
static func _abyssal(b: Bin) -> void:
	var c: Color = COL["Sig_Abyssal"]
	var steel := b.bag("steel", metal(Color(0.15, 0.14, 0.20), 0.24, 0.95, Color(c, 0.55)))
	var edge := b.bag("edge", metal(Color(0.58, 0.56, 0.70), 0.14, 1.0, Color(c, 0.35)))
	var gold := b.bag("trim", metal(Color(0.36, 0.30, 0.46), 0.30, 1.0))
	var skin := b.bag("grip", metal(Color(0.07, 0.06, 0.09), 0.75, 0.0))
	var core := b.bag("core", flow(c, 1.7))
	_tube(b, skin, [Vector3(0, -0.36, 0), Vector3(0, 0.0, 0)], [0.0150, 0.0165], 10)
	_wrap(b, gold, -0.34, -0.03, 0.0165, 7)
	_gem(b, core, Vector3(0, -0.455, 0), Vector3(0, -0.36, 0), 0.020)
	for a in 3:
		var v := Vector3(cos(a * TAU / 3.0), 0, sin(a * TAU / 3.0))
		_tube(b, gold, [Vector3(0, -0.352, 0) + v * 0.012, Vector3(0, -0.385, 0) + v * 0.030, Vector3(0, -0.43, 0) + v * 0.020], [0.009, 0.007, 0.001], 6)
	# piringan gerhana: bulatan hitam dengan korona
	var hub := Vector3(0, 0.085, 0)
	_ball(b, steel, hub, Vector3(0.060, 0.060, 0.026), 18)
	_ring(b, core, hub, 0.066, 0.0055, Basis.IDENTITY, 44, 1.6)
	_ring(b, gold, hub, 0.080, 0.0080, Basis.IDENTITY, 44, 1.5)
	# sayap pelindung: empat cakar melengkung
	for sd in [-1.0, 1.0]:
		_plate(b, gold, PackedVector2Array([Vector2(0.066 * sd, 0.045), Vector2(0.12 * sd, 0.030), Vector2(0.185 * sd, 0.060), Vector2(0.235 * sd, 0.135), Vector2(0.185 * sd, 0.105), Vector2(0.125 * sd, 0.095), Vector2(0.075 * sd, 0.115)]), 0.014, 0.010, false)
		_plate(b, steel, PackedVector2Array([Vector2(0.055 * sd, 0.035), Vector2(0.095 * sd, -0.005), Vector2(0.150 * sd, -0.035), Vector2(0.110 * sd, 0.020), Vector2(0.075 * sd, 0.055)]), 0.010, 0.007, false)
	# dua belah bilah dengan takik; celahnya menutup di ujung
	var ys := [0.125, 0.20, 0.33, 0.335, 0.52, 0.525, 0.76, 0.765, 0.98, 1.12, 1.24, 1.325]
	var ws := [0.070, 0.098, 0.088, 0.104, 0.092, 0.106, 0.092, 0.100, 0.090, 0.074, 0.040, 0.002]
	var gp := [0.018, 0.024, 0.024, 0.024, 0.022, 0.022, 0.020, 0.020, 0.017, 0.009, 0.0, 0.0]
	for sd in [-1.0, 1.0]:
		var body := []
		var rim := []
		for i in ys.size():
			var inn: float = gp[i]
			var w: float = ws[i]
			var mid := (inn + w * 0.80) * 0.5
			body.append([ys[i], mid * sd, maxf(w * 0.80 - inn, 0.001) * 0.5, maxf(w * 0.80 - inn, 0.001) * 0.5, 0.0135 * minf(1.0, w / 0.05)])
			rim.append([ys[i], w * 0.86 * sd, maxf(w * 0.14, 0.0008), maxf(w * 0.14, 0.0008), 0.0062 * minf(1.0, w / 0.05)])
		_blade(b, steel, body)
		_blade(b, edge, rim)
	_gem(b, core, Vector3(0, 0.14, 0), Vector3(0, 1.17, 0), 0.0155, 0.72)
	# rune di kedua muka
	for i in 6:
		var y := 0.25 + i * 0.145
		for f in [-1.0, 1.0]:
			for sd in [-1.0, 1.0]:
				var x: float = 0.052 * sd
				var z: float = 0.0142 * f
				for e in [[0.0, 0.0, 0.0, 0.050], [0.0, 0.038, 0.013 * sd, 0.022], [0.0, 0.014, -0.012 * sd, 0.030]]:
					_tube(b, core, [Vector3(x + e[0], y + e[1], z), Vector3(x + e[2], y + e[3], z)], [0.0021, 0.0021], 4)

## Solstice Halberd: tongkat gading, kepala Surya Majapahit berdelapan sinar, tombak, kapak sabit, dan kait.
static func _aegis(b: Bin) -> void:
	var c: Color = COL["Sig_Aegis"]
	var pale := b.bag("shaft", metal(Color(0.88, 0.85, 0.78), 0.45, 0.15))
	var gold := b.bag("trim", metal(Color(0.92, 0.66, 0.24), 0.20, 1.0, Color(c, 0.25)))
	var edge := b.bag("edge", metal(Color(0.90, 0.91, 0.95), 0.12, 1.0, Color(c, 0.22)))
	var core := b.bag("core", flow(c, 1.6))
	_tube(b, pale, [Vector3(0, -0.72, 0), Vector3(0, 0.82, 0)], [0.0155, 0.0150], 12)
	for y in [-0.66, -0.40, 0.34, 0.60, 0.74]:
		_tube(b, gold, [Vector3(0, y - 0.018, 0), Vector3(0, y - 0.010, 0), Vector3(0, y + 0.010, 0), Vector3(0, y + 0.018, 0)], [0.016, 0.0215, 0.0215, 0.016], 12)
	_wrap(b, gold, -0.10, 0.28, 0.0160, 7)
	_gem(b, gold, Vector3(0, -0.80, 0), Vector3(0, -0.69, 0), 0.022)
	var hub := Vector3(0, 0.92, 0)
	_tube(b, gold, [Vector3(0, 0.77, 0), Vector3(0, 0.82, 0), Vector3(0, 0.86, 0)], [0.016, 0.030, 0.022], 12)
	# delapan sinar
	var star := PackedVector2Array()
	for i in 16:
		var a: float = i * TAU / 16.0 + PI * 0.5
		star.append(Vector2(cos(a), sin(a)) * (0.135 if i % 4 == 0 else (0.112 if i % 2 == 0 else 0.066)) + Vector2(0, hub.y))
	_plate(b, gold, star, 0.0125, 0.012, false)
	_ring(b, gold, hub, 0.088, 0.0065, Basis.IDENTITY, 40, 2.0)
	_ring(b, core, hub, 0.050, 0.0045, Basis.IDENTITY, 36, 3.0)
	_ball(b, core, hub, Vector3(0.030, 0.030, 0.022), 14)
	# tombak
	_blade(b, edge, [[1.03, 0, 0.018, 0.018, 0.011], [1.07, 0, 0.044, 0.044, 0.012], [1.12, 0, 0.036, 0.036, 0.011], [1.20, 0, 0.032, 0.032, 0.009], [1.34, 0, 0.0012, 0.0012, 0.0008]])
	_blade(b, core, [[1.06, 0, 0.005, 0.005, 0.0135], [1.20, 0, 0.005, 0.005, 0.0105], [1.27, 0, 0.0005, 0.0005, 0.002]])
	# kapak sabit di satu sisi, kait di sisi lain
	var ax := PackedVector2Array()
	for i in 13:
		var a := lerpf(-1.12, 1.12, i / 12.0)
		ax.append(Vector2(0.075 + cos(a) * 0.205, hub.y + sin(a) * 0.225))
	for i in 9:
		var a := lerpf(0.98, -0.98, i / 8.0)
		ax.append(Vector2(0.060 + cos(a) * 0.098, hub.y + sin(a) * 0.170))
	_plate(b, edge, ax, 0.0095, 0.026, true)
	_ring(b, gold, Vector3(0.168, hub.y, 0), 0.020, 0.005, Basis.IDENTITY, 20, 2.2)
	_ball(b, core, Vector3(0.168, hub.y, 0), Vector3(0.012, 0.012, 0.010), 8)
	_plate(b, edge, PackedVector2Array([Vector2(-0.105, hub.y + 0.050), Vector2(-0.175, hub.y + 0.030), Vector2(-0.262, hub.y - 0.055), Vector2(-0.190, hub.y - 0.020), Vector2(-0.110, hub.y - 0.040)]), 0.010, 0.016, true)

## Astrolabe Longbow: busur biru malam berlapis kuningan, astrolab berputar di pelindung tangan, tali dari cahaya.
static func _chrono(b: Bin) -> void:
	var c: Color = COL["Sig_Chrono"]
	var wood := b.bag("limb", metal(Color(0.08, 0.16, 0.26), 0.30, 0.65, Color(c, 0.30)))
	var brass := b.bag("trim", metal(Color(0.80, 0.60, 0.30), 0.22, 1.0))
	var skin := b.bag("grip", metal(Color(0.10, 0.08, 0.08), 0.8, 0.0))
	var core := b.bag("core", flow(c, 1.5))
	# lengan busur: melengkung ke depan (+z) di tengah, ujung membalik
	for sd in [-1.0, 1.0]:
		var pts := []
		var rad := []
		for i in 15:
			var t := i / 14.0
			pts.append(Vector3(0, sd * (0.075 + 0.685 * t), 0.020 - 0.235 * pow(t, 1.7) + 0.10 * pow(maxf(t - 0.72, 0.0) / 0.28, 2.0)))
			rad.append(lerpf(0.021, 0.0085, t))
		_tube(b, wood, pts, rad, 8, 1.5)
		for i in [1, 4, 7, 10]:
			var q: Vector3 = pts[i]
			_ring(b, brass, q, float(rad[i]) + 0.004, 0.0045, Basis(Vector3.RIGHT, PI * 0.5 - 0.35 * sd * i / 14.0), 14)
		# urat cahaya di punggung lengan
		for i in 12:
			_tube(b, core, [(pts[i + 1] as Vector3) + Vector3(0, 0, float(rad[i + 1]) * 1.5), (pts[i + 2] as Vector3) + Vector3(0, 0, float(rad[i + 2]) * 1.5)], [0.0022, 0.0022], 4)
		_gem(b, core, pts[14], (pts[14] as Vector3) + Vector3(0, 0.065 * sd, 0.045), 0.010)
	var n0 := 0.76
	var nz := 0.020 - 0.235 + 0.10
	_tube(b, core, [Vector3(0, -n0, nz), Vector3(0, n0, nz)], [0.0022, 0.0022], 4)
	_tube(b, skin, [Vector3(0, -0.085, 0.012), Vector3(0, 0.0, 0.004), Vector3(0, 0.085, 0.012)], [0.020, 0.017, 0.020], 10)
	# astrolab di depan genggaman: cincin berskala, lingkar ekliptika, dan jarum berputar berlawanan
	var hub := Vector3(0, 0.0, 0.052)
	_ring(b, brass, hub, 0.150, 0.0070, Basis.IDENTITY, 52, 0.8)
	_ring(b, core, hub, 0.141, 0.0022, Basis.IDENTITY, 52)
	for i in 24:
		var d := Vector3(cos(i * TAU / 24.0), sin(i * TAU / 24.0), 0)
		_tube(b, brass, [hub + d * (0.118 if i % 6 == 0 else 0.130), hub + d * 0.146], [0.0032 if i % 6 == 0 else 0.0018, 0.0026 if i % 6 == 0 else 0.0018], 4)
	var in1 := b.bag("spin1", metal(Color(0.86, 0.68, 0.36), 0.2, 1.0, Color(0, 0, 0, 0), Vector4(0, 0, 1, 0.7), hub * b.k))
	_ring(b, in1, hub + Vector3(0.026, 0, 0), 0.078, 0.0045, Basis.IDENTITY, 36, 0.8)
	for i in 5:
		var d := Vector3(cos(i * TAU / 5.0), sin(i * TAU / 5.0), 0)
		_gem(b, in1, hub + Vector3(0.026, 0, 0) + d * 0.074, hub + Vector3(0.026, 0, 0) + d * 0.108, 0.006)
	var in2 := b.bag("spin2", flow(c, 1.7, Vector4(0, 0, 1, -1.9), hub * b.k))
	_gem(b, in2, hub + Vector3(0, -0.030, 0.004), hub + Vector3(0, 0.116, 0.004), 0.0065, 0.5)
	_gem(b, in2, hub + Vector3(-0.022, 0, 0.004), hub + Vector3(0.078, 0, 0.004), 0.0055, 0.5)
	_ball(b, brass, hub + Vector3(0, 0, 0.004), Vector3(0.014, 0.014, 0.010), 10)
	for sd in [-1.0, 1.0]:
		_tube(b, brass, [Vector3(0, 0.082 * sd, 0.018), Vector3(0, 0.118 * sd, 0.040), hub + Vector3(0, 0.146 * sd, 0)], [0.008, 0.006, 0.005], 6)

## Phantom Chakram: cincin bergerigi sabit, genggam di tepinya, urat merah, dan rantai bayangan.
static func _nightfall(b: Bin) -> void:
	var c: Color = COL["Sig_Nightfall"]
	var dark := b.bag("steel", metal(Color(0.13, 0.12, 0.15), 0.26, 0.95, Color(c, 0.45)))
	var edge := b.bag("edge", metal(Color(0.72, 0.70, 0.76), 0.12, 1.0, Color(c, 0.25)))
	var skin := b.bag("grip", metal(Color(0.16, 0.05, 0.07), 0.8, 0.0))
	var core := b.bag("core", flow(c, 1.6))
	var hub := Vector3(0, 0.205, 0)
	# enam sabit tajam berputar searah
	for i in 6:
		var a0 := i * TAU / 6.0 + 0.35
		var out := PackedVector2Array()
		for j in 9:
			var t := j / 8.0
			var a := a0 + t * (TAU / 6.0 + 0.16)
			out.append(Vector2(hub.x, hub.y) + Vector2(cos(a), sin(a)) * (0.196 + 0.072 * pow(t, 1.5)))
		for j in 7:
			var t := 1.0 - j / 6.0
			var a := a0 + t * (TAU / 6.0 + 0.02)
			out.append(Vector2(hub.x, hub.y) + Vector2(cos(a), sin(a)) * (0.186 + 0.010 * t))
		_plate(b, edge, out, 0.0062, 0.013, true, Transform3D(Basis.IDENTITY, Vector3(0, 0, 0.0018 * (1 if i % 2 == 0 else -1))))
	_ring(b, dark, hub, 0.186, 0.0135, Basis.IDENTITY, 54, 0.75)
	_ring(b, core, hub, 0.1725, 0.0030, Basis.IDENTITY, 54, 1.0)
	for i in 6:
		var d := Vector3(cos(i * TAU / 6.0 + 0.3), sin(i * TAU / 6.0 + 0.3), 0)
		for f in [-1.0, 1.0]:
			_gem(b, core, hub + d * 0.178 + Vector3(0, 0, 0.011 * f), hub + d * 0.200 + Vector3(0, 0, 0.007 * f), 0.0042)
	# genggaman: busur bawah dibalut kulit
	var pts := []
	for i in 9:
		var a := -PI * 0.5 + lerpf(-0.42, 0.42, i / 8.0)
		pts.append(hub + Vector3(cos(a), sin(a), 0) * 0.190)
	_tube(b, skin, pts, [0.016, 0.019, 0.019, 0.019, 0.019, 0.019, 0.019, 0.019, 0.016], 10)
	# rantai bayangan menggantung
	for i in 7:
		_ring(b, dark, Vector3(0.060 + 0.006 * sin(i * 1.3), -0.030 - i * 0.023, 0), 0.0105, 0.0026, Basis(Vector3.UP, PI * 0.5 * (i % 2)) * Basis.IDENTITY.scaled(Vector3(0.7, 1.25, 1.0)), 12)
	_gem(b, core, Vector3(0.060, -0.255, 0), Vector3(0.060, -0.190, 0), 0.009)

## Armillary Grimoire: kitab terbuka melayang di atas telapak, dikelilingi tiga cincin bintang.
static func _weaver(b: Bin) -> void:
	var c: Color = COL["Sig_Weaver"]
	var skin := b.bag("grip", metal(Color(0.09, 0.10, 0.24), 0.55, 0.1, Color(c, 0.18)))
	var gold := b.bag("trim", metal(Color(0.86, 0.68, 0.36), 0.22, 1.0))
	var page := b.bag("page", metal(Color(0.90, 0.86, 0.74), 0.9, 0.0))
	var core := b.bag("core", flow(c, 1.6))
	var hub := Vector3(0, 0.235, 0.0)
	# dua sampul membentuk V, halaman melengkung di dalamnya; muka buku menghadap ke pemegang
	for sd in [-1.0, 1.0]:
		var bas := Basis(Vector3.UP, -0.42 * sd)
		var at := Transform3D(Basis(Vector3.RIGHT, -0.55) * bas, hub)
		var w: float = 0.125 * sd
		_plate(b, skin, PackedVector2Array([Vector2(0.002 * sd, -0.092), Vector2(w, -0.092), Vector2(w, 0.092), Vector2(0.002 * sd, 0.092)]), 0.0042, 0.003, false, at)
		for k in 3:
			var off := Transform3D(Basis(Vector3.UP, 0.10 * sd * k), Vector3(0, 0, 0.010 + 0.006 * k))
			_plate(b, page, PackedVector2Array([Vector2(0.003 * sd, -0.084), Vector2(w * 0.93, -0.084), Vector2(w * 0.93, 0.084), Vector2(0.003 * sd, 0.084)]), 0.0022, 0.001, false, at * off)
		for y in [-0.080, 0.080]:
			_plate(b, gold, PackedVector2Array([Vector2(w * 1.03, y - 0.015), Vector2(w * 1.03, y + 0.015), Vector2(w * 0.74, y + 0.015 * signf(y)), Vector2(w * 0.74, y)]), 0.0065, 0.003, false, at)
		# baris aksara yang menyala
		for i in 6:
			var y := 0.060 - i * 0.022
			_tube(b, core, [at * Vector3(w * 0.22, y, 0.0285 + 0.10 * absf(w) * 0.5), at * Vector3(w * (0.80 - 0.1 * (i % 3)), y, 0.0285 + 0.10 * absf(w))], [0.0014, 0.0014], 4)
	_gem(b, core, hub + Vector3(0, -0.145, 0.01), hub + Vector3(0, -0.075, 0.01), 0.012)
	# tiga cincin armilari, masing-masing dengan bintangnya
	var axes := [Vector3(0.20, 1.0, 0.25), Vector3(-0.85, 0.55, 0.20), Vector3(0.70, 0.60, -0.45)]
	for i in 3:
		var ax: Vector3 = (axes[i] as Vector3).normalized()
		var sp := Vector4(ax.x, ax.y, ax.z, [0.9, -0.7, 0.55][i])
		var r := 0.185 + 0.022 * i
		# cincin tegak lurus terhadap sumbu lain supaya putarannya terlihat
		var nrm := ax.cross(Vector3(0, 0, 1)).normalized()
		var rb := Basis(ax, nrm.cross(ax).normalized(), nrm)
		var g := b.bag("ring%d" % i, metal(Color(0.88, 0.72, 0.40), 0.18, 1.0, Color(c, 0.3), sp, hub * b.k))
		_ring(b, g, hub, r, 0.0034, rb, 48, 1.8)
		var s := b.bag("star%d" % i, flow(c.lightened(0.2), 1.8, sp, hub * b.k))
		for k in 2:
			var d := rb * Vector3(cos(k * PI + i), sin(k * PI + i), 0) * r
			_ball(b, s, hub + d, Vector3.ONE * 0.0125, 8)

## Genesis Twinblade: bilah perak di atas, bilah emas di bawah, sayap di kedua pelindung, petir di alurnya.
static func _valkyrie(b: Bin) -> void:
	var c: Color = COL["Sig_Valkyrie"]
	var silver := b.bag("silver", metal(Color(0.88, 0.91, 0.97), 0.13, 1.0, Color(0.6, 0.85, 1.0, 0.25)))
	var gold := b.bag("gold", metal(Color(0.98, 0.72, 0.28), 0.16, 1.0, Color(c, 0.28)))
	var skin := b.bag("grip", metal(Color(0.16, 0.20, 0.32), 0.7, 0.0))
	var bolt := b.bag("core", flow(Color(0.75, 0.92, 1.0), 1.5))
	var sun := b.bag("core2", flow(c, 1.5))
	_tube(b, skin, [Vector3(0, -0.22, 0), Vector3(0, 0, 0), Vector3(0, 0.22, 0)], [0.0160, 0.0180, 0.0160], 12)
	_wrap(b, gold, -0.20, 0.20, 0.0172, 8)
	_tube(b, gold, [Vector3(0, -0.018, 0), Vector3(0, 0, 0), Vector3(0, 0.018, 0)], [0.018, 0.024, 0.018], 12)
	for e in [1.0, -1.0]:
		var mt := silver if e > 0.0 else gold
		var gl := bolt if e > 0.0 else sun
		var xf := Transform3D(Basis(Vector3(0, 0, 1), 0.0 if e > 0.0 else PI), Vector3.ZERO)
		_tube(b, gold, [xf * Vector3(0, 0.215, 0), xf * Vector3(0, 0.245, 0), xf * Vector3(0, 0.285, 0)], [0.017, 0.031, 0.020], 12)
		# sayap: tiga helai bulu logam tiap sisi
		for sd in [-1.0, 1.0]:
			for k in 3:
				var r0 := 0.022
				var ln: float = [0.155, 0.125, 0.092][k]
				var an: float = [0.42, 0.10, -0.24][k]
				var d := Vector2(cos(an) * sd, sin(an))
				var nn: Vector2 = Vector2(-d.y, d.x) * sd
				var o := Vector2(0, 0.252)
				_plate(b, gold if e > 0.0 else silver, PackedVector2Array([o + d * r0 - nn * 0.010, o + d * ln * 0.60 - nn * 0.012, o + d * ln + nn * 0.016, o + d * ln * 0.62 + nn * 0.012, o + d * r0 + nn * 0.010]), 0.0070 - 0.001 * k, 0.005, false, xf)
		_ball(b, gl, xf * Vector3(0, 0.252, 0), Vector3(0.017, 0.017, 0.034), 12)
		# bilah agak melengkung, punggung bergelombang
		var secs := []
		for i in 15:
			var t := i / 14.0
			var w := lerpf(0.030, 0.043, sin(t * PI * 0.85)) * (1.0 if t < 0.80 else maxf(1.0 - pow((t - 0.80) / 0.20, 1.6), 0.02))
			secs.append([0.285 + 0.725 * t, 0.050 * sin(t * PI * 0.5) * t, w * 1.12, w * 0.88, 0.0098 * (1.0 - 0.55 * t)])
		_blade(b, mt, secs, xf)
		var gs := []
		for i in range(1, 11):
			var q: Array = secs[i]
			gs.append([q[0], q[1], 0.0042 * (1.0 - i * 0.07), 0.0042 * (1.0 - i * 0.07), float(q[4]) + 0.0012])
		_blade(b, gl, gs, xf)
