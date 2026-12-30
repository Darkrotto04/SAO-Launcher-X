extends RefCounted
## Pohon, semak, dan batu dari res://nature (dibuat oleh tools/make_nature.py): batang bertekstur kulit
## kayu dan mahkota dari kartu gugus daun. Digambar lewat MultiMesh per petak supaya bagian yang tidak
## terlihat dilewati; pohon jauh memakai versi ringan. Daun bergoyang ditiup angin dan warna tiap pohon
## sedikit berbeda.
##
## Jenis: "oak", "cherry" (sakura), "pine" (cemara), "autumn" (daun jingga), "dark" (hutan tua),
## "birch" (batang putih), "palm", "cypress", "giant" (Pohon Dunia), "bush".

const Surf := preload("res://scripts/surf.gd")
const CELL := 32.0
const NEAR := 70.0

static var _meshes := {}
static var _mats := {}
static var _leaf_shader: Shader

const LEAF_SHADER := """
shader_type spatial;
render_mode cull_disabled, diffuse_lambert_wrap, specular_disabled;
uniform vec3 leaf_a : source_color;
uniform vec3 leaf_b : source_color;
uniform sampler2D tex : filter_linear_mipmap;
uniform float sway = 1.0;
varying float hue;
varying vec3 vn;
void vertex() {
	vec3 o = MODEL_MATRIX[3].xyz;
	vec3 w = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float s = sin(TIME * 1.2 + o.x * 0.37 + o.z * 0.23);
	float f = sin(TIME * 3.1 + w.x * 1.3 + w.y * 0.9 + w.z * 1.1);
	VERTEX.x += (s * 0.09 + f * 0.035) * COLOR.b * sway;
	VERTEX.z += (cos(TIME * 1.0 + o.x * 0.2) * 0.07 + f * 0.03) * COLOR.b * sway;
	hue = fract(sin(dot(floor(o.xz * 3.0), vec2(12.9898, 78.233))) * 43758.5453);
	vn = normalize((MODELVIEW_MATRIX * vec4(NORMAL, 0.0)).xyz);
}
void fragment() {
	vec4 t = texture(tex, UV);
	vec2 dx = dFdx(UV) * 512.0;
	vec2 dy = dFdy(UV) * 512.0;
	float lod = 0.5 * log2(max(max(dot(dx, dx), dot(dy, dy)), 1.0));
	if (t.a * (1.0 + lod * 0.28) < 0.45) discard;
	// kartu yang terlihat dari samping dibuang supaya tidak menjadi garis
	vec3 fn = normalize(cross(dFdx(VERTEX), dFdy(VERTEX)));
	if (abs(dot(fn, normalize(VERTEX))) < 0.2) discard;
	NORMAL = vn;
	vec3 c = mix(leaf_a, leaf_b, clamp(COLOR.r * 0.6 + hue * 0.45, 0.0, 1.0));
	float ao = COLOR.g;
	vec3 tc = mix(vec3(t.g), t.rgb, 0.35);
	ALBEDO = c * tc * tc * 2.9 * (0.5 + 0.5 * ao);
	AO = ao;
	AO_LIGHT_AFFECT = 0.35;
	ROUGHNESS = 0.85;
	BACKLIGHT = c * 0.32 * ao;
}
"""

