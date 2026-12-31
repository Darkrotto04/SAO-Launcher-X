extends Node
## Mode --maps (alat, bukan bagian permainan): memotret tiap area dan kota tegak lurus dari atas.
## Hasil di $SAO_MAPS: <id>.png (gambar), <id>_m.png (topeng bangunan: putih = lebih dari 2 m di atas tanah),
## <id>.json (ukuran dan titik layanan). tools/make_maps.py mengolahnya menjadi godot/maps/.
## $SAO_MAP_IDS = daftar area dipisah koma (kosong = semua).

const WorldScript = preload("res://scripts/world.gd")
const Areas = preload("res://scripts/areas.gd")

const MASK := """
shader_type spatial;
render_mode unshaded, cull_disabled, fog_disabled;
uniform sampler2D ground : filter_linear, repeat_disable;
uniform vec2 size;
uniform float on = 1.0;
varying vec3 wp;
void vertex() { wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	float g = texture(ground, wp.xz / size + 0.5).r;
	ALBEDO = vec3(on * step(g + 2.0, wp.y));
}
"""

func _ready() -> void:
	_run.call_deferred()

func _run() -> void:
	var out := OS.get_environment("SAO_MAPS")
	DirAccess.make_dir_recursive_absolute(out)
	var ids: Array = Array(OS.get_environment("SAO_MAP_IDS").split(",", false))
	if ids.is_empty():
		ids = Areas.AREAS.keys() + Areas.CITIES.keys()
	for id in ids:
		await _shoot(str(id), out)
	get_tree().quit()

func _shoot(id: String, out: String) -> void:
	var w: Node3D = WorldScript.new()
	var vp := SubViewport.new()
	vp.own_world_3d = true
	vp.msaa_3d = Viewport.MSAA_4X
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	add_child(vp)
	vp.add_child(w)
	w.call("build", id, 2)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var px := 1280 if Areas.is_city(id) else 960
	vp.size = Vector2i(px, int(round(px * H / W)))
	var c := Camera3D.new()
	c.projection = Camera3D.PROJECTION_ORTHOGONAL
	c.keep_aspect = Camera3D.KEEP_HEIGHT
	c.size = H
	c.near = 1.0
	c.far = 700.0
	vp.add_child(c)
	c.look_at_from_position(Vector3(0, 320, 0), Vector3.ZERO, Vector3(0, 0, -1))
	c.make_current()
	var env: Environment = (w.get("env_node") as WorldEnvironment).environment
	env.fog_enabled = false
	env.glow_enabled = false
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color = Color(0.72, 0.76, 0.85)
	env.ambient_light_energy = 0.75
	env.tonemap_exposure = 0.8
	var sun: DirectionalLight3D = w.get("sun")
	sun.light_energy = 1.5
	sun.light_color = Color(1.0, 0.96, 0.88)
	sun.rotation_degrees = Vector3(-50, -35, 0)
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_ORTHOGONAL
	sun.directional_shadow_max_distance = 660.0
	for n in w.find_children("*", "Node3D", true, false):
		if n is Label3D or n is CPUParticles3D or n is GPUParticles3D or str(n.name).rstrip("0123456789") in ["Clouds", "Mountains", "Beam", "Wind"]:
			(n as Node3D).visible = false
		if n is GeometryInstance3D:
			(n as GeometryInstance3D).visibility_range_begin = 0.0
			(n as GeometryInstance3D).visibility_range_end = 0.0
			if n.has_meta("far"):
				(n as Node3D).visible = false
	var tw = w.get("town")
	if tw != null:
		for v in tw.villagers:
			(v["node"] as Node3D).visible = false
		if tw.guards:
			for g in tw.guards.list:
				(g["node"] as Node3D).visible = false
	for k in 8:
		await get_tree().process_frame
	vp.get_texture().get_image().save_png("%s/%s.png" % [out, id])
	var info := {"w": W, "h": H, "pts": [], "gates": []}
	for g in w.get("gates"):
		info["gates"].append([str(g["id"]), snappedf(g["pos"].x, 0.1), snappedf(g["pos"].z, 0.1)])
	if tw != null:
		for it in tw.interacts:
			var p: Vector3 = it["pos"]
			info["pts"].append([snappedf(p.x, 0.1), snappedf(p.z, 0.1), str(it["label"]), str(it["action"]), str(it.get("kind", "")), str(it.get("nid", ""))])
		# topeng bangunan
		var nx: int = w.get("nx")
		var nz: int = w.get("nz")
		var gi := Image.create(nx, nz, false, Image.FORMAT_RF)
		for iz in nz:
			for ix in nx:
				gi.set_pixel(ix, iz, Color(float(w.call("height_at", -W * 0.5 + ix * 2.0, -H * 0.5 + iz * 2.0)), 0, 0))
		var sh := Shader.new()
		sh.code = MASK
		var on := ShaderMaterial.new()
		on.shader = sh
		on.set_shader_parameter("ground", ImageTexture.create_from_image(gi))
		on.set_shader_parameter("size", Vector2(W, H))
		var off := on.duplicate() as ShaderMaterial
		off.set_shader_parameter("on", 0.0)
		env.tonemap_mode = Environment.TONE_MAPPER_LINEAR
		env.tonemap_exposure = 1.0
		env.adjustment_enabled = false
		vp.msaa_3d = Viewport.MSAA_DISABLED
		for n in w.find_children("*", "GeometryInstance3D", true, false):
			var g := n as GeometryInstance3D
			if str(g.get_meta("kind", "")) == "tree" or (g is MeshInstance3D and (g as MeshInstance3D).mesh is PlaneMesh):
				g.visible = false
			g.material_override = off if str(g.name) == "Terrain" else on
		for k in 4:
			await get_tree().process_frame
		vp.get_texture().get_image().save_png("%s/%s_m.png" % [out, id])
	var fa := FileAccess.open("%s/%s.json" % [out, id], FileAccess.WRITE)
	fa.store_string(JSON.stringify(info))
	fa.close()
	print("MAP ", id, " ", W, "x", H)
	vp.queue_free()
	for k in 3:
		await get_tree().process_frame
