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
	"rose": {"name": "Ksatria Mawar Perak", "sex": "FEMALE", "cls": ["SWORDSMAN"], "arm": 0.12, "polish": 0.7, "by": "lkimura9"},
	"swordf": {"name": "Pendekar Utara", "sex": "FEMALE", "cls": [], "arm": 0.10, "by": "Abrazafarolas"},
	"wraith": {"name": "Bayangan Malam", "sex": "MALE", "cls": ["ASSASSIN"], "arm": 0.10, "by": "Atahan3D"},
	"ronin": {"name": "Ronin", "sex": "MALE", "cls": ["ASSASSIN", "SWORDSMAN"], "arm": 0.12, "by": "diegokelly96"},
	"bard": {"name": "Pemburu Rimba", "sex": "MALE", "cls": ["ARCHER"], "arm": 0.12, "by": "gjansen1"},
	"demon": {"name": "Raja Kegelapan", "sex": "MALE", "cls": ["MAGE"], "arm": 0.14, "by": "alinatan55"},
	"light": {"name": "Pembawa Cahaya", "sex": "MALE", "cls": ["CLERIC"], "arm": 0.16, "by": "rebusitwendell.pdm"},
	"assassin": {"name": "Kunoichi Merah", "sex": "FEMALE", "cls": ["ASSASSIN"], "arm": -0.02, "by": "rubennakamura"},
	"archer": {"name": "Valkyrie Merah", "sex": "FEMALE", "cls": ["ARCHER"], "arm": 0.05, "by": "Atahan3D"},
	"mage": {"name": "Penyihir Senja", "sex": "FEMALE", "cls": ["MAGE"], "arm": 0.02, "by": "Atahan3D"},
	"nun": {"name": "Biarawati Malam", "sex": "FEMALE", "cls": ["CLERIC"], "arm": 0.08, "by": "lucianasser"},
	# ras Dwarf: proporsi pendek dan kekar dari patung yang sama (tekstur "tex")
	"durn": {"name": "Penjaga Lentera", "sex": "MALE", "cls": ["KNIGHT"], "race": "DWARF", "arm": 0.20, "polish": 0.35, "by": "Atahan3D"},
	"dwarfm": {"name": "Penempa Gunung", "sex": "MALE", "cls": ["KNIGHT"], "race": "DWARF", "tex": "knight", "arm": 0.16, "by": "ItsKrish7"},
	"dwarff": {"name": "Perisai Gunung", "sex": "FEMALE", "cls": ["KNIGHT"], "race": "DWARF", "tex": "swordf", "arm": 0.12, "by": "Abrazafarolas"},
}
const Heads = preload("res://scripts/heads.gd")
const SHADER := """
shader_type spatial;
render_mode cull_back, specular_disabled;      // patungnya tertutup; sisi dalam kain tipis tidak boleh tembus
uniform sampler2D a_tex : source_color, filter_linear_mipmap_anisotropic;
uniform sampler2D n_tex : hint_default_white, filter_linear_mipmap_anisotropic;
// Warna selalu lewat source_color: renderer Vulkan menghitung linear, renderer GL dalam sRGB.
uniform vec3 skin_from : source_color = vec3(1.0);   // warna kulit rata-rata pada tekstur
uniform vec3 skin_to : source_color = vec3(1.0);     // warna kulit yang diinginkan
uniform vec4 hair : source_color = vec4(0.0);        // warna rambut, a = dipakai
uniform vec3 hair_mid : source_color = vec3(0.5);    // warna rata-rata rambut asli
uniform vec3 scalp : source_color = vec3(0.15);      // kulit kepala di bawah rambut
uniform vec4 iris : source_color = vec4(0.0);        // warna mata, a = dipakai
uniform vec3 mark : source_color = vec3(0.20, 0.05, 0.09);     // tato iblis
uniform vec3 stripe : source_color = vec3(0.19, 0.11, 0.07);   // loreng harimau
uniform vec4 eye_at = vec4(0.35, 0.0, 0.11, 0.09);
uniform vec4 cloth : source_color = vec4(0.0);       // kain di pangkal leher, a = dipakai
uniform float mask = 1.0;               // 0 = warna diambil langsung (telinga harimau, taring)
uniform float demon = 0.0;
uniform float beast = 0.0;
uniform float lean = 0.0;
uniform float glow = 0.0;
uniform float polish = 0.0;             // logam putih yang dipoles tetap terang
varying vec4 vc;
varying vec3 cp;                        // letak pada ruang wajah
varying float metal;
varying float rough;
void vertex() {
	// kain dan rambut lepas tertinggal saat bergerak dan berayun pelan saat diam
	float s = COLOR.r * COLOR.r;
	vec3 w = vec3(0.016 * sin(TIME * 1.7 + VERTEX.y * 5.0), 0.0, 0.020 * sin(TIME * 2.3 + VERTEX.x * 7.0));
	VERTEX += (vec3(0.0, lean * 0.07, -lean * 0.20) + w) * s;
	vc = COLOR;
	cp = CUSTOM0.xyz;
}
float hash(vec3 p) { return fract(sin(dot(p, vec3(12.9898, 78.233, 37.719))) * 43758.5453); }
float noise(vec3 p) {
	vec3 i = floor(p);
	vec3 f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
		mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
// satu goresan tato: garis meruncing dari y0 ke y1
float stroke(vec2 p, float y0, float y1, float x0, float bend, float w) {
	float t = (p.y - y0) / (y1 - y0);
	if (t < 0.0 || t > 1.0) { return 0.0; }
	float d = abs(p.x - x0 - bend * t * t);
	float h = w * sin(3.14159 * clamp(t * 0.9 + 0.1, 0.0, 1.0));
	return 1.0 - smoothstep(h * 0.6, h + 0.006, d);
}
void fragment() {
	vec4 n = texture(n_tex, UV);
	vec3 m = vec3(n.xy * 2.0 - 1.0, 0.0);
	m.z = sqrt(max(1.0 - dot(m.xy, m.xy), 0.05));
	NORMAL = normalize(mix(NORMAL, normalize(TANGENT * m.x + BINORMAL * m.y + NORMAL * m.z), FRONT_FACING ? 0.9 : 0.0));
	vec3 c = texture(a_tex, UV).rgb;
	float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
	float ax = abs(cp.x);
	float sk = smoothstep(0.25, 0.75, vc.g) * mask;
	rough = mix(clamp(n.b, 0.22, 1.0), 0.45, sk);      // kulit tidak pernah logam
	metal = n.a * (1.0 - sk);
	float face = step(-0.75, cp.z) * step(-1.3, cp.y);
	// mata: hanya bagian yang berwarna, putih dan garis hitamnya tetap
	vec2 e = vec2((ax - eye_at.x) / eye_at.z, (cp.y - eye_at.y) / eye_at.w);
	float in_eye = (1.0 - smoothstep(0.75, 1.15, length(e))) * face * mask;
	vec3 o = c * mix(vec3(1.0), clamp(skin_to / max(skin_from, vec3(0.01)), vec3(0.05), vec3(4.0)) * vec3(1.04, 1.0, 0.96), sk * (1.0 - in_eye));
	if (iris.a > 0.0) {
		float sat = (max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b))) / max(max(c.r, max(c.g, c.b)), 0.01);
		vec3 hue = c / max(max(c.r, max(c.g, c.b)), 0.01) - skin_from / max(max(skin_from.r, max(skin_from.g, skin_from.b)), 0.01);
		float k = in_eye * iris.a * smoothstep(0.10, 0.30, sat) * smoothstep(0.004, 0.03, l) * smoothstep(0.10, 0.24, length(hue));
		o = mix(o, iris.rgb * (0.30 + 1.1 * sqrt(l)), k);
	}
	if (beast > 0.0) {      // biji mata tegak
		float slit = 1.0 - smoothstep(0.10, 0.22, abs(e.x) + 0.18 * e.y * e.y);
		o = mix(o, vec3(0.006), slit * in_eye * step(abs(e.y), 0.85));
	}
	float hw = smoothstep(0.3, 0.7, vc.b) * mask;
	float rel = clamp(pow(l / max(dot(hair_mid, vec3(0.2126, 0.7152, 0.0722)), 0.002), 0.45 + 0.9 * dot(hair_mid, vec3(0.333))), 0.35, 1.45);
	o = mix(o, hair.rgb * rel * 0.85 + vec3(0.03) * max(rel - 1.0, 0.0), hw * hair.a);
	o = mix(o, scalp, vc.a * mask);
	if (demon > 0.0) {
		vec2 p = vec2(ax, cp.y);
		float t = stroke(p, -0.12, -0.78, 0.44, 0.16, 0.030);
		t = max(t, stroke(p, -0.10, -0.58, 0.58, 0.14, 0.026));
		t = max(t, stroke(p, 0.24, 0.66, 0.0, 0.0, 0.030));
		t = max(t, stroke(p, 0.30, 0.60, 0.10, 0.12, 0.020));
		t = max(t, stroke(p, 0.20, 0.50, 0.50, 0.10, 0.024));
		o = mix(o, mark, t * face * sk * 0.88 * demon);
	}
	if (beast > 0.0) {
		vec3 q = cp * vec3(1.0, 1.0, 0.8);
		float wv = noise(q * 2.3) * 2.4 + noise(q * 6.0) * 0.7;
		float st = sin(cp.y * 17.0 + wv * 2.6 + ax * 4.0);
		float side = mix(1.0, max(smoothstep(0.30, 0.50, ax) * step(cp.y, 0.1), smoothstep(0.26, 0.40, cp.y)), face * step(-1.05, cp.y));
		o = mix(o, stripe, smoothstep(0.62, 0.86, st) * side * sk * 0.72 * beast * (1.0 - in_eye));
	}
	o = mix(o, cloth.rgb, cloth.a * step(cp.y, -1.62 - 0.35 * cp.x * cp.x * step(0.0, cp.z + 0.95)));
	// logam: tanpa peta pantulan, warna dasarnya digelapkan dan kilaunya datang dari cahaya
	ALBEDO = mix(o, mix(o * o * 0.42 + o * 0.05, o * 0.72 + vec3(0.02), polish), metal);
	EMISSION = o * glow;
	ROUGHNESS = 1.0;
}
void light() {
	float n = dot(NORMAL, LIGHT);
	vec3 h = normalize(LIGHT + VIEW);
	float p = mix(90.0, 7.0, rough);
	float s = pow(max(dot(NORMAL, h), 0.0001), p) * mix(0.55, 0.03, rough) * (0.35 + 1.3 * metal);
	DIFFUSE_LIGHT += (0.035 + 0.31 * smoothstep(-0.25, 0.65, n)) * ATTENUATION * LIGHT_COLOR / PI;
	SPECULAR_LIGHT += s * step(0.0, n) * ATTENUATION * LIGHT_COLOR / PI;
}
"""
static var _cache := {}
static var _sh: Shader = null

