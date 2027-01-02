package com.aincrad.launcher.world3d

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot

/**
 * Plugin Godot "SaoBridge": dipanggil dari GDScript lewat Engine.get_singleton("SaoBridge").
 * Semua data lewat String JSON agar sederhana dan aman antar thread.
 */
class SaoBridgePlugin(
    godot: Godot,
    private val host: Sao3DActivity,
    initialSession: String,
) : GodotPlugin(godot) {

    @Volatile private var session: String = initialSession

    override fun getPluginName() = "SaoBridge"

    /** Sesi baru dari launcher (kembali dari layanan NPC). Godot membacanya lagi saat aktif. */
    fun updateSession(s: String) {
        session = s
    }

    @UsedByGodot
    fun getSession(): String = session

    /** Slot karakter yang dimainkan di proses ini (tetap sampai dunia ditutup). */
    private val slot: Int = runCatching { org.json.JSONObject(initialSession).optInt("slot", 0) }.getOrDefault(0)

    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile private var reply: String = ""

    /** Minta layanan NPC ke proses utama; hasilnya diambil lewat [serviceReply] agar gambar tidak tersendat. */
    @UsedByGodot
    fun service(json: String) {
        reply = ""
        worker.execute {
            reply = runCatching {
                val uri = android.net.Uri.parse("content://com.aincrad.saolauncherx.world3d")
                val b = host.applicationContext.contentResolver.call(uri, "npc", json, null)
                val f = World3dLink.sessionFile(host.applicationContext)
                // layanan gagal = berkasnya masih milik panggilan (atau karakter) sebelumnya
                val text = b?.getString("reply")
                if (f.exists() && text != null && !org.json.JSONObject(text).has("error")) session = f.readText()
                text
            }.getOrNull() ?: "{\"error\":\"launcher\"}"
        }
    }

    /** Balasan layanan terakhir ("" = masih diproses); hanya diberikan sekali. */
    @UsedByGodot
    fun serviceReply(): String {
        val r = reply
        if (r.isNotEmpty()) reply = ""
        return r
    }

    @UsedByGodot
    fun reportKill(json: String) {
        World3dLink.appendKill(host.applicationContext, slot, json)
    }

    /** Catat titik terakhir pemain (lihat [World3dLink.writeLive]). */
    @UsedByGodot
    fun saveSpot(json: String) {
        if (!left) {
            World3dLink.writeLive(host.applicationContext, json)
            World3dLink.bootOk(host.applicationContext)
        }
    }

    @Volatile private var left = false

    @UsedByGodot
    fun exitWorld(json: String) {
        World3dLink.bootOk(host.applicationContext)
        left = true
        World3dLink.clearLive(host.applicationContext)
        World3dLink.writeExit(host.applicationContext, json)
        host.runOnUiThread { host.leave() }
    }

    @UsedByGodot
    fun vibrate(ms: Int) {
        runCatching {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (host.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                host.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            v.vibrate(VibrationEffect.createOneShot(ms.coerceIn(5, 200).toLong(), 80))
        }
    }
}
