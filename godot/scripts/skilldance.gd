extends RefCounted
## Gerak dan efek tambahan menurut level skill (2-4), bayangan gerak, dan Dark Requiem.
## Level 1 = koreografi dasar di skillfx.gd. Tiap level di atasnya menambah satu babak: putaran, lompatan, lalu penutup besar.
const Snd = preload("res://scripts/sound.gd")

const Vroid = preload("res://scripts/vroid.gd")
const Surf = preload("res://scripts/surf.gd")

## Besar efek menurut level.
const GROW := [1.0, 1.0, 1.16, 1.34, 1.55]
## Bagian damage yang dipindahkan ke babak tambahan.
const SHARE := [0.0, 0.0, 0.15, 0.25, 0.35]
## Skill yang sudah diakhiri hantaman: babak tambahan menjadi pembuka, bukan penutup.
const LEAD := ["BASIC_SWORDSMAN", "KN_SMASH"]
const CASTER := ["FIREBALL", "FROST_NOVA", "STONE_SPIKE", "THUNDER_STRIKE", "HOLY_LANCE", "BASIC_MAGE", "BASIC_CLERIC"]

var s: Node3D          # skillfx
var p: Node3D          # pemain

func _init(fx: Node3D, player: Node3D) -> void:
	s = fx
	p = player

static func style(id: String, melee: bool) -> String:
	if id.begins_with("AS_") or id == "BASIC_ASSASSIN":
		return "SHADOW"
	if id.begins_with("AR_") or id == "BASIC_ARCHER":
		return "BOW"
	if id.begins_with("MG_") or id.begins_with("CL_") or id in CASTER:
		return "MAGIC"
	return "BLADE" if melee else "MAGIC"

static func element(id: String, col: Color) -> Array:
	match id:
		"FIREBALL", "BASIC_MAGE", "MG_PILLAR", "MG_METEOR":
			return ["fire", Color(1.0, 0.45, 0.12)]
		"FROST_NOVA", "MG_LANCE", "MG_BLIZZARD":
			return ["ice", Color(0.55, 0.85, 1.0)]
		"THUNDER_STRIKE", "MG_CHAIN":
			return ["volt", Color(0.32, 0.58, 1.0)]
		"HOLY_LANCE", "BASIC_CLERIC":
			return ["light", Color(1.0, 0.80, 0.30)]
		"STONE_SPIKE":
			return ["stone", Color(0.9, 0.65, 0.35)]
	return ["light" if id.begins_with("CL_") else "orb", Color(1.0, 0.80, 0.30) if id.begins_with("CL_") else col]

## Lama babak tambahan (detik).
static func length(st: String, lv: int) -> float:
	return {"BLADE": [0.0, 0.0, 0.5, 1.05, 1.4], "MAGIC": [0.0, 0.0, 0.35, 0.8, 1.2], "BOW": [0.0, 0.0, 0.35, 0.85, 1.25], "SHADOW": [0.0, 0.0, 0.4, 0.8, 1.2]}[st][lv]

# ---------------------------------------------------------------------------
# Bayangan gerak: salinan badan yang membeku pada pose saat itu lalu memudar
# ---------------------------------------------------------------------------

const GHOST := """shader_type spatial; render_mode unshaded, blend_mix, cull_back, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform float a = 1.0;
void fragment() { float f = 1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0); ALBEDO = mix(col.rgb, vec3(1.0), f * 0.45) * 1.5; ALPHA = a * (0.16 + pow(f, 1.6) * 0.75); }"""
const POOL := 4
static var _gsh: Shader
var _ghosts: Array = []      # {root, sk, mat, busy}
var _sig := ""
var _next := 0

