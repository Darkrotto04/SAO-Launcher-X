package com.aincrad.launcher.world3d

import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.data.repository.QuestUpdate
import com.aincrad.launcher.domain.model.ActiveQuest
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ClassBranch
import com.aincrad.launcher.domain.model.ClassRanks
import com.aincrad.launcher.domain.model.Companions
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.JobTrials
import com.aincrad.launcher.domain.model.Mounts
import com.aincrad.launcher.domain.model.PetGears
import com.aincrad.launcher.domain.model.PetProgress
import com.aincrad.launcher.domain.model.Pets
import com.aincrad.launcher.domain.model.QuestDef
import com.aincrad.launcher.domain.model.QuestType
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.Rarity
import com.aincrad.launcher.domain.model.RedeemKind
import com.aincrad.launcher.domain.model.ScrollSkill
import com.aincrad.launcher.domain.model.ScrollTier
import com.aincrad.launcher.domain.model.SecretClass
import com.aincrad.launcher.domain.model.SideQuests
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.i18n.ln
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.world.CITY_CHAIN
import com.aincrad.launcher.ui.world.CityHooks
import com.aincrad.launcher.ui.world.CityNpc
import com.aincrad.launcher.ui.world.NpcRole
import com.aincrad.launcher.ui.world.WorldArea
import com.aincrad.launcher.ui.world.cityVisited
import com.aincrad.launcher.ui.world.contractLeft
import com.aincrad.launcher.ui.world.field.FieldRegions
import com.aincrad.launcher.ui.world.floorOpen
import com.aincrad.launcher.ui.world.npcsFor
import com.aincrad.launcher.ui.world.questArea
import com.aincrad.launcher.ui.world.teleportReq
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Isi percakapan semua NPC untuk dunia 3D: quest, toko, kandang, guru kelas, kedai, bank, surat, kuil.
 * Satu pilihan pemain = satu panggilan [run]; hasilnya halaman berikutnya (teks + daftar pilihan ke bawah).
 * Pilihan berupa teks "aksi:argumen", jadi tidak ada status yang perlu disimpan antar panggilan.
 */
internal object NpcScripts {
    class Opt(val label: String, val pick: String, val sub: String = "", val on: Boolean = true, val col: Long = 0)

    class Reply(
        val text: String = "", val opts: List<Opt> = emptyList(), var toast: String = "",
        /** Perintah untuk dunia 3D: go (jalan ke area), warp (teleport), arena, heal, map. */
        val cmd: JSONObject? = null, /** Kotak isian teks (kode kupon); isinya dikirim sebagai input. */ val input: String = "",
        val close: Boolean = false,
        /** Pilihan tersembunyi: panah kecil samar di pojok dialog mengirim nilai ini. */ val hint: String = "",
        /** Isi jendela transaksi (toko, gudang, lelang); lihat [EconomyDesk]. */ val desk: JSONObject? = null,
        /** Isi jendela bengkel dan toko pribadi; lihat [WorkDesk]. */ val work: JSONObject? = null,
        /** Chip penyaring di atas daftar pilihan; [Opt.on] = sedang dipilih. */ val chips: List<Opt> = emptyList(),
    ) {
        fun json(): JSONObject {
            val o = JSONObject().put("toast", toast)
            cmd?.let { o.put("cmd", it) }
            desk?.let { o.put("desk", it) }
            work?.let { o.put("work", it) }
            if (!close) o.put("page", JSONObject().put("text", text).put("input", input).put("hint", hint).put("opts", rows(opts)).put("chips", rows(chips)))
            return o
        }

        private fun rows(l: List<Opt>) = JSONArray().also { a ->
            l.forEach { a.put(JSONObject().put("l", it.label).put("p", it.pick).put("s", it.sub).put("on", it.on).put("c", String.format("%06X", it.col and 0xFFFFFF))) }
        }
    }

    private fun skillText(b: com.aincrad.launcher.domain.model.SkillTree.Block): String = when (b) {
        com.aincrad.launcher.domain.model.SkillTree.Block.NONE -> ""
        com.aincrad.launcher.domain.model.SkillTree.Block.MAX -> ln("Skill sudah level maksimal.", "Skill is at max level.")
        com.aincrad.launcher.domain.model.SkillTree.Block.RANK -> ln("Naik kelas dulu.", "Advance your class first.")
        com.aincrad.launcher.domain.model.SkillTree.Block.LEVEL -> ln("Level karakter belum cukup.", "Your level is too low.")
        com.aincrad.launcher.domain.model.SkillTree.Block.PARENT -> ln("Naikkan skill sebelumnya ke Lv 2 dulu.", "Raise the previous skill to Lv 2 first.")
        com.aincrad.launcher.domain.model.SkillTree.Block.POINTS -> ln("Poin mahir tidak cukup.", "Not enough proficiency points.")
        com.aincrad.launcher.domain.model.SkillTree.Block.SCROLL -> ln("Pelajari gulungannya dulu.", "Learn the scroll first.")
    }

    private const val GREEN = 0x66BB6AL
    private const val AMBER = 0xFFD54FL
    private const val BLUE = 0x4FC3F7L
    private const val RED = 0xE57373L
    private const val VIOLET = 0xB388FFL

    private fun g(n: Long) = formatAmount(n)
    private fun back(to: String = "") = Opt("‹ " + ln("Kembali", "Back"), to.ifBlank { "root" })
    private fun Rarity.hex(): Long = when (this) {
        Rarity.COMMON -> 0xB0BEC5; Rarity.RARE -> 0x42A5F5; Rarity.EPIC -> 0xAB47BC
        Rarity.LEGENDARY -> 0xFFA726; Rarity.MYTH -> 0xEF5350; Rarity.GOD -> 0xFFF59D
    }

    // ---------------------------------------------------------------- NPC & tanda quest

    private val F1_CITIES = listOf(WorldArea.TOWN, WorldArea.PORT, WorldArea.SYLVARIA, WorldArea.FORTRESS)

    /** Layanan yang di mode 2D hanya ada di Floor 2-3; di dunia 3D tersedia di setiap kota Floor 1. */
    private fun extraNpcs(city: WorldArea): List<CityNpc> = npcsFor(WorldArea.ARCHOS).filter { it.role in setOf(NpcRole.BANK, NpcRole.MAIL, NpcRole.TEMPLE) } +
        npcsFor(WorldArea.URBUS).filter { it.role == NpcRole.TAVERN } + AUCTIONEER

    private val AUCTIONEER = CityNpc(NpcRole.AUCTION, "Juru Lelang Arya", AvatarLook(Race.HUMAN, CharClass.ARCHER, Gender.MALE, hairColor = 0, outfitColor = 6, skinTone = 1, hairStyle = HairStyle.PONYTAIL), 0f, 0f)

    fun idOf(n: CityNpc): String = when {
        n.role == NpcRole.QUEST -> "elder"
        n.role == NpcRole.SIDE -> n.key
        else -> "ROLE:" + n.role.name
    }

    private val VILLAGE_ROLES = setOf(NpcRole.QUEST, NpcRole.SMITH, NpcRole.ALCHEMIST, NpcRole.MERCHANT, NpcRole.STABLE, NpcRole.TELEPORT, NpcRole.SIDE)
    private var npcCache: Pair<String, JSONObject>? = null

