extends Node
## Jembatan ke SAO Launcher (plugin Android "SaoBridge").
## Di luar Android (uji headless di CI) memakai sesi contoh.
const Snd = preload("res://scripts/sound.gd")

var plugin: Object = null
var session: Dictionary = {}
var smoke := false
var bake := false
var _preview_test := false   # --preview: uji mode pratinjau di CI
var _creator_test := false            # --bake: render potret 3D kelas untuk layar akun launcher lalu keluar
var lang := "id"
## Status dunia 3D yang disimpan launcher per karakter (penginapan, villa, barang titipan).
var state: Dictionary = {}
## Isi tas (barang/material): id -> {"name", "n"}
var bag: Dictionary = {}
var names: Dictionary = {}

const EN := {
	"%d peserta, sistem gugur sampai final. Juara memegang gelar:": "%d entrants, knockout up to the final. The champion holds the title:",
	"1 perlengkapan langka": "1 rare piece of gear",
	"10 pemain tiap guild, lama paling banyak 12 menit.": "10 players per guild, 12 minutes at most.",
	"16 besar": "Round of 16",
	"32 besar": "Round of 32",
	"64 besar": "Round of 64",
	"Acak": "Random",
	"Atas": "Top",
	"BERTAHAN": "GUARD",
	"Bawah": "Bottom",
	"Biaya": "Fee",
	"Bila waktu habis, sisa HP terbanyak yang menang.": "When time runs out, the most HP left wins.",
	"Class lawan": "Opponent class",
	"DAFTAR": "ENTER",
	"Dua guild, tiga jalur, satu inti markas untuk dihancurkan.": "Two guilds, three lanes, one base core to destroy.",
	"Duel 1 lawan 1": "Duel 1 vs 1",
	"Empat lawan empat. Tim yang masih berdiri menang.": "Four against four. The last team standing wins.",
	"Final": "Final",
	"Finalis": "Finalist",
	"Garis samar di tanah = batas tembak menara.": "The faint line on the ground is the tower's range.",
	"Gelar tampil di atas namamu selama 1 hari": "The title shows above your name for 1 day",
	"Gelar tampil di atas namamu selama 31 hari": "The title shows above your name for 31 days",
	"Gelarmu sekarang": "Your current title",
	"HP pulih di lingkaran markas. Bangkit lagi setelah menunggu.": "HP refills in the base circle. You rise again after a wait.",
	"Hadiah duel hari ini sudah habis (5 kali)": "No duel rewards left today (5 per day)",
	"Hadiah duel hari ini: %d dari 5": "Duel rewards today: %d of 5",
	"Hasil turnamenmu": "Your tournament results",
	"Hasilmu": "Your result",
	"Inti Markas": "Base Core",
	"Jalurmu": "Your lane",
	"Juara": "Champion",
	"Juara Agung Nusantara": "Grand Champion of Nusantara",
	"Juara Harian Colosseum": "Colosseum Daily Champion",
	"KALAH": "DEFEAT",
	"KEBAL": "IMMUNE",
	"Kalah tidak mengurangi EXP, Gold, atau barang.": "Losing costs no EXP, Gold or items.",
	"Kalau kamu tumbang, tim melanjutkan tanpa kamu.": "If you fall, your team fights on without you.",
	"Kamu": "You",
	"Kamu terdaftar sebagai satu dari %d peserta": "You are one of %d entrants",
	"Kekuatan lawan": "Opponent strength",
	"Laskar": "Band of",
	"Lawan": "Foe",
	"Lawan dan peserta lain adalah NPC sampai server online tersedia.": "Opponents and other entrants are NPCs until an online server exists.",
	"Lebih kuat": "Stronger",
	"Lebih lemah": "Weaker",
	"Lolos ke %s": "Through to the %s",
	"MASUK ARENA": "ENTER ARENA",
	"MENANG": "VICTORY",
	"MENARA HANCUR": "TOWER DOWN",
	"MULAI 4 LAWAN 4": "START 4 VS 4",
	"MULAI DUEL": "START DUEL",
	"MULAI PERANG": "START WAR",
	"MULAI!": "FIGHT!",
	"Masuk bersama prajurit kecil: mereka ditembak lebih dulu.": "Enter with your soldiers: towers shoot them first.",
	"Medan Perang Guild": "Guild Battlefield",
	"Menara": "Tower",
	"Menara dihancurkan dari luar ke dalam.": "Towers fall from the outside in.",
	"Menara kita runtuh!": "We lost a tower!",
	"Menara musuh runtuh!": "An enemy tower has fallen!",
	"Meninggalkan arena dihitung kalah": "Leaving the arena counts as a loss",
	"Mimpi buruk": "Nightmare",
	"Perang Guild 10 lawan 10": "Guild War 10 vs 10",
	"Perempat final": "Quarterfinal",
	"Petarung bantuan": "Stand-in fighter",
	"Potion tidak bisa dipakai. HP dan MP penuh saat mulai.": "No potions. HP and MP are full at the start.",
	"Prajurit": "Soldier",
	"Satu jalur bersih membuka inti markas.": "One cleared lane opens the base core.",
	"Satu lawan satu di pasir arena, paling lama 3 menit.": "One on one in the arena, 3 minutes at most.",
	"Satu pendaftaran per bulan": "One entry per month",
	"Satu pendaftaran per hari": "One entry per day",
	"Semifinal": "Semifinal",
	"Setara": "Equal",
	"Teman party": "Party member",
	"Teman yang kamu sewa di Kedai Petualang ikut bertanding.": "Allies you hired at the tavern fight with you.",
	"Tengah": "Middle",
	"Terhenti di %s": "Knocked out: %s",
	"Tidak ada yang hilang. Coba lagi.": "Nothing lost. Try again.",
	"Tidak bisa dipakai selama pertandingan": "Not available during a match",
	"Tim %s melawan %s": "%s's team against %s",
	"Tim 4 lawan 4": "Team 4 vs 4",
	"Timmu": "Your team",
	"Timmu masih bertarung": "Your team is still fighting",
	"Tinggalkan Medan": "Leave the field",
	"Turnamen Bulanan": "Monthly Tournament",
	"Turnamen Harian": "Daily Tournament",
	"dipilihkan Colosseum": "picked by the Colosseum",
	"lawanmu": "your opponent",
	"PAPARAN SUNDA": "SUNDA SHELF",
	"Skill ini butuh %s. Pasang senjata khasmu.": "This skill needs the %s. Equip your signature weapon.",
	"%s terpasang: semua skill aktif": "%s equipped: all skills active",
	"Terkunci: pasang %s dulu": "Locked: equip the %s first",
	"WAKTU DIPUTAR": "TIME REWOUND",
	"Ksatria Naga Perak": "Silver Dragon Knight",
	"Pedang Putih": "White Blade",
	"Pemburu Rimba": "Forest Hunter",
	"Raja Kegelapan": "Dark King",
	"Pembawa Cahaya": "Lightbringer",
	"Paladin Bersayap": "Winged Paladin",
	"Pelindung Nemesis": "Nemesis Protector",
	"Pendekar Utara": "Northern Blade",
	"Bayangan Malam": "Night Shade",
	"Biarawati Malam": "Night Nun",
	"Ksatria Api Hitam": "Black Flame Knight",
	"Kunoichi Merah": "Crimson Kunoichi",
	"Valkyrie Merah": "Scarlet Valkyrie",
	"Penyihir Senja": "Twilight Witch",
	"FRAGMENT AINCRAD": "AINCRAD FRAGMENTS",
	"KE QUEST": "TO QUEST",
	"TERKUNCI": "LOCKED",
	"DIMILIKI": "OWNED",
	"SEGERA HADIR": "COMING SOON",
	"Selesaikan quest utama tiap lantai sampai boss lantainya kalah untuk mendapat Fragment.": "Finish the main quests of a floor, up to its floor boss, to receive its Fragment.",
	"Terikat pada karaktermu: tidak bisa dijual, dibuang, atau diberikan ke pemain lain.": "Bound to your character: cannot be sold, discarded or given to other players.",
	"Ketuk labirin untuk melihat 10 rekor tercepat tiap kesulitan. Hasil asli, dicatat otomatis saat final boss kalah.": "Tap a labyrinth to see the 10 fastest runs per difficulty. Real results, recorded when the final boss falls.",
	"EVENT DUNIA · Retakan Dimensi": "WORLD EVENT · Dimension Rifts",
	"Berganti dalam": "Changes in",
	"Lokasi": "Location",
	"Mati: turun 1 level": "Death: lose 1 level",
	"DITAKLUKKAN": "CONQUERED",
	"PERGI": "GO",
	"Retakan Dimensi": "Dimension Rift",
	"Retakan ditaklukkan": "Rift conquered",
	"RETAKAN DITAKLUKKAN": "RIFT CONQUERED",
	"Penjaga Segel": "Seal Guardian",
	"Kalahkan": "Defeat",
	"Kalahkan 3 Penjaga Segel, lalu boss dunia muncul: %s.": "Defeat the 3 Seal Guardians, then the world boss appears: %s.",
	"PERINGATAN: mati di dalam dan kembali ke titik simpan membuat levelmu TURUN 1.": "WARNING: dying inside and returning to the save point costs you 1 LEVEL.",
	"Retakan dimensi hanya bisa dimasuki mulai LV %d.": "Dimension rifts can only be entered from LV %d.",
	"Masuk ke retakan": "Enter the rift",
	"Levelmu %d di bawah retakan ini": "You are %d levels below this rift",
	"Sisa waktu": "Time left",
	"Retakan dimensi terbuka di area ini": "A dimension rift is open in this area",
	"RETAKAN DIMENSI TERBUKA": "DIMENSION RIFTS OPEN",
	"Tiga retakan baru terbuka. Lihat menu EVENT": "Three new rifts have opened. See the EVENT menu",
	"SEGEL PECAH": "SEAL BROKEN",
	"Boss dunia muncul!": "The world boss appears!",
	"Dimensi yang terbuka hanya satu hari.": "A dimension that stays open for one day.",
	"LEVEL TURUN": "LEVEL LOST",
	"TURUN 1 LEVEL": "LOSE 1 LEVEL",
	"Kamu tumbang di dalam retakan dimensi. Revive Scroll kehilangan 10% EXP, Gold 30%, kembali ke titik simpan membuat levelmu turun satu.": "You have fallen inside a dimension rift. A Revive Scroll costs 10% EXP, Gold 30%, and returning to the save point costs you one level.",
	"Celeng Raja Taruma": "Boar King of Taruma",
	"Danyang Beringin Tua": "Old Banyan Spirit",
	"Kobold Pengembara Dimensi": "Kobold Dimension Wanderer",
	"Banteng Awan Petir": "Thundercloud Bull",
	"Ratu Jaring Kelam": "Queen of the Dark Web",
	"Taurus Tanpa Raja": "Kingless Taurus",
	"Arca Bulan Retak": "Broken Moon Statue",
	"Ular Samudra Kelana": "Wandering Sea Serpent",
	"Panglima Sahagin": "Sahagin Warlord",
	"Buto Ijo Raksasa": "Giant Buto Ijo",
	"Garuda Angin Puyuh": "Whirlwind Garuda",
	"Ratu Banaspati": "Queen of Banaspati",
	"Raksasa Magma": "Magma Giant",
	"Dwarapala Gerbang Langit": "Dwarapala of the Sky Gate",
	"Garuda Kencana": "Golden Garuda",
	"Bayangan Sang Kala": "Shadow of Kala",
	"Lembah yang Hilang": "The Lost Valley",
	"Serpihan Swarnadwipa": "Shard of Swarnadwipa",
	"Padang Tanpa Langit": "Skyless Plains",
	"Tanah Cermin Terbalik": "Inverted Mirror Land",
	"Alas Purwa Kedua": "The Second Alas Purwa",
	"Pecahan Kahyangan": "Fragment of Kahyangan",
	"Rawa Ingatan": "Marsh of Memories",
	"Bukit Seribu Gema": "Hills of a Thousand Echoes",
	"Musik": "Music",
	"Efek suara": "Sound effects",
	"Suara karakter": "Character voices",
	"Pelan": "Low",
	"Keras": "Loud",
	"Poin Tempa": "Forge Points",
	"Perkuat senjata dan zirah sampai +10": "Strengthen weapons and armour up to +10",
	"Lebur": "Melt",
	"Ubah perlengkapan menjadi Poin Tempa": "Turn gear into Forge Points",
	"Tempa": "Forge",
	"Buat perlengkapan dari bahan": "Make gear from materials",
	"Masak": "Cooking",
	"Makanan dengan efek lama, bisa dijual": "Meals with long effects, can be sold",
	"Toko Pribadi": "Private Shop",
	"Duduk, pajang barang, tunggu pembeli": "Sit, put goods on display, wait for buyers",
	"ketuk untuk memajang": "tap to display",
	"LEBUR": "MELT",
	"TEMPA": "FORGE",
	"TOKOKU": "MY SHOP",
	"BUAT": "MAKE",
	"KOSONGKAN": "CLEAR",
	"Keahlian tempa": "Smithing skill",
	"Keahlian masak": "Cooking skill",
	"Belum ada perlengkapan yang bisa di-enhance": "No gear that can be enhanced yet",
	"Tidak ada perlengkapan untuk dilebur\nYang sedang dipakai tidak ditampilkan": "No gear to melt\nGear you are wearing is not shown",
	"Etalase masih kosong\nPilih barang dari tasmu, atur harga, lalu tekan PAJANG": "Nothing on display\nPick an item from your bag, set the price, then tap DISPLAY",
	"per buah": "each",
	"Terbuka di keahlian LV %d": "Unlocks at skill LV %d",
	"Laku wajar": "Sells normally",
	"Lama lakunya": "Sells slowly",
	"Terlalu mahal": "Too expensive",
	"Pilih perlengkapan di kiri": "Pick gear on the left",
	"Sudah mencapai tingkat tertinggi": "Highest level reached",
	"Jumlah batu": "Stones",
	"Peluang berhasil": "Chance of success",
	"Gagal: hanya biaya yang hilang, level tetap": "Failure: only the cost is lost, the level stays",
	"Gagal: turun 1 tingkat. Opal menjaga level tetap": "Failure: drops 1 level. Opal keeps the level",
	"Ketuk perlengkapan yang mau dilebur\nPoin Tempa dipakai untuk enhance\nYang sudah di-enhance mengembalikan 70% poinnya": "Tap the gear you want to melt\nForge Points pay for enhancing\nEnhanced gear returns 70% of its points",
	"%d perlengkapan dipilih": "%d gear selected",
	"Termasuk %d perlengkapan yang sudah di-enhance": "Includes %d enhanced gear",
	"Pilih resep di kiri": "Pick a recipe on the left",
	"Masakan": "Meal",
	"Batu enhance": "Enhancing stone",
	"Kualitas hasil acak, membaik dengan keahlian": "Quality is random and improves with skill",
	"Peluang satu porsi ekstra": "Chance of an extra portion",
	"Butuh keahlian LV %d": "Needs skill LV %d",
	"ETALASE": "DISPLAY",
	"Total penjualan": "Total sales",
	"TUTUP TOKO": "CLOSE SHOP",
	"BUKA TOKO": "OPEN SHOP",
	"Pajang barang, lalu tekan BUKA TOKO. Pengunjung datang selama kamu duduk.": "Put goods on display, then tap OPEN SHOP. Visitors come while you sit.",
	"Berdiri atau pindah area menutup toko; barang tetap tersimpan di etalase. Pembeli masih NPC sampai mode online tersedia.": "Standing up or leaving the area closes the shop; goods stay on display. Buyers are NPCs until online mode exists.",
	"TARIK KE TAS": "BACK TO BAG",
	"Barang ini terikat dan tidak bisa dijual": "This item is bound and cannot be sold",
	"Harga per buah": "Price each",
	"PAJANG": "DISPLAY",
	"Lebur %d perlengkapan menjadi %s Poin Tempa?": "Melt %d gear into %s Forge Points?",
	"Perlengkapan yang dilebur tidak bisa dikembalikan.": "Melted gear cannot be returned.",
	"Duduk dulu di kota atau zona aman untuk membuka toko": "Sit down in a city or safe zone to open a shop",
	"Toko dibuka. Pengunjung akan datang selama kamu duduk": "Shop opened. Visitors will come while you sit",
	"Toko ditutup. Barang tetap tersimpan di etalase": "Shop closed. Your goods stay on display",
	"Semua barang terjual": "Everything is sold",
	"Hmm, lain kali saja": "Hmm, maybe next time",
	"Harganya lumayan juga": "Quite a price",
	"Cuma lihat-lihat dulu": "Just looking around",
	"Aku pikir-pikir dulu ya": "Let me think about it",
	"Aku ambil ini!": "I'll take this!",
	"Wah, ini yang kucari!": "Oh, just what I was looking for!",
	"Harganya cocok, aku beli": "Good price, I'll buy it",
	"Batal": "Cancel",
	"Hentakan Bumi": "Earth Slam",
	"Lompatan Maut": "Death Leap",
	"Terjangan": "Charge",
	"Tebasan Lebar": "Wide Cleave",
	"Pusaran Maut": "Death Spin",
	"Rentetan Peluru": "Barrage",
	"Hujan Bencana": "Rain of Ruin",
	"Gelombang Kejut": "Shockwave",
	"Bumi Merekah": "Earth Rift",
	"Semburan": "Breath",
	"Amukan Terakhir": "Last Rampage",
	"Raungan Raja Kobold": "Kobold King's Roar",
	"Kapak Kiamat": "Doomsday Axe",
	"Akar Dunia": "World Root",
	"Pasang Agung": "Great Tide",
	"Letusan Tambora": "Eruption of Tambora",
	"Penelan Waktu": "Devourer of Time",
	"SKILL GAGAL": "INTERRUPTED",
	"hadiah": "rewards",
	"Belum ada rekor": "No record yet",
	"Lihat Hall of Fame": "Open the Hall of Fame",
	"Penakluk pertama: %s": "First conqueror: %s",
	"Labirin ini belum pernah ditaklukkan. Jadilah yang pertama!": "This labyrinth has never been conquered. Be the first!",
	"Waktu dihitung sejak masuk sampai final boss kalah. Pilih tingkat kesulitan.": "The clock runs from the entrance until the final boss falls. Choose a difficulty.",
	"PENAKLUKAN PERTAMA": "FIRST CONQUEST",
	"REKOR BARU": "NEW RECORD",
	"%s menjadi penakluk pertama %s!": "%s is the first to conquer %s!",
	"Rekor baru %s: %s": "New record %s: %s",
	"rekor": "record",
	"EXP utuh": "No EXP lost",
	"Kamu tumbang. Revive Scroll menjaga EXP tetap utuh, Gold memotong penalti menjadi setengah, kembali ke titik simpan kena penalti penuh. Level tidak akan turun.": "You have fallen. A Revive Scroll keeps all your EXP, Gold halves the penalty, and returning to the save point costs the full penalty. You never lose a level.",
	"HALL OF FAME": "HALL OF FAME",
	"DUNIA": "WORLD",
	"LABIRIN": "LABYRINTH",
	"PENAKLUK PERTAMA": "FIRST CONQUEROR",
	"Belum ditaklukkan": "Not conquered",
	"HALL": "HALL",
	"Atasan": "Top", "Bawahan dan terusan": "Bottom and dresses", "Warna atasan dan jubah": "Top and cape colour", "Warna bawahan": "Bottom colour",
	"KEKUATAN": "POWER", "Dasar": "Base", "+ perlengkapan": "+ gear", "STATUS BARANG": "ITEM STATS", "slot ini masih kosong": "this slot is empty", "dibanding": "compared with", "JIKA DIPAKAI": "IF EQUIPPED", "Level belum cukup": "Level too low",
	"TITIPKAN": "STORE",
	"Barang ini tidak laku dijual": "This item cannot be sold",
	"Kurang %s": "%s short",
	"SEDANG DIPAKAI": "EQUIPPED",
	"Pelindung Bahu": "Pauldrons",
	"Anting": "Earrings",
	"Cincin": "Ring",
	"Cincin 2": "Ring 2",
	"Sayap": "Wings",
	"Jubah Punggung": "Cape",
	"Topi": "Hat",
	"Tudung": "Hood",
	"Bandana": "Bandana",
	"Tiara": "Tiara",
	"Baju Kulit": "Leather Armor",
	"Selempang Bahu": "Mantle",
	"Gauntlet": "Gauntlets",
	"Tabung Panah": "Quiver",
	"Sayap terbuka di God Tier": "Wings unlock at God Tier",
	"CARA NAIK KE": "HOW TO REACH",
	"Pilih cabang job": "Choose a job branch",
	"Ujian 1: latihan berburu": "Trial 1: hunting practice",
	"Ujian 2: kalahkan penjaga ujian": "Trial 2: defeat the trial guardian",
	"Semua dilakukan di %s, %s. Setelah itu pilih Naik kelas di sana.": "Do it all at %s, %s. Then choose Advance there.",
	"ANTAR KE": "TAKE ME TO",
	"terbuka": "open",
	"Portal keluar": "Exit portal",
	"Pintu Ruang Boss": "Boss Room Door",
	"Kunci Boss": "Boss Key",
	"Pintu ini terkunci rapat. Dibutuhkan 2 Kunci Boss. Kedua mini boss di labirin ini masing-masing memegang satu.": "This door is sealed. It takes 2 Boss Keys. Each of the two mini bosses in this labyrinth carries one.",
	"Gunakan 2 Kunci Boss untuk membuka pintu ini? Final boss menunggu di dalam.": "Use 2 Boss Keys to open this door? The final boss waits inside.",
	"Gunakan 2 Kunci Boss": "Use 2 Boss Keys",
	"Belum siap": "Not ready yet",
	"Kembali": "Back",
	"Pintu Ruang Boss terbuka": "The Boss Room is open",
	"Bersiaplah melawan final boss": "Get ready for the final boss",
	"Pintu Ruang Boss sudah bisa dibuka": "The Boss Room door can be opened now",
	"Masih ada satu mini boss pemegang kunci": "One more mini boss carries a key",
	"disimpan ketua party": "kept by the party leader",
	"Labirin ditaklukkan": "Labyrinth cleared",
	"Portal keluar terbuka di ruang boss": "The exit portal is open in the boss room",
	"Penjaga Labirin": "Labyrinth Guard",
	"Sentinel Kobold": "Kobold Sentinel",
	"Penyihir Kobold": "Kobold Mage",
	"Ruang Boss": "Boss Room",
	"Monster tersisa": "Monsters left",
	"Pedang besar dipegang dua tangan: tangan kiri kosong": "A greatsword needs both hands: the left hand is empty",
	"Pedang ganda khusus Swordsman": "Dual swords are for Swordsmen only",
	"Pasang pedang satu tangan di tangan kanan dulu": "Put a one-handed sword in the right hand first",
	"Pedang ini sudah dipegang tangan kanan": "This sword is already in the right hand",
	"Tangan kiri dikosongkan": "Left hand emptied",
	"Pakai senjata satu tangan untuk membuka slot ini.": "Use a one-handed weapon to unlock this slot.",
	"%d perlengkapan diganti": "%d items changed",
	"%d poin statistik disimpan": "%d stat points saved",
	"%d poin statistik belum dibagi · buka STATUS": "%d stat points left to assign · open STATUS",
	"Perlengkapanmu sudah yang terbaik": "Your gear is already the best you own",
	"Semua poin statistik dikembalikan": "All stat points returned",
	"NAIK LEVEL!": "LEVEL UP!",
	"Kekuatan": "Strength",
	"Kelincahan": "Agility",
	"Vitalitas": "Vitality",
	"Kecerdasan": "Intelligence",
	"Ketangkasan": "Dexterity",
	"Keberuntungan": "Luck",
	"ATK +2 tiap poin": "ATK +2 per point",
	"Menghindar, lari, DEF": "Dodge, run speed, DEF",
	"HP +10 dan DEF +1": "HP +10 and DEF +1",
	"MP +6, serangan sihir +%d": "MP +6, magic attack +%d",
	"Kritikal dan ATK +1": "Critical and ATK +1",
	"Peluang drop": "Drop chance",
	"Kritikal": "Critical",
	"Menghindar": "Dodge",
	"Kecepatan lari": "Run speed",
	"Kembalikan semua poin? Biaya %s Gold": "Return all points? Costs %s Gold",
	"Poin tersisa": "Points left",
	"SARAN": "SUGGEST",
	"SIMPAN POIN": "SAVE POINTS",
	"RESET POIN": "RESET POINTS",
	"PERBANDINGAN": "COMPARE",
	"DIPILIH": "SELECTED",
	"STATUS KARAKTER": "CHARACTER STATUS",
	"Butuh LV %d": "Needs LV %d",
	"Daftar Menu": "Menu",
	"Mau pesan apa? Satu makanan dan satu minuman bisa aktif bersamaan.": "What would you like? One meal and one drink can be active together.",
	"Gold kamu: %s": "Your Gold: %s",
	"Minuman": "Drink",
	"HP penuh": "HP full",
	"MP penuh": "MP full",
	"%d menit": "%d min",
	"Nasi Liwet": "Liwet Rice",
	"Rawon Daging": "Beef Rawon",
	"Ikan Bakar": "Grilled Fish",
	"Rendang": "Rendang",
	"Pisang Goreng": "Fried Banana",
	"Lemper Ayam": "Chicken Lemper",
	"Teh Melati": "Jasmine Tea",
	"Wedang Jahe": "Ginger Tea",
	"Kopi Tubruk": "Tubruk Coffee",
	"Es Dawet": "Iced Dawet",
	"Jamu Kunyit": "Turmeric Jamu",
	"Kamar Penginapan": "Inn Room",
	"Penginapan · Lantai 2": "Inn · 2nd Floor",
	"Bar Kecil": "Small Bar",
	"%d dtk": "%d s",
	"%d jam": "%d h",
	"%d jam %d mnt": "%d h %d min",
	"%d jenis dipilih": "%d selected",
	"%d mnt": "%d min",
	"%d tawaran": "%d bids",
	"AMBIL SEMUA": "TAKE ALL",
	"Awal %s G · beli langsung %s G · %d jam": "Start %s G · buyout %s G · %d h",
	"BATALKAN LELANG": "CANCEL AUCTION",
	"BELI": "BUY",
	"BELI KEMBALI": "BUY BACK",
	"BELI LANGSUNG": "BUY NOW",
	"BELI LANGSUNG: bayar harga penuh, barang langsung jadi milikmu.": "BUY NOW: pay the full price and the item is yours at once.",
	"Barang ini terikat dan tidak bisa dilelang.": "This item is bound and cannot be auctioned.",
	"Beli %s?": "Buy %s?",
	"Beli langsung": "Buyout",
	"Belum ada penawar": "No bids yet",
	"Biaya pasang %s G tidak kembali": "The %s G listing fee is not refunded",
	"Cocok untukku": "Fits me",
	"Di luar kota: ongkos kurir %d%%": "Outside a city: %d%% courier fee",
	"Di tas: %d": "In bag: %d",
	"Dibanding yang dipakai": "Compared to equipped",
	"Dimiliki": "Owned",
	"Harga awal": "Starting price",
	"Harga pasar ± %s G  ·  biaya pasang %s G  ·  potongan laku %d%%": "Market ± %s G  ·  listing fee %s G  ·  sales cut %d%%",
	"Jual %d jenis barang?": "Sell %d selected items?",
	"Jual %s?": "Sell %s?",
	"Jual barang lewat menu DAGANG atau pedagang kota": "Sell items in the TRADE menu or at a city merchant",
	"KAMU TERTINGGI": "YOU LEAD",
	"KURANG": "NOT ENOUGH",
	"Kamu tertinggi": "You lead",
	"Karakter ini sudah punya barang yang sama": "This character already owns the same item",
	"Khusus": "Only for",
	"LELANG PENUH": "LISTINGS FULL",
	"LELANGKU: jual barangmu sendiri, potongan %d%% dari harga laku.": "MY SALES: sell your own items, %d%% cut of the final price.",
	"LV kurang": "Level too low",
	"Lama lelang": "Duration",
	"Lelang %s?": "Auction %s?",
	"MAKS": "MAX",
	"NAIKKAN BATAS": "RAISE LIMIT",
	"Naikkan batas Gold menjadi %s G?": "Raise the Gold limit to %s G?",
	"PASANG LELANG": "LIST ITEM",
	"PERLUAS +%d slot": "EXPAND +%d slots",
	"Paling banyak %s G": "At most %s G",
	"Penjual dan penawar lain masih NPC sampai mode online tersedia.": "Other sellers and bidders are NPCs until online mode exists.",
	"Perluas gudang +%d slot?": "Expand the warehouse by %d slots?",
	"Pilih cepat": "Quick select",
	"Pilih lelang di kiri untuk melihat rinciannya": "Pick an auction on the left to see its details",
	"Punya %d": "You have %d",
	"SETOR": "DEPOSIT",
	"SUDAH PUNYA": "OWNED",
	"Setor Gold ke gudang": "Deposit Gold into the warehouse",
	"Simpanan Gold": "Gold vault",
	"Slot barang": "Item slots",
	"Slot ini masih kosong": "This slot is empty",
	"Sudah ada penawar, tunggu sampai berakhir": "There is a bid already, wait until it ends",
	"Sudah tingkat tertinggi": "Highest level reached",
	"TARIK": "WITHDRAW",
	"TASMU": "YOUR BAG",
	"TAWAR": "BID",
	"TAWAR: pasang harga. Bila tersalip, Gold kembali ke HASIL.": "BID: name a price. If you are outbid, the Gold returns to RESULTS.",
	"Tarik Gold dari gudang": "Withdraw Gold from the warehouse",
	"Tawaranmu (paling sedikit %s G)": "Your bid (at least %s G)",
	"Tawaranmu": "Your bid",
	"Termasuk %d barang Epic ke atas atau ber-enhance": "Includes %d items of Epic or better, or enhanced",
	"Tersalip": "Outbid",
	"sisa": "ends in",
	"terikat": "bound",
	"Alkemis": "Alchemist",
	"Saudagar": "Merchant",
	"BALAI LELANG": "AUCTION HOUSE",
	"Balai Lelang": "Auction House",
	"Barang yang akan dijual · ketuk untuk membatalkan": "Items to sell · tap to remove",
	"Barang yang baru dijual bisa dibeli kembali dengan harga yang sama": "Items you just sold can be bought back at the same price",
	"Beli barang langka, jual hasil buruan": "Buy rare goods, sell your haul",
	"Beli dan jual perlengkapan": "Buy and sell equipment",
	"Beli dan jual ramuan": "Buy and sell potions",
	"Beli praktis dari mana saja, langsung masuk tas": "Buy from anywhere, straight into your bag",
	"Belum ada barang dipilih\nKetuk barang di tasmu untuk menambahkannya": "Nothing selected yet\nTap items in your bag to add them",
	"Belum ada barang yang dijual": "Nothing sold yet",
	"Belum ada hasil\nGold penjualan dan barang yang dimenangkan muncul di sini": "No results yet\nSales Gold and won items appear here",
	"Belum ada lelang\nPilih barang dari tasmu, atur harga, lalu tekan PASANG LELANG": "No auctions yet\nPick an item from your bag, set the price, then tap LIST ITEM",
	"Belum ada tawaran\nBuka JELAJAH, pilih barang, lalu tekan TAWAR": "No bids yet\nOpen BROWSE, pick an item, then tap BID",
	"Berakhir dalam": "Ends in",
	"Cepat laku": "Sells fast",
	"Harga wajar": "Fair price",
	"Sulit laku": "Hard to sell",
	"Dagang": "Trade",
	"Dipakai bersama semua karakter di akunmu": "Shared by all characters on your account",
	"Gold dan barang yang menunggu diambil": "Gold and items waiting to be taken",
	"Gudang Kota": "City Warehouse",
	"Gudang masih kosong\nPilih barang dari tasmu lalu tekan TITIPKAN": "The warehouse is empty\nPick items from your bag, then tap STORE",
	"HASIL": "RESULTS",
	"Harga lebih tinggi, menunggu pembeli": "Better prices, waiting for a buyer",
	"Harga pasar": "Market price",
	"Harga saat ini": "Current price",
	"JELAJAH": "BROWSE",
	"Jumlah tawaran": "Number of bids",
	"Ketuk barang di gudang untuk mengambil, atau barang di tas untuk menyimpan": "Tap a warehouse item to take it, or a bag item to store it",
	"Ketuk barang untuk membeli atau menjual": "Tap an item to buy or sell it",
	"Kosongkan": "Clear",
	"LELANGKU": "MY SALES",
	"Lelang milikmu": "Your auctions",
	"Lelang yang kamu tawar. Gold kembali otomatis bila tersalip.": "Auctions you bid on. Gold returns automatically when you are outbid.",
	"Paket": "Bundles",
	"Penjual": "Seller",
	"Pilih barang dari tasmu untuk dilelang": "Pick an item from your bag to auction it",
	"Pilih barang dari tasmu, lalu jual langsung atau lelang": "Pick items from your bag, then sell now or auction them",
	"Pilih barang yang ingin dibeli": "Pick an item to buy",
	"Pilih barang yang ingin dibeli kembali": "Pick an item to buy back",
	"Pilih lelang untuk menawar atau membeli langsung": "Pick an auction to bid or buy now",
	"Ramuan": "Potions",
	"STOK TOKO": "SHOP STOCK",
	"TAWARANKU": "MY BIDS",
	"Tidak ada barang di kategori ini": "No items in this category",
	"Tukar Diamond": "Exchange Diamond",
	"ketuk untuk melelang": "tap to auction",
	"ketuk untuk menjual": "tap to sell",
	"ketuk untuk menyimpan": "tap to store",
	"(atau kota mana pun)": "(or any city)",
	"Lapor ke %s": "Report to %s",
	"Lapor ke": "Report to",
	"Pelataran Teleport": "Teleport Court",
	"Kamu akan login dan bangkit di sini": "You will log in and revive here",
	"Titik simpan: %s · HP & MP penuh": "Save point: %s · HP & MP full",
	"Besalen Roda Gigi": "Gear Forge",
	"Penginapan Dua Belas": "Twelve O'Clock Inn",
	"Kedai Besar · Wedang Jam": "Grand Tavern · Clock Brew",
	"Penginapan Jarum Panjang": "Long Hand Inn",
	"Kedai Kecil · Kopi Detik": "Small Tavern · Second Coffee",
	"Keraton Ramalan · Quest Utama": "Palace of Prophecy · Main Quest",
	"Gelanggang": "Arena",
	"Candi Tabib": "Healer's Temple",
	"Mamenang adalah nama lain Kediri dalam sastra Jawa. Di sinilah Raja Jayabaya dipercaya muksa, lenyap bersama raganya, setelah menuliskan ramalannya.": "Mamenang is another name for Kediri in Javanese literature. King Jayabaya is believed to have passed into moksha here, vanishing body and soul, after writing his prophecies.",
	"Prasasti Hantang (1135 M) memuat semboyan \"Panjalu Jayati\", Kediri menang. Raja Jayabaya memberi hak istimewa kepada desa ini karena setia selama perang.": "The Hantang inscription (1135 CE) carries the motto \"Panjalu Jayati\", Kediri is victorious. King Jayabaya granted this village privileges for its loyalty during the war.",
	"Prasasti Jaring (1181 M) dari Raja Gandra adalah yang pertama mencatat pejabat bernama hewan, seperti Gajah dan Kebo, juga gelar Senapati Sarwajala, panglima laut.": "King Gandra's Jaring inscription (1181 CE) is the first to record officials with animal names, such as Gajah (elephant) and Kebo (buffalo), and the title Senapati Sarwajala, commander of the seas.",
	"Kota Daha": "Daha City",
	"Padang Bayang": "Shadow Plains",
	"Hutan Roda Gigi": "Gearwood",
	"Telaga Kamandanu": "Lake Kamandanu",
	"Gurun Waktu": "Desert of Time",
	"Pustaka Ramalan": "Library of Prophecy",
	"Menara Candrasengkala": "Candrasengkala Towers",
	"Labirin Roda Waktu": "Labyrinth of the Time Wheel",
	"Desa Mamenang": "Mamenang Village",
	"Desa Hantang": "Hantang Village",
	"Desa Jaring": "Jaring Village",
	"Lingkar Jam": "Dial Ring",
	"Batu Penunjuk": "Gnomon Stone",
	"Panggung Kelir": "Shadow Stage",
	"Akar Berputar": "Turning Roots",
	"Poros Tua": "Old Axle",
	"Sarang Tembaga": "Copper Nest",
	"Tepi Telaga": "Lakeside",
	"Taman Teratai": "Lotus Garden",
	"Undakan Semadi": "Meditation Steps",
	"Bukit Pasir Emas": "Golden Dunes",
	"Kaca Pecah": "Broken Glass",
	"Leher Jam": "Hourglass Neck",
	"Rak Luar": "Outer Shelves",
	"Lorong Naskah": "Manuscript Alley",
	"Ruang Baca Raja": "King's Reading Room",
	"Halaman Lonceng": "Bell Court",
	"Jembatan Jarum": "Clock Hand Bridge",
	"Puncak Bandul": "Pendulum Peak",
	"Lorong Detik": "Hall of Seconds",
	"Lorong Menit": "Hall of Minutes",
	"Lorong Abad": "Hall of Centuries",
	"Penjaga Bayang": "Shadow Warden",
	"Golem Tengah Hari": "Noonday Golem",
	"Dalang Tanpa Wajah": "Faceless Puppet Master",
	"Buto Penebang": "Feller Ogre",
	"Garuda Karat": "Rusted Garuda",
	"Senapati Kelir": "Screen General",
	"Kitab Air Suci": "Holy Water Tome",
	"Garuda Telaga": "Lake Garuda",
	"Penjaga Tirta": "Tirta Guardian",
	"Raja Pasir": "Sand King",
	"Garuda Gurun": "Dune Garuda",
	"Buto Gurun": "Dune Ogre",
	"Candrakala, Patih Pasir Waktu": "Candrakala, Regent of the Time Sands",
	"Jilid Terlarang": "Forbidden Volume",
	"Juru Tulis Bisu": "Mute Scribe",
	"Ramalan Ketujuh": "Seventh Prophecy",
	"Lonceng Berjalan": "Walking Bell",
	"Buto Pengungkit": "Lever Ogre",
	"Garuda Penjaga Menara": "Tower Garuda",
	"Kalamakara, Mahapatih Jam": "Kalamakara, Clock Regent",
	"Penjaga Detik": "Warden of Seconds",
	"Penjaga Menit": "Warden of Minutes",
	"Penjaga Abad": "Warden of Centuries",
	"Batara Kala, Penelan Waktu": "Batara Kala, Devourer of Time",
	"Prajurit Wayang": "Wayang Soldier",
	"Garuda Tembaga": "Copper Garuda",
	"Kitab Lontar": "Lontar Tome",
	"Golem Jam Pasir": "Hourglass Golem",
	"Buto Roda": "Gear Ogre",
	"Padang rumput dengan jam matahari raksasa. Bayangannya bergerak mundur, dan Tangga Aincrad dari Floor 5 berakhir di sini.": "Grassland with a giant sundial. Its shadow moves backwards, and the Aincrad Stairs from Floor 5 end here.",
	"Hutan jati yang tumbuh menembus mesin tua. Roda gigi raksasa masih berputar di antara akar.": "A teak forest that has grown through old machines. Giant gears still turn among the roots.",
	"Telaga suci tempat Raja Jayabaya bersemadi. Airnya memantulkan hari yang belum terjadi.": "The sacred lake where King Jayabaya meditated. Its water reflects days that have not happened yet.",
	"Gurun dari pasir jam yang tumpah. Jam pasir raksasa berdiri miring dan kota lama terkubur di bawahnya.": "A desert of spilled hourglass sand. A giant hourglass leans over an old city buried below.",
	"Perpustakaan lontar yang runtuh. Kitab ramalan Jayabaya terbang keluar dari rak dan memburu pembacanya.": "A ruined lontar library. Jayabaya's books of prophecy fly off the shelves and hunt their readers.",
	"Dataran tinggi berisi menara jam. Loncengnya berdentang tiap kali seseorang di Aincrad naik tingkat.": "A highland of clock towers. The bells toll whenever someone in Aincrad gains a level.",
	"Lorong di dalam jam semesta. Batara Kala menunggu di balik pintu besar, menelan detik demi detik.": "Corridors inside the clock of the universe. Batara Kala waits behind the great door, swallowing second after second.",
	"Kota waktu Raja Jayabaya, 3 desa, 6 area open world, dan Labirin Roda Waktu.": "King Jayabaya's city of time, 3 villages, 6 open-world areas and the Labyrinth of the Time Wheel.",
	"Kota kanal bergondola, 3 kampung, 6 area open world, dan Labirin Pasang.": "A canal city with gondolas, 3 villages, 6 open-world areas and the Tidal Labyrinth.",
	"Kerajaan yang terkubur abu, 3 desa, 6 area open world, dan Labirin Kenangan.": "A kingdom buried in ash, 3 villages, 6 open-world areas and the Labyrinth of Memories.",
	"Prasasti": "Inscription",
	"BACA": "READ",
	"Desa · Zona aman": "Village · Safe zone",
	"Penginapan Desa": "Village Inn",
	"Warung Kelontong": "General Store",
	"Bengkel Pandai Besi": "Blacksmith",
	"Warung Kopi": "Coffee Stall",
	"Kandang Kuda": "Horse Stable",
	"Balai Desa": "Village Hall",
	"Desa Poh Pitu": "Poh Pitu Village",
	"Desa Watugaluh": "Watugaluh Village",
	"Desa Tamwlang": "Tamwlang Village",
	"Desa Canggu": "Canggu Village",
	"Desa Simping": "Simping Village",
	"Desa Kudadu": "Kudadu Village",
	"Kampung Minanga": "Minanga Village",
	"Kampung Kota Kapur": "Kota Kapur Village",
	"Kampung Muara Jambi": "Muara Jambi Village",
	"Desa Pekat": "Pekat Village",
	"Desa Sanggar": "Sanggar Village",
	"Desa Dompu": "Dompu Village",
	"Poh Pitu pernah menjadi letak keraton Medang. Prasasti Mantyasih (907 M) dari Raja Balitung menyebut raja-raja terdahulu \"di Medang, di Poh Pitu\".": "Poh Pitu was once a seat of the Medang court. King Balitung's Mantyasih inscription (907 CE) names earlier kings \"at Medang, at Poh Pitu\".",
	"Watugaluh berarti batu permata. Di sinilah Mpu Sindok mendirikan ibu kota Medang di tepi Brantas setelah pindah dari Jawa Tengah ke Jawa Timur pada abad ke-10.": "Watugaluh means gemstone rock. Here Mpu Sindok founded the capital of Medang on the Brantas river after moving from Central to East Java in the 10th century.",
	"Tamwlang disebut dalam Prasasti Turyan (929 M) sebagai keraton pertama Mpu Sindok di Jawa Timur, sebelum pindah ke Watugaluh.": "Tamwlang appears in the Turyan inscription (929 CE) as Mpu Sindok's first court in East Java, before he moved to Watugaluh.",
	"Canggu adalah pelabuhan sungai Majapahit di Brantas. Pedagang dari jauh turun dari perahu di sini lalu berjalan kaki ke Wilwatikta.": "Canggu was Majapahit's river port on the Brantas. Traders from far away left their boats here and walked on to Wilwatikta.",
	"Candi Simping adalah tempat pendharmaan Raden Wijaya, pendiri Majapahit. Ia dipuja di sini dalam wujud Harihara, gabungan Wisnu dan Siwa.": "Simping temple is the memorial shrine of Raden Wijaya, founder of Majapahit. He was honoured here as Harihara, Vishnu and Shiva in one.",
	"Kepala desa Kudadu menyembunyikan Raden Wijaya yang dikejar pasukan Kediri. Setelah menjadi raja, ia membalas budi: Prasasti Kudadu (1294 M) menjadikan desa ini tanah bebas pajak.": "The headman of Kudadu hid Raden Wijaya from the army of Kediri. Once king, he repaid the debt: the Kudadu inscription (1294 CE) made this village tax-free land.",
	"Prasasti Kedukan Bukit (683 M) mencatat Dapunta Hyang berangkat dari Minanga membawa dua puluh ribu tentara. Perjalanan itu berakhir dengan berdirinya Sriwijaya.": "The Kedukan Bukit inscription (683 CE) records Dapunta Hyang leaving Minanga with twenty thousand soldiers. That journey ended with the founding of Srivijaya.",
	"Prasasti Kota Kapur (686 M) ditemukan di Pulau Bangka. Isinya kutukan Sriwijaya bagi siapa pun yang memberontak, dan berita keberangkatan pasukan ke Bhumi Jawa.": "The Kota Kapur inscription (686 CE) was found on Bangka island. It holds Srivijaya's curse on any rebel and tells of an expedition leaving for the land of Java.",
	"Muara Jambi di tepi Batanghari adalah salah satu kompleks candi bata terluas di Asia Tenggara. Dahulu ini pusat pendidikan Buddha tempat para biksu belajar.": "Muara Jambi on the Batanghari is one of the largest brick temple complexes in Southeast Asia. It was once a centre of Buddhist learning where monks studied.",
	"Pekat adalah kerajaan kecil di lereng barat Tambora. Letusan April 1815 melenyapkannya bersama kerajaan Tambora dalam semalam.": "Pekat was a small kingdom on the western slope of Tambora. The eruption of April 1815 wiped it out overnight, together with the kingdom of Tambora.",
	"Raja Sanggar selamat dari letusan Tambora. Kesaksiannya tentang tiga tiang api yang bersatu di puncak gunung menjadi catatan mata yang paling dikenal.": "The Raja of Sanggar survived the Tambora eruption. His account of three columns of flame joining above the peak is the best-known eyewitness record.",
	"Dompu disebut dalam Sumpah Palapa Gajah Mada. Tanah ini terkenal dengan kudanya, dan menampung banyak pengungsi setelah Tambora meletus.": "Dompu is named in Gajah Mada's Palapa Oath. The land is famous for its horses and took in many refugees after Tambora erupted.",
	"REHAT": "REST",
	"Komodo Bara": "Ember Komodo",
	"Arwah Abu": "Ash Spirit",
	"Raksasa Lava": "Lava Giant",
	"Malvegar, Raja Abu": "Malvegar, King of Ash",
	"Padang Abu": "Ash Fields",
	"Dataran abu kelabu di kaki gunung. Atap rumah tersembul dari timbunan, Tangga Aincrad dari Floor 4 berakhir di sini.": "Grey ash plains at the foot of the volcano. Roofs stick out of the drifts, and the Aincrad Stairs from Floor 4 end here.",
	"Bukit Abu": "Ash Hill",
	"Atap Terpendam": "Sunken Roofs",
	"Ladang Arang": "Charcoal Field",
	"Komodo Penjaga Desa": "Village Guard Komodo",
	"Arwah Prajurit": "Soldier Spirit",
	"Moncong Arang": "Charsnout",
	"Kawah Belerang": "Sulfur Crater",
	"Danau asam biru kehijauan di tengah tambang belerang. Uap kuning mengepul dari celah batu.": "A turquoise acid lake inside a sulfur mine, with yellow steam rising from the cracks.",
	"Tepi Danau Asam": "Acid Lakeside",
	"Tambang Belerang": "Sulfur Mine",
	"Cerobong Asap": "Smoke Vents",
	"Banaspati Kuning": "Yellow Banaspati",
	"Komodo Belerang": "Sulfur Komodo",
	"Raksasa Belerang": "Brimstone Giant",
	"Desa Terkubur": "Buried Village",
	"Desa yang tertimbun letusan dan baru tergali separuh. Penghuninya masih menjaga rumah mereka.": "A village buried by the eruption and only half dug out. Its people still guard their homes.",
	"Gang Terpendam": "Buried Alley",
	"Balai Runtuh": "Fallen Hall",
	"Makam Kampung": "Village Graves",
	"Juru Kunci Makam": "Grave Keeper",
	"Arca Terkubur": "Buried Statue",
	"Banaspati Sumur": "Well Banaspati",
	"Sungai Lahar": "Lahar River",
	"Aliran lahar membelah tiang-tiang basal hitam. Panasnya membuat udara bergetar.": "Lava splits the black basalt columns, and the air shimmers with heat.",
	"Tepi Lahar": "Lahar Bank",
	"Batu Apung": "Pumice Flats",
	"Tiang Basal": "Basalt Columns",
	"Mulut Kawah": "Cratermouth",
	"Lidah Api": "Flametongue",
	"Komodo Obsidian": "Obsidian Komodo",
	"Agnirana, Raksasa Lahar": "Agnirana, Lahar Giant",
	"Candi Seribu Arca": "Temple of a Thousand Statues",
	"Ratusan candi kecil mengelilingi candi induk. Arca penjaganya hidup kembali oleh abu.": "Hundreds of small temples surround the main one. The ash has brought its guardian statues to life.",
	"Halaman Luar": "Outer Court",
	"Taman Arca": "Statue Garden",
	"Pelataran Agung": "Great Court",
	"Dwarapala Kiri": "Left Dwarapala",
	"Pendeta Abu": "Ash Priest",
	"Dwarapala Kanan": "Right Dwarapala",
	"Kaldera Tambora": "Tambora Caldera",
	"Bibir kaldera yang masih menyala. Pasukan Raja Abu berkemah di atas kawah.": "The rim of a caldera that still glows. The Ash King's army camps above the crater.",
	"Bibir Kawah": "Crater Rim",
	"Kolam Api": "Fire Pool",
	"Takhta Letusan": "Eruption Throne",
	"Naga Kawah": "Crater Dragon",
	"Panglima Letusan": "Eruption Commander",
	"Arwah Panglima": "Warlord Spirit",
	"Rangga Wesi, Senapati Kaldera": "Rangga Wesi, Caldera General",
	"Labirin Kenangan": "Labyrinth of Memories",
	"Lorong candi yang menyimpan ingatan kerajaan. Malvegar menunggu di balik pintu besar.": "Temple corridors that hold the kingdom's memories. Malvegar waits behind the great door.",
	"Penjaga Kenangan": "Memory Guardian",
	"Tangis Tambora": "Tears of Tambora",
	"Komodo Purba": "Primal Komodo",
	"Kota Tambora": "Tambora City",
	"Kepiting Karang": "Reef Crab",
	"Ubur-ubur Arus": "Current Jellyfish",
	"Kura-kura Karang": "Reef Turtle",
	"Prajurit Sahagin": "Sahagin Warrior",
	"Ular Laut": "Sea Serpent",
	"Thalassa, Ratu Pasang": "Thalassa, Queen of Tides",
	"Karang Dangkal": "Shallow Reef",
	"Pantai karang dangkal berair biru kehijauan, pohon kelapa, dan Tangga Aincrad dari Floor 3.": "A shallow turquoise reef beach with palms and the Aincrad Stairs from Floor 3.",
	"Pantai Koral": "Coral Beach",
	"Laguna Biru": "Blue Lagoon",
	"Gua Kerang": "Shell Cave",
	"Kepiting Raja Koral": "Coral King Crab",
	"Ubur-ubur Biru": "Blue Jellyfish",
	"Cangkang Besi": "Ironshell",
	"Laguna Teratai": "Lotus Lagoon",
	"Laguna tenang penuh teratai raksasa, rumpun bambu, dan kuil air di atas panggung batu.": "A calm lagoon of giant lotus, bamboo groves and a water shrine on a stone platform.",
	"Kolam Teratai": "Lotus Pond",
	"Tepian Bambu": "Bamboo Bank",
	"Kuil Air": "Water Shrine",
	"Penari Laguna": "Lagoon Dancer",
	"Kura-kura Teratai": "Lotus Turtle",
	"Pendeta Sahagin": "Sahagin Priest",
	"Hutan Bakau": "Mangrove Forest",
	"Hutan bakau berakar tunjang, air payau gelap, dan kunang-kunang di antara kabut pasang.": "Mangroves on stilt roots, dark brackish water and fireflies in the tidal mist.",
	"Akar Tunjang": "Stilt Roots",
	"Lumpur Pasang": "Tidal Mud",
	"Sarang Ular": "Serpent Nest",
	"Penombak Bakau": "Mangrove Spearman",
	"Capit Lumpur": "Mudclaw",
	"Ular Akar Bakau": "Mangrove Root Serpent",
	"Teluk Kapal Karam": "Shipwreck Bay",
	"Teluk berkabut tempat puluhan kapal karam. Harta mereka dijaga perompak sahagin.": "A misty bay of wrecked ships whose treasure is guarded by sahagin corsairs.",
	"Pantai Bangkai": "Wreck Beach",
	"Palka Tenggelam": "Sunken Hold",
	"Haluan Emas": "Golden Prow",
	"Perompak Sisik": "Scale Corsair",
	"Ubur-ubur Palka": "Hold Jellyfish",
	"Juru Meriam Sahagin": "Sahagin Cannoneer",
	"Kapten Dagan": "Captain Dagan",
	"Lembah Mutiara": "Pearl Valley",
	"Dasar laut yang mengering: kerang raksasa bermutiara, menara koral, dan hutan rumput laut.": "A dried seabed of giant pearl clams, coral towers and kelp forests.",
	"Dasar Kering": "Dry Seabed",
	"Taman Koral": "Coral Garden",
	"Istana Kerang": "Shell Palace",
	"Penjaga Mutiara": "Pearl Guardian",
	"Kepiting Mutiara": "Pearl Crab",
	"Kura-kura Purba": "Ancient Turtle",
	"Tebing Badai": "Storm Cliffs",
	"Tebing hitam disambar petir tanpa henti. Hujan deras, menara penangkal petir, dan ombak di kejauhan.": "Black cliffs struck by endless lightning, with heavy rain and tall lightning towers.",
	"Lereng Hujan": "Rain Slope",
	"Menara Petir": "Lightning Tower",
	"Puncak Guntur": "Thunder Peak",
	"Ular Petir": "Lightning Serpent",
	"Ubur-ubur Badai": "Storm Jellyfish",
	"Ular Karang Hitam": "Black Reef Serpent",
	"Raijura, Naga Badai": "Raijura, Storm Dragon",
	"Labirin Pasang": "Tidal Labyrinth",
	"Labirin karang biru yang bergema suara ombak. Thalassa menunggu di balik pintu besar.": "A blue coral maze echoing with waves. Thalassa waits behind the great door.",
	"Penjaga Pasang": "Tide Guard",
	"Penyihir Pasang": "Tide Mage",
	"Ular Palung": "Abyssal Serpent",
	"Kota Sriwijaya": "Sriwijaya City",
	# Floor 2-3
	"Nepenthes Raksasa": "Giant Nepenthes",
	"Roh Hutan": "Forest Wisp",
	"Laba-laba Tebing": "Cliff Spider",
	"Gargoyle Batu": "Stone Gargoyle",
	"Peri Gelap": "Dark Elf",
	"Golem Kristal": "Crystal Golem",
	"Nerius, Raja Treant": "Nerius, the Treant King",
	"Padang hijau berangin dengan kincir tua dan kolam jernih.": "Windy green plains with an old windmill and a clear pond.",
	"Danau luas sebening cermin, dermaga kayu dan rawa bakau.": "A vast mirror-clear lake, a wooden pier and mangrove marshes.",
	"Bukit berbatu kemerahan, rel tambang dan gua bijih tembaga.": "Reddish rocky hills, mine rails and copper ore caves.",
	"Pilar runtuh, kristal liar ungu dan kuil peradaban lama.": "Fallen pillars, wild purple crystals and a temple of an old civilization.",
	"Hutan lebat yang berbisik, dengan Pohon Tua raksasa di tengahnya.": "A dense whispering forest with a giant Elder Tree at its heart.",
	"Tebing kuning penuh sarang tawon raksasa dan aliran madu.": "Yellow cliffs full of giant hornet nests and honey streams.",
	"Dataran tinggi kobold: kemah, api unggun dan tebing salju di utara.": "Kobold highlands: tents, bonfires and snowy cliffs to the north.",
	"Labirin batu. Kobold Overlord menunggu di balik pintu besar.": "A stone maze. The Kobold Overlord waits behind the great door.",
	"Padang ilalang emas berangin, peternakan tua dan Tangga Aincrad dari Floor 1.": "Windy golden grassland, an old ranch and the Aincrad Stairway from Floor 1.",
	"Bukit meja merah menjulang, debu berputar dan sisik kadal berkilat di bawah matahari.": "Towering red table hills, swirling dust and lizard scales glinting in the sun.",
	"Ngarai berangin: lengkung batu raksasa, dasar sungai kering dan jembatan tali.": "Windy canyon: giant stone arches, a dry riverbed and a rope bridge.",
	"Rawa gelap berkabut, titian kayu lapuk, pohon mati dan kunang-kunang.": "Dark misty marsh, rotting boardwalks, dead trees and fireflies.",
	"Lembah ladang gandum, kincir angin dan desa Taran yang diduduki pasukan taurus.": "Valley of wheat fields, windmills and Taran village, occupied by the taurus army.",
	"Jurang batu ungu penuh kristal raksasa yang berdenyut cahaya, dijaga benteng taurus.": "A purple stone gorge full of giant pulsing crystals, guarded by a taurus fortress.",
	"Labirin batu merah bergema derap kaki. Asterion menunggu di balik pintu besar.": "A red stone labyrinth echoing with hoofbeats. Asterion waits behind the great door.",
	"Pohon setinggi menara menutup langit, berkas cahaya menembus kanopi dan Tangga Aincrad dari Floor 2.": "Tower-tall trees cover the sky, light beams pierce the canopy, and the Aincrad Stairs rise from Floor 2.",
	"Tebing bertingkat, air terjun raksasa bergemuruh, pelangi di kabut percikan.": "Terraced cliffs, roaring giant waterfalls, rainbows in the spray.",
	"Padang perak berkabut di bawah bulan abadi, lingkaran batu kuno dan bunga malam bercahaya.": "A misty silver moor under an eternal moon, ancient stone circles and glowing night flowers.",
	"Puncak salju berangin, pilar es berkilau dan reruntuhan menara penyihir es.": "Windy snow peaks, glittering ice pillars and the ruins of an ice mage's tower.",
	"Lembah remang penuh jaring raksasa, jamur bercahaya biru dan kepompong menggantung.": "A dim valley full of giant webs, blue glowing mushrooms and hanging cocoons.",
	"Hutan ungu abadi, lentera peri gelap dan benteng bayangan di balik kabut.": "An eternal purple forest, dark elf lanterns and a shadow keep beyond the mist.",
	"Labirin batu berlumut dililit akar raksasa. Nerius menunggu di balik pintu besar.": "A mossy stone labyrinth wrapped in giant roots. Nerius waits behind the great door.",
	"Zona aman · kota": "Safe zone · city",
	"4 kota, 8 area open world, dan Labirin Kobold.": "4 cities, 8 open-world areas and the Kobold Labyrinth.",
	"Kota Medang, 3 desa, 6 area open world, dan Labirin Taurus.": "The city of Medang, 3 villages, 6 open-world areas and the Taurus Labyrinth.",
	"Wilwatikta, 3 desa, 6 area open world, dan Labirin Akar.": "Wilwatikta, 3 villages, 6 open-world areas and the Root Labyrinth.",
	"Padang Rumput": "Grassland",
	"Tepi Kolam": "Pond Shore",
	"Bukit Angin": "Windy Hill",
	"Pantai Cermin": "Mirror Beach",
	"Rawa Bakau": "Mangrove Marsh",
	"Tebing Tawon": "Hornet Cliff",
	"Lereng Tembaga": "Copper Slope",
	"Celah Serigala": "Wolf Gap",
	"Tambang Dalam": "Deep Mine",
	"Halaman Pilar": "Pillar Court",
	"Makam Sunyi": "Silent Tomb",
	"Kuil Runtuh": "Fallen Temple",
	"Rimba Serigala": "Wolf Thicket",
	"Hutan Treant": "Treant Grove",
	"Lembah Babi Besi": "Ironboar Valley",
	"Padang Madu": "Honey Meadow",
	"Gua Lilin": "Wax Cave",
	"Takhta Ratu": "Queen's Throne",
	"Kamp Kobold": "Kobold Camp",
	"Kandang Serigala": "Wolf Kennel",
	"Tebing Salju": "Snow Cliffs",
	"Lorong Luar": "Outer Halls",
	"Lorong Tengah": "Middle Halls",
	"Ruang Penjaga": "Guard Chamber",
	"Padang Ilalang": "Reed Grassland",
	"Kolam Ternak": "Cattle Pond",
	"Bukit Tanduk": "Horn Hill",
	"Banteng Gemuruh": "Rumbling Bull",
	"Katak Raja Kolam": "Pond King Toad",
	"Tanduk Baja": "Steelhorn",
	"Kaki Tebing": "Cliff Foot",
	"Padang Batu Merah": "Red Stone Flats",
	"Puncak Meja": "Table Summit",
	"Kadal Batu Purba": "Ancient Stone Lizard",
	"Kalajengking Merah": "Crimson Scorpion",
	"Penguasa Puncak": "Summit Lord",
	"Gargantua, Kadal Mesa": "Gargantua, the Mesa Lizard",
	"Pasir Berbisik": "Whispering Sands",
	"Jalur Prajurit": "Warrior Trail",
	"Dasar Ngarai": "Canyon Floor",
	"Kalajengking Pasir": "Sand Scorpion",
	"Komandan Taurus": "Taurus Commander",
	"Ratu Kalajengking": "Scorpion Queen",
	"Tepi Rawa": "Marsh Edge",
	"Bakau Mati": "Dead Mangroves",
	"Jantung Kabut": "Heart of the Mist",
	"Katak Racun": "Venom Toad",
	"Kadal Lumpur": "Mud Lizard",
	"Hantu Kabut": "Mist Phantom",
	"Ladang Taran": "Taran Fields",
	"Desa Runtuh": "Ruined Village",
	"Kamp Taurus": "Taurus Camp",
	"Banteng Hitam": "Black Bull",
	"Kepala Rampok Taurus": "Taurus Raider Chief",
	"Jenderal Taurus": "Taurus General",
	"Celah Kristal": "Crystal Rift",
	"Benteng Tanduk": "Horn Fortress",
	"Gua Permata": "Gem Cave",
	"Kalajengking Kristal": "Crystal Scorpion",
	"Penjaga Benteng Taurus": "Taurus Fort Warden",
	"Basilisk Permata": "Gem Basilisk",
	"Nerakhan, Basilisk Kristal": "Nerakhan, the Crystal Basilisk",
	"Penjaga Gerbang Taurus": "Taurus Gatekeeper",
	"Taurus Berzirah": "Armored Taurus",
	"Dukun Taurus": "Taurus Shaman",
	"Asterion, Raja Taurus": "Asterion, the Taurus King",
	"Akar Raksasa": "Giant Roots",
	"Hutan Bercahaya": "Glowing Forest",
	"Mahkota Rimba": "Grove Crown",
	"Nepenthes Ratu": "Queen Nepenthes",
	"Roh Lentera Tua": "Old Lantern Spirit",
	"Penjaga Pohon Menara": "Tower Tree Warden",
	"Kolam Bawah": "Lower Pool",
	"Teras Tebing": "Cliff Terrace",
	"Puncak Air Terjun": "Waterfall Top",
	"Pemburu Kolam": "Pool Hunter",
	"Ratu Jaring Tebing": "Cliff Web Queen",
	"Gargoyle Penjaga Air": "Water Warden Gargoyle",
	"Padang Kabut": "Mist Moor",
	"Lingkaran Batu": "Stone Circle",
	"Bukit Purnama": "Full Moon Hill",
	"Roh Kabut Perak": "Silver Mist Spirit",
	"Pemanah Bulan Sabit": "Crescent Archer",
	"Penenun Kabut": "Mist Weaver",
	"Selenaria, Roh Bulan": "Selenaria, the Moon Spirit",
	"Lereng Salju": "Snow Slope",
	"Gua Es": "Ice Cave",
	"Menara Es Runtuh": "Fallen Ice Tower",
	"Gargoyle Es": "Ice Gargoyle",
	"Golem Gletser": "Glacier Golem",
	"Jantung Kristal": "Crystal Heart",
	"Lorong Jaring": "Web Corridor",
	"Kebun Jamur": "Mushroom Garden",
	"Sarang Induk": "Brood Nest",
	"Laba-laba Sutra Hitam": "Black Silk Spider",
	"Nepenthes Jamur Busuk": "Rotcap Nepenthes",
	"Ratu Sarang Laba-laba": "Spider Brood Queen",
	"Tepi Hutan Ungu": "Purple Wood Edge",
	"Pos Penjaga": "Guard Post",
	"Benteng Bayangan": "Shadow Keep",
	"Ksatria Bayangan": "Shadow Knight",
	"Pemanah Senyap": "Silent Archer",
	"Golem Penjaga Gerbang": "Gate Golem",
	"Komandan Kalvorn": "Commander Kalvorn",
	"Penjaga Akar": "Root Warden",
	"Druid Peri Gelap": "Dark Elf Druid",
	"Golem Lumut Purba": "Ancient Moss Golem",
	"Istana Medang · Quest Utama": "Medang Palace · Main Quest",
	"Kandang Banteng": "Bull Stable",
	"Penginapan Mesa": "Mesa Inn",
	"Penginapan Angin Gurun": "Desert Wind Inn",
	"Kedai Petualang · Tanduk Merah": "Adventurer's Tavern · Red Horn",
	"Bar Kecil · Kendi Tanah": "Small Bar · Clay Jug",
	"Istana Kerajaan · Quest Utama": "Royal Castle · Main Quest",
	"Bank Aincrad": "Bank of Aincrad",
	"Kuil Cahaya": "Temple of Light",
	"Dermaga Kapal Udara": "Airship Dock",
	"Penginapan Mahkota": "Crown Inn",
	"Penginapan Bintang Arcane": "Arcane Star Inn",
	"Bar Besar · Naga Langit": "Grand Bar · Sky Dragon",
	"Bar Kecil · Cawan Perak": "Small Bar · Silver Chalice",
	"FASE": "PHASE",
	"Kelompok": "Group",
	"KELOMPOK": "GROUP",
	"SLOT": "SLOT",
	"dipanggil": "summoned",
	"KEMBALIKAN KE TAS": "RETURN TO BAG",
	"PANGGIL": "SUMMON",
	"Tawon Baja": "Steel Hornet",
	"Slime Madu": "Honey Slime",
	"Alpha Serigala": "Alpha Wolf",
	"Bronzefang, Raja Tambang": "Bronzefang, King of the Mine",
	"Raja Babi Hutan": "Boar King",
	"Serigala Hantu": "Ghost Wolf",
	"Kapten Kobold": "Kobold Captain",
	"Penjaga Tebing": "Cliff Guardian",
	"Mandor Kobold": "Kobold Foreman",
	"Ratu Lumpur": "Mud Queen",
	"Treant Lumut": "Mossy Treant",
	"Slime Kristal": "Crystal Slime",
	"Penambang Gila": "Mad Miner",
	"Babi Taring Besi": "Irontusk Boar",
	"Slime Raksasa": "Giant Slime",
	"Treant Berbisik": "Whispering Treant",
	"Eldroot, Treant Purba": "Eldroot, Ancient Treant",
	"Dukun Kobold": "Kobold Shaman",
	"Ratu Tawon": "Hornet Queen",
	"Golem Pilar": "Pillar Golem",
	"Pawang Serigala": "Wolf Tamer",
	"Serigala Padang": "Plains Wolf",
	"Serigala Tembaga": "Copper Wolf",
	"Layanan belum siap, coba lagi": "The service is not ready, try again",
	"Lantai ini belum tersedia di dunia 3D": "This floor is not available in the 3D world yet",
	"Tujuan tidak ditemukan di area ini": "The goal was not found in this area",
	"Belum ada quest. Cari NPC bertanda ! di kota.": "No quests yet. Look for NPCs marked ! in the city.",
	"Pemberi": "Giver",
	"Tujuan": "Goal",
	"Hadiah": "Reward",
	"LAPOR KE NPC": "REPORT TO NPC",
	"JALAN KE TUJUAN": "GO TO GOAL",
	"BATALKAN QUEST": "ABANDON QUEST",
	"Isi tombol HP": "HP button item",
	"Isi tombol MP": "MP button item",
	"Pilih barang untuk tombol cepat ini.": "Pick the item for this quick button.",
	"Tas kosong. Beli di Alkemis.": "Nothing in the bag. Buy some from the Alchemist.",
	"Potion · Ether · Elixir": "Potion · Ether · Elixir",
	"AMBIL": "TAKE",
	"PERIKSA": "INSPECT",
	"Herbal": "Herb",
	"Bijih Tembaga": "Copper Ore",
	"Tinggalkan Arena": "Leave the Arena",
	"Ketuk slot kosong di layar untuk memasang skill.": "Tap an empty slot on the screen to equip a skill.",
	"Skill diganti lewat jendela SKILL atau tahan tombol skill.": "Change skills in the SKILL window or hold a skill button.",
	"Pauldron": "Pauldrons",
	"Sarung Tangan": "Gloves",
	"Jubah": "Cape",
	"Perisai": "Shield",
	"TERBANG": "FLY",
	"MENDARAT": "LAND",
	"Mendarat…": "Landing…",
	"Tidak bisa terbang di sini": "Cannot fly here",
	"Tunggangan masih lelah": "The mount is still tired",
	"Tenaga habis · mendarat": "Out of stamina · landing",
	"Mendarat dulu untuk bertarung": "Land first to fight",
	"Kecepatan": "Speed",
	"Bisa terbang": "Can fly",
	"detik": "seconds",
	"Evolusi": "Evolution",
	"Siap berevolusi di Kandang kota": "Ready to evolve at the city Stable",
	"Evolusi berikutnya di": "Next evolution at",
	"Kandang kota": "city Stable",
	"Buff": "Buff",
	"Kalung": "Necklace", "Kalung Pet": "Collar",
	"Selesaikan misi utama Floor 7 di LV 200.": "Finish the Floor 7 main quests at LV 200.",
	"Bahu": "Shoulders", "Tangan": "Hands",
	"Jimat": "Charm",
	"SKILL PET · ketuk slot, lalu ketuk skill": "PET SKILLS · tap a slot, then tap a skill",
	"Slot kosong": "Empty slot",
	"Terbuka di pet": "Unlocks at pet",
	"Pilih perlengkapan pet · ketuk untuk pasang / lepas": "Choose pet gear · tap to equip / remove",
	"Belum punya. Beli perlengkapan pet di Kandang kota.": "None yet. Buy pet gear at the city Stable.",
	"Serangan": "Attack",
	"Area": "Area",
	"Pusing": "Stun",
	"Lambat": "Slow",
	"Pulih HP": "Restore HP",
	"Pulih MP": "Restore MP",
	"ATK naik": "ATK up",
	"DEF naik": "DEF up",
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
	"Kota Sunda Land": "Sunda Land",
	"Pelabuhan Hujung Galuh": "Hujung Galuh Harbor",
	"Benteng Tumapel": "Tumapel Fortress",
	"Desa Tarik": "Tarik Village",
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
	"Kastil Tumapel · Quest": "Tumapel Castle · Quest",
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
	"Pedagang Hujung Galuh membeli ikan segar dengan harga bagus.": "Hujung Galuh merchants pay well for fresh fish.",
	"Para elf Tarik menjaga Pohon Dunia sejak awal Aincrad.": "The elves of Tarik have guarded the World Tree since Aincrad began.",
	"♪ Lagu para pendekar yang menembus lantai demi lantai…": "♪ A song of the warriors who clear floor after floor…",
	"♪ Balada sang naga Tumapel dan ksatria pemberani…": "♪ The ballad of the Tumapel dragon and the brave knight…",
	"♪ Nyanyian ombak Hujung Galuh di bawah cahaya mercusuar…": "♪ A chant of Hujung Galuh's waves beneath the lighthouse glow…",
	"Selamat datang, petualang!": "Welcome, adventurer!", "Hati-hati di luar kota ya.": "Be careful outside the city.",
	"Mau teh? Hehe, bercanda.": "Want some tea? Hehe, just kidding.", "Aincrad indah hari ini.": "Aincrad looks lovely today.",
	"(peti kosong)": "(chest empty)",
	"(tas kosong)": "(bag empty)",
	"Ambil barang titipan": "Collect stored items",
	"Barang titipan di penginapan sudah melewati 7 hari dan hangus.": "Items left at the inn passed 7 days and were forfeited.",
	"Barang titipan dikembalikan ke tas.": "Stored items returned to your bag.",
	"Barangmu dititipkan di resepsionis (maks. 7 hari).": "Your items are kept at the front desk (max. 7 days).",
	"Checkout & bayar": "Check out & pay",
	"Checkout (kembalikan kunci)": "Check out (return key)",
	"Checkout dulu di sana.": "Check out there first.",
	"Checkout selesai. Terima kasih sudah menginap!": "Checked out. Thanks for staying!",
	"Gold tidak cukup": "Not enough Gold",
	"Kamar": "Room",
	"Kamar ada di lorong belakang. Peti penyimpanan di kamar gratis selama masa sewa.": "Rooms are along the back hall. The room chest is free during your stay.",
	"Kamu masih menginap di": "You are still staying at",
	"Kamu tidur nyenyak dan bangun segar. HP & MP penuh · Rested: EXP +10% (30 menit)": "You slept well and woke up refreshed. HP & MP full · Rested: EXP +10% (30 min)",
	"Kunci baru dibuat. Denda kunci hilang dibayar.": "A new key was made. Lost key fine paid.",
	"Kunci hilang": "Lost key",
	"Kunci kamar": "Room key",
	"Lantai 2 · Kamar 11-20": "Floor 2 · Rooms 11-20",
	"Maaf, semua kamar penuh hari ini.": "Sorry, all rooms are full today.",
	"Masa menginap sudah habis": "Your stay has ended",
	"Masa sewa habis. Bayar perpanjangan/checkout di resepsionis.": "Stay expired. Extend or check out at the front desk.",
	"Menginap diperpanjang": "Stay extended",
	"Minuman hangat: ATK +5% (10 menit), MP penuh · -120 Gold": "Warm drink: ATK +5% (10 min), MP full · -120 Gold",
	"Perpanjang 1 hari": "Extend 1 day",
	"Peti": "Chest",
	"Peti Penyimpanan · ketuk barang untuk memindahkan": "Storage Chest · tap an item to move it",
	"Peti terkunci · masa sewa kamar sudah habis.": "Chest locked · your room rental has ended.",
	"Pilih lama menginap": "Choose length of stay",
	"Selamat datang! Kamar kosong": "Welcome! Free rooms",
	"TUTUP": "CLOSE",
	"Tarif terlambat": "Late fee",
	"Tas": "Bag",
	"Terima kasih! Ini kunci kamar": "Thank you! Here is the key for room",
	"Terima kunci": "Take key",
	"Terkunci · kamar ini sedang ditempati tamu lain.": "Locked · another guest is staying in this room.",
	"Terkunci · pesan kamar dulu di resepsionis.": "Locked · book a room at the front desk first.",
	"Tutup": "Close",
	"denda": "fine",
	"gratis": "free",
	"hari": "d",
	"jam": "h",
	"lantai 1": "floor 1",
	"lantai 4": "floor 4",
	"lantai 5": "floor 5",
	"lantai 2": "floor 2",
	"menit": "min",
	"sisa waktu": "time left",
	"1 malam (8 jam)": "1 night (8 h)",
	"1 hari (24 jam)": "1 day (24 h)",
	"3 hari": "3 days",
	"Bar Besar · Embun Pagi": "Big Bar · Morning Dew",
	"Bar Besar · Jangkar Emas": "Big Bar · Golden Anchor",
	"Bar Besar · Kedai Naga Emas": "Big Bar · Golden Dragon Tavern",
	"Bar Besar · Palu Besi": "Big Bar · Iron Hammer",
	"Bar Kecil · Bara Api": "Small Bar · Embers",
	"Bar Kecil · Cangkir Kayu": "Small Bar · Wooden Cup",
	"Bar Kecil · Kunang": "Small Bar · Firefly",
	"Bar Kecil · Ombak": "Small Bar · The Wave",
	"Naik ke Lantai 2": "Go up to Floor 2",
	"Turun ke Lantai 1": "Go down to Floor 1",
	"Keluar Kamar": "Leave Room",
	"Pemilik Bar · Pesan Minuman": "Bar Owner · Order Drinks",
	"Resepsionis · Menginap": "Receptionist · Stay",
	"Penginapan Akar Tua": "Old Root Inn",
	"Penginapan Bara": "Ember Inn",
	"Penginapan Bulan Perak": "Silver Moon Inn",
	"Penginapan Camar": "Seagull Inn",
	"Penginapan Daun Perak": "Silver Leaf Inn",
	"Penginapan Fajar": "Dawn Inn",
	"Penginapan Mercusuar": "Lighthouse Inn",
	"Penginapan Tebing": "Cliff Inn",
	"Peti Penyimpanan": "Storage Chest",
	"Tidur di Ranjang": "Sleep in Bed",
	"TIDUR": "SLEEP",
	"PINGSAN": "STUNNED",
	"LAMBAT": "SLOWED",
	"RACUN": "POISONED",
	"STATUS": "STATUS",
	"TAS": "BAG",
	"PETA": "MAP",
	"PILIH BANYAK": "MULTI-SELECT", "Pilih cepat menurut kualitas": "Quick pick by quality", "Terpilih": "Selected", "BATAL PILIH": "CLEAR",
	"Menjual hanya bisa di kota": "Selling is only possible in a city", "JUAL YANG DIPILIH": "SELL SELECTED", "BUANG": "DISCARD", "JUAL": "SELL",
	"YA": "YES", "Jual": "Sell", "Buang": "Discard", "barang": "item(s)", "Tidak bisa dikembalikan.": "This cannot be undone.",
	"Termasuk Legendary ke atas atau ber-enhance": "Includes Legendary or better, or enhanced", "Perluas tas": "Expand the bag", "Kapasitas tas": "Bag capacity",
	"Kapasitas tas sudah maksimal": "The bag is already at its largest size", "Tas penuh": "Bag full", "Tas penuh! Ambil atau abaikan?": "Bag full! Take it or leave it?", "AMBIL ITEM": "TAKE", "ABAIKAN": "IGNORE", "ABAIKAN SEMUA": "IGNORE ALL", "YAKIN?": "SURE?", "Diabaikan": "Ignored",
	"Buang barang untuk mengambil": "Discard items to take", "Perlu kosongkan": "Slots to free", "BUANG & AMBIL": "DISCARD & TAKE", "Sudah punya, dijual": "Already owned, sold",
	"Terjual": "Sold", "Dibuang": "Discarded", "Sedang dipakai": "Currently equipped",
	"BADAN": "BUILD",
	"Bentuk badan": "Body type",
	"Tinggi badan": "Height",
	"Kumis & jenggot": "Moustache & beard",
	"Ukuran tulisan": "Text size",
	"Kecil": "Small",
	"Besar": "Large",
	"Sangat besar": "Extra large",
	"Mode AUTO aktif": "AUTO mode on",
	"Mode AUTO mati": "AUTO mode off",
	"AUTO: tidak ada monster di sekitar": "AUTO: no monsters nearby",
	"AUTO: tidak ada quest yang bisa dikerjakan di sini": "AUTO: no quest to do here",
	"Makanan": "Food",
	"Rested": "Rested",
	"Quest selesai": "Quest complete",
	"Selesai · lapor ke NPC": "Done · report to the NPC",
	"SKILL TERPASANG": "EQUIPPED SKILLS",
	"— kosong —": "— empty —",
	"Atur skill & stat di launcher: Status → Skill.": "Set skills & stats in the launcher: Status → Skill.",
	"PAKAI": "USE",
	"Potion habis": "Out of potions",
	"Slot kosong · pasang skill di Status → Skill": "Empty slot · equip a skill in Status → Skill",
	"Tidak ada target": "No target",
	"Kantor Villa": "Villa Office",
	"Masa sewa villa habis": "Villa rental has ended",
	"Kamu masih menyewa villa di kota lain. Checkout dulu di sana.": "You are still renting a villa in another city. Check out there first.",
	"Villa pribadi dengan kamar tidur, dapur, peti penyimpanan, dan taman.": "Private villa with bedroom, kitchen, storage chest and garden.",
	"Villa kosong": "Free villas",
	"Maaf, semua villa sudah dibooking hari ini. Coba lagi besok.": "Sorry, every villa is booked today. Try again tomorrow.",
	"7 hari": "7 days",
	"Terima kasih! Ini kunci": "Thank you! Here is the key for",
	"Villa ada di bukit di belakang kantor; naiki tangga ke teras villa. Nomor tertulis di depan pintu.": "The villas are on the hill behind the office; take the stairs up to the villa terraces. The number is above the door.",
	"Sewa villa diperpanjang": "Villa rental extended",
	"Checkout villa selesai. Terima kasih!": "Villa checkout done. Thank you!",
	"Barangmu dititipkan di kantor villa (maks. 7 hari).": "Your items are kept at the villa office (max. 7 days).",
	"Terkunci · villa ini disewa tamu lain.": "Locked · another guest rents this villa.",
	"Terkunci · sewa villa di Kantor Villa.": "Locked · rent a villa at the Villa Office.",
	"Masa sewa villa habis. Bayar di Kantor Villa.": "Villa rental expired. Pay at the Villa Office.",
	"Villa": "Villa",
	"Keluar Villa": "Leave Villa",
	"Berendam Air Hangat": "Warm Bath",
	"Dapur · Masak": "Kitchen · Cook",
	"Masakan rumahan: HP penuh, ATK +10% (30 menit)": "Home cooking: HP full, ATK +10% (30 min)",
	"Air hangat menyegarkan: MP penuh": "Refreshing warm water: MP full",
	"MASAK": "COOK",
	"MANDI": "BATHE",
	"QUEST": "QUEST",
	"PARTY": "PARTY",
	"GRAFIS": "GRAPHICS",
	"Sistem": "System",
	"Dunia": "World",
	"Tidak ada quest aktif": "No active quests",
	"Belum ada teman party · sewa di Kedai Petualang": "No party yet · hire at the Adventurers' Tavern",
	"Skill dasar job · makin kuat tiap naik job": "Basic job skill · grows stronger with each job rank",
	"Pasang skill job di launcher: Status → Skill.": "Equip job skills in the launcher: Status → Skill.",
	"SETELAN": "SETTINGS",
	"MALL": "MALL",
	"DAGANG": "TRADE",
	"SOSIAL": "SOCIAL",
	"EVENT": "EVENT",
	"UTAMA": "MAIN",
	"SAMPINGAN": "SIDE",
	"TERSEMBUNYI": "HIDDEN",
	"OBROLAN": "CHAT",
	"Target": "Target",
	"Otomatis": "Auto",
	"Manual": "Manual",
	"Jarak kamera": "Camera distance",
	"Dekat": "Near",
	"Sedang": "Medium",
	"Jauh": "Far",
	"Getar": "Vibration",
	"Nyala": "On",
	"Mati": "Off",
	"Target manual: ketuk monster untuk mengunci, atau tahan-geser tombol skill untuk membidik.": "Manual target: tap a monster to lock it, or hold and drag a skill button to aim.",
	"DAGANG · jual barang ke pedagang": "TRADE · sell items to the merchant",
	"Tidak ada barang yang bisa dijual.": "Nothing to sell.",
	"Harga jual": "Sell price",
	"JUAL 1": "SELL 1",
	"JUAL SEMUA": "SELL ALL",
	"Jumlah": "Amount",
	"Konsumsi": "Consumables",
	"Bahan": "Materials",
	"Perlengkapan": "Gear",
	"Semua": "All",
	"Jeda pakai 3 detik.": "3 s cooldown.",
	"SEMUA": "ALL",
	"EVENT · Hadiah Login Harian": "EVENT · Daily Login Rewards",
	"Hari": "Day",
	"KLAIM HADIAH": "CLAIM REWARD",
	"Sudah diklaim hari ini": "Already claimed today",
	"Hadiah hari": "Day reward",
	"Guild: —   ·   Teman: —": "Guild: —   ·   Friends: —",
	"Guild, teman & chat dunia butuh mode online (segera).": "Guild, friends & world chat need online mode (coming).",
	"Memulihkan 40% HP.": "Restores 40% HP.",
	"Memulihkan 50% MP.": "Restores 50% MP.",
	"Hemat 10%.": "Save 10%.",
	"Paket Petualang": "Adventurer Pack",
	"25 HP + 25 MP · hemat 20%.": "25 HP + 25 MP · save 20%.",
	"Target otomatis": "Auto target",
	"Target manual: ketuk monster atau bidik skill": "Manual target: tap a monster or aim skills",
	"Tidak ada target di titik bidik": "No target at the aim point",
	"Guru Kelas": "Class Master",
	"Pedagang · Jual Barang": "Merchant · Sell Items",
	"Pemandu Dunia": "World Guide",
	"Kandang · Tunggangan": "Stable · Mounts",
	"Penjaga · Colosseum": "Guard · Colosseum",
	"Master Swordsman · Garran": "Master Swordsman · Garran",
	"Master Cleric · Maera": "Master Cleric · Maera",
	"Master Assassin · Nyx": "Master Assassin · Nyx",
	"Pengembara Zarek": "Wanderer Zarek",
	"Pengembara": "Wanderer",
	"Master Archer · Lyrien": "Master Archer · Lyrien",
	"Master Mage · Selwyn": "Master Mage · Selwyn",
	"Master Knight · Helmar": "Master Knight · Helmar",
	"Data karakter diperbarui": "Character data updated",
	"KARAKTER": "CHARACTER",
	"geser untuk memutar": "drag to rotate",
	"Helm": "Helmet",
	"Zirah": "Armor",
	"Sepatu": "Boots",
	"Senjata": "Weapon",
	"Tangan Kiri": "Off-hand",
	"Aksesori": "Accessory",
	"Ketuk slot untuk ganti perlengkapan · tombol ◉/✕ di bawah model: tampilkan/sembunyikan tiap bagian.": "Tap a slot to change gear · ◉/✕ buttons under the model: show/hide each part.",
	"GANTI": "CHANGE",
	"LEPAS": "UNEQUIP",
	"KEMBALI": "BACK",
	"Belum punya perlengkapan untuk slot ini.": "No gear for this slot yet.",
	"DIPAKAI": "EQUIPPED",
	"TIDAK BISA": "CAN'T USE",
	"Slot": "Slot",
	"SKILL JOB & GULUNGAN · ketuk skill lalu ketuk slot untuk memasang; ketuk slot terisi untuk melepas.": "JOB SKILLS & SCROLLS · tap a skill then a slot to equip; tap a filled slot to remove.",
	"Gulungan": "Scroll",
	"Terbuka di Rank": "Unlocks at Rank",
	"Rekrut di Kedai Petualang": "Hire at the Adventurers' Tavern",
	"Ikut bertarung di dunia 2D & 3D": "Fights in the 2D & 3D world",
	"Disembunyikan": "Hidden",
	"Ditampilkan": "Shown",
	"Tidak bisa dipakai job/level ini": "Not usable for this job/level",
	"Dipakai": "Equipped",
	"PROVOKASI": "TAUNT",
	"tumbang · bangkit 20 dtk": "down · revives in 20 s",
	"Dilepas": "Removed",
	"Skill dilepas dari slot": "Skill removed from slot",
	"PETA AREA": "AREA MAP",
	"PETA DUNIA": "WORLD MAP",
	"Ketuk peta untuk berjalan ke titik itu": "Tap the map to walk there",
	"Ketuk area untuk berjalan ke sana lewat gerbang": "Tap an area to travel there through the gates",
	"terkunci": "locked",
	"KAMU": "YOU",
	"TUNGGANGAN & PET": "MOUNTS & PETS",
	"Tunggangan": "Mount",
	"Pet": "Pet",
	"Belum punya tunggangan · beli di Kandang kota": "No mount yet · buy one at a city stable",
	"Belum punya pet": "No pet yet",
	"AKTIF": "ACTIVE",
	"TURUN": "DISMOUNT",
	"NAIK": "RIDE",
	"SIMPAN PET": "DISMISS PET",
	"PANGGIL PET": "SUMMON PET",
	"TIM": "TEAM",
	"Party": "Party",
	"Guild": "Guild",
	"Ketua": "Leader",
	"Sewa teman party di Kedai Petualang · maks 3": "Hire party members at the Adventurers' Tavern · max 3",
	"Belum bergabung dengan guild": "Not in a guild yet",
	"Guild (buat, cari, undang, obrolan guild) hadir bersama mode online.": "Guilds (create, search, invite, guild chat) arrive with online mode.",
	"BUAT GUILD": "CREATE GUILD",
	"CARI GUILD": "FIND GUILD",
	"GUILD": "GUILD",
	"Party kosong": "Party empty",
	"Sewa teman di kedai kota": "Hire allies at a city tavern",
	"Guild hadir bersama mode online": "Guilds arrive with online mode",
	"Belum ada pesan": "No messages yet",
	"TUNGGANG": "RIDE",
	"Tidak bisa ke sana": "Can't go there",
	"Berjalan ke titik tujuan": "Walking to the destination",
	"Kamu sudah di sini": "You are already here",
	"Area ini masih terkunci": "This area is still locked",
	"Tidak ada jalan ke sana": "No route there",
	"gerbang": "gates",
	"Gerbang tidak ditemukan": "Gate not found",
	"Sampai di tujuan": "Arrived",
	"Tidak bisa menunggang di dalam bangunan": "Can't ride indoors",
	"Halo, %s! Ada yang ingin kamu ketahui tentang Aincrad?": "Hello, %s! Anything you want to know about Aincrad?",
	"PRATINJAU 3D": "3D PREVIEW",
	"PETA FLOOR": "FLOOR MAP",
	"WORLD MAP": "WORLD MAP",
	"Ketuk pulau untuk membuka peta lantainya": "Tap an island to open its floor map",
	"Padang Awal": "Starting Plains",
	"Kahyangan Dihyang": "Dihyang Sky Haven",
	"Segera hadir": "Coming soon",
	"KAMU DI SINI": "YOU ARE HERE",
	"Lantai ini masih terkunci": "This floor is still locked",
	"Lantai ini baru bisa dimainkan di mode 2D": "This floor can only be played in 2D mode for now",
	"Tingkat": "Grade",
	"Kota kanal; perjalanan dengan gondola.": "Canal city; travel by gondola.",
	"Reruntuhan kota batu penuh relik kuno.": "Ruined stone city full of ancient relics.",
	"Kastel teka-teki dan mesin jam raksasa.": "Puzzle castle and giant clockwork.",
	"Pulau di atas awan: kuil emas, taman surga, dan Gerbang Dihyang.": "Island above the clouds: golden temple, heavenly garden, and the Dihyang Gate.",
	"Kota Medang": "Medang City",
	"Padang Banteng": "Bull Pasture",
	"Dataran Meja Batu": "Table Mesa",
	"Ngarai Angin": "Wind Canyon",
	"Rawa Kabut": "Misty Marsh",
	"Lembah Taran": "Taran Valley",
	"Jurang Kristal": "Crystal Gorge",
	"Labirin Taurus": "Taurus Labyrinth",
	"Wilwatikta": "Wilwatikta",
	"Rimba Menara": "Tower Forest",
	"Tebing Air Terjun": "Waterfall Cliffs",
	"Padang Bulan": "Moon Moor",
	"Puncak Beku": "Frozen Peak",
	"Lembah Laba-laba": "Spider Hollow",
	"Hutan Peri Gelap": "Dark Elf Forest",
	"Labirin Akar": "Root Labyrinth",
	"PILIH SKILL · SLOT": "PICK A SKILL · SLOT",
	"Lain kali: tahan tombol skill untuk menggantinya.": "Next time: hold a skill button to change it.",
	"Belum ada skill yang terbuka.": "No skill unlocked yet.",
	"Terlalu tinggi · lompat dulu": "Too high · jump first",
	"Geser untuk memutar · cubit untuk zoom": "Drag to rotate · pinch to zoom",
	"Santai": "Relaxed",
	"Siaga": "Ready",
	"Lari": "Run",
	"Serang": "Attack",
	"Sorak": "Cheer",
	"UBAH TAMPILAN 3D": "CHANGE LOOK 3D",
	"TUBUH": "BODY",
	"WAJAH": "FACE",
	"RAMBUT": "HAIR",
	"PAKAIAN": "OUTFIT",
	"Gender": "Gender",
	"Ras": "Race",
	"RAS": "RACE",
	"WARNA": "COLOURS",
	"Model rambut": "Hair model",
	"Asli": "Original",
	"Wajah": "Face",
	"Ekspresi dan mulut": "Expression and mouth",
	"Telinga": "Ears",
	"Ikut ras": "By race",
	"Manusia": "Human",
	"Runcing": "Pointed",
	"Helm dan janggut model ini menyatu. Ganti MODEL di tab RAS untuk memilih rambut.": "The helmet and beard are part of this model. Change MODEL in the RACE tab to choose hair.",
	"Wajah model ini tertutup helm.": "The helmet covers the face of this model.",
	"Kulit wajah dan badan selalu satu warna.": "Face and body always share one skin colour.",
	"Beastkin memakai telinga harimau.": "Beastkin have tiger ears.",
	"Pendek jabrik": "Short spiky",
	"Pendek acak": "Short messy",
	"Kuncir samurai": "Samurai tail",
	"Bob pendek": "Short bob",
	"Panjang belah tengah": "Long, parted",
	"Kepang panjang": "Long braid",
	"Kuncir tinggi": "High ponytail",
	"Panjang mahkota": "Long with crown",
	"Anggun": "Graceful",
	"Manis": "Sweet",
	"Ceria": "Cheerful",
	"Tegas": "Firm",
	"Tampan": "Handsome",
	"Ramah": "Friendly",
	"Ksatria Mawar Perak": "Silver Rose Knight",
	"Penjaga Lentera": "Lantern Keeper",
	"Penempa Gunung": "Mountain Smith",
	"Perisai Gunung": "Mountain Shield",
	"Ras terkunci setelah karakter dibuat": "Race is locked after the character is created",
	"Warna kulit": "Skin colour",
	"Warna mata": "Eye colour",
	"Gaya rambut": "Hair style",
	"Bentuk mata": "Eye shape",
	"Ekspresi": "Expression",
	"Bentuk wajah": "Face shape",
	"Warna rambut": "Hair colour",
	"Warna pakaian (jubah)": "Outfit colour (cape)",
	"Bentuk zirah, helm dan senjata mengikuti perlengkapan yang dipakai.": "Armour, helmet and weapon shapes follow the equipped gear.",
	"Terbuka setelah quest utama Floor 1 selesai": "Opens after the Floor 1 main quests",
	"Terbuka setelah quest utama Floor 2 selesai": "Opens after the Floor 2 main quests",
	"Terbuka setelah quest utama Floor 3 selesai": "Opens after the Floor 3 main quests",
	"Terbuka setelah quest utama Floor 4 dan Floor 5 selesai": "Opens after the Floor 4 and Floor 5 main quests",
	"Selesaikan Floor 6, lalu kumpulkan 6 Kunci Lantai dari pemimpin kerajaan": "Finish Floor 6, then collect the 6 Floor Keys from the rulers",
	"Pembaruan Floor 7 menyusul": "The Floor 7 update is on its way",
	"Terbuka setelah Daha selesai": "Opens after Daha is finished",
	"Kunci": "Keys",
	"KUNCI LANTAI": "FLOOR KEYS",
	"Setelah Floor 6 selesai, enam pemimpin kerajaan Floor 1-6 memberi misi Kunci Lantai untuk membuka Floor 7.": "After Floor 6 is finished, the six rulers of Floors 1-6 give the Floor Key missions that open Floor 7.",
	"Laut Selatan segera hadir. Hadiahnya item langka dan scroll skill Mythos.": "The South Sea is coming soon. Its rewards are rare items and Mythos skill scrolls.",
	"Laut Selatan terbuka setelah quest utama Daha selesai.": "The South Sea opens after the Daha main quests.",
	"Orang bilang ada kota bercahaya di sana. Belum ada jalan untuk mencapainya.": "They say a city of light lies there. No road leads to it yet.",
	"Cubit untuk zoom, geser untuk melihat, ketuk untuk berjalan ke titik itu": "Pinch to zoom, drag to look around, tap to walk there",
	"Cubit untuk zoom · ketuk wilayah untuk membuka peta lantainya": "Pinch to zoom · tap a region to open its floor map",
	"Cubit untuk zoom · ketuk area untuk berjalan ke sana": "Pinch to zoom · tap an area to walk there",
	"Istana Walikota": "Mayor's Palace",
	"Kastil Tumapel · Walikota": "Tumapel Castle · Mayor",
	"Balai Kepala Suku": "Chieftain's Hall",
	"Rumah Walikota": "Mayor's House",
	"Rumah Kepala Desa": "Village Chief's House",
	"Istana Medang · Raja Balitung": "Medang Palace · King Balitung",
	"Istana Wilwatikta · Raja Hayam Wuruk": "Wilwatikta Palace · King Hayam Wuruk",
	"Istana Pasang · Dapunta Hyang": "Tide Palace · Dapunta Hyang",
	"Istana Candi Agung · Raja Muda": "Great Temple Palace · Young King",
	"Keraton Ramalan · Prabu Jayabaya": "Palace of Prophecy · King Jayabaya",
	"Istana Saranjana · Sang Ratu": "Saranjana Palace · The Queen",
	"Orang pesisir Kalimantan Selatan bercerita tentang Saranjana, kota gemerlap yang tidak ada di peta. Kadang cahayanya tampak dari laut, lalu lenyap saat fajar.": "Coastal people of South Kalimantan tell of Saranjana, a glittering city found on no map. Its lights are sometimes seen from the sea, then gone at dawn.",
	"Bengkel Emas Halus": "Fine Gold Smithy",
	"Penginapan Selubung": "Veil Inn",
	"Penginapan Embun": "Dew Inn",
	"Kedai Besar · Wadai Emas": "Grand Tavern · Golden Cakes",
	"Kedai Kecil · Teh Cahaya": "Small Tavern · Light Tea",
	"Kediaman Pemimpin": "Ruler's Residence",
	"Istana": "Palace",
	"Padang rumput dengan jam matahari raksasa. Bayangannya bergerak mundur, dan jalan darat dari Floor 3 berakhir di sini.": "Grassland with a giant sundial. Its shadow moves backwards, and the land road from Floor 3 ends here.",
	"Kota yang hilang di bawah abu, 3 desa, 6 area open world, dan Labirin Kenangan.": "A city lost beneath the ash, 3 villages, 6 open world areas, and the Labyrinth of Memories.",
	"BATAL": "CANCEL",
	"MENYIMPAN…": "SAVING…",
	"SIMPAN": "SAVE",
	"POHON SKILL": "SKILL TREE",
	"Data skill belum siap, buka lagi sebentar.": "Skill data is not ready yet, open again in a moment.",
	"RESET": "RESET",
	"Poin mahir": "Proficiency",
	"Terbuka di": "Unlocks at",
	"Pasif": "Passive",
	"Aktif": "Active",
	"Pingsan": "Stun",
	"Serap HP": "Lifesteal",
	"Racun": "Poison",
	"Skill pasif": "Passive skill",
	"Skill dasar": "Basic skill",
	"Skill aktif": "Active skill",
	"Damage": "Damage",
	"Menambah status bawaan karakter selamanya. Selalu aktif, tidak perlu dipasang.": "Permanently raises your base stats. Always active, no slot needed.",
	"Level maksimal": "Max level",
	"Naik kelas dulu di Guru Kelas": "Advance at the Class Master first",
	"Butuh karakter": "Needs character",
	"Butuh": "Needs",
	"Poin mahir kurang": "Not enough points",
	"Ketuk slot di atas untuk memasang skill ini.": "Tap a slot above to equip this skill.",
	"NAIKKAN KE LV": "RAISE TO LV",
	"poin": "points",
	"Belum ada poin mahir yang dipakai": "No proficiency points used yet",
	"Kembalikan semua poin mahir?": "Refund all proficiency points?",
	"%d poin mahir belum dipakai · buka SKILL": "%d unused proficiency points · open SKILL",
	"BANGUN": "STAND",
	"DUDUK": "SIT",
	"SANTAI": "RELAX",
	"SIAGA": "READY",
	"Efek sejenis yang lebih kuat masih aktif": "A stronger effect of the same kind is still active",
	"Ke titik simpan dalam": "Back to the save point in",
	"Lanjutkan?": "Continue?",
	"depan ruang boss": "before the boss room",
	"Bangkit di sini · Revive Scroll": "Rise here · Revive Scroll",
	"Bangkit di sini · Gold": "Rise here · Gold",
	"Punya: %d": "You have: %d",
	"Tidak punya · dijual di toko kota": "None left · sold in city shops",
	"punya": "you have",
	"Kembali ke titik simpan": "Return to the save point",
	"Kamu tumbang. Bangkit di tempat ini memakai Revive Scroll atau Gold. Kalau tidak, kamu kembali ke titik simpan terakhir.": "You have fallen. Rise on this spot with a Revive Scroll or Gold. Otherwise you return to the last save point.",
	"Tidak punya Revive Scroll": "You have no Revive Scroll",
	"Bangkit kembali!": "Back on your feet!",
	"Titik cek: depan ruang boss · HP & MP penuh": "Checkpoint: before the boss room · HP & MP full",
	"Kalau kalah melawan boss, kamu bangkit di sini": "If the boss beats you, you rise here",
	"Titik cek: pintu labirin": "Checkpoint: labyrinth entrance",
	"Revive Scroll dipakai saat kamu tumbang": "A Revive Scroll is used when you fall",
	"Batas tahan": "Block limit",
	"TERTAHAN": "BLOCKED",
	"JEBOL!": "GUARD BREAK!",
	"Siaga: senjata di tangan": "Ready: weapon drawn",
	"Santai: senjata disimpan": "Relaxed: weapon put away",
	"Belum bisa istirahat, masih bertarung": "Cannot rest yet, still in combat",
	"Cincin yang sedang dipakai. Kapasitas": "The ring you are wearing. Capacity",
	"tas biasa": "normal bag",
	"Space Ring adalah tas kedua untuk LV 100 ke atas, 2x sampai 5x tas biasa. Beli di MALL atau dapatkan dari boss LV 100+, lalu PAKAI dari tas.": "A Space Ring is a second bag for LV 100 and above, 2x to 5x your normal bag. Buy it in the MALL or get it from LV 100+ bosses, then USE it from the bag.",
	"Barang baru": "New items",
	"di cincin": "in ring",
	"punggung": "on back",
	"PINDAH KE TAS": "MOVE TO BAG",
	"PINDAH KE SPACE RING": "MOVE TO SPACE RING",
	"Tekan kembali sekali lagi untuk keluar dari dunia": "Press back again to leave the world",
	"Kandang · Tunggangan & Pet": "Stable · Mounts & Pets",
	"Toko Pet": "Pet Shop",
	"Alkemis · Potion": "Alchemist · Potions",
	"BELI BARU": "BUY NEW",
	"Kandang": "Stable",
}