const KINDS := {
	"oak": {"mesh": ["broad_a", "broad_b"], "bark": Color(0.33, 0.26, 0.2), "a": Color(0.16, 0.30, 0.07), "b": Color(0.38, 0.50, 0.14)},
	"cherry": {"mesh": ["broad_b"], "bark": Color(0.28, 0.2, 0.18), "a": Color(0.92, 0.60, 0.72), "b": Color(1.0, 0.84, 0.90)},
	"autumn": {"mesh": ["broad_a", "broad_b"], "bark": Color(0.31, 0.24, 0.18), "a": Color(0.60, 0.22, 0.05), "b": Color(0.85, 0.52, 0.12)},
	"dark": {"mesh": ["old_a", "broad_a"], "bark": Color(0.25, 0.2, 0.15), "a": Color(0.09, 0.20, 0.07), "b": Color(0.22, 0.34, 0.12)},
	"birch": {"mesh": ["tall_a"], "bark": Color(0.82, 0.8, 0.76), "a": Color(0.30, 0.42, 0.10), "b": Color(0.55, 0.62, 0.20)},
	"pine": {"mesh": ["pine_a", "pine_b"], "bark": Color(0.3, 0.22, 0.16), "a": Color(0.07, 0.17, 0.09), "b": Color(0.16, 0.30, 0.14), "tex": "pine"},
	"palm": {"mesh": ["palm"], "bark": Color(0.5, 0.42, 0.32), "a": Color(0.20, 0.34, 0.08), "b": Color(0.38, 0.50, 0.15), "tex": "pine"},
	"cypress": {"mesh": ["cypress"], "bark": Color(0.3, 0.22, 0.16), "a": Color(0.08, 0.18, 0.08), "b": Color(0.17, 0.30, 0.12), "tex": "pine"},
	"giant": {"mesh": ["giant"], "bark": Color(0.33, 0.25, 0.18), "a": Color(0.13, 0.30, 0.08), "b": Color(0.36, 0.52, 0.16)},
	# Floor 2-3
	"acacia": {"mesh": ["broad_b", "tall_a"], "bark": Color(0.40, 0.30, 0.22), "a": Color(0.42, 0.40, 0.12), "b": Color(0.68, 0.58, 0.22)},
	"willow": {"mesh": ["old_a"], "bark": Color(0.25, 0.22, 0.17), "a": Color(0.22, 0.30, 0.12), "b": Color(0.42, 0.48, 0.20)},
	"silver": {"mesh": ["broad_b", "tall_a"], "bark": Color(0.60, 0.62, 0.70), "a": Color(0.40, 0.52, 0.66), "b": Color(0.76, 0.86, 1.0)},
	"violet": {"mesh": ["old_a", "broad_a"], "bark": Color(0.22, 0.17, 0.24), "a": Color(0.28, 0.12, 0.42), "b": Color(0.62, 0.30, 0.74)},
	"snowpine": {"mesh": ["pine_a", "pine_b"], "bark": Color(0.3, 0.25, 0.22), "a": Color(0.36, 0.46, 0.48), "b": Color(0.92, 0.96, 1.0), "tex": "pine"},
	"dead": {"mesh": ["old_a", "broad_a"], "bark": Color(0.30, 0.27, 0.25), "a": Color(0.1, 0.1, 0.1), "b": Color(0.1, 0.1, 0.1), "bare": true},
	"bush": {"mesh": ["bush_a", "bush_b"], "bark": Color(0.3, 0.24, 0.18), "a": Color(0.14, 0.27, 0.07), "b": Color(0.33, 0.45, 0.13)},
}

static func raw(mesh_name: String) -> Mesh:
	if _meshes.is_empty():
		var ps: PackedScene = load("res://nature/nature.glb")
		if ps:
			var inst := ps.instantiate()
			for n in inst.find_children("*", "MeshInstance3D", true, false):
				_meshes[str(n.name)] = (n as MeshInstance3D).mesh
			inst.free()
	return _meshes.get(mesh_name)

static func _leaf_mat(kind: String) -> Material:
	if _mats.has(kind):
		return _mats[kind]
	var k: Dictionary = KINDS[kind]
	if _leaf_shader == null:
		_leaf_shader = Shader.new()
		_leaf_shader.code = LEAF_SHADER
	var m := ShaderMaterial.new()
	m.shader = _leaf_shader
	m.set_shader_parameter("leaf_a", k["a"])
	m.set_shader_parameter("leaf_b", k["b"])
	m.set_shader_parameter("tex", load("res://nature/%s.png" % k.get("tex", "leaf")))
	m.set_shader_parameter("sway", 0.35 if kind == "giant" else 1.0)
	_mats[kind] = m
	return m

static func _bark_mat(kind: String) -> Material:
	var key := kind + "#bark"
	if not _mats.has(key):
		var m := StandardMaterial3D.new()
		var c: Color = KINDS[kind]["bark"]
		m.albedo_color = Color(c.r * 1.5, c.g * 1.5, c.b * 1.5)
		m.albedo_texture = Surf.tex("bark_c")
		if Surf.detail:
			m.normal_enabled = true
			m.normal_texture = Surf.tex("bark_n")
		m.roughness = 0.95
		if kind == "giant":
			m.uv1_scale = Vector3(3, 3, 3)
		_mats[key] = m
	return _mats[key]