    /** Daftar NPC tiap kota & kemah untuk ditempatkan dunia 3D. */
    fun npcs3d(): JSONObject {
        val lang = com.aincrad.launcher.ui.i18n.L.lang.code
        npcCache?.takeIf { it.first == lang }?.let { return it.second }
        val out = JSONObject()
        fun put(area: String, list: List<CityNpc>) = out.put(area, JSONArray().also { a ->
            list.forEach { n ->
                a.put(JSONObject().put("id", idOf(n)).put("name", tr(n.name)).put("title", tr(n.titleText)).put("look", World3dSession.look3d(n.look))
                    .put("cls", n.look.charClass.name).put("board", n.key.startsWith("board_")))
            }
        })
        F1_CITIES.forEach { put(it.name, npcsFor(it) + extraNpcs(it)) }
        // Medang sudah punya kedai sendiri; Wilwatikta sudah lengkap. Satu petugas per layanan, jadi layanan yang kurang diambil dari kota lain.
        listOf(WorldArea.URBUS, WorldArea.ARCHOS, WorldArea.TIDEWATER, WorldArea.TAMBORA, WorldArea.DAHA, WorldArea.SARANJANA).forEach { city ->
            val own = npcsFor(city)
            val roles = own.map { it.role }.toSet()
            put(city.name, own + (extraNpcs(city) + npcsFor(WorldArea.TOWN)).filter { it.role != NpcRole.SIDE && it.role !in roles }.distinctBy { it.role })
        }
        // desa: layanan pokok saja, ditambah kepala desa pemberi quest
        WorldArea.entries.filter { it.village }.forEach { v -> put(v.name, npcsFor(v).filter { it.role in VILLAGE_ROLES }) }
        SideQuests.givers.filter { it.key.startsWith("camp_") }.forEach { gv ->
            WorldArea.entries.firstOrNull { it.name == gv.city }?.let { put(gv.city, npcsFor(it).filter { n -> n.key == gv.key }) }
        }
        npcCache = lang to out
        return out
    }

    private fun questsOf(key: String, c: CharacterState): List<QuestDef> {
        val m = JobTrials.masterByKey(key)
        return if (m != null && m.cls != c.charClass) emptyList() else SideQuests.of(key)
    }

    private fun available(q: QuestDef, c: CharacterState) = q.id !in c.sideDone && q.id !in c.sideQuests && c.level >= q.minLevel &&
        (q.requires == null || q.requires in c.sideDone) && (q.needsFloor == 0 || c.floorDone(q.needsFloor))

    /** Tanda di atas kepala NPC: "!" ada quest baru, "?" sedang berjalan, "ok" siap dilaporkan. */
    fun marks(c: CharacterState): JSONObject {
        val o = JSONObject()
        SideQuests.givers.forEach { gv ->
            val qs = questsOf(gv.key, c)
            val run = qs.filter { it.id in c.sideQuests }
            when {
                run.any { (c.sideQuests[it.id] ?: 0) >= it.count } -> o.put(gv.key, "ok")
                gv.key == SideQuests.DARK_KNIGHT && !secretFound(c) -> {}
                qs.any { available(it, c) } -> o.put(gv.key, "!")
                run.isNotEmpty() -> o.put(gv.key, "?")
            }
        }
        c.currentQuest?.let { o.put("elder", if (c.questReady) "ok" else "?") }
        // tujuan quest TEMUI / ANTAR
        c.activeQuests.filter { !it.ready && (it.def.type == QuestType.MEET || it.def.type == QuestType.DELIVER) }.forEach { if (o.optString(it.def.targetId) != "ok") o.put(it.def.targetId, "?") }
        return o
    }

    private fun giverName(key: String) = tr(if (key == "elder") "Tetua" else SideQuests.giver(key)?.name ?: "Tetua")
    private fun areaOf(name: String) = WorldArea.entries.firstOrNull { it.name == name }

    /** Tempat pemberi quest (Tetua ada di semua kota; kota utamanya Sunda Land). */
    private fun giverArea(key: String): WorldArea = areaOf(SideQuests.giver(key)?.city ?: "TOWN") ?: WorldArea.TOWN

    /** Area tujuan quest (tempat berburu, mencari, atau NPC tujuan; bila siap = tempat pemberi quest). */
    private fun goal(q: ActiveQuest): WorldArea = when {
        q.ready -> giverArea(q.def.giver)
        q.def.type == QuestType.MEET || q.def.type == QuestType.DELIVER -> areaOf(SideQuests.giver(q.def.targetId)?.city ?: "TOWN") ?: WorldArea.TOWN
        q.def.type == QuestType.FIND -> FieldRegions.findSpots[q.def.targetId]?.first ?: WorldArea.PLAINS
        else -> questArea(q.def.targetId, q.def.type)
    }

    fun questJson(q: ActiveQuest, c: CharacterState): JSONObject {
        val a = goal(q)
        val spot = FieldRegions.findSpots[q.def.targetId]?.second
        return JSONObject().put("sx", (spot?.x ?: 0.5f).toDouble()).put("sy", (spot?.y ?: 0.5f).toDouble()).put("id", q.def.id).put("title", tr(q.def.title)).put("desc", tr(q.def.description)).put("type", q.def.type.name)
            .put("target", q.def.targetId).put("prog", q.progress).put("count", q.def.count).put("cat", q.category.name).put("ready", q.ready)
            .put("giver", q.def.giver).put("giverName", giverName(q.def.giver)).put("area", a.name).put("areaName", tr(a.label)).put("floor", a.floor)
            .put("giverArea", giverArea(q.def.giver).name).put("giverCity", tr(giverArea(q.def.giver).label)).put("giverFloor", giverArea(q.def.giver).floor)
            .put("reward", reward(q.def)).put("lv", q.def.minLevel).put("main", q.main).put("lvNow", c.level)
    }

    private fun reward(q: QuestDef): String = buildString {
        append("${g(q.rewardExp)} EXP · ${g(q.rewardCol)} Gold")
        q.rewardItemId?.let { append(" · ${tr(ItemCatalog.get(it)?.name ?: it)}") }
        q.rewardBag.forEach { (id, n) -> append(" · $n× ${tr(BagItems.names[id] ?: id)}") }
    }

    // ---------------------------------------------------------------- jalankan pilihan

    suspend fun run(repo: CharacterRepository, npc: String, pick: String, input: String, areaName: String): Reply {
        val city = areaOf(areaName) ?: WorldArea.TOWN
        val first = pick.isBlank()
        var toast = ""
        if (first) {
            // berbicara memajukan quest TEMUI / ANTAR yang menuju NPC ini
            val up = repo.reportQuestAction(QuestType.MEET, npc) + repo.reportQuestAction(QuestType.DELIVER, npc)
            up.lastOrNull { it.ready }?.let { toast = ln("Target \"${tr(it.quest.title)}\" tercapai! Lapor ke ${giverName(it.quest.giver)} di ${tr(giverArea(it.quest.giver).label)}.", "\"${tr(it.quest.title)}\" done! Report to ${giverName(it.quest.giver)} in ${tr(giverArea(it.quest.giver).label)}.") }
        }
        val op = pick.substringBefore(":").ifBlank { "root" }
        val arg = pick.substringAfter(":", "")
        val r = when {
            op == "bye" || npc == "SYNC" -> Reply(close = true)
            npc == "DESK" -> EconomyDesk.run(repo, city, areaOf(areaName)?.city == true, pick, input)
            npc == "WORK" -> WorkDesk.run(repo, pick, input)
            npc == "TREE" -> Reply(close = true, toast = if (pick == "reset") {
                if (repo.resetSkills()) "" else ln("Gold tidak cukup.", "Not enough Gold.")
            } else skillText(repo.raiseSkill(input)))
            npc == "RING" -> Reply(close = true, toast = when (op) {
                "wear" -> repo.wearRing(input)
                "off" -> repo.takeOffRing()
                "in" -> repo.moveToRing(input.split(","), true)
                "out" -> repo.moveToRing(input.split(","), false)
                "store" -> { repo.setStoreInRing(input == "RING"); null }
                else -> null
            }?.let { tr(it) } ?: "")
            npc == "elder" -> elder(repo, op, arg)
            npc.startsWith("ROLE:") -> role(repo, NpcRole.entries.firstOrNull { it.name == npc.removePrefix("ROLE:") } ?: NpcRole.GUIDE, city, op, arg, input)
            else -> giver(repo, npc, op, arg)
        }
        if (r.toast.isBlank()) r.toast = toast
        return r
    }

    private suspend fun CharacterRepository.now() = character.first()
    private fun go(area: WorldArea, quest: String = "") = JSONObject().put("go", area.name).put("q", quest)

    // ---------------------------------------------------------------- quest utama

