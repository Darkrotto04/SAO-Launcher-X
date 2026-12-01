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
                if (avatarPx > 0) SaoAvatarPortrait(state.avatar, with(density) { avatarPx.toDp() } - 4.dp, accent = colors.accent)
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

@Composable
fun HudClock(
    colors: SaoColorScheme,
    style: Int = 0,
    scale: Float = 1f,
    showSeconds: Boolean = true,
    showDate: Boolean = true,
    font: androidx.compose.ui.text.font.FontFamily? = null,
    tint: Color? = null,
) {
    val colors = if (tint == null) colors else colors.copy(hudText = tint, textPrimary = tint, textSecondary = tint.copy(alpha = 0.8f), accent = colors.accent)
    val locale: Locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val secondsFormatter = remember { DateTimeFormatter.ofPattern(":ss") }
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", locale) }

    val now by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }
    val big = SaoTypography.hudClock.copy(fontSize = SaoTypography.hudClock.fontSize * scale).let { if (font != null) it.copy(fontFamily = font) else it }
    val sec = SaoTypography.hudClockSeconds.copy(fontSize = SaoTypography.hudClockSeconds.fontSize * scale).let { if (font != null) it.copy(fontFamily = font) else it }
    val date = SaoTypography.hudDate.copy(fontSize = SaoTypography.hudDate.fontSize * scale).let { if (font != null) it.copy(fontFamily = font) else it }
    when (style) {
        // 1: Analog SAO
        1 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(120.dp * scale)) {
                val r = size.minDimension / 2f
                val c = center
                drawCircle(colors.hudBarTrack, r)
                drawCircle(colors.accent, r, style = Stroke(3.dp.toPx()))
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0 - 90)
                    val o = Offset(c.x + (r * 0.92f) * kotlin.math.cos(a).toFloat(), c.y + (r * 0.92f) * kotlin.math.sin(a).toFloat())
                    val inr = Offset(c.x + (r * (if (i % 3 == 0) 0.74f else 0.82f)) * kotlin.math.cos(a).toFloat(), c.y + (r * (if (i % 3 == 0) 0.74f else 0.82f)) * kotlin.math.sin(a).toFloat())
                    drawLine(colors.hudText, inr, o, (if (i % 3 == 0) 3f else 1.5f).dp.toPx())
                }
                fun hand(deg: Double, len: Float, w: Float, col: Color) {
                    val a = Math.toRadians(deg - 90)
                    drawLine(col, c, Offset(c.x + r * len * kotlin.math.cos(a).toFloat(), c.y + r * len * kotlin.math.sin(a).toFloat()), w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                }
                hand((now.hour % 12 + now.minute / 60.0) * 30, 0.5f, 5.dp.toPx(), colors.hudText)
                hand((now.minute + now.second / 60.0) * 6, 0.72f, 3.dp.toPx(), colors.hudText)
                if (showSeconds) hand(now.second * 6.0, 0.82f, 1.5.dp.toPx(), colors.accent)
                drawCircle(colors.accent, 4.dp.toPx())
            }
            if (showDate) Text(now.format(dateFormatter).uppercase(locale), style = date, color = colors.hudText.copy(alpha = 0.9f))
        }
        // 2: Minimal (jam besar tipis)
        2 -> Column {
            Text(now.format(timeFormatter), style = big.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Light, fontSize = big.fontSize * 1.5f), color = colors.hudText)
            if (showDate) Text(now.format(dateFormatter).uppercase(locale), style = date, color = colors.hudText.copy(alpha = 0.9f))
        }
        // 3: Kartu widget SAO
        3 -> Column(
            Modifier
                .widthIn(min = 200.dp * scale)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(colors.panelBackground.copy(alpha = 0.78f), colors.panelBackgroundAlt.copy(alpha = 0.6f))))
                .border(1.dp, Brush.linearGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.15f))), androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(colors.accent))
                Spacer(Modifier.width(6.dp))
                Text(now.format(DateTimeFormatter.ofPattern("EEEE", locale)).uppercase(locale), style = date.copy(fontSize = date.fontSize * 0.9f), color = colors.accent)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(now.format(timeFormatter), style = big, color = colors.textPrimary)
                if (showSeconds) Text(now.format(secondsFormatter), style = sec, color = colors.textSecondary, modifier = Modifier.padding(bottom = 6.dp, start = 2.dp))
            }
            if (showDate) Text(now.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", locale)).uppercase(locale), style = date, color = colors.textSecondary)
        }
        // 0: Digital SAO
        else -> Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(text = now.format(timeFormatter), style = big, color = colors.hudText)
                if (showSeconds) Text(
                    text = now.format(secondsFormatter),
                    style = sec,
                    color = colors.hudText.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                )
            }
            if (showDate) Text(
                text = now.format(dateFormatter).uppercase(locale),
                style = date,
                color = colors.hudText.copy(alpha = 0.9f),
            )
        }
    }
}
