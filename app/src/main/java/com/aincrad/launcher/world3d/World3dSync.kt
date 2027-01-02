package com.aincrad.launcher.world3d

import android.content.Context
import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.data.repository.ExpResult
import com.aincrad.launcher.data.repository.QuestUpdate
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.Bestiary
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.QuestType
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.ui.world.WorldArea
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * Menerapkan laporan dunia 3D (kill, barang, perlengkapan, skill, Gold, quest) ke karakter, satu per satu
 * dan berurutan. Dipakai launcher saat kembali tampil dan [World3dProvider] sebelum melayani NPC,
 * sehingga progres quest selalu sudah masuk ketika pemain melapor.
 */
object World3dSync {
    /** Satu kunci untuk semua perubahan karakter dari dunia 3D. */
    val mutex = Mutex()

    class Result(
        val kills: Int, val exp: Long, val gold: Long, val level: ExpResult?,
        val notices: List<String>, /** Tampilan baru dari editor 3D, diterapkan ViewModel. */ val look: JSONObject?,
    )

    suspend fun drain(context: Context, repo: CharacterRepository): Result = mutex.withLock { drainLocked(context, repo) }

    suspend fun drainLocked(context: Context, repo: CharacterRepository): Result {
        var kills = 0
        var exp = 0L
        var gold = 0L
        var level: ExpResult? = null
        var look: JSONObject? = null
        val notices = ArrayList<String>()
        for (k in World3dLink.consumeEvents(context, repo.currentSlot)) {
            runCatching {
                when {
                    k.optString("save").isNotBlank() -> repo.setSavePoint(k.getString("save"))
                    k.has("state") -> k.optString("state").takeIf { it.isNotBlank() }?.let { repo.setW3dState(it) }
                    k.has("look_set") -> look = k.optJSONObject("look_set")
                    k.has("mount") -> repo.setMount(k.optString("mount").ifBlank { null })
                    k.has("petGear") -> k.getJSONObject("petGear").let { repo.equipPetGear(it.optString("pet"), it.optString("gear"), it.optBoolean("on")) }
                    k.has("petSkill") -> k.getJSONObject("petSkill").let { repo.setPetSkill(it.optString("pet"), it.optInt("i", -1), it.optString("id")) }
                    k.has("pet") -> repo.setActivePet(k.optString("pet").ifBlank { null })
                    k.has("bag") -> k.getJSONObject("bag").let { repo.adjustBag(it.optString("id"), it.optInt("n", 0)) }
                    k.has("bagUp") -> repo.upgradeBag()
                    k.has("take") -> repo.grant(k.getString("take"), force = true)
                    k.has("trash") -> repo.discardEquipment(k.getJSONArray("trash").let { a -> List(a.length()) { a.getString(it) } })
                    k.has("sellGear") -> k.getJSONArray("sellGear").let { a -> for (i in 0 until a.length()) repo.sellEquipment(a.getString(i)) }
                    k.has("stat") -> k.getJSONObject("stat").let { o -> repo.allocateStats(StatType.entries.associateWith { o.optInt(it.name, 0) }) }
                    k.has("statReset") -> repo.resetStats()
                    k.has("equip") -> repo.equip(k.getString("equip"), EquipSlot.entries.firstOrNull { it.name == k.optString("at") })
                    k.has("unequip") -> EquipSlot.entries.firstOrNull { it.name == k.getString("unequip") }?.let { repo.unequip(it) }
                    k.has("hide") -> k.getJSONObject("hide").let { repo.setPartHidden(it.optString("slot"), it.optBoolean("on")) }
                    k.has("slot") -> k.getJSONObject("slot").let { sl ->
                        repo.setScrollSlot(sl.optInt("i", -1), sl.optString("id").ifBlank { null })
                    }
                    k.has("gold") -> k.optLong("gold").takeIf { it > 0 }?.let { repo.addCol(it) }
                    k.has("spend") -> k.optLong("spend").takeIf { it > 0 }?.let { repo.addCol(-it) }
                    k.has("levelLoss") -> repo.loseLevel()
                    k.has("expLoss") -> repo.loseExp(k.optLong("expLoss"))
                    k.has("hall") -> repo.recordHall(k.getJSONObject("hall"))
                    k.has("visit") -> k.getString("visit").takeIf { c -> WorldArea.entries.any { it.name == c && it.city } }?.let { repo.markCityVisited(it) }
                    k.has("gather") -> {
                        val node = k.getString("gather")
                        notices += ready(repo.reportQuestAction(QuestType.GATHER, node))
                    }
                    k.has("find") -> notices += ready(repo.reportQuestAction(QuestType.FIND, k.getString("find")))
                    k.has("mob") -> Bestiary.find(k.getString("mob"))?.let { base ->
                        val e = k.optLong("exp", base.exp)
                        val g = k.optLong("col", base.col)
                        repo.addCol(g)
                        val lv = repo.addExp((e * repo.character.first().blessingExpMul()).toLong())
                        if (lv.levelsGained > 0) level = ExpResult((level?.levelsGained ?: 0) + lv.levelsGained, lv.newLevel, (level?.points ?: 0) + lv.points)
                        ItemCatalog.get(k.optString("drop"))?.let { item ->
                            // dunia 3D hanya mengirim drop yang muat di tas; yang sudah dimiliki tidak bisa disimpan dua kali, jadi dijual
                            if (repo.grant(item.id, force = true) == CharacterRepository.Grant.OWNED) repo.addCol(item.sellPrice)
                        }
                        notices += ready(repo.reportQuestAction(QuestType.KILL, base.id))
                        repo.addPetExp((e / 2).toInt().coerceAtLeast(1))
                        kills++
                        exp += e
                        gold += g
                    }
                }
            }
        }
        return Result(kills, exp, gold, level, notices.distinct().takeLast(3), look)
    }

    private fun ready(u: List<QuestUpdate>): List<String> = u.filter { it.ready }.map { "Target \"${it.quest.title}\" tercapai! Lapor ke pemberi quest." }
}
