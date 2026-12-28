extends Node
## Pratinjau karakter 3D untuk jendela KARAKTER (seperti layar perlengkapan MMO):
## SubViewport dengan dunia sendiri, latar transparan, model kelas pemain yang bisa diputar.
## HUD menggambar teksturnya; dibuat saat jendela dibuka dan dibebaskan saat ditutup.

const Chars = preload("res://scripts/chars.gd")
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
	cam.position = Vector3(0, 1.05, 4.6)
	cam.look_at(Vector3(0, 0.95, 0))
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
	var d: Dictionary = Chars.load_model("res://assets/chars/%s.glb" % str(cls_data["model"]), cls_data["hide"], 1.8)
	if d["root"]:
		model = d["root"]
		anim = d["anim"]
		pivot.add_child(model)
		if cls == "CLERIC":
			Chars.tint(d["meshes"], Color(1.15, 1.1, 1.0))
		Chars.play_any(anim, ["Idle", "Idle_B"])
	set_hidden(hidden)

## Tampilan helm/perisai mengikuti pilihan sembunyikan (status tetap berlaku).
func set_hidden(hidden: Array) -> void:
	apply_hidden(model, _hide_base, hidden)

## Dipakai juga oleh pemain: hanya aksesori yang memang dipakai kelas (tidak ada di daftar hide bawaan).
static func apply_hidden(m: Node3D, base_hide: Array, hidden: Array) -> void:
	if m == null:
		return
	for n in HELMS + SHIELDS:
		if base_hide.has(n):
			continue
		var c := m.find_child(n, true, false)
		if c is Node3D:
			var key := "HEAD" if HELMS.has(n) else "SHIELD"
			(c as Node3D).visible = not hidden.has(key)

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
