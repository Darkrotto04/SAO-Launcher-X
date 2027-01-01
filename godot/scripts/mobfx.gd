extends "res://scripts/skillfx.gd"
## Skill monster: kit tiap jenis boss, tanda bahaya di tanah (lingkaran, cincin, kipas, jalur), gerak badan, efek elemen,
## dan damage ke pemain serta party. Satu simpul untuk semua monster; jadwalnya terpisah dari jadwal pemain.
## Mini boss memakai skill pertama kit-nya. Boss utama mulai dengan dua, mendapat yang ketiga saat mengamuk,
## dan final boss melepas AMUKAN di fase terakhir.

const EL := {
	"stone": "e0a860", "water": "3fa8ff", "poison": "8aff3a", "nature": "7bd050", "volt": "5a90ff", "fire": "ff7a24", "ice": "8fdcff",
	"dark": "a050f0", "light": "ffd060", "wind": "7affc0", "sand": "ffcf70", "blade": "ff6a50", "time": "4dffe0",
}
const KIT := {
	"boar": ["stone", "CHARGE", "SLAM", "LEAP"], "slime": ["water", "LEAP", "VOLLEY", "NOVA"], "wolf": ["wind", "LEAP", "CLEAVE", "CHARGE"], "hornet": ["poison", "VOLLEY", "CHARGE", "RAIN"],
	"treant": ["nature", "ERUPT", "SLAM", "RAIN"], "kobold": ["blade", "CLEAVE", "LEAP", "SPIN"], "chief": ["blade", "SPIN", "LEAP", "ERUPT"],
	"bull": ["volt", "CHARGE", "SLAM", "RAIN"], "toad": ["poison", "LEAP", "BREATH", "RAIN"], "lizard": ["stone", "BREATH", "SLAM", "ERUPT"], "scorpion": ["poison", "LEAP", "VOLLEY", "NOVA"],
	"taurus": ["blade", "CLEAVE", "CHARGE", "SPIN"], "taurus_king": ["fire", "CLEAVE", "CHARGE", "SPIN"],
	"nepenthes": ["poison", "BREATH", "ERUPT", "RAIN"], "wisp": ["light", "VOLLEY", "NOVA", "RAIN"], "spider": ["poison", "VOLLEY", "LEAP", "NOVA"], "gargoyle": ["stone", "LEAP", "CLEAVE", "RAIN"],
	"golem": ["ice", "SLAM", "ERUPT", "NOVA"], "dark_elf": ["dark", "CLEAVE", "RAIN", "SPIN"], "nerius": ["nature", "ERUPT", "SLAM", "RAIN"],
	"crab": ["water", "CLEAVE", "SLAM", "BREATH"], "jelly": ["volt", "NOVA", "RAIN", "VOLLEY"], "turtle": ["water", "SLAM", "BREATH", "NOVA"], "sahagin": ["water", "CHARGE", "CLEAVE", "RAIN"],
	"serpent": ["water", "BREATH", "CHARGE", "NOVA"], "thalassa": ["water", "RAIN", "BREATH", "NOVA"],
	"komodo": ["fire", "BREATH", "CHARGE", "SLAM"], "arwah": ["dark", "VOLLEY", "NOVA", "RAIN"], "banaspati": ["fire", "VOLLEY", "CHARGE", "RAIN"], "magma": ["fire", "SLAM", "RAIN", "ERUPT"],
	"dwarapala": ["stone", "CLEAVE", "SLAM", "LEAP"], "malvegar": ["fire", "CLEAVE", "RAIN", "ERUPT"],
	"wayang": ["dark", "SPIN", "CLEAVE", "RAIN"], "garuda": ["wind", "LEAP", "BREATH", "RAIN"], "lontar": ["light", "VOLLEY", "RAIN", "NOVA"], "pasir": ["sand", "SLAM", "ERUPT", "NOVA"],
	"buto": ["blade", "CHARGE", "CLEAVE", "SPIN"], "kala": ["time", "CLEAVE", "NOVA", "RAIN"],
}
const NAMES := {"SLAM": "Hentakan Bumi", "LEAP": "Lompatan Maut", "CHARGE": "Terjangan", "CLEAVE": "Tebasan Lebar", "SPIN": "Pusaran Maut", "VOLLEY": "Rentetan Peluru", "RAIN": "Hujan Bencana",
	"NOVA": "Gelombang Kejut", "ERUPT": "Bumi Merekah", "BREATH": "Semburan"}
