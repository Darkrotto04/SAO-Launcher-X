extends RefCounted
## Colosseum: amfiteater batu oval seperti di Roma. Tiga tingkat lengkungan dengan tiang setengah dan satu tingkat
## loteng berjendela, dinding luar yang sebagian runtuh dengan penopang miring, tribun berundak, dan lantai pasir.
## Dipakai sebagai bangunan kota (town.colosseum) dan sebagai arena yang dimasuki pemain (gelanggang.gd, inner = true).

const Surf = preload("res://scripts/surf.gd")

var rx := 26.0
var rz := 21.0
var high := 16.0
var _v: Array = [PackedVector3Array(), PackedVector3Array(), PackedVector3Array()]      # batu, gelap, bata
var _n: Array = [PackedVector3Array(), PackedVector3Array(), PackedVector3Array()]

## Titik pada oval: a = sudut, off = jarak ke luar garis dinding.
func _p(a: float, off: float, y: float) -> Vector3:
	return Vector3(cos(a) * (rx + off), y, sin(a) * (rz + off))

func _q(a: Vector3, b: Vector3, c: Vector3, d: Vector3, face: Vector3, k := 0) -> void:
	var n := (b - a).cross(c - a)
	if n.length_squared() < 1e-8:
		n = (c - a).cross(d - a)
		if n.length_squared() < 1e-8:
			return
	n = n.normalized()
	var order := [a, b, c, a, c, d]
	if n.dot(face) < 0.0:
		n = -n
		order = [a, c, b, a, d, c]
	# Godot: sisi depan searah jarum jam
	for i in [0, 2, 1, 3, 5, 4]:
		_v[k].append(order[i])
		_n[k].append(n)

func _out(a: float) -> Vector3:
	return Vector3(cos(a) * rz, 0, sin(a) * rx).normalized()

## Pita mendatar yang menonjol (lis antar tingkat) pada satu ruas.
func _band(a0: float, a1: float, off: float, y: float, h: float, pro: float) -> void:
	var f := _out((a0 + a1) * 0.5)
	_q(_p(a0, off + pro, y), _p(a1, off + pro, y), _p(a1, off + pro, y + h), _p(a0, off + pro, y + h), f)
	_q(_p(a0, off, y + h), _p(a1, off, y + h), _p(a1, off + pro, y + h), _p(a0, off + pro, y + h), Vector3.UP)
	_q(_p(a0, off, y), _p(a1, off, y), _p(a1, off + pro, y), _p(a0, off + pro, y), Vector3.DOWN)

## Satu ruas berlengkung: tiang kiri kanan, lengkungan, sisi dalam, dan kegelapan di belakangnya.
func _arch(a0: float, a1: float, off: float, y0: float, y1: float, column := true, deep := 2.6) -> void:
	var f := _out((a0 + a1) * 0.5)
	var at := func(u: float, o: float, y: float) -> Vector3: return _p(lerpf(a0, a1, u), off - o, y)
	var h := y1 - y0
	var u0 := 0.20
	var u1 := 0.80
	var w := (_p(a0, off, 0) - _p(a1, off, 0)).length() * (u1 - u0) * 0.5
	var spring := y0 + minf(h * 0.56, h * 0.88 - w)
	_q(at.call(0.0, 0.0, y0), at.call(u0, 0.0, y0), at.call(u0, 0.0, y1), at.call(0.0, 0.0, y1), f)
	_q(at.call(u1, 0.0, y0), at.call(1.0, 0.0, y0), at.call(1.0, 0.0, y1), at.call(u1, 0.0, y1), f)
	var t := (_p(a1, off, 0) - _p(a0, off, 0)).normalized()
	_q(at.call(u0, 0.0, y0), at.call(u0, deep, y0), at.call(u0, deep, spring), at.call(u0, 0.0, spring), t)
	_q(at.call(u1, 0.0, y0), at.call(u1, deep, y0), at.call(u1, deep, spring), at.call(u1, 0.0, spring), -t)
	var seg := 6
	for i in seg:
		var g0 := PI - PI * i / seg
		var g1 := PI - PI * (i + 1) / seg
		var p0 := Vector2(0.5 + cos(g0) * (u1 - u0) * 0.5, spring + sin(g0) * w)
		var p1 := Vector2(0.5 + cos(g1) * (u1 - u0) * 0.5, spring + sin(g1) * w)
		_q(at.call(p0.x, 0.0, p0.y), at.call(p1.x, 0.0, p1.y), at.call(p1.x, 0.0, y1), at.call(p0.x, 0.0, y1), f)
		_q(at.call(p0.x, 0.0, p0.y), at.call(p1.x, 0.0, p1.y), at.call(p1.x, deep, p1.y), at.call(p0.x, deep, p0.y), Vector3(0, -1, 0) - t * cos((g0 + g1) * 0.5))
	_q(at.call(u0, deep, y0), at.call(u1, deep, y0), at.call(u1, deep, y1), at.call(u0, deep, y1), f, 1)
	_q(at.call(0.0, 0.0, y0), at.call(1.0, 0.0, y0), at.call(1.0, deep, y0), at.call(0.0, deep, y0), Vector3.UP)
	# pelipit di pangkal lengkungan
	for u in [[0.0, u0], [u1, 1.0]]:
		_q(at.call(u[0], -0.14, spring - 0.28), at.call(u[1], -0.14, spring - 0.28), at.call(u[1], -0.14, spring), at.call(u[0], -0.14, spring), f)
	if column:
		_column(a0, off, y0, y1)

