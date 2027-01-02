extends Control
## HUD sentuh multi-jari bergaya SAO: joystick mengambang (kiri), tombol SERANG / SKILL / HINDAR (kanan),
## geser untuk memutar kamera, cubit untuk zoom, bar HP/MP, bingkai target, minimap, toast, banner area.
## Digambar sendiri dengan _draw (tanpa node UI) agar ringan.
const Snd = preload("res://scripts/sound.gd")

const Areas = preload("res://scripts/areas.gd")

var main: Node
var move := Vector2.ZERO
var attack_held := false

var _touch := {}           # index -> {"role", "pos", "start"}
var _joy_origin := Vector2.ZERO
var _joy_knob := Vector2.ZERO
var _pinch_d := -1.0
var _two := {}             # gerakan dua jari: titik awal tiap jari dan "mode" ("" = belum jelas, "zoom", "pan")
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

const MAP_W := 300.0
## Dua baris ikon menu di kiri minimap (baris 1 fitur, baris 2 karakter), ditulis kanan ke kiri.
const MENU_ROW1 := ["event", "mall", "trade", "social", "settings", "exit"]
const MENU_ROW2 := ["hall", "frag", "status", "skills", "ride", "team"]
## Baris di bawah minimap.
const MENU_ROW3 := ["questm", "map", "bag", "auto"]
const MENU_ICON := {"status": "menu_status", "skills": "menu_skill", "questm": "menu_quest", "map": "menu_map", "settings": "menu_gfx",
	"exit": "menu_exit", "bag": "menu_bag", "event": "menu_event", "mall": "menu_mall", "trade": "menu_trade", "social": "menu_social", "ride": "menu_mount", "team": "menu_party", "auto": "menu_party", "frag": "menu_party", "hall": "menu_party"}
const MENU_LABEL := {"status": "STATUS", "skills": "SKILL", "questm": "QUEST", "map": "PETA", "settings": "SETELAN", "exit": "KELUAR",
	"bag": "TAS", "event": "EVENT", "mall": "MALL", "trade": "DAGANG", "social": "SOSIAL", "ride": "TUNGGANG", "team": "TIM", "auto": "AUTO", "frag": "FRAGMENT", "hall": "HALL"}
const BASIC_ICON := {"SWORDSMAN": "flurry", "KNIGHT": "shield_bash", "ASSASSIN": "daggers", "ARCHER": "arrow_rain", "MAGE": "meteor", "CLERIC": "holy_light"}
const EFF_ICON := {"HEAL": "heal", "GUARD": "heal", "DEF_UP": "aegis", "TAUNT_DEF": "taunt", "ATK_UP": "rage", "BLESS": "rage", "DASH": "dash", "DASH_STUN": "dash", "POISON": "poison", "STUN": "shield_bash"}
const AIMABLE := ["skill", "s1", "s2", "s3", "s4"]

func _map_rect() -> Rect2:
	return Rect2(_sz().x - MAP_W - 12.0, 10.0, MAP_W, _map_h())

func _map_h() -> float:
	var wd: Node3D = main.get("world") if main else null
	if wd == null:
		return 190.0
	return minf(MAP_W * float(wd.get("H")) / maxf(float(wd.get("W")), 1.0), 196.0)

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
	# busur berhenti di 90° supaya tombol terakhir tidak keluar layar; yang kelima masuk baris luar
	var angs := [180.0, 150.0, 120.0, 90.0, 90.0]
	for k in arc_ids.size():
		_lay[arc_ids[k]] = [_ring(c, angs[k]), 40.0 if arc_ids[k] != "skill" else 44.0]
	# HINDAR dan LOMPAT sejajar: tinggi dan ukuran sama, di kiri bawah tombol serang
	_lay["dodge"] = [Vector2(c.x - 140.0, s.y - 50.0), 38.0]
	_lay["jump"] = [Vector2(c.x - 226.0, s.y - 50.0), 38.0]
	_lay["block"] = [Vector2(c.x - 314.0, s.y - 50.0), 38.0]
	if arc_ids.size() > 4:
		_lay[arc_ids[4]] = [c + Vector2(20.0, -254.0), 38.0]
	var pl: Node3D = main.get("player") if main else null
	# kelompok skill: lencana angka di tepi kanan, kelompok 1 paling bawah
	if pl:
		for g in int(pl.call("groups")):
			_lay["g%d" % (g + 1)] = [Vector2(s.x - 24.0, c.y - 92.0 - g * 35.5), 16.5]
	if pl and bool(pl.call("can_fly")):
		# di udara tombol LOMPAT = naik dan HINDAR = turun (ditahan), tempatnya tetap
		_lay["fly"] = [Vector2(c.x - 326.0, s.y - 156.0), 38.0]
	# bar bawah horizontal: buff/pendukung + potion
	bar_ids.append("hp")
	bar_ids.append("mp")
	bar_ids.append("mount_q")
	bar_ids.append("pet_q")
	bar_ids.append("sit_q")
	bar_ids.append("guard_q")
	# saat duduk di zona aman: buka toko pribadi dan memasak
	var rest := pl != null and bool(pl.get("resting")) and bool(main.call("in_safe_zone", pl.position))
	var bw := 78.0 if bar_ids.size() < 8 else 72.0
	var x0 := s.x * 0.5 - (bar_ids.size() - 1) * bw * 0.5 + 10.0
	for k in bar_ids.size():
		_lay[bar_ids[k]] = [Vector2(x0 + k * bw, s.y - 48.0), 34.0]
	_lay["_bar"] = [Vector2(x0 - bw * 0.5 - 6, s.y - 90.0), Vector2(bar_ids.size() * bw + 12, 84.0)]
	if rest:
		var sx: float = (_lay["sit_q"][0] as Vector2).x
		_lay["stall_q"] = [Vector2(sx - bw * 0.5, s.y - 134.0), 34.0]
		_lay["cook_q"] = [Vector2(sx + bw * 0.5, s.y - 134.0), 34.0]
	# panah buka/tutup baris buff, tepat di atas bar ramuan
	_lay["buff_t"] = [Vector2(x0 - bw * 0.5 + 10.0, s.y - 114.0), 15.0]
	var mr := _map_rect()
	for k in MENU_ROW1.size():
		_lay[MENU_ROW1[k]] = [Vector2(mr.position.x - 44.0 - (MENU_ROW1.size() - 1 - k) * 74.0, 40.0), 27.0]
	for k in MENU_ROW2.size():
		_lay[MENU_ROW2[k]] = [Vector2(mr.position.x - 44.0 - (MENU_ROW2.size() - 1 - k) * 74.0, 132.0), 27.0]
	for k in MENU_ROW3.size():
		_lay[MENU_ROW3[k]] = [Vector2(mr.position.x + 36.0 + k * 74.0, 10.0 + _map_h() + 56.0), 27.0]
	_lay["act"] = [Vector2(s.x - 340, s.y - 330), 46.0]
	_lay["left_x"] = [Vector2(20, _left_y0() + 16), 15.0]

## Tombol pintas tunggangan / pet: gambar makhluknya, terang bila sedang keluar.
func _draw_quick(tab: String) -> void:
	var id := tab + "_q"
	var e: Dictionary = main.call("quick_entry", tab)
	var on := str(main.call("active_ride", tab)) != ""
	var col := Color(0.45, 1.0, 0.6) if on else (Color(1.0, 0.68, 0.42) if tab == "mount" else Color(0.5, 0.85, 1.0))
	var tex: Texture2D = null if e.is_empty() else _thumb(str(e.get("kind", "")), tab == "pet")
	_draw_glass(id, "hm_ride" if tab == "mount" else "hm_pet", 0.0, 0, col, e.is_empty()) if tex == null else _draw_glass(id, "", 0.0, 0, col)
	var b: Array = _btn(id)
	var c: Vector2 = b[0]
	var r: float = b[1]
	if tex:
		draw_texture_rect(tex, Rect2(c - Vector2.ONE * r * 0.92, Vector2.ONE * r * 1.84), false, Color(1, 1, 1, 1.0 if on else 0.72))
	var tx := Bridge.t(("TURUN" if on else "NAIK") if tab == "mount" else ("REHAT" if on else "PANGGIL"))
	draw_rect(Rect2(c + Vector2(-r - 2, r * 0.48), Vector2(r * 2.0 + 4, 17)), Color(0.02, 0.05, 0.1, 0.72))
	_txt(c + Vector2(-r - 6, r * 0.48 + 13), tx, 12, col.lerp(Color.WHITE, 0.45), HORIZONTAL_ALIGNMENT_CENTER, r * 2.0 + 12)

func _draw_stance(id: String, icon: String, label: String, on: bool, col: Color) -> void:
	var cc := Color(0.45, 1.0, 0.6) if on else col
	_draw_glass(id, icon, 0.0, 0, cc)
	var b: Array = _btn(id)
	var c: Vector2 = b[0]
	var r: float = b[1]
	draw_rect(Rect2(c + Vector2(-r - 2, r * 0.48), Vector2(r * 2.0 + 4, 17)), Color(0.02, 0.05, 0.1, 0.72))
	_txt(c + Vector2(-r - 6, r * 0.48 + 13), Bridge.t(label), 12, cc.lerp(Color.WHITE, 0.45), HORIZONTAL_ALIGNMENT_CENTER, r * 2.0 + 12)

## Tombol naik/turun yang sedang ditahan saat terbang.
func climb_dir() -> float:
	return (1.0 if _has_role("jump") else 0.0) - (1.0 if _has_role("dodge") else 0.0)

func _btn(id: String) -> Array:
	if _lay.is_empty():
		_layout()
	return _lay.get(id, [Vector2(-999, -999), 0.0])

const BUTTONS := ["attack", "skill", "s1", "s2", "s3", "s4", "dodge", "hp", "mp", "mount_q", "pet_q", "sit_q", "guard_q", "stall_q", "cook_q", "event", "mall", "trade", "social", "settings", "exit",
	"status", "skills", "questm", "map", "bag", "ride", "team", "fly", "jump", "block", "buff_t", "act", "auto", "frag", "hall", "left_x", "g1", "g2", "g3", "g4", "g5", "g6"]

var _icons := {}

func _icon(n: String) -> Texture2D:
	if _icons.has(n):
		return _icons[n]
	var path := "res://assets/icons/%s.png" % n
	var t: Texture2D = load(path) if ResourceLoader.exists(path) else null
	_icons[n] = t
	return t

var thumbs: Node = null
## Gambar perlengkapan: ilustrasi dari model 3D-nya; selama belum jadi (atau untuk perhiasan) ikon jenisnya.
func gear_tex(g: Dictionary) -> Texture2D:
	var ic := str(g.get("icon", ""))
	if thumbs == null and main:
		thumbs = load("res://scripts/thumbs.gd").new()
		thumbs.set("body", func() -> Node:
			var pl = main.get("player")
			var mo = pl.get("model") if pl else null
			return mo.get_meta("vroid") if mo and mo.has_meta("vroid") else null)
		add_child(thumbs)
		thumbs.connect("ready_one", func() -> void:
			for w in [desk, work]:
				if w and w.visible:
					w.call("redraw"))
	var t: Texture2D = thumbs.call("of", str(g.get("id", "")), ic, str(g.get("rarity", "COMMON"))) if thumbs else null
	if t:
		return t
	return _icon((ic if ic != "" else Bridge.slot_icon(str(g.get("slot", "")))) + "_g")

## Ikon jenis (bukan ilustrasi) diberi warna tier-nya.
func gear_tint(g: Dictionary) -> Color:
	var id := str(g.get("id", ""))
	if thumbs and thumbs.call("has", id, str(g.get("icon", ""))) or id == "":
		return Color.WHITE
	return (RARITY_COL.get(str(g.get("rarity", "")), Color.WHITE) as Color).lerp(Color.WHITE, 0.25)
const Weapons = preload("res://scripts/weapons.gd")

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
var map_floor := 1          # lantai yang dibuka di PETA FLOOR
var win_tab := "char"      # jendela karakter: "char" | "skill" | "party"
var _pick_slot := ""       # slot perlengkapan yang sedang dipilih (daftar ganti)
var _sel_skill := ""       # skill di daftar yang dipilih untuk dipasang
var _view_drag := -1
var _chat: Array = []      # log [text, warna, umur]

func open_desk(mode: String, shop := "") -> void:
	if panel == "char":
		_close_window()
	panel = "desk"
	move = Vector2.ZERO
	attack_held = false
	_touch.clear()
	desk.call("open", mode, shop)

func toggle_panel(id: String) -> void:
	_slot_pick = -1
	if id in ["mall", "trade"]:
		open_desk("SHOP", "MALL" if id == "mall" else "SELL")
		return
	if id == "map":
		id = "fmap"
	if id == "fmap" and panel != "fmap":
		map_floor = Floors.floor_of(str(main.get("area_id")))
	if id == "questm":
		id = "quest"
	if id == "left_x":
		quest_open = not quest_open
		return
	if id == "status" or id == "skills" or id == "party":
		var tab: String = {"status": "char", "skills": "skill", "party": "party"}[id]
		if panel == "char" and win_tab == tab:
			_close_window()
		else:
			panel = "char"
			win_tab = tab
			_pick_slot = ""
			_sel_skill = ""
			charwin.reset()
			_open_view()
		move = Vector2.ZERO
		attack_held = false
		return
	if panel == "char":
		_close_window()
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

## who = {"name", "title", "model"} pembicara (potret 3D di kiri dialog).
## opts = [{"l": label, "s": keterangan, "on": bisa dipilih, "c": warna hex}, ...] disusun ke bawah.
var dlg_busy := false          # menunggu balasan launcher
var _dlg_scroll := 0.0
var _dlg_tscroll := 0.0
var _dlg_list: Control = null  # daftar pilihan (terpotong rapi saat digulir)
var _dlg_text: Control = null
var _dlg_edit: LineEdit = null

func show_dialog(title: String, text: String, opts: Array, who := {}, input := "", hint := "") -> void:
	var same: bool = not _dlg.is_empty() and str((_dlg["who"] as Dictionary).get("who", "")) == str(who.get("who", ""))
	_dlg = {"title": title, "text": text, "opts": opts, "who": who, "hint": hint, "chips": []}
	_dlg_scroll = 0.0
	_dlg_tscroll = 0.0
	dlg_busy = false
	move = Vector2.ZERO
	attack_held = false
	_touch.clear()
	if _dlg_list == null:
		_dlg_list = _clip(_draw_dlg_list)
		_dlg_text = _clip(_draw_dlg_text)
	_dlg_list.visible = true
	_dlg_text.visible = true
	if _dlg_edit:
		_dlg_edit.queue_free()
		_dlg_edit = null
	if input != "":
		_dlg_edit = LineEdit.new()
		_dlg_edit.placeholder_text = input
		_dlg_edit.add_theme_font_size_override("font_size", 22)
		add_child(_dlg_edit)
	var model := str(who.get("model", ""))
	if model == "":
		model = ["Knight", "Mage", "Rogue", "Barbarian", "Rogue_Hooded"][absi(str(who.get("name", title)).hash()) % 5]
	if bool(who.get("board", false)):
		_close_portrait()
	elif not same or _pvp == null:
		_open_portrait(model, who.get("tint", Color(1, 1, 1)), str(who.get("who", who.get("name", title))), bool(who.get("elf", false)), who.get("look", {}))

func _clip(cb: Callable) -> Control:
	var c := Control.new()
	c.clip_contents = true
	c.mouse_filter = Control.MOUSE_FILTER_IGNORE
	c.draw.connect(cb)
	add_child(c)
	return c

func hide_dialog() -> void:
	_dlg = {}
	dlg_busy = false
	if _dlg_list:
		_dlg_list.visible = false
		_dlg_text.visible = false
	if _dlg_edit:
		_dlg_edit.queue_free()
		_dlg_edit = null
	_close_portrait()

func dialog_open() -> bool:
	return not _dlg.is_empty()

func dialog_rows() -> Array:
	return _dlg.get("opts", [])

func dialog_input() -> String:
	return _dlg_edit.text.strip_edges() if _dlg_edit else ""

# --- potret pembicara: SubViewport kecil dengan model KayKit dibingkai di kepala
var _pvp: SubViewport = null
var _pvp_model := ""

func _open_portrait(model: String, tint, who := "", elf := false, look := {}) -> void:
	if _pvp != null and _pvp_model == model + who:
		return
	_close_portrait()
	_pvp_model = model + who
	_pvp = SubViewport.new()
	_pvp.size = Vector2i(256, 256)
	_pvp.transparent_bg = true
	_pvp.own_world_3d = true
	_pvp.msaa_3d = Viewport.MSAA_2X
	_pvp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	add_child(_pvp)
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_CLEAR_COLOR
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.8, 0.82, 0.95)
	e.ambient_light_energy = 0.9
	env.environment = e
	_pvp.add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation = Vector3(deg_to_rad(-30), deg_to_rad(25), 0)
	sun.light_energy = 1.3
	_pvp.add_child(sun)
	var cam := Camera3D.new()
	cam.fov = 30.0
	_pvp.add_child(cam)
	cam.look_at_from_position(Vector3(0, 1.42, 2.1), Vector3(0, 1.32, 0))
	var Chars = load("res://scripts/chars.gd")
	var d: Dictionary = load("res://scripts/people.gd").load_person(who, model, ["1H_Sword", "2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield",
		"2H_Staff", "1H_Wand", "Spellbook", "Spellbook_open", "1H_Crossbow", "2H_Crossbow", "Knife", "Knife_Offhand", "Throwable",
		"1H_Axe", "2H_Axe", "1H_Axe_Offhand", "Barbarian_Round_Shield", "Mug"], 1.8, look if not (look as Dictionary).is_empty() else ({"race": "ELF"} if elf else {}))
	if d["root"]:
		var root: Node3D = d["root"]
		if root.has_meta("vroid"):
			# kepala model anime lebih kecil dan lebih tinggi: kamera mendekat ke wajah
			var hy: float = (root.get_meta("vroid") as Node).call("head_height")
			cam.position = Vector3(0, hy + 0.04, 1.15)
			cam.look_at_from_position(cam.position, Vector3(0, hy, 0))
		root.rotation.y = 0.35
		_pvp.add_child(root)
		if tint is Color and tint != Color(1, 1, 1):
			Chars.tint(d["meshes"], tint)
		Chars.play_any(d["anim"], ["Idle"])

func _close_portrait() -> void:
	if _pvp:
		_pvp.queue_free()
	_pvp = null
	_pvp_model = ""

func show_storage() -> void:
	_stor = true
	move = Vector2.ZERO
	attack_held = false
	_touch.clear()

func hide_storage() -> void:
	_stor = false

func fade_sleep() -> void:
	_fade = 1.0

## Dialog gaya MMO: panel bawah; potret + nama di kiri, teks di tengah, pilihan menurun di kanan, ✕ di pojok.
const DLG_ROW := 58.0

func _dlg_layout() -> Dictionary:
	var s := _sz()
	var opts: Array = _dlg.get("opts", [])
	var w := minf(s.x - 60.0, 1500.0)
	var need := opts.size() * (DLG_ROW + 8.0) + 74.0
	var h := clampf(need, 270.0, s.y * 0.7)
	var panel := Rect2((s.x - w) * 0.5, s.y - h - 14, w, h)
	var left := Rect2(panel.position + Vector2(16, 14), Vector2(190, h - 28))
	var tx := left.end.x + 22.0
	var rest := panel.end.x - tx - 18.0
	var lw := 0.0 if opts.is_empty() else rest * 0.54
	var x := Rect2(panel.end.x - 52, panel.position.y + 8, 44, 44)
	var list := Rect2(panel.end.x - 18.0 - lw, panel.position.y + 58, lw, h - 74)
	var tw := rest - lw - (22.0 if lw > 0.0 else 50.0)
	var text := Rect2(tx, panel.position.y + 18, tw, h - 36 - (56.0 if _dlg_edit else 0.0))
	return {"panel": panel, "left": left, "text": text, "list": list, "x": x, "edit": Rect2(tx, panel.end.y - 62, tw, 46),
		"max": maxf(0.0, opts.size() * (DLG_ROW + 8.0) - 8.0 - list.size.y)}

func _dlg_text_h(w: float) -> float:
	return _font.get_multiline_string_size(str(_dlg.get("text", "")), HORIZONTAL_ALIGNMENT_LEFT, w, _fs(19)).y

## Chip penyaring di atas daftar pilihan (mis. tingkat gulungan skill).
func set_chips(l) -> void:
	if not _dlg.is_empty() and l is Array:
		_dlg["chips"] = l

func _chip_rect(lay: Dictionary, i: int) -> Rect2:
	var n: int = maxi(1, (_dlg["chips"] as Array).size())
	var l: Rect2 = lay["list"]
	var w := (l.size.x - 44.0) / n
	return Rect2(l.position.x + i * w, (lay["panel"] as Rect2).position.y + 12, w - 6.0, 36)

## Panah kecil samar di pojok kanan bawah: percakapan tampak selesai, tetapi masih ada lanjutannya.
func _hint_rect(panel_r: Rect2) -> Rect2:
	return Rect2(panel_r.end - Vector2(34, 30), Vector2(20, 16))

func _dlg_press(idx: int, p: Vector2) -> void:
	var lay := _dlg_layout()
	if (lay["x"] as Rect2).grow(10.0).has_point(p):
		main.call("dialog_close")
		return
	if str(_dlg.get("hint", "")) != "" and _hint_rect(lay["panel"]).grow(12.0).has_point(p):
		main.call("ask_npc", str(_dlg["hint"]), "")
		return
	for i in (_dlg.get("chips", []) as Array).size():
		if _chip_rect(lay, i).grow(3.0).has_point(p) and not dlg_busy:
			main.call("ask_npc", str(_dlg["chips"][i]["p"]), "")
			return
	if _dlg_edit and (lay["edit"] as Rect2).has_point(p):
		_dlg_edit.grab_focus()
		return
	if (lay["list"] as Rect2).has_point(p):
		_touch[idx] = {"role": "dlg", "pos": p, "start": p}
	elif (lay["text"] as Rect2).has_point(p):
		_touch[idx] = {"role": "dlgt", "pos": p, "start": p}

func _dlg_row_at(p: Vector2) -> int:
	var list: Rect2 = _dlg_layout()["list"]
	var y := p.y - list.position.y + _dlg_scroll
	var i := int(y / (DLG_ROW + 8.0))
	return i if fmod(y, DLG_ROW + 8.0) <= DLG_ROW and i < (_dlg["opts"] as Array).size() else -1

func _draw_dlg_list() -> void:
	if _dlg.is_empty():
		return
	var opts: Array = _dlg["opts"]
	var w := _dlg_list.size.x
	var held := -1
	for k in _touch:
		if _touch[k]["role"] == "dlg" and (_touch[k]["pos"] as Vector2).distance_to(_touch[k]["start"]) < 14.0:
			held = _dlg_row_at(_touch[k]["pos"])
	for i in opts.size():
		var y := i * (DLG_ROW + 8.0) - _dlg_scroll
		if y > _dlg_list.size.y or y < -DLG_ROW:
			continue
		var o: Dictionary = opts[i]
		var on: bool = bool(o.get("on", true)) and not dlg_busy
		var sel := str(o["l"]).begins_with("▸")
		var c := Color.html("#" + str(o.get("c", "4FC3F7"))) if str(o.get("c", "")) not in ["", "000000"] else Color(0.6, 0.72, 0.82)
		var r := Rect2(0, y, w - 6.0, DLG_ROW)
		var bg := Color(0.1, 0.17, 0.27, 0.92)
		if sel or held == i:
			bg = Color(c.r * 0.45, c.g * 0.45, c.b * 0.5, 0.95)
		_round(_dlg_list, r, bg if on else Color(0.08, 0.1, 0.14, 0.85), Color(c.r, c.g, c.b, 0.55 if on else 0.18), 9)
		_round(_dlg_list, Rect2(5, y + 11, 4, DLG_ROW - 22), c if on else Color(c.r, c.g, c.b, 0.3), Color(0, 0, 0, 0), 2)
		var sub := str(o.get("s", ""))
		var a := 1.0 if on else 0.45
		_dlg_list.draw_string(_font, Vector2(20, y + (24 if sub != "" else 34)), str(o["l"]).trim_prefix("▸"), HORIZONTAL_ALIGNMENT_LEFT, w - 40, _fs(17), Color(1, 1, 1, a))
		if sub != "":
			_dlg_list.draw_string(_font, Vector2(20, y + 44), sub, HORIZONTAL_ALIGNMENT_LEFT, w - 40, _fs(12), Color(0.75, 0.88, 1.0, 0.85 * a))
	var mx: float = _dlg_layout()["max"]
	if mx > 0.0:
		var vh := _dlg_list.size.y
		var th := vh * vh / (vh + mx)
		_round(_dlg_list, Rect2(w - 4, (vh - th) * _dlg_scroll / mx, 4, th), Color(0.7, 0.88, 1.0, 0.6), Color(0, 0, 0, 0), 2)

func _draw_dlg_text() -> void:
	if _dlg.is_empty():
		return
	_dlg_text.draw_multiline_string(_font, Vector2(0, 22 - _dlg_tscroll), str(_dlg["text"]), HORIZONTAL_ALIGNMENT_LEFT, _dlg_text.size.x, _fs(19), -1, Color(1, 1, 1))

## Kotak bersudut bulat (gaya kaca) pada kanvas mana pun.
var _sb := {}

func _round(ci: CanvasItem, r: Rect2, col: Color, line: Color, rad: int, lw := 1) -> void:
	var k := "%s%s%d%d" % [col, line, rad, lw]
	var b: StyleBoxFlat = _sb.get(k)
	if b == null:
		if _sb.size() > 300:
			_sb.clear()
		b = StyleBoxFlat.new()
		b.bg_color = col
		b.border_color = line
		b.set_border_width_all(lw if line.a > 0.0 else 0)
		b.set_corner_radius_all(rad)
		b.anti_aliasing = true
		_sb[k] = b
	ci.draw_style_box(b, r)

## Tanda silang untuk menutup kotak, selalu di pojok kanan atas.
func _draw_x(r: Rect2) -> void:
	var c := r.get_center()
	draw_circle(c, 19, Color(0.5, 0.14, 0.18, 0.95))
	draw_arc(c, 19, 0, TAU, 32, Color(1, 0.75, 0.75, 0.8), 1.5, true)
	for k in [Vector2(7, 7), Vector2(7, -7)]:
		draw_line(c - k, c + k, Color(1, 1, 1), 3.0, true)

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
	var close := Rect2(panel.end.x - 54, panel.position.y + 8, 46, 46)
	return {"panel": panel, "left": left, "right": right, "close": close, "keys": keys}

