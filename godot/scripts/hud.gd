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

# Tata letak tombol (pusat, jari-jari). Klaster kanan bawah: SERANG di tengah,
# skill dasar + 4 slot skill melingkar, HINDAR, potion HP/MP; menu kecil di bawah minimap.
const RING_R := 165.0

func _ring(c: Vector2, deg: float) -> Vector2:
	var a := deg_to_rad(deg)
	return c + Vector2(cos(a), -sin(a)) * RING_R

const MAP_W := 206.0
## Dua baris ikon menu di kiri minimap (baris 1 fitur, baris 2 karakter), ditulis kanan ke kiri.
const MENU_ROW1 := ["event", "mall", "trade", "social", "settings", "exit"]
const MENU_ROW2 := ["status", "skills", "questm", "map", "bag"]
const MENU_ICON := {"status": "menu_status", "skills": "menu_skill", "questm": "menu_quest", "map": "menu_map", "settings": "menu_gfx",
	"exit": "menu_exit", "bag": "menu_bag", "event": "menu_event", "mall": "menu_mall", "trade": "menu_trade", "social": "menu_social"}
const MENU_LABEL := {"status": "STATUS", "skills": "SKILL", "questm": "QUEST", "map": "PETA", "settings": "SETELAN", "exit": "KELUAR",
	"bag": "TAS", "event": "EVENT", "mall": "MALL", "trade": "DAGANG", "social": "SOSIAL"}
const BASIC_ICON := {"SWORDSMAN": "flurry", "KNIGHT": "shield_bash", "ASSASSIN": "daggers", "ARCHER": "arrow_rain", "MAGE": "meteor", "CLERIC": "holy_light"}
const EFF_ICON := {"HEAL": "heal", "GUARD": "heal", "DEF_UP": "aegis", "TAUNT_DEF": "taunt", "ATK_UP": "rage", "BLESS": "rage", "DASH": "dash", "DASH_STUN": "dash", "POISON": "poison", "STUN": "shield_bash"}
const AIMABLE := ["skill", "s1", "s2", "s3", "s4"]

func _map_rect() -> Rect2:
	return Rect2(_sz().x - MAP_W - 12.0, 10.0, MAP_W, _map_h())

func _map_h() -> float:
	var wd: Node3D = main.get("world") if main else null
	if wd == null:
		return 150.0
	return minf(MAP_W * float(wd.get("H")) / maxf(float(wd.get("W")), 1.0), 160.0)

## Tata letak dihitung tiap frame (slot skill pendukung pindah ke bar bawah).
var _lay := {}

func _slot_is_support(i: int) -> bool:
	var p: Node3D = main.get("player")
	if p == null:
		return false
	var d = (p.get("slots") as Array)[i]
	return d is Dictionary and float(d.get("mul", 1.0)) <= 0.0

func _layout() -> void:
	var s := _sz()
	_lay.clear()
	var c := Vector2(s.x - 122, s.y - 122)
	_lay["attack"] = [c, 70.0]
	# skill serangan di busur: skill dasar dulu lalu slot serangan
	var arc_ids := ["skill"]
	var bar_ids := []
	for i in 4:
		var id := "s%d" % (i + 1)
		if _slot_is_support(i):
			bar_ids.append(id)
		else:
			arc_ids.append(id)
	var angs := [180.0, 148.0, 116.0, 84.0, 52.0]
	for k in arc_ids.size():
		_lay[arc_ids[k]] = [_ring(c, angs[k]), 40.0 if arc_ids[k] != "skill" else 44.0]
	_lay["dodge"] = [_ring(c, 212.0) + Vector2(10, -6), 34.0]
	# bar bawah horizontal: buff/pendukung + potion
	bar_ids.append("hp")
	bar_ids.append("mp")
	var bw := 70.0
	var x0 := s.x * 0.5 - (bar_ids.size() - 1) * bw * 0.5 + 40.0
	for k in bar_ids.size():
		_lay[bar_ids[k]] = [Vector2(x0 + k * bw, s.y - 44.0), 30.0]
	_lay["_bar"] = [Vector2(x0 - bw * 0.5 - 6, s.y - 82.0), Vector2(bar_ids.size() * bw + 12, 76.0)]
	var mr := _map_rect()
	for k in MENU_ROW1.size():
		_lay[MENU_ROW1[k]] = [Vector2(mr.position.x - 34.0 - (MENU_ROW1.size() - 1 - k) * 56.0, 34.0), 21.0]
	for k in MENU_ROW2.size():
		_lay[MENU_ROW2[k]] = [Vector2(mr.position.x - 34.0 - (MENU_ROW2.size() - 1 - k) * 56.0, 98.0), 21.0]
	_lay["act"] = [Vector2(s.x - 250, s.y - 360), 42.0]
	_lay["left_x"] = [Vector2(20, _left_y0() + 12), 13.0]

func _btn(id: String) -> Array:
	if _lay.is_empty():
		_layout()
	return _lay.get(id, [Vector2(-999, -999), 0.0])

const BUTTONS := ["attack", "skill", "s1", "s2", "s3", "s4", "dodge", "hp", "mp", "event", "mall", "trade", "social", "settings", "exit",
	"status", "skills", "questm", "map", "bag", "act", "left_x"]

var _icons := {}

func _icon(n: String) -> Texture2D:
	if _icons.has(n):
		return _icons[n]
	var path := "res://assets/icons/%s.png" % n
	var t: Texture2D = load(path) if ResourceLoader.exists(path) else null
	_icons[n] = t
	return t

func _hit_button(p: Vector2) -> String:
	for b in BUTTONS:
		if b == "act" and str(main.get("interact_label")) == "":
			continue
		var d: Array = _btn(b)
		if p.distance_to(d[0]) <= float(d[1]) + 10.0:
			return b
	return ""

# panel kiri & panel besar
var panel := ""            # "", "status", "bag", "map", "skills", "settings", "mall", "trade", "social", "event"
var quest_open := true
var _aim := {}             # touch index -> {"id", "start", "vec"}
var _chat: Array = []      # log [text, warna, umur]

func toggle_panel(id: String) -> void:
	if id == "quest" or id == "questm" or id == "left_x":
		quest_open = not quest_open
		return
	panel = "" if panel == id else id
	move = Vector2.ZERO
	attack_held = false

