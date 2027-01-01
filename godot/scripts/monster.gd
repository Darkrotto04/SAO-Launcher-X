extends Node3D
## Monster dunia 3D. Sebagian boss Floor 1 memakai boss_rig.gd,
## monster lain dari mob_rig.gd (model pahatan bertekstur), serigala dari wolf.gd, peri gelap dari vroid.gd.
## AI: diam/berkeliaran → kejar → serang (ayunan) → kembali ke wilayah; boss memakai skill area bertelegraf.
const Snd = preload("res://scripts/sound.gd")

const Chars = preload("res://scripts/chars.gd")
const BossRig = preload("res://scripts/boss_rig.gd")
const MobRig = preload("res://scripts/mob_rig.gd")
const Vroid = preload("res://scripts/vroid.gd")
var boss: Node3D = null       # badan boss (boss_rig.gd)

var stats: Dictionary = {}
var mob := "boar"
var rank := 0              # 0 biasa, 1 mini boss, 2 boss utama
var level := 1
var hp := 1
var max_hp := 1
var atk := 1
var defense := 0
var radius := 0.8
var height := 1.6
var alive := true
var state := "idle"
var home := Vector3.ZERO
var yaw := 0.0
var speed := 4.0
var aggro_r := 14.0
var leash := 45.0
var attack_cd := 0.0
var skill_cd := 5.0
var windup := -1.0
var hurt_t := 0.0
var dead_t := 0.0
var respawn_in := 0.0
var wander_t := 0.0
var wander_to := Vector3.ZERO
var enraged := false
var phase := 0.0
var walk_amt := 0.0
var engaged := false
var foe: Node3D = null       # teman party yang sedang diincar (taunt / memukul monster ini)
# status dari skill pemain
var stun_t := 0.0
var slow_t := 0.0
var poison_t := 0.0
var poison_dps := 0
var _poison_tick := 0.0
# skill (mobfx.gd): id bertambah tiap skill atau saat dihentikan, sehingga sisa jadwal lama batal sendiri
const MobFx = preload("res://scripts/mobfx.gd")
var cast_id := 0
var cast_t := 0.0
var cast_len := 0.0
var cast_mv := ""
var turn := 0
var leap: Array = []       # [asal, tujuan, detik]
var dash: Array = []       # [arah, laju, sisa detik]
var combo := 0             # sisa serangan beruntun
var _pose_k := 0.0

var world: Node3D
var fx: Node3D
var main: Node

var body: Node3D
var model_root: Node3D
var anim: AnimationPlayer
var parts := {}
var hp_bar: MeshInstance3D
var hp_mat: ShaderMaterial
var name_label: Label3D

## kecepatan, jari-jari, tinggi (m) per jenis
const BODY := {
	"boar": [4.6, 0.8, 1.35], "slime": [3.2, 0.8, 1.15], "wolf": [6.0, 0.9, 1.2], "hornet": [5.0, 0.7, 1.95],
	"treant": [2.8, 0.9, 2.6], "kobold": [4.4, 0.6, 1.70], "chief": [4.0, 0.8, 2.15],
	"bull": [6.2, 1.0, 1.95], "toad": [4.2, 0.85, 1.25], "lizard": [4.6, 0.95, 1.15], "scorpion": [5.0, 1.0, 1.9], "taurus": [5.0, 0.75, 2.35], "taurus_king": [5.2, 0.8, 2.6],
	"nepenthes": [3.0, 0.9, 2.2], "wisp": [5.2, 0.6, 1.9], "spider": [5.8, 1.1, 1.5], "gargoyle": [5.4, 0.75, 2.15], "golem": [3.6, 1.1, 2.65], "dark_elf": [5.8, 0.55, 1.85], "nerius": [4.0, 1.1, 3.0],
	"crab": [5.4, 1.05, 1.35], "jelly": [4.6, 0.75, 2.3], "turtle": [3.2, 1.15, 1.75], "sahagin": [5.8, 0.6, 2.05], "serpent": [6.0, 0.85, 2.4], "thalassa": [4.4, 1.3, 3.3],
	"komodo": [5.8, 1.15, 1.55], "arwah": [5.4, 0.65, 2.2], "banaspati": [6.0, 0.8, 2.1], "magma": [4.0, 1.15, 2.7], "dwarapala": [4.4, 1.0, 2.6], "malvegar": [4.6, 1.2, 4.0],
	"wayang": [6.2, 0.75, 2.1], "garuda": [6.4, 0.85, 2.3], "lontar": [5.8, 0.75, 2.0], "pasir": [4.0, 1.2, 2.7], "buto": [4.6, 1.15, 2.7], "kala": [4.8, 1.35, 4.3],
}
## Besar mini boss dan boss utama Floor 2-3 (kali ukuran biasa).
const BIG := {"boar": [2.5, 3.9], "slime": [2.8, 4.4], "hornet": [1.75, 2.7], "treant": [1.5, 2.2], "kobold": [1.5, 2.2], "chief": [1.4, 2.1], "bull": [1.55, 2.2], "toad": [2.0, 2.8], "lizard": [1.9, 2.9], "scorpion": [1.6, 2.4], "taurus": [1.5, 2.3], "taurus_king": [1.5, 2.45], "nepenthes": [1.6, 2.3], "wisp": [1.7, 2.6],
	"spider": [1.8, 2.8], "gargoyle": [1.6, 2.3], "golem": [1.5, 2.2], "dark_elf": [1.4, 2.0], "nerius": [1.6, 2.7],
	"crab": [2.0, 2.9], "jelly": [1.6, 2.4], "turtle": [1.8, 2.6], "sahagin": [1.5, 2.2], "serpent": [1.7, 2.6], "thalassa": [1.6, 2.6],
	"komodo": [1.7, 2.6], "arwah": [1.5, 2.2], "banaspati": [1.6, 2.3], "magma": [1.5, 2.1], "dwarapala": [1.4, 2.0], "malvegar": [1.4, 2.2],
	"wayang": [1.7, 2.4], "garuda": [1.7, 2.6], "lontar": [1.6, 2.3], "pasir": [1.4, 2.0], "buto": [1.5, 2.2], "kala": [1.5, 2.4]}

