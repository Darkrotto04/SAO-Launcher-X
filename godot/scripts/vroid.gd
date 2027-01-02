extends Node3D
## Karakter pemain bergaya anime (model contoh VRoid, CC0) di atas rig KayKit.
## Model KayKit tetap memutar animasi tetapi badannya dilepas; tiap frame posenya disalin ke
## rangka VRoid (kedua rig T-pose, rotasi istirahat VRoid nol → putaran global bisa dipindah langsung).
## Senjata/perisai KayKit dipindah ke genggaman tangan VRoid dengan nama node yang sama, jadi
## jejak tebasan, warna kelangkaan, dan sembunyikan perlengkapan tetap bekerja.
## Aset dibuat tools/make_vroid.py. Bila tidak ada, dipakai tampilan KayKit lama.

const Chars = preload("res://scripts/chars.gd")
const Look = preload("res://scripts/look.gd")
const Armor = preload("res://scripts/armor.gd")
const BodyShape = preload("res://scripts/bodyshape.gd")
const Weapons = preload("res://scripts/weapons.gd")
const DIR := "res://assets/vroid/"
const DROP := ["_Head", "_Body", "_ArmLeft", "_ArmRight", "_LegLeft", "_LegRight", "_Cape", "_Helmet", "_Hood", "_Head_Hooded", "Barbarian_Hat"]
const HEIGHT := {"MALE": 1.78, "FEMALE": 1.66}
const RACE_H := {"DWARF": 0.84, "ELF": 1.03, "BEASTKIN": 0.98}

## [tulang VRoid, tulang KayKit A, tulang KayKit B, campuran A→B]
const MAP := [
	["J_Bip_C_Hips", "hips", "hips", 0.0], ["J_Bip_C_Spine", "spine", "spine", 0.0], ["J_Bip_C_Chest", "spine", "chest", 0.5],
	["J_Bip_C_UpperChest", "chest", "chest", 0.0], ["J_Bip_C_Neck", "chest", "head", 0.5], ["J_Bip_C_Head", "head", "head", 0.0],
	["J_Bip_L_Shoulder", "chest", "upperarm.l", 0.12], ["J_Bip_L_UpperArm", "upperarm.l", "upperarm.l", 0.0],
	["J_Bip_L_LowerArm", "lowerarm.l", "lowerarm.l", 0.0], ["J_Bip_L_Hand", "hand.l", "hand.l", 0.0],
	["J_Bip_R_Shoulder", "chest", "upperarm.r", 0.12], ["J_Bip_R_UpperArm", "upperarm.r", "upperarm.r", 0.0],
	["J_Bip_R_LowerArm", "lowerarm.r", "lowerarm.r", 0.0], ["J_Bip_R_Hand", "hand.r", "hand.r", 0.0],
	["J_Bip_L_UpperLeg", "upperleg.l", "upperleg.l", 0.0], ["J_Bip_L_LowerLeg", "lowerleg.l", "lowerleg.l", 0.0],
	["J_Bip_L_Foot", "foot.l", "foot.l", 0.0], ["J_Bip_L_ToeBase", "toes.l", "toes.l", 0.0],
	["J_Bip_R_UpperLeg", "upperleg.r", "upperleg.r", 0.0], ["J_Bip_R_LowerLeg", "lowerleg.r", "lowerleg.r", 0.0],
	["J_Bip_R_Foot", "foot.r", "foot.r", 0.0], ["J_Bip_R_ToeBase", "toes.r", "toes.r", 0.0],
]

const EYES := {
	"ROUND": {"SAO_EyeBig": 0.55}, "SHARP": {"SAO_EyeTilt": 0.65, "EYE_Angry": 0.3, "EYE_Close": 0.10},
	"SLEEPY": {"SAO_EyeTilt": -0.55, "EYE_Close": 0.30}, "CAT": {"SAO_EyeTilt": 1.0, "SAO_EyeBig": 0.45},
}
const EXPR := {
	"NEUTRAL": {}, "SMILE": {"MTH_Up": 0.7, "MTH_Fun": 0.35, "BRW_Fun": 0.3}, "GRIN": {"MTH_Joy": 0.75, "BRW_Joy": 0.6},
	"ANGRY": {"BRW_Angry": 1.0, "EYE_Angry": 0.4, "MTH_Down": 0.6}, "SAD": {"BRW_Sorrow": 1.0, "EYE_Sorrow": 0.5, "MTH_Sorrow": 0.7},
}
const FACES := {"ROUND": {"SAO_FaceRound": 0.8}, "OVAL": {}, "SLIM": {"SAO_FaceSlim": 1.0}}
## Ekspresi sesaat mengikuti animasi.
const MOOD := {
	"attack": {"BRW_Angry": 0.9, "EYE_Angry": 0.35, "MTH_Angry": 0.6}, "hit": {"BRW_Sorrow": 0.8, "EYE_Close": 0.45, "MTH_Sorrow": 0.8},
	"cheer": {"EYE_Joy": 0.9, "BRW_Joy": 0.8, "MTH_Joy": 0.9}, "down": {"EYE_Close": 1.0, "BRW_Sorrow": 0.6},
}

## mode: 0 biasa · 1 rambut/iris (abu-abu × warna) · 2 rompi berwarna, kemeja tetap terang · 3 kain terang diwarnai penuh
const SHADER := """
shader_type spatial;
render_mode cull_disabled, specular_disabled%s;
uniform sampler2D albedo_tex : source_color, filter_linear_mipmap_anisotropic;
uniform vec3 tint = vec3(1.0);
uniform vec3 paint : source_color = vec3(1.0);
uniform vec3 gear : source_color = vec3(1.0);
uniform int mode = 0;
uniform float flat_light = 0.0;
uniform float sway = 0.0;
uniform float lean = 0.0;
uniform float helm = 0.0;
uniform float brim = 0.0;
void vertex() {
	if (helm > 0.0) {
		// rambut di bawah helm dirapatkan ke kepala supaya tidak menembus
		vec3 c0 = vec3(0.0, 0.100, -0.006);
		vec3 r0 = vec3(0.118, 0.124, 0.130) * 0.93;
		float q = length((VERTEX - c0) / r0);
		float up = VERTEX.y - 0.5 * max(VERTEX.z - 0.02, 0.0) + 0.9 * max(-VERTEX.z, 0.0);
		// topi berbibir lebar: hanya rambut di atas bidang bibir yang masuk, kuncir di bawahnya tetap terurai
		if (brim > 0.5) up = VERTEX.y - 0.2 * VERTEX.z;
		float k = smoothstep(helm - 0.03, helm + 0.02, up);
		if (q > 1.0) VERTEX = mix(VERTEX, c0 + (VERTEX - c0) / q, k);
	}
	if (mode == 4 && UV.x > 0.24 && UV.x < 0.76 && UV.y > 0.12 && UV.y < 0.62) VERTEX -= NORMAL * 0.006;   // kulit di bawah baju
	if (sway > 0.0) {
		float t = clamp((0.02 - VERTEX.y) / 0.36, 0.0, 1.3);
		VERTEX.z -= sway * t * t * (lean * 0.22 + 0.012 * sin(TIME * 2.3 + VERTEX.x * 9.0));
		VERTEX.x += sway * t * t * 0.010 * sin(TIME * 1.7 + VERTEX.y * 6.0);
	}
}
void fragment() {
	vec4 a = texture(albedo_tex, UV);
	float l = dot(a.rgb, vec3(0.299, 0.587, 0.114));
	vec3 c = a.rgb;
	if (mode == 1) {
		c = mix(paint * 0.30, min(paint * 0.98 + vec3(0.015), vec3(1.0)), smoothstep(0.02, 0.85, l));
		c += vec3(0.10) * smoothstep(0.80, 1.0, l);
	} else if (mode == 2) {
		c = mix(paint * gear * (0.62 + l * 2.0), c * mix(vec3(1.0), gear, 0.35), smoothstep(0.24, 0.48, l));
	} else if (mode == 3) {
		c = paint * gear * (0.12 + l * 1.05);
	}
	// kulit yang selalu tertutup baju hitam pekat di tekstur: jangan sampai menembus pada badan ramping
	if (mode == 4 && max(a.r, max(a.g, a.b)) < 0.004) discard;
	// pakaian terbuka (tanktop, tanpa lengan): bagian hitam itu diberi warna kulit
	if (mode == 5 && UV.y < 0.38) c = mix(vec3(0.97, 0.79, 0.70), a.rgb, smoothstep(0.30, 0.90, a.r));
	ALBEDO = c * tint * 0.94;
	ROUGHNESS = 1.0;
	%s
}
void light() {
	float n = dot(NORMAL, LIGHT);
	float k = mix(0.03 + 0.30 * smoothstep(-0.12, 0.18, n), 0.25, flat_light);
	DIFFUSE_LIGHT += k * ATTENUATION * LIGHT_COLOR / PI;
}
"""
const BEARD_FN := """
float hs(float x) { return fract(sin(x * 127.1) * 43758.5); }
float strand(vec2 u, float n) {
	float x = u.x * n + sin(u.y * 9.0 + floor(u.x * n) * 1.7) * 0.22;
	float i = floor(x);
	float f = abs(fract(x) - 0.5) * 2.0;
	return (0.35 + 0.65 * hs(i)) * (1.0 - f * f);
}
"""
const BEARD_ALPHA := """
	float st = max(strand(UV, 34.0), strand(UV + vec2(0.37, 0.0), 57.0) * 0.9);
	ALBEDO *= 0.72 + 0.45 * st;
	float e = UV2.x;
	float a0 = smoothstep(0.0, fade, e + (st - 0.62) * fade * 0.9);
	ALPHA = dense * a0 * mix(0.55 + 0.45 * st, 1.0, smoothstep(fade * 0.6, fade * 1.6, e) * step(0.6, dense));
"""
const CAPE_SHADER := """
shader_type spatial;
render_mode cull_disabled, specular_disabled;
uniform vec4 tint : source_color = vec4(1.0);
uniform float emit_e = 0.0;
uniform float lean = 0.0;
uniform float push = 0.0;      // ruang untuk zirah di punggung dan pinggul
void vertex() {
	float t = UV.y;
	VERTEX.z -= push * smoothstep(0.03, 0.42, t);
	VERTEX.z -= t * t * (lean * 0.55 + 0.02 * sin(TIME * 2.6 + UV.x * 5.0)) ;
	VERTEX.y += t * t * lean * 0.16;
	VERTEX.x += t * 0.012 * sin(TIME * 2.1 + t * 5.0);
}
void fragment() {
	vec3 c = tint.rgb;
	float fold = 0.86 + 0.14 * sin(UV.x * 34.0);
	float trim = step(0.972, UV.y) + step(UV.x, 0.018) + step(0.982, UV.x);
	c = FRONT_FACING ? c * fold : c * 0.45;
	ALBEDO = mix(c, vec3(0.62, 0.44, 0.16), clamp(trim, 0.0, 1.0) * 0.85);
	ROUGHNESS = 1.0;
}
void light() {
	DIFFUSE_LIGHT += (0.04 + 0.32 * smoothstep(-0.15, 0.25, dot(NORMAL, LIGHT))) * ATTENUATION * LIGHT_COLOR / PI;
}
"""

