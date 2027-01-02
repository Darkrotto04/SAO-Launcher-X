extends Node3D
## Akar dunia 3D Floor 1: memuat area, pemain, kamera, monster, HUD; gerbang antar area;
## laporan kill ke launcher; mode uji otomatis (--smoke) untuk CI.
const Snd = preload("res://scripts/sound.gd")

const Areas = preload("res://scripts/areas.gd")
const WorldScript = preload("res://scripts/world.gd")
const FxScript = preload("res://scripts/fx.gd")
const PlayerScript = preload("res://scripts/player.gd")
const MonsterScript = preload("res://scripts/monster.gd")
const CamScript = preload("res://scripts/cam.gd")
const HudScript = preload("res://scripts/hud.gd")
const InteriorScript = preload("res://scripts/interior.gd")
const GelanggangScript = preload("res://scripts/gelanggang.gd")
const WarlandScript = preload("res://scripts/warland.gd")
const Floors = preload("res://scripts/floors.gd")

const GATE_R := 3.4
const GATE_TIME := 1.6
const SAFE_R := 22.0
const REVIVE_TIME := 5.0
const REVIVE_ASK := 30.0        # lama menunggu pilihan pemain sebelum dibawa ke titik simpan
const REVIVE_ITEM := "revive_scroll"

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
var revive_ask := false        # peringatan LANJUTKAN sedang berlaku
var p_def := 0
var _loading := false
var _hitstop := 0.0
var _kills := 0

# mode uji
var _smoke_order := ["TOWN", "PORT", "SYLVARIA", "FORTRESS", "PLAINS", "LAKE", "MINES", "RUINS", "WOODS", "HIVE", "LAIR", "DUNGEON",
	"URBUS", "PASTURE", "MESA", "CANYON", "MARSH", "VALLEY", "GORGE", "LABYRINTH2", "ARCHOS", "GLADE", "FALLS", "MOOR", "FROST", "HOLLOW", "ELFWOOD", "LABYRINTH3",
	"TIDEWATER", "REEF", "LAGOON", "MANGROVE", "WRECK", "PEARL", "STORM", "LABYRINTH4",
	"TAMBORA", "ASHLAND", "SULFUR", "BURIED", "LAVA", "TEMPLES", "CALDERA", "LABYRINTH5",
	"POHPITU", "WATUGALUH", "TAMWLANG", "CANGGU", "SIMPING", "KUDADU", "MINANGA", "KOTAKAPUR", "MUARAJAMBI", "PEKAT", "SANGGAR", "DOMPU",
	"SARANJANA", "DAHA", "MAMENANG", "HANTANG", "JARING", "SUNDIAL", "GEARWOOD", "KAMANDANU", "SANDS", "LIBRARY", "CLOCKS", "LABYRINTH6"]
var interact_label := ""
var interact_button := "MASUK"
var _interact_item: Dictionary = {}
var _city_world: Node3D = null
var _stack: Array = []
var exp_now := 0
var exp_next := 100
var quests: Array = []
var party: Array = []
var _portrait_done := false
var allies: Array = []       # anggota party yang ikut bertarung (ally.gd), urutan sama dengan party
var _inn_ctx := {"inn": 0, "name": ""}
const NpcsScript = preload("res://scripts/npcs.gd")
var npcs: Node
const InnScript = preload("res://scripts/inn.gd")
const CharViewScript = preload("res://scripts/charview.gd")
const AllyScript = preload("res://scripts/ally.gd")
var charview: Node
var inn
var snd: Node
const Rift = preload("res://scripts/rift.gd")
var rift: RefCounted            # event dunia
var stall: Node3D             # toko pribadi (stall.gd)
var _door_pos := Vector3.ZERO
var _door_face := 0.0
var _saved_env: Environment = null
var rested_until := 0.0
var gold := 0
const RUMORS := [
	"Kabarnya Kobold Lord menyimpan harta di ruang terdalam Labirin.",
	"Serigala Dire di Hutan Bisikan lebih ganas saat senja.",
	"Pandai besi bilang senjata langka jatuh dari mini boss bertanda bintang.",
	"Konon tangga ke Floor 2 dijaga raksasa bertanduk.",
	"Lingkaran merah di tanah? Tekan HINDAR tepat waktu!",
	"Istirahat di penginapan memberi EXP lebih banyak setelahnya.",
	"Pedagang Hujung Galuh membeli ikan segar dengan harga bagus.",
	"Para elf Tarik menjaga Pohon Dunia sejak awal Aincrad.",
]
const SONGS := [
	"♪ Lagu para pendekar yang menembus lantai demi lantai…",
	"♪ Balada sang naga Tumapel dan ksatria pemberani…",
	"♪ Nyanyian ombak Hujung Galuh di bawah cahaya mercusuar…",
]
var _interact_action := ""
const CITY_CHAIN := ["TOWN", "PORT", "SYLVARIA", "FORTRESS"]
var _smoke_i := 0
var _smoke_f := 0
var _smoke_kills := 0

func _ready() -> void:
	get_tree().root.get_window().title = "SAO Launcher X · Aincrad 3D"
	if "--maps" in OS.get_cmdline_user_args():
		set_process(false)
		add_child(load("res://scripts/mapshot.gd").new())
		return
	if Bridge.bake:
		set_process(false)
		add_child(load("res://scripts/bake.gd").new())
		return
	if Bridge.session.has("portraits"):
		set_process(false)
		_portraits()
		return
	if bool(Bridge.session.get("preview", false)):
		set_process(false)
		add_child(load("res://scripts/creator.gd" if bool(Bridge.session.get("creator", false)) else "res://scripts/preview.gd").new())
		return
	quality = clampi(int(Bridge.session.get("gfx", 1)), 0, 2)
	quality = clampi(int(setting("gfx", quality)), 0, 2)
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
	cam.set("dist", CAM_DIST[clampi(int(setting("cam", 1)), 0, 2)])
	var layer := CanvasLayer.new()
	add_child(layer)
	hud = HudScript.new()
	hud.main = self
	hud.load_face()
	layer.add_child(hud)
	gold = int(Bridge.session.get("gold", 0))
	inn = InnScript.new(self)
	rift = Rift.new()
	rift.main = self
	duel.main = self
	snd = Snd.new()
	snd.name = "Sound"
	add_child(snd)
	snd.call("setup", self)
	stall = load("res://scripts/stall.gd").new()
	stall.name = "Stall"
	stall.main = self
	add_child(stall)
	npcs = NpcsScript.new()
	npcs.name = "NpcManager"
	npcs.main = self
	add_child(npcs)
	charview = CharViewScript.new()
	charview.name = "CharView"
	add_child(charview)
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
		for arg in OS.get_cmdline_user_args():
			if arg.begins_with("--areas="):
				_smoke_order = Array(arg.substr(8).split(","))
		start = _smoke_order[0]
	if not Areas.is_field(start) and not Areas.is_city(start):
		start = "PLAINS"
	save_area = str(Bridge.session.get("save", ""))
	load_area(start, "")
	var note := str(Bridge.session.get("notice", ""))
	if note != "":
		hud.toast(note)
		hud.feed(note)

var _back_at := -9999
var _spot_t := 0.0

## Titik terakhir di luar ruangan; di dalam rumah atau gelanggang yang tersimpan tetap titik di depan pintunya.
func _save_spot() -> void:
	if _loading or world == null or player == null or player.get("model") == null or not _stack.is_empty() or player.get("seated") or not player.get("alive"):
		return
	var p: Vector3 = player.position
	if area_id == "RIFT":
		return      # kembali dari minimize = di luar retakan, di tempat terakhir sebelum masuk
	Bridge.save_spot({"slot": int(Bridge.session.get("slot", 0)), "area": area_id, "x": p.x, "y": p.y, "z": p.z, "yaw": float(player.get("yaw")),
		"hp": float(player.get("hp")) / maxf(float(player.get("max_hp")), 1.0), "mp": float(player.get("mp")) / maxf(float(player.get("max_mp")), 1.0)})

func _notification(what: int) -> void:
	if what == NOTIFICATION_WM_GO_BACK_REQUEST:
		# tombol kembali: tutup dialog/jendela/panel dulu, baru keluar dunia
		if hud and hud.call("dialog_open"):
			dialog_close()
			return
		if hud and str(hud.get("panel")) != "":
			if str(hud.get("panel")) == "char":
				hud.call("_close_window")
			elif hud.window() and hud.window().back():
				pass
			else:
				hud.set("panel", "")
			return
		# keluar dunia = logout, jadi minta tekan dua kali
		if Time.get_ticks_msec() - _back_at > 2500:
			_back_at = Time.get_ticks_msec()
			if hud:
				hud.toast(Bridge.t("Tekan kembali sekali lagi untuk keluar dari dunia"))
			return
		Bridge.exit_world("")
	elif what == NOTIFICATION_APPLICATION_PAUSED or what == NOTIFICATION_APPLICATION_FOCUS_OUT:
		_save_spot()
	elif what == NOTIFICATION_APPLICATION_RESUMED or what == NOTIFICATION_APPLICATION_FOCUS_IN:
		if Bridge.refresh_session():
			_apply_refreshed()

# ---------------------------------------------------------------------------
# Muat area
# ---------------------------------------------------------------------------

func load_area(id: String, from: String) -> void:
	if _loading:
		return
	_loading = true
	if from != "" or world != null:
		Snd.play("portal", null, -6.0, 0.0)
	_gondola_end()
	hud.loading = true
	hud.loading_text = "%s %s…" % [Bridge.t("Memuat"), Areas.display_name(id)]
	hud.queue_redraw()
	await get_tree().process_frame
	await get_tree().process_frame
	area_id = id
	target = null
	fx.call("clear_all")
	if _mobfx:
		_mobfx.call("clear")
	npcs.clear()
	for m in monsters:
		(m as Node).queue_free()
	monsters.clear()
	if world:
		world.queue_free()
		world = null
		await get_tree().process_frame
	id = rift.before(id)
	area_id = id
	world = WorldScript.new()
	world.name = "World"
	world.set("run", _dungeon_run(id, from))
	add_child(world)
	move_child(world, 0)
	world.call("build", id, quality)
	# setup hanya sekali: dunia lama yang sudah dibebaskan terbaca null, jadi yang dicek adalah model pemain
	if player.get("model") == null:
		player.call("setup", Bridge.session, world, fx, self)
		recalc_gear_stats()
	else:
		player.set("world", world)
	p_def = int(player.get("defense"))
	for sp in world.get("spawn_points"):
		var ms := Areas.mob_stats(sp["mob"], int(sp["level"]))
		if sp.has("sid"):
			if int(sp["sid"]) in dungeon_dead():
				continue
			ms["sid"] = int(sp["sid"])
		_spawn(_dungeon_scale(Areas.make_elite(ms) if bool(sp.get("elite", false)) else ms), sp["pos"])
	for bp in world.get("boss_points"):
		if bp.has("sid"):
			if int(bp["sid"]) in dungeon_dead():
				continue
			bp["stats"]["sid"] = int(bp["sid"])
		if not rift.allow(bp):
			continue
		_spawn(_dungeon_scale(bp["stats"]), bp["pos"])
	npcs.enter(world, id)
	rift.enter(id)
	if in_dungeon():
		_door_item()
	# posisi awal: di gerbang asal (masuk dari area tetangga) atau alun-alun
	var hub: Vector3 = world.get("hub")
	var at: Vector3 = world.call("spawn_at")      # titik simpan: pelataran teleport / altar
	var face := atan2(hub.x - at.x, hub.z - at.z)
	for g in world.get("gates"):
		if g["id"] == from:
			var gp: Vector3 = g["pos"]
			var inward := (hub - gp)
			inward.y = 0.0
			inward = inward.normalized()
			at = gp + inward * (GATE_R + 5.0)
			face = atan2(inward.x, inward.z)
	var rs = Bridge.session.get("resume")
	if rs is Dictionary and str(rs.get("area", "")) == id and from == "":
		# kembali setelah diminimalkan: berdiri lagi di titik terakhir
		at = Vector3(float(rs["x"]), float(rs["y"]), float(rs["z"]))
		face = float(rs.get("yaw", face))
		player.set("hp", clampi(int(float(rs.get("hp", 1.0)) * int(player.get("max_hp"))), 1, int(player.get("max_hp"))))
		player.set("mp", int(float(rs.get("mp", 1.0)) * int(player.get("max_mp"))))
		_sync_t = 1.0
	Bridge.session.erase("resume")
	player.call("place_at", world.call("standable", at), face)
	if not player.get("alive"):
		player.call("revive", at)
	cam.call("snap", player.position, face)
	_spawn_allies()
	if not _pet_init:
		# hanya sekali saat masuk dunia; pet yang sudah disimpan tidak keluar lagi sampai dipanggil
		_pet_init = true
		if str(Bridge.session.get("pet", "")) != "":
			summon_pet(str(Bridge.session["pet"]))
	elif pet_node:
		pet_node.position = player.position + Vector3(1.5, 0, -1.5)
	if mount_out:
		call_mount(mount_out_id, player.position + Vector3(3.0, 0, -1.0))
	for sk in spirits:
		if is_instance_valid(spirits[sk]):
			spirits[sk].position = player.position + Vector3(float(SPIRIT[sk]["x"]), 0, -1.0)
	_gate_cool = 1.5
	gate_progress = 0.0
	world.call("update_grass", player.position)
	if Areas.is_city(id):
		hud.banner(Areas.display_name(id), Bridge.t("Desa · Zona aman" if Areas.is_village(id) else "Kota · Zona aman"))
		save_here(false)
		_visit_city(id)
	else:
		var a: Dictionary = Areas.AREAS[id]
		if world.get("checkpoint") != Vector3.INF and save_area != id:
			save_here(false)
			hud.feed(Bridge.t("Titik cek: pintu labirin"))
		hud.banner(Areas.display_name(id), "Lv %d–%d" % [a["lv"][0], a["lv"][1]] + ("" if Bridge.lang == "en" else " · " + str(a["mood"])))
	hud.loading = false
	_loading = false
	_spot_t = 0.0      # titik terakhir langsung dicatat: launcher tahu dunianya sudah tampil
	if not _portrait_done:
		_portrait_done = true
		_bake_portrait()
	if travel_goal != "":
		if travel_goal == area_id:
			travel_goal = ""
			hud.toast(Bridge.t("Sampai di tujuan"))
			if not rift.cur.is_empty() and not rift.done(rift.cur) and _quest_goal.is_empty():
				go_rift()
			if not _quest_goal.is_empty():
				_quest_arrived()
		else:
			await get_tree().create_timer(0.6).timeout
			world_travel(travel_goal)

# ---------------------------------------------------------------- labirin (dungeon)
# Satu kunjungan = satu keadaan di Bridge.state["dun"]: monster yang kalah tidak muncul lagi, dua mini boss memegang kunci,
# pintu besar ruang boss dibuka dengan kedua kunci, dan portal keluar terbuka setelah final boss kalah.

# ---- kesulitan, waktu, dan Hall of Fame labirin
## id: [nama, warna, pengali HP, serangan, hadiah, penalti EXP saat mati]
const DIFF := {
	"EASY": ["Easy", "66bb6a", 0.7, 0.75, 0.7, 0.5], "NORMAL": ["Normal", "42a5f5", 1.0, 1.0, 1.0, 1.0],
	"HARD": ["Hard", "ff7043", 1.8, 1.35, 1.8, 1.25], "EXTREME": ["Extreme", "d500f9", 3.5, 1.9, 3.2, 1.5],
}

func hall() -> Dictionary:
	var h = Bridge.session.get("hall")
	return h if h is Dictionary else {}

## Labirin [id] sudah pernah ditaklukkan (oleh karakter mana pun di akun ini).
func conquered(id: String) -> bool:
	return hall().has(id) and (hall()[id] as Dictionary).has("first")

## Catatan waktu tercepat [id] di kesulitan [d], urut dari yang tercepat.
func hall_runs(id: String, d: String) -> Array:
	var h = hall().get(id)
	var l = (h as Dictionary).get(d, []) if h is Dictionary else []
	return l if l is Array else []

static func clock(sec: float) -> String:
	var t := maxi(0, int(sec))
	return "%d:%02d:%02d" % [t / 3600, t / 60 % 60, t % 60] if t >= 3600 else "%02d:%02d" % [t / 60, t % 60]

func dungeon_diff() -> Array:
	return DIFF[str(dungeon_state().get("d", "NORMAL"))] if DIFF.has(str(dungeon_state().get("d", "NORMAL"))) else DIFF["NORMAL"]

var _diff_pick := ""

static func is_labyrinth(id: String) -> bool:
	return Areas.AREAS.has(id) and str(Areas.AREAS[id]["biome"]) == "dungeon"

## Portal labirin: pilih kesulitan sebelum masuk.
func _ask_difficulty(id: String) -> void:
	if auto_on:
		# AUTO memakai pilihan terakhir supaya tidak berhenti di portal
		_diff_pick = str(Bridge.state.get("dun_diff", "NORMAL"))
		load_area(id, area_id)
		return
	player.set("nav_path", [])
	var lv: Array = Areas.AREAS[id]["lv"]
	var opts := []
	for d in DIFF:
		var e: Array = DIFF[d]
		var l := hall_runs(id, d)
		opts.append(["%s  ·  HP ×%s · %s ×%s · %s ×%s" % [e[0], _mul(e[2]), "ATK", _mul(e[3]), Bridge.t("hadiah"), _mul(e[4])], d,
			("🏆 %s · %s" % [clock(float(l[0]["t"])), str(l[0]["n"])]) if not l.is_empty() else Bridge.t("Belum ada rekor")])
	opts.append([Bridge.t("Lihat Hall of Fame"), "hall", ""])
	opts.append([Bridge.t("Batal"), "no", ""])
	var first = (hall().get(id, {}) as Dictionary).get("first")
	var txt := "Lv %d–%d\n" % [lv[0], lv[1]]
	txt += (Bridge.t("Penakluk pertama: %s") % ("%s · LV %d" % [str(first["n"]), int(first["lv"])])) if first is Dictionary else Bridge.t("Labirin ini belum pernah ditaklukkan. Jadilah yang pertama!")
	txt += "\n" + Bridge.t("Waktu dihitung sejak masuk sampai final boss kalah. Pilih tingkat kesulitan.")
	open_dialog(Areas.display_name(id), txt, opts, func(v: String) -> void:
		if DIFF.has(v):
			_diff_pick = v
			Bridge.state["dun_diff"] = v
			Bridge.save_state()
			load_area(id, area_id)
		elif v == "hall":
			_gate_cool = 3.0
			hud.hall_area = id
			hud.panel = "hall"
		else:
			_gate_cool = 3.0
	, {"name": Areas.display_name(id), "who": "labyrinth", "board": true, "icon": "eq_key"})

static func _mul(v: float) -> String:
	return ("%.2f" % v).rstrip("0").rstrip(".")

## Sesuaikan monster labirin dengan kesulitan yang dipilih.
func _dungeon_scale(st: Dictionary) -> Dictionary:
	if not is_labyrinth(area_id):
		return st
	var e := dungeon_diff()
	st["hp"] = maxi(1, int(int(st["hp"]) * float(e[2])))
	st["atk"] = maxi(1, int(int(st["atk"]) * float(e[3])))
	for k in ["exp", "col"]:
		st[k] = int(int(st.get(k, 0)) * float(e[4]))
	return st

