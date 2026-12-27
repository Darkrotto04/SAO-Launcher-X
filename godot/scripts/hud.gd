extends Control
## HUD sentuh multi-jari bergaya SAO: joystick mengambang (kiri), tombol SERANG / SKILL / HINDAR (kanan),
## geser untuk memutar kamera, cubit untuk zoom, bar HP/MP, bingkai target, minimap, toast, banner area.
## Digambar sendiri dengan _draw (tanpa node UI) agar ringan.

var main: Node
var move := Vector2.ZERO
var attack_held := false

var _touch := {}           # index -> {"role", "pos", "start"}
var _joy_origin := Vector2.ZERO
var _joy_knob := Vector2.ZERO
var _pinch_d := -1.0
var _toast := ""
var _toast_t := 0.0
var _banner := ""
var _banner_sub := ""
var _banner_t := 0.0
var _feed: Array = []      # [text, t]
var _font: Font
var loading := false
var _dlg: Dictionary = {}       # {title, text, opts: Array[String]}
var _stor := false
var _fade := 0.0
var loading_text := ""

const JOY_R := 90.0
const UI_BG := Color(0.03, 0.05, 0.1, 0.55)
const UI_LINE := Color(0.75, 0.9, 1.0, 0.85)
const GOLD := Color(1.0, 0.82, 0.35)

func _ready() -> void:
	set_anchors_preset(Control.PRESET_FULL_RECT)
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_font = ThemeDB.fallback_font

func _sz() -> Vector2:
	return get_viewport_rect().size

# Tata letak tombol (pusat, jari-jari)
func _btn(id: String) -> Array:
	var s := _sz()
	match id:
		"attack": return [Vector2(s.x - 140, s.y - 140), 80.0]
		"skill": return [Vector2(s.x - 285, s.y - 105), 52.0]
		"dodge": return [Vector2(s.x - 255, s.y - 250), 46.0]
		"exit": return [Vector2(s.x - 50, 46), 32.0]
		"gfx": return [Vector2(s.x - 125, 46), 32.0]
		"act": return [Vector2(s.x - 118, s.y - 300), 44.0]
	return [Vector2(-999, -999), 0.0]

const BUTTONS := ["attack", "skill", "dodge", "exit", "gfx", "act"]

func _hit_button(p: Vector2) -> String:
	for b in BUTTONS:
		if b == "act" and str(main.get("interact_label")) == "":
			continue
		var d: Array = _btn(b)
		if p.distance_to(d[0]) <= float(d[1]) + 14.0:
			return b
	return ""

func toast(t: String) -> void:
	_toast = t
	_toast_t = 2.6

func banner(title: String, sub: String) -> void:
	_banner = title
	_banner_sub = sub
	_banner_t = 3.5

func feed(t: String) -> void:
	_feed.append([t, 3.2])
	if _feed.size() > 5:
		_feed.pop_front()

# ---------------------------------------------------------------------------
# Input sentuh
# ---------------------------------------------------------------------------

func _input(ev: InputEvent) -> void:
	if loading:
		return
	if ev is InputEventScreenTouch:
		var t := ev as InputEventScreenTouch
		if t.pressed:
			_press(t.index, t.position)
		else:
			_release(t.index)
	elif ev is InputEventScreenDrag:
		var d := ev as InputEventScreenDrag
		_drag(d.index, d.position, d.relative)
	elif ev is InputEventKey:
		# kibor untuk uji di desktop
		var k := ev as InputEventKey
		if not k.pressed or k.echo:
			return
		match k.keycode:
			KEY_J: main.call("on_button", "attack")
			KEY_K: main.call("on_button", "skill")
			KEY_L: main.call("on_button", "dodge")

# ---------------------------------------------------------------------------
# Dialog pilihan, panel penyimpanan, layar tidur
# ---------------------------------------------------------------------------

func show_dialog(title: String, text: String, opts: Array) -> void:
	_dlg = {"title": title, "text": text, "opts": opts}
	move = Vector2.ZERO
	attack_held = false
	_touch.clear()

func hide_dialog() -> void:
	_dlg = {}

func show_storage() -> void:
	_stor = true
	move = Vector2.ZERO
	attack_held = false
	_touch.clear()

func hide_storage() -> void:
	_stor = false

func fade_sleep() -> void:
	_fade = 1.0

