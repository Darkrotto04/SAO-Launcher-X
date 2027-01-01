extends RefCounted
## Senjata CC0 (Quaternius) untuk boss dan pemain: bilah searah +Y, genggaman di titik asal.
## Bahan aslinya bernama (Steel, LightSteel, Gold, Wood, ...), jadi satu model bisa tampil dalam banyak tema
## logam: baja, emas, darah, es, bayangan, dan seterusnya.

const DIR := "res://weapons/"
## nama → [skala agar panjangnya pas (m), letak genggaman dari ujung bawah (bagian panjang)]
const DEF := {
	"Sword": [1.15, 0.18], "Sword_2": [1.15, 0.18], "Sword_3": [1.1, 0.20], "Sword_Golden": [1.2, 0.13], "Katana": [1.25, 0.14], "ShortSword": [0.95, 0.22],
	"Claymore": [1.75, 0.14], "Sword_Big": [1.7, 0.13], "Sword_Big2": [1.65, 0.13], "Axe": [1.2, 0.30], "Axe_Double": [1.35, 0.28], "Axe_Small": [0.85, 0.25],
	"Hammer_Double": [1.3, 0.28], "Hammer_Small": [0.95, 0.25], "Scythe": [1.75, 0.38], "Spear": [2.1, 0.40], "Dagger": [0.55, 0.22], "Dagger_2": [0.6, 0.27],
	"Bow_Evil": [1.35, 0.5], "Bow_Golden": [1.35, 0.5], "Bow_Wooden": [1.3, 0.5], "Bow_Wooden2": [1.3, 0.5],
	"Shield_Celtic_Golden": [0.95, 0.5], "Shield_Heater": [0.95, 0.5], "Shield_Heater_2": [0.95, 0.5], "Shield_Round": [0.85, 0.5], "Shield_Round_2": [0.85, 0.5],
}
## Model nyata (tools/make_weapons.py): panjang 1 searah +Y, genggaman di titik asal. nama → kali panjang bentuk.
const REAL := {"R_Arming": 1.0, "R_Estoc": 1.08, "R_Katana": 1.08, "R_Zwei": 1.0, "R_Dagger": 1.0, "R_Mace": 1.0, "R_Hammer": 1.0, "R_Axe": 1.0, "R_Axe_Nordic": 1.0,
	"R_Axe_War": 1.0, "R_Staff": 1.0, "R_Bow": 1.0, "R_Kite": 1.0, "R_Round": 1.0,
	"R_Silver": 1.0, "R_Skull": 1.0, "R_Harvester": 1.06, "R_Demon": 1.0, "R_Scythe": 1.15, "R_ElfBow": 1.0, "R_ElfDagger": 1.15, "R_Snake": 0.75, "R_Phoenix": 1.0, "R_Shock": 1.0, "R_Poleaxe": 1.08}
## Logam diwarnai menurut tema; kayu, kulit, dan lilitan gagang memakai warna aslinya. Pantulan langit dibuat di shader,
## karena pantulan lingkungan dimatikan di dunia luar.
const REAL_SHADER := """
shader_type spatial;
render_mode cull_disabled;
uniform sampler2D tex_a : source_color, filter_linear_mipmap_anisotropic;
uniform sampler2D tex_n : filter_linear_mipmap_anisotropic;
uniform vec3 metal_col : source_color = vec3(0.6);
uniform vec3 edge_col : source_color = vec3(0.9);
uniform vec3 glow : source_color = vec3(0.0);
uniform float glow_amt = 0.0;
uniform float keep = 0.35;
uniform vec3 dye : source_color = vec3(0.5);
uniform float dye_amt = 0.0;
void fragment() {
	vec4 a = texture(tex_a, UV);
	vec3 n = texture(tex_n, UV).rgb;
	float m = smoothstep(0.25, 0.75, a.a);
	float l = dot(a.rgb, vec3(0.33));
	vec3 tinted = mix(metal_col * l * 1.7, edge_col, smoothstep(0.55, 1.0, l) * 0.55);
	vec3 rest = mix(a.rgb, dye * l * 2.4, dye_amt);
	vec3 c = mix(rest, mix(tinted, a.rgb, keep), m);
	ALBEDO = c;
	NORMAL_MAP = vec3(n.xy, 1.0);
	NORMAL_MAP_DEPTH = 1.0;
	ROUGHNESS = clamp(n.b, 0.22, 1.0);
	METALLIC = m * 0.45;
	SPECULAR = mix(0.4, 0.8, m);
	RIM = m * 0.3;
	RIM_TINT = 0.5;
	vec3 r = (INV_VIEW_MATRIX * vec4(reflect(-VIEW, NORMAL), 0.0)).xyz;
	float sky = smoothstep(-0.1, 0.9, r.y) * (1.0 - n.b * 0.7);
	float f = pow(1.0 - clamp(dot(NORMAL, VIEW), 0.0, 1.0), 2.5);
	EMISSION = c * m * sky * 0.22 + glow * glow_amt * m * (0.08 + f * 1.1 + smoothstep(0.5, 0.9, l) * 0.35);
}
"""
static var _real_sh: Shader = null

