extends RefCounted
## Model pakaian dasar: atasan (tanktop, tanpa lengan, lengan pendek, lengan panjang), bawahan (celana panjang, celana pendek,
## rok) dan terusan. Kain badan dan lengan dipotong dari permukaan kulit badan yang sama (bobot tulang ikut), jadi selalu pas
## di semua bentuk badan; rok dibuat sebagai corong berlipit yang mengikuti pinggul dan paha.
## "DEFAULT" = baju bawaan model.

const TOPS := ["DEFAULT", "TANK", "SLEEVELESS", "SHORT", "LONG"]
const BOTTOMS := ["DEFAULT", "TROUSERS", "SHORTS", "SKIRT", "LONG_SKIRT", "DRESS", "LONG_DRESS"]
const SKIRTS := ["SKIRT", "LONG_SKIRT", "DRESS", "LONG_DRESS"]

const CODE := """
shader_type spatial;
render_mode cull_disabled, specular_disabled;
uniform vec3 cloth : source_color = vec3(0.3);
uniform vec3 trim : source_color = vec3(0.9, 0.8, 0.5);
uniform vec3 gear : source_color = vec3(1.0);
uniform float trim_w = 0.010;
uniform float pleat = 0.0;
// potongan kain: jenis 0 = pakai COLOR.r (rok), 1 = atasan, 2 = tanktop, 3 = bawahan; tepinya dihitung per piksel dari letak rest
uniform int cut = 0;
uniform vec4 ca;      // x lengan, y dada, y leher, batas lengan
uniform vec4 cb;      // y ketiak, y kelim, y bawah, y pinggang
uniform vec3 cap_a[4];
uniform vec3 cap_b[4];
uniform vec4 cap_r = vec4(0.0);
varying float e;
varying vec2 q;
float cloth_edge(vec2 p) {
	float ax = abs(p.x);
	if (cut == 3) return min(cb.w - p.y, p.y - cb.z);
	if (p.y < cb.x) return p.y - cb.y;
	float col = ca.z - 0.022 + 0.05 * smoothstep(ca.x * 0.25, ca.x * 0.7, ax);
	if (cut == 2) {
		float st = smoothstep(ca.x * 0.30, ca.x * 0.50, ax) * smoothstep(ca.x * 1.02, ca.x * 0.84, ax);
		col = mix(ca.y + (ax < ca.x * 0.6 ? 0.030 : -0.020), ca.z + 0.04, st);
	}
	return min(ca.w - ax, (col - p.y) * 0.8);
}
// rok terdorong keluar oleh paha dan betis (kapsul tulang dikirim tiap frame), jadi kaki tidak menembus kain
void vertex() {
	e = COLOR.r * 0.255;
	q = UV;
	if (cap_r.x > 0.0) {
		vec3 dir = normalize(vec3(NORMAL.x, NORMAL.y * 0.35, NORMAL.z) + vec3(0.0, 1e-4, 0.0));
		float push = 0.0;
		for (int i = 0; i < 4; i++) {
			vec3 ab = cap_b[i] - cap_a[i];
			float l2 = max(dot(ab, ab), 1e-6);
			vec3 av = VERTEX - cap_a[i];
			float h = dot(av, ab) / l2;
			if (h < -0.05 || h > 1.05) continue;
			vec3 dp = av - ab * h;
			vec3 np = dir - ab * (dot(dir, ab) / l2);
			float A = max(dot(np, np), 0.05);
			float B = dot(dp, np);
			float D = B * B - A * (dot(dp, dp) - cap_r[i] * cap_r[i]);
			if (D > 0.0) push = max(push, (-B + sqrt(D)) / A);
		}
		VERTEX += dir * clamp(push, 0.0, 0.30);
	}
}
void fragment() {
	vec3 n = normalize(FRONT_FACING ? NORMAL : -NORMAL);
	float d = cut > 0 ? cloth_edge(UV2) : e;
	if (cut > 0 && d < 0.0) discard;
	// lipatan kain halus supaya tidak terlihat seperti cat
	float w = sin(q.y * 46.0 + sin(q.x * 21.0) * 1.8) * 0.5 + sin(q.y * 27.0 - q.x * 33.0) * 0.5;
	float fold = smoothstep(0.1, 1.0, w) * 0.05 - smoothstep(0.1, 1.0, -w) * 0.07;
	if (pleat > 0.0) fold = (abs(fract(q.x * pleat) - 0.5) * 2.0 - 0.55) * 0.34;
	float t = 1.0 - smoothstep(trim_w - 0.0008, trim_w + 0.0008, d);
	float seam = smoothstep(0.0016, 0.0, abs(d - trim_w - 0.004)) * 0.25;
	vec3 c = mix(cloth * gear, trim, t) * (0.78 + 0.30 * smoothstep(-0.4, 0.9, n.y) + fold - seam);
	c += c * pow(1.0 - clamp(n.z, 0.0, 1.0), 3.0) * 0.25;
	ALBEDO = FRONT_FACING ? c : c * 0.45;
	ROUGHNESS = 1.0;
}
void light() {
	float n = dot(NORMAL, LIGHT);
	DIFFUSE_LIGHT += (0.05 + 0.28 * smoothstep(-0.12, 0.25, n)) * ATTENUATION * LIGHT_COLOR / PI;
}
"""
static var _shader: Shader = null
static var _cache := {}