func _dlg_layout() -> Dictionary:
	var s := _sz()
	var opts: Array = _dlg.get("opts", [])
	var w := minf(760.0, s.x - 80.0)
	var h := 170.0 + opts.size() * 58.0
	var panel := Rect2((s.x - w) * 0.5, (s.y - h) * 0.5, w, h)
	var rects := []
	for i in opts.size():
		rects.append(Rect2(panel.position.x + 30, panel.position.y + 150 + i * 58.0, w - 60, 48))
	return {"panel": panel, "opts": rects}

func _stor_keys() -> Array:
	var bag_keys: Array = Bridge.bag.keys()
	bag_keys.sort()
	var st: Dictionary = main.get("inn").call("storage")["items"]
	var st_keys: Array = st.keys()
	st_keys.sort()
	return [bag_keys.slice(0, 8), st_keys.slice(0, 8)]

func _stor_layout() -> Dictionary:
	var s := _sz()
	var w := minf(960.0, s.x - 60.0)
	var h := 560.0
	var panel := Rect2((s.x - w) * 0.5, (s.y - h) * 0.5, w, h)
	var keys := _stor_keys()
	var left := []
	var right := []
	for i in (keys[0] as Array).size():
		left.append(Rect2(panel.position.x + 20, panel.position.y + 90 + i * 50.0, w * 0.5 - 30, 44))
	for i in (keys[1] as Array).size():
		right.append(Rect2(panel.position.x + w * 0.5 + 10, panel.position.y + 90 + i * 50.0, w * 0.5 - 30, 44))
	var close := Rect2(panel.position.x + w * 0.5 - 110, panel.end.y - 64, 220, 48)
	return {"panel": panel, "left": left, "right": right, "close": close, "keys": keys}

func _modal_press(p: Vector2) -> bool:
	if not _dlg.is_empty():
		var lay := _dlg_layout()
		var rects: Array = lay["opts"]
		for i in rects.size():
			if (rects[i] as Rect2).has_point(p):
				main.call("dialog_choice", i)
				return true
		return true
	if _stor:
		var lay2 := _stor_layout()
		if (lay2["close"] as Rect2).has_point(p):
			_stor = false
			return true
		var keys: Array = lay2["keys"]
		for i in (lay2["left"] as Array).size():
			if (lay2["left"][i] as Rect2).has_point(p):
				main.call("storage_move", keys[0][i], true)
				return true
		for i in (lay2["right"] as Array).size():
			if (lay2["right"][i] as Rect2).has_point(p):
				main.call("storage_move", keys[1][i], false)
				return true
		return true
	return false

