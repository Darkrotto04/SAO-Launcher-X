package com.aincrad.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.formatAmount
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.Rarity
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private val CardShape = RoundedCornerShape(6.dp)
private val CellShape = RoundedCornerShape(4.dp)

fun Rarity.color(): Color = when (this) {
    Rarity.COMMON -> Color(0xFF9E9E9E)
    Rarity.RARE -> Color(0xFF29B6F6)
    Rarity.EPIC -> Color(0xFFAB47BC)
    Rarity.LEGENDARY -> Color(0xFFFF9800)
    Rarity.MYTH -> Color(0xFFFF5252)
    Rarity.GOD -> Color(0xFFFFF59D)
}

/**
 * Jendela Character Status ala SAO: figur + slot equipment, level/EXP/Col,
 * 6 stat dengan alokasi poin, dan pemilihan equipment.
 */
@Composable
fun SaoCharacterDialog(
    visible: Boolean,
    character: CharacterState,
    playerName: String,
    onDismiss: () -> Unit,
    onAllocateStat: (StatType) -> Unit,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onClaimDaily: () -> Unit,
    onEditAvatar: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onOptimize: () -> Unit = {},
    playerId: String = "",
    onRename: ((String) -> Unit)? = null,
) {
    if (!visible) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FullScreenDialogWindow()
        CharacterContent(
            character = character,
            playerName = playerName,
            playerId = playerId,
            onRename = onRename,
            onClose = {
                onPlaySound(SaoSfx.CLICK)
                onDismiss()
            },
            onAllocateStat = {
                onPlaySound(SaoSfx.CLICK)
                onAllocateStat(it)
            },
            onEquip = {
                onPlaySound(SaoSfx.CLICK)
                onEquip(it)
            },
            onUnequip = {
                onPlaySound(SaoSfx.CLICK)
                onUnequip(it)
            },
            onClaimDaily = {
                onPlaySound(SaoSfx.CLICK)
                onClaimDaily()
            },
            onEditAvatar = {
                onPlaySound(SaoSfx.CLICK)
                onEditAvatar()
            },
            onShown = { onPlaySound(SaoSfx.MENU_OPEN) },
            onOptimize = {
                onPlaySound(SaoSfx.ALERT)
                onOptimize()
            },
        )
    }
}

/**
 * Jendela dialog memenuhi layar penuh. Tanpa ini HyperOS menggeser isi dialog ke bawah sejauh status bar
 * sehingga tombol paling bawah terpotong di posisi mendatar.
 */
