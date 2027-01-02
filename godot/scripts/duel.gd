extends RefCounted
## Colosseum: duel satu lawan satu, tim 4 lawan 4, turnamen harian (32 peserta) dan bulanan (64 peserta), serta
## Perang Guild 10 lawan 10 di peta tiga jalur (warland.gd). Semua lawan dan teman tambahan adalah NPC sampai ada server online.
## Duel tidak memotong EXP atau barang; potion tidak bisa dipakai di dalamnya.

const Snd = preload("res://scripts/sound.gd")
const Fighter = preload("res://scripts/fighter.gd")
const War = preload("res://scripts/warland.gd")
const CLS := ["SWORDSMAN", "KNIGHT", "ASSASSIN", "ARCHER", "MAGE", "CLERIC"]
const CLS_NAME := {"SWORDSMAN": "Swordsman", "KNIGHT": "Knight", "ASSASSIN": "Assassin", "ARCHER": "Archer", "MAGE": "Mage", "CLERIC": "Cleric"}
const MALE := ["Arya", "Bagas", "Cakra", "Danu", "Elang", "Gajah", "Jaka", "Kebo", "Lembu", "Mahesa", "Panji", "Raden", "Satria", "Tunggul", "Wira", "Yudha", "Rangga", "Surya", "Damar", "Guntur"]
const FEMALE := ["Ayu", "Candra", "Dewi", "Gayatri", "Intan", "Kirana", "Laras", "Melati", "Nawang", "Puspa", "Ratna", "Sekar", "Tribuana", "Utari", "Wulan", "Anjani", "Citra", "Rara", "Shima", "Dyah"]
const LAST := ["Wirabumi", "Kertanegara", "Sanjaya", "Brawijaya", "Lodaya", "Tarung", "Wulung", "Wanara", "Samudra", "Baruna", "Agni", "Bayu", "Kencana", "Waja", "Gandring", "Sakti", "Purnama", "Kelana", "Angkasa", "Wengi"]
const GUILDS := ["Laskar Wulung", "Bala Samudra", "Serikat Gandring", "Panji Kencana", "Wadya Wengi", "Pasukan Bayu"]
const TOWER_R := 10.5
const WAR_TIME := 720.0
const FIGHT_TIME := 180.0
const CUPS := {
	"D": {"n": 32, "name": "Turnamen Harian", "title": "Juara Harian Colosseum", "fee": 30, "gold": 130, "days": 1},
	"M": {"n": 64, "name": "Turnamen Bulanan", "title": "Juara Agung Nusantara", "fee": 200, "gold": 950, "days": 31},
}
const TABS := [["solo", "Duel 1 lawan 1"], ["team", "Tim 4 lawan 4"], ["D", "Turnamen Harian"], ["M", "Turnamen Bulanan"], ["war", "Perang Guild 10 lawan 10"]]
const DIFF := [[-5, "Lebih lemah"], [0, "Setara"], [5, "Lebih kuat"], [15, "Mimpi buruk"]]

var main: Node
var mode := ""                    # "" = tidak ada pertandingan; solo, team, D, M, war
var phase := ""                   # ready, fight, over
var t := 0.0                      # sisa waktu tahap ini
var clock_t := 0.0
var mates: Array = []             # petarung pihak pemain
var reds: Array = []              # petarung lawan (juga ada di main.monsters)
var score := [0, 0]
var won := false
var waves := 0.0
var tab := "solo"
var pick_cls := ""
var pick_diff := 1
var my_lane := "mid"
var _res := ""
var _opp := {}
var _hits: Array = []
var _respawn := 0.0
var _foes := [[], []]

func on() -> bool:
	return mode != ""

func frozen() -> bool:
	return phase == "ready"

func hud() -> Control:
	return main.get("hud")

func player() -> Node3D:
	return main.get("player")

# ---------------------------------------------------------------- peserta

static func make_name(r: RandomNumberGenerator, female: bool) -> String:
	var l := FEMALE if female else MALE
	return "%s %s" % [l[r.randi() % l.size()], LAST[r.randi() % LAST.size()]]

func _rand_one(r: RandomNumberGenerator, lv: int) -> Dictionary:
	var f := r.randf() < 0.5
	return {"n": make_name(r, f), "c": CLS[r.randi() % CLS.size()], "s": "FEMALE" if f else "MALE", "l": clampi(lv, 1, 200), "p": 1.0}

## Angka petarung disusun dari kekuatan pemain supaya tetap seru di level mana pun.
## p = kekuatan relatif (1 = setara), secs = perkiraan lama bertahan dari serangan pemain.
func _stats(e: Dictionary, team: int, secs: float, extra := {}) -> Dictionary:
	var pl := player()
	var p := float(e["p"])
	var k: float = {"KNIGHT": 1.25, "SWORDSMAN": 1.05, "ASSASSIN": 0.82, "ARCHER": 0.85, "MAGE": 0.80, "CLERIC": 0.95}[e["c"]]
	var a: float = {"KNIGHT": 0.85, "SWORDSMAN": 1.05, "ASSASSIN": 1.15, "ARCHER": 1.0, "MAGE": 1.10, "CLERIC": 0.80}[e["c"]]
	var d := {"id": "duel", "mgr": self, "duel": true, "sid": "duel", "name": e["n"], "level": e["l"], "cls": e["c"], "sex": e["s"], "team": team, "role": "HERO", "boss": 0,
		"hp": int(float(pl.get("atk")) * 2.1 * secs * k * p), "atk": int((float(pl.get("max_hp")) * 0.030 * a * p + float(main.get("p_def")) * 0.5)), "def": int(float(pl.get("atk")) * 0.18)}
	d.merge(extra, true)
	return d

func _add(st: Dictionary, pos: Vector3) -> Node3D:
	var f: Node3D = Fighter.new()
	(main.get("monster_root") as Node3D).add_child(f)
	f.call("setup", st, pos, main.get("world"), main.get("fx"), main)
	if int(st["team"]) == 1:
		reds.append(f)
		main.get("monsters").append(f)
	else:
		mates.append(f)
	return f

## Semua lawan tim ini yang masih berdiri (daftar disusun ulang sekali per frame).
func foes(team: int) -> Array:
	return _foes[team]

func _collect() -> void:
	_foes = [[], []]
	for f in reds:
		if f.get("alive"):
			_foes[0].append(f)
	for f in mates:
		if f.get("alive"):
			_foes[1].append(f)
	if player().get("alive") and float(player().get("iframe")) < 3.0:
		_foes[1].append(player())

func weakest(team: int, at: Vector3, r: float) -> Node3D:
	var low := 0.72
	var out: Node3D = null
	for f in _foes[1 - team]:
		if f.get("role") in ["TOWER", "CORE", "MINION"] or Vector2(f.position.x - at.x, f.position.z - at.z).length() > r:
			continue
		var k := float(f.get("hp")) / maxf(float(f.get("max_hp")), 1.0)
		if k < low:
			low = k
			out = f
	return out