const BAR_SHADER := """
shader_type spatial;
render_mode unshaded, cull_disabled, depth_test_disabled, shadows_disabled;
uniform float fill = 1.0;
uniform vec4 col : source_color = vec4(0.9, 0.2, 0.2, 1.0);
void vertex() {
	// dekat kamera bilah dikecilkan supaya tidak menutupi layar
	float near = clamp(-(VIEW_MATRIX * MODEL_MATRIX[3]).z / 9.0, 0.05, 1.0);
	MODELVIEW_MATRIX = VIEW_MATRIX * mat4(INV_VIEW_MATRIX[0] * near, INV_VIEW_MATRIX[1] * near, INV_VIEW_MATRIX[2] * near, MODEL_MATRIX[3]);
}
void fragment() {
	float border = step(UV.x, 0.02) + step(0.98, UV.x) + step(UV.y, 0.12) + step(0.88, UV.y);
	vec3 c = UV.x < fill ? col.rgb : vec3(0.12, 0.1, 0.1);
	ALBEDO = mix(c, vec3(0.0), clamp(border, 0.0, 1.0));
	ALPHA = 0.92;
}
"""

func setup(s: Dictionary, pos: Vector3, w: Node3D, f: Node3D, m: Node) -> void:
	stats = s
	world = w
	fx = f
	main = m
	mob = str(s.get("id", "boar"))
	rank = int(s.get("boss", 0))
	level = int(s.get("level", 1))
	max_hp = int(s.get("hp", 60))
	hp = max_hp
	atk = int(s.get("atk", 10))
	defense = int(s.get("def", 2))
	home = pos
	position = pos
	yaw = randf() * TAU
	skill_cd = randf_range(1.5, 3.0) if rank > 0 else 5.0
	var size := 1.0
	if rank == 1:
		size = 1.55
	elif rank == 2:
		size = 2.4
	if BIG.has(mob) and rank > 0:
		size = BIG[mob][rank - 1]
	elif bool(s.get("elite", false)):
		size = 1.28
	var dims: Array = BODY.get(mob, BODY["boar"])
	speed = dims[0]
	radius = dims[1]
	height = dims[2]
	radius *= size
	height *= size
	if rank == 2:
		aggro_r = 26.0
		leash = 60.0
		speed *= 1.25
	elif rank == 1:
		aggro_r = 20.0
		speed *= 1.18
	else:
		speed *= 1.08
	body = Node3D.new()
	add_child(body)
	_build_body(size)
	_build_ui()

# ---------------------------------------------------------------------------
# Tubuh
# ---------------------------------------------------------------------------

func _cyl(top: float, bot: float, h: float) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = top
	c.bottom_radius = bot
	c.height = h
	c.radial_segments = 10
	c.rings = 1
	return c

func _build_body(size: float) -> void:
	model_root = Node3D.new()
	body.add_child(model_root)
	# boss: wujud monster besar berzirah dan bersenjata (boss_rig.gd); monster biasa tetap model lama
	var bname := str(stats.get("name", ""))
	if mob == "dark_elf":
		_build_elf()
		return
	# kepala suku kobold, golem, dan treant purba memakai badan boss_rig.gd; selain itu semua dari mob_rig.gd
	if MobRig.has(mob) and not (rank > 0 and BossRig.has(bname)):
		boss = MobRig.build(mob, height, bname if rank > 0 else "")
		model_root.add_child(boss)
		if rank > 0 or bool(stats.get("elite", false)):
			_aura()
		return
	if rank > 0 and BossRig.has(bname):
		height = clampf(height * 1.35, 3.3, 4.2) if rank == 1 else clampf(height * 1.2, 5.6, 6.6)
		radius = height * 0.32
		var bd: Dictionary = BossRig.build(bname, height)
		boss = bd["root"]
		model_root.add_child(boss)
		anim = bd["anim"]
		_own_anim = bool(bd["own"])
		_play(["Idle", "Idle_B"])
		_aura()
		return
	if mob == "wolf":
		# serigala berbulu (wolf.gd); elite lebih besar dan gelap
		var elite := bool(stats.get("elite", false)) or rank > 0
		var wd: Dictionary = load("res://scripts/wolf.gd").make(height * (1.12 if elite else 1.0), "ELITE" if elite else "DIRE")
		if not wd.is_empty():
			model_root.add_child(wd["root"])
			anim = wd["anim"]
			_own_anim = true
			_beast_anim = true
			if elite:
				_aura()
			return
	if rank > 0:
		_aura()

