package com.aincrad.launcher.apps

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.combinedClickable
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.DeleteSweep
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MediaEntry(
    val uri: Uri, val name: String, val bucket: String, val date: Long, val video: Boolean, val duration: Long,
    /** Folder relatif (mis. "DCIM/Camera/"), kosong di Android < 10. */
    val relPath: String = "",
    /** Path berkas (kolom DATA, untuk hapus langsung saat punya akses semua file). */
    val path: String = "",
)

/** Ambil foto & video terbaru dari MediaStore. */
fun loadMedia(ctx: Context, limit: Int = 3000): List<MediaEntry> {
    val out = ArrayList<MediaEntry>()
    fun query(base: Uri, video: Boolean) {
        val proj = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            add(if (video) MediaStore.Video.VideoColumns.DURATION else MediaStore.MediaColumns._ID)
            add(if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns._ID)
            @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
        }.toTypedArray()
        runCatching {
            ctx.contentResolver.query(base, proj, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
                var n = 0
                while (c.moveToNext() && n < limit) {
                    val id = c.getLong(0)
                    out += MediaEntry(
                        ContentUris.withAppendedId(base, id),
                        c.getString(1).orEmpty(),
                        c.getString(3) ?: "Lainnya",
                        c.getLong(2),
                        video,
                        if (video) c.getLong(4) else 0L,
                        if (Build.VERSION.SDK_INT >= 29) c.getString(5).orEmpty() else "",
                        c.getString(6).orEmpty(),
                    )
                    n++
                }
            }
        }
    }
    query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false)
    query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
    return out.sortedByDescending { it.date }
}

