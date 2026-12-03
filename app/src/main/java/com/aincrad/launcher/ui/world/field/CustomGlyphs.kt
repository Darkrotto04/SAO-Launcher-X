package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

private val GInk = Color(0xFF1B1F27)
private val GGold = Color(0xFFFFC94A)

private fun DrawScope.glow(col: Color, r: Float = 0.5f) {
    val s = size.minDimension
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f), Color.Transparent), center = center, radius = s * r), radius = s * r, center = center)
}

private fun DrawScope.blade(from: Offset, to: Offset, w: Float, col: Brush) {
    val s = size.minDimension
    val dx = to.x - from.x; val dy = to.y - from.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
    val nx = -dy / len * w * s; val ny = dx / len * w * s
    val p = Path().apply {
        moveTo(from.x + nx, from.y + ny); lineTo(to.x - dx / len * w * s, to.y - dy / len * w * s)
        lineTo(to.x, to.y); lineTo(from.x - nx, from.y - ny); close()
    }
    drawPath(p, col)
    drawPath(p, GInk, style = Stroke(s * 0.025f, join = StrokeJoin.Round))
}

private fun DrawScope.star(c: Offset, r: Float, inner: Float, points: Int, col: Color, rot: Float = -90f) {
    val p = Path()
    for (i in 0 until points * 2) {
        val rr = if (i % 2 == 0) r else r * inner
        val a = Math.toRadians((rot + i * 180.0 / points)).toFloat()
        val x = c.x + cos(a) * rr; val y = c.y + sin(a) * rr
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, col)
    drawPath(p, GInk.copy(alpha = 0.7f), style = Stroke(size.minDimension * 0.02f))
}

