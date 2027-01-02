extends "res://scripts/preview.gd"
## Editor tampilan 3D (sesi "creator": true): ubah gender, ras (hanya karakter baru), warna kulit,
## warna mata, gaya & warna rambut, warna pakaian langsung pada model 3D.
## SIMPAN → event {"look_set": {...}} ke launcher, potret akun dibuat ulang, lalu kembali.

const LookScript = preload("res://scripts/look.gd")
const Costume = preload("res://scripts/costume.gd")
const Heads = Costume.Heads
const CharView = preload("res://scripts/charview.gd")
## Model realistis dan model anime memakai pilihan yang berbeda.
const TABS_ANIME := [["body", "RAS"], ["build", "BADAN"], ["face", "WAJAH"], ["hair", "RAMBUT"], ["outfit", "PAKAIAN"]]
const TABS_REAL := [["hair", "RAMBUT"], ["face", "WAJAH"], ["colour", "WARNA"], ["body", "RAS"]]
var TABS: Array = TABS_REAL

var opts: Dictionary = {}
var idx: Dictionary = {}
var tab := "hair"
var _hits: Array = []      # [Rect2, aksi, nilai]
var _saving := false
var _state_changed := false

func _ready() -> void:
	super._ready()
	opts = Bridge.session.get("creatorOpts", {})
	idx = (Bridge.session.get("lookIdx", {}) as Dictionary).duplicate()
	cam_shift = 0.3
	_apply()
	_set_tab(OS.get_environment("SAO_TAB") if OS.has_environment("SAO_TAB") else "hair")

func _hex(key: String) -> String:
	var l: Array = opts.get(key, [])
	var i := int(idx.get(key, 0))
	return str(l[clampi(i, 0, l.size() - 1)]) if not l.is_empty() else ""

func _look() -> Dictionary:
	return {"hair": _hex("hair"), "skin": _hex("skin"), "eye": _hex("eye"), "outfit": _hex("outfit"),
		"style": str(idx.get("style", "SHORT")), "gender": str(idx.get("gender", "MALE")), "race": str(idx.get("race", "HUMAN")), "real": str(idx.get("real", "")),
		"eyeStyle": str(idx.get("eyeStyle", "ROUND")), "expression": str(idx.get("expression", "NEUTRAL")), "face": str(idx.get("face", "OVAL")),
		"body": str(idx.get("body", "IDEAL")), "tallness": str(idx.get("tallness", "MEDIUM")), "beard": str(idx.get("beard", "NONE")),
		"top": str(idx.get("top", "DEFAULT")), "bottom": str(idx.get("bottom", "DEFAULT")), "bottomCol": "" if int(idx.get("bottomCol", -1)) < 0 else str((opts.get("outfit", [""]) as Array)[clampi(int(idx["bottomCol"]), 0, (opts.get("outfit", [""]) as Array).size() - 1)])}

func _cls() -> String:
	return str(Bridge.session.get("cls", "KNIGHT")).to_upper()

## Id model realistis yang sedang tampil, "" = model anime.
func _model() -> String:
	return Costume.pick(Bridge.state.get("model"), _cls(), str(idx.get("gender", "MALE")), [], str(idx.get("race", "")))

func _apply() -> void:
	TABS = TABS_REAL if _model() != "" else TABS_ANIME
	if not TABS.any(func(t): return t[0] == tab):
		tab = "hair"
	if model_root:
		LookScript.apply(model_root, _look(), _cls())
		LookScript.set_helm(model_root, false)
		var s: Dictionary = Bridge.session.duplicate()
		s["look"] = _look()
		s["w3d"] = JSON.stringify(Bridge.state)
		var cd: Dictionary = preload("res://scripts/player.gd").CLASSES.get(_cls(), {})
		CharView.apply_gear(model_root, cd.get("hide", []), CharView.gear_look(s), ["HEAD"])
	_undress()

func _real() -> Dictionary:
	return Costume.choices(_look())

func _set_real(key: String, v: String) -> void:
	var c := _real()
	c[key] = v
	var parts := []
	for k in ["h", "f", "e", "c"]:
		if str(c[k]) != "":
			parts.append("%s=%s" % [k, c[k]])
	idx["real"] = ";".join(parts)