func chat(t: String, col := Color(1, 1, 1)) -> void:
	_chat.append([t, col, 0.0])
	if _chat.size() > 6:
		_chat.pop_front()

func toast(t: String) -> void:
	_toast = t
	_toast_t = 2.6

func banner(title: String, sub: String) -> void:
	_banner = title
	_banner_sub = sub
	_banner_t = 3.5

func feed(t: String) -> void:
	chat(t, GOLD)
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
	if _modal_press(p) or _panel_press(p):
		queue_redraw()
		return
	var b := _hit_button(p)
	if b != "":
		_touch[idx] = {"role": b, "pos": p, "start": p}
		if b in AIMABLE:
			# skill: ketuk = cast biasa, geser = bidik arah/area lalu lepas untuk cast
			_aim[idx] = {"id": b, "start": _btn(b)[0], "vec": Vector2.ZERO}
			queue_redraw()
			return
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
	var tstart: Vector2 = _touch[idx].get("start", _touch[idx]["pos"])
	var tpos: Vector2 = _touch[idx]["pos"]
	_touch.erase(idx)
	if _aim.has(idx):
		var a: Dictionary = _aim[idx]
		_aim.erase(idx)
		main.call("aim_hide")
		if (a["vec"] as Vector2).length() > 28.0:
			main.call("cast_aimed", a["id"], a["vec"])
		else:
			main.call("on_button", a["id"])
		queue_redraw()
		return
	if role == "cam" and tstart.distance_to(tpos) < 12.0 and not _has_role("cam"):
		# ketuk di dunia = pilih target
		main.call("select_at_screen", tpos)
	if role == "joy":
		move = Vector2.ZERO
	elif role == "attack":
		attack_held = _has_role("attack")
	elif role == "cam":
		_pinch_d = -1.0
	queue_redraw()

func _drag(idx: int, p: Vector2, rel: Vector2) -> void:
	if not _dlg.is_empty() or _stor or panel != "":
		return
	if not _touch.has(idx):
		return
	var role: String = _touch[idx]["role"]
	_touch[idx]["pos"] = p
	if _aim.has(idx):
		var v: Vector2 = p - (_aim[idx]["start"] as Vector2)
		_aim[idx]["vec"] = v
		if v.length() > 28.0:
			main.call("aim_update", _aim[idx]["id"], v)
		else:
			main.call("aim_hide")
		return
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
	if main and main.get("player"):
		_layout()
	_fade = maxf(_fade - delta * 0.4, 0.0)
	for c in _chat:
		c[2] = float(c[2]) + delta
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
	_draw_player_frame(p, s)
	_draw_left(s)
	# --- target (tengah atas)
	var tg: Node3D = main.get("target")
	if tg and is_instance_valid(tg) and tg.get("alive"):
		var w := 360.0
		var x := s.x * 0.5 - 260.0
		var rk: int = tg.get("rank")
		var col := Color(0.95, 0.25, 0.2) if rk == 0 else (Color(1.0, 0.5, 0.1) if rk == 2 else Color(0.8, 0.35, 1.0))
		var tag := "" if rk == 0 else (Bridge.t("BOSS") + " · " if rk == 2 else Bridge.t("MINI BOSS") + " · ")
		_txt(Vector2(x, 34), "%sLv%d %s" % [tag, tg.get("level"), tg.get("stats").get("name", "")], 20, Color(1, 1, 1) if rk == 0 else GOLD, HORIZONTAL_ALIGNMENT_CENTER, w)
		var bars := 3 if rk == 2 else 1
		var thp: float = float(tg.get("hp")) / float(maxi(int(tg.get("max_hp")), 1))
		for b in bars:
			var seg: float = clampf(thp * bars - (bars - 1 - b), 0.0, 1.0)
			_bar(Rect2(x, 42 + b * 14, w, 11), seg, col.darkened(0.12 * b))
		var st := ""
		if float(tg.get("stun_t")) > 0.0:
			st += Bridge.t("PINGSAN") + "  "
		if float(tg.get("slow_t")) > 0.0:
			st += Bridge.t("LAMBAT") + "  "
		if float(tg.get("poison_t")) > 0.0:
			st += Bridge.t("RACUN")
		if st != "":
			_txt(Vector2(x, 42 + bars * 14 + 16), st, 15, Color(0.75, 1.0, 0.6), HORIZONTAL_ALIGNMENT_CENTER, w)
	# --- minimap + dua baris menu ikon
	var mr := _map_rect()
	_draw_minimap(mr)
	for id in MENU_ROW1 + MENU_ROW2:
		_draw_icon_button(id, MENU_ICON[id], 0.0, Bridge.t(MENU_LABEL[id]), 0)
	_txt(Vector2(mr.position.x, mr.end.y + 34), "FPS %d" % Engine.get_frames_per_second(), 12, Color(1, 1, 1, 0.45))
	# --- toast & banner
	if _toast_t > 0.0:
		var a := clampf(_toast_t * 2.0, 0.0, 1.0)
		_txt(Vector2(0, s.y * 0.30), _toast, 26, Color(1, 0.9, 0.6, a), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	if _banner_t > 0.0:
		var a2 := clampf(minf(_banner_t, 3.5 - _banner_t) * 2.0, 0.0, 1.0)
		draw_rect(Rect2(s.x * 0.2, s.y * 0.16 - 44, s.x * 0.6, 84), Color(0, 0, 0, 0.45 * a2))
		draw_line(Vector2(s.x * 0.2, s.y * 0.16 + 40), Vector2(s.x * 0.8, s.y * 0.16 + 40), Color(GOLD.r, GOLD.g, GOLD.b, a2), 2.0)
		_txt(Vector2(0, s.y * 0.16), _banner, 40, Color(1, 1, 1, a2), HORIZONTAL_ALIGNMENT_CENTER, s.x)
		_txt(Vector2(0, s.y * 0.16 + 30), _banner_sub, 18, Color(0.85, 0.92, 1.0, a2), HORIZONTAL_ALIGNMENT_CENTER, s.x)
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
	# --- joystick
	var jo := _joy_origin if _has_role("joy") else Vector2(170, s.y - 150)
	var jk := _joy_knob if _has_role("joy") else jo
	draw_circle(jo, JOY_R, Color(0.05, 0.1, 0.2, 0.35))
	draw_arc(jo, JOY_R, 0, TAU, 48, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.5), 2.0)
	draw_circle(jk, 36, Color(0.75, 0.9, 1.0, 0.55))
	draw_arc(jk, 36, 0, TAU, 32, Color(1, 1, 1, 0.8), 2.0)
	# --- bar bawah (buff/pendukung + potion) di belakang tombolnya
	var bar: Array = _btn("_bar")
	var br := Rect2(bar[0], bar[1])
	draw_rect(br, Color(0.02, 0.04, 0.08, 0.28))
	draw_line(br.position, br.position + Vector2(br.size.x, 0), Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.35), 1.5)
	# --- klaster tempur: lingkaran kaca transparan bergradasi + gambar
	var cls := str(p.get("cls"))
	_draw_glass("attack", "atk_" + cls.to_lower() + "_g", 0.0, 0, Color(1.0, 0.55, 0.35))
	_draw_glass("skill", str(BASIC_ICON.get(cls, "crossed_swords")) + "_g", float(p.get("skill_cd")) / 7.0, int(ceil(float(p.get("skill_cd")))), p.get("cdata")["col"])
	var sl: Array = p.get("slots")
	var scd: Array = p.get("slot_cd")
	for i in 4:
		var d = sl[i]
		var id := "s%d" % (i + 1)
		if d is Dictionary:
			var cd_total := maxf(float(d.get("cd", 6.0)), 0.1)
			var ic := str(d.get("icon", ""))
			if ic == "":
				ic = str(EFF_ICON.get(str(d.get("eff", "")), "crossed_swords"))
			var low_mp: bool = int(p.get("mp")) < int(d.get("mp", 0))
			_draw_glass(id, ic + "_g", float(scd[i]) / cd_total, int(ceil(float(scd[i]))), p.call("_skill_col", d), low_mp)
		else:
			_draw_glass(id, "plus_g", 0.0, 0, Color(0.6, 0.65, 0.7))
	_draw_glass("dodge", "dodge_g", float(p.get("dodge_cd")) / 1.0, 0, Color(0.6, 0.9, 1.0))
	var pc: float = float(p.get("potion_cd")) / 3.0
	_draw_glass("hp", "potion_hp_g", pc, 0, Color(1.0, 0.4, 0.4), false, _bag_n("hp_potion"))
	_draw_glass("mp", "potion_mp_g", pc, 0, Color(0.45, 0.6, 1.0), false, _bag_n("mp_potion"))
	# indikator bidik di tombol yang sedang ditarik
	for k in _aim:
		var a: Dictionary = _aim[k]
		var v: Vector2 = a["vec"]
		if v.length() > 28.0:
			var c0: Vector2 = a["start"]
			draw_line(c0, c0 + v.limit_length(150.0), Color(1, 0.85, 0.4, 0.8), 3.0)
			draw_circle(c0 + v.limit_length(150.0), 12, Color(1, 0.85, 0.4, 0.5))
	var il: String = main.get("interact_label")
	if il != "":
		_draw_button("act", Bridge.t(str(main.get("interact_button"))), 0.0, Color(0.45, 0.9, 1.0), 14)
		var ab: Array = _btn("act")
		var ac: Vector2 = ab[0]
		_txt(ac + Vector2(-220, -58), Bridge.t(il), 18, Color(0.8, 0.95, 1.0), HORIZONTAL_ALIGNMENT_RIGHT, 270)
	_draw_panel(s, p)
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
	var lines: PackedStringArray = label.split("\n")
	if lines.size() == 1 and label.length() > 9 and label.contains(" "):
		var cut := label.find(" ", label.length() / 2 - 2)
		if cut < 0:
			cut = label.rfind(" ")
		lines = PackedStringArray([label.substr(0, cut), label.substr(cut + 1)])
	var lh := fsize + 2.0
	var y0 := c.y + fsize * 0.35 - (lines.size() - 1) * lh * 0.5
	for li in lines.size():
		_txt(Vector2(c.x - r, y0 + li * lh), lines[li], fsize, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, r * 2.0)

