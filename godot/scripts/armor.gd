extends RefCounted
## Perlengkapan zirah untuk badan VRoid: helm, pelat dada, pauldron, sarung tangan, sepatu.
## Pelat dada, sarung tangan, dan sepatu adalah kulit luar yang diambil dari permukaan badan itu sendiri
## (digeser keluar sepanjang normal, bobot tulang ikut), jadi selalu pas dan bergerak bersama badan.
## Helm, pauldron, dan hiasan dibentuk di sini lalu dipasang ke tulang.

const PARTS := ["HEAD", "ARMOR", "PAULDRON", "GLOVES", "BOOTS"]
## warna logam & hiasan per kelangkaan: [pelat, hiasan, pendar hiasan]
const METAL := {
	"COMMON": [Color("8f98a6"), Color("5a4634"), 0.0], "RARE": [Color("5f8fd6"), Color("d9e6f5"), 0.0],
	"EPIC": [Color("7a55c4"), Color("e6c25a"), 0.15], "LEGENDARY": [Color("e0a63a"), Color("fff2c9"), 0.3],
	"MYTH": [Color("a8242e"), Color("ffcf5a"), 0.5], "GOD": [Color("f0ecdf"), Color("ffd24a"), 0.8],
}
const Weapons = preload("res://scripts/weapons.gd")
## Kunci warna satu barang: "KELANGKAAN#WARNA#MOTIF". Warna mengikuti nama barang (Weapons.NAMED), motif ukirannya 0-6.
static func tone(look: Dictionary, slot: String) -> String:
	var r := str(look.get(slot, "COMMON"))
	var id := str(look.get("id:" + slot, ""))
	return tone_of(id, r)

static func tone_of(id: String, r: String) -> String:
	if id == "":
		return r
	var ni := Weapons.name_index(id)
	return "%s#%s#%d" % [r, Weapons.theme_of(id, r) if ni >= 0 or WORDED.call(id) else "", (ni if ni >= 0 else absi(id.hash())) % 7]

static var WORDED := func(id: String) -> bool:
	for w in Weapons.WORDS:
		if id.contains(w[0]):
			return true
	return false

static func metal(r: String) -> Array:
	var b: Array = METAL.get(r.get_slice("#", 0), METAL["COMMON"])
	var th := r.get_slice("#", 1) if r.contains("#") else ""
	if th == "":
		return b
	var t := Weapons.colors(th)
	return [Color.html(t[0]), Color.html(t[2]) if Color.html(t[2]).get_luminance() > 0.35 else Color.html(t[1]), b[2]]

## Bentuk helm menurut kelas; kelas berhelm besi punya beberapa model.
static func helm_of(cls: String, id := "") -> String:
	var base := str(HELM.get(cls, "wing"))
	var ni := Weapons.name_index(id)
	if ni >= 0 and base in ["sallet", "wing"]:
		return ["sallet", "wing", "feather", "horn"][(ni + (1 if base == "wing" else 0)) % 4]
	return base

const HELM := {"KNIGHT": "sallet", "SWORDSMAN": "wing", "ARCHER": "feather", "ASSASSIN": "hood", "CLERIC": "tiara", "MAGE": "hat", "TANK": "sallet", "FIGHTER": "wing", "RANGER": "feather"}