## Peri gelap: model anime berkulit ungu; boss memakai zirah lengkap.
func _build_elf() -> void:
	var bname := str(stats.get("name", ""))
	var r := RandomNumberGenerator.new()
	r.seed = hash(home) if rank == 0 else hash(bname)
	var female := r.randf() < 0.5 if rank == 0 else bname.contains("Pemanah") or bname.contains("Druid")
	var cls: String = ["SWORDSMAN", "ASSASSIN", "KNIGHT"][r.randi() % 3] if rank == 0 else ("MAGE" if bname.contains("Druid") else ("ASSASSIN" if bname.contains("Pemanah") else "SWORDSMAN"))
	var lk := {"gender": "FEMALE" if female else "MALE", "race": "ELF", "skin": ["8F7FA8", "7C6E98", "A08FB4"][r.randi() % 3], "hair": ["E8E6F0", "C9CED6", "D8C8F0", "3A2A5A"][r.randi() % 4],
		"eye": "C2185B", "outfit": "22182E" if rank < 2 else "4A1030", "style": (["LONG", "PONYTAIL", "SHOULDER"] if female else ["MEDIUM", "LONG", "SHORT"])[r.randi() % 3], "eyeStyle": "SHARP", "expression": "ANGRY",
		"face": "SLIM", "body": "IDEAL" if rank < 2 else "MUSCULAR", "tallness": "MEDIUM", "beard": "NONE"}
	var cd: Dictionary = load("res://scripts/player.gd").CLASSES[cls]
	var d: Dictionary = Vroid.build(cd, cls, lk, height)
	if d["root"] == null:
		return
	model_root.add_child(d["root"])
	anim = d["anim"]
	var vr = Vroid.of(d["root"])
	if vr:
		vr.set("npc", rank == 0)
		if rank > 0:
			vr.call("set_gear", {"HEAD": "MYTH" if rank == 2 else "EPIC", "ARMOR": "MYTH" if rank == 2 else "EPIC", "BOOTS": "EPIC", "WEAPON": "EPIC"}, [] if rank == 2 else ["HEAD"], cls)
	else:
		Chars.tint(d["meshes"], Color(0.62, 0.52, 0.80))
	_play(["Idle", "Idle_B"])
	if rank > 0 or bool(stats.get("elite", false)):
		_aura()

## Animasi menurut nama KayKit; monster hutan punya empat animasi sendiri.
var _own_anim := false
var _beast_anim := false      # rangka hewan: Idle, Walk, Gallop, Attack; mati = rebah
const OWN := {"Idle": "Idle", "Walk": "Walk", "Runn": "Walk", "1H_M": "Attack", "2H_M": "Attack", "Unar": "Attack", "Spel": "Attack", "Deat": "Dying", "Hit_": ""}

func _play(list: Array, blend := 0.2, spd := 1.0, restart := false) -> void:
	if anim == null:
		return
	if _beast_anim:
		var a: String = {"Idle": "Idle", "Walk": "Walk", "Runn": "Gallop", "1H_M": "Attack", "2H_M": "Attack", "Unar": "Attack", "Spel": "Attack"}.get(str(list[0]).substr(0, 4), "")
		if a != "" and (restart or anim.current_animation != a):
			anim.play(a, blend, 1.0 if a == "Idle" else 1.25 if a == "Gallop" else spd)
		return
	if _own_anim:
		var n: String = OWN.get(str(list[0]).substr(0, 4), "Idle")
		if n != "" and anim.has_animation(n) and (restart or anim.current_animation != n):
			anim.play(n, blend, spd)
		return
	Chars.play_any(anim, list, blend, spd, restart)

func _aura() -> void:
	# aura boss
	var aura := MeshInstance3D.new()
	var cm := _cyl(radius * 1.3, radius * 1.3, 0.04)
	var am := StandardMaterial3D.new()
	am.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	am.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	am.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	am.albedo_color = Color(1.0, 0.45, 0.1, 0.35) if rank == 2 else Color(0.8, 0.3, 1.0, 0.3)
	cm.material = am
	aura.mesh = cm
	aura.position.y = 0.08
	aura.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	body.add_child(aura)
	parts["aura"] = aura

