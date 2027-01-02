package com.aincrad.launcher.ui.world

import com.aincrad.launcher.domain.model.sellPriceOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.aincrad.launcher.ui.world.field.drawPet
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.GoodKind
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.scoreFor
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.SkillUnlock
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.SaoAvatar
import com.aincrad.launcher.ui.components.AVATAR_ASPECT
import com.aincrad.launcher.ui.components.color
import com.aincrad.launcher.ui.components.displayName
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.SkillGlyph
import com.aincrad.launcher.ui.world.field.SkillGlyphIcon
import com.aincrad.launcher.ui.world.field.skillGlyph

private val WinShape = RoundedCornerShape(8.dp)
private val CellShape = RoundedCornerShape(5.dp)
private val WinBg = Brush.verticalGradient(listOf(Color(0xEB1F4E7A), Color(0xEB123150), Color(0xEB0C2238)))
private val TitleBg = Brush.horizontalGradient(listOf(Color(0xFF3F8FD0), Color(0xFF1E5E96), Color(0xFF173F66)))
private val Line = Color(0xFF7FC4F5)
private val Cell = Color(0x66091A2C)
private val Label = Color(0xFFB3DDFF)

/** Isi tas: equipment cadangan atau barang (potion/material). */
private sealed interface BagEntry {
    data class Gear(val item: ItemDef) : BagEntry
    data class Good(val id: String, val count: Int) : BagEntry
}

/**
 * Jendela status ringkas ala MMO klasik: "Character Information" + "Inventory".
 * Tidak menutup seluruh layar; dunia tetap terlihat di belakang.
 */
@Composable
fun SaoStatusWindows(
    character: CharacterState,
    playerName: String,
    onClose: () -> Unit,
    onAllocate: (StatType) -> Unit,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onDismount: () -> Unit,
    onEditAvatar: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onOptimize: () -> Unit = {},
    onSetPet: (String?) -> Unit = {},
    onSetMount: (String?) -> Unit = {},
    onEquipPetGear: (String, String, Boolean) -> Unit = { _, _, _ -> },
    page: Int = 0,
    onSetScrollSlot: (Int, String?) -> Unit = { _, _ -> },
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x40000000))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(8.dp)
                .fillMaxHeight(0.96f)
                .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (page == 0) Window("Info Karakter", Modifier.width(300.dp), onClose = { onPlaySound(SaoSfx.CLICK); onClose() }) {
                CharacterInfo(character, playerName, onAllocate = { onPlaySound(SaoSfx.CLICK); onAllocate(it) }, onEditAvatar = { onPlaySound(SaoSfx.CLICK); onEditAvatar() })
            }
            if (page <= 1) Window("Inventori", Modifier.width(330.dp), onClose = { onPlaySound(SaoSfx.CLICK); onClose() }) {
                Inventory(
                    character,
                    onEquip = { onPlaySound(SaoSfx.CLICK); onEquip(it) },
                    onUnequip = { onPlaySound(SaoSfx.CLICK); onUnequip(it) },
                    onDismount = { onPlaySound(SaoSfx.CLICK); onDismount() },
                    onPlaySound = onPlaySound,
                    onOptimize = { onPlaySound(SaoSfx.ALERT); onOptimize() },
                )
            }
            if (page == 4) Window("Atur Skill", Modifier.width(420.dp), onClose = { onPlaySound(SaoSfx.CLICK); onClose() }) {
                SkillSlotsPanel(character) { slot, id -> onPlaySound(SaoSfx.CLICK); onSetScrollSlot(slot, id) }
            }
            if (page in 2..3) Window(if (page == 2) "Pet" else "Tunggangan", Modifier.width(380.dp), onClose = { onPlaySound(SaoSfx.CLICK); onClose() }) {
                PetMountPanel(
                    character, if (page == 2) 0 else 1,
                    { onPlaySound(SaoSfx.CLICK); onSetPet(it) },
                    { onPlaySound(SaoSfx.CLICK); onSetMount(it) },
                    { pid, gid, on -> onPlaySound(SaoSfx.CLICK); onEquipPetGear(pid, gid, on) },
                )
            }
        }
    }
}