func near_cam(p: Vector3) -> bool:
	return player().position.distance_squared_to(p) < 3600.0

# ---------------------------------------------------------------- mulai dan selesai

func start(m: String) -> void:
	if on() or main.get("_loading"):
		return
	hud().set("panel", "")
	mode = m
	phase = "load"
	won = false
	_res = ""
	score = [0, 0]
	mates.clear()
	reds.clear()
	main.call("_leave_buildings")
	await main.call("_enter_interior", "war" if m == "war" else "arena", 77, "Colosseum")
	var pl := player()
	pl.set("hp", pl.get("max_hp"))
	pl.set("mp", pl.get("max_mp"))
	var r := RandomNumberGenerator.new()
	r.randomize()
	var lv := int(pl.get("level"))
	match m:
		"solo":
			var e := _rand_one(r, lv + int(DIFF[pick_diff][0]))
			if pick_cls != "":
				e["c"] = pick_cls
			e["p"] = 1.0 + float(DIFF[pick_diff][0]) * 0.025
			_opp = e
			_add(_stats(e, 1, 20.0), Vector3(0, 0, -9.0)).set("yaw", 0.0)
		"team":
			_team(r, lv)
		"D", "M":
			var c := cup(m)
			_opp = c["l"][opponent(c)]
			var rd := int(c["r"])
			c["live"] = true
			Bridge.save_state()
			var last := rd >= rounds(m) - 1
			_add(_stats(_opp, 1, 17.0 + 3.5 * rd, {"grand": last}), Vector3(0, 0, -9.0)).set("yaw", 0.0)
		"war":
			_war(r, lv)
	_collect()
	phase = "ready"
	t = 3.6
	clock_t = WAR_TIME if m == "war" else FIGHT_TIME
	var sub := ""
	if m in ["D", "M"]:
		sub = "%s · %s" % [Bridge.t(round_name(m, int(cup(m)["r"]))), _tag(_opp)]
	elif m == "solo":
		sub = _tag(_opp)
	elif m == "team":
		sub = Bridge.t("Tim %s melawan %s") % [str(pl.get("display")), str(reds[0].get("stats")["name"])]
	else:
		sub = "%s  ×  %s" % [my_guild(), _opp["n"]]
	hud().banner(Bridge.t("Medan Perang Guild") if m == "war" else "Colosseum", sub)
	Snd.play("warn", null, -6.0, 0.0)

func _tag(e: Dictionary) -> String:
	return "%s · %s LV %d" % [e["n"], CLS_NAME[e["c"]], int(e["l"])]

func my_guild() -> String:
	var g := str(Bridge.session.get("guild", ""))
	return g if g != "" else Bridge.t("Laskar") + " " + str(player().get("display"))

func _team(r: RandomNumberGenerator, lv: int) -> void:
	var have := [str(player().get("cls"))]
	var party: Array = main.get("party")
	var ROLE := {"TANK": "KNIGHT", "HEALER": "CLERIC", "RANGER": "ARCHER", "CASTER": "MAGE", "FIGHTER": "SWORDSMAN"}
	for i in 3:
		var e: Dictionary
		if i < party.size() and party[i] is Dictionary:
			# teman party sewaan ikut dengan perannya
			var lk = party[i].get("look", {})
			e = {"n": str(party[i].get("name", "Ally")), "c": ROLE.get(str(party[i].get("kind", "FIGHTER")).to_upper(), "SWORDSMAN"), "s": str((lk as Dictionary).get("gender", "MALE")) if lk is Dictionary else "MALE", "l": int(party[i].get("lv", lv)), "p": 1.0}
		else:
			e = _rand_one(r, lv)
			for c in ["CLERIC", "KNIGHT", "ARCHER", "MAGE"]:
				if not (c in have):
					e["c"] = c
					break
		have.append(e["c"])
		var x: float = [-4.0, 4.0, 0.0][i]
		_add(_stats(e, 0, 13.0), Vector3(x, 0, 11.0 if i < 2 else 15.0)).set("yaw", PI)
	var p := 1.0 + float(DIFF[pick_diff][0]) * 0.022
	for i in 4:
		var e := _rand_one(r, lv + int(DIFF[pick_diff][0]))
		e["c"] = ["KNIGHT", "CLERIC", ["SWORDSMAN", "ASSASSIN"][r.randi() % 2], ["ARCHER", "MAGE"][r.randi() % 2]][i]
		e["p"] = p
		_add(_stats(e, 1, 13.0), Vector3([-2.5, 1.5, 2.5, -6.0][i], 0, [-9.0, -14.0, -9.0, -13.0][i])).set("yaw", 0.0)

func player_slot() -> Vector3:
	return main.get("world").get("hub")

func step(delta: float) -> void:
	_collect()
	t -= delta
	if phase == "load":
		return
	if phase == "ready":
		for f in reds + mates:
			if mode != "war" or near_cam(f.position):
				f.call("_animate", delta, false)
				f.rotation.y = float(f.get("yaw"))
		if t <= 0.0:
			phase = "fight"
			hud().banner(Bridge.t("MULAI!"), "")
			Snd.play("quest", null, 0.0, 0.0)
			_cheer(0.8)
		return
	var pl := player()
	var i := 0
	var tick := int(main.get("_tick"))
	for f in reds + mates:
		i += 1
		# petarung jauh dihitung bergiliran supaya dua puluh pahlawan tetap ringan
		var d := (f.position as Vector3).distance_squared_to(pl.position)
		f.visible = d < 5200.0
		if d > 2000.0 and mode == "war":
			if (tick + i) % 4 == 0:
				f.call("update", delta * 4.0, pl)
		else:
			f.call("update", delta, pl)
	if phase == "fight":
		clock_t -= delta
		if mode == "war":
			_war_step(delta)
		_judge()
	elif phase == "over" and t <= 0.0:
		_leave()

func _cheer(k: float) -> void:
	var w = main.get("world")
	if w and w.has_method("cheer"):
		w.call("cheer", k)

func _sum(l: Array, me := false) -> float:
	var a := 0.0
	var b := 0.0
	for f in l:
		a += maxf(float(f.get("hp")), 0.0) if f.get("alive") else 0.0
		b += float(f.get("max_hp"))
	if me:
		a += maxf(float(player().get("hp")), 0.0)
		b += float(player().get("max_hp"))
	return a / maxf(b, 1.0)

func _judge() -> void:
	if mode == "war":
		if clock_t <= 0.0:
			# waktu habis: menara yang dihancurkan, lalu jumlah kalahkan lawan
			var a := _towers(1) - _towers(0)
			_over(a < 0 or (a == 0 and score[0] >= score[1]))
		return
	var red_up := reds.any(func(f: Node3D) -> bool: return f.get("alive"))
	var blue_up: bool = player().get("alive") or mates.any(func(f: Node3D) -> bool: return f.get("alive"))
	if not red_up:
		_over(true)
	elif not blue_up:
		_over(false)
	elif clock_t <= 0.0:
		_over(_sum(mates, true) >= _sum(reds))

