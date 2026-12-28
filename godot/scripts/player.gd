extends Node3D
## Karakter pemain: model KayKit per job, gerak dari joystick relatif kamera, kombo 3 langkah,
## skill job, dodge dengan i-frame, proyektil untuk job jarak jauh, regen di luar pertempuran.

const Chars = preload("res://scripts/chars.gd")
const CharView = preload("res://scripts/charview.gd")
const Look = preload("res://scripts/look.gd")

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
var _dodge_age := 9.0      # detik sejak dodge terakhir (ketuk 2× = tambah roll)
var _rolled := false
var jump_h := 0.0          # tinggi lompatan di atas tanah
var jump_v := 0.0
var airborne := false
## Jalan otomatis (ketuk peta): daftar titik tujuan berurutan.
var nav_path: Array = []
var nav_done: Callable
var _nav_stuck := 0.0
var _nav_last := Vector3.ZERO
var combo := 0
var combo_window := 0.0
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
	cdata = CLASSES[cls]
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
		for i in mini(4, sk.size()):
			slots[i] = sk[i] if sk[i] is Dictionary else null
	defense = maxi(0, int(s.get("def", 5)))
	var d := Chars.load_model("res://assets/chars/%s.glb" % cdata["model"], cdata["hide"], 1.8)
	if d["root"]:
		model = d["root"]
		anim = d["anim"]
		if cls == "CLERIC":
			Chars.tint(d["meshes"], Color(1.15, 1.1, 1.0))
		Look.apply(model, s.get("look", {}), cls)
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
	nav_path.clear()
	position = p
	position.y = world.call("height_at", p.x, p.z)
	yaw = face_yaw
	rotation.y = yaw
	chase = null
	_pending.clear()

# ---------------------------------------------------------------------------
# Efek tebasan (Rigmatik Sword Slash VFX, CC BY 4.0, rigmatik.com): jejak di senjata + percikan saat kena
# ---------------------------------------------------------------------------
const VFX := "res://addons/rigmatik_sword_slash_vfx/"
const WEAPON_HINTS := ["Sword", "Axe", "Staff", "Wand", "Knife", "Crossbow", "Mug"]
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
	slash_trail(str(ct[0]), ct[1], gain)

func is_melee() -> bool:
	return str(cdata["shot"]) == ""

# ---------------------------------------------------------------------------
# Per frame
# ---------------------------------------------------------------------------

