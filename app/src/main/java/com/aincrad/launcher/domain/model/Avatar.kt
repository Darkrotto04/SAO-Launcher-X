package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

/** Ras karakter: bonus stat + kemampuan pasif. */
enum class Race(
    val label: String,
    val description: String,
    val bonus: Map<StatType, Int>,
    val passive: String,
) {
    HUMAN(
        "Human", "Serba bisa, cepat belajar.",
        mapOf(StatType.STR to 1, StatType.AGI to 1, StatType.VIT to 1, StatType.INT to 1, StatType.DEX to 1, StatType.LUK to 1),
        "+10% EXP dari semua sumber",
    ),
    ELF(
        "Elf", "Lincah dan kuat sihir, tubuh rapuh.",
        mapOf(StatType.AGI to 3, StatType.INT to 3, StatType.DEX to 2, StatType.VIT to -1),
        "+15% MP maksimum",
    ),
    DWARF(
        "Dwarf", "Kokoh seperti batu, lambat.",
        mapOf(StatType.STR to 3, StatType.VIT to 4, StatType.AGI to -1),
        "+10% DEF",
    ),
    BEASTKIN(
        "Beastkin", "Insting pemburu, refleks tinggi.",
        mapOf(StatType.AGI to 4, StatType.STR to 2, StatType.DEX to 2, StatType.INT to -1),
        "+6% peluang menghindar",
    ),
    DEMON(
        "Demon", "Kekuatan gelap yang buas.",
        mapOf(StatType.STR to 4, StatType.INT to 3, StatType.LUK to -1),
        "+10% ATK",
    ),
    ANGEL(
        "Angel", "Berkah cahaya dan keberuntungan.",
        mapOf(StatType.INT to 3, StatType.VIT to 2, StatType.LUK to 3),
        "Potion menyembuhkan 55% (bukan 40%)",
    ),
}

/** Ras yang bisa dipilih: Dwarf hanya untuk Knight. Angel tidak lagi dipilih (data lama tetap terbaca). */
fun Race.allowedFor(cls: CharClass): Boolean = when (this) {
    Race.ANGEL -> false
    Race.DWARF -> cls == CharClass.KNIGHT
    else -> true
}

fun racesFor(cls: CharClass): List<Race> = Race.entries.filter { it.allowedFor(cls) }

/** Class karakter: bonus stat + Sword Skill unik. */
enum class CharClass(
    val label: String,
    val description: String,
    val bonus: Map<StatType, Int>,
    val skillName: String,
    val skillDescription: String,
    val skillMpCost: Int,
) {
    SWORDSMAN(
        "Swordsman", "Petarung pedang seimbang.",
        mapOf(StatType.STR to 2, StatType.VIT to 1),
        "Horizontal Arc", "Tebasan 2.4x damage", 12,
    ),
    KNIGHT(
        "Knight", "Tank berperisai, +15% DEF.",
        mapOf(StatType.VIT to 3),
        "Shield Bash", "1.8x damage + musuh pingsan 1 giliran", 12,
    ),
    ASSASSIN(
        "Assassin", "Serangan cepat & kritikal, +10% crit.",
        mapOf(StatType.AGI to 2, StatType.DEX to 2),
        "Shadow Strike", "Pasti kritikal 2.6x damage", 12,
    ),
    MAGE(
        "Mage", "Penyihir, skill berbasis INT, +20% MP.",
        mapOf(StatType.INT to 4),
        "Fire Bolt", "Damage sihir INT x4, tembus setengah DEF", 10,
    ),
    ARCHER(
        "Archer", "Penembak jitu, +5% crit.",
        mapOf(StatType.DEX to 3, StatType.AGI to 1),
        "Piercing Arrow", "2.2x damage, abaikan DEF", 12,
    ),
    CLERIC(
        "Cleric", "Penyembuh cahaya.",
        mapOf(StatType.INT to 2, StatType.VIT to 2),
        "Holy Light", "Pulihkan 35% HP + damage INT x2", 12,
    ),
}

enum class Gender(val label: String) { MALE("Pria"), FEMALE("Wanita") }

