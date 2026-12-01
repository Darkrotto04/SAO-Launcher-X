package com.aincrad.launcher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.AppCategoryDef
import com.aincrad.launcher.domain.model.BuiltInCategories
import com.aincrad.launcher.domain.model.AppInfo
import com.aincrad.launcher.domain.model.QuickSkill
import com.aincrad.launcher.domain.model.QuickSkillState
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.delay

private val PanelShape = RoundedCornerShape(6.dp)
private val ItemShape = RoundedCornerShape(4.dp)

// ---------------------------------------------------------------------------
// Host: transisi slide + fade antar sub-menu
// ---------------------------------------------------------------------------

/**
 * Menampilkan panel untuk [category] dengan transisi slide + fade (150-250 ms).
 * [SaoSfx.PANEL_SLIDE] diputar setiap kali kategori berganti ke non-null.
 */
@Composable
fun SaoSubMenuHost(
    category: SaoMenuCategory?,
    onPlaySound: (SaoSfx) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (SaoMenuCategory) -> Unit,
) {
    LaunchedEffect(category) {
        if (category != null) onPlaySound(SaoSfx.PANEL_SLIDE)
    }
    AnimatedContent(
        targetState = category,
        modifier = modifier,
        transitionSpec = {
            val from = initialState
            val to = targetState
            when {
                // Buka pertama: panel "terbentang" dari penunjuk (kiri), ala jendela SAO.
                from == null && to != null ->
                    (scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.6f, transformOrigin = TransformOrigin(0f, 0.5f)) +
                        expandVertically(tween(260, easing = FastOutSlowInEasing), expandFrom = Alignment.CenterVertically) +
                        fadeIn(tween(180))) togetherWith fadeOut(tween(90))
                // Tutup: menyusut kembali ke penunjuk.
                to == null ->
                    fadeIn(tween(1)) togetherWith
                        (scaleOut(tween(160), targetScale = 0.7f, transformOrigin = TransformOrigin(0f, 0.5f)) + fadeOut(tween(150)))
                // Pindah kategori: geser vertikal searah urutan tombol.
                else -> {
                    val down = (to?.ordinal ?: 0) > (from?.ordinal ?: 0)
                    (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { h -> if (down) h / 5 else -h / 5 } +
                        fadeIn(tween(200, delayMillis = 40))) togetherWith
                        (slideOutVertically(tween(180)) { h -> if (down) -h / 6 else h / 6 } + fadeOut(tween(140)))
                }
            }.using(SizeTransform(clip = false))
        },
        label = "saoSubMenu",
    ) { target ->
        if (target != null) {
            content(target)
        } else {
            Spacer(Modifier.size(0.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Bingkai panel frosted glass
// ---------------------------------------------------------------------------

@Composable
fun SaoPanelFrame(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = modifier
            .drawBehind {
                // Cahaya luar tipis di tepi panel.
                val spread = 3.dp.toPx()
                drawRoundRect(
                    color = colors.panelGlow,
                    topLeft = Offset(-spread, -spread),
                    size = Size(size.width + spread * 2f, size.height + spread * 2f),
                    cornerRadius = CornerRadius(9.dp.toPx()),
                    style = Stroke(width = spread * 2f),
                )
            }
            .clip(PanelShape)
            .background(Brush.verticalGradient(listOf(colors.panelBackground, colors.panelBackgroundAlt)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(colors.panelBorder, colors.panelBorder.copy(alpha = 0.35f))),
                shape = PanelShape,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = title.uppercase(),
                style = SaoTypography.panelTitle,
                color = colors.textPrimary,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            headerTrailing?.invoke(this)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.35f), Color.Transparent)),
                ),
        )
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f, fill = false).saoFadingEdges().padding(vertical = 5.dp)) {
            content()
        }
    }
}

/** Tepi atas/bawah memudar (efek daftar SAO): konten seolah menghilang di ujung panel. */
fun Modifier.saoFadingEdges(edge: Dp = 14.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val e = edge.toPx().coerceAtMost(size.height / 4f)
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = e),
            size = Size(size.width, e),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - e, endY = size.height),
            topLeft = Offset(0f, size.height - e),
            size = Size(size.width, e),
            blendMode = BlendMode.DstIn,
        )
    }

