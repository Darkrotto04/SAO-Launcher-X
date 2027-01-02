extends Node
## Semua suara dunia 3D: musik latar per area, suasana, efek serangan dan skill, suara karakter, auman monster.
## Berkas dari tools/make_music.py dan tools/make_sfx.py. Fungsi statis aman dipanggil dari mana saja;
## tanpa simpul ini (pratinjau, potret) semuanya diam.

const DIR := "res://audio/"
const BGM := {
	"TOWN": "kota", "PORT": "samudra", "SYLVARIA": "desa", "FORTRESS": "bara", "URBUS": "kerajaan", "ARCHOS": "kerajaan", "TIDEWATER": "kerajaan", "DAHA": "kerajaan", "TAMBORA": "bara", "SARANJANA": "kerajaan",
	"PLAINS": "padang", "PASTURE": "padang", "GLADE": "padang", "SUNDIAL": "padang", "RUINS": "rimba", "HIVE": "rimba", "VALLEY": "padang",
	"MINES": "bara", "LAIR": "bara", "MESA": "bara", "CANYON": "bara", "GORGE": "bara", "ASHLAND": "bara", "SULFUR": "bara", "BURIED": "bara", "LAVA": "bara", "TEMPLES": "bara", "CALDERA": "bara", "SANDS": "bara",
	"REEF": "samudra", "LAGOON": "samudra", "WRECK": "samudra", "PEARL": "samudra", "STORM": "samudra"}
const AMB := {
	"PORT": "laut", "TIDEWATER": "laut", "REEF": "laut", "LAGOON": "laut", "WRECK": "laut", "PEARL": "laut", "MINANGA": "laut", "KOTAKAPUR": "laut", "MUARAJAMBI": "laut", "STORM": "hujan",
	"LAKE": "hutan", "WOODS": "hutan", "HIVE": "hutan", "SYLVARIA": "hutan", "MARSH": "hutan", "FALLS": "hutan", "HOLLOW": "hutan", "ELFWOOD": "hutan", "MANGROVE": "hutan", "KAMANDANU": "hutan",
	"MINES": "gersang", "RUINS": "gersang", "MESA": "gersang", "CANYON": "gersang", "GORGE": "gersang", "MOOR": "gersang", "FROST": "gersang", "SANDS": "gersang", "CLOCKS": "gersang", "GEARWOOD": "gersang", "LIBRARY": "gersang", "TEMPLES": "gersang", "BURIED": "gersang",
	"LAIR": "bara", "ASHLAND": "bara", "SULFUR": "bara", "LAVA": "bara", "CALDERA": "bara", "TAMBORA": "bara"}
## keluarga suara tiap jenis monster
const FAMILY := {
	"boar": "beast", "wolf": "beast", "bull": "beast", "lizard": "beast", "komodo": "beast", "treant": "plant", "slime": "plant", "toad": "plant", "nepenthes": "plant",
	"hornet": "insect", "scorpion": "insect", "spider": "insect", "wisp": "ghost", "arwah": "ghost", "banaspati": "ghost", "wayang": "ghost", "lontar": "ghost",
	"kobold": "demon", "chief": "demon", "taurus": "demon", "taurus_king": "demon", "buto": "demon", "kala": "demon", "malvegar": "demon", "nerius": "plant", "dark_elf": "ghost",
	"gargoyle": "golem", "golem": "golem", "pasir": "golem", "dwarapala": "golem", "magma": "golem", "garuda": "bird",
	"crab": "sea", "jelly": "sea", "turtle": "sea", "sahagin": "sea", "serpent": "sea", "thalassa": "sea"}
const ELEM := {"fire": "fire_1", "volt": "thunder_1", "light": "holy", "ice": "ice_1", "bolt": "thunder_1", "storm": "thunder_2", "dark": "dark", "holy": "holy", "wind": "wind", "stone": "earth", "earth": "earth", "poison": "poison", "water": "water", "nature": "poison", "time": "holy", "blade": "slash_big", "sand": "earth", "web": "wind", "ghost": "dark"}
const VOL := [0.0, 0.35, 0.65, 1.0]
## jeda paling singkat (ms) antar bunyi yang sama, supaya serangan beruntun tidak bertumpuk
const GAP := {"hit": 55, "crit": 70, "swing": 90, "step_stone": 140, "step_grass": 140, "fire": 110, "thunder": 120, "earth": 160, "slash_big": 110, "ice": 110, "dark": 180, "holy": 180, "wind": 130, "water": 140, "poison": 160, "arrows": 300, "ui_tap": 40, "coin": 250, "item": 120}

static var me: Node = null

