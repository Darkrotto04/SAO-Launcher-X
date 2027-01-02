extends Node
## Pratinjau karakter 3D untuk jendela KARAKTER (seperti layar perlengkapan MMO):
## SubViewport dengan dunia sendiri, latar transparan, model kelas pemain yang bisa diputar.
## HUD menggambar teksturnya; dibuat saat jendela dibuka dan dibebaskan saat ditutup.

const Chars = preload("res://scripts/chars.gd")
const Look = preload("res://scripts/look.gd")
const Arms = preload("res://scripts/arms.gd")
const HELMS := ["Knight_Helmet", "Mage_Hat", "Barbarian_Hat", "Rogue_Hood"]
const SHIELDS := ["Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield", "Barbarian_Round_Shield"]

var vp: SubViewport
var pivot: Node3D
var model: Node3D
var anim: AnimationPlayer
var yaw := 0.0
var _cls := ""
var _hide_base: Array = []

func open(cls_data: Dictionary, cls: String, hidden: Array) -> void:
	if vp:
		set_hidden(hidden)
		return
	_cls = cls
	_hide_base = cls_data["hide"]
	vp = SubViewport.new()
	vp.size = Vector2i(512, 640)
	vp.transparent_bg = true
	vp.own_world_3d = true
	vp.msaa_3d = Viewport.MSAA_2X
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	add_child(vp)
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_CLEAR_COLOR
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.75, 0.8, 0.95)
	e.ambient_light_energy = 0.9
	e.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.environment = e
	vp.add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation = Vector3(deg_to_rad(-35), deg_to_rad(30), 0)
	sun.light_energy = 1.3
	vp.add_child(sun)
	var rim := DirectionalLight3D.new()
	rim.rotation = Vector3(deg_to_rad(-15), deg_to_rad(200), 0)
	rim.light_energy = 0.7
	rim.light_color = Color(0.6, 0.8, 1.0)
	vp.add_child(rim)
	var cam := Camera3D.new()
	cam.fov = 30.0
	cam.look_at_from_position(Vector3(0, 1.05, 4.6), Vector3(0, 0.95, 0))
	vp.add_child(cam)
	pivot = Node3D.new()
	vp.add_child(pivot)
	# alas kristal di kaki
	var base := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = 0.75
	cm.bottom_radius = 0.85
	cm.height = 0.08
	base.mesh = cm
	var bm := StandardMaterial3D.new()
	bm.albedo_color = Color(0.35, 0.6, 0.9, 0.55)
	bm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	bm.emission_enabled = true
	bm.emission = Color(0.3, 0.6, 1.0)
	bm.emission_energy_multiplier = 0.6
	base.material_override = bm
	base.position.y = -0.04
	vp.add_child(base)
	var d: Dictionary = load("res://scripts/vroid.gd").build(cls_data, cls, Bridge.session.get("look", {}))
	if d["root"]:
		model = d["root"]
		anim = d["anim"]
		pivot.add_child(model)
		if model.has_meta("vroid"):
			(model.get_meta("vroid") as Node).set("show_arms", true)
		Chars.play_any(anim, ["Idle", "Idle_B"])
	set_hidden(hidden)

## Tampilan helm/perisai/jubah/warna mengikuti perlengkapan yang dipakai dan pilihan sembunyikan.
func set_hidden(hidden: Array) -> void:
	apply_hidden(model, _hide_base, hidden)

## Dipakai juga oleh pemain. Perlengkapan dibaca dari sesi (Bridge.session equipped + gear).
static func apply_hidden(m: Node3D, base_hide: Array, hidden: Array) -> void:
	apply_gear(m, base_hide, gear_look(Bridge.session), hidden)

const RARITY_COL := {"COMMON": Color(0.85, 0.88, 0.9), "RARE": Color(0.4, 0.75, 1.0), "EPIC": Color(0.84, 0.84, 0.94), "LEGENDARY": Color(1.0, 0.7, 0.2), "MYTH": Color(1.0, 0.35, 0.35), "GOD": Color(1.0, 0.95, 0.5)}
const RARITY_RANK := {"COMMON": 0, "RARE": 1, "EPIC": 2, "LEGENDARY": 3, "MYTH": 4, "GOD": 5}
const BODY_PARTS := ["_Body", "_ArmLeft", "_ArmRight", "_LegLeft", "_LegRight"]
const WEAPON_HINTS := ["Sword", "Axe", "Staff", "Wand", "Crossbow", "Knife", "Spellbook", "Mace", "Hammer", "Whip"]

