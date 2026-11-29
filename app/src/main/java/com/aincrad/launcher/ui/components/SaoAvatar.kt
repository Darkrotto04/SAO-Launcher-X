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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Rasio lebar : tinggi avatar penuh. */
const val AVATAR_ASPECT = 0.5f

/** Titik telapak kaki (fraksi tinggi) — dipakai untuk menaruh avatar di tanah. */
const val AVATAR_FOOT = 0.983f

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
    val fullHeight = size * 3.6f
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        SaoAvatar(
            look = look,
            accent = accent,
            animated = false,
            modifier = Modifier
                .requiredSize(width = fullHeight * AVATAR_ASPECT, height = fullHeight)
                .offset(y = fullHeight * 0.375f),
        )
    }
}

/**
 * Avatar bergaya anime (±6 kepala), satuan U = h/100, lebar = 50U.
 * Dipakai juga oleh renderer field, kota dan arena.
 */
fun DrawScope.drawAvatar(look: AvatarLook, accent: Color, w: Float, h: Float, pose: AvatarPose) {
    val u = h / 100f
    val cx = w / 2f
    val walkAmt = if (pose.isWalking) 1f else 0f
    val strideS = sin(pose.walkPhase) * walkAmt
    val strideC = cos(pose.walkPhase) * walkAmt
    val stance = pose.stance * (1f - walkAmt)
    val turn = pose.turn.coerceIn(-1f, 1f)
    val bob = pose.bob + (abs(sin(pose.walkPhase)) - 0.5f) * 1.2f * u * walkAmt + stance * 2f * u
    fun x(n: Float) = cx + n * u
    fun y(n: Float) = n * u + bob
    fun yl(n: Float) = n * u

    val hair = Color(AvatarPalette.hair[look.hairColor])
    val hairD = lerp(hair, Color.Black, 0.4f)
    val hairL = lerp(hair, Color.White, 0.35f)
    val cloth = Color(AvatarPalette.outfit[look.outfitColor])
    val clothD = lerp(cloth, Color.Black, 0.35f)
    val clothL = lerp(cloth, Color.White, 0.25f)
    val baseSkin = Color(AvatarPalette.skin[look.skinTone])
    val skin = if (look.race == Race.DEMON) lerp(baseSkin, Color(0xFFB39DDB), 0.25f) else baseSkin
    val skinD = lerp(skin, Color(0xFFA0522D), 0.3f)
    val dark = Color(0xFF1E2026)
    val darkL = Color(0xFF34373F)
    val steel = Color(0xFFD9DEE4)
    val steelD = Color(0xFF8A939E)
    val female = look.gender == Gender.FEMALE
    val cls = look.charClass
    val robe = cls == CharClass.MAGE || cls == CharClass.CLERIC
    val line = 0.55f * u
    val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun cols(a: Color, b: Color, c: Color, d: Color) = listOf(a, b, c, d).filter { it != Color.Unspecified }
    fun vg(y0: Float, y1: Float, a: Color, b: Color, c: Color = Color.Unspecified, d: Color = Color.Unspecified) =
        Brush.verticalGradient(cols(a, b, c, d), startY = y0, endY = y1)
    fun hg(x0: Float, x1: Float, a: Color, b: Color, c: Color = Color.Unspecified, d: Color = Color.Unspecified) =
        Brush.horizontalGradient(cols(a, b, c, d), startX = x0, endX = x1)
    fun fillOutB(p: Path, b: Brush) { drawPath(p, b); drawPath(p, Outline, style = stroke) }
    fun fillOut(p: Path, c: Color) { drawPath(p, c); drawPath(p, Outline, style = stroke) }
    fun shade(clip: Path, p: Path, c: Color) { clipPath(clip) { drawPath(p, c) } }
    fun curve(p: Path, c: Color, wd: Float) = drawPath(p, c, style = Stroke(width = wd, cap = StrokeCap.Round, join = StrokeJoin.Round))
    fun oval(cxp: Float, cyp: Float, rx: Float, ry: Float) = Path().apply { addOval(Rect(cxp - rx, cyp - ry, cxp + rx, cyp + ry)) }
    fun seg(a: Offset, b: Offset, wd: Float, c: Color) {
        drawLine(Outline, a, b, strokeWidth = wd + line * 2, cap = StrokeCap.Round)
        drawLine(c, a, b, strokeWidth = wd, cap = StrokeCap.Round)
    }
    /** Segmen badan meruncing dengan sisi bayangan. */
    fun limb(a: Offset, b: Offset, wa: Float, wb: Float, col: Color, colD: Color): Path {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        val p = Path().apply {
            moveTo(a.x + nx * wa / 2, a.y + ny * wa / 2)
            lineTo(b.x + nx * wb / 2, b.y + ny * wb / 2)
            quadraticTo(b.x + dx / len * wb * 0.6f, b.y + dy / len * wb * 0.6f, b.x - nx * wb / 2, b.y - ny * wb / 2)
            lineTo(a.x - nx * wa / 2, a.y - ny * wa / 2)
            quadraticTo(a.x - dx / len * wa * 0.6f, a.y - dy / len * wa * 0.6f, a.x + nx * wa / 2, a.y + ny * wa / 2)
            close()
        }
        drawPath(p, col)
        val s = Path().apply {
            moveTo(a.x - nx * wa * 0.1f, a.y - ny * wa * 0.1f)
            lineTo(b.x - nx * wb * 0.1f, b.y - ny * wb * 0.1f)
            lineTo(b.x - nx * wb, b.y - ny * wb)
            lineTo(a.x - nx * wa, a.y - ny * wa)
            close()
        }
        shade(p, s, colD)
        drawPath(p, Outline, style = stroke)
        return p
    }
    /** Titik tengah a-b digeser tegak lurus (untuk lutut/siku). */
    fun bend(a: Offset, b: Offset, amt: Float): Offset {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        return Offset((a.x + b.x) / 2f - dy / len * amt, (a.y + b.y) / 2f + dx / len * amt)
    }
    /** Pola sisik heksagon (zirah) di dalam [clip]. */
    fun hexes(clip: Path, x0: Float, y0: Float, x1: Float, y1: Float, r: Float, c: Color) {
        val grid = Path()
        var yy = y0
        var row = 0
        while (yy < y1) {
            var xx = x0 + (row % 2) * r * 0.87f
            while (xx < x1) {
                for (k in 0..5) {
                    val a = (PI / 6 + k * PI / 3).toFloat()
                    val px = xx + cos(a) * r
                    val py = yy + sin(a) * r
                    if (k == 0) grid.moveTo(px, py) else grid.lineTo(px, py)
                }
                grid.close()
                xx += r * 1.73f
            }
            yy += r * 1.5f
            row++
        }
        clipPath(clip) { drawPath(grid, c, style = Stroke(width = u * 0.22f)) }
    }

    // ---------- Bayangan tanah ----------
    if (!pose.mounted) drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(cx - 16f * u, yl(98.5f) - 2f * u), size = Size(32f * u, 4f * u))

    // ---------- Sayap & ekor ----------
    if (look.race == Race.DEMON || look.race == Race.ANGEL) listOf(-1f, 1f).forEach { s ->
        val demon = look.race == Race.DEMON
        val p = Path().apply {
            moveTo(x(s * 4), y(25f))
            if (demon) {
                lineTo(x(s * 22), y(6f)); lineTo(x(s * 21), y(14f)); lineTo(x(s * 27), y(20f)); lineTo(x(s * 20), y(24f))
                lineTo(x(s * 23), y(31f)); lineTo(x(s * 15), y(31f)); lineTo(x(s * 15), y(38f)); lineTo(x(s * 5), y(34f))
            } else {
                cubicTo(x(s * 18), y(6f), x(s * 27), y(12f), x(s * 25), y(24f))
                cubicTo(x(s * 22), y(32f), x(s * 15), y(36f), x(s * 5), y(34f))
            }
            close()
        }
        fillOutB(p, if (demon) vg(y(6f), y(38f), Color(0xFF3A1A2E), Color(0xFF6B1F2F)) else vg(y(6f), y(36f), Color.White, Color(0xFFD6E2F0)))
    }
    if (look.race == Race.DEMON || look.race == Race.BEASTKIN) {
        val p = Path().apply { moveTo(x(2f), y(44f)); cubicTo(x(16f), y(52f), x(20f), y(70f + strideS * 2), x(13f), y(78f)) }
        val wd = (if (look.race == Race.DEMON) 1.6f else 4f) * u
        curve(p, Outline, wd + line * 2)
        curve(p, if (look.race == Race.DEMON) Color(0xFF3A1A2E) else hair, wd)
    }

    // ---------- Geometri kepala ----------
    val hs = 1.22f
    val hcY = y(11.6f)
    fun hx(n: Float) = cx + n * u * hs
    fun hy(n: Float) = hcY + n * u * hs
    val style = look.hairStyle

    // ---------- Rambut belakang ----------
    run {
        val len = when (style) {
            HairStyle.LONG -> 26f
            HairStyle.SHORT -> 6f
            else -> 10f
        }
        val p = Path().apply {
            moveTo(hx(-6.8f), hy(2f))
            cubicTo(hx(-8f), hy(-5f), hx(-5f), hy(-9.2f), hx(0f), hy(-9.2f))
            cubicTo(hx(5f), hy(-9.2f), hx(8f), hy(-5f), hx(6.8f), hy(2f))
            lineTo(hx(6f), hy(len)); lineTo(hx(3.5f), hy(len - 3)); lineTo(hx(1f), hy(len + 1)); lineTo(hx(-1.5f), hy(len - 3))
            lineTo(hx(-4f), hy(len)); lineTo(hx(-6.5f), hy(len - 2))
            close()
        }
        if (style == HairStyle.PONYTAIL) {
            val t = Path().apply {
                moveTo(hx(2f), hy(-8f))
                cubicTo(hx(12f), hy(-11f), hx(12f + strideS * 0.6f), hy(4f), hx(9f), hy(18f))
                cubicTo(hx(8f), hy(8f), hx(7f), hy(-2f), hx(4f), hy(-5f))
                close()
            }
            fillOutB(t, vg(hy(-10f), hy(18f), hair, hairD))
            drawRect(cloth, topLeft = Offset(hx(4f), hy(-8f)), size = Size(1.4f * u * hs, 1.6f * u * hs))
        }
        if (style == HairStyle.TWIN_TAILS) listOf(-1f, 1f).forEach { s ->
            val t = Path().apply {
                moveTo(hx(s * 5), hy(-6f))
                cubicTo(hx(s * 12), hy(-5f), hx(s * 11 + strideS * 0.5f), hy(12f), hx(s * 8), hy(24f))
                cubicTo(hx(s * 8), hy(12f), hx(s * 7), hy(0f), hx(s * 5), hy(-2f))
                close()
            }
            fillOutB(t, vg(hy(-6f), hy(24f), hair, hairD))
        }
        fillOutB(p, vg(hy(-9f), hy(len), hair, hairD))
    }

    // ---------- Kaki ----------
    val hipY = 45f + stance * 1.5f
    val spread = 4.3f + stance * 3.2f
    val stepL = strideS * 6f - stance * 2.5f
    val stepR = -strideS * 6f + stance * 2.5f
    val ankL = Offset(x(-spread + stepL), yl(88.5f - max(0f, strideC) * 4f))
    val ankR = Offset(x(spread + stepR), yl(88.5f - max(0f, -strideC) * 4f))
    val hipL = Offset(x(-4f), yl(hipY))
    val hipR = Offset(x(4f), yl(hipY))
    val kneeL = bend(hipL, ankL, -(1.6f + stance * 2.4f + max(0f, strideC) * 2f))
    val kneeR = bend(hipR, ankR, -(1.6f + stance * 2.4f + max(0f, -strideC) * 2f))
    val pants = if (robe) clothD else dark
    val greave = cls == CharClass.KNIGHT || cls == CharClass.SWORDSMAN
    if (!pose.mounted) listOf(Triple(hipL, kneeL, ankL), Triple(hipR, kneeR, ankR)).forEach { (hp, kn, an) ->
        val pantsD = lerp(pants, Color.Black, 0.3f)
        limb(hp, kn, 7.6f * u, 6.2f * u, pants, pantsD)
        limb(kn, an, 6.2f * u, 4.4f * u, pants, pantsD)
        val top = Offset(kn.x + (an.x - kn.x) * 0.12f, kn.y + (an.y - kn.y) * 0.12f)
        val gp = limb(top, an, 6.6f * u, 5.4f * u, if (greave) steel else Color(0xFF5A3B28), if (greave) steelD else Color(0xFF3B2618))
        if (greave) hexes(gp, an.x - 4f * u, top.y, an.x + 4f * u, an.y, 1.1f * u, Color(0xB35A6470))
        drawLine(cloth, Offset(top.x - 2.6f * u, top.y), Offset(top.x + 2.6f * u, top.y + 0.3f * u), strokeWidth = 0.8f * u)
        if (greave) fillOutB(oval(kn.x, kn.y, 2.6f * u, 2.8f * u), hg(kn.x - 3f * u, kn.x + 3f * u, steel, steelD, Color(0xFF5E6670)))
        // Sepatu, ujungnya mengarah ke sisi hadap
        val fx = an.x + turn * 1.2f * u
        val fy = an.y
        val shoe = Path().apply {
            moveTo(fx - 2.6f * u, fy - u)
            lineTo(fx + 2.6f * u, fy - u)
            quadraticTo(fx + (3.6f + turn * 2f) * u, fy + 3.4f * u, fx + (2.8f + turn * 1.5f) * u, fy + 9.8f * u)
            lineTo(fx - 3f * u, fy + 9.8f * u)
            quadraticTo(fx - 3.4f * u, fy + 4f * u, fx - 2.6f * u, fy - u)
            close()
        }
        fillOutB(shoe, vg(fy, fy + 10f * u, Color(0xFF2A2D33), Color(0xFF121318)))
        drawRect(cloth, topLeft = Offset(fx - 2.7f * u, fy + 2.5f * u), size = Size(5.6f * u, 1.6f * u))
        drawRect(steel, topLeft = Offset(fx - 3f * u, fy + 8.4f * u), size = Size(6.2f * u, 1.4f * u))
    }

    // ---------- Badan ----------
    val shY = y(22.5f)
    val torso = Path().apply {
        moveTo(x(-9.4f), shY)
        quadraticTo(x(0f), shY - 1.2f * u, x(9.4f), shY)
        cubicTo(x(9.2f), y(28f), x(6.2f), y(33f), x(6.4f), y(39f))
        lineTo(x(7.6f), y(46f)); lineTo(x(-7.6f), y(46f)); lineTo(x(-6.4f), y(39f))
        cubicTo(x(-6.2f), y(33f), x(-9.2f), y(28f), x(-9.4f), shY)
        close()
    }
    fillOut(torso, dark)
    if (robe) {
        val r = Path().apply {
            moveTo(x(-7f), y(38f)); lineTo(x(7f), y(38f))
            lineTo(x(11f + stepR * 0.3f), yl(92f))
            quadraticTo(x(0f), yl(94f), x(-11f + stepL * 0.3f), yl(92f))
            close()
        }
        fillOutB(r, vg(y(38f), yl(94f), clothL, cloth, clothD))
        drawLine(if (cls == CharClass.CLERIC) Color(0xFFFFD54F) else accent, Offset(x(0f), y(40f)), Offset(x(0f), yl(93f)), strokeWidth = 0.9f * u)
        curve(Path().apply { moveTo(x(-11f + stepL * 0.3f), yl(91f)); quadraticTo(x(0f), yl(93f), x(11f + stepR * 0.3f), yl(91f)) }, Color(0xFFE8C66A), 0.6f * u)
    } else {
        fillOutB(Path().apply { moveTo(x(-7.6f), y(42f)); lineTo(x(-1f), y(42f)); lineTo(x(-2f), y(58f)); lineTo(x(-6f), y(56f)); lineTo(x(-9f), y(52f)); close() },
            vg(y(42f), y(58f), clothD, lerp(clothD, Color.Black, 0.3f)))
        fillOutB(Path().apply { moveTo(x(-3f), y(42f)); lineTo(x(5f), y(42f)); lineTo(x(3.5f), y(58f)); lineTo(x(0.8f), y(61f)); lineTo(x(-2f), y(58f)); close() },
            vg(y(42f), y(61f), cloth, clothD))
        fillOutB(Path().apply { moveTo(x(4f), y(42f)); lineTo(x(7.8f), y(42f)); lineTo(x(9.5f), y(52f)); lineTo(x(6f), y(55f)); close() },
            vg(y(42f), y(55f), darkL, dark))
    }
    // Pelindung dada: zirah sisik (pedang), kulit (archer/assassin), rompi kain (caster)
    val leather = cls == CharClass.ASSASSIN || cls == CharClass.ARCHER
    if (cls != CharClass.MAGE) {
        val plate = Path().apply {
            moveTo(x(-7.6f), y(22.5f)); quadraticTo(x(0f), y(21f), x(7.6f), y(22.5f))
            cubicTo(x(7.6f), y(29f), x(6f), y(33f), x(5.8f), y(38f))
            lineTo(x(0f), y(39.5f)); lineTo(x(-5.8f), y(38f))
            cubicTo(x(-6f), y(33f), x(-7.6f), y(29f), x(-7.6f), y(22.5f))
            close()
        }
        if (leather) {
            drawPath(plate, hg(x(-8f), x(8f), Color(0xFFA87650), Color(0xFF7A5132), Color(0xFF4E3220)))
            for (i in 0 until 4) {
                val yy = y(26f + i * 3f)
                drawLine(Color(0x99FFE6BE), Offset(x(-1f), yy), Offset(x(1f), yy + 1.5f * u), strokeWidth = 0.3f * u)
                drawLine(Color(0x99FFE6BE), Offset(x(1f), yy), Offset(x(-1f), yy + 1.5f * u), strokeWidth = 0.3f * u)
            }
        } else {
            drawPath(plate, hg(x(-8f), x(8f), Color.White, steel, steelD))
            hexes(plate, x(-8f), y(22f), x(8f), y(40f), 1.3f * u, Color(0xBF6E7884))
        }
        shade(plate, Path().apply { addRect(Rect(x(2.5f), y(20f), x(9.5f), y(42f))) }, Color.Black.copy(alpha = 0.15f))
        drawPath(plate, Outline, style = stroke)
    } else {
        fillOutB(Path().apply { moveTo(x(-6f), y(22.5f)); lineTo(x(0f), y(34f)); lineTo(x(6f), y(22.5f)); lineTo(x(6f), y(39f)); lineTo(x(-6f), y(39f)); close() },
            vg(y(22f), y(40f), clothL, cloth))
    }
    // Kerah tinggi
    fillOut(Path().apply { moveTo(x(-3.4f), y(19.5f)); lineTo(x(3.4f), y(19.5f)); lineTo(x(4.6f), y(23.5f)); lineTo(x(-4.6f), y(23.5f)); close() }, steel)
    drawLine(cloth, Offset(x(-4.4f), y(23.1f)), Offset(x(4.4f), y(23.1f)), strokeWidth = 0.7f * u)
    // Sabuk + tali
    fillOut(Path().apply { moveTo(x(-7.2f), y(39.5f)); lineTo(x(7.2f), y(39.5f)); lineTo(x(7.5f), y(42f)); lineTo(x(-7.5f), y(42f)); close() }, Color(0xFF5A3B28))
    fillOut(Path().apply { addRect(Rect(x(-1.4f), y(39.2f), x(1.4f), y(42.3f))) }, Color(0xFFC9CED6))
    curve(Path().apply { moveTo(x(-6.5f), y(42f)); quadraticTo(x(-1f), y(46f), x(5f), y(43f)) }, Color(0xFF4A2F1F), 0.8f * u)

    // ---------- Pose lengan & senjata ----------
    val (wind, strike, recover) = swingPhases(pose.swing)
    val attacking = pose.swing > 0f
    val odd = pose.combo % 2 == 1
    val sword = cls == CharClass.SWORDSMAN || cls == CharClass.KNIGHT
    var hLx = -10.5f - strideS * 2f + stance * 8f
    var hLy = 47f - stance * 7f
    val baseA = mix(if (robe) -100f else 72f, if (robe) -75f else -48f, stance)
    var angle = baseA
    var hRx = 10.5f + strideS * 2.5f
    var hRy = 47f - max(0f, strideS) * 1.2f - stance * 3f
    val upA = if (odd) 110f else -160f
    val endA = if (odd) -85f else 40f
    if (attacking) {
        when {
            sword -> {
                val wx = mix(hLx, if (odd) 6f else -7f, wind)
                val wy = mix(hLy, if (odd) 50f else 15f, wind)
                val wa = mix(baseA, upA, wind)
                val sx = mix(wx, if (odd) 2f else 9f, strike)
                val sy = mix(wy, if (odd) 18f else 42f, strike)
                val sa = mix(wa, endA, strike)
                hLx = mix(sx, hLx, recover)
                hLy = mix(sy, hLy, recover)
                angle = mix(sa, baseA, recover)
            }
            robe -> {
                val k = wind * (1f - recover)
                hLx = mix(hLx, 9f, k)
                hLy = mix(hLy, 32f, k)
                angle = mix(baseA, -45f, k)
            }
            cls == CharClass.ARCHER -> {
                val k = wind * (1f - recover)
                hLx = mix(hLx, 11f, k)
                hLy = mix(hLy, 31f, k)
                hRx = mix(hRx, 1f, wind * (1f - strike))
                hRy = mix(hRy, 31f, wind * (1f - recover))
            }
            else -> {
                val t = strike * (1f - recover)
                if (odd) { hRx = mix(hRx, 13f, t); hRy = mix(hRy, 34f, t) } else { hLx = mix(hLx, 12f, t); hLy = mix(hLy, 34f, t) }
            }
        }
    }
    if (cls == CharClass.KNIGHT) {
        hRx = mix(hRx, 8f, stance)
        hRy = mix(hRy, 36f, stance)
    }
    val shL = Offset(x(-9.2f), y(24f))
    val shR = Offset(x(9.2f), y(24f))
    val handL = Offset(x(hLx), y(hLy))
    val handR = Offset(x(hRx), y(hRy))
    val elL = bend(shL, handL, 2.2f * u)
    val elR = bend(shR, handR, -2.2f * u)
    val glove = Color(0xFF1D1F24)
    fun arm(sh: Offset, el: Offset, hd: Offset, s: Float) {
        val upper = if (robe) cloth else if (female) skin else dark
        val upperD = if (robe) clothD else if (female) skinD else Color(0xFF0E0F12)
        limb(sh, el, 5.6f * u, 4.8f * u, upper, upperD)
        if (!robe && !female) {
            val m = Offset(sh.x + (el.x - sh.x) * 0.55f, sh.y + (el.y - sh.y) * 0.55f)
            drawLine(cloth, Offset(m.x - 2.5f * u, m.y), Offset(m.x + 2.5f * u, m.y + 0.3f * u), strokeWidth = 1.3f * u)
            limb(m, el, 4.6f * u, 4.6f * u, skin, skinD)
        }
        val b0 = Offset(el.x + (hd.x - el.x) * 0.1f, el.y + (hd.y - el.y) * 0.1f)
        limb(b0, hd, 5.4f * u, 4.6f * u, cloth, clothD)
        val mid = Offset((b0.x + hd.x) / 2f, (b0.y + hd.y) / 2f)
        drawLine(Color(0xFFE3E7EC), Offset(mid.x - 2f * u, mid.y), Offset(mid.x + 2f * u, mid.y + 0.2f * u), strokeWidth = 1.4f * u)
        // Pauldron
        val pc = Offset(sh.x + s * 0.8f * u, sh.y + 0.6f * u)
        withTransform({ rotate(s * 23f, pc) }) {
            val pd = oval(pc.x, pc.y, 3.6f * u, 3f * u)
            if (sword) fillOutB(pd, hg(pc.x - 3f * u, pc.x + 3f * u, darkL, dark)) else fillOut(pd, clothD)
            drawArc(cloth, 10f, 150f, false, topLeft = Offset(pc.x - 3.6f * u, pc.y - 3f * u), size = Size(7.2f * u, 6f * u), style = Stroke(width = 0.7f * u))
        }
        fillOut(oval(hd.x, hd.y + 0.8f * u, 2.5f * u, 2.8f * u), glove)
        drawRect(skin, topLeft = Offset(hd.x - 1.2f * u, hd.y + 1.6f * u), size = Size(2.4f * u, 1.2f * u))
    }
    drawWeapon(cls, handL, handR, cloth, accent, u, line, angle, back = true)
    arm(shR, elR, handR, 1f)
    arm(shL, elL, handL, -1f)
    drawWeapon(cls, handL, handR, cloth, accent, u, line, angle, back = false)
    if (sword && attacking && strike > 0f && recover < 0.6f) {
        val r = 36f * u
        val a1 = mix(upA, endA, strike)
        drawArc(
            Color(0xFFB4F0FF).copy(alpha = 0.8f * (1f - recover)),
            startAngle = min(upA, a1), sweepAngle = abs(a1 - upA), useCenter = false,
            topLeft = Offset(handL.x - r, handL.y - r), size = Size(r * 2, r * 2),
            style = Stroke(width = 3f * u * (1f - recover), cap = StrokeCap.Round),
        )
    }

    // ---------- Leher, telinga, wajah ----------
    drawRect(skinD, topLeft = Offset(hx(-1.7f), hy(5f)), size = Size(3.4f * u * hs, 3.2f * u * hs))
    if (look.race == Race.ELF || look.race == Race.DEMON) listOf(-1f, 1f).forEach { s ->
        if (s * turn <= 0.35f) fillOut(Path().apply {
            moveTo(hx(s * 5.2f), hy(-0.5f)); quadraticTo(hx(s * 8.5f), hy(-1.5f), hx(s * 11f), hy(-5f))
            quadraticTo(hx(s * 8f), hy(2.5f), hx(s * 5.2f), hy(3f)); close()
        }, skin)
    } else listOf(-1f, 1f).forEach { s ->
        if (s * turn <= 0.35f) fillOut(oval(hx(s * 5.6f - turn * 0.4f), hy(1f), u * hs, 1.6f * u * hs), skin)
    }
    val t3 = turn * 1.2f
    val face = Path().apply {
        moveTo(hx(-5.6f + t3 * 0.5f), hy(-2.5f))
        cubicTo(hx(-5.8f + t3 * 0.4f), hy(2f), hx(-4.6f + t3), hy(5f), hx(-2f + t3), hy(6.8f))
        quadraticTo(hx(t3 * 1.3f), hy(7.9f), hx(2f + t3), hy(6.8f))
        cubicTo(hx(4.6f + t3), hy(5f), hx(5.8f + t3 * 0.4f), hy(2f), hx(5.6f + t3 * 0.5f), hy(-2.5f))
        cubicTo(hx(5.4f), hy(-7.5f), hx(-5.4f), hy(-7.5f), hx(-5.6f + t3 * 0.5f), hy(-2.5f))
        close()
    }
    drawPath(face, skin)
    shade(face, Path().apply {
        moveTo(hx(2.5f + t3), hy(-7f)); cubicTo(hx(4.5f + t3), hy(0f), hx(4f + t3), hy(4f), hx(1.5f + t3), hy(8f))
        lineTo(hx(8f), hy(8f)); lineTo(hx(8f), hy(-7f)); close()
    }, Color(0x2EA0522D))
    shade(face, Path().apply { addRect(Rect(hx(-7f), hy(-8f), hx(7f), hy(-0.7f))) }, Color(0x38783C32))
    drawPath(face, Outline, style = stroke)
    // Mata tajam ala anime
    val iris = when (look.race) {
        Race.ELF -> Color(0xFF2E86DE)
        Race.DEMON -> Color(0xFFC2185B)
        Race.ANGEL -> Color(0xFFF9A825)
        Race.BEASTKIN -> Color(0xFFEF8F00)
        Race.DWARF -> Color(0xFF795548)
        Race.HUMAN -> Color(0xFF1E88E5)
    }
    listOf(-1f, 1f).forEach { s ->
        val far = s * turn > 0f
        val k = if (far) 1f - 0.3f * abs(turn) else 1f
        val ex = hx(s * 2.6f * (if (far) 1f - 0.25f * abs(turn) else 1f) + turn * 1.4f)
        val ey = hy(1.3f)
        withTransform({
            translate(ex, ey)
            scale(k * 1.25f, 1.25f, pivot = Offset.Zero)
        }) {
            if (pose.blink) {
                drawLine(Outline, Offset(-1.6f * u, 0.3f * u), Offset(1.6f * u, 0.3f * u), strokeWidth = 0.6f * u, cap = StrokeCap.Round)
            } else {
                val eye = Path().apply {
                    moveTo(-1.8f * u * s, -0.2f * u)
                    quadraticTo(0f, -1.6f * u, 1.9f * u * s, -0.7f * u)
                    quadraticTo(1.4f * u * s, 1.3f * u, 0f, 1.4f * u)
                    quadraticTo(-1.5f * u * s, 1.1f * u, -1.8f * u * s, -0.2f * u)
                    close()
                }
                drawPath(eye, Color.White)
                clipPath(eye) {
                    drawOval(
                        Brush.verticalGradient(listOf(lerp(iris, Color.Black, 0.55f), iris, lerp(iris, Color.White, 0.5f)), startY = -1.4f * u, endY = 1.4f * u),
                        topLeft = Offset(0.15f * u * s - 1.1f * u, 0.1f * u - 1.4f * u), size = Size(2.2f * u, 2.8f * u),
                    )
                    drawOval(Color(0xFF0B0B10), topLeft = Offset(0.15f * u * s - 0.5f * u, 0.2f * u - 0.75f * u), size = Size(u, 1.5f * u))
                    drawCircle(Color.White, radius = 0.35f * u, center = Offset(-0.25f * u, -0.4f * u))
                }
                curve(Path().apply { moveTo(-1.9f * u * s, -0.1f * u); quadraticTo(0f, -1.8f * u, 2.1f * u * s, -0.9f * u) }, Outline, 0.7f * u)
                if (female) drawLine(Outline, Offset(1.9f * u * s, -0.8f * u), Offset(2.6f * u * s, -1.3f * u), strokeWidth = 0.4f * u, cap = StrokeCap.Round)
            }
        }
        drawLine(hairD, Offset(hx(s * 1f + turn * 1.4f), hy(-1.4f)), Offset(hx(s * 4f + turn * 1.4f), hy(-2.1f + if (female) 0f else 0.2f)), strokeWidth = 0.55f * u, cap = StrokeCap.Round)
    }
    curve(Path().apply { moveTo(hx(turn * 2f + 0.2f), hy(2.4f)); lineTo(hx(turn * 2.2f - 0.2f), hy(3.6f)); lineTo(hx(turn * 2f + 0.3f), hy(3.8f)) }, Color(0x8C96503C), 0.35f * u)
    drawLine(Color(0xFF8D4A44), Offset(hx(-0.9f + turn * 1.8f), hy(5.2f)), Offset(hx(0.9f + turn * 1.8f), hy(5.1f)), strokeWidth = 0.4f * u, cap = StrokeCap.Round)
    if (look.race == Race.DWARF && !female) {
        fillOutB(Path().apply {
            moveTo(hx(-5.4f), hy(2f)); quadraticTo(hx(-4f), hy(11f), hx(0f), hy(12f)); quadraticTo(hx(4f), hy(11f), hx(5.4f), hy(2f))
            quadraticTo(hx(2f), hy(6f), hx(0f), hy(5.6f)); quadraticTo(hx(-2f), hy(6f), hx(-5.4f), hy(2f)); close()
        }, vg(hy(2f), hy(12f), hair, hairD))
    }

    // ---------- Rambut depan ----------
    val hairFill = vg(hy(-10f), hy(6f), hairL, hair, hairD)
    val cap = Path().apply {
        moveTo(hx(-6.6f), hy(1f))
        cubicTo(hx(-7.6f), hy(-6f), hx(-4.6f), hy(-9.4f), hx(0f), hy(-9.4f))
        cubicTo(hx(4.6f), hy(-9.4f), hx(7.6f), hy(-6f), hx(6.6f), hy(1f))
        lineTo(hx(5f), hy(-3.5f)); lineTo(hx(-5f), hy(-3.5f)); close()
    }
    fillOutB(cap, hairFill)
    val sh2 = turn * 0.5f
    val lockStroke = Stroke(width = line * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun lock(rx: Float, ry: Float, bw: Float, tx: Float, ty: Float, kk: Float) {
        val p = Path().apply {
            moveTo(hx(rx - bw + sh2), hy(ry))
            cubicTo(hx(rx - bw + kk + sh2), hy(ry + (ty - ry) * 0.5f), hx(tx - bw * 0.3f + kk * 0.5f + sh2), hy(ty - (ty - ry) * 0.2f), hx(tx + sh2), hy(ty))
            cubicTo(hx(tx + bw * 0.15f + kk * 0.5f + sh2), hy(ty - (ty - ry) * 0.45f), hx(rx + bw * 0.9f + kk + sh2), hy(ry + (ty - ry) * 0.3f), hx(rx + bw + sh2), hy(ry))
        }
        drawPath(p, hairFill)
        drawPath(p, Outline, style = lockStroke)
        clipPath(cap) {
            drawRect(hairFill, topLeft = Offset(hx(rx - bw - 0.4f + sh2), hy(ry - 0.6f)), size = Size((bw * 2 + 0.8f) * u * hs, 1.1f * u * hs))
        }
    }
    fun locks(vararg l: FloatArray) = l.forEach { lock(it[0], it[1], it[2], it[3], it[4], it[5]) }
    when (style) {
        HairStyle.SPIKY -> {
            locks(
                floatArrayOf(-6f, -6f, 2f, -9f, -8.5f, -1f), floatArrayOf(-3f, -8f, 2f, -4.5f, -11.2f, -0.5f),
                floatArrayOf(1f, -8.5f, 2f, 1.8f, -11.6f, 0.5f), floatArrayOf(4.5f, -7.5f, 2f, 7.4f, -10.4f, 1f),
            )
            fillOutB(cap, hairFill)
            locks(
                floatArrayOf(-5f, -5f, 1.8f, -5.8f, 1.5f, -0.5f), floatArrayOf(-2.5f, -6f, 2f, -2.5f, -0.8f, 0.3f),
                floatArrayOf(0.5f, -6.5f, 2f, 1.2f, 0.6f, 0.5f), floatArrayOf(3.2f, -6f, 1.8f, 3.8f, -1f, 0.5f),
                floatArrayOf(5.2f, -4f, 1.4f, 5.8f, 2.5f, 0.4f), floatArrayOf(-6f, -2f, 1.2f, -6.3f, 7f, -0.3f),
                floatArrayOf(6f, -2f, 1.2f, 6.3f, 7f, 0.3f),
            )
        }
        HairStyle.SHORT -> locks(
            floatArrayOf(-5.5f, -4.5f, 1.8f, -6f, 2f, -0.5f), floatArrayOf(-3f, -6.5f, 2.2f, -4.5f, -0.4f, -1f),
            floatArrayOf(0f, -7f, 2.4f, -2f, 0.2f, -1.2f), floatArrayOf(3f, -6.5f, 2.2f, 1f, -1f, -1f),
            floatArrayOf(5.4f, -4.5f, 1.6f, 4.5f, -1.5f, -0.6f), floatArrayOf(6.2f, -2f, 1.2f, 6.4f, 5f, 0.3f),
        )
        else -> {
            locks(
                floatArrayOf(-4.5f, -5.5f, 2f, -4.4f, 0.4f, -0.6f), floatArrayOf(-1.6f, -7f, 2f, -1.4f, -0.4f, -0.3f),
                floatArrayOf(1.6f, -7f, 2f, 1.8f, -0.6f, 0.4f), floatArrayOf(4.4f, -5.5f, 2f, 4.8f, 0.6f, 0.6f),
            )
            val side = if (style == HairStyle.LONG) 14f else 9f
            locks(floatArrayOf(-6.2f, -2.5f, 1.5f, -6.5f, side, -0.4f), floatArrayOf(6.2f, -2.5f, 1.5f, 6.5f, side, 0.4f))
        }
    }
    curve(Path().apply { moveTo(hx(-4f), hy(-7f)); quadraticTo(hx(-1f), hy(-8.6f), hx(2f), hy(-8f)) }, Color.White.copy(alpha = 0.35f), 0.6f * u)

    // ---------- Aksesori ras / class ----------
    when (look.race) {
        Race.DEMON -> listOf(-1f, 1f).forEach { s ->
            fillOutB(Path().apply {
                moveTo(hx(s * 3), hy(-8f)); cubicTo(hx(s * 5), hy(-14f), hx(s * 9), hy(-15f), hx(s * 8), hy(-19f))
                cubicTo(hx(s * 11), hy(-15f), hx(s * 9), hy(-9f), hx(s * 5.5f), hy(-6.5f)); close()
            }, vg(hy(-19f), hy(-6f), Color(0xFF5A5A5A), Color(0xFF141414)))
        }
        Race.BEASTKIN -> listOf(-1f, 1f).forEach { s ->
            fillOut(Path().apply { moveTo(hx(s * 2.5f), hy(-8.6f)); lineTo(hx(s * 6.5f), hy(-15f)); lineTo(hx(s * 7.2f), hy(-6f)); close() }, hair)
            drawPath(Path().apply { moveTo(hx(s * 4), hy(-8.5f)); lineTo(hx(s * 6.3f), hy(-13f)); lineTo(hx(s * 6.6f), hy(-7.2f)); close() }, Color(0xFFF8BBD0))
        }
        Race.ANGEL -> drawOval(Color(0xFFFFD54F), topLeft = Offset(hx(-5f), hy(-13.8f)), size = Size(10f * u * hs, 2.6f * u * hs), style = Stroke(width = 0.8f * u))
        else -> Unit
    }
    if (cls == CharClass.MAGE) {
        fillOutB(Path().apply {
            moveTo(hx(-10f), hy(-4.5f)); quadraticTo(hx(0f), hy(-7f), hx(10f), hy(-4.5f)); lineTo(hx(4f), hy(-8f))
            quadraticTo(hx(3f), hy(-15f), hx(8f), hy(-18f)); quadraticTo(hx(-1f), hy(-16f), hx(-4f), hy(-8f)); close()
        }, vg(hy(-18f), hy(-4f), clothL, clothD))
    }
}

