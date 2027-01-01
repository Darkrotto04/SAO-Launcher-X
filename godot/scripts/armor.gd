extends RefCounted
## Perlengkapan zirah untuk badan VRoid: helm, pelat dada, pauldron, sarung tangan, sepatu.
## Zirah badan, bahu, sarung tangan, dan sepatu dibentuk plates.gd menurut beratnya (kulit, rantai, pelat, kain).
## Helm dan hiasannya dibentuk di sini lalu dipasang ke tulang kepala.

const PARTS := ["HEAD", "ARMOR", "PAULDRON", "GLOVES", "BOOTS"]
## warna logam & hiasan per kelangkaan: [pelat, hiasan, pendar hiasan]. Epic = perak dengan aksen ungu (permintaan pemilik: ungu tidak dominan)
const METAL := {
	"COMMON": [Color("8f98a6"), Color("5a4634"), 0.0], "RARE": [Color("3f80dc"), Color("d9e6f5"), 0.0],
	"EPIC": [Color("b9c0cc"), Color("7440c0"), 0.12], "LEGENDARY": [Color("e09a28"), Color("fff2c9"), 0.3],
	"MYTH": [Color("c0222e"), Color("ffc8b8"), 0.4], "GOD": [Color("f4efdf"), Color("ffd24a"), 0.8],
}
const Weapons = preload("res://scripts/weapons.gd")
## Kunci warna satu barang: "KELANGKAAN#WARNA#MOTIF". Warna selalu mengikuti tier (WARNA kosong; disediakan untuk warna pilihan pemain), motif ukiran 0-6 dari namanya.
static func tone(look: Dictionary, slot: String) -> String:
	var r := str(look.get(slot, "COMMON"))
	var id := str(look.get("id:" + slot, ""))
	return tone_of(id, r)

static func tone_of(id: String, r: String) -> String:
	if id == "":
		return r
	var ni := Weapons.name_index(id)
	return "%s##%d" % [r, (ni if ni >= 0 else absi(id.hash())) % 7]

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

const Plates = preload("res://scripts/plates.gd")
static var _parts := {}

## Bahan helm: pelat baja atau kain, memakai shader yang sama dengan zirah badan.
static func mat(r: String, cloth := 0.0, trim_w := 0.012) -> ShaderMaterial:
	var m: ShaderMaterial = Plates.mat("C" if cloth > 0.5 else "M", metal(r), _motif(r))
	m.set_shader_parameter("trim_w", trim_w * 0.7)
	m.set_shader_parameter("signed_edge", false)
	return m

static func _motif(r: String) -> int:
	return int(r.get_slice("#", 2)) if r.contains("#") else 0

static func _enc(e: float) -> Color:
	return Color(clampf(e / 0.255, 0.0, 1.0), 0, 0)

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
		m.set_shader_parameter("base", (metal(r)[1] as Color).darkened(0.1))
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

## Mesh + bahan satu bagian zirah; null bila badan belum siap. Dipakai juga oleh gambar barang (thumbs.gd).
static func piece(key: String, sk: Skeleton3D, body: MeshInstance3D, part: String, id: String, icon: String, r: String, cls: String, lod := 1.0) -> MeshInstance3D:
	var w := Plates.weight_of(part, id, icon, cls)
	var mesh := Plates.part(key, sk, body, part, w, Plates.variant_of(id, w), lod)
	if mesh.get_surface_count() == 0:
		return null
	var mi := MeshInstance3D.new()
	mi.name = "Sao_" + part
	mi.mesh = mesh
	mi.extra_cull_margin = 1.0
	var c := metal(r)
	var mk: Array = mesh.get_meta("mk")
	for i in mk.size():
		mi.set_surface_override_material(i, _gem(r) if mk[i] == "G" else Plates.mat(mk[i], c, _motif(r)))
	return mi

## Pasang semua bagian; hasil {bagian: [node]}. Dipanggil vroid.gd saat perlengkapan/tampilan berubah.
static func make(v: Node3D, sk: Skeleton3D, key: String, look: Dictionary, cls: String) -> Dictionary:
	var out := {}
	var body: MeshInstance3D = null
	for n in sk.get_parent().find_children("*", "MeshInstance3D", true, false):
		if str(n.name) == "Body":
			body = n
	for part in PARTS:
		var slot: String = "ARMOR" if part in ["PAULDRON", "GLOVES"] and not look.has("hands") else part      # NPC: ikut zirah
		if not look.has(slot):
			continue
		var r := tone(look, slot)
		var nodes := []
		if part == "HEAD":
			var st := helm_of(cls, str(look.get("id:HEAD", "")))
			if st != "hat":
				var at := _at(sk, "C_Head")
				helm(st, r, at)
				nodes.append(at)
		elif body:
			var mi := piece(key, sk, body, part, str(look.get("id:" + slot, "")), str(look.get("icon:" + slot, "")) if slot == part else "", r, cls, 0.6 if v.get("npc") == true else 1.0)
			if mi:
				mi.skin = body.skin
				body.get_parent().add_child(mi)
				mi.skeleton = body.skeleton
				nodes.append(mi)
		out[part] = nodes
	return out
