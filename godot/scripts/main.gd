extends Node3D
## Akar dunia 3D Floor 1: memuat area, pemain, kamera, monster, HUD; gerbang antar area;
## laporan kill ke launcher; mode uji otomatis (--smoke) untuk CI.

const Areas = preload("res://scripts/areas.gd")
const WorldScript = preload("res://scripts/world.gd")
const FxScript = preload("res://scripts/fx.gd")
const PlayerScript = preload("res://scripts/player.gd")
const MonsterScript = preload("res://scripts/monster.gd")
const CamScript = preload("res://scripts/cam.gd")
const HudScript = preload("res://scripts/hud.gd")
const InteriorScript = preload("res://scripts/interior.gd")

const GATE_R := 3.4
const GATE_TIME := 1.6
const SAFE_R := 22.0
const REVIVE_TIME := 5.0

var world: Node3D
var fx: Node3D
var player: Node3D
var cam: Node3D
var hud: Control
var monsters: Array = []
var monster_root: Node3D
var target: Node3D = null
var area_id := "PLAINS"
var quality := 1
var gate_progress := 0.0
var gate_name := ""
var _gate_id := ""
var _gate_cool := 0.0
var safe := false
var revive_t := 0.0
var p_def := 0
var _loading := false
var _hitstop := 0.0
var _kills := 0

# mode uji
var _smoke_order := ["TOWN", "PORT", "SYLVARIA", "FORTRESS", "PLAINS", "LAKE", "MINES", "RUINS", "WOODS", "HIVE", "LAIR", "DUNGEON"]
var interact_label := ""
var interact_button := "MASUK"
var _interact_item: Dictionary = {}
var _city_world: Node3D = null
var _stack: Array = []
var exp_now := 0
var exp_next := 100
var quests: Array = []
var party: Array = []
var _inn_ctx := {"inn": 0, "name": ""}
const InnScript = preload("res://scripts/inn.gd")
var inn
var _door_pos := Vector3.ZERO
var _door_face := 0.0
var _saved_env: Environment = null
var rested_until := 0.0
var food_until := 0.0
var _base_atk := -1
var gold := 0
const RUMORS := [
	"Kabarnya Kobold Lord menyimpan harta di ruang terdalam Labirin.",
	"Serigala Dire di Hutan Bisikan lebih ganas saat senja.",
	"Pandai besi bilang senjata langka jatuh dari mini boss bertanda bintang.",
	"Konon tangga ke Floor 2 dijaga raksasa bertanduk.",
	"Lingkaran merah di tanah? Tekan HINDAR tepat waktu!",
	"Istirahat di penginapan memberi EXP lebih banyak setelahnya.",
	"Pedagang Marisa membeli ikan segar dengan harga bagus.",
	"Para elf Sylvaria menjaga Pohon Dunia sejak awal Aincrad.",
]
const SONGS := [
	"♪ Lagu para pendekar yang menembus lantai demi lantai…",
	"♪ Balada sang naga Ironcrest dan ksatria pemberani…",
	"♪ Nyanyian ombak Marisa di bawah cahaya mercusuar…",
]
var _interact_action := ""
const CITY_CHAIN := ["TOWN", "PORT", "SYLVARIA", "FORTRESS"]
var _smoke_i := 0
var _smoke_f := 0
var _smoke_kills := 0

func _ready() -> void:
	get_tree().root.get_window().title = "SAO Launcher X · Aincrad 3D"
	quality = clampi(int(Bridge.session.get("gfx", 1)), 0, 2)
	Engine.max_fps = 60 if quality > 0 else 45
	fx = FxScript.new()
	fx.name = "Fx"
	add_child(fx)
	monster_root = Node3D.new()
	monster_root.name = "Monsters"
	add_child(monster_root)
	player = PlayerScript.new()
	player.name = "Player"
	add_child(player)
	cam = CamScript.new()
	cam.name = "CamRig"
	add_child(cam)
	var layer := CanvasLayer.new()
	add_child(layer)
	hud = HudScript.new()
	hud.main = self
	layer.add_child(hud)
	gold = int(Bridge.session.get("gold", 0))
	inn = InnScript.new(self)
	exp_now = int(Bridge.session.get("exp", 0))
	exp_next = maxi(1, int(Bridge.session.get("expNext", 100)))
	var qs = Bridge.session.get("quests", [])
	if qs is Array:
		for q in qs:
			if q is Dictionary:
				quests.append(q)
	var pt = Bridge.session.get("party", [])
	if pt is Array:
		party = pt
	var start := str(Bridge.session.get("area", "PLAINS"))
	if Bridge.smoke:
		start = _smoke_order[0]
	if not Areas.is_field(start) and not Areas.is_city(start):
		start = "PLAINS"
	load_area(start, "")

