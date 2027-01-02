extends Node3D
## Karakter pemain: model KayKit per job, gerak dari joystick relatif kamera, kombo 3 langkah,
## skill job, dodge dengan i-frame, proyektil untuk job jarak jauh, regen di luar pertempuran.
const Snd = preload("res://scripts/sound.gd")

const Chars = preload("res://scripts/chars.gd")
const CharView = preload("res://scripts/charview.gd")
const Vroid = preload("res://scripts/vroid.gd")
const Arms = preload("res://scripts/arms.gd")

## model, sembunyikan, jarak, jeda serangan, kombo animasi, skill, warna, proyektil, kritikal
const CLASSES := {
	"KNIGHT": {
		"model": "Knight", "hide": ["1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Spike_Shield", "2H_Sword"],
		"range": 2.7, "period": 0.55, "combo": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Slice_Horizontal"],
		"skill": "2H_Melee_Attack_Spin", "skill_kind": "spin", "col": Color(0.55, 0.8, 1.0), "shot": "", "crit": 0.10,
	},
	"SWORDSMAN": {
		"model": "Knight", "hide": ["1H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Round_Shield", "Spike_Shield", "Knight_Helmet"],
		"range": 3.1, "period": 0.68, "combo": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice", "2H_Melee_Attack_Stab"],
		"skill": "2H_Melee_Attack_Spinning", "skill_kind": "spin", "col": Color(1.0, 0.75, 0.3), "shot": "", "crit": 0.12,
	},
	"ASSASSIN": {
		"model": "Rogue_Hooded", "hide": ["1H_Crossbow", "2H_Crossbow", "Throwable"],
		"range": 2.3, "period": 0.36, "combo": ["Dualwield_Melee_Attack_Chop", "Dualwield_Melee_Attack_Slice", "Dualwield_Melee_Attack_Stab"],
		"skill": "Dualwield_Melee_Attack_Stab", "skill_kind": "shadow", "col": Color(0.75, 0.4, 1.0), "shot": "", "crit": 0.25,
	},
	"ARCHER": {
		"model": "Rogue", "hide": ["Knife", "Knife_Offhand", "1H_Crossbow", "Throwable"],
		"range": 22.0, "period": 0.72, "combo": ["2H_Ranged_Shoot", "2H_Ranged_Shoot", "2H_Ranged_Shoot"],
		"skill": "2H_Ranged_Shoot", "skill_kind": "volley", "col": Color(0.6, 1.0, 0.5), "shot": "arrow", "crit": 0.15,
	},
	"MAGE": {
		"model": "Mage", "hide": ["Spellbook", "Spellbook_open", "1H_Wand"],
		"range": 20.0, "period": 0.82, "combo": ["Spellcast_Shoot", "Spellcast_Shoot", "Spellcast_Long"],
		"skill": "Spellcast_Long", "skill_kind": "meteor", "col": Color(0.45, 0.65, 1.0), "shot": "orb", "crit": 0.10,
	},
	"CLERIC": {
		"model": "Mage", "hide": ["2H_Staff", "Spellbook"],
		"range": 18.0, "period": 0.78, "combo": ["Spellcast_Shoot", "Spellcast_Shoot", "Spellcast_Shoot"],
		"skill": "Spellcast_Raise", "skill_kind": "heal", "col": Color(1.0, 0.92, 0.5), "shot": "holy", "crit": 0.08,
	},
}

const SKILL_CD := 7.0
const SKILL_MP := 18
const DODGE_CD := 1.0
const RUN := 7.2
const WALK := 3.0

var cls := "KNIGHT"
var cdata: Dictionary
var display := "Player"
var level := 1
var hp := 100
var max_hp := 100
var mp := 50
var max_mp := 50
var skill_pow := 1.0
var basic_mul := 1.0
var basic_name := ""
var _skill_t := 0.0
var _basic_t := 0.0
## 4 slot skill job/gulungan dari launcher (Dictionary atau null) + cooldown masing-masing
## Skill terpasang dibagi dalam kelompok berisi 4 slot; `slots`/`slot_cd` = kelompok yang sedang aktif.
## Cooldown disimpan per skill, jadi berpindah kelompok tidak menghapusnya.
const MAX_GROUPS := 6
var all_slots: Array = []
var group := 0
var skill_cds := {}
var slots: Array = [null, null, null, null]
var slot_cd: Array = [0.0, 0.0, 0.0, 0.0]
## buff aktif: {name, col, t, total, atk, def}
var buffs: Array = []
var potion_cd := 0.0
const POTION_CD := 3.0
var atk := 20
var defense := 5
var alive := true
var yaw := 0.0
var attack_cd := 0.0
var skill_cd := 0.0
var dodge_cd := 0.0
var iframe := 0.0
var dodge_t := 0.0
var dodge_dir := Vector3.ZERO
var dodge_spd := 16.0
var crit := 0.1          # peluang kritikal, menghindar, dan tambahan lari dari atribut (main.derive)
var evade := 0.02
var swift := 0.0
var _dodge_age := 9.0      # detik sejak dodge terakhir (ketuk 2× = tambah roll)
var _rolled := false
var jump_h := 0.0          # tinggi lompatan di atas tanah
var jump_v := 0.0
var airborne := false
var _jumps := 0            # lompatan ke berapa (maks 2)
## Gerak berputar (roll / salto): sisa waktu, lama, arah putar, tinggi poros
var _spin_t := 0.0
var _spin_len := 0.5
var _spin_dir := 1.0
## Terbang dengan tunggangan bersayap
var flying := false
var fly_h := 0.0           # tinggi di atas tanah
var fly_t := 0.0           # sisa tenaga (detik)
var fly_max := 0.0
var climb := 0.0           # -1 turun .. 1 naik (tombol ditahan)
var _landing := false
var _mount_kind := ""
const FLY_TIME := {"GRIFFIN": 25.0, "DRAGON": 40.0, "PEGASUS": 30.0, "WYVERN": 45.0}
const FLY_MAX_H := 38.0
## Jalan otomatis (ketuk peta): daftar titik tujuan berurutan.
var nav_path: Array = []
var nav_done: Callable
var _nav_stuck := 0.0
var _nav_retry := 0
var _nav_side := 0.0      # belok sementara saat jalan otomatis tertahan (rad)
var _nav_side_t := 0.0
var _sunk_t := 0.0        # lama berada di tempat yang tidak bisa diinjak (misalnya kanal)
var _chase_t := 0.0
var _chase_path: Array = []
var _nav_last := Vector3.ZERO
var combo := 0
var combo_window := 0.0
var cast_t := 0.0       # sedang menjalankan gerakan skill: serangan/skill lain menunggu
var busy := 0.0         # animasi serangan menahan gerak
var since_hurt := 99.0
var chase: Node3D = null
var moving := false
var radius := 0.45

var world: Node3D
var fx: Node3D
var main: Node
var anim: AnimationPlayer
var model: Node3D
## Tunggangan (beast.gd) di bawah pemain; null = jalan kaki.
var mount_node: Node3D = null
var mount_speed := 0.0
const BeastScript = preload("res://scripts/beast.gd")
var _pending: Array = []   # [waktu, Callable]
var _hp_acc := 0.0
var _mp_acc := 0.0

func setup(s: Dictionary, w: Node3D, f: Node3D, m: Node) -> void:
	world = w
	fx = f
	main = m
	cls = str(s.get("cls", "KNIGHT")).to_upper()
	if not CLASSES.has(cls):
		cls = "KNIGHT"
	cdata = Arms.merge(CLASSES[cls], cls, CharView.gear_look(s))
	display = str(s.get("name", "Player"))
	level = int(s.get("level", 1))
	max_hp = maxi(1, int(s.get("maxHp", 100)))
	max_mp = maxi(1, int(s.get("maxMp", 50)))
	hp = clampi(int(s.get("hp", max_hp)), 1, max_hp)
	mp = max_mp
	atk = maxi(1, int(s.get("atk", 20)))
	# LV 150: skill ×1,5 · LV 200: skill ×2 (dari launcher)
	skill_pow = maxf(1.0, float(s.get("skillMul", 1.0)))
	basic_mul = maxf(1.0, float(s.get("basicMul", 1.0)))
	basic_name = str(s.get("basicName", ""))
	var sk = s.get("skills", [])
	if sk is Array:
		load_slots(sk)
	defense = maxi(0, int(s.get("def", 5)))
	var d: Dictionary = Vroid.build(cdata, cls, s.get("look", {}))
	if d["root"]:
		model = d["root"]
		anim = d["anim"]
	else:
		# cadangan bila aset tidak ada: kapsul sederhana
		model = Node3D.new()
		var cap := MeshInstance3D.new()
		var cm := CapsuleMesh.new()
		cm.radius = 0.35
		cm.height = 1.8
		cap.mesh = cm
		cap.position.y = 0.9
		model.add_child(cap)
	add_child(model)
	if hc == null:
		hc = Hidden.new()
		get_parent().add_child(hc)
		hc.call("setup", self, m, f)
	_make_tag()
	var hid = s.get("hidden", [])
	if hid is Array:
		apply_hidden(hid)
	# lingkaran target di kaki
	var ring := MeshInstance3D.new()
	var tm := TorusMesh.new()
	tm.inner_radius = 0.55
	tm.outer_radius = 0.62
	var rm := StandardMaterial3D.new()
	rm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	rm.albedo_color = Color(0.4, 0.9, 1.0, 0.6)
	rm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	tm.material = rm
	ring.mesh = tm
	ring.scale = Vector3(1, 0.2, 1)
	ring.position.y = 0.05
	ring.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(ring)
	Chars.play_any(anim, ["Idle"])

func place_at(p: Vector3, face_yaw: float) -> void:
	airborne = false
	jump_h = 0.0
	stop_fly()
	nav_path.clear()
	position = p
	position.y = _ground(p.x, p.z)
	yaw = face_yaw
	rotation.y = yaw
	chase = null
	_pending.clear()