func _ready() -> void:
	smoke = "--smoke" in OS.get_cmdline_user_args()
	bake = "--bake" in OS.get_cmdline_user_args()
	if "--preview" in OS.get_cmdline_user_args() or "--creator" in OS.get_cmdline_user_args():
		smoke = false
		_preview_test = true
		_creator_test = "--creator" in OS.get_cmdline_user_args()
	if Engine.has_singleton("SaoBridge"):
		plugin = Engine.get_singleton("SaoBridge")
		var raw: String = plugin.call("getSession")
		_session_raw = raw
		var parsed = JSON.parse_string(raw)
		if typeof(parsed) == TYPE_DICTIONARY:
			session = parsed
	if session.is_empty():
		session = {
			"name": "Darkrotto", "cls": "KNIGHT", "level": 12, "maxHp": 340, "maxMp": 120,
			"atk": 64, "def": 26, "area": "PLAINS", "gfx": 1, "lang": "id", "locked": [], "gold": 5000,
			"bag": [{"id": "hp_potion", "name": "HP Potion", "n": 5}, {"id": "mp_potion", "name": "MP Potion", "n": 3}, {"id": "herb", "name": "Herba", "n": 12}, {"id": "copper_ore", "name": "Bijih Tembaga", "n": 7}],
			"exp": 420, "expNext": 4157, "rank": 2, "rankName": "Paladin", "basicName": "Shield Rush II", "basicMul": 1.25,
			"stats": {"STR": 24, "AGI": 12, "VIT": 30, "INT": 8, "DEX": 14, "LUK": 6},
			"skills": [
				{"id": "KN_BASH", "name": "Shield Bash", "col": "FFA1887F", "mul": 1.7, "r": 0.0, "cd": 6.0, "mp": 10, "self": false, "eff": "STUN", "ev": 1.2},
				{"id": "KN_WALL", "name": "Iron Wall", "col": "FFFFF59D", "mul": 0.0, "r": 0.0, "cd": 22.0, "mp": 18, "self": true, "eff": "DEF_UP", "ev": 0.4},
				{"id": "KN_SMASH", "name": "Ground Smash", "col": "FFA1887F", "mul": 2.3, "r": 160.0, "cd": 8.0, "mp": 16, "self": true, "eff": "SLOW", "ev": 3.0},
				null],
			"party": [{"id": "bram", "name": "Bram si Perisai", "role": "Penjaga", "kind": "TANK", "lv": 12, "hp": 460, "atk": 38, "def": 34},
				{"id": "lysa", "name": "Lysa Cahaya", "role": "Penyembuh", "kind": "HEALER", "lv": 12, "hp": 290, "atk": 26, "def": 22},
				{"id": "kai", "name": "Kai Panah", "role": "Pemanah", "kind": "RANGER", "lv": 12, "hp": 290, "atk": 50, "def": 22}],
			"mounts": [{"id": "pony", "name": "Kuda Poni", "kind": "HORSE", "speed": 0.3, "desc": "Tunggangan pemula."}, {"id": "griffin", "name": "Griffin", "kind": "GRIFFIN", "speed": 0.6, "desc": "Bersayap."},
				{"id": "wolf", "name": "Shadow Wolf", "kind": "WOLF", "speed": 0.5, "desc": "Serigala bayangan."}, {"id": "dragon", "name": "Red Dragon", "kind": "DRAGON", "speed": 0.9, "desc": "Naga merah."},
				{"id": "wyvern", "name": "Snow Wyvern", "kind": "WYVERN", "speed": 1.0, "desc": "Wyvern salju."}, {"id": "pegasus", "name": "Pegasus", "kind": "PEGASUS", "speed": 0.8, "desc": "Kuda bersayap."}, {"id": "unicorn", "name": "Unicorn", "kind": "UNICORN", "speed": 0.7, "desc": "Bertanduk satu."}],
			"mount": "pony",
			"fragments": [["Keberanian", "Kobold Overlord", "FF6B4A"], ["Kekuatan", "Asterion, Raja Taurus", "FFB02E"], ["Kehidupan", "Nerius, Raja Treant", "66D84A"], ["Arus", "Thalassa, Ratu Pasang", "35C8F0"],
				["Waktu", "Batara Kala, Penelan Waktu", "9A7BFF"], ["Ingatan", "Malvegar, Raja Abu", "B7A79C"], ["Cahaya", "Penjaga Gerbang Dihyang", "FFF0A8"]].reduce(func(a: Array, f: Array) -> Array: return a + [{"n": a.size() + 1, "name": f[0], "boss": f[1], "col": f[2], "have": a.size() < 3, "ready": a.size() < 6}], []),
			"pets": _demo_pets(),
			"petGear": [{"id": "collar_leather", "name": "Kalung Kulit", "slot": "COLLAR", "atk": 3, "buff": 0}, {"id": "collar_crystal", "name": "Kalung Kristal", "slot": "COLLAR", "atk": 10, "buff": 1}, {"id": "armor_cloth", "name": "Rompi Kain", "slot": "ARMOR", "atk": 0, "buff": 1}],
			"pet": "pixie",
			"look": {"hair": "B3261E", "skin": "F1C27D", "eye": "2BB3A0", "outfit": "1E3A6B", "style": "SPIKY", "gender": "MALE", "race": "ELF"},
			"guide": [{"t": "DUNIA SAO", "x": "Selamat datang di Aincrad."}, {"t": "KONTROL", "x": "Joystick kiri untuk berjalan, tombol kanan untuk menyerang. Ketuk HINDAR dua kali untuk roll."}, {"t": "QUEST", "x": "Ambil quest dari NPC bertanda."}],
			"bare": {"STR": 14, "AGI": 9, "VIT": 13, "INT": 6, "DEX": 8, "LUK": 7}, "magic": 0, "statMul": 1, "hp0": 320, "mp0": 85, "atkMul": 1.25, "defMul": 1.4, "hpMul": 1.0, "mpMul": 1.0,
			"points": 9, "pointsUsed": 24, "resetCost": 2400,
			"equipped": {"WEAPON": "iron_sword", "ARMOR": "chain_mail", "HEAD": "iron_helm", "SHIELD": "buckler", "BOOTS": "iron_boots"},
			"hidden": [],
			"gear": [{"id": "iron_sword", "name": "Pedang Besi", "slot": "WEAPON", "icon": "eq_sword", "rarity": "RARE", "lv": 10, "atk": 18, "def": 0, "usable": true, "score": 42, "st": {"STR": 1, "VIT": 1}},
				{"id": "flame_blade", "name": "Pedang Api", "slot": "WEAPON", "icon": "eq_sword", "rarity": "EPIC", "lv": 12, "atk": 30, "def": 0, "usable": true, "score": 80, "st": {"STR": 4, "DEX": 2}},
				{"id": "great_axe", "name": "Kapak Raksasa", "slot": "WEAPON", "icon": "eq_greatsword", "rarity": "LEGENDARY", "lv": 25, "atk": 55, "def": 0, "usable": false, "score": 140, "st": {"STR": 8}, "job": "Swordsman"},
				{"id": "tower", "name": "Perisai Menara", "slot": "SHIELD", "icon": "eq_shield", "rarity": "EPIC", "lv": 11, "atk": 0, "def": 15, "usable": true, "score": 42, "st": {"VIT": 3, "AGI": -1}},
				{"id": "chain_mail", "name": "Zirah Rantai", "slot": "ARMOR", "icon": "eq_chain", "rarity": "RARE", "lv": 8, "atk": 0, "def": 14, "usable": true, "score": 36, "st": {"VIT": 2}},
				{"id": "iron_helm", "name": "Helm Besi", "slot": "HEAD", "icon": "eq_helm", "rarity": "COMMON", "lv": 5, "atk": 0, "def": 5, "usable": true, "score": 14, "st": {"VIT": 1}},
				{"id": "iron_boots", "name": "Sepatu Besi", "slot": "BOOTS", "icon": "eq_boots", "rarity": "RARE", "lv": 5, "atk": 0, "def": 4, "usable": true, "score": 12, "st": {"AGI": 2}},
				{"id": "buckler", "name": "Perisai Bundar", "slot": "SHIELD", "icon": "eq_shield", "rarity": "COMMON", "lv": 1, "atk": 0, "def": 6, "usable": true, "score": 12, "st": {}}],
			"skillPool": [
				{"id": "KN_BASH", "name": "Shield Bash", "rank": 1, "job": true, "open": true, "col": "FFA1887F", "mul": 1.7, "r": 0.0, "cd": 6.0, "mp": 10, "self": false, "eff": "STUN", "ev": 1.2, "desc": "Hantaman perisai.", "icon": "shield_bash"},
				{"id": "KN_WALL", "name": "Iron Wall", "rank": 2, "job": true, "open": true, "col": "FFFFF59D", "mul": 0.0, "r": 0.0, "cd": 22.0, "mp": 18, "self": true, "eff": "DEF_UP", "ev": 0.4, "desc": "DEF +40%.", "icon": "aegis"},
				{"id": "KN_SMASH", "name": "Ground Smash", "rank": 2, "job": true, "open": true, "col": "FFA1887F", "mul": 2.3, "r": 160.0, "cd": 8.0, "mp": 16, "self": true, "eff": "SLOW", "ev": 3.0, "desc": "Menghantam tanah.", "icon": "stone_spike"},
				{"id": "KN_CHARGE", "name": "Holy Charge", "rank": 3, "job": true, "open": false, "col": "FFFFF59D", "mul": 2.8, "r": 0.0, "cd": 9.0, "mp": 20, "self": false, "eff": "DASH_STUN", "ev": 1.5, "desc": "Menerjang.", "icon": "dash"},
				{"id": "FIREBALL", "name": "Fireball", "rank": 0, "job": false, "open": true, "col": "FFFF7043", "mul": 2.2, "r": 90.0, "cd": 6.0, "mp": 14, "self": false, "eff": "NONE", "ev": 0.0, "desc": "Bola api.", "icon": "fireball"}],
			"quests": [{"id": "q1", "main": true, "title": "Tanaman Obat", "desc": "Kumpulkan Herbal yang bercahaya.", "type": "GATHER", "target": "herb", "prog": 1, "count": 3, "cat": "MAIN", "giver": "elder", "giverName": "Tetua", "area": "PLAINS", "areaName": "Padang Verdant", "floor": 1, "reward": "50 EXP · 30 Gold"},
				{"id": "jt", "title": "Ujian Knight Rank 2: Latihan", "desc": "Kalahkan Little Treant.", "type": "KILL", "target": "treant", "prog": 3, "count": 15, "cat": "SPECIAL", "giver": "master_swordsman", "giverName": "Garran", "area": "RUINS", "areaName": "Reruntuhan Kuno", "floor": 1, "reward": "900 EXP"},
				{"id": "f1", "title": "Liontin Hilang", "desc": "Cari titik bercahaya di Padang Verdant.", "type": "FIND", "target": "find_plains", "prog": 0, "count": 1, "cat": "SIDE", "giver": "camp_plains", "giverName": "Mira", "area": "PLAINS", "areaName": "Padang Verdant", "floor": 1, "reward": "120 EXP", "sx": 0.28, "sy": 0.32},
				{"id": "s1", "title": "Babi Perusak Ladang", "desc": "Kalahkan Wild Boar di ladang.", "type": "KILL", "target": "boar", "prog": 1, "count": 5, "cat": "SIDE", "giver": "farmer", "giverName": "Rowan", "area": "PLAINS", "areaName": "Padang Verdant", "floor": 1, "reward": "90 EXP"}],
			"tree": load("res://scripts/skilltree.gd").demo(),
			"ring": {"tier": 2, "mult": 3, "cap": 180, "name": "Space Ring II", "ids": ["herb", "copper_ore", "slime_jelly"], "store": "BAG"},
			"marks": {"elder": "?", "farmer": "?", "hunter": "!", "camp_plains": "?", "mayor_town": "ok"},
			"npcs": _demo_npcs(),
		}
	if _preview_test:
		session["preview"] = true
	# uji mode potret akun: --portraits, hasil di $SAO_BAKE
	if "--portraits" in OS.get_cmdline_user_args():
		smoke = false
		var pd := OS.get_environment("SAO_BAKE")
		var b1: Dictionary = session.duplicate(true)
		b1["portraitDir"] = pd + "/slot0"
		var b2: Dictionary = session.duplicate(true)
		b2.merge({"cls": "MAGE", "portraitDir": pd + "/slot1", "look": {"hair": "2F6FD6", "skin": "FFE3CF", "eye": "7E57C2", "outfit": "5B2A86", "style": "MEDIUM", "gender": "FEMALE", "race": "HUMAN"}}, true)
		session = {"portraits": [b1, b2]}
	if _creator_test:
		session["creator"] = true
		session["lookIdx"] = {"hair": 4, "skin": 1, "eye": 1, "outfit": 2, "style": "TWIN_TAILS", "gender": "FEMALE", "race": "ELF", "eyeStyle": "CAT", "expression": "SMILE", "face": "SLIM", "real": "h=rose;c=hx"}
		session["creatorOpts"] = {
			"eyeStyles": [{"id": "ROUND", "label": "Bulat"}, {"id": "SHARP", "label": "Tajam"}, {"id": "SLEEPY", "label": "Sayu"}, {"id": "CAT", "label": "Kucing"}],
			"expressions": [{"id": "SMILE", "label": "Senyum"}, {"id": "NEUTRAL", "label": "Datar"}, {"id": "GRIN", "label": "Ceria"}, {"id": "ANGRY", "label": "Garang"}, {"id": "SAD", "label": "Sedih"}],
			"faces": [{"id": "ROUND", "label": "Bulat"}, {"id": "OVAL", "label": "Oval"}, {"id": "SLIM", "label": "Tirus"}],
			"hair": ["1C1C22", "5D3A1A", "E8C66A", "C9CED6", "B3261E", "2F6FD6", "F48FB1", "2E7D32"],
			"skin": ["FFE3CF", "F1C27D", "C68642", "8D5524"], "eye": ["2E7BE0", "2BB3A0", "8D5524", "C2185B", "7E57C2", "F9A825"],
			"outfit": ["22262E", "1E3A6B", "8E1B1B", "2E5E3A", "E8E8EC", "5B2A86", "B8860B", "00838F"],
			"styles": [{"id": "SHORT", "label": "Pendek"}, {"id": "SPIKY", "label": "Jabrik"}, {"id": "SHOULDER", "label": "Sebahu"}, {"id": "MEDIUM", "label": "Sedang"}, {"id": "LONG", "label": "Panjang"}, {"id": "TWIN_TAILS", "label": "Twin-tail"}, {"id": "PONYTAIL", "label": "Kuncir"}],
			"genders": [{"id": "MALE", "label": "Pria"}, {"id": "FEMALE", "label": "Wanita"}], "races": [{"id": "HUMAN", "label": "Human"}, {"id": "ELF", "label": "Elf"}, {"id": "BEASTKIN", "label": "Beastkin"}, {"id": "DEMON", "label": "Demon"}], "raceFree": true, "created": true,
			"bodies": [{"id": "SLIM", "label": "Langsing"}, {"id": "IDEAL", "label": "Ideal"}, {"id": "MUSCULAR", "label": "Kekar"}, {"id": "CHUBBY", "label": "Agak gemuk"}, {"id": "FAT", "label": "Gemuk"}],
			"heights": [{"id": "SHORT", "label": "Pendek"}, {"id": "MEDIUM", "label": "Sedang"}, {"id": "TALL", "label": "Tinggi"}],
			"tops": [{"id": "DEFAULT", "label": "Bawaan"}, {"id": "TANK", "label": "Tanktop"}, {"id": "SLEEVELESS", "label": "Tanpa lengan"}, {"id": "SHORT", "label": "Lengan pendek"}, {"id": "LONG", "label": "Lengan panjang"}],
				"bottoms": [{"id": "DEFAULT", "label": "Bawaan"}, {"id": "TROUSERS", "label": "Celana panjang"}, {"id": "SHORTS", "label": "Celana pendek"}, {"id": "SKIRT", "label": "Rok pendek"}, {"id": "LONG_SKIRT", "label": "Rok panjang"}, {"id": "DRESS", "label": "Terusan pendek"}, {"id": "LONG_DRESS", "label": "Terusan panjang"}],
				"beards": [{"id": "NONE", "label": "Tanpa"}, {"id": "MUSTACHE", "label": "Kumis"}, {"id": "GOATEE", "label": "Janggut tipis"}, {"id": "STUBBLE", "label": "Brewok tipis"}, {"id": "FULL", "label": "Jenggot penuh"}, {"id": "LONG", "label": "Jenggot panjang"}]}
	lang = str(session.get("lang", "id"))
	var st = JSON.parse_string(str(session.get("w3d", "{}")))
	if typeof(st) == TYPE_DICTIONARY:
		state = st
	for g in session.get("goods", []):
		if g is Dictionary:
			names[str(g.get("id", ""))] = str(g.get("name", ""))
	for b in session.get("bag", []):
		if b is Dictionary:
			var id := str(b.get("id", ""))
			if id != "":
				bag[id] = {"name": str(b.get("name", id)), "n": int(b.get("n", 0))}
				names[id] = str(b.get("name", id))