func _build_ui() -> void:
	var top := height + 0.5
	hp_bar = MeshInstance3D.new()
	var q := QuadMesh.new()
	q.size = Vector2(1.6 if rank == 0 else 2.6, 0.16 if rank == 0 else 0.24)
	var sh := Shader.new()
	sh.code = BAR_SHADER
	hp_mat = ShaderMaterial.new()
	hp_mat.shader = sh
	hp_mat.set_shader_parameter("col", Color(0.95, 0.25, 0.2) if rank == 0 else (Color(1.0, 0.5, 0.1) if rank == 2 else Color(0.8, 0.35, 1.0)))
	q.material = hp_mat
	hp_bar.mesh = q
	hp_bar.position.y = top
	hp_bar.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	hp_bar.visible = false
	add_child(hp_bar)
	name_label = Label3D.new()
	var tag := ""
	if rank == 1:
		tag = "★ "
	elif rank == 2:
		tag = "♛ "
	elif bool(stats.get("elite", false)):
		tag = "★ Elite "
	name_label.text = "%sLv%d %s" % [tag, level, Bridge.t(str(stats.get("name", mob)))]
	name_label.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	name_label.fixed_size = true
	name_label.pixel_size = 0.0007
	name_label.font_size = 48
	name_label.outline_size = 12
	name_label.modulate = (Color(1.0, 0.55, 0.95) if stats.get("elite", false) else Color(1, 1, 1)) if rank == 0 else (Color(1.0, 0.7, 0.3) if rank == 2 else Color(0.9, 0.7, 1.0))
	name_label.position.y = top + 0.35
	add_child(name_label)

# ---------------------------------------------------------------------------
# AI
# ---------------------------------------------------------------------------

func flat_dist(p: Vector3) -> float:
	return Vector2(position.x - p.x, position.z - p.z).length()

func update(delta: float, player: Node3D) -> void:
	phase += delta
	if not alive:
		_update_dead(delta)
		return
	attack_cd -= delta
	skill_cd -= delta
	hurt_t = maxf(hurt_t - delta, 0.0)
	slow_t = maxf(slow_t - delta, 0.0)
	if poison_t > 0.0:
		poison_t -= delta
		_poison_tick -= delta
		if _poison_tick <= 0.0:
			_poison_tick = 1.0
			if take_damage(maxi(1, poison_dps), false, position):
				main.call("on_kill", self)
				return
	if stun_t > 0.0:
		stun_t -= delta
		windup = -1.0
		if cast_t > 0.0 and int(stats.get("final", 0)) == 0:
			_stop_cast(true)      # skill mini boss dan boss lapangan bisa digagalkan
		position.y = world.call("height_at", position.x, position.z)
		_animate(delta, false)
		return
	# incar teman party bila ia memancing/memukul dan masih dekat; selain itu pemain
	if foe != null and (not is_instance_valid(foe) or not bool(foe.get("alive")) or flat_dist(foe.position) > 16.0):
		foe = null
	var real_player: Node3D = player
	if foe != null and state != "return":
		player = foe
		if state == "idle":
			state = "chase"
			if not engaged:
				Snd.mob(self, "roar" if rank > 0 else "atk", 1.0 if rank > 0 else 0.5)
			engaged = true
	if cast_t > 0.0:
		_casting(delta, real_player)
		return
	# pemain yang terbang tidak terkejar
	var p_alive: bool = player.get("alive") and not (foe == null and player.get("flying") == true)
	var d := flat_dist(player.position)
	var from_home := flat_dist(home)
	var moving := false
	match state:
		"idle":
			wander_t -= delta
			if wander_t <= 0.0:
				wander_t = randf_range(2.5, 6.0)
				var a := randf() * TAU
				var r := randf_range(2.0, 9.0)
				wander_to = home + Vector3(cos(a) * r, 0, sin(a) * r)
			if flat_dist(wander_to) > 0.8:
				moving = _step_toward(wander_to, speed * 0.35, delta)
			if p_alive and d < aggro_r and not main.call("in_safe_zone", player.position):
				state = "chase"
				if not engaged:
					Snd.mob(self, "roar" if rank > 0 else "atk", 1.0 if rank > 0 else 0.5)
				engaged = true
		"chase":
			if not p_alive or from_home > leash or main.call("in_safe_zone", player.position):
				state = "return"
			elif d <= radius + 1.6:
				_face(player.position, delta * 14.0)
				if attack_cd <= 0.0 and windup < 0.0:
					windup = _wind_len()
					_play_attack()
			else:
				moving = _step_toward(player.position, speed * (1.3 if enraged else 1.0) * (0.5 if slow_t > 0.0 else 1.0), delta)
			if rank > 0 and skill_cd <= 0.0 and windup < 0.0 and d < 18.0 and p_alive:
				_cast_skill(player)
				if cast_t > 0.0:
					_casting(0.0, real_player)
					return
		"return":
			moving = _step_toward(home, speed * 1.2, delta)
			hp = mini(max_hp, hp + int(max_hp * 0.25 * delta) + 1)
			if from_home < 2.0:
				state = "idle"
				stage = 0
				engaged = false
				hp = max_hp
	if windup >= 0.0:
		windup -= delta
		if windup < 0.0:
			# boss menyerang beruntun 2-3 kali, lalu jeda sebentar
			if combo > 0:
				combo -= 1
				attack_cd = 0.16
			else:
				combo = 0 if rank == 0 else (randi() % 2 if rank == 1 else 1 + randi() % 2)
				attack_cd = (1.35 if rank == 0 else 1.0) * (0.7 if enraged else 1.0)
			var mf: Node3D = main.call("mobfx")
			if flat_dist(real_player.position) < 30.0:
				mf.call("swipe", self, rank > 0 and combo == 0)
			if p_alive and flat_dist(player.position) <= radius + 2.3:
				player.call("hurt", _roll_damage(1.0 if rank == 0 else 0.8), position)
	if rank == 2 and not enraged and hp < max_hp / 2:
		enraged = true
		fx.call("number", position + Vector3(0, height + 1.5, 0), "ENRAGE!", 2)
		skill_cd = minf(skill_cd, 1.0)
		if int(stats.get("final", 0)) == 0:
			_roar(false)
	_final_phase()
	walk_amt = lerpf(walk_amt, 1.0 if moving else 0.0, clampf(delta * 8.0, 0.0, 1.0))
	position.y = world.call("height_at", position.x, position.z)
	rotation.y = yaw
	_animate(delta, moving)
	if player != real_player:
		player = real_player
		d = flat_dist(player.position)
	hp_bar.visible = (engaged or hp < max_hp) and d < 40.0
	# nama hanya untuk monster dekat (boss lebih jauh) agar tidak bertumpuk
	name_label.visible = d < (45.0 if rank > 0 else 22.0)
	hp_mat.set_shader_parameter("fill", float(hp) / float(max_hp))