# ---------------------------------------------------------------------------
# Efek tebasan (Rigmatik Sword Slash VFX, CC BY 4.0, rigmatik.com): jejak di senjata + percikan saat kena
# ---------------------------------------------------------------------------
const VFX := "res://addons/rigmatik_sword_slash_vfx/"
const WEAPON_HINTS := ["Sword", "Axe", "Staff", "Wand", "Knife", "Crossbow", "Mug", "Mace", "Hammer", "Whip"]
## jejak tebasan dasar & warna per kelas
const CLASS_TRAIL := {
	"SWORDSMAN": ["sword_slash", Color(0.75, 0.9, 1.0)], "KNIGHT": ["sword_slash", Color(1.0, 0.88, 0.5)],
	"ASSASSIN": ["neon_trail", Color(0.8, 0.5, 1.0)], "CLERIC": ["arcane_trail", Color(1.0, 0.95, 0.7)],
	"MAGE": ["arcane_trail", Color(0.6, 0.7, 1.0)], "ARCHER": ["sword_slash", Color(0.7, 1.0, 0.8)],
}
var _weapon: Node3D = null
var _weapon_tip := Vector3.ZERO
var _trails := {}           # varian → node efek (sekali dibuat per senjata)
var _sparks: Array = []     # percikan aktif (maks 6)

func _find_weapon() -> Node3D:
	if _weapon and is_instance_valid(_weapon) and _weapon.is_visible_in_tree():
		return _weapon
	_weapon = null
	_trails.clear()
	if model == null:
		return null
	for n in model.find_children("*", "MeshInstance3D", true, false):
		var mi := n as MeshInstance3D
		if not mi.is_visible_in_tree() or mi.mesh == null:
			continue
		for h in WEAPON_HINTS:
			if str(mi.name).find(h) >= 0 and not str(mi.name).ends_with("_Offhand"):
				var bb := mi.mesh.get_aabb()
				# ujung senjata = ujung sumbu terpanjang
				var ax := 1
				if bb.size.x > bb.size[ax]:
					ax = 0
				if bb.size.z > bb.size[ax]:
					ax = 2
				var tip := bb.get_center()
				tip[ax] = bb.end[ax] if absf(bb.end[ax]) > absf(bb.position[ax]) else bb.position[ax]
				_weapon = mi
				_weapon_tip = tip
				return mi
	return null

## Jejak tebasan di senjata: variant = sword_slash / fire_trail / ice_trail / neon_trail / arcane_trail / blood_slash.
func slash_trail(variant: String, tint: Color, gain := 1.0) -> void:
	if not is_melee():
		return
	var w := _find_weapon()
	if w == null:
		return
	var node: Node3D = _trails.get(variant, null)
	if node == null or not is_instance_valid(node):
		var sc = load(VFX + variant + "/" + variant + ".tscn")
		if sc == null:
			return
		node = sc.instantiate()
		node.set("autoplay", false)
		w.add_child(node)
		var obje := node.get_node_or_null("Obje") as Node3D
		if obje:
			obje.position = Vector3.ZERO
			var uc := obje.get_node_or_null("Uc") as Node3D
			if uc:
				uc.position = _weapon_tip
		_trails[variant] = node
	if node.has_method("set_look") and node.get_meta("tint", Color(0, 0, 0, 0)) != tint:
		node.call("set_look", tint, gain, 1.0)
		node.set_meta("tint", tint)
	node.call("play")

## Percikan saat serangan mengenai sasaran.
func hit_spark(at: Vector3, tint: Color) -> void:
	for sp in _sparks.duplicate():
		if not is_instance_valid(sp):
			_sparks.erase(sp)
	if _sparks.size() >= 6:
		return
	var sc = load(VFX + "spark/spark.tscn")
	if sc == null:
		return
	var n: Node3D = sc.instantiate()
	n.set("autoplay", false)
	get_parent().add_child(n)
	n.global_position = at
	if n.has_method("set_look"):
		n.call("set_look", tint, 1.2, 1.0)
	n.call("play")
	_sparks.append(n)
	get_tree().create_timer(1.5).timeout.connect(func():
		if is_instance_valid(n):
			n.queue_free())

## Varian jejak dari warna skill (merah = api, biru = es, ungu = arcane, hijau/cyan = neon, merah tua = darah).
static func trail_for(col: Color) -> String:
	if col.s < 0.25:
		return "sword_slash"
	var h := col.h * 360.0
	if h < 20.0 or h >= 340.0:
		return "blood_slash" if col.v < 0.6 else "fire_trail"
	if h < 60.0:
		return "fire_trail"
	if h < 170.0:
		return "neon_trail"
	if h < 250.0:
		return "ice_trail"
	return "arcane_trail"

func _class_trail(gain := 1.0) -> void:
	var ct: Array = CLASS_TRAIL.get(cls, ["sword_slash", Color(0.8, 0.9, 1.0)])
	slash_trail("sword_slash" if is_melee() and cls in ["MAGE", "CLERIC"] else str(ct[0]), ct[1], gain)

func is_melee() -> bool:
	return str(cdata["shot"]) == ""

# ---------------------------------------------------------------------------
# Per frame
# ---------------------------------------------------------------------------

## Abyssal Sovereign kuat dalam duel (selama senjata khasnya dipegang): bila hanya satu musuh di dekatnya, serangan dan (separuhnya) tahanan naik mengikuti level.
var _duel_t := 0.0
const Hidden = preload("res://scripts/hidden.gd")
var hc: Node3D = null        # mekanik Hidden Class (hidden.gd)
var pierce := 0.0            # bagian DEF musuh yang diabaikan pukulan ini
var _last_crit := false
func _update_duel(delta: float) -> void:
	_duel_t -= delta
	if _duel_t > 0.0:
		return
	_duel_t = 0.4
	var d := float(Hidden.data().get("duel", 0.0)) if Hidden.sig_on() else 0.0
	if d <= 0.0 or not alive or combat_t <= 0.0:
		return
	if (main.call("monsters_near", position, 14.0) as Array).size() == 1:
		add_buff("Duel", Color(0.70, 0.52, 1.0), 1.2, d, d * 0.5, "duel")