## Layanan NPC (percakapan, quest, toko) dijalankan launcher di latar belakang; dunia 3D tetap tampil.
## Balasan diambil dengan service_poll() tiap frame ({} = belum ada).
var service_busy := false
var _service_at := 0
var _demo_reply: Dictionary = {}

func service(req: Dictionary) -> void:
	service_busy = true
	_service_at = Time.get_ticks_msec()
	if plugin and not smoke:
		plugin.call("service", JSON.stringify(req))
	else:
		_demo_reply = _demo_page(req)

func service_poll() -> Dictionary:
	if not service_busy:
		return {}
	if plugin == null or smoke:
		service_busy = false
		return _demo_reply
	var raw := str(plugin.call("serviceReply"))
	if raw == "":
		if Time.get_ticks_msec() - _service_at > 12000:
			service_busy = false
			return {"error": "timeout"}
		return {}
	service_busy = false
	var r = JSON.parse_string(raw)
	return r if r is Dictionary else {"error": "json"}

## Balasan contoh jendela bengkel dan toko pribadi untuk uji di desktop / CI.
func _demo_work(req: Dictionary) -> Dictionary:
	var a: Dictionary = JSON.parse_string(str(req.get("input", "{}")))
	for m in [["iron_ore", "Bijih Besi", 60], ["leather", "Kulit Tebal", 25], ["ruby", "Batu Ruby", 2], ["opal", "Batu Opal", 1], ["meat", "Daging Segar", 12], ["spice", "Rempah", 9], ["egg", "Telur", 8], ["honey", "Madu", 3], ["food_rendang", "Rendang Raja", 4]]:
		if not bag.has(m[0]):
			bag[m[0]] = {"name": m[1], "n": m[2]}
			names[m[0]] = m[1]
			if session.get("goods") is Array:
				session["goods"].append({"id": m[0], "name": m[1], "kind": "FOOD" if str(m[0]).begins_with("food") else "MATERIAL", "sell": 20, "buy": 0, "desc": "Contoh", "lv": 1})
	var out := {"mode": a.get("mode"), "op": req.get("pick"), "ok": true, "gold": 482500, "work": {"pts": 5400, "craft": {"lv": 4, "exp": 130, "next": 280}, "cook": {"lv": 6, "exp": 90, "next": 430}}}
	var gear := []
	var src := [["Epic Steel Sword", "WEAPON", "EPIC", "eq_sword", 7, 58, 0], ["Legendary Mithril Armor", "ARMOR", "LEGENDARY", "eq_plate", 8, 0, 66], ["Rare Iron Helm", "HEAD", "RARE", "eq_helm", 2, 0, 9], ["Common Steel Shield", "SHIELD", "COMMON", "eq_shield", 0, 0, 14], ["Myth Adamant Sword", "WEAPON", "MYTH", "eq_sword", 10, 140, 0], ["Rare Gloves", "GLOVES", "RARE", "eq_gloves", 0, 2, 6]]
	for i in src.size():
		var g: Array = src[i]
		gear.append({"k": "GEAR", "id": "w%d" % i, "n": 1, "name": g[0], "slot": g[1], "rarity": g[2], "icon": g[3], "lv": 24, "plus": g[4], "worn": i < 2, "can": true, "melt": 300 * (i + 1), "pts": 2100, "cost": 38000, "chance": [100, 100, 95, 90, 80, 70, 60, 30, 20, 10, 0][g[4]],
			"now": {"ATK": g[5], "DEF": g[6], "STR": 12, "VIT": 4}, "then": {"ATK": int(g[5] * 1.1), "DEF": int(g[6] * 1.1), "STR": 14, "VIT": 5}})
	match str(a.get("mode")):
		"ENHANCE", "MELT":
			out["gear"] = gear
			if str(req.get("pick")) == "enhance":
				out["result"] = {"win": true, "id": "w0", "plus": 8, "from": 7}
		"CRAFT":
			var need := [{"id": "iron_ore", "n": 14}, {"id": "leather", "n": 5}]
			out.merge({"tier": 3, "skill": 3, "cost": 3600, "lv": 20, "odds": [{"r": "COMMON", "p": 54.2}, {"r": "RARE", "p": 30.0}, {"r": "EPIC", "p": 12.1}, {"r": "LEGENDARY", "p": 3.7}], "recipes": []})
			for g in [["Sword", "WEAPON", "eq_sword"], ["Greatsword", "WEAPON", "eq_greatsword"], ["Axe", "WEAPON", "eq_axe"], ["Helm", "HEAD", "eq_helm"], ["Armor", "ARMOR", "eq_plate"], ["Shield", "SHIELD", "eq_shield"], ["Ring", "RING", "eq_ring"], ["Boots", "BOOTS", "eq_boots"]]:
				out["recipes"].append({"k": "GEAR", "id": "g3_%s_common" % str(g[0]).to_lower(), "key": str(g[0]).to_lower(), "n": 1, "name": g[0], "slot": g[1], "icon": g[2], "rarity": "COMMON", "lv": 20, "job": "", "need": need})
			out["stones"] = [{"k": "BAG", "id": "ruby", "key": "ruby", "n": 1, "name": "Batu Ruby", "kind": "MATERIAL", "desc": "Batu enhance. Tiap buah menaikkan peluang +14% untuk menuju +8 ke atas.", "skill": 4, "cost": 20000, "need": [{"id": "iron_ore", "n": 15}]}]
		"COOK":
			out["extra"] = 24
			out["recipes"] = []
			for g in [["food_telur", "Telur Madu", 1, "egg", "honey"], ["food_sate", "Sate Bumbu", 4, "meat", "spice"], ["food_rendang", "Rendang Raja", 6, "meat", "spice"], ["food_gulai", "Gulai Naga", 8, "meat", "spice"]]:
				out["recipes"].append({"k": "BAG", "id": g[0], "n": 1, "name": g[1], "kind": "FOOD", "skill": g[2], "desc": "Memulihkan seluruh HP. ATK +16% dan DEF +8% selama 30 menit.", "need": [{"id": g[3], "n": 3}, {"id": g[4], "n": 2}]})
		"STALL":
			out.merge({"name": "", "earned": 128400, "slots": 12, "log": [{"who": "Melati", "what": "Rendang Raja ×2", "g": 1500}], "items": [], "val": {"iron_ore": 99, "leather": 132, "ruby": 48000, "food_rendang": 726, "herb": 20}})
			for g in [["food_rendang", "Rendang Raja", 8, 720, 60], ["ruby", "Batu Ruby", 2, 60000, 12], ["iron_ore", "Bijih Besi", 40, 70, 95], ["meat", "Daging Segar", 20, 40, 60], ["food_sate", "Sate Bumbu", 5, 370, 60], ["honey", "Madu", 9, 26, 60]]:
				out["items"].append({"k": "BAG", "id": g[0], "n": g[2], "name": g[1], "kind": "MATERIAL", "price": g[3], "value": int(g[3]), "appeal": g[4]})
			if str(req.get("pick")) == "visit":
				out["visitor"] = "Kirana"
				if randf() < 0.6:
					out["sold"] = {"who": "Kirana", "what": "Rendang Raja ×2", "g": 1440}
	return out

