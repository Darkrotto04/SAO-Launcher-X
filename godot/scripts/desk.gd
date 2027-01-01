extends Control
## Jendela transaksi: toko NPC, Mall, jual cepat (Dagang), Gudang Kota, dan Balai Lelang.
## Satu susunan untuk semuanya: kiri = barang mereka, kanan = tasmu, bawah = barang terpilih, jumlah, harga, dan tombol aksi.
## Semua perubahan dikerjakan launcher (EconomyDesk.kt); jendela ini hanya mengirim aksi dan menggambar balasannya.

const GOLD := Color(1.0, 0.82, 0.36)
const LINE := Color(0.6, 0.85, 1.0)
const GREEN := Color(0.5, 0.95, 0.55)
const RED := Color(1.0, 0.5, 0.45)
const DIM := Color(1, 1, 1, 0.62)
const RAR := ["COMMON", "RARE", "EPIC", "LEGENDARY", "MYTH", "GOD"]
const RAR_NAME := {"COMMON": "Common", "RARE": "Rare", "EPIC": "Epic", "LEGENDARY": "Legendary", "MYTH": "Myth", "GOD": "God"}
## judul dan penjelasan singkat tiap jendela
const TITLES := {
	"SMITH": ["Pandai Besi", "Beli dan jual perlengkapan"], "ALCHEMIST": ["Alkemis", "Beli dan jual ramuan"], "MERCHANT": ["Saudagar", "Beli barang langka, jual hasil buruan"],
	"MALL": ["Mall", "Beli praktis dari mana saja, langsung masuk tas"], "SELL": ["Dagang", "Pilih barang dari tasmu, lalu jual langsung atau lelang"],
	"STORE": ["Gudang Kota", "Dipakai bersama semua karakter di akunmu"], "AUCTION": ["Balai Lelang", "Harga lebih tinggi, menunggu pembeli"],
	"ENHANCE": ["Enhance", "Perkuat senjata dan zirah sampai +10"], "MELT": ["Lebur", "Ubah perlengkapan menjadi Poin Tempa"], "CRAFT": ["Tempa", "Buat perlengkapan dari bahan"],
	"COOK": ["Masak", "Makanan dengan efek lama, bisa dijual"], "STALL": ["Toko Pribadi", "Duduk, pajang barang, tunggu pembeli"]}
const HOURS := [12, 24, 48]

var panel_id := "desk"         # nama panel di HUD; bengkel (workshop.gd) memakai "work"
var hud: Control
var main: Node
var d := {}                    # balasan terakhir launcher
var mode := "SHOP"
var shop := "ALCHEMIST"
var tab := "buy"               # toko: buy/back · lelang: browse/bids/sales/results
var cat := "all"               # saringan kiri
var bag_cat := "all"
var fit_only := false          # lelang/toko: hanya yang bisa dipakai job ini
var sel := {}                  # barang terpilih; sel["src"] = "L" (kiri) atau "B" (tas)
var qty := 1
var bid := 0
var form := {"start": 0, "buy": 0, "h": 1}
var multi := false
var marks := {}                # "K:id" -> true
var lmarks := {}               # gudang: barang yang akan diambil, "K:id" -> true
var ask := {}                  # konfirmasi {"t", "op", "args"}
var _at := 0                   # waktu balasan terakhir (hitung mundur lelang)
var _scroll := {"L": 0.0, "B": 0.0}
var _max := {"L": 0.0, "B": 0.0}
var _hits := {"M": [], "L": [], "B": [], "A": []}
var _touch := {}               # jari -> {pos, start, reg, hit, at, rep}
var _cl: Control
var _cb: Control
var _ca: Control
var _refresh_at := 0
var _cn: Control               # pesan hasil, paling atas (pesan HUD tertutup jendela ini)
var _note := ["", true, 0]     # [tulisan, berhasil, waktu]
var _wait := []                # aksi yang menunggu balasan sebelumnya: [op, args]
var _open_at := 0

func setup(h: Control, m: Node) -> void:
	hud = h
	main = m
	mouse_filter = MOUSE_FILTER_IGNORE
	set_anchors_preset(PRESET_FULL_RECT)
	visible = false
	_cl = _clip(_draw_left)
	_cb = _clip(_draw_bag)
	_ca = _clip(_draw_ask)      # konfirmasi, di atas daftar
	_cn = _clip(_draw_note)

func _clip(cb: Callable) -> Control:
	var c := Control.new()
	c.clip_contents = true
	c.mouse_filter = MOUSE_FILTER_IGNORE
	c.draw.connect(cb)
	add_child(c)
	return c

func open(m: String, s := "") -> void:
	d = {}
	mode = m
	shop = s
	tab = "browse" if m == "AUCTION" else "buy"
	cat = "pack" if s == "MALL" else "all"
	bag_cat = "all"
	fit_only = s == "SMITH"
	multi = s == "SELL"
	marks.clear()
	lmarks.clear()
	_pick({})
	_scroll = {"L": 0.0, "B": 0.0}
	_touch.clear()
	visible = true
	_note[0] = ""
	_wait = []
	_open_at = Time.get_ticks_msec()
	send("open")

## Tombol kembali: konfirmasi dulu yang ditutup, baru jendelanya. true = sudah ditangani.
func back() -> bool:
	if ask.is_empty():
		return false
	ask = {}
	return true

func close() -> void:
	visible = false
	_touch.clear()

var _last_op := ""

## Hasil aksi, tampil di atas jendela.
func note(t: String, good := true) -> void:
	_note = [t, good, Time.get_ticks_msec()]

## Launcher tidak menjawab: jendela tetap bisa dipakai, daftar diminta lagi.
func failed() -> void:
	_last_op = ""
	_wait = []
	note(Bridge.t("Layanan belum siap, coba lagi"), false)
	if d.is_empty():
		_open_at = Time.get_ticks_msec()
		_wait = ["open", {"mode": mode, "shop": shop}]

func send(op: String, args := {}) -> void:
	var a: Dictionary = args.duplicate()
	a["mode"] = mode
	a["shop"] = shop
	if Bridge.service_busy:
		# launcher masih mengerjakan aksi sebelumnya: aksi ini menyusul, ketukan ganda diabaikan
		if op != _last_op or op == "open":
			_wait = [op, a]
		return
	_last_op = op
	main.call(panel_id + "_send", op, a)

## Balasan launcher.
func apply(r: Dictionary, toast := "") -> void:
	_last_op = ""
	if toast != "":
		note(toast, bool(r.get("ok", true)))
	# balasan jendela sebelumnya yang datang terlambat
	if str(r.get("mode", mode)) != mode or str(r.get("shop", shop)) != shop:
		return
	d = r
	_at = Time.get_ticks_msec()
	_refresh_at = _at + 60000
	var op := str(r.get("op", ""))
	if bool(r.get("ok", true)) and op in ["sell", "put", "post", "back", "buyout"]:
		marks.clear()
	if bool(r.get("ok", true)) and op == "take":
		lmarks.clear()
	if not sel.is_empty():
		# konfirmasi yang sedang terbuka tidak ikut tertutup
		var keep := ask
		_reselect(op)
		ask = keep

## Pilihan tetap menempel pada barang yang sama setelah data berubah.
func _reselect(op: String) -> void:
	var src := str(sel.get("src", ""))
	if src == "B":
		for e in bag_items():
			if e["k"] == sel["k"] and e["id"] == sel["id"]:
				var q := qty
				_pick(e, "B")
				qty = clampi(q, 1, maxi(1, int(e["n"])))
				return
		_pick({})
		return
	for e in _rows():
		if _uid(e) == _uid(sel):
			var q := qty
			_pick(e, "L")
			if op != "bid":
				qty = clampi(q, 1, _max_qty())
			return
	_pick({})

## Id barang untuk launcher; di gudang, perlengkapan ber-enhance membawa tingkatnya ("id+8").
func _key(e: Dictionary) -> String:
	return str(e.get("key", e.get("id", ""))) if str(e.get("k", "")) == "GEAR" else str(e.get("id", ""))

func _uid(e: Dictionary) -> String:
	return str(e.get("k", "")) + _key(e) + str(e.get("lot", "")) + str(e.get("sale", "")) + str(e.get("i", ""))

func _pick(e: Dictionary, src := "") -> void:
	sel = e.duplicate()
	sel["src"] = src
	if e.is_empty():
		sel = {}
	qty = 1
	ask = {}
	if e.is_empty():
		return
	if src == "B":
		qty = maxi(1, int(e.get("n", 1)))
		if mode == "AUCTION":
			_reset_form()
	elif mode == "STORE":
		qty = maxi(1, int(e.get("n", 1)))
	if e.has("next"):
		bid = int(e["next"])

func _reset_form() -> void:
	var v := unit_value(sel) * qty
	form["start"] = maxi(1, int(v * 0.8))
	form["buy"] = maxi(2, int(v * 1.1))

func unit_value(e: Dictionary) -> int:
	return int((d.get("val", {}) as Dictionary).get(str(e.get("id", "")), 0))

# ---------------------------------------------------------------- data

func gold() -> int:
	return int(d.get("gold", main.get("gold")))

