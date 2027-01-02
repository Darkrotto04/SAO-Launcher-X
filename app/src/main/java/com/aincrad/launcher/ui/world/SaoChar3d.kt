package com.aincrad.launcher.ui.world

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.Race
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Potret model 3D kelas (dunia 3D Godot) yang dirender di CI ke paket char3d (WorldPack; hanya `_head` yang ikut di APK)
 * (`<kelas>_<sudut>.webp`, 16 sudut, latar transparan). Geser = putar model.
 * Bila aset belum ada (build tanpa layar virtual), [fallback] dipakai.
 */
object Char3dFrames {
    const val ANGLES = 16
    /** Versi model/bingkai potret; naikkan bersama VERSION di godot/scripts/portrait.gd agar potret lama dibuat ulang. */
    private const val VERSION = "11"
    private val cache = LruCache<String, ImageBitmap>(8)

    /** Folder potret karakter aktif ("slot0"..), untuk HUD dan jendela status. */
    var active by mutableStateOf<String?>(null)

    /** Naik saat launcher kembali tampil: potret mungkin baru dibuat ulang. */
    var tick by mutableIntStateOf(0)
        private set

    fun refresh() { tick++ }

    /** Data dunia baru selesai diunduh: potret kelas sekarang tersedia. */
    fun reset() { known = null; cache.evictAll(); tick++ }

    fun isCurrent(dir: java.io.File): Boolean = runCatching { java.io.File(dir, "ver.txt").readText().trim() == VERSION }.getOrDefault(false)

    fun isDirty(dir: java.io.File): Boolean = java.io.File(dir, "dirty").exists()

    /** Perlengkapan berganti di luar dunia 3D: potret dibuat ulang saat layar akun dibuka. */
    fun markDirty(dir: java.io.File) {
        runCatching { if (dir.exists()) java.io.File(dir, "dirty").createNewFile() }
    }
    @Volatile private var known: Boolean? = null

    fun available(ctx: Context): Boolean = known ?: runCatching {
        com.aincrad.launcher.update.WorldPack.picture(ctx, "swordsman_m_0.webp") != null
    }.getOrDefault(false).also { known = it }

    /** Ras selain Human punya gambar sendiri, hanya sudut genap. */
    fun frame(ctx: Context, cls: CharClass, i: Int, sex: Gender = Gender.MALE, race: Race = Race.HUMAN): ImageBitmap? {
        val n = Math.floorMod(i, ANGLES)
        val base = "${cls.name.lowercase()}_${if (sex == Gender.FEMALE) "f" else "m"}"
        if (race != Race.HUMAN) asset(ctx, "${base}_${race.name.lowercase()}_${n - n % 2}")?.let { return it }
        return asset(ctx, "${base}_$n")
    }

    /** Wajah model kelas dari dekat, untuk tombol pilihan kelas. */
    fun face(ctx: Context, cls: CharClass, sex: Gender): ImageBitmap? = asset(ctx, "${cls.name.lowercase()}_${if (sex == Gender.FEMALE) "f" else "m"}_head")

    private fun asset(ctx: Context, key: String): ImageBitmap? {
        cache.get(key)?.let { return it }
        return runCatching {
            val b = com.aincrad.launcher.update.WorldPack.picture(ctx, "$key.webp")
            // sebelum dunia diunduh hanya wajah kelas yang ada di APK
            (if (b != null) BitmapFactory.decodeByteArray(b, 0, b.size) else ctx.assets.open("char3d/$key.webp").use { BitmapFactory.decodeStream(it) })?.asImageBitmap()
        }.getOrNull()?.also { cache.put(key, it) }
    }

    /** Folder potret karakter sendiri (dibuat dunia 3D): filesDir/char3d/<name>/<i>.webp. */
    fun ownDir(ctx: Context, name: String?): java.io.File? =
        name?.let { java.io.File(ctx.filesDir, "char3d/$it") }?.takeIf { isCurrent(it) }

    /** Tanda versi folder (berubah saat potret dibuat ulang). */
    fun stamp(dir: java.io.File?): Long = dir?.let { java.io.File(it, "ver.txt").lastModified() } ?: 0L

    fun ownFrame(dir: java.io.File, i: Int): ImageBitmap? = decode(java.io.File(dir, "${Math.floorMod(i, ANGLES)}.webp"))

    /** Potret besar (tinggi 1600 px) untuk panggung status; dimuat satu per satu. */
    fun ownHd(dir: java.io.File, i: Int): ImageBitmap? = decode(java.io.File(dir, "hd_${Math.floorMod(i, ANGLES)}.webp"))

