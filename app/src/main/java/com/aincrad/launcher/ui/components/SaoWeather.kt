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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoColorScheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

/** Data cuaca saat ini (Open-Meteo, gratis tanpa API key). */
data class WeatherNow(
    val city: String,
    val temp: Double,
    val code: Int,
    val isDay: Boolean,
    val humidity: Int,
    val wind: Double,
    val max: Double,
    val min: Double,
    val time: Long,
)

data class GeoPlace(val name: String, val lat: Double, val lon: Double)

/** Satu jam prakiraan. */
data class HourW(val time: LocalDateTime, val temp: Double, val code: Int, val day: Boolean, val rain: Int, val uv: Double, val wind: Double)

/** Satu hari prakiraan. */
data class DayW(
    val date: LocalDate, val code: Int, val max: Double, val min: Double, val rain: Int, val uv: Double,
    val sunrise: String, val sunset: String, val windMax: Double, val precip: Double,
)

/** Data lengkap untuk layar cuaca. */
data class WeatherFull(
    val now: WeatherNow,
    val feels: Double,
    val pressure: Double,
    val windDir: Int,
    val gusts: Double,
    val cloud: Int,
    val precip: Double,
    val visibility: Double,
    val uv: Double,
    val aqi: Int?,
    val pm25: Double?,
    val hourly: List<HourW>,
    val daily: List<DayW>,
)

object SaoWeatherApi {
    @Volatile private var cache: Pair<String, WeatherFull>? = null

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 SAOLauncherX")
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    /** Lokasi perkiraan dari alamat IP (tanpa izin GPS). */
    private fun ipLocation(): GeoPlace? = runCatching {
        val j = JSONObject(get("https://ipwho.is/"))
        GeoPlace(j.optString("city", "Lokasi"), j.getDouble("latitude"), j.getDouble("longitude"))
    }.recoverCatching {
        val j = JSONObject(get("https://ipapi.co/json/"))
        GeoPlace(j.optString("city", "Lokasi"), j.getDouble("latitude"), j.getDouble("longitude"))
    }.getOrNull()

