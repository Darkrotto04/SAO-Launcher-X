package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

/**
 * KILL / GATHER: kalahkan / kumpulkan di field. MEET: temui NPC [QuestDef.targetId].
 * DELIVER: antar barang/surat ke NPC target. FIND: cari benda di titik pencarian open world.
 */
enum class QuestType { KILL, GATHER, MEET, DELIVER, FIND }

/** Kelas barang: Potion = HP, Ether = MP, Elixir = HP & MP, Tonik = buff sementara, Material = bahan, Space = Space Ring (tas kedua), Food = masakan sendiri. */
enum class GoodKind { POTION, ETHER, ELIXIR, TONIC, MATERIAL, SPACE, SCROLL, FOOD }

@Immutable
data class GoodDef(
    val id: String,
    val name: String,
    val kind: GoodKind,
    /** Harga beli di Shop (0 = tidak dijual). */
    val buyPrice: Long,
    val sellPrice: Long,
    val description: String,
    /** Bagian HP / MP yang dipulihkan (0.4 = 40%). */
    val hp: Float = 0f,
    val mp: Float = 0f,
    /** Buff ATK / DEF selama [BagItems.TONIC_SECONDS]. */
    val atk: Float = 0f,
    val def: Float = 0f,
    val minLevel: Int = 1,
    val color: Long = 0xFFB0BEC5,
    /** Lama buff (detik). Barang sejenis dengan tingkat lebih tinggi berlaku lebih kuat dan lebih lama. */
    val secs: Int = 300,
) {
    val consumable: Boolean get() = kind != GoodKind.MATERIAL && kind != GoodKind.SPACE && kind != GoodKind.SCROLL
}

/** Material & consumable di tas. */
object BagItems {
    const val HP_POTION = "hp_potion"
    const val MP_POTION = "mp_potion"
    const val REVIVE_SCROLL = "revive_scroll"
    const val HERB = "herb"
    const val COPPER_ORE = "copper_ore"
    const val TONIC_SECONDS = 300

    val goods: List<GoodDef> = listOf(
        GoodDef(HP_POTION, "HP Potion", GoodKind.POTION, 40, 10, "Memulihkan 40% HP.", hp = 0.4f, color = 0xFFFF5277),
        GoodDef("hi_potion", "Hi-Potion", GoodKind.POTION, 180, 45, "Memulihkan 60% HP.", hp = 0.6f, minLevel = 10, color = 0xFFFF1744),
        GoodDef("mega_potion", "Mega Potion", GoodKind.POTION, 600, 150, "Memulihkan 80% HP.", hp = 0.8f, minLevel = 30, color = 0xFFD50000),
        GoodDef("x_potion", "X-Potion", GoodKind.POTION, 1_800, 450, "Memulihkan seluruh HP.", hp = 1f, minLevel = 60, color = 0xFFB71C1C),
        GoodDef(MP_POTION, "Ether", GoodKind.ETHER, 50, 12, "Memulihkan 50% MP.", mp = 0.5f, color = 0xFF64B5F6),
        GoodDef("hi_ether", "Hi-Ether", GoodKind.ETHER, 260, 65, "Memulihkan 75% MP.", mp = 0.75f, minLevel = 15, color = 0xFF2979FF),
        GoodDef("turbo_ether", "Turbo Ether", GoodKind.ETHER, 1_200, 300, "Memulihkan seluruh MP.", mp = 1f, minLevel = 45, color = 0xFF304FFE),
        GoodDef("elixir", "Elixir", GoodKind.ELIXIR, 2_500, 625, "Memulihkan 50% HP dan MP.", hp = 0.5f, mp = 0.5f, minLevel = 25, color = 0xFFFFD54F),
        GoodDef("megalixir", "Megalixir", GoodKind.ELIXIR, 9_000, 2_250, "Memulihkan seluruh HP dan MP.", hp = 1f, mp = 1f, minLevel = 70, color = 0xFFFFAB00),
        GoodDef("tonic_atk", "Tonik Kekuatan", GoodKind.TONIC, 800, 200, "ATK +12% selama 5 menit.", atk = 0.12f, minLevel = 12, color = 0xFFFF7043),
        GoodDef("tonic_def", "Tonik Baja", GoodKind.TONIC, 800, 200, "DEF +15% selama 5 menit.", def = 0.15f, minLevel = 12, color = 0xFF90A4AE),
        GoodDef("tonic_atk2", "Tonik Kekuatan II", GoodKind.TONIC, 3_200, 800, "ATK +18% selama 10 menit.", atk = 0.18f, minLevel = 40, color = 0xFFFF5722, secs = 600),
        GoodDef("tonic_def2", "Tonik Baja II", GoodKind.TONIC, 3_200, 800, "DEF +22% selama 10 menit.", def = 0.22f, minLevel = 40, color = 0xFF607D8B, secs = 600),
        GoodDef("tonic_atk3", "Tonik Kekuatan III", GoodKind.TONIC, 12_000, 3_000, "ATK +25% selama 15 menit.", atk = 0.25f, minLevel = 90, color = 0xFFD84315, secs = 900),
        GoodDef("tonic_def3", "Tonik Baja III", GoodKind.TONIC, 12_000, 3_000, "DEF +30% selama 15 menit.", def = 0.30f, minLevel = 90, color = 0xFF455A64, secs = 900),
        GoodDef(REVIVE_SCROLL, "Revive Scroll", GoodKind.SCROLL, 3_000, 750, "Bangkit di tempat saat tumbang, dengan HP dan MP penuh.", color = 0xFFFFE082),
        GoodDef(HERB, "Herbal", GoodKind.MATERIAL, 0, 15, "Tanaman obat dari padang."),
        GoodDef(COPPER_ORE, "Bijih Tembaga", GoodKind.MATERIAL, 0, 25, "Bahan tempa dasar."),
        GoodDef("boar_hide", "Kulit Babi Hutan", GoodKind.MATERIAL, 0, 12, "Drop Wild Boar."),
        GoodDef("slime_jelly", "Jeli Slime", GoodKind.MATERIAL, 0, 10, "Drop Blue Slime."),
        GoodDef("wolf_fang", "Taring Serigala", GoodKind.MATERIAL, 0, 30, "Drop Dire Wolf."),
        GoodDef("hornet_stinger", "Sengat Tawon", GoodKind.MATERIAL, 0, 40, "Drop Giant Hornet."),
        GoodDef("kobold_badge", "Lencana Kobold", GoodKind.MATERIAL, 0, 60, "Drop Kobold Scout."),
        GoodDef("treant_branch", "Ranting Treant", GoodKind.MATERIAL, 0, 90, "Drop Little Treant."),
        GoodDef("chief_crown", "Mahkota Chieftain", GoodKind.MATERIAL, 0, 1_500, "Drop langka Kobold Chieftain."),
        GoodDef("iron_ore", "Bijih Besi", GoodKind.MATERIAL, 0, 45, "Bahan tempa. Drop kobold, atau tambang di Floor 2."),
        GoodDef("mithril_ore", "Bijih Mithril", GoodKind.MATERIAL, 0, 140, "Bahan tempa. Drop Taurus dan kalajengking, atau tambang di Floor 2 dan 3."),
        GoodDef("adamant_ore", "Bijih Adamant", GoodKind.MATERIAL, 0, 360, "Bahan tempa. Drop gargoyle, golem, dan peri gelap, atau tambang di Floor 3."),
        GoodDef("celestial_ore", "Bijih Celestial", GoodKind.MATERIAL, 0, 900, "Bahan tempa. Drop monster laut Floor 4 dan garuda, atau tambang di Floor 4 dan 5."),
        GoodDef("dragon_bone", "Tulang Naga", GoodKind.MATERIAL, 0, 2000, "Bahan tempa. Drop golem pasir dan buto, atau tambang di Floor 5."),
        GoodDef("star_iron", "Besi Meteor", GoodKind.MATERIAL, 0, 4200, "Bahan tempa. Drop monster api Floor 6, atau tambang di Floor 6."),
        GoodDef("primal_core", "Inti Purba", GoodKind.MATERIAL, 0, 9000, "Bahan tempa tertinggi. Drop dwarapala, magma, dan final boss."),
        GoodDef("leather", "Kulit Tebal", GoodKind.MATERIAL, 0, 60, "Bahan tempa. Drop serigala, banteng, kadal, dan kura-kura."),
        GoodDef("silk", "Benang Sutra", GoodKind.MATERIAL, 0, 80, "Bahan tempa. Drop laba-laba, roh, dan wayang."),
        GoodDef("ruby", "Batu Ruby", GoodKind.MATERIAL, 80000, 15000, "Batu enhance. Tiap buah menaikkan peluang +14% untuk menuju +8 ke atas.", color = 0xFFFF3B4E),
        GoodDef("opal", "Batu Opal", GoodKind.MATERIAL, 220000, 40000, "Batu enhance. Peluang +9% tiap buah, dan level senjata tidak turun saat gagal.", color = 0xFFB8F0FF),
        GoodDef("rice", "Beras", GoodKind.MATERIAL, 20, 4, "Bahan masak."),
        GoodDef("egg", "Telur", GoodKind.MATERIAL, 25, 5, "Bahan masak. Drop kadal dan garuda."),
        GoodDef("spice", "Rempah", GoodKind.MATERIAL, 35, 7, "Bahan masak. Drop nepenthes."),
        GoodDef("honey", "Madu", GoodKind.MATERIAL, 45, 9, "Bahan masak. Drop Giant Hornet."),
        GoodDef("mushroom", "Jamur", GoodKind.MATERIAL, 30, 6, "Bahan masak. Drop treant dan katak."),
        GoodDef("meat", "Daging Segar", GoodKind.MATERIAL, 70, 14, "Bahan masak. Drop banteng, buto, dan komodo."),
        GoodDef("fish", "Ikan Segar", GoodKind.MATERIAL, 60, 12, "Bahan masak. Drop monster laut."),
        GoodDef("food_telur", "Telur Madu", GoodKind.FOOD, 0, 40, "Memulihkan 50% HP. DEF +4% selama 10 menit.", hp = 0.5f, def = 0.04f, minLevel = 1, color = 0xFFFFCC66, secs = 600),
        GoodDef("food_jamur", "Tumis Jamur", GoodKind.FOOD, 0, 55, "Memulihkan 50% HP. ATK +4% selama 10 menit.", hp = 0.5f, atk = 0.04f, minLevel = 1, color = 0xFFD7A86E, secs = 600),
        GoodDef("drink_teh", "Teh Herbal", GoodKind.FOOD, 0, 45, "Memulihkan seluruh MP.", mp = 1f, minLevel = 1, color = 0xFFB5E08A, secs = 600),
        GoodDef("food_goreng", "Nasi Goreng", GoodKind.FOOD, 0, 70, "Memulihkan 70% HP. ATK +7% selama 15 menit.", hp = 0.7f, atk = 0.07f, minLevel = 1, color = 0xFFFFB04A, secs = 900),
        GoodDef("food_sup", "Sup Ikan", GoodKind.FOOD, 0, 110, "Memulihkan seluruh HP. DEF +9% selama 15 menit.", hp = 1f, def = 0.09f, minLevel = 1, color = 0xFF8FD0F0, secs = 900),
        GoodDef("food_sate", "Sate Bumbu", GoodKind.FOOD, 0, 170, "Memulihkan seluruh HP. ATK +11% selama 20 menit.", hp = 1f, atk = 0.11f, minLevel = 20, color = 0xFFE08040, secs = 1200),
        GoodDef("drink_jamu", "Jamu Kuat", GoodKind.FOOD, 0, 120, "Memulihkan seluruh MP. ATK +5% dan DEF +6% selama 20 menit.", mp = 1f, atk = 0.05f, def = 0.06f, minLevel = 20, color = 0xFFE8B030, secs = 1200),
        GoodDef("food_rendang", "Rendang Raja", GoodKind.FOOD, 0, 330, "Memulihkan seluruh HP. ATK +16% dan DEF +8% selama 30 menit.", hp = 1f, atk = 0.16f, def = 0.08f, minLevel = 40, color = 0xFFB0603A, secs = 1800),
        GoodDef("food_gulai", "Gulai Naga", GoodKind.FOOD, 0, 1600, "Memulihkan seluruh HP. ATK +22% dan DEF +12% selama 30 menit.", hp = 1f, atk = 0.22f, def = 0.12f, minLevel = 80, color = 0xFFFF8A3A, secs = 1800),
        GoodDef("food_tumpeng", "Tumpeng Agung", GoodKind.FOOD, 0, 620, "Memulihkan seluruh HP dan MP. ATK +25% dan DEF +18% selama 45 menit.", hp = 1f, mp = 1f, atk = 0.25f, def = 0.18f, minLevel = 100, color = 0xFFFFD54F, secs = 2700),
        GoodDef("space_ring_1", "Space Ring I", GoodKind.SPACE, 5_000_000, 2_000_000, "Tas kedua sebesar 2x tas biasa. Senjata bisa ikut disembunyikan di dalamnya.", minLevel = 100, color = 0xFF4DD0E1),
        GoodDef("space_ring_2", "Space Ring II", GoodKind.SPACE, 20_000_000, 8_000_000, "Tas kedua sebesar 3x tas biasa. Senjata bisa ikut disembunyikan di dalamnya.", minLevel = 120, color = 0xFF7986CB),
        GoodDef("space_ring_3", "Space Ring III", GoodKind.SPACE, 60_000_000, 24_000_000, "Tas kedua sebesar 4x tas biasa. Senjata bisa ikut disembunyikan di dalamnya.", minLevel = 145, color = 0xFFBA68C8),
        GoodDef("space_ring_4", "Space Ring IV", GoodKind.SPACE, 150_000_000, 60_000_000, "Tas kedua sebesar 5x tas biasa. Senjata bisa ikut disembunyikan di dalamnya.", minLevel = 170, color = 0xFFFFD54F),
    )
    private val byId = goods.associateBy { it.id }

