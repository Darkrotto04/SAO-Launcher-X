extends RefCounted
## Floor 6 Daha: perkakas bertema waktu (roda gigi berputar, menara jam, jam pasir raksasa, gunungan wayang, gong,
## rak lontar, jam matahari) dan bangunan khas enam area openworld-nya. `t` = pembantu kota (town.gd) seperti di nusa.gd.
## `g` = kantong benda berputar: diisi gear()/dial() lalu digambar sekali oleh flush().

const Nusa = preload("res://scripts/nusa.gd")
const Biomes = preload("res://scripts/biomes.gd")
const Surf = preload("res://scripts/surf.gd")

const BRASS := Color(0.80, 0.58, 0.24)
const COPPER := Color(0.64, 0.35, 0.20)
const RUST := Color(0.40, 0.25, 0.17)
const VERDI := Color(0.26, 0.48, 0.42)
const TEAL := Color(0.30, 0.95, 0.88)
const GOLD := Color(0.95, 0.74, 0.30)

const SPIN_SHADER := """
shader_type spatial;
render_mode cull_disabled;
uniform vec4 col : source_color = vec4(1.0);
uniform float speed = 0.0;
uniform float glow = 0.0;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
varying vec2 q;
void vertex() {
	float a = TIME * speed;
	mat2 m = mat2(vec2(cos(a), sin(a)), vec2(-sin(a), cos(a)));
	q = VERTEX.xy;
	VERTEX.xy = m * VERTEX.xy;
	NORMAL.xy = m * NORMAL.xy;
}
void fragment() {
	float n = texture(noise_tex, q * 0.45).r;
	float f = texture(noise_tex, q * 1.9).r;
	vec3 c = col.rgb * (0.62 + 0.62 * n);
	c = mix(c, c * vec3(0.45, 0.75, 0.70) + vec3(0.0, 0.05, 0.04), smoothstep(0.56, 0.70, f) * 0.6);
	ALBEDO = mix(c, col.rgb, clamp(glow, 0.0, 1.0));
	METALLIC = glow > 0.0 ? 0.0 : 0.35;
	ROUGHNESS = 0.48;
	EMISSION = col.rgb * glow;
}
"""

static var _meshes := {}
static var _shader: Shader = null

# ---------------------------------------------------------------------------
# Bentuk
# ---------------------------------------------------------------------------

static func _quad(st: SurfaceTool, a: Vector3, b: Vector3, c: Vector3, d: Vector3, n: Vector3) -> void:
	var pts := [a, b, c, a, c, d]
	# sisi luar dihadapkan ke n
	if (b - a).cross(c - a).dot(n) > 0.0:
		pts = [a, c, b, a, d, c]
	for p in pts:
		st.set_normal(n)
		st.add_vertex(p)

static func _bar(st: SurfaceTool, c: Vector3, dir: Vector2, len0: float, len1: float, wd: float, th: float) -> void:
	var u := Vector3(dir.x, dir.y, 0)
	var v := Vector3(-dir.y, dir.x, 0) * wd * 0.5
	var z := Vector3(0, 0, th * 0.5)
	var a := c + u * len0
	var b := c + u * len1
	_quad(st, a - v + z, b - v * 0.8 + z, b + v * 0.8 + z, a + v + z, Vector3(0, 0, 1))
	_quad(st, a - v - z, b - v * 0.8 - z, b + v * 0.8 - z, a + v - z, Vector3(0, 0, -1))
	_quad(st, a + v - z, b + v * 0.8 - z, b + v * 0.8 + z, a + v + z, v.normalized())
	_quad(st, a - v - z, b - v * 0.8 - z, b - v * 0.8 + z, a - v + z, -v.normalized())
	_quad(st, b - v * 0.8 - z, b + v * 0.8 - z, b + v * 0.8 + z, b - v * 0.8 + z, u)

## Roda gigi jari-jari 1, tebal 1 (diskala lewat sumbu Z), menghadap +Z.
static func _gear_mesh(teeth: int) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var n := teeth * 4
	var zz := Vector3(0, 0, 0.5)
	var ro := func(i: int) -> float: return 1.0 if posmod(i, 4) in [1, 2] else 0.83
	for i in n:
		var a0 := (i + 0.5) * TAU / n
		var a1 := (i + 1.5) * TAU / n
		var d0 := Vector3(sin(a0), cos(a0), 0)
		var d1 := Vector3(sin(a1), cos(a1), 0)
		var r0: float = ro.call(i)
		var r1: float = ro.call(i + 1)
		_quad(st, d0 * 0.64 + zz, d0 * r0 + zz, d1 * r1 + zz, d1 * 0.64 + zz, Vector3(0, 0, 1))
		_quad(st, d0 * 0.64 - zz, d0 * r0 - zz, d1 * r1 - zz, d1 * 0.64 - zz, Vector3(0, 0, -1))
		var e := d1 * r1 - d0 * r0
		var nn := Vector3(e.y, -e.x, 0).normalized()
		if nn.dot(d0) < 0.0:
			nn = -nn
		_quad(st, d0 * r0 - zz, d1 * r1 - zz, d1 * r1 + zz, d0 * r0 + zz, nn)
		_quad(st, d0 * 0.64 - zz, d1 * 0.64 - zz, d1 * 0.64 + zz, d0 * 0.64 + zz, -d0)
	var k := 6 if teeth > 12 else 5
	for i in k:
		var a := i * TAU / k
		_bar(st, Vector3.ZERO, Vector2(sin(a), cos(a)), 0.14, 0.70, 0.17, 0.7)
	for i in 12:
		var a0 := i * TAU / 12.0
		var a1 := (i + 1) * TAU / 12.0
		var d0 := Vector3(sin(a0), cos(a0), 0) * 0.24
		var d1 := Vector3(sin(a1), cos(a1), 0) * 0.24
		var h := Vector3(0, 0, 0.75)
		_quad(st, h, d0 + h, d1 + h, h, Vector3(0, 0, 1))
		_quad(st, -h, d0 - h, d1 - h, -h, Vector3(0, 0, -1))
		_quad(st, d0 - h, d1 - h, d1 + h, d0 + h, (d0 + d1).normalized())
	return st.commit()

## Jarum jam: ujung lancip di +Y.
static func _hand_mesh() -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	_bar(st, Vector3.ZERO, Vector2(0, 1), -0.18, 0.74, 0.075, 1.0)
	var pts := [Vector3(-0.09, 0.70, 0.5), Vector3(0.09, 0.70, 0.5), Vector3(0, 1.0, 0.5)]
	for s in [1.0, -1.0]:
		for p in pts:
			st.set_normal(Vector3(0, 0, s))
			st.add_vertex(Vector3(p.x, p.y, p.z * s))
	return st.commit()

static func _mesh(id: String) -> ArrayMesh:
	if not _meshes.has(id):
		_meshes[id] = _hand_mesh() if id == "hand" else _gear_mesh(int(id.substr(1)))
	return _meshes[id]

static func spin(g: Dictionary, id: String, c: Color, speed: float, glow: float, xf: Transform3D) -> void:
	var key := "%s|%s|%.2f|%.1f" % [id, c.to_html(), speed, glow]
	if not g.has(key):
		g[key] = {"id": id, "c": c, "s": speed, "g": glow, "xf": []}
	(g[key]["xf"] as Array).append(xf)

static func flush(w: Node3D, g: Dictionary) -> void:
	if _shader == null:
		_shader = Shader.new()
		_shader.code = SPIN_SHADER
	for key in g:
		var e: Dictionary = g[key]
		var mesh := _mesh(e["id"]).duplicate() as ArrayMesh
		var m := ShaderMaterial.new()
		m.shader = _shader
		m.set_shader_parameter("col", e["c"])
		m.set_shader_parameter("speed", e["s"])
		m.set_shader_parameter("glow", e["g"])
		m.set_shader_parameter("noise_tex", w.call("_noise_texture", 0.05, 21))
		mesh.surface_set_material(0, m)
		Biomes.many(w, mesh, e["xf"], float(e["g"]) <= 0.0)
	g.clear()

