package com.aincrad.launcher.apps

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun audioPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

/** Pemutar musik bergaya SAO. */
class SaoMusicActivity : SaoAppActivity() {

    @Composable
    override fun AppContent() {
        val ctx = LocalContext.current
        val accent = SaoTheme.colors.accent
        val music by SaoMusic.state.collectAsState()
        // Izin notifikasi (Android 13+) agar kontrol muncul di notifikasi
        val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) }

        // Dibuka dari file audio (Buka dengan…)
        LaunchedEffect(Unit) {
            val data = intent?.data
            if (intent?.action == Intent.ACTION_VIEW && data != null) {
                val name = runCatching {
                    contentResolver.query(data, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull() ?: data.lastPathSegment.orEmpty()
                SaoMusic.play(ctx, listOf(Track(data, name, "File", "", 0L)), 0)
            }
        }

        val (granted, request) = rememberPermissions(*audioPermissions())
        var tracks by remember { mutableStateOf<List<Track>?>(null) }
        var tab by remember { mutableIntStateOf(0) }
        var query by remember { mutableStateOf("") }
        var full by remember { mutableStateOf(false) }
        var source by remember { mutableIntStateOf(0) }
        var settingsOpen by remember { mutableStateOf(false) }
        var settingsTick by remember { mutableIntStateOf(0) }
        var folder by remember { mutableIntStateOf(0) }
        var sort by remember { mutableIntStateOf(0) }
        val mprefs = remember { MusicPrefs(ctx) }
        LaunchedEffect(granted) { if (granted) tracks = withContext(Dispatchers.IO) { loadTracks(ctx) } }
        BackHandler { if (full) full = false else finish() }
        LaunchedEffect(music.current?.uri, music.playing) { LyricsOverlay.sync(ctx) }

        Column(Modifier.fillMaxSize()) {
            SaoAppHeader(
                "Musik", Icons.Filled.LibraryMusic, onBack = { finish() },
                subtitle = if (source == 1) "Online" else tracks?.let { "${it.size} lagu" },
                actions = { SaoRoundButton(Icons.Filled.Settings, "Setelan musik") { settingsOpen = true } },
            )
            SaoTabs(listOf("▣ LOKAL", "☁ ONLINE"), source, { source = it })
            if (source == 1) OnlineMusicPane(music, Modifier.weight(1f)) else Box(Modifier.weight(1f)) {
            PermissionGate(granted, "Musik butuh izin membaca file audio di HP.", request) {
                Column(Modifier.fillMaxSize()) {
                    SaoTabs(listOf("Lagu", "Album", "Artis"), tab, { tab = it })
                    // Filter lokal: folder & urutan (voice note WA & durasi minimum diatur di Setelan)
                    val base = remember(tracks, settingsTick) {
                        tracks.orEmpty().filter { t ->
                            val vn = t.folder.contains("WhatsApp", true) || t.folder.contains("Voice", true) || t.folder.contains("Recorder", true) ||
                                t.title.startsWith("AUD-") || t.title.startsWith("PTT-")
                            (!mprefs.hideVoiceNotes || !vn) && t.duration >= mprefs.minDurationSec * 1000L
                        }
                    }
                    val folders = remember(base) { listOf("Semua folder") + base.map { it.folder }.filter { it.isNotBlank() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
                    Row(
                        Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = SaoAppColors.Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            query, { query = it }, singleLine = true,
                            textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
                            modifier = Modifier.weight(1f),
                        )
                        // Filter ringkas: satu tombol berisi folder & urutan
                        var filterMenu by remember { mutableStateOf(false) }
                        val sorts = listOf("A–Z", "Terbaru", "Terlama", "Durasi terpanjang", "Durasi terpendek")
                        Box {
                            Icon(
                                Icons.Filled.FilterList, contentDescription = "Filter",
                                tint = if (folder > 0 || sort > 0) accent else SaoAppColors.Muted,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { filterMenu = true }.padding(4.dp),
                            )
                            androidx.compose.material3.DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                                Text("URUTKAN", style = SaoTypography.itemCaption, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                                sorts.forEachIndexed { i, n ->
                                    androidx.compose.material3.DropdownMenuItem(text = { Text((if (i == sort) "✓ " else "   ") + n) }, onClick = { sort = i; filterMenu = false })
                                }
                                Text("FOLDER", style = SaoTypography.itemCaption, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                                folders.forEachIndexed { i, n ->
                                    androidx.compose.material3.DropdownMenuItem(text = { Text((if (i == folder) "✓ " else "   ") + n) }, onClick = { folder = i; filterMenu = false })
                                }
                            }
                        }
                    }
                    val hidden = tracks.orEmpty().size - base.size
                    val fsel = folders.getOrNull(folder).takeIf { folder > 0 }
                    val all = base.filter { fsel == null || it.folder == fsel }.let { l ->
                        when (sort) {
                            1 -> l.sortedByDescending { it.added }
                            2 -> l.sortedBy { it.added }
                            3 -> l.sortedByDescending { it.duration }
                            4 -> l.sortedBy { it.duration }
                            else -> l
                        }
                    }.filter {
                        query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
                    }
                    val list = when (tab) {
                        1 -> all.sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
                        2 -> all.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
                        else -> all
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            tracks == null -> SaoEmpty("Memuat…")
                            list.isEmpty() && hidden > 0 && query.isBlank() -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$hidden file audio disembunyikan (voice note WhatsApp / terlalu pendek).", style = SaoTypography.itemTitle, color = SaoAppColors.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                Spacer(Modifier.height(8.dp))
                                SaoButton("TAMPILKAN SEMUA") { mprefs.hideVoiceNotes = false; mprefs.minDurationSec = 15; settingsTick++ }
                            }
                            list.isEmpty() -> SaoEmpty("Tidak ada lagu.")
                            else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                                itemsIndexed(list, key = { _, t -> t.uri.toString() }) { i, t ->
                                    val header = when (tab) {
                                        1 -> t.album.takeIf { i == 0 || list[i - 1].album != it }
                                        2 -> t.artist.takeIf { i == 0 || list[i - 1].artist != it }
                                        else -> null
                                    }
                                    if (header != null) {
                                        Text(header.ifBlank { "Lainnya" }.uppercase(), style = SaoTypography.sectionLabel, color = accent, modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 4.dp))
                                    }
                                    TrackRow(t, music.current?.uri == t.uri, music.playing) { SaoMusic.play(ctx, list, i) }
                                }
                            }
                        }
                    }
                }
            }
            }
            music.current?.let { MiniPlayer(music) { full = true } }
        }
        if (full && music.current != null) FullPlayer(music) { full = false }
        if (settingsOpen) MusicSettingsScreen { settingsOpen = false; settingsTick++ }
    }
}