static func ids_for(cls: String, sex: String, more: Array = [], race := "") -> Array:
	var dwarf := race == "DWARF" and cls == "KNIGHT"
	return LIST.keys().filter(func(k: String) -> bool:
		if LIST[k]["sex"] != sex or not has(k) or LIST[k].has("race") != dwarf:
			return false
		for c in [cls] + more:
			if str(c) in LIST[k]["cls"]:
				return true
		return false)

## Model yang dipakai karakter ini: pilihan pemain ("" = model anime), atau model utama job-nya.
static func pick(choice, cls: String, sex: String, more: Array = [], race := "") -> String:
	var l := ids_for(cls, sex, more, race)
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
	var fr: Dictionary = info["face"]
	var fo := _v(fr["o"])
	var fb := frame(fr)
	var fs := float(fr["s"])
	for p in info["parts"]:
		var n := int(p["v"])
		var at := int(p["at"])
		var f := raw.slice(at, at + n * 32).to_float32_array()
		at += n * 32
		var v := PackedVector3Array()
		var nr := PackedVector3Array()
		var uv := PackedVector2Array()
		var col := PackedColorArray()
		var cu := PackedFloat32Array()
		var ears := PackedInt32Array()
		cu.resize(n * 3)
		var bo := PackedInt32Array()
		var we := PackedFloat32Array()
		v.resize(n); nr.resize(n); uv.resize(n); col.resize(n); bo.resize(n * 4); we.resize(n * 4)
		for i in n:
			v[i] = Vector3(f[i * 3], f[i * 3 + 1], f[i * 3 + 2])
			var k := n * 3 + i * 3
			nr[i] = Vector3(f[k], f[k + 1], f[k + 2])
			uv[i] = Vector2(f[n * 6 + i * 2], f[n * 6 + i * 2 + 1])
			col[i] = Color(raw[at + i * 4] / 255.0, raw[at + i * 4 + 1] / 255.0, raw[at + i * 4 + 2] / 255.0, 0.0)
			if raw[at + i * 4 + 3] > 127:
				ears.append(i)
			var q := (fb.transposed() * (v[i] - fo)) / fs
			cu[i * 3] = q.x
			cu[i * 3 + 1] = q.y
			cu[i * 3 + 2] = q.z
		at += n * 4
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
		out[str(p["n"])] = _mesh(arr, cu)
		if not ears.is_empty() and info.has("round"):
			# telinga runcing bawaan patung didorong masuk ke sela rambut
			var ro: Dictionary = info["round"]
			var ri: Array = ro["i"]
			for j in ri.size():
				var i := int(ri[j])
				v[i] = Vector3(ro["p"][j * 3], ro["p"][j * 3 + 1], ro["p"][j * 3 + 2])
			arr[Mesh.ARRAY_VERTEX] = v
			out[str(p["n"]) + "_round"] = _mesh(arr, cu)
	if _sh == null:
		_sh = Shader.new()
		_sh.code = SHADER
	var m := ShaderMaterial.new()
	m.shader = _sh
	var tid := str(LIST[id].get("tex", id))
	m.set_shader_parameter("a_tex", load(DIR + tid + "_a.webp"))
	m.set_shader_parameter("n_tex", load(DIR + tid + "_n.webp"))
	m.set_shader_parameter("polish", float(LIST[id].get("polish", 0.0)))
	out["mat"] = m
	_cache[id] = out
	return out

