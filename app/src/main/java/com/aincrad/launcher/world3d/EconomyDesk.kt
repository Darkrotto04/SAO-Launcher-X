package com.aincrad.launcher.world3d

import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.domain.model.AuctionHouse
import com.aincrad.launcher.domain.model.AuctionHouse.Kind
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.BagRules
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.Forge
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.iconFor
import com.aincrad.launcher.domain.model.nameFor
import com.aincrad.launcher.domain.model.plus
import com.aincrad.launcher.domain.model.WarehouseRules
import com.aincrad.launcher.domain.model.canUse
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.domain.model.jobLabel
import com.aincrad.launcher.ui.i18n.ln
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.world.WorldArea
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Semua jual beli di dunia 3D: toko NPC, Mall, jual cepat (Dagang), Gudang Kota, dan Balai Lelang.
 * Dunia 3D mengirim satu aksi ("buy", "sell", "bid", ...) beserta isinya, dan menerima keadaan terbaru untuk
 * digambar ulang; Gold dan barang hanya berubah di sini, jadi angka di layar tidak pernah dipercaya begitu saja.
 *
 * Gudang, simpanan Gold, dan lelang tersimpan di tingkat akun (dipakai bersama semua karakter).
 */
internal object EconomyDesk {
    /** Menjual lewat menu DAGANG di luar kota: ongkos kurir 20%. */
    private const val COURIER_RATE = 80
    private const val BUYBACK = 40
    /** Bahan masak yang dijual Saudagar. */
    private val INGREDIENTS = listOf("rice", "egg", "spice", "honey", "mushroom", "meat", "fish")

    private class Pack(val id: String, val name: String, val desc: String, val goods: Map<String, Int>, val percent: Int, val icon: String) {
        val price: Long get() = goods.entries.sumOf { (id, n) -> (BagItems.get(id)?.buyPrice ?: 0L) * n } * percent / 100
    }

    private val packs = listOf(
        Pack("pack_adv", "Paket Petualang", "25 HP Potion dan 25 Ether, hemat 20%.", mapOf(BagItems.HP_POTION to 25, BagItems.MP_POTION to 25), 80, "menu_bag"),
        Pack("pack_hunt", "Paket Pemburu", "20 Hi-Potion, 10 Hi-Ether, dan 3 Tonik Kekuatan, hemat 20%.", mapOf("hi_potion" to 20, "hi_ether" to 10, "tonic_atk" to 3), 80, "menu_bag"),
        Pack("pack_boss", "Paket Penakluk Boss", "10 X-Potion, 10 Elixir, dan 5 Tonik tiap jenis, hemat 25%.", mapOf("x_potion" to 10, "elixir" to 10, "tonic_atk" to 5, "tonic_def" to 5), 75, "menu_bag"),
    )

    private fun g(n: Long) = formatAmount(n)
    private suspend fun CharacterRepository.now() = character.first()
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.list(key: String): MutableList<JSONObject> = (optJSONArray(key)?.objects() ?: emptyList()).toMutableList()

