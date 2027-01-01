extends Node
## Ilustrasi barang dari model 3D yang benar-benar dipakai: senjata, perisai, orb, helm, bahu, zirah, sarung tangan, sepatu.
## Dirender sekali per barang ke SubViewport kecil lalu disimpan; selama belum siap, pemanggil memakai ikon 2D.

const Weapons = preload("res://scripts/weapons.gd")
const Armor = preload("res://scripts/armor.gd")
const SIZE := 176
const NODE := {"eq_sword": "1H_Sword", "eq_rapier": "1H_Sword", "eq_greatsword": "2H_Sword", "eq_axe": "2H_Axe", "eq_hammer": "2H_Hammer", "eq_dagger": "Knife", "eq_mace": "Mace", "eq_whip": "Whip",
	"eq_staff": "2H_Staff", "eq_wand": "1H_Wand", "eq_bow": "2H_Crossbow", "eq_shield": "Round_Shield", "eq_buckler": "Round_Shield", "eq_orb": "Orb", "eq_tome": "Tome_book", "eq_quiver": "Quiver",
	"eq_sig_abyssal": "2H_Sword", "eq_sig_aegis": "2H_Axe", "eq_sig_valkyrie": "2H_Axe", "eq_sig_nightfall": "Knife", "eq_sig_chrono": "2H_Crossbow", "eq_sig_weaver": "Tome_book"}
const WORN := {"eq_helm": "HEAD", "eq_crown": "HEAD", "eq_hood": "HEAD", "eq_circlet": "HEAD", "eq_bandana": "HEAD", "eq_pauldron": "PAULDRON", "eq_mantle": "PAULDRON",
	"eq_plate": "ARMOR", "eq_chain": "ARMOR", "eq_coat": "ARMOR", "eq_leather": "ARMOR", "eq_robe": "ARMOR", "eq_gauntlet": "GLOVES", "eq_gloves": "GLOVES", "eq_boots": "BOOTS", "eq_greaves": "BOOTS"}

signal ready_one
var body := Callable()      # -> Node vroid model pemain (untuk zirah, sarung tangan, sepatu)
var _tex := {}
var _queue: Array = []
var _busy := false
var _vp: SubViewport = null
var _cam: Camera3D
var _hold: Node3D

func _build() -> void:
	_vp = SubViewport.new()
	_vp.size = Vector2i(SIZE, SIZE)
	_vp.transparent_bg = true
	_vp.own_world_3d = true
	_vp.msaa_3d = Viewport.MSAA_4X
	_vp.render_target_update_mode = SubViewport.UPDATE_DISABLED
	add_child(_vp)
	var we := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_COLOR
	e.background_color = Color(0, 0, 0, 0)
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.75, 0.80, 0.90)
	e.ambient_light_energy = 0.75
	we.environment = e
	_vp.add_child(we)
	for l in [[Vector3(-38, 32, 0), 1.35], [Vector3(-12, -140, 0), 0.6]]:
		var d := DirectionalLight3D.new()
		d.rotation_degrees = l[0]
		d.light_energy = l[1]
		_vp.add_child(d)
	_cam = Camera3D.new()
	_cam.projection = Camera3D.PROJECTION_ORTHOGONAL
	_cam.position = Vector3(0, 0, 5)
	_vp.add_child(_cam)
	_hold = Node3D.new()
	_vp.add_child(_hold)

## Gambar untuk barang [id]; null = belum siap atau jenisnya memakai ikon 2D.
func of(id: String, icon: String, rarity: String) -> Texture2D:
	if id == "" or not (NODE.has(icon) or WORN.has(icon)):
		return null
	var k := id + "|" + icon
	if _tex.has(k):
		return _tex[k]
	_tex[k] = null
	_queue.append([k, id, icon, rarity])
	if not _busy:
		_run()
	return null

func has(id: String, icon: String) -> bool:
	return _tex.get(id + "|" + icon) != null

func _run() -> void:
	_busy = true
	while not _queue.is_empty() and is_inside_tree():
		var j: Array = _queue.pop_front()
		if _vp == null:
			_build()
		for c in _hold.get_children():
			c.free()
		_hold.transform = Transform3D.IDENTITY
		if not _place(j[1], j[2], j[3]):
			_tex.erase(j[0])
			if WORN.has(j[2]):
				await get_tree().create_timer(0.5).timeout      # model pemain belum siap; diminta lagi saat digambar ulang
			continue
		_vp.render_target_update_mode = SubViewport.UPDATE_ONCE
		await RenderingServer.frame_post_draw
		if not is_inside_tree():
			return
		var im := _vp.get_texture().get_image()
		if im and not im.is_empty():
			im.generate_mipmaps()
			_tex[j[0]] = ImageTexture.create_from_image(im)
			ready_one.emit()
		await get_tree().process_frame
	_busy = false