func update(delta: float, stick: Vector2, cam_yaw: float) -> void:
	attack_cd -= delta
	skill_cd = maxf(skill_cd - delta, 0.0)
	_skill_t = maxf(_skill_t - delta, 0.0)
	potion_cd = maxf(potion_cd - delta, 0.0)
	_basic_t = maxf(_basic_t - delta, 0.0)
	for i in 4:
		slot_cd[i] = maxf(float(slot_cd[i]) - delta, 0.0)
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
	since_hurt += delta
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
		_hp_acc += max_hp * 0.03 * delta
	if mp < max_mp:
		_mp_acc += max_mp * (0.04 if since_hurt > 6.0 else 0.015) * delta
	if _hp_acc >= 1.0:
		hp = mini(max_hp, hp + int(_hp_acc))
		_hp_acc -= int(_hp_acc)
	if _mp_acc >= 1.0:
		mp = mini(max_mp, mp + int(_mp_acc))
		_mp_acc -= int(_mp_acc)
	var move := Vector3.ZERO
	var spd := 0.0
	_dodge_age += delta
	if dodge_t > 0.0:
		dodge_t -= delta
		move = dodge_dir
		spd = dodge_spd
	elif stick.length() > 0.12:
		chase = null
		nav_path.clear()
		var fwd := Vector3(-sin(cam_yaw), 0, -cos(cam_yaw))
		var right := Vector3(cos(cam_yaw), 0, -sin(cam_yaw))
		move = (right * stick.x + fwd * (-stick.y)).normalized()
		spd = WALK if stick.length() < 0.55 else RUN
		if busy > 0.0:
			spd *= 0.25
	elif chase and is_instance_valid(chase) and chase.get("alive"):
		var to := chase.position - position
		to.y = 0.0
		var reach: float = float(cdata["range"]) + float(chase.get("radius"))
		if to.length() > reach - 0.3:
			move = to.normalized()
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
			_nav_stuck += delta
			if _nav_stuck > 1.2:
				if _nav_last.distance_to(position) < 0.6:
					nav_path.pop_front()   # tersangkut: lewati titik ini
				_nav_stuck = 0.0
				_nav_last = position
	else:
		chase = null
	if mount_node and dodge_t <= 0.0:
		spd *= 1.0 + mount_speed + 0.3
	moving = spd > 0.0 and move.length() > 0.01
	if mount_node:
		mount_node.call("animate", delta, moving, 1.0 + mount_speed)
	if moving:
		var np := Vector2(position.x, position.z) + Vector2(move.x, move.z) * spd * delta
		np = world.call("push_out", np, radius)
		np = world.call("push_dynamic", np, radius)
		if not world.call("walkable", np.x, np.y):
			# meluncur di sepanjang dinding
			var nx := Vector2(np.x, position.z)
			var nz := Vector2(position.x, np.y)
			if world.call("walkable", nx.x, nx.y):
				np = nx
			elif world.call("walkable", nz.x, nz.y):
				np = nz
			else:
				np = Vector2(position.x, position.z)
		position.x = np.x
		position.z = np.y
		if dodge_t <= 0.0 and busy <= 0.0:
			yaw = lerp_angle(yaw, atan2(move.x, move.z), clampf(delta * 14.0, 0.0, 1.0))
	var gy: float = world.call("height_at", position.x, position.z)
	if airborne:
		jump_v -= 24.0 * delta
		jump_h += jump_v * delta
		if jump_h <= 0.0:
			jump_h = 0.0
			jump_v = 0.0
			airborne = false
			if dodge_t <= 0.0 and busy <= 0.0:
				Chars.play_any(anim, ["Jump_Land"], 0.05, 1.4, true)
		position.y = gy + jump_h
	else:
		position.y = lerpf(position.y, gy, clampf(delta * 20.0, 0.0, 1.0))
	rotation.y = yaw
	_animate(stick.length())

func _animate(stick_len: float) -> void:
	if anim == null:
		return
	if dodge_t > 0.0 or busy > 0.0:
		return
	var cur := anim.current_animation
	if mount_node:
		Chars.play_any(anim, ["Sit_Chair_Idle", "Idle"], 0.2)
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
		Chars.play_any(anim, ["Idle"] if since_hurt > 5.0 else ["2H_Melee_Idle", "Idle_Combat", "Idle"], 0.25)

# ---------------------------------------------------------------------------
# Aksi
# ---------------------------------------------------------------------------

func _face_target(t: Node3D) -> void:
	if t:
		yaw = atan2(t.position.x - position.x, t.position.z - position.z)
		rotation.y = yaw