static var _sh := {}

var cls := ""
var look: Dictionary = {}
var src: Skeleton3D
var src_scale := 1.0
var anim: AnimationPlayer
var avatar: Node3D
var sk: Skeleton3D
var face: MeshInstance3D
var head_at: BoneAttachment3D
var slot_r: Node3D
var slot_l: Node3D
var cape: MeshInstance3D
var _scale := 1.0
var _pairs: Array = []
var _parent: PackedInt32Array = []
var _rot: Array = []
var _hips := -1
var _src_hips := -1
var _feet: Array = []        # [tulang VRoid, y istirahat, tulang KayKit, y istirahat]
var _hand := [-1, -1]
var _slot_bone := [-1, -1]
var _hip_y := -1.0
var _sway: Array = []
var _gear_mats: Array = []
var _shape := {}
var _base_shape := {}
var _now := {}
var _blink := 2.0
var _lean := 0.0
var _last := Vector3.INF
var _built := ""
var hat: Node3D = null
## NPC/boss: pose dihitung lebih jarang bila jauh dari kamera.
var npc := false
var _skip := 0
var _acc := 0.0
var _calm := 1.0
var _cape_on := true
var _grip := 1.0

static func available() -> bool:
	return ResourceLoader.exists(DIR + "body_m.glb") and ResourceLoader.exists(DIR + "body_f.glb")

## Pengganti Chars.load_model untuk karakter pemain: kembaliannya sama {"root","anim","meshes"}.
static func build(cdata: Dictionary, cls_name: String, lk: Dictionary, height := 1.8) -> Dictionary:
	var d: Dictionary = Chars.load_model("res://assets/chars/%s.glb" % str(cdata["model"]), cdata["hide"], height)
	if d["root"] == null:
		return d
	if not available():
		if cls_name == "CLERIC":
			Chars.tint(d["meshes"], Color(1.15, 1.1, 1.0))
		Look.apply(d["root"], lk, cls_name)
		return d
	var root: Node3D = d["root"]
	var rig: Node3D = load("res://scripts/vroid.gd").new()
	rig.name = "VroidRig"
	root.add_child(rig)
	root.set_meta("vroid", rig)
	rig.call("_attach", root, d["anim"], cls_name)
	d["meshes"] = []        # badan KayKit sudah dilepas; warna diatur lewat tampilan
	rig.call("apply_look", lk)
	return d

static func of(m) -> Node3D:
	if m is Node3D and is_instance_valid(m) and (m as Node3D).has_meta("vroid"):
		return (m as Node3D).get_meta("vroid")
	return null

func _attach(root: Node3D, ap: AnimationPlayer, cls_name: String) -> void:
	process_priority = 50        # setelah AnimationPlayer
	cls = cls_name
	anim = ap
	for n in root.find_children("*", "Skeleton3D", true, false):
		src = n
		break
	src_scale = (root.get_child(0) as Node3D).scale.x
	slot_r = Node3D.new()
	slot_r.name = "SlotR"
	slot_l = Node3D.new()
	slot_l.name = "SlotL"
	add_child(slot_r)
	add_child(slot_l)
	for n in root.find_children("*", "MeshInstance3D", true, false):
		var nm := str(n.name)
		var drop := false
		for p in DROP:
			if nm.ends_with(p):
				drop = true
		if drop:
			n.get_parent().remove_child(n)
			n.free()
	for n in root.find_children("*_Hat", "MeshInstance3D", true, false):
		hat = n
		hat.get_parent().remove_child(hat)
		hat.owner = null
	for n in root.find_children("*", "BoneAttachment3D", true, false):
		var b := str((n as BoneAttachment3D).bone_name)
		var to: Node3D = slot_r if b == "handslot.r" else slot_l if b == "handslot.l" else null
		if to == null:
			continue
		for c in n.get_children():
			if c is Node3D:
				var t := (c as Node3D).transform
				n.remove_child(c)
				c.owner = null
				to.add_child(c)
				if str(c.name).begins_with("Spellbook"):
					t.basis = t.basis.scaled(Vector3.ONE * 0.62)
					t.origin *= 0.5
				(c as Node3D).transform = t
				if c is MeshInstance3D:
					if Weapons.FORMS.has(str(c.name)):
						_arms.append(c)
						_forge(c, "", "COMMON")
					else:
						_slim_handle(c)
	_src_hips = src.find_bone("hips")
	_slot_bone = [src.find_bone("handslot.r"), src.find_bone("handslot.l")]

## Senjata yang dipakai: mesh KayKit diganti model Weapons (bentuk dari id barang, logam dari kelangkaan).
var _arms: Array = []
var _bow: Node3D = null
const ARM_UNIT := 0.53     # skala slot tangan terhadap meter

func _forge(mi: MeshInstance3D, id: String, rarity: String, icon := "") -> void:
	var nm := str(mi.name)
	var key := id + "|" + rarity + "|" + icon
	if mi.get_meta("forge", "") == key:
		return
	var form := Weapons.form_of(nm, id, icon)
	var length: float = Weapons.SigArms.LEN[form] * (1.25 if form in ["Sig_Weaver", "Sig_Nightfall"] else 1.0) if form.begins_with("Sig_") else float(Weapons.FORMS[nm][1])
	var mesh := Weapons.baked(form, Weapons.theme_of(id, rarity) if id != "" else "STEEL", length / ARM_UNIT)
	if mesh == null:
		_slim_handle(mi)
		return
	mi.set_meta("forge", key)
	mi.remove_meta("orig_mats") if mi.has_meta("orig_mats") else null
	for i in mi.get_surface_override_material_count():
		mi.set_surface_override_material(i, null)
	mi.mesh = mesh
	if nm == "2H_Crossbow":
		# busur dipegang tangan kiri, tegak menghadap ke depan (diatur di _retarget)
		if mi.get_parent() != slot_l:
			mi.get_parent().remove_child(mi)
			slot_l.add_child(mi)
		mi.transform = Transform3D(Basis(Vector3.UP, 0.0 if form == "Sig_Chrono" else PI * 0.5), Vector3.ZERO)
		_bow = mi
	elif nm.contains("Shield"):
		mi.transform = Transform3D(Basis.IDENTITY, Vector3(0, 0, 0.10 / ARM_UNIT))
	else:
		mi.transform = Transform3D.IDENTITY
	mi.set_meta("low", float(SIG_LOW.get(form, 0.0)))

## Pedang khas: titik asalnya di pelindung, bukan di ujung bawah gagang seperti pedang besar lain.
const SIG_LOW := {"Sig_Abyssal": 0.27 / ARM_UNIT}

## Dipanggil saat perlengkapan berubah: {"WEAPON": [id, kelangkaan], "SHIELD": [...]}.
func set_arms(eq: Dictionary) -> void:
	for a in _arms:
		if not is_instance_valid(a):
			continue
		var e: Array = eq.get("SHIELD" if str(a.name).contains("Shield") else "WEAPON", ["", "COMMON"])
		_forge(a, str(e[0]), str(e[1]))

## Isi kedua tangan mengikuti senjata yang dipakai (arms.gd): simpul yang belum ada dibuat, yang lain disembunyikan.
## Dipanggil dua kali: sebelum pewarnaan (membuat) dan sesudahnya (menampilkan).
const Arms = preload("res://scripts/arms.gd")
const Aura = preload("res://scripts/aura.gd")
var _quiver: Node3D = null

func hold(gl: Dictionary, hidden: Array) -> void:
	var st := Arms.style_of(gl)
	if st == "":
		return
	var s: Dictionary = Arms.STYLE[st]
	var want := {}
	var w := [str(gl.get("id:WEAPON", "")), str(gl.get("WEAPON", "COMMON")), str(gl.get("icon:WEAPON", ""))]
	var o := [str(gl.get("id:SHIELD", "")), str(gl.get("SHIELD", "COMMON")), str(gl.get("icon:SHIELD", ""))]
	if str(s["r"]) != "":
		want[str(s["r"])] = [slot_r] + w
	if str(s["l"]) != "":
		want[str(s["l"])] = [slot_l] + (o if st == "DUAL" else w)
	elif gl.has("SHIELD"):
		var on := Arms.off_node(o[2])
		if on != "" and not (hidden.has("SHIELD") and on == "Round_Shield"):
			want[on] = [slot_l] + o
	for nm in want:
		var e: Array = want[nm]
		var mi: MeshInstance3D = null
		for sl in [slot_r, slot_l]:
			for c in sl.get_children():
				if str(c.name) == nm and c is MeshInstance3D:
					mi = c
		if mi == null:
			mi = MeshInstance3D.new()
			mi.name = nm
			(e[0] as Node3D).add_child(mi)
			_arms.append(mi)
		_forge(mi, e[1], e[2], e[3])
		Aura.put(mi, int(gl.get("plus:SHIELD" if e[1] == o[0] and o[0] != "" else "plus:WEAPON", 0)), Weapons.form_of(nm, e[1], e[3]))
	for sl in [slot_r, slot_l]:
		for c in sl.get_children():
			if c is Node3D:
				(c as Node3D).visible = want.has(str(c.name))
	_two_handed = st in Arms.TWO
	# tabung panah menempel di punggung
	var q: bool = gl.has("SHIELD") and o[2] == "eq_quiver"
	if q and _quiver == null:
		var at := BoneAttachment3D.new()
		at.bone_name = "J_Bip_C_UpperChest"
		sk.add_child(at)
		_quiver = MeshInstance3D.new()
		_quiver.name = "Quiver"
		at.add_child(_quiver)
	if _quiver:
		_quiver.visible = q
		if q:
			(_quiver as MeshInstance3D).mesh = Weapons.baked("Quiver0", Weapons.theme_of(o[0], o[1]), 0.62)
			_quiver.transform = Transform3D(Basis(Vector3(0, 0, 1), -0.42), Vector3(-0.06, 0.02, -0.175 - (0.035 if cape and cape.visible else 0.0)))
