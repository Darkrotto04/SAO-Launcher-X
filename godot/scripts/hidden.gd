extends Node3D
## Pengelola Hidden Class di dunia 3D. Data kelas datang dari launcher (sesi `hc`, sumbernya HiddenClass.kt), di sini hanya aturannya:
## - skill dan sifat kelas HANYA berlaku selama senjata khasnya dipegang ([sig_on]);
## - mekanik dan koreografi 24 skill ([cast]), dihitung lewat player._deal seperti skill lain.

const Snd = preload("res://scripts/sound.gd")
const Dance = preload("res://scripts/skilldance.gd")
const Sig = preload("res://scripts/sigarms.gd")
const MobRig = preload("res://scripts/mob_rig.gd")

const VOID := Color(0.56, 0.24, 1.0)
const SUN := Color(1.0, 0.80, 0.32)
const TIME_C := Color(0.25, 0.90, 1.0)
const CRIM := Color(1.0, 0.14, 0.22)
const STAR := Color(0.42, 0.58, 1.0)
const STORM := Color(0.72, 0.90, 1.0)
const GOLD := Color(1.0, 0.84, 0.38)

var p: Node3D        # pemain
var main: Node
var fx: Node3D

var domain := {}     # Void Domain {pos, r, t, tick, mul, node}
var stasis := {}     # Time Stasis {pos, r, t, mul, hp: {monster: hp}, ev}
var wells: Array = []      # tarikan gravitasi {pos, r, t}
var shield := 0      # sisa HP Radiant Bastion
var shield_t := 0.0
var mist_t := 0.0
var tempo_t := 0.0
var armory_t := 0.0
var armory_mul := 0.0
var stacks := 0
var stack_t := 0.0
var broken := {}     # monster → sisa detik zirah retak
var guard: Node3D = null
var _past: Array = []      # [waktu, posisi, hp] 4 detik terakhir
var _clock := 0.0
var _past_t := 0.0
var _gates: Array = []
var _shell: MeshInstance3D = null

func setup(player: Node3D, m: Node, f: Node3D) -> void:
	p = player
	main = m
	fx = f

# ---------------------------------------------------------------- aturan

static func data() -> Dictionary:
	var d = Bridge.session.get("hc")
	return d if d is Dictionary else {}

static func kind() -> String:
	return str(data().get("id", ""))

## Senjata khas sedang dipegang.
static func sig_on() -> bool:
	var d := data()
	if d.is_empty():
		return false
	var eq = Bridge.session.get("equipped", {})
	return eq is Dictionary and str(eq.get("WEAPON", "")).begins_with(str(d.get("prefix", "?")))

## Skill ini terkunci karena senjata khasnya tidak dipegang.
static func locked(skill) -> bool:
	return skill is Dictionary and str(skill.get("hc", "")) != "" and not sig_on()

static func why() -> String:
	return Bridge.t("Skill ini butuh %s. Pasang senjata khasmu.") % str(data().get("weapon", ""))

func mp_cost(cost: int) -> int:
	return int(ceil(cost * 0.8)) if kind() == "WEAVER" and sig_on() else cost

## Pengali jeda serangan dasar.
func tempo() -> float:
	var k := 1.0
	if not domain.is_empty() and p.position.distance_to(domain["pos"]) < float(domain["r"]) + 1.0:
		k *= 0.74
	if tempo_t > 0.0:
		k *= 0.71
	if stacks > 0:
		k *= 1.0 - 0.02 * stacks
	return k

func evade() -> float:
	return 0.35 if mist_t > 0.0 else 0.0

func heal_mul() -> float:
	return 1.25 if kind() == "AEGIS" and sig_on() else 1.0

## Pengali damage ke [m] sebelum dipukul.
func power(m: Node3D) -> float:
	if kind() == "NIGHTFALL" and sig_on() and float(m.get("hp")) > float(m.get("max_hp")) * 0.7:
		return 1.25
	return 1.0

## Bagian DEF monster yang masih berlaku.
func armor_left(m: Node3D) -> float:
	return 0.7 if broken.has(m) else 1.0

func on_hit(_m: Node3D, crit: bool) -> void:
	if not sig_on():
		return
	match kind():
		"CHRONO":
			if crit:
				for id in p.skill_cds.keys():
					p.skill_cds[id] = maxf(0.0, float(p.skill_cds[id]) - 0.6)
				for i in 4:
					p.slot_cd[i] = maxf(0.0, float(p.slot_cd[i]) - 0.6)
				p.skill_cd = maxf(0.0, float(p.skill_cd) - 0.6)
		"VALKYRIE":
			stacks = mini(stacks + 1, 10)
			stack_t = 3.0

## Damage yang masuk setelah sifat kelas dan perisai cahaya.
func absorb(dmg: int, from: Vector3) -> int:
	if kind() == "AEGIS" and sig_on():
		dmg = maxi(1, int(dmg * 0.88))
	if shield_t <= 0.0 or shield <= 0:
		return dmg
	# 25% dipantulkan ke penyerang terdekat dari arah pukulan
	var best: Node3D = null
	for m in main.call("monsters_near", from, 3.0):
		if best == null or m.position.distance_to(from) < best.position.distance_to(from):
			best = m
	if best:
		if best.call("take_damage", maxi(1, int(dmg * 0.25)), false, p.position):
			main.call("on_kill", best)
		_s().call("_zap", p.position + Vector3(0, 1.2, 0), best.position + Vector3(0, float(best.get("height")) * 0.5, 0), SUN, 0.12, 0.25, 6)
	var eat := mini(shield, dmg)
	shield -= eat
	if eat > 0:
		fx.call("number", p.position + Vector3(0, 2.3, 0), "%d" % eat, 3)
		Snd.play("block", null, -6.0)
	if shield <= 0:
		shield_t = 0.0
		_s().call("boom", p.position + Vector3(0, 1.0, 0), 1.8, SUN, 0.4)
	return dmg - eat