## Roda gigi: b.z = arah hadap.
static func gear(g: Dictionary, at: Vector3, b: Basis, r: float, th: float, c: Color, speed := 0.0, teeth := 14) -> void:
	spin(g, "g%d" % teeth, c, speed, 0.0, Transform3D(b * Basis().scaled(Vector3(r, r, th)), at))

## Benda dasar dengan skala bebas; sumbu mendatar silinder/kerucut dan semua sumbu bola = jari-jari.
static func _prim(t: RefCounted, kind: String, c: Color, xf: Transform3D, emit := 0.0) -> void:
	if kind != "box":
		xf.basis = xf.basis * Basis().scaled(Vector3(2.0, 2.0 if kind == "sph" else 1.0, 2.0))
	t.call("_prim_batch", kind, t.get({"box": "_unit_box", "cyl": "_unit_cyl", "cone": "_unit_cone", "sph": "_unit_sph"}[kind]), c, xf, emit)

## Balok miring dari a ke b.
static func beam(t: RefCounted, a: Vector3, b: Vector3, wd: float, c: Color, round_ := false) -> void:
	var d := b - a
	var up := d.normalized()
	var x := up.cross(Vector3(0.21, 0.13, 1.0)).normalized()
	_prim(t, "cyl" if round_ else "box", c, Transform3D(Basis(x, up, x.cross(up)) * Basis().scaled(Vector3(wd, d.length(), wd)), (a + b) * 0.5))

## Muka jam menghadap b.z: piring, bingkai, 12 angka menyala, dan dua jarum berputar.
static func dial(t: RefCounted, g: Dictionary, at: Vector3, b: Basis, r: float, face := Color(0.93, 0.87, 0.72), mark := Color(0.30, 0.18, 0.10), glow := 0.0) -> void:
	var flat := b * Basis(Vector3.RIGHT, PI * 0.5)
	t.set("skin", "plain")
	_prim(t, "cyl", BRASS, Transform3D(flat * Basis().scaled(Vector3(r * 1.10, r * 0.10, r * 1.10)), at - b.z * r * 0.02))
	_prim(t, "cyl", face, Transform3D(flat * Basis().scaled(Vector3(r, r * 0.10, r)), at + b.z * r * 0.03), 0.55 if glow > 0.0 else 0.18)
	for i in 12:
		var a := i * TAU / 12.0
		var big := i % 3 == 0
		var rb := b * Basis(Vector3(0, 0, 1), -a)
		_prim(t, "box", mark, Transform3D(rb * Basis().scaled(Vector3(r * (0.10 if big else 0.055), r * (0.24 if big else 0.15), r * 0.05)), at + rb * Vector3(0, r * 0.80, r * 0.10)), glow)
	_prim(t, "sph", BRASS, Transform3D(b * Basis().scaled(Vector3.ONE * r * 0.11), at + b.z * r * 0.12))
	t.set("skin", "")
	var hc := mark if glow > 0.0 else Color(0.16, 0.10, 0.07)
	spin(g, "hand", hc, -0.35, glow, Transform3D(b * Basis().scaled(Vector3(r * 0.95, r * 0.80, r * 0.05)), at + b.z * r * 0.13))
	spin(g, "hand", hc, -0.05, glow, Transform3D(b * Basis(Vector3(0, 0, 1), -1.1) * Basis().scaled(Vector3(r * 1.5, r * 0.52, r * 0.05)), at + b.z * r * 0.17))

## Menara jam: kaki batu, badan bata, muka jam di empat sisi, rumah genta terbuka, dan atap tumpang (meru).
static func tower(t: RefCounted, g: Dictionary, x: float, z: float, s: float, h: float, rot := 0.0, tiers := 3, c := Nusa.BRICK) -> void:
	var y: float = float(t.call("gy", x, z)) - 0.8
	var o := Vector3(x, y, z)
	var b := Basis(Vector3.UP, rot)
	var stone := Nusa.ANDESITE.lightened(0.16)
	var bx := func(yy: float, wd: float, hh: float, col: Color, sk: String) -> void:
		t.set("skin", sk)
		t.call("box", o + Vector3(0, yy, 0), Vector3(wd, hh, wd), col, rot)
		t.set("skin", "")
	bx.call(0.0, s * 1.36, 1.8, stone, "ashlar")
	bx.call(1.8, s * 1.18, 0.5, stone.lightened(0.1), "ashlar")
	var h1 := h * 0.46
	bx.call(2.3, s, h1, c, "brick")
	bx.call(2.3 + h1 * 0.48, s * 1.05, 0.35, stone, "ashlar")
	bx.call(2.3 + h1, s * 1.14, 0.5, stone.lightened(0.1), "ashlar")
	var y2 := 2.8 + h1
	var h2 := s * 1.02
	bx.call(y2, s * 0.94, h2, c.lightened(0.06), "brick")
	bx.call(y2 + h2, s * 1.12, 0.45, stone.lightened(0.1), "ashlar")
	var y3 := y2 + h2 + 0.45
	var h3 := s * 0.62
	for k in 4:
		var bb := b * Basis(Vector3.UP, k * PI * 0.5)
		dial(t, g, o + bb * Vector3(0, y2 + h2 * 0.5, s * 0.49), bb, s * 0.41)
		t.set("skin", "ashlar")
		t.call("box", o + bb * Vector3(s * 0.50, 2.3, s * 0.50), Vector3(s * 0.14, h1, s * 0.14), stone, rot)
		t.set("skin", "plain")
		for i in 2:
			var wy := 2.3 + h1 * (0.16 + 0.50 * i)
			t.call("box", o + bb * Vector3(0, wy, s * 0.505), Vector3(s * 0.20, h1 * 0.22, 0.10), Color(1.0, 0.72, 0.36), rot + k * PI * 0.5, 1.1)
			t.call("box", o + bb * Vector3(0, wy + h1 * 0.22, s * 0.52), Vector3(s * 0.30, 0.22, 0.25), GOLD.darkened(0.1), rot + k * PI * 0.5)
		t.set("skin", "woodv")
		t.call("box", o + bb * Vector3(s * 0.38, y3, s * 0.38), Vector3(s * 0.10, h3, s * 0.10), Nusa.TEAK, rot)
		t.set("skin", "")
	# roda gigi terbuka di badan menara
	gear(g, o + b * Vector3(s * 0.56, 2.3 + h1 * 0.74, s * 0.10), b * Basis(Vector3.UP, PI * 0.5), s * 0.30, 0.30, BRASS, 0.5, 14)
	gear(g, o + b * Vector3(s * 0.56, 2.3 + h1 * 0.74 - s * 0.46, -s * 0.05), b * Basis(Vector3.UP, PI * 0.5), s * 0.20, 0.30, COPPER, -0.75, 10)
	# genta
	t.set("skin", "plain")
	t.call("cyl", o + Vector3(0, y3 + h3 * 0.20, 0), s * 0.19, h3 * 0.42, BRASS)
	t.call("sph", o + Vector3(0, y3 + h3 * 0.62, 0), Vector3(s * 0.19, h3 * 0.20, s * 0.19), BRASS)
	t.call("cyl", o + Vector3(0, y3 + h3 * 0.17, 0), s * 0.225, h3 * 0.07, GOLD)
	t.set("skin", "")
	var yy := y3 + h3
	var ww := s * 1.42
	for i in tiers:
		var hh := s * (0.42 - i * 0.03)
		Nusa.frust(t, o + Vector3(0, yy, 0), b, Vector3(ww, hh, ww), 0.36, 0.36, Nusa.TERRA.darkened(0.06 * i), "tile")
		yy += hh
		if i < tiers - 1:
			bx.call(yy - 0.05, ww * 0.34, s * 0.13, Nusa.TEAK, "woodv")
			yy += s * 0.10
		ww *= 0.70
	Nusa.frust(t, o + Vector3(0, yy, 0), b, Vector3(ww * 0.50, s * 0.42, ww * 0.50), 0.05, 0.05, Nusa.TERRA.darkened(0.2), "tile")
	Nusa.ratna(t, o + Vector3(0, yy + s * 0.34, 0), s * 0.10, GOLD)
	t.get("w").call("add_solid", [Vector2(x, z), s * 0.96, Vector2(s, s) * 0.68, rot])