const ULT := {"chief": "Raungan Raja Kobold", "taurus_king": "Kapak Kiamat", "nerius": "Akar Dunia", "thalassa": "Pasang Agung", "malvegar": "Letusan Tambora", "kala": "Penelan Waktu"}
## Jarak skill masih masuk akal dilepas (m dari tepi badan); 0 = dari mana saja.
const NEAR := {"SLAM": 2.0, "CLEAVE": 2.5, "SPIN": 2.0, "NOVA": 8.0, "BREATH": 7.0}

var _q: Array = []
var _zones: Array = []      # {m, id, shape, at, yaw, r, w, t, dur, node}

func _init() -> void:
	loud = false      # bunyinya dari impact() sesuai unsur monster

func _after(t: float, cb: Callable) -> void:
	if cb.is_valid():
		_q.append([maxf(t, 0.0), cb])

func _process(delta: float) -> void:
	super(delta)
	var i := 0
	while i < _q.size():
		_q[i][0] -= delta
		if _q[i][0] <= 0.0:
			var cb: Callable = _q[i][1]
			_q.remove_at(i)
			if cb.is_valid():
				cb.call()
			continue
		i += 1
	i = 0
	while i < _zones.size():
		var z: Dictionary = _zones[i]
		z["t"] += delta
		if z["t"] >= z["dur"] or not _ok(z["m"], z["id"]):
			if is_instance_valid(z["node"]):
				(z["node"] as Node).queue_free()
			_zones.remove_at(i)
			continue
		(z["mat"] as ShaderMaterial).set_shader_parameter("fill", z["t"] / z["dur"])
		i += 1

func clear() -> void:
	_q.clear()
	for z in _zones:
		if is_instance_valid(z["node"]):
			(z["node"] as Node).queue_free()
	_zones.clear()

## Pemilik skill masih hidup dan belum dihentikan.
func _ok(m, id: int) -> bool:
	return is_instance_valid(m) and bool(m.get("alive")) and int(m.get("cast_id")) == id

# ---------------------------------------------------------------------------
# Tanda bahaya
# ---------------------------------------------------------------------------

const TELE := """shader_type spatial; render_mode unshaded, blend_mix, cull_disabled, depth_draw_never, shadows_disabled;
uniform float kind = 0.0; uniform float fill = 0.0; uniform float yaw = 0.0; uniform float w = 0.4; uniform vec4 col : source_color = vec4(1.0, 0.16, 0.10, 1.0);
void fragment() {
	vec2 q = UV * 2.0 - 1.0; float c = cos(yaw); float s = sin(yaw);
	vec2 p = vec2(q.x * c - q.y * s, q.x * s + q.y * c);   // p.y = ke depan
	float r = length(q); float in_ = 0.0; float edge = 0.0; float k = r;
	if (kind < 0.5) { in_ = step(r, 1.0); edge = smoothstep(0.93, 0.98, r); }
	else if (kind < 1.5) { in_ = step(r, 1.0) * step(w, r); edge = max(smoothstep(0.95, 0.985, r), 1.0 - smoothstep(w + 0.015, w + 0.05, r)); k = (r - w) / (1.0 - w); }
	else if (kind < 2.5) { float a = abs(atan(p.x, p.y)); in_ = step(r, 1.0) * step(a, w); edge = max(smoothstep(0.94, 0.985, r), smoothstep(w - 0.05 / max(r, 0.1), w, a)); }
	else { in_ = step(abs(p.x), w) * step(0.0, p.y) * step(p.y, 1.0); edge = max(smoothstep(w * 0.82, w * 0.97, abs(p.x)), smoothstep(0.96, 0.99, p.y)); k = p.y; }
	float done = step(k, fill); float front = smoothstep(fill - 0.10, fill, k) * done;
	float blink = 0.5 + 0.5 * sin(TIME * (8.0 + fill * 16.0));
	ALBEDO = mix(col.rgb, vec3(1.0, 0.75, 0.5), edge * 0.5 + front * 0.6) * 1.5;
	ALPHA = in_ * clamp(0.16 + 0.24 * done + edge * (0.55 + 0.25 * blink) + front * 0.35, 0.0, 0.92);
}"""
static var _tsh: Shader
const KINDS := {"circle": 0.0, "ring": 1.0, "cone": 2.0, "line": 3.0}

