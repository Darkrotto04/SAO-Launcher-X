extends RefCounted
## Material bertekstur untuk bangunan, dinding, lantai, dan batu. Koordinat tekstur dihitung dari
## posisi dunia dan arah permukaan, jadi kotak/prisma/kerucut buatan kode tidak perlu UV:
## baris bata dan genteng selalu mendatar, dan ukurannya sama di semua benda.
## Warna palet tetap berlaku (tekstur sudah dinormalkan oleh tools/make_env_textures.py).

const DIR := "res://textures/"

## ukuran satu ulangan tekstur dalam meter, kekuatan normal, kekasaran
const KIND := {
	"ashlar": [3.4, 1.0, 0.9], "fieldstone": [3.0, 1.0, 0.92], "brick": [2.4, 1.0, 0.92], "sandstone": [3.6, 1.0, 0.9],
	"plaster": [4.0, 0.7, 0.95], "wood": [2.2, 0.9, 0.82], "tile": [2.4, 1.0, 0.75], "slate": [2.6, 1.0, 0.7],
	"shingle": [2.6, 1.0, 0.85], "flag": [3.2, 1.0, 0.85], "marble": [4.0, 0.6, 0.45], "rock": [5.0, 1.0, 0.95],
	"woodv": [2.2, 0.9, 0.82], "cobble": [2.6, 1.0, 0.85],
}

static var _mats := {}
static var _tex := {}
static var _shaders := {}
static var detail := true   # peta normal (mati di kualitas Hemat)

const CODE := """
shader_type spatial;
//DEFS
uniform vec4 tint : source_color = vec4(1.0);
uniform sampler2D tex_c : repeat_enable, filter_linear_mipmap_anisotropic;
uniform sampler2D tex_n : repeat_enable, filter_linear_mipmap;
uniform float size = 3.0;
uniform float bump = 1.0;
uniform float rough = 0.9;
uniform float moss = 0.0;
uniform float swap = 0.0;
varying vec3 wp;
varying vec3 wn;
varying vec2 suv;
// arah mendatar dan arah turun pada permukaan bernormal n
void frame(vec3 n, out vec3 t, out vec3 b) {
	if (abs(n.y) > 0.92) {
		t = vec3(1.0, 0.0, 0.0);
		b = vec3(0.0, 0.0, 1.0);
	} else {
		t = normalize(vec3(n.z, 0.0, -n.x));
		b = normalize(cross(t, n));
		if (b.y > 0.0) b = -b;
	}
}
void vertex() {
	wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	mat3 m = mat3(MODEL_MATRIX);
	wn = normalize(m[0] * NORMAL.x / dot(m[0], m[0]) + m[1] * NORMAL.y / dot(m[1], m[1]) + m[2] * NORMAL.z / dot(m[2], m[2]));
	vec3 t;
	vec3 b;
	frame(wn, t, b);
	suv = vec2(dot(wp, t), dot(wp, b)) / size;
#ifdef ROUND
	if (abs(NORMAL.y) < 0.92) {
		float r = length(m[0]) * 0.5;
		suv = vec2(UV.x * max(1.0, floor(6.2832 * r / size + 0.5)), -wp.y / size);
	}
#endif
}
void fragment() {
	vec3 n = normalize(wn);
	vec3 gn = n;
	vec3 t;
	vec3 b;
	frame(n, t, b);
	vec2 uv = suv;
	if (swap > 0.5) {
		uv = uv.yx;
		vec3 t0 = t;
		t = b;
		b = t0;
	}
	vec3 c = texture(tex_c, uv).rgb / 0.6;
	float macro = texture(tex_c, wp.xz * 0.021 + wp.y * 0.013).g / 0.6;
	c *= mix(0.86, 1.12, clamp(macro - 0.5, 0.0, 1.0));
	vec3 col = tint.rgb * c * c * 0.86;
	float m = moss * smoothstep(0.55, 0.9, n.y + (macro - 1.0) * 0.6);
	col = mix(col, vec3(0.10, 0.16, 0.04) * c, m);
	ALBEDO = col;
	ROUGHNESS = rough;
	SPECULAR = 0.3;
#ifdef BUMP
	vec3 nm = texture(tex_n, uv).xyz * 2.0 - 1.0;
	vec3 bn = normalize(gn + (t * nm.x + b * nm.y) * bump);
	NORMAL = normalize((VIEW_MATRIX * vec4(bn, 0.0)).xyz);
#else
	NORMAL = normalize((VIEW_MATRIX * vec4(gn, 0.0)).xyz);
#endif
}
"""

static func tex(name: String) -> Texture2D:
	if not _tex.has(name):
		var p := DIR + name + ".jpg"
		_tex[name] = load(p) if ResourceLoader.exists(p) else null
	return _tex[name]

