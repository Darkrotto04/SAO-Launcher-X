extends Node3D
## Kamera orang ketiga: orbit (geser layar), zoom (cubit), mengikuti pemain dengan halus,
## tidak menembus tanah, getar layar saat kena / skill.

var yaw := 0.0
var pitch := 0.42
var dist := 9.0           # jarak yang diminta
var _d := 9.0             # jarak yang dihaluskan
var focus := Vector3.ZERO
var cam: Camera3D
var _shake := 0.0
## Mundur & naik sedikit saat menunggang (dihaluskan)
var ride := 0.0
var ride_to := 0.0
## Tinggi kepala pemain di atas titik fokus (m): dituju kamera saat zoom dekat.
var head_y := 1.5

## Geseran titik pandang (dua jari searah), kembali sendiri saat pemain berjalan.
var pan := Vector3.ZERO
## Berapa rendah titik pandang turun saat pemain duduk (m).
var low := 0.0
var low_to := 0.0

const MIN_DIST := 0.5     # sedekat wajah: ekspresi terlihat
const MAX_DIST := 28.0

func _ready() -> void:
	cam = Camera3D.new()
	cam.fov = 62.0
	cam.near = 0.08
	cam.far = 700.0
	cam.current = true
	add_child(cam)

func snap(target: Vector3, face_yaw: float) -> void:
	# kamera di belakang pemain (pemain menghadap +Z lokal → kamera di -arah hadap)
	yaw = face_yaw + PI
	focus = target
	_d = dist
	pan = Vector3.ZERO
	_place(null)

func orbit(dx: float, dy: float) -> void:
	yaw -= dx * 0.006
	pitch = clampf(pitch + dy * 0.004, -0.45, 1.25)

## Geser kamera ikut arah jari: d = pergeseran di layar (px), h = tinggi layar (px).
func slide(d: Vector2, h: float) -> void:
	var m := 2.0 * tan(deg_to_rad(cam.fov) * 0.5) * maxf(_d, 1.2) / maxf(h, 1.0)
	var right := Vector3(cos(yaw), 0, -sin(yaw))
	pan += (right * d.x - Vector3.UP * d.y) * m
	var side := Vector2(pan.x, pan.z).limit_length(5.0)
	pan = Vector3(side.x, clampf(pan.y, -1.6, 5.0), side.y)

func unpan(delta: float) -> void:
	pan = pan.lerp(Vector3.ZERO, clampf(delta * 3.0, 0.0, 1.0))

func zoom(factor: float) -> void:
	dist = clampf(dist / factor, MIN_DIST, MAX_DIST)

func shake(a: float) -> void:
	_shake = maxf(_shake, a)

func update(delta: float, target: Vector3, world: Node3D) -> void:
	ride = lerpf(ride, ride_to, clampf(delta * 2.5, 0.0, 1.0))
	focus = focus.lerp(target, clampf(delta * 9.0, 0.0, 1.0))
	_d = lerpf(_d, dist, clampf(delta * 14.0, 0.0, 1.0))
	low = lerpf(low, low_to, clampf(delta * 5.0, 0.0, 1.0))
	_shake = maxf(_shake - delta * 1.8, 0.0)
	_place(world)

