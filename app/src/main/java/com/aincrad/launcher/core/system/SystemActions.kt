package com.aincrad.launcher.core.system

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Semua aksi sistem Android yang dipanggil dari menu (Skills, Party, System).
 * Setiap fungsi mengembalikan true bila aksi berhasil dijalankan.
 */
data class HomeApp(val packageName: String, val activityName: String, val label: String)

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

    // ---------------- Navigasi gesture global (Xiaomi/HyperOS) ----------------

    /** Izin diberikan pengguna lewat: pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS */
    fun canWriteSecureSettings(): Boolean =
        appContext.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Layanan Aksesibilitas SAO Gesture aktif? */
    fun isGestureServiceOn(): Boolean = runCatching {
        val on = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        on.contains(appContext.packageName + "/") && on.contains("SaoGestureService")
    }.getOrDefault(false)

    /** Layanan gesture pernah menyala di HP ini (pemakai lama dianggap pernah). */
    fun gestureSeen(): Boolean {
        val sp = appContext.getSharedPreferences("sao_gesture_seen", Context.MODE_PRIVATE)
        if (isGestureServiceOn()) sp.edit().putBoolean("seen", true).apply()
        else if (!sp.contains("seen")) {
            val old = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).let { it.firstInstallTime != it.lastUpdateTime } }.getOrDefault(false)
            sp.edit().putBoolean("seen", old).apply()
        }
        return sp.getBoolean("seen", false)
    }

    fun openAccessibilitySettings(): Boolean = runCatching {
        appContext.startActivity(android.content.Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun isGlobalGestureNav(): Boolean = runCatching {
        Settings.Global.getInt(appContext.contentResolver, "force_fsg_nav_bar", 0) == 1
    }.getOrDefault(false)

    /** Tombol navigasi bawah diganti gesture layar penuh di semua aplikasi, garis gesture ikut disembunyikan. */
    fun setGlobalGestureNav(on: Boolean): Boolean = runCatching {
        val cr = appContext.contentResolver
        Settings.Global.putInt(cr, "force_fsg_nav_bar", if (on) 1 else 0)
        runCatching { Settings.Global.putInt(cr, "hide_gesture_line", if (on) 1 else 0) }
        true
    }.getOrDefault(false)

    fun copyText(label: String, text: String): Boolean = runCatching {
        val cm = appContext.getSystemService(android.content.ClipboardManager::class.java)
        cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)

    fun openSaoApp(activity: String): Boolean =
        start(Intent().setClassName(appContext.packageName, "com.aincrad.launcher.apps.$activity"))

    /** Laporan crash terakhir (sekali baca lalu dihapus). */
    fun consumeCrashLog(): String? = runCatching {
        val f = java.io.File(appContext.filesDir, "last_crash.txt")
        if (!f.exists()) null else f.readText().also { f.copyTo(java.io.File(appContext.filesDir, "report_crash.txt"), overwrite = true); f.delete() }
    }.getOrNull()

    fun openDefaultApps(): Boolean = start(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))

    fun openDeveloperOptions(): Boolean = start(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))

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

    /** Pilihan aplikasi musik; SAO Music selalu ada di daftar paling atas. */
    fun openMusic(): Boolean {
        val target = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
        val sao = Intent(appContext, com.aincrad.launcher.apps.SaoMusicActivity::class.java)
        val chooser = Intent.createChooser(target, com.aincrad.launcher.ui.i18n.tr("Pilih aplikasi musik"))
            .putExtra(
                Intent.EXTRA_INITIAL_INTENTS,
                // LabeledIntent agar ikon khusus SAO Music dipakai, bukan ikon launcher.
                arrayOf(android.content.pm.LabeledIntent(sao, appContext.packageName, "SAO Music", com.aincrad.launcher.R.mipmap.ic_app_music)),
            )
        return start(chooser) || start(sao) || openFirstInstalled(MUSIC_PACKAGES)
    }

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

    // ---------------- Launcher default ----------------

    /** Launcher lain yang terpasang (selain SAO Launcher X). */
    fun otherLaunchers(): List<HomeApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
        return resolved
            .filter { it.activityInfo.packageName != appContext.packageName }
            // Activity "fallback home" milik sistem (Settings) bukan launcher sungguhan.
            .filterNot { it.activityInfo.packageName == "com.android.settings" }
            .map {
                HomeApp(
                    packageName = it.activityInfo.packageName,
                    activityName = it.activityInfo.name,
                    label = it.loadLabel(pm)?.toString() ?: it.activityInfo.packageName,
                )
            }
            .distinctBy { it.packageName }
    }

    /** Buka launcher lain sekali (tanpa mengubah default). */
    fun openLauncher(app: HomeApp): Boolean = start(
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setComponent(ComponentName(app.packageName, app.activityName)),
    )

    /**
     * Exit to Default Launcher: buka halaman pengaturan "Aplikasi Home/Launcher default".
     * Tiap merek HP memakai halaman berbeda, jadi dicoba berurutan.
     */
    fun openDefaultLauncherSettings(): Boolean {
        runCatching {
            @Suppress("DEPRECATION")
            pm.clearPackagePreferredActivities(appContext.packageName)
        }
        return start(Intent(Settings.ACTION_HOME_SETTINGS)) ||
            start(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) ||
            start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${appContext.packageName}")))
    }

    // ---------------- Kontak ----------------

    fun openContactsApp(): Boolean =
        start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)) ||
            start(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))

    fun addNewContact(): Boolean =
        start(Intent(Intent.ACTION_INSERT).setType(ContactsContract.Contacts.CONTENT_TYPE))

    fun openContact(contactId: Long): Boolean = start(
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)),
    )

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

    /** Data dunia 3D sudah diunduh lengkap (lihat WorldPack)? */
    fun worldReady(): Boolean = com.aincrad.launcher.update.WorldPack.ready(appContext)

    /** Dunia 3D yang sudah pernah diunduh diperbarui sendiri lewat Wi-Fi setelah aplikasi diperbarui. */
    fun refreshWorldPack() {
        val w = com.aincrad.launcher.update.WorldPack
        if (!w.ready(appContext) && w.known(appContext) && !w.metered(appContext)) w.start(appContext)
    }

    /** Buka dunia 3D (Godot) dengan sesi karakter. */
    fun launch3D(session: org.json.JSONObject) = runCatching {
        check(worldReady())
        com.aincrad.launcher.world3d.World3dLink.launch(appContext, session)
    }.isSuccess

    /** Dunia 3D mati sebelum sempat tampil? */
    fun died3D(): Boolean = com.aincrad.launcher.world3d.World3dLink.bootFailed(appContext)

    /** Dunia 3D belum ditutup (hanya diminimalkan)? */
    fun live3D(): org.json.JSONObject? = com.aincrad.launcher.world3d.World3dLink.live(appContext)
    fun takeLive3D(): org.json.JSONObject? = com.aincrad.launcher.world3d.World3dLink.takeLive(appContext)

    /** Tutup dunia 3D yang masih hidup di latar (ganti karakter). */
    fun stop3D() { runCatching { com.aincrad.launcher.world3d.World3dLink.stop(appContext) } }

    /** Potret ulang model 3D akun di atas launcher. */
    fun bake3D(session: org.json.JSONObject) = runCatching {
        check(worldReady())
        com.aincrad.launcher.world3d.World3dLink.launchBake(appContext, session)
    }.isSuccess

    /** Folder potret 3D per slot karakter (dibuat dunia 3D, dibaca layar akun). */
    fun char3dDir(name: String): java.io.File = java.io.File(appContext.filesDir, "char3d/$name")

    /** Terapkan laporan dunia 3D yang belum diproses ke karakter aktif. */
    suspend fun drain3D(repo: com.aincrad.launcher.data.repository.CharacterRepository) =
        com.aincrad.launcher.world3d.World3dSync.drain(appContext, repo)

    /** Tujuan keluar dari dunia 3D (null = belum keluar). */
    fun consume3DExit() = com.aincrad.launcher.world3d.World3dLink.consumeExit(appContext)
}