    fun get(id: String): GoodDef? = byId[id]

    val names: Map<String, String> = goods.associate { it.id to it.name }

    /** Drop bahan per monster: id monster → daftar (id bahan, peluang). */
    val monsterMaterial: Map<String, List<Pair<String, Float>>> = mapOf(
        "boar" to listOf("boar_hide" to 0.6f, "leather" to 0.25f),
        "slime" to listOf("slime_jelly" to 0.6f),
        "wolf" to listOf("wolf_fang" to 0.5f, "leather" to 0.35f),
        "hornet" to listOf("hornet_stinger" to 0.5f, "honey" to 0.35f),
        "kobold" to listOf("kobold_badge" to 0.45f, "iron_ore" to 0.3f),
        "treant" to listOf("treant_branch" to 0.5f, "mushroom" to 0.35f, "silk" to 0.15f),
        "chief" to listOf("chief_crown" to 0.5f, "iron_ore" to 0.8f),
        "bull" to listOf("leather" to 0.45f, "meat" to 0.5f),
        "toad" to listOf("mushroom" to 0.45f, "silk" to 0.25f),
        "lizard" to listOf("leather" to 0.5f, "egg" to 0.35f, "iron_ore" to 0.3f),
        "scorpion" to listOf("mithril_ore" to 0.3f, "iron_ore" to 0.3f),
        "taurus" to listOf("mithril_ore" to 0.4f, "leather" to 0.3f),
        "taurus_king" to listOf("mithril_ore" to 1f, "ruby" to 0.25f),
        "nepenthes" to listOf("spice" to 0.45f, "silk" to 0.35f),
        "wisp" to listOf("silk" to 0.5f),
        "spider" to listOf("silk" to 0.6f),
        "gargoyle" to listOf("adamant_ore" to 0.35f, "mithril_ore" to 0.3f),
        "dark_elf" to listOf("adamant_ore" to 0.35f, "silk" to 0.3f),
        "golem" to listOf("adamant_ore" to 0.5f),
        "nerius" to listOf("adamant_ore" to 1f, "ruby" to 0.3f),
        "crab" to listOf("fish" to 0.4f, "celestial_ore" to 0.2f),
        "jelly" to listOf("silk" to 0.45f, "celestial_ore" to 0.15f),
        "turtle" to listOf("leather" to 0.5f, "celestial_ore" to 0.35f),
        "sahagin" to listOf("fish" to 0.5f, "celestial_ore" to 0.3f),
        "serpent" to listOf("fish" to 0.45f, "celestial_ore" to 0.35f),
        "thalassa" to listOf("celestial_ore" to 1f, "opal" to 0.25f),
        "wayang" to listOf("silk" to 0.5f, "celestial_ore" to 0.2f),
        "garuda" to listOf("egg" to 0.45f, "celestial_ore" to 0.35f),
        "lontar" to listOf("silk" to 0.5f, "dragon_bone" to 0.15f),
        "pasir" to listOf("dragon_bone" to 0.3f),
        "buto" to listOf("dragon_bone" to 0.35f, "meat" to 0.45f),
        "kala" to listOf("dragon_bone" to 1f, "opal" to 0.3f),
        "komodo" to listOf("leather" to 0.5f, "meat" to 0.45f, "star_iron" to 0.25f),
        "arwah" to listOf("silk" to 0.5f, "star_iron" to 0.15f),
        "banaspati" to listOf("star_iron" to 0.3f),
        "magma" to listOf("star_iron" to 0.4f, "primal_core" to 0.1f),
        "dwarapala" to listOf("primal_core" to 0.25f, "star_iron" to 0.3f),
        "malvegar" to listOf("primal_core" to 1f, "opal" to 0.4f),
    )

    val starter = mapOf(HP_POTION to 10, MP_POTION to 5)
}

/** Kelompok quest: cerita utama, cerita sampingan, dan cerita spesial (membuka Secret Job). */
enum class QuestCategory(val label: String, val short: String, val color: Long) {
    MAIN("Main Story", "UTAMA", 0xFFFFD54F),
    SIDE("Side Story", "SAMPINGAN", 0xFF4FC3F7),
    SPECIAL("Special Story", "SPESIAL", 0xFFB388FF),
}

@Immutable
data class QuestDef(
    val id: String,
    val title: String,
    val description: String,
    val type: QuestType,
    /** id monster (Bestiary) atau id node gather ("herb" / "ore"). */
    val targetId: String,
    val count: Int,
    val rewardExp: Long,
    val rewardCol: Long,
    val rewardItemId: String? = null,
    val rewardBag: Map<String, Int> = emptyMap(),
    /** Kunci NPC pemberi quest ("elder" = Tetua). */
    val giver: String = "elder",
    val minLevel: Int = 1,
    val category: QuestCategory = QuestCategory.SIDE,
    /** Quest yang harus selesai dulu (rantai Special Story). */
    val requires: String? = null,
    /** Lantai yang quest utamanya harus selesai dulu (0 = tidak ada syarat). */
    val needsFloor: Int = 0,
)

/** Kemajuan quest utama satu lantai di jalur bercabang (Floor 4-6): jumlah selesai dan progres quest berikutnya. */
data class TrackState(val done: Int = 0, val progress: Int = 0)

/** Quest yang sedang berjalan (utama atau sampingan). */
data class ActiveQuest(val def: QuestDef, val progress: Int, val main: Boolean) {
    val ready: Boolean get() = progress >= def.count
    val category: QuestCategory get() = if (main) QuestCategory.MAIN else def.category
}

/** NPC pemberi quest sampingan: kunci, nama, kota (nama enum WorldArea). */
/** [indoor] = tinggal di dalam rumah (temui dengan masuk ke rumahnya). */
data class QuestGiver(val key: String, val name: String, val city: String, val title: String, val indoor: Boolean = false)

/** Quest sampingan dari banyak NPC; satu NPC memberi beberapa quest. Maksimal 20 quest aktif. */
object SideQuests {
    const val MAX_ACTIVE = 20

