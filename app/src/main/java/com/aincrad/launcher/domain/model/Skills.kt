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
) {
    GALE_BLADE("Gale Blade", Element.WIND, 3, 2_000, 1.8f, 0f, 4f, 10, "Tebasan angin jarak jauh ke satu musuh."),
    FIREBALL("Fireball", Element.FIRE, 6, 5_000, 2.2f, 100f, 5f, 14, "Bola api meledak dan membakar musuh di sekitar target."),
    FROST_NOVA("Frost Nova", Element.ICE, 10, 12_000, 1.6f, 180f, 8f, 18, "Ledakan es di sekeliling. Musuh membeku 2 detik.", selfCentered = true),
    STONE_SPIKE("Stone Spike", Element.EARTH, 14, 20_000, 2.6f, 70f, 6f, 16, "Duri batu muncul dari tanah di bawah target."),
    THUNDER_STRIKE("Thunder Strike", Element.LIGHTNING, 20, 40_000, 3.0f, 130f, 7f, 22, "Petir menyambar target dan musuh di sekitarnya."),
    HOLY_LANCE("Holy Lance", Element.HOLY, 25, 60_000, 2.8f, 0f, 5f, 18, "Tombak cahaya menembus satu musuh dan memulihkan 10% HP."),
    BLACK_ROSE("Dark Requiem", Element.SHADOW, 30, 0, 4.0f, 220f, 10f, 30, "Skill rahasia Dark Knight: gelombang kegelapan menebas semua musuh di sekitar.", selfCentered = true, secret = true),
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
    ;

    val isJob: Boolean get() = cls != null

    /** Skill job bisa dipasang bila class cocok (termasuk hybrid Dark Knight) dan rank sudah tercapai. */
    fun jobUsable(c: CharacterState): Boolean =
        cls != null && (c.charClass == cls || (c.isSecretClass && cls in c.hybrid)) && c.classRank >= rank

    companion object {
        fun get(id: String?): ScrollSkill? = entries.firstOrNull { it.name == id }
    }
}

/** Efek tambahan skill job. */
enum class JobEffect { NONE, STUN, POISON, SLOW, HEAL, ATK_UP, DEF_UP, BLESS, GUARD, DASH, DASH_STUN, LIFESTEAL, TAUNT_DEF }

/** Secret Job "Dark Knight": gabungan sampai 3 kelas. Dibuka lewat Special Story Ksatria Hitam Zarek (Pelabuhan Hujung Galuh). */
object SecretClass {
    /** Kode internal untuk memulai ujian (dipakai dialog Ksatria Hitam). */
    const val CODE = "dark knight"
    const val MIN_LEVEL = 30
    const val COST = 100_000L
    const val MAX_CLASSES = 3

    /** Tahap: 0 belum, 1 kode diterima (kuis), 2 kuis lulus, 3 bangkit (kelas hybrid aktif). */
    const val STAGE_NONE = 0
    const val STAGE_QUIZ = 1
    const val STAGE_TRIAL = 2
    const val STAGE_AWAKENED = 3

    data class Question(val text: String, val options: List<String>, val answer: Int)

    val quiz = listOf(
        Question("Berapa jumlah lantai kastil melayang Aincrad?", listOf("10", "50", "100", "75"), 2),
        Question("Siapa penguasa lantai 1 yang harus dikalahkan untuk membuka lantai 2?", listOf("Kobold Overlord", "Dire Wolf", "Little Treant", "Giant Hornet"), 0),
        Question("Desa elf yang dijaga Pohon Dunia bernama…", listOf("Hujung Galuh", "Tumapel", "Tarik", "Sunda Land"), 2),
        Question("Apa yang tercatat di Monumen Kehidupan Sunda Land?", listOf("Harga barang", "Nama para pemain", "Peta lantai", "Daftar monster"), 1),
        Question("Apa nama Secret Job yang ditawarkan Ksatria Hitam?", listOf("Paladin", "Dark Knight", "Sword Saint", "Nightlord"), 1),
    )

    fun matches(code: String): Boolean = code.trim().lowercase().replace(Regex("\\s+"), " ").let { it == CODE || it == "mawar hitam" }

    /** Bonus pasif kelas rahasia: semua atribut +3, ATK/DEF +10%. */
    const val STAT_BONUS = 3
    const val POWER = 1.10f
}