## Dipanggil setiap kali pemain melepas skill apa pun: portal Rift Armory ikut menembak.
func on_cast(target, center: Vector3) -> void:
	if armory_t <= 0.0 or not sig_on():
		return
	var aim: Vector3 = target.position + Vector3(0, float(target.get("height")) * 0.55, 0) if target is Node3D and is_instance_valid(target) else center + Vector3(0, 0.8, 0)
	if aim.distance_to(p.position) < 2.5 and not (target is Node3D):
		var near: Node3D = main.call("pick_target", p.position, p.yaw, 16.0)
		if near == null:
			return
		target = near
		aim = near.position + Vector3(0, float(near.get("height")) * 0.55, 0)
	for i in _gates.size():
		var g: Node3D = _gates[i]
		var tg = target
		_s().call("_after", 0.12 + 0.09 * i, func():
			if not is_instance_valid(g):
				return
			_s().call("_arrow", g.global_position, aim, 0.16, STAR.lightened(0.4), 0.10)
			_s().call("_after", 0.16, func():
				_s().call("boom", aim, 0.9, STAR, 0.25)
				if tg is Node3D and is_instance_valid(tg) and tg.get("alive"):
					_hit([tg], armory_mul, 1.0)))

func clear() -> void:
	for d in [domain, stasis]:
		if d.has("node") and is_instance_valid(d["node"]):
			d["node"].queue_free()
	domain = {}
	stasis = {}
	wells.clear()
	_past.clear()
	shield = 0
	shield_t = 0.0
	armory_t = 0.0
	mist_t = 0.0
	tempo_t = 0.0
	_close_gates()
	if is_instance_valid(guard):
		guard.queue_free()
	guard = null

# ---------------------------------------------------------------- per frame

func update(delta: float) -> void:
	if kind() == "":
		return
	_clock += delta
	_past_t -= delta
	if kind() == "CHRONO" and _past_t <= 0.0:
		_past_t = 0.2
		_past.append([_clock, p.position, int(p.hp)])
		while not _past.is_empty() and float(_past[0][0]) < _clock - 4.0:
			_past.pop_front()
	stack_t -= delta
	if stack_t <= 0.0:
		stacks = 0
	mist_t = maxf(0.0, mist_t - delta)
	tempo_t = maxf(0.0, tempo_t - delta)
	if shield_t > 0.0:
		shield_t -= delta
		if shield_t <= 0.0:
			shield = 0
	_show_shell()
	for m in broken.keys():
		broken[m] = float(broken[m]) - delta
		if not is_instance_valid(m) or float(broken[m]) <= 0.0:
			broken.erase(m)
	if armory_t > 0.0:
		armory_t -= delta
		if armory_t <= 0.0 or not sig_on() or not p.alive:
			armory_t = 0.0
			_close_gates()
	_place_gates()
	for w in wells.duplicate():
		w["t"] = float(w["t"]) - delta
		_pull(w["pos"] if w["pos"] is Vector3 else p.position, float(w["r"]), delta)
		if float(w["t"]) <= 0.0:
			wells.erase(w)
	_update_domain(delta)
	_update_stasis(delta)
	if is_instance_valid(guard):
		_update_guard(delta)

func _s() -> Node3D:
	return p.call("_sfx")

## Pukul semua sasaran dengan [mul] damage; [pierce] = bagian DEF yang diabaikan. Mengembalikan damage yang masuk.
func _hit(list: Array, mul: float, parts := 1.0, pierce := 0.0, crit := false) -> int:
	var sum := 0
	p._skill_t = maxf(p._skill_t, 0.1)
	p.pierce = pierce
	for m in list:
		if not is_instance_valid(m) or not m.get("alive"):
			continue
		var was := int(m.get("hp"))
		p.call("_deal", m, mul, crit, parts)
		sum += maxi(0, was - int(m.get("hp")))
	p.pierce = 0.0
	if sum > 0 and parts < 4.0:
		main.call("hit_stop", 0.05)
	return sum

func _near(at: Vector3, r: float) -> Array:
	return main.call("monsters_near", at, r)

## Musuh di sepanjang garis selebar [w].
func _line(from: Vector3, dir: Vector3, ln: float, w: float) -> Array:
	return _near(from + dir * ln * 0.5, ln * 0.5 + 2.0).filter(func(m):
		var v: Vector3 = m.position - from
		v.y = 0.0
		var t := v.dot(dir)
		return t > -0.5 and t < ln + 1.0 and (v - dir * t).length() < w + float(m.get("radius")))

func _status(list: Array, st: String, sec: float) -> void:
	for m in list:
		if is_instance_valid(m) and m.get("alive"):
			m.call("apply_status", st, sec)

func _heal_party(part: float) -> void:
	p.call("heal", int(p.max_hp * part))
	for a in main.allies:
		if is_instance_valid(a) and a.alive and a.position.distance_to(p.position) < 18.0:
			a.hp = mini(a.max_hp, a.hp + int(a.max_hp * part))
			fx.call("number", a.position + Vector3(0, 2.2, 0), "+%d" % int(a.max_hp * part), 3)
			_s().call("circle", a.position, 1.4, SUN, 1.0)

func _pull(at: Vector3, r: float, delta: float) -> void:
	for m in _near(at, r):
		var v: Vector3 = at - m.position
		v.y = 0.0
		if v.length() < 1.7 + float(m.get("radius")) * 0.5:
			continue
		var rank := int(m.get("rank"))
		if rank >= 2:
			continue          # boss utama terlalu berat
		var np: Vector3 = m.position + v.normalized() * minf(v.length(), (9.0 if rank == 0 else 3.5) * delta)
		if main.world.call("walkable", np.x, np.z) and not main.world.call("blocked_by_solid", Vector2(np.x, np.z), 0.4):
			m.position.x = np.x
			m.position.z = np.z

# ---------------------------------------------------------------- pelindung, portal, kubah

