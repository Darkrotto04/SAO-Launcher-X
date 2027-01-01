extends RefCounted
## Sisi kanan jendela KARAKTER: pembagian poin statistik dengan pratinjau, dan perbandingan perlengkapan (dipakai lawan dipilih).
## Digambar di atas kanvas hud; angka selalu dari main.derive() supaya sama dengan status pemain.

const GOLD := Color(1.0, 0.82, 0.36)
const GREEN := Color(0.5, 1.0, 0.6)
const RED := Color(1.0, 0.55, 0.5)
const DIM := Color(1, 1, 1, 0.6)
const KEYS := ["STR", "AGI", "VIT", "INT", "DEX", "LUK"]
const INFO := {
	"STR": ["Kekuatan", "ATK +2 tiap poin", Color("ff7043")], "AGI": ["Kelincahan", "Menghindar, lari, DEF", Color("26c6da")],
	"VIT": ["Vitalitas", "HP +10 dan DEF +1", Color("66bb6a")], "INT": ["Kecerdasan", "MP +6", Color("9575ff")],
	"DEX": ["Ketangkasan", "Kritikal dan ATK +1", Color("ffca28")], "LUK": ["Keberuntungan", "Peluang drop", Color("ec407a")]}
const ROWS := [["atk", "ATK", Color(1.0, 0.6, 0.45)], ["def", "DEF", Color(0.6, 0.8, 1.0)], ["hp", "HP", Color(0.5, 1.0, 0.55)], ["mp", "MP", Color(0.5, 0.7, 1.0)],
	["crit", "Kritikal", Color(1.0, 0.85, 0.4)], ["dodge", "Menghindar", Color(0.5, 0.9, 0.9)], ["speed", "Kecepatan lari", Color(0.7, 1.0, 0.7)], ["drop", "Peluang drop", Color(1.0, 0.6, 0.8)]]
## Pembagian yang disarankan per kelas (perbandingan poin).
const ADVICE := {"KNIGHT": {"VIT": 3, "STR": 2}, "SWORDSMAN": {"STR": 3, "VIT": 1, "DEX": 1}, "ASSASSIN": {"STR": 2, "DEX": 2, "AGI": 1}, "ARCHER": {"STR": 2, "DEX": 2, "AGI": 1},
	"MAGE": {"INT": 4, "VIT": 1}, "CLERIC": {"INT": 3, "VIT": 2}}
const PER := 7

var h: Control       # hud
var main: Node
var add := {}        # poin yang belum disimpan
var pick := ""       # id perlengkapan yang dipilih untuk dibandingkan
var page := 0
var ask_reset := false
var _hits: Array = []
var _hold := {}      # tombol poin yang ditahan: {id, arg, at}

func setup(hud: Control, m: Node) -> void:
	h = hud
	main = m

func reset() -> void:
	add = {}
	pick = ""
	page = 0
	ask_reset = false
	_hold = {}

func points() -> int:
	return int(Bridge.session.get("points", 0))

func left() -> int:
	var n := points()
	for k in add:
		n -= int(add[k])
	return n

# ---------------------------------------------------------------- alat gambar

func _button(r: Rect2, label: String, id: String, arg: Variant, style := "ghost", on := true, size := 15) -> void:
	var bg := Color(0.10, 0.17, 0.28, 0.95)
	var ln := Color(0.6, 0.85, 1.0, 0.45)
	var fg := Color(1, 1, 1, 0.92)
	match style:
		"gold":
			bg = Color(0.96, 0.74, 0.26); ln = Color(1.0, 0.92, 0.65); fg = Color(0.12, 0.07, 0.0)
		"green":
			bg = Color(0.18, 0.55, 0.30); ln = Color(0.6, 1.0, 0.7, 0.8)
		"red":
			bg = Color(0.45, 0.16, 0.16); ln = Color(1.0, 0.6, 0.55, 0.7)
	if not on:
		bg.a = 0.35; ln.a = 0.18; fg = Color(1, 1, 1, 0.35)
	h._round(h, r, bg, ln, int(minf(12.0, r.size.y * 0.3)))
	h._txt(Vector2(r.position.x + 4, r.position.y + r.size.y * 0.5 + size * 0.38), label, size, fg, HORIZONTAL_ALIGNMENT_CENTER, r.size.x - 8)
	if on:
		_hits.append([r, id, arg])

func _fmt(k: String, v) -> String:
	if k in ["crit", "dodge", "drop"]:
		return "%.1f%%" % (float(v) * 100.0)
	if k == "speed":
		return "+%.1f%%" % (float(v) * 100.0)
	return h._fmt_num(int(v))

func _diff(k: String, d: float) -> String:
	if k in ["crit", "dodge", "drop", "speed"]:
		return "%+.1f%%" % (d * 100.0)
	return "%+d" % int(d)

