package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.cos
import kotlin.math.sin

/*
 * Seni PvP Arena: jalur batu, sungai diagonal, tebing hutan, markas & air mancur tim,
 * lubang Lord / Kadal Purba, serta unit arena (menara, inti kristal, prajurit) warna biru / merah.
 */

private val BlueTeam = Color(0xFF29B6F6)
private val RedTeam = Color(0xFFEF5350)
private val Ink3 = Color(0xFF1E2430)

/** Lapisan tanah PvP Arena (di bawah semua objek). */
internal fun DrawScope.drawMobaGround(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    val t = engine.time
    val s = MobaMap.S
    // Sungai diagonal (kiri atas → kanan bawah)
    val river = Path().apply { moveTo(-200f, -200f); lineTo(s + 200f, s + 200f) }
    drawPath(river, Color(0xFF6B8E5A), style = Stroke(1240f))
    drawPath(river, Brush.linearGradient(listOf(Color(0xFF3C8DB5), Color(0xFF4FB3D9), Color(0xFF3C8DB5)), start = Offset(0f, 300f), end = Offset(300f, 0f)), style = Stroke(1040f), alpha = 0.85f)
    drawPath(river, Color(0x55B3E5FC), style = Stroke(700f))
    // Riak arus
    var k = ((left + top) / 2f / 500f).toInt() - 2
    while (k * 500f < (right + bottom) / 2f + 1000f) {
        val c = k * 500f + (t * 60f) % 500f
        for (o in listOf(-300f, -80f, 160f, 360f)) {
            val x = c + o * 0.7f; val y = c - o * 0.7f
            if (x in left - 200f..right + 200f && y in top - 200f..bottom + 200f)
                drawLine(Color(0x66FFFFFF), Offset(x - 40f, y - 40f), Offset(x + 40f, y + 40f), strokeWidth = 5f, cap = StrokeCap.Round)
        }
        k++
    }
    // Jalur batu
    MobaMap.lanes.forEach { pts ->
        val p = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(p, Color(0xFF7A6A4E), style = Stroke(MobaMap.LANE_W * 2f + 60f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(p, Color(0xFFC9B892), style = Stroke(MobaMap.LANE_W * 2f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(p, GroundTextures.path, style = Stroke(MobaMap.LANE_W * 2f - 40f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round), alpha = 0.7f)
        drawPath(p, Color(0x22FFFFFF), style = Stroke(40f, cap = StrokeCap.Round))
    }
    // Markas & air mancur
    listOf(true, false).forEach { blue ->
        val base = if (blue) MobaMap.blueBase else MobaMap.redBase
        val fountain = if (blue) MobaMap.blueFountain else MobaMap.redFountain
        val col = if (blue) BlueTeam else RedTeam
        drawCircle(Color(0xFFB8B0A0), radius = 1150f, center = base)
        drawCircle(lerp(Color(0xFFD8D0C0), col, 0.15f), radius = 1050f, center = base)
        for (i in 0 until 16) {
            val a = i / 16f * 6.283f
            drawLine(Color(0x33000000), base, Offset(base.x + cos(a) * 1050f, base.y + sin(a) * 1050f), strokeWidth = 4f)
        }
        drawCircle(col.copy(alpha = 0.6f), radius = 1150f, center = base, style = Stroke(26f))
        drawCircle(col.copy(alpha = 0.35f), radius = 700f, center = base, style = Stroke(14f))
        val g = 0.6f + sin(t * 2f) * 0.2f
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f * g), Color.Transparent), center = fountain, radius = 820f), radius = 820f, center = fountain)
        drawCircle(Color(0xFF9E9E9E), radius = 260f, center = fountain)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFB3E5FC), col), center = fountain, radius = 230f), radius = 230f, center = fountain)
        for (i in 0 until 3) {
            val p = ((t * 0.5f + i / 3f) % 1f)
            drawCircle(Color.White.copy(alpha = 0.5f * (1f - p)), radius = 60f + p * 170f, center = fountain, style = Stroke(4f))
        }
    }
    // Lubang Lord & Kadal Purba
    listOf(MobaMap.lordPit to Color(0xFFB388FF), MobaMap.turtlePit to Color(0xFFFFD54F)).forEach { (c, col) ->
        drawOval(Color(0xFF4A5A44), topLeft = Offset(c.x - 560f, c.y - 330f), size = Size(1120f, 660f))
        drawOval(Color(0xFF39462F), topLeft = Offset(c.x - 470f, c.y - 270f), size = Size(940f, 540f))
        rotate(t * 10f, pivot = c) {
            for (i in 0 until 10) {
                val a = i / 10f * 6.283f
                drawCircle(col.copy(alpha = 0.55f), radius = 14f, center = Offset(c.x + cos(a) * 400f, c.y + sin(a) * 230f))
            }
        }
        drawOval(col.copy(alpha = 0.4f), topLeft = Offset(c.x - 470f, c.y - 270f), size = Size(940f, 540f), style = Stroke(8f))
    }
    // Tebing hutan: batu gelap + semak di tepinya
    MobaMap.walls.forEach { w ->
        if (w.x + w.rx + 200f < left || w.x - w.rx - 200f > right || w.y + w.ry + 300f < top || w.y - w.ry - 300f > bottom) return@forEach
        drawOval(Color(0x44000000), topLeft = Offset(w.x - w.rx + 30f, w.y - w.ry + 30f), size = Size(w.rx * 2f, w.ry * 2f))
        drawOval(Color(0xFF3E4638), topLeft = Offset(w.x - w.rx, w.y - w.ry - 60f), size = Size(w.rx * 2f, w.ry * 2f + 60f))
        drawOval(Brush.verticalGradient(listOf(Color(0xFF6E7862), Color(0xFF4A5444)), startY = w.y - w.ry - 60f, endY = w.y + w.ry), topLeft = Offset(w.x - w.rx * 0.92f, w.y - w.ry - 70f), size = Size(w.rx * 1.84f, w.ry * 1.6f))
        drawOval(Color(0x33FFFFFF), topLeft = Offset(w.x - w.rx * 0.6f, w.y - w.ry - 60f), size = Size(w.rx * 0.9f, w.ry * 0.4f))
        val n = (w.rx / 60f).toInt()
        for (i in 0 until n) {
            val a = i / n.toFloat() * 6.283f
            val bx = w.x + cos(a) * w.rx * 0.98f
            val by = w.y + sin(a) * w.ry * 0.98f
            drawCircle(Color(0xFF2E6B2E), radius = 46f, center = Offset(bx, by))
            drawCircle(Color(0xFF3F8A3A), radius = 32f, center = Offset(bx - 8f, by - 10f))
        }
    }
}

