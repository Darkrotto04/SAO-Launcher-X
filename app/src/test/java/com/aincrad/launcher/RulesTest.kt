package com.aincrad.launcher

import com.aincrad.launcher.domain.model.*
import com.aincrad.launcher.world3d.HiddenTales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Aturan yang mudah rusak tanpa terlihat: harga barang olahan dan Hidden Class. */
class RulesTest {
    /** Barang olahan selalu di atas harga barang biasa, tetapi membeli lalu memperkuat tidak pernah mencetak Gold. */
    @Test fun pricesNeverPrintGold() {
        for (i in ItemCatalog.all.filter { !it.bound }) {
            val p = Forge.worth(i)
            for (lv in 1..Forge.MAX) {
                val cost = p + Forge.invest(i, lv)
                assertTrue("${i.id} +$lv", Forge.sell(i, lv) >= p && Forge.ceiling(i, lv) >= Forge.sell(i, lv) && Forge.ceiling(i, lv) <= cost)
            }
            for (q in 1..3) assertTrue(i.id, Forge.sell(i, Forge.code(0, q)) > p)
        }
        val s = ItemCatalog.get("g6_sword_legendary")!!
        println("HARGA toko ${s.price} biasa ${Forge.sell(s, 0)} " + listOf(1, 5, 7, 8, 9, 10).joinToString { "+$it=${Forge.sell(s, it)}" } + " tempa " + (1..3).joinToString { "${Forge.sell(s, Forge.code(0, it))}" } + " mahakarya+10 ${Forge.sell(s, Forge.code(10, 3))}")
        assertEquals(68, Forge.codeOf("x+68"))
        assertEquals(8, Forge.lv(68))
        assertEquals(3, Forge.craft(68))
    }

    @Test fun auctionGearStaysNearShopPrice() {
        for (d in 0..40) AuctionHouse.lots(1_767_300_000_000L + d * 7_200_000L, 75).filter { it.kind == AuctionHouse.Kind.GEAR }.forEach { l ->
            val p = ItemCatalog.get(l.item)!!.price
            if (p > 0) assertTrue("${l.item} ${l.cap} $p", l.cap >= p * 90 / 100)
        }
    }

    @Test fun hiddenClasses() {
        for (h in HiddenClass.entries) {
            val base = CharClass.entries.first { it !in h.pair }
            val weapon = ItemCatalog.get(h.weaponId(8))!!
            val armor = ItemCatalog.get(h.armorId(120))!!
            val c = CharacterState(level = 120, look = AvatarLook(charClass = base), hidden = h, equipped = mapOf(EquipSlot.WEAPON to weapon.id), ownedItems = listOf(weapon.id, armor.id))
            assertEquals(4, h.skills.size)
            assertEquals(3, h.quests.size)
            assertTrue(h.npc, SideQuests.givers.any { it.key == h.npc && it.city == h.city })
            assertTrue("${h.name} armor", c.canUse(armor))
            assertTrue("${h.name} weapon", c.canUse(weapon) && c.sigOn)
            assertTrue("${h.name} base weapon", c.canUse(ItemCatalog.get(ClassStarter.weapon(base))!!))
            assertTrue("${h.name} other", HiddenClass.entries.filter { it != h }.none { c.canUse(ItemCatalog.get(it.weaponId(8))!!) })
            assertEquals(4, h.skills.count { it.jobUsable(c) })
            assertEquals(listOf(1, 1, 1, 1), SkillTree.of(h).map { SkillTree.levelOf(c, it) })
            assertEquals(0L, Forge.sell(weapon, 10))
            val t = HiddenTales.of(h)
            assertTrue(t.talks.size == 3 && t.riddle.right in t.riddle.options.indices && t.oath.right in t.oath.options.indices)
            for (lv in listOf(30, 35, 75, 150, 200)) assertTrue(ItemCatalog.get(h.armorId(lv)) != null && ItemCatalog.get(h.weaponId(h.tierFor(lv)))!!.requiredLevel <= lv)
            println("HC ${h.label} atk ${weapon.attack} total ${c.attack} best ${c.bestLoadout()[EquipSlot.WEAPON]?.id}")
        }
    }
}
