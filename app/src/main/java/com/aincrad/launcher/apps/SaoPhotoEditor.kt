package com.aincrad.launcher.apps

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Filter warna gaya editorial. */
private val FILTERS = listOf("Asli", "Vivid", "Sinematik", "Film", "Hangat", "Sejuk", "Hitam-Putih", "Noir", "SAO Neon")

/** Matriks warna 4x5 (Android ColorMatrix) dari semua penyesuaian. */
private fun buildMatrix(levels: FloatArray?, bright: Float, contrast: Float, sat: Float, warmth: Float, filter: Int): FloatArray {
    val m = android.graphics.ColorMatrix()
    // AI auto-levels per kanal (skala & offset)
    if (levels != null) m.set(floatArrayOf(levels[0], 0f, 0f, 0f, levels[3], 0f, levels[1], 0f, 0f, levels[4], 0f, 0f, levels[2], 0f, levels[5], 0f, 0f, 0f, 1f, 0f))
    fun post(a: FloatArray) = m.postConcat(android.graphics.ColorMatrix(a))
    val s = android.graphics.ColorMatrix().apply { setSaturation(sat) }
    m.postConcat(s)
    val c = contrast
    val t = (1f - c) * 128f + bright * 80f
    post(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f))
    if (warmth != 0f) post(floatArrayOf(1f, 0f, 0f, 0f, warmth * 30f, 0f, 1f, 0f, 0f, warmth * 6f, 0f, 0f, 1f, 0f, -warmth * 30f, 0f, 0f, 0f, 1f, 0f))
    when (filter) {
        1 -> { m.postConcat(android.graphics.ColorMatrix().apply { setSaturation(1.35f) }); post(floatArrayOf(1.08f, 0f, 0f, 0f, -8f, 0f, 1.08f, 0f, 0f, -8f, 0f, 0f, 1.08f, 0f, -8f, 0f, 0f, 0f, 1f, 0f)) }
        2 -> post(floatArrayOf(1.1f, 0.05f, 0f, 0f, 8f, 0f, 1.0f, 0.05f, 0f, 0f, 0.05f, 0.1f, 0.95f, 0f, 18f, 0f, 0f, 0f, 1f, 0f)) // teal & oranye
        3 -> { m.postConcat(android.graphics.ColorMatrix().apply { setSaturation(0.8f) }); post(floatArrayOf(0.9f, 0f, 0f, 0f, 22f, 0f, 0.88f, 0f, 0f, 18f, 0f, 0f, 0.8f, 0f, 20f, 0f, 0f, 0f, 1f, 0f)) }
        4 -> post(floatArrayOf(1.1f, 0f, 0f, 0f, 12f, 0f, 1.02f, 0f, 0f, 4f, 0f, 0f, 0.88f, 0f, -6f, 0f, 0f, 0f, 1f, 0f))
        5 -> post(floatArrayOf(0.9f, 0f, 0f, 0f, -6f, 0f, 1.0f, 0f, 0f, 2f, 0f, 0f, 1.12f, 0f, 14f, 0f, 0f, 0f, 1f, 0f))
        6 -> m.postConcat(android.graphics.ColorMatrix().apply { setSaturation(0f) })
        7 -> { m.postConcat(android.graphics.ColorMatrix().apply { setSaturation(0f) }); post(floatArrayOf(1.5f, 0f, 0f, 0f, -60f, 0f, 1.5f, 0f, 0f, -60f, 0f, 0f, 1.5f, 0f, -60f, 0f, 0f, 0f, 1f, 0f)) }
        8 -> post(floatArrayOf(0.8f, 0.1f, 0.2f, 0f, 0f, 0f, 1.0f, 0.2f, 0f, 10f, 0.2f, 0.1f, 1.25f, 0f, 30f, 0f, 0f, 0f, 1f, 0f))
    }
    return m.array
}