    private suspend fun elder(repo: CharacterRepository, op: String, arg: String): Reply {
        var toast = ""
        if (op == "claim") {
            val now = repo.now()
            val q = now.mainQuests.firstOrNull { it.def.id == arg } ?: now.mainQuests.firstOrNull { it.ready }
            toast = when {
                q == null || !q.ready -> ln("Target quest belum tercapai.", "The quest goal is not met yet.")
                !now.roomFor(listOfNotNull(q.def.rewardItemId), q.def.rewardBag.keys) -> rewardFull()
                else -> repo.claimQuest(q.def.id)?.let { doneText(it) + unlocked(now, repo.now()) }.orEmpty()
            }
        }
        val c = repo.now()
        val list = c.mainQuests
        if (list.isEmpty()) return Reply(
            ln("Kau telah menyelesaikan semua tugas utama. Aincrad bangga padamu, ${c.name}!", "You have finished every main quest. Aincrad is proud of you, ${c.name}!"), toast = toast,
        )
        if (op == "go") (list.firstOrNull { it.def.id == arg } ?: list.first()).let { return Reply(close = true, cmd = go(goal(it), it.def.id)) }
        val opts = list.map { a ->
            if (a.ready) Opt(ln("Terima hadiah: ", "Claim reward: ") + tr(a.def.title), "claim:${a.def.id}", reward(a.def), col = GREEN)
            else Opt(ln("Berangkat ke ${tr(goal(a).label)}", "Travel to ${tr(goal(a).label)}"), "go:${a.def.id}", "F${goal(a).floor} · ${tr(a.def.title)} · ${a.progress}/${a.def.count}", col = BLUE)
        }
        val head = if (list.size > 1) ln("Dua jalan terbuka bersamaan, ${c.name}. Pilih mana yang kau tempuh lebih dulu.\n", "Two roads lie open at once, ${c.name}. Choose which one to walk first.\n") else ""
        val text = head + list.joinToString("\n") { a ->
            if (a.ready) ln("Luar biasa! \"${tr(a.def.title)}\" selesai. Terimalah hadiahmu.", "Splendid! \"${tr(a.def.title)}\" is done. Take your reward.")
            else ln("Tugasmu: ${tr(a.def.title)}. ${tr(a.def.description)}", "Your task: ${tr(a.def.title)}. ${tr(a.def.description)}")
        }
        return Reply(text, opts, toast)
    }

    /** Kabar wilayah yang baru terbuka karena quest utama lantai selesai. */
    private fun unlocked(old: CharacterState, now: CharacterState): String = when {
        !old.floorDone(3) && now.floorDone(3) -> ln(" · FLOOR 4 dan FLOOR 5 terbuka!", " · FLOOR 4 and FLOOR 5 are open!")
        !old.floorDone(6) && now.floorDone(6) -> ln(" · Kota gaib SARANJANA terbuka dan misi Kunci Lantai dimulai!", " · The hidden city SARANJANA is open and the Floor Key missions begin!")
        !old.floor6Open && now.floor6Open -> ln(" · FLOOR 6, kota yang hilang, terbuka!", " · FLOOR 6, the lost city, is open!")
        else -> ""
    }

    private fun keyText(id: String, c: CharacterState): String = if (!id.startsWith("key_")) "" else
        ln(" · Kunci Lantai ${c.floorKeys.size}/${CharacterState.KEYS_NEEDED}", " · Floor Keys ${c.floorKeys.size}/${CharacterState.KEYS_NEEDED}") +
            if (c.floorKeys.size >= CharacterState.KEYS_NEEDED) ln(" · FLOOR 7 terbuka!", " · FLOOR 7 is open!") else ""

    private fun rewardFull() = ln("Tas penuh. Kosongkan tas dulu, lalu ambil hadiahnya.", "Bag full. Free some space first, then take the reward.")

    private fun doneText(u: QuestUpdate): String {
        val lv = u.exp?.takeIf { it.levelsGained > 0 }?.let { " · LEVEL UP! LV ${it.newLevel}" }.orEmpty()
        return ln("Quest selesai: ", "Quest complete: ") + tr(u.quest.title) + " · " + reward(u.quest) + lv
    }

    // ---------------------------------------------------------------- pemberi quest sampingan, master job, Ksatria Hitam

    private suspend fun giver(repo: CharacterRepository, key: String, op: String, arg: String): Reply {
        var toast = ""
        when (op) {
            "q" -> return questPage(repo.now(), arg)
            "take" -> toast = repo.acceptSide(arg)?.let { tr(it) } ?: (ln("Quest diterima: ", "Quest accepted: ") + tr(SideQuests.get(arg)?.title ?: ""))
            "claim" -> toast = SideQuests.get(arg)?.takeIf { !repo.now().roomFor(emptyList(), it.rewardBag.keys) }?.let { rewardFull() }
                ?: repo.claimSide(arg)?.let { doneText(it) + keyText(arg, repo.now()) } ?: ln("Target belum tercapai.", "The goal is not met yet.")
            "drop" -> { repo.abandonSide(arg); toast = ln("Quest dibatalkan.", "Quest abandoned.") }
            "go" -> {
                val c = repo.now()
                val q = SideQuests.get(arg) ?: return Reply(close = true)
                return Reply(close = true, cmd = go(goal(ActiveQuest(q, c.sideQuests[arg] ?: 0, false)), arg))
            }
        }
        val master = JobTrials.masterByKey(key)
        if (master != null && op in CLASS_OPS) return classMaster(repo, op, arg)
        if (key == SideQuests.DARK_KNIGHT && op.startsWith("dk")) return darkKnight(repo, op, arg)
        val c = repo.now()
        if (key == SideQuests.DARK_KNIGHT && !secretFound(c)) return wanderer(c, op, arg)
        val board = key.startsWith("board_")
        if (master != null && master.cls != c.charClass) {
            val own = JobTrials.master(c.charClass)
            val where = areaOf(own.city)
            return Reply(
                ln("Aku hanya melatih ${master.cls.label}. Carilah master ${c.charClass.label}: ${tr(own.name)} di ${tr(where?.label ?: own.city)}.",
                    "I only train ${master.cls.label}s. Find the ${c.charClass.label} master, ${tr(own.name)}, in ${tr(where?.label ?: own.city)}."),
                listOfNotNull(where?.let { Opt(ln("Antar aku ke sana", "Take me there"), "goto:${it.name}", tr(it.label), col = BLUE) }), toast,
            )
        }
        if (op == "goto") return Reply(close = true, cmd = areaOf(arg)?.let { go(it) })
        val all = questsOf(key, c)
        val opts = ArrayList<Opt>()
        all.filter { it.id in c.sideQuests }.forEach { q ->
            val p = c.sideQuests[q.id] ?: 0
            val ok = p >= q.count
            opts += Opt((if (ok) "✔ " else "? ") + tr(q.title), "q:${q.id}", if (ok) ln("Selesai · ketuk untuk melapor", "Done · tap to report") else ln("Berjalan $p/${q.count}", "In progress $p/${q.count}"), col = if (ok) GREEN else BLUE)
        }
        all.filter { it.id !in c.sideQuests && it.id !in c.sideDone }.forEach { q ->
            val lock = when {
                q.needsFloor > 0 && !c.floorDone(q.needsFloor) -> ln("Terbuka setelah quest utama Floor ${q.needsFloor} selesai", "Opens after the Floor ${q.needsFloor} main quests")
                c.level < q.minLevel -> ln("Butuh LV ${q.minLevel}", "Needs LV ${q.minLevel}")
                q.requires != null && q.requires !in c.sideDone -> ln("Selesaikan dulu: ", "Finish first: ") + tr(SideQuests.get(q.requires)?.title ?: "")
                else -> ""
            }
            opts += Opt((if (lock.isEmpty()) "! " else "") + tr(q.title), "q:${q.id}", lock.ifEmpty { reward(q) }, on = lock.isEmpty(), col = if (lock.isEmpty()) AMBER else 0)
        }
        if (master != null) opts += Opt(ln("Naik kelas & cabang job", "Class advancement & branch"), "class", c.rankName, col = VIOLET)
        if (key == SideQuests.DARK_KNIGHT) opts += Opt("Secret Job · Black Knight", "dk", if (c.isSecretClass) c.className else ln("Ujian rahasia", "Secret trial"), col = VIOLET)
        val doneN = all.count { it.id in c.sideDone }
        val text = when {
            opts.isEmpty() -> ln("Semua permintaanku sudah kau selesaikan. Terima kasih, ${c.name}!", "You have finished everything I asked. Thank you, ${c.name}!")
            board -> ln("Pengumuman hari ini. Pilih tugas untuk melihat rinciannya.", "Today's notices. Pick a job to see the details.")
            else -> ln("Oh, ${c.name}! Kebetulan sekali, aku butuh bantuan.", "Oh, ${c.name}! What luck, I need some help.")
        } + ln("\nQuest aktif ${c.activeQuests.size}/${SideQuests.MAX_ACTIVE} · selesai $doneN/${all.size}", "\nActive quests ${c.activeQuests.size}/${SideQuests.MAX_ACTIVE} · done $doneN/${all.size}")
        return Reply(text, opts, toast)
    }

