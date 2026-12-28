extends Node3D
## Makhluk prosedural untuk tunggangan dan pet di dunia 3D (tanpa aset luar):
## kuda/poni/unicorn, serigala, griffin/pegasus (bersayap), naga/wyvern, dan pet kecil
## (peri, slime, rubah, burung hantu, phoenix, naga kecil). Kaki & sayap dianimasikan.

var kind := "HORSE"
var legs: Array = []      # [Node3D, fase]
var wings: Array = []     # [Node3D, sisi]
var tail: Node3D
var body: Node3D
var _t := 0.0
var moving := 0.0
var saddle := 1.1         # tinggi duduk penunggang (m)
var hover := 0.0          # melayang (peri, burung)
var _size := 1.0

const COLORS := {
	"PONY": [Color(0.72, 0.5, 0.32), Color(0.35, 0.22, 0.14)], "HORSE": [Color(0.45, 0.3, 0.2), Color(0.12, 0.1, 0.1)],
	"UNICORN": [Color(0.96, 0.95, 1.0), Color(0.85, 0.7, 1.0)], "WOLF": [Color(0.55, 0.58, 0.62), Color(0.3, 0.32, 0.36)],
	"GRIFFIN": [Color(0.85, 0.65, 0.35), Color(0.95, 0.95, 0.9)], "PEGASUS": [Color(0.97, 0.97, 1.0), Color(0.75, 0.85, 1.0)],
	"DRAGON": [Color(0.7, 0.15, 0.12), Color(0.95, 0.6, 0.2)], "WYVERN": [Color(0.25, 0.45, 0.35), Color(0.6, 0.8, 0.5)],
	"FAIRY": [Color(0.7, 0.95, 1.0), Color(1.0, 0.85, 1.0)], "SLIME": [Color(0.35, 0.75, 1.0), Color(0.8, 0.95, 1.0)],
	"FOX": [Color(0.95, 0.5, 0.2), Color(1.0, 0.95, 0.9)], "OWL": [Color(0.55, 0.42, 0.3), Color(0.95, 0.85, 0.6)],
	"PHOENIX": [Color(1.0, 0.45, 0.15), Color(1.0, 0.85, 0.3)],
}

func _m(c: Color, emit := 0.0) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = 0.7
	if emit > 0.0:
		m.emission_enabled = true
		m.emission = c
		m.emission_energy_multiplier = emit
	return m

## lapisan warna tembus pandang di atas model asli
func _ov(c: Color, emit := 0.0) -> StandardMaterial3D:
	var m := _m(c, emit)
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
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

func _caps(r: float, h: float) -> CapsuleMesh:
	var c := CapsuleMesh.new()
	c.radius = r
	c.height = maxf(h, r * 2.0)
	c.radial_segments = 12
	c.rings = 4
	return c

func _sph(r: float) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = r * 2.0
	s.radial_segments = 14
	s.rings = 8
	return s