/** AI auto-enhance: rentang tonal tiap kanal dibentangkan (persentil 0.5%–99.5%). */
private fun autoLevels(b: Bitmap): FloatArray {
    val small = Bitmap.createScaledBitmap(b, 200, (200f * b.height / b.width).roundToInt().coerceAtLeast(1), true)
    val px = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
    val out = FloatArray(6)
    for (ch in 0..2) {
        val hist = IntArray(256)
        px.forEach { p -> hist[(p shr (16 - ch * 8)) and 0xFF]++ }
        val n = px.size
        var acc = 0; var lo = 0; var hi = 255
        for (i in 0..255) { acc += hist[i]; if (acc > n * 0.005f) { lo = i; break } }
        acc = 0
        for (i in 255 downTo 0) { acc += hist[i]; if (acc > n * 0.005f) { hi = i; break } }
        val scale = (255f / (hi - lo).coerceAtLeast(40)).coerceAtMost(1.6f)
        out[ch] = scale
        out[ch + 3] = -lo * scale
    }
    return out
}

private fun applyMatrix(src: Bitmap, m: FloatArray): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = android.graphics.ColorMatrixColorFilter(m) })
    return out
}

/** Masker orang (0..1 per piksel) dengan ML Kit Selfie Segmentation (offline). */
private fun personMask(b: Bitmap): FloatArray {
    val seg = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build())
    try {
        val mask = Tasks.await(seg.process(InputImage.fromBitmap(b, 0)))
        val buf = mask.buffer
        buf.rewind()
        val raw = FloatArray(mask.width * mask.height) { buf.float }
        if (mask.width == b.width && mask.height == b.height) return raw
        // Skala ke ukuran foto
        val out = FloatArray(b.width * b.height)
        for (y in 0 until b.height) for (x in 0 until b.width) {
            out[y * b.width + x] = raw[(y * mask.height / b.height) * mask.width + (x * mask.width / b.width)]
        }
        return out
    } finally { seg.close() }
}

/** Blur cepat: perkecil lalu perbesar berulang. */
private fun fastBlur(b: Bitmap, factor: Int = 14): Bitmap {
    var t = Bitmap.createScaledBitmap(b, (b.width / factor).coerceAtLeast(1), (b.height / factor).coerceAtLeast(1), true)
    t = Bitmap.createScaledBitmap(t, (b.width / (factor / 2)).coerceAtLeast(1), (b.height / (factor / 2)).coerceAtLeast(1), true)
    return Bitmap.createScaledBitmap(t, b.width, b.height, true)
}

private fun portraitBlur(b: Bitmap): Bitmap {
    val mask = personMask(b)
    val blur = fastBlur(b)
    val w = b.width; val h = b.height
    val a = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
    val bl = IntArray(w * h).also { blur.getPixels(it, 0, w, 0, 0, w, h) }
    for (i in a.indices) {
        val k = mask[i].coerceIn(0f, 1f)
        val p = a[i]; val q = bl[i]
        val r = (((p shr 16) and 0xFF) * k + ((q shr 16) and 0xFF) * (1 - k)).toInt()
        val g = (((p shr 8) and 0xFF) * k + ((q shr 8) and 0xFF) * (1 - k)).toInt()
        val bb = ((p and 0xFF) * k + (q and 0xFF) * (1 - k)).toInt()
        a[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bb
    }
    return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888)
}

private fun removeBackground(b: Bitmap): Bitmap {
    val mask = personMask(b)
    val w = b.width; val h = b.height
    val a = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
    for (i in a.indices) {
        val alpha = (mask[i].coerceIn(0f, 1f) * 255).toInt()
        a[i] = (alpha shl 24) or (a[i] and 0xFFFFFF)
    }
    return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888)
}

