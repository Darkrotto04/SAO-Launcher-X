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