func _build_ghosts(v: Node3D) -> void:
	for g in _ghosts:
		if is_instance_valid(g["root"]):
			(g["root"] as Node).queue_free()
	_ghosts.clear()
	if _gsh == null:
		_gsh = Shader.new()
		_gsh.code = GHOST
	var from: Skeleton3D = v.get("sk")
	for i in POOL:
		var root := Node3D.new()
		var sk := Skeleton3D.new()
		for b in from.get_bone_count():
			sk.add_bone(from.get_bone_name(b))
		for b in from.get_bone_count():
			sk.set_bone_parent(b, from.get_bone_parent(b))
			sk.set_bone_rest(b, from.get_bone_rest(b))
		root.add_child(sk)
		var mat := ShaderMaterial.new()
		mat.shader = _gsh
		for n in from.find_children("*", "MeshInstance3D", true, false):
			var mi := n as MeshInstance3D
			if mi.mesh == null or not mi.is_visible_in_tree() or mi.skin == null or mi.get_parent() != from:
				continue
			var c := MeshInstance3D.new()
			c.mesh = mi.mesh
			c.skin = mi.skin
			c.material_override = mat
			c.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
			sk.add_child(c)
			c.skeleton = c.get_path_to(sk)
		root.visible = false
		s.add_child(root)
		_ghosts.append({"root": root, "sk": sk, "mat": mat, "arms": []})

## Tinggalkan bayangan pada pose sekarang; drift = arah hanyutnya.
func ghost(col: Color, dur := 0.4, drift := Vector3.ZERO) -> void:
	var v: Node3D = Vroid.of(p.get("model"))
	if v == null or v.get("sk") == null:
		return
	var from: Skeleton3D = v.get("sk")
	var w: Node3D = p.call("_find_weapon")
	var sig := "%d|%s|%s" % [from.get_instance_id(), str(v.get("_armor_sig")), str(v.get("body_type"))]
	if sig != _sig:
		_sig = sig
		_build_ghosts(v)
	var g: Dictionary = _ghosts[_next]
	_next = (_next + 1) % POOL
	var root: Node3D = g["root"]
	var sk: Skeleton3D = g["sk"]
	root.global_transform = from.global_transform
	for b in from.get_bone_count():
		sk.set_bone_pose(b, from.get_bone_pose(b))
	for a in g["arms"]:
		if is_instance_valid(a):
			(a as Node).queue_free()
	g["arms"] = []
	if w is MeshInstance3D:
		var c := MeshInstance3D.new()
		c.mesh = (w as MeshInstance3D).mesh
		c.material_override = g["mat"]
		c.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		root.add_child(c)
		c.global_transform = w.global_transform
		g["arms"].append(c)
	var mat: ShaderMaterial = g["mat"]
	mat.set_shader_parameter("col", col)
	root.visible = true
	var turn: int = int(g.get("turn", 0)) + 1
	g["turn"] = turn
	var at := root.position
	# simpul kosong hanya sebagai jam; bayangannya sendiri dipakai ulang
	s.call("_add", Node3D.new(), dur, func(_n, k, _d):
		if g["turn"] != turn or not is_instance_valid(root):
			return
		root.position = at + drift * k
		mat.set_shader_parameter("a", 1.0 - k)
		if k > 0.93:
			root.visible = false)

# ---------------------------------------------------------------------------
# Babak tambahan
# ---------------------------------------------------------------------------

func _after(t: float, cb: Callable) -> void:
	s.call("_after", t, cb)

func _yaw() -> float:
	return float(p.get("yaw"))

func _safe(sec: float) -> void:
	p.set("iframe", maxf(float(p.get("iframe")), sec))

## Lompat tinggi sambil berputar; cb dipanggil saat mendarat. Kembali: lama di udara.
func _rise(up: float, cb: Callable) -> float:
	var air := up * 2.0 / 24.0
	p.set("airborne", true)
	p.set("jump_v", up)
	p.set("jump_h", 0.02)
	_safe(air + 0.1)
	s.call("_pose", ["2H_Melee_Attack_Spin", "2H_Melee_Attack_Spinning"], 1.6)
	_after(air * 0.5, func(): s.call("_pose", ["2H_Melee_Attack_Chop", "1H_Melee_Attack_Jump_Chop", "1H_Melee_Attack_Chop"], clampf(0.85 / (air * 0.5), 1.4, 2.6)))
	_after(air, cb)
	return air

func _twirl(col: Color, r: float) -> void:
	s.call("_pose", ["2H_Melee_Attack_Spinning", "2H_Melee_Attack_Spin"], 1.7)
	p.call("_class_trail", 1.6)
	ghost(col, 0.35)
	for k in 2:
		_after(0.11 * k, func(): s.call("cut", s.call("_chest") + Vector3(0, 0.25 - 0.45 * k, 0), _yaw() + k * PI, 0.12 - 0.24 * k, r, col.lightened(0.15 * k), 5.6, 0.34, 1.0 - 2.0 * k))