enum class HairStyle(val label: String) {
    SHORT("Pendek"),
    SPIKY("Jabrik"),
    SHOULDER("Sebahu"),
    MEDIUM("Sedang"),
    LONG("Panjang"),
    TWIN_TAILS("Twin-tail"),
    PONYTAIL("Kuncir"),
}

enum class EyeStyle(val label: String) { ROUND("Bulat"), SHARP("Tajam"), SLEEPY("Sayu"), CAT("Kucing") }

enum class Expression(val label: String) { SMILE("Senyum"), NEUTRAL("Datar"), GRIN("Ceria"), ANGRY("Garang"), SAD("Sedih") }

enum class FaceShape(val label: String) { ROUND("Bulat"), OVAL("Oval"), SLIM("Tirus") }

/** Bentuk badan, tinggi, serta kumis/jenggot (model 3D: godot/scripts/bodyshape.gd). */
enum class BodyType(val label: String) { SLIM("Langsing"), IDEAL("Ideal"), MUSCULAR("Kekar"), CHUBBY("Agak gemuk"), FAT("Gemuk") }

enum class BodyHeight(val label: String) { SHORT("Pendek"), MEDIUM("Sedang"), TALL("Tinggi") }

enum class Beard(val label: String) { NONE("Tanpa"), MUSTACHE("Kumis"), GOATEE("Janggut tipis"), STUBBLE("Brewok tipis"), FULL("Jenggot penuh"), LONG("Jenggot panjang") }

/** Model pakaian dasar (model 3D: godot/scripts/outfit.gd). DEFAULT = baju bawaan. Rok dan terusan hanya untuk perempuan. */
enum class TopStyle(val label: String) { DEFAULT("Bawaan"), TANK("Tanktop"), SLEEVELESS("Tanpa lengan"), SHORT("Lengan pendek"), LONG("Lengan panjang") }

enum class BottomStyle(val label: String) {
    DEFAULT("Bawaan"), TROUSERS("Celana panjang"), SHORTS("Celana pendek"), SKIRT("Rok pendek"), LONG_SKIRT("Rok panjang"), DRESS("Terusan pendek"), LONG_DRESS("Terusan panjang")
}

/** Palet warna yang bisa dipilih (ARGB). */
object AvatarPalette {
    val hair = listOf(
        0xFF1C1C22, 0xFF5D3A1A, 0xFFE8C66A, 0xFFC9CED6,
        0xFFB3261E, 0xFF2F6FD6, 0xFFF48FB1, 0xFF2E7D32,
        0xFFF2F0EE, 0xFF9A6B3C, 0xFF6A3FA0, 0xFF12807A, 0xFF5B1020, 0xFF3C4A63,
    )
    val outfit = listOf(
        0xFF22262E, 0xFF1E3A6B, 0xFF8E1B1B, 0xFF2E5E3A,
        0xFFE8E8EC, 0xFF5B2A86, 0xFFB8860B, 0xFF00838F,
    )
    val skin = listOf(0xFFFFE3CF, 0xFFF1C27D, 0xFFC68642, 0xFF8D5524, 0xFFF6D3B8, 0xFFDDA27A, 0xFF5C3A24)
    val eyes = listOf(0xFF2E7BE0, 0xFF2BB3A0, 0xFF8D5524, 0xFFC2185B, 0xFF7E57C2, 0xFFF9A825, 0xFFC62828, 0xFF43A047, 0xFF546E7A)
}

