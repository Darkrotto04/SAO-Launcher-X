extends RefCounted
## Kepala yang bisa dirakit untuk model realistis (tools/heads): wajah, rambut, telinga, dan jenggot.
## Semua potongan memakai ruang wajah yang sama: titik nol di antara mata, dagu di y = -1, z ke depan.
## Rambut menyimpan jari-jari kepala asalnya, jadi bisa ditempel rapat ke wajah mana pun (fit).

const DIR := "res://costumes/heads/"
## id potongan: [nama, khusus perempuan]
const HAIR := {
	"lancer": ["Pendek jabrik", false], "white": ["Pendek acak", false], "ronin": ["Kuncir samurai", false],
	"rose": ["Bob pendek", false], "swordf": ["Panjang belah tengah", false], "archer": ["Kepang panjang", true], "assassin": ["Kuncir tinggi", true], "paladin": ["Panjang mahkota", true]}
const FACES := {"archer": ["Anggun", "FEMALE"], "mage": ["Manis", "FEMALE"], "paladin": ["Ceria", "FEMALE"], "swordf": ["Tegas", "FEMALE"],
	"lancer": ["Tampan", "MALE"], "bard": ["Ramah", "MALE"]}
## Model tanpa rambut sendiri yang terlihat (topi, tudung, helm)
const COVERED := ["mage", "nun", "light", "bard", "knight", "protector", "wraith", "dwarfm"]
const CEN := Vector3(0, 0.05, -0.95)
const ST := 4.0
const PH0 := -1.25
const PH1 := PI * 0.5
static var _cache := {}

static func hair_ids(sex: String) -> Array:
	return HAIR.keys().filter(func(k: String) -> bool: return sex == "FEMALE" or not HAIR[k][1])

static func face_ids(sex: String) -> Array:
	return FACES.keys().filter(func(k: String) -> bool: return FACES[k][1] == sex)

static func default_face(model: String, sex: String) -> String:
	if FACES.has(model) and FACES[model][1] == sex:
		return model
	if sex == "FEMALE":
		return {"assassin": "paladin", "nun": "mage", "dwarff": "swordf"}.get(model, "archer")
	return {"ronin": "bard", "light": "bard", "protector": "bard", "dwarfm": "bard"}.get(model, "lancer")

static func default_hair(model: String, sex: String) -> String:
	if HAIR.has(model):
		return model
	if sex == "FEMALE":
		return "swordf" if model == "dwarff" else "paladin" if model == "nun" else "archer"
	return {"dwarfm": "swordf", "wraith": "white", "bard": "white"}.get(model, "lancer")

static func piece(name: String) -> Dictionary:
	if _cache.has(name):
		return _cache[name]
	var path := DIR + name
	if not FileAccess.file_exists(path + ".json"):
		return {}
	var info: Dictionary = JSON.parse_string(FileAccess.get_file_as_string(path + ".json"))
	var raw := FileAccess.get_file_as_bytes(path + ".cos").decompress(int(info["size"]), FileAccess.COMPRESSION_GZIP)
	if raw.size() != int(info["size"]):
		return {}
	var n := int(info["v"])
	var f := raw.slice(0, n * 36).to_float32_array()
	var v := PackedVector3Array()
	var nr := PackedVector3Array()
	var uv := PackedVector2Array()
	v.resize(n); nr.resize(n); uv.resize(n)
	for i in n:
		v[i] = Vector3(f[i * 3], f[i * 3 + 1], f[i * 3 + 2])
		var k := n * 3 + i * 3
		nr[i] = Vector3(f[k], f[k + 1], f[k + 2])
		uv[i] = Vector2(f[n * 6 + i * 2], f[n * 6 + i * 2 + 1])
	var at := n * 36
	var out := {"info": info, "v": v, "n": nr, "uv": uv, "a": f.slice(n * 8, n * 9), "c": raw.slice(at, at + n * 2), "i": raw.slice(at + n * 2).to_int32_array(), "tex": load(path + ".webp")}
	if info.has("rmap"):
		out["r"] = PackedFloat32Array(info["rmap"])
	_cache[name] = out
	return out

static func _asinh(x: float) -> float:
	return log(x + sqrt(x * x + 1.0))

## Jari-jari wajah ke arah titik p.
static func radius(r: PackedFloat32Array, p: Vector3) -> float:
	var q := p - CEN
	var l := maxf(q.length(), 1e-5)
	var u := 0.5 + 0.5 * _asinh(ST * atan2(q.x, q.z) / PI) / _asinh(ST)
	var w := (asin(clampf(q.y / l, -1.0, 1.0)) - PH1) / (PH0 - PH1)
	var x := clampf(u * 48.0 - 0.5, 0.0, 46.999)
	var y := clampf(w * 48.0 - 0.5, 0.0, 46.999)
	var i := int(x)
	var j := int(y)
	var fx := x - i
	var fy := y - j
	var k := j * 48 + i
	return lerpf(lerpf(r[k], r[k + 1], fx), lerpf(r[k + 48], r[k + 49], fx), fy)

## Tempelkan potongan ke wajah: yang menyentuh kepala asal tetap menyentuh kepala baru, yang menjuntai tidak berubah.
static func fit(v: PackedVector3Array, a: PackedFloat32Array, r: PackedFloat32Array) -> PackedVector3Array:
	var out := PackedVector3Array()
	out.resize(v.size())
	for i in v.size():
		var q := v[i] - CEN
		var l := maxf(q.length(), 1e-5)
		var b := radius(r, v[i])
		var m := l + (b - a[i]) * exp(-maxf(l - a[i], 0.0) / 0.5)
		out[i] = CEN + q / l * maxf(m, b - 0.02)
	return out

static func _bump(d: float, w: float) -> float:
	return exp(-d * d / (w * w))