var main: Node
var _bgm: Array = []          # dua pemutar untuk silang pudar
var _cur := 0
var _bgm_name := ""
var _want := ""               # musik yang sedang dimuat
var _amb: AudioStreamPlayer
var _amb_name := ""
var _flat: Array = []
var _pool: Array = []
var _last := {}               # nama -> waktu terakhir
var _cache := {}
var _vo_at := {}              # pembicara -> waktu boleh bicara lagi
var _battle := ""
var _battle_t := 0.0
var _check := 0.0
var _panel := ""
var _step := 0.0
var _foot := 0
var _pos := Vector3.ZERO
var _air := false
var _flap := 0.0

func setup(m: Node) -> void:
	main = m
	me = self
	for n in ["Musik", "Suasana", "Efek", "Suara"]:
		if AudioServer.get_bus_index(n) < 0:
			AudioServer.add_bus()
			var i := AudioServer.bus_count - 1
			AudioServer.set_bus_name(i, n)
			AudioServer.set_bus_send(i, "Master")
	var lim := AudioEffectLimiter.new()
	if AudioServer.get_bus_effect_count(0) == 0:
		AudioServer.add_bus_effect(0, lim)
	var ef := AudioServer.get_bus_index("Efek")
	if AudioServer.get_bus_effect_count(ef) == 0:
		var rv := AudioEffectReverb.new()
		rv.room_size = 0.75
		rv.damping = 0.5
		rv.wet = 0.22
		rv.dry = 0.95
		AudioServer.add_bus_effect(ef, rv)
		AudioServer.set_bus_effect_enabled(ef, 0, false)
	for i in 2:
		var p := AudioStreamPlayer.new()
		p.bus = "Musik"
		p.volume_db = -60.0
		add_child(p)
		_bgm.append(p)
	_amb = AudioStreamPlayer.new()
	_amb.bus = "Suasana"
	add_child(_amb)
	for i in 10:
		var p := AudioStreamPlayer.new()
		p.bus = "Efek"
		add_child(p)
		_flat.append(p)
	for i in 16:
		var p := AudioStreamPlayer3D.new()
		p.bus = "Efek"
		p.unit_size = 14.0
		p.max_distance = 75.0
		p.attenuation_filter_cutoff_hz = 9000.0
		p.attenuation_filter_db = -14.0
		add_child(p)
		_pool.append(p)
	volumes()

func _exit_tree() -> void:
	if me == self:
		me = null

## Terapkan pengaturan musik, efek, dan suara karakter (0 = mati sampai 3 = keras).
func volumes() -> void:
	for e in [["Musik", "music", 0.55], ["Suasana", "sfx", 0.40], ["Efek", "sfx", 0.85], ["Suara", "voice", 0.90]]:
		var v: float = VOL[clampi(int(main.call("setting", e[1], 2)), 0, 3)] * float(e[2])
		var i := AudioServer.get_bus_index(e[0])
		AudioServer.set_bus_mute(i, v <= 0.0)
		AudioServer.set_bus_volume_db(i, linear_to_db(maxf(v, 0.001)))

func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED:
		AudioServer.set_bus_mute(0, true)
	elif what == NOTIFICATION_APPLICATION_RESUMED:
		AudioServer.set_bus_mute(0, false)

func _stream(n: String) -> AudioStream:
	if not _cache.has(n):
		var p := DIR + n + ".ogg"
		_cache[n] = load(p) if ResourceLoader.exists(p) else null
	return _cache[n]

# ---------------------------------------------------------------- efek

## Bunyikan efek [n] (tanpa "sfx_"). [at] = titik di dunia, kosong = langsung di telinga pemain.
static func play(n: String, at = null, db := 0.0, vary := 0.06, speed := 1.0) -> void:
	if me:
		me._play("sfx_" + n, n.rstrip("_0123456789"), at, db, vary, speed, "Efek")

## Salah satu dari [count] ragam: any("hit", 3) = hit_1..hit_3.
static func any(n: String, count: int, at = null, db := 0.0, speed := 1.0) -> void:
	play("%s_%d" % [n, 1 + randi() % count], at, db, 0.08, speed)

func _play(file: String, key: String, at, db: float, vary: float, speed: float, bus: String) -> bool:
	var now := Time.get_ticks_msec()
	if now - int(_last.get(key, -9999)) < int(GAP.get(key, 30)):
		return false
	if at is Vector3:
		var cam := get_viewport().get_camera_3d()
		if cam and cam.global_position.distance_to(at) > 72.0:
			return false
	var s := _stream(file)
	if s == null:
		return false
	_last[key] = now
	var p: Node = _free(_pool if at is Vector3 else _flat)
	p.stream = s
	p.bus = bus
	p.volume_db = db
	p.pitch_scale = maxf(0.3, speed * randf_range(1.0 - vary, 1.0 + vary))
	if at is Vector3:
		p.position = at
	p.play()
	return true