var _two_handed := false
var show_arms := false      # jendela karakter dan potret

## Gagang senjata KayKit dibuat untuk tangan kartun: terlalu tebal, dan gagang pedang besar terlalu pendek untuk
## dua tangan. Vertex gagang dirampingkan; gagang pedang besar dipanjangkan ke atas (animasi KayKit menaruh
## tangan kanan di ujung bawah dan tangan kiri di dekat pelindung).
## nama: [batas atas gagang, jari-jari gagang maks, batas pommel, skala tebal, tambahan panjang]
const HANDLE := {
	"2H_Sword": [0.13, 0.075, -0.12, 0.62, 0.42], "1H_Sword": [0.13, 0.075, -0.12, 0.66, 0.0], "1H_Sword_Offhand": [0.13, 0.075, -0.12, 0.66, 0.0],
	"2H_Axe": [0.46, 0.115, -9.0, 0.60, 0.12], "1H_Axe": [0.30, 0.10, -9.0, 0.62, 0.0], "1H_Axe_Offhand": [0.30, 0.10, -9.0, 0.62, 0.0],
	"2H_Staff": [0.60, 0.12, -9.0, 0.68, 0.0], "1H_Wand": [0.25, 0.09, -9.0, 0.70, 0.0], "Knife": [0.06, 0.08, -9.0, 0.70, 0.0], "Knife_Offhand": [0.06, 0.08, -9.0, 0.70, 0.0],
}
## letak tangan kiri di gagang (ruang senjata)
const LEFT_GRIP := {"2H_Sword": 0.27, "2H_Axe": 0.40, "2H_Hammer": 0.40, "2H_Staff": 0.40}
static var _slim := {}

func _slim_handle(mi: MeshInstance3D) -> void:
	var nm := str(mi.name)
	if not HANDLE.has(nm) or mi.mesh == null:
		return
	var key := "%s|%s" % [mi.mesh.resource_path, nm]
	if not _slim.has(key):
		var h: Array = HANDLE[nm]
		var out := ArrayMesh.new()
		for s in mi.mesh.get_surface_count():
			var arr := mi.mesh.surface_get_arrays(s)
			var v: PackedVector3Array = arr[Mesh.ARRAY_VERTEX]
			for i in v.size():
				var q := v[i]
				var pommel := q.y < float(h[2])
				if q.y <= float(h[0]) and (pommel or Vector2(q.x, q.z).length() <= float(h[1])):
					q.x *= float(h[3])
					q.z *= float(h[3])
				# bagian di atas genggaman kanan memanjang, bilah sedikit dipendekkan
				var ext := float(h[4])
				if ext > 0.0 and q.y > 0.0:
					var top := 0.10 if nm == "2H_Sword" else 0.45
					q.y = q.y + ext * minf(q.y / top, 1.0) - maxf(q.y - 0.6, 0.0) * 0.14
				v[i] = q
			arr[Mesh.ARRAY_VERTEX] = v
			out.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
			out.surface_set_material(s, mi.mesh.surface_get_material(s))
		_slim[key] = out
	mi.mesh = _slim[key]

static func _shader(kind: String) -> Shader:
	if not _sh.has(kind):
		var s := Shader.new()
		match kind:
			"cape":
				s.code = CAPE_SHADER
			"hide":
				s.code = "shader_type spatial;\nrender_mode unshaded, shadows_disabled;\nvoid vertex() { VERTEX = vec3(0.0); }\nvoid fragment() { discard; }"
			"blend":
				s.code = SHADER % [", depth_draw_never, shadows_disabled", "ALPHA = a.a;"]
			"beard":
				s.code = (SHADER % [", depth_draw_always, shadows_disabled", BEARD_ALPHA]).replace("uniform float helm = 0.0;", "uniform float helm = 0.0;\nuniform float dense = 0.9;\nuniform float fade = 4.0;" + BEARD_FN)
			"cut":
				s.code = SHADER % ["", "ALPHA = a.a; ALPHA_SCISSOR_THRESHOLD = 0.45;"]
			_:
				s.code = SHADER % ["", ""]
		_sh[kind] = s
	return _sh[kind]

func _mat(base: Material, kind: String, mode: int, paint: Color, flat_l := 0.0) -> ShaderMaterial:
	var m := ShaderMaterial.new()
	m.shader = _shader(kind)
	if base is BaseMaterial3D:
		m.set_shader_parameter("albedo_tex", (base as BaseMaterial3D).albedo_texture)
	m.set_shader_parameter("mode", mode)
	m.set_shader_parameter("paint", paint)
	m.set_shader_parameter("flat_light", flat_l)
	if kind == "blend":
		m.render_priority = 1
	return m

func _spawn(file: String) -> Node3D:
	if not ResourceLoader.exists(DIR + file):
		return null
	return (load(DIR + file) as PackedScene).instantiate()

## Pasang/ubah tampilan. Aman dipanggil berulang (editor 3D); badan dibuat ulang hanya bila perlu.
func apply_look(lk: Dictionary) -> void:
	look = lk
	var female := str(lk.get("gender", "MALE")) == "FEMALE"
	var robe := cls in ["MAGE", "CLERIC"]
	var body := "body_%s%s.glb" % ["f" if female else "m", "_robe" if robe else ""]
	var race := str(lk.get("race", "HUMAN"))
	if body != _built:
		_make_avatar(body)
	_set_body(str(lk.get("body", "IDEAL")), female)
	var tall: float = float(HEIGHT["FEMALE" if female else "MALE"]) * float(RACE_H.get(race, 1.0)) * float(lk.get("tall", 1.0)) * float(BodyShape.TALL.get(str(lk.get("tallness", "MEDIUM")), 1.0))
	if lk.has("height"):
		tall = float(lk["height"])
	var rest_head := sk.get_bone_global_rest(sk.find_bone("J_Bip_C_Head")).origin.y
	_scale = tall / (rest_head + 0.22)
	avatar.scale = Vector3.ONE * _scale
	_hip_y = -1.0
	# senjata mengikuti tinggi tubuh (boss memakai skala model asal)
	_grip = clampf(tall / 1.75, 0.85, 1.05) if not lk.has("height") else 1.0
	var skin := Look.col(lk.get("skin", ""), Color(1, 0.89, 0.81)).srgb_to_linear()
	var ref := Color(1.0, 0.89, 0.81).srgb_to_linear()
	# pangkat < 1: kulit gelap tetap hangat, bayangan tekstur tidak menjadi hitam
	var skin_t := Vector3(pow(skin.r / ref.r, 0.55), pow(skin.g / ref.g, 0.55), pow(skin.b / ref.b, 0.55))
	_skin_t = skin_t
	var hair := Look.col(lk.get("hair", ""), Color(0.11, 0.11, 0.13))
	var eye := Look.col(lk.get("eye", ""), Color(0.18, 0.48, 0.88))
	var outfit := Look.col(lk.get("outfit", ""), Color(0.13, 0.15, 0.18))
	_gear_mats.clear()
	for mi in avatar.find_children("*", "MeshInstance3D", true, false):
		for i in (mi as MeshInstance3D).mesh.get_surface_count():
			var base := (mi as MeshInstance3D).mesh.surface_get_material(i)
			if base == null:
				continue
			var m: ShaderMaterial = null
			match str(base.resource_name):
				"FaceSkin":
					m = _mat(base, "solid", 0, Color.WHITE, 0.55)        # sama dengan BodySkin: wajah dan badan satu warna
					m.set_shader_parameter("tint", skin_t)
				"BodySkin":
					if base is BaseMaterial3D:
						_skin_tex = (base as BaseMaterial3D).albedo_texture
					m = _mat(base, "solid", 4, Color.WHITE, 0.55)
					m.set_shader_parameter("tint", skin_t)
				"Mouth", "White":
					m = _mat(base, "solid", 0, Color.WHITE, 1.0)
				"Iris":
					m = _mat(base, "cut", 1, eye, 1.0)
				"Highlight":
					m = _mat(base, "blend", 0, Color.WHITE, 1.0)
					m.render_priority = 2
				"Brow":
					m = _mat(base, "blend", 0, Color.WHITE, 1.0)
					var hb := hair.darkened(0.45).srgb_to_linear()
					m.set_shader_parameter("tint", Vector3(hb.r, hb.g, hb.b))
				"Lash", "Line":
					m = _mat(base, "blend", 0, Color.WHITE, 1.0)
					m.set_shader_parameter("tint", Vector3(0.020, 0.008, 0.010))
				"Tops":
					m = _mat(base, "cut", 3 if robe else 2, outfit.lightened(0.06))
					_gear_mats.append(m)
				"Bottoms":
					m = _mat(base, "cut", 0, Color.WHITE)
				"Shoes":
					m = _mat(base, "cut", 0, Color.WHITE)
				"HairBack":
					m = _mat(base, "cut", 1, hair)
			if m:
				(mi as MeshInstance3D).set_surface_override_material(i, m)
	_dress(lk, outfit, female)
	_make_hair(str(lk.get("style", "SHORT")), hair, race)
	_race_parts(race, female, hair, skin_t)
	if cape:
		var bm := StandardMaterial3D.new()
		bm.albedo_color = outfit.lightened(0.10)
		cape.set_meta("look_base", bm)
		(cape.get_meta("look_mat") as ShaderMaterial).set_shader_parameter("tint", bm.albedo_color)
	_base_shape.clear()
	for part in [EYES.get(str(lk.get("eyeStyle", "ROUND")), {}), EXPR.get(str(lk.get("expression", "NEUTRAL")), {}), FACES.get(str(lk.get("face", "OVAL")), {})]:
		for k in part:
			_base_shape[k] = float(_base_shape.get(k, 0.0)) + float(part[k])
	var puff: float = BodyShape.EXTRA.get(body_type, [0.0, 0.0, 0.0])[2]
	if puff != 0.0:
		var fk := "SAO_FaceRound" if puff > 0.0 else "SAO_FaceSlim"
		_base_shape[fk] = clampf(float(_base_shape.get(fk, 0.0)) + absf(puff), 0.0, 1.3)
	_now = _base_shape.duplicate()
	_make_beard(str(lk.get("beard", "NONE")) if not female else "NONE", hair)
	_push_shapes(0.0)
	_retarget()
	if not _gear_args.is_empty() and (not _armor_sig.ends_with("|" + body_type) or not _costume.is_empty()):
		callv("set_gear", _gear_args)      # zirah dan model realistis mengikuti tampilan baru

