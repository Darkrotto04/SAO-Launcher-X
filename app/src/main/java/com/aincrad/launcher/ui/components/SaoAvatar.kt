package com.aincrad.launcher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.Race
import kotlin.math.sin

/** Rasio lebar : tinggi avatar penuh. */
const val AVATAR_ASPECT = 0.65f

/** Pose animasi avatar. walkPhase dalam radian; attack 0..1 (ayunan senjata). */
@Immutable
data class AvatarPose(
    val walkPhase: Float = 0f,
    val isWalking: Boolean = false,
    val bob: Float = 0f,
    val blink: Boolean = false,
    val attack: Float = 0f,
)

private val Outline = Color(0xE61A1622)

/**
 * Avatar chibi orisinal (Canvas). Idle: bernapas + berkedip.
 */
@Composable
fun SaoAvatar(
    look: AvatarLook,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF4FC3F7),
    animated: Boolean = true,
) {
    if (!animated) {
        Canvas(modifier) { drawAvatar(look, accent, size.width, size.height, AvatarPose()) }
        return
    }
    val t = rememberInfiniteTransition(label = "avatarIdle")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "breath")
    val blinkClock by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "blink")
    Canvas(modifier) {
        val pose = AvatarPose(bob = breath * size.height * 0.008f, blink = blinkClock > 0.95f)
        drawAvatar(look, accent, size.width, size.height, pose)
    }
}

/** Potret kepala bulat untuk HUD. */
@Composable
fun SaoAvatarPortrait(look: AvatarLook, size: Dp, modifier: Modifier = Modifier, accent: Color = Color(0xFF4FC3F7)) {
    val fullHeight = size * 2.7f
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        SaoAvatar(
            look = look,
            accent = accent,
            animated = false,
            modifier = Modifier
                .requiredSize(width = fullHeight * AVATAR_ASPECT, height = fullHeight)
                .offset(y = fullHeight * 0.28f),
        )
    }
}

/**
 * Menggambar avatar di area (0,0)-(w,h) DrawScope saat ini.
 * Dipakai juga oleh renderer field (dengan translate/scale).
 */