## Tombol kaca: lingkaran transparan bergradasi (gelap di tepi, terang di tengah atas), cincin tipis
## berwarna, gambar tanpa lencana di tengah, putaran cooldown + angka, lencana jumlah.
func _draw_glass(id: String, icon: String, cd: float, cd_num: int, col: Color, dim := false, count := -1) -> void:
	var d: Array = _btn(id)
	var c: Vector2 = d[0]
	var r: float = d[1]
	if r <= 0.0:
		return
	var pressed := false
	for k in _touch:
		if _touch[k]["role"] == id:
			pressed = true
	var rr := r * (0.93 if pressed else 1.0)
	# gradasi radial: 10 lapis dari tepi ke tengah
	for k in 10:
		var t := float(k) / 9.0
		var rk := rr * (1.0 - t * 0.85)
		var a := lerpf(0.42, 0.10, t)
		var cc := Color(col.r * 0.18 + 0.02, col.g * 0.18 + 0.04, col.b * 0.2 + 0.08, a)
		draw_circle(c + Vector2(0, -rr * 0.12 * t), rk, cc)
	draw_circle(c + Vector2(0, -rr * 0.42), rr * 0.5, Color(1, 1, 1, 0.06))
	draw_arc(c, rr, 0, TAU, 56, Color(col.r, col.g, col.b, 0.9 if pressed else 0.65), 2.5 if pressed else 1.8, true)
	draw_arc(c, rr - 4.0, PI * 1.1, PI * 1.9, 24, Color(1, 1, 1, 0.28), 1.5, true)
	var tex := _icon(icon)
	if tex:
		var ir := rr * 0.78
		draw_texture_rect(tex, Rect2(c - Vector2(ir, ir), Vector2(ir * 2.0, ir * 2.0)), false, Color(0.5, 0.5, 0.55, 0.8) if dim else Color(1, 1, 1, 0.97))
	if cd > 0.0:
		var steps := 36
		var pts := PackedVector2Array([c])
		var a0 := -PI * 0.5
		var a1 := a0 + TAU * clampf(cd, 0.0, 1.0)
		for k in steps + 1:
			var aa := lerpf(a0, a1, float(k) / steps)
			pts.append(c + Vector2(cos(aa), sin(aa)) * rr)
		draw_colored_polygon(pts, Color(0, 0, 0, 0.5))
		if cd_num > 0:
			_txt(Vector2(c.x - rr, c.y + rr * 0.28), str(cd_num), int(rr * 0.7), Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, rr * 2.0)
	if count >= 0:
		var bc := c + Vector2(rr * 0.72, rr * 0.62)
		draw_circle(bc, 11, Color(0.03, 0.05, 0.1, 0.85))
		_txt(Vector2(bc.x - 16, bc.y + 5), str(count), 12, Color(1, 0.4, 0.4) if count == 0 else Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 32)

