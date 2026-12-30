package com.aincrad.launcher.ui.world.field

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
import com.aincrad.launcher.ui.components.Gfx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Seni Floor 2 (Kiskenda) + peningkatan grafis semua field:
 * tekstur & palet tanah per bioma, dekorasi baru (bukit meja, kaktus, pohon mati, alang-alang,
 * kristal, jerami, ilalang), landmark tiap area, cakrawala mesa, partikel suasana,
 * kabut rawa, bayangan arah matahari, dan color grading atmosfer per area.
 */

private val Ink2 = Color(0xFF2A1E18)

// ---------------------------------------------------------------------------
// Tanah
// ---------------------------------------------------------------------------

internal fun groundTexture(b: FieldEngine.Biome): Brush = when (b) {
    FieldEngine.Biome.MEADOW -> GroundTextures.meadow
    FieldEngine.Biome.FOREST -> GroundTextures.forest
    FieldEngine.Biome.HIGHLAND -> GroundTextures.highland
    FieldEngine.Biome.SNOW -> GroundTextures.snow
    FieldEngine.Biome.SHORE -> GroundTextures.shore
    FieldEngine.Biome.STEPPE -> GroundTextures.steppe
    FieldEngine.Biome.MESA -> GroundTextures.mesa
    FieldEngine.Biome.MARSH -> GroundTextures.marsh
}

/** Warna lapisan noise tanah: 4 petak besar, helai gelap, helai terang, bintik. */
internal class GroundTint(val patches: List<Color>, val dark: Color, val light: Color, val speck: Color)

internal fun groundTint(r: FieldRegion): GroundTint = groundTintF3(r) ?: when {
    r.base == FieldEngine.Biome.STEPPE -> GroundTint(listOf(Color(0x30FFE9A8), Color(0x26806A20), Color(0x1FD8C070), Color(0x1A5E5420)), Color(0x557A6524), Color(0x55F5E3A0), Color(0x33795548))
    r.base == FieldEngine.Biome.MESA -> GroundTint(listOf(Color(0x30FFC79A), Color(0x267A3418), Color(0x1FE89060), Color(0x1A5A2410)), Color(0x55803C1E), Color(0x55FFD0A8), Color(0x33402010))
    r.base == FieldEngine.Biome.MARSH -> GroundTint(listOf(Color(0x2A9CCC9A), Color(0x30202E18), Color(0x1F5E8A5A), Color(0x22142010)), Color(0x55233A18), Color(0x5590B080), Color(0x33303A20))
    r.floor >= 2 -> GroundTint(listOf(Color(0x30C8B8FF), Color(0x26403858), Color(0x1F9C90C8), Color(0x1A302848)), Color(0x55504870), Color(0x55E0D8FF), Color(0x33403050))
    else -> GroundTint(listOf(Color(0x30E6EE9C), Color(0x26386B1E), Color(0x1F9CCC65), Color(0x1A2E5E1E)), Color(0x5530601A), Color(0x55C5E1A5), Color(0x33795548))
}

/** Bayangan kontak + bayangan jatuh ke kanan-bawah (matahari di kiri atas). */
internal fun DrawScope.castShadow(x: Float, y: Float, w: Float, h: Float, a: Float = 0.24f) {
    if (Gfx.quality >= 1) {
        val p = Path().apply {
            moveTo(x - w * 0.35f, y)
            cubicTo(x - w * 0.2f, y - h * 0.5f, x + w * 0.7f, y - h * 0.2f, x + w * 0.95f, y + h * 0.25f)
            cubicTo(x + w * 0.7f, y + h * 0.7f, x - w * 0.1f, y + h * 0.5f, x - w * 0.35f, y)
            close()
        }
        drawPath(p, Color.Black.copy(alpha = a * 0.5f))
    }
    drawOval(Color.Black.copy(alpha = a), topLeft = Offset(x - w * 0.5f, y - h * 0.4f), size = Size(w, h * 0.8f))
}

/**
 * Fitur tanah landmark Floor 2 & tangga lintas lantai (di bawah objek):
 * dasar sungai kering, ladang, titian kayu, kilau kristal, anak tangga Aincrad.
 */
internal fun DrawScope.drawGroundFeatures(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    val r = engine.region
    val t = engine.time
    val hub = r.hub
    fun vis(x: Float, y: Float, rad: Float) = x + rad > left && x - rad < right && y + rad > top && y - rad < bottom
    // Tangga Aincrad di gerbang lintas lantai
    engine.gates.filter { it.target.floor != r.floor }.forEach { g ->
        if (!vis(g.x, g.y, 900f)) return@forEach
        val up = g.target.floor > r.floor
        for (i in 0 until 9) {
            val k = i / 9f
            val w = 420f - i * 26f
            val y = g.y + g.ny * (180f + i * 46f) + (if (g.ny == 0f) 0f else 0f)
            val x = g.x + g.nx * (180f + i * 46f)
            val c = lerp(Color(0xFFE8E0D0), if (up) Color(0xFFFFF8E1) else Color(0xFF8D8478), k)
            drawRect(c.copy(alpha = 1f - k * 0.6f), topLeft = Offset(x - w / 2f, y - 18f), size = Size(w, 30f))
            drawRect(Color(0x33000000), topLeft = Offset(x - w / 2f, y + 8f), size = Size(w, 6f))
        }
        val glow = 0.5f + sin(t * 1.6f) * 0.2f
        drawCircle(Brush.radialGradient(listOf(Color(0xFFB388FF).copy(alpha = glow * 0.5f), Color.Transparent), center = Offset(g.x + g.nx * 380f, g.y + g.ny * 380f), radius = 420f),
            radius = 420f, center = Offset(g.x + g.nx * 380f, g.y + g.ny * 380f))
    }
    when (r.landmark) {
        Landmark.CANYON -> {
            // Dasar sungai kering melintang lewat alun-alun
            val path = Path().apply {
                moveTo(-200f, hub.y - 2400f)
                cubicTo(hub.x * 0.4f, hub.y - 1600f, hub.x - 900f, hub.y - 300f, hub.x, hub.y + 40f)
                cubicTo(hub.x + 900f, hub.y + 400f, r.w * 0.8f, hub.y + 1800f, r.w + 200f, hub.y + 2600f)
            }
            drawPath(path, Color(0x55301A10), style = Stroke(380f, cap = StrokeCap.Round))
            drawPath(path, Color(0xFF8A4A2A), style = Stroke(320f, cap = StrokeCap.Round))
            drawPath(path, GroundTextures.mesa, style = Stroke(260f, cap = StrokeCap.Round), alpha = 0.55f)
            drawPath(path, Color(0x33FFE0B0), style = Stroke(60f, cap = StrokeCap.Round))
        }
        Landmark.VALLEY -> {
            // Petak ladang gandum & sayur di sekitar desa
            for (i in 0 until 8) {
                val fx = hub.x - 1500f + (i % 4) * 760f
                val fy = hub.y + 420f + (i / 4) * 560f
                if (!vis(fx + 320f, fy + 220f, 500f)) continue
                val wheat = (i + (i / 4)) % 2 == 0
                drawRect(if (wheat) Color(0xFFD9B95A) else Color(0xFF6E8B3A), topLeft = Offset(fx, fy), size = Size(640f, 440f))
                var ry = fy + 20f
                while (ry < fy + 440f) {
                    drawLine(if (wheat) Color(0xFFB8963A) else Color(0xFF4E6B2A), Offset(fx + 10f, ry), Offset(fx + 630f, ry), strokeWidth = 8f)
                    if (wheat && Gfx.quality >= 1) {
                        var rx = fx + 20f
                        while (rx < fx + 630f) {
                            val sw = sin(t * 2f + rx * 0.01f + ry * 0.02f) * 4f
                            drawLine(Color(0xFFF0D88A), Offset(rx, ry), Offset(rx + sw, ry - 22f), strokeWidth = 3f)
                            rx += 34f
                        }
                    }
                    ry += 40f
                }
                drawRect(Color(0xFF6D4C41), topLeft = Offset(fx, fy), size = Size(640f, 440f), style = Stroke(6f))
            }
        }
        Landmark.MARSH -> {
            // Titian kayu dari alun-alun ke kolam kabut
            val pond = engine.pond
            val end = pond?.first ?: Offset(hub.x, hub.y - 1600f)
            val dx = end.x - hub.x; val dy = end.y - hub.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len; val uy = dy / len
            var d = 0f
            while (d < len - (pond?.second?.y ?: 0f) * 0.4f) {
                val x = hub.x + ux * d; val y = hub.y + uy * d
                if (vis(x, y, 200f)) {
                    rotate(Math.toDegrees(kotlin.math.atan2(uy, ux).toDouble()).toFloat() + 90f, pivot = Offset(x, y)) {
                        drawRect(Color(0xFF6D5436), topLeft = Offset(x - 90f, y - 14f), size = Size(180f, 26f))
                        drawRect(Color(0x33000000), topLeft = Offset(x - 90f, y + 8f), size = Size(180f, 5f))
                        drawLine(Color(0x553E2A18), Offset(x - 90f, y), Offset(x + 90f, y), strokeWidth = 2f)
                    }
                }
                d += 34f
            }
        }
        Landmark.GORGE -> {
            val g = 0.5f + sin(t * 1.2f) * 0.2f
            listOf(Offset(0f, 0f), Offset(-1400f, 600f), Offset(1500f, -500f), Offset(900f, 1300f)).forEach { o ->
                val p = hub + o
                if (vis(p.x, p.y, 700f)) drawOval(Brush.radialGradient(listOf(Color(0xFF9C7BFF).copy(alpha = g * 0.45f), Color.Transparent), center = p, radius = 650f),
                    topLeft = Offset(p.x - 650f, p.y - 360f), size = Size(1300f, 720f))
            }
        }
        Landmark.PASTURE -> {
            // Tanah becek kandang di dekat lumbung
            val p = Offset(hub.x - 300f, hub.y + 40f)
            if (vis(p.x, p.y, 600f)) {
                drawOval(Color(0x664E3A22), topLeft = Offset(p.x - 520f, p.y - 220f), size = Size(1040f, 440f))
                drawOval(GroundTextures.marsh, topLeft = Offset(p.x - 460f, p.y - 190f), size = Size(920f, 380f), alpha = 0.35f)
            }
        }
        Landmark.MOBA -> drawMobaGround(engine, left, top, right, bottom)
        else -> drawGroundFeaturesF3(engine, left, top, right, bottom)
    }
}