@Composable
private fun Window(title: String, modifier: Modifier, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(WinShape)
            .background(WinBg)
            .border(1.5.dp, Line, WinShape)
            // Tap di dalam jendela tidak menutup overlay
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(TitleBg)
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = SaoTypography.chip, color = Color.White, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x33FFFFFF))
                    .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(16.dp)) }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
            content = content,
        )
    }
}

@Composable
private fun SectionTab(text: String) {
    Text(
        text,
        style = SaoTypography.chip,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
            .background(Color(0xFF2B6CA6))
            .padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

@Composable
private fun InfoRow(label: String, value: String, valueColor: Color = Color.White) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SaoTypography.itemCaption, color = Label, modifier = Modifier.width(62.dp))
        Text(
            value,
            style = SaoTypography.chip,
            color = valueColor,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .clip(CellShape)
                .background(Cell)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun CharacterInfo(character: CharacterState, playerName: String, onAllocate: (StatType) -> Unit, onEditAvatar: () -> Unit) {
    SectionTab("INFO")
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
            .padding(6.dp),
    ) {
        Box(
            Modifier
                .width(78.dp)
                .height(120.dp)
                .clip(CellShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF6FB1E3), Color(0xFF2C5F8C))))
                .clickable(onClick = onEditAvatar),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Char3dModel(character.charClass, Modifier.fillMaxSize(), own = Char3dFrames.active, sex = character.look.gender) {
                SaoAvatar(character.displayLook, Modifier.width(112.dp * AVATAR_ASPECT).height(112.dp))
            }
            Icon(Icons.Filled.Edit, contentDescription = "Ubah avatar", tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(14.dp))
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            InfoRow("Nama", playerName)
            InfoRow("Level", "${character.level}  (${(character.expFraction * 100).toInt()}%)")
            InfoRow("Ras", character.race.label)
            InfoRow("Class", character.className)
            InfoRow("Tunggangan", character.mountDef?.name ?: "-")
            InfoRow("Gold", formatAmount(character.col), Color(0xFFFFD54F))
        }
    }
    Spacer(Modifier.height(6.dp))
    SectionTab("ATRIBUT")
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
            .padding(6.dp),
    ) {
        StatType.entries.chunked(1).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { st ->
                    val base = character.baseStats[st] ?: 0
                    val bonus = character.bonusOf(st)
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(st.displayName(), style = SaoTypography.itemCaption.copy(fontSize = 10.sp, letterSpacing = 0.3.sp), color = Label, modifier = Modifier.width(66.dp), maxLines = 1)
                        Text(
                            "$base" + if (bonus != 0) (if (bonus > 0) "+$bonus" else "$bonus") else "",
                            style = SaoTypography.chip,
                            color = if (bonus > 0) Color(0xFF9CFF9C) else Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CellShape)
                                .background(Cell)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                        if (character.statPoints > 0) {
                            Spacer(Modifier.width(3.dp))
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(CellShape)
                                    .background(Color(0xFFFFB300))
                                    .clickable { onAllocate(st) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.Add, contentDescription = "Tambah ${st.displayName()}", tint = Color.Black, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
        }
        Text(
            "Poin atribut: ${character.statPoints}",
            style = SaoTypography.chip,
            color = if (character.statPoints > 0) Color(0xFFFFD54F) else Label,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Color(0x33FFFFFF))
                .padding(vertical = 2.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    SectionTab("STATUS")
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
            .padding(6.dp),
    ) {
        val crit = 5 + character.totalOf(StatType.DEX)
        val speed = 100 + character.totalOf(StatType.AGI) + ((character.mountDef?.speedBonus ?: 0f) * 100).toInt()
        listOf(
            "Serangan" to "${character.attack}", "Pertahanan" to "${character.defense}",
            "HP maks" to "${character.maxHp}", "MP maks" to "${character.maxMp}",
            "Kritikal" to "$crit%", "Kecepatan" to "$speed%",
        ).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { (l, v) ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(l, style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Label, modifier = Modifier.width(70.dp), maxLines = 1)
                        Text(v, style = SaoTypography.chip, color = Color(0xFFFFF59D), modifier = Modifier.weight(1f).clip(CellShape).background(Cell).padding(horizontal = 5.dp))
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
        }
    }
    Spacer(Modifier.height(6.dp))
    SectionTab("BUFF ${character.buffs.size}/${character.buffSlots}")
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (i in 0 until 8) {
            val buff = character.buffs.getOrNull(i)
            val unlocked = i < character.buffSlots
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CellShape)
                    .background(if (buff != null) Color(buff.color).copy(alpha = 0.85f) else Cell)
                    .border(1.dp, Line.copy(alpha = if (unlocked) 0.6f else 0.2f), CellShape),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    buff != null -> Icon(Icons.Filled.Add, contentDescription = buff.name, tint = Color.Black.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
                    !unlocked -> Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(12.dp))
                }
            }
        }
    }
    character.buffs.forEach { b ->
        Text("• ${b.name}: ${b.description}", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.8f))
    }
    Text("Slot buff bertambah tiap 10 level.", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Label.copy(alpha = 0.7f))
}