## Tombol bulat bergambar: ikon, putaran cooldown + angka, label kecil di bawah, lencana jumlah.
func _draw_icon_button(id: String, icon: String, cd: float, label: String, cd_num: int, dim := false, count := -1) -> void:
	var d: Array = _btn(id)
	var c: Vector2 = d[0]
	var r: float = d[1]
	var pressed := false
	for k in _touch:
		if _touch[k]["role"] == id:
			pressed = true
	var rr := r * (0.92 if pressed else 1.0)
	var tex := _icon(icon)
	draw_circle(c, rr + 3.0, Color(0, 0, 0, 0.35))
	if tex:
		draw_texture_rect(tex, Rect2(c - Vector2(rr, rr), Vector2(rr * 2.0, rr * 2.0)), false, Color(0.55, 0.55, 0.6, 1.0) if dim else Color(1, 1, 1, 1))
	else:
		draw_circle(c, rr, Color(0.1, 0.15, 0.25, 0.8))
	if pressed:
		draw_arc(c, rr + 1.0, 0, TAU, 48, Color(1, 1, 1, 0.9), 3.0)
	if cd > 0.0:
		var steps := 32
		var pts := PackedVector2Array([c])
		var a0 := -PI * 0.5
		var a1 := a0 + TAU * clampf(cd, 0.0, 1.0)
		for k in steps + 1:
			var a := lerpf(a0, a1, float(k) / steps)
			pts.append(c + Vector2(cos(a), sin(a)) * rr)
		draw_colored_polygon(pts, Color(0, 0, 0, 0.6))
		if cd_num > 0:
			_txt(Vector2(c.x - rr, c.y + rr * 0.28), str(cd_num), int(rr * 0.75), Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, rr * 2.0)
	if count >= 0:
		var bc := c + Vector2(rr * 0.7, rr * 0.7)
		draw_circle(bc, 12, Color(0.05, 0.07, 0.12, 0.95))
		_txt(Vector2(bc.x - 14, bc.y + 5), str(count), 13, Color(1, 0.4, 0.4) if count == 0 else Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 28)
	if label != "":
		var fs := 11 if r < 30.0 else 12
		var w := maxf(r * 2.6, 70.0)
		var ly := c.y + rr + fs + 2.0
		if id == "attack":
			ly = c.y + rr + 16.0
		_txt(Vector2(c.x - w * 0.5 + 1, ly + 1), label, fs, Color(0, 0, 0, 0.8), HORIZONTAL_ALIGNMENT_CENTER, w)
		_txt(Vector2(c.x - w * 0.5, ly), label, fs, Color(1, 1, 1, 0.95), HORIZONTAL_ALIGNMENT_CENTER, w)

func _bag_n(id: String) -> int:
	return int(Bridge.bag.get(id, {}).get("n", 0))

const CLASS_ICON := {"KNIGHT": "K", "SWORDSMAN": "S", "ASSASSIN": "A", "ARCHER": "R", "MAGE": "M", "CLERIC": "C"}

## Potret bulat dengan cincin EXP, nama/LV/job, bar HP & MP, dan ikon buff di bawahnya.
func _draw_player_frame(p: Node3D, s: Vector2) -> void:
	var hp: int = p.get("hp")
	var mhp: int = p.get("max_hp")
	var mp: int = p.get("mp")
	var mmp: int = p.get("max_mp")
	var pc := Vector2(58, 58)
	var col: Color = p.get("cdata")["col"]
	draw_rect(Rect2(14, 14, 346, 88), UI_BG)
	draw_circle(pc, 40, Color(0.04, 0.08, 0.15, 0.9))
	draw_circle(pc, 34, Color(col.r * 0.45, col.g * 0.45, col.b * 0.5, 1.0))
	_txt(pc + Vector2(-34, 12), str(CLASS_ICON.get(str(p.get("cls")), "?")), 34, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 68)
	var ef := clampf(float(main.get("exp_now")) / float(maxi(int(main.get("exp_next")), 1)), 0.0, 1.0)
	draw_arc(pc, 42, -PI * 0.5, PI * 1.5, 48, Color(0, 0, 0, 0.6), 5.0)
	if ef > 0.0:
		draw_arc(pc, 42, -PI * 0.5, -PI * 0.5 + TAU * ef, 48, GOLD, 5.0)
	draw_circle(pc + Vector2(28, 30), 13, Color(0.05, 0.08, 0.15, 1.0))
	_txt(pc + Vector2(15, 35), str(p.get("level")), 13, GOLD, HORIZONTAL_ALIGNMENT_CENTER, 26)
	var rn := str(Bridge.session.get("rankName", p.get("cls")))
	_txt(Vector2(108, 34), "%s  ·  %s" % [p.get("display"), rn], 18, Color(1, 1, 1))
	var hp_col := Color(0.35, 0.9, 0.35)
	var fr := float(hp) / float(maxi(mhp, 1))
	if fr < 0.2:
		hp_col = Color(0.95, 0.25, 0.2)
	elif fr < 0.5:
		hp_col = Color(1.0, 0.8, 0.2)
	_bar(Rect2(108, 42, 240, 18), fr, hp_col, "HP %d / %d" % [hp, mhp])
	_bar(Rect2(108, 64, 240, 13), float(mp) / float(maxi(mmp, 1)), Color(0.3, 0.55, 1.0), "MP %d / %d" % [mp, mmp])
	_bar(Rect2(108, 81, 240, 8), ef, GOLD)
	# buff: dari skill, makanan bar, rested penginapan
	var icons: Array = []
	for b in p.get("buffs"):
		icons.append([str(b["name"]), b["col"], float(b["t"]) / maxf(float(b["total"]), 0.1), int(ceil(float(b["t"])))])
	var now: float = main.call("_now")
	if float(main.get("food_until")) > now:
		icons.append([Bridge.t("Makanan"), Color(1.0, 0.6, 0.3), (float(main.get("food_until")) - now) / 600.0, int((float(main.get("food_until")) - now) / 60.0) + 1])
	if float(main.get("rested_until")) > now:
		icons.append([Bridge.t("Rested"), Color(0.6, 0.9, 1.0), (float(main.get("rested_until")) - now) / 1800.0, int((float(main.get("rested_until")) - now) / 60.0) + 1])
	if bool(main.get("safe")):
		icons.append([Bridge.t("Zona aman"), Color(0.6, 1.0, 0.7), 1.0, -1])
	for i in icons.size():
		var ic: Array = icons[i]
		var c := Vector2(30 + i * 34, 120)
		var bc: Color = ic[1]
		draw_circle(c, 14, Color(0.03, 0.06, 0.12, 0.85))
		draw_arc(c, 14, -PI * 0.5, -PI * 0.5 + TAU * clampf(float(ic[2]), 0.0, 1.0), 24, bc, 3.0)
		_txt(c + Vector2(-14, 5), str(ic[0]).substr(0, 1).to_upper(), 14, bc, HORIZONTAL_ALIGNMENT_CENTER, 28)
		if int(ic[3]) >= 0:
			_txt(c + Vector2(-16, 27), str(ic[3]), 11, Color(1, 1, 1, 0.8), HORIZONTAL_ALIGNMENT_CENTER, 32)

