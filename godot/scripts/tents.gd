extends RefCounted
## Tenda kain: tenda punggung (0), tenda bundar pengelana (1), dan tenda kulit kobold (2).
## Kainnya melendut di antara tiang dan tepi bawahnya mengikuti tinggi tanah, jadi tidak pernah mengambang di lereng.

const Monument = preload("res://scripts/monument.gd")
const Surf = preload("res://scripts/surf.gd")

const CLOTH := """
shader_type spatial;
render_mode cull_disabled, diffuse_burley;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 tint : source_color = vec3(0.72, 0.62, 0.46);
uniform vec3 trim : source_color = vec3(0.48, 0.20, 0.14);
uniform float panels = 6.0;
uniform float hide = 0.0;
varying vec3 wp;
void vertex() { wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	// UV.x sepanjang kain (0..1), UV.y 0 = puncak, 1 = tepi bawah
	float n = texture(noise_tex, wp.xz * 0.35 + wp.y * 0.21).r;
	float m = texture(noise_tex, vec2(UV.x * 7.0, UV.y * 3.0)).r;
	vec2 wv = vec2(UV.x * panels * 34.0, UV.y * 90.0);
	float weave = 0.5 + 0.25 * sin(wv.x * 6.283) + 0.25 * sin(wv.y * 6.283);
	float px = UV.x * panels;
	float id = floor(px);
	float seam = smoothstep(0.035, 0.0, abs(fract(px + 0.5) - 0.5) );
	float stitch = seam * step(0.5, fract(UV.y * 40.0));
	vec3 c = tint * (0.80 + 0.30 * n) * (0.94 + 0.10 * weave * (1.0 - hide));
	// tiap lembar sedikit beda warna; kulit binatang lebih belang
	float h = fract(sin(id * 41.3 + floor(UV.y * 3.0 * hide) * 17.7) * 4375.5);
	c *= mix(0.95 + 0.08 * h, 0.70 + 0.50 * h, hide);
	c = mix(c, c * vec3(0.45, 0.33, 0.22), hide * smoothstep(0.50, 0.72, m));
	c *= 1.0 - seam * 0.35;
	c = mix(c, vec3(0.85, 0.78, 0.62), stitch * 0.25 * (1.0 - hide));
	// pita warna di tepi, noda tanah dan lumut di bawah
	float band = smoothstep(0.012, 0.0, abs(UV.y - 0.62) - 0.022) * (1.0 - hide);
	c = mix(c, trim * (0.8 + 0.3 * n), band);
	c = mix(c, vec3(0.20, 0.16, 0.10), smoothstep(0.78, 1.0, UV.y + (m - 0.5) * 0.35) * 0.65);
	ALBEDO = c;
	ROUGHNESS = 0.95;
	SPECULAR = 0.12;
	BACKLIGHT = c * 0.35;
}
"""

const LINEN := [Color(0.80, 0.73, 0.58), Color(0.66, 0.58, 0.42), Color(0.58, 0.60, 0.46), Color(0.72, 0.52, 0.38)]
const TRIM := [Color(0.52, 0.16, 0.12), Color(0.16, 0.30, 0.42), Color(0.60, 0.42, 0.14), Color(0.20, 0.34, 0.22)]
static var _mats := {}

static func _cloth(tint: Color, trim: Color, panels: float, hide: float) -> ShaderMaterial:
	var k := "%s%s%s%s" % [tint, trim, panels, hide]
	if not _mats.has(k):
		_mats[k] = Monument.smat(CLOTH, {"tint": tint, "trim": trim, "panels": panels, "hide": hide})
	return _mats[k]

