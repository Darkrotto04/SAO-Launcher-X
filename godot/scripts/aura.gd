extends RefCounted
## Kilau senjata yang di-enhance, mulai +8. Pedang, belati, dan kapak bersinar sepanjang mata tajamnya; tongkat, gada,
## dan busur di ujungnya. Semua punya cahaya di tangan yang memegang. +8 putih kebiruan, +9 putih ke jingga, +10 merah.

const FROM := 8
const COL := {8: Color(0.36, 0.68, 1.0), 9: Color(1.0, 0.24, 0.0), 10: Color(1.0, 0.05, 0.03)}      # pendar luar
const CORE := {8: Color(0.90, 0.97, 1.0), 9: Color(1.0, 0.76, 0.48), 10: Color(1.0, 0.42, 0.32)}       # inti

## makin tinggi tingkatnya, makin terang dan makin besar: [terang, ukuran cahaya tangan/ujung, lebar pita mata tajam (m)]
const POWER := {8: [0.85, 1.0, 0.040], 9: [1.25, 1.30, 0.058], 10: [1.75, 1.65, 0.080]}

static var _mats := {}
static var _quad: QuadMesh
static var _edge_mats := {}
static var _ribbons := {}      # mesh -> pita cahaya mata tajam

const SHADER := "shader_type spatial;
render_mode unshaded, blend_add, cull_disabled, depth_draw_never, shadows_disabled, fog_disabled;
uniform vec4 col : source_color = vec4(1.0);
uniform vec4 core_col : source_color = vec4(1.0);
uniform float gain = 1.0;
varying float seed;
void vertex() {
	// selalu menghadap kamera; ukuran dalam meter, tidak ikut skala tangan
	vec3 c = (MODEL_MATRIX * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
	seed = INSTANCE_CUSTOM.y;
	float s = INSTANCE_CUSTOM.x * (0.90 + 0.10 * sin(TIME * 2.3 + seed * 5.0));
	vec3 v = (VIEW_MATRIX * vec4(c, 1.0)).xyz;
	v += normalize(-v) * 0.07;
	POSITION = PROJECTION_MATRIX * vec4(v + vec3(VERTEX.xy * s, 0.0), 1.0);
}
void fragment() {
	vec2 p = UV * 2.0 - 1.0;
	float r = length(p);
	float halo = pow(max(1.0 - r, 0.0), 2.0) * 0.75;
	// bintang empat sudut tipis yang berkedip pelan
	float tw = 0.5 + 0.5 * sin(TIME * 1.7 + seed * 9.0);
	float star = (exp(-abs(p.x) * 34.0) * max(1.0 - abs(p.y) * 1.3, 0.0) + exp(-abs(p.y) * 34.0) * max(1.0 - abs(p.x) * 1.3, 0.0)) * 0.55 * tw;
	float core = exp(-r * r * 26.0) * 0.75;
	float fade = smoothstep(1.0, 0.7, r);
	ALBEDO = mix(col.rgb, core_col.rgb, clamp(core * 1.2 + star * 0.6, 0.0, 0.9));
	ALBEDO *= max(gain, 1.0);
	ALPHA = clamp((halo + star + core) * fade * min(gain, 1.25), 0.0, 1.0);
}"

static func _mat(lv: int) -> ShaderMaterial:
	if not _mats.has(lv):
		var sh := Shader.new()
		sh.code = SHADER
		var m := ShaderMaterial.new()
		m.shader = sh
		m.set_shader_parameter("col", COL[lv])
		m.set_shader_parameter("core_col", CORE[lv])
		m.set_shader_parameter("gain", POWER[lv][0])
		_mats[lv] = m
	return _mats[lv]

const EDGE := "shader_type spatial;
render_mode unshaded, blend_add, cull_disabled, depth_draw_never, shadows_disabled, fog_disabled;
uniform vec4 col : source_color = vec4(1.0);
uniform vec4 core_col : source_color = vec4(1.0);
uniform float gain = 1.0;
uniform float width = 0.05;
void vertex() {
	// NORMAL = arah mata pisau; pita selalu melebar menghadap kamera, lebarnya dalam meter
	vec3 c = (MODELVIEW_MATRIX * vec4(VERTEX, 1.0)).xyz;
	vec3 t = normalize(mat3(MODELVIEW_MATRIX) * NORMAL);
	vec3 s = cross(t, normalize(-c));
	s /= max(length(s), 0.15);
	c += normalize(-c) * 0.03 + s * (UV.x * 2.0 - 1.0) * width;
	POSITION = PROJECTION_MATRIX * vec4(c, 1.0);
}
void fragment() {
	float x = abs(UV.x * 2.0 - 1.0);
	float ends = smoothstep(0.0, 0.10, UV.y) * smoothstep(1.0, 0.95, UV.y);
	float run = 0.5 + 0.5 * sin(UV.y * 9.0 - TIME * 2.6);
	float core = exp(-x * x * 55.0) * (0.42 + 0.30 * run);
	float halo = pow(1.0 - x, 2.2) * (0.42 + 0.14 * run);
	ALBEDO = mix(col.rgb, core_col.rgb, clamp(core, 0.0, 0.9));
	ALBEDO *= max(gain, 1.0);
	ALPHA = clamp((core + halo) * ends * min(gain, 1.25), 0.0, 1.0);
}"

static func _edge_mat(lv: int) -> ShaderMaterial:
	if not _edge_mats.has(lv):
		var sh := Shader.new()
		sh.code = EDGE
		var m := ShaderMaterial.new()
		m.shader = sh
		m.set_shader_parameter("col", COL[lv])
		m.set_shader_parameter("core_col", CORE[lv])
		m.set_shader_parameter("gain", POWER[lv][0])
		m.set_shader_parameter("width", POWER[lv][2])
		_edge_mats[lv] = m
	return _edge_mats[lv]

## Garis tepi mesh: untuk tiap irisan di sepanjang sumbu [ax], titik terluar ke dua sisi sumbu [side].
static func _outline(mesh: Mesh, ax: int, side: int, n: int) -> Array:
	var bb := mesh.get_aabb()
	var a0 := bb.position[ax]
	var st := bb.size[ax] / n
	var lo := []
	var hi := []
	lo.resize(n)
	hi.resize(n)
	for f in mesh.get_surface_count():
		var arr := mesh.surface_get_arrays(f)
		var v: PackedVector3Array = arr[Mesh.ARRAY_VERTEX]
		var idx = arr[Mesh.ARRAY_INDEX]
		var cnt: int = idx.size() if idx != null else v.size()
		for t in range(0, cnt - 2, 3):
			for e in 3:
				var i0 := t + e
				var i1 := t + (e + 1) % 3
				var p: Vector3 = v[idx[i0]] if idx != null else v[i0]
				var q: Vector3 = v[idx[i1]] if idx != null else v[i1]
				if p[ax] > q[ax]:
					var w := p
					p = q
					q = w
				# rusuk memotong bidang tengah irisan k
				var k0 := maxi(0, ceili((p[ax] - a0) / st - 0.5))
				var k1 := mini(n - 1, floori((q[ax] - a0) / st - 0.5))
				for k in range(k0, k1 + 1):
					var c := a0 + (k + 0.5) * st
					var d := q[ax] - p[ax]
					var x := p.lerp(q, (c - p[ax]) / d if d > 0.00001 else 0.0)
					if lo[k] == null or x[side] < lo[k][side]:
						lo[k] = x
					if hi[k] == null or x[side] > hi[k][side]:
						hi[k] = x
	return [lo, hi]

## Garis-garis mata tajam senjata ini, tiap garis = daftar titik.
static func _edges(mesh: Mesh, form: String, axe: bool) -> Array:
	var bb := mesh.get_aabb()
	var ax := bb.size.max_axis_index()
	var side := (ax + 1) % 3 if bb.size[(ax + 1) % 3] >= bb.size[(ax + 2) % 3] else (ax + 2) % 3
	var out := []
	if form == "R_Scythe":
		# bilah melintang dari gagang: tepi yang menghadap ke pemegang
		var flip := absf(bb.position[side]) > absf(bb.end[side])
		var l: Array = _outline(mesh, side, ax, 40)[0]
		var line := []
		var far := bb.position[side] if flip else bb.end[side]
		for p in l:
			if p != null and p[side] * signf(far) > absf(far) * 0.14:
				line.append(p)
		return [line]
	var n := 44
	var o := _outline(mesh, ax, side, n)
	if axe:
		for s in 2:
			var sg := -1.0 if s == 0 else 1.0
			var m := 0.0
			for p in o[s]:
				if p != null:
					m = maxf(m, p[side] * sg)
			if m < maxf(absf(bb.position[side]), absf(bb.end[side])) * 0.5:
				continue
			var line := []
			for p in o[s]:
				if p != null and p[side] * sg > m * 0.74:
					line.append(p)
			out.append(line)
		return out
	# pedang dan belati: bilah mulai di atas pelindung tangan (bagian terlebar dekat pegangan)
	var g := 0
	var gw := 0.0
	for k in n:
		if o[0][k] == null or o[1][k] == null or o[0][k][ax] < 0.0 or o[0][k][ax] > bb.end[ax] * 0.34:
			continue
		var w: float = o[1][k][side] - o[0][k][side]
		if w > gw:
			gw = w
			g = k
	var from := g + 1
	while from < n - 8 and o[0][from] != null and o[1][from][side] - o[0][from][side] > gw * 0.72 and from < g + 5:
		from += 1
	for s in 2:
		var line := []
		for k in range(from, n):
			if o[s][k] != null:
				line.append(o[s][k])
		if line.size() < 4:
			continue
		if form == "R_Katana":
			# bermata satu: hanya sisi cembung
			var mid: Vector3 = line[line.size() / 2]
			var ch: float = (line[0][side] + line[-1][side]) * 0.5
			if (mid[side] - ch) * (-1.0 if s == 0 else 1.0) < 0.0:
				continue
		out.append(line)
	return out

## Pita cahaya dari garis mata tajam; dihitung sekali per mesh.
static func _ribbon(mesh: Mesh, form: String, axe: bool) -> ArrayMesh:
	var id := mesh.get_rid().get_id()
	if _ribbons.has(id):
		return _ribbons[id]
	var vs := PackedVector3Array()
	var ns := PackedVector3Array()
	var uv := PackedVector2Array()
	var ix := PackedInt32Array()
	for l in _edges(mesh, form, axe):
		if l.size() < 3:
			continue
		var b := vs.size()
		for i in l.size():
			var t: Vector3 = (l[mini(i + 1, l.size() - 1)] - l[maxi(i - 1, 0)]).normalized()
			for s in 2:
				vs.append(l[i])
				ns.append(t)
				uv.append(Vector2(s, i / float(l.size() - 1)))
			if i > 0:
				var q: int = b + i * 2
				ix.append_array([q - 2, q - 1, q, q - 1, q + 1, q])
	var am: ArrayMesh = null
	if ix.size() > 0:
		var a := []
		a.resize(Mesh.ARRAY_MAX)
		a[Mesh.ARRAY_VERTEX] = vs
		a[Mesh.ARRAY_NORMAL] = ns
		a[Mesh.ARRAY_TEX_UV] = uv
		a[Mesh.ARRAY_INDEX] = ix
		am = ArrayMesh.new()
		am.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, a)
	_ribbons[id] = am
	return am