/**
 * Aula boss lantai Floor 2 (ruang utara Labirin Taurus): karpet merah ke takhta,
 * lingkaran rune berdenyut di bawah Asterion, retakan bara, anglo api & panji di dinding.
 */
internal fun DrawScope.drawFinalBossHall(engine: FieldEngine) {
    val room = Dungeon.bossRoom
    val c = Dungeon.bossAt
    val t = engine.time
    val boss = engine.monsters.firstOrNull { it.isFinal }
    val phase = boss?.takeIf { it.alive }?.phase ?: 1
    val heat = when (phase) { 1 -> Color(0xFFFFB300); 2 -> Color(0xFFFF6D00); else -> Color(0xFFFF1744) }
    // Lantai gelap + karpet merah dari selatan ke takhta
    drawRect(Color(0x55200806), topLeft = room.topLeft, size = room.size)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF8E1B1B), Color(0xFF5A0E0E)), startY = room.top, endY = room.bottom), topLeft = Offset(c.x - 230f, room.top + 120f), size = Size(460f, room.height - 120f))
    drawRect(Color(0xFFFFC107), topLeft = Offset(c.x - 230f, room.top + 120f), size = Size(460f, room.height - 120f), style = Stroke(10f))
    // Lingkaran rune besar
    val g = 0.55f + sin(t * 1.8f) * 0.25f
    drawOval(Brush.radialGradient(listOf(heat.copy(alpha = 0.45f * g), Color.Transparent), center = c, radius = 900f), topLeft = Offset(c.x - 900f, c.y - 420f), size = Size(1800f, 840f))
    listOf(820f, 640f, 460f).forEachIndexed { i, r ->
        drawOval(heat.copy(alpha = 0.65f - i * 0.15f), topLeft = Offset(c.x - r, c.y - r * 0.45f), size = Size(r * 2f, r * 0.9f), style = Stroke(8f - i * 2f))
    }
    rotate(t * 12f, pivot = c) {
        for (i in 0 until 12) {
            val a = i / 12f * 6.283f
            val p = Offset(c.x + cos(a) * 730f, c.y + sin(a) * 330f)
            drawRect(heat.copy(alpha = 0.8f), topLeft = Offset(p.x - 14f, p.y - 14f), size = Size(28f, 28f))
        }
    }
    // Retakan bara memancar dari pusat
    for (i in 0 until 14) {
        val a = i * 0.45f + 0.2f
        val len = 520f + (i % 4) * 140f
        val mid = Offset(c.x + cos(a) * len * 0.5f + sin(i * 3f) * 40f, c.y + sin(a) * len * 0.22f)
        val end = Offset(c.x + cos(a) * len, c.y + sin(a) * len * 0.45f)
        drawLine(Color(0xFF2A0A06), c, mid, strokeWidth = 14f, cap = StrokeCap.Round)
        drawLine(Color(0xFF2A0A06), mid, end, strokeWidth = 10f, cap = StrokeCap.Round)
        drawLine(heat.copy(alpha = g), c, mid, strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(heat.copy(alpha = g * 0.8f), mid, end, strokeWidth = 3f, cap = StrokeCap.Round)
    }
    // Takhta batu di dinding utara
    val th = Offset(c.x, room.top + 150f)
    drawRect(Color(0xFF3E1610), topLeft = Offset(th.x - 260f, th.y - 260f), size = Size(520f, 280f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7A2E22), Color(0xFF4A1A12)), startY = th.y - 240f, endY = th.y), topLeft = Offset(th.x - 200f, th.y - 240f), size = Size(400f, 240f))
    listOf(-1f, 1f).forEach { s ->
        val horn = Path().apply {
            moveTo(th.x + s * 180f, th.y - 240f)
            cubicTo(th.x + s * 300f, th.y - 300f, th.x + s * 340f, th.y - 420f, th.x + s * 260f, th.y - 520f)
            cubicTo(th.x + s * 270f, th.y - 410f, th.x + s * 220f, th.y - 320f, th.x + s * 130f, th.y - 240f)
            close()
        }
        drawPath(horn, Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFFBCAAA4)), start = Offset(th.x + s * 180f, th.y - 240f), end = Offset(th.x + s * 260f, th.y - 520f)))
        drawPath(horn, Ink2, style = Stroke(3f))
    }
    drawCircle(heat.copy(alpha = g), radius = 26f, center = Offset(th.x, th.y - 180f))
    // Anglo api & panji di sepanjang dinding
    var x = room.left + 380f
    var i = 0
    while (x < room.right - 300f) {
        if (kotlin.math.abs(x - c.x) > 420f) {
            listOf(room.top + 70f, room.bottom - 30f).forEach { by ->
                val f = 0.8f + sin(t * 8f + x * 0.01f + by) * 0.2f
                drawRect(Color(0xFF3E2723), topLeft = Offset(x - 26f, by - 70f), size = Size(52f, 70f))
                drawOval(Brush.radialGradient(listOf(Color(0xCCFFB74D), Color.Transparent), center = Offset(x, by - 110f), radius = 120f * f), topLeft = Offset(x - 120f * f, by - 230f * f), size = Size(240f * f, 240f * f))
                drawPath(Path().apply { moveTo(x - 22f, by - 70f); quadraticTo(x, by - 70f - 90f * f, x + 22f, by - 70f); close() }, Color(0xFFFF7043))
            }
            if (i % 2 == 0) {
                drawRect(Color(0xFF8E1B1B), topLeft = Offset(x + 140f, room.top + 10f), size = Size(70f, 150f))
                drawPath(Path().apply { moveTo(x + 140f, room.top + 160f); lineTo(x + 175f, room.top + 190f); lineTo(x + 210f, room.top + 160f); close() }, Color(0xFF8E1B1B))
                drawCircle(Color(0xFFFFC107), radius = 14f, center = Offset(x + 175f, room.top + 70f))
            }
        }
        x += 620f
        i++
    }
}