func update(delta: float, stick: Vector2, cam_yaw: float) -> void:
	_update_duel(delta)
	hc.call("update", delta)
	attack_cd -= delta
	skill_cd = maxf(skill_cd - delta, 0.0)
	_skill_t = maxf(_skill_t - delta, 0.0)
	potion_cd = maxf(potion_cd - delta, 0.0)
	_basic_t = maxf(_basic_t - delta, 0.0)
	for k in skill_cds.keys():
		skill_cds[k] = float(skill_cds[k]) - delta
		if skill_cds[k] <= 0.0:
			skill_cds.erase(k)
	_view_slots()
	var bi := 0
	while bi < buffs.size():
		buffs[bi]["t"] = float(buffs[bi]["t"]) - delta
		if float(buffs[bi]["t"]) <= 0.0:
			buffs.remove_at(bi)
		else:
			bi += 1
	dodge_cd = maxf(dodge_cd - delta, 0.0)
	iframe = maxf(iframe - delta, 0.0)
	busy = maxf(busy - delta, 0.0)
	cast_t = maxf(cast_t - delta, 0.0)
	since_hurt += delta
	_update_stance(delta)
	if resting and (stick.length() > 0.12 or not nav_path.is_empty() or chase or dodge_t > 0.0 or airborne):
		rest(false)
	if not flying and fly_t < fly_max:
		fly_t = minf(fly_t + delta * 1.5, fly_max)
	combo_window -= delta
	if combo_window <= 0.0:
		combo = 0
	# jadwal hit / proyektil
	var i := 0
	while i < _pending.size():
		_pending[i][0] -= delta
		if _pending[i][0] <= 0.0:
			var cb: Callable = _pending[i][1]
			_pending.remove_at(i)
			if alive and cb.is_valid():
				cb.call()
			continue
		i += 1
	if not alive:
		return
	# regen
	if since_hurt > 6.0 and hp < max_hp:
		_hp_acc += max_hp * (0.09 if resting else 0.03) * delta
	if mp < max_mp:
		_mp_acc += max_mp * (0.10 if resting else 0.04 if since_hurt > 6.0 else 0.015) * delta
	if _hp_acc >= 1.0:
		hp = mini(max_hp, hp + int(_hp_acc))
		_hp_acc -= int(_hp_acc)
	if _mp_acc >= 1.0:
		mp = mini(max_mp, mp + int(_mp_acc))
		_mp_acc -= int(_mp_acc)
	_update_block(delta)
	var move := Vector3.ZERO
	var spd := 0.0
	_dodge_age += delta
	if dodge_t > 0.0:
		dodge_t -= delta
		move = dodge_dir
		spd = dodge_spd
	elif blocking:
		# diam di tempat; joystick hanya memutar arah hadap
		if stick.length() > 0.2:
			var face := Vector3(cos(cam_yaw), 0, -sin(cam_yaw)) * stick.x + Vector3(sin(cam_yaw), 0, cos(cam_yaw)) * stick.y
			yaw = lerp_angle(yaw, atan2(face.x, face.z), clampf(delta * 9.0, 0.0, 1.0))
	elif stick.length() > 0.12:
		chase = null
		nav_path.clear()
		var fwd := Vector3(-sin(cam_yaw), 0, -cos(cam_yaw))
		var right := Vector3(cos(cam_yaw), 0, -sin(cam_yaw))
		move = (right * stick.x + fwd * (-stick.y)).normalized()
		spd = WALK if stick.length() < 0.55 else RUN
		if busy > 0.0:
			spd *= 0.25 if mount_node == null else 0.7      # tunggangan tetap melaju saat penunggang menyerang
	elif chase and is_instance_valid(chase) and chase.get("alive"):
		var to := chase.position - position
		# target di balik rumah / tembok: ikuti rute memutar
		_chase_t -= delta
		if _chase_t <= 0.0 or not _chase_path.is_empty() and _chase_path[0].distance_to(Vector3(position.x, 0, position.z)) < 1.0:
			_chase_t = 0.7
			_chase_path = main.call("plan_path", position, chase.position)
		to.y = 0.0
		var reach: float = float(cdata["range"]) + float(chase.get("radius")) + (1.0 if mount_node else 0.0)
		if to.length() > reach - 0.3:
			move = to.normalized()
			if _chase_path.size() > 1:
				var via: Vector3 = _chase_path[0]
				move = Vector3(via.x - position.x, 0, via.z - position.z).normalized()
			spd = RUN
		else:
			chase = null
			attack()
	elif not nav_path.is_empty():
		# jalan otomatis ke titik di peta
		var goal: Vector3 = nav_path[0]
		var to2 := Vector3(goal.x - position.x, 0, goal.z - position.z)
		if to2.length() < 1.2:
			nav_path.pop_front()
			_nav_stuck = 0.0
			if nav_path.is_empty() and nav_done.is_valid():
				nav_done.call()
		else:
			move = to2.normalized()
			spd = RUN
			# tertahan orang atau benda kecil: serong ke samping dulu
			if _nav_side_t > 0.0:
				_nav_side_t -= delta
				move = move.rotated(Vector3.UP, _nav_side)
			_nav_stuck += delta
			if _nav_stuck > 0.45:
				if _nav_last.distance_to(position) < 0.7:
					_nav_unstick(move)
				elif _nav_retry > 0 and _nav_last.distance_to(position) > 1.6:
					_nav_retry = 0
					if world.has_method("nav_calm"):
						world.call("nav_calm")
				_nav_stuck = 0.0
				_nav_last = position
	else:
		chase = null
	if dodge_t <= 0.0:
		spd *= 1.0 + swift
	if mount_node and dodge_t <= 0.0:
		spd *= 1.0 + mount_speed + 0.3
	if flying:
		spd *= 1.35
	moving = spd > 0.0 and move.length() > 0.01
	if mount_node:
		mount_node.set("hurry", 1.0 if spd > RUN * 1.02 or flying else 0.0)
		mount_node.call("animate", delta, moving, 1.0 + mount_speed + (0.4 if dodge_t > 0.0 else 0.0))
		# melompat: moncong naik saat lepas landas, turun saat mendarat
		var tilt := clampf(-jump_v * 0.028, -0.26, 0.26) if airborne else 0.0
		mount_node.rotation.x = lerpf(mount_node.rotation.x, tilt, clampf(delta * 10.0, 0.0, 1.0))
	var high := flying and fly_h > 7.0
	if moving:
		var np := Vector2(position.x, position.z) + Vector2(move.x, move.z) * spd * delta
		if high:
			# di udara: melewati rumah, pohon, dan air; hanya tepi peta yang menahan
			var lx: float = float(world.get("W")) * 0.5 - 8.0
			var lz: float = float(world.get("H")) * 0.5 - 8.0
			np = Vector2(clampf(np.x, -lx, lx), clampf(np.y, -lz, lz))
		else:
			np = world.call("push_out", np, 0.8 if mount_node else radius, position.y if airborne or _perched else -INF)
			np = world.call("push_dynamic", np, 0.9 if mount_node else radius, self)
		if not high and not _can_go(np):
			# meluncur di sepanjang dinding / tebing
			_step_help(np)
			var nx := Vector2(np.x, position.z)
			var nz := Vector2(position.x, np.y)
			if _can_go(nx):
				np = nx
			elif _can_go(nz):
				np = nz
			else:
				np = Vector2(position.x, position.z)
		position.x = np.x
		position.z = np.y
		if dodge_t <= 0.0 and busy <= 0.0:
			yaw = lerp_angle(yaw, atan2(move.x, move.z), clampf(delta * 14.0, 0.0, 1.0))
	# terperosok ke kanal atau celah (terdorong, tersimpan di versi lama): naik sendiri setelah sebentar
	if not flying and not airborne and world.has_method("safe_spot") and not world.call("open_for_player", position.x, position.z):
		_sunk_t += delta
		if _sunk_t > 0.7:
			_sunk_t = 0.0
			_rescue()
			if not nav_path.is_empty():
				nav_path = main.call("plan_path", position, nav_path[-1])
	else:
		_sunk_t = 0.0
	var gy := _ground(position.x, position.z)
	if _has_steps():
		var top: float = world.call("perch_at", position.x, position.z, position.y)
		_perched = not flying and top > float(world.call("ground_at", position.x, position.z)) + 0.05 and top >= gy - 0.01
	if not flying and not airborne and position.y - gy > 0.45 and _has_steps() and not world.call("easy_at", position.x, position.z):
		# melangkah keluar dari tepi tinggi: jatuh
		airborne = true
		jump_v = 0.0
		_jumps = 1
	if flying:
		_update_fly(delta, gy)
	elif airborne:
		# lintasan mutlak: tinggi dihitung dari titik lompat, bukan dari tanah di bawah kaki
		jump_v -= 24.0 * delta
		position.y = maxf(position.y + jump_v * delta, gy)
		jump_h = position.y - gy
		# position.y disimpan 32-bit: selisihnya dengan gy bisa sedikit di atas nol walau sudah mendarat
		if jump_h <= 0.002 and jump_v <= 0.0:
			jump_v = 0.0
			airborne = false
			_jumps = 0
			if dodge_t <= 0.0 and busy <= 0.0 and _spin_t <= 0.0:
				Chars.play_any(anim, ["Jump_Land"], 0.05, 1.4, true)
	else:
		position.y = lerpf(position.y, gy, clampf(delta * 20.0, 0.0, 1.0))
	rotation.y = yaw
	_animate(stick.length())
	_update_spin(delta)

# ---------------------------------------------------------------------------
# Beda tinggi: lereng landai, tangga, dan jalan dilalui biasa; undakan tinggi harus dilompati
# ---------------------------------------------------------------------------

const STEP := 0.2         # undakan kecil yang selalu bisa dinaiki (m)
const SLOPE := 1.0        # kemiringan tertinggi yang bisa dijalani (tinggi / jarak)
const PROBE := 0.6        # jarak periksa di depan kaki (m)
var _step_say := 0
var _step_block := false
var _perched := false     # berdiri di atas rintangan rendah (tembok, pagar, peti)

## Jalan otomatis tidak maju: 1) serong kiri, 2) serong kanan, 3) rute lain yang menjauhi titik ini, 4) pindah ke tempat aman terdekat.
func _nav_unstick(dir: Vector3) -> void:
	_nav_retry += 1
	if _nav_retry <= 2:
		_nav_side = 1.0 if _nav_retry == 1 else -1.0
		_nav_side_t = 0.5
		return
	var goal: Vector3 = nav_path[-1]
	if world.has_method("nav_avoid"):
		world.call("nav_avoid", position, dir)
	if _nav_retry >= 6:
		_nav_retry = 0
		_rescue()
	nav_path = main.call("plan_path", position, goal)

## Angkat pemain ke tempat berdiri yang sah terdekat (terperosok atau terjepit).
func _rescue() -> void:
	if not world.has_method("safe_spot"):
		return
	var q: Vector3 = world.call("safe_spot", position)
	position = Vector3(q.x, world.call("height_at", q.x, q.z), q.z)
	airborne = false
	jump_h = 0.0
	jump_v = 0.0
	fx.call("ring", position, Color(0.5, 0.85, 1.0), 2.0, 0.5)

func _has_steps() -> bool:
	return world.has_method("ground_at")

func _ground(x: float, z: float) -> float:
	var h: float = world.call("ground_at" if _has_steps() else "height_at", x, z)
	if (airborne or _perched) and _has_steps():
		h = maxf(h, world.call("perch_at", x, z, position.y))
	return h

func _can_go(np: Vector2) -> bool:
	_step_block = false
	if not _has_steps():
		return world.call("walkable", np.x, np.y)
	if not world.call("open_for_player", np.x, np.y):
		return false
	if flying:
		return true
	var here := Vector2(position.x, position.z)
	var d := np - here
	if d.length() < 0.0001 or world.call("easy_at", np.x, np.y):
		return true
	var feet := position.y
	if airborne:
		# kaki harus (hampir) setinggi pijakan tujuan
		_step_block = _ground(np.x, np.y) > feet + 0.4
		return not _step_block
	var q := np + d.normalized() * PROBE
	_step_block = _ground(q.x, q.y) - _ground(here.x, here.y) > STEP + SLOPE * (PROBE + d.length())
	return not _step_block

## Terhalang undakan: jalan otomatis melompat sendiri, pemain diberi petunjuk.
func _step_help(np: Vector2) -> void:
	_can_go(np)
	if not _step_block or flying:
		return
	if chase or not nav_path.is_empty():
		if not airborne and busy <= 0.0 or airborne and _jumps == 1 and jump_v < 0.5:
			jump()
	elif not airborne and Time.get_ticks_msec() > _step_say:
		_step_say = Time.get_ticks_msec() + 6000
		main.call("toast", Bridge.t("Terlalu tinggi · lompat dulu"))

## Badan berputar penuh sambil meringkuk: roll di tanah, salto di udara.
func _spin(sec: float, dir := 1.0) -> void:
	if mount_node:
		return
	_spin_t = sec
	_spin_len = sec
	_spin_dir = dir

func _update_spin(delta: float) -> void:
	if model == null or mount_node:
		return
	if _spin_t <= 0.0:
		return
	_spin_t = maxf(_spin_t - delta, 0.0)
	var t := 1.0 - _spin_t / _spin_len
	var tk := smoothstep(0.0, 0.22, t) * (1.0 - smoothstep(0.78, 1.0, t))
	var a := smoothstep(0.02, 0.96, t) * TAU * _spin_dir
	# poros = pusat badan yang meringkuk
	var pv := Vector3(0, lerpf(0.85, 0.42, tk), 0)
	model.transform = Transform3D(Basis(Vector3(1, 0, 0), a), pv - Basis(Vector3(1, 0, 0), a) * pv)
	var v := Vroid.of(model)
	if v:
		v.set("tuck", tk)
	if _spin_t <= 0.0:
		_end_spin()

