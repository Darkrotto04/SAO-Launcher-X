package com.aincrad.launcher.world3d

import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.domain.model.AuctionHouse
import com.aincrad.launcher.domain.model.AuctionHouse.Kind
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.Cooking
import com.aincrad.launcher.domain.model.Crafting
import com.aincrad.launcher.domain.model.Forge
import com.aincrad.launcher.domain.model.GearTiers
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.Stall
import com.aincrad.launcher.domain.model.WorkSkill
import com.aincrad.launcher.domain.model.canUse
import com.aincrad.launcher.domain.model.nameFor
import com.aincrad.launcher.domain.model.plus
import com.aincrad.launcher.ui.i18n.ln
import com.aincrad.launcher.ui.i18n.tr
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Bengkel di dunia 3D: enhance, lebur, tempa, masak, dan toko pribadi.
 * Pola yang sama dengan [EconomyDesk]: satu aksi masuk, keadaan terbaru keluar, dan angka dari layar tidak dipercaya.
 */
internal object WorkDesk {
    /** Jeda paling singkat antar pengunjung toko pribadi. */
    private const val VISIT_GAP = 8_000L
    private var lastVisit = 0L

    private suspend fun CharacterRepository.now() = character.first()
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun needJson(m: Map<String, Int>) = JSONArray().also { a -> m.forEach { (id, n) -> a.put(JSONObject().put("id", id).put("n", n)) } }

    /** Poin Tempa dan level keahlian untuk sesi 3D. */
    fun skills(c: CharacterState): JSONObject = JSONObject().put("pts", c.work.points).put("craft", skill(c.work.craftExp)).put("cook", skill(c.work.cookExp))

    private fun skill(exp: Int): JSONObject {
        val lv = WorkSkill.levelOf(exp)
        return JSONObject().put("lv", lv).put("exp", exp - WorkSkill.need(lv)).put("next", if (lv >= WorkSkill.MAX) 0 else WorkSkill.need(lv + 1) - WorkSkill.need(lv))
    }

