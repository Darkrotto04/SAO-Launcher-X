extends Node3D
## Boss berwujud monster (manusia serigala, golem batu, monster hutan) dengan zirah, senjata, dan warna sendiri.
## Serigala & golem: animasi rig KayKit yang disembunyikan disalin ke rangka monster tiap frame (beda pose
## istirahat dikoreksi per tulang). Monster hutan memakai animasinya sendiri. Aset: res://monsters (CC0).

const Chars = preload("res://scripts/chars.gd")
const Weapons = preload("res://scripts/weapons.gd")
const DIR := "res://monsters/"

## nama boss → {model, warna kulit (pengali), warna zirah, tema senjata, senjata kanan, kiri, hiasan kepala}
const BOSS := {
	"Serigala Padang": {"m": "werewolf", "tint": "ffe2b8", "armor": "7a5a34", "th": "BRONZE", "r": "Axe", "l": "", "pad": 1},
	"Serigala Tembaga": {"m": "werewolf", "tint": "ff9a5a", "armor": "b8692c", "th": "BRONZE", "r": "Sword_2", "l": "Shield_Round", "pad": 2},
	"Serigala Hantu": {"m": "werewolf", "tint": "9ad8ff", "armor": "3a4a78", "th": "FROST", "r": "Scythe", "l": "", "pad": 2, "glow": "4ab4ff"},
	"Alpha Serigala": {"m": "werewolf", "tint": "7a7f92", "armor": "3a3f4a", "th": "BLOOD", "r": "Claymore", "l": "", "pad": 3, "glow": "c81e28"},
	"Pawang Serigala": {"m": "werewolf", "tint": "d8a468", "armor": "5a3a22", "th": "IRON", "r": "Spear", "l": "", "pad": 1},
	"Mandor Kobold": {"m": "werewolf", "tint": "e88a4a", "armor": "6b6f78", "th": "IRON", "r": "Hammer_Double", "l": "", "pad": 2, "crown": 1},
	"Penambang Gila": {"m": "werewolf", "tint": "c86a3a", "armor": "4a4038", "th": "BRONZE", "r": "Axe_Small", "l": "Axe_Small", "pad": 1, "crown": 1},
	"Kapten Kobold": {"m": "werewolf", "tint": "e07a42", "armor": "2f5fa8", "th": "STEEL", "r": "Sword", "l": "Shield_Heater", "pad": 2, "crown": 2},
	"Dukun Kobold": {"m": "werewolf", "tint": "b478d8", "armor": "4a2a6b", "th": "SHADOW", "r": "Scythe", "l": "", "pad": 2, "crown": 2, "glow": "9a4bff"},
	"Bronzefang, Raja Tambang": {"m": "werewolf", "tint": "ff8a3a", "armor": "c98a2e", "th": "GOLD", "r": "Axe_Double", "l": "Shield_Celtic_Golden", "pad": 3, "crown": 3, "glow": "ff9a1e"},
	"Kobold Overlord": {"m": "werewolf", "tint": "ff4a3a", "armor": "5a1418", "th": "BLOOD", "r": "Axe_Double", "l": "Sword_Big", "pad": 3, "crown": 3, "glow": "ff2a14"},
	"Golem Pilar": {"m": "golem", "tint": "fff4e0", "armor": "c8b48a", "th": "GOLD", "r": "Hammer_Double", "l": "", "pad": 2, "glow": "2ad8c0"},
	"Treant Lumut": {"m": "forest", "tint": "c8ffa0", "armor": "6a7a3a", "th": "MOSS", "r": "", "l": "", "pad": 2},
	"Treant Berbisik": {"m": "forest", "tint": "c8b4ff", "armor": "5a4a8a", "th": "SHADOW", "r": "", "l": "", "pad": 2, "glow": "a878ff"},
	"Eldroot, Treant Purba": {"m": "forest", "tint": "ffcf8a", "armor": "8a5a1e", "th": "GOLD", "r": "", "l": "", "pad": 3, "crown": 3, "glow": "ffb02a"},
}
## [tulang monster, tulang KayKit, anak monster, anak KayKit] — anak dipakai menyamakan arah istirahat
const MAP := [
	["Hips", "hips", "", ""], ["Spine", "spine", "", ""], ["Spine01", "spine", "", ""], ["Spine02", "chest", "", ""], ["neck", "head", "", ""], ["Head", "head", "", ""],
	["LeftShoulder", "chest", "", ""], ["LeftArm", "upperarm.l", "LeftForeArm", "lowerarm.l"], ["LeftForeArm", "lowerarm.l", "LeftHand", "hand.l"], ["LeftHand", "hand.l", "@LeftForeArm", ""],
	["RightShoulder", "chest", "", ""], ["RightArm", "upperarm.r", "RightForeArm", "lowerarm.r"], ["RightForeArm", "lowerarm.r", "RightHand", "hand.r"], ["RightHand", "hand.r", "@RightForeArm", ""],
	["LeftUpLeg", "upperleg.l", "LeftLeg", "lowerleg.l"], ["LeftLeg", "lowerleg.l", "LeftFoot", "foot.l"], ["LeftFoot", "foot.l", "", ""],
	["RightUpLeg", "upperleg.r", "RightLeg", "lowerleg.r"], ["RightLeg", "lowerleg.r", "RightFoot", "foot.r"], ["RightFoot", "foot.r", "", ""],
]
const DROP := ["_Head", "_Body", "_ArmLeft", "_ArmRight", "_LegLeft", "_LegRight", "_Cape", "_Helmet"]

