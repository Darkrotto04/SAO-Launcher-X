package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.cos
import kotlin.math.sin

/*
 * Monster gaya chibi 3D (setara karakter utama): gradien volume, cahaya tepi (rim light),
 * garis tepi tebal, mata anime besar berkilau, bayangan lembut. Digambar penuh dengan Canvas
 * agar ringan & tajam di semua zoom.
 */

private val Outline = Color(0xFF1B1622)

private fun DrawScope.ball(c: Offset, rx: Float, ry: Float, base: Color, light: Color, dark: Color, outline: Float = 3f) {
    drawOval(
        Brush.radialGradient(listOf(light, base, dark), center = Offset(c.x - rx * 0.35f, c.y - ry * 0.45f), radius = maxOf(rx, ry) * 1.35f),
        topLeft = Offset(c.x - rx, c.y - ry), size = Size(rx * 2, ry * 2),
    )
    // Cahaya tepi bawah (pantulan tanah)
    drawArc(Color.White.copy(alpha = 0.18f), 20f, 140f, false, topLeft = Offset(c.x - rx * 0.92f, c.y - ry * 0.92f), size = Size(rx * 1.84f, ry * 1.84f), style = Stroke(rx * 0.08f))
    drawOval(Outline, topLeft = Offset(c.x - rx, c.y - ry), size = Size(rx * 2, ry * 2), style = Stroke(outline))
    // Kilap
    drawOval(Color.White.copy(alpha = 0.45f), topLeft = Offset(c.x - rx * 0.55f, c.y - ry * 0.78f), size = Size(rx * 0.5f, ry * 0.28f))
}

/** Mata anime: putih, iris gradien, pupil, 2 kilau. */
private fun DrawScope.animeEye(c: Offset, r: Float, iris: Color, look: Float, angry: Boolean = false) {
    drawOval(Color.White, topLeft = Offset(c.x - r * 0.8f, c.y - r), size = Size(r * 1.6f, r * 2f))
    drawOval(
        Brush.verticalGradient(listOf(lerp(iris, Color.Black, 0.35f), iris, lerp(iris, Color.White, 0.35f)), startY = c.y - r * 0.8f, endY = c.y + r * 0.8f),
        topLeft = Offset(c.x - r * 0.6f + look * r * 0.2f, c.y - r * 0.75f), size = Size(r * 1.2f, r * 1.55f),
    )
    drawOval(Outline, topLeft = Offset(c.x - r * 0.3f + look * r * 0.2f, c.y - r * 0.35f), size = Size(r * 0.6f, r * 0.8f))
    drawCircle(Color.White, radius = r * 0.26f, center = Offset(c.x - r * 0.18f + look * r * 0.2f, c.y - r * 0.38f))
    drawCircle(Color.White.copy(alpha = 0.8f), radius = r * 0.12f, center = Offset(c.x + r * 0.22f + look * r * 0.2f, c.y + r * 0.3f))
    drawOval(Outline, topLeft = Offset(c.x - r * 0.8f, c.y - r), size = Size(r * 1.6f, r * 2f), style = Stroke(r * 0.18f))
    if (angry) drawLine(Outline, Offset(c.x - r * 0.95f, c.y - r * 1.35f), Offset(c.x + r * 0.9f, c.y - r * 0.85f), strokeWidth = r * 0.35f, cap = StrokeCap.Round)
}

private fun DrawScope.blush(c: Offset, r: Float) = drawOval(Color(0x66FF6F91), topLeft = Offset(c.x - r, c.y - r * 0.45f), size = Size(r * 2, r * 0.9f))