/** Penajaman (unsharp mask sederhana). */
private fun sharpen(b: Bitmap, amount: Float = 0.6f): Bitmap {
    val blur = fastBlur(b, 4)
    val w = b.width; val h = b.height
    val a = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
    val bl = IntArray(w * h).also { blur.getPixels(it, 0, w, 0, 0, w, h) }
    fun ch(p: Int, q: Int, s: Int): Int { val x = (p shr s) and 0xFF; val y = (q shr s) and 0xFF; return (x + (x - y) * amount).toInt().coerceIn(0, 255) }
    for (i in a.indices) a[i] = (a[i] and (0xFF shl 24)) or (ch(a[i], bl[i], 16) shl 16) or (ch(a[i], bl[i], 8) shl 8) or ch(a[i], bl[i], 0)
    return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888)
}

private fun loadForEdit(ctx: Context, uri: Uri, maxDim: Int = 2600): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val s = info.size
            val k = maxDim.toFloat() / maxOf(s.width, s.height)
            if (k < 1f) d.setTargetSize((s.width * k).toInt(), (s.height * k).toInt())
        }
    } else {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / sample > maxDim) sample *= 2
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }
}.getOrNull()

private fun saveEdit(ctx: Context, b: Bitmap, png: Boolean): Boolean = runCatching {
    val name = "SAO_EDIT_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val v = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name + if (png) ".png" else ".jpg")
        put(MediaStore.MediaColumns.MIME_TYPE, if (png) "image/png" else "image/jpeg")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/SAO Edit")
    }
    val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
    ctx.contentResolver.openOutputStream(uri)!!.use { b.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 97, it) }
    true
}.getOrDefault(false)