func _left_y0() -> float:
	return 146.0

const CAT_ORDER := {"MAIN": 0, "SIDE": 1, "SPECIAL": 2}
const CAT_NAME := {"MAIN": "UTAMA", "SIDE": "SAMPINGAN", "SPECIAL": "TERSEMBUNYI"}

## Kolom kiri transparan: Party (atas) → Quest (Utama, Sampingan, Tersembunyi) → obrolan/sistem.
func _draw_left(s: Vector2) -> void:
	var xc: Vector2 = _btn("left_x")[0]
	draw_circle(xc, 13, Color(0.03, 0.05, 0.1, 0.45))
	_txt(Vector2(xc.x - 12, xc.y + 7), "‹" if quest_open else "›", 20, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, 24)
	if not quest_open:
		return
	var x := 38.0
	var w := 300.0
	var y := _left_y0()
	var limit := s.y - 252.0
	# --- party
	var pt: Array = main.get("party")
	if not pt.is_empty():
		_section(Vector2(x, y), w, "PARTY  %d/3" % pt.size(), Color(0.55, 0.9, 1.0))
		y += 22
		for i in mini(pt.size(), 3):
			var m: Dictionary = pt[i]
			draw_rect(Rect2(x, y, w, 30), Color(0.02, 0.04, 0.08, 0.22))
			_txt(Vector2(x + 8, y + 15), "Lv%d  %s" % [int(m.get("lv", 1)), str(m.get("name", ""))], 15, Color(1, 1, 1))
			_txt(Vector2(x + w - 110, y + 15), Bridge.t(str(m.get("role", ""))), 12, Color(0.75, 0.9, 1.0), HORIZONTAL_ALIGNMENT_RIGHT, 102)
			_bar(Rect2(x + 8, y + 20, w - 16, 6), 1.0, Color(0.35, 0.85, 0.45))
			y += 33
		y += 6
	# --- quest diurutkan: utama, sampingan, tersembunyi
	var qs: Array = (main.get("quests") as Array).duplicate()
	qs.sort_custom(func(a, b): return int(CAT_ORDER.get(str(a.get("cat", "SIDE")), 1)) < int(CAT_ORDER.get(str(b.get("cat", "SIDE")), 1)))
	if not qs.is_empty():
		_section(Vector2(x, y), w, "QUEST  (%d)" % qs.size(), GOLD)
		y += 22
		var last_cat := ""
		for q in qs:
			if y > limit - 60:
				break
			var cat := str(q.get("cat", "SIDE"))
			var cc := GOLD if cat == "MAIN" else (Color(0.85, 0.6, 1.0) if cat == "SPECIAL" else Color(0.55, 0.85, 1.0))
			if cat != last_cat:
				_txt(Vector2(x + 6, y + 12), Bridge.t(str(CAT_NAME.get(cat, cat))), 11, Color(cc.r, cc.g, cc.b, 0.85))
				y += 15
				last_cat = cat
			var done := int(q.get("prog", 0)) >= int(q.get("count", 1))
			draw_rect(Rect2(x, y, 3, 30), cc)
			_txt(Vector2(x + 10, y + 13), str(q.get("title", "")), 14, Color(1, 1, 1))
			_txt(Vector2(x + 10, y + 28), ("✔ " + Bridge.t("Selesai · lapor ke NPC")) if done else "%d / %d" % [int(q.get("prog", 0)), int(q.get("count", 1))], 12, Color(0.7, 1.0, 0.7) if done else Color(1, 1, 1, 0.75))
			y += 34
		y += 6
	# --- obrolan/sistem (transparan, memudar)
	if _chat.is_empty():
		return
	var lines := mini(_chat.size(), maxi(1, int((limit - y - 22) / 17.0)))
	if lines <= 0 or y > limit - 30:
		return
	var newest: float = float(_chat[_chat.size() - 1][2])
	var al := clampf(1.0 - (newest - 8.0) / 4.0, 0.45, 1.0)
	_section(Vector2(x, y), w, Bridge.t("OBROLAN") + " · " + Bridge.t("Sistem"), Color(0.8, 0.85, 0.95, al))
	y += 22
	for i in range(_chat.size() - lines, _chat.size()):
		var it: Array = _chat[i]
		var c: Color = it[1]
		_txt(Vector2(x + 6, y + 13), str(it[0]), 13, Color(c.r, c.g, c.b, al))
		y += 17

func _section(p: Vector2, w: float, title: String, col: Color) -> void:
	draw_rect(Rect2(p, Vector2(w, 20)), Color(0.02, 0.04, 0.08, 0.35))
	draw_rect(Rect2(p, Vector2(3, 20)), col)
	_txt(p + Vector2(10, 15), title, 13, col)

func _panel_rect(s: Vector2) -> Rect2:
	var w := minf(900.0, s.x - 120.0)
	var h := minf(560.0, s.y - 80.0)
	return Rect2((s.x - w) * 0.5, (s.y - h) * 0.5, w, h)

