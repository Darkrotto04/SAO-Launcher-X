package com.aincrad.launcher.ui.world

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.ActiveQuest
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.QuestDef
import com.aincrad.launcher.domain.model.QuestType
import com.aincrad.launcher.domain.model.SideQuests
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.theme.SaoTypography

/** Panel quest diperkecil jadi tombol kecil (berlaku di kota & open world, tetap selama aplikasi berjalan). */
private var questMinimized by androidx.compose.runtime.mutableStateOf(false)

/** Kait dari UI ke ViewModel: dipanggil saat pemain berbicara dengan NPC (quest TEMUI / ANTAR / CARI). */
object QuestHooks {
    @Volatile var talk: ((String) -> Unit)? = null
    @Volatile var find: ((String) -> Unit)? = null
}

/** Rekrut / berhentikan anggota party NPC (Kedai Urbus); diisi ViewModel. */
object PartyHooks {
    /** Sewa / perpanjang (id, jam). */
    @Volatile var hire: ((String, Int) -> Unit)? = null
    @Volatile var buy: ((String) -> Unit)? = null
    @Volatile var recall: ((String) -> Unit)? = null
    @Volatile var dismiss: ((String) -> Unit)? = null
    /** Naikkan perlengkapan (id, slot). */
    @Volatile var upgrade: ((String, Int) -> Unit)? = null
}

/** Layanan NPC Archos Citadel (bank akun, surat harian, berkat kerajaan & kuil). Diisi ViewModel. */
object CityHooks {
    /** Saldo Brankas Akun (state Compose, diperbarui ViewModel). */
    var bankGold by androidx.compose.runtime.mutableLongStateOf(0L)
    @Volatile var deposit: ((Long) -> Unit)? = null
    @Volatile var withdraw: ((Long) -> Unit)? = null
    @Volatile var claimMail: (() -> Unit)? = null
    @Volatile var royalBlessing: (() -> Unit)? = null
    @Volatile var templeBlessing: (() -> Unit)? = null
    /** Biaya Berkat Kuil Cahaya (1 jam). */
    const val TEMPLE_COST = 3_000L
}

/** Kota tempat NPC target quest TEMUI/ANTAR berada ("elder" = Dawnhold). */
fun questTargetCity(def: QuestDef): WorldArea? {
    if (def.type != QuestType.MEET && def.type != QuestType.DELIVER) return null
    if (def.targetId == "elder") return WorldArea.TOWN
    val name = SideQuests.giver(def.targetId)?.city ?: return null
    return WorldArea.entries.firstOrNull { it.name == name }
}

/** Navigasi otomatis untuk quest: jalan ke area target, atau jalan ke NPC untuk melapor. */
sealed interface QuestNav {
    data class Hunt(val area: WorldArea, val monsterId: String? = null) : QuestNav
    data class Report(val questId: String, val city: WorldArea, val npcKey: String) : QuestNav
}

/** Area field tempat target quest. */
fun questTargetArea(def: QuestDef): WorldArea = when {
    def.type == QuestType.FIND -> com.aincrad.launcher.ui.world.field.FieldRegions.findSpots[def.targetId]?.first ?: WorldArea.PLAINS
    def.type == QuestType.MEET || def.type == QuestType.DELIVER -> questTargetCity(def) ?: WorldArea.TOWN
    def.giver == "fisher" && def.targetId == "slime" -> WorldArea.LAKE
    def.type == QuestType.GATHER && def.targetId == "ore" -> WorldArea.MINES
    def.targetId == "treant" && def.giver in setOf("miner", "ranger") -> WorldArea.RUINS
    else -> questArea(def.targetId, def.type)
}

/** Kota NPC pemberi quest; quest utama dilapor ke Tetua kota mana saja (default kota terakhir). */
fun questGiverCity(def: QuestDef, current: WorldArea): WorldArea {
    if (def.giver == "elder") return if (current.city) current else WorldArea.TOWN
    val name = SideQuests.giver(def.giver)?.city ?: return WorldArea.TOWN
    return WorldArea.entries.firstOrNull { it.name == name } ?: WorldArea.TOWN
}