func _end_spin() -> void:
	_spin_t = 0.0
	if model and mount_node == null:      # di tunggangan: posisi pelana jangan direset
		model.transform = Transform3D.IDENTITY
		var v := Vroid.of(model)
		if v:
			v.set("tuck", 0.0)

# ---------------------------------------------------------------------------
# Terbang
# ---------------------------------------------------------------------------

func can_fly() -> bool:
	return mount_node != null and FLY_TIME.has(_mount_kind)

## Tombol TERBANG: naik ke udara / mendarat.
func toggle_fly() -> void:
	if not alive or not can_fly():
		return
	if flying:
		if _landing:
			_landing = false
		else:
			_landing = true
			main.call("toast", Bridge.t("Mendarat…"))
		return
	if world.get("is_interior") == true or not (world.get("dungeon_walls") as Array).is_empty() and world.get("town") == null:
		main.call("toast", Bridge.t("Tidak bisa terbang di sini"))
		return
	if fly_t < 3.0:
		main.call("toast", Bridge.t("Tunggangan masih lelah"))
		return
	flying = true
	_landing = false
	airborne = false
	jump_h = 0.0
	fly_h = 0.1
	climb = 0.0
	nav_path.clear()
	mount_node.set("fly_on", true)
	fx.call("burst", position + Vector3(0, 0.4, 0), Color(0.85, 0.95, 1.0), 22, 6.0)

func stop_fly() -> void:
	flying = false
	_landing = false
	fly_h = 0.0
	climb = 0.0
	if mount_node:
		mount_node.set("fly_on", false)

func _update_fly(delta: float, gy: float) -> void:
	fly_t = maxf(fly_t - delta, 0.0)
	if fly_t <= 0.0 and not _landing:
		_landing = true
		main.call("toast", Bridge.t("Tenaga habis · mendarat"))
	var want := 0.0
	if _landing:
		want = -9.0
		# tidak mendarat di atap / air: geser ke tanah kosong terdekat
		if fly_h < 9.0:
			var spot := _free_spot()
			var off := Vector3(spot.x - position.x, 0, spot.y - position.z)
			if off.length() > 0.6:
				position += off.normalized() * minf(off.length(), 16.0 * delta)
				want = 0.0 if fly_h < 8.0 else -3.0
	elif climb != 0.0:
		want = climb * 11.0
	elif fly_h < 9.0:
		want = 8.0             # lepas landas sampai tinggi jelajah
	fly_h = clampf(fly_h + want * delta, 0.0, FLY_MAX_H)
	if not _landing:
		fly_h = maxf(fly_h, minf(7.5, fly_h + 8.0 * delta)) if climb < 0.0 else fly_h
	var goal := gy + fly_h
	position.y = goal if _landing and fly_h < 0.5 else lerpf(position.y, goal, clampf(delta * 6.0, 0.0, 1.0))
	if _landing and fly_h <= 0.0:
		stop_fly()
		fx.call("burst", position + Vector3(0, 0.3, 0), Color(0.85, 0.95, 1.0), 18, 5.0)

func _is_free(p: Vector2) -> bool:
	return world.call("walkable", p.x, p.y) and (world.call("push_out", p, radius + 0.4) as Vector2).distance_to(p) < 0.05

func _free_spot() -> Vector2:
	var c := Vector2(position.x, position.z)
	if _is_free(c):
		return c
	for r in range(2, 60, 2):
		for k in 16:
			var q := c + Vector2.from_angle(k * TAU / 16.0) * r
			if _is_free(q):
				return q
	var h: Vector3 = world.get("hub")
	return Vector2(h.x, h.z)

func _animate(stick_len: float) -> void:
	if anim == null:
		return
	if dodge_t > 0.0 or busy > 0.0:
		return
	var cur := anim.current_animation
	if mount_node:
		# kaki tetap di pelana (vroid.gd astride); lengan mengikuti serangan, skill, dan bertahan
		if blocking:
			_block_pose()
		elif not ((cur.contains("Attack") or cur.contains("Spell") or cur.contains("Ranged") or cur.begins_with("Hit") or cur.begins_with("Block")) and anim.is_playing() and anim.speed_scale > 0.0 and cur != "Blocking" and not _frozen):
			Chars.play_any(anim, ["Sit_Chair_Idle", "Idle"], 0.2)
		return
	if resting:
		Chars.play_any(anim, ["Sit_Floor_Idle", "Idle"], 0.3)
		return
	if blocking:
		_block_pose()
		return
	if _spin_t > 0.0:
		return
	if airborne:
		if not cur.begins_with("Jump"):
			Chars.play_any(anim, ["Jump_Idle"], 0.1)
		return
	if cur == "Jump_Land" and anim.is_playing() and not moving:
		return
	if (cur.contains("Attack") or cur.contains("Spell") or cur.contains("Ranged") or cur.begins_with("Hit") or cur.begins_with("Dodge")) and anim.is_playing():
		if not moving:
			return
	if moving:
		if stick_len > 0.0 and stick_len < 0.55:
			Chars.play_any(anim, ["Walking_A", "Walking_B"], 0.2)
		else:
			Chars.play_any(anim, ["Running_A", "Running_B"], 0.18, 1.05)
	else:
		Chars.play_any(anim, ["Idle"] if not armed() else ["2H_Melee_Idle", "Idle_Combat", "Idle"], 0.25)

# ---------------------------------------------------------------------------
# Aksi
# ---------------------------------------------------------------------------

func _face_target(t: Node3D) -> void:
	if t:
		yaw = atan2(t.position.x - position.x, t.position.z - position.z)
		rotation.y = yaw

## Tinggi badan pemain di atas tanah saat menunggang (m).
func seat_y() -> float:
	return maxf(model.position.y - 0.62, 0.0) if mount_node and model else 0.0

func attack() -> void:
	if seated or blocking:
		return
	if flying:
		main.call("toast", Bridge.t("Mendarat dulu untuk bertarung"))
		return
	if _spin_t > 0.0 and dodge_t <= 0.0:
		_end_spin()
	if not alive or attack_cd > 0.0 or dodge_t > 0.0 or cast_t > 0.0:
		return
	var rng: float = float(cdata["range"]) + (1.0 if mount_node and is_melee() else 0.0)      # tunggangan: jangkauan lebih panjang
	var seat := seat_y()
	var target: Node3D = main.call("pick_target", position, yaw, rng + 1.5 if is_melee() else rng)
	if target == null and is_melee():
		# lari ke target terdekat dalam 12 m
		var far: Node3D = main.call("pick_target", position, yaw, 12.0)
		if far:
			chase = far
			return
	_face_target(target)
	alert()
	var step := combo
	combo = (combo + 1) % 3
	combo_window = 1.1
	var quick: float = hc.call("tempo")
	attack_cd = float(cdata["period"]) * (1.15 if step == 2 else 1.0) * quick
	busy = float(cdata["period"]) * 0.7 * quick
	var names: Array = cdata["combo"]
	Chars.play_any(anim, [names[step], names[0]], 0.06, 1.35 / quick, true)
	_class_trail(1.0 if step < 2 else 1.6)
	var who := Snd.player_voice()
	match str(cdata.get("shot", "")):
		"": Snd.any("heavy" if str(cdata.get("style", "")) in ["GREAT", "AXE2", "HAMMER", "AXE"] else "swing", 2 if str(cdata.get("style", "")) in ["GREAT", "AXE2", "HAMMER", "AXE"] else 3, null, -3.0, 0.92 if step == 2 else 1.0)
		"arrow": Snd.any("bow", 2, null, -3.0)
		"holy": Snd.play("cast_holy", null, -9.0)
		_: Snd.play("cast_magic", null, -6.0)
	Snd.voice(who, "atk", null, 0.85 if step == 2 else 0.4)
	var mul := (1.0 if step < 2 else 1.5) * float(cdata.get("pow", 1.0))
	var col: Color = cdata["col"]
	if is_melee():
		_later(0.2, func():
			var reach := rng + (0.8 if step == 2 else 0.0)
			var origin := position + Vector3(sin(yaw), 0, cos(yaw)) * reach * 0.5
			fx.call("slash", position + Vector3(0, 1.1 + seat * 0.6, 0) + Vector3(sin(yaw), 0, cos(yaw)) * 0.9, yaw, col, reach * 0.7, 0.3 if step == 1 else (-0.3 if step == 0 else 0.0))
			var hit_any := false
			for m in main.call("monsters_near", origin, reach * 0.75 + (1.0 if step == 2 else 0.0)):
				var mn: Node3D = m
				_deal(mn, mul)
				hit_any = true
				if step != 2:
					break
			if hit_any:
				main.call("hit_stop", 0.04 if step < 2 else 0.08)
		)
	else:
		_later(0.25, func():
			if target and is_instance_valid(target) and target.get("alive"):
				var from := position + Vector3(0, 1.3 + seat, 0) + Vector3(sin(yaw), 0, cos(yaw)) * 0.5
				var to := target.position + Vector3(0, float(target.get("height")) * 0.6 + (2.2 if target.get("flying") else 0.0), 0)
				var tg := target
				fx.call("shot", from, to, cdata["shot"], func():
					if is_instance_valid(tg) and tg.get("alive"):
						_deal(tg, mul)
				)
			else:
				var from2 := position + Vector3(0, 1.3 + seat, 0)
				fx.call("shot", from2, from2 + Vector3(sin(yaw), 0, cos(yaw)) * rng, cdata["shot"], Callable())
		)