func _star(at: Vector3, r: float, col: Color, n: int) -> void:
	for k in n:
		var a := k * TAU / n
		s.call("wave", at + Vector3(0, 0.9, 0), at + Vector3(sin(a) * r, 0.9, cos(a) * r), col.lightened(0.2), 1.5, PI * 0.5)

## st = gaya, h(bagian) = damage babak ini (jumlah bagian = 1).
func encore(st: String, id: String, lv: int, at: Vector3, r: float, col: Color, aim: Callable, h: Callable) -> void:
	var chest := func() -> Vector3: return s.call("_chest")
	match st:
		"BLADE":
			_twirl(col, r * 0.7 + 1.2)
			if lv == 2:
				_after(0.26, func():
					s.call("_swing", 2, 1.9)
					for k in 2:
						s.call("cut", chest.call() + s.call("_fwd") * 0.9, _yaw(), 0.8 - 1.6 * k, 3.4, col.lightened(0.25), 3.4, 0.32, 1.0 - 2.0 * k)
					h.call(1.0))
				return
			_after(0.2, func(): h.call(0.25))
			_after(0.3, func():
				var up := 8.4 if lv == 3 else 12.0
				var air := _rise(up, func():
					var g: Vector3 = s.call("_on_ground", p.position)
					s.call("quake", g, r * (0.75 if lv == 3 else 1.0), col)
					s.call("cut", chest.call() + s.call("_fwd"), _yaw(), PI * 0.5, 4.6, col.lightened(0.3), 3.0, 0.32)
					if lv >= 4:
						s.call("pillar", g, r * 0.3, 9.0, col, 0.9)
						_star(g, r * 1.2, col, 8)
						s.get("main").call("hit_stop", 0.08)
					h.call(0.55))
				# tebasan naik membentuk pusaran
				var n := 4 if lv == 3 else 7
				for i in n:
					_after(air * 0.62 * i / n, func():
						s.call("cut", chest.call(), _yaw() + i * 2.1, 0.35 - 0.1 * (i % 4), 2.6 + 0.25 * i, col.lightened(0.08 * (i % 3)), 4.6, 0.3, 1.0 if i % 2 == 0 else -1.0)
						if lv >= 4 and i % 2 == 0:
							var a := i * 1.5
							ghost(col, 0.5, Vector3(sin(a), 0.3, cos(a)) * 1.6))
				_after(air * 0.3, func(): h.call(0.20)))
		"SHADOW":
			var cross := func(i: int):
				var o: Vector3 = aim.call()
				ghost(col, 0.5)
				var a := _yaw() + PI + 0.9 * i
				s.call("_step_to", o + Vector3(sin(a), 0, cos(a)) * 2.4, 0.09)
				s.call("_slash_at", i, 2.6, col, 2.6)
				s.call("cut", o, a, 0.7 - 1.4 * (i % 2), 2.8, col.lightened(0.25), 3.2, 0.3)
			for i in 2:
				_after(0.15 * i, cross.bind(i))
			_after(0.2, func(): h.call(1.0 if lv == 2 else 0.3))
			if lv >= 3:
				for i in 7:
					_after(0.36 + 0.055 * i, func():
						s.call("cut", aim.call() + Vector3(randf_range(-0.6, 0.6), randf_range(-0.4, 0.6), randf_range(-0.6, 0.6)), randf() * TAU, randf_range(-1.5, 1.5), 2.3, col.lightened(0.1 * (i % 4)), 2.6, 0.24, 1.0 if i % 2 == 0 else -1.0)
						if i % 3 == 0:
							s.call("_swing", i, 2.8)
							ghost(col, 0.35, Vector3(randf_range(-1, 1), 0, randf_range(-1, 1)) * 2.0))
				_after(0.72, func():
					s.call("boom", aim.call(), 1.7, col, 0.35)
					h.call(0.7 if lv == 3 else 0.3))
			if lv >= 4:
				_after(0.86, func():
					for i in 3:
						var a := i * TAU / 3.0
						ghost(col, 0.32, Vector3(sin(a), 0, cos(a)) * 2.6))
				_after(1.05, func():
					var o: Vector3 = aim.call()
					p.call("face_point", o)
					s.call("_pose", ["Dualwield_Melee_Attack_Stab"], 2.0)
					for k in 2:
						s.call("cut", o, _yaw(), 0.8 - 1.6 * k, 5.2, col.lightened(0.3), 3.4, 0.42, 1.0 - 2.0 * k)
					s.call("boom", o, 2.6, col, 0.45)
					s.call("crack", s.call("_on_ground", o), 4.0, col, 1.4)
					s.get("main").call("shake", 0.4)
					s.get("main").call("hit_stop", 0.08)
					h.call(0.4))
		"BOW":
			s.call("_pose", ["2H_Ranged_Shoot"], 2.2)
			var o: Vector3 = chest.call() + s.call("_fwd") * 0.5
			for k in 7:
				s.call("_arrow", o, o + ((aim.call() as Vector3) - o).rotated(Vector3.UP, (k - 3) * 0.1), 0.22, col.lightened(0.2), 0.045)
			_after(0.24, func(): h.call(1.0 if lv == 2 else 0.3))
			if lv >= 3:
				_after(0.3, func():
					# melompat mundur sambil menembak ke langit
					p.set("airborne", true)
					p.set("jump_v", 8.0)
					p.set("jump_h", 0.02)
					_safe(0.7)
					ghost(col, 0.4)
					s.call("_pose", ["2H_Ranged_Shoot"], 1.8)
					for k in 5:
						s.call("_arrow", s.call("_chest"), p.position + Vector3((k - 2) * 1.3, 15, 0) + s.call("_fwd") * 3.0, 0.28, col, 0.045))
				_after(0.55, func(): s.call("arrow_rain", at, maxf(r, 3.4), 18 if lv == 3 else 30, 0.45))
				_after(0.82, func(): h.call(0.7 if lv == 3 else 0.3))
			if lv >= 4:
				s.call("circle", at, maxf(r, 3.6), col, 1.5)
				_after(0.95, func():
					s.call("_arrow", at + Vector3(-3, 20, -2), at, 0.22, col.lightened(0.35), 0.34)
					_after(0.22, func():
						s.call("boom", at + Vector3(0, 0.8, 0), maxf(r, 3.0), col, 0.55)
						s.call("pillar", at, 1.2, 11.0, col, 0.9, 0.3)
						s.call("quake", at, maxf(r, 3.6), col)
						h.call(0.4)))
		_:
			_magic(id, lv, at, maxf(r, 3.0), col, h)