## Lembar kain dari kisi titik (baris v dari puncak ke tepi, kolom u), normal halus.
static func _sheet(st: SurfaceTool, rows: Array, u0 := 0.0, u1 := 1.0, v0 := 0.0, v1 := 1.0) -> void:
	var nv := rows.size()
	var nu: int = (rows[0] as PackedVector3Array).size()
	var base := int(st.get_meta("n", 0))
	for j in nv:
		var row: PackedVector3Array = rows[j]
		for i in nu:
			var du: Vector3 = row[mini(i + 1, nu - 1)] - row[maxi(i - 1, 0)]
			var dv: Vector3 = (rows[mini(j + 1, nv - 1)] as PackedVector3Array)[i] - (rows[maxi(j - 1, 0)] as PackedVector3Array)[i]
			var n := du.cross(dv)
			n = n.normalized() if n.length() > 0.00001 else Vector3.UP
			if n.y < -0.05:
				n = -n
			st.set_normal(n)
			st.set_uv(Vector2(lerpf(u0, u1, float(i) / (nu - 1)), lerpf(v0, v1, float(j) / (nv - 1))))
			st.add_vertex(row[i])
	for j in nv - 1:
		for i in nu - 1:
			var a := base + j * nu + i
			for x in [a, a + 1, a + nu, a + 1, a + nu + 1, a + nu]:
				st.add_index(x)
	st.set_meta("n", base + nv * nu)

static func _begin() -> SurfaceTool:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	return st

static func _rod(bag: Monument.Bag, a: Vector3, b: Vector3, r: float, m: Material, seg := 6) -> void:
	var d := b - a
	var cm := CylinderMesh.new()
	cm.top_radius = r * 0.85
	cm.bottom_radius = r
	cm.height = d.length()
	cm.radial_segments = seg
	cm.rings = 1
	var y := d.normalized()
	var x := y.cross(Vector3.RIGHT if absf(y.x) < 0.9 else Vector3.BACK).normalized()
	bag.add(cm, Transform3D(Basis(x, y, x.cross(y)), (a + b) * 0.5), m)

## Dirikan tenda di (x, z); pintunya menghadap `rot` (+Z lokal).
static func pitch(w: Node3D, x: float, z: float, rot: float, kind: int, s := 1.0, seed_v := 0) -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = hash("%d %d %d" % [int(x * 7.0), int(z * 7.0), seed_v])
	var c := Vector3(x, float(w.call("height_at", x, z)), z)
	var bs := Basis(Vector3.UP, rot)
	# titik lokal (x, tinggi, z) ke titik mesh; bagian dekat tanah ikut permukaan tanah sebenarnya
	var top := 3.0 * s
	var at := func(lx: float, ly: float, lz: float) -> Vector3:
		var o := bs * Vector3(lx * s, 0, lz * s)
		var g := float(w.call("height_at", c.x + o.x, c.z + o.z)) - c.y
		return Vector3(o.x, ly * s + g * clampf(1.0 - ly * s / top, 0.0, 1.0), o.z)
	var root := Node3D.new()
	root.name = "Tent"
	root.position = c
	root.set_meta("solid", true)
	w.add_child(root)
	var tint: Color = (LINEN[rng.randi() % LINEN.size()] as Color).darkened(rng.randf() * 0.12)
	var trim: Color = TRIM[rng.randi() % TRIM.size()]
	var wood := Surf.mat("woodv", Color(0.42, 0.29, 0.18))
	var rope := StandardMaterial3D.new()
	rope.albedo_color = Color(0.62, 0.52, 0.36)
	rope.roughness = 1.0
	var dark := StandardMaterial3D.new()
	dark.albedo_color = Color(0.16, 0.12, 0.09)
	dark.roughness = 1.0
	var bag := Monument.Bag.new()
	var st := _begin()
	var panels := 6.0
	var hide := 0.0
	match kind:
		0:
			_ridge(st, bag, at, rng, wood, rope, dark)
		1:
			panels = 12.0
			_bell(st, bag, at, wood, rope, dark)
		_:
			hide = 1.0
			panels = 9.0
			tint = [Color(0.46, 0.34, 0.23), Color(0.40, 0.29, 0.20), Color(0.52, 0.38, 0.24)][rng.randi() % 3]
			_hide(st, bag, at, rng, wood, dark)
	var mi := MeshInstance3D.new()
	mi.mesh = st.commit()
	mi.material_override = _cloth(tint, trim, panels, hide)
	root.add_child(mi)
	bag.flush(root)
	for ch in root.get_children():
		(ch as GeometryInstance3D).visibility_range_end = 190.0
	var half := [Vector2(1.45, 1.85), Vector2(2.1, 2.1), Vector2(1.6, 1.6)][kind] as Vector2 * s
	w.call("add_solid", [Vector2(x, z), half.length(), half, rot, c.y + [2.0, 2.8, 2.6][kind] * s])

