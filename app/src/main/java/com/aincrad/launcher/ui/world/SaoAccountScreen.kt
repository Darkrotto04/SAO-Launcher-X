package com.aincrad.launcher.ui.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.R
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.theme.SaoTypography

// Warna layar akun dan pembuatan karakter: malam kebiruan dengan emas pucat, mengikuti model realistis.
internal val HallGold = Color(0xFFE7CC96)
internal val HallInk = Color(0xFF0C0F1A)
internal val HallText = Color(0xFFF3EFE6)
internal val HallDim = Color(0xFFB9B6C4)
internal val HallLine = Color(0x40E7CC96)
private val RowShape = RoundedCornerShape(10.dp)

/** Latar layar akun: pelataran keraton saat senja (potret dunia 3D), digelapkan di kiri dan kanan untuk tulisan. */
@Composable
internal fun HallBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(HallInk)) {
        Image(painterResource(R.drawable.login_hall), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Color(0xF20C0F1A), 0.30f to Color(0x990C0F1A), 0.46f to Color(0x000C0F1A), 0.56f to Color(0x000C0F1A), 0.70f to Color(0xA60C0F1A), 1f to Color(0xF20C0F1A)),
            ),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x660C0F1A), 0.25f to Color.Transparent, 0.78f to Color.Transparent, 1f to Color(0xB30C0F1A))))
        content()
    }
}

/** Tirai gelap di atas model 3D pada kedua panel: tulisan tetap terbaca walau model diperbesar. */
@Composable
internal fun HallVeil() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.horizontalGradient(0f to Color(0xE60C0F1A), 0.22f to Color(0xD90C0F1A), 0.33f to Color(0x000C0F1A), 0.62f to Color(0x000C0F1A), 0.72f to Color(0xD90C0F1A), 1f to Color(0xE60C0F1A)),
        ),
    )
}

/** Tombol utama berwarna emas. */
@Composable
internal fun HallButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(50.dp).clip(RowShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFF6E3B8), Color(0xFFD2AC66))))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SaoTypography.dialogTitle, color = Color(0xFF2A1E0C), maxLines = 1) }
}

/** Tombol kedua: garis tipis di atas latar gelap. */
@Composable
internal fun RowScope.HallGhost(label: String, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).height(40.dp).clip(RowShape).background(Color(0x59121726)).border(1.dp, HallLine, RowShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SaoTypography.chip, color = HallText, maxLines = 1) }
}

@Composable
internal fun HallRound(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(42.dp).clip(CircleShape).background(Color(0x80121726)).border(1.dp, HallLine, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = HallText, modifier = Modifier.size(20.dp)) }
}

@Composable
internal fun HallFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = SaoTypography.field.copy(fontSize = 13.sp), color = HallDim, modifier = Modifier.weight(1f))
        Text(value, style = SaoTypography.field.copy(fontSize = 13.sp), color = HallText, maxLines = 1)
    }
}

/**
 * Pilih akun: daftar karakter di kiri, model 3D karakter terpilih berdiri di pelataran, keterangan dan LINK START di kanan.
 */
