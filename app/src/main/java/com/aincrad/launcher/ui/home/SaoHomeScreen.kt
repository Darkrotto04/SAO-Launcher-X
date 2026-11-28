package com.aincrad.launcher.ui.home

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aincrad.launcher.domain.model.GestureAction
import com.aincrad.launcher.domain.model.HomeGesture
import com.aincrad.launcher.ui.components.PlayerStatusHud
import com.aincrad.launcher.ui.components.SaoActionSheet
import com.aincrad.launcher.ui.components.SaoCategoryManagerDialog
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
import com.aincrad.launcher.ui.components.SheetOption
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.SaoWorldScreen
import kotlinx.coroutines.delay
import kotlin.math.abs

private val MenuButtonSize = 56.dp
private val EdgePadding = 16.dp
private val PanelGap = 12.dp
private val MaxPanelWidth = 320.dp

/**
 * Layar utama First-Person POV:
 *  - Wallpaper sistem tampil penuh (windowShowWallpaper)
 *  - HUD pemain di kiri atas
 *  - Gesture swipe 4 arah, ketuk 2x, tekan lama: bisa diatur di System → Personalize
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
    val menuOpen by rememberUpdatedState(state.isMenuOpen)
    val overlayOpen by rememberUpdatedState(state.world != null)

    val contactsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.onContactsPermissionResult(granted) }

    BackHandler(enabled = true) { viewModel.onBack() }

    ImmersiveBars(hideNavBar = state.hideNavBar, hideStatusBar = state.hideStatusBar)

    LaunchedEffect(state.isMenuOpen) {
        if (!state.isMenuOpen) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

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
        targetValue = if (state.isMenuOpen) 0.45f else 0f,
        animationSpec = tween(220),
        label = "scrim",
    )
    // HUD disembunyikan saat panel terbuka agar tidak tembus di belakang panel.
    val hudAlpha by animateFloatAsState(
        targetValue = if (state.isMenuOpen && state.selectedCategory != null) 0f else 1f,
        animationSpec = tween(200),
        label = "hudAlpha",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = Offset.Zero
                detectDragGestures(
                    onDragStart = { total = Offset.Zero },
                    onDrag = { _, drag -> total += drag },
                    onDragEnd = {
                        if (menuOpen || overlayOpen) return@detectDragGestures
                        val gesture = when {
                            abs(total.y) >= abs(total.x) && total.y > swipeThresholdPx -> HomeGesture.SWIPE_DOWN
                            abs(total.y) >= abs(total.x) && total.y < -swipeThresholdPx -> HomeGesture.SWIPE_UP
                            abs(total.x) > abs(total.y) && total.x > swipeThresholdPx -> HomeGesture.SWIPE_RIGHT
                            abs(total.x) > abs(total.y) && total.x < -swipeThresholdPx -> HomeGesture.SWIPE_LEFT
                            else -> null
                        }
                        gesture?.let(viewModel::onHomeGesture)
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { if (menuOpen) viewModel.closeMenu() },
                    onDoubleTap = { if (!menuOpen && !overlayOpen) viewModel.onHomeGesture(HomeGesture.DOUBLE_TAP) },
                    onLongPress = { if (!menuOpen && !overlayOpen) viewModel.onHomeGesture(HomeGesture.LONG_PRESS) },
                )
            },
    ) {
        val panelWidth = min(
            MaxPanelWidth,
            maxWidth - MenuButtonSize - EdgePadding * 2 - PanelGap - 8.dp,
        ).coerceAtLeast(160.dp)
        val panelMaxHeight = maxHeight * 0.82f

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
                .padding(start = EdgePadding, top = 12.dp, end = EdgePadding)
                .graphicsLayer { alpha = hudAlpha },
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
                text = hintText(state.gestures),
                style = SaoTypography.hudLabel,
                color = colors.hudText.copy(alpha = 0.65f),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(end = EdgePadding, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaoSubMenuHost(
                category = if (state.isMenuOpen) state.selectedCategory else null,
                onPlaySound = viewModel::playSound,
                // Tap di dalam panel tidak boleh menutup menu.
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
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
                        onLoginWorld = viewModel::openWorld,
                        onOpenCharacter = viewModel::openCharacter,
                        modifier = panelModifier,
                    )

                    SaoMenuCategory.INVENTORY -> SaoInventoryPanel(
                        apps = state.inventoryApps,
                        query = state.query,
                        onQueryChange = viewModel::onQueryChange,
                        tabs = state.inventoryTabs,
                        selectedTab = state.inventoryTab,
                        onTabSelect = viewModel::onTabSelect,
                        categoryNames = state.categoryNames,
                        onAppClick = viewModel::onAppClick,
                        onAppLongClick = viewModel::onAppLongClick,
                        onPlaySound = viewModel::playSound,
                        onManageCategories = viewModel::openCategoryManager,
                        title = if (state.pendingSlot != null) "Pilih Skill" else "Items",
                        subtitle = when {
                            state.pendingSlot != null -> "Pilih item untuk Sword Skill slot ${state.pendingSlot + 1}"
                            state.isLoadingApps -> "Memindai Inventory…"
                            else -> null
                        },
                        searchFocusRequester = searchFocus,
                        recentNeedsPermission = state.recentNeedsPermission,
                        onGrantUsageAccess = viewModel::openUsageAccess,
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
                        otherLaunchers = state.otherLaunchers,
                        onOpenLauncher = viewModel::openOtherLauncher,
                        gestures = state.gestures,
                        onGestureClick = viewModel::onGestureSettingClick,
                        hideNavBar = state.hideNavBar,
                        hideStatusBar = state.hideStatusBar,
                        onHideNavBarChange = viewModel::setHideNavBar,
                        onHideStatusBarChange = viewModel::setHideStatusBar,
                        onSystemGestureGuide = viewModel::showSystemGestureGuide,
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
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
            )
        }

        // Jendela SAO World (layar penuh)
        state.world?.let { world ->
            SaoWorldScreen(
                state = world,
                character = state.character,
                playerName = state.playerName,
                onLinkStart = viewModel::worldLinkStart,
                onLinked = viewModel::worldLinked,
                onHunt = viewModel::worldHunt,
                onBoss = viewModel::worldBoss,
                onBattleAction = viewModel::worldBattleAction,
                onBattleFinish = viewModel::worldBattleFinish,
                onOpenStatus = viewModel::worldOpenStatus,
                onComingSoon = viewModel::worldComingSoon,
                onLogout = viewModel::closeWorld,
                onSaveAvatar = viewModel::saveAvatar,
                onCancelCreate = viewModel::cancelCreate,
                onEnterField = viewModel::worldEnterField,
                onExitField = viewModel::worldExitField,
                onFieldKill = viewModel::fieldKill,
                onFieldGather = viewModel::fieldGather,
                onFieldConsume = viewModel::fieldConsume,
                onFieldDeath = viewModel::fieldDeath,
                onPlaySound = viewModel::playSound,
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
            onEditAvatar = viewModel::editAvatar,
            onPlaySound = viewModel::playSound,
        )

        SaoCategoryManagerDialog(
            visible = state.isCategoryManagerOpen,
            categories = state.assignableCategories,
            appCounts = state.categoryAppCounts,
            onRename = viewModel::renameCategory,
            onDelete = viewModel::deleteCategory,
            onAdd = viewModel::addCategory,
            onDismiss = viewModel::closeCategoryManager,
            onPlaySound = viewModel::playSound,
        )

        SheetHost(state = state, viewModel = viewModel)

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

@Composable
private fun SheetHost(state: LauncherUiState, viewModel: LauncherViewModel) {
    val sheet = state.sheet ?: return
    val (title, subtitle, options) = when (sheet) {
        is SheetState.AppActions -> Triple(
            sheet.app.label,
            "Kategori: ${state.categoryNames[sheet.app.category] ?: sheet.app.category}",
            listOf(
                SheetOption(LauncherViewModel.OPTION_OPEN, "Buka", Icons.AutoMirrored.Filled.OpenInNew),
                SheetOption(LauncherViewModel.OPTION_SLOT, "Pasang ke Sword Skill", Icons.Filled.Star),
                SheetOption(LauncherViewModel.OPTION_CATEGORY, "Pindah kategori", Icons.AutoMirrored.Filled.Label),
                SheetOption(LauncherViewModel.OPTION_INFO, "Info aplikasi", Icons.Filled.Info),
                SheetOption(LauncherViewModel.OPTION_UNINSTALL, "Uninstall", Icons.Filled.Delete, danger = true),
            ),
        )
        is SheetState.PickCategory -> Triple(
            "Pindah Kategori",
            sheet.app.label,
            listOf(
                SheetOption(
                    LauncherViewModel.OPTION_AUTO,
                    "Otomatis (${state.categoryNames[sheet.app.autoCategory] ?: sheet.app.autoCategory})",
                    selected = sheet.app.category == sheet.app.autoCategory,
                ),
            ) + state.assignableCategories.map {
                SheetOption(it.id, it.name, selected = it.id == sheet.app.category && sheet.app.category != sheet.app.autoCategory)
            },
        )
        is SheetState.PickGestureAction -> Triple(
            sheet.gesture.label,
            "Pilih aksi untuk gesture ini di layar utama.",
            GestureAction.entries.map {
                SheetOption(it.name, it.label, selected = state.gestures[sheet.gesture] == it)
            },
        )
    }
    SaoActionSheet(
        visible = true,
        title = title,
        subtitle = subtitle,
        options = options,
        onSelect = viewModel::onSheetSelect,
        onDismiss = viewModel::dismissSheet,
        onPlaySound = viewModel::playSound,
    )
}

/** Teks petunjuk singkat dari gesture swipe bawah/atas yang sedang dipasang. */
private fun hintText(gestures: Map<HomeGesture, GestureAction>): String {
    val down = gestures[HomeGesture.SWIPE_DOWN]?.takeIf { it != GestureAction.NONE }
    val up = gestures[HomeGesture.SWIPE_UP]?.takeIf { it != GestureAction.NONE }
    return listOfNotNull(
        down?.let { "▼ ${it.label.uppercase()}" },
        up?.let { "▲ ${it.label.uppercase()}" },
    ).joinToString("     ")
}

/** Menyembunyikan nav bar / status bar di layar launcher. Swipe dari tepi memunculkan sementara. */
@Composable
private fun ImmersiveBars(hideNavBar: Boolean, hideStatusBar: Boolean) {
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(hideNavBar, hideStatusBar, lifecycleOwner) {
        fun apply() {
            val window = activity?.window ?: return
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hideNavBar) controller.hide(WindowInsetsCompat.Type.navigationBars())
            else controller.show(WindowInsetsCompat.Type.navigationBars())
            if (hideStatusBar) controller.hide(WindowInsetsCompat.Type.statusBars())
            else controller.show(WindowInsetsCompat.Type.statusBars())
        }
        apply()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) apply()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
