package com.aincrad.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.aincrad.launcher.domain.model.PlayerHudState
import com.aincrad.launcher.ui.theme.SaoColorScheme
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.theme.hpColorFor
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * HUD status pemain di pojok kiri atas.
 *  - Plat nama + HP bar (baterai) dengan warna dinamis & kedip saat kritis
 *  - Indikator level
 *  - Sub-bar MP (RAM) dan ST (sinyal)
 *  - Jam & tanggal digital
 */
@Composable
fun PlayerStatusHud(
    state: PlayerHudState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = SaoTheme.colors
    val battery = state.batteryPercent.coerceIn(0, 100)

    val hpFraction by animateFloatAsState(
        targetValue = battery / 100f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "hpFraction",
    )
    val hpColor by animateColorAsState(
        targetValue = hpColorFor(battery),
        animationSpec = tween(durationMillis = 500),
        label = "hpColor",
    )
    val isCritical = battery < 20 && !state.isCharging

    val transition = rememberInfiniteTransition(label = "hudTransition")
    val blink by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
        label = "hpBlink",
    )
    val shimmer by transition.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "chargeShimmer",
    )

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier)
            .semantics {
                contentDescription = "${state.playerName}, level ${state.level}, HP $battery persen"
            },
    ) {
        // Potret besar: tinggi = dari atas nama sampai bawah ST (rata atas & bawah).
        // Kanan: nama + level → HP → MP → ST.
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            var avatarPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            val density = androidx.compose.ui.platform.LocalDensity.current
            Box(
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .onSizeChanged { avatarPx = it.height }
                    .clip(CircleShape)
                    .background(colors.hudBarTrack)
                    .border(2.5.dp, hpColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarPx > 0) {
                    val d = with(density) { avatarPx.toDp() } - 4.dp
                    com.aincrad.launcher.ui.world.OwnHead(d) { SaoAvatarPortrait(state.avatar, d, accent = colors.accent) }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(SlantedPlateShape)
                            .background(Brush.verticalGradient(listOf(colors.hudPlate, lerp(colors.hudPlate, Color.Black, 0.12f))))
                            .padding(start = 12.dp, end = 22.dp, top = 3.dp, bottom = 3.dp),
                    ) {
                        Text(text = state.playerName.uppercase(), style = SaoTypography.hudName, color = colors.hudPlateText, maxLines = 1)
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(SkewedTagShape)
                            .background(colors.hudBarTrack)
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Text(text = "LV ${state.level}", style = SaoTypography.hudLabel, color = colors.hudText)
                    }
                }
                Spacer(Modifier.height(5.dp))
                // HP (baterai): tinggi bar tetap, memanjang sampai tepi kanan; angka di dalam bar
                Box(Modifier.fillMaxWidth().height(16.dp)) {
                    HpBar(
                        fraction = hpFraction,
                        color = hpColor,
                        alpha = if (isCritical) blink else 1f,
                        isCharging = state.isCharging,
                        shimmerPosition = shimmer,
                        colors = colors,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Row(Modifier.align(Alignment.CenterEnd).padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.isCharging) Icon(imageVector = Icons.Filled.Bolt, contentDescription = "Charging", tint = Color.White, modifier = Modifier.size(12.dp))
                        Text(
                            text = "HP $battery / 100",
                            style = SaoTypography.hudLabel.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(1f, 1f), 3f)),
                            color = if (isCritical) Color.White.copy(alpha = blink) else Color.White,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                // 3 & 4. MP (RAM) dan ST (sinyal)
                HudSubBar(
                    label = "MP",
                    fraction = state.ramUsageFraction.coerceIn(0f, 1f),
                    color = colors.mpBar,
                    valueText = "RAM ${(state.ramUsageFraction.coerceIn(0f, 1f) * 100).toInt()}%",
                    segments = 0,
                    colors = colors,
                )
                Spacer(Modifier.height(3.dp))
                HudSubBar(
                    label = "ST",
                    fraction = state.signalLevel.coerceIn(0, 4) / 4f,
                    color = colors.staminaBar,
                    valueText = state.networkLabel.uppercase(),
                    segments = 4,
                    colors = colors,
                )
            }
        }
    }
}

@Composable
private fun HpBar(
    fraction: Float,
    color: Color,
    alpha: Float,
    isCharging: Boolean,
    shimmerPosition: Float,
    colors: SaoColorScheme,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val path = hudBarPath(size, slantRatio = 0.9f)
        val fillWidth = size.width * fraction.coerceIn(0f, 1f)

        drawPath(path = path, color = colors.hudBarTrack)

        clipPath(path) {
            clipRect(right = fillWidth) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(color, Color.White, 0.35f), color, lerp(color, Color.Black, 0.25f)),
                    ),
                    alpha = alpha,
                )
                // Kilap atas
                drawRect(
                    color = Color.White.copy(alpha = 0.28f * alpha),
                    size = Size(size.width, size.height * 0.32f),
                )
                if (isCharging) {
                    val band = 36.dp.toPx()
                    val x = size.width * shimmerPosition
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.6f), Color.Transparent),
                            startX = x - band,
                            endX = x + band,
                        ),
                        topLeft = Offset(x - band, 0f),
                        size = Size(band * 2f, size.height),
                    )
                }
            }
            // Garis segmen (10 blok)
            val tick = Color.Black.copy(alpha = 0.22f)
            for (i in 1 until 10) {
                val x = size.width * i / 10f
                drawLine(
                    color = tick,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }

        drawPath(path = path, color = colors.hudBarBorder, style = Stroke(width = 1.2.dp.toPx()))
    }
}

@Composable
private fun HudSubBar(
    label: String,
    fraction: Float,
    color: Color,
    valueText: String,
    segments: Int,
    colors: SaoColorScheme,
    barHeight: Dp = 6.dp,
) {
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "subBar$label",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = SaoTypography.hudLabel,
            color = colors.hudText,
            modifier = Modifier.width(22.dp),
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(barHeight),
        ) {
            val path = hudBarPath(size, slantRatio = 1.2f)
            drawPath(path = path, color = colors.hudBarTrack)
            clipPath(path) {
                if (segments > 0) {
                    val gap = 2.dp.toPx()
                    val segWidth = (size.width - gap * (segments - 1)) / segments
                    val filled = (animated * segments + 0.001f).toInt().coerceIn(0, segments)
                    for (i in 0 until filled) {
                        drawRect(
                            color = color,
                            topLeft = Offset(i * (segWidth + gap), 0f),
                            size = Size(segWidth, size.height),
                        )
                    }
                } else {
                    drawRect(
                        brush = Brush.horizontalGradient(listOf(lerp(color, Color.White, 0.25f), color)),
                        size = Size(size.width * animated, size.height),
                    )
                }
            }
            drawPath(path = path, color = colors.hudBarBorder.copy(alpha = 0.7f), style = Stroke(width = 1.dp.toPx()))
        }
        Text(
            text = valueText,
            style = SaoTypography.hudLabel,
            color = colors.hudText,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(72.dp),
        )
    }
}