## Tandai (atau lepas) pilihan yang menggantikan bawaan model.
func _mark(letter: String, on: bool) -> void:
	var c := str(_real()["c"]).replace(letter, "")
	_set_real("c", c + letter if on else c)

## Di tab PAKAIAN zirah, senjata, dan perisai disembunyikan supaya model bajunya terlihat.
func _undress() -> void:
	if model_root and model_root.has_meta("vroid"):
		(model_root.get_meta("vroid") as Node).call("plain", tab == "outfit" or _model() != "")

func _set_tab(t: String) -> void:
	tab = t
	_undress()
	if t == "colour" or (t == "body" and _model() != ""):
		t = "hair"
	# wajah & rambut: kamera mendekat ke kepala
	if (t == "face" or t == "hair") and model_root and model_root.has_meta("vroid"):
		dist = 1.25 if t == "face" else 1.9
		target_y = float((model_root.get_meta("vroid") as Node).call("head_height"))
	elif t == "face" or t == "hair":
		dist = 3.6
		target_y = 1.3
	else:
		dist = 5.2
		target_y = 0.95
	if _model() != "" and (t == "hair" or t == "face"):
		dist *= 0.8

func _panel(sz: Vector2) -> Rect2:
	return Rect2(sz.x * 0.54, 20, sz.x * 0.46 - 20, sz.y - 40)

func _draw_ui() -> void:
	var sz := ui.get_viewport_rect().size
	var f := _font()
	_hits.clear()
	ui.draw_string(f, Vector2(28, 52), Bridge.t("UBAH TAMPILAN 3D"), HORIZONTAL_ALIGNMENT_LEFT, -1, 30, Color(1.0, 0.85, 0.4))
	ui.draw_string(f, Vector2(28, 84), str(Bridge.session.get("name", "")), HORIZONTAL_ALIGNMENT_LEFT, -1, 20, Color(1, 1, 1, 0.8))
	ui.draw_string(f, Vector2(28, 110), Bridge.t("Geser untuk memutar · cubit untuk zoom"), HORIZONTAL_ALIGNMENT_LEFT, -1, 16, Color(1, 1, 1, 0.55))
	var pr := _panel(sz)
	ui.draw_rect(pr, Color(0.04, 0.07, 0.13, 0.88))
	ui.draw_rect(pr, Color(0.55, 0.8, 1.0, 0.5), false, 2.0)
	var tw := (pr.size.x - 30) / TABS.size()
	for i in TABS.size():
		var r := Rect2(pr.position.x + 15 + i * tw, pr.position.y + 14, tw - 6, 44)
		var on := tab == str(TABS[i][0])
		_chip(r, Bridge.t(str(TABS[i][1])), on)
		_hits.append([r, "tab", TABS[i][0]])
	var y := pr.position.y + 80
	var model := _model()
	if model != "" and tab != "outfit" and tab != "build":
		_draw_real(pr, y, model)
	else:
		_draw_anime(pr, y)
	_draw_buttons(pr)

func _opt(id: String, label: String) -> Dictionary:
	return {"id": id, "label": Bridge.t(label)}

