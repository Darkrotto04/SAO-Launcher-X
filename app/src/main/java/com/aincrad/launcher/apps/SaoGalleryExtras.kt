package com.aincrad.launcher.apps

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.ImageLoader
import coil.compose.AsyncImage
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Foto/video dari kamera (Kamera bawaan Xiaomi = DCIM/Camera, SAO Camera). */
val MediaEntry.fromCamera: Boolean
    get() = relPath.startsWith("DCIM/Camera", ignoreCase = true) || relPath.contains("SAO Camera", ignoreCase = true) ||
        (relPath.isEmpty() && (path.contains("/DCIM/Camera/") || path.contains("/SAO Camera/")))

/** Salin satu media galeri ke album (RELATIVE_PATH) lain lewat MediaStore. */
fun copyMediaTo(ctx: Context, m: MediaEntry, rel: String): Boolean {
    val collection = if (m.video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val mime = ctx.contentResolver.getType(m.uri) ?: (if (m.video) "video/mp4" else "image/jpeg")
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, m.name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, rel.trimEnd('/') + "/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }
    val dst = runCatching { ctx.contentResolver.insert(collection, values) }.getOrNull() ?: return false
    val ok = runCatching {
        ctx.contentResolver.openInputStream(m.uri)!!.use { i -> ctx.contentResolver.openOutputStream(dst)!!.use { i.copyTo(it) } }
        true
    }.getOrDefault(false)
    if (!ok) { runCatching { ctx.contentResolver.delete(dst, null, null) }; return false }
    if (Build.VERSION.SDK_INT >= 29) ctx.contentResolver.update(dst, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    return true
}

private fun toast(ctx: Context, s: String) = Toast.makeText(ctx, tr(s), Toast.LENGTH_SHORT).show()

/** Pilih tujuan: daftar nama (album atau folder tersembunyi), opsional buat baru. */
@Composable
fun TargetPicker(title: String, options: List<String>, allowNew: Boolean, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(options) { o ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPick(o) }.padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = SaoTheme.colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(o)
                        }
                    }
                }
                if (allowNew) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(newName, { newName = it.take(40) }, singleLine = true, label = { Text("Folder baru") })
                }
            }
        },
        confirmButton = { if (allowNew) TextButton(onClick = { if (newName.isNotBlank()) onPick(newName.trim()) }) { Text("BUAT & PAKAI") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("BATAL") } },
    )
}

/** Penjelasan izin "Akses semua file" untuk folder tersembunyi. */
@Composable
fun VaultAccessCard(onGrant: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        SaoPanel(Modifier.fillMaxWidth()) {
            Text("FOLDER TERSEMBUNYI", style = SaoTypography.dialogTitle, color = SaoTheme.colors.accent)
            Spacer(Modifier.height(8.dp))
            Text(
                "Untuk menyimpan foto di folder tersembunyi (.SaoHidden) yang tetap aman walau aplikasi dihapus, izinkan \"Akses semua file\" untuk SAO Launcher X di Setelan. Ini setelan biasa di HP Xiaomi (tanpa root) dan tidak mengganggu aplikasi bank.",
                style = SaoTypography.dialogBody, color = SaoAppColors.Text,
            )
            Spacer(Modifier.height(12.dp))
            SaoButton("Buka Setelan", Modifier.fillMaxWidth(), onClick = onGrant)
        }
    }
}