private enum class InvTab(val label: String) { EQUIP("Equipment"), SKILL("Skill") }

@Composable
private fun Inventory(
    character: CharacterState,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onDismount: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onOptimize: () -> Unit,
) {
    var tab by remember { mutableStateOf(InvTab.EQUIP) }
    var bagTab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<BagEntry?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        InvTab.entries.forEach { t ->
            Text(
                t.label,
                style = SaoTypography.chip,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(if (tab == t) Color(0xFF2B6CA6) else Color(0x55203A55))
                    .clickable { onPlaySound(SaoSfx.CLICK); tab = t }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
    if (tab == InvTab.SKILL) {
        SkillList(character)
        return
    }
    com.aincrad.launcher.ui.components.OptimizeButton(character, Modifier.fillMaxWidth().padding(vertical = 4.dp), onOptimize)
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
            .padding(6.dp),
    ) {
        // Slot perlengkapan (sayap masih terkunci) dan tunggangan
        Column(Modifier.width(118.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val slots = EquipSlot.entries.filter { it != EquipSlot.WINGS }
            slots.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { slot ->
                        val item = character.equipped[slot]?.let { ItemCatalog.get(it) }
                        SlotCell(
                            modifier = Modifier.weight(1f),
                            item = item,
                            placeholder = slot.label,
                            onClick = { if (item != null) onUnequip(slot) },
                        )
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CellShape)
                    .background(Cell)
                    .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
                    .clickable { if (character.mount != null) onDismount() }
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Pets, contentDescription = null, tint = if (character.mount != null) Color(0xFFFFB74D) else Label.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(character.mountDef?.name ?: "Mount", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White, maxLines = 1)
            }
            Text("Ketuk slot untuk melepas.", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Label.copy(alpha = 0.7f))
        }
        Spacer(Modifier.width(6.dp))
        // Tas
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 0 until 4) {
                    val open = i < character.bagTabs
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (bagTab == i) Color(0xFF3F8FD0) else Color(0x55203A55))
                            .clickable(enabled = open) { bagTab = i }
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (open) Text("Bag${i + 1}", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White)
                        else Icon(Icons.Filled.Lock, contentDescription = "Terkunci", tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(12.dp))
                    }
                }
            }
            val equipped = character.equipped.values.toSet()
            val entries: List<BagEntry> =
                character.ownedItems.filter { it !in equipped }.mapNotNull { ItemCatalog.get(it) }.sortedByDescending { it.rarity.ordinal }.map { BagEntry.Gear(it) } +
                    character.bag.filter { it.value > 0 }.map { BagEntry.Good(it.key, it.value) }
            val perTab = 24
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CellShape)
                    .background(Color(0x33000000))
                    .padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (r in 0 until 6) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (c in 0 until 4) {
                            val idx = bagTab * perTab + r * 4 + c
                            val unlocked = idx < character.bagCapacity
                            val entry = if (unlocked) entries.getOrNull(idx) else null
                            val up = entry is BagEntry.Gear && entry.item.requiredLevel <= character.level &&
                                (character.equipped[entry.item.slot]?.let { ItemCatalog.get(it) }?.let { cur -> entry.item.scoreFor(character) > cur.scoreFor(character) } ?: true)
                            BagCell(Modifier.weight(1f), entry, unlocked, selected == entry && entry != null, up) {
                                if (entry != null) { onPlaySound(SaoSfx.CLICK); selected = entry }
                            }
                        }
                    }
                }
            }
            Text(
                "${entries.size.coerceAtMost(character.bagCapacity)}/${character.bagCapacity} slot" +
                    if (entries.size > character.bagCapacity) " · TAS PENUH" else "",
                style = SaoTypography.itemCaption.copy(fontSize = 10.sp),
                color = if (entries.size > character.bagCapacity) Color(0xFFFF8A80) else Label,
            )
        }
    }
    Text("Ketuk kotak untuk detail & perbandingan. ▲ = lebih baik dari yang dipakai.", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Label.copy(alpha = 0.7f))
    Spacer(Modifier.height(4.dp))
    // Detail item terpilih
    when (val sel = selected) {
        is BagEntry.Gear -> {
            val it = sel.item
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CellShape)
                    .background(Color(0xE6081626))
                    .border(1.dp, it.rarity.color(), CellShape)
                    .padding(8.dp),
            ) {
                Text(it.name, style = SaoTypography.chip, color = it.rarity.color())
                Text("${it.slot.label} · ${it.rarity.label}" + (if (it.tier > 0) " · Tier ${it.tier}" else ""), style = SaoTypography.itemCaption, color = Color.White)
                Text("Level limit: ${it.requiredLevel}", style = SaoTypography.itemCaption, color = if (character.level >= it.requiredLevel) Color.White else Color(0xFFFF8A80))
                com.aincrad.launcher.ui.components.GearCompare(character, it, character.equipped[it.slot]?.let { id -> ItemCatalog.get(id) }, Color(0xFFFFF59D), Label)
                Text("Harga jual: ${formatAmount(character.sellPriceOf(it))} Gold", style = SaoTypography.itemCaption, color = Label)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .clip(CellShape)
                        .background(if (character.level >= it.requiredLevel) Color(0xFF2E7D32) else Color.DarkGray)
                        .clickable(enabled = character.level >= it.requiredLevel) { onEquip(it.id); selected = null },
                    contentAlignment = Alignment.Center,
                ) { Text("PAKAI", style = SaoTypography.chip, color = Color.White) }
            }
        }
        is BagEntry.Good -> {
            val g = BagItems.get(sel.id)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CellShape)
                    .background(Color(0xE6081626))
                    .border(1.dp, Line, CellShape)
                    .padding(8.dp),
            ) {
                Text("${g?.name ?: sel.id}  x${sel.count}", style = SaoTypography.chip, color = Color.White)
                Text(g?.description.orEmpty(), style = SaoTypography.itemCaption, color = Label)
                Text("Harga jual: ${formatAmount(g?.sellPrice ?: 0)} / pcs", style = SaoTypography.itemCaption, color = Label)
            }
        }
        null -> Unit
    }
}