func _over(w: bool) -> void:
	if phase == "over":
		return
	phase = "over"
	t = 4.2
	won = w
	_cheer(1.0)
	_res = ""
	if mode in ["D", "M"]:
		_cup_result(w)
	else:
		_reward(w)
	hud().notice_big(Bridge.t("MENANG") if w else Bridge.t("KALAH"), _res, Color(1.0, 0.85, 0.4) if w else Color(0.75, 0.80, 0.90))
	Snd.play("victory" if w else "down", null, 0.0, 0.0)

func _leave() -> void:
	var back := mode
	clear()
	if not player().get("alive"):
		player().call("revive", player().position)
	main.call("_exit_interior")
	player().set("hp", player().get("max_hp"))
	player().set("mp", player().get("max_mp"))
	tab = back
	hud().set("panel", "duel")

## Dipanggil saat pemain meninggalkan arena (selesai atau kabur).
func clear() -> void:
	if not on():
		return
	if phase in ["ready", "fight"] and mode in ["D", "M"]:
		_cup_result(false)
		hud().feed(Bridge.t("Meninggalkan arena dihitung kalah"))
	mode = ""
	phase = ""
	var ms: Array = main.get("monsters")
	for f in reds + mates:
		ms.erase(f)
		if is_instance_valid(f):
			f.queue_free()
	reds.clear()
	mates.clear()
	_foes = [[], []]
	main.call("mobfx").call("clear")
	main.set("target", null)
	main.set("target_lock", null)
	main.set("revive_t", 0.0)

## Seseorang tumbang.
func down(v: Node3D, by: Node3D) -> void:
	if v.get("downed") == true:
		return
	var pl := player()
	var vt := 0 if v == pl else int(v.get("team"))
	var role: String = "HERO" if v == pl else str(v.get("role"))
	var vn: String = str(pl.get("display")) if v == pl else str((v.get("stats") as Dictionary)["name"])
	var bn := ""
	if by and is_instance_valid(by):
		bn = str(pl.get("display")) if by == pl else (Bridge.t("Menara") if by.get("role") == "TOWER" else str((by.get("stats") as Dictionary)["name"]))
	if role == "HERO":
		score[1 - vt] += 1
		if mode == "war":
			hud().feed("⚔ %s × %s" % [bn, vn])
			if v != pl:
				v.set("back_t", _wait_time())
		_cheer(0.9)
	elif role == "TOWER":
		hud().notice_big(Bridge.t("MENARA HANCUR"), Bridge.t("Menara musuh runtuh!") if vt == 1 else Bridge.t("Menara kita runtuh!"), Color(0.45, 0.75, 1.0) if vt == 1 else Color(1.0, 0.45, 0.35))
		main.call("shake", 0.5)
	elif role == "CORE" and phase == "fight":
		main.call("shake", 1.0)
		_over(vt == 1)

func player_down() -> void:
	_respawn = _wait_time()
	main.set("revive_t", _respawn if mode == "war" else 999.0)
	main.set("revive_ask", false)

func player_back() -> void:
	player().call("revive", nest(0))
	main.get("cam").call("snap", player().position, 2.36)

func _wait_time() -> float:
	return 6.0 + (WAR_TIME - clock_t) / 60.0

# ---------------------------------------------------------------- turnamen

func rounds(k: String) -> int:
	return 5 if k == "D" else 6

func round_name(k: String, r: int) -> String:
	return ["Final", "Semifinal", "Perempat final", "16 besar", "32 besar", "64 besar"][clampi(rounds(k) - 1 - r, 0, 5)]

static func cup_key(k: String) -> String:
	var d := Time.get_datetime_dict_from_system()
	return "%04d-%02d-%02d" % [d["year"], d["month"], d["day"]] if k == "D" else "%04d-%02d" % [d["year"], d["month"]]

## Turnamen periode ini; {} = belum mendaftar.
func cup(k: String) -> Dictionary:
	var all = Bridge.state.get("cup")
	if all is Dictionary and all.get(k) is Dictionary and str(all[k].get("key", "")) == cup_key(k):
		var c: Dictionary = all[k]
		if bool(c.get("live", false)) and not on():
			# permainan tertutup di tengah pertandingan
			c["live"] = false
			_lose(k, c)
		return c
	return {}

func fee(k: String) -> int:
	return int(CUPS[k]["fee"]) * int(player().get("level"))

func join(k: String) -> void:
	var f := fee(k)
	if int(main.get("gold")) < f:
		hud().toast(Bridge.t("Gold tidak cukup") + " (%s Gold)" % hud().call("_fmt_num", f))
		return
	main.set("gold", int(main.get("gold")) - f)
	Bridge.report_event({"spend": f})
	var r := RandomNumberGenerator.new()
	r.seed = hash(k + cup_key(k) + str(player().get("display")))
	var lv := int(player().get("level"))
	var n := int(CUPS[k]["n"])
	var l := []
	var used := {}
	for i in n:
		var pw := r.randf_range(0.72, 1.18) if k == "D" else r.randf_range(0.78, 1.38)
		var e := _rand_one(r, lv + int((pw - 1.0) * 24.0))
		while used.has(e["n"]):
			e["n"] = make_name(r, e["s"] == "FEMALE")
		used[e["n"]] = true
		e["p"] = snappedf(pw, 0.01)
		l.append(e)
	var me := r.randi() % n
	l[me] = {"n": str(player().get("display")), "c": str(player().get("cls")), "s": str(main.call("_sex")), "l": lv, "p": 1.0, "me": true}
	var c := {"key": cup_key(k), "l": l, "me": me, "r": 0, "w": [range(n)], "out": false, "place": 0}
	if not (Bridge.state.get("cup") is Dictionary):
		Bridge.state["cup"] = {}
	Bridge.state["cup"][k] = c
	Bridge.save_state()
	hud().notice_big(Bridge.t(str(CUPS[k]["name"])), Bridge.t("Kamu terdaftar sebagai satu dari %d peserta") % n, Color(1.0, 0.85, 0.4))

## Nomor lawan pemain pada babak sekarang.
func opponent(c: Dictionary) -> int:
	var al: Array = c["w"][int(c["r"])]
	for i in al.size():
		if int(al[i]) == int(c["me"]):
			return int(al[i ^ 1])
	return 0

## Pertandingan peserta lain dihitung dari kekuatannya, dengan unsur untung-untungan.
func _play_round(c: Dictionary, me_wins: bool) -> void:
	var al: Array = c["w"][int(c["r"])]
	var nx := []
	for i in range(0, al.size(), 2):
		var a := int(al[i])
		var b := int(al[i + 1])
		var me := int(c["me"])
		if a == me or b == me:
			nx.append(me if me_wins else (b if a == me else a))
			continue
		var pa := pow(float(c["l"][a]["p"]), 5.0)
		var pb := pow(float(c["l"][b]["p"]), 5.0)
		nx.append(a if randf() < pa / (pa + pb) else b)
	(c["w"] as Array).append(nx)
	c["r"] = int(c["r"]) + 1