@Composable
internal fun FullScreenDialogWindow() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val w = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        w.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, android.view.WindowManager.LayoutParams.MATCH_PARENT)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            w.attributes = w.attributes.apply {
                layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
        androidx.core.view.WindowInsetsControllerCompat(w, view).apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** Nama atribut lengkap (tanpa kode huruf). */
fun StatType.displayName(): String = when (this) {
    StatType.STR -> "Kekuatan"
    StatType.AGI -> "Kelincahan"
    StatType.VIT -> "Vitalitas"
    StatType.INT -> "Kecerdasan"
    StatType.DEX -> "Ketangkasan"
    StatType.LUK -> "Keberuntungan"
}

fun StatType.effect(): String = when (this) {
    StatType.STR -> "Serangan fisik"
    StatType.AGI -> "Kecepatan & menghindar"
    StatType.VIT -> "HP & pertahanan"
    StatType.INT -> "MP & sihir"
    StatType.DEX -> "Peluang kritikal"
    StatType.LUK -> "Drop item langka"
}

fun StatType.icon(): ImageVector = when (this) {
    StatType.STR -> Icons.Filled.FitnessCenter
    StatType.AGI -> Icons.AutoMirrored.Filled.DirectionsRun
    StatType.VIT -> Icons.Filled.Favorite
    StatType.INT -> Icons.Filled.Psychology
    StatType.DEX -> Icons.Filled.GpsFixed
    StatType.LUK -> Icons.Filled.Casino
}

private fun StatType.tint(): Color = when (this) {
    StatType.STR -> Color(0xFFFF7043)
    StatType.AGI -> Color(0xFF26C6DA)
    StatType.VIT -> Color(0xFF66BB6A)
    StatType.INT -> Color(0xFF7E57C2)
    StatType.DEX -> Color(0xFFFFCA28)
    StatType.LUK -> Color(0xFFEC407A)
}

fun EquipSlot.displayName(): String = when (this) {
    EquipSlot.HEAD -> "Kepala"
    EquipSlot.WEAPON -> "Senjata"
    EquipSlot.ARMOR -> "Zirah"
    EquipSlot.SHIELD -> "Perisai"
    EquipSlot.ACCESSORY -> "Kalung"
    EquipSlot.PAULDRON -> "Pelindung Bahu"
    EquipSlot.GLOVES -> "Sarung Tangan"
    EquipSlot.EARRING -> "Anting"
    EquipSlot.RING -> "Cincin"
    EquipSlot.RING2 -> "Cincin 2"
    EquipSlot.WINGS -> "Sayap"
    EquipSlot.BOOTS -> "Sepatu"
}

private fun EquipSlot.icon(): ImageVector = when (this) {
    EquipSlot.HEAD -> Icons.Filled.Face
    EquipSlot.WEAPON -> Icons.Filled.Hardware
    EquipSlot.ARMOR -> Icons.Filled.Checkroom
    EquipSlot.SHIELD -> Icons.Filled.Shield
    EquipSlot.ACCESSORY, EquipSlot.EARRING, EquipSlot.RING, EquipSlot.RING2 -> Icons.Filled.Diamond
    EquipSlot.PAULDRON, EquipSlot.GLOVES -> Icons.Filled.Shield
    EquipSlot.WINGS -> Icons.Filled.AutoAwesome
    EquipSlot.BOOTS -> Icons.AutoMirrored.Filled.DirectionsWalk
}

private enum class StatusSection(val title: String, val icon: ImageVector) {
    ATTR("Atribut", Icons.Filled.AutoAwesome),
    COMBAT("Statistik Tempur", Icons.Filled.Bolt),
    GEAR("Perlengkapan", Icons.Filled.Shield),
    BUFF("Buff Aktif", Icons.Filled.Star),
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CharacterContent(
    character: CharacterState,
    playerName: String,
    onClose: () -> Unit,
    onAllocateStat: (StatType) -> Unit,
    onEquip: (String) -> Unit,
    onUnequip: (EquipSlot) -> Unit,
    onClaimDaily: () -> Unit,
    onEditAvatar: () -> Unit = {},
    onShown: () -> Unit = {},
    onOptimize: () -> Unit = {},
    playerId: String = "",
    onRename: ((String) -> Unit)? = null,
) {
    val colors = SaoTheme.colors
    var renaming by remember { mutableStateOf(false) }
    if (renaming && onRename != null) {
        var nm by remember { mutableStateOf(playerName) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Nama pemain") },
            text = {
                androidx.compose.material3.OutlinedTextField(nm, { nm = it.take(16) }, singleLine = true, label = { Text("Nama karakter di akun ini") })
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { if (nm.isNotBlank()) onRename(nm.trim()); renaming = false }) { Text("SIMPAN") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { renaming = false }) { Text("BATAL") } },
        )
    }
    val inPreview = LocalInspectionMode.current
    val appear = remember { Animatable(if (inPreview) 1f else 0f) }
    var openSlot by remember { mutableStateOf<EquipSlot?>(null) }
    var expanded by rememberSaveable { mutableStateOf(setOf(StatusSection.ATTR.name, StatusSection.GEAR.name)) }
    fun toggle(s: StatusSection) {
        expanded = if (s.name in expanded) expanded - s.name else expanded + s.name
    }

    LaunchedEffect(Unit) {
        onShown()
        appear.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 380f))
    }

    val card = if (colors.isDark) Color(0xB3161C25) else Color(0xE6FFFFFF)
    val glass = if (colors.isDark) Color(0xB30E1218) else Color(0xCCF3F5F8)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f) }
            .background(Brush.verticalGradient(listOf(lerp(colors.accent, Color(0xFF0B1424), 0.45f), Color(0xFF0B1424)))),
    ) {
        val wide = maxWidth > maxHeight
        // ----- Karakter setinggi layar di kiri: geser = putar, cubit = zoom -----
        com.aincrad.launcher.ui.world.Char3dStage(
            character.charClass, Modifier.fillMaxSize(), centerX = if (wide) 0.23f else 0.245f, glow = Color.White, sex = character.look.gender,
            fallback = { SaoAvatar(character.displayLook, Modifier.fillMaxHeight(0.6f), accent = colors.accent) },
        )
        Column(
            Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(colors.accent).clickable(onClick = onEditAvatar).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = colors.textOnAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ubah tampilan", style = SaoTypography.chip.copy(letterSpacing = 0.3.sp), color = colors.textOnAccent, maxLines = 1)
            }
            Text("Geser: putar · cubit: zoom", style = SaoTypography.itemCaption.copy(letterSpacing = 0.2.sp, fontSize = 10.sp), color = Color.White.copy(alpha = 0.7f), maxLines = 1)
        }

        // ----- Data & statistik di kanan -----
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(if (wide) maxWidth * 0.54f else maxWidth * 0.53f)
                .fillMaxHeight()
                .graphicsLayer { translationX = (1f - appear.value) * 80f }
                .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                .background(glass)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(colors.accent.copy(alpha = 0.9f), lerp(colors.accent, Color(0xFF0B1424), 0.65f))))
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(playerName, style = SaoTypography.panelTitle.copy(letterSpacing = 0.5.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (onRename != null) Icon(
                        Icons.Filled.Edit, contentDescription = "Ganti nama pemain", tint = Color.White,
                        modifier = Modifier.padding(start = 2.dp).size(28.dp).clip(CircleShape).clickable { renaming = true }.padding(6.dp),
                    )
                    Spacer(Modifier.weight(0.01f))
                    Icon(
                        Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White,
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.25f)).clickable(onClick = onClose).padding(7.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Pill("Level ${character.level}", Color.White, Color.Black.copy(alpha = 0.25f))
                    if (character.levelTier != com.aincrad.launcher.domain.model.LevelTier.NORMAL) {
                        Pill(character.levelTier.label, Color.Black, Color(character.levelTier.color))
                    }
                    Pill(character.race.label, Color.White, Color.White.copy(alpha = 0.18f))
                    Pill(character.className, Color.White, Color.White.copy(alpha = 0.18f))
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    Text("Pengalaman", style = SaoTypography.itemCaption.copy(letterSpacing = 0.5.sp), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                    Text("${(character.expFraction * 100).toInt()}%", style = SaoTypography.chip, color = Color.White)
                }
                Spacer(Modifier.height(3.dp))
                ProgressTrack(character.expFraction, Color.White, Color.Black.copy(alpha = 0.25f), 8.dp)
                Text(character.expLabel, style = SaoTypography.itemCaption.copy(letterSpacing = 0.5.sp), color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Currency(Icons.Filled.MonetizationOn, Color(0xFFFFD54F), formatAmount(character.col))
                    Currency(Icons.Filled.Diamond, Color(0xFF80DEEA), formatAmount(character.diamond))
                }
            }
            // Aksi cepat
            QuickAction(
                icon = Icons.Filled.CardGiftcard,
                title = if (character.dailyBonusClaimedToday) "Bonus diklaim" else "Bonus harian",
                subtitle = "+50 EXP · +100 Gold",
                highlight = !character.dailyBonusClaimedToday,
                enabled = !character.dailyBonusClaimedToday,
                card = card,
                modifier = Modifier.fillMaxWidth(),
                onClick = onClaimDaily,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Detail karakter", style = SaoTypography.chip.copy(letterSpacing = 0.5.sp), color = colors.textSecondary, modifier = Modifier.weight(1f))
                val allOpen = expanded.size == StatusSection.entries.size
                Text(
                    if (allOpen) "Sembunyikan semua" else "Tampilkan semua",
                    style = SaoTypography.chip.copy(letterSpacing = 0.5.sp),
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { expanded = if (allOpen) emptySet() else StatusSection.entries.map { it.name }.toSet() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            // ----- Atribut -----
            Section(
                StatusSection.ATTR, StatusSection.ATTR.name in expanded, card, { toggle(StatusSection.ATTR) },
                trailing = if (character.statPoints > 0) (if (wide) "${character.statPoints} poin tersedia" else "+${character.statPoints}") else null,
            ) {
                StatType.entries.forEach { stat ->
                    AttributeRow(
                        stat = stat,
                        base = character.baseStats[stat] ?: 0,
                        bonus = character.bonusOf(stat),
                        canAdd = character.statPoints > 0,
                        onAdd = { onAllocateStat(stat) },
                    )
                }
                if (character.statPoints == 0) {
                    Text("Naik level untuk mendapat 3 poin atribut.", style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp), color = colors.textSecondary)
                }
            }

            // ----- Statistik tempur -----
            Section(StatusSection.COMBAT, StatusSection.COMBAT.name in expanded, card, { toggle(StatusSection.COMBAT) }) {
                val crit = 5 + character.totalOf(StatType.DEX)
                val speed = 100 + character.totalOf(StatType.AGI) + ((character.mountDef?.speedBonus ?: 0f) * 100).toInt()
                val items = listOf(
                    Triple(Icons.Filled.LocalFireDepartment, "Serangan", "${character.attack}"),
                    Triple(Icons.Filled.Shield, "Pertahanan", "${character.defense}"),
                    Triple(Icons.Filled.Favorite, "HP maksimum", "${character.maxHp}"),
                    Triple(Icons.Filled.WaterDrop, "MP maksimum", "${character.maxMp}"),
                    Triple(Icons.Filled.GpsFixed, "Kritikal", "$crit%"),
                    Triple(Icons.Filled.Speed, "Kecepatan", "$speed%"),
                )
                items.chunked(if (wide) 2 else 1).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (ic, label, value) -> CombatTile(ic, label, value, Modifier.weight(1f)) }
                    }
                }
            }

            // ----- Perlengkapan -----
            Section(StatusSection.GEAR, StatusSection.GEAR.name in expanded, card, { toggle(StatusSection.GEAR) }) {
                GearInventoryGrid(character, onEquip, onUnequip, onOptimize, cols = if (wide) 6 else 4)
            }

            // ----- Buff -----
            Section(StatusSection.BUFF, StatusSection.BUFF.name in expanded, card, { toggle(StatusSection.BUFF) }, trailing = "${character.buffs.size}/${character.buffSlots}") {
                character.buffs.forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(b.color)))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(b.name, style = SaoTypography.chip.copy(letterSpacing = 0.3.sp), color = colors.textPrimary)
                            Text(b.description, style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp), color = colors.textSecondary)
                        }
                    }
                }
            }
            Text(
                text = "EXP didapat dari login SAO World, berburu monster, quest, dan membuka aplikasi (+2, maks 100/hari).",
                style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp),
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun Pill(text: String, fg: Color, bg: Color) {
    Text(
        text,
        style = SaoTypography.chip.copy(letterSpacing = 0.5.sp),
        color = fg,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun Currency(icon: ImageVector, tint: Color, value: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.25f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(value, style = SaoTypography.chip.copy(letterSpacing = 0.5.sp), color = Color.White)
    }
}

@Composable
private fun ProgressTrack(fraction: Float, color: Color, track: Color, height: Dp) {
    val anim by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "progress")
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(track),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(anim).clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlight: Boolean,
    enabled: Boolean,
    card: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = SaoTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlight) colors.accent.copy(alpha = 0.16f) else card)
            .border(1.dp, if (highlight) colors.accent else colors.separator.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(colors.accent.copy(alpha = if (enabled) 0.2f else 0.08f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = if (enabled) colors.accent else colors.textSecondary, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = SaoTypography.chip.copy(letterSpacing = 0.3.sp), color = colors.textPrimary, maxLines = 1)
            Text(subtitle, style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp), color = colors.textSecondary, maxLines = 1)
        }
    }
}