const CODE := """
shader_type spatial;
render_mode cull_disabled, specular_disabled;
uniform vec3 plate : source_color = vec3(0.6);
uniform vec3 trim : source_color = vec3(0.9, 0.7, 0.3);
uniform float glow = 0.0;
uniform float cloth = 0.0;
uniform float trim_w = 0.012;
uniform float lame = 0.0;
uniform int motif = 0;
varying float e;
void vertex() { e = COLOR.r * 0.255; }
// ukiran pelat: 1 kawung, 2 sisik, 3 parang, 4 paku keling, 5 ceplok bintang, 6 garis tegak. UV dalam meter.
float carve(vec2 p) {
	if (motif == 1) {
		vec2 c = fract(p / 0.034) - 0.5;
		float a = length(c - vec2(0.25, 0.25)), b = length(c + vec2(0.25, 0.25)), d = length(c - vec2(0.25, -0.25)), f = length(c - vec2(-0.25, 0.25));
		return smoothstep(0.035, 0.0, abs(min(min(a, b), min(d, f)) - 0.20));
	}
	if (motif == 2) {
		vec2 q = p / vec2(0.022, 0.018);
		q.x += 0.5 * mod(floor(q.y), 2.0);
		vec2 c = fract(q) - vec2(0.5, 1.0);
		return smoothstep(0.10, 0.0, abs(length(c * vec2(1.0, 0.9)) - 0.52));
	}
	if (motif == 3) {
		float k = fract((p.x + p.y * 1.1) / 0.045);
		float w = 0.14 * sin((p.x - p.y) / 0.0062);
		return smoothstep(0.10, 0.02, abs(k - 0.5 + w * 0.5));
	}
	if (motif == 4) {
		vec2 c = (fract(p / 0.026) - 0.5) * 0.026;
		return smoothstep(0.0048, 0.0030, length(c));
	}
	if (motif == 5) {
		vec2 c = fract(p / 0.040) - 0.5;
		float r = length(c), a = atan(c.y, c.x);
		return smoothstep(0.05, 0.0, abs(r - 0.24 - 0.10 * cos(a * 8.0)));
	}
	if (motif == 6)
		return smoothstep(0.16, 0.04, abs(fract(p.x / 0.020) - 0.5));
	return 0.0;
}
void fragment() {
	vec3 n = normalize(FRONT_FACING ? NORMAL : -NORMAL);
	float up = n.y * 0.5 + 0.5;
	float is_trim = 1.0 - step(trim_w, e);
	vec3 base = mix(plate, trim, is_trim);
	float shade = mix(0.30 + 0.85 * smoothstep(0.15, 0.95, up), 0.55 + 0.5 * smoothstep(0.0, 1.0, up), cloth);
	if (lame > 0.0 && is_trim < 0.5) {
		float f = fract((e - trim_w) / lame);
		shade *= mix(0.55, 1.0, smoothstep(0.0, 0.14, f)) * mix(1.12, 1.0, smoothstep(0.14, 0.5, f));
	}
	float mk = motif > 0 && is_trim < 0.5 ? carve(UV) * (1.0 - 0.4 * cloth) * smoothstep(trim_w, trim_w + 0.006, e) : 0.0;
	base = mix(base, trim, mk * 0.55);
	vec3 c = base * shade * (1.0 + 0.10 * mk);
	float sp = pow(max(dot(n, normalize(vec3(-0.35, 0.62, 0.70))), 0.0), 22.0) + 0.45 * pow(max(dot(n, normalize(vec3(0.75, 0.15, 0.45))), 0.0), 14.0);
	c += mix(vec3(0.62), base, 0.35) * sp * (1.0 - cloth) * 0.75;
	c += base * pow(1.0 - clamp(n.z, 0.0, 1.0), 3.0) * 0.30;
	ALBEDO = FRONT_FACING ? c : c * 0.35;
	EMISSION = trim * is_trim * glow * 0.55;
	ROUGHNESS = 1.0;
}
void light() {
	DIFFUSE_LIGHT += (0.10 + 0.24 * smoothstep(-0.15, 0.3, dot(NORMAL, LIGHT))) * ATTENUATION * LIGHT_COLOR / PI;
}
"""
static var _shader: Shader = null
static var _shells := {}
static var _parts := {}

static func mat(r: String, cloth := 0.0, trim_w := 0.012, lame := 0.0) -> ShaderMaterial:
	if _shader == null:
		_shader = Shader.new()
		_shader.code = CODE
	var c := metal(r)
	var m := ShaderMaterial.new()
	m.shader = _shader
	m.set_shader_parameter("plate", (c[0] as Color).darkened(0.35) if cloth > 0.5 else c[0])
	m.set_shader_parameter("trim", c[1])
	m.set_shader_parameter("glow", c[2])
	m.set_shader_parameter("cloth", cloth)
	m.set_shader_parameter("trim_w", trim_w)
	m.set_shader_parameter("lame", lame)
	m.set_shader_parameter("motif", int(r.get_slice("#", 2)) if r.contains("#") else 0)
	return m

static func _enc(e: float) -> Color:
	return Color(clampf(e / 0.255, 0.0, 1.0), 0, 0)

# ---------------------------------------------------------------------------
# Kulit luar dari permukaan badan
# ---------------------------------------------------------------------------