// ---------------------------------------------------------------------------
// Dekorasi baru
// ---------------------------------------------------------------------------

internal fun DrawScope.drawDecorF2(d: Decor, time: Float) {
    val k = d.size
    val x = d.x
    val y = d.y
    when (d.type) {
        DecorType.BUTTE -> drawButte(x, y, k * 1.6f, d.variant)
        DecorType.DEAD_TREE -> {
            castShadow(x, y, 90f * k, 26f * k, 0.22f)
            val bark = if (d.variant % 2 == 0) Color(0xFF6E6258) else Color(0xFF5A4A3E)
            val trunk = Path().apply {
                moveTo(x - 16f * k, y + 2f); quadraticTo(x - 6f * k, y - 40f * k, x - 10f * k, y - 110f * k)
                lineTo(x + 6f * k, y - 112f * k); quadraticTo(x + 4f * k, y - 40f * k, x + 16f * k, y + 2f); close()
            }
            drawPath(trunk, Brush.horizontalGradient(listOf(lerp(bark, Color.White, 0.25f), bark, lerp(bark, Color.Black, 0.4f)), startX = x - 16f * k, endX = x + 16f * k))
            val sway = sin(time * 0.6f + x * 0.01f) * 2f
            listOf(Triple(-1f, 70f, 46f), Triple(1f, 88f, 54f), Triple(-1f, 104f, 30f), Triple(1f, 60f, 34f)).forEach { (s, h, l) ->
                val b0 = Offset(x, y - h * k)
                val b1 = Offset(x + s * l * k + sway, y - (h + l * 0.6f) * k)
                drawLine(bark, b0, b1, strokeWidth = 7f * k, cap = StrokeCap.Round)
                drawLine(bark, b1, Offset(b1.x + s * 14f * k, b1.y - 16f * k), strokeWidth = 3.5f * k, cap = StrokeCap.Round)
                drawLine(bark, b1, Offset(b1.x - s * 4f * k, b1.y - 20f * k), strokeWidth = 3f * k, cap = StrokeCap.Round)
                if (d.variant % 2 == 1) drawLine(Color(0xAA7A9A5A), b1, Offset(b1.x + sway * 2f, b1.y + 34f * k), strokeWidth = 4f * k, cap = StrokeCap.Round) // lumut gantung
            }
        }
        DecorType.REED -> {
            for (i in 0 until 5) {
                val bx = x + (i - 2) * 7f * k
                val sw = sin(time * 1.6f + x * 0.02f + i) * 4f * k
                val h = (38f + (i * 7) % 16) * k
                drawLine(Color(0xFF5E7A3A), Offset(bx, y), Offset(bx + sw, y - h), strokeWidth = 2.5f, cap = StrokeCap.Round)
                if (i % 2 == 0) drawOval(Color(0xFF6D4C2E), topLeft = Offset(bx + sw - 3.5f, y - h - 10f * k), size = Size(7f, 14f * k))
            }
        }
        DecorType.CRYSTAL -> {
            val g = 0.65f + sin(time * 2f + x * 0.01f) * 0.25f
            val col = if (d.variant % 2 == 0) Color(0xFFB388FF) else Color(0xFF80DEEA)
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.45f * g), Color.Transparent), center = Offset(x, y - 40f * k), radius = 110f * k), radius = 110f * k, center = Offset(x, y - 40f * k))
            castShadow(x, y, 70f * k, 20f * k, 0.2f)
            listOf(Triple(-22f, 60f, -0.25f), Triple(0f, 96f, 0f), Triple(20f, 70f, 0.22f), Triple(36f, 40f, 0.4f), Triple(-38f, 36f, -0.45f)).forEach { (dx, h, lean) ->
                val bx = x + dx * k; val tip = Offset(bx + lean * h * k, y - h * k)
                val p = Path().apply { moveTo(bx - 10f * k, y); lineTo(tip.x - 2f, tip.y + 14f * k); lineTo(tip.x, tip.y); lineTo(tip.x + 2f, tip.y + 14f * k); lineTo(bx + 10f * k, y); close() }
                drawPath(p, Brush.linearGradient(listOf(Color.White, col, lerp(col, Color.Black, 0.35f)), start = tip, end = Offset(bx + 10f * k, y)))
                drawLine(Color.White.copy(alpha = 0.7f), Offset(bx - 3f * k, y - 4f), Offset(tip.x - 1f, tip.y + 10f * k), strokeWidth = 2f)
                drawPath(p, lerp(col, Color.Black, 0.55f), style = Stroke(1.6f))
            }
        }
        DecorType.HAYBALE -> {
            castShadow(x, y, 90f * k, 24f * k, 0.24f)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF2D27A), Color(0xFFC9A24A)), startY = y - 60f * k, endY = y), topLeft = Offset(x - 44f * k, y - 60f * k), size = Size(88f * k, 60f * k),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f * k))
            drawOval(Color(0xFFE8C86A), topLeft = Offset(x + 18f * k, y - 58f * k), size = Size(30f * k, 56f * k))
            for (i in 0 until 3) drawOval(Color(0x66A07A2A), topLeft = Offset(x + 22f * k + i * 4f * k, y - 52f * k + i * 6f * k), size = Size((22f - i * 6f) * k, (44f - i * 12f) * k), style = Stroke(2f))
            drawLine(Color(0xFF8D6E3A), Offset(x - 10f * k, y - 60f * k), Offset(x - 10f * k, y), strokeWidth = 3f)
            for (i in 0 until 6) drawLine(Color(0x88FFF3C4), Offset(x - 34f * k + i * 9f * k, y - 52f * k), Offset(x - 30f * k + i * 9f * k, y - 40f * k), strokeWidth = 1.5f)
        }
        DecorType.CACTUS -> {
            castShadow(x, y, 50f * k, 16f * k, 0.22f)
            val green = Brush.horizontalGradient(listOf(Color(0xFF8BC34A), Color(0xFF4E8A2E), Color(0xFF2E5A1E)), startX = x - 14f * k, endX = x + 14f * k)
            drawRoundRect(green, topLeft = Offset(x - 13f * k, y - 96f * k), size = Size(26f * k, 96f * k), cornerRadius = androidx.compose.ui.geometry.CornerRadius(13f * k))
            listOf(-1f, 1f).forEachIndexed { i, s ->
                if (d.variant == 3 && i == 1) return@forEachIndexed
                val ay = y - (44f + i * 18f) * k
                drawRoundRect(green, topLeft = Offset(x + (if (s < 0) -38f else 13f) * k, ay - 8f * k), size = Size(25f * k, 16f * k), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f * k))
                drawRoundRect(green, topLeft = Offset(x + (if (s < 0) -38f else 22f) * k, ay - 40f * k), size = Size(16f * k, 40f * k), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f * k))
            }
            for (i in -1..1) drawLine(Color(0x552E5A1E), Offset(x + i * 6f * k, y - 90f * k), Offset(x + i * 6f * k, y - 4f), strokeWidth = 1.6f)
            if (d.variant == 0) drawCircle(Color(0xFFFF80AB), radius = 6f * k, center = Offset(x, y - 98f * k))
        }
        DecorType.TALLGRASS -> {
            val wind = sin(time * 1.3f + x * 0.004f + y * 0.002f)
            for (i in 0 until 6) {
                val bx = x + (i - 2.5f) * 6f * k
                val h = (26f + (i * 5) % 14) * k
                val sw = (wind * 7f + sin(time * 3f + i) * 1.5f) * k
                drawLine(if (i % 2 == 0) Color(0xFFC9AE5C) else Color(0xFFA88E3E), Offset(bx, y), Offset(bx + sw, y - h), strokeWidth = 2.6f, cap = StrokeCap.Round)
                if (i % 3 == 0) drawOval(Color(0xFFE8D48E), topLeft = Offset(bx + sw - 2.5f, y - h - 8f * k), size = Size(5f, 10f * k))
            }
        }
        else -> drawDecorF3(d, time)
    }
}

