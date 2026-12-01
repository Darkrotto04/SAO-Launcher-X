package com.aincrad.launcher.apps

import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.filled.Settings as SettingsIcon
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ============================================================ setelan musik

/** Setelan aplikasi Musik (lokal). */
class MusicPrefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("sao_music", Context.MODE_PRIVATE)
    var sources: Set<String>
        get() {
            val stored = p.getStringSet("sources", null) ?: return MusicSource.entries.map { it.name }.toSet()
            // Sumber baru (katalog) otomatis aktif untuk setelan lama
            if (!p.getBoolean("src_v2", false)) {
                val upd = stored + "CATALOG"
                p.edit().putStringSet("sources", upd).putBoolean("src_v2", true).apply()
                return upd
            }
            return stored
        }
        set(v) = p.edit().putStringSet("sources", v).apply()
    var hideVoiceNotes: Boolean
        get() = p.getBoolean("hide_vn", true)
        set(v) = p.edit().putBoolean("hide_vn", v).apply()
    var minDurationSec: Int
        get() = p.getInt("min_dur", 30)
        set(v) = p.edit().putInt("min_dur", v).apply()
    var lyricsAuto: Boolean
        get() = p.getBoolean("lyrics_auto", true)
        set(v) = p.edit().putBoolean("lyrics_auto", v).apply()
    var lyricsOverlay: Boolean
        get() = p.getBoolean("lyrics_overlay", false)
        set(v) = p.edit().putBoolean("lyrics_overlay", v).apply()
    var lyricsAlpha: Float
        get() = p.getFloat("lyrics_alpha", 0.55f)
        set(v) = p.edit().putFloat("lyrics_alpha", v).apply()
    var lyricsSize: Float
        get() = p.getFloat("lyrics_size", 16f)
        set(v) = p.edit().putFloat("lyrics_size", v).apply()
    var lyricsLines: Int
        get() = p.getInt("lyrics_lines", 2)
        set(v) = p.edit().putInt("lyrics_lines", v).apply()
    var lyricsY: Int
        get() = p.getInt("lyrics_y", 260)
        set(v) = p.edit().putInt("lyrics_y", v).apply()
}

/** Sumber musik online. Di dalam aplikasi = diputar langsung; luar = buka aplikasi/web resminya. */
enum class MusicSource(val label: String, val inApp: Boolean, val desc: String) {
    CATALOG("Top Chart & Katalog", true, "Lagu terbaru & terpopuler (katalog Apple/iTunes): cuplikan 30 detik + putar penuh di aplikasi favorit"),
    AUDIUS("Audius", true, "Lagu penuh gratis dari artis, tanpa iklan"),
    ARCHIVE("Internet Archive", true, "Jutaan rekaman bebas & arsip musik lama"),
    RADIO("Radio Internet", true, "Ribuan radio Indonesia & dunia"),
    SPOTIFY("Spotify", false, "Buka & cari di aplikasi Spotify"),
    APPLE("Apple Music", false, "Buka & cari di Apple Music"),
    YTMUSIC("YouTube Music", false, "Buka & cari di YouTube Music"),
    JOOX("JOOX", false, "Buka & cari di JOOX"),
    DEEZER("Deezer", false, "Buka & cari di Deezer"),
    SOUNDCLOUD("SoundCloud", false, "Buka & cari di SoundCloud"),
}

/** Buka pencarian di layanan luar (aplikasinya jika terpasang, kalau tidak web). */
fun openExternalSearch(ctx: Context, src: MusicSource, q: String) {
    val e = URLEncoder.encode(q, "UTF-8")
    val url = when (src) {
        MusicSource.SPOTIFY -> "spotify:search:$e"
        MusicSource.APPLE -> "https://music.apple.com/search?term=$e"
        MusicSource.YTMUSIC -> "https://music.youtube.com/search?q=$e"
        MusicSource.JOOX -> "https://www.joox.com/id/search?keyword=$e"
        MusicSource.DEEZER -> "https://www.deezer.com/search/$e"
        MusicSource.SOUNDCLOUD -> "https://soundcloud.com/search?q=$e"
        else -> return
    }
    val ok = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok && src == MusicSource.SPOTIFY) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$e")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

// ============================================================ Internet Archive