/**
 * Unit arena: [kind] 1 prajurit, 2 prajurit jarak jauh, 3 menara, 4 inti kristal.
 * [hpF] sisa HP (retakan pada bangunan), [face] arah hadap (-1/1).
 */
internal fun DrawScope.drawMobaUnit(kind: Int, blue: Boolean, x: Float, y: Float, t: Float, phase: Float, swing: Float, face: Float, hpF: Float) {
    val col = if (blue) BlueTeam else RedTeam
    val dark = lerp(col, Color.Black, 0.45f)
    when (kind) {
        3 -> {
            castShadow(x, y, 200f, 50f, 0.3f)
            // Alas batu
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFB0A898), Color(0xFF6E665A)), startY = y - 70f, endY = y), topLeft = Offset(x - 90f, y - 70f), size = Size(180f, 70f), cornerRadius = CornerRadius(14f))
            // Tiang
            val p = Path().apply { moveTo(x - 56f, y - 66f); lineTo(x - 38f, y - 230f); lineTo(x + 38f, y - 230f); lineTo(x + 56f, y - 66f); close() }
            drawPath(p, Brush.horizontalGradient(listOf(Color(0xFFE0D8C8), Color(0xFF9A9284), Color(0xFF6E665A)), startX = x - 56f, endX = x + 56f))
            for (i in 1..3) drawLine(Color(0x33000000), Offset(x - 50f + i * 2f, y - 66f - i * 40f), Offset(x + 50f - i * 2f, y - 66f - i * 40f), strokeWidth = 3f)
            drawRect(col, topLeft = Offset(x - 40f, y - 160f), size = Size(80f, 14f))
            drawRoundRect(Color(0xFF8A8274), topLeft = Offset(x - 60f, y - 250f), size = Size(120f, 26f), cornerRadius = CornerRadius(6f))
            // Kristal melayang
            val bob = sin(t * 2f + x) * 8f
            val c = Offset(x, y - 300f + bob)
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.6f), Color.Transparent), center = c, radius = 110f), radius = 110f, center = c)
            val cr = Path().apply { moveTo(c.x, c.y - 56f); lineTo(c.x + 30f, c.y); lineTo(c.x, c.y + 44f); lineTo(c.x - 30f, c.y); close() }
            drawPath(cr, Brush.linearGradient(listOf(Color.White, col, dark), start = Offset(c.x - 30f, c.y - 56f), end = Offset(c.x + 30f, c.y + 44f)))
            drawPath(cr, Ink3, style = Stroke(2.5f))
            if (hpF < 0.6f) drawLine(Ink3, Offset(x - 20f, y - 200f), Offset(x + 10f, y - 120f), strokeWidth = 3f)
            if (hpF < 0.3f) drawLine(Ink3, Offset(x + 30f, y - 220f), Offset(x - 5f, y - 90f), strokeWidth = 3f)
        }
        4 -> {
            castShadow(x, y, 320f, 80f, 0.3f)
            drawOval(Color(0xFF8A8274), topLeft = Offset(x - 170f, y - 60f), size = Size(340f, 110f))
            drawOval(Color(0xFFC8C0B0), topLeft = Offset(x - 150f, y - 70f), size = Size(300f, 96f))
            val g = 0.6f + sin(t * 2.4f) * 0.3f
            val c = Offset(x, y - 190f + sin(t * 1.5f) * 10f)
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.7f * g), Color.Transparent), center = c, radius = 230f), radius = 230f, center = c)
            rotate(t * 40f, pivot = c) {
                drawOval(col.copy(alpha = 0.7f), topLeft = Offset(c.x - 150f, c.y - 40f), size = Size(300f, 80f), style = Stroke(5f))
            }
            rotate(-t * 30f + 60f, pivot = c) {
                drawOval(Color.White.copy(alpha = 0.5f), topLeft = Offset(c.x - 130f, c.y - 30f), size = Size(260f, 60f), style = Stroke(3f))
            }
            val cr = Path().apply { moveTo(c.x, c.y - 120f); lineTo(c.x + 64f, c.y - 10f); lineTo(c.x, c.y + 100f); lineTo(c.x - 64f, c.y - 10f); close() }
            drawPath(cr, Brush.linearGradient(listOf(Color.White, col, dark), start = Offset(c.x - 64f, c.y - 120f), end = Offset(c.x + 64f, c.y + 100f)))
            drawLine(Color.White.copy(alpha = 0.8f), Offset(c.x - 20f, c.y - 80f), Offset(c.x - 40f, c.y - 10f), strokeWidth = 4f)
            drawPath(cr, Ink3, style = Stroke(3f))
            if (hpF < 0.5f) drawLine(Ink3, Offset(c.x - 10f, c.y - 90f), Offset(c.x + 20f, c.y + 40f), strokeWidth = 3f)
        }
        else -> {
            // Prajurit kecil: helm, tunik warna tim, pedang & perisai / tongkat
            val ranged = kind == 2
            val bob = sin(phase) * 2f
            castShadow(x, y, 50f, 14f, 0.24f)
            listOf(-1f, 1f).forEach { s -> drawLine(Color(0xFF4E3A2A), Offset(x + s * 7f, y - 24f), Offset(x + s * 8f + sin(phase + s) * 5f, y - 2f), strokeWidth = 7f, cap = StrokeCap.Round) }
            drawRoundRect(Brush.verticalGradient(listOf(col, dark), startY = y - 60f, endY = y - 20f), topLeft = Offset(x - 16f, y - 62f + bob), size = Size(32f, 42f), cornerRadius = CornerRadius(10f))
            drawCircle(Color(0xFFF1C9A5), radius = 13f, center = Offset(x, y - 74f + bob))
            if (ranged) {
                drawPath(Path().apply { moveTo(x - 16f, y - 76f + bob); lineTo(x, y - 100f + bob); lineTo(x + 16f, y - 76f + bob); close() }, dark)
                drawLine(Color(0xFF6D4C41), Offset(x + face * 20f, y - 20f), Offset(x + face * 22f, y - 96f), strokeWidth = 4f)
                drawCircle(col.copy(alpha = 0.8f + sin(t * 4f) * 0.2f), radius = 7f, center = Offset(x + face * 22f, y - 100f))
            } else {
                drawArc(Color(0xFF9E9E9E), 180f, 180f, true, topLeft = Offset(x - 14f, y - 88f + bob), size = Size(28f, 24f))
                val sw = swing * 70f
                rotate((-30f + sw) * face, pivot = Offset(x + face * 18f, y - 46f + bob)) {
                    drawLine(Color(0xFFE0E0E0), Offset(x + face * 18f, y - 46f + bob), Offset(x + face * 18f, y - 84f + bob), strokeWidth = 4f, cap = StrokeCap.Round)
                }
                drawOval(lerp(col, Color.White, 0.2f), topLeft = Offset(x - face * 26f - 10f, y - 60f + bob), size = Size(20f, 28f))
                drawOval(Ink3, topLeft = Offset(x - face * 26f - 10f, y - 60f + bob), size = Size(20f, 28f), style = Stroke(2f))
            }
            drawCircle(Ink3, radius = 2f, center = Offset(x + face * 5f, y - 75f + bob))
        }
    }
}

/** Tinggi gambar unit arena (untuk label & bar HP). */
internal fun mobaUnitHeight(kind: Int): Float = when (kind) { 3 -> 360f; 4 -> 330f; else -> 104f }
