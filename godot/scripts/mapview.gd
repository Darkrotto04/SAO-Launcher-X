extends RefCounted
## Tampilan peta di HUD: minimap, PETA AREA, PETA FLOOR (pulau dari gambar area asli), dan WORLD MAP.
## Semua bisa digeser satu jari dan diperbesar dengan cubit dua jari. Gambarnya dibuat tools/make_maps.py dari potret
## tegak lurus tiap area (godot/maps/, dibaca langsung sebagai berkas, bukan lewat impor).

const Floors = preload("res://scripts/floors.gd")
const Areas = preload("res://scripts/areas.gd")
const DIR := "res://maps/"
const GOLD := Color(1.0, 0.82, 0.36)
const KIND := {
	"leader": [Color(1.0, 0.76, 0.22), 0], "teleport": [Color(0.42, 0.76, 1.0), 1], "smith": [Color(0.72, 0.80, 0.90), 1], "shop": [Color(1.0, 0.66, 0.34), 1],
	"inn": [Color(0.46, 0.66, 1.0), 1], "bank": [Color(0.92, 0.88, 0.34), 1], "auction": [Color(1.0, 0.45, 0.40), 1], "temple": [Color(1.0, 0.94, 0.66), 1], "arena": [Color(1.0, 0.42, 0.38), 1],
	"bar": [Color(0.90, 0.58, 0.28), 2], "stable": [Color(0.92, 0.66, 0.38), 0], "guild": [Color(0.60, 0.70, 1.0), 2], "dock": [Color(0.34, 0.82, 0.92), 2],
	"villa": [Color(0.62, 0.88, 0.56), 4], "lore": [Color(0.92, 0.84, 0.66), 3], "home": [Color(1, 1, 1, 0.0), 6], "": [Color(1, 1, 1, 0.0), 9]}
const STAND := {"ROLE:BANK": "bank", "ROLE:AUCTION": "auction", "ROLE:MERCHANT": "shop", "ROLE:STABLE": "stable", "ROLE:PET": "stable", "ROLE:ALCHEMIST": "shop", "ROLE:SMITH": "smith"}
const STAND_NAME := {"ROLE:BANK": "Gudang Kota", "ROLE:AUCTION": "Balai Lelang", "ROLE:MERCHANT": "Saudagar", "ROLE:STABLE": "Kandang · Tunggangan & Pet", "ROLE:PET": "Toko Pet", "ROLE:ALCHEMIST": "Alkemis · Potion", "ROLE:SMITH": "Pandai Besi"}
const ZMAX := {"mini": 6.0, "lmap": 8.0, "fmap": 5.0, "wmap": 6.0}

var hud: Control
var main: Node
var ctl: Control                      # kanvas terpotong untuk peta besar
var meta := {}                        # maps.json
var views := {"lmap": [1.0, Vector2(0.5, 0.5)], "fmap": [1.0, Vector2(0.5, 0.5)], "wmap": [1.0, Vector2(0.5, 0.5)]}
var mini_z := 0.0                     # 0 = belum diatur (kota 2x, lapangan 1x)
var _tex := {}
var _poly := {}                       # id area -> [{n, k, p: PackedVector2Array, c, a}]
var npc_names := false                 # tombol NPC di PETA AREA menyala
var _shown := ""                      # panel dan area yang sedang ditampilkan
var _pinch := 0.0
var _bound := Rect2()                 # label harus muat di sini (minimap)
var _taken: Array = []                # kotak label yang sudah dipakai

func setup(h: Control, m: Node) -> void:
	hud = h
	main = m
	ctl = h.call("_clip", _draw_ctl)
	ctl.visible = false
	var f := FileAccess.open(DIR + "maps.json", FileAccess.READ)
	if f:
		var d = JSON.parse_string(f.get_as_text())
		if d is Dictionary:
			meta = d

func texture(id: String) -> Texture2D:
	if _tex.has(id):
		return _tex[id]
	var t: Texture2D = null
	if FileAccess.file_exists(DIR + id + ".webp"):
		var img := Image.new()
		if img.load_webp_from_buffer(FileAccess.get_file_as_bytes(DIR + id + ".webp")) == OK:
			img.generate_mipmaps()
			t = ImageTexture.create_from_image(img)
	# simpan paling banyak lima gambar supaya memori tidak menumpuk
	if _tex.size() >= 5:
		_tex.erase(_tex.keys()[0])
	_tex[id] = t
	return t

## Bayangan bangunan: tepi yang menghadap kanan bawah digeser sejauh [d] piksel.
func _shade(ci: CanvasItem, q: PackedVector2Array, c: Vector2, d: float) -> void:
	var off := Vector2(d, d)
	for i in q.size():
		var a := q[i]
		var b := q[(i + 1) % q.size()]
		var nm := (b - a).orthogonal()
		if nm.dot((a + b) * 0.5 - c) < 0.0:
			nm = -nm
		if nm.dot(off) > 0.5 and (b - a).length() > 1.0:
			ci.draw_colored_polygon(PackedVector2Array([a, b, b + off, a + off]), Color(0, 0, 0, 0.24))

func buildings(id: String) -> Array:
	if not _poly.has(id):
		var out := []
		var a: Dictionary = (meta.get("areas", {}) as Dictionary).get(id, {})
		for b in a.get("b", []):
			var raw: Array = b["p"]
			var pts := PackedVector2Array()
			for i in range(0, raw.size(), 2):
				pts.append(Vector2(raw[i], raw[i + 1]))
			var c := Vector2.ZERO
			for q in pts:
				c += q
			out.append({"n": str(b["n"]), "k": str(b["k"]), "p": pts, "c": c / pts.size(), "ok": not Geometry2D.triangulate_polygon(pts).is_empty()})
		for s in a.get("s", []):
			out.append({"n": str(s[0]), "k": str(s[1]), "p": PackedVector2Array(), "c": Vector2(s[2], s[3]), "ok": false})
		_poly.clear()
		_poly[id] = out
	return _poly[id]

# ---------------------------------------------------------------------------
# Bingkai dan sentuhan
# ---------------------------------------------------------------------------

