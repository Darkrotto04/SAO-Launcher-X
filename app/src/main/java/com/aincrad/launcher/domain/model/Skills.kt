package com.aincrad.launcher.domain.model

/** Elemen skill: menentukan efek visual & efek tambahan. */
enum class Element(val label: String, val color: Long) {
    WIND("Angin", 0xFF80CBC4),
    FIRE("Api", 0xFFFF7043),
    ICE("Es", 0xFF81D4FA),
    EARTH("Tanah", 0xFFA1887F),
    LIGHTNING("Petir", 0xFFFFEB3B),
    HOLY("Cahaya", 0xFFFFF59D),
    SHADOW("Bayangan", 0xFFB388FF),
}

/** Elemen skill bawaan tiap kelas. */
val CharClass.element: Element
    get() = when (this) {
        CharClass.SWORDSMAN -> Element.WIND
        CharClass.KNIGHT -> Element.EARTH
        CharClass.ASSASSIN -> Element.SHADOW
        CharClass.MAGE -> Element.FIRE
        CharClass.ARCHER -> Element.LIGHTNING
        CharClass.CLERIC -> Element.HOLY
    }

/** Tingkat gulungan skill langka. Tingkat Dewa hanya dijual dengan Diamond. */
enum class ScrollTier(val label: String, val color: Long) {
    EARTH("Bumi", 0xFFC8A070), SKY("Langit", 0xFF64B5F6), STAR("Bintang", 0xFFB388FF), HEAVEN("Surgawi", 0xFFFFD54F), GOD("God Tier", 0xFFFF6E6E)
}

/** Jalur gulungan: siapa yang bisa mempelajarinya. Jalur Iblis khusus Abyssal Sovereign. */
enum class ScrollPath(val label: String, val who: String, vararg val classes: CharClass) {
    SWORD("Pedang", "Swordsman & Knight", CharClass.SWORDSMAN, CharClass.KNIGHT),
    GUARD("Penjaga", "Knight", CharClass.KNIGHT),
    THIEF("Bayangan", "Assassin", CharClass.ASSASSIN),
    ARCHER("Panah", "Archer", CharClass.ARCHER),
    MAGE("Sihir", "Mage", CharClass.MAGE),
    CLERIC("Suci", "Cleric", CharClass.CLERIC),
    DEMON("Iblis", "Abyssal Sovereign");

    fun open(c: CharacterState): Boolean = if (this == DEMON) c.hidden == HiddenClass.ABYSSAL else c.gearClasses().any { it in classes }
}

/**
 * Skill kedua yang dipelajari dari gulungan (dibeli di Guru Kelas).
 * radius 0 = satu target; selfCentered = meledak di sekitar pemain.
 */
