package com.aincrad.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.Rarity
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private val CardShape = RoundedCornerShape(6.dp)
private val CellShape = RoundedCornerShape(4.dp)

fun Rarity.color(): Color = when (this) {
    Rarity.COMMON -> Color(0xFF9E9E9E)
    Rarity.RARE -> Color(0xFF29B6F6)
    Rarity.EPIC -> Color(0xFFAB47BC)
    Rarity.LEGENDARY -> Color(0xFFFF9800)
    Rarity.MYTH -> Color(0xFFFF5252)
    Rarity.GOD -> Color(0xFFFFF59D)
}

/**
 * Jendela Character Status ala SAO: figur + slot equipment, level/EXP/Col,
 * 6 stat dengan alokasi poin, dan pemilihan equipment.
 */
@Composable
fun SaoCharacterDialog(
    visible: Boolean,
    character: CharacterState,
    playerName: String,
    onDismiss: () -> Unit,
    onAllocateStat: (StatType) -> Unit,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onClaimDaily: () -> Unit,
    onEditAvatar: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    if (!visible) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CharacterContent(
            character = character,
            playerName = playerName,
            onClose = {
                onPlaySound(SaoSfx.CLICK)
                onDismiss()
            },
            onAllocateStat = {
                onPlaySound(SaoSfx.CLICK)
                onAllocateStat(it)
            },
            onEquip = {
                onPlaySound(SaoSfx.CLICK)
                onEquip(it)
            },
            onUnequip = {
                onPlaySound(SaoSfx.CLICK)
                onUnequip(it)
            },
            onClaimDaily = {
                onPlaySound(SaoSfx.CLICK)
                onClaimDaily()
            },
            onEditAvatar = {
                onPlaySound(SaoSfx.CLICK)
                onEditAvatar()
            },
            onShown = { onPlaySound(SaoSfx.MENU_OPEN) },
        )
    }
}