func _panel_close(s: Vector2) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.end.x - 120, r.position.y + 8, 110, 36)

func _bag_ids() -> Array:
	var ks: Array = Bridge.bag.keys()
	ks.sort()
	return ks.slice(0, 18)

func _bag_cell(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	var cw := (r.size.x - 50) / 3.0
	return Rect2(r.position.x + 20 + (i % 3) * (cw + 5), r.position.y + 60 + (i / 3) * 52, cw, 46)

func _draw_panel(s: Vector2, p: Node3D) -> void:
	if panel == "":
		return
	if panel == "map":
		var mr := Rect2(s.x * 0.18, 40, s.x * 0.64, s.y - 80)
		draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.35))
		_draw_minimap(mr)
		var c := _panel_close(s)
		draw_rect(c, Color(0.35, 0.15, 0.15, 0.9))
		_txt(c.position + Vector2(0, 24), Bridge.t("TUTUP"), 16, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, c.size.x)
		return
	var r := _panel_rect(s)
	draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.35))
	draw_rect(r, Color(0.04, 0.07, 0.13, 0.95))
	draw_rect(r, UI_LINE, false, 2.0)
	var cl := _panel_close(s)
	draw_rect(cl, Color(0.35, 0.15, 0.15, 0.9))
	_txt(cl.position + Vector2(0, 24), Bridge.t("TUTUP"), 16, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cl.size.x)
	if panel == "status":
		_txt(r.position + Vector2(20, 34), Bridge.t("STATUS"), 22, GOLD)
		var x := r.position.x + 20
		var y := r.position.y + 70
		var lines := [
			"%s  ·  LV %d  ·  %s" % [p.get("display"), p.get("level"), str(Bridge.session.get("rankName", p.get("cls")))],
			"HP %d / %d     MP %d / %d" % [p.get("hp"), p.get("max_hp"), p.get("mp"), p.get("max_mp")],
			"ATK %d%s     DEF %d%s" % [p.get("atk"), (" (+%d%%)" % int(p.call("buff_sum", "atk") * 100)) if p.call("buff_sum", "atk") > 0.0 else "", p.get("defense"), (" (+%d%%)" % int(p.call("buff_sum", "def") * 100)) if p.call("buff_sum", "def") > 0.0 else ""],
			"EXP %d / %d     Gold %d" % [main.get("exp_now"), main.get("exp_next"), main.get("gold")],
		]
		for i in lines.size():
			_txt(Vector2(x, y + i * 30), lines[i], 18, Color(1, 1, 1))
		var st = Bridge.session.get("stats", {})
		if st is Dictionary:
			var k := 0
			for key in ["STR", "AGI", "VIT", "INT", "DEX", "LUK"]:
				_txt(Vector2(x + (k % 3) * 150, y + 140 + (k / 3) * 28), "%s %d" % [key, int(st.get(key, 0))], 17, Color(0.8, 0.95, 1.0))
				k += 1
		_txt(Vector2(x, y + 220), Bridge.t("SKILL TERPASANG"), 16, GOLD)
		var bn := str(p.get("basic_name"))
		_txt(Vector2(x, y + 246), "• %s  (×%.2f)" % [bn, float(p.get("basic_mul"))], 15, Color(1, 1, 1))
		var sl: Array = p.get("slots")
		for i in 4:
			var d = sl[i]
			var t := "%d. %s" % [i + 1, ("%s · CD %ds · MP %d" % [str(d.get("name", "")), int(d.get("cd", 0)), int(d.get("mp", 0))]) if d is Dictionary else Bridge.t("— kosong —")]
			_txt(Vector2(x, y + 270 + i * 22), t, 14, Color(1, 1, 1, 0.85))
		_txt(Vector2(x, r.end.y - 18), Bridge.t("Atur skill & stat di launcher: Status → Skill."), 13, Color(1, 1, 1, 0.55))
	elif panel == "settings":
		_txt(r.position + Vector2(20, 34), Bridge.t("SETELAN"), 22, GOLD)
		for row in SETTING_ROWS.size():
			var def: Array = SETTING_ROWS[row]
			var y := r.position.y + 78 + row * 74
			_txt(Vector2(r.position.x + 24, y + 26), Bridge.t(str(def[1])), 17, Color(1, 1, 1))
			var cur = main.call("setting_value", def[0])
			var opts: Array = def[2]
			for k in opts.size():
				var orc := _opt_rect(s, row, k, opts.size())
				var on: bool = str(cur) == str(opts[k][0])
				_pill(orc, Bridge.t(str(opts[k][1])), on)
		_txt(Vector2(r.position.x + 24, r.end.y - 20), Bridge.t("Target manual: ketuk monster untuk mengunci, atau tahan-geser tombol skill untuk membidik."), 13, Color(1, 1, 1, 0.6))
	elif panel == "mall":
		_txt(r.position + Vector2(20, 34), Bridge.t("MALL") + "  ·  Gold %d" % int(main.get("gold")), 22, GOLD)
		var offers: Array = main.call("mall_offers")
		for i in offers.size():
			var o: Dictionary = offers[i]
			var cell := _grid_cell(s, i, 2, 92)
			_card(cell)
			var t2 := _icon(str(o.get("icon", "plus")))
			if t2:
				draw_texture_rect(t2, Rect2(cell.position + Vector2(10, 12), Vector2(64, 64)), false)
			_txt(cell.position + Vector2(86, 30), str(o["name"]), 17, Color(1, 1, 1))
			_txt(cell.position + Vector2(86, 52), str(o.get("desc", "")), 12, Color(1, 1, 1, 0.65))
			var buy := _buy_rect(cell)
			_pill(buy, "%d G" % int(o["price"]), int(main.get("gold")) >= int(o["price"]))
	elif panel == "trade":
		_txt(r.position + Vector2(20, 34), Bridge.t("DAGANG · jual barang ke pedagang") + "  ·  Gold %d" % int(main.get("gold")), 20, GOLD)
		var ids2: Array = main.call("sellable_ids")
		if ids2.is_empty():
			_txt(r.position + Vector2(24, 90), Bridge.t("Tidak ada barang yang bisa dijual."), 15, Color(1, 1, 1, 0.6))
		for i in ids2.size():
			var id2: String = ids2[i]
			var cell2 := _grid_cell(s, i, 2, 64)
			_card(cell2)
			_txt(cell2.position + Vector2(14, 26), "%s  ×%d" % [Bridge.item_name(id2), _bag_n(id2)], 16, Color(1, 1, 1))
			_txt(cell2.position + Vector2(14, 48), "%s %d G" % [Bridge.t("Harga jual"), int(main.call("sell_price", id2))], 12, Color(1, 0.9, 0.6))
			_pill(_sell_rect(cell2, 0), Bridge.t("JUAL 1"), true)
			_pill(_sell_rect(cell2, 1), Bridge.t("SEMUA"), true)
	elif panel == "event":
		_txt(r.position + Vector2(20, 34), Bridge.t("EVENT · Hadiah Login Harian"), 22, GOLD)
		var ev: Dictionary = main.call("event_state")
		for i in 7:
			var cell3 := _event_cell(s, i)
			var claimed: bool = i < int(ev["streak"])
			var today: bool = i == int(ev["next"]) and bool(ev["can"])
			_card(cell3, today)
			_txt(cell3.position + Vector2(0, 24), "%s %d" % [Bridge.t("Hari"), i + 1], 15, GOLD if today else Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cell3.size.x)
			var rw: Array = main.call("event_reward", i)
			var t3 := _icon(str(rw[0]))
			if t3:
				draw_texture_rect(t3, Rect2(cell3.position + Vector2(cell3.size.x * 0.5 - 28, 34), Vector2(56, 56)), false, Color(1, 1, 1, 0.45) if claimed else Color(1, 1, 1))
			_txt(cell3.position + Vector2(0, 112), str(rw[1]), 13, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cell3.size.x)
			if claimed:
				_txt(cell3.position + Vector2(0, 74), "✔", 30, Color(0.5, 1.0, 0.6), HORIZONTAL_ALIGNMENT_CENTER, cell3.size.x)
		var cb := _claim_rect(s)
		_pill(cb, Bridge.t("KLAIM HADIAH") if bool(ev["can"]) else Bridge.t("Sudah diklaim hari ini"), bool(ev["can"]))
	elif panel == "social":
		_txt(r.position + Vector2(20, 34), Bridge.t("SOSIAL"), 22, GOLD)
		var card := Rect2(r.position + Vector2(20, 56), Vector2(r.size.x * 0.42, 190))
		_card(card)
		var pi := _icon("atk_" + str(p.get("cls")).to_lower())
		if pi:
			draw_texture_rect(pi, Rect2(card.position + Vector2(16, 16), Vector2(90, 90)), false)
		_txt(card.position + Vector2(120, 40), str(p.get("display")), 20, Color(1, 1, 1))
		_txt(card.position + Vector2(120, 66), "Lv %d · %s" % [int(p.get("level")), str(Bridge.session.get("rankName", p.get("cls")))], 15, Color(0.75, 0.9, 1.0))
		_txt(card.position + Vector2(120, 90), "Gold %d" % int(main.get("gold")), 14, GOLD)
		_txt(card.position + Vector2(16, 140), Bridge.t("Guild: —   ·   Teman: —"), 14, Color(1, 1, 1, 0.7))
		_txt(card.position + Vector2(16, 164), Bridge.t("Guild, teman & chat dunia butuh mode online (segera)."), 12, Color(1, 1, 1, 0.5))
		var pr := Rect2(card.end.x + 20, card.position.y, r.end.x - card.end.x - 40, 300)
		_txt(pr.position + Vector2(0, 16), Bridge.t("PARTY"), 16, Color(0.55, 0.9, 1.0))
		var pt: Array = main.get("party")
		if pt.is_empty():
			_txt(pr.position + Vector2(0, 46), Bridge.t("Belum ada teman party · sewa di Kedai Petualang"), 13, Color(1, 1, 1, 0.6))
		for i in pt.size():
			var m: Dictionary = pt[i]
			var rr2 := Rect2(pr.position + Vector2(0, 28 + i * 62), Vector2(pr.size.x, 56))
			_card(rr2)
			var ri := _icon("menu_party")
			if ri:
				draw_texture_rect(ri, Rect2(rr2.position + Vector2(8, 6), Vector2(44, 44)), false)
			_txt(rr2.position + Vector2(62, 24), "Lv%d  %s" % [int(m.get("lv", 1)), str(m.get("name", ""))], 16, Color(1, 1, 1))
			_txt(rr2.position + Vector2(62, 44), Bridge.t(str(m.get("role", ""))), 13, Color(0.75, 0.9, 1.0))
	elif panel == "skills":
		_txt(r.position + Vector2(20, 34), Bridge.t("SKILL"), 22, GOLD)
		var sx := r.position.x + 24
		var sy := r.position.y + 64
		var entries: Array = [[str(BASIC_ICON.get(str(p.get("cls")), "crossed_swords")), str(p.get("basic_name")), Bridge.t("Skill dasar job · makin kuat tiap naik job") + " (×%.2f)" % float(p.get("basic_mul"))]]
		var sl2: Array = p.get("slots")
		for i in 4:
			var d2 = sl2[i]
			if d2 is Dictionary:
				var ic2 := str(d2.get("icon", ""))
				if ic2 == "":
					ic2 = str(EFF_ICON.get(str(d2.get("eff", "")), "crossed_swords"))
				entries.append([ic2, "%d. %s" % [i + 1, str(d2.get("name", ""))], "%s · CD %ds · MP %d" % [str(d2.get("desc", "")), int(d2.get("cd", 0)), int(d2.get("mp", 0))]])
			else:
				entries.append(["plus", "%d. %s" % [i + 1, Bridge.t("— kosong —")], Bridge.t("Pasang skill job di launcher: Status → Skill.")])
		for i in entries.size():
			var e: Array = entries[i]
			var y := sy + i * 72
			var t2 := _icon(str(e[0]))
			if t2:
				draw_texture_rect(t2, Rect2(sx, y, 56, 56), false)
			_txt(Vector2(sx + 70, y + 22), str(e[1]), 18, Color(1, 1, 1))
			draw_multiline_string(_font, Vector2(sx + 70, y + 44), str(e[2]), HORIZONTAL_ALIGNMENT_LEFT, r.size.x - 130, 14, 2, Color(1, 1, 1, 0.7))
	elif panel == "bag":
		_txt(r.position + Vector2(20, 34), Bridge.t("TAS") + "  ·  Gold %d" % int(main.get("gold")), 22, GOLD)
		var ids := _bag_ids()
		for i in ids.size():
			var id: String = ids[i]
			var cell := _bag_cell(s, i)
			var potion := id == "hp_potion" or id == "mp_potion"
			draw_rect(cell, Color(0.12, 0.2, 0.3, 0.9) if not potion else Color(0.2, 0.16, 0.28, 0.95))
			_txt(cell.position + Vector2(10, 28), "%s  ×%d" % [Bridge.item_name(id), int(Bridge.bag[id]["n"])], 15, Color(1, 1, 1))
			if potion:
				_txt(cell.position + Vector2(cell.size.x - 70, 28), Bridge.t("PAKAI"), 14, Color(0.7, 1.0, 0.7))
		if ids.is_empty():
			_txt(r.position + Vector2(20, 90), Bridge.t("(tas kosong)"), 16, Color(1, 1, 1, 0.6))

