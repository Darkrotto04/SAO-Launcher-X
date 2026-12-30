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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Seni Floor 3 (Wilwatikta): pohon menara, air terjun bertingkat, lingkaran batu bulan,
 * menara es runtuh, jaring raksasa, benteng peri gelap, cakrawala per area dan
 * aula takhta akar Nerius di Labirin Akar.
 */

private val Ink3 = Color(0xFF1C1A16)

/** Warna noise tanah area Floor 3. */
internal fun groundTintF3(r: FieldRegion): GroundTint? = when (r.landmark) {
    Landmark.GLADE, Landmark.FALLS -> GroundTint(listOf(Color(0x30C5E1A5), Color(0x26204A18), Color(0x1F8BC34A), Color(0x1A1B3A12)), Color(0x55204A18), Color(0x55DCEDC8), Color(0x33504020))
    Landmark.MOOR -> GroundTint(listOf(Color(0x30C8D4F0), Color(0x26303A58), Color(0x1F9CA8C8), Color(0x1A202840)), Color(0x55404C70), Color(0x55E8EEFF), Color(0x33303850))
    Landmark.FROST -> GroundTint(listOf(Color(0x30FFFFFF), Color(0x26607890), Color(0x1FB8D8F0), Color(0x1A405870)), Color(0x55607890), Color(0x55FFFFFF), Color(0x33405060))
    Landmark.HOLLOW -> GroundTint(listOf(Color(0x2A80CBC4), Color(0x30101E1C), Color(0x1F3E6A60), Color(0x22081210)), Color(0x55102420), Color(0x5580CBC4), Color(0x33202A28))
    Landmark.ELFWOOD -> GroundTint(listOf(Color(0x30D1C4E9), Color(0x26301848), Color(0x1F9575CD), Color(0x1A1A0E30)), Color(0x55301848), Color(0x55E1D5F5), Color(0x33281838))
    else -> null
}

// ---------------------------------------------------------------------------
// Fitur tanah (di bawah objek)
// ---------------------------------------------------------------------------

internal fun DrawScope.drawGroundFeaturesF3(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    val r = engine.region
    val t = engine.time
    val hub = r.hub
    fun vis(x: Float, y: Float, rad: Float) = x + rad > left && x - rad < right && y + rad > top && y - rad < bottom
    when (r.landmark) {
        Landmark.GLADE -> {
            // Akar pohon menara merambat di tanah + genangan cahaya dari celah kanopi
            for (i in 0 until 10) {
                val a = i * 0.628f + 0.3f
                val len = 1400f + (i % 3) * 400f
                val end = Offset(hub.x + cos(a) * len, hub.y + sin(a) * len * 0.6f)
                if (!vis((hub.x + end.x) / 2f, (hub.y + end.y) / 2f, len)) continue
                val mid = Offset(hub.x + cos(a + 0.25f) * len * 0.5f, hub.y + sin(a + 0.25f) * len * 0.3f)
                val p = Path().apply { moveTo(hub.x, hub.y - 120f); quadraticTo(mid.x, mid.y, end.x, end.y) }
                drawPath(p, Color(0x553E2A1A), style = Stroke(70f, cap = StrokeCap.Round))
                drawPath(p, Color(0xFF5D4030), style = Stroke(46f, cap = StrokeCap.Round))
                drawPath(p, Color(0x338D6E50), style = Stroke(14f, cap = StrokeCap.Round))
            }
            listOf(Offset(-1800f, 600f), Offset(1500f, -900f), Offset(2200f, 1200f), Offset(-900f, -1400f), Offset(400f, 1600f)).forEach { o ->
                val p = hub + o
                if (!vis(p.x, p.y, 500f)) return@forEach
                val g = 0.6f + sin(t * 0.5f + o.x) * 0.2f
                drawOval(Brush.radialGradient(listOf(Color(0xFFFFF59D).copy(alpha = 0.35f * g), Color.Transparent), center = p, radius = 460f), topLeft = Offset(p.x - 460f, p.y - 230f), size = Size(920f, 460f))
            }
        }
        Landmark.FALLS -> {
            // Sungai dangkal dari kolam air terjun ke selatan, berbatu titian
            val pond = engine.pond ?: return
            val start = pond.first + Offset(0f, pond.second.y * 0.8f)
            val path = Path().apply {
                moveTo(start.x, start.y)
                cubicTo(start.x - 600f, start.y + 1600f, start.x + 900f, start.y + 3200f, start.x + 300f, r.h + 200f)
            }
            drawPath(path, Color(0x55203040), style = Stroke(560f, cap = StrokeCap.Round))
            drawPath(path, Brush.horizontalGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0288D1), Color(0xFF4FC3F7)), startX = start.x - 500f, endX = start.x + 500f), style = Stroke(480f, cap = StrokeCap.Round))
            drawPath(path, Color(0x55FFFFFF), style = Stroke(120f, cap = StrokeCap.Round, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(90f, 160f), -t * 160f)))
            // Batu titian melintasi sungai di jalur alun-alun
            for (i in -3..3) {
                val p = Offset(hub.x + 300f + i * 70f, hub.y + 420f + (i % 2) * 20f)
                if (vis(p.x, p.y, 60f)) drawOval(Color(0xFF8D8D86), topLeft = Offset(p.x - 30f, p.y - 16f), size = Size(60f, 32f))
            }
        }
        Landmark.MOOR -> {
            // Cahaya bulan di sekitar lingkaran batu + petak kabut perak
            val g = 0.6f + sin(t * 0.7f) * 0.15f
            if (vis(hub.x, hub.y, 1200f)) {
                drawOval(Brush.radialGradient(listOf(Color(0xFFE8EAF6).copy(alpha = 0.45f * g), Color.Transparent), center = hub, radius = 1100f), topLeft = Offset(hub.x - 1100f, hub.y - 600f), size = Size(2200f, 1200f))
                drawOval(Color(0xFFB0B8C8), topLeft = Offset(hub.x - 620f, hub.y - 320f), size = Size(1240f, 640f), style = Stroke(60f))
                drawOval(Color(0x55FFFFFF), topLeft = Offset(hub.x - 620f, hub.y - 320f), size = Size(1240f, 640f), style = Stroke(8f))
            }
            for (i in 0 until 7) {
                val p = Offset(r.w * (0.12f + (i * 0.13f) % 0.8f), r.h * (0.18f + (i * 0.29f) % 0.7f))
                if (vis(p.x, p.y, 700f)) drawOval(Brush.radialGradient(listOf(Color(0x40DDE4F5), Color.Transparent), center = p, radius = 650f), topLeft = Offset(p.x - 650f, p.y - 260f), size = Size(1300f, 520f))
            }
        }
        Landmark.FROST -> {
            // Danau beku berkilau + gundukan salju
            listOf(Offset(-1300f, 500f) to 700f, Offset(1500f, -600f) to 560f, Offset(600f, 1300f) to 420f).forEach { (o, rr) ->
                val p = hub + o
                if (!vis(p.x, p.y, rr * 1.2f)) return@forEach
                drawOval(Color(0xFF9EC5DE), topLeft = Offset(p.x - rr, p.y - rr * 0.45f), size = Size(rr * 2f, rr * 0.9f))
                drawOval(Brush.linearGradient(listOf(Color(0xFFE3F2FD), Color(0xFF90CAF9), Color(0xFFE1F5FE)), start = Offset(p.x - rr, p.y - rr * 0.4f), end = Offset(p.x + rr, p.y + rr * 0.4f)),
                    topLeft = Offset(p.x - rr * 0.94f, p.y - rr * 0.41f), size = Size(rr * 1.88f, rr * 0.82f))
                for (k in 0 until 4) drawLine(Color(0x88FFFFFF), Offset(p.x - rr * 0.6f + k * rr * 0.3f, p.y - rr * 0.2f), Offset(p.x - rr * 0.4f + k * rr * 0.3f, p.y + rr * 0.15f), strokeWidth = 3f)
                val sh = (sin(t * 1.5f + o.x) + 1f) / 2f
                drawCircle(Color.White.copy(alpha = sh * 0.8f), radius = 6f, center = Offset(p.x + rr * 0.3f, p.y - rr * 0.1f))
            }
        }
        Landmark.HOLLOW -> {
            // Lumut bercahaya & benang sutra di tanah
            for (i in 0 until 12) {
                val a = i * 0.52f
                val p = Offset(hub.x + cos(a) * (600f + (i % 4) * 520f), hub.y + sin(a) * (360f + (i % 3) * 300f))
                if (!vis(p.x, p.y, 300f)) continue
                val g = 0.5f + sin(t * 1.2f + i) * 0.3f
                drawOval(Brush.radialGradient(listOf(Color(0xFF64FFDA).copy(alpha = 0.28f * g), Color.Transparent), center = p, radius = 260f), topLeft = Offset(p.x - 260f, p.y - 120f), size = Size(520f, 240f))
                drawLine(Color(0x88ECEFF1), p, Offset(p.x + 400f, p.y - 120f), strokeWidth = 1.5f)
            }
        }
        Landmark.ELFWOOD -> {
            // Karpet bunga ungu + jalan batu bercahaya menuju benteng
            val keep = Offset(r.zones[2].fx * r.w, r.zones[2].fy * r.h)
            val dx = keep.x - hub.x; val dy = keep.y - hub.y
            val len = hypot(dx, dy)
            var d = 0f
            var i = 0
            while (d < len) {
                val p = Offset(hub.x + dx / len * d, hub.y + dy / len * d)
                if (vis(p.x, p.y, 80f)) {
                    drawOval(Color(0xFF5E4A78), topLeft = Offset(p.x - 46f, p.y - 22f), size = Size(92f, 44f))
                    val g = 0.5f + sin(t * 2f - i * 0.4f) * 0.4f
                    drawCircle(Color(0xFFE040FB).copy(alpha = 0.35f * g), radius = 10f, center = p)
                }
                d += 150f; i++
            }
            for (k in 0 until 9) {
                val p = Offset(hub.x + cos(k * 0.7f) * (700f + k * 180f), hub.y + sin(k * 0.7f) * (400f + k * 90f))
                if (vis(p.x, p.y, 320f)) drawOval(Color(0x449575CD), topLeft = Offset(p.x - 300f, p.y - 120f), size = Size(600f, 240f))
            }
        }
        else -> Unit
    }
}