/** Bukit meja (butte) berlapis strata batu merah dengan puncak datar berumput. */
private fun DrawScope.drawButte(x: Float, y: Float, k: Float, variant: Int) {
    val w = 150f * k
    val h = (150f + (variant % 3) * 40f) * k
    castShadow(x + 30f * k, y, w * 2.3f, 70f * k, 0.28f)
    val topW = w * 0.78f
    val body = Path().apply {
        moveTo(x - w, y)
        lineTo(x - w * 0.92f, y - h * 0.35f); lineTo(x - topW * 1.02f, y - h * 0.62f); lineTo(x - topW, y - h)
        lineTo(x + topW, y - h); lineTo(x + topW * 1.05f, y - h * 0.58f); lineTo(x + w * 0.9f, y - h * 0.3f); lineTo(x + w, y)
        close()
    }
    drawPath(body, Brush.horizontalGradient(listOf(Color(0xFFE8A070), Color(0xFFC0602E), Color(0xFF7A3418)), startX = x - w, endX = x + w))
    // Strata
    val bands = listOf(0.18f, 0.32f, 0.47f, 0.63f, 0.8f)
    bands.forEachIndexed { i, f ->
        val yy = y - h * f
        val half = w - (w - topW) * f
        drawRect(if (i % 2 == 0) Color(0x33FFF0D0) else Color(0x22501A08), topLeft = Offset(x - half, yy - 7f * k), size = Size(half * 2f, 12f * k))
    }
    // Sisi gelap kanan
    drawPath(Path().apply { moveTo(x + topW * 0.35f, y - h); lineTo(x + topW, y - h); lineTo(x + topW * 1.05f, y - h * 0.58f); lineTo(x + w * 0.9f, y - h * 0.3f); lineTo(x + w, y); lineTo(x + w * 0.45f, y); close() },
        Color(0x33000000))
    // Retakan vertikal
    for (i in 0 until 4) {
        val cx = x - w * 0.6f + i * w * 0.4f
        drawLine(Color(0x44501A08), Offset(cx, y - h * 0.9f), Offset(cx + 6f * k, y - h * 0.2f), strokeWidth = 2.5f)
    }
    // Puncak datar + rumput
    drawOval(Color(0xFFF0B888), topLeft = Offset(x - topW, y - h - 16f * k), size = Size(topW * 2f, 32f * k))
    drawOval(Color(0xFF9AA04A), topLeft = Offset(x - topW * 0.7f, y - h - 14f * k), size = Size(topW * 1.1f, 20f * k))
    drawPath(body, Ink2.copy(alpha = 0.45f), style = Stroke(2.5f))
}

// ---------------------------------------------------------------------------
// Landmark Floor 2 (objek tegak, diurut kedalaman)
// ---------------------------------------------------------------------------

internal fun landmarkPropsF2(engine: FieldEngine, near: (Float, Float, Float) -> Boolean, out: MutableList<Prop>) {
    val r = engine.region
    val t = engine.time
    val hub = r.hub
    when (r.landmark) {
        Landmark.PASTURE -> {
            val barn = Offset(hub.x - 420f, hub.y - 160f)
            if (near(barn.x, barn.y, 500f)) out += Prop(barn.y) { drawBarn(barn) }
            val trough = Offset(hub.x - 120f, hub.y + 120f)
            if (near(trough.x, trough.y, 200f)) out += Prop(trough.y) { drawTrough(trough, t) }
            listOf(Offset(-700f, 80f), Offset(-560f, 200f), Offset(300f, -260f)).forEach { o ->
                val p = hub + o
                if (near(p.x, p.y, 120f)) out += Prop(p.y) { drawDecorF2(Decor(DecorType.HAYBALE, p.x, p.y, 1.1f, 0), t) }
            }
            // Pagar kayu di belakang alun-alun
            for (i in 0 until 10) {
                val p = Offset(hub.x - 900f + i * 200f, hub.y - 420f)
                if (near(p.x, p.y, 200f)) out += Prop(p.y) { drawFence(p) }
            }
        }
        Landmark.MESA -> {
            listOf(Triple(Offset(700f, -700f), 2.6f, 0), Triple(Offset(-1100f, -900f), 1.8f, 1), Triple(Offset(1300f, 300f), 1.5f, 2)).forEach { (o, k, v) ->
                val p = hub + o
                if (near(p.x, p.y, 500f * k)) out += Prop(p.y) { drawButte(p.x, p.y, k * 1.6f, v) }
            }
            if (near(hub.x, hub.y, 400f)) out += Prop(hub.y) { drawStoneCircle(hub, t) }
        }
        Landmark.CANYON -> {
            listOf(Offset(-700f, -420f) to 1.2f, Offset(900f, 380f) to 1f).forEach { (o, k) ->
                val p = hub + o
                if (near(p.x, p.y, 500f)) out += Prop(p.y) { drawArch(p, k) }
            }
            if (near(hub.x, hub.y, 400f)) out += Prop(hub.y + 60f) { drawRopeBridge(hub, t) }
        }
        Landmark.MARSH -> {
            val shrine = Offset(hub.x + 260f, hub.y - 120f)
            if (near(shrine.x, shrine.y, 400f)) out += Prop(shrine.y) { drawShrine(shrine, t) }
            listOf(Offset(-200f, 160f), Offset(360f, 200f), Offset(-380f, -220f)).forEach { o ->
                val p = hub + o
                if (near(p.x, p.y, 120f)) out += Prop(p.y) { drawLantern(p, t) }
            }
        }
        Landmark.VALLEY -> {
            listOf(Offset(-260f, -260f), Offset(1500f, -120f)).forEach { o ->
                val p = hub + o
                if (near(p.x, p.y, 500f)) out += Prop(p.y) { drawWindmillF2(p, t) }
            }
            val ruin = Offset(r.zones[1].fx * r.w, r.zones[1].fy * r.h)
            listOf(Offset(-380f, -200f), Offset(260f, -260f), Offset(-120f, 260f), Offset(420f, 220f)).forEachIndexed { i, o ->
                val p = ruin + o
                if (near(p.x, p.y, 300f)) out += Prop(p.y) { drawRuinedHouse(p, i) }
            }
        }
        Landmark.GORGE -> {
            if (near(hub.x, hub.y, 600f)) out += Prop(hub.y) { drawCrystalSpire(hub, t) }
            val fort = Offset(r.zones[1].fx * r.w, r.zones[1].fy * r.h - 380f)
            if (near(fort.x, fort.y, 600f)) out += Prop(fort.y) { drawHornFort(fort, t) }
        }
        else -> landmarkPropsF3(engine, near, out)
    }
}

