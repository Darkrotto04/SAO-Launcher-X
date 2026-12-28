extends Node3D
## AnimForge efekt oynatıcısı. play(): baştan oynat. stop(): sürdür evresinden çık, sön evresini oynat.
## effect_event(name, data): efektin olayları (hasar ve durum oyunun kodunda). finished: efekt bitti.

signal effect_event(name: StringName, data: Dictionary)
signal finished

@export var autoplay := true
## once | loop | until_stopped
@export var playback := "once"
@export var sustain_start := 0.0
@export var sustain_end := 0.0
@export var outro_start := -1.0

var _stopping := false
@onready var _anim: AnimationPlayer = $AnimationPlayer

func _ready() -> void:
	if autoplay:
		play()

func play() -> void:
	_stopping = false
	_anim.play(&"effect")
	_anim.seek(0.0, true)

func stop() -> void:
	if playback == "until_stopped" and not _stopping and outro_start >= 0.0:
		_stopping = true
		_anim.seek(outro_start, true)
	else:
		_anim.stop()
		finished.emit()

func _process(_delta: float) -> void:
	if playback != "until_stopped" or _stopping or not _anim.is_playing():
		return
	if sustain_end > sustain_start and _anim.current_animation_position >= sustain_end:
		_anim.seek(sustain_start + (_anim.current_animation_position - sustain_end), true)

## bu kullanımın ayarı: rengi (her rengi bununla çarpılır), parlaklığı (katı) ve hızı. Efektin kendisi değişmez:
## malzemeleri bu kullanım için kopyalanır (aynı efektin başka kullanımları etkilenmez).
func set_look(tint: Color, gain: float, speed: float) -> void:
	_anim.speed_scale = speed
	for n in find_children("*", "GeometryInstance3D", true, false):
		if n is MeshInstance3D and n.material_override is ShaderMaterial:
			n.material_override = n.material_override.duplicate()
			_look(n.material_override, tint, gain)
		elif n is GPUParticles3D:
			n.speed_scale = speed
			var pm := n.draw_pass_1 as PrimitiveMesh
			if pm != null and pm.material is ShaderMaterial:
				pm = pm.duplicate()
				var m: ShaderMaterial = pm.material.duplicate()
				pm.material = m
				n.draw_pass_1 = pm
				_look(m, tint, gain)

func _look(m: ShaderMaterial, tint: Color, gain: float) -> void:
	m.set_shader_parameter("use_tint", Vector3(tint.r, tint.g, tint.b))
	m.set_shader_parameter("use_gain", gain)

func emit_event(name: StringName, data: Dictionary = {}) -> void:
	effect_event.emit(name, data)

func _on_animation_finished(_name: StringName) -> void:
	if playback != "loop":
		finished.emit()
