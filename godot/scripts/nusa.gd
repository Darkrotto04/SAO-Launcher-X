extends RefCounted
## Bangunan bergaya Nusantara kuno, dipakai bersama oleh kota (town2.gd) dan bioma (biomes.gd):
## candi, stupa, gapura belah, pendopo joglo, rumah limasan, uma lengge, beringin, umbul-umbul, keris raksasa.
## `t` = pembantu kota (town.gd) yang membuat kotak/tabung ter-batch.

const Surf = preload("res://scripts/surf.gd")
const Trees = preload("res://scripts/trees.gd")

const ANDESITE := Color(0.46, 0.45, 0.45)
const TERRA := Color(0.62, 0.30, 0.20)
const TEAK := Color(0.40, 0.26, 0.16)
const THATCH := Color(0.62, 0.50, 0.32)
const GOLD := Color(0.95, 0.76, 0.30)
const BRICK := Color(0.66, 0.34, 0.24)

static var _fr := {}

static func _solid(t: RefCounted, x: float, z: float, half: Vector2, rot: float) -> void:
	(t.get("w") as Node3D).call("add_solid", [Vector2(x, z), half.length(), half, rot])

## Limas terpancung bersisi rata: alas (w, d), puncak = bagian (tx, tz) dari alas.
static func frust(t: RefCounted, at: Vector3, b: Basis, size: Vector3, tx: float, tz: float, c: Color, kind: String) -> void:
	var shape := "%.2f_%.2f" % [tx, tz]
	if not _fr.has(shape):
		var st := SurfaceTool.new()
		st.begin(Mesh.PRIMITIVE_TRIANGLES)
		var lo := [Vector3(-0.5, 0, -0.5), Vector3(0.5, 0, -0.5), Vector3(0.5, 0, 0.5), Vector3(-0.5, 0, 0.5)]
		var hi := []
		for v in lo:
			hi.append(Vector3(v.x * tx, 1, v.z * tz))
		var quads := [[hi[0], hi[1], hi[2], hi[3]], [lo[3], lo[2], lo[1], lo[0]]]
		for i in 4:
			quads.append([lo[i], lo[(i + 1) % 4], hi[(i + 1) % 4], hi[i]])
		for q in quads:
			var a: Vector3 = q[0]
			var u: Vector3 = q[1]
			var v: Vector3 = q[2]
			var e: Vector3 = q[3]
			var n := (v - a).cross(u - a)
			if n.length() < 0.0001:
				n = (e - a).cross(v - a)
			n = n.normalized()
			if n.dot((a + u + v + e) * 0.25 - Vector3(0, 0.5, 0)) < 0.0:
				n = -n
			for p in [a, v, u, a, e, v] if (u - a).cross(v - a).dot(n) > 0.0 else [a, u, v, a, v, e]:
				st.set_normal(n)
				st.add_vertex(p)
		_fr[shape] = st.commit()
	var key := "fr%s|%s|%s" % [shape, c, kind]
	var bt: Dictionary = t.get("_batches")
	var m: Mesh
	if bt.has(key):
		m = bt[key]["mesh"]
	else:
		m = (_fr[shape] as ArrayMesh).duplicate()
		m.surface_set_material(0, Surf.mat(kind, c) if kind != "" else t.call("_mat", c, 0.4, 0.0, 0.4))
	t.call("_batch", key, m, Transform3D(b * Basis().scaled(size), at))

## Atap joglo: serambi landai lalu brunjung curam, bubungan berhias.
static func joglo_roof(t: RefCounted, at: Vector3, rot: float, w: float, d: float, c: Color, steep := 1.0) -> float:
	var b := Basis(Vector3.UP, rot)
	var h1 := d * 0.20
	var h2 := d * 0.42 * steep
	frust(t, at, b, Vector3(w, h1, d), 0.58, 0.52, c, "tile")
	frust(t, at + Vector3(0, h1, 0), b, Vector3(w * 0.58, h2, d * 0.52), 0.56, 0.05, c.darkened(0.06), "tile")
	var top := at.y + h1 + h2
	t.set("skin", "plain")
	t.call("box", Vector3(at.x, top - 0.06, at.z), Vector3(w * 0.335, 0.24, 0.30), c.darkened(0.3), rot)
	for s in [-1.0, 1.0]:
		var e: Vector3 = Vector3(at.x, top, at.z) + b * Vector3(s * w * 0.165, 0, 0)
		t.call("cone", e, 0.20, 0.9, GOLD)
	t.set("skin", "")
	# lisplang
	for s in [-1.0, 1.0]:
		var p: Vector3 = at + b * Vector3(0, -0.12, s * d * 0.5)
		t.call("box", p, Vector3(w, 0.2, 0.1), TEAK, rot)
		p = at + b * Vector3(s * w * 0.5, -0.12, 0)
		t.call("box", p, Vector3(0.1, 0.2, d), TEAK, rot)
	return top