static func mat(col: Color, pleat := 0.0) -> ShaderMaterial:
	if _shader == null:
		_shader = Shader.new()
		_shader.code = CODE
	var m := ShaderMaterial.new()
	m.shader = _shader
	m.set_shader_parameter("cloth", col)
	m.set_shader_parameter("trim", col.darkened(0.45) if col.get_luminance() > 0.45 else col.lightened(0.55).lerp(Color("d8b45a"), 0.45))
	m.set_shader_parameter("pleat", pleat)
	return m

## Semua potongan kain untuk pilihan [top] / [bottom]; kosong = pakai baju bawaan.
static func make(key: String, sk: Skeleton3D, body: MeshInstance3D, top: String, bottom: String, col: Color, col2: Color) -> Array:
	var out := []
	var dress := bottom in ["DRESS", "LONG_DRESS"]
	if top != "DEFAULT" or dress:
		# di atas rok, atasan dimasukkan ke pinggang
		out.append(_node(body, _shell(key, sk, body, (top if top != "DEFAULT" else "SLEEVELESS") + ("+" if bottom in SKIRTS else "")), mat(col), "Cloth_Top"))
	if bottom != "DEFAULT":
		if bottom in SKIRTS:
			out.append(_node(body, _shell(key, sk, body, "LEGGING" if bottom.begins_with("LONG") else "UNDER"), mat(Color("23252d")), "Cloth_Under"))
			out.append(_node(body, _skirt(key, sk, body, bottom), mat(col if dress else col2, 26.0), "Cloth_Skirt"))
		else:
			out.append(_node(body, _shell(key, sk, body, bottom), mat(col2), "Cloth_Bottom"))
	return out

## Kirim letak paha dan betis ke kain rok.
static func legs(m: ShaderMaterial, sk: Skeleton3D, girth: float) -> void:
	var a := []
	var b := []
	for e in [["L_UpperLeg", "L_LowerLeg"], ["R_UpperLeg", "R_LowerLeg"], ["L_LowerLeg", "L_Foot"], ["R_LowerLeg", "R_Foot"]]:
		a.append(sk.get_bone_global_pose(sk.find_bone("J_Bip_" + e[0])).origin)
		b.append(sk.get_bone_global_pose(sk.find_bone("J_Bip_" + e[1])).origin)
	m.set_shader_parameter("cap_a", a)
	m.set_shader_parameter("cap_b", b)
	m.set_shader_parameter("cap_r", Vector4(0.088 + girth, 0.088 + girth, 0.066 + girth, 0.066 + girth))

static func _node(body: MeshInstance3D, mesh: ArrayMesh, m: Material, nm: String) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.name = nm
	mi.mesh = mesh
	mi.skin = body.skin
	mi.extra_cull_margin = 1.0
	if mesh.has_meta("cut"):
		for k in mesh.get_meta("cut"):
			m.set_shader_parameter(k, mesh.get_meta("cut")[k])
	mi.material_override = m
	body.get_parent().add_child(mi)
	mi.skeleton = body.skeleton
	return mi

