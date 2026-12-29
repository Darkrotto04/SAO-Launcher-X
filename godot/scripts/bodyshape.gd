extends RefCounted
## Bentuk badan model anime: kulit, baju, dan celana digeser dengan medan yang sama (hanya bergantung pada
## posisi), jadi semua lapisan tetap pas. Zirah dipotong dari mesh hasilnya sehingga ikut menyesuaikan.
## Juga membuat kumis / jenggot dari permukaan wajah.

## Pergeseran keluar (meter): dada, pinggang, perut depan, pinggul, bahu, lengan atas, lengan bawah, paha, betis, leher, otot dada
const TYPES := {
	"SLIM": [-0.013, -0.014, 0.0, -0.012, -0.008, -0.010, -0.007, -0.015, -0.010, -0.005, 0.0],
	"IDEAL": [],
	"MUSCULAR": [0.030, 0.004, 0.0, 0.008, 0.032, 0.032, 0.019, 0.027, 0.021, 0.014, 0.014],
	"CHUBBY": [0.020, 0.036, 0.034, 0.030, 0.014, 0.019, 0.011, 0.027, 0.015, 0.008, 0.0],
	"FAT": [0.046, 0.088, 0.080, 0.066, 0.028, 0.037, 0.021, 0.056, 0.029, 0.018, 0.0],
}
## Bahu melebar (m), lengan menjauh dari badan (rad), wajah membulat
const EXTRA := {"SLIM": [-0.008, 0.0, -0.35], "MUSCULAR": [0.024, 0.13, 0.0], "CHUBBY": [0.004, 0.11, 0.45], "FAT": [0.016, 0.27, 1.0]}
const TALL := {"SHORT": 0.93, "MEDIUM": 1.0, "TALL": 1.07}

static var _cache := {}

static func amounts(type: String, female: bool) -> Array:
	var a: Array = (TYPES.get(type, []) as Array).duplicate()
	if female and type == "MUSCULAR":
		for i in a.size():
			a[i] *= 0.6
		a[10] = 0.0
	return a

static func _ramp(pts: Array, t: float) -> float:
	if t <= pts[0][0]:
		return pts[0][1]
	for i in range(1, pts.size()):
		if t <= pts[i][0]:
			return lerpf(pts[i - 1][1], pts[i][1], smoothstep(pts[i - 1][0], pts[i][0], t))
	return pts[-1][1]

