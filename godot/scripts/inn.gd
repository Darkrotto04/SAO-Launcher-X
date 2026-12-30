extends RefCounted
## Sistem penginapan (Inn): check-in dengan resepsionis, kunci kamar bernomor, tidur, peti penyimpanan,
## checkout, denda terlambat, denda kunci hilang, barang titipan di resepsionis (7 hari).
## Waktu memakai jam nyata (Unix). Status disimpan di Bridge.state["inn"] dan Bridge.state["storage"].
##
## Bridge.state["inn"]: {city, inn, name, room, start, until, rate}  (null = tidak menginap)
## Bridge.state["storage"]: {items: {id: n}, city, inn, until, at: "room"|"desk"}

const PLANS := [
	{"label": "1 malam (8 jam)", "hours": 8, "price": 300},
	{"label": "1 hari (24 jam)", "hours": 24, "price": 800},
	{"label": "3 hari", "hours": 72, "price": 2000},
]
const LATE_PER_HOUR := 60
const KEY_FINE := 500
const CUSTODY_DAYS := 7
const CUSTODY_FEE_PER_DAY := 100
const ROOMS := 20

var main: Node

func _init(m: Node) -> void:
	main = m

static func now() -> float:
	return Time.get_unix_time_from_system()

static func fmt_left(sec: float) -> String:
	var s := int(maxf(sec, 0.0))
	var h := s / 3600
	var m := (s % 3600) / 60
	if h >= 24:
		return "%d %s %d %s" % [h / 24, Bridge.t("hari"), h % 24, Bridge.t("jam")]
	return "%d %s %d %s" % [h, Bridge.t("jam"), m, Bridge.t("menit")]

func stay() -> Dictionary:
	var s = Bridge.state.get("inn")
	return s if s is Dictionary else {}

func storage() -> Dictionary:
	var s = Bridge.state.get("storage")
	if not (s is Dictionary):
		s = {"items": {}, "city": "", "inn": -1, "until": 0.0, "at": "room"}
		Bridge.state["storage"] = s
	return s

func stored_count() -> int:
	var n := 0
	for k in storage()["items"]:
		n += int(storage()["items"][k])
	return n

## Kamar yang ditempati tamu lain hari ini (berganti tiap hari, tetap selama sehari).
func occupied(city: String, inn: int) -> Array:
	var day := int(now() / 86400.0)
	var r := RandomNumberGenerator.new()
	r.seed = hash("%s|%d|%d" % [city, inn, day])
	var count := r.randi_range(9, 17)
	var rooms := range(1, ROOMS + 1)
	var out := []
	while out.size() < count and not rooms.is_empty():
		var i := r.randi() % rooms.size()
		out.append(rooms[i])
		rooms.remove_at(i)
	var s := stay()
	if not s.is_empty() and s.get("city") == city and int(s.get("inn", -1)) == inn:
		out.erase(int(s["room"]))
	return out

func free_rooms(city: String, inn: int) -> Array:
	var occ := occupied(city, inn)
	var free := []
	for i in range(1, ROOMS + 1):
		if not occ.has(i):
			free.append(i)
	return free

# ---------------------------------------------------------------------------
# Villa: sewa satu rumah penuh (10 villa per kota, di bukit villa)
# Bridge.state["villa"]: {city, villa, name, start, until}
# ---------------------------------------------------------------------------

const VILLAS := 10
const VILLA_PLANS := [
	{"label": "1 hari (24 jam)", "hours": 24, "price": 5000},
	{"label": "3 hari", "hours": 72, "price": 12000},
	{"label": "7 hari", "hours": 168, "price": 25000},
]
const VILLA_LATE_PER_HOUR := 300
const VILLA_KEY_FINE := 1000

func villa() -> Dictionary:
	var v = Bridge.state.get("villa")
	return v if v is Dictionary else {}