func _place(id: String, icon: String, rarity: String) -> bool:
	if NODE.has(icon):
		var nd: String = NODE[icon]
		var mi := MeshInstance3D.new()
		mi.mesh = Weapons.baked(Weapons.form_of(nd, id, icon), Weapons.theme_of(id, rarity), 1.0)
		if mi.mesh == null:
			mi.free()
			return false
		_hold.add_child(mi)
		var flat: bool = nd in ["Round_Shield", "Orb", "Tome_book"] or icon == "eq_sig_nightfall"
		mi.rotation = Vector3(0, 0.55 if flat else 0.35, 0)
		_hold.rotation.z = -0.12 if flat else -PI * 0.25
		if not flat:
			# senjata panjang dan tipis ditebalkan supaya terbaca di kotak kecil
			var b := mi.mesh.get_aabb()
			var k := clampf(0.20 * b.size.y / maxf(b.size.x, 0.01), 1.0, 2.0)
			mi.scale = Vector3(k, 1.0, k)
		_frame(1.0 if not flat else 1.08)
		return true
	var part: String = WORN[icon]
	var r := Armor.tone_of(id, rarity)
	match part:
		"HEAD":
			var cls := str(Bridge.session.get("cls", "SWORDSMAN"))
			var st := Armor.helm_of(cls, id)
			if st == "hat":
				return false
			Armor.helm(st, r, _hold)
			_hold.rotation = Vector3(0.18, -0.6, 0)
		_:
			var v: Node = body.call() if body.is_valid() else null
			if v == null or v.get("sk") == null:
				return false
			var sk: Skeleton3D = v.get("sk")
			var bd: MeshInstance3D = null
			for n in sk.get_parent().find_children("*", "MeshInstance3D", true, false):
				if str(n.name) == "Body":
					bd = n
			if bd == null:
				return false
			var mi := Armor.piece(str(v.get("_built")) + "|" + str(v.get("body_type")), sk, bd, part, id, icon, r, str(Bridge.session.get("cls", "SWORDSMAN")))
			if mi == null:
				return false
			_hold.add_child(mi)
			if part == "PAULDRON":
				# satu bahu saja, dilihat agak dari depan
				var lo := Vector3(INF, INF, INF)
				var hi := -lo
				for sf in mi.mesh.get_surface_count():
					for p in mi.mesh.surface_get_arrays(sf)[Mesh.ARRAY_VERTEX] as PackedVector3Array:
						if p.x > 0.0:
							lo = lo.min(p)
							hi = hi.max(p)
				mi.position = -(lo + hi) * 0.5
				_hold.rotation = Vector3(0.35, 0.35, 0)
				_cam.size = maxf(hi.x - lo.x, hi.y - lo.y) * 1.25
				_cam.position = Vector3(0, 0, 5)
				return true
			if part == "GLOVES":
				# satu tangan saja, jari ke atas
				var b := mi.mesh.get_aabb()
				var hw := b.end.x
				var gx := 9.0
				for p in (mi.mesh as ArrayMesh).surface_get_arrays(0)[Mesh.ARRAY_VERTEX] as PackedVector3Array:
					if p.x > 0.0:
						gx = minf(gx, p.x)
				mi.position = -Vector3((hw + gx) * 0.5, b.get_center().y, b.get_center().z)
				_hold.rotation = Vector3(-0.9, 0.0, 0.0)
				_hold.transform.basis = Basis(Vector3(0, 0, 1), PI * 0.36) * Basis(Vector3(1, 0, 0), 1.2)
				_cam.size = (hw - gx) * 1.12
				_cam.position = Vector3(0, 0, 5)
				return true
			elif part != "PAULDRON":
				_hold.rotation = Vector3(0.16, 0.55 if part == "BOOTS" else 0.35, 0)
	_frame(1.06)
	return true

## Kamera pas mengitari semua mesh di _hold.
func _frame(pad: float) -> void:
	var lo := Vector2(INF, INF)
	var hi := -lo
	for mi in _hold.find_children("*", "MeshInstance3D", true, false):
		var m: Mesh = (mi as MeshInstance3D).mesh
		var xf := Transform3D.IDENTITY
		var p: Node = mi
		while p != _vp:
			xf = (p as Node3D).transform * xf
			p = p.get_parent()
		for i in m.get_surface_count():
			var vs: PackedVector3Array = m.surface_get_arrays(i)[Mesh.ARRAY_VERTEX]
			var step := maxi(1, vs.size() / 1500)
			for k in range(0, vs.size(), step):
				var q := xf * vs[k]
				lo = lo.min(Vector2(q.x, q.y))
				hi = hi.max(Vector2(q.x, q.y))
	var c := (lo + hi) * 0.5
	_cam.size = maxf(hi.x - lo.x, hi.y - lo.y) * pad * 1.04
	_cam.position = Vector3(c.x, c.y, 5)
