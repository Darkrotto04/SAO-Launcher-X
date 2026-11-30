package com.aincrad.launcher.core.gesture

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.aincrad.launcher.MainActivity
import com.aincrad.launcher.SaoLauncherApp
import com.aincrad.launcher.data.settings.GestureCfg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Gesture & bola melayang SAO di seluruh sistem, memakai layanan Aksesibilitas (tanpa root/ADB):
 *  - Swipe dari tepi kanan/kiri ke dalam → Kembali
 *  - Swipe dari tepi bawah ke atas → Multitasking
 *  - Bola SAO melayang (bisa digeser, transparansi diatur); ketuk → menu gulir (Home, Kembali, dll.)
 */
class SaoGestureService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var wm: WindowManager
    private var cfg = GestureCfg()
    private val edges = mutableListOf<View>()
    private var bottom: View? = null
    private var ball: BallView? = null
    private var ballParams: WindowManager.LayoutParams? = null
    private var menu: View? = null
    private var locked = false
    private var pendingTap: Runnable? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Sembunyikan saat layar mati / lockscreen / screensaver; muncul lagi setelah HP dibuka. */
    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> setLocked(true)
                Intent.ACTION_USER_PRESENT -> setLocked(false)
                Intent.ACTION_SCREEN_ON -> setLocked(isKeyguard())
                Intent.ACTION_DREAMING_STARTED -> setLocked(true)
                Intent.ACTION_DREAMING_STOPPED -> setLocked(isKeyguard())
            }
        }
    }

    private fun isKeyguard(): Boolean = runCatching {
        getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
    }.getOrDefault(false)

    private fun setLocked(l: Boolean) {
        if (locked == l) return
        locked = l
        if (l) closeMenu()
        val vis = if (l) View.GONE else View.VISIBLE
        edges.forEach { it.visibility = vis }
        bottom?.visibility = vis
        ball?.visibility = vis
        island?.visibility = if (l || !islandWanted) View.GONE else View.VISIBLE
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WindowManager::class.java)
        val f = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_DREAMING_STARTED); addAction(Intent.ACTION_DREAMING_STOPPED)
        }
        runCatching { androidx.core.content.ContextCompat.registerReceiver(this, screenReceiver, f, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED) }
        startIsland()
        locked = isKeyguard()
        val settings = (application as SaoLauncherApp).container.settings
        scope.launch {
            settings.settings.map { it.gesture }.distinctUntilChanged { a, b -> a.copy(ballX = 0, ballY = 0) == b.copy(ballX = 0, ballY = 0) }.collect { c ->
                cfg = c
                rebuild()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Cadangan: cek ulang status lockscreen saat jendela berganti
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) setLocked(isKeyguard())
    }
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        removeAll()
        safeRemove(island); island = null
        runCatching { unregisterReceiver(screenReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    private fun overlayParams(w: Int, h: Int, gravity: Int, touchable: Boolean = true) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply { this.gravity = gravity }

    private fun safeRemove(v: View?) { if (v != null) runCatching { wm.removeView(v) } }

    private fun removeAll() {
        edges.forEach(::safeRemove); edges.clear()
        safeRemove(bottom); bottom = null
        safeRemove(ball); ball = null
        closeMenu()
    }

    private fun rebuild() {
        removeAll()
        val h = resources.displayMetrics.heightPixels
        if (cfg.edgeBack) {
            val sides = when (cfg.backSide) { 1 -> listOf(Gravity.START); 2 -> listOf(Gravity.START, Gravity.END); else -> listOf(Gravity.END) }
            sides.forEach { side ->
                val v = EdgeView(this, fromRight = side == Gravity.END) { performGlobalAction(GLOBAL_ACTION_BACK) }
                runCatching { wm.addView(v, overlayParams(dp(18), (h * 0.62f).toInt(), side or Gravity.CENTER_VERTICAL)) }.onSuccess { edges += v }
            }
        }
        if (cfg.bottomRecents) {
            val v = BottomView(this, onUp = { performGlobalAction(GLOBAL_ACTION_RECENTS) }, onLongUp = { goHome() })
            runCatching { wm.addView(v, overlayParams((resources.displayMetrics.widthPixels * 0.5f).toInt(), dp(16), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)) }.onSuccess { bottom = v }
        }
        if (cfg.ball) addBall()
        // Terapkan status kunci layar ke overlay baru
        val l = locked
        locked = !l
        setLocked(l)
    }

    // ------------------------------------------------------------------ bola melayang

    @SuppressLint("ClickableViewAccessibility")
    private fun addBall() {
        val size = dp(cfg.ballSize.coerceIn(36, 80))
        val v = BallView(this).apply { alpha = cfg.ballAlpha.coerceIn(0.15f, 1f) }
        val sw = resources.displayMetrics.widthPixels
        val p = overlayParams(size, size, Gravity.TOP or Gravity.START).apply {
            x = if (cfg.ballX < 0) sw - size - dp(4) else cfg.ballX.coerceIn(0, sw - size)
            y = cfg.ballY.coerceIn(0, resources.displayMetrics.heightPixels - size)
        }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false; v.alpha = 1f }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) { p.x = startX + dx.toInt(); p.y = startY + dy.toInt(); runCatching { wm.updateViewLayout(v, p) } }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = cfg.ballAlpha.coerceIn(0.15f, 1f)
                    if (moved) {
                        // Menempel ke tepi terdekat
                        p.x = if (p.x + size / 2 < sw / 2) dp(4) else sw - size - dp(4)
                        runCatching { wm.updateViewLayout(v, p) }
                        val nx = p.x; val ny = p.y
                        scope.launch {
                            val s = (application as SaoLauncherApp).container.settings
                            s.setGestureCfg(cfg.copy(ballX = nx, ballY = ny).also { cfg = it })
                        }
                    } else {
                        // Ketuk 2x = langsung ke Home; ketuk 1x = buka/tutup menu
                        val p0 = pendingTap
                        if (p0 != null) {
                            handler.removeCallbacks(p0)
                            pendingTap = null
                            closeMenu()
                            goHome()
                        } else {
                            val r = Runnable { pendingTap = null; if (menu == null) openMenu() else closeMenu() }
                            pendingTap = r
                            handler.postDelayed(r, 260)
                        }
                    }
                }
            }
            true
        }
        runCatching { wm.addView(v, p) }.onSuccess { ball = v; ballParams = p }
    }

    private fun goHome() {
        // Kembali ke Home Screen SAO Launcher
        val ok = runCatching {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }.isSuccess
        if (!ok) performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun openApp(cls: String) {
        runCatching { startActivity(Intent().setClassName(packageName, "com.aincrad.launcher.apps.$cls").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // ------------------------------------------------------------------ pulau musik (Dynamic Island)

    private var island: LinearLayout? = null
    private var islandWanted = false
    private var islandExpanded = false
    private var islandDisc: android.widget.ImageView? = null
    private var islandTitle: TextView? = null
    private var islandControls: LinearLayout? = null
    private var islandPlay: TextView? = null
    private var islandArtist: TextView? = null
    private var discAnim: android.animation.ObjectAnimator? = null
    private var lastArtUri: String? = null

    private fun startIsland() {
        scope.launch {
            com.aincrad.launcher.apps.SaoMusic.state.collect { s ->
                islandWanted = cfg.island && s.current != null
                if (!islandWanted) { island?.visibility = View.GONE; discAnim?.pause(); return@collect }
                if (island == null) addIsland()
                island?.visibility = if (locked) View.GONE else View.VISIBLE
                val t = s.current!!
                islandTitle?.text = t.title
                islandArtist?.text = t.artist
                islandPlay?.text = if (s.playing) "❚❚" else "▶"
                if (s.playing) { if (discAnim?.isStarted == true) discAnim?.resume() else discAnim?.start() } else discAnim?.pause()
                val key = t.uri.toString()
                if (key != lastArtUri) {
                    lastArtUri = key
                    val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.aincrad.launcher.apps.loadArt(this@SaoGestureService, t.uri, 160) }
                    islandDisc?.setImageBitmap(bmp ?: discPlaceholder())
                }
            }
        }
    }

    private fun discPlaceholder(): android.graphics.Bitmap {
        val b = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(32f, 32f, 32f, Color.parseColor("#3A3A40"), Color.BLACK, Shader.TileMode.CLAMP)
        c.drawCircle(32f, 32f, 32f, p)
        p.shader = null; p.color = Color.parseColor("#FFA726"); c.drawCircle(32f, 32f, 8f, p)
        return b
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addIsland() {
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(Color.BLACK) }
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val disc = object : android.widget.ImageView(this) {
            private val clip = Path()
            override fun onDraw(c: Canvas) {
                clip.reset(); clip.addCircle(width / 2f, height / 2f, width / 2f, Path.Direction.CW)
                c.save(); c.clipPath(clip); super.onDraw(c); c.restore()
            }
        }.apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            setImageBitmap(discPlaceholder())
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
        }
        val title = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 12f; maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE; isSelected = true; marqueeRepeatLimit = -1
            setPadding(dp(8), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(dp(130), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val eq = TextView(this).apply { text = "♫"; setTextColor(Color.parseColor("#FFA726")); textSize = 13f }
        row.addView(disc); row.addView(title); row.addView(eq)
        val artist = TextView(this).apply { setTextColor(Color.argb(170, 255, 255, 255)); textSize = 11f; maxLines = 1; setPadding(dp(34), 0, 0, dp(2)) }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(0, dp(4), 0, dp(4)) }
        fun ctl(label: String, big: Boolean = false, act: () -> Unit) = TextView(this).apply {
            text = label; setTextColor(if (big) Color.BLACK else Color.WHITE); textSize = if (big) 18f else 16f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (big) Color.parseColor("#FFA726") else Color.argb(40, 255, 255, 255)) }
            layoutParams = LinearLayout.LayoutParams(dp(if (big) 44 else 36), dp(if (big) 44 else 36)).apply { marginStart = dp(10); marginEnd = dp(10) }
            setOnClickListener { act() }
        }
        val music = com.aincrad.launcher.apps.SaoMusic
        controls.addView(ctl("⏮") { music.prev(this) })
        val play = ctl("▶", big = true) { music.toggle(this) }
        controls.addView(play)
        controls.addView(ctl("⏭") { music.next(this) })
        pill.addView(row); pill.addView(artist); pill.addView(controls)
        artist.visibility = View.GONE
        val p = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { y = dp(6) }
        val gd = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                islandExpanded = !islandExpanded
                controls.visibility = if (islandExpanded) View.VISIBLE else View.GONE
                artist.visibility = controls.visibility
                (pill.background as GradientDrawable).cornerRadius = dp(if (islandExpanded) 26 else 22).toFloat()
                return true
            }
            override fun onLongPress(e: MotionEvent) { openApp("SaoMusicActivity") }
        })
        row.setOnTouchListener { _, e -> gd.onTouchEvent(e) }
        runCatching { wm.addView(pill, p) }.onSuccess {
            island = pill; islandDisc = disc; islandTitle = title; islandControls = controls; islandPlay = play; islandArtist = artist
            discAnim = android.animation.ObjectAnimator.ofFloat(disc, "rotation", 0f, 360f).apply {
                duration = 6000; repeatCount = android.animation.ValueAnimator.INFINITE; interpolator = android.view.animation.LinearInterpolator()
            }
        }
    }

    private fun item(label: String, act: () -> Unit): Pair<String, () -> Unit> = label to act

    @SuppressLint("ClickableViewAccessibility")
    private fun openMenu() {
        val items = buildList<Pair<String, () -> Unit>> {
            add(item("⌂  Home") { goHome() })
            add(item("▤  Multitasking") { performGlobalAction(GLOBAL_ACTION_RECENTS) })
            add(item("🔔  Notifikasi") { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) })
            add(item("⚙  Setelan cepat") { performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) })
            if (Build.VERSION.SDK_INT >= 28) {
                add(item("📷  Screenshot") { scope.launch { kotlinx.coroutines.delay(350); performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) } })
                add(item("🔒  Kunci layar") { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) })
            }
            add(item("⏻  Menu daya") { performGlobalAction(GLOBAL_ACTION_POWER_DIALOG) })
            add(item("◫  Layar terpisah") { performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) })
            add(item("◉  SAO Kamera") { openApp("SaoCameraActivity") })
            add(item("🌐  SAO Browser") { openApp("SaoBrowserActivity") })
            add(item("♪  SAO Musik") { openApp("SaoMusicActivity") })
            add(item("☎  SAO Telepon") { openApp("SaoDialerActivity") })
            add(item("✕  Tutup menu  (ketuk bola 2x = Home)") { })
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val title = TextView(this).apply {
            text = "SAO MENU"; setTextColor(Color.parseColor("#FFA726")); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.2f; setPadding(dp(12), dp(6), dp(12), dp(8))
        }
        list.addView(title)
        items.forEach { (label, act) ->
            list.addView(TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 15f
                setPadding(dp(14), dp(11), dp(18), dp(11))
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#1AFFFFFF")) }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
                setOnClickListener { closeMenu(); act() }
            })
        }
        val scroll = ScrollView(this).apply {
            addView(list)
            isVerticalScrollBarEnabled = true
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#E60B1424"))
                setStroke(dp(2), Color.parseColor("#FFA726"))
            }
        }
        val sw = resources.displayMetrics.widthPixels
        val sh = resources.displayMetrics.heightPixels
        val bp = ballParams
        val w = dp(210)
        val h = (sh * 0.5f).toInt()
        val p = overlayParams(w, h, Gravity.TOP or Gravity.START).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            val bs = dp(cfg.ballSize)
            x = if (bp == null) (sw - w) / 2 else if (bp.x + bs / 2 > sw / 2) (bp.x - w - dp(6)).coerceAtLeast(0) else (bp.x + bs + dp(6)).coerceAtMost(sw - w)
            y = ((bp?.y ?: (sh / 3)) - h / 3).coerceIn(dp(24), sh - h - dp(24))
        }
        scroll.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) { closeMenu(); true } else false }
        runCatching { wm.addView(scroll, p) }.onSuccess { menu = scroll }
    }

    private fun closeMenu() { safeRemove(menu); menu = null }
}

