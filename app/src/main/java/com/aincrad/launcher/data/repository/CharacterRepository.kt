package com.aincrad.launcher.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.ClassStarter
import com.aincrad.launcher.domain.model.jobLabel
import com.aincrad.launcher.domain.model.usableBy
import com.aincrad.launcher.domain.model.ClassRanks
import com.aincrad.launcher.domain.model.ScrollSkill
import com.aincrad.launcher.domain.model.HiddenClass
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.armorWeight
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.QuestBook
import com.aincrad.launcher.domain.model.TrackState
import com.aincrad.launcher.domain.model.SideQuests
import com.aincrad.launcher.domain.model.PetProgress
import com.aincrad.launcher.domain.model.Pets
import com.aincrad.launcher.domain.model.RedeemCodes
import com.aincrad.launcher.domain.model.RedeemKind
import com.aincrad.launcher.domain.model.QuestDef
import com.aincrad.launcher.domain.model.QuestType
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.EyeStyle
import com.aincrad.launcher.domain.model.Expression
import com.aincrad.launcher.domain.model.FaceShape
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.Hands
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.Mounts
import com.aincrad.launcher.domain.model.StatType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.characterStore: DataStore<Preferences> by preferencesDataStore(name = "sao_character")
private val Context.characterStore2: DataStore<Preferences> by preferencesDataStore(name = "sao_character_2")
private val Context.characterStore3: DataStore<Preferences> by preferencesDataStore(name = "sao_character_3")
private val Context.slotStore: DataStore<Preferences> by preferencesDataStore(name = "sao_slots")

/** Ringkasan slot karakter untuk layar login. */
data class SlotSummary(val slot: Int, val name: String, val level: Int, val look: AvatarLook, val gold: Long = 0, val className: String = "")

/** Hasil penambahan EXP: berapa level yang naik. */
data class ExpResult(val levelsGained: Int, val newLevel: Int, val points: Int = levelsGained * CharacterState.POINTS_PER_LEVEL)

/** Hasil progres quest. completed != null bila quest baru saja selesai. */
data class QuestUpdate(
    val quest: QuestDef,
    val progress: Int,
    val completed: Boolean,
    val exp: ExpResult? = null,
    /** Target tercapai, tinggal lapor ke NPC quest di kota. */
    val ready: Boolean = false,
)

data class DailyReward(val exp: Long, val col: Long, val levelsGained: Int, val newLevel: Int)

/**
 * Penyimpanan karakter RPG (level, EXP, Col, stat, equipment, item).
 * API publik ini juga yang nanti dipakai mini game:
 * [addExp], [addCol], [grantItem].
 */
class CharacterRepository(context: Context) {

    private val ctx = context.applicationContext
    private val stores: List<DataStore<Preferences>> = listOf(ctx.characterStore, ctx.characterStore2, ctx.characterStore3).map { RingStore(it) }

    /**
     * Setiap perubahan karakter lewat sini, sehingga barang baru dari sumber mana pun (drop, toko, quest, lelang)
     * langsung mendapat tempat: tas biasa atau Space Ring, sesuai pilihan pemain dan sisa ruang.
     */
    private inner class RingStore(private val inner: DataStore<Preferences>) : DataStore<Preferences> {
        override val data: Flow<Preferences> get() = inner.data
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            inner.updateData { old -> settle(old, transform(old)) }
    }

    private fun settle(old: Preferences, now: Preferences): Preferences {
        val tier = now[KEY_RING] ?: 0
        if (tier <= 0 || (old[KEY_OWNED] == now[KEY_OWNED] && old[KEY_BAG] == now[KEY_BAG])) return now
        fun ids(p: Preferences) = decodeOwned(p).toSet() + decodeBag(p).filter { it.value > 0 }.keys
        val all = ids(now)
        val had = ids(old)
        val inRing = ringSet(now).filter { it in all }.toMutableSet()
        val worn = decodeEquipped(now).values.toSet()
        var bagFree = com.aincrad.launcher.domain.model.BagRules.cap(now[KEY_BAG_UP] ?: 0) - all.count { it in had && it !in inRing && it !in worn }
        var ringFree = com.aincrad.launcher.domain.model.SpaceRings.cap(tier, now[KEY_BAG_UP] ?: 0) - inRing.count { it !in worn }
        for (id in all - had - inRing) {
            if (ringFree > 0 && (now[KEY_STORE_RING] == true || bagFree <= 0)) { inRing += id; ringFree-- } else bagFree--
        }
        return now.toMutablePreferences().also { it[KEY_RING_IN] = inRing.joinToString(",") }
    }

