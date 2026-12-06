package com.aincrad.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.data.settings.HomeStyle
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Warna widget dari indeks (0 tema = null). */
fun widgetTint(i: Int, accent: Color): Color? = when (i) {
    1 -> Color.White; 2 -> Color(0xFF1B1B1F); 3 -> accent; 4 -> Color(0xFFFFD54F); else -> null
}

/** Font widget dari indeks (-1 bawaan). */
fun widgetFont(i: Int) = HomeFonts.getOrNull(i)?.second

/**
 * Pengaturan satu widget (jam, cuaca, kontrol, kalender) dengan pratinjau langsung.
 * kind: "clock" | "weather" | "control" | "calendar".
 */
@Composable
fun WidgetSettingsDialog(
    kind: String,
    st: HomeStyle,
    fahrenheit: Boolean,
    onStyle: (HomeStyle) -> Unit,
    onFahrenheit: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = SaoTheme.colors
    fun up(f: (HomeStyle) -> HomeStyle) { onClick(); onStyle(f(st)) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.94f).heightIn(max = 640.dp).clip(RoundedCornerShape(20.dp))
                .background(colors.panelBackground.copy(alpha = 0.97f)).border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (kind) { "clock" -> "WIDGET JAM"; "weather" -> "WIDGET CUACA"; "control" -> "WIDGET KONTROL"; else -> "WIDGET KALENDER" },
                    style = SaoTypography.dialogTitle, color = colors.accent, modifier = Modifier.weight(1f),
                )
                Text("SELESAI", style = SaoTypography.chip, color = colors.textOnAccent,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(colors.accent).clickable(onClick = onDismiss).padding(horizontal = 14.dp, vertical = 6.dp))
            }
            // Pratinjau di atas latar gelap
            Box(
                Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1B2B44), Color(0xFF3A4E6E)))).horizontalScroll(rememberScrollState()).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (kind) {
                    "clock" -> HudClock(
                        colors, st.clockStyle, 0.8f, st.clockSec, st.clockDate, widgetFont(st.clockFont), widgetTint(st.clockColor, colors.accent),
                        st.clock12h, st.clockAmPm, widgetTint(st.clockMinColor, colors.accent), widgetTint(st.clockDateColor, colors.accent),
                    )
                    "weather" -> WeatherCard(
                        colors, st.weatherPlace, 0.8f, framed = st.weatherFrame, fahrenheit = fahrenheit, font = widgetFont(st.weatherFont),
                        tint = widgetTint(st.weatherColor, colors.accent), iconStyle = st.weatherIcon, style = st.weatherStyle,
                        hiLo = st.weatherHiLo, humid = st.weatherHumid, wind = st.weatherWind, h12 = st.clock12h,
                    )
                    "control" -> ControlWidget(colors, st.controlItems, st.controlShape, st.controlCols, st.controlLabels, st.controlFrame, 0.8f, null)
                    else -> CalendarWidget(colors, st.calendarMonday, st.calendarFrame, 0.8f, widgetTint(st.calendarColor, colors.accent))
                }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                when (kind) {
                    "clock" -> {
                        StylePicker("Gaya jam", ClockStyleNames, st.clockStyle, { i -> up { it.copy(clockStyle = i) } }) { i ->
                            HudClock(colors, i, 0.42f, false, true, widgetFont(st.clockFont), widgetTint(st.clockColor, colors.accent), st.clock12h, st.clockAmPm,
                                widgetTint(st.clockMinColor, colors.accent), widgetTint(st.clockDateColor, colors.accent))
                        }
                        var z by remember(st.clockScale) { mutableFloatStateOf(st.clockScale) }
                        SliderRow(com.aincrad.launcher.ui.i18n.ln("Ukuran ", "Size ") + "${(z * 100).toInt()}%", z, 0.5f..2.4f, { z = it }) { onStyle(st.copy(clockScale = z)) }
                        SaoSwitchRow("Format 12 jam", "Mati = 24 jam", st.clock12h) { on -> up { it.copy(clock12h = on) } }
                        if (st.clock12h) SaoSwitchRow("Tampilkan AM/PM", null, st.clockAmPm) { on -> up { it.copy(clockAmPm = on) } }
                        SaoSwitchRow("Detik", null, st.clockSec) { on -> up { it.copy(clockSec = on) } }
                        SaoSwitchRow("Tanggal", null, st.clockDate) { on -> up { it.copy(clockDate = on) } }
                        ChipRow("Font", listOf("Bawaan") + HomeFonts.map { it.first }, st.clockFont + 1) { i -> up { it.copy(clockFont = i - 1) } }
                        ChipRow("Warna jam", WidgetColors, st.clockColor) { i -> up { it.copy(clockColor = i) } }
                        ChipRow("Warna menit", listOf("Sama") + WidgetColors.drop(1), (st.clockMinColor).coerceAtLeast(0)) { i -> up { it.copy(clockMinColor = if (i == 0) -1 else i) } }
                        ChipRow("Warna tanggal", listOf("Sama") + WidgetColors.drop(1), (st.clockDateColor).coerceAtLeast(0)) { i -> up { it.copy(clockDateColor = if (i == 0) -1 else i) } }
                        ChipRow("Ketuk jam", listOf("Pengaturan widget", "Buka alarm", "Tidak ada"), st.clockTap) { i -> up { it.copy(clockTap = i) } }
                        ActionChip("KEMBALIKAN POSISI & UKURAN", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(clockX = -1f, clockY = -1f, clockScale = 1f, clockBoxW = 0f, clockBoxH = 0f) } }
                        ActionChip("SEMBUNYIKAN WIDGET JAM", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(clockOn = false) }; onDismiss() }
                    }
                    "weather" -> {
                        StylePicker("Gaya cuaca", WeatherStyleNames, st.weatherStyle, { i -> up { it.copy(weatherStyle = i) } }) { i ->
                            WeatherCard(colors, st.weatherPlace, 0.42f, framed = st.weatherFrame, fahrenheit = fahrenheit, font = widgetFont(st.weatherFont),
                                tint = widgetTint(st.weatherColor, colors.accent), iconStyle = st.weatherIcon, style = i,
                                hiLo = st.weatherHiLo, humid = st.weatherHumid, wind = st.weatherWind, h12 = st.clock12h)
                        }
                        WeatherPlacePicker(st.weatherPlace) { p -> onClick(); onStyle(st.copy(weatherPlace = p)) }
                        ChipRow("Satuan suhu", listOf("°C Celsius", "°F Fahrenheit"), if (fahrenheit) 1 else 0) { i -> onClick(); onFahrenheit(i == 1) }
                        ChipRow("Ikon", listOf("SAO", "Berwarna", "Garis", "Emoji"), st.weatherIcon) { i -> up { it.copy(weatherIcon = i) } }
                        SaoSwitchRow("Tertinggi / terendah", null, st.weatherHiLo) { on -> up { it.copy(weatherHiLo = on) } }
                        SaoSwitchRow("Kelembapan", null, st.weatherHumid) { on -> up { it.copy(weatherHumid = on) } }
                        SaoSwitchRow("Kecepatan angin", null, st.weatherWind) { on -> up { it.copy(weatherWind = on) } }
                        SaoSwitchRow("Berbingkai", "Latar panel + garis tepi", st.weatherFrame) { on -> up { it.copy(weatherFrame = on) } }
                        var z by remember(st.weatherScale) { mutableFloatStateOf(st.weatherScale) }
                        SliderRow(com.aincrad.launcher.ui.i18n.ln("Ukuran ", "Size ") + "${(z * 100).toInt()}%", z, 0.5f..2.4f, { z = it }) { onStyle(st.copy(weatherScale = z)) }
                        ChipRow("Font", listOf("Bawaan") + HomeFonts.map { it.first }, st.weatherFont + 1) { i -> up { it.copy(weatherFont = i - 1) } }
                        ChipRow("Warna", WidgetColors, st.weatherColor) { i -> up { it.copy(weatherColor = i) } }
                        Text("Ketuk widget cuaca di layar utama untuk membuka detail: per jam, 7 hari, UV, angin, kualitas udara dan ringkasan.",
                            style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(vertical = 4.dp))
                        ActionChip("KEMBALIKAN POSISI & UKURAN", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(weatherX = -1f, weatherY = -1f, weatherScale = 1f, weatherBoxW = 0f, weatherBoxH = 0f) } }
                        ActionChip("SEMBUNYIKAN WIDGET CUACA", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(weatherOn = false) }; onDismiss() }
                    }
                    "control" -> {
                        val chosen = st.controlItems.split(',').filter { it.isNotBlank() }
                        Text("TOMBOL (ketuk untuk pilih, urutan sesuai pilihan)", style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.padding(top = 4.dp))
                        ControlDefs.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { d ->
                                    val on = d.id in chosen
                                    val n = chosen.indexOf(d.id) + 1
                                    Text(
                                        (if (on) "$n· " else "") + com.aincrad.launcher.ui.i18n.tr(d.label), style = SaoTypography.itemCaption, maxLines = 1,
                                        color = if (on) colors.textOnAccent else colors.textPrimary,
                                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) colors.accent else colors.fieldBackground)
                                            .clickable {
                                                val next = if (on) chosen - d.id else chosen + d.id
                                                up { it.copy(controlItems = next.joinToString(",")) }
                                            }.padding(vertical = 8.dp, horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                        ChipRow("Bentuk", listOf("Bulat", "Heksagon", "Kotak"), st.controlShape) { i -> up { it.copy(controlShape = i) } }
                        ChipRow("Kolom", listOf("3", "4", "5", "6"), st.controlCols - 3) { i -> up { it.copy(controlCols = i + 3) } }
                        SaoSwitchRow("Label", null, st.controlLabels) { on -> up { it.copy(controlLabels = on) } }
                        SaoSwitchRow("Berbingkai", null, st.controlFrame) { on -> up { it.copy(controlFrame = on) } }
                        var z by remember(st.controlScale) { mutableFloatStateOf(st.controlScale) }
                        SliderRow(com.aincrad.launcher.ui.i18n.ln("Ukuran ", "Size ") + "${(z * 100).toInt()}%", z, 0.6f..1.8f, { z = it }) { onStyle(st.copy(controlScale = z)) }
                        Text("Wi-Fi, data, Bluetooth, NFC: Android hanya mengizinkan aplikasi membuka panelnya, tidak menyalakan langsung. Senter dan Dering/Getar langsung berubah.",
                            style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(vertical = 4.dp))
                        ActionChip("KEMBALIKAN POSISI & UKURAN", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(controlX = -1f, controlY = -1f, controlScale = 1f, controlBoxW = 0f, controlBoxH = 0f) } }
                        ActionChip("SEMBUNYIKAN WIDGET KONTROL", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(controlOn = false) }; onDismiss() }
                    }
                    else -> {
                        SaoSwitchRow("Minggu dimulai Senin", "Mati = mulai Minggu", st.calendarMonday) { on -> up { it.copy(calendarMonday = on) } }
                        SaoSwitchRow("Berbingkai", null, st.calendarFrame) { on -> up { it.copy(calendarFrame = on) } }
                        ChipRow("Warna", WidgetColors, st.calendarColor) { i -> up { it.copy(calendarColor = i) } }
                        var z by remember(st.calendarScale) { mutableFloatStateOf(st.calendarScale) }
                        SliderRow(com.aincrad.launcher.ui.i18n.ln("Ukuran ", "Size ") + "${(z * 100).toInt()}%", z, 0.6f..1.8f, { z = it }) { onStyle(st.copy(calendarScale = z)) }
                        Text("Ketuk nama bulan untuk membuka aplikasi kalender. ‹ › untuk ganti bulan.", style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(vertical = 4.dp))
                        ActionChip("KEMBALIKAN POSISI & UKURAN", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(calendarX = -1f, calendarY = -1f, calendarScale = 1f, calendarBoxW = 0f, calendarBoxH = 0f) } }
                        ActionChip("SEMBUNYIKAN WIDGET KALENDER", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { up { it.copy(calendarOn = false) }; onDismiss() }
                    }
                }
            }
        }
    }
}

/** Pilihan gaya dengan pratinjau kecil tiap gaya (geser ke samping). */
@Composable
private fun StylePicker(label: String, names: List<String>, selected: Int, onSelect: (Int) -> Unit, preview: @Composable (Int) -> Unit) {
    val colors = SaoTheme.colors
    Text(label, style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, n ->
            val sel = i == selected
            Column(
                Modifier.width(150.dp).clip(RoundedCornerShape(12.dp))
                    .border(if (sel) 2.dp else 1.dp, if (sel) colors.accent else colors.separator, RoundedCornerShape(12.dp))
                    .clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.width(150.dp).height(96.dp).background(Brush.linearGradient(listOf(Color(0xFF1B2B44), Color(0xFF3A4E6E)))).clipToBounds(),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.wrapContentSize(unbounded = true)) { preview(i) } }
                Text(n, style = SaoTypography.itemCaption, maxLines = 1,
                    color = if (sel) colors.textOnAccent else colors.textPrimary,
                    modifier = Modifier.fillMaxWidth().background(if (sel) colors.accent else Color.Transparent).padding(vertical = 5.dp, horizontal = 6.dp))
            }
        }
    }
}