## Isi tas: tumpukan barang dan perlengkapan yang tidak dipakai.
func bag_items() -> Array:
	var out := []
	var ks: Array = Bridge.bag.keys()
	ks.sort()
	for id in ks:
		var n := int(Bridge.bag[id].get("n", 0))
		if n > 0:
			var g: Dictionary = main.call("_good", str(id))
			out.append({"k": "BAG", "id": str(id), "name": Bridge.item_name(str(id)), "n": n, "kind": str(g.get("kind", "MATERIAL")), "desc": str(g.get("desc", "")), "sell": int(g.get("sell", 0)), "lv": int(g.get("lv", 1))})
	var eq = Bridge.session.get("equipped", {})
	var worn: Array = (eq as Dictionary).values() if eq is Dictionary else []
	for it in Bridge.session.get("gear", []):
		if it is Dictionary and not worn.has(str(it.get("id", ""))):
			out.append({"k": "GEAR", "id": str(it["id"]), "name": str(it.get("name", "")), "n": 1, "slot": str(it.get("slot", "")), "rarity": str(it.get("rarity", "COMMON")), "lv": int(it.get("lv", 1)),
				"atk": int(it.get("atk", 0)), "def": int(it.get("def", 0)), "sell": int(it.get("sell", 0)), "usable": bool(it.get("usable", true)), "desc": "", "plus": int(it.get("plus", 0))})
	# perlengkapan diurutkan menurut kualitas lalu level, supaya yang murah mudah dipilih
	var goods := out.filter(func(e): return e["k"] == "BAG")
	var gears := out.filter(func(e): return e["k"] == "GEAR")
	gears.sort_custom(func(a: Dictionary, b: Dictionary) -> bool:
		var ra := RAR.find(str(a["rarity"]))
		var rb := RAR.find(str(b["rarity"]))
		return ra < rb if ra != rb else (int(a["lv"]) < int(b["lv"]) if int(a["lv"]) != int(b["lv"]) else str(a["id"]) < str(b["id"])))
	return goods + gears

func _in_cat(e: Dictionary, c: String) -> bool:
	match c:
		"all": return true
		"use": return str(e.get("k")) == "BAG" and str(e.get("kind", "")) != "MATERIAL"
		"mat": return str(e.get("k")) == "BAG" and str(e.get("kind", "")) == "MATERIAL"
		"gear": return str(e.get("k")) == "GEAR"
		"pack": return str(e.get("k")) == "PACK"
		"prem": return str(e.get("k")) == "GEAR"
		"dia": return str(e.get("k")) == "DIA"
		"JEWEL": return str(e.get("slot", "")) in ["ACCESSORY", "EARRING", "RING"]
	return str(e.get("slot", "")) == c

## Baris panel kiri sesuai jendela dan tab.
func _rows() -> Array:
	if mode == "STORE":
		return (d.get("items", []) as Array).filter(func(e): return _in_cat(e, cat))
	if mode == "AUCTION":
		match tab:
			"bids": return d.get("mine", [])
			"sales": return d.get("sales", [])
			"results": return d.get("results", [])
		return (d.get("lots", []) as Array).filter(func(e): return _in_cat(e, cat) and (not fit_only or bool(e.get("usable", true))))
	if shop == "SELL" and tab == "buy":
		return bag_items().filter(func(e): return marks.has(e["k"] + ":" + e["id"]))
	if tab == "back":
		return d.get("back", [])
	return (d.get("stock", []) as Array).filter(func(e): return _in_cat(e, cat) and (not fit_only or str(e.get("k")) != "GEAR" or bool(e.get("usable", true))))

func _cats() -> Array:
	if mode == "STORE":
		return [["all", "Semua"], ["use", "Konsumsi"], ["mat", "Bahan"], ["gear", "Perlengkapan"]]
	if mode == "AUCTION":
		return [["all", "Semua"], ["use", "Konsumsi"], ["mat", "Bahan"], ["WEAPON", "Senjata"], ["ARMOR", "Zirah"], ["HEAD", "Helm"], ["SHIELD", "Perisai"], ["BOOTS", "Sepatu"], ["PAULDRON", "Bahu"], ["GLOVES", "Tangan"], ["JEWEL", "Aksesori"]] if tab == "browse" else []
	if tab == "back" or shop == "SELL":
		return []
	match shop:
		"SMITH": return [["all", "Semua"], ["WEAPON", "Senjata"], ["ARMOR", "Zirah"], ["HEAD", "Helm"], ["SHIELD", "Perisai"], ["BOOTS", "Sepatu"], ["PAULDRON", "Bahu"], ["GLOVES", "Tangan"], ["JEWEL", "Aksesori"]]
		"MALL": return [["pack", "Paket"], ["use", "Ramuan"], ["prem", "Premium"], ["dia", "Tukar Diamond"]]
		"MERCHANT": return [["all", "Semua"], ["use", "Ramuan"], ["gear", "Premium"]]
	return []

func _tabs() -> Array:
	if mode == "STORE":
		return []
	if mode == "AUCTION":
		return [["browse", "JELAJAH"], ["bids", "TAWARANKU"], ["sales", "LELANGKU"], ["results", "HASIL"]]
	if shop == "MALL":
		return []
	return [["buy", "JUAL" if shop == "SELL" else "STOK TOKO"], ["back", "BELI KEMBALI"]] + ([["auction", "BALAI LELANG"]] if shop == "SELL" else [])

func _max_qty() -> int:
	if sel.is_empty():
		return 1
	if str(sel.get("src")) == "B" or mode == "STORE":
		return maxi(1, int(sel.get("n", 1)))
	if str(sel.get("k")) == "GEAR" or tab == "back" or mode == "AUCTION":
		return 1
	var pr := int(sel.get("price", 0))
	if pr <= 0:
		pr = int(sel.get("dia", 1))
		return clampi(int(d.get("dia", 0)) / maxi(1, pr), 1, 999)
	return clampi(gold() / pr, 1, 999)

func _sell_total(e: Dictionary, n: int) -> int:
	return maxi(1, int(e.get("sell", 0)) * n * int(d.get("rate", 100)) / 100) if int(e.get("sell", 0)) > 0 else 0

# ---------------------------------------------------------------- tata letak

func _frame() -> Rect2:
	return Rect2(Vector2(18, 12), size - Vector2(36, 24))

func _wide() -> bool:
	return mode == "AUCTION" and tab == "results"

func _left_w() -> float:
	return _frame().size.x * (1.0 if _wide() else 0.57)

const HEAD_H := 64.0
const BAR_H := 142.0

func _left_rect() -> Rect2:
	var f := _frame()
	return Rect2(f.position.x + 14, f.position.y + HEAD_H, _left_w() - 28, f.size.y - HEAD_H - (14.0 if _wide() else BAR_H + 8.0))

func _bag_rect() -> Rect2:
	var f := _frame()
	var x := f.position.x + _left_w()
	return Rect2(x, f.position.y + HEAD_H, f.end.x - x - 14, f.size.y - HEAD_H - BAR_H - 8.0)

func _bar_rect() -> Rect2:
	var f := _frame()
	return Rect2(f.position.x + 14, f.end.y - BAR_H, f.size.x - 28, BAR_H - 12)

# ---------------------------------------------------------------- alat gambar

func _fs(n: int) -> int:
	return int(hud.call("_fs", n))

func _w(t: String, fs: int) -> float:
	return (hud.get("_font") as Font).get_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x

## Teks satu baris; yang terlalu panjang dikecilkan sedikit lalu dipotong dengan "…".
func _t(ci: CanvasItem, p: Vector2, t: String, n: int, col := Color(1, 1, 1), w := -1.0, align := 0, top := 0) -> void:
	var fs := maxi(_fs(n), top)
	if w > 0.0:
		while fs > n and _w(t, fs) > w:
			fs -= 1
		if _w(t, fs) > w:
			while t.length() > 1 and _w(t + "…", fs) > w:
				t = t.left(t.length() - 1)
			t += "…"
	var x := p.x
	if align == 1:
		x += (w - _w(t, fs)) * 0.5
	elif align == 2:
		x += w - _w(t, fs)
	var font: Font = hud.get("_font")
	if col.get_luminance() > 0.25:
		ci.draw_string_outline(font, Vector2(x, p.y), t, HORIZONTAL_ALIGNMENT_LEFT, -1, fs, 4, Color(0, 0, 0, 0.6 * col.a))
	ci.draw_string(font, Vector2(x, p.y), t, HORIZONTAL_ALIGNMENT_LEFT, -1, fs, col)

func _box(ci: CanvasItem, r: Rect2, col: Color, line := Color(0, 0, 0, 0), rad := 10, lw := 1) -> void:
	hud.call("_round", ci, r, col, line, rad, lw)

func _button(ci: CanvasItem, reg: String, r: Rect2, label: String, id: String, arg: Variant = null, style := "ghost", on := true, off := Vector2.ZERO) -> void:
	var c: Array = {"gold": [Color(0.96, 0.74, 0.26, 0.97), Color(1.0, 0.93, 0.68), Color(0.13, 0.08, 0.0)], "green": [Color(0.18, 0.56, 0.32, 0.97), Color(0.6, 1.0, 0.7, 0.8), Color(1, 1, 1)],
		"blue": [Color(0.14, 0.38, 0.62, 0.97), Color(0.6, 0.88, 1.0, 0.8), Color(1, 1, 1)], "red": [Color(0.52, 0.17, 0.2, 0.95), Color(1.0, 0.65, 0.62, 0.7), Color(1, 1, 1)],
		"ghost": [Color(0.10, 0.17, 0.28, 0.95), Color(0.6, 0.85, 1.0, 0.35), Color(0.9, 0.96, 1.0)]}[style]
	var a := 1.0 if on else 0.38
	_box(ci, r, Color(c[0], (c[0] as Color).a * a), Color(c[1], (c[1] as Color).a * a), int(minf(11.0, r.size.y * 0.3)))
	if style != "ghost" and on:
		_box(ci, Rect2(r.position + Vector2(2, 2), Vector2(r.size.x - 4, r.size.y * 0.42)), Color(1, 1, 1, 0.14), Color(0, 0, 0, 0), int(minf(9.0, r.size.y * 0.25)))
	_t(ci, Vector2(r.position.x + 4, r.get_center().y + _fs(15) * 0.36), label, 11, Color(c[2], a), r.size.x - 8, 1, _fs(15))
	if on:
		(_hits[reg] as Array).append([Rect2(r.position + off, r.size), id, arg])

