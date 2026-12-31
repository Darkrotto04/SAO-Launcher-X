extends Node3D
## Pixie: tubuh model anime (vroid.gd) seukuran boneka, telinga elf, gaun kelopak, dan dua pasang sayap capung
## tembus pandang yang bergetar. Pose melayang diberikan lewat `floating` di vroid.gd.

const Vroid = preload("res://scripts/vroid.gd")
const HIDE := ["1H_Crossbow", "2H_Crossbow", "Knife", "Knife_Offhand", "Throwable", "Rogue_Head_Hooded"]
const TALL := 0.66          # tinggi badan (m)

const WING := """
shader_type spatial;
render_mode cull_disabled, blend_mix, depth_draw_never;
uniform vec3 hue : source_color = vec3(0.62, 0.93, 1.0);
vec2 h2(vec2 p) {
	return fract(sin(vec2(dot(p, vec2(127.1, 311.7)), dot(p, vec2(269.5, 183.3)))) * 4375.5);
}
void fragment() {
	// sel capung: jarak ke tepi sel Voronoi
	vec2 g = vec2(UV.x * 9.0, UV.y * 3.2 * (0.6 + UV.x));
	vec2 c = floor(g);
	vec2 f = fract(g);
	float a = 9.0;
	float b = 9.0;
	for (int y = -1; y <= 1; y++) {
		for (int x = -1; x <= 1; x++) {
			vec2 o = vec2(float(x), float(y));
			float d = length(o + h2(c + o) * 0.8 - f);
			if (d < a) { b = a; a = d; } else if (d < b) { b = d; }
		}
	}
	float cell = 1.0 - smoothstep(0.03, 0.11, b - a);
	float main_v = 1.0 - smoothstep(0.02, 0.07, min(abs(UV.y - 0.42 * UV.x), abs(UV.y + 0.35 * UV.x)));
	float rim = smoothstep(0.84, 0.99, abs(UV.y));
	float vein = max(max(cell * 0.55, main_v), rim);
	float fr = pow(1.0 - clamp(abs(dot(NORMAL, VIEW)), 0.0, 1.0), 2.0);
	vec3 film = 0.5 + 0.5 * cos(6.28 * (vec3(0.0, 0.33, 0.67) + UV.x * 0.9 + UV.y * 0.25 + fr * 0.8));
	ALBEDO = mix(hue, film, 0.35);
	EMISSION = hue * (vein * 0.75 + 0.10) + film * fr * 0.35;
	ALPHA = clamp(0.20 + vein * 0.50 + fr * 0.30, 0.0, 0.9);
	ROUGHNESS = 0.12;
	SPECULAR = 0.8;
}
"""
const PETAL := """
shader_type spatial;
render_mode cull_disabled;
uniform vec3 root : source_color;
uniform vec3 tip : source_color;
void fragment() {
	float rib = 1.0 - smoothstep(0.0, 0.10, abs(UV.y));
	float side = abs(fract(UV.x * 5.0 - abs(UV.y) * 0.9) - 0.5);
	ALBEDO = mix(root, tip, smoothstep(0.1, 1.0, UV.x)) * (0.86 + 0.14 * smoothstep(0.02, 0.12, side)) * (1.0 - rib * 0.18);
	ROUGHNESS = 0.7;
	SPECULAR = 0.25;
	BACKLIGHT = tip * 0.35;
}
"""

var rig: Node3D = null
var _wings: Array = []       # [Node3D, sisi, atas]
var _t := 0.0
static var _sh := {}

static func _mat(key: String, code: String) -> ShaderMaterial:
	if not _sh.has(key):
		var s := Shader.new()
		s.code = code
		_sh[key] = s
	var m := ShaderMaterial.new()
	m.shader = _sh[key]
	return m