@Composable
fun CharacterContent(
    character: CharacterState,
    playerName: String,
    onClose: () -> Unit,
    onAllocateStat: (StatType) -> Unit,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onClaimDaily: () -> Unit,
    onEditAvatar: () -> Unit = {},
    onShown: () -> Unit = {},
) {
    val colors = SaoTheme.colors
    val config = LocalConfiguration.current
    val inPreview = LocalInspectionMode.current
    val appear = remember { Animatable(if (inPreview) 1f else 0f) }
    var openSlot by remember { mutableStateOf<EquipSlot?>(null) }

    LaunchedEffect(Unit) {
        onShown()
        appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 380f))
    }

    Column(
        modifier = Modifier
            .width((config.screenWidthDp * 0.94f).dp)
            .heightIn(max = (config.screenHeightDp * 0.9f).dp)
            .graphicsLayer {
                val p = appear.value
                alpha = p.coerceIn(0f, 1f)
                scaleX = 0.9f + 0.1f * p
                scaleY = 0.8f + 0.2f * p
            }
            .clip(CardShape)
            .background(if (colors.isDark) Color(0xFF0B0F14) else Color(0xFFEEF0F3))
            .background(Brush.verticalGradient(listOf(colors.panelBackground, colors.panelBackgroundAlt)))
            .border(1.dp, colors.panelBorder, CardShape),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(colors.alertHeaderStart, colors.alertHeaderEnd)))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("STATUS", style = SaoTypography.dialogTitle, color = colors.alertHeaderText, modifier = Modifier.weight(1f))
            Icon(
                Icons.Filled.Close,
                contentDescription = "Tutup",
                tint = colors.alertHeaderText,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(3.dp),
            )
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
        ) {
            // Figur + ringkasan
            Row(verticalAlignment = Alignment.Top) {
                CharacterFigure(
                    character = character,
                    selectedSlot = openSlot,
                    onSlotClick = { openSlot = if (openSlot == it) null else it },
                    modifier = Modifier.size(width = 130.dp, height = 190.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(playerName.uppercase(), style = SaoTypography.panelTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("LV ${character.level}", style = SaoTypography.itemTitle, color = colors.accent)
                    Text("${character.race.label} · ${character.charClass.label}".uppercase(), style = SaoTypography.itemCaption, color = colors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    GaugeBar(
                        label = "EXP",
                        fraction = character.expFraction,
                        text = "${character.exp} / ${character.expToNext}",
                        color = colors.accent,
                    )
                    Spacer(Modifier.height(6.dp))
                    GaugeBar("HP", 1f, "${character.maxHp}", SaoPalette.HpGreen)
                    Spacer(Modifier.height(6.dp))
                    GaugeBar("MP", 1f, "${character.maxMp}", colors.mpBar)
                    Spacer(Modifier.height(8.dp))
                    MiniStat("ATK", character.attack.toString())
                    MiniStat("DEF", character.defense.toString())
                    MiniStat("GOLD", com.aincrad.launcher.domain.model.formatAmount(character.col))
                    MiniStat("DIA", com.aincrad.launcher.domain.model.formatAmount(character.diamond))
                }
            }

            Spacer(Modifier.height(10.dp))
            DailyBonusRow(claimed = character.dailyBonusClaimedToday, onClaim = onClaimDaily)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CellShape)
                    .background(colors.fieldBackground)
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), CellShape)
                    .clickable(onClick = onEditAvatar)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("UBAH AVATAR / RAS / CLASS", style = SaoTypography.chip, color = colors.textPrimary)
                    Text(
                        "Pasif: ${character.race.passive}  ·  Skill: ${character.charClass.skillName}",
                        style = SaoTypography.itemCaption,
                        color = colors.textSecondary,
                        maxLines = 2,
                    )
                }
                Text("EDIT", style = SaoTypography.chip, color = colors.accent)
            }

            // Stat
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Attributes", Modifier.weight(1f))
                Text(
                    text = "POINTS ${character.statPoints}",
                    style = SaoTypography.chip,
                    color = if (character.statPoints > 0) colors.accent else colors.textSecondary,
                )
            }
            Spacer(Modifier.height(6.dp))
            StatType.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { stat ->
                        StatCell(
                            stat = stat,
                            base = character.baseStats[stat] ?: 0,
                            bonus = character.bonusOf(stat),
                            canAdd = character.statPoints > 0,
                            onAdd = { onAllocateStat(stat) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // Equipment
            Spacer(Modifier.height(8.dp))
            SectionTitle("Equipment")
            Spacer(Modifier.height(6.dp))
            EquipSlot.entries.forEach { slot ->
                val item = character.equipped[slot]?.let { com.aincrad.launcher.domain.model.ItemCatalog.get(it) }
                EquipRow(
                    slot = slot,
                    item = item,
                    expanded = openSlot == slot,
                    onClick = { openSlot = if (openSlot == slot) null else slot },
                )
                AnimatedVisibility(
                    visible = openSlot == slot,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    ItemPicker(
                        items = character.ownedFor(slot),
                        equippedId = character.equipped[slot],
                        level = character.level,
                        onEquip = onEquip,
                        onUnequip = { onUnequip(slot) },
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "EXP: login SAO World (bonus harian), Hunt monster di SAO World, dan membuka aplikasi (+2, maks 100/hari).",
                style = SaoTypography.itemCaption,
                color = colors.textSecondary,
            )
        }
    }
}

/** Figur karakter orisinal (siluet sederhana) dengan penanda slot equipment. */
@Composable
private fun CharacterFigure(
    character: CharacterState,
    selectedSlot: EquipSlot?,
    onSlotClick: (EquipSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .clip(CellShape)
            .background(colors.fieldBackground)
            .border(1.dp, colors.accent.copy(alpha = 0.35f), CellShape),
    ) {
        SaoAvatar(
            look = character.look,
            accent = colors.accent,
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = maxHeight * 0.92f * AVATAR_ASPECT, height = maxHeight * 0.92f),
        )

        // Posisi slot relatif terhadap figur (x, y dalam fraksi).
        val positions = mapOf(
            EquipSlot.HEAD to (0.5f to 0.05f),
            EquipSlot.WEAPON to (0.12f to 0.5f),
            EquipSlot.SHIELD to (0.88f to 0.5f),
            EquipSlot.ARMOR to (0.5f to 0.42f),
            EquipSlot.ACCESSORY to (0.85f to 0.2f),
            EquipSlot.BOOTS to (0.5f to 0.86f),
        )
        val dot = 22.dp
        positions.forEach { (slot, pos) ->
            val itemId = character.equipped[slot]
            val rarity = itemId?.let { com.aincrad.launcher.domain.model.ItemCatalog.get(it)?.rarity }
            val selected = selectedSlot == slot
            Box(
                modifier = Modifier
                    .offset(x = maxWidth * pos.first - dot / 2, y = maxHeight * pos.second - dot / 2)
                    .size(dot)
                    .clip(CircleShape)
                    .background(if (itemId != null) (rarity?.color() ?: colors.accent).copy(alpha = 0.85f) else colors.buttonIdle)
                    .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else Color.White.copy(alpha = 0.8f), CircleShape)
                    .clickable { onSlotClick(slot) },
                contentAlignment = Alignment.Center,
            ) {
                Text(slot.label.first().toString(), style = SaoTypography.itemCaption, color = Color.White)
            }
        }
    }
}