// ---------------------------------------------------------------------------
// Landmark berdiri (diurut kedalaman)
// ---------------------------------------------------------------------------

internal fun landmarkPropsF3(engine: FieldEngine, near: (Float, Float, Float) -> Boolean, out: MutableList<Prop>) {
    val r = engine.region
    val t = engine.time
    val hub = r.hub
    when (r.landmark) {
        Landmark.GLADE -> {
            val tree = Offset(hub.x - 60f, hub.y - 200f)
            if (near(tree.x, tree.y, 900f)) out += Prop(tree.y) { drawTowerTree(tree, t) }
            listOf(Offset(420f, 160f), Offset(-480f, 220f)).forEach { o ->
                val p = hub + o
                if (near(p.x, p.y, 200f)) out += Prop(p.y) { drawElfTent(p, t) }
            }
        }
        Landmark.FALLS -> engine.pond?.let { (c, rr) ->
            val cliff = Offset(c.x, c.y - rr.y * 0.75f)
            if (near(cliff.x, cliff.y, 1600f)) out += Prop(cliff.y) { drawWaterfallCliff(cliff, rr.x * 1.1f, t) }
        }
        Landmark.MOOR -> if (near(hub.x, hub.y, 900f)) {
            // Batu di belakang diurut terpisah dari batu depan agar pemain bisa berjalan di tengah lingkaran
            for (i in 0 until 10) {
                val a = i * 0.6283f
                val p = Offset(hub.x + cos(a) * 560f, hub.y + sin(a) * 290f)
                out += Prop(p.y) { drawMoonstone(p, 1.5f, t, i) }
            }
            out += Prop(hub.y) { drawMoonAltar(hub, t) }
        }
        Landmark.FROST -> {
            val tower = Offset(r.zones[2].fx * r.w + 300f, r.zones[2].fy * r.h - 420f)
            if (near(tower.x, tower.y, 800f)) out += Prop(tower.y) { drawIceTower(tower, t) }
            listOf(Offset(-260f, -160f), Offset(300f, -220f), Offset(60f, 240f)).forEachIndexed { i, o ->
                val p = hub + o
                if (near(p.x, p.y, 200f)) out += Prop(p.y) { drawDecorF3(Decor(DecorType.ICE_SPIKE, p.x, p.y, 1.6f, i), t) }
            }
        }
        Landmark.HOLLOW -> {
            val web = Offset(hub.x + 80f, hub.y - 260f)
            if (near(web.x, web.y, 900f)) out += Prop(web.y) { drawGiantWeb(web, t) }
        }
        Landmark.ELFWOOD -> {
            val keep = Offset(r.zones[2].fx * r.w, r.zones[2].fy * r.h - 520f)
            if (near(keep.x, keep.y, 900f)) out += Prop(keep.y) { drawElfKeep(keep, t) }
            listOf(Offset(-300f, -140f), Offset(300f, -140f), Offset(-300f, 220f), Offset(300f, 220f)).forEach { o ->
                val p = hub + o
                if (near(p.x, p.y, 160f)) out += Prop(p.y) { drawElfLantern(p, t) }
            }
        }
        else -> Unit
    }
}