func _drop(el: String, q: Vector3, size: float, col: Color) -> void:
	match el:
		"volt":
			s.call("bolt", q, col, 14.0, 0.25 + size * 0.3)
		"ice":
			s.call("_arrow", q + Vector3(-2, 13, -1), q, 0.24, col, 0.08 * size + 0.05)
			_after(0.22, func(): s.call("spike", q, 1.3 * size + 0.4, true))
		"light":
			s.call("giant_sword", q, 2.0 * size + 0.8, col)
		"stone":
			s.call("spike", q, 1.8 * size + 0.4, false)
			s.call("dust", q, 0.8, Color(0.62, 0.55, 0.45, 0.5), 0.7, 8)
		_:
			s.call("ball", q + Vector3(-3, 13, -2), q, 0.42 * size, col, 0.0, func(): s.call("boom", q + Vector3(0, 0.4, 0), 1.7 * size, col, 0.35), 34.0)

## Bola-bola yang mengitari perapal selama merapal; dipanggil di awal skill.
func orbs(lv: int, col: Color, dur: float) -> void:
	for i in lv + 1:
		var sm := SphereMesh.new()
		sm.radius = 0.16
		sm.height = 0.32
		sm.radial_segments = 10
		sm.rings = 5
		var mi: MeshInstance3D = s.call("_mi", sm, s.call("_mat", "ball", col))
		var a0 := i * TAU / (lv + 1)
		s.call("_add", mi, dur, func(n, k, _d):
			var a: float = a0 + k * dur * 5.0
			(n as Node3D).position = p.position + Vector3(sin(a) * 1.25, 1.1 + 0.9 * k + 0.2 * sin(a * 2.0), cos(a) * 1.25))