// ---------------------------------------------------------------------------
// Baru dihapus (Sampah sistem, 30 hari)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(loader: ImageLoader, onClose: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<List<TrashEntry>?>(null) }
    val sel = remember { MediaSelection() }
    LaunchedEffect(reload) { list = withContext(Dispatchers.IO) { loadTrash(ctx) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) { sel.clear(); reload++; onChanged() }
    }
    fun restore(uris: List<Uri>) {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < 30) return
        runCatching { launcher.launch(IntentSenderRequest.Builder(MediaStore.createTrashRequest(ctx.contentResolver, uris, false).intentSender).build()) }
    }
    fun purge(uris: List<Uri>) {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < 30) return
        runCatching { launcher.launch(IntentSenderRequest.Builder(MediaStore.createDeleteRequest(ctx.contentResolver, uris).intentSender).build()) }
    }
    BackHandler { if (sel.isNotEmpty()) sel.clear() else onClose() }
    Column(Modifier.fillMaxSize().background(SaoAppColors.Bg1)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") { onClose() }
            Column(Modifier.weight(1f)) {
                Text("BARU DIHAPUS", style = SaoTypography.panelTitle, color = Color.White)
                Text(if (sel.isNotEmpty()) "${sel.size} dipilih" else "Terhapus permanen otomatis setelah 30 hari", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            }
            val l = list.orEmpty()
            val target = if (sel.isNotEmpty()) sel.toList() else l.map { it.uri }
            SaoRoundButton(Icons.Filled.Restore, "Pulihkan") { restore(target) }
            SaoRoundButton(Icons.Filled.DeleteForever, "Hapus permanen") { purge(target) }
        }
        Text(
            if (sel.isNotEmpty()) "Pulihkan / hapus permanen item terpilih." else "Tombol pulihkan / hapus permanen berlaku untuk semua item. Tahan untuk memilih.",
            style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(horizontal = 12.dp),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = list
            when {
                Build.VERSION.SDK_INT < 30 -> SaoEmpty("Butuh Android 11 ke atas.")
                l == null -> SaoEmpty("Memuat…")
                l.isEmpty() -> SaoEmpty("Sampah kosong.")
                else -> LazyVerticalGrid(
                    GridCells.Adaptive(104.dp), Modifier.fillMaxSize().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(l, key = { it.uri.toString() }) { t ->
                        val on = t.uri in sel
                        val days = ((t.expires - System.currentTimeMillis() / 1000) / 86400L).coerceAtLeast(0)
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(SaoAppColors.Panel)
                                .border(if (on) 2.dp else 1.dp, if (on) SaoTheme.colors.accent else SaoAppColors.Line, RoundedCornerShape(6.dp))
                                .combinedClickable(onClick = { if (sel.isNotEmpty()) sel.toggle(t.uri) else sel.toggle(t.uri) }, onLongClick = { sel.toggle(t.uri) }),
                        ) {
                            AsyncImage(model = t.uri, imageLoader = loader, contentDescription = t.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            Text(
                                "$days hari", style = SaoTypography.itemCaption, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xAA000000)).padding(horizontal = 4.dp),
                            )
                            if (on) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(CircleShape).background(SaoTheme.colors.accent), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF0B1424), modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Folder tersembunyi
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HiddenScreen(loader: ImageLoader, onClose: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var access by remember { mutableStateOf(GalleryVault.hasAccess()) }
    var folders by remember { mutableStateOf<List<File>>(emptyList()) }
    var open by remember { mutableStateOf<File?>(null) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    val sel = remember { androidx.compose.runtime.mutableStateListOf<File>() }
    var picker by remember { mutableStateOf<Boolean?>(null) } // true = pindah, false = salin
    var newFolder by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<File?>(null) }
    var changePin by remember { mutableStateOf(false) }
    // Cek ulang izin setiap kembali dari Setelan
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(life) {
        life.currentStateFlow.collect { if (it == androidx.lifecycle.Lifecycle.State.RESUMED) { access = GalleryVault.hasAccess(); reload++ } }
    }
    LaunchedEffect(reload, open, access) {
        withContext(Dispatchers.IO) {
            folders = GalleryVault.folders()
            files = open?.let { GalleryVault.files(it) }.orEmpty()
        }
        sel.retainAll(files.toSet())
    }
    BackHandler {
        when {
            viewing != null -> viewing = null
            sel.isNotEmpty() -> sel.clear()
            open != null -> open = null
            else -> onClose()
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF070B12))) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") { if (open != null) open = null else onClose() }
            Icon(Icons.Filled.Lock, contentDescription = null, tint = SaoTheme.colors.accent, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(open?.name ?: "TERSEMBUNYI", style = SaoTypography.panelTitle, color = Color.White, maxLines = 1)
                Text(if (sel.isNotEmpty()) "${sel.size} dipilih" else "Tidak tampil di galeri & file explorer", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            }
            if (open != null && sel.isNotEmpty()) {
                fun act(block: suspend () -> Unit) { scope.launch { withContext(Dispatchers.IO) { block() }; sel.clear(); reload++; onChanged() } }
                SaoRoundButton(Icons.Filled.Restore, "Pulihkan") {
                    val l = sel.toList()
                    act { var n = 0; l.forEach { if (GalleryVault.restore(ctx, it)) n++ }; withContext(Dispatchers.Main) { toast(ctx, "$n item dipulihkan ke galeri") } }
                }
                SaoRoundButton(Icons.Filled.ContentCopy, "Salin") { picker = false }
                SaoRoundButton(Icons.Filled.DriveFileMove, "Pindah") { picker = true }
                SaoRoundButton(Icons.Filled.Delete, "Hapus") { val l = sel.toList(); act { GalleryVault.deleteForever(l) } }
            } else if (open == null && access) {
                Text(
                    "PIN", style = SaoTypography.chip, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, SaoTheme.colors.accent, RoundedCornerShape(50)).clickable { changePin = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    "+ FOLDER", style = SaoTypography.chip, color = Color(0xFF0B1424),
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(SaoTheme.colors.accent).clickable { newFolder = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val dir = open
            when {
                !access -> VaultAccessCard { GalleryVault.requestAccess(ctx) }
                dir == null && folders.isEmpty() -> SaoEmpty("Belum ada folder tersembunyi.\nDi galeri: tahan foto → ikon gembok untuk menyembunyikan.")
                dir == null -> LazyVerticalGrid(
                    GridCells.Adaptive(150.dp), Modifier.fillMaxSize().padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(folders, key = { it.absolutePath }) { f ->
                        val inside = remember(f, reload) { GalleryVault.files(f) }
                        Column(
                            Modifier.clip(SaoCard).background(SaoAppColors.Panel).border(1.dp, SaoTheme.colors.accent.copy(alpha = 0.5f), SaoCard)
                                .clickable { open = f }.padding(6.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(Color(0xFF111A26)), contentAlignment = Alignment.Center) {
                                inside.firstOrNull()?.let { AsyncImage(model = it, imageLoader = loader, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                    ?: Icon(Icons.Filled.Lock, contentDescription = null, tint = SaoAppColors.Muted, modifier = Modifier.size(36.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = SaoTheme.colors.accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(f.name, style = SaoTypography.chip, color = SaoAppColors.Text, maxLines = 1, modifier = Modifier.weight(1f))
                                Text("${inside.size}", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                            }
                        }
                    }
                }
                files.isEmpty() -> SaoEmpty("Folder kosong.")
                else -> LazyVerticalGrid(
                    GridCells.Adaptive(104.dp), Modifier.fillMaxSize().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(files, key = { it.absolutePath }) { f ->
                        val on = f in sel
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(SaoAppColors.Panel)
                                .border(if (on) 2.dp else 1.dp, if (on) SaoTheme.colors.accent else SaoAppColors.Line, RoundedCornerShape(6.dp))
                                .combinedClickable(
                                    onClick = { if (sel.isNotEmpty()) { if (on) sel.remove(f) else sel.add(f) } else viewing = f },
                                    onLongClick = { if (on) sel.remove(f) else sel.add(f) },
                                ),
                        ) {
                            AsyncImage(model = f, imageLoader = loader, contentDescription = f.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (GalleryVault.isVideo(f)) Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(18.dp))
                            if (on) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(CircleShape).background(SaoTheme.colors.accent), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF0B1424), modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    if (newFolder) TargetPicker("Folder tersembunyi baru", emptyList(), allowNew = true, onDismiss = { newFolder = false }) { name ->
        newFolder = false
        scope.launch { withContext(Dispatchers.IO) { GalleryVault.createFolder(name) }; reload++ }
    }
    picker?.let { move ->
        val here = open
        TargetPicker(if (move) "Pindah ke folder tersembunyi" else "Salin ke folder tersembunyi", folders.filter { it != here }.map { it.name }, allowNew = true, onDismiss = { picker = null }) { name ->
            picker = null
            val l = sel.toList()
            scope.launch {
                withContext(Dispatchers.IO) { GalleryVault.createFolder(name)?.let { GalleryVault.transfer(l, it, move) } }
                sel.clear(); reload++
            }
        }
    }
    if (changePin) VaultPinGate(change = true, onCancel = { changePin = false }) { changePin = false }
    viewing?.let { f ->
        Box(Modifier.fillMaxSize().background(Color.Black).clickable { viewing = null }) {
            if (GalleryVault.isVideo(f)) AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c -> VideoView(c).apply { setMediaController(MediaController(c).also { it.setAnchorView(this) }); setVideoURI(Uri.fromFile(f)); setOnPreparedListener { start() } } },
            ) else AsyncImage(model = f, imageLoader = loader, contentDescription = f.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            Text(f.name, style = SaoTypography.chip, color = Color.White, modifier = Modifier.statusBarsPadding().padding(12.dp))
        }
    }
}

/** Tombol ikon kecil dengan label untuk bilah aksi. */
@Composable
fun GalleryAction(icon: ImageVector, label: String, onClick: () -> Unit) = SaoRoundButton(icon, label, onClick = onClick)

// ---------------------------------------------------------------------------
// PIN folder tersembunyi
// ---------------------------------------------------------------------------

/** PIN disimpan sebagai hash SHA-256 bergaram di SharedPreferences "sao_vault" (tidak pernah teks asli). */
object VaultPin {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sao_vault", Context.MODE_PRIVATE)
    private fun hash(pin: String, salt: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest((salt + ":" + pin).toByteArray()).joinToString("") { "%02x".format(it) }

    fun isSet(ctx: Context) = prefs(ctx).contains("pin_hash")

    fun set(ctx: Context, pin: String) {
        val salt = java.util.UUID.randomUUID().toString()
        prefs(ctx).edit().putString("pin_salt", salt).putString("pin_hash", hash(pin, salt)).putInt("fails", 0).apply()
    }

    fun check(ctx: Context, pin: String): Boolean {
        val p = prefs(ctx)
        val ok = hash(pin, p.getString("pin_salt", "").orEmpty()) == p.getString("pin_hash", null)
        if (ok) p.edit().putInt("fails", 0).putLong("lock_until", 0L).apply()
        else {
            val f = p.getInt("fails", 0) + 1
            // 5x salah: kunci 30 detik (bertambah tiap 5 kali berikutnya)
            p.edit().putInt("fails", f).apply { if (f % 5 == 0) putLong("lock_until", System.currentTimeMillis() + 30_000L * (f / 5)) }.apply()
        }
        return ok
    }

    fun lockedSeconds(ctx: Context): Int = ((prefs(ctx).getLong("lock_until", 0L) - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
}

/**
 * Layar PIN sebelum masuk folder tersembunyi. Belum ada PIN = buat PIN baru (4–8 angka, diketik 2x).
 * [change] = ganti PIN (minta PIN lama dulu).
 */
@Composable
fun VaultPinGate(change: Boolean = false, onCancel: () -> Unit, onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    // Tahap: 0 = masukkan PIN, 1 = PIN baru, 2 = ulangi PIN baru
    var stage by remember { mutableIntStateOf(if (VaultPin.isSet(ctx)) 0 else 1) }
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var lock by remember { mutableIntStateOf(VaultPin.lockedSeconds(ctx)) }
    LaunchedEffect(lock) { if (lock > 0) { kotlinx.coroutines.delay(1000); lock = VaultPin.lockedSeconds(ctx) } }
    BackHandler(onBack = onCancel)
    fun submit() {
        when (stage) {
            0 -> if (VaultPin.check(ctx, pin)) {
                if (change) { stage = 1; msg = "" } else onUnlocked()
            } else { msg = tr("PIN salah"); lock = VaultPin.lockedSeconds(ctx) }
            1 -> if (pin.length < 4) msg = tr("PIN minimal 4 angka") else { first = pin; stage = 2; msg = "" }
            2 -> if (pin == first) { VaultPin.set(ctx, pin); toast(ctx, "PIN tersimpan"); onUnlocked() } else { msg = tr("PIN tidak sama, ulangi"); stage = 1 }
        }
        pin = ""
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xF2070B12)).statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = SaoTheme.colors.accent, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            when (stage) { 0 -> if (change) "PIN LAMA" else "MASUKKAN PIN"; 1 -> "BUAT PIN BARU"; else -> "ULANGI PIN BARU" },
            style = SaoTypography.dialogTitle, color = Color.White,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (lock > 0) tr("Terlalu banyak salah. Coba lagi") + " ${lock}s" else msg.ifEmpty { tr("4–8 angka") },
            style = SaoTypography.itemCaption, color = if (lock > 0 || msg.isNotEmpty()) Color(0xFFE57373) else SaoAppColors.Muted,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (i in 0 until maxOf(4, pin.length)) Box(
                Modifier.size(14.dp).clip(CircleShape)
                    .background(if (i < pin.length) SaoTheme.colors.accent else Color.Transparent)
                    .border(2.dp, SaoTheme.colors.accent, CircleShape),
            )
        }
        Spacer(Modifier.height(24.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "✕", "0", "OK")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier.size(68.dp).clip(CircleShape)
                            .background(if (k == "OK") SaoTheme.colors.accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f))
                            .border(1.dp, SaoTheme.colors.accent.copy(alpha = 0.5f), CircleShape)
                            .clickable(enabled = lock == 0) {
                                when (k) {
                                    "✕" -> if (pin.isEmpty()) onCancel() else pin = pin.dropLast(1)
                                    "OK" -> submit()
                                    else -> if (pin.length < 8) pin += k
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text(k, style = SaoTypography.panelTitle, color = if (k == "OK") Color(0xFF0B1424) else Color.White) }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        if (stage == 0 && !change) Text(
            "PIN tidak bisa dipulihkan. Simpan baik-baik.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
        )
    }
}
