extends RefCounted
## Tata letak labirin (dungeon) tiap lantai: maze tanpa jalan pintas, pos-pos monster di sepanjang jalan utama dari level
## terendah sampai tertinggi di lantai itu, dua pos dijaga mini boss pemegang kunci, dan ruang boss di ujung paling akhir
## di balik pintu besar. Bentuk maze tetap per labirin (peta ikut cocok); mini boss diundi tiap kali masuk.

const Areas = preload("res://scripts/areas.gd")
const Floors = preload("res://scripts/floors.gd")
const Surf = preload("res://scripts/surf.gd")
const Monument = preload("res://scripts/monument.gd")

const N := 10                          # petak per sisi
const SIZE := 260.0
const CS := SIZE / N
const HALL := Rect2i(0, 0, 4, 3)       # ruang boss: pojok barat laut, terjauh dari pintu masuk
const ENTRY := Vector2i(9, 8)          # pintu masuk di sisi timur
const WANT := 42                       # panjang jalan utama yang dicari (petak)
const POSTS := 9
const MINI := [4, 8]                   # pos yang dijaga mini boss (pos terakhir tepat sebelum pintu)
const KEYS := 2
const SEED := {"DUNGEON": 7171, "LABYRINTH2": 2417, "LABYRINTH3": 3391, "LABYRINTH4": 4177, "LABYRINTH5": 5815, "LABYRINTH6": 6907}
const DIRS := [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]
const GUARD := {"chief": "kobold", "taurus_king": "taurus", "nerius": "golem", "thalassa": "sahagin", "malvegar": "arwah", "kala": "wayang"}

static var _cache := {}

static func edge(a: Vector2i, b: Vector2i) -> String:
	var p := a if (a.x < b.x or (a.x == b.x and a.y < b.y)) else b
	var q := b if p == a else a
	return "%d,%d-%d,%d" % [p.x, p.y, q.x, q.y]

## Tengah petak (x, z) dalam meter.
static func center(c: Vector2i) -> Vector2:
	return Vector2(-SIZE * 0.5 + (c.x + 0.5) * CS, -SIZE * 0.5 + (c.y + 0.5) * CS)

static func hall_rect() -> Rect2:
	return Rect2(-SIZE * 0.5 + HALL.position.x * CS, -SIZE * 0.5 + HALL.position.y * CS, HALL.size.x * CS, HALL.size.y * CS)

## {open, path, door (petak depan pintu), hall (petak ruang boss di balik pintu), posts, sides}
static func layout(id: String) -> Dictionary:
	if _cache.has(id):
		return _cache[id]
	var best := {}
	var score := 1 << 30
	for t in 120:
		var l := _try(int(SEED.get(id, 7171)) + t * 37)
		var s := absi((l["path"] as Array).size() - WANT)
		if s < score:
			score = s
			best = l
		if s == 0:
			break
	# pos di jalan utama: mulai petak ke-3, berakhir dua petak sebelum pintu
	var path: Array = best["path"]
	var posts := []
	for i in POSTS:
		posts.append(path[int(round(lerpf(3.0, path.size() - 3.0, i / float(POSTS - 1))))])
	best["posts"] = posts
	# pos tambahan di jalan buntu terpanjang
	var dist: Dictionary = best["off"]
	var ends: Array = dist.keys()
	ends.sort_custom(func(a: Vector2i, b: Vector2i) -> bool: return int(dist[a]) > int(dist[b]) if dist[a] != dist[b] else (a.x * 100 + a.y) < (b.x * 100 + b.y))
	var sides := []
	for c in ends:
		var near := false
		for o in sides + posts + [best["door"], ENTRY]:
			if absi(c.x - o.x) + absi(c.y - o.y) < 3:
				near = true
		if not near and int(dist[c]) >= 2 and sides.size() < 3:
			sides.append(c)
	best["sides"] = sides
	_cache[id] = best
	return best

