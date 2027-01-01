extends "res://scripts/desk.gd"
## Bengkel: enhance, lebur, tempa (pandai besi), masak, dan toko pribadi.
## Kerangka, daftar, dan alat gambarnya dari desk.gd; perhitungannya di WorkDesk.kt.

const ORANGE := Color(1.0, 0.72, 0.42)
const SLOT_CATS := [["all", "Semua"], ["WEAPON", "Senjata"], ["ARMOR", "Zirah"], ["HEAD", "Helm"], ["SHIELD", "Perisai"], ["PAULDRON", "Bahu"], ["GLOVES", "Tangan"], ["BOOTS", "Sepatu"]]

var stone := "ruby"
var stones := 1
var price := 1
var tier := 0
var _fx := {}              # {"at", "win"} kilatan hasil

func _init() -> void:
	panel_id = "work"

func open(m: String, s := "") -> void:
	super.open(m, s)
	multi = m == "MELT"
	tab = m
	price = 1
	_fx = {}

func send(op: String, args := {}) -> void:
	if mode == "CRAFT" and not args.has("tier"):
		args = args.duplicate()
		args["tier"] = tier
	super.send(op, args)

func apply(r: Dictionary, toast := "") -> void:
	var op := str(r.get("op", ""))
	super.apply(r, toast)
	if str(r.get("mode", "")) != mode:
		return
	if r.has("tier"):
		tier = int(r["tier"])
	if op == "melt" and bool(r.get("ok", false)):
		lmarks.clear()
	if r.get("result") is Dictionary:
		_fx = {"at": Time.get_ticks_msec(), "win": bool(r["result"]["win"])}
		Bridge.vibrate(60 if bool(r["result"]["win"]) else 25)
	elif r.get("made") is Dictionary:
		_fx = {"at": Time.get_ticks_msec(), "win": true, "made": r["made"]}
		Bridge.vibrate(40)
	if sel.is_empty() and mode in ["ENHANCE", "CRAFT", "COOK"] and not _rows().is_empty():
		_pick(_rows()[0], "L")

func _tabs() -> Array:
	return [["ENHANCE", "ENHANCE"], ["MELT", "LEBUR"], ["CRAFT", "TEMPA"]] if mode in ["ENHANCE", "MELT", "CRAFT"] else []

func _rows() -> Array:
	match mode:
		"ENHANCE": return (d.get("gear", []) as Array).filter(func(e): return bool(e.get("can", false)) and (cat == "all" or str(e.get("slot", "")) == cat))
		"MELT": return (d.get("gear", []) as Array).filter(func(e): return int(e.get("melt", 0)) > 0 and not bool(e.get("worn", false)) and (cat == "all" or str(e.get("slot", "")) == cat))
		"CRAFT": return (d.get("recipes", []) as Array) + (d.get("stones", []) as Array)
		"COOK": return d.get("recipes", [])
		"STALL":
			var l: Array = d.get("items", [])
			for i in l.size():
				l[i]["i"] = i
			return l
	return []

func _cats() -> Array:
	return []

func _has_bag() -> bool:
	return mode == "STALL"

func _can_multi() -> bool:
	return false

func _left_w() -> float:
	return _frame().size.x * 0.57

func _left_rect() -> Rect2:
	var f := _frame()
	return Rect2(f.position.x + 14, f.position.y + HEAD_H, _left_w() - 28, f.size.y - HEAD_H - (BAR_H + 8.0 if mode == "STALL" else 14.0))

func _left_top() -> float:
	return {"ENHANCE": 48.0, "MELT": 92.0, "CRAFT": 92.0, "COOK": 48.0}.get(mode, 48.0)

func _have(id: String) -> int:
	return int(Bridge.bag.get(id, {}).get("n", 0))

func _skill(k: String) -> Dictionary:
	return (d.get("work", {}) as Dictionary).get(k, {"lv": 1, "exp": 0, "next": 1})

## Berapa kali resep bisa dibuat dengan isi tas.
func _times(e: Dictionary) -> int:
	var n := 99
	for q in e.get("need", []):
		n = mini(n, _have(str(q["id"])) / maxi(1, int(q["n"])))
	return n

func _max_qty() -> int:
	if mode == "COOK" or (mode == "CRAFT" and str(sel.get("k")) == "BAG"):
		return maxi(1, _times(sel))
	return super._max_qty()

