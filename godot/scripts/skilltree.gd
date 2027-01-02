extends RefCounted
## Isi tab SKILL: pohon skill per job. Empat kolom = Class 1-4, dua jalur skill aktif dan dua jalur pasif.
## Data dan aturan berasal dari launcher (sesi "tree", Kotlin SkillTree); di sini hanya gambar dan sentuhan.

const GOLD := Color(1.0, 0.82, 0.36)
const GREEN := Color(0.5, 1.0, 0.6)
const RED := Color(1.0, 0.55, 0.5)
const DIM := Color(1, 1, 1, 0.6)
const BLUE := Color(0.45, 0.85, 1.0)
const P_COL := {"ATK": Color("ff7a52"), "DEF": Color("6fb4ff"), "HP": Color("6ee07a"), "MP": Color("7c8cff"), "STR": Color("ff7043"), "AGI": Color("26c6da"),
	"VIT": Color("66bb6a"), "INT": Color("9575ff"), "DEX": Color("ffca28"), "LUK": Color("ec407a")}
const P_ICON := {"ATK": "eq_sword", "DEF": "eq_shield", "HP": "potion_hp", "MP": "potion_mp", "STR": "eq_axe", "AGI": "eq_boots", "VIT": "eq_plate", "INT": "eq_tome",
	"DEX": "eq_bow", "LUK": "eq_charm"}

var h: Control
var main: Node
var tab := 0
var sel := ""
var _hits: Array = []

func setup(hud: Control, m: Node) -> void:
	h = hud
	main = m

func data() -> Dictionary:
	var t = Bridge.session.get("tree", {})
	return t if t is Dictionary else {}

func points() -> int:
	return int(data().get("points", 0))

func _nodes() -> Array:
	var tabs: Array = data().get("tabs", [])
	if tabs.is_empty():
		return []
	tab = clampi(tab, 0, tabs.size() - 1)
	return tabs[tab]["nodes"]

## Tab yang terbuka adalah tab Hidden Class.
func _hid() -> bool:
	var tabs: Array = data().get("tabs", [])
	return tab < tabs.size() and bool(tabs[tab].get("hc", false))

func node(id: String) -> Dictionary:
	for n in _nodes():
		if str(n["id"]) == id:
			return n
	return {}

func _color(n: Dictionary) -> Color:
	if str(n["kind"]) == "PASSIVE":
		return P_COL.get(str(n["stat"]), GOLD)
	if str(n["kind"]) == "BASIC":
		return main.get("player").get("cdata")["col"]
	return main.get("player").call("_skill_col", n)

func _art(n: Dictionary) -> String:
	if str(n["kind"]) == "PASSIVE":
		return str(P_ICON.get(str(n["stat"]), "eq_charm")) + ("_g" if h._icon(str(P_ICON.get(str(n["stat"]), "")) + "_g") else "")
	if str(n["kind"]) == "BASIC":
		return str(h.BASIC_ICON.get(str(main.get("player").get("cls")), "crossed_swords")) + "_s"
	return h._skill_art(n)

func _cell(a: Rect2, n: Dictionary) -> Rect2:
	var cw := a.size.x / 4.0
	var rows := 4
	for q in _nodes():
		rows = maxi(rows, int(q["w"]) + 1)
	var ch := (a.size.y - 28.0) / rows
	return Rect2(a.position.x + (int(n["c"]) - 1) * cw + 4.0, a.position.y + 28.0 + int(n["w"]) * ch + 4.0, cw - 26.0, ch - 10.0)

