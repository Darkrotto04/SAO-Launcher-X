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
    // Unit PvP Arena (menara, inti, prajurit merah)
    if (m.mobaKind in 1..4) {
        drawMobaUnit(m.mobaKind, false, x, y, ph, ph, m.swing, dir, m.hp / m.def.maxHp.coerceAtLeast(1).toFloat())
        if (flash > 0f) drawCircle(Color.White.copy(alpha = flash * 0.35f), radius = 40f, center = Offset(x, y - 60f))
        return
    }
    // Boss lantai raksasa: retakan bara di tanah, aura fase, uap napas
    if (m.isFinal) {
        val phaseCol = if (m.def.id == "nerius") when (m.phase) { 1 -> Color(0xFF76FF03); 2 -> Color(0xFFFFB300); 3 -> Color(0xFFFF1744); else -> Color(0xFFD500F9) }
            else when (m.phase) { 1 -> Color(0xFFFFB300); 2 -> Color(0xFFFF6D00); else -> Color(0xFFFF1744) }
        val g = 0.5f + sin(ph * 1.2f) * 0.2f
        drawOval(Brush.radialGradient(listOf(phaseCol.copy(alpha = 0.55f * g), Color.Transparent), center = Offset(x, y - 6f), radius = 150f),
            topLeft = Offset(x - 150f, y - 56f), size = Size(300f, 112f))
        for (i in 0 until 7) {
            val a = i * 0.9f
            val len = 70f + (i % 3) * 22f
            drawLine(phaseCol.copy(alpha = 0.8f), Offset(x + cos(a) * 20f, y + sin(a) * 8f), Offset(x + cos(a) * len, y + sin(a) * len * 0.4f), strokeWidth = 2.5f)
        }
        if (m.phase >= 2) for (i in 0 until 8) {
            val k = ((ph * 0.35f + i / 8f) % 1f)
            val an = i * 0.8f + ph * 0.5f
            drawCircle(phaseCol.copy(alpha = (1f - k) * 0.8f), radius = 4f, center = Offset(x + cos(an) * 60f, y - 20f - k * 170f))
        }
    }
    val strong = m.def.level >= 15
    // Aura monster kuat (jauh dari kota)
    if (strong || m.def.isBoss) {
        val a = 0.35f + sin(ph * 0.8f) * 0.1f
        drawOval(Brush.radialGradient(listOf((if (m.def.isBoss) Color(0xFFFF1744) else Color(0xFFB388FF)).copy(alpha = a), Color.Transparent), center = Offset(x, y - 10f), radius = 90f),
            topLeft = Offset(x - 90f, y - 40f), size = Size(180f, 70f))
    }
    // Elite: lingkar sihir magenta berputar di tanah + percikan naik
    if (m.elite) {
        val a = 0.45f + sin(ph * 1.3f) * 0.15f
        drawOval(Brush.radialGradient(listOf(Color(0xFFE040FB).copy(alpha = a), Color.Transparent), center = Offset(x, y - 6f), radius = 110f),
            topLeft = Offset(x - 110f, y - 46f), size = Size(220f, 84f))
        drawOval(Color(0xFFEA80FC).copy(alpha = 0.8f), topLeft = Offset(x - 62f, y - 18f), size = Size(124f, 36f), style = Stroke(3f))
        for (i in 0 until 6) {
            val k = ((ph * 0.25f + i / 6f) % 1f)
            val an = i * 1.05f + ph * 0.6f
            drawCircle(Color(0xFFF3E5F5).copy(alpha = 1f - k), radius = 3f, center = Offset(x + cos(an) * 48f, y - 10f - k * 110f))
        }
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
        "bull" -> {
            val bob = sin(ph) * 2.5f
            // Kaki & kuku
            listOf(-30f, -12f, 14f, 32f).forEachIndexed { i, lx ->
                val sw = sin(ph + i * 1.6f) * 6f
                drawRoundRectSafe(t(Color(0xFF3E2A20)), Offset(x + lx - 7f + sw, y - 28f), Size(14f, 28f), 6f)
                drawOval(Color(0xFF1B120E), topLeft = Offset(x + lx - 8f + sw, y - 6f), size = Size(16f, 8f))
            }
            // Ekor berjumbai
            val tb = Offset(x - dir * 52f, y - 58f + bob)
            drawLine(t(Color(0xFF3E2A20)), tb, Offset(tb.x - dir * 12f, tb.y + 30f + sin(ph) * 4f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawOval(t(Color(0xFF1B120E)), topLeft = Offset(tb.x - dir * 12f - 6f, tb.y + 26f + sin(ph) * 4f), size = Size(12f, 16f))
            // Badan besar + punuk
            ball(Offset(x - dir * 8f, y - 50f + bob), 52f, 32f, t(Color(0xFF5D4037)), t(Color(0xFFA1887F)), t(Color(0xFF2B1B14)))
            ball(Offset(x + dir * 16f, y - 70f + bob), 28f, 20f, t(Color(0xFF4E342E)), t(Color(0xFF8D6E63)), t(Color(0xFF241610)), 2.5f)
            // Garis petir di badan
            val bolt = Path().apply {
                moveTo(x - dir * 40f, y - 62f + bob); lineTo(x - dir * 20f, y - 52f + bob); lineTo(x - dir * 26f, y - 46f + bob)
                lineTo(x + dir * 4f, y - 36f + bob); lineTo(x - dir * 4f, y - 48f + bob); lineTo(x - dir * 18f, y - 58f + bob); close()
            }
            drawPath(bolt, Color(0xFF4FC3F7).copy(alpha = 0.75f + sin(ph * 3f) * 0.2f))
            drawOval(t(Color(0xFFD7CCC8)).copy(alpha = 0.6f), topLeft = Offset(x - dir * 8f - 30f, y - 34f + bob), size = Size(60f, 14f)) // perut
            // Kepala
            val hc = Offset(x + dir * 46f, y - 56f + bob)
            ball(hc, 26f, 24f, t(Color(0xFF6D4C41)), t(Color(0xFFBCAAA4)), t(Color(0xFF3E2723)))
            // Tanduk melengkung
            listOf(-1f, 1f).forEach { s2 ->
                val horn = Path().apply {
                    moveTo(hc.x + s2 * 10f, hc.y - 16f)
                    cubicTo(hc.x + s2 * 34f, hc.y - 20f, hc.x + s2 * 44f, hc.y - 34f, hc.x + s2 * 38f, hc.y - 52f)
                    cubicTo(hc.x + s2 * 34f, hc.y - 36f, hc.x + s2 * 24f, hc.y - 28f, hc.x + s2 * 12f, hc.y - 8f)
                    close()
                }
                drawPath(horn, Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFFBCAAA4)), start = Offset(hc.x, hc.y - 10f), end = Offset(hc.x + s2 * 40f, hc.y - 50f)))
                drawPath(horn, Outline, style = Stroke(2.5f))
            }
            ball(Offset(hc.x + dir * 16f, hc.y + 10f), 15f, 11f, t(Color(0xFFD7B9A0)), Color.White, t(Color(0xFF8D6E63)), 2.5f)
            drawCircle(Outline, radius = 2.5f, center = Offset(hc.x + dir * 12f, hc.y + 10f)); drawCircle(Outline, radius = 2.5f, center = Offset(hc.x + dir * 21f, hc.y + 10f))
            drawArc(Color(0xFFFFC107), 0f, 180f, false, topLeft = Offset(hc.x + dir * 16f - 7f, hc.y + 12f), size = Size(14f, 12f), style = Stroke(3f)) // cincin hidung
            animeEye(Offset(hc.x - 6f + dir * 4f, hc.y - 5f), 7f, Color(0xFFFF3D00), dir, angry = true)
            animeEye(Offset(hc.x + 9f + dir * 4f, hc.y - 5f), 7f, Color(0xFFFF3D00), dir, angry = true)
            // Percikan listrik di tanduk
            if (sin(ph * 2.3f) > 0.4f) listOf(-1f, 1f).forEach { s2 ->
                val p0 = Offset(hc.x + s2 * 38f, hc.y - 52f)
                drawLine(Color(0xFFB3E5FC), p0, Offset(p0.x + s2 * 10f, p0.y - 8f), strokeWidth = 2.5f)
                drawLine(Color(0xFFB3E5FC), Offset(p0.x + s2 * 10f, p0.y - 8f), Offset(p0.x + s2 * 4f, p0.y - 18f), strokeWidth = 2.5f)
            }
        }
        "toad" -> {
            val puff = (sin(ph * 1.4f) + 1f) / 2f
            val hop = kotlin.math.abs(sin(ph * 0.7f)) * 4f
            val cy = y - 30f - hop
            // Kaki belakang
            listOf(-1f, 1f).forEach { s2 -> ball(Offset(x + s2 * 38f, y - 14f), 20f, 13f, t(Color(0xFF55702A)), t(Color(0xFFA5C46A)), t(Color(0xFF2C3D14)), 2.5f) }
            // Badan
            ball(Offset(x, cy), 46f, 30f, t(Color(0xFF6B8E23)), t(Color(0xFFC5E1A5)), t(Color(0xFF33461A)))
            drawOval(t(Color(0xFFE6EE9C)).copy(alpha = 0.7f), topLeft = Offset(x - 26f, cy + 4f), size = Size(52f, 20f)) // perut
            // Bintil racun ungu
            listOf(Offset(-20f, -18f), Offset(6f, -24f), Offset(24f, -12f), Offset(-30f, -4f), Offset(14f, -4f)).forEach { o ->
                drawCircle(t(Color(0xFF8E24AA)), radius = 5f, center = Offset(x + o.x, cy + o.y))
                drawCircle(Color.White.copy(alpha = 0.4f), radius = 1.8f, center = Offset(x + o.x - 1.5f, cy + o.y - 1.5f))
            }
            // Kantung tenggorokan
            drawOval(Color(0xFFFFF59D).copy(alpha = 0.85f), topLeft = Offset(x + dir * 22f - 14f - puff * 4f, cy + 6f), size = Size(28f + puff * 8f, 16f + puff * 8f))
            drawOval(Outline, topLeft = Offset(x + dir * 22f - 14f - puff * 4f, cy + 6f), size = Size(28f + puff * 8f, 16f + puff * 8f), style = Stroke(2f))
            // Kaki depan
            listOf(-1f, 1f).forEach { s2 -> drawLine(t(Color(0xFF55702A)), Offset(x + dir * 18f + s2 * 14f, cy + 18f), Offset(x + dir * 22f + s2 * 18f, y - 2f), strokeWidth = 8f, cap = StrokeCap.Round) }
            // Mata menonjol
            listOf(-1f, 1f).forEach { s2 ->
                val ec = Offset(x + dir * 14f + s2 * 14f, cy - 26f)
                ball(ec, 13f, 12f, t(Color(0xFF7CA32E)), t(Color(0xFFDCEDC8)), t(Color(0xFF3B5217)), 2.5f)
                animeEye(Offset(ec.x + dir * 2f, ec.y - 1f), 7f, Color(0xFFFFD600), dir)
            }
            // Mulut lebar
            drawArc(Outline, 10f, 160f, false, topLeft = Offset(x + dir * 10f - 26f, cy - 14f), size = Size(52f, 22f), style = Stroke(3f, cap = StrokeCap.Round))
        }
        "lizard" -> {
            val bob = sin(ph) * 1.5f
            val sway = sin(ph * 0.8f) * 8f
            // Ekor panjang meruncing
            val tail = Path().apply {
                moveTo(x - dir * 30f, y - 34f + bob)
                quadraticBezierTo(x - dir * 70f, y - 30f + sway, x - dir * 104f, y - 14f + sway)
                quadraticBezierTo(x - dir * 68f, y - 14f + sway * 0.5f, x - dir * 30f, y - 18f + bob)
                close()
            }
            drawPath(tail, Brush.linearGradient(listOf(t(Color(0xFF8D7B68)), t(Color(0xFF5D4E3F))), start = Offset(x, y - 30f), end = Offset(x - dir * 100f, y - 14f)))
            drawPath(tail, Outline, style = Stroke(2.5f))
            // Kaki terbuka ke samping
            listOf(-26f, 22f).forEachIndexed { i, lx ->
                listOf(-1f, 1f).forEach { s2 ->
                    val sw = sin(ph + i * 2f + s2) * 6f
                    val k0 = Offset(x + lx, y - 26f)
                    val k1 = Offset(x + lx + sw + s2 * 6f, y - 4f)
                    drawLine(t(Color(0xFF6D5D4C)), k0, k1, strokeWidth = 9f, cap = StrokeCap.Round)
                    for (c in -1..1) drawLine(Color(0xFFEFEBE9), k1, Offset(k1.x + c * 5f + dir * 4f, k1.y + 4f), strokeWidth = 2f, cap = StrokeCap.Round)
                }
            }
            // Badan rendah
            ball(Offset(x, y - 30f + bob), 46f, 20f, t(Color(0xFF9E8B74)), t(Color(0xFFD7CCC8)), t(Color(0xFF4E4234)))
            // Pelat batu di punggung
            for (i in 0 until 5) {
                val px0 = x - dir * 30f + dir * i * 15f
                val h = 14f + (i % 2) * 6f
                val plate = Path().apply { moveTo(px0 - 8f, y - 44f + bob); lineTo(px0, y - 44f - h + bob); lineTo(px0 + 8f, y - 44f + bob); close() }
                drawPath(plate, Brush.verticalGradient(listOf(Color(0xFFCFD8DC), Color(0xFF78909C)), startY = y - 44f - h, endY = y - 44f))
                drawPath(plate, Outline, style = Stroke(2f))
            }
            // Kepala
            val hc = Offset(x + dir * 48f, y - 34f + bob)
            ball(hc, 24f, 15f, t(Color(0xFFA1907A)), t(Color(0xFFE0D7CC)), t(Color(0xFF5D4E3F)))
            drawLine(Outline, Offset(hc.x + dir * 2f, hc.y + 6f), Offset(hc.x + dir * 22f, hc.y + 4f), strokeWidth = 2.5f, cap = StrokeCap.Round)
            listOf(-8f, 4f).forEach { hx -> drawPath(Path().apply { moveTo(hc.x + hx - 4f, hc.y - 12f); lineTo(hc.x + hx - dir * 6f, hc.y - 24f); lineTo(hc.x + hx + 4f, hc.y - 12f); close() }, Color(0xFFB0BEC5)) }
            animeEye(Offset(hc.x + dir * 4f, hc.y - 4f), 6.5f, Color(0xFFFF9100), dir, angry = true)
            // Lidah sesekali
            if (sin(ph * 1.7f) > 0.75f) drawLine(Color(0xFFE91E63), Offset(hc.x + dir * 22f, hc.y + 4f), Offset(hc.x + dir * 36f, hc.y + 2f), strokeWidth = 2.5f, cap = StrokeCap.Round)
        }
        "scorpion" -> {
            val bob = sin(ph) * 1.5f
            // Kaki 3 pasang
            for (i in 0 until 3) listOf(-1f, 1f).forEach { s2 ->
                val sw = sin(ph * 1.4f + i * 1.3f + s2) * 5f
                val k0 = Offset(x - dir * 8f + dir * (i - 1) * 14f, y - 22f)
                val knee = Offset(k0.x + s2 * 16f + sw, y - 30f)
                val foot = Offset(k0.x + s2 * 26f + sw, y - 2f)
                drawLine(t(Color(0xFF8E1B1B)), k0, knee, strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(t(Color(0xFF8E1B1B)), knee, foot, strokeWidth = 4f, cap = StrokeCap.Round)
            }
            // Badan bersegmen
            ball(Offset(x - dir * 6f, y - 24f + bob), 34f, 17f, t(Color(0xFFC62828)), t(Color(0xFFFF8A80)), t(Color(0xFF5D0F0F)))
            for (i in -1..1) drawArc(Outline.copy(alpha = 0.6f), 200f, 140f, false, topLeft = Offset(x - dir * 6f + i * 14f - 10f, y - 38f + bob), size = Size(20f, 28f), style = Stroke(2.5f))
            // Ekor melengkung (5 ruas) + sengat bercahaya
            val curl = sin(ph * 0.9f) * 0.15f
            var prev = Offset(x - dir * 34f, y - 28f + bob)
            for (i in 1..5) {
                val a = (-0.3f - i * 0.48f - curl) // radian, naik melengkung ke depan
                val seg = Offset(prev.x - dir * cos(a) * 15f, prev.y + sin(a) * 15f)
                ball(seg, 10f - i * 0.8f, 9f - i * 0.7f, t(Color(0xFFD32F2F)), t(Color(0xFFFFAB91)), t(Color(0xFF6D1010)), 2f)
                prev = seg
            }
            val glow = 0.6f + sin(ph * 2.5f) * 0.3f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFC6FF00).copy(alpha = glow), Color.Transparent), center = prev, radius = 22f), radius = 22f, center = prev)
            drawPath(Path().apply { moveTo(prev.x - 5f, prev.y); lineTo(prev.x + dir * 16f, prev.y + 10f); lineTo(prev.x + 5f, prev.y + 4f); close() }, Color(0xFF263238))
            // Capit
            listOf(-1f, 1f).forEach { s2 ->
                val sh = Offset(x + dir * 22f, y - 22f + bob + s2 * 6f)
                val el = Offset(sh.x + dir * 18f, sh.y + s2 * 10f - 6f)
                drawLine(t(Color(0xFFB71C1C)), sh, el, strokeWidth = 7f, cap = StrokeCap.Round)
                val open = (sin(ph * 2f + s2) + 1f) * 0.15f
                ball(Offset(el.x + dir * 12f, el.y), 13f, 9f, t(Color(0xFFD32F2F)), t(Color(0xFFFFCDD2)), t(Color(0xFF6D1010)), 2f)
                drawLine(Outline, Offset(el.x + dir * 16f, el.y), Offset(el.x + dir * 30f, el.y - 6f - open * 20f), strokeWidth = 4f, cap = StrokeCap.Round)
                drawLine(Outline, Offset(el.x + dir * 16f, el.y + 2f), Offset(el.x + dir * 30f, el.y + 6f + open * 20f), strokeWidth = 4f, cap = StrokeCap.Round)
            }
            animeEye(Offset(x + dir * 14f, y - 34f + bob), 5f, Color(0xFF212121), dir, angry = true)
            animeEye(Offset(x + dir * 24f, y - 33f + bob), 5f, Color(0xFF212121), dir, angry = true)
        }
        "taurus", "taurus_king" -> {
            val king = m.def.id == "taurus_king"
            val k = if (king) 1.5f else 1.1f
            val bob = sin(ph) * 2f * k
            val skin = if (king) Color(0xFF4E2A1A) else Color(0xFF8D5524)
            // Jubah raja di belakang
            if (king) drawPath(Path().apply { moveTo(x - 30f * k, y - 100f * k + bob); lineTo(x - 44f * k, y - 4f); lineTo(x + 40f * k, y - 4f); lineTo(x + 26f * k, y - 100f * k + bob); close() },
                Brush.verticalGradient(listOf(Color(0xFF8E1B1B), Color(0xFF3A0A0A)), startY = y - 100f * k, endY = y))
            // Kaki tebal berkuku
            listOf(-1f, 1f).forEach { s2 ->
                val sw = sin(ph + (if (s2 > 0) 0f else 3.14f)) * 6f * k
                drawLine(t(lerp(skin, Color.Black, 0.3f)), Offset(x + s2 * 12f * k, y - 44f * k), Offset(x + s2 * 13f * k + sw, y - 8f), strokeWidth = 15f * k, cap = StrokeCap.Round)
                drawOval(Color(0xFF1B120E), topLeft = Offset(x + s2 * 13f * k + sw - 9f * k, y - 10f), size = Size(18f * k, 10f))
            }
            // Cawat / rok zirah
            drawPath(Path().apply { moveTo(x - 24f * k, y - 54f * k + bob); lineTo(x - 28f * k, y - 30f * k); lineTo(x + 28f * k, y - 30f * k); lineTo(x + 24f * k, y - 54f * k + bob); close() },
                if (king) Color(0xFFB8860B) else Color(0xFF5D4037))
            // Lengan belakang
            drawLine(t(lerp(skin, Color.Black, 0.25f)), Offset(x - dir * 24f * k, y - 92f * k + bob), Offset(x - dir * 30f * k, y - 52f * k + bob), strokeWidth = 13f * k, cap = StrokeCap.Round)
            // Badan berotot
            ball(Offset(x, y - 78f * k + bob), 31f * k, 32f * k, t(skin), t(lerp(skin, Color.White, 0.4f)), t(lerp(skin, Color.Black, 0.45f)))
            drawArc(Outline.copy(alpha = 0.5f), 20f, 140f, false, topLeft = Offset(x - 20f * k, y - 100f * k + bob), size = Size(18f * k, 16f * k), style = Stroke(2f))
            drawArc(Outline.copy(alpha = 0.5f), 20f, 140f, false, topLeft = Offset(x + 2f * k, y - 100f * k + bob), size = Size(18f * k, 16f * k), style = Stroke(2f))
            drawRect(Color(0xFF3E2723), topLeft = Offset(x - 28f * k, y - 60f * k + bob), size = Size(56f * k, 8f * k))
            drawCircle(Color(0xFFFFC107), radius = 5f * k, center = Offset(x, y - 56f * k + bob))
            if (king) listOf(-1f, 1f).forEach { s2 -> ball(Offset(x + s2 * 28f * k, y - 102f * k + bob), 14f * k, 10f * k, Color(0xFFFFD54F), Color(0xFFFFF8E1), Color(0xFFB8860B), 2.5f) }
            // Kepala banteng
            val hc = Offset(x + dir * 4f * k, y - 122f * k + bob)
            ball(hc, 22f * k, 21f * k, t(lerp(skin, Color.Black, 0.15f)), t(lerp(skin, Color.White, 0.35f)), t(lerp(skin, Color.Black, 0.5f)))
            ball(Offset(hc.x + dir * 13f * k, hc.y + 10f * k), 13f * k, 10f * k, t(Color(0xFFC9A27E)), Color.White, t(Color(0xFF8D6E63)), 2.5f)
            drawArc(Color(0xFFFFC107), 0f, 180f, false, topLeft = Offset(hc.x + dir * 13f * k - 6f * k, hc.y + 12f * k), size = Size(12f * k, 10f * k), style = Stroke(2.5f))
            listOf(-1f, 1f).forEach { s2 ->
                val horn = Path().apply {
                    moveTo(hc.x + s2 * 12f * k, hc.y - 12f * k)
                    cubicTo(hc.x + s2 * 34f * k, hc.y - 14f * k, hc.x + s2 * 40f * k, hc.y - 30f * k, hc.x + s2 * 30f * k, hc.y - 46f * k)
                    cubicTo(hc.x + s2 * 30f * k, hc.y - 30f * k, hc.x + s2 * 22f * k, hc.y - 22f * k, hc.x + s2 * 10f * k, hc.y - 4f * k)
                    close()
                }
                drawPath(horn, Brush.linearGradient(listOf(Color(0xFFFFF8E1), if (king) Color(0xFFFFB300) else Color(0xFF9E9E9E)), start = hc, end = Offset(hc.x + s2 * 30f * k, hc.y - 46f * k)))
                drawPath(horn, Outline, style = Stroke(2.5f))
            }
            animeEye(Offset(hc.x - 6f * k + dir * 3f, hc.y - 4f * k), 6.5f * k, if (king) Color(0xFFFFEA00) else Color(0xFFFF1744), dir, angry = true)
            animeEye(Offset(hc.x + 8f * k + dir * 3f, hc.y - 4f * k), 6.5f * k, if (king) Color(0xFFFFEA00) else Color(0xFFFF1744), dir, angry = true)
            if (king) drawPath(Path().apply {
                moveTo(hc.x - 14f * k, hc.y - 16f * k); lineTo(hc.x - 10f * k, hc.y - 30f * k); lineTo(hc.x - 3f * k, hc.y - 20f * k)
                lineTo(hc.x + 2f * k, hc.y - 34f * k); lineTo(hc.x + 7f * k, hc.y - 20f * k); lineTo(hc.x + 13f * k, hc.y - 30f * k); lineTo(hc.x + 15f * k, hc.y - 16f * k); close()
            }, Brush.verticalGradient(listOf(Color(0xFFFFF176), Color(0xFFFF8F00)), startY = hc.y - 34f * k, endY = hc.y - 16f * k))
            // Lengan depan + kapak besar (kapak kembar untuk raja)
            val hand = Offset(x + dir * 30f * k, y - 66f * k + bob)
            drawLine(t(skin), Offset(x + dir * 22f * k, y - 94f * k + bob), hand, strokeWidth = 14f * k, cap = StrokeCap.Round)
            val top = Offset(hand.x + dir * 6f * k, y - 150f * k + bob)
            drawLine(Color(0xFF4E342E), Offset(hand.x - dir * 2f * k, y - 30f * k + bob), top, strokeWidth = 6f * k, cap = StrokeCap.Round)
            val bladeCol = Brush.linearGradient(listOf(Color(0xFFF5F5F5), Color(0xFF78909C)), start = top, end = Offset(top.x + dir * 40f * k, top.y + 30f * k))
            val blade = Path().apply { moveTo(top.x, top.y + 4f * k); quadraticBezierTo(top.x + dir * 50f * k, top.y - 4f * k, top.x + dir * 40f * k, top.y + 40f * k); lineTo(top.x, top.y + 30f * k); close() }
            drawPath(blade, bladeCol); drawPath(blade, Outline, style = Stroke(2.5f))
            if (king) {
                val b2 = Path().apply { moveTo(top.x, top.y + 4f * k); quadraticBezierTo(top.x - dir * 50f * k, top.y - 4f * k, top.x - dir * 40f * k, top.y + 40f * k); lineTo(top.x, top.y + 30f * k); close() }
                drawPath(b2, bladeCol); drawPath(b2, Outline, style = Stroke(2.5f))
                drawCircle(Color(0xFFFFEA00).copy(alpha = 0.5f + sin(ph * 3f) * 0.3f), radius = 8f * k, center = Offset(top.x, top.y + 16f * k))
            }
        }
        "nepenthes" -> {
            // Tanaman kantong raksasa: batang, daun lebar, kantong bertutup dengan gigi
            val sway = sin(ph * 0.8f) * 4f
            listOf(-1f, 1f).forEach { s2 ->
                val leaf = Path().apply {
                    moveTo(x, y - 14f)
                    cubicTo(x + s2 * 30f, y - 34f, x + s2 * 64f, y - 20f, x + s2 * 74f, y - 4f)
                    cubicTo(x + s2 * 50f, y - 2f, x + s2 * 22f, y - 4f, x, y - 14f)
                    close()
                }
                drawPath(leaf, Brush.linearGradient(listOf(t(Color(0xFF9CCC65)), t(Color(0xFF33691E))), start = Offset(x, y - 20f), end = Offset(x + s2 * 74f, y)))
                drawPath(leaf, Outline, style = Stroke(2.5f))
                drawLine(Color(0x5533691E), Offset(x, y - 14f), Offset(x + s2 * 62f, y - 8f), strokeWidth = 2f)
            }
            drawLine(t(Color(0xFF558B2F)), Offset(x, y - 10f), Offset(x + sway, y - 52f), strokeWidth = 10f, cap = StrokeCap.Round)
            val pc = Offset(x + sway, y - 84f)
            val pitcher = Path().apply {
                moveTo(pc.x - 22f, pc.y - 30f)
                cubicTo(pc.x - 40f, pc.y + 4f, pc.x - 30f, pc.y + 36f, pc.x, pc.y + 38f)
                cubicTo(pc.x + 30f, pc.y + 36f, pc.x + 40f, pc.y + 4f, pc.x + 22f, pc.y - 30f)
                close()
            }
            drawPath(pitcher, Brush.verticalGradient(listOf(t(Color(0xFFC5E1A5)), t(Color(0xFF8BC34A)), t(Color(0xFFB71C1C))), startY = pc.y - 30f, endY = pc.y + 38f))
            for (i in 0 until 4) drawLine(Color(0x66B71C1C), Offset(pc.x - 18f + i * 12f, pc.y - 20f), Offset(pc.x - 14f + i * 9f, pc.y + 30f), strokeWidth = 2f)
            drawPath(pitcher, Outline, style = Stroke(3f))
            // Mulut bergigi + tutup
            val open = (sin(ph * 1.6f) + 1f) * 0.5f
            drawOval(Color(0xFF3E0A0A), topLeft = Offset(pc.x - 20f, pc.y - 36f), size = Size(40f, 14f))
            for (i in 0 until 6) drawPath(Path().apply { moveTo(pc.x - 18f + i * 7f, pc.y - 32f); lineTo(pc.x - 15f + i * 7f, pc.y - 24f); lineTo(pc.x - 12f + i * 7f, pc.y - 32f); close() }, Color.White)
            val lid = Path().apply { moveTo(pc.x - 24f, pc.y - 34f); quadraticBezierTo(pc.x - dir * 6f, pc.y - 66f - open * 10f, pc.x + 30f * dir, pc.y - 46f - open * 14f); close() }
            drawPath(lid, t(Color(0xFF7CB342))); drawPath(lid, Outline, style = Stroke(2.5f))
            animeEye(Offset(pc.x - 9f + dir * 3f, pc.y - 4f), 6f, Color(0xFFD50000), dir, angry = true)
            animeEye(Offset(pc.x + 9f + dir * 3f, pc.y - 4f), 6f, Color(0xFFD50000), dir, angry = true)
            drawCircle(Color(0x88CCFF90), radius = 3f + open * 2f, center = Offset(pc.x + dir * 18f, pc.y - 44f + open * 6f))
        }
        "wisp" -> {
            // Roh hutan: bola cahaya melayang dengan ekor api & mata
            val bob = sin(ph * 1.3f) * 8f
            val c = Offset(x, y - 70f + bob)
            drawCircle(Brush.radialGradient(listOf(Color(0x8880DEEA), Color.Transparent), center = c, radius = 80f), radius = 80f, center = c)
            val tail = Path().apply {
                moveTo(c.x - 26f, c.y)
                cubicTo(c.x - 30f, c.y + 30f, c.x - dir * 20f + sin(ph * 2f) * 10f, c.y + 46f, c.x - dir * 30f + sin(ph * 2f) * 14f, c.y + 62f)
                cubicTo(c.x + 4f, c.y + 40f, c.x + 26f, c.y + 26f, c.x + 26f, c.y)
                close()
            }
            drawPath(tail, Brush.verticalGradient(listOf(t(Color(0xFFB2EBF2)), Color(0x0080DEEA)), startY = c.y, endY = c.y + 62f))
            ball(c, 28f, 28f, t(Color(0xFF4DD0E1)), Color.White, t(Color(0xFF00838F)), 2.5f)
            drawCircle(Color.White.copy(alpha = 0.6f), radius = 12f, center = c)
            animeEye(Offset(c.x - 9f + dir * 3f, c.y - 2f), 6.5f, Color(0xFF006064), dir)
            animeEye(Offset(c.x + 9f + dir * 3f, c.y - 2f), 6.5f, Color(0xFF006064), dir)
            for (i in 0 until 5) {
                val k = ((ph * 0.4f + i / 5f) % 1f)
                val an = i * 1.26f + ph
                drawCircle(Color(0xFFE0F7FA).copy(alpha = 1f - k), radius = 3f, center = Offset(c.x + cos(an) * (30f + k * 30f), c.y + sin(an) * 20f - k * 40f))
            }
        }
        "spider" -> {
            // Laba-laba tebing: perut ungu bercorak merah, 8 kaki berjalan, 6 mata
            val bob = sin(ph * 2f) * 2f
            for (i in 0 until 4) listOf(-1f, 1f).forEach { s2 ->
                val sw = sin(ph * 2.4f + i * 1.3f + (if (s2 > 0) 0f else 1.5f)) * 6f
                val hip = Offset(x + s2 * (10f + i * 4f), y - 30f + bob)
                val knee = Offset(x + s2 * (40f + i * 8f), y - 52f + i * 3f + sw)
                val foot = Offset(x + s2 * (54f + i * 10f) + sw, y - 2f)
                drawLine(t(Color(0xFF311B92)), hip, knee, strokeWidth = 6f, cap = StrokeCap.Round)
                drawLine(t(Color(0xFF311B92)), knee, foot, strokeWidth = 4.5f, cap = StrokeCap.Round)
                drawCircle(Color(0xFFD50000), radius = 2.5f, center = knee)
            }
            ball(Offset(x - dir * 18f, y - 40f + bob), 34f, 28f, t(Color(0xFF4527A0)), t(Color(0xFF9575CD)), t(Color(0xFF1A0E4A)))
            // Corak jam pasir merah
            val ab = Offset(x - dir * 18f, y - 46f + bob)
            drawPath(Path().apply { moveTo(ab.x - 8f, ab.y - 10f); lineTo(ab.x + 8f, ab.y - 10f); lineTo(ab.x, ab.y); close() }, Color(0xFFFF1744))
            drawPath(Path().apply { moveTo(ab.x - 8f, ab.y + 10f); lineTo(ab.x + 8f, ab.y + 10f); lineTo(ab.x, ab.y); close() }, Color(0xFFFF1744))
            ball(Offset(x + dir * 22f, y - 34f + bob), 18f, 15f, t(Color(0xFF512DA8)), t(Color(0xFFB39DDB)), t(Color(0xFF1A0E4A)), 2.5f)
            for (i in 0 until 3) {
                drawCircle(Color(0xFFFF1744), radius = 3.6f - i * 0.6f, center = Offset(x + dir * (28f + i * 3f), y - 40f + bob + i * 2f - 4f))
                drawCircle(Color(0xFFFF1744), radius = 3.6f - i * 0.6f, center = Offset(x + dir * (20f + i * 3f), y - 42f + bob + i * 2f - 4f))
            }
            drawLine(Color.White, Offset(x + dir * 34f, y - 28f + bob), Offset(x + dir * 38f, y - 18f + bob), strokeWidth = 3f, cap = StrokeCap.Round)
        }
        "gargoyle" -> {
            // Gargoyle batu: sayap kelelawar, tanduk, mata merah menyala
            val flap = sin(ph * 2.2f) * 10f
            val bob = sin(ph * 1.1f) * 3f
            listOf(-1f, 1f).forEach { s2 ->
                val wing = Path().apply {
                    moveTo(x + s2 * 14f, y - 92f + bob)
                    lineTo(x + s2 * 70f, y - 128f + flap + bob)
                    lineTo(x + s2 * 82f, y - 70f + bob)
                    lineTo(x + s2 * 62f, y - 82f + bob)
                    lineTo(x + s2 * 50f, y - 60f + bob)
                    lineTo(x + s2 * 34f, y - 74f + bob)
                    close()
                }
                drawPath(wing, Brush.linearGradient(listOf(t(Color(0xFF90A4AE)), t(Color(0xFF37474F))), start = Offset(x, y - 100f), end = Offset(x + s2 * 80f, y - 60f)))
                drawPath(wing, Outline, style = Stroke(2.5f))
                drawLine(t(Color(0xFF455A64)), Offset(x + s2 * 12f, y - 30f + bob), Offset(x + s2 * 20f, y - 4f), strokeWidth = 12f, cap = StrokeCap.Round)
                drawPath(Path().apply { moveTo(x + s2 * 14f, y - 4f); lineTo(x + s2 * 30f, y); lineTo(x + s2 * 12f, y + 2f); close() }, Color(0xFF263238))
            }
            ball(Offset(x, y - 58f + bob), 30f, 32f, t(Color(0xFF78909C)), t(Color(0xFFCFD8DC)), t(Color(0xFF37474F)))
            for (i in 0 until 3) drawLine(Color(0x55263238), Offset(x - 16f + i * 12f, y - 76f + bob), Offset(x - 12f + i * 10f, y - 44f + bob), strokeWidth = 2f)
            val hc = Offset(x + dir * 6f, y - 104f + bob)
            ball(hc, 22f, 20f, t(Color(0xFF90A4AE)), t(Color(0xFFECEFF1)), t(Color(0xFF455A64)))
            listOf(-1f, 1f).forEach { s2 ->
                drawPath(Path().apply { moveTo(hc.x + s2 * 10f, hc.y - 14f); quadraticBezierTo(hc.x + s2 * 26f, hc.y - 26f, hc.x + s2 * 20f, hc.y - 42f); lineTo(hc.x + s2 * 4f, hc.y - 16f); close() }, Color(0xFF37474F))
            }
            val glow = 0.7f + sin(ph * 3f) * 0.3f
            drawCircle(Color(0xFFFF1744).copy(alpha = glow * 0.5f), radius = 12f, center = Offset(hc.x + dir * 6f, hc.y - 2f))
            animeEye(Offset(hc.x - 6f + dir * 4f, hc.y - 2f), 5f, Color(0xFFFF1744), dir, angry = true)
            animeEye(Offset(hc.x + 8f + dir * 4f, hc.y - 2f), 5f, Color(0xFFFF1744), dir, angry = true)
            drawPath(Path().apply { moveTo(hc.x + dir * 2f, hc.y + 10f); lineTo(hc.x + dir * 6f, hc.y + 16f); lineTo(hc.x + dir * 10f, hc.y + 10f); close() }, Color.White)
        }
        "dark_elf" -> {
            // Peri gelap: jubah ungu tua, kulit kelabu-ungu, rambut perak, telinga runcing, pedang sabit
            val bob = sin(ph) * 2f
            val walk = sin(ph * 2f) * 5f * m.moving
            listOf(-1f, 1f).forEach { s2 ->
                drawLine(t(Color(0xFF2A1B3D)), Offset(x + s2 * 8f, y - 40f), Offset(x + s2 * 10f + walk * s2, y - 6f), strokeWidth = 9f, cap = StrokeCap.Round)
                drawOval(Color(0xFF1A1026), topLeft = Offset(x + s2 * 10f + walk * s2 - 8f, y - 10f), size = Size(16f, 8f))
            }
            val cape = Path().apply { moveTo(x - 20f, y - 92f + bob); lineTo(x - 34f - dir * 6f, y - 20f); lineTo(x + 30f - dir * 6f, y - 22f); lineTo(x + 20f, y - 92f + bob); close() }
            drawPath(cape, Brush.verticalGradient(listOf(t(Color(0xFF4A148C)), t(Color(0xFF1A0530))), startY = y - 92f, endY = y - 20f))
            drawPath(cape, Outline, style = Stroke(2.5f))
            ball(Offset(x, y - 66f + bob), 20f, 26f, t(Color(0xFF311B92)), t(Color(0xFF7E57C2)), t(Color(0xFF12082A)))
            drawLine(Color(0xFFB39DDB), Offset(x - 14f, y - 78f + bob), Offset(x + 14f, y - 54f + bob), strokeWidth = 3f)
            val hc = Offset(x + dir * 3f, y - 108f + bob)
            listOf(-1f, 1f).forEach { s2 ->
                drawPath(Path().apply { moveTo(hc.x + s2 * 16f, hc.y - 4f); lineTo(hc.x + s2 * 36f, hc.y - 18f); lineTo(hc.x + s2 * 18f, hc.y + 6f); close() }, t(Color(0xFF9575CD)))
            }
            ball(hc, 19f, 20f, t(Color(0xFF9E86C8)), t(Color(0xFFE1D5F5)), t(Color(0xFF5E4A8A)))
            val hair = Path().apply {
                moveTo(hc.x - 21f, hc.y + 4f); cubicTo(hc.x - 24f, hc.y - 26f, hc.x + 20f, hc.y - 30f, hc.x + 22f, hc.y - 2f)
                lineTo(hc.x + 18f - dir * 4f, hc.y + 26f); lineTo(hc.x + 8f, hc.y - 10f); lineTo(hc.x - 6f, hc.y - 4f); lineTo(hc.x - 16f, hc.y + 24f); close()
            }
            drawPath(hair, Brush.verticalGradient(listOf(Color(0xFFF5F5F5), Color(0xFFB0BEC5)), startY = hc.y - 28f, endY = hc.y + 26f))
            drawPath(hair, Outline, style = Stroke(2f))
            animeEye(Offset(hc.x - 6f + dir * 3f, hc.y + 2f), 4.5f, Color(0xFFE040FB), dir, angry = true)
            animeEye(Offset(hc.x + 7f + dir * 3f, hc.y + 2f), 4.5f, Color(0xFFE040FB), dir, angry = true)
            // Pedang sabit bulan hitam
            val hand = Offset(x + dir * 24f, y - 66f + bob)
            drawLine(t(Color(0xFF311B92)), Offset(x + dir * 14f, y - 84f + bob), hand, strokeWidth = 8f, cap = StrokeCap.Round)
            val tip = Offset(hand.x + dir * 50f, hand.y - 60f - m.swing * 20f)
            val blade = Path().apply { moveTo(hand.x, hand.y); quadraticBezierTo(hand.x + dir * 54f, hand.y - 8f, tip.x, tip.y); quadraticBezierTo(hand.x + dir * 30f, hand.y - 20f, hand.x + dir * 4f, hand.y - 6f); close() }
            drawPath(blade, Brush.linearGradient(listOf(Color(0xFF212121), Color(0xFFB388FF)), start = hand, end = tip))
            drawPath(blade, Outline, style = Stroke(2f))
            drawCircle(Color(0xFFE040FB).copy(alpha = 0.5f + sin(ph * 3f) * 0.3f), radius = 5f, center = hand)
        }
        "golem" -> {
            // Golem kristal: tubuh batu bertumpuk, kristal biru, inti bercahaya
            val bob = sin(ph * 0.8f) * 2f
            val step = sin(ph * 1.6f) * 5f * m.moving
            listOf(-1f, 1f).forEach { s2 ->
                drawRoundRectSafe(t(Color(0xFF607D8B)), Offset(x + s2 * 22f - 14f + step * s2, y - 44f), Size(28f, 42f), 8f)
            }
            drawRoundRectSafe(t(Color(0xFF78909C)), Offset(x - 42f, y - 118f + bob), Size(84f, 80f), 18f)
            drawRoundRectSafe(t(Color(0xFF546E7A)), Offset(x - 30f, y - 52f + bob), Size(60f, 22f), 8f)
            listOf(-1f, 1f).forEach { s2 ->
                val sw = sin(ph * 1.6f + (if (s2 > 0) 0f else 3.14f)) * 6f * m.moving
                drawRoundRectSafe(t(Color(0xFF607D8B)), Offset(x + s2 * 50f - 16f, y - 116f + bob + sw), Size(32f, 40f), 10f)
                drawRoundRectSafe(t(Color(0xFF78909C)), Offset(x + s2 * 56f - 18f, y - 80f + bob + sw), Size(36f, 34f), 10f)
            }
            // Kristal di punggung/bahu
            listOf(Triple(-30f, 40f, -0.3f), Triple(-8f, 58f, -0.05f), Triple(16f, 46f, 0.2f), Triple(34f, 30f, 0.45f)).forEach { (dx, h, lean) ->
                val bx = x + dx; val by = y - 116f + bob
                val tip = Offset(bx + lean * h, by - h)
                val pth = Path().apply { moveTo(bx - 8f, by); lineTo(tip.x, tip.y); lineTo(bx + 8f, by); close() }
                drawPath(pth, Brush.linearGradient(listOf(Color.White, Color(0xFF4FC3F7), Color(0xFF01579B)), start = tip, end = Offset(bx, by)))
                drawPath(pth, Outline, style = Stroke(2f))
            }
            val core = Offset(x, y - 80f + bob)
            val g = 0.6f + sin(ph * 2.5f) * 0.3f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF80DEEA).copy(alpha = g), Color.Transparent), center = core, radius = 34f), radius = 34f, center = core)
            drawCircle(Color(0xFFE0F7FA), radius = 9f, center = core)
            drawRect(Color(0xFF263238), topLeft = Offset(x - 24f + dir * 4f, y - 106f + bob), size = Size(48f, 10f))
            drawCircle(Color(0xFF00E5FF), radius = 4f, center = Offset(x - 10f + dir * 6f, y - 101f + bob))
            drawCircle(Color(0xFF00E5FF), radius = 4f, center = Offset(x + 10f + dir * 6f, y - 101f + bob))
        }
        "nerius" -> {
            // Nerius, Raja Treant: batang raksasa bermuka, lengan cabang bercakar, akar kaki, mahkota daun gelap
            val k = 1.25f
            val bob = sin(ph * 0.7f) * 2f
            val rage = m.phase >= 3
            // Akar kaki merambat
            for (i in 0 until 6) {
                val s2 = if (i % 2 == 0) -1f else 1f
                val sw = sin(ph * 1.2f + i) * 4f * m.moving
                val root = Path().apply {
                    moveTo(x + s2 * (8f + i * 3f) * k, y - 20f * k)
                    cubicTo(x + s2 * (24f + i * 6f) * k, y - 12f * k, x + s2 * (34f + i * 7f) * k + sw, y - 2f, x + s2 * (46f + i * 8f) * k + sw, y + 2f)
                }
                drawPath(root, t(Color(0xFF3E2723)), style = Stroke(9f * k - i, cap = StrokeCap.Round))
            }
            // Batang
            val trunk = Path().apply {
                moveTo(x - 34f * k, y - 10f)
                cubicTo(x - 40f * k, y - 70f * k, x - 30f * k, y - 120f * k + bob, x - 26f * k, y - 150f * k + bob)
                lineTo(x + 26f * k, y - 150f * k + bob)
                cubicTo(x + 30f * k, y - 120f * k + bob, x + 40f * k, y - 70f * k, x + 34f * k, y - 10f)
                close()
            }
            drawPath(trunk, Brush.horizontalGradient(listOf(t(Color(0xFF8D6E63)), t(Color(0xFF5D4037)), t(Color(0xFF2E1B12))), startX = x - 40f * k, endX = x + 40f * k))
            for (i in 0 until 6) drawLine(Color(0x553E2723), Offset(x - 26f * k + i * 10f * k, y - 140f * k + bob), Offset(x - 30f * k + i * 11f * k, y - 18f), strokeWidth = 2.5f)
            drawPath(trunk, Outline, style = Stroke(3f))
            // Lumut & jamur bercahaya
            drawOval(Color(0xAA558B2F), topLeft = Offset(x - 34f * k, y - 40f * k), size = Size(30f * k, 14f * k))
            listOf(Offset(22f, -50f), Offset(-30f, -96f), Offset(28f, -112f)).forEach { o ->
                val mp = Offset(x + o.x * k, y + o.y * k + bob)
                drawArc(Color(0xFFB388FF), 180f, 180f, true, topLeft = Offset(mp.x - 7f * k, mp.y - 6f * k), size = Size(14f * k, 12f * k))
                drawCircle(Color(0x66E040FB), radius = 9f * k, center = mp)
            }
            // Lengan cabang
            listOf(-1f, 1f).forEach { s2 ->
                val sw = sin(ph * 1.1f + (if (s2 > 0) 0f else 3.14f)) * 8f + m.swing * 26f * (if (s2 == dir) 1f else 0f)
                val sh = Offset(x + s2 * 26f * k, y - 118f * k + bob)
                val el = Offset(x + s2 * 64f * k, y - 92f * k + bob + sw * 0.4f)
                val hd = Offset(x + s2 * 84f * k, y - 54f * k + bob + sw)
                drawLine(t(Color(0xFF4E342E)), sh, el, strokeWidth = 14f * k, cap = StrokeCap.Round)
                drawLine(t(Color(0xFF4E342E)), el, hd, strokeWidth = 11f * k, cap = StrokeCap.Round)
                for (c in -1..1) drawLine(Color(0xFF2E1B12), hd, Offset(hd.x + s2 * (10f + c * 2f) * k, hd.y + (18f + c * 8f) * k), strokeWidth = 4f * k, cap = StrokeCap.Round)
                drawLine(t(Color(0xFF4E342E)), el, Offset(el.x + s2 * 18f * k, el.y - 26f * k), strokeWidth = 5f * k, cap = StrokeCap.Round)
            }
            // Mahkota daun gelap
            val crown = Offset(x, y - 170f * k + bob)
            listOf(Triple(-36f, 6f, 34f), Triple(34f, 8f, 32f), Triple(0f, -16f, 40f), Triple(-18f, -30f, 26f), Triple(20f, -28f, 26f)).forEach { (dx, dy, r) ->
                ball(Offset(crown.x + dx * k, crown.y + dy * k), r * k, r * 0.82f * k, t(if (rage) Color(0xFF4A148C) else Color(0xFF1B5E20)), t(if (rage) Color(0xFF9C27B0) else Color(0xFF66BB6A)), t(Color(0xFF0B1F0E)), 2.5f)
            }
            if (m.phase >= 2) for (i in 0 until 5) {
                val kk = ((ph * 0.3f + i / 5f) % 1f)
                drawCircle(Color(0xFFCCFF90).copy(alpha = 1f - kk), radius = 4f, center = Offset(crown.x + (i - 2) * 22f * k, crown.y + 20f * k + kk * 90f * k))
            }
            // Wajah: mata & mulut menyala
            val glow = if (rage) Color(0xFFFF1744) else Color(0xFFD500F9)
            val face = Offset(x + dir * 4f * k, y - 112f * k + bob)
            listOf(-1f, 1f).forEach { s2 ->
                val e = Offset(face.x + s2 * 13f * k, face.y)
                drawOval(Color(0xFF1B0E08), topLeft = Offset(e.x - 9f * k, e.y - 7f * k), size = Size(18f * k, 14f * k))
                drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center = e, radius = 16f * k), radius = 16f * k, center = e)
                drawOval(glow, topLeft = Offset(e.x - 5f * k, e.y - 4f * k), size = Size(10f * k, 8f * k))
                drawLine(Outline, Offset(e.x - s2 * 12f * k, e.y - 14f * k), Offset(e.x + s2 * 10f * k, e.y - 8f * k), strokeWidth = 4f * k, cap = StrokeCap.Round)
            }
            val mouth = Path().apply {
                moveTo(face.x - 18f * k, face.y + 22f * k)
                quadraticBezierTo(face.x, face.y + 16f * k, face.x + 18f * k, face.y + 22f * k)
                quadraticBezierTo(face.x, face.y + 40f * k, face.x - 18f * k, face.y + 22f * k)
                close()
            }
            drawPath(mouth, Color(0xFF1B0E08))
            drawPath(mouth, glow.copy(alpha = 0.5f + sin(ph * 2f) * 0.3f), style = Stroke(2.5f))
            for (i in 0 until 5) drawPath(Path().apply { moveTo(face.x - 14f * k + i * 7f * k, face.y + 20f * k); lineTo(face.x - 11f * k + i * 7f * k, face.y + 28f * k); lineTo(face.x - 8f * k + i * 7f * k, face.y + 20f * k); close() }, Color(0xFFD7CCC8))
        }
        else -> ball(Offset(x, y - 30f), 30f, 28f, t(Color(0xFFBA68C8)), Color.White, t(Color(0xFF6A1B9A)))
    }
}

private fun DrawScope.drawRoundRectSafe(color: Color, topLeft: Offset, size: Size, r: Float) {
    drawRoundRect(color, topLeft = topLeft, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
    drawRoundRect(Outline, topLeft = topLeft, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(2f))
}