@Composable
private fun SlotCell(modifier: Modifier, item: ItemDef?, placeholder: String, onClick: () -> Unit) {
    Box(
        modifier
            .aspectRatio(1f)
            .clip(CellShape)
            .background(if (item != null) Brush.radialGradient(listOf(item.rarity.color().copy(alpha = 0.7f), Color(0xFF0B1B2E))) else Brush.linearGradient(listOf(Cell, Cell)))
            .border(1.dp, item?.rarity?.color() ?: Line.copy(alpha = 0.5f), CellShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (item != null) ItemIcon(item, Modifier.size(32.dp))
        else Text(placeholder, style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Label.copy(alpha = 0.5f))
    }
}

@Composable
private fun BagCell(modifier: Modifier, entry: BagEntry?, unlocked: Boolean, selected: Boolean, upgrade: Boolean, onClick: () -> Unit) {
    val border = when {
        selected -> Color.White
        entry is BagEntry.Gear -> entry.item.rarity.color()
        else -> Line.copy(alpha = if (unlocked) 0.4f else 0.15f)
    }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(CellShape)
            .background(if (unlocked) Cell else Color(0x99000000))
            .border(if (selected) 2.dp else 1.dp, border, CellShape)
            .clickable(enabled = entry != null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !unlocked -> Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White.copy(alpha = 0.25f), modifier = Modifier.size(12.dp))
            entry is BagEntry.Gear -> {
                ItemIcon(entry.item, Modifier.size(26.dp))
                if (upgrade) Text("▲", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color(0xFF66BB6A), modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp))
            }
            entry is BagEntry.Good -> {
                val g = BagItems.get(entry.id)
                val tint = when (entry.id) {
                    BagItems.HP_POTION -> Color(0xFFFF5277)
                    BagItems.MP_POTION -> Color(0xFF64B5F6)
                    else -> Color(0xFFA5D6A7)
                }
                Icon(if (g?.consumable == true) Icons.Filled.LocalDrink else Icons.Filled.Spa, contentDescription = g?.name, tint = tint, modifier = Modifier.size(22.dp))
                Text(
                    "${entry.count}",
                    style = SaoTypography.itemCaption.copy(fontSize = 9.sp),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ItemIcon(item: ItemDef, modifier: Modifier) {
    com.aincrad.launcher.ui.components.ItemArt(item, modifier)
}

@Composable
private fun SkillList(character: CharacterState) {
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line.copy(alpha = 0.5f), CellShape)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SkillUnlock.entries.forEach { sk ->
            val unlocked = character.skillUnlocked(sk)
            val glyph = when (sk) {
                SkillUnlock.CLASS -> character.charClass.skillGlyph()
                SkillUnlock.WHIRL -> SkillGlyph.SPIN
                SkillUnlock.FIRST_AID -> SkillGlyph.HEAL
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CellShape)
                    .background(if (unlocked) Cell else Color(0x66000000))
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(CellShape).background(Color(0xFF0B1B2E)), contentAlignment = Alignment.Center) {
                    SkillGlyphIcon(glyph, Modifier.size(26.dp))
                    if (!unlocked) Box(Modifier.fillMaxSize().background(Color(0xAA000000)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (sk == SkillUnlock.CLASS) character.basicSkillName else sk.label, style = SaoTypography.chip, color = if (unlocked) Color.White else Label.copy(alpha = 0.6f))
                    Text(
                        if (sk == SkillUnlock.CLASS) character.charClass.skillDescription else sk.description,
                        style = SaoTypography.itemCaption.copy(fontSize = 10.sp),
                        color = Label,
                    )
                }
                Text(if (unlocked) "AKTIF" else "LV ${sk.level}", style = SaoTypography.chip, color = if (unlocked) Color(0xFF9CFF9C) else Color(0xFFFFD54F))
            }
        }
        Text("Skill baru terbuka bertahap sesuai level.", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Label.copy(alpha = 0.7f))
    }
}