## Pasang, ganti, atau lepas kilau pada simpul senjata [mi]. Titiknya dari bentuk mesh: pegangan di titik nol, ujung di sumbu terpanjang.
static func put(mi: MeshInstance3D, lv: int, form := "") -> void:
	var old := mi.get_node_or_null("EnhGlow")
	var key := "%d|%s" % [lv, mi.mesh.get_rid().get_id() if mi.mesh else 0]
	if old and str(old.get_meta("k", "")) == key:
		return
	if old:
		mi.remove_child(old)
		old.queue_free()
	if lv < FROM or mi.mesh == null:
		return
	lv = mini(lv, 10)
	var bb := mi.mesh.get_aabb()
	var nm := str(mi.name)
	var ax := bb.size.max_axis_index()
	var lo := bb.get_center()
	var hi := bb.get_center()
	lo[ax] = bb.position[ax]
	hi[ax] = bb.end[ax]
	var tip := hi if absf(hi[ax]) >= absf(lo[ax]) else lo
	var grip := Vector3.ZERO
	grip[ax] = tip[ax] * 0.13
	var k: float = POWER[lv][1]
	var blade := nm.contains("Sword") or nm.contains("Axe") or nm.contains("Knife")
	var pts := []
	if nm.contains("Shield") or nm.contains("Orb") or nm.contains("orb") or nm.contains("Tome"):
		pts = [[bb.get_center(), 0.20 * k]]
	elif nm.contains("Crossbow"):
		pts = [[Vector3.ZERO, 0.22 * k], [hi, 0.13 * k]]
	elif nm.contains("Staff") or nm.contains("Wand"):
		tip[ax] *= 0.93
		pts = [[tip, 0.24 * k], [grip, 0.20 * k]]
	elif blade:
		pts = [[grip, 0.24 * k]]
	else:
		tip[ax] *= 0.97
		pts = [[grip, 0.24 * k], [tip, 0.17 * k]]
	if _quad == null:
		_quad = QuadMesh.new()
		_quad.size = Vector2(1, 1)
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_3D
	mm.use_custom_data = true
	mm.mesh = _quad
	mm.instance_count = pts.size()
	for i in pts.size():
		mm.set_instance_transform(i, Transform3D(Basis.IDENTITY, pts[i][0]))
		mm.set_instance_custom_data(i, Color(pts[i][1] * 2.0, i * 0.37, 0, 0))
	var n := MultiMeshInstance3D.new()
	n.name = "EnhGlow"
	n.multimesh = mm
	n.material_override = _mat(lv)
	n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	n.extra_cull_margin = 0.5
	n.set_meta("k", key)
	mi.add_child(n)
	if blade:
		var rb := _ribbon(mi.mesh, form, nm.contains("Axe"))
		if rb:
			var e := MeshInstance3D.new()
			e.name = "EnhEdge"
			e.mesh = rb
			e.material_override = _edge_mat(lv)
			e.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
			e.extra_cull_margin = 0.5
			n.add_child(e)