static func _shader(round_: bool) -> Shader:
	var key := "%s%s" % [round_, detail]
	if not _shaders.has(key):
		var s := Shader.new()
		var defs := ("#define ROUND\n" if round_ else "") + ("#define BUMP\n" if detail else "")
		s.code = CODE.replace("//DEFS", defs)
		_shaders[key] = s
	return _shaders[key]

static func mat(kind: String, c: Color, round_ := false, moss := 0.0) -> Material:
	var key := "%s|%s|%s|%s|%s" % [kind, c, round_, moss, detail]
	if _mats.has(key):
		return _mats[key]
	var m := ShaderMaterial.new()
	m.shader = _shader(round_)
	var k: Array = KIND[kind]
	m.set_shader_parameter("tint", c)
	var file := "wood" if kind == "woodv" else kind
	m.set_shader_parameter("tex_c", tex(file + "_c"))
	m.set_shader_parameter("tex_n", tex(file + "_n"))
	m.set_shader_parameter("swap", 1.0 if kind == "woodv" else 0.0)
	m.set_shader_parameter("size", k[0])
	m.set_shader_parameter("bump", k[1])
	m.set_shader_parameter("rough", k[2])
	m.set_shader_parameter("moss", moss)
	_mats[key] = m
	return m

const ROCK_CODE := """
shader_type spatial;
//DEFS
uniform vec4 tint : source_color = vec4(1.0);
uniform sampler2D tex_c : repeat_enable, filter_linear_mipmap;
uniform sampler2D tex_n : repeat_enable, filter_linear_mipmap;
uniform float moss = 0.4;
varying vec3 wp;
varying vec3 wn;
void vertex() {
	wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wn = normalize((MODEL_MATRIX * vec4(NORMAL, 0.0)).xyz);
}
void fragment() {
	vec3 n = normalize(wn + vec3(0.0, 0.0001, 0.0));
	vec3 w = n * n;          // tanpa pow(): pow(0) memberi NaN (bercak hitam) di sebagian GPU Adreno
	w = w * w + 0.00001;
	w /= w.x + w.y + w.z;
	vec3 p = wp / 3.2;
	vec3 c = (texture(tex_c, p.zy).rgb * w.x + texture(tex_c, p.xz).rgb * w.y + texture(tex_c, p.xy).rgb * w.z) / 0.6;
	float m = moss * smoothstep(0.45, 0.85, n.y + (c.g - 1.0) * 0.5);
	ALBEDO = mix(tint.rgb * c * c, vec3(0.16, 0.24, 0.07) * (0.5 + 0.6 * c), m * 0.8);
	ROUGHNESS = 0.95;
	SPECULAR = 0.2;
#ifdef BUMP
	vec3 a = texture(tex_n, p.zy).xyz * 2.0 - 1.0;
	vec3 b = texture(tex_n, p.xz).xyz * 2.0 - 1.0;
	vec3 d = texture(tex_n, p.xy).xyz * 2.0 - 1.0;
	n = normalize(n + (vec3(0.0, a.y, a.x) * w.x + vec3(b.x, 0.0, b.y) * w.y + vec3(d.x, d.y, 0.0) * w.z) * 1.1);
#endif
	NORMAL = normalize((VIEW_MATRIX * vec4(n, 0.0)).xyz);
}
"""

static func rock(c: Color, moss: float) -> Material:
	var key := "rockmesh|%s|%s|%s" % [c, moss, detail]
	if not _mats.has(key):
		var sk := "rock%s" % detail
		if not _shaders.has(sk):
			var s := Shader.new()
			s.code = ROCK_CODE.replace("//DEFS", "#define BUMP" if detail else "")
			_shaders[sk] = s
		var m := ShaderMaterial.new()
		m.shader = _shaders[sk]
		m.set_shader_parameter("tint", c)
		m.set_shader_parameter("tex_c", tex("rock_c"))
		m.set_shader_parameter("tex_n", tex("rock_n"))
		m.set_shader_parameter("moss", moss)
		_mats[key] = m
	return _mats[key]

