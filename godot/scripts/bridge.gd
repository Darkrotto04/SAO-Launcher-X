extends Node
## Jembatan ke SAO Launcher (plugin Android "SaoBridge").
## Di luar Android (uji headless di CI) memakai sesi contoh.

var plugin: Object = null
var session: Dictionary = {}
var smoke := false
var lang := "id"

const EN := {
	"KELUAR": "EXIT",
	"Memuat": "Loading",
	"Bangkit dalam": "Reviving in",
	"TUMBANG": "DEFEATED",
	"Kualitas": "Quality",
	"Hemat": "Low",
	"Tinggi": "High",
	"Gerbang": "Gate",
	"Berdiri di gerbang": "Stand in the gate",
	"Terkunci": "Locked",
	"Kota": "City",
	"MINI BOSS": "MINI BOSS",
	"BOSS": "BOSS",
	"MP tidak cukup": "Not enough MP",
	"Zona aman": "Safe zone",
	"Menuju": "Heading to",
	"SERANG": "ATTACK",
	"SKILL": "SKILL",
	"HINDAR": "DODGE",
	"Grafis": "Graphics",
	"Seimbang": "Balanced",
	"Dapat": "Got",
	"Padang Verdant": "Verdant Plains",
	"Danau Cermin": "Mirror Lake",
	"Bukit Tembaga": "Copper Hills",
	"Reruntuhan Kuno": "Ancient Ruins",
	"Hutan Bisikan": "Whisper Woods",
	"Sarang Tawon": "Hornet Nest",
	"Dataran Kobold": "Kobold Lair",
	"Labirin Kobold": "Kobold Labyrinth",
	"Kota Dawnhold": "Dawnhold City",
	"Pelabuhan Marisa": "Marisa Harbor",
	"Benteng Ironcrest": "Ironcrest Fortress",
	"Desa Sylvaria": "Sylvaria Village",
	"Tangga Aincrad · Floor 2": "Aincrad Stairway · Floor 2",
	"Kota · Zona aman": "City · Safe zone",
	"MASUK": "ENTER",
	"Katedral · Quest Utama": "Cathedral · Main Quest",
	"Pandai Besi": "Blacksmith",
	"Pasar · Toko": "Market · Shop",
	"Kristal Teleport": "Teleport Crystal",
	"Colosseum": "Colosseum",
	"Balai Kota": "City Hall",
	"Penginapan": "Inn",
	"Kastil Ironcrest · Quest": "Ironcrest Castle · Quest",
	"Bengkel Tempa": "Forge",
	"Pasar": "Market",
	"Sarang Naga · Kandang": "Dragon Nest · Stable",
	"Kedai": "Tavern",
	"Pohon Dunia · Tetua": "World Tree · Elder",
	"Pasar · Toko Ramuan": "Market · Potion Shop",
	"Amfiteater": "Amphitheater",
	"Penginapan · Quest": "Inn · Quest",
	"Pasar Ikan · Toko": "Fish Market · Shop",
	"Dermaga · Kapal": "Docks · Ships",
	"Mercusuar": "Lighthouse",
	"Keluar": "Exit",
	"Rumah": "House",
	"Rumah Besar": "Large House",
	"Rumah Warga": "Villager's House",
	"Bar & Kedai": "Bar & Tavern",
	"Toko": "Shop",
	"Katedral": "Cathedral",
	"Warga": "Villager",
	"Pemilik Rumah": "Home Owner",
	"Masuk": "Entering",
	"Pemilik Penginapan · Istirahat": "Innkeeper · Rest",
	"Pengelana · Rumor": "Traveler · Rumors",
	"Bartender · Pesan Makanan": "Bartender · Order Food",
	"Pemusik · Dengarkan": "Bard · Listen",
	"Papan Rumor": "Rumor Board",
	"Pedagang · Toko": "Merchant · Shop",
	"Pandai Besi · Tempa": "Blacksmith · Forge",
	"Pendeta · Quest": "Priest · Quest",
	"Walikota · Quest": "Mayor · Quest",
	"Istirahat selesai · HP & MP penuh · Rested: EXP +10% (30 menit)": "Rested · HP & MP full · Rested: EXP +10% (30 min)",
	"Titik bangkit disimpan di kota ini": "Respawn point saved in this city",
	"Gold tidak cukup (200 Gold)": "Not enough Gold (200 Gold)",
	"Hidangan Kedai: ATK +10% (10 menit), HP penuh · -200 Gold": "Tavern meal: ATK +10% (10 min), HP full · -200 Gold",
	"Semangat pulih: MP penuh": "Spirits lifted: MP full",
	"BICARA": "TALK",
	"ISTIRAHAT": "REST",
	"PESAN": "ORDER",
	"DENGAR": "LISTEN",
	"TELEPORT": "TELEPORT",
	"BUKA": "OPEN",
	"Kembali ke launcher untuk kota": "Back to the launcher for the city",
	"Gerbang terkunci": "Gate locked",
	"Kabarnya Kobold Lord menyimpan harta di ruang terdalam Labirin.": "They say the Kobold Lord hides treasure in the deepest room of the Labyrinth.",
	"Serigala Dire di Hutan Bisikan lebih ganas saat senja.": "The Dire Wolves of Whisper Woods turn fiercer at dusk.",
	"Pandai besi bilang senjata langka jatuh dari mini boss bertanda bintang.": "The blacksmith says rare weapons drop from star-marked mini bosses.",
	"Konon tangga ke Floor 2 dijaga raksasa bertanduk.": "Rumor has it a horned giant guards the stairs to Floor 2.",
	"Lingkaran merah di tanah? Tekan HINDAR tepat waktu!": "A red circle on the ground? Press DODGE just in time!",
	"Istirahat di penginapan memberi EXP lebih banyak setelahnya.": "Resting at the inn gives you more EXP afterwards.",
	"Pedagang Marisa membeli ikan segar dengan harga bagus.": "Marisa merchants pay well for fresh fish.",
	"Para elf Sylvaria menjaga Pohon Dunia sejak awal Aincrad.": "The elves of Sylvaria have guarded the World Tree since Aincrad began.",
	"♪ Lagu para pendekar yang menembus lantai demi lantai…": "♪ A song of the warriors who clear floor after floor…",
	"♪ Balada sang naga Ironcrest dan ksatria pemberani…": "♪ The ballad of the Ironcrest dragon and the brave knight…",
	"♪ Nyanyian ombak Marisa di bawah cahaya mercusuar…": "♪ A chant of Marisa's waves beneath the lighthouse glow…",
	"Selamat datang, petualang!": "Welcome, adventurer!", "Hati-hati di luar kota ya.": "Be careful outside the city.",
	"Mau teh? Hehe, bercanda.": "Want some tea? Hehe, just kidding.", "Aincrad indah hari ini.": "Aincrad looks lovely today.",
}