    private fun questPage(c: CharacterState, id: String): Reply {
        val q = SideQuests.get(id) ?: return Reply(close = true)
        val p = c.sideQuests[id]
        val a = ActiveQuest(q, p ?: 0, false)
        val head = "${tr(q.title)}\n${tr(q.description)}\n" + ln("Hadiah: ", "Reward: ") + reward(q) + if (p != null) ln("\nProgres: $p/${q.count}", "\nProgress: $p/${q.count}") else ""
        val opts = ArrayList<Opt>()
        when {
            p == null -> opts += Opt(ln("Terima quest", "Accept quest"), "take:$id", tr(goal(a).label), on = available(q, c) && c.activeQuests.size < SideQuests.MAX_ACTIVE, col = AMBER)
            p >= q.count -> opts += Opt(ln("Lapor & terima hadiah", "Report & claim reward"), "claim:$id", reward(q), col = GREEN)
            else -> {
                opts += Opt(ln("Antar aku ke lokasi", "Take me there"), "go:$id", tr(goal(a).label), col = BLUE)
                opts += Opt(ln("Batalkan quest", "Abandon quest"), "drop:$id", col = RED)
            }
        }
        opts += back()
        return Reply(head, opts)
    }

    /** Jalur kelas rahasia sudah pernah dipicu (quest pertama diterima, selesai, atau ujian sudah dimulai). */
    private fun secretFound(c: CharacterState) = c.secretStage > SecretClass.STAGE_NONE ||
        SideQuests.of(SideQuests.DARK_KNIGHT).any { it.id in c.sideQuests || it.id in c.sideDone }

    /**
     * Zarek sebagai pengembara biasa: obrolan tentang para pahlawan dan legenda para dewa. Tidak ada tanda atau pilihan yang
     * menyebut quest. Di akhir obrolan hanya ada panah kecil samar ([Reply.hint]) yang membuka pertanyaan rahasia.
     */
    private fun wanderer(c: CharacterState, op: String, arg: String): Reply {
        val bye = Opt(ln("Selamat tinggal", "Farewell"), "bye")
        val more = Opt(ln("Ceritakan yang lain", "Tell me something else"), "root")
        fun talk(id: String, text: String, vararg o: Opt) = if (arg == id) Reply(text, o.toList()) else null
        if (op == "bye") return Reply(close = true)
        if (op == "talk") {
            talk("hero", ln("\"Dulu ada panglima yang bersumpah tidak akan menikmati hidup sebelum Nusantara bersatu. Menurutmu, apa yang membuat namanya abadi?\"",
                "\"There was once a commander who swore to taste no pleasure until Nusantara was one. What do you think made his name eternal?\""),
                Opt(ln("Pedangnya", "His blade"), "talk:hero_a"), Opt(ln("Sumpahnya", "His oath"), "talk:hero_b"))?.let { return it }
            talk("hero_a", ln("\"Pedang bisa berkarat. Yang tersisa hanya janji yang ditepati. Banyak pahlawan jatuh karena lupa hal itu.\"",
                "\"Blades rust. Only a kept promise remains. Many heroes fell because they forgot that.\""), more, Opt(ln("Lalu siapa pahlawan terkuat?", "Then who was the strongest hero?"), "talk:hero_c"))?.let { return it }
            talk("hero_b", ln("\"Benar. Janji lebih tajam daripada baja. Kau mendengarkan dengan baik.\"", "\"Indeed. A promise is sharper than steel. You listen well.\""),
                more, Opt(ln("Lalu siapa pahlawan terkuat?", "Then who was the strongest hero?"), "talk:hero_c"))?.let { return it }
            talk("hero_c", ln("\"Yang terkuat tidak pernah tercatat. Ia menguasai lebih dari satu jalan, lalu menghilang bersama malam. Orang hanya ingat zirahnya yang hitam.\"",
                "\"The strongest was never written down. He mastered more than one path, then vanished with the night. People only recall his black armour.\""),
                Opt(ln("Ceritakan legenda para dewa", "Tell me the legends of the gods"), "talk:god"), Opt(ln("Cukup untuk hari ini", "Enough for today"), "talk:end"))?.let { return it }
            talk("god", ln("\"Di atas awan ada Kahyangan Dihyang. Para dewa memegang tujuh pecahan dunia: waktu, ingatan, dan lainnya. Apa yang akan kau minta kalau bertemu mereka?\"",
                "\"Above the clouds lies Kahyangan Dihyang. The gods hold seven fragments of the world: time, memory and more. What would you ask of them?\""),
                Opt(ln("Kekuatan", "Power"), "talk:god_a"), Opt(ln("Jawaban", "Answers"), "talk:god_b"), Opt(ln("Tidak ada", "Nothing"), "talk:god_c"))?.let { return it }
            talk("god_a", ln("\"Semua orang memintanya. Batara Kala menelan mereka lebih dulu, karena kekuatan tanpa waktu tidak ada gunanya.\"",
                "\"Everyone asks for that. Batara Kala swallows them first, for power without time is worthless.\""), more, Opt(ln("Cukup untuk hari ini", "Enough for today"), "talk:end"))?.let { return it }
            talk("god_b", ln("\"Bijak. Bima pun menyelam ke dasar samudra hanya untuk bertemu dirinya sendiri. Jawaban sering sekecil itu.\"",
                "\"Wise. Even Bima dived to the ocean floor only to meet himself. Answers are often that small.\""), more, Opt(ln("Cukup untuk hari ini", "Enough for today"), "talk:end"))?.let { return it }
            talk("god_c", ln("\"Ha! Itu jawaban yang paling ditakuti para dewa.\"", "\"Ha! That is the answer the gods fear most.\""), more, Opt(ln("Cukup untuk hari ini", "Enough for today"), "talk:end"))?.let { return it }
            talk("sea", ln("\"Laut menyimpan nama orang yang tidak pulang. Aku hanya memastikan ada yang masih mengingat mereka.\"",
                "\"The sea keeps the names of those who never came home. I only make sure someone still remembers them.\""), more, Opt(ln("Cukup untuk hari ini", "Enough for today"), "talk:end"))?.let { return it }
            if (arg == "end") return Reply(ln("\"Terima kasih sudah menemani pengembara ini bicara, ${c.name}. Jalanmu masih panjang. Selamat jalan.\"",
                "\"Thank you for keeping a wanderer company, ${c.name}. Your road is still long. Safe travels.\""), listOf(bye), hint = "whisper")
        }
        if (op == "whisper") return Reply(ln("Zarek menahan langkahmu. Suaranya berubah pelan.\n\"Tunggu. Cahaya yang terlalu terang membuat orang buta. Kalau satu-satunya jalan ke depan adalah kegelapan, apa yang kau lakukan?\"",
            "Zarek stops you. His voice drops low.\n\"Wait. Light that is too bright blinds people. If the only way forward is darkness, what do you do?\""),
            listOf(Opt(ln("Mencari obor", "Look for a torch"), "whisper_no"), Opt(ln("Berjalan bersamanya", "Walk with it"), "whisper_yes"), Opt(ln("Berbalik pulang", "Turn back home"), "whisper_no")))
        if (op == "whisper_no") return Reply(ln("\"Hm. Lupakan saja. Hanya ocehan pengembara.\"", "\"Hm. Never mind. Just a wanderer rambling.\""), listOf(bye))
        val first = SideQuests.of(SideQuests.DARK_KNIGHT).first()
        if (op == "whisper_yes") {
            if (c.level < first.minLevel) return Reply(ln("\"Matamu sudah melihatnya, tapi tubuhmu belum kuat. Kembalilah saat LV ${first.minLevel}.\"",
                "\"Your eyes have seen it, but your body is not ready. Come back at LV ${first.minLevel}.\""), listOf(bye))
            return Reply(ln("Bayangannya bergerak sendiri. Untuk sesaat kau melihat zirah hitam di balik jubahnya.\n\"Kalau begitu, buktikan. Jangan ceritakan ini pada siapa pun.\"",
                "His shadow moves on its own. For a moment you see black armour under his cloak.\n\"Then prove it. Speak of this to no one.\""),
                listOf(Opt(ln("Dengarkan permintaannya", "Hear his request"), "q:${first.id}", col = VIOLET), bye))
        }
        return Reply(ln("\"Oh, ${c.name}. Angin laut membawa banyak cerita hari ini. Mau duduk sebentar?\"", "\"Oh, ${c.name}. The sea wind carries many stories today. Care to sit a while?\""), listOf(
            Opt(ln("Siapa para pahlawan zaman dulu?", "Who were the heroes of old?"), "talk:hero"),
            Opt(ln("Ceritakan legenda para dewa", "Tell me the legends of the gods"), "talk:god"),
            Opt(ln("Apa yang kau cari di pelabuhan ini?", "What are you looking for in this harbour?"), "talk:sea"),
            Opt(ln("Cukup untuk hari ini", "Enough for today"), "talk:end"),
        ))
    }

