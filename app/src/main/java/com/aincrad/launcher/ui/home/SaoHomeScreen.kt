package com.aincrad.launcher.ui.home

import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.layout.onSizeChanged
import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.data.settings.MAX_HOME_SHORTCUTS
import com.aincrad.launcher.domain.model.AppInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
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
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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

private val MenuButtonSize = 60.dp
private val EdgePadding = 16.dp
private val PanelGap = 18.dp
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
    val overlayOpen by rememberUpdatedState(state.world != null || state.isNewsOpen)

    val buttonCenters = remember { mutableStateMapOf<SaoMenuCategory, Float>() }
    // Sentuhan di widget tidak boleh memicu gesture layar utama (tahan = menu System, dll.)
    val widgetGuard = remember { WidgetGuard() }
    val music by com.aincrad.launcher.apps.SaoMusic.state.collectAsState()
    var musicMini by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var panelBounds by remember { mutableStateOf(Rect.Zero) }

    val contactsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.onContactsPermissionResult(granted) }

    BackHandler(enabled = true) { viewModel.onBack() }

    var hiveOpen by remember { mutableStateOf(false) }
    var wallpaperOpen by remember { mutableStateOf(false) }
    var widgetSettings by remember { mutableStateOf<String?>(null) }
    viewModel.browserChoice?.let { app ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissBrowserChoice,
            title = { Text(com.aincrad.launcher.ui.i18n.tr("Buka dengan")) },
            text = { Text(com.aincrad.launcher.ui.i18n.tr("Pilih browser untuk membuka") + " " + app.label + ".") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.chooseBrowser(false) }) { Text(app.label.uppercase()) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.chooseBrowser(true) }) { Text("SAO BROWSER") }
            },
        )
    }
    var weatherOpen by remember { mutableStateOf(false) }
    if (wallpaperOpen) com.aincrad.launcher.ui.components.SaoWallpaperDialog(
        style = state.homeStyle, onStyle = viewModel::setHomeStyle,
        onOpenSystemPicker = viewModel::openWallpaperPicker,
    ) { wallpaperOpen = false }
    var hiveEditing by remember { mutableStateOf(false) }
    val worldOpen = state.world != null
    ImmersiveBars(hideNavBar = state.hideNavBar || worldOpen, hideStatusBar = state.hideStatusBar || worldOpen)
    // Sejak layar login SAO World semua tahap (termasuk Change Look) tetap landscape
    WorldOrientation(landscape = worldOpen, rotation = state.homeStyle.rotation)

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
                    onDragStart = { total = Offset.Zero; widgetGuard.dragFromWidget = widgetGuard.blocked() },
                    onDrag = { _, drag -> total += drag },
                    onDragEnd = {
                        if (menuOpen || overlayOpen || widgetGuard.dragFromWidget) return@detectDragGestures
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
                    onDoubleTap = { if (!menuOpen && !overlayOpen && !widgetGuard.blocked()) viewModel.onHomeGesture(HomeGesture.DOUBLE_TAP) },
                    onLongPress = { if (!menuOpen && !overlayOpen && !widgetGuard.blocked()) viewModel.onHomeGesture(HomeGesture.LONG_PRESS) },
                )
            },
    ) {
        val panelWidth = min(
            MaxPanelWidth,
            maxWidth - MenuButtonSize - EdgePadding * 2 - PanelGap - 8.dp,
        ).coerceAtLeast(160.dp)
        val panelMaxHeight = maxHeight * 0.82f

        // Latar khusus + peredup (Setelan › Layar Utama)
        if (state.homeStyle.customBg.isNotBlank()) {
            coil.compose.AsyncImage(
                model = state.homeStyle.customBg,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (state.homeStyle.bgDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = state.homeStyle.bgDim)))
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAlpha }
                .background(Color.Black),
        )

        Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = EdgePadding, top = 12.dp, end = EdgePadding)) {
            PlayerStatusHud(
                state = state.hud,
                modifier = Modifier.graphicsLayer {
                    alpha = hudAlpha
                    // rambut potret keluar dari batas HUD: jangan terpotong saat memudar
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                },
                onClick = { viewModel.openCharacter() },
            )

            // Bola melayang dinyalakan tapi layanannya mati (mis. setelah update APK) → ajak aktifkan lagi.
            // Di bawah HUD agar tidak menutupi nama dan LV.
            if (state.gesture.ball && !state.gestureServiceOn && state.gestureSeen && !state.isMenuOpen) {
                Text(
                    "● Bola melayang nonaktif · ketuk untuk aktifkan",
                    style = SaoTypography.itemCaption.copy(fontSize = 9.sp, lineHeight = 11.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0xCCE65100)).clickable { viewModel.openGestureService() }
                        .padding(horizontal = 8.dp, vertical = 1.dp),
                )
            }
        }

        // Pulau mini musik di atas (seperti Dynamic Island / Now Bar)
        AnimatedVisibility(
            visible = music.current != null && musicMini && !(state.gestureServiceOn && state.gesture.island),
            enter = androidx.compose.animation.scaleIn(spring(dampingRatio = 0.6f, stiffness = 400f), initialScale = 0.4f) + fadeIn(),
            exit = androidx.compose.animation.scaleOut(targetScale = 0.4f) + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 4.dp),
        ) {
            NowPlayingIsland(music) { musicMini = false }
        }

        // Widget jam & cuaca (terpisah): tahan → geser bebas · ⤡ ukuran · ✓ simpan
        run {
            val st = state.homeStyle
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val edgePx = with(density) { EdgePadding.toPx() }
            fun tintOf(i: Int): Color? = com.aincrad.launcher.ui.components.widgetTint(i, colors.accent)
            fun fontOf(i: Int) = com.aincrad.launcher.ui.components.widgetFont(i)
            val ctx = androidx.compose.ui.platform.LocalContext.current
            if (st.clockOn) EditableWidget(
                fx = st.clockX, fy = st.clockY, defX = edgePx, defY = with(density) { 150.dp.toPx() }, scale0 = st.clockScale,
                wPx = wPx, hPx = hPx, edgePx = edgePx, alpha = hudAlpha, guard = widgetGuard, accent = colors.accent,
                onSound = { viewModel.playSound(SaoSfx.CLICK) },
                boxW0 = st.clockBoxW, boxH0 = st.clockBoxH,
                onSave = { x, y, sc, bw, bh -> viewModel.setHomeStyle(state.homeStyle.copy(clockX = x, clockY = y, clockScale = sc, clockBoxW = bw, clockBoxH = bh)) },
                onTap = when (st.clockTap) {
                    0 -> ({ viewModel.playSound(SaoSfx.CLICK); widgetSettings = "clock" })
                    1 -> ({
                        viewModel.playSound(SaoSfx.CLICK)
                        com.aincrad.launcher.ui.components.openSystemClock(ctx)
                        Unit
                    })
                    else -> null
                },
                onSettings = { widgetSettings = "clock" },
            ) { sc ->
                com.aincrad.launcher.ui.components.HudClock(
                    colors, st.clockStyle, sc, st.clockSec, st.clockDate, font = fontOf(st.clockFont), tint = tintOf(st.clockColor),
                    h12 = st.clock12h, ampm = st.clockAmPm, minTint = tintOf(st.clockMinColor), dateTint = tintOf(st.clockDateColor),
                )
            }
            if (st.weatherOn) EditableWidget(
                fx = st.weatherX, fy = st.weatherY, defX = wPx * 0.55f, defY = with(density) { 150.dp.toPx() }, scale0 = st.weatherScale,
                wPx = wPx, hPx = hPx, edgePx = edgePx, alpha = hudAlpha, guard = widgetGuard, accent = colors.accent,
                onSound = { viewModel.playSound(SaoSfx.CLICK) },
                boxW0 = st.weatherBoxW, boxH0 = st.weatherBoxH,
                onSave = { x, y, sc, bw, bh -> viewModel.setHomeStyle(state.homeStyle.copy(weatherX = x, weatherY = y, weatherScale = sc, weatherBoxW = bw, weatherBoxH = bh)) },
                onTap = { viewModel.playSound(SaoSfx.MENU_OPEN); weatherOpen = true },
                onSettings = { widgetSettings = "weather" },
            ) { sc ->
                com.aincrad.launcher.ui.components.WeatherCard(
                    colors, st.weatherPlace, sc, framed = st.weatherFrame, fahrenheit = state.organizer.fahrenheit,
                    font = fontOf(st.weatherFont), tint = tintOf(st.weatherColor), iconStyle = st.weatherIcon,
                    style = st.weatherStyle, hiLo = st.weatherHiLo, humid = st.weatherHumid, wind = st.weatherWind, h12 = st.clock12h,
                )
            }
            if (st.controlOn) EditableWidget(
                fx = st.controlX, fy = st.controlY, defX = edgePx, defY = hPx * 0.42f, scale0 = st.controlScale,
                wPx = wPx, hPx = hPx, edgePx = edgePx, alpha = hudAlpha, guard = widgetGuard, accent = colors.accent,
                onSound = { viewModel.playSound(SaoSfx.CLICK) },
                boxW0 = st.controlBoxW, boxH0 = st.controlBoxH,
                onSave = { x, y, sc, bw, bh -> viewModel.setHomeStyle(state.homeStyle.copy(controlX = x, controlY = y, controlScale = sc, controlBoxW = bw, controlBoxH = bh)) },
                onSettings = { widgetSettings = "control" },
            ) { sc ->
                com.aincrad.launcher.ui.components.ControlWidget(colors, st.controlItems, st.controlShape, st.controlCols, st.controlLabels, st.controlFrame, sc)
            }
            if (st.calendarOn) EditableWidget(
                fx = st.calendarX, fy = st.calendarY, defX = wPx * 0.5f, defY = hPx * 0.42f, scale0 = st.calendarScale,
                wPx = wPx, hPx = hPx, edgePx = edgePx, alpha = hudAlpha, guard = widgetGuard, accent = colors.accent,
                onSound = { viewModel.playSound(SaoSfx.CLICK) },
                boxW0 = st.calendarBoxW, boxH0 = st.calendarBoxH,
                onSave = { x, y, sc, bw, bh -> viewModel.setHomeStyle(state.homeStyle.copy(calendarX = x, calendarY = y, calendarScale = sc, calendarBoxW = bw, calendarBoxH = bh)) },
                onSettings = { widgetSettings = "calendar" },
            ) { sc ->
                com.aincrad.launcher.ui.components.CalendarWidget(colors, st.calendarMonday, st.calendarFrame, sc, tintOf(st.calendarColor))
            }
        }
        widgetSettings?.let { kind ->
            com.aincrad.launcher.ui.components.WidgetSettingsDialog(
                kind = kind, st = state.homeStyle, fahrenheit = state.organizer.fahrenheit,
                onStyle = viewModel::setHomeStyle,
                onFahrenheit = { f -> viewModel.updateOrganizer { it.copy(fahrenheit = f) } },
                onClick = { viewModel.playSound(SaoSfx.CLICK) },
            ) { widgetSettings = null }
        }
        if (weatherOpen) com.aincrad.launcher.ui.components.WeatherDetailDialog(
            place = state.homeStyle.weatherPlace, fahrenheit = state.organizer.fahrenheit, iconStyle = state.homeStyle.weatherIcon,
            onPlace = { p -> viewModel.setHomeStyle(state.homeStyle.copy(weatherPlace = p)) },
            onFahrenheit = { f -> viewModel.updateOrganizer { it.copy(fahrenheit = f) } },
        ) { weatherOpen = false }

        // Menu Home (sarang lebah) terbuka: ketuk di luar kartu = tutup
        if (state.honeycomb && (hiveOpen || hiveEditing) && !state.isMenuOpen) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures {
                        viewModel.playSound(SaoSfx.CLICK)
                        if (hiveEditing) hiveEditing = false else hiveOpen = false
                    }
                },
            )
        }
        AnimatedVisibility(
            visible = !state.isMenuOpen,
            enter = fadeIn(tween(400, delayMillis = 200)),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(
                    visible = music.current != null && !musicMini,
                    enter = androidx.compose.animation.slideInVertically { it } + fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically { -it * 3 } + androidx.compose.animation.scaleOut(targetScale = 0.3f) + fadeOut(),
                ) {
                    Column {
                        NowPlayingCard(music) { musicMini = true }
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if (state.honeycomb) HoneycombHome(
                    apps = state.homeShortcuts,
                    iconScale = state.iconScale,
                    style = state.homeStyle,
                    onClick = {
                        viewModel.playSound(SaoSfx.CLICK)
                        viewModel.onHomeShortcutClick(it)
                    },
                    onLongClick = {
                        viewModel.playSound(SaoSfx.CLICK)
                        viewModel.onHomeShortcutLongClick(it)
                    },
                    onAdd = {
                        viewModel.playSound(SaoSfx.CLICK)
                        viewModel.startAddHomeShortcut()
                    },
                    onReorder = viewModel::reorderHomeShortcuts,
                    onPlaySound = viewModel::playSound,
                    onRemove = { viewModel.playSound(SaoSfx.CLICK); viewModel.removeHomeShortcut(it) },
                    open = hiveOpen,
                    onOpenChange = { hiveOpen = it },
                    editing = hiveEditing,
                    onEditingChange = { hiveEditing = it },
                ) else HomeShortcutDock(
                    apps = state.homeShortcuts,
                    onClick = {
                        viewModel.playSound(SaoSfx.CLICK)
                        viewModel.onHomeShortcutClick(it)
                    },
                    onLongClick = {
                        viewModel.playSound(SaoSfx.CLICK)
                        viewModel.onHomeShortcutLongClick(it)
                    },
                    onAdd = {
                        viewModel.playSound(SaoSfx.CLICK)
                        viewModel.startAddHomeShortcut()
                    },
                )
            }
        }

        val sideRight = state.sidebarRight
        Row(
            modifier = Modifier
                .align(if (sideRight) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = if (sideRight) 0.dp else EdgePadding, end = if (sideRight) EdgePadding else 0.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          val menu: @Composable () -> Unit = {
            SaoCircularMenu(
                categories = state.menuCategories,
                visible = state.isMenuOpen,
                selected = state.selectedCategory,
                onSelect = viewModel::onSelectCategory,
                onPlaySound = viewModel::playSound,
                buttonSize = MenuButtonSize,
                onButtonCenterY = { cat, y -> buttonCenters[cat] = y },
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
            )
          }
          if (!sideRight) { menu(); Spacer(Modifier.width(PanelGap)) }

            SaoSubMenuHost(
                category = if (state.isMenuOpen) state.selectedCategory else null,
                onPlaySound = viewModel::playSound,
                // Tap di dalam panel tidak boleh menutup menu.
                modifier = Modifier
                    .onGloballyPositioned { c ->
                        val p = c.positionInRoot()
                        panelBounds = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
            ) { category ->
                val panelModifier = Modifier
                    .width(panelWidth)
                    .heightIn(max = panelMaxHeight)
                when (category) {
                    SaoMenuCategory.PROFILE -> SaoProfilePanel(
                        playerName = state.character.name.ifBlank { state.playerName },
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
                        title = when {
                            state.pendingHomeAdd -> "Pilih Shortcut"
                            state.pendingSlot != null -> "Pilih Skill"
                            else -> "Items"
                        },
                        subtitle = when {
                            state.pendingHomeAdd -> "Ketuk aplikasi untuk dipasang di Home Screen"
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
                        folders = state.organizer.contactFolders,
                        folder = state.contactFolder,
                        folderOf = state.organizer.contactFolderOf,
                        onFolder = viewModel::setContactFolder,
                        onAssignFolder = viewModel::assignContactFolder,
                    )

                    SaoMenuCategory.SYSTEM -> SaoSystemPanel(
                        sfxVolume = state.sfxVolume,
                        sfxMuted = state.sfxMuted,
                        onVolumeChange = viewModel::setSfxVolume,
                        onMutedChange = viewModel::setSfxMuted,
                        onChangeWallpaper = { wallpaperOpen = true },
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
                        globalGestureNav = state.globalGestureNav,
                        onGlobalGestureNavChange = viewModel::setGlobalGestureNav,
                        saoApps = state.saoApps,
                        onSaoAppsChange = viewModel::setSaoApps,
                        onOpenSaoApp = viewModel::openSaoApp,
                        onDefaultApps = viewModel::requestDefaultApps,
                        display = com.aincrad.launcher.ui.components.DisplayActions(
                            state.sidebarRight, state.honeycomb, state.iconScale, state.showHint,
                            viewModel::setSidebarRight, viewModel::setHoneycomb, viewModel::setIconScale, viewModel::setShowHint,
                            style = state.homeStyle, onStyle = viewModel::setHomeStyle,
                            gesture = state.gesture, onGesture = viewModel::setGestureCfg,
                            gestureOn = state.gestureServiceOn, onOpenGesture = viewModel::openGestureService,
                            theme = state.themeId, onTheme = viewModel::setTheme,
                            organizer = state.organizer, onOrganizer = viewModel::updateOrganizer,
                            allApps = state.allApps, allContacts = state.allContacts,
                            playerName = state.playerName, onPlayerName = viewModel::setPlayerName,
                            slotNames = state.slotNames, onSlotName = viewModel::renameSlotName,
                        ),
                        modifier = panelModifier,
                    )
                }
            }
          if (sideRight) { Spacer(Modifier.width(PanelGap)); menu() }

        }

        // Penunjuk segitiga + garis tulang panel yang menghubungkan tombol aktif ke panelnya.
        val selectedY = state.selectedCategory?.let { buttonCenters[it] }
        val pointerVisible = state.isMenuOpen && state.selectedCategory != null && selectedY != null && panelBounds.height > 0f
        val pointerAlpha by animateFloatAsState(if (pointerVisible) 1f else 0f, tween(if (pointerVisible) 260 else 120), label = "pointerAlpha")
        val pointerY by animateFloatAsState(
            targetValue = selectedY ?: 0f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
            label = "pointerY",
        )
        if (pointerAlpha > 0.01f) {
            Canvas(Modifier.fillMaxSize()) {
                val b = panelBounds
                val lo = b.top + 18.dp.toPx()
                val hi = maxOf(lo, b.bottom - 18.dp.toPx())
                val y = pointerY.coerceIn(lo, hi)
                val left = if (sideRight) b.right + 1.dp.toPx() else b.left - 1.dp.toPx()
                val tip = if (sideRight) -12.dp.toPx() else 12.dp.toPx()
                val half = 11.dp.toPx()
                // garis tulang vertikal di kiri panel
                drawLine(
                    Brush.verticalGradient(listOf(Color.Transparent, colors.panelBorder, colors.panelBorder, Color.Transparent), startY = b.top, endY = b.bottom),
                    Offset(left - (if (sideRight) -3 else 3).dp.toPx(), b.top), Offset(left - (if (sideRight) -3 else 3).dp.toPx(), b.bottom),
                    strokeWidth = 2.dp.toPx(), alpha = pointerAlpha * 0.9f,
                )
                val tri = Path().apply {
                    moveTo(left - tip, y)
                    lineTo(left, y - half)
                    lineTo(left, y + half)
                    close()
                }
                drawPath(tri, colors.panelBackground, alpha = pointerAlpha)
                drawCircle(colors.accent, radius = 2.5.dp.toPx(), center = Offset(left - tip * 0.45f, y), alpha = pointerAlpha)
            }
        }

        // Jendela SAO World (layar penuh)
        state.world?.let { world ->
            SaoWorldScreen(
                state = world,
                character = state.character,
                playerName = state.character.name.ifBlank { state.playerName },
                actions = viewModel,
            )
        }

        // Pemakai baru: bahasa, nama, dan petunjuk gesture (sekali)
        val welcomeCtx = androidx.compose.ui.platform.LocalContext.current
        var welcome by remember { mutableStateOf(WelcomeGate.needed(welcomeCtx)) }
        if (welcome && state.world == null) SaoWelcome(onName = viewModel::setPlayerName, onWorld = viewModel::openWorld, onDone = { welcome = false; viewModel.seedHomeShortcuts() })

        // Berita SAO World (swipe kiri)
        AnimatedVisibility(
            visible = state.isNewsOpen,
            enter = androidx.compose.animation.slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 420f)) { if (state.newsFromLeft) -it else it } + fadeIn(tween(200)),
            exit = androidx.compose.animation.slideOutHorizontally(tween(220)) { if (state.newsFromLeft) -it else it } + fadeOut(tween(200)),
        ) {
            SaoNewsScreen(fromLeft = state.newsFromLeft, onClose = viewModel::closeNews)
        }

        SaoCharacterDialog(
            visible = state.isCharacterOpen,
            character = state.character,
            playerName = state.character.name.ifBlank { state.playerName },
            onDismiss = viewModel::closeCharacter,
            onAllocateStat = viewModel::allocateStat,
            onEquip = viewModel::equipItem,
            onUnequip = viewModel::unequip,
            onClaimDaily = viewModel::claimDailyBonus,
            onEditAvatar = viewModel::editAvatar,
            onPlaySound = viewModel::playSound,
            onOptimize = viewModel::optimizeEquipment,
            playerId = state.playerName,
            onRename = viewModel::renameCurrentCharacter,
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

        val musicPicker by viewModel.musicPickerOpen.collectAsState()
        if (musicPicker) {
            com.aincrad.launcher.ui.components.MusicPickerDialog(
                onDismiss = { viewModel.closeMusicPicker(false) },
                onLaunched = { viewModel.closeMusicPicker(true) },
            )
        }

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
                SheetOption(LauncherViewModel.OPTION_HOME, "Pasang di Home Screen", Icons.Filled.Home),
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
        is SheetState.HomeShortcutActions -> Triple(
            sheet.app.label,
            "Shortcut Home Screen",
            listOf(
                SheetOption(LauncherViewModel.OPTION_OPEN, "Buka", Icons.AutoMirrored.Filled.OpenInNew),
                SheetOption(LauncherViewModel.OPTION_INFO, "Info aplikasi", Icons.Filled.Info),
                SheetOption(LauncherViewModel.OPTION_REMOVE_HOME, "Lepas dari Home", Icons.Filled.Delete, danger = true),
            ),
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

/** Dock shortcut aplikasi di layar utama (maks 10, 5 per baris). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeShortcutDock(
    apps: List<AppInfo>,
    onClick: (AppInfo) -> Unit,
    onLongClick: (AppInfo) -> Unit,
    onAdd: () -> Unit,
) {
    val colors = SaoTheme.colors
    val cells: List<AppInfo?> = if (apps.size < MAX_HOME_SHORTCUTS) apps + null else apps
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.dp, colors.hudBarBorder.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        cells.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { app ->
                    Column(
                        modifier = Modifier
                            .width(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = { if (app != null) onClick(app) else onAdd() },
                                onLongClick = { if (app != null) onLongClick(app) },
                            )
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (app != null) {
                            Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(46.dp))
                            Text(
                                app.label,
                                style = SaoTypography.itemCaption,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, colors.hudBarBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Tambah shortcut", tint = Color.White)
                            }
                            Text("TAMBAH", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Paksa landscape saat SAO World terbuka; kembali bebas setelah ditutup. */
@Composable
private fun WorldOrientation(landscape: Boolean, rotation: Int) {
    val activity = LocalContext.current as? Activity
    DisposableEffect(landscape, rotation) {
        activity?.requestedOrientation = when {
            landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            rotation == 2 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            rotation == 1 -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            // HP berdiri = potret, ditidurkan = landscape (sensor, termasuk saat kunci rotasi aktif)
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
        onDispose { }
    }
}


/**
 * Layar utama gaya sarang lebah: hanya 1 tombol Home bulat.
 * Ketuk → ikon muncul dari bawah tersusun heksagonal.
 * Sentuh & tahan ikon → mode atur: ikon bergetar, langsung seret ke posisi mana pun lalu lepas.
 * Ketuk ikon saat mode atur → opsi (lepas dari layar utama). Ketuk area kosong / tombol Home → selesai.
 */
@Composable
private fun HoneycombHome(
    apps: List<AppInfo>,
    iconScale: Float,
    style: com.aincrad.launcher.data.settings.HomeStyle,
    onClick: (AppInfo) -> Unit,
    onLongClick: (AppInfo) -> Unit,
    onAdd: () -> Unit,
    onReorder: (List<AppInfo>) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onRemove: (AppInfo) -> Unit,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
) {
    val colors = SaoTheme.colors
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var open by rememberUpdatedHoist(open, onOpenChange)
    var editing by rememberUpdatedHoist(editing, onEditingChange)
    var dragKey by remember { mutableStateOf<String?>(null) }
    // Pusat ikon yang diseret, dalam koordinat isi panel (ikut bergulir)
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    // Letak tiap slot dibaca langsung dari layout, jadi tetap benar setelah animasi buka panel
    val slots = remember { HashMap<Int, LayoutCoordinates>() }
    var content by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var layoutTick by remember { mutableIntStateOf(0) }
    // Urutan lokal saat menyeret (agar ikon lain bergeser langsung)
    var order by remember { mutableStateOf(apps) }
    LaunchedEffect(apps) { if (dragKey == null) order = apps }
    val latestApps by rememberUpdatedState(apps)
    val latestReorder by rememberUpdatedState(onReorder)
    val latestSound by rememberUpdatedState(onPlaySound)
    val hiveScroll = rememberScrollState()

    fun slotBounds(i: Int): Rect? {
        val box = content?.takeIf { it.isAttached } ?: return null
        val slot = slots[i]?.takeIf { it.isAttached } ?: return null
        return box.localBoundingBoxOf(slot, clipBounds = false)
    }

    /** Pindahkan ikon yang diseret ke slot terdekat; ikon lain bergeser. */
    fun retarget() {
        val from = order.indexOfFirst { it.key == dragKey }
        if (from < 0) return
        val to = order.indices.minByOrNull { i -> slotBounds(i)?.let { (it.center - dragPos).getDistance() } ?: Float.MAX_VALUE } ?: return
        if (to != from) order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    // Seret dekat tepi atas/bawah → daftar bergulir sendiri
    LaunchedEffect(dragKey) {
        if (dragKey == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val h = hiveScroll.viewportSize.toFloat()
            val y = dragPos.y - hiveScroll.value
            val edge = h * 0.14f
            val step = when {
                h <= 0f || hiveScroll.maxValue == 0 -> 0f
                y < edge -> -(edge - y).coerceAtMost(edge) / edge * 16f
                y > h - edge -> (y - (h - edge)).coerceAtMost(edge) / edge * 16f
                else -> 0f
            }
            if (step != 0f) {
                val moved = hiveScroll.scrollBy(step)
                if (moved != 0f) { dragPos += Offset(0f, moved); retarget() }
            }
        }
    }
    val cell = (54f * iconScale).dp
    val gap = 8.dp
    val wiggle = rememberInfiniteTransition(label = "wiggle")
    val angle by wiggle.animateFloat(-3f, 3f, infiniteRepeatable(tween(140), RepeatMode.Reverse), label = "ang")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(
            visible = open,
            enter = androidx.compose.animation.slideInVertically(spring(dampingRatio = 0.72f, stiffness = 380f)) { it / 2 } +
                androidx.compose.animation.scaleIn(spring(dampingRatio = 0.7f, stiffness = 380f), initialScale = 0.6f) + fadeIn(tween(220)),
            exit = androidx.compose.animation.slideOutVertically(tween(180)) { it / 2 } + androidx.compose.animation.scaleOut(tween(180), targetScale = 0.7f) + fadeOut(tween(160)),
        ) {
            val cells: List<AppInfo?> = if (editing) order else order + null
            val rows = buildList {
                var i = 0; var r = 0
                while (i < cells.size) { val n = if (r % 2 == 0) style.columns else style.columns - 1; add(cells.subList(i, minOf(cells.size, i + n))); i += n; r++ }
            }
            val shape = when (style.iconShape) {
                1 -> HexShape
                2 -> RoundedCornerShape(30)
                3 -> RoundedCornerShape(12)
                else -> CircleShape
            }
            val labelStyle = SaoTypography.itemCaption.copy(
                fontFamily = com.aincrad.launcher.ui.components.HomeFonts.getOrNull(style.labelFont)?.second ?: com.aincrad.launcher.ui.theme.Rajdhani,
                fontSize = style.labelSize.sp,
            )
            val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.62f).dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .heightIn(max = maxH)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black.copy(alpha = style.panelAlpha))
                    .border(1.dp, (if (editing) Color(0xFFFFD54F) else colors.hudBarBorder).copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                    .pointerInput(editing) { detectTapGestures { if (editing) editing = false } }
                    .verticalScroll(hiveScroll, enabled = dragKey == null)
                    .onGloballyPositioned { content = it }
                    // Gesture dipasang di panel, bukan di tiap ikon: ikon berpindah slot saat diseret,
                    // dan gesture milik slot akan terputus di tengah jalan.
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val i = order.indices.firstOrNull { slotBounds(it)?.contains(down.position) == true } ?: return@awaitEachGesture
                            val app = order[i]
                            // Mode atur: langsung seret. Mode biasa: tahan dulu.
                            val start = if (editing) awaitTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                            else awaitLongPressOrCancellation(down.id)
                            if (start == null) return@awaitEachGesture
                            val from = order.indexOfFirst { it.key == app.key }
                            val center = slotBounds(from)?.center ?: return@awaitEachGesture
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            latestSound(SaoSfx.CLICK)
                            dragPos = center + (start.position - down.position)
                            dragKey = app.key
                            editing = true
                            var dropped = false
                            try {
                                dropped = drag(start.id) { c ->
                                    dragPos += c.positionChange()
                                    c.consume()
                                    retarget()
                                }
                            } finally {
                                dragKey = null
                                if (!dropped) order = latestApps
                                else if (order.map { it.key } != latestApps.map { it.key }) latestReorder(order)
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (editing) Text(
                    "Seret ikon ke posisi baru · ketuk area kosong untuk selesai", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
                rows.forEachIndexed { ri, row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        modifier = Modifier.zIndex(if (dragKey != null && row.any { it?.key == dragKey }) 10f else 0f),
                    ) {
                        row.forEachIndexed { ci, app ->
                            val index = rows.take(ri).sumOf { it.size } + ci
                            var shown by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) { kotlinx.coroutines.delay(25L * minOf(index, 16)); shown = true }
                            val sc by animateFloatAsState(if (shown) 1f else 0.3f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "hc")
                            val key = app?.key
                            val isDragged = key != null && key == dragKey
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(cell + 10.dp)
                                    .zIndex(if (isDragged) 10f else 0f)
                                    .onGloballyPositioned { c ->
                                        slots[index] = c
                                        if (dragKey != null) layoutTick++
                                    }
                                    .graphicsLayer {
                                        val k = if (isDragged) 1.18f else sc
                                        scaleX = k; scaleY = k; alpha = sc
                                        rotationZ = if (editing && !isDragged && app != null) angle * (if (index % 2 == 0) 1 else -1) else 0f
                                        if (isDragged && layoutTick >= 0) slotBounds(index)?.let {
                                            translationX = dragPos.x - it.center.x
                                            translationY = dragPos.y - it.center.y
                                        }
                                    },
                            ) {
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .size(cell)
                                            .clip(shape)
                                            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), colors.accent.copy(alpha = 0.35f))))
                                            .border(if (style.iconRing || editing) 2.dp else 0.dp, if (editing) Color(0xFFFFD54F) else if (style.iconRing) colors.hudBarBorder else Color.Transparent, shape)
                                            .pointerInput(app, editing) {
                                                detectTapGestures(onTap = {
                                                    when {
                                                        app == null -> onAdd()
                                                        editing -> onLongClick(app)
                                                        else -> { open = false; onClick(app) }
                                                    }
                                                })
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (app != null) Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(cell * (if (style.iconRing) 0.72f else 0.86f)).clip(shape))
                                        else Icon(Icons.Filled.Add, contentDescription = "Tambah", tint = colors.accent)
                                    }
                                    // Mode edit: tombol × di pojok kanan atas untuk menghapus dari Home
                                    if (editing && app != null && !isDragged) Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(4.dp, (-4).dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE53935))
                                            .border(1.5.dp, Color.White, CircleShape)
                                            .clickable { onRemove(app) },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Close, contentDescription = "Hapus", tint = Color.White, modifier = Modifier.size(15.dp)) }
                                }
                                if (style.showLabels) {
                                    Text(app?.label ?: "TAMBAH", style = labelStyle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val rot by animateFloatAsState(if (open) 45f else 0f, spring(dampingRatio = 0.6f, stiffness = 400f), label = "homeRot")
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.9f), colors.accent.copy(alpha = 0.35f))))
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                .clickable {
                    onPlaySound(if (open) SaoSfx.CLICK else SaoSfx.MENU_OPEN)
                    if (editing) editing = false else { open = !open }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (editing) Icons.Filled.Check else if (open) Icons.Filled.Add else Icons.Filled.Home,
                contentDescription = "Home",
                tint = Color.White,
                modifier = Modifier.size(30.dp).graphicsLayer { rotationZ = if (editing) 0f else rot },
            )
        }
    }
}