## Kain rapat mengikuti tanah supaya tanda terbaca di lereng.
func _sheet(at: Vector3, r: float) -> ArrayMesh:
	var n := clampi(int(r * 1.9), 6, 24)
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for iz in n + 1:
		for ix in n + 1:
			var u := float(ix) / n
			var v := float(iz) / n
			var x := (u * 2.0 - 1.0) * r
			var z := (v * 2.0 - 1.0) * r
			st.set_uv(Vector2(u, v))
			st.add_vertex(Vector3(x, clampf(_gy(at.x + x, at.z + z) - at.y, -3.0, 3.0) + 0.17, z))
	for iz in n:
		for ix in n:
			var a := iz * (n + 1) + ix
			for k in [a, a + 1, a + n + 1, a + 1, a + n + 2, a + n + 1]:
				st.add_index(k)
	return st.commit()

## shape: circle (r), ring (r luar, w = bagian dalam 0..1), cone (r, w = setengah sudut rad), line (r panjang, w = setengah lebar m).
func zone(m: Node3D, shape: String, at: Vector3, yaw: float, r: float, w: float, dur: float, boom_cb: Callable, mul := 1.5) -> void:
	if int(m.get("rank")) > 0:
		Snd.play("warn", null, -12.0, 0.0)
	if _tsh == null:
		_tsh = Shader.new()
		_tsh.code = TELE
	at = _on_ground(at)
	var id := int(m.get("cast_id"))
	var mat := ShaderMaterial.new()
	mat.shader = _tsh
	mat.set_shader_parameter("kind", KINDS[shape])
	mat.set_shader_parameter("yaw", yaw)
	mat.set_shader_parameter("w", w / r if shape == "line" else w)
	var mi := _mi(_sheet(at, r), mat)
	mi.position = at
	add_child(mi)
	var z := {"m": m, "id": id, "shape": shape, "at": at, "yaw": yaw, "r": r, "w": w, "t": 0.0, "dur": dur, "node": mi, "mat": mat}
	_zones.append(z)
	_after(dur, func():
		if not _ok(m, id):
			return
		if boom_cb.is_valid():
			boom_cb.call()
		if mul > 0.0:
			strike(m, z, mul))

func inside(z: Dictionary, p3: Vector3, pad := 0.0) -> bool:
	var v := Vector2(p3.x - z["at"].x, p3.z - z["at"].z)
	var d := v.length()
	var r: float = z["r"]
	match z["shape"]:
		"circle":
			return d < r + pad
		"ring":
			return d < r + pad and d > r * float(z["w"]) - pad
		"cone":
			return d < r + pad and (d < 1.0 or absf(wrapf(atan2(v.x, v.y) - float(z["yaw"]), -PI, PI)) < float(z["w"]) + pad / maxf(d, 1.0))
	var f := Vector2(sin(z["yaw"]), cos(z["yaw"]))
	var along := v.dot(f)
	return along > -pad and along < r + pad and absf(v.dot(Vector2(f.y, -f.x))) < float(z["w"]) + pad

## Damage ke semua yang masih berdiri di dalam tanda.
func strike(m: Node3D, z: Dictionary, mul: float) -> void:
	var pl: Node3D = main.get("player")
	if pl.get("alive") and not pl.get("flying") and inside(z, pl.position):
		pl.call("hurt", int(m.call("_roll_damage", mul)), m.position)
		main.call("shake", 0.3)
	for a in main.get("allies"):
		if is_instance_valid(a) and a.get("alive") and inside(z, a.position):
			a.call("hurt", int(m.call("_roll_damage", mul * 0.6)), m.position)

## Arah keluar tercepat dari tanda yang hampir meledak (AUTO).
func danger_dir(at: Vector3) -> Vector2:
	for z in _zones:
		if float(z["dur"]) - float(z["t"]) > 0.8 or not inside(z, at, 0.4):
			continue
		var v := Vector2(at.x - z["at"].x, at.z - z["at"].z)
		var out := v.normalized() if v.length() > 0.2 else Vector2(1, 0)
		match z["shape"]:
			"ring":
				# masuk ke tengah bila dekat, keluar bila di tepi
				return -out if v.length() < float(z["r"]) * (1.0 + float(z["w"])) * 0.5 else out
			"line":
				var side := Vector2(cos(z["yaw"]), -sin(z["yaw"]))
				return side if v.dot(side) >= 0.0 else -side
			"cone":
				var s2 := Vector2(cos(z["yaw"]), -sin(z["yaw"]))
				return s2 if v.dot(s2) >= 0.0 else -s2
		return out
	return Vector2.ZERO

# ---------------------------------------------------------------------------
# Efek elemen
# ---------------------------------------------------------------------------