# ---------------------------------------------------------------- gambar

func draw(area: Rect2, p: Node3D, slot: String) -> void:
	_hits.clear()
	if slot != "":
		_draw_compare(area, p, slot)
	else:
		_draw_stats(area, p)

func _draw_stats(a: Rect2, p: Node3D) -> void:
	var x := a.position.x
	var y := a.position.y
	h._txt(Vector2(x, y + 24), str(p.get("display")), 24, Color(1, 1, 1))
	h._txt(Vector2(x, y + 48), "Lv %d  ·  %s" % [int(p.get("level")), Bridge.job_name(p, true)], 15, Color(0.7, 0.9, 1.0))
	var nx := maxi(int(main.get("exp_next")), 1)
	var ef := clampf(float(main.get("exp_now")) / nx, 0.0, 1.0)
	h._bar(Rect2(x, y + 58, a.size.x, 9), ef, GOLD)
	h._txt(Vector2(x, y + 44), "EXP %s / %s  (%.1f%%)" % [h._fmt_num(int(main.get("exp_now"))), h._fmt_num(nx), ef * 100.0], 12, Color(1, 1, 1, 0.7), HORIZONTAL_ALIGNMENT_RIGHT, a.size.x)
	h._txt(Vector2(x, y + 22), h._fmt_num(int(main.get("gold"))) + " Gold", 16, GOLD, HORIZONTAL_ALIGNMENT_RIGHT, a.size.x)
	var eq: Dictionary = main.call("worn")
	var now: Dictionary = main.call("derive", eq)
	var nxt: Dictionary = main.call("derive", eq, add)
	var top := y + 82
	var bot := a.end.y - 62
	var lw := a.size.x * 0.55
	var rh := (bot - top) / 6.0
	var mx := 10.0
	for k in KEYS:
		mx = maxf(mx, float(nxt[k]))
	var mag := int(Bridge.session.get("magic", 0))
	for i in 6:
		var k: String = KEYS[i]
		var inf: Array = INFO[k]
		var r := Rect2(x, top + i * rh, lw, rh - 6)
		h._round(h, r, Color(0.06, 0.10, 0.18, 0.75), Color(inf[2].r, inf[2].g, inf[2].b, 0.35), 10)
		var c := r.position + Vector2(30, r.size.y * 0.5)
		h.draw_circle(c, 21, Color(inf[2].r * 0.35, inf[2].g * 0.35, inf[2].b * 0.35, 0.95))
		h.draw_arc(c, 21, 0, TAU, 32, inf[2], 2.0, true)
		h._txt(c + Vector2(-21, 5), k, 13, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, 42)
		h._txt(r.position + Vector2(62, r.size.y * 0.5 - 3), Bridge.t(inf[0]), 16, Color(1, 1, 1))
		var eff := Bridge.t(inf[1])
		if k == "INT" and mag > 0:
			eff = Bridge.t("MP +6, serangan sihir +%d") % mag
		h._txt(r.position + Vector2(62, r.size.y * 0.5 + 15), eff, 11, DIM)
		h.draw_rect(Rect2(r.position.x + 62, r.end.y - 5, 150, 3), Color(1, 1, 1, 0.08))
		h.draw_rect(Rect2(r.position.x + 62, r.end.y - 5, 150.0 * float(nxt[k]) / mx, 3), Color(inf[2].r, inf[2].g, inf[2].b, 0.8))
		var n := int(add.get(k, 0))
		h._txt(Vector2(r.end.x - 262, r.position.y + r.size.y * 0.5 + 8), str(nxt[k]), 21, GREEN if n > 0 else Color(1, 1, 1), HORIZONTAL_ALIGNMENT_RIGHT, 70)
		if n > 0:
			h._txt(Vector2(r.end.x - 186, r.position.y + r.size.y * 0.5 + 7), "+%d" % n, 14, GREEN)
		var bh := minf(44.0, r.size.y - 8)
		var by := r.position.y + (r.size.y - bh) * 0.5
		_button(Rect2(r.end.x - 142, by, 42, bh), "−", "sub", k, "ghost", n > 0, 22)
		_button(Rect2(r.end.x - 96, by, 42, bh), "+", "add", k, "gold" if left() > 0 else "ghost", left() > 0, 22)
		_button(Rect2(r.end.x - 50, by, 44, bh), "+5", "add5", k, "ghost", left() > 0, 15)
	# grafik enam atribut, lalu angka hasil di bawahnya
	var rx := x + lw + 16
	var rw := a.end.x - rx
	var gh := (bot - top) * 0.58
	h._round(h, Rect2(rx, top, rw, gh - 8), Color(0.05, 0.09, 0.17, 0.75), Color(0.6, 0.85, 1.0, 0.25), 12)
	_radar(Rect2(rx, top, rw, gh - 8), main.call("derive", {}), now, nxt, mx)
	var ry0 := top + gh
	var dh := (bot - ry0) / 4.0
	var cw := (rw - 8) * 0.5
	for i in ROWS.size():
		var row: Array = ROWS[i]
		var k2: String = row[0]
		var r2 := Rect2(rx + (i % 2) * (cw + 8), ry0 + (i / 2) * dh, cw, dh - 5)
		h.draw_rect(r2, Color(0.06, 0.10, 0.18, 0.6))
		h.draw_rect(Rect2(r2.position, Vector2(3, r2.size.y)), row[2])
		var ty := r2.position.y + r2.size.y * 0.5 + 6
		h._txt(Vector2(r2.position.x + 10, ty), Bridge.t(row[1]), 12, Color(1, 1, 1, 0.75))
		var d: float = float(nxt[k2]) - float(now[k2])
		var changed := absf(d) > 0.0001
		var val := _fmt(k2, nxt[k2])
		if changed:
			val += " (%s)" % _diff(k2, d)
		elif k2 in ["atk", "def"] and float(p.call("buff_sum", k2)) > 0.0:
			val += " (+%d%%)" % roundi(float(p.call("buff_sum", k2)) * 100.0)
		h._txt(Vector2(r2.position.x, ty + 1), val, 15, GREEN if changed else Color(1, 1, 1), HORIZONTAL_ALIGNMENT_RIGHT, cw - 8)
	# baris aksi
	var ay := a.end.y - 50
	if ask_reset:
		var cost := int(Bridge.session.get("resetCost", 0))
		h._txt(Vector2(x, ay + 28), Bridge.t("Kembalikan semua poin? Biaya %s Gold") % h._fmt_num(cost), 15, GOLD, HORIZONTAL_ALIGNMENT_LEFT, a.size.x - 260)
		_button(Rect2(a.end.x - 244, ay, 116, 44), Bridge.t("BATAL"), "reset_no", null)
		_button(Rect2(a.end.x - 120, ay, 120, 44), Bridge.t("YA"), "reset_yes", null, "red", int(main.get("gold")) >= cost)
		return
	var lf := left()
	h._txt(Vector2(x, ay + 18), Bridge.t("Poin tersisa"), 12, DIM)
	h._txt(Vector2(x, ay + 43), str(lf), 24, GOLD if lf > 0 else Color(1, 1, 1, 0.6))
	var bw := (a.size.x - 110 - 4 * 8) / 5.0
	var bx := x + 110
	var dirty := not add.is_empty()
	_button(Rect2(bx, ay, bw, 44), Bridge.t("SARAN"), "advice", null, "ghost", lf > 0)
	_button(Rect2(bx + (bw + 8), ay, bw, 44), Bridge.t("BATAL"), "clear", null, "ghost", dirty)
	_button(Rect2(bx + (bw + 8) * 2, ay, bw, 44), Bridge.t("SIMPAN POIN"), "save", null, "green", dirty)
	_button(Rect2(bx + (bw + 8) * 3, ay, bw, 44), Bridge.t("RESET POIN"), "reset", null, "ghost", int(Bridge.session.get("pointsUsed", 0)) > 0 and not dirty)
	_button(Rect2(bx + (bw + 8) * 4, ay, bw, 44), "OPTIMIZE ▲%d" % upgrades() if upgrades() > 0 else "OPTIMIZE", "opt", null, "gold", upgrades() > 0)