## Kalah: sisa babak dimainkan sampai ada juara.
func _lose(k: String, c: Dictionary) -> void:
	c["out"] = true
	c["place"] = int(CUPS[k]["n"]) >> int(c["r"])
	_play_round(c, false)
	while (c["w"][int(c["r"])] as Array).size() > 1:
		c["me"] = int(c["me"])
		_play_round(c, false)
	_prize(k, c)
	Bridge.save_state()

func _cup_result(w: bool) -> void:
	var k := mode
	var c := cup_raw(k)
	if c.is_empty():
		return
	c["live"] = false
	if not w:
		_lose(k, c)
		_res = "%s · %s" % [Bridge.t("Terhenti di %s") % Bridge.t(place_name(int(c["place"]))), str(c.get("got", ""))]
		return
	_play_round(c, true)
	if (c["w"][int(c["r"])] as Array).size() == 1:
		c["out"] = true
		c["place"] = 1
		_prize(k, c)
		Bridge.state["title"] = {"t": CUPS[k]["title"], "until": Time.get_unix_time_from_system() + int(CUPS[k]["days"]) * 86400, "k": k}
		player().call("refresh_title")
		_res = "%s · %s" % [Bridge.t(str(CUPS[k]["title"])), str(c.get("got", ""))]
	else:
		_res = Bridge.t("Lolos ke %s") % Bridge.t(round_name(k, int(c["r"])))
	Bridge.save_state()

func cup_raw(k: String) -> Dictionary:
	var all = Bridge.state.get("cup")
	return all[k] if all is Dictionary and all.get(k) is Dictionary else {}

## place = jumlah peserta tersisa saat tersingkir (2 = finalis), 1 = juara.
static func place_name(p: int) -> String:
	return {1: "Juara", 2: "Finalis", 4: "Semifinal", 8: "Perempat final", 16: "16 besar", 32: "32 besar", 64: "64 besar"}.get(p, "")

## Hadiah menurut peringkat: [bagian Gold, ruby, opal, Revive Scroll].
func prize_of(k: String, place: int) -> Array:
	var d := {1: [1.0, 3, 1, 3], 2: [0.5, 2, 0, 2], 4: [0.25, 1, 0, 1], 8: [0.12, 0, 0, 1]}
	var m := {1: [1.0, 12, 6, 10], 2: [0.5, 7, 3, 6], 4: [0.25, 4, 1, 4], 8: [0.12, 2, 0, 2], 16: [0.06, 1, 0, 1]}
	var q: Array = (d if k == "D" else m).get(place, [0.0, 0, 0, 0])
	var lv := int(player().get("level"))
	return [int(lv * lv * float(CUPS[k]["gold"]) * float(q[0])) + lv * 10, q[1], q[2], q[3]]

func _prize(k: String, c: Dictionary) -> void:
	var z := prize_of(k, int(c["place"]))
	var got := _give(int(z[0]), {"ruby": int(z[1]), "opal": int(z[2]), "revive_scroll": int(z[3])})
	if k == "M" and int(c["place"]) == 1:
		var it: Dictionary = main.get("rift").call("_gear", int(player().get("level")))
		if not it.is_empty():
			if Bridge.bag_fits(it["id"], "GEAR"):
				Bridge.report_event({"take": it["id"]})
				main.call("_gear_local", it)
				main.set("_sync_t", 1.5)
			else:
				Bridge.loot_add(it["id"], "GEAR")
			got.append(str(it["name"]))
	c["got"] = " · ".join(got)
	var log: Array = Bridge.state.get("cups", [])
	log.push_front({"k": k, "key": c["key"], "place": int(c["place"])})
	Bridge.state["cups"] = log.slice(0, 12)

func _give(g: int, goods: Dictionary) -> Array:
	var got := ["%s Gold" % hud().call("_fmt_num", g)]
	main.set("gold", int(main.get("gold")) + g)
	Bridge.report_event({"gold": g})
	for id in goods:
		if int(goods[id]) > 0 and Bridge.bag_add(id, int(goods[id])):
			got.append("%s ×%d" % [Bridge.item_name(id), int(goods[id])])
	for x in got:
		hud().feed("🎁 " + x)
	return got

## Duel lepas, tim, dan perang guild: hadiah kecil, lima kali sehari.
func _reward(w: bool) -> void:
	var d := cup_key("D")
	var st = Bridge.state.get("duel_day")
	if not (st is Dictionary) or str(st.get("d", "")) != d:
		st = {"d": d, "n": 0}
	if not w:
		_res = Bridge.t("Tidak ada yang hilang. Coba lagi.")
		return
	if int(st["n"]) >= 5:
		_res = Bridge.t("Hadiah duel hari ini sudah habis (5 kali)")
		return
	st["n"] = int(st["n"]) + 1
	Bridge.state["duel_day"] = st
	var lv := int(player().get("level"))
	var k: float = {"solo": 5.0, "team": 9.0, "war": 22.0}[mode] * (1.0 + 0.04 * maxi(0, int(DIFF[pick_diff][0])) if mode != "war" else 1.0)
	_res = " · ".join(_give(int(lv * lv * k) + 50, {"ruby": 1} if mode == "war" else {}))
	Bridge.save_state()

# ---------------------------------------------------------------- perang guild

func lane_len(k: String) -> float:
	return War.lane_len(k)

## Jalur dilihat dari tim: t 0 = markas sendiri.
func lane_at(k: String, team: int, u: float, side: float) -> Vector2:
	return War.lane_at(k, u if team == 0 else 1.0 - u, side)

func lane_near(k: String, team: int, p: Vector3, from: float) -> float:
	var best := INF
	var out := from
	for i in range(-8, 9):
		var u := clampf(from + i * 0.02, 0.0, 1.0)
		var q := lane_at(k, team, u, 0.0)
		var d := Vector2(p.x - q.x, p.z - q.y).length()
		if d < best:
			best = d
			out = u
	return out

## Kolam pemulih di belakang markas; juga tempat bangkit.
func nest(team: int) -> Vector3:
	var c: Vector2 = War.BASE * (1.0 if team == 0 else -1.0)
	c += c.normalized() * 9.0
	return Vector3(c.x, 0, c.y)