## Boss lantai: tiap fase (HP 75/50/25% atau 66/33%) memanggil pengawal; fase akhir Nerius memulihkan diri sekali.
var stage := 0
var summoned := false
func _final_phase() -> void:
	var n := int(stats.get("final", 0))
	if n <= 0:
		return
	var st := clampi(int(floor((1.0 - float(hp) / float(max_hp)) * n)), 0, n - 1)
	if st <= stage:
		return
	stage = st
	skill_cd = 0.6
	fx.call("number", position + Vector3(0, height + 1.5, 0), "%s %d" % [Bridge.t("FASE"), stage + 1], 2)
	_roar(stage == n - 1)
	var guard := "golem"
	match mob:
		"taurus_king": guard = "taurus"
		"nerius": guard = "dark_elf" if stage == 1 else "golem"
		"kala": guard = ["wayang", "lontar", "buto"][clampi(stage - 1, 0, 2)]
		"malvegar": guard = ["arwah", "banaspati", "dwarapala"][clampi(stage - 1, 0, 2)]
		"thalassa": guard = ["sahagin", "jelly", "serpent"][clampi(stage - 1, 0, 2)]
	main.call("summon", guard, 2 + stage, position, level - 2)
	if stage == n - 1 and mob in ["nerius", "thalassa", "malvegar", "kala"]:
		hp = mini(max_hp, hp + int(max_hp * 0.04))

## Efek status dari skill: "stun", "slow", "poison" (dps per detik selama dur).
func apply_status(kind: String, dur: float, dps := 0) -> void:
	if not alive:
		return
	match kind:
		"stun":
			# boss hanya terkena setengah durasi
			stun_t = maxf(stun_t, dur * (0.5 if rank > 0 else 1.0))
			fx.call("number", position + Vector3(0, height + 1.0, 0), Bridge.t("PINGSAN"), 4)
		"slow":
			slow_t = maxf(slow_t, dur)
		"poison":
			poison_t = maxf(poison_t, dur)
			poison_dps = maxi(poison_dps, dps)
			_poison_tick = minf(_poison_tick, 1.0)
	engaged = true
	if state == "idle":
		state = "chase"

func _roll_damage(mul: float) -> int:
	var pdef: int = int(main.get("p_def"))
	return maxi(1, int((atk * mul - pdef * 0.5) * randf_range(0.9, 1.1)))

func _face(target: Vector3, k: float) -> void:
	var want := atan2(target.x - position.x, target.z - position.z)
	yaw = lerp_angle(yaw, want, clampf(k, 0.0, 1.0))

func _step_toward(target: Vector3, spd: float, delta: float) -> bool:
	var dir := Vector2(target.x - position.x, target.z - position.z)
	if dir.length() < 0.05:
		return false
	dir = dir.normalized()
	var step := dir * spd * delta
	var np := Vector2(position.x, position.z) + step
	var blocked: bool = world.call("blocked_by_solid", np, radius * 0.7)
	if blocked:
		# meluncur di sepanjang dinding, atau belok mengitari rintangan
		var slid: Vector2 = world.call("push_out", np, radius * 0.7)
		if slid.distance_to(Vector2(position.x, position.z)) > step.length() * 0.35 and (slid - Vector2(position.x, position.z)).dot(dir) > 0.0 and world.call("walkable", slid.x, slid.y):
			np = slid
			blocked = false
	if blocked:
		for ang in [0.8, -0.8, 1.5, -1.5]:
			var alt := Vector2(position.x, position.z) + step.rotated(ang)
			if not world.call("blocked_by_solid", alt, radius * 0.7) and world.call("walkable", alt.x, alt.y):
				np = alt
				blocked = false
				break
	np = world.call("push_dynamic", np, radius * 0.75, self)
	if blocked or not world.call("walkable", np.x, np.y) or world.call("blocked_by_solid", np, radius * 0.5):
		return false
	position.x = np.x
	position.z = np.y
	_face(Vector3(np.x, 0, np.y) + Vector3(step.x, 0, step.y) * 10.0, delta * 8.0)
	return true

