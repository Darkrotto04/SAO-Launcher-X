extends RefCounted
## Pembentuk zirah badan, bahu, sarung tangan, dan sepatu menurut beratnya:
## LIGHT kulit, MEDIUM rantai/sisik/lamelar, HEAVY pelat baja, ROBE kain penyihir; tiap berat punya beberapa model.
## Bentuk kaku dibuat dari profil badan (jari-jari terluar badan di tiap tinggi dan arah), jadi pas untuk semua bentuk badan.
## Satu bagian = satu mesh berkulit; permukaannya dipisah per bahan (kunci di meta "mk").
## Semua letak dalam ruang istirahat rangka (pose T, menghadap +Z, tangan kiri di +X).

const LIGHT := "LIGHT"
const MEDIUM := "MEDIUM"
const HEAVY := "HEAVY"
const ROBE := "ROBE"
const Weapons = preload("res://scripts/weapons.gd")
const CLOTH_CLS := ["MAGE", "CLERIC", "CASTER", "HEALER"]
const LIGHT_CLS := ["ARCHER", "ASSASSIN", "RANGER"]
## Jumlah model per berat
const VARIANTS := {"LIGHT": 4, "MEDIUM": 3, "HEAVY": 4, "ROBE": 3}

## Berat barang di satu slot: dari jenis barangnya; NPC tanpa barang mengikuti perannya.
static func weight_of(slot: String, id: String, icon: String, cls: String) -> String:
	if slot == "ARMOR":
		match icon:
			"eq_plate": return HEAVY
			"eq_chain": return MEDIUM
			"eq_leather", "eq_coat": return LIGHT
			"eq_robe": return ROBE
	if cls in CLOTH_CLS:
		return ROBE
	if cls in LIGHT_CLS:
		return LIGHT
	if id == "":
		return HEAVY if cls in ["KNIGHT", "TANK"] else MEDIUM
	if Weapons.name_index(id) >= 0:
		var t := int(id[1])
		return LIGHT if t == 1 else MEDIUM if t == 2 else HEAVY
	for w in ["leather", "novice", "hide", "fur", "cloth", "traveler", "scout", "wolf"]:
		if id.contains(w):
			return LIGHT
	return MEDIUM if id.contains("chain") or id.contains("scale") else HEAVY

static func variant_of(id: String, weight: String) -> int:
	var ni := Weapons.name_index(id)
	return (ni if ni >= 0 else absi(id.hash())) % int(VARIANTS[weight])

static var _cache := {}

## Mesh satu bagian. key = kunci badan (model + bentuk), lod < 1 untuk NPC.
static func part(key: String, sk: Skeleton3D, body: MeshInstance3D, slot: String, weight: String, variant: int, lod := 1.0) -> ArrayMesh:
	var id := "%s|%s|%s|%d|%.1f" % [key, slot, weight, variant, lod]
	if not _cache.has(id):
		var b := Build.new(key, sk, body, lod)
		b.call("make_" + slot.to_lower(), weight, variant)
		_cache[id] = b.commit()
	return _cache[id]

const Plates = preload("res://scripts/plates.gd")

class Prof extends RefCounted:
	## Jari-jari terluar badan di sekitar sumbu A→B
	var a: Vector3
	var dir: Vector3
	var ln: float
	var fr: Vector3
	var sd: Vector3
	var nt: int
	var np: int
	var r: PackedFloat32Array
	func rad(t: float, phi: float) -> float:
		var x := fposmod(phi / TAU, 1.0) * np
		var y := clampf(t, 0.0, 1.0) * (nt - 1)
		var i := int(x) % np
		var j := mini(int(y), nt - 2)
		var fx := x - floorf(x)
		var fy := y - j
		var i2 := (i + 1) % np
		return lerpf(lerpf(r[j * np + i], r[j * np + i2], fx), lerpf(r[(j + 1) * np + i], r[(j + 1) * np + i2], fx), fy)
	func at(t: float, phi: float, off: float) -> Vector3:
		return a + dir * (ln * t) + (fr * cos(phi) + sd * sin(phi)) * (rad(t, phi) + off)

## Jari-jari betis di dalam sepatu, t = 0 mata kaki, 1 lutut
static func tuck_r(t: float) -> float:
	return lerpf(0.050, 0.064, smoothstep(0.0, 0.55, t)) + 0.006 * smoothstep(0.75, 1.0, t)

static var _tucked := {}

## Salinan mesh dengan ujung celana di bawah lutut dirapatkan ke betis, supaya masuk ke dalam sepatu.
## pants = betis tertutup celana panjang: kulitnya dikecilkan supaya tidak menembus kain.
static func tuck(id: String, mesh: ArrayMesh, sk: Skeleton3D, pants: bool) -> ArrayMesh:
	if _tucked.has(id):
		return _tucked[id]
	var kn := sk.get_bone_global_rest(sk.find_bone("J_Bip_L_LowerLeg")).origin
	var ft := sk.get_bone_global_rest(sk.find_bone("J_Bip_L_Foot")).origin
	var out := ArrayMesh.new()
	for s in mesh.get_surface_count():
		var arr := mesh.surface_get_arrays(s)
		var mt := mesh.surface_get_material(s)
		if mt == null or str(mt.resource_name) in ["Bottoms", "BodySkin"]:
			var skin := mt != null and str(mt.resource_name) == "BodySkin"
			var vs: PackedVector3Array = arr[Mesh.ARRAY_VERTEX]
			for i in vs.size():
				var p := vs[i]
				if p.y > kn.y or p.y < 0.0 or absf(p.x) > 0.3 or (p.y < ft.y and mt != null and str(mt.resource_name) == "BodySkin"):
					continue
				var t := (p.y - ft.y) / (kn.y - ft.y)
				var c := Vector2(signf(p.x) * lerpf(ft.x, kn.x, t), lerpf(ft.z, kn.z, t))
				var q := Vector2(p.x, p.z) - c
				var l := q.length()
				var lim := tuck_r(maxf(t, 0.0)) - 0.002
				if skin and pants:
					q *= lerpf(minf(lim * 0.80 / maxf(l, 0.001), 0.90), 1.0, smoothstep(0.90, 1.0, t))
					vs[i] = Vector3(c.x + q.x, p.y, c.y + q.y)
				elif l > lim:
					q *= lerpf(lim / l, 1.0, smoothstep(0.86, 1.0, t))
					vs[i] = Vector3(c.x + q.x, maxf(p.y, ft.y - 0.03), c.y + q.y)
			arr[Mesh.ARRAY_VERTEX] = vs
		out.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr, [], {}, mesh.surface_get_format(s) & Mesh.ARRAY_FLAG_USE_8_BONE_WEIGHTS)
		out.surface_set_material(s, mt)
	_tucked[id] = out
	return out