/** Pohon menara: batang raksasa berpintu, tangga melingkar, panggung kayu, lentera & kanopi luas. */
private fun DrawScope.drawTowerTree(p: Offset, t: Float) {
    val w = 300f
    val h = 1100f
    castShadow(p.x + 120f, p.y, 900f, 200f, 0.32f)
    // Akar penopang
    for (i in -3..3) {
        val root = Path().apply {
            moveTo(p.x + i * 40f, p.y - 160f)
            cubicTo(p.x + i * 70f, p.y - 60f, p.x + i * 110f, p.y - 10f, p.x + i * 140f, p.y + 20f)
        }
        drawPath(root, Color(0xFF3E2A1A), style = Stroke(46f, cap = StrokeCap.Round))
        drawPath(root, Color(0xFF6D4C30), style = Stroke(22f, cap = StrokeCap.Round))
    }
    val trunk = Path().apply {
        moveTo(p.x - w * 0.62f, p.y)
        cubicTo(p.x - w * 0.45f, p.y - h * 0.3f, p.x - w * 0.42f, p.y - h * 0.7f, p.x - w * 0.36f, p.y - h)
        lineTo(p.x + w * 0.36f, p.y - h)
        cubicTo(p.x + w * 0.42f, p.y - h * 0.7f, p.x + w * 0.45f, p.y - h * 0.3f, p.x + w * 0.62f, p.y)
        close()
    }
    drawPath(trunk, Brush.horizontalGradient(listOf(Color(0xFF8D6E50), Color(0xFF5D4030), Color(0xFF2E1E14)), startX = p.x - w * 0.6f, endX = p.x + w * 0.6f))
    for (i in 0 until 9) drawLine(Color(0x443E2A1A), Offset(p.x - w * 0.5f + i * w * 0.12f, p.y - 20f), Offset(p.x - w * 0.34f + i * w * 0.085f, p.y - h + 30f), strokeWidth = 4f)
    drawPath(trunk, Ink3.copy(alpha = 0.6f), style = Stroke(4f))
    // Pintu bercahaya
    drawArc(Color(0xFF2A1A10), 180f, 180f, true, topLeft = Offset(p.x - 50f, p.y - 190f), size = Size(100f, 120f))
    drawRect(Color(0xFF2A1A10), topLeft = Offset(p.x - 50f, p.y - 130f), size = Size(100f, 130f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0x00FFE082)), startY = p.y - 160f, endY = p.y), topLeft = Offset(p.x - 40f, p.y - 150f), size = Size(80f, 150f))
    // Tangga melingkar & panggung
    for (i in 0 until 10) {
        val yy = p.y - 220f - i * 70f
        val side = if (i % 2 == 0) -1f else 1f
        drawRect(Color(0xFF8D6E50), topLeft = Offset(p.x + side * w * 0.3f - 40f, yy), size = Size(80f, 16f))
        drawRect(Color(0x553E2A1A), topLeft = Offset(p.x + side * w * 0.3f - 40f, yy + 12f), size = Size(80f, 5f))
    }
    listOf(-1f to 0.55f, 1f to 0.75f).forEach { (side, f) ->
        val py = p.y - h * f
        drawRect(Color(0xFF795548), topLeft = Offset(p.x + side * w * 0.3f - (if (side < 0) 220f else 0f), py), size = Size(220f, 30f))
        drawRect(Color(0xFF4E342E), topLeft = Offset(p.x + side * w * 0.3f - (if (side < 0) 220f else 0f), py + 26f), size = Size(220f, 8f))
        for (k in 0 until 4) drawLine(Color(0xFF4E342E), Offset(p.x + side * (w * 0.3f + k * 60f), py), Offset(p.x + side * (w * 0.3f + k * 60f), py - 40f), strokeWidth = 4f)
        val lp = Offset(p.x + side * (w * 0.3f + 200f), py - 50f)
        val f2 = 0.8f + sin(t * 4f + side) * 0.2f
        drawCircle(Brush.radialGradient(listOf(Color(0xCCFFD54F), Color.Transparent), center = lp, radius = 60f * f2), radius = 60f * f2, center = lp)
        drawCircle(Color(0xFFFFF59D), radius = 10f, center = lp)
    }
    // Kanopi luas berlapis
    val c = Offset(p.x, p.y - h - 80f)
    val sway = sin(t * 0.4f) * 10f
    listOf(Triple(-420f, 120f, 300f), Triple(420f, 110f, 290f), Triple(0f, -40f, 380f), Triple(-230f, -150f, 240f), Triple(240f, -160f, 240f), Triple(0f, 170f, 260f)).forEach { (dx, dy, rr) ->
        val cc = Offset(c.x + dx + sway, c.y + dy)
        drawOval(Brush.radialGradient(listOf(Color(0xFF7CB342), Color(0xFF33691E), Color(0xFF1B3A12)), center = Offset(cc.x - rr * 0.3f, cc.y - rr * 0.35f), radius = rr * 1.3f),
            topLeft = Offset(cc.x - rr, cc.y - rr * 0.72f), size = Size(rr * 2f, rr * 1.44f))
        drawOval(Ink3.copy(alpha = 0.35f), topLeft = Offset(cc.x - rr, cc.y - rr * 0.72f), size = Size(rr * 2f, rr * 1.44f), style = Stroke(3f))
    }
    // Berkas cahaya turun
    if (Gfx.quality >= 1) for (i in 0 until 3) {
        val x0 = c.x - 300f + i * 300f
        drawPath(Path().apply { moveTo(x0, c.y + 150f); lineTo(x0 + 60f, c.y + 150f); lineTo(x0 + 160f, p.y); lineTo(x0 + 40f, p.y); close() },
            Brush.verticalGradient(listOf(Color(0x33FFF59D), Color(0x00FFF59D)), startY = c.y + 150f, endY = p.y))
    }
}

private fun DrawScope.drawElfTent(p: Offset, t: Float) {
    castShadow(p.x + 20f, p.y, 220f, 50f, 0.26f)
    val tent = Path().apply { moveTo(p.x - 110f, p.y); lineTo(p.x, p.y - 150f); lineTo(p.x + 110f, p.y); close() }
    drawPath(tent, Brush.horizontalGradient(listOf(Color(0xFFA5D6A7), Color(0xFF2E7D32)), startX = p.x - 110f, endX = p.x + 110f))
    drawPath(Path().apply { moveTo(p.x - 26f, p.y); lineTo(p.x, p.y - 80f); lineTo(p.x + 26f, p.y); close() }, Color(0xFF1B3A12))
    drawPath(tent, Ink3.copy(alpha = 0.5f), style = Stroke(3f))
    drawLine(Color(0xFF5D4030), Offset(p.x, p.y - 150f), Offset(p.x, p.y - 190f), strokeWidth = 4f)
    val wave = sin(t * 3f + p.x) * 6f
    drawPath(Path().apply { moveTo(p.x, p.y - 190f); lineTo(p.x + 40f, p.y - 182f + wave); lineTo(p.x, p.y - 172f); close() }, Color(0xFFFFD54F))
}

