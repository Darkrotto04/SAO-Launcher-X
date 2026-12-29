package com.aincrad.launcher.domain.model

/** Kualitas pet: menentukan kekuatan & besar buff. */
enum class PetQuality(val label: String, val color: Long, val power: Float) {
    COMMON("Common", 0xFFB0BEC5, 1.0f),
    RARE("Rare", 0xFF42A5F5, 1.35f),
    EPIC("Epic", 0xFFAB47BC, 1.8f),
    LEGENDARY("Legendary", 0xFFFFA726, 2.4f),
    MYTH("Myth", 0xFFEF5350, 3.2f),
}

/** Bentuk pet (untuk gambar). */
enum class PetKind { FAIRY, SLIME, FOX, WOLF, OWL, PHOENIX, DRAGON }

data class PetDef(
    val id: String,
    val name: String,
    val kind: PetKind,
    val quality: PetQuality,
    val element: Element,
    /** Serangan dasar pet. */
    val attack: Int,
    /** Buff atribut ke pemilik. */
    val buffStat: StatType,
    val buff: Int,
    val price: Long,
    val diamondPrice: Long = 0,
    val requiredLevel: Int = 1,
    /** Nama tiap tahap evolusi. */
    val stages: List<String>,
)

/** Progres pet milik pemain. */
data class PetProgress(val level: Int = 1, val exp: Int = 0, val stage: Int = 1)

object Pets {
    const val MAX_LEVEL = 50
    /** Syarat evolusi: tahap → (level pet, biaya Gold dasar x kualitas). */
    val evolveReq = mapOf(2 to (10 to 20_000L), 3 to (25 to 150_000L))

    val all = listOf(
        PetDef("pixie", "Pixie", PetKind.FAIRY, PetQuality.COMMON, Element.HOLY, 4, StatType.LUK, 1, 0, stages = listOf("Pixie", "Fairy", "Seraph Sprite")),
        PetDef("jelly", "Jelly Slime", PetKind.SLIME, PetQuality.COMMON, Element.ICE, 5, StatType.VIT, 1, 3_000, stages = listOf("Jelly Slime", "King Jelly", "Crystal Jelly")),
        PetDef("kit", "Ember Kit", PetKind.FOX, PetQuality.RARE, Element.FIRE, 8, StatType.AGI, 2, 15_000, requiredLevel = 5, stages = listOf("Ember Kit", "Flame Fox", "Nine-Tail Fox")),
        PetDef("pup", "Storm Pup", PetKind.WOLF, PetQuality.RARE, Element.LIGHTNING, 9, StatType.STR, 2, 18_000, requiredLevel = 6, stages = listOf("Storm Pup", "Thunder Wolf", "Fenrir")),
        PetDef("owl", "Sage Owl", PetKind.OWL, PetQuality.EPIC, Element.WIND, 11, StatType.INT, 3, 60_000, requiredLevel = 12, stages = listOf("Sage Owl", "Arcane Owl", "Owl of Minerva")),
        PetDef("phoenix", "Phoenix Chick", PetKind.PHOENIX, PetQuality.LEGENDARY, Element.FIRE, 15, StatType.DEX, 4, 0, diamondPrice = 500, requiredLevel = 18, stages = listOf("Phoenix Chick", "Phoenix", "Eternal Phoenix")),
        PetDef("drake", "Baby Drake", PetKind.DRAGON, PetQuality.MYTH, Element.SHADOW, 20, StatType.STR, 5, 0, diamondPrice = 1_500, requiredLevel = 25, stages = listOf("Baby Drake", "Wyvern", "Elder Dragon")),
    )

    fun get(id: String?): PetDef? = all.firstOrNull { it.id == id }

    fun stageMult(stage: Int) = when (stage) { 3 -> 2.6f; 2 -> 1.6f; else -> 1f }

    fun attackOf(def: PetDef, p: PetProgress): Int =
        (def.attack * def.quality.power * (1f + 0.12f * (p.level - 1)) * stageMult(p.stage)).toInt()

    fun buffOf(def: PetDef, p: PetProgress): Int = def.buff * p.stage

    fun expToNext(level: Int) = 40 + level * 25

    fun nameOf(def: PetDef, p: PetProgress) = def.stages[(p.stage - 1).coerceIn(0, def.stages.lastIndex)]
}


/** Slot equipment pet. */
enum class PetGearSlot(val label: String) { COLLAR("Kalung"), ARMOR("Zirah"), CHARM("Jimat") }

/** Equipment pet: menambah serangan pet & buff atribut pet. Dibeli di Kandang kota. */
data class PetGear(
    val id: String,
    val name: String,
    val slot: PetGearSlot,
    val attack: Int,
    val buff: Int,
    val price: Long,
    val requiredLevel: Int,
    val description: String,
)