static func _mesh(arr: Array, cu: PackedFloat32Array) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.create_from_arrays(arr)
	st.generate_tangents()
	var a := st.commit_to_arrays()
	a[Mesh.ARRAY_CUSTOM0] = cu
	var m := ArrayMesh.new()
	m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, a, [], {}, Mesh.ARRAY_CUSTOM_RGB_FLOAT << Mesh.ARRAY_FORMAT_CUSTOM0_SHIFT)
	return m

## Kolom basis = sumbu wajah (kanan-kiri, atas, depan) pada patung.
static func frame(fr: Dictionary) -> Basis:
	var r: Array = fr["r"]
	return Basis(Vector3(r[0], r[1], r[2]), Vector3(r[3], r[4], r[5]), Vector3(r[6], r[7], r[8]))

static func _lin(a) -> Vector3:
	if not (a is Array) or a.size() < 3:
		return Vector3.ZERO
	var c := Color(a[0], a[1], a[2]).srgb_to_linear()
	return Vector3(c.r, c.g, c.b)

static func _col(v: Vector3, a := 1.0) -> Color:
	return Color(v.x, v.y, v.z, a).clamp().linear_to_srgb()

static func _hexlin(h: String) -> Vector3:
	var c := Color.html(h).srgb_to_linear()
	return Vector3(c.r, c.g, c.b)