/** Tebing air terjun: dinding batu bertingkat, 3 aliran deras, kabut percikan & pelangi. */
private fun DrawScope.drawWaterfallCliff(c: Offset, halfW: Float, t: Float) {
    val h = 820f
    val top = c.y - h
    val rock = Path().apply {
        moveTo(c.x - halfW, c.y)
        lineTo(c.x - halfW * 0.95f, top + h * 0.4f); lineTo(c.x - halfW * 0.8f, top + h * 0.15f); lineTo(c.x - halfW * 0.5f, top)
        lineTo(c.x + halfW * 0.5f, top); lineTo(c.x + halfW * 0.82f, top + h * 0.18f); lineTo(c.x + halfW * 0.96f, top + h * 0.45f); lineTo(c.x + halfW, c.y)
        close()
    }
    drawPath(rock, Brush.verticalGradient(listOf(Color(0xFF90A4AE), Color(0xFF546E7A), Color(0xFF263238)), startY = top, endY = c.y))
    // Teras / strata
    for (i in 1 until 6) {
        val yy = top + h * i / 6f
        drawLine(Color(0x33000000), Offset(c.x - halfW * 0.9f, yy), Offset(c.x + halfW * 0.9f, yy + 10f), strokeWidth = 10f)
        drawLine(Color(0x22FFFFFF), Offset(c.x - halfW * 0.9f, yy - 8f), Offset(c.x + halfW * 0.9f, yy + 2f), strokeWidth = 4f)
    }
    // Lumut & pakis di tebing
    for (i in 0 until 8) {
        val px = c.x - halfW * 0.8f + i * halfW * 0.23f
        drawOval(Color(0xAA558B2F), topLeft = Offset(px, top + h * (0.2f + (i % 3) * 0.2f)), size = Size(90f, 34f))
    }
    drawPath(rock, Ink3.copy(alpha = 0.5f), style = Stroke(4f))
    // Aliran air
    listOf(-0.45f to 150f, 0f to 240f, 0.45f to 130f).forEach { (fx, w) ->
        val x = c.x + halfW * fx
        drawRect(Brush.horizontalGradient(listOf(Color(0xCCB3E5FC), Color(0xFFE1F5FE), Color(0xCC4FC3F7)), startX = x - w / 2f, endX = x + w / 2f), topLeft = Offset(x - w / 2f, top - 10f), size = Size(w, h + 10f))
        var yy = top + ((t * 260f) % 80f)
        while (yy < c.y) {
            drawLine(Color.White.copy(alpha = 0.6f), Offset(x - w * 0.3f, yy), Offset(x - w * 0.3f, yy + 36f), strokeWidth = 4f)
            drawLine(Color.White.copy(alpha = 0.45f), Offset(x + w * 0.2f, yy + 30f), Offset(x + w * 0.2f, yy + 60f), strokeWidth = 3f)
            yy += 80f
        }
        // Buih di kaki air terjun
        for (k in 0 until 5) {
            val ph = ((t * 0.8f + k / 5f) % 1f)
            drawOval(Color.White.copy(alpha = 0.6f * (1f - ph)), topLeft = Offset(x - w * (0.6f + ph * 0.6f), c.y - 30f - ph * 20f), size = Size(w * (1.2f + ph * 1.2f), 60f + ph * 30f))
        }
    }
    // Pelangi di kabut
    if (Gfx.quality >= 1) {
        val rc = Offset(c.x, c.y + 40f)
        listOf(Color(0x33FF5252), Color(0x33FFEB3B), Color(0x3369F0AE), Color(0x3340C4FF), Color(0x33B388FF)).forEachIndexed { i, col ->
            val rr = halfW * 0.9f - i * 26f
            drawArc(col, 200f, 140f, false, topLeft = Offset(rc.x - rr, rc.y - rr * 0.8f), size = Size(rr * 2f, rr * 1.6f), style = Stroke(24f))
        }
    }
}

/** Batu bulan berdiri dengan rune bercahaya. */
private fun DrawScope.drawMoonstone(p: Offset, k: Float, t: Float, i: Int) {
    castShadow(p.x + 10f * k, p.y, 70f * k, 20f * k, 0.25f)
    val h = (130f + (i % 3) * 30f) * k
    val w = 34f * k
    val stone = Path().apply {
        moveTo(p.x - w, p.y); lineTo(p.x - w * 0.8f, p.y - h * 0.9f); quadraticTo(p.x, p.y - h * 1.08f, p.x + w * 0.8f, p.y - h * 0.9f); lineTo(p.x + w, p.y); close()
    }
    drawPath(stone, Brush.horizontalGradient(listOf(Color(0xFFE8EAF6), Color(0xFF9FA8DA), Color(0xFF3F4A7A)), startX = p.x - w, endX = p.x + w))
    drawPath(stone, Ink3.copy(alpha = 0.5f), style = Stroke(2.5f))
    val g = 0.5f + sin(t * 1.6f + i) * 0.4f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF8C9EFF).copy(alpha = g * 0.6f), Color.Transparent), center = Offset(p.x, p.y - h * 0.55f), radius = 40f * k), radius = 40f * k, center = Offset(p.x, p.y - h * 0.55f))
    drawLine(Color(0xFFC5CAE9).copy(alpha = g), Offset(p.x, p.y - h * 0.75f), Offset(p.x, p.y - h * 0.35f), strokeWidth = 3f)
    drawLine(Color(0xFFC5CAE9).copy(alpha = g), Offset(p.x - 10f * k, p.y - h * 0.6f), Offset(p.x + 10f * k, p.y - h * 0.5f), strokeWidth = 3f)
    drawOval(Color(0x66558B2F), topLeft = Offset(p.x - w, p.y - 14f * k), size = Size(w * 2f, 16f * k))
}

/** Altar batu bulan di pusat lingkaran: piringan bercahaya & bulan sabit melayang. */
private fun DrawScope.drawMoonAltar(c: Offset, t: Float) {
    castShadow(c.x, c.y, 220f, 60f, 0.26f)
    drawOval(Color(0xFF5C6BC0), topLeft = Offset(c.x - 110f, c.y - 40f), size = Size(220f, 70f))
    drawOval(Color(0xFFC5CAE9), topLeft = Offset(c.x - 100f, c.y - 50f), size = Size(200f, 60f))
    val g = 0.6f + sin(t * 1.2f) * 0.3f
    drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = g), Color(0x008C9EFF)), center = Offset(c.x, c.y - 20f), radius = 120f), topLeft = Offset(c.x - 120f, c.y - 60f), size = Size(240f, 80f))
    val mc = Offset(c.x, c.y - 190f + sin(t * 1.1f) * 12f)
    drawCircle(Brush.radialGradient(listOf(Color(0x88E8EAF6), Color.Transparent), center = mc, radius = 130f), radius = 130f, center = mc)
    drawCircle(Color(0xFFF5F5FF), radius = 46f, center = mc)
    drawCircle(Color(0xFF3F4A7A), radius = 40f, center = Offset(mc.x + 20f, mc.y - 8f))
    drawLine(Color(0x66E8EAF6), Offset(mc.x, mc.y + 50f), Offset(c.x, c.y - 30f), strokeWidth = 8f)
}