func attack() -> void:
	if mount_node:
		dismount()
	if not alive or attack_cd > 0.0 or dodge_t > 0.0:
		return
	var rng: float = float(cdata["range"])
	var target: Node3D = main.call("pick_target", position, yaw, rng + 1.5 if is_melee() else rng)
	if target == null and is_melee():
		# lari ke target terdekat dalam 12 m
		var far: Node3D = main.call("pick_target", position, yaw, 12.0)
		if far:
			chase = far
			return
	_face_target(target)
	var step := combo
	combo = (combo + 1) % 3
	combo_window = 1.1
	attack_cd = float(cdata["period"]) * (1.15 if step == 2 else 1.0)
	busy = float(cdata["period"]) * 0.7
	var names: Array = cdata["combo"]
	Chars.play_any(anim, [names[step], names[0]], 0.06, 1.35, true)
	_class_trail(1.0 if step < 2 else 1.6)
	var mul := 1.0 if step < 2 else 1.5
	var col: Color = cdata["col"]
	if is_melee():
		_later(0.2, func():
			var reach := float(cdata["range"]) + (0.8 if step == 2 else 0.0)
			var origin := position + Vector3(sin(yaw), 0, cos(yaw)) * reach * 0.5
			fx.call("slash", position + Vector3(0, 1.1, 0) + Vector3(sin(yaw), 0, cos(yaw)) * 0.9, yaw, col, reach * 0.7, 0.3 if step == 1 else (-0.3 if step == 0 else 0.0))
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
				var from := position + Vector3(0, 1.3, 0) + Vector3(sin(yaw), 0, cos(yaw)) * 0.5
				var to := target.position + Vector3(0, float(target.get("height")) * 0.6 + (2.2 if target.get("flying") else 0.0), 0)
				var tg := target
				fx.call("shot", from, to, cdata["shot"], func():
					if is_instance_valid(tg) and tg.get("alive"):
						_deal(tg, mul)
				)
			else:
				var from2 := position + Vector3(0, 1.3, 0)
				fx.call("shot", from2, from2 + Vector3(sin(yaw), 0, cos(yaw)) * rng, cdata["shot"], Callable())
		)

func skill() -> void:
	if mount_node:
		dismount()
	if not alive or skill_cd > 0.0 or dodge_t > 0.0:
		return
	if mp < SKILL_MP:
		main.call("toast", Bridge.t("MP tidak cukup"))
		return
	mp -= SKILL_MP
	skill_cd = SKILL_CD
	_skill_t = 2.2
	_basic_t = 2.2
	busy = 0.8
	var col: Color = cdata["col"]
	Chars.play_any(anim, [cdata["skill"], cdata["combo"][0]], 0.06, 1.1, true)
	slash_trail(trail_for(col), col, 1.8)
	match str(cdata["skill_kind"]):
		"spin":
			_later(0.3, func():
				fx.call("ring", position, col, 6.0, 0.4)
				fx.call("slash", position + Vector3(0, 1.0, 0), yaw, col, 4.5, 0.0)
				for m in main.call("monsters_near", position, 6.0):
					_deal(m, 2.3)
				main.call("shake", 0.35)
			)
		"shadow":
			var t: Node3D = main.call("pick_target", position, yaw, 14.0)
			if t:
				var behind := t.position - Vector3(sin(t.rotation.y), 0, cos(t.rotation.y)) * (float(t.get("radius")) + 1.0)
				if world.call("walkable", behind.x, behind.z):
					fx.call("burst", position + Vector3(0, 1, 0), col, 18, 4.0)
					position = behind
					position.y = world.call("height_at", behind.x, behind.z)
				_face_target(t)
				iframe = 0.5
				_later(0.15, func():
					if is_instance_valid(t) and t.get("alive"):
						fx.call("slash", t.position + Vector3(0, 1.0, 0), yaw, col, 2.2, 0.6)
						_deal(t, 3.2, true)
						main.call("hit_stop", 0.1)
				)
		"volley":
			var targets: Array = main.call("monsters_near", position, 22.0)
			var n := 0
			for m in targets:
				if n >= 5:
					break
				var mn: Node3D = m
				var delay := 0.2 + n * 0.08
				_later(delay, func():
					if is_instance_valid(mn) and mn.get("alive"):
						fx.call("shot", position + Vector3(0, 1.4, 0), mn.position + Vector3(0, 1.0 + (2.2 if mn.get("flying") else 0.0), 0), "arrow", func():
							if is_instance_valid(mn) and mn.get("alive"):
								_deal(mn, 1.5)
						)
				)
				n += 1
			if n == 0:
				fx.call("ring", position, col, 3.0)
		"meteor":
			var t2: Node3D = main.call("pick_target", position, yaw, 22.0)
			var at := t2.position if t2 else position + Vector3(sin(yaw), 0, cos(yaw)) * 8.0
			_face_target(t2)
			at.y = world.call("height_at", at.x, at.z)
			fx.call("telegraph", at, 6.0, 0.6, func():
				fx.call("burst", at + Vector3(0, 0.6, 0), Color(1.0, 0.55, 0.2), 36, 9.0)
				fx.call("ring", at, Color(1.0, 0.5, 0.2), 6.5, 0.45)
				for m in main.call("monsters_near", at, 6.0):
					_deal(m, 2.6)
				main.call("shake", 0.45)
			)
		"heal":
			_later(0.35, func():
				var amt := int(max_hp * 0.3)
				hp = mini(max_hp, hp + amt)
				fx.call("number", position + Vector3(0, 2.2, 0), "+%d" % amt, 3)
				fx.call("ring", position, col, 6.0, 0.6)
				fx.call("burst", position + Vector3(0, 1.0, 0), col, 24, 3.0)
				for m in main.call("monsters_near", position, 6.0):
					_deal(m, 1.4)
			)