object ArchiveMusic {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "SAOLauncherX/1.0")
        return c.inputStream.bufferedReader().use { it.readText() }.also { c.disconnect() }
    }

    /** Daftar item audio (belum berisi URL file; dicari saat diputar). */
    fun search(q: String): List<Track> {
        val query = if (q.isBlank()) "collection:(etree OR audio_music) AND mediatype:(audio)" else "($q) AND mediatype:(audio)"
        val url = "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(query, "UTF-8")}&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=creator&sort%5B%5D=downloads+desc&rows=60&output=json"
        val docs = JSONObject(get(url)).getJSONObject("response").getJSONArray("docs")
        return (0 until docs.length()).map { i ->
            val o = docs.getJSONObject(i)
            val id = o.optString("identifier")
            val creator = o.opt("creator").let { if (it is JSONArray) it.optString(0) else it?.toString().orEmpty() }
            onlineArt["archive:$id"] = "https://archive.org/services/img/$id"
            Track(Uri.parse("archive:$id"), o.optString("title").ifBlank { id }, creator.ifBlank { "Internet Archive" }, "Archive", 0L)
        }
    }

    /** Ubah item arsip menjadi daftar lagu MP3 yang bisa diputar. */
    fun resolve(item: Track): List<Track> {
        val id = item.uri.schemeSpecificPart
        val files = JSONObject(get("https://archive.org/metadata/$id")).optJSONArray("files") ?: return emptyList()
        return (0 until files.length()).map { files.getJSONObject(it) }
            .filter { f -> f.optString("format").contains("MP3", true) && !f.optString("name").contains("_64kb") }
            .map { f ->
                val name = f.optString("name")
                val u = Uri.parse("https://archive.org/download/$id/" + Uri.encode(name, "/"))
                onlineArt[u.toString()] = "https://archive.org/services/img/$id"
                val len = f.optString("length").toDoubleOrNull()?.let { (it * 1000).toLong() } ?: 0L
                Track(u, f.optString("title").ifBlank { name.substringBeforeLast('.') }, f.optString("creator").ifBlank { item.artist }, item.title, len)
            }
    }
}

// ============================================================ lirik (LRCLIB, gratis tanpa kunci)

data class LyricLine(val timeMs: Long, val text: String)
data class Lyrics(val key: String, val synced: List<LyricLine>, val plain: String, val source: String)

object LyricsRepo {
    private val _state = MutableStateFlow<Lyrics?>(null)
    val state: StateFlow<Lyrics?> = _state
    @Volatile private var loadingKey: String? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Bersihkan judul untuk pencarian ("Artis - Judul (Official Video)" → artis & judul). */
    fun clean(t: Track): Pair<String, String> {
        var title = t.title
            .replace(Regex("""\((official|lyric|lirik|music|video|audio|hd|mv)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^\]]*]"""), "")
            .trim()
        var artist = t.artist.takeUnless { it.startsWith("Artis tidak") || it.startsWith("Radio") }.orEmpty()
        if (title.contains(" - ")) {
            val (a, b) = title.split(" - ", limit = 2)
            if (artist.isBlank() || artist.length < 3) { artist = a.trim(); title = b.trim() }
            else title = b.trim()
        }
        return artist to title
    }

    fun request(t: Track, manual: String? = null) {
        val key = manual ?: t.uri.toString()
        if (_state.value?.key == key || loadingKey == key) return
        if (manual == null && t.duration <= 0 && t.artist.startsWith("Radio")) { _state.value = null; return }
        loadingKey = key
        _state.value = Lyrics(key, emptyList(), "", "loading")
        scope.launch {
            val r = runCatching { fetch(t, manual) }.getOrNull()
            if (loadingKey == key) {
                _state.value = r?.copy(key = key) ?: Lyrics(key, emptyList(), "", "none")
                loadingKey = null
            }
        }
    }

    private fun fetch(t: Track, manual: String?): Lyrics? {
        val (artist, title) = clean(t)
        val q = manual ?: listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
        if (q.isBlank()) return null
        val c = URL("https://lrclib.net/api/search?q=" + URLEncoder.encode(q, "UTF-8")).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "SAOLauncherX/1.0 (https://github.com/Darkrotto04/SAO-Launcher-X)")
        val arr = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
        c.disconnect()
        if (arr.length() == 0) return null
        // Pilih yang durasinya paling dekat & punya lirik tersinkron
        val dur = t.duration / 1000.0
        val best = (0 until arr.length()).map { arr.getJSONObject(it) }.sortedWith(
            compareBy<JSONObject>({ if (it.optString("syncedLyrics").isBlank()) 1 else 0 }, { if (dur > 0) kotlin.math.abs(it.optDouble("duration", 0.0) - dur) else 0.0 }),
        ).first()
        val synced = parseLrc(best.optString("syncedLyrics"))
        return Lyrics("", synced, best.optString("plainLyrics"), "${best.optString("artistName")} — ${best.optString("trackName")}")
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val rx = Regex("""\[(\d+):(\d+(?:\.\d+)?)]""")
        return lrc.lines().flatMap { line ->
            val text = line.replace(rx, "").trim()
            rx.findAll(line).map { m -> LyricLine((m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toDouble() * 1000).toLong(), text) }.toList()
        }.sortedBy { it.timeMs }
    }

    fun currentIndex(l: Lyrics, pos: Long): Int = l.synced.indexOfLast { it.timeMs <= pos + 250 }
}

