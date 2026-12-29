extends Node3D
## Tunggangan yang dipanggil keluar: berdiri di dekat pemain, mengikuti bila ditinggal, bisa dinaiki dari dekat.

const BeastScript = preload("res://scripts/beast.gd")
var beast: Node3D
var title := ""
var _go := false

func setup(kind: String, name_v: String) -> void:
	title = name_v
	beast = BeastScript.new()
	add_child(beast)
	beast.call("build", kind, 1.0)

func update(delta: float, p: Node3D, w: Node3D) -> void:
	var to: Vector3 = p.position - position
	to.y = 0.0
	var d := to.length()
	# mulai berjalan saat pemain menjauh, berhenti di sampingnya
	if d > 7.0:
		_go = true
	elif d < 3.4:
		_go = false
	if d > 45.0:
		position = p.position - to.normalized() * 4.0
	elif _go and p.get("mount_node") == null:
		var step := to.normalized() * minf(9.0, 3.0 + d * 0.6) * delta
		var np := position + step
		var out: Vector2 = w.call("push_dynamic", w.call("push_out", Vector2(np.x, np.z), 0.95), 0.9, self)
		np.x = out.x
		np.z = out.y
		if w.call("walkable", np.x, np.z) and not w.call("blocked_by_solid", Vector2(np.x, np.z), 0.9):
			position = np
		else:
			position += step.rotated(Vector3.UP, 0.9)
		rotation.y = lerp_angle(rotation.y, atan2(to.x, to.z), clampf(delta * 5.0, 0.0, 1.0))
	position.y = lerpf(position.y, float(w.call("height_at", position.x, position.z)), clampf(delta * 12.0, 0.0, 1.0))
	beast.call("animate", delta, _go, 1.2)