static func _real_mat(tex: String, theme: String) -> ShaderMaterial:
	var k := tex + "|" + theme
	if _mats.has(k):
		return _mats[k]
	if _real_sh == null:
		_real_sh = Shader.new()
		_real_sh.code = REAL_SHADER
	var t: Array = colors(theme)
	var g := Color.html(t[4])
	var m := ShaderMaterial.new()
	m.shader = _real_sh
	m.set_shader_parameter("tex_a", load(DIR + tex + "_a.webp"))
	m.set_shader_parameter("tex_n", load(DIR + tex + "_n.webp"))
	m.set_shader_parameter("metal_col", Color.html(t[0]))
	m.set_shader_parameter("edge_col", Color.html(t[1]))
	m.set_shader_parameter("glow", Color(g.r, g.g, g.b))
	m.set_shader_parameter("glow_amt", g.a * 1.6)
	m.set_shader_parameter("keep", 0.75 if theme in ["STEEL", "IRON"] else 0.45 if theme == "T_COMMON" else 0.08)
	# kayu, kulit, dan cat perisai ikut sedikit mewarnai sesuai namanya
	# Epic: bidang besar (perisai, bilah bercat) tetap perak, ungu hanya di lilitan dan hiasan
	var big := theme == "T_EPIC" and (tex.begins_with("R_Kite") or tex.begins_with("R_Round") or tex.begins_with("R_Demon"))
	m.set_shader_parameter("dye", Color("a4abb8") if big else Color.html(t[2]))
	m.set_shader_parameter("dye_amt", 0.0 if theme in ["STEEL", "IRON", "T_COMMON"] else 0.9 if big else 0.75 if tex == "R_Kite_0" else 0.45)
	_mats[k] = m
	return m

static func _real(n: String, theme: String, length: float) -> ArrayMesh:
	var inst: Node3D = (load(DIR + n + ".glb") as PackedScene).instantiate()
	var src: MeshInstance3D = inst.find_children("*", "MeshInstance3D", true, false)[0]
	var out := ArrayMesh.new()
	var xf := Transform3D(Basis().scaled(Vector3.ONE * length * float(REAL[n])), Vector3.ZERO)
	for i in src.mesh.get_surface_count():
		var st := SurfaceTool.new()
		st.append_from(src.mesh, i, xf)
		st.commit(out)
		out.surface_set_material(i, _real_mat(str(src.mesh.surface_get_material(i).resource_name), theme))
	inst.free()
	return out