    private suspend fun darkKnight(repo: CharacterRepository, op: String, arg: String): Reply {
        var toast = ""
        when (op) {
            "dkstart" -> repo.secretBegin(SecretClass.CODE)
            "dkquiz" -> {
                val (i, ans) = arg.split(".").map { it.toInt() }
                val q = SecretClass.quiz[i]
                if (ans != q.answer) return Reply(ln("\"Salah. Ulangi dari awal.\"", "\"Wrong. Start over.\""), listOf(Opt(ln("Ulangi ujian", "Retry the trial"), "dkask:0"), back()))
                if (i == SecretClass.quiz.lastIndex) repo.secretPassQuiz() else return ask(i + 1)
            }
            "dkask" -> return ask(arg.toInt())
            "dkpick" -> CharClass.entries.firstOrNull { it.name == arg }?.let { x ->
                // pemberitahuan sebelum memilih: untung dan ruginya
                val c = repo.now()
                val free = c.hybridRepick
                return Reply(ln(
                    "Black Knight - Hybrid ${c.charClass.label} + ${x.label}\n• EXP untuk naik level: 2x kelas biasa, jadi tumbuh lebih lambat\n• Poin mahir skill: 2,5x, juga untuk level yang sudah lewat\n• Skill dan perlengkapan dari kedua kelas\n• Duel satu lawan satu: damage dan tahanan naik mengikuti level (LV 100 +21%, LV 200 +51%)\n" + (if (free) "Pilihan ulang ini gratis dan hanya sekali." else "Biaya ${g(SecretClass.COST)} Gold. Pilihan ini tetap."),
                    "Black Knight - Hybrid ${c.charClass.label} + ${x.label}\n• EXP to level up: 2x a normal class, so you grow more slowly\n• Skill proficiency points: 2.5x, also for past levels\n• Skills and equipment of both classes\n• One-on-one duels: damage and resistance rise with your level (LV 100 +21%, LV 200 +51%)\n" + (if (free) "This new choice is free and can be made once." else "Costs ${g(SecretClass.COST)} Gold. This choice is permanent."),
                ), listOf(Opt(ln("Ya, ambil jalan ini", "Yes, take this path"), "dkok:${x.name}", col = VIOLET), Opt(ln("Pilih kelas lain", "Pick another class"), "dk")))
            }
            "dkok" -> {
                val again = repo.now().hybridRepick
                toast = repo.secretAwaken(CharClass.entries.filter { it.name == arg })?.let { tr(it) }
                    ?: if (again) ln("Kelas kedua sudah dipilih.", "Second class chosen.") else ln("KELAS RAHASIA BANGKIT! Skill Dark Requiem terbuka, poin mahir x2,5.", "SECRET JOB AWAKENED! Dark Requiem unlocked, proficiency points x2.5.")
            }
        }
        val c = repo.now()
        val chain = SideQuests.of(SideQuests.DARK_KNIGHT)
        val done = chain.count { it.id in c.sideDone }
        return when {
            c.hybridRepick -> Reply(
                ln("\"Tiga kelas terlalu berat untuk satu jiwa. Black Knight sekarang menggabungkan 2 kelas. Pilih kelas keduamu.\"", "\"Three classes are too heavy for one soul. A Black Knight now merges 2 classes. Choose your second.\""),
                CharClass.entries.filter { it != c.charClass }.map { Opt("${c.charClass.label} + ${it.label}", "dkpick:${it.name}", col = VIOLET) } + back(), toast,
            )
            c.secretStage >= SecretClass.STAGE_AWAKENED -> Reply(ln("Kegelapan tunduk padamu: ${c.className}.", "Darkness bows to you: ${c.className}."), listOf(back()), toast)
            c.secretStage == SecretClass.STAGE_NONE && done < chain.size -> Reply(ln("\"Selesaikan ketiga Special Story-ku ($done/${chain.size}). Setelah itu ujian terakhir menunggumu.\"", "\"Finish my three Special Stories ($done/${chain.size}). Then the last trial awaits.\""), listOf(back()), toast)
            c.secretStage == SecretClass.STAGE_NONE -> Reply(ln("\"Kau telah menaklukkan kegelapan Floor 1. Siap menghadapi ujian terakhir?\"", "\"You have conquered the darkness of Floor 1. Ready for the last trial?\""), listOf(Opt(ln("Terima ujian terakhir", "Accept the last trial"), "dkstart", col = VIOLET), back()))
            c.secretStage == SecretClass.STAGE_QUIZ -> ask(0)
            else -> {
                val ok = c.level >= SecretClass.MIN_LEVEL && c.col >= SecretClass.COST
                Reply(
                    ln("\"Kau lulus. Black Knight menggabungkan 2 kelas. Pilih kelas keduamu.\"", "\"You passed. A Black Knight merges 2 classes. Choose your second.\"") + "\nLV ${SecretClass.MIN_LEVEL} · ${g(SecretClass.COST)} Gold",
                    CharClass.entries.filter { it != c.charClass }.map { Opt("${c.charClass.label} + ${it.label}", "dkpick:${it.name}", on = ok, col = VIOLET) } + back(), toast,
                )
            }
        }
    }

    private fun ask(i: Int): Reply {
        val q = SecretClass.quiz[i]
        return Reply(ln("Ujian Ingatan Aincrad (${i + 1}/${SecretClass.quiz.size})\n", "Trial of Memory (${i + 1}/${SecretClass.quiz.size})\n") + tr(q.text), q.options.mapIndexed { k, o -> Opt(tr(o), "dkquiz:$i.$k") } + back())
    }

    // ---------------------------------------------------------------- guru kelas

    private val CLASS_OPS = setOf("class", "branch", "branchok", "adv", "scrolls", "scroll", "scrollinfo")

    private fun scrollPrice(s: ScrollSkill) = if (s.diamond > 0) "${g(s.diamond)} Diamond" else "${g(s.price)} Gold"