## Final boss kalah: catat waktu, umumkan penaklukan pertama dan rekor.
func _dungeon_record(d: Dictionary) -> void:
	var t := float(d.get("t", 0.0))
	var df := str(d.get("d", "NORMAL"))
	if t <= 0.0:
		return
	var run := {"a": area_id, "d": df, "t": snappedf(t, 0.1), "n": str(player.get("display")), "lv": int(player.get("level")), "at": int(Time.get_unix_time_from_system())}
	var old := hall_runs(area_id, df)
	var is_first := not conquered(area_id)
	Snd.play("victory", null, 0.0, 0.0)
	var best := old.is_empty() or t < float(old[0]["t"])
	var all := hall()
	var h: Dictionary = all.get(area_id, {})
	if is_first:
		h["first"] = run
	var list := old.duplicate()
	list.append(run)
	list.sort_custom(func(a, b): return float(a["t"]) < float(b["t"]))
	h[df] = list.slice(0, 10)
	all[area_id] = h
	Bridge.session["hall"] = all
	Bridge.report_event({"hall": run})
	var nm := Areas.display_name(area_id)
	var tail := "%s · %s" % [DIFF[df][0], clock(t)]
	if is_first:
		hud.notice_big(Bridge.t("PENAKLUKAN PERTAMA"), "%s · %s" % [nm, tail], Color(1.0, 0.82, 0.36))
		hud.feed("🏆 " + Bridge.t("%s menjadi penakluk pertama %s!") % [run["n"], nm])
	elif best:
		hud.notice_big(Bridge.t("REKOR BARU"), "%s · %s  (%s)" % [nm, tail, "-" + clock(float(old[0]["t"]) - t)], Color(0.45, 0.95, 1.0))
		hud.feed("🏆 " + Bridge.t("Rekor baru %s: %s") % [nm, tail])
	else:
		hud.feed("⏱ %s · %s: %s" % [nm, tail, Bridge.t("rekor") + " " + clock(float(old[0]["t"]))])
	fx.call("ring", player.position, Color(1.0, 0.85, 0.4), 10.0, 1.0)
	Bridge.vibrate(120)

func in_dungeon() -> bool:
	return world != null and world.get("door_node") != null

func dungeon_state() -> Dictionary:
	var d = Bridge.state.get("dun")
	return d if d is Dictionary else {}

func dungeon_dead() -> Array:
	var out := []
	for x in dungeon_state().get("dead", []):
		out.append(int(x))
	return out

func dungeon_left() -> int:
	var n := 0
	for m in monsters:
		if m.get("alive"):
			n += 1
	return n

## Masuk lewat gerbang = kunjungan baru. Kembali setelah diminimalkan atau login di dalam = lanjut kunjungan lama.
func _dungeon_run(id: String, from: String) -> Dictionary:
	if not (Areas.AREAS.has(id) and str(Areas.AREAS[id]["biome"]) == "dungeon"):
		if Bridge.state.has("dun"):
			Bridge.state.erase("dun")
		return {}
	var d := dungeon_state()
	if from != "" or str(d.get("a", "")) != id:
		d = {"a": id, "seed": randi() % 1000000 + 1, "dead": [], "keys": 0, "open": false, "done": false, "d": _diff_pick if _diff_pick != "" else str(Bridge.state.get("dun_diff", "NORMAL")), "t": 0.0}
		_diff_pick = ""
		Bridge.state["dun"] = d
		if from != "":
			Bridge.state.erase("cp")
		Bridge.save_state()
	return d

func _door_item() -> void:
	if world.get("door_open"):
		return
	var f: Vector2 = Labyrinth.door_at(area_id)["front"]
	npcs.interacts.append({"pos": Vector3(f.x, world.call("height_at", f.x, f.y), f.y), "label": Bridge.t("Pintu Ruang Boss"), "action": "bossdoor"})

const Labyrinth = preload("res://scripts/labyrinth.gd")

## Pintu besar: butuh 2 kunci dari 2 mini boss. Kunci baru dipakai setelah pemain menyetujui.
func _ask_door() -> void:
	var n := int(dungeon_state().get("keys", 0))
	var who := {"name": Bridge.t("Pintu Ruang Boss"), "who": "bossdoor", "board": true, "icon": "eq_key"}
	if n < Labyrinth.KEYS:
		open_dialog(Bridge.t("Pintu Ruang Boss"), Bridge.t("Pintu ini terkunci rapat. Dibutuhkan 2 Kunci Boss. Kedua mini boss di labirin ini masing-masing memegang satu.") + "\n" + Bridge.t("Kunci Boss") + ": %d / %d" % [n, Labyrinth.KEYS],
			[[Bridge.t("Kembali"), "no"]], func(_v: String) -> void: pass, who)
		return
	open_dialog(Bridge.t("Pintu Ruang Boss"), Bridge.t("Gunakan 2 Kunci Boss untuk membuka pintu ini? Final boss menunggu di dalam."),
		[[Bridge.t("Gunakan 2 Kunci Boss"), "yes"], [Bridge.t("Belum siap"), "no"]], func(v: String) -> void:
			if v == "yes":
				_open_door()
	, who)

func _open_door() -> void:
	var d := dungeon_state()
	if int(d.get("keys", 0)) < Labyrinth.KEYS or bool(d.get("open", false)):
		return
	d["keys"] = 0
	d["open"] = true
	Bridge.save_state()
	world.call("unlock_door")
	Snd.play("door", null, 0.0, 0.0)
	npcs.interacts = npcs.interacts.filter(func(i: Dictionary) -> bool: return str(i["action"]) != "bossdoor")
	shake(0.6)
	Bridge.vibrate(60)
	hud.banner(Bridge.t("Pintu Ruang Boss terbuka"), Bridge.t("Bersiaplah melawan final boss"))

## Dipanggil on_kill di labirin.
func _dungeon_kill(st: Dictionary) -> void:
	var d := dungeon_state()
	if not st.has("sid") or d.is_empty():
		return
	(d["dead"] as Array).append(int(st["sid"]))
	match int(st.get("boss", 0)):
		1:
			d["keys"] = mini(int(d.get("keys", 0)) + 1, Labyrinth.KEYS)
			var kt := Bridge.t("Kunci Boss") + " %d / %d" % [int(d["keys"]), Labyrinth.KEYS]
			hud.banner(kt, Bridge.t("Pintu Ruang Boss sudah bisa dibuka") if int(d["keys"]) >= Labyrinth.KEYS else Bridge.t("Masih ada satu mini boss pemegang kunci"))
			hud.feed("🗝 " + kt + (" · " + Bridge.t("disimpan ketua party") if not allies.is_empty() else ""))
			Bridge.vibrate(40)
		2:
			d["done"] = true
			_dungeon_record(d)
			world.call("_exit_gate")
			hud.banner(Bridge.t("Labirin ditaklukkan"), Bridge.t("Portal keluar terbuka di ruang boss"))
			hud.feed(Bridge.t("Portal keluar terbuka di ruang boss"))
	Bridge.save_state()

## Area titik simpan terakhir: tempat login dan bangkit (kota = pelataran teleport, lapangan = altar).
var save_area := ""

func save_here(tell := true) -> void:
	if area_id == "RIFT":
		return      # dimensi sementara tidak bisa menjadi titik simpan
	if save_area == area_id:
		return
	save_area = area_id
	Bridge.state.erase("cp")
	Bridge.report_event({"save": area_id})
	if tell:
		player.set("hp", player.get("max_hp"))
		player.set("mp", player.get("max_mp"))
		fx.call("ring", player.position, Color(0.5, 0.9, 1.0), 3.0, 0.6)
		Bridge.vibrate(30)
		hud.toast(Bridge.t("Titik simpan: %s · HP & MP penuh") % Areas.display_name(area_id))
		hud.feed(Bridge.t("Kamu akan login dan bangkit di sini"))

## Titik cek di labirin: pintu masuk tersimpan sendiri, lalu altar di depan ruang boss begitu dilewati.
func _check_checkpoint() -> void:
	var cp: Vector3 = world.get("checkpoint")
	if cp == Vector3.INF or not player.get("alive"):
		return
	if Vector2(cp.x - player.position.x, cp.z - player.position.z).length() > 9.0:
		return
	if save_area == area_id and str(Bridge.state.get("cp", "")) == area_id:
		return
	save_here(false)
	Bridge.state["cp"] = area_id
	Bridge.save_state()
	player.set("hp", player.get("max_hp"))
	player.set("mp", player.get("max_mp"))
	fx.call("ring", cp, Color(1.0, 0.8, 0.4), 4.0, 0.7)
	Bridge.vibrate(30)
	hud.toast(Bridge.t("Titik cek: depan ruang boss · HP & MP penuh"))
	hud.feed(Bridge.t("Kalau kalah melawan boss, kamu bangkit di sini"))

## Bangkit di titik simpan terakhir, walau itu di area lain.
func _revive() -> void:
	if duel.on():
		duel.player_back()
		return
	if revive_ask:
		_pay_death(1.0)
	revive_ask = false
	if hud.call("dialog_open"):
		dialog_close()
	if not _stack.is_empty():
		# kalah di dalam gelanggang: bangkit di pintu gelanggang
		player.call("revive", world.get("hub"))
	elif save_area != "" and save_area != area_id and (Areas.AREAS.has(save_area) or Areas.is_city(save_area)):
		player.call("revive", player.position)
		load_area(save_area, "")
		return
	else:
		player.call("revive", world.call("standable", world.call("spawn_at")))
	cam.call("snap", player.position, player.get("yaw"))

## Kota dikunjungi: buka kota berikutnya di rantai dan laporkan ke launcher.
func _visit_city(id: String) -> void:
	Bridge.report_visit(id)
	var i := CITY_CHAIN.find(id)
	var locked: Array = Bridge.session.get("locked", [])
	if i >= 0 and i + 1 < CITY_CHAIN.size():
		locked.erase(CITY_CHAIN[i + 1])
	Bridge.session["locked"] = locked

## Buat ulang anggota party di samping pemain (dipanggil saat memuat area / data party berubah).
func _spawn_allies() -> void:
	if player.get("hc"):
		(player.get("hc") as Node).call("clear")
	for a in allies:
		if is_instance_valid(a):
			(a as Node).queue_free()
	allies.clear()
	for i in mini(party.size(), 3):
		var d = party[i]
		if not (d is Dictionary) or not d.has("hp"):
			continue
		var a: Node3D = AllyScript.new()
		add_child(a)
		a.call("setup", d, i, self, fx)
		a.position = a.call("_follow_point", player)
		a.position.y = float(world.call("height_at", a.position.x, a.position.z))
		a.set("yaw", float(player.get("yaw")))
		allies.append(a)

# --- tunggangan & pet
var riding_id := ""
var pet_id := ""
var pet_node: Node3D = null
var _pet_init := false
const PetScript = preload("res://scripts/pet.gd")

func _find_in(key: String, id: String) -> Dictionary:
	var l = Bridge.session.get(key, [])
	if l is Array:
		for e in l:
			if e is Dictionary and str(e.get("id", "")) == id:
				return e
	return {}

func active_ride(tab: String) -> String:
	return riding_id if tab == "mount" else pet_id

## Tunggangan yang dipanggil keluar tetapi belum dinaiki: berdiri dan mengikuti pemain (mount_pet.gd).
var mount_out: Node3D = null
var mount_out_id := ""
const MountOutScript = preload("res://scripts/mount_out.gd")

func call_mount(id: String, at := Vector3.INF) -> void:
	if mount_out:
		mount_out.queue_free()
		mount_out = null
	mount_out_id = ""
	var e := _find_in("mounts", id)
	if e.is_empty():
		return
	mount_out = MountOutScript.new()
	mount_out.call("setup", str(e.get("kind", "HORSE")), str(e.get("name", "")))
	add_child(mount_out)
	mount_out_id = id
	var side := Vector3(cos(float(player.get("yaw"))), 0, -sin(float(player.get("yaw")))) * 3.0
	mount_out.position = at if at != Vector3.INF else player.position + side
	mount_out.position.y = float(world.call("height_at", mount_out.position.x, mount_out.position.z))
	mount_out.rotation.y = float(player.get("yaw"))
	if at == Vector3.INF:
		fx.call("burst", mount_out.position + Vector3(0, 1.2, 0), Color(1.0, 0.9, 0.6), 22, 4.0)
		hud.feed("🐎 " + str(e.get("name", "")) + " · " + Bridge.t("dipanggil"))
		Bridge.report_event({"mount": id})

## Pemain turun (tombol, skill, atau serangan): tunggangan langsung disimpan dan baru keluar lagi bila dipanggil.
func on_dismount(at: Vector3) -> void:
	if riding_id != "":
		riding_id = ""
		if _stack.is_empty() and not _loading:
			fx.call("burst", at + Vector3(0, 1.2, 0), Color(1.0, 0.9, 0.6), 18, 3.5)

## Data tunggangan / pet untuk tombol pintas: yang sedang keluar, yang terakhir dipakai, atau yang pertama dimiliki.
func quick_entry(tab: String) -> Dictionary:
	var key := "mounts" if tab == "mount" else "pets"
	for id in [active_ride(tab), mount_out_id if tab == "mount" else "", str(Bridge.state.get("last_" + tab, "")), str(Bridge.session.get(tab, ""))]:
		if str(id) != "":
			var e := _find_in(key, str(id))
			if not e.is_empty():
				return e
	var l = Bridge.session.get(key, [])
	return l[0] if l is Array and not (l as Array).is_empty() and l[0] is Dictionary else {}

func _remember(tab: String, id: String) -> void:
	if str(Bridge.state.get("last_" + tab, "")) != id:
		Bridge.state["last_" + tab] = id
		Bridge.save_state()

## Tombol pintas tunggangan: naik langsung, atau turun dan simpan.
func quick_mount() -> void:
	if player.get("seated") or not player.get("alive"):
		return
	if riding_id != "":
		ride("")
		return
	var e := quick_entry("mount")
	if e.is_empty():
		hud.toast(Bridge.t("Belum punya tunggangan · beli di Kandang kota"))
		return
	ride(str(e.get("id", "")))

## Tombol pintas pet: panggil atau simpan.
func quick_pet() -> void:
	if pet_id != "":
		summon_pet("")
		return
	var e := quick_entry("pet")
	if e.is_empty():
		hud.toast(Bridge.t("Belum punya pet"))
		return
	summon_pet(str(e.get("id", "")))

func ride(id: String) -> void:
	if id == "":
		player.call("dismount")
		riding_id = ""
		return
	call_mount("")
	var e := _find_in("mounts", id)
	if e.is_empty():
		return
	if not _stack.is_empty():
		hud.toast(Bridge.t("Tidak bisa menunggang di dalam bangunan"))
		return
	player.call("set_mount", str(e.get("kind", "HORSE")), float(e.get("speed", 0.2)))
	riding_id = id
	_remember("mount", id)
	Bridge.report_event({"mount": id})
	hud.feed("🐎 " + str(e.get("name", "")))

# --- roh panggilan Summoner: bertarung seperti pet selama SPIRIT_T detik, boleh beberapa jenis sekaligus
var spirits := {}
const SPIRIT_T := 40.0
const SPIRIT := {
	"SPIRIT": {"kind": "FOX", "x": -1.7, "share": 0.55, "col": Color(1.0, 0.45, 0.15), "slots": ["burst", "bolt"], "skills": [{"id": "burst", "name": "Flame Burst", "type": "AREA", "power": 1.8, "cd": 7, "col": "FF7043"}, {"id": "bolt", "name": "Fire Bolt", "type": "ATTACK", "power": 1.5, "cd": 4, "col": "FFAB40"}]},
	"GOLEM": {"kind": "GOLEM", "x": -3.0, "share": 0.65, "col": Color(0.75, 0.62, 0.45), "slots": ["slam", "quake"], "skills": [{"id": "slam", "name": "Stone Slam", "type": "STUN", "power": 1.7, "cd": 7, "col": "BCAAA4"}, {"id": "quake", "name": "Quake", "type": "SLOW", "power": 1.4, "cd": 9, "col": "A1887F"}]},
	"PHOENIX": {"kind": "PHOENIX", "x": 3.0, "share": 0.9, "col": Color(1.0, 0.75, 0.25), "slots": ["nova", "ray"], "skills": [{"id": "nova", "name": "Holy Fire", "type": "AREA", "power": 2.2, "cd": 6, "col": "FFD54F"}, {"id": "ray", "name": "Sun Ray", "type": "ATTACK", "power": 2.0, "cd": 4, "col": "FFF59D"}]}}

func summon_spirit(kind: String, power: float) -> void:
	if not SPIRIT.has(kind):
		return
	if spirits.has(kind) and is_instance_valid(spirits[kind]):
		(spirits[kind] as Node).queue_free()
	var d: Dictionary = SPIRIT[kind]
	var n: Node3D = PetScript.new()
	n.set("side_x", d["x"])
	n.set("share", float(d["share"]) * power)
	n.set("life", SPIRIT_T)
	n.call("setup", {"kind": d["kind"], "atk0": 5, "slots": d["slots"], "skills": d["skills"], "gear": []}, self, fx)
	add_child(n)
	n.position = world.call("standable", player.position + Vector3(float(d["x"]), 0, -1.0))
	spirits[kind] = n
	fx.call("ring", n.position, d["col"], 2.6, 0.7)
	fx.call("burst", n.position + Vector3(0, 0.8, 0), d["col"], 30, 5.0)
	if kind == "GOLEM":
		player.call("add_buff", "Stone Golem", d["col"], SPIRIT_T, 0.0, 0.25, "spirit_golem")
	elif kind == "PHOENIX":
		player.call("add_buff", "Phoenix", d["col"], SPIRIT_T, 0.20, 0.0, "spirit_phoenix")

func _update_spirits(delta: float) -> void:
	for k in spirits.keys():
		var n = spirits[k]
		if not is_instance_valid(n):
			spirits.erase(k)
			continue
		n.set("life", float(n.get("life")) - delta)
		if float(n.get("life")) <= 0.0 or not player.get("alive"):
			fx.call("burst", n.position + Vector3(0, 0.8, 0), SPIRIT[k]["col"], 24, 4.0)
			n.queue_free()
			spirits.erase(k)
		else:
			n.call("update", delta, player, world)

func summon_pet(id: String) -> void:
	if pet_node:
		pet_node.queue_free()
		pet_node = null
	pet_id = id
	Bridge.report_event({"pet": id})
	if id == "":
		return
	var e := _find_in("pets", id)
	if e.is_empty():
		pet_id = ""
		return
	pet_node = PetScript.new()
	pet_node.call("setup", e, self, fx)
	add_child(pet_node)
	pet_node.position = player.position + Vector3(1.5, 0, -1.5)
	_remember("pet", id)
	hud.feed("✦ " + str(e.get("name", "")))

func _update_pet(delta: float) -> void:
	if pet_node:
		pet_node.call("update", delta, player, world)
	_update_spirits(delta)

## Pasang / lepas perlengkapan pet (1 per slot; 1 barang hanya untuk 1 pet).
func pet_gear(id: String, gid: String, on: bool) -> void:
	var g := _find_in("petGear", gid)
	var e := _find_in("pets", id)
	if g.is_empty() or e.is_empty():
		return
	for x in Bridge.session.get("pets", []):
		(x["gear"] as Array).erase(gid)
	if on:
		for o in (e["gear"] as Array).duplicate():
			if str(_find_in("petGear", str(o)).get("slot", "")) == str(g.get("slot", "")):
				(e["gear"] as Array).erase(o)
		(e["gear"] as Array).append(gid)
	Bridge.report_event({"petGear": {"pet": id, "gear": gid, "on": on}})