    /** Cari kota (untuk pengaturan). */
    suspend fun search(q: String): List<GeoPlace> = withContext(Dispatchers.IO) {
        runCatching {
            val j = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=6&language=id&name=" + URLEncoder.encode(q, "UTF-8")))
            val arr = j.optJSONArray("results") ?: return@runCatching emptyList()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                GeoPlace(listOfNotNull(o.optString("name"), o.optString("admin1").takeIf { it.isNotBlank() }, o.optString("country").takeIf { it.isNotBlank() }).joinToString(", "), o.getDouble("latitude"), o.getDouble("longitude"))
            }
        }.getOrDefault(emptyList())
    }

    /** Cuaca saat ini (untuk widget). */
    suspend fun load(place: String, force: Boolean = false): WeatherNow? = loadFull(place, force)?.now

    /** Cached tanpa jaringan. */
    fun cached(place: String): WeatherFull? = cache?.takeIf { it.first == place }?.second

    /** place: "nama|lat|lon" atau kosong = otomatis lewat IP. Cache 30 menit. */
    suspend fun loadFull(place: String, force: Boolean = false): WeatherFull? = withContext(Dispatchers.IO) {
        cache?.let { (k, w) -> if (!force && k == place && System.currentTimeMillis() - w.now.time < 30 * 60_000L) return@withContext w }
        runCatching {
            val p = place.split("|").takeIf { it.size == 3 }?.let { GeoPlace(it[0], it[1].toDouble(), it[2].toDouble()) } ?: ipLocation() ?: return@runCatching null
            val j = JSONObject(get(
                "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
                    "&current=temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m,wind_speed_10m,wind_direction_10m,wind_gusts_10m,surface_pressure,cloud_cover,precipitation,visibility,uv_index" +
                    "&hourly=temperature_2m,weather_code,is_day,precipitation_probability,uv_index,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max,sunrise,sunset,wind_speed_10m_max,precipitation_sum" +
                    "&forecast_days=7&timezone=auto",
            ))
            val cur = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            val h = j.getJSONObject("hourly")
            val curTime = runCatching { LocalDateTime.parse(cur.getString("time")) }.getOrElse { LocalDateTime.now() }.withMinute(0)
            val ht = h.getJSONArray("time")
            val hourly = (0 until ht.length()).mapNotNull { i ->
                val t = LocalDateTime.parse(ht.getString(i))
                if (t.isBefore(curTime)) null else HourW(
                    t, h.getJSONArray("temperature_2m").optDouble(i), h.getJSONArray("weather_code").optInt(i),
                    h.getJSONArray("is_day").optInt(i, 1) == 1, h.getJSONArray("precipitation_probability").optInt(i),
                    h.getJSONArray("uv_index").optDouble(i, 0.0), h.getJSONArray("wind_speed_10m").optDouble(i, 0.0),
                )
            }.take(24)
            fun hm(s: String) = s.substringAfter('T').take(5)
            val dt = d.getJSONArray("time")
            val daily = (0 until dt.length()).map { i ->
                DayW(
                    LocalDate.parse(dt.getString(i)), d.getJSONArray("weather_code").optInt(i),
                    d.getJSONArray("temperature_2m_max").optDouble(i), d.getJSONArray("temperature_2m_min").optDouble(i),
                    d.getJSONArray("precipitation_probability_max").optInt(i), d.getJSONArray("uv_index_max").optDouble(i, 0.0),
                    hm(d.getJSONArray("sunrise").optString(i)), hm(d.getJSONArray("sunset").optString(i)),
                    d.getJSONArray("wind_speed_10m_max").optDouble(i, 0.0), d.getJSONArray("precipitation_sum").optDouble(i, 0.0),
                )
            }
            val aq = runCatching {
                JSONObject(get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${p.lat}&longitude=${p.lon}&current=us_aqi,pm2_5")).getJSONObject("current")
            }.getOrNull()
            val now = WeatherNow(
                city = p.name.substringBefore(","),
                temp = cur.getDouble("temperature_2m"),
                code = cur.getInt("weather_code"),
                isDay = cur.optInt("is_day", 1) == 1,
                humidity = cur.optInt("relative_humidity_2m"),
                wind = cur.optDouble("wind_speed_10m", 0.0),
                max = daily.firstOrNull()?.max ?: cur.getDouble("temperature_2m"),
                min = daily.firstOrNull()?.min ?: cur.getDouble("temperature_2m"),
                time = System.currentTimeMillis(),
            )
            WeatherFull(
                now = now,
                feels = cur.optDouble("apparent_temperature", now.temp),
                pressure = cur.optDouble("surface_pressure", 0.0),
                windDir = cur.optInt("wind_direction_10m"),
                gusts = cur.optDouble("wind_gusts_10m", 0.0),
                cloud = cur.optInt("cloud_cover"),
                precip = cur.optDouble("precipitation", 0.0),
                visibility = cur.optDouble("visibility", 0.0),
                uv = cur.optDouble("uv_index", 0.0),
                aqi = aq?.optInt("us_aqi", -1)?.takeIf { it >= 0 },
                pm25 = aq?.optDouble("pm2_5")?.takeIf { !it.isNaN() },
                hourly = hourly,
                daily = daily,
            ).also { cache = place to it }
        }.getOrNull()
    }

    fun describe(code: Int, day: Boolean): Pair<String, ImageVector> = when (code) {
        0 -> "Cerah" to (if (day) Icons.Filled.WbSunny else Icons.Filled.NightsStay)
        1, 2 -> "Berawan sebagian" to Icons.Filled.CloudQueue
        3 -> "Mendung" to Icons.Filled.Cloud
        45, 48 -> "Berkabut" to Icons.Filled.Dehaze
        in 51..57 -> "Gerimis" to Icons.Filled.Grain
        in 61..67, in 80..82 -> "Hujan" to Icons.Filled.Umbrella
        in 71..77, 85, 86 -> "Salju" to Icons.Filled.AcUnit
        in 95..99 -> "Badai petir" to Icons.Filled.Thunderstorm
        else -> "—" to Icons.Filled.Cloud
    }
}

/** Nama gaya widget cuaca (indeks = HomeStyle.weatherStyle). */
val WeatherStyleNames = listOf("SAO", "Ringkas", "Detail + per jam", "Lebar (jam + cuaca)", "Kartu")

