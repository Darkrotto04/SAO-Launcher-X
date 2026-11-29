package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.aincrad.launcher.domain.model.MountKind
import kotlin.math.sin

private val MountInk = Color(0xE6261A1E)

/** Skala ukuran tiap jenis tunggangan. */
fun MountKind.scale(): Float = when (this) {
    MountKind.PONY -> 0.85f
    MountKind.HORSE -> 1.0f
    MountKind.WOLF -> 1.0f
    MountKind.GRIFFIN -> 1.1f
    MountKind.DRAGON -> 1.35f
}

/** Tinggi pelana dari tanah (unit dunia, sebelum skala). */
fun MountKind.saddleHeight(): Float = when (this) {
    MountKind.PONY -> 62f
    MountKind.HORSE -> 74f
    MountKind.WOLF -> 62f
    MountKind.GRIFFIN -> 72f
    MountKind.DRAGON -> 80f
} * scale()

/**
 * Tunggangan tampak samping, menghadap [dir] (1 = kanan, -1 = kiri).
 * [phase] = fase langkah; [moving] = sedang berlari.
 */
fun DrawScope.drawMount(kind: MountKind, x: Float, y: Float, dir: Float, phase: Float, moving: Boolean, time: Float, accent: Color) {
    val k = kind.scale()
    val run = if (moving) 1f else 0f
    val gallop = sin(phase) * run
    val hover = if (kind == MountKind.DRAGON || kind == MountKind.GRIFFIN) sin(time * 2.2f) * 3f else 0f
    val bodyBob = kotlin.math.abs(sin(phase)) * 4f * run + hover
    fun px(n: Float) = x + dir * n * k
    fun py(n: Float) = y - n * k - bodyBob
    val stroke = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun fillOut(p: Path, b: Brush) { drawPath(p, b); drawPath(p, MountInk, style = stroke) }
    fun fillOutC(p: Path, c: Color) { drawPath(p, c); drawPath(p, MountInk, style = stroke) }
    fun leg(hipX: Float, hipY: Float, swing: Float, len: Float, w: Float, c: Color, hoof: Color) {
        val knee = Offset(px(hipX + swing * 10f), py(hipY - len * 0.5f) + kotlin.math.max(0f, swing) * -6f * k)
        val foot = Offset(px(hipX + swing * 18f), y - kotlin.math.max(0f, swing) * 8f * k)
        drawLine(MountInk, Offset(px(hipX), py(hipY)), knee, strokeWidth = w * k + 4f, cap = StrokeCap.Round)
        drawLine(MountInk, knee, foot, strokeWidth = w * 0.8f * k + 4f, cap = StrokeCap.Round)
        drawLine(c, Offset(px(hipX), py(hipY)), knee, strokeWidth = w * k, cap = StrokeCap.Round)
        drawLine(c, knee, foot, strokeWidth = w * 0.8f * k, cap = StrokeCap.Round)
        drawCircle(hoof, radius = w * 0.5f * k, center = foot)
    }

    // Bayangan
    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(x - 62f * k, y - 10f * k), size = androidx.compose.ui.geometry.Size(124f * k, 22f * k))

    when (kind) {
        MountKind.PONY, MountKind.HORSE -> {
            val body = if (kind == MountKind.PONY) Color(0xFFC8A27A) else Color(0xFF5D4037)
            val dark = lerp(body, Color.Black, 0.3f)
            val mane = if (kind == MountKind.PONY) Color(0xFFF5E6C8) else Color(0xFF1B1210)
            // Ekor
            val tail = Path().apply {
                moveTo(px(-44f), py(60f))
                cubicTo(px(-66f), py(58f + gallop * 4f), px(-70f), py(30f), px(-60f), py(18f))
            }
            drawPath(tail, MountInk, style = Stroke(12f * k + 4f, cap = StrokeCap.Round))
            drawPath(tail, mane, style = Stroke(12f * k, cap = StrokeCap.Round))
            // Kaki jauh
            leg(-30f, 46f, -gallop, 46f, 10f, dark, Color(0xFF3E2723))
            leg(30f, 46f, gallop, 46f, 10f, dark, Color(0xFF3E2723))
            // Badan
            val torso = Path().apply { addOval(Rect(px(-50f).coerceAtMost(px(50f)), py(76f), px(-50f).coerceAtLeast(px(50f)), py(36f))) }
            fillOut(torso, Brush.verticalGradient(listOf(lerp(body, Color.White, 0.2f), body, dark), startY = py(76f), endY = py(36f)))
            // Leher + kepala
            val neck = Path().apply {
                moveTo(px(28f), py(70f))
                lineTo(px(52f), py(112f))
                lineTo(px(66f), py(104f))
                lineTo(px(46f), py(56f))
                close()
            }
            fillOutC(neck, body)
            val head = Path().apply {
                moveTo(px(48f), py(116f))
                quadraticTo(px(62f), py(124f), px(86f), py(100f))
                quadraticTo(px(92f), py(92f), px(84f), py(88f))
                lineTo(px(60f), py(98f))
                close()
            }
            fillOutC(head, body)
            drawPath(Path().apply { moveTo(px(54f), py(118f)); lineTo(px(58f), py(132f)); lineTo(px(62f), py(118f)); close() }, dark)
            drawCircle(MountInk, radius = 2.6f * k, center = Offset(px(66f), py(110f)))
            // Surai
            drawLine(mane, Offset(px(50f), py(118f)), Offset(px(26f), py(72f)), strokeWidth = 8f * k, cap = StrokeCap.Round)
            // Pelana / kain zirah
            val saddle = Path().apply {
                moveTo(px(-20f), py(78f)); lineTo(px(20f), py(78f)); lineTo(px(24f), py(56f)); lineTo(px(-24f), py(56f)); close()
            }
            fillOutC(saddle, if (kind == MountKind.HORSE) Color(0xFFB71C1C) else Color(0xFF6D4C41))
            if (kind == MountKind.HORSE) {
                drawLine(Color(0xFFFFC94A), Offset(px(-22f), py(58f)), Offset(px(22f), py(58f)), strokeWidth = 3f * k)
                // Pelindung kepala
                drawLine(Color(0xFFB0BEC5), Offset(px(60f), py(114f)), Offset(px(80f), py(98f)), strokeWidth = 6f * k, cap = StrokeCap.Round)
            }
            // Kaki dekat
            leg(-26f, 44f, gallop, 46f, 11f, body, Color(0xFF3E2723))
            leg(34f, 44f, -gallop, 46f, 11f, body, Color(0xFF3E2723))
        }
        MountKind.WOLF -> {
            val fur = Color(0xFF546E7A)
            val dark = Color(0xFF263238)
            val tail = Path().apply {
                moveTo(px(-44f), py(58f))
                cubicTo(px(-70f), py(70f + gallop * 6f), px(-80f), py(50f), px(-72f), py(40f))
            }
            drawPath(tail, MountInk, style = Stroke(18f * k + 4f, cap = StrokeCap.Round))
            drawPath(tail, fur, style = Stroke(18f * k, cap = StrokeCap.Round))
            leg(-30f, 40f, -gallop, 40f, 11f, dark, dark)
            leg(28f, 40f, gallop, 40f, 11f, dark, dark)
            val torso = Path().apply { addOval(Rect(minOf(px(-50f), px(48f)), py(70f), maxOf(px(-50f), px(48f)), py(32f))) }
            fillOut(torso, Brush.verticalGradient(listOf(Color(0xFF90A4AE), fur, dark), startY = py(70f), endY = py(32f)))
            val head = Path().apply {
                moveTo(px(32f), py(78f))
                lineTo(px(56f), py(92f))
                lineTo(px(84f), py(72f))
                lineTo(px(78f), py(64f))
                lineTo(px(42f), py(56f))
                close()
            }
            fillOutC(head, fur)
            drawPath(Path().apply { moveTo(px(46f), py(86f)); lineTo(px(50f), py(104f)); lineTo(px(58f), py(88f)); close() }, dark)
            drawCircle(Color(0xFF80DEEA), radius = 3.2f * k, center = Offset(px(64f), py(80f)))
            drawCircle(Color(0x6680DEEA), radius = 7f * k, center = Offset(px(64f), py(80f)))
            val saddle = Path().apply { moveTo(px(-18f), py(72f)); lineTo(px(18f), py(72f)); lineTo(px(20f), py(54f)); lineTo(px(-20f), py(54f)); close() }
            fillOutC(saddle, Color(0xFF4A148C))
            leg(-24f, 38f, gallop, 40f, 12f, fur, dark)
            leg(32f, 38f, -gallop, 40f, 12f, fur, dark)
        }
        MountKind.GRIFFIN, MountKind.DRAGON -> {
            val dragon = kind == MountKind.DRAGON
            val body = if (dragon) Color(0xFFC62828) else Color(0xFFD4A15A)
            val belly = if (dragon) Color(0xFFFFB74D) else Color(0xFFF3E0C0)
            val dark = lerp(body, Color.Black, 0.35f)
            val flap = sin(time * (if (moving) 9f else 4f))
            // Sayap jauh
            fun wing(offset: Float, far: Boolean) {
                val tipY = 150f + flap * 40f + offset
                val p = Path().apply {
                    moveTo(px(-6f), py(70f))
                    lineTo(px(-40f), py(tipY))
                    if (dragon) {
                        lineTo(px(-64f), py(tipY - 30f))
                        lineTo(px(-50f), py(96f))
                        lineTo(px(-36f), py(100f))
                        lineTo(px(-26f), py(84f))
                    } else {
                        quadraticTo(px(-80f), py(tipY - 20f), px(-70f), py(96f))
                        quadraticTo(px(-40f), py(80f), px(-26f), py(78f))
                    }
                    close()
                }
                val c = if (far) dark else (if (dragon) Color(0xFF8E1B1B) else Color(0xFFFFF8E1))
                fillOutC(p, c)
                if (dragon) {
                    drawLine(MountInk, Offset(px(-40f), py(tipY)), Offset(px(-36f), py(100f)), strokeWidth = 2f)
                    drawLine(MountInk, Offset(px(-40f), py(tipY)), Offset(px(-50f), py(96f)), strokeWidth = 2f)
                }
            }
            wing(10f, far = true)
            // Ekor
            val tail = Path().apply {
                moveTo(px(-40f), py(56f))
                cubicTo(px(-80f), py(50f + gallop * 6f), px(-96f), py(78f), px(-110f), py(64f))
            }
            drawPath(tail, MountInk, style = Stroke((if (dragon) 14f else 8f) * k + 4f, cap = StrokeCap.Round))
            drawPath(tail, body, style = Stroke((if (dragon) 14f else 8f) * k, cap = StrokeCap.Round))
            if (dragon) {
                fillOutC(Path().apply { moveTo(px(-108f), py(64f)); lineTo(px(-124f), py(76f)); lineTo(px(-120f), py(56f)); close() }, dark)
            } else {
                drawCircle(Color(0xFF8D6E63), radius = 7f * k, center = Offset(px(-110f), py(64f)))
            }
            leg(-30f, 40f, -gallop, 40f, 13f, dark, dark)
            leg(28f, 40f, gallop, 40f, 13f, dark, dark)
            val torso = Path().apply { addOval(Rect(minOf(px(-50f), px(48f)), py(76f), maxOf(px(-50f), px(48f)), py(32f))) }
            fillOut(torso, Brush.verticalGradient(listOf(lerp(body, Color.White, 0.2f), body, belly), startY = py(76f), endY = py(32f)))
            if (dragon) {
                // Sisik punggung
                for (i in 0 until 5) {
                    val bx = -36f + i * 16f
                    fillOutC(Path().apply { moveTo(px(bx - 5f), py(74f)); lineTo(px(bx), py(84f)); lineTo(px(bx + 5f), py(74f)); close() }, Color(0xFFFFC94A))
                }
            }
            // Leher + kepala
            val neck = Path().apply {
                moveTo(px(30f), py(70f))
                cubicTo(px(54f), py(90f), px(52f), py(110f), px(64f), py(124f))
                lineTo(px(78f), py(116f))
                cubicTo(px(66f), py(100f), px(64f), py(76f), px(44f), py(52f))
                close()
            }
            fillOutC(neck, if (dragon) body else Color(0xFFFFFFFF))
            if (dragon) {
                val head = Path().apply {
                    moveTo(px(60f), py(130f)); lineTo(px(100f), py(122f)); lineTo(px(104f), py(112f)); lineTo(px(76f), py(108f)); close()
                }
                fillOutC(head, body)
                fillOutC(Path().apply { moveTo(px(62f), py(130f)); lineTo(px(50f), py(150f)); lineTo(px(70f), py(132f)); close() }, Color(0xFFFFF3E0))
                fillOutC(Path().apply { moveTo(px(70f), py(130f)); lineTo(px(64f), py(146f)); lineTo(px(78f), py(130f)); close() }, Color(0xFFFFF3E0))
                drawCircle(Color(0xFFFFEB3B), radius = 3.2f * k, center = Offset(px(82f), py(122f)))
                // Napas api kecil
                if (moving) {
                    drawCircle(Brush.radialGradient(listOf(Color(0xCCFFA000), Color.Transparent), center = Offset(px(112f), py(116f)), radius = 16f * k), radius = 16f * k, center = Offset(px(112f), py(116f)))
                }
            } else {
                val head = Path().apply { addOval(Rect(minOf(px(60f), px(86f)), py(134f), maxOf(px(60f), px(86f)), py(110f))) }
                fillOutC(head, Color.White)
                fillOutC(Path().apply { moveTo(px(84f), py(126f)); lineTo(px(100f), py(118f)); lineTo(px(84f), py(114f)); close() }, Color(0xFFFFB300))
                drawCircle(MountInk, radius = 2.8f * k, center = Offset(px(76f), py(124f)))
            }
            val saddle = Path().apply { moveTo(px(-18f), py(78f)); lineTo(px(18f), py(78f)); lineTo(px(20f), py(58f)); lineTo(px(-20f), py(58f)); close() }
            fillOutC(saddle, if (dragon) Color(0xFF212121) else Color(0xFF1565C0))
            drawLine(accent, Offset(px(-20f), py(60f)), Offset(px(20f), py(60f)), strokeWidth = 3f * k)
            leg(-24f, 38f, gallop, 40f, 14f, body, dark)
            leg(32f, 38f, -gallop, 40f, 14f, body, dark)
            wing(0f, far = false)
        }
    }
}

/** Kaki penunggang yang menjuntai di sisi tunggangan. */
fun DrawScope.drawRiderLeg(x: Float, saddleY: Float, dir: Float, pants: Color) {
    drawLine(MountInk, Offset(x + dir * 4f, saddleY - 4f), Offset(x + dir * 8f, saddleY + 22f), strokeWidth = 14f, cap = StrokeCap.Round)
    drawLine(pants, Offset(x + dir * 4f, saddleY - 4f), Offset(x + dir * 8f, saddleY + 22f), strokeWidth = 10f, cap = StrokeCap.Round)
    drawOval(MountInk, topLeft = Offset(x + dir * 8f - 9f, saddleY + 18f), size = androidx.compose.ui.geometry.Size(18f, 14f))
    drawOval(Color(0xFF7B5236), topLeft = Offset(x + dir * 8f - 7.5f, saddleY + 19.5f), size = androidx.compose.ui.geometry.Size(15f, 11f))
}
