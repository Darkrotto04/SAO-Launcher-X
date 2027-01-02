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

    /** Kenaikan angka (persen) untuk kode enhance + tempaan. */
    fun percent(code: Int) = POWER[lv(code)] + CRAFT_POWER[craft(code)]
    fun boost(v: Int, code: Int): Int = if (v <= 0 || code <= 0) v else v + ceil(v * percent(code) / 100.0).toInt()

    fun canEnhance(i: ItemDef) = i.slot in SLOTS && i.id !in ClassStarter.ids

    /** Tingkat bahan; barang klasik dan unik memakai levelnya. */
    private fun rank(i: ItemDef) = if (i.tier > 0) i.tier else GearTiers.forLevel(i.requiredLevel).tier

    /** Poin Tempa untuk naik ke [to]. */
    fun points(i: ItemDef, to: Int): Long = ((3 * rank(i) * rank(i) + 6) * RARE[i.rarity.ordinal] * to.toDouble().pow(1.5)).toLong()
    fun gold(i: ItemDef, to: Int): Long = 40L * (i.requiredLevel.coerceAtLeast(1) + 5) * to * (i.rarity.ordinal + 1)

    private fun perStone(stone: String) = if (stone == RUBY) 14 else if (stone == OPAL) 9 else 0

    fun chance(to: Int, stone: String = "", n: Int = 0): Int =
        (CHANCE[(to - 1).coerceIn(0, MAX - 1)] + perStone(stone) * n.coerceIn(0, MAX_STONES)).coerceAtMost(100)

    /** Level setelah gagal menuju [to]. */
    fun afterFail(to: Int, stone: String): Int = if (to > STONE_FROM && stone != OPAL) to - 2 else to - 1

    /** Poin dari melebur: menurut bahan dan kualitas, ditambah 70% poin yang sudah dipakai untuk enhance. */
    fun melt(i: ItemDef, code: Int): Long =
        if (i.bound) 0L else 3L * rank(i) * rank(i) * MELT[i.rarity.ordinal] + 3 + (1..lv(code)).sumOf { points(i, it) } * 7 / 10

    // ---------------- harga jual ----------------

    /** Nilai Gold satu Poin Tempa dan satu Ruby untuk taksiran harga; sedikit di bawah biaya sebenarnya. */
    private const val POINT_GOLD = 20L
    private const val RUBY_GOLD = 25_000L

    /** Biaya rata-rata (Gold) untuk membawa [i] dari +0 ke [level], termasuk kegagalan, dengan tiga Ruby mulai +8. */
    fun invest(i: ItemDef, level: Int): Long {
        var sum = 0.0
        var last = 0.0
        for (to in 1..level.coerceAtMost(MAX)) {
            val stones = if (to >= STONE_FROM) MAX_STONES else 0
            val p = chance(to, RUBY, stones) / 100.0
            val once = gold(i, to) + points(i, to) * POINT_GOLD + stones * RUBY_GOLD
            // gagal dari +8 ke atas menurunkan satu tingkat, jadi tingkat sebelumnya harus diulang
            val redo = if (to > STONE_FROM) (1 - p) * last else 0.0
            last = (once + redo) / p
            sum += last
        }
        return sum.toLong()
    }

    /**
     * Mutu tempaan tangan: 0 = barang biasa, 1 = Tempaan, 2 = Tempaan Halus, 3 = Mahakarya.
     * Disimpan bersama tingkat enhance sebagai satu angka "kode": tingkat + 20 x mutu.
     */
    const val STEP = 20
    val CRAFT_NAMES = listOf("", "Tempaan", "Tempaan Halus", "Mahakarya")
    /** Tambahan ATK, DEF, dan atribut (persen) menurut mutu tempaan. */
    private val CRAFT_POWER = intArrayOf(0, 12, 20, 32)
    /** Harga (persen dari harga toko barang biasa) menurut mutu tempaan. */
    private val CRAFT_PRICE = intArrayOf(100, 125, 160, 220)
    fun lv(code: Int): Int = (code % STEP).coerceIn(0, MAX)
    fun craft(code: Int): Int = (code / STEP).coerceIn(0, 3)
    fun code(level: Int, craft: Int): Int = level.coerceIn(0, MAX) + STEP * craft.coerceIn(0, 3)

    /** Harga acuan barang biasa (+0): harga toko, nilai Diamond, atau taksiran untuk barang drop. */
    fun worth(i: ItemDef): Long = when {
        i.price > 0 -> i.price
        i.diamondPrice > 0 -> i.diamondPrice * ItemCatalog.DIAMOND_TO_GOLD
        else -> i.sellPrice * 3 * (40 + i.requiredLevel.coerceAtLeast(1)) / 40
    }

    /**
     * Harga pasar barang yang sudah di-enhance atau hasil tempa: selalu di atas harga barang biasa, dan naik menurut tingkat serta mutunya.
     * Pedagang NPC membayar harga ini penuh. Yang dihitung hanya 60% dari biaya enhance, jadi membeli, memperkuat, lalu menjual tidak mencetak Gold.
     */
    fun market(i: ItemDef, code: Int): Long =
        if (code <= 0 || i.bound) 0L else worth(i) * CRAFT_PRICE[craft(code)] / 100 + invest(i, lv(code)) * 60 / 100

    /** Harga tertinggi yang mau dibayar pembeli di toko pribadi dan lelang. Tetap di bawah harga toko + biaya enhance. */
    fun ceiling(i: ItemDef, code: Int): Long =
        if (code <= 0 || i.bound) 0L else worth(i) * CRAFT_PRICE[craft(code)] / 100 * (if (craft(code) > 0) 130 else 100) / 100 + invest(i, lv(code)) * 95 / 100

    /** Harga jual ke pedagang NPC: barang biasa turun dari harga toko, barang yang sudah diolah dihargai penuh. */
    fun sell(i: ItemDef, code: Int): Long = if (i.bound) 0L else if (code <= 0) i.sellPrice else market(i, code)

    /** Id yang membawa kode enhance dan tempaan ("id+8"), dipakai saat barang berada di luar tas: gudang, lelang, toko, beli kembali. */
    fun tag(id: String, code: Int): String = if (code > 0) "$id+$code" else id
    fun baseOf(tagged: String): String = tagged.substringBefore('+')
    fun codeOf(tagged: String): Int = tagged.substringAfter('+', "").toIntOrNull()?.let { code(lv(it), craft(it)) } ?: 0

    fun encode(m: Map<String, Int>): String = m.entries.filter { it.value > 0 }.joinToString(",") { "${it.key}:${it.value}" }
    fun decode(s: String?): Map<String, Int> = s.orEmpty().split(",").mapNotNull { e ->
        val p = e.split(":")
        if (p.size == 2) p[0] to (p[1].toIntOrNull() ?: 0) else null
    }.toMap()
}