var src: Skeleton3D
var sk: Skeleton3D
var anim: AnimationPlayer
var body: Node3D
var _pairs: Array = []
var _hips := -1
var _hip_rest := Vector3.ZERO
var _src_hip := -1
var _src_hip_y := 1.0
var _ratio := 1.0
var _hand := {"r": -1, "l": -1}
var _slot := {"r": null, "l": null}
var _slot_src := {"r": -1, "l": -1}
var _skip := 0
var _own := false          # monster memakai animasi sendiri

static func has(n: String) -> bool:
	return BOSS.has(n) and ResourceLoader.exists(DIR + str(BOSS[n]["m"]) + ".glb")

## {"root", "anim", "own"}: own = nama animasi berbeda (Idle/Walk/Attack/Dying).
static func build(n: String, height: float) -> Dictionary:
	var rig: Node3D = load("res://scripts/boss_rig.gd").new()
	rig.call("_make", BOSS[n], height)
	return {"root": rig, "anim": rig.get("anim"), "own": rig.get("_own")}

func _make(d: Dictionary, height: float) -> void:
	process_priority = 50
	body = (load(DIR + str(d["m"]) + ".glb") as PackedScene).instantiate()
	add_child(body)
	for n in body.find_children("*", "Skeleton3D", true, false):
		sk = n
	for n in body.find_children("Armature", "Node3D", true, false):
		if d["m"] != "forest":
			(n as Node3D).rotation = Vector3.ZERO
	_paint(d)
	if d["m"] == "forest":
		_own = true
		var box := AABB()
		for n in body.find_children("*", "MeshInstance3D", true, false):
			box = box.merge((n as MeshInstance3D).get_aabb()) if box.size != Vector3.ZERO else (n as MeshInstance3D).get_aabb()
		body.scale = Vector3.ONE * height / 38.0
		for n in body.find_children("*", "AnimationPlayer", true, false):
			anim = n
		for a in ["Idle", "Walk"]:
			if anim and anim.has_animation(a):
				anim.get_animation(a).loop_mode = Animation.LOOP_LINEAR
		_forest_armor(d, height)
		return
	var top := 0.0
	for n in body.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		mi.extra_cull_margin = 2.0
		top = maxf(top, mi.get_aabb().end.y)
	var kk: Dictionary = Chars.load_model("res://assets/chars/Knight.glb", [], 1.8)
	var kr: Node3D = kk["root"]
	add_child(kr)
	anim = kk["anim"]
	for n in kr.find_children("*", "MeshInstance3D", true, false):
		(n as Node3D).visible = false
	for n in kr.find_children("*", "Skeleton3D", true, false):
		src = n
	var k := height / maxf(top, 0.1)
	body.scale = Vector3.ONE * k
	_bind()
	for side in ["r", "l"]:
		var slot := Node3D.new()
		add_child(slot)
		_slot[side] = slot
		_slot_src[side] = src.find_bone("handslot." + side)
		_hand[side] = sk.find_bone("RightHand" if side == "r" else "LeftHand")
		var w := str(d.get(side, ""))
		if w != "":
			var s := height / 1.9
			var node := Weapons.make(w, str(d["th"]), s, "Boss_" + side.to_upper())
			if node:
				if w.begins_with("Shield"):
					slot.set_meta("shield", true)
					node.position = Vector3(0, 0, 0.12) * s
				slot.add_child(node)
	_armor(d, height)

