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
    private val session: String,
) : GodotPlugin(godot) {

    override fun getPluginName() = "SaoBridge"

    @UsedByGodot
    fun getSession(): String = session

    @UsedByGodot
    fun reportKill(json: String) {
        World3dLink.appendKill(host.applicationContext, json)
    }

    @UsedByGodot
    fun exitWorld(json: String) {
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
