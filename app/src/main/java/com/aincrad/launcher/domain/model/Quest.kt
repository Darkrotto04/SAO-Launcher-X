package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

enum class QuestType { KILL, GATHER }

enum class GoodKind { POTION, MATERIAL }

@Immutable
data class GoodDef(
    val id: String,
    val name: String,
    val kind: GoodKind,
    /** Harga beli di Shop (0 = tidak dijual). */
    val buyPrice: Long,
    val sellPrice: Long,
    val description: String,
)

/** Material & consumable di tas. */
object BagItems {
    const val HP_POTION = "hp_potion"
    const val MP_POTION = "mp_potion"
    const val HERB = "herb"
    const val COPPER_ORE = "copper_ore"

    val goods: List<GoodDef> = listOf(
        GoodDef(HP_POTION, "HP Potion", GoodKind.POTION, 40, 10, "Memulihkan 40% HP."),
        GoodDef(MP_POTION, "MP Potion", GoodKind.POTION, 50, 12, "Memulihkan 50% MP."),
        GoodDef(HERB, "Herbal", GoodKind.MATERIAL, 0, 15, "Tanaman obat dari padang."),
        GoodDef(COPPER_ORE, "Bijih Tembaga", GoodKind.MATERIAL, 0, 25, "Bahan tempa dasar."),
        GoodDef("boar_hide", "Kulit Babi Hutan", GoodKind.MATERIAL, 0, 12, "Drop Wild Boar."),
        GoodDef("slime_jelly", "Jeli Slime", GoodKind.MATERIAL, 0, 10, "Drop Blue Slime."),
        GoodDef("wolf_fang", "Taring Serigala", GoodKind.MATERIAL, 0, 30, "Drop Dire Wolf."),
        GoodDef("hornet_stinger", "Sengat Tawon", GoodKind.MATERIAL, 0, 40, "Drop Giant Hornet."),
        GoodDef("kobold_badge", "Lencana Kobold", GoodKind.MATERIAL, 0, 60, "Drop Kobold Scout."),
        GoodDef("treant_branch", "Ranting Treant", GoodKind.MATERIAL, 0, 90, "Drop Little Treant."),
        GoodDef("chief_crown", "Mahkota Chieftain", GoodKind.MATERIAL, 0, 1_500, "Drop langka Kobold Chieftain."),
    )
    private val byId = goods.associateBy { it.id }

    fun get(id: String): GoodDef? = byId[id]

    val names: Map<String, String> = goods.associate { it.id to it.name }

    /** Drop material per monster: id monster → (id material, peluang). */
    val monsterMaterial: Map<String, Pair<String, Float>> = mapOf(
        "boar" to ("boar_hide" to 0.6f),
        "slime" to ("slime_jelly" to 0.6f),
        "wolf" to ("wolf_fang" to 0.5f),
        "hornet" to ("hornet_stinger" to 0.5f),
        "kobold" to ("kobold_badge" to 0.45f),
        "treant" to ("treant_branch" to 0.5f),
        "chief" to ("chief_crown" to 0.5f),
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
