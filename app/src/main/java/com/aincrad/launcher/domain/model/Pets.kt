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