func impact(el: String, at: Vector3, r: float, col: Color) -> void:
	Snd.elem(el, at, r)
	at = _on_ground(at)
	match el:
		"fire":
			boom(at + Vector3(0, 0.6, 0), r * 0.7, col, 0.45)
			pillar(at, r * 0.28, 5.0 + r * 0.4, col, 0.7)
			crack(at, r, col, 1.1)
		"ice":
			for k in 7:
				var a := k * TAU / 7.0
				spike(at + Vector3(sin(a), 0, cos(a)) * r * 0.55, 1.1 + r * 0.14, true)
			boom(at + Vector3(0, 0.5, 0), r * 0.5, col, 0.35)
			crack(at, r, col, 1.1)
		"volt":
			bolt(at, col, 15.0, 0.4 + r * 0.05)
			boom(at + Vector3(0, 0.5, 0), r * 0.5, col, 0.3)
			crack(at, r, col, 1.0)
		"stone", "blade":
			quake(at, r, col)
			if el == "stone":
				for k in 6:
					var a := k * TAU / 6.0 + 0.4
					spike(at + Vector3(sin(a), 0, cos(a)) * r * 0.7, 0.9 + r * 0.10, false)
		"nature":
			for k in 8:
				var a := k * TAU / 8.0
				spike(at + Vector3(sin(a), 0, cos(a)) * r * 0.6, 1.2 + r * 0.14, false)
			dust(at, r * 0.6, Color(0.35, 0.50, 0.20, 0.55), 1.0, 20)
			crack(at, r, col, 1.1)
		"poison":
			dust(at, r * 0.65, Color(0.40, 0.75, 0.15, 0.6), 1.3, 30)
			boom(at + Vector3(0, 0.5, 0), r * 0.55, col, 0.45)
			circle(at, r, col, 0.9)
		"water":
			pillar(at, r * 0.45, 4.0 + r * 0.5, col, 0.7)
			boom(at + Vector3(0, 0.4, 0), r * 0.6, col.lightened(0.2), 0.45)
			fx.call("ring", at, col.lightened(0.3), r, 0.45)
			dust(at, r * 0.7, Color(0.75, 0.90, 1.0, 0.5), 0.9, 24)
		"wind":
			tornado(at, r * 0.6, col, 0.8)
			dust(at, r * 0.6, Color(0.7, 0.8, 0.7, 0.4), 0.9)
		"sand":
			tornado(at, r * 0.55, col, 0.9)
			dust(at, r * 0.8, Color(0.85, 0.70, 0.42, 0.6), 1.3, 34)
			quake(at, r, col)
		"dark":
			boom(at + Vector3(0, 0.7, 0), r * 0.7, col, 0.5)
			pillar(at, r * 0.25, 7.0, col, 0.8)
			crack(at, r, col, 1.2)
		_:
			pillar(at, r * 0.35, 9.0, col, 0.8, 0.25)
			boom(at + Vector3(0, 0.6, 0), r * 0.55, col, 0.4)
			circle(at, r, col, 0.9)

## Benda yang dijatuhkan dari langit sesuai elemen, tiba tepat [dur] detik lagi.
func _fall(el: String, at: Vector3, r: float, col: Color, dur: float) -> void:
	match el:
		"volt":
			return
		"light", "time":
			_after(maxf(dur - 0.26, 0.0), func(): giant_sword(at, 1.6 + r * 0.5, col))
		"stone", "nature":
			_after(maxf(dur - 0.5, 0.0), func(): _rock(at, r * 0.28, 0.5))
		_:
			_after(maxf(dur - 0.45, 0.0), func(): ball(at + Vector3(-3.0, 12.0, -2.0), at, 0.25 + r * 0.14, col, 0.0, Callable(), 28.0))

func _rock(at: Vector3, size: float, dur: float) -> void:
	var mi := _mi(Dance._slab(randi() % 4), Dance.Surf.rock(Color(0.50, 0.46, 0.43), 0.0))
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON
	var from := at + Vector3(-1.5, 13.0, -1.0)
	_add(mi, dur, func(n, k, _d):
		(n as Node3D).position = from.lerp(at, k * k)
		(n as Node3D).basis = Basis(Vector3(0.6, 0.3, 0.74).normalized(), k * 7.0) * Basis().scaled(Vector3(size, size * 1.8, size)))