## Barang di tas lebih baik daripada yang dipakai di slotnya (penanda ▲ di kotak TAS).
func bag_up(e: Dictionary) -> bool:
	if not e.has("g") or bool(e.get("worn", false)) or not bool(e.get("usable", true)):
		return false
	var sl := _slot_for(e["g"])
	return int(e["g"].get("score", 0)) > int((h._gear_def(str((main.call("worn") as Dictionary).get(sl, ""))) as Dictionary).get("score", 0)) and not (sl == "SHIELD" and main.call("two_handed"))

## Nilai kekuatan gabungan untuk perbandingan cepat.
func power(v: Dictionary) -> int:
	return int(float(v["atk"]) * 2.0 + float(v["def"]) * 1.6 + float(v["hp"]) * 0.12 + float(v["mp"]) * 0.06 + float(v["crit"]) * 400.0 + float(v["dodge"]) * 300.0)

## Grafik radar: biru = atribut dasar, emas = dengan perlengkapan, hijau = setelah poin dibagikan.
func _radar(r: Rect2, bare: Dictionary, now: Dictionary, nxt: Dictionary, mx: float) -> void:
	var c := r.get_center() + Vector2(0, 8)
	var rad := minf(r.size.y * 0.5 - 34.0, r.size.x * 0.5 - 74.0)
	var at := func(i: int, t: float) -> Vector2:
		var an := -PI * 0.5 + i * TAU / 6.0
		return c + Vector2(cos(an), sin(an)) * rad * t
	# akar (pangkat 0,6) supaya atribut kecil tetap terlihat di samping atribut utama
	var len := func(v: float) -> float: return maxf(0.06, pow(clampf(v / mx, 0.0, 1.0), 0.6))
	for ring in 4:
		var pts := PackedVector2Array()
		for i in 7:
			pts.append(at.call(i % 6, (ring + 1) / 4.0))
		if ring == 3:
			h.draw_colored_polygon(pts.slice(0, 6), Color(0.10, 0.18, 0.32, 0.55))
		h.draw_polyline(pts, Color(0.6, 0.85, 1.0, 0.45 if ring == 3 else 0.16), 1.6 if ring == 3 else 1.0, true)
	for i in 6:
		h.draw_line(c, at.call(i, 1.0), Color(0.6, 0.85, 1.0, 0.16), 1.0, true)
	var shape := func(v: Dictionary, col: Color, fill: float) -> void:
		var pts := PackedVector2Array()
		for i in 6:
			pts.append(at.call(i, len.call(float(v[KEYS[i]]))))
		h.draw_colored_polygon(pts, Color(col, fill))
		pts.append(pts[0])
		h.draw_polyline(pts, col, 2.0, true)
	if not add.is_empty():
		shape.call(nxt, GREEN, 0.18)
	shape.call(now, GOLD, 0.26)
	shape.call(bare, Color(0.35, 0.70, 1.0), 0.30)
	for i in 6:
		var k: String = KEYS[i]
		var col: Color = INFO[k][2]
		h.draw_circle(at.call(i, len.call(float(nxt[k]))), 4.0, col)
		var q: Vector2 = at.call(i, 1.0)
		var al := HORIZONTAL_ALIGNMENT_CENTER if i in [0, 3] else HORIZONTAL_ALIGNMENT_LEFT if i < 3 else HORIZONTAL_ALIGNMENT_RIGHT
		var bx := q.x - 60.0 if i in [0, 3] else q.x + 9.0 if i < 3 else q.x - 129.0
		var by := q.y - 9.0 if i == 0 else q.y + 20.0 if i == 3 else q.y + 5.0
		h._txt(Vector2(bx, by), "%s %d" % [k, int(nxt[k])], 14, col.lightened(0.25), al, 120)
	h._txt(Vector2(r.position.x + 12, r.position.y + 20), Bridge.t("KEKUATAN"), 10, DIM)
	h._txt(Vector2(r.position.x + 12, r.position.y + 42), h._fmt_num(power(nxt)), 20, GOLD)
	h.draw_rect(Rect2(r.position.x + 12, r.end.y - 30, 10, 4), Color(0.35, 0.70, 1.0))
	h._txt(Vector2(r.position.x + 26, r.end.y - 24), Bridge.t("Dasar"), 10, DIM)
	h.draw_rect(Rect2(r.position.x + 12, r.end.y - 15, 10, 4), GOLD)
	h._txt(Vector2(r.position.x + 26, r.end.y - 9), Bridge.t("+ perlengkapan"), 10, DIM)