@Composable
private fun GaugeBar(label: String, fraction: Float, text: String, color: Color) {
    val colors = SaoTheme.colors
    Column {
        Row {
            Text(label, style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.weight(1f))
            Text(text, style = SaoTypography.itemCaption, color = colors.textPrimary)
        }
        Spacer(Modifier.height(2.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(7.dp),
        ) {
            val path = hudBarPath(size, slantRatio = 1.2f)
            drawPath(path, colors.hudBarTrack)
            drawRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
            drawPath(path, colors.panelBorder.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    val colors = SaoTheme.colors
    Row(Modifier.padding(vertical = 1.dp)) {
        Text(label, style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.width(36.dp))
        Text(value, style = SaoTypography.chip, color = colors.textPrimary)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val colors = SaoTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 12.dp)
                .background(colors.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), style = SaoTypography.sectionLabel, color = colors.textSecondary)
    }
}

@Composable
private fun DailyBonusRow(claimed: Boolean, onClaim: () -> Unit) {
    val colors = SaoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CellShape)
            .background(if (claimed) colors.fieldBackground else colors.accent.copy(alpha = 0.18f))
            .border(1.dp, colors.accent.copy(alpha = if (claimed) 0.25f else 0.8f), CellShape)
            .clickable(enabled = !claimed, onClick = onClaim)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("DAILY LOGIN BONUS", style = SaoTypography.chip, color = colors.textPrimary)
            Text("+50 EXP  ·  +100 GOLD", style = SaoTypography.itemCaption, color = colors.textSecondary)
        }
        Text(
            text = if (claimed) "CLAIMED" else "CLAIM",
            style = SaoTypography.chip,
            color = if (claimed) colors.textSecondary else colors.accent,
        )
    }
}

@Composable
private fun StatCell(
    stat: StatType,
    base: Int,
    bonus: Int,
    canAdd: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    Row(
        modifier = modifier
            .clip(CellShape)
            .background(colors.fieldBackground)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stat.short, style = SaoTypography.chip, color = colors.textSecondary, modifier = Modifier.width(32.dp))
        Text("${(base + bonus).coerceAtLeast(1)}", style = SaoTypography.itemTitle, color = colors.textPrimary)
        if (bonus != 0) {
            Text(
                if (bonus > 0) " +$bonus" else " $bonus",
                style = SaoTypography.itemCaption,
                color = if (bonus > 0) SaoPalette.HpGreen else SaoPalette.CancelRed,
            )
        }
        Spacer(Modifier.weight(1f))
        if (canAdd) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah ${stat.label}", tint = colors.textOnAccent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EquipRow(slot: EquipSlot, item: ItemDef?, expanded: Boolean, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CellShape)
            .background(if (expanded) colors.itemPressed else colors.fieldBackground)
            .border(1.dp, if (expanded) colors.accent else colors.separator, CellShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(slot.label.uppercase(), style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.width(78.dp))
        if (item != null) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(item.rarity.color()),
            )
            Spacer(Modifier.width(6.dp))
            Text(item.name, style = SaoTypography.itemTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        } else {
            Text("— Empty —", style = SaoTypography.itemTitle, color = colors.textSecondary, modifier = Modifier.weight(1f))
        }
        Text(if (expanded) "▲" else "▼", style = SaoTypography.itemCaption, color = colors.accent)
    }
}

@Composable
private fun ItemPicker(
    items: List<ItemDef>,
    equippedId: String?,
    level: Int,
    onEquip: (String) -> Unit,
    onUnequip: () -> Unit,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 4.dp),
    ) {
        if (items.isEmpty()) {
            Text("Belum punya item untuk slot ini.", style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(6.dp))
        }
        items.forEach { item ->
            val equipped = item.id == equippedId
            val locked = level < item.requiredLevel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .clip(CellShape)
                    .background(if (equipped) colors.accent.copy(alpha = 0.2f) else Color.Transparent)
                    .clickable(enabled = !equipped) { onEquip(item.id) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = SaoTypography.chip, color = if (locked) colors.textSecondary else item.rarity.color())
                    Text(itemSummary(item), style = SaoTypography.itemCaption, color = colors.textSecondary, maxLines = 2)
                }
                Text(
                    text = when {
                        equipped -> "EQUIPPED"
                        locked -> "LV ${item.requiredLevel}"
                        else -> "EQUIP"
                    },
                    style = SaoTypography.itemCaption,
                    color = if (equipped || !locked) colors.accent else colors.textSecondary,
                )
            }
        }
        if (equippedId != null) {
            Text(
                text = "LEPAS EQUIPMENT",
                style = SaoTypography.chip,
                color = SaoPalette.CancelRed,
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .clip(CellShape)
                    .clickable(onClick = onUnequip)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

private fun itemSummary(item: ItemDef): String {
    val parts = buildList {
        add(item.rarity.label)
        if (item.attack > 0) add("ATK +${item.attack}")
        if (item.defense > 0) add("DEF +${item.defense}")
        item.bonus.forEach { (stat, v) -> add("${stat.short} +$v") }
    }
    return parts.joinToString("  ·  ")
}
