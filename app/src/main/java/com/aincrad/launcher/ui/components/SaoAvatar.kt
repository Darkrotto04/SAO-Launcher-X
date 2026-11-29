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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.Race
import kotlin.math.hypot
import kotlin.math.sin

/** Rasio lebar : tinggi avatar penuh. */
const val AVATAR_ASPECT = 0.65f

/** Titik telapak kaki (fraksi tinggi) — dipakai untuk menaruh avatar di tanah. */
const val AVATAR_FOOT = 0.972f

/** Pose animasi avatar. walkPhase dalam radian; attack 0..1 (ayunan senjata). */
@Immutable
data class AvatarPose(
    val walkPhase: Float = 0f,
    val isWalking: Boolean = false,
    val bob: Float = 0f,
    val blink: Boolean = false,
    /** Kekuatan serangan lama (tidak dipakai lagi; gunakan [swing]). */
    val attack: Float = 0f,
    /** Progres ayunan serangan 0..1 (0 = tidak menyerang). */
    val swing: Float = 0f,
    /** Varian kombo (genap = tebasan turun, ganjil = tebasan naik). */
    val combo: Int = 0,
    /** Kuda-kuda tempur 0..1. */
    val stance: Float = 0f,
    /** Putaran 3/4 badan: >0 = wajah menghadap kanan gambar. */
    val turn: Float = 0f,
    /** Sedang menunggang: kaki tidak digambar. */
    val mounted: Boolean = false,
    /** Terkena serangan 0..1. */
    val hurt: Float = 0f,
)

private fun ease(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Fase ayunan: (windup 0..1, strike 0..1, recover 0..1). */
private fun swingPhases(p: Float): Triple<Float, Float, Float> = when {
    p <= 0f -> Triple(0f, 0f, 0f)
    p < 0.28f -> Triple(ease(p / 0.28f), 0f, 0f)
    p < 0.5f -> Triple(1f, ease((p - 0.28f) / 0.22f), 0f)
    else -> Triple(1f, 1f, ease((p - 0.5f) / 0.5f))
}

private val Outline = Color(0xF2261A1E)

/**
 * Avatar chibi orisinal bergaya MMO mobile (kepala besar, poni berhelai,
 * bot tebal, cel-shading). Idle: bernapas + berkedip.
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
        val pose = AvatarPose(bob = breath * size.height * 0.007f, blink = blinkClock > 0.95f)
        drawAvatar(look, accent, size.width, size.height, pose)
    }
}

/** Potret kepala bulat untuk HUD. */
@Composable
fun SaoAvatarPortrait(look: AvatarLook, size: Dp, modifier: Modifier = Modifier, accent: Color = Color(0xFF4FC3F7)) {
    val fullHeight = size * 2.35f
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        SaoAvatar(
            look = look,
            accent = accent,
            animated = false,
            modifier = Modifier
                .requiredSize(width = fullHeight * AVATAR_ASPECT, height = fullHeight)
                .offset(y = fullHeight * 0.25f),
        )
    }
}

/**
 * Menggambar avatar di area (0,0)-(w,h) DrawScope saat ini.
 * Satuan internal U = h/100 (lebar = 65U). Dipakai juga oleh renderer field.
 */