    val givers = listOf(
        QuestGiver("farmer", "Petani Rowan", "TOWN", "Petani"),
        QuestGiver("hunter", "Pemburu Kael", "TOWN", "Pemburu"),
        QuestGiver("fisher", "Nelayan Dido", "PORT", "Nelayan"),
        QuestGiver("sailor", "Kelasi Rina", "PORT", "Kelasi"),
        QuestGiver("ranger", "Penjaga Lisel", "SYLVARIA", "Penjaga Hutan"),
        QuestGiver("herbalist", "Peracik Nim", "SYLVARIA", "Peracik"),
        QuestGiver("captain", "Kapten Bram", "FORTRESS", "Kapten"),
        QuestGiver("miner", "Penambang Dorn", "FORTRESS", "Penambang"),
        // Warga tambahan (sebagian tinggal di dalam rumah)
        QuestGiver("baker", "Tukang Roti Sela", "TOWN", "Tukang Roti", indoor = true),
        QuestGiver("scholar", "Cendekia Ivo", "TOWN", "Cendekia", indoor = true),
        QuestGiver("granny", "Nenek Hana", "TOWN", "Warga", indoor = true),
        QuestGiver("cadet", "Kadet Rio", "TOWN", "Kadet Garda"),
        QuestGiver("shipwright", "Tukang Kapal Gus", "PORT", "Tukang Kapal", indoor = true),
        QuestGiver("cook", "Koki Mara", "PORT", "Koki", indoor = true),
        QuestGiver("urchin", "Anak Pasar Tio", "PORT", "Anak Pasar"),
        QuestGiver("armorer", "Penempa Zirah Vik", "FORTRESS", "Penempa", indoor = true),
        QuestGiver("medic", "Tabib Elsa", "FORTRESS", "Tabib", indoor = true),
        QuestGiver("scout", "Pengintai Rook", "FORTRESS", "Pengintai"),
        QuestGiver("weaver", "Penenun Ilya", "SYLVARIA", "Penenun", indoor = true),
        QuestGiver("bard", "Penyair Fen", "SYLVARIA", "Penyair", indoor = true),
        QuestGiver("seer", "Peramal Oona", "SYLVARIA", "Peramal"),
        // Penjaga Hidden Class: tampil sebagai warga biasa, tanpa tanda quest (lihat HiddenTales)
        QuestGiver("darkknight", "Pengembara Zarek", "FORTRESS", "Pengembara"),
        QuestGiver("hc_aegis", "Peziarah Seraphina", "TOWN", "Peziarah"),
        QuestGiver("hc_chrono", "Pencatat Pasang Vaelen", "PORT", "Pencatat Pasang"),
        QuestGiver("hc_night", "Pengelana Kuroe", "SYLVARIA", "Pengelana"),
        QuestGiver("hc_weaver", "Penyalin Naskah Aldric", "DAHA", "Penyalin Naskah"),
        QuestGiver("hc_valkyrie", "Penjaga Angin Freya", "SARANJANA", "Penjaga Angin"),
        // Walikota tiap kota (rumah walikota) & papan quest di alun-alun
        QuestGiver("mayor_town", "Walikota Aldo", "TOWN", "Walikota"),
        QuestGiver("mayor_port", "Walikota Ilse", "PORT", "Walikota"),
        QuestGiver("mayor_sylvaria", "Walikota Faelan", "SYLVARIA", "Walikota"),
        QuestGiver("mayor_fortress", "Walikota Brannoc", "FORTRESS", "Walikota"),
        QuestGiver("board_town", "Papan Quest", "TOWN", "Papan Quest"),
        QuestGiver("board_port", "Papan Quest", "PORT", "Papan Quest"),
        QuestGiver("board_sylvaria", "Papan Quest", "SYLVARIA", "Papan Quest"),
        QuestGiver("board_fortress", "Papan Quest", "FORTRESS", "Papan Quest"),
        QuestGiver("board_archos", "Papan Pengumuman & Party", "ARCHOS", "Papan Quest"),
        QuestGiver("bounty_archos", "Penjaga Gerbang Brom", "ARCHOS", "Papan Buruan"),
        QuestGiver("board_daha", "Papan Titah Raja", "DAHA", "Papan Quest"),
        QuestGiver("bounty_daha", "Pemburu Waktu Ragil", "DAHA", "Papan Buruan"),
        QuestGiver("board_tambora", "Papan Balai Kota", "TAMBORA", "Papan Quest"),
        QuestGiver("bounty_tambora", "Pemburu Abu Lintang", "TAMBORA", "Papan Buruan"),
        QuestGiver("board_tide", "Papan Dermaga", "TIDEWATER", "Papan Quest"),
        QuestGiver("bounty_tide", "Pemburu Laut Marek", "TIDEWATER", "Papan Buruan"),
        // Raja dan ratu di istana kota besar
        QuestGiver("mayor_urbus", "Raja Balitung", "URBUS", "Raja Medang"),
        QuestGiver("mayor_archos", "Raja Hayam Wuruk", "ARCHOS", "Raja Wilwatikta"),
        QuestGiver("mayor_tidewater", "Dapunta Hyang", "TIDEWATER", "Raja Sriwijaya"),
        QuestGiver("mayor_daha", "Prabu Jayabaya", "DAHA", "Raja Daha"),
        QuestGiver("mayor_tambora", "Raja Muda Gafur", "TAMBORA", "Raja Tambora"),
        QuestGiver("mayor_saranjana", "Ratu Halus Saranjana", "SARANJANA", "Ratu Saranjana"),
        QuestGiver("board_saranjana", "Papan Cahaya", "SARANJANA", "Papan Quest"),
        // Kepala desa Floor 2-6
        QuestGiver("mayor_pohpitu", "Lurah Balitar", "POHPITU", "Kepala Desa"),
        QuestGiver("mayor_watugaluh", "Lurah Sindura", "WATUGALUH", "Kepala Desa"),
        QuestGiver("mayor_tamwlang", "Lurah Turyan", "TAMWLANG", "Kepala Desa"),
        QuestGiver("mayor_canggu", "Lurah Tirtajaya", "CANGGU", "Kepala Desa"),
        QuestGiver("mayor_simping", "Lurah Sumberjati", "SIMPING", "Kepala Desa"),
        QuestGiver("mayor_kudadu", "Lurah Macan Kuping", "KUDADU", "Kepala Desa"),
        QuestGiver("mayor_minanga", "Kepala Kampung Daeng Lohu", "MINANGA", "Kepala Desa"),
        QuestGiver("mayor_kotakapur", "Kepala Kampung Parra", "KOTAKAPUR", "Kepala Desa"),
        QuestGiver("mayor_muarajambi", "Kepala Kampung Atisa", "MUARAJAMBI", "Kepala Desa"),
        QuestGiver("mayor_pekat", "Lurah La Mada", "PEKAT", "Kepala Desa"),
        QuestGiver("mayor_sanggar", "Lurah Daeng Jie", "SANGGAR", "Kepala Desa"),
        QuestGiver("mayor_dompu", "Lurah La Hila", "DOMPU", "Kepala Desa"),
        QuestGiver("mayor_mamenang", "Lurah Jenggala", "MAMENANG", "Kepala Desa"),
        QuestGiver("mayor_hantang", "Lurah Panjalu", "HANTANG", "Kepala Desa"),
        QuestGiver("mayor_jaring", "Lurah Gajah Kuning", "JARING", "Kepala Desa"),
        // NPC kemah di open world (zona aman di sekitar pusat area)
        QuestGiver("camp_plains", "Pengelana Tomas", "PLAINS", "Kemah Pengelana"),
        QuestGiver("camp_lake", "Pemancing Lio", "LAKE", "Kemah Danau"),
        QuestGiver("camp_woods", "Pemburu Senja Vera", "WOODS", "Kemah Hutan"),
        QuestGiver("camp_mines", "Mandor Gareth", "MINES", "Kemah Tambang"),
        QuestGiver("camp_ruins", "Arkeolog Sefa", "RUINS", "Kemah Arkeolog"),
        QuestGiver("camp_hive", "Peternak Lebah Bo", "HIVE", "Kemah Peternak"),
        QuestGiver("camp_lair", "Prajurit Hask", "LAIR", "Pos Prajurit"),
    ) + JobTrials.masters.map { QuestGiver(it.key, it.name, it.city, "${it.title} · LV ${it.level}") }

    private fun hc(id: String, giver: String, n: Int, title: String, desc: String, target: String, count: Int, exp: Long, gold: Long, lv: Int) =
        QuestDef("$id$n", title, desc, QuestType.KILL, target, count, exp, gold, giver = giver, minLevel = lv, category = QuestCategory.SPECIAL, requires = if (n > 1) "$id${n - 1}" else null)

    private fun q(id: String, giver: String, title: String, desc: String, type: QuestType, target: String, n: Int, exp: Long, gold: Long, lv: Int = 1, bag: Map<String, Int> = emptyMap(), req: String? = null) =
        QuestDef(id, title, desc, type, target, n, exp, gold, rewardBag = bag, giver = giver, minLevel = lv, requires = req,
            category = if (giver.startsWith("mayor_")) QuestCategory.MAIN else QuestCategory.SIDE)

    /** Misi Kunci Lantai: baru ada setelah quest utama Floor 6 selesai; enam kunci membuka Floor 7. */
    private fun key(floor: Int, giver: String, title: String, desc: String, target: String, n: Int, exp: Long, gold: Long) =
        QuestDef("key_$floor", title, desc, QuestType.KILL, target, n, exp, gold, giver = giver, minLevel = 140, category = QuestCategory.MAIN, needsFloor = 6)

