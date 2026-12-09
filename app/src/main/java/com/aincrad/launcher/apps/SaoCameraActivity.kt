package com.aincrad.launcher.apps

import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.drawText
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mode kamera. */
enum class CamMode(val label: String) { NIGHT("MALAM"), PORTRAIT("POTRET"), MACRO("MAKRO"), PHOTO("FOTO"), VIDEO("VIDEO"), PRO("PRO"), DOCUMENT("DOKUMEN"), SCAN("PINDAI") }

/** Profil warna/kualitas setara merek kamera papan atas. */
val CamProfiles = listOf("Natural (iPhone)", "Vivid (Samsung)", "Leica Authentic", "Leica Vibrant", "Pro Datar")

/** Format keluaran foto / dokumen. */
enum class OutFormat(val label: String, val ext: String, val mime: String) {
    JPG("JPG", "jpg", "image/jpeg"), PNG("PNG", "png", "image/png"), PDF("PDF", "pdf", "application/pdf"),
}

/** Pengaturan kamera (disimpan selama aplikasi terbuka). */
data class CamSettings(
    val jpegQuality: Int = 95,
    val ratio169: Boolean = false,
    val timer: Int = 0,
    val grid: Boolean = true,
    val photoFormat: OutFormat = OutFormat.JPG,
    val docFormat: OutFormat = OutFormat.PDF,
    val docMono: Boolean = false,
    val videoQuality: Int = 3, // 0 SD, 1 HD, 2 FHD, 3 UHD 4K
    val mirrorFront: Boolean = true,
    val audio: Boolean = true,
    /** HDR otomatis bawaan HP (CameraX Extensions AUTO/HDR). */
    val hdr: Boolean = true,
    /** Resolusi tertinggi sensor (mis. 50MP/200MP). */
    val maxRes: Boolean = true,
    val fps60: Boolean = false,
    val stabilize: Boolean = true,
    val hdrVideo: Boolean = false,
    /** Profil warna: 0 Natural, 1 Vivid, 2 Leica Authentic, 3 Leica Vibrant, 4 Pro datar. */
    val profile: Int = 0,
    /** Pipeline kualitas tinggi (noise reduction, ketajaman, tonemap, OIS). */
    val pq: Boolean = true,
) {
    fun encode() = listOf(jpegQuality, if (ratio169) 1 else 0, if (grid) 1 else 0, videoQuality, if (hdr) 1 else 0, if (maxRes) 1 else 0, profile, if (pq) 1 else 0).joinToString(",")
    companion object {
        fun decode(s: String?): CamSettings {
            val v = s?.split(",")?.mapNotNull { it.toIntOrNull() } ?: return CamSettings()
            if (v.size < 8) return CamSettings()
            return CamSettings(jpegQuality = v[0], ratio169 = v[1] == 1, grid = v[2] == 1, videoQuality = v[3], hdr = v[4] == 1, maxRes = v[5] == 1, profile = v[6], pq = v[7] == 1)
        }
    }
}

/** Gradasi warna sesuai profil (pasca-jepret). */
fun gradePhoto(src: Bitmap, profile: Int): Bitmap {
    data class G(val sat: Float, val contrast: Float, val warm: Float, val vignette: Float, val bright: Float)
    val g = when (profile) {
        1 -> G(1.28f, 1.08f, 0f, 0f, 6f)
        2 -> G(0.94f, 1.14f, 0.025f, 0.38f, -2f)
        3 -> G(1.16f, 1.18f, 0.035f, 0.30f, 0f)
        else -> return src
    }
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(out)
    val cm = android.graphics.ColorMatrix().apply { setSaturation(g.sat) }
    val c = g.contrast
    val t = (1f - c) * 128f + g.bright
    cm.postConcat(android.graphics.ColorMatrix(floatArrayOf(
        c * (1f + g.warm), 0f, 0f, 0f, t,
        0f, c, 0f, 0f, t,
        0f, 0f, c * (1f - g.warm), 0f, t,
        0f, 0f, 0f, 1f, 0f,
    )))
    cv.drawBitmap(src, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { colorFilter = android.graphics.ColorMatrixColorFilter(cm) })
    if (g.vignette > 0f) {
        val r = maxOf(src.width, src.height) * 0.75f
        val p = android.graphics.Paint().apply {
            shader = android.graphics.RadialGradient(src.width / 2f, src.height / 2f, r,
                intArrayOf(0x00000000, 0x00000000, ((g.vignette * 255).toInt() shl 24)), floatArrayOf(0f, 0.55f, 1f), android.graphics.Shader.TileMode.CLAMP)
        }
        cv.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
    }
    return out
}

/** Batas zoom aplikasi (di atas zoom hardware = zoom digital potong-tengah). */
const val MAX_ZOOM = 200f

private val VideoQualities = listOf(Quality.SD, Quality.HD, Quality.FHD, Quality.UHD)
private val VideoQualityNames = listOf("SD 480p", "HD 720p", "FHD 1080p", "UHD 4K")

/** Kamera pro bergaya HUD SAO: Foto, Video, Potret (bokeh), Pro (ISO/shutter/WB/fokus/EV), Dokumen (JPG/PNG/PDF). */
class SaoCameraActivity : SaoAppActivity() {