    /** Kepala + leher (untuk potret bulat). */
    fun ownHead(dir: java.io.File): ImageBitmap? = decode(java.io.File(dir, "head.webp"))

    private fun decode(f: java.io.File): ImageBitmap? = runCatching {
        BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
    }.getOrNull()
}

/** Muat 16 sudut: sudut depan dulu supaya model langsung tampil, sisanya menyusul. */
private suspend fun loadFrames(ctx: Context, ownDir: java.io.File?, cls: CharClass, sex: Gender, race: Race = Race.HUMAN, emit: (List<ImageBitmap?>) -> Unit) {
    val out = arrayOfNulls<ImageBitmap>(Char3dFrames.ANGLES)
    for (k in 0 until Char3dFrames.ANGLES) {
        val i = Math.floorMod(1 + if (k % 2 == 0) k / 2 else -(k + 1) / 2, Char3dFrames.ANGLES)
        out[i] = withContext(Dispatchers.IO) { if (ownDir != null) Char3dFrames.ownFrame(ownDir, i) else Char3dFrames.frame(ctx, cls, i, sex, race) }
        if (k == 0 || k == Char3dFrames.ANGLES - 1) emit(out.toList())
    }
}

// Bingkai head.webp dalam meter (HEAD_SPAN & HEAD_BELOW di godot/scripts/portrait.gd)
private const val HEAD_SPAN = 0.50f
private const val HEAD_BELOW = 0.19f

@Composable
private fun rememberOwnHead(own: String?, look: AvatarLook?): ImageBitmap? {
    val ctx = LocalContext.current
    val dir = remember(own, Char3dFrames.tick) { Char3dFrames.ownDir(ctx, own) }
    val stamp = remember(dir, Char3dFrames.tick) { Char3dFrames.stamp(dir) }
    val head by produceState<ImageBitmap?>(null, dir, stamp, look?.charClass, look?.gender) {
        // potret sendiri bila ada, selain itu wajah model realistis class-nya
        value = withContext(Dispatchers.IO) { dir?.let { Char3dFrames.ownHead(it) } ?: look?.let { Char3dFrames.face(ctx, it.charClass, it.gender) } }
    }
    return head
}

/** Gambar kepala: lingkaran bergaris tengah [circleM] meter, tepi bawahnya [belowM] meter di bawah tulang kepala. */
private fun DrawScope.drawHead(head: ImageBitmap, circleM: Float, belowM: Float) {
    val d = size.minDimension
    val h = d * HEAD_SPAN / circleM
    val w = h * head.width / head.height
    val bottom = d + d * (HEAD_BELOW - belowM) / circleM
    drawImage(
        head,
        dstOffset = IntOffset(((size.width - w) / 2f).roundToInt(), (bottom - h).roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        filterQuality = FilterQuality.High,
    )
}

/** Potret bulat wajah karakter sendiri dari model 3D; [fallback] dipakai selama potretnya belum ada. */
@Composable
fun OwnHead(size: Dp, modifier: Modifier = Modifier, own: String? = Char3dFrames.active, look: AvatarLook? = null, fallback: @Composable () -> Unit) {
    val h = rememberOwnHead(own, look)
    if (h != null) Canvas(modifier.size(size).clip(CircleShape)) { drawHead(h, circleM = 0.33f, belowM = 0.155f) }
    else fallback()
}

/**
 * Lencana wajah HUD: wajah besar di dalam cincin, rambut keluar di atas dan samping lingkaran,
 * sedangkan leher tetap terpotong tepi bawah lingkaran.
 */
@Composable
fun OwnHeadBadge(size: Dp, ring: Color, track: Color, own: String? = Char3dFrames.active, look: AvatarLook? = null, fallback: @Composable () -> Unit) {
    val head = rememberOwnHead(own, look)
    if (head == null) {
        Box(Modifier.size(size).clip(CircleShape).background(track).border(2.5.dp, ring, CircleShape), contentAlignment = Alignment.Center) { fallback() }
        return
    }
    Canvas(Modifier.size(size)) {
        val d = this.size.minDimension
        val line = 2.5.dp.toPx()
        val inset = line / 2f
        val arcSize = Size(d - line, d - line)
        drawCircle(track)
        drawCircle(ring, radius = d / 2f - inset, style = Stroke(line))
        val circle = Path().apply { addOval(Rect(line, line, d - line, d - line)) }
        val area = Rect(-d, -d, d * 2f, d)
        // rambut di luar lingkaran: utuh di atas, memudar di bawah garis tengah
        drawIntoCanvas { it.saveLayer(area, Paint()) }
        clipPath(circle, ClipOp.Difference) { drawHead(head, circleM = 0.30f, belowM = 0.17f) }
        drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = d * 0.45f, endY = d * 0.64f),
            topLeft = area.topLeft, size = area.size, blendMode = BlendMode.DstIn,
        )
        drawIntoCanvas { it.restore() }
        clipPath(circle) { drawHead(head, circleM = 0.30f, belowM = 0.17f) }
        // cincin bawah di depan leher
        drawArc(ring, 25f, 130f, false, Offset(inset, inset), arcSize, style = Stroke(line))
    }
}

