extends Node
## Mode --bake (CI): render potret 3D tiap kelas dari 16 sudut (latar transparan, WebP)
## ke folder $SAO_BAKE. Launcher memakainya di layar pilih akun & pembuatan karakter
## (geser = putar model). Selesai lalu keluar.

const Chars = preload("res://scripts/chars.gd")
const PlayerScript = preload("res://scripts/player.gd")
const CharView = preload("res://scripts/charview.gd")
const Vroid = preload("res://scripts/vroid.gd")
const ANGLES := 16
## Tampilan contoh tiap kelas (dipakai sebelum karakter punya potret sendiri).
const LOOKS := {
	"SWORDSMAN": {"hair": "1C1C22", "eye": "2E7BE0", "outfit": "22262E", "style": "SPIKY", "eyeStyle": "SHARP"},
	"KNIGHT": {"hair": "E8C66A", "eye": "2BB3A0", "outfit": "1E3A6B", "style": "SHORT"},
	"ASSASSIN": {"hair": "C9CED6", "eye": "C2185B", "outfit": "5B2A86", "style": "MEDIUM", "eyeStyle": "CAT"},
	"ARCHER": {"hair": "5D3A1A", "eye": "8D5524", "outfit": "2E5E3A", "style": "PONYTAIL", "gender": "FEMALE", "expression": "SMILE"},
	"MAGE": {"hair": "2F6FD6", "eye": "7E57C2", "outfit": "5B2A86", "style": "LONG", "gender": "FEMALE", "eyeStyle": "SLEEPY"},
	"CLERIC": {"hair": "F48FB1", "eye": "F9A825", "outfit": "E8E8EC", "style": "TWIN_TAILS", "gender": "FEMALE", "expression": "SMILE"},
}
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
	# model anime lebih ramping: kamera lebih dekat agar mengisi bingkai
	var far := 4.5 if Vroid.available() else 5.3
	cam.look_at_from_position(Vector3(0, 1.0, far), Vector3(0, 0.96, 0))
	vp.add_child(cam)
	var pivot := Node3D.new()
	vp.add_child(pivot)
	var count := 0
	for cls in PlayerScript.CLASSES.keys():
		var cd: Dictionary = PlayerScript.CLASSES[cls]
		var d: Dictionary = Vroid.build(cd, cls, LOOKS.get(cls, {}))
		if d["root"] == null:
			print("BAKE skip %s (model tidak ada)" % cls)
			continue
		var m: Node3D = d["root"]
		pivot.add_child(m)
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