## Pasang skill pet di slot i ("" = lepas); skill yang sudah terpasang di slot lain bertukar tempat.
func pet_skill(id: String, i: int, sid: String) -> void:
	var e := _find_in("pets", id)
	if e.is_empty():
		return
	var sl: Array = e.get("slots", ["", ""])
	while sl.size() < 2:
		sl.append("")
	if sid != "":
		var k := sl.find(sid)
		if k >= 0:
			sl[k] = sl[i]
	sl[i] = sid
	e["slots"] = sl
	Bridge.report_event({"petSkill": {"pet": id, "i": i, "id": sid}})

## Anggota party ke-i (atau null) untuk bingkai HUD.
func ally_of(i: int) -> Node3D:
	return allies[i] if i < allies.size() and is_instance_valid(allies[i]) else null

var _mobfx: Node3D = null

## Efek dan jadwal skill monster (mobfx.gd), satu untuk semua.
func mobfx() -> Node3D:
	if _mobfx == null:
		_mobfx = load("res://scripts/mobfx.gd").new()
		add_child(_mobfx)
		_mobfx.call("setup", player, fx, self)
	return _mobfx

func _spawn(stats: Dictionary, pos: Vector3) -> void:
	var m: Node3D = MonsterScript.new()
	monster_root.add_child(m)
	m.call("setup", stats, pos, world, fx, self)
	monsters.append(m)

# ---------------------------------------------------------------------------
# API untuk pemain / monster / HUD
# ---------------------------------------------------------------------------

# ---------------------------------------------------------------------------
# Jalan otomatis (ketuk peta) & perjalanan antar area (peta dunia)
# ---------------------------------------------------------------------------
var nav_goal := Vector3.INF
var travel_goal := ""

# ---------------------------------------------------------------------------
# Mode AUTO: bertarung sendiri, memakai skill dan potion, menghindar, dan mengerjakan quest berburu
# ---------------------------------------------------------------------------

var auto_on := false
var _auto_t := 0.0
var _tick := 0
var _auto_pause := 0.0
var _auto_anchor := Vector3.ZERO
var _auto_dodge := 0.0
var _auto_prev: Node3D = null
const AUTO_R := 48.0        # jarak berburu dari titik mulai

func set_auto(on: bool) -> void:
	auto_on = on
	_auto_t = 0.0
	_auto_pause = 0.0
	_auto_anchor = player.position
	player.set("chase", null)
	if not on:
		(player.get("nav_path") as Array).clear()
		nav_goal = Vector3.INF
		travel_goal = ""
	hud.toast(Bridge.t("Mode AUTO aktif" if on else "Mode AUTO mati"))

## Quest berburu yang sedang berjalan dan bisa dikerjakan di dunia 3D (utama dulu).
func _auto_quest() -> Dictionary:
	var best := {}
	for q in quests:
		if not (int(q.get("floor", 1)) in Floors.READY_3D) or not str(q.get("type", "")) in ["KILL", "GATHER", "FIND"] or int(q.get("prog", 0)) >= int(q.get("count", 1)):
			continue
		if best.is_empty() or str(q.get("cat", "")) == "MAIN" and str(best.get("cat", "")) != "MAIN":
			best = q
	return best

func _auto_step(delta: float, stick: Vector2) -> void:
	if not player.get("alive") or not hud._dlg.is_empty() or hud.panel != "":
		return
	if stick.length() > 0.12:
		_auto_pause = 1.2
		_auto_anchor = player.position
	_auto_pause = maxf(_auto_pause - delta, 0.0)
	if _auto_pause > 0.0:
		return
	# keluar dari lingkaran serangan boss
	_auto_dodge -= delta
	if _auto_dodge <= 0.0:
		var away: Vector2 = mobfx().call("danger_dir", player.position)
		if away != Vector2.ZERO:
			_auto_dodge = 0.7
			player.call("dodge_to", away)
			return
	_auto_t -= delta
	if _auto_t > 0.0:
		return
	_auto_t = 0.12
	if float(player.get("hp")) < float(player.get("max_hp")) * 0.45:
		_auto_potion("hp")
	elif float(player.get("mp")) < float(player.get("max_mp")) * 0.2:
		_auto_potion("mp")
	if player.get("flying") or not (player.get("nav_path") as Array).is_empty() and travel_goal != "":
		return
	var q := _auto_quest() if not in_dungeon() and area_id != "RIFT" else {}      # labirin dibersihkan dulu, tidak keluar demi quest lain
	var in_field: bool = world.get("town") == null and (world.get("is_interior") != true or str(world.get("kind")) in ["arena", "war"])
	if not in_field:
		if world.get("is_interior") == true or not (player.get("nav_path") as Array).is_empty():
			return
		if q.is_empty() or str(q.get("area", "")) == area_id:
			hud.toast(Bridge.t("AUTO: tidak ada quest yang bisa dikerjakan di sini"))
			set_auto(false)
			return
		go_quest(q)
		_auto_t = 2.0
		return
	if not q.is_empty() and str(q.get("area", area_id)) != area_id and world.get("is_interior") != true and Areas.is_field(str(q.get("area", ""))):
		if (player.get("nav_path") as Array).is_empty():
			go_quest(q)
			_auto_t = 2.0
		return
	var want := str(q.get("target", ""))
	var gathering: bool = str(q.get("type", "")) in ["GATHER", "FIND"]
	if gathering:
		if _collect != str(q.get("id", "")):
			start_collect(q)
		want = "-"         # hanya melawan monster yang menyerang
	var best: Node3D = null
	var bd := INF
	if not is_instance_valid(_auto_prev):
		_auto_prev = null
	var dun := in_dungeon()
	var sealed: bool = dun and not world.get("door_open")
	var hall := Labyrinth.hall_rect()
	if dun:
		want = ""           # di labirin semua pos dibersihkan berurutan
	# retakan dimensi: langsung ke penjaga segel, lalu boss dunia
	var in_rift: bool = area_id == "RIFT" and not rift.done(rift.cur)
	if in_rift:
		want = "-"
	for m in monsters:
		var mn: Node3D = m
		if not mn.get("alive"):
			continue
		if sealed and hall.has_point(Vector2(mn.position.x, mn.position.z)):
			continue
		var d := mn.position.distance_to(player.position)
		var eng: bool = mn.get("engaged") and d < 14.0
		var is_want: bool = want != "" and str(mn.get("mob")) == want or in_rift and (mn.get("stats").has("seal") or mn.get("stats").has("world"))
		if int(mn.get("rank")) > (2 if dun else 0) and not eng and not is_want:
			continue   # boss tidak dicari sendiri, tetapi dilawan bila sudah menyerang
		if not eng and not is_want and (want != "" or mn.position.distance_to(_auto_anchor) > AUTO_R):
			continue
		if in_safe_zone(mn.position):
			continue
		# target lama dipertahankan supaya tidak bolak-balik di antara dua kawanan yang terpisah tembok
		var score := d - (60.0 if eng else 0.0) - (40.0 if mn == _auto_prev else 0.0)
		if score < bd:
			bd = score
			best = mn
	if best == null and gathering:
		_auto_t = 0.3
		return
	if best == null and want == "" and not (str(world.get("kind")) in ["arena", "war"]):
		# tidak ada monster di sekitar titik mulai: pindah berburu ke kawanan terdekat
		for m in monsters:
			var mn: Node3D = m
			if not mn.get("alive") or int(mn.get("rank")) > 0 and not dun or in_safe_zone(mn.position) or sealed and hall.has_point(Vector2(mn.position.x, mn.position.z)):
				continue
			var d := mn.position.distance_to(player.position)
			if dun:
				d = path_len(player.position, mn.position)
			if d < bd:
				bd = d
				best = mn
		if best:
			_auto_anchor = best.position
		elif sealed and int(dungeon_state().get("keys", 0)) >= Labyrinth.KEYS:
			# semua pos bersih dan kunci lengkap: ke pintu, lalu tunggu persetujuan pemain
			var f: Vector2 = Labyrinth.door_at(area_id)["front"]
			if Vector2(player.position.x - f.x, player.position.z - f.y).length() < 3.0:
				set_auto(false)
				_ask_door()
			elif (player.get("nav_path") as Array).is_empty():
				walk_to(Vector3(f.x, 0, f.y), true)
			_auto_t = 0.6
			return
	if best == null:
		if (player.get("nav_path") as Array).is_empty() and player.position.distance_to(_auto_anchor) > 6.0 and want == "":
			walk_to(_auto_anchor, true)
		_auto_t = 0.6
		return
	_auto_prev = best
	var gap := Vector2(best.position.x - player.position.x, best.position.z - player.position.z).length() - float(best.get("radius"))
	var reach: float = float(player.get("cdata")["range"])
	target = best
	if gap > reach:
		player.set("chase", best)
		return
	(player.get("nav_path") as Array).clear()
	nav_goal = Vector3.INF
	if float(player.get("busy")) > 0.0:
		return
	# skill yang siap dipakai lebih dulu, lalu serangan biasa
	var sl: Array = player.get("slots")
	var cds: Array = player.get("slot_cd")
	var hurt := float(player.get("hp")) < float(player.get("max_hp")) * 0.6
	for i in 4:
		var d = sl[i]
		if not (d is Dictionary) or float(cds[i]) > 0.0 or int(player.get("mp")) < int(d.get("mp", 0)) or player.Hidden.locked(d):
			continue
		if float(d.get("mul", 1.0)) <= 0.0 and str(d.get("eff", "")) in ["HEAL", "GUARD"] and not hurt:
			continue
		if bool(d.get("self", false)) and float(d.get("mul", 1.0)) > 0.0 and gap > float(d.get("r", 0.0)) / 28.0:
			continue
		target_lock = best
		player.call("cast_slot", i)
		target_lock = null
		_auto_t = 0.5
		return
	if float(player.get("skill_cd")) <= 0.0 and int(player.get("mp")) > int(player.get("max_mp")) * 0.3 and (str(player.get("cls")) != "CLERIC" or hurt or gap < 5.0):
		player.call("skill")
		_auto_t = 0.5
		return
	player.call("attack")

func _auto_potion(b: String) -> void:
	if float(player.get("potion_cd")) <= 0.0 and hud._bag_n(potion_of(b)) > 0:
		player.call("use_item", potion_of(b))

## Daftar badan yang tidak bisa ditembus di sekitar pemain (orang, monster, tunggangan).
func _collect_bodies() -> void:
	var out: Array = []
	var pp := player.position
	var add := func(n: Node3D, r: float) -> void:
		var d := Vector2(n.position.x - pp.x, n.position.z - pp.z)
		if d.length_squared() < 1600.0:
			out.append([Vector2(n.position.x, n.position.z), r, n])
	if player.get("alive") and not player.get("flying"):
		add.call(player, 0.9 if player.get("mount_node") else 0.4)
	for m in monsters:
		if m.get("alive"):
			add.call(m, float(m.get("radius")) * 0.75)
	for a in duel.mates:
		if a.get("alive"):
			add.call(a, 0.35 if a.get("role") in ["HERO", "MINION"] else 1.4)
	if _stack.is_empty():
		for a in allies:
			if a.get("alive"):
				add.call(a, 0.35)
		if mount_out:
			add.call(mount_out, 0.9)
		var tw = world.get("town")
		if tw != null:
			for v in tw.villagers:
				add.call(v["node"], 0.4)
			if tw.guards:
				for g in tw.guards.list:
					if not g["post"]:
						add.call(g["node"], 0.4)
		for e in npcs.entries:
			if e.has("door"):
				continue
			var ep: Vector3 = e["pos"]
			out.append([Vector2(ep.x, ep.z), 0.8 if e["board"] else 0.42, null])
	world.set("bodies", out)

## Rute ke titik tujuan yang memutar bila garis lurus terhalang.
func plan_path(from: Vector3, to: Vector3) -> Array:
	if world and world.has_method("find_path"):
		var r: Array = world.call("find_path", from, to)
		return r if not r.is_empty() else [to]
	var tw = world.get("town") if world else null
	if tw == null or (tw.graph_pts as Array).size() < 2:
		return [to]
	var pts: Array = tw.graph_pts
	var adj: Array = tw.graph_adj
	var f2 := Vector2(from.x, from.z)
	var t2 := Vector2(to.x, to.z)
	var a := -1
	var b := -1
	var da := 1e9
	var db := 1e9
	for i in pts.size():
		var p: Vector2 = pts[i]
		var d1 := p.distance_to(f2)
		var d2 := p.distance_to(t2)
		if d1 < da:
			da = d1
			a = i
		if d2 < db:
			db = d2
			b = i
	if a < 0 or b < 0 or f2.distance_to(t2) < da + db:
		return [to]
	# A*
	var open := [a]
	var came := {}
	var g := {a: 0.0}
	var fscore := {a: (pts[a] as Vector2).distance_to(pts[b])}
	var closed := {}
	var guard := 0
	while not open.is_empty() and guard < 6000:
		guard += 1
		var cur: int = open[0]
		for o in open:
			if float(fscore.get(o, 1e9)) < float(fscore.get(cur, 1e9)):
				cur = o
		if cur == b:
			break
		open.erase(cur)
		closed[cur] = true
		for nb in adj[cur]:
			if closed.has(nb):
				continue
			var ng: float = float(g[cur]) + (pts[cur] as Vector2).distance_to(pts[nb])
			if ng < float(g.get(nb, 1e9)):
				came[nb] = cur
				g[nb] = ng
				fscore[nb] = ng + (pts[nb] as Vector2).distance_to(pts[b])
				if not open.has(nb):
					open.append(nb)
	if not came.has(b) and a != b:
		return [to]
	var chain := [b]
	var k := b
	while came.has(k):
		k = came[k]
		chain.push_front(k)
	var out := []
	var step := 0
	for idx in chain:
		step += 1
		if step % 2 == 0 or idx == b:
			var q: Vector2 = pts[idx]
			out.append(Vector3(q.x, 0, q.y))
	out.append(to)
	return out

## Ketuk peta: jalan ke titik dunia p.
## Panjang rute berjalan antara dua titik (labirin: jarak lurus menembus dinding menyesatkan).
func path_len(a: Vector3, b: Vector3) -> float:
	var pts: Array = world.call("find_path", a, b)
	if pts.is_empty():
		return 9999.0
	var n := 0.0
	var c := a
	for q in pts:
		n += Vector2(q.x - c.x, q.z - c.z).length()
		c = q
	return n

func walk_to(p: Vector3, silent := false) -> void:
	if not player.get("alive") or (not silent and not world.call("walkable", p.x, p.z)):
		if not silent:
			hud.toast(Bridge.t("Tidak bisa ke sana"))
		return
	if in_dungeon() and not world.get("door_open") and Labyrinth.hall_rect().has_point(Vector2(p.x, p.z)):
		# ruang boss masih terkunci: berjalan sampai depan pintunya
		var f: Vector2 = Labyrinth.door_at(area_id)["front"]
		p = Vector3(f.x, 0, f.y)
	p.y = world.call("height_at", p.x, p.z)
	nav_goal = p
	player.call("walk_path", plan_path(player.position, p), func(): nav_goal = Vector3.INF)
	fx.call("ring", p, Color(0.4, 0.9, 1.0), 2.2, 0.8)
	if not silent:
		hud.feed("➜ " + Bridge.t("Berjalan ke titik tujuan"))

## Rute area (BFS) dari area sekarang ke id. Kosong bila tidak ada.
func area_route(id: String) -> Array:
	var prev := {area_id: ""}
	var q := [area_id]
	var locked: Array = Bridge.session.get("locked", [])
	while not q.is_empty():
		var cur: String = q.pop_front()
		if cur == id:
			break
		for nb in Areas.neighbors(cur):
			if prev.has(nb) or (nb in locked and nb != id):
				continue
			prev[nb] = cur
			q.append(nb)
	if not prev.has(id):
		return []
	var route := [id]
	while str(prev[route[0]]) != "":
		route.push_front(prev[route[0]])
	return route

## Peta dunia: berjalan ke area id lewat gerbang-gerbang (lanjut otomatis setelah tiap gerbang).
func world_travel(id: String) -> void:
	if id == area_id:
		travel_goal = ""
		hud.toast(Bridge.t("Kamu sudah di sini"))
		return
	if area_id == "RIFT":
		# keluar dari retakan dulu, lalu perjalanan dilanjutkan
		travel_goal = id
		load_area(rift.origin(), "RIFT")
		return
	var locked: Array = Bridge.session.get("locked", [])
	if id in locked:
		hud.toast(Bridge.t("Area ini masih terkunci"))
		return
	var route := area_route(id)
	if route.size() < 2:
		hud.toast(Bridge.t("Tidak ada jalan ke sana"))
		return
	var next: String = route[1]
	for gt in world.get("gates"):
		if str(gt["id"]) == next:
			travel_goal = id
			var gp: Vector3 = gt["pos"]
			walk_to(gp, true)
			hud.feed("➜ %s %s (%d %s)" % [Bridge.t("Menuju"), Areas.display_name(id), route.size() - 1, Bridge.t("gerbang")])
			return
	hud.toast(Bridge.t("Gerbang tidak ditemukan"))

## Jalan ke portal retakan dimensi di area ini.
func go_rift() -> void:
	for g in world.get("gates"):
		if str(g["id"]) == "RIFT":
			walk_to(g["pos"], true)
			return
	hud.toast(Bridge.t("Tujuan tidak ditemukan di area ini"))

## Menuju master kelas: di kotanya langsung ke NPC-nya, dari area lain lewat gerbang.
func go_master(city: String) -> void:
	if area_id != city:
		world_travel(city)
		return
	var p: Vector3 = npcs.pos_of(str(_master_key()))
	if p == Vector3.INF:
		hud.toast(Bridge.t("Tujuan tidak ditemukan di area ini"))
		return
	walk_to(p, true)

func _master_key() -> String:
	for t in (Bridge.session.get("tree", {}) as Dictionary).get("tabs", []):
		if t.get("up") is Dictionary:
			return str(t["up"]["npc"])
	return ""

func in_safe_zone(p: Vector3) -> bool:
	if world == null:
		return false
	if world.get("town") != null:
		return true
	if str(world.get("kind")) in ["arena", "war"]:
		return false
	var hub: Vector3 = world.get("hub")
	var cp = world.get("checkpoint")
	if cp is Vector3 and cp != Vector3.INF and Vector2(p.x - cp.x, p.z - cp.z).length() < 6.0:
		return true
	return Vector2(p.x - hub.x, p.z - hub.z).length() < SAFE_R

## Monster hidup terbaik untuk diserang: dekat & di depan pemain.
# ---------------------------------------------------------------------------
# Setelan (disimpan di Bridge.state["settings"])
# ---------------------------------------------------------------------------

func setting(key: String, def):
	var st = Bridge.state.get("settings")
	if st is Dictionary and st.has(key):
		return st[key]
	return def

func set_setting(key: String, v) -> void:
	var st = Bridge.state.get("settings")
	if not (st is Dictionary):
		st = {}
		Bridge.state["settings"] = st
	st[key] = v
	Bridge.save_state()

func set_quality(q: int) -> void:
	if q == quality:
		return
	quality = clampi(q, 0, 2)
	Engine.max_fps = 60 if quality > 0 else 45
	hud.toast("%s: %s" % [Bridge.t("Grafis"), [Bridge.t("Hemat"), Bridge.t("Seimbang"), Bridge.t("Tinggi")][quality]])
	set_setting("gfx", quality)
	load_area(area_id, "")

# ---------------------------------------------------------------------------
# Jendela karakter: perlengkapan, sembunyikan helm/perisai, slot skill (tersambung ke launcher)
# ---------------------------------------------------------------------------