func _war(r: RandomNumberGenerator, lv: int) -> void:
	_opp = {"n": GUILDS[r.randi() % GUILDS.size()]}
	waves = 1.0
	var pl := player()
	var mhp := float(pl.get("max_hp"))
	var patk := float(pl.get("atk"))
	for team in 2:
		var sg := 1.0 if team == 0 else -1.0
		for k in War.TOWERS:
			for i in 3:
				var q: Vector2 = lane_at(k, team, War.TOWERS[k][i], 4.3 * (1.0 if k != "bot" else -1.0) * sg)
				_add({"id": "duel", "mgr": self, "duel": true, "sid": "duel", "name": Bridge.t("Menara"), "level": lv, "team": team, "role": "TOWER", "boss": 0, "lane": k, "order": i,
					"hp": int(patk * 2.1 * (20.0 + 6.0 * (2 - i))), "atk": 1, "def": int(patk * 0.2)}, Vector3(q.x, 0, q.y))
		var b: Vector2 = War.BASE * sg
		_add({"id": "duel", "mgr": self, "duel": true, "sid": "duel", "name": Bridge.t("Inti Markas"), "level": lv, "team": team, "role": "CORE", "boss": 0, "hp": int(patk * 2.1 * 45.0), "atk": 1, "def": int(patk * 0.2)}, Vector3(b.x, 0, b.y))
		# sepuluh pahlawan: 3 atas, 4 tengah, 3 bawah; tempat pemain di jalur pilihannya dikosongkan
		var plan := ["top", "top", "top", "mid", "mid", "mid", "mid", "bot", "bot", "bot"]
		if team == 0:
			plan.erase(my_lane)
		for i in plan.size():
			var e := _rand_one(r, lv + r.randi_range(-3, 3))
			e["c"] = CLS[(i + team * 2) % CLS.size()]
			e["p"] = r.randf_range(0.92, 1.06)
			var at := nest(team) + Vector3(r.randf_range(-3, 3), 0, r.randf_range(-3, 3))
			var f := _add(_stats(e, team, 11.0, {"war": true, "lane": plan[i], "speed": 5.4}), at)
			f.set("yaw", 2.36 if team == 0 else -0.79)
			# sesama NPC saling pukul tanpa block dan menghindar: pukulannya disetarakan
			f.set("atk", int(patk * 0.62 * float(e["p"])))
			f.set("max_hp", int(mhp * 0.9) if mhp * 0.9 > patk * 8.0 else int(patk * 14.0))
			f.set("hp", f.get("max_hp"))

## Menara hanya bisa diserang berurutan dari luar; inti terbuka setelah satu jalur bersih.
func shielded(f: Node3D) -> bool:
	var tm := int(f.get("team"))
	var l: Array = reds if tm == 1 else mates
	if f.get("role") == "CORE":
		for k in War.TOWERS:
			if not l.any(func(x: Node3D) -> bool: return x.get("role") == "TOWER" and x.get("lane") == k and x.get("alive")):
				return false
		return true
	return l.any(func(x: Node3D) -> bool: return x.get("role") == "TOWER" and x.get("lane") == f.get("lane") and x.get("alive") and int(x.get("order")) > int(f.get("order")))

## Ada prajurit kecil tim ini di dekat menara (menara menembaknya lebih dulu)?
func covered(tw: Node3D, team: int) -> bool:
	var n := 0
	for f in _foes[1 - team]:
		if Vector2(f.position.x - tw.position.x, f.position.z - tw.position.z).length() < TOWER_R:
			if f.get("role") == "MINION":
				return true
			n += 1
	return n >= 3

func _towers(team: int) -> int:
	var n := 0
	for f in (mates if team == 0 else reds):
		if f.get("role") == "TOWER" and f.get("alive"):
			n += 1
	return n

func _war_step(delta: float) -> void:
	waves -= delta
	if waves <= 0.0:
		waves = 28.0
		_wave()
	# pulih di markas sendiri, terluka di markas lawan; bangkit setelah menunggu
	for team in 2:
		var c := nest(team)
		for f in (mates if team == 0 else reds):
			if f.get("role") != "HERO":
				continue
			if not f.get("alive"):
				f.set("back_t", float(f.get("back_t")) - delta)
				if float(f.get("back_t")) <= 0.0:
					f.call("respawn", c + Vector3(randf_range(-3, 3), 0, randf_range(-3, 3)))
			elif (f.position as Vector3).distance_to(c) < 9.0:
				f.set("hp", mini(int(f.get("max_hp")), int(f.get("hp")) + int(float(f.get("max_hp")) * 0.22 * delta) + 1))
	var pl := player()
	if pl.get("alive"):
		if pl.position.distance_to(nest(0)) < 9.0:
			pl.set("hp", mini(int(pl.get("max_hp")), int(pl.get("hp")) + int(float(pl.get("max_hp")) * 0.18 * delta) + 1))
			pl.set("mp", mini(int(pl.get("max_mp")), int(pl.get("mp")) + int(float(pl.get("max_mp")) * 0.18 * delta) + 1))
		elif pl.position.distance_to(nest(1)) < 9.0:
			_burn -= delta
			if _burn <= 0.0:
				_burn = 0.5
				pl.call("hurt", int(float(pl.get("max_hp")) * 0.12), nest(1))

var _burn := 0.0

func _wave() -> void:
	var patk := float(player().get("atk"))
	for team in 2:
		# sisa gelombang lama yang sudah tumbang dibuang
		var l: Array = mates if team == 0 else reds
		for f in l.duplicate():
			if f.get("role") == "MINION" and not f.get("alive") and float(f.get("dead_t")) > 2.5:
				l.erase(f)
				main.get("monsters").erase(f)
				f.queue_free()
		for k in War.LANES:
			for i in 3:
				var q := lane_at(k, team, 0.06 + i * 0.008, (i - 1) * 1.1)
				var f := _add({"id": "duel", "mgr": self, "duel": true, "sid": "duel", "name": Bridge.t("Prajurit"), "level": int(player().get("level")), "team": team, "role": "MINION", "boss": 0, "lane": k,
					"hp": int(patk * 4.2), "atk": int(patk * 0.5 + float(main.get("p_def")) * 0.3), "def": int(patk * 0.1)}, Vector3(q.x, 0, q.y))
				f.set("lane_t", 0.06)

# ---------------------------------------------------------------- HUD dan panel

func draw_top(h: Control, s: Vector2) -> void:
	if phase == "load":
		return
	var c := Vector2(s.x * 0.5 - 160.0, 104.0)
	if mode != "war":
		c.y = 112.0
	var r := Rect2(c.x - 170, c.y - 24, 340, 48)
	h.call("_round", h, r, Color(0.03, 0.05, 0.10, 0.72), Color(1, 1, 1, 0.14), 10, 1)
	var bl: Color = Fighter.TEAM_COL[0]
	var rd: Color = Fighter.TEAM_COL[1]
	var mm := maxi(0, int(ceil(clock_t)))
	h.call("_txt", Vector2(r.position.x, c.y + 8), "%d:%02d" % [mm / 60, mm % 60], 22, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, r.size.x)
	if mode == "war":
		h.call("_txt", Vector2(r.position.x + 14, c.y + 1), str(score[0]), 24, bl)
		h.call("_txt", Vector2(r.position.x + 14, c.y + 19), Bridge.t("Menara") + " %d" % _towers(0), 12, Color(1, 1, 1, 0.8))
		h.call("_txt", Vector2(r.position.x, c.y + 1), str(score[1]), 24, rd, HORIZONTAL_ALIGNMENT_RIGHT, r.size.x - 14)
		h.call("_txt", Vector2(r.position.x, c.y + 19), Bridge.t("Menara") + " %d" % _towers(1), 12, Color(1, 1, 1, 0.8), HORIZONTAL_ALIGNMENT_RIGHT, r.size.x - 14)
	else:
		for side in 2:
			var k := _sum(mates, true) if side == 0 else _sum(reds)
			var w := 118.0
			var x := r.position.x + 10 if side == 0 else r.end.x - 10 - w
			h.draw_rect(Rect2(x, c.y + 2, w, 9), Color(0, 0, 0, 0.6))
			h.draw_rect(Rect2(x if side == 0 else x + w * (1.0 - k), c.y + 2, w * k, 9), bl if side == 0 else rd)
			var up := 0
			for f in _foes[1 - side]:
				up += 1
			h.call("_txt", Vector2(x, c.y - 6), Bridge.t("Timmu" if mode == "team" else "Kamu") + (" %d" % up if mode == "team" else "") if side == 0 else Bridge.t("Lawan") + (" %d" % up if mode == "team" else ""), 13, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_LEFT if side == 0 else HORIZONTAL_ALIGNMENT_RIGHT, w)
	if phase == "ready":
		var n := int(ceil(t - 0.5))
		if n > 0:
			h.call("_txt", Vector2(0, s.y * 0.56), str(n), 92, Color(1.0, 0.86, 0.45), HORIZONTAL_ALIGNMENT_CENTER, s.x)