## Cakaran atau ayunan senjata biasa (serangan tanpa skill).
func swipe(m: Node3D, heavy: bool) -> void:
	Snd.any("heavy" if heavy else "swing", 2 if heavy else 3, m.position, -4.0)
	Snd.mob(m, "atk", 0.9 if heavy else 0.45)
	var mob := str(m.get("mob"))
	var h := float(m.get("height"))
	var yaw := float(m.get("yaw"))
	var f := Vector3(sin(yaw), 0, cos(yaw))
	var at: Vector3 = m.position + Vector3(0, minf(h * 0.5, 2.2), 0) + f * (float(m.get("radius")) * 0.8 + 0.3)
	var kit: Array = KIT.get(mob, ["blade"])
	var col := Color.html("#" + str(EL[kit[0]])).lightened(0.25)
	var r := clampf(h * 0.55, 0.9, 3.6)
	grow = 1.0
	if kit[0] in ["blade", "dark", "time"] or mob in ["sahagin", "gargoyle", "dwarapala", "malvegar", "garuda"]:
		cut(at, yaw, randf_range(-0.7, 0.7), r * 1.35, col, 3.0, 0.24, 1.0 if randf() < 0.5 else -1.0)
	else:
		# tiga goresan cakar atau gigitan sejajar
		var roll := randf_range(0.5, 1.1) * (1.0 if randf() < 0.5 else -1.0)
		for k in 3:
			cut(at + Vector3(0, (k - 1) * r * 0.24, 0), yaw, roll, r * (1.0 - 0.1 * absi(k - 1)), col, 1.9, 0.20)
	if heavy:
		crack(_on_ground(at + f * 0.6), r * 1.1, col, 0.7)
		dust(_on_ground(at), r * 0.5, Color(0.62, 0.55, 0.45, 0.45), 0.6, 10)

# ---------------------------------------------------------------------------
# Skill
# ---------------------------------------------------------------------------

## Skill yang sudah terbuka untuk monster ini, menurut pangkat, amukan, dan fase.
static func moves(m: Node3D) -> Array:
	var kit: Array = KIT.get(str(m.get("mob")), ["stone", "SLAM", "CHARGE", "RAIN"])
	if int(m.get("rank")) < 2:
		return [kit[1]]
	var out := [kit[1], kit[2]]
	var phases := int((m.get("stats") as Dictionary).get("final", 0))
	var st := int(m.get("stage"))
	if m.get("enraged") or st >= 1:
		out.append(kit[3])
	if phases > 0 and st >= phases - 1 or str(m.get("mob")) == "chief" and m.get("enraged"):
		out.append("ULT")
	return out

## Pilih skill berikutnya: bergiliran, lewati yang jaraknya tidak cocok. "" = tunggu dulu.
static func pick(m: Node3D, dist: float) -> String:
	var l := moves(m)
	var turn := int(m.get("turn"))
	for i in l.size():
		var mv: String = l[(turn + i) % l.size()]
		if NEAR.has(mv) and dist > float(m.get("radius")) + float(NEAR[mv]) + 1.5:
			continue
		if mv == "CHARGE" and dist < float(m.get("radius")) + 1.0 and l.size() > 1:
			continue
		m.set("turn", turn + i + 1)
		return mv
	return ""