## Lama ancang-ancang serangan biasa.
func _wind_len() -> float:
	return 0.30 if rank == 0 else (0.36 if combo == 0 else 0.26)

func _cast_skill(player: Node3D) -> void:
	var mv := MobFx.pick(self, flat_dist(player.position))
	if mv == "":
		skill_cd = 0.4
		return
	skill_cd = (5.5 if rank == 2 else 7.5) * (0.7 if enraged else 1.0) * (1.0 - 0.08 * stage)
	cast_id += 1
	cast_mv = mv
	leap = []
	dash = []
	windup = -1.0
	yaw = atan2(player.position.x - position.x, player.position.z - position.z)
	cast_len = float(main.call("mobfx").call("cast", self, mv, player))
	cast_t = cast_len
	_play({"SPIN": ["2H_Melee_Attack_Spin", "2H_Melee_Attack_Spinning"], "CLEAVE": ["2H_Melee_Attack_Slice", "1H_Melee_Attack_Slice_Diagonal"], "LEAP": ["1H_Melee_Attack_Jump_Chop", "2H_Melee_Attack_Chop"],
		"SLAM": ["2H_Melee_Attack_Chop", "1H_Melee_Attack_Chop"], "CHARGE": ["Running_B", "Running_A"]}.get(mv, ["Spellcast_Raise", "1H_Melee_Attack_Chop"]), 0.1, 0.8, true)

func _stop_cast(tell := false) -> void:
	cast_id += 1
	cast_t = 0.0
	leap = []
	dash = []
	body.position = Vector3.ZERO
	body.rotation = Vector3.ZERO
	body.scale = Vector3.ONE
	skill_cd = maxf(skill_cd, 3.0)
	if tell:
		fx.call("number", position + Vector3(0, height + 1.3, 0), Bridge.t("SKILL GAGAL"), 3)

func _roar(big: bool) -> void:
	_stop_cast()
	cast_mv = "ROAR"
	cast_len = 1.1
	cast_t = 1.1
	skill_cd = 0.3
	main.call("mobfx").call("roar", self, big)
	_play(["Cheer", "Spellcast_Raise", "1H_Melee_Attack_Chop"], 0.1, 1.0, true)

## Selama skill: badan mengikuti ancang-ancang, lompatan, terjangan, atau putaran.
func _casting(delta: float, pl: Node3D) -> void:
	cast_t -= delta
	var t := cast_len - cast_t
	var up := 0.0
	if not leap.is_empty():
		var full: float = leap[2]
		var start := full * 0.32
		var k := clampf((t - start) / (full - start), 0.0, 1.0)
		var at: Vector3 = (leap[0] as Vector3).lerp(leap[1], smoothstep(0.0, 1.0, k))
		position.x = at.x
		position.z = at.z
		up = sin(k * PI) * (4.0 + height * 0.5)
	if not dash.is_empty():
		# menerjang menembus kerumunan; hanya dinding, rumah, dan air yang menahan
		var np := Vector2(position.x, position.z) + Vector2(dash[0].x, dash[0].z) * float(dash[1]) * delta
		if world.call("walkable", np.x, np.y) and not world.call("blocked_by_solid", np, radius * 0.5):
			position.x = np.x
			position.z = np.y
		dash[2] = float(dash[2]) - delta
		if float(dash[2]) <= 0.0:
			dash = []
	position.y = world.call("height_at", position.x, position.z)
	rotation.y = yaw
	_cast_pose(t, up)
	if rank == 2 and not enraged and hp < max_hp / 2:
		enraged = true
	hp_bar.visible = true
	hp_mat.set_shader_parameter("fill", float(hp) / float(max_hp))
	name_label.visible = flat_dist(pl.position) < 45.0
	if cast_t <= 0.0:
		cast_t = 0.0
		leap = []
		dash = []
		attack_cd = 0.35
		body.position = Vector3.ZERO
		body.rotation = Vector3.ZERO
		body.scale = Vector3.ONE

