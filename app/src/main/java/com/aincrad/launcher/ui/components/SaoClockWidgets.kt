package com.aincrad.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.ln
import com.aincrad.launcher.ui.theme.SaoColorScheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Nama gaya jam (indeks = HomeStyle.clockStyle). */
val ClockStyleNames = listOf(
    "Digital SAO", "Analog SAO", "Minimal", "Kartu", "Bertumpuk", "Sudut", "Hari + Jam", "Analog Klasik", "Cincin", "Teks",
)

/** Jam utama layar Home dalam 10 gaya. */
@Composable
fun HudClock(
    colors: SaoColorScheme,
    style: Int = 0,
    scale: Float = 1f,
    showSeconds: Boolean = true,
    showDate: Boolean = true,
    font: FontFamily? = null,
    tint: Color? = null,
    h12: Boolean = false,
    ampm: Boolean = true,
    minTint: Color? = null,
    dateTint: Color? = null,
) {
    val colors = if (tint == null) colors else colors.copy(hudText = tint, textPrimary = tint, textSecondary = tint.copy(alpha = 0.8f), accent = colors.accent)
    val locale: Locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }
    val shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(1.5f, 1.5f), 4f)
    fun TextStyle.f(mul: Float = 1f) = copy(fontSize = fontSize * scale * mul, shadow = shadow).let { if (font != null) it.copy(fontFamily = font) else it }
    val big = SaoTypography.hudClock.f()
    val sec = SaoTypography.hudClockSeconds.f()
    val date = SaoTypography.hudDate.f()
    val main = colors.hudText
    val minC = minTint ?: main
    val dateC = dateTint ?: main.copy(alpha = 0.9f)
    val hh = if (h12) (now.hour % 12).let { if (it == 0) 12 else it } else now.hour
    val hs = "%02d".format(hh)
    val ms = "%02d".format(now.minute)
    val ss = "%02d".format(now.second)
    val ap = if (h12 && ampm) (if (now.hour < 12) "AM" else "PM") else ""
    val dateFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", locale) }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE", locale) }
    val dayLong = remember(locale) { DateTimeFormatter.ofPattern("EEEE", locale) }
    val dateLong = remember(locale) { DateTimeFormatter.ofPattern("d MMMM yyyy", locale) }

    @Composable
    fun timeRow(style: TextStyle, secStyle: TextStyle = sec) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$hs:", style = style, color = main)
            Text(ms, style = style, color = minC)
            if (showSeconds) Text(":$ss", style = secStyle, color = main.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 6.dp * scale, start = 2.dp))
            if (ap.isNotEmpty()) Text(ap, style = secStyle.copy(fontSize = secStyle.fontSize * 0.8f), color = main.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 6.dp * scale, start = 4.dp))
        }
    }

    @Composable
    fun dateLine() {
        if (showDate) Text(now.format(dateFmt).uppercase(locale), style = date, color = dateC)
    }

    when (style) {
        1, 7 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(120.dp * scale)) {
                if (style == 1) analogSao(now, showSeconds, main, colors.accent, colors.hudBarTrack)
                else analogClassic(now, showSeconds, colors.accent)
            }
            if (showDate) {
                Spacer(Modifier.size(4.dp))
                Text(now.format(dateFmt).uppercase(locale), style = date, color = dateC)
            }
        }
        2 -> Column {
            Row(verticalAlignment = Alignment.Bottom) {
                val st = big.copy(fontWeight = FontWeight.Light, fontSize = big.fontSize * 1.5f)
                Text("$hs:", style = st, color = main)
                Text(ms, style = st, color = minC)
                if (ap.isNotEmpty()) Text(ap, style = sec, color = main.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 10.dp * scale, start = 4.dp))
            }
            dateLine()
        }
        3 -> Column(
            Modifier
                .widthIn(min = 200.dp * scale)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(colors.panelBackground.copy(alpha = 0.78f), colors.panelBackgroundAlt.copy(alpha = 0.6f))))
                .border(1.dp, Brush.linearGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.15f))), RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(colors.accent))
                Spacer(Modifier.width(6.dp))
                Text(now.format(dayLong).uppercase(locale), style = date.copy(fontSize = date.fontSize * 0.9f), color = colors.accent)
            }
            timeRow(big)
            if (showDate) Text(now.format(dateLong).uppercase(locale), style = date, color = dateTint ?: colors.textSecondary)
        }
        // Bertumpuk: jam di atas menit
        4 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val st = big.copy(fontSize = big.fontSize * 1.6f, lineHeight = big.fontSize * 1.45f)
            Text(hs, style = st, color = main)
            Text(ms, style = st, color = minTint ?: colors.accent)
            if (ap.isNotEmpty()) Text(ap, style = sec, color = main.copy(alpha = 0.8f))
            if (showDate) Text(now.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale)), style = date, color = dateC)
        }
        // Sudut: jam besar, menit kecil di atas + hari di bawahnya
        5 -> Row(verticalAlignment = Alignment.Top) {
            Text(hs, style = big.copy(fontSize = big.fontSize * 1.5f), color = main)
            Column(Modifier.padding(start = 4.dp, top = 6.dp * scale)) {
                Text(ms, style = big.copy(fontSize = big.fontSize * 0.75f), color = minTint ?: colors.accent)
                if (showDate) Text(now.format(dayFmt).uppercase(locale), style = date, color = dateC)
                if (ap.isNotEmpty()) Text(ap, style = date, color = main.copy(alpha = 0.8f))
            }
        }
        // Hari + jam: HARI | tgl/bln | HH MM
        6 -> Row(verticalAlignment = Alignment.CenterVertically) {
            if (showDate) {
                Text(now.format(dayFmt).uppercase(locale), style = big.copy(fontSize = big.fontSize * 0.8f), color = dateTint ?: colors.accent)
                Column(Modifier.padding(horizontal = 6.dp * scale), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%02d".format(now.dayOfMonth), style = date, color = main)
                    Text("%02d".format(now.monthValue), style = date, color = main)
                }
            }
            Text(hs, style = big, color = main)
            Spacer(Modifier.width(6.dp * scale))
            Text(ms, style = big, color = minC)
            if (ap.isNotEmpty()) Text(ap, style = sec, color = main.copy(alpha = 0.8f), modifier = Modifier.padding(start = 4.dp))
        }
        // Cincin: detik/menit sebagai lingkaran progres
        8 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(130.dp * scale), contentAlignment = Alignment.Center) {
                val ring = minTint ?: Color(0xFFFFD54F)
                Canvas(Modifier.size(130.dp * scale)) {
                    val sw = 7.dp.toPx() * scale
                    val r = size.minDimension / 2f - sw
                    val tl = Offset(center.x - r, center.y - r)
                    val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
                    drawCircle(Color.Black.copy(alpha = 0.35f), r + sw)
                    drawArc(Color.White.copy(alpha = 0.15f), 0f, 360f, false, tl, sz, style = Stroke(sw))
                    val prog = if (showSeconds) (now.second + 1) / 60f else (now.minute + 1) / 60f
                    drawArc(ring, -90f, 360f * prog, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                    for (i in 0 until 12) {
                        val a = Math.toRadians(i * 30.0 - 90)
                        val p1 = Offset(center.x + (r - sw * 1.4f) * cos(a).toFloat(), center.y + (r - sw * 1.4f) * sin(a).toFloat())
                        drawCircle(main.copy(alpha = 0.6f), 1.6.dp.toPx() * scale, p1)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$hs:$ms", style = big.copy(fontSize = big.fontSize * 0.7f), color = main)
                    if (ap.isNotEmpty()) Text(ap, style = date, color = main.copy(alpha = 0.8f))
                }
            }
            dateLine()
        }
        // Teks: "Hari ini, Minggu / 6 Desember / 01 : 45 PM"
        9 -> Column {
            if (showDate) {
                Text(ln("Hari ini, ", "Today, ") + now.format(dayLong), style = date.copy(fontSize = date.fontSize * 1.1f), color = dateC)
                Text(now.format(DateTimeFormatter.ofPattern("d MMMM", locale)), style = date.copy(fontSize = date.fontSize * 1.1f), color = dateC)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$hs : $ms", style = big.copy(fontWeight = FontWeight.Normal), color = main)
                if (ap.isNotEmpty()) Text(" $ap", style = sec, color = minC, modifier = Modifier.padding(bottom = 6.dp * scale))
            }
        }
        else -> Column {
            timeRow(big)
            dateLine()
        }
    }
}

