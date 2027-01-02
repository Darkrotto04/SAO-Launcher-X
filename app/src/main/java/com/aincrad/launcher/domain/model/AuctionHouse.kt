package com.aincrad.launcher.domain.model

import kotlin.math.ceil
import kotlin.random.Random

/** Kapasitas Gudang Kota (dipakai bersama semua karakter di akun): slot barang dan batas simpanan Gold. */
object WarehouseRules {
    const val BASE = 40
    const val STEP = 20
    val SLOT_COSTS = longArrayOf(30_000, 75_000, 150_000, 300_000, 600_000, 1_200_000, 2_500_000, 5_000_000, 10_000_000, 20_000_000)
    /** Batas simpanan Gold tiap tingkat dan harga untuk naik ke tingkat berikutnya. */
    val GOLD_CAPS = longArrayOf(1_000_000, 5_000_000, 20_000_000, 100_000_000, 500_000_000, 2_000_000_000, 10_000_000_000)
    val GOLD_COSTS = longArrayOf(50_000, 250_000, 1_000_000, 5_000_000, 20_000_000, 80_000_000)

    fun slots(up: Int) = BASE + up.coerceIn(0, SLOT_COSTS.size) * STEP
    fun goldCap(up: Int) = GOLD_CAPS[up.coerceIn(0, GOLD_CAPS.size - 1)]
    /** 0 = sudah maksimal. */
    fun slotCost(up: Int) = SLOT_COSTS.getOrElse(up) { 0L }
    fun goldCost(up: Int) = GOLD_COSTS.getOrElse(up) { 0L }
}

/**
 * Balai Lelang. Sebelum ada mode online, lawan transaksinya pedagang NPC yang disimulasikan: daftar barang,
 * tawaran, dan pembeli dihitung dari waktu dan benih acak, jadi tidak perlu proses yang terus berjalan.
 * Semua fungsi di sini murni (tanpa penyimpanan); server online nanti cukup mengganti sumber datanya.
 *
 * Harga pasar selalu di bawah harga toko dan di atas harga jual ke pedagang, sehingga membeli di toko lalu
 * melelangnya tidak pernah untung.
 */
object AuctionHouse {
    const val HOUR = 3_600_000L
    private const val WAVE = 2 * HOUR
    private const val PER_WAVE = 9
    /** Lelang tambahan tiap gelombang yang levelnya dekat dengan level pemain, di lantai mana pun ia berada. */
    private const val PER_WAVE_NEAR = 9
    private const val BAND = 10
    private const val MAX_HOURS = 12
    /** Lelang milik pemain yang boleh berjalan bersamaan (per akun). */
    const val MAX_SALES = 10
    /** Potongan dari harga laku. */
    const val TAX_PERCENT = 5
    val DURATIONS = listOf(12, 24, 48)

    /** Biaya pasang (tidak kembali): 1% / 2% / 3% dari harga awal, paling sedikit 50 Gold. */
    fun fee(start: Long, hours: Int): Long = (start * (DURATIONS.indexOf(hours).coerceAtLeast(0) + 1) / 100).coerceAtLeast(50L)
    fun net(price: Long): Long = price - price * TAX_PERCENT / 100
    /** Tawaran sah berikutnya setelah [price]. */
    fun raise(price: Long): Long = maxOf(price + 1, ceil(price * 1.05).toLong())

    enum class Kind { GEAR, BAG }

    /** Harga pasar satu buah; 0 = tidak bisa dilelang (perlengkapan awal dan barang premium Diamond yang belum di-enhance). [id] boleh membawa tingkat ("id+8"). */
    fun value(kind: Kind, id: String): Long = when (kind) {
        Kind.BAG -> BagItems.get(id)?.let { if (it.buyPrice > 0) it.buyPrice * 6 / 10 else it.sellPrice * 22 / 10 } ?: 0L
        Kind.GEAR -> ItemCatalog.get(Forge.baseOf(id))?.let { i ->
            when {
                Forge.codeOf(id) > 0 -> Forge.market(i, Forge.codeOf(id))
                i.bound || id in ItemCatalog.starterItems || i.diamondPrice > 0 -> 0L
                i.price > 0 -> i.price * 6 / 10
                else -> i.sellPrice * 3 * (40 + i.requiredLevel.coerceAtLeast(1)) / 40
            }
        } ?: 0L
    }

    /** Harga tertinggi yang mau dibayar pembeli untuk satu buah. */
    fun ceiling(kind: Kind, id: String): Long {
        val c = if (kind == Kind.GEAR) Forge.codeOf(id) else 0
        return if (c > 0) ItemCatalog.get(Forge.baseOf(id))?.let { Forge.ceiling(it, c) } ?: 0L else value(kind, id) * 13 / 10
    }