## Slot yang akan diisi [g] bila dipakai: cincin mengisi tempat kosong dulu.
func _slot_for(g: Dictionary) -> String:
	var sl := str(g.get("slot", ""))
	var eq: Dictionary = main.call("worn")
	if sl == "RING" and str(eq.get("RING", "")) != "" and str(eq.get("RING2", "")) == "":
		return "RING2"
	return sl

## Panel keterangan barang di TAS: deskripsi, status, dan (bila belum dipakai) selisihnya dengan yang sedang dipakai.
func item_card(r: Rect2, g: Dictionary, worn_slot: String) -> void:
	var x := r.position.x + 14
	var w := r.size.x - 28
	var y := r.position.y
	var eq: Dictionary = main.call("worn")
	var slot := worn_slot if worn_slot != "" else _slot_for(g)
	var cur: Dictionary = h._gear_def(str(eq.get(slot, ""))) if worn_slot == "" else {}
	var desc := str(g.get("desc", ""))
	if desc != "":
		var fs: int = h._fs(12)
		h.draw_multiline_string(h._font, Vector2(x, y + 12), desc, HORIZONTAL_ALIGNMENT_LEFT, w, fs, 4, Color(0.80, 0.88, 0.98, 0.85))
		y += minf(4.0, ceilf(h._font.get_multiline_string_size(desc, HORIZONTAL_ALIGNMENT_LEFT, w, fs).y / (h._font.get_height(fs)))) * h._font.get_height(fs) + 8
	var half := 2 if slot == "SHIELD" and str(g.get("slot", "")) == "WEAPON" else 1
	var chalf := 2 if slot == "SHIELD" and str(cur.get("slot", "")) == "WEAPON" else 1
	var rows := []
	for k in ["atk", "def"] + KEYS:
		var va := _raw_stat(cur, k) / chalf
		var vb := _raw_stat(g, k) / half
		if va != 0 or vb != 0:
			rows.append([k.to_upper(), va, vb, INFO[k][2] if k in KEYS else Color(1.0, 0.6, 0.45) if k == "atk" else Color(0.6, 0.8, 1.0)])
	h._txt(Vector2(x, y + 14), Bridge.t("STATUS BARANG"), 11, GOLD)
	if worn_slot == "":
		var vs := Bridge.t("slot ini masih kosong") if cur.is_empty() else Bridge.t("dibanding") + " " + str(cur.get("name", ""))
		h._txt(Vector2(x + 110, y + 14), vs, 11, h.RARITY_COL.get(str(cur.get("rarity", "")), DIM), HORIZONTAL_ALIGNMENT_RIGHT, w - 110)
	else:
		h._txt(Vector2(x + 110, y + 14), Bridge.t("SEDANG DIPAKAI"), 11, GREEN, HORIZONTAL_ALIGNMENT_RIGHT, w - 110)
	y += 20
	var e2 := eq.duplicate()
	var tot := []
	if worn_slot == "":
		e2[slot] = str(g["id"])
		if slot == "WEAPON" and (int(g.get("hands", 0)) == 2 or str(eq.get("SHIELD", "")) == str(g["id"])):
			e2.erase("SHIELD")
	else:
		e2.erase(slot)
	var n1: Dictionary = main.call("derive", eq)
	var n2: Dictionary = main.call("derive", e2)
	if worn_slot == "":
		for rr in ROWS:
			if absf(float(n2[rr[0]]) - float(n1[rr[0]])) > 0.0005:
				tot.append([Bridge.t(rr[1]), _diff(rr[0], float(n2[rr[0]]) - float(n1[rr[0]])), float(n2[rr[0]]) > float(n1[rr[0]])])
	var left := r.end.y - y
	var need := rows.size() + (tot.size() + 1) / 2 + (1 if not tot.is_empty() else 0)
	var st := clampf(left / maxf(need, 1.0), 15.0, 25.0)
	for q in rows:
		h.draw_rect(Rect2(x, y + 1, w, st - 3), Color(1, 1, 1, 0.04))
		h.draw_rect(Rect2(x, y + 1, 3, st - 3), q[3])
		var ty := y + st * 0.5 + 5
		h._txt(Vector2(x + 12, ty), q[0], 13, Color(1, 1, 1, 0.8))
		var dv := int(q[2]) - int(q[1])
		var cmp := worn_slot == "" and dv != 0
		h._txt(Vector2(x, ty), "+%d" % int(q[2]), 15, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_RIGHT, w - (78 if worn_slot == "" else 12))
		if worn_slot == "":
			h._txt(Vector2(x, ty), ("▲ +%d" % dv if dv > 0 else "▼ −%d" % -dv) if cmp else "=", 13, GREEN if dv > 0 else RED if dv < 0 else DIM, HORIZONTAL_ALIGNMENT_RIGHT, w - 8)
		y += st
	if not tot.is_empty() and y + st * 1.5 < r.end.y:
		h._txt(Vector2(x, y + 14), Bridge.t("JIKA DIPAKAI"), 11, GOLD)
		var dp := power(n2) - power(n1)
		h._txt(Vector2(x, y + 14), Bridge.t("KEKUATAN") + " %+d" % dp, 12, GREEN if dp > 0 else RED if dp < 0 else DIM, HORIZONTAL_ALIGNMENT_RIGHT, w - 4)
		y += 20
		for i in tot.size():
			var cx := x + (i % 2) * (w * 0.5 + 4)
			var ty2 := y + (i / 2) * 19.0 + 13
			if ty2 > r.end.y:
				break
			h._txt(Vector2(cx, ty2), tot[i][0], 12, DIM)
			h._txt(Vector2(cx, ty2), tot[i][1], 13, GREEN if tot[i][2] else RED, HORIZONTAL_ALIGNMENT_RIGHT, w * 0.5 - 8)