func hidden_gear() -> Array:
	var h = Bridge.session.get("hidden", [])
	return h if h is Array else []

func toggle_hide(slot: String) -> void:
	var h := hidden_gear()
	var on := not h.has(slot)
	if on:
		h.append(slot)
	else:
		h.erase(slot)
	Bridge.session["hidden"] = h
	Bridge.report_event({"hide": {"slot": slot, "on": on}})
	charview.call("set_hidden", h)
	player.call("apply_hidden", h)
	hud.toast((Bridge.t("Disembunyikan") if on else Bridge.t("Ditampilkan")) + ": " + Bridge.slot_name(slot))
	_bake_portrait.call_deferred()

func equip_item(id: String, at := "") -> void:
	var g := {}
	for it in Bridge.session.get("gear", []):
		if it is Dictionary and str(it.get("id", "")) == id:
			g = it
	if g.is_empty():
		return
	if not bool(g.get("usable", true)):
		hud.toast(Bridge.t("Tidak bisa dipakai job/level ini"))
		return
	var eq = Bridge.session.get("equipped", {})
	if not (eq is Dictionary):
		eq = {}
	var slot := "SHIELD" if at == "SHIELD" else str(g["slot"])
	if slot == "RING":
		slot = at if at in ["RING", "RING2"] else "RING2" if str(eq.get("RING", "")) != "" and str(eq.get("RING2", "")) == "" else "RING"
		var twin := "RING2" if slot == "RING" else "RING"
		if str(eq.get(twin, "")) == id:
			eq.erase(twin)
	if slot == "SHIELD":
		var why := left_block(g)
		if why != "":
			hud.toast(why)
			return
	eq[slot] = id
	Bridge.session["equipped"] = eq
	Bridge.report_event({"equip": id, "at": slot})
	if slot == "WEAPON":
		_fix_hands(eq)
	recalc_gear_stats()
	_sync_t = 0.4
	_refresh_gear_look()
	hud.feed("⚔ " + Bridge.t("Dipakai") + ": " + str(g.get("name", "")))

func _gear(id: String) -> Dictionary:
	for it in Bridge.session.get("gear", []):
		if it is Dictionary and str(it.get("id", "")) == id:
			return it
	return {}

## Tangan kiri terkunci karena senjata utama dipegang dua tangan?
func two_handed() -> bool:
	return int(_gear(str(worn().get("WEAPON", ""))).get("hands", 0)) == 2

## Alasan [g] tidak bisa masuk tangan kiri ("" = bisa). Aturan sama dengan Hands di launcher.
func left_block(g: Dictionary) -> String:
	if two_handed():
		return Bridge.t("Pedang besar dipegang dua tangan: tangan kiri kosong")
	if str(g.get("slot", "")) == "SHIELD":
		return ""
	if not bool(Bridge.session.get("dual", false)) or int(g.get("hands", 0)) != 1:
		return Bridge.t("Pedang ganda khusus Swordsman")
	var w := _gear(str(worn().get("WEAPON", "")))
	if int(w.get("hands", 0)) != 1:
		return Bridge.t("Pasang pedang satu tangan di tangan kanan dulu")
	if str(w["id"]) == str(g["id"]):
		return Bridge.t("Pedang ini sudah dipegang tangan kanan")
	return ""

## Setelah senjata utama berganti: tangan kiri dikosongkan bila isinya tidak cocok lagi (launcher melakukan hal yang sama).
func _fix_hands(eq: Dictionary) -> void:
	if not eq.has("SHIELD"):
		return
	var g := _gear(str(eq["SHIELD"]))
	if not g.is_empty() and left_block(g) != "":
		eq.erase("SHIELD")
		hud.feed(Bridge.t("Tangan kiri dikosongkan") + ": " + str(g.get("name", "")))

## Nilai [g] di satu slot: pedang di tangan kiri dihitung separuh.
static func slot_score(g: Dictionary, slot: String) -> int:
	return int(g.get("score", 0)) / (2 if slot == "SHIELD" and str(g.get("slot", "")) == "WEAPON" else 1)

## Isi tangan kiri terbaik untuk senjata utama yang sedang dipakai.
func best_left() -> Dictionary:
	if two_handed():
		return {}
	var cur := str(worn().get("SHIELD", ""))
	var best := _best("SHIELD")
	if bool(Bridge.session.get("dual", false)):
		for g in Bridge.session.get("gear", []):
			if g is Dictionary and int(g.get("hands", 0)) == 1 and bool(g.get("usable", true)) and left_block(g) == "":
				var d := slot_score(g, "SHIELD") - slot_score(best, "SHIELD")
				if best.is_empty() or d > 0 or d == 0 and str(g["id"]) == cur:
					best = g
	return best

## Pasangan tangan terbaik [kanan, kiri]: pedang besar sendirian, atau senjata satu tangan + perisai / pedang kedua (dihitung separuh).
func best_hands() -> Array:
	var eq := worn()
	var top := {}          # senjata bukan pedang satu tangan (besar, tongkat, busur, ...)
	var left := _best("SHIELD")
	var swords := []
	for g in Bridge.session.get("gear", []):
		if not (g is Dictionary) or str(g.get("slot", "")) != "WEAPON" or not bool(g.get("usable", true)):
			continue
		var sc := int(g.get("score", 0)) * 2 + (1 if str(g["id"]) == str(eq.get("WEAPON", "")) else 0)
		var hd := int(g.get("hands", 0))
		if hd == 1:
			swords.append([sc, g])
		else:
			var tot := sc + (int(left.get("score", 0)) * 2 if hd == 0 else 0)
			if top.is_empty() or tot > int(top["t"]):
				top = {"t": tot, "g": g, "l": left if hd == 0 else {}}
	swords.sort_custom(func(a: Array, b: Array) -> bool: return int(a[0]) > int(b[0]))
	if not swords.is_empty():
		var l := left
		var ls := int(left.get("score", 0)) * 2
		if bool(Bridge.session.get("dual", false)) and swords.size() > 1 and (left.is_empty() or int(swords[1][1].get("score", 0)) > ls):
			l = swords[1][1]
			ls = int(l.get("score", 0))
		if top.is_empty() or int(swords[0][0]) + ls > int(top["t"]):
			return [swords[0][1], l]
	return [top.get("g", {}), top.get("l", left)]

## Semua angka karakter dari satu rumus yang sama dengan launcher (CharacterState): atribut dasar + perlengkapan `eq` + poin `add`
## yang belum disimpan. Dipakai untuk status pemain, pratinjau perlengkapan, dan pratinjau pembagian poin.
func derive(eq: Dictionary, add := {}) -> Dictionary:
	var s: Dictionary = Bridge.session
	var t := {}
	var bare: Dictionary = s.get("bare", {})
	for k in STATS:
		t[k] = int(bare.get(k, 5)) + int(add.get(k, 0))
	var a := 0
	var d := 0
	var by_id := {}
	for it in s.get("gear", []):
		if it is Dictionary:
			by_id[str(it.get("id", ""))] = it
	for slot in eq:
		var g = by_id.get(str(eq[slot]))
		if g is Dictionary:
			var half := 2 if str(slot) == "SHIELD" and str(g.get("slot", "")) == "WEAPON" else 1      # pedang di tangan kiri
			a += int(g.get("atk", 0)) / half
			d += int(g.get("def", 0)) / half
			var st = g.get("st", {})
			if st is Dictionary:
				for k in st:
					t[k] = int(t.get(k, 0)) + int(st[k]) / half
	var m := int(s.get("statMul", 1))
	var out := {
		"atk": maxi(1, int((t["STR"] * 2 + t["DEX"] + a + t["INT"] * int(s.get("magic", 0))) * float(s.get("atkMul", 1.0)))),
		"def": maxi(0, int((t["VIT"] + int(t["AGI"] / 2.0) + d) * float(s.get("defMul", 1.0)))),
		"hp": maxi(1, int((float(s.get("hp0", 100)) + t["VIT"] * 10) * float(s.get("hpMul", 1.0)))),
		"mp": maxi(1, int((float(s.get("mp0", 30)) + t["INT"] * 6) * float(s.get("mpMul", 1.0)))),
		"crit": minf(0.60, float((player.get("cdata") as Dictionary).get("crit", 0.1)) + t["DEX"] * m * 0.004),
		"dodge": minf(0.35, 0.02 + t["AGI"] * m * 0.004),
		"speed": minf(0.30, t["AGI"] * m * 0.003),
		"drop": minf(0.20, t["LUK"] * m * 0.003),
	}
	for k in STATS:
		out[k] = t[k] * m
	return out

const STATS := ["STR", "AGI", "VIT", "INT", "DEX", "LUK"]

func worn() -> Dictionary:
	var eq = Bridge.session.get("equipped", {})
	return eq if eq is Dictionary else {}

func recalc_gear_stats() -> void:
	if not Bridge.session.has("bare"):
		return
	var v := derive(worn())
	var hr := float(player.get("hp")) / float(maxi(int(player.get("max_hp")), 1))
	var mr := float(player.get("mp")) / float(maxi(int(player.get("max_mp")), 1))
	player.set("atk", v["atk"])
	player.set("defense", v["def"])
	player.set("max_hp", v["hp"])
	player.set("max_mp", v["mp"])
	player.set("hp", clampi(int(round(v["hp"] * hr)), 0, v["hp"]))
	player.set("mp", clampi(int(round(v["mp"] * mr)), 0, v["mp"]))
	player.set("crit", v["crit"])
	player.set("evade", v["dodge"])
	player.set("swift", v["speed"])
	luck = v["drop"]

var luck := 0.0     # tambahan peluang drop dari LUK

## Pasang perlengkapan dengan nilai tertinggi untuk kelas ini di semua slot.
func optimize_gear() -> void:
	var eq := worn()
	var old := derive(eq)
	var n := 0
	for slot in ["WEAPON", "HEAD", "PAULDRON", "ARMOR", "GLOVES", "SHIELD", "BOOTS", "ACCESSORY", "EARRING", "RING", "RING2"]:
		var best := best_gear(slot)
		if best.is_empty() or str(best["id"]) == str(eq.get(slot, "")):
			continue
		eq[slot] = str(best["id"])
		Bridge.report_event({"equip": str(best["id"]), "at": slot})
		if slot == "WEAPON":
			if str(eq.get("SHIELD", "")) == str(best["id"]):
				eq.erase("SHIELD")
			_fix_hands(eq)
		n += 1
	if n == 0:
		hud.toast(Bridge.t("Perlengkapanmu sudah yang terbaik"))
		return
	Bridge.session["equipped"] = eq
	recalc_gear_stats()
	_sync_t = 0.4
	_refresh_gear_look()
	var now := derive(eq)
	hud.toast("%s  ·  ATK %+d  DEF %+d  HP %+d" % [Bridge.t("%d perlengkapan diganti") % n, now["atk"] - old["atk"], now["def"] - old["def"], now["hp"] - old["hp"]])

## Perlengkapan terbaik milik pemain untuk satu slot (kosong bila tidak ada yang bisa dipakai). Seri: yang sedang dipakai.
func best_gear(slot: String) -> Dictionary:
	if slot == "WEAPON" or slot == "SHIELD":
		return best_hands()[0 if slot == "WEAPON" else 1]
	if slot == "RING" or slot == "RING2":
		return best_ring(slot)
	return _best(slot)

## Dua cincin terbaik untuk dua tempat; cincin yang sudah terpasang dan masih termasuk dua terbaik dibiarkan.
func best_ring(slot: String) -> Dictionary:
	var l := []
	for g in Bridge.session.get("gear", []):
		if g is Dictionary and str(g.get("slot", "")) == "RING" and bool(g.get("usable", true)):
			l.append(g)
	l.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return int(a.get("score", 0)) > int(b.get("score", 0)))
	l = l.slice(0, 2)
	var cur := str(worn().get(slot, ""))
	var other := str(worn().get("RING2" if slot == "RING" else "RING", ""))
	for g in l:
		if str(g["id"]) == cur:
			return g
	for g in l:
		if str(g["id"]) != other:
			return g
	return {}

func _best(slot: String) -> Dictionary:
	var best := {}
	var cur := str(worn().get(slot, ""))
	for g in Bridge.session.get("gear", []):
		if g is Dictionary and str(g.get("slot", "")) == slot and bool(g.get("usable", true)):
			var sc := int(g.get("score", 0))
			if best.is_empty() or sc > int(best.get("score", 0)) or sc == int(best.get("score", 0)) and str(g.get("id", "")) == cur:
				best = g
	return best

## Simpan pembagian poin atribut. Hasilnya langsung terlihat, launcher menyimpannya.
func allocate_stats(add: Dictionary) -> void:
	var total := 0
	var bare: Dictionary = Bridge.session.get("bare", {})
	for k in add:
		total += int(add[k])
	if total <= 0 or total > int(Bridge.session.get("points", 0)):
		return
	for k in add:
		bare[k] = int(bare.get(k, 5)) + int(add[k])
	Bridge.session["points"] = int(Bridge.session["points"]) - total
	Bridge.session["pointsUsed"] = int(Bridge.session.get("pointsUsed", 0)) + total
	Bridge.report_event({"stat": add})
	recalc_gear_stats()
	_sync_t = 0.4
	hud.toast(Bridge.t("%d poin statistik disimpan") % total)

func reset_stats() -> void:
	var cost := int(Bridge.session.get("resetCost", 0))
	if gold < cost:
		hud.toast(Bridge.t("Gold tidak cukup"))
		return
	if int(Bridge.session.get("pointsUsed", 0)) <= 0:
		return
	Bridge.report_event({"statReset": 1})
	_sync_t = 0.1
	hud.toast(Bridge.t("Semua poin statistik dikembalikan"))

## Mode potret (Sao3DBakeActivity): render ulang semua akun dalam sesi lalu keluar.
func _portraits() -> void:
	for s in Bridge.session["portraits"]:
		if s is Dictionary:
			var pb: Node = load("res://scripts/portrait.gd").new()
			add_child(pb)
			pb.call("run", s, str(s.get("portraitDir", "")))
			while is_instance_valid(pb):
				await get_tree().process_frame
	print("PORTRAITS OK")
	Bridge.exit_world("")

## Potret karakter (tampilan + perlengkapan) untuk layar pilih akun launcher.
var _pb_node: Node = null
func _bake_portrait() -> void:
	var dir := str(Bridge.session.get("portraitDir", ""))
	if dir == "" or (_pb_node != null and is_instance_valid(_pb_node)):
		return
	_pb_node = load("res://scripts/portrait.gd").new()
	add_child(_pb_node)
	_pb_node.tree_exited.connect(func(): hud.call("load_face"))
	_pb_node.call("run", Bridge.session, dir)

func _refresh_gear_look() -> void:
	_bake_portrait.call_deferred()
	var h := hidden_gear()
	charview.call("set_hidden", h)
	player.call("apply_hidden", h)

## Model karakter yang cocok: job (Hidden Class: juga job leburannya) dan jenis kelamin yang sama.
const Costume = preload("res://scripts/costume.gd")
func _sex() -> String:
	var lk = Bridge.session.get("look", {})
	return "FEMALE" if lk is Dictionary and str(lk.get("gender", "MALE")) == "FEMALE" else "MALE"

func _race() -> String:
	var lk = Bridge.session.get("look", {})
	return str(lk.get("race", "")) if lk is Dictionary else ""

func costumes() -> Array:
	var more = Bridge.session.get("hybrid", [])
	return Costume.ids_for(str(player.get("cls")), _sex(), more if more is Array else [], _race())

## "" = model anime yang bisa diubah di editor tampilan.
func costume() -> String:
	var more = Bridge.session.get("hybrid", [])
	return Costume.pick(Bridge.state.get("model"), str(player.get("cls")), _sex(), more if more is Array else [], _race())

## Model berikutnya dalam daftar, lalu model anime. Hanya tampilan, angka tidak berubah.
func next_costume() -> void:
	var l := costumes() + [""]
	Bridge.state["model"] = {"id": l[(l.find(costume()) + 1) % l.size()]}
	Bridge.save_state()
	_refresh_gear_look()

func unequip_slot(slot: String) -> void:
	var eq = Bridge.session.get("equipped", {})
	if eq is Dictionary and eq.has(slot):
		eq.erase(slot)
		Bridge.report_event({"unequip": slot})
		recalc_gear_stats()
		_sync_t = 0.4
		_refresh_gear_look()
		hud.feed(Bridge.t("Dilepas") + ": " + Bridge.slot_name(slot))

## Pasang skill [id] ke slot i (id kosong = lepas). Slot lain yang memakai skill sama ditukar.
## Pasang skill di slot i kelompok aktif (id "" = lepas). Satu skill hanya boleh di satu slot: bila sudah
## terpasang di slot atau kelompok lain, isinya bertukar tempat.
func assign_slot(i: int, id: String) -> void:
	var all: Array = player.get("all_slots")
	var at := int(player.get("group")) * 4 + i
	if at >= all.size():
		return
	if id == "":
		if all[at] is Dictionary:
			all[at] = null
			player.call("_view_slots")
			Bridge.report_event({"slot": {"i": at, "id": ""}})
			hud.toast(Bridge.t("Skill dilepas dari slot") + " %d" % (i + 1))
		return
	var d := {}
	for it in Bridge.session.get("skillPool", []):
		if it is Dictionary and str(it.get("id", "")) == id:
			d = it.duplicate()
	if d.is_empty():
		return
	for k in all.size():
		if k != at and all[k] is Dictionary and str(all[k].get("id", "")) == id:
			all[k] = all[at]
	all[at] = d
	player.call("_view_slots")
	Bridge.report_event({"slot": {"i": at, "id": id}})
	hud.feed("✦ %s → %s %d · Slot %d" % [str(d.get("name", "")), Bridge.t("Kelompok"), int(player.get("group")) + 1, i + 1])

func setting_value(key: String):
	match key:
		"gfx": return quality
		"auto_target": return auto_target()
		"cam": return int(setting("cam", 1))
		"vibrate": return bool(setting("vibrate", true))
		"text": return int(setting("text", 1))
		"music", "sfx", "voice": return int(setting(key, 2))
	return null

const CAM_DIST := [6.5, 9.0, 12.5]

func apply_setting(key: String, v) -> void:
	match key:
		"gfx":
			set_quality(int(v))
		"cam":
			set_setting("cam", int(v))
			if _stack.is_empty():
				cam.set("dist", CAM_DIST[clampi(int(v), 0, 2)])
		"music", "sfx", "voice":
			set_setting(key, int(v))
			snd.call("volumes")
			if key == "voice":
				Snd.voice(Snd.player_voice(), "atk")
			elif key == "sfx":
				Snd.play("crit_1", null, -3.0)
		"auto_target":
			set_setting("auto_target", bool(v))
			if bool(v):
				target_lock = null
			hud.toast(Bridge.t("Target otomatis") if bool(v) else Bridge.t("Target manual: ketuk monster atau bidik skill"))
		_:
			set_setting(key, v)

# ---------------------------------------------------------------------------
# Mall, Dagang, Event harian (Gold & tas tersambung ke launcher lewat event)
# ---------------------------------------------------------------------------

func _good(id: String) -> Dictionary:
	for g in Bridge.session.get("goods", []):
		if g is Dictionary and str(g.get("id", "")) == id:
			return g
	return {}