    @Composable
    override fun AppContent() {
        val (granted, request) = rememberPermissions(Manifest.permission.CAMERA)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (!granted) {
                Column(Modifier.fillMaxSize()) {
                    SaoAppHeader("Kamera", Icons.Filled.CameraAlt, onBack = { finish() })
                    PermissionGate(false, "Kamera butuh izin menggunakan kamera HP.", request) {}
                }
            } else {
                CameraScreen()
            }
        }
    }

    private fun stamp() = "SAO_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    /** Simpan ke MediaStore (Pictures/SAO Camera atau Documents/SAO Scan). */
    private fun insertMedia(name: String, fmt: OutFormat, doc: Boolean): Pair<Uri?, OutputStream?> {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.${fmt.ext}")
            put(MediaStore.MediaColumns.MIME_TYPE, fmt.mime)
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, if (doc) "Documents/SAO Scan" else "Pictures/SAO Camera")
        }
        val base = when {
            fmt == OutFormat.PDF && Build.VERSION.SDK_INT >= 29 -> MediaStore.Files.getContentUri("external")
            fmt == OutFormat.PDF -> null
            else -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        if (base == null) {
            val f = File(getExternalFilesDir("SAO Scan"), "$name.${fmt.ext}")
            return Uri.fromFile(f) to f.outputStream()
        }
        val uri = runCatching { contentResolver.insert(base, values) }.getOrNull() ?: return null to null
        return uri to contentResolver.openOutputStream(uri)
    }

    private fun saveBitmap(bmp: Bitmap, fmt: OutFormat, quality: Int, doc: Boolean): Uri? {
        val (uri, out) = insertMedia(stamp(), fmt, doc)
        out?.use { bmp.compress(if (fmt == OutFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, quality, it) } ?: return null
        return uri
    }

    private fun savePdf(pages: List<Bitmap>): Uri? {
        val pdf = PdfDocument()
        pages.forEachIndexed { i, b ->
            // A4 @72dpi; gambar dipaskan proporsional
            val info = PdfDocument.PageInfo.Builder(595, 842, i + 1).create()
            val page = pdf.startPage(info)
            val s = minOf(595f / b.width, 842f / b.height)
            val m = Matrix().apply { postScale(s, s); postTranslate((595 - b.width * s) / 2f, (842 - b.height * s) / 2f) }
            page.canvas.drawBitmap(b, m, Paint(Paint.FILTER_BITMAP_FLAG))
            pdf.finishPage(page)
        }
        val (uri, out) = insertMedia(stamp(), OutFormat.PDF, true)
        return try { out?.use { pdf.writeTo(it) } ?: return null; uri } finally { pdf.close() }
    }

    /** Perjelas dokumen: kontras naik, opsional hitam-putih. */
    private fun enhanceDoc(src: Bitmap, mono: Boolean): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val cm = ColorMatrix()
        if (mono) cm.setSaturation(0f)
        val c = 1.35f
        val t = -0.175f * 255f
        cm.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        android.graphics.Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        return out
    }

    /**
     * JPEG → bitmap tegak. [crop] > 1 = zoom digital: hanya bagian tengah yang didekode (hemat memori),
     * [maxDim] membatasi ukuran agar tidak kehabisan memori di sensor 200MP.
     */
    private fun ImageProxy.toUprightBitmap(mirror: Boolean, crop: Float = 1f, maxDim: Int = 6000): Bitmap {
        val buf = planes[0].buffer
        val bytes = ByteArray(buf.remaining()).also { buf.get(it) }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        val raw: Bitmap = if (w > 0 && h > 0) {
            if (crop > 1.01f) {
                val cw = (w / crop).toInt().coerceAtLeast(16)
                val ch = (h / crop).toInt().coerceAtLeast(16)
                val rect = android.graphics.Rect((w - cw) / 2, (h - ch) / 2, (w + cw) / 2, (h + ch) / 2)
                @Suppress("DEPRECATION")
                val dec = if (Build.VERSION.SDK_INT >= 31) android.graphics.BitmapRegionDecoder.newInstance(bytes, 0, bytes.size)
                else android.graphics.BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false)
                val part = dec!!.decodeRegion(rect, null)
                dec.recycle()
                // Perbesar halus agar hasil tetap tajam dilihat (min. sisi panjang 3000px)
                val target = maxOf(part.width, part.height)
                if (target < 3000) {
                    val k = 3000f / target
                    Bitmap.createScaledBitmap(part, (part.width * k).toInt(), (part.height * k).toInt(), true)
                } else part
            } else {
                var sample = 1
                while (maxOf(w, h) / sample > maxDim) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } else toBitmap()
        val m = Matrix().apply {
            postRotate(imageInfo.rotationDegrees.toFloat())
            if (mirror) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    @SuppressLint("MissingPermission")
    @Composable
    private fun CameraScreen() {
        val ctx = LocalContext.current
        val accent = SaoTheme.colors.accent
        val scope = rememberCoroutineScope()
        val captureIntent = remember { intent?.action == MediaStore.ACTION_IMAGE_CAPTURE }
        val outputUri = remember {
            if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java)
            else @Suppress("DEPRECATION") intent?.getParcelableExtra<Uri>(MediaStore.EXTRA_OUTPUT)
        }
        val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FIT_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
        val camPrefs = remember { ctx.getSharedPreferences("sao_camera", android.content.Context.MODE_PRIVATE) }
        var cfg by remember { mutableStateOf(CamSettings.decode(camPrefs.getString("cfg", null))) }
        LaunchedEffect(cfg) { camPrefs.edit().putString("cfg", cfg.encode()).apply() }
        var mode by remember { mutableStateOf(CamMode.PHOTO) }
        var back by remember { mutableStateOf(true) }
        var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
        var zoomRatio by remember { mutableFloatStateOf(1f) }
        var useWide by remember { mutableStateOf(false) }
        var wideId by remember { mutableStateOf<String?>(null) }
        var camera by remember { mutableStateOf<Camera?>(null) }
        var last by remember { mutableStateOf<Uri?>(null) }
        var lastVideo by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var countdown by remember { mutableIntStateOf(0) }
        var showSettings by remember { mutableStateOf(false) }
        var bokehOk by remember { mutableStateOf<Boolean?>(null) }
        // Pemindai barcode/QR (ML Kit): mode PINDAI + deteksi otomatis di mode foto
        var qrAuto by remember { mutableStateOf(camPrefs.getBoolean("qr_auto", true)) }
        var detected by remember { mutableStateOf<ScanResult?>(null) }
        var detectedAt by remember { mutableLongStateOf(0L) }
        var scanShown by remember { mutableStateOf<ScanResult?>(null) }
        var showHistory by remember { mutableStateOf(false) }
        val analysisExec = remember { java.util.concurrent.Executors.newSingleThreadExecutor() }
        DisposableEffect(Unit) { onDispose { analysisExec.shutdown() } }
        val analyzer = remember {
            BarcodeAnalyzer { list ->
                val r = describeBarcode(list.first())
                detected = r; detectedAt = System.currentTimeMillis()
            }
        }
        LaunchedEffect(scanShown) { analyzer.paused = scanShown != null }
        fun openResult(r: ScanResult) {
            scanShown = r
            ScanHistory.add(ctx, r.raw)
            runCatching {
                val vib = ctx.getSystemService(android.os.Vibrator::class.java)
                vib?.vibrate(android.os.VibrationEffect.createOneShot(40, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        val pickScan = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scanImageUri(ctx, uri) { list ->
                if (list.isEmpty()) toast("Tidak ada barcode/QR di gambar ini") else openResult(describeBarcode(list.first()))
            }
        }
        var recording by remember { mutableStateOf<Recording?>(null) }
        var fallbackVideo by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
        var recStart by remember { mutableLongStateOf(0L) }
        var recElapsed by remember { mutableLongStateOf(0L) }
        var recPaused by remember { mutableStateOf(false) }
        /** Durasi terekam dari CameraX (tidak menghitung saat jeda). */
        var recNanos by remember { mutableLongStateOf(0L) }
        val docPages = remember { mutableStateListOf<Bitmap>() }
        val shutter = remember { Animatable(0f) }
        var focusPoint by remember { mutableStateOf<Offset?>(null) }
        /** Titik fokus terakhir (dipakai ulang saat jepret); null = tengah. Hasil fokus: true terkunci, false gagal. */
        var lockPoint by remember { mutableStateOf<Offset?>(null) }
        var focusOk by remember { mutableStateOf<Boolean?>(null) }
        var evDrag by remember { mutableStateOf(false) }
        LaunchedEffect(back, mode) { lockPoint = null; focusPoint = null; focusOk = null }
        var evShownAt by remember { mutableLongStateOf(0L) }
        // Thumbnail: foto/video SAO Camera terbaru (berurutan dengan hasil sebelumnya)
        LaunchedEffect(Unit) {
            val latest = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadMedia(ctx, 300).firstOrNull { it.bucket == "SAO Camera" } }
            if (latest != null && last == null) { last = latest.uri; lastVideo = latest.video }
        }
        // Pro
        var ev by remember { mutableIntStateOf(0) }
        var isoAuto by remember { mutableStateOf(true) }
        var iso by remember { mutableIntStateOf(400) }
        var shutterIdx by remember { mutableIntStateOf(6) }
        var wb by remember { mutableIntStateOf(CaptureRequest.CONTROL_AWB_MODE_AUTO) }
        var mfAuto by remember { mutableStateOf(true) }
        var mf by remember { mutableFloatStateOf(0f) }
        val shutterSteps = remember { listOf(1_000_000L / 4000, 1_000_000L / 2000, 1_000_000L / 1000, 1_000_000L / 500, 1_000_000L / 250, 1_000_000L / 125, 1_000_000L / 60, 1_000_000L / 30, 1_000_000L / 15, 1_000_000L / 8, 1_000_000L / 4, 1_000_000L / 2, 1_000_000L) }
        val shutterNames = remember { listOf("1/4000", "1/2000", "1/1000", "1/500", "1/250", "1/125", "1/60", "1/30", "1/15", "1/8", "1/4", "1/2", "1\"") }

        val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        LaunchedEffect(mode) {
            if (mode == CamMode.VIDEO && ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                audioPerm.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        val imageCapture = remember(cfg.jpegQuality, cfg.ratio169, cfg.maxRes, mode) {
            ImageCapture.Builder()
                // Kualitas maksimum: proses penuh sensor (lebih lambat sedikit, hasil terbaik)
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setJpegQuality(cfg.jpegQuality)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(
                            if (cfg.ratio169) AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY else AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY,
                        )
                        .setResolutionStrategy(androidx.camera.core.resolutionselector.ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                        .apply { if (cfg.maxRes) setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE) }
                        .build(),
                )
                .build()
        }
        val videoCapture = remember(cfg.videoQuality, cfg.fps60, cfg.stabilize, cfg.hdrVideo) {
            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.fromOrderedList(
                        VideoQualities.take(cfg.videoQuality + 1).reversed(),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                    ),
                )
                .build()
            VideoCapture.Builder(recorder)
                .apply {
                    if (cfg.fps60) setTargetFrameRate(Range(60, 60))
                    if (cfg.stabilize) setVideoStabilizationEnabled(true)
                    if (cfg.hdrVideo) setDynamicRange(androidx.camera.core.DynamicRange.HDR_UNSPECIFIED_10_BIT)
                }
                .build()
        }

        LaunchedEffect(back, mode, imageCapture, videoCapture, useWide, qrAuto) {
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                runCatching {
                    val provider = future.get()
                    val preview = Preview.Builder()
                        .setResolutionSelector(
                            ResolutionSelector.Builder().setAspectRatioStrategy(
                                if (cfg.ratio169 || mode == CamMode.VIDEO) AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY else AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY,
                            ).build(),
                        )
                        .build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    // Cari lensa ultrawide (bidang pandang terlebar) di antara kamera belakang
                    if (wideId == null) {
                        wideId = runCatching {
                            val backs = provider.availableCameraInfos.filter { it.lensFacing == CameraSelector.LENS_FACING_BACK }
                            fun fov(ci: androidx.camera.core.CameraInfo): Float {
                                val c2 = Camera2CameraInfo.from(ci)
                                val f = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.minOrNull() ?: return 0f
                                val w = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)?.width ?: return 0f
                                return w / f
                            }
                            val widest = backs.maxByOrNull { fov(it) }
                            val def = backs.firstOrNull()
                            if (widest != null && def != null && fov(widest) > fov(def) * 1.25f) Camera2CameraInfo.from(widest).cameraId else ""
                        }.getOrDefault("")
                    }
                    val wid = wideId
                    var selector = when {
                        back && (useWide || mode == CamMode.MACRO) && !wid.isNullOrEmpty() -> CameraSelector.Builder()
                            .addCameraFilter { infos -> infos.filter { runCatching { Camera2CameraInfo.from(it).cameraId == wid }.getOrDefault(false) } }
                            .build()
                        back -> CameraSelector.DEFAULT_BACK_CAMERA
                        else -> CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    provider.unbindAll()
                    // Pemrosesan bawaan HP (bokeh / malam / HDR) lewat CameraX Extensions bila vendor mendukung
                    val ext = when (mode) {
                        CamMode.PORTRAIT -> ExtensionMode.BOKEH
                        CamMode.NIGHT -> ExtensionMode.NIGHT
                        CamMode.PHOTO -> if (cfg.hdr) ExtensionMode.AUTO else null
                        else -> null
                    }
                    if (ext != null) {
                        val em = runCatching { ExtensionsManager.getInstanceAsync(ctx, provider).get() }.getOrNull()
                        var ok = em?.isExtensionAvailable(selector, ext) == true
                        var used = ext
                        if (!ok && ext == ExtensionMode.AUTO && em?.isExtensionAvailable(selector, ExtensionMode.HDR) == true) { ok = true; used = ExtensionMode.HDR }
                        bokehOk = ok
                        if (ok) selector = em!!.getExtensionEnabledCameraSelector(selector, used)
                    } else bokehOk = null
                    camera = if (mode == CamMode.VIDEO) {
                        runCatching { provider.bindToLifecycle(this@SaoCameraActivity, selector, preview, videoCapture) }.getOrElse {
                            // HP tidak mendukung kombinasi (mis. HDR10/60fps): pakai pengaturan standar
                            provider.unbindAll()
                            toast("Pengaturan video tidak didukung HP, kembali ke standar")
                            val basic = VideoCapture.withOutput(Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))).build())
                            fallbackVideo = basic
                            provider.bindToLifecycle(this@SaoCameraActivity, selector, preview, basic)
                        }
                    } else {
                        val wantScan = mode == CamMode.SCAN || (qrAuto && mode in listOf(CamMode.PHOTO, CamMode.MACRO, CamMode.DOCUMENT) && !captureIntent)
                        val analysis = if (wantScan) androidx.camera.core.ImageAnalysis.Builder()
                            .setBackpressureStrategy(androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setResolutionSelector(
                                ResolutionSelector.Builder().setResolutionStrategy(
                                    androidx.camera.core.resolutionselector.ResolutionStrategy(android.util.Size(1280, 720), androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                                ).build(),
                            )
                            .build().also { it.setAnalyzer(analysisExec, analyzer) } else null
                        if (mode == CamMode.SCAN) provider.bindToLifecycle(this@SaoCameraActivity, selector, preview, analysis!!)
                        else if (analysis != null) runCatching { provider.bindToLifecycle(this@SaoCameraActivity, selector, preview, imageCapture, analysis) }.getOrElse {
                            // HP tidak mendukung 3 use case sekaligus (mis. dengan HDR): foto tanpa deteksi
                            provider.unbindAll()
                            provider.bindToLifecycle(this@SaoCameraActivity, selector, preview, imageCapture)
                        }
                        else provider.bindToLifecycle(this@SaoCameraActivity, selector, preview, imageCapture)
                    }
                    zoomRatio = 1f
                    ev = 0
                }.onFailure { Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Kamera tidak bisa dibuka: ${it.message}"), Toast.LENGTH_LONG).show() }
            }, ContextCompat.getMainExecutor(ctx))
        }
        LaunchedEffect(flash, imageCapture) { imageCapture.flashMode = flash }
        // Zoom: hardware sampai batas sensor, di atasnya zoom digital (potong tengah) hingga 200x
        val zs = camera?.cameraInfo?.zoomState?.value
        val minZoom = zs?.minZoomRatio ?: 1f
        val hwMax = zs?.maxZoomRatio ?: 1f
        val digital = (zoomRatio / hwMax).coerceAtLeast(1f)
        LaunchedEffect(camera, zoomRatio) { runCatching { camera?.cameraControl?.setZoomRatio(zoomRatio.coerceIn(minZoom, hwMax)) } }

        // Kendali manual mode PRO (Camera2 interop)
        val isoRange: Range<Int> = remember(camera) {
            camera?.let { runCatching { Camera2CameraInfo.from(it.cameraInfo).getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE) }.getOrNull() } ?: Range(50, 3200)
        }
        val maxFocus: Float = remember(camera) {
            camera?.let { runCatching { Camera2CameraInfo.from(it.cameraInfo).getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) }.getOrNull() } ?: 0f
        }
        LaunchedEffect(camera, mode, isoAuto, iso, shutterIdx, wb, mfAuto, mf, cfg.profile, cfg.pq) {
            val cam = camera ?: return@LaunchedEffect
            val c2 = Camera2CameraControl.from(cam.cameraControl)
            val b = CaptureRequestOptions.Builder()
            // Pipeline kualitas (setara kamera flagship): noise reduction, ketajaman, tonemap, koreksi lensa, OIS
            b.setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON)
            if (mode != CamMode.VIDEO) {
                if (cfg.profile == 4) {
                    b.setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_MINIMAL)
                    b.setCaptureRequestOption(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_OFF)
                } else if (cfg.pq) {
                    b.setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)
                    b.setCaptureRequestOption(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_HIGH_QUALITY)
                    b.setCaptureRequestOption(CaptureRequest.TONEMAP_MODE, CaptureRequest.TONEMAP_MODE_HIGH_QUALITY)
                    b.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_ABERRATION_MODE, CaptureRequest.COLOR_CORRECTION_ABERRATION_MODE_HIGH_QUALITY)
                    b.setCaptureRequestOption(CaptureRequest.HOT_PIXEL_MODE, CaptureRequest.HOT_PIXEL_MODE_HIGH_QUALITY)
                    b.setCaptureRequestOption(CaptureRequest.SHADING_MODE, CaptureRequest.SHADING_MODE_HIGH_QUALITY)
                }
            }
            if (mode == CamMode.MACRO) b.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_MACRO)
            if (mode != CamMode.PRO) { runCatching { c2.setCaptureRequestOptions(b.build()) }; return@LaunchedEffect }
            if (!isoAuto) {
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                b.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso.coerceIn(isoRange.lower, isoRange.upper))
                b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterSteps[shutterIdx] * 1000L)
            }
            b.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, wb)
            if (!mfAuto && maxFocus > 0f) {
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                b.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, mf * maxFocus)
            }
            runCatching { c2.setCaptureRequestOptions(b.build()) }
        }
        LaunchedEffect(camera, ev) { runCatching { camera?.cameraControl?.setExposureCompensationIndex(ev) } }
        LaunchedEffect(recording) {
            while (recording != null) { recElapsed = recNanos / 1_000_000L; delay(200) }
        }
        DisposableEffect(Unit) { onDispose { recording?.stop() } }

        val evRange = camera?.cameraInfo?.exposureState?.exposureCompensationRange ?: Range(0, 0)
        val mirror = !back && cfg.mirrorFront

        fun flashFx() = scope.launch { shutter.snapTo(1f); shutter.animateTo(0f, tween(250)) }

        /** Fokus + ukur cahaya di titik [p] (koordinat preview) atau tengah; [then] dipanggil saat fokus selesai. */
        fun focusAt(p: Offset?, then: (() -> Unit)? = null) {
            val cam = camera
            if (cam == null || (mode == CamMode.PRO && !mfAuto)) { then?.invoke(); return }
            val f = previewView.meteringPointFactory
            val pt = if (p != null) f.createPoint(p.x, p.y, 0.12f) else f.createPoint(previewView.width / 2f, previewView.height / 2f, 0.18f)
            val action = FocusMeteringAction.Builder(pt, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
                // Titik yang diketuk dikunci (tidak kembali ke tengah); tanpa titik = AF kontinu tengah
                .apply { if (p != null) disableAutoCancel() else setAutoCancelDuration(4, java.util.concurrent.TimeUnit.SECONDS) }
                .build()
            val fut = runCatching { cam.cameraControl.startFocusAndMetering(action) }.getOrNull()
            if (fut == null) { then?.invoke(); return }
            var done = false
            val finish = { ok: Boolean? -> if (!done) { done = true; focusOk = ok; then?.invoke() } }
            fut.addListener({ finish(runCatching { fut.get().isFocusSuccessful }.getOrNull()) }, ContextCompat.getMainExecutor(ctx))
            // Batas tunggu agar jepretan tidak tertahan lama
            scope.launch { delay(1100); finish(null) }
        }

        fun capturePhotoNow() {
            val exec = ContextCompat.getMainExecutor(ctx)
            busy = true
            flashFx()
            when {
                captureIntent && outputUri != null -> {
                    val stream = runCatching { contentResolver.openOutputStream(outputUri) }.getOrNull()
                    if (stream == null) { busy = false; setResult(Activity.RESULT_CANCELED); finish(); return }
                    imageCapture.takePicture(ImageCapture.OutputFileOptions.Builder(stream).build(), exec, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(r: ImageCapture.OutputFileResults) { stream.close(); setResult(Activity.RESULT_OK); finish() }
                        override fun onError(e: ImageCaptureException) { stream.close(); busy = false; Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Gagal: ${e.message}"), Toast.LENGTH_SHORT).show() }
                    })
                }
                captureIntent -> {
                    val file = File(cacheDir, "capture.jpg")
                    imageCapture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), exec, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                            val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 8 })
                            setResult(Activity.RESULT_OK, Intent().putExtra("data", bmp))
                            finish()
                        }
                        override fun onError(e: ImageCaptureException) { busy = false }
                    })
                }
                mode == CamMode.DOCUMENT || cfg.photoFormat == OutFormat.PNG || mirror || digital > 1.01f || cfg.profile in 1..3 -> {
                    // Ambil ke bitmap: dokumen (perjelas + JPG/PNG/PDF), PNG, atau cermin kamera depan
                    imageCapture.takePicture(exec, object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            val bmp = runCatching { image.toUprightBitmap(mirror, digital).let { if (mode != CamMode.DOCUMENT && cfg.profile in 1..3) gradePhoto(it, cfg.profile) else it } }.getOrNull()
                            image.close()
                            if (bmp == null) { busy = false; return }
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                if (mode == CamMode.DOCUMENT) {
                                    val clean = enhanceDoc(bmp, cfg.docMono)
                                    if (cfg.docFormat == OutFormat.PDF) {
                                        // Kumpulkan halaman; simpan saat menekan SIMPAN PDF
                                        val small = Bitmap.createScaledBitmap(clean, clean.width / 2, clean.height / 2, true)
                                        launch(kotlinx.coroutines.Dispatchers.Main) { docPages += small; busy = false }
                                    } else {
                                        val u = saveBitmap(clean, cfg.docFormat, cfg.jpegQuality, true)
                                        launch(kotlinx.coroutines.Dispatchers.Main) { last = u; lastVideo = false; busy = false; toast(if (u != null) "Dokumen tersimpan (${cfg.docFormat.label})" else "Gagal menyimpan") }
                                    }
                                } else {
                                    val u = saveBitmap(bmp, cfg.photoFormat, cfg.jpegQuality, false)
                                    launch(kotlinx.coroutines.Dispatchers.Main) { last = u; lastVideo = false; busy = false }
                                }
                            }
                        }
                        override fun onError(e: ImageCaptureException) { busy = false; toast("Gagal: ${e.message}") }
                    })
                }
                else -> {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, stamp())
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/SAO Camera")
                    }
                    val options = ImageCapture.OutputFileOptions.Builder(contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
                    imageCapture.takePicture(options, exec, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(r: ImageCapture.OutputFileResults) { last = r.savedUri; lastVideo = false; busy = false }
                        override fun onError(e: ImageCaptureException) { busy = false; toast("Gagal menyimpan: ${e.message}") }
                    })
                }
            }
        }

        fun toggleRecord() {
            val cur = recording
            if (cur != null) { cur.stop(); recording = null; return }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, stamp())
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/SAO Camera")
            }
            val opts = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build()
            val audioOk = cfg.audio && ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            recStart = System.currentTimeMillis()
            recPaused = false
            recNanos = 0L
            recording = (fallbackVideo ?: videoCapture).output.prepareRecording(ctx, opts)
                .apply { if (audioOk) withAudioEnabled() }
                .start(ContextCompat.getMainExecutor(ctx)) { e ->
                    recNanos = e.recordingStats.recordedDurationNanos
                    if (e is VideoRecordEvent.Pause) recPaused = true
                    if (e is VideoRecordEvent.Resume) recPaused = false
                    if (e is VideoRecordEvent.Finalize) {
                        recPaused = false
                        if (!e.hasError()) { last = e.outputResults.outputUri; lastVideo = true; toast("Video tersimpan") }
                        else toast("Rekam gagal (kode ${e.error})")
                        recording = null
                    }
                }
        }

        // Makro: perbesar 2x pada lensa ultrawide (fokus sangat dekat)
        LaunchedEffect(camera, mode) { if (camera != null && mode == CamMode.MACRO) { delay(200); zoomRatio = 2f } }
        // Orientasi fisik HP → rotasi hasil foto/video (foto landscape tidak lagi miring)
        DisposableEffect(imageCapture, videoCapture) {
            val listener = object : android.view.OrientationEventListener(ctx) {
                override fun onOrientationChanged(o: Int) {
                    if (o == ORIENTATION_UNKNOWN) return
                    val rot = when (o) {
                        in 45 until 135 -> android.view.Surface.ROTATION_270
                        in 135 until 225 -> android.view.Surface.ROTATION_180
                        in 225 until 315 -> android.view.Surface.ROTATION_90
                        else -> android.view.Surface.ROTATION_0
                    }
                    imageCapture.targetRotation = rot
                    videoCapture.targetRotation = rot
                    fallbackVideo?.targetRotation = rot
                }
            }
            listener.enable()
            onDispose { listener.disable() }
        }

        fun capturePhoto() {
            if (captureIntent || mode == CamMode.DOCUMENT) { capturePhotoNow(); return }
            busy = true
            focusAt(lockPoint) { capturePhotoNow() }
        }

        // Fokus ulang otomatis setelah zoom berhenti & saat kamera siap (AF kontinu + kunci titik)
        LaunchedEffect(camera, zoomRatio, mode) {
            if (camera == null || mode == CamMode.VIDEO) return@LaunchedEffect
            delay(450)
            focusAt(lockPoint)
        }

        fun shoot() {
            if (busy || countdown > 0) return
            if (mode == CamMode.SCAN) { pickScan.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)); return }
            if (mode == CamMode.VIDEO) { toggleRecord(); return }
            if (cfg.timer > 0) {
                scope.launch {
                    for (i in cfg.timer downTo 1) { countdown = i; delay(1000) }
                    countdown = 0
                    capturePhoto()
                }
            } else capturePhoto()
        }

        Box(Modifier.fillMaxSize()) {
            AndroidView(
                { previewView },
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer { scaleX = digital; scaleY = digital }
                    .pointerInput(camera) {
                        // Cubit 2 jari untuk zoom (1 jari dibiarkan untuk ketuk / tahan-geser)
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val e = awaitPointerEvent()
                                if (e.changes.count { it.pressed } > 1) {
                                    zoomRatio = (zoomRatio * e.calculateZoom()).coerceIn(minZoom, MAX_ZOOM)
                                    e.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (e.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(camera, evRange) {
                        // Geser atas/bawah (langsung, tanpa tahan) = atur cahaya (EV); ringan: seluruh rentang ±EV ≈ 180dp
                        var startEv = 0
                        var acc = 0f
                        detectVerticalDragGestures(
                            onDragStart = { p ->
                                if (camera != null) {
                                    if (focusPoint == null) { focusOk = null; lockPoint = p; focusPoint = p; focusAt(p) }
                                    startEv = ev; acc = 0f; evDrag = true; evShownAt = System.currentTimeMillis()
                                }
                            },
                            onVerticalDrag = { ch, dy ->
                                ch.consume()
                                acc -= dy
                                val span = (evRange.upper - evRange.lower).coerceAtLeast(1)
                                val step = (180.dp.toPx() / span).coerceIn(3.dp.toPx(), 14.dp.toPx())
                                ev = (startEv + (acc / step).toInt()).coerceIn(evRange.lower, evRange.upper)
                                evShownAt = System.currentTimeMillis()
                            },
                            onDragEnd = { evDrag = false },
                            onDragCancel = { evDrag = false },
                        )
                    }
                    .pointerInput(camera) {
                        detectTapGestures { p ->
                            // Ketuk untuk fokus & ukur cahaya
                            if (camera == null) return@detectTapGestures
                            focusOk = null
                            lockPoint = p
                            focusPoint = p
                            focusAt(p)
                            evShownAt = System.currentTimeMillis()
                        }
                    },
            )
            // HUD SAO
            val scanK = if (mode == CamMode.SCAN) androidx.compose.animation.core.rememberInfiniteTransition(label = "scan").animateFloat(
                0.05f, 0.95f, androidx.compose.animation.core.infiniteRepeatable(tween(1600), androidx.compose.animation.core.RepeatMode.Reverse), label = "k",
            ).value else 0f
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val c = accent
                if (cfg.grid) {
                    for (i in 1..2) {
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(w * i / 3f, 0f), Offset(w * i / 3f, h), 1f)
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, h * i / 3f), Offset(w, h * i / 3f), 1f)
                    }
                }
                val m = 28.dp.toPx()
                val l = 36.dp.toPx()
                val sw = 3.dp.toPx()
                listOf(Offset(m, m + 80.dp.toPx()) to Offset(1f, 1f), Offset(w - m, m + 80.dp.toPx()) to Offset(-1f, 1f),
                    Offset(m, h - m - 230.dp.toPx()) to Offset(1f, -1f), Offset(w - m, h - m - 230.dp.toPx()) to Offset(-1f, -1f)).forEach { (p, d) ->
                    drawLine(c, p, Offset(p.x + l * d.x, p.y), sw)
                    drawLine(c, p, Offset(p.x, p.y + l * d.y), sw)
                }
                if (mode == CamMode.SCAN) {
                    // Bingkai pindai persegi + garis pindai bergerak
                    val s = minOf(w, h) * 0.68f
                    val tl = Offset((w - s) / 2f, (h - s) / 2f - 60.dp.toPx())
                    drawRect(Color.Black.copy(alpha = 0.35f), size = androidx.compose.ui.geometry.Size(w, tl.y))
                    drawRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(0f, tl.y + s), size = androidx.compose.ui.geometry.Size(w, h - tl.y - s))
                    drawRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(0f, tl.y), size = androidx.compose.ui.geometry.Size(tl.x, s))
                    drawRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(tl.x + s, tl.y), size = androidx.compose.ui.geometry.Size(w - tl.x - s, s))
                    drawRoundRect(c, tl, androidx.compose.ui.geometry.Size(s, s), androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()), style = Stroke(3.dp.toPx()))
                    val ly = tl.y + s * scanK
                    drawLine(c.copy(alpha = 0.8f), Offset(tl.x + 12.dp.toPx(), ly), Offset(tl.x + s - 12.dp.toPx(), ly), 2.dp.toPx())
                } else if (mode == CamMode.DOCUMENT) {
                    // Bingkai dokumen A4
                    val dw = w * 0.78f
                    val dh = minOf(dw * 1.414f, h * 0.6f)
                    drawRect(c, topLeft = Offset((w - dw) / 2f, (h - dh) / 2f - 40.dp.toPx()), size = androidx.compose.ui.geometry.Size(dw, dh), style = Stroke(2.dp.toPx()))
                } else {
                    val cc = focusPoint ?: Offset(w / 2f, h / 2f)
                    val fc = when (focusOk) { true -> Color(0xFF66BB6A); false -> Color(0xFFFFB74D); else -> c }
                    drawCircle(fc.copy(alpha = 0.9f), radius = 26.dp.toPx(), center = cc, style = Stroke(if (focusOk == true) 2.5.dp.toPx() else 1.5.dp.toPx()))
                    drawLine(c, Offset(cc.x - 40.dp.toPx(), cc.y), Offset(cc.x - 14.dp.toPx(), cc.y), 2f)
                    drawLine(c, Offset(cc.x + 14.dp.toPx(), cc.y), Offset(cc.x + 40.dp.toPx(), cc.y), 2f)
                    drawLine(c, Offset(cc.x, cc.y - 40.dp.toPx()), Offset(cc.x, cc.y - 14.dp.toPx()), 2f)
                    drawLine(c, Offset(cc.x, cc.y + 14.dp.toPx()), Offset(cc.x, cc.y + 40.dp.toPx()), 2f)
                    // Indikator cahaya (matahari) di samping titik fokus
                    if (focusPoint != null && (evDrag || System.currentTimeMillis() - evShownAt < 2500 || ev != 0)) {
                        val sx = cc.x + 52.dp.toPx()
                        val half = 56.dp.toPx()
                        val span = (evRange.upper - evRange.lower).coerceAtLeast(1)
                        val k = (ev - evRange.lower).toFloat() / span
                        val sy = cc.y + half - k * half * 2f
                        drawLine(Color(0xFFFFD54F).copy(alpha = 0.6f), Offset(sx, cc.y - half), Offset(sx, sy - 12.dp.toPx()), 1.5.dp.toPx())
                        drawLine(Color(0xFFFFD54F).copy(alpha = 0.6f), Offset(sx, sy + 12.dp.toPx()), Offset(sx, cc.y + half), 1.5.dp.toPx())
                        drawCircle(Color(0xFFFFD54F), 6.dp.toPx(), Offset(sx, sy))
                        for (i in 0 until 8) {
                            val a = i * Math.PI.toFloat() / 4f
                            drawLine(Color(0xFFFFD54F), Offset(sx + kotlin.math.cos(a) * 8.dp.toPx(), sy + kotlin.math.sin(a) * 8.dp.toPx()), Offset(sx + kotlin.math.cos(a) * 11.dp.toPx(), sy + kotlin.math.sin(a) * 11.dp.toPx()), 1.5.dp.toPx())
                        }
                    }
                }
                if (shutter.value > 0f) drawRect(Color.White.copy(alpha = shutter.value * 0.8f))
            }
            if (countdown > 0) {
                Text("$countdown", style = SaoTypography.hudClock.copy(fontSize = 96.sp), color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            // Atas
            Row(
                Modifier.fillMaxWidth().background(Color(0x66000000)).statusBarsPadding().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") { finish() }
                Column(Modifier.weight(1f)) {
                    Text(if (captureIntent) "AMBIL FOTO" else "SAO CAMERA", style = SaoTypography.panelTitle, color = Color.White)
                    val info = when (mode) {
                        CamMode.VIDEO -> VideoQualityNames[cfg.videoQuality] + if (recording != null) (if (recPaused) " · ❚❚ JEDA " else " · ● REC ") + formatDuration(recElapsed) else ""
                        CamMode.DOCUMENT -> "Dokumen → ${cfg.docFormat.label}" + if (docPages.isNotEmpty()) " · ${docPages.size} halaman" else ""
                        CamMode.PORTRAIT -> if (bokehOk == false) "Bokeh tidak didukung HP ini · foto biasa" else "Bokeh"
                        CamMode.NIGHT -> if (bokehOk == false) "Mode malam tidak tersedia · foto biasa" else "Mode malam · tahan HP diam"
                        CamMode.SCAN -> "Arahkan ke QR / barcode · tombol putih = pindai dari galeri"
                        CamMode.MACRO -> "Makro · dekatkan 3–10 cm · ${CamProfiles[cfg.profile]}"
                        else -> "${if (cfg.ratio169) "16:9" else "4:3"} · ${cfg.photoFormat.label} ${cfg.jpegQuality}% · ${CamProfiles[cfg.profile].substringBefore(' ')}"
                    }
                    Text(info, style = SaoTypography.itemCaption, color = if (recording != null) Color(0xFFFF5252) else SaoAppColors.Muted)
                }
                if (mode != CamMode.VIDEO) SaoRoundButton(
                    when (flash) { ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn; ImageCapture.FLASH_MODE_AUTO -> Icons.Filled.FlashAuto; else -> Icons.Filled.FlashOff },
                    "Flash", active = flash != ImageCapture.FLASH_MODE_OFF,
                ) {
                    flash = when (flash) { ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO; ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON; else -> ImageCapture.FLASH_MODE_OFF }
                }
                else SaoRoundButton(Icons.Filled.FlashOn, "Senter", active = flash == ImageCapture.FLASH_MODE_ON) {
                    flash = if (flash == ImageCapture.FLASH_MODE_ON) ImageCapture.FLASH_MODE_OFF else ImageCapture.FLASH_MODE_ON
                    runCatching { camera?.cameraControl?.enableTorch(flash == ImageCapture.FLASH_MODE_ON) }
                }
                SaoRoundButton(Icons.Filled.Timer, "Timer", active = cfg.timer > 0) {
                    cfg = cfg.copy(timer = when (cfg.timer) { 0 -> 3; 3 -> 10; else -> 0 })
                }
                SaoRoundButton(Icons.Filled.Grid3x3, "Grid", active = cfg.grid) { cfg = cfg.copy(grid = !cfg.grid) }
                SaoRoundButton(Icons.Filled.Settings, "Pengaturan", active = showSettings) { showSettings = !showSettings }
            }
            if (cfg.timer > 0) {
                Text("TIMER ${cfg.timer}s", style = SaoTypography.chip, color = accent, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 64.dp, end = 14.dp))
            }
            // Bawah
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x99000000)).saoBottom().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (mode == CamMode.PRO) {
                    ProSlider("EV ${if (ev > 0) "+" else ""}$ev", ev.toFloat(), evRange.lower.toFloat()..evRange.upper.toFloat().coerceAtLeast(evRange.lower + 0.1f)) { ev = it.toInt() }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CamChip(if (isoAuto) "ISO AUTO" else "ISO $iso", !isoAuto) { isoAuto = !isoAuto }
                        Spacer(Modifier.width(6.dp))
                        CamChip(if (mfAuto) "AF" else "MF", !mfAuto) { mfAuto = !mfAuto }
                        Spacer(Modifier.width(6.dp))
                        listOf(
                            "AWB" to CaptureRequest.CONTROL_AWB_MODE_AUTO, "☀" to CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
                            "☁" to CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT, "💡" to CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT,
                            "▤" to CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT,
                        ).forEach { (n, v) -> CamChip(n, wb == v) { wb = v }; Spacer(Modifier.width(4.dp)) }
                    }
                    if (!isoAuto) {
                        ProSlider("ISO $iso", iso.toFloat(), isoRange.lower.toFloat()..isoRange.upper.toFloat()) { iso = it.toInt() }
                        ProSlider("S ${shutterNames[shutterIdx]}", shutterIdx.toFloat(), 0f..(shutterSteps.size - 1).toFloat()) { shutterIdx = it.toInt() }
                    }
                    if (!mfAuto) ProSlider(if (maxFocus > 0f) "Fokus ${(mf * 100).toInt()}%" else "MF tidak didukung", mf, 0f..1f) { mf = it }
                }
                if (mode == CamMode.SCAN) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CamChip("DARI GALERI", false) { pickScan.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        CamChip("RIWAYAT", false) { showHistory = true }
                        CamChip(if (qrAuto) "DETEKSI DI FOTO: ON" else "DETEKSI DI FOTO: OFF", qrAuto) {
                            qrAuto = !qrAuto; camPrefs.edit().putBoolean("qr_auto", qrAuto).apply()
                        }
                    }
                }
                if (mode == CamMode.DOCUMENT) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutFormat.entries.forEach { f -> CamChip(f.label, cfg.docFormat == f) { cfg = cfg.copy(docFormat = f) } }
                        CamChip(if (cfg.docMono) "HITAM-PUTIH" else "WARNA", cfg.docMono) { cfg = cfg.copy(docMono = !cfg.docMono) }
                        if (docPages.isNotEmpty()) CamChip("SIMPAN PDF (${docPages.size})", true) {
                            val pages = docPages.toList()
                            busy = true
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val u = savePdf(pages)
                                launch(kotlinx.coroutines.Dispatchers.Main) {
                                    busy = false
                                    docPages.clear()
                                    toast(if (u != null) "PDF tersimpan di Documents/SAO Scan" else "Gagal menyimpan PDF")
                                }
                            }
                        }
                    }
                }
                // Cincin zoom ala lensa kamera: geser kiri/kanan, angka ikut berputar
                ZoomDial(
                    zoom = zoomRatio,
                    min = minZoom,
                    max = MAX_ZOOM,
                    digitalFrom = hwMax,
                    accent = accent,
                    onZoom = { useWide = false; zoomRatio = it.coerceIn(minZoom, MAX_ZOOM) },
                )
                if (zoomRatio > hwMax * 1.01f && hwMax > 1f) {
                    Text("Di atas ${"%.0f".format(hwMax)}x = zoom digital (potong tengah), detail berkurang.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                }
                if (!captureIntent) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CamMode.entries.forEach { m ->
                            Text(
                                m.label,
                                style = SaoTypography.chip,
                                color = if (m == mode) accent else Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(enabled = recording == null) { mode = m }.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (mode == CamMode.VIDEO) Text(
                    if (recording == null) "● Rekam · saat merekam: ❚❚ jeda/▶ lanjut (kiri) · ■ berhenti (kanan)" else if (recPaused) "JEDA · ▶ lanjut · ■ berhenti & simpan" else "MEREKAM · ❚❚ jeda · ■ berhenti & simpan",
                    style = SaoTypography.itemCaption, color = if (recording != null) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val activeRec = recording
                    if (activeRec != null) Box(
                        // Jeda / lanjut rekam
                        Modifier.size(54.dp).clip(CircleShape).background(if (recPaused) Color(0xFFFF5252) else Color.White.copy(alpha = 0.15f)).border(2.dp, Color.White, CircleShape)
                            .clickable { if (recPaused) activeRec.resume() else activeRec.pause() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (recPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = if (recPaused) "Lanjut" else "Jeda", tint = Color.White, modifier = Modifier.size(28.dp))
                    } else Box(
                        Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.1f)).border(1.dp, accent, RoundedCornerShape(10.dp))
                            .clickable(enabled = last != null) {
                                last?.let { startActivity(Intent(ctx, SaoGalleryActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(it, if (lastVideo) "video/mp4" else "image/*").putExtra("sao_album", "SAO Camera")) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val l = last
                        if (l != null && !lastVideo) AsyncImage(model = l, contentDescription = "Terakhir", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Filled.Photo, contentDescription = null, tint = Color.White.copy(alpha = if (l != null) 1f else 0.5f))
                    }
                    // Tombol shutter: cincin SAO (merah untuk video)
                    val rec = recording != null
                    Box(
                        Modifier.size(84.dp).clip(CircleShape).border(4.dp, if (mode == CamMode.VIDEO) Color(0xFFFF5252) else accent, CircleShape).padding(if (rec) 22.dp else 8.dp)
                            .clip(if (rec) RoundedCornerShape(6.dp) else CircleShape)
                            .background(if (busy) Color.Gray else if (mode == CamMode.VIDEO) Color(0xFFFF5252) else Color.White)
                            .clickable { shoot() },
                    )
                    if (recording != null) Box(
                        // Berhenti & simpan
                        Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).border(2.dp, Color.White, CircleShape)
                            .clickable { toggleRecord() },
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFF5252))) }
                    else SaoRoundButton(Icons.Filled.Cameraswitch, "Ganti kamera", size = 54.dp) { back = !back }
                }
            }
            // Hasil pindai: mode PINDAI langsung terbuka; mode lain tampil sebagai chip yang bisa diketuk
            val det = detected
            if (det != null && scanShown == null) {
                if (mode == CamMode.SCAN) LaunchedEffect(det) { openResult(det); detected = null }
                else {
                    val fresh by produceState(true, detectedAt) { kotlinx.coroutines.delay(2500); value = false }
                    if (fresh) Row(
                        Modifier.align(Alignment.Center).padding(bottom = 260.dp).clip(RoundedCornerShape(50)).background(Color(0xE6101A2A))
                            .border(1.5.dp, accent, RoundedCornerShape(50)).clickable { openResult(det); detected = null }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.QrCode2, null, tint = accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(det.title.uppercase() + " · " + det.format, style = SaoTypography.chip, color = accent)
                            Text(det.lines.firstOrNull()?.second?.take(40) ?: det.raw.take(40), style = SaoTypography.itemCaption, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
            scanShown?.let { BarcodeResultSheet(it) { scanShown = null; detected = null } }
            if (showHistory) ScanHistorySheet(onPick = { v -> showHistory = false; scanShown = resultFromText(v) }) { showHistory = false }
            if (showSettings) SettingsSheet(cfg, mode) { cfg = it }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, com.aincrad.launcher.ui.i18n.tr(msg), Toast.LENGTH_SHORT).show()

    @Composable
    private fun SettingsSheet(cfg: CamSettings, mode: CamMode, onChange: (CamSettings) -> Unit) {
        Box(Modifier.fillMaxSize().padding(top = 90.dp, start = 12.dp, end = 12.dp), contentAlignment = Alignment.TopCenter) {
            SaoPanel(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PENGATURAN KAMERA", style = SaoTypography.dialogTitle, color = SaoTheme.colors.accent)
                    SettingRow("Profil kualitas & warna") {
                        CamProfiles.forEachIndexed { i, n -> CamChip(n, cfg.profile == i) { onChange(cfg.copy(profile = i)) } }
                    }
                    SettingRow("Pemrosesan") {
                        CamChip("Kualitas tinggi (NR/ketajaman/tonemap)", cfg.pq) { onChange(cfg.copy(pq = !cfg.pq)) }
                        CamChip("Preset flagship", cfg.jpegQuality == 100 && cfg.maxRes && cfg.hdr && cfg.pq) { onChange(cfg.copy(jpegQuality = 100, maxRes = true, hdr = true, pq = true)) }
                    }
                    SettingRow("Kualitas foto") {
                        listOf(70, 85, 95, 100).forEach { q -> CamChip("$q%", cfg.jpegQuality == q) { onChange(cfg.copy(jpegQuality = q)) } }
                    }
                    SettingRow("Rasio") {
                        CamChip("4:3", !cfg.ratio169) { onChange(cfg.copy(ratio169 = false)) }
                        CamChip("16:9", cfg.ratio169) { onChange(cfg.copy(ratio169 = true)) }
                    }
                    SettingRow("Format foto") {
                        listOf(OutFormat.JPG, OutFormat.PNG).forEach { f -> CamChip(f.label, cfg.photoFormat == f) { onChange(cfg.copy(photoFormat = f)) } }
                    }
                    SettingRow("Format dokumen") {
                        OutFormat.entries.forEach { f -> CamChip(f.label, cfg.docFormat == f) { onChange(cfg.copy(docFormat = f)) } }
                    }
                    SettingRow("Kualitas video") {
                        VideoQualityNames.forEachIndexed { i, n -> CamChip(n.substringBefore(' '), cfg.videoQuality == i) { onChange(cfg.copy(videoQuality = i)) } }
                    }
                    SettingRow("Kualitas maksimum") {
                        CamChip("Resolusi penuh sensor", cfg.maxRes) { onChange(cfg.copy(maxRes = !cfg.maxRes)) }
                        CamChip("HDR otomatis", cfg.hdr) { onChange(cfg.copy(hdr = !cfg.hdr)) }
                    }
                    SettingRow("Video lanjutan") {
                        CamChip("60 fps", cfg.fps60) { onChange(cfg.copy(fps60 = !cfg.fps60)) }
                        CamChip("Stabilisasi", cfg.stabilize) { onChange(cfg.copy(stabilize = !cfg.stabilize)) }
                        CamChip("HDR10 10-bit", cfg.hdrVideo) { onChange(cfg.copy(hdrVideo = !cfg.hdrVideo)) }
                    }
                    SettingRow("Timer") {
                        listOf(0, 3, 5, 10).forEach { t -> CamChip(if (t == 0) "MATI" else "${t}s", cfg.timer == t) { onChange(cfg.copy(timer = t)) } }
                    }
                    SettingRow("Lainnya") {
                        CamChip("Grid", cfg.grid) { onChange(cfg.copy(grid = !cfg.grid)) }
                        CamChip("Cermin depan", cfg.mirrorFront) { onChange(cfg.copy(mirrorFront = !cfg.mirrorFront)) }
                        CamChip("Audio video", cfg.audio) { onChange(cfg.copy(audio = !cfg.audio)) }
                    }
                    Text(
                        "Foto: Pictures/SAO Camera · Video: Movies/SAO Camera · Dokumen: Documents/SAO Scan" +
                            if (mode == CamMode.PORTRAIT) "\nPotret memakai mode bokeh bawaan HP bila tersedia." else "",
                        style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRow(label: String, content: @Composable () -> Unit) {
    Column {
        Text(label.uppercase(), style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun CamChip(text: String, active: Boolean, onClick: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Text(
        text,
        style = SaoTypography.chip,
        color = if (active) Color(0xFF0B1424) else Color.White,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) accent else Color.White.copy(alpha = 0.1f))
            .border(1.dp, if (active) accent else SaoAppColors.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun ProSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.width(92.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.weight(1f),
        )
    }
}

@Suppress("unused")
private fun Context.hasPerm(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED


/**
 * Cincin zoom berputar (gaya Xiaomi/kamera digital): skala logaritmik 0.6x–200x digambar melengkung
 * seperti silinder lensa. Geser = zoom halus, getar kecil saat melewati angka utama, ketuk angka = lompat.
 */
@Composable
private fun ZoomDial(zoom: Float, min: Float, max: Float, digitalFrom: Float, accent: Color, onZoom: (Float) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val tm = androidx.compose.ui.text.rememberTextMeasurer(32)
    val presets = remember(min) { (listOf(min) + listOf(1f, 2f, 3f, 5f, 10f, 30f, 60f, 100f, 200f).filter { it > min * 1.05f && it <= max }) }
    val cur by rememberUpdatedState(zoom)
    val anim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val unit = with(density) { 120.dp.toPx() } // piksel per kelipatan 2x
    val ln2 = kotlin.math.ln(2f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            (if (zoom < 10f) "%.1fx" else "%.0fx").format(zoom) + if (zoom > digitalFrom * 1.01f && digitalFrom > 1f) " DIGITAL" else "",
            style = SaoTypography.chip,
            color = if (zoom > digitalFrom * 1.01f && digitalFrom > 1f) Color(0xFFFFD54F) else accent,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        androidx.compose.foundation.Canvas(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .pointerInput(min, max) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { ch, dx ->
                            ch.consume()
                            val before = cur
                            val next = kotlin.math.exp(kotlin.math.ln(before) - dx / unit * ln2).coerceIn(min, max)
                            if (presets.any { p -> (before - p) * (next - p) < 0f }) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onZoom(next)
                        },
                        onDragEnd = {
                            // Tempel ke angka utama bila dekat
                            presets.minByOrNull { kotlin.math.abs(kotlin.math.ln(it / cur)) }?.takeIf { kotlin.math.abs(kotlin.math.ln(it / cur)) < 0.06f }?.let { onZoom(it) }
                        },
                    )
                }
                .pointerInput(min, max) {
                    detectTapGestures { p ->
                        val cx = size.width / 2f
                        val r = size.width / 2.2f
                        val target = presets.minByOrNull { z ->
                            val d = (kotlin.math.ln(z) - kotlin.math.ln(cur)) / ln2 * unit
                            val sx = cx + r * kotlin.math.sin((d / r).coerceIn(-1.5f, 1.5f))
                            kotlin.math.abs(sx - p.x)
                        } ?: return@detectTapGestures
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        val from = cur
                        scope.launch {
                            anim.snapTo(0f)
                            anim.animateTo(1f, tween(260)) { onZoom(kotlin.math.exp(kotlin.math.ln(from) + (kotlin.math.ln(target) - kotlin.math.ln(from)) * value)) }
                        }
                    }
                },
        ) {
            val cx = size.width / 2f
            val r = size.width / 2.2f
            val baseY = size.height * 0.62f
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000), Color.Transparent)))
            fun screen(z: Float): Pair<Float, Float>? {
                val d = (kotlin.math.ln(z) - kotlin.math.ln(zoom)) / ln2 * unit
                val ang = d / r
                if (kotlin.math.abs(ang) > 1.45f) return null
                return (cx + r * kotlin.math.sin(ang)) to kotlin.math.cos(ang)
            }
            // Garis skala halus
            var z = min
            while (z <= max) {
                screen(z)?.let { (x, depth) ->
                    val a = (depth * depth).coerceIn(0f, 1f)
                    drawLine(Color.White.copy(alpha = 0.55f * a), Offset(x, baseY - 7.dp.toPx() * depth), Offset(x, baseY + 7.dp.toPx() * depth), 1.dp.toPx())
                }
                z *= 1.06f
            }
            // Angka utama
            presets.forEach { p ->
                screen(p)?.let { (x, depth) ->
                    val a = (depth * depth).coerceIn(0f, 1f)
                    val near = kotlin.math.abs(kotlin.math.ln(p / zoom)) < 0.04f
                    drawLine((if (near) accent else Color.White).copy(alpha = a), Offset(x, baseY - 12.dp.toPx() * depth), Offset(x, baseY + 12.dp.toPx() * depth), 2.dp.toPx())
                    val label = if (p < 1f) "%.1f".format(p) else "%.0f".format(p)
                    val lay = tm.measure(com.aincrad.launcher.ui.i18n.tr(label), androidx.compose.ui.text.TextStyle(fontSize = (11f + 3f * depth).sp, color = (if (near) accent else Color.White).copy(alpha = a), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                    drawText(lay, topLeft = Offset(x - lay.size.width / 2f, baseY - 14.dp.toPx() - lay.size.height))
                }
            }
            // Penanda tengah
            drawLine(accent, Offset(cx, baseY - 18.dp.toPx()), Offset(cx, baseY + 16.dp.toPx()), 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawPath(Path().apply { moveTo(cx - 6.dp.toPx(), size.height); lineTo(cx + 6.dp.toPx(), size.height); lineTo(cx, size.height - 7.dp.toPx()); close() }, accent)
        }
    }
}