## Villa yang dibooking tamu lain hari ini. Beberapa hari semua penuh.
func villas_booked(city: String) -> Array:
	var day := int(now() / 86400.0)
	var r := RandomNumberGenerator.new()
	r.seed = hash("villa|%s|%d" % [city, day])
	var count := VILLAS if r.randf() < 0.15 else r.randi_range(4, 8)
	var pool := range(1, VILLAS + 1)
	var out := []
	while out.size() < count and not pool.is_empty():
		var i := r.randi() % pool.size()
		out.append(pool[i])
		pool.remove_at(i)
	var v := villa()
	if not v.is_empty() and v.get("city") == city:
		out.erase(int(v["villa"]))
	return out

func _villa_late_fee() -> int:
	var v := villa()
	if v.is_empty():
		return 0
	var over := now() - float(v["until"])
	return 0 if over <= 0.0 else VILLA_LATE_PER_HOUR * int(ceil(over / 3600.0))

func villa_desk(city: String) -> void:
	_check_custody()
	var title := Bridge.t("Kantor Villa")
	var v := villa()
	var mine: bool = not v.is_empty() and v.get("city") == city
	var st := storage()
	var has_items: bool = stored_count() > 0 and st.get("city") == city and int(st.get("inn", -1)) >= 100 and st.get("at") == "desk"
	if mine:
		var left := float(v["until"]) - now()
		var text := "Villa %d · %s: %s" % [int(v["villa"]), Bridge.t("sisa waktu"), fmt_left(left)]
		var opts := []
		if left < 0.0:
			text = Bridge.t("Masa sewa villa habis") + " (" + fmt_left(-left) + "). " + Bridge.t("Tarif terlambat") + ": %d Gold." % _villa_late_fee()
			opts.append([Bridge.t("Checkout & bayar") + " %d Gold" % _villa_late_fee(), "checkout"])
		else:
			opts.append([Bridge.t("Checkout (kembalikan kunci)"), "checkout"])
			opts.append([Bridge.t("Perpanjang 1 hari") + " (5000 Gold)", "extend"])
		opts.append([Bridge.t("Kunci hilang") + " (%s %d Gold)" % [Bridge.t("denda"), VILLA_KEY_FINE], "lostkey"])
		opts.append([Bridge.t("Tutup"), ""])
		main.call("open_dialog", title, text, opts, Callable(self, "_on_villa").bind(city))
		return
	if not v.is_empty():
		main.call("open_dialog", title, Bridge.t("Kamu masih menyewa villa di kota lain. Checkout dulu di sana."), [[Bridge.t("Tutup"), ""]], Callable())
		return
	var booked := villas_booked(city)
	var free := VILLAS - booked.size()
	var text2 := Bridge.t("Villa pribadi dengan kamar tidur, dapur, peti penyimpanan, dan taman.") + " " + Bridge.t("Villa kosong") + ": %d/%d. " % [free, VILLAS]
	var opts2 := []
	if free <= 0:
		text2 = Bridge.t("Maaf, semua villa sudah dibooking hari ini. Coba lagi besok.")
	else:
		text2 += "(Gold: %d)" % int(main.get("gold"))
		for i in VILLA_PLANS.size():
			opts2.append([Bridge.t(VILLA_PLANS[i]["label"]) + " · %d Gold" % int(VILLA_PLANS[i]["price"]), "plan%d" % i])
	if has_items:
		var fee := custody_fee()
		opts2.append([Bridge.t("Ambil barang titipan") + (" (%d Gold)" % fee if fee > 0 else " (" + Bridge.t("gratis") + ")"), "pickup"])
	opts2.append([Bridge.t("Tutup"), ""])
	main.call("open_dialog", title, text2, opts2, Callable(self, "_on_villa").bind(city))