## Barang di tombol cepat HP / MP: pilihan pemain (tahan tombol) bila masih ada, selain itu yang paling lemah.
func potion_of(b: String) -> String:
	var pick := str(setting("pot_" + b, ""))
	if pick != "" and int(Bridge.bag.get(pick, {}).get("n", 0)) > 0:
		return pick
	for id in potion_list(b):
		if int(Bridge.bag.get(id, {}).get("n", 0)) > 0:
			return id
	return "hp_potion" if b == "hp" else "mp_potion"

func potion_list(b: String) -> Array:
	var out := []
	for g in Bridge.session.get("goods", []):
		if g is Dictionary and not (str(g.get("kind", "")) in ["MATERIAL", "FOOD"]) and (float(g.get(b, 0.0)) > 0.0 or str(g.get("kind", "")) == "TONIC"):
			out.append(str(g["id"]))
	return out

func pick_potion(b: String) -> void:
	var opts := []
	for id in potion_list(b):
		var n := int(Bridge.bag.get(id, {}).get("n", 0))
		if n > 0:
			opts.append([("▸" if id == potion_of(b) else "") + "%s  ×%d" % [Bridge.item_name(id), n], id, str(_good(id).get("desc", ""))])
	var ttl := Bridge.t("Isi tombol HP") if b == "hp" else Bridge.t("Isi tombol MP")
	open_dialog(ttl, Bridge.t("Pilih barang untuk tombol cepat ini.") if not opts.is_empty() else Bridge.t("Tas kosong. Beli di Alkemis."), opts,
		func(id: String): apply_setting("pot_" + b, id), {"name": ttl, "title": Bridge.t("Potion · Ether · Elixir"), "board": true, "icon": "potion_" + b, "who": "potion"})

## Harga jual ke pedagang (sama dengan EconomyDesk di launcher).
func sell_price(id: String) -> int:
	return int(_good(id).get("sell", 0))

func sell_item(id: String, n: int) -> void:
	n = mini(n, int(Bridge.bag.get(id, {}).get("n", 0)))
	if n <= 0 or sell_price(id) <= 0:
		return
	var v := sell_price(id) * n
	if not Bridge.bag_remove(id, n):
		return
	gold += v
	Bridge.report_event({"gold": v})
	hud.feed("💰 %s ×%d  +%d G" % [Bridge.item_name(id), n, v])

const EVENT_REWARDS := [["menu_mall", 500, "", 0], ["potion_hp", 0, "hp_potion", 3], ["menu_mall", 1000, "", 0], ["potion_mp", 0, "mp_potion", 3],
	["menu_mall", 2000, "", 0], ["menu_bag", 0, "both", 5], ["menu_event", 5000, "", 0]]

func event_reward(i: int) -> Array:
	var r: Array = EVENT_REWARDS[i]
	var txt := ""
	if int(r[1]) > 0:
		txt = "%d Gold" % int(r[1])
	elif str(r[2]) == "both":
		txt = "%d HP + %d MP" % [int(r[3]), int(r[3])]
	else:
		txt = "%s ×%d" % [Bridge.item_name(str(r[2])), int(r[3])]
	return [r[0], txt]

func event_state() -> Dictionary:
	var e = Bridge.state.get("event")
	if not (e is Dictionary):
		e = {"last": -1, "streak": 0}
	var today := int(Time.get_unix_time_from_system() / 86400.0)
	var streak := int(e.get("streak", 0))
	var last := int(e.get("last", -1))
	var can := today != last
	if can and (last != today - 1 or streak >= 7):
		streak = 0   # terputus atau siklus 7 hari selesai: mulai dari hari 1
	return {"streak": streak, "can": can, "next": streak, "today": today}

func event_claim() -> void:
	var st := event_state()
	if not bool(st["can"]):
		return
	var i := int(st["next"])
	var r: Array = EVENT_REWARDS[i]
	if int(r[1]) > 0:
		gold += int(r[1])
		Bridge.report_event({"gold": int(r[1])})
	elif str(r[2]) == "both":
		Bridge.bag_add("hp_potion", int(r[3]))
		Bridge.bag_add("mp_potion", int(r[3]))
	else:
		Bridge.bag_add(str(r[2]), int(r[3]))
	Bridge.state["event"] = {"last": int(st["today"]), "streak": i + 1}
	Bridge.save_state()
	hud.feed("🎁 %s %d: %s" % [Bridge.t("Hadiah hari"), i + 1, str(event_reward(i)[1])])

# ---------------------------------------------------------------------------
# Target: otomatis (terdekat di sekeliling) atau manual (ketuk monster / arah hadap)
# ---------------------------------------------------------------------------

var target_lock: Node3D = null
var _aim_mark: MeshInstance3D
var _aim_range: MeshInstance3D

func auto_target() -> bool:
	return bool(setting("auto_target", true))

## Ketuk layar: pilih monster terdekat dari titik sentuh (dalam 90 px).
func select_at_screen(p: Vector2) -> void:
	var cam3d := get_viewport().get_camera_3d()
	if cam3d == null:
		return
	var best: Node3D = null
	var bd := 90.0
	for m in monsters:
		var mn: Node3D = m
		if not mn.get("alive"):
			continue
		var wp := mn.position + Vector3(0, float(mn.get("height")) * 0.5, 0)
		if cam3d.is_position_behind(wp):
			continue
		var d := cam3d.unproject_position(wp).distance_to(p)
		if d < bd:
			bd = d
			best = mn
	if best:
		target_lock = best
		target = best
		hud.feed("🎯 " + str(best.get("stats").get("name", "")))

func _aim_world(id: String, drag: Vector2) -> Vector3:
	var cam3d := get_viewport().get_camera_3d()
	var fwd := Vector3(0, 0, -1)
	var right := Vector3(1, 0, 0)
	if cam3d:
		fwd = -cam3d.global_transform.basis.z
		right = cam3d.global_transform.basis.x
	fwd.y = 0
	right.y = 0
	fwd = fwd.normalized()
	right = right.normalized()
	var dir := (right * drag.x - fwd * drag.y).normalized()
	var rng := _aim_range_of(id)
	var dist := clampf((drag.length() - 28.0) / 120.0, 0.0, 1.0) * rng
	var p := player.position + dir * dist
	p.y = world.call("height_at", p.x, p.z)
	return p

func _aim_range_of(id: String) -> float:
	if id == "skill":
		return 12.0
	var d = (player.get("slots") as Array)[int(id.substr(1)) - 1]
	if d is Dictionary and bool(d.get("self", false)):
		return 0.0
	return 16.0

func _aim_radius_of(id: String) -> float:
	if id == "skill":
		return 3.0
	var d = (player.get("slots") as Array)[int(id.substr(1)) - 1]
	if d is Dictionary:
		return maxf(float(d.get("r", 0.0)) / 28.0, 1.2)
	return 1.5

func _ensure_aim_nodes() -> void:
	if _aim_mark:
		return
	var mat := StandardMaterial3D.new()
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.albedo_color = Color(1.0, 0.75, 0.25, 0.35)
	mat.cull_mode = BaseMaterial3D.CULL_DISABLED
	mat.no_depth_test = true
	var disc := CylinderMesh.new()
	disc.top_radius = 1.0
	disc.bottom_radius = 1.0
	disc.height = 0.05
	_aim_mark = MeshInstance3D.new()
	_aim_mark.mesh = disc
	_aim_mark.material_override = mat
	add_child(_aim_mark)
	var mat2 := mat.duplicate() as StandardMaterial3D
	mat2.albedo_color = Color(0.5, 0.85, 1.0, 0.12)
	_aim_range = MeshInstance3D.new()
	_aim_range.mesh = disc
	_aim_range.material_override = mat2
	add_child(_aim_range)
	_aim_mark.visible = false
	_aim_range.visible = false

func aim_update(id: String, drag: Vector2) -> void:
	_ensure_aim_nodes()
	var p := _aim_world(id, drag)
	var r := _aim_radius_of(id)
	_aim_mark.position = p + Vector3(0, 0.15, 0)
	_aim_mark.scale = Vector3(r, 1, r)
	_aim_mark.visible = true
	var rng := _aim_range_of(id)
	_aim_range.position = player.position + Vector3(0, 0.1, 0)
	_aim_range.scale = Vector3(maxf(rng, 0.5), 1, maxf(rng, 0.5))
	_aim_range.visible = rng > 0.0

func aim_hide() -> void:
	if _aim_mark:
		_aim_mark.visible = false
		_aim_range.visible = false

func cast_aimed(id: String, drag: Vector2) -> void:
	if _loading:
		return
	var p := _aim_world(id, drag)
	if id == "skill":
		player.call("face_point", p)
		player.call("skill")
	else:
		player.call("cast_slot", int(id.substr(1)) - 1, p)

func pick_target(from: Vector3, face_yaw: float, rng: float) -> Node3D:
	if target_lock and is_instance_valid(target_lock) and target_lock.get("alive"):
		if Vector2(target_lock.position.x - from.x, target_lock.position.z - from.z).length() - float(target_lock.get("radius")) <= rng:
			return target_lock
	else:
		target_lock = null
	var auto := auto_target()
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
		if not auto and facing < 0.35:
			continue   # manual: hanya yang ada di depan
		var score := d if auto else d - facing * 3.0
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
	if duel.on():
		if duel.phase != "fight" and b in ["attack", "skill", "s1", "s2", "s3", "s4", "dodge", "jump"]:
			return
		if b in ["hp", "mp", "mount_q", "pet_q", "sit_q", "fly", "cook_q", "stall_q"]:
			hud.toast(Bridge.t("Tidak bisa dipakai selama pertandingan"))
			return
	match b:
		"attack":
			player.call("attack")
		"skill":
			player.call("skill")
		"s1", "s2", "s3", "s4":
			player.call("cast_slot", int(b.substr(1)) - 1)
		"hp", "mp":
			player.call("use_item", potion_of(b))
		"jump":
			if not player.get("flying"):
				player.call("jump")
		"fly":
			player.call("toggle_fly")
		"status", "bag", "map", "quest", "questm", "skills", "left_x", "settings", "mall", "trade", "social", "event", "ride", "team", "hall", "frag", "duel":
			hud.call("toggle_panel", b)
		"dodge":
			player.call("dodge", hud.move, cam.get("yaw"))
		"mount_q":
			quick_mount()
		"pet_q":
			quick_pet()
		"sit_q":
			player.call("rest", not player.get("resting"))
		"stall_q":
			hud.call("open_work", "STALL")
		"cook_q":
			hud.call("open_work", "COOK")
		"guard_q":
			player.call("toggle_guard")
		"auto":
			set_auto(not auto_on)
		"exit":
			Bridge.exit_world("")
		"act":
			_do_action()
		"gfx":
			set_quality((quality + 1) % 3)

## Data dari launcher berubah (setelah layanan NPC): Gold, tas, skill, quest, party, status.
func _apply_refreshed(silent := false) -> void:
	var s: Dictionary = Bridge.session
	s.erase("resume")      # hanya untuk pemuatan pertama; dunia yang masih hidup sudah di tempatnya
	gold = int(s.get("gold", gold))
	exp_now = int(s.get("exp", exp_now))
	exp_next = maxi(1, int(s.get("expNext", exp_next)))
	quests.clear()
	for q in s.get("quests", []):
		if q is Dictionary:
			quests.append(q)
	var pt = s.get("party", [])
	if pt is Array:
		var changed := JSON.stringify(pt) != JSON.stringify(party)
		party = pt
		if changed and world != null and _stack.is_empty():
			_spawn_allies()
	if player:
		var old_lv := int(player.get("level"))
		player.call("refresh_from", s)
		recalc_gear_stats()
		if int(player.get("level")) > old_lv:
			_level_up(int(player.get("level")))
	_check_fragments()
	npcs.refresh()
	if not silent:
		hud.feed(Bridge.t("Data karakter diperbarui"))

func _level_up(lv: int) -> void:
	Snd.play("level", null, 0.0, 0.0)
	player.set("hp", player.get("max_hp"))
	player.set("mp", player.get("max_mp"))
	fx.call("burst", player.position + Vector3(0, 1.2, 0), Color(1.0, 0.85, 0.35), 40, 6.0)
	hud.toast("%s  LV %d" % [Bridge.t("NAIK LEVEL!"), lv])
	var pts := int(Bridge.session.get("points", 0))
	if pts > 0:
		hud.feed(Bridge.t("%d poin statistik belum dibagi · buka STATUS") % pts)
	var sp := int((Bridge.session.get("tree", {}) as Dictionary).get("points", 0))
	if sp > 0:
		hud.feed(Bridge.t("%d poin mahir belum dipakai · buka SKILL") % sp)

func _now() -> float:
	return Time.get_ticks_msec() / 1000.0

func _do_action() -> void:
	match _interact_action:
		"npc":
			# semua percakapan NPC (quest, toko, tempa, kandang, guru kelas, bank, ...) berjalan di sini
			talk_npc(str(_interact_item.get("nid", "")), _interact_item)
		"ride":
			ride(mount_out_id)
		"bossdoor":
			_ask_door()
		"lore":
			open_dialog(Bridge.t("Prasasti") + " · " + Areas.display_name(area_id), Bridge.t(str(_interact_item.get("text", ""))), [[Bridge.t("Tutup"), "", ""]], Callable())
		"dock":
			_dock_menu(int(_interact_item.get("dock", 0)))
		"skip":
			_gond["i"] = (_gond["pts"] as PackedVector2Array).size()
		"gather":
			npcs.gather(_interact_item["g"])
		"find":
			npcs.find(str(_interact_item.get("find", "")))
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
			hud.call("open_work", "COOK")
		"bath":
			player.set("mp", player.get("max_mp"))
			hud.toast(Bridge.t("Air hangat menyegarkan: MP penuh"))
		"storage":
			if inn.storage_open():
				open_storage()
			else:
				hud.toast(Bridge.t("Peti terkunci · masa sewa kamar sudah habis."))
		"food", "food_small":
			open_menu(_interact_action == "food")
		"exit":
			_exit_interior()
		"rest":
			player.set("hp", player.get("max_hp"))
			player.set("mp", player.get("max_mp"))
			rested_until = _now() + 1800.0
			Bridge.report_event({"save": area_id})
			hud.toast(Bridge.t("Istirahat selesai · HP & MP penuh · Rested: EXP +10% (30 menit)"))
			hud.feed(Bridge.t("Titik bangkit disimpan di kota ini"))
		"bard":
			player.set("mp", player.get("max_mp"))
			hud.toast(Bridge.t(SONGS[randi() % SONGS.size()]))
			hud.feed(Bridge.t("Semangat pulih: MP penuh"))
		"rumor":
			hud.toast(Bridge.t(RUMORS[randi() % RUMORS.size()]))
		"talk":
			hud.toast(Bridge.t(["Selamat datang, petualang!", "Hati-hati di luar kota ya.", "Mau teh? Hehe, bercanda.", "Aincrad indah hari ini."][randi() % 4]))

## Daftar menu bar. hp/mp = bagian yang dipulihkan, atk/def = kenaikan selama t menit, exp = menit bonus EXP +10%.
## Satu makanan dan satu minuman bisa aktif bersamaan; pesanan baru menggantikan yang sejenis.
const MENU := {
	"liwet": ["Nasi Liwet", "food", 150, {"hp": 0.5, "def": 0.05, "t": 10}],
	"rawon": ["Rawon Daging", "food", 200, {"hp": 1.0, "atk": 0.10, "t": 10}],
	"bakar": ["Ikan Bakar", "food", 350, {"hp": 1.0, "def": 0.15, "t": 15}],
	"rendang": ["Rendang", "food", 800, {"hp": 1.0, "atk": 0.15, "def": 0.08, "t": 20}],
	"pisang": ["Pisang Goreng", "food", 60, {"hp": 0.3}],
	"lemper": ["Lemper Ayam", "food", 100, {"hp": 0.5, "def": 0.04, "t": 10}],
	"teh": ["Teh Melati", "drink", 80, {"mp": 0.6}],
	"jahe": ["Wedang Jahe", "drink", 120, {"mp": 1.0, "atk": 0.05, "t": 10}],
	"kopi": ["Kopi Tubruk", "drink", 180, {"mp": 0.5, "atk": 0.08, "t": 10}],
	"dawet": ["Es Dawet", "drink", 250, {"mp": 0.5, "exp": 20}],
	"jamu": ["Jamu Kunyit", "drink", 300, {"hp": 0.3, "mp": 1.0, "def": 0.10, "t": 15}],
}
const MENU_BIG := ["liwet", "rawon", "bakar", "rendang", "teh", "jahe", "dawet", "jamu"]
const MENU_SMALL := ["pisang", "lemper", "teh", "jahe", "kopi", "dawet"]

func menu_effect(e: Dictionary) -> String:
	var out: Array = []
	if e.has("hp"): out.append(Bridge.t("HP penuh") if e["hp"] >= 1.0 else "HP +%d%%" % int(e["hp"] * 100))
	if e.has("mp"): out.append(Bridge.t("MP penuh") if e["mp"] >= 1.0 else "MP +%d%%" % int(e["mp"] * 100))
	var b: Array = []
	if e.has("atk"): b.append("ATK +%d%%" % roundi(e["atk"] * 100))
	if e.has("def"): b.append("DEF +%d%%" % roundi(e["def"] * 100))
	if not b.is_empty():
		out.append("%s (%s)" % [" ".join(b), Bridge.t("%d menit") % int(e["t"])])
	if e.has("exp"): out.append("EXP +10%% (%s)" % (Bridge.t("%d menit") % int(e["exp"])))
	return " · ".join(out)

func open_menu(big: bool) -> void:
	var opts := []
	for id in MENU_BIG if big else MENU_SMALL:
		var m: Array = MENU[id]
		opts.append(["%s  ·  %d Gold" % [Bridge.t(m[0]), m[2]], id, Bridge.t("Makanan" if m[1] == "food" else "Minuman") + ": " + menu_effect(m[3])])
	open_dialog(Bridge.t("Daftar Menu"), Bridge.t("Mau pesan apa? Satu makanan dan satu minuman bisa aktif bersamaan.") + "\n" + Bridge.t("Gold kamu: %s") % hud.call("_fmt_num", gold), opts, func(id: String) -> void:
		order_meal(id)
		open_menu(big))

func order_meal(id: String) -> void:
	var m: Array = MENU[id]
	var e: Dictionary = m[3]
	if gold < int(m[2]):
		hud.toast(Bridge.t("Gold tidak cukup") + " (%d Gold)" % int(m[2]))
		return
	gold -= int(m[2])
	Bridge.report_event({"spend": int(m[2])})
	if e.has("hp"):
		player.set("hp", mini(int(player.get("max_hp")), int(player.get("hp")) + int(ceil(float(player.get("max_hp")) * e["hp"]))))
	if e.has("mp"):
		player.set("mp", mini(int(player.get("max_mp")), int(player.get("mp")) + int(ceil(float(player.get("max_mp")) * e["mp"]))))
	if e.has("t"):
		var on: bool = player.call("set_meal", m[1], Bridge.t(m[0]), Color(1.0, 0.6, 0.3) if m[1] == "food" else Color(0.5, 0.85, 0.7), float(e["t"]) * 60.0, float(e.get("atk", 0.0)), float(e.get("def", 0.0)))
		if not on:
			hud.toast(Bridge.t("Efek sejenis yang lebih kuat masih aktif"))
	if e.has("exp"):
		rested_until = maxf(rested_until, _now() + float(e["exp"]) * 60.0)
	fx.call("burst", player.position + Vector3(0, 1.0, 0), Color(1.0, 0.75, 0.4), 14, 2.5)
	hud.toast("%s · %s" % [Bridge.t(m[0]), menu_effect(e)])
	hud.feed("%s: -%d Gold" % [Bridge.t(m[0]), int(m[2])])