/**
 * Panggung karakter setinggi layar untuk jendela status: geser = putar, cubit = zoom,
 * ketuk dua kali = wajah / seluruh badan, dan saat diperbesar geser naik-turun = bagian tubuh lain.
 * [centerX] = letak badan (bagian lebar layar), [fill] = tinggi gambar terhadap tinggi panggung,
 * [autoRotate] = berputar pelan selama tidak disentuh dan tidak diperbesar.
 */
@Composable
fun Char3dStage(
    cls: CharClass,
    modifier: Modifier = Modifier,
    own: String? = Char3dFrames.active,
    centerX: Float = 0.3f,
    fill: Float = 1.06f,
    autoRotate: Boolean = false,
    glow: Color = Color(0xFF7FD8FF),
    sex: Gender = Gender.MALE,
    race: Race = Race.HUMAN,
    /** Perbesaran terbesar; panel di kiri dan kanan tetap terbaca bila model tidak menutupinya. */
    maxZoom: Float = 4f,
    fallback: @Composable () -> Unit = {},
) {
    val ctx = LocalContext.current
    val ownDir = remember(own, Char3dFrames.tick) { Char3dFrames.ownDir(ctx, own) }
    val stamp = remember(ownDir, Char3dFrames.tick) { Char3dFrames.stamp(ownDir) }
    if (ownDir == null && !remember { Char3dFrames.available(ctx) }) {
        Box(modifier, contentAlignment = Alignment.Center) { fallback() }
        return
    }
    val small by produceState<List<ImageBitmap?>?>(null, cls, sex, race, own, stamp) { loadFrames(ctx, ownDir, cls, sex, race) { value = it } }
    var angle by remember { mutableFloatStateOf(1f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var touchedAt by remember { mutableStateOf(0L) }
    val spinning = autoRotate && zoom < 1.05f
    LaunchedEffect(spinning) {
        while (spinning) {
            delay(150)
            if (System.currentTimeMillis() - touchedAt > 2500) angle += 1f
        }
    }
    val index = Math.floorMod(Math.round(angle), Char3dFrames.ANGLES)
    // gambar besar menyusul setelah putaran berhenti sebentar
    val hd by produceState<Pair<Int, ImageBitmap>?>(null, ownDir, stamp, index) {
        if (ownDir == null) return@produceState
        delay(if (spinning) 200 else 90)
        withContext(Dispatchers.IO) { Char3dFrames.ownHd(ownDir, index) }?.let { value = index to it }
    }
    val scope = rememberCoroutineScope()

    fun baseHeight(h: Float) = h * fill
    fun anchor(w: Float, h: Float) = Offset(w * centerX, h * 0.985f - baseHeight(h) / 2f)
    fun clampShift(s: Offset, z: Float, h: Float): Offset {
        val room = baseHeight(h) * (z - 1f) / 2f
        return Offset(s.x.coerceIn(-room * 0.5f, room * 0.5f), s.y.coerceIn(-room, room))
    }
    fun toggleFace(h: Float) {
        val z0 = zoom
        val s0 = shift
        val z1 = if (zoom > 1.4f) 1f else minOf(2.5f, maxZoom)
        val s1 = if (z1 == 1f) Offset.Zero else {
            // kepala (30% di atas pusat gambar) dibawa ke sepertiga atas layar
            clampShift(Offset(0f, h * 0.36f - anchor(0f, h).y + 0.30f * baseHeight(h) * z1), z1, h)
        }
        scope.launch {
            animate(0f, 1f, animationSpec = tween(260)) { t, _ ->
                zoom = z0 + (z1 - z0) * t
                shift = s0 + (s1 - s0) * t
            }
        }
    }

    Canvas(
        modifier
            .clipToBounds()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { toggleFace(size.height.toFloat()) }) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // selama belum diperbesar, geseran tegak diteruskan ke halaman di bawahnya
                    var mine = zoom > 1.05f
                    do {
                        val e = awaitPointerEvent()
                        touchedAt = System.currentTimeMillis()
                        val pan = e.calculatePan()
                        val h = size.height.toFloat()
                        if (kotlin.math.abs(pan.x) > kotlin.math.abs(pan.y) || e.changes.size >= 2) mine = true
                        if (e.changes.count { it.pressed } >= 2) {
                            val z = (zoom * e.calculateZoom()).coerceIn(1f, maxZoom)
                            val c = e.calculateCentroid(useCurrent = false) - anchor(size.width.toFloat(), h)
                            shift = clampShift(c - (c - shift) * (z / zoom) + pan, z, h)
                            zoom = z
                        } else if (mine) {
                            angle -= pan.x / 18.dp.toPx()
                            shift = clampShift(shift + Offset(0f, pan.y), zoom, h)
                        }
                        if (mine && pan != Offset.Zero) e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                }
            },
    ) {
        val img = hd?.takeIf { it.first == index }?.second ?: small?.getOrNull(index)
        val bh = baseHeight(size.height) * zoom
        val mid = anchor(size.width, size.height) + shift
        // alas kristal bercahaya di bawah kaki
        val ow = bh * 0.40f
        val oh = bh * 0.055f
        val oc = Offset(mid.x, mid.y + bh * 0.467f)
        drawOval(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), glow.copy(alpha = 0f)), center = oc, radius = ow * 0.6f), oc - Offset(ow / 2f, oh / 2f), Size(ow, oh))
        drawOval(glow.copy(alpha = 0.6f), oc - Offset(ow * 0.38f, oh * 0.32f), Size(ow * 0.76f, oh * 0.64f), style = Stroke(width = 2.dp.toPx()))
        if (img != null) {
            val bw = bh * img.width / img.height
            drawImage(
                img,
                dstOffset = IntOffset((mid.x - bw / 2f).roundToInt(), (mid.y - bh / 2f).roundToInt()),
                dstSize = IntSize(bw.roundToInt(), bh.roundToInt()),
                filterQuality = FilterQuality.High,
            )
        }
    }
}