func _aspect(p: String) -> float:
	if p == "lmap":
		var wd: Node3D = main.get("world")
		return float(wd.get("W")) / float(wd.get("H")) if wd else 1.4
	var t := texture("world" if p == "wmap" else "f%d" % int(hud.get("map_floor")))
	return float(t.get_width()) / t.get_height() if t else 1.48

## Persegi seluruh peta (setelah zoom dan geser) di koordinat ctl.
func full(p: String) -> Rect2:
	var s := ctl.size
	var asp := _aspect(p)
	var w := minf(s.x, s.y * asp)
	var base := Vector2(w, w / asp)
	var v: Array = views[p]
	var sz := base * float(v[0])
	return Rect2(s * 0.5 - (v[1] as Vector2) * sz, sz)

func _clamp(p: String) -> void:
	var v: Array = views[p]
	v[0] = clampf(float(v[0]), 1.0, float(ZMAX[p]))
	var f := full(p)
	var c: Vector2 = v[1]
	for ax in 2:
		var half := ctl.size[ax] * 0.5 / f.size[ax]
		c[ax] = 0.5 if half >= 0.5 else clampf(c[ax], half, 1.0 - half)
	v[1] = c

func zoom_at(p: String, k: float, at: Vector2) -> void:
	var f := full(p)
	var n := (at - f.position) / f.size
	var v: Array = views[p]
	var z0: float = v[0]
	v[0] = clampf(z0 * k, 1.0, float(ZMAX[p]))
	# titik di bawah jari tetap di tempatnya
	var f2 := full(p)
	v[1] = (v[1] as Vector2) + (f2.position + n * f2.size - at) / f2.size
	_clamp(p)

## Dipanggil HUD tiap gambar: menata kanvas untuk panel yang terbuka ("" = tutup).
func show_panel(p: String, r: Rect2) -> void:
	ctl.visible = p != ""
	if p == "":
		_shown = ""
		return
	ctl.position = r.position
	ctl.size = r.size
	var key := p + (str(main.get("area_id")) if p == "lmap" else str(hud.get("map_floor")) if p == "fmap" else "")
	if key != _shown:
		_shown = key
		views[p] = [1.0, Vector2(0.5, 0.5)]
	_clamp(p)
	ctl.queue_redraw()

func _btn(i: int) -> Rect2:
	return Rect2(ctl.size.x - 54, ctl.size.y - 108 + i * 52, 46, 46)

## Tombol NPC, hanya di PETA AREA: menampilkan nama pemberi quest (nama gedung disembunyikan supaya tidak ramai).
func _npc_btn() -> Rect2:
	return Rect2(ctl.size.x - 104, 10, 94, 42)

func press(p: Vector2) -> bool:
	var q := p - ctl.position
	if _panel() == "lmap" and _npc_btn().has_point(q):
		npc_names = not npc_names
		ctl.queue_redraw()
		return true
	for i in 2:
		if _btn(i).has_point(q):
			zoom_at(_panel(), 1.6 if i == 0 else 1.0 / 1.6, ctl.size * 0.5)
			return true
	return false

func _panel() -> String:
	return str(hud.get("panel"))

func drag(pts: Array, rel: Vector2) -> void:
	var p := _panel()
	if not views.has(p):
		return
	if pts.size() >= 2:
		var a: Vector2 = pts[0]
		var b: Vector2 = pts[1]
		var d := a.distance_to(b)
		if _pinch > 10.0:
			zoom_at(p, d / _pinch, (a + b) * 0.5 - ctl.position)
		_pinch = d
		views[p][1] = (views[p][1] as Vector2) - rel * 0.5 / full(p).size
	else:
		_pinch = 0.0
		views[p][1] = (views[p][1] as Vector2) - rel / full(p).size
	_clamp(p)

func release() -> void:
	_pinch = 0.0

## Cubit di minimap kecil.
func pinch_mini(d: float) -> void:
	if _pinch > 10.0:
		mini_z = clampf(_mini_zoom() * d / _pinch, 1.0, float(ZMAX["mini"]))
	_pinch = d

func _mini_zoom() -> float:
	if mini_z > 0.0:
		return mini_z
	var wd: Node3D = main.get("world")
	return 2.0 if wd and wd.get("town") != null else 1.0

func tap(p: Vector2) -> void:
	var pn := _panel()
	var q := p - ctl.position
	var f := full(pn)
	var n := (q - f.position) / f.size
	if not Rect2(0, 0, 1, 1).has_point(n):
		return
	match pn:
		"lmap":
			var wd: Node3D = main.get("world")
			hud.set("panel", "")
			main.call("walk_to", Vector3((n.x - 0.5) * float(wd.get("W")), 0, (n.y - 0.5) * float(wd.get("H"))))
		"fmap":
			_tap_floor(n)
		"wmap":
			_tap_world(n)

# ---------------------------------------------------------------------------
# Tulisan dan lambang
# ---------------------------------------------------------------------------

func _text(ci: CanvasItem, p: Vector2, t: String, size: int, col: Color, center := true) -> void:
	var font: Font = hud.get("_font")
	var w := font.get_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, -1, size).x
	var o := p - Vector2(w * 0.5 if center else 0.0, 0)
	ci.draw_string_outline(font, o, t, HORIZONTAL_ALIGNMENT_LEFT, -1, size, 6, Color(0.02, 0.03, 0.06, 0.85 * col.a))
	ci.draw_string(font, o, t, HORIZONTAL_ALIGNMENT_LEFT, -1, size, col)

## Label yang tidak menimpa label lain. false = tidak ada tempat.
func _label(ci: CanvasItem, p: Vector2, t: String, size: int, col: Color, force := false) -> bool:
	var font: Font = hud.get("_font")
	var sz := font.get_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, -1, size)
	var r := Rect2(p.x - sz.x * 0.5 - 3, p.y - size, sz.x + 6, size + 5)
	if _bound.size.x > 0.0 and not _bound.encloses(r):
		return false
	if not force:
		for q in _taken:
			if (q as Rect2).intersects(r):
				return false
	_taken.append(r)
	_text(ci, p, t, size, col)
	return true

