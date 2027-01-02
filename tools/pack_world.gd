extends SceneTree
## Dijalankan tools/make_world_packs.py: baris "P<tab>berkas.pck" membuka paket, "F<tab>res://tujuan<tab>/sumber" menambah berkas.

func _init() -> void:
	var f := FileAccess.open(OS.get_environment("SAO_PACK_LIST"), FileAccess.READ)
	var pk: PCKPacker = null
	var n := 0
	while f and not f.eof_reached():
		var c := f.get_line().split("\t")
		if c[0] == "P":
			if pk:
				pk.flush()
			pk = PCKPacker.new()
			if pk.pck_start(c[1], 16) != OK:
				print("PACK GAGAL " + c[1]); quit(1); return
			n += 1
		elif c[0] == "F":
			if pk.add_file(c[1], c[2]) != OK:
				print("PACK GAGAL " + c[2]); quit(1); return
	if pk:
		pk.flush()
	print("PACK OK " + str(n))
	quit(0)