## Lembaran daun/sayap memanjang ke +X: wid(u) = setengah lebar, bend = lengkung ke -Z, sag = lengkung turun.
static func _blade(length: float, wid: Callable, bend: float, sag: float, seg := 12, across := 6) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in seg + 1:
		var u := float(i) / seg
		var w: float = wid.call(u)
		for k in across + 1:
			var v := float(k) / across * 2.0 - 1.0
			st.set_uv(Vector2(u, v))
			st.add_vertex(Vector3(u * length, v * w - sag * u * u, -bend * u * u + (1.0 - v * v) * w * 0.10))
	for i in seg:
		for k in across:
			var a := i * (across + 1) + k
			for q in [a, a + 1, a + across + 1, a + 1, a + across + 2, a + across + 1]:
				st.add_index(q)
	st.generate_normals()
	return st.commit()

func build() -> bool:
	if not Vroid.available():
		return false
	var lk := {"gender": "FEMALE", "race": "ELF", "skin": "FFE9DA", "hair": "BFF0D2", "eye": "2BB3A0", "outfit": "5FB98A", "style": "LONG",
		"eyeStyle": "ROUND", "expression": "SMILE", "face": "SLIM", "body": "SLIM", "tallness": "MEDIUM", "beard": "NONE"}
	var d: Dictionary = Vroid.build({"model": "Rogue", "hide": HIDE}, "CITIZEN", lk, 1.8)
	if d["root"] == null:
		return false
	(d["root"] as Node3D).scale = Vector3.ONE * (TALL / 1.6)
	add_child(d["root"])
	rig = Vroid.of(d["root"])
	if rig == null:
		return false
	rig.set("floating", 1.0)
	rig.set("npc", true)
	rig.set("_cape_on", false)
	var cp = rig.get("cape")
	if cp:
		(cp as Node3D).visible = false
	for s in ["slot_r", "slot_l"]:
		(rig.get(s) as Node3D).visible = false
	var an: AnimationPlayer = d["anim"]
	if an and an.has_animation("Idle"):
		an.get_animation("Idle").loop_mode = Animation.LOOP_LINEAR
		an.play("Idle")
	var sk: Skeleton3D = rig.get("sk")
	# sayap di punggung
	var back := BoneAttachment3D.new()
	sk.add_child(back)
	back.bone_name = "J_Bip_C_UpperChest"
	var fore := _blade(0.92, func(u: float) -> float: return 0.012 + 0.165 * pow(sin(PI * pow(u, 1.35)), 0.75), 0.10, -0.10)
	var hind := _blade(0.66, func(u: float) -> float: return 0.012 + 0.150 * pow(sin(PI * pow(u, 1.15)), 0.8), 0.08, 0.10)
	var wm := _mat("wing", WING)
	for sd in [-1.0, 1.0]:
		for top in [true, false]:
			var pv := Node3D.new()
			pv.position = Vector3(sd * 0.025, 0.05 if top else -0.01, -0.085)
			back.add_child(pv)
			var mi := MeshInstance3D.new()
			mi.mesh = fore if top else hind
			mi.material_override = wm
			mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
			mi.rotation.z = 0.62 if top else -0.52
			mi.scale = Vector3.ONE
			var hold := Node3D.new()
			hold.scale = Vector3(sd, 1, 1)
			hold.add_child(mi)
			pv.add_child(hold)
			_wings.append([pv, sd, top])
	# gaun kelopak: dua lapis di pinggang, satu lapis kecil di dada
	var hips := BoneAttachment3D.new()
	sk.add_child(hips)
	hips.bone_name = "J_Bip_C_Hips"
	_skirt(hips, 0.03, 0.115, 0.36, 11, 0.42, Color("3f9a6e"), Color("a9dc96"))
	_skirt(hips, 0.06, 0.108, 0.26, 9, 0.62, Color("57b98a"), Color("e6d9a0"))
	# kaus kaki dan sepatu gelap dari model asal menjadi hijau daun
	for mi in (d["root"] as Node3D).find_children("*", "MeshInstance3D", true, false):
		var mm := (mi as MeshInstance3D).mesh
		for k in mm.get_surface_count():
			var bm := mm.surface_get_material(k)
			var om := (mi as MeshInstance3D).get_surface_override_material(k) as ShaderMaterial
			if bm and om and str(bm.resource_name) in ["Bottoms", "Shoes"]:
				om.set_shader_parameter("tint", Vector3(3.0, 9.0, 5.5) if str(bm.resource_name) == "Bottoms" else Vector3(0.9, 2.6, 1.5))
	add_child(_dust())
	return true