func skill() -> void:
	if blocking:
		return
	if flying:
		main.call("toast", Bridge.t("Mendarat dulu untuk bertarung"))
		return
	if _spin_t > 0.0 and dodge_t <= 0.0:
		_end_spin()
	if not alive or skill_cd > 0.0 or dodge_t > 0.0 or cast_t > 0.0:
		return
	if mp < SKILL_MP:
		main.call("toast", Bridge.t("MP tidak cukup"))
		return
	mp -= SKILL_MP
	alert()
	skill_cd = SKILL_CD
	Snd.voice(Snd.player_voice(), "skill")
	_skill_t = 2.2
	_basic_t = 2.2
	var col: Color = cdata["col"]
	slash_trail(trail_for(col), col, 1.8)
	var kind := str(cdata["skill_kind"])
	if kind == "heal":
		var amt := int(max_hp * 0.3 * float(Bridge.session.get("basicArea", 1.0)))
		hp = mini(max_hp, hp + amt)
		fx.call("number", position + Vector3(0, 2.2, 0), "+%d" % amt, 3)
	# jenis → jarak cari target, jari-jari ledakan, pengali damage
	var spec: Array = {"spin": [6.0, 6.0, 2.3], "shadow": [14.0, 0.0, 3.2], "volley": [22.0, 5.5, 2.4], "meteor": [22.0, 6.0, 2.6], "heal": [6.0, 6.0, 1.4]}[kind]
	var tg: Node3D = main.call("pick_target", position, yaw, spec[0])
	if tg == null and kind == "shadow":
		_sfx().call("cut", position + Vector3(0, 1.1, 0) + Vector3(sin(yaw), 0, cos(yaw)), yaw, 0.7, 2.4, col)
		Chars.play_any(anim, [cdata["skill"]], 0.06, 1.6, true)
		return
	var center := position
	if tg:
		_face_target(tg)
	if kind == "volley" or kind == "meteor":
		center = tg.position if tg else position + Vector3(sin(yaw), 0, cos(yaw)) * 8.0
	var self_ := kind == "spin" or kind == "heal"
	var crit := kind == "shadow"
	_cast_lv = clampi(int(Bridge.session.get("basicLv", 1)), 1, 4)
	_cast_fx("BASIC_" + cls, tg, center, float(spec[1]) * float(Bridge.session.get("basicArea", 1.0)), float(spec[2]), col, self_, "NONE", 0.0, "", crit, int(Bridge.session.get("basicN", 1)))

var _fxn: Node3D = null

func _sfx() -> Node3D:
	if _fxn == null or not is_instance_valid(_fxn):
		_fxn = load("res://scripts/skillfx.gd").new()
		get_parent().add_child(_fxn)
		_fxn.call("setup", self, fx, main)
	return _fxn

## Jalankan koreografi skill [id]. Tiap pukulan memanggil hit(n): 1/n dari damage total ke semua sasaran.
var _cast_lv := 1          # level skill 1-4: menentukan panjang tarian dan besar efek
var _cast_tier := 0        # tingkat gulungan yang sedang dilepas (3 Bintang, 4 Surgawi, 5 Dewa)

func _cast_fx(id: String, target: Node3D, center: Vector3, r_m: float, mul: float, col: Color, is_self: bool, eff: String, ev: float, nm: String, crit := false, count := 1) -> void:
	# skill satu target yang sudah naik level ikut mengenai monster terdekat di sekitarnya
	var extra: Array = _more_targets(target, count - 1) if r_m <= 0.0 and target else []
	var st := {"dealt": 0, "sum": 0.0, "done": false}
	var hit := func(parts: float) -> void:
		var list: Array = []
		if r_m > 0.0:
			list = main.call("monsters_near", position if is_self else center, r_m)
		elif target and is_instance_valid(target) and target.get("alive"):
			list = [target]
		if r_m <= 0.0:
			list.append_array(extra.filter(func(m): return is_instance_valid(m) and m.get("alive")))
			if st["sum"] < 0.01:
				for m in extra:
					if is_instance_valid(m):
						_sfx().call("branch", m, target, col, is_melee())
		for m in list:
			var mn: Node3D = m
			if not is_instance_valid(mn) or not mn.get("alive"):
				continue
			var before: int = int(mn.get("hp"))
			_deal(mn, mul, crit, parts)
			st["dealt"] += maxi(0, before - int(mn.get("hp")))
		if not list.is_empty() and parts < 4.0:
			main.call("hit_stop", 0.05)
		st["sum"] += 1.0 / parts
		if st["sum"] > 0.97 and not st["done"]:
			st["done"] = true
			_support(eff, ev, nm, col, list, st["dealt"])
	hc.call("on_cast", target, center)
	_sfx().call("play", id, {"target": target, "center": center, "r": r_m, "col": col, "hit": hit, "extra": extra, "lv": _cast_lv, "melee": is_melee(), "self": is_self})
	if _cast_tier >= 3:
		_sfx().call("tier_glow", _cast_tier, position if is_self or r_m <= 0.0 else center, col)
	_cast_tier = 0
	_skill_t = maxf(_skill_t, busy + 1.2)
	if id.begins_with("BASIC_"):
		_basic_t = maxf(_basic_t, busy + 1.2)

# ---------------------------------------------------------------------------
# Buff, potion, skill slot (skill job & gulungan)
# ---------------------------------------------------------------------------

func buff_sum(key: String) -> float:
	var v := 0.0
	for b in buffs:
		v += float(b.get(key, 0.0))
	return v

## Kekuatan sebuah buff, untuk membandingkan dua buff sejenis.
static func _buff_power(b: Dictionary) -> float:
	return float(b.get("atk", 0.0)) + float(b.get("def", 0.0))

## Jenis barang tanpa tingkatnya: tonic_atk, tonic_atk2, tonic_atk3 = satu jenis.
static func buff_family(id: String) -> String:
	# semua makanan satu jenis, semua minuman satu jenis (sama dengan hidangan bar)
	if id.begins_with("food_"):
		return "meal_food"
	if id.begins_with("drink_"):
		return "meal_drink"
	return id.rstrip("0123456789")

## Buff sejenis yang lebih kuat dari ini masih berjalan.
func buff_beaten(fam: String, power: float) -> bool:
	for b in buffs:
		if str(b["fam"]) == fam and _buff_power(b) > power + 0.001:
			return true
	return false

## Aturan tumpuk: jenis berbeda (barang lain, skill, makanan, minuman) selalu bertumpuk. Jenis yang sama tidak:
## yang terkuat berlaku, dan memakai yang sama kuat mengisi ulang waktunya. false = kalah kuat, tidak dipasang.
func add_buff(bname: String, col: Color, dur: float, atk_up := 0.0, def_up := 0.0, fam := "", extra := {}) -> bool:
	var key := fam if fam != "" else bname
	var nb := {"name": bname, "col": col, "t": dur, "total": dur, "atk": atk_up, "def": def_up, "fam": key}
	nb.merge(extra)
	for i in buffs.size():
		if str(buffs[i]["fam"]) != key:
			continue
		if _buff_power(buffs[i]) > _buff_power(nb) + 0.001:
			return false
		if absf(_buff_power(buffs[i]) - _buff_power(nb)) < 0.001:
			nb["t"] = maxf(dur, float(buffs[i]["t"]))
			nb["total"] = maxf(dur, nb["t"])
		buffs[i] = nb
		return true
	buffs.append(nb)
	return true

## Makanan atau minuman dari bar: satu makanan dan satu minuman sekaligus.
func set_meal(kind: String, bname: String, col: Color, dur: float, atk_up: float, def_up: float) -> bool:
	return add_buff(bname, col, dur, atk_up, def_up, "meal_" + kind, {"meal": kind})

func heal(amount: int) -> void:
	amount = int(amount * float(hc.call("heal_mul"))) if hc else amount
	if amount <= 0 or not alive:
		return
	hp = mini(max_hp, hp + amount)
	fx.call("number", position + Vector3(0, 2.2, 0), "+%d" % amount, 3)

## Potion dari tas: "hp" memulihkan 40% HP, "mp" 50% MP. Return false bila habis/cooldown.
## Pakai barang konsumsi: Potion (HP), Ether (MP), Elixir (keduanya), Tonik (buff).
func use_item(id: String) -> bool:
	if id == "revive_scroll":
		main.call("toast", Bridge.t("Revive Scroll dipakai saat kamu tumbang"))
		return false
	if not alive or potion_cd > 0.0:
		return false
	var g: Dictionary = main.call("_good", id)
	if int(g.get("lv", 1)) > level:
		main.call("toast", "LV %d" % int(g["lv"]))
		return false
	var bp := float(g.get("atk", 0.0)) + float(g.get("def", 0.0))
	if bp > 0.0 and buff_beaten(buff_family(id), bp):
		main.call("toast", Bridge.t("Efek sejenis yang lebih kuat masih aktif"))
		return false
	if not Bridge.bag_remove(id, 1):
		main.call("toast", Bridge.t("Potion habis"))
		return false
	potion_cd = POTION_CD
	Snd.play("heal", null, -9.0, 0.03, 1.25)
	var h := float(g.get("hp", 0.4 if id == "hp_potion" else 0.0))
	var m := float(g.get("mp", 0.5 if id == "mp_potion" else 0.0))
	var col := Color.html("#" + str(g.get("col", "FF5A5A")))
	if h > 0.0:
		heal(int(max_hp * h))
	if m > 0.0:
		var amt := int(max_mp * m)
		mp = mini(max_mp, mp + amt)
		fx.call("number", position + Vector3(0, 2.7 if h > 0.0 else 2.2, 0), "+%d MP" % amt, 3)
	if float(g.get("atk", 0.0)) > 0.0 or float(g.get("def", 0.0)) > 0.0:
		add_buff(Bridge.item_name(id), col, float(g.get("t", 300.0)), float(g.get("atk", 0.0)), float(g.get("def", 0.0)), buff_family(id), {"item": id, "kind": str(g.get("kind", "TONIC"))})
	fx.call("burst", position + Vector3(0, 1.0, 0), col, 14, 2.5)
	return true

static func _skill_col(d: Dictionary) -> Color:
	var h := str(d.get("col", "FF80DEEA"))
	if h.length() == 8:
		h = h.substr(2)
	return Color.html(h)