## Tenda punggung: atap melendut di antara dua tiang, sisi melengkung ke pasak, pintu tersibak.
static func _ridge(st: SurfaceTool, bag: Monument.Bag, at: Callable, rng: RandomNumberGenerator, wood: Material, rope: Material, dark: Material) -> void:
	var hl := 2.0
	var hw := 1.55
	var h := 2.15
	for sx in [-1.0, 1.0]:
		var rows := []
		for j in 9:
			var v := j / 8.0
			var row := PackedVector3Array()
			for i in 13:
				var u := i / 12.0
				var zz := lerpf(-hl, hl + 0.18, u)
				var sag := 4.0 * u * (1.0 - u)
				var ry := h - 0.17 * sag
				# kain tergantung: turun cepat dekat puncak, melebar di bawah; ditarik pasak di tiap ujung lembar
				var wide := hw * (pow(v, 1.18) + 0.05 * sin(v * PI) * sag) + 0.10 * v * absf(cos(u * PI * 3.0))
				row.append(at.call(sx * wide, maxf(ry * (1.0 - pow(v, 0.94)), 0.0) - 0.05 * v, zz))
			rows.append(row)
		_sheet(st, rows)
	# dinding belakang
	var back := []
	for j in 6:
		var v := j / 5.0
		var row := PackedVector3Array()
		for i in 9:
			var t := i / 4.0 - 1.0
			row.append(at.call(t * hw * pow(v, 1.18), h * (1.0 - pow(v, 0.94)) - 0.03 * v, -hl - 0.10 * sin(v * PI) * (1.0 - t * t)))
		back.append(row)
	_sheet(st, back, 0.2, 0.8)
	# dua daun pintu tersibak ke samping
	for sx in [-1.0, 1.0]:
		var rows := []
		for j in 7:
			var v := j / 6.0
			var row := PackedVector3Array()
			var e := hw * pow(v, 1.18)
			for i in 6:
				var t := i / 5.0
				var open := lerpf(0.06, 0.55, smoothstep(0.0, 0.9, v))
				row.append(at.call(sx * lerpf(e, e * open + 0.03, t), h * (1.0 - pow(v, 0.94)) - 0.02, hl + 0.10 * sin(t * PI * 2.5) * v + 0.16 * t * v))
			rows.append(row)
		_sheet(st, rows, 0.0, 0.25)
	for zz in [-hl, hl]:
		_rod(bag, at.call(0, -0.2, zz), at.call(0, h + 0.28, zz), 0.055, wood)
		# tali dan pasak
		var out: float = signf(zz)
		var peg: Vector3 = at.call(0.0, 0.0, zz + out * 1.9)
		_rod(bag, at.call(0, h + 0.05, zz), peg, 0.014, rope, 4)
		_rod(bag, peg + Vector3(0, -0.15, 0), peg + Vector3(0, 0.22, 0), 0.035, wood)
	_rod(bag, at.call(0, h + 0.02, -hl - 0.1), at.call(0, h + 0.02, hl + 0.1), 0.045, wood)
	for sx in [-1.0, 1.0]:
		for zz in [-hl, -0.65, 0.65, hl]:
			var a: Vector3 = at.call(sx * hw * 1.05, 0.06, zz)
			_rod(bag, a + Vector3(0, -0.15, 0), a + Vector3(0, 0.16, 0), 0.03, wood)
	_floor(bag, at, hw * 0.92, hl * 0.95, dark)
	# gulungan alas tidur dan peti kecil di mulut tenda
	var b := Monument._box(Vector3(0.6, 0.4, 0.42))
	var p: Vector3 = at.call(hw + 0.55, 0.0, hl - 0.3)
	bag.add(b, Transform3D(Basis(Vector3.UP, rng.randf() * TAU), p + Vector3(0, 0.18, 0)), wood)

