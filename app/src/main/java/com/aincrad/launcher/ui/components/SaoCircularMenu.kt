package com.aincrad.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.ui.theme.SaoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 5 kategori menu utama (pemetaan fungsi HP ke fitur game). */
enum class SaoMenuCategory(val label: String, val icon: ImageVector) {
    PROFILE("Player", Icons.Filled.Person),
    INVENTORY("Items", Icons.Filled.Backpack),
    SKILLS("Skills", CrossedSwordsIcon),
    PARTY("Party", Icons.Filled.Groups),
    CONTACTS("Contacts", Icons.Filled.Contacts),
    SYSTEM("System", Icons.Filled.Settings),
}

/**
 * Menu utama vertikal berisi tombol lingkaran.
 * Saat [visible] menjadi true: tombol muncul berurutan (cascade) dari atas
 * dengan spring, dan [SaoSfx.MENU_OPEN] diputar.
 */
@Composable
fun SaoCircularMenu(
    visible: Boolean,
    selected: SaoMenuCategory?,
    onSelect: (SaoMenuCategory) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    modifier: Modifier = Modifier,
    categories: List<SaoMenuCategory> = SaoMenuCategory.entries,
    buttonSize: Dp = 56.dp,
    spacing: Dp = 12.dp,
    playOpenSound: Boolean = true,
    onButtonCenterY: ((SaoMenuCategory, Float) -> Unit)? = null,
) {
    val colors = SaoTheme.colors
    val haptics = LocalHapticFeedback.current
    val inPreview = LocalInspectionMode.current
    val progress = remember(categories) {
        categories.map { Animatable(if (inPreview && visible) 1f else 0f) }
    }

    LaunchedEffect(visible, categories) {
        if (visible) {
            if (playOpenSound) onPlaySound(SaoSfx.MENU_OPEN)
            progress.forEachIndexed { index, anim ->
                launch {
                    delay(index * 55L)
                    anim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f))
                }
            }
        } else {
            progress.asReversed().forEachIndexed { index, anim ->
                launch {
                    delay(index * 25L)
                    anim.animateTo(0f, tween(durationMillis = 140))
                }
            }
        }
    }

    Column(
        modifier = modifier.drawBehind {
            // "Tulang punggung" tipis yang menghubungkan tombol-tombol.
            if (progress.isEmpty()) return@drawBehind
            val lineAlpha = progress.last().value.coerceIn(0f, 1f) * 0.55f
            if (lineAlpha <= 0f) return@drawBehind
            val half = buttonSize.toPx() / 2f
            drawLine(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, colors.buttonBorder, colors.buttonBorder, Color.Transparent),
                ),
                start = Offset(size.width / 2f, half * 0.4f),
                end = Offset(size.width / 2f, size.height - half * 0.4f),
                strokeWidth = 1.5.dp.toPx(),
                alpha = lineAlpha,
            )
        },
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        categories.forEachIndexed { index, category ->
            val anim = progress[index]
            SaoCircleButton(
                icon = category.icon,
                contentDescription = category.label,
                isSelected = category == selected,
                enabled = visible,
                size = buttonSize,
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        onButtonCenterY?.invoke(category, coords.positionInRoot().y + coords.size.height / 2f)
                    }
                    .graphicsLayer {
                        val p = anim.value
                        alpha = p.coerceIn(0f, 1f)
                        // Muncul berurutan: jatuh dari atas sambil berputar kecil, ala menu SAO.
                        translationY = (1f - p) * -56.dp.toPx()
                        rotationZ = (1f - p) * -90f
                        val s = 0.5f + 0.5f * p
                        scaleX = s
                        scaleY = s
                    },
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlaySound(SaoSfx.CLICK)
                    onSelect(category)
                },
            )
        }
    }
}

/**
 * Tombol lingkaran SAO: abu-abu metalik saat idle, oranye-emas bercahaya
 * dengan pantulan spring + cincin pulsa saat aktif.
 */