/** Delegasi var ke state milik induk (agar "ketuk di luar" bisa menutup menu). */
private class Hoisted<T>(var value: T, var set: (T) -> Unit) {
    operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): T = value
    operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, v: T) { value = v; set(v) }
}

@Composable
private fun <T> rememberUpdatedHoist(value: T, set: (T) -> Unit): Hoisted<T> {
    val h = remember { Hoisted(value, set) }
    h.value = value; h.set = set
    return h
}

/** Bentuk heksagon untuk ikon. */
private val HexShape = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val w = size.width; val h = size.height
    moveTo(w * 0.5f, 0f); lineTo(w, h * 0.25f); lineTo(w, h * 0.75f); lineTo(w * 0.5f, h); lineTo(0f, h * 0.75f); lineTo(0f, h * 0.25f); close()
}


/** Status sentuhan widget agar gesture layar utama tidak ikut terpicu. */
private class WidgetGuard {
    @Volatile var touching = false
    @Volatile var lastDown = 0L
    @Volatile var editing = false
    @Volatile var dragFromWidget = false
    fun down() { touching = true; lastDown = System.currentTimeMillis() }
    fun up() { touching = false }
    fun blocked() = touching || editing || System.currentTimeMillis() - lastDown < 650
}


/** Widget layar utama yang bisa digeser, diubah ukuran, dan diratakan kiri/tengah/kanan. Posisi disimpan sebagai fraksi layar. */
@Composable
private fun EditableWidget(
    fx: Float, fy: Float, defX: Float, defY: Float, scale0: Float,
    wPx: Float, hPx: Float, edgePx: Float, alpha: Float,
    guard: WidgetGuard, accent: Color,
    onSound: () -> Unit,
    boxW0: Float = 0f,
    boxH0: Float = 0f,
    onSave: (Float, Float, Float, Float, Float) -> Unit,
    onTap: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    content: @Composable (Float) -> Unit,
) {
    val dens = LocalDensity.current
    var editing by remember { mutableStateOf(false) }
    var pos by remember(fx, fy, wPx, hPx) { mutableStateOf(Offset(if (fx < 0f) defX else fx * wPx, if (fy < 0f) defY else fy * hPx)) }
    var scale by remember(scale0) { mutableFloatStateOf(scale0) }
    var boxW by remember(boxW0) { mutableFloatStateOf(boxW0) }
    var boxH by remember(boxH0) { mutableFloatStateOf(boxH0) }
    var w by remember { mutableFloatStateOf(0f) }
    var cw by remember { mutableFloatStateOf(0f) }
    var ch by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(editing) { guard.editing = editing }
    fun save() {
        editing = false
        onSave((pos.x / wPx).coerceIn(0f, 0.95f), (pos.y / hPx).coerceIn(0f, 0.92f), scale, boxW, boxH)
    }
    Box(Modifier.fillMaxSize()) {
        if (editing) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { save() } }.background(Color.Black.copy(alpha = 0.25f)))
        Box(
            Modifier
                .offset {
                    // letak bawaan: di layar sempit digeser masuk supaya teksnya tidak terpotong
                    val x = if (fx < 0f && !editing && w > 0f) minOf(pos.x, wPx - w - edgePx).coerceAtLeast(0f) else pos.x
                    androidx.compose.ui.unit.IntOffset(x.toInt(), pos.y.toInt())
                }
                .onSizeChanged { w = it.width.toFloat() }
                .graphicsLayer { this.alpha = alpha }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        guard.down()
                        do {
                            val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        } while (e.changes.any { it.pressed })
                        guard.up()
                    }
                }
                .pointerInput(editing, onTap != null) {
                    if (!editing && onTap != null) detectTapGestures { onTap() }
                }
                .pointerInput(editing) {
                    if (editing) detectDragGestures { ch, d -> ch.consume(); pos += d }
                    else detectDragGesturesAfterLongPress(
                        onDragStart = { editing = true; onSound() },
                        onDrag = { ch, d -> ch.consume(); pos += d },
                        onDragEnd = { },
                    )
                }
                .then(if (editing) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp)).padding(6.dp) else Modifier),
        ) {
            Box(
                Modifier
                    .sizeIn(minWidth = boxW.dp, minHeight = boxH.dp)
                    .onSizeChanged { with(dens) { cw = it.width.toDp().value; ch = it.height.toDp().value } },
                propagateMinConstraints = true,
            ) { content(scale) }
            if (editing) {
                // Tarik tengah sisi kanan = lebar, tengah sisi bawah = tinggi.
                Box(
                    Modifier.align(Alignment.CenterEnd).offset(14.dp, 0.dp).size(width = 16.dp, height = 40.dp).clip(RoundedCornerShape(8.dp)).background(accent)
                        .pointerInput(Unit) { detectDragGestures { c, d -> c.consume(); boxW = ((if (boxW > 0f) boxW else cw) + d.x / density).coerceIn(40f, wPx / density) } },
                    contentAlignment = Alignment.Center,
                ) { Text("↔", color = Color.White, style = SaoTypography.itemCaption) }
                Box(
                    Modifier.align(Alignment.BottomCenter).offset(0.dp, 14.dp).size(width = 40.dp, height = 16.dp).clip(RoundedCornerShape(8.dp)).background(accent)
                        .pointerInput(Unit) { detectDragGestures { c, d -> c.consume(); boxH = ((if (boxH > 0f) boxH else ch) + d.y / density).coerceIn(30f, hPx / density) } },
                    contentAlignment = Alignment.Center,
                ) { Text("↕", color = Color.White, style = SaoTypography.itemCaption) }
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(12.dp, 12.dp).size(30.dp).clip(CircleShape).background(accent)
                        .pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); scale = (scale + (d.x + d.y) / 600f).coerceIn(0.5f, 2.4f) } },
                    contentAlignment = Alignment.Center,
                ) { Text("⤡", color = Color.White, style = SaoTypography.chip) }
                Box(
                    Modifier.align(Alignment.TopEnd).offset(12.dp, (-12).dp).size(30.dp).clip(CircleShape).background(Color(0xFF66BB6A))
                        .clickable { onSound(); save() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, contentDescription = "Selesai", tint = Color.White, modifier = Modifier.size(18.dp)) }
                if (onSettings != null) Box(
                    Modifier.align(Alignment.TopStart).offset((-12).dp, (-12).dp).size(30.dp).clip(CircleShape).background(accent)
                        .clickable { onSound(); save(); onSettings() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Settings, contentDescription = "Pengaturan widget", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }
        if (editing) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Geser widget · ⤡ ukuran · ↔ ↕ tarik lebar/tinggi · ⚙ pengaturan · ketuk ✓ atau area kosong untuk simpan",
                    style = SaoTypography.itemCaption, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 14.dp, vertical = 8.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "RATA KIRI" to { pos = Offset(edgePx, pos.y) },
                        "TENGAH" to { pos = Offset((wPx - w) / 2f, pos.y) },
                        "RATA KANAN" to { pos = Offset(wPx - w - edgePx, pos.y) },
                        "UKURAN ASLI" to { boxW = 0f; boxH = 0f; scale = 1f },
                    ).forEach { (t, f) ->
                        Text(t, style = SaoTypography.chip, color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.85f)).clickable { onSound(); f() }.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}