func _notification(what: int) -> void:
	if what == NOTIFICATION_WM_GO_BACK_REQUEST:
		Bridge.exit_world("")

# ---------------------------------------------------------------------------
# Muat area
# ---------------------------------------------------------------------------

func load_area(id: String, from: String) -> void:
	if _loading:
		return
	_loading = true
	hud.loading = true
	hud.loading_text = "%s %s…" % [Bridge.t("Memuat"), Areas.display_name(id)]
	hud.queue_redraw()
	await get_tree().process_frame
	await get_tree().process_frame
	area_id = id
	target = null
	fx.call("clear_all")
	for m in monsters:
		(m as Node).queue_free()
	monsters.clear()
	if world:
		world.queue_free()
		world = null
		await get_tree().process_frame
	world = WorldScript.new()
	world.name = "World"
	add_child(world)
	move_child(world, 0)
	world.call("build", id, quality)
	if player.get("world") == null:
		player.call("setup", Bridge.session, world, fx, self)
	else:
		player.set("world", world)
	p_def = int(player.get("defense"))
	for sp in world.get("spawn_points"):
		_spawn(Areas.mob_stats(sp["mob"], int(sp["level"])), sp["pos"])
	for bp in world.get("boss_points"):
		_spawn(bp["stats"], bp["pos"])
	# posisi awal: di gerbang asal (masuk dari area tetangga) atau alun-alun
	var hub: Vector3 = world.get("hub")
	var at := hub
	if world.get("town") != null:
		at = hub + Vector3(0, 0, 30.0)   # di depan air mancur alun-alun
		at.y = world.call("height_at", at.x, at.z)
	var face := 0.0
	for g in world.get("gates"):
		if g["id"] == from:
			var gp: Vector3 = g["pos"]
			var inward := (hub - gp)
			inward.y = 0.0
			inward = inward.normalized()
			at = gp + inward * (GATE_R + 5.0)
			face = atan2(inward.x, inward.z)
	if from == "":
		var g0: Array = world.get("gates")
		if not g0.is_empty():
			var d: Vector3 = g0[0]["pos"] - hub
			face = atan2(d.x, d.z)
	if from == "" and world.get("town") != null:
		face = PI
	player.call("place_at", at, face)
	if not player.get("alive"):
		player.call("revive", at)
	cam.call("snap", player.position, face)
	_gate_cool = 1.5
	gate_progress = 0.0
	world.call("update_grass", player.position)
	if Areas.is_city(id):
		hud.banner(Areas.display_name(id), Bridge.t("Kota · Zona aman"))
		_visit_city(id)
	else:
		var a: Dictionary = Areas.AREAS[id]
		hud.banner(Areas.display_name(id), "Lv %d–%d" % [a["lv"][0], a["lv"][1]] + ("" if Bridge.lang == "en" else " · " + str(a["mood"])))
	hud.loading = false
	_loading = false

## Kota dikunjungi: buka kota berikutnya di rantai dan laporkan ke launcher.
func _visit_city(id: String) -> void:
	Bridge.report_visit(id)
	var i := CITY_CHAIN.find(id)
	var locked: Array = Bridge.session.get("locked", [])
	if i >= 0 and i + 1 < CITY_CHAIN.size():
		locked.erase(CITY_CHAIN[i + 1])
	Bridge.session["locked"] = locked

func _spawn(stats: Dictionary, pos: Vector3) -> void:
	var m: Node3D = MonsterScript.new()
	monster_root.add_child(m)
	m.call("setup", stats, pos, world, fx, self)
	monsters.append(m)

