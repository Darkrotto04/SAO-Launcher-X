extends RefCounted
## Senjata CC0 (Quaternius) untuk boss dan pemain: bilah searah +Y, genggaman di titik asal.
## Bahan aslinya bernama (Steel, LightSteel, Gold, Wood, ...), jadi satu model bisa tampil dalam banyak tema
## logam: baja, emas, darah, es, bayangan, dan seterusnya.

const DIR := "res://weapons/"
## nama → [skala agar panjangnya pas (m), letak genggaman dari ujung bawah (bagian panjang)]
const DEF := {
	"Sword": [1.15, 0.10], "Sword_2": [1.15, 0.10], "Sword_3": [1.1, 0.12], "Sword_Golden": [1.2, 0.10], "Katana": [1.25, 0.14], "ShortSword": [0.95, 0.12],
	"Claymore": [1.75, 0.14], "Sword_Big": [1.7, 0.13], "Sword_Big2": [1.65, 0.13], "Axe": [1.2, 0.30], "Axe_Double": [1.35, 0.28], "Axe_Small": [0.85, 0.25],
	"Hammer_Double": [1.3, 0.28], "Hammer_Small": [0.95, 0.25], "Scythe": [1.75, 0.38], "Spear": [2.1, 0.40], "Dagger": [0.55, 0.16], "Dagger_2": [0.6, 0.16],
	"Bow_Evil": [1.35, 0.5], "Bow_Golden": [1.35, 0.5], "Bow_Wooden": [1.3, 0.5], "Bow_Wooden2": [1.3, 0.5],
	"Shield_Celtic_Golden": [0.95, 0.5], "Shield_Heater": [0.95, 0.5], "Shield_Heater_2": [0.95, 0.5], "Shield_Round": [0.85, 0.5], "Shield_Round_2": [0.85, 0.5],
}
## tema: bilah, tepi terang, hiasan, gagang, pendar (alpha = kuat)
const THEME := {
	"STEEL": ["8f98a6", "dfe6ee", "8a6a35", "3b2a1e", "00000000"], "IRON": ["4c525c", "8b93a0", "5a4630", "2a1f18", "00000000"],
	"BRONZE": ["a8682c", "e7b069", "6a3f1a", "35221a", "00000000"], "GOLD": ["c99a2e", "ffe08a", "8e1b1b", "33211a", "00000000"],
	"BLOOD": ["6e1016", "ff5a4a", "2a0c10", "1b0f12", "ff2a1a66"], "FROST": ["4a86b8", "d5f4ff", "c9d6e6", "26364d", "5ac8ff66"],
	"SHADOW": ["2a2438", "8f6bff", "1a1622", "14101a", "8a4bff66"], "MOSS": ["5f6a4a", "a8c06a", "4b3a22", "3a2a1a", "7adf4a44"],
	"HONEY": ["c08a1a", "ffd24a", "2a2018", "2a1c12", "ffb42a44"], "HOLY": ["d8dce6", "ffffff", "e0b34a", "4a3a5a", "ffe9a044"],
	"SLIME": ["3a78d8", "a8e0ff", "2a4a8a", "20305a", "4aa8ff66"],
}
static var _mats := {}
static var _size := {}

static func mat(theme: String, part: String) -> StandardMaterial3D:
	var k := theme + part
	if _mats.has(k):
		return _mats[k]
	var t: Array = THEME.get(theme, THEME["STEEL"])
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