func _place(world: Node3D) -> void:
	# makin dekat makin mengarah ke wajah, dan jarak tambahan saat menunggang menghilang
	var face := 1.0 - smoothstep(1.6, 5.0, _d)
	var far := ride * (1.0 - face)
	var look := focus + Vector3(0, lerpf(1.4 + ride * 0.45 - low, head_y, face), 0) + pan
	if world and pan.y < 0.0:
		look.y = maxf(look.y, float(world.call("height_at", look.x, look.z)) + 0.12)
	var off := Vector3(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch)) * (_d + far)
	var p := look + off
	if world:
		# jangan masuk ke dalam rumah: berhenti di depan dinding
		p = look.lerp(p, _wall_t(world, look, p))
		if world.has_method("cam_free") and not world.call("cam_free", p):
			var lo := 0.0
			var hi := 1.0
			for i in 9:
				var md := (lo + hi) * 0.5
				if world.call("cam_free", look.lerp(p, md)):
					lo = md
				else:
					hi = md
			p = look.lerp(p, lo)
		# jangan masuk ke dalam bukit: periksa beberapa titik di sepanjang garis pandang
		for k in 4:
			var t := 0.25 + k * 0.25
			var q := look.lerp(p, t)
			var g: float = world.call("height_at", q.x, q.z)
			var gap := lerpf(0.6, 0.15, face)
			if q.y < g + gap:
				p.y += (g + gap - q.y) / t
	if _shake > 0.0:
		p += Vector3(randf_range(-1, 1), randf_range(-1, 1), randf_range(-1, 1)) * _shake * 0.35
	cam.global_position = p
	if p.distance_to(look) > 0.01:
		cam.look_at(look, Vector3.UP)

var _houses: Array = []
var _houses_n := -1
var _houses_of := 0
var _open := 1.0

## Bagian garis pandang (0-1) yang bebas dari bangunan (lingkaran rintangan besar, tinggi 9 m).
func _wall_t(world: Node, a: Vector3, b: Vector3) -> float:
	var list: Array = world.get("solid_circles")
	if list.size() != _houses_n or world.get_instance_id() != _houses_of:
		_houses_n = list.size()
		_houses_of = world.get_instance_id()
		_houses = list.filter(func(c): return float(c[1]) >= 2.8 and float(c[1]) <= 9.0)
	var a2 := Vector2(a.x, a.z)
	var d := Vector2(b.x, b.z) - a2
	var dd := d.length_squared()
	var best := 1.0
	if dd > 0.01:
		for c in _houses:
			if (c as Array).size() > 2 and c[2] != null:
				var tb := _box_t(a2, d, c)
				if tb < best and lerpf(a.y, b.y, tb) < float(world.call("height_at", c[0].x, c[0].y)) + 9.0:
					best = tb
				continue
			var o: Vector2 = a2 - (c[0] as Vector2)
			var r: float = float(c[1]) + 0.3
			var cc := o.length_squared() - r * r
			if cc <= 0.0:
				continue   # pemain menempel di bangunan
			var bb := o.dot(d)
			var disc := bb * bb - dd * cc
			if bb >= 0.0 or disc <= 0.0:
				continue
			var t := (-bb - sqrt(disc)) / dd
			if t < best and lerpf(a.y, b.y, t) < float(world.call("height_at", c[0].x, c[0].y)) + 9.0:
				best = t
	# mendekat seketika, menjauh perlahan
	_open = best if best < _open else lerpf(_open, best, 0.08)
	return maxf(_open, 0.12)

## Titik masuk garis a + d*t ke kotak rintangan (1 = tidak kena).
static func _box_t(a: Vector2, d: Vector2, c: Array) -> float:
	var cs := cos(c[3])
	var sn := sin(c[3])
	var v: Vector2 = a - c[0]
	var o := Vector2(v.x * cs - v.y * sn, v.x * sn + v.y * cs)
	var r := Vector2(d.x * cs - d.y * sn, d.x * sn + d.y * cs)
	var hf: Vector2 = c[2] + Vector2(0.35, 0.35)
	if absf(o.x) < hf.x and absf(o.y) < hf.y:
		return 1.0
	var t0 := 0.0
	var t1 := 1.0
	for i in 2:
		if absf(r[i]) < 0.0001:
			if absf(o[i]) > hf[i]:
				return 1.0
			continue
		var x0 := (-hf[i] - o[i]) / r[i]
		var x1 := (hf[i] - o[i]) / r[i]
		t0 = maxf(t0, minf(x0, x1))
		t1 = minf(t1, maxf(x0, x1))
	return t0 if t0 < t1 else 1.0

## Arah depan kamera di bidang datar, untuk gerak relatif kamera.
func move_yaw() -> float:
	return yaw
