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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.ui.components.AvatarPose
import com.aincrad.launcher.ui.components.drawAvatarAt
import com.aincrad.launcher.ui.theme.Rajdhani
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color(0xE61A1622)

/** Skala dunia → piksel layar (diatur oleh layar sesuai density). */
class FieldCamera(var scale: Float = 1f, var cx: Float = 0f, var cy: Float = 0f)

private sealed interface Drawable {
    val sortY: Float
}

private class DecorItem(val d: Decor) : Drawable {
    override val sortY get() = d.y
}

private class NodeItem(val n: GatherNode) : Drawable {
    override val sortY get() = n.y
}

private class MonsterItem(val m: FieldMonster) : Drawable {
    override val sortY get() = m.y
}

private object PlayerItem : Drawable {
    override var sortY = 0f
}

private object PetItem : Drawable {
    override var sortY = 0f
}

/**
 * Menggambar seluruh field: tanah, jalan, kolam, dekorasi (urut kedalaman),
 * monster, pemain, pet, efek, dan angka damage.
 */
fun DrawScope.renderField(
    engine: FieldEngine,
    camera: FieldCamera,
    look: AvatarLook,
    accent: Color,
    playerName: String,
    textMeasurer: TextMeasurer,
) {
    val s = camera.scale
    camera.cx = engine.px
    camera.cy = engine.py - 40f
    val halfW = size.width / s / 2f
    val halfH = size.height / s / 2f
    val left = camera.cx - halfW
    val top = camera.cy - halfH
    val right = camera.cx + halfW
    val bottom = camera.cy + halfH

    withTransform({
        scale(s, s, pivot = Offset.Zero)
        translate(-left, -top)
    }) {
        drawGround(engine, left, top, right, bottom)

        // Kumpulkan objek terlihat lalu urutkan berdasarkan y (pseudo-3D)
        val margin = 160f
        fun visible(x: Float, y: Float) = x in (left - margin)..(right + margin) && y in (top - margin)..(bottom + margin * 2)
        val items = ArrayList<Drawable>(200)
        engine.decor.forEach { if (visible(it.x, it.y)) items += DecorItem(it) }
        engine.nodes.forEach { if (visible(it.x, it.y)) items += NodeItem(it) }
        engine.monsters.forEach { if (it.alive && visible(it.x, it.y)) items += MonsterItem(it) }
        PlayerItem.sortY = engine.py
        PetItem.sortY = engine.petY
        if (!engine.dead) items += PlayerItem
        items += PetItem
        items.sortBy { it.sortY }

        // Lingkaran target di tanah
        engine.target?.let { t ->
            drawOval(Color(0x88FF5252), topLeft = Offset(t.x - 40f, t.y - 12f), size = Size(80f, 24f), style = Stroke(width = 3f))
        }

        items.forEach { item ->
            when (item) {
                is DecorItem -> drawDecor(item.d, engine.time)
                is NodeItem -> drawNode(item.n, engine.time, engine.nearbyNode() === item.n)
                is MonsterItem -> drawMonster(item.m)
                PlayerItem -> {
                    drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(engine.px - 28f, engine.py - 8f), size = Size(56f, 16f))
                    drawAvatarAt(
                        look = look,
                        accent = accent,
                        foot = Offset(engine.px, engine.py),
                        height = 120f,
                        pose = AvatarPose(
                            walkPhase = engine.walkPhase,
                            isWalking = engine.walking,
                            bob = if (engine.walking) 0f else sin(engine.time * 3f) * 1.2f,
                            blink = (engine.time % 3.6f) > 3.45f,
                            attack = engine.attackAnim,
                        ),
                        facingLeft = engine.facingLeft,
                    )
                }
                PetItem -> drawPet(engine.petX, engine.petY, engine.time)
            }
        }

        // Label nama (di atas semua objek)
        engine.monsters.forEach { m ->
            if (!m.alive || !visible(m.x, m.y)) return@forEach
            val h = monsterHeight(m)
            label(textMeasurer, "Lv.${m.def.level} ${m.def.name}", m.x, m.y - h - 26f, if (m.def.isBoss) Color(0xFFFF8A80) else Color(0xFFFFE082), s)
            if (m.hp < m.def.maxHp || engine.targetId == m.id) {
                val w = 70f
                drawRect(Color.Black.copy(alpha = 0.6f), topLeft = Offset(m.x - w / 2, m.y - h - 14f), size = Size(w, 7f))
                drawRect(Color(0xFFE53935), topLeft = Offset(m.x - w / 2, m.y - h - 14f), size = Size(w * m.hp / m.def.maxHp, 7f))
            }
        }
        engine.nodes.forEach { n ->
            if (n.available && visible(n.x, n.y) && FieldEngine.dist(n.x, n.y, engine.px, engine.py) < 400f) {
                label(textMeasurer, n.type.label, n.x, n.y - 64f, Color(0xFFFFF59D), s)
            }
        }
        if (!engine.dead) label(textMeasurer, playerName, engine.px, engine.py - 140f, Color.White, s)
        label(textMeasurer, "Pet", engine.petX, engine.petY - 52f, Color(0xFFB2EBF2), s, small = true)

        drawEffects(engine)

        engine.floats.forEach { f ->
            val alpha = f.life.coerceIn(0f, 1f)
            val style = TextStyle(
                fontFamily = Rajdhani,
                fontWeight = FontWeight.Bold,
                fontSize = ((if (f.big) 20f else 14f) / s).sp,
                color = f.color.copy(alpha = alpha),
            )
            // Selalu pakai layout yang sudah diukur: varian drawText(textMeasurer, …) menghitung lebar
            // dari ukuran kanvas dikurangi topLeft, sehingga crash bila posisi dunia di luar lebar layar.
            val layout = textMeasurer.measure(f.text, style)
            val tl = Offset(f.x - layout.size.width / 2f, f.y)
            drawText(layout, color = Color.Black.copy(alpha = alpha * 0.6f), topLeft = tl + Offset(2f, 2f))
            drawText(layout, topLeft = tl)
        }
    }
}

