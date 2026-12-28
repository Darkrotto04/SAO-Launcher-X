extends Node
## Mode --bake (CI): render potret 3D tiap kelas dari 16 sudut (latar transparan, WebP)
## ke folder $SAO_BAKE. Launcher memakainya di layar pilih akun & pembuatan karakter
## (geser = putar model). Selesai lalu keluar.

const Chars = preload("res://scripts/chars.gd")
const PlayerScript = preload("res://scripts/player.gd")
const CharView = preload("res://scripts/charview.gd")
const ANGLES := 16
const SIZE := Vector2i(420, 460)

func _ready() -> void:
	_run.call_deferred()

func _run() -> void:
	var out := OS.get_environment("SAO_BAKE")
	if out == "":
		out = "user://bake"
	DirAccess.make_dir_recursive_absolute(out)
	var vp := SubViewport.new()
	vp.size = SIZE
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
	var count := 0
	for cls in PlayerScript.CLASSES.keys():
		var cd: Dictionary = PlayerScript.CLASSES[cls]
		var d: Dictionary = Chars.load_model("res://assets/chars/%s.glb" % str(cd["model"]), cd["hide"], 1.8)
		if d["root"] == null:
			print("BAKE skip %s (model tidak ada)" % cls)
			continue
		var m: Node3D = d["root"]
		pivot.add_child(m)
		if cls == "CLERIC":
			Chars.tint(d["meshes"], Color(1.15, 1.1, 1.0))
		var look := {"ARMOR": "COMMON", "SHIELD": "COMMON", "HEAD": "COMMON"}
		var hidden := ["HEAD"] if cls in ["SWORDSMAN", "ARCHER", "ASSASSIN"] else []
		CharView.apply_gear(m, cd["hide"], look, hidden)
		var anim: AnimationPlayer = d["anim"]
		if anim:
			var a := "Idle" if anim.has_animation("Idle") else ""
			if a != "":
				anim.play(a)
				anim.seek(0.6, true)
				anim.pause()
		for i in ANGLES:
			pivot.rotation.y = TAU * float(i) / float(ANGLES)
			await RenderingServer.frame_post_draw
			if i == 0:
				await RenderingServer.frame_post_draw
			var img := vp.get_texture().get_image()
			var path := "%s/%s_%d.webp" % [out, str(cls).to_lower(), i]
			var err := img.save_webp(path, true, 0.85)
			if err != OK:
				print("BAKE gagal simpan %s (%d)" % [path, err])
			else:
				count += 1
		m.queue_free()
		await get_tree().process_frame
	print("BAKE OK %d" % count)
	get_tree().quit()