private fun DrawScope.drawBarn(p: Offset) {
    castShadow(p.x + 40f, p.y, 460f, 90f, 0.3f)
    val w = 360f; val h = 200f
    drawRect(Brush.verticalGradient(listOf(Color(0xFFC0392B), Color(0xFF7B1E14)), startY = p.y - h, endY = p.y), topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h))
    for (i in 1 until 9) drawLine(Color(0x33000000), Offset(p.x - w / 2f + i * w / 9f, p.y - h), Offset(p.x - w / 2f + i * w / 9f, p.y), strokeWidth = 2f)
    val roof = Path().apply { moveTo(p.x - w / 2f - 24f, p.y - h); lineTo(p.x - w * 0.3f, p.y - h - 90f); lineTo(p.x, p.y - h - 140f); lineTo(p.x + w * 0.3f, p.y - h - 90f); lineTo(p.x + w / 2f + 24f, p.y - h); close() }
    drawPath(roof, Brush.verticalGradient(listOf(Color(0xFF5D4037), Color(0xFF3E2723)), startY = p.y - h - 140f, endY = p.y - h))
    drawPath(roof, Ink2, style = Stroke(3f))
    // Pintu silang putih
    drawRect(Color(0xFF8E2A1E), topLeft = Offset(p.x - 70f, p.y - 130f), size = Size(140f, 130f))
    drawRect(Color(0xFFF5F0E1), topLeft = Offset(p.x - 70f, p.y - 130f), size = Size(140f, 130f), style = Stroke(8f))
    drawLine(Color(0xFFF5F0E1), Offset(p.x - 70f, p.y - 130f), Offset(p.x + 70f, p.y), strokeWidth = 7f)
    drawLine(Color(0xFFF5F0E1), Offset(p.x + 70f, p.y - 130f), Offset(p.x - 70f, p.y), strokeWidth = 7f)
    drawRect(Color(0xFFF5F0E1), topLeft = Offset(p.x - 30f, p.y - h - 80f), size = Size(60f, 46f))
    drawRect(Color(0xFF3E2723), topLeft = Offset(p.x - 22f, p.y - h - 72f), size = Size(44f, 30f))
}

private fun DrawScope.drawTrough(p: Offset, t: Float) {
    castShadow(p.x, p.y, 160f, 30f, 0.25f)
    drawRect(Color(0xFF6D4C41), topLeft = Offset(p.x - 80f, p.y - 40f), size = Size(160f, 40f))
    drawRect(Color(0xFF4FC3F7), topLeft = Offset(p.x - 72f, p.y - 38f), size = Size(144f, 12f))
    drawLine(Color.White.copy(alpha = 0.5f + sin(t * 3f) * 0.3f), Offset(p.x - 40f, p.y - 34f), Offset(p.x, p.y - 34f), strokeWidth = 2f)
    drawRect(Ink2, topLeft = Offset(p.x - 80f, p.y - 40f), size = Size(160f, 40f), style = Stroke(2.5f))
}

private fun DrawScope.drawFence(p: Offset) {
    drawRect(Color(0xFF8D6E4A), topLeft = Offset(p.x - 6f, p.y - 70f), size = Size(12f, 72f))
    drawLine(Color(0xFFA1887F), Offset(p.x - 100f, p.y - 54f), Offset(p.x + 100f, p.y - 54f), strokeWidth = 8f)
    drawLine(Color(0xFFA1887F), Offset(p.x - 100f, p.y - 26f), Offset(p.x + 100f, p.y - 26f), strokeWidth = 8f)
    drawLine(Color(0x33000000), Offset(p.x - 100f, p.y - 20f), Offset(p.x + 100f, p.y - 20f), strokeWidth = 3f)
}

private fun DrawScope.drawStoneCircle(c: Offset, t: Float) {
    val g = 0.5f + sin(t * 1.5f) * 0.25f
    drawOval(Brush.radialGradient(listOf(Color(0xFFFFB74D).copy(alpha = g * 0.5f), Color.Transparent), center = c, radius = 300f), topLeft = Offset(c.x - 300f, c.y - 160f), size = Size(600f, 320f))
    for (i in 0 until 8) {
        val a = i / 8f * 6.283f
        val p = Offset(c.x + cos(a) * 220f, c.y + sin(a) * 110f)
        val h = if (i % 2 == 0) 110f else 70f
        castShadow(p.x, p.y, 50f, 16f, 0.25f)
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFD7B59A), Color(0xFF8D6248)), startX = p.x - 16f, endX = p.x + 16f), topLeft = Offset(p.x - 16f, p.y - h), size = Size(32f, h))
        drawRect(Color(0xFFFFB74D).copy(alpha = g), topLeft = Offset(p.x - 6f, p.y - h + 20f), size = Size(12f, 14f))
    }
}

private fun DrawScope.drawArch(p: Offset, k: Float) {
    castShadow(p.x + 60f * k, p.y, 520f * k, 80f * k, 0.28f)
    val w = 230f * k; val h = 300f * k
    val outer = Path().apply {
        moveTo(p.x - w, p.y); lineTo(p.x - w * 0.9f, p.y - h * 0.7f)
        cubicTo(p.x - w * 0.8f, p.y - h * 1.15f, p.x + w * 0.8f, p.y - h * 1.15f, p.x + w * 0.9f, p.y - h * 0.7f)
        lineTo(p.x + w, p.y); lineTo(p.x + w * 0.55f, p.y); lineTo(p.x + w * 0.55f, p.y - h * 0.55f)
        cubicTo(p.x + w * 0.45f, p.y - h * 0.82f, p.x - w * 0.45f, p.y - h * 0.82f, p.x - w * 0.55f, p.y - h * 0.55f)
        lineTo(p.x - w * 0.55f, p.y); close()
    }
    drawPath(outer, Brush.horizontalGradient(listOf(Color(0xFFE8A070), Color(0xFFB4532A), Color(0xFF6E2A12)), startX = p.x - w, endX = p.x + w))
    for (i in 1..4) drawLine(Color(0x33FFF0D0), Offset(p.x - w * 0.95f, p.y - h * i * 0.17f), Offset(p.x - w * 0.6f, p.y - h * i * 0.17f), strokeWidth = 8f * k)
    drawPath(outer, Ink2.copy(alpha = 0.5f), style = Stroke(3f))
}

private fun DrawScope.drawRopeBridge(c: Offset, t: Float) {
    val sway = sin(t * 1.2f) * 6f
    val a = Offset(c.x - 260f, c.y - 40f)
    val b = Offset(c.x + 260f, c.y + 120f)
    for (i in 0..12) {
        val f = i / 12f
        val p = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f + sin(f * 3.14f) * 30f + sway * sin(f * 3.14f))
        drawRect(Color(0xFF8D6E4A), topLeft = Offset(p.x - 18f, p.y - 70f), size = Size(36f, 140f))
        drawRect(Color(0x33000000), topLeft = Offset(p.x - 18f, p.y + 66f), size = Size(36f, 6f))
    }
    listOf(-70f, 70f).forEach { dy ->
        val rope = Path().apply { moveTo(a.x, a.y + dy - 60f); quadraticTo((a.x + b.x) / 2f, (a.y + b.y) / 2f + dy + 10f + sway, b.x, b.y + dy - 60f) }
        drawPath(rope, Color(0xFFD7B98E), style = Stroke(5f))
    }
    listOf(a, b).forEach { p -> listOf(-70f, 70f).forEach { dy -> drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 8f, p.y + dy - 90f), size = Size(16f, 90f)) } }
}