// ---------------------------------------------------------------------------
// Tanah, jalan, kolam
// ---------------------------------------------------------------------------

private fun DrawScope.drawGround(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF7CB342), Color(0xFF8BC34A), Color(0xFF7CB342)), startY = top, endY = bottom),
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
    )
    // Petak rumput lebih terang/gelap (deterministik per sel)
    val cell = 220f
    var gx = (left / cell).toInt() - 1
    while (gx * cell < right + cell) {
        var gy = (top / cell).toInt() - 1
        while (gy * cell < bottom + cell) {
            val h = hash(gx, gy)
            val cx = gx * cell + (h % 100) / 100f * cell
            val cy = gy * cell + ((h / 100) % 100) / 100f * cell
            val light = h % 3 == 0
            drawOval(
                if (light) Color(0x33DCE775) else Color(0x22336B1E),
                topLeft = Offset(cx - 110f, cy - 55f),
                size = Size(220f + (h % 60), 110f + (h % 40)),
            )
            gy++
        }
        gx++
    }
    // Batas dunia
    drawRect(Color(0xFF33691E), topLeft = Offset(-400f, -400f), size = Size(engine.worldW + 800f, 400f))
    drawRect(Color(0xFF33691E), topLeft = Offset(-400f, engine.worldH), size = Size(engine.worldW + 800f, 400f))
    drawRect(Color(0xFF33691E), topLeft = Offset(-400f, 0f), size = Size(400f, engine.worldH))
    drawRect(Color(0xFF33691E), topLeft = Offset(engine.worldW, 0f), size = Size(400f, engine.worldH))

    // Jalan tanah
    engine.paths.forEach { p ->
        val path = Path().apply {
            moveTo(p.first().x, p.first().y)
            p.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, Color(0xFFBCAA7A), style = Stroke(width = 120f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(path, Color(0xFFD7C79A), style = Stroke(width = 90f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }

    // Kolam
    val (c, r) = engine.pond
    drawOval(Color(0xFF6D9F3A), topLeft = Offset(c.x - r.x - 20f, c.y - r.y - 14f), size = Size(r.x * 2 + 40f, r.y * 2 + 28f))
    drawOval(
        Brush.radialGradient(listOf(Color(0xFF81D4FA), Color(0xFF29B6F6), Color(0xFF0277BD)), center = c, radius = r.x),
        topLeft = Offset(c.x - r.x, c.y - r.y),
        size = Size(r.x * 2, r.y * 2),
    )
    val shimmer = (sin(engine.time * 1.5f) + 1f) / 2f
    drawOval(Color.White.copy(alpha = 0.18f + shimmer * 0.12f), topLeft = Offset(c.x - r.x * 0.5f, c.y - r.y * 0.6f), size = Size(r.x * 0.7f, r.y * 0.25f))

    // Gerbang kota di spawn
    val gx2 = engine.spawnX
    val gy2 = engine.spawnY + 110f
    drawRoundRect(Color(0xFF8D6E63), topLeft = Offset(gx2 - 150f, gy2 - 30f), size = Size(40f, 60f), cornerRadius = CornerRadius(6f))
    drawRoundRect(Color(0xFF8D6E63), topLeft = Offset(gx2 + 110f, gy2 - 30f), size = Size(40f, 60f), cornerRadius = CornerRadius(6f))
}

// ---------------------------------------------------------------------------
// Dekorasi
// ---------------------------------------------------------------------------

private fun DrawScope.drawDecor(d: Decor, time: Float) {
    val k = d.size
    when (d.type) {
        DecorType.TREE -> {
            drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(d.x - 70f * k, d.y - 14f * k), size = Size(150f * k, 34f * k))
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037)), startX = d.x - 12f * k, endX = d.x + 12f * k),
                topLeft = Offset(d.x - 12f * k, d.y - 90f * k), size = Size(24f * k, 92f * k), cornerRadius = CornerRadius(8f * k),
            )
            val sway = sin(time * 0.8f + d.x * 0.01f) * 3f
            val greens = when (d.variant) {
                0 -> listOf(Color(0xFF2E7D32), Color(0xFF43A047), Color(0xFF66BB6A))
                1 -> listOf(Color(0xFF33691E), Color(0xFF558B2F), Color(0xFF7CB342))
                else -> listOf(Color(0xFF1B5E20), Color(0xFF388E3C), Color(0xFF81C784))
            }
            val cy = d.y - 150f * k
            drawCircle(greens[0], radius = 70f * k, center = Offset(d.x + sway, cy + 20f * k))
            drawCircle(greens[1], radius = 56f * k, center = Offset(d.x - 30f * k + sway, cy))
            drawCircle(greens[1], radius = 52f * k, center = Offset(d.x + 34f * k + sway, cy + 6f * k))
            drawCircle(greens[2], radius = 40f * k, center = Offset(d.x - 8f * k + sway, cy - 32f * k))
            drawCircle(Color.White.copy(alpha = 0.12f), radius = 22f * k, center = Offset(d.x - 22f * k + sway, cy - 44f * k))
        }
        DecorType.PINE -> {
            drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(d.x - 45f * k, d.y - 10f * k), size = Size(100f * k, 24f * k))
            drawRect(Color(0xFF5D4037), topLeft = Offset(d.x - 8f * k, d.y - 40f * k), size = Size(16f * k, 42f * k))
            for (i in 0 until 3) {
                val w = (70f - i * 16f) * k
                val base = d.y - (35f + i * 42f) * k
                val tri = Path().apply {
                    moveTo(d.x - w, base)
                    lineTo(d.x + w, base)
                    lineTo(d.x, base - 70f * k)
                    close()
                }
                drawPath(tri, Brush.verticalGradient(listOf(Color(0xFF66BB6A), Color(0xFF1B5E20)), startY = base - 70f * k, endY = base))
            }
        }
        DecorType.ROCK -> {
            drawOval(Color.Black.copy(alpha = 0.2f), topLeft = Offset(d.x - 36f * k, d.y - 8f * k), size = Size(76f * k, 20f * k))
            drawOval(
                Brush.verticalGradient(listOf(Color(0xFFE0E0E0), Color(0xFF9E9E9E), Color(0xFF616161)), startY = d.y - 50f * k, endY = d.y),
                topLeft = Offset(d.x - 34f * k, d.y - 50f * k), size = Size(68f * k, 54f * k),
            )
            drawOval(Color.White.copy(alpha = 0.25f), topLeft = Offset(d.x - 20f * k, d.y - 44f * k), size = Size(26f * k, 12f * k))
        }
        DecorType.BUSH -> {
            drawOval(Color.Black.copy(alpha = 0.18f), topLeft = Offset(d.x - 40f * k, d.y - 8f * k), size = Size(80f * k, 18f * k))
            drawCircle(Color(0xFF388E3C), radius = 30f * k, center = Offset(d.x - 18f * k, d.y - 22f * k))
            drawCircle(Color(0xFF43A047), radius = 34f * k, center = Offset(d.x + 14f * k, d.y - 26f * k))
            drawCircle(Color(0xFF66BB6A), radius = 20f * k, center = Offset(d.x, d.y - 42f * k))
        }
        DecorType.FLOWER -> {
            val petal = listOf(Color(0xFFFFFFFF), Color(0xFFFFF176), Color(0xFFF48FB1), Color(0xFFCE93D8))[d.variant]
            drawLine(Color(0xFF558B2F), Offset(d.x, d.y), Offset(d.x, d.y - 14f * k), strokeWidth = 2f)
            for (i in 0 until 5) {
                val a = i * (2 * PI / 5).toFloat()
                drawCircle(petal, radius = 4f * k, center = Offset(d.x + cos(a) * 5f * k, d.y - 16f * k + sin(a) * 5f * k))
            }
            drawCircle(Color(0xFFFFB300), radius = 3f * k, center = Offset(d.x, d.y - 16f * k))
        }
        DecorType.GRASS -> {
            val c = Color(0xFF558B2F)
            drawLine(c, Offset(d.x - 6f * k, d.y), Offset(d.x - 10f * k, d.y - 16f * k), strokeWidth = 3f)
            drawLine(c, Offset(d.x, d.y), Offset(d.x + 1f * k, d.y - 20f * k), strokeWidth = 3f)
            drawLine(c, Offset(d.x + 6f * k, d.y), Offset(d.x + 11f * k, d.y - 14f * k), strokeWidth = 3f)
        }
    }
}