fun DrawScope.drawAvatar(look: AvatarLook, accent: Color, w: Float, h: Float, pose: AvatarPose) {
    val u = h / 100f
    val cx = w / 2f
    val bob = pose.bob +
        (kotlin.math.abs(sin(pose.walkPhase)) - 0.5f) * 1.6f * u * (if (pose.isWalking) 1f else 0f) +
        pose.stance * (if (pose.isWalking) 0f else 1.8f * u)
    fun x(n: Float) = cx + n * u * 1.15f
    fun y(n: Float) = (n + 2f) * u + bob
    fun yl(n: Float) = n * u

    val hair = Color(AvatarPalette.hair[look.hairColor])
    val hairD = lerp(hair, Color.Black, 0.35f)
    val hairL = lerp(hair, Color.White, 0.4f)
    val outfit = Color(AvatarPalette.outfit[look.outfitColor])
    val outD = lerp(outfit, Color.Black, 0.4f)
    val outL = lerp(outfit, Color.White, 0.25f)
    val baseSkin = Color(AvatarPalette.skin[look.skinTone])
    val skin = if (look.race == Race.DEMON) lerp(baseSkin, Color(0xFF9575CD), 0.3f) else baseSkin
    val skinD = lerp(skin, Color(0xFFB0623A), 0.28f)
    val female = look.gender == Gender.FEMALE
    val line = 0.85f * u
    val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val walkAmt = if (pose.isWalking) 1f else 0f
    val strideS = sin(pose.walkPhase) * walkAmt
    val strideC = kotlin.math.cos(pose.walkPhase) * walkAmt
    val swing = strideS
    val stance = pose.stance * (1f - walkAmt)
    val turn = pose.turn.coerceIn(-1f, 1f)
    val cls = look.charClass
    val robe = cls == CharClass.MAGE || cls == CharClass.CLERIC
    val trim = lerp(outfit, Color(0xFFE8D9A8), 0.6f)

    fun cols(a: Color, b: Color, c: Color, d: Color) = listOf(a, b, c, d).filter { it != Color.Unspecified }
    fun vgrad(y0: Float, y1: Float, a: Color, b: Color, c: Color = Color.Unspecified, d: Color = Color.Unspecified) =
        Brush.verticalGradient(cols(a, b, c, d), startY = y0, endY = y1)
    fun hgrad(x0: Float, x1: Float, a: Color, b: Color, c: Color = Color.Unspecified, d: Color = Color.Unspecified) =
        Brush.horizontalGradient(cols(a, b, c, d), startX = x0, endX = x1)
    fun fillOutB(p: Path, b: Brush) { drawPath(p, b); drawPath(p, Outline, style = stroke) }
    fun fillOut(p: Path, c: Color) { drawPath(p, c); drawPath(p, Outline, style = stroke) }
    fun shade(clip: Path, p: Path, c: Color) { clipPath(clip) { drawPath(p, c) } }
    fun seg(a: Offset, b: Offset, wd: Float, c: Color) {
        drawLine(Outline, a, b, strokeWidth = wd + line * 2, cap = StrokeCap.Round)
        drawLine(c, a, b, strokeWidth = wd, cap = StrokeCap.Round)
    }
    fun curve(p: Path, c: Color, wd: Float) = drawPath(p, c, style = Stroke(width = wd, cap = StrokeCap.Round, join = StrokeJoin.Round))
    fun oval(cxp: Float, cyp: Float, rx: Float, ry: Float) = Path().apply { addOval(Rect(cxp - rx, cyp - ry, cxp + rx, cyp + ry)) }

    /** Anggota badan meruncing dari a (lebar wa) ke b (lebar wb), dengan sisi bayangan. */
    fun limb(a: Offset, b: Offset, wa: Float, wb: Float, col: Color, colD: Color) {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        val p = Path().apply {
            moveTo(a.x + nx * wa / 2, a.y + ny * wa / 2)
            lineTo(b.x + nx * wb / 2, b.y + ny * wb / 2)
            quadraticTo(b.x + dx / len * wb * 0.7f, b.y + dy / len * wb * 0.7f, b.x - nx * wb / 2, b.y - ny * wb / 2)
            lineTo(a.x - nx * wa / 2, a.y - ny * wa / 2)
            quadraticTo(a.x - dx / len * wa * 0.7f, a.y - dy / len * wa * 0.7f, a.x + nx * wa / 2, a.y + ny * wa / 2)
            close()
        }
        drawPath(p, col)
        val s = Path().apply {
            moveTo(a.x, a.y); lineTo(b.x, b.y)
            lineTo(b.x - nx * wb, b.y - ny * wb); lineTo(a.x - nx * wa, a.y - ny * wa); close()
        }
        shade(p, s, colD)
        drawPath(p, Outline, style = stroke)
    }

    // ---------- Bayangan tanah ----------
    if (!pose.mounted) drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(cx - 19f * u, yl(96.5f) - 2.6f * u), size = Size(38f * u, 5.2f * u))

    // ---------- Sayap / ekor ----------
    if (look.race == Race.ANGEL) listOf(-1f, 1f).forEach { s ->
        val p = Path().apply {
            moveTo(x(s * 5), y(47f))
            cubicTo(x(s * 24), y(30f), x(s * 34), y(36f), x(s * 31), y(48f))
            cubicTo(x(s * 27), y(54f), x(s * 22), y(55f), x(s * 18), y(56f))
            cubicTo(x(s * 14), y(58f), x(s * 10), y(57f), x(s * 5), y(55f))
            close()
        }
        fillOutB(p, vgrad(y(32f), y(58f), Color.White, Color(0xFFD7E3F2)))
        drawLine(Color(0xFFB0BEC5), Offset(x(s * 12), y(52f)), Offset(x(s * 26), y(45f)), strokeWidth = line * 0.8f)
    }
    if (look.race == Race.DEMON) listOf(-1f, 1f).forEach { s ->
        val p = Path().apply {
            moveTo(x(s * 5), y(47f)); lineTo(x(s * 30), y(30f)); lineTo(x(s * 26), y(39f)); lineTo(x(s * 32), y(45f))
            lineTo(x(s * 22), y(48f)); lineTo(x(s * 25), y(54f)); lineTo(x(s * 5), y(55f)); close()
        }
        fillOutB(p, vgrad(y(30f), y(55f), Color(0xFF5E2B73), Color(0xFF2A1233)))
    }
    if (look.race == Race.DEMON || look.race == Race.BEASTKIN) {
        val p = Path().apply {
            moveTo(x(4f), yl(64f))
            cubicTo(x(26f), yl(70f), x(30f), yl(56f + swing * 2), x(22f), yl(50f))
        }
        val wd = (if (look.race == Race.DEMON) 2.6f else 5f) * u
        curve(p, Outline, wd + line * 2)
        curve(p, if (look.race == Race.DEMON) Color(0xFF3B1F4A) else hair, wd)
    }

    // ---------- Geometri kepala ----------
    val hs = 1.12f
    val hcY = y(24.6f)
    fun hx(n: Float) = cx + n * u * hs
    fun hy(n: Float) = hcY + n * u * hs
    val style = look.hairStyle

    // ---------- Rambut belakang ----------
    val backHair = Path().apply {
        moveTo(hx(-15.5f), hy(6f))
        cubicTo(hx(-19f), hy(-6f), hx(-14f), hy(-19f), hx(0f), hy(-19.5f))
        cubicTo(hx(14f), hy(-19f), hx(19f), hy(-6f), hx(15.5f), hy(6f))
        if (style == HairStyle.LONG) {
            cubicTo(hx(17f), hy(18f), hx(18f), hy(30f), hx(14f), hy(40f))
            lineTo(hx(9f), hy(35f)); lineTo(hx(5f), hy(41f)); lineTo(hx(0f), hy(35f))
            lineTo(hx(-5f), hy(41f)); lineTo(hx(-9f), hy(35f)); lineTo(hx(-14f), hy(40f))
            cubicTo(hx(-18f), hy(30f), hx(-17f), hy(18f), hx(-15.5f), hy(6f))
        } else {
            lineTo(hx(13f), hy(12f)); lineTo(hx(10f), hy(9f)); lineTo(hx(-10f), hy(9f)); lineTo(hx(-13f), hy(12f))
        }
        close()
    }
    if (style == HairStyle.TWIN_TAILS) listOf(-1f, 1f).forEach { s ->
        val p = Path().apply {
            moveTo(hx(s * 12), hy(-12f))
            cubicTo(hx(s * 26), hy(-10f), hx(s * 25 + swing), hy(14f), hx(s * 19), hy(34f))
            cubicTo(hx(s * 18), hy(22f), hx(s * 16), hy(6f), hx(s * 12), hy(-4f))
            close()
        }
        fillOutB(p, vgrad(hy(-12f), hy(34f), hair, hairD))
        drawCircle(accent, radius = 1.8f * u, center = Offset(hx(s * 13.5f), hy(-10f)))
    }
    if (style == HairStyle.PONYTAIL) {
        val p = Path().apply {
            moveTo(hx(6f), hy(-17f))
            cubicTo(hx(26f), hy(-20f), hx(24f + swing), hy(8f), hx(17f), hy(26f))
            cubicTo(hx(17f), hy(12f), hx(15f), hy(-4f), hx(9f), hy(-10f))
            close()
        }
        fillOutB(p, vgrad(hy(-18f), hy(26f), hair, hairD))
    }
    fillOutB(backHair, vgrad(hy(-19f), hy(30f), hair, hairD))

    // ---------- Kaki + bot ----------
    val hip = yl(65f)
    // Langkah: kaki maju-mundur bergantian, kaki yang terayun terangkat.
    val spread = 7f + stance * 3f
    val stepL = strideS * 4.5f - stance * 2f
    val stepR = -strideS * 4.5f + stance * 2f
    val ankL = Offset(x(-spread + stepL), yl(84.5f - kotlin.math.max(0f, strideC) * 3f))
    val ankR = Offset(x(spread + stepR), yl(84.5f - kotlin.math.max(0f, -strideC) * 3f))
    if (!pose.mounted) listOf(Offset(x(-5f), hip + stance * 1.5f * u) to ankL, Offset(x(5f), hip + stance * 1.5f * u) to ankR).forEach { (a, f) ->
        limb(a, f, 10.5f * u, 8.5f * u, outD, lerp(outD, Color.Black, 0.25f))
    }
    val bootC = Color(0xFF7B5236)
    val bootD = Color(0xFF4A2F1F)
    val bootL = Color(0xFFA0704C)
    val k = 1.15f * u
    if (!pose.mounted) listOf(ankL to -1f, ankR to 1f).forEach { (f, s) ->
        val bx = f.x
        val by = f.y
        val p = Path().apply {
            moveTo(bx - 4.6f * k, by - 6f * k)
            lineTo(bx + 4.6f * k, by - 6f * k)
            cubicTo(bx + 5f * k, by + 2f * k, bx + (6.4f + s * 0.6f) * k, by + 6f * k, bx + (6f + s * 0.5f) * k, by + 10.5f * k)
            lineTo(bx + (-6f + s * 0.5f) * k, by + 10.5f * k)
            cubicTo(bx + (-6.4f + s * 0.6f) * k, by + 6f * k, bx - 5f * k, by + 2f * k, bx - 4.6f * k, by - 6f * k)
            close()
        }
        fillOutB(p, if (s < 0) hgrad(bx - 6f * k, bx + 6f * k, bootL, bootC, bootD) else hgrad(bx - 6f * k, bx + 6f * k, bootC, bootC, bootD))
        val cuff = Path().apply {
            moveTo(bx - 5.2f * k, by - 7f * k); lineTo(bx + 5.2f * k, by - 7f * k)
            lineTo(bx + 5f * k, by - 3.2f * k); lineTo(bx - 5f * k, by - 3.2f * k); close()
        }
        fillOut(cuff, bootD)
        drawCircle(Color(0xFFE0C070), radius = 0.7f * k, center = Offset(bx + s * 2.5f * k, by - 5.1f * k))
        val sole = Path().apply {
            moveTo(bx + (-6.3f + s * 0.5f) * k, by + 9f * k); lineTo(bx + (6.3f + s * 0.5f) * k, by + 9f * k)
            lineTo(bx + (6f + s * 0.5f) * k, by + 11.2f * k); lineTo(bx + (-6f + s * 0.5f) * k, by + 11.2f * k); close()
        }
        fillOut(sole, Color(0xFF3A2418))
        drawOval(Color.White.copy(alpha = 0.22f), topLeft = Offset(bx - 3.7f * k, by + 3.8f * k), size = Size(4.4f * k, 2.4f * k))
    }

    // ---------- Badan ----------
    val shY = y(44.5f)
    val hem = when {
        robe -> yl(89f)
        female -> yl(68f)
        else -> yl(69f)
    }
    val hemW = when {
        robe -> 15f
        female -> 13f
        else -> 11.5f
    }
    val torso = Path().apply {
        moveTo(x(-9.5f), shY)
        quadraticTo(x(0f), shY - 1.5f * u, x(9.5f), shY)
        cubicTo(x(10.5f), y(50f), x(8.5f), y(54f), x(8.5f), y(57f))
        lineTo(x(hemW + if (robe) stepR * 0.3f else 0f), hem)
        quadraticTo(x(0f), hem + 1.5f * u, x(-hemW + if (robe) stepL * 0.3f else 0f), hem)
        lineTo(x(-8.5f), y(57f))
        cubicTo(x(-8.5f), y(54f), x(-10.5f), y(50f), x(-9.5f), shY)
        close()
    }
    drawPath(torso, vgrad(shY, hem, outL, outfit, outfit))
    val torsoShade = Path().apply {
        moveTo(x(3f), shY - 2f * u)
        cubicTo(x(6f), y(52f), x(4f), y(60f), x(6f), hem + 2f * u)
        lineTo(x(20f), hem + 2f * u); lineTo(x(20f), shY - 2f * u); close()
    }
    shade(torso, torsoShade, Color.Black.copy(alpha = 0.22f))
    drawPath(torso, Outline, style = stroke)
    curve(Path().apply { moveTo(x(-hemW + 0.8f), hem - 1.6f * u); quadraticTo(x(0f), hem - 0.1f * u, x(hemW - 0.8f), hem - 1.6f * u) }, trim, 0.8f * u)
    if (!robe) {
        drawLine(trim, Offset(x(-2.5f), y(46f)), Offset(x(-2.5f), hem - u), strokeWidth = 0.8f * u)
        drawLine(trim, Offset(x(2.5f), y(46f)), Offset(x(2.5f), hem - u), strokeWidth = 0.8f * u)
    }
    if (cls == CharClass.ARCHER || cls == CharClass.SWORDSMAN || cls == CharClass.ASSASSIN) {
        val vest = Path().apply { moveTo(x(-6.5f), y(47f)); lineTo(x(6.5f), y(47f)); lineTo(x(6.5f), y(58f)); lineTo(x(-6.5f), y(58f)); close() }
        if (cls == CharClass.ASSASSIN) fillOut(vest, Color(0xFF2B2B33)) else fillOutB(vest, vgrad(y(47f), y(58f), Color(0xFFA8754A), Color(0xFF7A4E2E)))
        val lace = Color(0xCCFFF0C8)
        for (i in 0 until 3) {
            val yy = y(49.5f + i * 2.6f)
            drawLine(lace, Offset(x(-1.5f), yy), Offset(x(1.5f), yy + 1.4f * u), strokeWidth = 0.5f * u)
            drawLine(lace, Offset(x(1.5f), yy), Offset(x(-1.5f), yy + 1.4f * u), strokeWidth = 0.5f * u)
        }
        seg(Offset(x(-8f), y(45f)), Offset(x(6f), y(57f)), 1.6f * u, Color(0xFF5A3A22))
    }
    if (cls == CharClass.KNIGHT) {
        val plate = Path().apply {
            moveTo(x(-8f), y(46f)); quadraticTo(x(0f), y(44.5f), x(8f), y(46f))
            lineTo(x(7.5f), y(55f)); quadraticTo(x(0f), y(60f), x(-7.5f), y(55f)); close()
        }
        fillOutB(plate, hgrad(x(-8f), x(8f), Color(0xFFF4F6F8), Color(0xFFB8C2CC), Color(0xFF7C8894)))
        drawLine(accent, Offset(x(0f), y(47.5f)), Offset(x(0f), y(56f)), strokeWidth = 0.9f * u)
        drawLine(accent, Offset(x(-3f), y(50f)), Offset(x(3f), y(50f)), strokeWidth = 0.9f * u)
    }
    if (robe) {
        drawLine(if (cls == CharClass.CLERIC) Color(0xFFFFD54F) else accent, Offset(x(0f), y(46f)), Offset(x(0f), hem - 0.5f * u), strokeWidth = 1.1f * u)
    }
    val beltY = y(59f)
    fillOut(Path().apply { moveTo(x(-9f), beltY - 1.3f * u); lineTo(x(9f), beltY - 1.3f * u); lineTo(x(9.3f), beltY + 1.3f * u); lineTo(x(-9.3f), beltY + 1.3f * u); close() }, Color(0xFF4E342E))
    fillOut(Path().apply { addRect(Rect(x(-1.6f), beltY - 1.7f * u, x(-1.6f) + 3.2f * u, beltY + 1.7f * u)) }, Color(0xFFFFC94A))
    curve(Path().apply { moveTo(x(-5f), shY - 0.8f * u); lineTo(x(0f), y(48.5f)); lineTo(x(5f), shY - 0.8f * u) }, accent, 1.2f * u)
    if (cls == CharClass.ASSASSIN) {
        val scarf = Path().apply {
            moveTo(x(-8f), y(43f)); quadraticTo(x(0f), y(48f), x(8f), y(43f))
            lineTo(x(8f), y(46.5f)); quadraticTo(x(0f), y(51f), x(-8f), y(46.5f)); close()
        }
        fillOut(scarf, Color(0xFF30343C))
        fillOut(Path().apply { moveTo(x(5f), y(46f)); lineTo(x(14f + swing * 2), y(56f)); lineTo(x(10f + swing * 2), y(57f)); lineTo(x(3f), y(48f)); close() }, Color(0xFF30343C))
    }

    // ---------- Leher ----------
    drawRect(skinD, topLeft = Offset(x(-2.6f), hy(12f)), size = Size(5.2f * u * 1.15f, y(45f) - hy(12f)))

    // ---------- Lengan + senjata ----------
    val shL = Offset(x(-9.5f), y(46.5f))
    val shR = Offset(x(9.5f), y(46.5f))
    // ----- Pose lengan: idle/jalan → kuda-kuda → fase serangan -----
    val (wind, strike, recover) = swingPhases(pose.swing)
    val attacking = pose.swing > 0f
    val oddCombo = pose.combo % 2 == 1
    val sword = cls == CharClass.SWORDSMAN || cls == CharClass.KNIGHT
    val caster = cls == CharClass.MAGE || cls == CharClass.CLERIC
    // Posisi dasar tangan senjata + sudut senjata (derajat, 0 = kanan, positif = bawah)
    var hLx = -6f - strideS * 1.5f + stance * 9f
    var hLy = 59.5f - stance * 3f
    val baseAngle = mix(if (caster) -100f else -112.8f, if (caster) -80f else -55f, stance)
    var angle = baseAngle
    var hRx = 13.5f + strideS * 3f
    var hRy = 63f - kotlin.math.max(0f, strideS) * 1.5f - stance * 2f
    if (attacking) {
        when {
            sword -> {
                val upX = if (oddCombo) 8f else -9f
                val upY = if (oddCombo) 64f else 46f
                val upA = if (oddCombo) 80f else -170f
                val endX = if (oddCombo) 4f else 12f
                val endY = if (oddCombo) 46f else 60f
                val endA = if (oddCombo) -85f else 45f
                val wx = mix(hLx, upX, wind)
                val wy = mix(hLy, upY, wind)
                val wa = mix(baseAngle, upA, wind)
                val sx = mix(wx, endX, strike)
                val sy = mix(wy, endY, strike)
                val sa = mix(wa, endA, strike)
                hLx = mix(sx, hLx, recover)
                hLy = mix(sy, hLy, recover)
                angle = mix(sa, baseAngle, recover)
            }
            caster -> {
                val k = wind * (1f - recover)
                hLx = mix(hLx, 11f, k)
                hLy = mix(hLy, 52f, k)
                angle = mix(baseAngle, -45f, k)
            }
            cls == CharClass.ARCHER -> {
                val k = wind * (1f - recover)
                hLx = mix(hLx, 12f, k)
                hLy = mix(hLy, 54f, k)
                val pull = wind * (1f - strike)
                hRx = mix(hRx, 1f, pull + strike * (1f - recover) * 0.3f)
                hRy = mix(hRy, 54f, wind * (1f - recover))
            }
            cls == CharClass.ASSASSIN -> {
                val thrust = strike * (1f - recover)
                if (oddCombo) {
                    hRx = mix(hRx, 16f, thrust); hRy = mix(hRy, 55f, thrust)
                } else {
                    hLx = mix(hLx, 15f, thrust); hLy = mix(hLy, 55f, thrust)
                }
            }
        }
    }
    if (cls == CharClass.KNIGHT) {
        // Perisai diangkat saat kuda-kuda
        hRx = mix(hRx, 10f, stance)
        hRy = mix(hRy, 56f, stance)
    }
    val handL = Offset(x(hLx), y(hLy))
    val handR = Offset(x(hRx), y(hRy))
    val elL = Offset(x(-12f + (hLx + 6f) * 0.35f), y(54f + (hLy - 59.5f) * 0.4f))
    val elR = Offset(x(12.5f + (hRx - 13.5f) * 0.4f), y(54.5f + (hRy - 63f) * 0.4f))
    val atk = 0f
    // Jejak tebasan saat fase strike
    if (sword && attacking && strike > 0f && recover < 0.6f) {
        val r = 50f * u
        val a0 = if (oddCombo) 80f else -170f
        val a1 = mix(a0, if (oddCombo) -85f else 45f, strike)
        drawArc(
            Brush.sweepGradient(listOf(Color.Transparent, accent.copy(alpha = 0.7f), Color.White.copy(alpha = 0.9f)), center = handL),
            startAngle = kotlin.math.min(a0, a1), sweepAngle = kotlin.math.abs(a1 - a0), useCenter = false,
            topLeft = Offset(handL.x - r, handL.y - r), size = Size(r * 2, r * 2),
            style = Stroke(width = 5f * u * (1f - recover), cap = StrokeCap.Round),
            alpha = 1f - recover,
        )
    }
    val glove = if (cls == CharClass.ARCHER || cls == CharClass.ASSASSIN) Color(0xFF2A2A30) else skin
    val gloveD = lerp(glove, Color.Black, 0.2f)

    drawWeapon(cls, handL, handR, outfit, accent, u, line, angle, back = true)
    limb(shR, elR, 7f * u, 6f * u, outfit, outD)
    limb(elR, handR, 5.6f * u, 5f * u, glove, gloveD)
    limb(shL, elL, 7f * u, 6f * u, outfit, outD)
    limb(elL, handL, 5.6f * u, 5f * u, glove, gloveD)
    listOf(shL to elL, shR to elR).forEach { (a, b) ->
        val m = Offset(a.x + (b.x - a.x) * 0.72f, a.y + (b.y - a.y) * 0.72f)
        drawLine(trim, Offset(m.x - 2.6f * u, m.y), Offset(m.x + 2.6f * u, m.y + 0.4f * u), strokeWidth = 0.8f * u)
    }
    listOf(handL, handR).forEach { hd -> fillOut(oval(hd.x, hd.y, 3.2f * u, 3f * u), glove) }
    drawWeapon(cls, handL, handR, outfit, accent, u, line, angle, back = false)
    if (cls == CharClass.KNIGHT) listOf(-1f, 1f).forEach { s ->
        val cxp = x(s * 10f)
        fillOutB(oval(cxp, y(46f), 4.6f * u, 3.4f * u), hgrad(cxp - 4.6f * u, cxp + 4.6f * u, Color(0xFFF4F6F8), Color(0xFF8C98A4)))
    }

    // ---------- Telinga ----------
    if (look.race == Race.ELF) listOf(-1f, 1f).forEach { s ->
        fillOut(Path().apply {
            moveTo(hx(s * 11), hy(1f)); quadraticTo(hx(s * 17), hy(-1f), hx(s * 21), hy(-7f))
            quadraticTo(hx(s * 17), hy(5f), hx(s * 11.5f), hy(6f)); close()
        }, skin)
        drawPath(Path().apply {
            moveTo(hx(s * 12.5f), hy(2f)); quadraticTo(hx(s * 17), hy(0.5f), hx(s * 19.5f), hy(-5f))
            quadraticTo(hx(s * 16), hy(3.5f), hx(s * 12.5f), hy(4.5f)); close()
        }, skinD)
    } else listOf(-1f, 1f).forEach { s ->
        if (s * turn < 0.35f) fillOut(oval(hx(s * 12 - turn * 0.8f), hy(4f), 1.8f * u * hs, 2.6f * u * hs), skin)
    }

    // ---------- Wajah ----------
    val face = Path().apply {
        moveTo(hx(-12.5f), hy(-4f))
        cubicTo(hx(-12.8f), hy(4f), hx(-11.5f), hy(9f), hx(-7f), hy(12.5f))
        quadraticTo(hx(-2.5f), hy(15.2f), hx(0f), hy(15.4f))
        quadraticTo(hx(2.5f), hy(15.2f), hx(7f), hy(12.5f))
        cubicTo(hx(11.5f), hy(9f), hx(12.8f), hy(4f), hx(12.5f), hy(-4f))
        cubicTo(hx(12f), hy(-14f), hx(-12f), hy(-14f), hx(-12.5f), hy(-4f))
        close()
    }
    drawPath(face, skin)
    shade(face, Path().apply {
        moveTo(hx(7f), hy(-12f)); cubicTo(hx(10f), hy(0f), hx(9f), hy(8f), hx(3f), hy(16f))
        lineTo(hx(16f), hy(16f)); lineTo(hx(16f), hy(-12f)); close()
    }, Color(0x38B0623A))
    shade(face, Path().apply { addRect(Rect(hx(-14f), hy(-16f), hx(14f), hy(0.5f))) }, Color(0x40965040))
    drawPath(face, Outline, style = stroke)
    listOf(-1f, 1f).forEach { s ->
        drawOval(Color(0x47FF6E6E), topLeft = Offset(hx(s * 7.5f + turn * 1.6f) - 2.6f * u, hy(8.5f) - 1.2f * u), size = Size(5.2f * u, 2.4f * u))
    }

    // Mata anime besar
    val iris = when (look.race) {
        Race.ELF -> Color(0xFF2BB3A0)
        Race.DEMON -> Color(0xFFE53935)
        Race.ANGEL -> Color(0xFFFFB300)
        Race.BEASTKIN -> Color(0xFFFFA000)
        Race.DWARF -> Color(0xFF8D6E63)
        Race.HUMAN -> Color(0xFF2E7BE0)
    }
    listOf(-1f, 1f).forEach { s ->
        val far = s * turn > 0f
        val eyeK = if (far) 1f - 0.25f * kotlin.math.abs(turn) else 1f + 0.04f * kotlin.math.abs(turn)
        val ex = hx(s * 5.6f * (if (far) 1f - 0.2f * kotlin.math.abs(turn) else 1f) + turn * 2f)
        val ey = hy(4.2f)
        if (pose.blink) {
            curve(Path().apply { moveTo(ex - 3f * u, ey + 0.5f * u); quadraticTo(ex, ey + 2f * u, ex + 3f * u, ey + 0.5f * u) }, Outline, 1.2f * u)
        } else withTransform({ scale(eyeK, 1f, pivot = Offset(ex, ey)) }) {
            val wE = 3.4f * u
            val hE = 4.4f * u
            drawOval(Color.White, topLeft = Offset(ex - wE, ey - hE), size = Size(wE * 2, hE * 2))
            drawOval(
                vgrad(ey - hE, ey + hE, lerp(iris, Color.Black, 0.55f), iris, lerp(iris, Color.White, 0.45f)),
                topLeft = Offset(ex - s * 0.2f * u - 2.9f * u, ey + 0.3f * u - 4f * u),
                size = Size(5.8f * u, 8f * u),
            )
            drawOval(lerp(iris, Color.Black, 0.7f), topLeft = Offset(ex - s * 0.2f * u - 1.4f * u, ey + 0.4f * u - 2.1f * u), size = Size(2.8f * u, 4.2f * u))
            drawOval(Color.White, topLeft = Offset(ex - 1.1f * u - 1.1f * u, ey - 1.6f * u - 1.3f * u), size = Size(2.2f * u, 2.6f * u))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 0.55f * u, center = Offset(ex + 1.2f * u, ey + 2f * u))
            curve(Path().apply { moveTo(ex - s * 3.6f * u, ey - 1.6f * u); quadraticTo(ex, ey - 5.6f * u, ex + s * 3.8f * u, ey - 2.4f * u) }, Outline, 1.5f * u)
            if (female) drawLine(Outline, Offset(ex + s * 3.6f * u, ey - 2.4f * u), Offset(ex + s * 4.8f * u, ey - 3.6f * u), strokeWidth = 0.9f * u, cap = StrokeCap.Round)
        }
        curve(Path().apply { moveTo(hx(s * 3f + turn * 2f), hy(-2.6f)); quadraticTo(hx(s * 5.5f + turn * 2f), hy(-3.8f), hx(s * 8.3f + turn * 2f), hy(-2.8f)) }, hairD, 0.9f * u)
    }
    val nose = turn * 3f
    drawLine(Color(0x99965040), Offset(hx(0.3f + nose), hy(8.4f)), Offset(hx(-0.3f + nose + turn * 0.6f), hy(9.2f)), strokeWidth = 0.6f * u, cap = StrokeCap.Round)
    val mouth = turn * 2.4f
    curve(Path().apply { moveTo(hx(-1.4f + mouth), hy(11.4f)); quadraticTo(hx(mouth), hy(12.3f), hx(1.4f + mouth), hy(11.4f)) }, Color(0xFF8D3B3B), 0.7f * u)

    if (look.race == Race.DWARF && !female) {
        fillOutB(Path().apply {
            moveTo(hx(-11f), hy(5f)); quadraticTo(hx(-9f), hy(20f), hx(0f), hy(21f)); quadraticTo(hx(9f), hy(20f), hx(11f), hy(5f))
            quadraticTo(hx(6f), hy(12f), hx(2f), hy(10.5f)); lineTo(hx(-2f), hy(10.5f)); quadraticTo(hx(-6f), hy(12f), hx(-11f), hy(5f)); close()
        }, vgrad(hy(5f), hy(21f), hair, hairD))
    }

    // ---------- Rambut depan ----------
    val hairFill = vgrad(hy(-27f), hy(12f), hair, hairL, hair, hairD)
    val cap = Path().apply {
        moveTo(hx(-15f), hy(2f))
        cubicTo(hx(-17.5f), hy(-12f), hx(-11f), hy(-19.5f), hx(0f), hy(-19.5f))
        cubicTo(hx(11f), hy(-19.5f), hx(17.5f), hy(-12f), hx(15f), hy(2f))
        lineTo(hx(12f), hy(-6f)); lineTo(hx(-12f), hy(-6f)); close()
    }
    /** Helai rambut runcing dari akar (rx,ry) lebar bw ke ujung (tx,ty); k = lengkung sapuan. */
    fun lock(rx: Float, ry: Float, bw: Float, tx: Float, ty: Float, kk: Float) {
        val p = Path().apply {
            moveTo(hx(rx - bw), hy(ry))
            cubicTo(hx(rx - bw + kk), hy(ry + (ty - ry) * 0.5f), hx(tx - bw * 0.35f + kk * 0.5f), hy(ty - (ty - ry) * 0.2f), hx(tx), hy(ty))
            cubicTo(hx(tx + bw * 0.15f + kk * 0.5f), hy(ty - (ty - ry) * 0.45f), hx(rx + bw * 0.9f + kk), hy(ry + (ty - ry) * 0.3f), hx(rx + bw), hy(ry))
        }
        drawPath(p, hairFill)
        drawPath(p, Outline, style = stroke)
        // Tutup garis akar supaya menyatu dengan topi rambut
        clipPath(cap) {
            drawRect(hairFill, topLeft = Offset(hx(rx - bw - 0.6f), hy(ry - 1.2f)), size = Size((bw * 2 + 1.2f) * u * hs, 2.2f * u * hs))
        }
    }
    fun locks(vararg l: FloatArray) = l.forEach { lock(it[0], it[1], it[2], it[3], it[4], it[5]) }

    fillOutB(cap, hairFill)
    when (style) {
        HairStyle.SPIKY -> {
            locks(
                floatArrayOf(-14f, -12f, 4f, -22f, -19f, -2f), floatArrayOf(-8f, -16f, 4f, -12f, -25f, -1f),
                floatArrayOf(0f, -17f, 4f, 2f, -26f, 1f), floatArrayOf(8f, -16f, 4f, 14f, -24f, 2f),
                floatArrayOf(13f, -11f, 4f, 22f, -17f, 2f), floatArrayOf(15f, -4f, 3f, 21f, -6f, 1f),
                floatArrayOf(-15f, -4f, 3f, -21f, -5f, -1f),
            )
            fillOutB(cap, hairFill)
            locks(
                floatArrayOf(-11f, -10f, 3.5f, -12.5f, 6f, -1f), floatArrayOf(-6f, -12f, 3.8f, -6f, 3f, 1f),
                floatArrayOf(-1f, -13f, 3.8f, 0.5f, 5f, 0.5f), floatArrayOf(4f, -12f, 3.6f, 6.5f, 2f, 1f),
                floatArrayOf(9f, -10f, 3.4f, 12f, 6f, 1.5f), floatArrayOf(-13f, -6f, 2.6f, -13.5f, 11f, -0.5f),
                floatArrayOf(13f, -6f, 2.6f, 13.5f, 11f, 0.5f),
            )
        }
        HairStyle.SHORT -> locks(
            floatArrayOf(-12f, -9f, 3.5f, -12.5f, 8f, -1f), floatArrayOf(-7f, -13f, 4.5f, -9f, 2f, -2f),
            floatArrayOf(-1f, -14f, 5f, -4f, 4f, -2.5f), floatArrayOf(5f, -13f, 4.5f, 1f, 1f, -2f),
            floatArrayOf(10f, -10f, 3.5f, 8f, 0f, -1.5f), floatArrayOf(13f, -6f, 2.8f, 13f, 10f, 0.5f),
        )
        else -> {
            locks(
                floatArrayOf(-10f, -11f, 4f, -9f, 4f, -1.5f), floatArrayOf(-4f, -14f, 4f, -3.5f, 4f, -1f),
                floatArrayOf(3f, -14f, 4f, 3.5f, 3f, 1f), floatArrayOf(9f, -11f, 4f, 9.5f, 4f, 1.5f),
            )
            locks(floatArrayOf(-13f, -6f, 3f, -13f, 17f, -1f), floatArrayOf(13f, -6f, 3f, 13f, 17f, 1f))
        }
    }
    // Kilau rambut
    curve(Path().apply { moveTo(hx(-9f), hy(-13f)); quadraticTo(hx(-3f), hy(-17f), hx(3f), hy(-16f)) }, Color.White.copy(alpha = 0.45f), 1.3f * u)
    drawLine(Color.White.copy(alpha = 0.45f), Offset(hx(5.5f), hy(-15.5f)), Offset(hx(8f), hy(-14.3f)), strokeWidth = 1.3f * u, cap = StrokeCap.Round)

    // ---------- Aksesori ras / class ----------
    when (look.race) {
        Race.BEASTKIN -> listOf(-1f, 1f).forEach { s ->
            fillOut(Path().apply { moveTo(hx(s * 5), hy(-16f)); lineTo(hx(s * 13), hy(-28f)); lineTo(hx(s * 15), hy(-11f)); close() }, hair)
            drawPath(Path().apply { moveTo(hx(s * 8), hy(-16f)); lineTo(hx(s * 12.5f), hy(-24f)); lineTo(hx(s * 13.5f), hy(-13f)); close() }, Color(0xFFF8BBD0))
        }
        Race.DEMON -> listOf(-1f, 1f).forEach { s ->
            fillOutB(Path().apply {
                moveTo(hx(s * 6), hy(-16f)); quadraticTo(hx(s * 8), hy(-27f), hx(s * 17), hy(-27f))
                quadraticTo(hx(s * 12), hy(-22f), hx(s * 11), hy(-14f)); close()
            }, vgrad(hy(-27f), hy(-14f), Color(0xFFBDBDBD), Color(0xFF212121)))
        }
        Race.ANGEL -> {
            drawOval(Color(0x66FFF59D), topLeft = Offset(hx(0f) - 10f * u, hy(-24f) - 3f * u), size = Size(20f * u, 6f * u))
            drawOval(Color(0xFFFFD54F), topLeft = Offset(hx(0f) - 8.5f * u, hy(-24f) - 2.2f * u), size = Size(17f * u, 4.4f * u), style = Stroke(width = 1.3f * u))
        }
        else -> Unit
    }
    if (cls == CharClass.MAGE) {
        fillOutB(Path().apply {
            moveTo(hx(-21f), hy(-10f)); quadraticTo(hx(0f), hy(-15f), hx(21f), hy(-10f)); lineTo(hx(8f), hy(-17f))
            quadraticTo(hx(6f), hy(-28f), hx(15f), hy(-32f)); quadraticTo(hx(-2f), hy(-29f), hx(-8f), hy(-17f)); close()
        }, vgrad(hy(-32f), hy(-10f), outL, outD))
        curve(Path().apply { moveTo(hx(-8.5f), hy(-15.5f)); quadraticTo(hx(0f), hy(-17f), hx(8.5f), hy(-15.5f)) }, accent, 1.8f * u)
    }
}