// ---------------------------------------------------------------------------
// Animasi cascading item
// ---------------------------------------------------------------------------

/** Mengingat item mana yang sudah dianimasikan agar scroll tidak memicu ulang. */
@Stable
class SaoCascadeState {
    private val shown = HashSet<Any>()
    fun hasShown(key: Any): Boolean = key in shown
    fun markShown(key: Any) {
        shown += key
    }
}

@Composable
fun rememberSaoCascadeState(vararg keys: Any?): SaoCascadeState = remember(*keys) { SaoCascadeState() }

/** Item muncul berurutan: geser dari kanan + fade. Hanya 10 item pertama yang diberi jeda. */
@Composable
fun Modifier.saoCascadeItem(state: SaoCascadeState, itemKey: Any, index: Int): Modifier {
    val alreadyShown = remember(state, itemKey) { state.hasShown(itemKey) } || LocalInspectionMode.current
    val progress = remember(state, itemKey) { Animatable(if (alreadyShown) 1f else 0f) }
    LaunchedEffect(state, itemKey) {
        if (!alreadyShown) {
            state.markShown(itemKey)
            if (index < 10) delay(index * 30L)
            progress.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationX = (1f - p) * 36.dp.toPx()
    }
}

// ---------------------------------------------------------------------------
// Panel Inventory (App Drawer)
// ---------------------------------------------------------------------------

/**
 * @param apps daftar aplikasi yang SUDAH difilter oleh ViewModel (kategori + query).
 */
@Composable
fun SaoInventoryPanel(
    apps: List<AppInfo>,
    query: String,
    onQueryChange: (String) -> Unit,
    tabs: List<AppCategoryDef>,
    selectedTab: String,
    onTabSelect: (String) -> Unit,
    categoryNames: Map<String, String>,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Items",
    subtitle: String? = null,
    searchFocusRequester: FocusRequester? = null,
    recentNeedsPermission: Boolean = false,
    onGrantUsageAccess: () -> Unit = {},
) {
    val colors = SaoTheme.colors
    val cascade = rememberSaoCascadeState(selectedTab, query)
    val listState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    LaunchedEffect(selectedTab, query) {
        listState.scrollToItem(0)
    }

    SaoPanelFrame(
        title = title,
        icon = SaoMenuCategory.INVENTORY.icon,
        modifier = modifier,
        headerTrailing = {
            Text(
                text = "${apps.size} ITEMS",
                style = SaoTypography.itemCaption,
                color = colors.textSecondary,
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = "Atur kategori",
                tint = colors.accent,
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        onPlaySound(SaoSfx.CLICK)
                        onManageCategories()
                    }
                    .padding(3.dp),
            )
        },
    ) {
        if (subtitle != null) {
            Text(text = subtitle, style = SaoTypography.itemCaption, color = colors.accent)
            Spacer(Modifier.height(6.dp))
        }
        InventorySearchField(
            query = query,
            onQueryChange = onQueryChange,
            focusRequester = searchFocusRequester,
            onSubmit = {
                apps.firstOrNull()?.let {
                    onPlaySound(SaoSfx.CLICK)
                    onAppClick(it)
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        InventoryTabs(
            tabs = tabs,
            selected = selectedTab,
            onSelect = {
                if (it != selectedTab) {
                    onPlaySound(SaoSfx.CLICK)
                    onTabSelect(it)
                }
            },
        )
        Spacer(Modifier.height(8.dp))

        if (selectedTab == BuiltInCategories.RECENT && recentNeedsPermission) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ItemShape)
                    .background(colors.fieldBackground)
                    .clickable {
                        onPlaySound(SaoSfx.CLICK)
                        onGrantUsageAccess()
                    }
                    .padding(12.dp),
            ) {
                Text("IZINKAN USAGE ACCESS", style = SaoTypography.chip, color = colors.accent)
                Text(
                    "Recent Apps butuh izin Usage Access. Ketuk, cari SAO Launcher X, lalu aktifkan.",
                    style = SaoTypography.itemCaption,
                    color = colors.textSecondary,
                )
            }
        } else if (apps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (query.isBlank()) "Inventory kosong." else "Item \"$query\" tidak ditemukan.",
                    style = SaoTypography.itemTitle,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 4.dp),
            ) {
                items(count = apps.size, key = { apps[it].key }) { index ->
                    val app = apps[index]
                    InventoryTile(
                        app = app,
                        modifier = Modifier.saoCascadeItem(cascade, app.key, index),
                        onClick = {
                            onPlaySound(SaoSfx.CLICK)
                            onAppClick(app)
                        },
                        onLongClick = {
                            onPlaySound(SaoSfx.CLICK)
                            onAppLongClick(app)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InventorySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val colors = SaoTheme.colors
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = SaoTypography.field.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSubmit()
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ItemShape)
                    .background(colors.fieldBackground)
                    .border(1.dp, colors.accent.copy(alpha = 0.45f), ItemShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(text = "Search items…", style = SaoTypography.field, color = colors.textSecondary)
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onQueryChange("") },
                    )
                }
            }
        },
    )
}