private fun DrawScope.drawNode(n: GatherNode, time: Float, highlighted: Boolean) {
    if (!n.available) {
        drawOval(Color(0x33000000), topLeft = Offset(n.x - 20f, n.y - 6f), size = Size(40f, 12f))
        return
    }
    val glow = (sin(time * 3f + n.id) + 1f) / 2f
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFF59D).copy(alpha = 0.35f + glow * 0.25f), Color.Transparent), center = Offset(n.x, n.y - 20f), radius = 60f),
        radius = 60f, center = Offset(n.x, n.y - 20f),
    )
    when (n.type) {
        NodeType.HERB -> {
            drawOval(Color.Black.copy(alpha = 0.2f), topLeft = Offset(n.x - 22f, n.y - 6f), size = Size(44f, 12f))
            listOf(-1f, 0f, 1f).forEach { s ->
                val leaf = Path().apply {
                    moveTo(n.x, n.y)
                    quadraticTo(n.x + s * 26f, n.y - 22f, n.x + s * 14f, n.y - 44f)
                    quadraticTo(n.x + s * 4f, n.y - 20f, n.x, n.y)
                    close()
                }
                drawPath(leaf, Color(0xFF66BB6A))
            }
            drawCircle(Color(0xFFF8BBD0), radius = 9f, center = Offset(n.x, n.y - 46f))
            drawCircle(Color(0xFFEC407A), radius = 4f, center = Offset(n.x, n.y - 46f))
        }
        NodeType.ORE -> {
            drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(n.x - 34f, n.y - 8f), size = Size(68f, 18f))
            drawOval(
                Brush.verticalGradient(listOf(Color(0xFFBCAAA4), Color(0xFF6D4C41)), startY = n.y - 50f, endY = n.y),
                topLeft = Offset(n.x - 32f, n.y - 48f), size = Size(64f, 50f),
            )
            listOf(Offset(-12f, -32f), Offset(10f, -22f), Offset(-2f, -14f), Offset(14f, -38f)).forEach { o ->
                drawCircle(Color(0xFFFFB74D), radius = 5f, center = Offset(n.x + o.x, n.y + o.y))
                drawCircle(Color.White.copy(alpha = 0.6f), radius = 2f, center = Offset(n.x + o.x - 1f, n.y + o.y - 1f))
            }
        }
    }
    if (highlighted) {
        drawCircle(Color(0xFFFFF176), radius = 46f, center = Offset(n.x, n.y - 24f), style = Stroke(width = 3f))
    }
}

