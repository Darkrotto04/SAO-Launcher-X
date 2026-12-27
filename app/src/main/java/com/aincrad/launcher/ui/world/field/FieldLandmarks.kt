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
import androidx.compose.ui.text.TextMeasurer
import com.aincrad.launcher.ui.world.WorldArea
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Objek besar yang ikut diurutkan kedalaman (y) bersama pemain & monster. */
internal class Prop(val y: Float, val draw: DrawScope.() -> Unit)

/** Kumpulkan prop landmark area yang terlihat. */
internal fun landmarkProps(engine: FieldEngine, view: androidx.compose.ui.geometry.Rect, tm: TextMeasurer, s: Float): List<Prop> {
    val out = ArrayList<Prop>()
    val r = engine.region
    val t = engine.time
    fun near(x: Float, y: Float, rad: Float) = x + rad > view.left && x - rad < view.right && y + rad > view.top && y - rad * 0.5f < view.bottom
    // Gerbang portal
    engine.gates.forEach { g ->
        if (near(g.x, g.y, 500f)) out += Prop(g.y) { drawGate(engine, g, tm, s) }
    }
    engine.altar?.let { a -> if (near(a.x, a.y, 600f)) out += Prop(a.y) { drawSaveAltar(a, t, 1f) } }
    if (r.landmark == Landmark.ARENA) FieldRegions.arenaRocks.forEach { k ->
        if (near(k.x, k.y, k.r + 200f)) out += Prop(k.y + k.r * FieldRegions.ArenaRock.FLAT * 0.6f) { drawArenaRock(k) }
    }
    val hub = r.hub
    when (r.landmark) {
        Landmark.VERDANT -> {
            if (near(hub.x, hub.y, 600f)) out += Prop(hub.y - 120f) { drawWindmill(Offset(hub.x - 260f, hub.y - 140f), t) }
            if (near(hub.x, hub.y, 600f)) out += Prop(hub.y + 160f) { drawWell(Offset(hub.x + 220f, hub.y + 160f), t) }
        }
        Landmark.LAKE -> engine.pond?.let { (c, rr) ->
            val p = Offset(c.x + rr.x * 0.15f, c.y + rr.y + 40f)
            if (near(p.x, p.y, 700f)) out += Prop(p.y) { drawPier(p, t) }
        }
        Landmark.MINES -> listOf(Offset(0.72f, 0.14f), Offset(0.18f, 0.12f), Offset(0.72f, 0.33f)).forEach { f ->
            val p = Offset(f.x * r.w, f.y * r.h)
            if (near(p.x, p.y, 500f)) out += Prop(p.y) { drawMineEntrance(p, t) }
        }
        Landmark.WOODS -> if (near(hub.x, hub.y, 900f)) out += Prop(hub.y) { drawGreatTree(hub, t) }
        Landmark.HIVE -> listOf(Offset(0f, 0f), Offset(-420f, 160f), Offset(380f, 220f)).forEachIndexed { i, o ->
            val p = Offset(hub.x + o.x, hub.y + o.y)
            if (near(p.x, p.y, 500f)) out += Prop(p.y) { drawHive(p, t, if (i == 0) 1.4f else 0.9f) }
        }
        Landmark.LAIR -> {
            val c = Offset(r.zones[0].fx * r.w, r.zones[0].fy * r.h)
            listOf(Offset(-380f, -220f), Offset(340f, -260f), Offset(-120f, 280f), Offset(420f, 200f)).forEachIndexed { i, o ->
                val p = c + o
                if (near(p.x, p.y, 400f)) out += Prop(p.y) { drawTent(p, i) }
            }
            if (near(c.x, c.y, 300f)) out += Prop(c.y) { drawBonfire(c, t) }
        }
        else -> landmarkPropsF2(engine, { x, y, rad -> near(x, y, rad) }, out)
    }
    return out
}

// ---------------------------------------------------------------------------
// Gerbang portal: dua pilar, gapura, pusaran cahaya berputar, label tujuan
// ---------------------------------------------------------------------------