func _btn(h: Control, r: Rect2, label: String, on_: bool, act: Callable) -> void:
	h.call("_pill", r, label, on_)
	_hits.append([r, act])

func draw(h: Control, r: Rect2) -> void:
	_hits.clear()
	h.call("_txt", r.position + Vector2(20, 36), "COLOSSEUM", 24, h.GOLD)
	h.call("_txt", r.position + Vector2(200, 35), Bridge.t("Lawan dan peserta lain adalah NPC sampai server online tersedia."), 13, Color(1, 1, 1, 0.6))
	var y := r.position.y + 58.0
	for q in TABS:
		_btn(h, Rect2(r.position.x + 16, y, 236, 46), Bridge.t(q[1]), tab == q[0], func() -> void: tab = q[0])
		y += 54.0
	# gelar dan riwayat
	y += 10.0
	var ti := title()
	if ti != "":
		h.call("_txt", Vector2(r.position.x + 20, y + 14), Bridge.t("Gelarmu sekarang"), 13, Color(1, 1, 1, 0.65))
		h.call("_txt", Vector2(r.position.x + 20, y + 36), Bridge.t(ti), 14, h.GOLD, HORIZONTAL_ALIGNMENT_LEFT, 230)
		y += 52.0
	var log: Array = Bridge.state.get("cups", [])
	if not log.is_empty():
		h.call("_txt", Vector2(r.position.x + 20, y + 14), Bridge.t("Hasil turnamenmu"), 13, Color(1, 1, 1, 0.65))
		for i in mini(log.size(), 6):
			if y + 54 + i * 21 > r.end.y - 10:
				break
			h.call("_txt", Vector2(r.position.x + 20, y + 36 + i * 21), "%s · %s" % [log[i]["key"], Bridge.t(place_name(int(log[i]["place"])))], 14, h.GOLD if int(log[i]["place"]) == 1 else Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_LEFT, 230)
	var b := Rect2(r.position.x + 268, r.position.y + 58, r.size.x - 284, r.size.y - 74)
	h.call("_round", h, b, Color(0.05, 0.08, 0.14, 0.55), Color(1, 1, 1, 0.08), 12, 1)
	match tab:
		"solo": _draw_solo(h, b)
		"team": _draw_team(h, b)
		"D", "M": _draw_cup(h, b, tab)
		"war": _draw_war(h, b)

func title() -> String:
	var q = Bridge.state.get("title")
	if q is Dictionary and float(q.get("until", 0)) > Time.get_unix_time_from_system():
		return str(q["t"])
	return ""

func _diff_row(h: Control, b: Rect2, y: float) -> void:
	h.call("_txt", Vector2(b.position.x + 20, y), Bridge.t("Kekuatan lawan"), 15, Color(1, 1, 1, 0.8))
	var w := (b.size.x - 40 - 3 * 10) / 4.0
	for i in DIFF.size():
		var lv := clampi(int(player().get("level")) + int(DIFF[i][0]), 1, 200)
		_btn(h, Rect2(b.position.x + 20 + i * (w + 10), y + 12, w, 46), "%s · LV %d" % [Bridge.t(DIFF[i][1]), lv], pick_diff == i, func() -> void: pick_diff = i)

func _go(h: Control, b: Rect2, label: String, m: String) -> void:
	_btn(h, Rect2(b.end.x - 300, b.end.y - 68, 280, 52), label, true, func() -> void: start(m))

func _draw_solo(h: Control, b: Rect2) -> void:
	h.call("_txt", b.position + Vector2(20, 34), Bridge.t("Satu lawan satu di pasir arena, paling lama 3 menit."), 16, Color(1, 1, 1))
	h.call("_txt", b.position + Vector2(20, 74), Bridge.t("Class lawan"), 15, Color(1, 1, 1, 0.8))
	var w := (b.size.x - 40 - 6 * 8) / 7.0
	for i in 7:
		var c: String = "" if i == 0 else CLS[i - 1]
		var r := Rect2(b.position.x + 20 + i * (w + 8), b.position.y + 86, w, 118)
		h.call("_card", r, pick_cls == c)
		_hits.append([r, func() -> void: pick_cls = c])
		var ic: Texture2D = h.call("_icon", "atk_" + c.to_lower()) if c != "" else h.call("_icon", "hm_social")
		if ic:
			h.draw_texture_rect(ic, Rect2(r.position + Vector2(w * 0.5 - 32, 12), Vector2(64, 64)), false)
		h.call("_txt", Vector2(r.position.x, r.end.y - 14), Bridge.t("Acak") if c == "" else CLS_NAME[c], 14, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_CENTER, w)
	_diff_row(h, b, b.position.y + 242)
	_notes(h, b, b.position.y + 336, ["Kalah tidak mengurangi EXP, Gold, atau barang.", "Potion tidak bisa dipakai. HP dan MP penuh saat mulai.", "Bila waktu habis, sisa HP terbanyak yang menang."])
	h.call("_txt", Vector2(b.position.x + 20, b.end.y - 36), Bridge.t("Hadiah duel hari ini: %d dari 5") % _used(), 14, h.GOLD)
	_go(h, b, Bridge.t("MULAI DUEL"), "solo")

func _used() -> int:
	var st = Bridge.state.get("duel_day")
	return int(st["n"]) if st is Dictionary and str(st.get("d", "")) == cup_key("D") else 0

func _notes(h: Control, b: Rect2, y: float, l: Array) -> void:
	for i in l.size():
		h.draw_circle(Vector2(b.position.x + 26, y + i * 27 - 5), 3.0, h.GOLD)
		h.call("_txt", Vector2(b.position.x + 40, y + i * 27), Bridge.t(l[i]), 15, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_LEFT, b.size.x - 60)