## "h=archer;f=mage;e=ELF;c=hse" -> {"h", "f", "e", "c"}: rambut, wajah, telinga, dan apa saja yang dipilih pemain
## (h warna rambut, s kulit, e mata, w bentuk wajah, y bentuk mata, x ekspresi). Yang tidak dipilih tetap bawaan model.
static func choices(lk: Dictionary) -> Dictionary:
	var out := {"h": "", "f": "", "e": "", "c": ""}
	for kv in str(lk.get("real", "")).split(";", false):
		var p := kv.split("=")
		if p.size() == 2 and out.has(p[0]):
			out[p[0]] = p[1]
	return out

## Pasang pada kerangka VRoid. Sendi kerangka dipindah ke letak sendi patung, dan pose patung menjadi pose ikat,
## jadi bentuknya tidak berubah selama karakter berdiri. lk = tampilan karakter (ras, wajah, rambut, warna).
## @return {"nodes", "hips", "feet", "k", "mats"}
static func put(sk: Skeleton3D, id: String, lk: Dictionary = {}) -> Dictionary:
	var d := data(id)
	if d.is_empty():
		return {}
	var head_y := sk.get_bone_global_rest(sk.find_bone("J_Bip_C_Head")).origin.y
	var bones: Array = d["info"]["bones"]
	var k := 1.0
	for b in bones:
		if b["n"] == "J_Bip_C_Head":
			k = head_y / float(b["p"][1])
	# Dwarf: badan lebih pendek, kepala tidak ikut mengecil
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
	var sex := str(LIST[id]["sex"])
	var race := str(lk.get("race", "HUMAN"))
	var ch := choices(lk)
	var h := str(ch["h"])
	var f := str(ch["f"])
	if h != "" and not h in Heads.hair_ids(sex):
		h = ""
	if f != "" and not f in Heads.face_ids(sex):
		f = ""
	if id == "durn":      # helm dan janggutnya menyatu dengan patung
		h = ""
		f = ""
	if h == id and (f == "" or f == id) or f == id and h == "":      # rambut dan wajah sendiri = kepala asli
		h = ""
		f = ""
	# telinga harimau tidak muat di bawah topi, tudung, atau helm
	# bentuk wajah (w), mata (y), dan ekspresi (x) yang dipilih hanya ada pada kepala rakitan
	var shape := lk.duplicate()
	var shaped := false
	for e in [["w", "face", "OVAL"], ["y", "eyeStyle", "NATURAL"], ["x", "expression", "NEUTRAL"]]:
		if e[0] in str(ch["c"]) and id != "durn":
			shaped = true
		else:
			shape[e[1]] = e[2]
	var swap := h != "" or f != "" or shaped or id == "dwarfm" or (race == "BEASTKIN" and id in Heads.COVERED)
	if swap:
		h = h if h != "" else Heads.default_hair(id, sex)
		f = f if f != "" else Heads.default_face(id, sex)
	# ---- warna
	var info: Dictionary = d["info"]
	var base := _lin(info.get("skin"))
	var face_sk := _lin(Heads.piece("face_" + f)["info"]["sk"]) if swap and not Heads.piece("face_" + f).is_empty() else base
	var body := _lin(info.get("body"))
	if body != Vector3.ZERO:
		if base == Vector3.ZERO:
			base = body
	else:
		body = base
	if base == Vector3.ZERO:
		base = face_sk if face_sk != Vector3.ZERO else Vector3(0.60, 0.36, 0.25)
		body = base
	var want := body
	if id == "durn":      # kulit merah patungnya diganti rona manusia
		want = Vector3(0.35, 0.165, 0.10)
	if "s" in str(ch["c"]):
		want = _hexlin(str(lk.get("skin", "FFE3CF"))) * 0.86
		# warna pilihan terlalu kuning untuk kulit yang terkena cahaya: geser sedikit ke rona kulit alami
		want = want.lerp(Vector3(1.50, 0.90, 0.68) * want.dot(Vector3(0.2126, 0.7152, 0.0722)), 0.45)
	match race:
		"DEMON":
			want = (want * 0.42).lerp(Vector3.ONE * 0.125, 0.45)
		"BEASTKIN":
			want = want.lerp(Vector3(0.56, 0.27, 0.085), 0.40)
	var hair := Vector4(0, 0, 0, 0)
	if "h" in str(ch["c"]):
		var hc := _hexlin(str(lk.get("hair", "1C1C22")))
		hair = Vector4(hc.x, hc.y, hc.z, 1.0)
	elif id == "dwarfm" and str(ch["h"]) == "":
		hair = Vector4(0.235, 0.075, 0.022, 1.0)
	var iris := Vector4(0, 0, 0, 0)
	if "e" in str(ch["c"]):
		var ec := _hexlin(str(lk.get("eye", "2E7BE0")))
		iris = Vector4(ec.x, ec.y, ec.z, 1.0)
	elif race == "BEASTKIN":
		iris = Vector4(0.85, 0.42, 0.02, 1.0)
	elif race == "DEMON":
		iris = Vector4(0.62, 0.03, 0.03, 1.0)
	var nodes := []
	var mats := []
	var add := func(mesh: Mesh, mat: ShaderMaterial, nm: String, med: Vector3, hmid: Vector3, tint = null) -> ShaderMaterial:
		var m: ShaderMaterial = mat.duplicate()
		m.set_shader_parameter("skin_from", _col(med))
		m.set_shader_parameter("skin_to", _col(want))
		var hx: Vector4 = hair if tint == null else tint
		m.set_shader_parameter("hair", _col(Vector3(hx.x, hx.y, hx.z), hx.w))
		m.set_shader_parameter("hair_mid", _col(hmid))
		m.set_shader_parameter("iris", _col(Vector3(iris.x, iris.y, iris.z), iris.w))
		m.set_shader_parameter("demon", 1.0 if race == "DEMON" else 0.0)
		m.set_shader_parameter("beast", 1.0 if race == "BEASTKIN" else 0.0)
		var mi := MeshInstance3D.new()
		mi.name = "Costume_" + nm
		mi.mesh = mesh
		mi.skin = skin
		mi.material_override = m
		mi.extra_cull_margin = 1.0
		sk.add_child(mi)
		mi.skeleton = NodePath("..")
		nodes.append(mi)
		mats.append(m)
		return m
	var own_hair := _lin(info.get("hair"))
	# sisa rambut panjang di punggung ikut warna rambut pengganti
	var rest := hair
	if swap and hair.w == 0.0 and not Heads.piece("hair_" + h).is_empty():
		var hm := _lin(Heads.piece("hair_" + h)["info"]["med"])
		rest = Vector4(hm.x, hm.y, hm.z, 1.0)
	for nm in ["body", "collar"]:       # kerah dan syal tetap ada walau kepalanya diganti
		if d.has(nm):
			add.call(d[nm], d["mat"], nm, body if nm == "body" else base, own_hair, rest)
	if d.has("locks") and not swap:
		add.call(d["locks"], d["mat"], "locks", body, own_hair)
	var fr: Dictionary = info["face"]
	var pointy := race in ["ELF", "DEMON"]
	match str(ch["e"]):
		"ELF":
			pointy = true
		"HUMAN":
			pointy = false
	if not swap:
		if d.has("head"):
			var own_ears: bool = d.has("head_round")
			var mm: ShaderMaterial = add.call(d["head"] if pointy or not own_ears else d["head_round"], d["mat"], "head", base, own_hair)
			if fr.get("eye") is Array:
				mm.set_shader_parameter("eye_at", Vector4(fr["eye"][0], fr["eye"][1], fr["eye"][2] * 0.85, fr["eye"][3] * 0.85))
			if pointy and not own_ears and not id in Heads.COVERED:
				_ears(add, fr, bones, 1.0, null)
			if race == "DEMON" and fr.get("mouth") is Array and not id in ["knight", "protector", "wraith"]:
				_fang(add, fr, bones, _v(fr["mouth"]))
	else:
		_assemble(add, fr, bones, h, f, shape, hair, pointy, id)
	if race == "BEASTKIN":
		var ec := hair
		if ec.w == 0.0:        # telinga mengikuti warna rambut yang tampak
			ec = rest if rest.w > 0.0 else Vector4(own_hair.x, own_hair.y, own_hair.z, 1.0 if own_hair != Vector3.ZERO else 0.0)
		_tiger(add, fr, bones, ec, 0.34 if h == "paladin" or (not swap and id == "paladin") else 0.0)
	return {"nodes": nodes, "hips": Vector3(hr.x, (at["J_Bip_C_Hips"] as Vector3).y, hr.z), "at": at, "mats": mats}