## Tiang setengah di antara dua ruas.
func _column(a: float, off: float, y0: float, y1: float) -> void:
	var f := _out(a)
	var t := Vector3(-f.z, 0, f.x)
	var c := _p(a, off, 0.0)
	var r := 0.42
	for i in 4:
		var g0 := -PI * 0.5 + PI * i / 4.0
		var g1 := -PI * 0.5 + PI * (i + 1) / 4.0
		var p0 := c + t * sin(g0) * r + f * cos(g0) * r
		var p1 := c + t * sin(g1) * r + f * cos(g1) * r
		var n := t * sin((g0 + g1) * 0.5) + f * cos((g0 + g1) * 0.5)
		_q(p0 + Vector3(0, y0, 0), p1 + Vector3(0, y0, 0), p1 + Vector3(0, y1 - 0.35, 0), p0 + Vector3(0, y1 - 0.35, 0), n)
	for yy in [[y0, 0.35], [y1 - 0.45, 0.45]]:
		var e := 0.58
		var q := [c - t * e, c - t * e + f * e, c + t * e + f * e, c + t * e]
		for i in 3:
			var u := Vector3(0, yy[0], 0)
			var h := Vector3(0, yy[1], 0)
			_q(q[i] + u, q[i + 1] + u, q[i + 1] + u + h, q[i] + u + h, [-t, f, t][i])
		_q(q[0] + Vector3(0, yy[0] + yy[1], 0), q[1] + Vector3(0, yy[0] + yy[1], 0), q[2] + Vector3(0, yy[0] + yy[1], 0), q[3] + Vector3(0, yy[0] + yy[1], 0), Vector3.UP)

## Loteng: dinding rata dengan jendela kecil di tiap ruas kedua, tiang pipih, dan tiang bendera.
func _attic(a0: float, a1: float, off: float, y0: float, y1: float, win: bool) -> void:
	var f := _out((a0 + a1) * 0.5)
	_q(_p(a0, off, y0), _p(a1, off, y0), _p(a1, off, y1), _p(a0, off, y1), f)
	if win:
		var w0 := lerpf(a0, a1, 0.38)
		var w1 := lerpf(a0, a1, 0.62)
		var h := y1 - y0
		_q(_p(w0, off + 0.03, y0 + h * 0.36), _p(w1, off + 0.03, y0 + h * 0.36), _p(w1, off + 0.03, y0 + h * 0.66), _p(w0, off + 0.03, y0 + h * 0.66), f, 1)
	var b0 := a0 - (a1 - a0) * 0.06
	var b1 := a0 + (a1 - a0) * 0.06
	_q(_p(b0, off + 0.22, y0), _p(b1, off + 0.22, y0), _p(b1, off + 0.22, y1), _p(b0, off + 0.22, y1), f)