@Composable
private fun InventoryTabs(tabs: List<AppCategoryDef>, selected: String, onSelect: (String) -> Unit) {
    val colors = SaoTheme.colors
    val rowState = rememberLazyListState()
    LaunchedEffect(selected, tabs.size) {
        val index = tabs.indexOfFirst { it.id == selected }
        if (index >= 0) rowState.animateScrollToItem(index)
    }
    LazyRow(
        state = rowState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(tabs, key = { it.id }) { tab ->
            val isSelected = tab.id == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.accent else colors.fieldBackground,
                animationSpec = tween(180),
                label = "tabBg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.textOnAccent else colors.textSecondary,
                animationSpec = tween(180),
                label = "tabFg",
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(1.dp, colors.accent.copy(alpha = if (isSelected) 0f else 0.4f), RoundedCornerShape(50))
                    .clickable { onSelect(tab.id) }
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = tab.name.uppercase(), style = SaoTypography.chip, color = fg, maxLines = 1)
            }
        }
    }
}

/** Kotak aplikasi 3 kolom, gaya sama dengan slot Sword Skills. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InventoryTile(
    app: AppInfo,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(ItemShape)
            .background(colors.fieldBackground)
            .border(1.dp, colors.accent.copy(alpha = 0.5f), ItemShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            style = SaoTypography.itemCaption,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Suppress("unused")
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InventoryItemRow(
    app: AppInfo,
    categoryName: String,
    showDivider: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ItemShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = SaoTypography.itemTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = categoryName.uppercase(),
                    style = SaoTypography.itemCaption,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.accent.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp)
                    .height(1.dp)
                    .background(colors.separator),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Panel Skills (Quick Actions + Favorite "Sword Skills")
// ---------------------------------------------------------------------------

val QuickSkill.icon: ImageVector
    get() = when (this) {
        QuickSkill.WIFI -> Icons.Filled.Wifi
        QuickSkill.BLUETOOTH -> Icons.Filled.Bluetooth
        QuickSkill.FLASHLIGHT -> Icons.Filled.FlashlightOn
        QuickSkill.CAMERA -> Icons.Filled.PhotoCamera
        QuickSkill.CALCULATOR -> Icons.Filled.Calculate
        QuickSkill.MUSIC -> Icons.Filled.MusicNote
    }

/**
 * @param favorites aplikasi favorit; index = nomor slot (tanpa batas).
 *                  Gunakan null untuk slot kosong di tengah.
 */