func _magic(id: String, lv: int, at: Vector3, r: float, _col: Color, h: Callable) -> void:
	var e := element(id, _col)
	var el: String = e[0]
	var col: Color = e[1]
	s.call("_pose", ["Spellcast_Shoot"], 1.9)
	for i in lv + 1:
		var a := i * TAU / (lv + 1)
		_after(0.05 * i, func(): s.call("ball", s.call("_chest") + Vector3(sin(a), 1.2, cos(a)), at + Vector3(sin(a), 0, cos(a)) * r * 0.4 + Vector3(0, 0.6, 0), 0.24, col, 1.2, func(): s.call("boom", at + Vector3(sin(a) * r * 0.4, 0.6, cos(a) * r * 0.4), 1.2, col, 0.3), 30.0))
	_after(0.3, func(): h.call(1.0 if lv == 2 else 0.25))
	if lv >= 3:
		# lingkaran sihir bertumpuk di atas sasaran
		for k in lv - 1:
			_after(0.08 * k, func(): sky_circle(at + Vector3(0, 3.2 + 2.3 * k, 0), r * (0.8 - 0.17 * k), col, 1.0 + 0.2 * lv, 1.0 - 2.0 * (k % 2)))
		_after(0.22, func(): s.call("_pose", ["Spellcast_Raise"], 1.7))
		var n := 7 if lv == 3 else 10
		for i in n:
			_after(0.32 + 0.045 * i, func():
				var a := i * 2.4
				_drop(el, s.call("_on_ground", at + Vector3(sin(a), 0, cos(a)) * r * sqrt((i + 0.5) / n) * 0.9), 0.75, col))
		_after(0.74, func(): h.call(0.75 if lv == 3 else 0.3))
	if lv >= 4:
		_after(0.85, func(): s.call("_pose", ["Spellcast_Long", "Spellcast_Shoot"], 1.8))
		_after(1.0, func():
			s.call("pillar", at, r * 0.55, 17.0, col, 1.1, 0.35)
			s.call("pillar", at, r * 0.3, 20.0, col.lightened(0.45), 0.9, 0.15)
			_drop(el, at, 1.9, col)
			s.call("quake", at, r * 1.1, col)
			for k in 3:
				_after(0.1 * k, func(): s.get("fx").call("ring", at + Vector3(0, 0.2, 0), col.lightened(0.2), r * (0.8 + 0.35 * k), 0.5))
			s.get("main").call("shake", 0.6)
			h.call(0.45))

## Lingkaran sihir mendatar di udara.
func sky_circle(at: Vector3, r: float, col: Color, dur: float, dir := 1.0) -> void:
	var qm := PlaneMesh.new()
	qm.size = Vector2(2, 2)
	var mat: ShaderMaterial = s.call("_mat", "ground", col, {"kind": 1.0})
	var mi: MeshInstance3D = s.call("_mi", qm, mat)
	mi.position = at
	s.call("_add", mi, dur, func(n, k, _d):
		(n as Node3D).basis = Basis(Vector3.UP, k * dur * 1.6 * dir) * Basis().scaled(Vector3(r, 1, r) * (0.3 + 0.7 * smoothstep(0.0, 0.2, k)))
		mat.set_shader_parameter("prog", 1.0)
		mat.set_shader_parameter("a", smoothstep(0.0, 0.15, k) * (1.0 - smoothstep(0.75, 1.0, k))))

# ---------------------------------------------------------------------------
# Dark Requiem: tarian pedang, pedang diangkat dan disambar petir, lalu dihentakkan hingga tanah retak
# ---------------------------------------------------------------------------

## Detik dalam animasi ayunan saat pedang tepat di atas kepala, dan saat pedang menyentuh tanah.
const CHOP := "2H_Melee_Attack_Chop"
const RAISE_AT := 0.42

