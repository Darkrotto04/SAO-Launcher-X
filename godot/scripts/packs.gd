extends Node
## Paket dunia 3D. Aplikasi mengunduh dunia dalam beberapa berkas .pck (WorldPack.kt) dan menjalankan mesin dengan
## "--main-pack <core>" dan "-- --packs=<daftar>". Autoload pertama: paket lain dipasang sebelum skrip mana pun memuat isinya.
## Jangan memakai preload di sini.

static var failed := ""

func _init() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--packs="):
			_mount(a.trim_prefix("--packs="))

func _mount(list: String) -> void:
	var f := FileAccess.open(list, FileAccess.READ)
	if f == null:
		failed = list
		push_error("PACKS daftar tidak terbaca: " + list)
		return
	var n := 0
	while not f.eof_reached():
		var p := f.get_line().strip_edges()
		if p == "":
			continue
		if ProjectSettings.load_resource_pack(p, false):
			n += 1
		else:
			failed = p
			push_error("PACKS gagal: " + p)
	print("PACKS OK " + str(n))