// ============================================================ lirik melayang (di atas semua aplikasi)

/** Jendela lirik transparan melayang; butuh izin "Tampil di atas aplikasi lain". */
object LyricsOverlay {
    private var view: LinearLayout? = null
    private var lines: List<TextView> = emptyList()
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun canShow(ctx: Context) = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx)

    fun requestPermission(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Tampilkan/sembunyikan sesuai setelan & status pemutaran. */
    fun sync(ctx: Context) {
        val app = ctx.applicationContext
        val p = MusicPrefs(app)
        val s = SaoMusic.state.value
        if (p.lyricsOverlay && s.current != null && canShow(app)) show(app, p) else hide(app)
    }

    private fun show(ctx: Context, p: MusicPrefs) {
        val wm = ctx.getSystemService(WindowManager::class.java)
        if (view != null) { hide(ctx) }
        val d = ctx.resources.displayMetrics.density
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 16 * d
                setColor(AColor.argb((p.lyricsAlpha * 255).toInt(), 8, 14, 28))
            }
        }
        val tvs = (0 until p.lyricsLines.coerceIn(1, 3)).map { i ->
            TextView(ctx).apply {
                textSize = if (i == 0) p.lyricsSize else p.lyricsSize * 0.8f
                setTextColor(if (i == 0) AColor.WHITE else AColor.argb(170, 255, 255, 255))
                typeface = if (i == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER
                setShadowLayer(4f, 0f, 1f, AColor.BLACK)
                maxLines = 2
            }.also { box.addView(it) }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            y = p.lyricsY
            horizontalMargin = 0.04f
        }
        // Geser naik/turun untuk memindahkan; posisi disimpan
        var downY = 0f; var startY = 0
        box.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = e.rawY; startY = params.y }
                MotionEvent.ACTION_MOVE -> { params.y = (startY + (e.rawY - downY)).toInt().coerceAtLeast(0); runCatching { wm.updateViewLayout(box, params) } }
                MotionEvent.ACTION_UP -> p.lyricsY = params.y
            }
            true
        }
        if (runCatching { wm.addView(box, params) }.isFailure) return
        view = box
        lines = tvs
        job?.cancel()
        job = scope.launch {
            kotlinx.coroutines.flow.combine(SaoMusic.state, LyricsRepo.state) { s, l -> s to l }.collect { (s, l) ->
                val t = s.current
                if (t != null && p.lyricsAuto) LyricsRepo.request(t)
                val texts: List<String> = when {
                    t == null -> listOf("")
                    l == null || l.source == "none" -> listOf("♪ ${t.title}", "Lirik tidak ditemukan")
                    l.source == "loading" -> listOf("♪ ${t.title}", "Mencari lirik…")
                    l.synced.isNotEmpty() -> {
                        val i = LyricsRepo.currentIndex(l, s.position)
                        (0 until tvs.size).map { k -> l.synced.getOrNull(i + k)?.text ?: "" }.map { it.ifBlank { "♪" } }
                    }
                    else -> listOf("♪ ${t.title}", "Lirik tanpa sinkron · buka aplikasi Musik")
                }
                tvs.forEachIndexed { k, tv -> tv.text = texts.getOrElse(k) { "" } }
            }
        }
    }

    fun hide(ctx: Context) {
        job?.cancel()
        view?.let { v -> runCatching { ctx.getSystemService(WindowManager::class.java).removeView(v) } }
        view = null
    }
}

// ============================================================ UI: panel lirik & setelan