func _modal_press(p: Vector2) -> bool:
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
		draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.18))
		var lay := _dlg_layout()
		var panel: Rect2 = lay["panel"]
		_round(self, panel, Color(0.035, 0.065, 0.125, 0.94), Color(0.6, 0.85, 1.0, 0.7), 16, 2)
		_draw_x(lay["x"])
		# kiri: potret + nama + jabatan
		var lf: Rect2 = lay["left"]
		var who: Dictionary = _dlg.get("who", {})
		var pr := Rect2(lf.position + Vector2((lf.size.x - 150) * 0.5, 0), Vector2(150, 150))
		draw_circle(pr.get_center(), 76, Color(0.12, 0.2, 0.32, 0.95))
		if bool(who.get("board", false)):
			var bi := _icon(str(who.get("icon", "menu_quest")))
			if bi:
				draw_texture_rect(bi, pr.grow(-30.0), false)
		if _pvp:
			draw_texture_rect(_pvp.get_texture(), pr, false)
		draw_arc(pr.get_center(), 76, 0, TAU, 48, GOLD, 2.5)
		var nm := str(who.get("name", _dlg["title"]))
		_txt(Vector2(lf.position.x, pr.end.y + 26), nm, 18, GOLD, HORIZONTAL_ALIGNMENT_CENTER, lf.size.x)
		var ttl := str(who.get("title", ""))
		if ttl == "" and nm != str(_dlg["title"]):
			ttl = str(_dlg["title"])
		if ttl != "":
			_txt(Vector2(lf.position.x, pr.end.y + 48), ttl, 13, Color(0.75, 0.9, 1.0), HORIZONTAL_ALIGNMENT_CENTER, lf.size.x)
		draw_line(Vector2(lf.end.x + 8, panel.position.y + 18), Vector2(lf.end.x + 8, panel.end.y - 18), Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.4), 1.5)
		# tengah: teks, kanan: pilihan menurun (digambar di kontrol berpotong)
		var li: Rect2 = lay["list"]
		_dlg_list.position = li.position
		_dlg_list.size = li.size
		_dlg_list.queue_redraw()
		var tr: Rect2 = lay["text"]
		_dlg_text.position = tr.position
		_dlg_text.size = tr.size
		_dlg_text.queue_redraw()
		if _dlg_edit:
			_dlg_edit.position = (lay["edit"] as Rect2).position
			_dlg_edit.size = (lay["edit"] as Rect2).size
		if str(_dlg.get("hint", "")) != "":
			var hc := _hint_rect(panel).get_center()
			var ha := 0.30 + 0.16 * sin(Time.get_ticks_msec() * 0.003)
			draw_polyline(PackedVector2Array([hc + Vector2(-3, -5), hc + Vector2(3, 0), hc + Vector2(-3, 5)]), Color(0.8, 0.85, 1.0, ha), 2.0, true)
		var chips: Array = _dlg.get("chips", [])
		for i in chips.size():
			var cr := _chip_rect(_dlg_layout(), i)
			var cc := Color.html("#" + str(chips[i]["c"]))
			var sel := bool(chips[i]["on"])
			_round(self, cr, Color(cc.r * 0.5, cc.g * 0.5, cc.b * 0.5, 0.95) if sel else Color(0.08, 0.13, 0.2, 0.9), Color(cc.r, cc.g, cc.b, 1.0 if sel else 0.5), 9, 2 if sel else 1)
			_txt(cr.position + Vector2(2, 24), str(chips[i]["l"]), 12, Color(1, 1, 1, 1.0 if sel else 0.75), HORIZONTAL_ALIGNMENT_CENTER, cr.size.x - 4)
		if dlg_busy:
			_txt(Vector2(li.position.x, panel.position.y + 40), "…", 26, GOLD)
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
		_draw_x(lay2["close"])

func _press(idx: int, p: Vector2) -> void:
	if window() and _dlg.is_empty():
		window().call("press", idx, p)
		return
	if not _dlg.is_empty():
		_dlg_press(idx, p)
		queue_redraw()
		return
	if _panel_drag_press(idx, p):
		return
	if not _stor and _map_press(idx, p):
		queue_redraw()
		return
	if _modal_press(p) or _panel_press(p):
		queue_redraw()
		return
	if _slot_pick_press(p):
		queue_redraw()
		return
	if _loot_press(p):
		queue_redraw()
		return
	if _left_press(p):
		queue_redraw()
		return
	# ketuk minimap = peta area besar (ketuk lokasi untuk berjalan)
	if _map_rect().has_point(p):
		# ketuk = peta area besar; cubit dua jari = zoom minimap
		_touch[idx] = {"role": "mini", "pos": p, "start": p, "multi": _has_role("mini")}
		if _touch[idx]["multi"]:
			for k in _touch:
				if _touch[k]["role"] == "mini":
					_touch[k]["multi"] = true
		queue_redraw()
		return
	if _buff_press(p):
		queue_redraw()
		return
	var b := _hit_button(p)
	if b != "":
		_touch[idx] = {"role": b, "pos": p, "start": p}
		if not (b in ["attack", "skill", "s1", "s2", "s3", "s4", "dodge", "jump", "block"]):
			Snd.play("ui_tap", null, -8.0)
		if b.length() == 2 and b[0] == "s" and not ((main.get("player").get("slots") as Array)[int(b[1]) - 1] is Dictionary):
			_touch.erase(idx)
			open_slot_pick(int(b[1]) - 1)
			queue_redraw()
			return
		if b in AIMABLE:
			# skill: ketuk = cast biasa, geser = bidik arah/area lalu lepas untuk cast
			_aim[idx] = {"id": b, "start": _btn(b)[0], "vec": Vector2.ZERO, "at": Time.get_ticks_msec()}
			queue_redraw()
			return
		if b.length() == 2 and b[0] == "g":
			main.get("player").call("set_group", int(b[1]) - 1)
			_group_t = 1.0
			_touch.erase(idx)
			Bridge.vibrate(12)
			queue_redraw()
			return
		if b in ["hp", "mp", "mount_q", "pet_q", "sit_q", "guard_q"]:
			# ketuk = pakai, tahan = pilih barang untuk tombol ini
			_touch[idx]["at"] = Time.get_ticks_msec()
			queue_redraw()
			return
		if b == "buff_t":
			_touch.erase(idx)
			Bridge.state["buff_row"] = 0 if _buff_open() else 1
			Bridge.save_state()
			Bridge.vibrate(12)
			queue_redraw()
			return
		if b == "attack":
			attack_held = true
		main.call("on_button", b)
		queue_redraw()
		return
	var s := _sz()
	if _try_pinch(idx, p):
		queue_redraw()
		return
	if p.x < s.x * 0.42 and p.y > s.y * 0.3 and not _has_role("joy"):
		_touch[idx] = {"role": "joy", "pos": p, "start": p, "at": Time.get_ticks_msec()}
		_joy_origin = p
		_joy_knob = p
		move = Vector2.ZERO
	else:
		_touch[idx] = {"role": "cam", "pos": p, "start": p, "at": Time.get_ticks_msec()}
		_pinch_d = -1.0
	queue_redraw()

## Dua jari menyentuh layar hampir bersamaan dan berdekatan = cubit untuk zoom, walau salah satunya
## jatuh di daerah joystick. Dua jempol (joystick + kamera) selalu berjauhan sehingga tidak tertukar.
func _try_pinch(idx: int, p: Vector2) -> bool:
	for k in _touch:
		var o: Dictionary = _touch[k]
		if not (str(o["role"]) in ["joy", "cam"]):
			continue
		var still: bool = (o["pos"] as Vector2).distance_to(o["start"]) < 40.0
		var fresh: bool = Time.get_ticks_msec() - int(o["at"]) < 450
		if not (still and fresh) or (o["pos"] as Vector2).distance_to(p) > _sz().x * 0.46:
			continue
		if str(o["role"]) == "joy":
			move = Vector2.ZERO
		o["role"] = "cam"
		o["pinch"] = true
		_touch[idx] = {"role": "cam", "pos": p, "start": p, "at": Time.get_ticks_msec(), "pinch": true}
		_pinch_d = (o["pos"] as Vector2).distance_to(p)
		return true
	return false

func _release(idx: int) -> void:
	charwin.release()
	if window() and window().visible:
		window().call("release", idx)
		return
	if not _touch.has(idx):
		return
	var role: String = _touch[idx]["role"]
	var tstart: Vector2 = _touch[idx].get("start", _touch[idx]["pos"])
	var tpos: Vector2 = _touch[idx]["pos"]
	var pinched: bool = _touch[idx].get("pinch", false)
	var multi: bool = _touch[idx].get("multi", false)
	_touch.erase(idx)
	if role == "dlg":
		if tstart.distance_to(tpos) < 14.0 and not dlg_busy and not _dlg.is_empty():
			var row := _dlg_row_at(tpos)
			if row >= 0:
				main.call("dialog_choice", row)
		return
	if role == "dlgt":
		return
	if role == "mini" or role == "map":
		mapv.release()
		if not pinched and not multi and tstart.distance_to(tpos) < 14.0:
			if role == "mini":
				toggle_panel("lmap")
			elif panel in MAP_PANELS:
				mapv.tap(tpos)
		queue_redraw()
		return
	if role in ["hp", "mp", "mount_q", "pet_q", "sit_q", "guard_q"]:
		main.call("on_button", role)
		queue_redraw()
		return
	if role == "plist":
		if tstart.distance_to(tpos) < 14.0:
			_quest_tap(tpos)
		return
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
	if role == "cam" and not pinched and tstart.distance_to(tpos) < 12.0 and not _has_role("cam"):
		# ketuk di dunia = pilih target
		main.call("select_at_screen", tpos)
	if role == "joy":
		move = Vector2.ZERO
	elif role == "attack":
		attack_held = _has_role("attack")
	elif role == "cam":
		_pinch_d = -1.0
		_two.clear()
	queue_redraw()

func _drag(idx: int, p: Vector2, rel: Vector2) -> void:
	if window() and window().visible:
		window().call("drag", idx, p, rel)
		return
	if _touch.has(idx) and str(_touch[idx]["role"]) in ["map", "mini"]:
		_touch[idx]["pos"] = p
		var role0 := str(_touch[idx]["role"])
		var pts := _role_points(role0)
		if role0 == "map":
			mapv.drag(pts, rel)
		elif pts.size() >= 2:
			mapv.pinch_mini((pts[0] as Vector2).distance_to(pts[1]))
		queue_redraw()
		return
	if _touch.has(idx) and str(_touch[idx]["role"]) in ["dlg", "dlgt", "plist"]:
		_touch[idx]["pos"] = p
		match str(_touch[idx]["role"]):
			"dlg":
				_dlg_scroll = clampf(_dlg_scroll - rel.y, 0.0, float(_dlg_layout()["max"]))
			"dlgt":
				var tr: Rect2 = _dlg_layout()["text"]
				_dlg_tscroll = clampf(_dlg_tscroll - rel.y, 0.0, maxf(0.0, _dlg_text_h(tr.size.x) + 12.0 - tr.size.y))
			"plist":
				_q_scroll = clampf(_q_scroll - rel.y, 0.0, _q_max)
		return
	if (panel == "char" and win_tab == "char" or panel == "bag") and _view_rect(_sz()).has_point(p):
		var cv0: Node = main.get("charview")
		if cv0:
			cv0.call("rotate_by", rel.x)
		return
	if not _dlg.is_empty() or _stor or panel != "":
		return
	if not _touch.has(idx):
		return
	var role: String = _touch[idx]["role"]
	_touch[idx]["pos"] = p
	if (panel == "char" and win_tab == "char" or panel == "bag") and _view_rect(_sz()).has_point(p):
		var cv: Node = main.get("charview")
		if cv:
			cv.call("rotate_by", rel.x)
		return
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
			_two_fingers(idx, rel)
		else:
			main.get("cam").call("orbit", rel.x, rel.y)

## Dua jari di layar: searah = kamera bergeser ikut jari, mendekat/menjauh = zoom. Jenis gerakan
## ditentukan sekali di awal supaya zoom tidak ikut menggeser dan sebaliknya.
func _two_fingers(idx: int, rel: Vector2) -> void:
	var ids := []
	for k in _touch:
		if str(_touch[k]["role"]) == "cam":
			ids.append(k)
	ids = ids.slice(0, 2)
	if not idx in ids:
		return
	var a: Vector2 = _touch[ids[0]]["pos"]
	var b: Vector2 = _touch[ids[1]]["pos"]
	if _two.get("ids") != ids:
		_two = {"ids": ids, "a": a, "b": b, "mode": ""}
		if idx == ids[0]:
			_two["a"] = a - rel
		else:
			_two["b"] = b - rel
		for k in ids:
			_touch[k]["pinch"] = true
	var d := a.distance_to(b)
	if str(_two["mode"]) == "":
		var va: Vector2 = a - _two["a"]
		var vb: Vector2 = b - _two["b"]
		if minf(va.length(), vb.length()) > 7.0:
			_two["mode"] = "pan" if va.normalized().dot(vb.normalized()) > 0.45 else "zoom"
		elif maxf(va.length(), vb.length()) > 42.0:
			_two["mode"] = "zoom"
		_pinch_d = d
		return
	if str(_two["mode"]) == "pan":
		main.get("cam").call("slide", rel * 0.5, _sz().y)
	else:
		if _pinch_d > 0.0:
			main.get("cam").call("zoom", d / _pinch_d)
		_pinch_d = d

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
	if main and mapv.ctl == null:
		mapv.setup(self, main)
		desk = Desk.new()
		add_child(desk)
		desk.call("setup", self, main)
		work = Workshop.new()
		add_child(work)
		work.call("setup", self, main)
		charwin.setup(self, main)
		skilltree.setup(self, main)
	charwin.tick()
	var cv: Node = main.get("charview") if main else null
	if cv and panel == "bag" and cv.get("vp") == null:
		_open_view()
	elif cv and cv.get("vp") != null and not panel in ["bag", "char"]:
		cv.call("close")
	if mapv.ctl and not (panel in MAP_PANELS):
		mapv.show_panel("", Rect2())
	if _q_ctrl:
		_q_ctrl.visible = panel == "quest"
	_tick_beast(delta)
	# tahan tombol skill tanpa digeser = ganti skill slot itu
	for k in _aim.keys():
		var am: Dictionary = _aim[k]
		if str(am["id"]) != "skill" and (am["vec"] as Vector2).length() < 14.0 and Time.get_ticks_msec() - int(am.get("at", 0)) > 550:
			_aim.erase(k)
			_touch.erase(k)
			main.call("aim_hide")
			open_slot_pick(int(str(am["id"])[1]) - 1)
			Bridge.vibrate(25)
	for k in _touch.keys():
		if str(_touch[k]["role"]) in ["mount_q", "pet_q"] and Time.get_ticks_msec() - int(_touch[k].get("at", 0)) > 500:
			# tahan = pilih tunggangan / pet lain
			ride_tab = "mount" if str(_touch[k]["role"]) == "mount_q" else "pet"
			_touch.erase(k)
			Bridge.vibrate(25)
			if panel != "ride":
				toggle_panel("ride")
			break
		if str(_touch[k]["role"]) in ["hp", "mp"] and Time.get_ticks_msec() - int(_touch[k].get("at", 0)) > 500:
			var pb := str(_touch[k]["role"])
			_touch.erase(k)
			Bridge.vibrate(25)
			main.call("pick_potion", pb)
			break
	if main and main.get("player"):
		main.get("player").set("want_block", _has_role("block"))
	_group_t = maxf(_group_t - delta * 3.0, 0.0)
	for k in _ready_t.keys():
		_ready_t[k] = float(_ready_t[k]) - delta
		if _ready_t[k] <= 0.0:
			_ready_t.erase(k)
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

var _raw_text := false
## Ukuran tulisan untuk layar HP: huruf kecil dinaikkan paling banyak (setelan "Ukuran tulisan").
func _fs(size: int) -> int:
	var k: float = [1.0, 1.0, 1.12][clampi(int(main.call("setting", "text", 1)), 0, 2)] if main else 1.0
	if k == 1.0 and int(main.call("setting", "text", 1)) == 0:
		return size
	var v := float(size)
	if size <= 26:
		v = lerpf(16.0, 28.0, clampf((size - 10.0) / 16.0, 0.0, 1.0))
	return int(round(v * k))

func _txt(p: Vector2, t: String, size: int, col: Color, align := HORIZONTAL_ALIGNMENT_LEFT, width := -1.0) -> void:
	var small := size
	if not _raw_text:
		size = _fs(size)
	# teks yang tidak muat di kotaknya dikecilkan lagi sampai muat (paling kecil ukuran aslinya)
	if width > 0.0:
		while size > small and _font.get_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, -1, size).x > width:
			size -= 1
	# teks gelap (di atas pil emas) tanpa garis tepi supaya tetap terbaca
	if col.get_luminance() > 0.25:
		draw_string_outline(_font, p, t, align, width, size, 6, Color(0, 0, 0, 0.75 * col.a))
	draw_string(_font, p, t, align, width, size, col)

