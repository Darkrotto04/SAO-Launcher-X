package com.aincrad.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.aincrad.launcher.ui.home.LauncherViewModel
import com.aincrad.launcher.ui.home.SaoHomeScreen
import com.aincrad.launcher.ui.theme.SaoTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels { LauncherViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleExtras(intent)
        // Hemat baterai: batasi layar launcher ke 60 Hz (cukup halus, jauh lebih dingin dari 120 Hz)
        window.attributes = window.attributes.also { it.preferredRefreshRate = 60f }
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            // Hemat baterai: saat launcher tidak terlihat (app lain di depan), lepas seluruh UI agar
            // semua animasi tak berujung & loop per-frame (game, HUD, avatar) berhenti total.
            // State yang disimpan dengan rememberSaveable dipulihkan saat kembali.
            val life by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            val visible = life.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            // Pengaturan Grafik & Performa: kualitas render + batas refresh rate layar
            val gq = state.organizer.gfxQuality
            val fps = state.organizer.fpsCap
            androidx.compose.runtime.SideEffect { com.aincrad.launcher.ui.components.Gfx.quality = gq }
            androidx.compose.runtime.LaunchedEffect(fps) {
                com.aincrad.launcher.ui.components.Gfx.fps = fps
                window.attributes = window.attributes.also { it.preferredRefreshRate = fps.toFloat() }
            }
            SaoTheme(themeId = state.themeId, panelAlpha = state.organizer.menuOpacity) {
                if (visible) holder.SaveableStateProvider("home") {
                    SaoHomeScreen(state = state, viewModel = viewModel)
                }
            }
        }
    }

    /** Tombol Home ditekan saat launcher sudah tampil: tutup menu. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
        handleExtras(intent)
    }

    private fun handleExtras(intent: Intent?) {
        intent?.getStringExtra(com.aincrad.launcher.world3d.World3dLink.EXTRA_SERVICE)?.let { js ->
            intent.removeExtra(com.aincrad.launcher.world3d.World3dLink.EXTRA_SERVICE)
            runCatching { org.json.JSONObject(js) }.getOrNull()?.let { o ->
                viewModel.openService3d(o.optString("city"), o.optString("role"))
            }
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_RECENT, false) == true) {
            intent.removeExtra(EXTRA_OPEN_RECENT)
            viewModel.openRecentApps()
        }
    }

    companion object {
        /** Dari bola melayang: buka daftar Recent Apps SAO bila Recent sistem tidak muncul. */
        const val EXTRA_OPEN_RECENT = "sao_open_recent"
    }

    override fun onResume() {
        super.onResume()
        (application as SaoLauncherApp).container.soundManager.resumeAll()
        viewModel.onResume()
    }

    override fun onStop() {
        (application as SaoLauncherApp).container.soundManager.pauseAll()
        super.onStop()
    }
}
