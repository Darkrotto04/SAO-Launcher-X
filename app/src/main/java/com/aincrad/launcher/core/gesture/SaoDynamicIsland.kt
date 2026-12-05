package com.aincrad.launcher.core.gesture

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import com.aincrad.launcher.apps.MusicState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pulau musik ala Dynamic Island (iPhone) / HyperIsland (Xiaomi).
 *
 * - Ringkas: pil hitam mengelilingi kamera depan; kiri sampul album, kanan gelombang suara.
 * - Ketuk: membesar (sampul, judul, artis, progres, kontrol). Ketuk di luar / tunggu: mengecil.
 * - Tahan: buka SAO Music.
 *
 * Satu View, ukuran jendela ikut dianimasikan agar area kosong tidak menghalangi sentuhan
 * di status bar.
 */
@SuppressLint("ViewConstructor")
class SaoDynamicIsland(
    private val ctx: Context,
    private val wm: WindowManager,
    private val onOpenApp: () -> Unit,
) : View(ctx) {

    private val d = resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    // ---------- Posisi kamera (cutout) ----------
    private val screenW get() = resources.displayMetrics.widthPixels
    private var cutout: Rect? = null

    private fun readCutout() {
        cutout = runCatching {
            val c = if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.windowInsets.displayCutout
            else rootWindowInsets?.displayCutout
            c?.boundingRects?.firstOrNull { it.top < dp(80f) && it.centerX() in (screenW / 4)..(screenW * 3 / 4) }
        }.getOrNull()
    }

    private val camCx get() = cutout?.exactCenterX() ?: (screenW / 2f)
    private val camCy get() = cutout?.exactCenterY() ?: dp(18f)
    private val camR get() = cutout?.let { max(it.width(), it.height()) / 2f } ?: dp(6f)

    // ---------- Ukuran ----------
    private val compactH get() = max(dp(32f), camR * 2 + dp(10f))
    private val compactW get() = min(screenW * 0.62f, dp(250f))
    private val expandedW get() = screenW - dp(20f)
    private val expandedH get() = dp(176f)
    private val topY get() = max(0f, camCy - compactH / 2f)

    // ---------- State ----------
    private var music = MusicState()
    private var art: Bitmap? = null
    private var t = 0f // 0 ringkas → 1 besar
    private var target = 0f
    private var animStart = 0L
    private var animFrom = 0f
    private val ease = PathInterpolator(0.32f, 1.25f, 0.4f, 1f) // sedikit memantul, seperti iOS
    private var lastTouch = 0L
    private var attachedToWm = false
    private val params = WindowManager.LayoutParams(
        1, 1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        else if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    fun attach() {
        if (attachedToWm) return
        readCutout()
        applyWindow()
        runCatching { wm.addView(this, params) }.onSuccess { attachedToWm = true }
    }

    fun detach() {
        if (!attachedToWm) return
        runCatching { wm.removeView(this) }
        attachedToWm = false
    }

    fun update(state: MusicState, bitmap: Bitmap?) {
        music = state
        art = bitmap
        invalidate()
    }

    fun collapse() { animateTo(0f) }

    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    private fun curW() = lerp(compactW, expandedW, t)
    private fun curH() = lerp(compactH, expandedH, t)

    private fun applyWindow() {
        val w = curW().toInt()
        val h = curH().toInt()
        params.width = w
        params.height = h
        params.x = (camCx - w / 2f).toInt().coerceIn(0, max(0, screenW - w))
        params.y = topY.toInt()
        if (attachedToWm) runCatching { wm.updateViewLayout(this, params) }
    }

    private fun animateTo(v: Float) {
        if (target == v && t == v) return
        target = v
        animFrom = t
        animStart = System.currentTimeMillis()
        if (v > 0f) lastTouch = animStart
        postInvalidateOnAnimation()
    }

    // ---------- Gambar ----------
    private val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val accent = Color.parseColor("#FFA726")
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeCap = Paint.Cap.ROUND }
    private val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD }
    private val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 255, 255, 255) }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255); strokeCap = Paint.Cap.ROUND }
    private val prog = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
    private val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A30") }
    private val path = Path()
    private val rf = RectF()

    // Area tombol di mode besar (untuk sentuhan)
    private val btnPrev = RectF()
    private val btnPlay = RectF()
    private val btnNext = RectF()
    private val seekBar = RectF()

    override fun onDraw(c: Canvas) {
        // Animasi morph
        val now = System.currentTimeMillis()
        if (t != target) {
            val f = ((now - animStart) / 380f).coerceIn(0f, 1f)
            t = lerp(animFrom, target, ease.getInterpolation(f))
            if (f >= 1f) t = target
            applyWindow()
        } else if (target > 0f && now - lastTouch > 6000) {
            animateTo(0f) // otomatis mengecil
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val r = lerp(compactH / 2f, dp(42f), t)
        rf.set(0f, 0f, w, h)
        c.drawRoundRect(rf, r, r, black)

        val cur = music.current
        val compactA = (1f - t * 2.2f).coerceIn(0f, 1f)
        val bigA = ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)

        if (compactA > 0f) {
            // Sampul kiri, gelombang kanan; tengah kosong untuk kamera.
            val s = h - dp(10f)
            drawArt(c, dp(6f), (h - s) / 2f, s, s * 0.28f, compactA)
            drawWave(c, w - dp(12f) - dp(22f), h / 2f, dp(22f), h * 0.42f, compactA, 4)
        }
        if (bigA > 0f && cur != null) {
            val pad = dp(18f)
            val top = max(pad, (camCy - topY) + camR + dp(8f)).coerceAtMost(dp(30f))
            val s = dp(58f)
            drawArt(c, pad, top, s, dp(14f), bigA)
            val tx = pad + s + dp(12f)
            val tw = w - tx - pad - dp(34f)
            title.textSize = dp(16f); title.alpha = (255 * bigA).toInt()
            sub.textSize = dp(13f); sub.alpha = (170 * bigA).toInt()
            c.drawText(TextUtils.ellipsize(cur.title, title, tw, TextUtils.TruncateAt.END).toString(), tx, top + dp(24f), title)
            c.drawText(TextUtils.ellipsize(cur.artist, sub, tw, TextUtils.TruncateAt.END).toString(), tx, top + dp(46f), sub)
            drawWave(c, w - pad - dp(24f), top + dp(24f), dp(24f), dp(22f), bigA, 5)

            // Progres
            val py = top + s + dp(22f)
            val dur = cur.duration
            val pos = music.position.coerceAtLeast(0)
            val timeW = dp(44f)
            seekBar.set(pad + timeW, py - dp(12f), w - pad - timeW, py + dp(12f))
            track.strokeWidth = dp(5f); prog.strokeWidth = dp(5f)
            track.alpha = (70 * bigA).toInt(); prog.alpha = (255 * bigA).toInt()
            c.drawLine(seekBar.left, py, seekBar.right, py, track)
            if (dur > 0) {
                val f = (pos.toFloat() / dur).coerceIn(0f, 1f)
                c.drawLine(seekBar.left, py, seekBar.left + seekBar.width() * f, py, prog)
            }
            sub.textSize = dp(11f)
            c.drawText(fmt(pos), pad, py + dp(4f), sub)
            val rem = if (dur > 0) "-" + fmt(dur - pos) else "LIVE"
            c.drawText(rem, w - pad - sub.measureText(rem), py + dp(4f), sub)

            // Kontrol
            val cy = py + dp(38f)
            val cx = w / 2f
            val gap = dp(70f)
            icon.alpha = (255 * bigA).toInt()
            btnPrev.set(cx - gap - dp(24f), cy - dp(24f), cx - gap + dp(24f), cy + dp(24f))
            btnPlay.set(cx - dp(26f), cy - dp(26f), cx + dp(26f), cy + dp(26f))
            btnNext.set(cx + gap - dp(24f), cy - dp(24f), cx + gap + dp(24f), cy + dp(24f))
            drawSkip(c, btnPrev.centerX(), cy, dp(11f), forward = false)
            if (music.playing) drawPause(c, cx, cy, dp(13f)) else drawPlay(c, cx, cy, dp(14f))
            drawSkip(c, btnNext.centerX(), cy, dp(11f), forward = true)
        }

        // Hemat baterai: animasi morph tetap mulus, tapi gelombang di mode kecil cukup ~8 fps
        // (dulu 25 fps terus-menerus di atas aplikasi lain, misalnya saat menonton video).
        if (t != target) postInvalidateOnAnimation()
        else if (target > 0f) postInvalidateDelayed(60)
        else if (music.playing && compactA > 0f) postInvalidateDelayed(125)
    }

    private fun fmt(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }

    private val artMatrix = Matrix()
    private var cachedShader: BitmapShader? = null
    private var cachedShaderFor: android.graphics.Bitmap? = null

    private fun drawArt(c: Canvas, x: Float, y: Float, size: Float, radius: Float, alpha: Float) {
        rf.set(x, y, x + size, y + size)
        val b = art
        if (b == null) {
            placeholder.alpha = (255 * alpha).toInt()
            c.drawRoundRect(rf, radius, radius, placeholder)
            bar.alpha = (255 * alpha).toInt()
            c.drawCircle(rf.centerX(), rf.centerY(), size * 0.16f, bar)
            return
        }
        // Shader di-cache per bitmap (dulu dibuat ulang setiap frame → sampah memori & GC)
        val shader = if (cachedShaderFor === b && cachedShader != null) cachedShader!! else BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { cachedShader = it; cachedShaderFor = b }
        val scale = size / min(b.width, b.height)
        artMatrix.reset()
        artMatrix.setScale(scale, scale)
        artMatrix.postTranslate(x - (b.width * scale - size) / 2f, y - (b.height * scale - size) / 2f)
        shader.setLocalMatrix(artMatrix)
        artPaint.shader = shader
        artPaint.alpha = (255 * alpha).toInt()
        c.drawRoundRect(rf, radius, radius, artPaint)
    }

    /** Gelombang suara: batang beranimasi bila musik diputar, diam bila jeda. */
    private fun drawWave(c: Canvas, x: Float, cy: Float, w: Float, h: Float, alpha: Float, n: Int) {
        bar.alpha = (255 * alpha).toInt()
        val step = w / n
        bar.strokeWidth = step * 0.55f
        val time = System.currentTimeMillis() / 1000.0
        for (i in 0 until n) {
            val amp = if (music.playing) (0.35 + 0.65 * abs(sin(time * (3.1 + i * 0.9) + i * 1.7))).toFloat() else 0.18f
            val bx = x + step * (i + 0.5f)
            val bh = h * amp
            c.drawLine(bx, cy - bh / 2f, bx, cy + bh / 2f, bar)
        }
    }

    private fun drawPlay(c: Canvas, cx: Float, cy: Float, s: Float) {
        path.reset()
        path.moveTo(cx - s * 0.7f, cy - s)
        path.lineTo(cx + s, cy)
        path.lineTo(cx - s * 0.7f, cy + s)
        path.close()
        c.drawPath(path, icon)
    }

    private fun drawPause(c: Canvas, cx: Float, cy: Float, s: Float) {
        val bw = s * 0.55f
        rf.set(cx - s * 0.85f, cy - s, cx - s * 0.85f + bw, cy + s); c.drawRoundRect(rf, dp(2f), dp(2f), icon)
        rf.set(cx + s * 0.85f - bw, cy - s, cx + s * 0.85f, cy + s); c.drawRoundRect(rf, dp(2f), dp(2f), icon)
    }

    private fun drawSkip(c: Canvas, cx: Float, cy: Float, s: Float, forward: Boolean) {
        val dir = if (forward) 1f else -1f
        for (k in 0..1) {
            val ox = cx + dir * (k * s - s * 0.5f)
            path.reset()
            path.moveTo(ox - dir * s * 0.5f, cy - s * 0.8f)
            path.lineTo(ox + dir * s * 0.5f, cy)
            path.lineTo(ox - dir * s * 0.5f, cy + s * 0.8f)
            path.close()
            c.drawPath(path, icon)
        }
    }

    // ---------- Sentuhan ----------
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var longFired = false
    private val longPress = Runnable { longFired = true; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); animateTo(0f); onOpenApp() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> { if (target > 0f) animateTo(0f); return false }
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; downAt = System.currentTimeMillis(); longFired = false
                lastTouch = downAt
                postDelayed(longPress, 550)
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(e.x - downX) > dp(12f) || abs(e.y - downY) > dp(12f)) removeCallbacks(longPress)
                // Geser ke atas saat besar = kecilkan
                if (target > 0f && downY - e.y > dp(40f)) { removeCallbacks(longPress); animateTo(0f) }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                if (longFired) return true
                if (abs(e.x - downX) > dp(12f) || abs(e.y - downY) > dp(12f)) return true
                onTap(e.x, e.y)
            }
            MotionEvent.ACTION_CANCEL -> removeCallbacks(longPress)
        }
        return true
    }

    private fun onTap(x: Float, y: Float) {
        val m = com.aincrad.launcher.apps.SaoMusic
        lastTouch = System.currentTimeMillis()
        if (target < 1f) { animateTo(1f); return }
        val slop = dp(8f)
        when {
            btnPlay.contains(x, y) -> m.toggle(ctx)
            btnPrev.contains(x, y) -> m.prev(ctx)
            btnNext.contains(x, y) -> m.next(ctx)
            seekBar.left - slop <= x && x <= seekBar.right + slop && seekBar.top <= y && y <= seekBar.bottom -> {
                val dur = music.current?.duration ?: 0
                if (dur > 0) m.seek(((x - seekBar.left) / seekBar.width()).coerceIn(0f, 1f).times(dur).toLong())
            }
            else -> animateTo(0f)
        }
        invalidate()
    }
}