fun mediaPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 34) {
    arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
} else if (Build.VERSION.SDK_INT >= 33) {
    arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
} else {
    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** Galeri bergaya SAO: grid foto/video, album, penampil dengan zoom & geser. */
class SaoGalleryActivity : SaoAppActivity() {

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun AppContent() {
        val ctx = LocalContext.current
        val loader = remember { ImageLoader.Builder(ctx).components { add(VideoFrameDecoder.Factory()) }.crossfade(true).build() }
        val external = remember { intent?.data?.takeIf { intent?.action == Intent.ACTION_VIEW } }
        var reload by remember { mutableIntStateOf(0) }
        val selected = remember { MediaSelection() }
        val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
            if (r.resultCode == android.app.Activity.RESULT_OK) { selected.clear(); reload++ }
        }
        /** Hapus (pindah ke Sampah, bisa dipulihkan 30 hari) dengan konfirmasi sistem. */
        fun requestDelete(uris: List<Uri>) {
            if (uris.isEmpty()) return
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching {
                    val pi = MediaStore.createTrashRequest(ctx.contentResolver, uris, true)
                    deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }
            } else {
                uris.forEach { u -> runCatching { ctx.contentResolver.delete(u, null, null) } }
                selected.clear(); reload++
            }
        }
        if (external != null) {
            val video = remember { intent?.type?.startsWith("video") == true }
            val albumName = remember { intent?.getStringExtra("sao_album") }
            val single = remember { MediaEntry(external, external.lastPathSegment.orEmpty(), "", 0L, video, 0L) }
            // Dari SAO Camera: tampilkan seluruh album (geser untuk foto sebelumnya)
            var seq by remember { mutableStateOf<List<MediaEntry>?>(if (albumName == null) emptyList() else null) }
            var deletedOnce by remember { mutableStateOf(false) }
            LaunchedEffect(albumName, reload) {
                if (albumName != null) seq = withContext(Dispatchers.IO) { loadMedia(ctx).filter { it.bucket == albumName } }
                if (reload > 0) deletedOnce = true
            }
            val l = seq
            if (l == null) { Box(Modifier.fillMaxSize().background(Color.Black)); return }
            if (deletedOnce && l.isEmpty()) { LaunchedEffect(Unit) { finish() }; return }
            val idx = l.indexOfFirst { it.video == video && it.uri.lastPathSegment == external.lastPathSegment }
            val list = if (idx >= 0 || deletedOnce) l else listOf(single) + l
            androidx.compose.runtime.key(reload) {
                Viewer(list, idx.coerceAtLeast(0).coerceAtMost((list.size - 1).coerceAtLeast(0)), loader, onDelete = { requestDelete(listOf(it)) }) { finish() }
            }
            return
        }
        val (granted, request) = rememberPermissions(*mediaPermissions(), anyOf = true)
        var items by remember { mutableStateOf<List<MediaEntry>?>(null) }
        var tab by remember { mutableIntStateOf(0) }
        var album by remember { mutableStateOf<String?>(null) }
        var viewing by remember { mutableStateOf<Int?>(null) }
        var showTrash by remember { mutableStateOf(false) }
        var showHidden by remember { mutableStateOf(false) }
        /** Dialog tujuan: "copy" / "move" ke album, "hide" ke folder tersembunyi. */
        var picker by remember { mutableStateOf<String?>(null) }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val purgeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { reload++ }
        /** Hapus permanen sisa media asli yang tidak bisa dihapus langsung (konfirmasi sistem). */
        fun purgeLeftovers(uris: List<Uri>) {
            if (uris.isEmpty() || Build.VERSION.SDK_INT < 30) return
            runCatching { purgeLauncher.launch(IntentSenderRequest.Builder(MediaStore.createDeleteRequest(ctx.contentResolver, uris).intentSender).build()) }
        }
        LaunchedEffect(granted, reload) { if (granted) items = withContext(Dispatchers.IO) { loadMedia(ctx) } }
        val partial = granted && Build.VERSION.SDK_INT >= 34 &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_IMAGES) != android.content.pm.PackageManager.PERMISSION_GRANTED

        val shown = items.orEmpty().filter {
            // Tab Foto/Video (di luar album) khusus hasil kamera (SAO Camera / Kamera Xiaomi); Semua = semua media
            (album == null || it.bucket == album) && when (tab) {
                1 -> !it.video && (album != null || it.fromCamera)
                2 -> it.video && (album != null || it.fromCamera)
                else -> true
            }
        }
        BackHandler {
            when {
                viewing != null -> viewing = null
                selected.isNotEmpty() -> selected.clear()
                album != null -> album = null
                else -> finish()
            }
        }
        Column(Modifier.fillMaxSize()) {
            if (selected.isNotEmpty()) Row(
                Modifier.fillMaxWidth().background(SaoAppColors.Bg1).statusBarsPadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SaoRoundButton(Icons.Filled.Close, "Batal") { selected.clear() }
                Text("${selected.size} dipilih", style = SaoTypography.panelTitle, color = Color.White, modifier = Modifier.weight(1f))
                SaoRoundButton(Icons.Filled.SelectAll, "Pilih semua") {
                    if (selected.size == shown.size) selected.clear() else { selected.clear(); selected.addAll(shown.map { it.uri }) }
                }
                SaoRoundButton(Icons.Filled.Share, "Bagikan") {
                    val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*")
                        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(selected.toList()))
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, "Bagikan ${selected.size} item"))
                }
                SaoRoundButton(Icons.Filled.ContentCopy, "Salin ke album") { picker = "copy" }
                SaoRoundButton(Icons.Filled.DriveFileMove, "Pindah ke album") { picker = "move" }
                SaoRoundButton(Icons.Filled.Lock, "Sembunyikan") { picker = "hide" }
                SaoRoundButton(Icons.Filled.Delete, "Hapus") { requestDelete(selected.toList()) }
            } else SaoAppHeader(
                title = album ?: "Galeri",
                icon = Icons.Filled.Collections,
                subtitle = items?.let { l -> "${l.count { !it.video }} foto · ${l.count { it.video }} video" },
                onBack = { if (album != null) album = null else finish() },
                actions = { SaoRoundButton(Icons.Filled.Refresh, "Muat ulang") { reload++ } },
            )
            PermissionGate(granted, "Galeri butuh izin membaca foto & video di HP.", request) { Column(Modifier.fillMaxSize()) {
                if (partial) {
                    Text(
                        "Akses terbatas: hanya foto pilihan yang tampil. Ketuk untuk izinkan semua.",
                        style = SaoTypography.itemCaption, color = Color.White,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(8.dp))
                            .background(SaoTheme.colors.accent.copy(alpha = 0.3f)).clickable { request() }.padding(8.dp),
                    )
                }
                if (album == null) SaoTabs(listOf("Semua", "Foto", "Video", "Album"), tab, { tab = it })
                else SaoTabs(listOf("Semua", "Foto", "Video"), tab.coerceAtMost(2), { tab = it })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val list = items
                    when {
                        list == null -> SaoEmpty("Memuat…")
                        list.isEmpty() -> SaoEmpty("Belum ada foto atau video.")
                        tab == 3 && album == null -> AlbumGrid(list, loader, onTrash = { showTrash = true }, onPullDown = { showHidden = true }) { album = it; tab = 0 }
                        shown.isEmpty() -> SaoEmpty("Tidak ada item di filter ini.")
                        else -> MediaGrid(
                            shown, loader, selected,
                            onToggle = { u -> selected.toggle(u) },
                        ) { viewing = it }
                    }
                }
            } }
        }
        picker?.let { mode ->
            val entries = items.orEmpty().filter { it.uri in selected }
            val albums = items.orEmpty().filter { it.relPath.isNotBlank() }.groupBy { it.relPath }.keys.sortedBy { it.lowercase() }
            if (mode == "hide" && !GalleryVault.hasAccess()) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { picker = null },
                    title = { Text("Akses semua file") },
                    text = { Text("Folder tersembunyi butuh izin \"Akses semua file\" (setelan biasa Xiaomi, tanpa root, aman untuk aplikasi bank).") },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { picker = null; GalleryVault.requestAccess(ctx) }) { Text("BUKA SETELAN") } },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { picker = null }) { Text("BATAL") } },
                )
            } else TargetPicker(
                title = when (mode) { "copy" -> "Salin ke album"; "move" -> "Pindah ke album"; else -> "Sembunyikan ke folder" },
                options = if (mode == "hide") GalleryVault.folders().map { it.name } else albums,
                allowNew = true,
                onDismiss = { picker = null },
            ) { target ->
                picker = null
                scope.launch {
                    val leftovers = withContext(Dispatchers.IO) {
                        when (mode) {
                            "hide" -> GalleryVault.createFolder(target)?.let { GalleryVault.hide(ctx, entries, it) }.orEmpty()
                            else -> {
                                // Nama baru = folder baru di Pictures/
                                val rel = if (target in albums) target else "Pictures/" + target.trim('/')
                                val failed = ArrayList<Uri>()
                                entries.forEach { m ->
                                    if (copyMediaTo(ctx, m, rel) && mode == "move" && !GalleryVault.deleteOriginal(ctx, m)) failed += m.uri
                                }
                                failed
                            }
                        }
                    }
                    android.widget.Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr(when (mode) { "copy" -> "Disalin"; "move" -> "Dipindahkan"; else -> "Disembunyikan" }) + " · ${entries.size}", android.widget.Toast.LENGTH_SHORT).show()
                    selected.clear(); reload++
                    purgeLeftovers(leftovers)
                }
            }
        }
        if (showTrash) TrashScreen(loader, onClose = { showTrash = false }) { reload++ }
        // Masuk folder tersembunyi selalu lewat PIN (dibuat saat pertama kali)
        var vaultOpen by remember { mutableStateOf(false) }
        if (!showHidden) vaultOpen = false
        if (showHidden && !vaultOpen) VaultPinGate(onCancel = { showHidden = false }) { vaultOpen = true }
        if (showHidden && vaultOpen) HiddenScreen(loader, onClose = { showHidden = false }) { reload++ }
        viewing?.let { idx ->
            if (shown.isEmpty()) viewing = null
            else androidx.compose.runtime.key(reload) {
                Viewer(shown, idx.coerceAtMost(shown.lastIndex), loader, onDelete = { u -> requestDelete(listOf(u)) }) { viewing = null }
            }
        }
    }
}