static var _flat: ImageTexture = null
## Permukaan polos untuk potongan kepala: normal rata, agak kasar, bukan logam.
static func _plain(tex: Texture2D) -> ShaderMaterial:
	if _flat == null:
		var im := Image.create(4, 4, false, Image.FORMAT_RGBA8)
		im.fill(Color(0.5, 0.5, 0.62, 0.0))
		_flat = ImageTexture.create_from_image(im)
	var m := ShaderMaterial.new()
	m.shader = _sh
	m.set_shader_parameter("a_tex", tex)
	m.set_shader_parameter("n_tex", _flat)
	return m

static var _built := {}
## Potongan kepala (ruang wajah) menjadi mesh pada ruang patung. kind: 0 wajah, 1 rambut, 2 telinga/taring/jenggot.
static func _skinned(key: String, pc: Dictionary, v: PackedVector3Array, kind: int, fr: Dictionary, bones: Array) -> Mesh:
	if key != "" and _built.has(key):
		return _built[key]
	var o := _v(fr["o"])
	var b := frame(fr)
	var s := float(fr["s"])
	var hi := 0
	var ci := 0
	var ni := 0
	var jh := Vector3.ZERO
	var jn := Vector3.ZERO
	for i in bones.size():
		match str(bones[i]["n"]):
			"J_Bip_C_Head":
				hi = i
				jh = _v(bones[i]["p"])
			"J_Bip_C_Neck":
				ni = i
				jn = _v(bones[i]["p"])
			"J_Bip_C_UpperChest":
				ci = i
	var n := v.size()
	var pos := PackedVector3Array()
	var nr := PackedVector3Array()
	var col := PackedColorArray()
	var cu := PackedFloat32Array()
	var bo := PackedInt32Array()
	var we := PackedFloat32Array()
	pos.resize(n); nr.resize(n); col.resize(n); cu.resize(n * 3); bo.resize(n * 4); we.resize(n * 4)
	var c: PackedByteArray = pc["c"]
	var pn: PackedVector3Array = pc["n"]
	for i in n:
		var p := o + b * v[i] * s
		pos[i] = p
		nr[i] = (b * pn[i]).normalized()
		cu[i * 3] = v[i].x
		cu[i * 3 + 1] = v[i].y
		cu[i * 3 + 2] = v[i].z
		var low := clampf((jn.y - 0.01 - p.y) / 0.12, 0.0, 1.0) * 0.75
		var second := ci
		match kind:
			0:
				col[i] = Color(0.0, c[i * 2 + 1] / 255.0, 0.0, c[i * 2] / 255.0)
				# leher mengikuti tulang leher, pangkalnya dada
				if v[i].y < -1.02:
					low = clampf((-1.02 - v[i].y) / 0.45, 0.0, 1.0)
					second = ni if v[i].y > -1.75 else ci
				else:
					low = 0.0
			1:
				col[i] = Color(clampf((jh.y - p.y) / 0.25, 0.0, 1.0), 0.0, c[i * 2 + 1] / 255.0, 0.0)
			_:
				col[i] = Color(0.0, 1.0, 0.0, 0.0)
				low = 0.0
		bo[i * 4] = hi
		bo[i * 4 + 1] = second
		we[i * 4] = 1.0 - low
		we[i * 4 + 1] = low
	var arr := []
	arr.resize(Mesh.ARRAY_MAX)
	arr[Mesh.ARRAY_VERTEX] = pos
	arr[Mesh.ARRAY_NORMAL] = nr
	arr[Mesh.ARRAY_TEX_UV] = pc["uv"]
	arr[Mesh.ARRAY_COLOR] = col
	arr[Mesh.ARRAY_BONES] = bo
	arr[Mesh.ARRAY_WEIGHTS] = we
	arr[Mesh.ARRAY_INDEX] = pc["i"]
	var m := _mesh(arr, cu)
	if key != "":
		if _built.size() > 24:
			_built.clear()
		_built[key] = m
	return m