## Nama tokoh di dekat tandanya: di bawah, atas, kanan, atau kiri; bila semua penuh tetap ditulis di bawah.
func _name_at(ci: CanvasItem, p: Vector2, t: String, size: int, col: Color) -> void:
	var w: float = (hud.get("_font") as Font).get_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, -1, size).x * 0.5 + 18.0
	for o in [Vector2(0, 15 + size), Vector2(0, -18), Vector2(w, size * 0.35), Vector2(-w, size * 0.35), Vector2(0, 32 + size), Vector2(0, -36)]:
		if _label(ci, p + o, t, size, col):
			return
	# ramai: cari tempat yang lebih jauh, dihubungkan dengan garis
	for r in [58.0, 78.0, 98.0, 120.0]:
		for i in 12:
			var o := Vector2.from_angle(PI * 0.5 + i * TAU / 12.0) * Vector2(r * 1.3, r)
			if _label(ci, p + o, t, size, col):
				ci.draw_line(p + o.normalized() * 13.0, p + o - Vector2(0, size * 0.35 + signf(o.y) * size * 0.6), Color(col, 0.7), 1.4, true)
				return
	_label(ci, p + Vector2(0, 15 + size), t, size, col, true)

func _badge(ci: CanvasItem, p: Vector2, kind: String, r: float) -> void:
	var tx: Texture2D = hud.call("_icon", "map_" + kind)
	ci.draw_circle(p, r + 2.0, Color(0.03, 0.05, 0.09, 0.9))
	if tx:
		ci.draw_texture_rect(tx, Rect2(p - Vector2(r, r) * 1.12, Vector2(r, r) * 2.24), false)
	else:
		ci.draw_circle(p, r, (KIND.get(kind, KIND[""])[0] as Color))
	ci.draw_arc(p, r + 1.0, 0, TAU, 24, KIND.get(kind, KIND[""])[0], 1.6, true)

# ---------------------------------------------------------------------------
# Minimap dan peta area
# ---------------------------------------------------------------------------

func draw_mini(ci: CanvasItem, r: Rect2) -> void:
	var wd: Node3D = main.get("world")
	if wd == null:
		return
	var W: float = wd.get("W")
	var H: float = wd.get("H")
	var asp := W / H
	var z := _mini_zoom()
	var w := maxf(r.size.x, r.size.y * asp) * z
	var fsz := Vector2(w, w / asp)
	var pp: Vector3 = (main.get("player") as Node3D).position
	var pos := r.get_center() - Vector2(pp.x / W + 0.5, pp.z / H + 0.5) * fsz
	for ax in 2:
		pos[ax] = clampf(pos[ax], r.end[ax] - fsz[ax], r.position[ax])
	_bound = r.grow_side(SIDE_BOTTOM, -24.0)
	_area(ci, wd, Rect2(pos, fsz), r, false, z)
	_bound = Rect2()