## tema: bilah, tepi terang, hiasan, gagang, pendar (alpha = kuat)
const THEME := {
	"STEEL": ["8f98a6", "dfe6ee", "8a6a35", "3b2a1e", "00000000"], "IRON": ["4c525c", "8b93a0", "5a4630", "2a1f18", "00000000"],
	"BRONZE": ["a8682c", "e7b069", "6a3f1a", "35221a", "00000000"], "GOLD": ["c99a2e", "ffe08a", "8e1b1b", "33211a", "00000000"],
	"BLOOD": ["6e1016", "ff5a4a", "2a0c10", "1b0f12", "ff2a1a66"], "FROST": ["4a86b8", "d5f4ff", "c9d6e6", "26364d", "5ac8ff66"],
	"SHADOW": ["2a2438", "8f6bff", "1a1622", "14101a", "8a4bff66"], "MOSS": ["5f6a4a", "a8c06a", "4b3a22", "3a2a1a", "7adf4a44"],
	"HONEY": ["c08a1a", "ffd24a", "2a2018", "2a1c12", "ffb42a44"], "HOLY": ["d8dce6", "ffffff", "e0b34a", "4a3a5a", "ffe9a044"],
	"SLIME": ["3a78d8", "a8e0ff", "2a4a8a", "20305a", "4aa8ff66"],
	# tier barang: abu-abu, biru, perak beraksen ungu, emas, merah, putih-emas bercahaya
	"T_COMMON": ["9aa2ac", "e6ebf0", "7c828c", "3b352e", "00000000"], "T_RARE": ["3a7fdc", "cfe6ff", "2f68b8", "22304a", "00000000"],
	"T_EPIC": ["b4bcc9", "f4f6fb", "7440c0", "3c3b46", "a45cff18"], "T_LEGENDARY": ["e39a24", "fff0b0", "c07a1c", "4a2f14", "ffb02a44"],
	"T_MYTH": ["cc2430", "ffa090", "a01824", "3a1418", "ff2a1a55"], "T_GOD": ["f4efdc", "ffffff", "f3ead0", "6a5630", "ffe9a088"],
}
## Barang bertingkat punya nama diri (GearNames di Kotlin): kata depannya menentukan bentuk senjata dan motif zirah. Urutan = urutan kata depan.
const NAMED := {
	"WATU": ["6f6a62", "a8a196", "5b4a38", "3a2f26", "00000000"], "TIRTA": ["6f93ad", "cfe8f5", "3f6f8f", "2b3d4a", "00000000"],
	"JATI": ["8a6844", "c9a06a", "6b4526", "4a2f1b", "00000000"], "LEMBU": ["7d5a52", "c69a8c", "a5793a", "3a2620", "00000000"], "MACAN": ["d08a2c", "ffd28a", "2a1c14", "3a2414", "00000000"],
	"WESI": ["5f6b78", "b9c6d3", "7f8a94", "2a2f36", "00000000"], "KIJANG": ["9a7b55", "ecd6ae", "4f6b3a", "46351f", "00000000"], "MEGA": ["9fb4cf", "f2f8ff", "6f86b8", "3b4560", "9fc8ff33"], "SURYA": ["e0a22c", "fff0a8", "c2451e", "4a2410", "ffb02a55"],
	"GAJAH": ["55585e", "9aa0a8", "c7b48a", "2c2a2a", "00000000"], "SAMUDRA": ["1f5f9a", "8fd0f5", "d8b45a", "16283c", "2a8ae033"], "CANDRA": ["b9c2e0", "ffffff", "6f7fd0", "2a2f55", "b8c8ff55"], "NAGA": ["2f7f56", "b6f0a0", "e0b23a", "1e3a2a", "4affa066"], "AGNI": ["a82a14", "ffb04a", "3a1410", "2a0f0c", "ff5a1a77"],
	"BAYU": ["4f9f9a", "d0fff4", "e6efe8", "24403e", "6affe033"], "KENCANA": ["d9a93a", "fff3bf", "8a1f2a", "4a1c20", "00000000"], "BAJRA": ["4a55c0", "ffe86a", "c9ccd8", "20244a", "8a9aff66"], "GARUDA": ["c8641e", "ffe0a0", "f0c24a", "4a1f14", "ff9a2a55"], "KALA": ["2a2130", "a06bff", "5a1f3a", "141018", "8a3aff77"], "MAHAMERU": ["e6e8f0", "ffffff", "4fa8d8", "3a4a66", "c8f0ff77"],
	"KARTIKA": ["33407a", "e8ecff", "d8c27a", "1a2048", "9ab0ff66"], "KUMALA": ["c04a7a", "ffd0e0", "e8c8a0", "4a1a30", "ff6aa066"], "PRAHARA": ["37505f", "a8f0ff", "8a98a8", "18242c", "4ae0ff77"], "RAJASA": ["6a2a8f", "ffe27a", "e0b23a", "2f143f", "c05aff66"], "TAKSAKA": ["3f6f1e", "e0ff5a", "2a2a14", "1c2a10", "a0ff2a77"], "NIRWANA": ["f2dfc0", "ffffff", "ff9ab8", "6a3a5a", "ffd0a088"],
	"BRAMA": ["b03a1a", "ffffff", "d8b45a", "2a2030", "b03a1a66"],
	"SINGA": ["c98a2e", "ffffff", "d8b45a", "2a2030", "c98a2e66"],
	"WISNU": ["2f5fb0", "ffffff", "d8b45a", "2a2030", "2f5fb066"],
	"GANDIWA": ["d8c27a", "ffffff", "d8b45a", "2a2030", "d8c27a66"],
	"BASUKI": ["3f8f6a", "ffffff", "d8b45a", "2a2030", "3f8f6a66"],
	"ANTABOGA": ["2a5a3a", "ffffff", "d8b45a", "2a2030", "2a5a3a66"],
	"LINTANG": ["8a9ad8", "ffffff", "d8b45a", "2a2030", "8a9ad866"],
	"GUNTUR": ["5a5ac0", "ffffff", "d8b45a", "2a2030", "5a5ac066"],
	"CAKRA": ["d9a93a", "ffffff", "d8b45a", "2a2030", "d9a93a66"],
	"BATHARA": ["e6d8b0", "ffffff", "d8b45a", "2a2030", "e6d8b066"],
	"SUDARSANA": ["c0a0e0", "ffffff", "d8b45a", "2a2030", "c0a0e066"],
	"PASOPATI": ["b02a4a", "ffffff", "d8b45a", "2a2030", "b02a4a66"],
	"PURWA": ["6a5a4a", "ffffff", "d8b45a", "2a2030", "6a5a4a66"],
	"AKASA": ["7ab0e0", "ffffff", "d8b45a", "2a2030", "7ab0e066"],
	"TRILOKA": ["5a3a9a", "ffffff", "d8b45a", "2a2030", "5a3a9a66"],
	"JAGAT": ["3a6a5a", "ffffff", "d8b45a", "2a2030", "3a6a5a66"],
	"MAHADEWA": ["d0d8f0", "ffffff", "d8b45a", "2a2030", "d0d8f066"],
	"HYANG": ["fff4d8", "ffffff", "d8b45a", "2a2030", "fff4d866"],
}
const TIER_AT := [0, 2, 5, 9, 14, 20, 26, 32, 38]
const QUALITY := ["common", "rare", "epic", "legendary", "myth", "god"]

## Nomor nama diri 0-43 dari id "g<tier>_<jenis>_<kualitas>", atau -1 untuk barang lain.
static func name_index(id: String) -> int:
	if id.length() < 6 or id[0] != "g" or not id[1].is_valid_int() or id[2] != "_":
		return -1
	var q := QUALITY.find(id.get_slice("_", id.get_slice_count("_") - 1))
	var t := int(id[1])
	return TIER_AT[t - 1] + q if q >= 0 and t >= 1 and t <= TIER_AT.size() else -1

static func colors(theme: String) -> Array:
	return NAMED.get(theme, THEME.get(theme, THEME["STEEL"]))