/** Pilihan multi item: O(1) per cek, tiap kotak hanya recompose sendiri saat berubah. */
@androidx.compose.runtime.Stable
class MediaSelection {
    private val map = androidx.compose.runtime.mutableStateMapOf<Uri, Boolean>()
    val size: Int get() = map.size
    fun isNotEmpty() = map.isNotEmpty()
    fun isEmpty() = map.isEmpty()
    operator fun contains(u: Uri) = map.containsKey(u)
    fun add(u: Uri) { map[u] = true }
    fun remove(u: Uri) { map.remove(u) }
    fun toggle(u: Uri) { if (map.containsKey(u)) map.remove(u) else map[u] = true }
    fun addAll(list: Collection<Uri>) { list.forEach { map[it] = true } }
    fun removeAll(list: Collection<Uri>) { list.forEach { map.remove(it) } }
    fun containsAll(list: Collection<Uri>) = list.all { map.containsKey(it) }
    fun clear() = map.clear()
    fun toList(): List<Uri> = map.keys.toList()
}

private class DayGroup(val day: String, val items: List<Pair<Int, MediaEntry>>) {
    val uris = items.map { it.second.uri }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun MediaGrid(list: List<MediaEntry>, loader: ImageLoader, selected: MediaSelection, onToggle: (Uri) -> Unit, onOpen: (Int) -> Unit) {
    // Kelompok per tanggal dihitung sekali per daftar (bukan tiap ketukan).
    val groups = remember(list) {
        val fmt = java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale("id"))
        val out = ArrayList<DayGroup>()
        var cur = ""
        var buf = ArrayList<Pair<Int, MediaEntry>>()
        list.forEachIndexed { i, m ->
            val day = fmt.format(java.util.Date(m.date * 1000))
            if (day != cur && buf.isNotEmpty()) { out += DayGroup(cur, buf); buf = ArrayList() }
            cur = day
            buf += i to m
        }
        if (buf.isNotEmpty()) out += DayGroup(cur, buf)
        out
    }
    val accent = SaoTheme.colors.accent
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        groups.forEach { g ->
            item(key = "h" + g.day, span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, contentType = "h") {
                val all = selected.isNotEmpty() && selected.containsAll(g.uris)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(accent))
                    Spacer(Modifier.width(6.dp))
                    Text(g.day.uppercase(), style = SaoTypography.chip, color = SaoAppColors.Text)
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.weight(1f).height(1.dp).background(SaoAppColors.Line))
                    Spacer(Modifier.width(6.dp))
                    Text("${g.items.size}", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                    Spacer(Modifier.width(6.dp))
                    // Pilih / batal pilih satu tanggal sekaligus
                    Row(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (all) accent else Color.White.copy(alpha = 0.08f))
                            .border(1.dp, if (all) accent else SaoAppColors.Line, RoundedCornerShape(50))
                            .clickable { if (all) selected.removeAll(g.uris) else selected.addAll(g.uris) }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = if (all) Color(0xFF0B1424) else SaoAppColors.Text, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(if (all) "Batal" else "Pilih", style = SaoTypography.itemCaption, color = if (all) Color(0xFF0B1424) else SaoAppColors.Text)
                    }
                }
            }
            g.items.forEach { (i, m) ->
                item(key = m.uri.toString(), contentType = "m") {
                    MediaCell(m, loader, selected, onToggle = { onToggle(m.uri) }, onOpen = { onOpen(i) })
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun MediaCell(m: MediaEntry, loader: ImageLoader, selected: MediaSelection, onToggle: () -> Unit, onOpen: () -> Unit) {
    val accent = SaoTheme.colors.accent
    val selecting = selected.isNotEmpty()
    val sel = m.uri in selected
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(SaoAppColors.Panel)
            .border(if (sel) 2.dp else 1.dp, if (sel) accent else if (m.video) accent.copy(alpha = 0.7f) else SaoAppColors.Line, RoundedCornerShape(6.dp))
            .combinedClickable(
                onClick = { if (selecting) onToggle() else onOpen() },
                onLongClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onToggle() },
            ),
    ) {
        AsyncImage(model = m.uri, imageLoader = loader, contentDescription = m.name, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { val k = if (sel) 0.88f else 1f; scaleX = k; scaleY = k })
        if (selecting) Box(
            Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp).clip(CircleShape)
                .background(if (sel) accent else Color(0x66000000))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (sel) Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF0B1424), modifier = Modifier.size(15.dp)) }
        if (m.video) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x99000000)).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(2.dp))
                Text(formatDuration(m.duration), style = SaoTypography.itemCaption, color = Color.White)
            }
        }
    }
}

