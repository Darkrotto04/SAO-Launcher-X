package com.aincrad.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

enum class SaoDialogType(val defaultTitle: String) {
    ALERT("Alert"),
    MESSAGE("Message"),
}

enum class SaoActionKind { CONFIRM, CANCEL }

/**
 * Jendela "System Alert" ala SAO.
 * Header kuning/oranye, isi pesan, tombol lingkaran hijau (O) dan merah (X).
 * Memutar [SaoSfx.ALERT] saat muncul dan [SaoSfx.CLICK] saat tombol ditekan.
 */
@Composable
fun SaoDialogAlert(
    visible: Boolean,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    type: SaoDialogType = SaoDialogType.ALERT,
    title: String = type.defaultTitle,
    showCancel: Boolean = true,
    dismissOnOutsideTap: Boolean = true,
) {
    if (!visible) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = dismissOnOutsideTap,
        ),
    ) {
        SaoDialogContent(
            title = title,
            message = message,
            showCancel = showCancel,
            onConfirm = {
                onPlaySound(SaoSfx.CLICK)
                onConfirm()
            },
            onCancel = {
                onPlaySound(SaoSfx.CLICK)
                onDismiss()
            },
            onShown = { onPlaySound(SaoSfx.ALERT) },
        )
    }
}

/** Isi dialog, terpisah agar bisa dipakai di Preview dan overlay non-Dialog. */
@Composable
fun SaoDialogContent(
    title: String,
    message: String,
    showCancel: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onShown: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    val inPreview = LocalInspectionMode.current
    val appear = remember { Animatable(if (inPreview) 1f else 0f) }
    LaunchedEffect(Unit) {
        onShown()
        appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 420f))
    }
    val shape = RoundedCornerShape(6.dp)

    Column(
        modifier = modifier
            .width(300.dp)
            .graphicsLayer {
                val p = appear.value
                alpha = p.coerceIn(0f, 1f)
                scaleX = 0.85f + 0.15f * p
                scaleY = 0.55f + 0.45f * p
            }
            .drawBehind {
                val spread = 4.dp.toPx()
                drawRoundRect(
                    color = colors.alertHeaderEnd.copy(alpha = 0.35f),
                    topLeft = Offset(-spread, -spread),
                    size = Size(size.width + spread * 2f, size.height + spread * 2f),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(width = spread * 2f),
                )
            }
            .clip(shape)
            .border(1.dp, colors.panelBorder, shape),
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(colors.alertHeaderStart, colors.alertHeaderEnd)))
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = title.uppercase(), style = SaoTypography.dialogTitle, color = colors.alertHeaderText)
        }

        // Body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.dialogBackground)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = message,
                style = SaoTypography.dialogBody,
                color = colors.textPrimary,
                textAlign = if (message.length > 280) TextAlign.Start else TextAlign.Center,
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, colors.separator, colors.separator, Color.Transparent),
                        ),
                    ),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (showCancel) Arrangement.SpaceEvenly else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SaoRoundActionButton(kind = SaoActionKind.CONFIRM, onClick = onConfirm)
                if (showCancel) {
                    SaoRoundActionButton(kind = SaoActionKind.CANCEL, onClick = onCancel)
                }
            }
        }
    }
}

/** Tombol lingkaran hijau "O" (konfirmasi) atau merah "X" (batal). */
@Composable
fun SaoRoundActionButton(
    kind: SaoActionKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "actionScale",
    )
    val (light, dark) = when (kind) {
        SaoActionKind.CONFIRM -> SaoPalette.ConfirmGreen to SaoPalette.ConfirmGreenDark
        SaoActionKind.CANCEL -> SaoPalette.CancelRed to SaoPalette.CancelRedDark
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(light.copy(alpha = 0.45f), Color.Transparent),
                        center = center,
                        radius = this.size.minDimension * 0.85f,
                    ),
                    radius = this.size.minDimension * 0.85f,
                )
            }
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(light, dark)))
            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = if (kind == SaoActionKind.CONFIRM) "OK" else "Cancel",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.42f)) {
            val stroke = 3.2.dp.toPx()
            when (kind) {
                SaoActionKind.CONFIRM -> drawCircle(
                    color = Color.White,
                    radius = this.size.minDimension / 2f - stroke / 2f,
                    style = Stroke(width = stroke),
                )
                SaoActionKind.CANCEL -> {
                    val inset = stroke / 2f
                    drawLine(
                        color = Color.White,
                        start = Offset(inset, inset),
                        end = Offset(this.size.width - inset, this.size.height - inset),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(this.size.width - inset, inset),
                        end = Offset(inset, this.size.height - inset),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