func redraw() -> void:
	for c in [_ca, _cn, _cl, _cb, self]:
		if c and is_instance_valid(c):
			c.queue_redraw()

func _icon_of(e: Dictionary) -> Texture2D:
	if str(e.get("k")) == "GEAR" and str(e.get("icon", "")) != "":
		return hud.call("gear_tex", e)
	var nm := str(e.get("icon", ""))
	if str(e.get("k")) == "GOLD":
		nm = "menu_mall"
	if nm == "":
		nm = str(hud.call("_bag_icon", str(e.get("id", "")), "GEAR" if str(e.get("k")) == "GEAR" else str(e.get("kind", "")), str(e.get("slot", ""))))
	return hud.call("_icon", nm)

func _rar(e: Dictionary) -> Color:
	if str(e.get("k")) == "GEAR":
		return hud.RARITY_COL.get(str(e.get("rarity", "COMMON")), Color(1, 1, 1))
	return Color(0.62, 0.78, 0.92)

func _cell_icon(ci: CanvasItem, r: Rect2, e: Dictionary, count := true) -> void:
	var c := _rar(e)
	_box(ci, r, Color(c.r * 0.20, c.g * 0.20, c.b * 0.24, 0.96), Color(c, 0.75), 9, 2)
	var t := _icon_of(e)
	if t:
		ci.draw_texture_rect(t, r.grow(-r.size.x * (0.05 if str(e.get("k")) == "GEAR" else 0.11)), false, hud.call("gear_tint", e) if str(e.get("k")) == "GEAR" else Color.WHITE)
	if int(e.get("plus", 0)) > 0:
		_t(ci, Vector2(r.position.x + 5, r.position.y + 6 + r.size.x * 0.17), "+%d" % int(e["plus"]), 12, hud.call("plus_col", int(e["plus"])), r.size.x - 10)
	if count and int(e.get("n", 1)) > 1:
		_t(ci, Vector2(r.position.x + 3, r.end.y - 6), "×%d" % int(e["n"]), 13, Color(1, 1, 1), r.size.x - 8, 2)

func _g(v: int) -> String:
	return str(hud.call("_fmt_num", v))

## Angka besar dipendekkan supaya muat di baris sempit.
func _short(v: int) -> String:
	if v >= 1000000000:
		return "%.2f M" % (v / 1000000000.0) if Bridge.lang != "en" else "%.2fB" % (v / 1000000000.0)
	if v >= 10000000:
		return "%.1f jt" % (v / 1000000.0) if Bridge.lang != "en" else "%.1fM" % (v / 1000000.0)
	return _g(v)

func _price(e: Dictionary) -> String:
	return "%s ◆" % _g(int(e["dia"])) if e.has("dia") and int(e.get("price", 0)) <= 0 else "%s G" % _short(int(e.get("price", 0)))

func _left_time(e: Dictionary) -> String:
	var s := maxi(0, int(e.get("left", 0)) - (Time.get_ticks_msec() - _at) / 1000)
	if s >= 3600:
		return Bridge.t("%d jam %d mnt") % [s / 3600, (s % 3600) / 60]
	return Bridge.t("%d mnt") % [s / 60] if s >= 60 else Bridge.t("%d dtk") % [s]

func _stats(e: Dictionary) -> String:
	if str(e.get("k")) != "GEAR":
		return str(e.get("desc", ""))
	var out: Array = [Bridge.slot_name(str(e.get("slot", ""))), "LV %d" % int(e.get("lv", 1))]
	if int(e.get("atk", 0)) > 0:
		out.append("ATK %d" % int(e["atk"]))
	if int(e.get("def", 0)) > 0:
		out.append("DEF %d" % int(e["def"]))
	if str(e.get("bonus", "")) != "":
		out.append(str(e["bonus"]))
	return " · ".join(out)

## Selisih terhadap perlengkapan yang sedang dipakai di slot yang sama: [teks, warna].
func _compare(e: Dictionary) -> Array:
	if str(e.get("k")) != "GEAR":
		return []
	if str(e.get("job", "")) != "":
		return [Bridge.t("Khusus") + ": " + str(e["job"]), RED]
	var eq = Bridge.session.get("equipped", {})
	var id := str((eq as Dictionary).get(str(e.get("slot", "")), "")) if eq is Dictionary else ""
	for g in Bridge.session.get("gear", []):
		if g is Dictionary and str(g.get("id", "")) == id:
			var a := int(e.get("atk", 0)) - int(g.get("atk", 0))
			var f := int(e.get("def", 0)) - int(g.get("def", 0))
			var bits: Array = []
			if a != 0: bits.append("ATK %+d" % a)
			if f != 0: bits.append("DEF %+d" % f)
			return [Bridge.t("Dibanding yang dipakai") + ": " + (" · ".join(bits) if not bits.is_empty() else "="), GREEN if a + f > 0 else (RED if a + f < 0 else DIM)]
	return [Bridge.t("Slot ini masih kosong"), GREEN]

# ---------------------------------------------------------------- gambar utama

func _process(_dt: float) -> void:
	if not visible:
		return
	if str(hud.get("panel")) != panel_id:
		close()
		return
	size = hud.call("_sz")
	var now := Time.get_ticks_msec()
	if not _wait.is_empty() and not Bridge.service_busy and now - _open_at > 150:
		var w := _wait
		_wait = []
		_last_op = str(w[0])
		main.call(panel_id + "_send", str(w[0]), w[1])
	# tombol + dan − yang ditahan mengulang sendiri
	for k in _touch:
		var t: Dictionary = _touch[k]
		if bool(t.get("rep", false)) and now - int(t["at"]) > 380 and now - int(t.get("last", 0)) > 55:
			t["last"] = now
			t["done"] = true
			_act(str(t["hit"][1]), t["hit"][2])
	if mode == "AUCTION" and not d.is_empty() and now > _refresh_at and _touch.is_empty() and ask.is_empty():
		_refresh_at = now + 60000
		send("open")
	var l := _left_rect()
	var top := _left_top()
	_cl.position = l.position + Vector2(0, top)
	_cl.size = Vector2(l.size.x, l.size.y - top - 6)
	var b := _bag_rect()
	_cb.visible = _has_bag()
	_cb.position = b.position + Vector2(0, 88)
	_cb.size = Vector2(b.size.x, b.size.y - 94)
	_ca.position = Vector2.ZERO
	_ca.size = size
	_ca.visible = not ask.is_empty()
	_ca.queue_redraw()
	_cn.size = size
	_cn.visible = str(_note[0]) != "" and now - int(_note[2]) < 3200
	_cn.queue_redraw()
	queue_redraw()
	_cl.queue_redraw()
	_cb.queue_redraw()

func _has_bag() -> bool:
	return not (mode == "AUCTION" and tab != "sales")

## Tinggi baris saringan dan kepala di atas daftar kiri.
func _left_top() -> float:
	if mode == "STORE":
		return 148.0
	return 48.0 if not _cats().is_empty() else (44.0 if mode == "AUCTION" or shop == "SELL" or tab == "back" else 4.0)

## Latar, judul, tab, saldo, dan tombol tutup; sama untuk semua jendela.
func _draw_header() -> void:
	_hits["M"] = []
	draw_rect(Rect2(Vector2.ZERO, size), Color(0.0, 0.01, 0.03, 0.62))
	var f := _frame()
	_box(self, f, Color(0.030, 0.055, 0.105, 0.975), Color(LINE, 0.55), 18, 2)
	_box(self, Rect2(f.position + Vector2(3, 3), Vector2(f.size.x - 6, HEAD_H - 10)), Color(0.08, 0.14, 0.25, 0.9), Color(0, 0, 0, 0), 15)
	var ttl: Array = TITLES.get(shop if mode == "SHOP" else mode, ["", ""])
	_t(self, f.position + Vector2(20, 30), Bridge.t(ttl[0]).to_upper(), 20, GOLD, 300)
	_t(self, f.position + Vector2(20, 51), Bridge.t(ttl[1]), 10, DIM, 330)
	# tab
	var x := f.position.x + 365.0
	for t in _tabs():
		var lab := Bridge.t(str(t[1]))
		var n := _count(str(t[0]))
		if n > 0:
			lab += "  %d" % n
		var w := minf(_w(lab, _fs(14)) + 30.0, 210.0)
		var on: bool = tab == str(t[0])
		_button(self, "M", Rect2(x, f.position.y + 11, w, 40), lab, "tab", t[0], "gold" if on else ("green" if str(t[0]) == "results" and n > 0 else "ghost"))
		x += w + 8.0
	# saldo
	var gx := f.end.x - 64.0
	var gt := _g(gold()) + " G"
	var gw := _w(gt, _fs(16)) + 28.0
	_box(self, Rect2(gx - gw, f.position.y + 13, gw, 36), Color(0.02, 0.03, 0.06, 0.8), Color(GOLD, 0.5), 10)
	_t(self, Vector2(gx - gw, f.position.y + 38), gt, 16, GOLD, gw, 1)
	if shop in ["MALL", "MERCHANT"] and mode == "SHOP":
		var dt := _g(int(d.get("dia", 0))) + " ◆"
		var dw := _w(dt, _fs(16)) + 28.0
		_box(self, Rect2(gx - gw - dw - 8, f.position.y + 13, dw, 36), Color(0.02, 0.03, 0.06, 0.8), Color(0.5, 0.9, 1.0, 0.5), 10)
		_t(self, Vector2(gx - gw - dw - 8, f.position.y + 38), dt, 16, Color(0.6, 0.93, 1.0), dw, 1)
	if (d.get("work") is Dictionary) and mode in ["ENHANCE", "MELT"]:
		var pt := _g(int(d["work"].get("pts", 0))) + " " + Bridge.t("Poin Tempa")
		var pw := _w(pt, _fs(15)) + 28.0
		_box(self, Rect2(gx - gw - pw - 8, f.position.y + 13, pw, 36), Color(0.02, 0.03, 0.06, 0.8), Color(1.0, 0.6, 0.35, 0.6), 10)
		_t(self, Vector2(gx - gw - pw - 8, f.position.y + 38), pt, 15, Color(1.0, 0.75, 0.5), pw, 1)
	# tutup
	var c := Vector2(f.end.x - 32, f.position.y + 31)
	draw_circle(c, 19, Color(0.5, 0.14, 0.18, 0.95))
	draw_arc(c, 19, 0, TAU, 32, Color(1, 0.75, 0.75, 0.8), 1.5, true)
	for k in [Vector2(7, 7), Vector2(7, -7)]:
		draw_line(c - k, c + k, Color(1, 1, 1), 3.0, true)
	(_hits["M"] as Array).append([Rect2(c - Vector2(26, 26), Vector2(52, 52)), "close", null])