static var _mats := {}
static var _size := {}

static func mat(theme: String, part: String) -> StandardMaterial3D:
	var k := theme + part
	if _mats.has(k):
		return _mats[k]
	var t: Array = colors(theme)
	var m := StandardMaterial3D.new()
	match part:
		"blade", "edge", "trim":
			m.albedo_color = Color.html(t[{"blade": 0, "edge": 1, "trim": 2}[part]])
			m.metallic = 0.72 if part != "trim" else 0.55
			m.roughness = 0.34 if part == "blade" else (0.2 if part == "edge" else 0.42)
			m.metallic_specular = 0.8
			m.rim_enabled = true
			m.rim = 0.35
			m.rim_tint = 0.5
			var g := Color.html(t[4])
			if g.a > 0.0 and part == "edge":
				m.emission_enabled = true
				m.emission = Color(g.r, g.g, g.b)
				m.emission_energy_multiplier = g.a * 3.0
		_:
			m.albedo_color = Color.html(t[3])
			m.roughness = 0.85
	_mats[k] = m
	return m

static func _part_of(n: String) -> String:
	n = n.to_lower()
	if n.contains("light") and not n.contains("wood") and not n.contains("red") and not n.contains("blue"):
		return "edge"
	if n.contains("steel") or n.contains("metal") or n == "grey" or n.contains("white"):
		return "blade"
	if n.contains("gold") or n.contains("red") or n.contains("blue") or n.contains("green"):
		return "trim"
	return "grip"

static func exists(n: String) -> bool:
	return ResourceLoader.exists(DIR + n + ".glb")

## Node3D berisi satu MeshInstance3D bernama `node_name`; panjang dalam meter dikali `scale`.
static func make(n: String, theme: String, scale := 1.0, node_name := "") -> Node3D:
	if not exists(n):
		return null
	var root := Node3D.new()
	root.name = node_name if node_name != "" else n
	var inst: Node3D = (load(DIR + n + ".glb") as PackedScene).instantiate()
	var src: MeshInstance3D = null
	for c in inst.find_children("*", "MeshInstance3D", true, false):
		src = c
	if src == null:
		inst.free()
		return null
	var xf := Transform3D.IDENTITY
	var p: Node = src
	while p is Node3D and p != inst:
		xf = (p as Node3D).transform * xf
		p = p.get_parent()
	var mi := MeshInstance3D.new()
	mi.name = root.name + "_Mesh"
	mi.mesh = src.mesh
	var box: AABB = xf * src.mesh.get_aabb()
	var d: Array = DEF.get(n, [1.0, 0.15])
	var ax := box.size.max_axis_index()
	# bilah harus searah +Y
	if ax == 0:
		xf = Transform3D(Basis(Vector3(0, 0, 1), PI * 0.5), Vector3.ZERO) * xf
	elif ax == 2:
		xf = Transform3D(Basis(Vector3(1, 0, 0), -PI * 0.5), Vector3.ZERO) * xf
	box = xf * src.mesh.get_aabb()
	var k: float = float(d[0]) * scale / maxf(box.size.y, 0.0001)
	var grip := Vector3(box.get_center().x if n.begins_with("Shield") else 0.0, box.position.y + box.size.y * float(d[1]), box.get_center().z if n.begins_with("Shield") else 0.0)
	mi.transform = Transform3D(Basis().scaled(Vector3.ONE * k), -grip * k) * xf
	for i in src.mesh.get_surface_count():
		var bm := src.mesh.surface_get_material(i)
		mi.set_surface_override_material(i, mat(theme, _part_of(str(bm.resource_name) if bm else "steel")))
	root.add_child(mi)
	root.set_meta("length", box.size.y * k)
	inst.free()
	return root

# ---------------------------------------------------------------- mesh siap pakai untuk rig pemain

static var _baked := {}

## ArrayMesh dengan bilah searah +Y dan genggaman di titik asal, panjang `length` satuan. Bahan sesuai tema.
static func baked(n: String, theme: String, length: float) -> ArrayMesh:
	var k := "%s|%s|%.3f" % [n, theme, length]
	if _baked.has(k):
		return _baked[k]
	var out := ArrayMesh.new()
	if n.begins_with("Sig_"):
		out = SigArms.mesh(n, length)
	elif REAL.has(n):
		out = _real(n, theme, length)
	elif n.begins_with("Staff") or n.begins_with("Scepter"):
		out = _staff(n, theme, length)
	elif n.right(1).is_valid_int() and not DEF.has(n):
		out = _own(n, theme, length)
	else:
		var node := make(n, theme, 1.0)
		if node == null:
			return null
		var mi: MeshInstance3D = node.get_child(0)
		var f := length / maxf(float(node.get_meta("length")), 0.01)
		var xf := Transform3D(Basis().scaled(Vector3.ONE * f), Vector3.ZERO) * mi.transform
		for i in mi.mesh.get_surface_count():
			var st := SurfaceTool.new()
			st.append_from(mi.mesh, i, xf)
			st.commit(out)
			out.surface_set_material(out.get_surface_count() - 1, mi.get_surface_override_material(i))
		node.free()
	_baked[k] = out
	return out