## Permukaan putar dari garis profil [[off, y], ...] untuk ruas a0..a1; muka menghadap ke dalam atau ke atas.
func _sweep(a0: float, a1: float, prof: Array, k := 0) -> void:
	var inw := -_out((a0 + a1) * 0.5)
	for i in prof.size() - 1:
		var p: Array = prof[i]
		var q: Array = prof[i + 1]
		var face := Vector3.UP if absf(float(q[1]) - float(p[1])) < 0.01 else inw
		_q(_p(a0, p[0], p[1]), _p(a1, p[0], p[1]), _p(a1, q[0], q[1]), _p(a0, q[0], q[1]), face, k)

## Dinding penopang miring di ujung bagian yang runtuh.
func _wedge(a: float, off0: float, off1: float, top: float, side: float, k := 2) -> void:
	var f := _out(a)
	var t := Vector3(-f.z, 0, f.x) * side
	var wd := 1.6
	var steps := 7
	for i in steps:
		var y0 := top * i / steps
		var y1 := top * (i + 1) / steps
		var reach := 1.0 - float(i) / steps
		var p0 := _p(a, off0, 0.0)
		var p1 := _p(a, off1, 0.0)
		var along := t * reach * top * 0.34
		for s in [p0, p1]:
			_q(s + Vector3(0, y0, 0), s + along + Vector3(0, y0, 0), s + along + Vector3(0, y1, 0), s + Vector3(0, y1, 0), (f if s == p1 else -f), k)
		_q(p0 + along + Vector3(0, y0, 0), p1 + along + Vector3(0, y0, 0), p1 + along + Vector3(0, y1, 0), p0 + along + Vector3(0, y1, 0), t, k)
		_q(p0 + Vector3(0, y1, 0), p1 + Vector3(0, y1, 0), p1 + along + Vector3(0, y1, 0), p0 + along + Vector3(0, y1, 0), Vector3.UP, k)

