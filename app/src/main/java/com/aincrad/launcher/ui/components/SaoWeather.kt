package com.aincrad.launcher.ui.components

import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.theme.SaoColorScheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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

object SaoWeatherApi {
    @Volatile private var cache: Pair<String, WeatherNow>? = null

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

    /** place: "nama|lat|lon" atau kosong = otomatis lewat IP. Cache 30 menit. */
    suspend fun load(place: String, force: Boolean = false): WeatherNow? = withContext(Dispatchers.IO) {
        cache?.let { (k, w) -> if (!force && k == place && System.currentTimeMillis() - w.time < 30 * 60_000L) return@withContext w }
        runCatching {
            val p = place.split("|").takeIf { it.size == 3 }?.let { GeoPlace(it[0], it[1].toDouble(), it[2].toDouble()) } ?: ipLocation() ?: return@runCatching null
            val j = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}&current=temperature_2m,weather_code,is_day,relative_humidity_2m,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"))
            val cur = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            WeatherNow(
                city = p.name.substringBefore(","),
                temp = cur.getDouble("temperature_2m"),
                code = cur.getInt("weather_code"),
                isDay = cur.optInt("is_day", 1) == 1,
                humidity = cur.optInt("relative_humidity_2m"),
                wind = cur.optDouble("wind_speed_10m"),
                max = d.getJSONArray("temperature_2m_max").getDouble(0),
                min = d.getJSONArray("temperature_2m_min").getDouble(0),
                time = System.currentTimeMillis(),
            ).also { cache = place to it }
        }.getOrNull()
    }

    fun describe(code: Int, day: Boolean): Pair<String, ImageVector> = when (code) {
        0 -> (if (day) "Cerah" else "Cerah") to (if (day) Icons.Filled.WbSunny else Icons.Filled.NightsStay)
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

/** Kartu cuaca online (diperbarui tiap 30 menit). */
@Composable
fun WeatherCard(colors: SaoColorScheme, place: String, scale: Float = 1f, modifier: Modifier = Modifier, framed: Boolean = false, fahrenheit: Boolean = false,
    font: androidx.compose.ui.text.font.FontFamily? = null, tint: Color? = null, iconStyle: Int = 1) {
    fun t(c: Double) = if (fahrenheit) (c * 9.0 / 5.0 + 32.0).toInt() else c.toInt()
    var w by remember { mutableStateOf<WeatherNow?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(place) {
        while (true) {
            val r = SaoWeatherApi.load(place)
            if (r != null) { w = r; failed = false } else failed = w == null
            delay(if (r == null) 60_000L else 30 * 60_000L)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    // Gaya SAO (seperti jam): tanpa kotak & border, hanya isi. framed = gaya "Kartu".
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
    ) {
        val shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = if (framed) 0f else 0.45f), androidx.compose.ui.geometry.Offset(1.5f, 1.5f), 4f)
        val cap = SaoTypography.hudDate.copy(fontSize = SaoTypography.hudDate.fontSize * scale, shadow = shadow).f()
        val cur = w
        if (cur == null) {
            Text(if (failed) "Cuaca offline" else "Memuat cuaca…", style = cap, color = sub)
            return@Column
        }
        val (label, icon) = SaoWeatherApi.describe(cur.code, cur.isDay)
        val big = SaoTypography.hudClock.copy(fontSize = SaoTypography.hudClock.fontSize * scale, shadow = shadow).f()
        val small = SaoTypography.hudClockSeconds.copy(fontSize = SaoTypography.hudClockSeconds.fontSize * scale * 0.8f, shadow = shadow).f()
        // Ikon cuaca = titik utama; kolom kanan: kota, suhu (seukuran jam) + ↑↓, kondisi (sejajar tanggal)
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(cur.code, cur.isDay, iconStyle, main, Modifier.size(70.dp * scale))
            Spacer(Modifier.width(10.dp * scale))
            Column {
                Text(cur.city.uppercase(), style = cap, color = if (framed) colors.accent else main, maxLines = 1)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${t(cur.temp)}°", style = big, color = main)
                    Column(Modifier.padding(start = 6.dp, bottom = 8.dp * scale)) {
                        Text("↑${t(cur.max)}°", style = small, color = sub, maxLines = 1)
                        Text("↓${t(cur.min)}°", style = small, color = sub, maxLines = 1)
                    }
                }
                Text("${label.uppercase()} · ${cur.humidity}%", style = cap, color = sub, maxLines = 1)
            }
        }
    }
}


/** Ikon cuaca dalam beberapa gaya: 0 SAO (satu warna), 1 berwarna, 2 garis, 3 emoji. */
@Composable
fun WeatherIcon(code: Int, day: Boolean, style: Int, tint: Color, modifier: Modifier) {
    val (label, filled) = SaoWeatherApi.describe(code, day)
    if (style == 3) {
        val e = when (code) {
            0 -> if (day) "☀️" else "🌙"; 1, 2 -> if (day) "⛅" else "☁️"; 3 -> "☁️"; 45, 48 -> "🌫️"
            in 51..57 -> "🌦️"; in 61..67, in 80..82 -> "🌧️"; in 71..77, 85, 86 -> "❄️"; in 95..99 -> "⛈️"; else -> "☁️"
        }
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(e, fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { 46.dp.toSp() })
        }
        return
    }
    val vec = if (style == 2) when (code) {
        0 -> if (day) androidx.compose.material.icons.Icons.Outlined.WbSunny else androidx.compose.material.icons.Icons.Outlined.NightsStay
        1, 2 -> androidx.compose.material.icons.Icons.Outlined.WbCloudy
        3 -> androidx.compose.material.icons.Icons.Outlined.Cloud
        in 61..67, in 80..82 -> androidx.compose.material.icons.Icons.Outlined.Umbrella
        in 71..77, 85, 86 -> androidx.compose.material.icons.Icons.Outlined.AcUnit
        in 95..99 -> androidx.compose.material.icons.Icons.Outlined.Thunderstorm
        else -> androidx.compose.material.icons.Icons.Outlined.Cloud
    } else filled
    val col = if (style == 1) when (code) {
        0 -> if (day) Color(0xFFFFC107) else Color(0xFFB0BEC5)
        1, 2 -> Color(0xFFFFE082)
        3, 45, 48 -> Color(0xFFCFD8DC)
        in 51..67, in 80..82 -> Color(0xFF64B5F6)
        in 71..77, 85, 86 -> Color(0xFFB3E5FC)
        in 95..99 -> Color(0xFFB388FF)
        else -> tint
    } else tint
    Icon(vec, contentDescription = label, tint = col, modifier = modifier)
}
