extends Node3D
## Pet yang mengikuti pemain di dunia 3D: menyerang monster yang sedang dilawan dan memakai 2 skill terpasang
## secara otomatis. Data (level, serangan, perlengkapan, skill) dari sesi launcher (kunci "pets" dan "petGear").

const BeastScript = preload("res://scripts/beast.gd")
const FLYERS := ["FAIRY", "OWL", "PHOENIX"]

var data: Dictionary = {}
var beast: Node3D
var main: Node
var world: Node3D
var fx: Node3D
var cds := [2.0, 4.0]
var _atk_cd := 1.0
var _target: Node3D = null
var _lunge := 0.0

var side_x := 1.5          # letak di samping pemain (roh panggilan di sisi lain)
var share := 0.12          # bagian ATK pemilik yang ikut dihitung
var life := -1.0           # sisa umur roh panggilan (detik); -1 = pet biasa
var rig: Node3D = null     # golem memakai rig monster
var _t := 0.0
var _hitw := 0.0

func setup(d: Dictionary, m: Node, f: Node3D) -> void:
	data = d
	main = m
	fx = f
	if str(d.get("kind", "")) == "GOLEM":
		rig = load("res://scripts/mob_rig.gd").build("golem", 2.0)
		add_child(rig)
		return
	beast = BeastScript.new()
	add_child(beast)
	beast.call("build", str(d.get("kind", "SLIME")), 0.38)

static func gear_of(d: Dictionary) -> Array:
	var worn = d.get("gear", [])
	var out := []
	for g in Bridge.session.get("petGear", []):
		if g is Dictionary and worn is Array and (worn as Array).has(str(g.get("id", ""))):
			out.append(g)
	return out

static func attack_of(d: Dictionary) -> int:
	var v := int(d.get("atk0", 5))
	for g in gear_of(d):
		v += int(g.get("atk", 0))
	return v

static func buff_of(d: Dictionary) -> int:
	var v := int(d.get("buff0", 1))
	for g in gear_of(d):
		v += int(g.get("buff", 0))
	return v

static func skill(d: Dictionary, id: String) -> Dictionary:
	for k in d.get("skills", []):
		if k is Dictionary and str(k.get("id", "")) == id:
			return k
	return {}

func _hit(m: Node3D, mul: float, col: Color, p: Node3D) -> void:
	if m == null or not is_instance_valid(m) or not m.get("alive"):
		return
	# serangan pet + sebagian kecil ATK pemilik supaya tetap berguna di level tinggi
	var base := attack_of(data) + int(p.get("atk")) * share
	var dmg := maxi(1, int((base * mul - int(m.get("defense")) * 0.25) * randf_range(0.9, 1.1)))
	var at: Vector3 = m.position + Vector3(0, float(m.get("height")) * 0.6, 0)
	fx.call("burst", at, col, 8, 3.5)
	if m.call("take_damage", dmg, false, position):
		main.call("on_kill", m)

func update(delta: float, p: Node3D, w: Node3D) -> void:
	world = w
	for i in 2:
		cds[i] = maxf(float(cds[i]) - delta, 0.0)
	_atk_cd = maxf(_atk_cd - delta, 0.0)
	_lunge = maxf(_lunge - delta, 0.0)
	var flying: bool = p.get("flying")
	var py: float = p.get("yaw")
	var side := Vector3(cos(py), 0, -sin(py))
	var goal: Vector3 = p.position + Vector3(sin(py), 0, cos(py)) * -1.5 + side * (side_x if p.get("mount_node") == null else side_x * 1.75)
	# sasaran: monster yang dikunci / sedang melawan pemain
	_target = null
	if not flying and p.get("alive") and w.get("is_interior") != true:
		var best := 13.0
		for m in main.call("monsters_near", p.position, 13.0):
			var mn: Node3D = m
			if not bool(mn.get("engaged")):
				continue
			var d := mn.position.distance_to(p.position)
			if mn == main.get("target_lock"):
				d = 0.0
			if d < best:
				best = d
				_target = mn
	if _target:
		var away := (position - _target.position)
		away.y = 0.0
		if away.length() < 0.1:
			away = Vector3(1, 0, 0)
		goal = _target.position + away.normalized() * (float(_target.get("radius")) + 1.3)
	var to := goal - position
	to.y = 0.0
	var mv := to.length() > 0.45
	if to.length() > 28.0:
		position = goal
	elif mv:
		position += to * clampf(delta * 3.5, 0.0, 1.0)
		if not flying and w.has_method("push_out"):
			# pet juga tidak menembus pohon, rumah, NPC, dan monster (bila tertinggal jauh ia menyusul langsung)
			var np := Vector2(position.x, position.z)
			var out: Vector2 = w.call("push_dynamic", w.call("push_out", np, 0.3), 0.3, self)
			position.x = out.x
			position.z = out.y
	var look := (_target.position - position) if _target else to
	if (mv or _target) and Vector2(look.x, look.z).length() > 0.1:
		rotation.y = lerp_angle(rotation.y, atan2(look.x, look.z), clampf(delta * 8.0, 0.0, 1.0))
	var gy: float = w.call("height_at", position.x, position.z)
	if flying:
		# pet terbang ikut naik; yang lain duduk dekat pundak tunggangan
		gy = p.position.y + 1.0
	position.y = lerpf(position.y, gy, clampf(delta * (6.0 if flying else 14.0), 0.0, 1.0))
	_t += delta
	_hitw = maxf(_hitw - delta * 2.2, 0.0)
	if rig:
		rig.call("animate", _t, _t * 5.0, 1.0 if mv else 0.0, _hitw if _hitw > 0.0 else -1.0)
	else:
		beast.call("animate", delta, mv, 1.25)
	if _target:
		_fight(p)
	elif p.get("alive") and not flying:
		_care(p)