func _draw_team(h: Control, b: Rect2) -> void:
	h.call("_txt", b.position + Vector2(20, 34), Bridge.t("Empat lawan empat. Tim yang masih berdiri menang."), 16, Color(1, 1, 1))
	var party: Array = main.get("party")
	var w := (b.size.x - 40 - 3 * 12) / 4.0
	for i in 4:
		var r := Rect2(b.position.x + 20 + i * (w + 12), b.position.y + 56, w, 92)
		h.call("_card", r, i == 0)
		var nm := str(player().get("display"))
		var sub := "LV %d · %s" % [int(player().get("level")), Bridge.job_name(player(), false)]
		if i > 0:
			if i - 1 < party.size() and party[i - 1] is Dictionary:
				nm = str(party[i - 1].get("name", ""))
				sub = Bridge.t("Teman party") + " · " + Bridge.t(str(party[i - 1].get("role", "")))
			else:
				nm = Bridge.t("Petarung bantuan")
				sub = Bridge.t("dipilihkan Colosseum")
		h.call("_txt", Vector2(r.position.x + 12, r.position.y + 40), nm, 17, Color(1, 1, 1), HORIZONTAL_ALIGNMENT_LEFT, w - 24)
		h.call("_txt", Vector2(r.position.x + 12, r.position.y + 66), sub, 13, Color(0.75, 0.9, 1.0), HORIZONTAL_ALIGNMENT_LEFT, w - 24)
	_diff_row(h, b, b.position.y + 190)
	_notes(h, b, b.position.y + 286, ["Teman yang kamu sewa di Kedai Petualang ikut bertanding.", "Kalau kamu tumbang, tim melanjutkan tanpa kamu.", "Kalah tidak mengurangi EXP, Gold, atau barang.", "Potion tidak bisa dipakai. HP dan MP penuh saat mulai."])
	h.call("_txt", Vector2(b.position.x + 20, b.end.y - 36), Bridge.t("Hadiah duel hari ini: %d dari 5") % _used(), 14, h.GOLD)
	_go(h, b, Bridge.t("MULAI 4 LAWAN 4"), "team")

func _draw_war(h: Control, b: Rect2) -> void:
	h.call("_txt", b.position + Vector2(20, 34), Bridge.t("Dua guild, tiga jalur, satu inti markas untuk dihancurkan."), 16, Color(1, 1, 1))
	# peta kecil tiga jalur
	var m := Rect2(b.position.x + 20, b.position.y + 54, 300, 300)
	h.call("_round", h, m, Color(0.13, 0.22, 0.12), Color(1, 1, 1, 0.25), 8, 1)
	var at := func(p: Vector2) -> Vector2: return m.get_center() + p / War.HALF * 142.0
	h.draw_line(at.call(Vector2(-60, -60)), at.call(Vector2(60, 60)), Color(0.16, 0.45, 0.50), 20.0, true)
	for k in War.LANES:
		var pts := PackedVector2Array()
		for p in War.LANES[k]:
			pts.append(at.call(p))
		h.draw_polyline(pts, Color(0.72, 0.64, 0.46) if k == my_lane else Color(0.48, 0.45, 0.36), 11.0 if k == my_lane else 8.0, true)
	for team in 2:
		var tc: Color = Fighter.TEAM_COL[team]
		for k in War.TOWERS:
			for u in War.TOWERS[k]:
				var q: Vector2 = at.call(lane_at(k, team, u, 0.0))
				h.draw_arc(q, 20.0, 0, TAU, 28, Color(tc, 0.35), 1.2, true)
				h.draw_circle(q, 5.5, Color(0, 0, 0, 0.8))
				h.draw_circle(q, 4.0, tc)
		var c: Vector2 = at.call(War.BASE * (1.0 if team == 0 else -1.0))
		h.draw_circle(c, 15.0, Color(tc, 0.35))
		h.draw_circle(c, 7.0, tc)
	h.call("_txt", Vector2(m.position.x, m.end.y + 22), my_guild(), 14, Fighter.TEAM_COL[0].lightened(0.3), HORIZONTAL_ALIGNMENT_LEFT, 300)
	var x := m.end.x + 24
	var box := Rect2(x - 20, b.position.y, b.end.x - x + 20, b.size.y)
	h.call("_txt", Vector2(x, b.position.y + 76), Bridge.t("Jalurmu"), 15, Color(1, 1, 1, 0.8))
	var i := 0
	var w := (b.end.x - x - 20 - 20) / 3.0
	for k in [["top", "Atas"], ["mid", "Tengah"], ["bot", "Bawah"]]:
		_btn(h, Rect2(x + i * (w + 10), b.position.y + 88, w, 44), Bridge.t(k[1]), my_lane == k[0], func() -> void: my_lane = k[0])
		i += 1
	_notes(h, box, b.position.y + 172, ["10 pemain tiap guild, lama paling banyak 12 menit.", "Garis samar di tanah = batas tembak menara.", "Masuk bersama prajurit kecil: mereka ditembak lebih dulu.", "Menara dihancurkan dari luar ke dalam.", "Satu jalur bersih membuka inti markas.", "HP pulih di lingkaran markas. Bangkit lagi setelah menunggu."])
	_go(h, b, Bridge.t("MULAI PERANG"), "war")