@Composable
fun SaoCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 60.dp,
) {
    val colors = SaoTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val background by animateColorAsState(
        targetValue = if (isSelected) colors.buttonActive else colors.buttonIdle,
        animationSpec = tween(durationMillis = 180),
        label = "circleBg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) colors.buttonActiveIcon else colors.buttonIdleIcon,
        animationSpec = tween(durationMillis = 180),
        label = "circleIcon",
    )
    val selectScale by animateFloatAsState(
        targetValue = if (isSelected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "circleSelectScale",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "circlePressScale",
    )
    val glow by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "circleGlow",
    )

    val pulseTransition = rememberInfiniteTransition(label = "circlePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "circlePulseValue",
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val s = selectScale * pressScale
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                val radius = this.size.minDimension / 2f
                if (glow > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.buttonActiveGlow.copy(alpha = 0.65f * glow), Color.Transparent),
                            center = center,
                            radius = radius * 1.7f,
                        ),
                        radius = radius * 1.7f,
                    )
                    drawCircle(
                        color = colors.buttonActiveGlow,
                        radius = radius * (1f + 0.4f * pulse),
                        alpha = (1f - pulse) * 0.6f * glow,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                } else {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.18f),
                        radius = radius,
                        center = center + Offset(0f, 2.dp.toPx()),
                    )
                }
            }
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(lerp(background, Color.White, 0.35f), background, lerp(background, Color.Black, 0.12f)),
                ),
            )
            .border(width = 2.dp, color = colors.buttonBorder, shape = CircleShape)
            .drawBehind {
                // Cincin dalam tipis (gaya tombol menu SAO)
                drawCircle(
                    color = if (isSelected) Color.White.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.18f),
                    radius = this.size.minDimension / 2f - 5.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx()),
                )
                // Kilau atas
                drawArc(
                    color = Color.White.copy(alpha = 0.55f),
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(this.size.width * 0.16f, this.size.height * 0.1f),
                    size = androidx.compose.ui.geometry.Size(this.size.width * 0.68f, this.size.height * 0.5f),
                    style = Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
            .semantics { selected = isSelected }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(size * 0.46f),
        )
    }
}


/** Ikon pedang SAO (bilah diagonal, pelindung silang, gagang & pommel). */
val SwordIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("Sword", 24.dp, 24.dp, 24f, 24f).apply {
        val ink = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black)
        // Bilah dengan garis tengah (fuller)
        addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M21.6,2.4 L21.2,5.6 L10.9,15.9 L8.1,13.1 L18.4,2.8 Z").toNodes(), fill = ink)
        // Pelindung silang
        addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M5.2,12.6 L6.6,11.2 L12.8,17.4 L11.4,18.8 Z").toNodes(), fill = ink)
        // Gagang
        addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M7.2,15.4 L8.6,16.8 L5.2,20.2 L3.8,18.8 Z").toNodes(), fill = ink)
        // Pommel
        addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M3.6,19.2 m-1.5,0 a1.5,1.5 0 1,0 3,0 a1.5,1.5 0 1,0 -3,0 Z").toNodes(), fill = ink)
    }.build()
}

/** Dua pedang bersilang (seperti logo SAO Launcher X). */
val CrossedSwordsIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("CrossedSwords", 24.dp, 24.dp, 24f, 24f).apply {
        val ink = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black)
        val parts = listOf(
            "M21.6,2.4 L21.2,5.6 L10.9,15.9 L8.1,13.1 L18.4,2.8 Z",
            "M5.2,12.6 L6.6,11.2 L12.8,17.4 L11.4,18.8 Z",
            "M7.2,15.4 L8.6,16.8 L5.2,20.2 L3.8,18.8 Z",
            "M3.6,19.2 m-1.5,0 a1.5,1.5 0 1,0 3,0 a1.5,1.5 0 1,0 -3,0 Z",
        )
        // Pedang 1: bilah ke kanan atas
        parts.forEach { addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString(it).toNodes(), fill = ink) }
        // Pedang 2: dicerminkan horizontal (bilah ke kiri atas)
        addGroup(name = "mirror", pivotX = 12f, pivotY = 12f, scaleX = -1f)
        parts.forEach { addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString(it).toNodes(), fill = ink) }
        clearGroup()
    }.build()
}

/** Ikon pakaian: atasan berlengan pendek yang melebar jadi gaun/tunik, dengan sabuk (celah) di pinggang. */
val OutfitIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("Outfit", 24.dp, 24.dp, 24f, 24f).apply {
        val ink = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black)
        addPath(
            androidx.compose.ui.graphics.vector.PathParser().parsePathString(
                "M8.4,2.8 L10.1,2.8 Q12,5.2 13.9,2.8 L15.6,2.8 L20.6,6.4 L18.6,10 L16.4,8.7 L16.4,12 L19.6,21.2 L4.4,21.2 L7.6,12 L7.6,8.7 L5.4,10 L3.4,6.4 Z " +
                    "M7.5,12.4 L16.5,12.4 L16.8,13.6 L7.2,13.6 Z",
            ).toNodes(),
            fill = ink,
            pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd,
        )
    }.build()
}