// ---------------------------------------------------------------------------
// Monster
// ---------------------------------------------------------------------------

private fun monsterHeight(m: FieldMonster): Float = when (m.def.id) {
    "slime" -> 50f
    "boar" -> 60f
    "wolf" -> 66f
    "hornet" -> 80f
    "kobold" -> 96f
    "treant" -> 140f
    "chief" -> 170f
    else -> 70f
}

private fun DrawScope.drawMonster(m: FieldMonster) {
    val x = m.x
    val y = m.y
    val ph = m.animPhase
    val flash = m.hitFlash
    fun tint(c: Color) = if (flash > 0f) lerp(c, Color.White, flash * 0.7f) else c
    val dir = if (m.facingLeft) -1f else 1f
    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(x - 36f, y - 8f), size = Size(72f, 18f))

    when (m.def.id) {
        "slime" -> {
            val squash = sin(ph) * 0.12f
            val w = 56f * (1f + squash)
            val h = 46f * (1f - squash)
            drawOval(
                Brush.radialGradient(listOf(tint(Color(0xFF80D8FF)), tint(Color(0xFF0288D1))), center = Offset(x - 8f, y - h * 0.7f), radius = w),
                topLeft = Offset(x - w / 2, y - h), size = Size(w, h),
            )
            drawOval(Ink, topLeft = Offset(x - w / 2, y - h), size = Size(w, h), style = Stroke(width = 2.5f))
            drawOval(Color.White.copy(alpha = 0.5f), topLeft = Offset(x - w * 0.3f, y - h * 0.9f), size = Size(w * 0.25f, h * 0.18f))
            eyes(x + dir * 6f, y - h * 0.5f, 6f)
        }
        "boar" -> {
            val bob = sin(ph) * 2f
            drawRoundRect(tint(Color(0xFF6D4C41)), topLeft = Offset(x - 34f, y - 50f + bob), size = Size(68f, 42f), cornerRadius = CornerRadius(20f))
            drawRoundRect(Ink, topLeft = Offset(x - 34f, y - 50f + bob), size = Size(68f, 42f), cornerRadius = CornerRadius(20f), style = Stroke(width = 2.5f))
            drawCircle(tint(Color(0xFF8D6E63)), radius = 18f, center = Offset(x + dir * 34f, y - 34f + bob))
            drawCircle(Color(0xFFFFCCBC), radius = 7f, center = Offset(x + dir * 48f, y - 30f + bob))
            drawLine(Color.White, Offset(x + dir * 40f, y - 24f + bob), Offset(x + dir * 50f, y - 40f + bob), strokeWidth = 4f, cap = StrokeCap.Round)
            drawCircle(Ink, radius = 3f, center = Offset(x + dir * 36f, y - 40f + bob))
            listOf(-20f, 18f).forEach { lx ->
                drawLine(tint(Color(0xFF4E342E)), Offset(x + lx, y - 12f), Offset(x + lx + sin(ph + lx) * 4f, y), strokeWidth = 8f, cap = StrokeCap.Round)
            }
        }
        "wolf" -> {
            val bob = sin(ph) * 2f
            drawRoundRect(tint(Color(0xFF78909C)), topLeft = Offset(x - 36f, y - 48f + bob), size = Size(66f, 30f), cornerRadius = CornerRadius(15f))
            val head = Path().apply {
                moveTo(x + dir * 22f, y - 56f + bob)
                lineTo(x + dir * 58f, y - 42f + bob)
                lineTo(x + dir * 24f, y - 30f + bob)
                close()
            }
            drawPath(head, tint(Color(0xFF90A4AE)))
            drawPath(Path().apply {
                moveTo(x + dir * 24f, y - 56f + bob); lineTo(x + dir * 30f, y - 72f + bob); lineTo(x + dir * 36f, y - 54f + bob); close()
            }, tint(Color(0xFF607D8B)))
            drawCircle(Color(0xFFFFEB3B), radius = 3.5f, center = Offset(x + dir * 38f, y - 46f + bob))
            drawLine(tint(Color(0xFF607D8B)), Offset(x - dir * 34f, y - 40f + bob), Offset(x - dir * 56f, y - 56f + bob), strokeWidth = 8f, cap = StrokeCap.Round)
            listOf(-22f, 16f).forEach { lx ->
                drawLine(tint(Color(0xFF546E7A)), Offset(x + lx, y - 22f), Offset(x + lx + sin(ph + lx) * 6f, y), strokeWidth = 7f, cap = StrokeCap.Round)
            }
        }
        "hornet" -> {
            val hover = sin(ph * 1.5f) * 6f
            val cy = y - 50f + hover
            val wingA = (sin(ph * 6f) + 1f) / 2f
            drawOval(Color.White.copy(alpha = 0.5f), topLeft = Offset(x - 30f, cy - 30f - wingA * 6f), size = Size(26f, 22f))
            drawOval(Color.White.copy(alpha = 0.5f), topLeft = Offset(x + 4f, cy - 30f - wingA * 6f), size = Size(26f, 22f))
            drawOval(tint(Color(0xFFFFC107)), topLeft = Offset(x - 28f, cy - 14f), size = Size(56f, 30f))
            for (i in 0 until 3) drawRect(Ink, topLeft = Offset(x - 16f + i * 12f, cy - 13f), size = Size(5f, 28f))
            drawOval(Ink, topLeft = Offset(x - 28f, cy - 14f), size = Size(56f, 30f), style = Stroke(width = 2.5f))
            drawCircle(tint(Color(0xFF3E2723)), radius = 11f, center = Offset(x + dir * 30f, cy))
            drawLine(Ink, Offset(x - dir * 28f, cy + 2f), Offset(x - dir * 40f, cy + 6f), strokeWidth = 3f)
        }
        "kobold", "chief" -> {
            val big = m.def.id == "chief"
            val k = if (big) 1.7f else 1f
            val bob = sin(ph) * 2f * k
            val body = tint(if (big) Color(0xFF8E2424) else Color(0xFF8D6E63))
            drawLine(tint(Color(0xFF5D4037)), Offset(x - 8f * k, y - 26f * k), Offset(x - 10f * k + sin(ph) * 4f, y), strokeWidth = 10f * k, cap = StrokeCap.Round)
            drawLine(tint(Color(0xFF5D4037)), Offset(x + 8f * k, y - 26f * k), Offset(x + 10f * k - sin(ph) * 4f, y), strokeWidth = 10f * k, cap = StrokeCap.Round)
            drawRoundRect(body, topLeft = Offset(x - 20f * k, y - 66f * k + bob), size = Size(40f * k, 44f * k), cornerRadius = CornerRadius(14f * k))
            drawRoundRect(Ink, topLeft = Offset(x - 20f * k, y - 66f * k + bob), size = Size(40f * k, 44f * k), cornerRadius = CornerRadius(14f * k), style = Stroke(width = 2.5f))
            drawCircle(body, radius = 20f * k, center = Offset(x, y - 80f * k + bob))
            drawCircle(Ink, radius = 20f * k, center = Offset(x, y - 80f * k + bob), style = Stroke(width = 2.5f))
            drawPath(Path().apply {
                moveTo(x + dir * 10f * k, y - 82f * k + bob); lineTo(x + dir * 32f * k, y - 76f * k + bob); lineTo(x + dir * 12f * k, y - 70f * k + bob); close()
            }, body)
            listOf(-1f, 1f).forEach { s ->
                drawPath(Path().apply {
                    moveTo(x + s * 10f * k, y - 96f * k + bob); lineTo(x + s * 22f * k, y - 112f * k + bob); lineTo(x + s * 18f * k, y - 90f * k + bob); close()
                }, body)
            }
            drawCircle(Color(0xFFFFEB3B), radius = 3.5f * k, center = Offset(x + dir * 10f * k, y - 84f * k + bob))
            // Tombak / kapak
            drawLine(Color(0xFF6D4C41), Offset(x + dir * 22f * k, y - 20f * k), Offset(x + dir * 30f * k, y - 110f * k), strokeWidth = 5f * k)
            if (big) {
                drawPath(Path().apply {
                    moveTo(x + dir * 30f * k, y - 110f * k); lineTo(x + dir * 52f * k, y - 100f * k); lineTo(x + dir * 30f * k, y - 84f * k); close()
                }, Color(0xFFB0BEC5))
                // Mahkota
                drawPath(Path().apply {
                    moveTo(x - 14f * k, y - 96f * k + bob); lineTo(x - 10f * k, y - 108f * k + bob); lineTo(x - 3f * k, y - 99f * k + bob)
                    lineTo(x + 3f * k, y - 110f * k + bob); lineTo(x + 9f * k, y - 99f * k + bob); lineTo(x + 14f * k, y - 108f * k + bob)
                    lineTo(x + 16f * k, y - 96f * k + bob); close()
                }, Color(0xFFFFC107))
            } else {
                drawPath(Path().apply {
                    moveTo(x + dir * 26f * k, y - 110f * k); lineTo(x + dir * 32f * k, y - 128f * k); lineTo(x + dir * 36f * k, y - 108f * k); close()
                }, Color(0xFFCFD8DC))
            }
        }
        "treant" -> {
            val sway = sin(ph * 0.6f) * 4f
            drawRoundRect(
                Brush.horizontalGradient(listOf(tint(Color(0xFF8D6E63)), tint(Color(0xFF4E342E))), startX = x - 26f, endX = x + 26f),
                topLeft = Offset(x - 26f, y - 90f), size = Size(52f, 90f), cornerRadius = CornerRadius(14f),
            )
            drawCircle(tint(Color(0xFF558B2F)), radius = 54f, center = Offset(x + sway, y - 110f))
            drawCircle(tint(Color(0xFF7CB342)), radius = 36f, center = Offset(x - 20f + sway, y - 130f))
            drawCircle(Color(0xFFFFEB3B), radius = 5f, center = Offset(x - 10f, y - 62f))
            drawCircle(Color(0xFFFFEB3B), radius = 5f, center = Offset(x + 10f, y - 62f))
            drawLine(tint(Color(0xFF5D4037)), Offset(x - 26f, y - 60f), Offset(x - 50f + sway, y - 30f), strokeWidth = 10f, cap = StrokeCap.Round)
            drawLine(tint(Color(0xFF5D4037)), Offset(x + 26f, y - 60f), Offset(x + 50f + sway, y - 30f), strokeWidth = 10f, cap = StrokeCap.Round)
        }
        else -> drawCircle(tint(Color.Magenta), radius = 30f, center = Offset(x, y - 30f))
    }
}