## Mesh siap pakai (bahan sudah terpasang).
static func mesh(kind: String, mesh_name: String) -> Mesh:
	var key := kind + "/" + mesh_name
	if _mats.has(key):
		return _mats[key]
	var src := raw(mesh_name)
	if src == null:
		return null
	var am: ArrayMesh = src.duplicate()
	if KINDS[kind].has("bare"):
		# pohon mati: hanya batang dan dahan
		for i in range(am.get_surface_count() - 1, -1, -1):
			var om := am.surface_get_material(i)
			if om != null and str(om.resource_name).begins_with("leaf") and am.get_surface_count() > 1:
				am.surface_remove(i)
	for i in am.get_surface_count():
		var old := am.surface_get_material(i)
		var is_leaf := old != null and str(old.resource_name).begins_with("leaf")
		am.surface_set_material(i, _leaf_mat(kind) if is_leaf else _bark_mat(kind))
	_mats[key] = am
	return am

## Banyak pohon sejenis. xforms: Array[Transform3D].
static func multi(parent: Node, kind: String, xforms: Array, shadows: bool) -> void:
	if xforms.is_empty():
		return
	var names: Array = KINDS.get(kind, KINDS["oak"])["mesh"]
	var cells := {}
	for i in xforms.size():
		var xf: Transform3D = xforms[i]
		var nm: String = names[absi(int(xf.origin.x * 7.0) + int(xf.origin.z * 13.0)) % names.size()]
		var key := "%s|%d|%d" % [nm, int(floor(xf.origin.x / CELL)), int(floor(xf.origin.z / CELL))]
		if not cells.has(key):
			cells[key] = []
		(cells[key] as Array).append(xf)
	for key in cells:
		var nm: String = str(key).get_slice("|", 0)
		var far := raw(nm + "_far") != null
		var near_node := _cell(parent, mesh(kind, nm), cells[key], shadows)
		if far:
			near_node.visibility_range_end = NEAR
			var fnode := _cell(parent, mesh(kind, nm + "_far"), cells[key], false)
			fnode.visibility_range_begin = NEAR
			fnode.set_meta("far", true)
		elif kind == "bush":
			near_node.visibility_range_end = 90.0

static func _cell(parent: Node, m: Mesh, xfs: Array, shadows: bool) -> MultiMeshInstance3D:
	var o := Vector3.ZERO
	for x in xfs:
		o += (x as Transform3D).origin
	o /= xfs.size()
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.mesh = m
	mm.instance_count = xfs.size()
	for i in xfs.size():
		var t: Transform3D = xfs[i]
		t.origin -= o
		mm.set_instance_transform(i, t)
	var mmi := MultiMeshInstance3D.new()
	mmi.multimesh = mm
	mmi.position = o
	mmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if shadows else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	parent.add_child(mmi)
	mmi.set_meta("kind", "tree")
	return mmi

## Batu besar bertekstur; satu MultiMesh per bentuk.
static func rocks(parent: Node, mesh_name: String, xforms: Array, c: Color, moss: float, shadows: bool) -> void:
	if xforms.is_empty() or raw(mesh_name) == null:
		return
	var am: ArrayMesh = raw(mesh_name).duplicate()
	am.surface_set_material(0, Surf.rock(c, moss))
	var n := _cell(parent, am, xforms, shadows)
	n.name = "Rocks_" + mesh_name

## Pohon yang selalu jauh (lereng di luar peta): langsung versi ringan.
static func far_only(parent: Node, kind: String, xforms: Array) -> void:
	var names: Array = KINDS[kind]["mesh"]
	var cells := {}
	for k in xforms.size():
		var o: Vector3 = (xforms[k] as Transform3D).origin
		var key := "%d|%d|%d" % [k % names.size(), int(floor(o.x / 140.0)), int(floor(o.z / 140.0))]
		if not cells.has(key):
			cells[key] = []
		(cells[key] as Array).append(xforms[k])
	for key in cells:
		var m := mesh(kind, str(names[int(str(key).get_slice("|", 0))]) + "_far")
		if m:
			_cell(parent, m, cells[key], false)
