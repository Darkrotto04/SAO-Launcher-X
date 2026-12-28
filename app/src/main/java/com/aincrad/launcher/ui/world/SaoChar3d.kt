package com.aincrad.launcher.ui.world

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.aincrad.launcher.domain.model.CharClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Potret model 3D kelas (KayKit, dunia 3D Godot) yang dirender di CI ke assets/char3d
 * (`<kelas>_<sudut>.webp`, 16 sudut, latar transparan). Geser = putar model.
 * Bila aset belum ada (build tanpa layar virtual), [fallback] dipakai.
 */
object Char3dFrames {
    const val ANGLES = 16
    private val cache = LruCache<String, ImageBitmap>(64)
    @Volatile private var known: Boolean? = null

    fun available(ctx: Context): Boolean = known ?: runCatching {
        (ctx.assets.list("char3d")?.isNotEmpty() == true)
    }.getOrDefault(false).also { known = it }

    fun frame(ctx: Context, cls: CharClass, i: Int): ImageBitmap? {
        val key = "${cls.name.lowercase()}_${Math.floorMod(i, ANGLES)}"
        cache.get(key)?.let { return it }
        return runCatching {
            ctx.assets.open("char3d/$key.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        }.getOrNull()?.also { cache.put(key, it) }
    }
}

@Composable
fun Char3dModel(
    cls: CharClass,
    modifier: Modifier = Modifier,
    autoRotate: Boolean = false,
    startAngle: Int = 1,
    glow: Color = Color(0xFF7FD8FF),
    fallback: @Composable () -> Unit = {},
) {
    val ctx = LocalContext.current
    if (!remember { Char3dFrames.available(ctx) }) {
        Box(modifier, contentAlignment = Alignment.Center) { fallback() }
        return
    }
    val frames by produceState<List<ImageBitmap?>?>(null, cls) {
        value = withContext(Dispatchers.IO) { (0 until Char3dFrames.ANGLES).map { Char3dFrames.frame(ctx, cls, it) } }
    }
    var angle by remember(cls) { mutableFloatStateOf(startAngle.toFloat()) }
    var dragging by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(autoRotate, cls) {
        while (autoRotate) {
            delay(150)
            if (dragging == 0f) angle += 1f
        }
    }
    Box(
        modifier.pointerInput(cls) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = 1f },
                onDragEnd = { dragging = 0f },
                onDragCancel = { dragging = 0f },
            ) { change, dx ->
                change.consume()
                angle -= dx / 18f
            }
        },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // alas kristal bercahaya di bawah kaki
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width * 0.62f
            val h = size.height * 0.07f
            val top = Offset((size.width - w) / 2f, size.height * 0.93f - h / 2f)
            drawOval(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), glow.copy(alpha = 0f)), center = top + Offset(w / 2f, h / 2f), radius = w / 1.6f), top, Size(w, h))
            drawOval(glow.copy(alpha = 0.6f), top + Offset(w * 0.15f, h * 0.2f), Size(w * 0.7f, h * 0.6f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
        }
        val f = frames?.getOrNull(Math.floorMod(Math.round(angle), Char3dFrames.ANGLES))
        if (f != null) {
            Image(f, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().fillMaxHeight())
        } else if (frames != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { fallback() }
        }
    }
}