static func _bones(sk: Skeleton3D) -> Dictionary:
	var d := {}
	for b in ["C_Hips", "C_Chest", "C_UpperChest", "C_Neck", "L_UpperArm", "L_LowerArm", "L_Hand", "L_UpperLeg", "L_LowerLeg", "L_Foot"]:
		d[b] = sk.get_bone_global_rest(sk.find_bone("J_Bip_" + b)).origin
	return d

static func _skin_surface(body: MeshInstance3D) -> Array:
	for s in body.mesh.get_surface_count():
		if str(body.mesh.surface_get_material(s).resource_name) == "BodySkin":
			return body.mesh.surface_get_arrays(s)
	return []

static func _shell(key: String, sk: Skeleton3D, body: MeshInstance3D, part: String) -> ArrayMesh:
	var id := key + "|" + part
	if _cache.has(id):
		return _cache[id]
	var tuck := part.ends_with("+")
	part = part.trim_suffix("+")
	var j := _bones(sk)
	var hips: Vector3 = j["C_Hips"]
	var arm: Vector3 = j["L_UpperArm"]
	var elbow: Vector3 = j["L_LowerArm"]
	var hand: Vector3 = j["L_Hand"]
	var leg: Vector3 = j["L_UpperLeg"]
	var knee: Vector3 = j["L_LowerLeg"]
	var foot: Vector3 = j["L_Foot"]
	var neck: Vector3 = j["C_Neck"]
	var chest: Vector3 = j["C_UpperChest"]
	var upper := part in ["TANK", "SLEEVELESS", "SHORT", "LONG"]
	var x1: float = {"TANK": arm.x * 0.98, "SLEEVELESS": arm.x + 0.022, "SHORT": lerpf(arm.x, elbow.x, 0.62), "LONG": hand.x - 0.012}.get(part, 9.0)
	var hem := hips.y + (0.055 if tuck else -0.055)
	var pit := arm.y - 0.085      # di bawah ini tidak ada lengan: lebar badan tidak dibatasi
	var low: float = {"TROUSERS": foot.y + 0.015, "SHORTS": lerpf(leg.y, knee.y, 0.50), "UNDER": lerpf(leg.y, knee.y, 0.32), "LEGGING": lerpf(knee.y, foot.y, 0.25)}.get(part, 0.0)
	var waist := hips.y + 0.075
	# batas atas atasan: leher bundar; tanktop lebih rendah dengan tali di bahu
	var collar := func(ax: float) -> float:
		if part == "TANK":
			var strap := smoothstep(arm.x * 0.30, arm.x * 0.52, ax) * smoothstep(arm.x * 1.02, arm.x * 0.84, ax)
			return lerpf(chest.y + (0.030 if ax < arm.x * 0.6 else -0.020), neck.y + 0.04, strap)
		return neck.y - 0.022 + 0.05 * smoothstep(arm.x * 0.25, arm.x * 0.7, ax)
	var edge := func(p: Vector3) -> float:
		var ax := absf(p.x)
		if upper:
			if p.y < pit:
				return p.y - hem
			return minf(x1 - ax, float(collar.call(ax)) - p.y)
		if ax > arm.x * 1.3 and p.y > waist - 0.05:
			return -1.0
		return minf(waist - p.y, p.y - low)
	var P := PackedVector3Array()
	var N := PackedVector3Array()
	var C := PackedColorArray()
	var T := PackedVector2Array()
	var T2 := PackedVector2Array()
	var B := PackedInt32Array()
	var W := PackedFloat32Array()
	var I := PackedInt32Array()
	var a := _skin_surface(body)
	var v: PackedVector3Array = a[Mesh.ARRAY_VERTEX]
	var nr: PackedVector3Array = a[Mesh.ARRAY_NORMAL]
	var bn: PackedInt32Array = a[Mesh.ARRAY_BONES]
	var wt: PackedFloat32Array = a[Mesh.ARRAY_WEIGHTS]
	var ix: PackedInt32Array = a[Mesh.ARRAY_INDEX]
	var per := bn.size() / v.size()
	var sm := {}
	var inside := PackedByteArray()
	inside.resize(v.size())
	for i in v.size():
		inside[i] = 1 if float(edge.call(v[i])) > 0.0 else 0
		var k := (v[i] * 2000.0).round()
		sm[k] = (sm.get(k, Vector3.ZERO) as Vector3) + nr[i]
	var map := {}
	for t in range(0, ix.size(), 3):
		if inside[ix[t]] + inside[ix[t + 1]] + inside[ix[t + 2]] == 0:
			continue
		for q in 3:
			var i := ix[t + q]
			if not map.has(i):
				map[i] = P.size()
				var p := v[i]
				var ax := absf(p.x)
				var n: Vector3 = (sm[(p * 2000.0).round()] as Vector3).normalized()
				var off := 0.0095
				if upper:
					off += 0.004 * smoothstep(chest.y - 0.02, hem, p.y) if p.y < pit else 0.0
					if part == "SHORT":
						off += 0.011 * smoothstep(arm.x, x1, ax)
					elif part == "LONG":
						off += 0.006 * smoothstep(arm.x, elbow.x, ax) - 0.004 * smoothstep(hand.x - 0.06, hand.x, ax)
				else:
					off = lerpf(0.0035, 0.0075, smoothstep(waist, hem - 0.03, p.y))
					if part == "TROUSERS":
						off += 0.012 * smoothstep(leg.y, knee.y, p.y)
					elif part == "SHORTS":
						off += 0.012 * smoothstep(leg.y, low, p.y)
					elif part in ["UNDER", "LEGGING"]:
						off = 0.002
				T2.append(Vector2(p.x, p.y))
				P.append(p + n * off)
				N.append(n)
				C.append(Color(clampf(maxf(float(edge.call(p)), 0.0) / 0.255, 0.0, 1.0), 0, 0))
				T.append(Vector2(p.x + p.z * 0.6, p.y) if p.y < pit or not upper else Vector2(p.z, p.x))
				for w in 4:
					B.append(bn[i * per + w])
					W.append(wt[i * per + w])
			I.append(map[i])
	_cache[id] = _commit(P, N, C, T, B, W, I, T2)
	_cache[id].set_meta("cut", {"cut": (2 if part == "TANK" else 1) if upper else 3, "ca": Vector4(arm.x, chest.y, neck.y, x1), "cb": Vector4(pit, hem, low, waist)})
	return _cache[id]

