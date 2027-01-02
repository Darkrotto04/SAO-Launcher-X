extends "res://scripts/interior.gd"
## Arena Colosseum yang dimasuki pemain: lantai pasir oval di dasar tribun penuh penonton, di bawah langit terbuka.

const Colosseum = preload("res://scripts/colosseum.gd")
const WorldGd = preload("res://scripts/world.gd")
const Flags = preload("res://scripts/flags.gd")
const RX := 25.0
const RZ := 19.5
const GATE := PI * 0.5
var _crowd: MultiMeshInstance3D
var _cheer := 0.0

func build(_k: String, city_id: String, _seed_v: int, q: int, _room := 0) -> void:
	kind = "arena"
	city = city_id
	quality = q
	Surf.detail = q >= 1
	W = RX * 2.0 + 2.0
	H = RZ * 2.0 + 2.0
	area = {"name": "Colosseum", "biome": "interior"}
	hub = Vector3(0, 0, RZ - 8.0)
	spawn = hub
	_environment()
	var c = Colosseum.new()
	var n: Node3D = c.make(Color(0.80, 0.71, 0.57), RX, RZ, 19.0, [], GATE, true)
	add_child(n)
	_crowd = c.crowd([500, 1000, 1500][clampi(q, 0, 2)], GATE)
	n.add_child(_crowd)
	_floor()
	for i in 12:
		var a := (i + 0.5) * TAU / 12.0
		if absf(wrapf(a - GATE, -PI, PI)) < 0.2:
			continue
		# kain panjang di dinding arena dan obor di atasnya
		var p := Vector3(cos(a) * (RX - 0.16), 0.5, sin(a) * (RZ - 0.16))
		var cl := [Color(0.50, 0.08, 0.07), Color(0.10, 0.16, 0.36)][i % 2] as Color
		var nrm := atan2(-cos(a) * RZ, -sin(a) * RX)
		box(p, Vector3(1.5, 2.2, 0.05), cl, 0.0, nrm)
		box(p + Vector3(0, 0.1, 0), Vector3(1.62, 0.14, 0.09), Color(0.78, 0.58, 0.22), 0.0, nrm)
	var ex := Vector3(0, 0, RZ - 1.6)
	interacts.append({"pos": ex, "label": "Tinggalkan Arena", "action": "exit"})
	_minimap()

func _environment() -> void:
	env = Environment.new()
	var sm := ShaderMaterial.new()
	var sh := Shader.new()
	sh.code = WorldGd.SKY_SHADER
	sm.shader = sh
	sm.set_shader_parameter("top", Color(0.13, 0.30, 0.62))
	sm.set_shader_parameter("hor", Color(0.72, 0.78, 0.84))
	sm.set_shader_parameter("low", Color(0.35, 0.32, 0.28))
	var sky := Sky.new()
	sky.sky_material = sm
	env.background_mode = Environment.BG_SKY
	env.sky = sky
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.reflected_light_source = Environment.REFLECTION_SOURCE_DISABLED
	env.ambient_light_color = Color(0.72, 0.76, 0.86)
	env.ambient_light_energy = 0.62
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.tonemap_exposure = 0.66
	env.tonemap_white = 2.2
	env.glow_enabled = quality >= 1
	env.glow_intensity = 0.5
	env.glow_hdr_threshold = 1.1
	var sun := DirectionalLight3D.new()
	sun.light_color = Color(1.0, 0.90, 0.74)
	sun.light_energy = 1.45
	sun.rotation_degrees = Vector3(-46, -38, 0)
	sun.shadow_enabled = quality >= 1
	sun.directional_shadow_max_distance = 60.0
	sun.shadow_blur = 1.5
	add_child(sun)
	var fill := DirectionalLight3D.new()
	fill.light_color = Color(0.70, 0.78, 0.95)
	fill.light_energy = 0.30
	fill.rotation_degrees = Vector3(-62, 140, 0)
	add_child(fill)

const SAND := """
shader_type spatial;
uniform sampler2D tex : repeat_enable, filter_linear_mipmap;
uniform vec2 r = vec2(25.0, 19.5);
varying vec3 wp;
float hash(vec2 p) { return fract(sin(dot(p, vec2(41.3, 289.1))) * 4375.5); }
float vn(vec2 p) { vec2 i = floor(p); vec2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }
void vertex() { wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	vec2 p = wp.xz;
	float n = vn(p * 0.35) * 0.6 + vn(p * 1.7) * 0.4;
	vec3 c = mix(vec3(0.64, 0.52, 0.36), vec3(0.80, 0.69, 0.51), n);
	c *= 0.88 + 0.24 * vn(p * 9.0);
	// bekas roda dan jejak kaki melingkar, serta lempeng batu lambang di tengah
	float d = length(p / r);
	float ring = smoothstep(0.02, 0.0, abs(d - 0.52 - 0.02 * sin(p.x * 0.7))) * 0.16;
	c *= 1.0 - ring;
	float m = length(p);
	float emblem = max(smoothstep(0.10, 0.04, abs(m - 4.6)), smoothstep(0.08, 0.03, abs(m - 4.1)) * 0.7);
	float a = atan(p.y, p.x);
	float star = smoothstep(0.35, 0.25, abs(m - 2.2 - 1.1 * cos(a * 8.0)) ) * step(m, 3.9);
	c = mix(c, vec3(0.36, 0.13, 0.09), (emblem * 0.65 + star * 0.35) * (0.55 + 0.45 * n));
	c *= 1.0 - 0.28 * smoothstep(0.86, 1.0, d);
	float lum = dot(c, vec3(0.3, 0.6, 0.1));
	c = mix(vec3(lum), c, 0.72);
	ALBEDO = c * c * 1.12;
	ROUGHNESS = 1.0;
	SPECULAR = 0.05;
}
"""

func _floor() -> void:
	var mi := MeshInstance3D.new()
	var pm := PlaneMesh.new()
	pm.size = Vector2(RX * 2.0 + 2.0, RZ * 2.0 + 2.0)
	mi.mesh = pm
	var sh := Shader.new()
	sh.code = SAND
	var m := ShaderMaterial.new()
	m.shader = sh
	mi.material_override = m
	add_child(mi)

func walkable(x: float, z: float) -> bool:
	return Vector2(x / (RX - 0.7), z / (RZ - 0.7)).length() < 1.0

## Kamera tidak boleh masuk ke tribun: bebas di atas pasir, atau lebih tinggi dari bangku di titik itu.
func cam_free(p: Vector3) -> bool:
	var k := Vector2(p.x / (RX - 0.4), p.z / (RZ - 0.4)).length()
	return k < 1.0 or p.y > 4.6 + (k - 1.0) * RX * 0.62

## Sorak penonton: naik seketika, mereda pelan.
func cheer(k: float) -> void:
	_cheer = maxf(_cheer, k)

func _process(delta: float) -> void:
	if _crowd == null:
		return
	_cheer = move_toward(_cheer, 0.12, delta * 0.35)
	(_crowd.material_override as ShaderMaterial).set_shader_parameter("cheer", _cheer)