## Daftar [mesh, skin] untuk bagian part dari MeshInstance badan mi.
static func shell(key: String, sk: Skeleton3D, mi: MeshInstance3D, part: String) -> ArrayMesh:
	var id := key + "|" + part
	if _shells.has(id):
		return _shells[id]
	var g := func(b: String) -> Vector3: return sk.get_bone_global_rest(sk.find_bone("J_Bip_" + b)).origin
	var hips: Vector3 = g.call("C_Hips")
	var chest: Vector3 = g.call("C_Chest")
	var neck: Vector3 = g.call("C_Neck")
	var arm: Vector3 = g.call("L_UpperArm")
	var elbow: Vector3 = g.call("L_LowerArm")
	var hand: Vector3 = g.call("L_Hand")
	var knee: Vector3 = g.call("L_LowerLeg")
	var foot: Vector3 = g.call("L_Foot")
	var y0 := lerpf(hips.y, chest.y, 0.20 if key.ends_with("|FAT") or key.ends_with("|CHUBBY") else 0.42)
	var y1 := neck.y - 0.028
	var x1 := arm.x * 0.96
	var gx := lerpf(elbow.x, hand.x, 0.30)
	var by := lerpf(foot.y, knee.y, 0.80)
	# jarak ke tepi potongan (positif = di dalam)
	var edge := func(p: Vector3) -> float:
		match part:
			"ARMOR": return minf(minf(p.y - y0, y1 - p.y), x1 - absf(p.x))
			"GLOVES": return absf(p.x) - gx
			_: return by - p.y
	var clampv := func(p: Vector3) -> Vector3:
		match part:
			"ARMOR": return Vector3(clampf(p.x, -x1, x1), clampf(p.y, y0, y1), p.z)
			"GLOVES": return Vector3(maxf(absf(p.x), gx) * signf(p.x), p.y, p.z)
			_: return Vector3(p.x, minf(p.y, by), p.z)
	var P := PackedVector3Array()
	var N := PackedVector3Array()
	var C := PackedColorArray()
	var T := PackedVector2Array()
	var B := PackedInt32Array()
	var W := PackedFloat32Array()
	var I := PackedInt32Array()
	for s in mi.mesh.get_surface_count():
		var nm := str(mi.mesh.surface_get_material(s).resource_name)
		if nm == "HairBack" or (part == "ARMOR" and nm != "Tops"):
			continue
		var a := mi.mesh.surface_get_arrays(s)
		var v: PackedVector3Array = a[Mesh.ARRAY_VERTEX]
		var nr: PackedVector3Array = a[Mesh.ARRAY_NORMAL]
		var bn: PackedInt32Array = a[Mesh.ARRAY_BONES]
		var wt: PackedFloat32Array = a[Mesh.ARRAY_WEIGHTS]
		var ix: PackedInt32Array = a[Mesh.ARRAY_INDEX]
		# normal halus per posisi supaya jahitan UV tidak terbuka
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
					var n: Vector3 = (sm[(v[i] * 2000.0).round()] as Vector3).normalized()
					var p: Vector3 = clampv.call(v[i])
					var off := 0.013
					if part == "GLOVES":
						# lengan baju lebar dirapatkan; jari hanya setipis sarung
						var ax := Vector2(p.y - elbow.y, p.z - lerpf(elbow.z, hand.z, clampf((absf(p.x) - elbow.x) / (hand.x - elbow.x), 0.0, 1.0)))
						if absf(p.x) < hand.x and ax.length() > 0.050:
							ax = ax.normalized() * 0.050
							p.y = elbow.y + ax.x
							p.z = lerpf(elbow.z, hand.z, clampf((absf(p.x) - elbow.x) / (hand.x - elbow.x), 0.0, 1.0)) + ax.y
						off = lerpf(0.012, 0.0028, smoothstep(hand.x - 0.02, hand.x + 0.05, absf(p.x)))
						if nm == "Tops":
							off += 0.003
					elif part == "BOOTS":
						off = 0.007 if nm == "Shoes" else 0.012
						if nm != "Shoes" and p.y > foot.y:
							var cx := signf(p.x) * lerpf(foot.x, knee.x, (p.y - foot.y) / (knee.y - foot.y))
							var cz := lerpf(foot.z, knee.z, (p.y - foot.y) / (knee.y - foot.y))
							var d := Vector2(p.x - cx, p.z - cz)
							var lim := lerpf(0.050, 0.068, (p.y - foot.y) / (knee.y - foot.y))
							if d.length() > lim:
								d = d.normalized() * lim
								p.x = cx + d.x
								p.z = cz + d.y
					P.append(p + n * off)
					N.append(n)
					C.append(_enc(maxf(float(edge.call(p)), 0.0)))
					match part:
						"ARMOR": T.append(Vector2(p.x if absf(n.z) > 0.35 else signf(p.x) * 0.16 + p.z, p.y))
						"GLOVES": T.append(Vector2(p.x, atan2(p.y - elbow.y, p.z - elbow.z) * 0.045))
						_: T.append(Vector2(atan2(p.x - signf(p.x) * foot.x, p.z - foot.z) * 0.055, p.y))
					for w in 4:
						B.append(bn[i * 4 + w])
						W.append(wt[i * 4 + w])
				I.append(map[i])
	var out: ArrayMesh = null
	if not I.is_empty():
		var arr := []
		arr.resize(Mesh.ARRAY_MAX)
		arr[Mesh.ARRAY_VERTEX] = P
		arr[Mesh.ARRAY_NORMAL] = N
		arr[Mesh.ARRAY_COLOR] = C
		arr[Mesh.ARRAY_TEX_UV] = T
		arr[Mesh.ARRAY_BONES] = B
		arr[Mesh.ARRAY_WEIGHTS] = W
		arr[Mesh.ARRAY_INDEX] = I
		out = ArrayMesh.new()
		out.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr)
	_shells[id] = out
	return out