## Lepas skill; mengembalikan lama perapalan (detik). tg = yang diincar.
func cast(m: Node3D, mv: String, tg: Node3D) -> float:
	Snd.mob(m, "atk")
	var kit: Array = KIT.get(str(m.get("mob")), ["stone", "SLAM", "CHARGE", "RAIN"])
	var el: String = kit[0]
	var col := Color.html("#" + str(EL[el]))
	var id := int(m.get("cast_id"))
	var rank := int(m.get("rank"))
	var rage: bool = m.get("enraged")
	var st := int(m.get("stage"))
	var q := (0.85 if rage else 1.0) * (1.0 - 0.05 * st)      # makin mengamuk makin cepat
	var R := clampf(float(m.get("radius")) * 1.5 + 3.2, 4.4, 8.5)
	var yaw := atan2(tg.position.x - m.position.x, tg.position.z - m.position.z)
	var me := _on_ground(m.position)
	var ok := func() -> bool: return _ok(m, id)
	grow = 1.0 if rank < 2 else 1.25
	var nm := Bridge.t(str(ULT.get(str(m.get("mob")), "Amukan Terakhir")) if mv == "ULT" else NAMES[mv])
	fx.call("number", m.position + Vector3(0, float(m.get("height")) + 1.3, 0), nm, 2)
	aura_at(m, col, 0.7)
	match mv:
		"SLAM":
			var t := 1.0 * q
			zone(m, "circle", me, 0.0, R, 0.0, t, func():
				impact(el, me, R, col)
				quake(me, R * 0.9, col)
				if rank == 2:
					dance.call("slabs", me, R * 0.9, 9, 2.4)
				main.call("hit_stop", 0.05), 1.8)
			if rage:
				# susulan: cincin luar
				_after(t + 0.05, func():
					if ok.call():
						zone(m, "ring", me, 0.0, R * 1.9, 0.52, 0.75 * q, func(): _burst_ring(el, me, R * 1.45, col, 12), 1.5))
				return t + 0.95
			return t + 0.45
		"LEAP":
			var t := 1.05 * q
			var to := _on_ground(main.get("world").call("standable", tg.position))
			m.set("leap", [m.position, to, t])
			zone(m, "circle", to, 0.0, R * 0.9, 0.0, t, func():
				impact(el, to, R * 0.9, col)
				quake(to, R * 0.8, col)
				main.call("hit_stop", 0.05), 1.9)
			return t + 0.45
		"CHARGE":
			var t := 0.75 * q
			var run := 15.0 if rank < 2 else 19.0
			var w := float(m.get("radius")) + 0.9
			zone(m, "line", me, yaw, run, w, t, func():
				m.set("dash", [Vector3(sin(yaw), 0, cos(yaw)), run / 0.42, 0.42])
				for k in 6:
					_after(0.07 * k, func():
						var g := _on_ground(me + Vector3(sin(yaw), 0, cos(yaw)) * run * (k + 0.5) / 6.0)
						dust(g, w * 0.7, Color(0.62, 0.55, 0.45, 0.55), 0.8, 12)
						crack(g, w * 1.2, col, 0.9)
						wave(g + Vector3(0, 0.8, 0), g + Vector3(sin(yaw) * 2.0, 0.8, cos(yaw) * 2.0), col, w, 0.0))
				main.call("shake", 0.35), 1.8)
			if rage:
				# balik menerjang sekali lagi
				_after(t + 0.75, func():
					if ok.call():
						var y2 := atan2(tg.position.x - m.position.x, tg.position.z - m.position.z) if is_instance_valid(tg) else yaw + PI
						m.set("yaw", y2)
						var from := _on_ground(m.position)
						zone(m, "line", from, y2, run, w, 0.6, func():
							m.set("dash", [Vector3(sin(y2), 0, cos(y2)), run / 0.42, 0.42])
							main.call("shake", 0.35), 1.6))
				return t + 0.75 + 1.15
			return t + 0.6
		"CLEAVE":
			var t := 0.62 * q
			var n := 1 if rank < 2 else (3 if rage else 2)
			for i in n:
				_after((t + 0.12) * i, func():
					if not ok.call():
						return
					var y2 := yaw
					if i > 0 and is_instance_valid(tg):
						y2 = atan2(tg.position.x - m.position.x, tg.position.z - m.position.z)
						m.set("yaw", y2)
					var g := _on_ground(m.position)
					var rr := R * (1.15 + 0.12 * i)
					zone(m, "cone", g, y2, rr, 0.95 + 0.1 * i, t, func():
						var c := g + Vector3(0, minf(float(m.get("height")) * 0.45, 2.4), 0)
						cut(c, y2, 0.15 if i % 2 == 0 else -0.15, rr * 0.95, col.lightened(0.2), 2.8, 0.32, 1.0 if i % 2 == 0 else -1.0)
						cut(c, y2, 0.15 if i % 2 == 0 else -0.15, rr * 0.7, col, 2.6, 0.36, 1.0 if i % 2 == 0 else -1.0)
						for k in 3:
							crack(_on_ground(g + Vector3(sin(y2 + (k - 1) * 0.55), 0, cos(y2 + (k - 1) * 0.55)) * rr * 0.65), rr * 0.33, col, 0.9)
						if i == n - 1:
							impact(el, g + Vector3(sin(y2), 0, cos(y2)) * rr * 0.6, rr * 0.4, col)
						main.call("shake", 0.3), 1.5))
			return (t + 0.12) * n + 0.35
		"SPIN":
			var t := 0.8 * q
			var ticks := 3 if rank < 2 else 5
			zone(m, "circle", me, 0.0, R, 0.0, t, func():
				tornado(me, R * 0.85, col, 0.26 * ticks + 0.2)
				dust(me, R * 0.6, Color(0.62, 0.55, 0.45, 0.5), 1.0), 0.0)
			for i in ticks:
				_after(t + 0.26 * i, func():
					if ok.call():
						cut(me + Vector3(0, minf(float(m.get("height")) * 0.4, 2.0), 0), i * 2.2, 0.1, R * 0.95, col.lightened(0.2 * (i % 2)), 5.4, 0.3)
						strike(m, {"shape": "circle", "at": me, "yaw": 0.0, "r": R, "w": 0.0}, 0.65))
			_after(t + 0.26 * ticks, func():
				if ok.call():
					impact(el, me, R, col))
			return t + 0.26 * ticks + 0.35
		"VOLLEY":
			var t := 0.85 * q
			var n := 3 if rank < 2 else (7 if rage else 5)
			for i in n:
				_after(0.22 * i, func():
					if not ok.call() or not is_instance_valid(tg):
						return
					var off := Vector3.ZERO if i % 3 == 0 else Vector3(randf_range(-3, 3), 0, randf_range(-3, 3))
					var to := _on_ground(tg.position + off)
					var from := m.position + Vector3(0, float(m.get("height")) * 0.75, 0)
					zone(m, "circle", to, 0.0, 2.7, 0.0, t, func(): impact(el, to, 2.6, col), 1.1)
					var fly := clampf(from.distance_to(to) / 20.0, 0.25, 0.6)
					_after(maxf(t - fly, 0.0), func():
						if ok.call():
							ball(from, to, 0.42, col, 2.2, Callable(), from.distance_to(to) / fly)))
			return 0.22 * n + t
		"RAIN":
			var t := 1.05 * q
			var n := 6 if rank < 2 else (12 if rage else 9)
			sky(tg.position + Vector3(0, 9.0, 0), 7.0, col, 0.12 * n + t)
			for i in n:
				_after(0.12 * i, func():
					if not ok.call() or not is_instance_valid(tg):
						return
					var a := randf() * TAU
					var to := _on_ground(tg.position + (Vector3.ZERO if i % 4 == 0 else Vector3(sin(a), 0, cos(a)) * randf_range(3.0, 10.0)))
					zone(m, "circle", to, 0.0, 3.0, 0.0, t, func(): impact(el, to, 2.9, col), 1.25)
					_fall(el, to, 3.0, col, t))
			return 0.12 * n + t * 0.7
		"NOVA":
			# aman di dekat boss atau jauh di luar
			var t := 1.1 * q
			var rr := R * 1.75
			circle(me, R * 0.75, col, t)
			zone(m, "ring", me, 0.0, rr, 0.42, t, func(): _burst_ring(el, me, rr * 0.72, col, 14), 1.7)
			if rage:
				_after(t + 0.25, func():
					if ok.call():
						zone(m, "circle", me, 0.0, rr * 0.46, 0.0, 0.85 * q, func():
							impact(el, me, rr * 0.46, col)
							quake(me, rr * 0.4, col), 1.7))
				return t + 1.3
			return t + 0.4
		"ERUPT":
			var t := 0.9 * q
			var n := 3 if rank < 2 else (7 if rage else 5)
			var run := 14.0 if rank < 2 else 18.0
			for i in n:
				var a := yaw + ((i - (n - 1) * 0.5) * 0.42 if n < 7 else i * TAU / n)
				zone(m, "line", me, a, run, 1.35, t, func():
					for k in 7:
						_after(0.045 * k, func():
							var g := _on_ground(me + Vector3(sin(a), 0, cos(a)) * (2.0 + (run - 2.0) * k / 6.0))
							if el in ["stone", "nature", "ice", "sand", "blade"]:
								spike(g, 1.3 + 0.16 * k, el == "ice")
							else:
								pillar(g, 0.55, 3.0 + 0.3 * k, col, 0.6)
							if k % 3 == 0:
								crack(g, 2.0, col, 1.0)), 1.5)
			_after(t, func():
				if ok.call():
					main.call("shake", 0.45))
			return t + 0.55
		"BREATH":
			var t := 0.8 * q
			var rr := 10.5 if rank < 2 else 13.5
			var ticks := 4 if rank < 2 else 5
			zone(m, "cone", me, yaw, rr, 0.52, t, Callable(), 0.0)
			for i in ticks:
				_after(t + 0.2 * i, func():
					if not ok.call():
						return
					var from := m.position + Vector3(0, float(m.get("height")) * 0.6, 0) + Vector3(sin(yaw), 0, cos(yaw)) * float(m.get("radius"))
					for k in 3:
						var a := yaw + randf_range(-0.42, 0.42)
						var to := _on_ground(me + Vector3(sin(a), 0, cos(a)) * rr * randf_range(0.55, 1.0)) + Vector3(0, 0.5, 0)
						ball(from, to, 0.45, col, 0.3, func(): boom(to, 1.5, col, 0.4), 24.0)
					dust(_on_ground(me + Vector3(sin(yaw), 0, cos(yaw)) * rr * (0.3 + 0.13 * i)), 1.8, Color(col.r, col.g, col.b, 0.4), 0.9, 10)
					strike(m, {"shape": "cone", "at": me, "yaw": yaw, "r": rr, "w": 0.52}, 0.5))
			return t + 0.2 * ticks + 0.3
		"ULT":
			# tiga gelombang: luar, tengah, lalu hantaman raksasa di tempat boss
			var rr := 17.0
			sky(me + Vector3(0, 11.0, 0), 11.0, col, 3.4)
			circle(me, rr * 0.9, col, 3.2)
			flakes(me, rr * 0.6, col, 2.6, 90, 8.0)
			for i in 6:
				_after(0.3 + 0.4 * i, func():
					if ok.call():
						var a := i * 2.4
						bolt(_on_ground(me + Vector3(sin(a), 0, cos(a)) * rr * 0.9), col, 15.0, 0.4))
			zone(m, "ring", me, 0.0, rr, 0.62, 1.2 * q, func(): _burst_ring(el, me, rr * 0.82, col, 18), 1.8)
			_after(0.95 * q, func():
				if ok.call():
					zone(m, "ring", me, 0.0, rr * 0.62, 0.5, 1.0 * q, func(): _burst_ring(el, me, rr * 0.47, col, 14), 1.8))
			_after(1.85 * q, func():
				if ok.call():
					zone(m, "circle", me, 0.0, rr * 0.5, 0.0, 1.1 * q, func():
						impact(el, me, rr * 0.5, col)
						pillar(me, 2.6, 20.0, col, 1.1)
						dance.call("fissure", me, rr * 0.75, col, 5.0)
						dance.call("slabs", me, rr * 0.45, 16, 3.2)
						main.call("shake", 1.0)
						main.call("hit_stop", 0.10), 2.4))
			return 2.95 * q + 0.7
	return 0.8