## broken = [sudut awal, sudut akhir] bagian dinding luar yang runtuh; gate = sudut pintu utama.
func make(c: Color, x_radius: float, z_radius: float, height: float, broken: Array, gate: float, inner := false) -> Node3D:
	rx = x_radius
	rz = z_radius
	high = height
	var root := Node3D.new()
	var n := 48 if not inner else 64
	var st := [0.0, high * 0.29, high * 0.56, high * 0.81, high]      # batas tingkat
	var tribune := minf(rx, rz) * (0.52 if not inner else 1.0)        # lebar tribun (kota); arena memakai ukuran tetap
	if inner:
		tribune = 20.0
	var rows := 15 if not inner else 20
	for i in n:
		var a0 := TAU * i / n
		var a1 := TAU * (i + 1) / n
		var am := (a0 + a1) * 0.5
		var gone := not broken.is_empty() and wrapf(am - float(broken[0]), 0.0, TAU) < wrapf(float(broken[1]) - float(broken[0]), 0.0, TAU)
		var door := absf(wrapf(am - gate, -PI, PI)) < TAU / n * 1.1
		if not inner:
			if not gone:
				for s in 3:
					if door and s == 0:
						_arch(a0, a1, 0.0, 0.0, st[1], true, 7.0)
					else:
						_arch(a0, a1, -0.18 * s, st[s], st[s + 1])
					_band(a0, a1, -0.18 * s, st[s + 1] - 0.55, 0.55, 0.55)
				_attic(a0, a1, -0.5, st[3], st[4], i % 2 == 0)
				_band(a0, a1, -0.5, st[4] - 0.5, 0.5, 0.5)
				_q(_p(a0, -0.5, st[4]), _p(a1, -0.5, st[4]), _p(a1, -2.4, st[4]), _p(a0, -2.4, st[4]), Vector3.UP)
				_q(_p(a0, -2.4, st[1]), _p(a1, -2.4, st[1]), _p(a1, -2.4, st[4]), _p(a0, -2.4, st[4]), -_out(am))
			else:
				# dinding dalam yang masih berdiri: dua tingkat lengkungan, puncaknya tidak rata
				var back := -3.6
				for s in 2:
					_arch(a0, a1, back, st[s], st[s + 1], false, 1.8)
					_band(a0, a1, back, st[s + 1] - 0.4, 0.4, 0.3)
				var jag := st[2] as float + 1.2 * absf(sin(i * 2.7))
				_q(_p(a0, back, st[2]), _p(a1, back, st[2]), _p(a1, back, jag), _p(a0, back, jag), _out(am), 2)
				_q(_p(a0, back, jag), _p(a1, back, jag), _p(a1, back - 1.4, jag), _p(a0, back - 1.4, jag), Vector3.UP, 2)
				# lantai teras di kaki dinding
				_q(_p(a0, back, 0.35), _p(a1, back, 0.35), _p(a1, 0.0, 0.35), _p(a0, 0.0, 0.35), Vector3.UP)
				_q(_p(a0, 0.0, 0.0), _p(a1, 0.0, 0.0), _p(a1, 0.0, 0.35), _p(a0, 0.0, 0.35), _out(am))
		# tribun: dari dinding luar turun berundak ke dinding arena
		var o1 := -2.4 if not inner else tribune
		var o0 := (-tribune) if not inner else 0.0
		var ytop: float = (st[3] if not gone else st[2]) if not inner else high * 0.80
		var ylow := 2.4 if not inner else 3.2
		var prof := [[o0, 0.0], [o0, ylow]]
		for r in rows:
			var f0 := float(r) / rows
			var f1 := float(r + 1) / rows
			var y := lerpf(ylow, ytop, f1)
			var lane := 0.0
			if r == rows / 3 or r == rows * 2 / 3:
				lane = 0.35
			prof.append([lerpf(o0, o1, f0) + 0.02, lerpf(ylow, ytop, f0) + lane])
			prof.append([lerpf(o0, o1, f0) + 0.02, y + lane])
			prof.append([lerpf(o0, o1, f1), y + lane])
		if inner and door:
			# lorong masuk pemain: lubang gelap di dinding arena
			_q(_p(a0, -0.03, 0.0), _p(a1, -0.03, 0.0), _p(a1, -0.03, ylow - 0.5), _p(a0, -0.03, ylow - 0.5), -_out(am), 1)
		_sweep(a0, a1, prof)
		if inner:
			# serambi tiang dan loteng di puncak tribun
			var oo := tribune
			_sweep(a0, a1, [[oo, ytop], [oo + 0.01, ytop]])
			_arch_in(a0, a1, oo + 0.4, ytop, high * 1.06)
			_sweep(a0, a1, [[oo + 0.4, high * 1.06], [oo + 0.4, high * 1.16], [oo + 2.0, high * 1.16]])
		elif not gone:
			_sweep(a0, a1, [[-2.4, ytop], [-2.4, st[4]]])
	if not inner and not broken.is_empty():
		_wedge(float(broken[0]), -2.6, 0.2, st[4], 1.0)
		_wedge(float(broken[1]), -2.6, 0.2, st[3], -1.0)
	var mats := [Surf.mat("sandstone", c), null, Surf.mat("brick", Color(c.r * 0.86, c.g * 0.66, c.b * 0.54))]
	var dark := StandardMaterial3D.new()
	dark.albedo_color = Color(0.055, 0.045, 0.040)
	dark.roughness = 1.0
	mats[1] = dark
	var mesh := ArrayMesh.new()
	for k in 3:
		if (_v[k] as PackedVector3Array).is_empty():
			continue
		var arr := []
		arr.resize(Mesh.ARRAY_MAX)
		arr[Mesh.ARRAY_VERTEX] = _v[k]
		arr[Mesh.ARRAY_NORMAL] = _n[k]
		mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
		mesh.surface_set_material(mesh.get_surface_count() - 1, mats[k])
	var mi := MeshInstance3D.new()
	mi.name = "Colosseum"
	mi.mesh = mesh
	root.add_child(mi)
	return root

## Lengkungan serambi atas dilihat dari dalam arena.
func _arch_in(a0: float, a1: float, off: float, y0: float, y1: float) -> void:
	var f := -_out((a0 + a1) * 0.5)
	var at := func(u: float, y: float) -> Vector3: return _p(lerpf(a0, a1, u), off, y)
	var w := (_p(a0, off, 0) - _p(a1, off, 0)).length() * 0.34
	var spring := y1 - w - 0.5
	_q(at.call(0.0, y0), at.call(0.16, y0), at.call(0.16, y1), at.call(0.0, y1), f)
	_q(at.call(0.84, y0), at.call(1.0, y0), at.call(1.0, y1), at.call(0.84, y1), f)
	for i in 6:
		var g0 := PI - PI * i / 6.0
		var g1 := PI - PI * (i + 1) / 6.0
		_q(at.call(0.5 + cos(g0) * 0.34, spring + sin(g0) * w), at.call(0.5 + cos(g1) * 0.34, spring + sin(g1) * w), at.call(0.5 + cos(g1) * 0.34, y1), at.call(0.5 + cos(g0) * 0.34, y1), f)
	_q(_p(a0, off + 1.6, y0), _p(a1, off + 1.6, y0), _p(a1, off + 1.6, y1), _p(a0, off + 1.6, y1), f, 1)