private fun DrawScope.eyes(x: Float, y: Float, r: Float) {
    drawCircle(Color.White, radius = r, center = Offset(x - r * 1.4f, y))
    drawCircle(Color.White, radius = r, center = Offset(x + r * 1.4f, y))
    drawCircle(Ink, radius = r * 0.55f, center = Offset(x - r * 1.2f, y + r * 0.1f))
    drawCircle(Ink, radius = r * 0.55f, center = Offset(x + r * 1.6f, y + r * 0.1f))
}

private fun DrawScope.drawPet(x: Float, y: Float, time: Float) {
    val hover = sin(time * 4f) * 5f
    val cy = y - 34f + hover
    drawOval(Color.Black.copy(alpha = 0.18f), topLeft = Offset(x - 14f, y - 5f), size = Size(28f, 10f))
    val wing = (sin(time * 14f) + 1f) / 2f
    drawOval(Color(0xCCFFFFFF), topLeft = Offset(x - 24f, cy - 14f - wing * 4f), size = Size(16f, 12f))
    drawOval(Color(0xCCFFFFFF), topLeft = Offset(x + 8f, cy - 14f - wing * 4f), size = Size(16f, 12f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFB2EBF2)), center = Offset(x - 4f, cy - 4f), radius = 18f), radius = 15f, center = Offset(x, cy))
    drawCircle(Ink, radius = 15f, center = Offset(x, cy), style = Stroke(width = 2f))
    drawCircle(Ink, radius = 2.5f, center = Offset(x - 5f, cy - 1f))
    drawCircle(Ink, radius = 2.5f, center = Offset(x + 5f, cy - 1f))
    drawCircle(Color(0x55FF6B6B), radius = 3f, center = Offset(x - 9f, cy + 4f))
    drawCircle(Color(0x55FF6B6B), radius = 3f, center = Offset(x + 9f, cy + 4f))
}