private fun DrawScope.drawGate(engine: FieldEngine, g: FieldGate, tm: TextMeasurer, s: Float) {
    val t = engine.time
    val lock = engine.gateLock(g.target)
    val core = when {
        lock != null -> Color(0xFFFF5252)
        g.target.floor != engine.region.floor -> Color(0xFFB388FF)
        g.target.city -> Color(0xFFFFD54F)
        else -> Color(0xFF4DD0E1)
    }
    val x = g.x
    val y = g.y
    // Cahaya di tanah
    drawOval(Brush.radialGradient(listOf(core.copy(alpha = 0.55f), Color.Transparent), center = Offset(x, y), radius = 260f),
        topLeft = Offset(x - 260f, y - 110f), size = Size(520f, 220f))
    // Lingkaran rune berputar di tanah
    rotate(t * 40f, pivot = Offset(x, y)) {
        for (i in 0 until 12) {
            val a = i / 12f * 2f * PI.toFloat()
            drawCircle(core.copy(alpha = 0.7f), radius = 6f, center = Offset(x + cos(a) * 170f, y + sin(a) * 70f))
        }
    }
    drawOval(core.copy(alpha = 0.8f), topLeft = Offset(x - 175f, y - 72f), size = Size(350f, 144f), style = Stroke(4f))
    drawOval(Color.White.copy(alpha = 0.35f), topLeft = Offset(x - 140f, y - 56f), size = Size(280f, 112f), style = Stroke(2f))
    // Progres berdiri di gerbang
    if (engine.gateNear === g && engine.gateCharge > 0.01f && lock == null) {
        drawArc(Color.White, -90f, 360f * engine.gateCharge, false, topLeft = Offset(x - 195f, y - 80f), size = Size(390f, 160f), style = Stroke(9f, cap = StrokeCap.Round))
    }
    // Pusaran portal (tegak) di antara pilar
    val ph = 300f
    val pw = 190f
    val pc = Offset(x, y - ph / 2f - 10f)
    drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), core.copy(alpha = 0.75f), core.copy(alpha = 0.15f)), center = pc, radius = pw * 0.7f),
        topLeft = Offset(pc.x - pw / 2f, pc.y - ph / 2f), size = Size(pw, ph))
    for (k in 0 until 4) {
        val ang = t * (110f + k * 35f) * (if (k % 2 == 0) 1f else -1f) + k * 45f
        val sc = 1f - k * 0.17f
        rotate(ang, pivot = pc) {
            drawArc(Color.White.copy(alpha = 0.75f - k * 0.12f), 0f, 110f, false,
                topLeft = Offset(pc.x - pw / 2f * sc, pc.y - pw / 2f * sc), size = Size(pw * sc, pw * sc), style = Stroke(6f - k, cap = StrokeCap.Round))
            drawArc(core.copy(alpha = 0.9f), 180f, 90f, false,
                topLeft = Offset(pc.x - pw / 2f * sc, pc.y - pw / 2f * sc), size = Size(pw * sc, pw * sc), style = Stroke(5f - k, cap = StrokeCap.Round))
        }
    }
    // Partikel naik spiral
    for (i in 0 until 16) {
        val p = ((t * 0.5f + i / 16f) % 1f)
        val a = i * 2.4f + t * 3f
        val px = x + cos(a) * (130f * (1f - p * 0.6f))
        val py = y - p * 420f
        drawCircle(core.copy(alpha = (1f - p) * 0.9f), radius = 5f * (1f - p) + 2f, center = Offset(px, py))
    }
    // Pilar & gapura
    listOf(-125f, 125f).forEach { dx ->
        val px = x + dx
        drawOval(Color(0x44000000), topLeft = Offset(px - 34f, y - 10f), size = Size(68f, 22f))
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFE0DACB), Color(0xFF8F877A)), startX = px - 24f, endX = px + 24f), topLeft = Offset(px - 24f, y - 360f), size = Size(48f, 360f))
        for (r in 0 until 6) drawLine(Color(0x44000000), Offset(px - 24f, y - 330f + r * 55f), Offset(px + 24f, y - 330f + r * 55f), strokeWidth = 2f)
        drawCircle(core, radius = 9f + sin(t * 4f + dx) * 2f, center = Offset(px, y - 300f))
        drawCircle(Brush.radialGradient(listOf(core.copy(alpha = 0.6f), Color.Transparent), center = Offset(px, y - 300f), radius = 46f), radius = 46f, center = Offset(px, y - 300f))
    }
    drawRect(Color(0xFF9C9487), topLeft = Offset(x - 160f, y - 392f), size = Size(320f, 34f))
    drawRect(Color(0x33FFFFFF), topLeft = Offset(x - 160f, y - 392f), size = Size(320f, 6f))
    drawCircle(core, radius = 14f, center = Offset(x, y - 375f))
    // Label tujuan
    val region = FieldRegions.of(g.target)
    val sub = when {
        lock != null -> "TERKUNCI"
        g.target.floor > engine.region.floor -> "Tangga Aincrad · naik ke Floor ${g.target.floor}"
        g.target.floor < engine.region.floor -> "Tangga Aincrad · turun ke Floor ${g.target.floor}"
        g.target.city -> "Kota · Safe Zone"
        region != null -> region.levels
        else -> ""
    }
    gateLabel(tm, "GATE → ${g.target.label}", x, y - 450f, core, s)
    gateLabel(tm, sub, x, y - 420f, if (lock != null) Color(0xFFFF8A80) else Color.White, s, small = true)
}

private fun DrawScope.gateLabel(tm: TextMeasurer, text: String, x: Float, y: Float, color: Color, s: Float, small: Boolean = false) =
    fieldLabel(tm, text, x, y, color, s, small)

// ---------------------------------------------------------------------------
// Landmark
// ---------------------------------------------------------------------------

/** Altar boss utama: lingkaran sihir + obelisk (lapisan tanah). */
internal fun DrawScope.drawBossAltars(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    engine.bosses.filter { it.rank == 2 }.forEach { b ->
        if (b.at.x + 700f > left && b.at.x - 700f < right && b.at.y + 400f > top && b.at.y - 600f < bottom) drawBossAltar(b.at, engine.time, engine.region.landmark)
    }
}