class Build extends RefCounted:
	var key: String
	var sk: Skeleton3D
	var body: MeshInstance3D
	var src: Mesh            # badan asli, sebelum celana dimasukkan ke sepatu
	var lod: float
	var female: bool
	var acc := {}
	var bi := {}
	var d := {}
	var pts := PackedVector3Array()
	var s := 1.0             # ukuran dibanding badan laki-laki
	var waist := 0.0
	var neck := Vector3.ZERO
	var arm := Vector3.ZERO
	var _torso: Prof
	var _hip: Prof

	func _init(k: String, skel: Skeleton3D, b: MeshInstance3D, q: float) -> void:
		key = k
		sk = skel
		body = b
		lod = q
		female = k.contains("body_f")
		s = 0.88 if female else 1.0
		for i in body.skin.get_bind_count():
			bi[str(body.skin.get_bind_name(i)).trim_prefix("J_Bip_")] = i
		for n in bi:
			var x := sk.find_bone("J_Bip_" + str(n))
			if x >= 0:
				d[n] = sk.get_bone_global_rest(x).origin
		src = body.get_meta("full") if body.has_meta("full") else body.mesh
		for i in src.get_surface_count():
			if str(src.surface_get_material(i).resource_name) != "HairBack":
				pts.append_array(src.surface_get_arrays(i)[Mesh.ARRAY_VERTEX])
		neck = d["C_Neck"]
		arm = d["L_UpperArm"]
		waist = lerpf(d["C_Hips"].y, d["C_Chest"].y, 0.42)

	# ------------------------------------------------------------------ alat

	func prof(a: Vector3, b: Vector3, front: Vector3, nt: int, np: int, rmax: float, keep := Callable(), soft := 2) -> Prof:
		var p := Prof.new()
		p.a = a
		p.ln = a.distance_to(b)
		p.dir = (b - a) / p.ln
		p.fr = (front - p.dir * front.dot(p.dir)).normalized()
		p.sd = Vector3.UP.cross(p.fr).normalized() if absf(p.dir.y) > 0.7 else p.dir.cross(p.fr).normalized()
		p.nt = nt
		p.np = np
		var r := PackedFloat32Array()
		r.resize(nt * np)
		for v in pts:
			var q := v - a
			var t := q.dot(p.dir) / p.ln
			if t < -0.03 or t > 1.03:
				continue
			q -= p.dir * (t * p.ln)
			var l := q.length()
			if l > rmax or (keep.is_valid() and not keep.call(v)):
				continue
			var i := roundi(fposmod(atan2(q.dot(p.sd), q.dot(p.fr)) / TAU, 1.0) * np) % np
			var j := clampi(roundi(t * (nt - 1)), 0, nt - 1)
			r[j * np + i] = maxf(r[j * np + i], l)
		# isi celah lalu haluskan; pelebaran satu kotak menjaga agar badan tidak menembus
		for pass_i in 8:
			var c := r.duplicate()
			var holes := 0
			for j in nt:
				for i in np:
					if r[j * np + i] > 0.0:
						continue
					holes += 1
					var sum := 0.0
					var n := 0
					for o in [[0, 1], [0, -1], [1, 0], [-1, 0]]:
						var jj: int = j + o[0]
						if jj < 0 or jj >= nt:
							continue
						var x := r[jj * np + (i + int(o[1]) + np) % np]
						if x > 0.0:
							sum += x
							n += 1
					if n > 0:
						c[j * np + i] = sum / n
			r = c
			if holes == 0:
				break
		var m := r.duplicate()
		for j in nt:
			for i in np:
				var x := r[j * np + i]
				x = maxf(x, maxf(r[j * np + (i + 1) % np], r[j * np + (i + np - 1) % np]))
				if j > 0:
					x = maxf(x, r[(j - 1) * np + i])
				if j < nt - 1:
					x = maxf(x, r[(j + 1) * np + i])
				m[j * np + i] = x
		for k in soft:
			var c := m.duplicate()
			for j in nt:
				for i in np:
					var up := m[maxi(j - 1, 0) * np + i]
					var dn := m[mini(j + 1, nt - 1) * np + i]
					c[j * np + i] = m[j * np + i] * 0.34 + (m[j * np + (i + 1) % np] + m[j * np + (i + np - 1) % np] + up + dn) * 0.165
			m = c
		p.r = m
		return p

	func torso() -> Prof:
		if _torso == null:
			var z: float = d["C_Chest"].z + 0.018
			var xl := maxf(arm.x, 0.125) + 0.004
			_torso = prof(Vector3(0, waist - 0.05, z), Vector3(0, neck.y + 0.01, z), Vector3.BACK, 22, 40, 0.24, func(v: Vector3) -> bool: return absf(v.x) < xl)
		return _torso

	func ty(y: float) -> float:
		return (y - (waist - 0.05)) / (neck.y + 0.01 - waist + 0.05)

	## Pinggul sampai tengah paha (termasuk rok bawaan)
	func hip() -> Prof:
		if _hip == null:
			var top := waist + 0.03
			_hip = prof(Vector3(0, top, 0.012), Vector3(0, top - 0.42 * s, 0.012), Vector3.BACK, 20, 40, 0.26)
			# ke bawah tidak menyempit lagi: kain dan pelat jatuh lurus
			for j in range(1, _hip.nt):
				for i in _hip.np:
					_hip.r[j * _hip.np + i] = maxf(_hip.r[j * _hip.np + i], _hip.r[(j - 1) * _hip.np + i] * 0.992)
		return _hip

	func w1(n: String) -> Array:
		return [[bi[n], 1.0]]

	func w2(a: String, b: String, k: float) -> Array:
		return [[bi[a], 1.0 - k], [bi[b], k]]

	## Bobot batang badan menurut tinggi
	func spine_w(p: Vector3) -> Array:
		var hy: float = d["C_Spine"].y
		var cy: float = d["C_Chest"].y
		var uy: float = d["C_UpperChest"].y
		if p.y < cy:
			return w2("C_Spine", "C_Chest", smoothstep(hy - 0.02, cy, p.y))
		return w2("C_Chest", "C_UpperChest", smoothstep(cy, uy, p.y))

	## Rok: ikut pinggul, makin ke bawah makin ikut paha
	func skirt_w(p: Vector3) -> Array:
		var k := smoothstep(d["C_Hips"].y + 0.05, d["C_Hips"].y - 0.25, p.y) * 0.72
		var l := smoothstep(-0.05, 0.05, p.x)
		return [[bi["C_Hips"], 1.0 - k], [bi["L_UpperLeg"], k * l], [bi["R_UpperLeg"], k * (1.0 - l)]]

	func _acc(mk: String) -> Dictionary:
		if not acc.has(mk):
			acc[mk] = {"v": PackedVector3Array(), "n": PackedVector3Array(), "c": PackedColorArray(), "t": PackedVector2Array(), "b": PackedInt32Array(), "w": PackedFloat32Array(), "i": PackedInt32Array()}
		return acc[mk]

	static func enc(e: float) -> Color:
		return Color(clampf((e + 0.045) / 0.30, 0.0, 1.0), 0, 0)

	func vert(a: Dictionary, p: Vector3, n: Vector3, e: float, uv: Vector2, bw: Array) -> void:
		a["v"].append(p)
		a["n"].append(n)
		a["c"].append(enc(e))
		a["t"].append(uv)
		for k in 4:
			a["b"].append(int(bw[k][0]) if k < bw.size() else 0)
			a["w"].append(float(bw[k][1]) if k < bw.size() else 0.0)

	## Kotak nu × nv dari f(u, v) -> [titik, jarak tepi]. c = titik atau [A, B] sumbu: arah luar menjauhinya. thick = tebal bibir tepi.
	func grid(mk: String, nu: int, nv: int, f: Callable, bw, c, thick := 0.0) -> void:
		if lod < 1.0:
			nu = maxi(int(nu * lod), 4) if nu > 6 else nu
			nv = maxi(int(nv * lod), 2) if nv > 3 else nv
		var P := PackedVector3Array()
		var E := PackedFloat32Array()
		for j in nv + 1:
			for i in nu + 1:
				var r: Array = f.call(float(i) / nu, float(j) / nv)
				P.append(r[0])
				E.append(r[1])
		var w := nu + 1
		var closed := P[0].distance_to(P[nu]) < 0.0015 and P[nv * w / 1 + 0].distance_to(P[nv * w + nu]) < 0.0015
		var N := PackedVector3Array()
		var sgn := 0.0
		for j in nv + 1:
			for i in nu + 1:
				var i0 := (i - 1 if i > 0 else (nu - 1 if closed else 0))
				var i1 := (i + 1 if i < nu else (1 if closed else nu))
				var tu := P[j * w + i1] - P[j * w + i0]
				var tv := P[mini(j + 1, nv) * w + i] - P[maxi(j - 1, 0) * w + i]
				var n := tu.cross(tv)
				var p := P[j * w + i]
				var o: Vector3 = p - (c if c is Vector3 else Geometry3D.get_closest_point_to_segment_uncapped(p, c[0], c[1]))
				if n.length_squared() < 1e-14:
					n = o * (signf(sgn) if sgn != 0.0 else 1.0)
				n = n.normalized()
				sgn += n.dot(o.normalized())
				N.append(n)
		if sgn < 0.0:
			for i in N.size():
				N[i] = -N[i]
		var lu := 0.0
		var lv := 0.0
		var mj := nv / 2
		for i in nu:
			lu += P[mj * w + i].distance_to(P[mj * w + i + 1])
		var mi := nu / 2
		for j in nv:
			lv += P[j * w + mi].distance_to(P[(j + 1) * w + mi])
		var a := _acc(mk)
		var base: int = a["v"].size()
		for j in nv + 1:
			for i in nu + 1:
				var k := j * w + i
				vert(a, P[k], N[k], E[k], Vector2((float(i) / nu - 0.5) * lu, (1.0 - float(j) / nv) * lv), bw.call(P[k]) if bw is Callable else bw)
		for j in nv:
			for i in nu:
				var k := base + j * w + i
				if E[j * w + i] < -0.04 and E[j * w + i + 1] < -0.04 and E[(j + 1) * w + i] < -0.04 and E[(j + 1) * w + i + 1] < -0.04:
					continue
				for q in ([k, k + w, k + 1, k + 1, k + w, k + w + 1] if sgn >= 0.0 else [k, k + 1, k + w, k + 1, k + w + 1, k + w]):
					a["i"].append(q)
		if thick <= 0.0:
			return
		# bibir tepi: pelat terlihat punya ketebalan
		var rims := []
		var top := []
		var bot := []
		for i in nu + 1:
			top.append([i, w + i])
			bot.append([nv * w + i, (nv - 1) * w + i])
		rims.append_array([top, bot])
		if not closed:
			var lf := []
			var rt := []
			for j in nv + 1:
				lf.append([j * w, j * w + 1])
				rt.append([j * w + nu, j * w + nu - 1])
			rims.append_array([lf, rt])
		for ring in rims:
			var b0: int = a["v"].size()
			for e in ring:
				var p: Vector3 = P[e[0]]
				var o: Vector3 = (p - P[e[1]])
				o = o.normalized() if o.length_squared() > 1e-12 else N[e[0]]
				var bws: Array = bw.call(p) if bw is Callable else bw
				var ev := minf(E[e[0]], 0.001)
				vert(a, p, (o + N[e[0]] * 0.5).normalized(), ev, Vector2.ZERO, bws)
				vert(a, p - N[e[0]] * thick, o, ev, Vector2.ZERO, bws)
			for i in ring.size() - 1:
				var k: int = b0 + i * 2
				var vv: PackedVector3Array = a["v"]
				var fn := (vv[k + 1] - vv[k]).cross(vv[k + 2] - vv[k])
				var good := fn.dot(a["n"][k] as Vector3) < 0.0       # depan = searah jarum jam
				for q in ([k, k + 1, k + 2, k + 2, k + 1, k + 3] if good else [k, k + 2, k + 1, k + 2, k + 3, k + 1]):
					a["i"].append(q)

	## Potongan permukaan badan (bobot aslinya ikut): edge(p) = jarak ke tepi, off(p, bahan) = jarak ke luar.
	func cut(mk: String, mats: Array, edge: Callable, off: Callable, uv: Callable) -> void:
		var a := _acc(mk)
		for sf in src.get_surface_count():
			var nm := str(src.surface_get_material(sf).resource_name)
			if not (nm in mats):
				continue
			var ar := src.surface_get_arrays(sf)
			var v: PackedVector3Array = ar[Mesh.ARRAY_VERTEX]
			var nr: PackedVector3Array = ar[Mesh.ARRAY_NORMAL]
			var bn: PackedInt32Array = ar[Mesh.ARRAY_BONES]
			var wt: PackedFloat32Array = ar[Mesh.ARRAY_WEIGHTS]
			var ix: PackedInt32Array = ar[Mesh.ARRAY_INDEX]
			var E := PackedFloat32Array()
			var sm := {}
			for i in v.size():
				E.append(edge.call(v[i]))
				var k := (v[i] * 2000.0).round()
				sm[k] = (sm.get(k, Vector3.ZERO) as Vector3) + nr[i]
			var map := {}
			for t in range(0, ix.size(), 3):
				if E[ix[t]] <= 0.0 and E[ix[t + 1]] <= 0.0 and E[ix[t + 2]] <= 0.0:
					continue
				for q in 3:
					var i := ix[t + q]
					if not map.has(i):
						map[i] = a["v"].size()
						var n: Vector3 = (sm[(v[i] * 2000.0).round()] as Vector3).normalized()
						var bw := []
						for w in 4:
							bw.append([bn[i * 4 + w], wt[i * 4 + w]])
						vert(a, v[i] + n * float(off.call(v[i], nm)), n, E[i], uv.call(v[i], n), bw)
					a["i"].append(map[i])

	func commit() -> ArrayMesh:
		var out := ArrayMesh.new()
		var mk := []
		for k in acc:
			var a: Dictionary = acc[k]
			if a["i"].is_empty():
				continue
			var arr := []
			arr.resize(Mesh.ARRAY_MAX)
			arr[Mesh.ARRAY_VERTEX] = a["v"]
			arr[Mesh.ARRAY_NORMAL] = a["n"]
			arr[Mesh.ARRAY_COLOR] = a["c"]
			arr[Mesh.ARRAY_TEX_UV] = a["t"]
			arr[Mesh.ARRAY_BONES] = a["b"]
			arr[Mesh.ARRAY_WEIGHTS] = a["w"]
			arr[Mesh.ARRAY_INDEX] = a["i"]
			out.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
			mk.append(k)
		out.set_meta("mk", mk)
		return out

	# ------------------------------------------------------------------ potongan bersama

	static func bell(x: float, w: float) -> float:
		return exp(-(x / w) * (x / w))

	func knob(mk: String, p: Vector3, r: float, bw, squash := 1.0, e := 0.03) -> void:
		grid(mk, 10, 5, func(u: float, v: float) -> Array:
			var a := u * TAU
			var t := v * PI
			return [p + Vector3(sin(t) * sin(a) * r, cos(t) * r, sin(t) * cos(a) * r * squash), e], bw, p)

	## Sabuk di tinggi y
	func belt(y: float, h: float, off: float, mk := "N", buckle := true) -> void:
		var hp := hip()
		var ax := [Vector3(0, y - 1.0, 0.012), Vector3(0, y + 1.0, 0.012)]
		var tp := func(yy: float) -> float: return (hp.a.y - yy) / hp.ln
		grid(mk, 40, 2, func(u: float, v: float) -> Array:
			var ph := (u - 0.5) * TAU
			var yy := y + h * (0.5 - v)
			var p := hp.at(tp.call(y), ph, off)
			p.y = yy
			return [p, minf(v, 1.0 - v) * h], func(_p: Vector3) -> Array: return w2("C_Hips", "C_Spine", 0.4), ax, 0.004)
		if buckle:
			var z := hp.at(tp.call(y), 0.0, off).z
			grid("T", 8, 6, func(u: float, v: float) -> Array:
				var x := (u - 0.5) * 2.0
				var yy := (0.5 - v) * 2.0
				return [Vector3(x * h * 0.78, y + yy * h * 0.72, z + 0.007 - 0.004 * x * x), 0.03], w2("C_Hips", "C_Spine", 0.4), Vector3(0, y, 0), 0.006)
			knob("G", Vector3(0, y, z + 0.009), h * 0.24, w2("C_Hips", "C_Spine", 0.4), 0.6)

	## Panel rok melengkung: arah tengah a0, lebar sudut wa, panjang ln, mekar fl
	func flap(mk: String, a0: float, wa: float, y0: float, ln: float, off: float, fl: float, thick := 0.004, point := 0.0, nu := 8, nv := 8, bw = null) -> void:
		var hp := hip()
		grid(mk, nu, nv, func(u: float, v: float) -> Array:
			var x := (u - 0.5) * 2.0
			var ph := a0 + x * wa * 0.5
			var l := ln * (1.0 + point * (1.0 - x * x) - point * 0.5)
			var y := y0 - v * l
			var t := (hp.a.y - y) / hp.ln
			var p := hp.at(t, ph, off + fl * v + (0.004 * (1.0 - x * x)))
			p.y = y
			var wd := wa * 0.5 * (hp.rad(t, ph) + off)
			return [p, minf((1.0 - absf(x)) * wd, (1.0 - v) * l)], skirt_w if bw == null else bw, [hp.a, hp.a - Vector3(0, 1, 0)], thick)

	## Kerah leher berbentuk corong yang rebah ke bahu
	func gorget(mk: String, h_up: float, spread: float) -> void:
		var hm := {}
		var cell := 0.02
		for v in pts:
			if v.y > arm.y - 0.10 and absf(v.x) < 0.19 and v.y < neck.y + 0.03:
				for ox in [-1, 0, 1]:
					for oz in [-1, 0, 1]:
						var k := Vector2i(roundi(v.x / cell) + ox, roundi(v.z / cell) + oz)
						hm[k] = maxf(float(hm.get(k, 0.0)), v.y)
		var ht := func(x: float, z: float) -> float:
			var sum := 0.0
			var n := 0.0
			for ox in [-1, 0, 1]:
				for oz in [-1, 0, 1]:
					var h := float(hm.get(Vector2i(roundi(x / cell) + ox, roundi(z / cell) + oz), 0.0))
					if h > 0.0:
						sum += h
						n += 1.0
			return sum / n if n > 0.0 else neck.y - 0.09
		var c := Vector3(0, neck.y, neck.z + 0.010)
		grid(mk, 36, 12, func(u: float, v: float) -> Array:
			var a := (u - 0.5) * TAU
			var l := spread + h_up
			var q := v * l
			var p: Vector3
			if q < h_up:
				var k := 1.0 - q / h_up
				var rr := 0.066 * s + 0.010 * k * k
				p = c + Vector3(sin(a) * rr, 0.016 + h_up * k - 0.016 * cos(a) * k, cos(a) * rr)
			else:
				var k2 := (q - h_up) / spread
				var rx := lerpf(0.066 * s, 0.066 * s + spread * 1.0, k2)
				var rz := lerpf(0.066 * s, 0.066 * s + spread * 0.62, k2)
				p = c + Vector3(sin(a) * rx, 0, cos(a) * rz)
				var y := minf(neck.y + 0.016 - 0.050 * k2 * k2, float(ht.call(p.x, p.z)) + 0.017 + 0.012 * (1.0 - k2))
				p.y = lerpf(neck.y + 0.016, y, smoothstep(0.0, 0.5, k2))
			return [p, minf(v, 1.0 - v) * l], w2("C_UpperChest", "C_Neck", 0.12), c - Vector3(0, 0.10, 0), 0.005)

	## Jarak ke tepi lubang lengan dan leher pada pelat dada
	func chest_edge(p: Vector3, y_low: float, scoop: float) -> float:
		var ax := maxf(arm.x, 0.128) + 0.014
		var rx := 0.056
		var ry := 0.088 * s
		var da := (Vector2((absf(p.x) - ax) / rx, (p.y - arm.y + 0.006) / ry).length() - 1.0) * rx
		if p.y > arm.y and absf(p.x) > ax - rx:
			da = minf(da, -0.01)
		var fr := p.z > 0.0
		var nx := 0.076 * s
		var ny := scoop if fr else 0.035
		var dn := (Vector2(p.x / nx, (p.y - neck.y - 0.012) / ny).length() - 1.0) * minf(nx, ny)
		return minf(minf(da, dn), p.y - y_low)

	## Pelat dada satu lapis. shape(phi, q, p) = tambahan jarak keluar; edge(p, phi, q) = jarak tepi.
	func cuirass(mk: String, nu: int, nv: int, off: float, shape: Callable, edge: Callable, y0: float, y1: float, thick := 0.0) -> void:
		var tr := torso()
		grid(mk, nu, nv, func(u: float, v: float) -> Array:
			var ph := (u - 0.5) * TAU
			var y := lerpf(y1, y0, v)
			var q := (y - waist) / (neck.y - waist)
			var p := tr.at(ty(y), ph, off + float(shape.call(ph, q, y)))
			p.y = y
			return [p, edge.call(p, ph, q)], spine_w, [tr.a, tr.a + Vector3(0, 1, 0)], thick)

	## Pakaian dasar dari permukaan baju: rompi sampai bahu, atau baju rantai berlengan.
	func under(mk: String, x1: float, neck_r: Vector2, vee: float, off: float, y_low: float) -> void:
		cut(mk, ["Tops"], func(p: Vector3) -> float:
			var e := minf(p.y - y_low, x1 - absf(p.x))
			var dn := (Vector2(p.x / neck_r.x, (p.y - neck.y - 0.015) / neck_r.y).length() - 1.0) * minf(neck_r.x, neck_r.y)
			if vee > 0.0 and p.z > 0.02:
				dn = minf(dn, absf(p.x) * 0.93 - (p.y - (neck.y - vee)) * 0.36)
			return minf(e, dn), func(p: Vector3, _m: String) -> float: return off + 0.004 * smoothstep(arm.x, arm.x + 0.08, absf(p.x)),
			func(p: Vector3, n: Vector3) -> Vector2: return Vector2(p.x if absf(n.z) > 0.5 else signf(p.x) * 0.13 - p.z * signf(p.x), p.y) if absf(p.x) < arm.x else Vector2(atan2(p.z - arm.z, p.y - arm.y) * 0.07, p.x))

	# ------------------------------------------------------------------ zirah badan

	func make_armor(w: String, v: int) -> void:
		call("_armor_" + w.to_lower(), v)

	func _armor_heavy(v: int) -> void:
		var H := neck.y - waist
		under("R", lerpf(arm.x, d["L_LowerArm"].x, 0.58), Vector2(0.082 * s, 0.05), 0.0, 0.010, waist - 0.02)
		var low := waist - 0.004
		var edge := func(p: Vector3, ph: float, _q: float) -> float:
			return chest_edge(p, low - 0.022 * bell(ph, 0.5), 0.070 * s)
		var ridge := func(ph: float, q: float) -> float:
			return 0.011 * bell(ph, 0.17) * smoothstep(-0.1, 0.25, q) * smoothstep(0.98, 0.55, q) + 0.008 * bell(q - 0.42, 0.32) * maxf(cos(ph), 0.0) + 0.010 * pow(clampf(0.16 - q, 0.0, 0.2) / 0.16, 2.0)
		match v:
			0:      # pelat penuh berlapis, rusuk tengah
				cuirass("M", 60, 26, 0.020, func(ph: float, q: float, _y: float) -> float: return ridge.call(ph, q), edge, low - 0.03, neck.y)
				cuirass("M", 48, 14, 0.027, func(ph: float, q: float, _y: float) -> float: return ridge.call(ph, q), func(p: Vector3, ph: float, _q: float) -> float:
					return minf(p.y - low + 0.022 * bell(ph, 0.5) - 0.002, (waist + H * (0.30 + 0.24 * bell(ph, 0.42) + 0.07 * bell(absf(ph) - PI, 0.5))) - p.y), low - 0.03, waist + H * 0.58)
			1:      # gotik beralur
				var fl := func(ph: float, q: float) -> float:
					return ridge.call(ph, q) + 0.0045 * pow(absf(sin(ph * 9.0)), 0.6) * smoothstep(0.62, 0.30, q)
				cuirass("M", 110, 24, 0.020, func(ph: float, q: float, _y: float) -> float: return fl.call(ph, q), edge, low - 0.03, neck.y)
				for k in 2:
					cuirass("M", 72, 12, 0.026 + k * 0.006, func(ph: float, q: float, _y: float) -> float: return fl.call(ph, q), func(p: Vector3, ph: float, _q: float) -> float:
						return minf(p.y - low + 0.022 * bell(ph, 0.5) - 0.002, (waist + H * (0.20 - k * 0.07 + (0.36 - k * 0.10) * pow(maxf(cos(ph), 0.0), 5.0))) - p.y), low - 0.03, waist + H * 0.58)
			2:      # lembar mendatar bertumpuk
				var step := 0.046 * s
				cuirass("M", 52, 54, 0.019, func(ph: float, q: float, y: float) -> float:
					var f := fposmod((y - low) / step, 1.0)
					return 0.010 * (1.0 - f) * smoothstep(1.0, 0.82, q) + 0.007 * bell(q - 0.42, 0.34) * maxf(cos(ph), 0.0), edge, low - 0.03, neck.y)
				for sg in [-1.0, 1.0]:      # tali kulit vertikal berpaku
					cuirass("N", 120, 16, 0.031, func(_p: float, _q: float, _y: float) -> float: return 0.0, func(p: Vector3, _ph: float, q: float) -> float:
						return minf(0.011 - absf(p.x - sg * 0.070 * s), minf(p.y - low - 0.006, arm.y - 0.01 - p.y)) if p.z > 0.0 or q < 0.8 else -1.0, low, arm.y)
			3:      # pelat hias Surya: dada berotot, lambang matahari delapan
				cuirass("M", 64, 26, 0.020, func(ph: float, q: float, _y: float) -> float:
					return ridge.call(ph, q) * 0.6 + 0.009 * (bell(absf(ph) - 0.42, 0.30) * bell(q - 0.62, 0.17)) + 0.005 * bell(absf(ph) - 0.22, 0.13) * (bell(q - 0.30, 0.06) + bell(q - 0.14, 0.06)), edge, low - 0.03, neck.y)
				var cy := waist + H * 0.60
				cuirass("T", 150, 30, 0.031, func(ph: float, q: float, _y: float) -> float: return ridge.call(ph, q) * 0.6, func(p: Vector3, _ph: float, _q: float) -> float:
					if p.z < 0.0:
						return -1.0
					var o := Vector2(p.x, p.y - cy)
					var a := atan2(o.y, o.x)
					return 0.030 + 0.020 * pow(absf(cos(a * 4.0)), 3.0) - o.length(), cy - 0.06, cy + 0.06)
				knob("G", Vector3(0, cy, torso().at(ty(cy), 0.0, 0.036).z), 0.016, spine_w(Vector3(0, cy, 0)), 0.5)
		gorget("M", 0.034 * s, 0.078 * s)
		# lengan rantai sampai siku
		for sg in [-1.0, 1.0]:
			var side := "L_" if sg > 0.0 else "R_"
			var a := Vector3(sg * arm.x, arm.y, arm.z)
			var b := Vector3(sg * d["L_LowerArm"].x, d["L_LowerArm"].y, d["L_LowerArm"].z)
			var up := prof(a, b, Vector3.UP, 8, 16, 0.075)
			grid("R", 20, 8, func(u: float, q: float) -> Array: return [up.at(lerpf(0.40, 1.0, q), (u - 0.5) * TAU, 0.007) + Vector3(sg * 0.055 * maxf(q - 0.8, 0.0) * 5.0, 0, 0), 0.03],
				func(p: Vector3) -> Array: return w2(side + "UpperArm", side + "LowerArm", smoothstep(-0.03, 0.03, absf(p.x) - absf(b.x))), [a, b])
		# lapis pinggul, sabuk, dan pelat paha
		for k in 3:
			var y0 := waist - 0.006 - k * 0.030 * s
			var hp := hip()
			grid("M", 44, 3, func(u: float, q: float) -> Array:
				var ph := (u - 0.5) * TAU
				var y := y0 - q * 0.044 * s - 0.010 * bell(ph, 0.5)
				var p := hp.at((hp.a.y - y) / hp.ln, ph, 0.016 + k * 0.004 + 0.007 * q)
				p.y = y
				return [p, minf(q, 1.0 - q) * 0.044 * s + 0.006 * (1.0 - q)], skirt_w, [hp.a, hp.a - Vector3(0, 1, 0)], 0.0)
		belt(waist + 0.004, 0.032 * s, 0.026)
		var yt := waist - 0.085 * s
		for sg in [-1.0, 1.0]:
			flap("M", sg * 0.62, 0.92, yt, 0.185 * s, 0.026, 0.020, 0.005, 0.30 if v != 2 else 0.0, 10, 9)
			flap("M", sg * 1.55, 0.66, yt, 0.140 * s, 0.027, 0.026, 0.005, 0.25 if v != 2 else 0.0, 8, 7)
			flap("M", sg * 2.52, 0.84, yt, 0.150 * s, 0.026, 0.020, 0.005, 0.0, 8, 7)

	func _armor_medium(v: int) -> void:
		var H := neck.y - waist
		var low := waist - 0.03
		var slx := lerpf(arm.x, d["L_LowerArm"].x, 0.62)
		under("R", slx, Vector2(0.084 * s, 0.052), 0.0, 0.011, low)
		# rok rantai berbelahan depan dan belakang
		for sg in [-1.0, 1.0]:
			flap("R" if v != 2 else "L", sg * PI * 0.5, PI * 0.985, waist + 0.005, (0.255 if v == 0 else 0.20) * s, 0.013, 0.022, 0.0, 0.0, 22, 9)
		match v:
			0:      # baju rantai dengan rompi kulit dan pelat dada bundar
				cuirass("L", 56, 22, 0.017, func(_p: float, q: float, _y: float) -> float: return 0.005 * bell(q - 0.4, 0.3), func(p: Vector3, _ph: float, _q: float) -> float:
					return chest_edge(p, waist - 0.012, 0.115 * s), waist - 0.02, neck.y)
				var cy := waist + H * 0.56
				grid("M", 26, 8, func(u: float, q: float) -> Array:
					var a := u * TAU
					var r := 0.072 * s * q
					var x := cos(a) * r
					var y := cy + sin(a) * r
					var z := torso().at(ty(y), atan2(x, 0.11), 0.024).z + 0.016 * (1.0 - q * q)
					return [Vector3(x, y, z), 0.072 * s * (1.0 - q)], spine_w, Vector3(0, cy, 0), 0.005)
				knob("G", Vector3(0, cy, torso().at(ty(cy), 0.0, 0.043).z), 0.013, spine_w(Vector3(0, cy, 0)), 0.5)
				for sg in [-1.0, 1.0]:      # tali silang penahan pelat
					cuirass("N", 110, 20, 0.0225, func(_p: float, _q: float, _y: float) -> float: return 0.004, func(p: Vector3, _ph: float, _q: float) -> float:
						return minf(0.011 - absf((p.x * sg) - (p.y - cy) * 0.55) * 0.88, chest_edge(p, waist + 0.01, 0.11 * s)), waist, neck.y)
			1:      # zirah sisik dengan kerah besi
				cuirass("S", 60, 26, 0.018, func(_p: float, q: float, _y: float) -> float: return 0.007 * bell(q - 0.42, 0.32), func(p: Vector3, _ph: float, _q: float) -> float: return chest_edge(p, waist - 0.016, 0.090 * s), waist - 0.02, neck.y)
				gorget("M", 0.018 * s, 0.068 * s)
				for sg in [-1.0, 1.0]:
					flap("S", sg * 0.78, 1.10, waist - 0.012, 0.165 * s, 0.022, 0.022, 0.004, 0.16, 10, 8)
					flap("S", sg * 2.25, 1.30, waist - 0.012, 0.145 * s, 0.022, 0.022, 0.004, 0.0, 10, 7)
			2:      # lamelar: bilah kecil terikat baris demi baris
				var st := 0.034 * s
				cuirass("K", 56, 46, 0.018, func(_p: float, q: float, y: float) -> float:
					return 0.007 * (1.0 - fposmod((y - waist) / st, 1.0)) + 0.005 * bell(q - 0.42, 0.32), func(p: Vector3, _ph: float, _q: float) -> float: return chest_edge(p, waist - 0.016, 0.100 * s), waist - 0.02, neck.y)
				for a in [0.0, 0.95, -0.95, 1.9, -1.9, 2.75, -2.75]:
					flap("K", a, 0.78, waist - 0.014, 0.19 * s, 0.022, 0.030, 0.004, 0.0, 7, 9)
		belt(waist + 0.002, 0.040 * s, 0.027)

	func _armor_light(v: int) -> void:
		var H := neck.y - waist
		var tr := torso()
		match v:
			0:      # rompi kulit bertali depan
				under("L", arm.x * 1.02, Vector2(0.080 * s, 0.050), 0.125 * s, 0.012, waist - 0.03)
				for k in 6:
					var y := waist + 0.045 + k * 0.026 * s
					for sg in [-1.0, 1.0]:
						grid("N", 5, 2, func(u: float, q: float) -> Array:
							var x: float = sg * lerpf(-0.019, 0.019, u)
							var yy := y + (u - 0.5) * 0.024 + (q - 0.5) * 0.006
							return [Vector3(x, yy, tr.at(ty(yy), atan2(x, 0.11), 0.019).z), 0.02], spine_w(Vector3(0, y, 0)), Vector3(0, y, 0))
				for sg in [-1.0, 1.0]:
					flap("L", sg * 0.86, 1.48, waist - 0.016, 0.115 * s, 0.014, 0.022, 0.004, 0.0, 12, 5)
					flap("L", sg * 2.40, 1.44, waist - 0.016, 0.105 * s, 0.014, 0.022, 0.004, 0.0, 12, 5)
			1:      # kulit berpaku, selempang berkantong, kilt tali
				under("U", arm.x * 1.02, Vector2(0.082 * s, 0.052), 0.0, 0.012, waist - 0.03)
				cuirass("N", 110, 22, 0.021, func(_p: float, _q: float, _y: float) -> float: return 0.0, func(p: Vector3, _ph: float, _q: float) -> float:
					return minf(0.017 - absf(p.x - (p.y - waist - H * 0.45) * 0.72) * 0.81, minf(p.y - waist, neck.y - 0.045 - p.y)), waist, neck.y)
				for k in 3:
					var y := waist + H * (0.26 + 0.17 * k)
					var x := (y - waist - H * 0.45) * 0.72
					var z := tr.at(ty(y), atan2(x, 0.11), 0.026).z
					grid("L", 6, 5, func(u: float, q: float) -> Array:
						var a := (u - 0.5) * 2.0
						var b := (q - 0.5) * 2.0
						return [Vector3(x + a * 0.016, y - b * 0.018, z + 0.012 * (1.0 - a * a * a * a) * (1.0 - b * b * b * b)), minf(1.0 - absf(a), 1.0 - absf(b)) * 0.016], spine_w(Vector3(0, y, 0)), Vector3(0, y, 0), 0.012)
				for k in 13:
					flap("L", (k - 6) * TAU / 13.0, TAU / 13.0 * 0.90, waist - 0.012, 0.165 * s, 0.014, 0.028, 0.003, 0.12, 3, 7)
			2:      # mantel panjang pengembara
				under("L", lerpf(arm.x, d["L_LowerArm"].x, 0.50), Vector2(0.086 * s, 0.052), 0.20 * s, 0.013, waist - 0.03)
				for sg in [-1.0, 1.0]:
					flap("L", sg * 1.76, 2.62, waist - 0.012, 0.40 * s, 0.014, 0.060, 0.0, 0.0, 18, 12)
				gorget("L", 0.030 * s, 0.060 * s)
				belt(waist - 0.055 * s, 0.022 * s, 0.030, "N", false)
			3:      # rompi pemburu berkerah bulu
				under("L", arm.x * 1.0, Vector2(0.080 * s, 0.050), 0.0, 0.012, waist - 0.03)
				gorget("F", 0.016, 0.062 * s)
				cuirass("N", 110, 18, 0.020, func(_p: float, _q: float, _y: float) -> float: return 0.0, func(p: Vector3, _ph: float, _q: float) -> float:
					return minf(0.010 - absf(absf(p.x) - 0.058 * s), minf(p.y - waist, arm.y - p.y)), waist, arm.y)
				for a in [0.55, -0.55, 1.65, -1.65, 2.7, -2.7]:
					flap("F" if absf(a) > 1.0 else "L", a, 1.02, waist - 0.012, (0.15 if absf(a) > 1.0 else 0.13) * s, 0.016, 0.026, 0.003, 0.2, 8, 6)
		belt(waist + 0.002, 0.036 * s, 0.024)
		# kantong di sabuk
		var hp := hip()
		for a in ([1.05] if v != 1 else [1.05, -1.25]):
			var c := hp.at((hp.a.y - waist + 0.03) / hp.ln, a, 0.030)
			c.y = waist - 0.030
			var o := Vector3(sin(a), 0, cos(a))
			var sd := Vector3(o.z, 0, -o.x)
			grid("N", 8, 6, func(u: float, q: float) -> Array:
				var x := (u - 0.5) * 2.0
				var y := (0.5 - q) * 2.0
				return [c + sd * x * 0.026 + Vector3(0, y * 0.030, 0) + o * 0.026 * (1.0 - x * x * x * x) * (1.0 - pow(absf(y), 4.0) * 0.8), minf(1.0 - absf(x), 1.0 - absf(y)) * 0.026], w2("C_Hips", "L_UpperLeg" if a > 0.0 else "R_UpperLeg", 0.25), c - o * 0.1, 0.020)

	func _armor_robe(v: int) -> void:
		var H := neck.y - waist
		# pelat kain dada + selempang panjang depan dan belakang
		cuirass("C", 56, 22, 0.014, func(_p: float, _q: float, _y: float) -> float: return 0.0, func(p: Vector3, _ph: float, _q: float) -> float:
			var wd: float = (0.088 if v != 1 else 0.120) * s
			return minf(minf(wd + 0.03 * (p.y - waist) / H - absf(p.x), p.y - waist + 0.01), minf(neck.y - 0.030 - p.y, chest_edge(p, waist - 0.02, 0.075 * s) + 0.004)), waist - 0.02, neck.y)
		gorget("C", 0.012, (0.085 if v == 2 else 0.066) * s)
		var ln: float = [0.40, 0.34, 0.40][v] * s
		flap("C", 0.0, 1.30 if v != 1 else 1.5, waist, ln, 0.016, 0.030, 0.0, 0.10, 12, 12)
		flap("C", PI, 1.0, waist, ln, 0.016, 0.030, 0.0, 0.0, 10, 12)
		if v != 0:
			for sg in [-1.0, 1.0]:
				flap("C", sg * 1.45, 0.90, waist, ln * 0.78, 0.014, 0.034, 0.0, 0.2, 8, 9)
		belt(waist + 0.004, 0.050 * s, 0.032, "T" if v == 1 else "N")
		var cy := waist + H * 0.66
		knob("G", Vector3(0, cy, torso().at(ty(cy), 0.0, 0.019).z), 0.017, spine_w(Vector3(0, cy, 0)), 0.45)
		if v == 2:
			for k in 4:
				var y := waist + H * (0.50 - 0.10 * k)
				knob("T", Vector3(0, y, torso().at(ty(y), 0.0, 0.017).z), 0.007, spine_w(Vector3(0, y, 0)), 0.6)

	# ------------------------------------------------------------------ bahu

	func make_pauldron(w: String, v: int) -> void:
		for sg in [-1.0, 1.0]:
			_pauldron(w, v, sg)

	func _pauldron(w: String, v: int, sg: float) -> void:
		var side := "L_" if sg > 0.0 else "R_"
		var c := Vector3(sg * arm.x, arm.y, arm.z)
		var z: float = {"HEAVY": 1.20, "MEDIUM": 1.0, "LIGHT": 0.94, "ROBE": 1.0}[w] * (0.90 if female else 1.0)
		var layers: int = {"HEAVY": 4, "MEDIUM": 3, "LIGHT": 1 if v % 2 == 0 else 2, "ROBE": 2}[w]
		var mk: String = {"HEAVY": "M", "MEDIUM": ["L", "S", "K"][v % 3], "LIGHT": "L", "ROBE": "C"}[w]
		for k in range(layers - 1, -1, -1):
			var cap := k == 0
			grid(mk if not (cap and w == "MEDIUM") else "M", 20, 9 if cap else 4, func(u: float, q: float) -> Array:
				# u mengelilingi bahu (depan ke belakang), q dari leher ke arah siku
				var a := deg_to_rad(lerpf(-116.0, 116.0, u))
				var x0 := -0.070 if cap else -0.010 + k * 0.030
				var x := x0 + q * (0.096 if cap else 0.050)
				var R := 0.090 - k * 0.0055
				var t := clampf((x + 0.070) / 0.085, 0.0, 1.0)
				var rr := R * (sqrt(maxf(1.0 - pow(1.0 - t, 2.4), 0.0)) * 0.62 + 0.38) + (0.006 * q * q)
				if w == "HEAVY" and cap:
					rr += 0.0035 * pow(absf(sin(a * (5.0 if v == 1 else 0.0))), 0.7) + 0.005 * bell(a, 0.22)
				var half := 1.0 - 0.16 * k * absf(a) / 2.0
				var p := Vector3(sg * x, cos(a) * rr + 0.006, sin(a) * rr * half) * z
				var ed := minf(minf(u, 1.0 - u) * 0.36, (1.0 - q) * (0.096 if cap else 0.050))
				return [c + p, ed if not cap else minf(ed, q * 0.096 + 0.004)], ([[bi[side + "UpperArm"], 0.50], [bi[side + "Shoulder"], 0.50]] if cap else [[bi[side + "UpperArm"], minf(0.62 + k * 0.14, 1.0)], [bi[side + "Shoulder"], maxf(0.38 - k * 0.14, 0.0)]]), [c, c + Vector3(1, 0, 0)], 0.005 if w != "ROBE" else 0.0)
		var capw := [[bi[side + "UpperArm"], 0.50], [bi[side + "Shoulder"], 0.50]]
		match w:
			"HEAVY":
				# sayap pelindung leher yang berdiri
				if v != 2:
					grid("M", 14, 5, func(u: float, q: float) -> Array:
						var a := deg_to_rad(lerpf(-70.0, 62.0, u))
						var h: float = (0.050 if v != 1 else 0.066) * sin(u * PI) * q
						var rr := 0.076 + h
						return [c + Vector3(sg * (-0.052 - 0.014 * q * q), cos(a) * rr + 0.006, sin(a) * rr) * z, minf((1.0 - q) * 0.05, minf(u, 1.0 - u) * 0.2)], capw, c + Vector3(sg * 0.2, 0, 0), 0.005)
				for k in 5:
					var a := deg_to_rad(-80.0 + 40.0 * k)
					knob("T", c + Vector3(sg * 0.012, cos(a) * 0.0935 + 0.006, sin(a) * 0.0935) * z, 0.0058, capw)
				if v == 3:
					knob("G", c + Vector3(sg * -0.020, 0.096, 0) * z, 0.016, capw)
				elif v == 1:
					for k in 3:
						grid("T", 8, 7, func(u: float, q: float) -> Array:
							var a := u * TAU
							var r := 0.0105 * pow(1.0 - q, 0.8)
							var b := Vector3(sg * (-0.026 + 0.026 * k), 0.090 + 0.052 * q, 0.0)
							return [c + (b + Vector3(cos(a) * r + sg * 0.018 * q * q, 0, sin(a) * r)) * z, 0.02], capw, [c, c + Vector3(0, 1, 0)])
			"LIGHT":
				# tali pengikat lengan
				var uy := 0.066 * z
				grid("N", 18, 1, func(u: float, q: float) -> Array:
					var a := u * TAU
					return [c + Vector3(sg * (0.072 + 0.016 * q), cos(a) * uy, sin(a) * uy), 0.008], w1(side + "UpperArm"), [c, c + Vector3(1, 0, 0)], 0.003)
				if v == 3:
					grid("F", 18, 4, func(u: float, q: float) -> Array:
						var a := deg_to_rad(lerpf(-120.0, 120.0, u))
						var rr := 0.072 + 0.022 * sin(q * PI)
						return [c + Vector3(sg * (-0.075 + 0.05 * q), cos(a) * rr + 0.006, sin(a) * rr) * z, 0.02], capw, [c, c + Vector3(1, 0, 0)])
			"ROBE":
				knob("G", c + Vector3(sg * -0.012, 0.096, 0) * z, 0.013, capw)

	# ------------------------------------------------------------------ sarung tangan

	func make_gloves(w: String, v: int) -> void:
		var el: Vector3 = d["L_LowerArm"]
		var ha: Vector3 = d["L_Hand"]
		# sarung jari dari permukaan tangan
		cut("L" if w != "ROBE" else "C", ["BodySkin"], func(p: Vector3) -> float: return absf(p.x) - ha.x + 0.045, func(p: Vector3, _m: String) -> float: return lerpf(0.0045, 0.0026, smoothstep(ha.x, ha.x + 0.06, absf(p.x))), func(p: Vector3, _n: Vector3) -> Vector2: return Vector2(p.x, p.z))
		for sg in [-1.0, 1.0]:
			var side := "L_" if sg > 0.0 else "R_"
			var a := Vector3(sg * el.x, el.y, el.z)
			var b := Vector3(sg * ha.x, ha.y, ha.z)
			var pr := prof(a, b, Vector3.UP, 10, 20, 0.056)
			var ax := [a, b]
			var wf := w1(side + "LowerArm")
			var wh := w1(side + "Hand")
			var t0: float = {"HEAVY": 0.16, "MEDIUM": 0.30, "LIGHT": 0.42, "ROBE": 0.55}[w]
			var mk: String = {"HEAVY": "M", "MEDIUM": "L", "LIGHT": "L", "ROBE": "C"}[w]
			grid(mk, 24, 10, func(u: float, q: float) -> Array:
				var ph := (u - 0.5) * TAU
				var t := lerpf(t0, 0.99, q)
				var fl := 0.010 * pow(1.0 - q, 3.0) + (0.012 if w == "ROBE" else 0.0) * (1.0 - q)
				var flute := 0.0025 * absf(sin(ph * 6.0)) if w == "HEAVY" and v == 1 else 0.0
				return [pr.at(t, ph, (0.011 if w == "HEAVY" else 0.0085) + fl + flute), minf(q, 1.0 - q) * 0.20], wf, ax, 0.004)
			match w:
				"HEAVY":
					# manset mekar, siku bersayap, punggung tangan, buku jari
					grid("M", 24, 4, func(u: float, q: float) -> Array:
						var ph := (u - 0.5) * TAU
						return [pr.at(lerpf(0.97, 0.66, q), ph, 0.012 + 0.022 * pow(q, 1.4)), minf(q + 0.1, 1.0 - q) * 0.07], wf, ax, 0.004)
					grid("M", 14, 8, func(u: float, q: float) -> Array:
						var ph := deg_to_rad(lerpf(-100.0, 100.0, u))
						var x := lerpf(-0.050, 0.050, q)
						var rr := 0.058 * sqrt(maxf(1.0 - pow(x / 0.062, 2.0), 0.0)) + 0.008 + 0.006 * bell(ph, 0.3)
						return [a + Vector3(sg * x, cos(ph) * rr, sin(ph) * rr), minf(minf(u, 1.0 - u) * 0.17, minf(q, 1.0 - q) * 0.10)], w2(side + "UpperArm", side + "LowerArm", 0.5), a, 0.004)
					_hand_plate("M", sg, b, wh, v)
				"MEDIUM":
					for k in 3:
						var p0 := (k - 1) * 0.72
						grid("M", 4, 8, func(u: float, q: float) -> Array:
							var x := (u - 0.5) * 2.0
							return [pr.at(lerpf(t0 + 0.07, 0.90, q), p0 + x * 0.26, 0.0135 + 0.003 * (1.0 - x * x)), minf((1.0 - absf(x)) * 0.012, minf(q, 1.0 - q) * 0.14)], wf, ax, 0.004)
					_hand_plate("M", sg, b, wh, 2)
				"LIGHT":
					for k in 3:
						grid("N", 20, 1, func(u: float, q: float) -> Array:
							var ph := (u - 0.5) * TAU
							return [pr.at(0.52 + k * 0.17 + q * 0.045, ph, 0.0125), 0.008], wf, ax, 0.003)
					if v % 2 == 1:
						grid("M", 6, 8, func(u: float, q: float) -> Array:
							var x := (u - 0.5) * 2.0
							return [pr.at(lerpf(0.48, 0.96, q), x * 0.62, 0.0115 + 0.003 * (1.0 - x * x)), minf((1.0 - absf(x)) * 0.026, minf(q, 1.0 - q) * 0.12)], wf, ax, 0.004)

	func _hand_plate(mk: String, sg: float, b: Vector3, wh: Array, v: int) -> void:
		var hz := b.z
		grid(mk, 8, 9, func(u: float, q: float) -> Array:
			var x := lerpf(-0.012, 0.082, q)
			var z := (u - 0.5) * lerpf(0.060, 0.078, q)
			var st := 0.0045 * (1.0 - fposmod(q * 3.0, 1.0)) if v != 2 else 0.0
			return [Vector3(b.x + sg * x, b.y + 0.021 - 0.010 * pow(absf(u - 0.5) * 2.0, 2.0) - 0.010 * q + st, hz + z), minf(minf(u, 1.0 - u) * 0.07, minf(q, 1.0 - q) * 0.09)], wh, b - Vector3(0, 0.1, 0), 0.004)
		for k in 4:
			knob("T" if v != 2 else mk, Vector3(b.x + sg * 0.084, b.y + 0.013, hz + 0.030 - k * 0.020), 0.0075, wh, 1.0, 0.03)

	# ------------------------------------------------------------------ sepatu

	func make_boots(w: String, v: int) -> void:
		var kn: Vector3 = d["L_LowerLeg"]
		var ft: Vector3 = d["L_Foot"]
		var toe: Vector3 = d["L_ToeBase"]
		var sole := 0.004
		cut("L" if w != "ROBE" else "C", ["Shoes"], func(_p: Vector3) -> float: return 0.05, func(_p: Vector3, _m: String) -> float: return 0.0045, func(p: Vector3, _n: Vector3) -> Vector2: return Vector2(p.x, p.z + p.y))
		for sg in [-1.0, 1.0]:
			var side := "L_" if sg > 0.0 else "R_"
			var a := Vector3(sg * ft.x, ft.y - 0.050, ft.z)
			var b := Vector3(sg * kn.x, kn.y, kn.z)
			var pr := prof(a, b, Vector3.BACK, 16, 24, 0.115, func(p: Vector3) -> bool: return p.x * sg > 0.0 and p.z < ft.z + 0.085)
			# celana dimasukkan ke dalam sepatu (tuck), jadi jari-jarinya dibatasi sama
			for j in pr.nt:
				for i in pr.np:
					pr.r[j * pr.np + i] = minf(pr.r[j * pr.np + i], Plates.tuck_r(float(j) / (pr.nt - 1)) + 0.002)
			var ax := [a, b]
			var wl := func(p: Vector3) -> Array: return w2(side + "LowerLeg", side + "Foot", smoothstep(ft.y + 0.05, ft.y - 0.03, p.y))
			var t1: float = {"HEAVY": 0.86, "MEDIUM": 0.80, "LIGHT": 0.58 + 0.08 * (v % 3), "ROBE": 0.50}[w]
			var mk: String = {"HEAVY": "M", "MEDIUM": "L", "LIGHT": "L", "ROBE": "C"}[w]
			var rl := func(t: float, ph: float, off: float) -> Vector3: return pr.at(t, ph, off)
			grid(mk, 26, 12, func(u: float, q: float) -> Array:
				var ph := (u - 0.5) * TAU
				var t := lerpf(0.0, t1, q)
				var calf := 0.0045 * bell(t - 0.62, 0.25) * maxf(-cos(ph), 0.0)
				var rg := 0.008 * bell(ph, 0.22) * smoothstep(0.05, 0.25, t) if w == "HEAVY" else 0.0
				var fold := 0.0022 * sin(t * 46.0 + cos(ph) * 1.5) * smoothstep(0.35, 0.05, t) if w in ["LIGHT", "ROBE"] else 0.0
				return [rl.call(t, ph, (0.012 if w == "HEAVY" else 0.009) + calf + rg + fold), minf(q + 0.06, 1.0 - q) * t1 * pr.ln], wl, ax, 0.005)
			match w:
				"HEAVY", "MEDIUM":
					if w == "MEDIUM":      # pelindung tulang kering
						grid("M" if v != 1 else "S", 12, 12, func(u: float, q: float) -> Array:
							var x := (u - 0.5) * 2.0
							return [rl.call(lerpf(0.16, 0.90, q), x * 1.15, 0.0155 + 0.007 * bell(x, 0.3)), minf((1.0 - absf(x)) * 0.075, minf(q, 1.0 - q) * 0.30)], wl, ax, 0.005)
						for k in 2:
							grid("N", 24, 1, func(u: float, q: float) -> Array: return [rl.call(0.34 + k * 0.30 + q * 0.04, (u - 0.5) * TAU, 0.0125), 0.008], wl, ax, 0.003)
					# lutut
					var kw := [[bi[side + "LowerLeg"], 0.55], [bi[side + "UpperLeg"], 0.45]]
					var kr := pr.rad(0.97, 0.0) + 0.016
					grid("M", 16, 12, func(u: float, q: float) -> Array:
						var ph := deg_to_rad(lerpf(-88.0, 88.0, u))
						var y := lerpf(0.072, -0.072, q) * s
						var dm := sqrt(maxf(1.0 - pow(y / (0.084 * s), 2.0), 0.0))
						var rr := kr * (0.86 + 0.14 * dm) + 0.013 * dm + 0.007 * bell(ph, 0.25) * dm
						return [b + Vector3(sin(ph) * rr * 0.94, y, cos(ph) * rr), minf(minf(u, 1.0 - u) * 0.20, minf(q, 1.0 - q) * 0.144 * s)], kw, [b, b + Vector3(0, 1, 0)], 0.005)
					if w == "HEAVY":
						# kipas samping lutut
						grid("M", 12, 4, func(u: float, q: float) -> Array:
							var an := u * PI - PI * 0.5
							var r := 0.014 + 0.040 * q * (0.8 + 0.2 * cos(an * 5.0))
							return [b + Vector3(sg * (kr * 0.95 + 0.004 + 0.008 * q), sin(an) * r, -cos(an) * r * 0.9 + 0.012), (1.0 - q) * 0.04], kw, b, 0.004)
						# pelat paha
						var hp0 := Vector3(sg * d["L_UpperLeg"].x, d["L_UpperLeg"].y, d["L_UpperLeg"].z)
						var th := prof(b, hp0, Vector3.BACK, 14, 24, 0.13 if not female else 0.086, func(p: Vector3) -> bool: return p.x * sg > 0.0)
						var hi := 0.66 if not female else 0.50
						grid("M", 18, 12, func(u: float, q: float) -> Array:
							var x := (u - 0.5) * 2.0
							var t := lerpf(hi + 0.06 * (1.0 - x * x), 0.10, q)
							return [th.at(t, x * 1.75 + sg * 0.30, 0.013 + 0.006 * bell(x, 0.22)), minf((1.0 - absf(x)) * 0.12, minf(q, 1.0 - q) * 0.24)], w1(side + "UpperLeg"), [b, hp0], 0.005)
						# pelat punggung kaki bertumpuk
						var F := toe - ft
						grid("M", 14, 30, func(u: float, q: float) -> Array:
							var x := (u - 0.5) * 2.0
							var z := lerpf(ft.z + 0.018, toe.z + 0.072 * s, q)
							var k := clampf((z - ft.z) / (toe.z - ft.z + 0.075 * s), 0.0, 1.0)
							var hgt := lerpf(0.126, 0.064, smoothstep(0.0, 0.75, k)) * (1.0 - 0.40 * smoothstep(0.78, 1.0, k)) * (0.92 if female else 1.0)
							var wd := lerpf(0.050, 0.063, smoothstep(0.0, 0.6, k)) * (1.0 - 0.45 * smoothstep(0.72, 1.0, k))
							var an := x * PI * 0.5
							var lm := 0.0045 * (1.0 - fposmod(q * 5.0, 1.0))
							return [Vector3(sg * toe.x + sin(an) * (wd + 0.004 + lm), sole + cos(an) * (hgt + lm) + 0.004, z), minf(minf(u, 1.0 - u) * 0.14, minf(q, 1.0 - q) * 0.20) + 0.004], func(p: Vector3) -> Array: return w2(side + "Foot", side + "ToeBase", smoothstep(toe.z - 0.02, toe.z + 0.02, p.z)), [Vector3(sg * toe.x, 0, -1), Vector3(sg * toe.x, 0, 1)], 0.0)
				"LIGHT":
					# lipatan atas dan tali
					grid("N" if v != 3 else "F", 26, 4, func(u: float, q: float) -> Array:
						return [rl.call(t1 - q * 0.13, (u - 0.5) * TAU, 0.014 + 0.007 * sin(q * PI * 0.6)), minf(q + 0.2, 1.0 - q) * 0.05], wl, ax, 0.004)
					for k in 2:
						grid("N", 26, 1, func(u: float, q: float) -> Array: return [rl.call(0.13 + k * 0.17 + q * 0.045, (u - 0.5) * TAU, 0.0135), 0.009], wl, ax, 0.003)
						knob("T", rl.call(0.15 + k * 0.17, sg * 1.1, 0.016), 0.009, wl, 0.7)
				"ROBE":
					grid("T", 26, 2, func(u: float, q: float) -> Array: return [rl.call(t1 - q * 0.05, (u - 0.5) * TAU, 0.0125), 0.02], wl, ax, 0.003)

