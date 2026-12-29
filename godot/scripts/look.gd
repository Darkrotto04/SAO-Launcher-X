extends RefCounted
## Tampilan karakter dari Change Look launcher pada model KayKit 3D:
## warna kulit / rambut / mata lewat shader pengganti warna atlas (petak 0,1,2 baris atas
## atlas 8×8 KayKit = kulit, rambut, mata), gaya rambut tambahan di tulang kepala,
## telinga elf / tanduk demon / janggut dwarf / lingkaran cahaya angel, warna jubah = warna pakaian.
## look = {hair, skin, eye, outfit: "RRGGBB", style, gender, race, hood}

const SHADER := """
shader_type spatial;
uniform sampler2D albedo_tex : source_color, filter_linear_mipmap, repeat_enable;
uniform vec4 tint : source_color = vec4(1.0);
uniform vec3 skin_col : source_color = vec3(1.0);
uniform vec3 hair_col : source_color = vec3(1.0);
uniform vec3 eye_col : source_color = vec3(0.1);
uniform vec3 skin_src = vec3(0.9, 0.75, 0.62);
uniform vec3 hair_src = vec3(0.85, 0.7, 0.45);
uniform float use_skin = 0.0;
uniform float use_hair = 0.0;
uniform float use_eye = 0.0;
uniform vec3 emit_col : source_color = vec3(0.0);
uniform float emit_e = 0.0;
float lum(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
void fragment() {
	vec3 c = texture(albedo_tex, UV).rgb;
	vec2 cell = floor(fract(UV) * 8.0);
	if (cell.y < 0.5) {
		if (cell.x < 0.5 && use_skin > 0.5) {
			c = skin_col * clamp(lum(c) / max(lum(skin_src), 0.02), 0.55, 1.25);
		} else if (cell.x > 0.5 && cell.x < 1.5 && use_hair > 0.5) {
			c = hair_col * clamp(lum(c) / max(lum(hair_src), 0.02), 0.5, 1.35);
		} else if (cell.x > 1.5 && cell.x < 2.5 && use_eye > 0.5) {
			c = eye_col * 0.9;
		}
	}
	ALBEDO = c * tint.rgb;
	ROUGHNESS = 0.75;
	EMISSION = emit_col * emit_e;
}
"""
const PARTS := ["_Head", "_Body", "_ArmLeft", "_ArmRight", "_LegLeft", "_LegRight"]
static var _shader: Shader

static func col(s, fallback: Color) -> Color:
	var h := str(s)
	if h.length() == 8:
		h = h.substr(2)
	return Color.html(h) if h.length() == 6 and Color.html_is_valid(h) else fallback