func _pick(e: Dictionary, src := "") -> void:
	super._pick(e, src)
	qty = 1
	if mode == "STALL" and src == "B":
		qty = maxi(1, int(e.get("n", 1)))
		price = maxi(1, unit_value(sel))

# ---------------------------------------------------------------- gambar

func _draw() -> void:
	if hud == null:
		return
	_draw_header()
	var f := _frame()
	if d.is_empty():
		_t(self, Vector2(f.position.x, f.get_center().y), Bridge.t("Memuat") + "…", 22, LINE, f.size.x, 1)
		return
	var l := _left_rect()
	_box(self, l, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	match mode:
		"ENHANCE":
			_chips(SLOT_CATS, l.position.y + 6.0, "cat", cat)
			_draw_enhance()
		"MELT":
			_chips(SLOT_CATS, l.position.y + 6.0, "cat", cat)
			_chips([["COMMON", "+ Common"], ["RARE", "+ Rare"], ["EPIC", "+ Epic"], ["LEGENDARY", "+ Legendary"], ["none", "KOSONGKAN"]], l.position.y + 48.0, "mark", "")
			_draw_melt()
		"CRAFT":
			_skill_bar(l, "Keahlian tempa", "craft")
			var t := []
			var lv := [1, 10, 20, 35, 50, 70, 90, 115, 145]
			for i in 9:
				t.append([str(i + 1), "LV %d" % lv[i]])
			_chips(t, l.position.y + 50.0, "tier", str(tier))
			_draw_craft()
		"COOK":
			_skill_bar(l, "Keahlian masak", "cook")
			_draw_craft()
		"STALL":
			_draw_stall_head(l)
			_draw_bag_head()
			_draw_stall_bar()
	if Bridge.service_busy:
		draw_arc(Vector2(f.get_center().x, f.position.y + HEAD_H - 4), 9, Time.get_ticks_msec() * 0.01, Time.get_ticks_msec() * 0.01 + 4.2, 20, GOLD, 3.0, true)
	_draw_fx()

func _chips(cs: Array, y: float, id: String, on: String) -> void:
	var l := _left_rect()
	var w := (l.size.x - 12.0 - (cs.size() - 1) * 5.0) / cs.size()
	for i in cs.size():
		_button(self, "M", Rect2(l.position.x + 6 + i * (w + 5.0), y, w, 36), Bridge.t(str(cs[i][1])), id, cs[i][0], "gold" if on == str(cs[i][0]) else "ghost")

func _skill_bar(l: Rect2, label: String, k: String) -> void:
	var s := _skill(k)
	var nx := int(s.get("next", 0))
	_t(self, l.position + Vector2(14, 29), "%s  LV %d" % [Bridge.t(label), int(s["lv"])], 15, ORANGE, 260)
	_meter(Rect2(l.position + Vector2(284, 18), Vector2(l.size.x - 430, 10)), minf(0.999, float(s["exp"]) / maxf(nx, 1)) if nx > 0 else 0.999, ORANGE)
	_t(self, l.position + Vector2(0, 29), "%d / %d" % [int(s["exp"]), nx] if nx > 0 else "MAX", 13, DIM, l.size.x - 14, 2)

func _draw_left() -> void:
	_hits["L"] = []
	if d.is_empty():
		return
	var rows := _rows()
	if rows.is_empty():
		_max["L"] = 0.0
		_empty(_cl, {"ENHANCE": "Belum ada perlengkapan yang bisa di-enhance", "MELT": "Tidak ada perlengkapan untuk dilebur\nYang sedang dipakai tidak ditampilkan", "STALL": "Etalase masih kosong\nPilih barang dari tasmu, atur harga, lalu tekan PAJANG"}.get(mode, "Tidak ada barang di kategori ini"))
		return
	if mode in ["ENHANCE", "MELT"]:
		_grid(_cl, "L", rows)
		return
	var cols := 1 if mode == "STALL" else 2
	var h := 70.0
	var w := (_cl.size.x - 12.0 - (cols - 1) * 8.0) / cols
	_max["L"] = maxf(0.0, ceilf(rows.size() / float(cols)) * (h + 6.0) - _cl.size.y)
	_scroll["L"] = clampf(_scroll["L"], 0.0, _max["L"])
	for i in rows.size():
		var e: Dictionary = rows[i]
		var r := Rect2(6 + (i % cols) * (w + 8.0), (i / cols) * (h + 6.0) - _scroll["L"], w, h)
		if r.end.y < 0.0 or r.position.y > _cl.size.y:
			continue
		var on: bool = str(sel.get("src", "")) == "L" and _uid(sel) == _uid(e)
		_box(_cl, r, Color(0.16, 0.24, 0.36, 0.98) if on else Color(0.075, 0.125, 0.21, 0.95), GOLD if on else Color(LINE, 0.22), 11, 2 if on else 1)
		_cell_icon(_cl, Rect2(r.position + Vector2(7, 6), Vector2(h - 12, h - 12)), e, mode == "STALL")
		var x := r.position.x + h + 4.0
		if mode == "STALL":
			var pw := 250.0
			_t(_cl, Vector2(x, r.position.y + 29), str(e.get("name", "")) + (" ×%d" % int(e["n"]) if int(e.get("n", 1)) > 1 else ""), 15, Color(1, 1, 1), w - h - pw - 16)
			_t(_cl, Vector2(x, r.position.y + 54), Bridge.t("Harga pasar") + " ± %s G" % _g(int(e.get("value", 0))), 11, DIM, w - h - pw - 16)
			_t(_cl, Vector2(r.end.x - pw - 10, r.position.y + 29), "%s G" % _g(int(e.get("price", 0))) + (" " + Bridge.t("per buah") if int(e.get("n", 1)) > 1 else ""), 15, GOLD, pw, 2)
			var a := _appeal(int(e.get("appeal", 0)))
			_t(_cl, Vector2(r.end.x - pw - 10, r.position.y + 54), a[0], 12, a[1], pw, 2)
		else:
			var lock := int(e.get("skill", d.get("skill", 1))) > int(_skill("craft" if mode == "CRAFT" else "cook")["lv"])
			var can := _times(e)
			var nm := str(e.get("name", ""))
			_t(_cl, Vector2(x, r.position.y + 29), nm, 15, Color(1, 1, 1, 0.5 if lock else 1.0), w - h - 62)
			# kalimat terakhir = efek utama masakan
			var sub := str(e.get("desc", "")).trim_suffix(".").get_slice(". ", str(e.get("desc", "")).trim_suffix(".").get_slice_count(". ") - 1)
			if str(e.get("k")) == "GEAR":
				sub = Bridge.slot_name(str(e.get("slot", ""))) + ("" if str(e.get("job", "")) == "" else "  ·  " + str(e["job"]))
			if lock:
				sub = Bridge.t("Terbuka di keahlian LV %d") % int(e.get("skill", d.get("skill", 1)))
			_t(_cl, Vector2(x, r.position.y + 53), sub, 11, RED if lock else DIM, w - h - 14)
			if not lock:
				_t(_cl, Vector2(r.end.x - 66, r.position.y + 29), "×%d" % can, 15, GREEN if can > 0 else Color(1, 1, 1, 0.35), 54, 2)
		(_hits["L"] as Array).append([Rect2(r.position + _cl.position, r.size), "row", e])

func _grid(ci: Control, reg: String, items: Array) -> void:
	super._grid(ci, reg, items)
	if reg != "L" or mode != "ENHANCE":
		return
	# tanda yang sedang dipakai
	for h in _hits["L"]:
		if bool((h[2][1] as Dictionary).get("worn", false)):
			var r := Rect2((h[0] as Rect2).position - ci.position, (h[0] as Rect2).size)
			_box(ci, Rect2(r.position + Vector2(3, r.size.y - 22), Vector2(r.size.x - 6, 19)), Color(0.05, 0.3, 0.2, 0.85), Color(0, 0, 0, 0), 6)
			_t(ci, Vector2(r.position.x, r.end.y - 8), Bridge.t("DIPAKAI"), 9, GREEN, r.size.x, 1)

func _appeal(a: int) -> Array:
	if a >= 80: return [Bridge.t("Cepat laku"), GREEN]
	if a >= 50: return [Bridge.t("Laku wajar"), Color(0.8, 0.95, 0.6)]
	if a > 12: return [Bridge.t("Lama lakunya"), ORANGE]
	return [Bridge.t("Terlalu mahal"), RED]

# ---------------------------------------------------------------- panel kanan

func _right() -> Rect2:
	var f := _frame()
	var x := f.position.x + _left_w()
	return Rect2(x, f.position.y + HEAD_H, f.end.x - x - 14, f.size.y - HEAD_H - 14.0)

## Gambar besar dan nama barang terpilih. Mengembalikan y di bawahnya.
func _head(b: Rect2, title: String, sub: String, third := "", third_col := Color(1, 1, 1)) -> float:
	var ic := Rect2(b.position + Vector2(16, 16), Vector2(104, 104))
	_cell_icon(self, ic, sel, false)
	var x := ic.end.x + 16.0
	var w := b.end.x - x - 14.0
	_t(self, Vector2(x, ic.position.y + 28), title, 18, _rar(sel).lightened(0.35) if str(sel.get("k")) == "GEAR" else Color(1, 1, 1), w)
	_t(self, Vector2(x, ic.position.y + 54), sub, 12, Color(1, 1, 1, 0.8), w)
	if third != "":
		_t(self, Vector2(x, ic.position.y + 94), third, 24, third_col, w)
	return ic.end.y + 12.0

func _need(b: Rect2, y: float, icon: String, label: String, have: int, want: int, as_g := false) -> float:
	var r := Rect2(b.position.x + 12, y, b.size.x - 24, 42)
	var ok := have >= want
	_box(self, r, Color(1, 1, 1, 0.045), Color(GREEN if ok else RED, 0.35), 8)
	var t: Texture2D = hud.call("_icon", icon)
	if t:
		draw_texture_rect(t, Rect2(r.position + Vector2(6, 4), Vector2(34, 34)), false)
	_t(self, r.position + Vector2(50, 28), label, 14, Color(1, 1, 1), r.size.x - 240)
	_t(self, r.position + Vector2(0, 28), ("%s / %s" % [_short(have), _short(want)]) if not as_g else "%s G" % _g(want), 15, GREEN if ok else RED, r.size.x - 12, 2)
	return y + 47.0

func _hint(t: String) -> void:
	var b := _right()
	var words := Bridge.t(t).split("\n")
	for i in words.size():
		_t(self, Vector2(b.position.x + 12, b.get_center().y + i * 30.0 - 30.0), words[i], 15 if i == 0 else 12, DIM, b.size.x - 24, 1)

func _draw_enhance() -> void:
	var b := _right()
	_box(self, b, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	if sel.is_empty():
		_hint("Pilih perlengkapan di kiri")
		return
	var lv := int(sel.get("plus", 0))
	var to := lv + 1
	var top := lv >= 10
	var y := _head(b, str(sel.get("name", "")), "%s · %s · LV %d" % [Bridge.t(str(RAR_NAME.get(str(sel.get("rarity")), ""))), Bridge.slot_name(str(sel.get("slot", ""))), int(sel.get("lv", 1))],
		"+%d" % lv if top else "+%d  ▸  +%d" % [lv, to], hud.call("plus_col", lv if top else to))
	var now: Dictionary = sel.get("now", {})
	var then: Dictionary = sel.get("then", now)
	var keys := now.keys().filter(func(k): return int(now[k]) > 0)
	var cw := (b.size.x - 24.0 - 8.0) / 2.0
	for i in keys.size():
		var r := Rect2(b.position.x + 12 + (i % 2) * (cw + 8.0), y + (i / 2) * 34.0, cw, 30)
		_box(self, r, Color(1, 1, 1, 0.045), Color(0, 0, 0, 0), 6)
		_t(self, r.position + Vector2(10, 21), str(keys[i]), 12, LINE, 60)
		var dv := int(then.get(keys[i], 0)) - int(now[keys[i]])
		_t(self, r.position + Vector2(0, 21), ("%d  ▸  %d  (+%d)" % [int(now[keys[i]]), int(then[keys[i]]), dv]) if dv > 0 else str(int(now[keys[i]])), 13, GREEN if dv > 0 else Color(1, 1, 1), cw - 10, 2)
	y += ceilf(keys.size() / 2.0) * 34.0 + 8.0
	if top:
		_t(self, Vector2(b.position.x + 12, y + 40), Bridge.t("Sudah mencapai tingkat tertinggi"), 16, GOLD, b.size.x - 24, 1)
		return
	var pts := int(d["work"]["pts"])
	y = _need(b, y, "hm_forge", Bridge.t("Poin Tempa"), pts, int(sel.get("pts", 0)))
	y = _need(b, y, "menu_mall", "Gold", gold(), int(sel.get("cost", 0)), true)
	var ok := pts >= int(sel.get("pts", 0)) and gold() >= int(sel.get("cost", 0))
	var ch := int(sel.get("chance", 0))
	if to >= 8:
		var sw := (b.size.x - 24.0 - 150.0 - 16.0) / 2.0
		for i in 2:
			var id: String = ["ruby", "opal"][i]
			var r := Rect2(b.position.x + 12 + i * (sw + 8.0), y, sw, 66)
			var on := stone == id
			_box(self, r, Color(0.16, 0.24, 0.36, 0.98) if on else Color(0.075, 0.125, 0.21, 0.95), GOLD if on else Color(LINE, 0.25), 10, 2 if on else 1)
			var t: Texture2D = hud.call("_icon", "item_" + id)
			if t:
				draw_texture_rect(t, Rect2(r.position + Vector2(4, 8), Vector2(50, 50)), false)
			_t(self, r.position + Vector2(56, 27), Bridge.item_name(id), 13, Color(1, 1, 1), sw - 62)
			_t(self, r.position + Vector2(56, 50), "+%d%%  ·  ×%d" % [14 if id == "ruby" else 9, _have(id)], 12, GREEN if _have(id) > 0 else RED, sw - 62)
			(_hits["M"] as Array).append([r, "stone", id])
		_stepper(Rect2(b.end.x - 12 - 150, y, 150, 66), Bridge.t("Jumlah batu"), str(stones), "stones")
		y += 72.0
		ch = mini(100, ch + (14 if stone == "ruby" else 9) * stones)
		ok = ok and _have(stone) >= stones
	var cc := GREEN if ch >= 70 else (GOLD if ch >= 40 else RED)
	_t(self, Vector2(b.position.x + 14, y + 22), Bridge.t("Peluang berhasil"), 14, LINE, 260)
	_t(self, Vector2(b.position.x + 14, y + 22), "%d%%" % ch, 20, cc, b.size.x - 28, 2)
	_meter(Rect2(b.position.x + 14, y + 32, b.size.x - 28, 9), minf(ch / 100.0, 0.999), cc)
	var risk := "Gagal: hanya biaya yang hilang, level tetap"
	if to > 8 and stone == "ruby":
		risk = "Gagal: turun 1 tingkat. Opal menjaga level tetap"
	_t(self, Vector2(b.position.x + 14, y + 62), Bridge.t(risk), 11, ORANGE if to > 8 and stone == "ruby" else DIM, b.size.x - 28)
	_button(self, "M", Rect2(b.position.x + 12, b.end.y - 62, b.size.x - 24, 52), "ENHANCE  +%d" % to, "enhance", null, "gold", ok and not Bridge.service_busy)

func _marked_gear() -> Array:
	return (d.get("gear", []) as Array).filter(func(e): return lmarks.has(str(e["k"]) + ":" + str(e["id"])) and not bool(e.get("worn", false)))

func _draw_melt() -> void:
	var b := _right()
	_box(self, b, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	var l := _marked_gear()
	if l.is_empty():
		_hint("Ketuk perlengkapan yang mau dilebur\nPoin Tempa dipakai untuk enhance\nYang sudah di-enhance mengembalikan 70% poinnya")
		return
	var sum := 0
	var per := {}
	var up := 0
	for e in l:
		sum += int(e["melt"])
		per[str(e["rarity"])] = int(per.get(str(e["rarity"]), 0)) + 1
		up += 1 if int(e.get("plus", 0)) > 0 else 0
	_t(self, b.position + Vector2(16, 42), Bridge.t("%d perlengkapan dipilih") % l.size(), 18, Color(1, 1, 1), b.size.x - 32, 1)
	_t(self, b.position + Vector2(16, 104), "+%s" % _g(sum), 40, ORANGE, b.size.x - 32, 1)
	_t(self, b.position + Vector2(16, 134), Bridge.t("Poin Tempa"), 14, LINE, b.size.x - 32, 1)
	var y := b.position.y + 160.0
	for r in RAR:
		if per.has(r):
			var c: Color = hud.RARITY_COL.get(r, Color.WHITE)
			_box(self, Rect2(b.position.x + 60, y, b.size.x - 120, 34), Color(c.r * 0.2, c.g * 0.2, c.b * 0.24, 0.9), Color(c, 0.5), 8)
			_t(self, Vector2(b.position.x + 76, y + 24), RAR_NAME[r], 14, c.lightened(0.3), 200)
			_t(self, Vector2(b.position.x + 60, y + 24), "×%d" % int(per[r]), 15, Color(1, 1, 1), b.size.x - 136, 2)
			y += 40.0
	if up > 0:
		_t(self, Vector2(b.position.x + 16, b.end.y - 78), Bridge.t("Termasuk %d perlengkapan yang sudah di-enhance") % up, 13, RED, b.size.x - 32, 1)
	_button(self, "M", Rect2(b.position.x + 12, b.end.y - 62, b.size.x - 24, 52), Bridge.t("LEBUR"), "melt", sum, "red", not Bridge.service_busy)

func _draw_craft() -> void:
	var b := _right()
	_box(self, b, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	if sel.is_empty():
		_hint("Pilih resep di kiri")
		return
	var cook := mode == "COOK"
	var is_gear := str(sel.get("k")) == "GEAR"
	var sk := int(sel.get("skill", d.get("skill", 1)))
	var lv := int(_skill("cook" if cook else "craft")["lv"])
	var y := _head(b, str(sel.get("name", "")), Bridge.t("Masakan" if cook else "Batu enhance") if not is_gear else "%s · LV %d" % [Bridge.slot_name(str(sel.get("slot", ""))), int(sel.get("lv", 1))], "" if is_gear else Bridge.t("Dimiliki") + " ×%d" % _have(str(sel["id"])), LINE)
	if not is_gear:
		# keterangan panjang ditulis penuh di bawah gambar
		for t in _wrap(str(sel.get("desc", "")), b.size.x - 32, 12):
			_t(self, Vector2(b.position.x + 16, y + 14), t, 12, Color(1, 1, 1, 0.85), b.size.x - 32)
			y += 21.0
		y += 4.0
	for q in sel.get("need", []):
		y = _need(b, y, str(hud.call("_bag_icon", str(q["id"]), str((main.call("_good", str(q["id"])) as Dictionary).get("kind", "MATERIAL")))), Bridge.item_name(str(q["id"])), _have(str(q["id"])), int(q["n"]) * qty)
	var cost := int(sel.get("cost", d.get("cost", 0) if not cook else 0)) * qty
	if cost > 0:
		y = _need(b, y, "menu_mall", "Gold", gold(), cost, true)
	if is_gear:
		_t(self, Vector2(b.position.x + 14, y + 20), Bridge.t("Kualitas hasil acak, membaik dengan keahlian"), 12, LINE, b.size.x - 28)
		y += 30.0
		var od: Array = d.get("odds", [])
		var ow := (b.size.x - 24.0 - (od.size() - 1) * 6.0) / maxi(od.size(), 1)
		for i in od.size():
			var c: Color = hud.RARITY_COL.get(str(od[i]["r"]), Color.WHITE)
			var r := Rect2(b.position.x + 12 + i * (ow + 6.0), y, ow, 50)
			_box(self, r, Color(c.r * 0.2, c.g * 0.2, c.b * 0.24, 0.95), Color(c, 0.6), 8)
			_t(self, r.position + Vector2(2, 20), str(RAR_NAME[str(od[i]["r"])]), 10, c.lightened(0.3), ow - 4, 1)
			_t(self, r.position + Vector2(2, 42), ("%.0f%%" if float(od[i]["p"]) >= 10.0 else "%.1f%%") % float(od[i]["p"]), 14, Color(1, 1, 1), ow - 4, 1)
	elif cook and int(d.get("extra", 0)) > 0:
		_t(self, Vector2(b.position.x + 14, y + 20), Bridge.t("Peluang satu porsi ekstra") + ": %d%%" % int(d["extra"]), 12, GREEN, b.size.x - 28)
	var can := lv >= sk and _times(sel) >= qty and gold() >= cost and not Bridge.service_busy
	var bx := b.position.x + 12
	if not is_gear:
		_stepper(Rect2(bx, b.end.y - 78, 300, 66), Bridge.t("Jumlah"), str(qty), "qty", true)
		bx += 312.0
	_button(self, "M", Rect2(bx, b.end.y - 62, b.end.x - 12 - bx, 52), Bridge.t("MASAK" if cook else ("TEMPA" if is_gear else "BUAT")) if lv >= sk else Bridge.t("Butuh keahlian LV %d") % sk, "make", null, "gold", can)

func _wrap(t: String, w: float, n: int) -> Array:
	var out := []
	var line := ""
	for k in t.split(" "):
		if line != "" and _w(line + " " + k, _fs(n)) > w:
			out.append(line)
			line = k
		else:
			line = k if line == "" else line + " " + k
	if line != "":
		out.append(line)
	return out

# ---------------------------------------------------------------- toko pribadi

func _live() -> bool:
	return bool(main.stall.get("live"))

func _draw_stall_head(l: Rect2) -> void:
	var n := (d.get("items", []) as Array).size()
	_t(self, l.position + Vector2(14, 30), Bridge.t("ETALASE") + "  %d / %d" % [n, int(d.get("slots", 12))], 14, LINE, 190)
	_t(self, l.position + Vector2(210, 30), Bridge.t("Total penjualan") + "  %s G" % _g(int(d.get("earned", 0))), 13, GOLD, l.size.x - 430)
	_button(self, "M", Rect2(l.end.x - 206, l.position.y + 5, 200, 38), Bridge.t("TUTUP TOKO") if _live() else Bridge.t("BUKA TOKO"), "live", null, "red" if _live() else "green", _live() or n > 0)

func _draw_stall_bar() -> void:
	var r := _bar_rect()
	_box(self, r, Color(0.06, 0.11, 0.19, 0.95), Color(LINE, 0.25), 12)
	if sel.is_empty():
		var log: Array = d.get("log", [])
		if log.is_empty():
			_t(self, r.position + Vector2(18, 44), Bridge.t("Pajang barang, lalu tekan BUKA TOKO. Pengunjung datang selama kamu duduk."), 15, Color(1, 1, 1), r.size.x - 36)
			_t(self, r.position + Vector2(18, 76), Bridge.t("Berdiri atau pindah area menutup toko; barang tetap tersimpan di etalase. Pembeli masih NPC sampai mode online tersedia."), 12, DIM, r.size.x - 36)
			return
		for i in mini(3, log.size()):
			var e: Dictionary = log[log.size() - 1 - i]
			_t(self, r.position + Vector2(18, 36 + i * 32), "%s  ·  %s" % [e["who"], e["what"]], 14, Color(1, 1, 1, 1.0 - i * 0.2), r.size.x - 320)
			_t(self, r.position + Vector2(18, 36 + i * 32), "+%s G" % _g(int(e["g"])), 15, GOLD, r.size.x - 36, 2)
		return
	var ic := Rect2(r.position + Vector2(12, 14), Vector2(100, 100))
	_cell_icon(self, ic, sel, false)
	var x := ic.end.x + 14.0
	_t(self, Vector2(x, r.position.y + 36), str(sel.get("name", "")), 16, Color(1, 1, 1), 330)
	var v := int(sel.get("value", unit_value(sel)))
	_t(self, Vector2(x, r.position.y + 64), Bridge.t("Harga pasar") + " ± %s G" % _g(v), 12, DIM, 330)
	var bb := Rect2(r.end.x - 232, r.position.y + 38, 220, 56)
	if str(sel["src"]) == "L":
		var a := _appeal(int(sel.get("appeal", 0)))
		_t(self, Vector2(x, r.position.y + 92), "%s G  ·  %s" % [_g(int(sel.get("price", 0))), a[0]], 13, a[1], 330)
		_button(self, "M", bb, Bridge.t("TARIK KE TAS"), "take", null, "blue")
		return
	if v <= 0:
		_t(self, Vector2(x, r.position.y + 92), Bridge.t("Barang ini terikat dan tidak bisa dijual"), 13, RED, 480)
		return
	var q := price * 100 / maxi(v, 1)
	var top := int((d.get("cap", {}) as Dictionary).get(str(sel.get("id", "")), v * 13 / 10))
	var a2 := _appeal(0 if price > top else (95 if q <= 70 else (int(95 - (q - 70) / 30.0 * 35) if q <= 100 else int(60 - (price - v) / float(maxi(top - v, 1)) * 52))))
	_t(self, Vector2(x, r.position.y + 92), "%d%%  ·  %s" % [q, a2[0]], 13, a2[1], 330)
	if int(sel.get("n", 1)) > 1:
		_stepper(Rect2(x + 345, r.position.y + 22, 300, 66), Bridge.t("Jumlah"), "%d / %d" % [qty, int(sel["n"])], "qty", true)
	_stepper(Rect2(x + 660, r.position.y + 22, 300, 66), Bridge.t("Harga per buah"), "%s G" % _g(price), "price")
	_button(self, "M", bb, Bridge.t("PAJANG"), "put", null, "gold", not Bridge.service_busy)

# ---------------------------------------------------------------- kilatan hasil

func _draw_fx() -> void:
	if _fx.is_empty():
		return
	var t := (Time.get_ticks_msec() - int(_fx["at"])) / 1000.0
	if t > 1.3:
		_fx = {}
		return
	var b := _right()
	var c := b.position + Vector2(68, 68)
	var k := 1.0 - t / 1.3
	var col := GOLD if bool(_fx["win"]) else Color(0.75, 0.25, 0.2)
	if bool(_fx["win"]):
		for i in 3:
			draw_arc(c, 40.0 + t * (160.0 + i * 50.0), 0, TAU, 48, Color(col, k * 0.6), 4.0 - i, true)
		for i in 14:
			var a := i * TAU / 14.0 + 0.3
			var v := Vector2.from_angle(a)
			draw_line(c + v * (50.0 + t * 150.0), c + v * (66.0 + t * 190.0), Color(1.0, 0.95, 0.7, k), 3.0, true)
	else:
		_box(self, Rect2(c - Vector2(52, 52), Vector2(104, 104)), Color(col, k * 0.55), Color(col, k), 9, 3)
	if _fx.get("made") is Dictionary:
		var e: Dictionary = _fx["made"]
		var s := 120.0 * minf(1.0, t * 6.0)
		_cell_icon(self, Rect2(b.get_center() - Vector2(s, s) * 0.5 - Vector2(0, 40), Vector2(s, s)), e)

# ---------------------------------------------------------------- aksi

func _act(id: String, arg: Variant) -> void:
	match id:
		"tab":
			Bridge.vibrate(8)
			open(str(arg))
		"tier":
			Bridge.vibrate(8)
			tier = int(arg)
			_pick({})
			_scroll["L"] = 0.0
			send("open")
		"stone":
			Bridge.vibrate(8)
			stone = str(arg)
		"stones":
			stones = clampi(stones + int(arg), 1, 3)
		"price":
			price = clampi(_bump(price, int(arg)), 1, maxi(1, unit_value(sel) * 13 / 10))
		"cell":
			if mode == "MELT":
				Bridge.vibrate(8)
				var k := str(arg[1]["k"]) + ":" + str(arg[1]["id"])
				if lmarks.has(k):
					lmarks.erase(k)
				else:
					lmarks[k] = true
			else:
				Bridge.vibrate(8)
				_pick(arg[1], str(arg[0]))
		"row":
			Bridge.vibrate(8)
			_pick({} if mode == "STALL" and _uid(arg) == _uid(sel) and str(sel.get("src")) == "L" else arg, "L")
		"mark":
			Bridge.vibrate(8)
			if str(arg) == "none":
				lmarks.clear()
			else:
				for e in _rows():
					if str(e["rarity"]) == str(arg) and int(e.get("plus", 0)) == 0:
						lmarks[str(e["k"]) + ":" + str(e["id"])] = true
		"enhance":
			send("enhance", {"id": sel["id"], "stone": stone, "n": stones})
		"melt":
			var ids := _marked_gear().map(func(e): return str(e["id"]))
			_confirm(true, (Bridge.t("Lebur %d perlengkapan menjadi %s Poin Tempa?") % [ids.size(), _g(int(arg))]) + "\n" + Bridge.t("Perlengkapan yang dilebur tidak bisa dikembalikan."), "LEBUR", "melt", {"ids": ids})
		"make":
			if mode == "COOK":
				send("cook", {"id": sel["id"], "n": qty})
			elif str(sel.get("k")) == "GEAR":
				send("craft", {"key": sel["key"]})
			else:
				send("stone", {"key": sel["key"], "n": qty})
		"put":
			send("put", {"k": sel["k"], "id": sel["id"], "n": qty, "p": price})
		"take":
			send("take", {"i": int(sel.get("i", -1))})
		"live":
			Bridge.vibrate(12)
			if _live():
				main.stall.close()
			elif main.stall.open(d):
				hud.set("panel", "")
				close()
		_:
			super._act(id, arg)