# ---------------------------------------------------------------------------
# API untuk pemain / monster / HUD
# ---------------------------------------------------------------------------

func in_safe_zone(p: Vector3) -> bool:
	if world == null:
		return false
	if world.get("town") != null:
		return true
	var hub: Vector3 = world.get("hub")
	return Vector2(p.x - hub.x, p.z - hub.z).length() < SAFE_R

## Monster hidup terbaik untuk diserang: dekat & di depan pemain.
func pick_target(from: Vector3, face_yaw: float, rng: float) -> Node3D:
	var best: Node3D = null
	var best_score := INF
	var fwd := Vector2(sin(face_yaw), cos(face_yaw))
	for m in monsters:
		var mn: Node3D = m
		if not mn.get("alive"):
			continue
		var v := Vector2(mn.position.x - from.x, mn.position.z - from.z)
		var d := v.length() - float(mn.get("radius"))
		if d > rng:
			continue
		var facing := fwd.dot(v.normalized()) if v.length() > 0.01 else 1.0
		var score := d - facing * 3.0
		if target == mn:
			score -= 2.5
		if score < best_score:
			best_score = score
			best = mn
	return best

func monsters_near(p: Vector3, r: float) -> Array:
	var out := []
	for m in monsters:
		var mn: Node3D = m
		if mn.get("alive") and Vector2(mn.position.x - p.x, mn.position.z - p.z).length() < r + float(mn.get("radius")):
			out.append(mn)
	return out

func on_button(b: String) -> void:
	if _loading:
		return
	match b:
		"attack":
			player.call("attack")
		"skill":
			player.call("skill")
		"s1", "s2", "s3", "s4":
			player.call("cast_slot", int(b.substr(1)) - 1)
		"hp", "mp":
			player.call("use_potion", b)
		"status", "bag", "map", "quest", "questm", "skills", "tab_q", "tab_p", "tab_x":
			hud.call("toggle_panel", b)
		"dodge":
			player.call("dodge", hud.move, cam.get("yaw"))
		"exit":
			Bridge.exit_world("")
		"act":
			_do_action()
		"gfx":
			quality = (quality + 1) % 3
			Engine.max_fps = 60 if quality > 0 else 45
			hud.toast("%s: %s" % [Bridge.t("Grafis"), [Bridge.t("Hemat"), Bridge.t("Seimbang"), Bridge.t("Tinggi")][quality]])
			load_area(area_id, "")

func _now() -> float:
	return Time.get_ticks_msec() / 1000.0