/** Pet & tunggangan milik pemain: status, buff, ganti/pakai. Beli & evolusi hanya di Kandang kota. */
@Composable
private fun PetMountPanel(
    character: CharacterState,
    initialTab: Int,
    onSetPet: (String?) -> Unit,
    onSetMount: (String?) -> Unit,
    onEquipGear: (String, String, Boolean) -> Unit,
) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var gearFor by remember { mutableStateOf<String?>(null) }
    var time by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { n -> time += (n - last) / 1e9f; last = n }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("PET", "TUNGGANGAN").forEachIndexed { i, t ->
            Text(
                t, style = SaoTypography.chip, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(if (tab == i) Color(0xFF2B6CA6) else Color(0x55203A55))
                    .clickable { tab = i }.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    // Catatan: jendela induk sudah bisa digulir; jangan pakai verticalScroll lagi di sini (crash)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (tab == 0) {
            val owned = com.aincrad.launcher.domain.model.Pets.all.filter { it.id in character.pets }
            if (owned.isEmpty()) Text("Belum punya pet. Beli di Kandang kota.", style = SaoTypography.itemCaption, color = Color.White)
            owned.forEach { def ->
                val p = character.pets[def.id] ?: com.aincrad.launcher.domain.model.PetProgress()
                val active = character.activePet == def.id
                val q = Color(def.quality.color)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(if (active) q.copy(alpha = 0.2f) else Color(0x33203A55))
                        .border(1.dp, q.copy(alpha = if (active) 1f else 0.5f), RoundedCornerShape(8.dp)).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.Canvas(Modifier.size(48.dp)) { drawPet(size.width / 2f, size.height * 0.92f, time, def, p.stage) }
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${com.aincrad.launcher.domain.model.Pets.nameOf(def, p)} · LV ${p.level}", style = SaoTypography.chip, color = q)
                        Text("${def.quality.label} · ${def.element.label} · Tahap ${p.stage}/3", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.8f))
                        Text("ATK ${character.petAttackOf(def, p)} · Buff ${def.buffStat.name} +${character.petBuffOf(def, p)}", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color(0xFFFFF59D))
                        // Equipment terpasang
                        val gear = character.petGearOf(def.id)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                            com.aincrad.launcher.domain.model.PetGearSlot.entries.forEach { slot ->
                                val g = gear.firstOrNull { it.slot == slot }
                                Text(
                                    g?.name ?: "+ ${slot.label}",
                                    style = SaoTypography.itemCaption.copy(fontSize = 9.sp),
                                    color = if (g != null) Color(0xFF80DEEA) else Color.White.copy(alpha = 0.5f),
                                    maxLines = 1,
                                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, if (g != null) Color(0xFF80DEEA) else Color(0x55FFFFFF), RoundedCornerShape(4.dp))
                                        .clickable { gearFor = if (gearFor == def.id) null else def.id }.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text("EXP ${p.exp}/${com.aincrad.launcher.domain.model.Pets.expToNext(p.level)}", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.White.copy(alpha = 0.6f))
                    }
                    Text(
                        if (active) "AKTIF" else "PAKAI", style = SaoTypography.chip,
                        color = if (active) Color(0xFF0B1424) else Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (active) q else Color(0x552B6CA6))
                            .clickable { onSetPet(if (active) null else def.id) }.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
 gearFor?.let { pid ->
                val pd = com.aincrad.launcher.domain.model.Pets.get(pid)
                Text("EQUIPMENT · ${pd?.name ?: ""}", style = SaoTypography.chip, color = Color(0xFF80DEEA), modifier = Modifier.padding(top = 4.dp))
                val ownedGear = com.aincrad.launcher.domain.model.PetGears.all.filter { it.id in character.petGearOwned }
                if (ownedGear.isEmpty()) Text("Belum punya equipment pet. Beli di Kandang kota (tab PET).", style = SaoTypography.itemCaption, color = Color.White)
                ownedGear.forEach { g ->
                    val on = g.id in character.petGearEquip[pid].orEmpty()
                    val other = character.petGearEquip.entries.firstOrNull { it.key != pid && g.id in it.value }?.key
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (on) Color(0x3380DEEA) else Color(0x22203A55)).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${g.slot.label}: ${g.name}", style = SaoTypography.chip, color = Color.White)
                            Text("ATK +${g.attack} · Buff +${g.buff}" + (other?.let { " · dipakai ${com.aincrad.launcher.domain.model.Pets.get(it)?.name}" } ?: ""), style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.7f))
                        }
                        Text(
                            if (on) "LEPAS" else "PAKAI", style = SaoTypography.chip, color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) Color(0x55E53935) else Color(0x552B6CA6))
                                .clickable { onEquipGear(pid, g.id, !on) }.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Text("Pet aktif ikut menyerang & memberi buff. Ketuk slot equipment untuk memasang. Beli pet/equipment & evolusi: Kandang di kota.", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.6f))
        } else {
            val owned = com.aincrad.launcher.domain.model.Mounts.all.filter { it.id in character.ownedMounts }
            if (owned.isEmpty()) Text("Belum punya tunggangan. Beli di Kandang kota.", style = SaoTypography.itemCaption, color = Color.White)
            owned.forEach { m ->
                val riding = character.mount == m.id
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(if (riding) Color(0x33FFB74D) else Color(0x33203A55))
                        .border(1.dp, if (riding) Color(0xFFFFB74D) else Color(0x5581D4FA), RoundedCornerShape(8.dp)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${"★".repeat(m.grade)} ${m.name}", style = SaoTypography.chip, color = Color.White)
                        Text("Kecepatan +${(m.speedBonus * 100).toInt()}% · ${m.description}", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.8f))
                    }
                    Text(
                        if (riding) "TURUN" else "NAIK", style = SaoTypography.chip,
                        color = if (riding) Color(0xFF0B1424) else Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (riding) Color(0xFFFFB74D) else Color(0x552B6CA6))
                            .clickable { onSetMount(if (riding) null else m.id) }.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}


