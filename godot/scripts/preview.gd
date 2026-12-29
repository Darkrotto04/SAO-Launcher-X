extends Node3D
## Mode pratinjau 3D dari Change Look launcher (sesi "preview": true): model karakter dengan
## tampilan yang sedang diedit di atas panggung kristal. Geser = putar, cubit = zoom,
## tombol KEMBALI menutup dunia 3D. Potret 16 sudut disimpan ke portraitDir untuk launcher.

const Chars = preload("res://scripts/chars.gd")
const PortraitScript = preload("res://scripts/portrait.gd")

var pivot: Node3D
var model_root: Node3D
var target_y := 0.95
var cam_shift := 0.0       # >0 = model tampak di kiri layar (panel di kanan)
var cam: Camera3D
var anim: AnimationPlayer
var ui: Control
var yaw := 0.4
var dist := 5.2
var _touch := {}
var _back := Rect2()
var _pose := 0
const POSES := [["Idle"], ["2H_Melee_Idle", "Idle"], ["Running_A"], ["1H_Melee_Attack_Chop", "2H_Melee_Attack_Chop", "Spellcast_Shoot"], ["Cheer"]]
const POSE_NAMES := ["Santai", "Siaga", "Lari", "Serang", "Sorak"]

func _ready() -> void:
	var s: Dictionary = Bridge.session
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_COLOR
	e.background_color = Color(0.07, 0.1, 0.17)
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.75, 0.8, 0.95)
	e.ambient_light_energy = 0.9
	e.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	e.glow_enabled = true
	env.environment = e
	add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation = Vector3(deg_to_rad(-40), deg_to_rad(30), 0)
	sun.light_energy = 1.3
	sun.shadow_enabled = true
	add_child(sun)
	var rim := DirectionalLight3D.new()
	rim.rotation = Vector3(deg_to_rad(-10), deg_to_rad(200), 0)
	rim.light_energy = 0.8
	rim.light_color = Color(0.6, 0.8, 1.0)
	add_child(rim)
	# panggung kristal
	var base := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = 1.2
	cm.bottom_radius = 1.35
	cm.height = 0.18
	base.mesh = cm
	var bm := StandardMaterial3D.new()
	bm.albedo_color = Color(0.3, 0.55, 0.9, 0.8)
	bm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	bm.emission_enabled = true
	bm.emission = Color(0.3, 0.6, 1.0)
	bm.emission_energy_multiplier = 0.8
	base.material_override = bm
	base.position.y = -0.09
	add_child(base)
	var ring := MeshInstance3D.new()
	var tm := TorusMesh.new()
	tm.inner_radius = 1.45
	tm.outer_radius = 1.52
	ring.mesh = tm
	var rm := StandardMaterial3D.new()
	rm.albedo_color = Color(0.6, 0.85, 1.0)
	rm.emission_enabled = true
	rm.emission = Color(0.5, 0.8, 1.0)
	rm.emission_energy_multiplier = 2.0
	ring.material_override = rm
	add_child(ring)
	cam = Camera3D.new()
	cam.fov = 32.0
	add_child(cam)
	pivot = Node3D.new()
	add_child(pivot)
	# pratinjau tampilan: helm disembunyikan agar rambut & wajah terlihat
	var ps: Dictionary = s.duplicate()
	var hid: Array = (s.get("hidden", []) as Array).duplicate() if s.get("hidden", []) is Array else []
	if not hid.has("HEAD"):
		hid.append("HEAD")
	ps["hidden"] = hid
	var d: Dictionary = PortraitScript.build_model(ps)
	if d["root"]:
		model_root = d["root"]
		pivot.add_child(d["root"])
		anim = d["anim"]
		Chars.play_any(anim, ["Idle"])
	var layer := CanvasLayer.new()
	add_child(layer)
	ui = Control.new()
	ui.set_anchors_preset(Control.PRESET_FULL_RECT)
	ui.mouse_filter = Control.MOUSE_FILTER_IGNORE
	ui.draw.connect(_draw_ui)
	layer.add_child(ui)
	# potret untuk layar akun launcher
	var dir := str(s.get("portraitDir", ""))
	if dir != "" and not bool(s.get("creator", false)):
		var pb: Node = PortraitScript.new()
		add_child(pb)
		pb.call("run", s, dir)