func _ready() -> void:
	smoke = "--smoke" in OS.get_cmdline_user_args()
	if Engine.has_singleton("SaoBridge"):
		plugin = Engine.get_singleton("SaoBridge")
		var raw: String = plugin.call("getSession")
		var parsed = JSON.parse_string(raw)
		if typeof(parsed) == TYPE_DICTIONARY:
			session = parsed
	if session.is_empty():
		session = {
			"name": "Darkrotto", "cls": "KNIGHT", "level": 12, "maxHp": 340, "maxMp": 120,
			"atk": 64, "def": 26, "area": "PLAINS", "gfx": 1, "lang": "id", "locked": [],
		}
	lang = str(session.get("lang", "id"))

func t(s: String) -> String:
	if lang == "en" and EN.has(s):
		return EN[s]
	return s

func report_event(d: Dictionary) -> void:
	if plugin:
		plugin.call("reportKill", JSON.stringify(d))

func report_visit(city: String) -> void:
	if plugin:
		plugin.call("reportKill", JSON.stringify({"visit": city}))

func report_kill(d: Dictionary) -> void:
	if plugin:
		plugin.call("reportKill", JSON.stringify(d))

## Keluar dari dunia 3D. goto = area/kota tujuan di launcher ("" = kembali ke tempat semula).
func exit_world(goto: String = "") -> void:
	if plugin:
		plugin.call("exitWorld", JSON.stringify({"goto": goto}))
	else:
		get_tree().quit()

func vibrate(ms: int) -> void:
	if plugin and not smoke:
		plugin.call("vibrate", ms)