## Masuk bangunan / ruangan. Tumpukan (_stack) mendukung ruangan bertingkat:
## kota → Inn → lantai 2 → kamar. Setiap entri menyimpan dunia sebelumnya & posisi pintu.
func _enter_interior(kind: String, seed_v: int, label: String, room := 0) -> void:
	if _loading:
		return
	if riding_id != "":
		ride("")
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
	var it: Node3D = {"arena": GelanggangScript, "war": WarlandScript}.get(kind, InteriorScript).new()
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
	cam.set("dist", 6.0 if kind == "inn_room" else (9.0 if kind in ["arena", "war"] else 7.5))
	cam.set("pitch", 0.42 if kind in ["arena", "war"] else 0.8)
	var title := Bridge.t(label) if kind in ["inn", "bar", "bar_small", "villa", "hall", "palace"] else Bridge.t(str(it.get("area")["name"]))
	if kind == "inn_room":
		title = Bridge.t("Kamar") + " %d" % room
	hud.banner(title, Bridge.t(Areas.display_name(area_id)))
	npcs.refresh()
	hud.loading = false
	_loading = false
	_spot_t = 0.0      # titik terakhir langsung dicatat: launcher tahu dunianya sudah tampil

func _exit_interior() -> void:
	if _stack.is_empty():
		return
	duel.clear()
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
	if not inside:
		for a in allies:
			(a as Node3D).position = a.call("_follow_point", player)
	cam.set("dist", 7.5 if inside else CAM_DIST[clampi(int(setting("cam", 1)), 0, 2)])
	cam.set("pitch", 0.8 if inside else 0.42)

# ---------------------------------------------------------------------------
# Dialog, penyimpanan, tidur
# ---------------------------------------------------------------------------

## Jumlah Fragment terakhir yang diketahui (-1 = belum dibaca).
var _frag_n := -1

func fragments() -> Array:
	var f = Bridge.session.get("fragments", [])
	return f if f is Array else []

func _check_fragments() -> void:
	var n := 0
	var last := {}
	for f in fragments():
		if bool(f.get("have", false)):
			n += 1
			last = f
	if _frag_n >= 0 and n > _frag_n:
		hud.banner("%s %s" % [Bridge.t("FRAGMENT"), str(last.get("name", "")).to_upper()], "%d / 7 · %s" % [n, Bridge.t("Terikat pada karaktermu")])
		hud.feed("%s: %s (%d/7)" % [Bridge.t("Fragment didapat"), str(last.get("name", "")), n])
	_frag_n = n

var _dialog_cb: Callable = Callable()
var _dialog_opts: Array = []

## opts = [[label, nilai], ...]; menutup dialog cukup lewat tanda ✕, jadi pilihan "Tutup" dibuang.
# ---------------------------------------------------------------------------
# Gondola Sriwijaya
# ---------------------------------------------------------------------------

const GONDOLA_FEE := 50
var _gond := {}      # {node, pts, i, land, dock} selama naik gondola

func _dock_menu(from: int) -> void:
	var docks: Array = world.get("town").DOCKS
	var opts := []
	for i in docks.size():
		if i != from:
			opts.append([Bridge.t(str(docks[i][0])), str(i), "%d Gold" % GONDOLA_FEE])
	open_dialog(Bridge.t("Dermaga Gondola"), Bridge.t("Mau ke dermaga mana? Duduk santai, biar kami yang mendayung."), opts, func(v: String) -> void: _gondola_start(from, int(v)))

func _gondola_start(from: int, to: int) -> void:
	if gold < GONDOLA_FEE:
		hud.toast(Bridge.t("Gold tidak cukup") + " (%d Gold)" % GONDOLA_FEE)
		return
	var town = world.get("town")
	gold -= GONDOLA_FEE
	Bridge.report_event({"spend": GONDOLA_FEE})
	set_auto(false)
	player.call("dismount")
	player.set("nav_path", [])
	player.set("chase", null)
	player.set("seated", true)
	var n: Node3D = town.gondola_node()
	var pts: PackedVector2Array = town.gondola_path(from, to)
	n.position = Vector3(pts[0].x, -1.1, pts[0].y)
	n.rotation.y = atan2(pts[2].x - pts[1].x, pts[2].y - pts[1].y)
	_gond = {"node": n, "pts": pts, "i": 1, "land": town.DOCKS[to][1], "dock": to}
	player.call("sit", true)
	cam.call("snap", n.position, n.rotation.y)

func _gondola_step(delta: float) -> void:
	var town = world.get("town")
	var n: Node3D = _gond["node"]
	var pts: PackedVector2Array = _gond["pts"]
	var i := int(_gond["i"])
	if i >= pts.size():
		var land: Vector2 = _gond["land"]
		var nm: String = Bridge.t(str(town.DOCKS[int(_gond["dock"])][0]))
		_gondola_end()
		player.position = Vector3(land.x, world.call("height_at", land.x, land.y), land.y)
		hud.toast("%s: %s" % [Bridge.t("Tiba di"), nm])
		return
	if town.gondola_move(n, pts[i], 9.0, delta):
		_gond["i"] = i + 1
	player.position = n.position + n.basis * Vector3(0, 0.02, -0.45)
	player.rotation = Vector3(0, n.rotation.y, 0)
	player.set("yaw", n.rotation.y)
	town.player_pos = player.position
	interact_label = Bridge.t("Lewati perjalanan")
	_interact_action = "skip"
	interact_button = "SAMPAI"
	npcs.update(delta, player.position)
	_poll_service()
	cam.set("head_y", player.call("face_height"))
	cam.set("ride_to", 2.0)
	cam.call("update", delta, player.position, world)

func _gondola_end() -> void:
	if _gond.is_empty():
		return
	if is_instance_valid(_gond["node"]):
		(_gond["node"] as Node3D).queue_free()
	_gond = {}
	player.call("sit", false)

func open_dialog(title: String, text: String, opts: Array, cb: Callable, who := {}) -> void:
	_npc = {}
	_dialog_cb = cb
	_dialog_opts = []
	var rows := []
	for o in opts:
		if str(o[1]) == "" and str(o[0]) == Bridge.t("Tutup"):
			continue
		_dialog_opts.append(o)
		rows.append({"l": str(o[0]), "s": str(o[2]) if (o as Array).size() > 2 else "", "on": true, "c": "4FC3F7"})
	if who.is_empty() and not _interact_item.is_empty():
		who = _who_of(_interact_item, title)
	hud.call("show_dialog", title, text, rows, who)

func _who_of(it: Dictionary, title: String) -> Dictionary:
	if it.has("ent"):
		var e: Dictionary = it["ent"]
		return {"name": e["name"], "title": e["title"], "model": NpcsScript.MODEL.get(e["cls"], "Knight"), "who": e["id"], "look": e["look"], "board": e["board"]}
	return {"name": Bridge.t(str(it.get("npc", it.get("label", title)))), "title": title,
		"model": str(it.get("model", "")), "tint": it.get("tint", Color(1, 1, 1)),
		"who": str(it.get("who", it.get("label", ""))), "elf": bool(it.get("elf", false))}

func dialog_close() -> void:
	_npc = {}
	hud.call("hide_dialog")

# --- percakapan NPC lewat launcher
var _npc: Dictionary = {}          # {"id", "who"} NPC yang sedang diajak bicara
var _svc_quiet := false            # permintaan tanpa halaman (mis. batalkan quest dari panel)

## Kandang dari panel TUNGGANG: beli tunggangan, pet, dan perlengkapan pet di mana saja, seperti Mall.
func open_stable() -> void:
	var id := "ROLE:STABLE"
	for e in npcs.get("entries"):
		if str(e["id"]) == "ROLE:PET" and str(hud.get("ride_tab")) == "pet":
			id = "ROLE:PET"
	talk_npc(id, {"nid": id, "label": "Kandang"})

func talk_npc(id: String, it: Dictionary) -> void:
	if id == "ROLE:GUIDE":
		open_guide(-1)
		return
	if id == "" or Bridge.service_busy:
		return
	# titik layanan di bangunan memakai tokoh yang sama dengan NPC-nya
	var src := it
	if not it.has("ent"):
		for k in npcs.interacts:
			if str(k.get("nid", "")) == id:
				src = k
	_npc = {"id": id, "who": _who_of(src, Bridge.t(str(it.get("label", ""))))}
	ask_npc("", "")

func ask_npc(pick: String, input: String) -> void:
	if Bridge.service_busy or _npc.is_empty():
		return
	_svc_quiet = false
	hud.set("dlg_busy", true)
	Bridge.service({"npc": _npc["id"], "pick": pick, "input": input, "area": area_id})

## Aksi quest dari panel QUEST (batalkan / lapor) tanpa membuka dialog.
func quest_action(q: Dictionary, op: String) -> void:
	if Bridge.service_busy:
		return
	_svc_quiet = true
	Bridge.service({"npc": str(q.get("giver", "")), "pick": "%s:%s" % [op, str(q.get("id", ""))], "input": "", "area": area_id})

## Aksi jendela toko, gudang, dan lelang (desk.gd).
## Pohon skill dan Space Ring dijalankan launcher; sesi baru datang bersama balasannya.
func tree_cmd(op: String, id: String) -> void:
	_quiet_cmd("TREE", op, id)

func ring_cmd(op: String, arg: String) -> void:
	_quiet_cmd("RING", op, arg)

func _quiet_cmd(npc: String, op: String, arg: String) -> void:
	if Bridge.service_busy:
		return
	_svc_quiet = true
	Bridge.service({"npc": npc, "pick": op, "input": arg, "area": area_id})

func desk_send(op: String, args: Dictionary) -> void:
	_svc_quiet = true
	Bridge.service({"npc": "DESK", "pick": op, "input": JSON.stringify(args), "area": area_id})

func _work_sound(w: Dictionary) -> void:
	if not bool(w.get("ok", true)):
		Snd.play("error", null, -5.0)
		return
	match str(w.get("op", "")):
		"enhance": Snd.play("enh_win" if w.get("result") is Dictionary and bool(w["result"]["win"]) else "enh_fail", null, 0.0, 0.0)
		"craft", "stone": Snd.any("anvil", 2, null, -2.0)
		"melt": Snd.play("fire_2", null, -7.0)
		"cook": Snd.play("cook", null, -3.0)
		"put", "take": Snd.play("item", null, -9.0)
		"visit":
			if w.get("sold") is Dictionary:
				Snd.play("coin", null, -4.0)

## Aksi bengkel dan toko pribadi (workshop.gd, stall.gd).
func work_send(op: String, args: Dictionary) -> void:
	_svc_quiet = true
	Bridge.service({"npc": "WORK", "pick": op, "input": JSON.stringify(args), "area": area_id})

func _poll_service() -> void:
	var r := Bridge.service_poll()
	if r.is_empty():
		return
	hud.set("dlg_busy", false)
	if r.has("error"):
		if hud.window():
			hud.window().failed()
		else:
			hud.toast(Bridge.t("Layanan belum siap, coba lagi"))
		return
	if Bridge.refresh_session():
		_apply_refreshed(true)
	var t := str(r.get("toast", ""))
	if t != "":
		if not r.get("desk") is Dictionary and not (r.get("work") is Dictionary and hud.window()):
			hud.toast(t)
		hud.feed(t)
	if r.get("desk") is Dictionary:
		gold = int(r["desk"].get("gold", gold))
		hud.desk.apply(r["desk"], t)
		if str(r["desk"].get("op", "open")) != "open":
			Snd.play("coin" if bool(r["desk"].get("ok", true)) else "error", null, -6.0)
		return
	if r.get("work") is Dictionary:
		gold = int(r["work"].get("gold", gold))
		stall.reply(r["work"])
		_work_sound(r["work"])
		if r["work"].get("result") is Dictionary and worn().values().has(str(r["work"]["result"]["id"])):
			_refresh_gear_look()
		hud.work.apply(r["work"], t)
		return
	var page = r.get("page")
	if _svc_quiet or _npc.is_empty():
		pass
	elif page is Dictionary:
		var who: Dictionary = _npc["who"]
		hud.call("show_dialog", str(who["name"]), str(page.get("text", "")), page.get("opts", []), who, str(page.get("input", "")), str(page.get("hint", "")))
		hud.call("set_chips", page.get("chips", []))
	else:
		dialog_close()
	var cmd = r.get("cmd")
	if cmd is Dictionary:
		_run_cmd(cmd)

func _run_cmd(c: Dictionary) -> void:
	if c.has("heal"):
		player.set("hp", player.get("max_hp"))
		player.set("mp", player.get("max_mp"))
	if c.has("desk"):
		hud.call("open_desk", str(c["desk"]), str(c.get("shop", "")))
	if c.has("work"):
		hud.call("open_work", str(c["work"]))
	if c.has("map"):
		hud.call("toggle_panel", "fmap")
	if c.has("warp"):
		_leave_buildings()
		load_area(str(c["warp"]), "")
	if c.has("duel"):
		hud.set("panel", "duel")
	if c.has("go"):
		var qid := str(c.get("q", ""))
		for q in quests:
			if qid != "" and str(q.get("id", "")) == qid:
				go_quest(q)
				return
		_quest_goal = {}
		_leave_buildings()
		world_travel(str(c["go"]))

func _leave_buildings() -> void:
	while not _stack.is_empty():
		_exit_interior()

# --- menuju tujuan quest
var _quest_goal: Dictionary = {}

func go_quest(q: Dictionary) -> void:
	if not (int(q.get("floor", 1)) in Floors.READY_3D):
		hud.toast(Bridge.t("Lantai ini belum tersedia di dunia 3D") + " (F%d)" % int(q["floor"]))
		return
	_leave_buildings()
	_quest_goal = q
	var to := str(q.get("area", area_id))
	# Tetua ada di setiap kota: lapor quest utama bisa di kota terdekat
	if bool(q.get("ready", false)) or int(q.get("prog", 0)) >= int(q.get("count", 1)):
		to = area_id if str(q.get("giver", "")) == "elder" and Areas.is_city(area_id) else _area_of_npc(str(q.get("giver", "")), to)
	if to == area_id:
		_quest_arrived()
	else:
		world_travel(to)

func _area_of_npc(id: String, def: String) -> String:
	var all = Bridge.session.get("npcs", {})
	if all is Dictionary:
		for a in all:
			for e in all[a]:
				if str(e.get("id", "")) == id:
					return a
	return def

## Quest kumpulkan / periksa: berjalan ke titik terdekat, ambil sendiri, lanjut ke titik berikutnya sampai cukup,
## lalu berjalan ke pemberi quest. Menyentuh joystick membatalkannya.
var _collect := ""          # id quest yang sedang dikerjakan
var _collect_t := 0.0
var _collect_at := Vector3.INF
var _collect_skip: Array = []
const COLLECT_R := 2.8

func start_collect(q: Dictionary) -> void:
	_collect = str(q.get("id", ""))
	_collect_t = 0.0
	_collect_at = Vector3.INF
	_collect_skip = []

func _quest_by(id: String) -> Dictionary:
	for q in quests:
		if str(q.get("id", "")) == id:
			return q
	return {}

func _collect_step(delta: float, stick: Vector2) -> void:
	if _collect == "":
		return
	if stick.length() > 0.12 or not player.get("alive") or world.get("is_interior") == true or player.get("flying"):
		_collect = ""
		return
	_collect_t -= delta
	if _collect_t > 0.0 or not hud._dlg.is_empty() or hud.panel != "":
		return
	_collect_t = 0.2
	if auto_on and is_instance_valid(_auto_prev) and _auto_prev.get("alive") and _auto_prev.get("engaged"):
		return               # lawan dulu monster yang menyerang
	var q := _quest_by(_collect)
	if q.is_empty() or str(q.get("area", area_id)) != area_id:
		_collect = ""
		return
	if int(q.get("prog", 0)) >= int(q.get("count", 1)):
		_collect = ""
		if not auto_on:
			go_quest(q)          # semua terkumpul: lapor ke pemberi quest
		return
	var here := Vector2(player.position.x, player.position.z)
	var best: Dictionary = {}
	var bd := INF
	var wait := INF
	for g in (npcs.pillars if str(q["type"]) == "FIND" else npcs.nodes):
		if str(g["id" if str(q["type"]) == "FIND" else "kind"]) != str(q.get("target", "")) or g["pos"] in _collect_skip:
			continue
		if float(g.get("back", 0.0)) > 0.0:
			wait = minf(wait, float(g["back"]))
			continue
		var d := here.distance_to(Vector2(g["pos"].x, g["pos"].z)) - (6.0 if g["pos"] == _collect_at else 0.0)
		if d < bd:
			bd = d
			best = g
	if best.is_empty():
		if wait == INF:
			if _collect_skip.is_empty():
				_collect = ""
				hud.toast(Bridge.t("Tujuan tidak ditemukan di area ini"))
			_collect_skip = []
		else:
			_collect_t = 1.0      # semua sudah dipetik: menunggu tumbuh lagi
		return
	var at: Vector3 = best["pos"]
	if here.distance_to(Vector2(at.x, at.z)) < COLLECT_R:
		(player.get("nav_path") as Array).clear()
		nav_goal = Vector3.INF
		_collect_at = Vector3.INF
		if player.get("mount_node") == null:
			player.call("face_point", at)
			player.set("busy", 0.7)
			player.get("anim").play("PickUp", 0.15, 1.5)
		if str(q["type"]) == "FIND":
			npcs.find(str(best["id"]))
		else:
			npcs.gather(best)
		_collect_t = 0.8
		return
	if (player.get("nav_path") as Array).is_empty():
		if _collect_at == at:
			_collect_skip.append(at)       # rute sudah habis tetapi belum sampai: lewati titik ini
			_collect_at = Vector3.INF
			return
		_collect_at = at
		walk_to(at, true)

func _quest_arrived() -> void:
	var q := _quest_goal
	_quest_goal = {}
	if str(q.get("type", "")) in ["GATHER", "FIND"] and int(q.get("prog", 0)) < int(q.get("count", 1)):
		start_collect(q)
		hud.feed("➜ " + str(q.get("title", "")))
		return
	var p := Vector3.INF
	var done := int(q.get("prog", 0)) >= int(q.get("count", 1))
	var type := str(q.get("type", ""))
	if done:
		p = npcs.pos_of(str(q.get("giver", "")))
	elif type == "MEET" or type == "DELIVER":
		p = npcs.pos_of(str(q.get("target", "")))
	elif type == "FIND":
		for f in npcs.pillars:
			if str(f["id"]) == str(q.get("target", "")):
				p = f["pos"]
	else:
		var bd := INF
		var list: Array = npcs.nodes if type == "GATHER" else monsters
		for m in list:
			var mp := Vector3.INF
			if m is Dictionary:
				if str(m["kind"]) == str(q.get("target", "")) and float(m["back"]) <= 0.0:
					mp = m["pos"]
			elif m.get("alive") and str(m.get("mob")) == str(q.get("target", "")):
				mp = m.position
			if mp != Vector3.INF and mp.distance_to(player.position) < bd:
				bd = mp.distance_to(player.position)
				p = mp
	if p == Vector3.INF:
		hud.toast(Bridge.t("Tujuan tidak ditemukan di area ini"))
		return
	walk_to(p, true)
	hud.feed("➜ " + str(q.get("title", "")))

