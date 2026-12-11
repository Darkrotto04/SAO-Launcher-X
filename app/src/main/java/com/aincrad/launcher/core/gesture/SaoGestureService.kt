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

    /** Bola disembunyikan dari menu SAO; muncul lagi saat SAO Launcher dibuka atau layar dibuka kunci. */
    private var ballHidden = false

    private fun hideBall() {
        ballHidden = true
        ball?.visibility = View.GONE
        android.widget.Toast.makeText(this, com.aincrad.launcher.ui.i18n.tr("Bola melayang disembunyikan. Muncul lagi saat membuka SAO Launcher."), android.widget.Toast.LENGTH_LONG).show()
    }

    private fun unhideBall() {
        if (!ballHidden) return
        ballHidden = false
        if (!locked) ball?.visibility = View.VISIBLE
    }

    /** Aplikasi bank/e-wallet sedang di depan: semua overlay SAO disembunyikan (banyak aplikasi bank menolak jendela melayang). */
    private var bankFront = false

    private fun isBankApp(pkg: String): Boolean {
        if (pkg in BANK_PACKAGES) return true
        val p = pkg.lowercase()
        if (BANK_HINTS.any { p.contains(it) }) return true
        return runCatching {
            val label = packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString().lowercase()
            BANK_HINTS.any { label.contains(it) }
        }.getOrDefault(false)
    }

    private fun setBankFront(b: Boolean) {
        if (bankFront == b) return
        bankFront = b
        if (b) closeMenu()
        val vis = if (b || locked) View.GONE else View.VISIBLE
        edges.forEach { it.visibility = vis }
        bottom?.visibility = vis
        ball?.visibility = if (ballHidden || b || locked) View.GONE else View.VISIBLE
        if (b || locked || !islandWanted) island?.detach() else island?.attach()
    }

    private fun setLocked(l: Boolean) {
        if (locked == l) return
        locked = l
        if (l) closeMenu() else ballHidden = false
        val vis = if (l || bankFront) View.GONE else View.VISIBLE
        edges.forEach { it.visibility = vis }
        bottom?.visibility = vis
        ball?.visibility = if (ballHidden) View.GONE else vis
        if (l || bankFront || !islandWanted) island?.detach() else island?.attach()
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
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            setLocked(isKeyguard())
            val pkg = event.packageName?.toString().orEmpty()
            if (pkg == packageName) unhideBall()
            // Keyboard / system UI tidak mengubah status; aplikasi lain menentukan mode bank
            if (pkg.isNotEmpty() && pkg != "com.android.systemui" && !pkg.contains("inputmethod") && !pkg.contains("keyboard")) setBankFront(pkg != packageName && isBankApp(pkg))
            if (recentsAt > 0 && System.currentTimeMillis() - recentsAt < 1500 && pkg in RECENTS_PACKAGES) recentsAt = 0
        }
    }

    // ------------------------------------------------------------------ multitasking

    private var recentsAt = 0L

    /**
     * Buka Multitasking (Recent Apps). Di HyperOS dengan launcher pihak ketiga, layar Recent
     * kadang tidak muncul; bila dalam 1 detik tidak ada jendela Recent, buka daftar
     * Recent Apps milik SAO Launcher sebagai gantinya.
     */
    private fun openRecents() {
        scope.launch {
            kotlinx.coroutines.delay(220) // tunggu menu melayang tertutup
            recentsAt = System.currentTimeMillis()
            val ok = performGlobalAction(GLOBAL_ACTION_RECENTS)
            kotlinx.coroutines.delay(if (ok) 1000 else 0)
            if (recentsAt != 0L) {
                recentsAt = 0
                runCatching {
                    startActivity(
                        Intent(this@SaoGestureService, MainActivity::class.java)
                            .putExtra(MainActivity.EXTRA_OPEN_RECENT, true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                }
            }
        }
    }
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        removeAll()
        island?.detach(); island = null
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
            val v = BottomView(this, onUp = { openRecents() }, onLongUp = { goHome() })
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
        val (sw0, sh0) = screenSize()
        val p = overlayParams(size, size, Gravity.TOP or Gravity.START).apply {
            x = if (cfg.ballX < 0) sw0 - size - dp(4) else cfg.ballX
            y = cfg.ballY
        }
        snapTarget(p.x, p.y, size).let { (tx, ty) -> p.x = tx; p.y = ty }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { ballAnim?.cancel(); downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false; v.alpha = 1f }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) { p.x = startX + dx.toInt(); p.y = startY + dy.toInt(); runCatching { wm.updateViewLayout(v, p) } }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = cfg.ballAlpha.coerceIn(0.15f, 1f)
                    if (moved) {
                        // Tidak boleh diam di tengah: meluncur ke tepi terdekat (kiri/kanan/atas/bawah)
                        snapBall(animate = true)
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

    private var ballAnim: android.animation.ValueAnimator? = null

    /** Ukuran layar saat ini (ikut rotasi). */
    private fun screenSize(): Pair<Int, Int> =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val b = wm.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = android.util.DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }

    /** Titik tepi terdekat untuk bola di (x, y). */
    private fun snapTarget(x: Int, y: Int, size: Int): Pair<Int, Int> {
        val (sw, sh) = screenSize()
        val m = dp(4)
        val cx = x.coerceIn(m, sw - size - m)
        val cy = y.coerceIn(m, sh - size - m)
        val dl = cx; val dr = sw - size - cx; val dt = cy; val db = sh - size - cy
        return when (minOf(minOf(dl, dr), minOf(dt, db))) {
            dl -> m to cy
            dr -> (sw - size - m) to cy
            dt -> cx to m
            else -> cx to (sh - size - m)
        }
    }

    /** Tempelkan bola ke tepi terdekat dan simpan posisinya. */
    private fun snapBall(animate: Boolean) {
        val v = ball ?: return
        val p = ballParams ?: return
        val (tx, ty) = snapTarget(p.x, p.y, p.width)
        ballAnim?.cancel()
        if (animate && (tx != p.x || ty != p.y)) {
            val sx = p.x; val sy = p.y
            ballAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 220
                interpolator = android.view.animation.DecelerateInterpolator()
                addUpdateListener {
                    val f = it.animatedValue as Float
                    p.x = (sx + (tx - sx) * f).toInt(); p.y = (sy + (ty - sy) * f).toInt()
                    runCatching { wm.updateViewLayout(v, p) }
                }
                start()
            }
        } else {
            p.x = tx; p.y = ty
            runCatching { wm.updateViewLayout(v, p) }
        }
        scope.launch {
            val s = (application as SaoLauncherApp).container.settings
            s.setGestureCfg(cfg.copy(ballX = tx, ballY = ty).also { cfg = it })
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Setelah layar diputar, bola kembali menempel ke tepi.
        handler.postDelayed({ snapBall(animate = false) }, 300)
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

    private var island: SaoDynamicIsland? = null
    private var islandWanted = false
    private var lastArtUri: String? = null
    private var islandArt: android.graphics.Bitmap? = null

    private fun startIsland() {
        scope.launch {
            com.aincrad.launcher.apps.SaoMusic.state.collect { s ->
                islandWanted = cfg.island && s.current != null
                if (!islandWanted) { island?.collapse(); island?.detach(); return@collect }
                if (island == null) {
                    island = SaoDynamicIsland(this@SaoGestureService, wm) { openApp("SaoMusicActivity") }
                }
                if (locked) island?.detach() else island?.attach()
                val t = s.current!!
                val key = t.uri.toString()
                if (key != lastArtUri) {
                    lastArtUri = key
                    islandArt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.aincrad.launcher.apps.loadArt(this@SaoGestureService, t.uri, 200) }
                }
                island?.update(s, islandArt)
            }
        }
    }

    private class MenuItem(val icon: String, val label: String, val act: () -> Unit)

    @SuppressLint("ClickableViewAccessibility")
    private fun openMenu() {
        val others = buildList {
            add(MenuItem("▤", "Multitasking") { openRecents() })
            add(MenuItem("🔔", "Notifikasi") { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) })
            add(MenuItem("⚙", "Setelan cepat") { performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) })
            if (Build.VERSION.SDK_INT >= 28) {
                add(MenuItem("📷", "Screenshot") { scope.launch { kotlinx.coroutines.delay(350); performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) } })
                add(MenuItem("🔒", "Kunci layar") { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) })
            }
            add(MenuItem("POWER", "Menu daya") { performGlobalAction(GLOBAL_ACTION_POWER_DIALOG) })
            // Layar terpisah tidak berfungsi di HyperOS untuk launcher pihak ketiga: diganti sembunyikan bola
            add(MenuItem("◌", "Sembunyikan bola") { hideBall() })
            add(MenuItem("◉", "SAO Kamera") { openApp("SaoCameraActivity") })
            add(MenuItem("🌐", "SAO Browser") { openApp("SaoBrowserActivity") })
            add(MenuItem("♪", "SAO Musik") { openApp("SaoMusicActivity") })
            add(MenuItem("☎", "SAO Telepon") { openApp("SaoDialerActivity") })
        }
        // Home di tengah kotak 3x3 pertama, sisanya mengalir dan bisa di-scroll.
        val items = others.toMutableList().apply { add(minOf(4, size), MenuItem("HOME", "Home") { goHome() }) }

        val accent = Color.parseColor("#4FC3F7")
        // Transparansi sama dengan menu utama (disimpan oleh launcher di SharedPreferences "sao_ui")
        val op = getSharedPreferences("sao_ui", MODE_PRIVATE).getFloat("menu_opacity", 0.62f).coerceIn(0.3f, 1f)
        fun a(base: Int) = (base * op).toInt().coerceIn(0, 255)
        val cols = 3
        val w = dp(300)
        val gap = dp(8)
        val pad = dp(12)
        val tile = (w - pad * 2 - gap * (cols - 1)) / cols

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(10), pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.argb(a(0xF0), 0x0B, 0x14, 0x24))
                setStroke(dp(2), accent)
            }
        }
        root.addView(TextView(this).apply {
            text = "SAO MENU"; setTextColor(Color.WHITE); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.25f; setPadding(dp(2), dp(2), 0, dp(6))
        })
        root.addView(View(this).apply {
            setBackgroundColor(accent)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)).apply { bottomMargin = dp(10) }
        })
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        items.chunked(cols).forEachIndexed { r, row ->
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, tile).apply { if (r > 0) topMargin = gap }
            }
            row.forEachIndexed { i, it ->
                val home = it.label == "Home"
                line.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(4).toFloat()
                        setColor(if (home) accent else Color.argb(a(0xE6), 0x14, 0x1C, 0x2A))
                        setStroke(dp(1), if (home) accent else Color.argb(150, 79, 195, 247))
                    }
                    layoutParams = LinearLayout.LayoutParams(tile, tile).apply { if (i > 0) leftMargin = gap }
                    if (it.icon == "POWER") {
                        addView(PowerIconView(this@SaoGestureService).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                        })
                    } else if (it.icon == "HOME") {
                        addView(HomeIconView(this@SaoGestureService).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                        })
                    } else addView(TextView(this@SaoGestureService).apply {
                        text = it.icon; textSize = 24f; gravity = Gravity.CENTER
                        setTextColor(if (home) Color.parseColor("#0B1424") else Color.WHITE)
                    })
                    addView(TextView(this@SaoGestureService).apply {
                        text = com.aincrad.launcher.ui.i18n.tr(it.label).uppercase(); textSize = 10f; gravity = Gravity.CENTER
                        typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f; maxLines = 2
                        setTextColor(if (home) Color.parseColor("#0B1424") else Color.WHITE)
                        setPadding(0, dp(4), 0, 0)
                    })
                    setOnClickListener { _ -> closeMenu(); it.act() }
                })
            }
            repeat(cols - row.size) { k ->
                line.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(tile, tile).apply { leftMargin = gap } })
            }
            grid.addView(line)
        }
        val scroll = ScrollView(this).apply {
            addView(grid)
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(scroll)

        val sw = resources.displayMetrics.widthPixels
        val sh = resources.displayMetrics.heightPixels
        val bp = ballParams
        val rows = (items.size + cols - 1) / cols
        val full = dp(60) + rows * tile + (rows - 1) * gap + pad
        val h = minOf(full, (sh * 0.62f).toInt())
        val p = overlayParams(w, h, Gravity.TOP or Gravity.START).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            val bs = dp(cfg.ballSize)
            x = if (bp == null) (sw - w) / 2 else if (bp.x + bs / 2 > sw / 2) (bp.x - w - dp(6)).coerceAtLeast(0) else (bp.x + bs + dp(6)).coerceAtMost(sw - w)
            y = ((bp?.y ?: (sh / 3)) - h / 3).coerceIn(dp(24), (sh - h - dp(24)).coerceAtLeast(dp(24)))
        }
        root.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) { closeMenu(); true } else false }
        runCatching { wm.addView(root, p) }.onSuccess { menu = root }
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