private fun DrawScope.drawBossAltar(c: Offset, t: Float, lm: Landmark) {
    val glow = 0.6f + sin(t * 1.5f) * 0.2f
    val col = when (lm) { Landmark.RUINS -> Color(0xFFB388FF); Landmark.MINES -> Color(0xFFFF9100); else -> Color(0xFFFF1744) }
    drawOval(Color(0x55302830), topLeft = Offset(c.x - 560f, c.y - 260f), size = Size(1120f, 520f))
    drawOval(col.copy(alpha = 0.35f * glow), topLeft = Offset(c.x - 480f, c.y - 220f), size = Size(960f, 440f), style = Stroke(10f))
    drawOval(col.copy(alpha = 0.25f * glow), topLeft = Offset(c.x - 380f, c.y - 175f), size = Size(760f, 350f), style = Stroke(4f))
    rotate(t * 12f, pivot = c) {
        for (i in 0 until 6) {
            val a = i / 6f * 2f * PI.toFloat()
            drawLine(col.copy(alpha = 0.3f * glow), Offset(c.x + cos(a) * 380f, c.y + sin(a) * 175f), Offset(c.x + cos(a + 2.1f) * 380f, c.y + sin(a + 2.1f) * 175f), strokeWidth = 3f)
        }
    }
    listOf(-520f, 520f).forEach { dx ->
        val ox = c.x + dx
        val oy = c.y - 120f
        drawPath(Path().apply { moveTo(ox - 30f, oy); lineTo(ox - 16f, oy - 260f); lineTo(ox, oy - 300f); lineTo(ox + 16f, oy - 260f); lineTo(ox + 30f, oy); close() }, Color(0xFF3E3946))
        drawCircle(col.copy(alpha = glow), radius = 10f, center = Offset(ox, oy - 200f))
    }
}

private fun DrawScope.drawWindmill(p: Offset, t: Float) {
    drawOval(Color(0x33000000), topLeft = Offset(p.x - 120f, p.y - 20f), size = Size(240f, 50f))
    drawPath(Path().apply { moveTo(p.x - 90f, p.y); lineTo(p.x - 55f, p.y - 330f); lineTo(p.x + 55f, p.y - 330f); lineTo(p.x + 90f, p.y); close() },
        Brush.horizontalGradient(listOf(Color(0xFFF3E9D2), Color(0xFFBFAF8E)), startX = p.x - 90f, endX = p.x + 90f))
    drawPath(Path().apply { moveTo(p.x - 70f, p.y - 330f); lineTo(p.x, p.y - 410f); lineTo(p.x + 70f, p.y - 330f); close() }, Color(0xFF8D4E2E))
    drawRect(Color(0xFF6D4C41), topLeft = Offset(p.x - 22f, p.y - 70f), size = Size(44f, 70f))
    drawRect(Color(0xFF5D7FA0), topLeft = Offset(p.x - 16f, p.y - 230f), size = Size(32f, 32f))
    val hub = Offset(p.x, p.y - 300f)
    rotate(t * 40f, pivot = hub) {
        for (i in 0 until 4) {
            rotate(i * 90f, pivot = hub) {
                drawLine(Color(0xFF5D4037), hub, Offset(hub.x, hub.y - 230f), strokeWidth = 8f)
                drawRect(Color(0xEEF5F0E1), topLeft = Offset(hub.x + 4f, hub.y - 220f), size = Size(46f, 170f))
                for (k in 0 until 4) drawLine(Color(0x55795548), Offset(hub.x + 4f, hub.y - 210f + k * 42f), Offset(hub.x + 50f, hub.y - 210f + k * 42f), strokeWidth = 2f)
            }
        }
    }
    drawCircle(Color(0xFF4E342E), radius = 16f, center = hub)
}

private fun DrawScope.drawWell(p: Offset, t: Float) {
    drawOval(Color(0x33000000), topLeft = Offset(p.x - 70f, p.y - 10f), size = Size(140f, 34f))
    drawRect(Color(0xFF9E9E9E), topLeft = Offset(p.x - 60f, p.y - 60f), size = Size(120f, 60f))
    drawOval(Color(0xFF1E5E8C), topLeft = Offset(p.x - 55f, p.y - 74f), size = Size(110f, 30f))
    drawOval(Color.White.copy(alpha = 0.3f + sin(t * 2f) * 0.1f), topLeft = Offset(p.x - 30f, p.y - 68f), size = Size(40f, 10f))
    listOf(-55f, 47f).forEach { dx -> drawRect(Color(0xFF6D4C41), topLeft = Offset(p.x + dx, p.y - 170f), size = Size(8f, 110f)) }
    drawPath(Path().apply { moveTo(p.x - 80f, p.y - 165f); lineTo(p.x, p.y - 215f); lineTo(p.x + 80f, p.y - 165f); close() }, Color(0xFF8D4E2E))
}