## Pilihan untuk model realistis (costume.gd, heads.gd).
func _draw_real(pr: Rect2, y: float, model: String) -> void:
	var sex := str(idx.get("gender", "MALE"))
	var c := _real()
	match tab:
		"hair":
			y = _section(pr, y, Bridge.t("Model rambut"))
			if model == "durn":
				y = _note(pr, y, "Helm dan janggut model ini menyatu. Ganti MODEL di tab RAS untuk memilih rambut.")
			else:
				var l := [_opt("", "Asli")]
				for k in Heads.hair_ids(sex):
					l.append(_opt(k, Heads.HAIR[k][0]))
				y = _chips(pr, y, l, "r_h", 2, str(c["h"]))
			y = _section(pr, y + 6, Bridge.t("Warna rambut"))
			y = _own_colour(pr, y, "h")
			y = _swatches(pr, y, "hair", 7, 50.0, "h" in str(c["c"]))
		"face":
			if model == "durn":
				y = _note(pr, y, "Wajah model ini tertutup helm.")
				return
			y = _section(pr, y, Bridge.t("Wajah"))
			var l := [_opt("", "Asli")]
			for k in Heads.face_ids(sex):
				l.append(_opt(k, Heads.FACES[k][0]))
			y = _chips(pr, y, l, "r_f", 3, str(c["f"]))
			for e in [["faces", "face", "Bentuk wajah", "w"], ["eyeStyles", "eyeStyle", "Bentuk mata", "y"], ["expressions", "expression", "Ekspresi dan mulut", "x"]]:
				y = _section(pr, y, Bridge.t(e[2]))
				var o: Array = [_opt("", "Asli")] + (opts.get(e[0], []) as Array)
				y = _chips(pr, y, o, "m_" + str(e[1]), o.size(), str(idx.get(e[1], "")) if str(e[3]) in str(c["c"]) else "")
		"colour":
			for e in [["skin", "Warna kulit", "s"], ["eye", "Warna mata", "e"]]:
				y = _section(pr, y, Bridge.t(e[1]))
				y = _own_colour(pr, y, str(e[2]))
				y = _swatches(pr, y, str(e[0]), 7, 50.0, str(e[2]) in str(c["c"])) + 6
			y = _note(pr, y, "Kulit wajah dan badan selalu satu warna.")
		"body":
			y = _race_rows(pr, y)
			y = _section(pr, y, Bridge.t("Telinga"))
			if str(idx.get("race", "")) == "BEASTKIN":
				y = _note(pr, y, "Beastkin memakai telinga harimau.")
			else:
				y = _chips(pr, y, [_opt("", "Ikut ras"), _opt("HUMAN", "Manusia"), _opt("ELF", "Runcing")], "r_e", 3, str(c["e"]))
			y = _section(pr, y, Bridge.t("Tinggi badan"))
			y = _chips(pr, y, opts.get("heights", []), "tallness")
			_model_row(pr, y)

func _model_row(pr: Rect2, y: float) -> void:
	if bool(opts.get("raceFree", false)) and not bool(opts.get("created", false)):
		return
	y = _section(pr, y, "Model")
	var l := []
	for k in Costume.ids_for(_cls(), str(idx.get("gender", "MALE")), [], str(idx.get("race", ""))):
		l.append(_opt(k, str(Costume.LIST[k]["name"])))
	l.append({"id": "", "label": "Anime"})
	_chips(pr, y, l, "model", 2, _model())

func _race_rows(pr: Rect2, y: float) -> float:
	y = _section(pr, y, Bridge.t("Gender"))
	y = _chips(pr, y, opts.get("genders", []), "gender")
	y = _section(pr, y, Bridge.t("Ras"))
	if bool(opts.get("raceFree", false)):
		return _chips(pr, y, opts.get("races", []), "race")
	return _note(pr, y, "Ras terkunci setelah karakter dibuat")

func _note(pr: Rect2, y: float, text: String) -> float:
	ui.draw_multiline_string(_font(), Vector2(pr.position.x + 20, y + 16), Bridge.t(text), HORIZONTAL_ALIGNMENT_LEFT, pr.size.x - 40, 15, 3, Color(1.0, 0.85, 0.4))
	return y + 18.0 + 18.0 * ceilf(_font().get_string_size(Bridge.t(text), HORIZONTAL_ALIGNMENT_LEFT, -1, 15).x / (pr.size.x - 40))

## Tombol "Asli": kembali ke warna bawaan model.
func _own_colour(pr: Rect2, y: float, letter: String) -> float:
	var r := Rect2(pr.end.x - 125, y - 36, 110, 30)
	_chip(r, Bridge.t("Asli"), not letter in str(_real()["c"]))
	_hits.append([r, "own", letter])
	return y

