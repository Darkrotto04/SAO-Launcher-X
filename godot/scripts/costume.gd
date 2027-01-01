extends RefCounted
## Kostum badan penuh (tools/make_costumes.py): satu set baju, zirah, sarung tangan, dan sepatu dari patung karakter.
## Kostum hanya tampilan: angka tetap dari perlengkapan yang dipakai. Senjata tetap milik pemain.
## Setiap model dipakai utuh (kepala, rambut, badan), dan hanya untuk jenis kelamin yang sama dengan karakternya.

const DIR := "res://costumes/"
## id: nama, jenis kelamin, job yang boleh memakai (pertama = utama), lengan santai dari pinggul, pembuat (costumes/CREDITS.txt)
const LIST := {
	"lancer": {"name": "Ksatria Naga Perak", "sex": "MALE", "cls": ["KNIGHT"], "arm": 0.12, "by": "dnovak2"},
	"white": {"name": "Pedang Putih", "sex": "MALE", "cls": ["SWORDSMAN"], "arm": 0.08, "by": "larskeller"},
	"knight": {"name": "Ksatria Api Hitam", "sex": "MALE", "cls": ["KNIGHT"], "arm": 0.12, "by": "ItsKrish7"},
	"paladin": {"name": "Paladin Bersayap", "sex": "FEMALE", "cls": ["KNIGHT"], "arm": 0.10, "by": "sarayilmaz65"},
	"protector": {"name": "Pelindung Nemesis", "sex": "MALE", "cls": ["SWORDSMAN"], "arm": 0.16, "by": "Atahan3D"},
	"swordf": {"name": "Pendekar Utara", "sex": "FEMALE", "cls": ["SWORDSMAN"], "arm": 0.10, "by": "Abrazafarolas"},
	"wraith": {"name": "Bayangan Malam", "sex": "MALE", "cls": ["ASSASSIN"], "arm": 0.10, "by": "Atahan3D"},
	"ronin": {"name": "Ronin", "sex": "MALE", "cls": ["ASSASSIN", "SWORDSMAN"], "arm": 0.12, "by": "diegokelly96"},
	"bard": {"name": "Pemburu Rimba", "sex": "MALE", "cls": ["ARCHER"], "arm": 0.12, "by": "gjansen1"},
	"demon": {"name": "Raja Kegelapan", "sex": "MALE", "cls": ["MAGE"], "arm": 0.14, "by": "alinatan55"},
	"light": {"name": "Pembawa Cahaya", "sex": "MALE", "cls": ["CLERIC"], "arm": 0.16, "by": "rebusitwendell.pdm"},
	"assassin": {"name": "Kunoichi Merah", "sex": "FEMALE", "cls": ["ASSASSIN"], "arm": -0.02, "by": "rubennakamura"},
	"archer": {"name": "Valkyrie Merah", "sex": "FEMALE", "cls": ["ARCHER"], "arm": 0.05, "by": "Atahan3D"},
	"mage": {"name": "Penyihir Senja", "sex": "FEMALE", "cls": ["MAGE"], "arm": 0.02, "by": "Atahan3D"},
	"nun": {"name": "Biarawati Malam", "sex": "FEMALE", "cls": ["CLERIC"], "arm": 0.08, "by": "lucianasser"},
}
const SHADER := """
shader_type spatial;
render_mode cull_back, specular_disabled;      // patungnya tertutup; sisi dalam kain tipis tidak boleh tembus
uniform sampler2D a_tex : source_color, filter_linear_mipmap_anisotropic;
uniform sampler2D n_tex : hint_default_white, filter_linear_mipmap_anisotropic;
uniform vec3 skin = vec3(1.0);
uniform float lean = 0.0;
uniform float glow = 0.0;
varying float sk;
varying float metal;
varying float rough;
void vertex() {
	// kain dan rambut lepas tertinggal saat bergerak dan berayun pelan saat diam
	float s = COLOR.r * COLOR.r;
	vec3 w = vec3(0.016 * sin(TIME * 1.7 + VERTEX.y * 5.0), 0.0, 0.020 * sin(TIME * 2.3 + VERTEX.x * 7.0));
	VERTEX += (vec3(0.0, lean * 0.07, -lean * 0.20) + w) * s;
	sk = COLOR.g;
}
void fragment() {
	vec4 n = texture(n_tex, UV);
	vec3 m = vec3(n.xy * 2.0 - 1.0, 0.0);
	m.z = sqrt(max(1.0 - dot(m.xy, m.xy), 0.05));
	NORMAL = normalize(mix(NORMAL, normalize(TANGENT * m.x + BINORMAL * m.y + NORMAL * m.z), FRONT_FACING ? 0.9 : 0.0));
	rough = clamp(n.b, 0.22, 1.0);
	metal = n.a;
	vec3 c = texture(a_tex, UV).rgb;
	// logam: tanpa peta pantulan, warna dasarnya digelapkan dan kilaunya datang dari cahaya
	ALBEDO = mix(c * mix(vec3(1.0), skin, sk), c * c * 0.42 + c * 0.05, metal);
	EMISSION = c * glow;
	ROUGHNESS = 1.0;
}
void light() {
	float n = dot(NORMAL, LIGHT);
	vec3 h = normalize(LIGHT + VIEW);
	float p = mix(90.0, 7.0, rough);
	float s = pow(max(dot(NORMAL, h), 0.0), p) * mix(0.55, 0.03, rough) * (0.35 + 1.3 * metal);
	DIFFUSE_LIGHT += (0.035 + 0.31 * smoothstep(-0.25, 0.65, n)) * ATTENUATION * LIGHT_COLOR / PI;
	SPECULAR_LIGHT += s * step(0.0, n) * ATTENUATION * LIGHT_COLOR / PI;
}
"""
static var _cache := {}
static var _sh: Shader = null