func requiem(lv: int, r: float, col: Color, hit: Callable) -> float:
	var main: Node = s.get("main")
	var bright := col.lightened(0.35)
	var rose := Color(0.85, 0.12, 0.42)
	var n := 5 + lv
	var gap := 0.14
	s.call("circle", p.position, r, col, n * gap + 1.9)
	s.call("flakes", p.position, r * 0.8, rose, n * gap + 0.6, 70 + 20 * lv, 7.0)
	# 1. tarian: tebasan makin lebar, berpindah mengitari titik awal, meninggalkan bayangan
	var home := p.position
	for i in n:
		_after(gap * i, func():
			ghost(col if i % 2 == 0 else rose, 0.42)
			if i % 2 == 1 and p.get("mount_node") == null:
				var a := _yaw() + 2.2
				s.call("_step_to", home + Vector3(sin(a), 0, cos(a)) * minf(1.6 + 0.2 * i, r * 0.35), 0.09)
			s.call("_slash_at", i, 2.9 + 0.22 * i, col if i % 2 == 0 else bright, 2.1)
			if lv >= 3:
				s.call("cut", s.call("_chest"), _yaw() + PI, -0.3, 2.6 + 0.2 * i, rose, 3.4, 0.3, -1.0)
			hit.call(n * 2.5))
	var t1 := gap * n + 0.08
	var hold := 0.85 + 0.12 * (lv - 1)
	# 2. pedang diangkat tinggi, petir menyambar bilahnya
	_after(t1, func():
		_raise(hold + 0.25, col, bright, r)
		s.call("aura", col, hold + 0.2)
		s.call("tornado", p.position, 2.4, col, hold + 0.1, true)
		s.call("dust", p.position + Vector3(0, 10, 0), r * 0.7, Color(0.10, 0.06, 0.16, 0.8), hold + 0.6, 26))
	var m := 4 + lv
	for i in m:
		_after(t1 + 0.18 + (hold - 0.25) * i / m, func():
			var tip := sword_tip()
			s.call("_zap", tip + Vector3(randf_range(-4, 4), 15.0, randf_range(-4, 4)), tip, col if i % 2 == 0 else bright, 0.4 + 0.05 * i, 0.3, 9)
			s.call("_flash", tip, col, 8.0, 13.0, 0.22)
			var a := i * 2.4
			s.call("bolt", s.call("_on_ground", p.position + Vector3(sin(a), 0, cos(a)) * r * (0.55 + 0.35 * (i % 2))), col, 14.0, 0.34)
			main.call("shake", 0.16 + 0.03 * i)
			if i < 4:
				hit.call(40.0))
	# 3. hentakan
	_after(t1 + hold, func():
		var anim: AnimationPlayer = p.get("anim")
		if anim and anim.current_animation == CHOP:
			anim.play(CHOP, 0.05, 1.0)
			anim.seek(0.72)
		p.call("_class_trail", 2.4)
		s.call("cut", s.call("_chest") + s.call("_fwd") * 0.6, _yaw(), PI * 0.5, 4.2, bright, 3.6, 0.24))
	_after(t1 + hold + 0.16, func():
		var g: Vector3 = s.call("_on_ground", p.position + s.call("_fwd") * 1.4)
		var me: Vector3 = s.call("_on_ground", p.position)
		fissure(me, r * 1.25, col, 4.5 + lv * 0.5)
		slabs(me, r, 9 + 3 * lv, 3.4)
		s.call("pillar", g, r * 0.26, 14.0, col, 0.95)
		s.call("pillar", g, r * 0.10, 18.0, bright, 0.9, 0.2)
		s.call("boom", g + Vector3(0, 0.8, 0), r * 0.5, col, 0.38)
		for k in 3:
			_after(0.09 * k, func(): s.get("fx").call("ring", me + Vector3(0, 0.25, 0), bright if k == 1 else col, r * (0.8 + 0.3 * k), 0.55))
		s.call("dust", me, r * 0.8, Color(0.35, 0.30, 0.34, 0.6), 1.5, 40)
		_star(me, r * 1.2, col, 6 + lv)
		var b := 4 + 2 * lv
		for k in b:
			_after(0.05 + 0.03 * k, func():
				var a := k * TAU / b
				s.call("bolt", s.call("_on_ground", me + Vector3(sin(a), 0, cos(a)) * r * 0.9), col, 12.0, 0.3))
		s.call("_flash", g + Vector3(0, 3, 0), bright, 14.0, r * 3.0, 0.5)
		main.call("shake", 1.0)
		main.call("hit_stop", 0.12)
		hit.call(2.0))
	_safe(t1 + hold + 0.5)
	return t1 + hold + 0.65

func sword_tip() -> Vector3:
	var w: Node3D = p.call("_find_weapon")
	if w:
		return w.global_transform * (p.get("_weapon_tip") as Vector3)
	return p.position + Vector3(0, 3.0, 0)