func _draw_anime(pr: Rect2, y: float) -> void:
	match tab:
		"body":
			y = _race_rows(pr, y)
			_model_row(pr, y + 6)
		"build":
			y = _section(pr, y, Bridge.t("Bentuk badan"))
			y = _chips(pr, y, opts.get("bodies", []), "body")
			y = _section(pr, y + 6, Bridge.t("Tinggi badan"))
			y = _chips(pr, y, opts.get("heights", []), "tallness")
			if str(idx.get("gender", "MALE")) != "FEMALE":
				y = _section(pr, y + 6, Bridge.t("Kumis & jenggot"))
				y = _chips(pr, y, opts.get("beards", []), "beard")
		"face":
			for e in [["eyeStyles", "eyeStyle", "Bentuk mata"], ["expressions", "expression", "Ekspresi"], ["faces", "face", "Bentuk wajah"]]:
				if not (opts.get(e[0], []) as Array).is_empty():
					y = _section(pr, y, Bridge.t(e[2]))
					y = _chips(pr, y, opts[e[0]], e[1], (opts[e[0]] as Array).size())
			y = _section(pr, y, Bridge.t("Warna mata"))
			y = _swatches(pr, y, "eye")
			y = _section(pr, y, Bridge.t("Warna kulit"))
			y = _swatches(pr, y, "skin")
		"hair":
			y = _section(pr, y, Bridge.t("Gaya rambut"))
			y = _chips(pr, y, _styles(), "style")
			y = _section(pr, y + 8, Bridge.t("Warna rambut"))
			y = _swatches(pr, y, "hair")
		"outfit":
			y = _section(pr, y, Bridge.t("Atasan"))
			y = _chips(pr, y, opts.get("tops", []), "top")
			y = _section(pr, y + 4, Bridge.t("Bawahan dan terusan"))
			y = _chips(pr, y, _bottoms(), "bottom")
			y = _section(pr, y + 4, Bridge.t("Warna atasan dan jubah"))
			y = _swatches(pr, y, "outfit", 8, 42.0)
			if str(idx.get("bottom", "DEFAULT")) != "DEFAULT":
				y = _section(pr, y + 4, Bridge.t("Warna bawahan"))
				y = _swatches(pr, y, "bottomCol", 8, 42.0)

func _draw_buttons(pr: Rect2) -> void:
	var f := _font()
	var bw := (pr.size.x - 45) * 0.5
	var cancel := Rect2(pr.position.x + 15, pr.end.y - 64, bw, 50)
	var save := Rect2(cancel.end.x + 15, pr.end.y - 64, bw, 50)
	_chip(cancel, Bridge.t("BATAL"), false)
	ui.draw_rect(save, Color(1.0, 0.8, 0.3, 0.95))
	ui.draw_string(f, Vector2(save.position.x, save.position.y + 33), Bridge.t("MENYIMPAN…") if _saving else Bridge.t("SIMPAN"), HORIZONTAL_ALIGNMENT_CENTER, save.size.x, 20, Color(0.1, 0.06, 0))
	_hits.append([cancel, "cancel", ""])
	_hits.append([save, "save", ""])

func _chip(r: Rect2, label: String, on: bool) -> void:
	ui.draw_rect(r, Color(1.0, 0.8, 0.3, 0.92) if on else Color(0.12, 0.2, 0.32, 0.9))
	ui.draw_rect(r, Color(1, 1, 1, 0.3), false, 1.2)
	ui.draw_string(_font(), Vector2(r.position.x, r.position.y + r.size.y * 0.5 + 7), label, HORIZONTAL_ALIGNMENT_CENTER, r.size.x, 17 if _font().get_string_size(label, HORIZONTAL_ALIGNMENT_LEFT, -1, 17).x < r.size.x - 8 else 13, Color(0.1, 0.06, 0) if on else Color(1, 1, 1))

func _section(pr: Rect2, y: float, title: String) -> float:
	ui.draw_rect(Rect2(pr.position.x + 18, y + 4, 4, 22), Color(0.45, 0.8, 1.0))
	ui.draw_string(_font(), Vector2(pr.position.x + 30, y + 22), title, HORIZONTAL_ALIGNMENT_LEFT, -1, 18, Color(0.85, 0.92, 1.0))
	return y + 36

func _styles() -> Array:
	var all: Array = opts.get("styles", [])
	if str(idx.get("gender", "MALE")) == "FEMALE":
		return all
	return all.filter(func(e): return str(e.get("id", "")) != "TWIN_TAILS")

## Rok dan terusan hanya untuk perempuan.
func _bottoms() -> Array:
	var all: Array = opts.get("bottoms", [])
	if str(idx.get("gender", "MALE")) == "FEMALE":
		return all
	return all.filter(func(e): return not (str(e.get("id", "")).contains("SKIRT") or str(e.get("id", "")).contains("DRESS")))