func _do_action() -> void:
	match _interact_action:
		"map":
			Bridge.exit_world("")
		"city":
			# layanan kota (toko, quest, pandai besi) ada di kota launcher
			Bridge.exit_world(area_id)
		"enter":
			var k: String = str(_interact_item.get("kind", "home"))
			if k == "inn" and _interact_item.has("inn"):
				_inn_ctx = {"inn": int(_interact_item["inn"]), "name": str(_interact_item.get("label", ""))}
			_enter_interior(k, int(_interact_item.get("seed", 1)), str(_interact_item.get("label", "")))
		"desk":
			inn.desk(area_id, int(_inn_ctx["inn"]), Bridge.t(str(_inn_ctx["name"])))
		"room":
			var num := int(_interact_item.get("room", 0))
			var why: String = inn.door_check(area_id, int(_inn_ctx["inn"]), num)
			if why != "":
				hud.toast(why)
			else:
				_enter_interior("inn_room", num, "Kamar", num)
		"sleep":
			_sleep()
		"villa_desk":
			inn.villa_desk(area_id)
		"villa":
			var vn := int(_interact_item.get("villa", 0))
			var vwhy: String = inn.villa_door(area_id, vn)
			if vwhy != "":
				hud.toast(vwhy)
			else:
				_enter_interior("villa", 500 + vn, "Villa %d" % vn, vn)
		"cook":
			if _base_atk < 0:
				_base_atk = int(player.get("atk"))
			player.set("atk", int(_base_atk * 1.1))
			food_until = _now() + 1800.0
			player.set("hp", player.get("max_hp"))
			hud.toast(Bridge.t("Masakan rumahan: HP penuh, ATK +10% (30 menit)"))
		"bath":
			player.set("mp", player.get("max_mp"))
			hud.toast(Bridge.t("Air hangat menyegarkan: MP penuh"))
		"storage":
			if inn.storage_open():
				open_storage()
			else:
				hud.toast(Bridge.t("Peti terkunci · masa sewa kamar sudah habis."))
		"food_small":
			if gold < 120:
				hud.toast(Bridge.t("Gold tidak cukup") + " (120 Gold)")
				return
			gold -= 120
			Bridge.report_event({"spend": 120})
			if _base_atk < 0:
				_base_atk = int(player.get("atk"))
			player.set("atk", int(_base_atk * 1.05))
			food_until = _now() + 600.0
			player.set("mp", player.get("max_mp"))
			hud.toast(Bridge.t("Minuman hangat: ATK +5% (10 menit), MP penuh · -120 Gold"))
		"exit":
			_exit_interior()
		"rest":
			player.set("hp", player.get("max_hp"))
			player.set("mp", player.get("max_mp"))
			rested_until = _now() + 1800.0
			Bridge.report_event({"save": area_id})
			hud.toast(Bridge.t("Istirahat selesai · HP & MP penuh · Rested: EXP +10% (30 menit)"))
			hud.feed(Bridge.t("Titik bangkit disimpan di kota ini"))
		"food":
			if gold < 200:
				hud.toast(Bridge.t("Gold tidak cukup (200 Gold)"))
				return
			gold -= 200
			Bridge.report_event({"spend": 200})
			if _base_atk < 0:
				_base_atk = int(player.get("atk"))
			player.set("atk", int(_base_atk * 1.1))
			food_until = _now() + 600.0
			player.set("hp", player.get("max_hp"))
			hud.toast(Bridge.t("Hidangan Kedai: ATK +10% (10 menit), HP penuh · -200 Gold"))
		"bard":
			player.set("mp", player.get("max_mp"))
			hud.toast(Bridge.t(SONGS[randi() % SONGS.size()]))
			hud.feed(Bridge.t("Semangat pulih: MP penuh"))
		"rumor":
			hud.toast(Bridge.t(RUMORS[randi() % RUMORS.size()]))
		"talk":
			hud.toast(Bridge.t(["Selamat datang, petualang!", "Hati-hati di luar kota ya.", "Mau teh? Hehe, bercanda.", "Aincrad indah hari ini."][randi() % 4]))

## Masuk bangunan / ruangan. Tumpukan (_stack) mendukung ruangan bertingkat:
## kota → Inn → lantai 2 → kamar. Setiap entri menyimpan dunia sebelumnya & posisi pintu.
func _enter_interior(kind: String, seed_v: int, label: String, room := 0) -> void:
	if _loading:
		return
	_loading = true
	hud.loading = true
	hud.loading_text = Bridge.t("Masuk") + " " + Bridge.t(label) + "…"
	await get_tree().process_frame
	await get_tree().process_frame
	var city_w: Node3D = _city_world if _city_world != null else world
	_stack.append({"world": world, "pos": player.position, "face": float(player.get("yaw")) + PI})
	if _city_world == null:
		_city_world = world
	world.visible = false
	world.process_mode = Node.PROCESS_MODE_DISABLED
	var it: Node3D = InteriorScript.new()
	it.name = "Interior%d" % _stack.size()
	add_child(it)
	it.call("build", kind, area_id, seed_v, quality, room)
	var envn: WorldEnvironment = city_w.get("env_node")
	if envn:
		if _saved_env == null:
			_saved_env = envn.environment
		envn.environment = it.get("env")
	world = it
	player.set("world", it)
	player.call("place_at", it.get("spawn"), PI)
	cam.call("snap", player.position, PI)
	cam.set("dist", 7.5 if kind != "inn_room" else 6.0)
	cam.set("pitch", 0.8)
	var title := Bridge.t(label) if kind in ["inn", "bar", "bar_small", "villa"] else Bridge.t(str(it.get("area")["name"]))
	if kind == "inn_room":
		title = Bridge.t("Kamar") + " %d" % room
	hud.banner(title, Bridge.t(Areas.display_name(area_id)))
	hud.loading = false
	_loading = false