private fun DrawScope.hand(deg: Double, len: Float, w: Float, col: Color, back: Float = 0f) {
    val r = size.minDimension / 2f
    val a = Math.toRadians(deg - 90)
    val s = Offset(center.x - r * back * cos(a).toFloat(), center.y - r * back * sin(a).toFloat())
    drawLine(col, s, Offset(center.x + r * len * cos(a).toFloat(), center.y + r * len * sin(a).toFloat()), w, cap = StrokeCap.Round)
}

private fun DrawScope.analogSao(now: LocalDateTime, sec: Boolean, main: Color, accent: Color, track: Color) {
    val r = size.minDimension / 2f
    drawCircle(track, r)
    drawCircle(accent, r, style = Stroke(3.dp.toPx()))
    for (i in 0 until 12) {
        val a = Math.toRadians(i * 30.0 - 90)
        val o = Offset(center.x + r * 0.92f * cos(a).toFloat(), center.y + r * 0.92f * sin(a).toFloat())
        val k = if (i % 3 == 0) 0.74f else 0.82f
        val inr = Offset(center.x + r * k * cos(a).toFloat(), center.y + r * k * sin(a).toFloat())
        drawLine(main, inr, o, (if (i % 3 == 0) 3f else 1.5f).dp.toPx())
    }
    hand((now.hour % 12 + now.minute / 60.0) * 30, 0.5f, 5.dp.toPx(), main)
    hand((now.minute + now.second / 60.0) * 6, 0.72f, 3.dp.toPx(), main)
    if (sec) hand(now.second * 6.0, 0.82f, 1.5.dp.toPx(), accent, back = 0.15f)
    drawCircle(accent, 4.dp.toPx())
}