## Pendopo: balai terbuka bertiang. `inside` = bisa dilewati (hanya tiang yang padat).
static func pendopo(t: RefCounted, x: float, z: float, rot: float, w: float, d: float, c := TERRA) -> void:
	var y: float = t.call("gy", x, z)
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(x, y, z)
	t.set("skin", "ashlar")
	t.call("box", o + Vector3(0, -0.6, 0), Vector3(w * 0.92, 0.95, d * 0.92), ANDESITE.lightened(0.1), rot)
	t.set("skin", "")
	var nx := 4
	var nz := 3
	for i in nx:
		for k in nz:
			var lx := (float(i) / (nx - 1) - 0.5) * w * 0.80
			var lz := (float(k) / (nz - 1) - 0.5) * d * 0.80
			var p := o + b * Vector3(lx, 0.35, lz)
			var tall := 1.0 if i in [1, 2] and k == 1 else 0.0
			t.set("skin", "ashlar")
			t.call("box", p, Vector3(0.7, 0.4, 0.7), ANDESITE, rot)
			t.set("skin", "woodv")
			t.call("box", p + Vector3(0, 0.4, 0), Vector3(0.38, 3.2 + tall * 1.4, 0.38), TEAK, rot)
			t.set("skin", "plain")
			t.call("box", p + Vector3(0, 0.95, 0), Vector3(0.44, 0.14, 0.44), GOLD, rot)
			t.call("box", p + Vector3(0, 3.1, 0), Vector3(0.44, 0.14, 0.44), GOLD, rot)
			t.set("skin", "")
			_solid(t, p.x, p.z, Vector2(0.35, 0.35), rot)
	joglo_roof(t, o + Vector3(0, 3.9, 0), rot, w, d, c, 1.15)
	t.set("skin", "plain")
	t.call("box", o + Vector3(0, 3.7, 0), Vector3(w * 0.84, 0.16, d * 0.84), TEAK.darkened(0.15), rot)
	t.set("skin", "")