## Model lama bertekstur palet (KayKit): detail bata/kayu/genteng dipilih dari warna paletnya.
const KIT_CODE := """
shader_type spatial;
//DEFS
uniform sampler2D atlas : source_color, filter_linear_mipmap;
uniform vec4 tint : source_color = vec4(1.0);
uniform sampler2D stone_c : repeat_enable, filter_linear_mipmap;
uniform sampler2D stone_n : repeat_enable, filter_linear_mipmap;
uniform sampler2D wood_c : repeat_enable, filter_linear_mipmap;
uniform sampler2D roof_c : repeat_enable, filter_linear_mipmap;
varying vec3 wp;
varying vec3 wn;
void vertex() {
	wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wn = normalize((MODEL_MATRIX * vec4(NORMAL, 0.0)).xyz);
}
void fragment() {
	vec3 base = texture(atlas, UV).rgb;
	vec3 n = normalize(wn);
	bool fl = abs(n.y) > 0.92;
	vec3 t = fl ? vec3(1.0, 0.0, 0.0) : normalize(vec3(n.z, 0.0, -n.x));
	vec3 b = fl ? vec3(0.0, 0.0, 1.0) : normalize(cross(t, n));
	if (!fl && b.y > 0.0) b = -b;
	vec2 uv = vec2(dot(wp, t), dot(wp, b));
	float hi = max(base.r, max(base.g, base.b));
	float lo = min(base.r, min(base.g, base.b));
	float sat = (hi - lo) / max(hi, 0.001);
	float blue = smoothstep(0.02, 0.12, base.b - base.r);
	float brown = smoothstep(0.25, 0.45, sat) * step(base.b, base.g) * step(base.g, base.r) * (1.0 - blue);
	float stone = (1.0 - blue) * (1.0 - brown);
	vec3 cs = texture(stone_c, uv / 2.8).rgb / 0.6;
	vec3 cw = texture(wood_c, uv.yx / 1.8).rgb / 0.6;
	vec3 cr = texture(roof_c, uv / 2.4).rgb / 0.6;
	vec3 d = cs * stone + cw * brown + cr * blue;
	float g = dot(base, vec3(0.3, 0.59, 0.11));
	// palet mainan dikalemkan: kayu cokelat tua, atap biru batu
	vec3 col = mix(vec3(g), base, 0.62) * (1.0 - 0.35 * brown - 0.3 * blue);
	ALBEDO = col * tint.rgb * d * d * 0.86;
	ROUGHNESS = 0.88;
	SPECULAR = 0.25;
#ifdef BUMP
	vec3 nm = texture(stone_n, uv / 2.8).xyz * 2.0 - 1.0;
	n = normalize(n + (t * nm.x + b * nm.y) * stone * 0.9);
#endif
	NORMAL = normalize((VIEW_MATRIX * vec4(n, 0.0)).xyz);
}
"""

static func kit(m: StandardMaterial3D, tint: Color) -> Material:
	if m == null or m.albedo_texture == null:
		return m
	var key := "kit|%s|%s|%s" % [m.albedo_texture.get_rid(), tint, detail]
	if not _mats.has(key):
		var sk := "kit%s" % detail
		if not _shaders.has(sk):
			var s := Shader.new()
			s.code = KIT_CODE.replace("//DEFS", "#define BUMP" if detail else "")
			_shaders[sk] = s
		var k := ShaderMaterial.new()
		k.shader = _shaders[sk]
		k.set_shader_parameter("atlas", m.albedo_texture)
		k.set_shader_parameter("tint", tint * m.albedo_color)
		k.set_shader_parameter("stone_c", tex("sandstone_c"))
		k.set_shader_parameter("stone_n", tex("sandstone_n"))
		k.set_shader_parameter("wood_c", tex("wood_c"))
		k.set_shader_parameter("roof_c", tex("slate_c"))
		_mats[key] = k
	return _mats[key]

## Pasang bahan kit() ke semua mesh di bawah n.
static func apply_kit(n: Node, tint := Color(1, 1, 1)) -> void:
	if n is MeshInstance3D and (n as MeshInstance3D).mesh:
		var mi := n as MeshInstance3D
		for i in mi.mesh.get_surface_count():
			var m := mi.get_active_material(i)
			if m is StandardMaterial3D:
				mi.set_surface_override_material(i, kit(m, tint))
	for c in n.get_children():
		apply_kit(c, tint)

## Tebak bahan dari warna dan bentuk (benda lama yang tidak menyebut bahan). "" = polos.
static func guess(shape: String, c: Color) -> String:
	if c.a < 0.999:
		return ""
	if shape in ["prism", "pyr", "cone"]:
		if c.v > 0.7 and c.s > 0.55 and c.h > 0.09 and c.h < 0.18:
			return ""   # emas
		return "slate" if c.s < 0.25 or (c.h > 0.45 and c.h < 0.75) else "tile"
	if shape == "sph":
		return ""
	if c.v < 0.22:
		return ""
	if c.s < 0.28:
		if c.v > 0.88:
			return "plaster" if shape == "box" else "marble"
		return "sandstone" if c.v > 0.6 else "ashlar"
	if c.h > 0.02 and c.h < 0.15 and c.s < 0.8:
		if c.v < 0.62:
			return "wood"
		return "sandstone" if c.s < 0.45 else ""
	return ""