## [a] = daerah pohon, [d] = panel rincian di kanan.
func draw(a: Rect2, d: Rect2) -> void:
	_hits.clear()
	var t := data()
	var tabs: Array = t.get("tabs", [])
	if tabs.is_empty():
		h._txt(a.position + Vector2(10, 40), Bridge.t("Data skill belum siap, buka lagi sebentar."), 14, DIM)
		return
	var nodes := _nodes()
	var x := a.position.x
	if tabs.size() > 1:
		for i in tabs.size():
			var r := Rect2(x, a.position.y - 40.0, 118.0, 34.0)
			h._pill(r, str(tabs[i]["name"]), i == tab)
			_hits.append([r, "tab", i])
			x += 126.0
	else:
		h._txt(Vector2(x, a.position.y - 16.0), Bridge.t("POHON SKILL") + " · " + str(tabs[0]["name"]), 16, GOLD)
	var pts := points()
	var rr := Rect2(a.end.x - 146.0, a.position.y - 40.0, 124.0, 34.0)
	h._pill(rr, Bridge.t("RESET"), false)
	_hits.append([rr, "reset", 0])
	var mul := float(Bridge.session.get("pointMul", 1.0))
	h._txt(Vector2(rr.position.x - 300.0, a.position.y - 16.0), "%s: %d%s" % [Bridge.t("Poin mahir"), pts, "  (Hidden Class x%s)" % str(snappedf(mul, 0.1)).trim_suffix(".0") if mul > 1.0 else ""], 18, GREEN if pts > 0 else DIM, HORIZONTAL_ALIGNMENT_RIGHT, 286)
	if bool(tabs[tab].get("hc", false)):
		var hd: Dictionary = h.Hidden.data()
		var on: bool = h.Hidden.sig_on()
		var y0 := a.position.y + a.size.y * 0.42
		h._round(h, Rect2(a.position.x + 4.0, y0, a.size.x - 30.0, 150.0), Color(0.07, 0.08, 0.16, 0.92), Color.html("#" + str(hd.get("col", "b388ff"))), 12, 1)
		h._txt(Vector2(a.position.x + 22.0, y0 + 32.0), "%s · %s" % [str(hd.get("name", "")), str(hd.get("epithet", ""))], 18, GOLD)
		h._txt(Vector2(a.position.x + 22.0, y0 + 60.0), str(hd.get("trait", "")), 15, Color.html("#" + str(hd.get("col", "b388ff"))).lightened(0.3))
		h.draw_multiline_string(ThemeDB.fallback_font, Vector2(a.position.x + 22.0, y0 + 82.0), str(hd.get("traitDesc", "")), HORIZONTAL_ALIGNMENT_LEFT, a.size.x - 70.0, 14, 2, Color(0.85, 0.9, 1.0))
		h._txt(Vector2(a.position.x + 22.0, y0 + 136.0), (Bridge.t("%s terpasang: semua skill aktif") if on else Bridge.t("Terkunci: pasang %s dulu")) % str(hd.get("weapon", "")), 14, GREEN if on else Color(1.0, 0.55, 0.45))
	# judul kolom
	var cw := a.size.x / 4.0
	var ranks: Array = tabs[tab].get("ranks", [])
	for i in ranks.size():
		var hr := Rect2(a.position.x + i * cw + 4.0, a.position.y, cw - 26.0, 23.0)
		h._round(h, hr, Color(0.10, 0.17, 0.30, 0.9), Color(0.5, 0.75, 1.0, 0.35), 7)
		h._txt(hr.position + Vector2(0, 17), "Class %d · %s" % [i + 1, ranks[i]], 13, Color(0.85, 0.94, 1.0), HORIZONTAL_ALIGNMENT_CENTER, hr.size.x)
	# garis penghubung dari simpul sebelumnya
	for n in nodes:
		if str(n.get("parent", "")) == "":
			continue
		for q in nodes:
			if int(q["w"]) == int(n["w"]) and int(q["c"]) == int(n["c"]) - 1:
				var r0 := _cell(a, q)
				var r1 := _cell(a, n)
				var ok := bool(n["open"]) and int(q["lv"]) >= 2
				var p0 := Vector2(r0.end.x, r0.get_center().y)
				var p1 := Vector2(r1.position.x, r1.get_center().y)
				h.draw_line(p0, p1, _color(n) if ok else Color(0.5, 0.6, 0.7, 0.4), 4.0 if ok else 2.0)
				h.draw_colored_polygon(PackedVector2Array([p1, p1 + Vector2(-8, -6), p1 + Vector2(-8, 6)]), _color(n) if ok else Color(0.5, 0.6, 0.7, 0.5))
	if node(sel).is_empty() and not nodes.is_empty():
		sel = str(nodes[0]["id"])
	for n in nodes:
		_draw_node(_cell(a, n), n)
	_draw_info(d, node(sel))