/** Ikon power standar: lingkaran terbuka di atas + garis vertikal di tengah. */
private class PowerIconView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#FF5252")
    }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        paint.strokeWidth = s * 0.11f
        val cx = width / 2f
        val cy = height / 2f
        val r = s * 0.36f
        c.drawArc(cx - r, cy - r + s * 0.04f, cx + r, cy + r + s * 0.04f, -55f, 290f, false, paint)
        c.drawLine(cx, cy - r - s * 0.04f, cx, cy + s * 0.02f, paint)
    }
}

/** Ikon rumah terisi (seperti tombol Home di layar utama), tanpa lingkaran. */
private class HomeIconView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1424"); style = Paint.Style.FILL }
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        val ox = (width - s) / 2f
        val oy = (height - s) / 2f
        fun x(v: Float) = ox + v * s / 24f
        fun y(v: Float) = oy + v * s / 24f
        // Bentuk Material "home": atap segitiga + badan dengan pintu.
        path.reset()
        path.moveTo(x(10f), y(20f))
        path.lineTo(x(10f), y(14f))
        path.lineTo(x(14f), y(14f))
        path.lineTo(x(14f), y(20f))
        path.lineTo(x(19f), y(20f))
        path.lineTo(x(19f), y(12f))
        path.lineTo(x(22f), y(12f))
        path.lineTo(x(12f), y(3f))
        path.lineTo(x(2f), y(12f))
        path.lineTo(x(5f), y(12f))
        path.lineTo(x(5f), y(20f))
        path.close()
        c.drawPath(path, paint)
    }
}