func _burst_ring(el: String, c: Vector3, r: float, col: Color, n: int) -> void:
	for k in n:
		var a := k * TAU / n
		var g := _on_ground(c + Vector3(sin(a), 0, cos(a)) * r)
		if el in ["stone", "nature", "ice", "sand", "blade"]:
			spike(g, 1.7, el == "ice")
		elif k % 2 == 0:
			pillar(g, 0.9, 5.0, col, 0.7)
		if k % 3 == 0:
			boom(g + Vector3(0, 0.5, 0), 1.6, col, 0.4)
	fx.call("ring", c, col, r * 1.25, 0.5)
	fx.call("ring", c, col.lightened(0.3), r, 0.4)
	main.call("shake", 0.4)

func sky(at: Vector3, r: float, col: Color, dur: float) -> void:
	dance.call("sky_circle", at, r, col, dur)
	dance.call("sky_circle", at + Vector3(0, 2.0, 0), r * 0.6, col.lightened(0.2), dur, -1.0)

## Partikel tenaga terkumpul di badan saat ancang-ancang.
func aura_at(m: Node3D, col: Color, dur: float) -> void:
	var rr := float(m.get("radius")) * 1.4
	circle(_on_ground(m.position), rr * 1.5, col, dur + 0.3)
	_flash(m.position + Vector3(0, float(m.get("height")) * 0.6, 0), col, 5.0, 9.0, dur)
	fx.call("burst", m.position + Vector3(0, float(m.get("height")) * 0.5, 0), col, 14, 3.0)

## Pergantian fase atau mulai mengamuk: raungan, gelombang, dan aura.
func roar(m: Node3D, big: bool) -> void:
	Snd.mob(m, "roar")
	var col := Color.html("#" + str(EL[KIT.get(str(m.get("mob")), ["blade"])[0]]))
	var g := _on_ground(m.position)
	grow = 1.3
	for k in 4:
		_after(0.13 * k, func(): fx.call("ring", g + Vector3(0, 0.3 + 0.5 * k, 0), col.lightened(0.15 * (k % 2)), 6.0 + 3.0 * k, 0.5))
	pillar(g, float(m.get("radius")) * 1.1, 12.0, col, 1.1)
	crack(g, 8.0, col, 2.0)
	if big:
		dance.call("fissure", g, 10.0, col, 4.0)
		for k in 5:
			_after(0.15 * k, func(): bolt(_on_ground(g + Vector3(sin(k * 2.5), 0, cos(k * 2.5)) * 6.0), col, 14.0, 0.35))
	main.call("shake", 0.7)