func _bar(r: Rect2, frac: float, col: Color, label := "") -> void:
	draw_rect(r, Color(0, 0, 0, 0.55))
	var f := r
	f.size.x = r.size.x * clampf(frac, 0.0, 1.0)
	draw_rect(f, col)
	draw_rect(Rect2(f.position, Vector2(f.size.x, f.size.y * 0.4)), Color(1, 1, 1, 0.18))
	draw_rect(r, UI_LINE, false, 1.5)
	if label != "":
		var bs := int(r.size.y * 0.85)
		draw_string_outline(_font, r.position + Vector2(6, r.size.y - 3), label, HORIZONTAL_ALIGNMENT_LEFT, -1, bs, 5, Color(0, 0, 0, 0.75))
		draw_string(_font, r.position + Vector2(6, r.size.y - 3), label, HORIZONTAL_ALIGNMENT_LEFT, -1, bs, Color(1, 1, 1))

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
	if not panel in MAP_PANELS:
		draw_set_transform(Vector2(-3, -3), 0.0, Vector2(1.2, 1.2))
		_raw_text = true
		_draw_player_frame(p, s)
		_draw_dungeon()
		_raw_text = false
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	if panel in MAP_PANELS:
		# peta besar: HUD lain disembunyikan supaya peta dan dunia di belakangnya terbaca
		_draw_panel(s, p)
		return
	_draw_left(s)
	_draw_big(s, get_process_delta_time())
	# --- target (tengah atas)
	var tg: Node3D = main.get("target")
	if tg and is_instance_valid(tg) and tg.get("alive"):
		var w := 360.0
		var x := s.x * 0.5 - 340.0
		var rk: int = tg.get("rank")
		var col := Color(0.95, 0.25, 0.2) if rk == 0 else (Color(1.0, 0.5, 0.1) if rk == 2 else Color(0.8, 0.35, 1.0))
		var tag := "" if rk == 0 else (Bridge.t("BOSS") + " · " if rk == 2 else Bridge.t("MINI BOSS") + " · ")
		_txt(Vector2(x, 34), "%sLv%d %s" % [tag, tg.get("level"), Bridge.t(str(tg.get("stats").get("name", "")))], 20, Color(1, 1, 1) if rk == 0 else GOLD, HORIZONTAL_ALIGNMENT_CENTER, w)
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
	if main.get("duel").on():
		main.get("duel").draw_top(self, s)
	# --- minimap + dua baris menu ikon
	var mr := _map_rect()
	_draw_minimap(mr)
	for id in MENU_ROW1 + MENU_ROW2 + MENU_ROW3:
		_draw_tile(id, Bridge.t(MENU_LABEL[id]))
	_draw_loot(s)
	# --- toast & banner
	if _toast_t > 0.0:
		var a := clampf(_toast_t * 2.0, 0.0, 1.0)
		_txt(Vector2(0, s.y * 0.45), _toast, 26, Color(1, 0.9, 0.6, a), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	if _banner_t > 0.0:
		var a2 := clampf(minf(_banner_t, 3.5 - _banner_t) * 2.0, 0.0, 1.0)
		draw_rect(Rect2(s.x * 0.28, s.y * 0.30 - 44, s.x * 0.44, 84), Color(0, 0, 0, 0.45 * a2))
		draw_line(Vector2(s.x * 0.28, s.y * 0.30 + 40), Vector2(s.x * 0.72, s.y * 0.30 + 40), Color(GOLD.r, GOLD.g, GOLD.b, a2), 2.0)
		_txt(Vector2(0, s.y * 0.30), _banner, 40, Color(1, 1, 1, a2), HORIZONTAL_ALIGNMENT_CENTER, s.x)
		_txt(Vector2(0, s.y * 0.30 + 30), _banner_sub, 18, Color(0.85, 0.92, 1.0, a2), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	# --- gerbang
	var gp: float = main.get("gate_progress")
	if gp > 0.0:
		var c := Vector2(s.x * 0.5, s.y * 0.62)
		draw_arc(c, 42, -PI * 0.5, -PI * 0.5 + TAU * gp, 48, Color(0.4, 0.9, 1.0), 6.0)
		_txt(c + Vector2(-200, 70), "%s %s" % [Bridge.t("Menuju"), main.get("gate_name")], 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 400)
	# --- mati
	if not p.get("alive"):
		draw_rect(Rect2(Vector2.ZERO, s), Color(0.3, 0.0, 0.0, 0.35))
		_txt(Vector2(0, s.y * 0.28), Bridge.t("TUMBANG"), 54, Color(1, 0.4, 0.35), HORIZONTAL_ALIGNMENT_CENTER, s.x)
		_txt(Vector2(0, s.y * 0.28 + 46), ("%s %d" % [Bridge.t("Ke titik simpan dalam" if main.get("revive_ask") else "Bangkit dalam"), int(ceil(float(main.get("revive_t"))))]) if float(main.get("revive_t")) < 600.0 else Bridge.t("Timmu masih bertarung"), 24, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, s.x)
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
	_draw_buffs(p)
	# --- klaster tempur: lingkaran kaca transparan bergradasi + gambar
	var cls := str(p.get("cls"))
	_draw_art("attack", str(p.get("cdata").get("art", "atk_" + cls.to_lower() + "_s")), 0.0, 0, p.get("cdata")["col"])
	_draw_art("skill", str(BASIC_ICON.get(cls, "crossed_swords")) + "_s", float(p.get("skill_cd")) / 7.0, int(ceil(float(p.get("skill_cd")))), p.get("cdata")["col"])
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
			_draw_art(id, _skill_art(d), float(scd[i]) / cd_total, int(ceil(float(scd[i]))), p.call("_skill_col", d), low_mp or Hidden.locked(d))
			if Hidden.locked(d):
				_draw_skill_lock(_btn(id))
		else:
			_draw_glass(id, "plus_g", 0.0, 0, Color(0.6, 0.65, 0.7))
	if p.get("flying"):
		_draw_glass("jump", "act_up", 0.0, 0, Color(0.7, 1.0, 0.8))
		_draw_glass("dodge", "act_down", 0.0, 0, Color(0.6, 0.9, 1.0))
	else:
		_draw_glass("dodge", "act_dodge", float(p.get("dodge_cd")) / 1.0, 0, Color(0.6, 0.9, 1.0))
		_draw_glass("jump", "act_jump", 0.0, 0, Color(0.7, 1.0, 0.8))
	if _lay.has("block"):
		var bl := bool(p.get("blocking"))
		var gcd := float(p.get("guard_cd"))
		_draw_glass("block", "act_block", gcd / 2.0, int(ceil(gcd)), Color(1.0, 0.82, 0.42) if not bl else Color(0.45, 1.0, 0.6))
		if bl:
			var bb: Array = _btn("block")
			_txt(Vector2((bb[0] as Vector2).x - 90, (bb[0] as Vector2).y - float(bb[1]) - 12), "%s %d" % [Bridge.t("Batas tahan"), int(p.call("block_limit"))], 14, Color(1, 1, 1, 0.95), HORIZONTAL_ALIGNMENT_CENTER, 180)
	if p.call("can_fly"):
		_draw_glass("fly", "act_fly", 0.0, 0, Color(1.0, 0.85, 0.45))
		var fb: Array = _btn("fly")
		var fr := clampf(float(p.get("fly_t")) / maxf(float(p.get("fly_max")), 1.0), 0.0, 1.0)
		draw_arc(fb[0], float(fb[1]) + 5.0, -PI * 0.5, -PI * 0.5 + TAU * fr, 48, Color(0.45, 1.0, 0.6) if fr > 0.25 else Color(1.0, 0.45, 0.35), 4.0)
		var fl := Bridge.t("TERBANG")
		if p.get("flying"):
			fl = "%s · %d m" % [Bridge.t("MENDARAT"), int(p.get("fly_h"))]
		_txt(Vector2((fb[0] as Vector2).x - 80, (fb[0] as Vector2).y - float(fb[1]) - 12), fl, 13, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_CENTER, 160)
	var pc: float = float(p.get("potion_cd")) / 3.0
	for pb in ["hp", "mp"]:
		var pid: String = main.call("potion_of", pb)
		var pg: Dictionary = main.call("_good", pid)
		_draw_glass(pb, _bag_icon(pid, str(pg.get("kind", "POTION" if pb == "hp" else "ETHER"))) + "_g", pc, 0, Color.html("#" + str(pg.get("col", "FF6666" if pb == "hp" else "7399FF"))), false, _bag_n(pid))
	for tb in ["mount", "pet"]:
		_draw_quick(tb)
	_draw_stance("sit_q", "act_sit", "BANGUN" if p.get("resting") else "DUDUK", bool(p.get("resting")), Color(0.6, 0.95, 0.75))
	if _lay.has("stall_q"):
		_draw_stance("stall_q", "act_stall", "TOKOKU", bool(main.stall.get("live")), Color(1.0, 0.78, 0.4))
		_draw_stance("cook_q", "act_cook", "MASAK", false, Color(1.0, 0.65, 0.45))
	var arm := bool(p.call("armed"))
	_draw_stance("guard_q", "act_guard", "SANTAI" if arm else "SIAGA", arm, Color(1.0, 0.72, 0.42))
	# lencana kelompok skill
	var ng := int(p.call("groups"))
	if ng > 1:
		for g in ng:
			var gb: Array = _btn("g%d" % (g + 1))
			var on := g == int(p.get("group"))
			var gr: float = float(gb[1]) + (3.0 + 5.0 * maxf(_group_t, 0.0) if on else 0.0)
			draw_circle(gb[0], gr, Color(0.95, 0.72, 0.22, 0.95) if on else Color(0.04, 0.08, 0.16, 0.62))
			draw_arc(gb[0], gr, 0, TAU, 32, Color(1, 0.92, 0.6) if on else Color(0.6, 0.85, 1.0, 0.55), 1.6, true)
			_txt((gb[0] as Vector2) + Vector2(-20, 6), str(g + 1), 17, Color(0.12, 0.07, 0.0) if on else Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_CENTER, 40)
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
		var lab := Bridge.t(il)
		var tw := _font.get_string_size(lab, HORIZONTAL_ALIGNMENT_LEFT, -1, 17).x + 24.0
		var lr := Rect2(ac + Vector2(-tw * 0.5, -86), Vector2(tw, 30))
		draw_rect(lr, Color(0.03, 0.06, 0.12, 0.85))
		draw_rect(lr, Color(0.45, 0.9, 1.0, 0.8), false, 1.5)
		_txt(lr.position + Vector2(0, 21), lab, 17, Color(0.85, 0.97, 1.0), HORIZONTAL_ALIGNMENT_CENTER, tw)
	_draw_slot_pick(s, p)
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

## Nama gambar ilustrasi skill: gambar khusus skill itu bila ada, selain itu gambar jenisnya.
func _skill_art(d: Dictionary) -> String:
	var own := "sk_" + str(d.get("id", ""))
	if _icon(own):
		return own
	var ic := str(d.get("icon", ""))
	if ic == "":
		ic = str(EFF_ICON.get(str(d.get("eff", "")), "crossed_swords"))
	return ic + "_s" if _icon(ic + "_s") else ic

var _ready_t := {}         # tombol → sisa kilau "siap" setelah cooldown habis
var _was_cd := {}
var _group_t := 0.0

const Hidden = preload("res://scripts/hidden.gd")
## Gembok kecil di tepi tombol skill Hidden Class selama senjata khasnya tidak dipegang.
func _draw_skill_lock(b: Array) -> void:
	var c: Vector2 = (b[0] as Vector2) + Vector2(float(b[1]) * 0.68, float(b[1]) * 0.62)
	draw_circle(c, 14.0, Color(0.04, 0.05, 0.09, 0.95))
	draw_arc(c, 14.0, 0, TAU, 28, Color(1.0, 0.80, 0.38, 0.95), 1.6, true)
	draw_arc(c + Vector2(0, -2.5), 4.2, PI, TAU, 12, Color(1.0, 0.86, 0.5), 2.2, true)
	draw_rect(Rect2(c + Vector2(-5.5, -2.0), Vector2(11, 8.5)), Color(1.0, 0.86, 0.5))

## Tombol skill: ilustrasi penuh, pendar berwarna yang berdenyut, kilau saat cooldown selesai, kilat saat ditekan.
func _draw_art(id: String, art: String, cd: float, cd_num: int, col: Color, dim := false) -> void:
	var b: Array = _btn(id)
	var c: Vector2 = b[0]
	var r: float = b[1]
	if r <= 0.0:
		return
	var pressed := false
	for k in _touch:
		if _touch[k]["role"] == id:
			pressed = true
	if _was_cd.get(id, 0.0) > 0.0 and cd <= 0.0:
		_ready_t[id] = 0.5
	_was_cd[id] = cd
	var now := Time.get_ticks_msec() / 1000.0
	var rr := r * (0.92 if pressed else 1.0)
	var ready := cd <= 0.0 and not dim
	if ready:
		var pulse := 0.5 + 0.5 * sin(now * 2.6 + c.x * 0.01)
		for k in 3:
			draw_arc(c, rr + 2.0 + k * 2.2, 0, TAU, 48, Color(col.r, col.g, col.b, (0.34 - k * 0.10) * (0.55 + 0.45 * pulse)), 2.4, true)
	draw_circle(c, rr + 1.5, Color(0, 0, 0, 0.45))
	var tex := _icon(art)
	if tex:
		draw_texture_rect(tex, Rect2(c - Vector2(rr, rr), Vector2(rr, rr) * 2.0), false, Color(0.42, 0.42, 0.5) if dim else (Color(0.62, 0.62, 0.68) if cd > 0.0 else Color(1, 1, 1)))
	if ready:
		# kilau berputar di tepi
		var a := now * 1.7 + c.y * 0.02
		draw_arc(c, rr - 1.0, a, a + 0.9, 16, Color(1, 1, 1, 0.75), 2.2, true)
		draw_arc(c, rr - 1.0, a + PI, a + PI + 0.5, 12, Color(col.r, col.g, col.b, 0.8), 2.0, true)
	if pressed:
		draw_circle(c, rr, Color(1, 1, 1, 0.25))
		draw_arc(c, rr + 5.0, 0, TAU, 48, Color(1, 1, 1, 0.8), 2.0, true)
	if cd > 0.0:
		var pts := PackedVector2Array([c])
		for k in 37:
			var aa := -PI * 0.5 + TAU * clampf(cd, 0.0, 1.0) * k / 36.0
			pts.append(c + Vector2(cos(aa), sin(aa)) * rr)
		draw_colored_polygon(pts, Color(0, 0, 0, 0.52))
		var e := -PI * 0.5 + TAU * clampf(cd, 0.0, 1.0)
		draw_line(c, c + Vector2(cos(e), sin(e)) * rr, Color(1, 1, 1, 0.6), 1.5, true)
		if cd_num > 0:
			_txt(Vector2(c.x - rr, c.y + rr * 0.28), str(cd_num), int(rr * 0.72), Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, rr * 2.0)
	var rt: float = _ready_t.get(id, 0.0)
	if rt > 0.0:
		draw_arc(c, rr + (0.5 - rt) * 46.0, 0, TAU, 48, Color(1, 1, 1, rt * 1.6), 3.0, true)

## Ubin menu: kotak kaca bersudut bulat, ikon dua warna, garis aksen, label kecil.
const TILE_COL := {"auto": "ffb63a", "event": "ff6a9a", "mall": "ffb63a", "trade": "7fe06a", "social": "4fd0e8", "settings": "a8b8d0", "exit": "ff6a5a",
	"status": "5ac8ff", "skills": "b48cff", "questm": "ffc84a", "map": "4fe0a0", "bag": "ffa04a", "ride": "ff9c6a", "team": "5ab4ff", "frag": "9af0ff", "hall": "ffd24a"}

func _draw_tile(id: String, label: String) -> void:
	var b: Array = _btn(id)
	var c: Vector2 = b[0]
	var col := Color.html("#" + str(TILE_COL.get(id, "5ac8ff")))
	var on := panel == id or (id == "questm" and panel == "quest") or (id == "map" and panel in MAP_PANELS)
	for k in _touch:
		if _touch[k]["role"] == id:
			on = true
	if id == "auto":
		on = bool(main.get("auto_on"))
	var h := 28.0 if on else 27.0
	var r := Rect2(c - Vector2(h, h), Vector2(h, h) * 2.0)
	_round(self, r, Color(col.r * 0.42, col.g * 0.42, col.b * 0.48, 0.92) if on else Color(0.05, 0.09, 0.17, 0.62), Color(col.r, col.g, col.b, 0.95 if on else 0.42), 15, 1)
	_round(self, Rect2(r.position.x + 14, r.end.y - 4.0, r.size.x - 28, 3.0), Color(col.r, col.g, col.b, 0.95), Color(0, 0, 0, 0), 1)
	var tex := _icon("hm_" + id)
	if tex:
		draw_texture_rect(tex, Rect2(c - Vector2(20, 21.5), Vector2(40, 40)), false)
	if id == "auto" and on:
		var a := Time.get_ticks_msec() / 400.0
		for k in 3:
			draw_arc(c, 34.0, a + k * TAU / 3.0, a + k * TAU / 3.0 + 1.2, 14, Color(1.0, 0.8, 0.3, 0.95), 3.0, true)
	_txt(Vector2(c.x - 37, r.end.y + 15), label, 9, Color(1, 1, 1, 0.95), HORIZONTAL_ALIGNMENT_CENTER, 74)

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
# --- potret wajah pemain (head.webp dari portrait.gd; ukuran lingkaran sama dengan OwnHeadBadge di launcher)
const PortraitScript = preload("res://scripts/portrait.gd")
const FACE_CIRCLE := 0.30   # garis tengah lingkaran (m)
const FACE_BELOW := 0.17    # tepi bawah lingkaran di bawah tulang kepala (m)
var _face: ImageTexture = null

func load_face() -> void:
	var dir := str(Bridge.session.get("portraitDir", ""))
	if dir == "" or not FileAccess.file_exists(dir + "/head.webp"):
		return
	# potret versi lama berbingkai lain: tunggu yang baru
	if FileAccess.get_file_as_string(dir + "/ver.txt").strip_edges() != PortraitScript.VERSION:
		return
	var im := Image.new()
	if im.load_webp_from_buffer(FileAccess.get_file_as_bytes(dir + "/head.webp")) != OK:
		return
	im.generate_mipmaps()
	_face = ImageTexture.create_from_image(im)

## Wajah di dalam lingkaran; rambut keluar di atas dan samping, leher terpotong tepi bawah lingkaran.
func _draw_face(c: Vector2, r: float) -> void:
	var h := r * 2.0 * PortraitScript.HEAD_SPAN / FACE_CIRCLE
	var bottom := c.y + r + r * 2.0 * (PortraitScript.HEAD_BELOW - FACE_BELOW) / FACE_CIRCLE
	var box := Rect2(c.x - h * 0.5, bottom - h, h, h)
	var uv := func(q: Vector2) -> Vector2: return (q - box.position) / box.size
	var pts := PackedVector2Array([Vector2(box.position.x, box.position.y), Vector2(box.end.x, box.position.y), Vector2(box.end.x, c.y)])
	for i in 25:
		var a := PI * i / 24.0
		pts.append(c + Vector2(cos(a), sin(a)) * r)
	pts.append(Vector2(box.position.x, c.y))
	var uvs := PackedVector2Array()
	for q in pts:
		uvs.append(uv.call(q))
	draw_colored_polygon(pts, Color.WHITE, uvs, _face)
	# rambut samping memudar tepat di bawah garis tengah
	var fade := r * 0.32
	for sd in [-1.0, 1.0]:
		var edge := box.position.x if sd < 0.0 else box.end.x
		for k in 4:
			var y0 := fade * k / 4.0
			var y1 := fade * (k + 1) / 4.0
			var q4 := PackedVector2Array([Vector2(edge, c.y + y0), Vector2(c.x + sd * sqrt(r * r - y0 * y0), c.y + y0),
				Vector2(c.x + sd * sqrt(r * r - y1 * y1), c.y + y1), Vector2(edge, c.y + y1)])
			var a0 := Color(1, 1, 1, 1.0 - k / 4.0)
			var a1 := Color(1, 1, 1, 1.0 - (k + 1) / 4.0)
			var u4 := PackedVector2Array()
			for q in q4:
				u4.append(uv.call(q))
			draw_polygon(q4, PackedColorArray([a0, a0, a1, a1]), u4, _face)

# --- ganti skill di lapangan: ketuk slot kosong (+) atau tahan tombol skill
var _slot_pick := -1

func open_slot_pick(i: int) -> void:
	_slot_pick = i
	attack_held = false

## Skill yang sudah terbuka saja, urutan sama dengan jendela SKILL.
func _pick_list() -> Array:
	var out := []
	for d in Bridge.session.get("skillPool", []):
		if d is Dictionary and bool(d.get("open", true)):
			out.append(d)
	return out.slice(0, 24)

func _pick_rect(s: Vector2) -> Rect2:
	var rows := int(ceil(maxi(_pick_list().size(), 1) / 3.0))
	var h := 84.0 + minf(rows, 8) * 52.0
	return Rect2(s.x * 0.5 - 250.0, maxf(126.0, (s.y - 100.0 - h) * 0.5), 540.0, h)

func _pick_card(s: Vector2, i: int) -> Rect2:
	var r := _pick_rect(s)
	return Rect2(r.position.x + 12 + (i % 3) * 173.0, r.position.y + 74 + (i / 3) * 52.0, 168, 46)

func _pick_btn(s: Vector2, i: int) -> Rect2:
	var r := _pick_rect(s)
	if i == 0:
		return Rect2(r.end.x - 46.0, r.position.y + 6, 40, 40)
	return Rect2(r.end.x - 52.0 - i * 100.0, r.position.y + 10, 92, 30)

## true = sentuhan dipakai panel; di luar panel permainan tetap jalan (joystick, serang).
func _slot_pick_press(p: Vector2) -> bool:
	if _slot_pick < 0:
		return false
	var s := _sz()
	if not _pick_rect(s).has_point(p):
		return false
	if _pick_btn(s, 0).has_point(p):
		_slot_pick = -1
		return true
	if _pick_btn(s, 1).has_point(p):
		main.call("assign_slot", _slot_pick, "")
		_slot_pick = -1
		return true
	var l := _pick_list()
	for i in l.size():
		if _pick_card(s, i).has_point(p):
			main.call("assign_slot", _slot_pick, str(l[i]["id"]))
			_slot_pick = -1
			return true
	return true

## Nomor slot (1 = kelompok 1 slot 1, 5 = kelompok 2 slot 1, ...) tempat skill terpasang; 0 = belum.
func _slot_of(p: Node3D, id: String) -> int:
	var all: Array = p.get("all_slots")
	for k in all.size():
		if all[k] is Dictionary and str(all[k].get("id", "")) == id:
			return k + 1
	return 0

func _draw_slot_pick(s: Vector2, p: Node3D) -> void:
	if _slot_pick < 0:
		return
	var r := _pick_rect(s)
	var sl: Array = p.get("slots")
	# slot yang sedang diatur berpendar
	var b: Array = _btn("s%d" % (_slot_pick + 1))
	draw_arc(b[0], float(b[1]) + 6.0 + sin(Time.get_ticks_msec() / 160.0) * 2.0, 0, TAU, 40, GOLD, 3.0)
	draw_rect(r, Color(0.03, 0.06, 0.12, 0.88))
	draw_rect(r, UI_LINE, false, 1.8)
	var gi := int(p.get("group"))
	_txt(r.position + Vector2(14, 32), "%s %d · %s %d" % [Bridge.t("KELOMPOK"), gi + 1, Bridge.t("SLOT"), _slot_pick + 1], 18, GOLD)
	_txt(r.position + Vector2(14, 60), Bridge.t("Lain kali: tahan tombol skill untuk menggantinya."), 12, Color(1, 1, 1, 0.65))
	_draw_x(_pick_btn(s, 0))
	if sl[_slot_pick] is Dictionary:
		_pill(_pick_btn(s, 1), Bridge.t("LEPAS"), false)
	var l := _pick_list()
	if l.is_empty():
		_txt(r.position + Vector2(14, 100), Bridge.t("Belum ada skill yang terbuka."), 15, Color(1, 1, 1, 0.8))
	for i in l.size():
		var d: Dictionary = l[i]
		var cr := _pick_card(s, i)
		var used := _slot_of(p, str(d["id"]))
		_glass_box(cr, p.call("_skill_col", d), used == gi * 4 + _slot_pick + 1)
		var t := _icon(_skill_art(d))
		if t:
			draw_texture_rect(t, Rect2(cr.position + Vector2(4, 3), Vector2(40, 40)), false)
		_txt(cr.position + Vector2(48, 19), str(d.get("name", "")), 12, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_LEFT, 116)
		_txt(cr.position + Vector2(48, 36), ("CD %ds · MP %d" % [int(d.get("cd", 0)), int(d.get("mp", 0))]) + ((" · %d-%d" % [(used - 1) / 4 + 1, (used - 1) % 4 + 1]) if used > 0 else ""), 10, GOLD if used > 0 else Color(1, 1, 1, 0.6))

func _draw_player_frame(p: Node3D, s: Vector2) -> void:
	var hp: int = p.get("hp")
	var mhp: int = p.get("max_hp")
	var mp: int = p.get("mp")
	var mmp: int = p.get("max_mp")
	var pc := Vector2(58, 63)
	var col: Color = p.get("cdata")["col"]
	draw_rect(Rect2(14, 14, 346, 88), UI_BG)
	draw_circle(pc, 38, Color(0.04, 0.08, 0.15, 0.9))
	draw_circle(pc, 36, Color(col.r * 0.45, col.g * 0.45, col.b * 0.5, 1.0))
	var ef := clampf(float(main.get("exp_now")) / float(maxi(int(main.get("exp_next")), 1)), 0.0, 1.0)
	draw_arc(pc, 38, -PI * 0.5, PI * 1.5, 48, Color(0, 0, 0, 0.6), 5.0)
	if ef > 0.0:
		draw_arc(pc, 38, -PI * 0.5, -PI * 0.5 + TAU * ef, 48, GOLD, 5.0)
	if _face:
		_draw_face(pc, 36.0)
	else:
		_txt(pc + Vector2(-34, 12), str(CLASS_ICON.get(str(p.get("cls")), "?")), 34, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 68)
	draw_circle(pc + Vector2(28, 30), 13, Color(0.05, 0.08, 0.15, 1.0))
	_txt(pc + Vector2(15, 35), str(p.get("level")), 13, GOLD, HORIZONTAL_ALIGNMENT_CENTER, 26)
	var rn := Bridge.job_name(p)
	_txt(Vector2(108, 34), "%s  ·  %s" % [p.get("display"), rn], 18, Color(1, 1, 1))
	var hp_col := Color(0.35, 0.9, 0.35)
	var fr := float(hp) / float(maxi(mhp, 1))
	if fr < 0.2:
		hp_col = Color(0.95, 0.25, 0.2)
	elif fr < 0.5:
		hp_col = Color(1.0, 0.8, 0.2)
	_bar(Rect2(108, 41, 240, 19), fr, hp_col, "HP %d / %d" % [hp, mhp])
	_bar(Rect2(108, 63, 240, 17), float(mp) / float(maxi(mmp, 1)), Color(0.3, 0.55, 1.0), "MP %d / %d" % [mp, mmp])
	_bar(Rect2(108, 83, 240, 8), ef, GOLD)

## Di labirin: kunci boss yang sudah didapat dan monster yang tersisa, di samping bingkai pemain.
func _draw_dungeon() -> void:
	if str(main.get("area_id")) == "RIFT":
		var rf = main.get("rift")
		var rr := Rect2(14, 105, 346, 30)
		var rc: Color = rf.col(rf.cur)
		draw_rect(rr, UI_BG)
		draw_rect(Rect2(rr.position, Vector2(4, 30)), rc)
		var sl: int = rf.seals()
		var rt: String = Bridge.t("Retakan ditaklukkan") if rf.done(rf.cur) else (Bridge.t("Penjaga Segel") + "  %d / 3" % sl if sl < 3 else Bridge.t("Kalahkan") + " " + rf.boss_name(rf.cur))
		_txt(rr.position + Vector2(14, 20), rt, 14, rc.lightened(0.4), HORIZONTAL_ALIGNMENT_LEFT, 330)
		return
	if not main.call("in_dungeon"):
		return
	var d: Dictionary = main.call("dungeon_state")
	var r := Rect2(14, 105, 346, 30)
	draw_rect(r, UI_BG)
	var opened := bool(d.get("open", false))
	for i in 2:
		var got := opened or int(d.get("keys", 0)) > i
		var t := _icon("eq_key_g")
		if t:
			draw_texture_rect(t, Rect2(r.position + Vector2(8 + i * 28, 2), Vector2(26, 26)), false, Color(1, 1, 1, 1.0 if got else 0.25))
	# kesulitan dan waktu berjalan
	var df: Array = main.call("dungeon_diff")
	var r2 := Rect2(14, 137, 346, 24)
	draw_rect(r2, UI_BG)
	_txt(r2.position + Vector2(10, 17), str(df[0]), 14, Color.html("#" + str(df[1])))
	_txt(r2.position + Vector2(0, 17), "⏱ " + str(main.call("clock", float(d.get("t", 0.0)))), 14, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_RIGHT, r2.size.x - 10)
	_txt(r.position + Vector2(70, 21), Bridge.t("terbuka") if opened else "%d / 2" % int(d.get("keys", 0)), 15, GOLD)
	_txt(r.position + Vector2(0, 20), "%s: %d" % [Bridge.t("Monster tersisa"), int(main.call("dungeon_left"))], 13, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_RIGHT, r.size.x - 10)

# --- baris buff di atas bar ramuan (panah: tampilkan / sembunyikan)
var _buff_rects: Array = []

func _buff_open() -> bool:
	return int(Bridge.state.get("buff_row", 1)) == 1

## Semua efek yang sedang berjalan: [nama, warna, sisa 0..1, detik (-1 = tanpa waktu), gambar, keterangan].
func _buff_list(p: Node3D) -> Array:
	var out: Array = []
	for b in p.get("buffs"):
		var e: Array = []
		if float(b["atk"]) > 0.0: e.append("ATK +%d%%" % roundi(float(b["atk"]) * 100.0))
		if float(b["def"]) > 0.0: e.append("DEF +%d%%" % roundi(float(b["def"]) * 100.0))
		out.append([str(b["name"]), b["col"], float(b["t"]) / maxf(float(b["total"]), 0.1), int(ceil(float(b["t"]))), _buff_art(b), " · ".join(e)])
	var now: float = main.call("_now")
	if float(main.get("rested_until")) > now:
		out.append([Bridge.t("Rested"), Color(0.6, 0.9, 1.0), (float(main.get("rested_until")) - now) / 1800.0, int(float(main.get("rested_until")) - now), "act_sit", "EXP +10%"])
	if bool(main.get("safe")):
		out.append([Bridge.t("Zona aman"), Color(0.6, 1.0, 0.7), 1.0, -1, "act_guard", ""])
	return out

func _buff_art(b: Dictionary) -> String:
	if b.has("item"):
		return _bag_icon(str(b["item"]), str(b.get("kind", "TONIC"))) + "_g"
	if b.has("meal"):
		return ""
	for d in (main.get("player").get("slots") as Array) + Bridge.session.get("skillPool", []):
		if d is Dictionary and str(d.get("name", "")) == str(b["name"]):
			return _skill_art(d)
	return "aegis_g" if float(b["def"]) > 0.0 else "rage_g"

static func _clock(sec: int) -> String:
	return "%ds" % sec if sec < 60 else "%dm" % ceili(sec / 60.0) if sec < 3600 else "%dh" % (sec / 3600)

func _draw_buffs(p: Node3D) -> void:
	_buff_rects.clear()
	var list := _buff_list(p)
	var bt: Array = _btn("buff_t")
	var c: Vector2 = bt[0]
	var open := _buff_open()
	draw_circle(c, 15.0, Color(0.03, 0.06, 0.12, 0.72))
	draw_arc(c, 15.0, 0, TAU, 32, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.6), 1.6, true)
	var dy := 3.5 if open else -3.5
	draw_polyline(PackedVector2Array([c + Vector2(-6, -dy), c + Vector2(0, dy), c + Vector2(6, -dy)]), Color(1, 1, 1, 0.95), 2.6, true)
	if not open:
		if not list.is_empty():
			draw_circle(c + Vector2(12, -11), 9.0, Color(0.95, 0.72, 0.22))
			_txt(c + Vector2(2, -6), str(list.size()), 12, Color(0.1, 0.06, 0.0), HORIZONTAL_ALIGNMENT_CENTER, 20)
		return
	for i in list.size():
		var e: Array = list[i]
		var q := c + Vector2(44.0 + i * 42.0, -6.0)
		var col: Color = e[1]
		draw_circle(q, 17.0, Color(0.03, 0.06, 0.12, 0.82))
		var ic := _icon(str(e[4])) if str(e[4]) != "" else null
		if ic:
			draw_texture_rect(ic, Rect2(q - Vector2(14, 14), Vector2(28, 28)), false)
		else:
			_draw_bowl(q, col)
		draw_arc(q, 17.0, -PI * 0.5, -PI * 0.5 + TAU * clampf(float(e[2]), 0.0, 1.0), 32, col, 3.0, true)
		if int(e[3]) >= 0:
			_txt(q + Vector2(-22, 28), _clock(int(e[3])), 11, Color(1, 1, 1, 0.95), HORIZONTAL_ALIGNMENT_CENTER, 44)
		_buff_rects.append([Rect2(q - Vector2(20, 20), Vector2(40, 46)), e])

## Mangkuk mengepul untuk makanan dan minuman bar.
func _draw_bowl(q: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for k in 13:
		pts.append(q + Vector2(cos(k * PI / 12.0) * 9.0, 1.0 + sin(k * PI / 12.0) * 8.0))
	draw_colored_polygon(pts, col)
	draw_line(q + Vector2(-11, 1), q + Vector2(11, 1), col.lightened(0.5), 2.0)
	for k in [-4.0, 1.0, 6.0]:
		draw_polyline(PackedVector2Array([q + Vector2(k, -2), q + Vector2(k - 2, -5), q + Vector2(k + 1, -8), q + Vector2(k - 1, -11)]), Color(1, 1, 1, 0.7), 1.2, true)

## Ketuk ikon buff: nama, efek, dan sisa waktunya.
func _buff_press(p: Vector2) -> bool:
	if panel != "":
		return false
	for r in _buff_rects:
		if (r[0] as Rect2).has_point(p):
			var e: Array = r[1]
			toast(" · ".join([e[0], e[5], _clock(int(e[3])) if int(e[3]) >= 0 else ""].filter(func(t: String) -> bool: return t != "")))
			return true
	return false

func _left_y0() -> float:
	return 202.0 if main.call("in_dungeon") else 176.0

const CAT_ORDER := {"MAIN": 0, "SIDE": 1, "SPECIAL": 2}
const CAT_NAME := {"MAIN": "UTAMA", "SIDE": "SAMPINGAN", "SPECIAL": "TERSEMBUNYI"}

## Kolom kiri transparan: Party (atas) → Quest (Utama, Sampingan, Tersembunyi) → obrolan/sistem.
# --- kolom kiri: kotak bertab PARTY / GUILD / OBROLAN (bisa diperkecil) lalu quest
var left_tab := "party"
var left_min := false
const LEFT_TABS := [["party", "PARTY"], ["guild", "GUILD"], ["chat", "OBROLAN"]]

func _left_tab_rect(i: int) -> Rect2:
	return Rect2(40 + i * 104, _left_y0(), 100, 32)

func _left_min_rect() -> Rect2:
	return Rect2(40 + 3 * 104, _left_y0(), 40, 32)

func _left_press(p: Vector2) -> bool:
	if not quest_open:
		return false
	for i in LEFT_TABS.size():
		if _left_tab_rect(i).has_point(p):
			if left_tab == str(LEFT_TABS[i][0]) and not left_min:
				left_min = true
			else:
				left_tab = str(LEFT_TABS[i][0])
				left_min = false
			return true
	for q in _q_left_rects:
		if (q[0] as Rect2).has_point(p):
			quest_sel = q[1]
			toggle_panel("quest")
			return true
	if _left_min_rect().has_point(p):
		left_min = not left_min
		return true
	return false

func _draw_left(s: Vector2) -> void:
	var xc: Vector2 = _btn("left_x")[0]
	draw_circle(xc, 13, Color(0.03, 0.05, 0.1, 0.45))
	_txt(Vector2(xc.x - 12, xc.y + 7), "‹" if quest_open else "›", 20, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, 24)
	if not quest_open:
		return
	var x := 40.0
	var w := 306.0
	var y := _left_y0()
	var limit := s.y - 240.0
	var pt: Array = main.get("party")
	# --- tab
	for i in LEFT_TABS.size():
		var r := _left_tab_rect(i)
		var on := left_tab == str(LEFT_TABS[i][0])
		draw_rect(r, Color(0.85, 0.62, 0.18, 0.85) if on else Color(0.02, 0.04, 0.08, 0.45))
		var lbl := Bridge.t(str(LEFT_TABS[i][1]))
		if LEFT_TABS[i][0] == "party":
			lbl += " %d" % pt.size()
		_txt(Vector2(r.position.x, r.position.y + 22), lbl, 12, Color(0.1, 0.06, 0.0) if on else Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)
	var mr := _left_min_rect()
	draw_rect(mr, Color(0.02, 0.04, 0.08, 0.45))
	_txt(Vector2(mr.position.x, mr.position.y + 23), "+" if left_min else "–", 18, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, mr.size.x)
	y += 36
	if not left_min:
		var box := Rect2(x, y, w + 46, 118)
		draw_rect(box, Color(0.02, 0.04, 0.08, 0.28))
		match left_tab:
			"party":
				if pt.is_empty():
					_txt(Vector2(x + 10, y + 30), Bridge.t("Party kosong"), 15, Color(1, 1, 1, 0.75))
					_txt(Vector2(x + 10, y + 52), Bridge.t("Sewa teman di kedai kota"), 12, Color(1, 1, 1, 0.5))
				for i in mini(pt.size(), 3):
					var m: Dictionary = pt[i]
					var ry := y + 4 + i * 38
					_txt(Vector2(x + 8, ry + 15), "Lv%d  %s" % [int(m.get("lv", 1)), str(m.get("name", ""))], 15, Color(1, 1, 1))
					_txt(Vector2(x + w - 70, ry + 15), Bridge.t(str(m.get("role", ""))), 12, Color(0.75, 0.9, 1.0), HORIZONTAL_ALIGNMENT_RIGHT, 108)
					var al: Node3D = main.call("ally_of", i)
					var hr := 1.0
					var down := false
					if al:
						hr = float(al.call("ratio"))
						down = not bool(al.get("alive"))
					_bar(Rect2(x + 8, ry + 23, w + 30, 7), hr, Color(0.95, 0.35, 0.3) if hr < 0.3 else Color(0.35, 0.85, 0.45))
					if down:
						_txt(Vector2(x + w * 0.5, ry + 15), "%s %ds" % [Bridge.t("TUMBANG"), int(ceil(float(al.get("revive_t"))))], 12, Color(1, 0.5, 0.45), HORIZONTAL_ALIGNMENT_CENTER, 120)
			"guild":
				_txt(Vector2(x + 10, y + 30), Bridge.t("Belum bergabung dengan guild"), 15, Color(1, 1, 1, 0.75))
				_txt(Vector2(x + 10, y + 52), Bridge.t("Guild hadir bersama mode online"), 12, Color(1, 1, 1, 0.5))
			"chat":
				if _chat.is_empty():
					_txt(Vector2(x + 10, y + 30), Bridge.t("Belum ada pesan"), 15, Color(1, 1, 1, 0.6))
				var lines := mini(_chat.size(), 5)
				var cy := y + 4
				for i in range(_chat.size() - lines, _chat.size()):
					var it: Array = _chat[i]
					var c: Color = it[1]
					_txt(Vector2(x + 6, cy + 17), str(it[0]), 12, c, HORIZONTAL_ALIGNMENT_LEFT, w + 34)
					cy += 22
		y += 124
	# --- quest diurutkan: utama, sampingan, tersembunyi
	var qs := _quests_sorted()
	_q_left_rects.clear()
	if not qs.is_empty():
		_section(Vector2(x, y), w, "QUEST  (%d / %d)" % [qs.size(), int(Bridge.session.get("questMax", 20))], GOLD)
		y += 27
		var last_cat := ""
		for q in qs:
			if y > limit - 30:
				break
			var cat := str(q.get("cat", "SIDE"))
			var cc := GOLD if cat == "MAIN" else (Color(0.85, 0.6, 1.0) if cat == "SPECIAL" else Color(0.55, 0.85, 1.0))
			if cat != last_cat:
				_txt(Vector2(x + 6, y + 15), Bridge.t(str(CAT_NAME.get(cat, cat))), 11, Color(cc.r, cc.g, cc.b, 0.85))
				y += 20
				last_cat = cat
			var done := int(q.get("prog", 0)) >= int(q.get("count", 1))
			draw_rect(Rect2(x, y, 4, 40), cc)
			_q_left_rects.append([Rect2(x, y, w, 42), str(q.get("id", ""))])
			_txt(Vector2(x + 12, y + 17), str(q.get("title", "")), 14, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_LEFT, w + 20)
			_txt(Vector2(x + 12, y + 37), ("✔ " + report_to(q)) if done else "%d / %d" % [int(q.get("prog", 0)), int(q.get("count", 1))], 12, Color(0.7, 1.0, 0.7) if done else Color(1, 1, 1, 0.75), HORIZONTAL_ALIGNMENT_LEFT, 345.0 if done else -1.0)
			y += 45

# --- panel QUEST: daftar di kiri (geser), rincian + tombol di kanan
var quest_sel := ""
var _q_scroll := 0.0
var _q_max := 0.0
var _q_left_rects: Array = []     # [Rect2, id] quest di kolom kiri HUD
var _q_ctrl: Control = null

func _quests_sorted() -> Array:
	var qs: Array = (main.get("quests") as Array).duplicate()
	qs.sort_custom(func(a, b): return int(CAT_ORDER.get(str(a.get("cat", "SIDE")), 1)) < int(CAT_ORDER.get(str(b.get("cat", "SIDE")), 1)))
	return qs

func _q_list_rect(s: Vector2) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + 18, r.position.y + 60, r.size.x * 0.42, r.size.y - 78)

func _q_btn(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	var x0 := r.position.x + r.size.x * 0.42 + 40.0
	var w := (r.end.x - x0 - 30.0) * 0.5
	return Rect2(x0 + i * (w + 10.0), r.end.y - 66, w, 46)

func _cat_col(cat: String) -> Color:
	return GOLD if cat == "MAIN" else (Color(0.85, 0.6, 1.0) if cat == "SPECIAL" else Color(0.55, 0.85, 1.0))

func _panel_drag_press(idx: int, p: Vector2) -> bool:
	if panel == "quest" and _q_list_rect(_sz()).has_point(p):
		_touch[idx] = {"role": "plist", "pos": p, "start": p}
		return true
	return false

func _quest_tap(p: Vector2) -> void:
	var qs := _quests_sorted()
	var i := int((p.y - _q_list_rect(_sz()).position.y + _q_scroll) / 62.0)
	if i >= 0 and i < qs.size():
		quest_sel = str(qs[i].get("id", ""))

func _quest_current() -> Dictionary:
	var qs := _quests_sorted()
	for q in qs:
		if str(q.get("id", "")) == quest_sel:
			return q
	return qs[0] if not qs.is_empty() else {}

func _quest_press(s: Vector2, p: Vector2) -> void:
	var q := _quest_current()
	if q.is_empty():
		return
	if _q_btn(s, 0).has_point(p):
		panel = ""
		main.call("go_quest", q)
	elif _q_btn(s, 1).has_point(p) and not bool(q.get("main", false)):
		main.call("quest_action", q, "drop")

func _draw_quests(s: Vector2, r: Rect2) -> void:
	var qs := _quests_sorted()
	_txt(r.position + Vector2(20, 38), "QUEST  (%d / %d)" % [qs.size(), int(Bridge.session.get("questMax", 20))], 22, GOLD)
	if _q_ctrl == null:
		_q_ctrl = _clip(_draw_q_list)
	var lr := _q_list_rect(s)
	_q_ctrl.position = lr.position
	_q_ctrl.size = lr.size
	_q_max = maxf(0.0, qs.size() * 62.0 - lr.size.y)
	_q_ctrl.queue_redraw()
	var q := _quest_current()
	var x := lr.end.x + 22.0
	var w := r.end.x - x - 24.0
	if q.is_empty():
		_txt(Vector2(x, r.position.y + 100), Bridge.t("Belum ada quest. Cari NPC bertanda ! di kota."), 16, Color(1, 1, 1, 0.7))
		return
	var cc := _cat_col(str(q.get("cat", "SIDE")))
	var prog := int(q.get("prog", 0))
	var cnt := maxi(1, int(q.get("count", 1)))
	_txt(Vector2(x, r.position.y + 84), Bridge.t(str(CAT_NAME.get(str(q.get("cat")), ""))), 13, cc)
	_txt(Vector2(x, r.position.y + 112), str(q.get("title", "")), 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_LEFT, w)
	draw_multiline_string(_font, Vector2(x, r.position.y + 144), str(q.get("desc", "")), HORIZONTAL_ALIGNMENT_LEFT, w, _fs(16), 5, Color(1, 1, 1, 0.85))
	var y := r.position.y + 262.0
	_bar(Rect2(x, y, w, 16), float(prog) / float(cnt), Color(0.45, 0.9, 0.5) if prog >= cnt else cc, "%d / %d" % [prog, cnt])
	var ready := prog >= cnt
	var step := 38.0
	for row in [["Pemberi", giver_place(q)], ["Lapor ke" if ready else "Tujuan", giver_place(q) if ready else str(q.get("areaName", "")) + " (F%d)" % int(q.get("floor", 1))], ["Hadiah", str(q.get("reward", ""))]]:
		y += step
		step = 38.0 if _font.get_multiline_string_size(str(row[1]), HORIZONTAL_ALIGNMENT_LEFT, w - 100, _fs(15)).y < _fs(15) * 2.0 else 62.0
		_txt(Vector2(x, y), Bridge.t(row[0]), 14, Color(0.7, 0.85, 1.0, 0.85))
		draw_multiline_string(_font, Vector2(x + 100, y), row[1], HORIZONTAL_ALIGNMENT_LEFT, w - 100, _fs(15), 2, Color(0.6, 1.0, 0.65) if row[0] == "Lapor ke" else Color(1, 1, 1))
	_pill(_q_btn(s, 0), Bridge.t("LAPOR KE NPC") if prog >= cnt else Bridge.t("JALAN KE TUJUAN"), true)
	if not bool(q.get("main", false)):
		_pill(_q_btn(s, 1), Bridge.t("BATALKAN QUEST"), false)

## "Petani Rowan · Kota Sunda Land (F1)". Tetua ada di setiap kota, jadi kota yang sedang dikunjungi pun bisa.
func giver_place(q: Dictionary) -> String:
	var city := str(q.get("giverCity", ""))
	var fl := int(q.get("giverFloor", 1))
	if str(q.get("giver", "")) == "elder":
		var here := str(main.get("area_id"))
		if main.call("in_city") and Bridge.session.get("npcs", {}).has(here):
			return "%s · %s" % [str(q.get("giverName", "")), Areas.display_name(here)]
		return "%s · %s %s" % [str(q.get("giverName", "")), city, Bridge.t("(atau kota mana pun)")]
	return str(q.get("giverName", "")) + (" · %s (F%d)" % [city, fl] if city != "" else "")

func report_to(q: Dictionary) -> String:
	return Bridge.t("Lapor ke %s") % giver_place(q).split(" (")[0]

func _draw_q_list() -> void:
	if panel != "quest":
		return
	var cur := str(_quest_current().get("id", ""))
	var qs := _quests_sorted()
	for i in qs.size():
		var q: Dictionary = qs[i]
		var y := i * 62.0 - _q_scroll
		var cc := _cat_col(str(q.get("cat", "SIDE")))
		var done := int(q.get("prog", 0)) >= int(q.get("count", 1))
		var on := str(q.get("id", "")) == cur
		_round(_q_ctrl, Rect2(0, y, _q_ctrl.size.x - 4, 54), Color(cc.r * 0.3, cc.g * 0.3, cc.b * 0.35, 0.95) if on else Color(0.08, 0.13, 0.21, 0.9), Color(cc.r, cc.g, cc.b, 0.7 if on else 0.25), 9)
		_round(_q_ctrl, Rect2(5, y + 11, 4, 32), cc, Color(0, 0, 0, 0), 2)
		_q_ctrl.draw_string(_font, Vector2(20, y + 24), str(q.get("title", "")), HORIZONTAL_ALIGNMENT_LEFT, _q_ctrl.size.x - 34, _fs(17), Color(1, 1, 1))
		_q_ctrl.draw_string(_font, Vector2(20, y + 44), ("✔ " + report_to(q)) if done else "%d / %d · %s" % [int(q.get("prog", 0)), int(q.get("count", 1)), str(q.get("areaName", ""))], HORIZONTAL_ALIGNMENT_LEFT, _q_ctrl.size.x - 34, _fs(11), Color(0.6, 1.0, 0.65) if done else Color(1, 1, 1, 0.7))

func _section(p: Vector2, w: float, title: String, col: Color) -> void:
	draw_rect(Rect2(p, Vector2(w, 25)), Color(0.02, 0.04, 0.08, 0.35))
	draw_rect(Rect2(p, Vector2(4, 25)), col)
	_txt(p + Vector2(10, 19), title, 13, col)

const BAG_DOLL := 420.0      # lebar sisi kiri TAS (karakter dan perlengkapan)

## Daerah isi tas, di kanan boneka perlengkapan.
func _bag_area(s: Vector2) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + BAG_DOLL, r.position.y, r.size.x - BAG_DOLL, r.size.y)

func _panel_rect(s: Vector2) -> Rect2:
	if panel == "bag":
		return Rect2(24, 16, s.x - 48, s.y - 32)
	var big := panel in ["ride", "frag", "hall", "settings", "event", "duel"]
	var w := minf(1230.0 if big else 900.0, s.x - (60.0 if big else 120.0))
	var h := minf(672.0 if big else 560.0, s.y - (36.0 if big else 80.0))
	return Rect2((s.x - w) * 0.5, (s.y - h) * 0.5, w, h)

func _panel_close(s: Vector2) -> Rect2:
	if panel in MAP_PANELS:
		var f := _bigmap_frame(s)
		return Rect2(f.end.x - 50, f.position.y + 6, 42, 42)
	var r := _panel_rect(s)
	return Rect2(r.end.x - 52, r.position.y + 8, 42, 42)

# --- TAS (gaya MMO): tab kategori, grid kartu kaca, panel detail dengan aksi
const BAG_TABS := [["all", "Semua"], ["use", "Konsumsi"], ["mat", "Bahan"], ["gear", "Perlengkapan"]]
const MAT_ICONS := [["herb", "item_herb"], ["ore", "item_ore"], ["hide", "item_pelt"], ["pelt", "item_pelt"], ["fur", "item_pelt"],
	["fang", "item_fang"], ["stinger", "item_fang"], ["horn", "item_fang"], ["claw", "item_fang"], ["bone", "item_fang"],
	["jelly", "item_jelly"], ["slime", "item_jelly"], ["badge", "item_badge"], ["crown", "item_crown"], ["branch", "item_twig"],
	["wood", "item_twig"], ["crystal", "item_gem"], ["gem", "item_gem"], ["shard", "item_gem"], ["core", "item_gem"]]
var bag_tab := "all"
var bag_sel := ""
var bag_page := 0
var bag_pick := false            # mode pilih banyak
var bag_marks := {}              # id terpilih
## Kartu "tas penuh": barang tertunda satu per satu, AMBIL / ABAIKAN / ABAIKAN SEMUA.
var loot_i := 0
var bag_swap := ""               # barang tertunda yang sedang dicarikan tempat di panel TAS
var _loot_sure := ""             # tombol yang menunggu ketukan kedua
var _loot_sure_at := 0

func _loot_rect(s: Vector2) -> Rect2:
	return Rect2(s.x * 0.5 - 350.0, 108, 380, 122)

func _loot_btn(s: Vector2, k: int) -> Rect2:
	var r := _loot_rect(s)
	if k == 3:
		return Rect2(r.end.x - 92, r.position.y + 8, 84, 32)
	var n := 3 if Bridge.loot().size() > 1 else 2
	var w := (r.size.x - 16 - (n - 1) * 8.0) / n
	return Rect2(r.position.x + 8 + k * (w + 8), r.end.y - 48, w, 40)

func _loot_id() -> String:
	var ks: Array = Bridge.loot().keys()
	if ks.is_empty():
		return ""
	loot_i = posmod(loot_i, ks.size())
	return str(ks[loot_i])

func _loot_asked(k: String) -> bool:
	return _loot_sure == k and Time.get_ticks_msec() - _loot_sure_at < 3000

func _draw_loot(s: Vector2) -> void:
	if Bridge.loot_new != "":
		loot_i = Bridge.loot().keys().find(Bridge.loot_new)
		Bridge.loot_new = ""
		toast(Bridge.t("Tas penuh! Ambil atau abaikan?"))
		Bridge.vibrate(30)
	var id := _loot_id()
	if id == "" or panel != "":
		return
	var info: Dictionary = main.call("loot_info", id)
	var c: Color = RARITY_COL.get(str(info["rarity"]), Color(0.85, 0.92, 1.0))
	var r := _loot_rect(s)
	_round(self, r, Color(0.04, 0.07, 0.13, 0.92), Color(c.r, c.g, c.b, 0.9), 12)
	var ic := gear_tex({"id": id, "icon": Bridge.gear_icon(id), "slot": str(info["slot"]), "rarity": str(info.get("rarity", "COMMON"))}) if str(info["kind"]) == "GEAR" else _icon(_bag_icon(id, str(info["kind"]), str(info["slot"])))
	if ic:
		draw_texture_rect(ic, Rect2(r.position + Vector2(10, 10), Vector2(54, 54)), false)
	var many := Bridge.loot().size()
	var nm := str(info["name"]) + (" ×%d" % int(info["n"]) if int(info["n"]) > 1 else "")
	_txt(r.position + Vector2(74, 32), nm, 16, c.lightened(0.25), HORIZONTAL_ALIGNMENT_LEFT, r.size.x - (176.0 if many > 1 else 84.0))
	_txt(r.position + Vector2(74, 58), "%s · %d/%d" % [Bridge.t("Tas penuh"), Bridge.bag_used(), Bridge.bag_cap()], 14, Color(1.0, 0.62, 0.5), HORIZONTAL_ALIGNMENT_LEFT, r.size.x - 84)
	_pill(_loot_btn(s, 0), Bridge.t("AMBIL ITEM"), true)
	_pill(_loot_btn(s, 1), Bridge.t("YAKIN?") if _loot_asked(id) else Bridge.t("ABAIKAN"), _loot_asked(id))
	if many > 1:
		_pill(_loot_btn(s, 2), Bridge.t("YAKIN?") if _loot_asked("*") else Bridge.t("ABAIKAN SEMUA"), _loot_asked("*"))
		_pill(_loot_btn(s, 3), "%d/%d ›" % [loot_i + 1, many], false)

func _loot_press(p: Vector2) -> bool:
	var s := _sz()
	var id := _loot_id()
	if id == "" or not _loot_rect(s).has_point(p):
		return false
	var many := Bridge.loot().size()
	if _loot_btn(s, 0).has_point(p):
		if not bool(main.call("loot_take", id)):
			_open_bag_swap(id)
	elif _loot_btn(s, 1).has_point(p):
		# Legendary ke atas butuh ketukan kedua
		if str((main.call("loot_info", id) as Dictionary)["rarity"]) in ["LEGENDARY", "MYTH", "GOD"] and not _loot_asked(id):
			_loot_sure = id
			_loot_sure_at = Time.get_ticks_msec()
		else:
			toast("%s: %s" % [Bridge.t("Diabaikan"), str((main.call("loot_info", id) as Dictionary)["name"])])
			Bridge.loot_drop(id)
	elif many > 1 and _loot_btn(s, 2).has_point(p):
		if _loot_asked("*"):
			Bridge.loot().clear()
			Bridge.save_state()
			toast("%s: %d" % [Bridge.t("Diabaikan"), many])
			_loot_sure = ""
		else:
			_loot_sure = "*"
			_loot_sure_at = Time.get_ticks_msec()
	elif many > 1 and _loot_btn(s, 3).has_point(p):
		loot_i += 1
	return true

## Tas masih penuh: buka TAS dalam mode pilih, barang yang ditandai dibuang lalu barang baru masuk.
func _open_bag_swap(id: String) -> void:
	open_bag_sell()
	bag_tab = "all"
	bag_swap = id

func _bag_need() -> int:
	return maxi(1, Bridge.bag_used() - Bridge.bag_cap() + 1)

func _bag_swap_done() -> void:
	if bag_swap != "" and bool(main.call("loot_take", bag_swap)):
		bag_swap = ""
		bag_pick = false
		panel = ""

var bag_ask := {}                # konfirmasi: {text, act}
const BAG_FILTERS := [["COMMON", "Common"], ["RARE", "Rare"], ["EPIC", "Epic"], ["LEGENDARY", "Legendary"], ["MYTH", "Myth"], ["GOD", "God"], ["", "Bahan"]]

## Dibuka dari pandai besi / saudagar: langsung mode pilih di tab perlengkapan.
func open_bag_sell() -> void:
	panel = "bag"
	bag_tab = "gear"
	bag_page = 0
	bag_marks.clear()
	bag_ask = {}
	bag_pick = true
	bag_swap = ""

func _bag_cap_rect(s: Vector2) -> Rect2:
	var r := _bag_area(s)
	return Rect2(r.position.x + 404, r.position.y + 12, 132, 34)

func _bag_pick_rect(s: Vector2) -> Rect2:
	var r := _bag_area(s)
	return Rect2(r.position.x + 546, r.position.y + 12, minf(210, r.size.x - 616), 34)

func _bag_opt_rect(s: Vector2) -> Rect2:
	var g := _bag_grid(s)
	var x := _bag_tab_rect(s, BAG_TABS.size() - 1).end.x + 10
	return Rect2(x, _bag_tab_rect(s, 0).position.y, maxf(118.0, g.end.x - x), 34)

func _bag_filter_rect(s: Vector2, i: int) -> Rect2:
	var d := _bag_detail(s)
	var w := (d.size.x - 38) * 0.5
	return Rect2(d.position.x + 14 + (i % 2) * (w + 10), d.position.y + 44 + (i / 2) * 44, w, 38)

func _bag_picked(list: Array) -> Array:
	return list.filter(func(e): return bag_marks.has(str(e["id"])) and not bool(e.get("worn", false)))

## Kelompok kualitas dipilih semua (atau dilepas bila semuanya sudah terpilih).
func _bag_toggle_filter(rar: String) -> void:
	var keep_tab := bag_tab
	if rar != "" and bag_tab in ["use", "mat"]:
		bag_tab = "gear"
	var hit := _bag_entries().filter(func(e): return not bool(e.get("worn", false)) and (str(e["rarity"]) == rar and int(e.get("plus", 0)) == 0 if rar != "" else str(e["kind"]) == "MATERIAL"))
	if hit.is_empty() and rar == "" and keep_tab == "gear":
		bag_tab = "mat"
		hit = _bag_entries().filter(func(e): return str(e["kind"]) == "MATERIAL")
	var all: bool = not hit.is_empty() and hit.all(func(e): return bag_marks.has(str(e["id"])))
	for e in hit:
		if all:
			bag_marks.erase(str(e["id"]))
		else:
			bag_marks[str(e["id"])] = true

func _bag_confirm_rect(s: Vector2, k: int) -> Rect2:
	var c := _bag_area(s).get_center()
	return Rect2(c.x + (-190.0 if k == 0 else 10.0), c.y + 34, 180, 46)

const CONSUM := ["POTION", "ETHER", "ELIXIR", "TONIC", "SCROLL", "FOOD"]

func _bag_icon(id: String, kind: String, slot := "") -> String:
	if kind == "GEAR":
		var ik := Bridge.gear_icon(id)
		if ik != "":
			return ik
		return Bridge.slot_icon(slot)
	if kind == "SPACE":
		return "eq_spacering"
	if kind == "SCROLL":
		return "item_revive"
	if kind == "POTION":
		return "potion_hp"
	if kind == "ETHER":
		return "potion_mp"
	if kind == "ELIXIR":
		return "potion_elixir"
	if kind == "TONIC":
		return "potion_tonic"
	if _icon("item_" + id):
		return "item_" + id
	for m in MAT_ICONS:
		if id.find(str(m[0])) >= 0:
			return str(m[1])
	return "item_misc"

## Semua isi tas + perlengkapan milik pemain, sesuai tab aktif.
func _bag_entries() -> Array:
	var out := []
	if bag_where == "ring" and Bridge.ring_tier() > 0 and bag_tab == "all" and not bag_pick:
		out.append({"id": "_ring", "name": str(Bridge.ring().get("name", "Space Ring")), "n": 1, "kind": "SPACE", "icon": "eq_spacering", "rarity": "", "worn": true, "sell": 0,
			"desc": Bridge.t("Cincin yang sedang dipakai. Kapasitas") + " %d slot (%dx %s)." % [Bridge.ring_cap(), int(Bridge.ring().get("mult", 2)), Bridge.t("tas biasa")]})
	var ks: Array = Bridge.bag.keys()
	ks.sort()
	for id in ks:
		var n := int(Bridge.bag[id].get("n", 0))
		if n <= 0:
			continue
		var g: Dictionary = main.call("_good", str(id))
		var kind := str(g.get("kind", "MATERIAL"))
		var e := {"id": str(id), "name": Bridge.item_name(str(id)), "n": n, "kind": kind, "icon": _bag_icon(str(id), kind),
			"rarity": "", "desc": str(g.get("desc", "")), "sell": int(main.call("sell_price", str(id)))}
		if Bridge.in_ring(str(id)) != (bag_where == "ring"):
			continue
		if bag_tab == "all" or (bag_tab == "use" and kind != "MATERIAL") or (bag_tab == "mat" and kind == "MATERIAL"):
			out.append(e)
	if bag_tab == "all" or bag_tab == "gear":
		var eq = Bridge.session.get("equipped", {})
		var worn: Array = (eq as Dictionary).values() if eq is Dictionary else []
		for it in Bridge.session.get("gear", []):
			if not (it is Dictionary):
				continue
			var gid := str(it.get("id", ""))
			if (Bridge.in_ring(gid) and not worn.has(gid)) != (bag_where == "ring"):
				continue
			out.append({"id": gid, "name": str(it.get("name", gid)), "n": 1, "kind": "GEAR", "slot": str(it.get("slot", "")),
				"icon": _bag_icon(gid, "GEAR", str(it.get("slot", ""))), "rarity": str(it.get("rarity", "COMMON")),
				"worn": worn.has(gid), "usable": bool(it.get("usable", true)), "lv": int(it.get("lv", 1)),
				"atk": int(it.get("atk", 0)), "def": int(it.get("def", 0)), "sell": int(it.get("sell", 0)), "plus": int(it.get("plus", 0)), "desc": "", "g": it})
	return out

func _bag_grid(s: Vector2) -> Rect2:
	var r := _bag_area(s)
	return Rect2(r.position.x + 18, r.position.y + 100, r.size.x * 0.6 - 18, r.size.y - 150)

func _bag_cols(s: Vector2) -> int:
	return maxi(3, int(_bag_grid(s).size.x / 84.0))

func _bag_rows(s: Vector2) -> int:
	return maxi(2, int(_bag_grid(s).size.y / 84.0))

func _bag_cell(s: Vector2, i: int) -> Rect2:
	var g := _bag_grid(s)
	var c := _bag_cols(s)
	var cw := g.size.x / c
	return Rect2(g.position.x + (i % c) * cw + 3, g.position.y + (i / c) * 84.0 + 3, cw - 6, 78)

func _bag_tab_rect(s: Vector2, i: int) -> Rect2:
	var r := _bag_area(s)
	return Rect2(r.position.x + 18 + i * 132, r.position.y + 56, 124, 34)

func _bag_nav(s: Vector2, dir: int) -> Rect2:
	var g := _bag_grid(s)
	return Rect2(g.position.x + (0.0 if dir < 0 else g.size.x - 70), g.end.y + 8, 70, 32)

func _bag_detail(s: Vector2) -> Rect2:
	var r := _bag_area(s)
	var g := _bag_grid(s)
	return Rect2(g.end.x + 14, r.position.y + 56, r.end.x - g.end.x - 32, r.size.y - 74)

## Tombol aksi di panel detail: k = 0 (PAKAI/LEPAS), 1 (JUAL 1), 2 (JUAL SEMUA).
func _bag_btn(s: Vector2, k: int) -> Rect2:
	var d := _bag_detail(s)
	if k == 0:
		return Rect2(d.position.x + 14, d.end.y - 100, d.size.x - 28, 40)
	var w := (d.size.x - 38) * 0.5
	return Rect2(d.position.x + 14 + (k - 1) * (w + 10), d.end.y - 52, w, 40)

func _bag_selected(list: Array) -> Dictionary:
	for e in list:
		if str(e["id"]) == bag_sel:
			return e
	return list[0] if not list.is_empty() else {}

var bag_where := "bag"      # "bag" = tas biasa, "ring" = Space Ring

func _bag_where_rect(s: Vector2, i: int) -> Rect2:
	var r := _bag_area(s)
	return Rect2(r.position.x + 18 + i * 74, r.position.y + 12, 68 if i == 0 else 142, 34)

## Dua pilihan di bawah daftar Space Ring: tempat simpan utama dan senjata ikut disembunyikan.
func _ring_opt_rect(s: Vector2, i: int) -> Rect2:
	var g := _bag_grid(s)
	var w := (g.size.x - 160.0 - 90.0) * 0.5
	return Rect2(g.position.x + 78 + i * (w + 90.0), g.end.y + 8, w, 32)

func _bag_move_rect(s: Vector2) -> Rect2:
	var d := _bag_detail(s)
	return Rect2(d.position.x + 14, d.end.y - 172, d.size.x - 28, 36)

func _draw_bag(s: Vector2, r: Rect2) -> void:
	draw_line(Vector2(r.position.x + BAG_DOLL - 4, r.position.y + 14), Vector2(r.position.x + BAG_DOLL - 4, r.end.y - 14), Color(UI_LINE, 0.3), 1.2)
	_draw_doll(s, _bag_slot_of(bag_sel))
	r = _bag_area(s)
	var list := _bag_entries()
	var per := _bag_cols(s) * _bag_rows(s)
	var pages := maxi(1, int(ceil(float(list.size()) / float(per))))
	bag_page = clampi(bag_page, 0, pages - 1)
	_pill(_bag_where_rect(s, 0), Bridge.t("TAS"), bag_where == "bag")
	_pill(_bag_where_rect(s, 1), "SPACE RING", bag_where == "ring")
	var coin := _icon("menu_mall")
	if coin:
		draw_texture_rect(coin, Rect2(r.position.x + 242, r.position.y + 14, 28, 28), false)
	_txt(r.position + Vector2(274, 36), _fmt_num(int(main.get("gold"))) + " G", 18, Color(1, 0.9, 0.55))
	var used := int(main.call("bag_used"))
	var cap := int(main.call("bag_cap"))
	var in_r := bag_where == "ring"
	if in_r:
		used = Bridge.ring_used()
		cap = Bridge.ring_cap()
	var cr := _bag_cap_rect(s)
	draw_rect(cr, Color(0.08, 0.13, 0.22, 0.95))
	draw_rect(Rect2(cr.position, Vector2(cr.size.x * clampf(float(used) / float(maxi(cap, 1)), 0.0, 1.0), cr.size.y)), Color(0.75, 0.22, 0.2, 0.55) if used >= cap else Color(0.55, 0.40, 0.95, 0.5) if in_r else Color(0.25, 0.55, 0.85, 0.45))
	draw_rect(cr, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.6), false, 1.2)
	_txt(cr.position + Vector2(0, 24), "%d/%d  +" % [used, cap] if int(main.call("bag_up_cost")) > 0 and not in_r else "%d/%d" % [used, cap], 16, Color.WHITE, HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
	_pill(_bag_pick_rect(s), Bridge.t("PILIH BANYAK"), bag_pick)
	for i in BAG_TABS.size():
		_pill(_bag_tab_rect(s, i), Bridge.t(str(BAG_TABS[i][1])), bag_tab == str(BAG_TABS[i][0]))
	var up := charwin.upgrades()
	_pill(_bag_opt_rect(s), "OPTIMIZE ▲%d" % up if up > 0 else "OPTIMIZE", up > 0)
	var sel := _bag_selected(list)
	if not sel.is_empty():
		bag_sel = str(sel["id"])
	var g := _bag_grid(s)
	draw_rect(g, Color(0.02, 0.04, 0.08, 0.45))
	for k in per:
		var idx := bag_page * per + k
		var cell := _bag_cell(s, k)
		if idx >= list.size():
			draw_rect(cell, Color(1, 1, 1, 0.03))
			draw_rect(cell, Color(1, 1, 1, 0.07), false, 1.0)
			continue
		var e: Dictionary = list[idx]
		var rc: Color = RARITY_COL.get(str(e["rarity"]), Color(0.55, 0.65, 0.8))
		draw_rect(cell, Color(0.07, 0.11, 0.19, 0.85))
		draw_rect(Rect2(cell.position, Vector2(cell.size.x, cell.size.y * 0.42)), Color(1, 1, 1, 0.05))
		if str(e["rarity"]) != "":
			draw_rect(Rect2(cell.position.x, cell.end.y - 4, cell.size.x, 4), Color(rc.r, rc.g, rc.b, 0.85))
		var ic := gear_tex(e["g"]) if e.has("g") else _icon(str(e["icon"]))
		var tnt := gear_tint(e["g"]) if e.has("g") else Color.WHITE
		var isz := minf(60.0 if e.has("g") else 56.0, cell.size.x - 12)
		if ic:
			draw_texture_rect(ic, Rect2(cell.get_center() - Vector2(isz, isz) * 0.5 - Vector2(0, 4), Vector2(isz, isz)), false,
				tnt if bool(e.get("usable", true)) else Color(0.5, 0.5, 0.5, 0.8))
			if charwin.bag_up(e):
				_txt(Vector2(cell.end.x - 22, cell.position.y + 18), "▲", 14, Color(0.5, 1.0, 0.6))
		if int(e["n"]) > 1:
			_txt(Vector2(cell.position.x, cell.end.y - 8), "×%d" % int(e["n"]), 14, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_RIGHT, cell.size.x - 6)
		if int(e.get("plus", 0)) > 0:
			_txt(Vector2(cell.position.x + 5, cell.end.y - 9), "+%d" % int(e["plus"]), 13, plus_col(int(e["plus"])))
		if bool(e.get("worn", false)):
			draw_rect(Rect2(cell.position + Vector2(4, 4), Vector2(20, 18)), Color(0.85, 0.62, 0.18, 0.95))
			_txt(cell.position + Vector2(4, 18), "E", 13, Color(0.1, 0.06, 0.0), HORIZONTAL_ALIGNMENT_CENTER, 20)
		if bag_pick and bag_marks.has(str(e["id"])) and not bool(e.get("worn", false)):
			draw_rect(cell, Color(0.2, 0.75, 0.4, 0.28))
			draw_circle(cell.position + Vector2(cell.size.x - 14, 14), 10, Color(0.2, 0.8, 0.4))
			draw_polyline(PackedVector2Array([cell.position + Vector2(cell.size.x - 19, 14), cell.position + Vector2(cell.size.x - 15, 18), cell.position + Vector2(cell.size.x - 9, 10)]), Color.WHITE, 2.5, true)
		var on := str(e["id"]) == bag_sel and not bag_pick
		draw_rect(cell, GOLD if on else Color(rc.r, rc.g, rc.b, 0.45), false, 2.5 if on else 1.2)
	if in_r and Bridge.ring_tier() <= 0:
		draw_multiline_string(_font, g.position + Vector2(24, g.size.y * 0.36), Bridge.t("Space Ring adalah tas kedua untuk LV 100 ke atas, 2x sampai 5x tas biasa. Beli di MALL atau dapatkan dari boss LV 100+, lalu PAKAI dari tas."), HORIZONTAL_ALIGNMENT_CENTER, g.size.x - 48, _fs(16), 5, Color(1, 1, 1, 0.8))
	elif list.is_empty():
		_txt(g.position + Vector2(0, g.size.y * 0.5), Bridge.t("(tas kosong)"), 16, Color(1, 1, 1, 0.6), HORIZONTAL_ALIGNMENT_CENTER, g.size.x)
	if pages > 1:
		_pill(_bag_nav(s, -1), "‹", bag_page > 0)
		_pill(_bag_nav(s, 1), "›", bag_page < pages - 1)
	_txt(Vector2(g.position.x, g.end.y + 30), "%d / %d" % [bag_page + 1, pages], 14, Color(1, 1, 1, 0.7), HORIZONTAL_ALIGNMENT_CENTER, g.size.x)
	if in_r and Bridge.ring_tier() > 0:
		_pill(_ring_opt_rect(s, 0), Bridge.t("Barang baru") + ": " + ("SPACE RING" if str(Bridge.ring().get("store", "BAG")) == "RING" else Bridge.t("TAS")), str(Bridge.ring().get("store", "BAG")) == "RING")
		_pill(_ring_opt_rect(s, 1), Bridge.t("Senjata") + ": " + Bridge.t("di cincin" if bool(main.call("setting", "ring_hide", false)) else "punggung"), bool(main.call("setting", "ring_hide", false)))
	# --- detail
	var d := _bag_detail(s)
	draw_rect(d, Color(0.05, 0.09, 0.16, 0.9))
	draw_rect(d, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.4), false, 1.2)
	if bag_pick:
		_draw_bag_pick(s, d, list)
		_draw_bag_ask(s)
		return
	if sel.is_empty():
		_draw_bag_ask(s)
		return
	var rc2: Color = RARITY_COL.get(str(sel["rarity"]), Color(0.9, 0.95, 1.0))
	var big := gear_tex(sel["g"]) if sel.has("g") else _icon(str(sel["icon"]))
	_round(self, Rect2(d.position.x + 12, d.position.y + 12, 88, 88), Color(rc2.r * 0.18, rc2.g * 0.18, rc2.b * 0.22, 0.9), Color(rc2, 0.6), 10)
	if big:
		draw_texture_rect(big, Rect2(d.position.x + 15, d.position.y + 15, 82, 82), false, gear_tint(sel["g"]) if sel.has("g") else Color.WHITE)
	_txt(d.position + Vector2(108, 40), str(sel["name"]), 18 if str(sel["name"]).length() < 26 else 15, rc2, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 116)
	var kind := str(sel["kind"])
	var kl: String = {"POTION": "Konsumsi", "MATERIAL": "Bahan", "GEAR": "Perlengkapan", "SPACE": "Space Ring", "ETHER": "Konsumsi", "ELIXIR": "Konsumsi", "TONIC": "Konsumsi", "SCROLL": "Konsumsi", "FOOD": "Masakan"}.get(kind, kind)
	var sub := Bridge.t(kl)
	if kind == "GEAR":
		sub += " · " + Bridge.slot_name(str(sel["slot"]))
		if str(sel["rarity"]) != "":
			sub += " · " + str(sel["rarity"]).capitalize()
	_txt(d.position + Vector2(108, 64), sub, 13, Color(1, 1, 1, 0.7), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 116)
	if kind != "GEAR":
		_txt(d.position + Vector2(108, 86), Bridge.t("Jumlah") + ": %d" % int(sel["n"]), 14, Color(1, 1, 1))
	var y := d.position.y + 122
	var desc := str(sel["desc"])
	if kind == "GEAR":
		var gd: Dictionary = sel["g"]
		_txt(d.position + Vector2(108, 88), "Lv %d" % int(sel["lv"]), 13, Color(1, 1, 1, 0.85))
		if not bool(sel["usable"]):
			_txt(d.position + Vector2(160, 88), Bridge.t("Khusus") + ": " + str(gd["job"]) if str(gd.get("job", "")) != "" else Bridge.t("Level belum cukup"), 13, Color(1.0, 0.55, 0.5), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 168)
		desc = ""
		var low := 184.0 if Bridge.ring_tier() > 0 and not bool(sel["worn"]) else 134.0
		charwin.item_card(Rect2(d.position.x, d.position.y + 106, d.size.x, d.size.y - 106 - low), gd, _bag_slot_of(str(sel["id"])))
	elif str(sel["kind"]) in CONSUM:
		desc += "\n" + Bridge.t("Jeda pakai 3 detik.")
	draw_multiline_string(_font, Vector2(d.position.x + 14, y), desc, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 28, _fs(13), 5, Color(1, 1, 1, 0.82))
	if int(sel["sell"]) > 0:
		_txt(Vector2(d.position.x + 14, d.end.y - 116), Bridge.t("Harga jual") + ": %d G" % int(sel["sell"]), 14, Color(1, 0.9, 0.55))
	if Bridge.ring_tier() > 0 and not bool(sel.get("worn", false)):
		_pill(_bag_move_rect(s), Bridge.t("PINDAH KE TAS") if in_r else Bridge.t("PINDAH KE SPACE RING"), false)
	if kind in CONSUM:
		_pill(_bag_btn(s, 0), Bridge.t("PAKAI"), true)
	elif kind == "SPACE":
		_pill(_bag_btn(s, 0), Bridge.t("LEPAS") if bool(sel.get("worn", false)) else Bridge.t("PAKAI"), true)
	elif kind == "GEAR":
		_pill(_bag_btn(s, 0), Bridge.t("LEPAS") if bool(sel["worn"]) else Bridge.t("PAKAI"), bool(sel["usable"]) or bool(sel["worn"]))
	if kind == "GEAR":
		if not bool(sel["worn"]):
			_pill(_bag_btn(s, 1), Bridge.t("JUAL"), bool(main.call("in_city")))
			_pill(_bag_btn(s, 2), Bridge.t("BUANG"), false)
	else:
		if int(sel["sell"]) > 0:
			_pill(_bag_btn(s, 1), Bridge.t("JUAL 1"), true)
			_pill(_bag_btn(s, 2), Bridge.t("JUAL SEMUA"), true)
		if not bool(sel.get("worn", false)):
			_pill(_bag_trash_rect(s), Bridge.t("BUANG"), false)
	_draw_bag_ask(s)