static func _cyl(r0: float, r1: float, h: float, seg := 10) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.bottom_radius = r0
	c.top_radius = r1
	c.height = h
	c.radial_segments = seg
	c.rings = 1
	return c

static func _tor(r: float, t: float) -> TorusMesh:
	var m := TorusMesh.new()
	m.inner_radius = r - t
	m.outer_radius = r + t
	m.rings = 28
	m.ring_segments = 8
	return m

## Tongkat & tongkat suci buatan sendiri: gagang berulir, cincin logam, kepala berkristal. Varian 0-2.
static func _staff(n: String, theme: String, length: float) -> ArrayMesh:
	var v := int(n.right(1)) if n.right(1).is_valid_int() else 0
	var sc := n.begins_with("Scepter")
	var parts := {"grip": [], "trim": [], "blade": [], "edge": []}
	var up := Basis.IDENTITY
	var face := Basis(Vector3(1, 0, 0), PI * 0.5)     # cincin menghadap ke depan
	# ukuran dasar: tongkat 1,75 · tongkat suci 0,95; genggaman di y = 0
	var lo := -0.62 if not sc else -0.16
	var hi := 0.86 if not sc else 0.52
	parts["grip"].append([_cyl(0.017, 0.021, hi - lo), Transform3D(up, Vector3(0, (hi + lo) * 0.5, 0))])
	parts["trim"].append([_cyl(0.004, 0.026, 0.09), Transform3D(up, Vector3(0, lo - 0.03, 0))])
	for y in [lo + 0.05, -0.10, 0.10, hi - 0.12, hi]:
		parts["trim"].append([_tor(0.023, 0.006), Transform3D(up, Vector3(0, y, 0))])
	for i in 7:
		parts["trim"].append([_tor(0.0215, 0.0025), Transform3D(Basis(Vector3(1, 0, 0), 0.35), Vector3(0, -0.075 + i * 0.025, 0))])
	parts["blade"].append([_cyl(0.022, 0.045, 0.10), Transform3D(up, Vector3(0, hi + 0.05, 0))])
	var hy := hi + (0.24 if not sc else 0.19)
	var g := SphereMesh.new()
	g.radius = 0.052 if not sc else 0.040
	g.height = 0.19 if v != 1 else 0.11
	g.radial_segments = 6
	g.rings = 2 if v != 1 else 6
	parts["edge"].append([g, Transform3D(up, Vector3(0, hy, 0))])
	match v:
		0:  # bulan sabit: cincin terbuka + dua taji
			parts["blade"].append([_tor(0.135 if not sc else 0.10, 0.012), Transform3D(face, Vector3(0, hy, 0))])
			parts["trim"].append([_tor(0.105 if not sc else 0.078, 0.005), Transform3D(face, Vector3(0, hy, 0))])
			for s in [-1.0, 1.0]:
				parts["blade"].append([_cyl(0.016, 0.0, 0.17), Transform3D(Basis(Vector3(0, 0, 1), -s * 0.55), Vector3(s * (0.15 if not sc else 0.11), hy + 0.10, 0))])
			parts["blade"].append([_cyl(0.014, 0.0, 0.15), Transform3D(up, Vector3(0, hy + (0.21 if not sc else 0.17), 0))])
		1:  # cakar naga menggenggam bola
			for i in 4:
				var a := i * TAU / 4.0 + 0.4
				var d := Vector3(cos(a), 0, sin(a))
				var ax := d.cross(Vector3.UP).normalized()
				parts["blade"].append([_cyl(0.015, 0.010, 0.14), Transform3D(Basis(ax, -0.55), Vector3(0, hy - 0.09, 0) + d * 0.055)])
				parts["blade"].append([_cyl(0.010, 0.0, 0.15), Transform3D(Basis(ax, 0.40), Vector3(0, hy + 0.035, 0) + d * 0.066)])
		_:  # sayap cahaya + lingkaran halo
			parts["trim"].append([_tor(0.085, 0.005), Transform3D(Basis(Vector3(1, 0, 0), 0.25), Vector3(0, hy + 0.12, 0))])
			for s in [-1.0, 1.0]:
				for i in 4:
					var ln := 0.24 - i * 0.045
					var ang := 0.35 + i * 0.36
					var dir := Vector3(s * sin(ang), cos(ang), 0)
					parts["blade"].append([_cyl(0.017, 0.0, ln, 6), Transform3D(Basis(Vector3(0, 0, 1), -s * ang).scaled_local(Vector3(1, 1, 0.45)), Vector3(s * 0.045, hy - 0.05, 0) + dir * ln * 0.5)])
	return _join(parts, theme, length / ((hy + 0.3) - lo))

