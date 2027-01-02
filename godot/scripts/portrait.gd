extends Node
## Potret 3D karakter pemain (tampilan Change Look + perlengkapan) dari 16 sudut, disimpan ke
## folder dari launcher (sesi "portraitDir"). Launcher memakainya di layar pilih akun.
## Render di SubViewport terpisah, satu sudut per frame, lalu node ini menghapus dirinya.

const Chars = preload("res://scripts/chars.gd")
const PlayerScript = preload("res://scripts/player.gd")
const CharView = preload("res://scripts/charview.gd")
const Vroid = preload("res://scripts/vroid.gd")
const ANGLES := 16
## Naikkan bersama Char3dFrames.VERSION (SaoChar3d.kt) bila model/bingkai berubah: potret lama dibuat ulang.
const VERSION := "11"
const SIZE := Vector2i(1760, 1600)   # hd_<i>.webp: jendela status setinggi layar, bisa di-zoom
const SMALL := Vector2i(704, 640)    # <i>.webp: kartu akun dan jendela kecil
## head.webp: kepala + leher. Tinggi gambar (m) dan letak dagu dipakai OwnHead (SaoChar3d.kt) untuk
## menaruh wajah di lingkaran dengan rambut keluar di atasnya; ubah keduanya bersama.
const HEAD_SIZE := Vector2i(640, 640)
const HEAD_SPAN := 0.50
const HEAD_BELOW := 0.19   # tepi bawah gambar di bawah tulang kepala (m)

## Kamera seluruh badan: kaki sampai ujung topi mengisi tinggi gambar.
static func frame_body(cam: Camera3D) -> void:
	cam.fov = 30.0
	var far := 4.15 if Vroid.available() else 5.3
	cam.look_at_from_position(Vector3(0, 1.06, far), Vector3(0, 1.02, 0))

## Model lengkap kelas + tampilan + perlengkapan dari sesi (dipakai juga oleh mode pratinjau).
static func build_model(s: Dictionary) -> Dictionary:
	var cls := str(s.get("cls", "KNIGHT")).to_upper()
	if not PlayerScript.CLASSES.has(cls):
		cls = "KNIGHT"
	var cd: Dictionary = PlayerScript.CLASSES[cls]
	var d: Dictionary = Vroid.build(cd, cls, s.get("look", {}))
	if d["root"] == null:
		return d
	var hid = s.get("hidden", [])
	CharView.apply_gear(d["root"], cd["hide"], CharView.gear_look(s), hid if hid is Array else [])
	if (d["root"] as Node).has_meta("vroid"):
		((d["root"] as Node).get_meta("vroid") as Node).set("show_arms", true)
	d["cls"] = cls
	return d

func run(s: Dictionary, dir: String) -> void:
	if dir == "":
		queue_free()
		return
	DirAccess.make_dir_recursive_absolute(dir)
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
	frame_body(cam)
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
	# tanda versi ditulis paling akhir: potret setengah jadi tidak pernah dipakai launcher
	DirAccess.remove_absolute(dir + "/ver.txt")
	# pose tangan & rambut perlu beberapa frame untuk tenang
	for i in 14:
		await RenderingServer.frame_post_draw
	var jobs := []
	for i in ANGLES:
		pivot.rotation.y = TAU * float(i) / float(ANGLES)
		await RenderingServer.frame_post_draw
		if i == 0:
			await RenderingServer.frame_post_draw
		# kompresi di utas lain supaya permainan tidak tersendat
		jobs.append(WorkerThreadPool.add_task(_save_body.bind(vp.get_texture().get_image(), dir, i)))
		if not Bridge.session.has("portraits"):
			await get_tree().process_frame
	# wajah dari dekat untuk potret bulat (tanpa helm)
	var v := Vroid.of(d["root"])
	if v:
		var cd: Dictionary = PlayerScript.CLASSES[d["cls"]]
		CharView.apply_gear(d["root"], cd["hide"], CharView.gear_look(s), ["HEAD", "PAULDRON"])
		# tanpa senjata: pedang yang dipanggul menutupi dagu
		v.set("show_arms", false)
		v.set("vanish", true)
		v.set("sheath", 1.0)
		v.set("sheath_goal", 1.0)
		pivot.rotation.y = 0.22
		vp.size = HEAD_SIZE
		var hy := float(v.call("head_height"))
		cam.projection = Camera3D.PROJECTION_ORTHOGONAL
		cam.size = HEAD_SPAN
		cam.look_at_from_position(Vector3(0, hy + HEAD_SPAN * 0.5 - HEAD_BELOW, 2.0), Vector3(0, hy + HEAD_SPAN * 0.5 - HEAD_BELOW, 0))
		for i in 3:
			await RenderingServer.frame_post_draw
		vp.get_texture().get_image().save_webp(dir + "/head.webp", true, 0.92)
	for j in jobs:
		while not WorkerThreadPool.is_task_completed(j):
			await get_tree().process_frame
		WorkerThreadPool.wait_for_task_completion(j)
	DirAccess.remove_absolute(dir + "/dirty")
	var f := FileAccess.open(dir + "/ver.txt", FileAccess.WRITE)
	if f:
		f.store_string(VERSION)
		f.close()
	queue_free()

static func _save_body(im: Image, dir: String, i: int) -> void:
	im.save_webp("%s/hd_%d.webp" % [dir, i], true, 0.86)
	im.resize(SMALL.x, SMALL.y, Image.INTERPOLATE_LANCZOS)
	im.save_webp("%s/%d.webp" % [dir, i], true, 0.85)