@Composable
internal fun SaoAccountScreen(
    state: WorldState,
    onStart: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onRename: (Int, String) -> Unit,
    onClose: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onStatus: (Int) -> Unit = {},
    onEditLook: (Int) -> Unit = {},
) {
    // akun aktif bisa kosong (setelah dihapus): tampilkan akun berisi yang pertama
    var selected by remember(state.activeSlot, state.slots) {
        mutableStateOf(if (state.slots.getOrNull(state.activeSlot) != null) state.activeSlot else (0 until 3).firstOrNull { state.slots.getOrNull(it) != null } ?: 0)
    }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Pair<String, Int>?>(null) } // (jenis, slot)
    val chosen = state.slots.getOrNull(selected)
    HallBackdrop {
        if (chosen != null) key(selected) {
            Char3dStage(
                chosen.look.charClass,
                Modifier.fillMaxSize(),
                own = "slot$selected",
                centerX = 0.5f,
                fill = 1.02f,
                autoRotate = true,
                glow = HallGold,
                sex = chosen.look.gender,
                fallback = { SaoAvatarPortrait(chosen.look, 160.dp, accent = HallGold) },
            )
        }
        if (chosen != null) HallVeil()
        // ---- kiri: daftar karakter
        Column(
            Modifier.align(Alignment.CenterStart).fillMaxHeight().width(250.dp).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Text("SAO WORLD", style = SaoTypography.hudClock.copy(fontSize = 30.sp), color = HallText)
            Text("Pilih karakter", style = SaoTypography.field, color = HallDim)
            Spacer(Modifier.height(14.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 3) {
                    val slot = state.slots.getOrNull(i)
                    val sel = i == selected && slot != null
                    Row(
                        Modifier.fillMaxWidth().height(64.dp).clip(RowShape)
                            .background(if (sel) Brush.horizontalGradient(listOf(Color(0x8C8A6A34), Color(0x33121726))) else Brush.horizontalGradient(listOf(Color(0x8C121726), Color(0x59121726))))
                            .border(1.dp, if (sel) HallGold else Color(0x26FFFFFF), RowShape)
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                if (slot == null) onStart(i) else selected = i
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (slot == null) {
                            Box(Modifier.size(44.dp).clip(CircleShape).border(1.dp, HallLine, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = HallGold, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("Buat karakter baru", style = SaoTypography.field, color = HallDim, maxLines = 1)
                        } else {
                            Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF20263A)).border(1.dp, if (sel) HallGold else HallLine, CircleShape), contentAlignment = Alignment.Center) {
                                OwnHead(46.dp, own = "slot$i", look = slot.look) { SaoAvatarPortrait(slot.look, 44.dp, accent = HallGold) }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(slot.name.ifBlank { "Pemain ${i + 1}" }, style = SaoTypography.itemTitle, color = HallText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(slot.className.ifBlank { slot.look.charClass.label }, style = SaoTypography.field.copy(fontSize = 12.sp), color = HallDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("${slot.level}", style = SaoTypography.hudClock.copy(fontSize = 22.sp, letterSpacing = 0.sp), color = if (sel) HallGold else HallText)
                        }
                    }
                }
            }
        }
        HallRound(Icons.Filled.Close, "Kembali ke launcher", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 14.dp, end = 22.dp)) {
            onPlaySound(SaoSfx.CLICK)
            onClose()
        }
        // ---- kanan: karakter terpilih
        Column(
            Modifier.align(Alignment.BottomEnd).width(262.dp).navigationBarsPadding().padding(end = 22.dp, bottom = 18.dp),
        ) {
            if (chosen == null) {
                Text("Karakter pertama", style = SaoTypography.hudClock.copy(fontSize = 26.sp, letterSpacing = 0.5.sp), color = HallText)
                Text("Pilih jenis kelamin, ras, dan class. Ras tidak bisa diganti setelahnya.", style = SaoTypography.dialogBody.copy(fontSize = 14.sp, lineHeight = 19.sp), color = HallDim, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                HallButton("BUAT KARAKTER", Modifier.fillMaxWidth()) { onPlaySound(SaoSfx.MENU_OPEN); onStart(selected) }
            } else {
                Text(chosen.name.ifBlank { "Pemain ${selected + 1}" }, style = SaoTypography.hudClock.copy(fontSize = 30.sp, letterSpacing = 0.5.sp), color = HallText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(chosen.className.ifBlank { chosen.look.charClass.label }, style = SaoTypography.itemTitle, color = HallGold, maxLines = 2)
                Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(HallLine))
                HallFact("Level", "${chosen.level}")
                HallFact("Ras", chosen.look.race.label)
                HallFact("Gold", formatAmount(chosen.gold))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HallGhost("STATUS") { onPlaySound(SaoSfx.MENU_OPEN); onStatus(selected) }
                    HallGhost("TAMPILAN") { onPlaySound(SaoSfx.MENU_OPEN); onEditLook(selected) }
                    Box {
                        HallRound(Icons.Filled.MoreVert, "Pengaturan akun") { onPlaySound(SaoSfx.CLICK); menu = true }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Ganti nama") }, onClick = { menu = false; dialog = "rename" to selected })
                            DropdownMenuItem(text = { Text("Hapus karakter…", color = Color(0xFFE53935)) }, onClick = { menu = false; dialog = "delete" to selected })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                HallButton("LINK START", Modifier.fillMaxWidth()) { onPlaySound(SaoSfx.MENU_OPEN); onStart(selected) }
            }
        }
    }
    dialog?.let { (kind, i) ->
        val slot = state.slots.getOrNull(i)
        var name by remember(i) { mutableStateOf(slot?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(if (kind == "delete") "Hapus karakter?" else "Ganti nama", style = SaoTypography.dialogTitle) },
            text = {
                if (kind == "delete") Text(
                    "Karakter \"${slot?.name?.ifBlank { "Pemain ${i + 1}" }}\" (LV ${slot?.level}) beserta level, item, Gold, pet dan quest akan DIHAPUS PERMANEN dan tidak bisa dikembalikan.",
                    style = SaoTypography.dialogBody,
                ) else OutlinedTextField(value = name, onValueChange = { name = it.take(16) }, singleLine = true, label = { Text("Nama") })
            },
            confirmButton = {
                TextButton(onClick = {
                    if (kind == "delete") { onPlaySound(SaoSfx.ALERT); onDelete(i) } else if (name.isNotBlank()) onRename(i, name)
                    dialog = null
                }) { Text(if (kind == "delete") "HAPUS PERMANEN" else "SIMPAN", color = if (kind == "delete") Color(0xFFE53935) else HallGold) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("BATAL") } },
        )
    }
}