static func _try(sd: int) -> Dictionary:
	var r := RandomNumberGenerator.new()
	r.seed = sd
	var open := {}
	var from := {ENTRY: ENTRY}
	var depth := {ENTRY: 0}
	var stack := [ENTRY]
	while not stack.is_empty():
		var cur: Vector2i = stack[-1]
		var opts := []
		for d in DIRS:
			var nb: Vector2i = cur + d
			if nb.x >= 0 and nb.y >= 0 and nb.x < N and nb.y < N and not from.has(nb) and not HALL.has_point(nb):
				opts.append(nb)
		if opts.is_empty():
			stack.pop_back()
			continue
		var nxt: Vector2i = opts[r.randi() % opts.size()]
		open[edge(cur, nxt)] = true
		from[nxt] = cur
		depth[nxt] = int(depth[cur]) + 1
		stack.append(nxt)
	# pintu ruang boss: petak di tepi ruang yang paling jauh dari pintu masuk
	var door := ENTRY
	var hall := Vector2i.ZERO
	for y in HALL.size.y:
		var c := Vector2i(HALL.end.x, y)
		if int(depth[c]) > int(depth[door]):
			door = c
			hall = c - Vector2i(1, 0)
	for x in HALL.size.x:
		var c := Vector2i(x, HALL.end.y)
		if int(depth[c]) > int(depth[door]):
			door = c
			hall = c - Vector2i(0, 1)
	var path := [door]
	while path[0] != ENTRY:
		path.push_front(from[path[0]])
	# jarak tiap petak samping dari jalan utama
	var off := {}
	for c in from:
		var k := 0
		var q: Vector2i = c
		while not q in path:
			q = from[q]
			k += 1
		if k > 0:
			off[c] = k
	for y in HALL.size.y:
		for x in HALL.size.x:
			var c := Vector2i(x, y)
			if x < HALL.size.x - 1:
				open[edge(c, c + Vector2i(1, 0))] = true
			if y < HALL.size.y - 1:
				open[edge(c, c + Vector2i(0, 1))] = true
	open[edge(door, hall)] = true
	return {"open": open, "path": path, "door": door, "hall": hall, "off": off}

# ---------------------------------------------------------------- isi monster

## Jenis monster lantai ini beserta level lapangannya, urut dari yang terendah: [[mob, level], ...]
static func natives(id: String) -> Array:
	var out := []
	var f := Floors.floor_of(id)
	for a in Areas.AREAS:
		if Floors.floor_of(a) != f or a != id and Areas.AREAS[a]["biome"] == "dungeon":
			continue
		var lv: Array = Areas.AREAS[a]["lv"]
		for z in Areas.AREAS[a]["zones"]:
			out.append([str(z[3]), int(round(lerpf(float(lv[0]), float(lv[1]), float(z[4]))))])
	out.sort_custom(func(p: Array, q: Array) -> bool: return int(p[1]) < int(q[1]))
	return out

## Level pos ke-i: dari level terendah di lantai ini sampai level tertinggi labirin.
static func post_level(id: String, i: int) -> int:
	var lo := int(natives(id)[0][1])
	return int(round(lerpf(lo, float(Areas.AREAS[id]["lv"][1]), i / float(POSTS - 1))))

## Dua jenis monster yang levelnya paling dekat dengan `level`.
static func _pick(id: String, level: int) -> Array:
	var l := natives(id)
	l.sort_custom(func(p: Array, q: Array) -> bool: return absi(int(p[1]) - level) < absi(int(q[1]) - level))
	var out := []
	for e in l:
		if not e[0] in out:
			out.append(e[0])
		if out.size() == 2:
			break
	return out