static func _lathe(st: SurfaceTool, prof: Array, seg := 24) -> void:
	for i in seg:
		var a0 := i * TAU / seg
		var a1 := (i + 1) * TAU / seg
		for k in prof.size() - 1:
			var p: Vector2 = prof[k]
			var q: Vector2 = prof[k + 1]
			var e := q - p
			var pts := []
			for c in [[p, a0], [q, a0], [q, a1], [p, a0], [q, a1], [p, a1]]:
				var v: Vector2 = c[0]
				var n2 := Vector2(e.y, -e.x).normalized()
				st.set_normal(Vector3(sin(c[1]) * n2.x, n2.y, cos(c[1]) * n2.x))
				st.add_vertex(Vector3(sin(c[1]) * v.x, v.y, cos(c[1]) * v.x))

## Jam pasir raksasa (tinggi 2 satuan sebelum diskala): kaca, pasir menyala, dan rangka kayu-kuningan.
static func _hourglass_mesh() -> ArrayMesh:
	if _meshes.has("hourglass"):
		return _meshes["hourglass"]
	var am := ArrayMesh.new()
	var add := func(prof: Array, m: Material) -> void:
		var st := SurfaceTool.new()
		st.begin(Mesh.PRIMITIVE_TRIANGLES)
		_lathe(st, prof)
		st.commit(am)
		am.surface_set_material(am.get_surface_count() - 1, m)
	var sand := Biomes._mat(Color(1.0, 0.72, 0.28), 0.55, 0.9)
	add.call([Vector2(0.001, 0.13), Vector2(0.46, 0.13), Vector2(0.52, 0.30), Vector2(0.30, 0.50), Vector2(0.02, 0.66)], sand)
	add.call([Vector2(0.02, 0.60), Vector2(0.02, 1.08), Vector2(0.24, 1.24), Vector2(0.50, 1.46), Vector2(0.001, 1.38)], sand)
	var glass := Biomes._mat(Color(0.72, 0.92, 0.96, 0.24), 0.0, 0.05)
	glass.cull_mode = BaseMaterial3D.CULL_DISABLED
	glass.metallic_specular = 1.0
	glass.rim_enabled = true
	glass.rim = 0.8
	add.call([Vector2(0.44, 0.10), Vector2(0.55, 0.24), Vector2(0.56, 0.42), Vector2(0.44, 0.64), Vector2(0.20, 0.86), Vector2(0.06, 1.0), Vector2(0.20, 1.14), Vector2(0.44, 1.36), Vector2(0.56, 1.58), Vector2(0.55, 1.76), Vector2(0.44, 1.90)], glass)
	var wood := Surf.mat("wood", Color(0.34, 0.21, 0.13))
	add.call([Vector2(0.001, 0.0), Vector2(0.70, 0.0), Vector2(0.70, 0.09), Vector2(0.60, 0.14), Vector2(0.001, 0.14)], wood)
	add.call([Vector2(0.001, 1.86), Vector2(0.60, 1.86), Vector2(0.70, 1.91), Vector2(0.70, 2.0), Vector2(0.001, 2.0)], wood)
	var brass := Biomes._mat(BRASS, 0.0, 0.35)
	brass.metallic = 0.4
	add.call([Vector2(0.055, 0.94), Vector2(0.13, 0.96), Vector2(0.13, 1.04), Vector2(0.055, 1.06)], brass)
	add.call([Vector2(0.68, 0.02), Vector2(0.73, 0.03), Vector2(0.73, 0.06), Vector2(0.68, 0.07)], brass)
	add.call([Vector2(0.68, 1.93), Vector2(0.73, 1.94), Vector2(0.73, 1.97), Vector2(0.68, 1.98)], brass)
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in 5:
		var a := i * TAU / 5.0
		var o := Vector3(sin(a) * 0.63, 0, cos(a) * 0.63)
		var prof := [[0.10, 0.045], [0.30, 0.035], [0.50, 0.055], [1.0, 0.032], [1.5, 0.055], [1.7, 0.035], [1.9, 0.045]]
		for k in prof.size() - 1:
			for q in 8:
				var a0 := q * TAU / 8.0
				var a1 := (q + 1) * TAU / 8.0
				for c in [[prof[k], a0], [prof[k + 1], a0], [prof[k + 1], a1], [prof[k], a0], [prof[k + 1], a1], [prof[k], a1]]:
					var d := Vector3(sin(c[1]), 0, cos(c[1]))
					st.set_normal(d)
					st.add_vertex(o + d * float(c[0][1]) + Vector3(0, c[0][0], 0))
	st.commit(am)
	am.surface_set_material(am.get_surface_count() - 1, wood)
	_meshes["hourglass"] = am
	return am

static func hourglass(w: Node3D, x: float, z: float, s: float, rot := 0.0, tilt := 0.0, sink := 0.1) -> void:
	var mi := MeshInstance3D.new()
	mi.mesh = _hourglass_mesh()
	mi.scale = Vector3.ONE * s
	mi.rotation = Vector3(tilt, rot, 0)
	mi.position = Vector3(x, float(w.call("height_at", x, z)) - s * sink, z)
	mi.set_meta("solid", true)
	w.add_child(mi)
	w.call("add_solid", [Vector2(x, z) + Vector2(sin(rot), cos(rot)) * sin(tilt) * s * 0.5, s * (0.72 + absf(sin(tilt)) * 0.45)])
	if int(w.get("quality")) >= 1 and s > 3.0:
		Biomes._light(w, mi.position + Vector3(0, s * 0.8, 0), Color(1.0, 0.76, 0.36), 1.4, s * 3.0)

