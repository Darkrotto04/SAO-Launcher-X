package com.aincrad.launcher.apps

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kamera bergaya HUD SAO (CameraX). Bisa dipilih sebagai kamera default & melayani "ambil foto" dari aplikasi lain. */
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
        val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
        val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
        var back by remember { mutableStateOf(true) }
        var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
        var grid by remember { mutableStateOf(true) }
        var zoom by remember { mutableFloatStateOf(0f) }
        var camera by remember { mutableStateOf<Camera?>(null) }
        var last by remember { mutableStateOf<Uri?>(null) }
        var busy by remember { mutableStateOf(false) }
        val shutter = remember { Animatable(0f) }

        LaunchedEffect(back) {
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                runCatching {
                    val provider = future.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    provider.unbindAll()
                    camera = provider.bindToLifecycle(
                        this@SaoCameraActivity,
                        if (back) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview, imageCapture,
                    )
                    zoom = 0f
                }.onFailure { Toast.makeText(ctx, "Kamera tidak bisa dibuka: ${it.message}", Toast.LENGTH_LONG).show() }
            }, ContextCompat.getMainExecutor(ctx))
        }
        LaunchedEffect(flash) { imageCapture.flashMode = flash }

        fun shoot() {
            if (busy) return
            busy = true
            scope.launch { shutter.snapTo(1f); shutter.animateTo(0f, tween(250)) }
            val exec = ContextCompat.getMainExecutor(ctx)
            when {
                captureIntent && outputUri != null -> {
                    val stream = runCatching { contentResolver.openOutputStream(outputUri) }.getOrNull()
                    if (stream == null) { busy = false; setResult(Activity.RESULT_CANCELED); finish(); return }
                    imageCapture.takePicture(ImageCapture.OutputFileOptions.Builder(stream).build(), exec, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(r: ImageCapture.OutputFileResults) { stream.close(); setResult(Activity.RESULT_OK); finish() }
                        override fun onError(e: ImageCaptureException) { stream.close(); busy = false; Toast.makeText(ctx, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show() }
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
                else -> {
                    val name = "SAO_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/SAO Camera")
                    }
                    val options = ImageCapture.OutputFileOptions.Builder(contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
                    imageCapture.takePicture(options, exec, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(r: ImageCapture.OutputFileResults) { last = r.savedUri; busy = false }
                        override fun onError(e: ImageCaptureException) { busy = false; Toast.makeText(ctx, "Gagal menyimpan: ${e.message}", Toast.LENGTH_SHORT).show() }
                    })
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            AndroidView({ previewView }, Modifier.fillMaxSize())
            // HUD SAO
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val c = accent
                if (grid) {
                    for (i in 1..2) {
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(w * i / 3f, 0f), Offset(w * i / 3f, h), 1f)
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, h * i / 3f), Offset(w, h * i / 3f), 1f)
                    }
                }
                val m = 28.dp.toPx()
                val l = 36.dp.toPx()
                val sw = 3.dp.toPx()
                listOf(Offset(m, m + 80.dp.toPx()) to Offset(1f, 1f), Offset(w - m, m + 80.dp.toPx()) to Offset(-1f, 1f),
                    Offset(m, h - m - 170.dp.toPx()) to Offset(1f, -1f), Offset(w - m, h - m - 170.dp.toPx()) to Offset(-1f, -1f)).forEach { (p, d) ->
                    drawLine(c, p, Offset(p.x + l * d.x, p.y), sw)
                    drawLine(c, p, Offset(p.x, p.y + l * d.y), sw)
                }
                val cc = Offset(w / 2f, h / 2f)
                drawCircle(c.copy(alpha = 0.8f), radius = 26.dp.toPx(), center = cc, style = Stroke(1.5.dp.toPx()))
                drawLine(c, Offset(cc.x - 40.dp.toPx(), cc.y), Offset(cc.x - 14.dp.toPx(), cc.y), 2f)
                drawLine(c, Offset(cc.x + 14.dp.toPx(), cc.y), Offset(cc.x + 40.dp.toPx(), cc.y), 2f)
                drawLine(c, Offset(cc.x, cc.y - 40.dp.toPx()), Offset(cc.x, cc.y - 14.dp.toPx()), 2f)
                drawLine(c, Offset(cc.x, cc.y + 14.dp.toPx()), Offset(cc.x, cc.y + 40.dp.toPx()), 2f)
                if (shutter.value > 0f) drawRect(Color.White.copy(alpha = shutter.value * 0.8f))
            }
            // Atas
            Row(
                Modifier.fillMaxWidth().background(Color(0x66000000)).statusBarsPadding().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") { finish() }
                Text(if (captureIntent) "AMBIL FOTO" else "SAO CAMERA", style = SaoTypography.panelTitle, color = Color.White, modifier = Modifier.weight(1f))
                SaoRoundButton(
                    when (flash) { ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn; ImageCapture.FLASH_MODE_AUTO -> Icons.Filled.FlashAuto; else -> Icons.Filled.FlashOff },
                    "Flash", active = flash != ImageCapture.FLASH_MODE_OFF,
                ) {
                    flash = when (flash) { ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO; ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON; else -> ImageCapture.FLASH_MODE_OFF }
                }
                SaoRoundButton(Icons.Filled.Grid3x3, "Grid", active = grid) { grid = !grid }
            }
            // Bawah
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x88000000)).saoBottom().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ZOOM", style = SaoTypography.itemCaption, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it; camera?.cameraControl?.setLinearZoom(it) },
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.1f)).border(1.dp, accent, RoundedCornerShape(10.dp))
                            .clickable(enabled = last != null) {
                                last?.let { startActivity(Intent(ctx, SaoGalleryActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(it, "image/jpeg")) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val l = last
                        if (l != null) AsyncImage(model = l, contentDescription = "Foto terakhir", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Filled.Photo, contentDescription = null, tint = Color.White.copy(alpha = 0.5f))
                    }
                    // Tombol shutter: cincin SAO
                    Box(
                        Modifier.size(84.dp).clip(CircleShape).border(4.dp, accent, CircleShape).padding(8.dp).clip(CircleShape)
                            .background(if (busy) Color.Gray else Color.White).clickable { shoot() },
                    )
                    SaoRoundButton(Icons.Filled.Cameraswitch, "Ganti kamera", size = 54.dp) { back = !back }
                }
            }
        }
    }
}