/** Lirik di pemutar penuh: baris aktif disorot & bergulir otomatis. */
@Composable
fun LyricsPanel(s: MusicState, modifier: Modifier = Modifier) {
    val accent = SaoTheme.colors.accent
    val lyr by LyricsRepo.state.collectAsState()
    val t = s.current ?: return
    LaunchedEffect(t.uri) { LyricsRepo.request(t) }
    val l = lyr
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(12.dp)) {
        when {
            l == null || l.source == "loading" -> Text("Mencari lirik…", style = SaoTypography.itemTitle, color = SaoAppColors.Muted, modifier = Modifier.align(Alignment.Center))
            l.source == "none" -> Text("Lirik tidak ditemukan untuk \"${t.title}\".", style = SaoTypography.itemTitle, color = SaoAppColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center))
            l.synced.isNotEmpty() -> {
                val idx = LyricsRepo.currentIndex(l, s.position)
                val list = rememberLazyListState()
                LaunchedEffect(idx) { if (idx >= 0) list.animateScrollToItem((idx - 2).coerceAtLeast(0)) }
                LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(l.synced) { i, line ->
                        Text(
                            line.text.ifBlank { "♪" },
                            style = SaoTypography.itemTitle.copy(fontSize = if (i == idx) 19.sp else 15.sp),
                            color = if (i == idx) accent else Color.White.copy(alpha = if (i < idx) 0.4f else 0.7f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().clickable { SaoMusic.seek(line.timeMs) }.padding(vertical = 4.dp),
                        )
                    }
                }
            }
            else -> Text(l.plain, style = SaoTypography.itemTitle, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()))
        }
    }
}

/** Layar setelan aplikasi Musik. */
@Composable
fun MusicSettingsScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val p = remember { MusicPrefs(ctx) }
    var tick by remember { mutableIntStateOf(0) }
    var overlayAllowed by remember { androidx.compose.runtime.mutableStateOf(LyricsOverlay.canShow(ctx)) }
    LifecycleResumeEffect(Unit) { overlayAllowed = LyricsOverlay.canShow(ctx); tick++; onPauseOrDispose { } }
    androidx.activity.compose.BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(SaoAppColors.Bg2)) {
        SaoAppHeader("Setelan Musik", androidx.compose.material.icons.Icons.Filled.SettingsIcon, onBack = onClose)
        androidx.compose.runtime.key(tick) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SUMBER MUSIK ONLINE", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                MusicSource.entries.forEach { src ->
                    val on = src.name in p.sources
                    MToggle(src.label + if (src.inApp) "" else "  ↗", src.desc, on) {
                        p.sources = if (on) p.sources - src.name else p.sources + src.name
                        tick++
                    }
                }
                Text(
                    "↗ = dibuka di aplikasi/web resminya (Spotify, Apple Music, dll. tidak mengizinkan lagu diputar di aplikasi lain tanpa akun & SDK resmi).",
                    style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
                )
                Text("FILTER LOKAL", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                MToggle("Sembunyikan voice note & audio WhatsApp", "File AUD-…/PTT-… dan folder WhatsApp", p.hideVoiceNotes) { p.hideVoiceNotes = it; tick++ }
                var md by remember { mutableFloatStateOf(p.minDurationSec.toFloat()) }
                MSlider("Durasi minimum ${md.toInt()} detik", md, 15f..180f, { md = it }) { p.minDurationSec = md.toInt() }

                Text("LIRIK", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                MToggle("Cari lirik otomatis", "Dari LRCLIB (gratis), dengan sinkron waktu jika ada", p.lyricsAuto) { p.lyricsAuto = it; tick++ }
                MToggle("Lirik melayang di atas semua aplikasi", if (overlayAllowed) "Geser naik/turun untuk memindah" else "Butuh izin \"Tampil di atas aplikasi lain\"", p.lyricsOverlay) {
                    if (it && !overlayAllowed) LyricsOverlay.requestPermission(ctx)
                    p.lyricsOverlay = it; tick++
                    LyricsOverlay.sync(ctx)
                }
                var a by remember { mutableFloatStateOf(p.lyricsAlpha) }
                MSlider("Gelap latar lirik ${(a * 100).toInt()}% (0 = transparan penuh)", a, 0f..0.9f, { a = it }) { p.lyricsAlpha = a; LyricsOverlay.sync(ctx) }
                var sz by remember { mutableFloatStateOf(p.lyricsSize) }
                MSlider("Ukuran teks ${sz.toInt()}", sz, 12f..28f, { sz = it }) { p.lyricsSize = sz; LyricsOverlay.sync(ctx) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..3).forEach { n ->
                        Text("$n baris", style = SaoTypography.chip, color = if (p.lyricsLines == n) Color(0xFF0B1424) else SaoAppColors.Text,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (p.lyricsLines == n) accent else Color.White.copy(alpha = 0.08f))
                                .clickable { p.lyricsLines = n; tick++; LyricsOverlay.sync(ctx) }.padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                }
                Text("Di HyperOS, aktifkan juga: Setelan › Aplikasi › SAO Launcher X › Izin lainnya › \"Tampilkan jendela pop-up saat berjalan di latar\".",
                    style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun MToggle(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(
        Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel).border(1.dp, SaoAppColors.Line, SaoCard).clickable { onChange(!on) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = SaoTypography.chip, color = SaoAppColors.Text)
            if (sub != null) Text(sub, style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        }
        Text(if (on) "ON" else "OFF", style = SaoTypography.chip, color = if (on) Color(0xFF0B1424) else SaoAppColors.Muted,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) accent else Color.White.copy(alpha = 0.1f)).padding(horizontal = 12.dp, vertical = 4.dp))
    }
}