private fun DrawScope.drawPier(p: Offset, t: Float) {
    // Dermaga kayu menjorok ke danau + perahu kecil bergoyang
    for (i in 0 until 9) {
        drawRect(if (i % 2 == 0) Color(0xFF8D6E63) else Color(0xFF795548), topLeft = Offset(p.x - 70f, p.y - 60f - i * 60f), size = Size(140f, 56f))
    }
    for (i in 0 until 5) listOf(-74f, 66f).forEach { dx -> drawRect(Color(0xFF4E342E), topLeft = Offset(p.x + dx, p.y - 40f - i * 120f), size = Size(10f, 50f)) }
    val bob = sin(t * 1.6f) * 6f
    val b = Offset(p.x + 200f, p.y - 380f + bob)
    drawPath(Path().apply { moveTo(b.x - 110f, b.y); quadraticTo(b.x, b.y + 70f, b.x + 110f, b.y); lineTo(b.x + 90f, b.y - 20f); lineTo(b.x - 90f, b.y - 20f); close() }, Color(0xFF6D4C41))
    drawLine(Color(0xFF3E2723), Offset(b.x, b.y - 20f), Offset(b.x, b.y - 160f), strokeWidth = 5f)
    drawPath(Path().apply { moveTo(b.x + 4f, b.y - 155f); lineTo(b.x + 80f, b.y - 40f); lineTo(b.x + 4f, b.y - 40f); close() }, Color(0xFFF5F0E1))
}

private fun DrawScope.drawMineEntrance(p: Offset, t: Float) {
    // Bukit batu + mulut tambang bertiang kayu + rel & gerobak bijih
    drawPath(Path().apply { moveTo(p.x - 360f, p.y); quadraticTo(p.x - 200f, p.y - 380f, p.x, p.y - 420f); quadraticTo(p.x + 220f, p.y - 380f, p.x + 360f, p.y); close() },
        Brush.verticalGradient(listOf(Color(0xFFB07A5A), Color(0xFF7A4E36)), startY = p.y - 420f, endY = p.y))
    drawPath(Path().apply { moveTo(p.x - 90f, p.y); lineTo(p.x - 90f, p.y - 150f); quadraticTo(p.x, p.y - 220f, p.x + 90f, p.y - 150f); lineTo(p.x + 90f, p.y); close() }, Color(0xFF1B1210))
    listOf(-100f, 88f).forEach { dx -> drawRect(Color(0xFF8D6E63), topLeft = Offset(p.x + dx, p.y - 170f), size = Size(14f, 170f)) }
    drawRect(Color(0xFF8D6E63), topLeft = Offset(p.x - 110f, p.y - 182f), size = Size(220f, 18f))
    val f = 0.8f + sin(t * 8f) * 0.2f
    drawCircle(Brush.radialGradient(listOf(Color(0xAAFFB74D), Color.Transparent), center = Offset(p.x + 120f, p.y - 150f), radius = 60f * f), radius = 60f * f, center = Offset(p.x + 120f, p.y - 150f))
    drawCircle(Color(0xFFFFE082), radius = 8f * f, center = Offset(p.x + 120f, p.y - 150f))
    // Rel
    for (i in 0 until 8) drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 50f, p.y + 10f + i * 50f), size = Size(100f, 12f))
    listOf(-36f, 30f).forEach { dx -> drawLine(Color(0xFF9E9E9E), Offset(p.x + dx, p.y), Offset(p.x + dx, p.y + 410f), strokeWidth = 5f) }
    drawRect(Color(0xFF6D4C41), topLeft = Offset(p.x - 60f, p.y + 230f), size = Size(120f, 70f))
    drawOval(Color(0xFFD08B4A), topLeft = Offset(p.x - 55f, p.y + 210f), size = Size(110f, 40f))
}

private fun DrawScope.drawGreatTree(p: Offset, t: Float) {
    // Pohon Tua raksasa: akar menjalar, batang lebar, tajuk berlapis, cahaya kunang-kunang
    drawOval(Color(0x44000000), topLeft = Offset(p.x - 420f, p.y - 70f), size = Size(840f, 160f))
    for (i in 0 until 7) {
        val a = (i / 7f) * PI.toFloat() + 0.2f
        drawLine(Color(0xFF4E342E), Offset(p.x, p.y - 20f), Offset(p.x + cos(a) * 380f, p.y + sin(a) * 60f - 10f), strokeWidth = 34f - i * 2f, cap = StrokeCap.Round)
    }
    drawPath(Path().apply { moveTo(p.x - 120f, p.y); quadraticTo(p.x - 70f, p.y - 300f, p.x - 60f, p.y - 620f); lineTo(p.x + 60f, p.y - 620f); quadraticTo(p.x + 70f, p.y - 300f, p.x + 120f, p.y); close() },
        Brush.horizontalGradient(listOf(Color(0xFF6D4C41), Color(0xFF3E2723)), startX = p.x - 120f, endX = p.x + 120f))
    val sway = sin(t * 0.7f) * 8f
    listOf(Triple(0f, -760f, 460f), Triple(-260f, -640f, 300f), Triple(260f, -660f, 300f), Triple(-120f, -900f, 300f), Triple(150f, -920f, 280f)).forEachIndexed { i, (dx, dy, r) ->
        drawCircle(if (i % 2 == 0) Color(0xFF1B5E20) else Color(0xFF2E7D32), radius = r, center = Offset(p.x + dx + sway, p.y + dy))
        drawCircle(Color(0x2266BB6A), radius = r * 0.7f, center = Offset(p.x + dx + sway - r * 0.2f, p.y + dy - r * 0.2f))
    }
    for (i in 0 until 14) {
        val a = t * 0.6f + i * 0.9f
        val fx = p.x + cos(a) * (200f + i * 20f)
        val fy = p.y - 300f + sin(a * 1.3f) * 160f
        drawCircle(Color(0xFFFFF59D).copy(alpha = 0.5f + sin(t * 3f + i) * 0.4f), radius = 5f, center = Offset(fx, fy))
    }
}