func _exit_interior() -> void:
	if _stack.is_empty():
		return
	var top: Dictionary = _stack.pop_back()
	var it := world
	world = top["world"]
	world.visible = true
	world.process_mode = Node.PROCESS_MODE_INHERIT
	var envn: WorldEnvironment = _city_world.get("env_node") if _city_world else null
	if envn:
		if _stack.is_empty():
			envn.environment = _saved_env
			_saved_env = null
		else:
			envn.environment = world.get("env")
	if _stack.is_empty():
		_city_world = null
	it.queue_free()
	player.set("world", world)
	player.call("place_at", top["pos"], float(top["face"]))
	cam.call("snap", player.position, float(top["face"]))
	var inside := not _stack.is_empty()
	cam.set("dist", 7.5 if inside else 9.0)
	cam.set("pitch", 0.8 if inside else 0.42)

# ---------------------------------------------------------------------------
# Dialog, penyimpanan, tidur
# ---------------------------------------------------------------------------

var _dialog_cb: Callable = Callable()
var _dialog_opts: Array = []

func open_dialog(title: String, text: String, opts: Array, cb: Callable) -> void:
	_dialog_opts = opts
	_dialog_cb = cb
	var labels := []
	for o in opts:
		labels.append(str(o[0]))
	hud.call("show_dialog", title, text, labels)

func dialog_choice(i: int) -> void:
	hud.call("hide_dialog")
	if i < 0 or i >= _dialog_opts.size():
		return
	var v: String = str(_dialog_opts[i][1])
	if v != "" and _dialog_cb.is_valid():
		_dialog_cb.call(v)

func feed(t: String) -> void:
	hud.feed(t)

func open_storage() -> void:
	hud.call("show_storage")

## Dipanggil HUD: pindahkan satu tumpukan barang tas <-> peti.
func storage_move(id: String, to_store: bool) -> void:
	if to_store:
		inn.store(id, int(Bridge.bag.get(id, {}).get("n", 0)))
	else:
		inn.take(id, int(inn.storage()["items"].get(id, 0)))

func _sleep() -> void:
	hud.call("fade_sleep")
	player.set("hp", player.get("max_hp"))
	player.set("mp", player.get("max_mp"))
	rested_until = _now() + 1800.0
	Bridge.report_event({"save": area_id})
	hud.toast(Bridge.t("Kamu tidur nyenyak dan bangun segar. HP & MP penuh · Rested: EXP +10% (30 menit)"))
	hud.feed(Bridge.t("Titik bangkit disimpan di kota ini"))

func toast(t: String) -> void:
	hud.toast(t)

func shake(a: float) -> void:
	cam.call("shake", a)

func hit_stop(t: float) -> void:
	_hitstop = maxf(_hitstop, t)

func on_kill(m: Node3D) -> void:
	var st: Dictionary = m.get("stats")
	var drop := ""
	var chance: float = float(st.get("dropChance", 0.0))
	if str(st.get("drop", "")) != "" and randf() < chance:
		drop = str(st["drop"])
	var exp_mul := 1.1 if _now() < rested_until else 1.0
	var rep := {
		"mob": st.get("id", "boar"), "name": st.get("name", ""), "level": int(st.get("level", 1)),
		"exp": int(int(st.get("exp", 0)) * exp_mul), "col": int(st.get("col", 0)), "drop": drop, "boss": int(st.get("boss", 0)), "area": area_id,
	}
	Bridge.report_kill(rep)
	_kills += 1
	_smoke_kills += 1
	gold += int(rep["col"])
	exp_now += int(rep["exp"])
	# progres quest buru (tampilan; launcher yang menyimpan)
	for q in quests:
		if str(q.get("type", "")) == "KILL" and str(q.get("target", "")) == str(rep["mob"]) and int(q["prog"]) < int(q["count"]):
			q["prog"] = int(q["prog"]) + 1
			if int(q["prog"]) >= int(q["count"]):
				hud.feed("✔ " + Bridge.t("Quest selesai") + ": " + str(q.get("title", "")))
	hud.feed("+%d EXP   +%d Gold" % [rep["exp"], rep["col"]])
	if drop != "":
		hud.feed("%s: %s" % [Bridge.t("Dapat"), drop.replace("u_", "").replace("_", " ").capitalize()])
	fx.call("number", m.position + Vector3(0, float(m.get("height")) + 1.0, 0), "+%d EXP" % rep["exp"], 4)
	if target == m:
		target = null

