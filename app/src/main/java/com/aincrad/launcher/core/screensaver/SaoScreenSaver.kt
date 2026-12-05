package com.aincrad.launcher.core.screensaver

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.service.dreams.DreamService
import android.view.View
import android.view.WindowManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Setelan screen saver (SharedPreferences "sao_screensaver"). */
object ScreenSaverPrefs {
    /** 0 = Jam SAO, 1 = Slideshow foto. */
    fun mode(ctx: Context) = ctx.getSharedPreferences("sao_screensaver", Context.MODE_PRIVATE).getInt("mode", 0)
    fun setMode(ctx: Context, m: Int) = ctx.getSharedPreferences("sao_screensaver", Context.MODE_PRIVATE).edit().putInt("mode", m).apply()
    /** Sumber slideshow: 0 = foto kamera, 1 = semua foto. */
    fun source(ctx: Context) = ctx.getSharedPreferences("sao_screensaver", Context.MODE_PRIVATE).getInt("src", 0)
    fun setSource(ctx: Context, s: Int) = ctx.getSharedPreferences("sao_screensaver", Context.MODE_PRIVATE).edit().putInt("src", s).apply()
    /** Detik per foto. */
    fun interval(ctx: Context) = ctx.getSharedPreferences("sao_screensaver", Context.MODE_PRIVATE).getInt("sec", 10)
    fun setInterval(ctx: Context, s: Int) = ctx.getSharedPreferences("sao_screensaver", Context.MODE_PRIVATE).edit().putInt("sec", s).apply()
}

/**
 * Tampilan screen saver bergaya SAO: jam besar bercahaya, tanggal, baterai, cincin berputar;
 * mode slideshow menampilkan foto bergantian (crossfade) dengan jam kecil. Posisi bergeser pelan
 * supaya layar AMOLED tidak "burn-in".
 */