private fun DrawScope.analogClassic(now: LocalDateTime, sec: Boolean, accent: Color) {
    val r = size.minDimension / 2f
    drawCircle(Color.Black.copy(alpha = 0.25f), r, center + Offset(0f, 2.dp.toPx()))
    drawCircle(Color(0xFFF7F7F2), r)
    drawCircle(Color(0xFF2B2B2B), r, style = Stroke(2.dp.toPx()))
    for (i in 0 until 60) {
        val a = Math.toRadians(i * 6.0 - 90)
        val k = if (i % 5 == 0) 0.86f else 0.91f
        drawLine(
            Color(0xFF333333),
            Offset(center.x + r * k * cos(a).toFloat(), center.y + r * k * sin(a).toFloat()),
            Offset(center.x + r * 0.96f * cos(a).toFloat(), center.y + r * 0.96f * sin(a).toFloat()),
            (if (i % 5 == 0) 2f else 0.8f).dp.toPx(),
        )
    }
    val p = android.graphics.Paint().apply {
        isAntiAlias = true; color = android.graphics.Color.rgb(40, 40, 40); textSize = r * 0.22f
        textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    listOf(12, 3, 6, 9).forEach { n ->
        val a = Math.toRadians(n * 30.0 - 90)
        val x = center.x + r * 0.68f * cos(a).toFloat()
        val y = center.y + r * 0.68f * sin(a).toFloat() + p.textSize * 0.36f
        drawContext.canvas.nativeCanvas.drawText(n.toString(), x, y, p)
    }
    hand((now.hour % 12 + now.minute / 60.0) * 30, 0.48f, 5.dp.toPx(), Color(0xFF1B1B1B), back = 0.1f)
    hand((now.minute + now.second / 60.0) * 6, 0.72f, 3.dp.toPx(), Color(0xFF1B1B1B), back = 0.1f)
    if (sec) hand(now.second * 6.0, 0.84f, 1.4.dp.toPx(), Color(0xFFE53935), back = 0.2f)
    drawCircle(Color(0xFFE53935), 3.5.dp.toPx())
    drawCircle(accent.copy(alpha = 0f), 1f)
}

/**
 * Buka aplikasi Jam/Alarm bawaan HP. Aplikasi pihak ketiga yang ikut mendaftar untuk
 * "tampilkan alarm" (mis. launcher tiruan iOS) dilewati karena bisa crash.
 */
fun openSystemClock(ctx: android.content.Context) {
    val pm = ctx.packageManager
    val base = android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
    @Suppress("DEPRECATION")
    val list = runCatching { pm.queryIntentActivities(base, 0) }.getOrDefault(emptyList())
    val known = listOf("com.android.deskclock", "com.google.android.deskclock", "com.miui.clock", "com.sec.android.app.clockpackage")
    val pick = list.firstOrNull { it.activityInfo.packageName in known }
        ?: list.firstOrNull { (it.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 }
    val intent = if (pick != null) android.content.Intent(base).setClassName(pick.activityInfo.packageName, pick.activityInfo.name)
    else known.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) } ?: base
    runCatching { ctx.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