static func _mirror(pc: Dictionary, v: PackedVector3Array) -> Dictionary:
	var n: PackedVector3Array = (pc["n"] as PackedVector3Array).duplicate()
	for i in v.size():
		v[i].x = -v[i].x
		n[i].x = -n[i].x
	var idx: PackedInt32Array = (pc["i"] as PackedInt32Array).duplicate()
	for t in range(0, idx.size(), 3):
		var q := idx[t + 1]
		idx[t + 1] = idx[t + 2]
		idx[t + 2] = q
	var out := pc.duplicate()
	out["n"] = n
	out["i"] = idx
	out["v"] = v
	return out

static func _ears(add: Callable, fr: Dictionary, bones: Array, point: float, r) -> void:
	var e := Heads.piece("ear")
	if e.is_empty():
		return
	var v: PackedVector3Array = e["v"]
	if r != null:
		v = Heads.fit(v, e["a"], r)
	if point > 0.0:
		v = Heads.pointed(v, point)
	for side in 2:
		var p := e if side == 0 else _mirror(e, v.duplicate())
		add.call(_skinned("", p, v if side == 0 else p["v"], 2, fr, bones), _plain(e["tex"]), "ear%d" % side, _lin(e["info"]["sk"]), Vector3.ONE)

static func _fang(add: Callable, fr: Dictionary, bones: Array, at: Vector3) -> void:
	var v := PackedVector3Array()
	var n := PackedVector3Array()
	var uv := PackedVector2Array()
	var idx := PackedInt32Array()
	# satu taring kecil di satu sisi mulut, menjulur dari bibir atas
	for j in 5:
		for i in 7:
			var a := i * TAU / 7.0
			var t := j / 4.0
			var d := Vector3(cos(a), 0.0, sin(a))
			v.append(at + Vector3(0.0, 0.035 - 0.15 * t, 0.014 - 0.012 * t * t) + d * 0.027 * (1.0 - t * 0.96))
			n.append((d + Vector3(0, 0.2, 0)).normalized())
			uv.append(Vector2.ZERO)
	for j in 4:
		for i in 7:
			var a := j * 7 + i
			var b := j * 7 + (i + 1) % 7
			idx.append_array(PackedInt32Array([a, b + 7, b, a, a + 7, b + 7]))
	var c := PackedByteArray()
	c.resize(v.size() * 2)
	var im := Image.create(4, 4, false, Image.FORMAT_RGB8)
	im.fill(Color(0.96, 0.93, 0.84))
	var m: ShaderMaterial = add.call(_skinned("", {"n": n, "uv": uv, "c": c, "i": idx}, v, 2, fr, bones), _plain(ImageTexture.create_from_image(im)), "fang", Vector3.ONE, Vector3.ONE)
	m.set_shader_parameter("mask", 0.0)