@Immutable
data class AvatarLook(
    val race: Race = Race.HUMAN,
    val charClass: CharClass = CharClass.SWORDSMAN,
    val gender: Gender = Gender.MALE,
    val hairColor: Int = 0,
    val outfitColor: Int = 0,
    val skinTone: Int = 0,
    val hairStyle: HairStyle = HairStyle.SPIKY,
    val eyeColor: Int = 0,
    val eyeStyle: EyeStyle = EyeStyle.ROUND,
    val expression: Expression = Expression.SMILE,
    val faceShape: FaceShape = FaceShape.ROUND,
    val body: BodyType = BodyType.IDEAL,
    val bodyHeight: BodyHeight = BodyHeight.MEDIUM,
    val beard: Beard = Beard.NONE,
    val top: TopStyle = TopStyle.DEFAULT,
    val bottom: BottomStyle = BottomStyle.DEFAULT,
    /** Warna bawahan (indeks [AvatarPalette.outfit]); -1 = menyesuaikan warna atasan. */
    val bottomColor: Int = -1,
    /**
     * Pilihan untuk model realistis 3D: "h=<rambut>;f=<wajah>;e=<telinga>;c=<huruf pilihan>"
     * (lihat `choices` di godot/scripts/costume.gd). Kosong = kepala dan warna bawaan model.
     */
    val real: String = "",
    /** Khusus Mage: false = topi penyihir, true = jubah bertudung. */
    val mageHood: Boolean = false,
    /**
     * Tampilan perlengkapan yang dipakai (tidak disimpan; diturunkan dari slot equip lewat
     * `CharacterState.displayLook`). NONE = baju dasar dari Change Look terlihat.
     */
    val armor: ArmorKind = ArmorKind.NONE,
    val armorTier: Int = 0,
    val helm: HelmKind = HelmKind.NONE,
    val helmTier: Int = 0,
    /** -1 = sepatu dasar; 0..5 = tingkat kelangkaan sepatu yang dipakai. */
    val bootsTier: Int = -1,
    /** Swordsman cabang Blademaster: dua pedang (diturunkan dari cabang, tidak disimpan). */
    val dualWield: Boolean = false,
    /** Knight: perisai terlihat (diturunkan dari slot tangan kedua; pratinjau Change Look = true). */
    val shieldOn: Boolean = true,
)

/** Model zirah badan yang menutupi baju dasar. */
enum class ArmorKind { NONE, LEATHER, CHAIN, COAT, PLATE }

/** Model pelindung kepala. */
enum class HelmKind { NONE, HOOD, HELM, CIRCLET, CROWN }

/** Syarat & nama tiap tingkat kelas (naik kelas lewat NPC Guru Kelas). */
object ClassRanks {
    /** rank → (level minimum, biaya Gold). Rank 1 = kelas awal. */
    val requirements = mapOf(2 to (20 to 20_000L), 3 to (50 to 200_000L), 4 to (80 to 1_000_000L))
    const val MAX_RANK = 4

    fun names(c: CharClass): List<String> = when (c) {
        CharClass.SWORDSMAN -> listOf("Swordsman", "Blademaster", "Sword Saint", "Dual Blade Legend")
        CharClass.KNIGHT -> listOf("Knight", "Paladin", "Holy Guardian", "Divine Aegis")
        CharClass.ASSASSIN -> listOf("Assassin", "Shadow Stalker", "Phantom Blade", "Nightlord")
        CharClass.MAGE -> listOf("Mage", "Sorcerer", "Archmage", "Arcane Sage")
        CharClass.ARCHER -> listOf("Archer", "Ranger", "Sniper", "Sky Hunter")
        CharClass.CLERIC -> listOf("Cleric", "Priest", "Bishop", "Saint")
    }

    fun name(c: CharClass, rank: Int): String = names(c)[(rank - 1).coerceIn(0, MAX_RANK - 1)]

    /** Bonus tiap tingkat: semua atribut +2/rank, ATK & DEF +8%/rank. */
    fun statBonus(rank: Int): Int = (rank - 1).coerceAtLeast(0) * 2
    fun powerMultiplier(rank: Int): Float = 1f + 0.08f * (rank - 1).coerceAtLeast(0)

    /** Skill dasar class berkembang tiap rank: ×1 / ×1,25 / ×1,55 / ×1,9 (radius ikut melebar). */
    fun basicMul(rank: Int): Float = when (rank) { 1 -> 1f; 2 -> 1.25f; 3 -> 1.55f; else -> 1.9f }

    fun perk(c: CharClass, rank: Int): String = when (rank) {
        2 -> "Cabang job & skill cabang terbuka, atribut +2, ATK/DEF +8%, ${c.skillName} +15%"
        3 -> "Skill cabang menguat (cooldown -25%, efek lebih besar), atribut +4, ATK/DEF +16%"
        4 -> "${c.skillName} bangkit (1.5x, area lebih luas), atribut +6, ATK/DEF +24%, gelar legenda"
        else -> "Kelas awal"
    }
}