func _bag_trash_rect(s: Vector2) -> Rect2:
	var d := _bag_detail(s)
	return Rect2(d.end.x - 114, d.position.y + 96, 100, 36)

## Panel kanan pada mode pilih banyak: filter kualitas, jumlah, total harga, JUAL / BUANG.
func _draw_bag_pick(s: Vector2, d: Rect2, list: Array) -> void:
	_txt(d.position + Vector2(14, 30), Bridge.t("Pilih cepat menurut kualitas"), 15, GOLD, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 28)
	for i in BAG_FILTERS.size():
		var rar := str(BAG_FILTERS[i][0])
		var fr := _bag_filter_rect(s, i)
		var c: Color = RARITY_COL.get(rar, Color(0.62, 0.75, 0.6))
		draw_rect(fr, Color(c.r, c.g, c.b, 0.20))
		draw_rect(fr, Color(c.r, c.g, c.b, 0.9), false, 1.5)
		_txt(fr.position + Vector2(0, 26), Bridge.t(str(BAG_FILTERS[i][1])), 15, c.lightened(0.35), HORIZONTAL_ALIGNMENT_CENTER, fr.size.x)
	var pk := _bag_picked(list)
	var v := 0
	for e in pk:
		v += int(e["sell"]) * int(e["n"])
	var y := d.position.y + 44 + 4 * 44 + 24
	_txt(Vector2(d.position.x + 14, y), Bridge.t("Terpilih") + ": %d" % pk.size(), 18, Color.WHITE)
	_txt(Vector2(d.position.x + 14, y + 28), Bridge.t("Harga jual") + ": " + _fmt_num(v) + " G", 16, Color(1, 0.9, 0.55), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 28)
	if bag_swap != "" and Bridge.loot().has(bag_swap):
		_txt(Vector2(d.position.x + 14, y + 54), Bridge.t("Buang barang untuk mengambil") + ":", 14, Color(1, 0.85, 0.5), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 28)
		_txt(Vector2(d.position.x + 14, y + 76), str((main.call("loot_info", bag_swap) as Dictionary)["name"]), 16, Color.WHITE, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 28)
		_txt(Vector2(d.position.x + 14, y + 98), Bridge.t("Perlu kosongkan") + ": %d" % _bag_need(), 14, Color(1, 0.85, 0.5))
	elif not bool(main.call("in_city")):
		_txt(Vector2(d.position.x + 14, y + 54), Bridge.t("Menjual hanya bisa di kota"), 14, Color(1, 0.6, 0.5), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 28)
	if Bridge.ring_tier() > 0 and bag_swap == "":
		_pill(_bag_move_rect(s), Bridge.t("PINDAH KE TAS") if bag_where == "ring" else Bridge.t("PINDAH KE SPACE RING"), not pk.is_empty())
	_pill(_bag_btn(s, 0), Bridge.t("JUAL YANG DIPILIH"), not pk.is_empty() and v > 0 and bool(main.call("in_city")))
	_pill(_bag_btn(s, 1), Bridge.t("BUANG & AMBIL" if bag_swap != "" and pk.size() >= _bag_need() else "BUANG"), bag_swap != "" and pk.size() >= _bag_need())
	_pill(_bag_btn(s, 2), Bridge.t("BATAL PILIH"), false)

