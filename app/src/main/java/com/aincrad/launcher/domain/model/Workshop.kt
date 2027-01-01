package com.aincrad.launcher.domain.model

import kotlin.math.ceil
import kotlin.math.pow
import kotlin.random.Random

/** Keahlian bengkel karakter: Poin Tempa serta pengalaman menempa dan memasak. */
data class WorkState(val points: Long = 0, val craftExp: Int = 0, val cookExp: Int = 0) {
    val craftLevel: Int get() = WorkSkill.levelOf(craftExp)
    val cookLevel: Int get() = WorkSkill.levelOf(cookExp)
}

/** Level keahlian 1-10 dari pengalaman. */
object WorkSkill {
    const val MAX = 10

    /** Pengalaman total untuk mencapai [level]. */
    fun need(level: Int): Int = if (level <= 1) 0 else (60 * (level - 1).toDouble().pow(1.8)).toInt()

    fun levelOf(exp: Int): Int = (MAX downTo 1).first { exp >= need(it) }
}

/**
 * Enhance senjata dan zirah, +1 sampai +10. Biayanya Gold dan Poin Tempa (dari melebur perlengkapan).
 * Sampai +7 gagal hanya menghabiskan biaya. Dari +7 ke atas wajib memakai 1-3 batu: Ruby menaikkan peluang paling besar,
 * Opal sedikit lebih kecil tetapi menjaga level tidak turun saat gagal.
 */
object Forge {
    const val MAX = 10
    const val STONE_FROM = 8
    const val GLOW_FROM = 8
    const val MAX_STONES = 3
    const val RUBY = "ruby"
    const val OPAL = "opal"
    val SLOTS = setOf(EquipSlot.WEAPON, EquipSlot.SHIELD, EquipSlot.HEAD, EquipSlot.PAULDRON, EquipSlot.ARMOR, EquipSlot.GLOVES, EquipSlot.BOOTS)

    /** Kenaikan ATK, DEF, dan atribut (persen) pada +0 sampai +10. */
    private val POWER = intArrayOf(0, 5, 10, 15, 21, 27, 34, 42, 52, 64, 80)
    /** Peluang dasar (persen) menuju +1 sampai +10. */
    private val CHANCE = intArrayOf(100, 100, 95, 90, 80, 70, 60, 30, 20, 10)
    private val RARE = doubleArrayOf(1.0, 1.3, 1.7, 2.2, 2.8, 3.5)
    private val MELT = intArrayOf(1, 4, 8, 14, 22, 34)

    fun percent(level: Int) = POWER[level.coerceIn(0, MAX)]
    fun boost(v: Int, level: Int): Int = if (v <= 0 || level <= 0) v else v + ceil(v * percent(level) / 100.0).toInt()

    fun canEnhance(i: ItemDef) = i.slot in SLOTS && i.id !in ClassStarter.ids

    /** Tingkat bahan; barang klasik dan unik memakai levelnya. */
    private fun rank(i: ItemDef) = if (i.tier > 0) i.tier else GearTiers.forLevel(i.requiredLevel).tier

    /** Poin Tempa untuk naik ke [to]. */
    fun points(i: ItemDef, to: Int): Long = ((3 * rank(i) * rank(i) + 6) * RARE[i.rarity.ordinal] * to.toDouble().pow(1.5)).toLong()
    fun gold(i: ItemDef, to: Int): Long = 40L * (i.requiredLevel + 5) * to * (i.rarity.ordinal + 1)

    private fun perStone(stone: String) = if (stone == RUBY) 14 else if (stone == OPAL) 9 else 0

    fun chance(to: Int, stone: String = "", n: Int = 0): Int =
        (CHANCE[(to - 1).coerceIn(0, MAX - 1)] + perStone(stone) * n.coerceIn(0, MAX_STONES)).coerceAtMost(100)

    /** Level setelah gagal menuju [to]. */
    fun afterFail(to: Int, stone: String): Int = if (to > STONE_FROM && stone != OPAL) to - 2 else to - 1

    /** Poin dari melebur: menurut bahan dan kualitas, ditambah 70% poin yang sudah dipakai untuk enhance. */
    fun melt(i: ItemDef, level: Int): Long =
        if (i.id in ClassStarter.ids) 0L else 3L * rank(i) * rank(i) * MELT[i.rarity.ordinal] + 3 + (1..level).sumOf { points(i, it) } * 7 / 10

    fun encode(m: Map<String, Int>): String = m.entries.filter { it.value > 0 }.joinToString(",") { "${it.key}:${it.value}" }
    fun decode(s: String?): Map<String, Int> = s.orEmpty().split(",").mapNotNull { e ->
        val p = e.split(":")
        if (p.size == 2) p[0] to (p[1].toIntOrNull() ?: 0) else null
    }.toMap()
}

/** Barang yang sudah di-enhance ke [level]: angka dan namanya ikut naik. */
fun ItemDef.plus(level: Int): ItemDef = if (level <= 0) this else copy(
    attack = Forge.boost(attack, level), defense = Forge.boost(defense, level), bonus = bonus.mapValues { Forge.boost(it.value, level) },
)