private fun DrawScope.drawShrine(p: Offset, t: Float) {
    castShadow(p.x, p.y, 300f, 60f, 0.28f)
    listOf(-110f, 110f).forEach { dx ->
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF8A9A8A), Color(0xFF4A564A)), startX = p.x + dx - 16f, endX = p.x + dx + 16f), topLeft = Offset(p.x + dx - 16f, p.y - 230f), size = Size(32f, 230f))
        drawOval(Color(0xAA6E9B47), topLeft = Offset(p.x + dx - 22f, p.y - 40f), size = Size(44f, 26f))
    }
    drawRect(Color(0xFF5A6A5A), topLeft = Offset(p.x - 160f, p.y - 260f), size = Size(320f, 30f))
    drawRect(Color(0xFF4A564A), topLeft = Offset(p.x - 140f, p.y - 210f), size = Size(280f, 18f))
    val g = 0.55f + sin(t * 2f) * 0.25f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF80CBC4).copy(alpha = g), Color.Transparent), center = Offset(p.x, p.y - 120f), radius = 120f), radius = 120f, center = Offset(p.x, p.y - 120f))
    drawCircle(Color(0xFFE0F2F1).copy(alpha = g), radius = 14f, center = Offset(p.x, p.y - 120f))
}

private fun DrawScope.drawLantern(p: Offset, t: Float) {
    val f = 0.75f + sin(t * 5f + p.x) * 0.2f
    drawRect(Color(0xFF4E342E), topLeft = Offset(p.x - 4f, p.y - 110f), size = Size(8f, 110f))
    drawCircle(Brush.radialGradient(listOf(Color(0xCCFFE082), Color.Transparent), center = Offset(p.x, p.y - 120f), radius = 90f * f), radius = 90f * f, center = Offset(p.x, p.y - 120f))
    drawRect(Color(0xFFFFE082), topLeft = Offset(p.x - 12f, p.y - 134f), size = Size(24f, 26f))
    drawRect(Ink2, topLeft = Offset(p.x - 12f, p.y - 134f), size = Size(24f, 26f), style = Stroke(2f))
}

private fun DrawScope.drawWindmillF2(p: Offset, t: Float) {
    castShadow(p.x + 30f, p.y, 220f, 50f, 0.26f)
    val tower = Path().apply { moveTo(p.x - 70f, p.y); lineTo(p.x - 40f, p.y - 300f); lineTo(p.x + 40f, p.y - 300f); lineTo(p.x + 70f, p.y); close() }
    drawPath(tower, Brush.horizontalGradient(listOf(Color(0xFFF5E6C8), Color(0xFFC9B08A)), startX = p.x - 70f, endX = p.x + 70f))
    drawPath(Path().apply { moveTo(p.x - 54f, p.y - 300f); lineTo(p.x, p.y - 370f); lineTo(p.x + 54f, p.y - 300f); close() }, Color(0xFF8E3B2E))
    drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 20f, p.y - 70f), size = Size(40f, 70f))
    val hubP = Offset(p.x, p.y - 290f)
    rotate((t * 50f) % 360f, pivot = hubP) {
        for (i in 0 until 4) {
            rotate(i * 90f, pivot = hubP) {
                drawLine(Color(0xFF6D4C41), hubP, Offset(hubP.x, hubP.y - 190f), strokeWidth = 7f)
                drawRect(Color(0xFFF5F0E1), topLeft = Offset(hubP.x + 4f, hubP.y - 186f), size = Size(40f, 150f))
                drawRect(Color(0xFF8D6E63), topLeft = Offset(hubP.x + 4f, hubP.y - 186f), size = Size(40f, 150f), style = Stroke(2f))
            }
        }
    }
    drawCircle(Color(0xFF3E2723), radius = 12f, center = hubP)
}

private fun DrawScope.drawRuinedHouse(p: Offset, i: Int) {
    castShadow(p.x + 20f, p.y, 260f, 50f, 0.25f)
    val w = 200f; val h = 130f + (i % 2) * 30f
    val wall = Path().apply {
        moveTo(p.x - w / 2f, p.y); lineTo(p.x - w / 2f, p.y - h); lineTo(p.x - w * 0.15f, p.y - h - 10f); lineTo(p.x, p.y - h * 0.7f)
        lineTo(p.x + w * 0.2f, p.y - h * 0.85f); lineTo(p.x + w / 2f, p.y - h * 0.55f); lineTo(p.x + w / 2f, p.y); close()
    }
    drawPath(wall, Brush.verticalGradient(listOf(Color(0xFFD7C4A8), Color(0xFF9E8B70)), startY = p.y - h, endY = p.y))
    drawRect(Color(0xFF3E2E20), topLeft = Offset(p.x - 30f, p.y - 70f), size = Size(50f, 70f))
    drawRect(Color(0xFF3E2E20), topLeft = Offset(p.x + 50f, p.y - h * 0.5f), size = Size(30f, 30f))
    listOf(-60f, 10f, 70f).forEach { dx -> drawRect(Color(0xFF8E3B2E), topLeft = Offset(p.x + dx - 14f, p.y - 10f), size = Size(28f, 10f)) }
    drawPath(wall, Ink2.copy(alpha = 0.5f), style = Stroke(2.5f))
}

private fun DrawScope.drawCrystalSpire(c: Offset, t: Float) {
    val g = 0.6f + sin(t * 1.4f) * 0.3f
    drawCircle(Brush.radialGradient(listOf(Color(0xFFB388FF).copy(alpha = 0.6f * g), Color.Transparent), center = Offset(c.x, c.y - 200f), radius = 420f), radius = 420f, center = Offset(c.x, c.y - 200f))
    castShadow(c.x + 40f, c.y, 360f, 80f, 0.3f)
    listOf(Triple(0f, 420f, 0f), Triple(-110f, 260f, -0.25f), Triple(120f, 300f, 0.2f), Triple(-200f, 150f, -0.4f), Triple(210f, 170f, 0.42f)).forEach { (dx, h, lean) ->
        val bx = c.x + dx; val tip = Offset(bx + lean * h, c.y - h)
        val wB = 46f + h * 0.05f
        val p = Path().apply { moveTo(bx - wB, c.y); lineTo(tip.x - 6f, tip.y + 40f); lineTo(tip.x, tip.y); lineTo(tip.x + 6f, tip.y + 40f); lineTo(bx + wB, c.y); close() }
        drawPath(p, Brush.linearGradient(listOf(Color.White, Color(0xFFB388FF), Color(0xFF4A2E8C)), start = tip, end = Offset(bx + wB, c.y)))
        drawLine(Color.White.copy(alpha = 0.75f), Offset(bx - wB * 0.3f, c.y - 10f), Offset(tip.x - 2f, tip.y + 30f), strokeWidth = 3f)
        drawPath(p, Color(0xFF2E1A5C), style = Stroke(2.5f))
    }
    for (i in 0 until 10) {
        val k = ((t * 0.3f + i / 10f) % 1f)
        val a = i * 0.63f + t
        drawCircle(Color(0xFFE1D5FF).copy(alpha = 1f - k), radius = 4f, center = Offset(c.x + cos(a) * 160f, c.y - 40f - k * 380f))
    }
}

