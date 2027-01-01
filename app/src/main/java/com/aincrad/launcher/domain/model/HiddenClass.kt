package com.aincrad.launcher.domain.model

/**
 * Hidden Class: satu pilihan seumur hidup karakter (Floor 1-7). Kelas dasar tetap dipakai; Hidden Class menambah
 * empat skill dan satu sifat yang HANYA aktif selama senjata khasnya dipegang, dan mengunci jenis zirah.
 *
 * Kelas ini satu-satunya sumber data: dunia 3D menerimanya lewat sesi (lihat World3dSession, `hc`).
 */
enum class HiddenClass(
    val label: String,
    /** Gelar Nusantara di bawah nama kelas. */
    val epithet: String,
    /** Dua kelas yang dilebur; menentukan bonus atribut dan apakah statistik pemain sudah searah. */
    val pair: List<CharClass>,
    val armor: Set<ArmorWeight>,
    /** NPC pembuka (kunci [QuestGiver]), kotanya, dan level untuk bangkit. */
    val npc: String,
    val city: String,
    val level: Int,
    val color: Long,
    val weapon: String,
    val weaponStory: String,
    val traitName: String,
    val trait: String,
    val summary: String,
    /** Cabang Ancient World (God Tier), terbuka setelah Floor 7. */
    val transcend: String,
    /** Pembagian poin atribut yang disarankan (bobot). */
    val plan: Map<StatType, Int>,
    private val atk: Int, private val def: Int, private val bonus: Map<StatType, Int>,
    val twoHanded: Boolean,
) {
    ABYSSAL(
        "Abyssal Sovereign", "Sang Gerhana Rahu", listOf(CharClass.KNIGHT, CharClass.MAGE), setOf(ArmorWeight.HEAVY),
        "darkknight", "FORTRESS", 30, 0xFF9C5CFF, "Eclipse Runeblade", "Pedang besar berongga. Di intinya terkurung sepotong gerhana yang pernah ditelan Batara Rahu.",
        "Duel Gerhana", "Saat hanya satu lawan di dekatmu, damage naik mengikuti level (LV 100 +21%, LV 200 +51%) dan separuhnya menjadi tahanan.",
        "Tiran jarak dekat berzirah berat: retakan void, tebasan yang menembus zirah, dan darah lawan menjadi HP.", "Void Emperor",
        mapOf(StatType.STR to 5, StatType.VIT to 3, StatType.INT to 2), 14, 2, mapOf(StatType.STR to 2, StatType.INT to 1), true,
    ),
    AEGIS(
        "Aegis Seraph", "Perisai Surya Majapahit", listOf(CharClass.KNIGHT, CharClass.CLERIC), setOf(ArmorWeight.HEAVY),
        "hc_aegis", "TOWN", 30, 0xFFFFD54F, "Solstice Halberd", "Tombak emas dan putih. Ujungnya delapan sinar Surya Majapahit yang tidak pernah padam.",
        "Sumpah Fajar", "Damage yang kamu terima berkurang 12%, dan setiap penyembuhanmu 25% lebih kuat.",
        "Pelindung garis depan: perisai cahaya untuk seluruh party, pantulan damage, dan hujan sinar yang menyembuhkan.", "Solar Archon",
        mapOf(StatType.VIT to 5, StatType.STR to 3, StatType.INT to 2), 12, 6, mapOf(StatType.VIT to 2, StatType.INT to 1), true,
    ),
    CHRONO(
        "Chrono Marksman", "Pemanah Jangka Jayabaya", listOf(CharClass.ARCHER, CharClass.MAGE), setOf(ArmorWeight.LIGHT),
        "hc_chrono", "PORT", 30, 0xFF4DD0E1, "Astrolabe Longbow", "Busur dengan cincin astrolab. Setiap tarikan memutar jarum yang membaca ramalan sebelum terjadi.",
        "Detik Curian", "Setiap serangan kritikal memotong cooldown semua skill 0,6 detik.",
        "Penembak jauh yang mencuri waktu: panah menembus satu garis, memutar balik luka, dan membekukan medan perang.", "Eternity Warden",
        mapOf(StatType.DEX to 5, StatType.AGI to 3, StatType.INT to 2), 11, 0, mapOf(StatType.DEX to 2, StatType.INT to 1), false,
    ),
    NIGHTFALL(
        "Nightfall Executioner", "Bayang Tanpa Nama", listOf(CharClass.ASSASSIN, CharClass.MAGE), setOf(ArmorWeight.LIGHT),
        "hc_night", "SYLVARIA", 30, 0xFFE53950, "Phantom Chakram", "Sepasang cakra tipis yang melayang di pergelangan, diikat rantai dari bayangan pemiliknya.",
        "Vonis Pertama", "Musuh yang HP-nya masih di atas 70% menerima damage 25% lebih besar.",
        "Algojo cepat dengan kembaran bayangan: muncul di belakang target dan menghilang selama eksekusi.", "Oblivion Reaper",
        mapOf(StatType.DEX to 4, StatType.AGI to 4, StatType.STR to 2), 12, 0, mapOf(StatType.DEX to 1, StatType.AGI to 2), true,
    ),
    WEAVER(
        "Dimension Weaver", "Penenun Tujuh Lapis Langit", listOf(CharClass.MAGE), setOf(ArmorWeight.ROBE),
        "hc_weaver", "DAHA", 75, 0xFF6C8CFF, "Armillary Grimoire", "Kitab melayang yang dikelilingi tiga cincin bintang. Halamannya peta dunia yang belum ada.",
        "Benang Mana", "Semua skill memakai MP 20% lebih sedikit.",
        "Penyihir portal: gerbang menembakkan senjata cahaya, dan Penjaga Astral bertarung di sisimu.", "Cosmic Architect",
        mapOf(StatType.INT to 6, StatType.VIT to 2, StatType.DEX to 2), 9, 0, mapOf(StatType.INT to 3), false,
    ),
    VALKYRIE(
        "Valkyrie Ascendant", "Srikandi Langit Ketujuh", listOf(CharClass.SWORDSMAN, CharClass.KNIGHT), setOf(ArmorWeight.MEDIUM, ArmorWeight.HEAVY),
        "hc_valkyrie", "SARANJANA", 150, 0xFFE8D9A0, "Genesis Twinblade", "Dua bilah perak dan emas pada satu gagang. Saat badai memanggil, keduanya menyatu menjadi tombak raksasa.",
        "Irama Badai", "Setiap serangan yang mengenai musuh mempercepat serangan berikutnya 2%, sampai 20%.",
        "Puncak penguasaan senjata: kombo sangat cepat, angin perak, petir emas, dan hujaman dari langit.", "Ragnarok Herald",
        mapOf(StatType.STR to 5, StatType.AGI to 3, StatType.DEX to 2), 13, 1, mapOf(StatType.STR to 2, StatType.AGI to 1), true,
    );

    /** Nama untuk karakter ini: pasangan pria Valkyrie dalam mitologi Nordik adalah Einherjar. */
    fun labelFor(g: Gender): String = if (this == VALKYRIE && g == Gender.MALE) "Einherjar Ascendant" else label
    fun epithetFor(g: Gender): String = if (this == VALKYRIE && g == Gender.MALE) "Gatotkaca Langit Ketujuh" else epithet

    /** Kelas dasar searah dengan Hidden Class ini? Bila tidak, pemain ditawari reset atribut gratis saat bangkit. */
    fun fits(c: CharClass) = c in pair

    val skills: List<ScrollSkill> get() = ScrollSkill.entries.filter { it.hidden == this }.sortedBy { it.level }
    val quests: List<QuestDef> get() = SideQuests.of(npc)

    fun weaponId(tier: Int) = "$PREFIX${name.lowercase()}_$tier"
    /** Tingkat senjata tertinggi untuk [level]. */
    fun tierFor(level: Int): Int = GearTiers.forLevel(level).tier.coerceAtLeast(FIRST_TIER)

    /** Zirah awal yang boleh dipakai kelas ini, sesuai level. */
    fun armorId(level: Int): String {
        val t = GearTiers.forLevel(level).tier
        return when {
            ArmorWeight.ROBE in armor -> "g${t}_robe_rare"
            ArmorWeight.LIGHT in armor -> "g${t}_vest_rare"
            else -> "g${t.coerceAtLeast(3)}_armor_rare"
        }
    }

    internal fun weapons(): List<ItemDef> = GearTiers.all.filter { it.tier >= FIRST_TIER }.map { t ->
        val m = (1f + (t.tier - 1) * 0.9f) * Rarity.MYTH.power
        ItemDef(
            id = weaponId(t.tier), name = weapon + listOf("", " II", " III", " IV", " V", " VI", " VII")[t.tier - FIRST_TIER], slot = EquipSlot.WEAPON, rarity = Rarity.MYTH,
            requiredLevel = t.level, attack = (atk * m).toInt(), defense = (def * m).toInt(),
            bonus = bonus.mapValues { (_, v) -> (v * (1f + (t.tier - 1) * 0.7f) * Rarity.MYTH.power).toInt() },
            description = "$weaponStory\nSenjata khas $label. Terikat: tidak bisa dijual, dilelang, atau dilebur.",
        )
    }

    companion object {
        const val PREFIX = "sig_"
        const val FIRST_TIER = 3
        const val COST = 100_000L
        /** EXP naik level dan poin mahir dikali ini: empat skill tambahan butuh poin lebih banyak. */
        const val EXP_MUL = 1.5f
        const val POINT_MUL = 1.5f
        const val STAT_BONUS = 3
        const val POWER = 1.10f

        fun get(name: String?): HiddenClass? = entries.firstOrNull { it.name == name }
        fun byNpc(key: String): HiddenClass? = entries.firstOrNull { it.npc == key }
        /** Hidden Class pemilik senjata khas [id], atau null bila barang biasa. */
        fun ofItem(id: String): HiddenClass? = if (!id.startsWith(PREFIX)) null else get(id.removePrefix(PREFIX).substringBefore('_').uppercase())

        /** Bonus duel Abyssal Sovereign menurut level: LV 100 = 21%, LV 200 = 51%. */
        fun duel(level: Int): Float = ((level - 30) * 0.003f).coerceIn(0f, 0.51f)

        /** Biaya membangkitkan senjata khas ke tingkat [tier]. */
        fun evolveCost(tier: Int): Long = GearTiers.all.first { it.tier == tier }.level.let { 1_000L * it * it / 10 }
    }
}

/** Barang yang melekat pada karakter: perlengkapan awal dan senjata khas Hidden Class. Tidak bisa dijual, dilelang, dititipkan, atau dilebur. */
val ItemDef.bound: Boolean get() = id in ClassStarter.ids || id.startsWith(HiddenClass.PREFIX)