func on_player_dead() -> void:
	revive_t = REVIVE_TIME

# ---------------------------------------------------------------------------
# Loop
# ---------------------------------------------------------------------------

func _process(delta: float) -> void:
	if _loading or world == null:
		return
	if _hitstop > 0.0:
		_hitstop -= delta
		delta *= 0.15
	if Bridge.smoke:
		_smoke_step()
	var stick: Vector2 = hud.move
	if hud.attack_held:
		player.call("attack")
	player.call("update", delta, stick, cam.get("yaw"))
	var tw = world.get("town")
	if tw != null:
		tw.player_pos = player.position
	for m in monsters:
		(m as Node3D).call("update", delta, player)
	# revive
	if not player.get("alive"):
		revive_t -= delta
		if revive_t <= 0.0:
			var rp: Vector3 = world.get("hub")
			if world.get("town") != null:
				rp += Vector3(0, 0, 30.0)
			player.call("revive", rp)
			cam.call("snap", player.position, player.get("yaw"))
	safe = in_safe_zone(player.position)
	# target HUD
	var t: Node3D = pick_target(player.position, player.get("yaw"), 24.0)
	if t:
		target = t
	elif target and (not is_instance_valid(target) or not target.get("alive") or (target.position - player.position).length() > 30.0):
		target = null
	_check_gates(delta)
	_check_interact()
	world.call("update_grass", player.position)
	world.call("spin_gates", delta)
	cam.call("update", delta, player.position, world)

func _check_interact() -> void:
	interact_label = ""
	_interact_action = ""
	_interact_item = {}
	if food_until > 0.0 and _now() > food_until:
		food_until = 0.0
		if _base_atk >= 0:
			player.set("atk", _base_atk)
	var list: Array = []
	var t = world.get("town")
	if t != null:
		list = t.interacts
	elif world.get("is_interior") == true:
		list = world.get("interacts")
	if list.is_empty() or not player.get("alive"):
		return
	var best := 3.2 if t == null else 4.5
	for it in list:
		var ip: Vector3 = it["pos"]
		var d := Vector2(ip.x - player.position.x, ip.z - player.position.z).length()
		if d < best:
			best = d
			_interact_item = it
			interact_label = str(it["label"])
			_interact_action = str(it["action"])
	interact_button = {"enter": "MASUK", "exit": "KELUAR", "desk": "BICARA", "room": "BUKA", "sleep": "TIDUR", "villa_desk": "BICARA", "villa": "BUKA", "cook": "MASAK", "bath": "MANDI", "storage": "BUKA", "food_small": "PESAN", "talk": "BICARA", "rest": "ISTIRAHAT", "food": "PESAN",
		"bard": "DENGAR", "rumor": "DENGAR", "map": "TELEPORT", "city": "BUKA"}.get(_interact_action, "MASUK")

func _check_gates(delta: float) -> void:
	_gate_cool = maxf(_gate_cool - delta, 0.0)
	var on := ""
	var locked := false
	for g in world.get("gates"):
		var gp: Vector3 = g["pos"]
		if Vector2(player.position.x - gp.x, player.position.z - gp.z).length() < GATE_R:
			on = g["id"]
			locked = g["locked"]
	if on == "" or _gate_cool > 0.0 or not player.get("alive"):
		gate_progress = 0.0
		_gate_id = ""
		return
	if locked:
		if _gate_id != on:
			hud.toast("%s · %s" % [Bridge.t("Gerbang terkunci"), Areas.display_name(on)])
		_gate_id = on
		gate_progress = 0.0
		return
	if _gate_id != on:
		_gate_id = on
		gate_progress = 0.0
	gate_name = Areas.display_name(on)
	gate_progress += delta / GATE_TIME
	if gate_progress >= 1.0:
		gate_progress = 0.0
		_gate_id = ""
		if Areas.is_field(on) or Areas.is_city(on):
			load_area(on, area_id)
		else:
			# kota & tangga Floor 2 tetap di launcher (2D)
			Bridge.exit_world(on)