## Sesi baru dari launcher (setelah layanan NPC): status, skill terpasang. Model tidak dimuat ulang.
func refresh_from(s: Dictionary) -> void:
	level = int(s.get("level", level))
	var hr := float(hp) / float(maxi(max_hp, 1))
	var mr := float(mp) / float(maxi(max_mp, 1))
	max_hp = maxi(1, int(s.get("maxHp", max_hp)))
	max_mp = maxi(1, int(s.get("maxMp", max_mp)))
	hp = clampi(int(round(max_hp * hr)), 1, max_hp)
	mp = clampi(int(round(max_mp * mr)), 0, max_mp)
	atk = maxi(1, int(s.get("atk", atk)))
	defense = maxi(0, int(s.get("def", defense)))
	skill_pow = maxf(1.0, float(s.get("skillMul", skill_pow)))
	basic_mul = maxf(1.0, float(s.get("basicMul", basic_mul)))
	basic_name = str(s.get("basicName", basic_name))
	var sk = s.get("skills", [])
	if sk is Array:
		load_slots(sk)

## Sembunyikan helm/perisai pada model pemain (hanya tampilan).
func apply_hidden(hidden: Array) -> void:
	cdata = Arms.merge(CLASSES[cls], cls, CharView.gear_look(Bridge.session))
	_weapon = null       # jejak tebasan mencari senjata yang baru
	CharView.apply_hidden(model, cdata["hide"], hidden)

func face_point(p: Vector3) -> void:
	if Vector2(p.x - position.x, p.z - position.z).length() > 0.2:
		yaw = atan2(p.x - position.x, p.z - position.z)
		rotation.y = yaw

func load_slots(sk: Array) -> void:
	all_slots.resize(MAX_GROUPS * 4)
	for i in all_slots.size():
		all_slots[i] = sk[i] if i < sk.size() and sk[i] is Dictionary else null
	_view_slots()

func _view_slots() -> void:
	for i in 4:
		var d = all_slots[group * 4 + i] if group * 4 + i < all_slots.size() else null
		slots[i] = d
		slot_cd[i] = float(skill_cds.get(str(d.get("id", "")), 0.0)) if d is Dictionary else 0.0

func _start_cd(d: Dictionary, def: float) -> void:
	skill_cds[str(d.get("id", ""))] = float(d.get("cd", def))

## Jumlah kelompok mengikuti banyaknya skill yang sudah terbuka (4 per kelompok).
func groups() -> int:
	var n := 0
	for d in Bridge.session.get("skillPool", []):
		if d is Dictionary and bool(d.get("open", true)):
			n += 1
	return clampi(int(ceil(n / 4.0)), 1, MAX_GROUPS)

func set_group(g: int) -> void:
	group = clampi(g, 0, groups() - 1)
	_view_slots()

## aim = titik bidikan di tanah (Vector3.INF = tanpa bidik: target otomatis/terkunci).
func cast_slot(i: int, aim := Vector3.INF) -> void:
	if blocking:
		return
	if flying:
		main.call("toast", Bridge.t("Mendarat dulu untuk bertarung"))
		return
	if _spin_t > 0.0 and dodge_t <= 0.0:
		_end_spin()
	if i < 0 or i >= 4 or not alive or dodge_t > 0.0 or cast_t > 0.0:
		return
	var d = slots[i]
	if not (d is Dictionary):
		main.call("toast", Bridge.t("Slot kosong · pasang skill di Status → Skill"))
		return
	if float(slot_cd[i]) > 0.0:
		return
	if Hidden.locked(d):
		main.call("toast", Hidden.why())
		return
	var cost: int = hc.call("mp_cost", int(d.get("mp", 10)))
	if mp < cost:
		main.call("toast", Bridge.t("MP tidak cukup"))
		return
	var mul := float(d.get("mul", 1.0))
	var r_m := float(d.get("r", 0.0)) / 28.0
	var is_self := bool(d.get("self", false))
	var eff := str(d.get("eff", "NONE"))
	var ev := float(d.get("ev", 0.0))
	var col := _skill_col(d)
	var nm := str(d.get("name", ""))
	Snd.voice(Snd.player_voice(), "say" if randf() < 0.3 else "skill", null, 0.9)
	# skill pendukung tanpa damage
	if mul <= 0.0:
		mp -= cost
		alert()
		_start_cd(d, 10.0)
		if str(d.get("hc", "")) != "":
			fx.call("number", position + Vector3(0, 2.6, 0), nm, 3)
			hc.call("on_cast", null, position)
			hc.call("cast", d, null, position)
			return
		var sfxid := str(d.get("fx", ""))
		if eff == "SUMMON":
			_sfx().call("support", "CL_BLESS", eff, col, int(d.get("lvl", 1)))
			fx.call("number", position + Vector3(0, 2.6, 0), nm, 3)
			main.call("summon_spirit", sfxid, ev)
			return
		_sfx().call("support", sfxid if sfxid != "" else str(d.get("id", "")), eff, col, int(d.get("lvl", 1)))
		fx.call("number", position + Vector3(0, 2.6, 0), nm, 3)
		_support(eff, ev, nm, col, [], 0)
		return
	var target: Node3D = null
	var center := position
	if not is_self and aim != Vector3.INF:
		# bidik manual: area meledak di titik bidik; target tunggal = monster terdekat dari titik itu
		center = aim
		var near: Array = main.call("monsters_near", aim, maxf(r_m, 2.5))
		var bd := INF
		for m in near:
			var dd: float = (m as Node3D).position.distance_to(aim)
			if dd < bd:
				bd = dd
				target = m
		if target == null and r_m <= 0.0:
			main.call("toast", Bridge.t("Tidak ada target di titik bidik"))
			return
		if target and r_m <= 0.0:
			center = target.position
		face_point(center)
	elif not is_self:
		target = main.call("pick_target", position, yaw, 20.0)
		if target == null:
			main.call("toast", Bridge.t("Tidak ada target"))
			return
		center = target.position
		_face_target(target)
	mp -= cost
	alert()
	_start_cd(d, 6.0)
	slash_trail(trail_for(col), col, 1.8)
	fx.call("number", position + Vector3(0, 2.6, 0), nm, 3)
	_cast_tier = int(d.get("tier", 0))
	_cast_lv = clampi(int(d.get("lvl", 1)), 1, 4)
	if str(d.get("hc", "")) != "" and hc.call("cast", d, target, center):
		hc.call("on_cast", target, center)
		_cast_tier = 0
		return
	var fxid := str(d.get("fx", ""))
	_cast_fx(fxid if fxid != "" else str(d.get("id", "")), target, center, r_m, mul, col, is_self, eff, ev, nm, false, maxi(1, int(d.get("n", 1))))

## Monster terdekat dari target utama (paling jauh 9 m), untuk skill yang mengenai 3 atau 5 monster.
func _more_targets(t: Node3D, n: int) -> Array:
	if n <= 0:
		return []
	var l: Array = (main.call("monsters_near", t.position, 9.0) as Array).filter(func(m): return m != t)
	l.sort_custom(func(a, b): return a.position.distance_squared_to(t.position) < b.position.distance_squared_to(t.position))
	return l.slice(0, n)

func _support(eff: String, ev: float, nm: String, col: Color, targets: Array, dealt: int) -> void:
	match eff:
		"STUN", "DASH_STUN":
			for m in targets:
				if is_instance_valid(m):
					m.call("apply_status", "stun", ev)
		"SLOW":
			for m in targets:
				if is_instance_valid(m):
					m.call("apply_status", "slow", ev)
		"POISON":
			for m in targets:
				if is_instance_valid(m):
					m.call("apply_status", "poison", 5.0, maxi(1, int(atk * (ev if ev > 0.0 else 0.3))))
		"LIFESTEAL":
			heal(int(dealt * ev))
		"HEAL":
			heal(int(max_hp * ev))
		"ATK_UP":
			add_buff(nm, col, 12.0, ev, 0.0)
		"DEF_UP":
			add_buff(nm, col, 12.0, 0.0, ev)
		"BLESS":
			add_buff(nm, col, 12.0, ev, ev)
		"GUARD":
			add_buff(nm, col, 12.0, 0.0, ev)
			heal(int(max_hp * (0.6 if cls == "CLERIC" else 0.2)))
		"TAUNT_DEF":
			add_buff(nm, col, 10.0, 0.0, ev)
			for m in targets:
				if is_instance_valid(m):
					m.set("engaged", true)
					m.set("state", "chase")

## Ketuk 1×: melompat ke arah joystick (depan bila diam, kanan/kiri bila joystick ke samping).
## Ketuk 2× cepat: diteruskan dengan berguling 360° (depan/belakang/kanan/kiri), lebih jauh.
func dodge(stick: Vector2, cam_yaw: float) -> void:
	blocking = false
	if seated:
		return
	if not alive or flying:
		return
	var dir := Vector3(sin(yaw), 0, cos(yaw))
	if stick.length() > 0.2:
		var fwd := Vector3(-sin(cam_yaw), 0, -cos(cam_yaw))
		var right := Vector3(cos(cam_yaw), 0, -sin(cam_yaw))
		dir = (right * stick.x + fwd * (-stick.y)).normalized()
	# arah relatif hadap karakter: depan / belakang / kanan / kiri
	var face := Vector3(sin(yaw), 0, cos(yaw))
	var side := Vector3(cos(yaw), 0, -sin(yaw))
	var fd := dir.dot(face)
	var sd := dir.dot(side)
	var rel := "Forward"
	if absf(sd) > absf(fd):
		rel = "Left" if sd > 0.0 else "Right"
	elif fd < 0.0:
		rel = "Backward"
	if mount_node:
		_mount_leap(dir, rel)
		return
	Snd.play("dash", null, -6.0)
	Snd.voice(Snd.player_voice(), "jump", null, 0.25)
	if _dodge_age < 0.7 and not _rolled:
		# ketuk kedua: berguling penuh di tanah; mundur = guling ke belakang
		_rolled = true
		dodge_dir = dir
		dodge_t = 0.52
		dodge_spd = 14.5
		dodge_cd = maxf(dodge_cd, 0.6)
		iframe = maxf(iframe, 0.6)
		if rel != "Backward":
			yaw = atan2(dir.x, dir.z)
		jump_v = minf(jump_v, -7.0)
		Chars.play_any(anim, ["Jump_Idle", "Idle"], 0.08)
		_spin(0.52, -1.0 if rel == "Backward" else 1.0)
		fx.call("burst", position + Vector3(0, 0.3, 0), Color(0.8, 0.9, 1.0), 14, 3.5)
		return
	if dodge_cd > 0.0:
		return
	dodge_cd = DODGE_CD
	_dodge_age = 0.0
	_rolled = false
	dodge_dir = dir
	dodge_t = 0.3
	dodge_spd = 13.0
	iframe = 0.4
	busy = 0.0
	chase = null
	nav_path.clear()
	# lompat ke samping tanpa berbalik; ke depan/belakang menghadap arah lompatan
	if rel == "Forward" or rel == "Backward":
		yaw = atan2(dir.x, dir.z)
	airborne = true
	Snd.play("jump", null, -7.0)
	Snd.voice(Snd.player_voice(), "jump", null, 0.3)
	_jumps = 1
	jump_v = 6.5
	jump_h = maxf(jump_h, 0.01)
	Chars.play_any(anim, ["Jump_Full_Short", "Jump_Start"], 0.05, 1.5, true)
	fx.call("burst", position + Vector3(0, 0.3, 0), Color(0.8, 0.9, 1.0), 8, 2.5)

