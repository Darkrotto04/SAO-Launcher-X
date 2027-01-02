package com.aincrad.launcher

import android.app.Application
import com.aincrad.launcher.core.audio.SoundManager
import com.aincrad.launcher.core.system.SystemActions
import com.aincrad.launcher.data.repository.AppRepository
import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.data.repository.ContactsRepository
import com.aincrad.launcher.data.repository.DeviceStatusRepository
import com.aincrad.launcher.data.settings.LauncherSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class SaoLauncherApp : Application() {

    lateinit var container: AppContainer
        private set

    /** Repositori sudah siap dipakai (lihat World3dProvider). */
    val ready: Boolean get() = ::container.isInitialized

    override fun onCreate() {
        super.onCreate()
        // Simpan error fatal agar bisa ditampilkan saat launcher dibuka lagi.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { java.io.File(filesDir, "last_crash.txt").writeText(error.stackTraceToString().take(6000)) }
            previous?.uncaughtException(thread, error)
        }
        com.aincrad.launcher.ui.i18n.L.init(this)
        // Proses dunia 3D (Godot) tidak butuh repositori launcher: jangan buka DataStore dua kali.
        if (isWorld3dProcess()) return
        container = AppContainer(this)
        initGmGate()
    }

    /**
     * Nama GM hanya berlaku di HP yang sudah punya karakter itu sebelum versi 1.0.195 (HP pemilik).
     * Pemasangan baru selalu mulai sebagai pemain biasa.
     */
    private fun initGmGate() {
        val sp = getSharedPreferences("sao_gm", MODE_PRIVATE)
        if (!sp.contains("owner")) {
            val fresh = runCatching { packageManager.getPackageInfo(packageName, 0).let { it.firstInstallTime == it.lastUpdateTime } }.getOrDefault(true)
            val owner = !fresh && runCatching {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    container.characterRepository.slotSummaries().any { it != null && it.name.trim().equals(com.aincrad.launcher.domain.model.CharacterState.GM_NAME, ignoreCase = true) }
                }
            }.getOrDefault(false)
            sp.edit().putBoolean("owner", owner).apply()
        }
        com.aincrad.launcher.domain.model.GmGate.owner = sp.getBoolean("owner", false)
    }

    private fun isWorld3dProcess(): Boolean {
        val name = if (android.os.Build.VERSION.SDK_INT >= 28) {
            getProcessName()
        } else {
            runCatching { java.io.File("/proc/self/cmdline").readText().trim('\u0000', ' ') }.getOrDefault("")
        }
        return name.endsWith(":world3d") || name.endsWith(":bake3d")
    }
}

/** Dependency injection manual: satu instance tiap dependency selama proses hidup. */
class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val soundManager = SoundManager(app)
    val appRepository = AppRepository(app, appScope)
    val deviceStatusRepository = DeviceStatusRepository(app)
    val contactsRepository = ContactsRepository(app)
    val settings = LauncherSettings(app)
    val systemActions = SystemActions(app)
    val characterRepository = CharacterRepository(app)
}
