package com.aincrad.launcher.core.system

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Semua aksi sistem Android yang dipanggil dari menu (Skills, Party, System).
 * Setiap fungsi mengembalikan true bila aksi berhasil dijalankan.
 */
class SystemActions(context: Context) {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val wifiManager: WifiManager? = appContext.getSystemService(WifiManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? =
        appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val cameraManager: CameraManager? = appContext.getSystemService(CameraManager::class.java)

    private val torchCameraId: String? = runCatching {
        val manager = cameraManager ?: return@runCatching null
        manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    val hasFlash: Boolean get() = torchCameraId != null

    init {
        val id = torchCameraId
        val manager = cameraManager
        if (id != null && manager != null) {
            runCatching {
                manager.registerTorchCallback(
                    object : CameraManager.TorchCallback() {
                        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                            if (cameraId == id) _torchOn.value = enabled
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
            }
        }
    }

    // ---------------- Skills: toggle ----------------

    fun isWifiEnabled(): Boolean = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)

    /** Android 10+ melarang toggle langsung: buka panel Wi-Fi sistem. */
    fun toggleWifi(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return start(Intent(Settings.Panel.ACTION_WIFI))
        }
        val manager = wifiManager ?: return false
        return runCatching {
            @Suppress("DEPRECATION")
            manager.isWifiEnabled = !manager.isWifiEnabled
        }.isSuccess
    }

    fun isBluetoothEnabled(): Boolean = runCatching { bluetoothAdapter?.isEnabled == true }.getOrDefault(false)

    /** Android 12+ butuh izin runtime & Android 13+ melarang enable(): buka pengaturan Bluetooth. */
    @SuppressLint("MissingPermission")
    fun toggleBluetooth(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
        return runCatching {
            @Suppress("DEPRECATION")
            if (adapter.isEnabled) adapter.disable() else adapter.enable()
        }.getOrDefault(false)
    }

    fun toggleTorch(): Boolean {
        val id = torchCameraId ?: return false
        val manager = cameraManager ?: return false
        return runCatching { manager.setTorchMode(id, !_torchOn.value) }.isSuccess
    }

    // ---------------- Skills: aksi ----------------

    fun openCamera(): Boolean = start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

    fun openCalculator(): Boolean =
        start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)) ||
            openFirstInstalled(CALCULATOR_PACKAGES)

    fun openMusic(): Boolean =
        start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)) ||
            openFirstInstalled(MUSIC_PACKAGES)

    // ---------------- Party ----------------

    fun dial(phone: String): Boolean = start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))

    fun sendSms(phone: String): Boolean = start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")))

    /** wa.me butuh nomor format internasional (mis. 62812...). */
    fun openWhatsAppChat(phone: String): Boolean {
        val digits = phone.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        return start(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
    }

    fun openWhatsApp(): Boolean = openFirstInstalled(listOf("com.whatsapp", "com.whatsapp.w4b"))

    fun openTelegram(): Boolean = openFirstInstalled(listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"))

    fun openMessages(): Boolean =
        start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))

    // ---------------- System ----------------

    fun openWallpaperPicker(): Boolean =
        start(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Pilih Wallpaper"))

    fun openAndroidSettings(): Boolean = start(Intent(Settings.ACTION_SETTINGS))

    fun openUsageAccessSettings(): Boolean = start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

    fun openBatterySettings(): Boolean =
        start(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) || start(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))

    fun openAppInfo(packageName: String): Boolean =
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    fun uninstall(packageName: String): Boolean =
        start(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))

    /** Memakai API tersembunyi StatusBarManager; bisa gagal di sebagian ROM. */
    @SuppressLint("WrongConstant")
    fun expandNotifications(): Boolean = runCatching {
        val service = appContext.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager")
            .getMethod("expandNotificationsPanel")
            .invoke(service)
    }.isSuccess

    /**
     * Exit to Default Launcher: lepas status default lalu buka pilihan aplikasi Home.
     */
    fun exitToDefaultLauncher(): Boolean {
        runCatching {
            @Suppress("DEPRECATION")
            pm.clearPackagePreferredActivities(appContext.packageName)
        }
        return start(Intent(Settings.ACTION_HOME_SETTINGS)) ||
            start(
                Intent.createChooser(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    "Pilih Launcher",
                ),
            )
    }

    // ---------------- Helper ----------------

    private fun openFirstInstalled(packages: List<String>): Boolean {
        for (pkg in packages) {
            val intent = pm.getLaunchIntentForPackage(pkg) ?: continue
            if (start(intent)) return true
        }
        return false
    }

    private fun start(intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private companion object {
        val CALCULATOR_PACKAGES = listOf(
            "com.google.android.calculator",
            "com.sec.android.app.popupcalculator",
            "com.miui.calculator",
            "com.android.calculator2",
            "com.oneplus.calculator",
            "com.coloros.calculator",
            "com.vivo.calculator",
        )
        val MUSIC_PACKAGES = listOf(
            "com.google.android.apps.youtube.music",
            "com.spotify.music",
            "com.sec.android.app.music",
            "com.miui.player",
            "com.apple.android.music",
        )
    }
}