# ---------------------------------------------------------------------------
# Bentuk kaku
# ---------------------------------------------------------------------------

## Permukaan dari fungsi f(u, v) -> [Vector3, jarak tepi]; nu × nv kotak.
static func surf(key: String, nu: int, nv: int, f: Callable, flip := false) -> ArrayMesh:
	if _parts.has(key):
		return _parts[key]
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for j in nv + 1:
		for i in nu + 1:
			var r: Array = f.call(float(i) / nu, float(j) / nv)
			st.set_color(_enc(r[1]))
			var q0: Vector3 = r[0]
			st.set_uv(Vector2(atan2(q0.x, q0.z) * maxf(Vector2(q0.x, q0.z).length(), 0.04), q0.y))
			st.add_vertex(r[0])
	for j in nv:
		for i in nu:
			var k := j * (nu + 1) + i
			for q in ([k, k + nu + 1, k + 1, k + 1, k + nu + 1, k + nu + 2] if flip else [k, k + 1, k + nu + 1, k + 1, k + nu + 2, k + nu + 1]):
				st.add_index(q)
	st.generate_normals()
	_parts[key] = st.commit()
	return _parts[key]

static func _at(sk: Skeleton3D, bone: String) -> BoneAttachment3D:
	var n := BoneAttachment3D.new()
	n.bone_name = "J_Bip_" + bone
	sk.add_child(n)
	return n

static func _add(p: Node3D, mesh: Mesh, m: Material, xf := Transform3D.IDENTITY) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = m
	mi.transform = xf
	p.add_child(mi)
	return mi

static func _gem(r: String) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	var c: Color = {"COMMON": Color("7fb0c8"), "RARE": Color("3fc3ff"), "EPIC": Color("d36bff"), "LEGENDARY": Color("ff5a3c"), "MYTH": Color("ffb03c"), "GOD": Color("6ff0ff")}.get(r.get_slice("#", 0), Color.WHITE)
	m.albedo_color = c
	m.emission_enabled = true
	m.emission = c
	m.emission_energy_multiplier = 0.7
	m.roughness = 0.2
	return m

static func _ball(r: float) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = r * 2.0
	s.radial_segments = 14
	s.rings = 7
	return s

const HC := Vector3(0, 0.100, -0.006)

## Kubah kepala: th(phi) = batas bawah (derajat dari ubun-ubun) untuk arah phi (0 = depan).
static func _dome(key: String, rad: Vector3, th: Callable, flare := 0.0, back := 0.0) -> ArrayMesh:
	return surf(key, 40, 14, func(u: float, v: float) -> Array:
		var phi := (u * 2.0 - 1.0) * PI
		var tm: float = deg_to_rad(float(th.call(absf(rad_to_deg(phi)))))
		var t := v * tm
		var d := Vector3(sin(t) * sin(phi), cos(t), sin(t) * cos(phi))
		var k := 1.0 + flare * pow(v, 6.0)
		var p := HC + Vector3(d.x * rad.x, d.y * rad.y, d.z * rad.z) * k
		var bk := clampf(-cos(phi), 0.0, 1.0) * sin(t)
		p.z -= back * bk * bk
		return [p, (1.0 - v) * tm * rad.x])