## Tenda bundar bertiang tengah: atap kerucut melendut antar rusuk, dinding tegak, dan tali ke segala arah.
static func _bell(st: SurfaceTool, bag: Monument.Bag, at: Callable, wood: Material, rope: Material, dark: Material) -> void:
	var r := 2.35
	var h := 3.35
	var wall := 0.95
	var n := 49
	var gap := 0.36       # setengah bukaan pintu (radian)
	var rows := []
	for j in 11:
		var row := PackedVector3Array()
		for i in n:
			var a := lerpf(-PI, PI, i / float(n - 1))
			var rib := absf(sin(a * 6.0))
			var y := 0.0
			var rr := 0.0
			if j <= 7:
				var v := j / 7.0
				# kerucut cekung: kain menggantung dari tiang ke rusuk
				rr = r * v
				y = lerpf(h, wall, pow(v, 0.80)) - 0.10 * rib * sin(v * PI)
				rr -= 0.05 * rib * v
			else:
				var v2 := (j - 7) / 3.0
				rr = r - 0.05 * rib - 0.10 * sin(v2 * PI)
				y = wall * (1.0 - v2) - 0.05 * v2
				# pintu: dinding di depan tersibak ke kedua sisi
				if absf(a) < gap:
					a = signf(a + 0.0001) * (gap + 0.03 * v2)
			row.append(at.call(sin(a) * rr, y, cos(a) * rr))
		rows.append(row)
	_sheet(st, rows)
	# tepi atap menjuntai
	var eave := []
	for j in 2:
		var row := PackedVector3Array()
		for i in 61:
			var a := i * TAU / 60.0
			var sc := 0.10 + 0.13 * absf(sin(a * 12.0))
			row.append(at.call(sin(a) * (r + 0.05 + 0.03 * j), wall + 0.02 - j * sc, cos(a) * (r + 0.05 + 0.03 * j)))
		eave.append(row)
	_sheet(st, eave, 0.0, 1.0, 0.60, 0.64)
	_rod(bag, at.call(0, -0.2, 0), at.call(0, h + 0.35, 0), 0.08, wood, 8)
	for i in 12:
		var a := (i + 0.5) * TAU / 12.0
		if absf(wrapf(a, -PI, PI)) < 0.3:
			continue
		var peg: Vector3 = at.call(sin(a) * (r + 1.0), 0.0, cos(a) * (r + 1.0))
		_rod(bag, at.call(sin(a) * r, wall, cos(a) * r), peg, 0.012, rope, 4)
		_rod(bag, peg + Vector3(0, -0.15, 0), peg + Vector3(0, 0.20, 0), 0.032, wood)
	for sx in [-1.0, 1.0]:
		_rod(bag, at.call(sin(gap * sx) * r, -0.1, cos(gap) * r), at.call(sin(gap * sx) * r, wall + 0.55, cos(gap) * r - 0.35), 0.045, wood)
	_floor(bag, at, r * 0.68, r * 0.68, dark)

## Tenda kulit: tiang bersilang di puncak, kulit bertambal menutupi tiang, mulut terbuka.
static func _hide(st: SurfaceTool, bag: Monument.Bag, at: Callable, rng: RandomNumberGenerator, wood: Material, dark: Material) -> void:
	var r := 1.8
	var h := 3.0
	var np := 9
	var lean := []
	for i in np:
		lean.append(rng.randf_range(-0.09, 0.09))
	var rows := []
	for j in 9:
		var v := lerpf(0.10, 1.0, j / 8.0)
		var row := PackedVector3Array()
		for i in 37:
			var a := lerpf(0.42, TAU - 0.42, i / 36.0)
			var f := a / TAU * np
			var dip := absf(sin(f * PI))
			var rr := r * v * (1.0 - 0.09 * dip * sin(v * PI)) + 0.04
			var low := 0.0 if j < 8 else 0.10 * absf(sin(i * 2.3)) + 0.03
			row.append(at.call(sin(a) * rr, h * (1.0 - v) + low - 0.04, cos(a) * rr))
		rows.append(row)
	_sheet(st, rows)
	for i in np:
		var a: float = (i + float(lean[i])) * TAU / np
		var foot: Vector3 = at.call(sin(a) * r * 1.03, -0.12, cos(a) * r * 1.03)
		var tip: Vector3 = at.call(-sin(a) * 0.24, h + rng.randf_range(0.25, 0.65), -cos(a) * 0.24)
		_rod(bag, foot, tip, 0.05, wood)
	# ikatan di persilangan dan tengkorak kecil di atas pintu
	var bone := StandardMaterial3D.new()
	bone.albedo_color = Color(0.84, 0.79, 0.66)
	var t := TorusMesh.new()
	t.inner_radius = 0.12
	t.outer_radius = 0.24
	t.rings = 12
	t.ring_segments = 6
	bag.add(t, Transform3D(Basis(), at.call(0, h - 0.12, 0)), dark)
	var sk := SphereMesh.new()
	sk.radius = 0.16
	sk.height = 0.30
	sk.radial_segments = 10
	sk.rings = 5
	var sp: Vector3 = at.call(0, 1.75, 0.95)
	bag.add(sk, Transform3D(Basis(), sp), bone)
	for sx in [-1.0, 1.0]:
		_rod(bag, sp + Vector3(0, 0.05, 0), sp + Vector3(0, 0.30, 0) + Basis(Vector3.UP, 0.0) * Vector3(sx * 0.34, 0, 0), 0.035, bone, 5)
	_floor(bag, at, r * 0.70, r * 0.70, dark)

