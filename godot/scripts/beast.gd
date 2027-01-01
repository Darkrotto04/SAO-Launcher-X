extends Node3D
## Makhluk tunggangan dan pet di dunia 3D. Model ada di res://creatures (lihat CREDITS.txt): naga, wyvern, griffin,
## phoenix, bayi naga (Grab3D, CC0) diberi rangka oleh tools/make_creatures.py; kuda, poni, unicorn, pegasus, rubah
## (r_*.glb) dipahat sendiri oleh tools/mobs_f1.py; serigala dari tools/make_wolf.py. Semua selain serigala
## dianimasikan di sini: jalan, lari, diam, kepak, terbang, ekor. Slime dan burung hantu memakai mob_rig.gd.

const MobRig = preload("res://scripts/mob_rig.gd")
const DIR := "res://creatures/"
## file, skala tunggangan, tinggi duduk, letak pinggul penunggang (z, + = ke arah leher), tinggi model; ukuran di ruang model
const RIG := {
	"DRAGON": ["dragon", 1.24, 3.46, 0.3, 6.0], "WYVERN": ["wyvern", 0.65, 3.78, 0.17, 6.5],
	"GRIFFIN": ["griffin", 0.86, 2.50, 0.1, 4.3], "HORSE": ["r_horse", 1.04, 1.44, 0.08, 2.25], "PONY": ["r_pony", 0.86, 1.44, 0.08, 2.25],
	"UNICORN": ["r_unicorn", 1.08, 1.44, 0.08, 2.5], "PEGASUS": ["r_pegasus", 1.10, 1.44, 0.02, 2.25], "FOX": ["r_fox", 1.0, 0.6, 0.0, 1.0],
	"PHOENIX": ["phoenix", 0.2, 3.4, 0.0, 7.5], "BABY": ["baby_dragon", 1.0, 0.5, 0.0, 1.0],
}
## file, tinggi (m), tinggi duduk (bagian dari tinggi), letak pinggul penunggang (m)
const REAL := {"WOLF": ["wolf", 1.95, 0.70, 0.28]}
## Pose dasar beberapa model menoleh ke samping: koreksi yaw (derajat) agar kepala lurus ke depan.
const STRAIGHT := {
	"dragon": {"neck1": -20.0, "neck2": -28.0, "head": -32.0},
	"wyvern": {"neck1": -10.0, "neck2": -25.0, "head": -35.0},
	"griffin": {"neck1": -30.0, "head": -35.0},
}
## tinggi pet (m)
const PET_H := {"DRAGON": 0.85, "PHOENIX": 1.05, "WOLF": 0.85, "FOX": 0.75}
var kind := "HORSE"
var body: Node3D
var saddle := 1.1         # tinggi duduk penunggang (m)
var seat_z := 0.0
var hover := 0.0          # melayang (peri, burung)
var fly := 0.0            # 0 = di darat, 1 = terbang (dihaluskan)
var fly_on := false
var moving := 0.0
var real_anim: AnimationPlayer = null
var _real_cur := ""
var _t := 0.0
var _gait := 0.0
var _strike := 0.0
var _size := 1.0
var _skel: Skeleton3D = null
var _bone := {}
var _fix := {}
## Melirik: sesekali menoleh ke kiri/kanan saat diam, lurus ke depan saat bergerak.
var _cruise := 0.0        # 1 = terbang melaju (dihaluskan)
var _look := 0.0
var _look_to := 0.0
var _look_t := 1.5
var wings: Array = []     # [Node3D, sisi] untuk makhluk rakitan
var tail: Node3D
var pixie: Node3D = null      # peri bermodel anime (pixie.gd)
var mob: Node3D = null        # slime dan burung hantu memakai rangka monster (mob_rig.gd)
var hurry := 1.0              # 0 = jalan santai, 1 = lari (diisi penunggang)
var graze := false            # merumput (kuda di kandang kota)
var _grz := 0.0
var _run := 0.0               # lari, dihaluskan
var _gk := 0.0                # jenis langkah 0 jalan .. 1 derap, dihaluskan
var _flap := 0.0              # fase kepakan
var _wsk: Skeleton3D = null   # rangka sayap pegasus (model terpisah)
var _wbone := {}
static var _tips := {}        # ujung tulang ekor terakhir per model
var _file := ""

static func can_fly(k: String) -> bool:
	return k in ["DRAGON", "WYVERN", "GRIFFIN", "PEGASUS"]

func _m(c: Color, emit := 0.0, alpha := 1.0) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = Color(c.r, c.g, c.b, alpha)
	m.roughness = 0.55
	if alpha < 1.0:
		m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		m.cull_mode = BaseMaterial3D.CULL_DISABLED
	if emit > 0.0:
		m.emission_enabled = true
		m.emission = c
		m.emission_energy_multiplier = emit
	return m

func _part(parent: Node3D, mesh: Mesh, mat: Material, pos: Vector3, rot := Vector3.ZERO, scl := Vector3.ONE) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	mi.position = pos
	mi.rotation = rot
	mi.scale = scl
	parent.add_child(mi)
	return mi