static func reshape(key: String, mesh: ArrayMesh, sk: Skeleton3D, type: String, female: bool) -> ArrayMesh:
	var a := amounts(type, female)
	if a.is_empty():
		return mesh
	var id := key + "|" + type
	if _cache.has(id):
		return _cache[id]
	var g := func(b: String) -> Vector3: return sk.get_bone_global_rest(sk.find_bone("J_Bip_" + b)).origin
	var hips: Vector3 = g.call("C_Hips")
	var neck: Vector3 = g.call("C_Neck")
	var arm: Vector3 = g.call("L_UpperArm")
	var hand: Vector3 = g.call("L_Hand")
	var leg: Vector3 = g.call("L_UpperLeg")
	var foot: Vector3 = g.call("L_Foot")
	var chest: Vector3 = g.call("C_UpperChest")
	var torso := [[-0.30, a[3] * 0.7], [0.0, a[3]], [0.33, a[1]], [0.74, a[0]], [0.97, a[0] * 0.35 + a[9] * 0.5], [1.08, a[9]], [1.22, 0.0]]
	var arms := [[0.0, a[4]], [0.22, a[5]], [0.46, a[5] * 0.45], [0.62, a[6]], [0.92, a[6] * 0.2], [1.0, 0.0]]
	var legs := [[0.0, a[7]], [0.25, a[7]], [0.5, a[7] * 0.4], [0.66, a[8]], [0.92, a[8] * 0.15], [0.97, 0.0]]
	var out := ArrayMesh.new()
	for s in mesh.get_surface_count():
		var arr := mesh.surface_get_arrays(s)
		var mt := mesh.surface_get_material(s)
		if mt == null or not str(mt.resource_name) in ["HairBack", "Shoes"]:
			var vs: PackedVector3Array = arr[Mesh.ARRAY_VERTEX]
			var skin := mt != null and str(mt.resource_name) == "BodySkin"
			for i in vs.size():
				var p := vs[i]
				var ax := absf(p.x)
				var d := Vector3.ZERO
				var t := (p.y - hips.y) / (neck.y - hips.y)
				# --- badan
				var wa := smoothstep(arm.x * 0.92, arm.x * 1.22, ax) if t > 0.45 else 0.0
				var wl := smoothstep(leg.y + 0.02, leg.y - 0.10, p.y) if t < 0.2 else 0.0
				var amt := _ramp(torso, t)
				var r := Vector2(p.x, p.z + 0.012)
				if r.length() > 0.004 and t < 1.22:
					var dr := r.normalized()
					var front := clampf(dr.y, 0.0, 1.0)
					var k := amt * (1.0 if dr.y > -0.2 else 0.62)
					k += a[2] * front * front * exp(-pow((t - 0.27) / 0.25, 2.0))
					d += Vector3(dr.x, 0, dr.y) * k * (1.0 - wa) * (1.0 - wl)
				if a[10] > 0.0 and p.z > 0.0 and wa < 1.0:
					# otot dada
					var q := Vector2((ax - arm.x * 0.50) / 0.075, (p.y - chest.y - 0.005) / 0.055)
					d.z += a[10] * exp(-q.length_squared()) * (1.0 - wa)
				# --- lengan
				if wa > 0.0:
					var u := (ax - arm.x) / (hand.x - arm.x)
					var rr := Vector2(p.y - arm.y, p.z - arm.z)
					if rr.length() > 0.004:
						var dq := rr.normalized() * _ramp(arms, u) * wa
						d += Vector3(0, dq.x, dq.y)
				# --- kaki
				if wl > 0.0:
					var v := (leg.y - p.y) / (leg.y - foot.y)
					var lx := lerpf(leg.x, foot.x, clampf(v, 0.0, 1.0)) * signf(p.x)
					var rl := Vector2(p.x - lx, p.z - lerpf(leg.z, foot.z, clampf(v, 0.0, 1.0)))
					if rl.length() > 0.004:
						var dl := rl.normalized() * _ramp(legs, v) * wl
						d += Vector3(dl.x, 0, dl.y)
				if skin and t > 0.22 and t < 0.92 and ax < arm.x * 1.35:
					d *= 0.35           # kulit di balik baju tidak menembus kain
				vs[i] = p + d
			arr[Mesh.ARRAY_VERTEX] = vs
		out.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr, [], {}, mesh.surface_get_format(s) & Mesh.ARRAY_FLAG_USE_8_BONE_WEIGHTS)
		out.surface_set_material(s, mt)
	_cache[id] = out
	return out

# ---------------------------------------------------------------------------
# Kumis & jenggot: potongan kulit wajah di sekitar mulut, dirapatkan jaringnya lalu ditebalkan
# ---------------------------------------------------------------------------

const BEARDS := ["NONE", "MUSTACHE", "GOATEE", "STUBBLE", "FULL", "LONG"]