## Isi labirin untuk satu kunjungan. `w` = world; tiap entri membawa nomor tetap "sid" supaya yang sudah kalah tidak muncul lagi.
static func fill(w: Node3D, id: String, run_seed: int, quality: int) -> void:
	var l := layout(id)
	var r := RandomNumberGenerator.new()
	r.seed = run_seed
	var ar: Dictionary = Areas.AREAS[id]
	var hi := int(ar["lv"][1])
	var spawns: Array = w.get("spawn_points")
	var bosses: Array = w.get("boss_points")
	var minis := []
	var last := []
	for b in ar["bosses"]:
		if int(b[4]) == 2:
			last = b
		else:
			minis.append(b)
	while minis.size() > KEYS:
		minis.remove_at(r.randi() % minis.size())
	var elite: float = {2: 0.10, 3: 0.14, 4: 0.16, 5: 0.18, 6: 0.20}.get(Floors.floor_of(id), 0.05)
	var pack := func(c: Vector2i, mobs: Array, level: int, n: int, nm: String, far: float) -> void:
		var o := center(c)
		for i in n:
			for t in 14:
				var a := (i + r.randf_range(-0.35, 0.35)) * TAU / n
				var q := o + Vector2.from_angle(a) * r.randf_range(3.0, far)
				if w.call("walkable", q.x, q.y) and not w.call("blocked_by_solid", q, 0.8):
					spawns.append({"mob": mobs[1 if mobs.size() > 1 and i % 3 == 2 else 0], "level": maxi(1, level + r.randi_range(-1, 1)), "pos": Vector3(q.x, w.call("height_at", q.x, q.y), q.y),
						"zone": nm, "elite": r.randf() < elite, "sid": spawns.size()})
					break
	var zones := []
	for i in POSTS:
		var c: Vector2i = l["posts"][i]
		var lv := post_level(id, i)
		var k := MINI.find(i)
		var nm := "Pos %d · Lv %d" % [i + 1, lv]
		if k >= 0 and k < minis.size():
			var b: Array = minis[k]
			var o := center(c)
			var st := Areas.boss_stats(b[1], b[0], lv + 6 if k == 0 else hi, 1, b[5])
			bosses.append({"stats": st, "pos": Vector3(o.x, w.call("height_at", o.x, o.y), o.y), "sid": 1000 + k})
			pack.call(c, [str(b[1])], lv + 1 if k == 0 else hi - 2, [3, 4, 5][quality], nm, 9.0)
			nm = "Pos %d · Mini boss" % (i + 1)
		else:
			pack.call(c, _pick(id, lv), lv, [5, 6, 8][quality], nm, 9.0)
		var p := center(c)
		zones.append([nm, p.x / SIZE + 0.5, p.y / SIZE + 0.5])
	for i in l["sides"].size():
		var lv := post_level(id, 2 + i * 2)
		pack.call(l["sides"][i], _pick(id, lv), lv, [3, 4, 5][quality], "", 8.0)
	# final boss di tengah ruangnya, dikelilingi penjaga
	var hc := hall_rect().get_center()
	bosses.append({"stats": Areas.boss_stats(last[1], last[0], hi + 2, 2, last[5]), "pos": Vector3(hc.x, w.call("height_at", hc.x, hc.y), hc.y), "sid": 1000 + KEYS})
	var g: String = GUARD.get(str(last[1]), str(last[1]))
	var n: int = [6, 8, 10][quality]
	for i in n:
		var q := hc + Vector2.from_angle(i * TAU / n) * r.randf_range(10.0, 17.0)
		spawns.append({"mob": g, "level": hi, "pos": Vector3(q.x, w.call("height_at", q.x, q.y), q.y), "zone": "", "elite": false, "sid": spawns.size()})
	zones.append(["Ruang Boss", hc.x / SIZE + 0.5, hc.y / SIZE + 0.5])
	(w.get("area") as Dictionary)["zones"] = zones

# ---------------------------------------------------------------- pintu besar ruang boss

const GAP := 11.0          # lebar bukaan
const TALL := 9.0

## Letak pintu: {"p" tengah, "n" arah masuk ruang boss, "a" arah sepanjang dinding, "front" titik berdiri di depan pintu}
static func door_at(id: String) -> Dictionary:
	var l := layout(id)
	var a := center(l["door"])
	var b := center(l["hall"])
	var n := (b - a).normalized()
	return {"p": (a + b) * 0.5, "n": n, "a": Vector2(-n.y, n.x), "front": a + n * 7.0}