func _draw_node(r: Rect2, n: Dictionary) -> void:
	var col := _color(n)
	var lv := int(n["lv"])
	var open := bool(n["open"])
	var on := str(n["id"]) == sel
	var passive := str(n["kind"]) == "PASSIVE"
	var lit := open and lv > 0
	h._round(h, r, Color(col.r * 0.22 + 0.03, col.g * 0.22 + 0.04, col.b * 0.24 + 0.07, 0.95 if lit else 0.6), GOLD if on else Color(col.r, col.g, col.b, 0.85 if lit else 0.3), 14 if passive else 6, 3 if on else (2 if lit else 1))
	var iz := minf(r.size.y - 12.0, 58.0)
	var ic: Texture2D = h._icon(_art(n))
	if ic:
		h.draw_texture_rect(ic, Rect2(r.position.x + 7, r.get_center().y - iz * 0.5, iz, iz), false, Color(1, 1, 1) if lit else (Color(0.8, 0.8, 0.85, 0.85) if open else Color(0.45, 0.45, 0.5, 0.7)))
	var tx := r.position.x + iz + 15.0
	h._txt(Vector2(tx, r.position.y + r.size.y * 0.36), str(n["name"]), 14, Color.WHITE if open else Color(0.62, 0.65, 0.7), HORIZONTAL_ALIGNMENT_LEFT, r.end.x - tx - 6.0)
	# level: empat kotak kecil
	var y := r.position.y + r.size.y * 0.56
	for i in int(n["max"]):
		var b := Rect2(tx + i * 21.0, y, 17.0, 9.0)
		h.draw_rect(b, col if i < lv else Color(1, 1, 1, 0.10))
		h.draw_rect(b, Color(1, 1, 1, 0.35), false, 1.0)
	h._txt(Vector2(tx + int(n["max"]) * 21.0 + 4.0, y + 10.0), "%d/%d" % [lv, int(n["max"])], 12, Color(1, 1, 1, 0.8))
	if not open:
		h._txt(Vector2(tx, r.end.y - 6.0), Bridge.t("Terbuka di") + ((" LV %d" % int(n["need"])) if _hid() else (" Class %d" % int(n["c"]))), 11, Color(1, 0.8, 0.6, 0.8), HORIZONTAL_ALIGNMENT_LEFT, r.end.x - tx - 4.0)
	elif passive:
		h._txt(Vector2(tx, r.end.y - 6.0), Bridge.t("Pasif") + " · " + _passive(n, maxi(lv, 1)), 11, Color(col.lightened(0.35), 0.95 if lv > 0 else 0.6), HORIZONTAL_ALIGNMENT_LEFT, r.end.x - tx - 4.0)
	else:
		h._txt(Vector2(tx, r.end.y - 6.0), Bridge.t("Aktif"), 11, Color(1, 1, 1, 0.5))
	var us: int = h._slot_of(main.get("player"), str(n["id"]))
	if us > 0:
		h._round(h, Rect2(r.end.x - 38, r.end.y - 23, 33, 18), Color(0.95, 0.72, 0.22, 0.95), Color(0, 0, 0, 0), 7)
		h._txt(Vector2(r.end.x - 38, r.end.y - 9), "%d-%d" % [(us - 1) / 4 + 1, (us - 1) % 4 + 1], 12, Color(0.12, 0.07, 0.0), HORIZONTAL_ALIGNMENT_CENTER, 33)
	if str(n["block"]) == "NONE":
		var c := Vector2(r.end.x - 14, r.position.y + 14)
		h.draw_circle(c, 11, Color(0.16, 0.62, 0.30))
		h.draw_line(c - Vector2(6, 0), c + Vector2(6, 0), Color.WHITE, 2.6)
		h.draw_line(c - Vector2(0, 6), c + Vector2(0, 6), Color.WHITE, 2.6)
	_hits.append([r, "node", str(n["id"])])

func _passive(n: Dictionary, lv: int) -> String:
	var v := float(n["steps"][clampi(lv, 1, 4) - 1]["v"])
	return "%s +%d%%" % [n["stat"], int(round(v * 100.0))] if bool(n.get("pct", false)) else "%s +%d" % [n["stat"], int(round(v))]

static func _num(v: float) -> String:
	return str(int(round(v))) if absf(v - round(v)) < 0.05 else "%.1f" % v

