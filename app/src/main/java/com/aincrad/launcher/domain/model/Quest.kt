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
    /** Kunci NPC pemberi quest ("elder" = Tetua). */
    val giver: String = "elder",
    val minLevel: Int = 1,
)

/** Quest yang sedang berjalan (utama atau sampingan). */
data class ActiveQuest(val def: QuestDef, val progress: Int, val main: Boolean) {
    val ready: Boolean get() = progress >= def.count
}

/** NPC pemberi quest sampingan: kunci, nama, kota (nama enum WorldArea). */
data class QuestGiver(val key: String, val name: String, val city: String, val title: String)

/** Quest sampingan dari banyak NPC; satu NPC memberi beberapa quest. Maksimal 10 quest aktif. */
object SideQuests {
    const val MAX_ACTIVE = 10

    val givers = listOf(
        QuestGiver("farmer", "Petani Rowan", "TOWN", "Petani"),
        QuestGiver("hunter", "Pemburu Kael", "TOWN", "Pemburu"),
        QuestGiver("fisher", "Nelayan Dido", "PORT", "Nelayan"),
        QuestGiver("sailor", "Kelasi Rina", "PORT", "Kelasi"),
        QuestGiver("ranger", "Penjaga Lisel", "SYLVARIA", "Penjaga Hutan"),
        QuestGiver("herbalist", "Peracik Nim", "SYLVARIA", "Peracik"),
        QuestGiver("captain", "Kapten Bram", "FORTRESS", "Kapten"),
        QuestGiver("miner", "Penambang Dorn", "FORTRESS", "Penambang"),
    )

    private fun q(id: String, giver: String, title: String, desc: String, type: QuestType, target: String, n: Int, exp: Long, gold: Long, lv: Int = 1, bag: Map<String, Int> = emptyMap()) =
        QuestDef(id, title, desc, type, target, n, exp, gold, rewardBag = bag, giver = giver, minLevel = lv)

    val all = listOf(
        q("s_farm1", "farmer", "Babi Perusak Ladang", "Babi hutan merusak ladangku. Usir mereka di padang selatan.", QuestType.KILL, "boar", 5, 80, 120),
        q("s_farm2", "farmer", "Ramuan Panen", "Petikkan herbal untuk ramuan panen.", QuestType.GATHER, "herb", 5, 70, 100, bag = mapOf(BagItems.HP_POTION to 2)),
        q("s_farm3", "farmer", "Lendir di Kebun", "Slime biru menyumbat irigasi. Bersihkan!", QuestType.KILL, "slime", 6, 110, 160, lv = 2),
        q("s_hunt1", "hunter", "Taring Serigala", "Kalahkan Dire Wolf di Whisper Woods.", QuestType.KILL, "wolf", 5, 180, 220, lv = 3),
        q("s_hunt2", "hunter", "Sengat Berbisa", "Giant Hornet makin banyak. Kurangi jumlahnya.", QuestType.KILL, "hornet", 6, 240, 260, lv = 4),
        q("s_hunt3", "hunter", "Pengintai Kobold", "Kobold Scout mengintai jalan. Hadang mereka.", QuestType.KILL, "kobold", 6, 320, 360, lv = 5),
        q("s_fish1", "fisher", "Danau Tercemar", "Slime mengotori Danau Cermin. Bersihkan tepiannya.", QuestType.KILL, "slime", 8, 160, 240, lv = 2, bag = mapOf(BagItems.MP_POTION to 2)),
        q("s_fish2", "fisher", "Tawon Dermaga", "Hornet bersarang dekat danau. Usir mereka.", QuestType.KILL, "hornet", 8, 300, 320, lv = 4),
        q("s_sail1", "sailor", "Tembaga untuk Kapal", "Kapal butuh paku tembaga. Tambang bijih di Copper Hills.", QuestType.GATHER, "ore", 6, 200, 300, lv = 2),
        q("s_sail2", "sailor", "Bajak Laut Kobold", "Kobold mencuri muatan. Kalahkan mereka.", QuestType.KILL, "kobold", 8, 420, 480, lv = 6),
        q("s_rang1", "ranger", "Treant Gila", "Little Treant mengamuk. Tenangkan mereka.", QuestType.KILL, "treant", 4, 380, 420, lv = 6),
        q("s_rang2", "ranger", "Kawanan Serigala", "Kawanan Dire Wolf mendekati desa.", QuestType.KILL, "wolf", 8, 300, 300, lv = 4),
        q("s_herb1", "herbalist", "Daun Penyembuh", "Aku butuh banyak herbal untuk desa elf.", QuestType.GATHER, "herb", 8, 220, 260, lv = 3, bag = mapOf(BagItems.HP_POTION to 4)),
        q("s_herb2", "herbalist", "Racun Tawon", "Kumpulkan sengat dari Giant Hornet.", QuestType.KILL, "hornet", 6, 280, 300, lv = 4),
        q("s_capt1", "captain", "Garis Depan", "Pukul mundur pasukan Kobold.", QuestType.KILL, "kobold", 10, 600, 700, lv = 7),
        q("s_capt2", "captain", "Kepala Suku", "Tumbangkan Kobold Chieftain sekali lagi.", QuestType.KILL, "chief", 1, 900, 1200, lv = 9),
        q("s_mine1", "miner", "Tambang Benteng", "Benteng butuh bijih untuk senjata.", QuestType.GATHER, "ore", 10, 400, 500, lv = 5),
        q("s_mine2", "miner", "Akar Pengganggu", "Treant merusak terowongan tambang.", QuestType.KILL, "treant", 5, 520, 600, lv = 7),
    )

    fun get(id: String): QuestDef? = all.firstOrNull { it.id == id }
    fun of(giver: String): List<QuestDef> = all.filter { it.giver == giver }
    fun giver(key: String): QuestGiver? = givers.firstOrNull { it.key == key }
}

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
