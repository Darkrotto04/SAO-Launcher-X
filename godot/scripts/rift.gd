extends RefCounted
## Event dunia: retakan dimensi. Setiap hari tiga retakan terbuka di lapangan yang berbeda dengan level berbeda;
## warna portalnya menurut level. Di dalamnya ada dunia terbuka sementara: kalahkan tiga penjaga segel,
## lalu boss dunia muncul. Mati di dalam jauh lebih mahal daripada biasanya (lihat main._pay_death).

const Areas = preload("res://scripts/areas.gd")
const Floors = preload("res://scripts/floors.gd")
const Snd = preload("res://scripts/sound.gd")
const MIN_LEVEL := 10
## tiap tingkat: rentang level, warna, lantai (kekuatan dasar), medan asal, monster, dan pilihan boss dunia
const BANDS := [
	{"lv": [12, 28], "col": Color(0.25, 1.0, 0.42), "name": "Hijau", "f": 1, "from": ["PLAINS", "WOODS", "MINES"], "mobs": ["boar", "wolf", "hornet", "kobold", "treant"],
		"boss": [["Celeng Raja Taruma", "boar"], ["Danyang Beringin Tua", "treant"], ["Kobold Pengembara Dimensi", "chief"]]},
	{"lv": [32, 58], "col": Color(0.25, 0.62, 1.0), "name": "Biru", "f": 2, "from": ["PASTURE", "MESA", "GLADE", "GORGE"], "mobs": ["bull", "lizard", "scorpion", "nepenthes", "spider"],
		"boss": [["Banteng Awan Petir", "bull"], ["Ratu Jaring Kelam", "spider"], ["Taurus Tanpa Raja", "taurus"]]},
	{"lv": [62, 88], "col": Color(0.72, 0.36, 1.0), "name": "Ungu", "f": 4, "from": ["MOOR", "FROST", "LAGOON", "ELFWOOD"], "mobs": ["gargoyle", "golem", "dark_elf", "crab", "sahagin"],
		"boss": [["Arca Bulan Retak", "gargoyle"], ["Ular Samudra Kelana", "serpent"], ["Panglima Sahagin", "sahagin"]]},
	{"lv": [92, 118], "col": Color(1.0, 0.58, 0.16), "name": "Jingga", "f": 5, "from": ["GEARWOOD", "SANDS", "KAMANDANU"], "mobs": ["wayang", "lontar", "pasir", "buto"],
		"boss": [["Dalang Tanpa Wajah", "wayang"], ["Buto Ijo Raksasa", "buto"], ["Garuda Angin Puyuh", "garuda"]]},
	{"lv": [122, 148], "col": Color(1.0, 0.20, 0.14), "name": "Merah", "f": 6, "from": ["ASHLAND", "LAVA", "CALDERA"], "mobs": ["komodo", "arwah", "banaspati", "magma"],
		"boss": [["Komodo Purba", "komodo"], ["Ratu Banaspati", "banaspati"], ["Raksasa Magma", "magma"]]},
	{"lv": [152, 198], "col": Color(1.0, 0.90, 0.60), "name": "Emas", "f": 6, "from": ["TEMPLES", "CLOCKS", "STORM"], "mobs": ["dwarapala", "magma", "garuda", "buto"],
		"boss": [["Dwarapala Gerbang Langit", "dwarapala"], ["Garuda Kencana", "garuda"], ["Bayangan Sang Kala", "kala"]]},
]
const WORLD_NAMES := ["Lembah yang Hilang", "Serpihan Swarnadwipa", "Padang Tanpa Langit", "Tanah Cermin Terbalik", "Alas Purwa Kedua", "Pecahan Kahyangan", "Rawa Ingatan", "Bukit Seribu Gema"]
const SEALS := 3

var main: Node
var cur := {}                 # retakan yang sedang dimasuki, atau yang portalnya ada di area ini
var hold := {}                # boss dunia yang menunggu segel terbuka
var _t := 0.0
var _today := -1

# ---------------------------------------------------------------- jadwal