## Rumah pemimpin desa: joglo agung bertumpuk di atas teras batu, serambi bertiang, kuncungan, dan pagar bata.
## Hasil: titik pintu.
static func balai(t: RefCounted, x: float, z: float, rot: float, flag: Color) -> Vector2:
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(x, float(t.call("gy", x, z)) - 0.4, z)
	var L := func(lx: float, ly: float, lz: float) -> Vector3:
		return o + b * Vector3(lx, ly, lz)
	t.set("skin", "ashlar")
	t.call("box", L.call(0, 0, 0), Vector3(20, 1.2, 15), ANDESITE.lightened(0.10), rot)
	t.call("box", L.call(0, 1.2, -0.6), Vector3(18, 0.35, 12.6), ANDESITE.lightened(0.20), rot)
	for i in 3:
		t.call("box", L.call(0, 0, 7.8 + i * 0.5), Vector3(5.6, 1.1 - i * 0.33, 0.6), ANDESITE.lightened(0.16), rot)
	t.set("skin", "woodv")
	t.call("box", L.call(0, 1.5, -2.2), Vector3(14, 3.9, 7.4), TEAK.lightened(0.08), rot)
	for ix in 6:
		var px := (ix - 2.5) * 3.3
		for pz in [4.6, -6.4]:
			t.call("box", L.call(px, 1.5, pz), Vector3(0.42, 3.9, 0.42), TEAK.darkened(0.08), rot)
	t.set("skin", "plain")
	for ix in 6:
		var px := (ix - 2.5) * 3.3
		t.call("box", L.call(px, 2.3, 4.6), Vector3(0.52, 0.18, 0.52), GOLD, rot)
		t.call("box", L.call(px, 4.9, 4.6), Vector3(0.52, 0.18, 0.52), GOLD, rot)
	for i in 5:
		var px := (i - 2) * 2.7
		if i == 2:
			t.call("box", L.call(px, 1.55, 1.55), Vector3(2.0, 3.0, 0.14), Color(0.24, 0.14, 0.09), rot)
			t.call("box", L.call(px, 4.5, 1.6), Vector3(2.5, 0.3, 0.2), GOLD, rot)
		else:
			t.call("box", L.call(px, 2.2, 1.55), Vector3(1.5, 2.0, 0.1), Color(1.0, 0.80, 0.46), rot, 0.6)
	t.set("skin", "")
	joglo_roof(t, L.call(0, 5.4, -0.6), rot, 21.0, 15.0, TERRA, 0.7)
	# tingkat kedua: menara kecil di atas atap induk
	t.set("skin", "woodv")
	t.call("box", L.call(0, 9.6, -0.6), Vector3(5.4, 2.6, 4.2), TEAK.lightened(0.12), rot)
	t.set("skin", "")
	joglo_roof(t, L.call(0, 12.0, -0.6), rot, 8.6, 7.0, TERRA.darkened(0.08), 1.4)
	# kuncungan: atap kecil di atas tangga
	for s in [-1.0, 1.0]:
		t.set("skin", "woodv")
		t.call("box", L.call(s * 2.9, 0, 9.0), Vector3(0.34, 4.6, 0.34), TEAK, rot)
		t.set("skin", "")
	frust(t, L.call(0, 4.6, 7.8), b, Vector3(7.6, 2.0, 5.0), 0.10, 0.9, TERRA, "tile")
	_solid(t, x, z, Vector2(10.0, 7.5), rot)
	for s in [-1.0, 1.0]:
		var q: Vector3 = L.call(s * 7.4, 0, 9.0)
		umbul(t, q.x, q.z, flag, 7.5)
		q = L.call(s * 4.4, 0, 10.0)
		obor(t, q.x, q.z, s > 0.0)
	var f: Vector3 = L.call(0, 0, 10.6)
	return Vector2(f.x, f.z)