## Banyaknya slot yang punya barang lebih baik di tas.
func upgrades() -> int:
	var n := 0
	for sl in Bridge.SLOTS:
		if better(sl):
			n += 1
	return n

func better(slot: String) -> bool:
	if slot == "WINGS":
		return false
	var b: Dictionary = main.call("best_left") if slot == "SHIELD" else main.call("best_gear", slot)
	return not b.is_empty() and str(b.get("id", "")) != str((main.call("worn") as Dictionary).get(slot, ""))

func items(slot: String) -> Array:
	var cur := str((main.call("worn") as Dictionary).get(slot, ""))
	var out := []
	for g in Bridge.session.get("gear", []):
		if g is Dictionary and (str(g.get("slot", "")) == ("RING" if slot == "RING2" else slot) and (not slot in ["RING", "RING2"] or str(g["id"]) != str((main.call("worn") as Dictionary).get("RING2" if slot == "RING" else "RING", ""))) or slot == "SHIELD" and str(g.get("slot", "")) == "WEAPON" and (str(g["id"]) == cur or main.call("left_block", g) == "")):
			out.append(g)
	out.sort_custom(func(m: Dictionary, n: Dictionary) -> bool:
		var cm := str(m.get("id", "")) == cur
		var cn := str(n.get("id", "")) == cur
		if cm != cn: return cm
		var um := bool(m.get("usable", true))
		var un := bool(n.get("usable", true))
		if um != un: return um
		return _score(m, slot) > _score(n, slot))
	return out