const Outfit = preload("res://scripts/outfit.gd")
var _clothes: Array = []
var _skirt_mat: ShaderMaterial = null

## Model pakaian dasar (outfit.gd). Atasan dan bawahan bawaan disembunyikan, bentuknya tetap ada untuk memotong zirah.
func _dress(lk: Dictionary, outfit: Color, female: bool) -> void:
	for n in _clothes:
		if is_instance_valid(n):
			n.free()
	_clothes.clear()
	_skirt_mat = null
	var top := str(lk.get("top", "DEFAULT"))
	var bottom := str(lk.get("bottom", "DEFAULT"))
	if not female and bottom in Outfit.SKIRTS:
		bottom = "TROUSERS"
	if top == "DEFAULT" and bottom == "DEFAULT":
		return
	var body: MeshInstance3D = null
	for n in avatar.find_children("Body", "MeshInstance3D", true, false):
		body = n
	if body == null:
		return
	var has_bottoms := false
	for i in body.mesh.get_surface_count():
		has_bottoms = has_bottoms or str(body.mesh.surface_get_material(i).resource_name) == "Bottoms"
	# gaun bawaan tidak punya bawahan terpisah: atasan saja butuh pasangan, begitu juga sebaliknya
	if bottom == "DEFAULT" and not has_bottoms:
		bottom = "SKIRT" if female else "TROUSERS"
	if top == "DEFAULT" and not has_bottoms:
		top = "LONG"
	var no_top := top != "DEFAULT" or bottom in ["DRESS", "LONG_DRESS"]
	var gone := ShaderMaterial.new()
	gone.shader = _shader("hide")
	for i in body.mesh.get_surface_count():
		var nm := str(body.mesh.surface_get_material(i).resource_name)
		if nm == "Tops" and no_top or nm == "Bottoms" and bottom != "DEFAULT":
			body.set_surface_override_material(i, gone)
		elif nm == "BodySkin" and no_top:
			(body.get_surface_override_material(i) as ShaderMaterial).set_shader_parameter("mode", 5)
	var c2 := Look.col(lk.get("bottomCol", ""), outfit.darkened(0.35) if outfit.get_luminance() > 0.22 else Color("3a4152"))
	_clothes = Outfit.make(_built + "|" + body_type, sk, body, top, bottom, outfit.lightened(0.06), c2)
	for c in _clothes:
		if c.name == "Cloth_Skirt":
			_skirt_mat = c.material_override
	if no_top:
		_gear_mats.append(_clothes[0].material_override)

var body_type := "IDEAL"
var hip_add := 0.0          # tambahan lebar pinggul untuk sabuk zirah
var _girth := 0.0           # lengan menjauh dari badan yang besar