## Jambul dan bulu: warna hiasan barangnya, lebih terang dari pelat.
static func _plume(r: String) -> ShaderMaterial:
	var m := mat("MYTH" if r.get_slice("#", 0) in ["COMMON", "RARE", "GOD"] else r, 1.0, 0.0)
	if r.contains("#"):
		m.set_shader_parameter("plate", (metal(r)[1] as Color).darkened(0.1))
	m.set_shader_parameter("motif", 0)
	return m

static func helm(style: String, r: String, at: Node3D) -> void:
	var m := mat(r, 0.0, 0.011)
	match style:
		"sallet":
			_add(at, _dome("sallet", Vector3(0.121, 0.128, 0.134), func(p: float) -> float:
				return lerpf(60.0, 72.0, smoothstep(0.0, 38.0, p)) + 58.0 * smoothstep(40.0, 58.0, p), 0.07), m)
			# rusuk tengah & jambul
			_add(at, surf("crest", 16, 3, func(u: float, v: float) -> Array:
				var t := deg_to_rad(lerpf(58.0, -112.0, u))
				var w := sin(v * PI)
				var h := 0.008 + 0.016 * w
				return [HC + Vector3((v - 0.5) * 0.022, cos(t) * (0.128 + h - 0.006), sin(t) * (0.134 + h - 0.006)), 0.0]), m)
			_add(at, surf("plume", 14, 6, func(u: float, v: float) -> Array:
				var t := deg_to_rad(lerpf(20.0, -150.0, u))
				var hh := 0.012 + 0.085 * sin(minf(u * 1.25 + 0.12, 1.0) * PI * 0.5) * (1.0 - 0.25 * u)
				var rr := 0.138 + hh * v
				var z := sin(t) * rr - 0.05 * u * u * v
				return [HC + Vector3(sin(u * 9.0 + v * 2.0) * 0.004 * v, cos(t) * rr, z), 0.05 + 0.1 * v]), _plume(r))
		"wing", "feather", "horn":
			_add(at, _dome("half", Vector3(0.118, 0.124, 0.131), func(p: float) -> float:
				return 60.0 + 34.0 * smoothstep(20.0, 80.0, p) + 10.0 * smoothstep(110.0, 180.0, p), 0.03), m)
			_add(at, _ball(0.013), _gem(r), Transform3D(Basis.IDENTITY.scaled(Vector3(1, 1.5, 0.7)), HC + Vector3(0, 0.072, 0.113)))
			if style == "wing":
				for sd in [-1.0, 1.0]:
					for k in 3:
						var key := "wing%d%d" % [int(sd), k]
						_add(at, surf(key, 8, 2, func(u: float, v: float) -> Array:
							var ln := 0.155 - k * 0.032
							var w := (0.020 * (1.0 - u) + 0.003) * (v - 0.5) * 2.0
							var ang := 0.95 - k * 0.42
							var dir := Vector2(-cos(ang), sin(ang))
							var c := dir * ln * u + Vector2(-dir.y, dir.x) * (w + 0.018 * sin(u * PI) * 0.6)
							return [HC + Vector3(sd * (0.121 + 0.028 * u * u + k * 0.002), 0.018 + c.y - k * 0.006, 0.02 + c.x), 0.0 if v != 0.5 else 0.03], sd > 0.0), m)
			elif style == "horn":
				for sd in [-1.0, 1.0]:
					_add(at, surf("horn%d" % int(sd), 10, 12, func(u: float, v: float) -> Array:
						var a := u * TAU
						var rr := 0.021 * pow(1.0 - v, 0.8) + 0.001
						var c := Vector3(sd * (0.108 + 0.085 * sin(v * 1.9)), 0.045 + 0.13 * v * v, 0.02 + 0.03 * v)
						return [HC + c + Vector3(cos(a) * rr * (1.0 - v * 0.5), sin(a) * rr, sin(a) * rr * 0.2 + cos(a) * rr * 0.4), 0.0 if fmod(v * 12.0, 3.0) < 1.0 else 0.04], sd > 0.0), m)
			else:
				_add(at, surf("feather", 14, 2, func(u: float, v: float) -> Array:
					var w := 0.026 * sin(pow(u, 0.6) * PI) * (v - 0.5) * 2.0
					return [HC + Vector3(-0.108 - 0.03 * u, 0.035 + 0.16 * u - 0.10 * u * u + w * 0.7, 0.01 - 0.24 * u + w * 0.4), 0.06 if v != 0.5 else 0.0]), _plume(r))
		"hood":
			_add(at, _dome("hood", Vector3(0.128, 0.136, 0.140), func(p: float) -> float:
				return 50.0 + 34.0 * smoothstep(0.0, 42.0, p) + 62.0 * smoothstep(40.0, 66.0, p), 0.05, 0.045), mat(r, 1.0, 0.010))
		"tiara":
			_add(at, surf("tiara", 48, 2, func(u: float, v: float) -> Array:
				var phi := (u * 2.0 - 1.0) * PI
				var fr := pow(maxf(cos(phi), 0.0), 6.0)
				var y := 0.062 - 0.008 * cos(phi) + (v - 0.35) * (0.014 + 0.030 * fr)
				var k := sqrt(maxf(1.0 - pow(y / 0.128, 2.0), 0.05))
				return [HC + Vector3(sin(phi) * 0.120 * k, y, cos(phi) * 0.134 * k), 0.03]), m)
			_add(at, _ball(0.011), _gem(r), Transform3D(Basis.IDENTITY.scaled(Vector3(1, 1.5, 0.7)), HC + Vector3(0, 0.066, 0.119)))
			for sd in [-1.0, 1.0]:
				_add(at, _ball(0.006), _gem(r), Transform3D(Basis.IDENTITY, HC + Vector3(sd * 0.045, 0.062, 0.110)))