## Rumah kayu; kind 0 joglo, 1 limasan, 2 uma lengge (rumah panggung beratap ilalang). Hasil: titik pintu.
static func house(t: RefCounted, x: float, z: float, rot: float, kind: int, big: bool, rng: RandomNumberGenerator) -> Vector2:
	var half := (Vector2(3.2, 3.6) if big else Vector2(2.7, 3.2)) if kind == 2 else (Vector2(5.7, 5.2) if big else Vector2(4.6, 4.5))
	var site: Vector2 = t.call("off_road", Vector2(x, z), half, rot)
	x = site.x
	z = site.y
	var y: float = float(t.call("gy", x, z)) - 0.35
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(x, y, z)
	var L := func(lx: float, ly: float, lz: float) -> Vector3:
		return o + b * Vector3(lx, ly, lz)
	var wood: Color = [TEAK, TEAK.lightened(0.10), TEAK.darkened(0.12), Color(0.46, 0.30, 0.20)][rng.randi() % 4]
	var roof: Color = [TERRA, TERRA.darkened(0.15), Color(0.52, 0.28, 0.20), Color(0.42, 0.30, 0.26)][rng.randi() % 4]
	if kind == 2:
		var s := 5.0 if big else 4.2
		for sx in [-1.0, 1.0]:
			for sz in [-1.0, 1.0]:
				t.set("skin", "woodv")
				t.call("cyl", L.call(sx * s * 0.36, 0, sz * s * 0.36), 0.24, 2.6, wood)
				t.set("skin", "ashlar")
				t.call("cyl", L.call(sx * s * 0.36, 2.0, sz * s * 0.36), 0.50, 0.14, ANDESITE)
		t.set("skin", "wood")
		t.call("box", L.call(0, 2.5, 0), Vector3(s, 0.28, s), wood.lightened(0.08), rot)
		t.set("skin", "woodv")
		t.call("box", L.call(0, 2.75, 0), Vector3(s * 0.72, 1.6, s * 0.72), wood, rot)
		t.set("skin", "")
		frust(t, L.call(0, 3.2, 0), b, Vector3(s * 1.28, 1.6, s * 1.28), 0.74, 0.74, THATCH, "shingle")
		frust(t, L.call(0, 4.8, 0), b, Vector3(s * 0.95, 4.6 if big else 3.6, s * 0.95), 0.50, 0.06, THATCH.darkened(0.08), "shingle")
		t.set("skin", "plain")
		t.call("box", L.call(0, 9.3 if big else 8.3, 0), Vector3(s * 0.56, 0.22, 0.26), TEAK.darkened(0.2), rot)
		# tangga kayu di depan
		for i in 6:
			t.call("box", L.call(0, 0.2 + i * 0.42, s * 0.5 + 1.25 - i * 0.22), Vector3(1.1, 0.1, 0.26), wood.lightened(0.1), rot)
		for sx in [-0.55, 0.55]:
			var bt := Transform3D(b * Basis(Vector3.RIGHT, -0.48) * Basis().scaled(Vector3(0.1, 3.0, 0.16)), L.call(sx, 1.45, s * 0.5 + 0.68))
			t.call("_prim_batch", "box", t.get("_unit_box"), wood, bt)
		t.call("box", L.call(0, 2.8, s * 0.36 + 0.03), Vector3(0.9, 1.3, 0.08), Color(0.16, 0.10, 0.07), rot)
		t.set("skin", "")
		_solid(t, x, z, Vector2(s, s) * 0.46, rot)
		var fr: Vector3 = L.call(0, 0, s * 0.5 + 2.0)
		t.call("_footpath_to", Vector2(fr.x, fr.z) + Vector2(b.z.x, b.z.z))
		return Vector2(fr.x, fr.z)
	var bw := 9.6 if big else 7.4
	var d := 7.4 if big else 6.0
	var wall: Color = [Color(0.90, 0.86, 0.78), wood.lightened(0.14), Color(0.84, 0.74, 0.60)][rng.randi() % 3]
	t.set("skin", "ashlar")
	t.call("box", L.call(0, 0, 0.5), Vector3(bw + 1.6, 0.75, d + 2.6), ANDESITE.lightened(0.08), rot)
	t.set("skin", "plaster" if wall.v > 0.8 else "woodv")
	t.call("box", L.call(0, 0.75, -0.6), Vector3(bw, 3.0, d - 1.6), wall, rot)
	t.set("skin", "")
	var fz := (d - 1.6) * 0.5 - 0.6
	# gebyok: panel kayu berukir di muka rumah
	t.set("skin", "woodv")
	t.call("box", L.call(0, 0.75, fz + 0.06), Vector3(bw * 0.92, 2.8, 0.14), wood, rot)
	t.set("skin", "plain")
	for i in 7:
		var lx := (i - 3) * bw * 0.145
		if i == 3:
			t.call("box", L.call(0, 0.78, fz + 0.15), Vector3(1.35, 2.35, 0.1), Color(0.24, 0.14, 0.09), rot)
			t.call("box", L.call(0, 3.10, fz + 0.16), Vector3(1.7, 0.22, 0.12), GOLD.darkened(0.15), rot)
		else:
			t.call("box", L.call(lx, 1.15, fz + 0.14), Vector3(bw * 0.10, 0.8, 0.06), wood.lightened(0.16), rot)
			t.call("box", L.call(lx, 2.15, fz + 0.14), Vector3(bw * 0.10, 1.0, 0.06), Color(0.98, 0.78, 0.45) if i % 2 == 0 else wood.lightened(0.22), rot, 0.5 if i % 2 == 0 else 0.0)
	t.set("skin", "woodv")
	for i in 4:
		t.call("box", L.call((i - 1.5) * bw * 0.30, 0.75, d * 0.5 + 0.55), Vector3(0.26, 2.75, 0.26), wood, rot)
	t.set("skin", "")
	if kind == 0:
		joglo_roof(t, L.call(0, 3.55, 0.1), rot, bw + 2.4, d + 2.6, roof, 1.25 if big else 1.05)
	else:
		frust(t, L.call(0, 3.55, 0.1), b, Vector3(bw + 2.2, d * 0.42, d + 2.4), 0.52, 0.04, roof, "tile")
		t.set("skin", "plain")
		t.call("box", L.call(0, 3.5 + d * 0.42, 0.1), Vector3((bw + 2.2) * 0.54, 0.24, 0.3), roof.darkened(0.3), rot)
		t.set("skin", "")
	t.call("box", L.call(1.15, 2.7, d * 0.5 + 0.55), Vector3(0.28, 0.40, 0.28), Color(1.0, 0.74, 0.36), rot, 1.4)
	for i in 2:
		t.set("skin", "ashlar")
		t.call("box", L.call(0, 0, d * 0.5 + 1.9 + i * 0.4), Vector3(2.4, 0.56 - i * 0.24, 0.5), ANDESITE, rot)
		t.set("skin", "")
	_solid(t, x, z, Vector2(bw * 0.5 + 0.2, d * 0.5 + 0.3), rot)
	var front: Vector3 = L.call(0, 0, d * 0.5 + 2.6)
	t.call("_footpath_to", Vector2(front.x, front.z) + Vector2(b.z.x, b.z.z))
	return Vector2(front.x, front.z)