fun questGiverName(def: QuestDef): String = SideQuests.giver(def.giver)?.name ?: "Tetua"

private val Amber = Color(0xFFFFB74D)
private val Done = Color(0xFF66BB6A)

/**
 * Panel quest kiri: bisa dilipat. Tiap quest bisa dibuka untuk detail, PERGI (jalan otomatis ke area),
 * LAPOR (jalan otomatis ke NPC pemberi) atau BATAL.
 */
@Composable
fun QuestTracker(
    character: CharacterState,
    modifier: Modifier = Modifier,
    width: Dp = 200.dp,
    onGo: (QuestDef) -> Unit,
    onReport: (QuestDef) -> Unit,
    onAbandon: (QuestDef) -> Unit,
) {
    val quests = character.activeQuests.sortedBy { it.category.ordinal }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    if (questMinimized) {
        // Mode kecil: hanya ikon bendera + jumlah, ketuk untuk membuka lagi (tidak menutupi joystick)
        val ready = quests.count { it.ready }
        Row(
            modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xCC0B1424))
                .border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(50))
                .clickable { questMinimized = false }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Flag, contentDescription = "Buka quest", tint = Amber, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("${quests.size}", style = SaoTypography.chip, color = Color.White)
            if (ready > 0) Text(" · $ready ✓", style = SaoTypography.chip, color = Done)
        }
        return
    }
    Column(
        modifier
            .width(width)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC0B1424))
            .border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Flag, contentDescription = null, tint = Amber, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("QUEST ${quests.size}/${SideQuests.MAX_ACTIVE}", style = SaoTypography.chip, color = Color.White, modifier = Modifier.weight(1f))
            val ready = quests.count { it.ready }
            if (ready > 0) Text("$ready siap", style = SaoTypography.itemCaption, color = Done)
            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = if (expanded) "Lipat" else "Buka", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            // Perkecil panel jadi ikon
            Icon(
                Icons.Filled.Remove, contentDescription = "Perkecil", tint = Color.White,
                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x33FFFFFF)).clickable { questMinimized = true },
            )
        }
        val shown = if (expanded) quests else quests.take(1)
        if (quests.isEmpty()) {
            Text("Tidak ada quest. Bicara dengan NPC bertanda ! di kota.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(8.dp))
        }
        Column(Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState())) {
            var lastCat: com.aincrad.launcher.domain.model.QuestCategory? = null
            shown.forEach { q ->
                if (expanded && q.category != lastCat) {
                    lastCat = q.category
                    Text(
                        q.category.label.uppercase(),
                        style = SaoTypography.chip.copy(fontSize = 10.sp),
                        color = Color(q.category.color),
                        modifier = Modifier.fillMaxWidth().background(Color(q.category.color).copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                QuestRow(q, openId == q.def.id, { openId = if (openId == q.def.id) null else q.def.id }, onGo, onReport, onAbandon)
            }
        }
    }
}

@Composable
private fun QuestRow(
    q: ActiveQuest,
    open: Boolean,
    onToggle: () -> Unit,
    onGo: (QuestDef) -> Unit,
    onReport: (QuestDef) -> Unit,
    onAbandon: (QuestDef) -> Unit,
) {
    val color = if (q.ready) Done else Amber
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (open) Color.White.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (q.category) {
                    com.aincrad.launcher.domain.model.QuestCategory.MAIN -> "◆ "
                    com.aincrad.launcher.domain.model.QuestCategory.SPECIAL -> "✦ "
                    else -> "• "
                },
                style = SaoTypography.chip.copy(fontSize = 11.sp),
                color = Color(q.category.color),
            )
            Text(
                q.def.title,
                style = SaoTypography.itemCaption.copy(fontSize = 11.sp),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (q.ready) "✓ ${q.def.count}/${q.def.count}" else "${q.progress}/${q.def.count}",
                style = SaoTypography.chip,
                color = color,
            )
        }
        if (!open && q.ready) Text("Selesai, lapor ke ${questGiverName(q.def)}", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Done)
        AnimatedVisibility(open) {
            Column {
                Text(q.def.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f))
                Text(q.category.label + " · Area: ${questTargetArea(q.def).label} · Pemberi: ${questGiverName(q.def)}", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.White.copy(alpha = 0.6f))
                val reward = buildString {
                    append("Hadiah: ${q.def.rewardExp} EXP, ${formatAmount(q.def.rewardCol)} Gold")
                    q.def.rewardItemId?.let { append(", ${ItemCatalog.get(it)?.name}") }
                    q.def.rewardBag.forEach { (id, n) -> append(", ${n}x ${BagItems.names[id]}") }
                }
                Text(reward, style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color(0xFFFFF59D))
                Spacer(Modifier.size(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (q.ready) TrackerButton("LAPOR", Done, Modifier.weight(1f)) { onReport(q.def) }
                    else TrackerButton("PERGI (AUTO)", Amber, Modifier.weight(1f)) { onGo(q.def) }
                    if (!q.main) TrackerButton("BATAL", Color.Gray, Modifier) { onAbandon(q.def) }
                }
                Spacer(Modifier.size(2.dp))
            }
        }
    }
}

