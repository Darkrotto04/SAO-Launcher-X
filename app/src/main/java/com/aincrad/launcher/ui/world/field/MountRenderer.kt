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

/** Pengali ukuran agar skalatis terhadap pemain: griffin 1,5×, naga 2× dari ukuran lama. */
fun MountKind.sizeMul(): Float = when (this) {
    MountKind.GRIFFIN -> 1.5f
    MountKind.DRAGON -> 1.9f
    MountKind.PEGASUS -> 1.2f
    MountKind.WYVERN -> 1.05f
    else -> 1f
}

/** Skala ukuran tiap jenis tunggangan. */
fun MountKind.scale(): Float = when (this) {
    MountKind.PONY -> 0.85f
    MountKind.HORSE -> 1.0f
    MountKind.WOLF -> 1.0f
    MountKind.GRIFFIN -> 1.1f
    MountKind.DRAGON -> 1.35f
    MountKind.PEGASUS, MountKind.UNICORN -> 1.0f
    MountKind.WYVERN -> 1.25f
} * sizeMul()

/** Tinggi duduk penunggang (naga: di pangkal leher, lebih tinggi dari punggung). */
fun MountKind.riderHeight(): Float = saddleHeight() * (if (this == MountKind.DRAGON || this == MountKind.WYVERN) 1.04f else 1f)

/** Titik duduk penunggang di tampilan samping 2D: (maju, tinggi) dalam unit dunia sebelum transformasi kartu. */
fun MountKind.seat2D(): Pair<Float, Float> = when (this) {
    MountKind.DRAGON, MountKind.WYVERN -> 26f * scale() to 82f * scale()
    else -> -4f to saddleHeight()
}