const SHELL := "shader_type spatial;
render_mode unshaded, blend_add, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color = vec4(1.0);
uniform float a = 1.0;
uniform float dark = 0.0;      // 1 = kubah gelap dari dalam dan luar
uniform float cells = 9.0;
varying vec3 q;
void vertex() { q = normalize(VERTEX); }
float hex(vec2 u) { u.x *= 1.1547; u.y += mod(floor(u.x), 2.0) * 0.5; u = abs(fract(u) - 0.5); return abs(max(u.x * 1.5 + u.y, u.y * 2.0) - 1.0); }
void fragment() {
	float f = pow(1.0 - abs(dot(NORMAL, VIEW)), 2.2);
	vec2 uv = vec2(atan(q.x, q.z) / 6.2832 * cells * 2.0, q.y * cells * 0.5);
	float e = smoothstep(0.10, 0.0, hex(uv));
	float run = 0.5 + 0.5 * sin(q.y * 9.0 - TIME * 2.5);
	ALBEDO = col.rgb * (1.0 + e * run);
	ALPHA = clamp((f * 0.75 + e * (0.16 + 0.35 * run)) * a, 0.0, 1.0);
}"
## Kubah gerhana dan medan waktu: warnanya mencampur, bukan menambah cahaya, supaya di dalamnya benar-benar gelap.
const DOME := "shader_type spatial;
render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color = vec4(1.0);
uniform vec4 deep : source_color = vec4(0.02, 0.0, 0.06, 1.0);
uniform float a = 1.0;
varying vec3 q;
void vertex() { q = normalize(VERTEX); }
void fragment() {
	float f = pow(1.0 - abs(dot(NORMAL, VIEW)), 1.6);
	float s = sin(q.y * 26.0 + sin(atan(q.x, q.z) * 5.0 + TIME * 1.3) * 2.0 - TIME * 2.0);
	float vein = smoothstep(0.90, 1.0, s);
	ALBEDO = mix(deep.rgb, col.rgb * 1.3, clamp(f * 0.8 + vein * 0.8, 0.0, 1.0));
	ALPHA = clamp((0.34 + f * 0.5 + vein * 0.35) * a * smoothstep(-0.02, 0.06, q.y), 0.0, 1.0);
}"
static var _shc := {}

func _mat(code: String, col: Color) -> ShaderMaterial:
	if not _shc.has(code):
		var s := Shader.new()
		s.code = code
		_shc[code] = s
	var m := ShaderMaterial.new()
	m.shader = _shc[code]
	m.set_shader_parameter("col", col)
	return m

func _sphere(r: float, mat: Material) -> MeshInstance3D:
	var sm := SphereMesh.new()
	sm.radius = 1.0
	sm.height = 2.0
	sm.radial_segments = 40
	sm.rings = 20
	var mi := MeshInstance3D.new()
	mi.mesh = sm
	mi.material_override = mat
	mi.scale = Vector3.ONE * r
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	return mi

func _show_shell() -> void:
	var on := shield_t > 0.0 and shield > 0
	if on and _shell == null:
		_shell = _sphere(1.35, _mat(SHELL, SUN))
		add_child(_shell)
	if _shell:
		_shell.visible = on
		if on:
			_shell.global_position = p.position + Vector3(0, 1.0 + float(p.call("seat_y")), 0)
			(_shell.material_override as ShaderMaterial).set_shader_parameter("a", clampf(shield_t, 0.0, 1.0) * 0.9)

const PORTAL := "shader_type spatial;
render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color = vec4(1.0);
void fragment() {
	vec2 u = UV * 2.0 - 1.0;
	float r = length(u);
	float a = atan(u.y, u.x);
	float sw = 0.5 + 0.5 * sin(a * 3.0 + r * 11.0 - TIME * 5.0);
	float rim = smoothstep(0.16, 0.0, abs(r - 0.84));
	ALBEDO = mix(vec3(0.02, 0.02, 0.10), col.rgb * 1.5, clamp(rim + sw * r * 0.6, 0.0, 1.0)) + vec3(rim * rim * 0.5);
	ALPHA = smoothstep(1.0, 0.92, r) * (0.55 + rim * 0.45 + sw * 0.2);
}"

func _open_gates() -> void:
	_close_gates()
	for i in 4:
		var q := QuadMesh.new()
		q.size = Vector2(0.95, 0.95)
		var mi := MeshInstance3D.new()
		mi.mesh = q
		mi.material_override = _mat(PORTAL, STAR)
		mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		add_child(mi)
		_gates.append(mi)

func _close_gates() -> void:
	for g in _gates:
		if is_instance_valid(g):
			g.queue_free()
	_gates.clear()

func _place_gates() -> void:
	for i in _gates.size():
		var g: Node3D = _gates[i]
		var side := (i - 1.5) * 0.95
		var b := Basis(Vector3.UP, float(p.yaw))
		var goal: Vector3 = p.position + b * Vector3(side, 1.75 + 0.45 * (1.0 - absf(side) / 1.5) + 0.06 * sin(_clock * 2.0 + i), -0.95)
		g.global_position = g.global_position.lerp(goal, 0.25) if g.global_position.distance_to(goal) < 6.0 else goal
		g.global_basis = b * Basis(Vector3.UP, -side * 0.18)

func _update_domain(delta: float) -> void:
	if domain.is_empty():
		return
	domain["t"] = float(domain["t"]) - delta
	var n: Node3D = domain["node"]
	var t: float = domain["t"]
	n.scale = Vector3.ONE * float(domain["r"]) * minf(1.0, 0.25 + (8.0 - t) * 2.4)
	(n.get_meta("mat") as ShaderMaterial).set_shader_parameter("a", clampf(t * 1.6, 0.0, 1.0))
	domain["tick"] = float(domain["tick"]) - delta
	if float(domain["tick"]) <= 0.0 and t > 0.0:
		domain["tick"] = 1.0
		var l := _near(domain["pos"], domain["r"])
		_hit(l, domain["mul"], 8.0)
		_status(l, "slow", 2.0)
		for m in l:
			_s().call("pillar", _s().call("_on_ground", m.position), 0.5, 2.6, VOID, 0.6)
	if t <= 0.0:
		_s().call("boom", (domain["pos"] as Vector3) + Vector3(0, 1.0, 0), float(domain["r"]) * 0.7, VOID, 0.5)
		n.queue_free()
		domain = {}

func _update_stasis(delta: float) -> void:
	if stasis.is_empty():
		return
	stasis["t"] = float(stasis["t"]) - delta
	var t: float = stasis["t"]
	var n: Node3D = stasis["node"]
	(n.get_meta("mat") as ShaderMaterial).set_shader_parameter("a", clampf(t * 2.0, 0.0, 1.0) * 0.8)
	if t > 0.0:
		return
	var at: Vector3 = stasis["pos"]
	var d := stasis
	stasis = {}
	n.queue_free()
	_s().call("boom", at + Vector3(0, 1.0, 0), float(d["r"]) * 0.8, TIME_C, 0.6)
	_s().call("pillar", at, float(d["r"]) * 0.45, 14.0, TIME_C, 0.9, 0.2)
	main.call("shake", 0.45)
	var hps: Dictionary = d["hp"]
	var l := _near(at, d["r"])
	_hit(l, d["mul"], 1.4)
	# separuh damage yang masuk selama waktu berhenti meledak sekali lagi
	for m in hps:
		if is_instance_valid(m) and m.get("alive"):
			var lost := int(hps[m]) - int(m.get("hp"))
			if lost > 1 and m.call("take_damage", maxi(1, lost / 2), true, p.position):
				main.call("on_kill", m)