## Peta area aktif: gambar, bangunan, tanda quest, monster, dan pemain. clip = bagian yang boleh digambar.
func _area(ci: CanvasItem, wd: Node3D, f: Rect2, clip: Rect2, big: bool, z: float) -> void:
	var W: float = wd.get("W")
	var H: float = wd.get("H")
	var inside: bool = wd.get("is_interior") == true
	var id := str(main.get("area_id"))
	var tex: Texture2D = texture(id) if not inside else null
	if tex == null:
		tex = wd.get("minimap_tex")
	if tex:
		var tsz := Vector2(tex.get_width(), tex.get_height())
		var vis := f.intersection(clip)
		ci.draw_texture_rect_region(tex, vis, Rect2((vis.position - f.position) / f.size * tsz, vis.size / f.size * tsz), Color(1, 1, 1, 0.92))
	else:
		ci.draw_rect(clip, Color(0.02, 0.06, 0.1, 0.6))
	var k := f.size.x / W          # piksel per meter
	var o := f.get_center()
	var at := func(p: Vector3) -> Vector2:
		return o + Vector2(p.x, p.z) * k
	var area_clip := clip.grow(-3.0)
	_taken.clear()
	var tw = wd.get("town") if not inside else null
	# label tidak boleh menimpa pemain
	var pl: Node3D = main.get("player")
	var ppos: Vector2 = at.call(pl.position)
	_taken.append(Rect2(ppos - Vector2(9, 9), Vector2(18, 18)))
	if tw != null:
		var list := buildings(id)
		var badges := []
		for b in list:
			var info: Array = KIND.get(b["k"], KIND[""])
			var c: Vector2 = o + (b["c"] as Vector2) * k
			var pts: PackedVector2Array = b["p"]
			if big and pts.size() >= 3 and clip.grow(40.0 * k).has_point(c):
				var q := PackedVector2Array()
				for v in pts:
					q.append(o + v * k)
				var col: Color = info[0]
				# satu garis hitam tipis dan bayangan di sisi kanan bawah
				_shade(ci, q, c, clampf(k * 0.7, 1.0, 5.0))
				if col.a > 0.0 and b["ok"]:
					ci.draw_colored_polygon(q, Color(col, 0.26))
				q.append(q[0])
				ci.draw_polyline(q, Color(0.05, 0.04, 0.04, 0.85), 1.0 + minf(z, 4.0) * 0.12, true)
			if int(info[1]) < 6 and area_clip.has_point(c):
				badges.append([int(info[1]), c, b])
		# petugas yang melayani di alun-alun, bukan di dalam gedung
		var np: Node = main.get("npcs")
		if np and np.get("world") == wd:
			for e in np.get("entries"):
				var sk := str(STAND.get(str(e["id"]), ""))
				var c: Vector2 = at.call(e["pos"])
				# gedungnya sendiri sudah berikon: jangan digandakan
				if sk != "" and sk != "stable" and list.any(func(b): return str(b["k"]) == sk and (b["c"] as Vector2).distance_to(Vector2(e["pos"].x, e["pos"].z)) < 16.0) and str(e["id"]) != "ROLE:ALCHEMIST":
					continue
				if sk != "" and area_clip.has_point(c):
					badges.append([int(KIND[sk][1]), c, {"n": STAND_NAME.get(str(e["id"]), str(e["name"])), "k": sk}])
		badges.sort_custom(func(a: Array, b: Array) -> bool: return a[0] < b[0])
		var rad := clampf(7.0 + z * 1.6, 8.0, 15.0) if big else clampf(4.0 + z * 1.4, 6.0, 10.0)
		var placed := []
		for e in badges:
			var pr: int = e[0]
			if pr > (2 if big else 1) + int(z):
				continue
			var c: Vector2 = e[1]
			var near := false
			for q in placed:
				if (q as Vector2).distance_to(c) < rad * 1.7:
					near = true
			if near:
				continue
			placed.append(c)
			_badge(ci, c, str(e[2]["k"]), rad)
			_taken.append(Rect2(c - Vector2(rad, rad), Vector2(rad, rad) * 2.0))
		if (big or z >= 2.6) and not (big and npc_names):
			for e in badges:
				var c: Vector2 = e[1]
				if not c in placed or (int(e[0]) > 1 and z < 1.5):
					continue
				var nm := Bridge.t(str(e[2]["n"]))
				var fs := 14 if big else 11
				if big and z >= 2.0:
					fs = 16
				if area_clip.has_point(c + Vector2(0, rad + fs)):
					_label(ci, c + Vector2(0, rad + fs + 1), nm, fs, (KIND[str(e[2]["k"])][0] as Color).lightened(0.45))
		if big and z >= 3.2 and not npc_names:
			for b in list:
				if str(b["k"]) in ["home", ""] and str(b["n"]) != "":
					var c: Vector2 = o + (b["c"] as Vector2) * k
					if area_clip.has_point(c):
						_label(ci, c + Vector2(0, 5), Bridge.t(str(b["n"])), 12, Color(1, 1, 1, 0.85))
	elif not inside and big:
		var ar: Dictionary = wd.get("area")
		for zn in ar.get("zones", []):
			var c := f.position + Vector2(float(zn[1]), float(zn[2])) * f.size
			_label(ci, c, Bridge.t(str(zn[0])), 15, Color(1.0, 0.95, 0.8, 0.95))
	# NPC: hanya yang punya quest atau sedang dituju
	var nm: Node = main.get("npcs")
	if nm and nm.get("world") == wd:
		if big:
			# tanda didaftarkan lebih dulu supaya nama tidak menutupinya
			for e in nm.get("entries"):
				if str(e["mark"]) != "":
					_taken.append(Rect2((at.call(e["pos"]) as Vector2) + (Vector2(13, -13) if e.has("door") else Vector2.ZERO) - Vector2(12, 12), Vector2(24, 24)))
		for e in nm.get("entries"):
			var mk := str(e["mark"])
			var ep: Vector2 = at.call(e["pos"])
			# guru kelas pemain selalu terlihat bersama namanya, supaya mudah dicari saat mau naik kelas
			var guru := str(e["id"]) == "master_" + str(Bridge.session.get("cls", "")).to_lower()
			if guru and big and area_clip.has_point(ep):
				ci.draw_circle(ep, 15.0, Color(GOLD, 0.35))
				if mk == "":
					ci.draw_circle(ep, 6.0, GOLD)
				_name_at(ci, ep, str(e["name"]), 15, GOLD.lightened(0.3))
			if mk == "" or not area_clip.has_point(ep):
				continue
			if e.has("door"):
				ep += Vector2(13, -13) if big else Vector2(8, -8)
			var mc: Color = nm.MARK_COL.get(mk, Color(1, 1, 1))
			var ms := 24.0 if big else 17.0
			ci.draw_circle(ep, ms * 0.5, Color(0.02, 0.04, 0.08, 0.85))
			ci.draw_arc(ep, ms * 0.5, 0, TAU, 20, mc, 1.6, true)
			_text(ci, ep + Vector2(0, ms * 0.32), "!" if mk == "!" else "?", int(ms * 0.85), mc)
			if big and (npc_names or z >= 1.5) and not guru:
				_name_at(ci, ep, str(e["name"]), 15 if npc_names else 13, mc.lightened(0.4))
		for q in nm.get("pillars"):
			var c: Vector2 = at.call(q["pos"])
			if area_clip.has_point(c):
				ci.draw_circle(c, 6.0 if big else 4.0, GOLD)
		for q in nm.get("nodes"):
			var c: Vector2 = at.call(q["pos"])
			if float(q["back"]) <= 0.0 and area_clip.has_point(c):
				ci.draw_circle(c, 3.0 if big else 2.2, Color(0.5, 1.0, 0.55) if q["kind"] == "herb" else Color(1.0, 0.6, 0.3))
	if not inside:
		for g in wd.get("gates"):
			var gc := Color(1.0, 0.3, 0.3) if g["locked"] else (GOLD if g["city"] else Color(0.35, 0.85, 1.0))
			var c: Vector2 = at.call(g["pos"])
			if not area_clip.has_point(c):
				continue
			ci.draw_circle(c, 7.0 if big else 5.0, Color(0, 0, 0, 0.7))
			ci.draw_circle(c, 5.0 if big else 3.6, gc)
			if big:
				var tx := Vector2(clampf(c.x, clip.position.x + 70, clip.end.x - 70), c.y - 12 if c.y > clip.position.y + 30 else c.y + 24)
				_label(ci, tx, Areas.display_name(str(g["id"])), 14, gc.lightened(0.4), true)
	for a in main.get("duel").mates:
		var ac: Vector2 = at.call(a.position)
		if a.get("alive") and area_clip.has_point(ac):
			ci.draw_circle(ac, (3.6 if big else 2.6) if not (a.get("role") in ["TOWER", "CORE"]) else (6.0 if big else 4.2), Color(0.35, 0.72, 1.0))
	for m in main.get("monsters"):
		var mn: Node3D = m
		if not mn.get("alive"):
			continue
		var c: Vector2 = at.call(mn.position)
		if not area_clip.has_point(c):
			continue
		var rk: int = mn.get("rank") if not (mn.get("role") in ["TOWER", "CORE"]) else 1
		ci.draw_circle(c, (2.4 if big else 1.8) if rk == 0 else (6.0 if big else 4.0), Color(1.0, 0.3, 0.25) if rk == 0 else Color(1.0, 0.6, 0.1))
		if rk > 0 and big and z >= 1.5:
			_label(ci, c + Vector2(0, -9), Bridge.t(str((mn.get("stats") as Dictionary).get("name", ""))), 13, Color(1.0, 0.78, 0.5))
	# tujuan jalan otomatis
	var ng: Vector3 = main.get("nav_goal")
	if ng != Vector3.INF:
		var prev := ppos
		for q in pl.get("nav_path"):
			var c: Vector2 = at.call(q)
			if clip.has_point(c) and clip.has_point(prev):
				ci.draw_line(prev, c, Color(0.4, 1.0, 0.6, 0.85), 3.5 if big else 2.2, true)
			prev = c
		var g: Vector2 = at.call(ng)
		if area_clip.has_point(g):
			ci.draw_circle(g, 6.0 if big else 4.0, Color(0.4, 1.0, 0.6))
	var y: float = pl.get("yaw")
	var fd := Vector2(sin(y), cos(y))
	var sd := Vector2(fd.y, -fd.x)
	var ks := 1.7 if big else 1.05
	if clip.has_point(ppos):
		var tri := PackedVector2Array([ppos + fd * 9.0 * ks, ppos - fd * 6.0 * ks + sd * 6.0 * ks, ppos - fd * 3.0 * ks, ppos - fd * 6.0 * ks - sd * 6.0 * ks])
		ci.draw_colored_polygon(tri, Color(1, 1, 1))
		tri.append(tri[0])
		ci.draw_polyline(tri, Color(0.05, 0.15, 0.35), 1.6, true)