func _paint(d: Dictionary) -> void:
	var t := Color.html(str(d["tint"]))
	for n in body.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		for i in mi.mesh.get_surface_count():
			var m := mi.mesh.surface_get_material(i)
			if m is StandardMaterial3D:
				var c: StandardMaterial3D = m.duplicate()
				c.albedo_color = t
				c.metallic_specular = 0.35
				c.rim_enabled = true
				c.rim = 0.4
				c.rim_tint = 0.6
				if d.has("glow") and str(m.resource_name) != "Leaf":
					c.emission_enabled = true
					c.emission = Color.html(str(d["glow"]))
					c.emission_energy_multiplier = 0.10
				mi.set_surface_override_material(i, c)

func _rq(b: Basis) -> Quaternion:
	return b.get_rotation_quaternion()

func _bind() -> void:
	_pairs.clear()
	var fix := {}
	for m in MAP:
		var b := sk.find_bone(m[0])
		var a := src.find_bone(m[1])
		if b < 0 or a < 0:
			continue
		var al := Quaternion.IDENTITY
		if str(m[2]).begins_with("@"):
			al = fix.get(str(m[2]).substr(1), al)
		elif str(m[2]) != "":
			var p0 := sk.get_bone_global_rest(b).origin
			var p1 := sk.get_bone_global_rest(sk.find_bone(m[2])).origin
			var q0 := src.get_bone_global_rest(a).origin
			var q1 := src.get_bone_global_rest(src.find_bone(m[3])).origin
			al = Quaternion((p1 - p0).normalized(), (q1 - q0).normalized())
		fix[str(m[0])] = al
		_pairs.append([b, a, _rq(src.get_bone_global_rest(a).basis).inverse(), al * _rq(sk.get_bone_global_rest(b).basis), sk.get_bone_parent(b)])
	_hips = sk.find_bone("Hips")
	_hip_rest = sk.get_bone_rest(_hips).origin
	_src_hip = src.find_bone("hips")
	_src_hip_y = src.get_bone_global_rest(_src_hip).origin.y
	_ratio = _hip_rest.y / maxf(_src_hip_y, 0.01)

func _process(_d: float) -> void:
	if _own or sk == null or src == null or not is_visible_in_tree():
		return
	var cam := get_viewport().get_camera_3d()
	if cam and cam.global_position.distance_to(global_position) > 30.0:
		_skip = (_skip + 1) % 3
		if _skip != 0:
			return
	pose()