/** Editor foto AI: auto-enhance, potret blur, hapus latar, tajamkan, filter & penyesuaian. Simpan sebagai salinan. */
@Composable
fun SaoPhotoEditor(uri: Uri, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val scope = rememberCoroutineScope()
    var base by remember { mutableStateOf<Bitmap?>(null) }
    var transparent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>("Memuat foto…") }
    var levels by remember { mutableStateOf<FloatArray?>(null) }
    var bright by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var sat by remember { mutableFloatStateOf(1f) }
    var warmth by remember { mutableFloatStateOf(0f) }
    var filter by remember { mutableIntStateOf(0) }
    var tool by remember { mutableIntStateOf(0) }
    val history = remember { ArrayList<Bitmap>() }
    BackHandler(onBack = onClose)
    LaunchedEffect(uri) {
        base = withContext(Dispatchers.IO) { loadForEdit(ctx, uri) }
        busy = if (base == null) "Gagal membuka foto." else null
    }
    val matrix = buildMatrix(levels, bright, contrast, sat, warmth, filter)

    fun runAi(label: String, f: (Bitmap) -> Bitmap, makesTransparent: Boolean = false) {
        val b = base ?: return
        busy = label
        scope.launch {
            val r = withContext(Dispatchers.Default) { runCatching { f(b) } }
            r.onSuccess { history += b; base = it; if (makesTransparent) transparent = true }
                .onFailure { Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("AI gagal: ${it.message}"), Toast.LENGTH_LONG).show() }
            busy = null
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onClick = onClose)
                Spacer(Modifier.width(8.dp))
                Text("SAO EDITOR", style = SaoTypography.panelTitle, color = accent, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) EditChip("URUNG", false) { base = history.removeAt(history.lastIndex); transparent = false }
                Spacer(Modifier.width(6.dp))
                EditChip("SIMPAN", true) {
                    val b = base ?: return@EditChip
                    busy = "Menyimpan…"
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) { saveEdit(ctx, applyMatrix(b, matrix), transparent) }
                        busy = null
                        Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr(if (ok) "Tersimpan di Pictures/SAO Edit" else "Gagal menyimpan"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                base?.let { b ->
                    Image(
                        b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(matrix)),
                        modifier = Modifier.fillMaxSize().then(if (transparent) Modifier.background(Color(0xFF444444)) else Modifier),
                    )
                }
                busy?.let {
                    Column(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xCC000000)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent)
                        Spacer(Modifier.width(8.dp))
                        Text(it, style = SaoTypography.chip, color = Color.White)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(SaoAppColors.Bg1).saoBottom().padding(10.dp)) {
                SaoTabs(listOf("AI", "Filter", "Atur", "Potong"), tool, { tool = it })
                when (tool) {
                    0 -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditChip("✦ AI Auto Enhance", levels != null) {
                            val b = base ?: return@EditChip
                            if (levels != null) { levels = null; sat = 1f; contrast = 1f } else { levels = autoLevels(b); sat = 1.12f; contrast = 1.05f }
                        }
                        EditChip("◎ AI Potret Blur", false) { runAi("AI memisahkan orang & latar…", ::portraitBlur) }
                        EditChip("✂ AI Hapus Latar", false) { runAi("AI menghapus latar…", ::removeBackground, makesTransparent = true) }
                        EditChip("◆ AI Tajamkan", false) { runAi("Menajamkan detail…", { sharpen(it) }) }
                        EditChip("⟳ Putar", false) { runAi("Memutar…", { b -> Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(90f) }, true) }) }
                    }
                    1 -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FILTERS.forEachIndexed { i, n -> EditChip(n, filter == i) { filter = i } }
                    }
                    3 -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fun xf(label: String, m: Matrix) = runAi(label, { b -> Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true) })
                        fun crop(label: String, rw: Int, rh: Int) = runAi(label, { b ->
                            val target = rw.toFloat() / rh
                            val cur = b.width.toFloat() / b.height
                            if (cur > target) { val w = (b.height * target).toInt(); Bitmap.createBitmap(b, (b.width - w) / 2, 0, w, b.height) }
                            else { val h = (b.width / target).toInt(); Bitmap.createBitmap(b, 0, (b.height - h) / 2, b.width, h) }
                        })
                        EditChip("⟲ Putar kiri", false) { xf("Memutar…", Matrix().apply { postRotate(-90f) }) }
                        EditChip("⟳ Putar kanan", false) { xf("Memutar…", Matrix().apply { postRotate(90f) }) }
                        EditChip("⇋ Balik", false) { xf("Membalik…", Matrix().apply { postScale(-1f, 1f) }) }
                        EditChip("⇵ Balik atas", false) { xf("Membalik…", Matrix().apply { postScale(1f, -1f) }) }
                        EditChip("1:1", false) { crop("Memotong…", 1, 1) }
                        EditChip("4:5", false) { crop("Memotong…", 4, 5) }
                        EditChip("3:4", false) { crop("Memotong…", 3, 4) }
                        EditChip("4:3", false) { crop("Memotong…", 4, 3) }
                        EditChip("16:9", false) { crop("Memotong…", 16, 9) }
                        EditChip("9:16", false) { crop("Memotong…", 9, 16) }
                    }
                    else -> Column {
                        EditSlider("Kecerahan", bright, -1f..1f) { bright = it }
                        EditSlider("Kontras", contrast, 0.5f..1.6f) { contrast = it }
                        EditSlider("Saturasi", sat, 0f..2f) { sat = it }
                        EditSlider("Suhu warna", warmth, -1f..1f) { warmth = it }
                    }
                }
                Text(
                    if (transparent) "Latar dihapus: disimpan sebagai PNG transparan." else "AI berjalan di HP (offline). Hasil disimpan sebagai salinan; foto asli tidak diubah.",
                    style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun EditChip(text: String, active: Boolean, onClick: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Text(
        text, style = SaoTypography.chip, color = if (active) Color(0xFF0B1424) else Color.White, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) accent else Color.White.copy(alpha = 0.1f))
            .border(1.dp, if (active) accent else SaoAppColors.Line, RoundedCornerShape(50)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun EditSlider(label: String, v: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.width(84.dp))
        Slider(v, onChange, valueRange = range, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.2f)))
    }
}