private fun DrawScope.drawHornFort(p: Offset, t: Float) {
    castShadow(p.x + 50f, p.y, 760f, 110f, 0.3f)
    val w = 560f; val h = 220f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF9E8E86), Color(0xFF5E5048)), startY = p.y - h, endY = p.y), topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h))
    var bx = p.x - w / 2f
    while (bx < p.x + w / 2f) { drawRect(Color(0xFF7A6A62), topLeft = Offset(bx, p.y - h - 30f), size = Size(40f, 30f)); bx += 70f }
    listOf(-1f, 1f).forEach { s ->
        val tx = p.x + s * w / 2f
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFA89890), Color(0xFF5A4C44)), startX = tx - 60f, endX = tx + 60f), topLeft = Offset(tx - 60f, p.y - h - 120f), size = Size(120f, h + 120f))
        // Tanduk raksasa di puncak menara
        val horn = Path().apply { moveTo(tx - s * 30f, p.y - h - 120f); cubicTo(tx + s * 40f, p.y - h - 160f, tx + s * 70f, p.y - h - 220f, tx + s * 40f, p.y - h - 280f); cubicTo(tx + s * 40f, p.y - h - 210f, tx, p.y - h - 170f, tx - s * 10f, p.y - h - 120f); close() }
        drawPath(horn, Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFF9E9E9E)), start = Offset(tx, p.y - h - 120f), end = Offset(tx + s * 40f, p.y - h - 280f)))
        drawPath(horn, Ink2, style = Stroke(2.5f))
    }
    drawRect(Color(0xFF2E2420), topLeft = Offset(p.x - 70f, p.y - 150f), size = Size(140f, 150f))
    val f = 0.8f + sin(t * 8f) * 0.2f
    listOf(-120f, 120f).forEach { dx -> drawCircle(Brush.radialGradient(listOf(Color(0xCCFF7043), Color.Transparent), center = Offset(p.x + dx, p.y - 170f), radius = 60f * f), radius = 60f * f, center = Offset(p.x + dx, p.y - 170f)) }
    drawRect(Color(0xFF8E1B1B), topLeft = Offset(p.x - 20f, p.y - h - 110f), size = Size(40f, 70f))
}

// ---------------------------------------------------------------------------
// Batas dunia Floor 2: cakrawala mesa senja + menara batu
// ---------------------------------------------------------------------------

internal fun DrawScope.drawBordersFloor2(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float, hash: (Int, Int) -> Int) {
    val w = engine.worldW
    val h = engine.worldH
    val marsh = engine.region.base == FieldEngine.Biome.MARSH
    val out = if (marsh) Color(0xFF2E3A26) else Color(0xFF7A3E22)
    drawRect(out, topLeft = Offset(-600f, h), size = Size(w + 1200f, 600f))
    drawRect(out, topLeft = Offset(-600f, -200f), size = Size(600f, h + 200f))
    drawRect(out, topLeft = Offset(w, -200f), size = Size(600f, h + 200f))
    if (top < 150f) {
        val sky = if (marsh) listOf(Color(0xFF6E8A86), Color(0xFFC8D8C8)) else listOf(Color(0xFFF0A060), Color(0xFFFFE0B0))
        drawRect(Brush.verticalGradient(sky, startY = -900f, endY = 0f), topLeft = Offset(-600f, -900f), size = Size(w + 1200f, 900f))
        // Matahari sore
        if (!marsh) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4), Color(0x00FFE0B0)), center = Offset(w * 0.3f, -520f), radius = 360f), radius = 360f, center = Offset(w * 0.3f, -520f))
        listOf(Triple(0.6f, if (marsh) Color(0xFF5E7A70) else Color(0xFFC47A52), 380f), Triple(1f, if (marsh) Color(0xFF3E5A48) else Color(0xFF9A4A28), 520f)).forEachIndexed { layer, (k, col, step) ->
            var x = -600f + layer * 160f
            var i = 0
            while (x < w + 600f) {
                val hh = hash(i, layer + 21)
                val peak = (180f + (hh % 220)) * k + 40f
                val half = step * (0.35f + (hh % 30) / 100f)
                if (x + step > left - 400f && x - step < right + 400f) {
                    if (marsh) {
                        // Bukit kabut membulat
                        drawOval(col, topLeft = Offset(x - step * 0.7f, -peak), size = Size(step * 1.4f, peak * 2f))
                    } else {
                        // Bukit meja: sisi miring + puncak datar + strata
                        val p = Path().apply { moveTo(x - step * 0.6f, 20f); lineTo(x - half, -peak); lineTo(x + half, -peak); lineTo(x + step * 0.6f, 20f); close() }
                        drawPath(p, col)
                        drawRect(Color(0x22FFF0D0), topLeft = Offset(x - half, -peak), size = Size(half * 2f, 14f))
                        drawRect(Color(0x18000000), topLeft = Offset(x - half * 1.15f, -peak * 0.55f), size = Size(half * 2.3f, 12f))
                        drawPath(Path().apply { moveTo(x + half * 0.2f, -peak); lineTo(x + half, -peak); lineTo(x + step * 0.6f, 20f); lineTo(x + step * 0.15f, 20f); close() }, Color(0x26000000))
                    }
                }
                x += step * 1.05f
                i++
            }
        }
        drawRect(Brush.verticalGradient(listOf(out, Color.Transparent), startY = 0f, endY = 140f), topLeft = Offset(-600f, 0f), size = Size(w + 1200f, 140f))
    }
    // Tepi barat/timur/selatan: menara batu merah (atau pohon mati di rawa)
    fun spireRow(x0: Float, y0: Float, x1: Float, y1: Float, seed: Int) {
        val n = (hypot(x1 - x0, y1 - y0) / 110f).toInt()
        for (i in 0..n) {
            val tt = i / n.toFloat().coerceAtLeast(1f)
            val hh = hash(i, seed)
            val px = x0 + (x1 - x0) * tt + (hh % 60) - 30f
            val py = y0 + (y1 - y0) * tt + ((hh / 60) % 50) - 25f
            if (px !in left - 160f..right + 160f || py !in top - 80f..bottom + 360f) continue
            val k = 1f + (hh % 50) / 100f
            if (marsh) {
                drawLine(Color(0xFF3E3A30), Offset(px, py), Offset(px + 4f, py - 160f * k), strokeWidth = 16f * k, cap = StrokeCap.Round)
                drawLine(Color(0xFF3E3A30), Offset(px + 2f, py - 100f * k), Offset(px + 40f * k, py - 140f * k), strokeWidth = 7f * k, cap = StrokeCap.Round)
                drawLine(Color(0xFF3E3A30), Offset(px + 2f, py - 80f * k), Offset(px - 36f * k, py - 120f * k), strokeWidth = 6f * k, cap = StrokeCap.Round)
            } else {
                val sw = 46f * k; val sh = 200f * k
                drawPath(Path().apply { moveTo(px - sw, py); lineTo(px - sw * 0.6f, py - sh); lineTo(px + sw * 0.6f, py - sh); lineTo(px + sw, py); close() },
                    Brush.horizontalGradient(listOf(Color(0xFFD98A5A), Color(0xFF8E3E1E)), startX = px - sw, endX = px + sw))
                drawRect(Color(0x22FFF0D0), topLeft = Offset(px - sw * 0.6f, py - sh), size = Size(sw * 1.2f, 10f))
            }
        }
    }
    spireRow(-60f, 60f, -60f, h, 13)
    spireRow(w + 60f, 60f, w + 60f, h, 15)
    spireRow(0f, h + 80f, w, h + 80f, 17)
}

// ---------------------------------------------------------------------------
// Partikel suasana (dunia) & kabut
// ---------------------------------------------------------------------------