# ---------------------------------------------------------------------------
# Buff, potion, skill slot (skill job & gulungan)
# ---------------------------------------------------------------------------

func buff_sum(key: String) -> float:
	var v := 0.0
	for b in buffs:
		v += float(b.get(key, 0.0))
	return v

func add_buff(bname: String, col: Color, dur: float, atk_up := 0.0, def_up := 0.0) -> void:
	for b in buffs:
		if b["name"] == bname:
			b["t"] = dur
			b["total"] = dur
			return
	buffs.append({"name": bname, "col": col, "t": dur, "total": dur, "atk": atk_up, "def": def_up})

func heal(amount: int) -> void:
	if amount <= 0 or not alive:
		return
	hp = mini(max_hp, hp + amount)
	fx.call("number", position + Vector3(0, 2.2, 0), "+%d" % amount, 3)

## Potion dari tas: "hp" memulihkan 40% HP, "mp" 50% MP. Return false bila habis/cooldown.
func use_potion(kind: String) -> bool:
	if not alive or potion_cd > 0.0:
		return false
	var id := "hp_potion" if kind == "hp" else "mp_potion"
	if not Bridge.bag_remove(id, 1):
		main.call("toast", Bridge.t("Potion habis"))
		return false
	potion_cd = POTION_CD
	if kind == "hp":
		heal(int(max_hp * 0.4))
		fx.call("burst", position + Vector3(0, 1.0, 0), Color(1.0, 0.35, 0.35), 14, 2.5)
	else:
		var amt := int(max_mp * 0.5)
		mp = mini(max_mp, mp + amt)
		fx.call("number", position + Vector3(0, 2.2, 0), "+%d MP" % amt, 3)
		fx.call("burst", position + Vector3(0, 1.0, 0), Color(0.4, 0.6, 1.0), 14, 2.5)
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
	main.set("_base_atk", -1)
	skill_pow = maxf(1.0, float(s.get("skillMul", skill_pow)))
	basic_mul = maxf(1.0, float(s.get("basicMul", basic_mul)))
	basic_name = str(s.get("basicName", basic_name))
	var sk = s.get("skills", [])
	if sk is Array:
		for i in 4:
			slots[i] = sk[i] if i < sk.size() and sk[i] is Dictionary else null

## Sembunyikan helm/perisai pada model pemain (hanya tampilan).
func apply_hidden(hidden: Array) -> void:
	CharView.apply_hidden(model, cdata["hide"], hidden)

func face_point(p: Vector3) -> void:
	if Vector2(p.x - position.x, p.z - position.z).length() > 0.2:
		yaw = atan2(p.x - position.x, p.z - position.z)
		rotation.y = yaw