## Gerak seluruh badan untuk tiap skill, berlaku untuk semua rangka; lengan dan kepala ikut lewat nilai ayunan rangka.
func _cast_pose(t: float, up: float) -> void:
	var k := clampf(t / maxf(cast_len, 0.1), 0.0, 1.0)
	var rot := Vector3.ZERO
	var pos := Vector3(0, up, 0)
	var sc := Vector3.ONE
	var wind := 0.0
	var shake := 0.0
	var run := 0.0
	match cast_mv:
		"SLAM":
			# bangkit tinggi, menahan, lalu menghujam
			var hit := 0.62 if not enraged else 0.45
			var rise := smoothstep(0.0, hit * 0.75, k)
			var drop := smoothstep(hit * 0.90, hit, k)
			rot.x = -0.42 * rise * (1.0 - drop) + 0.30 * drop * (1.0 - smoothstep(hit, hit + 0.3, k))
			pos.y += height * 0.22 * rise * (1.0 - drop)
			sc.y = 1.0 - 0.16 * drop * (1.0 - smoothstep(hit, hit + 0.25, k))
			wind = 0.5 * rise * (1.0 - drop) + drop * (1.0 - smoothstep(hit, 1.0, k))
			shake = rise * (1.0 - drop) * 0.5
		"LEAP":
			var crouch := smoothstep(0.0, 0.14, k) * (1.0 - smoothstep(0.20, 0.26, k))
			sc.y = 1.0 - 0.22 * crouch
			rot.x = 0.15 * crouch - clampf(up * 0.06, 0.0, 0.35) + 0.25 * smoothstep(0.55, 0.70, k) * (1.0 - smoothstep(0.74, 1.0, k))
			wind = 0.45 if up > 0.2 else 0.0
			wind += smoothstep(0.62, 0.70, k) * (1.0 - smoothstep(0.75, 1.0, k))
		"CHARGE":
			if dash.is_empty():
				rot.x = -0.14 * smoothstep(0.0, 0.3, k)
				pos.z = -0.5 * smoothstep(0.0, 0.3, k) * (1.0 - smoothstep(0.55, 0.6, k))
				shake = 0.8
				wind = 0.35
			else:
				rot.x = 0.28
				wind = 0.9
				run = 1.0
		"CLEAVE":
			# memutar badan ke belakang, lalu menyapu ke depan; berulang sebanyak tebasannya
			var n := 1 if rank < 2 else (3 if enraged else 2)
			var one := (cast_len - 0.35) / n
			var i := mini(int(t / one), n - 1)
			var u := clampf(t / one - i, 0.0, 1.0) if t < one * n else 1.0
			var side := 1.0 if i % 2 == 0 else -1.0
			rot.y = side * (-0.95 * smoothstep(0.0, 0.55, u) + 2.0 * smoothstep(0.72, 0.90, u) - 1.05 * smoothstep(0.92, 1.0, u))
			rot.x = 0.16 * smoothstep(0.72, 0.9, u)
			wind = 0.5 * smoothstep(0.0, 0.5, u) + 0.5 * smoothstep(0.72, 0.88, u) - smoothstep(0.92, 1.0, u)
		"SPIN":
			var a := smoothstep(0.42, 0.50, k) * (1.0 - smoothstep(0.86, 0.95, k))
			rot.y = -0.8 * smoothstep(0.0, 0.35, k) * (1.0 - a) + (t * 15.0 if a > 0.01 else 0.0) * (1.0 if k < 0.95 else 0.0)
			rot.z = 0.12 * a
			pos.y += 0.25 * a
			wind = 0.4 + 0.4 * a
		"BREATH":
			var inh := smoothstep(0.0, 0.38, k)
			var blow := smoothstep(0.42, 0.50, k) * (1.0 - smoothstep(0.86, 1.0, k))
			rot.x = -0.30 * inh * (1.0 - blow) + 0.22 * blow
			rot.y = sin(t * 7.0) * 0.16 * blow
			sc = Vector3(1.0 + 0.06 * inh * (1.0 - blow), 1.0, 1.0 + 0.06 * inh * (1.0 - blow))
			wind = 0.45 * inh + 0.5 * blow
			shake = blow
		"ROAR":
			var a := smoothstep(0.0, 0.2, k) * (1.0 - smoothstep(0.8, 1.0, k))
			rot.x = -0.35 * a
			pos.y += height * 0.06 * a
			sc = Vector3.ONE * (1.0 + 0.10 * a)
			wind = 0.5 * a
			shake = a * 1.4
		_:
			# merapal: melayang sedikit, bergetar, lalu mendorong ke depan
			var a := smoothstep(0.0, 0.25, k) * (1.0 - smoothstep(0.85, 1.0, k))
			rot.x = -0.20 * a + 0.28 * sin(clampf((fmod(t, 0.44)) / 0.44, 0.0, 1.0) * PI) * a * (1.0 if cast_mv == "VOLLEY" else 0.25)
			pos.y += height * (0.10 if cast_mv != "ULT" else 0.28) * a + sin(t * 5.0) * 0.08 * a
			wind = a * (0.5 + 0.35 * sin(t * 9.0))
			shake = a * (0.4 if cast_mv != "ULT" else 1.2)
			if cast_mv == "ULT":
				sc = Vector3.ONE * (1.0 + 0.14 * a)
	pos.x += sin(t * 61.0) * 0.035 * shake
	pos.z += cos(t * 53.0) * 0.035 * shake
	body.position = pos
	body.rotation = rot
	body.scale = sc
	if boss and anim == null:
		boss.set("run", run > 0.0)
		boss.set("hurt", clampf(hurt_t / 0.18, 0.0, 1.0))
		boss.call("animate", phase, phase * speed * 2.6, run, clampf(wind, 0.0, 1.0))
	elif anim and not anim.is_playing():
		_play(["Idle_Combat", "Idle"], 0.2)
	if parts.has("aura"):
		(parts["aura"] as Node3D).rotation.y += 0.05
	_hurt_flash()