    /**
     * Toko gulungan skill langka. [arg] = "<tingkat atau kosong>.<1 = tampilkan juga kelas lain>".
     * Tanpa penyaring hanya gulungan untuk kelas karakter ini yang tampil.
     */
    private fun scrollList(c: CharacterState, arg: String, toast: String): Reply {
        val tier = ScrollTier.entries.firstOrNull { it.name == arg.substringBefore(".") }
        val all = arg.substringAfter(".", "") == "1"
        val list = ScrollSkill.entries.filter { !it.isJob && (!it.secret || it.name in c.learnedScrolls) && (all || it.scrollFor(c) || it.name in c.learnedScrolls) && (tier == null || it.tier == tier) }
            .sortedWith(compareBy({ !it.scrollFor(c) }, { it.path?.ordinal }, { it.tier?.ordinal }, { it.level }))
        val a = if (all) "1" else "0"
        val chips = listOf(Opt(ln("Semua", "All"), "scrolls:.$a", on = tier == null, col = BLUE)) +
            ScrollTier.entries.map { Opt(tr(it.label), "scrolls:${it.name}.$a", on = it == tier, col = it.color) } +
            Opt(ln("Kelas lain", "Other classes"), "scrolls:${tier?.name.orEmpty()}.${if (all) "0" else "1"}", on = all, col = GREEN)
        return Reply(
            ln("Gulungan skill langka, dari tingkat Bumi sampai God Tier. Tiap gulungan hanya bisa dipelajari kelasnya. God Tier hanya dijual dengan Diamond.", "Rare skill scrolls, from Earth tier to God Tier. Each scroll can only be learned by its own class. God Tier is sold for Diamonds only.") +
                "\n\n${g(c.col)} Gold · ${g(c.diamond)} Diamond",
            list.map { s ->
                val known = s.name in c.learnedScrolls
                val sub = when {
                    known -> ln("Sudah dipelajari", "Learned")
                    !s.scrollFor(c) -> "🔒 " + ln("Khusus ", "Only for ") + s.path?.who
                    else -> "LV ${s.level} · ${scrollPrice(s)}"
                }
                Opt("${s.label}  ·  ${tr(s.tier!!.label)}", "scrollinfo:${s.name}", sub, on = known || s.scrollFor(c), col = s.tier.color)
            } + back("class"), toast, chips = chips,
        )
    }

    private fun scrollPage(c: CharacterState, s: ScrollSkill): Reply {
        val known = s.name in c.learnedScrolls
        val why = when {
            known -> ln("Sudah dipelajari", "Learned")
            !s.scrollFor(c) -> ln("Khusus ", "Only for ") + s.path?.who
            c.level < s.level -> ln("Butuh LV ${s.level}", "Needs LV ${s.level}")
            s.diamond > c.diamond -> ln("Diamond tidak cukup", "Not enough Diamonds")
            s.price > c.col -> ln("Gold tidak cukup", "Not enough Gold")
            else -> ""
        }
        return Reply(
            "${s.label}\n${tr(s.tier!!.label)} · ${tr(s.path!!.label)} (${s.path.who})\n\n${tr(s.description)}\n\n" +
                ln("Damage", "Damage") + " x${s.multiplier} · CD ${s.cooldown.toInt()}s · MP ${s.mpCost} · LV ${s.level}",
            listOf(
                Opt(ln("Pelajari", "Learn"), "scroll:${s.name}", why.ifEmpty { scrollPrice(s) }, on = why.isEmpty(), col = s.tier.color),
                back("scrolls"),
            ),
        )
    }

    private suspend fun classMaster(repo: CharacterRepository, op: String, arg: String): Reply {
        var toast = ""
        when (op) {
            "branch" -> {
                val c = repo.now()
                val b = ClassBranch.get(arg) ?: return Reply(close = true)
                val change = c.chosenBranch != null
                val cost = if (change) ClassBranch.CHANGE_COST else 0L
                return Reply(
                    "${b.names.joinToString(" › ")} · ${tr(b.role.label)}\n${tr(b.summary)}\n" + ln("Pasif: ", "Passive: ") + tr(b.passive) + "\nSkill: ${b.skillName} · ${tr(b.skillDescription)}",
                    listOf(Opt(ln("Pilih cabang ini", "Choose this branch"), "branchok:${b.name}", if (cost > 0) "${g(cost)} Gold" else ln("Gratis", "Free"), on = b != c.chosenBranch && c.col >= cost, col = b.color), back("class")),
                )
            }
            "branchok" -> toast = repo.chooseBranch(arg)?.let { tr(it) } ?: (ln("Cabang dipilih: ", "Branch chosen: ") + ClassBranch.get(arg)?.names?.first())
            "adv" -> toast = repo.advanceClass()?.let { tr(it) } ?: (ln("Naik kelas! Kini kamu ", "Class up! You are now ") + repo.now().className)
            "scroll" -> toast = repo.buyScroll(arg)?.let { tr(it) } ?: (ln("Gulungan dipelajari: ", "Scroll learned: ") + ScrollSkill.get(arg)?.label)
        }
        val c = repo.now()
        if (op == "scrollinfo") ScrollSkill.get(arg)?.let { return scrollPage(c, it) }
        if (op == "scrolls" || op == "scroll") return scrollList(c, if (op == "scrolls") arg else "", toast)
        val next = c.classRank + 1
        val req = ClassRanks.requirements[next]
        val opts = ArrayList<Opt>()
        if (req != null) {
            val needBranch = c.classRank == 1 && c.chosenBranch == null
            val trial = JobTrials.passed(c, next)
            val nm = (c.chosenBranch ?: c.branch)?.names?.getOrNull(next - 2) ?: ClassRanks.name(c.charClass, next)
            val why = when {
                needBranch -> ln("Pilih cabang dulu", "Choose a branch first")
                !trial -> ln("Ujian Rank $next dari ", "Rank $next trial from ") + tr(JobTrials.master(c.charClass).name)
                else -> "LV ${req.first} · ${g(req.second)} Gold"
            }
            opts += Opt(ln("Naik kelas → $nm", "Advance → $nm"), "adv", why, on = !needBranch && trial && c.level >= req.first && c.col >= req.second, col = GREEN)
        }
        ClassBranch.of(c.charClass).forEach { b -> opts += Opt((if (b == (c.chosenBranch ?: c.branch)) "✔ " else "") + b.names.first(), "branch:${b.name}", "${tr(b.role.label)} · ${tr(b.summary)}", col = b.color) }
        opts += Opt(ln("Gulungan skill", "Skill scrolls"), "scrolls", col = BLUE)
        opts += back()
        return Reply("${if (c.isSecretClass) c.className else c.charClass.label} · ${c.rankName} (Rank ${c.classRank})\n" + ln("Kekuatanmu terus tumbuh, ${c.name}. Mari kita lihat.", "Your strength keeps growing, ${c.name}. Let us see."), opts, toast)
    }

    // ---------------------------------------------------------------- layanan kota

    private suspend fun role(repo: CharacterRepository, role: NpcRole, city: WorldArea, op: String, arg: String, input: String): Reply = when (role) {
        NpcRole.SMITH -> when (op) {
            "shop" -> desk("SHOP", "SMITH")
            "work" -> Reply(close = true, cmd = JSONObject().put("work", arg))
            else -> Reply(ln("Api tungkuku tidak pernah padam. Mau beli, memperkuat, atau menempa sendiri?", "My forge never goes cold. Buy, strengthen, or forge your own?"), listOf(
                Opt(ln("Beli perlengkapan", "Buy gear"), "shop"),
                Opt(ln("Enhance senjata dan zirah", "Enhance weapons and armour"), "work:ENHANCE", ln("+1 sampai +10", "+1 to +10"), col = AMBER),
                Opt(ln("Lebur perlengkapan", "Melt down gear"), "work:MELT", ln("Menjadi Poin Tempa", "Into Forge Points"), col = AMBER),
                Opt(ln("Tempa perlengkapan", "Forge gear"), "work:CRAFT", ln("Dari bahan hasil buruan", "From hunting materials"), col = AMBER),
                back()))
        }
        NpcRole.ALCHEMIST -> desk("SHOP", "ALCHEMIST")
        NpcRole.MERCHANT -> merchant(repo, op, arg, input)
        NpcRole.STABLE, NpcRole.PET -> stable(repo, op, arg)
        NpcRole.GUARD -> guard(op, arg, repo.now(), city)
        NpcRole.CLASS -> classMaster(repo, if (op == "root") "class" else op, arg).let { r -> if (op == "root" || op == "class") Reply(r.text, r.opts.filter { it.pick != "root" }, r.toast) else r }
        NpcRole.TELEPORT, NpcRole.AIRSHIP -> teleport(repo, city, op, arg)
        NpcRole.TAVERN -> tavern(repo, op, arg)
        NpcRole.BANK -> desk("STORE")
        NpcRole.AUCTION -> desk("AUCTION")
        NpcRole.MAIL -> mail(repo, op)
        NpcRole.TEMPLE -> temple(repo, op)
        else -> Reply(ln("Senang bertemu denganmu!", "Nice to meet you!"))
    }

    /** Buka jendela transaksi 3D (toko, gudang, lelang) menggantikan dialog. */
    private fun desk(mode: String, shop: String = "") = Reply(close = true, cmd = JSONObject().put("desk", mode).put("shop", shop))