func _slots() -> Array:
	var s = data.get("slots", [])
	return s if s is Array else []

func _fight(p: Node3D) -> void:
	var near := position.distance_to(_target.position) < float(_target.get("radius")) + 3.2
	for i in mini(2, _slots().size()):
		var k := skill(data, str(_slots()[i]))
		if k.is_empty() or float(cds[i]) > 0.0 or not near:
			continue
		if _use(k, p):
			cds[i] = float(k.get("cd", 8))
			_atk_cd = maxf(_atk_cd, 0.8)
			return
	if near and _atk_cd <= 0.0:
		_atk_cd = 1.6
		_strike()
		var tg := _target
		get_tree().create_timer(0.25).timeout.connect(func():
			if is_instance_valid(tg):
				_hit(tg, 1.0, Color(1.0, 0.95, 0.8), p))

## Di luar pertempuran hanya skill pemulihan yang dipakai, bila memang perlu.
func _care(p: Node3D) -> void:
	for i in mini(2, _slots().size()):
		var k := skill(data, str(_slots()[i]))
		if not k.is_empty() and float(cds[i]) <= 0.0 and str(k.get("type", "")) in ["HEAL", "MANA"] and _use(k, p):
			cds[i] = float(k.get("cd", 8))
			return

func _use(k: Dictionary, p: Node3D) -> bool:
	var col := Color.html(str(k.get("col", "FFFFFF")))
	var pw := float(k.get("power", 1.0))
	var tg := _target
	match str(k.get("type", "ATTACK")):
		"HEAL":
			if float(p.get("hp")) / float(maxi(int(p.get("max_hp")), 1)) > 0.80:
				return false
			p.call("heal", int(int(p.get("max_hp")) * pw))
			fx.call("ring", p.position, col, 2.2, 0.5)
		"MANA":
			var mx := int(p.get("max_mp"))
			if float(p.get("mp")) / float(maxi(mx, 1)) > 0.80:
				return false
			var amt := int(mx * pw)
			p.set("mp", mini(mx, int(p.get("mp")) + amt))
			fx.call("number", p.position + Vector3(0, 2.2, 0), "+%d MP" % amt, 3)
			fx.call("ring", p.position, col, 2.2, 0.5)
		"ATK_UP":
			p.call("add_buff", str(k.get("name", "")), col, 10.0, pw, 0.0)
			fx.call("ring", p.position, col, 2.6, 0.5)
		"DEF_UP":
			p.call("add_buff", str(k.get("name", "")), col, 10.0, 0.0, pw)
			fx.call("ring", p.position, col, 2.6, 0.5)
		"AREA", "SLOW":
			var at := tg.position
			fx.call("ring", at, col, 4.2, 0.5)
			fx.call("burst", at + Vector3(0, 0.6, 0), col, 26, 6.0)
			for m in main.call("monsters_near", at, 4.2):
				_hit(m, pw, col, p)
				if str(k.get("type")) == "SLOW" and is_instance_valid(m):
					m.call("apply_status", "slow", 4.0)
		"STUN":
			var wide := str(k.get("id", "")) == "dragon_roar"
			for m in (main.call("monsters_near", tg.position, 4.2) if wide else [tg]):
				_hit(m, pw, col, p)
				if is_instance_valid(m):
					m.call("apply_status", "stun", 1.5)
			fx.call("ring", tg.position, col, 4.2 if wide else 1.8, 0.4)
		_:
			var from := position + Vector3(0, 0.8, 0)
			var to := tg.position + Vector3(0, float(tg.get("height")) * 0.6, 0)
			fx.call("shot", from, to, "orb", func():
				if is_instance_valid(tg):
					_hit(tg, pw, col, p))
	_strike()
	fx.call("number", position + Vector3(0, 1.8, 0), str(k.get("name", "")), 3)
	return true

func _strike() -> void:
	_hitw = 1.0
	if beast:
		beast.call("strike")