/** Kartu bagian yang bisa dilipat (klik judul untuk tampil/sembunyi). */
@Composable
private fun Section(
    section: StatusSection,
    open: Boolean,
    card: Color,
    onToggle: () -> Unit,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = SaoTheme.colors
    val rotation by animateFloatAsState(if (open) 180f else 0f, tween(220), label = "chevron")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(card)
            .border(1.dp, colors.separator.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(colors.accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(section.icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(section.title, style = SaoTypography.itemTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
            if (trailing != null) {
                Text(trailing, style = SaoTypography.chip.copy(letterSpacing = 0.3.sp), color = colors.accent)
                Spacer(Modifier.width(6.dp))
            }
            Icon(Icons.Filled.ExpandMore, contentDescription = if (open) "Sembunyikan" else "Tampilkan", tint = colors.textSecondary, modifier = Modifier.graphicsLayer { rotationZ = rotation })
        }
        AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(
                Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun AttributeRow(stat: StatType, base: Int, bonus: Int, canAdd: Boolean, onAdd: () -> Unit) {
    val colors = SaoTheme.colors
    val total = (base + bonus).coerceAtLeast(1)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(stat.tint().copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(stat.icon(), contentDescription = null, tint = stat.tint(), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(stat.displayName(), style = SaoTypography.chip.copy(letterSpacing = 0.3.sp), color = colors.textPrimary, modifier = Modifier.weight(1f))
                Text("$total", style = SaoTypography.itemTitle, color = colors.textPrimary)
                if (bonus != 0) {
                    Text(
                        if (bonus > 0) " (+$bonus)" else " ($bonus)",
                        style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp),
                        color = if (bonus > 0) SaoPalette.HpGreen else SaoPalette.CancelRed,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            ProgressTrack((total / 60f), stat.tint(), colors.separator.copy(alpha = 0.3f), 5.dp)
            Text(stat.effect(), style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp, fontSize = 10.sp), color = colors.textSecondary)
        }
        if (canAdd) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, contentDescription = "Tambah ${stat.displayName()}", tint = colors.textOnAccent, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun CombatTile(icon: ImageVector, label: String, value: String, modifier: Modifier) {
    val colors = SaoTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.separator.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp), color = colors.textSecondary, maxLines = 1)
            Text(value, style = SaoTypography.itemTitle, color = colors.textPrimary)
        }
    }
}

@Composable
private fun GearTile(slot: EquipSlot, item: ItemDef?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    val rc = item?.rarity?.color() ?: colors.textSecondary
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.15f) else colors.separator.copy(alpha = 0.15f))
            .border(1.dp, if (selected) colors.accent else rc.copy(alpha = if (item != null) 0.6f else 0.15f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(rc.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(slot.icon(), contentDescription = null, tint = rc, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(slot.displayName(), style = SaoTypography.itemCaption.copy(letterSpacing = 0.3.sp), color = colors.textSecondary)
            Text(item?.name ?: "Kosong", style = SaoTypography.chip.copy(letterSpacing = 0.2.sp), color = if (item != null) rc else colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ItemPicker(
    items: List<ItemDef>,
    equippedId: String?,
    level: Int,
    onEquip: (String) -> Unit,
    onUnequip: () -> Unit,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 4.dp),
    ) {
        if (items.isEmpty()) {
            Text("Belum punya item untuk slot ini.", style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(6.dp))
        }
        items.forEach { item ->
            val equipped = item.id == equippedId
            val locked = level < item.requiredLevel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .clip(CellShape)
                    .background(if (equipped) colors.accent.copy(alpha = 0.2f) else Color.Transparent)
                    .clickable(enabled = !equipped) { onEquip(item.id) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = SaoTypography.chip, color = if (locked) colors.textSecondary else item.rarity.color())
                    Text(itemSummary(item), style = SaoTypography.itemCaption, color = colors.textSecondary, maxLines = 2)
                }
                Text(
                    text = when {
                        equipped -> "EQUIPPED"
                        locked -> "LV ${item.requiredLevel}"
                        else -> "EQUIP"
                    },
                    style = SaoTypography.itemCaption,
                    color = if (equipped || !locked) colors.accent else colors.textSecondary,
                )
            }
        }
        if (equippedId != null) {
            Text(
                text = "LEPAS EQUIPMENT",
                style = SaoTypography.chip,
                color = SaoPalette.CancelRed,
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .clip(CellShape)
                    .clickable(onClick = onUnequip)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

private fun itemSummary(item: ItemDef): String {
    val parts = buildList {
        add(item.rarity.label)
        if (item.attack > 0) add("Serangan +${item.attack}")
        if (item.defense > 0) add("Pertahanan +${item.defense}")
        item.bonus.forEach { (stat, v) -> add("${stat.displayName()} +$v") }
    }
    return parts.joinToString("  ·  ")
}