## Tangan kiri terkunci karena pedang besar: jelaskan dan tawarkan jalan keluar.
func _draw_locked(r: Rect2, icon := "eq_greatsword_g", t1 := "Pedang besar dipegang dua tangan: tangan kiri kosong", t2 := "Pakai senjata satu tangan untuk membuka slot ini.") -> void:
	h._round(h, r, Color(0.05, 0.09, 0.16, 0.85), Color(0.6, 0.85, 1.0, 0.3), 12)
	var c := r.get_center() - Vector2(0, 60)
	var ic: Texture2D = h._icon(icon)
	if ic:
		h.draw_texture_rect(ic, Rect2(c - Vector2(48, 48), Vector2(96, 96)), false)
	h._txt(Vector2(r.position.x + 20, c.y + 84), Bridge.t(t1), 17, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, r.size.x - 40)
	h._txt(Vector2(r.position.x + 20, c.y + 110), Bridge.t(t2), 14, DIM, HORIZONTAL_ALIGNMENT_CENTER, r.size.x - 40)

func _score(g: Dictionary, slot: String) -> int:
	return main.call("slot_score", g, slot)

func _stat(g: Dictionary, k: String) -> int:
	return _raw_stat(g, k) / (2 if h._pick_slot == "SHIELD" and str(g.get("slot", "")) == "WEAPON" else 1)

func _raw_stat(g: Dictionary, k: String) -> int:
	if k in ["atk", "def"]:
		return int(g.get(k, 0))
	var st = g.get("st", {})
	return int(st.get(k, 0)) if st is Dictionary else 0