static func beard(key: String, face: MeshInstance3D, head: Transform3D, kind: String, shape: Dictionary, names: Dictionary) -> ArrayMesh:
	var id := "beard|%s|%s|%s" % [key, kind, shape]
	if _cache.has(id):
		return _cache[id]
	var mesh := face.mesh as ArrayMesh
	var lip := Vector3.ZERO
	var tris: Array = []
	for s in mesh.get_surface_count():
		var mt := mesh.surface_get_material(s)
		var nm := str(mt.resource_name) if mt else ""
		if nm != "Mouth" and nm != "FaceSkin":
			continue
		var arr := mesh.surface_get_arrays(s)
		var vs: PackedVector3Array = arr[Mesh.ARRAY_VERTEX]
		if nm == "Mouth":
			var bb := AABB(vs[0], Vector3.ZERO)
			for v in vs:
				bb = bb.expand(v)
			lip = Vector3(0, bb.end.y - 0.006, bb.end.z)
			continue
		var bs: Array = [] if DisplayServer.get_name() == "headless" else mesh.surface_get_blend_shape_arrays(s)
		var rel := mesh.blend_shape_mode == Mesh.BLEND_SHAPE_MODE_RELATIVE
		for k in shape:
			if names.has(k) and int(names[k]) < bs.size() and absf(shape[k]) > 0.01:
				var b: PackedVector3Array = bs[names[k]][Mesh.ARRAY_VERTEX]
				for i in vs.size():
					vs[i] += (b[i] if rel else b[i] - vs[i]) * float(shape[k])
		var ns: PackedVector3Array = arr[Mesh.ARRAY_NORMAL]
		var ix: PackedInt32Array = arr[Mesh.ARRAY_INDEX]
		for i in range(0, ix.size(), 3):
			tris.append([vs[ix[i]], vs[ix[i + 1]], vs[ix[i + 2]], ns[ix[i]], ns[ix[i + 1]], ns[ix[i + 2]]])
	# jarak ke tepi bentuk (positif = di dalam), dalam meter
	var inside := func(p: Vector3) -> float:
		var x := absf(p.x)
		var y := p.y - lip.y
		var hole := (Vector2(x / 0.024, (y + 0.004) / 0.0085).length() - 1.0) * 0.0085
		var arc := y + x * x * 7.0         # ujung kumis turun
		var mus := minf(minf(arc - 0.0035, 0.0165 - x * 0.24 - arc), 0.033 - x)
		match kind:
			"MUSTACHE":
				return mus
			"GOATEE":
				return maxf(mus, minf(minf(-y - 0.008, 0.021 - x), p.z - lip.z + 0.045))
			_:
				var line := -0.001 + maxf(x - 0.030, 0.0) * 0.50 + smoothstep(0.060, 0.074, x) * 0.030
				return maxf(mus, minf(minf(line - y, hole), p.z - (lip.z - 0.105)))
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var inv := head.affine_inverse()
	var chin := INF
	for t in tris:
		for i in 3:
			if absf(t[i].x) < 0.02:
				chin = minf(chin, t[i].y)
	var put := func(p: Vector3, n: Vector3) -> void:
		var e: float = maxf(inside.call(p), 0.0)
		var full: float = {"MUSTACHE": 0.0034, "GOATEE": 0.0040, "STUBBLE": 0.0}.get(kind, 0.0055)
		var q := p + n * (0.0009 + minf(e * 0.6, full))
		# UV: helai rambut memancar dari bawah hidung ke dagu dan rahang; UV2.x = jarak ke tepi (mm) untuk ujung helai
		if p.y - lip.y > -0.004 and absf(p.x) < 0.036:
			st.set_uv(Vector2((p.y - lip.y) * 26.0 + absf(p.x) * 7.0, 0.35 + absf(p.x) * 9.0))
		else:
			st.set_uv(Vector2(atan2(p.x, p.z - lip.z + 0.075) * 1.9, 0.30 + clampf((lip.y + 0.03 - p.y) * 6.0, 0.0, 0.6)))
		st.set_uv2(Vector2(float(inside.call(p)) * 1000.0, 0.0))
		if kind in ["LONG", "GOATEE"]:
			# ujung dagu ditarik ke bawah menjadi runcing
			var low := smoothstep(lip.y - 0.018, chin, p.y) * smoothstep(0.050, 0.0, absf(p.x)) * smoothstep(lip.z - 0.075, lip.z - 0.02, p.z)
			q.y -= low * (0.085 if kind == "LONG" else 0.022)
			q.z += low * 0.012
			q.x *= 1.0 - low * 0.35
		st.set_normal(n)
		st.add_vertex(inv * q)
	var stack: Array = []
	for t in tris:
		stack.append([t, 0])
	while not stack.is_empty():
		var it: Array = stack.pop_back()
		var t: Array = it[0]
		var e0: float = inside.call(t[0])
		var e1: float = inside.call(t[1])
		var e2: float = inside.call(t[2])
		var size: float = maxf(t[0].distance_to(t[1]), maxf(t[1].distance_to(t[2]), t[2].distance_to(t[0])))
		if maxf(e0, maxf(e1, e2)) < -size:
			continue
		if it[1] < 3 and size > 0.0035 and (minf(e0, minf(e1, e2)) < 0.004 or size > 0.012):
			var m01: Vector3 = (t[0] + t[1]) * 0.5
			var m12: Vector3 = (t[1] + t[2]) * 0.5
			var m20: Vector3 = (t[2] + t[0]) * 0.5
			var n01: Vector3 = (t[3] + t[4]).normalized()
			var n12: Vector3 = (t[4] + t[5]).normalized()
			var n20: Vector3 = (t[5] + t[3]).normalized()
			for q in [[t[0], m01, m20, t[3], n01, n20], [m01, t[1], m12, n01, t[4], n12], [m20, m12, t[2], n20, n12, t[5]], [m01, m12, m20, n01, n12, n20]]:
				stack.append([q, it[1] + 1])
			continue
		if maxf(e0, maxf(e1, e2)) < 0.0:
			continue
		for i in 3:
			put.call(t[i], t[3 + i])
	var out := st.commit()
	_cache[id] = out
	return out