static func _unix() -> int:
	return int(Time.get_unix_time_from_system())

const DAY := 86400

## Detik sejak 1970 menurut jam setempat, supaya retakan berganti tepat tengah malam di HP pemain.
static func _local() -> int:
	return _unix() + int(Time.get_time_zone_from_system().get("bias", 0)) * 60

static func day() -> int:
	return _local() / DAY

static func left() -> int:
	return DAY - _local() % DAY

static func band_of(lv: int) -> int:
	for i in BANDS.size():
		if lv <= int(BANDS[i]["lv"][1]) + 2:
			return i
	return BANDS.size() - 1

## Tiga retakan hari ini. Disimpan supaya tidak berubah walau area baru terbuka atau level naik.
func list() -> Array:
	var h := day()
	var st = Bridge.state.get("rifts")
	if st is Dictionary and int(st.get("h", -1)) == h:
		return st["l"]
	var r := RandomNumberGenerator.new()
	r.seed = h * 7919
	var locked: Array = Bridge.session.get("locked", [])
	var fields := []
	for a in Areas.AREAS:
		if a != "RIFT" and str(Areas.AREAS[a]["biome"]) != "dungeon" and not (a in locked) and Floors.floor_of(a) in Floors.READY_3D:
			fields.append(a)
	fields.sort()
	var mine := band_of(int(main.get("player").get("level")) if main.get("player") else int(Bridge.session.get("level", 1)))
	var bands := [mine]
	var rest := range(BANDS.size()).filter(func(b: int) -> bool: return b != mine)
	while bands.size() < 3:
		bands.append(rest.pop_at(r.randi() % rest.size()))
	var out := []
	for i in 3:
		if fields.is_empty():
			break
		var b: Dictionary = BANDS[bands[i]]
		var lo := int(b["lv"][0])
		var hi := int(b["lv"][1])
		var lv := r.randi_range(lo, hi)
		if i == 0:
			# yang pertama selalu dekat dengan level pemain
			lv = clampi(int(main.get("player").get("level")) + r.randi_range(-2, 4), lo, hi)
		out.append({"k": "%d-%d" % [h, i], "b": bands[i], "lv": lv, "a": fields.pop_at(r.randi() % fields.size()), "s": r.randi() % 100000, "n": WORLD_NAMES[r.randi() % WORLD_NAMES.size()],
			"from": b["from"][r.randi() % (b["from"] as Array).size()], "boss": r.randi() % (b["boss"] as Array).size()})
	Bridge.state["rifts"] = {"h": h, "l": out}
	Bridge.save_state()
	return out

func col(e: Dictionary) -> Color:
	return BANDS[int(e["b"])]["col"]

func boss_name(e: Dictionary) -> String:
	return Bridge.t(str(BANDS[int(e["b"])]["boss"][int(e["boss"])][0]))

func done(e: Dictionary) -> bool:
	return not e.is_empty() and str(e["k"]) in Bridge.state.get("rift_done", [])

func origin() -> String:
	return str(cur.get("a", "TOWN"))

# ---------------------------------------------------------------- dunia sementara

## Data area dari lapangan asal: bentuk tanah dan tumbuhan yang sama jenisnya, tetapi petanya baru, monsternya lain.
func _register(e: Dictionary) -> void:
	var b: Dictionary = BANDS[int(e["b"])]
	var a: Dictionary = (Areas.AREAS[e["from"]] as Dictionary).duplicate(true)
	var r := RandomNumberGenerator.new()
	r.seed = int(e["s"])
	var lv := int(e["lv"])
	var mobs: Array = (b["mobs"] as Array).duplicate()
	a["name"] = e["n"]
	a["lv"] = [lv - 2, lv + 2]
	a["mood"] = "Dimensi yang terbuka hanya satu hari."
	a["seed"] = e["s"]
	a["rift"] = {"col": b["col"], "k": e["k"]}
	for z in a["zones"]:
		z[3] = mobs[r.randi() % mobs.size()]
	var bs := []
	for i in mini(SEALS, (a["bosses"] as Array).size()):
		var o: Array = a["bosses"][i]
		var mob: String = mobs[(r.randi() + i) % mobs.size()]
		bs.append([Bridge.t("Penjaga Segel") + " " + ["I", "II", "III"][i], mob, o[2], o[3], 1, ""])
	var at := Vector2(0.5, 0.13)
	if (a["bosses"] as Array).size() > SEALS:
		at = Vector2(a["bosses"][SEALS][2], a["bosses"][SEALS][3])
	var wb: Array = b["boss"][int(e["boss"])]
	bs.append([wb[0], wb[1], at.x, at.y, 2, ""])
	a["bosses"] = bs
	Areas.AREAS["RIFT"] = a
	Floors.extra["RIFT"] = int(b["f"])