/** Barang dengan kode enhance dan tempaan [level]: angkanya ikut naik. */
fun ItemDef.plus(level: Int): ItemDef = if (level <= 0) this else copy(
    attack = Forge.boost(attack, level), defense = Forge.boost(defense, level), bonus = bonus.mapValues { Forge.boost(it.value, level) },
)

/** Harga jual ke pedagang untuk barang milik karakter ini, termasuk tingkat enhance-nya. */
fun CharacterState.sellPriceOf(i: ItemDef): Long = Forge.sell(i, codeOf(i.id))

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

    /** Mutu tempaan: makin ahli, makin sering halus dan Mahakarya. */
    fun rollGrade(lv: Int, r: Random): Int = r.nextInt(100).let { if (it < 1 + lv) 3 else if (it < 10 + 5 * lv) 2 else 1 }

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

    /** Peluang (persen) seorang pengunjung membeli pada harga [price] per buah; di atas [cap] tidak ada yang mau. */
    fun appeal(price: Long, value: Long, cap: Long = cap(value)): Int {
        if (value <= 0 || price <= 0 || price > cap) return 0
        val q = price.toDouble() / value
        return when {
            q <= 0.7 -> 95
            q <= 1.0 -> (95 - (q - 0.7) / 0.3 * 35).toInt()
            else -> (60 - (price - value).toDouble() / (cap - value).coerceAtLeast(1) * 52).toInt()
        }
    }

    /** Harga tertinggi yang masih mungkin laku. */
    fun cap(value: Long) = value * 13 / 10
}