## aim = titik bidikan di tanah (Vector3.INF = tanpa bidik: target otomatis/terkunci).
func cast_slot(i: int, aim := Vector3.INF) -> void:
	if mount_node:
		dismount()
	if i < 0 or i >= 4 or not alive or dodge_t > 0.0:
		return
	var d = slots[i]
	if not (d is Dictionary):
		main.call("toast", Bridge.t("Slot kosong · pasang skill di Status → Skill"))
		return
	if float(slot_cd[i]) > 0.0:
		return
	var cost := int(d.get("mp", 10))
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
	# skill pendukung tanpa damage
	if mul <= 0.0:
		mp -= cost
		slot_cd[i] = float(d.get("cd", 10.0))
		busy = 0.5
		Chars.play_any(anim, ["Spellcast_Raise", "Cheer", cdata["skill"]], 0.06, 1.2, true)
		fx.call("ring", position, col, 4.0, 0.6)
		fx.call("burst", position + Vector3(0, 1.0, 0), col, 22, 3.0)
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
	slot_cd[i] = float(d.get("cd", 6.0))
	_skill_t = 2.2
	busy = 0.6
	Chars.play_any(anim, [cdata["skill"], cdata["combo"][0]], 0.06, 1.2, true)
	slash_trail(trail_for(col), col, 1.8)
	fx.call("number", position + Vector3(0, 2.6, 0), nm, 3)
	if eff == "DASH" or eff == "DASH_STUN":
		var dir := Vector3(center.x - position.x, 0, center.z - position.z)
		var dist := dir.length()
		if dist > 1.5:
			var dest := position + dir.normalized() * (dist - 1.4)
			if world.call("walkable", dest.x, dest.z):
				fx.call("burst", position + Vector3(0, 1, 0), col, 16, 4.0)
				position = dest
				position.y = world.call("height_at", dest.x, dest.z)
		iframe = 0.4
	var ranged := not is_melee() and not is_self
	var hit := func():
		var list: Array = []
		if r_m > 0.0:
			list = main.call("monsters_near", center, r_m)
		elif target and is_instance_valid(target) and target.get("alive"):
			list = [target]
		if r_m > 0.0:
			fx.call("ring", center, col, r_m, 0.45)
			fx.call("burst", center + Vector3(0, 0.8, 0), col, 26, r_m)
		else:
			fx.call("slash", center + Vector3(0, 1.0, 0), yaw, col, 2.4, 0.4)
		var dealt := 0
		for m in list:
			var mn: Node3D = m
			if not is_instance_valid(mn) or not mn.get("alive"):
				continue
			var before: int = int(mn.get("hp"))
			_deal(mn, mul)
			dealt += maxi(0, before - int(mn.get("hp")))
		_support(eff, ev, nm, col, list, dealt)
		if not list.is_empty():
			main.call("hit_stop", 0.06)
			if r_m > 4.0:
				main.call("shake", 0.3)
	if ranged:
		var from := position + Vector3(0, 1.3, 0)
		fx.call("shot", from, center + Vector3(0, 1.0, 0), cdata["shot"], hit)
	elif r_m > 0.0 and not is_self:
		center.y = world.call("height_at", center.x, center.z)
		fx.call("telegraph", center, r_m, 0.35, hit)
	else:
		_later(0.25, hit)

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
					m.call("apply_status", "poison", 5.0, maxi(1, int(atk * 0.3)))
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
## Ketuk 2× cepat: lompatan diteruskan dengan roll (depan/belakang/kanan/kiri), lebih jauh.
func dodge(stick: Vector2, cam_yaw: float) -> void:
	if not alive:
		return
	if mount_node:
		dismount()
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
	if dodge_t > 0.0 and _dodge_age < 0.45 and not _rolled:
		# ketuk kedua: roll lanjutan
		_rolled = true
		dodge_dir = dir
		dodge_t += 0.34
		dodge_spd = 19.0
		iframe = maxf(iframe, 0.6)
		Chars.play_any(anim, ["Dodge_" + rel, "Dodge_Forward"], 0.05, 1.25, true)
		fx.call("burst", position + Vector3(0, 0.3, 0), Color(0.8, 0.9, 1.0), 12, 3.5)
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
	jump_v = 6.5
	jump_h = maxf(jump_h, 0.01)
	Chars.play_any(anim, ["Jump_Full_Short", "Jump_Start"], 0.05, 1.5, true)
	fx.call("burst", position + Vector3(0, 0.3, 0), Color(0.8, 0.9, 1.0), 8, 2.5)