## Balasan contoh jendela transaksi untuk uji di desktop / CI.
func _demo_desk(req: Dictionary) -> Dictionary:
	var a: Dictionary = JSON.parse_string(str(req.get("input", "{}")))
	var out := {"mode": a.get("mode"), "shop": a.get("shop"), "op": req.get("pick"), "ok": true, "gold": 48250, "dia": 120, "rate": 100, "box": 2}
	var gear := [["Epic Steel Sword", "WEAPON", "EPIC", 24, 58, 0, 19200, true], ["Rare Steel Axe", "WEAPON", "RARE", 22, 49, 0, 7200, true], ["Legendary Mithril Armor", "ARMOR", "LEGENDARY", 41, 0, 66, 192000, false], ["Rare Iron Helm", "HEAD", "RARE", 12, 0, 9, 1800, true],
		["Common Steel Shield", "SHIELD", "COMMON", 20, 0, 14, 2400, true], ["Epic Iron Boots", "BOOTS", "EPIC", 14, 0, 8, 4800, true], ["Rare Steel Ring", "ACCESSORY", "RARE", 22, 0, 0, 7200, true], ["Myth Adamant Sword", "WEAPON", "MYTH", 58, 140, 0, 1450000, false]]
	var pots := [["hp_potion", "HP Potion", "POTION", 40, "Memulihkan 40% HP."], ["hi_potion", "Hi-Potion", "POTION", 180, "Memulihkan 60% HP."], ["mp_potion", "Ether", "ETHER", 50, "Memulihkan 50% MP."], ["elixir", "Elixir", "ELIXIR", 2500, "Memulihkan 50% HP dan MP."], ["tonic_atk", "Tonik Kekuatan", "TONIC", 800, "ATK +12% selama 5 menit."]]
	var stock := []
	if str(a.get("shop")) in ["SMITH", "MALL", "MERCHANT"] or a.get("mode") != "SHOP":
		for i in gear.size():
			var g: Array = gear[i]
			stock.append({"k": "GEAR", "id": "d%d" % i, "n": 1, "name": g[0], "slot": g[1], "rarity": g[2], "lv": g[3], "atk": g[4], "def": g[5], "bonus": "STR +4", "price": g[6], "usable": g[7], "owned": i == 3, "job": "" if i != 7 else "Swordsman", "sell": int(g[6]) / 4})
	if str(a.get("shop")) in ["ALCHEMIST", "MALL", "MERCHANT"] or a.get("mode") != "SHOP":
		for p in pots:
			stock.append({"k": "BAG", "id": p[0], "n": 1, "name": p[1], "kind": p[2], "price": p[3], "desc": p[4], "have": 5, "usable": true, "lv": 1, "sell": int(p[3]) / 4})
	if a.get("shop") == "MALL":
		stock.push_front({"k": "PACK", "id": "pack_adv", "name": "Paket Petualang", "desc": "25 HP Potion dan 25 Ether, hemat 20%.", "icon": "menu_bag", "price": 1800})
		stock.append({"k": "DIA", "id": "10", "name": "10.000 Gold", "desc": "Tukar Diamond menjadi Gold.", "icon": "menu_mall", "dia": 10})
	match str(a.get("mode")):
		"SHOP":
			out["stock"] = stock if a.get("shop") != "SELL" else []
			out["back"] = [{"k": "BAG", "id": "herb", "n": 12, "name": "Herbal", "kind": "MATERIAL", "price": 180, "i": 0, "desc": "Tanaman obat dari padang."}]
		"STORE":
			var it := stock.duplicate(true)
			for e in it:
				e["n"] = 1 if e["k"] == "GEAR" else 40
			out.merge({"items": it, "used": it.size(), "cap": 40, "step": 20, "upCost": 30000, "vault": 640000, "vaultCap": 1000000, "vaultNext": 5000000, "vaultCost": 50000})
		"AUCTION":
			var lots := []
			for i in stock.size():
				var e: Dictionary = stock[i].duplicate()
				if e["k"] == "BAG":
					e["n"] = 20
				var v := int(e["price"]) * int(e["n"]) * 6 / 10
				e.merge({"lot": "l%d" % i, "by": ["Kinanti", "Bagas", "Ki Sentanu", "Laras"][i % 4], "price": int(v * 0.7), "bids": i % 5, "next": int(v * 0.74), "buy": int(v * 1.2), "left": 340 + i * 2900, "val": v, "mine": i == 1, "my": int(v * 0.7) if i in [1, 4] else 0}, true)
				lots.append(e)
			var vals := {}
			for id in bag:
				vals[id] = 33
			for g in session.get("gear", []):
				vals[str(g["id"])] = 5200
			var mine := lots.filter(func(e): return int(e["my"]) > 0)
			var sales := lots.slice(4, 7).map(func(e): return {"k": e["k"], "id": e["id"], "n": e["n"], "name": e["name"], "slot": e.get("slot", ""), "rarity": e.get("rarity", ""), "kind": e.get("kind", ""), "lv": e["lv"], "sale": e["lot"], "price": e["price"], "bids": e["bids"], "buy": e["buy"], "left": e["left"], "by": "Darkrotto"})
			out.merge({"lots": lots, "mine": mine, "sales": sales, "maxSales": 10, "tax": 5, "val": vals, "results": [{"k": "GOLD", "g": 18200, "name": "18.200 Gold", "why": "Laku: Epic Iron Helm · pembeli Kinanti"}, {"k": "GEAR", "id": "d1", "n": 1, "name": "Rare Steel Axe", "slot": "WEAPON", "rarity": "RARE", "why": "Menang lelang"}]})
	return {"toast": "" if str(req.get("pick")) == "open" else "Demo: %s" % req.get("pick"), "desk": out}

