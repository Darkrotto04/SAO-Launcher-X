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

    override fun onCreate() {
        super.onCreate()
        // Simpan error fatal agar bisa ditampilkan saat launcher dibuka lagi.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { java.io.File(filesDir, "last_crash.txt").writeText(error.stackTraceToString().take(6000)) }
            previous?.uncaughtException(thread, error)
        }
        com.aincrad.launcher.ui.i18n.L.init(this)
        container = AppContainer(this)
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