private fun DrawScope.drawWeapon(
    cls: CharClass, hL: Offset, hR: Offset, outfit: Color, accent: Color,
    u: Float, line: Float, angleDeg: Float, back: Boolean,
) {
    val gold = Color(0xFFFFC94A)
    val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun seg(a: Offset, b: Offset, wd: Float, c: Color) {
        drawLine(Outline, a, b, strokeWidth = wd + line * 2, cap = StrokeCap.Round)
        drawLine(c, a, b, strokeWidth = wd, cap = StrokeCap.Round)
    }
    fun fillOutB(p: Path, b: Brush) { drawPath(p, b); drawPath(p, Outline, style = stroke) }
    fun fillOut(p: Path, c: Color) { drawPath(p, c); drawPath(p, Outline, style = stroke) }
    when (cls) {
        CharClass.SWORDSMAN, CharClass.KNIGHT -> {
            // Saat menyerang, pedang berayun ke depan.
            val rad = Math.toRadians(angleDeg.toDouble())
            val ux = kotlin.math.cos(rad).toFloat()
            val uy = kotlin.math.sin(rad).toFloat()
            val nx = -uy
            val ny = ux
            val tip = Offset(hL.x + ux * 52f * u, hL.y + uy * 52f * u)
            val pommel = Offset(hL.x - ux * 5f * u, hL.y - uy * 5f * u)
            val guard = Offset(hL.x + ux * 3f * u, hL.y + uy * 3f * u)
            if (back) {
                val bw = 1.7f * u
                val blade = Path().apply {
                    moveTo(guard.x + nx * bw, guard.y + ny * bw)
                    lineTo(tip.x - ux * 3f * u + nx * bw, tip.y - uy * 3f * u + ny * bw)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x - ux * 3f * u - nx * bw, tip.y - uy * 3f * u - ny * bw)
                    lineTo(guard.x - nx * bw, guard.y - ny * bw)
                    close()
                }
                fillOutB(blade, Brush.linearGradient(
                    listOf(Color.White, Color(0xFFC9D3DC), Color(0xFF7E8C98)),
                    start = Offset(guard.x + nx * bw, guard.y + ny * bw),
                    end = Offset(guard.x - nx * bw, guard.y - ny * bw),
                ))
                drawLine(accent.copy(alpha = 0.6f), Offset(guard.x + ux * 2f * u, guard.y + uy * 2f * u), Offset(tip.x - ux * 4f * u, tip.y - uy * 4f * u), strokeWidth = 0.5f * u)
                seg(pommel, guard, 1.8f * u, Color(0xFF5A3A22))
            } else {
                seg(Offset(guard.x + nx * 4.5f * u, guard.y + ny * 4.5f * u), Offset(guard.x - nx * 4.5f * u, guard.y - ny * 4.5f * u), 1.6f * u, gold)
                drawCircle(Outline, radius = 1.4f * u + line, center = pommel)
                drawCircle(gold, radius = 1.4f * u, center = pommel)
                if (cls == CharClass.KNIGHT) {
                    val c = Offset(hR.x + u, hR.y - 3f * u)
                    val shield = Path().apply {
                        moveTo(c.x - 8f * u, c.y - 9f * u)
                        quadraticTo(c.x, c.y - 11f * u, c.x + 8f * u, c.y - 9f * u)
                        cubicTo(c.x + 8.5f * u, c.y + 3f * u, c.x + 4f * u, c.y + 9f * u, c.x, c.y + 12f * u)
                        cubicTo(c.x - 4f * u, c.y + 9f * u, c.x - 8.5f * u, c.y + 3f * u, c.x - 8f * u, c.y - 9f * u)
                        close()
                    }
                    fillOutB(shield, Brush.horizontalGradient(
                        listOf(lerp(outfit, Color.White, 0.35f), outfit, lerp(outfit, Color.Black, 0.3f)),
                        startX = c.x - 8f * u, endX = c.x + 8f * u,
                    ))
                    drawPath(shield, gold, style = Stroke(width = 1.2f * u, join = StrokeJoin.Round))
                    drawLine(gold, Offset(c.x, c.y - 7f * u), Offset(c.x, c.y + 7f * u), strokeWidth = 1.2f * u)
                    drawLine(gold, Offset(c.x - 5f * u, c.y - 2f * u), Offset(c.x + 5f * u, c.y - 2f * u), strokeWidth = 1.2f * u)
                }
            }
        }
        CharClass.ASSASSIN -> if (!back) {
            listOf(hL to -1f, hR to 1f).forEach { (hd, s) -> seg(hd, Offset(hd.x + s * 3f * u, hd.y + 12f * u), 1.8f * u, Color(0xFFCFD8DC)) }
        }
        CharClass.MAGE, CharClass.CLERIC -> if (back) {
            val rad = Math.toRadians(angleDeg.toDouble())
            val dirX = kotlin.math.cos(rad).toFloat()
            val dirY = kotlin.math.sin(rad).toFloat()
            val top = Offset(hL.x + dirX * 34.5f * u, hL.y + dirY * 34.5f * u)
            val bot = Offset(hL.x - dirX * 22f * u, hL.y - dirY * 22f * u)
            seg(bot, top, 2.2f * u, if (cls == CharClass.MAGE) Color(0xFF8D6E63) else gold)
            if (cls == CharClass.MAGE) {
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.67f), Color.Transparent), center = top, radius = 10f * u), radius = 10f * u, center = top)
                drawCircle(Outline, radius = 3.6f * u + line, center = top)
                drawCircle(Brush.radialGradient(listOf(Color.White, accent), center = top - Offset(u, u), radius = 3.6f * u), radius = 3.6f * u, center = top)
            } else {
                seg(Offset(top.x, top.y - 4f * u), Offset(top.x, top.y + 4f * u), 2f * u, gold)
                seg(Offset(top.x - 3.5f * u, top.y - u), Offset(top.x + 3.5f * u, top.y - u), 2f * u, gold)
            }
        }
        CharClass.ARCHER -> if (!back) {
            val c = Offset(hL.x - 2f * u, hL.y)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(c.x + 4f * u, c.y - 26f * u), Offset(c.x + 4f * u, c.y + 26f * u), strokeWidth = 0.4f * u)
            val bow = Path().apply { moveTo(c.x + 4f * u, c.y - 26f * u); quadraticTo(c.x - 12f * u, c.y, c.x + 4f * u, c.y + 26f * u) }
            drawPath(bow, Outline, style = Stroke(width = 2.4f * u + line * 2, cap = StrokeCap.Round))
            drawPath(bow, Color(0xFF8B5A3C), style = Stroke(width = 2.4f * u, cap = StrokeCap.Round))
            drawCircle(Outline, radius = 3.1f * u + line, center = hL)
            drawCircle(Color(0xFF2A2A30), radius = 3.1f * u, center = hL)
        }
    }
}