func _draw_bag_ask(s: Vector2) -> void:
	if bag_ask.is_empty():
		return
	var pr := _bag_area(s)
	draw_rect(pr, Color(0, 0, 0, 0.6))
	var c := pr.get_center()
	var box := Rect2(c.x - 230, c.y - 90, 460, 186)
	draw_rect(box, Color(0.06, 0.10, 0.18, 0.99))
	draw_rect(box, GOLD, false, 2.0)
	draw_multiline_string(_font, box.position + Vector2(18, 38), str(bag_ask["text"]), HORIZONTAL_ALIGNMENT_CENTER, box.size.x - 36, _fs(15), 3, Color.WHITE)
	_pill(_bag_confirm_rect(s, 0), Bridge.t("YA"), true)
	_pill(_bag_confirm_rect(s, 1), Bridge.t("BATAL"), false)

## Minta konfirmasi lalu jual / buang.
func _bag_request(list: Array, sell: bool) -> void:
	if list.is_empty():
		return
	if sell and not bool(main.call("in_city")):
		toast(Bridge.t("Menjual hanya bisa di kota"))
		return
	var v := 0
	var top := 0
	for e in list:
		v += int(e["sell"]) * int(e["n"])
		if str(e["rarity"]) in ["LEGENDARY", "MYTH", "GOD"] or int(e.get("plus", 0)) > 0:
			top += 1
	var t: String = (Bridge.t("Jual") + " %d " + Bridge.t("barang") + "?  +%s G") % [list.size(), _fmt_num(v)] if sell else (Bridge.t("Buang") + " %d " + Bridge.t("barang") + "? " + Bridge.t("Tidak bisa dikembalikan.")) % list.size()
	if list.size() == 1:
		t = str(list[0]["name"]) + "\n" + t
	if top > 0:
		t += "\n⚠ " + Bridge.t("Termasuk Legendary ke atas atau ber-enhance") + ": %d" % top
	bag_ask = {"text": t, "do": func():
		main.call("bag_remove_many", list, sell)
		bag_marks.clear()
		_bag_swap_done()}

func _ring_move(l: Array) -> void:
	if not l.is_empty():
		main.call("ring_cmd", "out" if bag_where == "ring" else "in", ",".join(l.map(func(e): return str(e["id"]))))

## Slot tempat barang ini sedang dipakai ("" = tidak dipakai).
func _bag_slot_of(id: String) -> String:
	var eq: Dictionary = main.call("worn")
	for sl in eq:
		if str(eq[sl]) == id and id != "":
			return str(sl)
	return ""

func _bag_press(s: Vector2, p: Vector2) -> void:
	if bag_ask.is_empty():
		var hit := _doll_press(s, p)
		if hit == "-":
			return
		if hit == "WINGS":
			toast(Bridge.t("Sayap terbuka di God Tier"))
			return
		if hit != "":
			# buka barang di slot itu pada daftar perlengkapan
			bag_pick = false
			bag_where = "bag"
			bag_tab = "gear"
			bag_page = 0
			var gid := str((main.call("worn") as Dictionary).get(hit, ""))
			var l := _bag_entries()
			for i in l.size():
				if str(l[i]["id"]) == gid or gid == "" and str(l[i]["slot"]) == ("RING" if hit == "RING2" else hit):
					bag_sel = str(l[i]["id"])
					bag_page = i / maxi(1, _bag_cols(s) * _bag_rows(s))
					break
			return
	if not bag_ask.is_empty():
		var act: Callable = bag_ask["do"]
		if _bag_confirm_rect(s, 0).has_point(p):
			bag_ask = {}
			act.call()
		elif _bag_confirm_rect(s, 1).has_point(p):
			bag_ask = {}
		return
	for i in 2:
		if _bag_where_rect(s, i).has_point(p):
			bag_where = ["bag", "ring"][i]
			bag_page = 0
			bag_sel = ""
			bag_marks.clear()
			return
	if bag_where == "ring" and Bridge.ring_tier() > 0:
		if _ring_opt_rect(s, 0).has_point(p):
			main.call("ring_cmd", "store", "BAG" if str(Bridge.ring().get("store", "BAG")) == "RING" else "RING")
			return
		if _ring_opt_rect(s, 1).has_point(p):
			main.call("set_setting", "ring_hide", not bool(main.call("setting", "ring_hide", false)))
			return
	if _bag_cap_rect(s).has_point(p) and bag_where == "bag":
		var cost := int(main.call("bag_up_cost"))
		if cost <= 0:
			toast(Bridge.t("Kapasitas tas sudah maksimal"))
		else:
			bag_ask = {"text": "%s +%d slot?\n%s G" % [Bridge.t("Perluas tas"), int(Bridge.session.get("bagStep", 20)), _fmt_num(cost)], "do": func():
				main.call("bag_upgrade")
				_bag_swap_done()}
		return
	if _bag_opt_rect(s).has_point(p):
		main.call("optimize_gear")
		return
	if _bag_pick_rect(s).has_point(p):
		bag_pick = not bag_pick
		bag_swap = ""
		bag_marks.clear()
		return
	for i in BAG_TABS.size():
		if _bag_tab_rect(s, i).has_point(p):
			bag_tab = str(BAG_TABS[i][0])
			bag_page = 0
			bag_sel = ""
			return
	var list := _bag_entries()
	var per := _bag_cols(s) * _bag_rows(s)
	if _bag_nav(s, -1).has_point(p):
		bag_page = maxi(0, bag_page - 1)
		return
	if _bag_nav(s, 1).has_point(p):
		bag_page += 1
		return
	for k in per:
		var idx := bag_page * per + k
		if idx < list.size() and _bag_cell(s, k).has_point(p):
			var e: Dictionary = list[idx]
			if bag_pick:
				if bool(e.get("worn", false)):
					toast(Bridge.t("Sedang dipakai"))
				elif bag_marks.has(str(e["id"])):
					bag_marks.erase(str(e["id"]))
				else:
					bag_marks[str(e["id"])] = true
				return
			# ketuk dua kali item yang sama = pakai (potion)
			if str(e["id"]) == bag_sel and str(e["kind"]) in CONSUM:
				main.get("player").call("use_item", str(e["id"]))
			bag_sel = str(e["id"])
			return
	if bag_pick:
		if Bridge.ring_tier() > 0 and bag_swap == "" and _bag_move_rect(s).has_point(p):
			_ring_move(_bag_picked(list))
			bag_marks.clear()
			return
		for i in BAG_FILTERS.size():
			if _bag_filter_rect(s, i).has_point(p):
				_bag_toggle_filter(str(BAG_FILTERS[i][0]))
				return
		if _bag_btn(s, 0).has_point(p):
			_bag_request(_bag_picked(list).filter(func(e): return int(e["sell"]) > 0), true)
		elif _bag_btn(s, 1).has_point(p):
			_bag_request(_bag_picked(list), false)
		elif _bag_btn(s, 2).has_point(p):
			bag_marks.clear()
		return
	var sel := _bag_selected(list)
	if sel.is_empty():
		return
	var kind := str(sel["kind"])
	if Bridge.ring_tier() > 0 and not bool(sel.get("worn", false)) and _bag_move_rect(s).has_point(p):
		_ring_move([sel])
		return
	if kind == "SPACE" and _bag_btn(s, 0).has_point(p):
		main.call("ring_cmd", "off" if bool(sel.get("worn", false)) else "wear", str(sel["id"]))
		return
	if kind == "SPACE" and bool(sel.get("worn", false)):
		return
	if kind == "GEAR" and not bool(sel["worn"]):
		if _bag_btn(s, 1).has_point(p):
			_bag_request([sel], true)
			return
		if _bag_btn(s, 2).has_point(p):
			_bag_request([sel], false)
			return
	if kind != "GEAR" and _bag_trash_rect(s).has_point(p):
		_bag_request([sel], false)
		return
	if _bag_btn(s, 0).has_point(p):
		if kind in CONSUM:
			main.get("player").call("use_item", str(sel["id"]))
		elif kind == "GEAR":
			if bool(sel["worn"]):
				main.call("unequip_slot", _bag_slot_of(str(sel["id"])))
			else:
				main.call("equip_item", str(sel["id"]))
		return
	if int(sel["sell"]) > 0 and kind != "GEAR":
		if _bag_btn(s, 1).has_point(p):
			main.call("sell_item", str(sel["id"]), 1)
		elif _bag_btn(s, 2).has_point(p):
			main.call("sell_item", str(sel["id"]), int(sel["n"]))

# --- TUNGGANGAN & PET (satu panel, dua tab) dan TIM (Party & Guild)
var ride_tab := "mount"
var team_tab := "party"
var ride_sel := ""

func _tab2_rect(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + 18 + i * 172, r.position.y + 56, 164, 36)

func _ride_list() -> Array:
	var key := "mounts" if ride_tab == "mount" else "pets"
	var l = Bridge.session.get(key, [])
	return l if l is Array else []

func _ride_cell(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	var ch := minf(108.0, (r.size.y - 222.0) / 4.0 - 6.0)
	return Rect2(r.position.x + 18 + (i % 3) * 98, r.position.y + 102 + (i / 3) * (ch + 6), 94, ch)

## Tombol aksi: 0 = panggil / kembalikan ke tas, 1 = naik / turun (hanya tunggangan).
func _ride_btn(s: Vector2, k := 0) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + 18, r.end.y - (108.0 if ride_tab == "mount" and k == 0 else 56.0), 290, 44)