## Baris tabel [judul, [nilai Lv 1..4]] untuk satu skill.
func _rows(n: Dictionary) -> Array:
	var st: Array = n["steps"]
	var out := []
	if str(n["kind"]) == "PASSIVE":
		out.append([str(n["stat"]), st.map(func(e): return ("+%d%%" % int(round(float(e["v"]) * 100.0))) if bool(n.get("pct", false)) else "+%d" % int(round(float(e["v"]))))])
		return out
	if float(st[0].get("mul", 0.0)) > 0.0:
		out.append([Bridge.t("Damage"), st.map(func(e): return "%d%%" % int(round(float(e["mul"]) * 100.0)))])
	if int(st[0].get("n", 0)) > 0:
		out.append([Bridge.t("Target"), st.map(func(e): return str(int(e["n"])))])
	elif float(st[0].get("r", 0.0)) > 0.0:
		out.append([Bridge.t("Area"), st.map(func(e): return _num(float(e["r"]) / 28.0) + " m")])
	elif float(st[0].get("area", 0.0)) > 0.0:
		out.append([Bridge.t("Area"), st.map(func(e): return "%d%%" % int(round(float(e["area"]) * 100.0)))])
	var eff := str(n.get("eff", "NONE"))
	if eff in ["STUN", "DASH_STUN", "SLOW"]:
		out.append([Bridge.t("Lambat" if eff == "SLOW" else "Pingsan"), st.map(func(e): return _num(float(e["ev"])) + " s")])
	elif eff in ["ATK_UP", "DEF_UP", "BLESS", "GUARD", "TAUNT_DEF", "HEAL", "LIFESTEAL", "POISON"]:
		var nm: String = {"ATK_UP": "ATK", "DEF_UP": "DEF", "BLESS": "ATK & DEF", "GUARD": "DEF", "TAUNT_DEF": "DEF", "HEAL": "HP", "LIFESTEAL": Bridge.t("Serap HP"), "POISON": Bridge.t("Racun")}[eff]
		out.append([nm, st.map(func(e): return "%s%d%%" % ["" if eff in ["LIFESTEAL", "POISON"] else "+", int(round(float(e["ev"]) * 100.0))])])
	if st[0].has("cd"):
		out.append(["CD", st.map(func(e): return _num(float(e["cd"])) + " s")])
		out.append(["MP", st.map(func(e): return str(int(e["mp"])))])
	return out