/** Menara es runtuh: badan kristal biru, puncak patah, serpihan melayang. */
private fun DrawScope.drawIceTower(p: Offset, t: Float) {
    castShadow(p.x + 60f, p.y, 460f, 100f, 0.28f)
    val w = 170f; val h = 760f
    val body = Path().apply {
        moveTo(p.x - w, p.y); lineTo(p.x - w * 0.8f, p.y - h * 0.8f); lineTo(p.x - w * 0.4f, p.y - h * 0.86f); lineTo(p.x - w * 0.1f, p.y - h)
        lineTo(p.x + w * 0.3f, p.y - h * 0.78f); lineTo(p.x + w * 0.8f, p.y - h * 0.74f); lineTo(p.x + w, p.y); close()
    }
    drawPath(body, Brush.horizontalGradient(listOf(Color(0xFFE1F5FE), Color(0xFF81D4FA), Color(0xFF0277BD)), startX = p.x - w, endX = p.x + w))
    for (i in 1 until 6) drawLine(Color(0x55FFFFFF), Offset(p.x - w * 0.9f, p.y - h * i / 7f), Offset(p.x + w * 0.9f, p.y - h * i / 7f - 20f), strokeWidth = 4f)
    // Jendela
    for (i in 0 until 3) {
        val wy = p.y - 200f - i * 170f
        drawArc(Color(0xFF01579B), 180f, 180f, true, topLeft = Offset(p.x - 30f, wy - 40f), size = Size(60f, 60f))
        drawRect(Color(0xFF01579B), topLeft = Offset(p.x - 30f, wy - 10f), size = Size(60f, 50f))
        drawRect(Color(0x6680DEEA), topLeft = Offset(p.x - 22f, wy - 4f), size = Size(44f, 40f))
    }
    drawPath(body, Ink3.copy(alpha = 0.4f), style = Stroke(3f))
    // Serpihan melayang di atas puncak patah
    for (i in 0 until 5) {
        val a = t * 0.6f + i * 1.25f
        val sp = Offset(p.x + cos(a) * 120f, p.y - h - 80f + sin(a * 1.3f) * 40f)
        drawPath(Path().apply { moveTo(sp.x, sp.y - 26f); lineTo(sp.x + 12f, sp.y); lineTo(sp.x, sp.y + 26f); lineTo(sp.x - 12f, sp.y); close() }, Color(0xCCB3E5FC))
    }
    drawCircle(Brush.radialGradient(listOf(Color(0x5580DEEA), Color.Transparent), center = Offset(p.x, p.y - h), radius = 260f), radius = 260f, center = Offset(p.x, p.y - h))
}

/** Jaring raksasa di antara dua pohon mati dengan kepompong menggantung. */
private fun DrawScope.drawGiantWeb(c: Offset, t: Float) {
    val r = 380f
    listOf(-1f, 1f).forEach { s ->
        val tx = c.x + s * (r + 60f)
        drawLine(Color(0xFF3E3A30), Offset(tx, c.y + 300f), Offset(tx + s * 10f, c.y - r - 120f), strokeWidth = 40f, cap = StrokeCap.Round)
        drawLine(Color(0xFF3E3A30), Offset(tx, c.y - r * 0.5f), Offset(tx + s * 120f, c.y - r - 60f), strokeWidth = 16f, cap = StrokeCap.Round)
    }
    val center = Offset(c.x, c.y - r * 0.4f)
    val sway = sin(t * 0.8f) * 6f
    for (i in 0 until 12) {
        val a = i * 0.5236f
        drawLine(Color(0xAAECEFF1), center, Offset(center.x + cos(a) * r + sway, center.y + sin(a) * r * 0.9f), strokeWidth = 2.5f)
    }
    for (k in 1..6) {
        val rr = r * k / 6f
        val path = Path()
        for (i in 0..12) {
            val a = i * 0.5236f
            val pt = Offset(center.x + cos(a) * rr + sway * k / 6f, center.y + sin(a) * rr * 0.9f)
            if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        }
        drawPath(path, Color(0x99ECEFF1), style = Stroke(1.8f))
    }
    // Embun berkilau
    for (i in 0 until 8) {
        val a = i * 0.8f + 0.3f
        val g = (sin(t * 2f + i) + 1f) / 2f
        drawCircle(Color.White.copy(alpha = 0.4f + g * 0.6f), radius = 4f, center = Offset(center.x + cos(a) * r * (0.3f + (i % 3) * 0.2f), center.y + sin(a) * r * 0.5f))
    }
    // Kepompong
    listOf(-0.5f, 0.15f, 0.6f).forEachIndexed { i, fx ->
        val cp = Offset(center.x + r * fx, center.y + r * (0.55f + i * 0.1f) + sin(t + i) * 6f)
        drawLine(Color(0xAAECEFF1), Offset(cp.x, center.y + r * 0.2f), cp, strokeWidth = 2f)
        drawOval(Brush.verticalGradient(listOf(Color(0xFFF5F5F5), Color(0xFFB0BEC5)), startY = cp.y - 40f, endY = cp.y + 40f), topLeft = Offset(cp.x - 22f, cp.y - 40f), size = Size(44f, 80f))
        for (k in 0 until 4) drawLine(Color(0x66607D8B), Offset(cp.x - 20f, cp.y - 28f + k * 18f), Offset(cp.x + 20f, cp.y - 22f + k * 18f), strokeWidth = 2f)
    }
}

/** Benteng peri gelap: gerbang lengkung ungu, dua menara runcing, lentera & panji. */
private fun DrawScope.drawElfKeep(p: Offset, t: Float) {
    castShadow(p.x + 80f, p.y, 1000f, 160f, 0.3f)
    val w = 560f; val h = 300f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF5E4A78), Color(0xFF2A1E3A)), startY = p.y - h, endY = p.y), topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h))
    var bx = p.x - w / 2f
    while (bx < p.x + w / 2f) { drawRect(Color(0xFF4A3A60), topLeft = Offset(bx, p.y - h - 30f), size = Size(40f, 30f)); bx += 70f }
    // Gerbang
    drawArc(Color(0xFF120A1C), 180f, 180f, true, topLeft = Offset(p.x - 90f, p.y - 230f), size = Size(180f, 160f))
    drawRect(Color(0xFF120A1C), topLeft = Offset(p.x - 90f, p.y - 150f), size = Size(180f, 150f))
    val g = 0.5f + sin(t * 1.5f) * 0.3f
    drawRect(Brush.verticalGradient(listOf(Color(0xFFE040FB).copy(alpha = 0.4f * g), Color.Transparent), startY = p.y - 220f, endY = p.y), topLeft = Offset(p.x - 80f, p.y - 220f), size = Size(160f, 220f))
    // Menara runcing
    listOf(-1f, 1f).forEach { s ->
        val tx = p.x + s * (w / 2f + 40f)
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF6A5490), Color(0xFF2A1E3A)), startX = tx - 70f, endX = tx + 70f), topLeft = Offset(tx - 70f, p.y - h - 260f), size = Size(140f, h + 260f))
        drawPath(Path().apply { moveTo(tx - 90f, p.y - h - 260f); lineTo(tx, p.y - h - 520f); lineTo(tx + 90f, p.y - h - 260f); close() }, Brush.verticalGradient(listOf(Color(0xFFB388FF), Color(0xFF4A148C)), startY = p.y - h - 520f, endY = p.y - h - 260f))
        drawRect(Color(0xFFE040FB).copy(alpha = g), topLeft = Offset(tx - 14f, p.y - h - 180f), size = Size(28f, 50f))
        drawRect(Color(0xFF4A148C), topLeft = Offset(tx + s * 70f - (if (s > 0) 0f else 60f), p.y - h - 120f), size = Size(60f, 130f))
        drawPath(Path().apply { moveTo(tx + s * 70f - (if (s > 0) 0f else 60f), p.y - h + 10f); lineTo(tx + s * 70f + (if (s > 0) 30f else -30f), p.y - h + 40f); lineTo(tx + s * 70f + (if (s > 0) 60f else 0f), p.y - h + 10f); close() }, Color(0xFF4A148C))
    }
    drawRect(Ink3.copy(alpha = 0.5f), topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h), style = Stroke(3f))
}