static func pauldron(r: String, sd: float, at: Node3D, size: float, cloth: bool) -> void:
	var m := mat(r, 0.35 if cloth else 0.0, 0.010)
	var n := 2 if cloth else 3
	for k in n:
		var key := "pl%d%d%d%d" % [int(sd), k, int(size * 1000), int(cloth)]
		_add(at, surf(key, 16, 6, func(u: float, v: float) -> Array:
			# lapis bertumpuk dari bahu ke lengan; u mengelilingi lengan, v ke arah siku
			var a := deg_to_rad(lerpf(-112.0, 112.0, u))
			var x := (-0.062 + k * 0.040 + v * (0.070 if k == 0 else 0.052))
			var bulge := sin(clampf((v * 0.75 + (0.25 if k > 0 else 0.0)) * PI * 0.5, 0.0, PI * 0.5))
			var rr := (0.083 - k * 0.010) * lerpf(0.55 if k == 0 else 0.90, 1.0, bulge) + 0.006 * v * v
			var ed := minf(minf(u, 1.0 - u) * 0.30, (1.0 - v) * 0.055)
			return [Vector3(sd * x, cos(a) * rr + 0.004, sin(a) * rr) * size, ed], sd > 0.0), m)
	if int({"EPIC": 1, "LEGENDARY": 1, "MYTH": 1, "GOD": 1}.get(r.get_slice("#", 0), 0)) == 1 and not cloth:
		var c := CylinderMesh.new()
		c.top_radius = 0.0
		c.bottom_radius = 0.017 * size
		c.height = 0.075 * size
		c.radial_segments = 8
		_add(at, c, m, Transform3D(Basis(Vector3(0, 0, 1), -sd * 0.15), Vector3(-sd * 0.012, 0.112, 0) * size))
	if cloth:
		_add(at, _ball(0.016), _gem(r), Transform3D(Basis.IDENTITY, Vector3(sd * 0.0, 0.090, 0) * size))