object PetGears {
    val all = listOf(
        PetGear("collar_leather", "Kalung Kulit", PetGearSlot.COLLAR, 3, 0, 2_000, 1, "Kalung sederhana, serangan pet +3."),
        PetGear("collar_crystal", "Kalung Kristal", PetGearSlot.COLLAR, 10, 1, 25_000, 10, "Kristal Aincrad, serangan +10 & buff +1."),
        PetGear("collar_dragon", "Kalung Taring Naga", PetGearSlot.COLLAR, 28, 2, 180_000, 25, "Taring naga, serangan +28 & buff +2."),
        PetGear("armor_cloth", "Rompi Kain", PetGearSlot.ARMOR, 0, 1, 3_000, 1, "Buff atribut pet +1."),
        PetGear("armor_mithril", "Zirah Mithril Mini", PetGearSlot.ARMOR, 4, 3, 60_000, 15, "Buff +3, serangan +4."),
        PetGear("charm_clover", "Jimat Semanggi", PetGearSlot.CHARM, 2, 1, 5_000, 3, "Keberuntungan kecil: serangan +2, buff +1."),
        PetGear("charm_star", "Jimat Bintang", PetGearSlot.CHARM, 12, 2, 90_000, 20, "Cahaya bintang: serangan +12, buff +2."),
    )
    fun get(id: String?): PetGear? = all.firstOrNull { it.id == id }
}

/** Jenis efek skill pet (dipakai di dunia 3D). */
enum class PetSkillKind { ATTACK, AREA, STUN, SLOW, HEAL, MANA, ATK_UP, DEF_UP }

/**
 * Skill pet: terbuka lewat level pet, 2 yang dipasang dipakai otomatis saat bertarung di dunia 3D.
 * [power]: pengali serangan pet, atau bagian HP/MP/ATK/DEF pemilik untuk skill pendukung.
 */
data class PetSkill(
    val id: String,
    val kindOf: PetKind,
    val name: String,
    val kind: PetSkillKind,
    val power: Float,
    val cooldown: Int,
    val level: Int,
    /** Nama ikon HUD 3D (godot/assets/icons). */
    val icon: String,
    val color: Long,
    val description: String,
)