    private fun ringSet(p: Preferences): Set<String> = p[KEY_RING_IN]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    /** Pakai Space Ring [goodId] dari tas; cincin lama kembali ke tas. null = berhasil, selain itu pesan gagal. */
    suspend fun wearRing(goodId: String): String? {
        val def = com.aincrad.launcher.domain.model.SpaceRings.byGood(goodId) ?: return "Item tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val c = decode(prefs)
            val bag = decodeBag(prefs).toMutableMap()
            val old = com.aincrad.launcher.domain.model.SpaceRings.get(c.ringTier)
            val need = BagItems.get(goodId)?.minLevel ?: com.aincrad.launcher.domain.model.SpaceRings.MIN_LEVEL
            when {
                (bag[goodId] ?: 0) <= 0 -> error = "Item ini belum dimiliki."
                c.level < need -> error = "Level belum cukup untuk Space Ring ini."
                c.ringUsed > com.aincrad.launcher.domain.model.SpaceRings.cap(def.tier, c.bagUp) -> error = "Isi Space Ring sekarang tidak muat di cincin itu."
                else -> {
                    val left = (bag[goodId] ?: 0) - 1
                    if (left <= 0) bag.remove(goodId) else bag[goodId] = left
                    old?.let { bag[it.goodId] = (bag[it.goodId] ?: 0) + 1 }
                    prefs[KEY_BAG] = encodeBag(bag)
                    prefs[KEY_RING] = def.tier
                }
            }
        }
        return error
    }

    /** Lepas Space Ring; hanya bisa bila kosong. */
    suspend fun takeOffRing(): String? {
        var error: String? = null
        store.edit { prefs ->
            val c = decode(prefs)
            val def = com.aincrad.launcher.domain.model.SpaceRings.get(c.ringTier)
            when {
                def == null -> error = "Belum memakai Space Ring."
                c.ringUsed > 0 -> error = "Kosongkan Space Ring dulu."
                (c.bag[def.goodId] ?: 0) <= 0 && c.bagUsed >= c.bagCapacity -> error = BAG_FULL
                else -> {
                    val bag = decodeBag(prefs).toMutableMap()
                    bag[def.goodId] = (bag[def.goodId] ?: 0) + 1
                    prefs[KEY_BAG] = encodeBag(bag)
                    prefs[KEY_RING] = 0
                    prefs[KEY_RING_IN] = ""
                    prefs[KEY_STORE_RING] = false
                }
            }
        }
        return error
    }

    /** Pindahkan barang antara tas dan Space Ring. */
    suspend fun moveToRing(ids: Collection<String>, ring: Boolean): String? {
        var error: String? = null
        store.edit { prefs ->
            val c = decode(prefs)
            if (c.ringTier <= 0) { error = "Belum memakai Space Ring."; return@edit }
            val set = ringSet(prefs).toMutableSet()
            var free = if (ring) c.ringCapacity - c.ringUsed else c.bagCapacity - c.bagUsed
            val worn = c.equipped.values.toSet()
            for (id in ids.distinct()) {
                if (id in worn || (id in set) == ring || (id !in c.ownedItems && (c.bag[id] ?: 0) <= 0)) continue
                if (free <= 0) { error = if (ring) "Space Ring penuh." else BAG_FULL; break }
                if (ring) set += id else set -= id
                free--
            }
            prefs[KEY_RING_IN] = set.joinToString(",")
        }
        return error
    }

    /** Tempat simpan utama untuk barang baru: Space Ring atau tas biasa. */
    suspend fun setStoreInRing(on: Boolean) {
        store.edit { it[KEY_STORE_RING] = on && (it[KEY_RING] ?: 0) > 0 }
    }

    /** Naikkan satu simpul pohon skill. @return alasan bila tidak bisa. */
    suspend fun raiseSkill(id: String): com.aincrad.launcher.domain.model.SkillTree.Block {
        var r = com.aincrad.launcher.domain.model.SkillTree.Block.RANK
        store.edit { prefs ->
            val c = decode(prefs)
            val n = com.aincrad.launcher.domain.model.SkillTree.node(id, c) ?: return@edit
            r = com.aincrad.launcher.domain.model.SkillTree.block(c, n)
            if (r == com.aincrad.launcher.domain.model.SkillTree.Block.NONE)
                prefs[KEY_TREE] = com.aincrad.launcher.domain.model.SkillTree.encode(c.skillTree + (n.id to com.aincrad.launcher.domain.model.SkillTree.levelOf(c, n) + 1))
        }
        return r
    }

    /** Kembalikan semua poin mahir (berbayar Gold). */
    suspend fun resetSkills(): Boolean {
        var ok = false
        store.edit { prefs ->
            val cost = com.aincrad.launcher.domain.model.SkillTree.resetCost(prefs[KEY_LEVEL] ?: 1)
            val gold = prefs[KEY_COL] ?: 0L
            if (gold >= cost && !prefs[KEY_TREE].isNullOrBlank()) {
                prefs[KEY_COL] = gold - cost
                prefs[KEY_TREE] = ""
                ok = true
            }
        }
        return ok
    }
    private val slotKey = intPreferencesKey("active_slot")

    /** Slot aktif dibaca sebelum repositori dipakai: bila proses baru hidup, slot 0 tidak boleh terpakai sesaat. */
    private val activeSlot = MutableStateFlow(
        runCatching { kotlinx.coroutines.runBlocking(Dispatchers.IO) { ctx.slotStore.data.first()[slotKey] } }.getOrNull()?.coerceIn(0, SLOT_COUNT - 1) ?: 0,
    )

    /** DataStore milik slot karakter yang sedang aktif. */
    private val store: DataStore<Preferences> get() = stores[activeSlot.value]

    @OptIn(ExperimentalCoroutinesApi::class)
    val character: Flow<CharacterState> = activeSlot.flatMapLatest { slot ->
        stores[slot].data
            .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .map { decode(it) }
    }

    val currentSlot: Int get() = activeSlot.value
    val slotFlow: kotlinx.coroutines.flow.StateFlow<Int> get() = activeSlot

    /** Karakter di slot lain tanpa memilihnya; null = slot kosong. */
    suspend fun characterIn(slot: Int): CharacterState? {
        val p = runCatching { stores[slot].data.first() }.getOrNull() ?: return null
        return if (p[KEY_CREATED] == true) decode(p) else null
    }

    /** Pilih slot karakter (akun) yang dimainkan. */
    suspend fun selectSlot(slot: Int) {
        activeSlot.value = slot.coerceIn(0, SLOT_COUNT - 1)
        ctx.slotStore.edit { it[slotKey] = activeSlot.value }
    }

    /** Isi tiap slot; null = slot kosong. */
    suspend fun slotSummaries(): List<SlotSummary?> = stores.mapIndexed { i, st ->
        val p = runCatching { st.data.first() }.getOrNull() ?: return@mapIndexed null
        if (p[KEY_CREATED] != true) null
        else decode(p).let { c -> SlotSummary(i, p[KEY_NAME].orEmpty(), c.level, c.look, c.col, c.className) }
    }

    /** Hapus karakter di slot (tidak bisa dibatalkan). */
    suspend fun deleteSlot(slot: Int) {
        stores[slot].edit { it.clear() }
    }

    suspend fun renameSlot(slot: Int, name: String) {
        stores[slot.coerceIn(0, SLOT_COUNT - 1)].edit { it[KEY_NAME] = name.trim().take(16) }
    }

    suspend fun setName(name: String) {
        store.edit { it[KEY_NAME] = name.trim().take(16) }
    }

    suspend fun addExp(amount: Long): ExpResult {
        var result = ExpResult(0, 1)
        store.edit { prefs -> result = applyExp(prefs, amount) }
        return result
    }

    /** Penalti mati: EXP level ini berkurang, tidak pernah sampai turun level. */
    suspend fun loseExp(amount: Long) {
        store.edit { it[KEY_EXP] = ((it[KEY_EXP] ?: 0L) - amount.coerceAtLeast(0L)).coerceAtLeast(0L) }
    }

    /** Mati di event dunia: turun satu level (paling rendah LV 10), EXP kembali ke setengah. Poin stat yang sudah didapat tetap. */
    suspend fun loseLevel() {
        store.edit { prefs ->
            val lv = prefs[KEY_LEVEL] ?: 1
            if (lv <= 10) { prefs[KEY_EXP] = 0L; return@edit }
            prefs[KEY_PEAK] = maxOf(prefs[KEY_PEAK] ?: 0, lv)
            prefs[KEY_LEVEL] = lv - 1
            prefs[KEY_EXP] = CharacterState.expForLevel(lv - 1) / 2
        }
    }

    suspend fun addCol(amount: Long) {
        store.edit { it[KEY_COL] = ((it[KEY_COL] ?: 0L) + amount).coerceAtLeast(0L) }
    }

    /** Masih ada slot kosong di tas? */
    private fun bagRoom(prefs: Preferences): Boolean {
        val c = decode(prefs)
        return c.bagUsed < c.bagCapacity || c.ringUsed < c.ringCapacity
    }

    /** Perluas tas satu tingkat. @return pesan error, atau null bila berhasil. */
    suspend fun upgradeBag(): String? {
        var error: String? = null
        store.edit { prefs ->
            val up = prefs[KEY_BAG_UP] ?: 0
            val cost = com.aincrad.launcher.domain.model.BagRules.cost(up)
            val bal = prefs[KEY_COL] ?: 0L
            when {
                cost <= 0L -> error = "Kapasitas tas sudah maksimal."
                bal < cost -> error = "Gold tidak cukup."
                else -> {
                    prefs[KEY_COL] = bal - cost
                    prefs[KEY_BAG_UP] = up + 1
                }
            }
        }
        return error
    }

    /** Buang perlengkapan (tidak bisa dikembalikan). Yang sedang dipakai diabaikan. */
    suspend fun discardEquipment(ids: Collection<String>) {
        store.edit { prefs ->
            val gone = ids.filter { HiddenClass.ofItem(it) == null }.toSet() - decodeEquipped(prefs).values.toSet()
            prefs[KEY_ENHANCE] = com.aincrad.launcher.domain.model.Forge.encode(enhanceOf(prefs) - gone)
            prefs[KEY_OWNED] = decodeOwned(prefs).filter { it !in gone }.joinToString(",")
        }
    }

    /**
     * Masukkan perlengkapan ke tas. [force] = tetap masuk walau penuh (dunia 3D sudah memeriksa ruangnya sendiri).
     * Bila tas penuh, item menunggu di daftar "loot" dunia 3D sampai pemain memilih ambil atau abaikan.
     */
    suspend fun grant(itemId: String, force: Boolean = false): Grant {
        if (ItemCatalog.get(itemId) == null) return Grant.OWNED
        var r = Grant.OWNED
        store.edit { prefs ->
            val owned = decodeOwned(prefs)
            if (itemId in owned) return@edit
            if (force || bagRoom(prefs)) {
                prefs[KEY_OWNED] = (owned + itemId).joinToString(",")
                r = Grant.ADDED
            } else {
                addLoot(prefs, itemId, "GEAR")
                r = Grant.FULL
            }
        }
        return r
    }

    /** @return true bila item masuk tas. */
    suspend fun grantItem(itemId: String): Boolean = grant(itemId) == Grant.ADDED

    enum class Grant { ADDED, OWNED, FULL }

    private fun addLoot(prefs: androidx.datastore.preferences.core.MutablePreferences, id: String, kind: String) {
        val st = runCatching { org.json.JSONObject(prefs[KEY_W3D] ?: "{}") }.getOrDefault(org.json.JSONObject())
        val loot = st.optJSONObject("loot") ?: org.json.JSONObject()
        val n = if (kind == "GEAR") 1 else (loot.optJSONObject(id)?.optInt("n") ?: 0) + 1
        st.put("loot", loot.put(id, org.json.JSONObject().put("k", kind).put("n", n)))
        prefs[KEY_W3D] = st.toString()
    }

    suspend fun allocateStat(stat: StatType): Boolean {
        var ok = false
        store.edit { prefs ->
            val points = prefs[KEY_POINTS] ?: 0
            if (points > 0) {
                prefs[KEY_POINTS] = points - 1
                prefs[statKey(stat)] = (prefs[statKey(stat)] ?: BASE_STAT) + 1
                ok = true
            }
        }
        return ok
    }

    /** Bagi beberapa poin sekaligus. Permintaan yang melebihi sisa poin diabaikan. */
    suspend fun allocateStats(add: Map<StatType, Int>): Boolean {
        val want = add.filterValues { it > 0 }
        val total = want.values.sum()
        var ok = false
        store.edit { prefs ->
            val points = prefs[KEY_POINTS] ?: 0
            if (total in 1..points) {
                prefs[KEY_POINTS] = points - total
                want.forEach { (st, n) -> prefs[statKey(st)] = (prefs[statKey(st)] ?: BASE_STAT) + n }
                ok = true
            }
        }
        return ok
    }

    /** Kembalikan semua poin yang sudah dibagi; biayanya [CharacterState.resetCost] Gold. */
    suspend fun resetStats(): Boolean {
        var ok = false
        store.edit { prefs ->
            val used = StatType.entries.sumOf { ((prefs[statKey(it)] ?: BASE_STAT) - BASE_STAT).coerceAtLeast(0) }
            val cost = CharacterState.resetCost(prefs[KEY_LEVEL] ?: 1)
            val gold = prefs[KEY_COL] ?: 0L
            if (used > 0 && gold >= cost) {
                prefs[KEY_COL] = gold - cost
                prefs[KEY_POINTS] = (prefs[KEY_POINTS] ?: 0) + used
                StatType.entries.forEach { prefs[statKey(it)] = minOf(prefs[statKey(it)] ?: BASE_STAT, BASE_STAT) }
                ok = true
            }
        }
        return ok
    }

    /** @return pesan error, atau null bila berhasil. */
    suspend fun equip(itemId: String, at: EquipSlot? = null): String? {
        val item = ItemCatalog.get(itemId) ?: return "Item tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val level = prefs[KEY_LEVEL] ?: 1
            when {
                itemId !in decodeOwned(prefs) -> error = "Item ini belum dimiliki."
                level < item.requiredLevel -> error = "Butuh LV ${item.requiredLevel} untuk memakai ${item.name}."
                !item.usableBy(gearClassesOf(prefs), branchOf(prefs), hiddenOf(prefs)) -> error = "${item.name} tidak bisa dipakai job ini. Khusus: ${item.jobLabel()}."
                else -> {
                    val equipped = decodeEquipped(prefs).toMutableMap()
                    val classes = gearClassesOf(prefs)
                    val slot = when {
                        at == EquipSlot.SHIELD && item.slot == EquipSlot.WEAPON -> at
                        // cincin: tempat yang diminta, atau tempat kedua bila yang pertama sudah terisi
                        item.slot == EquipSlot.RING -> if (at == EquipSlot.RING2 || (at == null && equipped[EquipSlot.RING] != null && equipped[EquipSlot.RING2] == null)) EquipSlot.RING2 else EquipSlot.RING
                        else -> item.slot
                    }
                    if (slot == EquipSlot.RING && equipped[EquipSlot.RING2] == itemId) equipped.remove(EquipSlot.RING2)
                    if (slot == EquipSlot.RING2 && equipped[EquipSlot.RING] == itemId) equipped.remove(EquipSlot.RING)
                    if (slot == EquipSlot.SHIELD) {
                        error = when (Hands.left(item, ItemCatalog.get(equipped[EquipSlot.WEAPON] ?: ""), classes)) {
                            Hands.Block.TWO_HANDED -> "Pedang besar dipegang dua tangan. Ganti dulu dengan senjata satu tangan."
                            Hands.Block.NOT_SWORDSMAN -> "Pedang ganda khusus Swordsman."
                            Hands.Block.NEED_SWORD -> "Pedang ganda butuh pedang satu tangan di tangan kanan."
                            Hands.Block.SAME -> "Pedang ini sudah dipegang tangan kanan."
                            Hands.Block.NONE -> null
                        }
                        if (error != null) return@edit
                    }
                    if (slot == EquipSlot.WEAPON && equipped[EquipSlot.SHIELD] == itemId) equipped.remove(EquipSlot.SHIELD)
                    equipped[slot] = itemId
                    prefs[KEY_EQUIPPED] = encodeEquipped(Hands.fix(equipped, classes))
                }
            }
        }
        return error
    }

    suspend fun unequip(slot: EquipSlot) {
        store.edit { prefs ->
            val equipped = decodeEquipped(prefs).toMutableMap()
            equipped.remove(slot)
            prefs[KEY_EQUIPPED] = encodeEquipped(equipped)
        }
    }

    // ---------------- Ekonomi: Gold, Diamond, Shop ----------------

    suspend fun addDiamond(amount: Long) {
        store.edit { it[KEY_DIAMOND] = ((it[KEY_DIAMOND] ?: 0L) + amount).coerceAtLeast(0L) }
    }

    /** Beli equipment. @return pesan error, atau null bila berhasil. */
    suspend fun buyEquipment(itemId: String, withDiamond: Boolean): String? {
        val item = ItemCatalog.get(itemId) ?: return "Item tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val owned = decodeOwned(prefs)
            if (itemId in owned) {
                error = "Kamu sudah memiliki ${item.name}."
                return@edit
            }
            if (!bagRoom(prefs)) {
                error = BAG_FULL
                return@edit
            }
            if (withDiamond) {
                val bal = prefs[KEY_DIAMOND] ?: 0L
                if (item.diamondPrice <= 0 || bal < item.diamondPrice) {
                    error = "Diamond tidak cukup."
                    return@edit
                }
                prefs[KEY_DIAMOND] = bal - item.diamondPrice
            } else {
                val bal = prefs[KEY_COL] ?: 0L
                if (item.price <= 0 || bal < item.price) {
                    error = "Gold tidak cukup."
                    return@edit
                }
                prefs[KEY_COL] = bal - item.price
            }
            prefs[KEY_OWNED] = (owned + itemId).joinToString(",")
        }
        return error
    }

    /** Jual equipment yang tidak sedang dipakai. @return Gold yang didapat, atau null bila gagal. */
    suspend fun sellEquipment(itemId: String): Long? {
        val item = ItemCatalog.get(itemId) ?: return null
        var gained: Long? = null
        store.edit { prefs ->
            val owned = decodeOwned(prefs)
            if (itemId !in owned || itemId in decodeEquipped(prefs).values || HiddenClass.ofItem(itemId) != null) return@edit
            val lv = enhanceOf(prefs)
            val price = com.aincrad.launcher.domain.model.Forge.sell(item, lv[itemId] ?: 0)
            prefs[KEY_OWNED] = (owned - itemId).joinToString(",")
            prefs[KEY_ENHANCE] = com.aincrad.launcher.domain.model.Forge.encode(lv - itemId)
            prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + price
            gained = price
        }
        return gained
    }

    /** Beli potion. @return pesan error, atau null bila berhasil. */
    suspend fun buyGood(goodId: String, qty: Int): String? {
        val good = BagItems.get(goodId) ?: return "Item tidak dikenal."
        if (good.buyPrice <= 0 || qty <= 0) return "Item ini tidak dijual."
        val cost = good.buyPrice * qty
        var error: String? = null
        store.edit { prefs ->
            val bal = prefs[KEY_COL] ?: 0L
            if (bal < cost) {
                error = "Gold tidak cukup."
                return@edit
            }
            val bag = decodeBag(prefs).toMutableMap()
            if ((bag[goodId] ?: 0) <= 0 && !bagRoom(prefs)) {
                error = BAG_FULL
                return@edit
            }
            prefs[KEY_COL] = bal - cost
            bag[goodId] = (bag[goodId] ?: 0) + qty
            prefs[KEY_BAG] = encodeBag(bag)
        }
        return error
    }

    /** Jual material/potion. @return Gold yang didapat, atau null bila stok kurang. */
    suspend fun sellGood(goodId: String, qty: Int): Long? {
        val good = BagItems.get(goodId) ?: return null
        var gained: Long? = null
        store.edit { prefs ->
            val bag = decodeBag(prefs).toMutableMap()
            val have = bag[goodId] ?: 0
            if (qty <= 0 || have < qty) return@edit
            if (have == qty) bag.remove(goodId) else bag[goodId] = have - qty
            prefs[KEY_BAG] = encodeBag(bag)
            val total = good.sellPrice * qty
            prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + total
            gained = total
        }
        return gained
    }

    /** Tukar Diamond ke Gold (1 Diamond = 1.000 Gold). */
    suspend fun exchangeDiamond(diamonds: Long): Boolean {
        var ok = false
        store.edit { prefs ->
            val bal = prefs[KEY_DIAMOND] ?: 0L
            if (diamonds <= 0 || bal < diamonds) return@edit
            prefs[KEY_DIAMOND] = bal - diamonds
            prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + diamonds * DIAMOND_TO_GOLD
            ok = true
        }
        return ok
    }

    /** Klaim kode kupon. @return pesan hasil untuk ditampilkan. */
    suspend fun redeem(code: String, kind: RedeemKind): String {
        val match = RedeemCodes.find(code, kind) ?: return "Kode ${kind.label} tidak valid."
        var message = ""
        store.edit { prefs ->
            val claimed = prefs[KEY_REDEEMED]?.split(",")?.toSet().orEmpty()
            val tag = "${kind.name}:${match.sha256.take(16)}"
            if (tag in claimed) {
                message = "Kode ini sudah pernah diklaim."
                return@edit
            }
            when (kind) {
                RedeemKind.DIAMOND -> prefs[KEY_DIAMOND] = (prefs[KEY_DIAMOND] ?: 0L) + match.amount
                RedeemKind.GOLD -> prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + match.amount
            }
            prefs[KEY_REDEEMED] = (claimed + tag).joinToString(",")
            message = "Berhasil! +${"%,d".format(match.amount)} ${kind.label}."
        }
        return message
    }

    // ---------------- Tas ----------------

    /** Tambah/kurangi isi tas. @return jumlah baru, atau -1 bila stok tidak cukup. */
    suspend fun changeBag(itemId: String, delta: Int): Int {
        var result = -1
        store.edit { prefs ->
            val bag = decodeBag(prefs).toMutableMap()
            val next = (bag[itemId] ?: 0) + delta
            if (delta > 0 && (bag[itemId] ?: 0) <= 0 && !bagRoom(prefs)) {
                repeat(delta) { addLoot(prefs, itemId, "BAG") } // tas penuh: menunggu keputusan pemain
                return@edit
            }
            if (next >= 0) {
                if (next == 0) bag.remove(itemId) else bag[itemId] = next
                prefs[KEY_BAG] = encodeBag(bag)
                result = next
            }
        }
        return result
    }

    // ---------------- Quest ----------------

    /**
     * Catat aksi pemain (bunuh monster / gather). Bila cocok dengan quest aktif,
     * progres naik; saat target tercapai hadiah diberikan dan quest berikutnya aktif.
     */
    private fun decodeSide(prefs: Preferences): Map<String, Int> =
        prefs[KEY_SIDE]?.split(";")?.mapNotNull { e ->
            val parts = e.split(":")
            if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: 0) else null
        }?.toMap() ?: emptyMap()

    private fun encodeSide(map: Map<String, Int>) = map.entries.joinToString(";") { "${it.key}:${it.value}" }

    /**
     * Kemajuan quest utama Floor 4-6 ("selesai.progres" per lantai). Simpanan lama memakai satu nomor urut
     * dengan Tambora sebelum Daha; nomor itu diterjemahkan agar kemajuan dan Fragment tidak hilang.
     */
    private fun decodeTracks(prefs: Preferences): Map<Int, TrackState> {
        prefs[KEY_TRACKS]?.split(",")?.mapNotNull { e -> e.split(".").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } }
            ?.takeIf { it.size == 3 }?.let { l -> return l.mapIndexed { i, (d, p) -> (i + 4) to TrackState(d, p) }.toMap() }
        val line = prefs[KEY_QUEST_INDEX] ?: 0
        val now = prefs[KEY_QUEST_PROGRESS] ?: 0
        return when {
            line < 20 -> emptyMap()
            line < 26 -> mapOf(4 to TrackState(line - 20, now))
            line < 32 -> mapOf(4 to TrackState(6), 6 to TrackState(line - 26, now))
            else -> mapOf(4 to TrackState(6), 6 to TrackState(6), 5 to TrackState((line - 32).coerceAtMost(6), now))
        }
    }

    private fun encodeTracks(t: Map<Int, TrackState>) = listOf(4, 5, 6).joinToString(",") { f -> (t[f] ?: TrackState()).let { "${it.done}.${it.progress}" } }

    private fun mainCount(prefs: Preferences): Int {
        val line = prefs[KEY_QUEST_INDEX] ?: 0
        return if (line < QuestBook.LINE) 1 else QuestBook.openTracks(line, decodeTracks(prefs), line >= OLD_F6).size
    }

    /** Progres quest utama & semua quest sampingan yang cocok. */
    suspend fun reportQuestAction(type: QuestType, targetId: String): List<QuestUpdate> {
        val updates = ArrayList<QuestUpdate>()
        store.edit { prefs ->
            val line = prefs[KEY_QUEST_INDEX] ?: 0
            if (line < QuestBook.LINE) QuestBook.get(line)?.let { quest ->
                val current = prefs[KEY_QUEST_PROGRESS] ?: 0
                if (quest.type == type && quest.targetId == targetId && current < quest.count) {
                    val progress = current + 1
                    prefs[KEY_QUEST_PROGRESS] = progress
                    updates += QuestUpdate(quest, progress, completed = false, ready = progress >= quest.count)
                }
            } else {
                val tracks = decodeTracks(prefs).toMutableMap()
                QuestBook.openTracks(line, tracks, line >= OLD_F6).forEach { f ->
                    val t = tracks[f] ?: TrackState()
                    val quest = QuestBook.track(f).getOrNull(t.done) ?: return@forEach
                    if (quest.type != type || quest.targetId != targetId || t.progress >= quest.count) return@forEach
                    tracks[f] = t.copy(progress = t.progress + 1)
                    prefs[KEY_TRACKS] = encodeTracks(tracks)
                    updates += QuestUpdate(quest, t.progress + 1, completed = false, ready = t.progress + 1 >= quest.count)
                }
            }
            val side = decodeSide(prefs).toMutableMap()
            var changed = false
            side.forEach { (id, p) ->
                val q = SideQuests.get(id) ?: return@forEach
                if (q.type == type && q.targetId == targetId && p < q.count) {
                    side[id] = p + 1
                    changed = true
                    updates += QuestUpdate(q, p + 1, completed = false, ready = p + 1 >= q.count)
                }
            }
            if (changed) prefs[KEY_SIDE] = encodeSide(side)
        }
        return updates
    }

    // ---------------- Pet ----------------

    private fun decodePets(prefs: Preferences): Map<String, PetProgress> {
        val raw = prefs[KEY_PETS] ?: return mapOf("pixie" to PetProgress())
        return raw.split(";").mapNotNull { e ->
            val p = e.split(":")
            if (p.size == 4) p[0] to PetProgress(p[1].toIntOrNull() ?: 1, p[2].toIntOrNull() ?: 0, p[3].toIntOrNull() ?: 1) else null
        }.toMap().ifEmpty { mapOf("pixie" to PetProgress()) }
    }

    private fun encodePets(m: Map<String, PetProgress>) = m.entries.joinToString(";") { (id, p) -> "$id:${p.level}:${p.exp}:${p.stage}" }

    suspend fun buyPet(id: String): String? {
        val def = Pets.get(id) ?: return "Pet tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val pets = decodePets(prefs).toMutableMap()
            val gold = prefs[KEY_COL] ?: 0L
            val dia = prefs[KEY_DIAMOND] ?: 0L
            when {
                id in pets -> error = "Kamu sudah punya ${def.name}."
                (prefs[KEY_LEVEL] ?: 1) < def.requiredLevel -> error = "Butuh LV ${def.requiredLevel}."
                def.diamondPrice > 0 && dia < def.diamondPrice -> error = "Diamond tidak cukup."
                def.diamondPrice == 0L && gold < def.price -> error = "Gold tidak cukup."
                else -> {
                    if (def.diamondPrice > 0) prefs[KEY_DIAMOND] = dia - def.diamondPrice else prefs[KEY_COL] = gold - def.price
                    pets[id] = PetProgress()
                    prefs[KEY_PETS] = encodePets(pets)
                    prefs[KEY_ACTIVE_PET] = id
                }
            }
        }
        return error
    }

    private fun decodePetEquip(prefs: Preferences): Map<String, List<String>> =
        prefs[KEY_PET_EQUIP].orEmpty().split(";").mapNotNull { e ->
            val (pid, gs) = e.split(":", limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            pid to gs.split(",").filter { it.isNotBlank() }
        }.toMap()

    private fun encodePetEquip(m: Map<String, List<String>>) = m.entries.filter { it.value.isNotEmpty() }.joinToString(";") { "${it.key}:${it.value.joinToString(",")}" }

    /** Sembunyikan / tampilkan tampilan satu slot perlengkapan (status tetap berlaku). */
    suspend fun setGearHidden(slot: EquipSlot, hidden: Boolean) = setPartHidden(slot.name, hidden)

    /** Sama untuk bagian zirah 3D: nama EquipSlot atau salah satu [HIDE_PARTS]. */
    suspend fun setPartHidden(part: String, hidden: Boolean) {
        if (part !in HIDE_PARTS && EquipSlot.entries.none { it.name == part }) return
        store.edit { prefs ->
            val cur = prefs[KEY_HIDE_GEAR]?.split(",")?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
            if (hidden) cur += part else cur -= part
            prefs[KEY_HIDE_GEAR] = cur.joinToString(",")
        }
    }

    /** Simpan status dunia 3D (JSON dari Godot) untuk karakter ini. */
    suspend fun setW3dState(json: String) {
        store.edit { prefs -> prefs[KEY_W3D] = json.take(64_000) }
    }

    /** Tambah/kurangi barang tas dari dunia 3D (mis. peti penyimpanan penginapan). */
    suspend fun adjustBag(id: String, delta: Int) {
        if (delta == 0 || BagItems.get(id) == null) return
        store.edit { prefs ->
            val bag = decodeBag(prefs).toMutableMap()
            val n = (bag[id] ?: 0) + delta
            if (n <= 0) bag.remove(id) else bag[id] = n
            prefs[KEY_BAG] = encodeBag(bag)
        }
    }

    /** Simpan save point terakhir (nama WorldArea). */
    suspend fun setSavePoint(name: String) {
        store.edit { prefs -> prefs[KEY_SAVE_POINT] = name }
    }

    /** Sewa anggota party NPC di Kedai Medang. null = berhasil, selain itu pesan gagal. */
    private fun decodeLongMap(raw: String?): Map<String, Long> = raw?.split(",")?.mapNotNull {
        val kv = it.split(":"); if (kv.size == 2) kv[1].toLongOrNull()?.let { v -> kv[0] to v } else null
    }?.toMap() ?: emptyMap()

    private fun encodeLongMap(m: Map<String, Long>): String = m.entries.joinToString(",") { "${it.key}:${it.value}" }

    private fun decodeGear(raw: String?): Map<String, List<Int>> = raw?.split(",")?.mapNotNull {
        val kv = it.split(":"); if (kv.size == 2) kv[0] to kv[1].split(".").map { n -> n.toIntOrNull() ?: 0 }.let { l -> List(3) { i -> l.getOrElse(i) { 0 } } } else null
    }?.toMap() ?: emptyMap()

    private fun encodeGear(m: Map<String, List<Int>>): String = m.entries.joinToString(",") { "${it.key}:${it.value.joinToString(".")}" }

    private fun compList(prefs: Preferences) = prefs[KEY_COMPANIONS]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
    private fun ownedSet(prefs: Preferences) = prefs[KEY_COMP_OWNED]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    /** Party lama (sebelum ada kontrak) dapat kontrak sewa 24 jam sekali. */
    /** Karakter LV 101+ dari sebelum aturan 2×: tambahkan stat point yang kurang (sekali). */
    suspend fun migrateDoubleGrowth() {
        store.edit { prefs ->
            if (prefs[KEY_GROWTH2] == true) return@edit
            val lv = prefs[KEY_LEVEL] ?: 1
            if (lv > CharacterState.DOUBLE_GROWTH_LEVEL) {
                val extra = CharacterState.POINTS_PER_LEVEL * (lv - CharacterState.DOUBLE_GROWTH_LEVEL)
                prefs[KEY_POINTS] = (prefs[KEY_POINTS] ?: 0) + extra
            }
            prefs[KEY_GROWTH2] = true
        }
    }

    suspend fun migrateLegacyCompanions(now: Long) {
        store.edit { prefs ->
            val until = decodeLongMap(prefs[KEY_COMP_UNTIL]).toMutableMap()
            val owned = ownedSet(prefs)
            var changed = false
            compList(prefs).forEach { id -> if (id !in owned && id !in until) { until[id] = now + 24 * 3_600_000L; changed = true } }
            if (changed) prefs[KEY_COMP_UNTIL] = encodeLongMap(until)
        }
    }

    /** Sewa (atau perpanjang) anggota party selama [hours] jam. null = berhasil. */
    suspend fun hireCompanion(id: String, hours: Int, now: Long): String? {
        val C = com.aincrad.launcher.domain.model.Companions
        val def = C.get(id) ?: return "Petualang tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val until = decodeLongMap(prefs[KEY_COMP_UNTIL]).toMutableMap()
            val owned = ownedSet(prefs)
            // anggota yang kontraknya habis tidak dihitung
            val list = compList(prefs).filter { it in owned || (until[it] ?: Long.MAX_VALUE) > now }
            val level = prefs[KEY_LEVEL] ?: 1
            val fee = C.rentFee(level, hours)
            val bal = prefs[KEY_COL] ?: 0L
            when {
                id in owned -> error = "${def.name} sudah menjadi pengawal tetapmu."
                id !in list && list.size >= C.MAX -> error = "Party penuh (maks ${C.MAX} NPC). Berhentikan satu dulu."
                level < C.MIN_LEVEL -> error = "Butuh LV ${C.MIN_LEVEL} untuk merekrut."
                bal < fee -> error = "Gold tidak cukup (butuh ${formatAmount(fee)})."
                else -> {
                    prefs[KEY_COL] = bal - fee
                    until[id] = maxOf(now, until[id] ?: 0L) + hours * 3_600_000L
                    prefs[KEY_COMP_UNTIL] = encodeLongMap(until)
                    prefs[KEY_COMPANIONS] = (if (id in list) list else list + id).joinToString(",")
                }
            }
        }
        return error
    }

    /** Beli kontrak seumur hidup: pengawal tetap yang tidak pernah habis. null = berhasil. */
    suspend fun buyCompanion(id: String, now: Long): String? {
        val C = com.aincrad.launcher.domain.model.Companions
        val def = C.get(id) ?: return "Petualang tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val until = decodeLongMap(prefs[KEY_COMP_UNTIL]).toMutableMap()
            val owned = ownedSet(prefs)
            val list = compList(prefs).filter { it in owned || (until[it] ?: Long.MAX_VALUE) > now }
            val level = prefs[KEY_LEVEL] ?: 1
            val price = C.buyPrice(level)
            val bal = prefs[KEY_COL] ?: 0L
            when {
                id in owned -> error = "${def.name} sudah menjadi pengawal tetapmu."
                level < C.MIN_LEVEL -> error = "Butuh LV ${C.MIN_LEVEL} untuk merekrut."
                bal < price -> error = "Gold tidak cukup (butuh ${formatAmount(price)})."
                else -> {
                    prefs[KEY_COL] = bal - price
                    prefs[KEY_COMP_OWNED] = (owned + id).joinToString(",")
                    until.remove(id); prefs[KEY_COMP_UNTIL] = encodeLongMap(until)
                    if (id !in list && list.size < C.MAX) prefs[KEY_COMPANIONS] = (list + id).joinToString(",")
                    else prefs[KEY_COMPANIONS] = list.joinToString(",")
                }
            }
        }
        return error
    }

    /** Panggil pengawal tetap ke party (gratis). null = berhasil. */
    suspend fun recallCompanion(id: String, now: Long): String? {
        val C = com.aincrad.launcher.domain.model.Companions
        var error: String? = null
        store.edit { prefs ->
            val until = decodeLongMap(prefs[KEY_COMP_UNTIL])
            val owned = ownedSet(prefs)
            val list = compList(prefs).filter { it in owned || (until[it] ?: Long.MAX_VALUE) > now }
            when {
                id !in owned -> error = "Hanya pengawal tetap yang bisa dipanggil gratis."
                id in list -> Unit
                list.size >= C.MAX -> error = "Party penuh (maks ${C.MAX} NPC)."
                else -> prefs[KEY_COMPANIONS] = (list + id).joinToString(",")
            }
        }
        return error
    }

    /** Keluarkan anggota dari party. Pengawal tetap tetap milikmu; sisa waktu sewa hangus. */
    suspend fun dismissCompanion(id: String) {
        store.edit { prefs ->
            prefs[KEY_COMPANIONS] = (compList(prefs) - id).joinToString(",")
            val until = decodeLongMap(prefs[KEY_COMP_UNTIL]).toMutableMap()
            if (until.remove(id) != null) prefs[KEY_COMP_UNTIL] = encodeLongMap(until)
        }
    }

    /** Naikkan perlengkapan anggota party (slot 0 senjata, 1 zirah, 2 jimat). null = berhasil. */
    suspend fun upgradeCompanionGear(id: String, slot: Int, now: Long): String? {
        val C = com.aincrad.launcher.domain.model.Companions
        var error: String? = null
        store.edit { prefs ->
            val until = decodeLongMap(prefs[KEY_COMP_UNTIL])
            val owned = ownedSet(prefs)
            val active = id in owned || (id in compList(prefs) && (until[id] ?: Long.MAX_VALUE) > now)
            val gear = decodeGear(prefs[KEY_COMP_GEAR]).toMutableMap()
            val g = (gear[id] ?: listOf(0, 0, 0)).toMutableList()
            val lv = g.getOrElse(slot) { 0 }
            val cost = C.gearCost(lv)
            val bal = prefs[KEY_COL] ?: 0L
            when {
                !active -> error = "Sewa atau beli dulu untuk melengkapinya."
                slot !in 0..2 -> error = "Slot tidak valid."
                lv >= C.MAX_GEAR -> error = "${C.GEAR_SLOTS[slot]} sudah maksimal."
                bal < cost -> error = "Gold tidak cukup (butuh ${formatAmount(cost)})."
                else -> {
                    prefs[KEY_COL] = bal - cost
                    g[slot] = lv + 1
                    gear[id] = g
                    prefs[KEY_COMP_GEAR] = encodeGear(gear)
                }
            }
        }
        return error
    }

    // ---------------- Hall of Fame labirin (tingkat akun) ----------------

    private val hallFile get() = java.io.File(ctx.filesDir, "hall_of_fame.json")

    /** {area: {"first": {n, lv, d, t, at}, "<kesulitan>": [{n, lv, t, at}, ... urut tercepat]}} */
    fun hall(): org.json.JSONObject = runCatching { org.json.JSONObject(hallFile.readText()) }.getOrDefault(org.json.JSONObject())

    /** Catat penaklukan labirin. [run]: {a, d, t (detik), n, lv, at}. */
    @Synchronized
    fun recordHall(run: org.json.JSONObject) {
        val area = run.optString("a")
        val diff = run.optString("d")
        if (area.isBlank() || diff.isBlank() || run.optDouble("t", 0.0) <= 0.0) return
        val all = hall()
        val h = all.optJSONObject(area) ?: org.json.JSONObject()
        if (!h.has("first")) h.put("first", run)
        val old = h.optJSONArray(diff) ?: org.json.JSONArray()
        val list = (List(old.length()) { old.getJSONObject(it) } + run).sortedBy { it.optDouble("t") }.take(10)
        h.put(diff, org.json.JSONArray(list))
        all.put(area, h)
        val tmp = java.io.File(hallFile.path + ".tmp")
        tmp.writeText(all.toString())
        tmp.renameTo(hallFile)
    }

    // ---------------- Gudang & Balai Lelang (tingkat akun) ----------------

    /** Data akun (JSON) yang dipakai bersama semua slot karakter. [key]: "store" (gudang) atau "auction". */
    suspend fun account(key: String): org.json.JSONObject =
        runCatching { org.json.JSONObject(ctx.slotStore.data.first()[stringPreferencesKey("acct_$key")] ?: "{}") }.getOrDefault(org.json.JSONObject())

    suspend fun setAccount(key: String, data: org.json.JSONObject) {
        ctx.slotStore.edit { it[stringPreferencesKey("acct_$key")] = data.toString() }
    }

    /** Bayar [amount] Gold. false = Gold kurang, tidak ada yang berubah. */
    suspend fun pay(amount: Long): Boolean {
        var ok = false
        store.edit { prefs ->
            val bal = prefs[KEY_COL] ?: 0L
            if (amount >= 0L && bal >= amount) { prefs[KEY_COL] = bal - amount; ok = true }
        }
        return ok
    }

    /** Keluarkan [n] barang tumpukan dari tas. */
    suspend fun takeGood(id: String, n: Int): Boolean = n > 0 && changeBag(id, -n) >= 0

    /** Keluarkan perlengkapan dari tas; yang sedang dipakai tidak bisa. @return id beserta tingkat enhance-nya ("id+8"), atau null. */
    suspend fun takeGear(id: String): String? {
        var out: String? = null
        store.edit { prefs ->
            val owned = decodeOwned(prefs)
            if (id in owned && id !in decodeEquipped(prefs).values && HiddenClass.ofItem(id) == null) {
                val lv = enhanceOf(prefs)
                prefs[KEY_OWNED] = (owned - id).joinToString(",")
                prefs[KEY_ENHANCE] = com.aincrad.launcher.domain.model.Forge.encode(lv - id)
                out = com.aincrad.launcher.domain.model.Forge.tag(id, lv[id] ?: 0)
            }
        }
        return out
    }

    /** Masukkan perlengkapan dari gudang, lelang, atau toko; tingkat enhance pada [tagged] ikut kembali. */
    suspend fun giveGear(tagged: String) {
        val id = com.aincrad.launcher.domain.model.Forge.baseOf(tagged)
        if (grant(id, force = true) == Grant.ADDED) setEnhance(id, com.aincrad.launcher.domain.model.Forge.codeOf(tagged))
    }

    // ---------------- Bengkel: enhance, lebur, tempa, masak, toko pribadi ----------------

    private fun enhanceOf(p: Preferences) = com.aincrad.launcher.domain.model.Forge.decode(p[KEY_ENHANCE])
    private fun workOf(p: Preferences) = com.aincrad.launcher.domain.model.WorkState(p[KEY_FORGE_PTS] ?: 0L, p[KEY_CRAFT_EXP] ?: 0, p[KEY_COOK_EXP] ?: 0)

    suspend fun setEnhance(id: String, level: Int) {
        store.edit { it[KEY_ENHANCE] = com.aincrad.launcher.domain.model.Forge.encode(enhanceOf(it) + (id to level)) }
    }

    suspend fun addWork(points: Long = 0, craft: Int = 0, cook: Int = 0) {
        store.edit {
            if (points != 0L) it[KEY_FORGE_PTS] = ((it[KEY_FORGE_PTS] ?: 0L) + points).coerceAtLeast(0L)
            if (craft != 0) it[KEY_CRAFT_EXP] = (it[KEY_CRAFT_EXP] ?: 0) + craft
            if (cook != 0) it[KEY_COOK_EXP] = (it[KEY_COOK_EXP] ?: 0) + cook
        }
    }

    /** Lebur perlengkapan yang tidak dipakai. @return jumlah barang dan Poin Tempa yang didapat. */
    suspend fun melt(ids: Collection<String>): Pair<Int, Long> {
        var n = 0
        var sum = 0L
        store.edit { prefs ->
            val owned = decodeOwned(prefs)
            val worn = decodeEquipped(prefs).values.toSet()
            val lv = enhanceOf(prefs)
            val gone = ids.toSet().filter { id ->
                val i = ItemCatalog.get(id)
                i != null && id in owned && id !in worn && com.aincrad.launcher.domain.model.Forge.melt(i, lv[id] ?: 0) > 0
            }
            gone.forEach { sum += com.aincrad.launcher.domain.model.Forge.melt(ItemCatalog.get(it)!!, lv[it] ?: 0) }
            n = gone.size
            prefs[KEY_OWNED] = owned.filter { it !in gone }.joinToString(",")
            prefs[KEY_ENHANCE] = com.aincrad.launcher.domain.model.Forge.encode(lv - gone.toSet())
            prefs[KEY_FORGE_PTS] = (prefs[KEY_FORGE_PTS] ?: 0L) + sum
        }
        return n to sum
    }

    /** Ambil semua bahan dan Gold sekaligus, atau tidak sama sekali. */
    suspend fun consume(goods: Map<String, Int>, gold: Long = 0, points: Long = 0): Boolean {
        var ok = false
        store.edit { prefs ->
            val bag = decodeBag(prefs).toMutableMap()
            val bal = prefs[KEY_COL] ?: 0L
            val pts = prefs[KEY_FORGE_PTS] ?: 0L
            if (bal < gold || pts < points || goods.any { (id, n) -> (bag[id] ?: 0) < n }) return@edit
            goods.forEach { (id, n) -> val left = (bag[id] ?: 0) - n; if (left <= 0) bag.remove(id) else bag[id] = left }
            prefs[KEY_BAG] = encodeBag(bag)
            prefs[KEY_COL] = bal - gold
            prefs[KEY_FORGE_PTS] = pts - points
            ok = true
        }
        return ok
    }

    /** Isi toko pribadi karakter ini: {"items": [{k, id, n, p}], "earned", "name"}. */
    suspend fun stall(): org.json.JSONObject = runCatching { org.json.JSONObject(store.data.first()[KEY_STALL] ?: "{}") }.getOrDefault(org.json.JSONObject())

    suspend fun setStall(data: org.json.JSONObject) { store.edit { it[KEY_STALL] = data.toString() } }

    // ---------------- Layanan Wilwatikta ----------------

    /** Gold di Brankas Akun (bersama untuk semua slot karakter). */
    val bankGold: Flow<Long> = ctx.slotStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[KEY_BANK_GOLD] ?: 0L }

    /** Setor Gold karakter aktif ke Brankas Akun. null = berhasil. */
    suspend fun bankDeposit(amount: Long): String? {
        if (amount <= 0L) return "Jumlah tidak valid."
        var ok = false
        store.edit { prefs ->
            val bal = prefs[KEY_COL] ?: 0L
            if (bal >= amount) { prefs[KEY_COL] = bal - amount; ok = true }
        }
        if (!ok) return "Gold di tas tidak cukup."
        ctx.slotStore.edit { it[KEY_BANK_GOLD] = (it[KEY_BANK_GOLD] ?: 0L) + amount }
        return null
    }

    /** Tarik Gold dari Brankas Akun ke karakter aktif. null = berhasil. */
    suspend fun bankWithdraw(amount: Long): String? {
        if (amount <= 0L) return "Jumlah tidak valid."
        var ok = false
        ctx.slotStore.edit { prefs ->
            val bank = prefs[KEY_BANK_GOLD] ?: 0L
            if (bank >= amount) { prefs[KEY_BANK_GOLD] = bank - amount; ok = true }
        }
        if (!ok) return "Saldo brankas tidak cukup."
        store.edit { it[KEY_COL] = (it[KEY_COL] ?: 0L) + amount }
        return null
    }

    /** Berkat Kerajaan: gratis sekali per hari, aktif 2 jam. null = berhasil. */
    suspend fun claimRoyalBlessing(now: Long, day: Long): String? {
        var error: String? = null
        store.edit { prefs ->
            if ((prefs[KEY_ROYAL_DAY] ?: -1L) == day) error = "Berkat Kerajaan sudah diambil hari ini. Kembali besok."
            else { prefs[KEY_ROYAL_DAY] = day; prefs[KEY_ROYAL_UNTIL] = now + 2 * 3_600_000L }
        }
        return error
    }

    /** Berkat Kuil Cahaya: bayar Gold, aktif 1 jam (memperpanjang bila masih aktif). null = berhasil. */
    suspend fun buyTempleBlessing(now: Long, cost: Long): String? {
        var error: String? = null
        store.edit { prefs ->
            val bal = prefs[KEY_COL] ?: 0L
            if (bal < cost) error = "Gold tidak cukup (butuh ${formatAmount(cost)})."
            else {
                prefs[KEY_COL] = bal - cost
                val base = maxOf(now, prefs[KEY_TEMPLE_UNTIL] ?: 0L)
                prefs[KEY_TEMPLE_UNTIL] = (base + 3_600_000L).coerceAtMost(now + 3 * 3_600_000L)
            }
        }
        return error
    }

    /** Surat harian Kurir Pip: Gold + potion sekali per hari. Hasil = Gold yang didapat, null bila sudah diambil. */
    suspend fun claimDailyMail(day: Long): Long? {
        var gold: Long? = null
        store.edit { prefs ->
            if ((prefs[KEY_MAIL_DAY] ?: -1L) == day) return@edit
            val level = prefs[KEY_LEVEL] ?: 1
            val g = 2_000L + level * 60L
            prefs[KEY_MAIL_DAY] = day
            prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + g
            val bag = decodeBag(prefs).toMutableMap()
            bag[BagItems.HP_POTION] = (bag[BagItems.HP_POTION] ?: 0) + 5
            bag[BagItems.MP_POTION] = (bag[BagItems.MP_POTION] ?: 0) + 3
            prefs[KEY_BAG] = encodeBag(bag)
            gold = g
        }
        return gold
    }

    /** Tandai kota sudah dikunjungi (membuka teleport & kota berikutnya). */
    suspend fun markCityVisited(name: String) {
        store.edit { prefs ->
            val set = prefs[KEY_VISITED]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            if (name !in set) prefs[KEY_VISITED] = (set + name).joinToString(",")
        }
    }

    suspend fun buyPetGear(id: String): String? {
        val g = com.aincrad.launcher.domain.model.PetGears.get(id) ?: return "Item tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val owned = prefs[KEY_PET_GEAR]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            val gold = prefs[KEY_COL] ?: 0L
            when {
                id in owned -> error = "Sudah punya ${g.name}."
                (prefs[KEY_LEVEL] ?: 1) < g.requiredLevel -> error = "Butuh LV ${g.requiredLevel}."
                gold < g.price -> error = "Gold tidak cukup."
                else -> { prefs[KEY_COL] = gold - g.price; prefs[KEY_PET_GEAR] = (owned + id).joinToString(",") }
            }
        }
        return error
    }

    /** Pasang gear ke pet (ganti gear di slot yang sama; gear hanya bisa dipakai 1 pet). gearId null = lepas semua slot itu. */
    suspend fun equipPetGear(petId: String, gearId: String, equip: Boolean) {
        val g = com.aincrad.launcher.domain.model.PetGears.get(gearId) ?: return
        store.edit { prefs ->
            val owned = prefs[KEY_PET_GEAR]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            if (gearId !in owned) return@edit
            val m = decodePetEquip(prefs).mapValues { it.value.toMutableList() }.toMutableMap()
            m.values.forEach { it.remove(gearId) }
            if (equip) {
                val list = m.getOrPut(petId) { mutableListOf() }
                list.removeAll { com.aincrad.launcher.domain.model.PetGears.get(it)?.slot == g.slot }
                list += gearId
            }
            prefs[KEY_PET_EQUIP] = encodePetEquip(m)
        }
    }

    /** Pasang skill pet di slot [slot] (kosong = lepas). Skill yang sama di slot lain ditukar. */
    suspend fun setPetSkill(petId: String, slot: Int, skillId: String) {
        val def = Pets.get(petId) ?: return
        if (slot !in 0 until com.aincrad.launcher.domain.model.PetSkills.SLOTS) return
        store.edit { prefs ->
            val p = decodePets(prefs)[petId] ?: return@edit
            val all = decodePetSkills(prefs).toMutableMap()
            val cur = com.aincrad.launcher.domain.model.PetSkills.equipped(def.kind, p.level, all[petId]).toMutableList()
            if (skillId.isNotBlank()) {
                val sk = com.aincrad.launcher.domain.model.PetSkills.get(skillId) ?: return@edit
                if (sk.kindOf != def.kind || sk.level > p.level) return@edit
                val old = cur.indexOf(skillId)
                if (old >= 0) cur[old] = cur[slot]
            }
            cur[slot] = skillId
            all[petId] = cur
            prefs[KEY_PET_SKILLS] = all.entries.joinToString(";") { "${it.key}:${it.value.joinToString(",")}" }
        }
    }

    private fun decodePetSkills(prefs: Preferences): Map<String, List<String>> =
        prefs[KEY_PET_SKILLS].orEmpty().split(";").mapNotNull { e ->
            val (pid, ss) = e.split(":", limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            pid to ss.split(",")
        }.toMap()

    suspend fun setActivePet(id: String?) {
        store.edit { prefs -> if (id == null) prefs.remove(KEY_ACTIVE_PET) else if (id in decodePets(prefs)) prefs[KEY_ACTIVE_PET] = id }
    }

    suspend fun evolvePet(id: String): String? {
        val def = Pets.get(id) ?: return "Pet tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val pets = decodePets(prefs).toMutableMap()
            val p = pets[id] ?: run { error = "Pet belum dimiliki."; return@edit }
            val req = Pets.evolveReq[p.stage + 1]
            val cost = req?.let { (it.second * def.quality.power).toLong() } ?: 0L
            val gold = prefs[KEY_COL] ?: 0L
            when {
                req == null -> error = "${Pets.nameOf(def, p)} sudah di tahap evolusi tertinggi."
                p.level < req.first -> error = "Pet butuh LV ${req.first} untuk berevolusi."
                gold < cost -> error = "Butuh ${formatAmount(cost)} Gold."
                else -> {
                    prefs[KEY_COL] = gold - cost
                    pets[id] = p.copy(stage = p.stage + 1)
                    prefs[KEY_PETS] = encodePets(pets)
                }
            }
        }
        return error
    }

    /** EXP untuk pet aktif. @return level baru bila naik level. */
    suspend fun addPetExp(amount: Int): Int? {
        var up: Int? = null
        store.edit { prefs ->
            val id = prefs[KEY_ACTIVE_PET] ?: "pixie"
            val pets = decodePets(prefs).toMutableMap()
            var p = pets[id] ?: return@edit
            var exp = p.exp + amount
            var lv = p.level
            while (lv < Pets.MAX_LEVEL && exp >= Pets.expToNext(lv)) { exp -= Pets.expToNext(lv); lv++; up = lv }
            p = p.copy(level = lv, exp = exp)
            pets[id] = p
            prefs[KEY_PETS] = encodePets(pets)
        }
        return up
    }

    /** Ambil quest sampingan. null = sukses. */
    suspend fun acceptSide(id: String): String? {
        val q = SideQuests.get(id) ?: return "Quest tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val side = decodeSide(prefs).toMutableMap()
            val done = prefs[KEY_SIDE_DONE]?.split(",") ?: emptyList()
            val mainActive = mainCount(prefs)
            when {
                id in side -> error = "Quest ini sudah berjalan."
                id in done -> error = "Quest ini sudah selesai."
                (prefs[KEY_LEVEL] ?: 1) < q.minLevel -> error = "Butuh LV ${q.minLevel}."
                q.requires != null && q.requires !in done -> error = "Selesaikan quest sebelumnya dulu."
                q.needsFloor > 3 && (decodeTracks(prefs)[q.needsFloor]?.done ?: 0) < QuestBook.track(q.needsFloor).size -> error = "Selesaikan quest utama Floor ${q.needsFloor} dulu."
                side.size + mainActive >= SideQuests.MAX_ACTIVE -> error = "Maksimal ${SideQuests.MAX_ACTIVE} quest berjalan."
                else -> {
                    side[id] = 0
                    prefs[KEY_SIDE] = encodeSide(side)
                }
            }
        }
        return error
    }

    suspend fun abandonSide(id: String) {
        store.edit { prefs ->
            val side = decodeSide(prefs).toMutableMap()
            side.remove(id)
            prefs[KEY_SIDE] = encodeSide(side)
        }
    }

    /** Lapor quest sampingan yang sudah memenuhi target. */
    suspend fun claimSide(id: String): QuestUpdate? {
        var update: QuestUpdate? = null
        store.edit { prefs ->
            val side = decodeSide(prefs).toMutableMap()
            val q = SideQuests.get(id) ?: return@edit
            val p = side[id] ?: return@edit
            if (p < q.count) return@edit
            side.remove(id)
            prefs[KEY_SIDE] = encodeSide(side)
            val done = (prefs[KEY_SIDE_DONE]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()) + id
            prefs[KEY_SIDE_DONE] = done.joinToString(",")
            prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + q.rewardCol
            if (q.rewardBag.isNotEmpty()) {
                val bag = decodeBag(prefs).toMutableMap()
                q.rewardBag.forEach { (bid, n) -> bag[bid] = (bag[bid] ?: 0) + n }
                prefs[KEY_BAG] = encodeBag(bag)
            }
            update = QuestUpdate(q, q.count, completed = true, exp = applyExp(prefs, q.rewardExp))
        }
        return update
    }

    /** Lapor ke NPC quest: berikan hadiah bila target tercapai, lalu aktifkan quest berikutnya. */
    suspend fun claimQuest(id: String? = null): QuestUpdate? {
        var update: QuestUpdate? = null
        store.edit { prefs ->
            val index = prefs[KEY_QUEST_INDEX] ?: 0
            val quest: com.aincrad.launcher.domain.model.QuestDef
            if (index < QuestBook.LINE) {
                quest = QuestBook.get(index) ?: return@edit
                if ((prefs[KEY_QUEST_PROGRESS] ?: 0) < quest.count) return@edit
                prefs[KEY_QUEST_INDEX] = index + 1
                prefs[KEY_QUEST_PROGRESS] = 0
            } else {
                val tracks = decodeTracks(prefs).toMutableMap()
                val f = QuestBook.openTracks(index, tracks, index >= OLD_F6).firstOrNull { f ->
                    val t = tracks[f] ?: TrackState()
                    QuestBook.track(f).getOrNull(t.done)?.let { t.progress >= it.count && (id == null || it.id == id) } == true
                } ?: return@edit
                val t = tracks.getValue(f)
                quest = QuestBook.track(f)[t.done]
                tracks[f] = TrackState(t.done + 1)
                prefs[KEY_TRACKS] = encodeTracks(tracks)
            }
            prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + quest.rewardCol
            if (quest.rewardBag.isNotEmpty()) {
                val bag = decodeBag(prefs).toMutableMap()
                quest.rewardBag.forEach { (id, n) -> bag[id] = (bag[id] ?: 0) + n }
                prefs[KEY_BAG] = encodeBag(bag)
            }
            quest.rewardItemId?.let { item ->
                val owned = decodeOwned(prefs)
                if (item !in owned) prefs[KEY_OWNED] = (owned + item).joinToString(",")
            }
            val exp = applyExp(prefs, quest.rewardExp)
            update = QuestUpdate(quest, quest.count, completed = true, exp = exp)
        }
        return update
    }

    // ---------------- Tunggangan ----------------

    /** Beli tunggangan. @return pesan error, atau null bila berhasil. */
    /** Beli & pelajari gulungan skill. null = sukses. */
    suspend fun buyScroll(id: String): String? {
        val skill = ScrollSkill.get(id) ?: return "Gulungan tidak dikenal."
        if (skill.secret) return "Gulungan ini tidak dijual."
        var error: String? = null
        store.edit { prefs ->
            val learned = prefs[KEY_SCROLLS]?.split(",")?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
            val gold = prefs[KEY_COL] ?: 0L
            when {
                skill.name in learned -> error = "Kamu sudah mempelajari ${skill.label}."
                (prefs[KEY_LEVEL] ?: 1) < skill.level -> error = "Butuh LV ${skill.level}."
                !skill.scrollFor(decode(prefs)) -> error = "Gulungan ini khusus ${skill.path?.who}."
                (prefs[KEY_DIAMOND] ?: 0L) < skill.diamond -> error = "Diamond tidak cukup (butuh ${formatAmount(skill.diamond)})."
                gold < skill.price -> error = "Gold tidak cukup (butuh ${formatAmount(skill.price)})."
                else -> {
                    prefs[KEY_COL] = gold - skill.price
                    if (skill.diamond > 0) prefs[KEY_DIAMOND] = (prefs[KEY_DIAMOND] ?: 0L) - skill.diamond
                    learned += skill.name
                    prefs[KEY_SCROLLS] = learned.joinToString(",")
                    // langsung terpasang di slot kosong pertama; slot lain tidak diubah
                    val s = slotsOf(prefs)
                    s.indexOf("").takeIf { it >= 0 }?.let { s[it] = skill.name }
                    prefs[KEY_SECOND] = s.joinToString(",")
                }
            }
        }
        return error
    }

    /** Pasang gulungan ke slot kosong pertama (atau slot 1 bila penuh). */
    suspend fun setSecondSkill(id: String) {
        store.edit { prefs ->
            if (prefs[KEY_SCROLLS]?.split(",")?.contains(id) != true) return@edit
            val s = slotsOf(prefs)
            if (id in s) return@edit
            val i = s.indexOfFirst { it.isEmpty() }.let { if (it < 0) 0 else it }
            s[i] = id
            prefs[KEY_SECOND] = s.joinToString(",")
        }
    }

    private fun slotsOf(prefs: Preferences): MutableList<String> {
        val raw = prefs[KEY_SECOND].orEmpty().split(",")
        return MutableList(CharacterState.SKILL_SLOTS) { raw.getOrNull(it).orEmpty() }
    }

    /** Pasang (id) atau lepas (null) skill di slot 0..23 (kelompok × 4 + slot); bila sudah di slot lain, ditukar. */
    suspend fun setScrollSlot(slot: Int, id: String?) {
        if (slot !in 0 until CharacterState.SKILL_SLOTS) return
        store.edit { prefs ->
            val s = slotsOf(prefs)
            if (id == null) { s[slot] = "" } else {
                val job = com.aincrad.launcher.domain.model.ScrollSkill.get(id)?.isJob == true
                if (!job && prefs[KEY_SCROLLS]?.split(",")?.contains(id) != true) return@edit
                val other = s.indexOf(id)
                if (other >= 0 && other != slot) s[other] = s[slot]
                s[slot] = id
            }
            prefs[KEY_SECOND] = s.joinToString(",")
        }
    }

    /** Hidden Class yang tersimpan. Save lama "Black Knight" otomatis menjadi Abyssal Sovereign. */
    private fun hiddenOf(prefs: Preferences): HiddenClass? =
        HiddenClass.get(prefs[KEY_HIDDEN]) ?: HiddenClass.ABYSSAL.takeIf { (prefs[KEY_SECRET] ?: 0) >= OLD_AWAKENED }

    /** Kembalikan semua poin atribut, lalu bagi menurut bobot [plan]. */
    private fun freePoints(prefs: MutablePreferences, plan: Map<StatType, Int>) {
        val used = StatType.entries.sumOf { ((prefs[statKey(it)] ?: BASE_STAT) - BASE_STAT).coerceAtLeast(0) }
        val all = (prefs[KEY_POINTS] ?: 0) + used
        StatType.entries.forEach { prefs[statKey(it)] = minOf(prefs[statKey(it)] ?: BASE_STAT, BASE_STAT) }
        val sum = plan.values.sum()
        var left = all
        plan.forEach { (st, w) -> (all * w / sum).let { n -> prefs[statKey(st)] = (prefs[statKey(st)] ?: BASE_STAT) + n; left -= n } }
        prefs[KEY_POINTS] = left
    }

    /** Senjata khas dan zirah yang cocok masuk tas lalu langsung dipakai; skillnya menempati kelompok skill pertama. */
    private fun dressHidden(prefs: MutablePreferences, h: HiddenClass) {
        val level = prefs[KEY_LEVEL] ?: 1
        val owned = decodeOwned(prefs).filter { HiddenClass.ofItem(it) == null }
        val weapon = h.weaponId(h.tierFor(level))
        val worn = decodeEquipped(prefs).toMutableMap()
        val fits = { i: ItemDef -> i.slot == EquipSlot.ARMOR && i.requiredLevel <= level && i.armorWeight() in h.armor }
        val armor = worn[EquipSlot.ARMOR]?.takeIf { id -> ItemCatalog.get(id)?.let(fits) == true }
            ?: owned.mapNotNull { ItemCatalog.get(it) }.filter(fits).maxByOrNull { it.defense }?.id ?: h.armorId(level)
        prefs[KEY_OWNED] = (owned + weapon + armor).distinct().joinToString(",")
        worn[EquipSlot.WEAPON] = weapon
        ItemCatalog.get(armor)?.takeIf { it.requiredLevel <= level }?.let { worn[EquipSlot.ARMOR] = armor }
        prefs[KEY_EQUIPPED] = encodeEquipped(Hands.fix(worn, listOf(classOf(prefs))))
        // kelompok skill pertama pindah ke kelompok kosong, supaya skill baru langsung di bawah jempol
        val n = CharacterState.SKILL_SLOTS
        val s = (prefs[KEY_SECOND] ?: "").split(",").let { l -> MutableList(n) { l.getOrNull(it).orEmpty() } }
        val mine = h.skills.map { it.name }
        for (i in s.indices) if (s[i] in mine) s[i] = ""
        val free = (1 until n / 4).firstOrNull { gr -> (0..3).all { s[gr * 4 + it].isEmpty() } }
        if (free != null) for (k in 0..3) { s[free * 4 + k] = s[k]; s[k] = mine[k] }
        prefs[KEY_SECOND] = s.joinToString(",")
    }

    /** Bangkit sebagai [h], sekali seumur karakter. [align] = semua poin atribut dikembalikan dan dibagi menurut kelas barunya (gratis). null = sukses. */
    suspend fun awakenHidden(h: HiddenClass, align: Boolean): String? {
        var error: String? = null
        store.edit { prefs ->
            val gold = prefs[KEY_COL] ?: 0L
            val done = sideDoneOf(prefs)
            when {
                hiddenOf(prefs) != null -> error = "Karakter ini sudah memiliki Hidden Class."
                h.quests.any { it.id !in done } -> error = "Selesaikan ketiga ujiannya dulu."
                (prefs[KEY_LEVEL] ?: 1) < h.level -> error = "Level karakter belum cukup."
                gold < HiddenClass.COST -> error = "Gold tidak cukup."
                else -> {
                    prefs[KEY_COL] = gold - HiddenClass.COST
                    prefs[KEY_HIDDEN] = h.name
                    if (align && !h.fits(classOf(prefs))) freePoints(prefs, h.plan)
                    dressHidden(prefs, h)
                    // ujian penjaga lain tidak berlaku lagi
                    val others = HiddenClass.entries.filter { it != h }.flatMap { it.quests }.map { it.id }.toSet()
                    prefs[KEY_SIDE] = encodeSide(decodeSide(prefs).filterKeys { it !in others })
                }
            }
        }
        return error
    }

    /** Bangkitkan senjata khas ke tingkat yang sesuai level; enhance-nya ikut. Bila hilang, dipanggil kembali gratis. null = sukses. */
    suspend fun evolveSignature(): String? {
        var error: String? = null
        store.edit { prefs ->
            val h = hiddenOf(prefs) ?: return@edit
            val owned = decodeOwned(prefs)
            val old = owned.firstOrNull { HiddenClass.ofItem(it) == h }
            val tier = h.tierFor(prefs[KEY_LEVEL] ?: 1)
            val id = h.weaponId(tier)
            val gold = prefs[KEY_COL] ?: 0L
            val cost = if (old == null) 0L else HiddenClass.evolveCost(tier)
            when {
                old == id -> error = "Senjata khasmu sudah di tingkat tertinggi untuk levelmu."
                gold < cost -> error = "Gold tidak cukup."
                else -> {
                    prefs[KEY_COL] = gold - cost
                    prefs[KEY_OWNED] = (owned - setOfNotNull(old) + id).joinToString(",")
                    val lv = enhanceOf(prefs)
                    if (old != null) prefs[KEY_ENHANCE] = com.aincrad.launcher.domain.model.Forge.encode(lv - old + (id to (lv[old] ?: 0)))
                    val worn = decodeEquipped(prefs).toMutableMap()
                    if (old != null && worn[EquipSlot.WEAPON] == old) { worn[EquipSlot.WEAPON] = id; prefs[KEY_EQUIPPED] = encodeEquipped(worn) }
                }
            }
        }
        return error
    }

    /**
     * Save lama "Black Knight" (gabungan 2 kelas) menjadi Abyssal Sovereign: Eclipse Runeblade dan zirah berat diberikan,
     * atribut tidak disentuh. Hanya berjalan sekali.
     */
    suspend fun migrateHidden(): Boolean {
        var moved = false
        store.edit { prefs ->
            if (prefs[KEY_HIDDEN] != null || (prefs[KEY_SECRET] ?: 0) < OLD_AWAKENED) return@edit
            prefs[KEY_HIDDEN] = HiddenClass.ABYSSAL.name
            // poin mahir kini x1,5 (dulu x2,5): pohon skill dikosongkan hanya bila isinya melebihi jatah baru
            decode(prefs).let { c -> if (com.aincrad.launcher.domain.model.SkillTree.spent(c) > com.aincrad.launcher.domain.model.SkillTree.earned(c)) prefs[KEY_TREE] = "" }
            prefs[KEY_SCROLLS] = prefs[KEY_SCROLLS]?.split(",")?.filter { it.isNotBlank() && it != ScrollSkill.BLACK_ROSE.name }?.joinToString(",") ?: ""
            dressHidden(prefs, HiddenClass.ABYSSAL)
            moved = true
        }
        return moved
    }

    /** Naik ke tingkat kelas berikutnya. null = sukses, selain itu pesan kesalahan. */
    /** Pilih/ganti cabang job. Pilihan pertama gratis, ganti berikutnya [ClassBranch.CHANGE_COST] Gold. null = sukses. */
    suspend fun chooseBranch(name: String): String? {
        val b = com.aincrad.launcher.domain.model.ClassBranch.get(name) ?: return "Cabang tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val current = prefs[KEY_CLASS_BRANCH].orEmpty()
            val gold = prefs[KEY_COL] ?: 0L
            when {
                current == name -> error = "Cabang ${b.names.first()} sudah dipilih."
                current.isNotEmpty() && gold < com.aincrad.launcher.domain.model.ClassBranch.CHANGE_COST ->
                    error = "Ganti cabang butuh ${formatAmount(com.aincrad.launcher.domain.model.ClassBranch.CHANGE_COST)} Gold."
                else -> {
                    if (current.isNotEmpty()) prefs[KEY_COL] = gold - com.aincrad.launcher.domain.model.ClassBranch.CHANGE_COST
                    prefs[KEY_CLASS_BRANCH] = name
                }
            }
        }
        return error
    }

    suspend fun advanceClass(): String? {
        var error: String? = null
        store.edit { prefs ->
            val rank = (prefs[KEY_CLASS_RANK] ?: 1).coerceIn(1, ClassRanks.MAX_RANK)
            val req = ClassRanks.requirements[rank + 1]
            val level = prefs[KEY_LEVEL] ?: 1
            val gold = prefs[KEY_COL] ?: 0L
            when {
                req == null -> error = "Kamu sudah mencapai tingkat kelas tertinggi."
                rank == 1 && prefs[KEY_CLASS_BRANCH].isNullOrEmpty() -> error = "Pilih cabang job dulu."
                level < req.first -> error = "Butuh LV ${req.first} untuk naik kelas."
                com.aincrad.launcher.domain.model.JobTrials.finalId(classOf(prefs), rank + 1) !in sideDoneOf(prefs) ->
                    error = "Selesaikan ujian Rank ${rank + 1} dari ${com.aincrad.launcher.domain.model.JobTrials.master(classOf(prefs)).name} dulu."
                gold < req.second -> error = "Gold tidak cukup (butuh ${formatAmount(req.second)})."
                else -> {
                    prefs[KEY_COL] = gold - req.second
                    prefs[KEY_CLASS_RANK] = rank + 1
                }
            }
        }
        return error
    }

    suspend fun buyMount(mountId: String): String? {
        val m = Mounts.get(mountId) ?: return "Tunggangan tidak dikenal."
        var error: String? = null
        store.edit { prefs ->
            val owned = prefs[KEY_MOUNTS]?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
            val level = prefs[KEY_LEVEL] ?: 1
            when {
                mountId in owned -> error = "Kamu sudah memiliki ${m.name}."
                level < m.requiredLevel -> error = "${m.name} butuh LV ${m.requiredLevel}."
                m.diamondPrice > 0 -> {
                    val bal = prefs[KEY_DIAMOND] ?: 0L
                    if (bal < m.diamondPrice) error = "Diamond tidak cukup." else prefs[KEY_DIAMOND] = bal - m.diamondPrice
                }
                else -> {
                    val bal = prefs[KEY_COL] ?: 0L
                    if (bal < m.price) error = "Gold tidak cukup." else prefs[KEY_COL] = bal - m.price
                }
            }
            if (error == null) {
                prefs[KEY_MOUNTS] = (owned + mountId).joinToString(",")
                prefs[KEY_MOUNT] = mountId
            }
        }
        return error
    }

    /** Naik/turun tunggangan (null = turun). */
    suspend fun setMount(mountId: String?) {
        store.edit { prefs ->
            if (mountId == null) prefs.remove(KEY_MOUNT) else prefs[KEY_MOUNT] = mountId
        }
    }

    suspend fun saveAvatar(look: AvatarLook) {
        store.edit { prefs ->
            prefs[KEY_RACE] = look.race.name
            // ganti job: poin mahir kembali semua, karena pohon skill lain
            if (prefs[KEY_CLASS] != null && prefs[KEY_CLASS] != look.charClass.name) prefs[KEY_TREE] = ""
            prefs[KEY_CLASS] = look.charClass.name
            prefs[KEY_GENDER] = look.gender.name
            prefs[KEY_HAIR] = look.hairColor
            prefs[KEY_OUTFIT] = look.outfitColor
            prefs[KEY_MAGE_HOOD] = look.mageHood
            prefs[KEY_SKIN] = look.skinTone
            // "LONG" lama (sampai v1.0.119) = panjang sedang sekarang; rambut panjang sepinggang disimpan "LONG_WAIST"
            prefs[KEY_HAIRSTYLE] = when (look.hairStyle) {
                HairStyle.MEDIUM -> "LONG"
                HairStyle.LONG -> "LONG_WAIST"
                else -> look.hairStyle.name
            }
            prefs[KEY_EYE_COLOR] = look.eyeColor
            prefs[KEY_EYE_STYLE] = look.eyeStyle.name
            prefs[KEY_EXPR] = look.expression.name
            prefs[KEY_FACE] = look.faceShape.name
            prefs[KEY_BODY] = look.body.name
            prefs[KEY_BODY_HEIGHT] = look.bodyHeight.name
            prefs[KEY_BEARD] = look.beard.name
            prefs[KEY_REAL] = look.real
            prefs[KEY_CLOTHES] = "${look.top.name},${look.bottom.name},${look.bottomColor}"
            prefs[KEY_CREATED] = true
        }
    }

    /** Bonus login harian: +50 EXP & +100 Col sekali per hari. null bila sudah diklaim. */
    suspend fun claimDailyBonus(): DailyReward? {
        val today = LocalDate.now().toEpochDay()
        var reward: DailyReward? = null
        store.edit { prefs ->
            if ((prefs[KEY_LAST_DAILY] ?: -1L) != today) {
                prefs[KEY_LAST_DAILY] = today
                prefs[KEY_COL] = (prefs[KEY_COL] ?: 0L) + DAILY_COL
                val exp = applyExp(prefs, DAILY_EXP)
                reward = DailyReward(DAILY_EXP, DAILY_COL, exp.levelsGained, exp.newLevel)
            }
        }
        return reward
    }

    /** Setiap membuka aplikasi: +2 EXP, maksimal 100 EXP per hari. */
    suspend fun onAppLaunched(): ExpResult? {
        val today = LocalDate.now().toEpochDay()
        var result: ExpResult? = null
        store.edit { prefs ->
            val sameDay = (prefs[KEY_LAUNCH_DAY] ?: -1L) == today
            val earned = if (sameDay) prefs[KEY_LAUNCH_EXP] ?: 0 else 0
            if (earned < LAUNCH_EXP_DAILY_CAP) {
                prefs[KEY_LAUNCH_DAY] = today
                prefs[KEY_LAUNCH_EXP] = earned + LAUNCH_EXP
                result = applyExp(prefs, LAUNCH_EXP.toLong())
            }
        }
        return result
    }

    // ------------------------------------------------------------------

    private fun applyExp(prefs: MutablePreferences, amount: Long): ExpResult {
        var level = prefs[KEY_LEVEL] ?: 1
        // Pasif Human: +10% EXP
        val gain = if (prefs[KEY_RACE] == Race.HUMAN.name || prefs[KEY_RACE] == null) (amount * 1.1).toLong() else amount
        var exp = (prefs[KEY_EXP] ?: 0L) + gain.coerceAtLeast(0L)
        var gained = 0
        var points = 0
        val mul = if (hiddenOf(prefs) != null) HiddenClass.EXP_MUL else 1f
        while (level < CharacterState.MAX_LEVEL && exp >= (CharacterState.expForLevel(level) * mul).toLong()) {
            exp -= (CharacterState.expForLevel(level) * mul).toLong()
            level++
            gained++
            // level yang pernah hilang karena mati di event dunia tidak memberi poin dua kali
            if (level > (prefs[KEY_PEAK] ?: 0)) points += CharacterState.pointsFor(level)
        }
        if (level >= CharacterState.MAX_LEVEL) exp = 0
        prefs[KEY_LEVEL] = level
        prefs[KEY_EXP] = exp
        if (gained > 0) {
            prefs[KEY_POINTS] = (prefs[KEY_POINTS] ?: 0) + points
        }
        if (level > CharacterState.DOUBLE_GROWTH_LEVEL) prefs[KEY_GROWTH2] = true
        return ExpResult(gained, level, points)
    }

    private fun decode(prefs: Preferences): CharacterState {
        val today = LocalDate.now().toEpochDay()
        return CharacterState(
            name = prefs[KEY_NAME] ?: "",
            level = prefs[KEY_LEVEL] ?: 1,
            exp = prefs[KEY_EXP] ?: 0L,
            col = prefs[KEY_COL] ?: 0L,
            statPoints = prefs[KEY_POINTS] ?: 0,
            baseStats = StatType.entries.associateWith { prefs[statKey(it)] ?: BASE_STAT },
            equipped = decodeEquipped(prefs),
            ownedItems = decodeOwned(prefs),
            dailyBonusClaimedToday = (prefs[KEY_LAST_DAILY] ?: -1L) == today,
            look = AvatarLook(
                race = Race.entries.firstOrNull { it.name == prefs[KEY_RACE] } ?: Race.HUMAN,
                charClass = CharClass.entries.firstOrNull { it.name == prefs[KEY_CLASS] } ?: CharClass.SWORDSMAN,
                gender = Gender.entries.firstOrNull { it.name == prefs[KEY_GENDER] } ?: Gender.MALE,
                hairColor = (prefs[KEY_HAIR] ?: 0).coerceIn(0, AvatarPalette.hair.lastIndex),
                outfitColor = (prefs[KEY_OUTFIT] ?: 0).coerceIn(0, AvatarPalette.outfit.lastIndex),
                mageHood = prefs[KEY_MAGE_HOOD] ?: false,
                skinTone = (prefs[KEY_SKIN] ?: 0).coerceIn(0, AvatarPalette.skin.lastIndex),
                hairStyle = when (val hs = prefs[KEY_HAIRSTYLE]) {
                    "LONG" -> HairStyle.MEDIUM
                    "LONG_WAIST" -> HairStyle.LONG
                    else -> HairStyle.entries.firstOrNull { it.name == hs } ?: HairStyle.SPIKY
                },
                eyeColor = (prefs[KEY_EYE_COLOR] ?: 0).coerceIn(0, AvatarPalette.eyes.lastIndex),
                eyeStyle = EyeStyle.entries.firstOrNull { it.name == prefs[KEY_EYE_STYLE] } ?: EyeStyle.ROUND,
                expression = Expression.entries.firstOrNull { it.name == prefs[KEY_EXPR] } ?: Expression.SMILE,
                faceShape = FaceShape.entries.firstOrNull { it.name == prefs[KEY_FACE] } ?: FaceShape.ROUND,
                body = com.aincrad.launcher.domain.model.BodyType.entries.firstOrNull { it.name == prefs[KEY_BODY] } ?: com.aincrad.launcher.domain.model.BodyType.IDEAL,
                bodyHeight = com.aincrad.launcher.domain.model.BodyHeight.entries.firstOrNull { it.name == prefs[KEY_BODY_HEIGHT] } ?: com.aincrad.launcher.domain.model.BodyHeight.MEDIUM,
                beard = com.aincrad.launcher.domain.model.Beard.entries.firstOrNull { it.name == prefs[KEY_BEARD] } ?: com.aincrad.launcher.domain.model.Beard.NONE,
                top = com.aincrad.launcher.domain.model.TopStyle.entries.firstOrNull { it.name == prefs[KEY_CLOTHES]?.split(",")?.getOrNull(0) } ?: com.aincrad.launcher.domain.model.TopStyle.DEFAULT,
                bottom = com.aincrad.launcher.domain.model.BottomStyle.entries.firstOrNull { it.name == prefs[KEY_CLOTHES]?.split(",")?.getOrNull(1) } ?: com.aincrad.launcher.domain.model.BottomStyle.DEFAULT,
                real = prefs[KEY_REAL].orEmpty(),
                bottomColor = prefs[KEY_CLOTHES]?.split(",")?.getOrNull(2)?.toIntOrNull() ?: -1,
            ),
            hasCreatedCharacter = prefs[KEY_CREATED] ?: false,
            bag = decodeBag(prefs),
            questIndex = (prefs[KEY_QUEST_INDEX] ?: 0).coerceAtMost(QuestBook.LINE),
            lineProgress = prefs[KEY_QUEST_PROGRESS] ?: 0,
            tracks = decodeTracks(prefs),
            oldF6 = (prefs[KEY_QUEST_INDEX] ?: 0) >= OLD_F6,
            diamond = prefs[KEY_DIAMOND] ?: 0L,
            ownedMounts = prefs[KEY_MOUNTS]?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty(),
            classRank = (prefs[KEY_CLASS_RANK] ?: 1).coerceIn(1, ClassRanks.MAX_RANK),
            classBranchRaw = prefs[KEY_CLASS_BRANCH] ?: "",
            learnedScrolls = prefs[KEY_SCROLLS]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            secondSkill = prefs[KEY_SECOND],
            hidden = hiddenOf(prefs),
            sideQuests = decodeSide(prefs),
            pets = decodePets(prefs),
            activePet = prefs[KEY_ACTIVE_PET] ?: "pixie",
            petGearOwned = prefs[KEY_PET_GEAR]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            visitedCities = prefs[KEY_VISITED]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            companions = prefs[KEY_COMPANIONS]?.split(",")?.filter { it.isNotBlank() && com.aincrad.launcher.domain.model.Companions.get(it) != null }.orEmpty(),
            savePoint = prefs[KEY_SAVE_POINT] ?: "",
            bagUp = prefs[KEY_BAG_UP] ?: 0,
            w3dState = prefs[KEY_W3D] ?: "",
            hiddenParts = prefs[KEY_HIDE_GEAR]?.split(",")?.filter { it in HIDE_PARTS }?.toSet() ?: emptySet(),
            hiddenGear = prefs[KEY_HIDE_GEAR]?.split(",")?.mapNotNull { n -> EquipSlot.entries.firstOrNull { it.name == n } }?.toSet() ?: emptySet(),
            companionUntil = decodeLongMap(prefs[KEY_COMP_UNTIL]),
            ownedCompanions = prefs[KEY_COMP_OWNED]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            companionGear = decodeGear(prefs[KEY_COMP_GEAR]),
            royalUntil = prefs[KEY_ROYAL_UNTIL] ?: 0L,
            royalDay = prefs[KEY_ROYAL_DAY] ?: -1L,
            templeUntil = prefs[KEY_TEMPLE_UNTIL] ?: 0L,
            mailDay = prefs[KEY_MAIL_DAY] ?: -1L,
            skillTree = com.aincrad.launcher.domain.model.SkillTree.decode(prefs[KEY_TREE]),
            ringTier = prefs[KEY_RING] ?: 0,
            enhance = enhanceOf(prefs),
            work = workOf(prefs),
            ringIds = if ((prefs[KEY_RING] ?: 0) > 0) ringSet(prefs) else emptySet(),
            storeInRing = prefs[KEY_STORE_RING] ?: false,
            petGearEquip = decodePetEquip(prefs),
            petSkillEquip = decodePetSkills(prefs),
            sideDone = prefs[KEY_SIDE_DONE]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            mount = prefs[KEY_MOUNT]?.takeIf { id -> prefs[KEY_MOUNTS]?.split(",")?.contains(id) == true },
        )
    }

    private fun decodeBag(prefs: Preferences): Map<String, Int> {
        val raw = prefs[KEY_BAG] ?: return BagItems.starter
        return raw.split("|").mapNotNull { part ->
            val (id, n) = part.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
            n.toIntOrNull()?.let { id to it }
        }.toMap()
    }

    private fun encodeBag(bag: Map<String, Int>): String =
        bag.entries.joinToString("|") { "${it.key}=${it.value}" }

    private fun sideDoneOf(prefs: Preferences): Set<String> =
        prefs[KEY_SIDE_DONE]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    private fun classOf(prefs: Preferences): CharClass =
        CharClass.entries.firstOrNull { it.name == prefs[KEY_CLASS] } ?: CharClass.SWORDSMAN

    /** Cabang job (sama dengan CharacterState.branch): mulai rank 2, default cabang pertama. */
    private fun branchOf(prefs: Preferences): com.aincrad.launcher.domain.model.ClassBranch? {
        val cls = classOf(prefs)
        if ((prefs[KEY_CLASS_RANK] ?: 1) < 2) return null
        return com.aincrad.launcher.domain.model.ClassBranch.get(prefs[KEY_CLASS_BRANCH])?.takeIf { it.cls == cls }
            ?: com.aincrad.launcher.domain.model.ClassBranch.of(cls).first()
    }

    /** Job untuk aturan equipment. */
    private fun gearClassesOf(prefs: Preferences): Set<CharClass> = setOf(classOf(prefs))

    /**
     * Item dimiliki. Belum pernah disimpan = set awal sesuai job. Bila belum punya satu pun senjata yang
     * cocok untuk job-nya (save lama: mage dengan pedang), perlengkapan awal job ditambahkan.
     */
    private fun decodeOwned(prefs: Preferences): List<String> {
        val cls = classOf(prefs)
        val owned = prefs[KEY_OWNED]?.split(",")?.filter { it.isNotBlank() } ?: return ClassStarter.items(cls)
        val classes = gearClassesOf(prefs)
        val owns = owned.mapNotNull { ItemCatalog.get(it) }
        // Senjata, tangan kedua & zirah awal job ditambahkan bila belum ada satu pun yang cocok di slot itu
        val missing = ClassStarter.items(cls).mapNotNull { ItemCatalog.get(it) }
            .filter { s -> s.slot in setOf(EquipSlot.WEAPON, EquipSlot.SHIELD, EquipSlot.ARMOR, EquipSlot.PAULDRON, EquipSlot.GLOVES) && s.id !in owned }
            .filter { s -> owns.none { it.slot == s.slot && it.usableBy(classes, branchOf(prefs), hiddenOf(prefs)) } }
        return if (missing.isEmpty()) owned else owned + missing.map { it.id }
    }

    /** Belum pernah disimpan = pakai set awal. Item yang tidak cocok untuk job tidak dihitung terpasang. */
    private fun decodeEquipped(prefs: Preferences): Map<EquipSlot, String> {
        val classes = gearClassesOf(prefs)
        val raw = prefs[KEY_EQUIPPED]
            ?: return ClassStarter.items(classOf(prefs)).mapNotNull { id -> ItemCatalog.get(id)?.let { it.slot to id } }.toMap()
        return raw.split("|")
            .mapNotNull { part ->
                val (slotName, id) = part.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
                val slot = EquipSlot.entries.firstOrNull { it.name == slotName } ?: return@mapNotNull null
                val item = ItemCatalog.get(id)
                if (item == null || !item.usableBy(classes, branchOf(prefs), hiddenOf(prefs))) null
                else (if ((slot == EquipSlot.SHIELD && item.slot == EquipSlot.WEAPON) || (slot == EquipSlot.RING2 && item.slot == EquipSlot.RING)) slot else item.slot) to id
            }
            .toMap().let { Hands.fix(it, classes) }
            // save sebelum ada slot bahu dan tangan: pasang perlengkapan awalnya
            .let { if (SLOTS_MARK in raw) it else mapOf(EquipSlot.PAULDRON to "novice_pauldron", EquipSlot.GLOVES to "novice_gloves") + it }
    }

    private fun encodeEquipped(map: Map<EquipSlot, String>): String =
        map.entries.joinToString("|") { "${it.key.name}=${it.value}" } + SLOTS_MARK

    private fun statKey(stat: StatType) = intPreferencesKey("stat_${stat.name}")

    private companion object {
        const val BASE_STAT = 5

        /** Tanda di akhir data perlengkapan: sudah mengenal slot bahu, tangan, anting, dan dua cincin. */
        const val SLOTS_MARK = "|V=2"
        const val DAILY_EXP = 50L
        const val DAILY_COL = 100L
        const val LAUNCH_EXP = 2
        const val LAUNCH_EXP_DAILY_CAP = 100

        val KEY_LEVEL = intPreferencesKey("level")
        val KEY_EXP = longPreferencesKey("exp")
        val KEY_COL = longPreferencesKey("col")
        val KEY_POINTS = intPreferencesKey("stat_points")
        val KEY_EQUIPPED = stringPreferencesKey("equipped")
        val KEY_OWNED = stringPreferencesKey("owned_items")
        val KEY_LAST_DAILY = longPreferencesKey("last_daily_bonus")
        val KEY_LAUNCH_DAY = longPreferencesKey("launch_exp_day")
        val KEY_LAUNCH_EXP = intPreferencesKey("launch_exp_today")
        val KEY_RACE = stringPreferencesKey("race")
        val KEY_CLASS = stringPreferencesKey("char_class")
        val KEY_GENDER = stringPreferencesKey("gender")
        val KEY_HAIR = intPreferencesKey("hair_color")
        val KEY_OUTFIT = intPreferencesKey("outfit_color")
        val KEY_MAGE_HOOD = androidx.datastore.preferences.core.booleanPreferencesKey("mage_hood")
        val KEY_SKIN = intPreferencesKey("skin_tone")
        val KEY_HAIRSTYLE = stringPreferencesKey("hair_style")
        val KEY_BAG = stringPreferencesKey("bag")
        val KEY_BAG_UP = intPreferencesKey("bag_up")
        val KEY_TREE = stringPreferencesKey("skill_tree")
        val KEY_ENHANCE = stringPreferencesKey("enhance")
        val KEY_FORGE_PTS = longPreferencesKey("forge_points")
        val KEY_CRAFT_EXP = intPreferencesKey("craft_exp")
        val KEY_COOK_EXP = intPreferencesKey("cook_exp")
        val KEY_PEAK = intPreferencesKey("peak_level")
        val KEY_STALL = stringPreferencesKey("stall")
        val KEY_RING = intPreferencesKey("space_ring")
        val KEY_RING_IN = stringPreferencesKey("space_ring_items")
        val KEY_STORE_RING = booleanPreferencesKey("store_in_ring")
        const val BAG_FULL = com.aincrad.launcher.domain.model.BagRules.FULL
        val KEY_DIAMOND = longPreferencesKey("diamond")
        val KEY_REDEEMED = stringPreferencesKey("redeemed_codes")
        const val DIAMOND_TO_GOLD = ItemCatalog.DIAMOND_TO_GOLD
        const val SLOT_COUNT = 3
        val KEY_NAME = stringPreferencesKey("character_name")
        val KEY_QUEST_INDEX = intPreferencesKey("quest_index")
        val KEY_QUEST_PROGRESS = intPreferencesKey("quest_progress")
        val KEY_TRACKS = stringPreferencesKey("quest_tracks")

        /** Nomor quest lama mulai masuk Tambora (sebelum Floor 5 dan 6 ditukar). */
        const val OLD_F6 = 26
        val KEY_CREATED = booleanPreferencesKey("character_created")
        val KEY_MOUNTS = stringPreferencesKey("owned_mounts")
        val KEY_EYE_COLOR = intPreferencesKey("eye_color")
        val KEY_EYE_STYLE = stringPreferencesKey("eye_style")
        val KEY_EXPR = stringPreferencesKey("expression")
        val KEY_FACE = stringPreferencesKey("face_shape")
        val KEY_BODY = stringPreferencesKey("body_type")
        val KEY_BODY_HEIGHT = stringPreferencesKey("body_height")
        val KEY_BEARD = stringPreferencesKey("beard")
        val KEY_REAL = stringPreferencesKey("real_look")
        val KEY_CLOTHES = stringPreferencesKey("clothes")
        val KEY_MOUNT = stringPreferencesKey("active_mount")
        val KEY_CLASS_RANK = intPreferencesKey("class_rank")
        val KEY_CLASS_BRANCH = stringPreferencesKey("class_branch")
        val KEY_SCROLLS = stringPreferencesKey("learned_scrolls")
        val KEY_SECOND = stringPreferencesKey("second_skill")
        val KEY_SECRET = intPreferencesKey("secret_stage")
        /** Nama [HiddenClass]. */
        val KEY_HIDDEN = stringPreferencesKey("hidden_class")
        /** Nilai KEY_SECRET save lama yang sudah bangkit sebagai Black Knight. */
        const val OLD_AWAKENED = 3
        val KEY_SIDE = stringPreferencesKey("side_quests")
        val KEY_SIDE_DONE = stringPreferencesKey("side_done")
        val KEY_PETS = stringPreferencesKey("pets")
        val KEY_ACTIVE_PET = stringPreferencesKey("active_pet")
        val KEY_PET_GEAR = stringPreferencesKey("pet_gear")
        val KEY_VISITED = stringPreferencesKey("visited_cities")
        val KEY_COMPANIONS = stringPreferencesKey("companions")
        val KEY_COMP_UNTIL = stringPreferencesKey("companion_until")
        val KEY_COMP_OWNED = stringPreferencesKey("companion_owned")
        val KEY_COMP_GEAR = stringPreferencesKey("companion_gear")
        val KEY_SAVE_POINT = stringPreferencesKey("save_point")
        val KEY_W3D = stringPreferencesKey("w3d_state")
        val KEY_GROWTH2 = booleanPreferencesKey("growth_x2")
        val KEY_HIDE_GEAR = stringPreferencesKey("hide_gear")
        val KEY_ROYAL_UNTIL = longPreferencesKey("bless_royal_until")
        val KEY_ROYAL_DAY = longPreferencesKey("bless_royal_day")
        val KEY_TEMPLE_UNTIL = longPreferencesKey("bless_temple_until")
        val KEY_MAIL_DAY = longPreferencesKey("mail_day")
        /** Gold di Brankas Akun (dipakai bersama semua slot karakter). */
        val KEY_BANK_GOLD = longPreferencesKey("bank_gold")
        val KEY_PET_EQUIP = stringPreferencesKey("pet_equip")
        val KEY_PET_SKILLS = stringPreferencesKey("pet_skills")
        /** Bagian zirah 3D yang bisa disembunyikan selain slot perlengkapan. */
        val HIDE_PARTS = setOf("PAULDRON", "GLOVES", "CAPE")
    }
}