// ---------------------------------------------------------------------------
// Efek
// ---------------------------------------------------------------------------

private fun DrawScope.drawEffects(engine: FieldEngine) {
    engine.effects.forEach { e ->
        val p = (e.t / e.duration).coerceIn(0f, 1f)
        val a = 1f - p
        when (e.type) {
            EffectType.SLASH -> {
                val deg = Math.toDegrees(e.angle.toDouble()).toFloat()
                drawArc(
                    e.color.copy(alpha = a), startAngle = deg - 70f + p * 40f, sweepAngle = 120f, useCenter = false,
                    topLeft = Offset(e.x - e.radius, e.y - e.radius), size = Size(e.radius * 2, e.radius * 2),
                    style = Stroke(width = 8f * a + 2f, cap = StrokeCap.Round),
                )
            }
            EffectType.RING -> {
                val r = e.radius * (0.3f + p * 0.7f)
                drawCircle(e.color.copy(alpha = a * 0.8f), radius = r, center = Offset(e.x, e.y), style = Stroke(width = 12f * a + 2f))
                drawCircle(e.color.copy(alpha = a * 0.15f), radius = r, center = Offset(e.x, e.y))
            }
            EffectType.HEAL -> {
                for (i in 0 until 6) {
                    val ang = i * 60f * (PI / 180f).toFloat() + e.t * 3f
                    drawCircle(e.color.copy(alpha = a), radius = 6f, center = Offset(e.x + cos(ang) * e.radius * 0.6f, e.y - p * 60f + sin(ang) * 14f))
                }
                drawCircle(e.color.copy(alpha = a * 0.25f), radius = e.radius * (0.5f + p * 0.5f), center = Offset(e.x, e.y + 30f))
            }
            EffectType.BURST -> {
                val r = e.radius * (0.4f + p)
                drawCircle(Brush.radialGradient(listOf(e.color.copy(alpha = a), Color.Transparent), center = Offset(e.x, e.y), radius = r), radius = r, center = Offset(e.x, e.y))
                for (i in 0 until 8) {
                    val ang = i * 45f * (PI / 180f).toFloat()
                    drawLine(e.color.copy(alpha = a), Offset(e.x + cos(ang) * r * 0.4f, e.y + sin(ang) * r * 0.4f), Offset(e.x + cos(ang) * r, e.y + sin(ang) * r), strokeWidth = 3f)
                }
            }
            EffectType.LEVEL -> drawCircle(e.color.copy(alpha = a), radius = e.radius * (1f + p), center = Offset(e.x, e.y), style = Stroke(width = 6f))
        }
    }
}

private fun DrawScope.label(tm: TextMeasurer, text: String, x: Float, y: Float, color: Color, scale: Float, small: Boolean = false) {
    val style = TextStyle(
        fontFamily = Rajdhani,
        fontWeight = FontWeight.Bold,
        fontSize = ((if (small) 9f else 11f) / scale).sp,
        color = color,
        textAlign = TextAlign.Center,
    )
    val layout = tm.measure(text, style, constraints = Constraints(maxWidth = 600))
    val tl = Offset(x - layout.size.width / 2f, y - layout.size.height / 2f)
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = tl - Offset(6f, 1f), size = Size(layout.size.width + 12f, layout.size.height + 2f), cornerRadius = CornerRadius(8f))
    drawText(layout, topLeft = tl)
}

private fun hash(x: Int, y: Int): Int {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return (h xor (h ushr 16)) and 0x7fffffff
}