## Bilah keris: penampang belah ketupat, tengahnya berombak lalu lurus ke ujung. [rim] = hanya jalur tajam di kedua sisi.
static func _wavy(y0: float, ln: float, luk: float, w0: float, rim: bool) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var N := 56
	var sec := func(i: int) -> Array:
		var t := i / float(N)
		var x := sin(t * luk * PI) * 0.016 * (1.0 - t) * smoothstep(0.0, 0.12, t)
		var w := w0 * (1.0 + 0.55 * pow(1.0 - t, 9.0)) * (1.0 - pow(t, 3.2)) + 0.0006
		var th := 0.0062 * (1.0 - t * 0.75)
		return [Vector3(x, y0 + t * ln, 0), w, th]
	for i in N:
		var a: Array = sec.call(i)
		var b: Array = sec.call(i + 1)
		for sz in [-1.0, 1.0]:
			for sx in [-1.0, 1.0]:
				var q := []
				for e in [a, b]:
					var c: Vector3 = e[0]
					if rim:
						q.append(c + Vector3(sx * e[1] * 0.68, 0, sz * e[2] * 0.36))
						q.append(c + Vector3(sx * e[1] * 1.04, 0, 0))
					else:
						q.append(c + Vector3(0, 0, sz * e[2]))
						q.append(c + Vector3(sx * e[1] * 0.70, 0, sz * e[2] * 0.30))
				var tri := [0, 1, 2, 1, 3, 2] if sx * sz < 0.0 else [0, 2, 1, 1, 2, 3]
				for k in tri:
					st.set_smooth_group(-1)
					st.add_vertex(q[k])
	st.generate_normals()
	return st.commit()

static func _box(x: float, y: float, z: float) -> BoxMesh:
	var b := BoxMesh.new()
	b.size = Vector3(x, y, z)
	return b

static func _ball(r: float, h := 0.0, seg := 16) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = h if h > 0.0 else r * 2.0
	s.radial_segments = seg
	s.rings = seg / 2
	return s