## Menghindar di atas tunggangan: ketuk 1x = satu lompatan ke arah joystick (ke samping tanpa berbalik),
## ketuk 2x cepat = lompatan kedua yang langsung menyambung, lebih cepat dan lebih jauh.
func _mount_leap(dir: Vector3, rel: String) -> void:
	Snd.play("dash", null, -4.0, 0.06, 0.8)
	var second := _dodge_age < 0.7 and not _rolled
	if not second and dodge_cd > 0.0:
		return
	dodge_dir = dir
	if second:
		_rolled = true
		dodge_t = 0.34
		dodge_spd = 21.0
		dodge_cd = maxf(dodge_cd, 0.6)
	else:
		_rolled = false
		_dodge_age = 0.0
		dodge_t = 0.32
		dodge_spd = 14.0
		dodge_cd = DODGE_CD
	iframe = maxf(iframe, 0.42)
	busy = 0.0
	chase = null
	nav_path.clear()
	if rel == "Forward":
		yaw = atan2(dir.x, dir.z)
	airborne = true
	_jumps = 2
	jump_v = 5.2 if second else 6.2
	jump_h = maxf(jump_h, 0.01)
	fx.call("burst", position + Vector3(0, 0.3, 0), Color(0.85, 0.8, 0.65), 20 if second else 12, 4.0)
	if second:
		fx.call("ring", position, Color(0.75, 0.95, 1.0), 2.4, 0.3)

## Dodge ke arah dunia tertentu (dipakai mode AUTO).
func dodge_to(dir: Vector2) -> void:
	dodge(Vector2(dir.x, dir.y), 0.0)

## Naik tunggangan jenis kind (PONY/HORSE/WOLF/GRIFFIN/DRAGON/PEGASUS/UNICORN/WYVERN).
func set_mount(kind: String, speed: float) -> void:
	dismount()
	if kind == "":
		return
	_end_spin()
	var b: Node3D = BeastScript.new()
	b.call("build", kind, 1.0)
	add_child(b)
	mount_node = b
	mount_speed = clampf(speed, 0.0, 1.5)
	_mount_kind = kind
	fly_max = float(FLY_TIME.get(kind, 0.0))
	fly_t = fly_max
	if model:
		var v := Vroid.of(model)
		model.position = Vector3(0, float(b.get("saddle")) - (0.0 if v else 0.35), float(b.get("seat_z")))
		if v:
			v.set("astride", 1.0)
	fx.call("burst", position + Vector3(0, 1.0, 0), Color(1.0, 0.9, 0.6), 16, 3.0)
	Chars.play_any(anim, ["Sit_Chair_Idle", "Idle"], 0.1)

## Duduk di bangku (gondola); selama duduk tidak bisa menyerang, melompat, atau menghindar.
var seated := false

func sit(on: bool) -> void:
	seated = on
	_end_spin()
	_show_weapons(not on)
	if model:
		model.transform = Transform3D.IDENTITY
	Chars.play_any(anim, ["Sit_Chair_Idle", "Idle"] if on else ["Idle"], 0.15)

func dismount() -> void:
	if mount_node:
		if flying:
			position.y = world.call("height_at", position.x, position.z)
			var c := _free_spot()
			position = Vector3(c.x, world.call("height_at", c.x, c.y), c.y)
		stop_fly()
		main.call("on_dismount", position)
		mount_node.queue_free()
	mount_node = null
	mount_speed = 0.0
	_mount_kind = ""
	fly_max = 0.0
	fly_t = 0.0
	if model:
		model.transform = Transform3D.IDENTITY
		var v := Vroid.of(model)
		if v:
			v.set("astride", 0.0)

## Tinggi wajah di atas titik pijak (untuk zoom dekat), termasuk saat duduk di tunggangan.
## Nama pemain (putih, beda dari NPC yang kuning) dan nama guild di atasnya bila ada.
var _tag: Label3D
var _guild_tag: Label3D

func _make_tag() -> void:
	if _tag != null:
		return
	_tag = tag_label(display, 44, Color(1.7, 1.7, 1.7))
	add_child(_tag)
	_guild_tag = tag_label("", 36, Color(0.55, 1.5, 1.05))
	add_child(_guild_tag)
	set_guild(str(Bridge.session.get("guild", "")))

func _process(_dt: float) -> void:
	_update_tag()

static func tag_label(t: String, size: int, col: Color) -> Label3D:
	var l := Label3D.new()
	l.text = t
	l.font_size = size
	l.pixel_size = 0.0055
	l.outline_size = 12
	l.outline_modulate = Color(0, 0, 0, 0.85)
	l.modulate = col
	l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	l.double_sided = false
	l.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	return l

func set_guild(g: String) -> void:
	_guild_name = g
	refresh_title()

var _guild_name := ""
## Gelar juara turnamen (selama masih berlaku) di atas nama guild.
func refresh_title() -> void:
	if _guild_tag:
		var l := []
		var ti: String = main.get("duel").title() if main and main.get("duel") else ""
		if ti != "":
			l.append("♛ " + Bridge.t(ti))
		if _guild_name != "":
			l.append("‹ %s ›" % _guild_name)
		_guild_tag.text = "\n".join(l)
		_guild_tag.vertical_alignment = VERTICAL_ALIGNMENT_BOTTOM
		_guild_tag.modulate = Color(1.7, 1.25, 0.45) if ti != "" else Color(0.55, 1.5, 1.05)

## Letak nama: di atas kepala (atau topi), ikut naik saat menunggang; hilang saat kamera sangat dekat ke wajah.
func _update_tag() -> void:
	if _tag == null:
		return
	var cam_ := get_viewport().get_camera_3d()
	var d := cam_.global_position.distance_to(global_position + Vector3(0, 1.5, 0)) if cam_ else 9.0
	var on := visible and d > 2.6
	_tag.visible = on
	_guild_tag.visible = on
	var top := face_height() + (0.60 if cls == "MAGE" else 0.36)
	var k := clampf(d / 9.0, 0.75, 2.2)
	_tag.scale = Vector3.ONE * k
	_guild_tag.scale = Vector3.ONE * k
	_tag.position.y = top + 0.10 * k
	_guild_tag.position.y = _tag.position.y + 0.27 * k

func face_height() -> float:
	var h := 1.5
	var v := Vroid.of(model) if model else null
	if v:
		h = float(v.call("head_height")) + 0.03
	if mount_node and model:
		h += model.position.y - 0.62
	return h

## Senjata disimpan selama duduk di gondola. Di atas tunggangan senjata tetap bisa dipakai.
func _show_weapons(on: bool) -> void:
	var v := Vroid.of(model)
	if v:
		v.set("stowed", not on)

## Sikap: [guard] = SIAGA terus (tombol), [combat_t] = sisa detik siaga setelah menyerang atau diserang, [resting] = duduk istirahat.
var guard := false

## BERTAHAN (tombol ditahan): serangan sampai [block_limit] ditahan penuh. Serangan yang lebih besar menembus:
## pemain terpental dan kehilangan setengah dari sisa serangan setelah dikurangi batas itu.
var want_block := false
var blocking := false
var guard_cd := 0.0
var _ward: MeshInstance3D = null
var _frozen := false       # pose tangkis senjata dua tangan sedang ditahan (animasi berhenti)
## Batas tahan per kelas: bagian dari HP maksimal, ditambah 60% DEF. Knight tanpa perisai hanya 65%.
const BLOCK := {"KNIGHT": 0.16, "SWORDSMAN": 0.12, "CLERIC": 0.11, "MAGE": 0.11, "ASSASSIN": 0.09, "ARCHER": 0.08}

func block_limit() -> int:
	var lim := max_hp * float(BLOCK.get(cls, 0.09)) + defense * 0.6
	if cls == "KNIGHT" and str((main.call("worn") as Dictionary).get("SHIELD", "")) == "":
		lim *= 0.65
	return maxi(1, int(lim * (1.0 + buff_sum("def"))))

func _update_block(delta: float) -> void:
	guard_cd = maxf(guard_cd - delta, 0.0)
	var on := want_block and alive and guard_cd <= 0.0 and not seated and not flying and not airborne and dodge_t <= 0.0 and cast_t <= 0.0
	if on and not blocking:
		rest(false)
		_end_spin()
		busy = 0.0
		Bridge.vibrate(12)
	if on:
		blocking = true
		chase = null
		nav_path.clear()
		combat_t = maxf(combat_t, 1.5)
	elif blocking:
		blocking = false
		combat_t = COMBAT_HOLD
		_frozen = false
		if busy <= 0.0 and mount_node == null:
			Chars.play_any(anim, ["2H_Melee_Idle", "Idle"], 0.18)
	_show_ward(delta)