/** Menempa perlengkapan bertingkat di pandai besi. Kualitas hasilnya acak dan membaik seiring level keahlian. */
object Crafting {
    /** Bijih utama tiap tier. */
    private val ORE = mapOf(1 to "copper_ore", 2 to "iron_ore", 3 to "iron_ore", 4 to "mithril_ore", 5 to "adamant_ore", 6 to "celestial_ore", 7 to "dragon_bone", 8 to "star_iron", 9 to "primal_core")
    private val CLOTH = setOf("robe", "bow", "staff", "orb", "ring", "amulet", "earring")
    private val HIDE = setOf("vest", "quiver", "gloves", "boots", "dagger")

    /** Level keahlian yang dibutuhkan untuk tier ini. */
    fun skillFor(tier: Int) = tier.coerceIn(1, 9)

    /** Bahan untuk jenis [key] di [tier]. */
    fun cost(key: String, tier: Int): Map<String, Int> {
        val big = key in setOf("greatsword", "armor", "robe", "shield", "axe")
        val ore = (4 + tier) * (if (key in CLOTH || key in HIDE) 1 else 2) / (if (key in setOf("ring", "earring", "amulet")) 2 else 1) + (if (big) 4 else 0)
        val second = if (key in CLOTH) "silk" else "leather"
        return linkedMapOf(ORE.getValue(tier) to ore, second to 2 + tier + (if (key in CLOTH || key in HIDE) 3 else 0))
    }

    fun gold(tier: Int): Long = ItemCatalog.tierItems(tier).first { it.rarity == Rarity.COMMON }.price * 3 / 2
    fun exp(tier: Int): Int = 8 + tier * 6

    /** Peluang tiap kualitas (bobot) pada level keahlian [lv]. */
    fun odds(tier: Int, lv: Int): Map<Rarity, Int> {
        val all = mapOf(Rarity.COMMON to (560 - 42 * lv), Rarity.RARE to 300, Rarity.EPIC to 80 + 8 * lv, Rarity.LEGENDARY to 10 + 5 * lv, Rarity.MYTH to 3 + 2 * lv, Rarity.GOD to 1 + lv)
        return all.filterKeys { it in GearTiers.all.first { t -> t.tier == tier }.qualities }
    }

    fun roll(tier: Int, lv: Int, r: Random): Rarity {
        val o = odds(tier, lv)
        var n = r.nextInt(o.values.sum())
        return o.entries.first { n -= it.value; n < 0 }.key
    }

    /** Batu enhance yang bisa dibuat sendiri: id → bahan dan Gold. */
    val stones: Map<String, Pair<Map<String, Int>, Long>> = linkedMapOf(
        Forge.RUBY to (linkedMapOf("iron_ore" to 15, "adamant_ore" to 8) to 20_000L),
        Forge.OPAL to (linkedMapOf("mithril_ore" to 12, "celestial_ore" to 12) to 60_000L),
    )
    const val STONE_SKILL = 4
}

/** Resep masakan. Hasilnya barang biasa di tas: dimakan di mana saja, satu makanan dan satu minuman berlaku bersamaan. */
object Cooking {
    class Recipe(val id: String, val level: Int, val need: Map<String, Int>, val exp: Int)

    val recipes = listOf(
        Recipe("food_telur", 1, linkedMapOf("egg" to 2, "honey" to 1), 8),
        Recipe("food_jamur", 1, linkedMapOf("mushroom" to 3, "spice" to 1), 9),
        Recipe("drink_teh", 2, linkedMapOf("herb" to 2, "honey" to 1), 10),
        Recipe("food_goreng", 2, linkedMapOf("rice" to 2, "egg" to 1, "spice" to 1), 12),
        Recipe("food_sup", 3, linkedMapOf("fish" to 2, "mushroom" to 1, "spice" to 1), 15),
        Recipe("food_sate", 4, linkedMapOf("meat" to 3, "spice" to 2), 18),
        Recipe("drink_jamu", 5, linkedMapOf("herb" to 4, "spice" to 2, "honey" to 2), 22),
        Recipe("food_rendang", 6, linkedMapOf("meat" to 5, "spice" to 4, "rice" to 2), 28),
        Recipe("food_gulai", 8, linkedMapOf("meat" to 6, "spice" to 5, "dragon_bone" to 1), 38),
        Recipe("food_tumpeng", 10, linkedMapOf("rice" to 6, "meat" to 4, "fish" to 4, "egg" to 4, "spice" to 6), 50),
    )

    fun get(id: String) = recipes.firstOrNull { it.id == id }

    /** Peluang (persen) satu porsi ekstra per masakan. */
    fun extra(lv: Int) = 4 * lv
}

/** Toko pribadi: pembeli NPC menilai harga terhadap harga pasar ([AuctionHouse.value]). */
object Stall {
    const val SLOTS = 12

    /** Peluang (persen) seorang pengunjung membeli pada harga [price] per buah. */
    fun appeal(price: Long, value: Long): Int {
        if (value <= 0 || price <= 0) return 0
        val q = price.toDouble() / value
        return when {
            q <= 0.7 -> 95
            q <= 1.0 -> (95 - (q - 0.7) / 0.3 * 35).toInt()
            q <= 1.3 -> (60 - (q - 1.0) / 0.3 * 52).toInt()
            else -> 0
        }
    }

    /** Harga tertinggi yang masih mungkin laku. */
    fun cap(value: Long) = value * 13 / 10
}
