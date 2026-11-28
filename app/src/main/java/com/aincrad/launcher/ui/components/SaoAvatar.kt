package com.aincrad.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.Race

/** Rasio lebar : tinggi avatar penuh. */
const val AVATAR_ASPECT = 0.65f

/**
 * Avatar chibi orisinal yang digambar dengan Canvas.
 * Ciri ras (telinga elf, tanduk demon, sayap angel, dll) dan senjata class ikut tergambar.
 */
@Composable
fun SaoAvatar(look: AvatarLook, modifier: Modifier = Modifier, accent: Color = Color(0xFF4FC3F7)) {
    Canvas(modifier) { drawAvatar(look, accent) }
}

/** Potret kepala bulat untuk HUD. */
@Composable
fun SaoAvatarPortrait(look: AvatarLook, size: Dp, modifier: Modifier = Modifier, accent: Color = Color(0xFF4FC3F7)) {
    val fullHeight = size * 3.1f
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        SaoAvatar(
            look = look,
            accent = accent,
            modifier = Modifier
                .requiredSize(width = fullHeight * AVATAR_ASPECT, height = fullHeight)
                .offset(y = fullHeight * 0.26f),
        )
    }
}

private fun DrawScope.drawAvatar(look: AvatarLook, accent: Color) {
    val w = size.width
    val h = size.height
    val hair = Color(AvatarPalette.hair[look.hairColor])
    val outfit = Color(AvatarPalette.outfit[look.outfitColor])
    val outfitDark = lerp(outfit, Color.Black, 0.35f)
    val skin = when (look.race) {
        Race.DEMON -> lerp(Color(AvatarPalette.skin[look.skinTone]), Color(0xFF9575CD), 0.25f)
        else -> Color(AvatarPalette.skin[look.skinTone])
    }
    val female = look.gender == Gender.FEMALE

    val cx = w * 0.5f
    val headR = w * 0.17f
    val headC = Offset(cx, h * 0.24f)

    // ---------- Belakang tubuh: sayap / ekor ----------
    when (look.race) {
        Race.ANGEL -> {
            val wing = Color.White.copy(alpha = 0.92f)
            drawOval(wing, topLeft = Offset(w * 0.02f, h * 0.30f), size = Size(w * 0.42f, h * 0.30f))
            drawOval(wing, topLeft = Offset(w * 0.56f, h * 0.30f), size = Size(w * 0.42f, h * 0.30f))
            drawOval(Color(0xFFDDE6F0), topLeft = Offset(w * 0.08f, h * 0.40f), size = Size(w * 0.30f, h * 0.18f))
            drawOval(Color(0xFFDDE6F0), topLeft = Offset(w * 0.62f, h * 0.40f), size = Size(w * 0.30f, h * 0.18f))
        }
        Race.DEMON -> {
            val wing = Color(0xFF3B1F4A)
            val left = Path().apply {
                moveTo(w * 0.40f, h * 0.40f)
                lineTo(w * 0.04f, h * 0.28f)
                lineTo(w * 0.12f, h * 0.42f)
                lineTo(w * 0.02f, h * 0.50f)
                lineTo(w * 0.16f, h * 0.52f)
                lineTo(w * 0.40f, h * 0.52f)
                close()
            }
            val right = Path().apply {
                moveTo(w * 0.60f, h * 0.40f)
                lineTo(w * 0.96f, h * 0.28f)
                lineTo(w * 0.88f, h * 0.42f)
                lineTo(w * 0.98f, h * 0.50f)
                lineTo(w * 0.84f, h * 0.52f)
                lineTo(w * 0.60f, h * 0.52f)
                close()
            }
            drawPath(left, wing)
            drawPath(right, wing)
            val tail = Path().apply {
                moveTo(w * 0.58f, h * 0.62f)
                cubicTo(w * 0.85f, h * 0.70f, w * 0.92f, h * 0.60f, w * 0.84f, h * 0.52f)
            }
            drawPath(tail, Color(0xFF3B1F4A), style = Stroke(width = w * 0.03f, cap = StrokeCap.Round))
            val tip = Path().apply {
                moveTo(w * 0.84f, h * 0.49f)
                lineTo(w * 0.80f, h * 0.55f)
                lineTo(w * 0.88f, h * 0.55f)
                close()
            }
            drawPath(tip, Color(0xFFB71C1C))
        }
        Race.BEASTKIN -> {
            val tail = Path().apply {
                moveTo(w * 0.58f, h * 0.64f)
                cubicTo(w * 0.86f, h * 0.70f, w * 0.90f, h * 0.52f, w * 0.78f, h * 0.46f)
            }
            drawPath(tail, hair, style = Stroke(width = w * 0.06f, cap = StrokeCap.Round))
        }
        else -> Unit
    }

    // ---------- Rambut belakang ----------
    if (female) {
        drawRoundRect(
            hair,
            topLeft = Offset(cx - headR * 1.12f, headC.y - headR * 0.2f),
            size = Size(headR * 2.24f, headR * 2.4f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(headR * 0.5f),
        )
    }
    drawCircle(hair, radius = headR * 1.1f, center = headC + Offset(0f, -headR * 0.06f))

    // ---------- Kaki ----------
    val legTop = h * 0.62f
    val legW = w * 0.085f
    drawLine(outfitDark, Offset(cx - w * 0.07f, legTop), Offset(cx - w * 0.08f, h * 0.88f), strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(outfitDark, Offset(cx + w * 0.07f, legTop), Offset(cx + w * 0.08f, h * 0.88f), strokeWidth = legW, cap = StrokeCap.Round)
    val boot = Color(0xFF3E2723)
    drawRoundRect(boot, topLeft = Offset(cx - w * 0.15f, h * 0.86f), size = Size(w * 0.12f, h * 0.05f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
    drawRoundRect(boot, topLeft = Offset(cx + w * 0.03f, h * 0.86f), size = Size(w * 0.12f, h * 0.05f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f))

    // ---------- Badan ----------
    val torso = Path().apply {
        moveTo(cx - w * 0.17f, h * 0.37f)
        lineTo(cx + w * 0.17f, h * 0.37f)
        if (female) {
            lineTo(cx + w * 0.12f, h * 0.52f)
            lineTo(cx + w * 0.20f, h * 0.68f)
            lineTo(cx - w * 0.20f, h * 0.68f)
            lineTo(cx - w * 0.12f, h * 0.52f)
        } else {
            lineTo(cx + w * 0.14f, h * 0.63f)
            lineTo(cx - w * 0.14f, h * 0.63f)
        }
        close()
    }
    drawPath(torso, Brush.verticalGradient(listOf(lerp(outfit, Color.White, 0.15f), outfit, outfitDark), startY = h * 0.37f, endY = h * 0.68f))
    // Sabuk & kerah
    drawLine(Color(0xFF5D4037), Offset(cx - w * 0.13f, h * 0.53f), Offset(cx + w * 0.13f, h * 0.53f), strokeWidth = h * 0.015f)
    drawLine(accent.copy(alpha = 0.9f), Offset(cx - w * 0.05f, h * 0.375f), Offset(cx, h * 0.43f), strokeWidth = w * 0.015f)
    drawLine(accent.copy(alpha = 0.9f), Offset(cx + w * 0.05f, h * 0.375f), Offset(cx, h * 0.43f), strokeWidth = w * 0.015f)
    if (look.charClass == CharClass.KNIGHT) {
        drawCircle(Color(0xFF9E9E9E), radius = w * 0.07f, center = Offset(cx - w * 0.17f, h * 0.39f))
        drawCircle(Color(0xFF9E9E9E), radius = w * 0.07f, center = Offset(cx + w * 0.17f, h * 0.39f))
    }
    if (look.charClass == CharClass.MAGE || look.charClass == CharClass.CLERIC) {
        // Jubah panjang
        val robe = Path().apply {
            moveTo(cx - w * 0.16f, h * 0.55f)
            lineTo(cx + w * 0.16f, h * 0.55f)
            lineTo(cx + w * 0.22f, h * 0.82f)
            lineTo(cx - w * 0.22f, h * 0.82f)
            close()
        }
        drawPath(robe, outfit.copy(alpha = 0.95f))
    }

    // ---------- Lengan ----------
    val handL = Offset(cx - w * 0.27f, h * 0.60f)
    val handR = Offset(cx + w * 0.27f, h * 0.60f)
    val shoulderL = Offset(cx - w * 0.16f, h * 0.40f)
    val shoulderR = Offset(cx + w * 0.16f, h * 0.40f)
    val armW = w * 0.065f
    drawLine(outfit, shoulderL, lerpOffset(shoulderL, handL, 0.55f), strokeWidth = armW * 1.15f, cap = StrokeCap.Round)
    drawLine(outfit, shoulderR, lerpOffset(shoulderR, handR, 0.55f), strokeWidth = armW * 1.15f, cap = StrokeCap.Round)
    drawLine(skin, lerpOffset(shoulderL, handL, 0.5f), handL, strokeWidth = armW, cap = StrokeCap.Round)
    drawLine(skin, lerpOffset(shoulderR, handR, 0.5f), handR, strokeWidth = armW, cap = StrokeCap.Round)

    // ---------- Senjata ----------
    drawWeapon(look.charClass, handL, handR, outfit, accent)

    // ---------- Telinga (di belakang wajah) ----------
    if (look.race == Race.ELF) {
        listOf(-1f, 1f).forEach { side ->
            val ear = Path().apply {
                moveTo(headC.x + side * headR * 0.85f, headC.y - headR * 0.05f)
                lineTo(headC.x + side * headR * 1.7f, headC.y - headR * 0.6f)
                lineTo(headC.x + side * headR * 0.9f, headC.y + headR * 0.35f)
                close()
            }
            drawPath(ear, skin)
        }
    }

    // ---------- Wajah ----------
    drawCircle(skin, radius = headR, center = headC)
    // Pipi
    drawCircle(Color(0x33FF5252), radius = headR * 0.14f, center = headC + Offset(-headR * 0.55f, headR * 0.42f))
    drawCircle(Color(0x33FF5252), radius = headR * 0.14f, center = headC + Offset(headR * 0.55f, headR * 0.42f))
    // Mata
    val iris = when (look.race) {
        Race.ELF -> Color(0xFF2E7D32)
        Race.DEMON -> Color(0xFFD32F2F)
        Race.ANGEL -> Color(0xFFFFB300)
        Race.BEASTKIN -> Color(0xFFF9A825)
        else -> Color(0xFF4E342E)
    }
    listOf(-1f, 1f).forEach { side ->
        val eye = headC + Offset(side * headR * 0.4f, headR * 0.18f)
        drawOval(Color.White, topLeft = eye - Offset(headR * 0.16f, headR * 0.2f), size = Size(headR * 0.32f, headR * 0.4f))
        drawOval(iris, topLeft = eye - Offset(headR * 0.11f, headR * 0.15f), size = Size(headR * 0.22f, headR * 0.32f))
        drawCircle(Color.Black.copy(alpha = 0.7f), radius = headR * 0.05f, center = eye + Offset(0f, headR * 0.03f))
        drawCircle(Color.White, radius = headR * 0.045f, center = eye + Offset(-headR * 0.04f, -headR * 0.07f))
    }
    // Mulut
    drawArc(
        Color(0xFF8D3B3B),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = headC + Offset(-headR * 0.14f, headR * 0.42f),
        size = Size(headR * 0.28f, headR * 0.16f),
        style = Stroke(width = headR * 0.06f, cap = StrokeCap.Round),
    )

    // ---------- Jenggot dwarf ----------
    if (look.race == Race.DWARF && !female) {
        val beard = Path().apply {
            moveTo(headC.x - headR * 0.8f, headC.y + headR * 0.3f)
            quadraticTo(headC.x - headR * 0.6f, headC.y + headR * 1.4f, headC.x, headC.y + headR * 1.5f)
            quadraticTo(headC.x + headR * 0.6f, headC.y + headR * 1.4f, headC.x + headR * 0.8f, headC.y + headR * 0.3f)
            quadraticTo(headC.x, headC.y + headR * 0.75f, headC.x - headR * 0.8f, headC.y + headR * 0.3f)
            close()
        }
        drawPath(beard, hair)
    }

    // ---------- Poni ----------
    drawArc(
        hair,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(headC.x - headR * 1.08f, headC.y - headR * 1.12f),
        size = Size(headR * 2.16f, headR * 1.3f),
    )
    val bangs = Path().apply {
        val y0 = headC.y - headR * 0.48f
        moveTo(headC.x - headR * 1.02f, y0)
        lineTo(headC.x - headR * 0.75f, headC.y - headR * 0.05f)
        lineTo(headC.x - headR * 0.45f, y0)
        lineTo(headC.x - headR * 0.15f, headC.y - headR * 0.12f)
        lineTo(headC.x + headR * 0.15f, y0)
        lineTo(headC.x + headR * 0.45f, headC.y - headR * 0.08f)
        lineTo(headC.x + headR * 0.75f, y0)
        lineTo(headC.x + headR * 1.02f, headC.y - headR * 0.05f)
        lineTo(headC.x + headR * 1.02f, y0 - headR * 0.1f)
        lineTo(headC.x - headR * 1.02f, y0 - headR * 0.1f)
        close()
    }
    drawPath(bangs, hair)

    // ---------- Aksesori kepala ras ----------
    when (look.race) {
        Race.BEASTKIN -> listOf(-1f, 1f).forEach { side ->
            val ear = Path().apply {
                moveTo(headC.x + side * headR * 0.3f, headC.y - headR * 0.85f)
                lineTo(headC.x + side * headR * 0.85f, headC.y - headR * 1.7f)
                lineTo(headC.x + side * headR * 0.95f, headC.y - headR * 0.55f)
                close()
            }
            drawPath(ear, hair)
            val inner = Path().apply {
                moveTo(headC.x + side * headR * 0.5f, headC.y - headR * 0.9f)
                lineTo(headC.x + side * headR * 0.82f, headC.y - headR * 1.45f)
                lineTo(headC.x + side * headR * 0.85f, headC.y - headR * 0.8f)
                close()
            }
            drawPath(inner, Color(0xFFF8BBD0))
        }
        Race.DEMON -> listOf(-1f, 1f).forEach { side ->
            val horn = Path().apply {
                moveTo(headC.x + side * headR * 0.35f, headC.y - headR * 0.8f)
                quadraticTo(
                    headC.x + side * headR * 0.6f, headC.y - headR * 1.7f,
                    headC.x + side * headR * 1.15f, headC.y - headR * 1.65f,
                )
                quadraticTo(
                    headC.x + side * headR * 0.85f, headC.y - headR * 1.3f,
                    headC.x + side * headR * 0.75f, headC.y - headR * 0.7f,
                )
                close()
            }
            drawPath(horn, Color(0xFF424242))
        }
        Race.ANGEL -> drawOval(
            Color(0xFFFFD54F),
            topLeft = Offset(headC.x - headR * 0.65f, headC.y - headR * 1.55f),
            size = Size(headR * 1.3f, headR * 0.35f),
            style = Stroke(width = headR * 0.12f),
        )
        else -> Unit
    }
    if (look.charClass == CharClass.MAGE) {
        // Topi penyihir
        val hat = Path().apply {
            moveTo(headC.x - headR * 1.3f, headC.y - headR * 0.75f)
            lineTo(headC.x + headR * 1.3f, headC.y - headR * 0.75f)
            lineTo(headC.x + headR * 0.2f, headC.y - headR * 2.3f)
            close()
        }
        drawPath(hat, outfitDark)
        drawLine(accent, Offset(headC.x - headR * 0.8f, headC.y - headR * 0.95f), Offset(headC.x + headR * 0.8f, headC.y - headR * 0.95f), strokeWidth = headR * 0.15f)
    }
}

private fun DrawScope.drawWeapon(cls: CharClass, handL: Offset, handR: Offset, outfit: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val steel = Color(0xFFCFD8DC)
    val gold = Color(0xFFFFC107)
    val wood = Color(0xFF8D6E63)
    when (cls) {
        CharClass.SWORDSMAN, CharClass.KNIGHT -> {
            val tip = Offset(handL.x - w * 0.12f, h * 0.18f)
            drawLine(steel, handL, tip, strokeWidth = w * 0.035f, cap = StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.6f), lerpOffset(handL, tip, 0.1f), tip, strokeWidth = w * 0.01f)
            drawLine(gold, handL + Offset(-w * 0.06f, -h * 0.005f), handL + Offset(w * 0.06f, h * 0.015f), strokeWidth = w * 0.025f, cap = StrokeCap.Round)
            if (cls == CharClass.KNIGHT) {
                drawCircle(outfit, radius = w * 0.13f, center = handR)
                drawCircle(gold, radius = w * 0.13f, center = handR, style = Stroke(width = w * 0.02f))
                drawLine(gold, handR + Offset(0f, -w * 0.08f), handR + Offset(0f, w * 0.08f), strokeWidth = w * 0.02f)
                drawLine(gold, handR + Offset(-w * 0.06f, -w * 0.02f), handR + Offset(w * 0.06f, -w * 0.02f), strokeWidth = w * 0.02f)
            }
        }
        CharClass.ASSASSIN -> {
            listOf(handL to -1f, handR to 1f).forEach { (hand, side) ->
                drawLine(steel, hand, hand + Offset(side * w * 0.05f, -h * 0.1f), strokeWidth = w * 0.025f, cap = StrokeCap.Round)
                drawLine(Color(0xFF263238), hand, hand + Offset(-side * w * 0.01f, h * 0.025f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
            }
        }
        CharClass.MAGE -> {
            val top = Offset(handL.x - w * 0.04f, h * 0.16f)
            drawLine(wood, Offset(handL.x + w * 0.01f, h * 0.86f), top, strokeWidth = w * 0.03f, cap = StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(Color.White, accent, accent.copy(alpha = 0f)), center = top, radius = w * 0.11f), radius = w * 0.11f, center = top)
        }
        CharClass.ARCHER -> {
            withTransform({ translate(handL.x - w * 0.04f, h * 0.42f) }) {
                drawArc(
                    wood,
                    startAngle = 100f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(-w * 0.12f, -h * 0.2f),
                    size = Size(w * 0.24f, h * 0.4f),
                    style = Stroke(width = w * 0.025f, cap = StrokeCap.Round),
                )
            }
            drawLine(Color.White.copy(alpha = 0.7f), Offset(handL.x - w * 0.02f, h * 0.23f), Offset(handL.x - w * 0.02f, h * 0.61f), strokeWidth = w * 0.006f)
        }
        CharClass.CLERIC -> {
            val top = Offset(handL.x - w * 0.02f, h * 0.24f)
            drawLine(gold, Offset(handL.x, h * 0.80f), top, strokeWidth = w * 0.025f, cap = StrokeCap.Round)
            drawLine(gold, top + Offset(0f, -h * 0.05f), top + Offset(0f, h * 0.05f), strokeWidth = w * 0.03f)
            drawLine(gold, top + Offset(-w * 0.05f, -h * 0.01f), top + Offset(w * 0.05f, -h * 0.01f), strokeWidth = w * 0.03f)
            drawCircle(Color.White.copy(alpha = 0.35f), radius = w * 0.09f, center = top)
        }
    }
}

private fun lerpOffset(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