/**
 * Gambar avatar di posisi dunia (kaki di [foot]) dengan tinggi [height].
 * [facing] -1..1: tanda = arah hadap (positif = kanan); nilai di antara
 * menghasilkan efek badan berputar saat berbalik arah.
 */
fun DrawScope.drawAvatarAt(look: AvatarLook, accent: Color, foot: Offset, height: Float, pose: AvatarPose, facing: Float) {
    val w = height * AVATAR_ASPECT
    val (wind, strike, recover) = swingPhases(pose.swing)
    val strikePeak = strike * (1f - recover)
    // Condong ke depan saat jalan / menebas, ke belakang saat ancang-ancang atau terkena pukulan
    val lean = (if (pose.isWalking) 5f else 0f) + strikePeak * 9f - wind * (1f - strike) * 5f - pose.hurt * 10f
    val lunge = strikePeak * w * 0.08f - pose.hurt * w * 0.05f
    val sx = (if (facing < 0f) -1f else 1f) * kotlin.math.abs(facing).coerceIn(0.15f, 1f)
    withTransform({
        translate(foot.x - w / 2f, foot.y - height * AVATAR_FOOT)
        scale(sx, 1f, pivot = Offset(w / 2f, 0f))
        translate(lunge, 0f)
        rotate(lean, pivot = Offset(w / 2f, height * AVATAR_FOOT))
    }) {
        drawAvatar(look, accent, w, height, pose)
    }
}