## Gunungan (kayon) wayang: lembar emas berlapis dengan pohon hayat dan gapura.
static func _gunungan_mesh(dark: bool) -> ArrayMesh:
	var key := "kayon%s" % dark
	if _meshes.has(key):
		return _meshes[key]
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var prof := [Vector2(0.24, 0.0), Vector2(0.30, 0.10), Vector2(0.27, 0.18), Vector2(0.40, 0.30), Vector2(0.43, 0.42), Vector2(0.37, 0.55), Vector2(0.26, 0.68), Vector2(0.15, 0.80), Vector2(0.06, 0.91), Vector2(0.0, 1.0)]
	var layer := func(k: float, y0: float, z: float, c: Color, edge: float) -> void:
		for s in [1.0, -1.0]:
			for i in prof.size() - 1:
				var p: Vector2 = prof[i]
				var q: Vector2 = prof[i + 1]
				var n := Vector3(0, 0, s)
				st.set_color(c)
				var a := Vector3(-p.x * k, y0 + p.y * k, z * s)
				var b := Vector3(p.x * k, y0 + p.y * k, z * s)
				var d := Vector3(-q.x * k, y0 + q.y * k, z * s)
				var e := Vector3(q.x * k, y0 + q.y * k, z * s)
				_quad(st, a, b, e, d, n)
				if edge > 0.0:
					for m in [1.0, -1.0]:
						_quad(st, Vector3(p.x * k * m, y0 + p.y * k, 0), Vector3(q.x * k * m, y0 + q.y * k, 0), Vector3(q.x * k * m, y0 + q.y * k, z * s), Vector3(p.x * k * m, y0 + p.y * k, z * s), Vector3(m, 0.2, 0).normalized())
	var ink := Color(0.07, 0.05, 0.05)
	layer.call(1.0, 0.0, 0.020, ink if dark else Color(0.86, 0.62, 0.22), 1.0)
	if not dark:
		layer.call(0.88, 0.05, 0.024, Color(0.42, 0.10, 0.08), 0.0)
		layer.call(0.76, 0.10, 0.027, Color(0.12, 0.30, 0.32), 0.0)
		st.set_color(Color(0.92, 0.72, 0.30))
		_bar(st, Vector3(0, 0.10, 0), Vector2(0, 1), 0.0, 0.66, 0.045, 0.066)
		for i in 7:
			for s in [1.0, -1.0]:
				var y := 0.26 + i * 0.075
				_bar(st, Vector3(0, y, 0), Vector2(s * 0.8, 0.6).normalized(), 0.0, 0.24 - i * 0.022, 0.026, 0.064)
				_bar(st, Vector3(s * (0.19 - i * 0.017), y + 0.14 - i * 0.008, 0), Vector2(-s * 0.3, 1.0).normalized(), 0.0, 0.06, 0.05, 0.064)
		for s in [1.0, -1.0]:
			_bar(st, Vector3(s * 0.12, 0.05, 0), Vector2(0, 1), 0.0, 0.16, 0.08, 0.068)
		_bar(st, Vector3(-0.18, 0.21, 0), Vector2(1, 0), 0.0, 0.36, 0.035, 0.070)
	var m := StandardMaterial3D.new()
	m.vertex_color_use_as_albedo = true
	m.vertex_color_is_srgb = true
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	m.roughness = 0.42
	m.metallic = 0.0 if dark else 0.25
	st.set_material(m)
	_meshes[key] = st.commit()
	return _meshes[key]

static func gunungan(w: Node3D, at: Vector3, h: float, rot := 0.0, dark := false) -> void:
	var mi := MeshInstance3D.new()
	mi.mesh = _gunungan_mesh(dark)
	mi.scale = Vector3(h, h, h * (1.6 if not dark else 0.3))
	mi.rotation.y = rot
	mi.position = at
	mi.set_meta("solid", true)
	w.add_child(mi)

## Panggung kelir: layar menyala dengan bayangan gunungan dan wayang, lampu blencong, dan gamelan.
static func stage(w: Node3D, t: RefCounted, x: float, z: float, rot: float, s := 1.0) -> void:
	var y: float = t.call("gy", x, z)
	var b := Basis(Vector3.UP, rot)
	var P := func(lx: float, ly: float, lz: float) -> Vector3: return Vector3(x, y, z) + b * (Vector3(lx, ly, lz) * s)
	t.set("skin", "wood")
	t.call("box", P.call(0, -0.6, -1.0), Vector3(17, 1.5, 7) * s, Nusa.TEAK, rot)
	t.set("skin", "woodv")
	for e in [-1.0, 1.0]:
		t.call("box", P.call(e * 7.4, 0.9, 0), Vector3(0.7, 8.4, 0.7) * s, Nusa.TEAK.darkened(0.1), rot)
		t.set("skin", "plain")
		t.call("cone", P.call(e * 7.4, 9.3, 0), 0.5 * s, 1.4 * s, GOLD)
		t.set("skin", "woodv")
	t.set("skin", "plain")
	t.call("box", P.call(0, 8.3, 0), Vector3(15.6, 0.8, 0.9) * s, Color(0.52, 0.11, 0.09), rot)
	t.call("box", P.call(0, 0.9, 0), Vector3(14.4, 0.8, 0.8) * s, Color(0.52, 0.11, 0.09), rot)
	t.call("box", P.call(0, 1.6, 0), Vector3(14.2, 6.8, 0.14) * s, Color(1.0, 0.90, 0.66), rot, 0.95)
	gunungan(w, P.call(0, 1.75, 0.16), 5.8 * s, rot, true)
	# wayang: badan lancip, kepala, dan lengan panjang
	for e in [-1.0, 1.0]:
		for k in 3:
			var lx: float = e * (2.9 + k * 1.55)
			var hh := 3.4 - k * 0.45
			var ink := Color(0.07, 0.05, 0.05)
			_prim(t, "cone", ink, Transform3D(b * Basis().scaled(Vector3(0.62, hh * 0.62, 0.05) * s), P.call(lx, 1.9 + hh * 0.31, 0.14)))
			_prim(t, "sph", ink, Transform3D(b * Basis().scaled(Vector3(0.34, 0.40, 0.04) * s), P.call(lx, 1.9 + hh * 0.72, 0.14)))
			beam(t, P.call(lx, 1.9 + hh * 0.52, 0.14), P.call(lx - e * 1.0, 1.9 + hh * 0.42, 0.14), 0.07 * s, ink)
			beam(t, P.call(lx - e * 1.0, 1.9 + hh * 0.42, 0.14), P.call(lx - e * 0.8, 1.9 + hh * 0.78, 0.14), 0.06 * s, ink)
			beam(t, P.call(lx, 1.9 + hh * 0.78, 0.14), P.call(lx + e * 0.5, 1.9 + hh * 1.05, 0.14), 0.09 * s, ink)
	# lampu blencong + kendang dan bonang di depan
	t.call("sph", P.call(0, 7.6, 1.2), Vector3(0.35, 0.45, 0.35) * s, Color(1.0, 0.72, 0.30), 2.6)
	for k in 6:
		t.call("cyl", P.call(-4.5 + k * 1.1, 0.9, 1.7), 0.42 * s, 0.4 * s, BRASS)
		t.call("sph", P.call(-4.5 + k * 1.1, 1.32, 1.7), Vector3(0.16, 0.14, 0.16) * s, GOLD)
	t.set("skin", "")
	w.call("add_solid", [Vector2(x, z) + Vector2(b.z.x, b.z.z) * -1.0 * s, 9.2 * s, Vector2(8.5, 3.5) * s, rot])
	if int(w.get("quality")) >= 1:
		Biomes._light(w, P.call(0, 5.0, 3.5), Color(1.0, 0.80, 0.50), 2.2, 14.0 * s)

## Gong besar pada gayor berukir.
static func gong(t: RefCounted, x: float, z: float, rot: float, s := 1.0) -> void:
	var y: float = float(t.call("gy", x, z)) - 0.2
	var b := Basis(Vector3.UP, rot)
	var P := func(lx: float, ly: float, lz: float) -> Vector3: return Vector3(x, y, z) + b * (Vector3(lx, ly, lz) * s)
	for e in [-1.0, 1.0]:
		t.set("skin", "woodv")
		t.call("box", P.call(e * 1.9, 0, 0), Vector3(0.34, 3.9, 0.34) * s, Color(0.44, 0.12, 0.09), rot)
		t.call("box", P.call(e * 1.9, 0, 0), Vector3(0.5, 0.35, 2.0) * s, Nusa.TEAK, rot)
		t.set("skin", "plain")
		beam(t, P.call(e * 1.9, 3.8, 0), P.call(e * 2.9, 4.5, 0), 0.30 * s, GOLD)
		t.call("sph", P.call(e * 3.0, 4.6, 0), Vector3(0.38, 0.30, 0.30) * s, GOLD)
	t.set("skin", "wood")
	t.call("box", P.call(0, 3.7, 0), Vector3(4.6, 0.42, 0.42) * s, Color(0.44, 0.12, 0.09), rot)
	t.set("skin", "plain")
	var flat := b * Basis(Vector3.RIGHT, PI * 0.5)
	_prim(t, "cyl", BRASS.darkened(0.12), Transform3D(flat * Basis().scaled(Vector3(1.35, 0.40, 1.35) * s), P.call(0, 2.05, 0)))
	_prim(t, "cyl", BRASS, Transform3D(flat * Basis().scaled(Vector3(1.0, 0.46, 1.0) * s), P.call(0, 2.05, 0)))
	_prim(t, "sph", GOLD, Transform3D(b * Basis().scaled(Vector3(0.36, 0.36, 0.24) * s), P.call(0, 2.05, 0.24)))
	for e in [-1.0, 1.0]:
		beam(t, P.call(e * 0.7, 3.8, 0), P.call(e * 0.75, 3.05, 0), 0.03 * s, Color(0.85, 0.80, 0.66), true)
	t.set("skin", "")
	t.get("w").call("add_solid", [Vector2(x, z), 2.2 * s, Vector2(2.2, 0.8) * s, rot])

