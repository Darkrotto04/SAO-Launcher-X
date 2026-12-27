extends RefCounted
## Pohon prosedural bergaya anime/low-poly: batang meruncing dengan cabang dan mahkota daun
## dari beberapa gumpalan bersisi (faceted). Mesh dibuat sekali per jenis lalu dipakai ulang lewat
## MultiMesh (satu draw call per jenis). Daun bergoyang ditiup angin; warna tiap pohon sedikit
## berbeda (warna instance MultiMesh).
##
## Jenis: "oak" (pohon rindang), "cherry" (sakura), "pine" (cemara bertingkat),
## "autumn" (daun jingga), "dark" (hutan gelap), "birch" (batang putih).

static var _cache := {}

const LEAF_SHADER := """
shader_type spatial;
render_mode diffuse_lambert_wrap, specular_disabled;
uniform vec3 leaf_a : source_color;
uniform vec3 leaf_b : source_color;
varying vec3 wp;
varying float tint;
void vertex() {
	wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float h = clamp(VERTEX.y / 6.0, 0.0, 1.0);
	float s = sin(TIME * 1.3 + MODEL_MATRIX[3].x * 0.37 + MODEL_MATRIX[3].z * 0.23);
	VERTEX.x += s * 0.12 * h;
	VERTEX.z += cos(TIME * 1.1 + MODEL_MATRIX[3].x * 0.2) * 0.08 * h;
	tint = COLOR.r;
}
void fragment() {
	float n = fract(sin(dot(floor(wp * 1.7), vec3(12.9898, 78.233, 37.719))) * 43758.5453);
	vec3 c = mix(leaf_a, leaf_b, clamp(n * 0.7 + (wp.y - MODEL_MATRIX[3].y) * 0.06, 0.0, 1.0));
	ALBEDO = c * (0.85 + tint * 0.3);
	ROUGHNESS = 0.9;
	BACKLIGHT = c * 0.35;
	RIM = 0.25;
	RIM_TINT = 0.6;
}
"""

const KINDS := {
	"oak": {"bark": Color(0.38, 0.27, 0.18), "a": Color(0.24, 0.5, 0.16), "b": Color(0.48, 0.7, 0.24)},
	"cherry": {"bark": Color(0.33, 0.21, 0.17), "a": Color(0.93, 0.58, 0.72), "b": Color(1.0, 0.84, 0.9)},
	"autumn": {"bark": Color(0.36, 0.25, 0.17), "a": Color(0.82, 0.42, 0.12), "b": Color(0.98, 0.72, 0.25)},
	"dark": {"bark": Color(0.28, 0.2, 0.14), "a": Color(0.12, 0.32, 0.14), "b": Color(0.24, 0.46, 0.2)},
	"birch": {"bark": Color(0.9, 0.88, 0.84), "a": Color(0.42, 0.62, 0.2), "b": Color(0.72, 0.82, 0.3)},
	"pine": {"bark": Color(0.35, 0.24, 0.16), "a": Color(0.1, 0.3, 0.18), "b": Color(0.2, 0.46, 0.26)},
}

static func _cyl(top: float, bot: float, h: float, seg := 7) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = top
	c.bottom_radius = bot
	c.height = h
	c.radial_segments = seg
	c.rings = 1
	return c

static func _blob(r: float) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = r * 1.8
	s.radial_segments = 8
	s.rings = 5
	return s

