extends Node3D
## Efek visual ringan: angka damage, tebasan, percikan, proyektil, lingkaran telegraf, aura level up.
## Semua efek berumur pendek dan dibebaskan sendiri; jumlahnya dibatasi agar ringan di ponsel.

const MAX_LABELS := 40

var _labels: Array = []
var _shots: Array = []      # {node, from, to, t, dur, arc, cb}
var _timed: Array = []      # {node, t, dur, kind, data}
var _mat_cache := {}

func _unlit(col: Color, add := true) -> StandardMaterial3D:
	var key := str(col) + str(add)
	if _mat_cache.has(key):
		return _mat_cache[key]
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.albedo_color = col
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	if add:
		m.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	_mat_cache[key] = m
	return m

## Angka damage melayang. kind: 0 = ke monster, 1 = crit, 2 = ke pemain, 3 = heal, 4 = teks info.
func number(pos: Vector3, text: String, kind := 0) -> void:
	if _labels.size() >= MAX_LABELS:
		var old: Dictionary = _labels.pop_front()
		if is_instance_valid(old["node"]):
			(old["node"] as Node).queue_free()
	var l := Label3D.new()
	l.text = text
	l.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	l.no_depth_test = true
	l.fixed_size = true
	l.pixel_size = 0.0016 if kind != 1 else 0.0022
	l.font_size = 64
	l.outline_size = 14
	l.outline_modulate = Color(0, 0, 0, 0.85)
	match kind:
		1: l.modulate = Color(1.0, 0.82, 0.2)
		2: l.modulate = Color(1.0, 0.35, 0.3)
		3: l.modulate = Color(0.4, 1.0, 0.5)
		4: l.modulate = Color(0.7, 0.9, 1.0)
		_: l.modulate = Color(1, 1, 1)
	l.position = pos + Vector3(randf_range(-0.4, 0.4), 0.0, randf_range(-0.4, 0.4))
	add_child(l)
	_labels.append({"node": l, "t": 0.0, "y": l.position.y})

## Busur tebasan (setengah cincin bercahaya) di depan [pos] menghadap [yaw].
func slash(pos: Vector3, yaw: float, col: Color, radius := 2.0, tilt := 0.0) -> void:
	var tm := TorusMesh.new()
	tm.inner_radius = radius * 0.82
	tm.outer_radius = radius
	tm.rings = 24
	tm.ring_segments = 4
	tm.material = _unlit(Color(col.r, col.g, col.b, 0.9))
	var mi := MeshInstance3D.new()
	mi.mesh = tm
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	mi.position = pos
	mi.rotation = Vector3(tilt, yaw, 0.0)
	mi.scale = Vector3(1.0, 0.15, 1.0)
	add_child(mi)
	_timed.append({"node": mi, "t": 0.0, "dur": 0.22, "kind": "slash"})

## Gelombang lingkaran di tanah (skill area, level up, mendarat).
func ring(pos: Vector3, col: Color, radius: float, dur := 0.45) -> void:
	var tm := TorusMesh.new()
	tm.inner_radius = 0.88
	tm.outer_radius = 1.0
	tm.rings = 32
	tm.ring_segments = 4
	tm.material = _unlit(Color(col.r * 0.8, col.g * 0.8, col.b * 0.8, 0.55))
	var mi := MeshInstance3D.new()
	mi.mesh = tm
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	mi.position = pos + Vector3(0, 0.15, 0)
	mi.scale = Vector3(0.1, 0.1, 0.1)
	add_child(mi)
	_timed.append({"node": mi, "t": 0.0, "dur": dur, "kind": "ring", "r": radius})

