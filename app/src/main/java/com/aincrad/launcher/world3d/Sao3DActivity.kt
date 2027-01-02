package com.aincrad.launcher.world3d

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.aincrad.launcher.R
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotFragment
import org.godotengine.godot.GodotHost
import org.godotengine.godot.plugin.GodotPlugin

/**
 * Wadah dunia 3D (Godot 4) di dalam SAO Launcher X. Berjalan di proses terpisah ":world3d"
 * dengan task sendiri, jadi mesin Godot tidak berbagi memori dengan launcher dan dibebaskan
 * seluruhnya saat pemain keluar (proses diakhiri).
 */
open class Sao3DActivity : FragmentActivity(), GodotHost {

    private var godotFragment: GodotFragment? = null
    private var bridge: SaoBridgePlugin? = null
    private var session: String = "{}"
    private var leaving = false

    /** Dunia 3D dikunci landscape; aktivitas potret mengikuti layar di bawahnya. */
    protected open val lockLandscape = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = intent?.getStringExtra(World3dLink.EXTRA_SESSION) ?: "{}"
        // dibuka lagi dari daftar aplikasi terkini setelah prosesnya diakhiri sistem: lanjut di titik terakhir
        if (lockLandscape && savedInstanceState != null) {
            val own = runCatching { org.json.JSONObject(session) }.getOrDefault(org.json.JSONObject())
            val spot = World3dLink.live(this)
            if (spot == null || spot.optInt("slot", -1) != own.optInt("slot", 0)) {
                // dunia itu sudah ditutup (misalnya karakter lain dipilih): masuk lagi lewat launcher
                startActivity(android.content.Intent(this, com.aincrad.launcher.MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                finishAndRemoveTask()
                return
            }
            session = own.put("area", spot.optString("area")).put("resume", spot).toString()
        }
        if (!com.aincrad.launcher.update.WorldPack.ready(this)) {
            // dibuka dari daftar aplikasi terkini setelah pembaruan: datanya diunduh dulu lewat launcher
            startActivity(android.content.Intent(this, com.aincrad.launcher.MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            finishAndRemoveTask()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val container = FrameLayout(this).apply { id = R.id.godot_container }
        setContentView(container)
        if (lockLandscape) showLoading()
        val current = supportFragmentManager.findFragmentById(R.id.godot_container)
        if (current is GodotFragment) {
            godotFragment = current
        } else {
            val f = GodotFragment()
            godotFragment = f
            supportFragmentManager.beginTransaction()
                .replace(R.id.godot_container, f)
                .commitNowAllowingStateLoss()
        }
    }

    private var loading: View? = null

    /** Mesin 3D perlu beberapa detik sebelum bisa menggambar: jangan biarkan layarnya hitam kosong. */
    private fun showLoading() {
        val box = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setBackgroundColor(android.graphics.Color.rgb(5, 8, 18))
            addView(android.widget.ProgressBar(context))
            addView(android.widget.TextView(context).apply {
                text = com.aincrad.launcher.ui.i18n.tr("Memuat dunia 3D… Pertama kali bisa lebih lama.")
                setTextColor(android.graphics.Color.rgb(231, 204, 150))
                textSize = 16f
                gravity = android.view.Gravity.CENTER
                setPadding(0, 32, 0, 0)
            })
        }
        addContentView(box, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        loading = box
    }

    override fun onGodotMainLoopStarted() {
        runOnUiThread { loading?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }; loading = null }
    }

    override fun onResume() {
        super.onResume()
        // dunia 3D selalu landscape (juga setelah kembali dari layanan NPC 2D)
        if (lockLandscape) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(World3dLink.EXTRA_SESSION)?.let { s ->
            session = s
            bridge?.updateSession(s)
        }
    }

    private fun bridgeFor(godot: Godot): SaoBridgePlugin =
        bridge ?: SaoBridgePlugin(godot, this, session).also { bridge = it }

    /** Isi dunia tidak ada di APK: mesin dijalankan dari paket yang sudah diunduh. */
    override fun getCommandLine(): List<String> {
        val gl = World3dLink.bootStart(this, count = lockLandscape && !session.contains("\"preview\":true"))
        return (if (gl) listOf("--rendering-driver", "opengl3", "--rendering-method", "gl_compatibility") else emptyList()) +
            com.aincrad.launcher.update.WorldPack.commandLine(this)
    }

    override fun getActivity() = this

    override fun getGodot(): Godot? = godotFragment?.godot

    override fun getHostPlugins(godot: Godot): Set<GodotPlugin> = setOf(bridgeFor(godot))

    override fun onGodotForceQuit(instance: Godot) {
        runOnUiThread { leave() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }

    /** Tutup dunia 3D dan akhiri prosesnya agar memori GPU/native kembali ke sistem. */
    fun leave() {
        if (leaving) return
        leaving = true
        finishAndRemoveTask()
        Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 600)
    }
}
