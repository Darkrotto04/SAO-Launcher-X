extends "res://scripts/monster.gd"
## Petarung duel dan perang guild: pemain NPC dengan kelas dan skill, prajurit kecil, menara, dan inti markas.
## Turunan monster.gd supaya bisa dibidik, diserang, dan terkena status dari skill pemain seperti monster.
## team 1 = lawan pemain (ada di main.monsters), team 0 = pihak pemain. Pengaturnya duel.gd.

const CharViewS = preload("res://scripts/charview.gd")
const Costume = preload("res://scripts/costume.gd")
const War = preload("res://scripts/warland.gd")
const SurfS = preload("res://scripts/surf.gd")
## jangkauan, jeda serang, pengali, animasi, peluru
const KITS := {
	"SWORDSMAN": {"range": 2.5, "period": 0.80, "mul": 1.0, "anim": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice"], "shot": "", "skills": [["LEAP", 7.0], ["SPIN", 10.0]], "el": "wind"},
	"KNIGHT": {"range": 2.3, "period": 0.95, "mul": 0.9, "anim": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal"], "shot": "", "skills": [["CHARGE", 8.0], ["GUARD", 12.0]], "el": "stone"},
	"ASSASSIN": {"range": 2.1, "period": 0.58, "mul": 0.75, "anim": ["1H_Melee_Attack_Stab", "1H_Melee_Attack_Slice_Horizontal"], "shot": "", "skills": [["BLINK", 6.5], ["SPIN", 11.0]], "el": "dark"},
	"ARCHER": {"range": 15.0, "period": 0.95, "mul": 0.95, "anim": ["2H_Ranged_Shoot"], "shot": "arrow", "skills": [["VOLLEY", 6.0], ["RAIN", 9.0]], "el": "wind"},
	"MAGE": {"range": 14.0, "period": 1.30, "mul": 1.25, "anim": ["Spellcast_Shoot"], "shot": "orb", "skills": [["RAIN", 6.5], ["NOVA", 11.0]], "el": "fire"},
	"CLERIC": {"range": 13.0, "period": 1.20, "mul": 0.85, "anim": ["Spellcast_Shoot"], "shot": "holy", "skills": [["HEAL", 9.0], ["RAIN", 9.0]], "el": "volt"},
}
const TEAM_COL := [Color(0.35, 0.68, 1.0), Color(1.0, 0.36, 0.28)]

var duel: RefCounted
var team := 1
var role := "HERO"                # HERO, MINION, TOWER, CORE
var cls := "KNIGHT"
var kit: Dictionary = {}
var tgt: Node3D = null
var lane := ""
var lane_t := 0.0                 # kemajuan di jalur, 0..1 dari markas sendiri
var order := 0                    # urutan menara dari dalam (0) ke luar
var back_t := 0.0                 # waktu bangkit
var kills := 0
var guard_t := 0.0
var _scan := 0.0
var _cds: Array = []
var _acts: Array = []             # [detik, Callable]
var _fleeing := false
var _ring: MeshInstance3D
var _ring_mat: ShaderMaterial
var _streak := 0
var _strafe := 1.0
var _wall: Array = []

func setup(s: Dictionary, pos: Vector3, w: Node3D, f: Node3D, m: Node) -> void:
	stats = s
	world = w
	fx = f
	main = m
	duel = s["mgr"]
	team = int(s["team"])
	role = str(s["role"])
	mob = "kobold" if role == "MINION" else "dark_elf"      # hanya untuk pilihan suara (sound.gd)
	cls = str(s.get("cls", "KNIGHT"))
	kit = KITS.get(cls, KITS["KNIGHT"])
	rank = 0
	level = int(s.get("level", 1))
	max_hp = maxi(1, int(s["hp"]))
	hp = max_hp
	atk = int(s["atk"])
	defense = int(s["def"])
	home = pos
	position = pos
	state = "chase"
	engaged = true
	aggro_r = 99.0
	leash = 999.0
	lane = str(s.get("lane", ""))
	order = int(s.get("order", 0))
	yaw = float(s.get("yaw", 0.0))
	_strafe = 1.0 if randf() < 0.5 else -1.0
	body = Node3D.new()
	add_child(body)
	model_root = Node3D.new()
	body.add_child(model_root)
	match role:
		"HERO":
			height = 1.85
			radius = 0.45
			speed = float(s.get("speed", 5.6))
			_build_hero()
			for k in kit["skills"]:
				_cds.append(randf_range(0.35, 0.8) * float(k[1]))
		"MINION":
			height = 1.35
			radius = 0.45
			speed = 4.0
			boss = MobRig.build("kobold", height)
			model_root.add_child(boss)
			_disc(0.75, 0.55)
		"TOWER":
			height = 7.4
			radius = 1.5
			_build_tower()
		"CORE":
			height = 6.0
			radius = 2.2
			_build_core()
	_build_ui()
	hp_mat.set_shader_parameter("col", TEAM_COL[team])
	(hp_bar.mesh as QuadMesh).size = Vector2({"HERO": 1.5, "MINION": 0.9, "TOWER": 3.0, "CORE": 4.0}[role], {"HERO": 0.17, "MINION": 0.11, "TOWER": 0.28, "CORE": 0.34}[role])
	name_label.text = "Lv%d %s" % [level, str(s.get("name", ""))] if role == "HERO" else ""
	name_label.modulate = TEAM_COL[team].lightened(0.45)
	if role in ["TOWER", "CORE"]:
		_wall = [Vector2(pos.x, pos.z), radius * 0.9]
		if world.has_method("wall"):
			world.call("wall", _wall, true)
	position.y = world.call("height_at", pos.x, pos.z)
	rotation.y = yaw

# ---------------------------------------------------------------- wujud

func _build_hero() -> void:
	var cd: Dictionary = load("res://scripts/player.gd").CLASSES[cls]
	var sex := str(stats.get("sex", "MALE"))
	var lk: Dictionary = load("res://scripts/people.gd").look_for(str(stats.get("name", "")), {"gender": sex})
	if sex == "FEMALE":
		lk["beard"] = "NONE"
	var d: Dictionary = Vroid.build(cd, cls, lk, height)
	if d["root"] == null:
		return
	model_root.add_child(d["root"])
	anim = d["anim"]
	var big := bool(stats.get("grand", false))
	var gl := {"ARMOR": "LEGENDARY" if big else "EPIC", "BOOTS": "EPIC", "GLOVES": "EPIC", "WEAPON": "LEGENDARY" if big else "EPIC", "SHIELD": "EPIC"}
	# duel memakai model realistis; perang 10 lawan 10 memakai model ringan
	if not bool(stats.get("war", false)):
		var l: Array = Costume.ids_for(cls, sex)
		if not l.is_empty():
			gl["costume"] = {"id": l[hash(str(stats.get("name", ""))) % l.size()]}
	CharViewS.apply_gear(d["root"], cd["hide"], gl, [])
	var vr = Vroid.of(d["root"])
	if vr:
		vr.set("npc", bool(stats.get("war", false)))
		vr.set("sheath_goal", 0.0)
	_disc(0.85, 0.40)
	_play(["Idle_Combat", "Idle"])

## Cakram warna tim di kaki.
func _disc(r: float, a: float) -> void:
	var mi := MeshInstance3D.new()
	var tm := TorusMesh.new()
	tm.inner_radius = r * 0.84
	tm.outer_radius = r
	tm.rings = 28
	tm.ring_segments = 3
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.albedo_color = Color(TEAM_COL[team], a)
	tm.material = m
	mi.mesh = tm
	mi.position.y = 0.05
	mi.scale.y = 0.15
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(mi)

const RANGE_SHADER := """
shader_type spatial;
render_mode unshaded, cull_disabled, shadows_disabled, depth_draw_never;
uniform vec4 col : source_color = vec4(0.4, 0.7, 1.0, 1.0);
uniform float warn = 0.0;
void fragment() {
	vec2 p = UV * 2.0 - 1.0;
	float r = length(p);
	float line = smoothstep(0.030, 0.0, abs(r - 0.965));
	float dash = 0.55 + 0.45 * sin(atan(p.y, p.x) * 48.0 + TIME * (0.6 + warn * 4.0));
	float fill = smoothstep(0.55, 0.96, r) * step(r, 0.965) * 0.10;
	float a = line * mix(0.34 * dash, 0.95, warn) + fill * (0.5 + warn * 2.0);
	ALBEDO = mix(col.rgb, vec3(1.0, 0.16, 0.10), warn) * 1.3;
	ALPHA = a;
}
"""

func _prism(r0: float, r1: float, h: float, y: float, mat: Material, sides := 8) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var c := CylinderMesh.new()
	c.bottom_radius = r0
	c.top_radius = r1
	c.height = h
	c.radial_segments = sides
	c.rings = 1
	c.material = mat
	mi.mesh = c
	mi.position.y = y + h * 0.5
	model_root.add_child(mi)
	return mi

func _glow(e: float) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	var c: Color = TEAM_COL[team]
	m.albedo_color = c.darkened(0.35)
	m.emission_enabled = true
	m.emission = c
	m.emission_energy_multiplier = e
	m.roughness = 0.2
	return m

var _gem: Node3D

func _build_tower() -> void:
	var st := SurfS.mat("ashlar", Color(0.60, 0.62, 0.64) if team == 0 else Color(0.56, 0.50, 0.48))
	var trim := SurfS.mat("ashlar", Color(0.58, 0.44, 0.22))
	_prism(1.75, 1.60, 0.7, 0.0, st)
	_prism(1.30, 0.86, 3.6, 0.7, st)
	_prism(1.10, 1.10, 0.26, 2.3, trim)
	_prism(0.95, 1.55, 0.9, 4.3, st)
	_prism(1.62, 1.62, 0.22, 5.2, trim)
	for i in 4:
		# cakar batu yang mengapit kristal
		var a := i * TAU / 4.0 + PI / 4.0
		var k := _prism(0.26, 0.05, 1.7, 5.35, st, 4)
		k.position += Vector3(cos(a) * 1.18, 0, sin(a) * 1.18)
		k.rotation = Vector3(-sin(a) * 0.30, 0, cos(a) * 0.30)
	_gem = Node3D.new()
	_gem.position.y = 6.5
	model_root.add_child(_gem)
	for s in [1.0, -1.0]:
		var g := _prism(0.55, 0.0, 0.95, 0.0, _glow(2.2), 6)
		model_root.remove_child(g)
		_gem.add_child(g)
		g.position = Vector3(0, 0.475 * s, 0)
		g.rotation.x = 0.0 if s > 0.0 else PI
	_ring = MeshInstance3D.new()
	var q := PlaneMesh.new()
	q.size = Vector2.ONE * duel.TOWER_R * 2.08
	var sh := Shader.new()
	sh.code = RANGE_SHADER
	_ring_mat = ShaderMaterial.new()
	_ring_mat.shader = sh
	_ring_mat.set_shader_parameter("col", TEAM_COL[team])
	q.material = _ring_mat
	_ring.mesh = q
	_ring.position.y = 0.07
	_ring.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(_ring)

func _build_core() -> void:
	var st := SurfS.mat("ashlar", Color(0.64, 0.64, 0.62))
	var trim := SurfS.mat("ashlar", Color(0.58, 0.44, 0.22))
	_prism(3.0, 2.8, 0.5, 0.0, st)
	_prism(2.4, 2.2, 0.5, 0.5, st)
	_prism(2.25, 2.25, 0.16, 1.0, trim)
	_gem = Node3D.new()
	_gem.position.y = 3.6
	model_root.add_child(_gem)
	for s in [1.0, -1.0]:
		var g := _prism(1.15, 0.0, 2.3 if s > 0.0 else 1.7, 0.0, _glow(1.8), 6)
		model_root.remove_child(g)
		_gem.add_child(g)
		g.position = Vector3(0, (1.15 if s > 0.0 else -0.85), 0)
		g.rotation.x = 0.0 if s > 0.0 else PI
	for i in 6:
		var a := i * TAU / 6.0
		var k := _prism(0.34, 0.08, 2.6, 0.6, st, 4)
		k.position += Vector3(cos(a) * 2.5, 0, sin(a) * 2.5)
		k.rotation = Vector3(sin(a) * 0.16, 0, -cos(a) * 0.16)

# ---------------------------------------------------------------- pertempuran

func _later(t: float, cb: Callable) -> void:
	_acts.append([t, cb])

func power(mul: float, t: Node3D) -> int:
	if t == main.get("player"):
		return maxi(1, int((atk * mul - float(main.get("p_def")) * 0.5) * randf_range(0.9, 1.1)))
	return maxi(1, int((atk * mul - float(t.get("defense")) * 0.5) * randf_range(0.9, 1.1)))

func strike_one(t: Node3D, mul: float) -> void:
	if not alive or t == null or not is_instance_valid(t) or not t.get("alive"):
		return
	var crit := randf() < 0.10
	var n := int(power(mul, t) * (1.6 if crit else 1.0))
	if role == "MINION" and t.get("role") == "TOWER":
		n *= 2
	if t == main.get("player"):
		t.call("hurt", n, position)
		if not t.get("alive"):
			duel.down(t, self)
	elif t.call("take_damage", n, crit, position):
		duel.down(t, self)

func blast(at: Vector3, r: float, mul: float) -> void:
	for t in duel.foes(team):
		if t.get("role") in ["TOWER", "CORE"]:
			continue
		if Vector2(t.position.x - at.x, t.position.z - at.z).length() < r + float(t.get("radius") if t.get("radius") != null else 0.4) * 0.6 and not t.get("flying"):
			strike_one(t, mul)

func take_damage(amount: int, crit: bool, from: Vector3) -> bool:
	if not alive:
		return false
	if role in ["TOWER", "CORE"]:
		if duel.shielded(self):
			fx.call("number", position + Vector3(0, height * 0.7, 0), Bridge.t("KEBAL"), 4)
			return false
		hp -= maxi(1, amount)
		Snd.any("hit", 3, position + Vector3(0, 2, 0), -3.0, 0.7)
		if duel.near_cam(position):
			fx.call("number", position + Vector3(0, height * 0.7, 0), str(amount), 1 if crit else 0)
		if hp <= 0:
			hp = 0
			_fall()
			return true
		return false
	if guard_t > 0.0:
		amount = maxi(1, amount / 3)
	elif role == "HERO" and stun_t <= 0.0 and randf() < (0.16 if cls == "ASSASSIN" else 0.07):
		fx.call("number", position + Vector3(0, 2.0, 0), "MISS", 4)
		return false
	var far: bool = not duel.near_cam(position)
	if far:
		# jauh dari kamera: tanpa suara, angka, dan animasi
		hp -= amount
		if hp > 0:
			return false
		hp = 1
		amount = 1
	var dead: bool = super.take_damage(amount, crit, from)
	respawn_in = 1e9
	return dead

func _fall() -> void:
	alive = false
	state = "dead"
	dead_t = 0.0
	hp_bar.visible = false
	name_label.visible = false
	if _ring:
		_ring.visible = false
	if _gem:
		_gem.visible = false
	fx.call("burst", position + Vector3(0, height * 0.6, 0), TEAM_COL[team], 40, 9.0)
	fx.call("ring", position, TEAM_COL[team], 7.0, 0.8)
	Snd.elem("stone", position, 5.0)
	if world.has_method("wall") and not _wall.is_empty():
		world.call("wall", _wall, false)

## Bangkit lagi di markas (perang guild).
func respawn(at: Vector3) -> void:
	_acts.clear()
	tgt = null
	lane_t = 0.0
	home = at
	_fleeing = false
	_revive()
	state = "chase"
	engaged = true

func update(delta: float, _player: Node3D) -> void:
	phase += delta
	if not alive:
		dead_t += delta
		if role in ["TOWER", "CORE"]:
			body.position.y = -minf(dead_t * 1.6, height * 0.72)
			body.rotation.z = minf(dead_t * 0.10, 0.16)
		elif dead_t < 1.8:
			if anim == null:
				body.rotation.z = lerpf(body.rotation.z, PI * 0.5, clampf(delta * 6.0, 0.0, 1.0))
			body.position.y = -maxf(0.0, dead_t - 1.1) * 1.4
		else:
			body.visible = false
		return
	attack_cd -= delta
	guard_t = maxf(guard_t - delta, 0.0)
	hurt_t = maxf(hurt_t - delta, 0.0)
	slow_t = maxf(slow_t - delta, 0.0)
	for i in _cds.size():
		_cds[i] -= delta
	if poison_t > 0.0:
		poison_t -= delta
		_poison_tick -= delta
		if _poison_tick <= 0.0:
			_poison_tick = 1.0
			if take_damage(maxi(1, poison_dps), false, position):
				duel.down(self, main.get("player"))
				return
	var see: bool = duel.near_cam(position)
	hp_bar.visible = see and (role != "TOWER" or hp < max_hp or flat_dist(main.get("player").position) < 30.0)
	hp_mat.set_shader_parameter("fill", float(hp) / float(max_hp))
	name_label.visible = see and role == "HERO" and flat_dist(main.get("player").position) < 34.0
	if role in ["TOWER", "CORE"]:
		_tower(delta)
		return
	if stun_t > 0.0:
		stun_t -= delta
		_acts.clear()
		cast_id += 1
		leap = []
		dash = []
		_animate(delta, false)
		return
	var i := 0
	while i < _acts.size():
		_acts[i][0] -= delta
		if float(_acts[i][0]) <= 0.0:
			var cb: Callable = _acts[i][1]
			_acts.remove_at(i)
			cb.call()
			if not alive:
				return
		else:
			i += 1
	var moving := false
	if not leap.is_empty():
		_leaping(delta)
	elif not dash.is_empty():
		_dashing(delta)
	else:
		moving = _think(delta)
	walk_amt = lerpf(walk_amt, 1.0 if moving else 0.0, clampf(delta * 8.0, 0.0, 1.0))
	if leap.is_empty():
		position.y = world.call("height_at", position.x, position.z)
	rotation.y = yaw
	if see:
		_animate(delta, moving)

func _leaping(delta: float) -> void:
	leap[2] = float(leap[2]) + delta
	var k := clampf(float(leap[2]) / 0.55, 0.0, 1.0)
	var at: Vector3 = (leap[0] as Vector3).lerp(leap[1], k)
	position = at + Vector3(0, sin(k * PI) * 2.6, 0)
	if k >= 1.0:
		leap = []

func _dashing(delta: float) -> void:
	var np := Vector2(position.x, position.z) + Vector2(dash[0].x, dash[0].z) * float(dash[1]) * delta
	if world.call("walkable", np.x, np.y) and not world.call("blocked_by_solid", np, 0.4):
		position.x = np.x
		position.z = np.y
	dash[2] = float(dash[2]) - delta
	if float(dash[2]) <= 0.0:
		dash = []

func _find() -> void:
	var see_r := 60.0 if lane == "" else (9.5 if role == "MINION" else 13.0)
	var best := INF
	var pick: Node3D = null
	for t in duel.foes(team):
		if t.get("flying"):
			continue
		var d := flat_dist(t.position)
		if d > see_r:
			continue
		var tr = t.get("role")
		if tr in ["TOWER", "CORE"]:
			if duel.shielded(t):
				continue
			d += 3.0
			# pahlawan tidak nekat ke menara tanpa prajurit kecil
			if role == "HERO" and not duel.covered(t, team):
				continue
		elif tr == "MINION" and role == "HERO":
			d += 2.5
		elif role == "HERO" and lane == "" :
			d -= 4.0 * (1.0 - float(t.get("hp")) / maxf(float(t.get("max_hp")), 1.0))
		if t == tgt:
			d -= 1.5
		if d < best:
			best = d
			pick = t
	tgt = pick

func _think(delta: float) -> bool:
	_scan -= delta
	if _scan <= 0.0 or tgt == null or not is_instance_valid(tgt) or not tgt.get("alive"):
		_scan = randf_range(0.35, 0.6)
		_find()
	var spd := speed * (0.5 if slow_t > 0.0 else 1.0)
	if lane != "" and role == "HERO":
		var r := float(hp) / max_hp
		if r < 0.26:
			_fleeing = true
		elif r > 0.92:
			_fleeing = false
		if _fleeing:
			return _go_lane(-1.0, spd * 1.1, delta)
	if tgt == null:
		return _go_lane(1.0, spd, delta) if lane != "" else false
	var d := flat_dist(tgt.position)
	var tr := float(tgt.get("radius") if tgt.get("radius") != null else 0.4)
	if role == "HERO" and _skills(d):
		return false
	var rg: float = (float(kit["range"]) if role == "HERO" else 1.5) + tr
	if d > rg:
		return _step_toward(tgt.position, spd, delta)
	_face(tgt.position, delta * 12.0)
	if attack_cd <= 0.0:
		_hit()
	elif role == "HERO" and attack_cd > 0.25:
		if float(kit["range"]) > 6.0 and d < 6.0:
			# penembak menjaga jarak
			var away := (position - tgt.position).normalized()
			var side := Vector3(-away.z, 0, away.x) * _strafe
			var keep := yaw
			if not _step_toward(position + (away + side * 0.6) * 3.0, spd * 0.85, delta):
				_strafe = -_strafe
			yaw = keep
			return true
		elif lane == "":
			# berputar mengitari lawan supaya tidak berdiri diam
			var v := (position - tgt.position).normalized()
			var keep := yaw
			_step_toward(position + Vector3(-v.z, 0, v.x) * _strafe * 2.0, spd * 0.35, delta)
			yaw = keep
			if randf() < delta * 0.4:
				_strafe = -_strafe
	return false

## Jalan menyusuri jalur; arah 1 = ke markas lawan, -1 = pulang.
func _go_lane(way: float, spd: float, delta: float) -> bool:
	var L: float = duel.lane_len(lane)
	lane_t = clampf(duel.lane_near(lane, team, position, lane_t), 0.0, 1.0)
	var aim: Vector2 = duel.lane_at(lane, team, clampf(lane_t + way * 5.0 / L, 0.0, 1.0), 0.0 if role == "MINION" else _strafe * 1.3)
	if way < 0.0 and lane_t < 0.03:
		aim = Vector2(duel.nest(team).x, duel.nest(team).z)
		if flat_dist(Vector3(aim.x, 0, aim.y)) < 2.0:
			return false
	# inti markas berdiri di garis jalur: putari
	for c in [War.BASE, -War.BASE]:
		var me := Vector2(position.x, position.z)
		if me.distance_to(c) < 11.0:
			var near := Geometry2D.get_closest_point_to_segment(c, me, me + (aim - me).normalized() * 9.0)
			if near.distance_to(c) < 3.6:
				aim = c + (aim - me).normalized().orthogonal() * 5.2 * _strafe
	return _step_toward(Vector3(aim.x, 0, aim.y), spd, delta)

func _hit() -> void:
	var t := tgt
	if role == "MINION":
		attack_cd = 1.3
		windup = 0.3
		_later(0.3, func() -> void:
			windup = -1.0
			if is_instance_valid(t) and flat_dist(t.position) < 2.6 + float(t.get("radius") if t.get("radius") != null else 0.4):
				strike_one(t, 1.0))
		return
	attack_cd = float(kit["period"]) * randf_range(0.9, 1.15)
	var l: Array = kit["anim"]
	var see: bool = duel.near_cam(position)
	if see:
		_play([l[randi() % l.size()], l[0]], 0.06, 1.5, true)
		Snd.any("swing", 3, position, -9.0)
	var shot := str(kit["shot"])
	if shot == "":
		_later(0.22, func() -> void:
			if see:
				fx.call("slash", position + Vector3(0, 1.0, 0), yaw, TEAM_COL[team], 1.7)
			if is_instance_valid(t) and flat_dist(t.position) < float(kit["range"]) + 1.1 + float(t.get("radius") if t.get("radius") != null else 0.4):
				strike_one(t, float(kit["mul"])))
	else:
		_later(0.20, func() -> void: _shoot(t, float(kit["mul"])))

func _shoot(t: Node3D, mul: float) -> void:
	if not is_instance_valid(t):
		return
	if not duel.near_cam(position):
		strike_one(t, mul)
		return
	var h := float(t.get("height")) if t.get("height") != null else 1.8
	fx.call("shot", position + Vector3(0, 1.3, 0), t.position + Vector3(0, minf(h * 0.6, 2.2), 0), str(kit["shot"]), func() -> void:
		if is_instance_valid(self):
			strike_one(t, mul))

## Skill kelas. Tandanya terlihat di tanah sebelum mengenai, jadi bisa dihindari.
func _skills(d: float) -> bool:
	if attack_cd > 0.35 or tgt.get("role") in ["TOWER", "CORE"]:
		return false
	for i in _cds.size():
		if float(_cds[i]) > 0.0:
			continue
		var k: Array = kit["skills"][i]
		var used := false
		match str(k[0]):
			"LEAP": used = d > 3.0 and d < 11.0
			"CHARGE": used = d > 3.5 and d < 12.0
			"BLINK": used = d < 10.0
			"SPIN", "NOVA": used = d < 3.8
			"VOLLEY", "RAIN": used = d < 15.0
			"GUARD": used = float(hp) / max_hp < 0.6
			"HEAL": used = duel.weakest(team, position, 14.0) != null
		if not used or (lane != "" and tgt.get("role") == "MINION" and randf() < 0.9):
			continue
		_cds[i] = float(k[1]) * randf_range(0.9, 1.2)
		attack_cd = 0.9
		_cast(str(k[0]))
		return true
	return false

func _zone(at: Vector3, r: float, dur: float, mul: float) -> void:
	var el := str(kit["el"])
	var c: Color = TEAM_COL[team]
	var go := func() -> void:
		if not is_instance_valid(self) or not alive:
			return
		blast(at, r, mul)
		if duel.near_cam(at):
			main.call("mobfx").call("impact", el, at, r, c)
	if duel.near_cam(at):
		main.call("mobfx").call("zone", self, "circle", at, yaw, r, 0.0, dur, go, 0.0)
	else:
		_later(dur, go)

func _cast(kd: String) -> void:
	var t := tgt
	cast_id += 1
	_face(t.position, 1.0)
	Snd.voice(Snd.voice_of(str(stats.get("name", "")), str(stats.get("sex", "MALE")) == "FEMALE"), "skill", position, 0.5)
	match kd:
		"LEAP":
			var to: Vector3 = t.position
			to.y = world.call("height_at", to.x, to.z)
			_play(["1H_Melee_Attack_Jump_Chop", "2H_Melee_Attack_Chop"], 0.08, 1.0, true)
			leap = [position, to - (to - position).normalized() * 0.8, 0.0]
			_zone(to, 3.2, 0.56, 2.1)
		"SPIN":
			_play(["2H_Melee_Attack_Spin", "2H_Melee_Attack_Spinning"], 0.08, 1.0, true)
			_zone(position, 3.6, 0.5, 1.3)
			_later(0.75, func() -> void: blast(position, 3.6, 0.9))
		"CHARGE":
			_play(["Running_B", "Running_A"], 0.08, 1.5, true)
			var dir := Vector3(t.position.x - position.x, 0, t.position.z - position.z)
			var far := dir.length()
			dash = [dir.normalized(), 19.0, clampf((far - 1.2) / 19.0, 0.1, 0.65)]
			_zone(t.position, 2.4, clampf(far / 19.0, 0.2, 0.7) + 0.08, 1.9)
		"BLINK":
			fx.call("burst", position + Vector3(0, 1, 0), Color(0.45, 0.25, 0.75), 16, 4.0)
			var ty := float(t.get("yaw")) if t.get("yaw") != null else 0.0
			var np: Vector3 = t.position - Vector3(sin(ty), 0, cos(ty)) * 1.4
			if world.call("walkable", np.x, np.z) and not world.call("blocked_by_solid", Vector2(np.x, np.z), 0.4):
				position.x = np.x
				position.z = np.z
			_face(t.position, 1.0)
			fx.call("burst", position + Vector3(0, 1, 0), Color(0.45, 0.25, 0.75), 16, 4.0)
			_play(["1H_Melee_Attack_Stab"], 0.05, 1.3, true)
			_later(0.30, func() -> void:
				if is_instance_valid(t) and flat_dist(t.position) < 3.0:
					strike_one(t, 2.3))
		"VOLLEY":
			for k in 3:
				_later(0.18 + k * 0.17, func() -> void:
					if anim:
						_play([(kit["anim"] as Array)[0]], 0.04, 2.0, true)
					_shoot(t, 0.85))
		"RAIN":
			_play(["Spellcast_Raise", "Spellcast_Shoot", "2H_Ranged_Shoot"], 0.08, 1.1, true)
			_zone(t.position, 3.3, 0.95, 2.1)
		"NOVA":
			_play(["Spellcast_Raise", "Spellcast_Shoot"], 0.08, 1.2, true)
			_zone(position, 4.4, 0.7, 1.7)
		"GUARD":
			guard_t = 3.0
			_play(["Blocking", "Block", "Idle_Combat"], 0.1, 1.0, true)
			fx.call("ring", position, Color(0.9, 0.85, 0.5), 1.8, 0.6)
			fx.call("number", position + Vector3(0, 2.3, 0), Bridge.t("BERTAHAN"), 4)
		"HEAL":
			var w: Node3D = duel.weakest(team, position, 14.0)
			_play(["Spellcast_Raise", "Spellcast_Shoot"], 0.08, 1.0, true)
			if w:
				var n := int(float(w.get("max_hp")) * 0.14)
				if w == main.get("player"):
					w.set("hp", mini(int(w.get("max_hp")), int(w.get("hp")) + n))
				else:
					w.set("hp", mini(int(w.get("max_hp")), int(w.get("hp")) + n))
				fx.call("ring", w.position, Color(0.5, 1.0, 0.6), 1.8, 0.6)
				fx.call("number", w.position + Vector3(0, 2.2, 0), "+%d" % n, 3)

# ---------------------------------------------------------------- menara

func _tower(delta: float) -> void:
	if _gem:
		_gem.rotation.y += delta * 0.9
		_gem.position.y = (6.5 if role == "TOWER" else 3.6) + sin(phase * 1.6) * 0.14
	if role == "CORE":
		return
	_scan -= delta
	var R: float = duel.TOWER_R
	if _scan <= 0.0 or tgt == null or not is_instance_valid(tgt) or not tgt.get("alive") or flat_dist(tgt.position) > R + 0.4:
		_scan = 0.3
		var old := tgt
		# sasaran tetap sampai keluar garis atau tumbang; prajurit kecil didahulukan
		if old == null or not is_instance_valid(old) or not old.get("alive") or flat_dist(old.position) > R + 0.4:
			tgt = null
			_streak = 0
			var best := INF
			for t in duel.foes(team):
				var d := flat_dist(t.position)
				if d < R and not t.get("flying"):
					var s := d + (0.0 if t.get("role") == "MINION" else 40.0)
					if s < best:
						best = s
						tgt = t
	var pl: Node3D = main.get("player")
	if _ring:
		var pd := flat_dist(pl.position)
		_ring.visible = pd < 42.0
		var w := 1.0 if tgt == pl else (0.35 if team == 1 and pd < R + 4.0 else 0.0)
		_ring_mat.set_shader_parameter("warn", w)
	if tgt and attack_cd <= 0.0:
		attack_cd = 1.15
		var t := tgt
		var hurt := func() -> void:
			if not is_instance_valid(t) or not t.get("alive"):
				return
			var n := int(float(t.get("max_hp")) * (0.42 if t.get("role") == "MINION" else 0.10 * (1.0 + 0.30 * _streak)))
			_streak = mini(_streak + 1, 5)
			if t == pl:
				pl.call("hurt", n, position)
				if not pl.get("alive"):
					duel.down(pl, self)
			elif t.call("take_damage", n, false, position):
				duel.down(t, self)
		if duel.near_cam(position):
			fx.call("shot", position + Vector3(0, 6.4, 0), t.position + Vector3(0, 1.0, 0), "orb", hurt)
			Snd.any("swing", 3, position, -6.0, 0.6)
		else:
			hurt.call()