## [kunci, label, [[nilai, teks], ...]]
const SETTING_ROWS := [
	["auto_target", "Target", [[true, "Otomatis"], [false, "Manual"]]],
	["gfx", "Grafis", [[0, "Hemat"], [1, "Seimbang"], [2, "Tinggi"]]],
	["cam", "Jarak kamera", [[0, "Dekat"], [1, "Sedang"], [2, "Jauh"]]],
	["vibrate", "Getar", [[true, "Nyala"], [false, "Mati"]]],
]

func _opt_rect(s: Vector2, row: int, k: int, n: int) -> Rect2:
	var r := _panel_rect(s)
	var x0 := r.position.x + 260.0
	var w := minf(150.0, (r.end.x - x0 - 30.0) / n - 10.0)
	return Rect2(x0 + k * (w + 10.0), r.position.y + 78 + row * 74 + 4, w, 40)

func _grid_cell(s: Vector2, i: int, cols: int, h: float) -> Rect2:
	var r := _panel_rect(s)
	var cw := (r.size.x - 40.0 - (cols - 1) * 12.0) / cols
	return Rect2(r.position.x + 20 + (i % cols) * (cw + 12.0), r.position.y + 60 + (i / cols) * (h + 10.0), cw, h)

func _buy_rect(cell: Rect2) -> Rect2:
	return Rect2(cell.end.x - 112, cell.position.y + cell.size.y * 0.5 - 20, 100, 40)