@Composable
fun SaoSkillsPanel(
    skills: List<QuickSkillState>,
    favorites: List<AppInfo?>,
    onSkillClick: (QuickSkill) -> Unit,
    onFavoriteClick: (AppInfo) -> Unit,
    onFavoriteLongClick: (slot: Int, app: AppInfo) -> Unit,
    onEmptySlotClick: (slot: Int) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    modifier: Modifier = Modifier,
    minFavoriteSlots: Int = 6,
) {
    val colors = SaoTheme.colors
    val cascade = rememberSaoCascadeState(Unit)
    val usedSlots = favorites.count { it != null }
    // Tanpa batas: selalu sisakan minimal satu slot kosong, dibulatkan ke baris 3 kolom.
    val totalSlots = maxOf(minFavoriteSlots, ((favorites.size + 1 + 2) / 3) * 3)

    SaoPanelFrame(
        title = "Skills",
        icon = SaoMenuCategory.SKILLS.icon,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionLabel(text = "Quick Skills")
            Spacer(Modifier.height(6.dp))
            skills.chunked(3).forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEachIndexed { colIndex, state ->
                        SkillTile(
                            state = state,
                            modifier = Modifier
                                .weight(1f)
                                .saoCascadeItem(cascade, "skill_${state.skill.name}", rowIndex * 3 + colIndex),
                            onClick = {
                                onPlaySound(SaoSfx.CLICK)
                                onSkillClick(state.skill)
                            },
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(text = "Sword Skills", modifier = Modifier.weight(1f))
                Text(text = "$usedSlots", style = SaoTypography.itemCaption, color = colors.textSecondary)
            }
            Spacer(Modifier.height(6.dp))
            (0 until totalSlots).chunked(3).forEach { slotRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    slotRow.forEach { slot ->
                        val app = favorites.getOrNull(slot)
                        FavoriteSlot(
                            slot = slot,
                            app = app,
                            modifier = Modifier
                                .weight(1f)
                                .saoCascadeItem(cascade, "slot_$slot", 6 + slot),
                            onClick = {
                                onPlaySound(SaoSfx.CLICK)
                                if (app != null) onFavoriteClick(app) else onEmptySlotClick(slot)
                            },
                            onLongClick = {
                                if (app != null) {
                                    onPlaySound(SaoSfx.CLICK)
                                    onFavoriteLongClick(slot, app)
                                }
                            },
                        )
                    }
                    repeat(3 - slotRow.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val colors = SaoTheme.colors
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 12.dp)
                .background(colors.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(text = text.uppercase(), style = SaoTypography.sectionLabel, color = colors.textSecondary)
    }
}

@Composable
private fun SkillTile(
    state: QuickSkillState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    val active = state.skill.isToggle && state.isActive
    val bg by animateColorAsState(
        targetValue = if (active) colors.accent else colors.fieldBackground,
        animationSpec = tween(180),
        label = "skillBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            !state.isAvailable -> colors.textSecondary.copy(alpha = 0.5f)
            active -> colors.textOnAccent
            else -> colors.textPrimary
        },
        animationSpec = tween(180),
        label = "skillFg",
    )
    val statusText = when {
        !state.isAvailable -> "N/A"
        !state.skill.isToggle -> "USE"
        state.isActive -> "ON"
        else -> "OFF"
    }

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(ItemShape)
            .background(bg)
            .border(1.dp, colors.accent.copy(alpha = if (active) 0.9f else 0.35f), ItemShape)
            .clickable(enabled = state.isAvailable, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(imageVector = state.skill.icon, contentDescription = state.skill.label, tint = fg, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(text = state.skill.label.uppercase(), style = SaoTypography.chip, color = fg, maxLines = 1)
        Text(text = statusText, style = SaoTypography.itemCaption, color = fg.copy(alpha = 0.75f), maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteSlot(
    slot: Int,
    app: AppInfo?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    val borderModifier = if (app == null) {
        Modifier.drawBehind {
            val stroke = 1.dp.toPx()
            drawRoundRect(
                color = colors.accent.copy(alpha = 0.55f),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
            )
        }
    } else {
        Modifier.border(1.dp, colors.accent.copy(alpha = 0.5f), ItemShape)
    }

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(ItemShape)
            .background(colors.fieldBackground)
            .then(borderModifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (app != null) {
            Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = app.label,
                style = SaoTypography.itemCaption,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(Icons.Filled.Add, contentDescription = "Slot ${slot + 1} kosong", tint = colors.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(2.dp))
            Text(text = "SLOT ${slot + 1}", style = SaoTypography.itemCaption, color = colors.textSecondary, maxLines = 1)
        }
    }
}
