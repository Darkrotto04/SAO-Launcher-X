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
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            SaoTheme(themeId = state.themeId) {
                SaoHomeScreen(state = state, viewModel = viewModel)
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