## {slot: rarity} untuk perlengkapan yang sedang dipakai.
static func gear_look(s: Dictionary) -> Dictionary:
	var out := {}
	var eq = s.get("equipped", {})
	if not (eq is Dictionary):
		return out
	var rar := {}
	var icons := {}
	var plus := {}
	for it in s.get("gear", []):
		if it is Dictionary:
			rar[str(it.get("id", ""))] = str(it.get("rarity", "COMMON"))
			icons[str(it.get("id", ""))] = str(it.get("icon", ""))
			plus[str(it.get("id", ""))] = int(it.get("plus", 0))
	for slot in eq.keys():
		out[str(slot)] = str(rar.get(str(eq[slot]), "COMMON"))
		out["id:" + str(slot)] = str(eq[slot])
		out["plus:" + str(slot)] = int(plus.get(str(eq[slot]), 0))
		out["icon:" + str(slot)] = str(icons.get(str(eq[slot]), ""))
	if not rar.is_empty():
		out["hands"] = true       # isi tangan diketahui pasti (arms.gd)
	# model karakter: pilihan tersimpan di keadaan dunia 3D karakter itu
	var st = Bridge.state if s == Bridge.session else JSON.parse_string(str(s.get("w3d", "{}")))
	var lk = s.get("look", {})
	var more = s.get("hybrid", [])
	var id: String = preload("res://scripts/costume.gd").pick(st.get("model") if st is Dictionary else null, str(s.get("cls", "KNIGHT")).to_upper(),
		"FEMALE" if lk is Dictionary and str(lk.get("gender", "MALE")) == "FEMALE" else "MALE", more if more is Array else [], str(lk.get("race", "")) if lk is Dictionary else "")
	if id != "":
		out["costume"] = {"id": id}
	return out

## Helm tampil hanya bila slot HEAD terisi, perisai bila SHIELD terisi, jubah bila ARMOR terisi.
## Zirah/helm diberi warna kelangkaan; senjata Rare ke atas bercahaya.
static func apply_gear(m: Node3D, base_hide: Array, look: Dictionary, hidden: Array) -> void:
	if m == null:
		return
	if m.has_meta("vroid"):
		var ar: Color = RARITY_COL.get(str(look.get("ARMOR", "COMMON")), Color.WHITE)
		(m.get_meta("vroid") as Node).call("set_armor", Color.WHITE.lerp(ar, 0.25 if look.has("ARMOR") else 0.0))
		(m.get_meta("vroid") as Node).call("set_gear", look, hidden)
		(m.get_meta("vroid") as Node).call("set_arms", {"WEAPON": [look.get("id:WEAPON", ""), look.get("WEAPON", "COMMON")], "SHIELD": [look.get("id:SHIELD", ""), look.get("SHIELD", "COMMON")]})
		(m.get_meta("vroid") as Node).call("hold", look, hidden)
	var has_helm := false
	for n in HELMS:
		var c := m.find_child(n, true, false)
		if c is Node3D:
			var on := look.has("HEAD") and not hidden.has("HEAD") and not has_helm
			if m.has_meta("vroid") and str((m.get_meta("vroid") as Node).get("cls")) == "CLERIC":
				on = false      # Cleric memakai tiara (armor.gd)
			(c as Node3D).visible = on
			if on:
				has_helm = true
				if n == "Mage_Hat":
					tier_hat(c, str(look["HEAD"]))
				else:
					_tint_node(c, look["HEAD"], 0.45, 0.0)
	Look.set_helm(m, has_helm)
	for n in SHIELDS:
		if base_hide.has(n):
			continue
		var c := m.find_child(n, true, false)
		if c is Node3D:
			var on := look.has("SHIELD") and not hidden.has("SHIELD")
			(c as Node3D).visible = on
			if on:
				_tint_node(c, look["SHIELD"], 0.15, 0.0)
	for node in m.find_children("*", "MeshInstance3D", true, false):
		var nm := str(node.name)
		if nm.ends_with("_Cape"):
			(node as Node3D).visible = look.has("ARMOR") and not hidden.has("CAPE")
			if look.has("ARMOR"):
				_tint_node(node, look["ARMOR"], 0.55, 0.0)
			continue
		var body := false
		for p in BODY_PARTS:
			if nm.ends_with(p):
				body = true
		if body:
			_tint_node(node, look.get("ARMOR", ""), 0.3, 0.0)
			continue
		if base_hide.has(nm) or HELMS.has(nm) or SHIELDS.has(nm):
			continue
		for h in WEAPON_HINTS:
			if nm.find(h) >= 0:
				var r := int(RARITY_RANK.get(str(look.get("WEAPON", "")), -1))
				_tint_node(node, look.get("WEAPON", ""), 0.12, 0.0 if r < 1 else 0.03 + r * 0.03)
				break
	if m.has_meta("vroid"):
		(m.get_meta("vroid") as Node).call("hold", look, hidden)