class SaoScreenSaverView(ctx: Context) : View(ctx) {
    private val accent = Color.parseColor("#4FC3F7")
    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); textAlign = Paint.Align.CENTER }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; typeface = clockPaint.typeface; textAlign = Paint.Align.CENTER; alpha = 90 }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B3E5FC"); textAlign = Paint.Align.CENTER; letterSpacing = 0.25f }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = accent; strokeCap = Paint.Cap.ROUND }
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id"))
    private val handler = Handler(Looper.getMainLooper())
    private val start = System.currentTimeMillis()

    private val mode = ScreenSaverPrefs.mode(ctx)
    private val photos: List<Uri> = if (mode == 1) loadPhotos(ctx) else emptyList()
    private var photoIdx = 0
    private var cur: Bitmap? = null
    private var prev: Bitmap? = null
    private var swapAt = 0L
    private val interval = ScreenSaverPrefs.interval(ctx) * 1000L

    private val tick = object : Runnable {
        override fun run() {
            if (mode == 1 && photos.isNotEmpty() && System.currentTimeMillis() - swapAt > interval) nextPhoto()
            invalidate()
            // Animasi halus saat crossfade, selain itu cukup 4x per detik (hemat baterai)
            handler.postDelayed(this, if (System.currentTimeMillis() - swapAt < 1200) 33L else 250L)
        }
    }

    init { setBackgroundColor(Color.BLACK) }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (mode == 1 && photos.isNotEmpty()) nextPhoto()
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    private fun loadPhotos(ctx: Context): List<Uri> = runCatching {
        val out = ArrayList<Uri>()
        val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val proj = if (Build.VERSION.SDK_INT >= 29) arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.RELATIVE_PATH) else arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns._ID)
        val cameraOnly = ScreenSaverPrefs.source(ctx) == 0
        ctx.contentResolver.query(base, proj, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
            while (c.moveToNext() && out.size < 400) {
                val rel = if (Build.VERSION.SDK_INT >= 29) c.getString(1).orEmpty() else ""
                if (cameraOnly && Build.VERSION.SDK_INT >= 29 && !(rel.startsWith("DCIM/Camera", true) || rel.contains("SAO Camera", true))) continue
                out += ContentUris.withAppendedId(base, c.getLong(0))
            }
        }
        out.shuffled()
    }.getOrDefault(emptyList())

    private fun nextPhoto() {
        val u = photos[photoIdx % photos.size]
        photoIdx++
        val w = width.coerceAtLeast(720)
        val bmp = runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (o.outWidth / (s * 2) >= w) s *= 2
            context.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }
        }.getOrNull() ?: return
        prev?.recycle()
        prev = cur
        cur = bmp
        swapAt = System.currentTimeMillis()
    }

    private fun drawCover(c: Canvas, b: Bitmap, alpha: Int) {
        val s = maxOf(width / b.width.toFloat(), height / b.height.toFloat())
        val dw = b.width * s; val dh = b.height * s
        // Zoom pelan (Ken Burns)
        val k = 1f + ((System.currentTimeMillis() - swapAt) % 60000L) / 60000f * 0.06f
        val r = RectF((width - dw * k) / 2f, (height - dh * k) / 2f, (width + dw * k) / 2f, (height + dh * k) / 2f)
        bmpPaint.alpha = alpha
        c.drawBitmap(b, null, r, bmpPaint)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val now = System.currentTimeMillis()
        val t = (now - start) / 1000f
        // Geser posisi tiap menit (anti burn-in)
        val minute = (now / 60000L).toInt()
        val dx = sin(minute * 1.7f) * w * 0.08f
        val dy = cos(minute * 1.3f) * h * 0.06f

        if (mode == 1 && cur != null) {
            val fade = ((now - swapAt) / 1200f).coerceIn(0f, 1f)
            prev?.let { if (fade < 1f) drawCover(c, it, 255) }
            drawCover(c, cur!!, (fade * 255).toInt())
            // Gradasi bawah agar jam terbaca
            val g = Paint().apply { shader = LinearGradient(0f, h * 0.55f, 0f, h, Color.TRANSPARENT, Color.argb(200, 0, 0, 0), Shader.TileMode.CLAMP) }
            c.drawRect(0f, h * 0.55f, w, h, g)
            val size = min(w, h) * 0.16f
            clockPaint.textSize = size
            c.drawText(timeFmt.format(Date(now)), w * 0.5f + dx * 0.3f, h * 0.86f, clockPaint)
            smallPaint.textSize = size * 0.2f
            c.drawText(dateFmt.format(Date(now)).uppercase(), w * 0.5f + dx * 0.3f, h * 0.86f + size * 0.38f, smallPaint)
            return
        }

        // ---- Jam SAO ----
        val bg = Paint().apply { shader = RadialGradient(w / 2f + dx, h / 2f + dy, maxOf(w, h) * 0.7f, Color.parseColor("#0D2236"), Color.BLACK, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w, h, bg)
        // Kisi heksagon samar
        val hex = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.argb(22, 79, 195, 247); strokeWidth = 1.5f }
        val r = min(w, h) * 0.06f
        var row = 0
        var y = 0f
        while (y < h + r) {
            var x = if (row % 2 == 0) 0f else r * 0.866f
            while (x < w + r) {
                val path = android.graphics.Path()
                for (i in 0..6) {
                    val a = Math.toRadians(60.0 * i + 30).toFloat()
                    val px = x + cos(a) * r; val py = y + sin(a) * r
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                c.drawPath(path, hex)
                x += r * 1.732f
            }
            y += r * 1.5f; row++
        }
        val cx = w / 2f + dx; val cy = h / 2f + dy
        val rad = min(w, h) * 0.34f
        // Cincin berputar
        ringPaint.strokeWidth = rad * 0.018f
        ringPaint.alpha = 70
        c.drawCircle(cx, cy, rad, ringPaint)
        ringPaint.alpha = 220
        val rect = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
        c.drawArc(rect, (t * 20f) % 360f, 70f, false, ringPaint)
        c.drawArc(rect, (t * 20f + 180f) % 360f, 40f, false, ringPaint)
        val r2 = rad * 0.86f
        ringPaint.strokeWidth = rad * 0.008f
        ringPaint.alpha = 140
        c.drawArc(RectF(cx - r2, cy - r2, cx + r2, cy + r2), (-t * 35f) % 360f, 120f, false, ringPaint)
        // Jam bercahaya
        val time = timeFmt.format(Date(now))
        val size = rad * 0.62f
        clockPaint.textSize = size; glowPaint.textSize = size
        glowPaint.maskFilter = android.graphics.BlurMaskFilter(size * 0.12f, android.graphics.BlurMaskFilter.Blur.NORMAL)
        c.drawText(time, cx, cy + size * 0.32f, glowPaint)
        c.drawText(time, cx, cy + size * 0.32f, clockPaint)
        // Titik detik
        val sec = (now / 1000L % 60).toFloat()
        val sa = Math.toRadians((sec * 6f - 90f).toDouble())
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        c.drawCircle(cx + cos(sa).toFloat() * rad, cy + sin(sa).toFloat() * rad, rad * 0.035f, dot)
        // Tanggal & baterai
        smallPaint.textSize = size * 0.17f
        c.drawText(dateFmt.format(Date(now)).uppercase(), cx, cy + size * 0.32f + size * 0.42f, smallPaint)
        val bat = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lvl = bat?.let { it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: -1
        val charging = (bat?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1).let { it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL }
        if (lvl >= 0) c.drawText((if (charging) "⚡ " else "") + "HP $lvl%", cx, cy - size * 0.55f, smallPaint)
        smallPaint.alpha = 120
        c.drawText("SWORD ART ONLINE", cx, cy + rad + size * 0.35f, smallPaint)
        smallPaint.alpha = 255
    }
}

/** Screen saver sistem Android (Setelan → Tampilan → Screen saver / Daydream). */
class SaoDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        setContentView(SaoScreenSaverView(this))
    }
}

/** Pratinjau / jalankan screen saver langsung dari launcher (ketuk untuk keluar). */
class SaoScreenSaverActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.hide(android.view.WindowInsets.Type.systemBars())
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(SaoScreenSaverView(this).apply { setOnClickListener { finish() } })
    }
}