## Bekukan ayunan di puncaknya, dan panjangkan bilah dengan cahaya yang ikut menghujam.
func _raise(dur: float, col: Color, bright: Color, r: float) -> void:
	s.call("_pose", [CHOP], 1.5)
	var v: Node3D = Vroid.of(p.get("model"))
	if v:
		s.call("_add", Node3D.new(), dur + 0.06, func(_n, k, _d):
			var t: float = k * (dur + 0.06)
			if is_instance_valid(v):
				v.set("lift", 0.0 if k > 0.985 else smoothstep(0.0, 0.26, t) * (1.0 - smoothstep(dur - 0.25, dur - 0.15, t))))
	_after(RAISE_AT / 1.5, func():
		var anim: AnimationPlayer = p.get("anim")
		if anim and anim.current_animation == CHOP:
			anim.pause())
	for q in [[0.42, col, 0.8], [0.17, bright, 0.15]]:
		var cm := CylinderMesh.new()
		cm.top_radius = float(q[0]) * 0.35
		cm.bottom_radius = q[0]
		cm.height = 1.0
		cm.cap_top = false
		cm.cap_bottom = false
		cm.radial_segments = 14
		var mat: ShaderMaterial = s.call("_mat", "pillar", q[1], {"rough": q[2], "speed": 2.0})
		var mi: MeshInstance3D = s.call("_mi", cm, mat)
		s.call("_add", mi, dur, func(nd, k, _d):
			var w: Node3D = p.call("_find_weapon")
			var tip := sword_tip()
			var o: Vector3 = w.global_position if w else s.call("_chest")
			var d := (tip - o).normalized() if tip.distance_to(o) > 0.05 else Vector3.UP
			var h: float = lerpf(0.4, r * 0.85, smoothstep(0.15, 0.75, k))
			var side := d.cross(Vector3(0.3, 0.1, 1.0)).normalized()
			(nd as Node3D).transform = Transform3D(Basis(side, d * h, side.cross(d)), o + d * (0.5 + h * 0.5))
			mat.set_shader_parameter("a", smoothstep(0.0, 0.2, k) * (1.0 - smoothstep(0.94, 1.0, k))))

const FISSURE := """shader_type spatial; render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform vec4 col : source_color; uniform sampler2D noise : repeat_enable; uniform float a = 1.0; uniform float heat = 1.0; uniform float prog = 1.0; uniform float seed = 0.0;
vec2 h2(vec2 q) { q = vec2(mod(q.x, 11.0), q.y) + seed; return fract(sin(vec2(dot(q, vec2(127.1, 311.7)), dot(q, vec2(269.5, 183.3)))) * 43758.5453); }
void fragment() {
	vec2 q = UV * 2.0 - 1.0;
	vec2 w = q + (vec2(texture(noise, q * 0.9 + seed).r, texture(noise, q * 0.9 + 0.37 + seed).r) - 0.5) * 0.22;
	float r = length(w);
	vec2 g = vec2((atan(w.y, w.x) + 3.14159265) * 1.75070, log(r + 0.10) * 1.5);
	vec2 c = floor(g); vec2 f = g - c; float f1 = 9.0; float f2 = 9.0;
	for (int y = -1; y <= 1; y++) { for (int x = -1; x <= 1; x++) { vec2 o = vec2(float(x), float(y)); float d = length(o + h2(c + o) * 0.9 - f); if (d < f1) { f2 = f1; f1 = d; } else if (d < f2) { f2 = d; } } }
	float e = (f2 - f1) * (r + 0.06);
	float wide = mix(0.075, 0.010, smoothstep(0.0, 0.95, r)) * prog;
	float open = 1.0 - smoothstep(wide * 0.55, wide, e);
	float rim = 1.0 - smoothstep(wide, wide * 3.6 + 0.02, e);
	float on = 1.0 - smoothstep(prog * 0.85, prog, r + (texture(noise, q * 1.7).r - 0.5) * 0.3);
	float lava = smoothstep(0.45, 0.95, texture(noise, q * 2.2 + vec2(TIME * 0.05, seed)).r + heat * 0.35) * heat;
	vec3 inside = mix(vec3(0.012, 0.010, 0.016), mix(col.rgb, vec3(1.0), lava * 0.35) * 2.1, lava);
	ALBEDO = mix(mix(vec3(0.03, 0.026, 0.03), col.rgb * 1.3, heat * 0.5), inside, open);
	ALPHA = a * on * max(open * 0.97, rim * (0.42 + 0.25 * heat));
}"""
static var _fsh: Shader

