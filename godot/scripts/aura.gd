extends RefCounted
## Kilau senjata yang di-enhance: mulai +8, halus, di pegangan dan di ujung senjata. Warnanya mengikuti tingkat.

const FROM := 8
const COL := {8: Color(0.35, 0.78, 1.0), 9: Color(0.78, 0.42, 1.0), 10: Color(1.0, 0.58, 0.16)}

static var _mats := {}
static var _quad: QuadMesh

const SHADER := "shader_type spatial;
render_mode unshaded, blend_add, cull_disabled, depth_draw_never, shadows_disabled, fog_disabled;
uniform vec4 col : source_color = vec4(1.0);
varying float seed;
void vertex() {
	// selalu menghadap kamera; ukuran dalam meter, tidak ikut skala tangan
	vec3 c = (MODEL_MATRIX * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
	seed = INSTANCE_CUSTOM.y;
	float s = INSTANCE_CUSTOM.x * (0.90 + 0.10 * sin(TIME * 2.3 + seed * 5.0));
	vec3 v = (VIEW_MATRIX * vec4(c, 1.0)).xyz;
	v += normalize(-v) * 0.07;
	POSITION = PROJECTION_MATRIX * vec4(v + vec3(VERTEX.xy * s, 0.0), 1.0);
}
void fragment() {
	vec2 p = UV * 2.0 - 1.0;
	float r = length(p);
	float halo = pow(max(1.0 - r, 0.0), 2.4) * 0.42;
	// bintang empat sudut tipis yang berkedip pelan
	float tw = 0.5 + 0.5 * sin(TIME * 1.7 + seed * 9.0);
	float star = (exp(-abs(p.x) * 34.0) * max(1.0 - abs(p.y) * 1.3, 0.0) + exp(-abs(p.y) * 34.0) * max(1.0 - abs(p.x) * 1.3, 0.0)) * 0.55 * tw;
	float core = exp(-r * r * 60.0) * 0.38;
	float fade = smoothstep(1.0, 0.7, r);
	ALBEDO = mix(col.rgb, vec3(1.0), clamp(core + star * 0.4, 0.0, 0.42));
	ALPHA = clamp((halo + star + core) * fade, 0.0, 0.85);
}"

static func _mat(lv: int) -> ShaderMaterial:
	if not _mats.has(lv):
		var sh := Shader.new()
		sh.code = SHADER
		var m := ShaderMaterial.new()
		m.shader = sh
		m.set_shader_parameter("col", COL[lv])
		_mats[lv] = m
	return _mats[lv]

## Pasang, ganti, atau lepas kilau pada simpul senjata [mi]. Titiknya dari bentuk mesh: pegangan di titik nol, ujung di sumbu terpanjang.
static func put(mi: MeshInstance3D, lv: int) -> void:
	var old := mi.get_node_or_null("EnhGlow")
	var key := "%d|%s" % [lv, mi.mesh.get_rid().get_id() if mi.mesh else 0]
	if old and str(old.get_meta("k", "")) == key:
		return
	if old:
		mi.remove_child(old)
		old.queue_free()
	if lv < FROM or mi.mesh == null:
		return
	lv = mini(lv, 10)
	var bb := mi.mesh.get_aabb()
	var nm := str(mi.name)
	var ax := bb.size.max_axis_index()
	var lo := bb.get_center()
	var hi := bb.get_center()
	lo[ax] = bb.position[ax]
	hi[ax] = bb.end[ax]
	var tip := hi if absf(hi[ax]) >= absf(lo[ax]) else lo
	var grip := Vector3.ZERO
	grip[ax] = tip[ax] * 0.13
	var k := 1.0 + 0.12 * (lv - FROM)
	var pts := []
	if nm.contains("Shield") or nm.contains("Orb") or nm.contains("orb") or nm.contains("Tome"):
		pts = [[bb.get_center(), 0.20 * k]]
	elif nm.contains("Crossbow"):
		pts = [[Vector3.ZERO, 0.13 * k], [hi, 0.13 * k]]
	elif nm.contains("Staff") or nm.contains("Wand"):
		tip[ax] *= 0.93
		pts = [[tip, 0.24 * k], [grip, 0.10 * k]]
	else:
		tip[ax] *= 0.97
		pts = [[grip, 0.15 * k], [tip, 0.17 * k]]
	if _quad == null:
		_quad = QuadMesh.new()
		_quad.size = Vector2(1, 1)
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.use_custom_data = true
	mm.mesh = _quad
	mm.instance_count = pts.size()
	for i in pts.size():
		mm.set_instance_transform(i, Transform3D(Basis.IDENTITY, pts[i][0]))
		mm.set_instance_custom_data(i, Color(pts[i][1] * 2.0, i * 0.37, 0, 0))
	var n := MultiMeshInstance3D.new()
	n.name = "EnhGlow"
	n.multimesh = mm
	n.material_override = _mat(lv)
	n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	n.extra_cull_margin = 0.5
	n.set_meta("k", key)
	mi.add_child(n)