/** Widget cuaca online (diperbarui tiap 30 menit). */
@Composable
fun WeatherCard(
    colors: SaoColorScheme, place: String, scale: Float = 1f, modifier: Modifier = Modifier, framed: Boolean = false, fahrenheit: Boolean = false,
    font: androidx.compose.ui.text.font.FontFamily? = null, tint: Color? = null, iconStyle: Int = 1,
    style: Int = 0, hiLo: Boolean = true, humid: Boolean = true, wind: Boolean = false, h12: Boolean = false,
) {
    fun t(c: Double) = if (fahrenheit) (c * 9.0 / 5.0 + 32.0).toInt() else c.toInt()
    var w by remember(place) { mutableStateOf(SaoWeatherApi.cached(place)) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(place) {
        while (true) {
            val r = SaoWeatherApi.loadFull(place)
            if (r != null) { w = r; failed = false } else failed = w == null
            delay(if (r == null) 60_000L else 30 * 60_000L)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    val framed = framed || style == 4
    val main = tint ?: if (framed) colors.textPrimary else colors.hudText
    val sub = tint?.copy(alpha = 0.8f) ?: if (framed) colors.textSecondary else colors.hudText.copy(alpha = 0.85f)
    fun androidx.compose.ui.text.TextStyle.f() = if (font != null) copy(fontFamily = font) else this
    Column(
        if (framed) modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(colors.panelBackground.copy(alpha = 0.78f), colors.panelBackgroundAlt.copy(alpha = 0.6f))))
            .border(1.dp, Brush.linearGradient(listOf(colors.accent.copy(alpha = 0.15f), colors.accent)), shape)
            .padding(horizontal = 14.dp * scale, vertical = 10.dp * scale)
        else modifier.padding(horizontal = 4.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        val shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = if (framed) 0f else 0.45f), Offset(1.5f, 1.5f), 4f)
        val cap = SaoTypography.hudDate.copy(fontSize = SaoTypography.hudDate.fontSize * scale, shadow = shadow).f()
        val full = w
        if (full == null) {
            Text(if (failed) "Cuaca offline" else "Memuat cuaca…", style = cap, color = sub)
            return@Column
        }
        val cur = full.now
        val label = tr(SaoWeatherApi.describe(cur.code, cur.isDay).first)
        val big = SaoTypography.hudClock.copy(fontSize = SaoTypography.hudClock.fontSize * scale, shadow = shadow).f()
        val small = SaoTypography.hudClockSeconds.copy(fontSize = SaoTypography.hudClockSeconds.fontSize * scale * 0.8f, shadow = shadow).f()
        val extra = listOfNotNull(
            if (humid) "💧${cur.humidity}%" else null,
            if (wind) "${cur.wind.toInt()} km/j" else null,
        ).joinToString(" · ")
        val condLine = (label.uppercase() + if (extra.isNotEmpty()) " · $extra" else "")

        @Composable
        fun tempBlock() {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${t(cur.temp)}°", style = big, color = main)
                if (hiLo) Column(Modifier.padding(start = 6.dp, bottom = 8.dp * scale)) {
                    Text("↑${t(cur.max)}°", style = small, color = sub, maxLines = 1)
                    Text("↓${t(cur.min)}°", style = small, color = sub, maxLines = 1)
                }
            }
        }

        when (style) {
            // Kartu: seperti kartu jam (titik aksen + judul, ikon besar, suhu, kondisi, 3 jam ke depan)
            4 -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(colors.accent))
                    Spacer(Modifier.width(6.dp))
                    Text(cur.city.uppercase(), style = cap.copy(fontSize = cap.fontSize * 0.9f), color = colors.accent, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherIcon(cur.code, cur.isDay, if (iconStyle == 0) 1 else iconStyle, main, Modifier.size(56.dp * scale))
                    Spacer(Modifier.width(10.dp * scale))
                    tempBlock()
                }
                Text(condLine, style = cap, color = sub, maxLines = 1)
                if (full.hourly.size > 3) Row(Modifier.padding(top = 4.dp * scale)) {
                    full.hourly.drop(1).filterIndexed { i, _ -> i % 3 == 0 }.take(3).forEach { hw ->
                        Row(Modifier.padding(end = 12.dp * scale), verticalAlignment = Alignment.CenterVertically) {
                            Text("%02d ".format(hw.time.hour), style = cap, color = sub)
                            WeatherIcon(hw.code, hw.day, 1, main, Modifier.size(16.dp * scale))
                            Text(" ${t(hw.temp)}°", style = cap, color = main)
                        }
                    }
                }
            }
            1 -> Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(cur.code, cur.isDay, iconStyle, main, Modifier.size(46.dp * scale))
                Spacer(Modifier.width(8.dp * scale))
                Column {
                    Text("${t(cur.temp)}°", style = big.copy(fontSize = big.fontSize * 0.8f), color = main)
                    Text(cur.city.uppercase(), style = cap, color = sub, maxLines = 1)
                }
            }
            3 -> {
                val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000L - System.currentTimeMillis() % 1000L) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(cur.city, style = cap, color = main, maxLines = 1)
                        val hh = if (h12) (now.hour % 12).let { if (it == 0) 12 else it } else now.hour
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("%02d:%02d".format(hh, now.minute), style = big, color = main)
                            if (h12) Text(if (now.hour < 12) "am" else "pm", style = small, color = sub, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp * scale))
                        }
                        Text(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = cap, color = sub, maxLines = 1)
                    }
                    Spacer(Modifier.width(18.dp * scale))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${t(cur.temp)}°", style = big.copy(fontSize = big.fontSize * 0.8f), color = main)
                            Spacer(Modifier.width(6.dp))
                            WeatherIcon(cur.code, cur.isDay, iconStyle, main, Modifier.size(44.dp * scale))
                        }
                        Text(label, style = cap, color = sub, maxLines = 1)
                    }
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherIcon(cur.code, cur.isDay, iconStyle, main, Modifier.size(70.dp * scale))
                    Spacer(Modifier.width(10.dp * scale))
                    Column {
                        Text(cur.city.uppercase(), style = cap, color = if (framed) colors.accent else main, maxLines = 1)
                        tempBlock()
                        Text(condLine, style = cap, color = sub, maxLines = 1)
                    }
                }
                if (style == 2 && full.hourly.isNotEmpty()) {
                    Spacer(Modifier.size(6.dp * scale))
                    Row {
                        full.hourly.drop(1).filterIndexed { i, _ -> i % 2 == 0 }.take(5).forEach { hw ->
                            Column(Modifier.padding(end = 10.dp * scale), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("%02d".format(hw.time.hour), style = cap, color = sub)
                                WeatherIcon(hw.code, hw.day, iconStyle, main, Modifier.size(22.dp * scale))
                                Text("${t(hw.temp)}°", style = cap, color = main)
                                if (hw.rain >= 30) Text("${hw.rain}%", style = cap.copy(fontSize = cap.fontSize * 0.8f), color = Color(0xFF64B5F6))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Ikon cuaca dalam beberapa gaya: 0 SAO (satu warna), 1 berwarna, 2 garis, 3 emoji. */
@Composable
fun WeatherIcon(code: Int, day: Boolean, style: Int, tint: Color, modifier: Modifier) {
    val (label, _) = SaoWeatherApi.describe(code, day)
    when (style) {
        3 -> {
            val e = when (code) {
                0 -> if (day) "☀️" else "🌙"; 1, 2 -> if (day) "⛅" else "☁️"; 3 -> "☁️"; 45, 48 -> "🌫️"
                in 51..57 -> "🌦️"; in 61..67, in 80..82 -> "🌧️"; in 71..77, 85, 86 -> "❄️"; in 95..99 -> "⛈️"; else -> "☁️"
            }
            Box(modifier, contentAlignment = Alignment.Center) {
                Text(e, fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { 46.dp.toSp() })
            }
        }
        2 -> {
            val vec = when (code) {
                0 -> if (day) Icons.Outlined.WbSunny else Icons.Outlined.NightsStay
                1, 2 -> Icons.Outlined.WbCloudy
                3, 45, 48 -> Icons.Outlined.Cloud
                in 51..67, in 80..82 -> Icons.Outlined.Umbrella
                in 71..77, 85, 86 -> Icons.Outlined.AcUnit
                in 95..99 -> Icons.Outlined.Thunderstorm
                else -> Icons.Outlined.Cloud
            }
            Icon(vec, contentDescription = label, tint = tint, modifier = modifier)
        }
        else -> Canvas(modifier) { drawWeatherGlyph(code, day, style == 1, tint) }
    }
}

/** Ikon cuaca digambar sendiri (matahari, bulan, awan, hujan, salju, petir, kabut). */
fun DrawScope.drawWeatherGlyph(code: Int, day: Boolean, colored: Boolean, tint: Color) {
    val w = size.minDimension
    val sunC = if (colored) Color(0xFFFFC107) else tint
    val moonC = if (colored) Color(0xFFFFF3B0) else tint
    val cloudC = if (colored) Color(0xFFF2F5F7) else tint
    val cloudShade = if (colored) Color(0xFFB8C4CC) else tint.copy(alpha = 0.55f)
    val rainC = if (colored) Color(0xFF4FC3F7) else tint
    val boltC = if (colored) Color(0xFFFFD600) else tint
    val ox = (size.width - w) / 2f; val oy = (size.height - w) / 2f
    fun p(x: Float, y: Float) = Offset(ox + x * w, oy + y * w)

    fun sun(cx: Float, cy: Float, r: Float) {
        drawCircle(sunC, r * w, p(cx, cy))
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val a1 = p(cx + (r + 0.07f) * cos(a).toFloat(), cy + (r + 0.07f) * sin(a).toFloat())
            val a2 = p(cx + (r + 0.16f) * cos(a).toFloat(), cy + (r + 0.16f) * sin(a).toFloat())
            drawLine(sunC, a1, a2, w * 0.05f, cap = StrokeCap.Round)
        }
    }
    fun moon(cx: Float, cy: Float, r: Float) {
        val path = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(p(cx - r, cy - r), Size(r * 2 * w, r * 2 * w)))
        }
        val cut = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(p(cx - r + r * 0.7f, cy - r - r * 0.25f), Size(r * 2 * w, r * 2 * w)))
        }
        drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, path, cut), moonC)
    }
    fun cloud(cx: Float, cy: Float, s: Float, shade: Boolean = false) {
        val c = if (shade) cloudShade else cloudC
        drawCircle(c, 0.16f * s * w, p(cx - 0.14f * s, cy + 0.02f * s))
        drawCircle(c, 0.22f * s * w, p(cx + 0.02f * s, cy - 0.06f * s))
        drawCircle(c, 0.15f * s * w, p(cx + 0.19f * s, cy + 0.03f * s))
        drawRoundRect(c, p(cx - 0.30f * s, cy + 0.0f * s), Size(0.64f * s * w, 0.18f * s * w), androidx.compose.ui.geometry.CornerRadius(0.09f * s * w))
    }
    val sky = { if (day) sun(0.34f, 0.32f, 0.17f) else moon(0.36f, 0.32f, 0.2f) }
    when (code) {
        0 -> if (day) sun(0.5f, 0.5f, 0.22f) else moon(0.5f, 0.5f, 0.3f)
        1, 2 -> { sky(); cloud(0.56f, 0.6f, 0.9f) }
        3 -> { cloud(0.62f, 0.4f, 0.75f, shade = true); cloud(0.48f, 0.58f, 1f) }
        45, 48 -> {
            cloud(0.5f, 0.38f, 0.85f, shade = true)
            for (i in 0 until 3) drawLine(cloudC, p(0.15f + i * 0.04f, 0.66f + i * 0.1f), p(0.85f - i * 0.04f, 0.66f + i * 0.1f), w * 0.05f, cap = StrokeCap.Round)
        }
        in 51..57 -> {
            cloud(0.5f, 0.4f, 1f)
            for (i in 0 until 4) drawCircle(rainC, w * 0.035f, p(0.28f + i * 0.15f, 0.78f + (i % 2) * 0.08f))
        }
        in 61..67, in 80..82 -> {
            cloud(0.5f, 0.38f, 1f)
            for (i in 0 until 4) drawLine(rainC, p(0.3f + i * 0.14f, 0.68f), p(0.25f + i * 0.14f, 0.88f), w * 0.05f, cap = StrokeCap.Round)
        }
        in 71..77, 85, 86 -> {
            cloud(0.5f, 0.38f, 1f)
            for (i in 0 until 3) {
                val c = p(0.3f + i * 0.2f, 0.78f + (i % 2) * 0.06f)
                for (k in 0 until 3) {
                    val a = Math.toRadians(k * 60.0)
                    val d = Offset(w * 0.06f * cos(a).toFloat(), w * 0.06f * sin(a).toFloat())
                    drawLine(rainC.copy(alpha = 1f).let { if (colored) Color.White else it }, c - d, c + d, w * 0.025f, cap = StrokeCap.Round)
                }
            }
        }
        in 95..99 -> {
            cloud(0.5f, 0.36f, 1f, shade = true)
            val bolt = Path().apply {
                moveTo(p(0.52f, 0.56f).x, p(0.52f, 0.56f).y)
                lineTo(p(0.38f, 0.78f).x, p(0.38f, 0.78f).y)
                lineTo(p(0.5f, 0.78f).x, p(0.5f, 0.78f).y)
                lineTo(p(0.42f, 0.98f).x, p(0.42f, 0.98f).y)
                lineTo(p(0.64f, 0.7f).x, p(0.64f, 0.7f).y)
                lineTo(p(0.52f, 0.7f).x, p(0.52f, 0.7f).y)
                close()
            }
            drawPath(bolt, boltC)
        }
        else -> cloud(0.5f, 0.5f, 1f)
    }
}