private fun DrawScope.drawWeapon(
    cls: CharClass, hL: Offset, hR: Offset, cloth: Color, accent: Color,
    u: Float, line: Float, angleDeg: Float, back: Boolean,
) {
    val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun seg(a: Offset, b: Offset, wd: Float, c: Color) {
        drawLine(Outline, a, b, strokeWidth = wd + line * 2, cap = StrokeCap.Round)
        drawLine(c, a, b, strokeWidth = wd, cap = StrokeCap.Round)
    }
    fun fillOutB(p: Path, b: Brush) { drawPath(p, b); drawPath(p, Outline, style = stroke) }
    val rad = Math.toRadians(angleDeg.toDouble())
    val ux = cos(rad).toFloat()
    val uy = sin(rad).toFloat()
    val nx = -uy
    val ny = ux
    val silver = Color(0xFFC9CED6)
    when (cls) {
        CharClass.SWORDSMAN, CharClass.KNIGHT -> {
            val guard = Offset(hL.x + ux * 2.2f * u, hL.y + uy * 2.2f * u)
            val tip = Offset(hL.x + ux * 38f * u, hL.y + uy * 38f * u)
            val pommel = Offset(hL.x - ux * 3.5f * u, hL.y - uy * 3.5f * u)
            if (back) {
                val bw = 1.1f * u
                val blade = Path().apply {
                    moveTo(guard.x + nx * bw, guard.y + ny * bw)
                    lineTo(tip.x - ux * 2.5f * u + nx * bw, tip.y - uy * 2.5f * u + ny * bw)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x - ux * 2.5f * u - nx * bw, tip.y - uy * 2.5f * u - ny * bw)
                    lineTo(guard.x - nx * bw, guard.y - ny * bw)
                    close()
                }
                fillOutB(blade, Brush.linearGradient(listOf(Color.White, Color(0xFFC9D3DC), Color(0xFF7E8C98)), start = Offset(guard.x + nx * bw, guard.y + ny * bw), end = Offset(guard.x - nx * bw, guard.y - ny * bw)))
                drawLine(Color.White.copy(alpha = 0.7f), Offset(guard.x + ux * u, guard.y + uy * u), Offset(tip.x - ux * 3f * u, tip.y - uy * 3f * u), strokeWidth = 0.3f * u)
                seg(pommel, guard, 1.2f * u, Color(0xFF3A2A20))
            } else {
                seg(Offset(guard.x + nx * 3f * u, guard.y + ny * 3f * u), Offset(guard.x - nx * 3f * u, guard.y - ny * 3f * u), u, silver)
                drawCircle(Outline, radius = 0.9f * u + line, center = pommel)
                drawCircle(silver, radius = 0.9f * u, center = pommel)
                if (cls == CharClass.KNIGHT) {
                    val c = Offset(hR.x + 0.5f * u, hR.y - u)
                    val shield = Path().apply {
                        moveTo(c.x - 5.5f * u, c.y - 6f * u)
                        quadraticTo(c.x, c.y - 7.5f * u, c.x + 5.5f * u, c.y - 6f * u)
                        cubicTo(c.x + 6f * u, c.y + 2f * u, c.x + 3f * u, c.y + 6f * u, c.x, c.y + 8.5f * u)
                        cubicTo(c.x - 3f * u, c.y + 6f * u, c.x - 6f * u, c.y + 2f * u, c.x - 5.5f * u, c.y - 6f * u)
                        close()
                    }
                    fillOutB(shield, Brush.horizontalGradient(listOf(lerp(cloth, Color.White, 0.3f), lerp(cloth, Color.Black, 0.35f)), startX = c.x - 6f * u, endX = c.x + 6f * u))
                    drawPath(shield, Color(0xFFD9DEE4), style = Stroke(width = 0.8f * u, join = StrokeJoin.Round))
                    drawLine(Color(0xFFD9DEE4), Offset(c.x, c.y - 5f * u), Offset(c.x, c.y + 5f * u), strokeWidth = 0.8f * u)
                    drawLine(Color(0xFFD9DEE4), Offset(c.x - 3.5f * u, c.y - 1.5f * u), Offset(c.x + 3.5f * u, c.y - 1.5f * u), strokeWidth = 0.8f * u)
                }
            }
        }
        CharClass.MAGE, CharClass.CLERIC -> if (back) {
            val top = Offset(hL.x + ux * 30f * u, hL.y + uy * 30f * u)
            val bot = Offset(hL.x - ux * 22f * u, hL.y - uy * 22f * u)
            val gold = Color(0xFFE8C66A)
            seg(bot, top, 1.4f * u, if (cls == CharClass.MAGE) Color(0xFF6D4C41) else gold)
            if (cls == CharClass.MAGE) {
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.67f), Color.Transparent), center = top, radius = 6f * u), radius = 6f * u, center = top)
                drawCircle(Outline, radius = 2.2f * u + line, center = top)
                drawCircle(Brush.radialGradient(listOf(Color.White, accent), center = top, radius = 2.2f * u), radius = 2.2f * u, center = top)
            } else {
                seg(Offset(top.x, top.y - 2.5f * u), Offset(top.x, top.y + 2.5f * u), 1.2f * u, gold)
                seg(Offset(top.x - 2f * u, top.y - 0.6f * u), Offset(top.x + 2f * u, top.y - 0.6f * u), 1.2f * u, gold)
            }
        }
        CharClass.ARCHER -> if (!back) {
            val c = Offset(hL.x - u, hL.y)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(c.x + 2.5f * u, c.y - 18f * u), Offset(c.x + 2.5f * u, c.y + 18f * u), strokeWidth = 0.25f * u)
            val bow = Path().apply { moveTo(c.x + 2.5f * u, c.y - 18f * u); quadraticTo(c.x - 8f * u, c.y, c.x + 2.5f * u, c.y + 18f * u) }
            drawPath(bow, Outline, style = Stroke(width = 1.6f * u + line * 2, cap = StrokeCap.Round))
            drawPath(bow, Color(0xFFB8862B), style = Stroke(width = 1.6f * u, cap = StrokeCap.Round))
            drawOval(Outline, topLeft = Offset(hL.x - 2.5f * u - line, hL.y + 0.8f * u - 2.8f * u - line), size = Size(5f * u + line * 2, 5.6f * u + line * 2))
            drawOval(Color(0xFF1D1F24), topLeft = Offset(hL.x - 2.5f * u, hL.y + 0.8f * u - 2.8f * u), size = Size(5f * u, 5.6f * u))
        }
        CharClass.ASSASSIN -> if (!back) {
            listOf(hL to -1f, hR to 1f).forEach { (hd, s) -> seg(Offset(hd.x, hd.y + u), Offset(hd.x + s * 2f * u, hd.y + 9f * u), u, Color(0xFFCFD8DC)) }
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