# ---------------------------------------------------------------- Penjaga Astral

class Astral extends Node3D:
	## Dipakai monster sebagai lawan (foe), sama seperti anggota party.
	var alive := true
	var hp := 1
	var radius := 1.2
	var flying := false
	var life := 15.0
	var cd := 1.2
	var mul := 0.0
	var rig: Node3D
	var yaw := 0.0
	func hurt(dmg: int, _from: Vector3) -> void:
		hp -= dmg
		if hp <= 0:
			alive = false

func _summon_guard(mul: float, lv: int) -> void:
	if is_instance_valid(guard):
		guard.queue_free()
	var g := Astral.new()
	g.mul = mul
	g.hp = int(p.max_hp * (1.5 + 0.3 * lv))
	g.rig = MobRig.build("dwarapala", 4.2)
	g.add_child(g.rig)
	var mat := _mat(Dance.GHOST, STAR)
	for n in g.rig.find_children("*", "MeshInstance3D", true, false):
		(n as MeshInstance3D).material_override = mat
		(n as MeshInstance3D).cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(g)
	g.global_position = main.world.call("standable", p.position + Basis(Vector3.UP, float(p.yaw)) * Vector3(2.6, 0, 1.0))
	guard = g

func _update_guard(delta: float) -> void:
	var g: Astral = guard
	g.life -= delta
	if g.life <= 0.0 or not g.alive or not p.alive:
		_s().call("boom", g.global_position + Vector3(0, 2.0, 0), 3.0, STAR, 0.6)
		_s().call("pillar", g.global_position, 1.5, 12.0, STAR, 0.9, 0.2)
		g.queue_free()
		guard = null
		return
	var tg: Node3D = null
	for m in _near(g.global_position, 15.0):
		if tg == null or m.position.distance_to(g.global_position) < tg.position.distance_to(g.global_position):
			tg = m
	var goal: Vector3 = tg.position if tg else p.position + Basis(Vector3.UP, float(p.yaw)) * Vector3(2.6, 0, -0.6)
	var v := goal - g.global_position
	v.y = 0.0
	if v.length() > 0.1:
		g.yaw = lerp_angle(g.yaw, atan2(v.x, v.z), 1.0 - exp(-7.0 * delta))
		g.rotation.y = g.yaw
	if v.length() > (6.0 if tg else 1.0):
		g.global_position += v.normalized() * minf(v.length(), 6.0 * delta)
	g.global_position.y = float(main.world.call("height_at", g.global_position.x, g.global_position.z)) + 0.15 + 0.12 * sin(_clock * 2.0)
	g.cd -= delta
	if tg and g.cd <= 0.0:
		g.cd = 1.5
		for m in _near(g.global_position, 10.0):
			m.set("foe", g)
			m.set("engaged", true)
		var from := g.global_position + Vector3(0, 3.1, 0)
		var at: Vector3 = tg.position
		Snd.play("cast_holy", at, 2.0)
		for k in 3:
			_s().call("_zap", from, at + Vector3(0, 0.6, 0), STAR.lightened(0.3 * k), 0.42 - 0.12 * k, 0.45, 3)
		_s().call("boom", at + Vector3(0, 0.8, 0), 3.2, STAR, 0.45)
		_s().call("crack", _s().call("_on_ground", at), 3.4, STAR, 0.9)
		_hit(_near(at, 3.6), g.mul, 7.0)

# ---------------------------------------------------------------- koreografi & mekanik

