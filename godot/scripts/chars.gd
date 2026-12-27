extends RefCounted
## Pemuat model karakter KayKit (pemain & monster tengkorak) + utilitas animasi.

const LOOPS := ["Idle", "Idle_B", "Idle_Combat", "Walking_A", "Walking_B", "Walking_C", "Walking_D_Skeletons", "Running_A", "Running_B", "Running_C",
	"2H_Melee_Idle", "Spellcasting", "Blocking", "Unarmed_Idle", "Sit_Floor_Idle", "1H_Ranged_Aiming", "2H_Ranged_Aiming"]

## Instansiasi model, sembunyikan senjata/aksesori yang tidak dipakai, skala ke tinggi [height] meter.
## Hasil: {"root": Node3D, "anim": AnimationPlayer, "meshes": Array[MeshInstance3D]}
static func load_model(path: String, hide: Array, height: float) -> Dictionary:
	var out := {"root": null, "anim": null, "meshes": []}
	if not ResourceLoader.exists(path):
		return out
	var ps: PackedScene = load(path)
	var inst: Node3D = ps.instantiate()
	var holder := Node3D.new()
	holder.add_child(inst)
	for n in hide:
		var c := inst.find_child(n, true, false)
		if c and c is Node3D:
			(c as Node3D).visible = false
	var meshes: Array = []
	_collect(inst, meshes)
	out["meshes"] = meshes
	var ap := inst.find_child("AnimationPlayer", true, false)
	if ap is AnimationPlayer:
		out["anim"] = ap
		for a in LOOPS:
			if (ap as AnimationPlayer).has_animation(a):
				(ap as AnimationPlayer).get_animation(a).loop_mode = Animation.LOOP_LINEAR
	# Skala ke tinggi yang diminta dari AABB mesh (kaki di y=0). Model menghadap +Z.
	var tall := _height(inst, Transform3D.IDENTITY)
	if tall < 0.1:
		tall = 2.4
	inst.scale = Vector3.ONE * (height / tall)
	out["root"] = holder
	return out

static func _height(n: Node, xf: Transform3D) -> float:
	var t := xf
	if n is Node3D:
		t = xf * (n as Node3D).transform
	var top := 0.0
	if n is MeshInstance3D and (n as MeshInstance3D).visible and (n as MeshInstance3D).mesh:
		var bb: AABB = t * (n as MeshInstance3D).mesh.get_aabb()
		top = bb.end.y
	for c in n.get_children():
		top = maxf(top, _height(c, t))
	return top

## Mainkan animasi pertama yang ada dari daftar.
static func play_any(anim: AnimationPlayer, names: Array, blend := 0.15, speed := 1.0, restart := false) -> String:
	if anim == null:
		return ""
	for n in names:
		if anim.has_animation(n):
			play(anim, n, blend, speed, restart)
			return n
	return ""

## Pasang model senjata (glTF) ke tulang "handslot.r"/"handslot.l" pada Skeleton3D model.
static func attach(root: Node, bone: String, path: String) -> void:
	if root == null or not ResourceLoader.exists(path):
		return
	var sk := root.find_child("Skeleton3D", true, false)
	if not (sk is Skeleton3D):
		for c in root.find_children("*", "Skeleton3D", true, false):
			sk = c
			break
	if not (sk is Skeleton3D) or (sk as Skeleton3D).find_bone(bone) < 0:
		return
	var ba := BoneAttachment3D.new()
	ba.bone_name = bone
	sk.add_child(ba)
	var ps: PackedScene = load(path)
	ba.add_child(ps.instantiate())

static func _collect(n: Node, out: Array) -> void:
	if n is MeshInstance3D and (n as MeshInstance3D).visible:
		out.append(n)
	for c in n.get_children():
		_collect(c, out)

## Warnai ulang model (duplikat material agar tidak memengaruhi model lain).
static func tint(meshes: Array, col: Color) -> void:
	for m in meshes:
		var mi := m as MeshInstance3D
		if mi.mesh == null:
			continue
		for i in mi.mesh.get_surface_count():
			var mat := mi.get_active_material(i)
			if mat is StandardMaterial3D:
				var d: StandardMaterial3D = mat.duplicate()
				d.albedo_color = d.albedo_color * col
				mi.set_surface_override_material(i, d)

static func play(anim: AnimationPlayer, name: String, blend := 0.15, speed := 1.0, restart := false) -> void:
	if anim == null or not anim.has_animation(name):
		return
	if anim.current_animation == name and not restart:
		anim.speed_scale = speed
		return
	anim.play(name, blend)
	anim.speed_scale = speed
	if restart:
		anim.seek(0.0, true)
