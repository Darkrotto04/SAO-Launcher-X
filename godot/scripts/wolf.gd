extends RefCounted
## Serigala berbulu (monster, tunggangan, pet). Jala dari tools/make_wolf.py; warna dan helai bulu dibuat shader:
## kulit dasar ditambah beberapa lapis bulu tipis yang hanya digambar dari dekat.

const PATH := "res://creatures/wolf.glb"
const SHELLS := 9
const FUR_NEAR := 17.0      # jarak lapis bulu (m)

## gelap (punggung), tengah, terang (perut, moncong), iris, kilau mata
const COATS := {
	"DIRE": [Color("2a2523"), Color("73675b"), Color("c9b9a2"), Color("b9781a"), 0.12],
	"ELITE": [Color("1b191c"), Color("4b444a"), Color("9d9189"), Color("ff7a1a"), 1.2],
	"SHADOW": [Color("0c0f16"), Color("2b3140"), Color("7d8798"), Color("59d8ff"), 1.6],
	"STORM": [Color("3a4356"), Color("8c99b0"), Color("eef2f8"), Color("59d8ff"), 1.0],
}

const HEAD := """
shader_type spatial;
render_mode cull_back;
uniform vec3 c_dark : source_color;
uniform vec3 c_mid : source_color;
uniform vec3 c_light : source_color;
uniform float layer = 0.0;       // 0 = kulit, 1 = ujung bulu
uniform float fur_len = 0.105;
varying vec3 rest;

float hash(vec3 p) {
	p = fract(p * vec3(0.1031, 0.1030, 0.0973));
	p += dot(p, p.yxz + 33.33);
	return fract((p.x + p.y) * p.z);
}
float noise(vec3 p) {
	vec3 i = floor(p);
	vec3 f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
		mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
vec3 coat(vec3 r, vec4 k) {
	float patches = noise(r * vec3(5.0, 5.0, 3.0)) - 0.5;
	float streak = noise(r * vec3(34.0, 30.0, 7.0)) - 0.5;
	vec3 c = mix(c_mid, c_light, clamp(k.g * 1.25 + patches * 0.35 + streak * 0.25, 0.0, 1.0));
	c = mix(c, c_dark, clamp(k.r * 1.1 + patches * 0.4 + streak * 0.55 * k.r, 0.0, 1.0));
	return c * (0.96 + streak * 0.28);
}
"""
const SKIN := HEAD + """
void vertex() { rest = vec3(UV, UV2.x); }
void fragment() {
	vec4 k = COLOR;
	float nose = smoothstep(0.35, 0.75, k.b);
	ALBEDO = mix(coat(rest, k) * 0.7, vec3(0.018, 0.015, 0.016), nose);
	ROUGHNESS = mix(0.95, 0.35, nose);
	SPECULAR = mix(0.15, 0.6, nose);
}
"""
const FUR := HEAD + """
void vertex() {
	rest = vec3(UV, UV2.x);
	float l = fur_len * COLOR.a * layer;
	// bulu rebah: makin ke ujung makin turun
	VERTEX += NORMAL * l * (1.0 - 0.25 * layer);
	VERTEX.y -= l * layer * 0.55;
}
void fragment() {
	// kepala berbulu pendek dan halus, badan berbulu panjang yang rebah ke belakang
	float fine = 1.0 + 0.55 * smoothstep(0.55, 0.15, COLOR.a);
	vec3 g = rest * vec3(74.0, 74.0, 34.0) * fine + vec3(0.0, 0.0, layer * 0.8);
	vec3 cell = floor(g);
	vec3 q = fract(g) - 0.5;
	float h = hash(cell);
	float r = length(q.xy + (vec2(hash(cell + 7.0), hash(cell + 13.0)) - 0.5) * 0.5);
	if (COLOR.a < 0.06 || h < layer * 0.92 || r > 0.62 * (1.0 - layer * 0.75)) discard;
	ALBEDO = coat(rest, COLOR) * (0.66 + 0.42 * layer) * (0.92 + 0.16 * h);
	ROUGHNESS = 0.9;
	SPECULAR = 0.12;
}
"""
const EYE := """
shader_type spatial;
uniform vec3 iris : source_color;
uniform float glow = 0.2;
void fragment() {
	vec3 c = mix(iris, vec3(0.012), COLOR.r);
	c = mix(c, vec3(0.02, 0.017, 0.016), COLOR.b);
	ALBEDO = c;
	ROUGHNESS = mix(0.08, 0.7, COLOR.b);
	SPECULAR = 0.8;
	EMISSION = iris * COLOR.g * glow;
}
"""

static var _sh := {}
static var _mats := {}

static func _shader(code: String) -> Shader:
	if not _sh.has(code.length()):
		var s := Shader.new()
		s.code = code
		_sh[code.length()] = s
	return _sh[code.length()]

static func _mat(code: String, coat: String, layer := 0.0) -> ShaderMaterial:
	var key := "%s|%d|%.3f" % [coat, code.length(), layer]
	if not _mats.has(key):
		var c: Array = COATS[coat]
		var m := ShaderMaterial.new()
		m.shader = _shader(code)
		if code == EYE:
			m.set_shader_parameter("iris", c[3])
			m.set_shader_parameter("glow", c[4])
		else:
			m.set_shader_parameter("c_dark", c[0])
			m.set_shader_parameter("c_mid", c[1])
			m.set_shader_parameter("c_light", c[2])
			m.set_shader_parameter("layer", layer)
		_mats[key] = m
	return _mats[key]

## Warnai model yang sudah dimuat dan pasang lapis bulu. near = jarak lapis bulu.
static func dress(inst: Node, coat: String, near := FUR_NEAR) -> void:
	for n in inst.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		mi.set_surface_override_material(0, _mat(SKIN, coat))
		if mi.mesh.get_surface_count() > 1:
			mi.set_surface_override_material(1, _mat(EYE, coat))
		for i in SHELLS:
			var sh := MeshInstance3D.new()
			sh.name = "Fur%d" % i
			sh.mesh = _fur_mesh(mi.mesh)
			sh.skin = mi.skin
			sh.transform = mi.transform
			sh.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
			sh.visibility_range_end = near * (1.0 if i % 2 == 0 else 0.6)
			sh.material_override = _mat(FUR, coat, float(i + 1) / SHELLS)
			mi.get_parent().add_child(sh)
			sh.skeleton = mi.skeleton

static var _fmesh: ArrayMesh = null
static func _fur_mesh(src: Mesh) -> Mesh:
	if _fmesh == null:
		_fmesh = ArrayMesh.new()
		_fmesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, src.surface_get_arrays(0))
	return _fmesh

## Serigala siap pakai setinggi h meter (ujung telinga). Kembali: {root, anim} atau kosong bila file tidak ada.
static func make(h: float, coat: String) -> Dictionary:
	if not ResourceLoader.exists(PATH):
		return {}
	var inst := (load(PATH) as PackedScene).instantiate() as Node3D
	var root := Node3D.new()
	root.add_child(inst)
	inst.scale = Vector3.ONE * (h / 2.67)
	dress(inst, coat)
	var an := inst.find_child("AnimationPlayer", true, false) as AnimationPlayer
	if an:
		for a in an.get_animation_list():
			an.get_animation(a).loop_mode = Animation.LOOP_NONE if str(a) == "Attack" else Animation.LOOP_LINEAR
		an.play("Idle")
		an.seek(randf() * 2.0)
	return {"root": root, "anim": an}
