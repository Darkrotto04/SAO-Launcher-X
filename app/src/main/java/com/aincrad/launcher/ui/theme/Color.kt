package com.aincrad.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Warna tetap yang sama di semua tema (status HP & tombol dialog). */
object SaoPalette {
    val HpGreen = Color(0xFF5CE65C)   // > 50 %
    val HpYellow = Color(0xFFFFC107)  // 20 % .. 50 %
    val HpRed = Color(0xFFF44336)     // < 20 %

    val SaoOrange = Color(0xFFFF9800)
    val SaoOrangeLight = Color(0xFFFFA726)
    val MetalIdle = Color(red = 220, green = 220, blue = 220, alpha = 217) // rgba(220,220,220,0.85)

    val ConfirmGreen = Color(0xFF3DCB6C)
    val ConfirmGreenDark = Color(0xFF1E8E45)
    val CancelRed = Color(0xFFE53935)
    val CancelRedDark = Color(0xFFA31515)

    val HudShadow = Color(0x99000000)
}

/** HP bar: hijau > 50 %, kuning 20..50 %, merah < 20 %. */
fun hpColorFor(batteryPercent: Int): Color = when {
    batteryPercent > 50 -> SaoPalette.HpGreen
    batteryPercent >= 20 -> SaoPalette.HpYellow
    else -> SaoPalette.HpRed
}

enum class SaoThemeId(val displayName: String) {
    AINCRAD_CLASSIC("Aincrad Classic"),
    ALO_BLUE("ALO Blue"),
    GGO_DARK("GGO Dark Edition"),
}

@Immutable
data class SaoColorScheme(
    val id: SaoThemeId,
    val isDark: Boolean,
    // Tombol lingkaran
    val buttonIdle: Color,
    val buttonIdleIcon: Color,
    val buttonBorder: Color,
    val buttonActive: Color,
    val buttonActiveGlow: Color,
    val buttonActiveIcon: Color,
    // Panel sub-menu (frosted glass)
    val panelBackground: Color,
    val panelBackgroundAlt: Color,
    val panelBorder: Color,
    val panelGlow: Color,
    val fieldBackground: Color,
    val itemPressed: Color,
    val separator: Color,
    // Teks
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnAccent: Color,
    val accent: Color,
    // HUD
    val hudPlate: Color,
    val hudPlateText: Color,
    val hudBarTrack: Color,
    val hudBarBorder: Color,
    val hudText: Color,
    val mpBar: Color,
    val staminaBar: Color,
    // Dialog
    val alertHeaderStart: Color,
    val alertHeaderEnd: Color,
    val alertHeaderText: Color,
    val dialogBackground: Color,
)

/** Aincrad Classic: panel putih kaca, aksen oranye-emas. */
val AincradClassicColors = SaoColorScheme(
    id = SaoThemeId.AINCRAD_CLASSIC,
    isDark = false,
    buttonIdle = SaoPalette.MetalIdle,
    buttonIdleIcon = Color(0xFF5A5F66),
    buttonBorder = Color(0xE6FFFFFF),
    buttonActive = SaoPalette.SaoOrange,
    buttonActiveGlow = SaoPalette.SaoOrangeLight,
    buttonActiveIcon = Color(0xFFFFFFFF),
    panelBackground = Color(0xE6F4F5F7),
    panelBackgroundAlt = Color(0xD9DCDFE4),
    panelBorder = Color(0xFFFFFFFF),
    panelGlow = Color(0x66FFFFFF),
    fieldBackground = Color(0xB3FFFFFF),
    itemPressed = Color(0x33FF9800),
    separator = Color(0x22000000),
    textPrimary = Color(0xFF2E3238),
    textSecondary = Color(0xFF7A808A),
    textOnAccent = Color(0xFFFFFFFF),
    accent = SaoPalette.SaoOrange,
    hudPlate = Color(0xCCF2F2F2),
    hudPlateText = Color(0xFF30343A),
    hudBarTrack = Color(0x8C1A1D22),
    hudBarBorder = Color(0xE6FFFFFF),
    hudText = Color(0xFFFFFFFF),
    mpBar = Color(0xFF4FC3F7),
    staminaBar = Color(0xFFFFD54F),
    alertHeaderStart = Color(0xFFFFD54F),
    alertHeaderEnd = SaoPalette.SaoOrangeLight,
    alertHeaderText = Color(0xFF3A2A00),
    dialogBackground = Color(0xF2F4F5F7),
)