## Pemutar yang kosong; bila semua terpakai, yang paling lama berbunyi.
func _free(l: Array) -> Node:
	var best: Node = l[0]
	var t := -1.0
	for p in l:
		if not p.playing:
			return p
		if p.get_playback_position() > t:
			t = p.get_playback_position()
			best = p
	return best

## Ledakan atau tebasan unsur.
static func elem(el: String, at: Vector3, r := 3.0) -> void:
	var n: String = ELEM.get(el, "earth")
	if n in ["fire_1", "ice_1", "thunder_1"]:
		n = n.left(-1) + str(1 + randi() % 2)
	play(n, at, clampf((r - 3.0) * 0.8, -5.0, 5.0), 0.07, clampf(1.12 - r * 0.03, 0.78, 1.15))

## Unsur ditebak dari warna efeknya (skill pemain tidak menyimpan nama unsur).
static func tint(c: Color) -> String:
	if c.s < 0.22:
		return "holy" if c.v > 0.75 else "dark"
	var h := c.h * 360.0
	if h < 42.0 or h > 340.0:
		return "fire" if c.v > 0.55 else "dark"
	if h < 68.0:
		return "holy"
	if h < 165.0:
		return "poison" if c.s > 0.6 else "wind"
	if h < 222.0:
		return "ice"
	return "dark" if h > 262.0 else "bolt"

# ---------------------------------------------------------------- suara karakter dan monster

## Suara orang: [who] = m1..m3, f1..f3; [kind] = atk, skill, say, hurt, jump, die.
static func voice(who: String, kind: String, at = null, chance := 1.0) -> void:
	if me == null or randf() > chance:
		return
	var now := Time.get_ticks_msec()
	if now < int(me._vo_at.get(who, 0)) and kind != "die":
		return
	var n: int = {"atk": 6, "skill": 4, "say": 4, "hurt": 3, "jump": 2, "die": 1}[kind]
	# tidak mengulang seruan yang sama dua kali berturut-turut
	var i := 1 + randi() % n
	if n > 1 and i == int(me._last.get("i:" + who + kind, 0)):
		i = 1 + i % n
	me._last["i:" + who + kind] = i
	if me._play("vo_%s_%s_%d" % [who, kind, i], "vo" + who, at, 0.0, 0.03, 1.0, "Suara"):
		me._vo_at[who] = now + {"atk": 650, "skill": 1100, "say": 1500, "hurt": 700, "jump": 500, "die": 2500}[kind]

static func player_voice() -> String:
	var lk = Bridge.session.get("look", {})
	return "f1" if lk is Dictionary and str(lk.get("gender", "MALE")) == "FEMALE" else "m1"

## Suara tetap untuk anggota party atau NPC menurut namanya.
static func voice_of(id: String, female: bool) -> String:
	return ("f" if female else "m") + str(2 + absi(hash(id)) % 2)

## Suara monster [m]: roar, atk, hurt, die. Makhluk besar lebih berat, yang kecil lebih tinggi.
static func mob(m: Node3D, kind: String, chance := 1.0) -> void:
	if me == null or randf() > chance:
		return
	var st: Dictionary = m.get("stats")
	var fam: String = FAMILY.get(str(m.get("mob")), "beast")
	var rank := int(m.get("rank"))
	var h := float(m.get("height"))
	var sp := clampf(1.28 - h * 0.13, 0.62, 1.35)
	var f := "mob_%s_%s" % [fam, kind]
	if int(st.get("final", 0)) > 0 and kind in ["roar", "die"]:
		f = "mob_final_" + kind
		sp = 1.0
	if str(m.get("mob")) == "dark_elf" and rank == 0:
		voice("m3" if absi(m.get_instance_id()) % 2 == 0 else "f3", {"atk": "atk", "hurt": "hurt", "die": "die", "roar": "skill"}[kind], m.position)
		return
	var db: float = {"roar": 5.0, "atk": -3.0, "hurt": -6.0, "die": -5.0 if rank == 0 else 0.0}[kind] + rank * 2.0
	me._play(f, "%s%d" % [f, 0 if kind == "roar" else m.get_instance_id() % 3], m.position + Vector3(0, h * 0.7, 0), db, 0.06, sp, "Efek")

# ---------------------------------------------------------------- musik

func _music(n: String, fast := false) -> void:
	if n == _bgm_name or n == _want:
		return
	_want = n
	if n == "":
		_bgm_name = ""
		return
	ResourceLoader.load_threaded_request(DIR + "bgm_%s.ogg" % n)

