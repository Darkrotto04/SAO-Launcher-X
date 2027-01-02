extends Node
## Mode --bake (CI): potret model 3D tiap kelas untuk pria dan wanita dari 16 sudut (latar transparan, WebP)
## ke folder $SAO_BAKE: <kelas>_<m|f>_<i>.webp dan wajahnya <kelas>_<m|f>_head.webp. Launcher memakainya di
## layar pembuatan karakter (geser = putar model). Selesai lalu keluar.

const PlayerScript = preload("res://scripts/player.gd")
const Vroid = preload("res://scripts/vroid.gd")
const ANGLES := 16
const SIZE := Vector2i(880, 800)
const Portrait = preload("res://scripts/portrait.gd")

func _ready() -> void:
	_run.call_deferred()

func _run() -> void:
	var out := OS.get_environment("SAO_BAKE")
	if out == "":
		out = "user://bake"
	DirAccess.make_dir_recursive_absolute(out)
	var vp := SubViewport.new()
	vp.size = SIZE * 2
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
	Portrait.frame_body(cam)
	vp.add_child(cam)
	var pivot := Node3D.new()
	vp.add_child(pivot)
	var count := 0
	for cls in PlayerScript.CLASSES.keys():
		for v in _variants(str(cls)):
			var g: String = v[0]
			var race: String = v[1]
			var d: Dictionary = Portrait.build_model({"cls": cls, "look": {"gender": g, "race": race}})
			if d["root"] == null:
				print("BAKE skip %s (model tidak ada)" % cls)
				continue
			var m: Node3D = d["root"]
			pivot.add_child(m)
			var anim: AnimationPlayer = d["anim"]
			if anim and anim.has_animation("Idle"):
				anim.play("Idle")
				anim.seek(0.6, true)
				anim.pause()
			Portrait.frame_body(cam)
			# pose tangan dan rambut perlu beberapa frame untuk tenang
			for i in 14:
				await RenderingServer.frame_post_draw
			var key := "%s/%s_%s" % [out, str(cls).to_lower(), "f" if g == "FEMALE" else "m"]
			if race != "HUMAN":
				key += "_" + race.to_lower()
			for i in range(0, ANGLES, 1 if race == "HUMAN" else 2):
				pivot.rotation.y = TAU * float(i) / float(ANGLES)
				await RenderingServer.frame_post_draw
				if i == 0:
					await RenderingServer.frame_post_draw
				count += _save(vp, "%s_%d.webp" % [key, i], SIZE)
			var vr := Vroid.of(m)
			if vr and race == "HUMAN":
				var hy := float(vr.call("head_height"))
				# bingkai sama dengan head.webp di portrait.gd, jadi launcher bisa memakai keduanya bergantian
				pivot.rotation.y = 0.22
				vr.set("show_arms", false)
				vr.set("vanish", true)
				vr.set("sheath", 1.0)
				vr.set("sheath_goal", 1.0)
				var mid := hy + Portrait.HEAD_SPAN * 0.5 - Portrait.HEAD_BELOW
				vp.size = Portrait.HEAD_SIZE
				cam.projection = Camera3D.PROJECTION_ORTHOGONAL
				cam.size = Portrait.HEAD_SPAN
				cam.look_at_from_position(Vector3(0, mid, 2.0), Vector3(0, mid, 0))
				for i in 3:
					await RenderingServer.frame_post_draw
				_save(vp, key + "_head.webp", Vector2i(360, 360))
				vp.size = SIZE * 2
				cam.projection = Camera3D.PROJECTION_PERSPECTIVE
			m.queue_free()
			await get_tree().process_frame
	print("BAKE OK %d" % count)
	get_tree().quit()

## Ras lain hanya 8 sudut (Char3dFrames.frame di launcher). Dwarf hanya Knight.
func _variants(cls: String) -> Array:
	var out := []
	for g in ["MALE", "FEMALE"]:
		for r in ["HUMAN", "ELF", "DEMON", "BEASTKIN"] + (["DWARF"] if cls == "KNIGHT" else []):
			out.append([g, r])
	return out

func _save(vp: SubViewport, path: String, to: Vector2i) -> int:
	var im := vp.get_texture().get_image()
	im.resize(to.x, to.y, Image.INTERPOLATE_LANCZOS)
	var err := im.save_webp(path, true, 0.86)
	if err != OK:
		print("BAKE gagal simpan %s (%d)" % [path, err])
	return 1 if err == OK else 0