/** Partikel suasana per bioma: kupu-kupu, daun gugur, biji ilalang, debu, kunang-kunang, salju. */
internal fun DrawScope.drawAmbient(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float, hash: (Int, Int) -> Int) {
    val per = when (Gfx.quality) { 0 -> 0; 1 -> 2; else -> 4 }
    if (per == 0 || engine.inDungeon) return
    val t = engine.time
    val cell = 700f
    var gx = (left / cell).toInt() - 1
    while (gx * cell < right + cell) {
        var gy = (top / cell).toInt() - 1
        while (gy * cell < bottom + cell) {
            val biome = engine.biomeAt(gx * cell + cell / 2f, gy * cell + cell / 2f)
            for (i in 0 until per) {
                val h = hash(gx * 7 + i, gy * 13 + i * 3)
                val bx = gx * cell + (h % 700)
                val by = gy * cell + ((h / 700) % 700)
                val ph = (h % 1000) / 1000f * 6.283f
                when (biome) {
                    FieldEngine.Biome.MEADOW, FieldEngine.Biome.SHORE -> if (i % 2 == 0) {
                        // Kupu-kupu
                        val px = bx + sin(t * 0.7f + ph) * 90f; val py = by + cos(t * 0.9f + ph) * 50f - 60f
                        val flap = abs(sin(t * 12f + ph))
                        val col = if (h % 3 == 0) Color(0xFFFFF176) else if (h % 3 == 1) Color(0xFFF8BBD0) else Color(0xFFB3E5FC)
                        drawOval(col, topLeft = Offset(px - 8f * flap, py - 5f), size = Size(8f * flap, 9f))
                        drawOval(col, topLeft = Offset(px, py - 5f), size = Size(8f * flap, 9f))
                    } else drawCircle(Color(0xAAFFF9C4), radius = 2.5f, center = Offset(bx + sin(t * 0.5f + ph) * 60f, by - 40f + sin(t * 0.8f + ph) * 20f))
                    FieldEngine.Biome.FOREST -> if (engine.region.floor >= 3 && engine.region.landmark != Landmark.GLADE) {
                        // Spora bercahaya naik pelan (lembah laba-laba / hutan peri gelap)
                        val rise = ((t * 24f + h % 600) % 600f)
                        val px = bx + sin(t * 0.8f + ph) * 50f; val py = by + 200f - rise
                        val sc = if (engine.region.landmark == Landmark.ELFWOOD) Color(0xFFEA80FC) else Color(0xFF64FFDA)
                        drawCircle(Brush.radialGradient(listOf(sc.copy(alpha = 0.6f), Color.Transparent), center = Offset(px, py), radius = 14f), radius = 14f, center = Offset(px, py))
                        drawCircle(sc, radius = 2.4f, center = Offset(px, py))
                    } else {
                        // Daun gugur melayang
                        val fall = ((t * 30f + h % 500) % 500f)
                        val px = bx + sin(t * 1.3f + ph) * 40f; val py = by - 300f + fall
                        rotate((t * 120f + h % 360) % 360f, pivot = Offset(px, py)) {
                            drawOval(if (h % 2 == 0) Color(0xFFD4A24A) else Color(0xFF8BC34A), topLeft = Offset(px - 6f, py - 3f), size = Size(12f, 6f))
                        }
                    }
                    FieldEngine.Biome.STEPPE -> {
                        // Biji ilalang terbawa angin
                        val drift = ((t * 50f + h % 700) % 700f)
                        val px = bx - 350f + drift; val py = by - 40f + sin(t * 1.5f + ph) * 24f
                        drawCircle(Color(0xCCFFFDF0), radius = 3f, center = Offset(px, py))
                        drawLine(Color(0x88FFFDF0), Offset(px, py), Offset(px - 6f, py + 5f), strokeWidth = 1.2f)
                    }
                    FieldEngine.Biome.MESA, FieldEngine.Biome.HIGHLAND -> {
                        // Debu & pasir berputar
                        val drift = ((t * 70f + h % 700) % 700f)
                        val px = bx - 350f + drift; val py = by - 20f + sin(t * 2f + ph) * 14f
                        val col = if (biome == FieldEngine.Biome.MESA) Color(0x88FFCC99) else Color(0x66FFFFFF)
                        drawCircle(col, radius = 2.2f + (h % 3), center = Offset(px, py))
                        if (i == 0 && Gfx.quality >= 2) drawLine(col.copy(alpha = 0.25f), Offset(px - 60f, py + 4f), Offset(px + 30f, py), strokeWidth = 2f)
                    }
                    FieldEngine.Biome.MARSH -> {
                        // Kunang-kunang berkedip
                        val blink = (sin(t * 3f + ph * 2f) + 1f) / 2f
                        val px = bx + sin(t * 0.6f + ph) * 70f; val py = by - 50f + cos(t * 0.8f + ph) * 30f
                        drawCircle(Brush.radialGradient(listOf(Color(0xFFDCFF7A).copy(alpha = 0.7f * blink), Color.Transparent), center = Offset(px, py), radius = 18f), radius = 18f, center = Offset(px, py))
                        drawCircle(Color(0xFFF4FF81).copy(alpha = blink), radius = 2.6f, center = Offset(px, py))
                    }
                    FieldEngine.Biome.SNOW -> {
                        val fall = ((t * 60f + h % 700) % 700f)
                        drawCircle(Color.White.copy(alpha = 0.85f), radius = 3f, center = Offset(bx + sin(t + ph) * 30f, by - 350f + fall))
                    }
                }
            }
            gy++
        }
        gx++
    }
}

/** Kabut rawa bergerak pelan di atas objek. */
internal fun DrawScope.drawFog(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float, hash: (Int, Int) -> Int) {
    if (engine.region.base != FieldEngine.Biome.MARSH || Gfx.quality == 0) return
    val t = engine.time
    val n = if (Gfx.quality >= 2) 10 else 6
    for (i in 0 until n) {
        val h = hash(i, 777)
        val spanX = right - left + 1400f
        val spanY = bottom - top + 600f
        val x = left + ((h % 4000) + t * 22f * (1f + (i % 3) * 0.3f)) % spanX - 700f
        val y = top + ((h / 4000) % 1000) / 1000f * spanY - 300f
        val w = 700f + (h % 400)
        drawOval(Brush.radialGradient(listOf(Color(0x40DDEEE6), Color.Transparent), center = Offset(x, y), radius = w * 0.5f),
            topLeft = Offset(x - w / 2f, y - w * 0.18f), size = Size(w, w * 0.36f))
    }
}

/** Color grading & berkas cahaya (ruang layar) sesuai area. */
internal fun DrawScope.drawAtmosphere(engine: FieldEngine) {
    val r = engine.region
    val t = engine.time
    // Cahaya matahari hangat dasar
    drawRect(Brush.linearGradient(listOf(Color(0x22FFF3C4), Color.Transparent, Color(0x14203050)), start = Offset.Zero, end = Offset(size.width, size.height)))
    if (r.grade.alpha > 0f && !engine.inDungeon) drawRect(Brush.verticalGradient(listOf(r.grade, r.grade.copy(alpha = r.grade.alpha * 0.45f))))
    // Berkas cahaya (god rays) di mode Tinggi, tidak di dalam dungeon
    if (Gfx.quality >= 2 && !engine.inDungeon && r.landmark != Landmark.ARENA) {
        val rayCol = when (r.base) {
            FieldEngine.Biome.MESA -> Color(0xFFFFD6A0)
            FieldEngine.Biome.MARSH -> Color(0xFFD8F0E0)
            FieldEngine.Biome.FOREST -> Color(0xFFFFF3C4)
            else -> Color(0xFFFFF8E1)
        }
        for (i in 0 until 3) {
            val drift = sin(t * 0.08f + i * 2.1f) * size.width * 0.04f
            val x0 = size.width * (0.12f + i * 0.22f) + drift
            val wTop = size.width * (0.05f + i * 0.015f)
            val p = Path().apply {
                moveTo(x0, 0f); lineTo(x0 + wTop, 0f)
                lineTo(x0 + wTop + size.width * 0.32f, size.height); lineTo(x0 + size.width * 0.22f, size.height); close()
            }
            val a = 0.05f + sin(t * 0.3f + i) * 0.02f
            drawPath(p, Brush.verticalGradient(listOf(rayCol.copy(alpha = a), rayCol.copy(alpha = 0f))))
        }
    }
    // Vignette (rawa lebih pekat)
    val vig = if (r.base == FieldEngine.Biome.MARSH) Color(0x77081810) else Color(0x55000000)
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, vig), center = center, radius = size.maxDimension * 0.75f))
}