# ---------------------------------------------------------------------------
# Bahan
# ---------------------------------------------------------------------------

const CODE := """
shader_type spatial;
render_mode cull_disabled, specular_disabled;
// 0 pelat, 1 kulit, 2 rantai, 3 sisik, 4 kain, 5 bulu, 6 bilah lamelar, 7 kulit berpaku
uniform int kind = 0;
uniform vec3 base : source_color = vec3(0.6);
uniform vec3 trim : source_color = vec3(0.9, 0.7, 0.3);
uniform float trim_w = 0.0;
uniform float glow = 0.0;
uniform int motif = 0;
uniform bool signed_edge = true;
varying float e;
void vertex() { e = signed_edge ? COLOR.r * 0.30 - 0.045 : COLOR.r * 0.255; }
float h1(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float vn(vec2 p) {
	vec2 i = floor(p), f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(h1(i), h1(i + vec2(1, 0)), f.x), mix(h1(i + vec2(0, 1)), h1(i + vec2(1, 1)), f.x), f.y);
}
// ukiran halus khas Nusantara di pelat. UV dalam meter.
float carve(vec2 p) {
	if (motif == 1) {
		vec2 c = fract(p / 0.034) - 0.5;
		float a = length(c - vec2(0.25)), b = length(c + vec2(0.25)), d = length(c - vec2(0.25, -0.25)), f = length(c - vec2(-0.25, 0.25));
		return smoothstep(0.05, 0.0, abs(min(min(a, b), min(d, f)) - 0.20));
	}
	if (motif == 3) {
		float k = fract((p.x + p.y * 1.1) / 0.045);
		return smoothstep(0.10, 0.02, abs(k - 0.5 + 0.07 * sin((p.x - p.y) / 0.0062)));
	}
	if (motif == 5) {
		vec2 c = fract(p / 0.040) - 0.5;
		return smoothstep(0.06, 0.0, abs(length(c) - 0.24 - 0.10 * cos(atan(c.y, c.x) * 8.0)));
	}
	return 0.0;
}
// x = tinggi relief (mm), y = terang celah
vec2 relief(vec2 p, float ed) {
	float h = 0.0, ao = 1.0;
	if (kind == 0) {
		h = vn(p * 55.0) * 0.22 + vn(p * vec2(900.0, 60.0)) * 0.05;
		float inner = smoothstep(trim_w + 0.004, trim_w + 0.012, ed) * (1.0 - smoothstep(0.045, 0.060, ed));
		float c = carve(p) * inner;
		h -= c * 0.45;
		ao = 1.0 - 0.40 * c;
	} else if (kind == 1 || kind == 7) {
		float g = vn(p * 520.0) * 0.6 + vn(p * 210.0);
		float cr = smoothstep(0.45, 0.62, vn(p * vec2(38.0, 90.0) + 7.0));
		h = g * 0.22 + cr * 0.25;
		ao = 0.80 + 0.20 * vn(p * 30.0);
		float st = abs(ed - trim_w - 0.0055);
		float dash = step(0.35, fract((p.x + p.y) / 0.0075));
		h += smoothstep(0.0013, 0.0, st) * dash * 0.9 - smoothstep(0.0032, 0.0012, st) * 0.35;
		if (kind == 7) {
			vec2 q = p / 0.030;
			q.x += 0.5 * mod(floor(q.y), 2.0);
			float r = length((fract(q) - 0.5) * 0.030);
			h += sqrt(max(1.0 - pow(r / 0.0052, 2.0), 0.0)) * 3.0;
			ao *= mix(0.55, 1.0, smoothstep(0.0052, 0.0085, r) + step(r, 0.0050));
		}
	} else if (kind == 2) {
		vec2 q = p / vec2(0.0095, 0.0075);
		q.x += 0.5 * mod(floor(q.y), 2.0);
		vec2 c = fract(q) - 0.5;
		float r = abs(length(c * vec2(1.0, 0.95)) - 0.36);
		vec2 c2 = fract(q + vec2(0.5, 0.5)) - 0.5;
		float r2 = abs(length(c2 * vec2(1.0, 0.95)) - 0.36);
		float a = smoothstep(0.15, 0.02, r), b = smoothstep(0.15, 0.02, r2) * 0.7;
		h = max(a, b) * 1.1;
		ao = mix(0.22, 1.0, max(a, b));
	} else if (kind == 3) {
		vec2 q = p / vec2(0.024, 0.019);
		q.x += 0.5 * mod(floor(q.y), 2.0);
		vec2 f = fract(q);
		float d = length(vec2(f.x - 0.5, (f.y - 0.62) * 0.86));
		float in_s = smoothstep(0.52, 0.49, d);
		float up = in_s > 0.5 ? 1.0 - f.y : 0.25 * (1.0 - f.y);
		h = up * 2.2 + in_s * 0.5 - abs(f.x - 0.5) * 0.9 * in_s;
		ao = mix(0.34, 1.0, in_s) * (0.62 + 0.38 * (1.0 - f.y));
	} else if (kind == 4) {
		h = (sin(p.x * 3600.0) * sin(p.y * 3600.0)) * 0.05 + sin(p.x * 120.0 + vn(p * 20.0) * 2.0) * 0.5;
		ao = 0.86 + 0.14 * sin(p.x * 120.0 + vn(p * 20.0) * 2.0);
	} else if (kind == 5) {
		float a = vn(vec2(p.x * 420.0 + vn(p * 60.0) * 5.0, p.y * 75.0));
		h = a * 2.4;
		ao = 0.40 + 0.75 * a;
	} else if (kind == 6) {
		vec2 f = vec2(fract(p.x / 0.0165) - 0.5, 0.0);
		float gap = smoothstep(0.5, 0.42, abs(f.x));
		h = gap * 1.2 - f.x * f.x * 3.0;
		ao = mix(0.35, 1.0, gap);
		vec2 c = vec2(f.x * 0.0165, (fract(p.y / 0.034) - 0.30) * 0.034);
		float hole = smoothstep(0.0024, 0.0016, abs(length(c * vec2(1.0, 0.6)) - 0.0030));
		h += hole * 0.8;
	}
	if (trim_w > 0.0) {
		float t = clamp(ed / trim_w, 0.0, 1.0);
		float in_t = step(ed, trim_w);
		h = mix(h, sqrt(max(1.0 - pow(t * 2.0 - 1.0, 2.0), 0.0)) * 1.5 + 0.6, in_t);
		ao = mix(ao * mix(0.55, 1.0, smoothstep(trim_w, trim_w + 0.005, ed)), 1.0, in_t);
	}
	return vec2(h, ao);
}
void fragment() {
	if (e < 0.0) discard;
	vec3 n = normalize(FRONT_FACING ? NORMAL : -NORMAL);
	vec2 dx = dFdx(UV), dy = dFdy(UV);
	float px = max(length(dx), length(dy));
	float fine = (kind == 2 || kind == 6) ? 0.006 : kind == 3 ? 0.015 : kind == 0 ? 0.012 : 0.006;
	float vis = 1.0 - smoothstep(fine * 0.35, fine, px);
	vec2 r0 = relief(UV, e);
	if (vis > 0.01) {
		float hx = relief(UV + dx, e + dFdx(e)).x - r0.x;
		float hy = relief(UV + dy, e + dFdy(e)).x - r0.x;
		vec3 sx = dFdx(VERTEX), sy = dFdy(VERTEX);
		vec3 a = cross(sy, n), b = cross(n, sx);
		float det = dot(sx, a);
		vec3 g = sign(det) * (hx * a + hy * b) * 0.001;
		n = normalize(abs(det) * n - clamp(length(g) / max(abs(det), 1e-9), 0.0, 1.4) * abs(det) * normalize(g + vec3(1e-12)) * vis);
	}
	float ao = mix(0.5 * (r0.y + 0.72), r0.y, vis);
	float is_trim = trim_w > 0.0 ? 1.0 - step(trim_w, e) : 0.0;
	vec3 wn = (INV_VIEW_MATRIX * vec4(n, 0.0)).xyz;
	vec3 wr = (INV_VIEW_MATRIX * vec4(reflect(-VIEW, n), 0.0)).xyz;
	float up = wn.y * 0.5 + 0.5;
	float metal = (kind == 0 || kind == 2 || kind == 3 || kind == 6) ? 1.0 : 0.0;
	metal = max(metal, is_trim * (kind == 4 || kind == 5 ? 0.0 : 1.0));
	if (kind == 7) {
		vec2 q = UV / 0.030;
		q.x += 0.5 * mod(floor(q.y), 2.0);
		metal = max(metal, step(length((fract(q) - 0.5) * 0.030), 0.0050) * vis);
	}
	vec3 col = mix(base, trim, max(is_trim, kind == 7 ? metal : 0.0));
	// aus: tepi lebih terang, lekukan kusam
	float wear = kind == 0 ? vn(UV * 130.0) * vn(UV * 23.0 + 3.0) : 0.0;
	// pantulan langit dan tanah tiruan
	float sky = mix(0.36, 0.80, smoothstep(-0.55, 0.20, wr.y)) + 0.42 * exp(-pow((wr.y - 0.16) / 0.16, 2.0)) - 0.20 * smoothstep(0.35, 0.9, wr.y);
	float key = pow(max(dot(wr, normalize(vec3(0.45, 0.72, 0.53))), 0.0), 26.0) + 0.5 * pow(max(dot(wr, normalize(vec3(-0.6, 0.35, 0.72))), 0.0), 18.0);
	vec3 m = col * (0.24 + sky * 0.92) * mix(1.0, 0.88, wear) + mix(vec3(0.85), col, 0.45) * key * 0.85;
	m += col * pow(1.0 - clamp(dot(n, VIEW), 0.0, 1.0), 4.0) * 0.45;
	vec3 s = col * (0.42 + 0.62 * up) + vec3(0.16) * key * (kind == 1 || kind == 7 ? 1.0 : 0.2);
	vec3 c = mix(s, m, metal) * ao;
	ALBEDO = FRONT_FACING ? c : c * 0.28;
	EMISSION = trim * is_trim * glow * 0.45;
	NORMAL = n;
	ROUGHNESS = 1.0;
}
void light() {
	DIFFUSE_LIGHT += (0.07 + 0.29 * smoothstep(-0.15, 0.55, dot(NORMAL, LIGHT))) * ATTENUATION * LIGHT_COLOR / PI;
}
"""
static var _shader: Shader = null

