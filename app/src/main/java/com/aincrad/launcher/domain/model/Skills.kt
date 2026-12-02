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
) {
    GALE_BLADE("Gale Blade", Element.WIND, 3, 2_000, 1.8f, 0f, 4f, 10, "Tebasan angin jarak jauh ke satu musuh."),
    FIREBALL("Fireball", Element.FIRE, 6, 5_000, 2.2f, 100f, 5f, 14, "Bola api meledak dan membakar musuh di sekitar target."),
    FROST_NOVA("Frost Nova", Element.ICE, 10, 12_000, 1.6f, 180f, 8f, 18, "Ledakan es di sekeliling. Musuh membeku 2 detik.", selfCentered = true),
    STONE_SPIKE("Stone Spike", Element.EARTH, 14, 20_000, 2.6f, 70f, 6f, 16, "Duri batu muncul dari tanah di bawah target."),
    THUNDER_STRIKE("Thunder Strike", Element.LIGHTNING, 20, 40_000, 3.0f, 130f, 7f, 22, "Petir menyambar target dan musuh di sekitarnya."),
    HOLY_LANCE("Holy Lance", Element.HOLY, 25, 60_000, 2.8f, 0f, 5f, 18, "Tombak cahaya menembus satu musuh dan memulihkan 10% HP."),
    BLACK_ROSE("Dark Requiem", Element.SHADOW, 30, 0, 4.0f, 220f, 10f, 30, "Skill rahasia Dark Knight: gelombang kegelapan menebas semua musuh di sekitar.", selfCentered = true, secret = true),
    ;

    companion object {
        fun get(id: String?): ScrollSkill? = entries.firstOrNull { it.name == id }
    }
}

/** Secret Job "Dark Knight": gabungan sampai 3 kelas. Dibuka lewat Special Story Ksatria Hitam Zarek (Pelabuhan Marisa). */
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
        Question("Desa elf yang dijaga Pohon Dunia bernama…", listOf("Marisa", "Ironcrest", "Sylvaria", "Dawnhold"), 2),
        Question("Apa yang tercatat di Monumen Kehidupan Dawnhold?", listOf("Harga barang", "Nama para pemain", "Peta lantai", "Daftar monster"), 1),
        Question("Apa nama Secret Job yang ditawarkan Ksatria Hitam?", listOf("Paladin", "Dark Knight", "Sword Saint", "Nightlord"), 1),
    )

    fun matches(code: String): Boolean = code.trim().lowercase().replace(Regex("\\s+"), " ").let { it == CODE || it == "mawar hitam" }

    /** Bonus pasif kelas rahasia: semua atribut +3, ATK/DEF +10%. */
    const val STAT_BONUS = 3
    const val POWER = 1.10f
}
