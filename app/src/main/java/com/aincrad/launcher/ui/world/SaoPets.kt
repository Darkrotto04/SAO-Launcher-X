package com.aincrad.launcher.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.PetProgress
import com.aincrad.launcher.domain.model.Pets
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.drawPet

/** Aksi pet dari dialog Kandang. */
data class PetActions(
    val onBuy: (String) -> Unit = {},
    val onSet: (String?) -> Unit = {},
    val onEvolve: (String) -> Unit = {},
    val onBuyGear: (String) -> Unit = {},
)

/** Daftar pet: beli, pakai, evolusi. Kualitas menentukan kekuatan & buff. */
@Composable
internal fun PetShop(character: CharacterState, actions: PetActions) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { var last = withFrameNanos { it }; while (true) withFrameNanos { n -> time += (n - last) / 1e9f; last = n } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pets.all.forEach { def ->
            val prog = character.pets[def.id]
            val owned = prog != null
            val p = prog ?: PetProgress()
            val active = character.activePet == def.id
            val q = Color(def.quality.color)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) q.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
                    .border(1.dp, q.copy(alpha = if (active) 1f else 0.5f), RoundedCornerShape(8.dp))
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(52.dp)) {
                    drawPet(size.width / 2f, size.height * 0.92f, time, def, p.stage)
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text("${Pets.nameOf(def, p)} · ${def.quality.label}", style = SaoTypography.chip, color = q)
                    Text(
                        "Elemen ${def.element.label} · ATK ${Pets.attackOf(def, p)} · Buff ${def.buffStat.name} +${Pets.buffOf(def, p)}" +
                            (if (owned) " · LV ${p.level} · Tahap ${p.stage}/3" else " · LV ${def.requiredLevel}+"),
                        style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.8f),
                    )
                    if (owned) {
                        val req = Pets.evolveReq[p.stage + 1]
                        Text(
                            if (req == null) "Evolusi maksimal" else "Evolusi → ${def.stages[p.stage]}: pet LV ${req.first}, ${formatAmount((req.second * def.quality.power).toLong())} Gold · EXP ${p.exp}/${Pets.expToNext(p.level)}",
                            style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color(0xFFFFF59D),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when {
                        !owned -> PetButton(
                            if (def.diamondPrice > 0) "💎 ${formatAmount(def.diamondPrice)}" else "${formatAmount(def.price)} G",
                            Color(0xFFFFD54F),
                            character.level >= def.requiredLevel,
                        ) { actions.onBuy(def.id) }
                        active -> PetButton("SIMPAN", Color.Gray, true) { actions.onSet(null) }
                        else -> PetButton("PAKAI", Color(0xFF81D4FA), true) { actions.onSet(def.id) }
                    }
                    if (owned && Pets.evolveReq[p.stage + 1] != null) PetButton("EVOLUSI", Color(0xFFBA68C8), true) { actions.onEvolve(def.id) }
                }
            }
        }
        Text("Pet aktif ikut menyerang musuh, mendapat EXP dari monster, dan memberi buff atribut.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
        Text("EQUIPMENT PET", style = SaoTypography.chip, color = Color(0xFF80DEEA), modifier = Modifier.padding(top = 6.dp))
        com.aincrad.launcher.domain.model.PetGears.all.forEach { g ->
            val owned = g.id in character.petGearOwned
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.06f)).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${g.slot.label} · ${g.name}", style = SaoTypography.chip, color = Color.White)
                    Text(g.description + " · LV ${g.requiredLevel}+", style = SaoTypography.itemCaption.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.7f))
                }
                if (owned) Text("DIMILIKI", style = SaoTypography.chip.copy(fontSize = 10.sp), color = Color(0xFF66BB6A))
                else PetButton("${formatAmount(g.price)} G", Color(0xFFFFD54F), character.level >= g.requiredLevel) { actions.onBuyGear(g.id) }
            }
        }
    }
}

@Composable
private fun PetButton(text: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = SaoTypography.chip.copy(fontSize = 10.sp),
        color = Color.White,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (enabled) 0.35f else 0.12f))
            .border(1.dp, if (enabled) color else Color.Gray, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

/** Tab dialog Kandang: tunggangan atau pet. */
@Composable
internal fun StableTabs(mounts: @Composable () -> Unit, pets: @Composable () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("TUNGGANGAN", "PET").forEachIndexed { i, t ->
            Text(
                t, style = SaoTypography.chip,
                color = if (i == tab) Color(0xFF0B1424) else Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (i == tab) Color(0xFF81D4FA) else Color.White.copy(alpha = 0.1f))
                    .clickable { tab = i }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
    Spacer(Modifier.size(6.dp))
    if (tab == 0) mounts() else pets()
}