static func _tiger(add: Callable, fr: Dictionary, bones: Array, hair: Vector4, lift: float) -> void:
	var im := Image.create(64, 64, false, Image.FORMAT_RGB8)
	var fur := Color(0.86, 0.47, 0.14)
	if hair.w > 0.0:
		fur = Color(hair.x, hair.y, hair.z).linear_to_srgb()
	for y in 64:
		for x in 64:
			var t := y / 63.0
			var c := fur.lerp(Color(0.10, 0.06, 0.05), smoothstep(0.55, 0.75, sin(t * 17.0 + 0.5)) * 0.85)
			c = c.lerp(Color(0.08, 0.05, 0.05), smoothstep(0.80, 0.92, t))
			if x >= 32:
				c = fur.lerp(Color(0.10, 0.06, 0.05), smoothstep(0.80, 0.95, t)).lerp(Color(0.80, 0.48, 0.44), smoothstep(0.25, 0.55, (x - 32) / 16.0) * (1.0 - smoothstep(0.75, 0.92, t)))
			im.set_pixel(x, y, c)
	var tex := ImageTexture.create_from_image(im)
	for s in [-1.0, 1.0]:
		var e := Heads.cat_ear(s, lift)
		var uv: PackedVector2Array = e["uv"]
		for i in uv.size():
			uv[i] = Vector2(0.25 + uv[i].x * 0.5, uv[i].y)
		var c := PackedByteArray()
		c.resize(uv.size() * 2)
		var m: ShaderMaterial = add.call(_skinned("", {"n": e["n"], "uv": uv, "c": c, "i": e["i"]}, e["v"], 2, fr, bones), _plain(tex), "cat%d" % int(s + 1.0), Vector3.ONE, Vector3.ONE)
		m.set_shader_parameter("mask", 0.0)