func _draw_modals() -> void:
	var s := _sz()
	if _fade > 0.0:
		draw_rect(Rect2(Vector2.ZERO, s), Color(0.0, 0.0, 0.03, clampf(_fade * 1.4, 0.0, 1.0)))
		_txt(Vector2(0, s.y * 0.5), "Zzz…", 46, Color(0.8, 0.85, 1.0, clampf(_fade * 1.6, 0.0, 1.0)), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	if not _dlg.is_empty():
		draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.35))
		var lay := _dlg_layout()
		var panel: Rect2 = lay["panel"]
		draw_rect(panel, Color(0.04, 0.07, 0.13, 0.94))
		draw_rect(panel, UI_LINE, false, 2.0)
		draw_rect(Rect2(panel.position, Vector2(panel.size.x, 46)), Color(0.12, 0.2, 0.32, 0.95))
		_txt(panel.position + Vector2(0, 32), str(_dlg["title"]), 24, GOLD, HORIZONTAL_ALIGNMENT_CENTER, panel.size.x)
		draw_multiline_string(_font, panel.position + Vector2(30, 80), str(_dlg["text"]), HORIZONTAL_ALIGNMENT_LEFT, panel.size.x - 60, 19, 3, Color(1, 1, 1))
		var rects: Array = lay["opts"]
		var opts: Array = _dlg["opts"]
		for i in rects.size():
			var r: Rect2 = rects[i]
			draw_rect(r, Color(0.15, 0.28, 0.42, 0.9))
			draw_rect(r, Color(0.6, 0.85, 1.0, 0.8), false, 1.5)
			_txt(r.position + Vector2(0, 31), str(opts[i]), 19, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)
	if _stor:
		draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.35))
		var lay2 := _stor_layout()
		var panel2: Rect2 = lay2["panel"]
		draw_rect(panel2, Color(0.04, 0.07, 0.13, 0.95))
		draw_rect(panel2, UI_LINE, false, 2.0)
		_txt(panel2.position + Vector2(0, 36), Bridge.t("Peti Penyimpanan · ketuk barang untuk memindahkan"), 22, GOLD, HORIZONTAL_ALIGNMENT_CENTER, panel2.size.x)
		_txt(panel2.position + Vector2(20, 76), Bridge.t("Tas"), 20, Color(0.8, 0.95, 1.0))
		_txt(panel2.position + Vector2(panel2.size.x * 0.5 + 10, 76), Bridge.t("Peti"), 20, Color(0.8, 0.95, 1.0))
		var keys: Array = lay2["keys"]
		var st: Dictionary = main.get("inn").call("storage")["items"]
		for i in (lay2["left"] as Array).size():
			var r: Rect2 = lay2["left"][i]
			var id: String = keys[0][i]
			draw_rect(r, Color(0.12, 0.2, 0.3, 0.9))
			_txt(r.position + Vector2(12, 29), "%s  ×%d  →" % [Bridge.item_name(id), int(Bridge.bag[id]["n"])], 18, Color(1, 1, 1))
		for i in (lay2["right"] as Array).size():
			var r2: Rect2 = lay2["right"][i]
			var id2: String = keys[1][i]
			draw_rect(r2, Color(0.2, 0.16, 0.1, 0.9))
			_txt(r2.position + Vector2(12, 29), "←  %s  ×%d" % [Bridge.item_name(id2), int(st[id2])], 18, Color(1, 1, 1))
		if (keys[0] as Array).is_empty():
			_txt(panel2.position + Vector2(20, 120), Bridge.t("(tas kosong)"), 17, Color(1, 1, 1, 0.6))
		if (keys[1] as Array).is_empty():
			_txt(panel2.position + Vector2(panel2.size.x * 0.5 + 10, 120), Bridge.t("(peti kosong)"), 17, Color(1, 1, 1, 0.6))
		var c: Rect2 = lay2["close"]
		draw_rect(c, Color(0.35, 0.15, 0.15, 0.9))
		_txt(c.position + Vector2(0, 32), Bridge.t("TUTUP"), 20, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, c.size.x)

func _press(idx: int, p: Vector2) -> void:
	if _modal_press(p):
		queue_redraw()
		return
	var b := _hit_button(p)
	if b != "":
		_touch[idx] = {"role": b, "pos": p}
		if b == "attack":
			attack_held = true
		main.call("on_button", b)
		queue_redraw()
		return
	var s := _sz()
	if p.x < s.x * 0.42 and p.y > s.y * 0.3 and not _has_role("joy"):
		_touch[idx] = {"role": "joy", "pos": p}
		_joy_origin = p
		_joy_knob = p
		move = Vector2.ZERO
	else:
		_touch[idx] = {"role": "cam", "pos": p}
		_pinch_d = -1.0
	queue_redraw()

func _release(idx: int) -> void:
	if not _touch.has(idx):
		return
	var role: String = _touch[idx]["role"]
	_touch.erase(idx)
	if role == "joy":
		move = Vector2.ZERO
	elif role == "attack":
		attack_held = _has_role("attack")
	elif role == "cam":
		_pinch_d = -1.0
	queue_redraw()

func _drag(idx: int, p: Vector2, rel: Vector2) -> void:
	if not _dlg.is_empty() or _stor:
		return
	if not _touch.has(idx):
		return
	var role: String = _touch[idx]["role"]
	_touch[idx]["pos"] = p
	if role == "joy":
		var v := p - _joy_origin
		if v.length() > JOY_R:
			# joystick ikut bergeser bila jari keluar lingkaran
			_joy_origin += v - v.normalized() * JOY_R
			v = p - _joy_origin
		_joy_knob = p
		move = v / JOY_R
	elif role == "cam":
		var cams := _role_points("cam")
		if cams.size() >= 2:
			var d: float = (cams[0] as Vector2).distance_to(cams[1])
			if _pinch_d > 0.0:
				main.get("cam").call("zoom", d / _pinch_d)
			_pinch_d = d
		else:
			main.get("cam").call("orbit", rel.x, rel.y)

func _has_role(r: String) -> bool:
	for k in _touch:
		if _touch[k]["role"] == r:
			return true
	return false