private fun DrawScope.drawHive(p: Offset, t: Float, k: Float) {
    drawOval(Color(0x33000000), topLeft = Offset(p.x - 130f * k, p.y - 20f * k), size = Size(260f * k, 50f * k))
    for (i in 0 until 6) {
        val w = (220f - i * 26f) * k
        val y = p.y - i * 52f * k
        drawOval(if (i % 2 == 0) Color(0xFFFFB300) else Color(0xFFFFCA28), topLeft = Offset(p.x - w / 2f, y - 60f * k), size = Size(w, 64f * k))
    }
    drawOval(Color(0xFF3E2723), topLeft = Offset(p.x - 26f * k, p.y - 120f * k), size = Size(52f * k, 40f * k))
    // Madu menetes
    val d = (t * 0.5f) % 1f
    drawCircle(Color(0xFFFFA000), radius = 7f * k, center = Offset(p.x + 60f * k, p.y - 40f * k + d * 50f * k))
    // Tawon kecil berputar
    for (i in 0 until 4) {
        val a = t * 2f + i * 1.6f
        val bx = p.x + cos(a) * 170f * k
        val by = p.y - 200f * k + sin(a) * 60f * k
        drawCircle(Color(0xFF212121), radius = 5f, center = Offset(bx, by))
        drawCircle(Color(0xFFFFEB3B), radius = 3f, center = Offset(bx + 3f, by))
    }
}

private fun DrawScope.drawTent(p: Offset, i: Int) {
    val col = listOf(Color(0xFF8D6E63), Color(0xFFA1887F), Color(0xFF795548), Color(0xFF6D4C41))[i % 4]
    drawOval(Color(0x33000000), topLeft = Offset(p.x - 140f, p.y - 20f), size = Size(280f, 50f))
    drawPath(Path().apply { moveTo(p.x - 140f, p.y); lineTo(p.x, p.y - 220f); lineTo(p.x + 140f, p.y); close() }, col)
    drawPath(Path().apply { moveTo(p.x - 30f, p.y); lineTo(p.x, p.y - 90f); lineTo(p.x + 30f, p.y); close() }, Color(0xFF2B1D16))
    drawLine(Color(0xFF3E2723), Offset(p.x, p.y - 220f), Offset(p.x, p.y - 270f), strokeWidth = 6f)
    drawPath(Path().apply { moveTo(p.x, p.y - 270f); lineTo(p.x + 50f, p.y - 255f); lineTo(p.x, p.y - 240f); close() }, Color(0xFFC62828))
}

private fun DrawScope.drawBonfire(p: Offset, t: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0x88FF6D00), Color.Transparent), center = Offset(p.x, p.y - 40f), radius = 260f), radius = 260f, center = Offset(p.x, p.y - 40f))
    for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        drawCircle(Color(0xFF757575), radius = 16f, center = Offset(p.x + cos(a) * 60f, p.y + sin(a) * 24f))
    }
    for (i in 0 until 5) {
        val f = sin(t * 9f + i * 1.3f) * 0.25f + 1f
        drawPath(Path().apply { moveTo(p.x - 40f + i * 20f - 14f, p.y); quadraticTo(p.x - 40f + i * 20f, p.y - 120f * f, p.x - 40f + i * 20f + 14f, p.y); close() },
            if (i % 2 == 0) Color(0xFFFF6D00) else Color(0xFFFFD54F))
    }
    for (i in 0 until 6) {
        val ph = (t * 0.7f + i / 6f) % 1f
        drawCircle(Color(0xFFFFAB40).copy(alpha = 1f - ph), radius = 3f, center = Offset(p.x + sin(i * 2f + t) * 30f, p.y - 60f - ph * 200f))
    }
}

// ---------------------------------------------------------------------------
// Colosseum: lantai pasir elips + dinding + tribun bertingkat + penonton
// ---------------------------------------------------------------------------