static func ids_for(cls: String, sex: String, more: Array = []) -> Array:
	return LIST.keys().filter(func(k: String) -> bool:
		if LIST[k]["sex"] != sex or not has(k):
			return false
		for c in [cls] + more:
			if str(c) in LIST[k]["cls"]:
				return true
		return false)

## Model yang dipakai karakter ini: pilihan pemain ("" = model anime), atau model utama job-nya.
static func pick(choice, cls: String, sex: String, more: Array = []) -> String:
	var l := ids_for(cls, sex, more)
	if choice is Dictionary and choice.has("id"):
		var id := str(choice["id"])
		if id == "" or id in l:
			return id
	return "" if l.is_empty() else str(l[0])

static func has(id: String) -> bool:
	return LIST.has(id) and FileAccess.file_exists(DIR + id + ".json")

## {"info": json, "body": Mesh, "head": Mesh, "mat": ShaderMaterial}
static func data(id: String) -> Dictionary:
	if _cache.has(id):
		return _cache[id]
	if not has(id):
		return {}
	var info: Dictionary = JSON.parse_string(FileAccess.get_file_as_string(DIR + id + ".json"))
	var raw := FileAccess.get_file_as_bytes(DIR + id + ".cos").decompress(int(info["size"]), FileAccess.COMPRESSION_GZIP)
	if raw.size() != int(info["size"]):
		return {}
	var out := {"info": info}
	for p in info["parts"]:
		var n := int(p["v"])
		var at := int(p["at"])
		var f := raw.slice(at, at + n * 32).to_float32_array()
		at += n * 32
		var v := PackedVector3Array()
		var nr := PackedVector3Array()
		var uv := PackedVector2Array()
		var col := PackedColorArray()
		var bo := PackedInt32Array()
		var we := PackedFloat32Array()
		v.resize(n); nr.resize(n); uv.resize(n); col.resize(n); bo.resize(n * 4); we.resize(n * 4)
		for i in n:
			v[i] = Vector3(f[i * 3], f[i * 3 + 1], f[i * 3 + 2])
			var k := n * 3 + i * 3
			nr[i] = Vector3(f[k], f[k + 1], f[k + 2])
			uv[i] = Vector2(f[n * 6 + i * 2], f[n * 6 + i * 2 + 1])
			col[i] = Color(raw[at + i * 2] / 255.0, raw[at + i * 2 + 1] / 255.0, 0.0)
		at += n * 2
		for i in n * 4:
			bo[i] = raw[at + i]
			we[i] = raw[at + n * 4 + i] / 255.0
		at += n * 8
		var arr := []
		arr.resize(Mesh.ARRAY_MAX)
		arr[Mesh.ARRAY_VERTEX] = v
		arr[Mesh.ARRAY_NORMAL] = nr
		arr[Mesh.ARRAY_TEX_UV] = uv
		arr[Mesh.ARRAY_COLOR] = col
		arr[Mesh.ARRAY_BONES] = bo
		arr[Mesh.ARRAY_WEIGHTS] = we
		arr[Mesh.ARRAY_INDEX] = raw.slice(at, at + int(p["i"]) * 4).to_int32_array()
		var st := SurfaceTool.new()
		st.create_from_arrays(arr)
		st.generate_tangents()
		out[str(p["n"])] = st.commit()
	if _sh == null:
		_sh = Shader.new()
		_sh.code = SHADER
	var m := ShaderMaterial.new()
	m.shader = _sh
	m.set_shader_parameter("a_tex", load(DIR + id + "_a.webp"))
	m.set_shader_parameter("n_tex", load(DIR + id + "_n.webp"))
	out["mat"] = m
	_cache[id] = out
	return out

