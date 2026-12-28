extends Node
## Potret 3D karakter pemain (tampilan Change Look + perlengkapan) dari 16 sudut, disimpan ke
## folder dari launcher (sesi "portraitDir"). Launcher memakainya di layar pilih akun.
## Render di SubViewport terpisah, satu sudut per frame, lalu node ini menghapus dirinya.

const Chars = preload("res://scripts/chars.gd")
const PlayerScript = preload("res://scripts/player.gd")
const CharView = preload("res://scripts/charview.gd")
const Look = preload("res://scripts/look.gd")
const ANGLES := 16

## Model lengkap kelas + tampilan + perlengkapan dari sesi (dipakai juga oleh mode pratinjau).
static func build_model(s: Dictionary) -> Dictionary:
	var cls := str(s.get("cls", "KNIGHT")).to_upper()
	if not PlayerScript.CLASSES.has(cls):
		cls = "KNIGHT"
	var cd: Dictionary = PlayerScript.CLASSES[cls]
	var d: Dictionary = Chars.load_model("res://assets/chars/%s.glb" % str(cd["model"]), cd["hide"], 1.8)
	if d["root"] == null:
		return d
	if cls == "CLERIC":
		Chars.tint(d["meshes"], Color(1.15, 1.1, 1.0))
	Look.apply(d["root"], s.get("look", {}), cls)
	var hid = s.get("hidden", [])
	CharView.apply_gear(d["root"], cd["hide"], CharView.gear_look(s), hid if hid is Array else [])
	d["cls"] = cls
	return d

func run(s: Dictionary, dir: String) -> void:
	if dir == "":
		queue_free()
		return
	DirAccess.make_dir_recursive_absolute(dir)
	var vp := SubViewport.new()
	vp.size = Vector2i(420, 460)
	vp.transparent_bg = true
	vp.own_world_3d = true
	vp.msaa_3d = Viewport.MSAA_2X
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	add_child(vp)
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_CLEAR_COLOR
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.78, 0.82, 0.95)
	e.ambient_light_energy = 0.85
	e.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.environment = e
	vp.add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation = Vector3(deg_to_rad(-35), deg_to_rad(25), 0)
	sun.light_energy = 1.35
	vp.add_child(sun)
	var rim := DirectionalLight3D.new()
	rim.rotation = Vector3(deg_to_rad(-12), deg_to_rad(200), 0)
	rim.light_energy = 0.8
	rim.light_color = Color(0.6, 0.8, 1.0)
	vp.add_child(rim)
	var cam := Camera3D.new()
	cam.fov = 30.0
	cam.position = Vector3(0, 1.0, 5.3)
	cam.look_at(Vector3(0, 0.92, 0))
	vp.add_child(cam)
	var pivot := Node3D.new()
	vp.add_child(pivot)
	var d := build_model(s)
	if d["root"] == null:
		queue_free()
		return
	pivot.add_child(d["root"])
	var anim: AnimationPlayer = d["anim"]
	if anim and anim.has_animation("Idle"):
		anim.play("Idle")
		anim.seek(0.6, true)
		anim.pause()
	for i in ANGLES:
		pivot.rotation.y = TAU * float(i) / float(ANGLES)
		await RenderingServer.frame_post_draw
		if i == 0:
			await RenderingServer.frame_post_draw
		var img := vp.get_texture().get_image()
		img.save_webp("%s/%d.webp" % [dir, i], true, 0.85)
	queue_free()