# ---------------------------------------------------------------------------
# Kanvas peta besar
# ---------------------------------------------------------------------------

func _draw_ctl() -> void:
	var p := _panel()
	if not views.has(p):
		return
	var clip := Rect2(Vector2.ZERO, ctl.size)
	var f := full(p)
	var z: float = views[p][0]
	_taken.clear()
	if p != "lmap":
		ctl.draw_rect(clip, Color("14426f"))
	match p:
		"lmap":
			var wd: Node3D = main.get("world")
			if wd:
				_area(ctl, wd, f, clip, true, z)
		"fmap": _floor(f, clip, z)
		"wmap": _world(f, clip, z)
	ctl.draw_rect(clip, Color(0.6, 0.85, 1.0, 0.6), false, 1.5)
	if p == "lmap":
		var nb := _npc_btn()
		hud.call("_round", ctl, nb, Color(0.86, 0.66, 0.24, 0.95) if npc_names else Color(0.04, 0.08, 0.15, 0.88), Color(1.0, 0.9, 0.6) if npc_names else Color(0.7, 0.9, 1.0, 0.9), 12)
		var ink := Color(0.12, 0.08, 0.02) if npc_names else Color(1, 1, 1)
		var hc := nb.position + Vector2(21, 21)
		ctl.draw_circle(hc + Vector2(0, -6), 5.5, ink)
		ctl.draw_colored_polygon(PackedVector2Array([hc + Vector2(-10, 12), hc + Vector2(-8, 4), hc + Vector2(-3, 1), hc + Vector2(3, 1), hc + Vector2(8, 4), hc + Vector2(10, 12)]), ink)
		ctl.draw_string(hud.get("_font"), nb.position + Vector2(38, 28), "NPC", HORIZONTAL_ALIGNMENT_LEFT, -1, 19, ink)
	for i in 2:
		var b := _btn(i)
		ctl.draw_circle(b.get_center(), 22, Color(0.04, 0.08, 0.15, 0.85))
		ctl.draw_arc(b.get_center(), 22, 0, TAU, 28, Color(0.7, 0.9, 1.0, 0.9), 1.6, true)
		ctl.draw_rect(Rect2(b.get_center() - Vector2(9, 1.5), Vector2(18, 3)), Color(1, 1, 1))
		if i == 0:
			ctl.draw_rect(Rect2(b.get_center() - Vector2(1.5, 9), Vector2(3, 18)), Color(1, 1, 1))

func _open() -> int:
	return clampi(int(Bridge.session.get("openFloors", 1)), 1, 7)

func _done(n: int) -> bool:
	for v in Bridge.session.get("floorsDone", []):
		if int(v) == n:
			return true
	return false

func _keys() -> int:
	return (Bridge.session.get("floorKeys", []) as Array).size()

## Posisi pemain di gambar pulau: letak area ditambah posisi nyata di dalam area itu.
func _me(nd: Dictionary) -> Vector2:
	var id := str(main.get("area_id"))
	if not nd.has(id):
		return Vector2.INF
	var a: Array = nd[id]
	var c := Vector2(a[0], a[1])
	var wd: Node3D = main.get("world")
	if wd == null or wd.get("is_interior") == true:
		return c
	var pp: Vector3 = (main.get("player") as Node3D).position
	return c + Vector2(pp.x / float(wd.get("W")) * 2.0 * float(a[2]), pp.z / float(wd.get("H")) * 2.0 * float(a[3]))

func _pin(c: Vector2, col: Color) -> void:
	var t := Time.get_ticks_msec() / 1000.0
	ctl.draw_arc(c, 13.0 + sin(t * 4.0) * 3.0, 0, TAU, 32, Color(1, 1, 1, 0.9), 2.5, true)
	ctl.draw_colored_polygon(PackedVector2Array([c, c + Vector2(-9, -18), c + Vector2(9, -18)]), Color(0.05, 0.08, 0.14))
	ctl.draw_circle(c + Vector2(0, -22), 11.0, Color(0.05, 0.08, 0.14))
	ctl.draw_circle(c + Vector2(0, -22), 8.5, col)
	ctl.draw_circle(c + Vector2(0, -22), 3.5, Color(1, 1, 1))
	_taken.append(Rect2(c + Vector2(-13, -34), Vector2(26, 40)))

func _castle(c: Vector2, s: float, col: Color, village: bool) -> void:
	ctl.draw_circle(c, s + 3.0, Color(0.03, 0.05, 0.09, 0.85))
	ctl.draw_circle(c, s, col)
	var d := Color(0.20, 0.12, 0.04)
	if village:
		ctl.draw_colored_polygon(PackedVector2Array([c + Vector2(-0.6, 0.0) * s, c + Vector2(0, -0.6) * s, c + Vector2(0.6, 0.0) * s]), d)
		ctl.draw_rect(Rect2(c + Vector2(-0.4, 0.0) * s, Vector2(0.8, 0.5) * s), d)
		return
	ctl.draw_rect(Rect2(c + Vector2(-0.55, -0.1) * s, Vector2(1.1, 0.6) * s), d)
	for x in [-0.55, -0.15, 0.25]:
		ctl.draw_rect(Rect2(c + Vector2(x, -0.42) * s, Vector2(0.3, 0.36) * s), d)