## Percikan partikel sekali jalan.
func burst(pos: Vector3, col: Color, amount := 14, speed := 5.0) -> void:
	var p := CPUParticles3D.new()
	p.one_shot = true
	p.emitting = true
	p.amount = amount
	p.lifetime = 0.45
	p.explosiveness = 1.0
	p.direction = Vector3.UP
	p.spread = 180.0
	p.initial_velocity_min = speed * 0.5
	p.initial_velocity_max = speed
	p.gravity = Vector3(0, -9.0, 0)
	p.scale_amount_min = 0.08
	p.scale_amount_max = 0.18
	var qm := SphereMesh.new()
	qm.radius = 0.5
	qm.height = 1.0
	qm.radial_segments = 6
	qm.rings = 3
	qm.material = _unlit(col)
	p.mesh = qm
	p.position = pos
	add_child(p)
	_timed.append({"node": p, "t": 0.0, "dur": 0.8, "kind": "plain"})

## Lingkaran merah peringatan; setelah [dur] detik memanggil [cb].
func telegraph(pos: Vector3, radius: float, dur: float, cb: Callable, foe := false) -> void:
	var cm := CylinderMesh.new()
	cm.top_radius = 1.0
	cm.bottom_radius = 1.0
	cm.height = 0.05
	cm.radial_segments = 32
	cm.material = _unlit(Color(1.0, 0.15, 0.1, 0.35), false)
	var mi := MeshInstance3D.new()
	mi.mesh = cm
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	mi.position = pos + Vector3(0, 0.2, 0)
	mi.scale = Vector3(radius, 1.0, radius)
	add_child(mi)
	var inner := MeshInstance3D.new()
	var cm2 := CylinderMesh.new()
	cm2.top_radius = 1.0
	cm2.bottom_radius = 1.0
	cm2.height = 0.06
	cm2.radial_segments = 32
	cm2.material = _unlit(Color(1.0, 0.3, 0.15, 0.55), false)
	inner.mesh = cm2
	inner.scale = Vector3(0.01, 1.0, 0.01)
	mi.add_child(inner)
	_timed.append({"node": mi, "t": 0.0, "dur": dur, "kind": "tele", "inner": inner, "cb": cb, "r": radius, "foe": foe})

## Proyektil (panah melengkung, bola sihir, cahaya suci, pisau). Memanggil cb saat tiba.
func shot(from: Vector3, to: Vector3, kind: String, cb: Callable) -> void:
	var mi := MeshInstance3D.new()
	var col := Color(1, 1, 1)
	var arc := 0.0
	match kind:
		"arrow":
			var cm := CylinderMesh.new()
			cm.top_radius = 0.03; cm.bottom_radius = 0.03; cm.height = 0.9
			cm.material = _unlit(Color(0.95, 0.9, 0.7), false)
			mi.mesh = cm
			col = Color(1.0, 0.95, 0.7)
			arc = 1.2
		"orb":
			var sm := SphereMesh.new()
			sm.radius = 0.32; sm.height = 0.64
			col = Color(0.5, 0.7, 1.0)
			sm.material = _unlit(col)
			mi.mesh = sm
		"holy":
			var sm2 := SphereMesh.new()
			sm2.radius = 0.28; sm2.height = 0.56
			col = Color(1.0, 0.95, 0.55)
			sm2.material = _unlit(col)
			mi.mesh = sm2
		_:
			var bm := BoxMesh.new()
			bm.size = Vector3(0.08, 0.04, 0.5)
			bm.material = _unlit(Color(0.85, 0.85, 0.9), false)
			mi.mesh = bm
			arc = 0.4
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	mi.position = from
	add_child(mi)
	var trail: CPUParticles3D = null
	if kind == "orb" or kind == "holy":
		trail = CPUParticles3D.new()
		trail.amount = 16
		trail.lifetime = 0.3
		trail.local_coords = false
		trail.gravity = Vector3.ZERO
		trail.initial_velocity_min = 0.0
		trail.initial_velocity_max = 0.3
		trail.scale_amount_min = 0.2
		trail.scale_amount_max = 0.4
		var tq := SphereMesh.new()
		tq.radius = 0.5; tq.height = 1.0; tq.radial_segments = 6; tq.rings = 3
		tq.material = _unlit(Color(col.r, col.g, col.b, 0.5))
		trail.mesh = tq
		mi.add_child(trail)
	var dur: float = clampf(from.distance_to(to) / 28.0, 0.08, 0.7)
	_shots.append({"node": mi, "from": from, "to": to, "t": 0.0, "dur": dur, "arc": arc, "cb": cb, "col": col})