## Penonton: satu MultiMesh, tiap orang melompat kecil dengan irama sendiri saat bersorak (uniform cheer).
const CROWD := """
shader_type spatial;
render_mode cull_back;
uniform float cheer = 0.0;
varying vec3 col;
void vertex() {
	float k = INSTANCE_CUSTOM.x;
	float t = TIME * (3.0 + 2.5 * k) + k * 40.0;
	float j = max(sin(t), 0.0);
	VERTEX.y += j * (0.03 + 0.28 * cheer * step(k, 0.35 + cheer * 0.6));
	VERTEX.x += sin(TIME * 1.3 + k * 50.0) * 0.03;
	col = mix(COLOR.rgb, vec3(0.62, 0.42, 0.30) * (0.55 + 0.6 * INSTANCE_CUSTOM.y), UV.x);
}
void fragment() {
	ALBEDO = col;
	ROUGHNESS = 0.95;
	SPECULAR = 0.1;
}
"""

func crowd(count: int, gate: float) -> MultiMeshInstance3D:
	var tribune := 20.0
	var rows := 20
	var ylow := 3.2
	var ytop := high * 0.80
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	# badan duduk meruncing (UV.x 0) dan kepala (UV.x 1)
	var ring := [[0.0, 0.26, 0.0], [0.30, 0.30, 0.0], [0.62, 0.24, 0.0], [0.74, 0.09, 0.0], [0.76, 0.10, 1.0], [0.88, 0.14, 1.0], [1.00, 0.10, 1.0], [1.05, 0.0, 1.0]]
	for i in ring.size() - 1:
		for k in 5:
			var g0 := TAU * k / 5.0
			var g1 := TAU * (k + 1) / 5.0
			var q := []
			for z in [[ring[i], g0], [ring[i], g1], [ring[i + 1], g1], [ring[i + 1], g0]]:
				q.append(Vector3(cos(z[1]) * z[0][1], z[0][0], sin(z[1]) * z[0][1] * 0.8))
			for j in [0, 1, 2, 0, 2, 3]:
				st.set_uv(Vector2(ring[i + 1][2] if j >= 2 else ring[i][2], 0))
				st.set_normal(Vector3(q[j].x, 0.12, q[j].z).normalized())
				st.add_vertex(q[j])
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.use_colors = true
	mm.use_custom_data = true
	mm.mesh = st.commit()
	mm.instance_count = count
	var r := RandomNumberGenerator.new()
	r.seed = 5
	var dress := [Color(0.72, 0.62, 0.48), Color(0.45, 0.12, 0.10), Color(0.16, 0.22, 0.40), Color(0.70, 0.66, 0.60), Color(0.30, 0.34, 0.20), Color(0.55, 0.36, 0.14), Color(0.35, 0.20, 0.36)]
	for i in count:
		var row := r.randi() % rows
		if row == rows / 3 or row == rows * 2 / 3:
			row += 1
		var a := r.randf() * TAU
		if absf(wrapf(a - gate, -PI, PI)) < 0.10 and row < 6:
			a += 0.25
		var y := lerpf(ylow, ytop, float(row + 1) / rows)
		var p := _p(a, lerpf(0.0, tribune, (row + 0.55) / rows), y)
		var b := Basis(Vector3.UP, atan2(-p.x, -p.z)).scaled(Vector3.ONE * r.randf_range(0.9, 1.15))
		mm.set_instance_transform(i, Transform3D(b, p))
		mm.set_instance_color(i, (dress[r.randi() % dress.size()] as Color) * r.randf_range(0.7, 1.15))
		mm.set_instance_custom_data(i, Color(r.randf(), r.randf(), 0, 0))
	var mi := MultiMeshInstance3D.new()
	mi.name = "Crowd"
	mi.multimesh = mm
	var sh := Shader.new()
	sh.code = CROWD
	var m := ShaderMaterial.new()
	m.shader = sh
	mi.material_override = m
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	return mi