## Rak lontar tinggi yang sebagian runtuh.
static func shelf(t: RefCounted, x: float, z: float, rot: float, ln: float, rows: int, rng: RandomNumberGenerator) -> void:
	var y: float = float(t.call("gy", x, z)) - 0.3
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(x, y, z)
	var n := maxi(1, int(ln / 2.6))
	var wood: Color = Color(0.36, 0.23, 0.14).lightened(rng.randf() * 0.08)
	t.set("skin", "wood")
	t.call("box", o, Vector3(ln + 0.4, 0.5, 1.5), wood.darkened(0.15), rot)
	for i in n + 1:
		var lx := (float(i) / n - 0.5) * ln
		var hh := rows * 1.25 + 0.6 - (rng.randf() * 1.6 if rng.randf() < 0.4 else 0.0)
		t.set("skin", "woodv")
		t.call("box", o + b * Vector3(lx, 0, 0), Vector3(0.26, hh, 1.3), wood, rot)
	for r in rows + 1:
		t.set("skin", "wood")
		for i in n:
			if r > 1 and rng.randf() < 0.22:
				continue
			var lx := ((i + 0.5) / n - 0.5) * ln
			t.call("box", o + b * Vector3(lx, 0.5 + r * 1.25, 0), Vector3(ln / n, 0.12, 1.2), wood.lightened(0.06), rot)
			if r == rows:
				continue
			var fill := rng.randf()
			t.set("skin", "plain")
			var u := -ln / n * 0.42
			while u < ln / n * (0.40 if fill > 0.25 else -0.1):
				var bw := rng.randf_range(0.18, 0.42)
				var bh := rng.randf_range(0.55, 0.98)
				var col: Color = [Color(0.80, 0.66, 0.42), Color(0.52, 0.16, 0.11), Color(0.20, 0.30, 0.36), Color(0.62, 0.46, 0.24), Color(0.34, 0.20, 0.12)][rng.randi() % 5]
				t.call("box", o + b * Vector3(lx + u + bw * 0.5, 0.62 + r * 1.25, 0.05), Vector3(bw * 0.92, bh, 0.9), col, rot)
				u += bw
			t.set("skin", "wood")
	t.set("skin", "")
	t.get("w").call("add_solid", [Vector2(x, z), ln * 0.55, Vector2(ln * 0.5 + 0.2, 0.75), rot])

## Jam matahari: lingkaran batu bertanda 12 dengan sirip penunjuk miring.
static func sundial(t: RefCounted, x: float, z: float, r: float, rot := 0.0, big := false) -> void:
	var y: float = t.call("gy", x, z)
	var o := Vector3(x, y, z)
	var b := Basis(Vector3.UP, rot)
	var stone := Color(0.78, 0.74, 0.66)
	if not big:
		t.set("skin", "ashlar")
		t.call("cyl", o + Vector3(0, -0.4, 0), r * 0.42, 1.3, stone.darkened(0.12))
		t.call("cyl", o + Vector3(0, 0.9, 0), r, 0.24, stone)
		t.set("skin", "")
		t.call("solid", x, z, r)
		o.y += 1.12
	for i in 12:
		var a := i * TAU / 12.0
		var d := b * Vector3(sin(a), 0, cos(a))
		var major := i % 3 == 0
		if big:
			var p := o + d * r
			p.y = t.call("gy", p.x, p.z)
			var hh := r * (0.30 if major else 0.17)
			t.set("skin", "ashlar")
			t.call("box", p - Vector3(0, 0.5, 0), Vector3(r * 0.13, hh + 0.5, r * 0.07), stone.darkened(0.05 * (i % 2)), rot + a)
			t.set("skin", "plain")
			t.call("box", p + Vector3(0, hh * 0.55, 0) - d * r * 0.040, Vector3(r * 0.06, hh * 0.28, 0.06), TEAL, rot + a, 1.4)
			t.set("skin", "")
		else:
			t.set("skin", "plain")
			t.call("box", o + d * r * 0.82, Vector3(r * 0.06, 0.05, r * (0.22 if major else 0.13)), BRASS, rot + a)
			t.set("skin", "")
	# sirip penunjuk: dua sisi segitiga dari balok miring
	var L := r * (0.95 if big else 0.85)
	var w0 := r * (0.075 if big else 0.06)
	t.set("skin", "ashlar" if big else "plain")
	var tip := o + b * Vector3(0, L * 0.75, -L * 0.62)
	var foot := o + b * Vector3(0, -0.2, L * 0.40)
	var back := o + b * Vector3(0, -0.2, -L * 0.40)
	var c := stone.lightened(0.05) if big else BRASS
	beam(t, foot, tip, w0 * (2.0 if big else 1.0), c)
	beam(t, back, tip, w0 * (2.4 if big else 1.0), c.darkened(0.08))
	for k in 4:
		var u := 0.18 + k * 0.17
		beam(t, foot.lerp(tip, u), back.lerp(tip, u), w0 * 1.1, c.darkened(0.04))
	t.set("skin", "plain")
	t.call("sph", tip, Vector3.ONE * w0 * (1.15 if big else 1.6), GOLD, 0.6)
	t.set("skin", "")
	if big:
		for k in 5:
			var p := foot.lerp(back, k / 4.0)
			t.call("solid", p.x, p.z, w0 * 2.0)

# ---------------------------------------------------------------------------
# Enam area
# ---------------------------------------------------------------------------

static func _zone(w: Node3D, i: int) -> Vector2:
	var z: Array = w.get("area")["zones"][i]
	return Vector2((float(z[1]) - 0.5) * float(w.get("W")), (float(z[2]) - 0.5) * float(w.get("H")))

static func _hub_houses(w: Node3D, t: RefCounted, h: Vector3, rng: RandomNumberGenerator, kinds: Array) -> void:
	for i in kinds.size():
		var a := 0.5 + i * TAU / kinds.size()
		var q := Vector2(h.x + cos(a) * 25.0, h.z + sin(a) * 25.0)
		if w.call("_free_spot", q.x, q.y, 5.0):
			Nusa.house(t, q.x, q.y, atan2(h.x - q.x, h.z - q.y), kinds[i], i % 2 == 0, rng)