func _draw_compare(a: Rect2, p: Node3D, slot: String) -> void:
	var x := a.position.x
	var y := a.position.y
	h._txt(Vector2(x, y + 28), Bridge.slot_name(slot).to_upper(), 20, GOLD)
	_button(Rect2(a.end.x - 120, y, 120, 40), Bridge.t("KEMBALI"), "back", null)
	_button(Rect2(a.end.x - 290, y, 162, 40), "OPTIMIZE ▲%d" % upgrades() if upgrades() > 0 else "OPTIMIZE", "opt", null, "gold", upgrades() > 0)
	var eq: Dictionary = main.call("worn")
	var cur := str(eq.get(slot, ""))
	var top := y + 52
	if slot == "WINGS":
		_draw_locked(Rect2(x, top, a.size.x, a.end.y - top), "eq_wing_g", "Sayap terbuka di God Tier", "Selesaikan misi utama Floor 7 di LV 200.")
		return
	if slot == "SHIELD" and main.call("two_handed"):
		_draw_locked(Rect2(x, top, a.size.x, a.end.y - top))
		return
	var list := items(slot)
	if list.is_empty():
		h._txt(Vector2(x, top + 40), Bridge.t("Belum punya perlengkapan untuk slot ini."), 15, DIM)
		return
	var cg := {}
	for g in list:
		if str(g["id"]) == cur:
			cg = g
	# pilihan awal: barang terbaik, atau yang dipakai
	var sel := {}
	for g in list:
		if str(g["id"]) == pick:
			sel = g
	if sel.is_empty():
		var b: Dictionary = main.call("best_left") if slot == "SHIELD" else main.call("best_gear", slot)
		sel = b if not b.is_empty() else list[0]
		pick = str(sel["id"])
	var lw := a.size.x * 0.44
	var pages := int(ceil(list.size() / float(PER)))
	page = clampi(page, 0, pages - 1)
	var rh := (a.end.y - top - (46.0 if pages > 1 else 0.0)) / PER
	for i in PER:
		var gi := page * PER + i
		if gi >= list.size():
			break
		var g: Dictionary = list[gi]
		var r := Rect2(x, top + i * rh, lw, rh - 6)
		var rc: Color = h.RARITY_COL.get(str(g.get("rarity", "COMMON")), Color(1, 1, 1))
		var on := str(g["id"]) == pick
		var ok := bool(g.get("usable", true))
		h._round(h, r, Color(rc.r * 0.22 + 0.03, rc.g * 0.22 + 0.05, rc.b * 0.24 + 0.08, 0.9 if on else 0.55), Color(rc.r, rc.g, rc.b, 0.95 if on else 0.35), 10, 2 if on else 1)
		var ic: Texture2D = h.gear_tex(g)
		var iz := minf(44.0, r.size.y - 8)
		if ic:
			h.draw_texture_rect(ic, Rect2(r.position.x + 6, r.position.y + (r.size.y - iz) * 0.5, iz, iz), false, Color(h.gear_tint(g), 1.0 if ok else 0.35))
		h._txt(r.position + Vector2(iz + 14, r.size.y * 0.5 - 3), str(g.get("name", "")), 15, rc if ok else Color(0.6, 0.6, 0.6), HORIZONTAL_ALIGNMENT_LEFT, r.size.x - iz - 100)
		h._txt(r.position + Vector2(iz + 14, r.size.y * 0.5 + 15), "Lv%d%s%s" % [int(g.get("lv", 1)), "  ATK %d" % int(g["atk"]) if int(g.get("atk", 0)) > 0 else "", "  DEF %d" % int(g["def"]) if int(g.get("def", 0)) > 0 else ""], 11, DIM)
		var tag := ""
		var tc := DIM
		if str(g["id"]) == cur:
			tag = Bridge.t("DIPAKAI"); tc = GREEN
		elif not ok:
			tag = "✕"; tc = RED
		else:
			var ds := _score(g, slot) - _score(cg, slot)
			tag = "▲ %d" % ds if ds > 0 else ("▼ %d" % -ds if ds < 0 else "=")
			tc = GREEN if ds > 0 else (RED if ds < 0 else DIM)
		h._txt(Vector2(r.end.x - 90, r.position.y + r.size.y * 0.5 + 5), tag, 13, tc, HORIZONTAL_ALIGNMENT_RIGHT, 80)
		_hits.append([r, "pick", str(g["id"])])
	if pages > 1:
		_button(Rect2(x, a.end.y - 40, 80, 38), "‹", "page", -1, "ghost", page > 0, 22)
		_button(Rect2(x + lw - 80, a.end.y - 40, 80, 38), "›", "page", 1, "ghost", page < pages - 1, 22)
		h._txt(Vector2(x + 80, a.end.y - 14), "%d / %d" % [page + 1, pages], 14, DIM, HORIZONTAL_ALIGNMENT_CENTER, lw - 160)
	# --- kartu perbandingan
	var rx := x + lw + 16
	var rw := a.end.x - rx
	h._round(h, Rect2(rx, top, rw, a.end.y - top), Color(0.05, 0.09, 0.16, 0.85), Color(0.6, 0.85, 1.0, 0.3), 12)
	var same := str(sel["id"]) == cur
	var c1 := rx + rw * 0.36
	var cw := rw * 0.25
	var c2 := c1 + cw
	var c3 := c2 + cw
	var hy := top + 24
	h._txt(Vector2(rx + 14, hy), Bridge.t("PERBANDINGAN"), 13, GOLD)
	h._txt(Vector2(c1, hy), Bridge.t("DIPAKAI"), 12, DIM, HORIZONTAL_ALIGNMENT_CENTER, cw)
	h._txt(Vector2(c2, hy), Bridge.t("DIPILIH"), 12, DIM, HORIZONTAL_ALIGNMENT_CENTER, cw)
	var col := func(g: Dictionary) -> Color:
		return h.RARITY_COL.get(str(g.get("rarity", "COMMON")), Color(1, 1, 1))
	h._txt(Vector2(c1 + 2, hy + 21), str(cg.get("name", "")) if not cg.is_empty() else "—", 11, col.call(cg), HORIZONTAL_ALIGNMENT_CENTER, cw - 4)
	h._txt(Vector2(c2 + 2, hy + 21), str(sel.get("name", "")), 11, col.call(sel), HORIZONTAL_ALIGNMENT_CENTER, cw - 4)
	var rows := []
	for k in ["atk", "def"] + KEYS:
		var va := _stat(cg, k)
		var vb := _stat(sel, k)
		if va != 0 or vb != 0:
			rows.append([k.to_upper(), str(va), str(vb), vb - va, ""])
	var e2 := eq.duplicate()
	e2[slot] = str(sel["id"])
	if slot == "WEAPON" and (int(sel.get("hands", 0)) == 2 or str(eq.get("SHIELD", "")) == str(sel["id"])):
		e2.erase("SHIELD")
	var n1: Dictionary = main.call("derive", eq)
	var n2: Dictionary = main.call("derive", e2)
	var tot := []
	for rr in ROWS:
		tot.append([Bridge.t(rr[1]), _fmt(rr[0], n1[rr[0]]), _fmt(rr[0], n2[rr[0]]), float(n2[rr[0]]) - float(n1[rr[0]]), rr[0]])
	var ry := hy + 34
	var foot := a.end.y - 62
	var step := minf(27.0, (foot - ry - 28.0) / float(rows.size() + tot.size()))
	for part in [rows, tot]:
		if part == tot:
			h.draw_line(Vector2(rx + 12, ry + 4), Vector2(rx + rw - 12, ry + 4), Color(1, 1, 1, 0.15))
			h._txt(Vector2(rx + 14, ry + 21), Bridge.t("STATUS KARAKTER"), 11, GOLD)
			ry += 26
		for q in part:
			var ty: float = ry + step * 0.5 + 6
			var dv := float(q[3])
			var ch := absf(dv) > 0.0001 and not same
			h._txt(Vector2(rx + 14, ty), q[0], 13, Color(1, 1, 1, 0.75))
			h._txt(Vector2(c1, ty), q[1], 14, Color(1, 1, 1, 0.8), HORIZONTAL_ALIGNMENT_CENTER, cw)
			h._txt(Vector2(c2, ty), q[2], 14, (GREEN if dv > 0 else RED) if ch else Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, cw)
			if ch:
				h._txt(Vector2(c3 - 6, ty), ("%+d" % int(dv)) if q[4] == "" else _diff(q[4], dv), 13, GREEN if dv > 0 else RED, HORIZONTAL_ALIGNMENT_RIGHT, rx + rw - c3 - 6)
			ry += step
	var by := a.end.y - 54
	if not bool(sel.get("usable", true)):
		var why: String = Bridge.t("Khusus") + ": " + str(sel["job"]) if str(sel.get("job", "")) != "" else Bridge.t("Butuh LV %d") % int(sel.get("lv", 1))
		h._txt(Vector2(rx + 14, by + 28), why, 14, RED, HORIZONTAL_ALIGNMENT_CENTER, rw - 28)
	elif same:
		_button(Rect2(rx + 12, by, rw - 24, 42), Bridge.t("LEPAS"), "off", slot, "red")
	else:
		_button(Rect2(rx + 12, by, rw - 24, 42), Bridge.t("PAKAI"), "wear", str(sel["id"]), "gold")