func _draw_cup(h: Control, b: Rect2, k: String) -> void:
	var c := cup(k)
	var n := int(CUPS[k]["n"])
	if c.is_empty():
		h.call("_txt", b.position + Vector2(20, 34), Bridge.t("%d peserta, sistem gugur sampai final. Juara memegang gelar:") % n, 16, Color(1, 1, 1))
		h.call("_txt", b.position + Vector2(20, 70), Bridge.t(str(CUPS[k]["title"])), 26, h.GOLD)
		h.call("_txt", b.position + Vector2(20, 96), Bridge.t("Gelar tampil di atas namamu selama 1 hari") if k == "D" else Bridge.t("Gelar tampil di atas namamu selama 31 hari"), 14, Color(1, 1, 1, 0.7))
		h.call("_txt", b.position + Vector2(20, 140), Bridge.t("Hadiah"), 15, Color(1, 1, 1, 0.8))
		var y := b.position.y + 152.0
		for p in ([1, 2, 4, 8] if k == "D" else [1, 2, 4, 8, 16]):
			var z := prize_of(k, p)
			var r := Rect2(b.position.x + 20, y, b.size.x - 40, 44)
			h.call("_round", h, r, Color(1.0, 0.8, 0.35, 0.13 if p == 1 else 0.05), Color(1, 1, 1, 0.10), 8, 1)
			h.call("_txt", r.position + Vector2(14, 28), Bridge.t(place_name(p)), 16, h.GOLD if p == 1 else Color(1, 1, 1))
			var l := ["%s Gold" % h.call("_fmt_num", int(z[0]))]
			for g in [["ruby", z[1]], ["opal", z[2]], ["revive_scroll", z[3]]]:
				if int(g[1]) > 0:
					l.append("%s ×%d" % [Bridge.item_name(g[0]), int(g[1])])
			if k == "M" and p == 1:
				l.append(Bridge.t("1 perlengkapan langka"))
			h.call("_txt", r.position + Vector2(190, 28), " · ".join(l), 14, Color(1, 1, 1, 0.9), HORIZONTAL_ALIGNMENT_LEFT, r.size.x - 200)
			y += 50.0
		h.call("_txt", Vector2(b.position.x + 20, b.end.y - 52), Bridge.t("Satu pendaftaran per hari") if k == "D" else Bridge.t("Satu pendaftaran per bulan"), 14, Color(1, 1, 1, 0.7))
		h.call("_txt", Vector2(b.position.x + 20, b.end.y - 30), Bridge.t("Biaya") + " %s Gold" % h.call("_fmt_num", fee(k)), 15, h.GOLD)
		_btn(h, Rect2(b.end.x - 300, b.end.y - 68, 280, 52), Bridge.t("DAFTAR"), true, func() -> void: join(k))
		return
	_bracket(h, Rect2(b.position.x + 12, b.position.y + 44, b.size.x - 24, b.size.y - 124), c)
	var r0 := int(c["r"])
	h.call("_txt", b.position + Vector2(20, 30), Bridge.t(str(CUPS[k]["name"])) + " · " + str(c["key"]), 16, Color(1, 1, 1))
	if bool(c["out"]):
		var ch: Dictionary = c["l"][int((c["w"] as Array).back()[0])]
		h.call("_txt", Vector2(b.position.x + 20, b.end.y - 46), Bridge.t("Juara") + ": " + _tag(ch), 17, h.GOLD)
		h.call("_txt", Vector2(b.position.x + 20, b.end.y - 20), "%s: %s · %s" % [Bridge.t("Hasilmu"), Bridge.t(place_name(int(c["place"]))), str(c.get("got", ""))], 14, Color(1, 1, 1, 0.85), HORIZONTAL_ALIGNMENT_LEFT, b.size.x - 40)
	else:
		var o: Dictionary = c["l"][opponent(c)]
		h.call("_txt", Vector2(b.position.x + 20, b.end.y - 46), "%s · %s" % [Bridge.t(round_name(k, r0)), Bridge.t("lawanmu")], 14, Color(1, 1, 1, 0.75))
		h.call("_txt", Vector2(b.position.x + 20, b.end.y - 20), _tag(o), 18, Fighter.TEAM_COL[1].lightened(0.35))
		_btn(h, Rect2(b.end.x - 300, b.end.y - 62, 280, 50), Bridge.t("MASUK ARENA"), true, func() -> void: start(k))

## Bagan gugur dua sisi, final di tengah. Turnamen 64 menampilkan separuh bagan yang berisi pemain pada babak pertama.
func _bracket(h: Control, b: Rect2, c: Dictionary) -> void:
	var ws: Array = c["w"]
	var first := 0
	if (ws[0] as Array).size() > 32 and ws.size() > 1:
		first = 1
	var base: Array = ws[first]
	if base.size() > 32:
		var half := 0 if base.find(int(c["me"])) < 32 and base.find(float(c["me"])) < 32 else 32
		base = base.slice(half, half + 32)
		ws = [base]
		first = 0
	var cols := int(round(log(base.size()) / log(2.0)))          # 5 kolom untuk 32
	var cw := b.size.x / (cols * 2.0 + 0.6)
	var me := int(c["me"])
	var pos := {}
	for lv in cols + 1:
		var cnt := base.size() >> lv
		for i in cnt:
			var side := 0 if i < cnt / 2 or cnt == 1 else 1
			var per := maxi(cnt / 2, 1)
			var k := i if side == 0 else i - per
			var x := b.position.x + lv * cw if side == 0 else b.end.x - (lv + 1) * cw
			if cnt == 1:
				x = b.get_center().x - cw * 0.65
			var y := b.position.y + (k + 0.5) * b.size.y / per
			if cnt == 1:
				y = b.get_center().y - b.size.y * 0.20
			pos[[lv, i]] = Vector2(x, y)
	for lv in cols:
		for i in base.size() >> lv:
			var p: Vector2 = pos[[lv, i]]
			var q: Vector2 = pos[[lv + 1, i / 2]]
			var left: bool = i < (base.size() >> lv) / 2
			var lit: bool = ws.size() > first + lv + 1 and i / 2 < (ws[first + lv + 1] as Array).size() and int(ws[first + lv + 1][i / 2]) == int(ws[first + lv][i])
			var mine: bool = lit and int(ws[first + lv][i]) == me
			var col := Color(1.0, 0.82, 0.35, 0.95) if mine else (Color(0.65, 0.80, 1.0, 0.55) if lit else Color(1, 1, 1, 0.14))
			var a := p + Vector2(cw * 0.93 if left else 0.0, 0)
			if lv == cols - 1:
				h.draw_line(a, Vector2(b.get_center().x, a.y), col, 1.6)
				continue
			var mx := a.x + (cw * 0.035 if left else -cw * 0.035)
			h.draw_polyline(PackedVector2Array([a, Vector2(mx, a.y), Vector2(mx, q.y), Vector2(q.x + (0.0 if left else cw * 0.93), q.y)]), col, 1.6 if lit else 1.0)
	for lv in cols + 1:
		if ws.size() <= first + lv:
			break
		var al: Array = ws[first + lv]
		for i in al.size():
			if not pos.has([lv, i]):
				continue
			var e: Dictionary = c["l"][int(al[i])]
			var p: Vector2 = pos[[lv, i]]
			var hh := clampf(b.size.y / maxf((base.size() >> lv) / 2.0, 1.0) - 4.0, 13.0, 30.0)
			var champ := lv == cols
			var r := Rect2(p.x, p.y - hh * 0.5, cw * (0.93 if not champ else 1.3), hh if not champ else 34.0)
			var mine := int(al[i]) == me
			h.call("_round", h, r, Color(0.90, 0.68, 0.22, 0.95) if mine or champ else Color(0.10, 0.15, 0.25, 0.92), Color(1, 1, 1, 0.16), 4, 1)
			var fs := int(clampf(hh * 0.62, 10.0, 14.0))
			var fo: Font = h.get("_font")
			var nm := str(e["n"])
			if not champ and not mine and nm.contains(" "):
				nm = nm.get_slice(" ", 0) + " " + nm.get_slice(" ", 1).left(1) + "."
			while fs > 8 and fo.get_string_size(nm, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x > r.size.x - 8:
				fs -= 1
			h.draw_string(fo, Vector2(r.position.x + 4, r.get_center().y + fs * 0.36), nm, HORIZONTAL_ALIGNMENT_CENTER, r.size.x - 8, fs, Color(0.10, 0.06, 0.0) if mine or champ else Color(1, 1, 1, 0.92))

func press(p: Vector2) -> void:
	for q in _hits:
		if (q[0] as Rect2).has_point(p):
			Snd.play("ui_tap", null, -8.0)
			(q[1] as Callable).call()
			return