func _floor(f: Rect2, clip: Rect2, z: float) -> void:
	var n := int(hud.get("map_floor"))
	var fl: Dictionary = Floors.FLOORS[n - 1]
	var tex := texture("f%d" % n)
	var nd: Dictionary = (meta.get("floors", {}) as Dictionary).get(str(n), {})
	if tex == null or nd.is_empty():
		_soon(clip, n)
		return
	var lk_all := n > _open()
	ctl.draw_texture_rect(tex, f, false, Color(0.62, 0.66, 0.74, 1.0) if lk_all else Color(1, 1, 1))
	var locked: Array = Bridge.session.get("locked", [])
	var cur := str(main.get("area_id"))
	var goal := str(main.get("travel_goal"))
	var names: Dictionary = Floors.NODES[n]
	var me := _me(nd)
	if me != Vector2.INF:
		_pin(f.position + me * f.size, GOLD)
	if goal != "":
		var route: Array = main.call("area_route", goal)
		var prev := Vector2.INF
		for id in route:
			if nd.has(id):
				var c := f.position + (me if id == cur and me != Vector2.INF else Vector2(nd[id][0], nd[id][1])) * f.size
				if prev != Vector2.INF:
					ctl.draw_dashed_line(prev, c, Color(0.4, 1.0, 0.55), 4.0, 12.0)
				prev = c
	var ids: Array = nd.keys()
	ids.sort_custom(func(a: String, b: String) -> bool: return bool(names[a][3]) and not bool(names[b][3]))
	for id in ids:
		var a: Array = nd[id]
		var c := f.position + Vector2(a[0], a[1]) * f.size
		if not clip.grow(60).has_point(c):
			continue
		var city: bool = names[id][3]
		var lk: bool = id in locked or lk_all
		var village := Areas.is_village(id)
		var y := 0.0
		if city:
			var s := 10.0 if village else 14.0
			_castle(c, s, Color(0.80, 0.34, 0.30) if lk else (Color(0.70, 0.90, 0.60) if village else GOLD), village)
			_taken.append(Rect2(c - Vector2(s, s), Vector2(s, s) * 2.0))
			y = s + 17.0
		elif lk:
			hud.call("_draw_lock_on", ctl, c + Vector2(0, -16))
		if id == goal:
			ctl.draw_arc(c, 20.0, 0, TAU, 32, Color(0.4, 1.0, 0.5), 3.0, true)
		var col := Color(1.0, 0.72, 0.68) if lk else (GOLD.lightened(0.3) if city else Color(1, 1, 1))
		# geser label ke tempat kosong terdekat bila bertumpuk
		var nm := Bridge.t(str(names[id][0]))
		var fs := 18 if city and not village else 16
		var done := false
		for dy in [0.0, 20.0, -34.0 if city else -20.0, 38.0]:
			if _label(ctl, c + Vector2(0, y + dy), nm, fs, col):
				y += dy
				done = true
				break
		if not done:
			_label(ctl, c + Vector2(0, y), nm, fs, col, true)
		var sub := Bridge.t("terkunci") if lk else Bridge.t(str(names[id][1]))
		if sub != "" and (not lk_all or z > 1.5):
			_label(ctl, c + Vector2(0, y + 16), sub, 13, Color(1.0, 0.75, 0.7) if lk else Color(0.88, 0.96, 1.0), true)
	_title(Rect2(8, 8, 330, 46), "FLOOR %d · %s" % [n, Bridge.t(str(fl["name"]))], str(fl["lv"]) + ((" · " + Bridge.t("terkunci")) if lk_all else ""))
	if lk_all:
		_banner_lock(clip, n)

func _title(r: Rect2, a: String, b: String) -> void:
	var font: Font = hud.get("_font")
	r.size.x = maxf(font.get_string_size(a, HORIZONTAL_ALIGNMENT_LEFT, -1, 19).x, font.get_string_size(b, HORIZONTAL_ALIGNMENT_LEFT, -1, 13).x) + 24.0
	ctl.draw_rect(r, Color(0.03, 0.06, 0.11, 0.78))
	ctl.draw_rect(Rect2(r.position, Vector2(4, r.size.y)), GOLD)
	_text(ctl, r.position + Vector2(13, 21), a, 19, GOLD, false)
	_text(ctl, r.position + Vector2(13, 39), b, 13, Color(1, 1, 1, 0.9), false)

## Syarat membuka lantai, ditulis singkat di bawah peta.
func lock_text(n: int) -> String:
	match n:
		2: return Bridge.t("Terbuka setelah quest utama Floor 1 selesai")
		3: return Bridge.t("Terbuka setelah quest utama Floor 2 selesai")
		4, 5: return Bridge.t("Terbuka setelah quest utama Floor 3 selesai")
		6: return Bridge.t("Terbuka setelah quest utama Floor 4 dan Floor 5 selesai")
	return Bridge.t("Selesaikan Floor 6, lalu kumpulkan 6 Kunci Lantai dari pemimpin kerajaan") + " (%d/6)" % _keys()

func _banner_lock(clip: Rect2, n: int) -> void:
	var t := lock_text(n)
	var font: Font = hud.get("_font")
	var w := font.get_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, -1, 15).x + 40.0
	var r := Rect2(clip.get_center().x - w * 0.5, clip.end.y - 44, w, 32)
	ctl.draw_rect(r, Color(0.16, 0.05, 0.06, 0.88))
	ctl.draw_rect(r, Color(1.0, 0.55, 0.45, 0.9), false, 1.5)
	_text(ctl, Vector2(r.get_center().x, r.position.y + 21), t, 15, Color(1.0, 0.88, 0.8))

func _soon(clip: Rect2, n: int) -> void:
	var fl: Dictionary = Floors.FLOORS[n - 1]
	var c := clip.get_center()
	ctl.draw_polygon(PackedVector2Array([clip.position, Vector2(clip.end.x, 0), clip.end, Vector2(0, clip.end.y)]), PackedColorArray([Color("2b4f86"), Color("3c6aa5"), Color("d8c8a8"), Color("b8b0b8")]))
	_sky_isle(c + Vector2(0, -20), clip.size.y * 0.26)
	_text(ctl, Vector2(c.x, clip.end.y - 92), "FLOOR %d · %s" % [n, Bridge.t(str(fl["name"]))], 24, GOLD)
	_text(ctl, Vector2(c.x, clip.end.y - 66), Bridge.t(str(fl["theme"])), 15, Color(1, 1, 1))
	_text(ctl, Vector2(c.x, clip.end.y - 26), Bridge.t("Pembaruan Floor 7 menyusul") if _open() >= n else lock_text(n), 16, Color(1.0, 0.88, 0.7))