## Bentuk buatan sendiri: gada, rapier, cambuk, orb, kitab, tabung panah. Genggaman di titik asal, bilah searah +Y.
static func _own(n: String, theme: String, length: float) -> ArrayMesh:
	var P := {"grip": [], "trim": [], "blade": [], "edge": []}
	var up := Basis.IDENTITY
	var total := 1.0
	var at := func(y: float) -> Transform3D: return Transform3D(Basis.IDENTITY, Vector3(0, y, 0))
	match n:
		"Mace0", "Mace1":
			total = 0.86
			P["grip"].append([_cyl(0.017, 0.018, 0.56), at.call(0.16)])
			P["trim"].append([_ball(0.028), at.call(-0.13)])
			for y in [-0.09, 0.08, 0.42]:
				P["trim"].append([_tor(0.020, 0.006), at.call(y)])
			P["blade"].append([_cyl(0.030, 0.034, 0.20, 12), at.call(0.55)])
			P["trim"].append([_ball(0.040, 0.10), at.call(0.66)])
			for i in 8:
				var a := i * TAU / 8.0
				if n == "Mace0":       # sirip baja
					P["edge"].append([_box(0.075, 0.15, 0.012), Transform3D(Basis(Vector3.UP, a), Vector3(cos(a), 0, -sin(a)) * 0.055 + Vector3(0, 0.55, 0))])
				else:                  # bola berduri
					for ry in [-0.045, 0.045]:
						var d := Vector3(cos(a), ry * 9.0, sin(a)).normalized()
						P["edge"].append([_cyl(0.015, 0.0, 0.075, 6), Transform3D(Basis(Quaternion(Vector3.UP, d)), Vector3(0, 0.57, 0) + d * 0.115)])
			if n == "Mace1":
				P["blade"].append([_ball(0.088), at.call(0.57)])
		"Keris0", "Keris1", "Keris2":      # bilah berluk; 1 = luk sedikit, 2 = pedang besar
			var lk := 7.0 if n == "Keris0" else 3.0 if n == "Keris1" else 9.0
			var big := n == "Keris2"
			total = 1.0
			var gl := 0.30 if big else 0.20
			var g0 := -0.07
			P["grip"].append([_cyl(0.014, 0.017, gl), at.call(g0 + gl * 0.5)])
			P["grip"].append([_ball(0.024, 0.055), Transform3D(Basis(Vector3(1, 0, 0), 0.5), Vector3(0, g0 - 0.005, 0.008))])
			for i in 4:
				P["trim"].append([_tor(0.0175, 0.003), at.call(g0 + gl * (0.15 + i * 0.22))])
			P["trim"].append([_ball(0.027, 0.030), at.call(g0 + gl)])
			var y0 := g0 + gl
			P["blade"].append([_wavy(y0, 1.0 - 0.07 - y0, lk, 0.030 if not big else 0.034, false), Transform3D.IDENTITY])
			P["edge"].append([_wavy(y0, 1.0 - 0.07 - y0, lk, 0.030 if not big else 0.034, true), Transform3D.IDENTITY])
			# ganja: sayap asimetris di pangkal bilah
			for q in [[0.045, 0.010, 0.25], [-0.036, 0.016, -0.35]]:
				P["trim"].append([_cyl(0.011, 0.002, 0.085, 6), Transform3D(Basis(Vector3(0, 0, 1), -PI * 0.5 * signf(q[0]) + q[2]), Vector3(q[0], y0 + q[1], 0))])
		"Rapier0":
			total = 1.10
			P["grip"].append([_cyl(0.013, 0.015, 0.15), at.call(0.0)])
			P["trim"].append([_ball(0.024), at.call(-0.095)])
			P["blade"].append([_cyl(0.052, 0.020, 0.05, 16), at.call(0.105)])
			P["trim"].append([_tor(0.052, 0.005), at.call(0.082)])
			P["trim"].append([_cyl(0.006, 0.006, 0.20, 8), Transform3D(Basis(Vector3(0, 0, 1), PI * 0.5), Vector3(0, 0.10, 0))])
			for i in 7:          # busur pelindung jari
				var a := lerpf(-1.3, 1.3, i / 6.0)
				P["trim"].append([_cyl(0.005, 0.005, 0.034, 6), Transform3D(Basis(Vector3(0, 0, 1), a), Vector3(0.012 + cos(a) * 0.052, sin(a) * 0.088, 0))])
			P["blade"].append([_cyl(0.013, 0.0085, 0.62, 6), at.call(0.44)])
			P["edge"].append([_cyl(0.0085, 0.0, 0.24, 6), at.call(0.87)])
		"Whip0":
			total = 1.25
			P["grip"].append([_cyl(0.021, 0.018, 0.22), at.call(0.0)])
			P["trim"].append([_ball(0.028), at.call(-0.12)])
			P["trim"].append([_tor(0.021, 0.006), at.call(0.10)])
			# tali berombak: makin tipis ke ujung, ditutup kait
			var q := Vector3(0, 0.11, 0)
			for i in 26:
				var t := i / 25.0
				var nx := Vector3(sin(t * 9.0) * 0.10 * t, 0.11 + t * 0.86, -sin(t * PI) * 0.24 + 0.12 * t * t)
				var d := nx - q
				if d.length() > 0.001:
					var r := lerpf(0.0145, 0.004, t)
					P["grip" if i % 2 == 0 else "blade"].append([_cyl(r * 1.08, r, d.length() * 1.15, 7), Transform3D(Basis(Quaternion(Vector3.UP, d.normalized())), (q + nx) * 0.5)])
				q = nx
			P["edge"].append([_cyl(0.012, 0.0, 0.10, 6), Transform3D(Basis(Vector3(1, 0, 0), 0.5), q + Vector3(0, 0.03, 0.01))])
		"Orb0":
			total = 0.34
			P["edge"].append([_ball(0.062), at.call(0.17)])
			P["trim"].append([_tor(0.092, 0.0045), Transform3D(Basis(Vector3(1, 0, 0), 0.5), Vector3(0, 0.17, 0))])
			P["blade"].append([_tor(0.108, 0.0035), Transform3D(Basis(Vector3(0, 0, 1), 0.9) * Basis(Vector3(1, 0, 0), 0.4), Vector3(0, 0.17, 0))])
			P["trim"].append([_cyl(0.0, 0.034, 0.05, 8), at.call(0.075)])
		"Tome0":
			total = 0.30
			P["grip"].append([_box(0.21, 0.28, 0.012), Transform3D(up, Vector3(0, 0.05, 0.032))])
			P["grip"].append([_box(0.21, 0.28, 0.012), Transform3D(up, Vector3(0, 0.05, -0.032))])
			P["grip"].append([_box(0.014, 0.28, 0.070), Transform3D(up, Vector3(-0.105, 0.05, 0))])
			P["pages"] = [[_box(0.19, 0.26, 0.050), Transform3D(up, Vector3(0.002, 0.05, 0))]]
			for s in [-1.0, 1.0]:
				for c in [Vector2(-0.085, -0.075), Vector2(0.085, -0.075), Vector2(-0.085, 0.175), Vector2(0.085, 0.175)]:
					P["trim"].append([_box(0.040, 0.030, 0.006), Transform3D(up, Vector3(c.x, c.y, s * 0.039))])
				P["trim"].append([_tor(0.045, 0.005), Transform3D(Basis(Vector3(1, 0, 0), PI * 0.5), Vector3(0, 0.05, s * 0.040))])
				P["edge"].append([_ball(0.020, 0.0, 10), Transform3D(up, Vector3(0, 0.05, s * 0.040))])
		"Quiver0":
			total = 0.62
			P["grip"].append([_cyl(0.050, 0.064, 0.44, 14), at.call(0.0)])
			for y in [-0.20, 0.06, 0.21]:
				P["trim"].append([_tor(0.054 + (y + 0.2) * 0.027, 0.007), at.call(y)])
			P["trim"].append([_ball(0.050, 0.05), at.call(-0.22)])
			for i in 7:
				var a := i * TAU / 6.0
				var o := Vector3(cos(a), 0, sin(a)) * (0.036 if i < 6 else 0.0)
				var h := 0.14 + 0.02 * float((i * 5) % 4)
				P["pages"] = P.get("pages", [])
				P["pages"].append([_cyl(0.0045, 0.0045, h, 6), Transform3D(up, o + Vector3(0, 0.20 + h * 0.5, 0))])
				for f in 3:
					P["edge" if i % 3 == 0 else "blade"].append([_box(0.026, 0.055, 0.002), Transform3D(Basis(Vector3.UP, f * PI / 3.0 + a), o + Vector3(0, 0.19 + h - 0.02, 0))])
	return _join(P, theme, length / total, ["Orb0", "Tome0"].has(n))