## Pasang semua bagian; hasil {bagian: [node]}. Dipanggil vroid.gd saat perlengkapan/tampilan berubah.
static func make(v: Node3D, sk: Skeleton3D, key: String, look: Dictionary, cls: String) -> Dictionary:
	var out := {}
	var body: MeshInstance3D = null
	for n in sk.get_parent().find_children("*", "MeshInstance3D", true, false):
		if str(n.name) == "Body":
			body = n
	var cloth := cls in ["MAGE", "CLERIC", "CASTER", "HEALER"]
	var female := key.contains("body_f")
	for part in PARTS:
		var slot: String = "ARMOR" if part in ["PAULDRON", "GLOVES"] and not look.has("hands") else part      # NPC: ikut zirah
		if not look.has(slot):
			continue
		var r := tone(look, slot)
		var nodes := []
		if part in ["ARMOR", "GLOVES", "BOOTS"] and body:
			var sm := shell(key, sk, body, part)
			if sm:
				var mi := MeshInstance3D.new()
				mi.name = "Sao_" + part
				mi.mesh = sm
				mi.skin = body.skin
				mi.extra_cull_margin = 1.0
				mi.material_override = mat(r, 0.35 if cloth else 0.0, 0.012, {"ARMOR": 0.0, "GLOVES": 0.042, "BOOTS": 0.060}[part])
				body.get_parent().add_child(mi)
				mi.skeleton = body.skeleton
				nodes.append(mi)
		match part:
			"HEAD":
				var st := helm_of(cls, str(look.get("id:HEAD", "")))
				if st != "hat":
					var at := _at(sk, "C_Head")
					helm(st, r, at)
					nodes.append(at)
			"PAULDRON":
				for sd in [-1.0, 1.0]:
					var at2 := _at(sk, "L_UpperArm" if sd > 0.0 else "R_UpperArm")
					pauldron(r, sd, at2, (0.86 if female else 1.0) * (1.0 + float(v.get("_girth")) * 0.9), cloth)
					nodes.append(at2)
			"BOOTS":
				for sd in [-1.0, 1.0]:
					var at3 := _at(sk, "L_LowerLeg" if sd > 0.0 else "R_LowerLeg")
					_add(at3, surf("knee", 10, 8, func(u: float, w: float) -> Array:
						var a := deg_to_rad(lerpf(-68.0, 68.0, u))
						var y := lerpf(0.055, -0.085, w)
						var bb := 1.0 - pow(absf(w - 0.42) * 1.7, 2.0) * 0.30
						return [Vector3(sin(a) * 0.066 * bb, y - 0.02 * absf(sin(a)), cos(a) * 0.082 * bb - 0.004), minf(minf(u, 1.0 - u) * 0.15, minf(w, 1.0 - w) * 0.14)]), mat(r, 0.35 if cloth else 0.0, 0.010), Transform3D(Basis.IDENTITY.scaled(Vector3.ONE * (0.88 if female else 1.0)), Vector3.ZERO))
					nodes.append(at3)
			"ARMOR":
				# sabuk berpelat di pinggul (tasset) dan permata dada
				if not cloth:
					var at4 := _at(sk, "C_Hips")
					var hw: float = (0.158 if not female else 0.150) + float(v.get("hip_add"))
					var ty: float = 0.105 if not female else 0.060
					for k in 6:
						var a0 := [0.62, 1.40, 2.30, -0.62, -1.40, -2.30][k] as float
						_add(at4, surf("tas%d%d%s" % [k, int(female), key], 6, 6, func(u: float, w: float) -> Array:
							var a := a0 + (u - 0.5) * 0.72
							var rr := hw + 0.012 + 0.045 * w
							var y := ty - w * 0.19 - 0.022 * w * sin(u * PI)
							return [Vector3(sin(a) * rr, y, cos(a) * rr * 0.86), minf(minf(u, 1.0 - u) * 0.12, (1.0 - w) * 0.19)]), mat(r, 0.0, 0.009))
					_add(at4, surf("belt%d%s" % [int(female), key], 32, 2, func(u: float, w: float) -> Array:
						var a := u * TAU
						return [Vector3(sin(a) * (hw + 0.006), ty + 0.012 - w * 0.034, cos(a) * (hw + 0.006) * 0.86), 0.0 if w != 0.5 else 0.02]), mat("COMMON", 1.0, 0.004))
					nodes.append(at4)
				var up := sk.get_bone_global_rest(sk.find_bone("J_Bip_C_UpperChest")).origin
				var zf := 0.0
				if body and not nodes.is_empty() and nodes[0] is MeshInstance3D:
					var va: PackedVector3Array = (nodes[0] as MeshInstance3D).mesh.surface_get_arrays(0)[Mesh.ARRAY_VERTEX]
					for p in va:
						if absf(p.x) < 0.03 and absf(p.y - up.y - 0.02) < 0.04:
							zf = maxf(zf, p.z)
				var at5 := _at(sk, "C_UpperChest")
				_add(at5, _ball(0.020), _gem(r), Transform3D(Basis.IDENTITY.scaled(Vector3(0.9, 1.3, 0.45)), Vector3(0, 0.02, zf - up.z)))
				nodes.append(at5)
		out[part] = nodes
	return out