## Dipanggil sebelum dunia dibangun. Mengembalikan id area yang benar-benar dimuat.
func before(id: String) -> String:
	hold = {}
	if id == "RIFT":
		if cur.is_empty():
			return "TOWN"
		_register(cur)
		return id
	cur = {}
	if Areas.is_city(id):
		return id
	for e in list():
		if str(e["a"]) == id:
			cur = e
			_register(e)
	return id

func run() -> Dictionary:
	var s = Bridge.state.get("rift_run")
	if not (s is Dictionary) or str(s.get("k", "")) != str(cur.get("k", "-")):
		s = {"k": str(cur.get("k", "")), "dead": []}
		Bridge.state["rift_run"] = s
	return s

func seals() -> int:
	return (run()["dead"] as Array).size()

## false = boss ini belum (atau tidak lagi) muncul.
func allow(bp: Dictionary) -> bool:
	if str(main.get("area_id")) != "RIFT":
		return true
	var st: Dictionary = bp["stats"]
	if int(st["boss"]) == 2:
		st["final"] = 3
		st["world"] = true
		st["hp"] = int(int(st["hp"]) * 1.5)
		hold = {"stats": st, "pos": bp["pos"]}
		return false
	var i := "%.3f" % (bp["pos"] as Vector3).x
	st["seal"] = i
	return not (i in run()["dead"])

func enter(id: String) -> void:
	var w: Node3D = main.get("world")
	if id == "RIFT":
		var c: Vector3 = w.call("spawn_at")
		var p := _spot(c, 13.0, 30.0)
		_portal({"id": str(cur["a"]), "col": col(cur), "exit": true}, p)
		if seals() >= SEALS and not done(cur):
			_boss()
		return
	if cur.is_empty() or Areas.is_city(id) or done(cur):
		return
	var hub: Vector3 = w.get("hub")
	var q := _spot(hub, 42.0, 95.0)
	_portal({"id": "RIFT", "col": col(cur), "sub": "LV %d · %s" % [int(cur["lv"]), Bridge.t("Retakan Dimensi")]}, q)
	main.hud.feed("🌀 " + Bridge.t("Retakan dimensi terbuka di area ini") + " · LV %d" % int(cur["lv"]))

func _portal(g: Dictionary, p: Vector3) -> void:
	var w: Node3D = main.get("world")
	g.merge({"pos": p, "locked": false, "city": false, "node": null, "stair": false})
	(w.get("gates") as Array).append(g)
	w.call("_make_gate", g)

## Tempat lapang dan datar untuk portal, tetap sama selama retakan itu ada.
func _spot(c: Vector3, r0: float, r1: float) -> Vector3:
	var w: Node3D = main.get("world")
	var r := RandomNumberGenerator.new()
	r.seed = int(cur["s"]) + 77
	var best := Vector3.INF
	for need in [5.0, 3.0, 1.5]:
		for i in 90:
			var d := Vector2.from_angle(r.randf() * TAU) * r.randf_range(r0, r1)
			var p := Vector3(c.x + d.x, 0, c.z + d.y)
			if not w.call("walkable", p.x, p.z) or w.call("blocked_by_solid", Vector2(p.x, p.z), need):
				continue
			var far := true
			for g in w.get("gates"):
				far = far and (g["pos"] as Vector3).distance_to(Vector3(p.x, (g["pos"] as Vector3).y, p.z)) > 20.0
			if not far:
				continue
			p.y = w.call("height_at", p.x, p.z)
			if best == Vector3.INF:
				best = p
			var flat := true
			for k in 6:
				var q := Vector2(p.x, p.z) + Vector2.from_angle(k * TAU / 6.0) * 3.6
				flat = flat and absf(float(w.call("height_at", q.x, q.y)) - p.y) < 0.9 and bool(w.call("walkable", q.x, q.y))
			if flat and not (w.call("find_path", c, p) as Array).is_empty():
				return p
	return best if best != Vector3.INF else w.call("standable", c + Vector3(r0, 0, 0))