private fun DrawScope.drawElfLantern(p: Offset, t: Float) {
    drawLine(Color(0xFF2A1E3A), p, Offset(p.x, p.y - 150f), strokeWidth = 8f)
    drawLine(Color(0xFF2A1E3A), Offset(p.x, p.y - 150f), Offset(p.x + 34f, p.y - 160f), strokeWidth = 5f)
    val g = 0.7f + sin(t * 3f + p.x) * 0.3f
    val lp = Offset(p.x + 34f, p.y - 130f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE040FB).copy(alpha = 0.6f * g), Color.Transparent), center = lp, radius = 70f), radius = 70f, center = lp)
    drawPath(Path().apply { moveTo(lp.x, lp.y - 24f); lineTo(lp.x + 14f, lp.y); lineTo(lp.x, lp.y + 24f); lineTo(lp.x - 14f, lp.y); close() }, Color(0xFFEA80FC))
}

// ---------------------------------------------------------------------------
// Dekorasi Floor 3
// ---------------------------------------------------------------------------

internal fun DrawScope.drawDecorF3(d: Decor, time: Float) {
    val k = d.size
    val x = d.x
    val y = d.y
    when (d.type) {
        DecorType.GIANT_TREE -> {
            castShadow(x + 60f * k, y, 420f * k, 90f * k, 0.3f)
            val w = 90f * k; val h = 520f * k
            for (i in -2..2) drawLine(Color(0xFF4E3424), Offset(x + i * 16f * k, y - 60f * k), Offset(x + i * 50f * k, y + 6f), strokeWidth = 18f * k, cap = StrokeCap.Round)
            val trunk = Path().apply {
                moveTo(x - w, y); cubicTo(x - w * 0.7f, y - h * 0.4f, x - w * 0.6f, y - h * 0.8f, x - w * 0.5f, y - h)
                lineTo(x + w * 0.5f, y - h); cubicTo(x + w * 0.6f, y - h * 0.8f, x + w * 0.7f, y - h * 0.4f, x + w, y); close()
            }
            drawPath(trunk, Brush.horizontalGradient(listOf(Color(0xFF8D6E50), Color(0xFF5D4030), Color(0xFF2E1E14)), startX = x - w, endX = x + w))
            for (i in 0 until 5) drawLine(Color(0x443E2A1A), Offset(x - w * 0.7f + i * w * 0.35f, y - 10f), Offset(x - w * 0.4f + i * w * 0.2f, y - h + 20f), strokeWidth = 3f)
            val purple = d.variant % 2 == 1 && k < 1f
            val sway = sin(time * 0.5f + x * 0.001f) * 6f
            listOf(Triple(-110f, 40f, 130f), Triple(110f, 30f, 125f), Triple(0f, -50f, 160f)).forEach { (dx, dy, rr) ->
                val cc = Offset(x + dx * k + sway, y - h + dy * k)
                val leaf = if (purple) Color(0xFF7E57C2) else Color(0xFF558B2F)
                drawOval(Brush.radialGradient(listOf(lerp(leaf, Color.White, 0.2f), leaf, lerp(leaf, Color.Black, 0.55f)), center = Offset(cc.x - rr * 0.3f * k, cc.y - rr * 0.3f * k), radius = rr * 1.3f * k),
                    topLeft = Offset(cc.x - rr * k, cc.y - rr * 0.7f * k), size = Size(rr * 2f * k, rr * 1.4f * k))
            }
        }
        DecorType.GLOWSHROOM -> {
            val col = when (d.variant % 3) { 0 -> Color(0xFF4FC3F7); 1 -> Color(0xFFB388FF); else -> Color(0xFF69F0AE) }
            val g = 0.6f + sin(time * 1.8f + x * 0.01f) * 0.3f
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.4f * g), Color.Transparent), center = Offset(x, y - 20f * k), radius = 70f * k), radius = 70f * k, center = Offset(x, y - 20f * k))
            listOf(Triple(-14f, 30f, 16f), Triple(8f, 44f, 22f), Triple(22f, 22f, 12f)).forEach { (dx, h, r) ->
                val bx = x + dx * k
                drawLine(Color(0xFFE0E0D0), Offset(bx, y), Offset(bx, y - h * k), strokeWidth = 5f * k, cap = StrokeCap.Round)
                drawArc(Brush.radialGradient(listOf(Color.White, col), center = Offset(bx, y - h * k - 4f * k), radius = r * k), 180f, 180f, true, topLeft = Offset(bx - r * k, y - h * k - r * 0.7f * k), size = Size(r * 2f * k, r * 1.4f * k))
                drawCircle(Color.White.copy(alpha = 0.8f), radius = 2f * k, center = Offset(bx - r * 0.3f * k, y - h * k - r * 0.3f * k))
            }
        }
        DecorType.MOONSTONE -> drawMoonstone(Offset(x, y), k, time, d.variant)
        DecorType.ICE_SPIKE -> {
            castShadow(x, y, 80f * k, 22f * k, 0.22f)
            val g = 0.7f + sin(time * 1.5f + x * 0.01f) * 0.2f
            listOf(Triple(-18f, 70f, -0.25f), Triple(2f, 110f, 0.02f), Triple(22f, 60f, 0.3f), Triple(-34f, 38f, -0.5f)).forEach { (dx, h, lean) ->
                val bx = x + dx * k; val tip = Offset(bx + lean * h * k, y - h * k)
                val pth = Path().apply { moveTo(bx - 12f * k, y); lineTo(tip.x, tip.y); lineTo(bx + 12f * k, y); close() }
                drawPath(pth, Brush.linearGradient(listOf(Color.White, Color(0xFFB3E5FC), Color(0xFF4FC3F7).copy(alpha = g)), start = tip, end = Offset(bx, y)))
                drawLine(Color.White.copy(alpha = 0.8f), Offset(bx - 4f * k, y - 4f), Offset(tip.x - 1f, tip.y + 8f), strokeWidth = 2f)
                drawPath(pth, Color(0xFF0277BD).copy(alpha = 0.6f), style = Stroke(1.5f))
            }
        }
        DecorType.WEB -> {
            val r = 90f * k
            val c = Offset(x, y - 10f)
            for (i in 0 until 8) { val a = i * 0.785f; drawLine(Color(0x99ECEFF1), c, Offset(c.x + cos(a) * r, c.y + sin(a) * r * 0.5f), strokeWidth = 1.5f) }
            for (kk in 1..3) drawOval(Color(0x77ECEFF1), topLeft = Offset(c.x - r * kk / 3f, c.y - r * kk / 6f), size = Size(r * kk * 2f / 3f, r * kk / 3f), style = Stroke(1.2f))
        }
        DecorType.FERN -> {
            val wind = sin(time * 1.1f + x * 0.004f) * 4f
            for (i in 0 until 5) {
                val a = -2.4f + i * 0.45f
                val len = (40f + (i % 2) * 14f) * k
                val tip = Offset(x + cos(a) * len + wind, y + sin(a) * len * 0.8f)
                drawLine(Color(0xFF2E7D32), Offset(x, y), tip, strokeWidth = 3f, cap = StrokeCap.Round)
                for (j in 1..4) {
                    val f = j / 5f
                    val bp = Offset(x + (tip.x - x) * f, y + (tip.y - y) * f)
                    drawLine(Color(0xFF66BB6A), bp, Offset(bp.x - 6f * k, bp.y - 6f * k), strokeWidth = 2f)
                    drawLine(Color(0xFF66BB6A), bp, Offset(bp.x + 6f * k, bp.y - 6f * k), strokeWidth = 2f)
                }
            }
        }
        else -> Unit
    }
}