## Bentuk wajah, mata, dan ekspresi: geseran halus di sekitar mata, mulut, pipi, dan rahang.
static func morph(v: PackedVector3Array, lk: Dictionary, info: Dictionary) -> PackedVector3Array:
	var shape := str(lk.get("face", "OVAL"))
	var eyes := str(lk.get("eyeStyle", "ROUND"))
	var ex := str(lk.get("expression", "NEUTRAL"))
	var ey: Array = info["eye"]
	var mo: Array = info["mouth"]
	var wide: float = {"ROUND": 0.055, "SLIM": -0.06}.get(shape, 0.0)
	var tilt: float = {"SHARP": 0.030, "CAT": 0.045, "SLEEPY": -0.025}.get(eyes, 0.0)
	var big: float = {"ROUND": 0.05, "SLEEPY": -0.10, "SHARP": -0.05, "CAT": 0.04}.get(eyes, 0.0)
	var smile: float = {"SMILE": 0.035, "GRIN": 0.065, "ANGRY": -0.030, "SAD": -0.050}.get(ex, 0.0)
	var brow: float = {"ANGRY": -0.050, "SAD": 0.045, "GRIN": 0.02}.get(ex, 0.0)
	var out := v.duplicate()
	for i in v.size():
		var p := v[i]
		if p.z < -1.1 or p.y < -1.15:
			continue
		var ax := absf(p.x)
		var s := signf(p.x)
		# pipi dan rahang
		if wide != 0.0:
			var k := _bump(p.y + 0.50, 0.42) * smoothstep(0.15, 0.55, ax) * smoothstep(-1.1, -0.6, p.z)
			p.x += s * wide * k
			p.y -= (0.03 if wide < 0.0 else -0.02) * _bump(p.y + 1.0, 0.25) * smoothstep(-0.6, 0.0, p.z)
		if p.z > -0.55:
			var d := Vector2(ax - float(ey[0]), p.y - float(ey[1]))
			var e := _bump(d.length(), 0.26)
			p.y += d.y * big * 2.2 * e + d.x * tilt * 5.0 * e
			p.x += s * d.x * big * 1.2 * e
			if brow != 0.0:
				var b := _bump(p.y - float(ey[1]) - 0.24, 0.13) * _bump(ax - 0.16, 0.17)
				p.y += brow * b
			if smile != 0.0:
				var m := Vector2(ax - float(mo[0]) * 1.25, p.y - float(mo[1]))
				var c := _bump(m.x, 0.15) * _bump(m.y, 0.12)
				p.y += smile * c
				p.x += s * absf(smile) * 0.45 * c
				if smile > 0.0:
					p.y += smile * 0.35 * _bump(p.y + 0.33, 0.16) * _bump(ax - 0.42, 0.2)
		out[i] = p
	return out

## Pangkal leher melebar ke bahu, untuk badan yang lehernya dulu tertutup rambut atau tudung.
static func shoulders(v: PackedVector3Array, wide: float) -> PackedVector3Array:
	var out := v.duplicate()
	for i in v.size():
		var p := v[i]
		var t := clampf((-1.35 - p.y) / 0.75, 0.0, 1.0)
		if t > 0.0:
			var c := Vector3(0.0, p.y, -0.95)
			out[i] = c + (p - c) * Vector3(1.0 + wide * t * t, 1.0, 1.0 + 0.4 * t * t)
	return out

## Telinga manusia ditarik ke atas dan ke belakang menjadi runcing.
static func pointed(v: PackedVector3Array, amount := 1.0) -> PackedVector3Array:
	var out := v.duplicate()
	for i in v.size():
		var p := v[i]
		var t := clampf((p.y + 0.10) / 0.30, 0.0, 1.0)
		var w := pow(t, 1.6) * amount
		p.z = lerpf(p.z, -0.90, w * 0.72)
		p += Vector3(0.30, 0.42, -0.34) * w
		out[i] = p
	return out

## Telinga harimau: {"v","n","uv","i"} di puncak kepala. uv.x: 0 = luar, 1 = dalam.
static func cat_ear(side: float, lift := 0.0) -> Dictionary:
	var v := PackedVector3Array()
	var n := PackedVector3Array()
	var uv := PackedVector2Array()
	var idx := PackedInt32Array()
	var b := Basis.from_euler(Vector3(-0.18, side * 0.42, -side * 0.34))
	var o := Vector3(side * 0.62, 1.10 + lift, -0.66)
	for face in 2:
		var at := v.size()
		for j in 13:
			var t := j / 12.0
			var w := 0.36 * sqrt(maxf(1.0 - pow(t, 2.1), 0.0)) + 0.006
			for i in 13:
				var s := i / 12.0 * 2.0 - 1.0
				var bulge := (1.0 - s * s) * (1.0 - t * 0.55)
				var z := -0.22 * bulge if face == 0 else -0.14 * bulge + 0.018
				var p := Vector3(s * w * (1.0 if face == 0 else 0.90), t * (0.88 if face == 0 else 0.83) - 0.16, z)
				v.append(o + b * p)
				n.append((b * Vector3(s * 0.8, 0.25 * t, (-1.0 if face == 0 else 1.0) * (0.6 + 0.4 * (1.0 - absf(s))))).normalized())
				uv.append(Vector2(0.0 if face == 0 else 0.5 + 0.5 * (1.0 - absf(s)), t))
		for j in 12:
			for i in 12:
				var a := at + j * 13 + i
				var q := [a, a + 1, a + 14, a, a + 14, a + 13] if face == 0 else [a, a + 14, a + 1, a, a + 13, a + 14]
				idx.append_array(PackedInt32Array(q))
	return {"v": v, "n": n, "uv": uv, "i": idx}