/** Bola melayang gaya AssistiveTouch: kotak membulat gelap transparan + 3 lingkaran putih bertingkat. */
private class BallView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val r = w / 2f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(150, 20, 20, 22)
        c.drawRoundRect(0f, 0f, w, w, w * 0.28f, w * 0.28f, paint)
        paint.color = Color.argb(70, 255, 255, 255)
        c.drawCircle(r, r, r * 0.68f, paint)
        paint.color = Color.argb(110, 255, 255, 255)
        c.drawCircle(r, r, r * 0.52f, paint)
        paint.color = Color.argb(235, 255, 255, 255)
        c.drawCircle(r, r, r * 0.36f, paint)
    }
}

/** Strip tepi: swipe ke dalam → Kembali (dengan panah indikator). */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
private class EdgeView(ctx: Context, private val fromRight: Boolean, private val onBack: () -> Unit) : View(ctx) {
    private var downX = 0f
    private var pull = 0f
    private var touchY = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFA726") }
    private val trigger = 46 * ctx.resources.displayMetrics.density

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.rawX; pull = 0f; touchY = e.y }
            MotionEvent.ACTION_MOVE -> { pull = (if (fromRight) downX - e.rawX else e.rawX - downX).coerceAtLeast(0f); touchY = e.y; invalidate() }
            MotionEvent.ACTION_UP -> { if (pull > trigger) { performHapticFeedback(HAPTIC_FEEDBACK_ENABLED); onBack() }; pull = 0f; invalidate() }
            MotionEvent.ACTION_CANCEL -> { pull = 0f; invalidate() }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        if (pull <= 0f) return
        val k = (pull / trigger).coerceAtMost(1f)
        paint.alpha = (90 + 165 * k).toInt()
        val w = width.toFloat()
        val cx = if (fromRight) w - w * k * 0.9f else w * k * 0.9f
        c.drawCircle(cx, touchY, w * 0.45f, paint)
    }
}

/** Strip bawah: swipe ke atas → Multitasking; swipe panjang → Home. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
private class BottomView(ctx: Context, private val onUp: () -> Unit, private val onLongUp: () -> Unit) : View(ctx) {
    private var downY = 0f
    private val d = ctx.resources.displayMetrics.density
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#66FFFFFF") }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> downY = e.rawY
            MotionEvent.ACTION_UP -> {
                val dy = downY - e.rawY
                when {
                    dy > 220 * d -> onLongUp()
                    dy > 50 * d -> onUp()
                }
            }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        c.drawRoundRect(w * 0.3f, height * 0.45f, w * 0.7f, height * 0.45f + 4 * d, 2 * d, 2 * d, bar)
    }
}