    private suspend fun merchant(repo: CharacterRepository, op: String, arg: String, input: String): Reply {
        var toast = ""
        when (op) {
            "shop" -> return desk("SHOP", "MERCHANT")
            "auction" -> return desk("AUCTION")
            "code" -> return Reply(ln("Ketik kode kupon, lalu pilih jenisnya.", "Type a coupon code, then pick its kind."), RedeemKind.entries.map { Opt(ln("Tukar kode ${it.label}", "Redeem ${it.label} code"), "redeem:${it.name}", col = AMBER) } + back(), input = ln("Kode kupon", "Coupon code"))
            "redeem" -> toast = tr(repo.redeem(input, RedeemKind.entries.first { it.name == arg }))
        }
        val c = repo.now()
        return Reply(ln("Wah, ${c.name}! Mau jual hasil buruan atau lihat barang langka?", "Ah, ${c.name}! Selling your haul, or after something rare?"), listOf(
            Opt(ln("Beli & jual", "Buy & sell"), "shop", ln("Harga pedagang, langsung jadi Gold", "Merchant prices, paid at once"), col = AMBER),
            Opt(ln("Balai Lelang", "Auction House"), "auction", ln("Harga lebih tinggi, menunggu pembeli", "Better prices, but you wait for a buyer"), col = BLUE),
            Opt(ln("Tukar kode kupon", "Redeem a coupon code"), "code", col = VIOLET),
        ), toast)
    }

    private suspend fun stable(repo: CharacterRepository, op: String, arg: String): Reply {
        var toast = ""
        when (op) {
            "mountok" -> toast = repo.buyMount(arg)?.let { tr(it) } ?: (ln("Kamu mendapatkan ", "You got ") + tr(Mounts.get(arg)?.name ?: "") + "!")
            "petok" -> toast = repo.buyPet(arg)?.let { tr(it) } ?: ln("Pet baru bergabung!", "A new pet joined!")
            "evook" -> toast = repo.evolvePet(arg)?.let { tr(it) } ?: ln("EVOLUSI BERHASIL!", "EVOLUTION COMPLETE!")
            "gearok" -> toast = repo.buyPetGear(arg)?.let { tr(it) } ?: ln("Perlengkapan pet dibeli.", "Pet gear bought.")
        }
        val c = repo.now()
        return when (op) {
            "mounts", "mountok" -> Reply(ln("Makin tinggi tingkatnya, makin cepat. Puncaknya: Naga!", "The higher the grade, the faster. The peak: the Dragon!"), Mounts.all.map { m ->
                val own = m.id in c.ownedMounts
                val cost = if (m.diamondPrice > 0) "${g(m.diamondPrice)} Diamond" else "${g(m.price)} Gold"
                Opt(tr(m.name), "mountok:${m.id}", "★".repeat(m.grade) + " · +${(m.speedBonus * 100).toInt()}% · LV ${m.requiredLevel} · " + if (own) ln("Dimiliki", "Owned") else cost,
                    on = !own && c.level >= m.requiredLevel && (if (m.diamondPrice > 0) c.diamond >= m.diamondPrice else c.col >= m.price), col = Rarity.entries[(m.grade - 1).coerceIn(0, 4)].hex())
            } + back(), toast)
            "pets", "petok" -> Reply(ln("Pet ikut bertarung dan memberi buff atribut.", "Pets fight beside you and grant a stat buff."), Pets.all.map { d ->
                val own = d.id in c.pets
                Opt(tr(Pets.nameOf(d, c.pets[d.id] ?: PetProgress())), "petok:${d.id}", "${d.quality.label} · ATK ${Pets.attackOf(d, PetProgress())} · LV ${d.requiredLevel} · " + if (own) ln("Dimiliki", "Owned") else if (d.diamondPrice > 0) "${g(d.diamondPrice)} Diamond" else "${g(d.price)} Gold",
                    on = !own && c.level >= d.requiredLevel && (if (d.diamondPrice > 0) c.diamond >= d.diamondPrice else c.col >= d.price), col = d.quality.color)
            } + back(), toast)
            "evo", "evook" -> Reply(ln("Pet yang bisa berevolusi:", "Pets that can evolve:"), c.pets.mapNotNull { (id, p) -> Pets.get(id)?.let { it to p } }.map { (d, p) ->
                val r = Pets.evolveReq[p.stage + 1]
                Opt(tr(Pets.nameOf(d, p)), "evook:${d.id}", if (r == null) ln("Evolusi maksimal", "Fully evolved") else "→ ${tr(d.stages[p.stage])} · LV ${p.level}/${r.first} · ${g((r.second * d.quality.power).toLong())} Gold", on = r != null && p.level >= r.first, col = d.quality.color)
            } + back(), toast)
            "gear", "gearok" -> Reply(ln("Perlengkapan pet. Dipasang di panel TUNGGANG › Pet.", "Pet gear. Equip it in the RIDE › Pet panel."), PetGears.all.map { x ->
                val own = x.id in c.petGearOwned
                Opt(tr(x.name), "gearok:${x.id}", "${tr(x.slot.label)} · ${tr(x.description)} · LV ${x.requiredLevel} · " + if (own) ln("Dimiliki", "Owned") else "${g(x.price)} Gold", on = !own && c.level >= x.requiredLevel && c.col >= x.price, col = BLUE)
            } + back(), toast)
            else -> Reply(ln("Halo ${c.name}! Hewan-hewanku sedang semangat hari ini.", "Hello ${c.name}! My animals are lively today."), listOf(
                Opt(ln("Beli tunggangan", "Buy a mount"), "mounts", col = AMBER), Opt(ln("Beli pet", "Buy a pet"), "pets", col = AMBER),
                Opt(ln("Evolusi pet", "Evolve a pet"), "evo", col = VIOLET), Opt(ln("Perlengkapan pet", "Pet gear"), "gear", col = BLUE),
            ), toast)
        }
    }

    private fun bossArea(city: WorldArea) = when (city.floor) {
        2 -> WorldArea.LABYRINTH2
        3 -> WorldArea.LABYRINTH3
        4 -> WorldArea.LABYRINTH4
        5 -> WorldArea.LABYRINTH6
        6 -> WorldArea.LABYRINTH5
        else -> WorldArea.DUNGEON
    }

    private fun guard(op: String, arg: String, c: CharacterState, city: WorldArea): Reply = when (op) {
        "fight" -> Reply(close = true, cmd = JSONObject().put("arena", arg))
        "arena" -> Reply(ln("Pilih lawan di Colosseum. Kalah tidak mengurangi apa pun.", "Pick a Colosseum opponent. Losing costs nothing."), listOf(
            Opt(ln("Setara levelmu", "Your level"), "fight:0", "LV ${c.level}", col = GREEN), Opt(ln("Lebih kuat", "Stronger"), "fight:5", "LV ${c.level + 5}", col = AMBER),
            Opt(ln("Mimpi buruk", "Nightmare"), "fight:15", "LV ${c.level + 15}", col = RED), back(),
        ))
        "boss" -> Reply(close = true, cmd = go(bossArea(city)))
        "map" -> Reply(close = true, cmd = JSONObject().put("map", true))
        else -> Reply(ln("Salam, ${c.name}. Gerbang siap dibuka kapan pun.", "Greetings, ${c.name}. The gate opens whenever you wish."), listOf(
            Opt("Colosseum", "arena", ln("Lawan satu boss di arena", "Fight one boss in the arena"), col = RED), Opt(ln("Penguasa lantai · ", "Floor boss · ") + tr(bossArea(city).label), "boss", col = AMBER), Opt(ln("Buka peta dunia", "Open the world map"), "map", col = BLUE),
        ))
    }

