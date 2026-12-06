package com.aincrad.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.ln
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Layar cuaca lengkap: kondisi sekarang, ringkasan, per jam, 7 hari, UV, angin, kualitas udara, aktivitas. */
@Composable
fun WeatherDetailDialog(
    place: String,
    fahrenheit: Boolean,
    iconStyle: Int,
    onPlace: (String) -> Unit,
    onFahrenheit: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = SaoTheme.colors
    val scope = rememberCoroutineScope()
    var data by remember(place) { mutableStateOf(SaoWeatherApi.cached(place)) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showPlace by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    fun refresh(force: Boolean) {
        scope.launch {
            busy = true
            val r = SaoWeatherApi.loadFull(place, force)
            if (r != null) { data = r; failed = false } else failed = true
            busy = false
        }
    }
    LaunchedEffect(place) { refresh(false) }
    fun t(c: Double) = if (fahrenheit) (c * 9.0 / 5.0 + 32.0).toInt() else Math.round(c).toInt()
    val unit = if (fahrenheit) "°F" else "°C"
    val loc = Locale.getDefault()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1830), Color(0xFF12284A), Color(0xFF07101F)))),
        ) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            ) {
                // Bilah atas
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = Color.White,
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(6.dp))
                    Column(Modifier.weight(1f).padding(start = 6.dp).clickable { showPlace = !showPlace }) {
                        Text((data?.now?.city ?: tr("Cuaca")) + "  ▾", style = SaoTypography.dialogTitle, color = Color.White, maxLines = 1)
                        val upd = data?.now?.time?.let { java.text.SimpleDateFormat("HH:mm", loc).format(java.util.Date(it)) }
                        Text(if (upd != null) ln("Diperbarui ", "Updated ") + upd else tr("Memuat cuaca…"), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                    }
                    Text(unit, style = SaoTypography.chip, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).clickable { onFahrenheit(!fahrenheit) }.padding(horizontal = 12.dp, vertical = 6.dp))
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Refresh, "Muat ulang", tint = if (busy) colors.accent else Color.White,
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable { if (!busy) refresh(true) }.padding(6.dp))
                }
                if (showPlace) {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(colors.panelBackground.copy(alpha = 0.9f)).padding(10.dp)) {
                        WeatherPlacePicker(place) { p -> showPlace = false; onPlace(p) }
                    }
                }
                val d = data
                if (d == null) {
                    Spacer(Modifier.height(60.dp))
                    Text(if (failed) "Cuaca offline. Periksa internet lalu ketuk muat ulang." else "Memuat cuaca…",
                        style = SaoTypography.dialogBody, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.align(Alignment.CenterHorizontally))
                    return@Column
                }
                val cur = d.now
                val label = tr(SaoWeatherApi.describe(cur.code, cur.isDay).first)

                // Kondisi sekarang
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    WeatherIcon(cur.code, cur.isDay, if (iconStyle == 0) 1 else iconStyle, Color.White, Modifier.size(110.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Top) {
                            Text("${t(cur.temp)}", style = SaoTypography.hudClock.copy(fontSize = 64.sp), color = Color.White)
                            Text(unit, style = SaoTypography.dialogTitle, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 10.dp))
                        }
                        Text(label, style = SaoTypography.dialogTitle, color = Color.White)
                        Text(ln("Terasa ", "Feels like ") + "${t(d.feels)}° · ↑${t(cur.max)}° ↓${t(cur.min)}°", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f))
                    }
                }

                // Ringkasan
                Section("RINGKASAN") {
                    summary(d, ::t).forEach { line ->
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text("•  ", style = SaoTypography.dialogBody, color = colors.accent)
                            Text(line, style = SaoTypography.dialogBody, color = Color.White)
                        }
                    }
                }

                // Detail sekarang
                Section("DETAIL SEKARANG") {
                    val items = buildList {
                        add(Triple("Kelembapan", "${cur.humidity}%", null))
                        add(Triple("Angin", "${cur.wind.toInt()} km/j " + compass(d.windDir), d.windDir))
                        add(Triple("Hembusan", "${d.gusts.toInt()} km/j", null))
                        add(Triple("Tekanan", "${d.pressure.toInt()} hPa", null))
                        add(Triple("Jarak pandang", if (d.visibility > 0) "%.1f km".format(d.visibility / 1000.0) else "—", null))
                        add(Triple("Indeks UV", "%.1f ".format(d.uv) + tr(uvLevel(d.uv)), null))
                        add(Triple("Awan", "${d.cloud}%", null))
                        add(Triple("Curah hujan", "%.1f mm".format(d.precip), null))
                        d.daily.firstOrNull()?.let {
                            add(Triple("Matahari terbit", it.sunrise, null))
                            add(Triple("Matahari terbenam", it.sunset, null))
                        }
                        d.aqi?.let { add(Triple("Kualitas udara", "$it · " + tr(aqiLevel(it)), null)) }
                        d.pm25?.let { add(Triple("PM2.5", "%.0f µg/m³".format(it), null)) }
                    }
                    items.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (k, v, dir) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.07f)).padding(8.dp)) {
                                    Text(k, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), maxLines = 1)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (dir != null) Icon(Icons.Filled.Navigation, null, tint = colors.accent, modifier = Modifier.size(14.dp).rotate(dir + 180f))
                                        Text(v, style = SaoTypography.chip, color = Color.White, maxLines = 1)
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                // Per jam: grafik suhu / hujan / UV / angin
                Section("24 JAM KE DEPAN") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Suhu", "Hujan", "UV", "Angin").forEachIndexed { i, s ->
                            Text(s, style = SaoTypography.chip, color = if (tab == i) colors.textOnAccent else Color.White,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (tab == i) colors.accent else Color.White.copy(alpha = 0.1f))
                                    .clickable { tab = i }.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HourChart(d.hourly, tab, ::t, colors.accent)
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp)) {
                        d.hourly.forEachIndexed { i, h ->
                            Column(Modifier.width(54.dp).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (i == 0) tr("Kini") else "%02d:00".format(h.time.hour), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                                WeatherIcon(h.code, h.day, 1, Color.White, Modifier.size(28.dp))
                                Text("${t(h.temp)}°", style = SaoTypography.chip, color = Color.White)
                                Text("💧${h.rain}%", style = SaoTypography.itemCaption, color = if (h.rain >= 50) Color(0xFF64B5F6) else Color.White.copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                // 7 hari
                Section("7 HARI") {
                    val lo = d.daily.minOfOrNull { it.min } ?: 0.0
                    val hi = d.daily.maxOfOrNull { it.max } ?: 1.0
                    d.daily.forEachIndexed { i, dd ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (i == 0) tr("Hari ini") else dd.date.dayOfWeek.getDisplayName(TextStyle.SHORT, loc) + " " + dd.date.format(DateTimeFormatter.ofPattern("d/M")),
                                style = SaoTypography.chip, color = Color.White, modifier = Modifier.width(78.dp), maxLines = 1,
                            )
                            WeatherIcon(dd.code, true, 1, Color.White, Modifier.size(26.dp))
                            Text("💧${dd.rain}%", style = SaoTypography.itemCaption, color = if (dd.rain >= 50) Color(0xFF64B5F6) else Color.White.copy(alpha = 0.5f), modifier = Modifier.width(52.dp).padding(start = 4.dp))
                            Text("${t(dd.min)}°", style = SaoTypography.chip, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.width(34.dp))
                            Canvas(Modifier.weight(1f).height(8.dp)) {
                                val span = (hi - lo).coerceAtLeast(1.0)
                                val x0 = ((dd.min - lo) / span * size.width).toFloat()
                                val x1 = ((dd.max - lo) / span * size.width).toFloat()
                                drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                                drawRoundRect(
                                    Brush.horizontalGradient(listOf(Color(0xFF4FC3F7), Color(0xFFFFB74D)), x0, x1),
                                    Offset(x0, 0f), Size((x1 - x0).coerceAtLeast(size.height), size.height),
                                    androidx.compose.ui.geometry.CornerRadius(size.height),
                                )
                            }
                            Text("${t(dd.max)}°", style = SaoTypography.chip, color = Color.White, modifier = Modifier.width(38.dp).padding(start = 6.dp))
                        }
                    }
                }

                // Prakiraan aktivitas
                Section("PRAKIRAAN AKTIVITAS") {
                    activities(d).forEach { (name, score) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = SaoTypography.chip, color = Color.White, modifier = Modifier.width(130.dp), maxLines = 1)
                            Canvas(Modifier.weight(1f).height(10.dp)) {
                                drawRoundRect(Color.White.copy(alpha = 0.1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                                val c = when { score >= 7 -> Color(0xFF66BB6A); score >= 4 -> Color(0xFFFFCA28); else -> Color(0xFFEF5350) }
                                drawRoundRect(c, size = Size(size.width * score / 10f, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                            }
                            Text(tr(when { score >= 7 -> "Bagus"; score >= 4 -> "Cukup"; else -> "Buruk" }), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(54.dp).padding(start = 8.dp))
                        }
                    }
                }
                Text("Data: Open-Meteo (cuaca & kualitas udara). Lokasi otomatis memakai perkiraan jaringan, tanpa GPS.",
                    style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.45f), modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val colors = SaoTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.06f)).border(1.dp, colors.accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp)).padding(12.dp),
    ) {
        Text(title, style = SaoTypography.chip, color = colors.accent)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun HourChart(h: List<HourW>, tab: Int, t: (Double) -> Int, accent: Color) {
    if (h.isEmpty()) return
    val values = h.map {
        when (tab) { 1 -> it.rain.toDouble(); 2 -> it.uv; 3 -> it.wind; else -> t(it.temp).toDouble() }
    }
    val lo = if (tab == 0) values.min() - 1 else 0.0
    val hi = when (tab) { 1 -> 100.0; 2 -> maxOf(values.max(), 8.0); else -> values.max() + 1 }
    val col = when (tab) { 1 -> Color(0xFF4FC3F7); 2 -> Color(0xFFBA68C8); 3 -> Color(0xFF80CBC4); else -> Color(0xFFFFB74D) }
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val pad = 18.dp.toPx()
        val w = size.width; val ht = size.height - pad
        val step = w / (values.size - 1).coerceAtLeast(1)
        fun y(v: Double) = (ht - (v - lo) / (hi - lo).coerceAtLeast(0.1) * (ht - 14.dp.toPx())).toFloat()
        val paint = android.graphics.Paint().apply { isAntiAlias = true; color = android.graphics.Color.WHITE; textSize = 10.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER }
        for (i in 0..3) drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, ht * i / 3f), Offset(w, ht * i / 3f), 1f)
        if (tab == 0 || tab == 3) {
            val path = Path(); val fill = Path()
            values.forEachIndexed { i, v ->
                val x = i * step; val yy = y(v)
                if (i == 0) { path.moveTo(x, yy); fill.moveTo(x, ht); fill.lineTo(x, yy) } else { path.lineTo(x, yy); fill.lineTo(x, yy) }
            }
            fill.lineTo((values.size - 1) * step, ht); fill.close()
            drawPath(fill, Brush.verticalGradient(listOf(col.copy(alpha = 0.35f), Color.Transparent), 0f, ht))
            drawPath(path, col, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        } else {
            val bw = step * 0.6f
            values.forEachIndexed { i, v ->
                val x = i * step
                val c = if (tab == 2) when { v >= 8 -> Color(0xFFE53935); v >= 6 -> Color(0xFFFF7043); v >= 3 -> Color(0xFFFFCA28); else -> Color(0xFF66BB6A) } else col
                drawRoundRect(c, Offset(x - bw / 2, y(v)), Size(bw, ht - y(v)), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }
        values.forEachIndexed { i, v ->
            if (i % 3 == 0) {
                val x = i * step
                val lbl = when (tab) { 0 -> "${v.toInt()}°"; 1 -> "${v.toInt()}%"; 2 -> "%.0f".format(v); else -> "${v.toInt()}" }
                drawContext.canvas.nativeCanvas.drawText(lbl, x.coerceIn(12f, w - 12f), (y(v) - 4.dp.toPx()).coerceAtLeast(10.dp.toPx()), paint)
                paint.alpha = 150
                drawContext.canvas.nativeCanvas.drawText("%02d".format(h[i].time.hour), x.coerceIn(12f, w - 12f), size.height - 2.dp.toPx(), paint)
                paint.alpha = 255
            }
        }
        drawCircle(accent, 3.dp.toPx(), Offset(0f, y(values[0])))
    }
}

private fun compass(deg: Int): String = listOf("U", "TL", "T", "TG", "S", "BD", "B", "BL")[((deg % 360 + 22) / 45) % 8]

private fun uvLevel(uv: Double) = when { uv >= 11 -> "Ekstrem"; uv >= 8 -> "Sangat tinggi"; uv >= 6 -> "Tinggi"; uv >= 3 -> "Sedang"; else -> "Rendah" }

private fun aqiLevel(a: Int) = when { a > 200 -> "Sangat tidak sehat"; a > 150 -> "Tidak sehat"; a > 100 -> "Tidak sehat (sensitif)"; a > 50 -> "Sedang"; else -> "Baik" }

/** Ringkasan cuaca dalam kalimat pendek. */
private fun summary(d: WeatherFull, t: (Double) -> Int): List<String> {
    val out = mutableListOf<String>()
    val cur = d.now
    out += ln("Sekarang ", "Now ") + tr(SaoWeatherApi.describe(cur.code, cur.isDay).first).lowercase() + ", ${t(cur.temp)}° " + ln("(terasa ", "(feels like ") + "${t(d.feels)}°)."
    val rainHour = d.hourly.take(12).firstOrNull { it.rain >= 50 }
    out += if (rainHour != null) ln("Kemungkinan hujan sekitar jam ", "Rain likely around ") + "%02d:00".format(rainHour.time.hour) + " (${rainHour.rain}%). " + ln("Bawa payung.", "Take an umbrella.")
    else ln("Tidak ada hujan berarti dalam 12 jam ke depan.", "No significant rain in the next 12 hours.")
    val today = d.daily.firstOrNull()
    if (today != null) {
        if (today.uv >= 8) out += ln("UV sangat tinggi siang ini (", "Very high UV around midday (") + "%.0f".format(today.uv) + ln("). Pakai tabir surya dan topi.", "). Use sunscreen and a hat.")
        else if (today.uv >= 6) out += ln("UV tinggi siang ini. Hindari terik jam 11–14.", "High UV at midday. Avoid the sun 11:00–14:00.")
        if (today.windMax >= 30) out += ln("Angin kencang hingga ", "Strong wind up to ") + "${today.windMax.toInt()} km/j."
        if (today.max >= 33) out += ln("Cuaca panas, minum air yang cukup.", "Hot day, drink enough water.")
    }
    d.aqi?.let { if (it > 100) out += ln("Kualitas udara kurang sehat. Kurangi aktivitas berat di luar.", "Air quality is unhealthy. Limit heavy outdoor activity.") }
    d.daily.getOrNull(1)?.let { tm ->
        out += ln("Besok: ", "Tomorrow: ") + tr(SaoWeatherApi.describe(tm.code, true).first).lowercase() + ", ${t(tm.min)}°–${t(tm.max)}°, " + ln("hujan ", "rain ") + "${tm.rain}%."
    }
    return out
}

/** Skor aktivitas 0..10 dari jam siang (06–18) dalam 24 jam ke depan. */
private fun activities(d: WeatherFull): List<Pair<String, Int>> {
    val day = d.hourly.filter { it.time.hour in 6..18 }.ifEmpty { d.hourly }
    val rain = day.maxOfOrNull { it.rain } ?: 0
    val temp = day.map { it.temp }.average().takeIf { !it.isNaN() } ?: d.now.temp
    val uv = day.maxOfOrNull { it.uv } ?: 0.0
    val wind = day.maxOfOrNull { it.wind } ?: 0.0
    val aqiPen = d.aqi?.let { if (it > 150) 4 else if (it > 100) 2 else 0 } ?: 0
    fun clamp(v: Double) = v.coerceIn(0.0, 10.0).toInt()
    val tempPen = when { temp > 34 -> 3.0; temp > 31 -> 1.5; temp < 12 -> 2.0; else -> 0.0 }
    return listOf(
        tr("Jalan kaki / lari") to clamp(10 - rain / 12.0 - tempPen - (if (uv >= 8) 1.5 else 0.0) - aqiPen),
        tr("Bersepeda") to clamp(10 - rain / 11.0 - tempPen - wind / 10.0 - aqiPen),
        tr("Jemur pakaian") to clamp(10 - rain / 8.0 - d.cloud / 25.0 + (if (uv >= 5) 1.0 else 0.0)),
        tr("Cuci kendaraan") to clamp(10 - (d.daily.take(2).maxOfOrNull { it.rain } ?: rain) / 9.0),
        tr("Piknik / luar ruang") to clamp(10 - rain / 10.0 - tempPen - wind / 12.0 - aqiPen),
    )
}