## Kahyangan Dihyang: pulau emas di atas awan.
func _sky_isle(c: Vector2, u: float) -> void:
	var t := Time.get_ticks_msec() / 1000.0
	for g in 4:
		ctl.draw_circle(c, u * (1.35 - g * 0.2), Color(1.0, 0.9, 0.55, 0.07))
	var rock := PackedVector2Array()
	for i in 19:
		var a := PI * i / 18.0
		rock.append(c + Vector2(cos(a) * u, sin(a) * u * 0.8 * (1.0 - 0.14 * absf(sin(a * 6.0)))))
	ctl.draw_colored_polygon(rock, Color(0.46, 0.38, 0.36))
	var top := PackedVector2Array()
	for i in 36:
		var a := i * TAU / 36.0
		top.append(c + Vector2(cos(a) * u, sin(a) * u * 0.30) * (1.0 + 0.04 * sin(a * 5.0)))
	ctl.draw_colored_polygon(top, Color(0.56, 0.72, 0.40))
	for k in 4:
		var w := u * (0.52 - k * 0.12)
		ctl.draw_rect(Rect2(c.x - w, c.y - u * (0.10 + k * 0.17), w * 2.0, u * 0.17), GOLD.darkened(0.10 * k))
	ctl.draw_colored_polygon(PackedVector2Array([c + Vector2(-u * 0.18, -u * 0.60), c + Vector2(0, -u * 1.05), c + Vector2(u * 0.18, -u * 0.60)]), Color("ffe9a8"))
	for i in 9:
		var x := sin(i * 2.4 + t * 0.15) * u * 1.15
		ctl.draw_circle(c + Vector2(x, u * (0.34 + 0.06 * sin(i * 1.7))), u * (0.16 + 0.05 * (i % 3)), Color(1, 1, 1, 0.55))

static var _puff: GradientTexture2D = null

## Gumpalan kabut lembut yang bergeser pelan.
func _mist(c: Vector2, r: Vector2, u: float, n: int, al: float, seed: int) -> void:
	if _puff == null:
		var g := Gradient.new()
		g.set_color(0, Color(1, 1, 1, 1))
		g.set_color(1, Color(1, 1, 1, 0))
		g.add_point(0.45, Color(1, 1, 1, 0.52))
		_puff = GradientTexture2D.new()
		_puff.gradient = g
		_puff.fill = GradientTexture2D.FILL_RADIAL
		_puff.fill_from = Vector2(0.5, 0.5)
		_puff.fill_to = Vector2(1.0, 0.5)
		_puff.width = 128
		_puff.height = 128
	var t := Time.get_ticks_msec() / 1000.0
	for i in n:
		var a := i * 2.399 + seed
		var d := sqrt(i / float(n)) * 0.85
		var s := Vector2(u * 0.062, u * 0.040) * (0.85 + 0.35 * fmod(i * 0.37, 1.0))
		var p := c + Vector2(cos(a) * r.x, sin(a) * r.y) * d + Vector2(sin(t * 0.25 + i) * 6.0, 0)
		ctl.draw_texture_rect(_puff, Rect2(p - s, s * 2.0), false, Color(0.90, 0.93, 0.97, al))

## Nama kuno: huruf renggang, samar, mengikuti arah pulau.
func _old_name(p: Vector2, s: String, rot: float, u: float) -> void:
	var fo: Font = hud.get("_font")
	var size := int(clampf(u * 0.0085, 13.0, 30.0))
	var gap := size * 0.55
	var w := 0.0
	for ch in s:
		w += fo.get_string_size(ch, HORIZONTAL_ALIGNMENT_LEFT, -1, size).x + gap
	ctl.draw_set_transform(p, rot)
	var x := -w * 0.5
	for ch in s:
		ctl.draw_string(fo, Vector2(x + 1, size * 0.35 + 1), ch, HORIZONTAL_ALIGNMENT_LEFT, -1, size, Color(0, 0, 0, 0.35))
		ctl.draw_string(fo, Vector2(x, size * 0.35), ch, HORIZONTAL_ALIGNMENT_LEFT, -1, size, Color(1.0, 0.95, 0.80, 0.42))
		x += fo.get_string_size(ch, HORIZONTAL_ALIGNMENT_LEFT, -1, size).x + gap
	ctl.draw_set_transform(Vector2.ZERO)

