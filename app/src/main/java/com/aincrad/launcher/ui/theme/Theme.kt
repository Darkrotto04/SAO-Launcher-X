package com.aincrad.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalSaoColors = staticCompositionLocalOf { AincradClassicColors }

@Composable
fun SaoTheme(
    themeId: SaoThemeId = SaoThemeId.AINCRAD_CLASSIC,
    /** Pengali transparansi latar panel/menu (pengaturan "Transparansi menu"). */
    panelAlpha: Float = 1f,
    content: @Composable () -> Unit,
) {
    val base = saoColorSchemeOf(themeId)
    val sao = if (panelAlpha >= 0.999f) base else base.copy(
        panelBackground = base.panelBackground.copy(alpha = base.panelBackground.alpha * panelAlpha),
        panelBackgroundAlt = base.panelBackgroundAlt.copy(alpha = base.panelBackgroundAlt.alpha * panelAlpha),
    )
    val material = if (sao.isDark) {
        darkColorScheme(
            primary = sao.accent,
            onPrimary = sao.textOnAccent,
            secondary = sao.buttonActiveGlow,
            surface = sao.panelBackground,
            onSurface = sao.textPrimary,
            background = Color.Transparent,
            onBackground = sao.textPrimary,
            error = SaoPalette.CancelRed,
        )
    } else {
        lightColorScheme(
            primary = sao.accent,
            onPrimary = sao.textOnAccent,
            secondary = sao.buttonActiveGlow,
            surface = sao.panelBackground,
            onSurface = sao.textPrimary,
            background = Color.Transparent,
            onBackground = sao.textPrimary,
            error = SaoPalette.CancelRed,
        )
    }
    CompositionLocalProvider(LocalSaoColors provides sao) {
        MaterialTheme(
            colorScheme = material,
            typography = SaoMaterialTypography,
            content = content,
        )
    }
}

object SaoTheme {
    val colors: SaoColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalSaoColors.current
}