func _demo_page(req: Dictionary) -> Dictionary:
	if str(req.get("npc", "")) == "WORK":
		return {"toast": "Berhasil! Pedang Besi menjadi +9" if str(req.get("pick")) == "enhance" else "", "work": _demo_work(req)}
	if str(req.get("npc", "")) == "DESK":
		return _demo_desk(req)
	if str(req.get("pick", "")) == "bye":
		return {"toast": "Demo"}
	var opts := [{"l": "! Babi Perusak Ladang", "p": "root", "s": "450 EXP · 300 Gold", "on": true, "c": "FFD54F"}, {"l": "? Tanaman Obat", "p": "root", "s": "Berjalan 1/3", "on": true, "c": "4FC3F7"}]
	for i in 6:
		opts.append({"l": "Hi-Potion %d" % i, "p": "root", "s": "180 Gold · Memulihkan 60% HP", "on": i != 2, "c": "FF5277"})
	return {"toast": "", "page": {"text": "Oh, Tester! Kebetulan sekali, aku butuh bantuan.\nQuest aktif 2/10 · selesai 3/6", "input": "Kode kupon" if req.get("npc") == "ROLE:MERCHANT" else "", "opts": opts}}

## Tambah barang di tas tampilan saja (launcher menambahkannya sendiri dari laporan kejadian).
func bag_local(id: String, n: int) -> void:
	if bag.has(id):
		bag[id]["n"] = int(bag[id]["n"]) + n
	else:
		place_new(id)
		bag[id] = {"name": item_name(id), "n": n}