## Bahan mk untuk warna tier [pelat, hiasan, pendar]; motif 0-6.
static func mat(mk: String, c: Array, motif := 0) -> ShaderMaterial:
	if _shader == null:
		_shader = Shader.new()
		_shader.code = CODE
	var p: Color = c[0]
	var t: Color = c[1]
	# pelat netral dengan hiasan berwarna (Epic): tepi kulit ikut memakai warna hiasan
	var le := t if p.s < 0.15 and t.s > 0.5 else p.lightened(0.18)
	var m := ShaderMaterial.new()
	m.shader = _shader
	var set_of: Array = {
		"M": [0, p, t, 0.0055], "T": [0, t, t, 0.0], "L": [1, p.darkened(0.38).lerp(Color("4a3222"), 0.16), le, 0.0045], "N": [1, Color("4b3120"), Color("4b3120"), 0.0],
		"U": [7, p.darkened(0.40).lerp(Color("4a3222"), 0.14), t, 0.0045], "R": [2, Color("8d949e").lerp(p, 0.22), t, 0.006], "S": [3, p, t, 0.0055], "K": [6, p, t, 0.0045],
		"C": [4, p.darkened(0.30), t, 0.0075], "F": [5, Color("8a7560").lerp(p, 0.15), p, 0.0], "G": [0, p, p, 0.0]}[mk]
	m.set_shader_parameter("kind", set_of[0])
	m.set_shader_parameter("base", set_of[1])
	m.set_shader_parameter("trim", set_of[2])
	m.set_shader_parameter("trim_w", set_of[3])
	m.set_shader_parameter("glow", float(c[2]) if mk in ["M", "S", "K", "C"] else 0.0)
	m.set_shader_parameter("motif", motif if mk == "M" else 0)
	return m