@Composable
private fun AlbumGrid(list: List<MediaEntry>, loader: ImageLoader, onTrash: () -> Unit, onPullDown: () -> Unit, onOpen: (String) -> Unit) {
    val albums = remember(list) { list.groupBy { it.bucket }.entries.sortedByDescending { it.value.size } }
    // Rahasia: di paling atas daftar album, tarik (geser) ke bawah sejauh ~120 dp → folder tersembunyi.
    // Gerakan dibaca langsung dari jari (pass Initial) tanpa mengganggu scroll daftar.
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Tarikan panjang (± sepertiga layar) agar tidak terbuka tak sengaja
    val need = with(density) { 260.dp.toPx() }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val open by androidx.compose.runtime.rememberUpdatedState(onPullDown)
    var pull by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                var fired = false
                while (true) {
                    val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    val dy = ch.position.y - down.position.y
                    val dx = kotlin.math.abs(ch.position.x - down.position.x)
                    pull = if (atTop && dy > 0f && dy > dx) dy else 0f
                    if (!fired && pull > need) { fired = true; open() }
                }
                pull = 0f
            }
        },
    ) {
    if (pull > need * 0.55f) Icon(
        Icons.Filled.Lock, contentDescription = null,
        tint = SaoTheme.colors.accent.copy(alpha = (pull / need).coerceIn(0f, 1f)),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp).size((14f + 14f * (pull / need).coerceIn(0f, 1f)).dp),
    )
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(albums, key = { it.key }) { (name, media) ->
            Column(
                Modifier
                    .clip(SaoCard)
                    .background(SaoAppColors.Panel)
                    .border(1.dp, SaoAppColors.Line, SaoCard)
                    .clickable { onOpen(name) }
                    .padding(6.dp),
            ) {
                AsyncImage(
                    model = media.first().uri, imageLoader = loader, contentDescription = name, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)),
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Folder, contentDescription = null, tint = SaoTheme.colors.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(name, style = SaoTypography.chip, color = SaoAppColors.Text, maxLines = 1, modifier = Modifier.weight(1f))
                    Text("${media.size}", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                }
            }
        }
        // Paling bawah: Baru dihapus (Sampah 30 hari)
        if (Build.VERSION.SDK_INT >= 30) item(key = "__trash", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(SaoCard).background(SaoAppColors.Panel)
                    .border(1.dp, Color(0xFFE57373).copy(alpha = 0.6f), SaoCard).clickable { onTrash() }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = Color(0xFFE57373), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Baru dihapus", style = SaoTypography.chip, color = SaoAppColors.Text)
                    Text("Disimpan 30 hari sebelum terhapus permanen", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                }
            }
        }
    }
    }
}

