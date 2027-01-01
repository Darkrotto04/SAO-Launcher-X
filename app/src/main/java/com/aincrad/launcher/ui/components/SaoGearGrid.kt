package com.aincrad.launcher.ui.components

import com.aincrad.launcher.domain.model.sellPriceOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.bestLoadout
import com.aincrad.launcher.domain.model.canUse
import com.aincrad.launcher.domain.model.jobLabel
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.domain.model.scoreFor
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.SkillGlyph
import com.aincrad.launcher.ui.world.field.SkillGlyphIcon

private val GridShape = RoundedCornerShape(10.dp)
val GearUp = Color(0xFF66BB6A)
val GearDown = Color(0xFFEF5350)

/** Gambar item: senjata/perisai memakai glyph, lainnya ikon slot berwarna kualitas. */
@Composable
fun GearIcon(item: ItemDef, modifier: Modifier) {
    com.aincrad.launcher.ui.components.ItemArt(item, modifier)
}

/** Satu baris perbandingan: nilai item terpilih dan selisihnya terhadap item yang sedang dipakai. */
@Composable
private fun CompareRow(label: String, value: Int, diff: Int?, text: Color, muted: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SaoTypography.itemCaption, color = muted, modifier = Modifier.weight(1f))
        Text("+$value", style = SaoTypography.chip, color = text)
        if (diff != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    diff > 0 -> "▲ $diff"
                    diff < 0 -> "▼ ${-diff}"
                    else -> "= 0"
                },
                style = SaoTypography.chip,
                color = when {
                    diff > 0 -> GearUp
                    diff < 0 -> GearDown
                    else -> muted
                },
                modifier = Modifier.width(52.dp),
            )
        }
    }
}

/**
 * Detail item + perbandingan dengan item di slot yang sama yang sedang dipakai.
 * ▲ hijau = lebih tinggi, ▼ merah = lebih rendah.
 */
@Composable
fun GearCompare(character: CharacterState, item: ItemDef, current: ItemDef?, text: Color, muted: Color) {
    val compare = current != null && current.id != item.id
    fun d(a: Int, b: Int) = if (compare) a - b else null
    if (item.attack > 0 || (compare && current!!.attack > 0)) CompareRow("Serangan", item.attack, d(item.attack, current?.attack ?: 0), text, muted)
    if (item.defense > 0 || (compare && current!!.defense > 0)) CompareRow("Pertahanan", item.defense, d(item.defense, current?.defense ?: 0), text, muted)
    val stats = StatType.entries.filter { (item.bonus[it] ?: 0) > 0 || (compare && (current!!.bonus[it] ?: 0) > 0) }
    stats.forEach { st ->
        val a = item.bonus[st] ?: 0
        CompareRow(st.displayName(), a, d(a, current?.bonus?.get(st) ?: 0), text, muted)
    }
    val verdict = when {
        current == null -> "Slot ${item.slot.displayName()} kosong: item ini menambah kekuatan." to GearUp
        current.id == item.id -> "Sedang dipakai." to muted
        item.scoreFor(character) > current.scoreFor(character) -> "Lebih kuat dari ${current.name} (skor +${item.scoreFor(character) - current.scoreFor(character)})." to GearUp
        item.scoreFor(character) < current.scoreFor(character) -> "Lebih lemah dari ${current.name} (skor ${item.scoreFor(character) - current.scoreFor(character)})." to GearDown
        else -> "Setara dengan ${current.name}." to muted
    }
    Spacer(Modifier.height(4.dp))
    Text(verdict.first, style = SaoTypography.itemCaption, color = verdict.second)
}

/** Tombol Optimize: memakai item terbaik yang dimiliki di tiap slot. */
@Composable
fun OptimizeButton(character: CharacterState, modifier: Modifier = Modifier, onOptimize: () -> Unit) {
    val best = character.bestLoadout()
    val changes = best.count { (slot, item) -> character.equipped[slot] != item.id }
    Row(
        modifier
            .clip(GridShape)
            .background(if (changes > 0) Brush.horizontalGradient(listOf(Color(0xFF2E7D32), Color(0xFF43A047))) else Brush.horizontalGradient(listOf(Color(0x33808080), Color(0x33808080))))
            .clickable(enabled = changes > 0, onClick = onOptimize)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (changes > 0) "OPTIMIZE · $changes item lebih baik" else "SUDAH OPTIMAL",
            style = SaoTypography.chip,
            color = Color.White,
        )
    }
}

/** Sel kotak item. */
@Composable
fun GearCell(item: ItemDef?, selected: Boolean, label: String?, modifier: Modifier, upgrade: Boolean = false, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    val rc = item?.rarity?.color()
    Box(
        modifier
            .aspectRatio(1f)
            .clip(GridShape)
            .background(
                if (rc != null) Brush.radialGradient(listOf(rc.copy(alpha = 0.45f), Color(0xFF0B1B2E)))
                else Brush.linearGradient(listOf(colors.separator.copy(alpha = 0.18f), colors.separator.copy(alpha = 0.18f))),
            )
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else rc ?: colors.separator.copy(alpha = 0.4f), GridShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (item != null) GearIcon(item, Modifier.fillMaxWidth(0.62f).aspectRatio(1f))
        else if (label != null) Text(label, style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = colors.textSecondary)
        if (upgrade) {
            Text(
                "▲",
                style = SaoTypography.chip.copy(fontSize = 11.sp),
                color = GearUp,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 1.dp),
            )
        }
    }
}