fun DrawScope.drawAvatar(look: AvatarLook, accent: Color, w: Float, h: Float, pose: AvatarPose) {
    val hair = Color(AvatarPalette.hair[look.hairColor])
    val hairDark = lerp(hair, Color.Black, 0.3f)
    val hairLight = lerp(hair, Color.White, 0.35f)
    val outfit = Color(AvatarPalette.outfit[look.outfitColor])
    val outfitDark = lerp(outfit, Color.Black, 0.35f)
    val outfitLight = lerp(outfit, Color.White, 0.25f)
    val baseSkin = Color(AvatarPalette.skin[look.skinTone])
    val skin = if (look.race == Race.DEMON) lerp(baseSkin, Color(0xFF9575CD), 0.3f) else baseSkin
    val skinShade = lerp(skin, Color(0xFF8D5524), 0.25f)
    val female = look.gender == Gender.FEMALE
    val line = w * 0.014f
    val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)

    val cx = w * 0.5f
    val bob = pose.bob
    // Proporsi chibi modern: kepala ±1/3 tinggi, badan ramping, kaki panjang, bot besar.
    val headR = w * 0.215f
    val headC = Offset(cx, h * 0.215f + bob)
    val swing = if (pose.isWalking) sin(pose.walkPhase) else 0f

    fun outlined(path: Path, fill: Color) {
        drawPath(path, fill)
        drawPath(path, Outline, style = stroke)
    }
    fun outlinedBrush(path: Path, brush: Brush) {
        drawPath(path, brush)
        drawPath(path, Outline, style = stroke)
    }
    fun limb(from: Offset, to: Offset, width: Float, color: Color) {
        drawLine(Outline, from, to, strokeWidth = width + line * 2, cap = StrokeCap.Round)
        drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
    }

    // ---------- Bayangan tanah ----------
    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(cx - w * 0.3f, h * 0.875f), size = Size(w * 0.6f, h * 0.05f))

    // ---------- Sayap / ekor (belakang) ----------
    when (look.race) {
        Race.ANGEL -> listOf(-1f, 1f).forEach { side ->
            val wing = Path().apply {
                moveTo(cx + side * w * 0.08f, h * 0.40f + bob)
                cubicTo(cx + side * w * 0.45f, h * 0.20f, cx + side * w * 0.55f, h * 0.38f, cx + side * w * 0.46f, h * 0.50f)
                cubicTo(cx + side * w * 0.38f, h * 0.56f, cx + side * w * 0.22f, h * 0.54f, cx + side * w * 0.08f, h * 0.50f + bob)
                close()
            }
            outlinedBrush(wing, Brush.verticalGradient(listOf(Color.White, Color(0xFFD7E3F2)), startY = h * 0.2f, endY = h * 0.56f))
            drawLine(Color(0xFFB0BEC5), Offset(cx + side * w * 0.18f, h * 0.46f), Offset(cx + side * w * 0.40f, h * 0.40f), strokeWidth = line)
        }
        Race.DEMON -> listOf(-1f, 1f).forEach { side ->
            val wing = Path().apply {
                moveTo(cx + side * w * 0.08f, h * 0.40f + bob)
                lineTo(cx + side * w * 0.48f, h * 0.24f)
                lineTo(cx + side * w * 0.40f, h * 0.36f)
                lineTo(cx + side * w * 0.50f, h * 0.43f)
                lineTo(cx + side * w * 0.34f, h * 0.46f)
                lineTo(cx + side * w * 0.38f, h * 0.53f)
                lineTo(cx + side * w * 0.08f, h * 0.50f + bob)
                close()
            }
            outlinedBrush(wing, Brush.verticalGradient(listOf(Color(0xFF5E2B73), Color(0xFF2A1233)), startY = h * 0.24f, endY = h * 0.53f))
        }
        else -> Unit
    }
    if (look.race == Race.DEMON || look.race == Race.BEASTKIN) {
        val tail = Path().apply {
            moveTo(cx + w * 0.08f, h * 0.58f)
            cubicTo(cx + w * 0.40f, h * 0.66f, cx + w * 0.44f, h * 0.48f + swing * h * 0.02f, cx + w * 0.34f, h * 0.42f)
        }
        val color = if (look.race == Race.DEMON) Color(0xFF3B1F4A) else hair
        drawPath(tail, Outline, style = Stroke(width = w * (if (look.race == Race.DEMON) 0.04f else 0.08f) + line * 2, cap = StrokeCap.Round))
        drawPath(tail, color, style = Stroke(width = w * (if (look.race == Race.DEMON) 0.04f else 0.08f), cap = StrokeCap.Round))
    }

    // ---------- Rambut belakang ----------
    when (look.hairStyle) {
        HairStyle.LONG -> {
            val back = Path().apply {
                moveTo(cx - headR * 1.05f, headC.y)
                lineTo(cx - headR * 1.2f, h * 0.55f + bob)
                quadraticTo(cx, h * 0.60f + bob, cx + headR * 1.2f, h * 0.55f + bob)
                lineTo(cx + headR * 1.05f, headC.y)
                close()
            }
            outlinedBrush(back, Brush.verticalGradient(listOf(hair, hairDark), startY = headC.y, endY = h * 0.58f))
        }
        HairStyle.TWIN_TAILS -> listOf(-1f, 1f).forEach { side ->
            val tail = Path().apply {
                moveTo(cx + side * headR * 0.85f, headC.y - headR * 0.6f)
                cubicTo(
                    cx + side * headR * 1.9f, headC.y - headR * 0.2f,
                    cx + side * headR * 1.7f + swing * w * 0.02f, h * 0.50f,
                    cx + side * headR * 1.35f, h * 0.58f + bob,
                )
                cubicTo(
                    cx + side * headR * 1.3f, h * 0.44f,
                    cx + side * headR * 1.25f, headC.y + headR * 0.4f,
                    cx + side * headR * 0.9f, headC.y - headR * 0.1f,
                )
                close()
            }
            outlinedBrush(tail, Brush.verticalGradient(listOf(hair, hairDark), startY = headC.y, endY = h * 0.58f))
            drawCircle(accent, radius = headR * 0.14f, center = Offset(cx + side * headR * 0.92f, headC.y - headR * 0.55f))
        }
        HairStyle.PONYTAIL -> {
            val tail = Path().apply {
                moveTo(cx + headR * 0.3f, headC.y - headR * 0.9f)
                cubicTo(
                    cx + headR * 1.8f, headC.y - headR * 1.1f,
                    cx + headR * 1.6f + swing * w * 0.02f, headC.y + headR * 1.2f,
                    cx + headR * 1.1f, h * 0.50f + bob,
                )
                cubicTo(cx + headR * 1.0f, headC.y + headR * 0.6f, cx + headR * 0.9f, headC.y - headR * 0.3f, cx + headR * 0.5f, headC.y - headR * 0.6f)
                close()
            }
            outlinedBrush(tail, Brush.verticalGradient(listOf(hair, hairDark), startY = headC.y, endY = h * 0.6f))
        }
        else -> Unit
    }
    // Volume rambut di belakang kepala
    drawCircle(Outline, radius = headR * 1.16f + line, center = headC + Offset(0f, -headR * 0.08f))
    drawCircle(hair, radius = headR * 1.16f, center = headC + Offset(0f, -headR * 0.08f))

    // ---------- Kaki ----------
    val legTop = h * 0.59f + bob
    val legLen = h * 0.24f
    val stepL = swing * w * 0.06f
    val stepR = -swing * w * 0.06f
    val legW = w * 0.11f
    val footL = Offset(cx - w * 0.09f + stepL, legTop + legLen)
    val footR = Offset(cx + w * 0.09f + stepR, legTop + legLen)
    limb(Offset(cx - w * 0.07f, legTop), footL, legW, outfitDark)
    limb(Offset(cx + w * 0.07f, legTop), footR, legW, outfitDark)
    val boot = Brush.verticalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037), Color(0xFF3E2723)))
    listOf(footL to stepL, footR to stepR).forEach { (f, _) ->
        // Bot chunky ala chibi: batang setinggi betis + ujung membulat ke depan
        val b = Path().apply {
            moveTo(f.x - w * 0.09f, f.y - h * 0.10f)
            lineTo(f.x + w * 0.09f, f.y - h * 0.10f)
            lineTo(f.x + w * 0.10f, f.y - h * 0.01f)
            quadraticTo(f.x + w * 0.14f, f.y + h * 0.005f, f.x + w * 0.12f, f.y + h * 0.04f)
            lineTo(f.x - w * 0.11f, f.y + h * 0.04f)
            quadraticTo(f.x - w * 0.13f, f.y + h * 0.0f, f.x - w * 0.09f, f.y - h * 0.01f)
            close()
        }
        outlinedBrush(b, boot)
        drawLine(lerp(outfit, Color.White, 0.2f), Offset(f.x - w * 0.09f, f.y - h * 0.085f), Offset(f.x + w * 0.09f, f.y - h * 0.085f), strokeWidth = h * 0.018f)
        drawLine(Color(0xFF3E2723), Offset(f.x - w * 0.11f, f.y + h * 0.035f), Offset(f.x + w * 0.12f, f.y + h * 0.035f), strokeWidth = h * 0.012f)
    }

    // ---------- Badan ----------
    val torsoTop = h * 0.37f + bob
    val torso = Path().apply {
        moveTo(cx - w * 0.14f, torsoTop)
        quadraticTo(cx, torsoTop - h * 0.012f, cx + w * 0.14f, torsoTop)
        if (female) {
            lineTo(cx + w * 0.10f, h * 0.52f + bob)
            lineTo(cx + w * 0.20f, h * 0.65f + bob)
            quadraticTo(cx, h * 0.67f + bob, cx - w * 0.20f, h * 0.65f + bob)
            lineTo(cx - w * 0.10f, h * 0.52f + bob)
        } else {
            // Tunik sampai paha
            lineTo(cx + w * 0.13f, h * 0.55f + bob)
            lineTo(cx + w * 0.16f, h * 0.64f + bob)
            quadraticTo(cx, h * 0.655f + bob, cx - w * 0.16f, h * 0.64f + bob)
            lineTo(cx - w * 0.13f, h * 0.55f + bob)
        }
        close()
    }
    outlinedBrush(torso, Brush.horizontalGradient(listOf(outfitLight, outfit, outfitDark), startX = cx - w * 0.18f, endX = cx + w * 0.2f))
    // Sabuk + kerah + lambang
    drawLine(Color(0xFF4E342E), Offset(cx - w * 0.125f, h * 0.53f + bob), Offset(cx + w * 0.125f, h * 0.53f + bob), strokeWidth = h * 0.016f)
    drawCircle(Color(0xFFFFC107), radius = w * 0.02f, center = Offset(cx, h * 0.53f + bob))
    // Tali bahu (aksen pakaian)
    drawLine(lerp(outfit, Color.Black, 0.45f), Offset(cx - w * 0.10f, torsoTop + h * 0.005f), Offset(cx + w * 0.07f, h * 0.525f + bob), strokeWidth = w * 0.025f)
    val collar = Path().apply {
        moveTo(cx - w * 0.07f, torsoTop)
        lineTo(cx, torsoTop + h * 0.04f)
        lineTo(cx + w * 0.07f, torsoTop)
    }
    drawPath(collar, accent, style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))
    when (look.charClass) {
        CharClass.KNIGHT -> listOf(-1f, 1f).forEach { side ->
            val pad = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(Offset(cx + side * w * 0.15f, torsoTop + h * 0.015f), w * 0.075f))
            }
            outlinedBrush(pad, Brush.verticalGradient(listOf(Color(0xFFE0E0E0), Color(0xFF757575))))
        }
        CharClass.MAGE, CharClass.CLERIC -> {
            val robe = Path().apply {
                moveTo(cx - w * 0.13f, h * 0.53f + bob)
                lineTo(cx + w * 0.13f, h * 0.53f + bob)
                lineTo(cx + w * 0.21f + stepR * 0.4f, h * 0.76f)
                quadraticTo(cx, h * 0.78f, cx - w * 0.21f + stepL * 0.4f, h * 0.76f)
                close()
            }
            outlinedBrush(robe, Brush.verticalGradient(listOf(outfit, outfitDark), startY = h * 0.53f, endY = h * 0.78f))
            drawLine(accent.copy(alpha = 0.8f), Offset(cx, h * 0.54f + bob), Offset(cx, h * 0.76f), strokeWidth = w * 0.015f)
        }
        CharClass.ASSASSIN -> {
            // Syal
            drawLine(Color(0xFF263238), Offset(cx - w * 0.12f, torsoTop + h * 0.01f), Offset(cx + w * 0.12f, torsoTop + h * 0.01f), strokeWidth = h * 0.03f, cap = StrokeCap.Round)
            drawLine(Color(0xFF263238), Offset(cx + w * 0.1f, torsoTop + h * 0.01f), Offset(cx + w * 0.22f + swing * w * 0.03f, torsoTop + h * 0.08f), strokeWidth = h * 0.02f, cap = StrokeCap.Round)
        }
        else -> Unit
    }

    // ---------- Lengan ----------
    val atk = pose.attack
    val shoulderL = Offset(cx - w * 0.14f, torsoTop + h * 0.02f)
    val shoulderR = Offset(cx + w * 0.14f, torsoTop + h * 0.02f)
    // Pose santai: kedua tangan di depan perut memegang senjata
    val handL = Offset(cx - w * 0.07f - atk * w * 0.12f, h * 0.50f + bob - swing * h * 0.015f - atk * h * 0.08f)
    val handR = Offset(cx + w * 0.10f, h * 0.515f + bob + swing * h * 0.015f)
    val armW = w * 0.085f
    limb(shoulderL, handL, armW, outfit)
    limb(shoulderR, handR, armW, outfit)
    drawCircle(Outline, radius = armW * 0.62f + line, center = handL)
    drawCircle(skin, radius = armW * 0.62f, center = handL)
    drawCircle(Outline, radius = armW * 0.62f + line, center = handR)
    drawCircle(skin, radius = armW * 0.62f, center = handR)

    drawWeapon(look.charClass, handL, handR, outfit, accent, w, h, line)

    // ---------- Telinga elf ----------
    if (look.race == Race.ELF) {
        listOf(-1f, 1f).forEach { side ->
            val ear = Path().apply {
                moveTo(headC.x + side * headR * 0.85f, headC.y - headR * 0.05f)
                quadraticTo(headC.x + side * headR * 1.5f, headC.y - headR * 0.2f, headC.x + side * headR * 1.75f, headC.y - headR * 0.75f)
                quadraticTo(headC.x + side * headR * 1.3f, headC.y + headR * 0.2f, headC.x + side * headR * 0.88f, headC.y + headR * 0.35f)
                close()
            }
            outlined(ear, skin)
        }
    }

    // ---------- Wajah ----------
    drawCircle(Outline, radius = headR + line, center = headC)
    drawCircle(
        Brush.radialGradient(listOf(lerp(skin, Color.White, 0.15f), skin, skinShade), center = headC + Offset(-headR * 0.2f, -headR * 0.25f), radius = headR * 1.3f),
        radius = headR,
        center = headC,
    )
    // Pipi merona
    drawOval(Color(0x40FF6B6B), topLeft = headC + Offset(-headR * 0.78f, headR * 0.38f), size = Size(headR * 0.36f, headR * 0.18f))
    drawOval(Color(0x40FF6B6B), topLeft = headC + Offset(headR * 0.42f, headR * 0.38f), size = Size(headR * 0.36f, headR * 0.18f))

    // Mata anime
    val iris = when (look.race) {
        Race.ELF -> Color(0xFF43A047)
        Race.DEMON -> Color(0xFFE53935)
        Race.ANGEL -> Color(0xFFFFB300)
        Race.BEASTKIN -> Color(0xFFFFA000)
        Race.DWARF -> Color(0xFF6D4C41)
        Race.HUMAN -> Color(0xFF1E88E5)
    }
    listOf(-1f, 1f).forEach { side ->
        val eye = headC + Offset(side * headR * 0.40f, headR * 0.24f)
        if (pose.blink) {
            drawArc(Outline, 20f, 140f, false, topLeft = eye - Offset(headR * 0.18f, headR * 0.1f), size = Size(headR * 0.36f, headR * 0.16f), style = Stroke(width = line * 1.4f, cap = StrokeCap.Round))
        } else {
            drawOval(Color.White, topLeft = eye - Offset(headR * 0.18f, headR * 0.24f), size = Size(headR * 0.36f, headR * 0.48f))
            drawOval(
                Brush.verticalGradient(listOf(lerp(iris, Color.Black, 0.45f), iris, lerp(iris, Color.White, 0.35f)), startY = eye.y - headR * 0.2f, endY = eye.y + headR * 0.22f),
                topLeft = eye - Offset(headR * 0.14f, headR * 0.19f),
                size = Size(headR * 0.28f, headR * 0.41f),
            )
            drawOval(Color(0xFF111111), topLeft = eye - Offset(headR * 0.06f, headR * 0.08f), size = Size(headR * 0.12f, headR * 0.2f))
            drawCircle(Color.White, radius = headR * 0.07f, center = eye + Offset(-headR * 0.05f, -headR * 0.09f))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = headR * 0.035f, center = eye + Offset(headR * 0.06f, headR * 0.1f))
            // Garis kelopak atas
            drawArc(Outline, 200f, 140f, false, topLeft = eye - Offset(headR * 0.2f, headR * 0.25f), size = Size(headR * 0.4f, headR * 0.3f), style = Stroke(width = line * 1.6f, cap = StrokeCap.Round))
            if (female) {
                drawLine(Outline, eye + Offset(side * headR * 0.18f, -headR * 0.16f), eye + Offset(side * headR * 0.27f, -headR * 0.22f), strokeWidth = line, cap = StrokeCap.Round)
            }
        }
    }
    // Alis
    listOf(-1f, 1f).forEach { side ->
        drawLine(hairDark, headC + Offset(side * headR * 0.25f, -headR * 0.08f), headC + Offset(side * headR * 0.55f, -headR * 0.12f), strokeWidth = line * 1.2f, cap = StrokeCap.Round)
    }
    // Mulut
    drawArc(Color(0xFF8D3B3B), 20f, 140f, false, topLeft = headC + Offset(-headR * 0.1f, headR * 0.6f), size = Size(headR * 0.2f, headR * 0.12f), style = Stroke(width = line, cap = StrokeCap.Round))

    // ---------- Jenggot dwarf ----------
    if (look.race == Race.DWARF && !female) {
        val beard = Path().apply {
            moveTo(headC.x - headR * 0.82f, headC.y + headR * 0.25f)
            quadraticTo(headC.x - headR * 0.6f, headC.y + headR * 1.4f, headC.x, headC.y + headR * 1.45f)
            quadraticTo(headC.x + headR * 0.6f, headC.y + headR * 1.4f, headC.x + headR * 0.82f, headC.y + headR * 0.25f)
            quadraticTo(headC.x, headC.y + headR * 0.85f, headC.x - headR * 0.82f, headC.y + headR * 0.25f)
            close()
        }
        outlinedBrush(beard, Brush.verticalGradient(listOf(hair, hairDark), startY = headC.y, endY = headC.y + headR * 1.4f))
    }

    // ---------- Poni / rambut depan ----------
    val cap = Path().apply {
        moveTo(headC.x - headR * 1.08f, headC.y + headR * 0.05f)
        cubicTo(headC.x - headR * 1.15f, headC.y - headR * 1.35f, headC.x + headR * 1.15f, headC.y - headR * 1.35f, headC.x + headR * 1.08f, headC.y + headR * 0.05f)
        lineTo(headC.x + headR * 0.85f, headC.y - headR * 0.15f)
        lineTo(headC.x + headR * 0.6f, headC.y - headR * 0.42f)
        lineTo(headC.x + headR * 0.4f, headC.y - headR * 0.05f)
        lineTo(headC.x + headR * 0.15f, headC.y - headR * 0.45f)
        lineTo(headC.x - headR * 0.1f, headC.y - headR * 0.1f)
        lineTo(headC.x - headR * 0.35f, headC.y - headR * 0.45f)
        lineTo(headC.x - headR * 0.6f, headC.y - headR * 0.05f)
        lineTo(headC.x - headR * 0.8f, headC.y - headR * 0.35f)
        close()
    }
    outlinedBrush(cap, Brush.verticalGradient(listOf(hairLight, hair, hairDark), startY = headC.y - headR * 1.2f, endY = headC.y))
    if (look.hairStyle == HairStyle.LONG || look.hairStyle == HairStyle.TWIN_TAILS) {
        // Helai samping wajah
        listOf(-1f, 1f).forEach { side ->
            val lock = Path().apply {
                moveTo(headC.x + side * headR * 0.95f, headC.y - headR * 0.2f)
                quadraticTo(headC.x + side * headR * 1.05f, headC.y + headR * 0.6f, headC.x + side * headR * 0.8f, headC.y + headR * 1.05f)
                quadraticTo(headC.x + side * headR * 0.78f, headC.y + headR * 0.4f, headC.x + side * headR * 0.7f, headC.y - headR * 0.1f)
                close()
            }
            outlined(lock, hair)
        }
    }
    if (look.hairStyle == HairStyle.SPIKY) {
        val spikes = Path().apply {
            moveTo(headC.x - headR * 1.0f, headC.y - headR * 0.6f)
            lineTo(headC.x - headR * 1.35f, headC.y - headR * 1.0f)
            lineTo(headC.x - headR * 0.75f, headC.y - headR * 1.0f)
            lineTo(headC.x - headR * 0.85f, headC.y - headR * 1.45f)
            lineTo(headC.x - headR * 0.3f, headC.y - headR * 1.15f)
            lineTo(headC.x, headC.y - headR * 1.6f)
            lineTo(headC.x + headR * 0.3f, headC.y - headR * 1.15f)
            lineTo(headC.x + headR * 0.85f, headC.y - headR * 1.45f)
            lineTo(headC.x + headR * 0.75f, headC.y - headR * 1.0f)
            lineTo(headC.x + headR * 1.35f, headC.y - headR * 1.0f)
            lineTo(headC.x + headR * 1.0f, headC.y - headR * 0.6f)
            close()
        }
        outlinedBrush(spikes, Brush.verticalGradient(listOf(hairLight, hair), startY = headC.y - headR * 1.6f, endY = headC.y - headR * 0.6f))
    }
    // Kilau rambut
    drawArc(
        Color.White.copy(alpha = 0.35f), 200f, 70f, false,
        topLeft = headC + Offset(-headR * 0.8f, -headR * 1.05f), size = Size(headR * 1.2f, headR * 0.9f),
        style = Stroke(width = headR * 0.1f, cap = StrokeCap.Round),
    )

    // ---------- Aksesori ras ----------
    when (look.race) {
        Race.BEASTKIN -> listOf(-1f, 1f).forEach { side ->
            val ear = Path().apply {
                moveTo(headC.x + side * headR * 0.3f, headC.y - headR * 0.9f)
                lineTo(headC.x + side * headR * 0.9f, headC.y - headR * 1.75f)
                lineTo(headC.x + side * headR * 1.0f, headC.y - headR * 0.6f)
                close()
            }
            outlined(ear, hair)
            val inner = Path().apply {
                moveTo(headC.x + side * headR * 0.5f, headC.y - headR * 0.95f)
                lineTo(headC.x + side * headR * 0.86f, headC.y - headR * 1.5f)
                lineTo(headC.x + side * headR * 0.9f, headC.y - headR * 0.85f)
                close()
            }
            drawPath(inner, Color(0xFFF8BBD0))
        }
        Race.DEMON -> listOf(-1f, 1f).forEach { side ->
            val horn = Path().apply {
                moveTo(headC.x + side * headR * 0.35f, headC.y - headR * 0.85f)
                quadraticTo(headC.x + side * headR * 0.55f, headC.y - headR * 1.75f, headC.x + side * headR * 1.2f, headC.y - headR * 1.7f)
                quadraticTo(headC.x + side * headR * 0.85f, headC.y - headR * 1.35f, headC.x + side * headR * 0.78f, headC.y - headR * 0.75f)
                close()
            }
            outlinedBrush(horn, Brush.verticalGradient(listOf(Color(0xFF9E9E9E), Color(0xFF212121)), startY = headC.y - headR * 1.7f, endY = headC.y - headR * 0.75f))
        }
        Race.ANGEL -> {
            drawOval(Color(0x66FFF59D), topLeft = Offset(headC.x - headR * 0.75f, headC.y - headR * 1.72f), size = Size(headR * 1.5f, headR * 0.45f))
            drawOval(Color(0xFFFFD54F), topLeft = Offset(headC.x - headR * 0.65f, headC.y - headR * 1.65f), size = Size(headR * 1.3f, headR * 0.32f), style = Stroke(width = headR * 0.1f))
        }
        else -> Unit
    }
    if (look.charClass == CharClass.MAGE) {
        val hat = Path().apply {
            moveTo(headC.x - headR * 1.4f, headC.y - headR * 0.7f)
            quadraticTo(headC.x, headC.y - headR * 1.0f, headC.x + headR * 1.4f, headC.y - headR * 0.7f)
            lineTo(headC.x + headR * 0.45f, headC.y - headR * 1.1f)
            quadraticTo(headC.x + headR * 0.4f, headC.y - headR * 2.2f, headC.x + headR * 1.1f, headC.y - headR * 2.5f)
            quadraticTo(headC.x - headR * 0.2f, headC.y - headR * 2.2f, headC.x - headR * 0.5f, headC.y - headR * 1.1f)
            close()
        }
        outlinedBrush(hat, Brush.verticalGradient(listOf(outfitLight, outfitDark), startY = headC.y - headR * 2.5f, endY = headC.y - headR * 0.7f))
        drawLine(accent, Offset(headC.x - headR * 0.55f, headC.y - headR * 1.0f), Offset(headC.x + headR * 0.5f, headC.y - headR * 1.0f), strokeWidth = headR * 0.14f)
    }
}