## Roda gigi terbenam sebagian; tegak atau rebah.
static func _half_gears(w: Node3D, g: Dictionary, pts: Array, r0: float, r1: float, spin_k: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var i := 0
	for p in pts:
		var r := rng.randf_range(r0, r1)
		var y := Biomes.gy(w, p.x, p.y)
		var rot := rng.randf() * TAU
		var c: Color = [BRASS, COPPER, RUST, VERDI][i % 4]
		var b := Basis(Vector3.UP, rot) * Basis(Vector3.RIGHT, rng.randf_range(-0.22, 0.22))
		gear(g, Vector3(p.x, y + r * rng.randf_range(0.20, 0.70), p.y), b, r, r * 0.20, c, spin_k * (1.0 if i % 2 == 0 else -1.0) * (0.35 if r > 3.0 else 0.6), 18 if r > 3.0 else 12)
		w.call("add_solid", [p, r * 0.9, Vector2(r * 0.86, r * 0.16 + 0.3), rot])
		i += 1

static func landmarks(w: Node3D, id: String, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t: RefCounted = Biomes._town(w)
	var g := {}
	match id:
		"SUNDIAL": _sundial(w, t, g, rng, h)
		"GEARWOOD": _gearwood(w, t, g, rng, h)
		"KAMANDANU": _kamandanu(w, t, g, rng, h)
		"SANDS": _sands(w, t, g, rng, h)
		"LIBRARY": _library(w, t, g, rng, h)
		"CLOCKS": _clocks(w, t, g, rng, h)
	Biomes._done(w, t)
	flush(w, g)

static func _sundial(w: Node3D, t: RefCounted, g: Dictionary, rng: RandomNumberGenerator, h: Vector3) -> void:
	var z0 := _zone(w, 0)
	sundial(t, z0.x, z0.y, 19.0, 0.4, true)
	for p in Biomes.spots(w, 11, 3.2):
		sundial(t, p.x, p.y, rng.randf_range(1.3, 2.1), rng.randf() * TAU)
	# batu penunjuk: tiang-tiang bertanda di zona tengah
	var z1 := _zone(w, 1)
	for i in 14:
		var a := i * TAU / 14.0
		var p := z1 + Vector2(cos(a), sin(a) * 0.7) * 17.0
		if w.call("path_at", p.x, p.y) > 0.2:
			continue
		var y := Biomes.gy(w, p.x, p.y)
		t.set("skin", "ashlar")
		t.call("box", Vector3(p.x, y - 0.5, p.y), Vector3(1.3, 3.0 + (i * 5 % 4) * 0.9, 1.0), Nusa.ANDESITE.lightened(0.2 + 0.04 * (i % 3)), -a)
		t.set("skin", "plain")
		t.call("box", Vector3(p.x, y + 1.2, p.y) - Vector3(cos(a), 0, sin(a)) * 0.52, Vector3(0.10, 0.7, 0.5), TEAL, -a, 1.3)
		t.set("skin", "")
	var z2 := _zone(w, 2)
	stage(w, t, z2.x, z2.y - 13.0, 0.0, 1.15)
	for s in [-1.0, 1.0]:
		var q := z2 + Vector2(s * 15.0, -4.0)
		gunungan(w, Vector3(q.x, Biomes.gy(w, q.x, q.y) - 0.2, q.y), 5.5, -s * 0.5)
		w.call("add_solid", [q, 2.2, Vector2(2.1, 0.4), -s * 0.5])
	_half_gears(w, g, Biomes.spots(w, 12, 3.0), 1.0, 2.6, 0.0)
	Nusa.bentar(t, h.x, h.z + 30.0, 0.0, 0.95, Nusa.BRICK, 9.0)
	tower(t, g, h.x + 25.0, h.z - 9.0, 5.0, 15.0, -0.6)
	_hub_houses(w, t, h, rng, [1, 0, 1])
	for i in 8:
		var a := i * TAU / 8.0 + 0.3
		Nusa.umbul(t, h.x + cos(a) * 17.0, h.z + sin(a) * 17.0, Color(0.14, 0.42, 0.46) if i % 2 == 0 else Color(0.70, 0.16, 0.12))
	Biomes.lanterns(w, t, Biomes.roadside(w, 26.0, 4.8), Color(1.0, 0.80, 0.42), Color(0.36, 0.25, 0.16))

static func _gearwood(w: Node3D, t: RefCounted, g: Dictionary, rng: RandomNumberGenerator, h: Vector3) -> void:
	_half_gears(w, g, Biomes.spots(w, 44, 4.2), 2.4, 5.4, 1.0)
	_half_gears(w, g, Biomes.spots(w, 46, 2.4), 0.8, 1.8, 1.0)
	# mesin induk: rangka dan lima roda yang saling mengait
	var c := _zone(w, 1) + Vector2(0, -15.0)
	var y := Biomes.gy(w, c.x, c.y)
	var S := 5.6
	var rows := [[0.0, 7.4, S, BRASS, 0.25, 18], [-S * 0.93 - 3.2 * 0.93, 9.2, 3.2, COPPER, -0.44, 12], [S * 0.93 + 3.6 * 0.86, 5.6, 3.6, VERDI, -0.39, 12], [S * 0.30, 7.4 + S * 0.93 + 1.9, 2.4, COPPER, -0.58, 12], [-S * 1.55 - 2.1, 5.0, 2.2, BRASS, 0.64, 12]]
	for r in rows:
		gear(g, Vector3(c.x + r[0], y + r[1], c.y), Basis(), r[2], 0.9, r[3], r[4], r[5])
		t.set("skin", "plain")
		_prim(t, "cyl", RUST, Transform3D(Basis(Vector3.RIGHT, PI * 0.5) * Basis().scaled(Vector3(0.35, 3.0, 0.35)), Vector3(c.x + r[0], y + r[1], c.y)))
		t.set("skin", "")
	for s in [-1.0, 1.0]:
		t.set("skin", "woodv")
		for lx in [-13.5, -4.0, 4.5, 11.5]:
			t.call("box", Vector3(c.x + lx, y - 0.6, c.y + s * 1.5), Vector3(0.8, 13.0 if absf(lx) < 6.0 else 10.5, 0.8), Nusa.TEAK.darkened(0.12), 0.0)
		t.set("skin", "wood")
		t.call("box", Vector3(c.x - 1.0, y + 9.7, c.y + s * 1.5), Vector3(27.0, 0.7, 0.9), Nusa.TEAK, 0.0)
		t.call("box", Vector3(c.x - 1.0, y + 0.2, c.y + s * 1.5), Vector3(27.0, 0.7, 0.9), Nusa.TEAK, 0.0)
		t.set("skin", "")
	w.call("add_solid", [Vector2(c.x - 1.0, c.y), 14.0, Vector2(13.8, 2.2), 0.0])
	# pipa tembaga menjalar di antara pohon
	for p in Biomes.spots(w, 16, 3.0):
		var a := rng.randf() * TAU
		var L := rng.randf_range(3.0, 6.0)
		var d := Vector2(cos(a), sin(a)) * L * 0.5
		var y0 := Biomes.gy(w, p.x - d.x, p.y - d.y)
		var y1 := Biomes.gy(w, p.x + d.x, p.y + d.y)
		t.set("skin", "plain")
		var hh := rng.randf_range(1.0, 2.2)
		beam(t, Vector3(p.x - d.x, y0 - 0.4, p.y - d.y), Vector3(p.x - d.x, y0 + hh, p.y - d.y), 0.24, COPPER, true)
		beam(t, Vector3(p.x - d.x, y0 + hh, p.y - d.y), Vector3(p.x + d.x, y1 + hh, p.y + d.y), 0.24, COPPER, true)
		beam(t, Vector3(p.x + d.x, y1 + hh, p.y + d.y), Vector3(p.x + d.x, y1 - 0.4, p.y + d.y), 0.24, COPPER, true)
		for e in [-1.0, 1.0]:
			t.call("sph", Vector3(p.x + d.x * e, (y1 if e > 0 else y0) + hh, p.y + d.y * e), Vector3.ONE * 0.34, BRASS)
		t.set("skin", "")
	Biomes.crystals(w, Biomes.spots(w, 12, 1.6), TEAL, 0.6, 0.5, 1.4, 4)
	Nusa.bentar(t, h.x, h.z + 28.0, 0.0, 0.85, Nusa.BRICK.darkened(0.1), 9.0)
	_hub_houses(w, t, h, rng, [2, 1, 2])
	Biomes.lanterns(w, t, Biomes.roadside(w, 24.0, 4.8), Color(1.0, 0.66, 0.30), Color(0.30, 0.22, 0.16))
	for p in Biomes.spots(w, 5, 2.0):
		Biomes._plume(w, Vector3(p.x, Biomes.gy(w, p.x, p.y) + 0.2, p.y), 1.8, Color(0.90, 0.90, 0.88), 8)

static func _kamandanu(w: Node3D, t: RefCounted, g: Dictionary, rng: RandomNumberGenerator, h: Vector3) -> void:
	Biomes._wet_pads(w, 70, 0.8, 1.7, true)
	var pond: Dictionary = w.get("pond")
	var c: Vector2 = pond["c"]
	var wl: float = float(w.get("water_level")) + 0.42
	# jam air: angka dan jarum menyala di permukaan telaga
	var R: float = float(pond["rz"]) * 0.62
	t.set("skin", "plain")
	for i in 12:
		var a := i * TAU / 12.0
		var big := i % 3 == 0
		t.call("box", Vector3(c.x + sin(a) * R, wl, c.y + cos(a) * R), Vector3(1.1 if big else 0.6, 0.10, 3.2 if big else 2.0), TEAL, a, 1.5)
	t.call("cyl", Vector3(c.x, wl - 2.0, c.y), 1.6, 2.6, Nusa.ANDESITE.lightened(0.15))
	t.set("skin", "")
	var up := Basis(Vector3.RIGHT, -PI * 0.5)
	spin(g, "hand", TEAL, -0.10, 1.2, Transform3D(up * Basis().scaled(Vector3(10.0, R * 0.92, 0.10)), Vector3(c.x, wl + 0.12, c.y)))
	spin(g, "hand", Color(1.0, 0.82, 0.40), -0.02, 1.2, Transform3D(up * Basis().scaled(Vector3(14.0, R * 0.62, 0.10)), Vector3(c.x, wl + 0.22, c.y)))
	Nusa.ratna(t, Vector3(c.x, wl + 0.6, c.y), 1.1, GOLD)
	# undakan semadi: candi petirtaan dengan pancuran di utara
	var z2 := _zone(w, 2) + Vector2(0, -17.0)
	z2.y = maxf(z2.y, -float(w.get("H")) * 0.5 + 24.0)
	Nusa.candi(t, z2.x, z2.y, 14.0, 0.0, Nusa.ANDESITE.lightened(0.08), 5)
	for s in [-1.0, 1.0]:
		Nusa.candi(t, z2.x + s * 17.0, z2.y + 3.0, 7.5, 0.0, Nusa.ANDESITE.lightened(0.12), 4)
		for k in 3:
			var q := z2 + Vector2(s * 8.5, 14.0 + k * 5.0)
			var y := Biomes.gy(w, q.x, q.y)
			t.set("skin", "ashlar")
			t.call("box", Vector3(q.x, y - 0.3, q.y), Vector3(1.0, 2.6, 1.0), Nusa.ANDESITE.lightened(0.1), 0.0)
			t.set("skin", "plain")
			t.call("sph", Vector3(q.x, y + 2.7, q.y), Vector3(0.55, 0.6, 0.55), TEAL, 1.5)
			t.set("skin", "")
	Nusa.bentar(t, z2.x, z2.y + 32.0, 0.0, 0.7, Nusa.BRICK, 8.0)
	for p in Biomes.spots(w, 9, 3.0):
		Nusa.stupa(t, p.x, p.y, rng.randf_range(1.1, 1.8), Nusa.ANDESITE.lightened(0.14))
	Nusa.beringin(t, h.x - 24.0, h.z + 6.0, 3.6)
	Nusa.pendopo(t, h.x + 24.0, h.z + 8.0, -PI * 0.5, 13.0, 10.0)
	for p in Biomes.spots(w, 8, 2.0):
		sundial(t, p.x, p.y, 1.4, rng.randf() * TAU)
	Biomes.lanterns(w, t, Biomes.roadside(w, 24.0, 4.8), Color(0.55, 0.95, 1.0), Color(0.34, 0.28, 0.24))
	Biomes.crystals(w, Biomes.spots(w, 12, 1.6), Color(0.45, 0.90, 1.0), 0.5, 0.4, 1.2, 4)

static func _sands(w: Node3D, t: RefCounted, g: Dictionary, rng: RandomNumberGenerator, h: Vector3) -> void:
	var z2 := _zone(w, 2) + Vector2(0, -20.0)
	z2.y = maxf(z2.y, -float(w.get("H")) * 0.5 + 26.0)
	hourglass(w, z2.x, z2.y, 13.0, 0.4, 0.22, 0.12)
	for p in Biomes.spots(w, 12, 5.0):
		hourglass(w, p.x, p.y, rng.randf_range(2.6, 5.0), rng.randf() * TAU, rng.randf_range(-0.55, 0.55), rng.randf_range(0.08, 0.35))
	for p in Biomes.spots(w, 22, 4.5):
		Nusa.buried(t, p.x, p.y, rng.randf() * TAU, rng.randi() % 2, Color(0.90, 0.72, 0.44))
	for p in Biomes.spots(w, 6, 4.0):
		Nusa.candi(t, p.x, p.y, rng.randf_range(5.0, 7.5), rng.randf() * TAU, Color(0.80, 0.64, 0.44), 3)
	_half_gears(w, g, Biomes.spots(w, 20, 3.0), 1.2, 3.8, 0.0)
	# kaca pecah
	Biomes.crystals(w, Biomes.spots(w, 40, 1.6), Color(0.70, 0.92, 0.95), 0.10, 0.5, 2.0, 0)
	Biomes.crystals(w, Biomes.spots(w, 16, 1.6), Color(1.0, 0.76, 0.28), 0.5, 0.4, 1.2, 3)
	Nusa.bentar(t, h.x, h.z + 28.0, 0.0, 0.9, Color(0.76, 0.56, 0.36), 9.0)
	Nusa.pendopo(t, h.x + 24.0, h.z + 8.0, -PI * 0.5, 13.0, 10.0, Nusa.THATCH)
	Nusa.house(t, h.x - 24.0, h.z + 10.0, PI * 0.5, 2, true, rng)
	hourglass(w, h.x - 18.0, h.z - 12.0, 3.2, 0.3)
	Biomes.lanterns(w, t, Biomes.roadside(w, 28.0, 4.8), Color(1.0, 0.78, 0.36), Color(0.42, 0.30, 0.18))

static func _library(w: Node3D, t: RefCounted, g: Dictionary, rng: RandomNumberGenerator, h: Vector3) -> void:
	for p in Biomes.spots(w, 40, 5.0):
		shelf(t, p.x, p.y, PI * 0.5 * (rng.randi() % 4) + rng.randf_range(-0.12, 0.12), rng.randf_range(5.2, 9.0), rng.randi_range(3, 5), rng)
	# ruang baca raja: rak melingkar mengelilingi gunungan emas
	var c := _zone(w, 2)
	for i in 14:
		var a := i * TAU / 14.0
		var p := c + Vector2(sin(a), cos(a)) * 25.0
		if w.call("path_at", p.x, p.y) > 0.1 or absf(p.x) > float(w.get("W")) * 0.5 - 14.0 or absf(p.y) > float(w.get("H")) * 0.5 - 14.0:
			continue
		shelf(t, p.x, p.y, a + PI, 9.0, 6, rng)
	var gp := c + Vector2(0, -15.0)
	var y := Biomes.gy(w, gp.x, gp.y)
	t.set("skin", "ashlar")
	for i in 3:
		t.call("cyl", Vector3(gp.x, y - 0.4 + i * 0.5, gp.y), 5.4 - i * 1.1, 0.9, Nusa.ANDESITE.lightened(0.12 + 0.05 * i))
	t.set("skin", "")
	gunungan(w, Vector3(gp.x, y + 1.4, gp.y), 12.0)
	t.call("solid", gp.x, gp.y, 5.4)
	Biomes._light(w, Vector3(gp.x, y + 6.0, gp.y + 5.0), Color(1.0, 0.78, 0.40), 2.6, 22.0)
	# tiang patah dan meja tulis
	for p in Biomes.spots(w, 22, 2.4):
		var yy := Biomes.gy(w, p.x, p.y)
		var hh := rng.randf_range(1.6, 6.5)
		t.set("skin", "ashlar")
		t.call("box", Vector3(p.x, yy - 0.4, p.y), Vector3(1.9, 0.9, 1.9), Nusa.ANDESITE.lightened(0.18), 0.3)
		t.call("cyl", Vector3(p.x, yy + 0.4, p.y), 0.62, hh, Nusa.ANDESITE.lightened(0.24))
		if hh > 5.0:
			t.call("box", Vector3(p.x, yy + 0.4 + hh, p.y), Vector3(1.7, 0.6, 1.7), Nusa.ANDESITE.lightened(0.3), 0.3)
		t.set("skin", "")
	for p in Biomes.spots(w, 14, 1.8):
		var yy := Biomes.gy(w, p.x, p.y)
		var rot := rng.randf() * TAU
		t.set("skin", "wood")
		t.call("box", Vector3(p.x, yy, p.y), Vector3(2.2, 0.8, 1.1), Nusa.TEAK, rot)
		t.set("skin", "plain")
		t.call("box", Vector3(p.x, yy + 0.8, p.y), Vector3(1.3, 0.05, 0.5), Color(0.86, 0.74, 0.50), rot + 0.2)
		t.call("cyl", Vector3(p.x + cos(rot) * 0.8, yy + 0.8, p.y - sin(rot) * 0.8), 0.09, 0.35, Color(0.95, 0.90, 0.78))
		t.call("sph", Vector3(p.x + cos(rot) * 0.8, yy + 1.24, p.y - sin(rot) * 0.8), Vector3(0.07, 0.13, 0.07), Color(1.0, 0.70, 0.28), 2.6)
		t.set("skin", "")
	for p in Biomes.spots(w, 4, 5.0):
		tower(t, g, p.x, p.y, rng.randf_range(3.6, 4.6), rng.randf_range(9.0, 13.0), rng.randf() * 0.6)
	Nusa.bentar(t, h.x, h.z - 28.0, 0.0, 0.95, Nusa.BRICK, 9.0)
	Nusa.pendopo(t, h.x - 24.0, h.z + 8.0, PI * 0.5, 14.0, 11.0)
	Biomes.lanterns(w, t, Biomes.roadside(w, 21.0, 4.8), Color(1.0, 0.70, 0.36), Color(0.30, 0.21, 0.15))

static func _clocks(w: Node3D, t: RefCounted, g: Dictionary, rng: RandomNumberGenerator, h: Vector3) -> void:
	# menara utama di atas puncak bandul, terlihat dari seluruh peta
	var z2 := _zone(w, 2) + Vector2(2.0, -24.0)
	z2.y = maxf(z2.y, -float(w.get("H")) * 0.5 + 24.0)
	tower(t, g, z2.x, z2.y, 13.0, 44.0, 0.0, 5)
	for p in Biomes.spots(w, 13, 6.0):
		tower(t, g, p.x, p.y, rng.randf_range(4.2, 6.6), rng.randf_range(13.0, 25.0), rng.randf_range(-0.5, 0.5), rng.randi_range(2, 4), Nusa.BRICK.lerp(Color(0.34, 0.34, 0.46), rng.randf() * 0.7))
	for p in Biomes.spots(w, 9, 3.4):
		gong(t, p.x, p.y, rng.randf() * TAU, rng.randf_range(0.9, 1.5))
	_half_gears(w, g, Biomes.spots(w, 20, 3.4), 1.4, 4.0, 0.8)
	# halaman lonceng: lingkaran gong di zona pertama
	var z0 := _zone(w, 0)
	for i in 8:
		var a := i * TAU / 8.0 + 0.2
		var p := z0 + Vector2(sin(a), cos(a)) * 19.0
		if w.call("path_at", p.x, p.y) < 0.1:
			gong(t, p.x, p.y, a + PI, 1.2)
	# jembatan jarum: jarum jam raksasa rebah di zona kedua
	var z1 := _zone(w, 1)
	for i in 12:
		var a := i * TAU / 12.0
		var p := z1 + Vector2(sin(a), cos(a)) * 20.0
		if w.call("path_at", p.x, p.y) > 0.1:
			continue
		var y := Biomes.gy(w, p.x, p.y)
		t.set("skin", "plain")
		t.call("box", Vector3(p.x, y - 0.6, p.y), Vector3(1.4 if i % 3 == 0 else 0.8, 2.6 if i % 3 == 0 else 1.6, 0.8), TEAL, a, 0.9)
		t.set("skin", "")
	Biomes.crystals(w, Biomes.spots(w, 30, 1.8), TEAL, 0.8, 0.6, 2.4, 5)
	Biomes.crystals(w, Biomes.spots(w, 14, 1.8), Color(0.62, 0.45, 1.0), 0.6, 0.8, 2.8, 3)
	Nusa.bentar(t, h.x, h.z + 28.0, 0.0, 1.05, Nusa.BRICK.darkened(0.2), 9.0)
	_hub_houses(w, t, h, rng, [0, 1])
	Biomes.lanterns(w, t, Biomes.roadside(w, 26.0, 5.0), Color(0.45, 1.0, 0.92), Color(0.24, 0.20, 0.24))

# ---------------------------------------------------------------------------
# Labirin Roda Waktu
# ---------------------------------------------------------------------------

## Roda gigi berputar di dinding labirin, muka jam menyala, dan urat cahaya di kaki dinding.
static func dungeon(w: Node3D, boxes: Array, r: RandomNumberGenerator) -> void:
	var t: RefCounted = Biomes._town(w)
	var g := {}
	for bx in boxes:
		var rc: Rect2 = bx
		var along_x := rc.size.x > rc.size.y
		var along := Vector3(1, 0, 0) if along_x else Vector3(0, 0, 1)
		var half: float = maxf(rc.size.x, rc.size.y) * 0.5
		var mid := Vector3(rc.get_center().x, 0, rc.get_center().y)
		var thick: float = minf(rc.size.x, rc.size.y) * 0.5
		var n := int(half * 2.0 / 7.5)
		for i in n:
			var o := along * ((i + 0.5) * half * 2.0 / n - half)
			for s in [-1.0, 1.0]:
				var side: Vector3 = Vector3(along.z, 0, along.x) * s
				var b := Basis(Vector3.UP, atan2(side.x, side.z))
				var at: Vector3 = mid + o + side * (thick + 0.14)
				match r.randi() % 5:
					0:
						dial(t, g, at + Vector3(0, 3.1, 0) - side * 0.05, b, 1.25, Color(0.12, 0.13, 0.20), TEAL, 1.5)
					1, 2:
						var R := r.randf_range(1.0, 1.7)
						var sp := 0.5 if r.randf() < 0.5 else -0.5
						gear(g, at + Vector3(0, 2.4 + r.randf() * 1.4, 0), b, R, 0.28, BRASS, sp, 14)
						gear(g, at + Vector3(0, 2.0, 0) + b * Vector3(R + 0.55, 0.3, 0.05), b, 0.66, 0.24, COPPER, -sp * 1.8, 10)
					3:
						t.set("skin", "plain")
						t.call("box", at + Vector3(0, 0.12, 0), Vector3(3.2, 0.12, 0.12), TEAL, atan2(side.x, side.z), 1.8)
						t.set("skin", "")
	t.call("_flush")
	flush(w, g)
