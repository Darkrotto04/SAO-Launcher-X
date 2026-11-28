package com.aincrad.launcher.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.domain.model.AppCategory
import com.aincrad.launcher.domain.model.AppInfo
import com.aincrad.launcher.domain.model.PlayerHudState
import com.aincrad.launcher.domain.model.QuickSkill
import com.aincrad.launcher.domain.model.QuickSkillState
import com.aincrad.launcher.ui.components.PlayerStatusHud
import com.aincrad.launcher.ui.components.SaoCircularMenu
import com.aincrad.launcher.ui.components.SaoDialogContent
import com.aincrad.launcher.ui.components.SaoInventoryPanel
import com.aincrad.launcher.ui.components.SaoMenuCategory
import com.aincrad.launcher.ui.components.SaoSkillsPanel
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoThemeId

private val PreviewSky = Brush.verticalGradient(listOf(Color(0xFF6FA8DC), Color(0xFF2B4C6F), Color(0xFF14202E)))

/** Ikon dummy berwarna (lingkaran) untuk Preview. */
private fun dummyIcon(color: Color): ImageBitmap {
    val bitmap = ImageBitmap(96, 96)
    Canvas(bitmap).drawCircle(Offset(48f, 48f), 44f, Paint().apply { this.color = color })
    return bitmap
}

private val sampleApps = listOf(
    AppInfo("com.example.chat", "Main", "Chat Guild", dummyIcon(Color(0xFF25D366)), AppCategory.SOCIAL),
    AppInfo("com.example.camera", "Main", "Camera", dummyIcon(Color(0xFF607D8B)), AppCategory.TOOLS),
    AppInfo("com.example.rpg", "Main", "Floor Boss Raid", dummyIcon(Color(0xFFFF9800)), AppCategory.GAMES),
    AppInfo("com.example.calc", "Main", "Calculator", dummyIcon(Color(0xFF9C27B0)), AppCategory.TOOLS),
    AppInfo("com.example.music", "Main", "Bard Music", dummyIcon(Color(0xFFE91E63)), AppCategory.OTHER),
)

@Composable
private fun PreviewBackdrop(themeId: SaoThemeId, content: @Composable () -> Unit) {
    SaoTheme(themeId = themeId) {
        Box(
            modifier = Modifier
                .background(PreviewSky)
                .padding(16.dp),
        ) { content() }
    }
}

@Preview(name = "HUD - HP Normal", widthDp = 380)
@Composable
private fun HudNormalPreview() = PreviewBackdrop(SaoThemeId.AINCRAD_CLASSIC) {
    PlayerStatusHud(
        state = PlayerHudState(
            playerName = "Kirito",
            level = 96,
            batteryPercent = 78,
            ramUsageFraction = 0.62f,
            signalLevel = 3,
            isWifiConnected = true,
            networkLabel = "WI-FI",
        ),
    )
}

@Preview(name = "HUD - HP Kritis (GGO)", widthDp = 380)
@Composable
private fun HudCriticalPreview() = PreviewBackdrop(SaoThemeId.GGO_DARK) {
    PlayerStatusHud(
        state = PlayerHudState(
            playerName = "Sinon",
            level = 54,
            batteryPercent = 12,
            ramUsageFraction = 0.81f,
            signalLevel = 1,
            networkLabel = "4G",
        ),
    )
}

@Preview(name = "Menu + Inventory", widthDp = 420, heightDp = 560)
@Composable
private fun MenuInventoryPreview() = PreviewBackdrop(SaoThemeId.AINCRAD_CLASSIC) {
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(AppCategory.ALL) }
    val filtered = sampleApps.filter {
        (tab == AppCategory.ALL || it.category == tab) && it.label.contains(query, ignoreCase = true)
    }
    Row(verticalAlignment = Alignment.Top) {
        SaoInventoryPanel(
            apps = filtered,
            query = query,
            onQueryChange = { query = it },
            selectedTab = tab,
            onTabSelect = { tab = it },
            onAppClick = {},
            onAppLongClick = {},
            onPlaySound = {},
            modifier = Modifier
                .width(300.dp)
                .heightIn(max = 500.dp),
        )
        Spacer(Modifier.width(16.dp))
        SaoCircularMenu(
            visible = true,
            selected = SaoMenuCategory.INVENTORY,
            onSelect = {},
            onPlaySound = {},
        )
    }
}

@Preview(name = "Skills (ALO)", widthDp = 340, heightDp = 560)
@Composable
private fun SkillsPreview() = PreviewBackdrop(SaoThemeId.ALO_BLUE) {
    SaoSkillsPanel(
        skills = listOf(
            QuickSkillState(QuickSkill.WIFI, isActive = true),
            QuickSkillState(QuickSkill.BLUETOOTH, isActive = false),
            QuickSkillState(QuickSkill.FLASHLIGHT, isActive = false),
            QuickSkillState(QuickSkill.CAMERA),
            QuickSkillState(QuickSkill.CALCULATOR),
            QuickSkillState(QuickSkill.MUSIC),
        ),
        favorites = listOf(sampleApps[0], sampleApps[2], null, sampleApps[3]),
        onSkillClick = {},
        onFavoriteClick = {},
        onFavoriteLongClick = { _, _ -> },
        onEmptySlotClick = {},
        onPlaySound = {},
        modifier = Modifier
            .width(300.dp)
            .heightIn(max = 520.dp),
    )
}

@Preview(name = "Dialog Alert", widthDp = 340, heightDp = 300)
@Composable
private fun DialogPreview() = PreviewBackdrop(SaoThemeId.AINCRAD_CLASSIC) {
    SaoDialogContent(
        title = "Alert",
        message = "Keluar ke launcher bawaan?\nSemua sesi akan di-logout.",
        showCancel = true,
        onConfirm = {},
        onCancel = {},
    )
}