/** Monster chibi menurut jenisnya. */
internal fun DrawScope.drawMonsterChibi(m: FieldMonster, forceRight: Boolean = false) {
    val x = m.x
    val y = m.y
    val ph = m.animPhase
    val flash = m.hitFlash
    fun t(c: Color) = if (flash > 0f) lerp(c, Color.White, flash * 0.75f) else c
    val dir = if (forceRight) 1f else if (m.facingLeft) -1f else 1f
    val strong = m.def.level >= 15
    // Aura monster kuat (jauh dari kota)
    if (strong || m.def.isBoss) {
        val a = 0.35f + sin(ph * 0.8f) * 0.1f
        drawOval(Brush.radialGradient(listOf((if (m.def.isBoss) Color(0xFFFF1744) else Color(0xFFB388FF)).copy(alpha = a), Color.Transparent), center = Offset(x, y - 10f), radius = 90f),
            topLeft = Offset(x - 90f, y - 40f), size = Size(180f, 70f))
    }
    drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(x - 40f, y - 9f), size = Size(80f, 20f))

    when (m.def.id) {
        "slime" -> {
            val sq = sin(ph) * 0.13f
            val w = 64f * (1f + sq); val h = 56f * (1f - sq)
            val top = y - h - 4f
            val body = Path().apply {
                moveTo(x, top - 14f)
                cubicTo(x + w * 0.25f, top, x + w * 0.55f, top + h * 0.45f, x + w * 0.52f, y - h * 0.25f)
                cubicTo(x + w * 0.5f, y + 2f, x - w * 0.5f, y + 2f, x - w * 0.52f, y - h * 0.25f)
                cubicTo(x - w * 0.55f, top + h * 0.45f, x - w * 0.25f, top, x, top - 14f)
                close()
            }
            drawPath(body, Brush.radialGradient(listOf(t(Color(0xFFE1F5FE)), t(Color(0xFF4FC3F7)), t(Color(0xFF0277BD))), center = Offset(x - w * 0.2f, top + h * 0.3f), radius = w * 0.9f))
            drawOval(Color(0x3381D4FA), topLeft = Offset(x - w * 0.28f, y - h * 0.55f), size = Size(w * 0.56f, h * 0.42f)) // inti
            drawPath(body, Outline, style = Stroke(3f))
            drawOval(Color.White.copy(alpha = 0.7f), topLeft = Offset(x - w * 0.32f, top + h * 0.12f), size = Size(w * 0.18f, h * 0.14f))
            drawCircle(Color.White.copy(alpha = 0.6f), radius = 3.5f, center = Offset(x - w * 0.1f, top + h * 0.12f))
            animeEye(Offset(x - 11f + dir * 4f, y - h * 0.48f), 8.5f, Color(0xFF1A237E), dir)
            animeEye(Offset(x + 11f + dir * 4f, y - h * 0.48f), 8.5f, Color(0xFF1A237E), dir)
            blush(Offset(x - 22f + dir * 4f, y - h * 0.3f), 6f); blush(Offset(x + 22f + dir * 4f, y - h * 0.3f), 6f)
            drawArc(Outline, 20f, 140f, false, topLeft = Offset(x - 6f + dir * 4f, y - h * 0.36f), size = Size(12f, 8f), style = Stroke(2.2f, cap = StrokeCap.Round))
        }
        "boar" -> {
            val bob = sin(ph) * 2.5f
            // Kaki
            listOf(-24f, -8f, 10f, 26f).forEachIndexed { i, lx ->
                val sw = sin(ph + i * 1.6f) * 5f
                drawRoundRectSafe(t(Color(0xFF4E342E)), Offset(x + lx - 6f + sw, y - 20f), Size(12f, 20f), 5f)
                drawOval(Color(0xFF2B1D18), topLeft = Offset(x + lx - 7f + sw, y - 5f), size = Size(14f, 7f))
            }
            ball(Offset(x - dir * 6f, y - 36f + bob), 40f, 27f, t(Color(0xFF795548)), t(Color(0xFFBCAAA4)), t(Color(0xFF3E2723)))
            // Surai
            val mane = Path().apply {
                moveTo(x - dir * 34f, y - 52f + bob)
                for (i in 0..6) lineTo(x - dir * 34f + dir * i * 9f, y - (if (i % 2 == 0) 70f else 58f) + bob)
                lineTo(x + dir * 22f, y - 54f + bob); close()
            }
            drawPath(mane, t(Color(0xFF3E2723)))
            drawOval(t(Color(0xFFD7CCC8)), topLeft = Offset(x - dir * 6f - 24f, y - 30f + bob), size = Size(48f, 16f)) // perut
            // Kepala
            val hc = Offset(x + dir * 30f, y - 42f + bob)
            ball(hc, 25f, 23f, t(Color(0xFF8D6E63)), t(Color(0xFFD7CCC8)), t(Color(0xFF4E342E)))
            listOf(-1f, 1f).forEach { s -> drawPath(Path().apply { moveTo(hc.x + s * 10f, hc.y - 16f); lineTo(hc.x + s * 20f, hc.y - 34f); lineTo(hc.x + s * 22f, hc.y - 12f); close() }, t(Color(0xFF6D4C41))) }
            ball(Offset(hc.x + dir * 18f, hc.y + 8f), 13f, 10f, t(Color(0xFFF8BBD0)), Color.White, t(Color(0xFFE91E63)), 2.5f)
            drawCircle(Outline, radius = 2.2f, center = Offset(hc.x + dir * 14f, hc.y + 8f)); drawCircle(Outline, radius = 2.2f, center = Offset(hc.x + dir * 22f, hc.y + 8f))
            // Taring
            drawPath(Path().apply { moveTo(hc.x + dir * 8f, hc.y + 14f); quadraticBezierTo(hc.x + dir * 4f, hc.y - 4f, hc.x + dir * 14f, hc.y - 8f); lineTo(hc.x + dir * 12f, hc.y + 12f); close() }, Color(0xFFFFF8E1))
            animeEye(Offset(hc.x + dir * 2f, hc.y - 6f), 7f, Color(0xFFD84315), dir, angry = true)
            // Ekor keriting
            drawArc(t(Color(0xFF5D4037)), 0f, 300f, false, topLeft = Offset(x - dir * 48f - 7f, y - 50f + bob), size = Size(14f, 14f), style = Stroke(4f, cap = StrokeCap.Round))
        }
        "wolf" -> {
            val bob = sin(ph) * 2f
            listOf(-22f, -8f, 12f, 26f).forEachIndexed { i, lx ->
                val sw = sin(ph + i * 1.7f) * 6f
                drawLine(t(Color(0xFF455A64)), Offset(x + lx, y - 26f), Offset(x + lx + sw, y - 2f), strokeWidth = 9f, cap = StrokeCap.Round)
            }
            // Ekor lebat
            val tail = Path().apply {
                moveTo(x - dir * 30f, y - 40f + bob)
                quadraticBezierTo(x - dir * 70f, y - 70f + bob + sin(ph) * 6f, x - dir * 56f, y - 30f + bob)
                quadraticBezierTo(x - dir * 46f, y - 40f + bob, x - dir * 30f, y - 34f + bob); close()
            }
            drawPath(tail, Brush.linearGradient(listOf(t(Color(0xFF90A4AE)), t(Color(0xFFECEFF1))), start = Offset(x - dir * 30f, y - 40f), end = Offset(x - dir * 66f, y - 60f)))
            drawPath(tail, Outline, style = Stroke(2.5f))
            ball(Offset(x - dir * 4f, y - 38f + bob), 36f, 20f, t(Color(0xFF78909C)), t(Color(0xFFCFD8DC)), t(Color(0xFF37474F)))
            drawOval(t(Color(0xFFECEFF1)), topLeft = Offset(x + dir * 6f - 14f, y - 40f + bob), size = Size(28f, 20f)) // dada
            val hc = Offset(x + dir * 30f, y - 58f + bob)
            listOf(-1f, 1f).forEach { s ->
                val ear = Path().apply { moveTo(hc.x + s * 6f, hc.y - 16f); lineTo(hc.x + s * 18f, hc.y - 42f); lineTo(hc.x + s * 24f, hc.y - 10f); close() }
                drawPath(ear, t(Color(0xFF607D8B))); drawPath(ear, Outline, style = Stroke(2.5f))
                drawPath(Path().apply { moveTo(hc.x + s * 10f, hc.y - 16f); lineTo(hc.x + s * 17f, hc.y - 34f); lineTo(hc.x + s * 20f, hc.y - 14f); close() }, Color(0xFFF8BBD0))
            }
            ball(hc, 25f, 22f, t(Color(0xFF90A4AE)), t(Color(0xFFECEFF1)), t(Color(0xFF455A64)))
            ball(Offset(hc.x + dir * 16f, hc.y + 8f), 13f, 9f, t(Color(0xFFECEFF1)), Color.White, t(Color(0xFFB0BEC5)), 2.5f)
            drawOval(Outline, topLeft = Offset(hc.x + dir * 24f - 4f, hc.y + 2f), size = Size(8f, 6f))
            animeEye(Offset(hc.x - 7f + dir * 3f, hc.y - 6f), 6.5f, Color(0xFFFFC107), dir, angry = true)
            animeEye(Offset(hc.x + 9f + dir * 3f, hc.y - 6f), 6.5f, Color(0xFFFFC107), dir, angry = true)
            // Taring kecil
            drawPath(Path().apply { moveTo(hc.x + dir * 12f, hc.y + 14f); lineTo(hc.x + dir * 14f, hc.y + 21f); lineTo(hc.x + dir * 16f, hc.y + 14f); close() }, Color.White)
        }
        "hornet" -> {
            val hover = sin(ph * 1.5f) * 7f
            val cy = y - 64f + hover
            val wing = (sin(ph * 7f) + 1f) / 2f
            listOf(-1f, 1f).forEach { s ->
                val wr = Path().apply {
                    moveTo(x + s * 4f, cy - 10f)
                    quadraticBezierTo(x + s * 40f, cy - 50f - wing * 10f, x + s * 34f, cy - 14f)
                    close()
                }
                drawPath(wr, Brush.linearGradient(listOf(Color(0xAAE1F5FE), Color(0x55B3E5FC)), start = Offset(x, cy - 40f), end = Offset(x + s * 40f, cy)))
                drawPath(wr, Color(0x99263238), style = Stroke(1.5f))
                drawLine(Color(0x66263238), Offset(x + s * 6f, cy - 12f), Offset(x + s * 30f, cy - 30f - wing * 6f), strokeWidth = 1f)
            }
            // Perut bergaris + sengat
            val ab = Offset(x - dir * 22f, cy + 6f)
            ball(ab, 26f, 19f, t(Color(0xFFFFC107)), t(Color(0xFFFFF59D)), t(Color(0xFFE65100)))
            for (i in -1..1) drawArc(Outline, 60f, 60f, false, topLeft = Offset(ab.x - 26f + i * 13f + 13f, ab.y - 19f), size = Size(16f, 38f), style = Stroke(5f))
            drawPath(Path().apply { moveTo(ab.x - dir * 22f, ab.y - 4f); lineTo(ab.x - dir * 40f, ab.y + 4f); lineTo(ab.x - dir * 22f, ab.y + 8f); close() }, Outline)
            // Kepala besar
            val hc = Offset(x + dir * 14f, cy - 4f)
            ball(hc, 21f, 20f, t(Color(0xFF3E2723)), t(Color(0xFF8D6E63)), t(Color(0xFF1B0F0B)))
            listOf(-1f, 1f).forEach { s ->
                drawLine(Outline, Offset(hc.x + s * 6f, hc.y - 16f), Offset(hc.x + s * 14f + dir * 6f, hc.y - 36f), strokeWidth = 2.5f)
                drawCircle(t(Color(0xFFFFC107)), radius = 4f, center = Offset(hc.x + s * 14f + dir * 6f, hc.y - 37f))
            }
            animeEye(Offset(hc.x - 7f + dir * 4f, hc.y - 2f), 7.5f, Color(0xFFD50000), dir, angry = true)
            animeEye(Offset(hc.x + 9f + dir * 4f, hc.y - 2f), 7.5f, Color(0xFFD50000), dir, angry = true)
        }
        "kobold", "chief" -> {
            val big = m.def.id == "chief"
            val k = if (big) 1.6f else 1.05f
            val bob = sin(ph) * 2f * k
            val fur = if (big) Color(0xFF8E2424) else Color(0xFFA1887F)
            if (big) {
                // Jubah merah
                drawPath(Path().apply { moveTo(x - 22f * k, y - 66f * k + bob); lineTo(x - 30f * k, y - 6f); lineTo(x + 30f * k, y - 6f); lineTo(x + 22f * k, y - 66f * k + bob); close() },
                    Brush.verticalGradient(listOf(Color(0xFFB71C1C), Color(0xFF4A0E0E)), startY = y - 66f * k, endY = y))
            }
            listOf(-1f, 1f).forEach { s ->
                drawLine(t(lerp(fur, Color.Black, 0.3f)), Offset(x + s * 9f * k, y - 26f * k), Offset(x + s * 11f * k + sin(ph) * 4f * s, y - 2f), strokeWidth = 11f * k, cap = StrokeCap.Round)
            }
            // Badan + rompi
            ball(Offset(x, y - 44f * k + bob), 22f * k, 24f * k, t(fur), t(lerp(fur, Color.White, 0.45f)), t(lerp(fur, Color.Black, 0.45f)))
            drawRoundRectSafe(t(if (big) Color(0xFF424242) else Color(0xFF6D4C41)), Offset(x - 16f * k, y - 54f * k + bob), Size(32f * k, 22f * k), 6f * k)
            drawLine(Color(0xFFFFC107), Offset(x - 16f * k, y - 44f * k + bob), Offset(x + 16f * k, y - 44f * k + bob), strokeWidth = 3f * k)
            // Kepala chibi besar
            val hc = Offset(x, y - 84f * k + bob)
            listOf(-1f, 1f).forEach { s ->
                val ear = Path().apply { moveTo(hc.x + s * 10f * k, hc.y - 16f * k); lineTo(hc.x + s * 30f * k, hc.y - 40f * k); lineTo(hc.x + s * 24f * k, hc.y - 6f * k); close() }
                drawPath(ear, t(fur)); drawPath(ear, Outline, style = Stroke(2.5f))
            }
            ball(hc, 26f * k, 24f * k, t(fur), t(lerp(fur, Color.White, 0.5f)), t(lerp(fur, Color.Black, 0.4f)))
            ball(Offset(hc.x + dir * 16f * k, hc.y + 8f * k), 13f * k, 9f * k, t(lerp(fur, Color.White, 0.3f)), Color.White, t(fur), 2.5f)
            drawOval(Outline, topLeft = Offset(hc.x + dir * 24f * k - 4f, hc.y + 3f * k), size = Size(8f, 6f))
            animeEye(Offset(hc.x - 8f * k + dir * 3f, hc.y - 6f * k), 7f * k, if (big) Color(0xFFFF1744) else Color(0xFFFFB300), dir, angry = true)
            animeEye(Offset(hc.x + 9f * k + dir * 3f, hc.y - 6f * k), 7f * k, if (big) Color(0xFFFF1744) else Color(0xFFFFB300), dir, angry = true)
            // Senjata
            val hx = x + dir * 26f * k
            drawLine(Color(0xFF5D4037), Offset(hx, y - 14f * k), Offset(hx + dir * 6f * k, y - 122f * k), strokeWidth = 5f * k, cap = StrokeCap.Round)
            if (big) {
                val axe = Path().apply { moveTo(hx + dir * 6f * k, y - 120f * k); quadraticBezierTo(hx + dir * 44f * k, y - 116f * k, hx + dir * 36f * k, y - 84f * k); lineTo(hx + dir * 5f * k, y - 92f * k); close() }
                drawPath(axe, Brush.linearGradient(listOf(Color(0xFFECEFF1), Color(0xFF78909C)), start = Offset(hx, y - 120f * k), end = Offset(hx + dir * 40f * k, y - 84f * k)))
                drawPath(axe, Outline, style = Stroke(2.5f))
                // Mahkota emas
                drawPath(Path().apply {
                    moveTo(hc.x - 16f * k, hc.y - 18f * k); lineTo(hc.x - 12f * k, hc.y - 34f * k); lineTo(hc.x - 4f * k, hc.y - 22f * k)
                    lineTo(hc.x + 2f * k, hc.y - 38f * k); lineTo(hc.x + 8f * k, hc.y - 22f * k); lineTo(hc.x + 15f * k, hc.y - 34f * k); lineTo(hc.x + 18f * k, hc.y - 18f * k); close()
                }, Brush.verticalGradient(listOf(Color(0xFFFFF176), Color(0xFFFF8F00)), startY = hc.y - 38f * k, endY = hc.y - 18f * k))
                drawCircle(Color(0xFFE53935), radius = 3f * k, center = Offset(hc.x + 2f * k, hc.y - 26f * k))
            } else {
                val tip = Path().apply { moveTo(hx + dir * 3f * k, y - 120f * k); lineTo(hx + dir * 9f * k, y - 146f * k); lineTo(hx + dir * 15f * k, y - 118f * k); close() }
                drawPath(tip, Brush.verticalGradient(listOf(Color.White, Color(0xFF90A4AE)), startY = y - 146f * k, endY = y - 118f * k))
                drawPath(tip, Outline, style = Stroke(2f))
            }
        }
        "treant" -> {
            val sway = sin(ph * 0.6f) * 5f
            // Akar
            listOf(-28f, -8f, 14f, 30f).forEach { rx -> drawLine(t(Color(0xFF4E342E)), Offset(x + rx * 0.5f, y - 16f), Offset(x + rx, y), strokeWidth = 9f, cap = StrokeCap.Round) }
            // Batang
            val trunk = Path().apply {
                moveTo(x - 30f, y - 8f); cubicTo(x - 22f, y - 50f, x - 28f, y - 90f, x - 20f, y - 112f)
                lineTo(x + 20f, y - 112f); cubicTo(x + 28f, y - 90f, x + 22f, y - 50f, x + 30f, y - 8f); close()
            }
            drawPath(trunk, Brush.horizontalGradient(listOf(t(Color(0xFFA1887F)), t(Color(0xFF6D4C41)), t(Color(0xFF3E2723))), startX = x - 30f, endX = x + 30f))
            for (i in 0 until 4) drawLine(Color(0x553E2723), Offset(x - 14f + i * 9f, y - 20f), Offset(x - 12f + i * 9f + sin(i * 2f) * 4f, y - 100f), strokeWidth = 2f)
            drawPath(trunk, Outline, style = Stroke(3f))
            // Wajah ukir bercahaya
            val glow = 0.7f + sin(ph) * 0.3f
            listOf(-11f, 11f).forEach { ex ->
                drawOval(Color(0xFF1B0F0B), topLeft = Offset(x + ex - 7f, y - 74f), size = Size(14f, 12f))
                drawCircle(Color(0xFFC6FF00).copy(alpha = glow), radius = 4f, center = Offset(x + ex + dir * 2f, y - 68f))
            }
            drawArc(Color(0xFF1B0F0B), 200f, 140f, false, topLeft = Offset(x - 12f, y - 56f), size = Size(24f, 14f), style = Stroke(4f))
            // Lengan cabang
            listOf(-1f, 1f).forEach { s ->
                val arm = Offset(x + s * 52f + sway * s, y - 70f + sin(ph + s) * 6f)
                drawLine(t(Color(0xFF5D4037)), Offset(x + s * 20f, y - 82f), arm, strokeWidth = 11f, cap = StrokeCap.Round)
                drawLine(t(Color(0xFF5D4037)), arm, Offset(arm.x + s * 12f, arm.y - 14f), strokeWidth = 6f, cap = StrokeCap.Round)
                ball(Offset(arm.x + s * 10f, arm.y - 18f), 14f, 12f, t(Color(0xFF689F38)), t(Color(0xFFC5E1A5)), t(Color(0xFF33691E)), 2.5f)
            }
            // Mahkota daun berlapis
            val leaves = listOf(Offset(-30f, -130f) to 34f, Offset(28f, -132f) to 32f, Offset(0f, -156f) to 40f, Offset(-14f, -118f) to 28f, Offset(18f, -114f) to 26f)
            leaves.forEach { (o, r) -> ball(Offset(x + o.x + sway, y + o.y), r, r * 0.9f, t(Color(0xFF7CB342)), t(Color(0xFFDCEDC8)), t(Color(0xFF33691E))) }
            // Bunga kecil
            for (i in 0 until 4) {
                val a = i * 1.6f + ph * 0.1f
                drawCircle(Color(0xFFF48FB1), radius = 4f, center = Offset(x + cos(a) * 30f + sway, y - 140f + sin(a) * 18f))
            }
        }
        else -> ball(Offset(x, y - 30f), 30f, 28f, t(Color(0xFFBA68C8)), Color.White, t(Color(0xFF6A1B9A)))
    }
}

private fun DrawScope.drawRoundRectSafe(color: Color, topLeft: Offset, size: Size, r: Float) {
    drawRoundRect(color, topLeft = topLeft, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
    drawRoundRect(Outline, topLeft = topLeft, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(2f))
}
