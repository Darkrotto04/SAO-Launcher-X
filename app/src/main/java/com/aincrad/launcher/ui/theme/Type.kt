package com.aincrad.launcher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.R

/**
 * Rajdhani: font geometris yang paling dekat dengan tipografi HUD SAO.
 * File .ttf ada di res/font/ (jalankan tools/fetch_fonts.py).
 */
val Rajdhani = FontFamily(
    Font(R.font.rajdhani_light, FontWeight.Light),
    Font(R.font.rajdhani_regular, FontWeight.Normal),
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold),
)

private val HudTextShadow = Shadow(color = SaoPalette.HudShadow, offset = Offset(0f, 1.5f), blurRadius = 4f)

/** Gaya teks khusus komponen SAO. Warna diberikan oleh komponen dari [SaoColorScheme]. */
object SaoTypography {
    val hudName = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.2.sp)
    val hudValue = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.8.sp, shadow = HudTextShadow)
    val hudLabel = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp, shadow = HudTextShadow)
    val hudClock = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = 2.sp, shadow = HudTextShadow)
    val hudClockSeconds = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Medium, fontSize = 16.sp, letterSpacing = 1.sp, shadow = HudTextShadow)
    val hudDate = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 2.sp, shadow = HudTextShadow)

    val panelTitle = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 2.5.sp)
    val sectionLabel = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp)
    val itemTitle = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.5.sp)
    val itemCaption = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.5.sp)
    val chip = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.2.sp)
    val field = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.5.sp)

    val dialogTitle = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 3.sp)
    val dialogBody = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Medium, fontSize = 16.sp, letterSpacing = 0.4.sp, lineHeight = 22.sp)
}

/** Typography Material 3 berbasis Rajdhani untuk komponen M3 bawaan. */
val SaoMaterialTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Rajdhani),
        displayMedium = base.displayMedium.copy(fontFamily = Rajdhani),
        displaySmall = base.displaySmall.copy(fontFamily = Rajdhani),
        headlineLarge = base.headlineLarge.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(fontFamily = Rajdhani),
        bodyMedium = base.bodyMedium.copy(fontFamily = Rajdhani),
        bodySmall = base.bodySmall.copy(fontFamily = Rajdhani),
        labelLarge = base.labelLarge.copy(fontFamily = Rajdhani, fontWeight = FontWeight.Bold),
        labelMedium = base.labelMedium.copy(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold),
        labelSmall = base.labelSmall.copy(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold),
    )
}