enum class ScrollSkill(
    val label: String,
    val element: Element,
    val level: Int,
    val price: Long,
    val multiplier: Float,
    val radius: Float,
    val cooldown: Float,
    val mpCost: Int,
    val description: String,
    val selfCentered: Boolean = false,
    val secret: Boolean = false,
    /** Skill job: hanya untuk class ini, terbuka di rank [rank] (tidak dibeli, tidak di toko). */
    val cls: CharClass? = null,
    val rank: Int = 0,
    val effect: JobEffect = JobEffect.NONE,
    val effectValue: Float = 0f,
    /** Gulungan: jalur kelas yang boleh mempelajarinya, tingkat kelangkaan, harga Diamond (0 = dibeli dengan Gold). */
    val path: ScrollPath? = null,
    val tier: ScrollTier? = null,
    val diamond: Long = 0,
    /** Koreografi 3D yang dipakai (skillfx.gd); kosong = id skill ini. */
    val fx: String = "",
    /** Skill khas cabang: hanya untuk karakter yang memilih cabang ini. */
    val branch: ClassBranch? = null,
    /** Skill Hidden Class: hanya aktif selama senjata khasnya dipegang. */
    val hidden: HiddenClass? = null,
) {
    // ---------------- Gulungan skill langka: khusus kelas (path), tingkat Bumi sampai Dewa ----------------
    GALE_BLADE("Gale Blade", Element.WIND, 10, 8_000, 1.9f, 0f, 4f, 10, "Tebasan angin jarak jauh ke satu musuh.", path = ScrollPath.SWORD, tier = ScrollTier.EARTH),
    SC_TWIN_FANG("Twin Fang Cross", Element.WIND, 14, 15_000, 2.4f, 0f, 5f, 14, "Dua tebasan menyilang ke satu musuh.", path = ScrollPath.SWORD, tier = ScrollTier.EARTH, fx = "SW_VARC"),
    SC_MOON_DANCE("Moon Slash Dance", Element.ICE, 35, 90_000, 3.1f, 0f, 7f, 20, "Tarian pedang sabit bulan ke satu musuh.", path = ScrollPath.SWORD, tier = ScrollTier.SKY, fx = "SW_OCTAVE"),
    SC_LOTUS("Whirling Lotus", Element.HOLY, 65, 450_000, 3.6f, 200f, 9f, 26, "Pusaran pedang berbentuk teratai menebas semua musuh di sekeliling.", selfCentered = true, path = ScrollPath.SWORD, tier = ScrollTier.STAR, fx = "SW_HSQUARE"),
    SC_SKY_SPLIT("Sky Splitter", Element.LIGHTNING, 70, 600_000, 4.4f, 0f, 10f, 28, "Menerjang secepat kilat, target pingsan 1,2 detik.", effect = JobEffect.DASH_STUN, effectValue = 1.2f, path = ScrollPath.SWORD, tier = ScrollTier.STAR, fx = "SW_SONIC"),
    SC_DRAGON_STAR("Dragon Star Stream", Element.FIRE, 110, 3_500_000, 5.0f, 190f, 13f, 36, "Rentetan tebasan naga menghujani area target.", path = ScrollPath.SWORD, tier = ScrollTier.HEAVEN, fx = "SW_STARBURST"),
    SC_KERIS("Keris of Creation", Element.HOLY, 150, 0, 6.4f, 260f, 18f, 48, "Keris pusaka membelah langit; 15% damage menjadi HP.", selfCentered = true, effect = JobEffect.LIFESTEAL, effectValue = 0.15f, path = ScrollPath.SWORD, tier = ScrollTier.GOD, diamond = 12_000, fx = "SW_TEMPEST"),
    STONE_SPIKE("Stone Spike", Element.EARTH, 12, 12_000, 2.3f, 80f, 6f, 14, "Duri batu muncul dari tanah di bawah target.", path = ScrollPath.GUARD, tier = ScrollTier.EARTH),
    SC_TITAN_BASH("Titan Bash", Element.EARTH, 36, 95_000, 2.8f, 0f, 8f, 20, "Hantaman perisai raksasa, target pingsan 1,8 detik.", effect = JobEffect.STUN, effectValue = 1.8f, path = ScrollPath.GUARD, tier = ScrollTier.SKY, fx = "KN_BASH"),
    SC_MOUNTAIN("Mountain Smash", Element.EARTH, 66, 480_000, 3.5f, 220f, 10f, 26, "Menghantam bumi seberat gunung; musuh sekitar melambat 4 detik.", selfCentered = true, effect = JobEffect.SLOW, effectValue = 4f, path = ScrollPath.GUARD, tier = ScrollTier.STAR, fx = "KN_SMASH"),
    SC_ROYAL_JUDGE("Royal Judgment", Element.HOLY, 112, 3_600_000, 4.7f, 210f, 14f, 36, "Pedang raja turun dari langit, musuh pingsan 1,8 detik.", effect = JobEffect.STUN, effectValue = 1.8f, path = ScrollPath.GUARD, tier = ScrollTier.HEAVEN, fx = "KN_JUDGE"),
    SC_CANDI("Candi Colossus Quake", Element.EARTH, 150, 0, 5.9f, 280f, 19f, 48, "Arca raksasa bangkit: semua musuh terpancing dan DEF +35%.", selfCentered = true, effect = JobEffect.TAUNT_DEF, effectValue = 0.35f, path = ScrollPath.GUARD, tier = ScrollTier.GOD, diamond = 12_000, fx = "KN_ROAR"),
    SC_NEEDLE("Night Needle", Element.SHADOW, 10, 9_000, 2.2f, 0f, 4f, 10, "Tusukan senyap dari balik bayangan.", path = ScrollPath.THIEF, tier = ScrollTier.EARTH, fx = "AS_BACKSTAB"),
    SC_TOXIC_RAIN("Toxic Rain", Element.SHADOW, 35, 90_000, 2.6f, 170f, 8f, 20, "Hujan jarum beracun di area target.", effect = JobEffect.POISON, path = ScrollPath.THIEF, tier = ScrollTier.SKY, fx = "AS_DEATHMARK"),
    SC_MIRAGE("Mirage Flurry", Element.SHADOW, 65, 450_000, 4.3f, 0f, 10f, 26, "Bayangan-bayangan menyayat satu musuh; 12% damage menjadi HP.", effect = JobEffect.LIFESTEAL, effectValue = 0.12f, path = ScrollPath.THIEF, tier = ScrollTier.STAR, fx = "AS_THOUSAND"),
    SC_HUNDRED("Hundred Blades", Element.WIND, 110, 3_500_000, 4.9f, 220f, 12f, 34, "Seratus belati terbang ke segala arah.", selfCentered = true, path = ScrollPath.THIEF, tier = ScrollTier.HEAVEN, fx = "AS_FAN"),
    SC_ECLIPSE("Lunar Verdict", Element.SHADOW, 150, 0, 6.6f, 180f, 18f, 46, "Gerhana menelan area target, lalu semua di dalamnya dieksekusi.", effect = JobEffect.POISON, path = ScrollPath.THIEF, tier = ScrollTier.GOD, diamond = 12_000, fx = "AS_DEATHMARK"),
    SC_FALCON("Falcon Arrow", Element.WIND, 10, 9_000, 2.2f, 0f, 4f, 10, "Panah secepat elang ke satu musuh.", path = ScrollPath.ARCHER, tier = ScrollTier.EARTH, fx = "AR_POWER"),
    THUNDER_STRIKE("Thunder Strike", Element.LIGHTNING, 35, 90_000, 3.0f, 130f, 7f, 22, "Petir menyambar target dan musuh di sekitarnya.", path = ScrollPath.ARCHER, tier = ScrollTier.SKY),
    SC_COMET_VOLLEY("Comet Volley", Element.ICE, 65, 450_000, 3.7f, 200f, 9f, 26, "Panah-panah komet membekukan langkah musuh 3 detik.", effect = JobEffect.SLOW, effectValue = 3f, path = ScrollPath.ARCHER, tier = ScrollTier.STAR, fx = "AR_MULTI"),
    SC_SKY_RAIN("Sky Rain", Element.WIND, 110, 3_500_000, 4.9f, 260f, 13f, 34, "Langit menurunkan hujan panah di area luas.", path = ScrollPath.ARCHER, tier = ScrollTier.HEAVEN, fx = "AR_STORM"),
    SC_GARUDA("Garuda Arrow", Element.FIRE, 150, 0, 6.6f, 200f, 18f, 46, "Panah Garuda membakar langit, musuh pingsan 1,5 detik.", effect = JobEffect.STUN, effectValue = 1.5f, path = ScrollPath.ARCHER, tier = ScrollTier.GOD, diamond = 12_000, fx = "AR_PHOENIX"),
    FIREBALL("Fireball", Element.FIRE, 10, 9_000, 2.2f, 100f, 5f, 14, "Bola api meledak dan membakar musuh di sekitar target.", path = ScrollPath.MAGE, tier = ScrollTier.EARTH),
    FROST_NOVA("Frost Nova", Element.ICE, 35, 90_000, 2.6f, 190f, 8f, 20, "Ledakan es di sekeliling. Musuh membeku 2 detik.", selfCentered = true, path = ScrollPath.MAGE, tier = ScrollTier.SKY),
    SC_STORM_CHAIN("Storm Chain", Element.LIGHTNING, 65, 450_000, 3.9f, 220f, 9f, 28, "Badai petir melompat dari musuh ke musuh.", path = ScrollPath.MAGE, tier = ScrollTier.STAR, fx = "MG_CHAIN"),
    SC_GLACIAL("Glacial Age", Element.ICE, 105, 3_200_000, 4.6f, 270f, 14f, 38, "Zaman es turun di sekeliling; musuh melambat 5 detik.", selfCentered = true, effect = JobEffect.SLOW, effectValue = 5f, path = ScrollPath.MAGE, tier = ScrollTier.HEAVEN, fx = "MG_BLIZZARD"),
    SC_INFERNO("Inferno Comet", Element.FIRE, 115, 3_800_000, 5.2f, 220f, 14f, 40, "Komet api menghantam area target.", path = ScrollPath.MAGE, tier = ScrollTier.HEAVEN, fx = "MG_METEOR"),
    SC_BIGBANG("Big Bang Meteor", Element.FIRE, 150, 0, 6.8f, 280f, 20f, 54, "Bintang runtuh menghapus area target, musuh pingsan 1,5 detik.", effect = JobEffect.STUN, effectValue = 1.5f, path = ScrollPath.MAGE, tier = ScrollTier.GOD, diamond = 12_000, fx = "MG_METEOR"),
    SC_SPARK("Sacred Spark", Element.HOLY, 10, 9_000, 2.0f, 0f, 4f, 10, "Percikan cahaya suci menghukum satu musuh.", path = ScrollPath.CLERIC, tier = ScrollTier.EARTH, fx = "CL_SMITE"),
    HOLY_LANCE("Holy Lance", Element.HOLY, 35, 90_000, 2.8f, 0f, 5f, 18, "Tombak cahaya menembus satu musuh dan memulihkan 10% HP.", path = ScrollPath.CLERIC, tier = ScrollTier.SKY),
    SC_ANGEL_NOVA("Angel Nova", Element.HOLY, 65, 450_000, 3.2f, 210f, 10f, 26, "Ledakan sayap malaikat; pulihkan 12% HP.", selfCentered = true, effect = JobEffect.HEAL, effectValue = 0.12f, path = ScrollPath.CLERIC, tier = ScrollTier.STAR, fx = "CL_NOVA"),
    SC_HEAVEN_CROSS("Heavenly Cross", Element.HOLY, 110, 3_500_000, 4.4f, 240f, 14f, 36, "Salib surgawi menyala di sekeliling; pulihkan 18% HP.", selfCentered = true, effect = JobEffect.HEAL, effectValue = 0.18f, path = ScrollPath.CLERIC, tier = ScrollTier.HEAVEN, fx = "CL_CROSS"),
    SC_DEWATA("Light of the Dewata", Element.HOLY, 150, 0, 5.8f, 280f, 20f, 50, "Cahaya para dewata menyapu musuh dan memulihkan 35% HP.", selfCentered = true, effect = JobEffect.HEAL, effectValue = 0.35f, path = ScrollPath.CLERIC, tier = ScrollTier.GOD, diamond = 12_000, fx = "CL_CROSS"),
    SC_DEMON_FANG("Demon Fang", Element.SHADOW, 30, 60_000, 2.6f, 0f, 5f, 14, "Menerjang seperti taring iblis, target pingsan 1 detik.", effect = JobEffect.DASH_STUN, effectValue = 1f, path = ScrollPath.DEMON, tier = ScrollTier.EARTH, fx = "KN_CHARGE"),
    SC_BLOOD_MOON("Blood Moon", Element.FIRE, 65, 500_000, 4.5f, 0f, 10f, 28, "Bulan darah menyayat satu musuh; 20% damage menjadi HP.", effect = JobEffect.LIFESTEAL, effectValue = 0.2f, path = ScrollPath.DEMON, tier = ScrollTier.STAR, fx = "SW_OCTAVE"),
    SC_ABYSS("Abyss Gate", Element.SHADOW, 110, 4_000_000, 5.2f, 250f, 14f, 40, "Gerbang jurang terbuka di sekeliling; musuh melambat 4 detik.", selfCentered = true, effect = JobEffect.SLOW, effectValue = 4f, path = ScrollPath.DEMON, tier = ScrollTier.HEAVEN, fx = "BLACK_ROSE"),
    SC_KALA("Wrath of Batara Kala", Element.SHADOW, 150, 0, 7.0f, 280f, 20f, 56, "Murka penelan waktu melahap semua di sekeliling; 20% damage menjadi HP.", selfCentered = true, effect = JobEffect.LIFESTEAL, effectValue = 0.2f, path = ScrollPath.DEMON, tier = ScrollTier.GOD, diamond = 15_000, fx = "BLACK_ROSE"),
    // ---------------- Skill job per class & rank (rank 1 dasar, rank 2-4 bertambah) ----------------
    SW_VARC("Vertical Arc", Element.WIND, 5, 0, 2.0f, 0.0f, 5.0f, 10, "Tebasan vertikal cepat ke satu musuh.", selfCentered = false, cls = CharClass.SWORDSMAN, rank = 1, effect = JobEffect.NONE, effectValue = 0.0f),
    SW_HSQUARE("Horizontal Square", Element.WIND, 20, 0, 2.4f, 140.0f, 7.0f, 16, "Empat tebasan berputar mengenai musuh di sekeliling.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 2, effect = JobEffect.NONE, effectValue = 0.0f),
    SW_SONIC("Sonic Charge", Element.EARTH, 20, 0, 2.2f, 0.0f, 8.0f, 14, "Menerjang ke target dan membuatnya pingsan 1 detik.", selfCentered = false, cls = CharClass.SWORDSMAN, rank = 2, effect = JobEffect.DASH_STUN, effectValue = 1.0f),
    SW_OCTAVE("Howling Octave", Element.WIND, 50, 0, 3.2f, 0.0f, 9.0f, 22, "Delapan tebasan beruntun ke satu musuh.", selfCentered = false, cls = CharClass.SWORDSMAN, rank = 3, effect = JobEffect.NONE, effectValue = 0.0f),
    SW_CRY("Battle Cry", Element.HOLY, 50, 0, 0.0f, 0.0f, 25.0f, 20, "Teriakan perang: ATK +30% selama 12 detik.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 3, effect = JobEffect.ATK_UP, effectValue = 0.3f),
    SW_STARBURST("Starburst Stream", Element.LIGHTNING, 80, 0, 4.4f, 150.0f, 12.0f, 30, "Rentetan 16 tebasan bercahaya di area target.", selfCentered = false, cls = CharClass.SWORDSMAN, rank = 4, effect = JobEffect.NONE, effectValue = 0.0f),
    SW_TEMPEST("Blade Tempest", Element.WIND, 80, 0, 3.6f, 240.0f, 14.0f, 34, "Badai pedang di sekeliling; 15% damage menjadi HP.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 4, effect = JobEffect.LIFESTEAL, effectValue = 0.15f),
    KN_BASH("Shield Bash", Element.EARTH, 5, 0, 1.7f, 0.0f, 6.0f, 10, "Hantaman perisai, musuh pingsan 1,2 detik.", selfCentered = false, cls = CharClass.KNIGHT, rank = 1, effect = JobEffect.STUN, effectValue = 1.2f),
    KN_WALL("Iron Wall", Element.HOLY, 20, 0, 0.0f, 0.0f, 22.0f, 18, "DEF +40% selama 12 detik.", selfCentered = true, cls = CharClass.KNIGHT, rank = 2, effect = JobEffect.DEF_UP, effectValue = 0.4f),
    KN_SMASH("Ground Smash", Element.EARTH, 20, 0, 2.3f, 160.0f, 8.0f, 16, "Menghantam tanah; musuh sekitar melambat 3 detik.", selfCentered = true, cls = CharClass.KNIGHT, rank = 2, effect = JobEffect.SLOW, effectValue = 3.0f),
    KN_CHARGE("Holy Charge", Element.HOLY, 50, 0, 2.8f, 0.0f, 9.0f, 20, "Menerjang dengan cahaya, target pingsan 1,5 detik.", selfCentered = false, cls = CharClass.KNIGHT, rank = 3, effect = JobEffect.DASH_STUN, effectValue = 1.5f),
    KN_ROAR("Provoke Roar", Element.EARTH, 50, 0, 1.2f, 260.0f, 16.0f, 14, "Memancing semua musuh sekitar dan DEF +20%.", selfCentered = true, cls = CharClass.KNIGHT, rank = 3, effect = JobEffect.TAUNT_DEF, effectValue = 0.2f),
    KN_AEGIS("Fortress Aegis", Element.HOLY, 80, 0, 0.0f, 0.0f, 30.0f, 30, "DEF +60% 12 detik dan pulihkan 20% HP.", selfCentered = true, cls = CharClass.KNIGHT, rank = 4, effect = JobEffect.GUARD, effectValue = 0.6f),
    KN_JUDGE("Judgment Blade", Element.HOLY, 80, 0, 4.0f, 180.0f, 13.0f, 32, "Pedang suci jatuh di area target, musuh pingsan 1,5 detik.", selfCentered = false, cls = CharClass.KNIGHT, rank = 4, effect = JobEffect.STUN, effectValue = 1.5f),
    AS_BACKSTAB("Backstab", Element.SHADOW, 5, 0, 2.4f, 0.0f, 5.0f, 10, "Tusukan dari bayangan ke satu musuh.", selfCentered = false, cls = CharClass.ASSASSIN, rank = 1, effect = JobEffect.NONE, effectValue = 0.0f),
    AS_VENOM("Venom Fang", Element.SHADOW, 20, 0, 1.8f, 0.0f, 7.0f, 12, "Belati beracun: racun 5 detik.", selfCentered = false, cls = CharClass.ASSASSIN, rank = 2, effect = JobEffect.POISON, effectValue = 0.0f),
    AS_STEP("Shadow Step", Element.SHADOW, 20, 0, 2.2f, 0.0f, 8.0f, 14, "Muncul di belakang target lalu menebas.", selfCentered = false, cls = CharClass.ASSASSIN, rank = 2, effect = JobEffect.DASH, effectValue = 0.0f),
    AS_SMOKE("Smoke Bomb", Element.SHADOW, 50, 0, 1.4f, 180.0f, 14.0f, 18, "Bom asap: musuh sekitar melambat 4 detik.", selfCentered = true, cls = CharClass.ASSASSIN, rank = 3, effect = JobEffect.SLOW, effectValue = 4.0f),
    AS_FAN("Fan of Knives", Element.WIND, 50, 0, 2.6f, 170.0f, 9.0f, 20, "Lemparan belati ke segala arah.", selfCentered = true, cls = CharClass.ASSASSIN, rank = 3, effect = JobEffect.NONE, effectValue = 0.0f),
    AS_THOUSAND("Thousand Cuts", Element.SHADOW, 80, 0, 4.6f, 0.0f, 12.0f, 30, "Seribu sayatan; 15% damage menjadi HP.", selfCentered = false, cls = CharClass.ASSASSIN, rank = 4, effect = JobEffect.LIFESTEAL, effectValue = 0.15f),
    AS_DEATHMARK("Death Mark", Element.SHADOW, 80, 0, 3.4f, 200.0f, 15.0f, 32, "Tanda maut di area target: racun 5 detik.", selfCentered = false, cls = CharClass.ASSASSIN, rank = 4, effect = JobEffect.POISON, effectValue = 0.0f),
    MG_MISSILE("Magic Missile", Element.LIGHTNING, 5, 0, 2.0f, 0.0f, 4.0f, 10, "Peluru sihir cepat ke satu musuh.", selfCentered = false, cls = CharClass.MAGE, rank = 1, effect = JobEffect.NONE, effectValue = 0.0f),
    MG_PILLAR("Flame Pillar", Element.FIRE, 20, 0, 2.6f, 110.0f, 7.0f, 18, "Pilar api menyembur di bawah target.", selfCentered = false, cls = CharClass.MAGE, rank = 2, effect = JobEffect.NONE, effectValue = 0.0f),
    MG_LANCE("Ice Lance", Element.ICE, 20, 0, 2.4f, 0.0f, 7.0f, 16, "Tombak es; target melambat 3 detik.", selfCentered = false, cls = CharClass.MAGE, rank = 2, effect = JobEffect.SLOW, effectValue = 3.0f),
    MG_CHAIN("Chain Lightning", Element.LIGHTNING, 50, 0, 3.0f, 200.0f, 9.0f, 24, "Petir melompat ke musuh-musuh di sekitar target.", selfCentered = false, cls = CharClass.MAGE, rank = 3, effect = JobEffect.NONE, effectValue = 0.0f),
    MG_SHIELD("Mana Shield", Element.ICE, 50, 0, 0.0f, 0.0f, 25.0f, 20, "Perisai mana: DEF +35% selama 12 detik.", selfCentered = true, cls = CharClass.MAGE, rank = 3, effect = JobEffect.DEF_UP, effectValue = 0.35f),
    MG_METEOR("Meteor Fall", Element.FIRE, 80, 0, 4.8f, 220.0f, 14.0f, 38, "Meteor jatuh menghantam area target.", selfCentered = false, cls = CharClass.MAGE, rank = 4, effect = JobEffect.NONE, effectValue = 0.0f),
    MG_BLIZZARD("Blizzard", Element.ICE, 80, 0, 3.6f, 260.0f, 15.0f, 36, "Badai salju di sekeliling; musuh melambat 4 detik.", selfCentered = true, cls = CharClass.MAGE, rank = 4, effect = JobEffect.SLOW, effectValue = 4.0f),
    AR_POWER("Power Shot", Element.WIND, 5, 0, 2.1f, 0.0f, 5.0f, 10, "Tembakan kuat ke satu musuh.", selfCentered = false, cls = CharClass.ARCHER, rank = 1, effect = JobEffect.NONE, effectValue = 0.0f),
    AR_MULTI("Multi Shot", Element.WIND, 20, 0, 2.0f, 150.0f, 7.0f, 14, "Lima panah sekaligus ke area target.", selfCentered = false, cls = CharClass.ARCHER, rank = 2, effect = JobEffect.NONE, effectValue = 0.0f),
    AR_SNARE("Snare Arrow", Element.EARTH, 20, 0, 1.6f, 0.0f, 8.0f, 12, "Panah jerat; target melambat 4 detik.", selfCentered = false, cls = CharClass.ARCHER, rank = 2, effect = JobEffect.SLOW, effectValue = 4.0f),
    AR_PIERCE("Piercing Arrow", Element.LIGHTNING, 50, 0, 3.2f, 0.0f, 9.0f, 20, "Panah petir menembus pertahanan.", selfCentered = false, cls = CharClass.ARCHER, rank = 3, effect = JobEffect.NONE, effectValue = 0.0f),
    AR_HAWK("Hawk Eye", Element.WIND, 50, 0, 0.0f, 0.0f, 25.0f, 18, "Mata elang: ATK +25% selama 12 detik.", selfCentered = true, cls = CharClass.ARCHER, rank = 3, effect = JobEffect.ATK_UP, effectValue = 0.25f),
    AR_STORM("Arrow Storm", Element.WIND, 80, 0, 4.0f, 240.0f, 13.0f, 32, "Hujan panah di area luas.", selfCentered = false, cls = CharClass.ARCHER, rank = 4, effect = JobEffect.NONE, effectValue = 0.0f),
    AR_PHOENIX("Phoenix Arrow", Element.FIRE, 80, 0, 4.6f, 120.0f, 14.0f, 34, "Panah api berbentuk phoenix meledak di target.", selfCentered = false, cls = CharClass.ARCHER, rank = 4, effect = JobEffect.NONE, effectValue = 0.0f),
    CL_SMITE("Smite", Element.HOLY, 5, 0, 1.8f, 0.0f, 5.0f, 10, "Hukuman cahaya ke satu musuh.", selfCentered = false, cls = CharClass.CLERIC, rank = 1, effect = JobEffect.NONE, effectValue = 0.0f),
    CL_HEAL("Heal Light", Element.HOLY, 20, 0, 0.0f, 0.0f, 8.0f, 16, "Memulihkan 25% HP.", selfCentered = true, cls = CharClass.CLERIC, rank = 2, effect = JobEffect.HEAL, effectValue = 0.25f),
    CL_NOVA("Holy Nova", Element.HOLY, 20, 0, 2.0f, 160.0f, 9.0f, 18, "Ledakan cahaya di sekeliling.", selfCentered = true, cls = CharClass.CLERIC, rank = 2, effect = JobEffect.NONE, effectValue = 0.0f),
    CL_BLESS("Blessing", Element.HOLY, 50, 0, 0.0f, 0.0f, 25.0f, 20, "Berkat: ATK & DEF +15% selama 12 detik.", selfCentered = true, cls = CharClass.CLERIC, rank = 3, effect = JobEffect.BLESS, effectValue = 0.15f),
    CL_PURIFY("Purify", Element.HOLY, 50, 0, 2.6f, 0.0f, 8.0f, 16, "Cahaya penyucian, target pingsan 1,5 detik.", selfCentered = false, cls = CharClass.CLERIC, rank = 3, effect = JobEffect.STUN, effectValue = 1.5f),
    CL_CROSS("Grand Cross", Element.HOLY, 80, 0, 4.2f, 200.0f, 14.0f, 34, "Salib agung di sekeliling; pulihkan 10% HP.", selfCentered = true, cls = CharClass.CLERIC, rank = 4, effect = JobEffect.HEAL, effectValue = 0.1f),
    CL_REVIVE("Resurrection Light", Element.HOLY, 80, 0, 0.0f, 0.0f, 40.0f, 40, "Pulihkan 60% HP dan DEF +30% selama 12 detik.", selfCentered = true, cls = CharClass.CLERIC, rank = 4, effect = JobEffect.GUARD, effectValue = 0.3f),
    // ---------------- Skill khas cabang job (rank 2-4), hanya untuk cabang yang dipilih ----------------
    BR_BM2("Tempest Flurry", Element.WIND, 20, 0, 2.9f, 0f, 8f, 18, "Tebasan beruntun tanpa jeda ke satu musuh.", cls = CharClass.SWORDSMAN, rank = 2, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.BLADEMASTER, fx = "SW_OCTAVE"),
    BR_BM3("Crossing Storm", Element.LIGHTNING, 50, 0, 3.4f, 180f, 10f, 24, "Badai tebasan silang di sekeliling.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 3, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.BLADEMASTER, fx = "SW_HSQUARE"),
    BR_BM4("Dual Blade Finale", Element.HOLY, 80, 0, 5.0f, 150f, 14f, 34, "Rangkaian penutup dua pedang di area target.", cls = CharClass.SWORDSMAN, rank = 4, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.BLADEMASTER, fx = "SW_STARBURST"),
    BR_BK2("Blood Rage", Element.FIRE, 20, 0, 0f, 0f, 22f, 15, "Amarah darah: ATK +35% selama 12 detik.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 2, effect = JobEffect.ATK_UP, effectValue = 0.35f, branch = ClassBranch.BERSERKER, fx = "SW_CRY"),
    BR_BK3("Savage Cleave", Element.FIRE, 50, 0, 3.3f, 190f, 10f, 24, "Tebasan buas di sekeliling; 12% damage menjadi HP.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 3, effect = JobEffect.LIFESTEAL, effectValue = 0.12f, branch = ClassBranch.BERSERKER, fx = "SW_TEMPEST"),
    BR_BK4("Bloodlord Ruin", Element.SHADOW, 80, 0, 4.8f, 220f, 14f, 34, "Kehancaran sang raja darah; 20% damage menjadi HP.", selfCentered = true, cls = CharClass.SWORDSMAN, rank = 4, effect = JobEffect.LIFESTEAL, effectValue = 0.2f, branch = ClassBranch.BERSERKER, fx = "BLACK_ROSE"),
    BR_PA2("Holy Aegis", Element.HOLY, 20, 0, 0f, 0f, 22f, 20, "Perisai suci: DEF +40% 12 detik dan pulihkan 20% HP.", selfCentered = true, cls = CharClass.KNIGHT, rank = 2, effect = JobEffect.GUARD, effectValue = 0.4f, branch = ClassBranch.PALADIN, fx = "KN_AEGIS"),
    BR_PA3("Crusader Strike", Element.HOLY, 50, 0, 3.2f, 0f, 9f, 22, "Menerjang dengan cahaya suci, target pingsan 1,3 detik.", cls = CharClass.KNIGHT, rank = 3, effect = JobEffect.DASH_STUN, effectValue = 1.3f, branch = ClassBranch.PALADIN, fx = "KN_CHARGE"),
    BR_PA4("Divine Verdict", Element.HOLY, 80, 0, 4.4f, 210f, 14f, 34, "Vonis langit di area target; pulihkan 12% HP.", cls = CharClass.KNIGHT, rank = 4, effect = JobEffect.HEAL, effectValue = 0.12f, branch = ClassBranch.PALADIN, fx = "KN_JUDGE"),
    BR_GU2("Provoke", Element.EARTH, 20, 0, 1.0f, 260f, 12f, 12, "Semua musuh sekitar mengincarmu dan DEF +50%.", selfCentered = true, cls = CharClass.KNIGHT, rank = 2, effect = JobEffect.TAUNT_DEF, effectValue = 0.5f, branch = ClassBranch.GUARDIAN, fx = "KN_ROAR"),
    BR_GU3("Bulwark Quake", Element.EARTH, 50, 0, 2.8f, 230f, 10f, 24, "Benteng menghantam tanah; musuh melambat 4 detik.", selfCentered = true, cls = CharClass.KNIGHT, rank = 3, effect = JobEffect.SLOW, effectValue = 4f, branch = ClassBranch.GUARDIAN, fx = "KN_SMASH"),
    BR_GU4("Aegis Lord Wall", Element.HOLY, 80, 0, 0f, 0f, 28f, 32, "Tembok sang penguasa: DEF +80% selama 12 detik.", selfCentered = true, cls = CharClass.KNIGHT, rank = 4, effect = JobEffect.DEF_UP, effectValue = 0.8f, branch = ClassBranch.GUARDIAN, fx = "KN_WALL"),
    BR_PH2("Vanish Strike", Element.SHADOW, 20, 0, 3.0f, 0f, 8f, 16, "Menghilang lalu menebas dari belakang target.", cls = CharClass.ASSASSIN, rank = 2, effect = JobEffect.DASH, effectValue = 0f, branch = ClassBranch.PHANTOM, fx = "AS_STEP"),
    BR_PH3("Phantom Barrage", Element.SHADOW, 50, 0, 3.8f, 0f, 10f, 24, "Bayangan menyerang bertubi-tubi ke satu musuh.", cls = CharClass.ASSASSIN, rank = 3, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.PHANTOM, fx = "AS_THOUSAND"),
    BR_PH4("Night Execution", Element.SHADOW, 80, 0, 5.4f, 0f, 13f, 32, "Eksekusi malam: satu tikaman mematikan.", cls = CharClass.ASSASSIN, rank = 4, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.PHANTOM, fx = "AS_BACKSTAB"),
    BR_VE2("Toxic Cloud", Element.EARTH, 20, 0, 1.8f, 200f, 10f, 18, "Awan racun di sekeliling: racun 5 detik.", selfCentered = true, cls = CharClass.ASSASSIN, rank = 2, effect = JobEffect.POISON, effectValue = 0.35f, branch = ClassBranch.VENOM, fx = "AS_SMOKE"),
    BR_VE3("Plague Fang", Element.SHADOW, 50, 0, 3.0f, 0f, 9f, 22, "Taring wabah: racun kuat 5 detik.", cls = CharClass.ASSASSIN, rank = 3, effect = JobEffect.POISON, effectValue = 0.5f, branch = ClassBranch.VENOM, fx = "AS_VENOM"),
    BR_VE4("Plague Domain", Element.SHADOW, 80, 0, 3.8f, 260f, 14f, 34, "Wilayah wabah di area target: racun pekat 5 detik.", cls = CharClass.ASSASSIN, rank = 4, effect = JobEffect.POISON, effectValue = 0.6f, branch = ClassBranch.VENOM, fx = "AS_DEATHMARK"),
    BR_AM2("Arcane Meteor", Element.FIRE, 20, 0, 2.9f, 170f, 9f, 24, "Meteor sihir jatuh di area target.", cls = CharClass.MAGE, rank = 2, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.ARCHMAGE, fx = "MG_METEOR"),
    BR_AM3("Elemental Burst", Element.ICE, 50, 0, 3.5f, 230f, 11f, 28, "Ledakan unsur di sekeliling; musuh melambat 3 detik.", selfCentered = true, cls = CharClass.MAGE, rank = 3, effect = JobEffect.SLOW, effectValue = 3f, branch = ClassBranch.ARCHMAGE, fx = "MG_BLIZZARD"),
    BR_AM4("Cataclysm", Element.FIRE, 80, 0, 5.2f, 260f, 15f, 42, "Bencana dari langit: musuh pingsan 1 detik.", cls = CharClass.MAGE, rank = 4, effect = JobEffect.STUN, effectValue = 1f, branch = ClassBranch.ARCHMAGE, fx = "MG_METEOR"),
    BR_SU2("Summon: Fire Spirit", Element.FIRE, 20, 0, 0f, 0f, 30f, 26, "Panggil Roh Api selama 40 detik: menyerang dan membakar musuhmu.", selfCentered = true, cls = CharClass.MAGE, rank = 2, effect = JobEffect.SUMMON, effectValue = 1.0f, branch = ClassBranch.SUMMONER, fx = "SPIRIT"),
    BR_SU3("Summon: Stone Golem", Element.EARTH, 50, 0, 0f, 0f, 36f, 32, "Panggil Golem Batu selama 40 detik: membuat musuh pingsan, DEF-mu +25%.", selfCentered = true, cls = CharClass.MAGE, rank = 3, effect = JobEffect.SUMMON, effectValue = 1.4f, branch = ClassBranch.SUMMONER, fx = "GOLEM"),
    BR_SU4("Summon: Phoenix", Element.HOLY, 80, 0, 0f, 0f, 42f, 42, "Panggil Phoenix selama 40 detik: api suci di area luas, ATK-mu +20%.", selfCentered = true, cls = CharClass.MAGE, rank = 4, effect = JobEffect.SUMMON, effectValue = 2.0f, branch = ClassBranch.SUMMONER, fx = "PHOENIX"),
    BR_SN2("Deadeye", Element.LIGHTNING, 20, 0, 3.2f, 0f, 8f, 18, "Tembakan bidik yang menembus pertahanan.", cls = CharClass.ARCHER, rank = 2, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.SNIPER, fx = "AR_PIERCE"),
    BR_SN3("Headhunter", Element.SHADOW, 50, 0, 4.0f, 0f, 10f, 24, "Panah pemburu kepala, target pingsan 1 detik.", cls = CharClass.ARCHER, rank = 3, effect = JobEffect.STUN, effectValue = 1f, branch = ClassBranch.SNIPER, fx = "AR_PIERCE"),
    BR_SN4("Sky Hunter Shot", Element.HOLY, 80, 0, 5.6f, 0f, 13f, 32, "Satu panah dari langit untuk satu nyawa.", cls = CharClass.ARCHER, rank = 4, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.SNIPER, fx = "AR_PHOENIX"),
    BR_TE2("Arrow Rain", Element.WIND, 20, 0, 2.3f, 220f, 9f, 20, "Hujan panah di area target.", cls = CharClass.ARCHER, rank = 2, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.TEMPEST, fx = "AR_STORM"),
    BR_TE3("Storm Volley", Element.LIGHTNING, 50, 0, 3.0f, 240f, 10f, 24, "Salvo badai; musuh melambat 3 detik.", cls = CharClass.ARCHER, rank = 3, effect = JobEffect.SLOW, effectValue = 3f, branch = ClassBranch.TEMPEST, fx = "AR_MULTI"),
    BR_TE4("Tempest Lord Barrage", Element.WIND, 80, 0, 4.5f, 280f, 14f, 34, "Ribuan panah badai menutup langit.", cls = CharClass.ARCHER, rank = 4, effect = JobEffect.NONE, effectValue = 0f, branch = ClassBranch.TEMPEST, fx = "AR_STORM"),
    BR_SA2("Sanctuary", Element.HOLY, 20, 0, 0f, 0f, 14f, 24, "Lingkaran suci: pulihkan 35% HP.", selfCentered = true, cls = CharClass.CLERIC, rank = 2, effect = JobEffect.HEAL, effectValue = 0.35f, branch = ClassBranch.SAINT, fx = "CL_HEAL"),
    BR_SA3("Angelic Choir", Element.HOLY, 50, 0, 0f, 0f, 26f, 28, "Paduan suara malaikat: ATK dan DEF +30% selama 12 detik.", selfCentered = true, cls = CharClass.CLERIC, rank = 3, effect = JobEffect.BLESS, effectValue = 0.3f, branch = ClassBranch.SAINT, fx = "CL_BLESS"),
    BR_SA4("Miracle", Element.HOLY, 80, 0, 0f, 0f, 34f, 42, "Mukjizat: pulihkan 70% HP.", selfCentered = true, cls = CharClass.CLERIC, rank = 4, effect = JobEffect.HEAL, effectValue = 0.7f, branch = ClassBranch.SAINT, fx = "CL_REVIVE"),
    BR_MO2("Hundred Palms", Element.HOLY, 20, 0, 2.7f, 0f, 8f, 16, "Pukulan cahaya beruntun, target pingsan 1 detik.", cls = CharClass.CLERIC, rank = 2, effect = JobEffect.STUN, effectValue = 1f, branch = ClassBranch.MONK, fx = "SW_OCTAVE"),
    BR_MO3("Dragon Palm", Element.FIRE, 50, 0, 3.4f, 150f, 10f, 24, "Telapak naga menghantam area target, musuh pingsan 1,2 detik.", cls = CharClass.CLERIC, rank = 3, effect = JobEffect.STUN, effectValue = 1.2f, branch = ClassBranch.MONK, fx = "KN_JUDGE"),
    BR_MO4("Nirvana Fist", Element.HOLY, 80, 0, 5.0f, 0f, 13f, 32, "Tinju nirwana; 15% damage menjadi HP.", cls = CharClass.CLERIC, rank = 4, effect = JobEffect.LIFESTEAL, effectValue = 0.15f, branch = ClassBranch.MONK, fx = "KN_CHARGE"),
    // ---------------- Hidden Class: empat skill per kelas, mekaniknya di godot/scripts/hidden.gd ----------------
    HC_AB1("Abyssal Cleave", Element.SHADOW, 30, 0, 3.4f, 170f, 6f, 18, "Tebasan sabit void jarak menengah: menembus 40% DEF dan 15% damage menjadi HP.", effect = JobEffect.LIFESTEAL, effectValue = 0.15f, hidden = HiddenClass.ABYSSAL),
    BLACK_ROSE("Dark Requiem", Element.SHADOW, 30, 0, 4.0f, 220f, 10f, 30, "Pedang diangkat ke langit, petir hitam turun, lalu hentakan meretakkan tanah di sekeliling.", selfCentered = true, effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.ABYSSAL),
    HC_AB3("Grasp of Rahu", Element.SHADOW, 60, 0, 2.8f, 260f, 12f, 26, "Mulut gerhana terbuka dan menyeret semua musuh ke kakimu; mereka melambat 3 detik.", selfCentered = true, effect = JobEffect.SLOW, effectValue = 3f, hidden = HiddenClass.ABYSSAL),
    HC_AB4("Void Domain", Element.SHADOW, 90, 0, 6.0f, 250f, 45f, 55, "ULTIMATE: kubah gerhana 8 detik. Musuh di dalam melambat dan terbakar void tiap detik, kecepatan seranganmu +35%.", selfCentered = true, effect = JobEffect.SLOW, effectValue = 2f, hidden = HiddenClass.ABYSSAL),
    HC_AE1("Radiant Bastion", Element.HOLY, 30, 0, 0f, 0f, 24f, 26, "Perisai cahaya setebal 30% HP untukmu dan party selama 10 detik; 25% damage dipantulkan ke penyerang.", selfCentered = true, effect = JobEffect.DEF_UP, effectValue = 0.3f, hidden = HiddenClass.AEGIS),
    HC_AE2("Sunlance Charge", Element.HOLY, 30, 0, 3.1f, 0f, 8f, 18, "Menerjang dengan halberd menyala, target pingsan 1,5 detik.", effect = JobEffect.DASH_STUN, effectValue = 1.5f, hidden = HiddenClass.AEGIS),
    HC_AE3("Halo of Dawn", Element.HOLY, 60, 0, 3.0f, 220f, 12f, 28, "Roda Surya berputar di sekeliling; kamu dan party pulih 15% HP.", selfCentered = true, effect = JobEffect.HEAL, effectValue = 0.15f, hidden = HiddenClass.AEGIS),
    HC_AE4("Sanctuary Judgment", Element.HOLY, 90, 0, 5.8f, 300f, 42f, 55, "ULTIMATE: hentakan halberd memanggil hujan sinar emas. Party pulih 40% HP, musuh di area luas pingsan 2,5 detik.", selfCentered = true, effect = JobEffect.STUN, effectValue = 2.5f, hidden = HiddenClass.AEGIS),
    HC_CH1("Temporal Piercing", Element.LIGHTNING, 30, 0, 3.3f, 0f, 7f, 16, "Panah waktu menembus semua musuh dalam satu garis lurus; bila kritikal, cooldown skill dasar langsung selesai.", effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.CHRONO),
    HC_CH2("Rewind Step", Element.ICE, 30, 0, 0f, 0f, 20f, 20, "Memutar waktu 4 detik ke belakang: kembali ke tempat semula dengan HP tertinggimu saat itu.", selfCentered = true, effect = JobEffect.HEAL, effectValue = 0.1f, hidden = HiddenClass.CHRONO),
    HC_CH3("Clockwork Volley", Element.ICE, 60, 0, 3.6f, 210f, 10f, 26, "Dua belas panah jatuh seperti angka jam; musuh melambat 3 detik.", effect = JobEffect.SLOW, effectValue = 3f, hidden = HiddenClass.CHRONO),
    HC_CH4("Time Stasis Field", Element.ICE, 90, 0, 4.6f, 270f, 45f, 55, "ULTIMATE: waktu berhenti di dalam lingkaran selama 3,5 detik, lalu separuh damage yang masuk selama itu meledak lagi.", effect = JobEffect.STUN, effectValue = 3.5f, hidden = HiddenClass.CHRONO),
    HC_NI1("Mirage Step", Element.SHADOW, 30, 0, 3.2f, 0f, 6f, 15, "Muncul di belakang target. Dua kembaran bayangan ikut menebas dengan damage murni yang mengabaikan DEF.", effect = JobEffect.DASH, effectValue = 0f, hidden = HiddenClass.NIGHTFALL),
    HC_NI2("Crimson Orbit", Element.FIRE, 30, 0, 3.2f, 180f, 8f, 20, "Kedua cakra berputar melewati area target lalu kembali ke tanganmu, melukai dua kali.", effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.NIGHTFALL),
    HC_NI3("Nameless Mist", Element.SHADOW, 60, 0, 0f, 0f, 24f, 20, "Kabut hitam 10 detik: ATK +30% dan peluang menghindar +35%.", selfCentered = true, effect = JobEffect.ATK_UP, effectValue = 0.3f, hidden = HiddenClass.NIGHTFALL),
    HC_NI4("Eclipse Execution", Element.SHADOW, 90, 0, 8.2f, 150f, 42f, 52, "ULTIMATE: target dikurung badai tebasan bayangan. Selama eksekusi kamu tidak bisa disentuh.", effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.NIGHTFALL),
    HC_WE1("Rift Armory", Element.LIGHTNING, 30, 0, 0f, 0f, 24f, 28, "Empat portal terbuka di belakangmu selama 15 detik. Setiap skill yang kamu lepas membuat semuanya menembakkan senjata cahaya.", selfCentered = true, effect = JobEffect.ATK_UP, effectValue = 0.1f, hidden = HiddenClass.WEAVER),
    HC_WE2("Star Lance", Element.LIGHTNING, 30, 0, 3.3f, 120f, 6f, 18, "Tombak bintang keluar dari portal dan meledak di target.", effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.WEAVER),
    HC_WE3("Gravity Loom", Element.SHADOW, 60, 0, 3.8f, 240f, 12f, 30, "Simpul gravitasi menarik semua musuh ke satu titik lalu runtuh; musuh melambat 3 detik.", effect = JobEffect.SLOW, effectValue = 3f, hidden = HiddenClass.WEAVER),
    HC_WE4("Sovereign Manifestation", Element.HOLY, 90, 0, 5.0f, 0f, 48f, 60, "ULTIMATE: Penjaga Astral turun selama 15 detik, menarik perhatian musuh dan menembakkan sinar ke area luas.", selfCentered = true, effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.WEAVER),
    HC_VA1("Tempest Blitz", Element.WIND, 30, 0, 4.0f, 170f, 7f, 20, "Delapan tebasan sambil menembus kerumunan; zirah musuh retak (DEF -30% selama 6 detik).", effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.VALKYRIE),
    HC_VA2("Thunder Rend", Element.LIGHTNING, 30, 0, 3.3f, 0f, 6f, 17, "Gelombang petir emas membelah garis lurus di depanmu.", effect = JobEffect.NONE, effectValue = 0f, hidden = HiddenClass.VALKYRIE),
    HC_VA3("Skybreaker Rhythm", Element.WIND, 60, 0, 0f, 0f, 24f, 20, "Angin perak 10 detik: kecepatan serangan +40%, ATK +15%.", selfCentered = true, effect = JobEffect.ATK_UP, effectValue = 0.15f, hidden = HiddenClass.VALKYRIE),
    HC_VA4("Skyfall Ascension", Element.LIGHTNING, 90, 0, 7.4f, 280f, 42f, 55, "ULTIMATE: kedua bilah menyatu menjadi tombak. Melompat ke langit lalu menghujam, gelombang petir beruntun, musuh pingsan 1,5 detik.", selfCentered = true, effect = JobEffect.STUN, effectValue = 1.5f, hidden = HiddenClass.VALKYRIE),
    ;

    /** Skill yang didapat dari kelas (bukan gulungan yang dibeli). */
    val isJob: Boolean get() = cls != null || hidden != null

    /** Boleh dipelajari karakter ini? Yang sudah terlanjur dipelajari tetap bisa dipakai. */
    fun scrollFor(c: CharacterState): Boolean = path?.open(c) == true

    /** Skill job bisa dipasang bila class cocok dan rank sudah tercapai; skill Hidden Class menurut level. */
    fun jobUsable(c: CharacterState): Boolean = if (hidden != null) c.hidden == hidden && c.level >= level else
        c.charClass == cls && c.classRank >= rank && (branch == null || c.branch == branch)

    companion object {
        fun get(id: String?): ScrollSkill? = entries.firstOrNull { it.name == id }
    }
}

/** Efek tambahan skill job. */
enum class JobEffect { NONE, STUN, POISON, SLOW, HEAL, ATK_UP, DEF_UP, BLESS, GUARD, DASH, DASH_STUN, LIFESTEAL, TAUNT_DEF,
    /** Memanggil roh yang bertarung bersama pemain (dunia 3D). */ SUMMON }