## Pasang pada kerangka VRoid. Sendi kerangka dipindah ke letak sendi patung, dan pose patung menjadi pose ikat,
## jadi bentuknya tidak berubah selama karakter berdiri. @return {"nodes", "hips", "feet", "k", "mat"}
static func put(sk: Skeleton3D, id: String) -> Dictionary:
	var d := data(id)
	if d.is_empty():
		return {}
	var head_y := sk.get_bone_global_rest(sk.find_bone("J_Bip_C_Head")).origin.y
	var bones: Array = d["info"]["bones"]
	var k := 1.0
	for b in bones:
		if b["n"] == "J_Bip_C_Head":
			k = head_y / float(b["p"][1])
	var skin := Skin.new()
	var at := {}
	for b in bones:
		var i := sk.find_bone(b["n"])
		var r: Array = b["r"]
		var g := Transform3D(Basis(Vector3(r[0], r[1], r[2]), Vector3(r[3], r[4], r[5]), Vector3(r[6], r[7], r[8])), _v(b["p"]) * k)
		# titik patung (tinggi 1) -> ruang tulang dalam meter
		skin.add_bind(i, g.affine_inverse() * Transform3D(Basis.IDENTITY.scaled(Vector3.ONE * k), Vector3.ZERO))
		at[b["n"]] = _v(b["p"]) * k
		if b["n"] != "J_Bip_C_Hips":
			sk.set_bone_pose_position(i, _v(b["at"]) * k)
	var hr := sk.get_bone_rest(sk.find_bone("J_Bip_C_Hips")).origin
	var mat: ShaderMaterial = (d["mat"] as ShaderMaterial).duplicate()
	var nodes := []
	for part in ["body", "head"]:
		if not d.has(part):
			continue
		var mi := MeshInstance3D.new()
		mi.name = "Costume_" + part
		mi.mesh = d[part]
		mi.skin = skin
		mi.material_override = mat
		mi.extra_cull_margin = 1.0
		sk.add_child(mi)
		mi.skeleton = NodePath("..")
		nodes.append(mi)
	return {"nodes": nodes, "hips": Vector3(hr.x, (at["J_Bip_C_Hips"] as Vector3).y, hr.z), "at": at, "mat": mat}

static func _v(a: Array) -> Vector3:
	return Vector3(a[0], a[1], a[2])