/**
 * Inventori kotak-kotak untuk panel status: slot terpasang di atas, tas di bawah.
 * Ketuk kotak → detail + perbandingan, lalu PAKAI / LEPAS. Ada tombol Optimize.
 */
@Composable
fun GearInventoryGrid(
    character: CharacterState,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onOptimize: () -> Unit,
    /** Jumlah kolom tas; di bawah 6 slot terpasang dibagi dua baris. */
    cols: Int = 6,
) {
    val colors = SaoTheme.colors
    var selectedId by remember { mutableStateOf<String?>(null) }
    var selectedSlot by remember { mutableStateOf<EquipSlot?>(null) }
    val equippedItems = character.equipped.mapNotNull { (s, id) -> ItemCatalog.get(id)?.let { s to it } }.toMap()
    val bag = character.ownedItems
        .filter { it !in character.equipped.values }
        .mapNotNull { ItemCatalog.get(it) }
        .sortedWith(compareBy<ItemDef> { it.slot.ordinal }.thenByDescending { it.scoreFor(character) })

    OptimizeButton(character, Modifier.fillMaxWidth(), onOptimize)
    Spacer(Modifier.height(8.dp))
    Text("TERPASANG", style = SaoTypography.itemCaption, color = colors.textSecondary)
    Spacer(Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EquipSlot.entries.chunked(if (cols < 6) 3 else 6).forEach { part ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                part.forEach { slot ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        GearCell(equippedItems[slot], selectedSlot == slot && selectedId == null, slot.displayName().take(6), Modifier.fillMaxWidth()) {
                            selectedSlot = slot
                            selectedId = null
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("TAS · ${bag.size} item", style = SaoTypography.itemCaption, color = colors.textSecondary)
    Spacer(Modifier.height(4.dp))
    val rows = maxOf(2, (bag.size + cols - 1) / cols)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until cols) {
                    val item = bag.getOrNull(r * cols + c)
                    val cur = item?.let { equippedItems[it.slot] }
                    GearCell(
                        item = item,
                        selected = item != null && item.id == selectedId,
                        label = null,
                        modifier = Modifier.weight(1f),
                        upgrade = item != null && item.requiredLevel <= character.level && character.canUse(item) && (cur == null || item.scoreFor(character) > cur.scoreFor(character)),
                    ) {
                        if (item != null) {
                            selectedId = item.id
                            selectedSlot = item.slot
                        }
                    }
                }
            }
        }
    }
    // Detail item terpilih
    val shown: ItemDef? = selectedId?.let { ItemCatalog.get(it) } ?: selectedSlot?.let { equippedItems[it] }
    if (shown != null) {
        val wornAt = character.equipped.entries.firstOrNull { it.value == shown.id }?.key
        val isEquipped = wornAt != null
        val wrongJob = !character.canUse(shown)
        val locked = character.level < shown.requiredLevel || wrongJob
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(GridShape)
                .background(colors.separator.copy(alpha = 0.12f))
                .border(1.dp, shown.rarity.color(), GridShape)
                .padding(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(GridShape).background(Brush.radialGradient(listOf(shown.rarity.color().copy(alpha = 0.5f), Color(0xFF0B1B2E)))),
                    contentAlignment = Alignment.Center,
                ) { GearIcon(shown, Modifier.size(30.dp)) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(shown.name, style = SaoTypography.chip, color = shown.rarity.color())
                    Text(
                        "${shown.slot.displayName()} · ${shown.rarity.label}" + (if (shown.tier > 0) " · Tier ${shown.tier}" else "") + " · LV ${shown.requiredLevel}",
                        style = SaoTypography.itemCaption,
                        color = if (locked) GearDown else colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            GearCompare(character, shown, equippedItems[shown.slot], colors.textPrimary, colors.textSecondary)
            Text("Job: ${shown.jobLabel()}", style = SaoTypography.itemCaption, color = if (wrongJob) GearDown else colors.textSecondary)
            Text("Harga jual: ${formatAmount(character.sellPriceOf(shown))} Gold", style = SaoTypography.itemCaption, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(GridShape)
                    .background(
                        when {
                            isEquipped -> Color(0xFFC62828)
                            locked -> Color.Gray.copy(alpha = 0.4f)
                            else -> colors.accent
                        },
                    )
                    .clickable(enabled = isEquipped || !locked) {
                        if (wornAt != null) onUnequip(wornAt) else onEquip(shown.id)
                        selectedId = null
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        isEquipped -> "LEPAS"
                        wrongJob -> "TIDAK UNTUK JOB INI"
                        locked -> "BUTUH LV ${shown.requiredLevel}"
                        else -> "PAKAI"
                    },
                    style = SaoTypography.chip,
                    color = Color.White,
                )
            }
        }
    }
}