## Progres quest yang terjadi di dunia 3D (launcher menghitung ulang dari laporan kejadian).
func quest_progress(type: String, target_id: String) -> void:
	for q in quests:
		if str(q.get("type", "")) == type and str(q.get("target", "")) == target_id and int(q["prog"]) < int(q["count"]):
			q["prog"] = int(q["prog"]) + 1
			if int(q["prog"]) >= int(q["count"]):
				hud.toast("✔ " + str(q.get("title", "")))
				Snd.play("quest", null, -2.0, 0.0)
				hud.feed("✔ " + Bridge.t("Quest selesai") + ": " + str(q.get("title", "")) + " · " + str(q.get("giverName", "")))
	npcs.refresh()

# --- Colosseum (duel.gd): duel, tim, turnamen, perang guild
var duel = load("res://scripts/duel.gd").new()

## Pemandu Dunia langsung di dunia 3D: topik sebagai tombol, isi di kanan potret.
func open_guide(topic: int) -> void:
	var topics: Array = Bridge.session.get("guide", [])
	var opts := []
	for k in topics.size():
		opts.append([("▸" if k == topic else "") + str(topics[k].get("t", "")), "t%d" % k])
	var text := Bridge.t("Halo, %s! Ada yang ingin kamu ketahui tentang Aincrad?") % str(Bridge.session.get("name", ""))
	if topic >= 0 and topic < topics.size():
		text = str(topics[topic].get("x", ""))
	open_dialog(Bridge.t("Pemandu Dunia"), text, opts, _guide_pick, {"name": "Yui", "title": Bridge.t("Pemandu Dunia"), "model": "Mage", "who": "Pemandu Dunia"})

func _guide_pick(v: String) -> void:
	if v.begins_with("t"):
		open_guide(int(v.substr(1)))

func dialog_choice(i: int) -> void:
	Snd.play("ui_tap", null, -7.0)
	if not _npc.is_empty():
		var rows: Array = hud.call("dialog_rows")
		if i >= 0 and i < rows.size() and bool(rows[i].get("on", true)):
			ask_npc(str(rows[i].get("p", "")), str(hud.call("dialog_input")))
		return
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
	if duel.on():
		duel.down(m, player)
		return
	var st: Dictionary = m.get("stats")
	var drop := ""
	var chance: float = float(st.get("dropChance", 0.0))
	if str(st.get("drop", "")) != "" and randf() < chance + (luck if chance < 1.0 else 0.0):
		drop = str(st["drop"])
	var exp_mul := 1.1 if _now() < rested_until else 1.0
	# drop yang tidak muat tidak dikirim ke launcher: menunggu pilihan ambil / abaikan
	var full := false
	var owned := drop != "" and (_owns_gear(drop) or Bridge.loot().has(drop))
	if drop != "" and not owned and not Bridge.bag_fits(drop, "GEAR"):
		full = true
		Bridge.loot_add(drop, "GEAR")
	var rep := {
		"mob": st.get("id", "boar"), "name": st.get("name", ""), "level": int(st.get("level", 1)),
		"exp": int(int(st.get("exp", 0)) * exp_mul), "col": int(st.get("col", 0)), "drop": "" if full else drop, "boss": int(st.get("boss", 0)), "area": area_id,
	}
	Bridge.report_kill(rep)
	_kills += 1
	_smoke_kills += 1
	gold += int(rep["col"])
	exp_now += int(rep["exp"])
	rift.killed(m)
	if exp_now >= exp_next and int(player.get("level")) < 200:
		_sync_t = 0.3      # launcher menghitung kenaikan level
	quest_progress("KILL", str(rep["mob"]))
	if in_dungeon():
		_dungeon_kill(st)
	hud.feed("+%d EXP   +%d Gold" % [rep["exp"], rep["col"]])
	if drop != "" and not full:
		var d = (Bridge.session.get("drops", {}) as Dictionary).get(drop)
		var info: Dictionary = (d as Dictionary).duplicate() if d is Dictionary else {"id": drop, "name": drop.replace("u_", "").replace("_", " ").capitalize(), "slot": "", "rarity": "COMMON"}
		if owned:
			hud.feed("%s: %s" % [Bridge.t("Sudah punya, dijual"), info["name"]])
		else:
			_gear_local(info)
			Snd.play("item", null, -3.0)
			hud.feed("%s: %s" % [Bridge.t("Dapat"), info["name"]])
		_sync_t = 1.5
	var bl := int(st.get("boss", 0))
	var ml = (Bridge.session.get("mats", {}) as Dictionary).get(str(rep["mob"]))
	for mt in (ml if ml is Array else []):
		if randf() < float(mt["chance"]) * (2.0 if bl > 0 else 1.0) + luck:
			# boss menjatuhkan beberapa sekaligus
			var mn := randi_range(3, 6) if bl == 2 else (randi_range(1, 3) if bl == 1 else 1)
			if str(mt["id"]) in ["ruby", "opal"]:
				mn = 1
			if Bridge.bag_add(str(mt["id"]), mn):
				hud.feed("+%d %s" % [mn, mt["name"]])
	# batu enhance dari mini boss dan boss
	for sg in [["ruby", 0.10, 0.35], ["opal", 0.025, 0.12]]:
		if bl > 0 and randf() < float(sg[bl]) + luck * 0.3:
			if Bridge.bag_add(str(sg[0]), 1):
				hud.toast("%s: %s" % [Bridge.t("Dapat"), Bridge.item_name(str(sg[0]))])
				hud.feed("%s: %s" % [Bridge.t("Dapat"), Bridge.item_name(str(sg[0]))])
	# Space Ring: drop sangat langka dari boss LV 100 ke atas, tingkatnya mengikuti level boss
	var blv := int(st.get("level", 1))
	if int(st.get("boss", 0)) > 0 and blv >= 100 and randf() < (0.02 if int(st["boss"]) == 2 else 0.005):
		var rid := "space_ring_%d" % (4 if blv >= 170 else 3 if blv >= 145 else 2 if blv >= 120 else 1)
		if Bridge.bag_add(rid, 1):
			hud.toast("%s: %s" % [Bridge.t("Dapat"), Bridge.item_name(rid)])
			hud.feed("%s: %s" % [Bridge.t("Dapat"), Bridge.item_name(rid)])
	fx.call("number", m.position + Vector3(0, float(m.get("height")) + 1.0, 0), "+%d EXP" % rep["exp"], 4)
	if target == m:
		target = null

func bag_used() -> int:
	return Bridge.bag_used()

func bag_cap() -> int:
	return Bridge.bag_cap()

## Data tampilan barang tertunda: nama, kualitas, slot.
func loot_info(id: String) -> Dictionary:
	var l: Dictionary = Bridge.loot().get(id, {})
	if str(l.get("k", "")) == "GEAR":
		var d = (Bridge.session.get("drops", {}) as Dictionary).get(id)
		var out: Dictionary = (d as Dictionary).duplicate() if d is Dictionary else {"id": id, "name": id.replace("u_", "").replace("_", " ").capitalize(), "slot": "", "rarity": "COMMON"}
		out["n"] = 1
		out["kind"] = "GEAR"
		return out
	return {"id": id, "name": Bridge.item_name(id), "slot": "", "rarity": "", "n": int(l.get("n", 1)), "kind": str(_good(id).get("kind", "MATERIAL"))}

## Ambil barang tertunda. false = tas masih penuh.
func loot_take(id: String) -> bool:
	var l: Dictionary = Bridge.loot().get(id, {})
	if l.is_empty():
		return true
	var kind := str(l["k"])
	if not Bridge.bag_fits(id, kind):
		return false
	var info := loot_info(id)
	Bridge.loot_drop(id)
	if kind == "GEAR":
		if not _owns_gear(id):
			_gear_local(info)
		Bridge.report_event({"take": id})
		_sync_t = 0.5
	else:
		Bridge.bag_add(id, int(l["n"]))
	hud.toast("%s: %s" % [Bridge.t("Dapat"), info["name"]])
	hud.feed("%s: %s" % [Bridge.t("Dapat"), info["name"]])
	return true

## Catat perlengkapan baru di tas lokal sampai data lengkap datang dari launcher.
func _gear_local(info: Dictionary) -> void:
	if not (Bridge.session.get("gear") is Array):
		Bridge.session["gear"] = []
	Bridge.place_new(str(info.get("id", "")))
	(Bridge.session["gear"] as Array).append(info)

func _owns_gear(id: String) -> bool:
	for it in Bridge.session.get("gear", []):
		if it is Dictionary and str(it.get("id", "")) == id:
			return true
	return false

## Harga perluasan berikutnya (daftar harga BagRules.COSTS dari launcher); 0 = sudah maksimal.
func bag_up_cost() -> int:
	var costs: Array = Bridge.session.get("bagCosts", [])
	var up := int(Bridge.session.get("bagUp", 0))
	return int(costs[up]) if up < costs.size() else 0

func bag_upgrade() -> void:
	var cost := bag_up_cost()
	if cost <= 0 or gold < cost:
		hud.toast(Bridge.t("Gold tidak cukup") if cost > 0 else Bridge.t("Kapasitas tas sudah maksimal"))
		return
	gold -= cost
	var step := int(Bridge.session.get("bagStep", 20))
	var cap := bag_cap() + step
	Bridge.session["bagCap"] = cap
	Bridge.session["bagUp"] = int(Bridge.session.get("bagUp", 0)) + 1
	Bridge.report_event({"bagUp": 1})
	hud.toast(Bridge.t("Kapasitas tas") + ": %d" % cap)

func in_city() -> bool:
	return Areas.is_city(area_id)

## Buang atau jual sekumpulan isi tas. list = [{id, kind, n, sell}].
func bag_remove_many(list: Array, sell: bool) -> void:
	var ids := []
	var v := 0
	var count := 0
	for e in list:
		if str(e["kind"]) == "GEAR":
			if sell and int(e["sell"]) <= 0:
				continue
			ids.append(str(e["id"]))
			v += int(e["sell"])
			count += 1
		elif not sell or int(e["sell"]) > 0:
			if Bridge.bag_remove(str(e["id"]), int(e["n"])):
				v += int(e["sell"]) * int(e["n"])
				if sell:
					Bridge.report_event({"gold": int(e["sell"]) * int(e["n"])})
				count += 1
	if not ids.is_empty():
		Bridge.report_event({"sellGear" if sell else "trash": ids})
		var keep := []
		for it in Bridge.session.get("gear", []):
			if it is Dictionary and not ids.has(str(it.get("id", ""))):
				keep.append(it)
		Bridge.session["gear"] = keep
	if sell:
		gold += v
		hud.feed("💰 %s: %d  +%d G" % [Bridge.t("Terjual"), count, v])
		hud.toast("%s: %d  ·  +%d G" % [Bridge.t("Terjual"), count, v])
	else:
		hud.toast("%s: %d" % [Bridge.t("Dibuang"), count])

var _sync_t := 0.0
var _summons: Array = []

## Boss memanggil pengawal; ditambahkan setelah semua monster dihitung (daftar tidak berubah di tengah jalan).
func summon(mob: String, n: int, at: Vector3, level: int) -> void:
	for i in n:
		var a := i * TAU / n + randf()
		var p := at + Vector3(cos(a), 0, sin(a)) * 6.0
		if world.call("walkable", p.x, p.z) and not world.call("blocked_by_solid", Vector2(p.x, p.z), 0.8):
			p.y = float(world.call("height_at", p.x, p.z))
			_summons.append([mob, level, p])

func _flush_summons() -> void:
	if _summons.is_empty():
		return
	for i in range(monsters.size() - 1, -1, -1):
		var m: Node3D = monsters[i]
		if m.get("summoned") and not m.get("alive"):
			monsters.remove_at(i)
			m.queue_free()
	for q in _summons:
		if monsters.size() > 140:
			break
		_spawn(_dungeon_scale(Areas.mob_stats(q[0], int(q[1]))), q[2])
		var m: Node3D = monsters[-1]
		m.set("summoned", true)
		m.set("state", "chase")
		m.set("engaged", true)
		fx.call("burst", m.position + Vector3(0, 1, 0), Color(1.0, 0.4, 0.2), 20, 5.0)
	_summons.clear()


func on_player_dead() -> void:
	if duel.on():
		duel.player_down()
		return
	Snd.play("down", null, -2.0, 0.0)
	revive_t = REVIVE_TIME
	revive_ask = _stack.is_empty() and not Bridge.smoke
	if not revive_ask:
		return
	set_auto(false)
	revive_t = REVIVE_ASK
	await get_tree().create_timer(1.3).timeout
	if revive_ask and not player.get("alive"):
		hud.call("_close_window") if hud.has_method("_close_window") else null
		_ask_revive()

## Penalti mati, dalam EXP. Di bawah LV 10 tidak ada; LV 10 = 2% dari EXP level itu, naik lurus sampai 5% di LV 200.
## Labirin mengalikannya dengan kesulitan (Easy 0,5 sampai Extreme 1,5). Mati lagi dalam 10 menit = setengahnya.
## Tidak pernah turun level. [part] = porsi menurut cara bangkit (Revive Scroll 0, Gold 0,5, titik simpan 1).
func death_loss(part := 1.0) -> int:
	var lv := int(player.get("level"))
	if lv < 10:
		return 0
	if area_id == "RIFT":
		return mini(exp_now, int(exp_next * float({0.0: 0.10, 0.5: 0.30}.get(part, 0.0))))
	var pct := lerpf(0.02, 0.05, clampf((lv - 10) / 190.0, 0.0, 1.0))
	if in_dungeon():
		pct *= float(dungeon_diff()[5])
	if Time.get_unix_time_from_system() - float(Bridge.state.get("died", 0)) < 600.0:
		pct *= 0.5
	return mini(exp_now, int(exp_next * pct * part))

func _pay_death(part: float) -> void:
	if area_id == "RIFT" and part >= 1.0 and int(player.get("level")) > 10:
		Bridge.report_event({"levelLoss": 1})
		_sync_t = 0.3
		hud.notice_big(Bridge.t("LEVEL TURUN"), "LV %d → LV %d" % [int(player.get("level")), int(player.get("level")) - 1], Color(1.0, 0.35, 0.3))
		hud.feed("☠ LV %d" % (int(player.get("level")) - 1))
		return
	var n := death_loss(part)
	Bridge.state["died"] = int(Time.get_unix_time_from_system())
	Bridge.save_state()
	if n <= 0:
		return
	exp_now -= n
	Bridge.report_event({"expLoss": n})
	hud.feed("☠ -%s EXP" % hud.call("_fmt_num", n))

func revive_price() -> int:
	return maxi(1, int(_good(REVIVE_ITEM).get("buy", 3000))) * 3

## Peringatan sebelum kembali ke titik simpan: bangkit di tempat dengan Revive Scroll atau Gold (3x harga scroll).
func _ask_revive() -> void:
	var n := int(Bridge.bag.get(REVIVE_ITEM, {}).get("n", 0))
	var cost := revive_price()
	var where := Areas.display_name(save_area if save_area != "" else area_id)
	if save_area == area_id and world.get("checkpoint") != Vector3.INF:
		where += " · " + Bridge.t("depan ruang boss")
	var lose := func(part: float) -> String:
		var x := death_loss(part)
		return Bridge.t("EXP utuh") if x <= 0 else "-%s EXP (%.1f%%)" % [hud.call("_fmt_num", x), 100.0 * x / maxf(exp_next, 1.0)]
	var opts := [
		[Bridge.t("Bangkit di sini · Revive Scroll"), "scroll", lose.call(0.0) + " · " + (Bridge.t("Punya: %d") % n if n > 0 else Bridge.t("Tidak punya · dijual di toko kota"))],
		[Bridge.t("Bangkit di sini · Gold"), "gold", lose.call(0.5) + " · %s Gold · %s %s" % [hud.call("_fmt_num", cost), Bridge.t("punya"), hud.call("_fmt_num", gold)]],
		[Bridge.t("Kembali ke titik simpan"), "back", (Bridge.t("TURUN 1 LEVEL") if area_id == "RIFT" else lose.call(1.0)) + " · " + where]]
	var why := Bridge.t("Kamu tumbang di dalam retakan dimensi. Revive Scroll kehilangan 10% EXP, Gold 30%, kembali ke titik simpan membuat levelmu turun satu.") if area_id == "RIFT" else Bridge.t("Kamu tumbang. Revive Scroll menjaga EXP tetap utuh, Gold memotong penalti menjadi setengah, kembali ke titik simpan kena penalti penuh. Level tidak akan turun.")
	open_dialog(Bridge.t("Lanjutkan?"), why, opts, func(v: String) -> void:
		match v:
			"scroll":
				if not Bridge.bag_remove(REVIVE_ITEM, 1):
					hud.toast(Bridge.t("Tidak punya Revive Scroll"))
					_ask_revive()
					return
				if area_id == "RIFT":
					_pay_death(0.0)
				_revive_here()
			"gold":
				if gold < cost:
					hud.toast(Bridge.t("Gold tidak cukup") + " (%s Gold)" % hud.call("_fmt_num", cost))
					_ask_revive()
					return
				gold -= cost
				Bridge.report_event({"spend": cost})
				_pay_death(0.5)
				_revive_here()
			_:
				revive_t = 0.0
	, {"name": Bridge.t("Lanjutkan?"), "who": "revive", "board": true, "icon": "item_revive"})

func _revive_here() -> void:
	if player.get("alive"):
		return
	revive_ask = false
	player.call("revive", player.position)
	player.set("iframe", 4.0)
	fx.call("burst", player.position + Vector3(0, 1.0, 0), Color(1.0, 0.9, 0.5), 40, 6.0)
	hud.toast(Bridge.t("Bangkit kembali!"))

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
	var stick: Vector2 = hud.move if not (duel.on() and duel.frozen()) else Vector2.ZERO
	_collect_bodies()
	rift.tick(delta)
	if in_dungeon() and not bool(dungeon_state().get("done", false)):
		var ds := dungeon_state()
		ds["t"] = float(ds.get("t", 0.0)) + delta
	_spot_t -= delta
	if _spot_t <= 0.0:
		_spot_t = 5.0
		_save_spot()
	if _sync_t > 0.0:
		# drop baru: ambil ulang isi tas dari launcher begitu layanan senggang
		_sync_t -= delta
		if _sync_t <= 0.0:
			if Bridge.service_busy or hud.call("dialog_open"):
				_sync_t = 1.0
			else:
				_svc_quiet = true
				Bridge.service({"npc": "SYNC", "pick": "", "input": "", "area": area_id})
	if duel.on() and duel.phase != "fight":
		pass
	elif hud.attack_held:
		player.call("attack")
	elif auto_on:
		_auto_step(delta, stick)
	_collect_step(delta, stick)
	if not _gond.is_empty():
		_gondola_step(delta)
		return
	player.set("climb", hud.call("climb_dir"))
	player.call("update", delta, stick, cam.get("yaw"))
	var tw = world.get("town")
	if tw != null:
		tw.player_pos = player.position
	# monster jauh disembunyikan dan dihitung bergiliran supaya lapangan ramai tetap lancar
	_tick += 1
	var ppos := player.position
	if duel.on():
		duel.step(delta)
	for i in (monsters.size() if not duel.on() else 0):
		var mn: Node3D = monsters[i]
		var far := mn.position.distance_squared_to(ppos)
		if far > 4900.0 and not mn.get("engaged"):
			mn.visible = false
			if (_tick + i) % 12 == 0:
				mn.call("update", delta * 12.0, player)
			continue
		mn.visible = true
		if far > 1225.0 and not mn.get("engaged"):
			if (_tick + i) % 3 == 0:
				mn.call("update", delta * 3.0, player)
			continue
		mn.call("update", delta, player)
	_flush_summons()
	_update_pet(delta)
	if mount_out:
		mount_out.visible = _stack.is_empty()
		if _stack.is_empty():
			mount_out.call("update", delta, player, world)
	var inside := not _stack.is_empty()
	for a in allies:
		(a as Node3D).visible = not inside
		if not inside:
			(a as Node3D).call("update", delta, player, monsters)
	# revive
	if not player.get("alive"):
		revive_t -= delta
		if revive_ask and revive_t < REVIVE_ASK - 2.0 and not hud.call("dialog_open"):
			revive_t = minf(revive_t, 2.0)      # peringatan ditutup tanpa memilih: kembali ke titik simpan
		if revive_t <= 0.0:
			_revive()
			return
	var alt: Vector3 = world.get("altar") if _stack.is_empty() else Vector3.INF
	if alt != Vector3.INF and save_area != area_id and player.get("alive") and Vector2(alt.x - player.position.x, alt.z - player.position.z).length() < 3.6:
		save_here()
	if _stack.is_empty():
		_check_checkpoint()
	safe = in_safe_zone(player.position)
	# target HUD
	var t: Node3D = pick_target(player.position, player.get("yaw"), 24.0)
	if t:
		target = t
	elif target and (not is_instance_valid(target) or not target.get("alive") or (target.position - player.position).length() > 30.0):
		target = null
	_check_gates(delta)
	_check_interact()
	if _stack.is_empty():
		npcs.update(delta, player.position)
	_poll_service()
	world.call("update_grass", player.position)
	world.call("spin_gates", delta)
	var mn: Node3D = player.get("mount_node")
	cam.set("low_to", 0.75 if player.get("resting") else 0.0)
	if player.get("moving"):
		cam.call("unpan", delta)
	cam.set("head_y", player.call("face_height"))
	cam.set("ride_to", (float(mn.get("saddle")) * 1.4 + (4.0 if player.get("flying") else 0.0)) if mn else 0.0)
	cam.call("update", delta, player.position, world)