func _role_points(r: String) -> Array:
	var out := []
	for k in _touch:
		if _touch[k]["role"] == r:
			out.append(_touch[k]["pos"])
	return out

# ---------------------------------------------------------------------------
# Gambar
# ---------------------------------------------------------------------------

func _process(delta: float) -> void:
	_fade = maxf(_fade - delta * 0.4, 0.0)
	_toast_t = maxf(_toast_t - delta, 0.0)
	_banner_t = maxf(_banner_t - delta, 0.0)
	var i := 0
	while i < _feed.size():
		_feed[i][1] -= delta
		if _feed[i][1] <= 0.0:
			_feed.remove_at(i)
		else:
			i += 1
	queue_redraw()

func _txt(p: Vector2, t: String, size: int, col: Color, align := HORIZONTAL_ALIGNMENT_LEFT, width := -1.0) -> void:
	draw_string_outline(_font, p, t, align, width, size, 6, Color(0, 0, 0, 0.75))
	draw_string(_font, p, t, align, width, size, col)

func _bar(r: Rect2, frac: float, col: Color, label := "") -> void:
	draw_rect(r, Color(0, 0, 0, 0.55))
	var f := r
	f.size.x = r.size.x * clampf(frac, 0.0, 1.0)
	draw_rect(f, col)
	draw_rect(Rect2(f.position, Vector2(f.size.x, f.size.y * 0.4)), Color(1, 1, 1, 0.18))
	draw_rect(r, UI_LINE, false, 1.5)
	if label != "":
		_txt(r.position + Vector2(6, r.size.y - 3), label, int(r.size.y * 0.85), Color(1, 1, 1))