# ---------------------------------------------------------------- sentuhan

## True bila sentuhan mengenai salah satu tombol di sisi kanan.
func press(p: Vector2) -> bool:
	for i in range(_hits.size() - 1, -1, -1):
		if (_hits[i][0] as Rect2).has_point(p):
			var id: String = _hits[i][1]
			_act(id, _hits[i][2])
			if id in ["add", "sub"]:
				_hold = {"id": id, "arg": _hits[i][2], "at": Time.get_ticks_msec() + 420}
			return true
	return false

func release() -> void:
	_hold = {}

## Tombol poin yang ditahan mengulang sendiri.
func tick() -> void:
	if not _hold.is_empty() and Time.get_ticks_msec() >= int(_hold["at"]):
		_act(_hold["id"], _hold["arg"])
		_hold["at"] = Time.get_ticks_msec() + 70

func _give(k: String, n: int) -> void:
	n = mini(n, left())
	if n > 0:
		add[k] = int(add.get(k, 0)) + n

func _act(id: String, arg: Variant) -> void:
	match id:
		"add": _give(arg, 1)
		"add5": _give(arg, 5)
		"sub":
			var n := int(add.get(arg, 0)) - 1
			if n > 0:
				add[arg] = n
			else:
				add.erase(arg)
		"clear": add = {}
		"advice":
			var w: Dictionary = ADVICE.get(str(main.get("player").get("cls")), {"STR": 1, "VIT": 1})
			while left() > 0:
				for k in w:
					_give(k, int(w[k]))
		"save":
			main.call("allocate_stats", add.duplicate())
			add = {}
		"reset": ask_reset = true
		"reset_no": ask_reset = false
		"reset_yes":
			ask_reset = false
			main.call("reset_stats")
		"opt":
			main.call("optimize_gear")
			pick = ""
		"back":
			h._pick_slot = ""
			pick = ""
		"pick": pick = arg
		"page": page += int(arg)
		"wear": main.call("equip_item", arg, h._pick_slot)
		"off": main.call("unequip_slot", arg)