## Panel rincian di kanan daftar.
func _ride_info(s: Vector2) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + 326, r.position.y + 100, r.size.x - 344, r.size.y - 114)

const PET_SLOTS := [["COLLAR", "Kalung Pet"], ["ARMOR", "Zirah"], ["CHARM", "Jimat"]]
const PET_TYPE := {"ATTACK": "Serangan", "AREA": "Area", "STUN": "Pusing", "SLOW": "Lambat", "HEAL": "Pulih HP", "MANA": "Pulih MP", "ATK_UP": "ATK naik", "DEF_UP": "DEF naik"}
var pet_pick := ""         # slot perlengkapan pet yang daftar gantinya terbuka
var pet_slot := 0          # slot skill pet yang sedang diisi

## Ukuran gambar besar pet; isi panel lain bergeser mengikutinya.
func _pet_pic(q: Rect2) -> Vector2:
	return Vector2(clampf(q.size.x * 0.40, 184.0, 340.0), clampf(q.size.y - 238.0, 178.0, 306.0))

func _pet_gear_rect(s: Vector2, i: int) -> Rect2:
	var q := _ride_info(s)
	return Rect2(q.position.x + _pet_pic(q).x + 12 + i * ((q.size.x - _pet_pic(q).x - 12) / 3.0), q.position.y + 116, (q.size.x - _pet_pic(q).x - 12) / 3.0 - 6, 62)

func _pet_slot_rect(s: Vector2, i: int) -> Rect2:
	var q := _ride_info(s)
	return Rect2(q.position.x + i * (q.size.x * 0.5), q.position.y + _pet_pic(q).y + 36, q.size.x * 0.5 - 6, 46)

func _pet_card(s: Vector2, i: int) -> Rect2:
	var q := _ride_info(s)
	var h := minf(56.0, (q.size.y - _pet_pic(q).y - 112.0) / 2.0 - 5.0)
	return Rect2(q.position.x + (i % 2) * (q.size.x * 0.5), q.position.y + _pet_pic(q).y + 108 + (i / 2) * (h + 5), q.size.x * 0.5 - 6, h)

# --- gambar mini & pratinjau makhluk (SubViewport)
var _thumbs := {}
var _bvp: SubViewport = null
var _bvp_key := ""
var _bvp_beast: Node3D = null

func _beast_view(kind: String, pet: bool, px: int) -> SubViewport:
	var vp := SubViewport.new()
	vp.size = Vector2i(px, px)
	vp.transparent_bg = true
	vp.own_world_3d = true
	vp.msaa_3d = Viewport.MSAA_4X
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	add_child(vp)
	var we := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_CLEAR_COLOR
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.85, 0.88, 1.0)
	e.ambient_light_energy = 0.7
	we.environment = e
	vp.add_child(we)
	var sun := DirectionalLight3D.new()
	sun.rotation = Vector3(-0.7, 0.5, 0)
	sun.light_energy = 1.2
	vp.add_child(sun)
	var b: Node3D = load("res://scripts/beast.gd").new()
	b.name = "Beast"
	vp.add_child(b)
	b.call("build", kind, 0.38 if pet else 1.0)
	b.call("animate", 0.016, false)
	var c := Vector3(0, 0.45, 0)
	var d := 4.0
	if pet:
		if float(b.get("hover")) > 0.0:
			c.y = 1.22
			d = 3.6
	else:
		c.y = float(b.get("saddle")) * 0.88
		d = 5.2 + float(b.get("saddle")) * (4.6 if load("res://scripts/beast.gd").can_fly(kind) else 2.6)
	var cam := Camera3D.new()
	cam.fov = 28.0
	vp.add_child(cam)
	cam.look_at_from_position(c + Vector3(0.52, 0.22, 0.82).normalized() * d, c)
	return vp

## Gambar mini dibuat sekali per jenis lalu disimpan.
func _thumb(kind: String, pet: bool) -> Texture2D:
	var key := "%s%s" % [kind, pet]
	if _thumbs.has(key):
		return _thumbs[key]
	_thumbs[key] = null
	_make_thumb.call_deferred(key, kind, pet)
	return null

func _make_thumb(key: String, kind: String, pet: bool) -> void:
	var vp := _beast_view(kind, pet, 160)
	for i in 3:
		await get_tree().process_frame
	if is_instance_valid(vp):
		var img := vp.get_texture().get_image()
		if img:
			_thumbs[key] = ImageTexture.create_from_image(img)
		vp.queue_free()

func _close_beast() -> void:
	if _bvp:
		_bvp.queue_free()
	_bvp = null
	_bvp_beast = null
	_bvp_key = ""

func _beast_preview(kind: String, pet: bool) -> Texture2D:
	var key := "%s%s" % [kind, pet]
	if _bvp_key != key:
		_close_beast()
		_bvp = _beast_view(kind, pet, 640)
		_bvp_beast = _bvp.get_node("Beast")
		_bvp_key = key
	return _bvp.get_texture()

func _tick_beast(delta: float) -> void:
	if panel != "ride":
		if _bvp:
			_close_beast()
		return
	if _bvp_beast:
		_bvp_beast.rotation.y += delta * 0.45
		_bvp_beast.call("animate", delta, false)

func _draw_ride(s: Vector2, r: Rect2) -> void:
	_txt(r.position + Vector2(20, 36), Bridge.t("TUNGGANGAN & PET"), 24, GOLD)
	_pill(_tab2_rect(s, 0), Bridge.t("Tunggangan"), ride_tab == "mount")
	_pill(_tab2_rect(s, 1), Bridge.t("Pet"), ride_tab == "pet")
	_pill(_tab2_rect(s, 2), "＋ " + Bridge.t("BELI BARU"), true)
	var list := _ride_list()
	var active := str(main.call("active_ride", ride_tab))
	if list.is_empty():
		_txt(r.position + Vector2(20, 150), Bridge.t("Belum punya tunggangan · beli di Kandang kota") if ride_tab == "mount" else Bridge.t("Belum punya pet"), 16, Color(1, 1, 1, 0.65))
		return
	if ride_sel == "" or not list.any(func(e): return str(e.get("id", "")) == ride_sel):
		ride_sel = active if active != "" else str(list[0].get("id", ""))
	var sel := {}
	for i in mini(list.size(), 12):
		var e: Dictionary = list[i]
		var cell := _ride_cell(s, i)
		var on := str(e.get("id", "")) == ride_sel
		if on:
			sel = e
		draw_rect(cell, Color(0.07, 0.11, 0.19, 0.9))
		draw_rect(cell, GOLD if on else Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.4), false, 2.5 if on else 1.2)
		var ic := _thumb(str(e.get("kind", "")), ride_tab == "pet")
		var iz := cell.size.y - 22.0
		if ic:
			draw_texture_rect(ic, Rect2(cell.position + Vector2((cell.size.x - iz) * 0.5, 2), Vector2(iz, iz)), false)
		_txt(Vector2(cell.position.x, cell.end.y - 7), str(e.get("name", "")), 11, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cell.size.x)
		if str(e.get("id", "")) == active or (ride_tab == "mount" and str(e.get("id", "")) == str(main.get("mount_out_id"))):
			draw_rect(Rect2(cell.position + Vector2(3, 3), Vector2(42, 15)), Color(0.35, 0.85, 0.45, 0.95))
			_txt(cell.position + Vector2(3, 15), Bridge.t("AKTIF"), 10, Color(0.02, 0.1, 0.04), HORIZONTAL_ALIGNMENT_CENTER, 42)
	if sel.is_empty():
		return
	var is_on := str(sel.get("id", "")) == active
	if ride_tab == "mount":
		var out: bool = str(main.get("mount_out_id")) == str(sel.get("id", ""))
		_pill(_ride_btn(s, 0), Bridge.t("KEMBALIKAN KE TAS") if out or is_on else Bridge.t("PANGGIL"), not (out or is_on))
		_pill(_ride_btn(s, 1), Bridge.t("TURUN") if is_on else Bridge.t("NAIK"), true)
	else:
		_pill(_ride_btn(s), Bridge.t("KEMBALIKAN KE TAS") if is_on else Bridge.t("PANGGIL PET"), true)
	var q := _ride_info(s)
	draw_rect(q.grow(8), Color(0.04, 0.07, 0.13, 0.75))
	draw_rect(q.grow(8), Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.35), false, 1.2)
	var kind := str(sel.get("kind", ""))
	var tex := _beast_preview(kind, ride_tab == "pet")
	if ride_tab == "mount":
		var sz := minf(q.size.y - 118.0, q.size.x)
		draw_texture_rect(tex, Rect2(q.position + Vector2((q.size.x - sz) * 0.5, 0), Vector2(sz, sz)), false)
		var gr := int(sel.get("grade", 0))
		if gr > 0:
			_txt(Vector2(q.position.x, q.end.y - 100), "%s %d/5 · %s" % [Bridge.t("Tingkat"), gr, ["Common", "Rare", "Epic", "Legendary", "Myth"][clampi(gr - 1, 0, 4)]], 15, [Color("b0bec5"), Color("42a5f5"), Color("ab47bc"), Color("ffa726"), Color("ef5350")][clampi(gr - 1, 0, 4)], HORIZONTAL_ALIGNMENT_CENTER, q.size.x)
		_txt(Vector2(q.position.x, q.end.y - 74), str(sel.get("name", "")), 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, q.size.x)
		var ft: float = float((main.get("player").get("FLY_TIME") as Dictionary).get(kind, 0.0))
		var tx := "%s +%d%%" % [Bridge.t("Kecepatan"), int(float(sel.get("speed", 0.0)) * 100.0)]
		if ft > 0.0:
			tx += "  ·  %s %d %s" % [Bridge.t("Bisa terbang"), int(ft), Bridge.t("detik")]
		_txt(Vector2(q.position.x, q.end.y - 48), tx, 15, Color(0.7, 0.95, 1.0), HORIZONTAL_ALIGNMENT_CENTER, q.size.x)
		draw_multiline_string(_font, Vector2(q.position.x + 8, q.end.y - 26), str(sel.get("desc", "")), HORIZONTAL_ALIGNMENT_CENTER, q.size.x - 16, 15, 2, Color(1, 1, 1, 0.7))
		return
	_draw_pet(s, q, sel, tex)

func _draw_pet(s: Vector2, q: Rect2, d: Dictionary, tex: Texture2D) -> void:
	var Pet = load("res://scripts/pet.gd")
	var qc := Color.html(str(d.get("qcol", "B0BEC5")))
	# pratinjau + status
	var pic := _pet_pic(q)
	var pr := Rect2(q.position, pic)
	draw_rect(pr, Color(qc.r * 0.25, qc.g * 0.25, qc.b * 0.3, 0.55))
	draw_rect(pr, Color(qc.r, qc.g, qc.b, 0.7), false, 1.5)
	draw_texture_rect(tex, Rect2(pr.position + (pic - Vector2.ONE * minf(pic.x, pic.y)) * 0.5, Vector2.ONE * minf(pic.x, pic.y)), false)
	var x := q.position.x + pic.x + 12
	var w := q.size.x - pic.x - 12
	_txt(Vector2(x, q.position.y + 20), str(d.get("name", "")), 20, Color(1, 1, 1))
	_txt(Vector2(x, q.position.y + 40), "%s  ·  %s %d/%d" % [str(d.get("quality", "")), Bridge.t("Evolusi"), int(d.get("stage", 1)), int(d.get("stages", 3))], 13, qc)
	var nx := maxi(int(d.get("expNext", 1)), 1)
	_txt(Vector2(x, q.position.y + 62), "LV %d" % int(d.get("lv", 1)), 15, GOLD)
	_bar(Rect2(x + 56, q.position.y + 51, w - 62, 13), float(d.get("exp", 0)) / nx, GOLD, "EXP %d / %d" % [int(d.get("exp", 0)), nx])
	_txt(Vector2(x, q.position.y + 86), "ATK %d" % int(Pet.attack_of(d)), 16, Color(1.0, 0.65, 0.5))
	_txt(Vector2(x + 100, q.position.y + 86), "%s %s +%d" % [Bridge.t("Buff"), str(d.get("buffStat", "")), int(Pet.buff_of(d))], 16, Color(0.6, 0.95, 1.0))
	if int(d.get("evoLv", 0)) > 0:
		if int(d.get("lv", 1)) >= int(d.get("evoLv", 0)):
			_txt(Vector2(x, q.position.y + 106), Bridge.t("Siap berevolusi di Kandang kota"), 11, Color(0.6, 1.0, 0.6))
		else:
			_txt(Vector2(x, q.position.y + 106), "%s LV %d (%s)" % [Bridge.t("Evolusi berikutnya di"), int(d.get("evoLv", 0)), Bridge.t("Kandang kota")], 11, Color(1, 1, 1, 0.55))
	# perlengkapan
	var worn: Array = Pet.gear_of(d)
	for i in 3:
		var gr := _pet_gear_rect(s, i)
		var g := {}
		for o in worn:
			if str(o.get("slot", "")) == PET_SLOTS[i][0]:
				g = o
		_glass_box(gr, Color(1.0, 0.8, 0.4) if not g.is_empty() else Color(0.5, 0.6, 0.7), pet_pick == PET_SLOTS[i][0])
		_txt(Vector2(gr.position.x, gr.position.y + 16), Bridge.t(PET_SLOTS[i][1]), 11, Color(1, 1, 1, 0.6), HORIZONTAL_ALIGNMENT_CENTER, gr.size.x)
		_txt(Vector2(gr.position.x + 2, gr.position.y + 35), str(g.get("name", "+")), 11 if not g.is_empty() else 20, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, gr.size.x - 4)
		if not g.is_empty():
			_txt(Vector2(gr.position.x, gr.position.y + 53), _pet_gear_stat(g), 11, Color(0.6, 1.0, 0.7), HORIZONTAL_ALIGNMENT_CENTER, gr.size.x)
	if pet_pick != "":
		_draw_pet_pick(s, q, d)
		return
	# skill terpasang
	_txt(Vector2(q.position.x, q.position.y + pic.y + 27), Bridge.t("SKILL PET · ketuk slot, lalu ketuk skill"), 12, GOLD)
	var sl: Array = d.get("slots", [])
	for i in 2:
		var sr := _pet_slot_rect(s, i)
		var k: Dictionary = Pet.skill(d, str(sl[i]) if i < sl.size() else "")
		var c := Color.html(str(k.get("col", "8090A0")))
		_glass_box(sr, c, pet_slot == i)
		var ic := _icon(_skill_art(k)) if not k.is_empty() else _icon("plus_g")
		if ic:
			draw_texture_rect(ic, Rect2(sr.position + Vector2(6, 5), Vector2(36, 36)), false)
		_txt(sr.position + Vector2(50, 20), str(k.get("name", Bridge.t("Slot kosong"))), 14, Color(1, 1, 1))
		if not k.is_empty():
			_txt(sr.position + Vector2(50, 37), "%s · CD %ds" % [Bridge.t(str(PET_TYPE.get(str(k.get("type", "")), ""))), int(k.get("cd", 0))], 11, Color(0.75, 0.9, 1.0))
			_txt(Vector2(sr.end.x - 24, sr.position.y + 28), "✕", 15, Color(1, 0.6, 0.6))
	# semua skill
	var sk: Array = d.get("skills", [])
	for i in mini(sk.size(), 4):
		var cr := _pet_card(s, i)
		var k2: Dictionary = sk[i]
		var open := int(d.get("lv", 1)) >= int(k2.get("lv", 1))
		var used := sl.has(str(k2.get("id", "")))
		draw_rect(cr, Color(0.07, 0.11, 0.19, 0.95))
		draw_rect(cr, GOLD if used else Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.45 if open else 0.2), false, 1.6)
		var ic2 := _icon(_skill_art(k2))
		if ic2:
			draw_texture_rect(ic2, Rect2(cr.position + Vector2(5, (cr.size.y - 38) * 0.5), Vector2(38, 38)), false, Color(1, 1, 1, 1.0 if open else 0.3))
		_txt(cr.position + Vector2(50, 17), str(k2.get("name", "")), 13, Color(1, 1, 1, 1.0 if open else 0.5))
		if open:
			draw_multiline_string(_font, cr.position + Vector2(50, 32), str(k2.get("desc", "")), HORIZONTAL_ALIGNMENT_LEFT, cr.size.x - 54, 13, 2, Color(1, 1, 1, 0.7))
		else:
			_txt(cr.position + Vector2(50, 34), "%s LV %d" % [Bridge.t("Terbuka di pet"), int(k2.get("lv", 1))], 11, Color(1.0, 0.7, 0.5))

func _pet_gear_stat(g: Dictionary) -> String:
	var out := []
	if int(g.get("atk", 0)) > 0:
		out.append("ATK +%d" % int(g.get("atk", 0)))
	if int(g.get("buff", 0)) > 0:
		out.append("%s +%d" % [Bridge.t("Buff"), int(g.get("buff", 0))])
	return " · ".join(out)

func _pet_pick_list() -> Array:
	var out := []
	for g in Bridge.session.get("petGear", []):
		if g is Dictionary and str(g.get("slot", "")) == pet_pick:
			out.append(g)
	return out

func _pet_pick_rect(s: Vector2, i: int) -> Rect2:
	var q := _ride_info(s)
	return Rect2(q.position.x, q.position.y + _pet_pic(q).y + 42 + i * 52, q.size.x, 47)

func _draw_pet_pick(s: Vector2, q: Rect2, d: Dictionary) -> void:
	_txt(Vector2(q.position.x, q.position.y + _pet_pic(q).y + 30), Bridge.t("Pilih perlengkapan pet · ketuk untuk pasang / lepas"), 12, GOLD)
	var list := _pet_pick_list()
	if list.is_empty():
		_txt(Vector2(q.position.x, q.position.y + _pet_pic(q).y + 68), Bridge.t("Belum punya. Beli perlengkapan pet di Kandang kota."), 14, Color(1, 1, 1, 0.65))
		return
	for i in mini(list.size(), 4):
		var rr := _pet_pick_rect(s, i)
		var g: Dictionary = list[i]
		var on := (d.get("gear", []) as Array).has(str(g.get("id", "")))
		draw_rect(rr, Color(0.07, 0.11, 0.19, 0.95))
		draw_rect(rr, GOLD if on else Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.45), false, 1.6)
		_txt(rr.position + Vector2(12, 20), str(g.get("name", "")), 14, Color(1, 1, 1))
		_txt(rr.position + Vector2(12, 38), _pet_gear_stat(g), 12, Color(0.6, 1.0, 0.7))
		_pill(Rect2(rr.end.x - 104, rr.position.y + 8, 96, 31), Bridge.t("LEPAS") if on else Bridge.t("PAKAI"), not on)

func _pet_press(s: Vector2, p: Vector2, d: Dictionary) -> void:
	for i in 3:
		if _pet_gear_rect(s, i).has_point(p):
			pet_pick = "" if pet_pick == PET_SLOTS[i][0] else PET_SLOTS[i][0]
			return
	var id := str(d.get("id", ""))
	if pet_pick != "":
		var list := _pet_pick_list()
		for i in mini(list.size(), 4):
			if _pet_pick_rect(s, i).has_point(p):
				var gid := str(list[i].get("id", ""))
				main.call("pet_gear", id, gid, not (d.get("gear", []) as Array).has(gid))
				return
		return
	for i in 2:
		var sr := _pet_slot_rect(s, i)
		if sr.has_point(p):
			if pet_slot == i and p.x > sr.end.x - 40:
				main.call("pet_skill", id, i, "")
			pet_slot = i
			return
	var sk: Array = d.get("skills", [])
	for i in mini(sk.size(), 4):
		if _pet_card(s, i).has_point(p):
			if int(d.get("lv", 1)) < int(sk[i].get("lv", 1)):
				toast("%s LV %d" % [Bridge.t("Terbuka di pet"), int(sk[i].get("lv", 1))])
			else:
				main.call("pet_skill", id, pet_slot, str(sk[i].get("id", "")))
				pet_slot = 1 - pet_slot
			return

func _ride_press(s: Vector2, p: Vector2) -> void:
	if _tab2_rect(s, 2).has_point(p):
		panel = ""
		main.call("open_stable")
		return
	for i in 2:
		if _tab2_rect(s, i).has_point(p):
			ride_tab = "mount" if i == 0 else "pet"
			ride_sel = ""
			pet_pick = ""
			return
	var list := _ride_list()
	for i in mini(list.size(), 12):
		if _ride_cell(s, i).has_point(p):
			ride_sel = str(list[i].get("id", ""))
			pet_pick = ""
			return
	if ride_sel != "":
		var active := str(main.call("active_ride", ride_tab))
		if ride_tab == "mount":
			if _ride_btn(s, 0).has_point(p):
				if active == ride_sel:
					main.call("ride", "")
					main.call("call_mount", "")
				else:
					main.call("call_mount", "" if str(main.get("mount_out_id")) == ride_sel else ride_sel)
					panel = "" if str(main.get("mount_out_id")) != "" else panel
				return
			if _ride_btn(s, 1).has_point(p):
				if active == ride_sel:
					main.get("player").call("dismount")
				else:
					main.call("ride", ride_sel)
				panel = ""
				return
		elif _ride_btn(s).has_point(p):
			main.call("summon_pet", "" if active == ride_sel else ride_sel)
			return
	if ride_tab == "pet":
		for e in list:
			if str(e.get("id", "")) == ride_sel:
				_pet_press(s, p, e)
				return

func _draw_team(s: Vector2, r: Rect2) -> void:
	_txt(r.position + Vector2(20, 36), Bridge.t("TIM"), 24, GOLD)
	_pill(_tab2_rect(s, 0), Bridge.t("Party"), team_tab == "party")
	_pill(_tab2_rect(s, 1), Bridge.t("Guild"), team_tab == "guild")
	var y := r.position.y + 116
	if team_tab == "party":
		var pt: Array = main.get("party")
		# pemain sendiri di atas
		var me: Node3D = main.get("player")
		var rows := [{"name": str(Bridge.session.get("name", "")), "role": Bridge.t("Ketua"), "lv": int(Bridge.session.get("level", 1)), "me": true}]
		rows.append_array(pt)
		for i in rows.size():
			var m: Dictionary = rows[i]
			var rr := Rect2(r.position.x + 20, y, r.size.x - 40, 64)
			draw_rect(rr, Color(0.07, 0.11, 0.19, 0.9))
			draw_rect(rr, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.4), false, 1.2)
			var ic := _icon("menu_status" if m.get("me", false) else "menu_party")
			if ic:
				draw_texture_rect(ic, Rect2(rr.position + Vector2(8, 8), Vector2(48, 48)), false)
			_txt(rr.position + Vector2(68, 26), "Lv%d  %s" % [int(m.get("lv", 1)), str(m.get("name", ""))], 17, GOLD if m.get("me", false) else Color(1, 1, 1))
			_txt(rr.position + Vector2(68, 48), Bridge.t(str(m.get("role", ""))), 13, Color(0.75, 0.9, 1.0))
			var hr := 1.0
			if m.get("me", false):
				hr = float(me.get("hp")) / float(maxi(int(me.get("max_hp")), 1))
			else:
				var al: Node3D = main.call("ally_of", i - 1)
				if al:
					hr = float(al.call("ratio"))
			_bar(Rect2(rr.end.x - 280, rr.position.y + 26, 260, 10), hr, Color(0.35, 0.85, 0.45))
			y += 70
		if pt.is_empty():
			_txt(Vector2(r.position.x + 20, y + 24), Bridge.t("Sewa teman party di Kedai Petualang · maks 3"), 15, Color(1, 1, 1, 0.65))
	else:
		_txt(Vector2(r.position.x + 20, y + 10), Bridge.t("Belum bergabung dengan guild"), 20, Color(1, 1, 1, 0.85))
		_txt(Vector2(r.position.x + 20, y + 40), Bridge.t("Guild (buat, cari, undang, obrolan guild) hadir bersama mode online."), 15, Color(1, 1, 1, 0.6))
		for i in 2:
			var br := Rect2(r.position.x + 20 + i * 200, y + 70, 186, 44)
			_pill(br, Bridge.t("BUAT GUILD") if i == 0 else Bridge.t("CARI GUILD"), false)

func _fmt_num(v: int) -> String:
	var t := str(absi(v))
	var out := ""
	while t.length() > 3:
		out = "." + t.substr(t.length() - 3) + out
		t = t.substr(0, t.length() - 3)
	return ("-" if v < 0 else "") + t + out

