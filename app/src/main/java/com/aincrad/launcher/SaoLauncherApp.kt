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