/** Tinggi pelana dari tanah (unit dunia, sebelum skala). */
fun MountKind.saddleHeight(): Float = when (this) {
    MountKind.PONY -> 62f
    MountKind.HORSE -> 74f
    MountKind.WOLF -> 62f
    MountKind.GRIFFIN -> 72f
    MountKind.DRAGON -> 70f
    MountKind.PEGASUS, MountKind.UNICORN -> 74f
    MountKind.WYVERN -> 66f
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
    // Naga: badan lebih rendah = kaki pendek & kekar (proporsi referensi)
    val drop = if (kind == MountKind.DRAGON) 14f else 0f
    fun py(n: Float) = y - (n - drop) * k - bodyBob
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
        MountKind.PONY, MountKind.HORSE, MountKind.PEGASUS, MountKind.UNICORN -> {
            val white = kind == MountKind.PEGASUS || kind == MountKind.UNICORN
            val body = when (kind) { MountKind.PONY -> Color(0xFFC8A27A); MountKind.HORSE -> Color(0xFF5D4037); else -> Color(0xFFF4F2EE) }
            val dark = lerp(body, Color.Black, if (white) 0.18f else 0.3f)
            val mane = when (kind) { MountKind.PONY -> Color(0xFFF5E6C8); MountKind.HORSE -> Color(0xFF1B1210); MountKind.PEGASUS -> Color(0xFFF48FB1); else -> Color(0xFFE3EAF2) }
            // Sayap pegasus (bulu putih berlapis)
            fun pegWing(far: Boolean) {
                val fl = sin(time * (if (moving) 8f else 3f)) * 14f
                for (i in 0 until 6) {
                    val t = i / 5f
                    val bx = 10f - t * 34f
                    val tipX = bx - 34f - t * 20f
                    val tipY = 150f + fl - t * 30f
                    val p = Path().apply { moveTo(px(bx + 8f), py(80f)); quadraticTo(px(bx - 4f), py(tipY - 10f), px(tipX), py(tipY)); quadraticTo(px(bx - 14f), py(110f), px(bx - 6f), py(80f)); close() }
                    drawPath(p, if (far) Color(0xFFD7DEE6) else Color.White)
                    drawPath(p, MountInk, style = Stroke(1.6f))
                }
            }
            if (kind == MountKind.PEGASUS) pegWing(true)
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
            drawCircle(if (white) Color(0xFF1E88E5) else MountInk, radius = 2.6f * k, center = Offset(px(66f), py(110f)))
            // Surai
            drawLine(mane, Offset(px(50f), py(118f)), Offset(px(26f), py(72f)), strokeWidth = (if (white) 12f else 8f) * k, cap = StrokeCap.Round)
            if (kind == MountKind.UNICORN) {
                // Tanduk emas spiral + kilau
                val horn = Path().apply { moveTo(px(60f), py(118f)); lineTo(px(78f), py(150f)); lineTo(px(66f), py(116f)); close() }
                drawPath(horn, Brush.linearGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFB300)), start = Offset(px(60f), py(118f)), end = Offset(px(78f), py(150f))))
                drawPath(horn, MountInk, style = Stroke(1.6f))
                for (i in 1..3) drawLine(Color(0xFFB8860B), Offset(px(60f + i * 4f), py(118f + i * 7f)), Offset(px(64f + i * 4f), py(117f + i * 7f)), strokeWidth = 1.5f)
                val g = (sin(time * 4f) + 1f) / 2f
                drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.4f + g * 0.5f), radius = 4f * k, center = Offset(px(78f), py(150f)))
            }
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
            val hoof = if (white) Color(0xFFFFC94A) else Color(0xFF3E2723)
            leg(-26f, 44f, gallop, 46f, 11f, body, hoof)
            leg(34f, 44f, -gallop, 46f, 11f, body, hoof)
            if (kind == MountKind.PEGASUS) pegWing(false)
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
        MountKind.GRIFFIN, MountKind.DRAGON, MountKind.WYVERN -> {
            val wyvern = kind == MountKind.WYVERN
            val dragon = kind == MountKind.DRAGON || wyvern
            // Griffin: badan singa cokelat keemasan + depan elang putih. Naga: sisik ungu-nila, perut krem, tanduk emas.
            val body = if (wyvern) Color(0xFFE6E1D6) else if (dragon) Color(0xFF5646A8) else Color(0xFFB9834A)
            val belly = if (wyvern) Color(0xFFC9BEA6) else if (dragon) Color(0xFFE2C392) else Color(0xFFE6CFA4)
            val dark = lerp(body, Color.Black, 0.35f)
            val feather = Color(0xFFF7F3EA)
            val talon = Color(0xFFE8B83A)
            val claw = if (dragon) Color(0xFFF3EEF9) else Color(0xFF2A2018)
            val fin = if (wyvern) Color(0xFFD6D0C4) else Color(0xFFB39DDB)
            val flap = sin(time * (if (moving) 9f else 4f))

            // Kaki elang (depan griffin): paha berbulu, tarsus kuning bersisik, 3 jari depan + 1 belakang bercakar
            fun talonLeg(hipX: Float, hipY: Float, swing: Float, near: Boolean) {
                val thigh = Path().apply { addOval(Rect(minOf(px(hipX - 9f), px(hipX + 9f)), py(hipY + 6f), maxOf(px(hipX - 9f), px(hipX + 9f)), py(hipY - 22f))) }
                fillOutC(thigh, if (near) feather else lerp(feather, Color.Black, 0.25f))
                val lift = kotlin.math.max(0f, swing) * 8f
                val ankle = Offset(px(hipX + 2f + swing * 12f), y - (6f + lift) * k)
                val knee = Offset(px(hipX + swing * 4f), py(hipY - 18f))
                val tc = if (near) talon else lerp(talon, Color.Black, 0.25f)
                drawLine(MountInk, knee, ankle, strokeWidth = 9f * k + 4f, cap = StrokeCap.Round)
                drawLine(tc, knee, ankle, strokeWidth = 9f * k, cap = StrokeCap.Round)
                // Sisik melintang
                for (i in 1..3) {
                    val t = i / 4f
                    val c = Offset(knee.x + (ankle.x - knee.x) * t, knee.y + (ankle.y - knee.y) * t)
                    drawLine(MountInk.copy(alpha = 0.5f), Offset(c.x - 3f * k, c.y), Offset(c.x + 3f * k, c.y), strokeWidth = 1.2f)
                }
                for (i in 0..2) {
                    val toe = Offset(ankle.x + dir * (8f + i * 4f) * k, ankle.y + (5f - i * 2f) * k + lift * k * 0.3f)
                    drawLine(MountInk, ankle, toe, strokeWidth = 4f * k + 3f, cap = StrokeCap.Round)
                    drawLine(tc, ankle, toe, strokeWidth = 4f * k, cap = StrokeCap.Round)
                    val tip = Offset(toe.x + dir * 6f * k, toe.y + 5f * k)
                    drawPath(Path().apply { moveTo(toe.x, toe.y - 2f * k); quadraticTo(tip.x, toe.y - 1f * k, tip.x, tip.y); lineTo(toe.x, toe.y + 2f * k); close() }, claw)
                }
                val back = Offset(ankle.x - dir * 7f * k, ankle.y + 3f * k)
                drawLine(MountInk, ankle, back, strokeWidth = 3.5f * k + 3f, cap = StrokeCap.Round)
                drawLine(tc, ankle, back, strokeWidth = 3.5f * k, cap = StrokeCap.Round)
                drawPath(Path().apply { moveTo(back.x, back.y - 2f * k); lineTo(back.x - dir * 4f * k, back.y + 3f * k); lineTo(back.x + dir * 1f * k, back.y + 2f * k); close() }, claw)
            }
            // Kaki binatang buas digitigrade (singa / naga): paha berotot, lutut, tumit ke belakang, telapak / cakar
            fun beastLeg(hipX: Float, hipY: Float, swing: Float, len: Float, near: Boolean, rear: Boolean) {
                val c = if (near) body else dark
                val thigh = Path().apply {
                    val w = if (rear) (if (dragon) 19f else 15f) else (if (dragon) 14f else 11f)
                    addOval(Rect(minOf(px(hipX - w), px(hipX + w)), py(hipY + 10f), maxOf(px(hipX - w), px(hipX + w)), py(hipY - len * 0.5f)))
                }
                fillOutC(thigh, c)
                val lift = kotlin.math.max(0f, swing) * 8f
                val knee = Offset(px(hipX + (if (rear) 6f else -2f) + swing * 8f), py(hipY - len * 0.42f))
                val hock = Offset(px(hipX + (if (rear) -6f else 2f) + swing * 12f), py(hipY - len * 0.75f) - lift * k * 0.4f)
                val paw = Offset(px(hipX + 2f + swing * 16f), y - (5f + lift) * k)
                val lw = if (dragon) 14f else 10f
                drawLine(MountInk, knee, hock, strokeWidth = lw * k + 4f, cap = StrokeCap.Round)
                drawLine(MountInk, hock, paw, strokeWidth = lw * 0.75f * k + 4f, cap = StrokeCap.Round)
                drawLine(c, knee, hock, strokeWidth = lw * k, cap = StrokeCap.Round)
                drawLine(lerp(c, Color.Black, 0.1f), hock, paw, strokeWidth = lw * 0.75f * k, cap = StrokeCap.Round)
                // Telapak
                val padW = 14f * k
                val pad = Path().apply { addOval(Rect(minOf(paw.x - dir * 4f * k, paw.x + dir * padW), paw.y - 5f * k, maxOf(paw.x - dir * 4f * k, paw.x + dir * padW), paw.y + 4f * k)) }
                fillOutC(pad, c)
                if (dragon) {
                    for (i in 0..3) {
                        val base = Offset(paw.x + dir * (3f + i * 3.6f) * k, paw.y + 1f * k)
                        drawPath(Path().apply { moveTo(base.x - 2f * k, base.y); quadraticTo(base.x + dir * 7f * k, base.y - 2f * k, base.x + dir * 8f * k, base.y + 6f * k); lineTo(base.x + 2f * k, base.y + 1f * k); close() }, claw)
                        drawPath(Path().apply { moveTo(base.x - 2f * k, base.y); quadraticTo(base.x + dir * 7f * k, base.y - 2f * k, base.x + dir * 8f * k, base.y + 6f * k); lineTo(base.x + 2f * k, base.y + 1f * k); close() }, MountInk, style = Stroke(1.2f))
                    }
                } else {
                    // Jari singa (garis antar jari)
                    for (i in 1..2) drawLine(MountInk.copy(alpha = 0.6f), Offset(paw.x + dir * (2f + i * 4f) * k, paw.y - 1f * k), Offset(paw.x + dir * (2f + i * 4f) * k, paw.y + 4f * k), strokeWidth = 1.4f)
                }
            }
            // Sayap: naga = selaput bertulang jari; griffin = bulu elang berlapis
            // Rentang sayap lebar: titik sayap direntang 1.9× ke belakang & tip lebih tinggi
            fun wx(n: Float) = px(-6f + (n + 6f) * 1.9f)
            fun wing(offset: Float, far: Boolean) {
                val tipY = 178f + flap * 55f + offset
                if (dragon) {
                    val wrist = Offset(wx(-34f), py(tipY))
                    val f0 = Offset(wx(-58f), py(tipY + 12f))
                    val f1 = Offset(wx(-80f), py(tipY - 24f))
                    val f2 = Offset(wx(-70f), py(96f))
                    val membrane = Path().apply {
                        moveTo(wx(-6f), py(72f)); lineTo(wrist.x, wrist.y); lineTo(f0.x, f0.y)
                        quadraticTo(wx(-64f), py(tipY - 2f), f1.x, f1.y)
                        quadraticTo(wx(-70f), py(110f), f2.x, f2.y)
                        quadraticTo(wx(-48f), py(92f), wx(-26f), py(80f))
                        close()
                    }
                    drawPath(membrane, Brush.verticalGradient(listOf(if (far) lerp(fin, Color.Black, 0.35f) else fin, if (wyvern) Color(0xFFA89F8E) else if (far) Color(0xFF3B2A78) else Color(0xFF7E57C2)), startY = wrist.y, endY = py(80f)))
                    drawPath(membrane, MountInk, style = stroke)
                    val bone = if (far) dark else body
                    drawLine(MountInk, Offset(wx(-6f), py(72f)), wrist, strokeWidth = 6f * k + 3f, cap = StrokeCap.Round)
                    drawLine(bone, Offset(wx(-6f), py(72f)), wrist, strokeWidth = 6f * k, cap = StrokeCap.Round)
                    listOf(f0, f1, f2).forEach { f ->
                        drawLine(MountInk, wrist, f, strokeWidth = 3f * k + 2f, cap = StrokeCap.Round)
                        drawLine(bone, wrist, f, strokeWidth = 3f * k, cap = StrokeCap.Round)
                    }
                    drawPath(Path().apply { moveTo(wrist.x, wrist.y); lineTo(wrist.x + dir * 4f * k, wrist.y - 8f * k); lineTo(wrist.x + dir * 6f * k, wrist.y + 1f * k); close() }, claw)
                } else {
                    // Bulu penutup krem lalu bulu primer cokelat panjang berujung gelap
                    val covert = Path().apply {
                        moveTo(wx(-6f), py(72f)); quadraticTo(wx(-20f), py(tipY - 4f), wx(-38f), py(tipY))
                        quadraticTo(wx(-46f), py(tipY - 20f), wx(-40f), py(96f)); quadraticTo(wx(-26f), py(84f), wx(-16f), py(76f)); close()
                    }
                    for (i in 0 until 7) {
                        val t = i / 6f
                        val bx = -38f + t * 24f
                        val byy = tipY - t * (tipY - 80f) * 0.85f
                        val len = 46f - t * 18f
                        val feat = Path().apply {
                            moveTo(wx(bx + 5f), py(byy)); quadraticTo(wx(bx - len * 0.6f), py(byy - 4f), wx(bx - len), py(byy - 14f - t * 10f))
                            quadraticTo(wx(bx - len * 0.5f), py(byy - 14f), wx(bx - 3f), py(byy - 8f)); close()
                        }
                        val fc = if (i % 2 == 0) Color(0xFF9C7448) else Color(0xFF85603A)
                        drawPath(feat, Brush.horizontalGradient(listOf(if (far) lerp(fc, Color.Black, 0.3f) else fc, Color(0xFF3E2A1A)), startX = wx(bx), endX = wx(bx - len)))
                        drawPath(feat, MountInk, style = Stroke(1.6f, join = StrokeJoin.Round))
                    }
                    fillOutC(covert, if (far) lerp(Color(0xFFE6D3B5), Color.Black, 0.3f) else Color(0xFFE6D3B5))
                    for (i in 0..2) drawLine(Color(0x55704E2E), Offset(wx(-14f - i * 8f), py(tipY - 8f - i * 6f)), Offset(wx(-22f - i * 8f), py(90f)), strokeWidth = 1.4f)
                }
            }
            wing(10f, far = true)
            // Ekor: naga panjang meruncing + sirip daun; griffin = ekor singa berjumbai
            val tail = Path().apply {
                moveTo(px(-40f), py(56f))
                cubicTo(px(-80f), py(50f + gallop * 6f), px(-96f), py(78f), px(-110f), py(64f))
            }
            drawPath(tail, MountInk, style = Stroke((if (dragon) 14f else 6f) * k + 4f, cap = StrokeCap.Round))
            drawPath(tail, body, style = Stroke((if (dragon) 14f else 6f) * k, cap = StrokeCap.Round))
            if (dragon) {
                drawPath(tail, MountInk.copy(alpha = 0.25f), style = Stroke(2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 7f))))
                fillOutC(Path().apply { moveTo(px(-106f), py(64f)); quadraticTo(px(-118f), py(84f), px(-134f), py(68f)); quadraticTo(px(-120f), py(54f), px(-106f), py(64f)); close() }, fin)
            } else {
                fillOutC(Path().apply { moveTo(px(-104f), py(62f)); quadraticTo(px(-118f), py(76f), px(-122f), py(58f)); quadraticTo(px(-114f), py(52f), px(-104f), py(62f)); close() }, Color(0xFF5D4037))
            }
            // Kaki jauh
            if (wyvern) Unit else if (dragon) beastLeg(28f, 40f, gallop, 28f, near = false, rear = false) else talonLeg(28f, 46f, gallop, near = false)
            beastLeg(-30f, 42f, -gallop, if (dragon) 30f else 44f, near = false, rear = true)
            val torso = Path().apply { addOval(Rect(minOf(px(-50f), px(48f)), py(76f), maxOf(px(-50f), px(48f)), py(32f))) }
            fillOut(torso, Brush.verticalGradient(listOf(lerp(body, Color.White, 0.2f), body, belly), startY = py(76f), endY = py(32f)))
            if (dragon) {
                // Pelat perut bersisik
                for (i in 0 until 6) {
                    val bx = -34f + i * 14f
                    drawLine(lerp(belly, Color(0xFF8D6E4A), 0.4f), Offset(px(bx), py(34f)), Offset(px(bx + 4f), py(42f)), strokeWidth = 1.6f)
                }
                // Sirip punggung ungu muda
                for (i in 0 until 5) {
                    val bx = -36f + i * 16f
                    fillOutC(Path().apply { moveTo(px(bx - 6f), py(74f)); quadraticTo(px(bx - 2f), py(88f), px(bx - 6f), py(90f)); lineTo(px(bx + 6f), py(74f)); close() }, fin)
                }
            } else {
                // Dada berbulu putih (separuh elang) menutup bahu
                val chest = Path().apply {
                    moveTo(px(8f), py(78f)); quadraticTo(px(40f), py(84f), px(52f), py(62f))
                    quadraticTo(px(50f), py(36f), px(30f), py(30f)); lineTo(px(26f), py(40f)); lineTo(px(20f), py(34f)); lineTo(px(14f), py(44f)); quadraticTo(px(4f), py(60f), px(8f), py(78f)); close()
                }
                fillOutC(chest, feather)
            }
            // Leher + kepala
            val neck = Path().apply {
                moveTo(px(30f), py(70f))
                cubicTo(px(54f), py(90f), px(52f), py(110f), px(64f), py(124f))
                lineTo(px(78f), py(116f))
                cubicTo(px(66f), py(100f), px(64f), py(76f), px(44f), py(52f))
                close()
            }
            fillOutC(neck, if (dragon) body else feather)
            if (dragon) {
                // Kepala imut: moncong bulat, mata besar, tanduk emas, sirip telinga
                fillOutC(Path().apply {
                    moveTo(px(58f), py(124f)); quadraticTo(px(64f), py(142f), px(84f), py(136f))
                    quadraticTo(px(106f), py(130f), px(106f), py(118f)); quadraticTo(px(102f), py(108f), px(84f), py(108f))
                    quadraticTo(px(66f), py(108f), px(58f), py(124f)); close()
                }, body)
                fillOutC(Path().apply { moveTo(px(78f), py(112f)); quadraticTo(px(96f), py(108f), px(104f), py(114f)); quadraticTo(px(92f), py(104f), px(78f), py(106f)); close() }, belly)
                fillOutC(Path().apply { moveTo(px(66f), py(136f)); quadraticTo(px(56f), py(150f), px(46f), py(152f)); quadraticTo(px(58f), py(140f), px(72f), py(134f)); close() }, Color(0xFFE0B54A))
                fillOutC(Path().apply { moveTo(px(62f), py(128f)); lineTo(px(44f), py(132f)); lineTo(px(60f), py(122f)); close() }, fin)
                // Mata garang: kuning, pupil celah, alis menukik + gigi
                drawOval(Color(0xFFFFC107), topLeft = Offset(minOf(px(80f), px(90f)), py(127f)), size = androidx.compose.ui.geometry.Size(10f * k, 6f * k))
                drawLine(MountInk, Offset(px(85.5f), py(127.5f)), Offset(px(85.5f), py(121.5f)), strokeWidth = 1.6f * k)
                drawLine(MountInk, Offset(px(76f), py(132f)), Offset(px(92f), py(126f)), strokeWidth = 3f * k, cap = StrokeCap.Round)
                for (i in 0..3) drawPath(Path().apply { moveTo(px(84f + i * 5f), py(110f)); lineTo(px(86f + i * 5f), py(105f)); lineTo(px(88f + i * 5f), py(110f)); close() }, Color.White)
                drawCircle(MountInk, radius = 1.4f * k, center = Offset(px(102f), py(122f)))
                if (moving) {
                    drawCircle(Brush.radialGradient(listOf(Color(0xCCB388FF), Color.Transparent), center = Offset(px(116f), py(116f)), radius = 16f * k), radius = 16f * k, center = Offset(px(116f), py(116f)))
                }
            } else {
                // Kepala elang: jambul ke belakang, paruh kuning bengkok, alis tegas, mata kuning
                fillOutC(Path().apply { moveTo(px(64f), py(130f)); lineTo(px(46f), py(140f)); lineTo(px(58f), py(124f)); lineTo(px(42f), py(126f)); lineTo(px(60f), py(116f)); close() }, feather)
                val head = Path().apply { addOval(Rect(minOf(px(58f), px(88f)), py(138f), maxOf(px(58f), px(88f)), py(110f))) }
                fillOutC(head, feather)
                fillOutC(Path().apply {
                    moveTo(px(84f), py(130f)); quadraticTo(px(98f), py(130f), px(104f), py(120f))
                    quadraticTo(px(104f), py(112f), px(98f), py(110f)); quadraticTo(px(100f), py(116f), px(94f), py(118f)); lineTo(px(84f), py(118f)); close()
                }, Color(0xFFF2B630))
                drawLine(MountInk, Offset(px(86f), py(122f)), Offset(px(98f), py(121f)), strokeWidth = 1.4f)
                drawCircle(Color(0xFFFFC107), radius = 3.8f * k, center = Offset(px(77f), py(126f)))
                drawCircle(MountInk, radius = 1.8f * k, center = Offset(px(78f), py(126f)))
                drawLine(Color(0xFF8D8677), Offset(px(70f), py(131f)), Offset(px(84f), py(129f)), strokeWidth = 2.4f * k, cap = StrokeCap.Round)
            }
            val saddle = Path().apply { moveTo(px(-18f), py(78f)); lineTo(px(18f), py(78f)); lineTo(px(20f), py(58f)); lineTo(px(-20f), py(58f)); close() }
            fillOutC(saddle, if (dragon) Color(0xFF212121) else Color(0xFF1565C0))
            drawLine(accent, Offset(px(-20f), py(60f)), Offset(px(20f), py(60f)), strokeWidth = 3f * k)
            // Kaki dekat
            beastLeg(-24f, 40f, gallop, if (dragon) 30f else 44f, near = true, rear = true)
            if (wyvern) Unit else if (dragon) beastLeg(32f, 38f, -gallop, 28f, near = true, rear = false) else talonLeg(34f, 44f, -gallop, near = true)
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
