package com.aincrad.launcher.ui.home

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.aincrad.launcher.ui.components.PlayerStatusHud
import com.aincrad.launcher.ui.components.SaoCharacterDialog
import com.aincrad.launcher.ui.components.SaoCircularMenu
import com.aincrad.launcher.ui.components.SaoContactsPanel
import com.aincrad.launcher.ui.components.SaoDialogAlert
import com.aincrad.launcher.ui.components.SaoDialogType
import com.aincrad.launcher.ui.components.SaoInventoryPanel
import com.aincrad.launcher.ui.components.SaoMenuCategory
import com.aincrad.launcher.ui.components.SaoPartyPanel
import com.aincrad.launcher.ui.components.SaoProfilePanel
import com.aincrad.launcher.ui.components.SaoSkillsPanel
import com.aincrad.launcher.ui.components.SaoSubMenuHost
import com.aincrad.launcher.ui.components.SaoSystemPanel
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.delay

private val MenuButtonSize = 56.dp
private val EdgePadding = 16.dp
private val PanelGap = 12.dp
private val MaxPanelWidth = 320.dp

/**
 * Layar utama First-Person POV:
 *  - Wallpaper sistem tampil penuh (windowShowWallpaper)
 *  - HUD pemain di kiri atas
 *  - Swipe Down = buka menu, Swipe Up = buka Inventory + search
 *  - Tap area kosong = tutup menu, Back tidak pernah keluar dari launcher
 */