func _world(f: Rect2, clip: Rect2, z: float) -> void:
	var tex := texture("world")
	var wm: Dictionary = meta.get("world", {})
	if tex == null or wm.is_empty():
		return
	ctl.draw_texture_rect(tex, f, false)
	var t := Time.get_ticks_msec() / 1000.0
	var fr: Dictionary = wm["floors"]
	var at := func(v: Array) -> Vector2:
		return f.position + Vector2(v[0], v[1]) * f.size
	var open := _open()
	var cf := Floors.floor_of(str(main.get("area_id")))
	var u := f.size.x
	# jalur antar lantai: darat di selatan, laut ke Sriwijaya dan Tambora
	for e in [[1, 2], [2, 3], [3, 5], [3, 4], [4, 6]]:
		var a: Vector2 = at.call(fr[str(e[0])])
		var b: Vector2 = at.call(fr[str(e[1])])
		var bend := Vector2(b.y - a.y, a.x - b.x) * (-0.16 if e[1] == 4 else 0.10 if e[1] == 6 else 0.05)
		var prev := a
		for q in range(1, 31):
			var s := q / 30.0
			var c := a.lerp((a + b) * 0.5 + bend, s).lerp(((a + b) * 0.5 + bend).lerp(b, s), s)
			if q % 2 == 0:
				ctl.draw_line(prev, c, Color(0, 0, 0, 0.45), 5.0, true)
				ctl.draw_line(prev, c, GOLD if int(e[1]) <= open else Color(1, 1, 1, 0.55), 2.6, true)
			prev = c
	# nama kuno pulau-pulau, samar di atas daratan
	for q in wm.get("names", []):
		if str(q[0]) != "SUNDA" or z < 2.0:
			_old_name(at.call([q[1], q[2]]), str(q[0]) if str(q[0]) != "SUNDA" else Bridge.t("PAPARAN SUNDA"), deg_to_rad(float(q[3])), u)
	# kabut di lantai yang masih terkunci
	for k in fr:
		if int(k) > open:
			_mist(at.call(fr[k]), Vector2(float(fr[k][2]) * f.size.x, float(fr[k][3]) * f.size.y) * 0.95, u, 14, 0.34, int(k))
	var frag: Array = main.call("fragments")
	for k in fr:
		var n := int(k)
		var fl: Dictionary = Floors.FLOORS[n - 1]
		var c: Vector2 = at.call(fr[k])
		if n <= open:
			for id in (meta["floors"] as Dictionary).get(k, {}):
				if Areas.is_city(id) and z > 1.4:
					var p: Vector2 = at.call(wm["pts"][id])
					_castle(p, 5.0 + z, GOLD, Areas.is_village(id))
					if z > 2.2:
						_label(ctl, p + Vector2(0, 21 + z), Areas.display_name(id), 14, Color(1, 1, 1))
		var ty := c.y + float(fr[k][3]) * f.size.y * (1.06 if n in [1, 3, 4] else 0.92)
		if n == 6:
			ty = c.y - float(fr[k][3]) * f.size.y * 1.02      # pojok bawah dipakai tombol zoom
		if frag.size() >= n:
			hud.call("_gem", c + Vector2(0, -float(fr[k][3]) * f.size.y * (0.80 if n != 6 else 1.62)), 12.0, Color.html("#" + str(frag[n - 1].get("col", "ffffff"))), bool(frag[n - 1].get("have", false)), ctl)
		var lk := n > open
		_label(ctl, Vector2(c.x, ty), "F%d · %s" % [n, Bridge.t(str(fl["name"]))], 19, GOLD if n == cf else Color(1, 1, 1), true)
		_label(ctl, Vector2(c.x, ty + 17), str(fl["lv"]) + ((" · " + Bridge.t("terkunci")) if lk else ""), 14, Color(1.0, 0.78, 0.72) if lk else Color(1, 1, 1, 0.95), true)
		if n == cf:
			var here := str(main.get("area_id"))
			if (wm["pts"] as Dictionary).has(here):
				_pin(at.call(wm["pts"][here]), GOLD)
			elif here == "SARANJANA":
				_pin(at.call(wm["saranjana"]), GOLD)
	# Laut Selatan
	var sp: Vector2 = at.call(wm["sea"])
	var so := _done(5)
	_label(ctl, sp + Vector2(0, u * 0.022), Bridge.t(str(Floors.SEA["name"])), 16, Color(0.72, 1.0, 0.94), true)
	_label(ctl, sp + Vector2(0, u * 0.022 + 15), Bridge.t("Segera hadir") if so else Bridge.t("Terbuka setelah Daha selesai"), 12, Color(1.0, 0.86, 0.72), true)
	# Saranjana: hanya cahaya samar sebelum terbuka
	var gp: Vector2 = at.call(wm["saranjana"])
	var go := _done(6)
	if go:
		_label(ctl, gp + Vector2(0, u * 0.030), "Saranjana", 16, GOLD, true)
	else:
		_mist(gp + Vector2(0, -u * 0.012), Vector2(u * 0.040, u * 0.030), u, 14, 0.30, 9)
		_label(ctl, gp + Vector2(0, -u * 0.006), "? ? ?", 18, Color(1.0, 0.93, 0.72), true)
	# Kahyangan
	var kp: Vector2 = at.call(wm["sky"])
	_label(ctl, kp + Vector2(0, u * 0.058), "F7 · " + Bridge.t(str(Floors.FLOORS[6]["name"])), 17, GOLD if open >= 7 else Color(1, 1, 1), true)
	_label(ctl, kp + Vector2(0, u * 0.058 + 16), "%s · %s %d/6" % [str(Floors.FLOORS[6]["lv"]), Bridge.t("Kunci"), _keys()], 12, Color(1.0, 0.88, 0.7), true)

func _tap_world(n: Vector2) -> void:
	var wm: Dictionary = meta.get("world", {})
	if wm.is_empty():
		return
	if n.distance_to(Vector2(wm["sea"][0], wm["sea"][1])) < 0.055:
		hud.call("toast", Bridge.t("Laut Selatan segera hadir. Hadiahnya item langka dan scroll skill Mythos.") if _done(5) else Bridge.t("Laut Selatan terbuka setelah quest utama Daha selesai."))
		return
	if n.distance_to(Vector2(wm["saranjana"][0], wm["saranjana"][1])) < 0.045:
		if _done(6):
			hud.set("panel", "")
			main.call("world_travel", "SARANJANA")
		else:
			hud.call("toast", Bridge.t("Orang bilang ada kota bercahaya di sana. Belum ada jalan untuk mencapainya."))
		return
	var pick := 0
	if absf(n.x - float(wm["sky"][0])) < 0.05 and absf(n.y - float(wm["sky"][1])) < 0.16:
		pick = 7
	for k in wm["floors"]:
		var a: Array = wm["floors"][k]
		if absf(n.x - float(a[0])) < float(a[2]) and absf(n.y - float(a[1])) < float(a[3]):
			pick = int(k)
	if pick > 0:
		hud.set("map_floor", pick)
		hud.set("panel", "fmap")

func _tap_floor(n: Vector2) -> void:
	var fl := int(hud.get("map_floor"))
	var nd: Dictionary = (meta.get("floors", {}) as Dictionary).get(str(fl), {})
	var best := ""
	var bd := 1.15
	for id in nd:
		var a: Array = nd[id]
		var d := maxf(absf(n.x - float(a[0])) / float(a[2]), absf(n.y - float(a[1])) / float(a[3]))
		if d < bd:
			bd = d
			best = id
	if best == "":
		return
	if fl > _open():
		hud.call("toast", lock_text(fl))
		return
	hud.set("panel", "")
	main.call("world_travel", best)
