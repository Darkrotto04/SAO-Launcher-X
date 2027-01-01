extends Node3D
## Anggota party NPC di dunia 3D: mengikuti pemain, menyerang monster terdekat,
## Penjaga memancing serangan (taunt), Penyembuh memulihkan pemain dan teman, mati lalu bangkit 20 dtk.
const Snd = preload("res://scripts/sound.gd")

const Chars = preload("res://scripts/chars.gd")
const Vroid = preload("res://scripts/vroid.gd")
const People = preload("res://scripts/people.gd")

## Peran → model KayKit, jangkauan, jeda serang, warna.
const ROLES := {
	"TANK": {"model": "Knight", "hide": ["1H_Sword_Offhand", "Badge_Shield", "Rectangle_Shield", "Spike_Shield", "2H_Sword"],
		"range": 2.4, "period": 1.1, "col": Color(0.56, 0.79, 0.98), "atk": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal"], "shot": ""},
	"FIGHTER": {"model": "Barbarian", "hide": ["1H_Axe_Offhand", "Barbarian_Round_Shield", "1H_Axe", "Mug"],
		"range": 2.6, "period": 0.85, "col": Color(1.0, 0.54, 0.4), "atk": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice"], "shot": ""},
	"RANGER": {"model": "Rogue", "hide": ["Knife", "Knife_Offhand", "1H_Crossbow", "Throwable"],
		"range": 17.0, "period": 0.95, "col": Color(1.0, 0.84, 0.31), "atk": ["2H_Ranged_Shoot"], "shot": "arrow"},
	"CASTER": {"model": "Mage", "hide": ["Spellbook", "Spellbook_open", "1H_Wand"],
		"range": 15.0, "period": 1.5, "col": Color(0.81, 0.58, 0.85), "atk": ["Spellcast_Shoot"], "shot": "orb"},
	"HEALER": {"model": "Mage", "hide": ["2H_Staff", "Spellbook"],
		"range": 14.0, "period": 1.3, "col": Color(0.41, 0.94, 0.68), "atk": ["Spellcast_Shoot"], "shot": "holy"},
}

var main: Node
var fx: Node
var info: Dictionary = {}
var kind := "FIGHTER"
var role: Dictionary = {}
var display := ""
var max_hp := 100
var hp := 100
var atk := 10
var defense := 0
var alive := true
var revive_t := 0.0
var ward := 0                # perisai Radiant Bastion dari pemain
var ward_t := 0.0
var slot := 0
var yaw := 0.0
var cd := 0.0
var heal_cd := 2.0
var taunt_cd := 0.0
var target: Node3D = null
var model: Node3D
var anim: AnimationPlayer
var _moving := false
var _busy := 0.0
var _label: Label3D

func setup(d: Dictionary, idx: int, m: Node, f: Node) -> void:
	info = d
	main = m
	fx = f
	slot = idx
	kind = str(d.get("kind", "FIGHTER")).to_upper()
	if not ROLES.has(kind):
		kind = "FIGHTER"
	role = ROLES[kind]
	display = str(d.get("name", "Ally"))
	max_hp = maxi(1, int(d.get("hp", 300)))
	hp = max_hp
	atk = maxi(1, int(d.get("atk", 20)))
	defense = maxi(0, int(d.get("def", 5)))
	var lk = d.get("look", {})
	if not (lk is Dictionary) or (lk as Dictionary).is_empty():
		lk = People.look_for(display)
	var md: Dictionary
	if Vroid.available():
		md = Vroid.build({"model": role["model"], "hide": role["hide"] + (["Mage_Hat"] if kind == "HEALER" else [])}, "MAGE" if str(role["model"]) == "Mage" else kind, lk, 1.8)
	else:
		md = Chars.load_model("res://assets/chars/%s.glb" % str(role["model"]), role["hide"], 1.75)
	if md["root"]:
		model = md["root"]
		anim = md["anim"]
		var vr = Vroid.of(model)
		if vr:
			var g: Array = {"TANK": ["RARE", ["ARMOR", "BOOTS", "HEAD"]], "FIGHTER": ["COMMON", ["ARMOR", "BOOTS"]], "RANGER": ["COMMON", ["BOOTS"]]}.get(kind, ["", []])
			var gl := {}
			for sl in g[1]:
				gl[sl] = g[0]
			vr.call("set_gear", gl, [], kind)
		Chars.tint(md["meshes"], Color(1.0, 1.0, 1.0).lerp(role["col"], 0.22))
	else:
		model = Node3D.new()
		var cap := MeshInstance3D.new()
		var cm := CapsuleMesh.new()
		cm.radius = 0.33
		cm.height = 1.75
		cap.mesh = cm
		cap.position.y = 0.88
		model.add_child(cap)
	add_child(model)
	_label = Label3D.new()
	_label.text = display
	_label.font_size = 40
	_label.pixel_size = 0.006
	_label.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	_label.modulate = role["col"]
	_label.outline_size = 8
	_label.no_depth_test = true
	_label.position.y = 2.15
	add_child(_label)
	Chars.play_any(anim, ["Idle"])

func ratio() -> float:
	return float(hp) / float(maxi(max_hp, 1))

## Titik ikut di belakang pemain (formasi kipas).
func _follow_point(p: Node3D) -> Vector3:
	var py: float = float(p.get("yaw"))
	var back := Vector3(sin(py), 0, cos(py)) * -2.6
	var side := Vector3(cos(py), 0, -sin(py)) * (float(slot) - 1.0) * 2.0
	return p.position + back + side

func update(delta: float, p: Node3D, monsters: Array) -> void:
	var world: Node = main.get("world")
	if world == null:
		return
	cd = maxf(0.0, cd - delta)
	heal_cd = maxf(0.0, heal_cd - delta)
	taunt_cd = maxf(0.0, taunt_cd - delta)
	_busy = maxf(0.0, _busy - delta)
	if not alive:
		revive_t -= delta
		if revive_t <= 0.0:
			alive = true
			hp = int(max_hp * 0.6)
			position = _follow_point(p)
			model.rotation.x = 0.0
			fx.call("ring", position, role["col"], 2.0, 0.5)
			Chars.play_any(anim, ["Idle"], 0.0, 1.0, true)
		return
	# terlalu jauh: susul pemain (teleport kecil)
	if Vector2(position.x - p.position.x, position.z - p.position.z).length() > 30.0:
		position = _follow_point(p)
		target = null
	# pilih target: monster yang mengincar pemain/teman, lalu yang terdekat dari pemain
	if target == null or not is_instance_valid(target) or not bool(target.get("alive")) or _dist(target.position, p.position) > 20.0:
		target = null
		var best := 18.0
		for m in monsters:
			var mn := m as Node3D
			if not bool(mn.get("alive")):
				continue
			if not bool(mn.get("engaged")) and _dist(mn.position, p.position) > 9.0:
				continue
			var dd := _dist(mn.position, p.position)
			if dd < best:
				best = dd
				target = mn
	if main.call("in_safe_zone", p.position):
		target = null
	# Penyembuh: pulihkan pemain / teman dengan HP terendah
	if kind == "HEALER" and heal_cd <= 0.0:
		_try_heal(p)
	var goal := _follow_point(p)
	var want_range := 1.2
	if target:
		goal = target.position
		want_range = float(role["range"]) + float(target.get("radius"))
	var d := _dist(goal, position)
	_moving = false
	if d > want_range:
		var dir := Vector3(goal.x - position.x, 0, goal.z - position.z).normalized()
		var spd := 6.2 if target else (7.5 if d > 6.0 else 4.5)
		var np := position + dir * spd * delta
		var out: Vector2 = world.call("push_dynamic", world.call("push_out", Vector2(np.x, np.z), 0.4), 0.35, self)
		np.x = out.x
		np.z = out.y
		if world.call("walkable", np.x, np.z) and not world.call("blocked_by_solid", Vector2(np.x, np.z), 0.35):
			position.x = np.x
			position.z = np.z
		else:
			# geser menyamping bila terhalang
			var sd := Vector3(-dir.z, 0, dir.x)
			var np2 := position + sd * spd * delta
			if world.call("walkable", np2.x, np2.z) and not world.call("blocked_by_solid", Vector2(np2.x, np2.z), 0.35):
				position.x = np2.x
				position.z = np2.z
		yaw = lerp_angle(yaw, atan2(dir.x, dir.z), clampf(delta * 10.0, 0.0, 1.0))
		_moving = true
	elif target:
		var to := target.position - position
		yaw = lerp_angle(yaw, atan2(to.x, to.z), clampf(delta * 12.0, 0.0, 1.0))
		if cd <= 0.0:
			_attack(target)
	position.y = float(world.call("height_at", position.x, position.z))
	rotation.y = yaw
	var vv = Vroid.of(model)
	if vv:
		vv.set("sheath_goal", 0.0 if target or _busy > 0.0 else 1.0)
	if _busy <= 0.0:
		if _moving:
			Chars.play_any(anim, ["Running_A", "Running_B"], 0.18)
		else:
			Chars.play_any(anim, ["Idle_Combat", "2H_Melee_Idle", "Idle"] if target else ["Idle"], 0.25)
	# regenerasi pelan di luar pertempuran
	if target == null and hp < max_hp:
		hp = mini(max_hp, hp + maxi(1, int(max_hp * 0.03 * delta)))

func _dist(a: Vector3, b: Vector3) -> float:
	return Vector2(a.x - b.x, a.z - b.z).length()

func _attack(m: Node3D) -> void:
	cd = float(role["period"]) * randf_range(0.9, 1.1)
	_busy = 0.45
	var atks: Array = role["atk"]
	Chars.play_any(anim, [atks[randi() % atks.size()]], 0.08, 1.2, true)
	Snd.any("swing", 3, position, -7.0)
	Snd.voice(_voice(), "atk", position, 0.22)
	var dmg := maxi(1, int(atk * randf_range(0.85, 1.15)))
	var crit := randf() < 0.1
	if crit:
		dmg = int(dmg * 1.6)
	# Penjaga memancing serangan monster
	if kind == "TANK" and taunt_cd <= 0.0:
		m.set("foe", self)
		taunt_cd = 6.0
		fx.call("number", position + Vector3(0, 2.4, 0), Bridge.t("PROVOKASI"), 4)
	elif m.get("foe") == null and randf() < 0.2:
		m.set("foe", self)
	var shot := str(role["shot"])
	if shot == "":
		fx.call("slash", position + Vector3(0, 1.0, 0), yaw, role["col"], 1.6)
		_deal(m, dmg, crit)
	else:
		var tgt := m
		fx.call("shot", position + Vector3(0, 1.3, 0), m.position + Vector3(0, float(m.get("height")) * 0.6, 0), shot,
			func(): _deal(tgt, dmg, crit))

func _deal(m: Node3D, dmg: int, crit: bool) -> void:
	if not is_instance_valid(m) or not bool(m.get("alive")):
		return
	if m.call("take_damage", dmg, crit, position):
		main.call("on_kill", m)

func _try_heal(p: Node3D) -> void:
	var who: Node3D = null
	var low := 0.7
	if bool(p.get("alive")):
		var pr := float(p.get("hp")) / float(maxi(int(p.get("max_hp")), 1))
		if pr < low:
			low = pr
			who = p
	for a in main.get("allies"):
		var an := a as Node3D
		if bool(an.get("alive")) and float(an.call("ratio")) < low:
			low = float(an.call("ratio"))
			who = an
	if who == null:
		return
	heal_cd = 4.5
	_busy = 0.6
	Chars.play_any(anim, ["Spellcast_Raise", "Spellcast_Shoot"], 0.08, 1.0, true)
	var amt := int(float(who.get("max_hp")) * 0.18) + atk
	who.call("heal", amt)
	fx.call("ring", who.position, Color(0.5, 1.0, 0.6), 1.6, 0.6)

func heal(n: int) -> void:
	if not alive:
		return
	hp = mini(max_hp, hp + n)
	fx.call("number", position + Vector3(0, 2.2, 0), "+%d" % n, 3)

## Dipanggil monster saat menyerang teman ini.
func hurt(dmg: int, from: Vector3) -> void:
	if not alive:
		return
	dmg = maxi(1, dmg - defense / 4)
	if ward_t > Time.get_ticks_msec() / 1000.0 and ward > 0:
		var eat := mini(ward, dmg)
		ward -= eat
		dmg -= eat
		if dmg <= 0:
			return
	hp -= dmg
	fx.call("number", position + Vector3(0, 2.0, 0), str(dmg), 2)
	if hp <= 0:
		hp = 0
		alive = false
		revive_t = 20.0
		target = null
		Chars.play_any(anim, ["Death_A", "Death_B"], 0.1, 1.0, true)
		main.get("hud").call("feed", "✖ %s %s" % [display, Bridge.t("tumbang · bangkit 20 dtk")])
	elif _busy <= 0.0:
		Chars.play_any(anim, ["Hit_A", "Hit_B"], 0.05, 1.3, true)

func _voice() -> String:
	return Snd.voice_of(str(info.get("name", info.get("id", ""))), str((info.get("look", {}) as Dictionary).get("gender", "MALE")) == "FEMALE")