func _draw_panel(s: Vector2, p: Node3D) -> void:
	if panel == "" or window():
		return
	if panel == "char":
		_draw_window(s, p)
		return
	if panel in MAP_PANELS:
		var fr := _bigmap_frame(s)
		# PETA AREA tembus pandang supaya dunia tetap terlihat; peta bergambar pekat
		var solid := panel != "lmap"
		_map_a = 1.0
		draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.55 if solid else 0.08))
		draw_rect(fr, Color(0.04, 0.07, 0.13, 0.98 if solid else 0.32))
		draw_rect(fr, UI_LINE, false, 2.0)
		for i in 3:
			_pill(_bigmap_tab(s, i), Bridge.t(["PETA AREA", "PETA FLOOR", "WORLD MAP"][i]), panel == MAP_PANELS[i])
		var c := _panel_close(s)
		_draw_x(c)
		var inner := _bigmap_inner(s)
		if panel == "fmap":
			for n in range(1, 8):
				var fb := _floor_btn(inner, n)
				var on := n == map_floor
				draw_rect(fb, GOLD if on else Color(0.08, 0.14, 0.24, 0.95))
				draw_rect(fb, UI_LINE if n <= _open_floors() else Color(0.6, 0.6, 0.65, 0.5), false, 1.5)
				draw_string(_font, Vector2(fb.position.x, fb.get_center().y + 7), "F%d" % n, HORIZONTAL_ALIGNMENT_CENTER, fb.size.x, 20, Color(0.1, 0.06, 0) if on else (Color(1, 1, 1) if n <= _open_floors() else Color(1, 1, 1, 0.45)))
		if mapv.ctl:
			mapv.show_panel(panel, _fmap_area(inner) if panel == "fmap" else inner)
		var hint: String = {"lmap": "Cubit untuk zoom, geser untuk melihat, ketuk untuk berjalan ke titik itu", "wmap": "Cubit untuk zoom · ketuk wilayah untuk membuka peta lantainya", "fmap": "Cubit untuk zoom · ketuk area untuk berjalan ke sana"}[panel]
		_txt(Vector2(fr.position.x, fr.end.y - 12), Bridge.t(hint), 14, Color(1, 1, 1, 0.65), HORIZONTAL_ALIGNMENT_CENTER, fr.size.x)
		return
	var r := _panel_rect(s)
	draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.35))
	_round(self, r, Color(0.035, 0.065, 0.125, 0.96), Color(0.6, 0.85, 1.0, 0.7), 16, 2)
	var cl := _panel_close(s)
	_draw_x(cl)
	if panel == "status":
		_txt(r.position + Vector2(20, 34), Bridge.t("STATUS"), 22, GOLD)
		var x := r.position.x + 20
		var y := r.position.y + 70
		var lines := [
			"%s  ·  LV %d  ·  %s" % [p.get("display"), p.get("level"), Bridge.job_name(p, true)],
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
		_txt(Vector2(x, r.end.y - 18), Bridge.t("Skill diganti lewat jendela SKILL atau tahan tombol skill."), 13, Color(1, 1, 1, 0.55))
	elif panel == "frag":
		_draw_fragments(r)
	elif panel == "hall":
		_draw_hall(r)
	elif panel == "duel":
		main.get("duel").draw(self, r)
	elif panel == "settings":
		_txt(r.position + Vector2(20, 34), Bridge.t("SETELAN"), 22, GOLD)
		for row in SETTING_ROWS.size():
			var def: Array = SETTING_ROWS[row]
			var y := r.position.y + 66 + row * 60
			_txt(Vector2(r.position.x + 24, y + 26), Bridge.t(str(def[1])), 17, Color(1, 1, 1))
			var cur = main.call("setting_value", def[0])
			var opts: Array = def[2]
			for k in opts.size():
				var orc := _opt_rect(s, row, k, opts.size())
				var on: bool = str(cur) == str(opts[k][0])
				_pill(orc, Bridge.t(str(opts[k][1])), on)
		_txt(Vector2(r.position.x + 24, r.end.y - 104), Bridge.t("Target manual: ketuk monster untuk mengunci, atau tahan-geser tombol skill untuk membidik."), 13, Color(1, 1, 1, 0.6))
		# kredit aset (wajib untuk CC BY)
		draw_multiline_string(_font, Vector2(r.position.x + 24, r.end.y - 84), "Audio: original music played with FluidR3 GM (MIT) · Roars based on Freedoom (BSD) · Voices made with Kokoro-82M (Apache 2.0)\nCredits: VFX by Rigmatik (rigmatik.com, CC BY 4.0) · Characters & props: KayKit (CC0) · Animals: Quaternius (CC0) · Creatures: Grab3D (CC0) · Characters: VRoid samples (CC0)\nWeapons (CC BY 4.0, modified): The Oakeshott Institute, Lisov1k, Artem Goyko, For Everall, Zeyad Hamed, captanpro111, Red_Ilya, tboiston, nodgerty, Normal Map Enjoyer, collinsweeney, brandon_grey · Costumes (CC BY 4.0, modified): ItsKrish7, rubennakamura, Atahan3D, Abrazafarolas, sarayilmaz65, lucianasser, dnovak2, larskeller, gjansen1, alinatan55, rebusitwendell.pdm, diegokelly96, lkimura9 · Poly Haven, Quaternius (CC0)", HORIZONTAL_ALIGNMENT_LEFT, r.size.x - 48, 11, 6, Color(1, 1, 1, 0.5))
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
		_pill(_duel_rect(s), "COLOSSEUM", true)
		_draw_rifts(s)
	elif panel == "social":
		_txt(r.position + Vector2(20, 34), Bridge.t("SOSIAL"), 22, GOLD)
		var card := Rect2(r.position + Vector2(20, 56), Vector2(r.size.x * 0.42, 190))
		_card(card)
		var pi := _icon("atk_" + str(p.get("cls")).to_lower())
		if pi:
			draw_texture_rect(pi, Rect2(card.position + Vector2(16, 16), Vector2(90, 90)), false)
		_txt(card.position + Vector2(120, 40), str(p.get("display")), 20, Color(1, 1, 1))
		_txt(card.position + Vector2(120, 66), "Lv %d · %s" % [int(p.get("level")), Bridge.job_name(p, true)], 15, Color(0.75, 0.9, 1.0))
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
				entries.append(["plus", "%d. %s" % [i + 1, Bridge.t("— kosong —")], Bridge.t("Ketuk slot kosong di layar untuk memasang skill.")])
		for i in entries.size():
			var e: Array = entries[i]
			var y := sy + i * 72
			var t2 := _icon(str(e[0]))
			if t2:
				draw_texture_rect(t2, Rect2(sx, y, 56, 56), false)
			_txt(Vector2(sx + 70, y + 22), str(e[1]), 18, Color(1, 1, 1))
			draw_multiline_string(_font, Vector2(sx + 70, y + 44), str(e[2]), HORIZONTAL_ALIGNMENT_LEFT, r.size.x - 130, _fs(13), 2, Color(1, 1, 1, 0.7))
	elif panel == "quest":
		_draw_quests(s, r)
	elif panel == "bag":
		_draw_bag(s, r)
	elif panel == "ride":
		_draw_ride(s, r)
	elif panel == "team":
		_draw_team(s, r)

## [kunci, label, [[nilai, teks], ...]]
const SETTING_ROWS := [
	["auto_target", "Target", [[true, "Otomatis"], [false, "Manual"]]],
	["text", "Ukuran tulisan", [[0, "Kecil"], [1, "Besar"], [2, "Sangat besar"]]],
	["gfx", "Grafis", [[0, "Hemat"], [1, "Seimbang"], [2, "Tinggi"]]],
	["cam", "Jarak kamera", [[0, "Dekat"], [1, "Sedang"], [2, "Jauh"]]],
	["music", "Musik", [[0, "Mati"], [1, "Pelan"], [2, "Sedang"], [3, "Keras"]]],
	["sfx", "Efek suara", [[0, "Mati"], [1, "Pelan"], [2, "Sedang"], [3, "Keras"]]],
	["voice", "Suara karakter", [[0, "Mati"], [1, "Pelan"], [2, "Sedang"], [3, "Keras"]]],
	["vibrate", "Getar", [[true, "Nyala"], [false, "Mati"]]],
]

func _opt_rect(s: Vector2, row: int, k: int, n: int) -> Rect2:
	var r := _panel_rect(s)
	var x0 := r.position.x + 260.0
	var w := minf(150.0, (r.end.x - x0 - 30.0) / n - 10.0)
	return Rect2(x0 + k * (w + 10.0), r.position.y + 66 + row * 60 + 4, w, 40)

func _grid_cell(s: Vector2, i: int, cols: int, h: float) -> Rect2:
	var r := _panel_rect(s)
	var cw := (r.size.x - 40.0 - (cols - 1) * 12.0) / cols
	return Rect2(r.position.x + 20 + (i % cols) * (cw + 12.0), r.position.y + 60 + (i / cols) * (h + 10.0), cw, h)

func _event_cell(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	var cw := (r.size.x - 40.0 - 6 * 8.0) / 7.0
	return Rect2(r.position.x + 20 + i * (cw + 8.0), r.position.y + 50, cw, 126)

## Event dunia: tiga retakan dimensi hari ini.
func _rift_cell(s: Vector2, i: int) -> Rect2:
	var r := _panel_rect(s)
	var cw := (r.size.x - 40.0 - 2 * 12.0) / 3.0
	return Rect2(r.position.x + 20 + i * (cw + 12.0), r.position.y + 290, cw, r.size.y - 306)

func _rift_go(s: Vector2, i: int) -> Rect2:
	var c := _rift_cell(s, i)
	return Rect2(c.position.x + 12, c.end.y - 52, c.size.x - 24, 42)

func _draw_rifts(s: Vector2) -> void:
	var r := _panel_rect(s)
	var rf = main.get("rift")
	_txt(r.position + Vector2(20, 274), Bridge.t("EVENT DUNIA · Retakan Dimensi"), 20, GOLD)
	_txt(r.position + Vector2(0, 274), Bridge.t("Berganti dalam") + "  " + rf.clock(), 16, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_RIGHT, r.size.x - 24)
	var l: Array = rf.list()
	for i in l.size():
		var e: Dictionary = l[i]
		var c := _rift_cell(s, i)
		var col: Color = rf.col(e)
		var ok: bool = rf.done(e)
		_round(self, c, Color(col.r * 0.14, col.g * 0.14, col.b * 0.17, 0.95), Color(col, 0.75), 12, 2)
		var o := c.position + Vector2(50, 54)
		var t := Time.get_ticks_msec() / 1000.0
		for k in 4:
			draw_arc(o, 12.0 + k * 8.0, t * (1.6 - k * 0.3) + k, t * (1.6 - k * 0.3) + k + 4.2, 30, Color(col.lightened(0.15 * k), 0.95 - k * 0.18), 4.5 - k * 0.6, true)
		draw_circle(o, 8.0, col.lightened(0.6))
		_txt(c.position + Vector2(100, 44), "LV %d" % int(e["lv"]), 24, col.lightened(0.35))
		_txt(c.position + Vector2(100, 70), Bridge.t(str(e["n"])), 13, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_LEFT, c.size.x - 108)
		_txt(c.position + Vector2(14, 118), Bridge.t("Lokasi") + ": " + _floor_tag(str(e["a"])), 13, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_LEFT, c.size.x - 24)
		_txt(c.position + Vector2(14, 142), "Boss: " + rf.boss_name(e), 13, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_LEFT, c.size.x - 24)
		_txt(c.position + Vector2(14, 166), Bridge.t("Mati: turun 1 level"), 12, Color(1.0, 0.55, 0.5), HORIZONTAL_ALIGNMENT_LEFT, c.size.x - 24)
		_pill(_rift_go(s, i), Bridge.t("DITAKLUKKAN") if ok else Bridge.t("PERGI"), not ok)

func _floor_tag(a: String) -> String:
	return "%s (F%d)" % [preload("res://scripts/areas.gd").display_name(a), preload("res://scripts/floors.gd").floor_of(a)]

func _claim_rect(s: Vector2) -> Rect2:
	var r := _panel_rect(s)
	return Rect2(r.position.x + r.size.x * 0.5 - 140, r.position.y + 186, 280, 44)

## Kartu kaca: latar gelap transparan bergradasi + garis tipis.
func _duel_rect(s: Vector2) -> Rect2:
	var c := _claim_rect(s)
	return Rect2(c.end.x + 16, c.position.y, 200, c.size.y)

func _card(r: Rect2, glow := false) -> void:
	draw_rect(r, Color(0.06, 0.1, 0.18, 0.75))
	draw_rect(Rect2(r.position, Vector2(r.size.x, r.size.y * 0.45)), Color(1, 1, 1, 0.04))
	draw_rect(r, Color(GOLD.r, GOLD.g, GOLD.b, 0.9) if glow else Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.35), false, 2.0 if glow else 1.2)

func _pill(r: Rect2, label: String, on: bool) -> void:
	var rad := int(minf(12.0, r.size.y * 0.32))
	_round(self, r, Color(0.96, 0.74, 0.26, 0.96) if on else Color(0.10, 0.16, 0.26, 0.88), Color(1.0, 0.92, 0.65, 0.9) if on else Color(0.6, 0.85, 1.0, 0.35), rad)
	_round(self, Rect2(r.position + Vector2(2, 2), Vector2(r.size.x - 4, r.size.y * 0.42)), Color(1, 1, 1, 0.20 if on else 0.05), Color(0, 0, 0, 0), maxi(rad - 2, 2))
	_txt(Vector2(r.position.x, r.position.y + r.size.y * 0.5 + 6), label, 15, Color(0.1, 0.06, 0.0) if on else Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)

func _panel_press(p: Vector2) -> bool:
	if panel == "":
		return false
	var s := _sz()
	if panel == "char":
		_window_press(s, p)
		return true
	if panel in MAP_PANELS:
		var c := _panel_close(s)
		if c.has_point(p):
			panel = ""
		return true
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
	if panel == "frag":
		_frag_press(p)
		return true
	if panel == "hall":
		_hall_press(p)
		return true
	if panel == "duel":
		main.get("duel").press(p)
		return true
	if panel == "event":
		if _duel_rect(s).has_point(p):
			panel = "duel"
			return true
		if _claim_rect(s).has_point(p):
			main.call("event_claim")
		var rl: Array = main.get("rift").list()
		for i in rl.size():
			if _rift_go(s, i).has_point(p) and not main.get("rift").done(rl[i]):
				panel = ""
				if str(rl[i]["a"]) == str(main.get("area_id")):
					main.call("go_rift")
				else:
					main.call("world_travel", str(rl[i]["a"]))
		return true
	if panel == "bag":
		_bag_press(s, p)
		return true
	if panel == "quest":
		_quest_press(s, p)
		return true
	if panel == "ride":
		_ride_press(s, p)
		return true
	if panel == "team":
		for i in 2:
			if _tab2_rect(s, i).has_point(p):
				team_tab = "party" if i == 0 else "guild"
		return true
	return true

# ===========================================================================
# Jendela KARAKTER (gaya MMO): tab Karakter (perlengkapan + status), Skill, Party
# ===========================================================================

const SLOT_ORDER_L := ["HEAD", "PAULDRON", "ARMOR", "GLOVES", "BOOTS", "WINGS"]
const SLOT_ORDER_R := ["WEAPON", "SHIELD", "ACCESSORY", "EARRING", "RING", "RING2"]
const RARITY_COL := {"COMMON": Color(0.85, 0.88, 0.9), "RARE": Color(0.4, 0.75, 1.0), "EPIC": Color(0.75, 0.45, 1.0), "LEGENDARY": Color(1.0, 0.7, 0.2), "MYTH": Color(1.0, 0.35, 0.35), "GOD": Color(1.0, 0.95, 0.5)}
const TABS := [["char", "KARAKTER"], ["skill", "SKILL"], ["party", "PARTY"]]
const STAT_KEYS := ["STR", "AGI", "VIT", "INT", "DEX", "LUK"]

func _win_rect(s: Vector2) -> Rect2:
	return Rect2(30, 24, s.x - 60, s.y - 48)

func _tab_rect(s: Vector2, i: int) -> Rect2:
	var r := _win_rect(s)
	return Rect2(r.position.x + 18 + i * 132, r.position.y + 10, 124, 38)

func _win_close(s: Vector2) -> Rect2:
	var r := _win_rect(s)
	return Rect2(r.end.x - 58, r.position.y + 8, 46, 42)

## Daerah boneka perlengkapan: kiri jendela KARAKTER, atau sisi kiri TAS.
func _doll(s: Vector2) -> Rect2:
	if panel == "bag":
		var b := _panel_rect(s)
		return Rect2(b.position.x + 12, b.position.y + 10, BAG_DOLL - 18, b.size.y - 20)
	var r := _win_rect(s)
	return Rect2(r.position.x + 16, r.position.y + 62, 556, r.size.y - 72)

func _slot_rect(s: Vector2, slot: String) -> Rect2:
	var a := _doll(s)
	var step := a.size.y / 6.0
	var h := minf(82.0, step - 22.0)
	var li := SLOT_ORDER_L.find(slot)
	var i := li if li >= 0 else SLOT_ORDER_R.find(slot)
	var pad := 14.0 if panel == "bag" else 24.0
	return Rect2(a.position.x + pad if li >= 0 else a.end.x - pad - h, a.position.y + 4 + i * step, h, h)

func _view_rect(s: Vector2) -> Rect2:
	var l := _slot_rect(s, "HEAD")
	var r := _slot_rect(s, "WEAPON")
	var a := _doll(s)
	return Rect2(l.end.x + 8, a.position.y, r.position.x - l.end.x - 16, a.size.y)

## Bagian yang bisa disembunyikan (hanya tampilan): ikon mata di sudut kotaknya. Jubah punggung ikut kotak zirah.
const EYES := ["HEAD", "PAULDRON", "ARMOR", "GLOVES", "BOOTS", "SHIELD"]

const Costume = preload("res://scripts/costume.gd")
func _costume_rect(s: Vector2) -> Rect2:
	var vr := _view_rect(s)
	return Rect2(vr.position.x + 2, vr.end.y - 32, vr.size.x - 4, 31)

func _eye_rect(s: Vector2, slot: String) -> Rect2:
	var r := _slot_rect(s, "ARMOR" if slot == "CAPE" else slot)
	return Rect2(r.end.x - 25, r.end.y - 21, 28, 24) if slot == "CAPE" else Rect2(r.position.x - 3, r.position.y - 3, 28, 24)

## Mata terbuka = tampak; mata disilang = disembunyikan.
func _draw_eye(r: Rect2, open: bool, cape := false) -> void:
	var c := r.get_center()
	var col := Color(0.62, 1.0, 0.75) if open else Color(1.0, 0.55, 0.5)
	_round(self, r, Color(0.02, 0.05, 0.10, 0.92), Color(col, 0.8), 7)
	if cape:
		draw_colored_polygon(PackedVector2Array([c + Vector2(-4, -8), c + Vector2(4, -8), c + Vector2(8, 8), c + Vector2(0, 5), c + Vector2(-8, 8)]), col)
	else:
		var up := PackedVector2Array()
		var dn := PackedVector2Array()
		for i in 13:
			var t := i / 12.0
			up.append(c + Vector2(lerpf(-9.0, 9.0, t), -5.6 * sin(t * PI)))
			dn.append(c + Vector2(lerpf(-9.0, 9.0, t), 5.6 * sin(t * PI)))
		draw_polyline(up, col, 1.8, true)
		draw_polyline(dn, col, 1.8, true)
		draw_circle(c, 2.9, col)
	if not open:
		draw_line(c + Vector2(-9, 8), c + Vector2(9, -8), Color(0.02, 0.05, 0.10), 4.5, true)
		draw_line(c + Vector2(-9, 8), c + Vector2(9, -8), col, 2.0, true)

## Sentuhan di boneka perlengkapan. Kembaliannya nama slot yang diketuk ("" = tidak ada, "-" = sudah ditangani).
func _doll_press(s: Vector2, p: Vector2) -> String:
	var eq: Dictionary = main.call("worn")
	for sl in EYES + ["CAPE"]:
		if str(eq.get("ARMOR" if sl == "CAPE" else sl, "")) != "" and _eye_rect(s, sl).grow(5.0).has_point(p):
			main.call("toggle_hide", sl)
			return "-"
	if not (main.call("costumes") as Array).is_empty():
		if _costume_rect(s).has_point(p):
			main.call("next_costume")
			return "-"
	for sl in SLOT_ORDER_L + SLOT_ORDER_R:
		if _slot_rect(s, sl).has_point(p):
			return sl
	return ""

## Model 3D di tengah dan dua belas kotak perlengkapan di kiri dan kanannya.
func _draw_doll(s: Vector2, picked: String) -> void:
	var vr := _view_rect(s)
	for k in 10:
		var t := float(k) / 9.0
		draw_circle(vr.get_center() + Vector2(0, 10), vr.size.x * 0.5 * (1.0 - t * 0.7), Color(0.25, 0.5, 0.9, 0.05))
	var cv: Node = main.get("charview")
	var tex: Texture2D = cv.call("texture") if cv else null
	if tex:
		var h := minf(vr.size.y, (vr.size.x + 90.0) * 640.0 / 512.0)
		var w := h * 512.0 / 640.0
		draw_texture_rect(tex, Rect2(vr.get_center().x - w * 0.5, vr.get_center().y - h * 0.5, w, h), false)
	var cs: Array = main.call("costumes")
	_txt(Vector2(vr.position.x, vr.end.y - (38 if not cs.is_empty() else 6)), Bridge.t("geser untuk memutar"), 11, Color(1, 1, 1, 0.45), HORIZONTAL_ALIGNMENT_CENTER, vr.size.x)
	if not cs.is_empty():
		var id: String = main.call("costume")
		_pill(_costume_rect(s), "MODEL: " + (Bridge.t(str(Costume.LIST[id]["name"])) if id != "" else "Anime"), id != "")
	var eq: Dictionary = main.call("worn")
	var hidden: Array = main.call("hidden_gear")
	for slot in SLOT_ORDER_L + SLOT_ORDER_R:
		var sr := _slot_rect(s, slot)
		var gid := str(eq.get(slot, ""))
		var g := _gear_def(gid)
		var has := not g.is_empty()
		var rc: Color = RARITY_COL.get(str(g.get("rarity", "COMMON")), Color(0.6, 0.7, 0.8)) if has else Color(0.45, 0.55, 0.65)
		_glass_box(sr, rc, picked == slot)
		var it := gear_tex(g) if has else _icon(Bridge.slot_icon(slot) + "_g")
		if it:
			draw_texture_rect(it, sr.grow(-sr.size.x * (0.06 if has else 0.13)), false, gear_tint(g) if has else Color(1, 1, 1, 0.20))
		if slot == "WINGS" and not bool(Bridge.session.get("god", false)):
			_draw_lock(sr.get_center())
		elif slot == "SHIELD" and not has and main.call("two_handed"):
			_txt(Vector2(sr.position.x, sr.get_center().y + 10), "✕", 30, Color(1.0, 0.55, 0.5, 0.85), HORIZONTAL_ALIGNMENT_CENTER, sr.size.x)
		if charwin.better(slot):
			_round(self, Rect2(sr.end.x - 24, sr.position.y + 3, 21, 19), Color(0.16, 0.55, 0.28, 0.95), Color(0.6, 1.0, 0.7), 6)
			_txt(Vector2(sr.end.x - 24, sr.position.y + 18), "▲", 11, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 21)
		if has and slot in EYES:
			_draw_eye(_eye_rect(s, slot), not hidden.has(slot))
		if has and slot == "ARMOR":
			_draw_eye(_eye_rect(s, "CAPE"), not hidden.has("CAPE"), true)
		var nm := str(g.get("name", "")) if has else Bridge.slot_name(slot)
		# kualitas sudah terlihat dari warnanya, jadi namanya dipendekkan
		nm = nm.trim_prefix(str(g.get("rarity", "-")).capitalize() + " ")
		_txt(Vector2(sr.position.x - 20, sr.end.y + 14), nm, 11, rc if has else Color(1, 1, 1, 0.5), HORIZONTAL_ALIGNMENT_CENTER, sr.size.x + 40)

func _draw_lock(c: Vector2) -> void:
	draw_circle(c, 17, Color(0.02, 0.05, 0.10, 0.85))
	draw_arc(c + Vector2(0, -3), 6.0, PI, TAU, 14, GOLD, 2.6, true)
	_round(self, Rect2(c.x - 9, c.y - 3, 18, 13), GOLD, Color(0, 0, 0, 0), 3)
	draw_circle(c + Vector2(0, 3), 2.2, Color(0.2, 0.12, 0.0))

func _info_x(s: Vector2) -> float:
	return _win_rect(s).position.x + 590

func _open_view() -> void:
	var p: Node3D = main.get("player")
	var cv: Node = main.get("charview")
	if p and cv:
		cv.call("open", p.get("cdata"), str(p.get("cls")), main.call("hidden_gear"))

func _close_window() -> void:
	panel = ""
	_pick_slot = ""
	_sel_skill = ""
	var cv: Node = main.get("charview")
	if cv:
		cv.call("close")

func _glass_box(r: Rect2, col: Color, on := false) -> void:
	for k in 6:
		var t := float(k) / 5.0
		draw_rect(r.grow(-t * r.size.x * 0.18), Color(col.r * 0.2 + 0.03, col.g * 0.2 + 0.05, col.b * 0.22 + 0.09, lerpf(0.55, 0.12, t)))
	draw_rect(Rect2(r.position, Vector2(r.size.x, r.size.y * 0.4)), Color(1, 1, 1, 0.05))
	draw_rect(r, Color(col.r, col.g, col.b, 0.95 if on else 0.6), false, 2.0 if on else 1.4)

func _draw_window(s: Vector2, p: Node3D) -> void:
	var r := _win_rect(s)
	draw_rect(Rect2(Vector2.ZERO, s), Color(0, 0, 0, 0.45))
	# latar kaca bergradasi
	for k in 8:
		var t := float(k) / 7.0
		draw_rect(Rect2(r.position.x, r.position.y + r.size.y * t * 0.875, r.size.x, r.size.y / 8.0 + 1.0), Color(0.03 + 0.03 * t, 0.06 + 0.03 * t, 0.12 + 0.05 * t, 0.9))
	draw_rect(r, Color(UI_LINE.r, UI_LINE.g, UI_LINE.b, 0.6), false, 2.0)
	draw_line(r.position + Vector2(0, 56), Vector2(r.end.x, r.position.y + 56), Color(GOLD.r, GOLD.g, GOLD.b, 0.5), 1.5)
	for i in TABS.size():
		_pill(_tab_rect(s, i), Bridge.t(str(TABS[i][1])), win_tab == TABS[i][0])
	var cl := _win_close(s)
	draw_rect(cl, Color(0.45, 0.15, 0.15, 0.9))
	_txt(Vector2(cl.position.x, cl.position.y + 30), "✕", 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cl.size.x)
	match win_tab:
		"char": _draw_tab_char(s, p)
		"skill": _draw_tab_skill(s, p)
		"party": _draw_tab_party(s, p)

func _gear_def(id: String) -> Dictionary:
	for g in Bridge.session.get("gear", []):
		if g is Dictionary and str(g.get("id", "")) == id:
			return g
	return {}

func _draw_tab_char(s: Vector2, p: Node3D) -> void:
	_draw_doll(s, _pick_slot)
	charwin.draw(_info_area(s), p, _pick_slot)

func _info_area(s: Vector2) -> Rect2:
	var r := _win_rect(s)
	return Rect2(_info_x(s), r.position.y + 70, r.end.x - _info_x(s) - 20, r.size.y - 82)

func _slot_circle(s: Vector2, i: int) -> Vector2:
	var r := _win_rect(s)
	return Vector2(r.position.x + 200 + i * 130, r.position.y + 112)

func _pool() -> Array:
	var pool: Array = Bridge.session.get("skillPool", [])
	return pool.slice(0, 24)

func _pool_def(id: String) -> Dictionary:
	for d in Bridge.session.get("skillPool", []):
		if d is Dictionary and str(d.get("id", "")) == id:
			return d
	return {}

func _group_pill(s: Vector2, g: int) -> Rect2:
	var c := _slot_circle(s, 3)
	return Rect2(c.x + 86.0 + (g % 3) * 58.0, c.y - 32.0 + (g / 3) * 44.0, 50, 36)

## Daerah pohon skill dan panel rinciannya.
func _tree_rects(s: Vector2) -> Array:
	var r := _win_rect(s)
	var dw := 452.0
	return [Rect2(r.position.x + 20, r.position.y + 236, r.size.x - dw - 46, r.size.y - 248), Rect2(r.end.x - dw - 16, r.position.y + 62, dw, r.size.y - 76)]

func _draw_tab_skill(s: Vector2, p: Node3D) -> void:
	var r := _win_rect(s)
	# skill dasar + 4 slot
	var bc := Vector2(r.position.x + 70, r.position.y + 112)
	_glass_at(bc, 40, str(BASIC_ICON.get(str(p.get("cls")), "crossed_swords")) + "_s", p.get("cdata")["col"], false)
	_txt(Vector2(bc.x - 70, bc.y + 58), str(p.get("basic_name")), 12, GOLD, HORIZONTAL_ALIGNMENT_CENTER, 140)
	var sl: Array = p.get("slots")
	for i in 4:
		var c := _slot_circle(s, i)
		var d = sl[i]
		if d is Dictionary:
			_glass_at(c, 38, _skill_art(d), p.call("_skill_col", d), _sel_skill != "")
			_txt(Vector2(c.x - 64, c.y + 58), str(d.get("name", "")), 12, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 128)
		else:
			_glass_at(c, 38, "plus_g", Color(0.6, 0.65, 0.7), _sel_skill != "")
			_txt(Vector2(c.x - 64, c.y + 58), "%s %d" % [Bridge.t("Slot"), i + 1], 12, Color(1, 1, 1, 0.5), HORIZONTAL_ALIGNMENT_CENTER, 128)
	# pemilih kelompok
	for g in int(p.call("groups")):
		_pill(_group_pill(s, g), str(g + 1), g == int(p.get("group")))
	_txt(Vector2(_group_pill(s, 0).position.x, _group_pill(s, 0).position.y - 10), Bridge.t("KELOMPOK"), 12, GOLD)
	var tr := _tree_rects(s)
	skilltree.draw(tr[0], tr[1])
	_draw_bag_ask(s)

func _glass_at(c: Vector2, rr: float, icon: String, col: Color, glow: bool) -> void:
	for k in 10:
		var t := float(k) / 9.0
		draw_circle(c + Vector2(0, -rr * 0.12 * t), rr * (1.0 - t * 0.85), Color(col.r * 0.18 + 0.02, col.g * 0.18 + 0.04, col.b * 0.2 + 0.08, lerpf(0.5, 0.12, t)))
	draw_arc(c, rr, 0, TAU, 48, Color(GOLD.r, GOLD.g, GOLD.b, 0.95) if glow else Color(col.r, col.g, col.b, 0.7), 2.5 if glow else 1.6, true)
	var tex := _icon(icon)
	if tex:
		draw_texture_rect(tex, Rect2(c - Vector2(rr * 0.78, rr * 0.78), Vector2(rr * 1.56, rr * 1.56)), false)

func _party_card(s: Vector2, i: int) -> Rect2:
	var r := _win_rect(s)
	var cw := (r.size.x - 40.0 - 2 * 14.0) / 3.0
	return Rect2(r.position.x + 20 + i * (cw + 14.0), r.position.y + 76, cw, r.size.y - 100)

func _draw_tab_party(s: Vector2, p: Node3D) -> void:
	var pt: Array = main.get("party")
	for i in 3:
		var cr := _party_card(s, i)
		if i >= pt.size():
			_glass_box(cr, Color(0.5, 0.6, 0.7))
			_txt(Vector2(cr.position.x, cr.get_center().y - 10), "+", 46, Color(1, 1, 1, 0.35), HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
			_txt(Vector2(cr.position.x, cr.get_center().y + 30), Bridge.t("Rekrut di Kedai Petualang"), 13, Color(1, 1, 1, 0.5), HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
			continue
		var m: Dictionary = pt[i]
		var role := str(m.get("role", ""))
		var col := Color(0.55, 0.85, 1.0)
		_glass_box(cr, col, true)
		var ri := _icon("menu_party")
		if ri:
			draw_texture_rect(ri, Rect2(cr.get_center().x - 60, cr.position.y + 24, 120, 120), false)
		_txt(Vector2(cr.position.x, cr.position.y + 176), str(m.get("name", "")), 20, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
		_txt(Vector2(cr.position.x, cr.position.y + 202), "Lv %d · %s" % [int(m.get("lv", 1)), Bridge.t(role)], 14, Color(0.75, 0.9, 1.0), HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
		_bar(Rect2(cr.position.x + 20, cr.position.y + 222, cr.size.x - 40, 12), 1.0, Color(0.35, 0.85, 0.45), "HP")
		_txt(Vector2(cr.position.x + 16, cr.end.y - 20), Bridge.t("Ikut bertarung di dunia 2D & 3D"), 11, Color(1, 1, 1, 0.5))

func _window_press(s: Vector2, p: Vector2) -> void:
	if _win_close(s).has_point(p):
		_close_window()
		return
	for i in TABS.size():
		if _tab_rect(s, i).has_point(p):
			win_tab = TABS[i][0]
			_pick_slot = ""
			_sel_skill = ""
			return
	if win_tab == "char":
		var hit := _doll_press(s, p)
		if hit == "-":
			return
		if hit != "":
			_pick_slot = "" if _pick_slot == hit else hit
			charwin.pick = ""
			charwin.page = 0
			return
		charwin.press(p)
	elif win_tab == "skill":
		if not bag_ask.is_empty():
			var act: Callable = bag_ask["do"]
			var yes := _bag_confirm_rect(s, 0).has_point(p)
			if yes or _bag_confirm_rect(s, 1).has_point(p):
				bag_ask = {}
			if yes:
				act.call()
			return
		for g in int(main.get("player").call("groups")):
			if _group_pill(s, g).has_point(p):
				main.get("player").call("set_group", g)
				return
		for i in 4:
			if _slot_circle(s, i).distance_to(p) < 44:
				main.call("assign_slot", i, _sel_skill)
				_sel_skill = ""
				return
		skilltree.press(p)

# --- peta besar (area & dunia)
func _bigmap_frame(s: Vector2) -> Rect2:
	return Rect2(s.x * 0.12, 20, s.x * 0.76, s.y - 40)

func _bigmap_tab(s: Vector2, i: int) -> Rect2:
	var fr := _bigmap_frame(s)
	return Rect2(fr.position.x + 16 + i * 158, fr.position.y + 10, 150, 34)

func _bigmap_inner(s: Vector2) -> Rect2:
	var fr := _bigmap_frame(s)
	return Rect2(fr.position.x + 16, fr.position.y + 54, fr.size.x - 32, fr.size.y - 84)

const Floors = preload("res://scripts/floors.gd")
const MAP_PANELS := ["lmap", "fmap", "wmap"]
const MapView = preload("res://scripts/mapview.gd")
var mapv := MapView.new()
const CharWin = preload("res://scripts/charwin.gd")
const SkillTree = preload("res://scripts/skilltree.gd")
var skilltree := SkillTree.new()
var charwin := CharWin.new()      # sisi kanan jendela karakter: statistik dan perbandingan perlengkapan
const Desk = preload("res://scripts/desk.gd")
var desk: Control = null       # jendela toko, gudang, dan lelang
const Workshop = preload("res://scripts/workshop.gd")
var work: Control = null       # enhance, lebur, tempa, masak, toko pribadi

## Jendela penuh yang sedang terbuka (toko atau bengkel), atau null.
func window() -> Control:
	return desk if panel == "desk" else (work if panel == "work" else null)

func open_work(mode: String) -> void:
	if panel == "char":
		_close_window()
	panel = "work"
	move = Vector2.ZERO
	attack_held = false
	_touch.clear()
	work.call("open", mode, "")

## Warna tulisan "+n".
static func plus_col(n: int) -> Color:
	return {8: Color(0.72, 0.9, 1.0), 9: Color(1.0, 0.74, 0.42), 10: Color(1.0, 0.36, 0.3)}.get(n, Color(1.0, 0.93, 0.7))
var _map_a := 1.0

func _open_floors() -> int:
	return clampi(int(Bridge.session.get("openFloors", 1)), 1, Floors.FLOORS.size())

## Tombol lantai F7 (atas) sampai F1 (bawah) di kiri PETA FLOOR.
func _floor_btn(r: Rect2, n: int) -> Rect2:
	var h := (r.size.y - 12.0) / 7.0
	return Rect2(r.position.x + 6, r.position.y + 6 + (7 - n) * h, 74, h - 6.0)

func _fmap_area(r: Rect2) -> Rect2:
	return Rect2(r.position.x + 88, r.position.y, r.size.x - 88, r.size.y)

## Permata Fragment bersegi enam; have = bercahaya, selain itu hanya bingkai redup.
func _gem(c: Vector2, rad: float, col: Color, have: bool, ci: CanvasItem = null) -> void:
	if ci == null:
		ci = self
	var pts := []
	for i in 6:
		var a := i * TAU / 6.0 - PI * 0.5
		pts.append(c + Vector2(cos(a) * 0.78, sin(a)) * rad)
	var top := c + Vector2(0, -rad * 0.30)
	if have:
		var t := Time.get_ticks_msec() / 1000.0
		for g in 4:
			ci.draw_circle(c, rad * (1.15 + g * 0.18 + 0.05 * sin(t * 2.0)), Color(col.r, col.g, col.b, 0.09))
	for i in 6:
		var a: Vector2 = pts[i]
		var b: Vector2 = pts[(i + 1) % 6]
		var k: float = [0.95, 0.72, 0.50, 0.42, 0.60, 1.0][i]
		var f := Color(col.r * k, col.g * k, col.b * k).lerp(Color(1, 1, 1), 0.25 if i in [0, 5] else 0.0) if have else Color(0.30, 0.34, 0.42, 0.35 + k * 0.25)
		ci.draw_colored_polygon(PackedVector2Array([top, a, b]), f)
	pts.append(pts[0])
	ci.draw_polyline(PackedVector2Array(pts), Color(1, 1, 1, 0.9) if have else Color(0.7, 0.78, 0.9, 0.5), 2.0, true)

func _draw_key(c: Vector2, col: Color) -> void:
	draw_arc(c + Vector2(-13, 0), 8.0, 0, TAU, 24, col, 4.5, true)
	draw_line(c + Vector2(-5, 0), c + Vector2(20, 0), col, 4.5, true)
	draw_line(c + Vector2(18, 0), c + Vector2(18, 9), col, 4.0, true)
	draw_line(c + Vector2(10, 0), c + Vector2(10, 7), col, 4.0, true)

func _draw_fragments(r: Rect2) -> void:
	var list: Array = main.call("fragments")
	var n := 0
	for f in list:
		if bool(f.get("have", false)):
			n += 1
	_txt(r.position + Vector2(20, 34), Bridge.t("FRAGMENT AINCRAD"), 22, GOLD)
	_txt(Vector2(r.position.x, r.position.y + 34), "%d / 7" % n, 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)
	_frag_hits.clear()
	var cw := (r.size.x - 40.0 - 6 * 8.0) / 7.0
	var top := r.position.y + 54.0
	var ch := 322.0
	var gy := top + 84.0
	var next := -1
	for i in list.size():
		if next < 0 and not bool(list[i].get("have", false)):
			next = i
	var t0 := Time.get_ticks_msec() / 1000.0
	for i in list.size():
		var f: Dictionary = list[i]
		var have := bool(f.get("have", false))
		var ready := bool(f.get("ready", false))
		var col := Color.html("#" + str(f.get("col", "ffffff")))
		var c := Rect2(r.position.x + 20.0 + (cw + 8.0) * i, top, cw, ch)
		var goal := i == next and ready
		_round(self, c, Color(col.r * 0.16, col.g * 0.16, col.b * 0.20, 0.95) if have else Color(0.05, 0.08, 0.14, 0.9), Color(col, 0.85) if have else (Color(GOLD, 0.6 + 0.3 * sin(t0 * 3.0)) if goal else Color(1, 1, 1, 0.14)), 12, 2 if have or goal else 1)
		if have:
			for k in 3:
				draw_circle(Vector2(c.get_center().x, gy), 50.0 + k * 9.0 + 3.0 * sin(t0 * 2.0 + i), Color(col.r, col.g, col.b, 0.10 - k * 0.025))
		_gem(Vector2(c.get_center().x, gy), 42.0, col, have)
		_txt(Vector2(c.position.x, gy + 82), "FLOOR %d" % int(f.get("n", i + 1)), 12, Color(1, 1, 1, 0.65), HORIZONTAL_ALIGNMENT_CENTER, cw)
		_txt(Vector2(c.position.x + 4, gy + 108), Bridge.t(str(f.get("name", ""))), 18, col.lerp(Color(1, 1, 1), 0.45) if have else Color(1, 1, 1, 0.8), HORIZONTAL_ALIGNMENT_CENTER, cw - 8)
		var boss: PackedStringArray = Bridge.t(str(f.get("boss", ""))).split(", ")
		for k in boss.size():
			_txt(Vector2(c.position.x + 4, gy + 134 + k * 19), boss[k], 12, Color(1, 1, 1, 0.72), HORIZONTAL_ALIGNMENT_CENTER, cw - 8)
		var b := Rect2(c.position.x + 8, c.end.y - 48, cw - 16, 38)
		if goal:
			_pill(b, Bridge.t("KE QUEST"), true)
			_frag_hits.append(b)
		else:
			var sc := Color(0.45, 0.95, 0.6) if have else Color(0.62, 0.68, 0.78)
			_round(self, b, Color(sc.r, sc.g, sc.b, 0.12), Color(sc, 0.45), 9, 1)
			_txt(Vector2(b.position.x + 2, b.position.y + 25), Bridge.t("DIMILIKI" if have else ("TERKUNCI" if ready else "SEGERA HADIR")), 12, sc.lightened(0.25), HORIZONTAL_ALIGNMENT_CENTER, b.size.x - 4)
	# enam Kunci Lantai dari pemimpin kerajaan: pembuka Floor 7
	var keys: Array = Bridge.session.get("floorKeys", [])
	var kb := Rect2(r.position.x + 20, top + ch + 12, r.size.x - 40, 92)
	_round(self, kb, Color(0.10, 0.09, 0.05, 0.9), Color(GOLD, 0.35), 12, 1)
	_txt(kb.position + Vector2(20, 40), Bridge.t("KUNCI LANTAI"), 17, GOLD)
	_txt(kb.position + Vector2(20, 66), "%d / 6" % keys.size(), 17, Color(1, 1, 1))
	for n2 in range(1, 7):
		var got := false
		for v in keys:
			got = got or int(v) == n2
		var kc := Vector2(kb.position.x + 280.0 + (n2 - 1) * (kb.size.x - 340.0) / 5.0, kb.position.y + 36)
		_draw_key(kc, GOLD if got else Color(0.45, 0.50, 0.60, 0.75))
		_txt(kc + Vector2(-40, 36), "Floor %d" % n2, 12, Color(1, 1, 1, 0.95 if got else 0.55), HORIZONTAL_ALIGNMENT_CENTER, 80)
	var y := kb.end.y + 30.0
	for t in ["Selesaikan quest utama tiap lantai sampai boss lantainya kalah untuk mendapat Fragment.",
		"Terikat pada karaktermu: tidak bisa dijual, dibuang, atau diberikan ke pemain lain.",
		"Setelah Floor 6 selesai, enam pemimpin kerajaan Floor 1-6 memberi misi Kunci Lantai untuk membuka Floor 7."]:
		_txt(Vector2(r.position.x + 20, y), Bridge.t(t), 14, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_CENTER, r.size.x - 40)
		y += 25.0

var _frag_hits: Array = []

func _frag_press(p: Vector2) -> void:
	for b in _frag_hits:
		if (b as Rect2).has_point(p):
			quest_sel = ""
			panel = "quest"
			for q in main.get("quests"):
				if str(q.get("cat", "")) == "MAIN":
					quest_sel = str(q.get("id", ""))
					return

## Sentuhan di panel peta: tab, tombol lantai, lalu kanvas peta (geser, cubit, ketuk).
func _map_press(idx: int, p: Vector2) -> bool:
	if not (panel in MAP_PANELS) or _panel_close(_sz()).has_point(p):
		return false
	var s := _sz()
	for i in 3:
		if _bigmap_tab(s, i).has_point(p):
			panel = MAP_PANELS[i]
			return true
	var inner := _bigmap_inner(s)
	if panel == "fmap":
		for n in range(1, 8):
			if _floor_btn(inner, n).has_point(p):
				map_floor = n
				return true
	if not mapv.ctl.visible or not Rect2(mapv.ctl.position, mapv.ctl.size).has_point(p):
		return true
	if not mapv.press(p):
		_touch[idx] = {"role": "map", "pos": p, "start": p, "multi": _has_role("map")}
		for k in _touch:
			if _touch[k]["role"] == "map" and _has_two("map"):
				_touch[k]["multi"] = true
	return true

func _has_two(r: String) -> bool:
	return _role_points(r).size() >= 2

func _draw_lock_on(ci: CanvasItem, c: Vector2) -> void:
	ci.draw_arc(c + Vector2(0, -5), 5.0, PI, TAU, 14, Color(1, 0.85, 0.8), 2.5, true)
	ci.draw_rect(Rect2(c.x - 7, c.y - 5, 14, 11), Color(0.86, 0.36, 0.30))
	ci.draw_rect(Rect2(c.x - 1.5, c.y - 2, 3, 5), Color(1, 1, 1))

func _draw_minimap(r0: Rect2) -> void:
	var wd: Node3D = main.get("world")
	if wd == null:
		return
	draw_rect(r0.grow(3.0), Color(0.02, 0.05, 0.1, 0.45))
	if mapv.ctl:
		mapv.draw_mini(self, r0)
	draw_rect(r0, UI_LINE, false, 1.5)
	var p: Node3D = main.get("player")
	var W: float = wd.get("W")
	var H: float = wd.get("H")
	# nama area di pita bawah peta, koordinat dan FPS di bawahnya
	draw_rect(Rect2(r0.position.x, r0.end.y - 24, r0.size.x, 24), Color(0.02, 0.04, 0.09, 0.72))
	_txt(Vector2(r0.position.x, r0.end.y - 6), "%s  ·  %d , %d  ·  FPS %d" % [Bridge.t(str(wd.get("area").get("name", ""))), int(p.position.x + W * 0.5), int(p.position.z + H * 0.5), Engine.get_frames_per_second()], 12, Color(1, 1, 1, 0.95), HORIZONTAL_ALIGNMENT_CENTER, r0.size.x)



# ---------------------------------------------------------------- Hall of Fame
var hall_area := ""            # "" = papan dunia
var _hall_hits: Array = []     # [Rect2, kunci]
const HALL_LIST := ["DUNGEON", "LABYRINTH2", "LABYRINTH3", "LABYRINTH4", "LABYRINTH6", "LABYRINTH5"]      # urut lantai 1-6

func _draw_hall(r: Rect2) -> void:
	_hall_hits.clear()
	_txt(r.position + Vector2(20, 36), Bridge.t("HALL OF FAME"), 22, GOLD)
	# tab: dunia, lalu tiap lantai (merah = belum ditaklukkan)
	var x := r.position.x + 20.0
	var y := r.position.y + 54.0
	var w := (r.size.x - 40.0 - 6 * 8.0) / 7.0
	for i in 7:
		var key: String = "" if i == 0 else HALL_LIST[i - 1]
		var b := Rect2(x + i * (w + 8.0), y, w, 38)
		var done: bool = key == "" or main.call("conquered", key)
		var col := GOLD if key == hall_area else (Color(0.55, 0.80, 1.0) if done else Color(1.0, 0.35, 0.30))
		_round(self, b, Color(col.r, col.g, col.b, 0.28 if key == hall_area else 0.10), Color(col.r, col.g, col.b, 0.8), 8, 1)
		_txt(Vector2(b.position.x, b.position.y + 25), Bridge.t("DUNIA") if key == "" else "FLOOR %d" % i, 15, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, w)
		_hall_hits.append([b, key])
	y += 66.0
	if hall_area == "":
		_hall_world(r, y)
	else:
		_hall_floor(r, y)

func _hall_world(r: Rect2, y: float) -> void:
	var all: Dictionary = main.call("hall")
	var n := 0
	for a in HALL_LIST:
		n += 1 if main.call("conquered", a) else 0
	_txt(Vector2(r.position.x + 20, y + 4), Bridge.t("Labirin ditaklukkan") + "  %d / 6" % n, 17, Color(1, 1, 1))
	y += 20.0
	var cols := [20.0, 350.0, 620.0, 770.0, 920.0, 1070.0]
	var heads := ["LABIRIN", "PENAKLUK PERTAMA", "Easy", "Normal", "Hard", "Extreme"]
	for i in 6:
		_txt(Vector2(r.position.x + cols[i] * r.size.x / 1230.0, y + 18), Bridge.t(heads[i]), 13, GOLD)
	y += 30.0
	var rh := minf(78.0, (r.end.y - y - 46.0) / 6.0)
	_txt(Vector2(r.position.x, r.end.y - 16), Bridge.t("Ketuk labirin untuk melihat 10 rekor tercepat tiap kesulitan. Hasil asli, dicatat otomatis saat final boss kalah."), 13, Color(1, 1, 1, 0.6), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)
	for i in HALL_LIST.size():
		var a: String = HALL_LIST[i]
		var row := Rect2(r.position.x + 14, y + i * rh, r.size.x - 28, rh - 6)
		var ok: bool = main.call("conquered", a)
		_round(self, row, Color(0.4, 0.7, 1.0, 0.08) if ok else Color(1.0, 0.2, 0.15, 0.10), Color(1, 1, 1, 0.10) if ok else Color(1.0, 0.3, 0.25, 0.35), 8, 1)
		var ty := row.position.y + row.size.y * 0.5
		_hall_hits.append([row, a])
		var tro := _icon("hm_hall")
		if tro:
			draw_texture_rect(tro, Rect2(row.position.x + 8, ty - 18, 36, 36), false, Color.WHITE if ok else Color(0.35, 0.38, 0.45, 0.6))
		_txt(Vector2(row.position.x + 52, ty + 6), "F%d · %s" % [i + 1, _hall_name(a)], 15, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_LEFT, 268.0 * r.size.x / 1230.0)
		if not ok:
			_txt(Vector2(r.position.x + cols[1] * r.size.x / 1230.0, ty + 5), Bridge.t("Belum ditaklukkan"), 14, Color(1.0, 0.5, 0.45))
			continue
		var f: Dictionary = all[a]["first"]
		_txt(Vector2(r.position.x + cols[1] * r.size.x / 1230.0, ty - 2), "%s · LV %d" % [f["n"], int(f["lv"])], 15, Color(1.0, 0.9, 0.6))
		_txt(Vector2(r.position.x + cols[1] * r.size.x / 1230.0, ty + 16), _hall_date(f), 12, Color(1, 1, 1, 0.6))
		for k in 4:
			var d: String = ["EASY", "NORMAL", "HARD", "EXTREME"][k]
			var l: Array = main.call("hall_runs", a, d)
			var cx := r.position.x + float(cols[2 + k]) * r.size.x / 1230.0
			_txt(Vector2(cx, ty - 2), str(main.call("clock", float(l[0]["t"]))) if not l.is_empty() else "—", 16, Color.html("#" + str(main.DIFF[d][1])).lightened(0.25) if not l.is_empty() else Color(1, 1, 1, 0.35))
			if not l.is_empty():
				_txt(Vector2(cx, ty + 16), str(l[0]["n"]).left(14), 12, Color(1, 1, 1, 0.65))

func _hall_name(a: String) -> String:
	return Areas.display_name(a)

func _hall_date(f: Dictionary) -> String:
	var d := Time.get_datetime_dict_from_unix_time(int(f.get("at", 0)) + int(Time.get_time_zone_from_system()["bias"]) * 60)
	return "%02d/%02d/%d" % [d["day"], d["month"], d["year"]]

func _hall_floor(r: Rect2, y: float) -> void:
	var a := hall_area
	_txt(Vector2(r.position.x + 20, y + 4), _hall_name(a), 19, Color(1, 1, 1))
	var ok: bool = main.call("conquered", a)
	if ok:
		var f: Dictionary = main.call("hall")[a]["first"]
		_txt(Vector2(r.position.x, y + 4), Bridge.t("Penakluk pertama: %s") % ("%s · LV %d · %s" % [f["n"], int(f["lv"]), _hall_date(f)]), 15, Color(1.0, 0.9, 0.6), HORIZONTAL_ALIGNMENT_RIGHT, r.size.x - 24)
	else:
		_txt(Vector2(r.position.x, y + 4), Bridge.t("Belum ditaklukkan"), 15, Color(1.0, 0.5, 0.45), HORIZONTAL_ALIGNMENT_RIGHT, r.size.x - 24)
	y += 22.0
	var w := (r.size.x - 40.0 - 36.0) / 4.0
	for k in 4:
		var d: String = ["EASY", "NORMAL", "HARD", "EXTREME"][k]
		var col := Color.html("#" + str(main.DIFF[d][1]))
		var b := Rect2(r.position.x + 20 + k * (w + 12.0), y, w, r.end.y - y - 20.0)
		_round(self, b, Color(col.r, col.g, col.b, 0.08), Color(col.r, col.g, col.b, 0.55), 10, 1)
		_txt(Vector2(b.position.x, b.position.y + 28), str(main.DIFF[d][0]), 19, col.lightened(0.25), HORIZONTAL_ALIGNMENT_CENTER, w)
		var l: Array = main.call("hall_runs", a, d)
		if l.is_empty():
			_txt(Vector2(b.position.x, b.get_center().y), Bridge.t("Belum ada rekor"), 14, Color(1, 1, 1, 0.45), HORIZONTAL_ALIGNMENT_CENTER, w)
		var step := minf(40.0, (b.size.y - 50.0) / 10.0)
		for i in mini(l.size(), 10):
			var ry := b.position.y + 58.0 + i * step
			_txt(Vector2(b.position.x + 12, ry), "%d" % (i + 1), 15, GOLD if i == 0 else Color(1, 1, 1, 0.6))
			_txt(Vector2(b.position.x + 38, ry), "%s" % str(l[i]["n"]).left(13), 14, Color(1, 1, 1))
			_txt(Vector2(b.position.x, ry), str(main.call("clock", float(l[i]["t"]))), 15, col.lightened(0.35), HORIZONTAL_ALIGNMENT_RIGHT, w - 12)

func _hall_press(at: Vector2) -> bool:
	for q in _hall_hits:
		if (q[0] as Rect2).has_point(at):
			hall_area = q[1]
			return true
	return false

## Pengumuman besar di tengah layar (penaklukan pertama, rekor baru).
var _big: Dictionary = {}
func notice_big(title: String, sub: String, col: Color) -> void:
	_big = {"a": title, "b": sub, "c": col, "t": 5.5}

func _draw_big(s: Vector2, delta: float) -> void:
	if _big.is_empty() or not main.get("player").get("alive"):
		return
	_big["t"] = float(_big["t"]) - delta
	var t := float(_big["t"])
	if t <= 0.0:
		_big = {}
		return
	var a := clampf(t, 0.0, 1.0) * clampf((5.5 - t) * 3.0, 0.0, 1.0)
	var col: Color = _big["c"]
	var y := s.y * 0.47
	for i in 24:
		# pita memudar ke kiri dan kanan
		var k := 1.0 - absf(i - 11.5) / 12.0
		draw_rect(Rect2(s.x * (0.14 + 0.03 * i), y - 52, s.x * 0.03 + 1.0, 112), Color(0.02, 0.03, 0.07, 0.80 * k * a))
		draw_rect(Rect2(s.x * (0.14 + 0.03 * i), y - 54, s.x * 0.03 + 1.0, 2), Color(col.r, col.g, col.b, k * a))
		draw_rect(Rect2(s.x * (0.14 + 0.03 * i), y + 60, s.x * 0.03 + 1.0, 2), Color(col.r, col.g, col.b, k * a))
	_txt(Vector2(0, y), str(_big["a"]), 42, Color(col.r, col.g, col.b, a), HORIZONTAL_ALIGNMENT_CENTER, s.x)
	_txt(Vector2(0, y + 38), str(_big["b"]), 21, Color(1, 1, 1, a), HORIZONTAL_ALIGNMENT_CENTER, s.x)