var _session_raw := ""

## Ambil ulang sesi dari plugin (launcher mengirim sesi baru saat kembali). True bila berubah.
func refresh_session() -> bool:
	if plugin == null or smoke:
		return false
	var raw := str(plugin.call("getSession"))
	if raw == _session_raw or raw == "":
		return false
	var s = JSON.parse_string(raw)
	if typeof(s) != TYPE_DICTIONARY:
		return false
	_session_raw = raw
	if int(s.get("slot", 0)) != int(session.get("slot", 0)):
		return false      # milik karakter lain: dunia ini tetap memakai datanya sendiri
	session = s
	bag.clear()
	for g in session.get("goods", []):
		if g is Dictionary:
			names[str(g.get("id", ""))] = str(g.get("name", ""))
	for b in session.get("bag", []):
		if b is Dictionary:
			var id := str(b.get("id", ""))
			if id != "":
				bag[id] = {"name": str(b.get("name", id)), "n": int(b.get("n", 0))}
				names[id] = str(b.get("name", id))
	return true

func save_state() -> void:
	report_event({"state": JSON.stringify(state)})

## Nama slot perlengkapan, menyesuaikan kelas pemain (Mage memakai topi dan jubah, Assassin tudung, dan seterusnya).
const SLOTS := ["HEAD", "PAULDRON", "ARMOR", "GLOVES", "BOOTS", "WINGS", "WEAPON", "SHIELD", "ACCESSORY", "EARRING", "RING", "RING2"]
const SLOT_NAMES := {"HEAD": "Helm", "PAULDRON": "Pelindung Bahu", "ARMOR": "Zirah", "GLOVES": "Sarung Tangan", "BOOTS": "Sepatu", "WINGS": "Sayap", "WEAPON": "Senjata", "SHIELD": "Tangan Kiri",
	"ACCESSORY": "Kalung", "EARRING": "Anting", "RING": "Cincin", "RING2": "Cincin 2", "CAPE": "Jubah Punggung"}