/** Pasang/lepas/tukar skill gulungan di 3 slot. Pilih slot lalu ketuk skill. */
@Composable
private fun SkillSlotsPanel(character: CharacterState, onSet: (Int, String?) -> Unit) {
    var sel by remember { mutableIntStateOf(0) }
    val slots = character.scrollSlots
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("SLOT SKILL (maks 4)", style = SaoTypography.chip, color = Color(0xFF80DEEA))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            slots.forEachIndexed { i, sk ->
                val on = sel == i
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (on) Color(0x5580DEEA) else Color(0x33203A55))
                        .border(1.5.dp, if (on) Color(0xFF80DEEA) else Color(0x55FFFFFF), RoundedCornerShape(8.dp))
                        .clickable { sel = i }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("SLOT ${i + 1}", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.White.copy(alpha = 0.7f))
                    Text(sk?.label ?: "— kosong —", style = SaoTypography.chip.copy(fontSize = 11.sp), color = sk?.let { Color(it.element.color) } ?: Color.White.copy(alpha = 0.5f), maxLines = 1)
                    if (sk != null) Text("CD ${sk.cooldown.toInt()}s · MP ${sk.mpCost}", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.White.copy(alpha = 0.7f))
                    if (sk != null) Text("LEPAS", style = SaoTypography.chip.copy(fontSize = 10.sp), color = Color.White,
                        modifier = Modifier.padding(top = 3.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x55E53935)).clickable { onSet(i, null) }.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
        Text("SKILL JOB ${character.charClass.label.uppercase()} · ketuk untuk pasang di SLOT ${sel + 1}", style = SaoTypography.chip, color = Color(0xFFFFD54F), modifier = Modifier.padding(top = 4.dp))
        Text("Skill dasar: ${character.basicSkillName} (×${"%.2f".format(com.aincrad.launcher.domain.model.ClassRanks.basicMul(character.classRank))}, makin kuat tiap naik job)", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f))
        character.jobSkills.groupBy { it.rank }.toSortedMap().forEach { (rank, list) ->
            val open = character.classRank >= rank
            Text("RANK $rank" + if (open) "" else " · TERKUNCI (naik job dulu)", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = if (open) Color(0xFF80DEEA) else Color(0xFFFF8A80))
            list.forEach { sk ->
                val at = slots.indexOf(sk)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (at >= 0) Color(0x22FFD54F) else Color(0x22203A55))
                        .clickable(enabled = open) { onSet(sel, sk.name) }.padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(sk.element.color).copy(alpha = if (open) 1f else 0.3f)))
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${sk.label} · ${sk.element.label}", style = SaoTypography.chip, color = Color.White.copy(alpha = if (open) 1f else 0.45f))
                        Text("${sk.description} · CD ${sk.cooldown.toInt()}s · MP ${sk.mpCost}", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = if (open) 0.7f else 0.35f))
                    }
                    Text(
                        when { !open -> "🔒"; at >= 0 -> "SLOT ${at + 1}"; else -> "PASANG" },
                        style = SaoTypography.chip.copy(fontSize = 10.sp), color = if (at >= 0) Color(0xFFFFD54F) else Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(if (at >= 0 || !open) Color.Transparent else Color(0x552B6CA6)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Text("GULUNGAN DIPELAJARI · ketuk untuk pasang di SLOT ${sel + 1}", style = SaoTypography.chip, color = Color(0xFF80DEEA), modifier = Modifier.padding(top = 4.dp))
        val learned = com.aincrad.launcher.domain.model.ScrollSkill.entries.filter { it.name in character.learnedScrolls }
        if (learned.isEmpty()) Text("Belum ada. Beli gulungan skill di Guru Kelas kota.", style = SaoTypography.itemCaption, color = Color.White)
        learned.forEach { sk ->
            val at = slots.indexOf(sk)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (at >= 0) Color(0x2280DEEA) else Color(0x22203A55))
                    .clickable { onSet(sel, sk.name) }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(sk.element.color)))
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text("${sk.label} · ${sk.element.label}", style = SaoTypography.chip, color = Color.White)
                    Text("${sk.description} · CD ${sk.cooldown.toInt()}s · MP ${sk.mpCost}", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.7f))
                }
                Text(if (at >= 0) "SLOT ${at + 1}" else "PASANG", style = SaoTypography.chip.copy(fontSize = 10.sp), color = if (at >= 0) Color(0xFF80DEEA) else Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(if (at >= 0) Color.Transparent else Color(0x552B6CA6)).padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
        Text("Skill gulungan juga memberi buff elemen berbatas waktu (lihat di bawah minimap saat bertarung).", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
    }
}