@Composable
private fun MSlider(label: String, v: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Text(label, style = SaoTypography.chip, color = SaoAppColors.Text)
    Slider(v, onChange, valueRange = range, onValueChangeFinished = onDone,
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = SaoAppColors.Line))
}

/** Baris chip filter (dipakai filter lokal & sumber online). */
@Composable
fun FilterChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, n ->
            Text(n, style = SaoTypography.chip, color = if (i == selected) Color(0xFF0B1424) else SaoAppColors.Text, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == selected) accent else Color.White.copy(alpha = 0.08f))
                    .clickable { onSelect(i) }.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/** Panggil dari IO: resolusi item arsip sebelum diputar. */
suspend fun resolveArchive(t: Track): List<Track> = withContext(Dispatchers.IO) { runCatching { ArchiveMusic.resolve(t) }.getOrDefault(emptyList()) }


// ============================================================ katalog besar (Apple Music chart + iTunes Search)

/** Katalog lagu terbaru: chart Apple Music per negara & pencarian iTunes. Diputar sebagai cuplikan 30 detik. */
object CatalogMusic {
    const val PREVIEW = "PREVIEW"

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "SAOLauncherX/1.0")
        return c.inputStream.bufferedReader().use { it.readText() }.also { c.disconnect() }
    }

    private fun toTracks(results: JSONArray): List<Track> = (0 until results.length()).mapNotNull { i ->
        val o = results.getJSONObject(i)
        val prev = o.optString("previewUrl")
        if (prev.isBlank() || o.optString("kind") != "song") return@mapNotNull null
        val uri = Uri.parse(prev)
        o.optString("artworkUrl100").takeIf { it.isNotBlank() }?.let { onlineArt[uri.toString()] = it.replace("100x100", "400x400") }
        Track(uri, o.optString("trackName"), o.optString("artistName"), PREVIEW, 30_000L, folder = o.optString("collectionName"))
    }

    /** Lagu terpopuler di Apple Music untuk negara [cc] (mis. "id", "us"), diperbarui harian. */
    fun chart(cc: String): List<Track> {
        val feed = JSONObject(get("https://rss.applemarketingtools.com/api/v2/$cc/music/most-played/100/songs.json")).getJSONObject("feed").getJSONArray("results")
        val ids = (0 until feed.length()).map { feed.getJSONObject(it).optString("id") }.filter { it.isNotBlank() }
        if (ids.isEmpty()) return emptyList()
        val byId = toTracksWithId(JSONObject(get("https://itunes.apple.com/lookup?country=$cc&id=" + ids.joinToString(","))).getJSONArray("results"))
        return ids.mapNotNull { byId[it] }
    }

    private fun toTracksWithId(results: JSONArray): Map<String, Track> {
        val out = HashMap<String, Track>()
        val list = toTracks(results)
        var k = 0
        for (i in 0 until results.length()) {
            val o = results.getJSONObject(i)
            if (o.optString("previewUrl").isBlank() || o.optString("kind") != "song") continue
            out[o.optLong("trackId").toString()] = list[k++]
        }
        return out
    }

    fun search(q: String, cc: String = "id"): List<Track> =
        toTracks(JSONObject(get("https://itunes.apple.com/search?media=music&entity=song&limit=100&country=$cc&term=" + URLEncoder.encode(q, "UTF-8"))).getJSONArray("results"))
}