## Alas gelap di dalam tenda, mengikuti tanah.
static func _floor(bag: Monument.Bag, at: Callable, hx: float, hz: float, m: Material) -> void:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for j in 5:
		for i in 5:
			var p: Vector3 = at.call((i * 0.5 - 1.0) * hx, 0.0, (j * 0.5 - 1.0) * hz)
			st.set_normal(Vector3.UP)
			st.set_uv(Vector2(i, j))
			st.add_vertex(p + Vector3(0, 0.05, 0))
	for j in 4:
		for i in 4:
			var a := j * 5 + i
			for x in [a, a + 1, a + 5, a + 1, a + 6, a + 5]:
				st.add_index(x)
	bag.add(st.commit(), Transform3D.IDENTITY, m)

## Api unggun: lingkaran batu dan kayu bersandar, tiap batu duduk di tinggi tanahnya sendiri.
static func hearth(w: Node3D, x: float, z: float) -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = hash("%d %d" % [int(x * 9.0), int(z * 9.0)])
	var y := float(w.call("height_at", x, z))
	var root := Node3D.new()
	root.name = "Hearth"
	root.position = Vector3(x, y, z)
	root.set_meta("solid", true)
	w.add_child(root)
	var stone := Surf.mat("rock", Color(0.46, 0.45, 0.43))
	var wood := Surf.mat("woodv", Color(0.30, 0.20, 0.13))
	var ash := StandardMaterial3D.new()
	ash.albedo_color = Color(0.10, 0.09, 0.085)
	ash.roughness = 1.0
	var bag := Monument.Bag.new()
	var sp := SphereMesh.new()
	sp.radius = 0.5
	sp.height = 1.0
	sp.radial_segments = 8
	sp.rings = 4
	for i in 11:
		var a := i * TAU / 11.0 + rng.randf_range(-0.08, 0.08)
		var o := Vector3(cos(a), 0, sin(a)) * rng.randf_range(0.86, 0.98)
		o.y = float(w.call("height_at", x + o.x, z + o.z)) - y + 0.06
		var sz := Vector3(rng.randf_range(0.36, 0.52), rng.randf_range(0.28, 0.40), rng.randf_range(0.34, 0.48))
		bag.add(sp, Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(sz), o), stone)
	bag.add(Monument.lathe(Monument.P([0.80, -0.25, 0.80, 0.05, 0.0, 0.10]), 14), Transform3D.IDENTITY, ash)
	for i in 6:
		var a := i * TAU / 6.0 + rng.randf_range(-0.2, 0.2)
		var foot := Vector3(cos(a), 0, sin(a)) * 0.60
		foot.y = float(w.call("height_at", x + foot.x, z + foot.z)) - y - 0.05
		_rod(bag, foot, Vector3(-cos(a) * 0.10, rng.randf_range(0.70, 0.95), -sin(a) * 0.10), 0.085, wood, 7)
	bag.flush(root)