@Composable
fun Char3dModel(
    cls: CharClass,
    modifier: Modifier = Modifier,
    autoRotate: Boolean = false,
    startAngle: Int = 1,
    glow: Color = Color(0xFF7FD8FF),
    /** Subfolder potret karakter sendiri (mis. "slot0"); bila ada dipakai, bukan model kelas. */
    own: String? = null,
    sex: Gender = Gender.MALE,
    fallback: @Composable () -> Unit = {},
) {
    val ctx = LocalContext.current
    val ownDir = remember(own, Char3dFrames.tick) { Char3dFrames.ownDir(ctx, own) }
    val stamp = remember(ownDir, Char3dFrames.tick) { Char3dFrames.stamp(ownDir) }
    if (ownDir == null && !remember { Char3dFrames.available(ctx) }) {
        Box(modifier, contentAlignment = Alignment.Center) { fallback() }
        return
    }
    val frames by produceState<List<ImageBitmap?>?>(null, cls, sex, own, stamp) { loadFrames(ctx, ownDir, cls, sex) { value = it } }
    var angle by remember(cls) { mutableFloatStateOf(startAngle.toFloat()) }
    var dragging by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(autoRotate, cls) {
        while (autoRotate) {
            delay(150)
            if (dragging == 0f) angle += 1f
        }
    }
    Box(
        modifier.clipToBounds().pointerInput(cls) {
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
            val top = Offset((size.width - w) / 2f, size.height * 0.955f - h / 2f)
            drawOval(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), glow.copy(alpha = 0f)), center = top + Offset(w / 2f, h / 2f), radius = w / 1.6f), top, Size(w, h))
            drawOval(glow.copy(alpha = 0.6f), top + Offset(w * 0.15f, h * 0.2f), Size(w * 0.7f, h * 0.6f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
        }
        val f = frames?.getOrNull(Math.floorMod(Math.round(angle), Char3dFrames.ANGLES))
        if (f != null) {
            Image(f, contentDescription = null, contentScale = ContentScale.FillHeight, modifier = Modifier.fillMaxWidth().fillMaxHeight())
        } else if (frames != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { fallback() }
        }
    }
}