    val all = listOf(
        q("s_farm1", "farmer", "Babi Perusak Ladang", "Babi hutan merusak ladangku. Usir mereka di padang selatan.", QuestType.KILL, "boar", 5, 80, 120),
        q("s_farm2", "farmer", "Ramuan Panen", "Petikkan herbal untuk ramuan panen.", QuestType.GATHER, "herb", 5, 70, 100, bag = mapOf(BagItems.HP_POTION to 2)),
        q("s_farm3", "farmer", "Lendir di Kebun", "Slime biru menyumbat irigasi. Bersihkan!", QuestType.KILL, "slime", 6, 110, 160, lv = 2),
        q("s_hunt1", "hunter", "Taring Serigala", "Kalahkan Dire Wolf di Whisper Woods.", QuestType.KILL, "wolf", 5, 180, 220, lv = 3),
        q("s_hunt2", "hunter", "Sengat Berbisa", "Giant Hornet makin banyak. Kurangi jumlahnya.", QuestType.KILL, "hornet", 6, 240, 260, lv = 4),
        q("s_hunt3", "hunter", "Pengintai Kobold", "Kobold Scout mengintai jalan. Hadang mereka.", QuestType.KILL, "kobold", 6, 320, 360, lv = 5),
        q("s_fish1", "fisher", "Danau Tercemar", "Slime mengotori Danau Cermin. Bersihkan tepiannya.", QuestType.KILL, "slime", 8, 160, 240, lv = 2, bag = mapOf(BagItems.MP_POTION to 2)),
        q("s_fish2", "fisher", "Tawon Dermaga", "Hornet bersarang dekat danau. Usir mereka.", QuestType.KILL, "hornet", 8, 300, 320, lv = 4),
        q("s_sail1", "sailor", "Tembaga untuk Kapal", "Kapal butuh paku tembaga. Tambang bijih di Copper Hills.", QuestType.GATHER, "ore", 6, 200, 300, lv = 2),
        q("s_sail2", "sailor", "Bajak Laut Kobold", "Kobold mencuri muatan. Kalahkan mereka.", QuestType.KILL, "kobold", 8, 420, 480, lv = 6),
        q("s_rang1", "ranger", "Treant Gila", "Little Treant mengamuk. Tenangkan mereka.", QuestType.KILL, "treant", 4, 380, 420, lv = 6),
        q("s_rang2", "ranger", "Kawanan Serigala", "Kawanan Dire Wolf mendekati desa.", QuestType.KILL, "wolf", 8, 300, 300, lv = 4),
        q("s_herb1", "herbalist", "Daun Penyembuh", "Aku butuh banyak herbal untuk desa elf.", QuestType.GATHER, "herb", 8, 220, 260, lv = 3, bag = mapOf(BagItems.HP_POTION to 4)),
        q("s_herb2", "herbalist", "Racun Tawon", "Kumpulkan sengat dari Giant Hornet.", QuestType.KILL, "hornet", 6, 280, 300, lv = 4),
        q("s_capt1", "captain", "Garis Depan", "Pukul mundur pasukan Kobold.", QuestType.KILL, "kobold", 10, 600, 700, lv = 7),
        q("s_capt2", "captain", "Kepala Suku", "Tumbangkan Kobold Chieftain sekali lagi.", QuestType.KILL, "chief", 1, 900, 1200, lv = 9),
        q("s_mine1", "miner", "Tambang Benteng", "Benteng butuh bijih untuk senjata.", QuestType.GATHER, "ore", 10, 400, 500, lv = 5),
        q("s_mine2", "miner", "Akar Pengganggu", "Treant merusak terowongan tambang.", QuestType.KILL, "treant", 5, 520, 600, lv = 7),
        q("s_bake1", "baker", "Gandum Liar", "Petik herbal gandum liar untuk roti festival.", QuestType.GATHER, "herb", 6, 90, 140, bag = mapOf(BagItems.HP_POTION to 2)),
        q("s_bake2", "baker", "Pencuri Tepung", "Babi hutan menyerbu gudang tepung!", QuestType.KILL, "boar", 8, 140, 180, lv = 2),
        q("s_scho1", "scholar", "Sampel Lendir", "Aku meneliti Blue Slime. Kalahkan beberapa untuk sampel.", QuestType.KILL, "slime", 6, 150, 160, lv = 2),
        q("s_scho2", "scholar", "Batu Bertuliskan Rune", "Bijih tembaga menyimpan rune kuno. Bawakan untukku.", QuestType.GATHER, "ore", 6, 220, 240, lv = 3),
        q("s_gran1", "granny", "Ramuan Nenek", "Lututku sakit. Tolong petikkan herbal.", QuestType.GATHER, "herb", 4, 80, 120, bag = mapOf(BagItems.HP_POTION to 3)),
        q("s_gran2", "granny", "Serigala di Kebun", "Serigala menakuti ayam-ayamku.", QuestType.KILL, "wolf", 4, 200, 200, lv = 3),
        q("s_cade1", "cadet", "Latihan Pertama", "Uji pedangmu melawan Wild Boar bersamaku.", QuestType.KILL, "boar", 10, 160, 150),
        q("s_cade2", "cadet", "Patroli Hutan", "Bantu patroliku menghadang Dire Wolf.", QuestType.KILL, "wolf", 6, 260, 260, lv = 4),
        q("s_ship1", "shipwright", "Papan Lambung", "Kapal bocor! Aku butuh bijih untuk paku.", QuestType.GATHER, "ore", 8, 260, 340, lv = 3),
        q("s_ship2", "shipwright", "Tawon di Tiang Layar", "Giant Hornet bersarang di tiang layar.", QuestType.KILL, "hornet", 6, 320, 360, lv = 5),
        q("s_cook1", "cook", "Rempah Laut", "Herbal pantai untuk sup ikan istimewa.", QuestType.GATHER, "herb", 6, 180, 220, lv = 2, bag = mapOf(BagItems.MP_POTION to 2)),
        q("s_cook2", "cook", "Daging Babi Panggang", "Pesanan pesta! Buru Wild Boar.", QuestType.KILL, "boar", 10, 200, 260, lv = 2),
        q("s_urch1", "urchin", "Kucing Hilang… eh, Slime", "Slime menelan bolaku! Kalahkan mereka.", QuestType.KILL, "slime", 5, 120, 120),
        q("s_arm1", "armorer", "Bijih Zirah", "Zirah benteng butuh banyak bijih.", QuestType.GATHER, "ore", 12, 520, 640, lv = 6),
        q("s_arm2", "armorer", "Uji Zirah Baru", "Kalahkan Kobold untuk menguji zirah buatanku.", QuestType.KILL, "kobold", 10, 640, 700, lv = 8),
        q("s_med1", "medic", "Persediaan Tabib", "Prajurit terluka. Kumpulkan herbal penyembuh.", QuestType.GATHER, "herb", 10, 420, 460, lv = 5, bag = mapOf(BagItems.HP_POTION to 5)),
        q("s_scou1", "scout", "Mata-mata Kobold", "Kobold mengintai benteng dari dataran utara.", QuestType.KILL, "kobold", 8, 560, 620, lv = 7),
        q("s_scou2", "scout", "Penguasa Labirin", "Kalahkan Kobold Overlord di Labirin Kobold.", QuestType.KILL, "chief", 1, 1500, 2000, lv = 12),
        q("s_weav1", "weaver", "Benang Lendir", "Lendir slime jadi benang terbaik. Kumpulkan!", QuestType.KILL, "slime", 8, 260, 300, lv = 3),
        q("s_weav2", "weaver", "Pewarna Alami", "Herbal hutan untuk pewarna kain elf.", QuestType.GATHER, "herb", 8, 280, 300, lv = 3),
        q("s_bard1", "bard", "Lagu Serigala", "Laguku butuh kisah nyata: kalahkan Dire Wolf.", QuestType.KILL, "wolf", 8, 340, 360, lv = 4),
        q("s_bard2", "bard", "Balada Treant", "Kisah Treant Purba! Kalahkan Treant.", QuestType.KILL, "treant", 6, 520, 560, lv = 7),
        q("s_seer1", "seer", "Penglihatan Tawon", "Aku melihat kawanan Hornet dalam mimpiku.", QuestType.KILL, "hornet", 8, 380, 400, lv = 5),
        // ---------------- Walikota: rantai quest antar NPC (temui, antar, lalu bertarung) ----------------
        q("m_town1", "mayor_town", "Rapat Panen", "Temui Petani Rowan di Sunda Land dan dengarkan keluhannya soal ladang.", QuestType.MEET, "farmer", 1, 120, 150),
        q("m_town2", "mayor_town", "Lindungi Ladang", "Rowan benar: babi hutan menyerbu. Kalahkan 8 Wild Boar.", QuestType.KILL, "boar", 8, 200, 240, req = "m_town1"),
        q("m_town3", "mayor_town", "Surat untuk Pemburu", "Antar surat walikota kepada Pemburu Kael agar ia memimpin perburuan.", QuestType.DELIVER, "hunter", 1, 180, 200, lv = 3, req = "m_town2"),
        q("m_town4", "mayor_town", "Perburuan Besar", "Bersama Kael, usir 8 Dire Wolf dari Whisper Woods.", QuestType.KILL, "wolf", 8, 420, 460, lv = 4, req = "m_town3"),
        q("m_port1", "mayor_port", "Kabar dari Dermaga", "Temui Nelayan Dido: ada yang aneh di danau.", QuestType.MEET, "fisher", 1, 160, 180),
        q("m_port2", "mayor_port", "Bekal Kelasi", "Antar perbekalan kepada Kelasi Rina sebelum kapal berlayar.", QuestType.DELIVER, "sailor", 1, 220, 260, req = "m_port1"),
        q("m_port3", "mayor_port", "Muatan Dicuri", "Rina melapor muatan dicuri Kobold. Kalahkan 10 Kobold Scout.", QuestType.KILL, "kobold", 10, 520, 600, lv = 6, req = "m_port2"),
        q("m_port4", "mayor_port", "Utusan ke Benteng", "Antar laporan bajak laut kepada Kapten Bram di Benteng Tumapel.", QuestType.DELIVER, "captain", 1, 600, 700, lv = 7, req = "m_port3"),
        q("m_sylv1", "mayor_sylvaria", "Suara Hutan", "Temui Penjaga Lisel: pohon-pohon gelisah.", QuestType.MEET, "ranger", 1, 220, 240, lv = 3),
        q("m_sylv2", "mayor_sylvaria", "Ramuan Penenang", "Antar ramuan dari walikota kepada Peracik Nim.", QuestType.DELIVER, "herbalist", 1, 240, 260, lv = 3, req = "m_sylv1"),
        q("m_sylv3", "mayor_sylvaria", "Treant Mengamuk", "Tenangkan 6 Little Treant di Reruntuhan.", QuestType.KILL, "treant", 6, 560, 620, lv = 6, req = "m_sylv2"),
        q("m_sylv4", "mayor_sylvaria", "Ramalan Oona", "Temui Peramal Oona untuk menafsirkan pertanda.", QuestType.MEET, "seer", 1, 400, 420, lv = 6, req = "m_sylv3"),
        q("m_fort1", "mayor_fortress", "Laporan Tambang", "Temui Penambang Dorn soal terowongan yang runtuh.", QuestType.MEET, "miner", 1, 300, 320, lv = 5),
        q("m_fort2", "mayor_fortress", "Bijih Darurat", "Kumpulkan 10 bijih untuk menopang terowongan.", QuestType.GATHER, "ore", 10, 520, 560, lv = 5, req = "m_fort1"),
        q("m_fort3", "mayor_fortress", "Perintah ke Pengintai", "Antar perintah walikota kepada Pengintai Rook.", QuestType.DELIVER, "scout", 1, 420, 460, lv = 7, req = "m_fort2"),
        q("m_fort4", "mayor_fortress", "Gerbang Labirin", "Tumbangkan Kobold Overlord di Labirin Kobold (kesulitan apa saja).", QuestType.KILL, "chief", 1, 2200, 2600, lv = 12, req = "m_fort3"),
        // ---------------- Papan quest alun-alun: tugas kurir antar kota & perburuan ----------------
        q("b_town1", "board_town", "Dicari: Kurir", "Antar paket kepada Nelayan Dido di Pelabuhan Hujung Galuh.", QuestType.DELIVER, "fisher", 1, 260, 320),
        q("b_town2", "board_town", "Hama Slime", "Hadiah untuk 10 Blue Slime yang dibasmi.", QuestType.KILL, "slime", 10, 220, 260),
        q("b_town3", "board_town", "Herbal Pasar", "Pedagang butuh 8 herbal segar.", QuestType.GATHER, "herb", 8, 200, 240, bag = mapOf(BagItems.HP_POTION to 2)),
        q("b_port1", "board_port", "Surat ke Hutan", "Antar surat kepada Penjaga Lisel di Desa Tarik.", QuestType.DELIVER, "ranger", 1, 320, 380, lv = 3),
        q("b_port2", "board_port", "Sarang di Tiang", "Hadiah untuk 10 Giant Hornet.", QuestType.KILL, "hornet", 10, 380, 420, lv = 4),
        q("b_port3", "board_port", "Tembaga Murah", "Kumpulkan 8 bijih untuk galangan.", QuestType.GATHER, "ore", 8, 300, 340, lv = 3),
        q("b_sylv1", "board_sylvaria", "Pesan untuk Tetua", "Antar pesan para druid kepada Tetua di Sunda Land.", QuestType.DELIVER, "elder", 1, 300, 340, lv = 3),
        q("b_sylv2", "board_sylvaria", "Serigala Liar", "Hadiah untuk 10 Dire Wolf.", QuestType.KILL, "wolf", 10, 420, 460, lv = 4),
        q("b_fort1", "board_fortress", "Kiriman Senjata", "Antar pedang pesanan kepada Kadet Rio di Sunda Land.", QuestType.DELIVER, "cadet", 1, 360, 420, lv = 5),
        q("b_fort2", "board_fortress", "Pasukan Kobold", "Hadiah untuk 14 Kobold Scout.", QuestType.KILL, "kobold", 14, 700, 780, lv = 7),
        q("b_fort3", "board_fortress", "Batu untuk Tembok", "Kumpulkan 12 bijih untuk tembok benteng.", QuestType.GATHER, "ore", 12, 560, 620, lv = 6),
        // ---------------- Wilwatikta: papan pengumuman alun-alun & papan buruan gerbang selatan ----------------
        q("b_arch1", "board_archos", "Surat untuk Medang", "Antar dokumen dewan kota kepada Tetua Medang lewat kristal teleport.", QuestType.DELIVER, "elder", 1, 8_000, 5_000, lv = 50),
        q("b_arch2", "board_archos", "Ramuan Rimba", "Herbalist Sera butuh 12 herbal dari Floor 3.", QuestType.GATHER, "herb", 12, 9_000, 6_000, lv = 50, bag = mapOf(BagItems.HP_POTION to 10)),
        q("b_arch3", "board_archos", "Pemburu Roh", "Kalahkan 12 Roh Hutan yang mengganggu jalur dagang.", QuestType.KILL, "wisp", 12, 14_000, 8_000, lv = 53),
        q("h_arch1", "bounty_archos", "Buruan: Nepenthes", "Hadiah untuk 15 Nepenthes Raksasa di luar gerbang selatan.", QuestType.KILL, "nepenthes", 15, 16_000, 10_000, lv = 50),
        q("h_arch2", "bounty_archos", "Buruan: Laba-laba", "Hadiah untuk 15 Laba-laba Tebing.", QuestType.KILL, "spider", 15, 20_000, 12_000, lv = 54, req = "h_arch1"),
        q("h_arch3", "bounty_archos", "Buruan: Gargoyle", "Hadiah untuk 12 Gargoyle Batu.", QuestType.KILL, "gargoyle", 12, 24_000, 14_000, lv = 57, req = "h_arch2"),
        q("h_arch4", "bounty_archos", "Buruan: Golem Kristal", "Hadiah untuk 10 Golem Kristal.", QuestType.KILL, "golem", 10, 30_000, 18_000, lv = 60, req = "h_arch3"),
        q("b_tide1", "board_tide", "Kabar dari Laut", "Antar surat pelabuhan kepada Tetua lewat kristal teleport.", QuestType.DELIVER, "elder", 1, 30_000, 15_000, lv = 70),
        q("b_tide2", "board_tide", "Obat Asin", "Tabib dermaga butuh 15 herbal dari Floor 4.", QuestType.GATHER, "herb", 15, 34_000, 16_000, lv = 70, bag = mapOf(BagItems.HP_POTION to 15)),
        q("b_tide3", "board_tide", "Bijih untuk Jangkar", "Empu Corvo butuh 15 bijih untuk jangkar baru.", QuestType.GATHER, "ore", 15, 36_000, 17_000, lv = 72),
        q("h_tide1", "bounty_tide", "Buruan: Kepiting", "Hadiah untuk 20 Kepiting Karang.", QuestType.KILL, "crab", 20, 60_000, 28_000, lv = 70),
        q("h_tide2", "bounty_tide", "Buruan: Ubur-ubur", "Hadiah untuk 20 Ubur-ubur Arus.", QuestType.KILL, "jelly", 20, 66_000, 31_000, lv = 73, req = "h_tide1"),
        q("h_tide3", "bounty_tide", "Buruan: Sahagin", "Hadiah untuk 20 Prajurit Sahagin.", QuestType.KILL, "sahagin", 20, 76_000, 35_000, lv = 80, req = "h_tide2"),
        q("h_tide4", "bounty_tide", "Buruan: Ular Laut", "Hadiah untuk 15 Ular Laut.", QuestType.KILL, "serpent", 15, 90_000, 42_000, lv = 89, req = "h_tide3"),
        // ---------------- Quest utama dari raja dan ratu di istana ----------------
        q("r_urb1", "mayor_urbus", "Laporan Dua Desa", "Temui Lurah Desa Poh Pitu dan dengarkan keadaan ladang kerajaan.", QuestType.MEET, "mayor_pohpitu", 1, 5_000, 3_500, lv = 30),
        q("r_urb2", "mayor_urbus", "Jalan Dagang Medang", "Kalahkan 18 Prajurit Taurus yang menguasai jalan dagang.", QuestType.KILL, "taurus", 18, 12_000, 8_000, lv = 38, req = "r_urb1"),
        q("r_urb3", "mayor_urbus", "Tahta yang Terancam", "Tumbangkan Asterion di Labirin Taurus demi ketenteraman Medang.", QuestType.KILL, "taurus_king", 1, 26_000, 18_000, lv = 45, req = "r_urb2"),
        q("r_arc1", "mayor_archos", "Titah untuk Kudadu", "Antar titah raja kepada Lurah Desa Kudadu.", QuestType.DELIVER, "mayor_kudadu", 1, 14_000, 9_000, lv = 50),
        q("r_arc2", "mayor_archos", "Pagar Kota Raja", "Kalahkan 18 Peri Gelap yang mengintai Wilwatikta.", QuestType.KILL, "dark_elf", 18, 36_000, 21_000, lv = 61, req = "r_arc1"),
        q("r_arc3", "mayor_archos", "Sumpah Nusantara", "Tumbangkan Nerius di Labirin Akar dan satukan kembali rimba kerajaan.", QuestType.KILL, "nerius", 1, 80_000, 48_000, lv = 66, req = "r_arc2"),
        q("r_tid1", "mayor_tidewater", "Armada Minanga", "Antar perintah berlayar kepada Kepala Kampung Minanga.", QuestType.DELIVER, "mayor_minanga", 1, 40_000, 19_000, lv = 72),
        q("r_tid2", "mayor_tidewater", "Selat yang Aman", "Kalahkan 20 Prajurit Sahagin yang merompak kapal dagang.", QuestType.KILL, "sahagin", 20, 110_000, 50_000, lv = 84, req = "r_tid1"),
        q("r_tid3", "mayor_tidewater", "Laut Milik Semua", "Kalahkan 18 Ular Laut di jalur pelayaran Sriwijaya.", QuestType.KILL, "serpent", 18, 150_000, 68_000, lv = 92, req = "r_tid2"),
        q("r_dah1", "mayor_daha", "Tafsir Mimpi", "Temui Lurah Desa Mamenang; ia bermimpi sama dengan sang raja.", QuestType.MEET, "mayor_mamenang", 1, 45_000, 21_000, lv = 78),
        q("r_dah2", "mayor_daha", "Halaman yang Hilang", "Kalahkan 20 Kitab Lontar dan rebut kembali halaman ramalan.", QuestType.KILL, "lontar", 20, 135_000, 60_000, lv = 90, req = "r_dah1"),
        q("r_dah3", "mayor_daha", "Mesin Perang", "Hancurkan 20 Buto Roda sebelum mencapai gerbang Daha.", QuestType.KILL, "buto", 20, 210_000, 92_000, lv = 108, req = "r_dah2"),
        q("r_tam1", "mayor_tambora", "Yang Masih Hidup", "Temui Lurah Desa Dompu dan catat nama para pengungsi.", QuestType.MEET, "mayor_dompu", 1, 160_000, 70_000, lv = 122),
        q("r_tam2", "mayor_tambora", "Api di Bawah Istana", "Padamkan 22 Banaspati yang keluar dari bawah istana.", QuestType.KILL, "banaspati", 22, 340_000, 150_000, lv = 128, req = "r_tam1"),
        q("r_tam3", "mayor_tambora", "Penjaga yang Berkhianat", "Hancurkan 20 Dwarapala yang dirasuki Raja Abu.", QuestType.KILL, "dwarapala", 20, 470_000, 210_000, lv = 144, req = "r_tam2"),
        q("r_sar1", "mayor_saranjana", "Tamu dari Dunia Nyata", "Antar tanda persahabatan kepada Raja Muda di Kota Tambora.", QuestType.DELIVER, "mayor_tambora", 1, 380_000, 170_000, lv = 155),
        q("r_sar2", "mayor_saranjana", "Selubung yang Robek", "Kalahkan 25 Arwah Abu yang menembus selubung kota gaib.", QuestType.KILL, "arwah", 25, 620_000, 280_000, lv = 155, req = "r_sar1"),
        q("r_sar3", "mayor_saranjana", "Abu Terakhir", "Tumbangkan Malvegar yang bangkit kembali di Labirin Kenangan.", QuestType.KILL, "malvegar", 1, 1_200_000, 520_000, lv = 158, req = "r_sar2"),
        q("b_sar1", "board_saranjana", "Bunga Cahaya", "Kumpulkan 25 herbal untuk lentera Saranjana.", QuestType.GATHER, "herb", 25, 300_000, 130_000, lv = 155, bag = mapOf(BagItems.HP_POTION to 40)),
        q("b_sar2", "board_saranjana", "Emas Halus", "Kumpulkan 25 bijih untuk melapisi menara kota.", QuestType.GATHER, "ore", 25, 300_000, 130_000, lv = 155, bag = mapOf(BagItems.MP_POTION to 40)),
        // ---------------- Enam Kunci Lantai (syarat Floor 7) ----------------
        key(1, "mayor_town", "Kunci Sunda Land", "Kobold Overlord bangkit dan menelan kunci Floor 1. Kalahkan 3 kali.", "chief", 3, 300_000, 120_000),
        key(2, "mayor_urbus", "Kunci Medang", "Asterion merebut kunci Floor 2. Kalahkan 2 kali.", "taurus_king", 2, 400_000, 160_000),
        key(3, "mayor_archos", "Kunci Wilwatikta", "Nerius membelit kunci Floor 3 dengan akarnya. Kalahkan 2 kali.", "nerius", 2, 550_000, 220_000),
        key(4, "mayor_tidewater", "Kunci Sriwijaya", "Thalassa menyembunyikan kunci Floor 4 di dasar pasang. Kalahkan 2 kali.", "thalassa", 2, 750_000, 300_000),
        key(5, "mayor_daha", "Kunci Daha", "Batara Kala menelan kunci Floor 5. Kalahkan 2 kali.", "kala", 2, 950_000, 380_000),
        key(6, "mayor_tambora", "Kunci Tambora", "Malvegar menjaga kunci Floor 6 di tahta abunya. Kalahkan 2 kali.", "malvegar", 2, 1_300_000, 520_000),
        // Desa Floor 2-6
        q("v_pohpitu1", "mayor_pohpitu", "Kadal di Ladang Jagung", "Kadal batu menggali akar jagung kami. Usir 15 ekor.", QuestType.KILL, "lizard", 15, 7_000, 5_000, lv = 30),
        q("v_pohpitu2", "mayor_pohpitu", "Sesaji Candi", "Kumpulkan 8 herbal untuk sesaji di candi desa.", QuestType.GATHER, "herb", 8, 4_500, 3_200, lv = 30, bag = mapOf(BagItems.HP_POTION to 4)),
        q("v_pohpitu3", "mayor_pohpitu", "Benih untuk Watugaluh", "Antar benih jagung kepada Lurah Desa Watugaluh.", QuestType.DELIVER, "mayor_watugaluh", 1, 3_500, 2_500, lv = 30, req = "v_pohpitu1"),
        q("v_watugaluh1", "mayor_watugaluh", "Kalajengking di Pematang", "Petani takut turun ke sawah. Kalahkan 15 kalajengking.", QuestType.KILL, "scorpion", 15, 7_000, 5_000, lv = 33),
        q("v_watugaluh2", "mayor_watugaluh", "Mata Bajak", "Bengkel desa butuh 8 bijih untuk mata bajak baru.", QuestType.GATHER, "ore", 8, 4_500, 3_200, lv = 33, bag = mapOf(BagItems.HP_POTION to 4)),
        q("v_watugaluh3", "mayor_watugaluh", "Padi untuk Tamwlang", "Antar kabar panen kepada Lurah Desa Tamwlang.", QuestType.DELIVER, "mayor_tamwlang", 1, 3_500, 2_500, lv = 33, req = "v_watugaluh1"),
        q("v_tamwlang1", "mayor_tamwlang", "Katak Perusak Sawah", "Katak racun merusak tanggul sawah. Kalahkan 18 ekor.", QuestType.KILL, "toad", 18, 7_000, 5_000, lv = 35),
        q("v_tamwlang2", "mayor_tamwlang", "Obat Demam Rawa", "Tabib Lastri butuh 10 herbal untuk demam rawa.", QuestType.GATHER, "herb", 10, 4_500, 3_200, lv = 35, bag = mapOf(BagItems.HP_POTION to 4)),
        q("v_tamwlang3", "mayor_tamwlang", "Anyaman Bambu", "Antar anyaman bambu kepada Lurah Desa Poh Pitu.", QuestType.DELIVER, "mayor_pohpitu", 1, 3_500, 2_500, lv = 35, req = "v_tamwlang1"),
        q("v_canggu1", "mayor_canggu", "Bayangan di Tebing", "Gargoyle menyambar perahu dagang. Jatuhkan 15 ekor.", QuestType.KILL, "gargoyle", 15, 22_000, 13_000, lv = 50),
        q("v_canggu2", "mayor_canggu", "Paku Perahu", "Kumpulkan 12 bijih untuk paku perahu.", QuestType.GATHER, "ore", 12, 11_000, 7_000, lv = 50, bag = mapOf(BagItems.HP_POTION to 8)),
        q("v_canggu3", "mayor_canggu", "Kiriman Garam", "Antar garam kepada Lurah Desa Simping.", QuestType.DELIVER, "mayor_simping", 1, 9_000, 5_500, lv = 50, req = "v_canggu1"),
        q("v_simping1", "mayor_simping", "Roh di Halaman Candi", "Roh hutan berkumpul di candi pada malam hari. Tenangkan 15 roh.", QuestType.KILL, "wisp", 15, 22_000, 13_000, lv = 53),
        q("v_simping2", "mayor_simping", "Bunga untuk Arca", "Petik 12 herbal untuk menghias arca Harihara.", QuestType.GATHER, "herb", 12, 11_000, 7_000, lv = 53, bag = mapOf(BagItems.HP_POTION to 8)),
        q("v_simping3", "mayor_simping", "Doa untuk Kudadu", "Antar air suci kepada Lurah Desa Kudadu.", QuestType.DELIVER, "mayor_kudadu", 1, 9_000, 5_500, lv = 53, req = "v_simping1"),
        q("v_kudadu1", "mayor_kudadu", "Golem di Jalan Gunung", "Golem kristal menutup jalan desa. Hancurkan 10.", QuestType.KILL, "golem", 10, 22_000, 13_000, lv = 57),
        q("v_kudadu2", "mayor_kudadu", "Penguat Pagar", "Kumpulkan 12 bijih untuk memperkuat pagar desa.", QuestType.GATHER, "ore", 12, 11_000, 7_000, lv = 57, bag = mapOf(BagItems.HP_POTION to 8)),
        q("v_kudadu3", "mayor_kudadu", "Pesan untuk Canggu", "Antar surat kepada Lurah Desa Canggu.", QuestType.DELIVER, "mayor_canggu", 1, 9_000, 5_500, lv = 57, req = "v_kudadu1"),
        q("v_minanga1", "mayor_minanga", "Jaring Tersengat", "Ubur-ubur memenuhi jaring kami. Kalahkan 18 ekor.", QuestType.KILL, "jelly", 18, 72_000, 33_000, lv = 73),
        q("v_minanga2", "mayor_minanga", "Penawar Sengat", "Kumpulkan 15 herbal untuk penawar sengat ubur-ubur.", QuestType.GATHER, "herb", 15, 36_000, 17_000, lv = 73, bag = mapOf(BagItems.HP_POTION to 12)),
        q("v_minanga3", "mayor_minanga", "Ikan Asin", "Antar ikan asin kepada Kepala Kampung Kota Kapur.", QuestType.DELIVER, "mayor_kotakapur", 1, 31_000, 15_000, lv = 73, req = "v_minanga1"),
        q("v_kotakapur1", "mayor_kotakapur", "Ular di Teluk", "Ular laut mengepung dermaga. Kalahkan 14 ekor.", QuestType.KILL, "serpent", 14, 72_000, 33_000, lv = 81),
        q("v_kotakapur2", "mayor_kotakapur", "Timah Bangka", "Empu Timah butuh 15 bijih untuk pemberat jaring.", QuestType.GATHER, "ore", 15, 36_000, 17_000, lv = 81, bag = mapOf(BagItems.HP_POTION to 12)),
        q("v_kotakapur3", "mayor_kotakapur", "Salinan Prasasti", "Antar salinan prasasti kepada Kepala Kampung Muara Jambi.", QuestType.DELIVER, "mayor_muarajambi", 1, 31_000, 15_000, lv = 81, req = "v_kotakapur1"),
        q("v_muarajambi1", "mayor_muarajambi", "Kura-kura di Kanal", "Kura-kura karang menyumbat kanal candi. Kalahkan 14 ekor.", QuestType.KILL, "turtle", 14, 72_000, 33_000, lv = 85),
        q("v_muarajambi2", "mayor_muarajambi", "Tinta Lontar", "Kumpulkan 15 herbal untuk tinta naskah para biksu.", QuestType.GATHER, "herb", 15, 36_000, 17_000, lv = 85, bag = mapOf(BagItems.HP_POTION to 12)),
        q("v_muarajambi3", "mayor_muarajambi", "Naskah untuk Minanga", "Antar naskah kepada Kepala Kampung Minanga.", QuestType.DELIVER, "mayor_minanga", 1, 31_000, 15_000, lv = 85, req = "v_muarajambi1"),
        q("v_pekat1", "mayor_pekat", "Api di Kebun Kopi", "Banaspati membakar kebun kopi. Padamkan 18.", QuestType.KILL, "banaspati", 18, 312_000, 142_000, lv = 125),
        q("v_pekat2", "mayor_pekat", "Bibit Baru", "Kumpulkan 18 herbal untuk menyuburkan tanah abu.", QuestType.GATHER, "herb", 18, 158_000, 72_000, lv = 125, bag = mapOf(BagItems.HP_POTION to 16)),
        q("v_pekat3", "mayor_pekat", "Biji Kopi", "Antar biji kopi kepada Lurah Desa Sanggar.", QuestType.DELIVER, "mayor_sanggar", 1, 140_000, 68_000, lv = 125, req = "v_pekat1"),
        q("v_sanggar1", "mayor_sanggar", "Raksasa di Jembatan", "Raksasa Lava mengancam jembatan desa. Kalahkan 14.", QuestType.KILL, "magma", 14, 312_000, 142_000, lv = 136),
        q("v_sanggar2", "mayor_sanggar", "Batu Tanggul", "Kumpulkan 18 bijih untuk tanggul penahan lahar.", QuestType.GATHER, "ore", 18, 158_000, 72_000, lv = 136, bag = mapOf(BagItems.HP_POTION to 16)),
        q("v_sanggar3", "mayor_sanggar", "Kesaksian Letusan", "Antar catatan letusan kepada Lurah Desa Dompu.", QuestType.DELIVER, "mayor_dompu", 1, 140_000, 68_000, lv = 136, req = "v_sanggar1"),
        q("v_dompu1", "mayor_dompu", "Arca Pencuri Kuda", "Dwarapala merusak kandang kuda. Hancurkan 14.", QuestType.KILL, "dwarapala", 14, 312_000, 142_000, lv = 142),
        q("v_dompu2", "mayor_dompu", "Pakan Kuda", "Kumpulkan 18 herbal untuk pakan kuda yang sakit.", QuestType.GATHER, "herb", 18, 158_000, 72_000, lv = 142, bag = mapOf(BagItems.HP_POTION to 16)),
        q("v_dompu3", "mayor_dompu", "Kuda untuk Pekat", "Antar kabar bantuan kuda kepada Lurah Desa Pekat.", QuestType.DELIVER, "mayor_pekat", 1, 140_000, 68_000, lv = 142, req = "v_dompu1"),
        q("v_mamenang1", "mayor_mamenang", "Garuda di Atap Balai", "Garuda tembaga mencabuti atap desa. Jatuhkan 20 ekor.", QuestType.KILL, "garuda", 20, 115_000, 49_000, lv = 80),
        q("v_mamenang2", "mayor_mamenang", "Jamu Raja", "Kumpulkan 20 herbal untuk jamu pertapaan Raja Jayabaya.", QuestType.GATHER, "herb", 20, 59_000, 25_000, lv = 80, bag = mapOf(BagItems.HP_POTION to 20)),
        q("v_mamenang3", "mayor_mamenang", "Titah untuk Hantang", "Antar titah raja kepada Lurah Desa Hantang.", QuestType.DELIVER, "mayor_hantang", 1, 52_000, 23_000, lv = 80, req = "v_mamenang1"),
        q("v_hantang1", "mayor_hantang", "Pasir Menelan Sawah", "Golem Jam Pasir menimbun sawah kami. Hancurkan 15.", QuestType.KILL, "pasir", 15, 115_000, 49_000, lv = 93),
        q("v_hantang2", "mayor_hantang", "Tanggul Pasir", "Kumpulkan 20 bijih untuk tanggul penahan pasir.", QuestType.GATHER, "ore", 20, 59_000, 25_000, lv = 93, bag = mapOf(BagItems.HP_POTION to 20)),
        q("v_hantang3", "mayor_hantang", "Kabar Kemenangan", "Antar kabar \"Panjalu Jayati\" kepada Lurah Desa Jaring.", QuestType.DELIVER, "mayor_jaring", 1, 52_000, 23_000, lv = 93, req = "v_hantang1"),
        q("v_jaring1", "mayor_jaring", "Kitab yang Menggigit", "Kitab lontar menyerang anak-anak di sanggar. Kalahkan 18.", QuestType.KILL, "lontar", 18, 115_000, 49_000, lv = 100),
        q("v_jaring2", "mayor_jaring", "Daun Lontar Baru", "Kumpulkan 20 herbal untuk mengawetkan naskah.", QuestType.GATHER, "herb", 20, 59_000, 25_000, lv = 100, bag = mapOf(BagItems.HP_POTION to 20)),
        q("v_jaring3", "mayor_jaring", "Undangan Pesta Panen", "Antar undangan kepada Lurah Desa Mamenang.", QuestType.DELIVER, "mayor_mamenang", 1, 52_000, 23_000, lv = 100, req = "v_jaring1"),
        q("b_dah1", "board_daha", "Ramalan yang Tersegel", "Antar gulungan bersegel kepada Tetua lewat kristal teleport.", QuestType.DELIVER, "elder", 1, 51_000, 22_000, lv = 76),
        q("b_dah2", "board_daha", "Minyak Mesin", "Tabib Candra butuh 20 herbal dari Floor 5 untuk minyak pelumas menara jam.", QuestType.GATHER, "herb", 20, 56_000, 24_000, lv = 78, bag = mapOf(BagItems.HP_POTION to 25)),
        q("b_dah3", "board_daha", "Roda Gigi Baru", "Empu Tan Akung butuh 20 bijih untuk roda gigi pengganti.", QuestType.GATHER, "ore", 20, 59_000, 26_000, lv = 82),
        q("h_dah1", "bounty_daha", "Buruan: Wayang", "Hadiah untuk 25 Prajurit Wayang.", QuestType.KILL, "wayang", 25, 102_000, 43_000, lv = 76),
        q("h_dah2", "bounty_daha", "Buruan: Garuda", "Hadiah untuk 25 Garuda Tembaga.", QuestType.KILL, "garuda", 25, 112_000, 48_000, lv = 82, req = "h_dah1"),
        q("h_dah3", "bounty_daha", "Buruan: Golem Pasir", "Hadiah untuk 20 Golem Jam Pasir.", QuestType.KILL, "pasir", 20, 128_000, 54_000, lv = 94, req = "h_dah2"),
        q("h_dah4", "bounty_daha", "Buruan: Buto Roda", "Hadiah untuk 20 Buto Roda.", QuestType.KILL, "buto", 20, 145_000, 62_000, lv = 106, req = "h_dah3"),
        q("b_tam1", "board_tambora", "Kabar dari Abu", "Antar surat Raja muda kepada Tetua lewat kristal teleport.", QuestType.DELIVER, "elder", 1, 138_000, 65_000, lv = 120),
        q("b_tam2", "board_tambora", "Ramuan Paru-paru", "Tabib Melati butuh 18 herbal dari Floor 6 untuk warga yang sesak oleh abu.", QuestType.GATHER, "herb", 18, 150_000, 70_000, lv = 122, bag = mapOf(BagItems.HP_POTION to 20)),
        q("b_tam3", "board_tambora", "Pamor Keris", "Empu Sengkala butuh 18 bijih untuk keris pusaka.", QuestType.GATHER, "ore", 18, 160_000, 75_000, lv = 126),
        q("h_tam1", "bounty_tambora", "Buruan: Komodo", "Hadiah untuk 25 Komodo Bara.", QuestType.KILL, "komodo", 25, 262_000, 120_000, lv = 120),
        q("h_tam2", "bounty_tambora", "Buruan: Banaspati", "Hadiah untuk 25 Banaspati.", QuestType.KILL, "banaspati", 25, 295_000, 135_000, lv = 126, req = "h_tam1"),
        q("h_tam3", "bounty_tambora", "Buruan: Raksasa Lava", "Hadiah untuk 20 Raksasa Lava.", QuestType.KILL, "magma", 20, 338_000, 155_000, lv = 137, req = "h_tam2"),
        q("h_tam4", "bounty_tambora", "Buruan: Dwarapala", "Hadiah untuk 20 Dwarapala.", QuestType.KILL, "dwarapala", 20, 388_000, 180_000, lv = 143, req = "h_tam3"),
        // ---------------- NPC kemah open world: cari barang, antar, temui ----------------
        q("c_pl1", "camp_plains", "Tas yang Hilang", "Tasku jatuh saat dikejar babi hutan. Cari di padang (titik bercahaya).", QuestType.FIND, "find_plains", 1, 140, 160),
        q("c_pl2", "camp_plains", "Kabar untuk Rowan", "Antar kabar panen dari padang kepada Petani Rowan di Sunda Land.", QuestType.DELIVER, "farmer", 1, 160, 180, req = "c_pl1"),
        q("c_lk1", "camp_lake", "Cincin di Tepi Danau", "Cincin pernikahanku jatuh di tepi danau. Tolong carikan!", QuestType.FIND, "find_lake", 1, 200, 240, lv = 2),
        q("c_lk2", "camp_lake", "Danau Bersih", "Kalahkan 8 Blue Slime di sekitar danau.", QuestType.KILL, "slime", 8, 220, 240, lv = 2, req = "c_lk1"),
        q("c_wd1", "camp_woods", "Totem Pemburu", "Totem kuno pemburu hilang di hutan. Temukan.", QuestType.FIND, "find_woods", 1, 300, 320, lv = 3),
        q("c_wd2", "camp_woods", "Pesan untuk Lisel", "Temui Penjaga Lisel di Tarik: kawanan serigala bergerak.", QuestType.MEET, "ranger", 1, 320, 340, lv = 3, req = "c_wd1"),
        q("c_mn1", "camp_mines", "Beliung Pusaka", "Beliung pusaka mandor tertinggal di bukit. Cari!", QuestType.FIND, "find_mines", 1, 320, 360, lv = 4),
        q("c_mn2", "camp_mines", "Bijih untuk Kemah", "Kumpulkan 8 bijih tembaga.", QuestType.GATHER, "ore", 8, 360, 400, lv = 4, req = "c_mn1"),
        q("c_mn3", "camp_mines", "Laporan ke Dorn", "Antar hasil tambang kepada Penambang Dorn di Tumapel.", QuestType.DELIVER, "miner", 1, 420, 460, lv = 5, req = "c_mn2"),
        q("c_ru1", "camp_ruins", "Prasasti Kuno", "Ada prasasti bertuliskan rune di reruntuhan. Temukan.", QuestType.FIND, "find_ruins", 1, 420, 460, lv = 5),
        q("c_ru2", "camp_ruins", "Tafsir Peramal", "Bawa salinan prasasti kepada Peramal Oona di Tarik.", QuestType.DELIVER, "seer", 1, 460, 500, lv = 5, req = "c_ru1"),
        q("c_ru3", "camp_ruins", "Penjaga Akar", "Treant menghalangi penggalian. Kalahkan 6.", QuestType.KILL, "treant", 6, 600, 660, lv = 6, req = "c_ru2"),
        q("c_hv1", "camp_hive", "Sarang Mengamuk", "Kurangi 10 Giant Hornet.", QuestType.KILL, "hornet", 10, 420, 440, lv = 4),
        q("c_hv2", "camp_hive", "Jeli Ratu", "Cari jeli ratu tawon di sarang (titik bercahaya).", QuestType.FIND, "find_hive", 1, 460, 500, lv = 4, req = "c_hv1", bag = mapOf(BagItems.MP_POTION to 3)),
        q("c_lr1", "camp_lair", "Panji yang Direbut", "Panji pasukan direbut Kobold. Temukan di dataran Lair.", QuestType.FIND, "find_lair", 1, 520, 560, lv = 6),
        q("c_lr2", "camp_lair", "Kembalikan ke Kapten", "Antar panji kepada Kapten Bram di Tumapel.", QuestType.DELIVER, "captain", 1, 560, 600, lv = 6, req = "c_lr1"),
        // ---------------- Jalan Hidden Class: tiga ujian tiap kelas ----------------
        hc("sp_dk", "darkknight", 1, "Panggilan Bayangan", "Bayangan memanggilmu. Kalahkan 15 Kobold di Bukit Tembaga untuk membuktikan tekadmu.", "kobold", 15, 1200, 1500, 15),
        hc("sp_dk", "darkknight", 2, "Taring di Kegelapan", "Serigala Whisper Woods melolong saat bulan hitam. Tumbangkan 12 serigala.", "wolf", 12, 2200, 2500, 20),
        hc("sp_dk", "darkknight", 3, "Raja Bawah Tanah", "Turun ke Labirin Kobold dan kalahkan Kobold Overlord. Hanya yang menaklukkan kegelapan layak memikulnya.", "chief", 1, 4000, 5000, 25),
        hc("sp_ae", "hc_aegis", 1, "Lentera yang Padam", "Roh tawon menutupi jalan para peziarah. Singkirkan 15 Giant Hornet agar lentera bisa dinyalakan lagi.", "hornet", 15, 1200, 1500, 15),
        hc("sp_ae", "hc_aegis", 2, "Berdiri di Depan", "Treant mengamuk ke arah desa. Tahan dan tumbangkan 12 Little Treant.", "treant", 12, 2200, 2500, 20),
        hc("sp_ae", "hc_aegis", 3, "Fajar di Labirin", "Bawa cahaya ke tempat tergelap di Floor 1: kalahkan Kobold Overlord di Labirin Kobold.", "chief", 1, 4000, 5000, 25),
        hc("sp_ch", "hc_chrono", 1, "Gelombang Pertama", "Slime datang setiap air pasang. Kalahkan 15 Blue Slime sebelum air surut.", "slime", 15, 1200, 1500, 15),
        hc("sp_ch", "hc_chrono", 2, "Detik yang Tepat", "Hornet tidak menunggu siapa pun. Jatuhkan 14 dan hafalkan jeda sayapnya.", "hornet", 14, 2200, 2500, 20),
        hc("sp_ch", "hc_chrono", 3, "Jam Berhenti Berdetak", "Jam besar Labirin Kobold berhenti saat Overlord berkuasa. Kalahkan dia dan gerakkan jarumnya.", "chief", 1, 4000, 5000, 25),
        hc("sp_ni", "hc_night", 1, "Tanpa Suara", "Kalahkan 15 Dire Wolf. Kalau mereka sempat melolong, kau terlalu lambat.", "wolf", 15, 1200, 1500, 15),
        hc("sp_ni", "hc_night", 2, "Nama di Daftar", "Empat belas pengintai Kobold ada di daftarku. Coret semuanya.", "kobold", 14, 2200, 2500, 20),
        hc("sp_ni", "hc_night", 3, "Vonis", "Nama terakhir: Kobold Overlord. Masuk ke labirinnya dan jatuhkan vonis.", "chief", 1, 4000, 5000, 25),
        hc("sp_we", "hc_weaver", 1, "Halaman yang Terbang", "Kitab Lontar mencuri naskahku. Kalahkan 15 dan kembalikan hurufnya.", "lontar", 15, 210_000, 60_000, 75),
        hc("sp_we", "hc_weaver", 2, "Benang Bayangan", "Prajurit Wayang hidup dari benang yang salah tempat. Putuskan 15 di antaranya.", "wayang", 15, 230_000, 70_000, 78),
        hc("sp_we", "hc_weaver", 3, "Penelan Halaman Terakhir", "Batara Kala menelan halaman terakhir kitabku. Ambil kembali di Labirin Roda Waktu.", "kala", 1, 640_000, 250_000, 85),
        hc("sp_va", "hc_valkyrie", 1, "Sayap yang Ditolak", "Jatuhkan 15 Garuda Tembaga. Langit hanya menerima yang berani merebutnya.", "garuda", 15, 900_000, 240_000, 150),
        hc("sp_va", "hc_valkyrie", 2, "Seribu Arca", "Hancurkan 15 Dwarapala tanpa mundur selangkah pun.", "dwarapala", 15, 1_000_000, 280_000, 150),
        hc("sp_va", "hc_valkyrie", 3, "Raja di Dalam Api", "Kalahkan Malvegar, Raja Abu, sekali lagi. Kali ini langit menonton.", "malvegar", 1, 2_200_000, 900_000, 150),
    ) + JobTrials.quests