internal fun DrawScope.drawColosseum(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    val c = FieldRegions.arenaCenter
    val r = FieldRegions.arenaRadius
    val t = engine.time
    drawRect(Color(0xFF3B2F28), topLeft = Offset(left - 100f, top - 100f), size = Size(right - left + 200f, bottom - top + 200f))
    // Tribun: cincin bertingkat dari luar ke dalam
    val tiers = 9
    for (i in tiers downTo 1) {
        val k = 1f + i * 0.075f
        val col = if (i % 2 == 0) Color(0xFFB9A58C) else Color(0xFFA48F76)
        drawOval(col, topLeft = Offset(c.x - r.x * k - 200f, c.y - r.y * k - 160f), size = Size((r.x * k + 200f) * 2f, (r.y * k + 160f) * 2f))
        drawOval(Color(0x33000000), topLeft = Offset(c.x - r.x * k - 200f, c.y - r.y * k - 160f), size = Size((r.x * k + 200f) * 2f, (r.y * k + 160f) * 2f), style = Stroke(5f))
    }
    // Penonton (titik warna-warni yang bersorak)
    val cheer = engine.arena?.let { if (it.result != 0) 2.2f else 1f } ?: 1f
    for (i in 1..tiers) {
        val k = 1f + i * 0.075f - 0.035f
        val rx = r.x * k + 200f
        val ry = r.y * k + 160f
        val n = 90 + i * 8
        for (j in 0 until n) {
            val a = j / n.toFloat() * 2f * PI.toFloat()
            val x = c.x + cos(a) * rx
            val y = c.y + sin(a) * ry
            if (x < left - 50f || x > right + 50f || y < top - 50f || y > bottom + 50f) continue
            val h = fieldHash(i, j)
            if (h % 5 == 0) continue
            val jump = kotlin.math.abs(sin(t * (3f + (h % 4)) * cheer + h)) * 8f * cheer
            val col = when (h % 6) { 0 -> Color(0xFFE53935); 1 -> Color(0xFF1E88E5); 2 -> Color(0xFFFDD835); 3 -> Color(0xFF43A047); 4 -> Color(0xFF8E24AA); else -> Color(0xFFF5F5F5) }
            drawCircle(col, radius = 11f, center = Offset(x, y - 10f - jump))
            drawCircle(Color(0xFFFFCC80), radius = 7f, center = Offset(x, y - 26f - jump))
        }
    }
    // Panji di tribun
    for (j in 0 until 16) {
        val a = j / 16f * 2f * PI.toFloat()
        val x = c.x + cos(a) * (r.x * 1.72f + 200f)
        val y = c.y + sin(a) * (r.y * 1.72f + 160f)
        if (x < left - 200f || x > right + 200f || y < top - 300f || y > bottom + 200f) continue
        drawLine(Color(0xFF5D4037), Offset(x, y), Offset(x, y - 260f), strokeWidth = 8f)
        val wave = sin(t * 3f + j) * 14f
        drawPath(Path().apply { moveTo(x, y - 260f); lineTo(x + 110f, y - 240f + wave); lineTo(x, y - 190f); close() }, if (j % 2 == 0) Color(0xFFC62828) else Color(0xFFFFB300))
    }
    // Dinding podium (sisi depan terlihat)
    drawOval(Color(0xFF6D5D50), topLeft = Offset(c.x - r.x - 90f, c.y - r.y - 60f), size = Size((r.x + 90f) * 2f, (r.y + 60f) * 2f + 140f))
    drawOval(Color(0xFF8D7B68), topLeft = Offset(c.x - r.x - 90f, c.y - r.y - 60f), size = Size((r.x + 90f) * 2f, (r.y + 60f) * 2f), style = Stroke(16f))
    // Lantai pasir
    drawOval(GroundTextures.shore, topLeft = Offset(c.x - r.x, c.y - r.y), size = Size(r.x * 2f, r.y * 2f))
    drawOval(Brush.radialGradient(listOf(Color(0x22FFF3D6), Color(0x33000000)), center = c, radius = r.x), topLeft = Offset(c.x - r.x, c.y - r.y), size = Size(r.x * 2f, r.y * 2f))
    // Bekas garu pasir & lambang tengah
    for (i in 1..5) drawOval(Color(0x22795548), topLeft = Offset(c.x - r.x * i / 6f, c.y - r.y * i / 6f), size = Size(r.x * i / 3f, r.y * i / 3f), style = Stroke(3f))
    drawCircle(Color(0x33C62828), radius = 260f, center = c, style = Stroke(10f))
    drawLine(Color(0x33C62828), Offset(c.x - 180f, c.y - 180f), Offset(c.x + 180f, c.y + 180f), strokeWidth = 14f)
    drawLine(Color(0x33C62828), Offset(c.x + 180f, c.y - 180f), Offset(c.x - 180f, c.y + 180f), strokeWidth = 14f)
    // Gerbang petarung kiri & kanan
    listOf(-1f, 1f).forEach { side ->
        val gx = c.x + side * (r.x + 40f)
        drawRect(Color(0xFF2B211B), topLeft = Offset(gx - 70f, c.y - 210f), size = Size(140f, 230f))
        for (k in 0 until 5) drawLine(Color(0xFF8D8D8D), Offset(gx - 60f + k * 30f, c.y - 200f), Offset(gx - 60f + k * 30f, c.y + 20f), strokeWidth = 6f)
        val f = 0.8f + sin(t * 8f + side) * 0.2f
        listOf(-100f, 100f).forEach { dy ->
            drawCircle(Brush.radialGradient(listOf(Color(0xAAFFB74D), Color.Transparent), center = Offset(gx, c.y + dy - 240f), radius = 70f * f), radius = 70f * f, center = Offset(gx, c.y + dy - 240f))
            drawCircle(Color(0xFFFFE082), radius = 10f * f, center = Offset(gx, c.y + dy - 240f))
        }
    }
}