func _play_attack() -> void:
	if anim:
		var l := ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Slice_Horizontal", "1H_Melee_Attack_Stab"]
		_play([l[randi() % l.size()], l[0], "Unarmed_Melee_Attack_Punch_A"], 0.06, 1.7, true)

# ---------------------------------------------------------------------------
# Damage & kematian
# ---------------------------------------------------------------------------

## Kembalikan true bila monster mati karena serangan ini.
func take_damage(amount: int, crit: bool, from: Vector3) -> bool:
	if not alive:
		return false
	hp -= amount
	hurt_t = 0.18
	Snd.any("crit" if crit else "hit", 2 if crit else 3, position + Vector3(0, 1, 0), 0.0 if crit else -2.0, clampf(1.2 - height * 0.08, 0.75, 1.15))
	if hp <= 0:
		Snd.mob(self, "die")
	elif rank > 0 and not engaged:
		Snd.mob(self, "roar")
	else:
		Snd.mob(self, "hurt", 0.3)
	engaged = true
	if state == "idle":
		state = "chase"
	fx.call("number", position + Vector3(0, height * 0.8, 0), str(amount), 1 if crit else 0)
	# dorongan kecil (monster biasa)
	if rank == 0:
		var push := Vector2(position.x - from.x, position.z - from.z).normalized() * 0.4
		var np := Vector2(position.x, position.z) + push
		if world.call("walkable", np.x, np.y) and not world.call("blocked_by_solid", np, radius * 0.6):
			position.x = np.x
			position.z = np.y
	if hp <= 0:
		hp = 0
		_stop_cast()
		alive = false
		state = "dead"
		dead_t = 0.0
		respawn_in = 1e9 if summoned or stats.has("sid") else 90.0 if rank == 2 else (45.0 if rank == 1 else 18.0)
		hp_bar.visible = false
		name_label.visible = false
		_play(["Death_A", "Death_B"], 0.1, 1.0, true)
		fx.call("burst", position + Vector3(0, height * 0.5, 0), Color(0.6, 0.85, 1.0), 28, 6.0)
		return true
	if anim and windup < 0.0 and cast_t <= 0.0:
		_play(["Hit_A", "Hit_B"], 0.05, 1.4, true)
	return false

func _update_dead(delta: float) -> void:
	dead_t += delta
	if dead_t < 1.6:
		if anim == null or _beast_anim:
			if _beast_anim:
				anim.pause()
			# runtuh & tenggelam
			body.rotation.z = lerpf(body.rotation.z, PI * 0.5, clampf(delta * 6.0, 0.0, 1.0))
		body.position.y = -maxf(0.0, dead_t - 0.9) * height * 0.8
	else:
		body.visible = false
	respawn_in -= delta
	if respawn_in <= 0.0:
		var p: Node3D = main.get("player")
		if p and flat_dist(p.position) > 28.0:
			_revive()
		else:
			respawn_in = 4.0

func _revive() -> void:
	alive = true
	stun_t = 0.0
	slow_t = 0.0
	poison_t = 0.0
	hp = max_hp
	state = "idle"
	enraged = false
	stage = 0
	combo = 0
	_stop_cast()
	engaged = false
	windup = -1.0
	position = home
	body.visible = true
	body.position = Vector3.ZERO
	body.rotation = Vector3.ZERO
	name_label.visible = true
	_play(["Idle", "Idle_B"], 0.0)

# ---------------------------------------------------------------------------
# Animasi
# ---------------------------------------------------------------------------

func _animate(delta: float, moving: bool) -> void:
	if anim:
		if windup < 0.0 and hurt_t <= 0.0 and not anim.current_animation.contains("Attack") and not anim.current_animation.begins_with("Hit") and not anim.current_animation.contains("Spell"):
			if moving and state == "chase":
				_play(["Running_A", "Running_B", "Walking_A"], 0.2, 1.1)
			elif moving:
				_play(["Walking_D_Skeletons", "Walking_A", "Walking_B"], 0.2)
			else:
				_play(["Idle_Combat", "Idle"] if state == "chase" else ["Idle", "Idle_B"], 0.25)
		elif not anim.is_playing():
			_play(["Idle"], 0.2)
		_hurt_flash()
		return
	var w := walk_amt
	var cyc := phase * (speed * 2.2 if state == "chase" else speed * 1.4)
	var wind := 0.0
	if windup >= 0.0:
		wind = sin(clampf(1.0 - windup / _wind_len(), 0.0, 1.0) * PI)
	if boss:
		boss.set("run", state == "chase")
		boss.set("hurt", clampf(hurt_t / 0.18, 0.0, 1.0))
		boss.call("animate", phase, cyc, w, wind)
		if parts.has("aura"):
			(parts["aura"] as Node3D).rotation.y += delta * 2.0
		_hurt_flash()
		return
	if parts.has("aura"):
		(parts["aura"] as Node3D).rotation.y += delta * 2.0
	_hurt_flash()

func _hurt_flash() -> void:
	var k := 1.0 + hurt_t * (0.5 if boss else 2.5)
	model_root.scale = model_root.scale.lerp(Vector3.ONE * k, 0.5)