## Candi bergaya Prambanan: kaki bertingkat, badan berelung, atap susun berhias ratna. s = lebar kaki (m).
static func candi(t: RefCounted, x: float, z: float, s: float, rot: float, c := ANDESITE, tiers := 5) -> float:
	var y: float = float(t.call("gy", x, z)) - 0.5
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(x, y, z)
	var put := func(w: float, h: float, yy: float, col: Color) -> void:
		t.set("skin", "ashlar")
		t.call("box", o + Vector3(0, yy, 0), Vector3(w, h, w), col, rot)
		t.set("skin", "")
	var u := s / 10.0
	put.call(s, 1.3 * u, 0.0, c)
	put.call(s * 1.04, 0.22 * u, 1.3 * u, c.lightened(0.14))
	put.call(s * 0.86, 1.1 * u, 1.5 * u, c.darkened(0.05))
	put.call(s * 0.90, 0.2 * u, 2.6 * u, c.lightened(0.14))
	put.call(s * 0.62, 3.6 * u, 2.8 * u, c)
	put.call(s * 0.70, 0.35 * u, 6.2 * u, c.lightened(0.12))
	put.call(s * 0.76, 0.3 * u, 6.55 * u, c.lightened(0.05))
	# relung di empat sisi, sisi depan = pintu bercahaya dengan kala di atasnya
	for k in 4:
		var bb := b * Basis(Vector3.UP, k * PI * 0.5)
		var f := s * 0.31
		t.set("skin", "ashlar")
		t.call("box", o + bb * Vector3(0, 2.8 * u, f + 0.25 * u), Vector3(2.5 * u, 3.0 * u, 0.7 * u), c.lightened(0.06), rot + k * PI * 0.5)
		t.set("skin", "plain")
		t.call("box", o + bb * Vector3(0, 2.8 * u, f + 0.58 * u), Vector3(1.3 * u, 2.2 * u, 0.1 * u), Color(1.0, 0.48, 0.16) if k == 0 else Color(0.10, 0.09, 0.09), rot + k * PI * 0.5, 0.9 if k == 0 else 0.0)
		t.call("sph", o + bb * Vector3(0, 5.35 * u, f + 0.62 * u), Vector3(0.75, 0.5, 0.3) * u, c.lightened(0.2))
		for e in [-1.0, 1.0]:
			t.call("sph", o + bb * Vector3(e * 0.3 * u, 5.5 * u, f + 0.88 * u), Vector3(0.14, 0.14, 0.1) * u, Color(0.12, 0.10, 0.10))
			t.call("box", o + bb * Vector3(e * 1.02 * u, 2.8 * u, f + 0.62 * u), Vector3(0.24 * u, 2.5 * u, 0.24 * u), c.lightened(0.18), rot + k * PI * 0.5)
		t.set("skin", "")
	# tangga depan
	for i in 6:
		t.set("skin", "ashlar")
		t.call("box", o + b * Vector3(0, 0, s * 0.5 + (0.25 + (5 - i) * 0.34) * u), Vector3(2.3 * u, (0.45 + i * 0.44) * u, 0.36 * u), c.lightened(0.08), rot)
		t.set("skin", "")
	for e in [-1.0, 1.0]:
		t.set("skin", "ashlar")
		t.call("box", o + b * Vector3(e * 1.4 * u, 0, s * 0.5 + 1.0 * u), Vector3(0.45 * u, 1.9 * u, 2.2 * u), c, rot)
		t.set("skin", "")
	var yy := 6.85 * u
	var w := s * 0.62
	for i in tiers:
		var h := (1.5 - i * 0.14) * u
		put.call(w, h, yy, c.darkened(0.03 * (i % 2)))
		put.call(w * 1.08, 0.18 * u, yy + h, c.lightened(0.14))
		var n := 3 if i < 2 else 2
		for k in 4:
			var bb := b * Basis(Vector3.UP, k * PI * 0.5)
			for q in n:
				var lx := (float(q) / (n - 1) - 0.5) * w * 0.94 if q < n - 1 else 1000.0
				if lx > 900.0:
					continue
				ratna(t, o + bb * Vector3(lx, yy + h + 0.18 * u, w * 0.47), (0.36 - i * 0.03) * u, c.lightened(0.1))
		yy += h + 0.18 * u
		w *= 0.74
	ratna(t, o + Vector3(0, yy, 0), w * 0.85, c.lightened(0.12))
	_solid(t, x, z, Vector2(s, s) * 0.5, rot)
	return yy + w * 3.0