    /** Barang yang dilelang pedagang NPC. [cap] = tawaran tertinggi yang mau dibayar penawar NPC lain. */
    data class Lot(
        val id: String, val kind: Kind, val item: String, val qty: Int, val seller: String,
        val start: Long, val buyout: Long, val from: Long, val end: Long, val cap: Long, val seed: Int,
    )

    /** Tawaran pemain; [outAt] = saat penawar lain menyalipnya (0 = tidak disalip). */
    data class Bid(val lot: Lot, val amount: Long, val at: Long, val outAt: Long, val refunded: Boolean = false)

    /** Keadaan harga sebuah lelang pada suatu saat. */
    data class Quote(val price: Long, val bids: Int, val mine: Boolean, val next: Long)

    /** Lelang milik pemain. */
    data class Sale(
        val id: String, val kind: Kind, val item: String, val qty: Int, val start: Long, val buyout: Long,
        val from: Long, val end: Long, val seed: Int, val owner: String,
    )

    data class SaleState(val price: Long, val bids: Int, val sold: Boolean, val over: Boolean, val at: Long, val buyer: String)

    private val names = listOf(
        "Wira", "Kinanti", "Bagas", "Laras", "Ki Sentanu", "Ranti", "Jaka Tingkir", "Dewi Anjani", "Panji", "Melati", "Aria", "Sekar", "Gilang", "Nyi Ratih",
        "Tegar", "Ayu Wening", "Rangga", "Citra", "Mahesa", "Puspa", "Lodra", "Intan", "Satya", "Kirana",
    )
    fun trader(seed: Int): String = names[Random(seed).nextInt(names.size)]

    private val goods: List<GoodDef> by lazy { BagItems.goods.filter { value(Kind.BAG, it.id) > 0 } }
    private val gearByTier: Map<Pair<Int, Rarity>, List<ItemDef>> by lazy { ItemCatalog.all.filter { value(Kind.GEAR, it.id) > 0 }.groupBy { it.tier to it.rarity } }
    private val rarityOdds = listOf(Rarity.COMMON to 26, Rarity.RARE to 34, Rarity.EPIC to 25, Rarity.LEGENDARY to 11, Rarity.MYTH to 3, Rarity.GOD to 1)

    private fun rarity(r: Random): Rarity {
        var n = r.nextInt(rarityOdds.sumOf { it.second })
        return rarityOdds.first { n -= it.second; n < 0 }.first
    }

    private val gearByLevel: List<ItemDef> by lazy { ItemCatalog.all.filter { value(Kind.GEAR, it.id) > 0 }.sortedBy { it.requiredLevel } }

    /** Perlengkapan yang levelnya sekitar [level]: dari 15 di bawah sampai 8 di atas; bila kosong, yang tertinggi di bawahnya. */
    private fun nearGear(level: Int): List<ItemDef> = gearByLevel.filter { it.requiredLevel in level - 15..level + 8 }.ifEmpty {
        val top = gearByLevel.last { it.requiredLevel <= maxOf(level, gearByLevel.first().requiredLevel) }.requiredLevel
        gearByLevel.filter { it.requiredLevel in top - 12..top }
    }

    /** [near] = level yang dituju (0 = barang campuran untuk semua level). */
    private fun lot(wave: Long, i: Int, near: Int = 0): Lot? {
        val seed = (wave * 7_919L + i * 104_729L + near * 1_299_709L).hashCode() * 31 + i
        val r = Random(seed)
        val from = wave * WAVE + r.nextLong(WAVE)
        val end = from + (4 + r.nextInt(MAX_HOURS - 3)) * HOUR
        val kind: Kind
        val item: String
        val qty: Int
        if (near > 0 && r.nextInt(100) < 80) {
            val want = rarity(r)
            val l = nearGear(near)
            val pool = l.filter { it.rarity == want }.ifEmpty { l }
            kind = Kind.GEAR
            item = pool[r.nextInt(pool.size)].id
            qty = 1
        } else if (near > 0 || r.nextInt(100) < 38) {
            val pool = if (near > 0) goods.filter { it.kind != GoodKind.MATERIAL && it.minLevel in near / 2..near + 8 }.ifEmpty { goods } else goods
            val g = pool[r.nextInt(pool.size)]
            kind = Kind.BAG
            item = g.id
            qty = if (g.kind == GoodKind.SPACE) 1 else if (g.kind == GoodKind.MATERIAL) listOf(10, 20, 30, 50, 99)[r.nextInt(5)] else listOf(5, 10, 20, 30)[r.nextInt(4)]
        } else {
            // tier 0 = barang unik drop boss
            val tier = r.nextInt(0, GearTiers.all.size + 1)
            val want = rarity(r)
            val pool = gearByTier[tier to want] ?: gearByTier[tier to Rarity.EPIC] ?: gearByTier[tier to Rarity.RARE] ?: return null
            kind = Kind.GEAR
            item = pool[r.nextInt(pool.size)].id
            qty = 1
        }
        // perlengkapan dari pedagang mendekati harga toko, karena barang yang sudah diolah laku di atas harga itu
        val gear = if (kind == Kind.GEAR) ItemCatalog.get(item)?.price ?: 0L else 0L
        val v = if (gear > 0) gear * 104 / 100 else value(kind, item) * qty
        val start = (v * (if (gear > 0) 0.88 + r.nextDouble() * 0.04 else 0.45 + r.nextDouble() * 0.25)).toLong().coerceAtLeast(1L)
        val buyout = (v * (1.0 + r.nextDouble() * 0.35)).toLong().coerceAtLeast(start + 2)
        val cap = (v * (if (gear > 0) 0.94 + r.nextDouble() * 0.05 else 0.72 + r.nextDouble() * 0.26)).toLong().coerceIn(start + 1, buyout - 1)
        return Lot(if (near > 0) "$wave-$i-$near" else "$wave-$i", kind, item, qty, trader(seed + 5), start, buyout, from, end, cap, seed)
    }