func clear_all() -> void:
	for c in get_children():
		c.queue_free()
	_labels.clear()
	_shots.clear()
	_timed.clear()

## Bila p berada di dalam lingkaran serangan musuh yang hampir meledak: arah keluar terdekat (x, z).
func danger_dir(p: Vector3) -> Vector2:
	for e in _timed:
		if e["kind"] != "tele" or not e.get("foe", false) or not is_instance_valid(e["node"]):
			continue
		var c: Vector3 = (e["node"] as Node3D).position
		var v := Vector2(p.x - c.x, p.z - c.z)
		if v.length() < float(e["r"]) + 0.4 and float(e["dur"]) - float(e["t"]) < 0.75:
			return v.normalized() if v.length() > 0.2 else Vector2(1, 0)
	return Vector2.ZERO

func _process(delta: float) -> void:
	var i := 0
	while i < _labels.size():
		var d: Dictionary = _labels[i]
		var l: Label3D = d["node"]
		d["t"] += delta
		if not is_instance_valid(l) or d["t"] > 0.9:
			if is_instance_valid(l):
				l.queue_free()
			_labels.remove_at(i)
			continue
		var t: float = d["t"]
		l.position.y = d["y"] + t * 2.2 - t * t * 0.8
		l.modulate.a = clampf(1.4 - t * 1.6, 0.0, 1.0)
		i += 1
	i = 0
	while i < _shots.size():
		var s: Dictionary = _shots[i]
		var n: Node3D = s["node"]
		s["t"] += delta
		var k: float = clampf(s["t"] / s["dur"], 0.0, 1.0)
		var from: Vector3 = s["from"]
		var to: Vector3 = s["to"]
		var p := from.lerp(to, k)
		p.y += sin(k * PI) * float(s["arc"])
		if is_instance_valid(n):
			var nxt := from.lerp(to, minf(k + 0.05, 1.0))
			nxt.y += sin(minf(k + 0.05, 1.0) * PI) * float(s["arc"])
			n.position = p
			if Vector2(nxt.x - p.x, nxt.z - p.z).length() > 0.01:
				n.look_at(nxt, Vector3.UP)
				n.rotate_object_local(Vector3.RIGHT, PI * 0.5)
		if k >= 1.0:
			if is_instance_valid(n):
				n.queue_free()
			burst(to, s["col"], 8, 3.0)
			_shots.remove_at(i)
			var cb: Callable = s["cb"]
			if cb.is_valid():
				cb.call()
			continue
		i += 1
	i = 0
	while i < _timed.size():
		var e: Dictionary = _timed[i]
		var n: Node3D = e["node"]
		e["t"] += delta
		var k: float = e["t"] / e["dur"]
		if not is_instance_valid(n):
			_timed.remove_at(i)
			continue
		match e["kind"]:
			"slash":
				n.rotation.y += delta * 9.0
				n.scale = Vector3.ONE * (1.0 + k * 0.4) * Vector3(1.0, 0.15, 1.0)
				_fade(n, 1.0 - k)
			"ring":
				var r: float = e["r"] * (0.1 + 0.9 * sqrt(clampf(k, 0.0, 1.0)))
				n.scale = Vector3(r, 0.4, r)
				_fade(n, 1.0 - k)
			"tele":
				var inner: Node3D = e["inner"]
				var s2: float = clampf(k, 0.01, 1.0)
				inner.scale = Vector3(s2, 1.0, s2)
		if k >= 1.0:
			if e["kind"] == "tele":
				var cb: Callable = e["cb"]
				if cb.is_valid():
					cb.call()
			n.queue_free()
			_timed.remove_at(i)
			continue
		i += 1

func _fade(n: Node3D, a: float) -> void:
	if n is MeshInstance3D:
		var mi := n as MeshInstance3D
		mi.transparency = clampf(1.0 - a, 0.0, 1.0)