func _skirt(at: Node3D, y: float, r: float, length: float, n: int, flare: float, root: Color, tip: Color) -> void:
	var m := _mat("petal", PETAL)
	m.set_shader_parameter("root", root)
	m.set_shader_parameter("tip", tip)
	var leaf := _blade(length, func(u: float) -> float: return 0.055 * pow(1.0 - pow(absf(u - 0.35) / 0.65, 2.2), 0.6) + 0.012 if u < 0.999 else 0.002, -0.06, 0.0, 8, 4)
	for i in n:
		var a := TAU * i / n
		var pv := Node3D.new()
		pv.position = Vector3(sin(a) * r, y, cos(a) * r * 0.82)
		pv.rotation.y = a
		at.add_child(pv)
		var mi := MeshInstance3D.new()
		mi.mesh = leaf
		mi.material_override = m
		# sumbu X lembaran = turun dan keluar, permukaannya menghadap luar
		var down := Vector3(0, -cos(flare), sin(flare))
		mi.basis = Basis(down, Vector3(1, 0, 0), down.cross(Vector3(1, 0, 0)))
		pv.add_child(mi)

func _dust() -> CPUParticles3D:
	var p := CPUParticles3D.new()
	p.amount = 16
	p.lifetime = 1.5
	p.local_coords = false
	p.emission_shape = CPUParticles3D.EMISSION_SHAPE_SPHERE
	p.emission_sphere_radius = 0.22
	p.gravity = Vector3(0, -0.35, 0)
	p.initial_velocity_max = 0.15
	p.scale_amount_min = 0.4
	p.position = Vector3(0, TALL * 0.55, -0.05)
	var q := QuadMesh.new()
	q.size = Vector2(0.026, 0.026)
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	m.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
	m.vertex_color_use_as_albedo = true
	m.albedo_color = Color(0.85, 1.0, 0.75)
	var gt := GradientTexture2D.new()
	gt.gradient = Gradient.new()
	gt.gradient.set_color(0, Color.WHITE)
	gt.gradient.set_color(1, Color(1, 1, 1, 0))
	gt.fill = GradientTexture2D.FILL_RADIAL
	gt.fill_from = Vector2(0.5, 0.5)
	gt.fill_to = Vector2(1.0, 0.5)
	gt.width = 32
	gt.height = 32
	m.albedo_texture = gt
	q.material = m
	p.mesh = q
	var g := Gradient.new()
	g.set_color(0, Color(1, 1, 1, 0.9))
	g.set_color(1, Color(1, 1, 1, 0.0))
	p.color_ramp = g
	return p

## moving 0..1, st = dorongan serangan 0..1
func pose(delta: float, moving: float, st: float) -> void:
	_t += delta
	# kepakan cepat dengan jeda malas saat diam: pasangan atas dan bawah berlawanan fase
	var rate := lerpf(24.0, 34.0, maxf(moving, st))
	var amp := lerpf(0.34, 0.50, maxf(moving, st))
	for w in _wings:
		var f := sin(_t * rate + (0.0 if w[2] else 1.9))
		(w[0] as Node3D).rotation = Vector3(0, float(w[1]) * (0.42 + f * amp), float(w[1]) * f * 0.10)
	if rig:
		rig.set("float_t", _t)
		rig.set("float_go", clampf(moving + st, 0.0, 1.0))