/** Paket yang menampilkan layar Recent Apps di berbagai HP. */
/** Aplikasi bank / e-wallet Indonesia: overlay SAO disembunyikan saat aplikasi ini di depan. */
private val BANK_PACKAGES = setOf(
    "id.co.bankbkemobile.digitalbank", // SeaBank
    "src.com.bni", "id.bni.wondr", "com.bca", "com.bca.mybca.omni", "com.bcadigital.blu", "id.bmri.livin", "id.co.bri.brimo",
    "com.jago.digitalBanking", "com.btpn.dc", "id.co.cimbniaga.mobile.android", "com.ocbcnisp.onemobileapp", "com.bsm.activity2",
    "net.myinfosys.PermataMobileX", "id.dana", "ovo.id", "com.gojek.gopay", "com.alloapp.yump", "com.bnc.finance",
    "id.co.btn.mobilebanking.android", "com.danamon.dbank", "com.maybank2u.life",
)
private val BANK_HINTS = listOf("bank", "brimo", "livin", "wondr", "jenius", "m-banking", "mbanking")

private val RECENTS_PACKAGES = setOf(
    "com.miui.home", "com.mi.android.globallauncher", "com.android.systemui",
    "com.android.launcher3", "com.google.android.apps.nexuslauncher", "com.sec.android.app.launcher",
)