    suspend fun run(repo: CharacterRepository, city: WorldArea, inCity: Boolean, op: String, input: String): NpcScripts.Reply {
        val req = runCatching { JSONObject(input.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        val now = System.currentTimeMillis()
        val house = Auction(repo.account("auction"), now)
        if (house.settle()) repo.setAccount("auction", house.data)
        var ok = true
        val fail = { t: String -> ok = false; t }
        val toast: String = when (op) {
            "buy" -> buy(repo, req, city, fail)
            "sell" -> sell(repo, req, if (inCity) 100 else COURIER_RATE, fail)
            "back" -> buyBack(repo, req.optInt("i", -1), fail)
            "put" -> put(repo, req, fail)
            "take" -> if (req.has("items")) takeMany(repo, req, fail) else take(repo, req, fail)
            "gold" -> gold(repo, req.optLong("n"), fail)
            "up" -> upgrade(repo, req.optString("what"), fail)
            "bid" -> house.bid(repo, req.optString("lot"), req.optLong("n"), fail)
            "buyout" -> house.buyout(repo, req.optString("lot"), fail)
            "post" -> house.post(repo, req, fail)
            "cancel" -> house.cancel(req.optString("id"), fail)
            "collect" -> house.collect(repo, req.optInt("i", -1), fail)
            else -> ""
        }
        if (op in setOf("bid", "buyout", "post", "cancel", "collect")) repo.setAccount("auction", house.data)
        val c = repo.now()
        val mode = req.optString("mode", "SHOP")
        val shop = req.optString("shop")
        val out = JSONObject().put("mode", mode).put("shop", shop).put("op", op).put("ok", ok).put("gold", c.col).put("dia", c.diamond)
            .put("rate", if (inCity) 100 else COURIER_RATE).put("box", house.boxCount())
        when (mode) {
            "SHOP" -> out.put("stock", stock(c, shop, city)).put("back", backList(repo))
            "STORE" -> store(repo, c, out)
            "AUCTION" -> house.write(c, out)
        }
        return NpcScripts.Reply(close = true, toast = toast, desk = out)
    }

    // ---------------------------------------------------------------- barang

    private fun kindOf(o: JSONObject) = if (o.optString("k") == "GEAR") Kind.GEAR else Kind.BAG
    internal fun plusText(id: String) = madeText(Forge.codeOf(id))
    /** "+8 Mahakarya " di depan nama barang. */
    internal fun madeText(code: Int) = (if (Forge.lv(code) > 0) "+${Forge.lv(code)} " else "") + (if (Forge.craft(code) > 0) tr(Forge.CRAFT_NAMES[Forge.craft(code)]) + " " else "")
    internal fun nameOf(kind: Kind, id: String) = if (kind == Kind.GEAR) plusText(id) + tr(ItemCatalog.get(Forge.baseOf(id))?.name ?: id) else tr(BagItems.names[id] ?: id)
    /** Id barang di tas beserta tingkat enhance-nya. */
    internal fun held(c: CharacterState, kind: Kind, id: String) = if (kind == Kind.GEAR) Forge.tag(id, c.codeOf(id)) else id
    internal fun label(kind: Kind, id: String, n: Int) = nameOf(kind, id) + if (n > 1) " ×$n" else ""

    /** Keterangan lengkap satu barang untuk jendela 3D. Perlengkapan ber-enhance: "id" tetap id dasarnya (untuk gambar), "key" membawa tingkatnya. */
    internal fun describe(c: CharacterState, kind: Kind, id: String, n: Int): JSONObject {
        val o = JSONObject().put("k", kind.name).put("id", id).put("n", n).put("name", nameOf(kind, id))
        if (kind == Kind.GEAR) ItemCatalog.get(Forge.baseOf(id))?.let { base ->
            val lv = Forge.codeOf(id)
            val i = base.plus(lv)
            if (lv > 0) o.put("id", base.id).put("key", id).put("plus", Forge.lv(lv)).put("craft", Forge.craft(lv))
            o.put("name", plusText(id) + tr(i.nameFor(c.charClass))).put("tier", i.tier).put("slot", i.slot.name).put("icon", i.iconFor(c.charClass)).put("rarity", i.rarity.name).put("lv", i.requiredLevel).put("atk", i.attack).put("def", i.defense)
                .put("bonus", i.bonus.entries.joinToString(" · ") { "${it.key.name} +${it.value}" }).put("desc", tr(i.description))
                .put("job", if (c.canUse(i)) "" else tr(i.jobLabel())).put("usable", c.canUse(i) && c.level >= i.requiredLevel)
                .put("owned", base.id in c.ownedItems).put("sell", Forge.sell(base, lv))
        } else BagItems.get(id)?.let { b ->
            o.put("kind", b.kind.name).put("lv", b.minLevel).put("desc", tr(b.description)).put("have", c.bag[id] ?: 0).put("sell", b.sellPrice).put("usable", c.level >= b.minLevel)
        }
        return o
    }

    /** Alasan barang tidak muat di tas, atau null bila bisa diterima. */
    internal fun refuse(c: CharacterState, kind: Kind, id: String): String? = when {
        kind == Kind.GEAR && Forge.baseOf(id) in c.ownedItems -> ln("Karakter ini sudah punya ${nameOf(kind, id)}.", "This character already owns ${nameOf(kind, id)}.")
        !c.roomFor(if (kind == Kind.GEAR) listOf(Forge.baseOf(id)) else emptyList(), if (kind == Kind.BAG) listOf(id) else emptyList()) -> tr(BagRules.FULL)
        else -> null
    }

    internal suspend fun give(repo: CharacterRepository, kind: Kind, id: String, n: Int) {
        if (kind == Kind.GEAR) repo.giveGear(id) else repo.changeBag(id, n)
    }

    /** Keluarkan dari tas. @return id yang harus disimpan (perlengkapan membawa tingkat enhance-nya), atau null bila gagal. */
    internal suspend fun remove(repo: CharacterRepository, kind: Kind, id: String, n: Int): String? =
        if (kind == Kind.GEAR) repo.takeGear(id) else id.takeIf { repo.takeGood(id, n) }

    internal fun missing() = ln("Barang itu tidak ada di tas atau sedang dipakai.", "That item is not in the bag or is equipped.")

    // ---------------------------------------------------------------- toko & Mall

    private fun stock(c: CharacterState, shop: String, city: WorldArea): JSONArray {
        val out = JSONArray()
        fun good(id: String) = BagItems.get(id)?.let { out.put(describe(c, Kind.BAG, id, 1).put("price", it.buyPrice)) }
        fun premium() = ItemCatalog.premiumShop.forEach { out.put(describe(c, Kind.GEAR, it.id, 1).put("dia", it.diamondPrice)) }
        when (shop) {
            "SMITH" -> (city.tiers.flatMap { ItemCatalog.tierItems(it) } + ItemCatalog.goldShop).filter { it.price > 0 }.distinctBy { it.id }
                .sortedWith(compareBy({ !c.canUse(it) }, { it.requiredLevel > c.level }, { it.slot.ordinal }, { -it.requiredLevel }, { it.rarity.ordinal }))
                .forEach { out.put(describe(c, Kind.GEAR, it.id, 1).put("price", it.price)) }
            "MALL" -> {
                packs.forEach { p -> out.put(JSONObject().put("k", "PACK").put("id", p.id).put("name", tr(p.name)).put("desc", tr(p.desc)).put("icon", p.icon).put("price", p.price)) }
                BagItems.goods.filter { it.buyPrice > 0 }.forEach { good(it.id) }
                premium()
                listOf(1L, 10L, 100L, 1_000L).forEach { n ->
                    out.put(JSONObject().put("k", "DIA").put("id", n.toString()).put("name", "${g(n * ItemCatalog.DIAMOND_TO_GOLD)} Gold").put("icon", "menu_mall")
                        .put("desc", ln("Tukar Diamond menjadi Gold.", "Exchange Diamond for Gold.")).put("dia", n))
                }
            }
            "MERCHANT" -> { (listOf(BagItems.HP_POTION, BagItems.MP_POTION, "elixir", BagItems.REVIVE_SCROLL) + INGREDIENTS + listOf("ruby", "opal")).forEach { good(it) }; premium() }
            "SELL" -> {}
            else -> BagItems.goods.filter { it.buyPrice > 0 && (it.consumable || it.id == BagItems.REVIVE_SCROLL) }.forEach { good(it.id) }
        }
        return out
    }

    private suspend fun buy(repo: CharacterRepository, r: JSONObject, city: WorldArea, fail: (String) -> String): String {
        val id = r.optString("id")
        val n = r.optInt("n", 1).coerceIn(1, 999)
        val bought = { t: String -> ln("Dibeli: ", "Bought: ") + t }
        when (r.optString("k")) {
            "PACK" -> {
                val p = packs.firstOrNull { it.id == id } ?: return fail(tr("Item tidak dikenal."))
                val c = repo.now()
                if (!c.roomFor(emptyList(), p.goods.keys)) return fail(tr(BagRules.FULL))
                if (!repo.pay(p.price * n)) return fail(tr("Gold tidak cukup."))
                p.goods.forEach { (gid, k) -> repo.changeBag(gid, k * n) }
                return bought(tr(p.name) + if (n > 1) " ×$n" else "")
            }
            "DIA" -> {
                val d = id.toLongOrNull() ?: 0L
                return if (repo.exchangeDiamond(d * n)) "+${g(d * n * ItemCatalog.DIAMOND_TO_GOLD)} Gold" else fail(tr("Diamond tidak cukup."))
            }
            "GEAR" -> {
                val i = ItemCatalog.get(id) ?: return fail(tr("Item tidak dikenal."))
                // yang tidak dijual pandai besi kota ini tidak bisa dibeli
                if (i.price > 0 && i.tier > 0 && i.tier !in city.tiers) return fail(tr("Item ini tidak dijual."))
                return repo.buyEquipment(id, i.price <= 0)?.let { fail(tr(it)) } ?: bought(tr(i.name))
            }
            else -> return repo.buyGood(id, n)?.let { fail(tr(it)) } ?: bought(label(Kind.BAG, id, n))
        }
    }

    /** Jual banyak barang sekaligus; semua masuk daftar beli kembali. */
    private suspend fun sell(repo: CharacterRepository, r: JSONObject, rate: Int, fail: (String) -> String): String {
        var total = 0L
        var count = 0
        val store = repo.account("store")
        val back = store.list("back")
        val c = repo.now()
        for (o in r.optJSONArray("items")?.objects() ?: emptyList()) {
            val kind = kindOf(o)
            val id = o.optString("id")
            val n = o.optInt("n", 1).coerceAtLeast(1)
            val unit = if (kind == Kind.GEAR) ItemCatalog.get(id)?.let { Forge.sell(it, c.codeOf(id)) } ?: 0L else BagItems.get(id)?.sellPrice ?: 0L
            if (unit <= 0L) continue
            val got = remove(repo, kind, id, n) ?: continue
            val gain = (unit * n * rate / 100).coerceAtLeast(1L)
            total += gain
            count += n
            back.add(0, JSONObject().put("k", kind.name).put("id", got).put("n", n).put("g", gain).put("slot", repo.currentSlot))
        }
        if (count == 0) return fail(missing())
        repo.addCol(total)
        store.put("back", JSONArray(back.take(BUYBACK)))
        repo.setAccount("store", store)
        return ln("Terjual $count barang: +${g(total)} Gold", "Sold $count items: +${g(total)} Gold")
    }

    private suspend fun backList(repo: CharacterRepository): JSONArray {
        val c = repo.now()
        val out = JSONArray()
        repo.account("store").list("back").forEachIndexed { i, o ->
            if (o.optInt("slot") == repo.currentSlot) out.put(describe(c, kindOf(o), o.getString("id"), o.optInt("n", 1)).put("price", o.optLong("g")).put("i", i))
        }
        return out
    }

    private suspend fun buyBack(repo: CharacterRepository, i: Int, fail: (String) -> String): String {
        val store = repo.account("store")
        val back = store.list("back")
        val o = back.getOrNull(i) ?: return fail(tr("Item tidak dikenal."))
        val kind = kindOf(o)
        val id = o.getString("id")
        refuse(repo.now(), kind, id)?.let { return fail(it) }
        if (!repo.pay(o.optLong("g"))) return fail(tr("Gold tidak cukup."))
        give(repo, kind, id, o.optInt("n", 1))
        back.removeAt(i)
        store.put("back", JSONArray(back))
        repo.setAccount("store", store)
        return ln("Dibeli kembali: ", "Bought back: ") + label(kind, id, o.optInt("n", 1))
    }

    // ---------------------------------------------------------------- Gudang Kota

    /** Isi gudang: {"goods": {id: jumlah}, "gear": [id, ...], "up", "gup"}. */
    private fun used(s: JSONObject) = (s.optJSONObject("goods")?.length() ?: 0) + (s.optJSONArray("gear")?.length() ?: 0)

    private suspend fun store(repo: CharacterRepository, c: CharacterState, out: JSONObject) {
        val s = repo.account("store")
        val items = JSONArray()
        s.optJSONObject("goods")?.let { gs -> gs.keys().asSequence().sorted().forEach { items.put(describe(c, Kind.BAG, it, gs.optInt(it))) } }
        s.optJSONArray("gear")?.let { a -> (0 until a.length()).map { a.getString(it) }.forEach { items.put(describe(c, Kind.GEAR, it, 1)) } }
        val up = s.optInt("up")
        val gup = s.optInt("gup")
        out.put("items", items).put("used", used(s)).put("cap", WarehouseRules.slots(up)).put("step", WarehouseRules.STEP).put("upCost", WarehouseRules.slotCost(up))
            .put("vault", repo.bankGold.first()).put("vaultCap", WarehouseRules.goldCap(gup)).put("vaultNext", if (WarehouseRules.goldCost(gup) > 0) WarehouseRules.goldCap(gup + 1) else 0L)
            .put("vaultCost", WarehouseRules.goldCost(gup))
    }

    private suspend fun put(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
        val s = repo.account("store")
        val goods = s.optJSONObject("goods") ?: JSONObject()
        val gear = s.optJSONArray("gear") ?: JSONArray()
        var moved = 0
        var last = ""
        for (o in r.optJSONArray("items")?.objects() ?: emptyList()) {
            val kind = kindOf(o)
            val id = o.optString("id")
            val n = o.optInt("n", 1).coerceAtLeast(1)
            val fits = kind == Kind.BAG && goods.has(id) || goods.length() + gear.length() < WarehouseRules.slots(s.optInt("up"))
            if (!fits) { if (moved == 0) return fail(ln("Gudang penuh. Perluas dulu.", "The warehouse is full. Expand it first.")); break }
            val got = remove(repo, kind, id, n) ?: continue
            if (kind == Kind.GEAR) gear.put(got) else goods.put(id, goods.optInt(id) + n)
            moved++
            last = label(kind, got, n)
        }
        if (moved == 0) return fail(missing())
        repo.setAccount("store", s.put("goods", goods).put("gear", gear))
        return if (moved == 1) ln("Disimpan: ", "Stored: ") + last else ln("$moved jenis barang disimpan", "$moved kinds of items stored")
    }

    private suspend fun take(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
        val kind = kindOf(r)
        val id = r.optString("id")
        val s = repo.account("store")
        refuse(repo.now(), kind, id)?.let { return fail(it) }
        var n = 1
        if (kind == Kind.GEAR) {
            val gear = s.optJSONArray("gear") ?: JSONArray()
            val at = (0 until gear.length()).firstOrNull { gear.getString(it) == id } ?: return fail(tr("Item tidak dikenal."))
            gear.remove(at)
        } else {
            val goods = s.optJSONObject("goods") ?: JSONObject()
            val have = goods.optInt(id)
            n = r.optInt("n", 1).coerceIn(1, maxOf(1, have))
            if (have <= 0) return fail(tr("Item tidak dikenal."))
            if (n == have) goods.remove(id) else goods.put(id, have - n)
        }
        repo.setAccount("store", s)
        give(repo, kind, id, n)
        return ln("Diambil: ", "Taken: ") + label(kind, id, n)
    }

    /** Ambil beberapa jenis sekaligus; yang tidak muat atau sudah dimiliki tetap di gudang. */
    private suspend fun takeMany(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
        val list = r.optJSONArray("items")?.objects() ?: emptyList()
        var moved = 0
        var why = ""
        var last = ""
        for (o in list) {
            var bad = false
            val t = take(repo, o) { bad = true; it }
            if (bad) why = t else { moved++; last = t }
        }
        return when {
            moved == 0 -> fail(why.ifBlank { tr("Item tidak dikenal.") })
            moved == list.size -> if (moved == 1) last else ln("$moved jenis barang diambil", "$moved kinds of items taken")
            else -> ln("$moved dari ${list.size} jenis diambil. $why", "$moved of ${list.size} kinds taken. $why")
        }
    }

    /** [n] > 0 = setor, < 0 = tarik. */
    private suspend fun gold(repo: CharacterRepository, n: Long, fail: (String) -> String): String {
        if (n == 0L) return fail(tr("Jumlah tidak valid."))
        if (n < 0) return repo.bankWithdraw(-n)?.let { fail(tr(it)) } ?: (ln("Ditarik ", "Withdrew ") + g(-n) + " Gold")
        val cap = WarehouseRules.goldCap(repo.account("store").optInt("gup"))
        if (repo.bankGold.first() + n > cap) return fail(ln("Batas simpanan Gold ${g(cap)}. Naikkan batasnya dulu.", "The Gold limit is ${g(cap)}. Raise it first."))
        return repo.bankDeposit(n)?.let { fail(tr(it)) } ?: (ln("Disetor ", "Deposited ") + g(n) + " Gold")
    }

    private suspend fun upgrade(repo: CharacterRepository, what: String, fail: (String) -> String): String {
        if (what == "bag") return repo.upgradeBag()?.let { fail(tr(it)) } ?: ln("Tas diperluas.", "Bag expanded.")
        val s = repo.account("store")
        val key = if (what == "gold") "gup" else "up"
        val lv = s.optInt(key)
        val cost = if (what == "gold") WarehouseRules.goldCost(lv) else WarehouseRules.slotCost(lv)
        if (cost <= 0L) return fail(ln("Sudah tingkat tertinggi.", "Already at the highest level."))
        if (!repo.pay(cost)) return fail(tr("Gold tidak cukup."))
        repo.setAccount("store", s.put(key, lv + 1))
        return if (what == "gold") ln("Batas Gold naik menjadi ${g(WarehouseRules.goldCap(lv + 1))}.", "Gold limit raised to ${g(WarehouseRules.goldCap(lv + 1))}.")
        else ln("Gudang menjadi ${WarehouseRules.slots(lv + 1)} slot.", "The warehouse now has ${WarehouseRules.slots(lv + 1)} slots.")
    }

    // ---------------------------------------------------------------- Balai Lelang

    /**
     * Data lelang akun: "bids" (tawaran pemain), "sales" (barang yang dipasang), "gone" (lelang NPC yang sudah diambil),
     * "box" (hasil: Gold dan barang yang menunggu diambil). [settle] memindahkan yang sudah selesai ke "box".
     */
    private class Auction(val data: JSONObject, val now: Long) {
        private val gone = data.optJSONObject("gone") ?: JSONObject()
        private val bids = data.list("bids").map { readBid(it) }.toMutableList()
        private val sales = data.list("sales").map { readSale(it) }.toMutableList()
        private val box = data.list("box")

        private fun lotJson(l: AuctionHouse.Lot) = JSONObject().put("id", l.id).put("k", l.kind.name).put("item", l.item).put("n", l.qty).put("by", l.seller)
            .put("start", l.start).put("buy", l.buyout).put("from", l.from).put("end", l.end).put("cap", l.cap).put("seed", l.seed)
        private fun readBid(o: JSONObject): AuctionHouse.Bid {
            val l = o.getJSONObject("lot")
            return AuctionHouse.Bid(AuctionHouse.Lot(l.getString("id"), kindOf(l), l.getString("item"), l.getInt("n"), l.getString("by"), l.getLong("start"), l.getLong("buy"),
                l.getLong("from"), l.getLong("end"), l.getLong("cap"), l.getInt("seed")), o.getLong("g"), o.getLong("at"), o.getLong("out"), o.optBoolean("ref"))
        }
        private fun readSale(o: JSONObject) = AuctionHouse.Sale(o.getString("id"), kindOf(o), o.getString("item"), o.getInt("n"), o.getLong("start"), o.getLong("buy"),
            o.getLong("from"), o.getLong("end"), o.getInt("seed"), o.optString("by"))

        private fun save() {
            data.put("gone", gone)
            data.put("bids", JSONArray(bids.map { JSONObject().put("lot", lotJson(it.lot)).put("g", it.amount).put("at", it.at).put("out", it.outAt).put("ref", it.refunded) }))
            data.put("sales", JSONArray(sales.map { JSONObject().put("id", it.id).put("k", it.kind.name).put("item", it.item).put("n", it.qty).put("start", it.start).put("buy", it.buyout)
                .put("from", it.from).put("end", it.end).put("seed", it.seed).put("by", it.owner) }))
            data.put("box", JSONArray(box))
        }

        private fun boxGold(amount: Long, why: String) = box.add(0, JSONObject().put("g", amount).put("why", why).put("t", now))
        private fun boxItem(kind: Kind, id: String, n: Int, why: String) = box.add(0, JSONObject().put("k", kind.name).put("id", id).put("n", n).put("why", why).put("t", now))
        fun boxCount() = box.size

        /** Selesaikan lelang yang sudah berakhir. @return true bila ada perubahan. */
        fun settle(): Boolean {
            var changed = false
            for (i in bids.indices.reversed()) {
                val b = bids[i]
                if (AuctionHouse.outbid(b, now) && !b.refunded) {
                    boxGold(b.amount, "OUTBID:${b.lot.item}:${b.lot.kind}")
                    bids[i] = b.copy(refunded = true)
                    changed = true
                }
                if (now >= b.lot.end) {
                    if (AuctionHouse.won(b, now)) boxItem(b.lot.kind, b.lot.item, b.lot.qty, "WON")
                    gone.put(b.lot.id, b.lot.end)
                    bids.removeAt(i)
                    changed = true
                }
            }
            for (i in sales.indices.reversed()) {
                val s = sales[i]
                val st = AuctionHouse.saleState(s, now)
                if (!st.over) continue
                if (st.sold) boxGold(AuctionHouse.net(st.price), "SOLD:${s.item}:${s.kind}:${s.qty}:${st.buyer}") else boxItem(s.kind, s.item, s.qty, "UNSOLD")
                sales.removeAt(i)
                changed = true
            }
            gone.keys().asSequence().toList().filter { gone.optLong(it) <= now }.forEach { gone.remove(it) }
            if (changed) save()
            return changed
        }

        private fun find(id: String, level: Int) = AuctionHouse.lots(now, level).firstOrNull { it.id == id && !gone.has(it.id) } ?: bids.firstOrNull { it.lot.id == id }?.lot
        private fun ended() = ln("Lelang itu sudah berakhir.", "That auction has ended.")

        suspend fun bid(repo: CharacterRepository, id: String, amount: Long, fail: (String) -> String): String {
            val l = find(id, repo.now().level) ?: return fail(ended())
            val old = bids.firstOrNull { it.lot.id == id }
            val q = AuctionHouse.quote(l, old, now)
            if (q.mine) return fail(ln("Tawaranmu sudah yang tertinggi.", "You already hold the highest bid."))
            if (amount < q.next) return fail(ln("Tawaran paling sedikit ${g(q.next)} Gold.", "The minimum bid is ${g(q.next)} Gold."))
            if (amount >= l.buyout) return buyout(repo, id, fail)
            if (!repo.pay(amount)) return fail(tr("Gold tidak cukup."))
            bids.removeAll { it.lot.id == id }
            bids.add(0, AuctionHouse.placeBid(l, amount, now))
            save()
            return ln("Tawaran ${g(amount)} Gold dipasang. Gold kembali bila ada yang menawar lebih tinggi.", "Bid of ${g(amount)} Gold placed. The Gold returns if someone outbids you.")
        }

        suspend fun buyout(repo: CharacterRepository, id: String, fail: (String) -> String): String {
            val l = find(id, repo.now().level) ?: return fail(ended())
            if (!repo.pay(l.buyout)) return fail(tr("Gold tidak cukup."))
            bids.firstOrNull { it.lot.id == id }?.let { b -> if (!b.refunded) boxGold(b.amount, "OUTBID:${l.item}:${l.kind}") }
            bids.removeAll { it.lot.id == id }
            gone.put(l.id, l.end)
            val direct = refuse(repo.now(), l.kind, l.item) == null
            if (direct) give(repo, l.kind, l.item, l.qty) else boxItem(l.kind, l.item, l.qty, "WON")
            save()
            return ln("Dibeli: ", "Bought: ") + label(l.kind, l.item, l.qty) + if (direct) "" else ln(" (menunggu di HASIL)", " (waiting in RESULTS)")
        }

        suspend fun post(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
            val kind = kindOf(r)
            val id = r.optString("id")
            val n = if (kind == Kind.GEAR) 1 else r.optInt("n", 1).coerceIn(1, 999)
            val start = r.optLong("start")
            val buy = r.optLong("buy")
            val hours = r.optInt("hours", 24)
            val fee = AuctionHouse.fee(start, hours)
            if (AuctionHouse.value(kind, held(repo.now(), kind, id)) <= 0L) return fail(ln("Barang ini terikat dan tidak bisa dilelang.", "This item is bound and cannot be auctioned."))
            if (sales.size >= AuctionHouse.MAX_SALES) return fail(ln("Paling banyak ${AuctionHouse.MAX_SALES} lelang sekaligus.", "At most ${AuctionHouse.MAX_SALES} auctions at a time."))
            if (start <= 0 || hours !in AuctionHouse.DURATIONS || (buy > 0 && buy < start)) return fail(ln("Harga beli langsung harus di atas harga awal.", "The buyout must be above the starting price."))
            if (repo.now().col < fee) return fail(tr("Gold tidak cukup."))
            val got = remove(repo, kind, id, n) ?: return fail(missing())
            repo.pay(fee)
            sales.add(0, AuctionHouse.Sale("s$now", kind, got, n, start, buy, now, now + hours * AuctionHouse.HOUR, (now xor id.hashCode().toLong()).toInt(), repo.now().name))
            save()
            return ln("Dilelang: ", "Listed: ") + label(kind, got, n)
        }

        fun cancel(id: String, fail: (String) -> String): String {
            val s = sales.firstOrNull { it.id == id } ?: return fail(ended())
            if (AuctionHouse.saleState(s, now).bids > 0) return fail(ln("Sudah ada penawar, lelang tidak bisa dibatalkan.", "There is already a bid, so it cannot be cancelled."))
            sales.remove(s)
            boxItem(s.kind, s.item, s.qty, "CANCEL")
            save()
            return ln("Lelang dibatalkan. Barangnya ada di HASIL.", "Auction cancelled. The item is in RESULTS.")
        }

        /** Ambil satu hasil, atau semuanya bila [i] = -1. Barang yang tidak muat tetap menunggu. */
        suspend fun collect(repo: CharacterRepository, i: Int, fail: (String) -> String): String {
            var sum = 0L
            var items = 0
            var stuck = ""
            for (o in if (i < 0) box.toList() else listOfNotNull(box.getOrNull(i))) {
                if (o.has("g")) {
                    sum += o.getLong("g")
                } else {
                    val kind = kindOf(o)
                    val no = refuse(repo.now(), kind, o.getString("id"))
                    if (no != null) { stuck = no; continue }
                    give(repo, kind, o.getString("id"), o.optInt("n", 1))
                    items++
                }
                box.remove(o)
            }
            if (sum > 0) repo.addCol(sum)
            save()
            if (sum == 0L && items == 0) return fail(stuck.ifBlank { ln("Belum ada hasil.", "Nothing to collect yet.") })
            return listOfNotNull(if (sum > 0) "+${g(sum)} Gold" else null, if (items > 0) ln("$items barang diambil", "$items items taken") else null).joinToString(" · ")
        }

        private fun why(o: JSONObject): String {
            val p = o.optString("why").split(":")
            val item = if (p.size > 2) label(if (p[2] == "GEAR") Kind.GEAR else Kind.BAG, p[1], p.getOrNull(3)?.toIntOrNull() ?: 1) else ""
            return when (p[0]) {
                "OUTBID" -> ln("Tawaran kembali: $item", "Bid returned: $item")
                "SOLD" -> ln("Laku: $item · pembeli ${p.getOrElse(4) { "-" }}", "Sold: $item · buyer ${p.getOrElse(4) { "-" }}")
                "WON" -> ln("Menang lelang", "Auction won")
                "UNSOLD" -> ln("Tidak laku", "Not sold")
                else -> ln("Dibatalkan", "Cancelled")
            }
        }

        fun write(c: CharacterState, out: JSONObject) {
            fun quoted(l: AuctionHouse.Lot, b: AuctionHouse.Bid?): JSONObject {
                val q = AuctionHouse.quote(l, b, now)
                return describe(c, l.kind, l.item, l.qty).put("lot", l.id).put("by", l.seller).put("price", q.price).put("bids", q.bids).put("mine", q.mine).put("next", q.next)
                    .put("buy", l.buyout).put("left", (l.end - now) / 1000).put("val", AuctionHouse.value(l.kind, l.item) * l.qty).put("my", b?.amount ?: 0L)
            }
            val mine = bids.associateBy { it.lot.id }
            out.put("lots", JSONArray(AuctionHouse.lots(now, c.level).filter { !gone.has(it.id) }.sortedBy { it.end }.map { quoted(it, mine[it.id]) }))
            out.put("mine", JSONArray(bids.map { quoted(it.lot, it) }))
            out.put("sales", JSONArray(sales.map { s ->
                val st = AuctionHouse.saleState(s, now)
                describe(c, s.kind, s.item, s.qty).put("sale", s.id).put("price", st.price).put("bids", st.bids).put("buy", s.buyout).put("left", (s.end - now) / 1000).put("by", s.owner)
            }))
            out.put("maxSales", AuctionHouse.MAX_SALES).put("tax", AuctionHouse.TAX_PERCENT)
            out.put("results", JSONArray(box.map { o ->
                (if (o.has("g")) JSONObject().put("k", "GOLD").put("g", o.getLong("g")).put("name", "${g(o.getLong("g"))} Gold") else describe(c, kindOf(o), o.getString("id"), o.optInt("n", 1))).put("why", why(o))
            }))
            // harga pasar barang di tas (0 = terikat)
            val worn = c.equipped.values.toSet()
            out.put("val", JSONObject().also { v ->
                c.bag.filter { it.value > 0 }.keys.forEach { v.put(it, AuctionHouse.value(Kind.BAG, it)) }
                c.ownedItems.filter { it !in worn }.forEach { v.put(it, AuctionHouse.value(Kind.GEAR, held(c, Kind.GEAR, it))) }
            })
        }
    }
}
