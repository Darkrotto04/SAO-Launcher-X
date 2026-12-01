package com.aincrad.launcher.apps

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Sampul lagu online (uri → url gambar), dipakai loadArt. */
val onlineArt = java.util.concurrent.ConcurrentHashMap<String, String>()

/**
 * Sumber musik online gratis & legal, tanpa iklan:
 *  - Audius: platform musik terbuka, lagu penuh gratis dari artis (API publik).
 *  - Radio Browser: ribuan radio internet dunia & Indonesia (API publik).
 */
object OnlineMusic {
    private const val APP = "SAOLauncherX"
    @Volatile private var audiusHost: String? = null

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "SAOLauncherX/1.0")
        c.setRequestProperty("Accept", "application/json")
        return c.inputStream.bufferedReader().use { it.readText() }.also { c.disconnect() }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun host(): String {
        audiusHost?.let { return it }
        val list = JSONObject(get("https://api.audius.co")).getJSONArray("data")
        val h = list.getString((0 until list.length()).random())
        audiusHost = h
        return h
    }

    private fun audiusTracks(path: String): List<Track> {
        val h = host()
        val data = JSONObject(get("$h$path${if (path.contains('?')) "&" else "?"}app_name=$APP")).getJSONArray("data")
        return (0 until data.length()).mapNotNull { i ->
            val o = data.getJSONObject(i)
            if (o.optBoolean("is_streamable", true).not()) return@mapNotNull null
            val id = o.getString("id")
            val uri = Uri.parse("$h/v1/tracks/$id/stream?app_name=$APP")
            o.optJSONObject("artwork")?.let { a -> (a.optString("480x480").ifBlank { a.optString("150x150") }).takeIf { it.isNotBlank() }?.let { onlineArt[uri.toString()] = it } }
            Track(uri, o.optString("title"), o.optJSONObject("user")?.optString("name").orEmpty(), o.optString("genre", "Audius"), o.optLong("duration") * 1000)
        }
    }

    fun audiusTrending(genre: String? = null): List<Track> = runCatching {
        audiusTracks("/v1/tracks/trending?limit=100" + (genre?.let { "&genre=${enc(it)}" } ?: ""))
    }.getOrElse { audiusHost = null; throw it }
    fun audiusSearch(q: String): List<Track> = runCatching { audiusTracks("/v1/tracks/search?query=${enc(q)}&limit=100") }.getOrElse { audiusHost = null; throw it }

    private fun stations(json: String): List<Track> {
        val a = JSONArray(json)
        return (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }
            if (url.isBlank()) return@mapNotNull null
            val uri = Uri.parse(url)
            o.optString("favicon").takeIf { it.startsWith("http") }?.let { onlineArt[uri.toString()] = it }
            val info = listOf(o.optString("country"), o.optString("codec"), o.optInt("bitrate").takeIf { it > 0 }?.let { "${it}kbps" }).filter { !it.isNullOrBlank() }.joinToString(" · ")
            Track(uri, o.optString("name").trim(), "Radio · $info", o.optString("tags").take(40), 0L)
        }.distinctBy { it.uri.toString() }
    }

    private const val RB = "https://all.api.radio-browser.info/json"
    fun radioIndonesia(): List<Track> = stations(get("$RB/stations/bycountrycodeexact/ID?order=clickcount&reverse=true&limit=80&hidebroken=true"))
    fun radioTop(): List<Track> = stations(get("$RB/stations/topclick/80?hidebroken=true"))
    fun radioSearch(q: String): List<Track> = stations(get("$RB/stations/search?name=${enc(q)}&limit=80&order=clickcount&reverse=true&hidebroken=true"))
}