## Pasang tampilan pada model (root dari Chars.load_model). Aman dipanggil berulang.
static func apply(m: Node3D, look: Dictionary, cls := "") -> void:
	if m == null or look.is_empty():
		return
	if m.has_meta("vroid"):
		(m.get_meta("vroid") as Node).call("apply_look", look)
		return
	if _shader == null:
		_shader = Shader.new()
		_shader.code = SHADER
	var skin := col(look.get("skin", ""), Color(1, 0.89, 0.81))
	var hair := col(look.get("hair", ""), Color(0.11, 0.11, 0.13))
	var eye := col(look.get("eye", ""), Color(0.18, 0.48, 0.88))
	for node in m.find_children("*", "MeshInstance3D", true, false):
		var mi := node as MeshInstance3D
		var nm := str(mi.name)
		var part := false
		for p in PARTS:
			if nm.ends_with(p):
				part = true
		if not part or mi.mesh == null:
			continue
		var base := mi.get_active_material(0)
		if mi.has_meta("look_base"):
			base = mi.get_meta("look_base")
		else:
			mi.set_meta("look_base", base)
		var tex: Texture2D = null
		if base is StandardMaterial3D:
			tex = (base as StandardMaterial3D).albedo_texture
		if tex == null:
			continue
		var sm: ShaderMaterial = mi.get_meta("look_mat") if mi.has_meta("look_mat") else ShaderMaterial.new()
		sm.shader = _shader
		sm.set_shader_parameter("albedo_tex", tex)
		sm.set_shader_parameter("skin_col", skin)
		sm.set_shader_parameter("hair_col", hair)
		sm.set_shader_parameter("eye_col", eye)
		sm.set_shader_parameter("use_skin", 1.0)
		sm.set_shader_parameter("use_hair", 1.0)
		sm.set_shader_parameter("use_eye", 1.0 if nm.ends_with("_Head") else 0.0)
		if base is StandardMaterial3D:
			sm.set_shader_parameter("tint", (base as StandardMaterial3D).albedo_color)
		mi.set_meta("look_mat", sm)
		for i in mi.mesh.get_surface_count():
			mi.set_surface_override_material(i, sm)
	# warna pakaian → jubah
	var outfit = look.get("outfit", "")
	if str(outfit) != "":
		for node in m.find_children("*_Cape", "MeshInstance3D", true, false):
			var mi2 := node as MeshInstance3D
			var b2 := mi2.get_active_material(0)
			if mi2.has_meta("cape_base"):
				b2 = mi2.get_meta("cape_base")
			else:
				mi2.set_meta("cape_base", b2)
			if b2 is StandardMaterial3D:
				var d: StandardMaterial3D = (b2 as StandardMaterial3D).duplicate()
				d.albedo_color = col(outfit, Color.WHITE).lightened(0.15)
				mi2.set_meta("orig_mats", [d])
				mi2.set_surface_override_material(0, d)
	# tubuh wanita sedikit lebih ramping
	var female := str(look.get("gender", "MALE")) == "FEMALE"
	for ch in m.get_children():
		if ch is Node3D and not ch.has_meta("base_scale"):
			ch.set_meta("base_scale", (ch as Node3D).scale)
		if ch is Node3D:
			var bs: Vector3 = ch.get_meta("base_scale")
			(ch as Node3D).scale = Vector3(bs.x * (0.92 if female else 1.0), bs.y, bs.z * (0.92 if female else 1.0))
	_extras(m, look, hair, skin, cls)

static func _skeleton(m: Node) -> Skeleton3D:
	for c in m.find_children("*", "Skeleton3D", true, false):
		return c
	return null

static func _mat(c: Color, rough := 0.6, emit := 0.0) -> StandardMaterial3D:
	var mt := StandardMaterial3D.new()
	mt.albedo_color = c
	mt.roughness = rough
	if emit > 0.0:
		mt.emission_enabled = true
		mt.emission = c
		mt.emission_energy_multiplier = emit
	return mt

static func _piece(parent: Node3D, mesh: Mesh, mat: Material, pos: Vector3, rot := Vector3.ZERO, scl := Vector3.ONE, top := false) -> void:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	mi.position = pos
	mi.rotation = rot
	mi.scale = scl
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	if top:
		mi.set_meta("hair_top", true)
	parent.add_child(mi)

static func _caps(r: float, h: float) -> CapsuleMesh:
	var c := CapsuleMesh.new()
	c.radius = r
	c.height = maxf(h, r * 2.0)
	c.radial_segments = 10
	c.rings = 4
	return c