## Topi penyihir sewarna tier-nya: gambar asli dibuat abu-abu lalu diwarnai, pita dan gespernya memakai warna hiasan.
const HAT_CODE := """
shader_type spatial;
render_mode cull_disabled;
uniform sampler2D tex : source_color, filter_linear_mipmap;
uniform vec3 plate : source_color = vec3(0.5);
uniform vec3 trim : source_color = vec3(1.0);
void fragment() {
	vec3 c = texture(tex, UV).rgb;
	float l = dot(c, vec3(0.30, 0.50, 0.20));
	ALBEDO = mix(plate * clamp(l * 3.4, 0.45, 0.92), trim * clamp(l * 2.5, 0.5, 1.0), smoothstep(0.0, 0.12, c.r - c.b));
	ROUGHNESS = 0.85;
}
"""
static var _hat_sh: Shader = null
static func tier_hat(n: Node, rarity: String) -> void:
	var mi := n as MeshInstance3D
	if mi == null or mi.mesh == null:
		return
	if _hat_sh == null:
		_hat_sh = Shader.new()
		_hat_sh.code = HAT_CODE
	var me: Array = load("res://scripts/armor.gd").metal(rarity)
	for i in mi.mesh.get_surface_count():
		var base := mi.mesh.surface_get_material(i) as StandardMaterial3D
		var m := ShaderMaterial.new()
		m.shader = _hat_sh
		m.set_shader_parameter("tex", base.albedo_texture if base else null)
		m.set_shader_parameter("plate", me[0])
		m.set_shader_parameter("trim", me[1])
		mi.set_surface_override_material(i, m)

## Warnai ulang dari material asli (disimpan di meta) supaya bisa diterapkan berkali-kali.
static func _tint_node(n: Node, rarity: String, k: float, glow: float) -> void:
	var mi := n as MeshInstance3D
	if mi == null or mi.mesh == null:
		return
	if mi.has_meta("look_mat"):
		# bagian tubuh memakai shader tampilan: cukup ubah warna kalinya
		var lb = mi.get_meta("look_base")
		var bc: Color = (lb as StandardMaterial3D).albedo_color if lb is StandardMaterial3D else Color.WHITE
		var rc: Color = RARITY_COL.get(rarity, Color.WHITE)
		var sm: ShaderMaterial = mi.get_meta("look_mat")
		sm.set_shader_parameter("tint", bc * (Color.WHITE if rarity == "" else Color.WHITE.lerp(rc, k)))
		sm.set_shader_parameter("emit_e", 0.0)
		return
	if not mi.has_meta("orig_mats"):
		var arr := []
		for i in mi.mesh.get_surface_count():
			arr.append(mi.get_active_material(i))
		mi.set_meta("orig_mats", arr)
	var orig: Array = mi.get_meta("orig_mats")
	var col: Color = RARITY_COL.get(rarity, Color.WHITE)
	for i in mini(orig.size(), mi.mesh.get_surface_count()):
		var base = orig[i]
		if not (base is StandardMaterial3D):
			continue
		if rarity == "" or (rarity == "COMMON" and glow <= 0.0):
			mi.set_surface_override_material(i, base)
			continue
		var d: StandardMaterial3D = (base as StandardMaterial3D).duplicate()
		d.albedo_color = d.albedo_color * Color.WHITE.lerp(col, k)
		if glow > 0.0:
			d.emission_enabled = true
			d.emission = col
			d.emission_energy_multiplier = glow
		mi.set_surface_override_material(i, d)

func rotate_by(dx: float) -> void:
	yaw += dx * 0.012

func texture() -> Texture2D:
	return vp.get_texture() if vp else null

func close() -> void:
	if vp:
		vp.queue_free()
	vp = null
	model = null
	pivot = null

func _process(delta: float) -> void:
	if pivot:
		pivot.rotation.y = yaw