/** Panel ONLINE di aplikasi Musik. */
@Composable
fun OnlineMusicPane(music: MusicState, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    val prefs = remember { MusicPrefs(ctx) }
    val enabled = prefs.sources
    // Tab sesuai sumber yang diaktifkan di Setelan Musik
    val tabs = buildList {
        if ("CATALOG" in enabled) { add("TOP_ID" to "Top Indonesia"); add("TOP_WORLD" to "Top Dunia") }
        if ("AUDIUS" in enabled) add("AUDIUS" to "Audius")
        if ("ARCHIVE" in enabled) add("ARCHIVE" to "Internet Archive")
        if ("RADIO" in enabled) { add("RADIO_ID" to "Radio Indonesia"); add("RADIO_WORLD" to "Radio Dunia") }
        val ext = MusicSource.entries.filter { !it.inApp && it.name in enabled }
        if (ext.isNotEmpty()) add("EXT" to "Spotify & lainnya ↗")
        if (isEmpty()) add("AUDIUS" to "Audius")
    }
    val key = tabs.getOrElse(tab) { tabs.first() }.first
    var query by remember { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Track>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    // Kategori Audius: luar negeri (genre trending) & Indonesia (pencarian)
    val genres = listOf("Trending Dunia" to null, "🇮🇩 Indonesia" to "q:indonesia", "Lagu Indo" to "q:lagu indonesia", "Dangdut" to "q:dangdut", "Pop" to "Pop", "Hip-Hop" to "Hip-Hop/Rap", "Elektronik" to "Electronic", "Lo-Fi" to "Lo-Fi", "Rock" to "Rock", "R&B" to "R&B/Soul", "Anime" to "q:anime")
    var genre by remember { mutableIntStateOf(0) }

    fun load(q: String) {
        list = null; error = null
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    when (key) {
                        "EXT" -> emptyList()
                        "TOP_ID" -> if (q.isBlank()) CatalogMusic.chart("id") else CatalogMusic.search(q, "id")
                        "TOP_WORLD" -> if (q.isBlank()) CatalogMusic.chart("us") else CatalogMusic.search(q, "us")
                        "ARCHIVE" -> ArchiveMusic.search(q)
                        "AUDIUS" -> if (q.isNotBlank()) OnlineMusic.audiusSearch(q) else genres[genre].second.let { g ->
                            if (g != null && g.startsWith("q:")) OnlineMusic.audiusSearch(g.removePrefix("q:")) else OnlineMusic.audiusTrending(g)
                        }
                        "RADIO_ID" -> if (q.isBlank()) OnlineMusic.radioIndonesia() else OnlineMusic.radioSearch(q)
                        else -> OnlineMusic.radioTop()
                    }
                }
            }
            r.onSuccess { list = it }.onFailure { error = "Gagal memuat (${it.javaClass.simpleName}). Cek koneksi internet." }
        }
    }
    LaunchedEffect(key, reload, genre) { load(query) }

    Column(modifier) {
        FilterChips(tabs.map { it.second }, tabs.indexOfFirst { it.first == key }, { tab = it; query = "" })
        Row(
            Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = SaoAppColors.Muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(
                    when (key) { "TOP_ID", "TOP_WORLD" -> "Cari lagu / artis apa saja"; "AUDIUS" -> "Cari lagu / artis di Audius"; "ARCHIVE" -> "Cari di Internet Archive"; "EXT" -> "Ketik judul lagu, lalu pilih aplikasi"; else -> "Cari stasiun radio" },
                    style = SaoTypography.field, color = SaoAppColors.Muted,
                )
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { load(query) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (key == "AUDIUS") {
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                genres.forEachIndexed { i, (n, _) ->
                    Text(
                        n, style = SaoTypography.chip, color = if (genre == i) Color(0xFF0B1424) else SaoAppColors.Text,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (genre == i) accent else Color.White.copy(alpha = 0.08f))
                            .clickable { genre = i; query = "" }.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        music.error?.let { Text(it, style = SaoTypography.itemCaption, color = Color(0xFFFF8A80), modifier = Modifier.padding(horizontal = 12.dp)) }
        if (music.buffering) Text("Menyambungkan stream…", style = SaoTypography.itemCaption, color = accent, modifier = Modifier.padding(horizontal = 12.dp))
        if (key == "EXT") {
            Column(Modifier.weight(1f).fillMaxWidth().padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                MusicSource.entries.filter { !it.inApp && it.name in enabled }.forEach { src ->
                    Row(
                        Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel)
                            .clickable { openExternalSearch(ctx, src, query.ifBlank { music.current?.title ?: "top hits" }) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(src.label, style = SaoTypography.chip, color = SaoAppColors.Text)
                            Text(if (query.isBlank()) "Buka ${src.label}" else "Cari \"$query\" di ${src.label}", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                        }
                        Text("BUKA ↗", style = SaoTypography.chip, color = accent)
                    }
                }
                Text("Layanan ini memutar lagu di aplikasinya sendiri sesuai akun & lisensi masing-masing.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            }
        } else         Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = list
            when {
                error != null -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error.orEmpty(), style = SaoTypography.itemTitle, color = SaoAppColors.Muted)
                    Spacer(Modifier.height(8.dp))
                    SaoButton("COBA LAGI") { reload++ }
                }
                l == null -> SaoEmpty("Memuat dari internet…")
                l.isEmpty() -> SaoEmpty("Tidak ditemukan.")
                else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    itemsIndexed(l, key = { i, t -> t.uri.toString() + i }) { i, t ->
                        val cur = music.current?.uri == t.uri
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(SaoCard)
                                .background(if (cur) accent.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable {
                                    if (t.uri.scheme == "archive") {
                                        // Item arsip: ambil daftar MP3-nya dulu
                                        scope.launch {
                                            val tracks = resolveArchive(t)
                                            if (tracks.isEmpty()) android.widget.Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Tidak ada file MP3 di item ini"), android.widget.Toast.LENGTH_SHORT).show()
                                            else SaoMusic.play(ctx, tracks, 0)
                                        }
                                    } else SaoMusic.play(ctx, l, i)
                                }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                val art = onlineArt[t.uri.toString()]
                                if (art != null) AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                else Icon(Icons.Filled.Radio, contentDescription = null, tint = Color.White)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = SaoTypography.chip, color = SaoAppColors.Text, maxLines = 1)
                                Text(t.artist, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
                            }
                            if (t.album == CatalogMusic.PREVIEW) {
                                // Cuplikan 30 detik; versi penuh di aplikasi musik pilihan
                                var full by remember { mutableStateOf(false) }
                                Text("30s", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                                Box {
                                    Text(
                                        "PENUH ↗", style = SaoTypography.itemCaption, color = accent,
                                        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).border(1.dp, accent, RoundedCornerShape(50))
                                            .clickable { full = true }.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                    androidx.compose.material3.DropdownMenu(expanded = full, onDismissRequest = { full = false }) {
                                        MusicSource.entries.filter { !it.inApp }.forEach { src ->
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = { Text("Putar penuh di ${src.label}") },
                                                onClick = { full = false; openExternalSearch(ctx, src, "${t.artist} ${t.title}") },
                                            )
                                        }
                                    }
                                }
                            } else Text(if (t.duration > 0) formatDuration(t.duration) else "LIVE", style = SaoTypography.itemCaption, color = if (t.duration > 0) SaoAppColors.Muted else Color(0xFFFF5252))
                        }
                    }
                }
            }
        }
        Text(
            if (key.startsWith("TOP")) "Chart diperbarui harian. Cuplikan 30 detik diputar di sini; ketuk PENUH ↗ untuk lagu lengkap di YouTube Music/Spotify/dll."
            else "Gratis & tanpa iklan: Audius, Internet Archive, dan radio internet publik.",
            style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}
