package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

enum class QuestType { KILL, GATHER }

/** Material & consumable di tas. */
object BagItems {
    const val HP_POTION = "hp_potion"
    const val MP_POTION = "mp_potion"
    const val HERB = "herb"
    const val COPPER_ORE = "copper_ore"

    val names = mapOf(
        HP_POTION to "HP Potion",
        MP_POTION to "MP Potion",
        HERB to "Herbal",
        COPPER_ORE to "Bijih Tembaga",
    )

    val starter = mapOf(HP_POTION to 10, MP_POTION to 5)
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
)

/** Rantai quest utama Floor 1. */
object QuestBook {
    val main = listOf(
        QuestDef("q1", "Langkah Pertama", "Kalahkan Wild Boar di padang selatan.", QuestType.KILL, "boar", 3, 60, 50),
        QuestDef("q2", "Tanaman Obat", "Kumpulkan Herbal yang bercahaya.", QuestType.GATHER, "herb", 3, 50, 30, rewardBag = mapOf(BagItems.HP_POTION to 3)),
        QuestDef("q3", "Tambang Tembaga", "Tambang bijih di bebatuan timur.", QuestType.GATHER, "ore", 3, 60, 80),
        QuestDef("q4", "Hama Ladang", "Basmi Blue Slime.", QuestType.KILL, "slime", 5, 100, 100, rewardBag = mapOf(BagItems.MP_POTION to 3)),
        QuestDef("q5", "Serigala Malam", "Usir Dire Wolf di hutan tengah.", QuestType.KILL, "wolf", 4, 150, 120),
        QuestDef("q6", "Sarang Tawon", "Kalahkan Giant Hornet.", QuestType.KILL, "hornet", 4, 200, 150),
        QuestDef("q7", "Pemburu Kobold", "Kalahkan Kobold Scout di utara.", QuestType.KILL, "kobold", 5, 280, 220, rewardItemId = "steel_rapier"),
        QuestDef("q8", "Penguasa Lantai", "Kalahkan Kobold Chieftain di sarang barat laut.", QuestType.KILL, "chief", 1, 700, 600, rewardItemId = "knight_shield"),
    )

    fun get(index: Int): QuestDef? = main.getOrNull(index)
}