## Senjata dua tangan melintang di depan badan (satu saat dari ayunan putar); yang lain mengangkat tangan kiri.
func _block_pose() -> void:
	const CROSS := "2H_Melee_Attack_Spin"
	if not str(cdata.get("style", "")) in ["GREAT", "AXE2", "HAMMER2"] or not anim.has_animation(CROSS):
		Chars.play_any(anim, ["Blocking", "Block"], 0.1)
	elif anim.current_animation != CROSS or anim.current_animation_position > 0.2:
		anim.play(CROSS, 0.1, 0.0)
		anim.seek(0.15, true)
		_frozen = true

## Perisai sihir di sekeliling Mage dan Cleric selama bertahan.
func _show_ward(delta: float) -> void:
	var want := blocking and cls in ["MAGE", "CLERIC"]
	if _ward == null:
		if not want:
			return
		var sm := SphereMesh.new()
		sm.radius = 1.0
		sm.height = 2.0
		_ward = MeshInstance3D.new()
		_ward.mesh = sm
		_ward.material_override = _sfx().call("_mat", "dome", cdata["col"])
		_ward.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		_ward.position = Vector3(0, 0.95, 0)
		_ward.scale = Vector3.ONE * 0.01
		add_child(_ward)
	_ward.position.y = 0.95 + seat_y() * 0.6
	_ward.scale = _ward.scale.lerp(Vector3.ONE * ((1.35 + seat_y() * 0.55) if want else 0.01), clampf(delta * 14.0, 0.0, 1.0))
	_ward.visible = _ward.scale.x > 0.05

## Serangan mengenai pemain yang sedang bertahan. Hasil: damage yang tembus (0 = tertahan penuh).
func _block_hit(dmg: int, from: Vector3) -> int:
	var to := Vector2(from.x - position.x, from.z - position.z)
	if to.length() > 0.05:
		yaw = atan2(to.x, to.y)
	var at := position + Vector3(sin(yaw), 0, cos(yaw)) * 0.6 + Vector3(0, 1.1, 0)
	alert()
	var lim := block_limit()
	if dmg <= lim:
		fx.call("number", position + Vector3(0, 2.0, 0), Bridge.t("TERTAHAN"), 4)
		fx.call("burst", at, cdata["col"], 12, 4.0)
		main.call("shake", 0.08)
		Bridge.vibrate(15)
		busy = 0.25
		Chars.play_any(anim, ["Hit_A"] if cls == "SWORDSMAN" else ["Block_Hit", "Blocking"], 0.04, 1.4, true)
		return 0
	# pertahanan jebol: terpental menjauhi penyerang
	blocking = false
	guard_cd = 2.0
	fx.call("number", position + Vector3(0, 2.5, 0), Bridge.t("JEBOL!"), 1)
	fx.call("burst", at, Color(1.0, 0.75, 0.35), 26, 7.0)
	fx.call("ring", position, Color(1.0, 0.7, 0.3), 3.0, 0.35)
	main.call("shake", 0.4)
	Bridge.vibrate(60)
	var back := Vector3(-sin(yaw), 0, -cos(yaw))
	dodge_dir = back
	dodge_t = 0.38
	dodge_spd = 12.0
	_dodge_age = 9.0
	_rolled = true
	iframe = maxf(iframe, 0.4)
	busy = 0.0
	airborne = true
	_jumps = 2
	jump_v = 5.0
	jump_h = maxf(jump_h, 0.01)
	return maxi(1, int((dmg - lim) * 0.5))

var combat_t := 0.0
var resting := false
const COMBAT_HOLD := 8.0

func armed() -> bool:
	return guard or combat_t > 0.0

## Masuk sikap tempur: bangun dari duduk dan senjata langsung ke tangan.
func alert() -> void:
	combat_t = COMBAT_HOLD
	if resting:
		rest(false)

func toggle_guard() -> void:
	if not alive or seated:
		return
	var on := not armed()
	guard = on
	combat_t = 0.0
	if on:
		rest(false)
		fx.call("burst", position + Vector3(0, 1.1, 0), cdata["col"], 10, 2.5)
	main.call("toast", Bridge.t("Siaga: senjata di tangan" if on else "Santai: senjata disimpan"))

## Duduk di tanah: HP dan MP pulih lebih cepat sampai bergerak atau diserang.
func rest(on: bool) -> void:
	if on == resting:
		return
	if on and (not alive or seated or mount_node or airborne or flying or dodge_t > 0.0 or busy > 0.0):
		return
	if on and since_hurt < 4.0:
		main.call("toast", Bridge.t("Belum bisa istirahat, masih bertarung"))
		return
	resting = on
	if on:
		guard = false
		combat_t = 0.0
		chase = null
		nav_path.clear()
	Chars.play_any(anim, ["Sit_Floor_Idle", "Sit_Floor_Down", "Idle"] if on else ["Idle"], 0.3)

func _update_stance(delta: float) -> void:
	combat_t = maxf(combat_t - delta, 0.0)
	var v := Vroid.of(model)
	if v == null:
		return
	v.set("sheath_goal", 0.0 if armed() or busy > 0.0 or cast_t > 0.0 else 1.0)
	v.set("vanish", bool(main.call("setting", "ring_hide", false)) and Bridge.ring_tier() > 0)

## Lompat di tempat / sambil berlari; ketuk lagi di udara = lompatan kedua dengan salto.
func jump() -> void:
	blocking = false
	if seated:
		return
	if not alive or flying:
		return
	if airborne:
		if _jumps >= 2 or _rolled and _spin_t > 0.0:
			return
		_jumps = 2
		Snd.play("jump", null, -5.0, 0.05, 1.2)
		if mount_node:
			jump_v = 11.5
			fx.call("ring", position, Color(0.75, 0.95, 1.0), 2.4, 0.3)
			return
		jump_v = 10.5
		dodge_t = 0.0
		busy = 0.0
		Chars.play_any(anim, ["Jump_Idle", "Jump_Start"], 0.05)
		_spin(0.5)
		fx.call("ring", position, Color(0.75, 0.95, 1.0), 1.6, 0.3)
		return
	if busy > 0.0:
		return
	airborne = true
	_jumps = 1
	jump_v = 13.0 if mount_node else 9.2
	jump_h = 0.01
	if mount_node == null:
		Chars.play_any(anim, ["Jump_Full_Long", "Jump_Start"], 0.05, 1.2, true)

## Jalan otomatis melalui titik-titik (Vector3). cb dipanggil saat sampai.
func walk_path(pts: Array, cb := Callable()) -> void:
	nav_path = pts.duplicate()
	nav_done = cb
	chase = null
	_nav_stuck = 0.0
	_nav_last = position

func _deal(m: Node3D, mul: float, force_crit := false, parts := 1.0) -> void:
	if m == null or not is_instance_valid(m) or not m.get("alive"):
		return
	if _skill_t > 0.0:
		mul *= skill_pow
	if _basic_t > 0.0:
		mul *= basic_mul
	var is_crit := force_crit or randf() < crit
	_last_crit = _last_crit or is_crit
	mul *= float(hc.call("power", m))
	var mdef: float = float(m.get("defense")) * (1.0 - pierce) * float(hc.call("armor_left", m))
	var dmg := maxi(1, int((atk * (1.0 + buff_sum("atk")) * mul - mdef * 0.5) * randf_range(0.9, 1.1) * (1.6 if is_crit else 1.0) / parts))
	var killed: bool = m.call("take_damage", dmg, is_crit, position)
	var hp_at: Vector3 = m.position + Vector3(0, float(m.get("height")) * 0.6, 0)
	fx.call("burst", hp_at, cdata["col"], 8, 4.0)
	hit_spark(hp_at, Color(1.0, 0.85, 0.35) if is_crit else (cdata["col"] as Color).lightened(0.3))
	hc.call("on_hit", m, is_crit)
	if killed:
		main.call("on_kill", m)

func _later(t: float, cb: Callable) -> void:
	_pending.append([t, cb])

func hurt(dmg: int, from: Vector3) -> void:
	if not alive or flying:
		return
	if iframe > 0.0 or randf() < evade + float(hc.call("evade")):
		fx.call("number", position + Vector3(0, 2.0, 0), "MISS", 4)
		return
	var broke := false
	if blocking:
		# batas tahan sudah memuat buff DEF
		dmg = _block_hit(dmg, from)
		if dmg <= 0:
			Snd.play("block", null, -3.0)
			return
		Snd.play("guard_break", null, 0.0)
		broke = true
	else:
		dmg = maxi(1, int(dmg / (1.0 + buff_sum("def"))))
	dmg = hc.call("absorb", dmg, from)
	if dmg <= 0:
		alert()
		return
	hp -= dmg
	Snd.play("hurt", null, -3.0)
	Snd.voice(Snd.player_voice(), "hurt" if hp > 0 else "die", null, 0.6 if hp > 0 else 1.0)
	since_hurt = 0.0
	alert()
	fx.call("number", position + Vector3(0, 2.0, 0), str(dmg), 2)
	main.call("shake", 0.18)
	Bridge.vibrate(25)
	if hp <= 0:
		hp = 0
		alive = false
		blocking = false
		if _ward:
			_ward.visible = false
		dismount()
		chase = null
		_pending.clear()
		Chars.play_any(anim, ["Death_A", "Death_B"], 0.1, 1.0, true)
		main.call("on_player_dead")
		return
	if broke:
		Chars.play_any(anim, ["Hit_B", "Hit_A"], 0.05, 0.9, true)
		return
	if busy <= 0.0 and anim:
		Chars.play_any(anim, ["Hit_A", "Hit_B"], 0.05, 1.3, true)
	# sedikit terdorong
	var push := Vector2(position.x - from.x, position.z - from.z).normalized() * 0.35
	var np := Vector2(position.x, position.z) + push
	if world.call("walkable", np.x, np.y):
		position.x = np.x
		position.z = np.y

func revive(at: Vector3) -> void:
	alive = true
	hp = max_hp
	mp = max_mp
	since_hurt = 99.0
	iframe = 2.0
	place_at(at, yaw)
	Chars.play_any(anim, ["Idle"], 0.0, 1.0, true)
	fx.call("ring", position, Color(0.5, 1.0, 0.7), 5.0, 0.7)