func _sell_rect(cell: Rect2, k: int) -> Rect2:
	return Rect2(cell.end.x - 196 + k * 96, cell.position.y + cell.size.y * 0.5 - 18, 88, 36)

func _event_cell(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	var cw := (r.size.x - 40.0 - 6 * 8.0) / 7.0
	return Rect2(r.position.x + 20 + i * (cw + 8.0), r.position.y + 80, cw, 130)

func _claim_rect(s: Vector2) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + r.size.x * 0.5 - 140, r.position.y + 250, 280, 52)

## Kartu kaca: latar gelap transparan bergradasi + garis tipis.
func _card(r: Rect2, glow := false) -> void:
	draw_rect(r, Color(0.06, 0.1, 0.18, 0.75))
	draw_rect(Rect2(r.position, Vector2(r.size.x, r.size.y * 0.45)), Color(1, 1, 1, 0.04))
	draw_rect(r, Color(GOLD.r, GOLD.g, GOLD.b, 0.9) if glow else Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.35), false, 2.0 if glow else 1.2)

func _pill(r: Rect2, label: String, on: bool) -> void:
	draw_rect(r, Color(0.85, 0.62, 0.18, 0.9) if on else Color(0.12, 0.17, 0.25, 0.85))
	draw_rect(Rect2(r.position, Vector2(r.size.x, r.size.y * 0.45)), Color(1, 1, 1, 0.12))
	draw_rect(r, Color(1, 1, 1, 0.35), false, 1.0)
	_txt(Vector2(r.position.x, r.position.y + r.size.y * 0.5 + 6), label, 15, Color(0.1, 0.06, 0.0) if on else Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)

func _panel_press(p: Vector2) -> bool:
	if panel == "":
		return false
	var s := _sz()
	if _panel_close(s).has_point(p):
		panel = ""
		return true
	if panel == "settings":
		for row in SETTING_ROWS.size():
			var def: Array = SETTING_ROWS[row]
			var opts: Array = def[2]
			for k in opts.size():
				if _opt_rect(s, row, k, opts.size()).has_point(p):
					main.call("apply_setting", def[0], opts[k][0])
					return true
		return true
	if panel == "mall":
		var offers: Array = main.call("mall_offers")
		for i in offers.size():
			if _buy_rect(_grid_cell(s, i, 2, 92)).has_point(p):
				main.call("mall_buy", i)
				return true
		return true
	if panel == "trade":
		var ids2: Array = main.call("sellable_ids")
		for i in ids2.size():
			var cell2 := _grid_cell(s, i, 2, 64)
			if _sell_rect(cell2, 0).has_point(p):
				main.call("sell_item", ids2[i], 1)
				return true
			if _sell_rect(cell2, 1).has_point(p):
				main.call("sell_item", ids2[i], _bag_n(ids2[i]))
				return true
		return true
	if panel == "event":
		if _claim_rect(s).has_point(p):
			main.call("event_claim")
		return true
	if panel == "bag":
		var ids := _bag_ids()
		for i in ids.size():
			if _bag_cell(s, i).has_point(p):
				var id: String = ids[i]
				if id == "hp_potion":
					main.get("player").call("use_potion", "hp")
				elif id == "mp_potion":
					main.get("player").call("use_potion", "mp")
				return true
	return true

func _draw_minimap(r0: Rect2) -> void:
	var wd: Node3D = main.get("world")
	if wd == null:
		return
	var W: float = wd.get("W")
	var H: float = wd.get("H")
	# tinggi bingkai mengikuti perbandingan peta
	var mh := minf(r0.size.x * H / W, r0.size.y)
	var mw := mh * W / H
	var r := Rect2(r0.position + Vector2((r0.size.x - mw) * 0.5, 0), Vector2(mw, mh))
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