# ---------------------------------------------------------------------------
# Mode uji CI: jelajahi semua area, bertarung, bunuh, ambil tangkapan layar, lalu keluar
# ---------------------------------------------------------------------------

func _smoke_step() -> void:
	_smoke_f += 1
	if _smoke_f == 8 and Areas.is_city(area_id):
		cam.set("dist", 55.0)
		cam.set("pitch", 0.75)
	elif _smoke_f == 11 and Areas.is_city(area_id):
		_shot("%s_o" % area_id)
		cam.set("dist", 9.0)
		cam.set("pitch", 0.42)
	elif _smoke_f == 12:
		_shot("%s_a" % area_id)
		player.set("atk", 99999)
		player.set("max_hp", 999999)
		player.set("hp", 999999)
	elif _smoke_f == 14:
		# dekati monster terdekat
		var best: Node3D = null
		var bd := INF
		for m in monsters:
			var mn: Node3D = m
			var d := mn.position.distance_to(player.position)
			if mn.get("alive") and d < bd:
				bd = d
				best = mn
		if best:
			var off := Vector3(2.0, 0, 0)
			player.call("place_at", best.position + off, atan2(-off.x, -off.z))
			cam.call("snap", player.position, player.get("yaw"))
	elif _smoke_f > 14 and _smoke_f < 70:
		player.call("attack")
		if _smoke_f == 30:
			player.call("skill")
		if _smoke_f == 40:
			player.call("dodge", Vector2(0.5, -0.5), cam.get("yaw"))
		if area_id == "PLAINS":
			if _smoke_f == 41:
				player.call("cast_slot", 2)
				player.call("cast_slot", 1)
				player.call("use_potion", "hp")
				hud.feed("Smoke: skill slot ok")
			elif _smoke_f == 44:
				hud.call("toggle_panel", "status")
			elif _smoke_f == 45:
				_shot("HUD_status")
				hud.call("toggle_panel", "bag")
			elif _smoke_f == 46:
				_shot("HUD_bag")
				hud.call("toggle_panel", "bag")
				hud.call("toggle_panel", "skills")
			elif _smoke_f == 47:
				_shot("HUD_skills")
				hud.call("toggle_panel", "skills")
				hud.call("toggle_panel", "tab_p")
				player.call("cast_slot", 0)
		if _smoke_f == 50:
			_shot("%s_b" % area_id)
		if Areas.is_city(area_id):
			if _smoke_f == 51:
				var tw3 = world.get("town")
				for it in tw3.interacts:
					if it.get("kind", "") == "inn":
						_interact_item = it
				if not _interact_item.is_empty():
					_enter_interior("inn", 7, "Penginapan")
			elif _smoke_f == 54:
				gold = 99999
				inn.desk(area_id, 0, "Inn")
			elif _smoke_f == 55:
				_shot("%s_desk" % area_id)
				dialog_choice(0)
				dialog_choice(0)
				var s0: Dictionary = inn.stay()
				print("SMOKE inn stay room=%s" % str(s0.get("room", "-")))
			elif _smoke_f == 56:
				_shot("%s_inn" % area_id)
				var s1: Dictionary = inn.stay()
				if not s1.is_empty():
					_enter_interior("inn_room", int(s1["room"]), "Kamar", int(s1["room"]))
			elif _smoke_f == 60:
				_sleep()
				inn.store("herb", 5)
				open_storage()
			elif _smoke_f == 61:
				_shot("%s_room" % area_id)
				hud.set("_fade", 0.0)
				hud.call("hide_storage")
				_exit_interior()
				inn.desk(area_id, 0, "Inn")
				dialog_choice(0)
				print("SMOKE inn checkout stay=%s stored=%d" % [str(inn.stay().is_empty()), inn.stored_count()])
				_exit_interior()
				_enter_interior("bar", 9, "Bar")
			elif _smoke_f == 66:
				_shot("%s_bar" % area_id)
				print("SMOKE interior ok in %s" % area_id)
				_exit_interior()
				inn.villa_desk(area_id)
				dialog_choice(0)
				dialog_choice(0)
				var vv: Dictionary = inn.villa()
				print("SMOKE villa=%s" % str(vv.get("villa", "-")))
				if not vv.is_empty():
					_enter_interior("villa", 500, "Villa", int(vv["villa"]))
			elif _smoke_f == 69:
				_shot("%s_villa" % area_id)
				_exit_interior()
				inn.villa_desk(area_id)
				dialog_choice(0)
	elif _smoke_f == 70:
		# pastikan jalur kill + laporan teruji
		for m in monsters:
			var mn: Node3D = m
			if mn.get("alive"):
				if mn.call("take_damage", 999999, false, player.position):
					on_kill(mn)
				break
		if Areas.is_city(area_id):
			var tw = world.get("town")
			print("SMOKE city %s: interacts=%d villagers=%d" % [area_id, tw.interacts.size(), tw.villagers.size()])
			if not tw.interacts.is_empty():
				player.call("place_at", tw.interacts[0]["pos"] + Vector3(1.0, 0, 1.0), 0.0)
				_check_interact()
				print("SMOKE interact: %s" % interact_label)
		print("SMOKE area %s: monsters=%d gates=%d kills=%d fps=%d" % [area_id, monsters.size(), (world.get("gates") as Array).size(), _smoke_kills, Engine.get_frames_per_second()])
	elif _smoke_f == 73 and area_id == "SYLVARIA":
		var tw2 = world.get("town")
		if not tw2.villagers.is_empty():
			var vn: Node3D = tw2.villagers[0]["node"]
			tw2.villagers[0]["wait"] = 99.0
			var hubp: Vector3 = world.get("hub")
			vn.position = Vector3(hubp.x, 0, hubp.z + 40.0)
			vn.position.y = world.call("height_at", vn.position.x, vn.position.z)
			vn.rotation.y = 0.0
			player.call("place_at", vn.position + Vector3(0, 0, 3.0), PI)
			cam.call("snap", player.position, PI)
			cam.set("dist", 5.0)
	elif _smoke_f == 77 and area_id == "SYLVARIA":
		_shot("SYLVARIA_elf")
		cam.set("dist", 9.0)
	elif _smoke_f == 73 and area_id == "PORT":
		player.call("place_at", Vector3(88, 0, 28), PI * 0.5)
		cam.call("snap", player.position, PI * 0.5)
	elif _smoke_f == 77 and area_id == "PORT":
		_shot("PORT_pier")
	elif _smoke_f == 79 and Areas.is_city(area_id):
		var twh = world.get("town")
		if twh != null and not (twh.hill as Dictionary).is_empty():
			var hv: float = float(twh.hill["ve"])
			var at: Vector2 = twh.hp(-24.0, hv - 30.0)
			var look: Vector2 = twh.hp(30.0, float(twh.hill["vc"]))
			player.call("place_at", Vector3(at.x, 0, at.y), atan2(look.x - at.x, look.y - at.y))
			cam.call("snap", player.position, atan2(look.x - at.x, look.y - at.y) + PI)
			cam.set("dist", 38.0)
			cam.set("pitch", 0.55)
	elif _smoke_f == 81 and Areas.is_city(area_id):
		_shot("%s_hill" % area_id)
	elif _smoke_f == 82:
		_smoke_i += 1
		_smoke_f = 0
		if _smoke_i >= _smoke_order.size():
			# uji perubahan kualitas sekali
			print("SMOKE OK kills=%d" % _kills)
			get_tree().quit(0)
			return
		load_area(_smoke_order[_smoke_i], area_id)

func _shot(tag: String) -> void:
	var dir := OS.get_environment("SAO_SHOTS")
	if dir == "" or DisplayServer.get_name() == "headless":
		return
	var img := get_viewport().get_texture().get_image()
	if img:
		img.save_png("%s/%s.png" % [dir, tag])