## Genta kecil berujung lancip (hiasan atap candi).
static func ratna(t: RefCounted, p: Vector3, r: float, c: Color) -> void:
	t.set("skin", "plain")
	t.call("cyl", p, r * 0.95, r * 0.35, c)
	t.call("sph", p + Vector3(0, r * 0.95, 0), Vector3(r * 0.82, r * 0.95, r * 0.82), c)
	t.call("cone", p + Vector3(0, r * 1.6, 0), r * 0.34, r * 1.5, c.lightened(0.05))
	t.set("skin", "")

## Stupa genta berlubang di atas lapik bundar.
static func stupa(t: RefCounted, x: float, z: float, s: float, c := ANDESITE) -> void:
	var y: float = float(t.call("gy", x, z)) - 0.3
	t.set("skin", "ashlar")
	t.call("cyl", Vector3(x, y, z), s * 1.15, s * 0.5, c)
	t.call("cyl", Vector3(x, y + s * 0.5, z), s * 0.98, s * 0.3, c.lightened(0.12))
	t.set("skin", "plain")
	t.call("sph", Vector3(x, y + s * 1.2, z), Vector3(s * 0.85, s * 1.05, s * 0.85), c)
	for i in 10:
		for k in 2:
			var a := (i + k * 0.5) * TAU / 10.0
			var rr: float = s * [0.845, 0.74][k]
			t.call("box", Vector3(x + sin(a) * rr, y + s * (1.05 + k * 0.42), z + cos(a) * rr), Vector3(s * 0.16, s * 0.18, s * 0.06), Color(0.12, 0.11, 0.11), a)
	t.call("box", Vector3(x, y + s * 2.15, z), Vector3(s * 0.42, s * 0.3, s * 0.42), c.lightened(0.1))
	t.call("cone", Vector3(x, y + s * 2.4, z), s * 0.2, s * 1.1, c.lightened(0.1))
	t.set("skin", "")
	t.call("solid", x, z, s * 1.15)