func _draw() -> void:
	var s := _sz()
	if loading:
		draw_rect(Rect2(Vector2.ZERO, s), Color(0.02, 0.03, 0.06, 1.0))
		_txt(Vector2(0, s.y * 0.5), loading_text, 34, UI_LINE, HORIZONTAL_ALIGNMENT_CENTER, s.x)
		var t := Time.get_ticks_msec() / 1000.0
		for k in 3:
			draw_circle(Vector2(s.x * 0.5 - 30 + k * 30, s.y * 0.5 + 40), 6.0 + 3.0 * sin(t * 6.0 + k), UI_LINE)
		return
	var p: Node3D = main.get("player")
	if p == null:
		return
	# --- bingkai pemain (kiri atas)
	var hp: int = p.get("hp")
	var mhp: int = p.get("max_hp")
	var mp: int = p.get("mp")
	var mmp: int = p.get("max_mp")
	draw_rect(Rect2(14, 12, 360, 86), UI_BG)
	draw_rect(Rect2(14, 12, 360, 86), Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.4), false, 1.0)
	_txt(Vector2(26, 38), "%s  ·  LV %d  ·  %s" % [p.get("display"), p.get("level"), p.get("cls")], 20, Color(1, 1, 1))
	var hp_col := Color(0.35, 0.9, 0.35)
	var fr := float(hp) / float(maxi(mhp, 1))
	if fr < 0.2:
		hp_col = Color(0.95, 0.25, 0.2)
	elif fr < 0.5:
		hp_col = Color(1.0, 0.8, 0.2)
	_bar(Rect2(26, 48, 330, 20), fr, hp_col, "HP %d / %d" % [hp, mhp])
	_bar(Rect2(26, 74, 330, 14), float(mp) / float(maxi(mmp, 1)), Color(0.3, 0.55, 1.0), "MP %d / %d" % [mp, mmp])
	# --- target (tengah atas)
	var tg: Node3D = main.get("target")
	if tg and is_instance_valid(tg) and tg.get("alive"):
		var w := 420.0
		var x := (s.x - w) * 0.5
		var rk: int = tg.get("rank")
		var col := Color(0.95, 0.25, 0.2) if rk == 0 else (Color(1.0, 0.5, 0.1) if rk == 2 else Color(0.8, 0.35, 1.0))
		var tag := "" if rk == 0 else (Bridge.t("BOSS") + " · " if rk == 2 else Bridge.t("MINI BOSS") + " · ")
		_txt(Vector2(x, 34), "%sLv%d %s" % [tag, tg.get("level"), tg.get("stats").get("name", "")], 20, Color(1, 1, 1) if rk == 0 else GOLD, HORIZONTAL_ALIGNMENT_CENTER, w)
		var bars := 3 if rk == 2 else 1
		var thp: float = float(tg.get("hp")) / float(maxi(int(tg.get("max_hp")), 1))
		for b in bars:
			var seg: float = clampf(thp * bars - (bars - 1 - b), 0.0, 1.0)
			_bar(Rect2(x, 42 + b * 14, w, 11), seg, col.darkened(0.12 * b))
	# --- minimap
	_draw_minimap(Rect2(s.x - 246, 88, 226, 162))
	# --- toast & banner & feed
	if _toast_t > 0.0:
		var a := clampf(_toast_t * 2.0, 0.0, 1.0)
		_txt(Vector2(0, s.y * 0.30), _toast, 26, Color(1, 0.9, 0.6, a), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	if _banner_t > 0.0:
		var a2 := clampf(minf(_banner_t, 3.5 - _banner_t) * 2.0, 0.0, 1.0)
		draw_rect(Rect2(s.x * 0.2, s.y * 0.16 - 44, s.x * 0.6, 84), Color(0, 0, 0, 0.45 * a2))
		draw_line(Vector2(s.x * 0.2, s.y * 0.16 + 40), Vector2(s.x * 0.8, s.y * 0.16 + 40), Color(GOLD.r, GOLD.g, GOLD.b, a2), 2.0)
		_txt(Vector2(0, s.y * 0.16), _banner, 40, Color(1, 1, 1, a2), HORIZONTAL_ALIGNMENT_CENTER, s.x)
		_txt(Vector2(0, s.y * 0.16 + 30), _banner_sub, 18, Color(0.85, 0.92, 1.0, a2), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	for k in _feed.size():
		var it: Array = _feed[k]
		_txt(Vector2(0, s.y - 60 - (_feed.size() - 1 - k) * 26), it[0], 20, Color(GOLD.r, GOLD.g, GOLD.b, clampf(it[1], 0.0, 1.0)), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	# --- gerbang
	var gp: float = main.get("gate_progress")
	if gp > 0.0:
		var c := Vector2(s.x * 0.5, s.y * 0.62)
		draw_arc(c, 42, -PI * 0.5, -PI * 0.5 + TAU * gp, 48, Color(0.4, 0.9, 1.0), 6.0)
		_txt(c + Vector2(-200, 70), "%s %s" % [Bridge.t("Menuju"), main.get("gate_name")], 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 400)
	# --- mati
	if not p.get("alive"):
		draw_rect(Rect2(Vector2.ZERO, s), Color(0.3, 0.0, 0.0, 0.35))
		_txt(Vector2(0, s.y * 0.45), Bridge.t("TUMBANG"), 54, Color(1, 0.4, 0.35), HORIZONTAL_ALIGNMENT_CENTER, s.x)
		_txt(Vector2(0, s.y * 0.45 + 46), "%s %d" % [Bridge.t("Bangkit dalam"), int(ceil(float(main.get("revive_t"))))], 24, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	if main.get("safe"):
		_txt(Vector2(26, 124), "◆ " + Bridge.t("Zona aman"), 18, Color(0.6, 1.0, 0.7))
	# --- joystick
	var jo := _joy_origin if _has_role("joy") else Vector2(170, s.y - 160)
	var jk := _joy_knob if _has_role("joy") else jo
	draw_circle(jo, JOY_R, Color(0.05, 0.1, 0.2, 0.35))
	draw_arc(jo, JOY_R, 0, TAU, 48, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.5), 2.0)
	draw_circle(jk, 36, Color(0.75, 0.9, 1.0, 0.55))
	draw_arc(jk, 36, 0, TAU, 32, Color(1, 1, 1, 0.8), 2.0)
	# --- tombol
	_draw_button("attack", Bridge.t("SERANG"), 0.0, Color(1.0, 0.5, 0.35))
	var sk: float = float(p.get("skill_cd")) / 7.0
	_draw_button("skill", Bridge.t("SKILL"), sk, p.get("cdata")["col"])
	_draw_button("dodge", Bridge.t("HINDAR"), float(p.get("dodge_cd")) / 1.0, Color(0.7, 0.9, 1.0))
	_draw_button("exit", Bridge.t("KELUAR"), 0.0, Color(1.0, 0.6, 0.6), 14)
	var il: String = main.get("interact_label")
	if il != "":
		_draw_button("act", Bridge.t(str(main.get("interact_button"))), 0.0, Color(0.45, 0.9, 1.0), 14)
		var ab: Array = _btn("act")
		var ac: Vector2 = ab[0]
		_txt(ac + Vector2(-220, -58), Bridge.t(il), 18, Color(0.8, 0.95, 1.0), HORIZONTAL_ALIGNMENT_RIGHT, 270)
	var q: int = main.get("quality")
	var qn: String = [Bridge.t("Hemat"), Bridge.t("Seimbang"), Bridge.t("Tinggi")][clampi(q, 0, 2)]
	_draw_button("gfx", qn, 0.0, Color(0.8, 0.85, 1.0), 13)
	_txt(Vector2(s.x - 260, 30 + 46), "FPS %d" % Engine.get_frames_per_second(), 14, Color(1, 1, 1, 0.6))
	_draw_modals()

func _draw_button(id: String, label: String, cd: float, col: Color, fsize := 20) -> void:
	var d: Array = _btn(id)
	var c: Vector2 = d[0]
	var r: float = d[1]
	var pressed := false
	for k in _touch:
		if _touch[k]["role"] == id:
			pressed = true
	draw_circle(c, r, Color(col.r * 0.25, col.g * 0.25, col.b * 0.3, 0.75 if pressed else 0.5))
	draw_arc(c, r, 0, TAU, 48, Color(col.r, col.g, col.b, 0.95), 3.0 if pressed else 2.0)
	draw_arc(c, r - 7, 0, TAU, 48, Color(1, 1, 1, 0.15), 1.0)
	if cd > 0.0:
		draw_arc(c, r * 0.5, -PI * 0.5, -PI * 0.5 + TAU * clampf(cd, 0.0, 1.0), 32, Color(0, 0, 0, 0.55), r)
	_txt(c + Vector2(-r, fsize * 0.35), label, fsize, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, r * 2.0)

func _draw_minimap(r0: Rect2) -> void:
	var wd: Node3D = main.get("world")
	if wd == null:
		return
	var W: float = wd.get("W")
	var H: float = wd.get("H")
	# tinggi bingkai mengikuti perbandingan peta
	var r := Rect2(r0.position, Vector2(r0.size.x, minf(r0.size.x * H / W, 200.0)))
	var tex: Texture2D = wd.get("minimap_tex")
	draw_rect(r.grow(3.0), Color(0.02, 0.05, 0.1, 0.45))
	if tex:
		draw_texture_rect(tex, r, false, Color(1, 1, 1, 0.88))
	else:
		draw_rect(r, Color(0.02, 0.06, 0.1, 0.6))
	draw_rect(r, UI_LINE, false, 1.5)
	var to_map := func(p: Vector3) -> Vector2:
		return r.position + Vector2((p.x / W + 0.5) * r.size.x, (p.z / H + 0.5) * r.size.y)
	var hub: Vector3 = wd.get("hub")
	draw_circle(to_map.call(hub), 3.0, Color(0.6, 1.0, 0.7))
	var tw = wd.get("town")
	if tw != null:
		for it in tw.interacts:
			draw_circle(to_map.call(it["pos"]), 2.5, Color(0.45, 0.9, 1.0))
		for v in tw.villagers:
			draw_circle(to_map.call((v["node"] as Node3D).position), 1.5, Color(1.0, 1.0, 0.85))
	for g in wd.get("gates"):
		var gc := Color(1.0, 0.3, 0.3) if g["locked"] else (GOLD if g["city"] else Color(0.35, 0.85, 1.0))
		draw_circle(to_map.call(g["pos"]), 5.0, gc)
	for m in main.get("monsters"):
		var mn: Node3D = m
		if not mn.get("alive"):
			continue
		var rk: int = mn.get("rank")
		draw_circle(to_map.call(mn.position), 2.0 if rk == 0 else 4.0, Color(1.0, 0.3, 0.25) if rk == 0 else Color(1.0, 0.6, 0.1))
	var p: Node3D = main.get("player")
	var pp: Vector2 = to_map.call(p.position)
	var y: float = p.get("yaw")
	var f := Vector2(sin(y), cos(y))
	var side := Vector2(f.y, -f.x)
	draw_colored_polygon(PackedVector2Array([pp + f * 8.0, pp - f * 5.0 + side * 5.0, pp - f * 5.0 - side * 5.0]), Color(1, 1, 1))
	_txt(r.position + Vector2(0, r.size.y + 18), Bridge.t(str(wd.get("area").get("name", ""))), 15, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)