## Mesh pohon (2 permukaan: kulit kayu, daun). Tinggi ±6-7 m pada skala 1.
static func mesh(kind: String) -> ArrayMesh:
	if _cache.has(kind):
		return _cache[kind]
	var k: Dictionary = KINDS.get(kind, KINDS["oak"])
	var rng := RandomNumberGenerator.new()
	rng.seed = hash(kind)
	var bark := SurfaceTool.new()
	bark.begin(Mesh.PRIMITIVE_TRIANGLES)
	var leaf := SurfaceTool.new()
	leaf.begin(Mesh.PRIMITIVE_TRIANGLES)
	if kind == "pine":
		bark.append_from(_cyl(0.12, 0.32, 3.0), 0, Transform3D(Basis(), Vector3(0, 1.5, 0)))
		for i in 4:
			var r := 2.4 - i * 0.5
			var c := _cyl(0.02, r, 2.4 - i * 0.2, 9)
			leaf.append_from(c, 0, Transform3D(Basis(Vector3.UP, i * 0.6), Vector3(rng.randf_range(-0.1, 0.1), 2.6 + i * 1.35, rng.randf_range(-0.1, 0.1))))
	else:
		var trunk_h := 3.4 if kind != "birch" else 4.2
		bark.append_from(_cyl(0.2, 0.38, trunk_h), 0, Transform3D(Basis(), Vector3(0, trunk_h * 0.5, 0)))
		# akar kecil
		for i in 4:
			var a := i * TAU / 4.0 + 0.4
			bark.append_from(_cyl(0.05, 0.16, 0.9, 5), 0, Transform3D(Basis(Vector3(-sin(a), 0, cos(a)), 1.1), Vector3(cos(a) * 0.3, 0.2, sin(a) * 0.3)))
		# cabang
		var tips := []
		for i in 4:
			var a := i * TAU / 4.0 + rng.randf_range(-0.3, 0.3)
			var tilt := rng.randf_range(0.6, 0.95)
			var length := rng.randf_range(1.4, 2.0)
			var axis := Vector3(-sin(a), 0, cos(a))
			var base := Vector3(0, trunk_h * rng.randf_range(0.65, 0.9), 0)
			var dir := Vector3.UP.rotated(axis, tilt)
			bark.append_from(_cyl(0.06, 0.13, length, 5), 0, Transform3D(Basis(axis, tilt), base + dir * length * 0.5))
			tips.append(base + dir * length)
		# mahkota daun: gumpalan di ujung cabang + tengah atas
		var top := Vector3(0, trunk_h + 1.3, 0)
		leaf.append_from(_blob(1.9), 0, Transform3D(Basis(), top))
		leaf.append_from(_blob(1.5), 0, Transform3D(Basis(), top + Vector3(0.2, 1.3, -0.1)))
		for t in tips:
			var p: Vector3 = t
			leaf.append_from(_blob(rng.randf_range(1.2, 1.6)), 0, Transform3D(Basis(Vector3.UP, rng.randf() * TAU), p + Vector3(0, 0.35, 0)))
		for i in 3:
			var a := rng.randf() * TAU
			leaf.append_from(_blob(rng.randf_range(0.9, 1.2)), 0, Transform3D(Basis(), top + Vector3(cos(a) * 1.6, rng.randf_range(-0.6, 0.6), sin(a) * 1.6)))
	var am := ArrayMesh.new()
	bark.commit(am)
	leaf.commit(am)
	var bm := StandardMaterial3D.new()
	bm.albedo_color = k["bark"]
	bm.roughness = 0.95
	am.surface_set_material(0, bm)
	var sh := Shader.new()
	sh.code = LEAF_SHADER
	var lm := ShaderMaterial.new()
	lm.shader = sh
	lm.set_shader_parameter("leaf_a", k["a"])
	lm.set_shader_parameter("leaf_b", k["b"])
	am.surface_set_material(1, lm)
	_cache[kind] = am
	return am

## Satu MultiMesh untuk banyak pohon sejenis. xforms: Array[Transform3D].
static func multi(parent: Node, kind: String, xforms: Array, shadows: bool) -> void:
	if xforms.is_empty():
		return
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.use_colors = true
	mm.mesh = mesh(kind)
	mm.instance_count = xforms.size()
	var rng := RandomNumberGenerator.new()
	rng.seed = xforms.size() * 31 + hash(kind)
	for i in xforms.size():
		mm.set_instance_transform(i, xforms[i])
		mm.set_instance_color(i, Color(rng.randf(), 1, 1, 1))
	var mmi := MultiMeshInstance3D.new()
	mmi.multimesh = mm
	mmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if shadows else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	parent.add_child(mmi)