// ---------------------------------------------------------------------------
// Batas dunia Floor 3: langit per area, siluet pohon menara / puncak es / bulan
// ---------------------------------------------------------------------------

internal fun DrawScope.drawBordersFloor3(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float, hash: (Int, Int) -> Int) {
    val w = engine.worldW
    val h = engine.worldH
    val lm = engine.region.landmark
    val frost = lm == Landmark.FROST
    val night = lm == Landmark.MOOR || lm == Landmark.HOLLOW
    val purple = lm == Landmark.ELFWOOD
    val out = when { frost -> Color(0xFFC8D8E8); night -> Color(0xFF1E2638); purple -> Color(0xFF2A1E3A); else -> Color(0xFF1E3A1E) }
    drawRect(out, topLeft = Offset(-600f, h), size = Size(w + 1200f, 600f))
    drawRect(out, topLeft = Offset(-600f, -200f), size = Size(600f, h + 200f))
    drawRect(out, topLeft = Offset(w, -200f), size = Size(600f, h + 200f))
    if (top < 150f) {
        val sky = when {
            frost -> listOf(Color(0xFFA8C8E8), Color(0xFFF0F6FF))
            night -> listOf(Color(0xFF0E1428), Color(0xFF3A4A78))
            purple -> listOf(Color(0xFF2A1848), Color(0xFF9A7AC8))
            else -> listOf(Color(0xFF6FB0A8), Color(0xFFE0F2E0))
        }
        drawRect(Brush.verticalGradient(sky, startY = -900f, endY = 0f), topLeft = Offset(-600f, -900f), size = Size(w + 1200f, 900f))
        if (night) {
            // Bulan & bintang
            val mc = Offset(w * 0.7f, -560f)
            drawCircle(Brush.radialGradient(listOf(Color(0x88E8EAF6), Color.Transparent), center = mc, radius = 380f), radius = 380f, center = mc)
            drawCircle(Color(0xFFF5F5FF), radius = 120f, center = mc)
            drawCircle(Color(0x22303A58), radius = 30f, center = Offset(mc.x - 30f, mc.y - 20f))
            for (i in 0 until 60) {
                val hh = hash(i, 91)
                val sx = -600f + (hh % 10000) / 10000f * (w + 1200f)
                if (sx < left - 50f || sx > right + 50f) continue
                val tw = (sin(engine.time * 2f + i) + 1f) / 2f
                drawCircle(Color.White.copy(alpha = 0.3f + tw * 0.6f), radius = 2f + (hh % 3), center = Offset(sx, -880f + (hh / 10000 % 700)))
            }
        }
        listOf(Triple(0.6f, 0, 420f), Triple(1f, 1, 560f)).forEach { (k, layer, step) ->
            val col = when {
                frost -> if (layer == 0) Color(0xFF9AB4CC) else Color(0xFF6E8AA8)
                night -> if (layer == 0) Color(0xFF2A3658) else Color(0xFF182038)
                purple -> if (layer == 0) Color(0xFF5E3E8A) else Color(0xFF34204E)
                else -> if (layer == 0) Color(0xFF3E7A5A) else Color(0xFF1E4A2E)
            }
            var x = -600f + layer * 180f
            var i = 0
            while (x < w + 600f) {
                val hh = hash(i, layer + 41)
                val peak = (220f + (hh % 260)) * k + 60f
                if (x + step > left - 400f && x - step < right + 400f) {
                    if (frost) {
                        val p = Path().apply { moveTo(x - step * 0.7f, 20f); lineTo(x, -peak); lineTo(x + step * 0.7f, 20f); close() }
                        drawPath(p, col)
                        drawPath(Path().apply { moveTo(x - step * 0.22f, -peak * 0.68f); lineTo(x, -peak); lineTo(x + step * 0.22f, -peak * 0.68f); close() }, Color.White)
                    } else {
                        // Siluet pohon menara: batang tinggi + kanopi bulat
                        drawRect(col, topLeft = Offset(x - 26f * k, -peak), size = Size(52f * k, peak + 20f))
                        drawOval(col, topLeft = Offset(x - step * 0.45f, -peak - step * 0.3f), size = Size(step * 0.9f, step * 0.5f))
                        drawOval(col, topLeft = Offset(x - step * 0.3f, -peak - step * 0.45f), size = Size(step * 0.6f, step * 0.4f))
                    }
                }
                x += step * 0.95f
                i++
            }
        }
        drawRect(Brush.verticalGradient(listOf(out, Color.Transparent), startY = 0f, endY = 140f), topLeft = Offset(-600f, 0f), size = Size(w + 1200f, 140f))
    }
    // Tepi: deretan batang pohon menara (atau tebing es)
    fun row(x0: Float, y0: Float, x1: Float, y1: Float, seed: Int) {
        val n = (hypot(x1 - x0, y1 - y0) / 140f).toInt()
        for (i in 0..n) {
            val tt = i / n.toFloat().coerceAtLeast(1f)
            val hh = hash(i, seed)
            val px = x0 + (x1 - x0) * tt + (hh % 60) - 30f
            val py = y0 + (y1 - y0) * tt + ((hh / 60) % 50) - 25f
            if (px !in left - 200f..right + 200f || py !in top - 80f..bottom + 600f) continue
            val k = 1f + (hh % 50) / 100f
            if (frost) {
                drawPath(Path().apply { moveTo(px - 60f * k, py); lineTo(px - 10f * k, py - 260f * k); lineTo(px + 50f * k, py); close() }, Brush.horizontalGradient(listOf(Color(0xFFE3F2FD), Color(0xFF6E8AA8)), startX = px - 60f * k, endX = px + 50f * k))
            } else {
                val trunkC = if (purple) Color(0xFF3A2850) else Color(0xFF3E2A1A)
                drawRect(Brush.horizontalGradient(listOf(lerp(trunkC, Color.White, 0.2f), trunkC), startX = px - 34f * k, endX = px + 34f * k), topLeft = Offset(px - 34f * k, py - 420f * k), size = Size(68f * k, 420f * k))
                drawOval(if (purple) Color(0xFF4A2E6A) else Color(0xFF1E4A22), topLeft = Offset(px - 120f * k, py - 520f * k), size = Size(240f * k, 160f * k))
            }
        }
    }
    row(-70f, 80f, -70f, h, 23)
    row(w + 70f, 80f, w + 70f, h, 25)
    row(0f, h + 90f, w, h + 90f, 27)
}