## Kepala rakitan: wajah + rambut + telinga pilihan, menggantikan kepala bawaan patung.
static func _assemble(add: Callable, fr: Dictionary, bones: Array, h: String, f: String, lk: Dictionary, hair: Vector4, pointy: bool, id: String) -> void:
	var fp := Heads.piece("face_" + f)
	var hp := Heads.piece("hair_" + h)
	if fp.is_empty() or hp.is_empty():
		return
	var r: PackedFloat32Array = fp["r"]
	var sig := "%s|%s|%s|%s" % [id, f, lk.get("face", ""), str(lk.get("eyeStyle", "")) + str(lk.get("expression", ""))]
	var med := _lin(hp["info"]["med"])
	var sc := Vector3(hair.x, hair.y, hair.z) if hair.w > 0.0 else med
	var e: Array = fp["info"]["eye"]
	var fv: PackedVector3Array = fp["v"]
	if not _built.has("f" + sig):
		fv = Heads.morph(fv, lk, fp["info"])
		var wide: float = {"swordf": 3.4, "dwarff": 3.4, "nun": 3.4, "wraith": 1.5, "mage": 3.6}.get(id, 0.0)
		if wide > 0.0:
			fv = Heads.shoulders(fv, wide)
	var m: ShaderMaterial = add.call(_skinned("f" + sig, fp, fv, 0, fr, bones), _plain(fp["tex"]), "face", _lin(fp["info"]["sk"]), Vector3.ONE)
	m.set_shader_parameter("eye_at", Vector4(e[0], e[1], e[2], e[3]))
	m.set_shader_parameter("scalp", _col(sc * 0.45))
	match id:
		"mage":
			m.set_shader_parameter("cloth", Color(0.69, 0.55, 0.70))
		"wraith":
			m.set_shader_parameter("cloth", Color(0.13, 0.14, 0.16))
	var key := "h%s|%s|%s" % [id, h, f]
	var hv: PackedVector3Array = hp["v"] if _built.has(key) else Heads.fit(hp["v"], hp["a"], r)
	add.call(_skinned(key, hp, hv, 1, fr, bones), _plain(hp["tex"]), "hair", Vector3.ONE, med)
	_ears(add, fr, bones, 1.0 if pointy else 0.0, r)
	if str(lk.get("race", "")) == "DEMON":
		_fang(add, fr, bones, _v(fp["info"]["mouth"]))
	if id == "dwarfm":
		var b := Heads.piece("beard")
		if not b.is_empty():
			add.call(_skinned("b" + id + f, b, Heads.fit(b["v"], b["a"], r), 1, fr, bones), _plain(b["tex"]), "beard", Vector3.ONE, _lin(b["info"]["med"]))

static func _v(a: Array) -> Vector3:
	return Vector3(a[0], a[1], a[2])