    fun get(id: String): QuestDef? = all.firstOrNull { it.id == id }
    fun of(giver: String): List<QuestDef> = all.filter { it.giver == giver }
    fun giver(key: String): QuestGiver? = givers.firstOrNull { it.key == key }
}

/** Rantai quest utama Floor 1. */
object QuestBook {
    val main = listOf<QuestDef>(
        QuestDef("q1", "Langkah Pertama", "Kalahkan Wild Boar di padang selatan.", QuestType.KILL, "boar", 3, 60, 50),
        QuestDef("q2", "Tanaman Obat", "Kumpulkan Herbal yang bercahaya.", QuestType.GATHER, "herb", 3, 50, 30, rewardBag = mapOf(BagItems.HP_POTION to 3)),
        QuestDef("q3", "Tambang Tembaga", "Tambang bijih di bebatuan timur.", QuestType.GATHER, "ore", 3, 60, 80),
        QuestDef("q4", "Hama Ladang", "Basmi Blue Slime.", QuestType.KILL, "slime", 5, 100, 100, rewardBag = mapOf(BagItems.MP_POTION to 3)),
        QuestDef("q5", "Serigala Malam", "Usir Dire Wolf di hutan tengah.", QuestType.KILL, "wolf", 4, 150, 120),
        QuestDef("q6", "Sarang Tawon", "Kalahkan Giant Hornet.", QuestType.KILL, "hornet", 4, 200, 150),
        QuestDef("q7", "Pemburu Kobold", "Kalahkan Kobold Scout di utara.", QuestType.KILL, "kobold", 5, 280, 220, rewardItemId = "steel_rapier"),
        QuestDef("q8", "Penguasa Lantai", "Kalahkan Kobold Chieftain di sarang barat laut.", QuestType.KILL, "chief", 1, 700, 600, rewardItemId = "knight_shield"),
        // ---------------- Floor 2: Medang ----------------
        QuestDef("q9", "Tangga ke Medang", "Naik Tangga Aincrad dan kalahkan Thunder Bull di Padang Banteng.", QuestType.KILL, "bull", 6, 4_000, 3_000, rewardBag = mapOf(BagItems.HP_POTION to 10)),
        QuestDef("q10", "Katak Kolam Ternak", "Basmi Mire Toad di kolam Padang Banteng.", QuestType.KILL, "toad", 6, 4_600, 3_400, rewardBag = mapOf(BagItems.MP_POTION to 10)),
        QuestDef("q11", "Sisik Meja Batu", "Kalahkan Stone Lizard di Dataran Meja Batu.", QuestType.KILL, "lizard", 6, 5_400, 4_000),
        QuestDef("q12", "Sengat Ngarai", "Kalahkan Red Scorpion di Ngarai Angin.", QuestType.KILL, "scorpion", 6, 6_200, 4_600),
        QuestDef("q13", "Pasukan Tanduk", "Usir Taurus Warrior dari Lembah Taran.", QuestType.KILL, "taurus", 8, 7_500, 5_500),
        QuestDef("q14", "Raja Labirin", "Kalahkan Asterion, Raja Taurus di Labirin Taurus.", QuestType.KILL, "taurus_king", 1, 20_000, 15_000),
        // ---------------- Floor 3: Wilwatikta ----------------
        QuestDef("q15", "Rimba Pemakan", "Naik Tangga Aincrad ke Floor 3 dan kalahkan Nepenthes Raksasa di Rimba Menara.", QuestType.KILL, "nepenthes", 8, 24_000, 12_000, rewardBag = mapOf(BagItems.HP_POTION to 15)),
        QuestDef("q16", "Cahaya yang Tersesat", "Tenangkan Roh Hutan yang mengamuk di Padang Bulan.", QuestType.KILL, "wisp", 8, 27_000, 13_500, rewardBag = mapOf(BagItems.MP_POTION to 15)),
        QuestDef("q17", "Sutra di Tebing", "Bersihkan Laba-laba Tebing di Tebing Air Terjun.", QuestType.KILL, "spider", 8, 30_000, 15_000),
        QuestDef("q18", "Penjaga Batu", "Hancurkan Gargoyle Batu di Puncak Beku.", QuestType.KILL, "gargoyle", 8, 34_000, 17_000),
        QuestDef("q19", "Pasukan Bayangan", "Pukul mundur pasukan Peri Gelap di Hutan Peri Gelap.", QuestType.KILL, "dark_elf", 10, 40_000, 20_000),
        QuestDef("q20", "Raja Akar", "Kalahkan Nerius, Raja Treant di Labirin Akar.", QuestType.KILL, "nerius", 1, 90_000, 60_000),
        // ---------------- Floor 4: Sriwijaya ----------------
        QuestDef("q21", "Pasang Naik", "Berlayar ke Floor 4 dan kalahkan Kepiting Karang di Karang Dangkal.", QuestType.KILL, "crab", 10, 110_000, 40_000, rewardBag = mapOf(BagItems.HP_POTION to 20)),
        QuestDef("q22", "Cahaya di Laguna", "Bersihkan Ubur-ubur Arus dari Laguna Teratai.", QuestType.KILL, "jelly", 10, 120_000, 44_000, rewardBag = mapOf(BagItems.MP_POTION to 20)),
        QuestDef("q23", "Harta yang Tenggelam", "Pukul mundur Prajurit Sahagin di Teluk Kapal Karam.", QuestType.KILL, "sahagin", 12, 135_000, 50_000),
        QuestDef("q24", "Benteng Berjalan", "Kalahkan Kura-kura Karang di Lembah Mutiara.", QuestType.KILL, "turtle", 10, 150_000, 56_000),
        QuestDef("q25", "Tarian Badai", "Taklukkan Ular Laut di Tebing Badai.", QuestType.KILL, "serpent", 12, 170_000, 64_000),
        QuestDef("q26", "Ratu Pasang", "Kalahkan Thalassa, Ratu Pasang di Labirin Pasang.", QuestType.KILL, "thalassa", 1, 380_000, 180_000),
        // ---------------- Floor 6: Tambora ----------------
        QuestDef("q27", "Jejak di Atas Abu", "Berlayar ke Floor 6, kota yang hilang, dan kalahkan Komodo Bara di Padang Abu.", QuestType.KILL, "komodo", 12, 588_000, 210_000, rewardBag = mapOf(BagItems.HP_POTION to 25)),
        QuestDef("q28", "Api yang Tertawa", "Padamkan Banaspati di Kawah Belerang.", QuestType.KILL, "banaspati", 12, 644_000, 230_000, rewardBag = mapOf(BagItems.MP_POTION to 25)),
        QuestDef("q29", "Mereka yang Tertinggal", "Tenangkan Arwah Abu di Desa Terkubur.", QuestType.KILL, "arwah", 14, 714_000, 252_000),
        QuestDef("q30", "Bendung Lahar", "Hancurkan Raksasa Lava di Sungai Lahar.", QuestType.KILL, "magma", 12, 784_000, 280_000),
        QuestDef("q31", "Arca yang Terbangun", "Kalahkan Dwarapala di Candi Seribu Arca.", QuestType.KILL, "dwarapala", 14, 868_000, 314_000),
        QuestDef("q32", "Raja Abu", "Kalahkan Malvegar, Raja Abu di Labirin Kenangan.", QuestType.KILL, "malvegar", 1, 1_904_000, 896_000),
        // ---------------- Floor 5: Daha ----------------
        QuestDef("q33", "Bayangan yang Mundur", "Susuri jalan darat ke Floor 5 dan kalahkan Prajurit Wayang di Padang Bayang.", QuestType.KILL, "wayang", 14, 189_000, 61_000, rewardBag = mapOf(BagItems.HP_POTION to 30)),
        QuestDef("q34", "Sayap dari Tembaga", "Jatuhkan Garuda Tembaga di Hutan Roda Gigi.", QuestType.KILL, "garuda", 14, 205_000, 66_000, rewardBag = mapOf(BagItems.MP_POTION to 30)),
        QuestDef("q35", "Jangka Jayabaya", "Tutup Kitab Lontar yang mengamuk di Telaga Kamandanu.", QuestType.KILL, "lontar", 14, 223_000, 71_000),
        QuestDef("q36", "Butir Terakhir", "Hancurkan Golem Jam Pasir di Gurun Waktu.", QuestType.KILL, "pasir", 14, 243_000, 77_000),
        QuestDef("q37", "Hentikan Mesin", "Kalahkan Buto Roda di Menara Candrasengkala.", QuestType.KILL, "buto", 14, 266_000, 86_000),
        QuestDef("q38", "Penelan Waktu", "Kalahkan Batara Kala di Labirin Roda Waktu.", QuestType.KILL, "kala", 1, 608_000, 252_000),
    ).map { it.copy(category = QuestCategory.MAIN) }

    fun get(index: Int): QuestDef? = main.getOrNull(index)

    /** Jumlah quest utama Floor 1-3 yang berurutan; setelah itu jalurnya bercabang per lantai. */
    const val LINE = 20

    /** Quest utama lantai bercabang: Floor 4 dan 5 berjalan bersamaan, Floor 6 setelah keduanya. */
    fun track(floor: Int): List<QuestDef> = when (floor) {
        4 -> main.subList(20, 26)
        5 -> main.subList(32, 38)
        6 -> main.subList(26, 32)
        else -> emptyList()
    }

    /** Lantai bercabang yang sedang bisa dikerjakan. */
    fun openTracks(line: Int, tracks: Map<Int, TrackState>, oldF6: Boolean): List<Int> {
        if (line < LINE) return emptyList()
        fun done(f: Int) = (tracks[f]?.done ?: 0) >= track(f).size
        return listOf(4, 5, 6).filter { !done(it) && (it != 6 || oldF6 || (done(4) && done(5))) }
    }
}