func _on_villa(choice: String, city: String) -> void:
	var v := villa()
	if choice.begins_with("plan"):
		var plan: Dictionary = VILLA_PLANS[int(choice.substr(4))]
		var booked := villas_booked(city)
		var free := []
		for i in range(1, VILLAS + 1):
			if not booked.has(i):
				free.append(i)
		if free.is_empty() or not _pay(int(plan["price"])):
			return
		var num: int = free[randi() % free.size()]
		Bridge.state["villa"] = {"city": city, "villa": num, "name": "Villa %d" % num, "start": now(),
			"until": now() + float(plan["hours"]) * 3600.0}
		Bridge.save_state()
		main.call("open_dialog", Bridge.t("Kantor Villa"), Bridge.t("Terima kasih! Ini kunci") + " Villa %d. %s" % [num, Bridge.t("Villa ada di bukit di belakang kantor; naiki tangga ke teras villa. Nomor tertulis di depan pintu.")], [[Bridge.t("Terima kunci"), ""]], Callable())
		main.call("feed", "🔑 Villa %d" % num)
	elif choice == "extend":
		if not _pay(5000):
			return
		v["until"] = float(v["until"]) + 86400.0
		Bridge.save_state()
		main.call("toast", Bridge.t("Sewa villa diperpanjang") + " · " + fmt_left(float(v["until"]) - now()))
	elif choice == "lostkey":
		if _pay(VILLA_KEY_FINE):
			main.call("toast", Bridge.t("Kunci baru dibuat. Denda kunci hilang dibayar."))
	elif choice == "checkout":
		var fee := _villa_late_fee()
		if fee > 0 and not _pay(fee):
			return
		var st := storage()
		if stored_count() > 0 and int(st.get("inn", -1)) >= 100:
			st["at"] = "desk"
			st["until"] = float(v["until"])
		Bridge.state["villa"] = null
		Bridge.save_state()
		var msg := Bridge.t("Checkout villa selesai. Terima kasih!")
		if stored_count() > 0 and int(st.get("inn", -1)) >= 100:
			msg += " " + Bridge.t("Barangmu dititipkan di kantor villa (maks. 7 hari).")
		main.call("toast", msg)
	elif choice == "pickup":
		var fee2 := custody_fee()
		if fee2 > 0 and not _pay(fee2):
			return
		_return_all()
		main.call("toast", Bridge.t("Barang titipan dikembalikan ke tas."))

## Pintu villa: "" bila boleh masuk.
func villa_door(city: String, num: int) -> String:
	var v := villa()
	if v.is_empty() or v.get("city") != city or int(v["villa"]) != num:
		if villas_booked(city).has(num):
			return Bridge.t("Terkunci · villa ini disewa tamu lain.")
		return Bridge.t("Terkunci · sewa villa di Kantor Villa.")
	if now() > float(v["until"]):
		return Bridge.t("Masa sewa villa habis. Bayar di Kantor Villa.")
	return ""

## Barang di peti kamar: hangus bila lewat batas titip.
func _check_custody() -> void:
	var st := storage()
	if stored_count() == 0:
		return
	var limit: float = float(st.get("until", 0.0)) + CUSTODY_DAYS * 86400.0
	if now() > limit:
		Bridge.state["storage"] = {"items": {}, "city": "", "inn": -1, "until": 0.0, "at": "room"}
		Bridge.save_state()
		main.call("toast", Bridge.t("Barang titipan di penginapan sudah melewati 7 hari dan hangus."))

func custody_fee() -> int:
	var st := storage()
	var over := now() - float(st.get("until", 0.0))
	if over <= 0.0:
		return 0
	return CUSTODY_FEE_PER_DAY * int(ceil(over / 86400.0))

func late_fee() -> int:
	var s := stay()
	if s.is_empty():
		return 0
	var over := now() - float(s["until"])
	if over <= 0.0:
		return 0
	return LATE_PER_HOUR * int(ceil(over / 3600.0))

# ---------------------------------------------------------------------------
# Dialog resepsionis
# ---------------------------------------------------------------------------