const SLOT_CLASS := {"HEAD": {"MAGE": "Topi", "CLERIC": "Tiara", "ASSASSIN": "Tudung", "ARCHER": "Bandana"}, "ARMOR": {"MAGE": "Jubah", "CLERIC": "Jubah", "ASSASSIN": "Baju Kulit", "ARCHER": "Baju Kulit"},
	"PAULDRON": {"MAGE": "Selempang Bahu", "CLERIC": "Selempang Bahu"}, "GLOVES": {"KNIGHT": "Gauntlet", "SWORDSMAN": "Gauntlet"}, "SHIELD": {"KNIGHT": "Perisai", "ARCHER": "Tabung Panah", "MAGE": "Orb", "CLERIC": "Orb"}}
const SLOT_ICONS := {"HEAD": "eq_helm", "PAULDRON": "eq_pauldron", "ARMOR": "eq_plate", "GLOVES": "eq_gauntlet", "BOOTS": "eq_boots", "WINGS": "eq_wing", "WEAPON": "eq_sword", "SHIELD": "eq_shield",
	"ACCESSORY": "eq_necklace", "EARRING": "eq_earring", "RING": "eq_ring", "RING2": "eq_ring"}
const ICON_CLASS := {"HEAD": {"MAGE": "eq_hat", "CLERIC": "eq_circlet", "ASSASSIN": "eq_hood", "ARCHER": "eq_bandana"}, "ARMOR": {"MAGE": "eq_robe", "CLERIC": "eq_robe", "ASSASSIN": "eq_leather", "ARCHER": "eq_leather"},
	"PAULDRON": {"MAGE": "eq_mantle", "CLERIC": "eq_mantle", "ASSASSIN": "eq_mantle", "ARCHER": "eq_mantle"}, "GLOVES": {"MAGE": "eq_gloves", "CLERIC": "eq_gloves", "ASSASSIN": "eq_gloves", "ARCHER": "eq_gloves"},
	"WEAPON": {"MAGE": "eq_staff", "CLERIC": "eq_mace", "ASSASSIN": "eq_dagger", "ARCHER": "eq_bow"}, "SHIELD": {"MAGE": "eq_orb", "CLERIC": "eq_orb", "ARCHER": "eq_quiver"}}