## Dinding di kiri dan kanan bukaan pintu (Rect2 x, z).
static func jambs(id: String, th: float) -> Array:
	var d := door_at(id)
	var out := []
	for s in [-1.0, 1.0]:
		var c: Vector2 = d["p"] + d["a"] * s * (GAP + CS) * 0.25
		var half := Vector2(absf(d["a"].x), absf(d["a"].y)) * ((CS - GAP) * 0.25 + 0.0) + Vector2(absf(d["n"].x), absf(d["n"].y)) * th * 0.5
		out.append(Rect2(c - half, half * 2.0))
	return out

static func block_rect(id: String) -> Rect2:
	var d := door_at(id)
	var half := Vector2(absf(d["a"].x), absf(d["a"].y)) * GAP * 0.5 + Vector2(absf(d["n"].x), absf(d["n"].y)) * 1.4
	return Rect2(d["p"] - half, half * 2.0)

## Gapura batu, ambang bertulisan cahaya, dan dua daun pintu berlapis logam. Kembaliannya simpul dengan meta "leaves" dan "locks".
static func build_door(w: Node3D, id: String, col: Color, opened: bool) -> Node3D:
	var d := door_at(id)
	var root := Node3D.new()
	root.name = "BossDoor"
	root.set_meta("solid", true)       # daun pintu bergerak: jangan dijadikan rintangan tetap
	root.position = Vector3(d["p"].x, w.call("height_at", d["p"].x, d["p"].y), d["p"].y)
	root.rotation.y = atan2(d["n"].x, d["n"].y)      # +Z = ke dalam ruang boss
	w.add_child(root)
	var stone := Surf.mat("ashlar", Color(0.62, 0.58, 0.54))
	var dark := Surf.mat("ashlar", Color(0.36, 0.33, 0.33))
	var iron := Monument.metal(Color(0.24, 0.24, 0.28))
	var gold := Monument.metal(Color(0.86, 0.66, 0.30))
	var lit := Monument.glow(col, 2.2)
	var box := func(p: Node3D, at: Vector3, sz: Vector3, m: Material, rot := Vector3.ZERO) -> MeshInstance3D:
		var b := BoxMesh.new()
		b.size = sz
		b.material = m
		var mi := MeshInstance3D.new()
		mi.mesh = b
		mi.position = at
		mi.rotation = rot
		p.add_child(mi)
		return mi
	for s in [-1.0, 1.0]:
		w.call("add_solid", [(d["p"] as Vector2) + (d["a"] as Vector2) * s * (GAP * 0.5 + 1.2), 2.0])
		box.call(root, Vector3(s * (GAP * 0.5 + 0.9), TALL * 0.5 + 0.6, 0), Vector3(2.0, TALL + 1.2, 3.4), stone)
		box.call(root, Vector3(s * (GAP * 0.5 + 0.9), 0.5, 0), Vector3(2.7, 1.0, 4.1), dark)
		box.call(root, Vector3(s * (GAP * 0.5 + 0.9), TALL - 0.6, 0), Vector3(2.5, 0.7, 3.9), dark)
		for z in [-1.74, 1.74]:
			box.call(root, Vector3(s * (GAP * 0.5 + 0.9), 4.6, z), Vector3(0.22, 5.2, 0.08), lit)
			box.call(root, Vector3(s * (GAP * 0.5 + 0.9), 4.6, z), Vector3(0.9, 0.9, 0.06), gold, Vector3(0, 0, PI * 0.25))
	box.call(root, Vector3(0, TALL + 0.9, 0), Vector3(GAP + 4.4, 2.0, 3.6), stone)
	box.call(root, Vector3(0, TALL + 2.15, 0), Vector3(GAP + 5.4, 0.5, 4.2), dark)
	for i in 5:            # mahkota bertingkat di atas ambang
		box.call(root, Vector3(0, TALL + 2.7 + i * 0.62, 0), Vector3(GAP - 0.8 - i * 2.1, 0.64, 2.9 - i * 0.35), stone if i % 2 == 0 else dark)
	for z in [-1.86, 1.86]:
		box.call(root, Vector3(0, TALL + 0.9, z), Vector3(GAP - 1.0, 0.16, 0.06), lit)
		for i in 7:
			box.call(root, Vector3((i - 3) * 1.4, TALL + 1.4, z), Vector3(0.34, 0.34, 0.06), lit, Vector3(0, 0, PI * 0.25))
	# daun pintu: berengsel di tepi, bilah kayu besi dengan paku dan dua lubang kunci
	var leaves := []
	var locks := []
	var hw := GAP * 0.5
	var wood := Surf.mat("woodv", Color(0.30, 0.20, 0.15))
	for s in [-1.0, 1.0]:
		var hinge := Node3D.new()
		hinge.position = Vector3(s * hw, 0, 0)
		root.add_child(hinge)
		var o: float = -s * hw * 0.5
		box.call(hinge, Vector3(o, TALL * 0.5, 0), Vector3(hw - 0.06, TALL - 0.05, 0.50), wood)
		for y in [0.45, 3.0, 5.9, TALL - 0.45]:
			box.call(hinge, Vector3(o, y, 0), Vector3(hw - 0.02, 0.55, 0.66), iron)
			for k in 5:
				for z in [-0.35, 0.35]:
					box.call(hinge, Vector3(o + (k - 2) * 1.0, y, z), Vector3(0.18, 0.18, 0.10), gold, Vector3(0, 0, PI * 0.25))
		for e in [-1.0, 1.0]:
			box.call(hinge, Vector3(o + e * (hw * 0.5 - 0.22), TALL * 0.5, 0), Vector3(0.42, TALL - 0.05, 0.64), iron)
		for z in [-1.0, 1.0]:
			# piringan kunci: menyala merah saat terkunci
			var disc := CylinderMesh.new()
			disc.top_radius = 0.95
			disc.bottom_radius = 1.05
			disc.height = 0.16
			disc.radial_segments = 24
			disc.material = gold
			var dm := MeshInstance3D.new()
			dm.mesh = disc
			dm.position = Vector3(-s * (hw - 1.35), 4.45, z * 0.40)
			dm.rotation.x = PI * 0.5
			hinge.add_child(dm)
			var hole: MeshInstance3D = box.call(hinge, Vector3(-s * (hw - 1.35), 4.30, z * 0.50), Vector3(0.22, 0.70, 0.08), Monument.glow(Color(1.0, 0.22, 0.14), 2.4))
			var ho2: MeshInstance3D = box.call(hinge, Vector3(-s * (hw - 1.35), 4.72, z * 0.50), Vector3(0.42, 0.42, 0.08), Monument.glow(Color(1.0, 0.22, 0.14), 2.4), Vector3(0, 0, PI * 0.25))
			locks.append(hole)
			locks.append(ho2)
		hinge.set_meta("s", s)
		leaves.append(hinge)
	var lamp := OmniLight3D.new()
	lamp.light_color = col
	lamp.light_energy = 2.6
	lamp.omni_range = 17.0
	lamp.position = Vector3(0, 6.0, -5.0)
	root.add_child(lamp)
	root.set_meta("leaves", leaves)
	root.set_meta("locks", locks)
	if opened:
		swing(root, true)
	return root

## Buka kedua daun ke dalam ruang boss.
static func swing(root: Node3D, now := false) -> void:
	for m in root.get_meta("locks"):
		(m as MeshInstance3D).mesh.surface_set_material(0, Monument.glow(Color(0.35, 1.0, 0.55), 2.4))
	for h in root.get_meta("leaves"):
		var to := float((h as Node3D).get_meta("s")) * 1.75
		if now:
			(h as Node3D).rotation.y = to
		else:
			var tw := (h as Node3D).create_tween()
			tw.tween_interval(0.7)
			tw.tween_property(h, "rotation:y", to, 2.4).set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_IN_OUT)