// ---------------------------------------------------------------------------
// Aula takhta akar Nerius (ruang utara Labirin Akar)
// ---------------------------------------------------------------------------

internal fun DrawScope.drawRootThroneHall(engine: FieldEngine) {
    val room = Dungeon.bossRoom
    val c = Dungeon.bossAt
    val t = engine.time
    val boss = engine.monsters.firstOrNull { it.isFinal }
    val phase = boss?.takeIf { it.alive }?.phase ?: 1
    val col = when (phase) { 1 -> Color(0xFF76FF03); 2 -> Color(0xFFFFB300); 3 -> Color(0xFFFF1744); else -> Color(0xFFD500F9) }
    // Lantai tanah gelap berlumut
    drawRect(Color(0x66101A0C), topLeft = room.topLeft, size = room.size)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2E3A1E), Color(0xFF1A2210)), startY = room.top, endY = room.bottom), topLeft = Offset(c.x - 230f, room.top + 120f), size = Size(460f, room.height - 120f))
    // Lingkaran rune hijau-ungu
    val g = 0.55f + sin(t * 1.6f) * 0.25f
    drawOval(Brush.radialGradient(listOf(col.copy(alpha = 0.4f * g), Color.Transparent), center = c, radius = 980f), topLeft = Offset(c.x - 980f, c.y - 460f), size = Size(1960f, 920f))
    listOf(880f, 690f, 500f).forEachIndexed { i, r ->
        drawOval(col.copy(alpha = 0.6f - i * 0.15f), topLeft = Offset(c.x - r, c.y - r * 0.45f), size = Size(r * 2f, r * 0.9f), style = Stroke(8f - i * 2f))
    }
    rotate(-t * 10f, pivot = c) {
        for (i in 0 until 16) {
            val a = i / 16f * 6.283f
            val p = Offset(c.x + cos(a) * 790f, c.y + sin(a) * 356f)
            drawCircle(col.copy(alpha = 0.8f), radius = 12f, center = p)
        }
    }
    // Akar raksasa memancar dari pusat
    for (i in 0 until 12) {
        val a = i * 0.5236f + 0.15f
        val len = 620f + (i % 3) * 180f
        val mid = Offset(c.x + cos(a + 0.2f) * len * 0.5f, c.y + sin(a + 0.2f) * len * 0.22f)
        val end = Offset(c.x + cos(a) * len, c.y + sin(a) * len * 0.45f)
        val p = Path().apply { moveTo(c.x, c.y); quadraticTo(mid.x, mid.y, end.x, end.y) }
        drawPath(p, Color(0xFF1E140C), style = Stroke(48f, cap = StrokeCap.Round))
        drawPath(p, Color(0xFF4E3424), style = Stroke(28f, cap = StrokeCap.Round))
        drawPath(p, col.copy(alpha = g * 0.5f), style = Stroke(5f, cap = StrokeCap.Round))
    }
    // Takhta akar & pohon berongga di dinding utara
    val th = Offset(c.x, room.top + 160f)
    val hollow = Path().apply {
        moveTo(th.x - 340f, th.y + 20f)
        cubicTo(th.x - 360f, th.y - 200f, th.x - 220f, th.y - 420f, th.x, th.y - 460f)
        cubicTo(th.x + 220f, th.y - 420f, th.x + 360f, th.y - 200f, th.x + 340f, th.y + 20f)
        close()
    }
    drawPath(hollow, Brush.horizontalGradient(listOf(Color(0xFF5D4030), Color(0xFF2E1E14)), startX = th.x - 340f, endX = th.x + 340f))
    drawPath(Path().apply {
        moveTo(th.x - 150f, th.y + 20f); cubicTo(th.x - 160f, th.y - 140f, th.x - 80f, th.y - 260f, th.x, th.y - 280f)
        cubicTo(th.x + 80f, th.y - 260f, th.x + 160f, th.y - 140f, th.x + 150f, th.y + 20f); close()
    }, Color(0xFF0E0806))
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.6f * g), Color.Transparent), center = Offset(th.x, th.y - 120f), radius = 160f), radius = 160f, center = Offset(th.x, th.y - 120f))
    drawPath(hollow, Ink3, style = Stroke(4f))
    // Jamur bercahaya & spora di sepanjang dinding
    var x = room.left + 300f
    var i = 0
    while (x < room.right - 260f) {
        if (kotlin.math.abs(x - c.x) > 440f) {
            listOf(room.top + 80f, room.bottom - 40f).forEach { by ->
                val mc = if (i % 2 == 0) Color(0xFFB388FF) else Color(0xFF69F0AE)
                val gg = 0.6f + sin(t * 2f + x * 0.01f + by) * 0.3f
                drawCircle(Brush.radialGradient(listOf(mc.copy(alpha = 0.5f * gg), Color.Transparent), center = Offset(x, by - 40f), radius = 110f), radius = 110f, center = Offset(x, by - 40f))
                listOf(-24f to 50f, 10f to 70f, 34f to 38f).forEach { (dx, hh) ->
                    drawLine(Color(0xFFE0E0D0), Offset(x + dx, by), Offset(x + dx, by - hh), strokeWidth = 7f, cap = StrokeCap.Round)
                    drawArc(mc, 180f, 180f, true, topLeft = Offset(x + dx - 24f, by - hh - 18f), size = Size(48f, 36f))
                }
            }
        }
        x += 560f
        i++
    }
    if (Gfx.quality >= 1) for (k in 0 until 24) {
        val ph = ((t * 0.12f + k / 24f) % 1f)
        val sx = room.left + ((k * 997) % room.width.toInt())
        drawCircle(col.copy(alpha = (1f - ph) * 0.7f), radius = 4f, center = Offset(sx + sin(t + k) * 40f, room.bottom - ph * room.height))
    }
}