/** Penampil layar penuh: geser kiri/kanan, cubit untuk zoom, ketuk 2x untuk zoom cepat. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Viewer(list: List<MediaEntry>, start: Int, loader: ImageLoader, onDelete: (Uri) -> Unit = {}, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = start) { list.size }
    var chrome by remember { mutableStateOf(true) }
    var editUri by remember { mutableStateOf<Uri?>(null) }
    // Deteksi QR/barcode otomatis pada foto yang sedang dilihat
    val scans = remember { mutableStateMapOf<Uri, ScanResult?>() }
    var scanShown by remember { mutableStateOf<ScanResult?>(null) }
    val curEntry = list.getOrNull(pager.currentPage)
    LaunchedEffect(curEntry?.uri) {
        val e = curEntry ?: return@LaunchedEffect
        if (e.video || scans.containsKey(e.uri)) return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        scanImageUri(ctx, e.uri) { found -> scans[e.uri] = found.firstOrNull()?.let { describeBarcode(it) } }
    }
    BackHandler(enabled = scanShown != null) { scanShown = null }
    BackHandler(enabled = scanShown == null, onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { list[it].uri.toString() }) { page ->
            val m = list[page]
            if (m.video) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { c ->
                        VideoView(c).apply {
                            setMediaController(MediaController(c).also { it.setAnchorView(this) })
                            setVideoURI(m.uri)
                            setOnPreparedListener { start() }
                        }
                    },
                )
            } else {
                var scale by remember { mutableFloatStateOf(1f) }
                var offset by remember { mutableStateOf(Offset.Zero) }
                AsyncImage(
                    model = m.uri,
                    imageLoader = loader,
                    contentDescription = m.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { chrome = !chrome },
                                onDoubleTap = { scale = if (scale > 1f) 1f else 2.5f; offset = Offset.Zero },
                            )
                        }
                        .pointerInput(Unit) {
                            // Cubit = zoom; geser 1 jari hanya dipakai saat diperbesar, selain itu untuk pindah foto
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val ev = awaitPointerEvent()
                                    val fingers = ev.changes.count { it.pressed }
                                    if (fingers > 1 || scale > 1.01f) {
                                        scale = (scale * ev.calculateZoom()).coerceIn(1f, 6f)
                                        offset = if (scale > 1f) offset + ev.calculatePan() else Offset.Zero
                                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (ev.changes.any { it.pressed })
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }
        }
        if (chrome) {
            val cur = list.getOrNull(pager.currentPage)
            Row(
                Modifier.fillMaxWidth().background(Color(0x99000000)).statusBarsPadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onClick = onClose)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(cur?.name.orEmpty(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
                    Text("${pager.currentPage + 1} / ${list.size}", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                }
                if (cur != null && !cur.video) {
                    SaoRoundButton(Icons.Filled.QrCode2, "Pindai QR") {
                        val r = scans[cur.uri]
                        if (r != null) { scanShown = r; ScanHistory.add(ctx, r.raw) }
                        else scanImageUri(ctx, cur.uri) { found ->
                            val res = found.firstOrNull()?.let { describeBarcode(it) }
                            scans[cur.uri] = res
                            if (res != null) { scanShown = res; ScanHistory.add(ctx, res.raw) }
                            else android.widget.Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Tidak ada barcode/QR di gambar ini"), android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "✎ EDIT", style = SaoTypography.chip, color = Color(0xFF0B1424),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(SaoTheme.colors.accent).clickable { editUri = cur.uri }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (cur != null) {
                    SaoRoundButton(Icons.Filled.Delete, "Hapus") { onDelete(cur.uri) }
                    Spacer(Modifier.width(6.dp))
                }
                SaoRoundButton(Icons.Filled.Share, "Bagikan") {
                    cur?.let {
                        val send = Intent(Intent.ACTION_SEND)
                            .setType(if (it.video) "video/*" else "image/*")
                            .putExtra(Intent.EXTRA_STREAM, it.uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, "Bagikan"))
                    }
                }
            }
        }
        // Chip hasil deteksi: tampil walau menu disembunyikan
        val found = curEntry?.let { scans[it.uri] }
        if (found != null && scanShown == null && editUri == null) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp).clip(RoundedCornerShape(50))
                .background(Color(0xE6101A2A)).border(1.5.dp, SaoTheme.colors.accent, RoundedCornerShape(50))
                .clickable { scanShown = found; ScanHistory.add(ctx, found.raw) }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.QrCode2, null, tint = SaoTheme.colors.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(com.aincrad.launcher.ui.i18n.tr(found.title).uppercase() + " · " + found.format, style = SaoTypography.chip, color = SaoTheme.colors.accent)
                Text(found.lines.firstOrNull()?.second?.take(40) ?: found.raw.take(40), style = SaoTypography.itemCaption, color = Color.White, maxLines = 1)
            }
        }
        scanShown?.let { BarcodeResultSheet(it) { scanShown = null } }
        editUri?.let { u -> SaoPhotoEditor(u) { editUri = null } }
    }
}