func desk(city: String, inn: int, inn_name: String) -> void:
	_check_custody()
	var s := stay()
	var here: bool = not s.is_empty() and s.get("city") == city and int(s.get("inn", -1)) == inn
	var st := storage()
	var has_items: bool = stored_count() > 0 and st.get("city") == city and int(st.get("inn", -1)) == inn
	if here:
		var left := float(s["until"]) - now()
		var text := "%s %d · %s: %s" % [Bridge.t("Kamar"), int(s["room"]), Bridge.t("sisa waktu"), fmt_left(left)]
		var opts := []
		if left < 0.0:
			text = Bridge.t("Masa menginap sudah habis") + " (" + fmt_left(-left) + "). " + Bridge.t("Tarif terlambat") + ": %d Gold." % late_fee()
			opts.append([Bridge.t("Checkout & bayar") + " %d Gold" % late_fee(), "checkout"])
		else:
			opts.append([Bridge.t("Checkout (kembalikan kunci)"), "checkout"])
			opts.append([Bridge.t("Perpanjang 1 hari") + " (800 Gold)", "extend"])
		opts.append([Bridge.t("Kunci hilang") + " (%s %d Gold)" % [Bridge.t("denda"), KEY_FINE], "lostkey"])
		opts.append([Bridge.t("Tutup"), ""])
		main.call("open_dialog", inn_name, text, opts, Callable(self, "_on_desk").bind(city, inn, inn_name))
		return
	if not s.is_empty():
		var other := Bridge.t("Kamu masih menginap di") + " " + str(s.get("name", "")) + ". " + Bridge.t("Checkout dulu di sana.")
		main.call("open_dialog", inn_name, other, [[Bridge.t("Tutup"), ""]], Callable())
		return
	var free := free_rooms(city, inn)
	var text2 := Bridge.t("Selamat datang! Kamar kosong") + ": %d/%d. " % [free.size(), ROOMS]
	var opts2 := []
	if free.is_empty():
		text2 = Bridge.t("Maaf, semua kamar penuh hari ini.")
	else:
		text2 += Bridge.t("Pilih lama menginap") + " (Gold: %d)" % int(main.get("gold"))
		for i in PLANS.size():
			opts2.append([Bridge.t(PLANS[i]["label"]) + " · %d Gold" % int(PLANS[i]["price"]), "plan%d" % i])
	if has_items:
		var fee := custody_fee()
		opts2.append([Bridge.t("Ambil barang titipan") + (" (%d Gold)" % fee if fee > 0 else " (" + Bridge.t("gratis") + ")"), "pickup"])
	opts2.append([Bridge.t("Tutup"), ""])
	main.call("open_dialog", inn_name, text2, opts2, Callable(self, "_on_desk").bind(city, inn, inn_name))

func _pay(amount: int) -> bool:
	var g := int(main.get("gold"))
	if g < amount:
		main.call("toast", Bridge.t("Gold tidak cukup") + " (%d Gold)" % amount)
		return false
	main.set("gold", g - amount)
	Bridge.report_event({"spend": amount})
	return true