# ---------------------------------------------------------------- masuk

func ask() -> void:
	var e := cur
	if e.is_empty():
		return
	var lv := int(main.get("player").get("level"))
	var txt := "LV %d  ·  %s\n" % [int(e["lv"]), Bridge.t(str(e["n"]))]
	txt += Bridge.t("Kalahkan 3 Penjaga Segel, lalu boss dunia muncul: %s.") % boss_name(e) + "\n"
	txt += Bridge.t("PERINGATAN: mati di dalam dan kembali ke titik simpan membuat levelmu TURUN 1.")
	var opts := []
	if lv < MIN_LEVEL:
		txt = Bridge.t("Retakan dimensi hanya bisa dimasuki mulai LV %d.") % MIN_LEVEL
	else:
		opts.append([Bridge.t("Masuk ke retakan"), "go", (Bridge.t("Levelmu %d di bawah retakan ini") % (int(e["lv"]) - lv)) if int(e["lv"]) > lv + 5 else Bridge.t("Sisa waktu") + " " + clock()])
	opts.append([Bridge.t("Batal"), "no", ""])
	main.call("open_dialog", Bridge.t("Retakan Dimensi"), txt, opts, func(v: String) -> void:
		if v == "go":
			main.call("_save_spot")
			main.call("load_area", "RIFT", "")
	, {"name": Bridge.t("Retakan Dimensi"), "who": "labyrinth", "board": true, "icon": "hm_event"})

static func clock() -> String:
	var l := left()
	return Bridge.t("%d jam %d mnt") % [l / 3600, l % 3600 / 60] if l >= 3600 else "%d:%02d" % [l / 60, l % 60]

# ---------------------------------------------------------------- jalannya event

func tick(delta: float) -> void:
	_t -= delta
	if _t > 0.0:
		return
	_t = 1.0
	var h := day()
	if _today < 0:
		_today = h
	elif h != _today:
		_today = h
		var near: Dictionary = list()[0]
		main.hud.notice_big(Bridge.t("RETAKAN DIMENSI TERBUKA"), "LV %d · %s" % [int(near["lv"]), Areas.display_name(str(near["a"]))], col(near))
		Snd.play("portal", null, 0.0, 0.0)
		main.hud.feed("🌀 " + Bridge.t("Tiga retakan baru terbuka. Lihat menu EVENT"))

func killed(m: Node3D) -> void:
	if str(main.get("area_id")) != "RIFT":
		return
	var st: Dictionary = m.get("stats")
	if st.has("seal"):
		var d: Array = run()["dead"]
		if not (st["seal"] in d):
			d.append(st["seal"])
			Bridge.save_state()
		main.hud.notice_big(Bridge.t("SEGEL PECAH"), "%d / %d" % [mini(d.size(), SEALS), SEALS], col(cur))
		if d.size() >= SEALS:
			_boss()
	elif st.has("world"):
		_won(m)

func _boss() -> void:
	if hold.is_empty():
		return
	var h := hold
	hold = {}
	var p: Vector3 = main.get("world").call("standable", h["pos"])
	p.y = main.get("world").call("height_at", p.x, p.z)
	main.call_deferred("_spawn", h["stats"], p)
	main.hud.notice_big(boss_name(cur).to_upper(), Bridge.t("Boss dunia muncul!"), col(cur))
	main.call("shake", 0.8)
	Snd.play("thunder_1", null, 2.0)
	boss_at = p