func pose() -> void:
	var glob := {}
	for p in _pairs:
		var b: int = p[0]
		var g: Quaternion = _rq(src.get_bone_global_pose(p[1]).basis) * p[2] * p[3]
		glob[b] = g
		var par: int = p[4]
		var pq: Quaternion = glob[par] if glob.has(par) else (_rq(sk.get_bone_global_pose(par).basis) if par >= 0 else Quaternion.IDENTITY)
		sk.set_bone_pose_rotation(b, pq.inverse() * g)
	var hp := src.get_bone_global_pose(_src_hip).origin
	sk.set_bone_pose_position(_hips, _hip_rest + Vector3(hp.x * _ratio, (hp.y - _src_hip_y) * _ratio, hp.z * _ratio))
	# telapak: genggaman sedikit di luar pergelangan; arah senjata mengikuti handslot KayKit
	var to_me := global_transform.affine_inverse()
	for side in ["r", "l"]:
		var slot: Node3D = _slot[side]
		if slot == null or slot.get_child_count() == 0:
			continue
		var hb: int = _hand[side]
		var wrist: Vector3 = to_me * (sk.global_transform * sk.get_bone_global_pose(hb).origin)
		var elbow: Vector3 = to_me * (sk.global_transform * sk.get_bone_global_pose(sk.get_bone_parent(hb)).origin)
		var dir := (wrist - elbow)
		slot.position = wrist + dir * 0.30
		if str(slot.get_child(0).name).contains("Shield") or slot.has_meta("shield"):
			# perisai: tegak, menghadap ke depan-luar
			var sg := -1.0 if side == "r" else 1.0
			slot.basis = Basis.looking_at(-Vector3(sg * 0.45, 0, 1.0).normalized(), Vector3(sg * 0.12, 1, 0))
			continue
		slot.quaternion = _rq((to_me.basis * src.global_transform.basis).orthonormalized() * src.get_bone_global_pose(_slot_src[side]).basis.orthonormalized())

# ---------------------------------------------------------------- zirah

func _metal(c: Color, rough := 0.38) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.metallic = 0.65
	m.roughness = rough
	m.metallic_specular = 0.7
	m.rim_enabled = true
	m.rim = 0.4
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	return m

func _at(bone: String) -> BoneAttachment3D:
	var a := BoneAttachment3D.new()
	a.bone_name = bone
	sk.add_child(a)
	return a

## Potongan zirah dalam ruang model (meter model, sumbu dunia saat istirahat) yang menempel ke tulang.
func _piece(bone: String, mesh: Mesh, m: Material, at: Vector3, basis := Basis.IDENTITY) -> void:
	var b := sk.find_bone(bone)
	if b < 0:
		return
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = m
	var holder: Node3D = null
	for c in sk.get_children():
		if c is BoneAttachment3D and c.bone_name == bone:
			holder = c
	if holder == null:
		holder = _at(bone)
	holder.add_child(mi)
	mi.transform = sk.get_bone_global_rest(b).affine_inverse() * Transform3D(basis, at)

func _dome(r: float, depth: float) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var n := 18
	var k := 7
	for j in k + 1:
		var t := float(j) / k * PI * 0.5
		for i in n + 1:
			var a := float(i) / n * TAU
			st.add_vertex(Vector3(cos(a) * sin(t) * r, cos(t) * depth, sin(a) * sin(t) * r))
	for j in k:
		for i in n:
			var q := j * (n + 1) + i
			for x in [q, q + 1, q + n + 1, q + 1, q + n + 2, q + n + 1]:
				st.add_index(x)
	st.generate_normals()
	return st.commit()

func _torus(r: float, thick: float) -> TorusMesh:
	var t := TorusMesh.new()
	t.inner_radius = r - thick
	t.outer_radius = r + thick
	t.rings = 24
	t.ring_segments = 8
	return t