func slot_name(slot: String) -> String:
	return t(str((SLOT_CLASS.get(slot, {}) as Dictionary).get(str(session.get("cls", "")), SLOT_NAMES.get(slot, slot))))

func slot_icon(slot: String) -> String:
	return str((ICON_CLASS.get(slot, {}) as Dictionary).get(str(session.get("cls", "")), SLOT_ICONS.get(slot, "eq_ring")))

## Nama kelas pemain; full = Hidden Class beserta kelas dasarnya.
func job_name(p: Node, full := false) -> String:
	var n := str(session.get("rankName", p.get("cls")))
	var cl := str(session.get("classes", ""))
	return "%s - %s" % [n, cl] if full and cl != "" else n

func item_name(id: String) -> String:
	return str(names.get(id, id))

## Ikon menurut tipe perlengkapan ("eq_staff", "eq_robe", ...) dari sesi; kosong = tidak diketahui.
var _gear_icons := {}
func gear_icon(id: String) -> String:
	if id == "":
		return ""
	if not _gear_icons.has(id):
		for g in session.get("gear", []):
			if g is Dictionary and g.has("icon"):
				_gear_icons[str(g.get("id", ""))] = str(g["icon"])
		var dr = session.get("drops", {})
		if dr is Dictionary:
			for k in dr:
				if dr[k] is Dictionary and dr[k].has("icon"):
					_gear_icons[str(k)] = str(dr[k]["icon"])
		if not _gear_icons.has(id):
			return ""
	return str(_gear_icons[id])

## Space Ring (tas kedua). Barang tetap terdaftar di tas / perlengkapan; ring["ids"] mencatat mana yang ada di cincin.
func ring() -> Dictionary:
	var r = session.get("ring", {})
	return r if r is Dictionary else {}

func ring_tier() -> int:
	return int(ring().get("tier", 0))

func in_ring(id: String) -> bool:
	return ring_tier() > 0 and (ring().get("ids", []) as Array).has(id)

func ring_cap() -> int:
	return int(ring().get("cap", 0)) if ring_tier() > 0 else 0

func ring_used() -> int:
	return _stored().filter(func(id): return in_ring(id)).size() if ring_tier() > 0 else 0

## Tempat untuk barang baru: sama seperti aturan launcher (tempat utama dulu, lalu yang masih kosong).
func place_new(id: String) -> void:
	if ring_tier() > 0 and not in_ring(id) and ring_used() < ring_cap() and (str(ring().get("store", "BAG")) == "RING" or bag_used() >= bag_cap()):
		(session["ring"]["ids"] as Array).append(id)

## Id semua barang yang memakan tempat.
func _stored() -> Array:
	var worn: Array = (session.get("equipped", {}) as Dictionary).values()
	var out := []
	for it in session.get("gear", []):
		if it is Dictionary and not worn.has(str(it.get("id", ""))):
			out.append(str(it.get("id", "")))
	for id in bag:
		if int(bag[id].get("n", 0)) > 0:
			out.append(str(id))
	return out

func bag_remove(id: String, n: int) -> bool:
	var have := int(bag.get(id, {}).get("n", 0))
	if n <= 0 or have < n:
		return false
	if have == n:
		bag.erase(id)
	else:
		bag[id]["n"] = have - n
	report_event({"bag": {"id": id, "n": -n}})
	return true

## Slot tas terpakai: perlengkapan yang tidak dipakai + tumpukan barang.
func bag_used() -> int:
	return _stored().filter(func(id): return not in_ring(id)).size()

func bag_cap() -> int:
	return int(session.get("bagCap", 60))

## Barang tertunda karena tas penuh: {id: {"k": "GEAR"|"BAG", "n"}}. Tersimpan sampai diambil atau diabaikan.
var loot_new := ""

func loot() -> Dictionary:
	if not (state.get("loot") is Dictionary):
		state["loot"] = {}
	return state["loot"]

func loot_add(id: String, kind: String, n := 1) -> void:
	var l := loot()
	if kind == "GEAR" and l.has(id):
		return
	l[id] = {"k": kind, "n": int(l.get(id, {}).get("n", 0)) + n}
	loot_new = id
	save_state()

func loot_drop(id: String) -> void:
	loot().erase(id)
	save_state()

## Muat di tas? Tumpukan yang sudah ada tidak memakan slot baru.
func bag_fits(id: String, kind := "BAG") -> bool:
	return kind == "BAG" and bag.has(id) or bag_used() < bag_cap() or ring_used() < ring_cap()

## false = tas penuh, barang masuk daftar tertunda.
func bag_add(id: String, n: int) -> bool:
	if n <= 0:
		return true
	if not bag_fits(id):
		loot_add(id, "BAG", n)
		return false
	if bag.has(id):
		bag[id]["n"] = int(bag[id]["n"]) + n
	else:
		place_new(id)
		bag[id] = {"name": item_name(id), "n": n}
	report_event({"bag": {"id": id, "n": n}})
	return true

func t(s: String) -> String:
	if lang == "en" and not EN.has(s) and s.begins_with("Villa ") and s.substr(6).is_valid_int():
		return s
	if lang == "en" and not EN.has(s) and s.begins_with("Kamar ") and s.substr(6).is_valid_int():
		return "Room " + s.substr(6)
	if lang == "en" and EN.has(s):
		return EN[s]
	return s

## NPC contoh untuk uji di desktop / CI.
func _demo_npcs() -> Dictionary:
	var out := {}
	var roles := [["elder", "Tetua Aldric", "CLERIC"], ["ROLE:SMITH", "Pandai Besi Brom", "KNIGHT"], ["ROLE:ALCHEMIST", "Alkemis Mira", "MAGE"], ["ROLE:MERCHANT", "Saudagar Fenn", "ARCHER"], ["ROLE:STABLE", "Tara", "ARCHER"],
		["ROLE:GUARD", "Penjaga Gerbang", "KNIGHT"], ["ROLE:GUIDE", "Pemandu Yui", "CLERIC"], ["ROLE:CLASS", "Guru Kelas Heath", "KNIGHT"], ["ROLE:TELEPORT", "Penjaga Kristal", "MAGE"], ["ROLE:TAVERN", "Greta", "CLERIC"],
		["ROLE:BANK", "Matron Clara", "CLERIC"], ["ROLE:AUCTION", "Juru Lelang Arya", "ARCHER"], ["ROLE:MAIL", "Kurir Pip", "ARCHER"], ["ROLE:TEMPLE", "Aurelia", "CLERIC"], ["farmer", "Petani Rowan", "ARCHER"], ["hunter", "Pemburu Kael", "SWORDSMAN"], ["mayor_town", "Walikota Aldo", "ARCHER"], ["master_swordsman", "Garran", "SWORDSMAN"], ["board_town", "Papan Quest", "ARCHER"]]
	var looks := [{"hair": "E8C66A", "gender": "FEMALE", "style": "LONG", "outfit": "2E5E3A"}, {"hair": "5D3A1A", "gender": "MALE", "style": "SHORT", "outfit": "8E1B1B"}, {"hair": "2F6FD6", "gender": "FEMALE", "style": "TWIN_TAILS", "outfit": "5B2A86"}, {"hair": "C9CED6", "gender": "MALE", "style": "SPIKY", "outfit": "1E3A6B"}]
	for c in ["TOWN", "PORT", "SYLVARIA", "FORTRESS", "URBUS", "ARCHOS", "TIDEWATER", "TAMBORA", "DAHA", "SARANJANA"] + Array(load("res://scripts/village.gd").VILLAGES.keys()):
		var l := []
		for i in roles.size():
			var rid: String = roles[i][0]
			l.append({"id": "mayor_" + str(c).to_lower() if rid == "mayor_town" else rid, "name": roles[i][1], "title": "Layanan", "cls": roles[i][2], "look": looks[i % 4], "board": str(roles[i][0]).begins_with("board")})
		out[c] = l
	out["PLAINS"] = [{"id": "camp_plains", "name": "Mira", "title": "Penjaga Kemah", "cls": "ARCHER", "look": looks[0], "board": false}]
	return out

## Pet contoh untuk uji di desktop / CI.
func _demo_pets() -> Array:
	var out := []
	for e in [["pixie", "Pixie", "FAIRY", "Common", "B0BEC5"], ["kit", "Ember Kit", "FOX", "Rare", "42A5F5"], ["pup", "Storm Pup", "WOLF", "Rare", "42A5F5"], ["jelly", "Jelly Slime", "SLIME", "Common", "B0BEC5"],
			["owl", "Sage Owl", "OWL", "Epic", "AB47BC"], ["phoenix", "Phoenix Chick", "PHOENIX", "Legendary", "FFA726"], ["drake", "Baby Drake", "DRAGON", "Myth", "EF5350"]]:
		out.append({"id": e[0], "name": e[1], "kind": e[2], "desc": e[3] + " · AGI +2", "quality": e[3], "qcol": e[4], "lv": 13, "exp": 120, "expNext": 365, "stage": 1, "stages": 3,
			"atk0": 24, "buff0": 2, "buffStat": "AGI", "evoLv": 10, "gear": ["collar_leather"] if e[0] == "kit" else [], "slots": ["demo_fire", "demo_spirit"],
			"skills": [{"id": "demo_fire", "name": "Api Rubah", "type": "ATTACK", "power": 1.8, "cd": 5, "lv": 1, "icon": "fire", "col": "FF7043", "desc": "Bola api ke satu monster."},
				{"id": "demo_trick", "name": "Tipuan Ekor", "type": "STUN", "power": 1.0, "cd": 14, "lv": 5, "icon": "vanish", "col": "FFAB91", "desc": "Mengecoh satu monster: pusing 1,5 detik."},
				{"id": "demo_spirit", "name": "Semangat Rubah", "type": "ATK_UP", "power": 0.1, "cd": 24, "lv": 12, "icon": "rage", "col": "FF8A65", "desc": "ATK kamu +10% selama 10 detik."},
				{"id": "demo_nine", "name": "Sembilan Api", "type": "AREA", "power": 2.5, "cd": 17, "lv": 25, "icon": "fireball", "col": "FF7043", "desc": "Sembilan nyala api di sekitar target."}]})
	return out

func report_event(d: Dictionary) -> void:
	if plugin:
		plugin.call("reportKill", JSON.stringify(d))

func report_visit(city: String) -> void:
	if plugin:
		plugin.call("reportKill", JSON.stringify({"visit": city}))

func report_kill(d: Dictionary) -> void:
	if plugin:
		plugin.call("reportKill", JSON.stringify(d))

## Catat titik terakhir; dipakai saat dunia dibuka lagi setelah diminimalkan.
func save_spot(d: Dictionary) -> void:
	# has_method() selalu false untuk plugin Android (JNISingleton), jadi jangan dipakai di sini
	if plugin and not smoke:
		plugin.call("saveSpot", JSON.stringify(d))

## Keluar dari dunia 3D. goto = area/kota tujuan di launcher ("" = kembali ke tempat semula).
func exit_world(goto: String = "") -> void:
	if plugin:
		plugin.call("exitWorld", JSON.stringify({"goto": goto}))
	else:
		get_tree().quit()

func vibrate(ms: int) -> void:
	if ms <= 12:
		Snd.play("ui_tap", null, -8.0)
	var st = state.get("settings")
	if st is Dictionary and st.get("vibrate", true) == false:
		return
	if plugin and not smoke:
		plugin.call("vibrate", ms)