func _cone(r: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = 0.0
	c.bottom_radius = r
	c.height = h
	c.radial_segments = 8
	c.rings = 1
	return c

func _box(sz: Vector3) -> BoxMesh:
	var b := BoxMesh.new()
	b.size = sz
	return b

## Kaki: pivot di pangkal (bergoyang saat berjalan).
func _leg(x: float, z: float, top: float, r: float, mat: Material, phase: float) -> void:
	var pv := Node3D.new()
	pv.position = Vector3(x, top, z)
	body.add_child(pv)
	_part(pv, _caps(r, top + r), mat, Vector3(0, -top * 0.5, 0))
	legs.append([pv, phase])

func _wing(side: float, span: float, mat: Material, at: Vector3) -> void:
	var pv := Node3D.new()
	pv.position = at + Vector3(side * 0.25, 0, 0)
	body.add_child(pv)
	_part(pv, _box(Vector3(span, 0.06, span * 0.45)), mat, Vector3(side * span * 0.5, 0, 0), Vector3(0, 0, 0))
	_part(pv, _box(Vector3(span * 0.6, 0.05, span * 0.35)), mat, Vector3(side * span * 0.9, 0, -span * 0.12), Vector3(0, side * 0.3, 0))
	wings.append([pv, side])

## Model hewan asli (Quaternius CC0, diunduh saat build ke assets/animals/<nama>.fbx): [nama file, tinggi m].
const REAL := {"HORSE": ["horse", 1.75], "PONY": ["horse", 1.45], "UNICORN": ["horse", 1.75], "PEGASUS": ["horse", 1.8],
	"GRIFFIN": ["horse", 1.8], "WOLF": ["wolf", 1.1], "FOX": ["fox", 0.75], "OWL": ["eagle", 0.8], "PHOENIX": ["eagle", 0.9]}
const REAL_ALT := {"fox": ["dog", "wolf"], "wolf": ["dog"]}
var real_anim: AnimationPlayer = null
var _real_cur := ""

func _real_path(name: String) -> String:
	var p := "res://assets/animals/%s.fbx" % name
	return p if ResourceLoader.exists(p) else ""

## Pakai model asli bila ada; tinggi diskalakan, sayap/tanduk tambahan untuk pegasus/griffin/unicorn.
func _try_real(k: String, size: float) -> bool:
	if not REAL.has(k):
		return false
	var name: String = REAL[k][0]
	var path := _real_path(name)
	if path == "":
		for alt in REAL_ALT.get(name, []):
			path = _real_path(alt)
			if path != "":
				break
	if path == "":
		return false
	var ps = load(path)
	if not (ps is PackedScene):
		return false
	var inst: Node3D = (ps as PackedScene).instantiate()
	var holder := Node3D.new()
	body.add_child(holder)
	holder.add_child(inst)
	var aabb := AABB()
	var first := true
	for n in inst.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		var xf := Transform3D.IDENTITY
		var cur: Node = mi
		while cur != null and cur != holder:
			if cur is Node3D:
				xf = (cur as Node3D).transform * xf
			cur = cur.get_parent()
		var bb: AABB = xf * mi.get_aabb()
		aabb = bb if first else aabb.merge(bb)
		first = false
	var h: float = float(REAL[k][1])
	var sc := h / maxf(aabb.size.y, 0.01)
	holder.scale = Vector3.ONE * sc
	holder.position.y = -aabb.position.y * sc
	# arah hadap: putar agar tulang kepala ada di +Z (depan, seperti makhluk prosedural)
	var head := _head_dir(inst, holder)
	if head != Vector3.ZERO:
		holder.rotation.y = -atan2(head.x, head.z)
	elif aabb.size.x > aabb.size.z * 1.2:
		holder.rotation.y = PI * 0.5
	saddle = h * 0.68
	if k == "OWL" or k == "PHOENIX":
		hover = 1.3
		if k == "PHOENIX":
			for n in inst.find_children("*", "MeshInstance3D", true, false):
				(n as MeshInstance3D).material_overlay = _ov(Color(1.0, 0.45, 0.1, 0.45), 1.0)
	if k == "UNICORN" or k == "PEGASUS":
		for n in inst.find_children("*", "MeshInstance3D", true, false):
			(n as MeshInstance3D).material_overlay = _ov(Color(1, 1, 1, 0.35))
	if k == "UNICORN":
		_part(body, _cone(0.05, 0.45), _m(Color(1.0, 0.85, 0.4), 0.8), Vector3(0, h * 0.98, h * 0.55), Vector3(0.7, 0, 0))
	if k == "PEGASUS" or k == "GRIFFIN":
		var wm := _m(Color(0.97, 0.97, 1.0) if k == "PEGASUS" else Color(0.85, 0.65, 0.35))
		_wing(-1.0, 1.1, wm, Vector3(0, h * 0.72, 0.1))
		_wing(1.0, 1.1, wm, Vector3(0, h * 0.72, 0.1))
	real_anim = inst.find_child("AnimationPlayer", true, false) as AnimationPlayer
	if real_anim:
		for a in real_anim.get_animation_list():
			var an := real_anim.get_animation(a)
			if an:
				an.loop_mode = Animation.LOOP_LINEAR
		_real_play(["Idle", "idle", "Idle_2", "Eating"])
	return true

## Arah (x, z) dari pusat model ke tulang kepala, dalam ruang holder; nol bila tidak ada.
func _head_dir(inst: Node, holder: Node3D) -> Vector3:
	for sk in inst.find_children("*", "Skeleton3D", true, false):
		var skel := sk as Skeleton3D
		var hi := -1
		for i in skel.get_bone_count():
			var bn := skel.get_bone_name(i).to_lower()
			if bn.find("head") >= 0:
				hi = i
				break
		if hi < 0:
			continue
		var xf := Transform3D.IDENTITY
		var cur: Node = skel
		while cur != null and cur != holder:
			if cur is Node3D:
				xf = (cur as Node3D).transform * xf
			cur = cur.get_parent()
		var hp: Vector3 = xf * skel.get_bone_global_rest(hi).origin
		var root: Vector3 = xf * skel.get_bone_global_rest(0).origin
		var d := Vector3(hp.x - root.x, 0, hp.z - root.z)
		return d if d.length() > 0.001 else Vector3.ZERO
	return Vector3.ZERO

func _real_play(names: Array) -> void:
	if real_anim == null:
		return
	for want in names:
		for a in real_anim.get_animation_list():
			if str(a).to_lower().ends_with(str(want).to_lower()):
				if _real_cur != str(a):
					real_anim.play(a, 0.2)
					_real_cur = str(a)
				return

## size: skala keseluruhan (tunggangan 1.0, pet ~0.35).
func build(k: String, size := 1.0) -> void:
	kind = k
	body = Node3D.new()
	add_child(body)
	body.scale = Vector3.ONE * size
	_size = size
	if _try_real(k, size):
		return
	var cs: Array = COLORS.get(k, COLORS["HORSE"])
	var c0: Color = cs[0]
	var c1: Color = cs[1]
	var m0 := _m(c0)
	var m1 := _m(c1)
	match k:
		"FAIRY":
			hover = 1.2
			_part(body, _sph(0.22), _m(c0, 1.6), Vector3(0, 0, 0))
			_wing(-1.0, 0.45, _m(Color(c1.r, c1.g, c1.b), 0.8), Vector3.ZERO)
			_wing(1.0, 0.45, _m(Color(c1.r, c1.g, c1.b), 0.8), Vector3.ZERO)
			var l := OmniLight3D.new()
			l.light_color = c0
			l.light_energy = 0.8
			l.omni_range = 3.0
			body.add_child(l)
			return
		"SLIME":
			_part(body, _sph(0.5), _m(Color(c0.r, c0.g, c0.b), 0.2), Vector3(0, 0.42, 0), Vector3.ZERO, Vector3(1.1, 0.85, 1.1))
			_part(body, _sph(0.07), _m(Color(0.05, 0.08, 0.15)), Vector3(-0.16, 0.55, 0.43))
			_part(body, _sph(0.07), _m(Color(0.05, 0.08, 0.15)), Vector3(0.16, 0.55, 0.43))
			return
		"OWL", "PHOENIX":
			hover = 1.4
			var em := 1.2 if k == "PHOENIX" else 0.0
			_part(body, _sph(0.4), _m(c0, em), Vector3(0, 0, 0), Vector3.ZERO, Vector3(1, 1.2, 1))
			_part(body, _sph(0.2), _m(c1, em * 0.5), Vector3(0, 0.05, 0.28))
			_part(body, _cone(0.08, 0.18), _m(Color(1.0, 0.75, 0.2)), Vector3(0, 0.1, 0.42), Vector3(PI * 0.5, 0, 0))
			_wing(-1.0, 0.7, _m(c0, em), Vector3(0, 0.1, 0))
			_wing(1.0, 0.7, _m(c0, em), Vector3(0, 0.1, 0))
			tail = _part(body, _box(Vector3(0.35, 0.05, 0.6)), _m(c1, em), Vector3(0, -0.1, -0.5), Vector3(0.4, 0, 0))
			return
	# makhluk berkaki empat (kuda, serigala, griffin, naga, rubah)
	var dragon := k == "DRAGON" or k == "WYVERN"
	var canine := k == "WOLF" or k == "FOX"
	var L := 1.6 if not dragon else 2.0
	var hgt := 1.0 if not canine else 0.75
	saddle = hgt + 0.55
	var torso := _part(body, _caps(0.45 if not canine else 0.38, L), m0, Vector3(0, hgt + 0.35, 0), Vector3(PI * 0.5, 0, 0))
	torso.scale = Vector3(1.0, 1.0, 0.95)
	for lx in [-0.28, 0.28]:
		for lz in [L * 0.32, -L * 0.32]:
			_leg(lx, lz, hgt + 0.1, 0.12 if not dragon else 0.16, m1 if k == "UNICORN" else m0, 0.0 if (lx > 0) == (lz > 0) else PI)
	# leher & kepala
	var neck_up := 0.5 if not canine else 0.25
	_part(body, _caps(0.2, 0.9), m0, Vector3(0, hgt + 0.35 + neck_up * 0.8, L * 0.5 + 0.12), Vector3(-0.6 if not canine else -1.0, 0, 0))
	var head_p := Vector3(0, hgt + 0.35 + neck_up * 1.6, L * 0.5 + 0.45)
	_part(body, _caps(0.2, 0.62), m0, head_p, Vector3(PI * 0.5 - 0.25, 0, 0))
	_part(body, _sph(0.05), _m(Color(0.05, 0.05, 0.08)), head_p + Vector3(-0.15, 0.08, 0.12))
	_part(body, _sph(0.05), _m(Color(0.05, 0.05, 0.08)), head_p + Vector3(0.15, 0.08, 0.12))
	if canine:
		for sd in [-1.0, 1.0]:
			_part(body, _cone(0.08, 0.22), m0, head_p + Vector3(sd * 0.12, 0.25, -0.08))
	else:
		# surai / tanduk
		_part(body, _box(Vector3(0.08, 0.35, 0.9)), m1, Vector3(0, hgt + 0.35 + neck_up * 1.15, L * 0.5 + 0.05), Vector3(-0.6, 0, 0))
	if k == "UNICORN":
		_part(body, _cone(0.06, 0.5), _m(Color(1.0, 0.85, 0.4), 0.8), head_p + Vector3(0, 0.25, 0.18), Vector3(0.6, 0, 0))
	if dragon:
		for sd in [-1.0, 1.0]:
			_part(body, _cone(0.07, 0.4), m1, head_p + Vector3(sd * 0.12, 0.22, -0.12), Vector3(-0.6, 0, 0))
	# ekor
	tail = Node3D.new()
	tail.position = Vector3(0, hgt + 0.45, -L * 0.5 - 0.1)
	body.add_child(tail)
	if dragon:
		_part(tail, _cone(0.22, 1.6), m0, Vector3(0, -0.1, -0.7), Vector3(-PI * 0.5 + 0.2, 0, 0))
	else:
		_part(tail, _caps(0.1, 0.8), m1, Vector3(0, -0.3, -0.2), Vector3(0.5, 0, 0))
	# sayap
	if k == "GRIFFIN" or k == "PEGASUS" or dragon:
		var wm := _m(c1 if k != "DRAGON" else c0.darkened(0.2))
		_wing(-1.0, 1.4 if dragon else 1.1, wm, Vector3(0, hgt + 0.75, 0.15))
		_wing(1.0, 1.4 if dragon else 1.1, wm, Vector3(0, hgt + 0.75, 0.15))
	if k == "GRIFFIN":
		_part(body, _sph(0.26), _m(Color(0.95, 0.95, 0.92)), head_p + Vector3(0, 0.05, 0.05))
		_part(body, _cone(0.08, 0.2), _m(Color(1.0, 0.75, 0.2)), head_p + Vector3(0, 0, 0.32), Vector3(PI * 0.5, 0, 0))
	# pelana untuk tunggangan
	if size > 0.6:
		_part(body, _box(Vector3(0.7, 0.12, 0.6)), _m(Color(0.45, 0.18, 0.12)), Vector3(0, hgt + 0.8, 0.05))

func animate(delta: float, is_moving: bool, fast := 1.0) -> void:
	if real_anim:
		if is_moving:
			_real_play(["Gallop", "Run", "Walk"] if fast > 1.2 else ["Walk", "Run"])
		else:
			_real_play(["Idle", "Idle_2", "Eating"])
		real_anim.speed_scale = clampf(fast, 0.8, 1.6)
	_t += delta * (9.0 * fast if is_moving else 2.0)
	moving = lerpf(moving, 1.0 if is_moving else 0.0, clampf(delta * 6.0, 0.0, 1.0))
	for lg in legs:
		(lg[0] as Node3D).rotation.x = sin(_t + float(lg[1])) * 0.6 * moving
	for wg in wings:
		var flap := sin(_t * (1.6 if hover > 0.0 else 0.5)) * (0.6 if hover > 0.0 else 0.15)
		(wg[0] as Node3D).rotation.z = float(wg[1]) * (flap + 0.15)
	if tail:
		tail.rotation.y = sin(_t * 0.5) * 0.3
	if body:
		body.position.y = hover + sin(_t * 0.5) * (0.12 if hover > 0.0 else 0.03 * moving)
		if kind == "SLIME":
			var sq := 1.0 + sin(_t * 1.2) * 0.08
			body.scale = Vector3(1.0 / sq, sq, 1.0 / sq) * _size