var _frames := 0

func _process(delta: float) -> void:
	_frames += 1
	if Bridge.get("_preview_test") and _frames == 90:
		var dir := OS.get_environment("SAO_SHOTS")
		if dir != "":
			var img := get_viewport().get_texture().get_image()
			img.save_png(dir + ("/CREATOR.png" if bool(Bridge.session.get("creator", false)) else "/PREVIEW.png"))
		print("PREVIEW OK")
		get_tree().quit()
	pivot.rotation.y = yaw
	var target := Vector3(dist * cam_shift, target_y, 0)
	cam.position = target + Vector3(0, minf(0.25, dist * 0.06), dist)
	cam.look_at(target)
	ui.queue_redraw()

func _font() -> Font:
	return ThemeDB.fallback_font

func _pose_rect(i: int, sz: Vector2) -> Rect2:
	return Rect2(24, sz.y * 0.5 - 140 + i * 58, 150, 48)

func _draw_ui() -> void:
	var sz := ui.get_viewport_rect().size
	var f := _font()
	var nm := str(Bridge.session.get("name", ""))
	ui.draw_string(f, Vector2(28, 52), Bridge.t("PRATINJAU 3D"), HORIZONTAL_ALIGNMENT_LEFT, -1, 30, Color(1.0, 0.85, 0.4))
	ui.draw_string(f, Vector2(28, 84), nm, HORIZONTAL_ALIGNMENT_LEFT, -1, 20, Color(1, 1, 1, 0.8))
	ui.draw_string(f, Vector2(0, sz.y - 30), Bridge.t("Geser untuk memutar · cubit untuk zoom"), HORIZONTAL_ALIGNMENT_CENTER, sz.x, 18, Color(1, 1, 1, 0.6))
	for i in POSE_NAMES.size():
		var r := _pose_rect(i, sz)
		ui.draw_rect(r, Color(1.0, 0.8, 0.3, 0.9) if i == _pose else Color(0, 0, 0, 0.45))
		ui.draw_rect(r, Color(1, 1, 1, 0.35), false, 1.5)
		ui.draw_string(f, Vector2(r.position.x, r.position.y + 32), Bridge.t(POSE_NAMES[i]), HORIZONTAL_ALIGNMENT_CENTER, r.size.x, 20, Color(0.1, 0.06, 0) if i == _pose else Color(1, 1, 1))
	_back = Rect2(sz.x - 230, 24, 200, 56)
	ui.draw_rect(_back, Color(0.85, 0.62, 0.18, 0.95))
	ui.draw_string(f, Vector2(_back.position.x, _back.position.y + 37), Bridge.t("KEMBALI"), HORIZONTAL_ALIGNMENT_CENTER, _back.size.x, 24, Color(0.1, 0.06, 0))

func _input(ev: InputEvent) -> void:
	if ev is InputEventScreenTouch:
		var t := ev as InputEventScreenTouch
		if t.pressed:
			_touch[t.index] = t.position
			if _touch.size() == 1:
				if _back.has_point(t.position):
					Bridge.exit_world("")
					return
				var sz := ui.get_viewport_rect().size
				for i in POSE_NAMES.size():
					if _pose_rect(i, sz).has_point(t.position):
						_pose = i
						Chars.play_any(anim, POSES[i], 0.15, 1.0, true)
		else:
			_touch.erase(t.index)
	elif ev is InputEventScreenDrag:
		var g := ev as InputEventScreenDrag
		if _touch.size() >= 2 and _touch.has(g.index):
			var keys := _touch.keys()
			var other: Vector2 = _touch[keys[0] if keys[0] != g.index else keys[1]]
			var before := (_touch[g.index] as Vector2).distance_to(other)
			var after := g.position.distance_to(other)
			dist = clampf(dist * (before / maxf(after, 1.0)), 0.8, 8.0)
		else:
			yaw += g.relative.x * 0.01
		_touch[g.index] = g.position
	elif ev is InputEventMouseMotion and (ev as InputEventMouseMotion).button_mask != 0:
		yaw += (ev as InputEventMouseMotion).relative.x * 0.01