private fun DrawScope.drawWeapon(cls: CharClass, handL: Offset, handR: Offset, outfit: Color, accent: Color, w: Float, h: Float, line: Float) {
    val steel = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFB0BEC5), Color(0xFF78909C)))
    val gold = Color(0xFFFFC107)
    val wood = Color(0xFF8D6E63)
    fun bar(from: Offset, to: Offset, width: Float, color: Color) {
        drawLine(Outline, from, to, strokeWidth = width + line * 2, cap = StrokeCap.Round)
        drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
    }
    when (cls) {
        CharClass.SWORDSMAN, CharClass.KNIGHT -> {
            val tip = Offset(handL.x - w * 0.30f, handL.y - h * 0.46f)
            drawLine(Outline, handL, tip, strokeWidth = w * 0.05f + line * 2, cap = StrokeCap.Round)
            drawLine(steel, handL, tip, strokeWidth = w * 0.05f, cap = StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.5f), Offset(handL.x - w * 0.02f, handL.y - h * 0.05f), tip, strokeWidth = w * 0.012f)
            bar(handL + Offset(-w * 0.07f, -h * 0.005f), handL + Offset(w * 0.07f, h * 0.02f), w * 0.03f, gold)
            if (cls == CharClass.KNIGHT) {
                val handR = handR + Offset(w * 0.14f, h * 0.01f)
                drawCircle(Outline, radius = w * 0.15f + line, center = handR)
                drawCircle(Brush.radialGradient(listOf(lerp(outfit, Color.White, 0.3f), outfit), center = handR, radius = w * 0.15f), radius = w * 0.15f, center = handR)
                drawCircle(gold, radius = w * 0.15f, center = handR, style = Stroke(width = w * 0.025f))
                drawLine(gold, handR + Offset(0f, -w * 0.09f), handR + Offset(0f, w * 0.09f), strokeWidth = w * 0.025f)
                drawLine(gold, handR + Offset(-w * 0.07f, -w * 0.02f), handR + Offset(w * 0.07f, -w * 0.02f), strokeWidth = w * 0.025f)
            }
        }
        CharClass.ASSASSIN -> listOf(handL to -1f, handR to 1f).forEach { (hand, side) ->
            val tip = hand + Offset(side * w * 0.06f, -h * 0.12f)
            drawLine(Outline, hand, tip, strokeWidth = w * 0.035f + line * 2, cap = StrokeCap.Round)
            drawLine(steel, hand, tip, strokeWidth = w * 0.035f, cap = StrokeCap.Round)
        }
        CharClass.MAGE -> {
            val top = Offset(handL.x - w * 0.12f, handL.y - h * 0.42f)
            bar(Offset(handL.x + w * 0.05f, handL.y + h * 0.30f), top, w * 0.035f, wood)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.6f), Color.Transparent), center = top, radius = w * 0.2f), radius = w * 0.2f, center = top)
            drawCircle(Outline, radius = w * 0.07f + line, center = top)
            drawCircle(Brush.radialGradient(listOf(Color.White, accent), center = top - Offset(w * 0.02f, w * 0.02f), radius = w * 0.08f), radius = w * 0.07f, center = top)
        }
        CharClass.ARCHER -> {
            val c = Offset(handL.x - w * 0.14f, handL.y + h * 0.02f)
            drawArc(Outline, 100f, 160f, false, topLeft = c - Offset(w * 0.14f, h * 0.24f), size = Size(w * 0.28f, h * 0.48f), style = Stroke(width = w * 0.035f + line * 2, cap = StrokeCap.Round))
            drawArc(wood, 100f, 160f, false, topLeft = c - Offset(w * 0.14f, h * 0.24f), size = Size(w * 0.28f, h * 0.48f), style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
            drawLine(Color.White.copy(alpha = 0.8f), Offset(c.x - w * 0.025f, c.y - h * 0.235f), Offset(c.x - w * 0.025f, c.y + h * 0.235f), strokeWidth = line * 0.6f)
        }
        CharClass.CLERIC -> {
            val top = Offset(handL.x - w * 0.10f, handL.y - h * 0.36f)
            bar(Offset(handL.x + w * 0.04f, handL.y + h * 0.25f), top, w * 0.03f, gold)
            bar(top + Offset(0f, -h * 0.06f), top + Offset(0f, h * 0.05f), w * 0.035f, gold)
            bar(top + Offset(-w * 0.06f, -h * 0.015f), top + Offset(w * 0.06f, -h * 0.015f), w * 0.035f, gold)
            drawCircle(Color.White.copy(alpha = 0.35f), radius = w * 0.12f, center = top)
        }
    }
}

/** Gambar avatar di posisi dunia (kaki di [foot]) dengan tinggi [height]. Dipakai field renderer. */
fun DrawScope.drawAvatarAt(look: AvatarLook, accent: Color, foot: Offset, height: Float, pose: AvatarPose, facingLeft: Boolean) {
    val w = height * AVATAR_ASPECT
    withTransform({
        translate(foot.x - w / 2f, foot.y - height * 0.89f)
        if (facingLeft) scale(-1f, 1f, pivot = Offset(w / 2f, 0f))
    }) {
        drawAvatar(look, accent, w, height, pose)
    }
}
