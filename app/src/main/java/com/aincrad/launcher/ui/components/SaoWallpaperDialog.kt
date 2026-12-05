package com.aincrad.launcher.ui.components

import android.app.WallpaperManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.core.screensaver.SaoScreenSaverActivity
import com.aincrad.launcher.core.screensaver.ScreenSaverPrefs
import com.aincrad.launcher.data.settings.HomeStyle
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Wallpaper & Screen Saver.
 * Wallpaper: pilih foto lalu pasang ke latar SAO Launcher dan/atau wallpaper sistem (beranda, layar kunci).
 * Penyebab "wallpaper tidak berganti" sebelumnya: latar khusus launcher menutupi wallpaper sistem.
 */
@Composable
fun SaoWallpaperDialog(style: HomeStyle, onStyle: (HomeStyle) -> Unit, onOpenSystemPicker: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var ssMode by remember { mutableIntStateOf(ScreenSaverPrefs.mode(ctx)) }
    var ssSrc by remember { mutableIntStateOf(ScreenSaverPrefs.source(ctx)) }
    var ssSec by remember { mutableIntStateOf(ScreenSaverPrefs.interval(ctx)) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) picked = u }

    /** Salin foto ke penyimpanan aplikasi (tidak hilang walau izin/berkas asli berubah). */
    fun copyLocal(u: Uri): File? = runCatching {
        val dir = File(ctx.filesDir, "wallpaper").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "bg_${System.currentTimeMillis()}.jpg")
        ctx.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        f
    }.getOrNull()

    /** target: 0 = latar SAO, 1 = sistem beranda, 2 = sistem kunci, 3 = sistem beranda + kunci, 4 = semua. */
    fun apply(target: Int) {
        val u = picked ?: return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                var ok = true
                if (target == 0 || target == 4) {
                    val f = copyLocal(u)
                    if (f != null) withContext(Dispatchers.Main) { onStyle(style.copy(customBg = Uri.fromFile(f).toString())) } else ok = false
                }
                if (target in 1..4) {
                    val flags = when (target) { 1 -> WallpaperManager.FLAG_SYSTEM; 2 -> WallpaperManager.FLAG_LOCK; else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK }
                    ok = ok && runCatching {
                        ctx.contentResolver.openInputStream(u)!!.use { WallpaperManager.getInstance(ctx).setStream(it, null, true, flags) }
                        true
                    }.getOrDefault(false)
                    // Wallpaper sistem untuk beranda: lepas latar khusus supaya wallpaper baru terlihat
                    if (target == 1 || target == 3) withContext(Dispatchers.Main) { onStyle(style.copy(customBg = "")) }
                }
                ok
            }
            busy = false
            Toast.makeText(ctx, tr(if (ok) "Wallpaper dipasang" else "Gagal memasang wallpaper"), Toast.LENGTH_SHORT).show()
            if (ok) { picked = null; onDismiss() }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.92f).heightIn(max = 640.dp).clip(RoundedCornerShape(16.dp))
                .background(Color(0xF20B1424)).border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("WALLPAPER", style = SaoTypography.panelTitle, color = colors.accent)
            val custom = style.customBg.isNotBlank()
            Text(
                if (custom) "Sekarang: gambar latar khusus SAO aktif (menutupi wallpaper sistem)." else "Sekarang: memakai wallpaper sistem HP.",
                style = SaoTypography.itemCaption, color = colors.textSecondary,
            )
            val preview = picked ?: style.customBg.takeIf { custom }?.let { Uri.parse(it) }
            if (preview != null) coil.compose.AsyncImage(
                model = preview, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(10.dp)),
            )
            if (picked == null) {
                ActionChip("PILIH FOTO DARI GALERI", Modifier.fillMaxWidth()) {
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionChip("WALLPAPER SISTEM / TEMA", Modifier.weight(1f)) { onStyle(style.copy(customBg = "")); onOpenSystemPicker(); onDismiss() }
                    if (custom) ActionChip("HAPUS LATAR KHUSUS", Modifier.weight(1f)) { onStyle(style.copy(customBg = "")) }
                }
            } else {
                Text("Pasang foto ini sebagai:", style = SaoTypography.chip, color = Color.White)
                if (busy) Text("Memasang…", style = SaoTypography.itemCaption, color = colors.accent)
                ActionChip("LATAR SAO LAUNCHER", Modifier.fillMaxWidth()) { apply(0) }
                ActionChip("WALLPAPER BERANDA (SISTEM)", Modifier.fillMaxWidth()) { apply(1) }
                ActionChip("LAYAR KUNCI", Modifier.fillMaxWidth()) { apply(2) }
                ActionChip("BERANDA + LAYAR KUNCI", Modifier.fillMaxWidth()) { apply(3) }
                ActionChip("SEMUA (SAO + BERANDA + KUNCI)", Modifier.fillMaxWidth()) { apply(4) }
                ActionChip("BATAL", Modifier.fillMaxWidth()) { picked = null }
            }

            Spacer(Modifier.height(10.dp))
            Text("SCREEN SAVER", style = SaoTypography.panelTitle, color = colors.accent)
            ChipRow("Tampilan", listOf("Jam SAO", "Slideshow foto"), ssMode) { ssMode = it; ScreenSaverPrefs.setMode(ctx, it) }
            if (ssMode == 1) {
                ChipRow("Foto", listOf("Kamera", "Semua foto"), ssSrc) { ssSrc = it; ScreenSaverPrefs.setSource(ctx, it) }
                val secs = listOf(5, 10, 30, 60)
                ChipRow("Ganti tiap", secs.map { "${it}s" }, secs.indexOf(ssSec).coerceAtLeast(0)) { ssSec = secs[it]; ScreenSaverPrefs.setInterval(ctx, secs[it]) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionChip("COBA SEKARANG", Modifier.weight(1f)) { ctx.startActivity(Intent(ctx, SaoScreenSaverActivity::class.java)) }
                ActionChip("AKTIFKAN DI SETELAN", Modifier.weight(1f)) {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                }
            }
            Text(
                "Di Setelan pilih \"SAO Screen Saver\". Android menyalakan screen saver saat HP diisi daya / di dock. \"Coba sekarang\" bisa dipakai kapan saja (ketuk layar untuk keluar).",
                style = SaoTypography.itemCaption, color = colors.textSecondary,
            )
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Text("TUTUP", style = SaoTypography.chip, color = colors.accent, modifier = Modifier.clickable { onDismiss() }.padding(10.dp))
            }
        }
    }
}