## Gapura belah (candi bentar): dua sisi bertangga dengan muka dalam rata. `along_x` = dilewati arah z.
static func bentar(t: RefCounted, x: float, z: float, rot: float, s: float, c := BRICK, gap := 7.0) -> void:
	var y: float = float(t.call("gy", x, z)) - 0.6
	var b := Basis(Vector3.UP, rot)
	for e in [-1.0, 1.0]:
		var w := 5.2 * s
		var yy := 0.0
		for i in 8:
			var h: float = (2.6 if i == 0 else 1.55 - i * 0.06) * s
			var dd := (3.4 - i * 0.30) * s
			var p := Vector3(x, y + yy, z) + b * Vector3(e * (gap * 0.5 + w * 0.5), 0, 0)
			t.set("skin", "brick")
			t.call("box", p, Vector3(w, h, dd), c.darkened(0.03 * (i % 2)), rot)
			t.set("skin", "ashlar")
			t.call("box", p + Vector3(0, h - 0.2 * s, 0) + b * Vector3(e * 0.12 * s, 0, 0), Vector3(w + 0.24 * s, 0.24 * s, dd + 0.4 * s), Color(0.74, 0.70, 0.64), rot)
			t.set("skin", "")
			if i > 0 and i < 7:
				t.set("skin", "plain")
				t.call("cone", p + b * Vector3(e * (w * 0.5 + 0.14 * s), 0, 0) + Vector3(0, h, 0), 0.24 * s, 1.0 * s, Color(0.74, 0.70, 0.64))
				t.set("skin", "")
			yy += h
			w *= 0.80
		t.set("skin", "plain")
		t.call("cone", Vector3(x, y + yy, z) + b * Vector3(e * (gap * 0.5 + w * 0.6), 0, 0), 0.4 * s, 2.0 * s, GOLD)
		t.set("skin", "")
		var q := Vector3(x, 0, z) + b * Vector3(e * (gap * 0.5 + 2.6 * s), 0, 0)
		_solid(t, q.x, q.z, Vector2(2.6, 1.7) * s, rot)

## Beringin besar dengan akar gantung dan pagar batu.
static func beringin(t: RefCounted, x: float, z: float, s: float) -> void:
	var site: Vector2 = t.call("off_road", Vector2(x, z), Vector2(s, s) * 1.5, 0.0) if absf(x) + absf(z) > 1.0 else Vector2.ZERO
	x = site.x
	z = site.y
	var y: float = t.call("gy", x, z)
	var w: Node3D = t.get("w")
	Trees.multi(w, "willow", [Transform3D(Basis().scaled(Vector3(1.35, 1.0, 1.35) * s), Vector3(x, y - 0.2, z))], true)
	t.set("skin", "woodv")
	for i in 14:
		var a := i * TAU / 14.0
		var r := s * (0.55 + 0.35 * ((i * 5) % 7) / 7.0)
		t.call("cyl", Vector3(x + cos(a) * r, y - 0.2, z + sin(a) * r), 0.07 + 0.03 * (i % 3), s * 2.1, Color(0.42, 0.33, 0.24))
	t.set("skin", "ashlar")
	for i in 12:
		var a := (i + 0.5) * TAU / 12.0
		t.call("box", Vector3(x + cos(a) * s * 1.55, y - 0.2, z + sin(a) * s * 1.55), Vector3(0.35, 1.0, s * 0.80), Color(0.80, 0.77, 0.72), -a)
	t.set("skin", "")
	t.call("solid", x, z, s * 1.6)

## Umbul-umbul: tiang bambu melengkung dengan kain panjang.
static func umbul(t: RefCounted, x: float, z: float, c: Color, h := 7.0) -> void:
	var y: float = t.call("gy", x, z)
	t.set("skin", "plain")
	t.call("cyl", Vector3(x, y - 0.3, z), 0.06, h + 0.3, Color(0.72, 0.62, 0.34))
	for i in 5:
		var u := i / 4.0
		t.call("box", Vector3(x + 0.42 - u * 0.06, y + h * (0.22 + u * 0.155), z), Vector3(0.75 - u * 0.10, h * 0.16, 0.05), c if i % 2 == 0 else GOLD)
	t.call("box", Vector3(x + 0.35, y + h - 0.05, z), Vector3(0.75, 0.07, 0.07), Color(0.72, 0.62, 0.34))
	t.set("skin", "")