func _draw_info(d: Rect2, n: Dictionary) -> void:
	h._round(h, d, Color(0.04, 0.08, 0.15, 0.9), Color(0.5, 0.8, 1.0, 0.35), 12)
	if n.is_empty():
		return
	var col := _color(n)
	var lv := int(n["lv"])
	var ic: Texture2D = h._icon(_art(n))
	if ic:
		h.draw_texture_rect(ic, Rect2(d.position + Vector2(14, 14), Vector2(78, 78)), false)
	h._txt(d.position + Vector2(104, 42), str(n["name"]), 21, col.lightened(0.35), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 116)
	var kd: String = {"PASSIVE": "Skill pasif", "BASIC": "Skill dasar", "ACTIVE": "Skill aktif"}[str(n["kind"])]
	h._txt(d.position + Vector2(104, 68), "%s · %s · Lv %d/%d" % [Bridge.t(kd), "Hidden Class" if _hid() else "Class %d" % int(n["c"]), lv, int(n["max"])], 14, Color(1, 1, 1, 0.75), HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 116)
	var desc := str(n.get("desc", ""))
	if str(n["kind"]) == "PASSIVE":
		desc = Bridge.t("Menambah status bawaan karakter selamanya. Selalu aktif, tidak perlu dipasang.")
	h.draw_multiline_string(h._font, d.position + Vector2(16, 116), desc, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 32, h._fs(13), 3, Color(1, 1, 1, 0.85))
	if str(n["block"]) == "RANK" and not _hid() and _draw_advance(d, n):
		return
	# tabel level
	var rows := _rows(n)
	var y := d.position.y + 176.0
	var x0 := d.position.x + 16.0
	var lw := 104.0
	var cw := (d.size.x - 32.0 - lw) / 4.0
	for i in 4:
		var cr := Rect2(x0 + lw + i * cw + 2, y, cw - 4, 26.0 + rows.size() * 27.0)
		var cur := i + 1 == lv
		h._round(h, cr, Color(col.r * 0.4, col.g * 0.4, col.b * 0.4, 0.75) if cur else Color(1, 1, 1, 0.045), Color(GOLD, 0.9) if cur else (Color(GREEN, 0.6) if i == lv else Color(1, 1, 1, 0.08)), 7, 2 if cur else 1)
		h._txt(Vector2(cr.position.x, y + 18), "Lv %d" % (i + 1) if i < 3 else "MAX", 13, GOLD if cur else DIM, HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
		for k in rows.size():
			h._txt(Vector2(cr.position.x, y + 43 + k * 27.0), str(rows[k][1][i]), 14, Color.WHITE if i + 1 <= maxi(lv, 1) or i == lv else Color(1, 1, 1, 0.55), HORIZONTAL_ALIGNMENT_CENTER, cr.size.x)
	for k in rows.size():
		h._txt(Vector2(x0, y + 43 + k * 27.0), str(rows[k][0]), 14, Color(0.8, 0.9, 1.0), HORIZONTAL_ALIGNMENT_LEFT, lw)
	# syarat dan tombol
	var blk := str(n["block"])
	var by := d.end.y - 58.0
	var msg := ""
	match blk:
		"MAX": msg = Bridge.t("Level maksimal")
		"RANK": msg = (Bridge.t("Terbuka di") + " LV %d" % int(n["need"])) if _hid() else Bridge.t("Naik kelas dulu di Guru Kelas") + " (Class %d)" % int(n["c"])
		"LEVEL": msg = Bridge.t("Butuh karakter") + " LV %d" % int(n["need"])
		"PARENT": msg = Bridge.t("Butuh") + " %s Lv 2" % str(n["parent"])
		"POINTS": msg = Bridge.t("Poin mahir kurang") + " (%d)" % int(n["cost"])
	if str(n["kind"]) == "ACTIVE" and bool(n["open"]):
		h._txt(Vector2(d.position.x + 16, by - 14), Bridge.t("Ketuk slot di atas untuk memasang skill ini."), 13, BLUE, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 32)
	var br := Rect2(d.position.x + 16, by, d.size.x - 32, 44)
	h._pill(br, "%s  ·  %d %s" % [Bridge.t("NAIKKAN KE LV") + " %d" % (lv + 1), int(n["cost"]), Bridge.t("poin")] if blk == "NONE" else msg, blk == "NONE" and not Bridge.service_busy)
	_hits.append([br, "up", str(n["id"])])

## Skill terkunci karena tingkat kelas: tampilkan langkah naik kelas berikutnya dan tombol menuju masternya.
func _draw_advance(d: Rect2, _n: Dictionary) -> bool:
	var up = data()["tabs"][tab].get("up")
	if not (up is Dictionary):
		return false
	var x := d.position.x + 16.0
	var y := d.position.y + 176.0
	h._txt(Vector2(x, y), Bridge.t("CARA NAIK KE") + " CLASS %d" % int(up["rank"]), 16, GOLD)
	var city: String = load("res://scripts/areas.gd").display_name(str(up["city"]))
	var steps := [[Bridge.t("Pilih cabang job"), bool(up["branch"])], ["LV %d" % int(up["lv"]), bool(up["lvOk"])],
		[Bridge.t("Ujian 1: latihan berburu"), bool(up["t1"])], [Bridge.t("Ujian 2: kalahkan penjaga ujian"), bool(up["t2"])], ["%s Gold" % h._fmt_num(int(up["gold"])), bool(up["goldOk"])]]
	for i in steps.size():
		var ry := y + 16.0 + i * 31.0
		var ok: bool = steps[i][1]
		h._round(h, Rect2(x, ry, d.size.x - 32, 27), Color(0.1, 0.3, 0.16, 0.7) if ok else Color(1, 1, 1, 0.05), Color(GREEN, 0.5) if ok else Color(1, 1, 1, 0.14), 7)
		h._txt(Vector2(x + 10, ry + 19), ("✔  " if ok else "%d.  " % (i + 1)) + str(steps[i][0]), 14, GREEN if ok else Color.WHITE, HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 52)
	h.draw_multiline_string(h._font, Vector2(x, y + 200.0), Bridge.t("Semua dilakukan di %s, %s. Setelah itu pilih Naik kelas di sana.") % [str(up["master"]), city], HORIZONTAL_ALIGNMENT_LEFT, d.size.x - 32, h._fs(13), 3, Color(1, 1, 1, 0.85))
	var br := Rect2(x, d.end.y - 58.0, d.size.x - 32, 44)
	h._pill(br, Bridge.t("ANTAR KE") + " " + city, true)
	_hits.append([br, "goto", str(up["city"])])
	return true

func press(p: Vector2) -> bool:
	for e in _hits:
		if not (e[0] as Rect2).has_point(p):
			continue
		match str(e[1]):
			"tab":
				tab = int(e[2])
				sel = ""
				h._sel_skill = ""
			"node":
				sel = str(e[2])
				var n := node(sel)
				h._sel_skill = sel if str(n["kind"]) == "ACTIVE" and bool(n["open"]) else ""
			"up":
				if str(node(str(e[2])).get("block", "")) == "NONE":
					main.call("tree_cmd", "up", str(e[2]))
			"goto":
				h._close_window()
				main.call("go_master", str(e[2]))
			"reset":
				if int(data().get("spent", 0)) <= 0:
					h.toast(Bridge.t("Belum ada poin mahir yang dipakai"))
				else:
					h.bag_ask = {"text": "%s\n%s G" % [Bridge.t("Kembalikan semua poin mahir?"), h._fmt_num(int(data().get("reset", 0)))], "do": func(): main.call("tree_cmd", "reset", "")}
		return true
	return false

## Pohon contoh untuk uji di desktop / CI (aslinya dari Kotlin SkillTree).
static func demo() -> Dictionary:
	var act := [["BASIC", 1, 0, "Shield Rush II", "BASIC", 2], ["KN_BASH", 1, 1, "Shield Bash", "STUN", 3], ["KN_WALL", 2, 0, "Iron Wall", "DEF_UP", 1], ["KN_SMASH", 2, 1, "Ground Smash", "SLOW", 1],
		["KN_CHARGE", 3, 0, "Holy Charge", "DASH_STUN", 0], ["KN_ROAR", 3, 1, "Provoke Roar", "TAUNT_DEF", 0], ["KN_AEGIS", 4, 0, "Fortress Aegis", "GUARD", 0], ["KN_JUDGE", 4, 1, "Judgment Blade", "STUN", 0]]
	var pas := [["Shield Mastery", "DEF", 4], ["Iron Skin", "VIT", 1], ["Bulwark", "DEF", 0], ["Living Fortress", "HP", 0], ["Vitality", "HP", 0], ["Heavy Arms", "STR", 0], ["Holy Vow", "ATK", 0], ["Royal Guard Soul", "VIT", 0]]
	var dm := [1.0, 1.2, 1.4, 1.65]
	var nodes := []
	for e in act:
		var st := []
		for i in 4:
			var o := {"mul": 0.0 if e[4] in ["DEF_UP", "GUARD"] else 1.7 * dm[i], "n": [1, 1, 3, 5][i] if e[0] in ["KN_BASH", "KN_CHARGE"] else 0, "r": 160.0 * (1.0 + 0.1 * i) if e[0] in ["KN_SMASH", "KN_ROAR", "KN_JUDGE"] else 0.0}
			if e[0] != "BASIC":
				o.merge({"cd": 6.0 * (1.0 - 0.05 * i), "mp": 10 + i, "ev": (1.2 if "STUN" in str(e[4]) else 0.4) * (1.0 + 0.15 * i)})
			else:
				o["area"] = 1.0 + 0.1 * i
			st.append(o)
		nodes.append({"id": e[0], "c": e[1], "w": e[2], "name": e[3], "eff": e[4], "lv": e[5], "max": 4, "kind": "BASIC" if e[0] == "BASIC" else "ACTIVE", "col": "FFFFF59D" if e[2] == 0 else "FFA1887F", "icon": "aegis",
			"open": e[1] <= 2, "block": "NONE" if e[1] <= 2 else "RANK", "cost": 2, "need": 20, "parent": "x" if e[1] > 1 else "", "desc": "Hantaman perisai, musuh pingsan 1,2 detik.", "steps": st})
	for i in pas.size():
		var c := i % 4
		var pct: bool = pas[i][1] in ["ATK", "DEF", "HP", "MP"]
		nodes.append({"id": "P%d" % i, "c": c + 1, "w": 2 + i / 4, "name": pas[i][0], "stat": pas[i][1], "pct": pct, "lv": pas[i][2], "max": 4, "kind": "PASSIVE", "open": c < 2, "block": "MAX" if pas[i][2] == 4 else "POINTS" if c == 1 else "NONE" if c == 0 else "RANK",
			"cost": 2, "need": 20, "parent": "Shield Mastery" if c > 0 else "", "steps": range(1, 5).map(func(k): return {"v": (0.02 if pct else 3.0) * k * (c + 1)})})
	return {"points": 7, "spent": 12, "reset": 6000, "tabs": [{"id": "KNIGHT", "name": "Knight", "ranks": ["Knight", "Paladin", "Crusader", "Holy Lord"], "nodes": nodes}]}
