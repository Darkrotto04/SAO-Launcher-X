extends RefCounted
## Penjaga kota dan desa: dua orang berjaga di kiri dan kanan setiap gerbang, ditambah regu patroli yang
## berkeliling lewat jalan kota. Model dimuat satu per satu saat pemain mendekat dan disembunyikan saat jauh.

const Vroid = preload("res://scripts/vroid.gd")
const Chars = preload("res://scripts/chars.gd")
const People = preload("res://scripts/people.gd")

const LOAD_R := 62.0
const HIDE_R := 88.0
const SPEED := 1.55
const GAP := 1.7           # jarak antar anggota regu
const HIDE := ["2H_Sword", "1H_Sword_Offhand", "Badge_Shield", "Round_Shield", "Spike_Shield"]
## Mutu dan warna seragam per kota: [zirah, baju]
const UNIFORM := {"TOWN": ["RARE", "1E3A6B"], "PORT": ["RARE", "00838F"], "SYLVARIA": ["COMMON", "2E5E3A"], "FORTRESS": ["EPIC", "22262E"],
	"URBUS": ["LEGENDARY", "8E1B1B"], "ARCHOS": ["LEGENDARY", "8E1B1B"], "TIDEWATER": ["RARE", "1E3A6B"], "DAHA": ["LEGENDARY", "00695C"],
	"TAMBORA": ["EPIC", "5B1A1A"], "SARANJANA": ["LEGENDARY", "F2E6C0"]}

var t: RefCounted            # town.gd
var w: Node3D
var list: Array = []         # {node, anim, pos, yaw, model, name, post}
var squads: Array = []       # {pts, i, men: [penjaga], trail: [Vector2]}
var _tick := 0.0

func setup(town: RefCounted) -> void:
	t = town
	w = town.get("w")
	var village := str(town.get("id")) not in UNIFORM
	var hub: Vector2 = town.get("hub")
	for g in w.get("gates"):
		var gp := Vector2(g["pos"].x, g["pos"].z)
		var d := hub - gp
		# jalan gerbang selalu lurus: pakai sumbu terdekat
		d = Vector2(signf(d.x), 0) if absf(d.x) > absf(d.y) * 1.2 and absf(gp.x) > float(town.get("W")) * 0.5 - 40.0 else Vector2(0, signf(d.y))
		var side := Vector2(-d.y, d.x)
		for s in [-1.0, 1.0]:
			var p := _spot(gp + d * 8.5, side * s)
			if p != Vector2.INF:
				_add(p, atan2(-d.x, -d.y), true)
	for k in (1 if village else 2):
		var loop := _loop(k)
		if loop.size() < 8:
			continue
		var men := []
		for m in 2:
			men.append(_add(loop[0], 0.0, false))
		squads.append({"pts": loop, "i": 1, "men": men, "trail": [loop[0]], "wait": 0.0})

## Titik jaga terdekat di samping jalan yang bebas halangan.
func _spot(c: Vector2, side: Vector2) -> Vector2:
	for k in 9:
		var p := c + side * (4.6 + k * 0.7)
		if w.call("in_water", p.x, p.y) or w.call("blocked_by_solid", p, 0.7) or not w.call("walkable", p.x, p.y):
			continue
		if absf(float(w.call("height_at", p.x, p.y)) - float(w.call("height_at", c.x, c.y))) > 1.2:
			continue
		return p
	return Vector2.INF

func _add(p: Vector2, yaw: float, post: bool) -> Dictionary:
	var n := Node3D.new()
	n.position = Vector3(p.x, w.call("height_at", p.x, p.y), p.y)
	n.rotation.y = yaw
	w.add_child(n)
	var e := {"node": n, "anim": null, "ready": false, "post": post, "moving": false}
	if post:
		w.call("add_solid", [p, 0.55], false)
	list.append(e)
	return e

## Rute patroli tertutup lewat graf jalan: beberapa titik mengelilingi alun-alun, dihubungkan dengan BFS.
func _loop(k: int) -> Array:
	var pts: Array = t.get("graph_pts")
	var adj: Array = t.get("graph_adj")
	var hub: Vector2 = t.get("hub")
	if pts.size() < 12:
		return []
	var far := 46.0 + k * 38.0
	var stops := []
	for i in 6:
		var want := hub + Vector2.from_angle(i * TAU / 6.0 + k * 0.5) * far
		var best := -1
		var bd := INF
		for j in pts.size():
			var d := (pts[j] as Vector2).distance_to(want)
			if d < bd and not (adj[j] as Array).is_empty():
				bd = d
				best = j
		if best >= 0 and not best in stops:
			stops.append(best)
	var out := []
	for i in stops.size():
		var seg := _bfs(adj, int(stops[i]), int(stops[(i + 1) % stops.size()]))
		for q in range(1, seg.size()):
			out.append(pts[int(seg[q])])
	return out