    suspend fun run(repo: CharacterRepository, op: String, input: String): NpcScripts.Reply {
        val req = runCatching { JSONObject(input.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        val out = JSONObject()
        var ok = true
        val fail = { t: String -> ok = false; t }
        val toast = when (op) {
            "enhance" -> enhance(repo, req, out, fail)
            "melt" -> melt(repo, req, fail)
            "craft" -> craft(repo, req, out, fail)
            "stone" -> stone(repo, req, fail)
            "cook" -> cook(repo, req, out, fail)
            "put" -> put(repo, req, fail)
            "take" -> take(repo, req.optInt("i", -1), fail)
            "visit" -> visit(repo, out)
            "name" -> { repo.setStall(repo.stall().put("name", req.optString("name").trim().take(24))); "" }
            else -> ""
        }
        val c = repo.now()
        val mode = req.optString("mode", "ENHANCE")
        out.put("mode", mode).put("op", op).put("ok", ok).put("gold", c.col).put("work", skills(c))
        when (mode) {
            "ENHANCE", "MELT" -> out.put("gear", gear(c))
            "CRAFT" -> recipes(c, req.optInt("tier", 0), out)
            "COOK" -> out.put("recipes", JSONArray().also { a ->
                Cooking.recipes.forEach { r ->
                    a.put(EconomyDesk.describe(c, Kind.BAG, r.id, 1).put("skill", r.level).put("need", needJson(r.need)))
                }
            }).put("extra", Cooking.extra(c.work.cookLevel))
            "STALL" -> stall(repo, c, out)
        }
        return NpcScripts.Reply(close = true, toast = toast, work = out)
    }

    // ---------------------------------------------------------------- enhance & lebur

    private fun gear(c: CharacterState): JSONArray {
        val worn = c.equipped.values.toSet()
        val out = JSONArray()
        c.ownedItems.mapNotNull { ItemCatalog.get(it) }.sortedWith(compareBy({ it.id !in worn }, { it.slot.ordinal }, { -it.rarity.ordinal }, { -it.requiredLevel })).forEach { i ->
            val code = c.codeOf(i.id)
            val lv = Forge.lv(code)
            val can = Forge.canEnhance(i)
            val m = Forge.melt(i, code)
            if (!can && m <= 0) return@forEach
            val o = EconomyDesk.describe(c, Kind.GEAR, i.id, 1).put("plus", lv).put("craft", Forge.craft(code)).put("sell", Forge.sell(i, code)).put("worn", i.id in worn).put("melt", m).put("can", can)
            stats(o, "now", i.plus(code))
            if (can && lv < Forge.MAX) {
                stats(o, "then", i.plus(code + 1))
                o.put("sellNext", Forge.sell(i, code + 1))
                o.put("pts", Forge.points(i, lv + 1)).put("cost", Forge.gold(i, lv + 1)).put("chance", Forge.chance(lv + 1))
            }
            out.put(o)
        }
        return out
    }

    private fun stats(o: JSONObject, key: String, i: ItemDef) {
        o.put(key, JSONObject().put("ATK", i.attack).put("DEF", i.defense).also { s -> i.bonus.forEach { (k, v) -> s.put(k.name, v) } })
    }

    private suspend fun enhance(repo: CharacterRepository, r: JSONObject, out: JSONObject, fail: (String) -> String): String {
        val c = repo.now()
        val i = ItemCatalog.get(r.optString("id"))?.takeIf { it.id in c.ownedItems && Forge.canEnhance(it) } ?: return fail(tr("Item ini tidak bisa di-enhance."))
        val to = c.plusOf(i.id) + 1
        if (to > Forge.MAX) return fail(tr("Sudah +10, tingkat tertinggi."))
        val stone = r.optString("stone").takeIf { it == Forge.RUBY || it == Forge.OPAL } ?: ""
        val n = if (stone.isEmpty() || to < Forge.STONE_FROM) 0 else r.optInt("n").coerceIn(0, Forge.MAX_STONES)
        if (to >= Forge.STONE_FROM && n == 0) return fail(tr("Mulai +8 butuh Batu Ruby atau Opal."))
        if (!repo.consume(if (n > 0) mapOf(stone to n) else emptyMap(), Forge.gold(i, to), Forge.points(i, to))) return fail(tr("Gold, Poin Tempa, atau batu belum cukup."))
        val win = Random.nextInt(100) < Forge.chance(to, stone, n)
        val lv = if (win) to else Forge.afterFail(to, stone)
        repo.setEnhance(i.id, Forge.code(lv, Forge.craft(c.codeOf(i.id))))
        out.put("result", JSONObject().put("win", win).put("id", i.id).put("plus", lv).put("from", to - 1))
        val name = tr(i.nameFor(c.charClass))
        return when {
            win -> ln("Berhasil! $name menjadi +$lv", "Success! $name is now +$lv")
            lv < to - 1 -> ln("Gagal. $name turun ke +$lv", "Failed. $name dropped to +$lv")
            else -> ln("Gagal. $name tetap +$lv", "Failed. $name stays at +$lv")
        }
    }

    private suspend fun melt(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
        val ids = r.optJSONArray("ids")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        val (n, pts) = repo.melt(ids)
        return if (n == 0) fail(tr("Tidak ada yang bisa dilebur.")) else ln("$n perlengkapan dilebur, +$pts Poin Tempa", "$n gear melted, +$pts Forge Points")
    }

    // ---------------------------------------------------------------- tempa

    private fun keyOf(i: ItemDef) = i.id.split("_")[1]

    private fun recipes(c: CharacterState, want: Int, out: JSONObject) {
        val tier = if (want in 1..GearTiers.all.size) want else GearTiers.forLevel(c.level).tier.coerceAtMost(c.work.craftLevel.coerceAtMost(9))
        out.put("tier", tier).put("skill", Crafting.skillFor(tier)).put("cost", Crafting.gold(tier)).put("lv", GearTiers.all.first { it.tier == tier }.level)
        val odds = Crafting.odds(tier, c.work.craftLevel)
        val sum = odds.values.sum()
        out.put("odds", JSONArray().also { a -> odds.forEach { (q, w) -> a.put(JSONObject().put("r", q.name).put("p", w * 100.0 / sum)) } })
        out.put("recipes", JSONArray().also { a ->
            ItemCatalog.tierItems(tier).filter { it.rarity == com.aincrad.launcher.domain.model.Rarity.COMMON }.sortedBy { !c.canUse(it) }.forEach { i ->
                a.put(EconomyDesk.describe(c, Kind.GEAR, i.id, 1).put("name", tr(i.name.substringAfterLast(" "))).put("key", keyOf(i)).put("need", needJson(Crafting.cost(keyOf(i), tier))))
            }
        })
        out.put("stones", JSONArray().also { a ->
            Crafting.stones.forEach { (id, v) -> a.put(EconomyDesk.describe(c, Kind.BAG, id, 1).put("key", id).put("need", needJson(v.first)).put("cost", v.second).put("skill", Crafting.STONE_SKILL)) }
        })
    }

    private suspend fun craft(repo: CharacterRepository, r: JSONObject, out: JSONObject, fail: (String) -> String): String {
        val c = repo.now()
        val tier = r.optInt("tier")
        val key = r.optString("key")
        if (tier !in 1..GearTiers.all.size || ItemCatalog.tierItems(tier).none { keyOf(it) == key }) return fail(tr("Item tidak dikenal."))
        if (c.work.craftLevel < Crafting.skillFor(tier)) return fail(ln("Butuh keahlian tempa level ${Crafting.skillFor(tier)}.", "Needs smithing level ${Crafting.skillFor(tier)}."))
        val made = ItemCatalog.tierItems(tier).first { keyOf(it) == key && it.rarity == Crafting.roll(tier, c.work.craftLevel, Random) }
        val grade = Crafting.rollGrade(c.work.craftLevel, Random)
        val old = c.codeOf(made.id)
        val twin = made.id in c.ownedItems
        if (!twin) EconomyDesk.refuse(c, Kind.GEAR, made.id)?.let { return fail(it) }
        if (!repo.consume(Crafting.cost(key, tier), Crafting.gold(tier))) return fail(tr("Bahan atau Gold belum cukup."))
        val name = EconomyDesk.madeText(Forge.code(0, grade)) + tr(made.nameFor(c.charClass))
        out.put("made", EconomyDesk.describe(c, Kind.GEAR, Forge.tag(made.id, Forge.code(0, grade)), 1))
        if (twin && grade > Forge.craft(old)) {
            // barang yang sama dengan mutu lebih baik menggantikan yang lama; tingkat enhance-nya tetap
            repo.setEnhance(made.id, Forge.code(Forge.lv(old), grade))
            repo.addWork(craft = Crafting.exp(tier))
            return ln("Ditempa: $name. Mutu barangmu yang lama naik.", "Forged: $name. Your old one is now of this quality.")
        }
        if (twin) {
            // barang yang sama tidak bisa dimiliki dua: langsung menjadi Poin Tempa
            val pts = Forge.melt(made, 0)
            repo.addWork(points = pts, craft = Crafting.exp(tier))
            return ln("$name sudah dimiliki, dilebur menjadi +$pts Poin Tempa", "You already own $name, melted into +$pts Forge Points")
        }
        repo.grant(made.id, force = true)
        repo.setEnhance(made.id, Forge.code(0, grade))
        repo.addWork(craft = Crafting.exp(tier))
        return ln("Ditempa: $name", "Forged: $name")
    }

    private suspend fun stone(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
        val c = repo.now()
        val id = r.optString("key")
        val (need, gold) = Crafting.stones[id] ?: return fail(tr("Item tidak dikenal."))
        val n = r.optInt("n", 1).coerceIn(1, 99)
        if (c.work.craftLevel < Crafting.STONE_SKILL) return fail(ln("Butuh keahlian tempa level ${Crafting.STONE_SKILL}.", "Needs smithing level ${Crafting.STONE_SKILL}."))
        EconomyDesk.refuse(c, Kind.BAG, id)?.let { return fail(it) }
        if (!repo.consume(need.mapValues { it.value * n }, gold * n)) return fail(tr("Bahan atau Gold belum cukup."))
        repo.changeBag(id, n)
        repo.addWork(craft = 20 * n)
        return ln("Dibuat: ", "Made: ") + EconomyDesk.label(Kind.BAG, id, n)
    }

    // ---------------------------------------------------------------- masak

    private suspend fun cook(repo: CharacterRepository, r: JSONObject, out: JSONObject, fail: (String) -> String): String {
        val c = repo.now()
        val rec = Cooking.get(r.optString("id")) ?: return fail(tr("Item tidak dikenal."))
        val n = r.optInt("n", 1).coerceIn(1, 99)
        if (c.work.cookLevel < rec.level) return fail(ln("Butuh keahlian masak level ${rec.level}.", "Needs cooking level ${rec.level}."))
        EconomyDesk.refuse(c, Kind.BAG, rec.id)?.let { return fail(it) }
        if (!repo.consume(rec.need.mapValues { it.value * n })) return fail(tr("Bahan belum cukup."))
        val extra = (1..n).count { Random.nextInt(100) < Cooking.extra(c.work.cookLevel) }
        repo.changeBag(rec.id, n + extra)
        repo.addWork(cook = rec.exp * n)
        out.put("made", EconomyDesk.describe(c, Kind.BAG, rec.id, n + extra))
        return ln("Matang: ", "Cooked: ") + EconomyDesk.label(Kind.BAG, rec.id, n + extra)
    }

    // ---------------------------------------------------------------- toko pribadi

    private fun kindOf(o: JSONObject) = if (o.optString("k") == "GEAR") Kind.GEAR else Kind.BAG

    private suspend fun stall(repo: CharacterRepository, c: CharacterState, out: JSONObject) {
        val s = repo.stall()
        out.put("name", s.optString("name")).put("earned", s.optLong("earned")).put("slots", Stall.SLOTS).put("log", s.optJSONArray("log") ?: JSONArray())
        out.put("items", JSONArray().also { a ->
            (s.optJSONArray("items")?.objects() ?: emptyList()).forEach { o ->
                val v = AuctionHouse.value(kindOf(o), o.getString("id"))
                a.put(EconomyDesk.describe(c, kindOf(o), o.getString("id"), o.optInt("n", 1)).put("price", o.optLong("p")).put("value", v).put("cap", AuctionHouse.ceiling(kindOf(o), o.getString("id"))).put("appeal", Stall.appeal(o.optLong("p"), v, AuctionHouse.ceiling(kindOf(o), o.getString("id")))))
            }
        })
        // harga pasar barang di tas, untuk saran harga
        out.put("cap", JSONObject().also { m ->
            c.ownedItems.filter { c.codeOf(it) > 0 }.forEach { m.put(it, AuctionHouse.ceiling(Kind.GEAR, EconomyDesk.held(c, Kind.GEAR, it))) }
        })
        out.put("val", JSONObject().also { m ->
            c.bag.keys.forEach { m.put(it, AuctionHouse.value(Kind.BAG, it)) }
            c.ownedItems.forEach { m.put(it, AuctionHouse.value(Kind.GEAR, EconomyDesk.held(c, Kind.GEAR, it))) }
        })
    }

    private suspend fun put(repo: CharacterRepository, r: JSONObject, fail: (String) -> String): String {
        val s = repo.stall()
        val items = s.optJSONArray("items") ?: JSONArray()
        val kind = kindOf(r)
        val id = r.optString("id")
        val n = if (kind == Kind.GEAR) 1 else r.optInt("n", 1).coerceIn(1, 999)
        val value = AuctionHouse.value(kind, EconomyDesk.held(repo.now(), kind, id))
        val p = r.optLong("p").coerceAtLeast(1L)
        if (value <= 0) return fail(tr("Barang ini tidak bisa dijual di toko pribadi."))
        val top = AuctionHouse.ceiling(kind, EconomyDesk.held(repo.now(), kind, id))
        if (p > top) return fail(ln("Harga paling tinggi $top Gold per buah.", "The highest price is $top Gold each."))
        if (items.length() >= Stall.SLOTS) return fail(tr("Etalase sudah penuh."))
        val got = EconomyDesk.remove(repo, kind, id, n) ?: return fail(EconomyDesk.missing())
        items.put(JSONObject().put("k", kind.name).put("id", got).put("n", n).put("p", p))
        repo.setStall(s.put("items", items))
        return ln("Dipajang: ", "On display: ") + EconomyDesk.label(kind, got, n)
    }

    private suspend fun take(repo: CharacterRepository, i: Int, fail: (String) -> String): String {
        val s = repo.stall()
        val items = s.optJSONArray("items") ?: JSONArray()
        val o = items.optJSONObject(i) ?: return fail(tr("Barang itu sudah terjual."))
        val kind = kindOf(o)
        val id = o.getString("id")
        EconomyDesk.refuse(repo.now(), kind, id)?.let { return fail(it) }
        items.remove(i)
        repo.setStall(s.put("items", items))
        EconomyDesk.give(repo, kind, id, o.optInt("n", 1))
        return ln("Kembali ke tas: ", "Back in the bag: ") + EconomyDesk.label(kind, id, o.optInt("n", 1))
    }

    /** Seorang pengunjung melihat-lihat; mungkin membeli satu jenis barang. */
    private suspend fun visit(repo: CharacterRepository, out: JSONObject): String {
        val t = System.currentTimeMillis()
        if (t - lastVisit in 0 until VISIT_GAP) return ""
        lastVisit = t
        val s = repo.stall()
        val items = s.optJSONArray("items") ?: return ""
        val who = AuctionHouse.trader(Random.nextInt())
        if (items.length() == 0) return ""
        val i = Random.nextInt(items.length())
        val o = items.getJSONObject(i)
        val kind = kindOf(o)
        val id = o.getString("id")
        val p = o.optLong("p")
        out.put("visitor", who).put("look", EconomyDesk.nameOf(kind, id))
        val a = Stall.appeal(p, AuctionHouse.value(kind, id), AuctionHouse.ceiling(kind, id))
        if (Random.nextInt(100) >= (if (kind == Kind.GEAR) a / 2 else a)) return ""
        val have = o.optInt("n", 1)
        val n = if (have <= 1) 1 else 1 + Random.nextInt(minOf(have, 20))
        if (n >= have) items.remove(i) else o.put("n", have - n)
        val log = s.optJSONArray("log") ?: JSONArray()
        log.put(JSONObject().put("who", who).put("what", EconomyDesk.label(kind, id, n)).put("g", p * n))
        while (log.length() > 20) log.remove(0)
        repo.setStall(s.put("items", items).put("log", log).put("earned", s.optLong("earned") + p * n))
        repo.addCol(p * n)
        out.put("sold", JSONObject().put("who", who).put("what", EconomyDesk.label(kind, id, n)).put("g", p * n))
        return ln("$who membeli ${EconomyDesk.label(kind, id, n)}, +${p * n} Gold", "$who bought ${EconomyDesk.label(kind, id, n)}, +${p * n} Gold")
    }
}