func _poll_music(delta: float) -> void:
	if _want != "":
		var path := DIR + "bgm_%s.ogg" % _want
		match ResourceLoader.load_threaded_get_status(path):
			ResourceLoader.THREAD_LOAD_LOADED:
				var s: AudioStream = ResourceLoader.load_threaded_get(path)
				if s is AudioStreamOggVorbis:
					s.loop = true
				_cur = 1 - _cur
				var p: AudioStreamPlayer = _bgm[_cur]
				p.stream = s
				p.volume_db = -60.0
				p.play()
				_bgm_name = _want
				_want = ""
			ResourceLoader.THREAD_LOAD_FAILED, ResourceLoader.THREAD_LOAD_INVALID_RESOURCE:
				_bgm_name = _want
				_want = ""
	var sp := 0.9 if _battle == "" else 1.8
	for i in 2:
		var p: AudioStreamPlayer = _bgm[i]
		if not p.playing:
			continue
		var v := db_to_linear(p.volume_db)
		var goal := 1.0 if i == _cur and _bgm_name != "" else 0.0
		v = move_toward(v, goal, delta * sp)
		p.volume_db = linear_to_db(maxf(v, 0.001))
		if goal == 0.0 and v <= 0.002:
			p.stop()
			p.stream = null

func _ambience(n: String) -> void:
	if n == _amb_name:
		return
	_amb_name = n
	_amb.stop()
	var s := _stream("amb_" + n) if n != "" else null
	if s is AudioStreamOggVorbis:
		s.loop = true
		_amb.stream = s
		_amb.play()

## Musik yang cocok untuk tempat pemain sekarang.
func _place() -> Array:
	var id := str(main.get("area_id"))
	var w = main.get("world")
	if w == null or not is_instance_valid(w):
		return ["", ""]
	if str(w.get("kind")) in ["arena", "war"]:
		return ["boss", ""]
	if w.get("is_interior") == true:
		return ["desa", ""]
	if main.call("in_dungeon"):
		return ["labirin", "gua"]
	if w.get("town") != null:
		return [BGM.get(id, "desa"), AMB.get(id, "kota")]
	return [BGM.get(id, "rimba"), AMB.get(id, "padang")]

func _boss_near() -> String:
	var p: Node3D = main.get("player")
	if p == null or not bool(p.get("alive")):
		return ""
	var best := ""
	for m in main.get("monsters"):
		if not is_instance_valid(m) or not bool(m.get("alive")) or int(m.get("rank")) == 0 or not bool(m.get("engaged")):
			continue
		if (m as Node3D).position.distance_to(p.position) > 42.0:
			continue
		if int((m.get("stats") as Dictionary).get("final", 0)) > 0:
			return "penguasa"
		best = "boss"
	return best

func _process(delta: float) -> void:
	if main == null:
		return
	_poll_music(delta)
	_steps(delta)
	var pn := str(main.hud.get("panel"))
	if pn != _panel:
		play("ui_open" if pn != "" else "ui_close", null, -8.0, 0.0)
		_panel = pn
	_check -= delta
	if _check > 0.0:
		return
	_check = 0.35
	var pl := _place()
	var b := _boss_near()
	if b != "":
		_battle = b
		_battle_t = 7.0
	elif _battle_t > 0.0:
		_battle_t -= 0.35
		if _battle_t <= 0.0:
			_battle = ""
	_music(_battle if _battle != "" else pl[0])
	_ambience(pl[1])
	AudioServer.set_bus_effect_enabled(AudioServer.get_bus_index("Efek"), 0, str(pl[1]) == "gua")

## Langkah kaki, pendaratan, dan kepak sayap pemain.
func _steps(delta: float) -> void:
	var p: Node3D = main.get("player")
	if p == null or not bool(p.get("alive")) or bool(p.get("seated")):
		return
	var d := Vector2(p.position.x - _pos.x, p.position.z - _pos.z).length()
	_pos = p.position
	if d > 3.0:
		return
	if bool(p.get("flying")):
		_flap -= delta * (1.0 + minf(d / maxf(delta, 0.001), 20.0) * 0.05)
		if _flap <= 0.0:
			_flap = 1.0
			play("flap", null, -10.0, 0.08, 0.85)
		return
	var air := bool(p.get("airborne"))
	if _air and not air:
		play("land", null, -9.0)
	_air = air
	if air or float(p.get("dodge_t")) > 0.0:
		return
	_step += d
	var mounted: bool = p.get("mount_node") != null
	if _step >= (1.5 if mounted else 1.55):
		_step = 0.0
		_foot += 1
		var hard := _hard_floor(p.position)
		any("step_stone" if hard else "step_grass", 3, null, (-10.0 if mounted else -15.0) + (2.0 if hard else 0.0), 0.72 if mounted else 1.0)

func _hard_floor(at: Vector3) -> bool:
	var w = main.get("world")
	if w.get("is_interior") == true or main.call("in_dungeon"):
		return true
	var t = w.get("town")
	return t != null and float(t.call("paved", at.x, at.z)) > 0.4