var boss_at := Vector3.INF

func _won(m: Node3D) -> void:
	if done(cur):
		return
	var l: Array = Bridge.state.get("rift_done", [])
	l.append(str(cur["k"]))
	Bridge.state["rift_done"] = l.slice(-12)
	Bridge.save_state()
	var b := int(cur["b"])
	var lv := int(cur["lv"])
	# hadiah: Gold, batu enhance, bahan tempa, dan satu perlengkapan sesuai level retakan
	var g := lv * lv * 90
	main.set("gold", int(main.get("gold")) + g)
	Bridge.report_event({"gold": g})
	var got := ["%s Gold" % main.hud.call("_fmt_num", g)]
	var goods := {"ruby": 1 + b / 2, ["iron_ore", "mithril_ore", "adamant_ore", "celestial_ore", "star_iron", "primal_core"][b]: 12 + randi() % 9}
	if randf() < 0.35 + 0.12 * b:
		goods["opal"] = 1 + b / 4
	for id in goods:
		if Bridge.bag_add(id, int(goods[id])):
			got.append("%s ×%d" % [Bridge.item_name(id), int(goods[id])])
	var it := _gear(lv)
	if not it.is_empty():
		if Bridge.bag_fits(it["id"], "GEAR"):
			Bridge.report_event({"take": it["id"]})
			main.call("_gear_local", it)
			main.set("_sync_t", 1.5)
		else:
			Bridge.loot_add(it["id"], "GEAR")
		got.insert(1, str(it["name"]))
	main.hud.notice_big(Bridge.t("RETAKAN DITAKLUKKAN"), " · ".join(got.slice(0, 3)), Color(1.0, 0.85, 0.4))
	Snd.play("victory", null, 0.0, 0.0)
	for t in got:
		main.hud.feed("🎁 " + t)
	# portal pulang di dekat boss
	var w: Node3D = main.get("world")
	var p: Vector3 = w.call("standable", m.position + Vector3(7.0, 0, 0))
	p.y = w.call("height_at", p.x, p.z)
	_portal({"id": str(cur["a"]), "col": Color(0.9, 0.96, 1.0), "exit": true}, p)

const KEYS := ["sword", "greatsword", "dagger", "staff", "bow", "axe", "mace", "orb", "quiver", "robe", "vest", "helm", "armor", "shield", "ring", "amulet", "earring", "pauldron", "gloves", "boots"]
const SLOT := {"orb": "SHIELD", "quiver": "SHIELD", "shield": "SHIELD", "robe": "ARMOR", "vest": "ARMOR", "armor": "ARMOR", "helm": "HEAD", "ring": "RING", "amulet": "ACCESSORY", "earring": "EARRING", "pauldron": "PAULDRON", "gloves": "GLOVES", "boots": "BOOTS"}

## Perlengkapan acak sesuai level; yang sudah dimiliki dilewati.
func _gear(lv: int) -> Dictionary:
	var tier := 1
	for i in 9:
		if lv >= [1, 10, 20, 35, 50, 70, 90, 115, 145][i]:
			tier = i + 1
	for k in 40:
		var r := randf()
		var q := "GOD" if r < 0.01 else ("MYTH" if r < 0.07 else ("LEGENDARY" if r < 0.35 else "EPIC"))
		if tier < 5 and q == "GOD" or tier < 4 and q == "MYTH":
			q = "LEGENDARY"
		if tier < 3 and q == "LEGENDARY":
			q = "EPIC"
		if tier < 2:
			q = "RARE"
		var key: String = KEYS[randi() % KEYS.size()]
		var id := "g%d_%s_%s" % [tier, key, q.to_lower()]
		if not bool(main.call("_owns_gear", id)):
			return {"id": id, "name": "%s %s" % [q.capitalize(), key.capitalize()], "slot": str(SLOT.get(key, "WEAPON")), "rarity": q, "icon": ""}
	return {}