## Gabungkan bagian per bahan. gem = bagian "edge" memakai kristal menyala, bukan logam.
static func _join(parts: Dictionary, theme: String, k: float, gem := true) -> ArrayMesh:
	var out := ArrayMesh.new()
	for p in parts:
		if parts[p].is_empty():
			continue
		var st := SurfaceTool.new()
		for e in parts[p]:
			var t: Transform3D = e[1]
			st.append_from(e[0], 0, Transform3D(Basis().scaled(Vector3.ONE * k), Vector3.ZERO) * t)
		st.commit(out)
		out.surface_set_material(out.get_surface_count() - 1, _paper() if p == "pages" else (mat(theme, p) if p != "edge" or not gem else _gem(theme)))
	return out

static func _paper() -> StandardMaterial3D:
	if not _mats.has("paper"):
		var m := StandardMaterial3D.new()
		m.albedo_color = Color(0.90, 0.84, 0.70)
		m.roughness = 0.95
		_mats["paper"] = m
	return _mats["paper"]

static func _gem(theme: String) -> StandardMaterial3D:
	var k := theme + "gem"
	if not _mats.has(k):
		var t: Array = colors(theme)
		var g := Color.html(t[4])
		var c := Color(g.r, g.g, g.b) if g.a > 0.0 else Color(0.35, 0.75, 1.0)
		var m := StandardMaterial3D.new()
		m.albedo_color = c.lightened(0.25)
		m.roughness = 0.08
		m.metallic_specular = 0.9
		m.emission_enabled = true
		m.emission = c
		m.emission_energy_multiplier = 1.6
		_mats[k] = m
	return _mats[k]

## Bentuk senjata per jenis node rig KayKit: nama node → [varian, panjang (m)]
const FORMS := {
	"1H_Sword": [["R_Arming", "R_Skull", "R_Katana", "R_Silver", "R_Demon", "Keris0", "Keris1"], 1.02], "1H_Sword_Offhand": [["R_Arming", "R_Skull", "R_Katana", "R_Silver", "R_Demon", "Keris0", "Keris1"], 1.0],
	"2H_Sword": [["R_Zwei", "R_Harvester", "Keris2", "R_Skull", "R_Silver"], 1.62], "1H_Axe": [["R_Axe", "R_Axe_Nordic", "R_Axe_War", "R_Poleaxe", "R_Scythe"], 0.88], "1H_Axe_Offhand": [["R_Axe", "R_Axe_Nordic"], 0.8],
	"2H_Axe": [["R_Axe", "R_Axe_Nordic", "R_Axe_War", "R_Poleaxe", "R_Scythe"], 1.42], "1H_Hammer": [["Hammer_Double", "R_Hammer"], 0.86], "2H_Hammer": [["Hammer_Double", "R_Hammer"], 1.42], "Mace": [["R_Mace", "Mace1"], 0.82], "Whip": [["Whip0"], 1.25],
	"Orb": [["Orb0"], 0.34], "Tome_book": [["Tome0"], 0.30], "Quiver": [["Quiver0"], 0.62], "Knife": [["R_Dagger", "R_ElfDagger", "Keris1", "R_Demon", "Keris0"], 0.52], "Knife_Offhand": [["R_Dagger", "R_ElfDagger", "Keris1", "R_Demon", "Keris0"], 0.52],
	"2H_Staff": [["R_Staff", "R_Phoenix", "R_Shock", "Staff0"], 1.80], "1H_Wand": [["R_Phoenix", "R_Snake", "R_Shock", "Scepter2"], 0.92], "2H_Crossbow": [["R_Bow", "R_ElfBow"], 1.45],
	"Round_Shield": [["R_Kite", "R_Round", "Shield_Heater", "Shield_Celtic_Golden"], 0.86],
	"Barbarian_Round_Shield": [["R_Round", "Shield_Round"], 0.78], "Badge_Shield": [["Shield_Heater"], 0.8], "Rectangle_Shield": [["R_Kite"], 0.9], "Spike_Shield": [["R_Round"], 0.8],
}

## Warna barang = warna tier-nya (aturan pemilik), supaya kelangkaan langsung terlihat. Nama barang hanya menentukan bentuk.
static func theme_of(_id: String, rarity: String) -> String:
	return "T_" + rarity if THEME.has("T_" + rarity) else "T_COMMON"

## Bentuk dari id barang: kata di id menentukan (katana, claymore, ...), selain itu tetap acak per id.
const SigArms = preload("res://scripts/sigarms.gd")

## Senjata khas Hidden Class: "sig_abyssal_3" → "Sig_Abyssal".
static func sig_of(id: String) -> String:
	return "Sig_" + id.get_slice("_", 1).capitalize() if id.begins_with("sig_") else ""

static func form_of(node: String, id: String, icon := "") -> String:
	if id.begins_with("sig_"):
		return sig_of(id)
	if icon == "eq_rapier":
		return "R_Estoc"
	var l: Array = FORMS[node][0]
	var ni := name_index(id)
	if ni >= 0:
		return l[ni % l.size()]
	for w in [["katana", "R_Katana"], ["claymore", "R_Harvester"], ["great", "R_Zwei"], ["scythe", "R_Scythe"], ["cleaver", "R_Axe_War"]]:
		if id.contains(w[0]) and (w[1] in l or w[1] == "R_Katana" and node.begins_with("1H_Sword")):
			return w[1]
	return l[absi(id.hash()) % l.size()] if id != "" else l[0]