    /** Semua lelang NPC yang sedang berjalan pada saat [now] untuk pemain ber-[level]. */
    fun lots(now: Long, level: Int): List<Lot> {
        val w = now / WAVE
        val near = (level / BAND * BAND + BAND / 2).coerceAtLeast(1)
        return ((w - (MAX_HOURS + 2) * HOUR / WAVE)..w).flatMap { wave ->
            (0 until PER_WAVE).mapNotNull { lot(wave, it) } + (0 until PER_WAVE_NEAR).mapNotNull { lot(wave, it, near) }
        }.filter { now >= it.from && now < it.end }
    }

    /** Tawaran NPC sejauh ini, bila pemain tidak ikut. */
    private fun npcPrice(l: Lot, now: Long): Pair<Long, Int> {
        val r = Random(l.seed + 11)
        val top = l.start + ((l.cap - l.start) * r.nextDouble()).toLong()
        val times = List(r.nextInt(8)) { r.nextDouble() }.sorted()
        val done = times.count { l.from + ((l.end - l.from) * it).toLong() <= now }
        if (done == 0) return l.start to 0
        return (l.start + (top - l.start) * (done - 1) / maxOf(1, times.size - 1)) to done
    }

    fun quote(l: Lot, bid: Bid?, now: Long): Quote {
        val (p, n) = npcPrice(l, bid?.at ?: now)
        if (bid == null) return Quote(p, n, false, if (n == 0) l.start else raise(p))
        if (bid.outAt == 0L || now < bid.outAt) return Quote(bid.amount, n + 1, true, raise(bid.amount))
        val q = minOf(l.cap, raise(bid.amount)).coerceAtLeast(bid.amount + 1)
        return Quote(q, n + 2, false, raise(q))
    }

    /** Catat tawaran pemain dan tentukan kapan (atau apakah) penawar NPC menyalipnya. */
    fun placeBid(l: Lot, amount: Long, now: Long): Bid {
        val r = Random(l.seed + (now / 1000).toInt())
        val at = now + (3 + r.nextInt(25)) * 60_000L
        return Bid(l, amount, now, if (amount < l.cap && at < l.end - 60_000L) at else 0L)
    }

    /** Pemain menang bila tawarannya tidak tersalip sampai waktu habis. */
    fun won(b: Bid, now: Long) = b.outAt == 0L && now >= b.lot.end
    fun outbid(b: Bid, now: Long) = b.outAt in 1..now

    /** Pembeli NPC datang tiap 1-6 jam dengan harga taksiran masing-masing. */
    fun saleState(s: Sale, now: Long): SaleState {
        val ref = value(s.kind, s.item) * s.qty
        val made = s.kind == Kind.GEAR && Forge.codeOf(s.item) > 0
        val top0 = ceiling(s.kind, s.item) * s.qty
        val r = Random(s.seed)
        var t = s.from
        var price = s.start
        var top = 0L
        var bids = 0
        var buyer = ""
        var last = s.from
        while (true) {
            t += ((1.0 + r.nextDouble() * 5.0) * HOUR).toLong()
            val roll = r.nextDouble()
            val v = if (made) (ref * 0.9 + (top0 - ref * 0.9) * roll).toLong() else (ref * (0.55 + roll * 0.65)).toLong()
            val who = trader(r.nextInt())
            if (t > now || t >= s.end) break
            if (s.buyout > 0 && v >= s.buyout) return SaleState(s.buyout, bids + 1, true, true, t, who)
            if (v < (if (bids == 0) s.start else raise(price))) continue
            price = if (bids == 0) s.start else minOf(v, raise(top)).coerceAtLeast(raise(price))
            if (v > top) { top = v; buyer = who }
            bids++
            last = t
        }
        if (s.buyout > 0) price = minOf(price, s.buyout)
        val over = now >= s.end
        return SaleState(price, bids, over && bids > 0, over, if (over) s.end else last, buyer)
    }
}