    private suspend fun teleport(repo: CharacterRepository, city: WorldArea, op: String, arg: String): Reply {
        var toast = ""
        if (op == "warp") areaOf(arg)?.let { d ->
            val c = repo.now()
            val (lv, cost) = teleportReq(d)
            if (cityVisited(c, d) && c.level >= lv && c.col >= cost) {
                repo.addCol(-cost)
                return Reply(close = true, toast = "✦ ${tr(d.label)} · -${g(cost)} Gold", cmd = JSONObject().put("warp", d.name))
            }
            toast = ln("Belum bisa ke sana.", "You cannot go there yet.")
        }
        val c = repo.now()
        // tujuan dikelompokkan per lantai supaya daftarnya pendek; lantai sendiri tampil lebih dulu
        val shown = if (op == "floor") arg.toIntOrNull() ?: city.floor else city.floor
        val list = WorldArea.entries.filter { it.city && it.floor == shown && it != city && (it != WorldArea.SARANJANA || c.floorDone(6)) }.map { d ->
            val (lv, cost) = teleportReq(d)
            val seen = cityVisited(c, d)
            Opt("✦ " + tr(d.label), "warp:${d.name}", if (seen) "LV $lv · ${g(cost)} Gold" else ln("Belum ditemukan · datangi lewat gerbang", "Not discovered · walk through the gate"), on = seen && c.level >= lv && c.col >= cost, col = VIOLET)
        }
        val floors = WorldArea.entries.filter { it.city && it.floor != shown && floorOpen(c, it.floor) }.groupBy { it.floor }.map { (f, l) ->
            Opt("Floor $f", "floor:$f", l.joinToString(", ") { tr(it.label) }, col = BLUE)
        }
        return Reply(ln("Kristal ini menghubungkan semua kota dan desa yang pernah kau kunjungi. Kini: Floor $shown.", "This crystal links every city and village you have visited. Showing: Floor $shown."), list + floors, toast)
    }

    private suspend fun tavern(repo: CharacterRepository, op: String, arg: String): Reply {
        val now = System.currentTimeMillis()
        var toast = ""
        val id = arg.substringBefore("*")
        val name = Companions.get(id)?.name ?: ""
        when (op) {
            "hire" -> toast = repo.hireCompanion(id, arg.substringAfter("*").toInt(), now)?.let { tr(it) } ?: ln("$name bergabung dengan party!", "$name joined the party!")
            "own" -> toast = repo.buyCompanion(id, now)?.let { tr(it) } ?: ln("$name kini pengawal tetapmu.", "$name is now your permanent guard.")
            "call" -> toast = repo.recallCompanion(id, now)?.let { tr(it) } ?: ln("$name kembali ke party.", "$name is back in the party.")
            "rest" -> { repo.dismissCompanion(id); toast = ln("$name beristirahat.", "$name is resting.") }
            "up" -> toast = repo.upgradeCompanionGear(id, arg.substringAfter("*").toInt(), now)?.let { tr(it) } ?: ln("Perlengkapan $name naik tingkat.", "$name's gear improved.")
        }
        val c = repo.now()
        val active = c.activeCompanions(now)
        val d = Companions.get(id)
        if (d != null) {
            val owned = id in c.ownedCompanions
            val inP = id in active
            val full = active.size >= Companions.MAX
            val gear = c.gearOf(id)
            val o = ArrayList<Opt>()
            if (owned && !inP) o += Opt(ln("Panggil ke party", "Call to the party"), "call:$id", on = !full, col = GREEN)
            if (!owned) {
                o += Opt(ln("Sewa 1 jam", "Hire 1 hour"), "hire:$id*1", "${g(Companions.rentFee(c.level, 1))} Gold", on = (inP || !full) && c.level >= Companions.MIN_LEVEL, col = GREEN)
                o += Opt(ln("Sewa 24 jam", "Hire 24 hours"), "hire:$id*24", "${g(Companions.rentFee(c.level, 24))} Gold", on = (inP || !full) && c.level >= Companions.MIN_LEVEL, col = GREEN)
                o += Opt(ln("Jadikan pengawal tetap", "Make a permanent guard"), "own:$id", "${g(Companions.buyPrice(c.level))} Gold", on = c.level >= Companions.MIN_LEVEL, col = AMBER)
            }
            if (inP || owned) Companions.GEAR_SLOTS.forEachIndexed { i, l -> o += Opt("${tr(l)} +${gear[i]}", "up:$id*$i", if (gear[i] >= Companions.MAX_GEAR) "MAX" else "${g(Companions.gearCost(gear[i]))} Gold", on = gear[i] < Companions.MAX_GEAR, col = BLUE) }
            if (inP) o += Opt(ln("Istirahatkan", "Dismiss"), "rest:$id", col = RED)
            o += back()
            return Reply("${d.name} · ${tr(d.role.label)}\n${tr(d.title)}\n${tr(d.role.desc)}\n" + when {
                owned -> ln("Pengawal tetap", "Permanent guard")
                inP -> ln("Sewa, sisa ", "Hired, left ") + contractLeft(c.companionUntil[id] ?: now, now)
                else -> ln("Tersedia", "Available")
            }, o, toast)
        }
        return Reply(ln("Selamat datang di Kedai Petualang, ${c.name}! Party ${active.size}/${Companions.MAX}.", "Welcome to the Adventurers' Tavern, ${c.name}! Party ${active.size}/${Companions.MAX}.") + if (c.level < Companions.MIN_LEVEL) ln("\nButuh LV ${Companions.MIN_LEVEL} untuk merekrut.", "\nLV ${Companions.MIN_LEVEL} needed to recruit.") else "",
            Companions.all.map { x -> Opt(x.name + " · " + tr(x.role.label), "see:${x.id}", when { x.id in active -> ln("Di party", "In the party"); x.id in c.ownedCompanions -> ln("Pengawal tetap", "Permanent guard"); else -> tr(x.title) }, col = if (x.id in active) GREEN else BLUE) }, toast)
    }

    private suspend fun mail(repo: CharacterRepository, op: String): Reply {
        val day = java.time.LocalDate.now().toEpochDay()
        var toast = ""
        if (op == "open") toast = if (!repo.now().roomFor(emptyList(), listOf(BagItems.HP_POTION, BagItems.MP_POTION))) rewardFull() else repo.claimDailyMail(day)?.let { "+${g(it)} Gold · 5 HP Potion · 3 Ether" } ?: ln("Surat hari ini sudah diambil.", "Today's letter is already taken.")
        val c = repo.now()
        val got = c.mailDay == day
        return Reply(if (got) ln("Surat hari ini sudah kau buka. Kiriman berikutnya datang besok.", "You opened today's letter. The next one comes tomorrow.") else ln("Ada surat untukmu, ${c.name}!", "There is a letter for you, ${c.name}!"),
            if (got) emptyList() else listOf(Opt(ln("Buka surat harian", "Open the daily letter"), "open", "${g(2_000L + c.level * 60L)} Gold", col = AMBER)), toast)
    }

    private suspend fun temple(repo: CharacterRepository, op: String): Reply {
        val now = System.currentTimeMillis()
        var toast = ""
        var cmd: JSONObject? = null
        if (op == "bless") toast = repo.buyTempleBlessing(now, CityHooks.TEMPLE_COST)?.let { tr(it) } ?: run { cmd = JSONObject().put("heal", true); ln("Berkat Cahaya aktif 1 jam: EXP +10%, DEF +10%.", "Blessing of Light for 1 hour: EXP +10%, DEF +10%.") }
        if (op == "royal") toast = repo.claimRoyalBlessing(now, java.time.LocalDate.now().toEpochDay())?.let { tr(it) } ?: ln("Berkat harian aktif 2 jam: EXP, ATK, DEF +5%.", "Daily blessing for 2 hours: EXP, ATK, DEF +5%.")
        val c = repo.now()
        val left = ((c.templeUntil - now) / 60_000L).coerceAtLeast(0L)
        val free = c.royalDay != java.time.LocalDate.now().toEpochDay()
        return Reply(ln("Cahaya menyertaimu, ${c.name}.", "The Light be with you, ${c.name}.") + if (left > 0) ln("\nBerkat aktif: sisa $left menit.", "\nBlessing active: $left min left.") else "", listOf(
            Opt(ln("Berkat Cahaya", "Blessing of Light"), "bless", "${g(CityHooks.TEMPLE_COST)} Gold · EXP +10% · DEF +10% · HP & MP " + ln("penuh", "full"), on = c.col >= CityHooks.TEMPLE_COST, col = AMBER),
            Opt(ln("Berkat harian gratis", "Free daily blessing"), "royal", if (free) "EXP · ATK · DEF +5%" else ln("Sudah diambil hari ini", "Already taken today"), on = free, col = BLUE),
        ), toast, cmd)
    }
}