object PetSkills {
    const val SLOTS = 2
    val all = listOf(
        PetSkill("fairy_dart", PetKind.FAIRY, "Panah Cahaya", PetSkillKind.ATTACK, 1.60f, 5, 1, "holy_light", 0xFFFFF59D, "Anak panah cahaya ke satu monster."),
        PetSkill("fairy_dew", PetKind.FAIRY, "Embun Penyembuh", PetSkillKind.HEAL, 0.06f, 14, 5, "heal", 0xFF80E8A0, "Memulihkan 6% HP kamu."),
        PetSkill("fairy_veil", PetKind.FAIRY, "Berkat Peri", PetSkillKind.DEF_UP, 0.12f, 25, 12, "aegis", 0xFF90D8FF, "DEF kamu +12% selama 10 detik."),
        PetSkill("fairy_stars", PetKind.FAIRY, "Hujan Bintang", PetSkillKind.AREA, 2.20f, 16, 25, "sanctuary", 0xFFFFE082, "Bintang jatuh di sekitar target."),
        PetSkill("slime_bump", PetKind.SLIME, "Tubrukan Kenyal", PetSkillKind.ATTACK, 1.60f, 5, 1, "shield_bash", 0xFF4FC3F7, "Menubruk satu monster."),
        PetSkill("slime_goo", PetKind.SLIME, "Lendir Lengket", PetSkillKind.SLOW, 1.20f, 10, 5, "poison", 0xFF4DD0E1, "Memperlambat monster di sekitar target 4 detik."),
        PetSkill("slime_shell", PetKind.SLIME, "Perisai Jeli", PetSkillKind.DEF_UP, 0.15f, 24, 12, "shield", 0xFF81D4FA, "DEF kamu +15% selama 10 detik."),
        PetSkill("slime_burst", PetKind.SLIME, "Ledakan Jeli", PetSkillKind.AREA, 2.20f, 16, 25, "snowflake", 0xFF80DEEA, "Meledak dingin di sekitar target."),
        PetSkill("fox_flame", PetKind.FOX, "Api Rubah", PetSkillKind.ATTACK, 1.80f, 5, 1, "fire", 0xFFFF7043, "Bola api ke satu monster."),
        PetSkill("fox_trick", PetKind.FOX, "Tipuan Ekor", PetSkillKind.STUN, 1.00f, 14, 5, "vanish", 0xFFFFAB91, "Mengecoh satu monster: pusing 1,5 detik."),
        PetSkill("fox_spirit", PetKind.FOX, "Semangat Rubah", PetSkillKind.ATK_UP, 0.10f, 24, 12, "rage", 0xFFFF8A65, "ATK kamu +10% selama 10 detik."),
        PetSkill("fox_nine", PetKind.FOX, "Sembilan Api", PetSkillKind.AREA, 2.50f, 17, 25, "fireball", 0xFFFF7043, "Sembilan nyala api di sekitar target."),
        PetSkill("wolf_bite", PetKind.WOLF, "Gigitan Guntur", PetSkillKind.ATTACK, 1.80f, 5, 1, "lightning", 0xFFFFF176, "Gigitan berlistrik ke satu monster."),
        PetSkill("wolf_howl", PetKind.WOLF, "Lolongan", PetSkillKind.ATK_UP, 0.12f, 24, 5, "taunt", 0xFFB0BEC5, "ATK kamu +12% selama 10 detik."),
        PetSkill("wolf_claw", PetKind.WOLF, "Cakar Badai", PetSkillKind.AREA, 1.90f, 12, 12, "flurry", 0xFF90CAF9, "Menyapu monster di sekitar target."),
        PetSkill("wolf_pounce", PetKind.WOLF, "Terkaman", PetSkillKind.STUN, 2.00f, 16, 25, "dash", 0xFFFFF176, "Menerkam: damage besar dan pusing 1,5 detik."),
        PetSkill("owl_feather", PetKind.OWL, "Bulu Angin", PetSkillKind.ATTACK, 1.70f, 5, 1, "wind_blade", 0xFFA5D6A7, "Bulu tajam ke satu monster."),
        PetSkill("owl_wisdom", PetKind.OWL, "Bisikan Bijak", PetSkillKind.MANA, 0.08f, 14, 5, "holy", 0xFF9FA8DA, "Memulihkan 8% MP kamu."),
        PetSkill("owl_gust", PetKind.OWL, "Hembusan Badai", PetSkillKind.SLOW, 1.40f, 11, 12, "arrow_rain", 0xFFC8E6C9, "Memperlambat monster di sekitar target 4 detik."),
        PetSkill("owl_minerva", PetKind.OWL, "Mata Minerva", PetSkillKind.ATK_UP, 0.15f, 26, 25, "deadeye", 0xFFFFD54F, "ATK kamu +15% selama 10 detik."),
        PetSkill("phoenix_ember", PetKind.PHOENIX, "Bara Phoenix", PetSkillKind.ATTACK, 1.90f, 5, 1, "fire", 0xFFFF8A50, "Bara api ke satu monster."),
        PetSkill("phoenix_warm", PetKind.PHOENIX, "Hangat Kehidupan", PetSkillKind.HEAL, 0.08f, 14, 5, "heal", 0xFFFFCC80, "Memulihkan 8% HP kamu."),
        PetSkill("phoenix_wave", PetKind.PHOENIX, "Gelombang Api", PetSkillKind.AREA, 2.40f, 14, 12, "fireball", 0xFFFF7043, "Gelombang api di sekitar target."),
        PetSkill("phoenix_rebirth", PetKind.PHOENIX, "Api Kelahiran", PetSkillKind.HEAL, 0.20f, 40, 25, "meteor", 0xFFFFB74D, "Memulihkan 20% HP kamu."),
        PetSkill("dragon_bite", PetKind.DRAGON, "Taring Naga", PetSkillKind.ATTACK, 2.00f, 5, 1, "dark_rose", 0xFFEF5350, "Gigitan kuat ke satu monster."),
        PetSkill("dragon_breath", PetKind.DRAGON, "Napas Naga", PetSkillKind.AREA, 2.00f, 12, 5, "fireball", 0xFFFF5722, "Semburan api di sekitar target."),
        PetSkill("dragon_roar", PetKind.DRAGON, "Raungan Naga", PetSkillKind.STUN, 1.20f, 16, 12, "taunt", 0xFFFF8A65, "Raungan: monster di sekitar target pusing 1,5 detik."),
        PetSkill("dragon_fury", PetKind.DRAGON, "Amarah Naga", PetSkillKind.ATK_UP, 0.18f, 28, 25, "rage", 0xFFE53935, "ATK kamu +18% selama 10 detik."),
    )

    fun get(id: String?): PetSkill? = all.firstOrNull { it.id == id }

    fun of(kind: PetKind): List<PetSkill> = all.filter { it.kindOf == kind }

    /** Skill terpasang; tanpa pilihan = skill pertama yang sudah terbuka (maks [SLOTS]). "" = slot kosong. */
    fun equipped(kind: PetKind, level: Int, chosen: List<String>?): List<String> {
        val open = of(kind).filter { it.level <= level }.map { it.id }
        val base = chosen?.map { if (it in open) it else "" } ?: open
        return List(SLOTS) { base.getOrElse(it) { "" } }
    }
}