func _sph(r: float, seg := 20) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = r * 2.0
	s.radial_segments = seg
	s.rings = seg / 2
	return s

func _cone(r: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = 0.0
	c.bottom_radius = r
	c.height = h
	c.radial_segments = 10
	c.rings = 1
	return c

## Lembar sayap/daun: titik tepi (x keluar, y naik) mengipas dari pangkal; sedikit melengkung.
func _leaf(pts: Array, bend: float) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in pts.size() - 1:
		for v in [Vector2.ZERO, pts[i], pts[i + 1]]:
			var q: Vector2 = v
			st.set_uv(Vector2(q.x, q.y))
			st.add_vertex(Vector3(q.x, q.y, -bend * q.x * q.x))
	st.generate_normals()
	return st.commit()

func _wing(side: float, at: Vector3, sheets: Array) -> void:
	var pv := Node3D.new()
	pv.position = at
	pv.scale = Vector3(side, 1, 1)
	body.add_child(pv)
	for s in sheets:
		_part(pv, s[0], s[1], s[2] if s.size() > 2 else Vector3.ZERO)
	wings.append([pv, side])

func _scene(name: String) -> Node3D:
	var p := DIR + name + ".glb"
	if not ResourceLoader.exists(p):
		return null
	var ps = load(p)
	return (ps as PackedScene).instantiate() if ps is PackedScene else null

## size: 1.0 = tunggangan, < 0.6 = pet.
func build(k: String, size := 1.0) -> void:
	kind = k
	_size = size
	body = Node3D.new()
	add_child(body)
	var pet := size < 0.6
	var key := "BABY" if k == "DRAGON" and pet else k
	if RIG.has(key) and _build_rig(key, pet):
		return
	if REAL.has(k) and _build_real(k, pet):
		return
	_build_small(k)

func _build_rig(key: String, pet: bool) -> bool:
	var r: Array = RIG[key]
	var inst := _scene(str(r[0]))
	if inst == null:
		return false
	body.add_child(inst)
	var sc: float = float(r[1])
	if pet:
		sc = float(PET_H.get(kind, 0.9)) / float(r[4])
	inst.scale = Vector3.ONE * sc
	saddle = float(r[2]) * sc
	seat_z = float(r[3]) * sc
	_fix = STRAIGHT.get(str(r[0]), {})
	_file = str(r[0])
	for n in inst.find_children("*", "Skeleton3D", true, false):
		_skel = n as Skeleton3D
	if _skel:
		for i in _skel.get_bone_count():
			_bone[_skel.get_bone_name(i)] = i
		_measure_tail(inst)
		if _file.begins_with("r_"):
			_dress_own(inst)
	if kind == "PHOENIX":
		hover = 0.75
		_glow(inst, Color(1.0, 0.45, 0.12), 0.35)
		var l := OmniLight3D.new()
		l.light_color = Color(1.0, 0.6, 0.25)
		l.light_energy = 0.7
		l.omni_range = 3.5
		l.position.y = 0.5
		body.add_child(l)
	return true

## Model pahatan sendiri: bahan kulit panggangan, bulu rubah, dan sayap pegasus.
func _dress_own(inst: Node3D) -> void:
	for n in inst.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		mi.extra_cull_margin = 1.0
		for i in mi.mesh.get_surface_count():
			if str(mi.mesh.surface_get_material(i).resource_name) == "Glow":
				mi.set_surface_override_material(i, MobRig.glow_of(Color(0.95, 0.9, 1.0)))
			else:
				mi.set_surface_override_material(i, MobRig.skin_of(DIR + _file))
		if _file == "r_fox":
			MobRig.fur_on(mi, DIR + _file, Color.WHITE, 0.045, 330.0)
	if kind != "PEGASUS":
		return
	# sayap berbulu diambil dari model lama; rangkanya ditempel di tulang dada yang baru
	var old := _scene("pegasus")
	if old == null:
		return
	for n in old.find_children("*", "Skeleton3D", true, false):
		_wsk = n as Skeleton3D
	for i in _wsk.get_bone_count():
		_wbone[_wsk.get_bone_name(i)] = i
	for n in old.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		for i in mi.mesh.get_surface_count():
			var m := mi.mesh.surface_get_material(i) as BaseMaterial3D
			if not str(m.resource_name if m else "").begins_with("Wing"):
				var hide := StandardMaterial3D.new()
				hide.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA_SCISSOR
				hide.albedo_color = Color(1, 1, 1, 0)
				mi.set_surface_override_material(i, hide)
	var at := BoneAttachment3D.new()
	at.bone_name = "chest"
	_skel.add_child(at)
	at.add_child(old)
	# pangkal sayap lama di ruang modelnya -> sisi punuk kuda baru
	var k := 0.66
	old.scale = Vector3.ONE * k
	var root := _wsk.get_bone_global_rest(_wbone["wingL1"]).origin * k
	old.position = Vector3(0, 1.40, 0.30) - Vector3(0, root.y, root.z) - _skel.get_bone_global_rest(_bone["chest"]).origin

## Tekstur ikut berpendar (api phoenix).
func _glow(inst: Node, c: Color, e: float) -> void:
	for n in inst.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		for s in mi.mesh.get_surface_count():
			var m := mi.mesh.surface_get_material(s) as BaseMaterial3D
			if m:
				m = m.duplicate()
				m.emission_enabled = true
				m.emission = c
				m.emission_texture = m.albedo_texture
				m.emission_operator = BaseMaterial3D.EMISSION_OP_MULTIPLY
				m.emission_energy_multiplier = e * 3.0
				mi.set_surface_override_material(s, m)

func _build_real(k: String, pet: bool) -> bool:
	var r: Array = REAL[k]
	var inst := _scene(str(r[0]))
	if inst == null:
		return false
	body.add_child(inst)
	var aabb := AABB()
	var first := true
	for n in inst.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		var xf := Transform3D.IDENTITY
		var cur: Node = mi
		while cur != null and cur != inst:
			if cur is Node3D and not (cur is MeshInstance3D and mi.skin != null):
				xf = (cur as Node3D).transform * xf
			cur = cur.get_parent()
		var bb: AABB = xf * mi.get_aabb()
		aabb = bb if first else aabb.merge(bb)
		first = false
	if k == "WOLF":
		load("res://scripts/wolf.gd").dress(inst, "STORM" if pet else "SHADOW")
	var h: float = float(PET_H.get(k, r[1])) if pet else float(r[1])
	var sc := h / maxf(aabb.size.y, 0.01)
	inst.scale = Vector3.ONE * sc
	inst.position.y = -aabb.position.y * sc
	saddle = h * float(r[2])
	seat_z = float(r[3])
	real_anim = inst.find_child("AnimationPlayer", true, false) as AnimationPlayer
	if real_anim:
		for a in real_anim.get_animation_list():
			real_anim.get_animation(a).loop_mode = Animation.LOOP_NONE if str(a) == "Attack" else Animation.LOOP_LINEAR
		# dijalankan manual supaya ayunan ekor bisa ditambahkan di atas klip
		real_anim.callback_mode_process = AnimationMixer.ANIMATION_CALLBACK_MODE_PROCESS_MANUAL
		_real_play("Idle")
	return true

func _real_play(a: String) -> void:
	if real_anim and _real_cur != a and real_anim.has_animation(a):
		real_anim.play(a, 0.2)
		_real_cur = a

## Makhluk kecil rakitan: peri, slime, burung hantu.
func _build_small(k: String) -> void:
	if k in ["SLIME", "OWL"]:
		var MR = load("res://scripts/mob_rig.gd")
		var id := "slime" if k == "SLIME" else "owl"
		if MR.has(id):
			mob = MR.build(id, 0.78 if k == "SLIME" else 0.72)
			body.add_child(mob)
			hover = 0.0 if k == "SLIME" else 1.15
			return
	match k:
		"FAIRY":
			hover = 0.85
			pixie = load("res://scripts/pixie.gd").new()
			body.add_child(pixie)
			if pixie.call("build"):
				return
			body.remove_child(pixie)
			pixie.free()
			pixie = null
			hover = 1.25
			body.scale = Vector3.ONE * 0.62
			var skin := _m(Color("ffe3d0"), 0.12)
			var hair := _m(Color("8fe8c8"), 0.25)
			var dress := _m(Color("7fd6ff"), 0.35)
			_part(body, _sph(0.17), skin, Vector3(0, 0.34, 0))
			_part(body, _sph(0.19), hair, Vector3(0, 0.385, -0.035), Vector3.ZERO, Vector3(1.02, 0.95, 1.0))
			for sd in [-1.0, 1.0]:
				_part(body, _sph(0.075), hair, Vector3(sd * 0.16, 0.27, -0.03), Vector3(0, 0, sd * 0.2), Vector3(0.8, 2.0, 0.8))
				_part(body, _sph(0.028, 12), _m(Color("27406b")), Vector3(sd * 0.062, 0.335, 0.158), Vector3.ZERO, Vector3(0.85, 1.4, 0.5))
				_part(body, _sph(0.009, 8), _m(Color.WHITE, 1.0), Vector3(sd * 0.062 + 0.01, 0.35, 0.172))
				_part(body, _sph(0.03, 12), skin, Vector3(sd * 0.12, 0.1, 0.03), Vector3(0, 0, sd * 0.6), Vector3(0.8, 2.6, 0.8))
				_part(body, _sph(0.032, 12), skin, Vector3(sd * 0.045, -0.19, 0), Vector3.ZERO, Vector3(0.9, 2.6, 0.9))
				var w := _m(Color("bff4ff"), 0.7, 0.5)
				var up := _leaf([Vector2(0.05, 0.02), Vector2(0.42, 0.14), Vector2(0.56, 0.34), Vector2(0.5, 0.52), Vector2(0.32, 0.52), Vector2(0.1, 0.3), Vector2(0.0, 0.06)], 0.3)
				var lo := _leaf([Vector2(0.0, -0.02), Vector2(0.18, -0.3), Vector2(0.32, -0.36), Vector2(0.4, -0.24), Vector2(0.34, -0.06), Vector2(0.05, 0.02)], 0.3)
				_wing(sd, Vector3(sd * 0.04, 0.1, -0.09), [[up, w], [lo, w]])
			_part(body, _cone(0.17, 0.36), dress, Vector3(0, 0.02, 0))
			_part(body, _sph(0.17), dress, Vector3(0, -0.16, 0), Vector3.ZERO, Vector3(1.0, 0.18, 1.0))
			var l := OmniLight3D.new()
			l.light_color = Color(0.7, 0.95, 1.0)
			l.light_energy = 0.7
			l.omni_range = 3.0
			body.add_child(l)
		"SLIME":
			body.scale = Vector3.ONE * 0.8
			var gel := _m(Color("3fb4ff"), 0.15, 0.62)
			gel.roughness = 0.08
			gel.rim_enabled = true
			gel.rim = 0.9
			gel.cull_mode = BaseMaterial3D.CULL_BACK
			_part(body, _sph(0.42, 28), gel, Vector3(0, 0.33, 0), Vector3.ZERO, Vector3(1.12, 0.84, 1.08))
			_part(body, _cone(0.16, 0.26), gel, Vector3(0, 0.74, 0))
			_part(body, _sph(0.2), _m(Color("1c6fd6"), 0.5), Vector3(0, 0.26, -0.03), Vector3.ZERO, Vector3(1.1, 0.8, 1.0))
			_part(body, _sph(0.05, 12), _m(Color.WHITE, 0.8, 0.85), Vector3(-0.19, 0.56, 0.24), Vector3(0, 0, 0.5), Vector3(1.6, 0.8, 0.5))
			for sd in [-1.0, 1.0]:
				_part(body, _sph(0.055, 14), _m(Color("0d1c36")), Vector3(sd * 0.14, 0.37, 0.43), Vector3.ZERO, Vector3(0.85, 1.35, 0.5))
				_part(body, _sph(0.018, 8), _m(Color.WHITE, 1.0), Vector3(sd * 0.14 + 0.015, 0.4, 0.465))
				_part(body, _sph(0.04, 12), _m(Color("ff9fc0"), 0.3), Vector3(sd * 0.245, 0.29, 0.385), Vector3.ZERO, Vector3(1.2, 0.6, 0.4))
			_part(body, _sph(0.03, 12), _m(Color("0d1c36")), Vector3(0, 0.29, 0.455), Vector3.ZERO, Vector3(1.2, 0.7, 0.4))
		_:
			# burung hantu
			hover = 1.15
			body.scale = Vector3.ONE * 0.95
			var br := _m(Color("7a5836"))
			var dk := _m(Color("4e3620"))
			var cr := _m(Color("f0dfba"))
			var bk := _m(Color("f2a63a"))
			_part(body, _sph(0.26, 24), br, Vector3(0, 0, 0), Vector3(0.12, 0, 0), Vector3(0.95, 1.2, 0.95))
			_part(body, _sph(0.225, 24), cr, Vector3(0, -0.03, 0.055), Vector3(0.12, 0, 0), Vector3(0.88, 1.12, 0.95))
			_part(body, _sph(0.235, 24), br, Vector3(0, 0.33, 0.02), Vector3.ZERO, Vector3(1.12, 0.92, 0.98))
			for row in 3:
				for cx in range(-1, 2):
					_part(body, _sph(0.022, 8), dk, Vector3(cx * 0.075 + (0.035 if row % 2 else 0.0), 0.06 - row * 0.085, 0.262 - absf(cx) * 0.018 - row * 0.012), Vector3.ZERO, Vector3(1.1, 0.7, 0.4))
			for sd in [-1.0, 1.0]:
				_part(body, _sph(0.115, 20), cr, Vector3(sd * 0.095, 0.34, 0.165), Vector3(0, sd * 0.25, 0), Vector3(1, 1.05, 0.55))
				_part(body, _sph(0.075, 18), _m(Color("ffc23d"), 0.35), Vector3(sd * 0.095, 0.345, 0.205), Vector3(0, sd * 0.2, 0), Vector3(1, 1, 0.45))
				_part(body, _sph(0.046, 16), _m(Color("0c0a08")), Vector3(sd * 0.093, 0.345, 0.232), Vector3.ZERO, Vector3(1, 1, 0.35))
				_part(body, _sph(0.014, 8), _m(Color.WHITE, 1.0), Vector3(sd * 0.093 + 0.016, 0.364, 0.248))
				_part(body, _cone(0.055, 0.17), dk, Vector3(sd * 0.165, 0.53, 0.01), Vector3(-0.15, 0, -sd * 0.45))
				for c in 3:
					_part(body, _sph(0.022, 8), bk, Vector3(sd * 0.09 + (c - 1) * 0.035, -0.32, 0.08), Vector3.ZERO, Vector3(0.8, 0.7, 1.7))
				var a := _leaf([Vector2(0.0, 0.1), Vector2(0.3, 0.17), Vector2(0.62, 0.1), Vector2(0.7, 0.0), Vector2(0.6, -0.06), Vector2(0.62, -0.13), Vector2(0.5, -0.13), Vector2(0.48, -0.2), Vector2(0.36, -0.18), Vector2(0.32, -0.24), Vector2(0.2, -0.2), Vector2(0.0, -0.14)], 0.25)
				var b := _leaf([Vector2(0.0, 0.1), Vector2(0.28, 0.15), Vector2(0.5, 0.07), Vector2(0.42, 0.0), Vector2(0.26, -0.06), Vector2(0.0, -0.08)], 0.25)
				var ma := _m(Color("6b4a2b"))
				ma.cull_mode = BaseMaterial3D.CULL_DISABLED
				var mb := _m(Color("a67c4c"))
				mb.cull_mode = BaseMaterial3D.CULL_DISABLED
				_wing(sd, Vector3(sd * 0.22, 0.1, -0.03), [[a, ma], [b, mb, Vector3(0, 0, 0.012)], [b, mb, Vector3(0, 0, -0.012)]])
			_part(body, _cone(0.035, 0.09), bk, Vector3(0, 0.29, 0.255), Vector3(PI * 0.78, 0, 0))
			tail = Node3D.new()
			tail.position = Vector3(0, -0.2, -0.18)
			body.add_child(tail)
			for c in 3:
				_part(tail, _sph(0.06, 12), dk, Vector3((c - 1) * 0.06, -0.09, -0.1), Vector3(0.9, 0, (c - 1) * -0.25), Vector3(0.7, 2.2, 0.35))

func _rot(b: String, x: float, y := 0.0, z := 0.0) -> void:
	if _wsk and b.begins_with("wing"):
		_wsk.set_bone_pose_rotation(_wbone[b], Quaternion.from_euler(Vector3(x, y, z)))
		return
	var i: int = _bone.get(b, -1)
	if i >= 0:
		_skel.set_bone_pose_rotation(i, Quaternion.from_euler(Vector3(x, y, z)))

func _yaw_fix(b: String) -> float:
	return deg_to_rad(float(_fix.get(b, 0.0)))

func _glance(delta: float) -> void:
	_look_t -= delta
	if moving > 0.3 or fly > 0.3 or _strike > 0.0:
		_look_to = 0.0
		_look_t = randf_range(1.5, 3.0)
	elif _look_t <= 0.0:
		if absf(_look_to) > 0.05:
			_look_to = 0.0
			_look_t = randf_range(3.0, 6.5)
		else:
			_look_to = randf_range(0.45, 0.85) * (1.0 if randf() < 0.5 else -1.0)
			_look_t = randf_range(1.0, 2.2)
	_look = lerpf(_look, _look_to, clampf(delta * (6.0 if moving > 0.3 else 2.6), 0.0, 1.0))

## Leher & kepala: yaw dulu, lalu pitch/roll terhadap arah depan badan. acc = yaw koreksi tulang induknya,
## supaya kepala yang pose dasarnya menoleh tetap mengangguk ke depan, bukan miring.
func _rot_neck(b: String, pitch: float, yaw: float, roll: float, acc: float) -> void:
	var i: int = _bone.get(b, -1)
	if i >= 0:
		var y := Quaternion(Vector3.UP, acc)
		_skel.set_bone_pose_rotation(i, y.inverse() * Quaternion.from_euler(Vector3(pitch, 0, roll)) * y * Quaternion(Vector3.UP, yaw))

## Gerakan menyerang / memakai skill (pet, tunggangan mengaum).
func strike() -> void:
	_strike = 0.7
	if real_anim and real_anim.has_animation("Attack"):
		_real_cur = ""
		real_anim.stop()
		_real_play("Attack")

func animate(delta: float, is_moving: bool, fast := 1.0) -> void:
	_t += delta
	_strike = maxf(_strike - delta, 0.0)
	moving = lerpf(moving, 1.0 if is_moving else 0.0, clampf(delta * 7.0, 0.0, 1.0))
	_run = lerpf(_run, hurry if is_moving else 0.0, clampf(delta * 4.0, 0.0, 1.0))
	_gk = move_toward(_gk, 1.0 if hurry > 0.5 else 0.0, delta * 3.0)
	fly = move_toward(fly, 1.0 if fly_on else 0.0, delta * 2.0)
	if real_anim:
		var sp := 1.4
		if _strike <= 0.0:
			_real_play(("Gallop" if fast > 1.05 and hurry > 0.5 else "Walk") if is_moving else "Idle")
			sp = clampf(fast, 0.8, 1.35) if is_moving else 1.0
		real_anim.advance(delta * sp)
	elif mob:
		_pose_mob(delta, fast)
	elif _skel:
		_pose(delta, fast)
	else:
		_pose_small(is_moving, fast)

## Panjang ruas ekor terakhir: titik kulit terjauh dari sendi ekor terakhir (sekali per model).
func _measure_tail(inst: Node) -> void:
	if _tips.has(_file):
		return
	var last := -1
	for i in range(1, 8):
		if _bone.has("tail%d" % i):
			last = _bone["tail%d" % i]
	if last < 0:
		return
	var at := _skel.get_bone_global_rest(last).origin
	var far := 0.0
	var tip := Vector3(0, -0.2, -1)
	for n in inst.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		if mi.skin == null:
			continue
		var bind := -1
		for k in mi.skin.get_bind_count():
			if mi.skin.get_bind_bone(k) == last or str(mi.skin.get_bind_name(k)) == _skel.get_bone_name(last):
				bind = k
		for s in mi.mesh.get_surface_count():
			var ar := mi.mesh.surface_get_arrays(s)
			var vs: PackedVector3Array = ar[Mesh.ARRAY_VERTEX]
			var bs = ar[Mesh.ARRAY_BONES]
			var ws = ar[Mesh.ARRAY_WEIGHTS]
			if bs == null or ws == null or vs.is_empty():
				continue
			var per: int = (bs as PackedInt32Array).size() / vs.size() if bs is PackedInt32Array else 4
			for v in range(0, vs.size(), 3):
				for q in per:
					if int(bs[v * per + q]) == bind and float(ws[v * per + q]) > 0.6:
						var d := vs[v] - at
						if d.length() > far:
							far = d.length()
							tip = d
	_tips[_file] = tip

## Arahkan rantai tulang: ruas ke-i menghadap dirs[i] di ruang badan, apa pun pose istirahatnya (ekor naga yang
## aslinya melingkar menjadi lurus). mix 0..1 = seberapa jauh dari pose istirahat. Kembali tanpa apa-apa bila tulang tidak ada.
func _aim_tail(dirs: Array) -> void:
	var chain := []
	for i in range(1, 8):
		if _bone.has("tail%d" % i):
			chain.append(_bone["tail%d" % i])
	if chain.is_empty():
		return
	var prev := Quaternion.IDENTITY
	for i in chain.size():
		var r: Vector3 = _skel.get_bone_rest(chain[i + 1]).origin if i + 1 < chain.size() else _tips.get(_file, Vector3(0, -0.2, -1))
		var d: Vector3 = dirs[mini(i, dirs.size() - 1)]
		var g := Quaternion(r.normalized(), d.normalized()) if r.normalized().dot(d.normalized()) > -0.999 else Quaternion(Vector3.UP, PI)
		_skel.set_bone_pose_rotation(chain[i], prev.inverse() * g)
		prev = g

func _tail_count() -> int:
	var n := 0
	while _bone.has("tail%d" % (n + 1)):
		n += 1
	return n

func _pose_mob(delta: float, fast: float) -> void:
	var st := sin(clampf(_strike / 0.7, 0.0, 1.0) * PI)
	_gait += delta * (7.0 if kind == "SLIME" else 9.0) * clampf(fast, 0.8, 1.5)
	mob.call("animate", _t, _gait, moving, st)
	body.position.y = hover + (sin(_t * 1.7) * 0.07 if hover > 0.0 else 0.0)

func _pose(delta: float, fast: float) -> void:
	var small := _size < 0.6
	var big := kind in ["DRAGON", "WYVERN"] and not small
	_gait += delta * (12.0 if small else lerpf(5.6, 8.6, _run)) * clampf(fast, 0.8, 1.5) * (0.8 if big else 1.0)
	var ground := 1.0 - fly
	var w := moving * ground
	var run := _run * ground
	var idle := 1.0 - moving
	var br := sin(_t * 1.8)
	var st := sin(clampf(_strike / 0.7, 0.0, 1.0) * PI)
	var air := maxf(fly, 1.0 if kind == "PHOENIX" else 0.0)
	_cruise = lerpf(_cruise, moving * fly, clampf(delta * 2.5, 0.0, 1.0))
	var hang := fly - _cruise     # terbang diam di tempat: kepala mendongak
	# kepakan: cepat saat menanjak / melayang diam, lebih tenang saat melaju dan sesekali meluncur
	var glide := smoothstep(0.55, 0.95, sin(_t * 0.55)) * _cruise
	_flap += delta * (11.0 if small else lerpf(4.9, 3.9, _cruise)) * (1.0 - glide * 0.75)
	var beat := _flap
	# kaki: jalan empat ketukan, lari berderap (pasangan depan dan belakang hampir serempak); di udara dilipat
	var amp := lerpf(0.34, 0.60 if not big else 0.46, _gk) * w
	for lg in [["legHL", 0.0, 0.0, -1.0], ["legFL", PI * 0.5, 2.9, 1.0], ["legHR", PI, 0.5, -1.0], ["legFR", PI * 1.5, 3.4, 1.0]]:
		var ph: float = _gait + lerpf(float(lg[1]), float(lg[2]), _gk)
		var front: bool = float(lg[3]) > 0.0
		var sw := -sin(ph) * amp
		var lift := maxf(0.0, cos(ph)) * lerpf(0.62, 1.0, _gk) * w
		# di udara: kaki depan ditarik ke dada, kaki belakang lurus ke belakang, keduanya ikut terayun kepakan
		var dang := sin(beat - 1.2 + (0.5 if front else 0.0)) * 0.09 * air
		_rot(str(lg[0]) + "1", sw - lift * (0.28 if front else 0.20) + air * (-0.80 if front else 0.75) + dang, 0, 0)
		_rot(str(lg[0]) + "2", lift + air * (1.85 if front else 0.40) + dang * 1.4, 0, 0)
		# ruas ketiga (kuda, rubah): kuku depan menekuk ke belakang saat diangkat, tumit belakang melipat ke depan
		_rot(str(lg[0]) + "3", lift * (0.75 if front else -0.95) + air * (0.5 if front else 0.15) + (-maxf(0.0, sin(ph)) * 0.25 * w if front else maxf(0.0, sin(ph)) * 0.18 * w), 0, 0)
	# badan: naik-turun mengikuti langkah; saat lari dada dan pinggul menekuk bergantian; di udara terangkat tiap kepakan turun
	var gal := sin(_gait + 0.4)
	var bob := lerpf(absf(sin(_gait)) * 0.035, absf(gal) * 0.10, _gk) * w
	var hip: int = _bone.get("hips", -1)
	if hip >= 0:
		var rp := _skel.get_bone_rest(hip).origin
		_skel.set_bone_pose_position(hip, rp * (1.0 + 0.004 * br) + Vector3(0, bob - cos(beat) * (0.13 - 0.05 * _cruise) * air * rp.y * 0.5, 0))
		_rot("hips", -0.10 * _cruise + sin(beat - 0.6) * 0.045 * air + gal * 0.07 * run + sin(_gait * 2.0) * 0.012 * (w - run) - st * 0.12, 0, sin(_gait) * 0.025 * (w - run))
	_rot("spine", -gal * 0.05 * run - sin(beat - 1.0) * 0.03 * air, sin(_gait) * 0.03 * (w - run))
	_rot("chest", 0.01 * br - gal * 0.06 * run - sin(beat - 1.4) * 0.03 * air, -sin(_gait) * 0.03 * (w - run))
	_glance(delta)
	# leher: santai tegak saat diam dan jalan pelan; lari dan terbang melaju menjulur ke depan, kepala tetap datar
	var fwd := maxf(_cruise, run * (0.62 if kind in ["UNICORN", "PEGASUS", "GRIFFIN", "HORSE", "PONY"] else 0.25 if kind == "FOX" else 0.72))
	var nod := sin(_gait * 2.0) * 0.045 * (w - run) + sin(_gait - 0.5) * 0.085 * run + sin(beat - 1.8) * 0.03 * air
	var sway := sin(_t * 0.6) * 0.03 * idle
	var acc := _yaw_fix("neck1")
	var two := _bone.has("neck2")
	var eq := _file.begins_with("r_")
	_grz = lerpf(_grz, 1.0 if graze and not moving > 0.2 else 0.0, clampf(delta * 1.2, 0.0, 1.0))
	nod += _grz * sin(_t * 3.2) * 0.05
	var n1 := _grz * 0.95 + (0.36 if eq else 0.55 if two else 0.62) * fwd
	var n2 := _grz * 0.55 + (0.22 if eq else 0.40) * fwd
	_rot_neck("neck1", 0.025 * br + nod + n1 - 0.06 * hang + st * 0.35, _yaw_fix("neck1") + _look * 0.3 + sway, 0.0, 0.0)
	_rot_neck("neck2", 0.02 * br + nod * 0.6 + n2 - 0.10 * hang + st * 0.2, _yaw_fix("neck2") + _look * 0.35 + sway, 0.0, acc)
	acc += _yaw_fix("neck2")
	_rot_neck("head", -0.03 * br - nod * 0.9 - (n1 + (n2 if two else 0.0) - _grz * 1.1) * 0.74 - 0.32 * hang - st * 0.25 + absf(_look) * 0.08, _yaw_fix("head") + _look * 0.45, _look * 0.10, acc)
	# ekor: diam = menjuntai dan berayun pelan; jalan = lurus ke belakang, kiri-kanan; lari dan terbang = gelombang naik-turun
	var n := _tail_count()
	if n > 0:
		var horse := kind in ["UNICORN", "PEGASUS", "HORSE", "PONY"]
		var dirs := []
		for i in n:
			var u := float(i) / maxf(n - 1, 1)
			var k := 0.35 + 0.65 * u
			var side := sin(_t * (1.3 + 1.5 * moving) - i * 0.75) * (0.22 * idle + 0.34 * (moving - run) * ground + 0.16 * run + 0.10 * air) * k
			side += sin(_gait - i * 0.8) * 0.10 * (w - run) * k
			var wave := sin(_gait - 0.6 - i * 0.85) * 0.26 * run * k + sin(_gait * 2.0 - i * 0.8) * 0.06 * (w - run) * k + sin(beat - 1.5 - i * 0.85) * (0.30 if not small else 0.22) * air * k
			# kemiringan dasar (rad, + = naik): ekor kuda jatuh ke bawah, naga dan griffin setengah menggantung
			var droop := lerpf(-0.95, -1.25, u) if horse else lerpf(-0.50, -0.12, u) if kind != "PHOENIX" else -0.35
			var trail := lerpf(-0.10, -0.42, u) if horse else lerpf(-0.16, 0.06, u)
			var el := lerpf(lerpf(droop, droop * 0.92 if horse else trail, w), trail, maxf(run, air)) + wave + 0.03 * br * k
			dirs.append(Vector3(sin(side) * cos(el), sin(el), -cos(side) * cos(el)))
		_aim_tail(dirs)
	# sayap: di darat terlipat, tetapi ikut terangkat dan turun tiap langkah; di udara terbuka lebar dan mengepak
	var flap := sin(beat)
	var flap2 := sin(beat - 0.95)
	var tame := 1.0 - glide * 0.8
	var open := (0.52 if kind != "PHOENIX" else 0.1)
	var wf := 1.0 if big else 1.7
	var step := (sin(_gait * 2.0 - 0.5) * 0.085 * (w - run) + sin(_gait - 0.9) * 0.20 * run) * wf
	var step2 := (sin(_gait * 2.0 - 1.4) * 0.07 * (w - run) + sin(_gait - 1.9) * 0.17 * run) * wf
	var ruffle := _ruffle() * idle * ground
	for sd in [["L", 1.0], ["R", -1.0]]:
		var s: float = sd[1]
		var z1 := (0.045 * br + step + 0.10 * run + ruffle * 0.35) * (1.0 - air) + (-open + flap * 0.52 * tame + glide * 0.12) * air + st * 0.25
		var z2 := (0.035 * br + step2 + ruffle * 0.25) * (1.0 - air) + ((0.55 if kind != "PHOENIX" else 0.0) + flap2 * 0.40 * tame - glide * 0.10) * air + st * 0.3
		_rot("wing%s1" % sd[0], 0.16 * cos(beat) * air * tame, 0, s * z1)
		_rot("wing%s2" % sd[0], 0.12 * cos(beat - 0.9) * air * tame, 0, s * z2)
	body.position.y = hover + (sin(_t * 1.7) * 0.07 if hover > 0.0 else 0.0)
	if small and kind == "DRAGON":
		body.position.y += absf(sin(_gait * 0.8)) * 0.16 * moving   # bayi naga melompat kecil
	body.position.z = st * 0.35 * (0.5 if small else 1.0)

## Sesekali mengibaskan sayap saat diam.
func _ruffle() -> float:
	var q := fposmod(_t, 9.0)
	return sin(q * 16.0) * sin(q / 1.1 * PI) if q < 1.1 else 0.0

func _pose_small(is_moving: bool, fast: float) -> void:
	var st := sin(clampf(_strike / 0.7, 0.0, 1.0) * PI)
	body.position.z = st * 0.35
	if kind == "SLIME":
		# melompat-lompat, gepeng saat mendarat
		_gait += (0.12 if is_moving else 0.035) * fast
		var h := absf(sin(_gait)) * (0.32 * moving + 0.02)
		var sq := 1.0 + (h - 0.12) * 0.5 * moving + sin(_t * 3.0) * 0.03 + st * 0.2
		body.position.y = h
		body.scale = Vector3(1.0 / sqrt(sq), sq, 1.0 / sqrt(sq)) * 0.8
		return
	if pixie:
		# mengayun pelan membentuk angka 8, miring ke arah gerak
		pixie.call("pose", get_process_delta_time(), moving, st)
		body.position = Vector3(sin(_t * 0.9) * 0.07 * (1.0 - moving), hover + sin(_t * 1.8) * 0.06, st * 0.35)
		body.rotation = Vector3(0.0, 0.0, -cos(_t * 0.9) * 0.05 * (1.0 - moving))
		return
	var speed := 26.0 if kind == "FAIRY" else 10.0
	var flap := sin(_t * speed)
	for wg in wings:
		var n: Node3D = wg[0]
		var s: float = wg[1]
		if kind == "FAIRY":
			n.rotation.y = s * (0.35 + flap * 0.45)
		else:
			n.rotation.z = s * (0.15 + flap * 0.65)
			n.rotation.y = s * 0.25
	if tail:
		tail.rotation.x = 0.2 + sin(_t * 2.0) * 0.1
	body.rotation.x = 0.22 * moving
	body.position.y = hover + sin(_t * 1.7) * 0.08 + (sin(_t * speed - 1.2) * 0.03 if kind == "OWL" else 0.0)