static func _cone(r: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = 0.0
	c.bottom_radius = r
	c.height = h
	c.radial_segments = 6
	c.rings = 1
	return c

## Rambut tambahan, telinga, tanduk dsb. di tulang kepala (diganti tiap kali dipanggil).
static func _extras(m: Node3D, look: Dictionary, hair: Color, skin: Color, cls: String) -> void:
	var sk := _skeleton(m)
	if sk == null or sk.find_bone("head") < 0:
		return
	var old := sk.get_node_or_null("SaoLook")
	if old:
		old.free()
	var ba := BoneAttachment3D.new()
	ba.name = "SaoLook"
	ba.bone_name = "head"
	sk.add_child(ba)
	var hm := _mat(hair, 0.55)
	var style := str(look.get("style", "SHORT"))
	var female := str(look.get("gender", "MALE")) == "FEMALE"
	match style:
		"SPIKY":
			for k in 7:
				var a := -1.2 + k * 0.4
				_piece(ba, _cone(0.2, 0.62), hm, Vector3(sin(a) * 0.42, 1.12 + cos(a) * 0.08, -0.12 - absf(a) * 0.08), Vector3(-0.5, 0, -a * 0.9), Vector3.ONE, true)
			for k in 3:
				_piece(ba, _cone(0.18, 0.5), hm, Vector3((k - 1) * 0.32, 0.8, -0.6), Vector3(-1.9, 0, (k - 1) * 0.3), Vector3.ONE, true)
		"SHOULDER":
			_piece(ba, _caps(0.5, 1.3), hm, Vector3(0, 0.55, -0.32), Vector3(0.12, 0, 0), Vector3(1.25, 1.0, 0.75))
		"MEDIUM":
			_piece(ba, _caps(0.52, 1.7), hm, Vector3(0, 0.35, -0.34), Vector3(0.12, 0, 0), Vector3(1.25, 1.0, 0.75))
		"LONG":
			_piece(ba, _caps(0.54, 2.6), hm, Vector3(0, -0.05, -0.38), Vector3(0.14, 0, 0), Vector3(1.25, 1.0, 0.7))
			for sd in [-1.0, 1.0]:
				_piece(ba, _caps(0.16, 1.4), hm, Vector3(sd * 0.6, 0.15, 0.12), Vector3(0, 0, sd * 0.08))
		"TWIN_TAILS":
			for sd in [-1.0, 1.0]:
				_piece(ba, _caps(0.15, 0.3), _mat(Color(0.9, 0.25, 0.35)), Vector3(sd * 0.62, 1.0, -0.2))
				_piece(ba, _caps(0.22, 1.5), hm, Vector3(sd * 0.82, 0.35, -0.25), Vector3(0, 0, sd * 0.28))
		"PONYTAIL":
			_piece(ba, _caps(0.13, 0.3), _mat(Color(0.9, 0.25, 0.35)), Vector3(0, 0.95, -0.62), Vector3(1.2, 0, 0))
			_piece(ba, _caps(0.22, 1.4), hm, Vector3(0, 0.45, -0.85), Vector3(0.35, 0, 0))
		_:
			if female:
				_piece(ba, _caps(0.5, 1.3), hm, Vector3(0, 0.55, -0.32), Vector3(0.12, 0, 0), Vector3(1.25, 1.0, 0.75))
	var race := str(look.get("race", "HUMAN"))
	match race:
		"ELF":
			var sm := _mat(skin, 0.7)
			for sd in [-1.0, 1.0]:
				_piece(ba, _cone(0.13, 0.6), sm, Vector3(sd * 0.62, 0.62, -0.02), Vector3(0, 0, -sd * 1.05), Vector3(1, 1, 0.45))
		"DEMON":
			var hornm := _mat(Color(0.18, 0.12, 0.14), 0.4)
			for sd in [-1.0, 1.0]:
				_piece(ba, _cone(0.12, 0.55), hornm, Vector3(sd * 0.36, 1.32, 0.05), Vector3(-0.35, 0, -sd * 0.45), Vector3.ONE, true)
		"BEASTKIN":
			for sd in [-1.0, 1.0]:
				_piece(ba, _cone(0.2, 0.45), hm, Vector3(sd * 0.42, 1.38, -0.05), Vector3(0, 0, -sd * 0.3), Vector3(1, 1, 0.5), true)
		"DWARF":
			if not female:
				_piece(ba, _caps(0.32, 0.8), hm, Vector3(0, 0.08, 0.45), Vector3(-0.25, 0, 0), Vector3(1.2, 1.0, 0.7))
		"ANGEL":
			var halo := MeshInstance3D.new()
			var tm := TorusMesh.new()
			tm.inner_radius = 0.32
			tm.outer_radius = 0.4
			halo.mesh = tm
			halo.material_override = _mat(Color(1.0, 0.9, 0.5), 0.3, 2.0)
			halo.position = Vector3(0, 1.6, 0)
			halo.set_meta("hair_top", true)
			ba.add_child(halo)

## Sembunyikan potongan rambut atas saat helm terlihat.
static func set_helm(m: Node3D, helm_on: bool) -> void:
	if m == null:
		return
	var sk := _skeleton(m)
	if sk == null:
		return
	var ba := sk.get_node_or_null("SaoLook")
	if ba == null:
		return
	for c in ba.get_children():
		if c.has_meta("hair_top"):
			(c as Node3D).visible = not helm_on