func _on_desk(choice: String, city: String, inn: int, inn_name: String) -> void:
	var s := stay()
	if choice.begins_with("plan"):
		var plan: Dictionary = PLANS[int(choice.substr(4))]
		var free := free_rooms(city, inn)
		if free.is_empty() or not _pay(int(plan["price"])):
			return
		var room: int = free[randi() % free.size()]
		Bridge.state["inn"] = {"city": city, "inn": inn, "name": inn_name, "room": room, "start": now(),
			"until": now() + float(plan["hours"]) * 3600.0, "rate": int(plan["price"])}
		var st := storage()
		if stored_count() == 0 or (st.get("city") == city and int(st.get("inn", -1)) == inn):
			st["city"] = city
			st["inn"] = inn
			st["until"] = Bridge.state["inn"]["until"]
			st["at"] = "room"
		Bridge.save_state()
		var floor_txt := Bridge.t("lantai 1") if room <= 10 else Bridge.t("lantai 2")
		main.call("open_dialog", inn_name, Bridge.t("Terima kasih! Ini kunci kamar") + " %d (%s). %s" % [room, floor_txt, Bridge.t("Kamar ada di lorong belakang. Peti penyimpanan di kamar gratis selama masa sewa.")], [[Bridge.t("Terima kunci"), ""]], Callable())
		main.call("feed", "🔑 " + Bridge.t("Kunci kamar") + " %d" % room)
	elif choice == "extend":
		if not _pay(800):
			return
		s["until"] = float(s["until"]) + 86400.0
		storage()["until"] = s["until"]
		Bridge.save_state()
		main.call("toast", Bridge.t("Menginap diperpanjang") + " · " + fmt_left(float(s["until"]) - now()))
	elif choice == "lostkey":
		if _pay(KEY_FINE):
			main.call("toast", Bridge.t("Kunci baru dibuat. Denda kunci hilang dibayar."))
	elif choice == "checkout":
		var fee := late_fee()
		if fee > 0 and not _pay(fee):
			return
		var st := storage()
		if stored_count() > 0 and int(st.get("inn", -1)) < 100:
			st["at"] = "desk"
			# barang tetap gratis sampai akhir masa sewa, setelah itu kena biaya titip per hari
			st["until"] = float(s["until"])
		Bridge.state["inn"] = null
		Bridge.save_state()
		var msg := Bridge.t("Checkout selesai. Terima kasih sudah menginap!")
		if stored_count() > 0:
			msg += " " + Bridge.t("Barangmu dititipkan di resepsionis (maks. 7 hari).")
		main.call("toast", msg)
	elif choice == "pickup":
		var fee2 := custody_fee()
		if fee2 > 0 and not _pay(fee2):
			return
		_return_all()
		main.call("toast", Bridge.t("Barang titipan dikembalikan ke tas."))

func _return_all() -> void:
	var st := storage()
	for id in st["items"].keys():
		var n := int(st["items"][id])
		if n > 0:
			Bridge.bag_add(id, n)
	st["items"] = {}
	Bridge.save_state()

# ---------------------------------------------------------------------------
# Kamar
# ---------------------------------------------------------------------------

## Cek kunci untuk pintu kamar. Return "" bila boleh masuk, selain itu alasan.
func door_check(city: String, inn: int, room: int) -> String:
	var s := stay()
	if s.is_empty() or s.get("city") != city or int(s.get("inn", -1)) != inn or int(s["room"]) != room:
		if occupied(city, inn).has(room):
			return Bridge.t("Terkunci · kamar ini sedang ditempati tamu lain.")
		return Bridge.t("Terkunci · pesan kamar dulu di resepsionis.")
	if now() > float(s["until"]):
		return Bridge.t("Masa sewa habis. Bayar perpanjangan/checkout di resepsionis.")
	return ""

## Barang boleh diakses dari peti kamar selama masa sewa.
func storage_open() -> bool:
	var s := stay()
	if not s.is_empty() and now() <= float(s["until"]):
		return true
	var v := villa()
	return not v.is_empty() and now() <= float(v["until"])

func store(id: String, n: int) -> void:
	if not Bridge.bag_remove(id, n):
		return
	var st := storage()
	st["items"][id] = int(st["items"].get(id, 0)) + n
	var s := stay()
	if not s.is_empty() and now() <= float(s["until"]):
		st["city"] = s.get("city", st.get("city", ""))
		st["inn"] = s.get("inn", st.get("inn", -1))
		st["until"] = s.get("until", st.get("until", 0.0))
	else:
		var v := villa()
		st["city"] = v.get("city", st.get("city", ""))
		st["inn"] = 100 + int(v.get("villa", 0))
		st["until"] = v.get("until", st.get("until", 0.0))
	st["at"] = "room"
	Bridge.save_state()

func take(id: String, n: int) -> void:
	var st := storage()
	var have := int(st["items"].get(id, 0))
	n = mini(n, have)
	if n <= 0:
		return
	if not Bridge.bag_fits(id):
		main.call("toast", Bridge.t("Tas penuh"))
		return
	if have - n <= 0:
		st["items"].erase(id)
	else:
		st["items"][id] = have - n
	Bridge.bag_add(id, n)
	Bridge.save_state()