@Composable
fun TrackArt(track: Track, size: Dp, round: Boolean = false) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val art by produceState<Bitmap?>(null, track.uri) { value = withContext(Dispatchers.IO) { loadArt(ctx, track.uri) } }
    val shape = if (round) CircleShape else RoundedCornerShape(8.dp)
    Box(
        Modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.5f), SaoAppColors.PanelHi))),
        contentAlignment = Alignment.Center,
    ) {
        val b = art
        if (b != null) Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
private fun TrackRow(t: Track, current: Boolean, playing: Boolean, onClick: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(SaoCard)
            .background(if (current) accent.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArt(t, 44.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, style = SaoTypography.itemTitle, color = if (current) accent else SaoAppColors.Text, maxLines = 1)
            Text(t.artist, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
        }
        if (current && playing) Icon(Icons.Filled.MusicNote, contentDescription = "Diputar", tint = accent, modifier = Modifier.size(18.dp))
        else Text(formatDuration(t.duration), style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
    }
}

@Composable
private fun MiniPlayer(s: MusicState, onExpand: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val t = s.current ?: return
    Column(Modifier.fillMaxWidth().background(SaoAppColors.Bg1).saoBottom()) {
        val frac = if (t.duration > 0) (s.position.toFloat() / t.duration).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.1f))) {
            Box(Modifier.fillMaxWidth(frac).height(2.dp).background(accent))
        }
        Row(Modifier.fillMaxWidth().clickable(onClick = onExpand).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackArt(t, 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = SaoTypography.chip, color = SaoAppColors.Text, maxLines = 1)
                Text(t.artist, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
            }
            SaoRoundButton(Icons.Filled.SkipPrevious, "Sebelumnya", size = 38.dp) { SaoMusic.prev(ctx) }
            Spacer(Modifier.width(6.dp))
            SaoRoundButton(if (s.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Putar/Jeda", size = 44.dp, active = true) { SaoMusic.toggle(ctx) }
            Spacer(Modifier.width(6.dp))
            SaoRoundButton(Icons.Filled.SkipNext, "Berikutnya", size = 38.dp) { SaoMusic.next(ctx) }
        }
    }
}

@Composable
private fun FullPlayer(s: MusicState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val t = s.current ?: return
    val spin by rememberInfiniteTransition(label = "disc").animateFloat(0f, 360f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    var dragging by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SaoAppColors.Bg2, SaoAppColors.Bg1)))
            .statusBarsPadding()
            .saoBottom()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SaoRoundButton(Icons.Filled.ExpandMore, "Tutup", onClick = onClose)
            Spacer(Modifier.weight(1f))
            Text("NOW PLAYING", style = SaoTypography.sectionLabel, color = accent)
            Spacer(Modifier.weight(1f))
            SaoRoundButton(Icons.Filled.Lyrics, "Lirik", active = showLyrics) { showLyrics = !showLyrics }
        }
        Spacer(Modifier.weight(0.5f))
        if (showLyrics) LyricsPanel(s, Modifier.fillMaxWidth().weight(3f)) else Box(Modifier.fillMaxWidth(0.72f).aspectRatio(1f), contentAlignment = Alignment.Center) {
            // Cincin HUD berputar
            Canvas(Modifier.fillMaxSize().rotate(if (s.playing) spin else 0f)) {
                val r = size.minDimension / 2f
                drawCircle(accent.copy(alpha = 0.25f), radius = r, style = Stroke(width = 2.dp.toPx()))
                for (i in 0 until 12) drawArc(accent, i * 30f, 14f, false, style = Stroke(width = 4.dp.toPx()))
            }
            Box(Modifier.fillMaxSize(0.86f).border(2.dp, accent, CircleShape)) { TrackArtFill(t) }
        }
        Spacer(Modifier.height(20.dp))
        Text(t.title, style = SaoTypography.panelTitle, color = SaoAppColors.Text, maxLines = 2)
        Text(t.artist, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
        Spacer(Modifier.height(16.dp))
        val dur = t.duration.coerceAtLeast(1L).toFloat()
        Slider(
            value = if (dragging) dragPos else (s.position / dur).coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragPos = it },
            onValueChangeFinished = { SaoMusic.seek((dragPos * dur).toLong()); dragging = false },
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.15f)),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration(s.position), style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            Spacer(Modifier.weight(1f))
            Text(formatDuration(t.duration), style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            SaoRoundButton(Icons.Filled.Shuffle, "Acak", active = s.shuffle) { SaoMusic.toggleShuffle() }
            SaoRoundButton(Icons.Filled.SkipPrevious, "Sebelumnya", size = 52.dp) { SaoMusic.prev(ctx) }
            SaoRoundButton(if (s.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Putar/Jeda", size = 72.dp, active = true) { SaoMusic.toggle(ctx) }
            SaoRoundButton(Icons.Filled.SkipNext, "Berikutnya", size = 52.dp) { SaoMusic.next(ctx) }
            SaoRoundButton(Icons.Filled.Repeat, "Ulangi", active = s.repeat) { SaoMusic.toggleRepeat() }
        }
        Spacer(Modifier.weight(0.5f))
    }
}

@Composable
private fun TrackArtFill(t: Track) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val art by produceState<Bitmap?>(null, t.uri) { value = withContext(Dispatchers.IO) { loadArt(ctx, t.uri, 720) } }
    Box(
        Modifier.fillMaxSize().clip(CircleShape).background(Brush.radialGradient(listOf(accent.copy(alpha = 0.5f), SaoAppColors.Bg1))),
        contentAlignment = Alignment.Center,
    ) {
        val b = art
        if (b != null) Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.fillMaxSize(0.4f))
    }
}