static func _commit(P, N, C, T, B, W, I, T2 = null) -> ArrayMesh:
	var arr := []
	arr.resize(Mesh.ARRAY_MAX)
	arr[Mesh.ARRAY_VERTEX] = P
	arr[Mesh.ARRAY_NORMAL] = N
	arr[Mesh.ARRAY_COLOR] = C
	arr[Mesh.ARRAY_TEX_UV] = T
	if T2 != null:
		arr[Mesh.ARRAY_TEX_UV2] = T2
	arr[Mesh.ARRAY_BONES] = B
	arr[Mesh.ARRAY_WEIGHTS] = W
	arr[Mesh.ARRAY_INDEX] = I
	var out := ArrayMesh.new()
	out.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
	return out

## Nomor tulang di skin (bukan di skeleton) untuk bobot buatan sendiri.
static func _bind(body: MeshInstance3D, sk: Skeleton3D, bone: String) -> int:
	var b := sk.find_bone("J_Bip_" + bone)
	for i in body.skin.get_bind_count():
		if body.skin.get_bind_name(i) == StringName("J_Bip_" + bone) or body.skin.get_bind_bone(i) == b:
			return i
	return 0

static func _skirt(key: String, sk: Skeleton3D, body: MeshInstance3D, kind: String) -> ArrayMesh:
	var id := key + "|" + kind
	if _cache.has(id):
		return _cache[id]
	var j := _bones(sk)
	var hips: Vector3 = j["C_Hips"]
	var knee: Vector3 = j["L_LowerLeg"]
	var foot: Vector3 = j["L_Foot"]
	var long := kind in ["LONG_SKIRT", "LONG_DRESS"]
	var y0 := hips.y + 0.085
	var y1 := foot.y + 0.10 if long else lerpf(hips.y, knee.y, 0.72)
	# lebar badan di tiap ketinggian (tanpa lengan)
	var vs: PackedVector3Array = _skin_surface(body)[Mesh.ARRAY_VERTEX]
	var size_at := func(y: float) -> Array:
		var mx := 0.02
		var zf := 0.0
		var zb := 0.0
		for p in vs:
			if absf(p.y - y) < 0.022 and absf(p.x) < 0.30:
				mx = maxf(mx, absf(p.x))
				zf = maxf(zf, p.z)
				zb = minf(zb, p.z)
		return [mx, zf, zb]
	var w0: Array = size_at.call(y0)
	var w1: Array = size_at.call(hips.y - 0.02)
	for dy in [0.05, 0.08, 0.11]:
		var w2: Array = size_at.call(hips.y - dy)
		w1 = [maxf(w1[0], w2[0]), maxf(w1[1], w2[1]), minf(w1[2], w2[2])]
	var NU := 60
	var NV := 12 if long else 8
	var bind := [_bind(body, sk, "C_Hips"), _bind(body, sk, "L_UpperLeg"), _bind(body, sk, "R_UpperLeg"), _bind(body, sk, "L_LowerLeg"), _bind(body, sk, "R_LowerLeg")]
	var P := PackedVector3Array()
	var C := PackedColorArray()
	var T := PackedVector2Array()
	var B := PackedInt32Array()
	var W := PackedFloat32Array()
	var I := PackedInt32Array()
	var ln := y0 - y1
	for r in NV + 1:
		var t := r / float(NV)
		var y := lerpf(y0, y1, t)
		var d := y0 - y
		var k := smoothstep(0.0, 0.125, d)
		var flare := maxf(d - 0.12, 0.0) * (0.30 if long else 0.46)
		for c in NU + 1:
			var a := c * TAU / NU
			var s := sin(a)
			var z := cos(a)
			var rx := lerpf(float(w0[0]), float(w1[0]), k) + 0.022 + flare
			var rz := lerpf(float(w0[1]) if z > 0.0 else -float(w0[2]), float(w1[1]) if z > 0.0 else -float(w1[2]), k) + (0.022 if z > 0.0 else 0.020 + 0.014 * k) + flare * 0.85
			var pl := 1.0 + 0.045 * t * (1.0 if c % 2 == 0 else -1.0)
			P.append(Vector3(s * rx * pl, y, z * rz * pl))
			C.append(Color(clampf(minf(y0 - y, (1.0 - t) * ln) / 0.255, 0.0, 1.0), 0, 0))
			T.append(Vector2(c / float(NU), y))
			# makin ke bawah makin ikut paha; tengah dibagi dua kaki
			var lw := smoothstep(0.02, 0.30, d) * 0.80
			var side := smoothstep(-0.10, 0.10, s * rx)
			var low := smoothstep(knee.y + 0.05, knee.y - 0.16, y) * 0.55 if long else 0.0
			var wl := lw * side
			var wr := lw * (1.0 - side)
			var w4 := [1.0 - lw, wl * (1.0 - low), wr * (1.0 - low), (wl if side > 0.5 else wr) * low]
			var tot: float = w4[0] + w4[1] + w4[2] + w4[3]
			B.append_array(PackedInt32Array([bind[0], bind[1], bind[2], bind[3] if side > 0.5 else bind[4]]))
			for q in w4:
				W.append(q / tot)
	for r in NV:
		for c in NU:
			var q := r * (NU + 1) + c
			for o in [q, q + 1, q + NU + 1, q + 1, q + NU + 2, q + NU + 1]:
				I.append(o)
	var N := PackedVector3Array()
	N.resize(P.size())
	for t in range(0, I.size(), 3):
		var n := (P[I[t + 1]] - P[I[t]]).cross(P[I[t + 2]] - P[I[t]])
		for q in 3:
			N[I[t + q]] += n
	for r in NV + 1:      # sambungan lingkar
		var n2 := N[r * (NU + 1)] + N[r * (NU + 1) + NU]
		N[r * (NU + 1)] = n2
		N[r * (NU + 1) + NU] = n2
	for i in N.size():
		N[i] = N[i].normalized()
		if N[i].dot(Vector3(P[i].x, 0, P[i].z)) < 0.0:
			N[i] = -N[i]
	_cache[id] = _commit(P, N, C, T, B, W, I)
	return _cache[id]