## Ganti bentuk badan: mesh Body diganti hasil BodyShape, bahu dilebarkan.
func _set_body(type: String, female: bool) -> void:
	if not BodyShape.TYPES.has(type):
		type = "IDEAL"
	body_type = type
	for n in avatar.find_children("Body", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		if not mi.has_meta("orig"):
			mi.set_meta("orig", mi.mesh)
		if mi.has_meta("full"):
			mi.remove_meta("full")
		mi.mesh = BodyShape.reshape(_built, mi.get_meta("orig"), sk, type, female)
	var ex: Array = BodyShape.EXTRA.get(type, [0.0, 0.0, 0.0])
	_girth = ex[1]
	var a := BodyShape.amounts(type, female)
	hip_add = maxf(a[3] * 0.9 + a[1] * 0.25, 0.0) if not a.is_empty() else 0.0
	_wide = float(ex[0]) * (0.6 if female else 1.0)
	_set_shoulders()
	if cape:
		cape.position.z = -(maxf(a[0], a[1]) * 0.6) if not a.is_empty() else 0.0

var _wide := 0.0           # bahu lebih lebar menurut bentuk badan
func _set_shoulders() -> void:
	if not _costume.is_empty():
		return                # letak sendi ditentukan kostum
	for sd in [["J_Bip_L_UpperArm", 1.0], ["J_Bip_R_UpperArm", -1.0]]:
		var b := sk.find_bone(sd[0])
		sk.set_bone_pose_position(b, sk.get_bone_rest(b).origin + Vector3(sd[1] * _wide, 0, 0))

func _make_beard(kind: String, hair: Color) -> void:
	if kind == "NONE" or face == null or not BodyShape.BEARDS.has(kind):
		return
	var sh := {}
	for k in ["SAO_FaceRound", "SAO_FaceSlim"]:
		if _base_shape.has(k):
			sh[k] = _base_shape[k]
	# tekstur helai dan warna sama dengan rambut kepala; tepinya menipis seperti ujung bulu
	var m := _mat(null, "beard", 1, hair.darkened(0.45) if kind == "STUBBLE" else hair, 0.2)
	m.set_shader_parameter("albedo_tex", load(DIR + "hair_shoulder_Hair.png"))
	m.set_shader_parameter("dense", {"STUBBLE": 0.50, "MUSTACHE": 0.90, "GOATEE": 0.88}.get(kind, 0.94))
	m.set_shader_parameter("fade", {"STUBBLE": 9.0, "MUSTACHE": 2.2, "GOATEE": 3.0}.get(kind, 5.0))
	var mi := MeshInstance3D.new()
	mi.name = "Sao_Beard"
	mi.mesh = BodyShape.beard(_built, face, sk.get_bone_global_rest(sk.find_bone("J_Bip_C_Head")), kind, sh, _shape)
	mi.material_override = m
	head_at.add_child(mi)

func _make_avatar(body: String) -> void:
	if avatar:
		if hat and hat.get_parent():
			hat.get_parent().remove_child(hat)
		remove_child(avatar)
		avatar.free()
	_built = body
	_armor = {}
	_armor_sig = ""
	_costume = {}
	_costume_sig = ""
	avatar = _spawn(body)
	if avatar == null:
		avatar = _spawn("body_m.glb")
	add_child(avatar)
	for n in avatar.find_children("*", "Skeleton3D", true, false):
		sk = n
	_shape.clear()
	for n in avatar.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		mi.extra_cull_margin = 1.0
		if mi.mesh.get_blend_shape_count() > 0:
			face = mi
			for i in mi.mesh.get_blend_shape_count():
				_shape[str((mi.mesh as ArrayMesh).get_blend_shape_name(i))] = i
	_pairs.clear()
	_parent.clear()
	_rot.clear()
	for m in MAP:
		var b := sk.find_bone(m[0])
		var a := src.find_bone(m[1])
		var c := src.find_bone(m[2])
		_pairs.append([b, a, src.get_bone_global_rest(a).basis.get_rotation_quaternion().inverse(),
			c, src.get_bone_global_rest(c).basis.get_rotation_quaternion().inverse(), float(m[3])])
		var p := -1
		for k in _pairs.size() - 1:
			if _pairs[k][0] == sk.get_bone_parent(b):
				p = k
		_parent.append(p)
		_rot.append(Quaternion.IDENTITY)
	_hips = sk.find_bone("J_Bip_C_Hips")
	_hand = [sk.find_bone("J_Bip_R_Hand"), sk.find_bone("J_Bip_L_Hand")]
	_feet.clear()
	for f in [["J_Bip_L_Foot", "foot.l"], ["J_Bip_R_Foot", "foot.r"], ["J_Bip_L_ToeBase", "toes.l"], ["J_Bip_R_ToeBase", "toes.r"]]:
		var vb := sk.find_bone(f[0])
		var sb := src.find_bone(f[1])
		_feet.append([vb, sk.get_bone_global_rest(vb).origin.y, sb, src.get_bone_global_rest(sb).origin.y])
	if hat:
		# topi penyihir: diperkecil dari kepala besar KayKit ke ukuran kepala VRoid
		var ha := BoneAttachment3D.new()
		ha.name = "HatAt"
		ha.bone_name = "J_Bip_C_Head"
		sk.add_child(ha)
		ha.add_child(hat)
		# bibir topi duduk di dahi, sedikit di atas telinga, dan turun di belakang seperti caping; kepala masuk ke dalam kerucut
		hat.transform = Transform3D(Basis(Vector3(1, 0, 0), -0.20).scaled(Vector3.ONE * 0.285), Vector3(0, HAT_Y, -0.018))
	head_at = BoneAttachment3D.new()
	head_at.name = "HeadAt"
	head_at.bone_name = "J_Bip_C_Head"
	sk.add_child(head_at)
	_make_cape()

func _make_cape() -> void:
	var at := BoneAttachment3D.new()
	at.name = "CapeAt"
	at.bone_name = "J_Bip_C_UpperChest"
	sk.add_child(at)
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var nx := 12
	var ny := 14
	var chest := sk.get_bone_global_rest(sk.find_bone("J_Bip_C_UpperChest")).origin.y
	var top := sk.get_bone_global_rest(sk.find_bone("J_Bip_L_UpperArm")).origin.y - chest + 0.045
	var shoulder := absf(sk.get_bone_global_rest(sk.find_bone("J_Bip_L_UpperArm")).origin.x) * 0.98
	var ln := chest + top - 0.24
	for j in ny + 1:
		for i in nx + 1:
			var u := float(i) / nx
			var t := float(j) / ny
			var a := (u - 0.5) * 2.0
			var half := lerpf(shoulder, shoulder + 0.13, pow(t, 0.8))
			var z := -0.105 - 0.045 * sin(minf(t * 3.0, 1.0) * PI * 0.5) - 0.09 * t + absf(a) * absf(a) * lerpf(0.10, 0.10, t)
			st.set_uv(Vector2(u, t))
			st.add_vertex(Vector3(a * half, top - t * ln - a * a * 0.035 * (1.0 - t), z + 0.012 * sin(u * 34.0) * t))
	for j in ny:
		for i in nx:
			var k := j * (nx + 1) + i
			for q in [k, k + nx + 1, k + 1, k + 1, k + nx + 1, k + nx + 2]:
				st.add_index(q)
	st.generate_normals()
	cape = MeshInstance3D.new()
	cape.name = "Sao_Cape"
	cape.mesh = st.commit()
	cape.extra_cull_margin = 1.0
	var m := ShaderMaterial.new()
	m.shader = _shader("cape")
	cape.material_override = m
	cape.set_meta("look_mat", m)
	cape.set_meta("look_base", StandardMaterial3D.new())
	cape.visible = _cape_on
	at.add_child(cape)

func _make_hair(style: String, hair: Color, race: String) -> void:
	var female := str(look.get("gender", "MALE")) == "FEMALE"
	if not female and style == "TWIN_TAILS":
		style = "PONYTAIL"        # gaya dan aksesori khusus perempuan
	for c in head_at.get_children():
		head_at.remove_child(c)
		c.free()
	_sway.clear()
	_hair.clear()
	var files := ["hair_%s.glb" % style.to_lower()]
	if race == "BEASTKIN":
		files.append("ears_cat.glb")
	for f in files:
		var h := _spawn(f)
		if h == null:
			h = _spawn("hair_short.glb")
		if h == null:
			continue
		head_at.add_child(h)
		_hair.append(h)
		for mi in h.find_children("*", "MeshInstance3D", true, false):
			for i in (mi as MeshInstance3D).mesh.get_surface_count():
				var base := (mi as MeshInstance3D).mesh.surface_get_material(i)
				if str(base.resource_name) == "Tie":
					continue
				if str(base.resource_name) == "HairClip" and not female:
					var none := _mat(base, "blend", 0, Color.WHITE)
					none.shader = _shader("hide")
					(mi as MeshInstance3D).set_surface_override_material(i, none)
					continue
				var m := _mat(base, "cut", 1, hair, 0.15)
				m.set_shader_parameter("sway", 1.0)
				m.set_shader_parameter("helm", _helm)
				m.set_shader_parameter("brim", 1.0 if hat else 0.0)
				_sway.append(m)
				(mi as MeshInstance3D).set_surface_override_material(i, m)
	_show_hair()

func _piece(mesh: Mesh, mat: Material, pos: Vector3, rot := Vector3.ZERO, scl := Vector3.ONE) -> void:
	Look._piece(head_at, mesh, mat, pos, rot, scl)

func _race_parts(race: String, female: bool, hair: Color, skin_t: Vector3) -> void:
	match race:
		"ELF":
			var sm := _mat(null, "solid", 0, Color.WHITE, 0.4)
			sm.set_shader_parameter("tint", Vector3(skin_t.x * 0.93, skin_t.y * 0.74, skin_t.z * 0.64))
			for sd in [-1.0, 1.0]:
				_piece(Look._cone(0.027, 0.115), sm, Vector3(sd * 0.138, 0.072, -0.030), Vector3(-0.45, 0, -sd * 0.98), Vector3(1, 1, 0.42))
		"DEMON":
			var hm := Look._mat(Color(0.16, 0.10, 0.12), 0.4)
			for sd in [-1.0, 1.0]:
				_piece(Look._cone(0.022, 0.10), hm, Vector3(sd * 0.062, 0.250, 0.055), Vector3(0.25, 0, -sd * 0.50))
				_piece(Look._cone(0.015, 0.08), hm, Vector3(sd * 0.093, 0.305, 0.052), Vector3(-0.45, 0, -sd * 0.12))
		"DWARF":
			if not female:
				var bm := _mat(null, "solid", 0, Color.WHITE, 0.3)
				var hl := hair.srgb_to_linear()
				bm.set_shader_parameter("tint", Vector3(hl.r, hl.g, hl.b) * 0.85)
				for k in 5:
					var a := (k - 2) * 0.5
					_piece(Look._cone(0.026, 0.13 - absf(a) * 0.035), bm, Vector3(sin(a) * 0.056, -0.098 + absf(a) * 0.034, 0.018 + cos(a) * 0.062), Vector3(PI + 0.10, 0, a * 0.30))
		"ANGEL":
			var halo := TorusMesh.new()
			halo.inner_radius = 0.085
			halo.outer_radius = 0.102
			_piece(halo, Look._mat(Color(1.0, 0.9, 0.5), 0.3, 2.0), Vector3(0, 0.315, -0.01), Vector3(-0.15, 0, 0))

func head_height() -> float:
	return (sk.get_bone_global_rest(sk.find_bone("J_Bip_C_Head")).origin.y + 0.01) * _scale

func show_cape(on: bool) -> void:
	_cape_on = on
	if cape:
		cape.visible = on

## Zirah yang dipakai: look {slot: kelangkaan}, hidden = bagian yang disembunyikan pemain.
var _skin_t := Vector3.ONE
var _skin_tex: Texture2D = null
var _armor := {}
var _armor_sig := ""
var _gear_args: Array = []
func set_gear(gl: Dictionary, hidden: Array, style := "") -> void:
	_gear_args = [gl, hidden, style]
	var sig := "%s|%s|%s|%s" % [gl, _built, style, body_type]
	if sig != _armor_sig:
		_armor_sig = sig
		for p in _armor:
			for n in _armor[p]:
				if is_instance_valid(n):
					n.queue_free()
		_armor = Armor.make(self, sk, _built + "|" + body_type, gl, style if style != "" else cls)
	_tuck_in(gl.has("BOOTS") and not hidden.has("BOOTS"))
	_arm_out = 0.0
	var push := 0.0
	if gl.has("ARMOR") and not hidden.has("ARMOR"):
		var w := Armor.Plates.weight_of("ARMOR", str(gl.get("id:ARMOR", "")), str(gl.get("icon:ARMOR", "")), style if style != "" else cls)
		_arm_out = {"HEAVY": 0.07, "MEDIUM": 0.06, "LIGHT": 0.04, "ROBE": 0.05}[w] + ({"HEAVY": 0.0, "MEDIUM": 0.05, "LIGHT": 0.03, "ROBE": 0.20}[w] if _built.contains("body_f") else 0.0)
		push = {"HEAVY": 0.085, "MEDIUM": 0.065, "LIGHT": 0.060, "ROBE": 0.060}[w]
	if cape:
		(cape.get_meta("look_mat") as ShaderMaterial).set_shader_parameter("push", push)
	var helm_on := false
	for p in _armor:
		var on := not hidden.has(p)
		for n in _armor[p]:
			(n as Node3D).visible = on
		if p == "HEAD" and on and not (_armor[p] as Array).is_empty():
			helm_on = true
	_helm = 0.0
	if helm_on:
		_helm = {"sallet": 0.10, "hood": 0.085, "tiara": 0.0}.get(Armor.helm_of(style if style != "" else cls, str(gl.get("id:HEAD", ""))), 0.115)
	if hat and gl.has("HEAD") and not hidden.has("HEAD"):
		_helm = HAT_Y + 0.02
	_wear(gl.get("costume", {}))
	if not _costume.is_empty():
		_helm = 0.0
		helm_on = false
		_arm_out = float(Costume.LIST[str(_costume["id"])]["arm"])
	_helmet = helm_on and _helm > 0.0 and not hat
	_show_hair()
	for m in _sway:
		(m as ShaderMaterial).set_shader_parameter("brim", 1.0 if hat else 0.0)
		(m as ShaderMaterial).set_shader_parameter("helm", _helm)

## Model utuh (costume.gd): semua bagian VRoid disembunyikan lewat layer, jadi sakelar lain tetap bekerja.
const Costume = preload("res://scripts/costume.gd")
var _costume := {}
var _costume_sig := ""
func _wear(c: Dictionary) -> void:
	var id := str(c.get("id", ""))
	# tidak pernah silang jenis kelamin, apa pun yang tersimpan
	if id != "" and (not Costume.has(id) or Costume.LIST[id]["sex"] != ("FEMALE" if str(look.get("gender", "MALE")) == "FEMALE" else "MALE")):
		id = ""
	var sig := "" if id == "" else "%s|%s|%s" % [id, _built, [look.get("race"), look.get("real"), look.get("hair"), look.get("skin"), look.get("eye"), look.get("face"), look.get("eyeStyle"), look.get("expression")]]
	if sig != _costume_sig:
		_costume_sig = sig
		for n in _costume.get("nodes", []):
			if is_instance_valid(n):
				(n as Node).get_parent().remove_child(n)
				(n as Node).free()
		_costume = {}
		for i in sk.get_bone_count():
			sk.set_bone_pose_position(i, sk.get_bone_rest(i).origin)
		_set_shoulders()
		if id != "":
			_costume = Costume.put(sk, id, look)
			if not _costume.is_empty():
				_costume["id"] = id
	_feet_rest()
	var on := not _costume.is_empty()
	for n in avatar.find_children("*", "VisualInstance3D", true, false):
		var nm := str(n.name)
		if nm.begins_with("Costume_") or nm == "Quiver" or n.get_parent() == _quiver:
			continue
		(n as VisualInstance3D).layers = 0 if on else 1

func _feet_rest() -> void:
	var at: Dictionary = _costume.get("at", {})
	for f in _feet:
		f[1] = (at.get(sk.get_bone_name(f[0]), sk.get_bone_global_rest(f[0]).origin) as Vector3).y

## Rambut (dan telinga kucing) tidak terlihat selama helm dipakai; tiara dan topi penyihir tetap memperlihatkannya.
var _hair: Array = []
var _helmet := false
func _show_hair() -> void:
	for h in _hair:
		if is_instance_valid(h):
			(h as Node3D).visible = not _helmet


## Ujung celana masuk ke dalam sepatu zirah.
func _tuck_in(on: bool) -> void:
	var bt := str(look.get("bottom", "DEFAULT"))
	var pants: bool = bt == "TROUSERS" or bt.begins_with("LONG") or (bt == "DEFAULT" and not _built.contains("body_f"))
	for n in avatar.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		if not str(mi.name) in ["Body", "Cloth_Bottom", "Cloth_Under"] or not (mi.mesh is ArrayMesh):
			continue
		if on and not mi.has_meta("full"):
			mi.set_meta("full", mi.mesh)
			mi.mesh = Armor.Plates.tuck("%s|%s|%s|%s|%d" % [_built, body_type, mi.name, pants, mi.mesh.get_instance_id()], mi.mesh, sk, pants)
		elif not on and mi.has_meta("full"):
			mi.mesh = mi.get_meta("full")
			mi.remove_meta("full")

var _arm_out := 0.0         # zirah tebal: lengan santai sedikit lebih jauh dari pinggul
## Baju dasar saja: zirah, senjata, dan perisai tidak ditampilkan (editor tampilan).
func plain(on: bool) -> void:
	for p in _armor:
		for n in _armor[p]:
			if is_instance_valid(n):
				(n as Node3D).visible = not on and not (_gear_args.size() > 1 and (_gear_args[1] as Array).has(p))
	_helmet = _helmet and not on
	_show_hair()
	vanish = on
	sheath = 1.0 if on else 0.0
	sheath_goal = sheath

var _helm := 0.0
const HAT_Y := 0.095      # letak topi penyihir di atas tulang kepala (m)

## Warna kelangkaan zirah pada baju ("" = tanpa zirah).
func set_armor(col: Color) -> void:
	for m in _gear_mats:
		(m as ShaderMaterial).set_shader_parameter("gear", col)

# ---------------------------------------------------------------------------

func _process(delta: float) -> void:
	if sk == null or src == null or not is_visible_in_tree():
		return
	if npc:
		_acc += delta
		var cam := get_viewport().get_camera_3d()
		var every := 1
		if cam:
			var to := global_position - cam.global_position
			var dd := to.length()
			every = 1 if dd < 14.0 else 2 if dd < 26.0 else 4 if dd < 45.0 else 8
			if dd > 6.0 and to.dot(-cam.global_basis.z) < 0.0:
				every = 12       # di belakang kamera
		_skip += 1
		if _skip < every:
			return
		_skip = 0
		delta = _acc
		_acc = 0.0
	sheath = move_toward(sheath, 1.0 if stowed else sheath_goal, delta * (7.0 if not stowed and sheath_goal < sheath else 3.0))
	_retarget()
	if _skirt_mat:
		Outfit.legs(_skirt_mat, sk, maxf(hip_add, 0.0) * 0.5)
	# rambut & jubah tertinggal saat bergerak
	var p := global_position
	if _last != Vector3.INF and delta > 0.0:
		var v := (p - _last) / delta
		if v.length() < 40.0:
			var fwd := clampf(v.dot(global_basis.z.normalized()) / 7.0, -0.35, 1.25)
			_lean = lerpf(_lean, fwd, minf(delta * 6.0, 1.0))
	_last = p
	for m in _sway:
		(m as ShaderMaterial).set_shader_parameter("lean", _lean)
	if cape:
		(cape.get_meta("look_mat") as ShaderMaterial).set_shader_parameter("lean", _lean)
	for cm in _costume.get("mats", []):
		(cm as ShaderMaterial).set_shader_parameter("lean", _lean)
	_push_shapes(delta)

## Senjata di punggung: 0 = di tangan, 1 = di punggung. [stowed] = selalu disimpan (duduk di gondola).
## [vanish] = masuk Space Ring, jadi tidak terlihat sama sekali saat disimpan.
var sheath := 0.0
var sheath_goal := 0.0
var stowed := false
var vanish := false

func _item(slot: Node3D) -> Node3D:
	for c in slot.get_children():
		if c is Node3D and (c as Node3D).visible:
			return c
	return null

## Kotak batas mesh sebuah senjata, dalam ruang simpulnya sendiri.
static func _bounds(n: Node3D) -> AABB:
	var key := "bounds"
	if n is MeshInstance3D and (n as MeshInstance3D).mesh:
		key += "_" + str((n as MeshInstance3D).mesh.get_instance_id()).replace("-", "m")
	if n.has_meta(key):
		return n.get_meta(key)
	var bb := AABB()
	var first := true
	for m in [n] + n.find_children("*", "MeshInstance3D", true, false):
		if not (m is MeshInstance3D) or (m as MeshInstance3D).mesh == null:
			continue
		var t := Transform3D.IDENTITY
		var q: Node = m
		while q != n:
			t = (q as Node3D).transform * t
			q = q.get_parent()
		var b := t * (m as MeshInstance3D).get_aabb()
		bb = b if first else bb.merge(b)
		first = false
	n.set_meta(key, bb)
	return bb

## Pindahkan isi kedua tangan ke punggung, mengikuti dada. Pedang miring dengan gagang di bahu kanan, tongkat kepala di atas,
## perisai dan busur rata di punggung, buku dan orb di pinggang belakang.
func _stow() -> void:
	var ch := sk.get_bone_global_pose(sk.find_bone("J_Bip_C_UpperChest"))
	var cb := ch.basis.orthonormalized()
	var back := 0.150 + (0.045 if cape and cape.visible else 0.0) + (0.05 if _holding(slot_r) and _holding(slot_l) else 0.0)
	var k := smoothstep(0.0, 1.0, sheath)
	for slot in [slot_r, slot_l]:
		var it := _item(slot)
		if it == null:
			continue
		var nm := str(it.name)
		var bb := _bounds(it)
		var tc := it.transform
		var main_hand: bool = slot == slot_r
		var x: Basis
		var at := Vector3(0, -0.06, -back)
		var flat := nm.contains("Shield") or it == _bow
		if flat:
			# muka perisai menghadap ke belakang; busur sedikit miring
			x = Basis(Vector3(0, 0, 1), 0.45 if it == _bow else 0.0) * Basis(Vector3(-1, 0, 0), Vector3.UP, Vector3(0, 0, -1))
			at.z -= 0.0 if main_hand or not _holding(slot_r) else 0.055
			at.z += 0.05 if _holding(slot_r) and _holding(slot_l) else 0.0
		elif nm.contains("book") or nm.contains("Orb"):
			x = Basis(Vector3(-1, 0, 0), Vector3.UP, Vector3(0, 0, -1)) * tc.basis.orthonormalized().inverse()
			at = Vector3(0.10, -0.30, -back + 0.02)
		else:
			var up := nm.contains("Staff") or nm.contains("Wand")
			var tip := Vector3(-0.38, 0.92, 0) if up else (Vector3(0.52, -0.85, 0) if main_hand else Vector3(-0.52, -0.85, 0))
			tip = tip.normalized()
			var n := Vector3(0, 0, -1)
			var b := Basis(tip.cross(n), tip, n) if bb.size.z <= bb.size.x else Basis(n, tip, n.cross(tip))
			x = b * tc.basis.orthonormalized().inverse()
			at.z += 0.05 if _holding(slot_r) and _holding(slot_l) and main_hand else 0.0
		var ks: float = slot.scale.x
		var bs := (cb * x).orthonormalized().scaled(Vector3.ONE * ks)
		var goal := Transform3D(bs, ch.origin * _scale + cb * at * (_scale if _scale > 0.5 else 1.0) - bs * (tc * bb.get_center()))
		slot.transform = goal if k > 0.995 else (slot as Node3D).transform.interpolate_with(goal, k)

## Pose tambahan di atas animasi: tuck = meringkuk (roll/salto), astride = duduk mengangkang di tunggangan.
var tuck := 0.0
var astride := 0.0
var _two := 0.0
var _ride_act := 0.0      # 1 = penunggang sedang menyerang / bertahan: badan atas mengikuti animasi
const RIGHT := Vector3(1, 0, 0)

## Putaran global tujuan untuk tulang ke-i saat meringkuk / menunggang.
static func _pose_goal(i: int, ride: bool) -> Quaternion:
	var left := (i >= 6 and i <= 9) or (i >= 14 and i <= 17)
	var d := 1.0 if left else -1.0
	var x := func(a: float) -> Quaternion: return Quaternion(RIGHT, a)
	if ride:
		match i:
			0, 1, 2, 3: return x.call(0.05 + 0.03 * i)
			4, 5: return x.call(0.02)
			6, 10: return Quaternion.IDENTITY
			7, 11: return Quaternion(RIGHT * d, Vector3(d * 0.30, -0.86, 0.42).normalized())
			8, 12: return Quaternion(RIGHT * d, Vector3(-d * 0.22, -0.10, 0.97).normalized())
			9, 13: return Quaternion(RIGHT * d, Vector3(-d * 0.15, -0.20, 0.97).normalized())
			14, 18: return Quaternion(Vector3(0, 0, 1), d * 0.72) * (x.call(-0.95) as Quaternion)
			15, 19: return Quaternion(Vector3(0, 0, 1), d * 0.10) * (x.call(0.30) as Quaternion)
			_: return x.call(-0.12)
	match i:
		0: return x.call(0.35)
		1: return x.call(0.60)
		2: return x.call(0.85)
		3: return x.call(1.15)
		4: return x.call(1.60)
		5: return x.call(2.00)
		6, 10: return x.call(1.0)
		7, 11: return Quaternion(RIGHT * d, Vector3(d * 0.25, -0.55, 0.80).normalized())
		8, 12: return Quaternion(RIGHT * d, Vector3(-d * 0.55, -0.45, 0.70).normalized())
		9, 13: return Quaternion(RIGHT * d, Vector3(-d * 0.75, -0.40, 0.50).normalized())
		14, 18: return x.call(-1.95)
		15, 19: return x.call(0.85)
		_: return x.call(1.25)

## Melayang (pixie): badan tegak santai, tangan terbuka, satu lutut terlipat; condong ke depan saat melaju.
var floating := 0.0
var float_t := 0.0
var float_go := 0.0

func _float_goal(i: int) -> Quaternion:
	var left := (i >= 6 and i <= 9) or (i >= 14 and i <= 17)
	var d := 1.0 if left else -1.0
	var lag := 0.0 if left else 1.7
	var s := sin(float_t * 1.6 + lag)
	var s2 := sin(float_t * 1.6 + lag - 0.9)
	var x := func(a: float) -> Quaternion: return Quaternion(RIGHT, a)
	var g := float_go
	match i:
		0, 1, 2: return x.call(0.42 * g + 0.03 * s)
		3: return x.call(0.38 * g + 0.03 * s2)
		4, 5: return Quaternion(Vector3(0, 0, 1), 0.07 * sin(float_t * 0.7)) * (x.call(0.10 * g - 0.04) as Quaternion)
		6, 10: return x.call(0.3 * g)
		7, 11: return Quaternion(RIGHT * d, Vector3(d * (0.62 + 0.07 * s), -0.74, 0.16 - 0.75 * g).normalized())
		8, 12: return Quaternion(RIGHT * d, Vector3(d * (0.52 + 0.10 * s2), -0.50 + 0.10 * s2, 0.56 - 1.2 * g).normalized())
		9, 13: return Quaternion(RIGHT * d, Vector3(d * 0.85, -0.12 + 0.18 * s2, 0.40 - 0.9 * g).normalized())
		14: return x.call(-0.30 + 0.75 * g + 0.05 * s)
		15: return x.call(0.95 + 0.10 * s2)
		18: return x.call(0.08 + 0.55 * g + 0.05 * s)
		19: return x.call(0.36 + 0.45 * g + 0.08 * s2)
		16, 17: return x.call(1.45)
	return x.call(1.05 + 0.3 * g)

## Senjata diangkat lurus ke langit (Dark Requiem): 1 = penuh. Tangan berperisai tetap mengikuti animasi.
var lift := 0.0

func _lift_goal(i: int) -> Quaternion:
	var d := 1.0 if i < 10 else -1.0
	match i:
		0, 1: return Quaternion.IDENTITY
		2, 3: return Quaternion(RIGHT, -0.14)
		4, 5: return Quaternion(RIGHT, -0.32)
		6, 10: return Quaternion(Vector3(0, 0, 1), d * 0.25)
		7, 11: return Quaternion(RIGHT * d, Vector3(d * 0.10, 0.96, 0.22).normalized())
	return Quaternion(RIGHT * d, Vector3(-d * 0.20, 0.97, 0.10).normalized())

func _retarget() -> void:
	var now := str(anim.current_animation) if anim else ""
	var calm := 0.0 if now.contains("Attack") or now.contains("Shoot") or now.contains("Spell") or now.contains("Cheer") or now.contains("Block") or now.begins_with("2H") else 1.0
	_calm = calm if _hip_y < 0.0 else lerpf(_calm, calm, 0.18)
	var stand := 1.0 if now in ["Idle", "Idle_B", "Unarmed_Idle"] else 0.0
	_stand = stand if _hip_y < 0.0 else lerpf(_stand, stand, 0.16)
	_hip_y = 1.0
	calm = _calm
	_ride_act = move_toward(_ride_act, 1.0 if astride > 0.5 and (now.contains("Attack") or now.contains("Block") or now.contains("Spell") or now.contains("Shoot") or now.contains("Hit")) else 0.0, 0.14)
	var grip_r := _holding(slot_r) and sheath < 0.5
	var grip_l := _holding(slot_l) and sheath < 0.5
	_carry = show_arms and grip_r and astride < 0.1 and _heavy(_item(slot_r))
	for i in _pairs.size():
		var pr: Array = _pairs[i]
		var q: Quaternion = src.get_bone_global_pose(pr[1]).basis.get_rotation_quaternion() * (pr[2] as Quaternion)
		if float(pr[5]) > 0.0:
			q = q.slerp(src.get_bone_global_pose(pr[3]).basis.get_rotation_quaternion() * (pr[4] as Quaternion), float(pr[5]))
		if i in ARMS:
			q = _relax(i, q, calm)
		if _carry and i >= 11 and i <= 13:
			q = _carry_goal(i)
		if astride > 0.0:
			# tulang 0-1 pinggul, 2-5 dada dan kepala, 6-13 lengan, 14+ kaki
			var hold := 1.0 if i < 2 or i > 13 else 1.0 - _ride_act * (0.55 if i < 6 else 1.0)
			q = q.slerp(_pose_goal(i, true), astride * hold)
		if floating > 0.0:
			q = _float_goal(i)
		if lift > 0.0 and i < 14 and not (i >= 6 and i <= 9 and _shielded()):
			q = q.slerp(_lift_goal(i), lift)
		if tuck > 0.0:
			q = q.slerp(_pose_goal(i, false), tuck)
		_rot[i] = q
		var pq: Quaternion = _rot[_parent[i]] if _parent[i] >= 0 else Quaternion.IDENTITY
		sk.set_bone_pose_rotation(pr[0], (pq.inverse() * q).normalized())
	# pinggul: telapak kaki dijaga setinggi telapak model asal
	var rest: Vector3 = _costume["hips"] if _costume.has("hips") else sk.get_bone_rest(_hips).origin
	sk.set_bone_pose_position(_hips, rest)
	var sh := src.get_bone_global_pose(_src_hips).origin
	var sr := src.get_bone_global_rest(_src_hips).origin
	var fs := INF
	var fv := INF
	for f in _feet:
		fv = minf(fv, (sk.get_bone_global_pose(f[0]).origin.y - float(f[1])) * _scale)
		fs = minf(fs, (src.get_bone_global_pose(f[2]).origin.y - float(f[3])) * src_scale)
	var y := rest.y * _scale + fs - fv
	var cur := str(anim.current_animation) if anim else ""
	if cur.begins_with("Sit_Chair"):
		y = sh.y * src_scale + 0.07
	elif cur.begins_with("Sit_Floor"):
		y = 0.11 + 0.04 * _scale
	elif cur.begins_with("Death") or cur.begins_with("Lie"):
		y = lerpf(0.13, rest.y * _scale, clampf(sh.y / sr.y, 0.0, 1.0)) if sh.y < sr.y else y
	if astride > 0.0:
		y = lerpf(y, 0.10, astride)      # titik asal = pelana
	if tuck > 0.0:
		y = lerpf(y, 0.40 * _scale, tuck)
	if floating > 0.0:
		y = rest.y * _scale
	y = maxf(y, 0.10)
	var flat := Vector3(sh.x - sr.x, 0, sh.z - sr.z) * src_scale * 1.25 * (1.0 - astride)
	sk.set_bone_pose_position(_hips, Vector3(flat.x / _scale + rest.x, y / _scale, flat.z / _scale + rest.z))
	_fingers(0, 1.15 if grip_r else 0.32)
	_fingers(1, 1.15 if grip_l else 0.32)
	# genggaman: arah senjata persis seperti animasi asal, letak di telapak VRoid
	for i in 2:
		var slot: Node3D = slot_r if i == 0 else slot_l
		var hand := sk.get_bone_global_pose(_hand[i])
		var palm := hand * Vector3((-0.075 if i == 0 else 0.075), -0.026, 0.004)
		var b := src.get_bone_global_pose(_slot_bone[i]).basis.orthonormalized()
		slot.transform = Transform3D(b.scaled(Vector3.ONE * src_scale * (0.70 if i == 0 else 0.74) * _grip), palm * _scale)
		if lift > 0.0 and not (i == 1 and _shielded()):
			var tip := Vector3(0.0 if i == 0 else 0.22, 1.0, 0.03).normalized()
			var fwd := (Vector3(0, 0, 1) - tip * tip.z).normalized()
			slot.basis = Basis(slot.basis.get_rotation_quaternion().slerp(Basis(tip.cross(fwd), tip, fwd).get_rotation_quaternion(), lift)).scaled(Vector3.ONE * slot.scale.x)
	# pedang besar: saat tidak diayunkan dua tangan, tangan kanan menggenggam tepat di bawah pelindung
	for c in slot_r.get_children():
		if c.name == "2H_Sword":
			(c as Node3D).position = Vector3(0, float(c.get_meta("low", 0.0)) - float(LEFT_GRIP["2H_Sword"]) * 1.25 * (1.0 - _two) * (0.45 if _carry else 1.0), 0)
	if show_arms:
		# pajangan: bilah miring ke bawah-luar, tongkat tegak, supaya bentuk senjata terlihat penuh
		for i in 2:
			var sl: Node3D = slot_r if i == 0 else slot_l
			var it := _item(sl)
			if it == null or it == _bow or str(it.name).contains("Shield"):
				continue
			if i == 0 and _carry:
				var t := CARRY.normalized()
				var fl := (Vector3(0, 1, 0.25) - t * Vector3(0, 1, 0.25).dot(t)).normalized()
				sl.basis = Basis(t.cross(fl), t, fl).scaled(Vector3.ONE * sl.scale.x)
				continue
			var nm := str(it.name)
			var sd := -1.0 if i == 0 else 1.0
			var tip := Vector3(0, 1, 0.06) if nm.contains("Staff") or nm.contains("Orb") or nm.contains("book") or (nm == "2H_Axe" and not _heavy(it)) else Vector3(sd * 0.62, -0.78, 0.10)
			tip = tip.normalized()
			var fwd := (Vector3(0, 0, 1) - tip * tip.z).normalized()
			sl.basis = Basis(tip.cross(fwd), tip, fwd).scaled(Vector3.ONE * sl.scale.x)
	var held_l: Node3D = null
	for c in slot_l.get_children():
		if (c as Node3D).visible and (c == _bow or str(c.name).contains("Shield")):
			held_l = c
	if held_l and tuck < 0.3:
		# perisai & busur: tegak, menghadap ke depan-luar mengikuti dada (bukan putaran telapak)
		var ks := slot_l.scale.x
		var ch := sk.get_bone_global_pose(sk.find_bone("J_Bip_C_UpperChest")).basis.orthonormalized()
		var want := ch * Vector3(0.0 if held_l == _bow else 0.55, 0, 1.0)
		want.y = 0.0
		var arm := sk.get_bone_global_pose(_hand[1]).origin - sk.get_bone_global_pose(sk.get_bone_parent(_hand[1])).origin
		var upv := (Vector3.UP + Vector3(0, 0, 0.0 if held_l == _bow else clampf(arm.normalized().z * 0.25, -0.2, 0.3))).normalized()
		slot_l.basis = Basis.looking_at(-want.normalized(), upv).scaled(Vector3.ONE * ks)
	var gone := vanish and sheath > 0.6
	slot_r.visible = not gone
	slot_l.visible = not gone
	if sheath > 0.001:
		_stow()
	slot_r.scale = slot_r.scale * maxf(1.0 - tuck * 1.6, 0.01)      # senjata tidak menyapu tanah saat berguling
	slot_l.scale = slot_l.scale * maxf(1.0 - tuck * 1.6, 0.01)
	if cape:
		cape.scale.y = 1.0 - tuck * 0.68       # jubah ikut tergulung
	_two_hands(now)

## Pedang/kapak besar & tongkat: tangan kiri dibawa ke gagang (IK dua ruas), jempol ke arah bilah.
func _two_hands(now: String) -> void:
	var w: Node3D = null
	for c in slot_r.get_children():
		if LEFT_GRIP.has(str(c.name)) and (c as Node3D).visible:
			w = c
	if w and str(w.name) != "2H_Sword" and _holding(slot_l):
		w = null      # tangan kiri memegang orb atau kitab
	var want := 1.0 if w and now.contains("2H") and not now.contains("Ranged") and tuck < 0.3 and (astride < 0.3 or _ride_act > 0.6) and sheath < 0.3 else 0.0
	_two = move_toward(_two, want, 0.12)
	if w == null or _two <= 0.01:
		return
	var xf := slot_r.transform * w.transform
	var goal: Vector3 = xf * Vector3(0, float(LEFT_GRIP[str(w.name)]) - float(w.get_meta("low", 0.0)), 0) / _scale
	var up := xf.basis.y.normalized()
	var ua := sk.get_bone_global_pose(_pairs[7][0])
	var la := sk.get_bone_global_pose(_pairs[8][0])
	var ha := sk.get_bone_global_pose(_pairs[9][0])
	var a := ua.origin
	var l1 := a.distance_to(la.origin)
	var l2 := la.origin.distance_to(ha.origin)
	# arah lengan bawah menentukan putaran telapak; dua putaran sudah cukup
	var dir := (goal - la.origin).normalized()
	var hb := Basis.IDENTITY
	var wrist := goal
	var elbow := la.origin
	for k in 3:
		var fx := (dir - up * dir.dot(up))
		if fx.length() < 0.05:
			return
		fx = fx.normalized()
		hb = Basis(fx, up.cross(fx), up)
		wrist = goal - hb * Vector3(0.075, -0.026, 0.004)
		var to := wrist - a
		var ln := clampf(to.length(), absf(l1 - l2) + 0.01, (l1 + l2) * 0.995)
		var n := to.normalized()
		var pole := la.origin - a + Vector3(0.10, -0.10, 0.0)
		pole = (pole - n * pole.dot(n)).normalized()
		var ca := clampf((l1 * l1 + ln * ln - l2 * l2) / (2.0 * l1 * ln), -1.0, 1.0)
		elbow = a + (n * ca + pole * sqrt(1.0 - ca * ca)) * l1
		wrist = a + n * ln
		dir = (wrist - elbow).normalized()
	# terlalu jauh dari jangkauan = lepas
	var far := a.distance_to(goal) - (l1 + l2)
	var k2 := _two * (1.0 - smoothstep(0.08, 0.22, far))
	if k2 <= 0.01:
		return
	var q1 := ua.basis.get_rotation_quaternion()
	var q2 := la.basis.get_rotation_quaternion()
	var g1 := Quaternion((q1 * RIGHT).normalized(), (elbow - a).normalized()) * q1
	var g2 := Quaternion((q2 * RIGHT).normalized(), dir) * q2
	var g3 := hb.get_rotation_quaternion()
	g1 = q1.slerp(g1, k2)
	g2 = q2.slerp(g2, k2)
	g3 = ha.basis.get_rotation_quaternion().slerp(g3, k2)
	var par := sk.get_bone_global_pose(sk.get_bone_parent(_pairs[7][0])).basis.get_rotation_quaternion()
	sk.set_bone_pose_rotation(_pairs[7][0], (par.inverse() * g1).normalized())
	sk.set_bone_pose_rotation(_pairs[8][0], (g1.inverse() * g2).normalized())
	sk.set_bone_pose_rotation(_pairs[9][0], (g2.inverse() * g3).normalized())
	_fingers(1, 1.15)

## Lengan KayKit mengangkang karena badannya gemuk: dirapatkan saat santai, pergelangan diluruskan.
const ARMS := [7, 8, 9, 11, 12, 13]
func _relax(i: int, q: Quaternion, calm: float) -> Quaternion:
	var left := i < 10
	var d := 1.0 if left else -1.0
	if (i == 9 or i == 13) and _stand > 0.5:
		return (_rot[i - 1] as Quaternion) * Quaternion(Vector3(0, 0, 1), -d * 0.06)
	if i == 9 or i == 13:
		return (_rot[i - 1] as Quaternion).slerp(q, lerpf(0.85, 0.45, calm))
	if _stand > 0.0:
		q = q.slerp(_hang_goal(i, d), _stand * (0.0 if left and _bow_up() else 0.92))
		calm *= 1.0 - _stand
	var dir := q * Vector3(d, 0, 0)
	var hang := clampf((-dir.y - 0.25) / 0.5, 0.0, 1.0) * calm
	return Quaternion(Vector3(0, 0, 1), -d * hang * ((0.26 if i == 7 or i == 11 else 0.34) - _girth)) * q

## Pajangan senjata berat: dipanggul di bahu kanan, tangan di gagang di depan dada.
var _carry := false
const CARRY := Vector3(-0.44, 0.42, -0.79)

func _heavy(it: Node3D) -> bool:
	return it != null and str(it.name) in ["2H_Sword", "2H_Hammer", "2H_Axe"] and not str(it.get_meta("forge", "")).contains("sig_aegis") and not str(it.get_meta("forge", "")).contains("sig_valkyrie")

func _carry_goal(i: int) -> Quaternion:
	if i == 11:
		return Quaternion(Vector3(-1, 0, 0), Vector3(-0.10 - _arm_out, -0.85, 0.48).normalized())
	# lengan bawah menuju gagang; putaran telapak mengikuti arah bilah (ibu jari ke bilah)
	var x := -Vector3(0.25, 0.65, 0.70).normalized()
	var z := CARRY.normalized()
	if i == 12:
		z = (z - x * z.dot(x)).normalized()
	else:
		x = (x - z * x.dot(z)).normalized()
	return Basis(x, z.cross(x), z).get_rotation_quaternion()

func _shielded() -> bool:
	for c in slot_l.get_children():
		if (c as Node3D).visible and (c == _bow or str(c.name).contains("Shield")):
			return true
	return false

var _stand := 0.0
func _bow_up() -> bool:
	return _bow != null and _bow.visible and sheath < 0.5

## Berdiri santai: lengan tergantung di sisi badan, siku sedikit menekuk, telapak menghadap paha.
func _hang_goal(i: int, d: float) -> Quaternion:
	var fem := str(look.get("gender", "MALE")) == "FEMALE"
	var out := (0.26 if fem else 0.17) + _arm_out + _girth * 0.9
	var breathe := 0.012 * sin(Time.get_ticks_msec() * 0.0016)
	if i == 7 or i == 11:
		return Quaternion(Vector3(1, 0, 0), 0.05) * Quaternion(Vector3(0, 0, 1), -d * (PI * 0.5 - out - breathe))
	return Quaternion(Vector3(1, 0, 0), -0.20) * Quaternion(Vector3(0, 0, 1), -d * (PI * 0.5 - out * 0.35 - breathe))

func _holding(slot: Node3D) -> bool:
	for c in slot.get_children():
		if c is Node3D and (c as Node3D).visible:
			return true
	return false

func _fingers(side: int, curl: float) -> void:
	var s := "R" if side == 0 else "L"
	var d := 1.0 if side == 0 else -1.0
	for f in ["Index", "Middle", "Ring", "Little"]:
		for k in 3:
			var b := sk.find_bone("J_Bip_%s_%s%d" % [s, f, k + 1])
			if b >= 0:
				sk.set_bone_pose_rotation(b, Quaternion(Vector3(0, 0, 1), d * curl * (1.0 if k < 2 else 0.8)))
	var t := sk.find_bone("J_Bip_%s_Thumb2" % s)
	if t >= 0:
		sk.set_bone_pose_rotation(t, Quaternion(Vector3(0, 1, 0), -d * curl * 0.45))

func _push_shapes(delta: float) -> void:
	if face == null:
		return
	var want := _base_shape.duplicate()
	var cur := str(anim.current_animation) if anim and anim.is_playing() else (str(anim.assigned_animation) if anim else "")
	var mood := ""
	if cur.contains("Attack") or cur.contains("Shoot") or cur.contains("Spellcast"):
		mood = "attack"
	elif cur.begins_with("Hit"):
		mood = "hit"
	elif cur.begins_with("Cheer"):
		mood = "cheer"
	elif cur.begins_with("Death"):
		mood = "down"
	if mood != "":
		for k in EXPR.get(str(look.get("expression", "NEUTRAL")), {}):
			if str(k).begins_with("MTH") or str(k).begins_with("BRW"):
				want.erase(k)
		for k in MOOD[mood]:
			want[k] = float(want.get(k, 0.0)) + float(MOOD[mood][k])
	_blink -= delta
	if _blink < 0.0:
		var t := -_blink / 0.16
		if t >= 1.0:
			_blink = randf_range(2.2, 5.0)
		else:
			want["EYE_Close"] = maxf(float(want.get("EYE_Close", 0.0)), sin(t * PI))
	for k in _shape:
		var goal := clampf(float(want.get(k, 0.0)), -1.0, 1.0)
		var v := goal if delta <= 0.0 or k == "EYE_Close" else lerpf(float(_now.get(k, 0.0)), goal, minf(delta * 12.0, 1.0))
		if absf(v - face.get_blend_shape_value(_shape[k])) > 0.002:
			face.set_blend_shape_value(_shape[k], v)
		_now[k] = v