/** Lingkaran telegraf skill area (merah mengisi) di bawah semua objek. */
internal fun DrawScope.drawTelegraphs(engine: FieldEngine) {
    // Sanctuary (lingkaran suci)
    engine.sanctuary?.let { c ->
        val r = 240f
        val pulse = 0.7f + sin(engine.time * 4f) * 0.3f
        drawOval(Color(0x33FFF59D), topLeft = Offset(c.x - r, c.y - r * 0.45f), size = Size(r * 2f, r * 0.9f))
        drawOval(Color(0xFFFFF59D).copy(alpha = pulse), topLeft = Offset(c.x - r, c.y - r * 0.45f), size = Size(r * 2f, r * 0.9f), style = Stroke(5f))
        rotate(engine.time * 25f, pivot = c) {
            for (i in 0 until 6) {
                val a = i / 6f * 2f * PI.toFloat()
                drawCircle(Color(0xCCFFF59D), radius = 7f, center = Offset(c.x + cos(a) * r * 0.75f, c.y + sin(a) * r * 0.34f))
            }
        }
    }
    // Penanda racun (hijau) & pingsan (bintang kuning) di kaki monster
    engine.monsters.forEach { m ->
        if (!m.alive) return@forEach
        if (m.poisonT > 0f) drawOval(Color(0x669CCC65), topLeft = Offset(m.x - 34f, m.y - 10f), size = Size(68f, 20f))
        if (m.stunT > 0f) for (i in 0 until 3) {
            val a = engine.time * 5f + i * 2.1f
            drawCircle(Color(0xFFFFEB3B), radius = 5f, center = Offset(m.x + cos(a) * 26f, m.y - 120f * m.sizeMul + sin(a) * 8f))
        }
        if (m.tauntAllyId != null) drawOval(Color(0x5590CAF9), topLeft = Offset(m.x - 30f, m.y - 9f), size = Size(60f, 18f), style = Stroke(3f))
    }
    engine.monsters.forEach { m ->
        if (!m.alive || m.castT <= 0f) return@forEach
        val p = 1f - (m.castT / m.castTotal).coerceIn(0f, 1f)
        val rx = m.castR
        val ry = m.castR * 0.45f
        drawOval(Color(0x33FF1744), topLeft = Offset(m.castX - rx, m.castY - ry), size = Size(rx * 2f, ry * 2f))
        drawOval(Color(0x66FF1744), topLeft = Offset(m.castX - rx * p, m.castY - ry * p), size = Size(rx * 2f * p, ry * 2f * p))
        drawOval(Color(0xFFFF5252), topLeft = Offset(m.castX - rx, m.castY - ry), size = Size(rx * 2f, ry * 2f), style = Stroke(4f))
    }
}

// ---------------------------------------------------------------------------
// Save point & medan arena
// ---------------------------------------------------------------------------

/**
 * Altar save point: altar batu kecil bertingkat, kristal biru di atasnya,
 * dan pilar cahaya yang naik dari bawah altar ke langit. [k] = skala (kota lebih kecil).
 */
internal fun DrawScope.drawSaveAltar(p: Offset, t: Float, k: Float) {
    val pulse = 0.75f + sin(t * 2.2f) * 0.25f
    // Lingkaran rune di tanah
    drawOval(Brush.radialGradient(listOf(Color(0x8880DEEA), Color.Transparent), center = p, radius = 200f * k),
        topLeft = Offset(p.x - 200f * k, p.y - 80f * k), size = Size(400f * k, 160f * k))
    rotate(t * 30f, pivot = p) {
        for (i in 0 until 8) {
            val a = i / 8f * 2f * PI.toFloat()
            drawCircle(Color(0xCC80DEEA), radius = 4f * k, center = Offset(p.x + cos(a) * 130f * k, p.y + sin(a) * 52f * k))
        }
    }
    // Pilar cahaya dari bawah ke atas
    val beamW = 70f * k * pulse
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0x5580DEEA), Color(0xAAE0F7FA)), startY = p.y - 900f * k, endY = p.y),
        topLeft = Offset(p.x - beamW / 2f, p.y - 900f * k), size = Size(beamW, 900f * k),
    )
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xCCFFFFFF)), startY = p.y - 700f * k, endY = p.y),
        topLeft = Offset(p.x - beamW * 0.18f, p.y - 700f * k), size = Size(beamW * 0.36f, 700f * k),
    )
    // Altar bertingkat
    drawOval(Color(0x44000000), topLeft = Offset(p.x - 90f * k, p.y - 14f * k), size = Size(180f * k, 40f * k))
    drawRect(Color(0xFF8E8A96), topLeft = Offset(p.x - 80f * k, p.y - 30f * k), size = Size(160f * k, 30f * k))
    drawRect(Color(0xFFB0ACB8), topLeft = Offset(p.x - 60f * k, p.y - 62f * k), size = Size(120f * k, 32f * k))
    drawRect(Color(0xFFCFCBD6), topLeft = Offset(p.x - 36f * k, p.y - 110f * k), size = Size(72f * k, 48f * k))
    drawRect(Color(0x55FFFFFF), topLeft = Offset(p.x - 36f * k, p.y - 110f * k), size = Size(72f * k, 6f * k))
    // Kristal melayang
    val bob = sin(t * 2f) * 8f * k
    val cy = p.y - 170f * k + bob
    drawPath(Path().apply { moveTo(p.x, cy - 46f * k); lineTo(p.x + 22f * k, cy); lineTo(p.x, cy + 34f * k); lineTo(p.x - 22f * k, cy); close() }, Color(0xFF4DD0E1))
    drawPath(Path().apply { moveTo(p.x, cy - 46f * k); lineTo(p.x + 22f * k, cy); lineTo(p.x, cy); close() }, Color(0xFFB2EBF2))
    drawCircle(Brush.radialGradient(listOf(Color(0x99E0F7FA), Color.Transparent), center = Offset(p.x, cy), radius = 70f * k), radius = 70f * k, center = Offset(p.x, cy))
    // Partikel naik
    for (i in 0 until 10) {
        val ph = (t * 0.45f + i / 10f) % 1f
        drawCircle(Color(0xFFE0F7FA).copy(alpha = 1f - ph), radius = 4f * k, center = Offset(p.x + sin(i * 2.3f + t) * 30f * k, p.y - 20f * k - ph * 700f * k))
    }
}