## Naik tunggangan jenis kind (PONY/HORSE/WOLF/GRIFFIN/DRAGON/PEGASUS/UNICORN/WYVERN).
func set_mount(kind: String, speed: float) -> void:
	dismount()
	if kind == "":
		return
	var b: Node3D = BeastScript.new()
	b.call("build", kind, 1.0)
	add_child(b)
	mount_node = b
	mount_speed = clampf(speed, 0.0, 1.5)
	if model:
		model.position.y = float(b.get("saddle")) - 0.35
	fx.call("burst", position + Vector3(0, 1.0, 0), Color(1.0, 0.9, 0.6), 16, 3.0)
	Chars.play_any(anim, ["Sit_Chair_Idle", "Idle"], 0.1)

func dismount() -> void:
	if mount_node:
		mount_node.queue_free()
	mount_node = null
	mount_speed = 0.0
	if model:
		model.position.y = 0.0

## Lompat di tempat / sambil berlari.
func jump() -> void:
	if not alive or airborne or busy > 0.0:
		return
	airborne = true
	jump_v = 8.0
	jump_h = 0.01
	Chars.play_any(anim, ["Jump_Full_Long", "Jump_Start"], 0.05, 1.2, true)

## Jalan otomatis melalui titik-titik (Vector3). cb dipanggil saat sampai.
func walk_path(pts: Array, cb := Callable()) -> void:
	nav_path = pts.duplicate()
	nav_done = cb
	chase = null
	_nav_stuck = 0.0
	_nav_last = position

func _deal(m: Node3D, mul: float, force_crit := false) -> void:
	if m == null or not is_instance_valid(m) or not m.get("alive"):
		return
	if _skill_t > 0.0:
		mul *= skill_pow
	if _basic_t > 0.0:
		mul *= basic_mul
	var crit := force_crit or randf() < float(cdata["crit"])
	var mdef: int = int(m.get("defense"))
	var dmg := maxi(1, int((atk * (1.0 + buff_sum("atk")) * mul - mdef * 0.5) * randf_range(0.9, 1.1) * (1.6 if crit else 1.0)))
	var killed: bool = m.call("take_damage", dmg, crit, position)
	var hp_at: Vector3 = m.position + Vector3(0, float(m.get("height")) * 0.6 + (2.2 if m.get("flying") else 0.0), 0)
	fx.call("burst", hp_at, cdata["col"], 8, 4.0)
	hit_spark(hp_at, Color(1.0, 0.85, 0.35) if crit else (cdata["col"] as Color).lightened(0.3))
	if killed:
		main.call("on_kill", m)

func _later(t: float, cb: Callable) -> void:
	_pending.append([t, cb])

func hurt(dmg: int, from: Vector3) -> void:
	if not alive:
		return
	if iframe > 0.0:
		fx.call("number", position + Vector3(0, 2.0, 0), "MISS", 4)
		return
	dmg = maxi(1, int(dmg / (1.0 + buff_sum("def"))))
	hp -= dmg
	since_hurt = 0.0
	fx.call("number", position + Vector3(0, 2.0, 0), str(dmg), 2)
	main.call("shake", 0.18)
	Bridge.vibrate(25)
	if hp <= 0:
		hp = 0
		alive = false
		dismount()
		chase = null
		_pending.clear()
		Chars.play_any(anim, ["Death_A", "Death_B"], 0.1, 1.0, true)
		main.call("on_player_dead")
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