@Composable
fun SaoHomeScreen(state: LauncherUiState, viewModel: LauncherViewModel) {
    val colors = SaoTheme.colors
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    val swipeThresholdPx = with(density) { 72.dp.toPx() }
    val currentMenuOpen by rememberUpdatedState(state.isMenuOpen)

    val contactsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.onContactsPermissionResult(granted) }

    BackHandler(enabled = true) { viewModel.onBack() }

    // Tutup keyboard saat menu ditutup.
    LaunchedEffect(state.isMenuOpen) {
        if (!state.isMenuOpen) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    // Swipe Up: fokuskan kolom search setelah panel selesai bertransisi.
    LaunchedEffect(state.searchFocusToken) {
        if (state.searchFocusToken > 0) {
            delay(280)
            runCatching {
                searchFocus.requestFocus()
                keyboard?.show()
            }
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (state.isMenuOpen) 0.38f else 0f,
        animationSpec = tween(220),
        label = "scrim",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (!currentMenuOpen) {
                            when {
                                totalDrag > swipeThresholdPx -> viewModel.openMenu()
                                totalDrag < -swipeThresholdPx -> viewModel.openSearch()
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { if (currentMenuOpen) viewModel.closeMenu() },
                )
            },
    ) {
        val panelWidth = min(
            MaxPanelWidth,
            maxWidth - MenuButtonSize - EdgePadding * 2 - PanelGap - 8.dp,
        ).coerceAtLeast(160.dp)
        val panelMaxHeight = maxHeight * 0.72f

        // Scrim gelap saat menu terbuka.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAlpha }
                .background(Color.Black),
        )

        PlayerStatusHud(
            state = state.hud,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = EdgePadding, top = 12.dp, end = EdgePadding),
            onClick = { viewModel.openCharacter() },
        )

        AnimatedVisibility(
            visible = !state.isMenuOpen,
            enter = fadeIn(tween(400, delayMillis = 200)),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "▼ SWIPE DOWN: MENU     ▲ SWIPE UP: SEARCH",
                style = SaoTypography.hudLabel,
                color = colors.hudText.copy(alpha = 0.65f),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .navigationBarsPadding()
                .imePadding()
                .padding(end = EdgePadding)
                // Tap di dalam area menu/panel tidak boleh menutup menu.
                .pointerInput(Unit) { detectTapGestures { } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaoSubMenuHost(
                category = if (state.isMenuOpen) state.selectedCategory else null,
                onPlaySound = viewModel::playSound,
            ) { category ->
                val panelModifier = Modifier
                    .width(panelWidth)
                    .heightIn(max = panelMaxHeight)
                when (category) {
                    SaoMenuCategory.PROFILE -> SaoProfilePanel(
                        playerName = state.playerName,
                        level = state.hud.level,
                        battery = state.battery,
                        deviceInfo = state.deviceInfo,
                        screenTimeTodayMillis = state.screenTimeTodayMillis,
                        hasUsageAccess = state.hasUsageAccess,
                        themeId = state.themeId,
                        onNameChange = viewModel::setPlayerName,
                        onThemeSelect = viewModel::setTheme,
                        onOpenUsageAccess = viewModel::openUsageAccess,
                        onOpenBatterySettings = viewModel::openBatterySettings,
                        onPlaySound = viewModel::playSound,
                        modifier = panelModifier,
                    )

                    SaoMenuCategory.INVENTORY -> SaoInventoryPanel(
                        apps = state.inventoryApps,
                        query = state.query,
                        onQueryChange = viewModel::onQueryChange,
                        selectedTab = state.inventoryTab,
                        onTabSelect = viewModel::onTabSelect,
                        onAppClick = viewModel::onAppClick,
                        onAppLongClick = viewModel::onAppLongClick,
                        onPlaySound = viewModel::playSound,
                        title = if (state.pendingSlot != null) "Pilih Skill" else "Items",
                        subtitle = when {
                            state.pendingSlot != null -> "Pilih item untuk Sword Skill slot ${state.pendingSlot + 1}"
                            state.isLoadingApps -> "Memindai Inventory…"
                            else -> null
                        },
                        searchFocusRequester = searchFocus,
                        modifier = panelModifier,
                    )

                    SaoMenuCategory.SKILLS -> SaoSkillsPanel(
                        skills = state.skills,
                        favorites = state.favorites,
                        onSkillClick = viewModel::onSkillClick,
                        onFavoriteClick = viewModel::onFavoriteClick,
                        onFavoriteLongClick = viewModel::onFavoriteLongClick,
                        onEmptySlotClick = viewModel::onEmptySlotClick,
                        onPlaySound = viewModel::playSound,
                        modifier = panelModifier,
                    )

                    SaoMenuCategory.PARTY -> SaoPartyPanel(
                        members = state.party,
                        hasPermission = state.hasContactsPermission,
                        onRequestPermission = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                        onCall = viewModel::callMember,
                        onMessage = viewModel::messageMember,
                        onWhatsApp = viewModel::whatsAppMember,
                        onOpenWhatsApp = viewModel::openWhatsApp,
                        onOpenTelegram = viewModel::openTelegram,
                        onOpenMessages = viewModel::openMessages,
                        onPlaySound = viewModel::playSound,
                        modifier = panelModifier,
                    )

                    SaoMenuCategory.CONTACTS -> SaoContactsPanel(
                        contacts = state.contacts,
                        totalCount = state.contactsTotal,
                        query = state.contactsQuery,
                        onQueryChange = viewModel::onContactsQueryChange,
                        hasPermission = state.hasContactsPermission,
                        onRequestPermission = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                        onCall = viewModel::callMember,
                        onMessage = viewModel::messageMember,
                        onWhatsApp = viewModel::whatsAppMember,
                        onOpenContactsApp = viewModel::openContactsApp,
                        onAddContact = viewModel::addNewContact,
                        onPlaySound = viewModel::playSound,
                        modifier = panelModifier,
                    )

                    SaoMenuCategory.SYSTEM -> SaoSystemPanel(
                        sfxVolume = state.sfxVolume,
                        sfxMuted = state.sfxMuted,
                        onVolumeChange = viewModel::setSfxVolume,
                        onMutedChange = viewModel::setSfxMuted,
                        onChangeWallpaper = viewModel::openWallpaperPicker,
                        onOpenNotifications = viewModel::openNotifications,
                        onOpenAndroidSettings = viewModel::openAndroidSettings,
                        onExitLauncher = viewModel::requestExitLauncher,
                        onPlaySound = viewModel::playSound,
                        accessibilityEnabled = state.accessibilityEnabled,
                        onOpenAccessibility = viewModel::openAccessibilitySettings,
                        otherLaunchers = state.otherLaunchers,
                        onOpenLauncher = viewModel::openOtherLauncher,
                        modifier = panelModifier,
                    )
                }
            }

            Spacer(Modifier.width(PanelGap))

            SaoCircularMenu(
                visible = state.isMenuOpen,
                selected = state.selectedCategory,
                onSelect = viewModel::onSelectCategory,
                onPlaySound = viewModel::playSound,
                buttonSize = MenuButtonSize,
            )
        }

        SaoCharacterDialog(
            visible = state.isCharacterOpen,
            character = state.character,
            playerName = state.playerName,
            onDismiss = viewModel::closeCharacter,
            onAllocateStat = viewModel::allocateStat,
            onEquip = viewModel::equipItem,
            onUnequip = viewModel::unequip,
            onClaimDaily = viewModel::claimDailyBonus,
            onPlaySound = viewModel::playSound,
        )

        val dialog = state.dialog
        SaoDialogAlert(
            visible = dialog != null,
            message = dialog?.message.orEmpty(),
            type = dialog?.type ?: SaoDialogType.MESSAGE,
            title = dialog?.title ?: "Message",
            showCancel = dialog?.showCancel ?: false,
            onConfirm = viewModel::onDialogConfirm,
            onDismiss = viewModel::onDialogDismiss,
            onPlaySound = viewModel::playSound,
        )
    }
}