func _spike(r: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = 0.0
	c.bottom_radius = r
	c.height = h
	c.radial_segments = 8
	c.rings = 1
	return c

func _tube(r0: float, r1: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = r1
	c.bottom_radius = r0
	c.height = h
	c.radial_segments = 14
	c.rings = 1
	c.cap_top = false
	c.cap_bottom = false
	return c

func _along(dir: Vector3) -> Basis:
	return Basis(Quaternion(Vector3.UP, dir.normalized()))

func _armor(d: Dictionary, height: float) -> void:
	var c := Color.html(str(d["armor"]))
	var plate := _metal(c)
	var rim := _metal(c.lightened(0.45), 0.25)
	var horn := StandardMaterial3D.new()
	horn.albedo_color = Color(0.86, 0.8, 0.68)
	horn.roughness = 0.5
	var golem: bool = d["m"] == "golem"
	var u := sk.get_bone_global_rest(sk.find_bone("Hips")).origin.y / 1.18      # satuan ~ meter untuk tinggi 2,2
	var wide := 1.45 if golem else 1.0
	var lv := int(d.get("pad", 1))
	for s in ["Left", "Right"]:
		var sg := 1.0 if s == "Left" else -1.0
		var sh := sk.get_bone_global_rest(sk.find_bone(s + "Arm")).origin
		var el := sk.get_bone_global_rest(sk.find_bone(s + "ForeArm")).origin
		var wr := sk.get_bone_global_rest(sk.find_bone(s + "Hand")).origin
		var up := (Vector3(sg * 0.75, 1.0, 0)).normalized()
		var r := 0.19 * u * wide
		for k in lv:
			var b := _along(up.rotated(Vector3(0, 0, 1), -sg * k * 0.42))
			var at := sh + (el - sh) * (0.10 + 0.17 * k) - up * r * 0.25
			_piece(s + "Arm", _dome(r * (1.0 - k * 0.10), r * 0.8), plate, at, b)
			_piece(s + "Arm", _torus(r * (1.0 - k * 0.10), r * 0.07), rim, at, b)
		for k in lv:
			var ang := (k - (lv - 1) * 0.5) * 0.55
			var sd := up.rotated(Vector3(1, 0, 0), ang)
			_piece(s + "Arm", _spike(0.045 * u, 0.20 * u + 0.04 * u * lv), horn if d["m"] == "werewolf" else rim, sh + sd * (r * 0.78 + 0.06 * u), _along(sd))
		var fd := (wr - el)
		_piece(s + "ForeArm", _tube(0.088 * u * wide, 0.075 * u * wide, fd.length() * 0.55), plate, el + fd * 0.55, _along(fd))
		for q in [0.28, 0.82]:
			_piece(s + "ForeArm", _torus(0.086 * u * wide, 0.012 * u), rim, el + fd * q, _along(fd))
		var kn := sk.get_bone_global_rest(sk.find_bone(s + "Leg")).origin
		var ft := sk.get_bone_global_rest(sk.find_bone(s + "Foot")).origin
		var ld := ft - kn
		_piece(s + "Leg", _tube(0.115 * u * wide, 0.082 * u * wide, ld.length() * 0.55), plate, kn + ld * 0.5, _along(ld))
		_piece(s + "Leg", _dome(0.11 * u * wide, 0.09 * u), rim, kn + Vector3(0, 0, 0.05 * u * wide), _along(Vector3(0, 0.2, 1)))
	# pelindung dada, sabuk, dan kain pinggang
	var ch := sk.get_bone_global_rest(sk.find_bone("Spine02")).origin
	var hp := sk.get_bone_global_rest(sk.find_bone("Hips")).origin
	if lv >= 2:
		_piece("Spine02", _dome(0.24 * u * wide, 0.12 * u), plate, ch + Vector3(0, 0.02 * u, 0.10 * u * wide), _along(Vector3(0, 0.25, 1)).scaled_local(Vector3(1.0, 1.0, 0.92)))
		_piece("Spine02", _torus(0.10 * u, 0.018 * u), rim, ch + Vector3(0, 0.05 * u, 0.215 * u * wide), _along(Vector3(0, 0.25, 1)))
	_piece("Hips", _torus(0.215 * u * wide, 0.035 * u), plate, hp + Vector3(0, 0.03 * u, 0), Basis.IDENTITY.scaled(Vector3(1.0, 1.3, 0.82)))
	var cloth := StandardMaterial3D.new()
	cloth.albedo_color = c.darkened(0.35)
	cloth.roughness = 1.0
	cloth.cull_mode = BaseMaterial3D.CULL_DISABLED
	for z in [1.0, -1.0]:
		var bm := BoxMesh.new()
		bm.size = Vector3(0.22 * u * wide, 0.42 * u, 0.012 * u)
		_piece("Hips", bm, cloth, hp + Vector3(0, -0.19 * u, z * 0.19 * u * wide), Basis(Vector3(1, 0, 0), -z * 0.12))
	# mahkota / helm bertanduk
	var cr := int(d.get("crown", 0))
	if cr > 0:
		var hd := sk.get_bone_global_rest(sk.find_bone("Head")).origin
		var hc := hd + Vector3(0, 0.17 * u, 0.05 * u)
		_piece("Head", _torus(0.125 * u, 0.022 * u), rim, hc, Basis(Vector3(1, 0, 0), -0.15))
		if cr == 1:
			_piece("Head", _dome(0.13 * u, 0.12 * u), plate, hc)
		var nsp := 5 if cr == 3 else (2 if cr == 2 else 0)
		for i in nsp:
			var a := PI * 0.5 + (i - (nsp - 1) * 0.5) * (0.62 if cr == 3 else 2.6)
			var dr := Vector3(cos(a) * 0.45, 1.0, sin(a) * 0.25).normalized()
			_piece("Head", _spike(0.028 * u, (0.22 if cr == 3 else 0.30) * u), rim if cr == 3 else horn, hc + Vector3(cos(a) * 0.12, 0.09, sin(a) * 0.12) * u, _along(dr))
	if d.has("glow"):
		var g := StandardMaterial3D.new()
		g.albedo_color = Color.html(str(d["glow"]))
		g.emission_enabled = true
		g.emission = g.albedo_color
		g.emission_energy_multiplier = 2.5
		var gem := SphereMesh.new()
		gem.radius = 0.055 * u
		gem.height = 0.11 * u
		gem.radial_segments = 6
		gem.rings = 3
		_piece("Spine02", gem, g, ch + Vector3(0, 0.055 * u, 0.24 * u * wide))

## Monster hutan: pelat bahu kayu-logam, kristal, dan mahkota ranting pada tulangnya sendiri.
func _forest_armor(d: Dictionary, _height: float) -> void:
	var c := Color.html(str(d["armor"]))
	var plate := _metal(c, 0.5)
	var rim := _metal(c.lightened(0.4), 0.3)
	for s in ["L", "R"]:
		var b := sk.find_bone("Arm_" + s)
		if b < 0:
			continue
		var p := sk.get_bone_global_rest(b).origin
		var sg := signf(p.x)
		var up := Vector3(sg * 0.7, 1.0, 0).normalized()
		for k in int(d["pad"]):
			_piece("Arm_" + s, _dome(3.6 - k * 0.4, 2.6), plate, p + up * 0.6 - Vector3(0, k * 1.5, 0) + Vector3(sg * k * 0.8, 0, 0), _along(up.rotated(Vector3(0, 0, 1), -sg * k * 0.4)))
			_piece("Arm_" + s, _torus(3.6 - k * 0.4, 0.28), rim, p + up * 0.6 - Vector3(0, k * 1.5, 0) + Vector3(sg * k * 0.8, 0, 0), _along(up.rotated(Vector3(0, 0, 1), -sg * k * 0.4)))
			_piece("Arm_" + s, _spike(0.7, 3.6), rim, p + up * 3.6 + Vector3(0, 0, (k - 1) * 1.9), _along(up + Vector3(0, 0, (k - 1) * 0.3)))
	if d.has("glow"):
		var g := StandardMaterial3D.new()
		g.albedo_color = Color.html(str(d["glow"]))
		g.emission_enabled = true
		g.emission = g.albedo_color
		g.emission_energy_multiplier = 2.2
		var h := sk.get_bone_global_rest(sk.find_bone("Spine3")).origin
		for i in 5:
			var a := i * TAU / 5.0
			_piece("Spine3", _spike(0.6, 3.2 + i % 2), g, h + Vector3(cos(a) * 3.0, 1.5, sin(a) * 2.0 - 2.5), _along(Vector3(cos(a) * 0.6, 1.0, sin(a) * 0.6 - 0.5)))