@Composable
private fun TrackerButton(text: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text,
        style = SaoTypography.chip.copy(fontSize = 10.sp),
        color = Color.White,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.3f))
            .border(1.dp, color, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

/** Aksi quest untuk layar kota & dialog NPC. */
data class QuestActions(
    val onGo: (QuestDef) -> Unit = {},
    val onReport: (QuestDef) -> Unit = {},
    val onAbandon: (QuestDef) -> Unit = {},
    val onAccept: (String) -> Unit = {},
    val onClaimSide: (String) -> Unit = {},
)

/** Isi dialog NPC quest sampingan: daftar quest milik NPC ini dengan status & tombol. */
@Composable
internal fun SideQuestContent(key: String, character: CharacterState, actions: QuestActions) {
    // Master job hanya menguji class-nya sendiri
    val master = com.aincrad.launcher.domain.model.JobTrials.masterByKey(key)
    val list = if (master != null && master.cls != character.charClass) emptyList() else SideQuests.of(key)
    val activeCount = character.activeQuests.size
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        list.forEach { q ->
            val progress = character.sideQuests[q.id]
            val done = q.id in character.sideDone
            val ready = progress != null && progress >= q.count
            val lockedBy = q.requires?.takeIf { it !in character.sideDone }?.let { SideQuests.get(it)?.title }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, if (ready) Done else Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(q.category.label.uppercase(), style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color(q.category.color))
                    Text(q.title, style = SaoTypography.chip, color = Color.White)
                    Text(q.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f))
                    Text(
                        "Target ${q.count} · ${q.rewardExp} EXP · ${formatAmount(q.rewardCol)} Gold · LV ${q.minLevel}+",
                        style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color(0xFFFFF59D),
                    )
                }
                Spacer(Modifier.width(6.dp))
                when {
                    done -> Text("SELESAI ✓", style = SaoTypography.chip, color = Done)
                    ready -> TrackerButton("LAPOR", Done, Modifier) { actions.onClaimSide(q.id) }
                    progress != null -> Text("$progress/${q.count}", style = SaoTypography.chip, color = Amber)
                    lockedBy != null -> Text("Selesaikan\n\"$lockedBy\"", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.Gray, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    character.level < q.minLevel -> Text("LV ${q.minLevel}", style = SaoTypography.chip, color = Color.Gray)
                    activeCount >= SideQuests.MAX_ACTIVE -> Text("PENUH", style = SaoTypography.chip, color = Color.Gray)
                    else -> TrackerButton("AMBIL", Amber, Modifier) { actions.onAccept(q.id) }
                }
            }
        }
        Text("Quest aktif: $activeCount/${SideQuests.MAX_ACTIVE}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
    }
}