## Tanah retak: celah gelap menganga, membara dalam warna skill, mendingin, lalu memudar.
func fissure(at: Vector3, r: float, col: Color, dur: float) -> void:
	Snd.play("earth", at, 4.0, 0.05, 0.7)
	if _fsh == null:
		_fsh = Shader.new()
		_fsh.code = FISSURE
	var mat := ShaderMaterial.new()
	mat.shader = _fsh
	mat.set_shader_parameter("col", col)
	mat.set_shader_parameter("noise", s.get("_noise"))
	mat.set_shader_parameter("seed", randf() * 7.0)
	var mi: MeshInstance3D = s.call("_mi", s.call("_drape", at, r), mat)
	mi.position = at
	s.call("_add", mi, dur, func(_n, k, _d):
		var t: float = k * dur
		mat.set_shader_parameter("prog", 1.25 * (1.0 - pow(1.0 - minf(t / 0.32, 1.0), 3.0)))
		mat.set_shader_parameter("heat", 1.0 - smoothstep(0.35, 0.85, k))
		mat.set_shader_parameter("a", 1.0 - smoothstep(0.8, 1.0, k)))

## Lempeng batu terungkit dari tanah mengelilingi pusat.
func slabs(at: Vector3, r: float, n: int, dur: float) -> void:
	var stone := Surf.rock(Color(0.50, 0.46, 0.43), 0.0)
	for i in n:
		var a := i * TAU / n + randf_range(-0.2, 0.2)
		var d := r * randf_range(0.45, 0.95)
		var g: Vector3 = s.call("_on_ground", at + Vector3(sin(a) * d, 0, cos(a) * d))
		var size := randf_range(0.7, 1.35)
		var mi: MeshInstance3D = s.call("_mi", _slab(i % 4), stone)
		mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON
		var turn := Basis(Vector3.UP, a) * Basis(Vector3(1, 0, 0), -randf_range(0.5, 1.0)) * Basis(Vector3.UP, randf() * TAU) * Basis().scaled(Vector3.ONE * size)
		var wait := 0.14 * d / r
		s.call("_add", mi, dur, func(nd, k, _d):
			var t: float = k * dur - wait
			var up := clampf(t / 0.12, 0.0, 1.0)
			up = up + sin(minf(up, 1.0) * PI) * 0.35 - 1.3 * smoothstep(dur - 0.9, dur - 0.15, t)
			(nd as Node3D).transform = Transform3D(turn, g + Vector3(0, (up - 1.0) * size * 1.1 + 0.12 * size, 0)))

static var _slabs := {}
static func _slab(i: int) -> ArrayMesh:
	if _slabs.has(i):
		return _slabs[i]
	var rng := RandomNumberGenerator.new()
	rng.seed = 91 + i
	var top: Array = []
	var bot: Array = []
	for k in 6:
		var a := k * TAU / 6.0 + rng.randf_range(-0.3, 0.3)
		var q := rng.randf_range(0.65, 1.05)
		top.append(Vector3(sin(a) * q, 0.20 + rng.randf_range(-0.05, 0.07), cos(a) * q))
		bot.append(Vector3(sin(a) * q * 0.72, -0.34 + rng.randf_range(-0.12, 0.1), cos(a) * q * 0.72))
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var tri := func(x: Vector3, y: Vector3, z: Vector3):
		var nn := (z - x).cross(y - x).normalized()
		for v in [x, y, z]:
			st.set_normal(nn)
			st.set_color(Color.WHITE)
			st.set_uv(Vector2(v.x, v.z))
			st.add_vertex(v)
	for k in 6:
		var j := (k + 1) % 6
		tri.call(Vector3(0, 0.24, 0), top[j], top[k])
		tri.call(top[k], top[j], bot[k])
		tri.call(top[j], bot[j], bot[k])
	_slabs[i] = st.commit()
	return _slabs[i]