/** Ikon khusus per skill. Mengembalikan true bila sudah digambar. */
internal fun DrawScope.drawCustomGlyph(glyph: SkillGlyph): Boolean {
    val s = size.minDimension
    val c = center
    fun o(x: Float, y: Float) = Offset(c.x + x * s, c.y + y * s)
    when (glyph) {
        SkillGlyph.WIND_BLADE -> {
            glow(Color(0xFF80CBC4))
            for (i in 0..2) {
                val r = s * (0.42f - i * 0.1f)
                drawArc(Color(0xFFB2DFDB).copy(alpha = 1f - i * 0.25f), 200f + i * 12f, 150f, false, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2), style = Stroke(s * (0.09f - i * 0.02f), cap = StrokeCap.Round))
            }
            blade(o(-0.25f, 0.3f), o(0.3f, -0.32f), 0.06f, Brush.linearGradient(listOf(Color.White, Color(0xFF80CBC4))))
        }
        SkillGlyph.FIREBALL -> {
            glow(Color(0xFFFF7043))
            val tail = Path().apply { moveTo(o(-0.42f, -0.36f).x, o(-0.42f, -0.36f).y); quadraticTo(o(-0.1f, -0.2f).x, o(-0.1f, -0.2f).y, o(0.06f, -0.16f).x, o(0.06f, -0.16f).y); lineTo(o(-0.12f, 0.08f).x, o(-0.12f, 0.08f).y); quadraticTo(o(-0.24f, -0.12f).x, o(-0.24f, -0.12f).y, o(-0.42f, -0.36f).x, o(-0.42f, -0.36f).y); close() }
            drawPath(tail, Brush.linearGradient(listOf(Color(0x00FF7043), Color(0xFFFF7043)), start = o(-0.42f, -0.36f), end = o(0f, 0f)))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFA726), Color(0xFFD84315)), center = o(0.08f, 0.08f), radius = s * 0.28f), radius = s * 0.26f, center = o(0.1f, 0.1f))
            drawCircle(GInk, radius = s * 0.26f, center = o(0.1f, 0.1f), style = Stroke(s * 0.025f))
        }
        SkillGlyph.SNOWFLAKE -> {
            glow(Color(0xFF81D4FA))
            for (i in 0 until 6) rotate(i * 60f, c) {
                drawLine(Color(0xFFE1F5FE), c, o(0f, -0.44f), strokeWidth = s * 0.06f, cap = StrokeCap.Round)
                drawLine(Color(0xFFE1F5FE), o(0f, -0.28f), o(-0.1f, -0.38f), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
                drawLine(Color(0xFFE1F5FE), o(0f, -0.28f), o(0.1f, -0.38f), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
            }
            drawCircle(Color(0xFF4FC3F7), radius = s * 0.09f, center = c)
        }
        SkillGlyph.STONE_SPIKE -> {
            drawOval(Color(0xFF5D4037), topLeft = o(-0.46f, 0.26f), size = Size(s * 0.92f, s * 0.2f))
            listOf(Triple(-0.24f, 0.55f, 0.14f), Triple(0.22f, 0.62f, 0.14f), Triple(0f, 0.84f, 0.18f)).forEach { (x, h, w) ->
                val p = Path().apply { moveTo(o(x - w, 0.34f).x, o(x - w, 0.34f).y); lineTo(o(x + w * 0.2f, 0.34f - h).x, o(x + w * 0.2f, 0.34f - h).y); lineTo(o(x + w, 0.34f).x, o(x + w, 0.34f).y); close() }
                drawPath(p, Brush.horizontalGradient(listOf(Color(0xFFD7CCC8), Color(0xFF8D6E63), Color(0xFF4E342E)), startX = o(x - w, 0f).x, endX = o(x + w, 0f).x))
                drawPath(p, GInk, style = Stroke(s * 0.025f, join = StrokeJoin.Round))
            }
        }
        SkillGlyph.LIGHTNING -> {
            glow(Color(0xFFFFEB3B))
            val p = Path().apply {
                moveTo(o(0.08f, -0.46f).x, o(0.08f, -0.46f).y); lineTo(o(-0.22f, 0.04f).x, o(-0.22f, 0.04f).y); lineTo(o(-0.02f, 0.04f).x, o(-0.02f, 0.04f).y)
                lineTo(o(-0.12f, 0.46f).x, o(-0.12f, 0.46f).y); lineTo(o(0.24f, -0.08f).x, o(0.24f, -0.08f).y); lineTo(o(0.04f, -0.08f).x, o(0.04f, -0.08f).y); close()
            }
            drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFFDE7), Color(0xFFFFD600))))
            drawPath(p, GInk, style = Stroke(s * 0.03f, join = StrokeJoin.Round))
        }
        SkillGlyph.HOLY_LANCE -> {
            glow(Color(0xFFFFF59D))
            rotate(45f, c) {
                drawLine(Color(0xFFFFE082), o(0f, 0.46f), o(0f, -0.2f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
                val head = Path().apply { moveTo(o(0f, -0.48f).x, o(0f, -0.48f).y); lineTo(o(0.1f, -0.2f).x, o(0.1f, -0.2f).y); lineTo(o(0f, -0.14f).x, o(0f, -0.14f).y); lineTo(o(-0.1f, -0.2f).x, o(-0.1f, -0.2f).y); close() }
                drawPath(head, Color(0xFFFFFDE7)); drawPath(head, GGold, style = Stroke(s * 0.03f))
                drawLine(GGold, o(-0.14f, -0.12f), o(0.14f, -0.12f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
            }
            for (i in 0 until 4) { val a = i * 1.57f + 0.4f; drawCircle(Color.White, radius = s * 0.03f, center = o(cos(a) * 0.38f, sin(a) * 0.38f)) }
        }
        SkillGlyph.DARK_ROSE -> {
            glow(Color(0xFFB388FF))
            drawArc(Color(0xFF7E57C2), 120f, 260f, false, topLeft = o(-0.44f, -0.44f), size = Size(s * 0.88f, s * 0.88f), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
            for (i in 0 until 5) rotate(i * 72f, o(0f, -0.06f)) {
                drawOval(Color(0xFF4A148C), topLeft = o(-0.08f, -0.3f), size = Size(s * 0.16f, s * 0.24f))
                drawOval(GInk, topLeft = o(-0.08f, -0.3f), size = Size(s * 0.16f, s * 0.24f), style = Stroke(s * 0.02f))
            }
            drawCircle(Color(0xFFE040FB), radius = s * 0.08f, center = o(0f, -0.06f))
            drawLine(Color(0xFF2E7D32), o(0f, 0.12f), o(0.04f, 0.44f), strokeWidth = s * 0.05f)
        }
        SkillGlyph.FLURRY -> {
            glow(Color(0xFF4FC3F7))
            for (i in 0 until 4) {
                val y = -0.3f + i * 0.2f
                drawLine(Color(0xFFB3E5FC).copy(alpha = 0.5f + i * 0.12f), o(-0.44f, y + 0.1f), o(0.44f, y - 0.1f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
            }
            blade(o(-0.3f, 0.36f), o(0.32f, -0.36f), 0.065f, Brush.linearGradient(listOf(Color.White, Color(0xFF81D4FA))))
            blade(o(0.3f, 0.36f), o(-0.32f, -0.36f), 0.065f, Brush.linearGradient(listOf(Color.White, Color(0xFF81D4FA))))
        }
        SkillGlyph.RAGE -> {
            glow(Color(0xFFE53935), 0.55f)
            star(c, s * 0.46f, 0.55f, 10, Color(0xFFB71C1C))
            // Wajah raungan: mata menyala + mulut
            drawLine(Color(0xFFFFEB3B), o(-0.2f, -0.12f), o(-0.06f, -0.06f), strokeWidth = s * 0.06f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFEB3B), o(0.2f, -0.12f), o(0.06f, -0.06f), strokeWidth = s * 0.06f, cap = StrokeCap.Round)
            drawOval(GInk, topLeft = o(-0.14f, 0.04f), size = Size(s * 0.28f, s * 0.2f))
            listOf(-0.08f, 0.08f).forEach { drawPath(Path().apply { moveTo(o(it - 0.04f, 0.04f).x, o(0f, 0.04f).y); lineTo(o(it, 0.12f).x, o(0f, 0.12f).y); lineTo(o(it + 0.04f, 0.04f).x, o(0f, 0.04f).y); close() }, Color.White) }
        }
        SkillGlyph.AEGIS -> {
            glow(Color(0xFFFFF59D), 0.55f)
            for (i in 0 until 8) rotate(i * 45f, c) { drawLine(Color(0xFFFFF59D), o(0f, -0.3f), o(0f, -0.48f), strokeWidth = s * 0.04f, cap = StrokeCap.Round) }
            val p = Path().apply {
                moveTo(o(-0.26f, -0.28f).x, o(0f, -0.28f).y); quadraticTo(c.x, o(0f, -0.36f).y, o(0.26f, 0f).x, o(0f, -0.28f).y)
                cubicTo(o(0.28f, 0f).x, o(0f, 0.08f).y, o(0.14f, 0f).x, o(0f, 0.26f).y, c.x, o(0f, 0.36f).y)
                cubicTo(o(-0.14f, 0f).x, o(0f, 0.26f).y, o(-0.28f, 0f).x, o(0f, 0.08f).y, o(-0.26f, 0f).x, o(0f, -0.28f).y); close()
            }
            drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFFDE7), Color(0xFFFFD54F))))
            drawPath(p, GInk, style = Stroke(s * 0.03f, join = StrokeJoin.Round))
            drawLine(Color(0xFF66BB6A), o(0f, -0.16f), o(0f, 0.16f), strokeWidth = s * 0.07f)
            drawLine(Color(0xFF66BB6A), o(-0.12f, -0.02f), o(0.12f, -0.02f), strokeWidth = s * 0.07f)
        }
        SkillGlyph.TAUNT -> {
            glow(Color(0xFF90CAF9), 0.55f)
            for (i in 0..2) { val r = s * (0.22f + i * 0.1f); drawArc(Color(0xFFE3F2FD).copy(alpha = 0.9f - i * 0.25f), -60f, 120f, false, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2), style = Stroke(s * 0.04f, cap = StrokeCap.Round)); drawArc(Color(0xFFE3F2FD).copy(alpha = 0.9f - i * 0.25f), 120f, 120f, false, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2), style = Stroke(s * 0.04f, cap = StrokeCap.Round)) }
            drawCircle(Brush.radialGradient(listOf(Color(0xFF64B5F6), Color(0xFF1E3A6B))), radius = s * 0.17f, center = c)
            drawCircle(GGold, radius = s * 0.17f, center = c, style = Stroke(s * 0.04f))
            drawCircle(GGold, radius = s * 0.05f, center = c)
        }
        SkillGlyph.VANISH -> {
            glow(Color(0xFFB388FF))
            for (i in 0..2) drawCircle(Color(0xFF311B92).copy(alpha = 0.5f - i * 0.12f), radius = s * (0.2f + i * 0.04f), center = o(-0.18f + i * 0.12f, 0.06f))
            drawCircle(Color(0xFF4527A0), radius = s * 0.12f, center = o(-0.06f, -0.12f)) // kepala bertudung
            drawPath(Path().apply { moveTo(o(-0.2f, -0.02f).x, o(0f, -0.02f).y); lineTo(o(0.08f, -0.02f).x, o(0f, -0.02f).y); lineTo(o(0.12f, 0.36f).x, o(0f, 0.36f).y); lineTo(o(-0.24f, 0.36f).x, o(0f, 0.36f).y); close() }, Color(0xFF4527A0))
            drawLine(Color(0xFFFF5252), o(-0.1f, -0.13f), o(-0.02f, -0.13f), strokeWidth = s * 0.035f, cap = StrokeCap.Round)
            blade(o(0.04f, 0.2f), o(0.44f, -0.34f), 0.05f, Brush.linearGradient(listOf(Color.White, Color(0xFFCE93D8))))
        }
        SkillGlyph.POISON -> {
            glow(Color(0xFF9CCC65))
            listOf(Triple(-0.18f, 0.12f, 0.2f), Triple(0.16f, 0.1f, 0.22f), Triple(0f, -0.1f, 0.24f)).forEach { (x, y, r) -> drawCircle(Color(0xFF7CB342), radius = s * r, center = o(x, y)) }
            drawCircle(GInk, radius = s * 0.1f, center = o(0f, -0.08f))
            drawCircle(Color(0xFFDCEDC8), radius = s * 0.035f, center = o(-0.04f, -0.1f)); drawCircle(Color(0xFFDCEDC8), radius = s * 0.035f, center = o(0.04f, -0.1f))
            drawLine(Color(0xFFDCEDC8), o(-0.14f, 0.1f), o(0.14f, 0.2f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
            drawLine(Color(0xFFDCEDC8), o(0.14f, 0.1f), o(-0.14f, 0.2f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
            drawCircle(Color(0xFF558B2F), radius = s * 0.05f, center = o(0.32f, 0.36f)); drawCircle(Color(0xFF558B2F), radius = s * 0.035f, center = o(-0.34f, 0.38f))
        }
        SkillGlyph.METEOR -> {
            glow(Color(0xFFFF7043))
            for (i in 0..2) drawLine(Color(0xFFFFAB91).copy(alpha = 0.8f - i * 0.2f), o(-0.46f + i * 0.08f, -0.46f + i * 0.02f), o(0.02f, -0.02f), strokeWidth = s * (0.1f - i * 0.025f), cap = StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFCC80), Color(0xFF6D4C41), Color(0xFF3E2723)), center = o(0.1f, 0.08f), radius = s * 0.26f), radius = s * 0.24f, center = o(0.14f, 0.14f))
            drawCircle(Color(0xFF3E2723), radius = s * 0.05f, center = o(0.2f, 0.18f)); drawCircle(Color(0xFF3E2723), radius = s * 0.035f, center = o(0.06f, 0.24f))
            drawCircle(GInk, radius = s * 0.24f, center = o(0.14f, 0.14f), style = Stroke(s * 0.025f))
        }
        SkillGlyph.SUMMON -> {
            glow(Color(0xFFCE93D8))
            drawCircle(Color(0xFFCE93D8), radius = s * 0.42f, center = c, style = Stroke(s * 0.035f))
            drawCircle(Color(0xFFCE93D8), radius = s * 0.33f, center = c, style = Stroke(s * 0.02f))
            star(c, s * 0.33f, 0.38f, 5, Color(0x00000000))
            for (i in 0 until 5) { val a = Math.toRadians(-90.0 + i * 72.0); val b = Math.toRadians(-90.0 + (i + 2) * 72.0); drawLine(Color(0xFFE1BEE7), o(cos(a).toFloat() * 0.33f, sin(a).toFloat() * 0.33f), o(cos(b).toFloat() * 0.33f, sin(b).toFloat() * 0.33f), strokeWidth = s * 0.03f) }
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFAB47BC))), radius = s * 0.11f, center = c)
        }
        SkillGlyph.DEADEYE -> {
            drawCircle(Color(0xFFE0F7FA), radius = s * 0.38f, center = c, style = Stroke(s * 0.04f))
            drawCircle(Color(0xFFE53935), radius = s * 0.24f, center = c, style = Stroke(s * 0.04f))
            drawCircle(Color(0xFFE53935), radius = s * 0.08f, center = c)
            listOf(0f, 90f, 180f, 270f).forEach { rotate(it, c) { drawLine(Color(0xFFE0F7FA), o(0f, -0.46f), o(0f, -0.28f), strokeWidth = s * 0.04f, cap = StrokeCap.Round) } }
            rotate(45f, c) { drawLine(Color(0xFF8B5A3C), o(0f, 0.46f), o(0f, -0.05f), strokeWidth = s * 0.05f, cap = StrokeCap.Round); drawPath(Path().apply { moveTo(c.x, o(0f, -0.14f).y); lineTo(o(0.07f, 0f).x, o(0f, -0.02f).y); lineTo(o(-0.07f, 0f).x, o(0f, -0.02f).y); close() }, Color.White) }
        }
        SkillGlyph.ARROW_RAIN -> {
            drawOval(Color(0xFFFFF59D).copy(alpha = 0.5f), topLeft = o(-0.44f, -0.46f), size = Size(s * 0.88f, s * 0.22f))
            listOf(-0.28f, -0.08f, 0.12f, 0.32f).forEachIndexed { i, x ->
                val y0 = -0.3f + (i % 2) * 0.1f
                rotate(15f, o(x, 0f)) {
                    drawLine(Color(0xFF8B5A3C), o(x, y0), o(x, y0 + 0.5f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
                    drawPath(Path().apply { moveTo(o(x, y0 + 0.62f).x, o(0f, y0 + 0.62f).y); lineTo(o(x + 0.06f, 0f).x, o(0f, y0 + 0.48f).y); lineTo(o(x - 0.06f, 0f).x, o(0f, y0 + 0.48f).y); close() }, Color(0xFFFFEB3B))
                }
            }
        }
        SkillGlyph.SANCTUARY -> {
            glow(Color(0xFFFFF59D), 0.55f)
            drawOval(Color(0xFFFFF59D), topLeft = o(-0.44f, 0.12f), size = Size(s * 0.88f, s * 0.3f), style = Stroke(s * 0.045f))
            for (i in 0 until 3) drawLine(Color(0xFFFFFDE7).copy(alpha = 0.7f), o(-0.24f + i * 0.24f, 0.24f), o(-0.24f + i * 0.24f, -0.3f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
            drawLine(GGold, o(0f, -0.46f), o(0f, -0.04f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
            drawLine(GGold, o(-0.13f, -0.32f), o(0.13f, -0.32f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
        }
        SkillGlyph.PALMS -> {
            glow(Color(0xFFFFCC80))
            for (i in 0..2) drawCircle(Color(0xFFFFE0B2).copy(alpha = 0.35f), radius = s * 0.16f, center = o(-0.22f + i * 0.08f, 0.1f - i * 0.08f))
            val fist = o(0.08f, -0.04f)
            drawRoundRect(Color(0xFFFFCC80), topLeft = Offset(fist.x - s * 0.2f, fist.y - s * 0.17f), size = Size(s * 0.4f, s * 0.34f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.1f))
            drawRoundRect(GInk, topLeft = Offset(fist.x - s * 0.2f, fist.y - s * 0.17f), size = Size(s * 0.4f, s * 0.34f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.1f), style = Stroke(s * 0.03f))
            for (i in 1..3) drawLine(GInk, Offset(fist.x - s * 0.2f + i * s * 0.1f, fist.y - s * 0.17f), Offset(fist.x - s * 0.2f + i * s * 0.1f, fist.y), strokeWidth = s * 0.02f)
            for (i in 0 until 5) { val a = -0.9f + i * 0.45f; drawLine(Color(0xFFFFF3E0), o(0.08f + cos(a) * 0.28f, -0.04f + sin(a) * 0.28f), o(0.08f + cos(a) * 0.42f, -0.04f + sin(a) * 0.42f), strokeWidth = s * 0.035f, cap = StrokeCap.Round) }
        }
        SkillGlyph.SHIELD_BASH -> {
            star(o(0.18f, -0.14f), s * 0.24f, 0.45f, 8, Color(0xFFFFEB3B))
            val p = Path().apply {
                moveTo(o(-0.38f, -0.24f).x, o(0f, -0.24f).y); quadraticTo(o(-0.12f, 0f).x, o(0f, -0.32f).y, o(0.12f, 0f).x, o(0f, -0.2f).y)
                cubicTo(o(0.1f, 0f).x, o(0f, 0.14f).y, o(-0.04f, 0f).x, o(0f, 0.34f).y, o(-0.16f, 0f).x, o(0f, 0.44f).y)
                cubicTo(o(-0.3f, 0f).x, o(0f, 0.32f).y, o(-0.42f, 0f).x, o(0f, 0.1f).y, o(-0.38f, 0f).x, o(0f, -0.24f).y); close()
            }
            drawPath(p, Brush.linearGradient(listOf(Color(0xFF64B5F6), Color(0xFF1E3A6B))))
            drawPath(p, GGold, style = Stroke(s * 0.05f, join = StrokeJoin.Round))
            for (i in 0..2) drawLine(Color.White.copy(alpha = 0.8f), o(0.2f + i * 0.06f, 0.18f + i * 0.05f), o(0.34f + i * 0.06f, 0.24f + i * 0.05f), strokeWidth = s * 0.03f, cap = StrokeCap.Round)
        }
        SkillGlyph.HOLY_LIGHT -> {
            glow(Color(0xFFFFF59D), 0.55f)
            for (i in 0 until 12) rotate(i * 30f, c) { drawLine(Color(0xFFFFF59D), o(0f, -0.2f), o(0f, if (i % 2 == 0) -0.48f else -0.36f), strokeWidth = s * 0.035f, cap = StrokeCap.Round) }
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFFFE082))), radius = s * 0.18f, center = c)
            drawLine(Color(0xFF66BB6A), o(0f, -0.1f), o(0f, 0.1f), strokeWidth = s * 0.06f)
            drawLine(Color(0xFF66BB6A), o(-0.1f, 0f), o(0.1f, 0f), strokeWidth = s * 0.06f)
        }
        SkillGlyph.DASH -> {
            for (i in 0..2) drawLine(Color(0xFF80DEEA).copy(alpha = 0.4f + i * 0.2f), o(-0.44f, -0.2f + i * 0.2f), o(-0.06f, -0.2f + i * 0.2f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
            val p = Path().apply { moveTo(o(0.02f, -0.3f).x, o(0f, -0.3f).y); lineTo(o(0.44f, 0f).x, c.y); lineTo(o(0.02f, 0.3f).x, o(0f, 0.3f).y); lineTo(o(0.12f, 0f).x, c.y); close() }
            drawPath(p, Brush.horizontalGradient(listOf(Color(0xFFE0F7FA), Color(0xFF4DD0E1))))
            drawPath(p, GInk, style = Stroke(s * 0.03f, join = StrokeJoin.Round))
        }
        else -> return false
    }
    return true
}