func _check_interact() -> void:
	interact_label = ""
	_interact_action = ""
	_interact_item = {}
	var list: Array = []
	var t = world.get("town")
	if t != null:
		list = t.interacts + npcs.interacts
	elif world.get("is_interior") == true:
		list = world.get("interacts")
	else:
		list = npcs.interacts
	if not player.get("alive") or player.get("flying"):
		return
	var best := 3.2 if t == null else 4.5
	if mount_out and _stack.is_empty() and mount_out.position.distance_to(player.position) < 3.6 and player.get("mount_node") == null:
		_interact_item = {"action": "ride"}
		_interact_action = "ride"
		interact_label = str(mount_out.get("title"))
	for it in list:
		var ip: Vector3 = it["pos"]
		var d := Vector2(ip.x - player.position.x, ip.z - player.position.z).length()
		if d < best:
			best = d
			_interact_item = it
			interact_label = str(it["label"])
			if it.has("ent"):
				interact_label += " · " + str(it["ent"]["title"]) if not it["ent"]["board"] else ""
			_interact_action = str(it["action"])
	interact_button = {"enter": "MASUK", "exit": "KELUAR", "desk": "BICARA", "room": "BUKA", "sleep": "TIDUR", "villa_desk": "BICARA", "villa": "BUKA", "cook": "MASAK", "bath": "MANDI", "storage": "BUKA", "food_small": "PESAN", "talk": "BICARA", "rest": "ISTIRAHAT", "food": "PESAN",
		"bard": "DENGAR", "rumor": "DENGAR", "npc": "BICARA", "ride": "NAIK", "dock": "NAIK", "gather": "AMBIL", "find": "PERIKSA", "lore": "BACA", "bossdoor": "BUKA"}.get(_interact_action, "MASUK")

func _check_gates(delta: float) -> void:
	if player.get("flying"):
		gate_progress = 0.0
		return
	_gate_cool = maxf(_gate_cool - delta, 0.0)
	var on := ""
	var locked := false
	for g in world.get("gates"):
		var gp: Vector3 = g["pos"]
		if Vector2(player.position.x - gp.x, player.position.z - gp.z).length() < GATE_R:
			on = g["id"]
			locked = g["locked"]
	if on == "" or _gate_cool > 0.0 or hud.call("dialog_open") or hud.panel == "hall" or not player.get("alive"):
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
		if on == "RIFT":
			_gate_cool = 2.5
			rift.ask()
			return
		if is_labyrinth(on):
			_gate_cool = 1.0
			_ask_difficulty(on)
		elif Areas.is_field(on) or Areas.is_city(on):
			load_area(on, area_id)
		else:
			# kota & tangga Floor 2 tetap di launcher (2D)
			Bridge.exit_world(on)

# ---------------------------------------------------------------------------
# Mode uji CI: jelajahi semua area, bertarung, bunuh, ambil tangkapan layar, lalu keluar
# ---------------------------------------------------------------------------

## Uji terbang, panel tunggangan, dan panel pet (hanya di padang).
func _smoke_ride() -> void:
	if _smoke_f == 69:
		ride("griffin")
		player.call("toggle_fly")
		cam.set("dist", 7.0)
	elif _smoke_f == 73:
		_shot("PLAINS_fly")
		print("SMOKE fly=%s h=%.1f" % [str(player.get("flying")), float(player.get("fly_h"))])
		# lepas landas, naik, lalu mendarat dihitung cepat
		for k in 120:
			player.set("climb", 1.0)
			player.call("update", 0.033, Vector2(0, -1), 0.0)
		var top := float(player.get("fly_h"))
		player.set("climb", 0.0)
		player.call("toggle_fly")
		for k in 400:
			player.call("update", 0.033, Vector2.ZERO, 0.0)
		print("SMOKE landing top=%.1f flying=%s walk=%s" % [top, str(player.get("flying")), str(world.call("walkable", player.position.x, player.position.z))])
		ride("")
		player.set("busy", 0.0)
		player.set("dodge_cd", 0.0)
		player.call("dodge", Vector2(0, -1), 0.0)
		for k in 8:
			player.call("update", 0.033, Vector2.ZERO, 0.0)
		player.call("dodge", Vector2(0, -1), 0.0)
		var tilt := 0.0
		for k in 30:
			player.call("update", 0.033, Vector2.ZERO, 0.0)
			tilt = maxf(tilt, 1.0 - (player.get("model") as Node3D).basis.y.y)
		print("SMOKE roll tilt=%.2f end=%.2f" % [tilt, (player.get("model") as Node3D).basis.y.y])
		ride("wolf")
		hud.set("ride_tab", "mount")
		hud.set("ride_sel", "dragon")
		hud.call("toggle_panel", "ride")
	elif _smoke_f == 75:
		_shot("HUD_mounts")
		hud.set("ride_tab", "pet")
		hud.set("ride_sel", "kit")
	elif _smoke_f == 77:
		_shot("HUD_pet")
		pet_gear("kit", "collar_crystal", true)
		pet_gear("kit", "armor_cloth", true)
		pet_skill("kit", 0, "demo_trick")
		hud.set("pet_pick", "COLLAR")
	elif _smoke_f == 78:
		_shot("HUD_petgear")
		print("SMOKE pet atk=%d slots=%s fly=%s" % [PetScript.attack_of(_find_in("pets", "kit")), str(_find_in("pets", "kit")["slots"]), str(player.get("flying"))])
		hud.set("pet_pick", "")
		hud.call("toggle_panel", "ride")
		ride("")

## Uji percakapan NPC, panel quest, tanda di peta, arena, petik herbal, dan tampilan boss.
func _smoke_npc() -> void:
	if Areas.is_city(area_id):
		match _smoke_f:
			16:
				var e: Dictionary = npcs.interacts[0] if not npcs.interacts.is_empty() else {}
				for k in npcs.interacts:
					if str(k.get("nid", "")) == "farmer":
						e = k
				print("SMOKE npcs %s: %d" % [area_id, npcs.entries.size()])
				if not e.is_empty():
					player.call("place_at", e["pos"], 0.0)
					player.call("face_point", e["ent"]["pos"])
					cam.call("snap", player.position, player.get("yaw"))
			26:
				_shot("%s_npc" % area_id)
				_check_interact()
				_do_action()
			28:
				_shot("%s_talk" % area_id)
				print("SMOKE dialog open=%s rows=%d" % [str(hud.call("dialog_open")), (hud.call("dialog_rows") as Array).size()])
				dialog_choice(0)
			30:
				dialog_close()
				hud.call("toggle_panel", "questm")
			31:
				_shot("%s_quest" % area_id)
				hud.set("panel", "lmap")
			32:
				_shot("%s_marks" % area_id)
				hud.set("panel", "")
				var svc: Dictionary = npcs.interacts[4] if npcs.interacts.size() > 4 else {}
				if not svc.is_empty():
					player.call("place_at", world.get("hub") + Vector3(0, 0, 9.0), 0.0)
					cam.call("snap", player.position, 0.6)
			40:
				_shot("%s_plaza" % area_id)
				if area_id == "TOWN":
					duel.start("solo")
			47:
				if area_id == "TOWN":
					_shot("ARENA")
					print("SMOKE arena foe=%s" % str(duel.reds.size()))
					_leave_buildings()
	elif _smoke_f == 71:
		for it in npcs.interacts:
			if it["action"] == "gather":
				npcs.gather(it["g"])
				break
		player.call("set_group", 1)
		assign_slot(0, "KN_BASH")
		print("SMOKE groups=%d moved=%s" % [int(player.call("groups")), str((player.get("all_slots") as Array)[0] == null or str((player.get("all_slots") as Array)[0].get("id", "")) != "KN_BASH")])
		player.call("set_group", 0)
		quick_mount()
		var qm := riding_id
		quick_mount()
		quick_pet()
		quick_pet()
		print("SMOKE quick mount=%s after=%s out=%s pet=%s" % [qm, riding_id, mount_out_id, pet_id])
		call_mount("griffin")
		print("SMOKE mount out=%s" % mount_out_id)
		print("SMOKE field npcs=%d nodes=%d pillars=%d" % [npcs.entries.size(), npcs.nodes.size(), npcs.pillars.size()])
		hud.set("panel", "")
		for m in monsters:
			if int(m.get("rank")) > 0 and m.get("alive"):
				var bp: Vector3 = (m as Node3D).position
				m.set("stun_t", 99.0)
				m.set("yaw", 0.0)
				m.rotation.y = 0.0
				player.call("place_at", bp + Vector3(1.5, 0, float(m.get("radius")) + 4.0), PI)
				cam.call("snap", player.position, PI)
				cam.set("dist", 9.0)
				cam.set("pitch", 0.2)
				break
	elif _smoke_f == 76:
		_shot("%s_boss" % area_id)

func _smoke_step() -> void:
	_smoke_f += 1
	if area_id == "PLAINS":
		_smoke_ride()
	_smoke_npc()
	if _smoke_f == 8 and Areas.is_city(area_id):
		cam.set("dist", 55.0)
		cam.set("pitch", 0.75)
	elif _smoke_f == 10 and area_id == "TIDEWATER":
		# semua rute gondola terhubung dan pemain mendarat di dermaga tujuan
		var tn = world.get("town")
		for a in tn.DOCKS.size():
			for b in tn.DOCKS.size():
				if a != b and (tn.gondola_path(a, b) as PackedVector2Array).size() < 4:
					push_error("rute gondola putus %d-%d" % [a, b])
		gold = maxi(gold, GONDOLA_FEE)
		var g0 := gold
		_gondola_start(0, 1)
		_gondola_step(0.1)
		_gond["i"] = 999
		_gondola_step(0.1)
		print("SMOKE gondola paid=%d landed=%s walkable=%s" % [g0 - gold, _gond.is_empty(), world.call("walkable", player.position.x, player.position.z)])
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
			# Floor 2-3: periksa boss utama area, termasuk fase boss lantai
			if Floors.floor_of(area_id) > 1:
				d -= 5000.0 * int(mn.get("rank"))
			if mn.get("alive") and d < bd:
				bd = d
				best = mn
		if best:
			var off := Vector3(2.0, 0, 0)
			if int(best.get("rank")) > 0:
				off = Vector3(0, 0, 7.0)
				player.set("atk", 40)
				if int((best.get("stats") as Dictionary).get("final", 0)) > 0:
					best.set("hp", int(int(best.get("max_hp")) * 0.6))
			player.call("place_at", best.position + off, atan2(-off.x, -off.z))
			cam.call("snap", player.position, player.get("yaw"))
	elif _smoke_f > 14 and _smoke_f < 70:
		if riding_id == "" and _smoke_f < 65:
			player.call("attack")
		if _smoke_f == 30:
			player.call("skill")
		if _smoke_f == 40:
			player.call("dodge", Vector2(0.5, -0.5), cam.get("yaw"))
		if area_id == "PLAINS":
			if _smoke_f == 41:
				player.call("cast_slot", 2)
				player.call("cast_slot", 1)
				player.call("use_item", "hp_potion")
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
				hud.call("toggle_panel", "settings")
			elif _smoke_f == 48:
				_shot("HUD_settings")
				apply_setting("auto_target", false)
				hud.call("toggle_panel", "settings")
				hud.call("toggle_panel", "mall")
			elif _smoke_f == 49:
				_shot("HUD_mall")
				hud.set("panel", "")
				hud.call("toggle_panel", "event")
				event_claim()
				sell_item("herb", 2)
				aim_update("s1", Vector2(-60, -120))
				cast_aimed("s3", Vector2(-40, -140))
				var mpos: Vector3 = (monsters[0] as Node3D).position if not monsters.is_empty() else player.position
				var cam3d := get_viewport().get_camera_3d()
				if cam3d:
					select_at_screen(cam3d.unproject_position(mpos))
				print("SMOKE hud2 ok lock=%s" % str(target_lock != null))
		if _smoke_f == 50:
			if area_id == "PLAINS":
				_shot("HUD_event")
				hud.call("toggle_panel", "event")
				apply_setting("auto_target", true)
		if _smoke_f == 51:
			aim_hide()
			_shot("%s_b" % area_id)
		if area_id == "PLAINS":
			if _smoke_f == 52:
				_smoke_pinch()
				hud.call("open_slot_pick", 2)
			elif _smoke_f == 53:
				_shot("HUD_slotpick")
				hud.call("open_slot_pick", -1)
				hud.call("toggle_panel", "status")
			elif _smoke_f == 55:
				_shot("HUD_char")
				hud.set("_pick_slot", "WEAPON")
				equip_item("flame_blade")
				toggle_hide("HEAD")
			elif _smoke_f == 56:
				_shot("HUD_equip")
				hud.set("_pick_slot", "")
				hud.call("toggle_panel", "skills")
				hud.set("_sel_skill", "FIREBALL")
			elif _smoke_f == 57:
				_shot("HUD_skilltab")
				assign_slot(3, "FIREBALL")
				hud.call("toggle_panel", "party")
			elif _smoke_f == 58:
				_shot("HUD_party")
				hud.call("toggle_panel", "party")
				print("SMOKE window ok slot4=%s" % str((player.get("slots") as Array)[3] is Dictionary))
				var alive_n := 0
				for a in allies:
					if bool(a.get("alive")):
						alive_n += 1
				print("SMOKE gear atk=%d def=%d allies=%d/%d" % [int(player.get("atk")), int(player.get("defense")), alive_n, allies.size()])
				hud.set("bag_tab", "gear")
				hud.call("toggle_panel", "bag")
			elif _smoke_f == 59:
				_shot("HUD_bag_gear")
				hud.call("toggle_panel", "bag")
				ride("pony")
				player.call("jump")
				hud.call("toggle_panel", "map")
			elif _smoke_f == 60:
				_shot("HUD_fmap")
				hud.set("panel", "wmap")
			elif _smoke_f == 61:
				_shot("HUD_wmap")
				# hanya boleh ada satu model pemain, juga setelah pindah area
				var bodies := 0
				for ch in player.get_children():
					if ch is Node3D and ch.has_meta("vroid"):
						bodies += 1
				print("SMOKE player models=%d" % bodies)
				if bodies > 1:
					push_error("SMOKE duplicate player model")
				hud.set("panel", "")
				walk_to(player.position + Vector3(12, 0, 6))
				world_travel("LAKE")
				hud.call("toggle_panel", "ride")
			elif _smoke_f == 62:
				_shot("HUD_ride")
				hud.call("toggle_panel", "ride")
				hud.call("toggle_panel", "team")
			elif _smoke_f == 63:
				_shot("HUD_team")
				hud.call("toggle_panel", "team")
				open_guide(1)
			elif _smoke_f == 64:
				_shot("HUD_guide")
				dialog_choice(99)
				hud.call("hide_dialog")
				player.call("dodge", Vector2(1, 0), cam.get("yaw"))
				player.call("dodge", Vector2(1, 0), cam.get("yaw"))
				print("SMOKE ui3 ok ride=%s pet=%s goal=%s air=%s" % [riding_id, pet_id, travel_goal, str(player.get("airborne"))])
				travel_goal = ""
				player.set("nav_path", [])
				ride("")
				hud.set("left_tab", "chat")
			elif _smoke_f == 65:
				_shot("HUD_left_chat")
				ride("pony")
				summon_pet("kit")
				hud.set("left_min", true)
			elif _smoke_f == 66:
				cam.set("dist", 4.5)
			elif _smoke_f == 67:
				_shot("PLAINS_mount")
				ride("")
				player.call("attack")
				cam.set("dist", 0.75)
				cam.set("yaw", float(player.get("yaw")) + 0.35)
				cam.set("pitch", 0.08)
			elif _smoke_f == 68:
				_shot("PLAINS_slash")
				player.call("jump")
				player.call("jump")
				print("SMOKE double jump=%s" % str(player.get("_jumps")))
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
			_smoke_menu()
			print("SMOKE OK kills=%d" % _kills)
			get_tree().quit(0)
			return
		load_area(_smoke_order[_smoke_i], area_id)

## Setiap ubin menu harus membuka sesuatu (HALL dan FRAGMENT pernah tidak terhubung).
func _smoke_menu() -> void:
	for b in hud.MENU_ROW1 + hud.MENU_ROW2 + hud.MENU_ROW3:
		if b in ["exit", "auto"]:
			continue
		hud.panel = ""
		on_button(b)
		if hud.panel == "":
			printerr("SCRIPT ERROR: tombol menu tidak membuka apa pun: " + b)
	hud.panel = ""
	print("SMOKE menu ok")

func _shot(tag: String) -> void:
	var dir := OS.get_environment("SAO_SHOTS")
	if dir == "" or DisplayServer.get_name() == "headless":
		return
	var img := get_viewport().get_texture().get_image()
	if img:
		img.save_png("%s/%s.png" % [dir, tag])

## Uji cubit: dua jari di daerah joystick dilebarkan = kamera mendekat, dan joystick tidak ikut bergerak.
func _smoke_pinch() -> void:
	var before: float = cam.get("dist")
	var sz: Vector2 = hud.call("_sz")
	var pts := [Vector2(sz.x * 0.30, sz.y * 0.62), Vector2(sz.x * 0.36, sz.y * 0.55)]
	for i in 2:
		hud.call("_press", i, pts[i])
	for k in 6:
		hud.call("_drag", 0, pts[0] - Vector2(12, -8) * (k + 1), Vector2(-12, 8))
		hud.call("_drag", 1, pts[1] + Vector2(12, -8) * (k + 1), Vector2(12, -8))
	print("SMOKE pinch %.1f -> %.1f move=%s" % [before, cam.get("dist"), str(hud.get("move"))])
	for i in 2:
		hud.call("_release", i)
	cam.set("dist", before)