func _draw() -> void:
	if hud == null:
		return
	_draw_header()
	var f := _frame()
	if d.is_empty():
		_t(self, Vector2(f.position.x, f.get_center().y), Bridge.t("Memuat") + "…", 22, LINE, f.size.x, 1)
		return
	_draw_left_head()
	if _has_bag():
		_draw_bag_head()
	elif not _wide():
		_draw_lot()
	if not _wide():
		_draw_bar()
	if Bridge.service_busy:
		draw_arc(Vector2(f.get_center().x, f.position.y + HEAD_H - 4), 9, Time.get_ticks_msec() * 0.01, Time.get_ticks_msec() * 0.01 + 4.2, 20, GOLD, 3.0, true)

func _count(t: String) -> int:
	match t:
		"back": return (d.get("back", []) as Array).size()
		"bids": return (d.get("mine", []) as Array).size()
		"sales": return (d.get("sales", []) as Array).size()
		"results", "auction": return int(d.get("box", 0))
	return 0

func _draw_left_head() -> void:
	var l := _left_rect()
	_box(self, l, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	var y := l.position.y + 6.0
	if mode == "STORE":
		_draw_store_head(l)
		y += 100.0
	var cs := _cats()
	if not cs.is_empty():
		var bw := 0.0
		if mode == "AUCTION" or shop == "SMITH":
			bw = 150.0
			_button(self, "M", Rect2(l.end.x - bw - 6, y, bw, 36), ("✔ " if fit_only else "") + Bridge.t("Cocok untukku"), "fit", null, "blue" if fit_only else "ghost")
		var w := (l.size.x - 12.0 - bw - (cs.size() - 1 + (1 if bw > 0.0 else 0)) * 5.0) / cs.size()
		for i in cs.size():
			_button(self, "M", Rect2(l.position.x + 6 + i * (w + 5.0), y, w, 36), Bridge.t(str(cs[i][1])), "cat", cs[i][0], "gold" if cat == str(cs[i][0]) else "ghost")
	else:
		var hint := ""
		if mode == "AUCTION":
			hint = {"bids": "Lelang yang kamu tawar. Gold kembali otomatis bila tersalip.", "sales": "Lelang milikmu", "results": "Gold dan barang yang menunggu diambil"}.get(tab, "")
		elif tab == "back":
			hint = "Barang yang baru dijual bisa dibeli kembali dengan harga yang sama"
		elif shop == "SELL":
			hint = "Barang yang akan dijual · ketuk untuk membatalkan"
		_t(self, Vector2(l.position.x + 14, y + 25), Bridge.t(hint) + ("  %d / %d" % [_count("sales"), int(d.get("maxSales", 10))] if tab == "sales" else ""), 13, LINE, l.size.x - (240.0 if tab == "results" else 28.0))
		if tab == "results" and _count("results") > 0:
			_button(self, "M", Rect2(l.end.x - 206, y, 200, 36), Bridge.t("AMBIL SEMUA"), "collect", -1, "green")

func _draw_store_head(l: Rect2) -> void:
	var w := (l.size.x - 30.0) * 0.5
	# kapasitas barang
	var a := Rect2(l.position + Vector2(10, 8), Vector2(w, 88))
	var g := Rect2(a.end.x + 10, a.position.y, w, 88)
	for r in [a, g]:
		_box(self, r, Color(0.08, 0.14, 0.24, 0.95), Color(LINE, 0.25), 10)
	var used := int(d.get("used", 0))
	var cap := int(d.get("cap", 40))
	_t(self, a.position + Vector2(12, 24), Bridge.t("Slot barang"), 12, LINE, 180)
	_t(self, a.position + Vector2(0, 24), "%d / %d" % [used, cap], 14, Color(1, 1, 1), a.size.x - 12, 2)
	_meter(Rect2(a.position + Vector2(12, 34), Vector2(a.size.x - 24, 8)), float(used) / cap, Color(0.4, 0.78, 1.0))
	var uc := int(d.get("upCost", 0))
	_button(self, "M", Rect2(a.position + Vector2(12, 49), Vector2(a.size.x - 24, 32)), (Bridge.t("PERLUAS +%d slot") % int(d.get("step", 20)) + "  ·  %s G" % _short(uc)) if uc > 0 else Bridge.t("Sudah tingkat tertinggi"), "up", "slot", "blue", uc > 0 and gold() >= uc)
	# simpanan Gold
	var v := int(d.get("vault", 0))
	var vc := int(d.get("vaultCap", 1))
	_t(self, g.position + Vector2(12, 24), Bridge.t("Simpanan Gold"), 12, LINE, 150)
	_t(self, g.position + Vector2(0, 24), "%s / %s" % [_short(v), _short(vc)], 14, GOLD, g.size.x - 12, 2)
	_meter(Rect2(g.position + Vector2(12, 34), Vector2(g.size.x - 24, 8)), float(v) / vc, GOLD)
	var bw := (g.size.x - 36.0) / 3.0
	_button(self, "M", Rect2(g.position + Vector2(12, 49), Vector2(bw, 32)), Bridge.t("SETOR"), "gold", 1, "green", gold() > 0 and v < vc)
	_button(self, "M", Rect2(g.position + Vector2(18 + bw, 49), Vector2(bw, 32)), Bridge.t("TARIK"), "gold", -1, "blue", v > 0)
	_button(self, "M", Rect2(g.position + Vector2(24 + bw * 2, 49), Vector2(bw, 32)), Bridge.t("NAIKKAN BATAS"), "up", "gold", "ghost", int(d.get("vaultCost", 0)) > 0 and gold() >= int(d.get("vaultCost", 0)))

func _meter(r: Rect2, f: float, col: Color) -> void:
	_box(self, r, Color(0, 0, 0, 0.55), Color(0, 0, 0, 0), 4)
	if f > 0.0:
		_box(self, Rect2(r.position, Vector2(maxf(8.0, r.size.x * clampf(f, 0.0, 1.0)), r.size.y)), RED if f >= 1.0 else col, Color(0, 0, 0, 0), 4)

func _empty(ci: Control, t: String) -> void:
	var words := Bridge.t(t).split("\n")
	for i in words.size():
		_t(ci, Vector2(10, ci.size.y * 0.42 + i * 28.0), words[i], 15 if i == 0 else 12, DIM, ci.size.x - 20, 1)

func _draw_left() -> void:
	_hits["L"] = []
	if d.is_empty():
		return
	var rows := _rows()
	var off := _cl.position
	if rows.is_empty():
		_max["L"] = 0.0
		var msg := "Tidak ada barang di kategori ini"
		if mode == "STORE":
			msg = "Gudang masih kosong\nPilih barang dari tasmu lalu tekan TITIPKAN"
		elif mode == "AUCTION":
			msg = {"bids": "Belum ada tawaran\nBuka JELAJAH, pilih barang, lalu tekan TAWAR", "sales": "Belum ada lelang\nPilih barang dari tasmu, atur harga, lalu tekan PASANG LELANG", "results": "Belum ada hasil\nGold penjualan dan barang yang dimenangkan muncul di sini"}.get(tab, msg)
		elif tab == "back":
			msg = "Belum ada barang yang dijual"
		elif shop == "SELL":
			msg = "Belum ada barang dipilih\nKetuk barang di tasmu untuk menambahkannya"
		_empty(_cl, msg)
		return
	if mode == "STORE":
		_grid(_cl, "L", rows)
		return
	var lines: bool = mode == "AUCTION" or shop == "SELL"
	var cols := 1 if lines else 2
	var h := 66.0 if lines else 76.0
	var w := (_cl.size.x - 12.0 - (cols - 1) * 8.0) / cols
	_max["L"] = maxf(0.0, ceilf(rows.size() / float(cols)) * (h + 6.0) - _cl.size.y)
	_scroll["L"] = clampf(_scroll["L"], 0.0, _max["L"])
	for i in rows.size():
		var e: Dictionary = rows[i]
		var r := Rect2(6 + (i % cols) * (w + 8.0), (i / cols) * (h + 6.0) - _scroll["L"], w, h)
		if r.end.y < 0.0 or r.position.y > _cl.size.y:
			continue
		var on: bool = str(sel.get("src", "")) == "L" and _uid(sel) == _uid(e)
		var c := _rar(e)
		_box(_cl, r, Color(0.16, 0.24, 0.36, 0.98) if on else Color(0.075, 0.125, 0.21, 0.95), GOLD if on else Color(c, 0.28), 11, 2 if on else 1)
		var ic := Rect2(r.position + Vector2(7, 6), Vector2(h - 12, h - 12))
		_cell_icon(_cl, ic, e)
		if mode == "AUCTION":
			_row_auction(e, r, ic.end.x + 10.0, i)
		else:
			_row_shop(e, r, ic.end.x + 10.0)
		if mode == "AUCTION" and tab == "results":
			continue
		(_hits["L"] as Array).append([Rect2(r.position + off, r.size), "row", e])

func _row_shop(e: Dictionary, r: Rect2, x: float) -> void:
	var w := r.end.x - x - 8.0
	var usable := bool(e.get("usable", true))
	_t(_cl, Vector2(x, r.position.y + 25), str(e.get("name", "")), 14, _rar(e).lightened(0.35) if str(e.get("k")) == "GEAR" else Color(1, 1, 1), w)
	if shop == "SELL" and tab == "buy":
		_t(_cl, Vector2(x, r.position.y + 50), Bridge.t("Harga jual") + " %s G" % _g(int(e.get("sell", 0))), 11, DIM, w)
		_t(_cl, Vector2(x, r.position.y + 41), "+%s G" % _short(_sell_total(e, int(e["n"]))), 16, GOLD, w, 2)
		return
	_t(_cl, Vector2(x, r.position.y + 45), _stats(e) + ("" if usable else "  ·  " + (Bridge.t("LV kurang") if str(e.get("job", "")) == "" else str(e["job"]))), 10, DIM if usable else Color(1.0, 0.62, 0.55, 0.9), w)
	if bool(e.get("owned", false)):
		_t(_cl, Vector2(x, r.position.y + 67), "✔ " + Bridge.t("Dimiliki"), 12, GREEN, w)
	else:
		var can: bool = int(d.get("dia", 0)) >= int(e.get("dia", 0)) if int(e.get("price", 0)) <= 0 else gold() >= int(e.get("price", 0))
		_t(_cl, Vector2(x, r.position.y + 67), _price(e), 13, (Color(0.6, 0.93, 1.0) if int(e.get("price", 0)) <= 0 else GOLD) if can else RED, w)

func _row_auction(e: Dictionary, r: Rect2, x: float, i: int) -> void:
	var e2 := r.end.x - 10.0
	if tab == "results":
		_t(_cl, Vector2(x, r.position.y + 28), str(e.get("name", "")) + ("  ×%d" % int(e["n"]) if int(e.get("n", 1)) > 1 else ""), 15, GOLD if str(e.get("k")) == "GOLD" else _rar(e).lightened(0.35), e2 - x - 170)
		_t(_cl, Vector2(x, r.position.y + 51), str(e.get("why", "")), 11, DIM, e2 - x - 170)
		_button(_cl, "L", Rect2(e2 - 140, r.position.y + 13, 140, 40), Bridge.t("AMBIL"), "collect", i, "green", true, _cl.position)
		return
	var pw := 190.0
	_t(_cl, Vector2(x, r.position.y + 26), str(e.get("name", "")), 14, _rar(e).lightened(0.35) if str(e.get("k")) == "GEAR" else Color(1, 1, 1), e2 - x - pw)
	var sub := "%s · %s" % [Bridge.t("sisa") + " " + _left_time(e), str(e.get("by", ""))]
	if str(e.get("k")) == "GEAR":
		sub = "LV %d · %s" % [int(e.get("lv", 1)), sub]
	_t(_cl, Vector2(x, r.position.y + 50), sub, 11, DIM, e2 - x - pw)
	var st := Bridge.t("%d tawaran") % int(e.get("bids", 0))
	var sc := DIM
	if bool(e.get("mine", false)):
		st = Bridge.t("Kamu tertinggi")
		sc = GREEN
	elif int(e.get("my", 0)) > 0:
		st = Bridge.t("Tersalip")
		sc = RED
	_t(_cl, Vector2(e2 - pw, r.position.y + 26), "%s G" % _short(int(e.get("price", 0))), 14, GOLD, pw, 2)
	var bo := int(e.get("buy", 0))
	_t(_cl, Vector2(e2 - pw, r.position.y + 50), st + ("  ·  " + _short(bo) + " G ⚡" if bo > 0 else ""), 11, sc, pw, 2)

## Kotak-kotak barang (gudang dan tas).
func _grid(ci: Control, reg: String, items: Array) -> void:
	var cols := maxi(4, int((ci.size.x - 6.0) / 88.0))
	var cw := (ci.size.x - 12.0 - (cols - 1) * 7.0) / cols
	_max[reg] = maxf(0.0, ceilf(items.size() / float(cols)) * (cw + 7.0) + 6.0 - ci.size.y)
	_scroll[reg] = clampf(_scroll[reg], 0.0, _max[reg])
	for i in items.size():
		var e: Dictionary = items[i]
		var r := Rect2(6 + (i % cols) * (cw + 7.0), 4 + (i / cols) * (cw + 7.0) - _scroll[reg], cw, cw)
		if r.end.y < 0.0 or r.position.y > ci.size.y:
			continue
		_cell_icon(ci, r, e)
		var src := "L" if reg == "L" else "B"
		if reg == "B" and mode in ["AUCTION", "STALL"] and unit_value(e) <= 0:
			_box(ci, r, Color(0, 0, 0, 0.6), Color(0, 0, 0, 0), 9)
			_t(ci, Vector2(r.position.x, r.get_center().y + 6), Bridge.t("terikat"), 10, DIM, r.size.x, 1)
		if str(sel.get("src", "")) == src and _uid(sel) == _uid(e) and not multi:
			_box(ci, r.grow(1), Color(1, 1, 1, 0.08), GOLD, 10, 3)
		if multi and (marks if reg == "B" else lmarks).has(e["k"] + ":" + _key(e)):
			_box(ci, r.grow(1), Color(0.3, 0.9, 0.5, 0.2), GREEN, 10, 3)
			ci.draw_circle(r.position + Vector2(r.size.x - 13, 13), 11, Color(0.12, 0.5, 0.25))
			_t(ci, Vector2(r.end.x - 24, r.position.y + 19), "✔", 11, Color(1, 1, 1), 22, 1)
		(_hits[reg] as Array).append([Rect2(r.position + ci.position, r.size), "cell", [src, e]])

func _bag_shown() -> Array:
	return bag_items().filter(func(e): return _in_cat(e, bag_cat))

func _draw_bag_head() -> void:
	var b := _bag_rect()
	_box(self, b, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	var verb: String = {"STORE": "ketuk untuk menyimpan", "AUCTION": "ketuk untuk melelang", "STALL": "ketuk untuk memajang"}.get(mode, "ketuk untuk menjual" if shop != "MALL" else "")
	var used := Bridge.bag_used()
	_t(self, b.position + Vector2(12, 28), Bridge.t("TASMU") + "  %d / %d" % [used, Bridge.bag_cap()], 14, RED if used >= Bridge.bag_cap() else LINE, 200)
	if verb != "":
		_t(self, b.position + Vector2(12, 28), Bridge.t(verb), 11, DIM, b.size.x - (190.0 if _can_multi() else 24.0), 2)
	if _can_multi():
		_button(self, "M", Rect2(b.end.x - 170, b.position.y + 6, 164, 34), ("✔ " if multi else "") + Bridge.t("PILIH BANYAK"), "multi", null, "blue" if multi else "ghost")
	var cs := [["all", "Semua"], ["use", "Konsumsi"], ["mat", "Bahan"], ["gear", "Perlengkapan"]]
	var w := (b.size.x - 12.0 - 15.0) / 4.0
	for i in 4:
		_button(self, "M", Rect2(b.position.x + 6 + i * (w + 5.0), b.position.y + 46, w, 34), Bridge.t(str(cs[i][1])), "bcat", cs[i][0], "gold" if bag_cat == str(cs[i][0]) else "ghost")

func _can_multi() -> bool:
	return mode == "STORE" or (mode == "SHOP" and not (shop in ["MALL", "SELL"]))

func _draw_bag() -> void:
	_hits["B"] = []
	if d.is_empty():
		return
	var l := _bag_shown()
	if l.is_empty():
		_max["B"] = 0.0
		_empty(_cb, "Tidak ada barang di kategori ini")
		return
	_grid(_cb, "B", l)

## Rincian lelang terpilih di panel kanan.
func _draw_lot() -> void:
	var b := _bag_rect()
	_box(self, b, Color(0.05, 0.09, 0.16, 0.85), Color(LINE, 0.18), 12)
	if sel.is_empty():
		_t(self, Vector2(b.position.x + 12, b.get_center().y - 40), Bridge.t("Pilih lelang di kiri untuk melihat rinciannya"), 14, DIM, b.size.x - 24, 1)
		var lines := ["1.  " + Bridge.t("TAWAR: pasang harga. Bila tersalip, Gold kembali ke HASIL."), "2.  " + Bridge.t("BELI LANGSUNG: bayar harga penuh, barang langsung jadi milikmu."), "3.  " + Bridge.t("LELANGKU: jual barangmu sendiri, potongan %d%% dari harga laku.") % int(d.get("tax", 5)),
			Bridge.t("Penjual dan penawar lain masih NPC sampai mode online tersedia.")]
		for i in lines.size():
			_t(self, Vector2(b.position.x + 24, b.get_center().y + i * 30.0), lines[i], 11, DIM if i < 3 else Color(LINE, 0.8), b.size.x - 48)
		return
	var ic := Rect2(b.position + Vector2(16, 16), Vector2(104, 104))
	_cell_icon(self, ic, sel)
	var x := ic.end.x + 16.0
	var w := b.end.x - x - 14.0
	_t(self, Vector2(x, ic.position.y + 24), str(sel.get("name", "")), 18, _rar(sel).lightened(0.35) if str(sel.get("k")) == "GEAR" else Color(1, 1, 1), w)
	_t(self, Vector2(x, ic.position.y + 50), _stats(sel), 12, Color(1, 1, 1, 0.85), w)
	var cmp := _compare(sel)
	if not cmp.is_empty():
		_t(self, Vector2(x, ic.position.y + 74), cmp[0], 12, cmp[1], w)
	if str(sel.get("k")) == "GEAR":
		_t(self, Vector2(x, ic.position.y + 98), Bridge.t(str(RAR_NAME.get(str(sel.get("rarity")), ""))) + ("  ·  ✔ " + Bridge.t("Dimiliki") if bool(sel.get("owned", false)) else ""), 12, _rar(sel), w)
	var rows := [["Harga saat ini", "%s G" % _g(int(sel.get("price", 0))), GOLD], ["Jumlah tawaran", str(int(sel.get("bids", 0))), Color(1, 1, 1)], ["Beli langsung", "%s G" % _g(int(sel.get("buy", 0))), Color(1, 1, 1)],
		["Harga pasar", "± %s G" % _g(int(sel.get("val", 0))), Color(1, 1, 1)], ["Penjual", str(sel.get("by", "")), Color(1, 1, 1)], ["Berakhir dalam", _left_time(sel), Color(1, 1, 1)]]
	if int(sel.get("my", 0)) > 0:
		rows.insert(1, ["Tawaranmu", "%s G · %s" % [_g(int(sel["my"])), Bridge.t("Kamu tertinggi") if bool(sel.get("mine", false)) else Bridge.t("Tersalip")], GREEN if bool(sel.get("mine", false)) else RED])
	var rh := minf(36.0, (b.end.y - ic.end.y - 20.0) / rows.size())
	for i in rows.size():
		var y := ic.end.y + 14.0 + i * rh
		if i % 2 == 0:
			_box(self, Rect2(b.position.x + 10, y, b.size.x - 20, rh), Color(1, 1, 1, 0.045), Color(0, 0, 0, 0), 6)
		_t(self, Vector2(b.position.x + 22, y + rh * 0.68), Bridge.t(rows[i][0]), 13, LINE, 200)
		_t(self, Vector2(b.position.x + 22, y + rh * 0.68), rows[i][1], 14, rows[i][2], b.size.x - 44, 2)

# ---------------------------------------------------------------- baris aksi

func _stepper(r: Rect2, label: String, val: String, id: String, big := false) -> void:
	_t(self, r.position + Vector2(0, 15), label, 11, LINE, r.size.x, 1)
	var y := r.position.y + 22.0
	var bw := 44.0
	var x := r.position.x
	var ends := r.end.x
	if big:
		_button(self, "M", Rect2(x, y, bw, 44), "−10", id, -10)
		_button(self, "M", Rect2(ends - bw, y, bw, 44), "+10", id, 10)
		x += bw + 5
		ends -= bw + 5
	_button(self, "M", Rect2(x, y, bw, 44), "−", id, -1)
	_button(self, "M", Rect2(ends - bw, y, bw, 44), "+", id, 1)
	var m := Rect2(x + bw + 5, y, ends - x - bw * 2 - 10, 44)
	_box(self, m, Color(0.015, 0.03, 0.06, 0.95), Color(LINE, 0.4), 8)
	_t(self, Vector2(m.position.x + 4, y + 30), val, 16, Color(1, 1, 1), m.size.x - 8, 1)

func _draw_bar() -> void:
	var r := _bar_rect()
	_box(self, r, Color(0.075, 0.13, 0.225, 0.97), Color(GOLD, 0.35), 14)
	if multi and mode in ["SHOP", "STORE"] and not (tab == "back"):
		_draw_bar_multi(r)
		return
	if sel.is_empty():
		var hint := "Ketuk barang untuk membeli atau menjual"
		if mode == "STORE":
			hint = "Ketuk barang di gudang untuk mengambil, atau barang di tas untuk menyimpan"
		elif mode == "AUCTION":
			hint = "Pilih barang dari tasmu untuk dilelang" if tab == "sales" else "Pilih lelang untuk menawar atau membeli langsung"
		elif shop == "MALL":
			hint = "Pilih barang yang ingin dibeli"
		elif tab == "back":
			hint = "Pilih barang yang ingin dibeli kembali"
		_t(self, Vector2(r.position.x, r.get_center().y + 7), Bridge.t(hint), 15, DIM, r.size.x, 1)
		return
	var ic := Rect2(r.position + Vector2(12, 14), Vector2(r.size.y - 28, r.size.y - 28))
	_cell_icon(self, ic, sel, false)
	var x := ic.end.x + 14.0
	var nw := 330.0
	if mode == "AUCTION" and tab == "sales":
		nw = 210.0
	var from_bag: bool = str(sel.get("src")) == "B"
	_t(self, Vector2(x, r.position.y + 34), str(sel.get("name", "")), 16, _rar(sel).lightened(0.35) if str(sel.get("k")) == "GEAR" else Color(1, 1, 1), nw)
	_t(self, Vector2(x, r.position.y + 60), _stats(sel), 11, Color(1, 1, 1, 0.8), nw)
	var cmp := _compare(sel) if not from_bag else []
	if not cmp.is_empty():
		_t(self, Vector2(x, r.position.y + 84), cmp[0], 11, cmp[1], nw)
	elif int(sel.get("n", 1)) > 1:
		_t(self, Vector2(x, r.position.y + 84), Bridge.t("Punya %d") % int(sel["n"]), 11, DIM, nw)
	elif sel.has("have"):
		_t(self, Vector2(x, r.position.y + 84), Bridge.t("Di tas: %d") % int(sel["have"]), 11, DIM, nw)
	x += nw + 14.0
	var bx := r.end.x - 14.0
	if mode == "AUCTION":
		if tab == "sales":
			if from_bag:
				_draw_form(r, x, bx)
			else:
				_button(self, "M", Rect2(bx - 260, r.position.y + 36, 260, 56), Bridge.t("BATALKAN LELANG"), "cancel", null, "red", int(sel.get("bids", 0)) == 0)
				_t(self, Vector2(x, r.get_center().y + 6), Bridge.t("Sudah ada penawar, tunggu sampai berakhir") if int(sel.get("bids", 0)) > 0 else Bridge.t("Belum ada penawar"), 13, DIM, bx - 280 - x)
			return
		var own: bool = bool(sel.get("owned", false))
		var mine: bool = bool(sel.get("mine", false))
		_stepper(Rect2(x, r.position.y + 20, 330, 70), Bridge.t("Tawaranmu (paling sedikit %s G)") % _short(int(sel.get("next", 0))), "%s G" % _g(bid), "bid")
		_button(self, "M", Rect2(bx - 470, r.position.y + 38, 225, 56), Bridge.t("KAMU TERTINGGI") if mine else Bridge.t("TAWAR"), "dobid", null, "blue", not mine and gold() >= bid and not own)
		_button(self, "M", Rect2(bx - 235, r.position.y + 38, 235, 56), Bridge.t("SUDAH PUNYA") if own else Bridge.t("BELI LANGSUNG"), "buyout", null, "gold", gold() >= int(sel.get("buy", 0)) and not own)
		_t(self, Vector2(bx - 235, r.position.y + 28), "%s G" % _g(int(sel.get("buy", 0))), 13, GOLD, 235, 1)
		return
	var mq := _max_qty()
	var one: bool = mq <= 1 and (from_bag or str(sel.get("k")) == "GEAR" or tab == "back" or mode == "STORE")
	if not one:
		_stepper(Rect2(x, r.position.y + 20, 320, 70), Bridge.t("Jumlah"), str(qty), "qty", true)
		_button(self, "M", Rect2(x + 328, r.position.y + 42, 74, 44), Bridge.t("MAKS"), "qmax")
	var total := ""
	var col := GOLD
	var act := ["", "", "gold", true]      # tulisan, aksi, gaya, aktif
	if mode == "STORE":
		act = [Bridge.t("TITIPKAN"), "put", "green", true] if from_bag else [Bridge.t("AMBIL"), "take", "blue", not bool(sel.get("owned", false))]
		if not from_bag and bool(sel.get("owned", false)):
			total = Bridge.t("Karakter ini sudah punya barang yang sama")
			col = RED
	elif from_bag:
		if shop == "MALL":
			_t(self, Vector2(x, r.get_center().y + 6), Bridge.t("Jual barang lewat menu DAGANG atau pedagang kota"), 13, DIM, bx - x, 2)
			return
		var v := _sell_total(sel, qty)
		total = "+%s G" % _g(v)
		act = [Bridge.t("JUAL"), "sell", "green", v > 0]
	elif tab == "back":
		total = "−%s G" % _g(int(sel.get("price", 0)))
		act = [Bridge.t("BELI KEMBALI"), "back", "gold", gold() >= int(sel.get("price", 0)) and not bool(sel.get("owned", false))]
	else:
		var dia: bool = int(sel.get("price", 0)) <= 0
		var cost := (int(sel.get("dia", 0)) if dia else int(sel.get("price", 0))) * qty
		var can: bool = (int(d.get("dia", 0)) if dia else gold()) >= cost
		total = "−%s %s" % [_g(cost), "◆" if dia else "G"]
		col = (Color(0.6, 0.93, 1.0) if dia else GOLD) if can else RED
		var own2 := bool(sel.get("owned", false))
		act = [Bridge.t("BELI") if can else Bridge.t("KURANG"), "buy", "gold", can]
		if not can:
			total = Bridge.t("Kurang %s") % (_g(cost - (int(d.get("dia", 0)) if dia else gold())) + (" ◆" if dia else " G"))
		if own2:
			# sudah dimiliki (misalnya baru dibeli): bisa langsung dipakai dari sini
			var worn: bool = (main.call("worn") as Dictionary).values().has(str(sel["id"]))
			total = "✔ " + Bridge.t("Dimiliki")
			col = GREEN
			act = [Bridge.t("SEDANG DIPAKAI") if worn else Bridge.t("PAKAI"), "wear", "green", not worn and bool(sel.get("usable", true))]
	_t(self, Vector2(bx - 250, r.position.y + 34), total, 17, col, 250, 1)
	_button(self, "M", Rect2(bx - 250, r.position.y + 48, 250, 62), act[0], act[1], null, act[2], act[3])

## Formulir pasang lelang: jumlah, harga awal, harga beli langsung, lama, biaya, dan perkiraan hasil.
func _draw_form(r: Rect2, x: float, bx: float) -> void:
	var v := unit_value(sel) * qty
	if v <= 0:
		_t(self, Vector2(x, r.get_center().y + 6), Bridge.t("Barang ini terikat dan tidak bisa dilelang."), 14, RED, bx - x, 1)
		return
	var bw := 215.0
	var w := (bx - bw - 14.0 - x - 3 * 12.0)
	var stack: bool = int(sel.get("n", 1)) > 1
	var cw := w / (4.0 if stack else 3.0) - (0.0 if stack else 4.0)
	if stack:
		_stepper(Rect2(x, r.position.y + 8, cw, 70), Bridge.t("Jumlah"), str(qty), "fqty")
		x += cw + 12
	_stepper(Rect2(x, r.position.y + 8, cw, 70), Bridge.t("Harga awal"), _short(int(form["start"])), "fstart")
	x += cw + 12
	_stepper(Rect2(x, r.position.y + 8, cw, 70), Bridge.t("Beli langsung"), _short(int(form["buy"])), "fbuy")
	x += cw + 12
	_t(self, Vector2(x, r.position.y + 23), Bridge.t("Lama lelang"), 11, LINE, cw, 1)
	for i in 3:
		_button(self, "M", Rect2(x + i * (cw / 3.0), r.position.y + 30, cw / 3.0 - 4, 44), Bridge.t("%d jam") % HOURS[i], "fh", i, "gold" if int(form["h"]) == i else "ghost")
	var fee := fee_of()
	var net := int(form["buy"]) - int(form["buy"]) * int(d.get("tax", 5)) / 100
	_t(self, Vector2(r.position.x + r.size.y + 238, r.end.y - 14), Bridge.t("Harga pasar ± %s G  ·  biaya pasang %s G  ·  potongan laku %d%%") % [_short(v), _short(fee), int(d.get("tax", 5))], 11, DIM, bx - bw - r.position.x - r.size.y - 250)
	var ratio := float(form["buy"]) / maxf(1.0, v)
	var tip: Array = ["Cepat laku", GREEN] if ratio <= 1.0 else (["Harga wajar", GOLD] if ratio <= 1.15 else ["Sulit laku", RED])
	_t(self, Vector2(bx - bw, r.position.y + 24), "≈ +%s G" % _short(net), 14, GOLD, bw, 1)
	_t(self, Vector2(bx - bw, r.position.y + 45), Bridge.t(tip[0]), 11, tip[1], bw, 1)
	var full := _count("sales") >= int(d.get("maxSales", 10))
	_button(self, "M", Rect2(bx - bw, r.position.y + 54, bw, 58), Bridge.t("LELANG PENUH") if full else Bridge.t("PASANG LELANG"), "post", null, "gold", gold() >= fee and not full)

func fee_of() -> int:
	return maxi(50, int(form["start"]) * (int(form["h"]) + 1) / 100)

func _marked() -> Array:
	return bag_items().filter(func(e): return marks.has(e["k"] + ":" + e["id"]))

func _draw_bar_multi(r: Rect2) -> void:
	_t(self, r.position + Vector2(16, 24), Bridge.t("Pilih cepat"), 12, LINE, 300)
	var x := r.position.x + 14.0
	var opts: Array = [["mat", "Bahan"]]
	for q in RAR.slice(0, 5):
		opts.append([q, str(RAR_NAME[q])])
	opts.append(["none", "Kosongkan"])
	var total := 0
	var l := _marked()
	for e in l:
		total += _sell_total(e, int(e["n"]))
	var bx := r.end.x - 14.0
	var w := (bx - 500.0 - x) / opts.size() - 6.0
	for i in opts.size():
		_button(self, "M", Rect2(x + i * (w + 6.0), r.position.y + 42, w, 54), Bridge.t(str(opts[i][1])), "quick", opts[i][0], "ghost", true)
		if str(opts[i][0]) in RAR:
			_box(self, Rect2(x + i * (w + 6.0) + 8, r.position.y + 88, w - 16, 3), hud.RARITY_COL[opts[i][0]], Color(0, 0, 0, 0), 1)
	var sx := bx - 490.0
	_t(self, Vector2(sx, r.position.y + 50), Bridge.t("%d jenis dipilih") % (l.size() + lmarks.size()), 14, Color(1, 1, 1), 230, 1)
	if mode == "SHOP":
		_t(self, Vector2(sx, r.position.y + 82), "+%s G" % _g(total), 19, GOLD, 230, 1)
		if int(d.get("rate", 100)) < 100:
			_t(self, Vector2(sx, r.position.y + 106), Bridge.t("Di luar kota: ongkos kurir %d%%") % (100 - int(d["rate"])), 10, RED, 230, 1)
	if mode == "STORE":
		_button(self, "M", Rect2(bx - 250, r.position.y + 10, 250, 52), Bridge.t("TITIPKAN") + ("  %d" % l.size() if not l.is_empty() else ""), "multi_go", null, "green", not l.is_empty())
		_button(self, "M", Rect2(bx - 250, r.position.y + 68, 250, 52), Bridge.t("AMBIL") + ("  %d" % lmarks.size() if not lmarks.is_empty() else ""), "multi_take", null, "blue", not lmarks.is_empty())
		return
	_button(self, "M", Rect2(bx - 250, r.position.y + 36, 250, 62), Bridge.t("JUAL"), "multi_go", null, "green", not l.is_empty())

func _draw_note() -> void:
	var t := str(_note[0])
	if t == "":
		return
	var age := (Time.get_ticks_msec() - int(_note[2])) / 1000.0
	var a := clampf(age * 8.0, 0.0, 1.0) * clampf((3.2 - age) * 3.0, 0.0, 1.0)
	var good: bool = _note[1]
	var w := clampf(_w(t, _fs(15)) + 84.0, 320.0, size.x - 200.0)
	var r := Rect2((size.x - w) * 0.5, _frame().position.y + 72.0 - 12.0 * (1.0 - clampf(age * 6.0, 0.0, 1.0)), w, 50)
	_box(_cn, r, Color(0.05, 0.22, 0.13, 0.97 * a) if good else Color(0.28, 0.07, 0.09, 0.97 * a), Color(GREEN if good else RED, a), 14, 2)
	_t(_cn, Vector2(r.position.x + 16, r.position.y + 33), "✔" if good else "✕", 17, Color(GREEN if good else RED, a), 28, 1)
	_t(_cn, Vector2(r.position.x + 48, r.position.y + 32), t, 14, Color(1, 1, 1, a), w - 64, 1)

func _draw_ask() -> void:
	if ask.is_empty():
		return
	_ca.draw_rect(Rect2(Vector2.ZERO, size), Color(0, 0, 0, 0.55))
	# daftar tombol sendiri: lapisan lain digambar ulang di frame yang sama dan mengosongkan daftarnya
	_hits["A"] = []
	var w := 620.0
	var r := Rect2((size.x - w) * 0.5, size.y * 0.5 - 130, w, 260)
	_box(_ca, r, Color(0.05, 0.09, 0.16, 0.99), GOLD, 16, 2)
	if ask.has("gold"):
		_t(_ca, r.position + Vector2(20, 44), Bridge.t("Setor Gold ke gudang") if int(ask["gold"]) > 0 else Bridge.t("Tarik Gold dari gudang"), 18, GOLD, w - 40, 1)
		_t(_ca, r.position + Vector2(20, 72), Bridge.t("Paling banyak %s G") % _g(int(ask["max"])), 12, DIM, w - 40, 1)
		var steps := [["−", -1], ["+1K", 1000], ["+10K", 10000], ["+100K", 100000], ["+1M", 1000000], [Bridge.t("SEMUA"), 0]]
		var bw := (w - 40.0 - 5 * 6.0) / 6.0
		_box(_ca, Rect2(r.position + Vector2(140, 84), Vector2(w - 280, 44)), Color(0.015, 0.03, 0.06, 0.95), Color(LINE, 0.4), 8)
		_t(_ca, r.position + Vector2(140, 114), "%s G" % _g(int(ask["n"])), 18, Color(1, 1, 1), w - 280, 1)
		for i in 6:
			_button(_ca, "A", Rect2(r.position.x + 20 + i * (bw + 6), r.position.y + 138, bw, 42), "0" if i == 0 else str(steps[i][0]), "gstep", steps[i][1])
	else:
		var lines: PackedStringArray = str(ask["t"]).split("\n")
		for i in lines.size():
			_t(_ca, r.position + Vector2(20, 64 + i * 34.0), lines[i], 17 if i == 0 else 13, Color(1, 1, 1) if i == 0 else DIM, w - 40, 1)
	_button(_ca, "A", Rect2(r.position + Vector2(20, 194), Vector2(w * 0.5 - 26, 50)), Bridge.t("BATAL"), "ask_no")
	_button(_ca, "A", Rect2(r.position + Vector2(w * 0.5 + 6, 194), Vector2(w * 0.5 - 26, 50)), Bridge.t(str(ask.get("ok", "YA"))), "ask_ok", null, "gold", not ask.has("gold") or int(ask["n"]) > 0)

# ---------------------------------------------------------------- sentuhan

const REPEAT := ["qty", "price", "bid", "fqty", "fstart", "fbuy"]

func press(idx: int, p: Vector2) -> void:
	var reg := "M" if ask.is_empty() else "A"
	if ask.is_empty():
		if Rect2(_cl.position, _cl.size).has_point(p):
			reg = "L"
		elif _cb.visible and Rect2(_cb.position, _cb.size).has_point(p):
			reg = "B"
	var hit: Array = []
	for h in _hits[reg]:
		if (h[0] as Rect2).has_point(p):
			hit = h
	_touch[idx] = {"pos": p, "start": p, "reg": reg, "hit": hit, "at": Time.get_ticks_msec(), "rep": not hit.is_empty() and str(hit[1]) in REPEAT}

func drag(idx: int, p: Vector2, rel: Vector2) -> void:
	if not _touch.has(idx):
		return
	var t: Dictionary = _touch[idx]
	t["pos"] = p
	if t["reg"] in ["L", "B"]:
		_scroll[t["reg"]] = clampf(float(_scroll[t["reg"]]) - rel.y, 0.0, float(_max[t["reg"]]))

func release(idx: int) -> void:
	if not _touch.has(idx):
		return
	var t: Dictionary = _touch[idx]
	_touch.erase(idx)
	if (t["hit"] as Array).is_empty() or bool(t.get("done", false)) or (t["pos"] as Vector2).distance_to(t["start"]) > 24.0:
		return
	_act(str(t["hit"][1]), t["hit"][2])

func _args() -> Dictionary:
	return {"k": sel.get("k"), "id": _key(sel), "n": qty}

## Harga dinaikkan/diturunkan kira-kira 5% lalu dibulatkan supaya angkanya rapi.
func _bump(v: int, dir: int) -> int:
	var s := maxi(1, int(pow(10, maxi(0, str(v).length() - 2))))
	if v / s < 20:
		s = maxi(1, s / 2)
	return maxi(1, (v / s + dir) * s) if v % s == 0 or dir > 0 else maxi(1, (v / s) * s)

func _act(id: String, arg: Variant) -> void:
	Bridge.vibrate(8)
	match id:
		"close":
			hud.set("panel", "")
			close()
		"tab":
			if str(arg) == "auction":
				open("AUCTION")
				return
			tab = str(arg)
			_scroll["L"] = 0.0
			multi = shop == "SELL" and tab == "buy" and mode == "SHOP"
			_pick({})
			if tab == "results":
				send("open")
		"cat":
			cat = str(arg)
			_scroll["L"] = 0.0
		"bcat":
			bag_cat = str(arg)
			_scroll["B"] = 0.0
		"fit": fit_only = not fit_only
		"multi":
			multi = not multi
			marks.clear()
			lmarks.clear()
			_pick({})
		"row":
			if shop == "SELL" and mode == "SHOP" and tab == "buy":
				marks.erase(str(arg["k"]) + ":" + str(arg["id"]))
			else:
				_pick(arg, "L")
		"cell":
			var e: Dictionary = arg[1]
			if str(arg[0]) == "L" and multi and mode == "STORE":
				var lk := str(e["k"]) + ":" + _key(e)
				if lmarks.has(lk):
					lmarks.erase(lk)
				elif bool(e.get("owned", false)):
					note(Bridge.t("Karakter ini sudah punya barang yang sama"), false)
				else:
					lmarks[lk] = true
				return
			if str(arg[0]) == "B" and multi:
				var k := str(e["k"]) + ":" + str(e["id"])
				if marks.has(k):
					marks.erase(k)
				elif mode == "STORE" or int(e.get("sell", 0)) > 0:
					marks[k] = true
				else:
					note(Bridge.t("Barang ini tidak laku dijual"), false)
			else:
				if mode == "SHOP" and str(arg[0]) == "B" and tab == "back":
					tab = "buy"
				_pick(e, str(arg[0]))
		"quick":
			if str(arg) == "none":
				marks.clear()
				lmarks.clear()
			else:
				var hit := bag_items().filter(func(e): return (_in_cat(e, "mat") if str(arg) == "mat" else str(e.get("rarity", "")) == str(arg) and int(e.get("plus", 0)) == 0) and (mode == "STORE" or int(e.get("sell", 0)) > 0))
				var all := not hit.is_empty() and hit.all(func(e): return marks.has(e["k"] + ":" + e["id"]))
				for e in hit:
					if all:
						marks.erase(e["k"] + ":" + e["id"])
					else:
						marks[e["k"] + ":" + e["id"]] = true
		"qty": qty = clampi(qty + int(arg), 1, _max_qty())
		"qmax": qty = _max_qty()
		"fqty":
			qty = clampi(qty + int(arg), 1, _max_qty())
			_reset_form()
		"fstart":
			form["start"] = _bump(int(form["start"]), int(arg))
			form["buy"] = maxi(int(form["buy"]), int(form["start"]))
		"fbuy":
			form["buy"] = maxi(int(form["start"]), _bump(int(form["buy"]), int(arg)))
		"fh": form["h"] = int(arg)
		"bid":
			bid = clampi(int(bid * (1.05 if int(arg) > 0 else 0.953)) + int(arg), int(sel.get("next", 1)), maxi(int(sel.get("next", 1)), int(sel.get("buy", 1))))
		"buy":
			var big: bool = int(sel.get("dia", 0)) > 0 or int(sel.get("price", 0)) * qty >= maxi(20000, gold() / 10)
			_confirm(big, Bridge.t("Beli %s?") % (str(sel["name"]) + (" ×%d" % qty if qty > 1 else "")) + "\n" + ("%s ◆" % _g(int(sel["dia"]) * qty) if int(sel.get("price", 0)) <= 0 else "%s G" % _g(int(sel["price"]) * qty)), "BELI", "buy", _args())
		"sell":
			var rare: bool = str(sel.get("rarity", "")) in ["EPIC", "LEGENDARY", "MYTH", "GOD"] or int(sel.get("plus", 0)) > 0
			_confirm(rare, Bridge.t("Jual %s?") % str(sel["name"]) + "\n+%s G" % _g(_sell_total(sel, qty)), "JUAL", "sell", {"items": [_args()]})
		"back": send("back", {"i": int(sel.get("i", -1))})
		"put": send("put", {"items": [_args()]})
		"take": send("take", _args())
		"multi_take":
			var out := []
			for e in d.get("items", []):
				if lmarks.has(str(e["k"]) + ":" + _key(e)):
					out.append({"k": e["k"], "id": _key(e), "n": e["n"]})
			send("take", {"items": out})
		"wear":
			main.call("equip_item", str(sel["id"]))
			note(Bridge.t("Dipakai") + ": " + str(sel["name"]))
		"multi_go":
			var items := _marked().map(func(e): return {"k": e["k"], "id": e["id"], "n": e["n"]})
			if mode == "STORE":
				send("put", {"items": items})
			else:
				var sum := 0
				var fine := 0
				for e in _marked():
					sum += _sell_total(e, int(e["n"]))
					if str(e.get("rarity", "")) in ["EPIC", "LEGENDARY", "MYTH", "GOD"] or int(e.get("plus", 0)) > 0:
						fine += 1
				_confirm(true, Bridge.t("Jual %d jenis barang?") % items.size() + "\n+%s G" % _g(sum) + ("\n" + Bridge.t("Termasuk %d barang Epic ke atas atau ber-enhance") % fine if fine > 0 else ""), "JUAL", "sell", {"items": items})
		"up":
			var slot: bool = str(arg) == "slot"
			var cost := int(d.get("upCost" if slot else "vaultCost", 0))
			_confirm(true, (Bridge.t("Perluas gudang +%d slot?") % int(d.get("step", 20)) if slot else Bridge.t("Naikkan batas Gold menjadi %s G?") % _g(int(d.get("vaultNext", 0)))) + "\n%s G" % _g(cost), "BELI", "up", {"what": arg})
		"gold":
			var m := mini(gold(), maxi(0, int(d.get("vaultCap", 0)) - int(d.get("vault", 0)))) if int(arg) > 0 else int(d.get("vault", 0))
			ask = {"gold": int(arg), "max": m, "n": m, "ok": "SETOR" if int(arg) > 0 else "TARIK"}
		"gstep":
			ask["n"] = 0 if int(arg) < 0 else (int(ask["max"]) if int(arg) == 0 else mini(int(ask["max"]), (0 if int(ask["n"]) == int(ask["max"]) else int(ask["n"])) + int(arg)))
		"dobid": send("bid", {"lot": sel.get("lot"), "n": bid})
		"buyout": _confirm(true, Bridge.t("Beli %s?") % str(sel["name"]) + "\n%s G" % _g(int(sel.get("buy", 0))), "BELI", "buyout", {"lot": sel.get("lot")})
		"post":
			_confirm(true, Bridge.t("Lelang %s?") % (str(sel["name"]) + (" ×%d" % qty if qty > 1 else "")) + "\n" + Bridge.t("Awal %s G · beli langsung %s G · %d jam") % [_g(int(form["start"])), _g(int(form["buy"])), HOURS[int(form["h"])]] + "\n" + Bridge.t("Biaya pasang %s G tidak kembali") % _g(fee_of()),
				"PASANG LELANG", "post", {"k": sel["k"], "id": sel["id"], "n": qty, "start": int(form["start"]), "buy": int(form["buy"]), "hours": HOURS[int(form["h"])]})
		"cancel": send("cancel", {"id": sel.get("sale")})
		"collect": send("collect", {"i": int(arg)})
		"ask_no": ask = {}
		"ask_ok":
			var a := ask
			ask = {}
			if a.has("gold"):
				send("gold", {"n": int(a["n"]) * int(a["gold"])})
			else:
				send(str(a["op"]), a["args"])

func _confirm(need: bool, t: String, ok: String, op: String, args: Dictionary) -> void:
	if need:
		ask = {"t": t, "ok": ok, "op": op, "args": args}
	else:
		send(op, args)