## Jalankan skill Hidden Class [d]. false = pakai jalur biasa (Dark Requiem).
func cast(d: Dictionary, target: Node3D, center: Vector3) -> bool:
	var id := str(d.get("id", ""))
	if not id.begins_with("HC_"):
		return false
	var s := _s()
	var dn: RefCounted = s.get("dance")
	var lv := clampi(int(d.get("lvl", 1)), 1, 4)
	s.set("grow", Dance.GROW[lv])
	var mul := float(d.get("mul", 0.0))
	var r := float(d.get("r", 0.0)) / 28.0
	var ev := float(d.get("ev", 0.0))
	var aft := func(t: float, cb: Callable) -> void: s.call("_after", t, cb)
	var me := func() -> Vector3: return s.call("_on_ground", p.position)
	var chest := func() -> Vector3: return s.call("_chest")
	var fwd: Vector3 = s.call("_fwd")
	var aim := func() -> Vector3:
		if target and is_instance_valid(target):
			return target.position + Vector3(0, float(target.get("height")) * 0.55, 0)
		return center + Vector3(0, 0.8, 0)
	var busy := 0.8
	p._skill_t = maxf(p._skill_t, 3.2)
	match id:
		# ============ ABYSSAL SOVEREIGN
		"HC_AB1":
			busy = 0.85
			s.call("_pose", ["2H_Melee_Attack_Slice"], 1.5)
			p.call("_class_trail", 1.8)
			for k in 1 + lv / 2:
				aft.call(0.28 + 0.20 * k, func():
					if k > 0:
						s.call("_pose", ["2H_Melee_Attack_Chop"], 1.9)
					s.call("cut", chest.call() + fwd * 0.6, p.yaw, 0.12 - 0.9 * k, 3.6, VOID.lightened(0.15), 3.9, 0.34, 1.0 - 2.0 * (k % 2))
					s.call("wave", chest.call() + fwd * 0.8, chest.call() + fwd * (7.5 + lv), VOID, 2.6 + 0.3 * lv, 0.1 - 0.9 * k)
					dn.call("fissure", me.call() + fwd * 3.6, 3.2 + 0.3 * lv, VOID, 1.3)
					var l := _near(p.position + fwd * 3.6, 3.4 + r * 0.25)
					var got := _hit(l, mul, 1.0 + lv / 2, 0.4)
					if got > 0:
						p.call("heal", int(got * ev))
					main.call("shake", 0.22))
		"HC_AB3":
			busy = 1.0
			s.call("_pose", ["Spellcast_Raise", "Cheer"], 1.3)
			s.call("circle", me.call(), r, VOID, 1.4)
			s.call("tornado", me.call(), r * 0.55, VOID, 1.0)
			dn.call("sky_circle", p.position + Vector3(0, 4.2, 0), 2.4, VOID, 1.3)
			wells.append({"pos": p.position, "r": r, "t": 0.75})
			aft.call(0.78, func():
				s.call("_pose", ["2H_Melee_Attack_Spinning", "2H_Melee_Attack_Spin"], 1.5)
				for k in 2:
					s.call("cut", chest.call() + Vector3(0, 0.3 - 0.5 * k, 0), p.yaw + k * PI, 0.08, 4.0, VOID, 5.8, 0.4)
				s.call("boom", chest.call(), 3.4, VOID, 0.45)
				s.call("crack", me.call(), 4.2, VOID, 1.2)
				main.call("shake", 0.3)
				var l := _near(p.position, 5.0)
				_hit(l, mul, 1.0)
				_status(l, "slow", ev))
		"HC_AB4":
			busy = 1.1
			s.call("_pose", ["Spellcast_Raise", "Cheer"], 1.0)
			p.iframe = maxf(p.iframe, 1.0)
			for k in 3:
				aft.call(0.14 * k, func(): dn.call("sky_circle", p.position + Vector3(0, 3.0 + 1.6 * k, 0), 3.2 - 0.7 * k, VOID, 1.8, 1.0 - 2.0 * (k % 2)))
			aft.call(0.55, func():
				if domain.has("node") and is_instance_valid(domain["node"]):
					domain["node"].queue_free()
				var mat := _mat(DOME, VOID)
				var n := _sphere(1.0, mat)
				n.set_meta("mat", mat)
				add_child(n)
				n.global_position = me.call()
				domain = {"pos": p.position, "r": r, "t": 8.0, "tick": 0.1, "mul": mul, "node": n}
				dn.call("fissure", me.call(), r, VOID, 2.6)
				s.call("quake", me.call(), r * 0.8, VOID)
				Snd.play("earth", p.position, 5.0, 0.05, 0.6)
				main.call("shake", 0.5))
		# ============ AEGIS SERAPH
		"HC_AE1":
			busy = 0.7
			s.call("_pose", ["Cheer", "Block"], 1.4)
			shield = int(p.max_hp * ev)
			shield_t = 10.0
			for a in main.allies:
				if is_instance_valid(a) and a.alive and a.position.distance_to(p.position) < 16.0:
					a.ward = int(a.max_hp * ev)
					a.ward_t = Time.get_ticks_msec() / 1000.0 + 10.0
					s.call("pillar", a.position, 0.9, 7.0, SUN, 0.9, 0.2)
			s.call("pillar", p.position, 1.6, 12.0, SUN, 1.2, 0.2)
			s.call("circle", me.call(), 5.0, SUN, 1.6)
			for k in 3:
				aft.call(0.12 * k, func(): fx.call("ring", chest.call(), SUN, 2.4 + 1.6 * k, 0.5))
		"HC_AE2":
			busy = 0.85
			s.call("aura", SUN, 0.7)
			aft.call(0.08, func():
				s.call("_pose", ["2H_Melee_Attack_Stab", "1H_Melee_Attack_Stab"], 1.5)
				p.call("_class_trail", 2.0)
				var t: Vector3 = aim.call()
				s.call("wave", chest.call(), t, SUN, 2.2, PI * 0.5)
				s.call("_step_to", t - (t - p.position).normalized() * 1.6, 0.14))
			aft.call(0.26, func():
				var l: Array = [target] + p.call("_more_targets", target, int(d.get("n", 1)) - 1)
				s.call("boom", aim.call(), 1.8, SUN, 0.4)
				s.call("pillar", s.call("_on_ground", aim.call()), 0.9, 9.0, SUN, 0.8, 0.2)
				_hit(l, mul, 1.35)
				_status(l, "stun", ev)
				main.call("shake", 0.25))
			aft.call(0.52, func():
				s.call("_slash_at", 1, 3.4, SUN, 1.7)
				_hit([target], mul, 3.9))
		"HC_AE3":
			busy = 1.1
			s.call("_pose", ["2H_Melee_Attack_Spinning", "2H_Melee_Attack_Spin"], 1.1)
			s.call("circle", me.call(), r, SUN, 1.8)
			for k in 8:
				var dir := Vector3(sin(k * TAU / 8.0), 0, cos(k * TAU / 8.0))
				aft.call(0.07 * k, func(): s.call("pillar", s.call("_on_ground", p.position + dir * r * 0.72), 0.7, 6.0, SUN, 0.8, 0.2))
			for k in 3:
				aft.call(0.18 + 0.26 * k, func():
					s.call("cut", chest.call(), p.yaw + k * 2.1, 0.06, r * 0.72, SUN, 5.9, 0.4)
					_hit(_near(p.position, r), mul, 3.0))
			aft.call(0.9, func(): _heal_party(ev))
		"HC_AE4":
			busy = 1.9
			p.iframe = maxf(p.iframe, 1.6)
			dn.call("sky_circle", p.position + Vector3(0, 9.0, 0), r * 0.9, SUN, 2.8)
			dn.call("sky_circle", p.position + Vector3(0, 7.4, 0), r * 0.55, SUN.lightened(0.3), 2.8, -1.0)
			dn.call("_rise", 10.0, func():
				s.call("quake", me.call(), r * 0.9, SUN)
				s.call("crack", me.call(), r * 0.8, SUN, 2.0)
				s.call("pillar", me.call(), 2.4, 18.0, SUN, 1.2, 0.2)
				main.call("shake", 0.55)
				var l := _near(p.position, r)
				_hit(l, mul, 2.5)
				_status(l, "stun", ev)
				_heal_party(0.2)
				for w in 3:
					aft.call(0.22 + 0.26 * w, func():
						for k in 7:
							var q := Vector3.FORWARD.rotated(Vector3.UP, randf() * TAU) * r * sqrt(randf())
							s.call("pillar", s.call("_on_ground", p.position + q), 0.55, 11.0, SUN, 0.5, 0.15)
						_hit(_near(p.position, r), mul, 5.0)))
			aft.call(1.75, func(): _heal_party(0.2))
		# ============ CHRONO MARKSMAN
		"HC_CH1":
			busy = 0.8
			s.call("_pose", ["2H_Ranged_Aiming", "2H_Ranged_Shoot"], 1.4)
			dn.call("sky_circle", chest.call() + fwd * 1.3, 0.01, TIME_C, 0.1)
			s.call("circle", me.call(), 2.2, TIME_C, 1.0)
			aft.call(0.34, func():
				s.call("_pose", ["2H_Ranged_Shoot"], 1.7)
				Snd.any("bow", 2, null, 2.0, 0.8)
				var from: Vector3 = chest.call() + fwd * 0.7
				var ln := 22.0 + 2.0 * lv
				for k in 3:
					s.call("_arrow", from + Vector3(0, 0.08 * (k - 1), 0), from + fwd * ln, 0.16 + 0.03 * k, TIME_C.lightened(0.25 * k), 0.16 - 0.04 * k)
				s.call("_zap", from, from + fwd * ln, TIME_C, 0.20, 0.35, 4)
				p._last_crit = false
				var l := _line(p.position, fwd, ln, 1.2 + 0.15 * lv)
				_hit(l, mul, 1.0)
				for m in l:
					s.call("boom", m.position + Vector3(0, float(m.get("height")) * 0.5, 0), 1.0, TIME_C, 0.3)
				if p._last_crit:
					p.skill_cd = 0.0
					fx.call("number", p.position + Vector3(0, 2.9, 0), Bridge.t("WAKTU DIPUTAR"), 3))
		"HC_CH2":
			busy = 0.5
			var hi := int(p.hp)
			var back: Vector3 = p.position
			if not _past.is_empty():
				back = _past[0][1]
			for q in _past:
				hi = maxi(hi, int(q[2]))
			for k in 4:
				aft.call(0.05 * k, func(): dn.call("ghost", TIME_C, 0.6))
			dn.call("sky_circle", p.position + Vector3(0, 0.15, 0), 2.6, TIME_C, 0.9, -1.0)
			p.iframe = maxf(p.iframe, 0.7)
			aft.call(0.18, func():
				if p.mount_node == null and back.distance_to(p.position) < 45.0 and main.world.call("walkable", back.x, back.z):
					p.call("place_at", back, p.yaw)
				s.call("circle", me.call(), 2.6, TIME_C, 1.0)
				s.call("aura", TIME_C, 0.9)
				p.call("heal", maxi(0, hi - int(p.hp)) + int(p.max_hp * ev)))
		"HC_CH3":
			busy = 1.0
			s.call("_pose", ["2H_Ranged_Shoot"], 1.5)
			_clock_face(center, r, 1.7)
			for k in 12:
				aft.call(0.22 + 0.075 * k, func():
					var a := k * TAU / 12.0
					var q: Vector3 = s.call("_on_ground", center + Vector3(sin(a), 0, -cos(a)) * r * 0.72)
					s.call("_arrow", q + Vector3(0, 13, 0), q, 0.14, TIME_C, 0.07)
					aft.call(0.14, func(): s.call("boom", q + Vector3(0, 0.4, 0), 0.9, TIME_C, 0.3))
					if k % 3 == 2:
						_hit(_near(center, r), mul, 5.0))
			aft.call(1.3, func():
				s.call("pillar", s.call("_on_ground", center), r * 0.4, 10.0, TIME_C, 0.8, 0.2)
				var l := _near(center, r)
				_hit(l, mul, 5.0)
				_status(l, "slow", ev))
		"HC_CH4":
			busy = 1.0
			s.call("_pose", ["2H_Ranged_Aiming", "2H_Ranged_Shoot"], 1.1)
			aft.call(0.3, func(): s.call("_arrow", chest.call(), p.position + Vector3(0, 16, 0) + fwd * 2.0, 0.25, TIME_C, 0.12))
			aft.call(0.6, func():
				if stasis.has("node") and is_instance_valid(stasis["node"]):
					stasis["node"].queue_free()
				var mat := _mat(DOME, TIME_C)
				mat.set_shader_parameter("deep", Color(0.02, 0.10, 0.16))
				var n := _sphere(r, mat)
				n.set_meta("mat", mat)
				add_child(n)
				n.global_position = s.call("_on_ground", center)
				_clock_face(center, r, 3.4)
				var hps := {}
				var l := _near(center, r)
				for m in l:
					hps[m] = int(m.get("hp"))
				_status(l, "stun", ev)
				_status(l, "slow", ev + 1.0)
				stasis = {"pos": center, "r": r, "t": 3.5, "mul": mul, "hp": hps, "node": n}
				Snd.play("cast_ice", center, 4.0, 0.0, 0.7))
		# ============ NIGHTFALL EXECUTIONER
		"HC_NI1":
			busy = 0.75
			s.call("dust", p.position, 0.7, Color(0.10, 0.02, 0.06, 0.8), 0.6, 16)
			dn.call("ghost", CRIM, 0.5)
			var o: Vector3 = aim.call()
			var v := (o - p.position) * Vector3(1, 0, 1)
			s.call("_step_to", p.position + v + v.normalized() * 1.7, 0.10)
			for k in 3:
				aft.call(0.16 + 0.15 * k, func():
					p.call("face_point", aim.call())
					s.call("_swing", k, 2.2)
					var side := Vector3(cos(float(p.yaw)), 0, -sin(float(p.yaw))) * (1.4 if k % 2 == 0 else -1.4)
					dn.call("ghost", CRIM, 0.45, side * 2.0)
					s.call("cut", aim.call(), p.yaw + 0.9 * (k - 1), 0.9 - 0.9 * k, 2.5, CRIM, 3.4, 0.28, 1.0 - 2.0 * (k % 2))
					_hit([target] + p.call("_more_targets", target, int(d.get("n", 1)) - 1), mul, 2.0 if k == 0 else 4.0, 1.0))
		"HC_NI2":
			busy = 0.9
			s.call("_pose", ["Dualwield_Melee_Attack_Slice"], 1.5)
			for sd in [-1.0, 1.0]:
				var disc := MeshInstance3D.new()
				disc.mesh = Sig.mesh("Sig_Nightfall", 1.25 + 0.12 * lv)
				disc.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
				var side: Vector3 = Vector3(fwd.z, 0, -fwd.x) * sd
				var far := center + Vector3(0, 1.0, 0)
				var from: Vector3 = chest.call()
				s.call("_add", disc, 0.95, func(n, k, _dt):
					var out := clampf(k / 0.42, 0.0, 1.0)
					var ret := clampf((k - 0.58) / 0.42, 0.0, 1.0)
					var a: float = k * TAU * 1.5
					var orbit := Vector3(cos(a), 0, sin(a)) * r * 0.55 * sin(clampf(k / 1.0, 0.0, 1.0) * PI)
					var pos: Vector3 = from.lerp(far, out) + side * sin(out * PI) * 2.2 + orbit * out
					if ret > 0.0:
						pos = pos.lerp(p.position + Vector3(0, 1.1, 0), ret * ret)
					(n as Node3D).global_transform = Transform3D(Basis(Vector3.RIGHT, PI * 0.5) * Basis(Vector3(0, 0, 1), k * 42.0 * sd), pos))
			for k in 4:
				aft.call(0.34 + 0.13 * k, func():
					s.call("cut", center + Vector3(0, 0.9, 0), k * 1.7, 0.05, maxf(r * 0.7, 2.4), CRIM, 5.4, 0.3)
					_hit(_near(center, r), mul, 4.0))
		"HC_NI3":
			busy = 0.5
			s.call("_pose", ["Spellcast_Raise", "Cheer"], 1.7)
			for k in 3:
				aft.call(0.1 * k, func(): s.call("dust", p.position, 1.6 + 0.5 * k, Color(0.07, 0.02, 0.05, 0.75), 1.4, 26))
			dn.call("ghost", CRIM, 0.8)
			mist_t = 10.0
			p.call("add_buff", str(d.get("name", "")), CRIM, 10.0, ev, 0.0)
		"HC_NI4":
			busy = 2.3
			p.iframe = maxf(p.iframe, 2.4)
			s.call("circle", s.call("_on_ground", center), maxf(r, 4.0), CRIM, 2.3)
			dn.call("sky_circle", center + Vector3(0, 5.5, 0), 3.2, CRIM, 2.3)
			var cage := _mat(DOME, CRIM)
			cage.set_shader_parameter("deep", Color(0.05, 0.0, 0.01))
			var ball := _sphere(maxf(r, 4.0), cage)
			s.call("_add", ball, 2.1, func(n, k, _dt):
				(n as Node3D).position = s.call("_on_ground", center)
				(n as Node3D).scale = Vector3.ONE * maxf(r, 4.0) * (0.3 + 0.7 * smoothstep(0.0, 0.1, k)) * (1.0 - 0.5 * smoothstep(0.86, 1.0, k))
				cage.set_shader_parameter("a", 1.0 - smoothstep(0.85, 1.0, k)))
			for k in 10:
				aft.call(0.12 + 0.15 * k, func():
					var o: Vector3 = aim.call()
					var a := k * TAU * 0.382
					dn.call("ghost", CRIM, 0.4)
					s.call("_step_to", o * Vector3(1, 0, 1) + Vector3(sin(a), 0, cos(a)) * 2.0 + Vector3(0, p.position.y, 0), 0.08)
					s.call("_swing", k, 2.6)
					s.call("cut", o, a, 1.3 - 0.55 * (k % 5), 2.9, CRIM if k % 2 == 0 else Color(0.35, 0.05, 0.12), 3.8, 0.26, 1.0 - 2.0 * (k % 2))
					var l := _near(o, maxf(r, 2.5))
					_hit(l, mul, 15.0))
			aft.call(1.85, func():
				var o: Vector3 = aim.call()
				s.call("_pose", ["Dualwield_Melee_Attack_Stab"], 1.6)
				for k in 6:
					s.call("cut", o, k * PI / 3.0, PI * 0.5 - 0.35 * k, 4.2, CRIM, 3.0, 0.45)
				s.call("boom", o, 3.6, CRIM, 0.5)
				main.call("shake", 0.5)
				_hit(_near(o, maxf(r, 3.0)), mul, 3.0, 0.0, true))
		# ============ DIMENSION WEAVER
		"HC_WE1":
			busy = 0.7
			s.call("_pose", ["Spellcast_Raise"], 1.4)
			dn.call("sky_circle", p.position + Vector3(0, 0.15, 0), 3.0, STAR, 1.2)
			_open_gates()
			armory_t = 15.0
			armory_mul = 0.30 + 0.06 * lv
			p.call("add_buff", str(d.get("name", "")), STAR, 15.0, ev, 0.0)
			for k in 4:
				aft.call(0.08 * k, func():
					if k < _gates.size() and is_instance_valid(_gates[k]):
						s.call("boom", (_gates[k] as Node3D).global_position, 0.8, STAR, 0.3))
		"HC_WE2":
			busy = 0.75
			s.call("_pose", ["Spellcast_Shoot"], 1.4)
			dn.call("orbs", lv, STAR, 0.7)
			aft.call(0.24, func():
				var from: Vector3 = chest.call() + fwd * 0.9 + Vector3(0, 0.3, 0)
				s.call("_zap", from, aim.call(), STAR, 0.24, 0.3, 4)
				s.call("ball", from, aim.call(), 0.34 + 0.05 * lv, STAR, 0.0, func():
					var o: Vector3 = aim.call()
					s.call("boom", o, maxf(r, 2.0), STAR, 0.5)
					for k in 5:
						s.call("_zap", o, o + Vector3(sin(k * 1.257), 0.25, cos(k * 1.257)) * r, STAR.lightened(0.3), 0.08, 0.3, 4)
					_hit(_near(o, maxf(r, 2.0)), mul, 1.0)
					main.call("shake", 0.2), 34.0))
		"HC_WE3":
			busy = 0.9
			s.call("_pose", ["Spellcast_Long", "Spellcast_Raise"], 1.4)
			var at := center
			s.call("circle", s.call("_on_ground", at), r, Color(0.45, 0.35, 1.0), 2.0)
			for k in 3:
				dn.call("sky_circle", at + Vector3(0, 0.6 + 0.8 * k, 0), r * (0.9 - 0.25 * k), STAR, 1.9, 1.0 - 2.0 * (k % 2))
			var hole := _mat(DOME, STAR)
			hole.set_shader_parameter("deep", Color(0, 0, 0.02))
			var core := _sphere(1.0, hole)
			s.call("_add", core, 1.75, func(n, k, _dt):
				(n as Node3D).position = at + Vector3(0, 1.1, 0)
				(n as Node3D).scale = Vector3.ONE * (0.3 + 1.1 * k) * (1.0 - smoothstep(0.93, 1.0, k)))
			wells.append({"pos": at, "r": r * 1.15, "t": 1.6})
			for k in 3:
				aft.call(0.4 + 0.4 * k, func(): _hit(_near(at, r), mul, 6.0))
			aft.call(1.72, func():
				s.call("boom", at + Vector3(0, 1.1, 0), r * 0.85, STAR, 0.5)
				s.call("crack", s.call("_on_ground", at), r * 0.8, STAR, 1.2)
				main.call("shake", 0.4)
				var l := _near(at, r)
				_hit(l, mul, 2.0)
				_status(l, "slow", ev))
		"HC_WE4":
			busy = 1.2
			s.call("_pose", ["Spellcast_Raise"], 1.0)
			for k in 4:
				aft.call(0.1 * k, func(): dn.call("sky_circle", p.position + Vector3(0, 0.2 + 1.7 * k, 0), 3.4 - 0.5 * k, STAR, 1.7, 1.0 - 2.0 * (k % 2)))
			aft.call(0.7, func():
				_summon_guard(mul, lv)
				s.call("pillar", guard.global_position, 2.2, 18.0, STAR, 1.2, 0.2)
				s.call("quake", guard.global_position, 5.0, STAR)
				main.call("shake", 0.45))
		# ============ VALKYRIE / EINHERJAR ASCENDANT
		"HC_VA1":
			busy = 1.25
			for m in _near(center, r + 1.0):
				broken[m] = 6.0
			for k in 8:
				aft.call(0.02 + 0.125 * k, func():
					var o: Vector3 = aim.call()
					if k % 2 == 0:
						var a := k * TAU * 0.382 + float(p.yaw)
						s.call("_step_to", o * Vector3(1, 0, 1) + Vector3(sin(a), 0, cos(a)) * 2.2 + Vector3(0, p.position.y, 0), 0.09)
						dn.call("ghost", STORM, 0.35)
					p.call("face_point", o)
					s.call("_slash_at", k, 3.0, STORM if k % 2 == 0 else GOLD, 2.5)
					if k % 3 == 2:
						s.call("bolt", s.call("_on_ground", o), GOLD, 12.0, 0.35)
					for m in _near(o, r):
						broken[m] = 6.0
					_hit(_near(o, maxf(r, 2.6)), mul, 8.0))
			aft.call(1.05, func(): s.call("tornado", me.call(), 2.4, STORM, 0.8))
		"HC_VA2":
			busy = 0.8
			s.call("_pose", ["2H_Melee_Attack_Chop"], 1.5)
			p.call("_class_trail", 1.8)
			aft.call(0.3, func():
				var ln := 11.0 + lv
				s.call("wave", chest.call() + fwd * 0.6, chest.call() + fwd * ln, GOLD, 2.8, PI * 0.5)
				for k in 5 + lv:
					aft.call(0.035 * k, func(): s.call("bolt", s.call("_on_ground", p.position + fwd * (1.6 + k * ln / (5.0 + lv))), GOLD, 11.0, 0.4))
				_hit(_line(p.position, fwd, ln, 1.5), mul, 1.0)
				main.call("shake", 0.25))
		"HC_VA3":
			busy = 0.5
			s.call("_pose", ["Cheer"], 1.7)
			s.call("tornado", p.position, 1.9, STORM, 1.4, true)
			s.call("aura", GOLD, 1.3)
			tempo_t = 10.0
			p.call("add_buff", str(d.get("name", "")), STORM, 10.0, ev, 0.0)
		"HC_VA4":
			busy = 1.9
			p.iframe = maxf(p.iframe, 1.9)
			s.call("tornado", me.call(), 2.6, STORM, 1.0)
			s.call("circle", me.call(), r, GOLD, 2.2)
			for k in 3:
				aft.call(0.16 * k, func(): dn.call("ghost", GOLD, 0.5))
			dn.call("_rise", 15.0, func():
				s.call("giant_sword", me.call(), 8.0 + lv, GOLD)
				s.call("quake", me.call(), r * 0.9, GOLD)
				dn.call("fissure", me.call(), r * 0.8, GOLD, 2.2)
				main.call("shake", 0.65)
				Snd.play("earth", p.position, 6.0, 0.0, 0.7)
				var l := _near(p.position, r)
				_hit(l, mul, 2.0)
				_status(l, "stun", ev)
				for w in 3:
					aft.call(0.16 + 0.17 * w, func():
						fx.call("ring", me.call() + Vector3(0, 0.3, 0), GOLD, r * (0.4 + 0.3 * w), 0.5)
						for k in 6:
							var a := k * TAU / 6.0 + w * 0.5
							s.call("bolt", s.call("_on_ground", p.position + Vector3(sin(a), 0, cos(a)) * r * (0.3 + 0.3 * w)), STORM if k % 2 == 0 else GOLD, 13.0, 0.4)
						_hit(_near(p.position, r), mul, 6.0)))
			aft.call(0.62, func(): dn.call("sky_circle", p.position + Vector3(0, 1.0, 0), 3.0, GOLD, 0.8))
		_:
			return false
	p.busy = busy
	p.cast_t = busy
	return true