func _chips(pr: Rect2, y: float, list: Array, key: String, cols := 3, cur = null) -> float:
	var w := (pr.size.x - 30 - (cols - 1) * 8) / cols
	for i in list.size():
		var e: Dictionary = list[i]
		var r := Rect2(pr.position.x + 15 + (i % cols) * (w + 8), y + (i / cols) * 50, w, 42)
		_chip(r, str(e.get("label", e.get("id", ""))), (str(idx.get(key, "")) if cur == null else str(cur)) == str(e.get("id", "")))
		_hits.append([r, key, str(e.get("id", ""))])
	return y + int(ceil(float(list.size()) / cols)) * 50

func _swatches(pr: Rect2, y: float, key: String, per := 7, big := 50.0, marked := true) -> float:
	var l: Array = opts.get("outfit" if key == "bottomCol" else key, [])
	var d := minf(big, (pr.size.x - 40) / per - 10)
	for i in l.size():
		var c := Vector2(pr.position.x + 20 + d * 0.5 + (i % per) * (d + 10), y + d * 0.5 + (i / per) * (d + 10))
		var col := Color.html(str(l[i]))
		ui.draw_circle(c, d * 0.5, col)
		if marked and int(idx.get(key, -1)) == i:
			ui.draw_arc(c, d * 0.5 + 4, 0, TAU, 32, Color(1.0, 0.85, 0.3), 3.5)
		else:
			ui.draw_arc(c, d * 0.5, 0, TAU, 32, Color(1, 1, 1, 0.4), 1.5)
		_hits.append([Rect2(c - Vector2(d, d) * 0.5, Vector2(d, d)), key, i])
	return y + int(ceil(float(l.size()) / per)) * (d + 10)

func _input(ev: InputEvent) -> void:
	if ev is InputEventScreenTouch and (ev as InputEventScreenTouch).pressed and _touch.is_empty():
		var p: Vector2 = (ev as InputEventScreenTouch).position
		for h in _hits:
			if (h[0] as Rect2).has_point(p):
				_tap(str(h[1]), h[2])
				return
		if _panel(ui.get_viewport_rect().size).has_point(p):
			return
	super._input(ev)

func _tap(action: String, v) -> void:
	if _saving:
		return
	match action:
		"tab":
			_set_tab(str(v))
		"cancel":
			Bridge.exit_world("")
		"save":
			_save()
		"own":
			_mark(str(v), false)
			_apply()
		"r_h", "r_f", "r_e":
			_set_real(action.substr(2), str(v))
			_apply()
		"m_face", "m_eyeStyle", "m_expression":
			var k := action.substr(2)
			if str(v) != "":
				idx[k] = str(v)
			_mark({"face": "w", "eyeStyle": "y", "expression": "x"}[k], str(v) != "")
			_apply()
		"model":
			Bridge.state["model"] = {"id": str(v)}
			_state_changed = true
			_apply()
		"skin", "eye", "hair", "outfit", "bottomCol":
			idx[action] = int(v)
			if {"skin": "s", "eye": "e", "hair": "h"}.has(action):
				_mark({"skin": "s", "eye": "e", "hair": "h"}[action], true)
			_apply()
		"style", "gender", "race", "eyeStyle", "expression", "face", "body", "tallness", "beard", "top", "bottom":
			idx[action] = str(v)
			if action == "gender":
				# kumis/jenggot hanya laki-laki, gaya kuncir dua hanya perempuan
				if str(v) == "FEMALE":
					idx["beard"] = "NONE"
				elif str(idx.get("style", "")) == "TWIN_TAILS":
					idx["style"] = "PONYTAIL"
				if str(v) != "FEMALE" and (str(idx.get("bottom", "")).contains("SKIRT") or str(idx.get("bottom", "")).contains("DRESS")):
					idx["bottom"] = "DEFAULT"
			_apply()
			_set_tab(tab)

func _save() -> void:
	_saving = true
	if _state_changed:
		Bridge.save_state()
	Bridge.report_event({"look_set": idx})
	var dir := str(Bridge.session.get("portraitDir", ""))
	if dir != "":
		var s2: Dictionary = Bridge.session.duplicate()
		s2["look"] = _look()
		s2["w3d"] = JSON.stringify(Bridge.state)
		var pb: Node = PortraitScript.new()
		add_child(pb)
		pb.call("run", s2, dir)
		while is_instance_valid(pb):
			await get_tree().process_frame
	Bridge.exit_world("")