/** ALO Blue: kaca biru malam, aksen biru langit (nuansa peri). */
val AloBlueColors = SaoColorScheme(
    id = SaoThemeId.ALO_BLUE,
    isDark = true,
    buttonIdle = Color(0xD9C7D9F0),
    buttonIdleIcon = Color(0xFF34506F),
    buttonBorder = Color(0xE6E3F2FF),
    buttonActive = Color(0xFF29B6F6),
    buttonActiveGlow = Color(0xFF81D4FA),
    buttonActiveIcon = Color(0xFFFFFFFF),
    panelBackground = Color(0xE01A2A44),
    panelBackgroundAlt = Color(0xD9102036),
    panelBorder = Color(0xFF81D4FA),
    panelGlow = Color(0x6629B6F6),
    fieldBackground = Color(0x660A1626),
    itemPressed = Color(0x3329B6F6),
    separator = Color(0x22FFFFFF),
    textPrimary = Color(0xFFE6F2FF),
    textSecondary = Color(0xFF9DB6D1),
    textOnAccent = Color(0xFFFFFFFF),
    accent = Color(0xFF4FC3F7),
    hudPlate = Color(0xCC1A2A44),
    hudPlateText = Color(0xFFE6F2FF),
    hudBarTrack = Color(0x8C0A1626),
    hudBarBorder = Color(0xE681D4FA),
    hudText = Color(0xFFFFFFFF),
    mpBar = Color(0xFF7C4DFF),
    staminaBar = Color(0xFF80DEEA),
    alertHeaderStart = Color(0xFF4FC3F7),
    alertHeaderEnd = Color(0xFF7C4DFF),
    alertHeaderText = Color(0xFFFFFFFF),
    dialogBackground = Color(0xF21A2A44),
)

/** GGO Dark Edition: panel gelap militer, aksen cyan. */
val GgoDarkColors = SaoColorScheme(
    id = SaoThemeId.GGO_DARK,
    isDark = true,
    buttonIdle = Color(0xD93A4048),
    buttonIdleIcon = Color(0xFFB0BEC5),
    buttonBorder = Color(0xB300E5FF),
    buttonActive = Color(0xFF00BCD4),
    buttonActiveGlow = Color(0xFF18FFFF),
    buttonActiveIcon = Color(0xFF041014),
    panelBackground = Color(0xE6101418),
    panelBackgroundAlt = Color(0xE0080B0E),
    panelBorder = Color(0xFF00E5FF),
    panelGlow = Color(0x5500E5FF),
    fieldBackground = Color(0x8C000000),
    itemPressed = Color(0x3300E5FF),
    separator = Color(0x2200E5FF),
    textPrimary = Color(0xFFE0F7FA),
    textSecondary = Color(0xFF7FA3A8),
    textOnAccent = Color(0xFF041014),
    accent = Color(0xFF00E5FF),
    hudPlate = Color(0xCC101418),
    hudPlateText = Color(0xFF00E5FF),
    hudBarTrack = Color(0x99000000),
    hudBarBorder = Color(0xCC00E5FF),
    hudText = Color(0xFFE0F7FA),
    mpBar = Color(0xFF00B0FF),
    staminaBar = Color(0xFFC6FF00),
    alertHeaderStart = Color(0xFF00E5FF),
    alertHeaderEnd = Color(0xFF00838F),
    alertHeaderText = Color(0xFF041014),
    dialogBackground = Color(0xF2101418),
)

fun saoColorSchemeOf(id: SaoThemeId): SaoColorScheme = when (id) {
    SaoThemeId.AINCRAD_CLASSIC -> AincradClassicColors
    SaoThemeId.ALO_BLUE -> AloBlueColors
    SaoThemeId.GGO_DARK -> GgoDarkColors
}