## Muka jam bercahaya di tanah: dua belas garis dan dua jarum yang berputar.
func _clock_face(at: Vector3, r: float, dur: float) -> void:
	var s := _s()
	s.call("circle", s.call("_on_ground", at), r, TIME_C, dur)
	var root := Node3D.new()
	var mat: Material = fx.call("_unlit", TIME_C.lightened(0.3))
	var bar := func(w: float, l: float, off: float, ang: float) -> MeshInstance3D:
		var b := BoxMesh.new()
		b.size = Vector3(w, 0.03, l)
		b.material = mat
		var mi := MeshInstance3D.new()
		mi.mesh = b
		mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		mi.transform = Transform3D(Basis(Vector3.UP, ang), Basis(Vector3.UP, ang) * Vector3(0, 0, -off))
		return mi
	for i in 12:
		root.add_child(bar.call(0.10 if i % 3 == 0 else 0.05, r * (0.20 if i % 3 == 0 else 0.11), r * 0.84, i * TAU / 12.0))
	var h1 := Node3D.new()
	var h2 := Node3D.new()
	h1.add_child(bar.call(0.12, r * 0.66, r * 0.30, 0.0))
	h2.add_child(bar.call(0.18, r * 0.42, r * 0.18, 0.0))
	root.add_child(h1)
	root.add_child(h2)
	s.call("_add", root, dur, func(n, k, _dt):
		(n as Node3D).position = s.call("_on_ground", at) + Vector3(0, 0.22, 0)
		(n as Node3D).scale = Vector3.ONE * (smoothstep(0.0, 0.08, k) * (1.0 - smoothstep(0.93, 1.0, k)) + 0.001)
		h1.rotation.y = -k * dur * 3.2
		h2.rotation.y = -k * dur * 0.9)