## Obor batu atau lentera; cahaya sungguhan hanya bila light.
static func obor(t: RefCounted, x: float, z: float, light := false) -> void:
	var y: float = t.call("gy", x, z)
	t.set("skin", "ashlar")
	t.call("box", Vector3(x, y - 0.3, z), Vector3(0.8, 0.8, 0.8), ANDESITE)
	t.call("box", Vector3(x, y + 0.5, z), Vector3(0.42, 1.5, 0.42), ANDESITE.lightened(0.06))
	t.call("box", Vector3(x, y + 2.0, z), Vector3(0.9, 0.25, 0.9), ANDESITE.lightened(0.14))
	t.set("skin", "plain")
	t.call("sph", Vector3(x, y + 2.55, z), Vector3(0.30, 0.42, 0.30), Color(1.0, 0.60, 0.20), 2.4)
	t.set("skin", "")
	if light and int((t.get("w") as Node3D).get("quality")) >= 1:
		var l := OmniLight3D.new()
		l.light_color = Color(1.0, 0.62, 0.30)
		l.light_energy = 1.6
		l.omni_range = 11.0
		l.position = Vector3(x, y + 2.8, z)
		(t.get("w") as Node3D).add_child(l)

## Patung keris raksasa berluk di atas lapik bertingkat.
static func keris(t: RefCounted, x: float, z: float, h: float) -> void:
	var y: float = float(t.call("gy", x, z)) - 0.4
	t.set("skin", "ashlar")
	for i in 4:
		var w := h * (0.52 - i * 0.10)
		t.call("box", Vector3(x, y + i * h * 0.045, z), Vector3(w, h * 0.047, w), ANDESITE.lightened(0.04 * i))
	t.set("skin", "plain")
	var steel := Color(0.70, 0.74, 0.80)
	var y0 := y + h * 0.18
	t.call("cyl", Vector3(x, y0, z), h * 0.030, h * 0.05, GOLD)
	t.call("box", Vector3(x, y0 + h * 0.05, z), Vector3(h * 0.21, h * 0.035, h * 0.05), GOLD)
	t.call("cone", Vector3(x - h * 0.085, y0 + h * 0.07, z), h * 0.022, h * 0.07, GOLD)
	var n := 26
	for i in n:
		var u := float(i) / n
		var ww := h * 0.085 * (1.0 - pow(u, 2.2)) + h * 0.008
		var ox := sin(u * TAU * 3.2) * h * 0.022 * (1.0 - u * 0.5)
		var sl := cos(u * TAU * 3.2) * 0.42 * (1.0 - u * 0.5)
		var m := Transform3D(Basis(Vector3(0, 0, 1), -sl) * Basis().scaled(Vector3(ww, h * 0.72 / n * 1.25, h * 0.020)), Vector3(x + ox, y0 + h * (0.095 + 0.72 * (u + 0.5 / n)), z))
		t.call("_prim_batch", "box", t.get("_unit_box"), steel if i % 2 == 0 else steel.darkened(0.12), m, 0.12)
	t.call("cone", Vector3(x + sin(TAU * 3.2) * h * 0.011, y0 + h * 0.81, z), h * 0.012, h * 0.06, steel)
	t.set("skin", "")
	t.call("solid", x, z, h * 0.28)

## Rumah yang tertimbun abu: hanya atap miring yang tersisa.
static func buried(t: RefCounted, x: float, z: float, rot: float, kind: int, ash: Color) -> void:
	var y: float = t.call("gy", x, z)
	var b := Basis(Vector3.UP, rot) * Basis(Vector3(1, 0, 0.4).normalized(), 0.16)
	if kind == 0:
		frust(t, Vector3(x, y - 0.4, z), b, Vector3(8.6, 1.5, 7.2), 0.58, 0.52, TERRA.darkened(0.25).lerp(ash, 0.35), "tile")
		frust(t, Vector3(x, y - 0.4, z) + b * Vector3(0, 1.5, 0), b, Vector3(5.0, 2.8, 3.7), 0.56, 0.05, TERRA.darkened(0.3).lerp(ash, 0.3), "tile")
	else:
		frust(t, Vector3(x, y - 0.8, z), b, Vector3(5.2, 4.8, 5.2), 0.50, 0.06, THATCH.darkened(0.35).lerp(ash, 0.35), "shingle")
	t.set("skin", "plain")
	for i in 3:
		var a := rot + i * 2.1
		t.call("sph", Vector3(x + cos(a) * 3.4, y - 0.3, z + sin(a) * 3.4), Vector3(3.0, 1.1, 2.4), ash)
	t.set("skin", "")
	_solid(t, x, z, Vector2(3.4, 2.9) if kind == 0 else Vector2(2.3, 2.3), rot)