func _bfs(adj: Array, a: int, b: int) -> Array:
	var prev := {a: -1}
	var q := [a]
	var h := 0
	while h < q.size():
		var c: int = q[h]
		h += 1
		if c == b:
			break
		for n in adj[c]:
			if not prev.has(int(n)):
				prev[int(n)] = c
				q.append(int(n))
	if not prev.has(b):
		return []
	var out := [b]
	while int(prev[out[0]]) >= 0:
		out.push_front(int(prev[out[0]]))
	return out

func _load(e: Dictionary, i: int) -> void:
	e["ready"] = true
	var u: Array = UNIFORM.get(str(t.get("id")), ["COMMON", "6B5A44"])
	var lk: Dictionary = People.look_for("%s penjaga %d" % [t.get("id"), i], {"gender": "MALE" if i % 4 != 3 else "FEMALE", "outfit": u[1], "body": "MUSCULAR" if i % 4 != 3 else "IDEAL", "tall": 1.05, "expression": "NEUTRAL", "eyeStyle": "SHARP"})
	if lk["gender"] == "FEMALE":
		lk["beard"] = "NONE"
	elif str(lk.get("style", "")) in ["TWIN_TAILS", "LONG", "PONYTAIL", "SHOULDER"]:
		lk["style"] = "SHORT"
	var hide: Array = HIDE.duplicate()
	if not e["post"]:
		hide.append("Rectangle_Shield")
	var d: Dictionary = Vroid.build({"model": "Knight", "hide": hide}, "KNIGHT", lk, 1.85)
	if d["root"] == null:
		return
	(e["node"] as Node3D).add_child(d["root"])
	e["anim"] = d["anim"]
	var vr = Vroid.of(d["root"])
	if vr:
		vr.set("npc", true)
		var gl := {"ARMOR": u[0], "BOOTS": u[0], "GLOVES": u[0]}
		if str(t.get("id")) in UNIFORM:
			gl["HEAD"] = u[0]
		vr.call("set_gear", gl, [], "KNIGHT")
	Chars.play_any(d["anim"], ["Idle", "Idle_B"])

func update(delta: float, player: Vector3) -> void:
	_tick -= delta
	if _tick <= 0.0:
		_tick = 0.35
		var loaded := false
		for i in list.size():
			var e: Dictionary = list[i]
			var n: Node3D = e["node"]
			var d := n.position.distance_to(player)
			if not e["ready"] and d < LOAD_R and not loaded:
				loaded = true
				_load(e, i)
			n.visible = d < HIDE_R
	for s in squads:
		_walk(s, delta, player)

func _walk(s: Dictionary, delta: float, player: Vector3) -> void:
	var men: Array = s["men"]
	var lead: Node3D = men[0]["node"]
	var pts: Array = s["pts"]
	var here := Vector2(lead.position.x, lead.position.z)
	var to: Vector2 = pts[int(s["i"])]
	if here.distance_to(to) < 0.4:
		s["i"] = (int(s["i"]) + 1) % pts.size()
		to = pts[int(s["i"])]
	var dir := (to - here).normalized()
	var ahead := Vector2(player.x, player.z) - here
	var go := not (ahead.length() < 1.6 and ahead.dot(dir) > 0.0)
	if go:
		_step(men[0], here + dir * SPEED * delta, dir, delta)
		var trail: Array = s["trail"]
		if (trail[0] as Vector2).distance_to(here) > 0.4:
			trail.push_front(here)
			if trail.size() > 24:
				trail.pop_back()
	for m in range(1, men.size()):
		var n: Node3D = men[m]["node"]
		var q := Vector2(n.position.x, n.position.z)
		var tr: Array = s["trail"]
		var tg: Vector2 = tr[mini(int(GAP * m / 0.4), tr.size() - 1)]
		if go and q.distance_to(tg) > 0.15:
			_step(men[m], q.move_toward(tg, SPEED * 1.25 * delta), (tg - q).normalized(), delta)
	for m in men:
		if m["moving"] != go and m["anim"] != null:
			m["moving"] = go
			Chars.play_any(m["anim"], ["Walking_A", "Walking_B"] if go else ["Idle"], 0.25)

func _step(e: Dictionary, p: Vector2, dir: Vector2, delta: float) -> void:
	var n: Node3D = e["node"]
	n.position = Vector3(p.x, lerpf(n.position.y, w.call("height_at", p.x, p.y), clampf(delta * 10.0, 0.0, 1.0)), p.y)
	n.rotation.y = lerp_angle(n.rotation.y, atan2(dir.x, dir.y), clampf(delta * 6.0, 0.0, 1.0))