/** Bukit pasir-batu (besar) atau batu (kecil) di lantai arena. */
private fun DrawScope.drawArenaRock(k: FieldRegions.ArenaRock) {
    val rx = k.r
    val ry = k.r * FieldRegions.ArenaRock.FLAT
    val x = k.x
    val y = k.y
    drawOval(Color(0x44000000), topLeft = Offset(x - rx - 10f, y - ry * 0.3f), size = Size(rx * 2f + 20f, ry * 1.3f))
    if (k.hill) {
        // Bukit: gundukan bertingkat dengan puncak batu
        val h = rx * 0.55f
        drawPath(Path().apply {
            moveTo(x - rx, y + ry * 0.4f)
            cubicTo(x - rx * 0.8f, y - h, x + rx * 0.7f, y - h * 1.1f, x + rx, y + ry * 0.4f)
            close()
        }, Brush.verticalGradient(listOf(Color(0xFFC9A877), Color(0xFF9A7B52)), startY = y - h, endY = y + ry * 0.4f))
        drawPath(Path().apply {
            moveTo(x - rx * 0.55f, y - h * 0.25f)
            cubicTo(x - rx * 0.4f, y - h * 0.95f, x + rx * 0.35f, y - h, x + rx * 0.5f, y - h * 0.3f)
            close()
        }, Color(0xFFB38E5E))
        listOf(-0.2f to -0.8f, 0.15f to -0.95f, 0.3f to -0.7f).forEachIndexed { i, (fx, fy) ->
            val bx = x + rx * fx
            val by = y + h * fy
            val br = rx * (0.12f + i * 0.02f)
            drawOval(Color(0xFF8D8478), topLeft = Offset(bx - br, by - br * 0.7f), size = Size(br * 2f, br * 1.4f))
            drawOval(Color(0x33FFFFFF), topLeft = Offset(bx - br * 0.6f, by - br * 0.6f), size = Size(br, br * 0.5f))
        }
        for (i in 0 until 5) {
            val gx = x - rx * 0.7f + i * rx * 0.35f
            drawLine(Color(0xFF7C8F4A), Offset(gx, y + ry * 0.2f), Offset(gx + 6f, y + ry * 0.2f - 22f), strokeWidth = 4f)
        }
    } else {
        // Batu: bongkah bersudut dengan sisi terang & gelap
        val h = rx * 0.9f
        val path = Path().apply {
            moveTo(x - rx, y + ry * 0.3f)
            lineTo(x - rx * 0.8f, y - h * 0.5f)
            lineTo(x - rx * 0.25f, y - h)
            lineTo(x + rx * 0.45f, y - h * 0.85f)
            lineTo(x + rx, y - h * 0.2f)
            lineTo(x + rx * 0.9f, y + ry * 0.35f)
            close()
        }
        drawPath(path, Brush.linearGradient(listOf(Color(0xFFA7A29A), Color(0xFF6E6A63)), start = Offset(x - rx, y - h), end = Offset(x + rx, y + ry)))
        drawPath(Path().apply { moveTo(x - rx * 0.8f, y - h * 0.5f); lineTo(x - rx * 0.25f, y - h); lineTo(x + rx * 0.1f, y - h * 0.4f); close() }, Color(0x33FFFFFF))
        drawLine(Color(0x55000000), Offset(x - rx * 0.1f, y - h * 0.7f), Offset(x + rx * 0.2f, y), strokeWidth = 3f)
    }
}
