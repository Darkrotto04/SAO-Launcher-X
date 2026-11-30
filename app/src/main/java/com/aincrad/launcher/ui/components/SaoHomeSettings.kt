package com.aincrad.launcher.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.ui.theme.Rajdhani
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Nama & font pilihan label ikon layar utama. */
val HomeFonts: List<Pair<String, FontFamily>> = listOf(
    "SAO" to Rajdhani, "Sans" to FontFamily.SansSerif, "Serif" to FontFamily.Serif,
    "Mono" to FontFamily.Monospace, "Kursif" to FontFamily.Cursive,
)

/** Menu System › Layar Utama & Gesture. */
@Composable
internal fun HomeScreenSettings(d: DisplayActions, onPlaySound: (SaoSfx) -> Unit) {
    val colors = SaoTheme.colors
    val ctx = LocalContext.current
    val st = d.style
    val g = d.gesture
    fun style(f: (com.aincrad.launcher.data.settings.HomeStyle) -> com.aincrad.launcher.data.settings.HomeStyle) { onPlaySound(SaoSfx.CLICK); d.onStyle(f(st)) }
    fun gest(f: (com.aincrad.launcher.data.settings.GestureCfg) -> com.aincrad.launcher.data.settings.GestureCfg) { onPlaySound(SaoSfx.CLICK); d.onGesture(f(g)) }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            d.onStyle(st.copy(customBg = uri.toString()))
        }
    }

    PanelSectionLabel("Tema SAO")
    Spacer(Modifier.height(6.dp))
    com.aincrad.launcher.ui.theme.SaoThemeId.entries.forEach { id ->
        ThemeOption(themeId = id, selected = id == d.theme, onClick = { onPlaySound(SaoSfx.CLICK); d.onTheme(id) })
        Spacer(Modifier.height(6.dp))
    }
    Text("Tema berlaku untuk launcher, menu, dialog & aplikasi SAO.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    Spacer(Modifier.height(10.dp))
    PanelSectionLabel("Layar Utama (Home Screen)")
    Spacer(Modifier.height(6.dp))
    SaoSwitchRow("Mode sarang lebah", "1 tombol Home; ketuk untuk memunculkan ikon. Mati = dock biasa.", d.honeycomb) { onPlaySound(SaoSfx.CLICK); d.onHoneycomb(it) }
    SaoSwitchRow("Menu samping di kanan", "Pindahkan menu bulat SAO ke sisi kanan.", d.sidebarRight) { onPlaySound(SaoSfx.CLICK); d.onSidebarRight(it) }
    SaoSwitchRow("Petunjuk gesture", "Teks petunjuk di bawah layar.", d.showHint) { onPlaySound(SaoSfx.CLICK); d.onShowHint(it) }

    ChipRow("Rotasi layar utama", listOf("Otomatis", "Ikuti sistem", "Potret"), st.rotation) { i -> style { it.copy(rotation = i) } }
    Text("Login SAO World selalu landscape.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    ChipRow("Bentuk ikon", listOf("Bulat", "Heksagon", "Squircle", "Kotak"), st.iconShape) { i -> style { it.copy(iconShape = i) } }
    SaoSwitchRow("Cincin ikon", "Bingkai SAO di sekeliling ikon.", st.iconRing) { on -> style { it.copy(iconRing = on) } }
    ChipRow("Ikon per baris", listOf("3", "4", "5", "6"), st.columns - 3) { i -> style { it.copy(columns = i + 3) } }
    var scale by remember(d.iconScale) { mutableFloatStateOf(d.iconScale) }
    SliderRow("Ukuran ikon ${(scale * 100).toInt()}%", scale, 0.8f..1.3f, { scale = it }) { d.onIconScale(scale) }

    SaoSwitchRow("Tampilkan nama aplikasi", null, st.showLabels) { on -> style { it.copy(showLabels = on) } }
    ChipRow("Font nama", HomeFonts.map { it.first }, st.labelFont) { i -> style { it.copy(labelFont = i) } }
    var ls by remember(st.labelSize) { mutableFloatStateOf(st.labelSize) }
    SliderRow("Ukuran font ${ls.toInt()}", ls, 8f..16f, { ls = it }) { d.onStyle(st.copy(labelSize = ls)) }

    PanelSectionLabel("Widget Jam")
    Spacer(Modifier.height(4.dp))
    SaoSwitchRow("Tampilkan jam", "Tahan jam di layar utama lalu geser ke posisi mana pun.", st.clockOn) { on -> style { it.copy(clockOn = on) } }
    ChipRow("Gaya jam", listOf("Digital SAO", "Analog", "Minimal", "Kartu"), st.clockStyle) { i -> style { it.copy(clockStyle = i) } }
    var cz by remember(st.clockScale) { mutableFloatStateOf(st.clockScale) }
    SliderRow("Ukuran jam ${(cz * 100).toInt()}%", cz, 0.6f..2f, { cz = it }) { d.onStyle(st.copy(clockScale = cz)) }
    SaoSwitchRow("Detik", null, st.clockSec) { on -> style { it.copy(clockSec = on) } }
    SaoSwitchRow("Tanggal", null, st.clockDate) { on -> style { it.copy(clockDate = on) } }
    ActionChip("KEMBALIKAN POSISI JAM", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { style { it.copy(clockX = -1f, clockY = -1f) } }
    var pa by remember(st.panelAlpha) { mutableFloatStateOf(st.panelAlpha) }
    SliderRow("Gelap panel ikon ${(pa * 100).toInt()}%", pa, 0f..0.9f, { pa = it }) { d.onStyle(st.copy(panelAlpha = pa)) }
    var dim by remember(st.bgDim) { mutableFloatStateOf(st.bgDim) }
    SliderRow("Gelapkan latar ${(dim * 100).toInt()}%", dim, 0f..0.8f, { dim = it }) { d.onStyle(st.copy(bgDim = dim)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ActionChip("PILIH GAMBAR LATAR", Modifier.weight(1f)) { onPlaySound(SaoSfx.CLICK); pickBg.launch(arrayOf("image/*")) }
        if (st.customBg.isNotBlank()) ActionChip("PAKAI WALLPAPER", Modifier.weight(1f)) { style { it.copy(customBg = "") } }
    }

    Spacer(Modifier.height(10.dp))
    PanelSectionLabel("Keyboard SAO")
    Spacer(Modifier.height(6.dp))
    ActionChip("BUKA SETELAN KEYBOARD SAO", Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        onPlaySound(SaoSfx.CLICK)
        runCatching { ctx.startActivity(Intent().setClassName(ctx, "com.aincrad.launcher.keyboard.SaoKeyboardSettingsActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    Spacer(Modifier.height(10.dp))
    PanelSectionLabel("Gesture & Bola Melayang (semua aplikasi)")
    Spacer(Modifier.height(6.dp))
    Text(
        if (d.gestureOn) "● Layanan SAO Gesture AKTIF" else "○ Layanan SAO Gesture belum aktif",
        style = SaoTypography.chip,
        color = if (d.gestureOn) Color(0xFF66BB6A) else Color(0xFFFFA726),
    )
    ActionChip(if (d.gestureOn) "BUKA SETELAN AKSESIBILITAS" else "AKTIFKAN SAO GESTURE", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { onPlaySound(SaoSfx.CLICK); d.onOpenGesture() }
    SaoSwitchRow("Bola menu melayang", "Ketuk = menu (Home, Kembali, Multitasking…). Geser untuk memindah.", g.ball) { on -> gest { it.copy(ball = on) } }
    var ba by remember(g.ballAlpha) { mutableFloatStateOf(g.ballAlpha) }
    SliderRow("Transparansi bola ${(100 - ba * 100).toInt()}%", ba, 0.15f..1f, { ba = it }) { d.onGesture(g.copy(ballAlpha = ba)) }
    var bs by remember(g.ballSize) { mutableFloatStateOf(g.ballSize.toFloat()) }
    SliderRow("Ukuran bola ${bs.toInt()}dp", bs, 36f..80f, { bs = it }) { d.onGesture(g.copy(ballSize = bs.toInt())) }
    SaoSwitchRow("Swipe tepi = Kembali", "Geser dari tepi layar ke dalam.", g.edgeBack) { on -> gest { it.copy(edgeBack = on) } }
    ChipRow("Tepi untuk Kembali", listOf("Kanan", "Kiri", "Keduanya"), g.backSide) { i -> gest { it.copy(backSide = i) } }
    SaoSwitchRow("Pulau musik (seperti iPhone)", "Saat musik diputar, pil kecil muncul di atas layar di semua aplikasi. Ketuk = kontrol, tahan = buka Musik.", g.island) { on -> gest { it.copy(island = on) } }
    SaoSwitchRow("Swipe bawah = Multitasking", "Geser pendek dari tepi bawah = jendela terbuka; geser panjang = Home.", g.bottomRecents) { on -> gest { it.copy(bottomRecents = on) } }
}

@Composable
private fun ChipRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = SaoTheme.colors
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = SaoTypography.chip, color = colors.textPrimary)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { i, o ->
                val sel = i == selected
                Text(
                    o,
                    style = SaoTypography.chip,
                    color = if (sel) colors.textOnAccent else colors.textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) colors.accent else colors.fieldBackground)
                        .border(1.dp, if (sel) colors.accent else colors.separator, RoundedCornerShape(50))
                        .clickable { onSelect(i) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val colors = SaoTheme.colors
    Text(label, style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.padding(top = 4.dp))
    Slider(
        value = value, onValueChange = onChange, valueRange = range, onValueChangeFinished = onDone,
        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent, inactiveTrackColor = colors.separator),
    )
}

@Composable
private fun ActionChip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Text(
        text,
        style = SaoTypography.chip,
        color = colors.accent,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.fieldBackground)
            .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
    )
}
