package com.aincrad.launcher.ui.world.field

import com.aincrad.launcher.ui.components.drawMountedAt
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
import com.aincrad.launcher.domain.model.element
import com.aincrad.launcher.ui.components.AvatarPose
import com.aincrad.launcher.ui.components.drawAvatarAt
import com.aincrad.launcher.ui.theme.Rajdhani
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color(0xE61A1622)

/** Tinggi avatar pemain di field (unit dunia). */
const val PLAYER_HEIGHT = 135f

/**
 * Kamera field: skala dasar (density) × zoom pemain, mengikuti pemain dengan halus.
 */
class FieldCamera(var scale: Float = 1f, var cx: Float = Float.NaN, var cy: Float = Float.NaN) {
    /** Zoom pilihan pemain (0.3 = jauh, 2.8 = dekat). */
    var zoom: Float = 1f
    /** Zoom-out otomatis saat terbang (1 = normal). */
    var flyK: Float = 1f
    internal var lastTime = -1f
    val effectiveScale: Float get() = scale * zoom * flyK

    companion object {
        const val MIN_ZOOM = 0.3f
        const val MAX_ZOOM = 2.8f
        /** Langkah tombol zoom (perkalian agar terasa merata dari jauh sampai dekat). */
        fun zoomOut(z: Float) = (z / 1.25f).coerceIn(MIN_ZOOM, MAX_ZOOM)
        fun zoomIn(z: Float) = (z * 1.25f).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }
}

private sealed interface Drawable {
    val sortY: Float
}

private class DecorItem(val d: Decor) : Drawable {
    override val sortY get() = d.y
}

private class NodeItem(val n: GatherNode) : Drawable {
    override val sortY get() = n.y
}

private class AllyItem(val a: Ally) : Drawable {
    override val sortY get() = a.y
}

private class MonsterItem(val m: FieldMonster) : Drawable {
    override val sortY get() = m.y
}

private class WallItem(val r: androidx.compose.ui.geometry.Rect) : Drawable {
    override val sortY get() = r.bottom
}

private class PropItem(val p: Prop) : Drawable {
    override val sortY get() = p.y
}

private class CampNpcItem(val p: Offset) : Drawable {
    override val sortY get() = p.y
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
    // Kamera mengikuti pemain dengan sedikit jeda (lebih halus, terasa sinematik)
    val dt = if (camera.lastTime < 0f) 1f else (engine.time - camera.lastTime).coerceIn(0f, 0.1f)
    camera.lastTime = engine.time
    // Terbang: kamera otomatis menjauh agar tunggangan, penunggang & bayangan di tanah terlihat semua
    val wantFly = 1f - 0.4f * engine.flyAlt
    camera.flyK += (wantFly - camera.flyK) * kotlin.math.min(1f, dt * 4f)
    val s = camera.effectiveScale
    val lookAhead = engine.facing * 40f * (if (engine.walking) 1f else 0f)
    val tx = engine.px + lookAhead
    val ty = engine.py - 40f - engine.flyAlt * (FLY_HEIGHT * 0.5f + 80f)
    if (camera.cx.isNaN() || kotlin.math.abs(tx - camera.cx) > 900f || kotlin.math.abs(ty - camera.cy) > 900f) {
        camera.cx = tx
        camera.cy = ty
    } else {
        val k = kotlin.math.min(1f, dt * 6f)
        camera.cx += (tx - camera.cx) * k
        camera.cy += (ty - camera.cy) * k
    }
    // Guncangan layar saat skill besar / finisher
    if (engine.shake > 0f) {
        camera.cx += (kotlin.math.sin(engine.time * 90f) * 9f) * engine.shake
        camera.cy += (kotlin.math.cos(engine.time * 77f) * 7f) * engine.shake
    }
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
        val arenaMode = engine.region.landmark == Landmark.ARENA
        if (arenaMode) drawColosseum(engine, left, top, right, bottom) else drawGround(engine, left, top, right, bottom)
        if (!arenaMode) drawCloudShadows(engine.time, left, top, right, bottom)
        drawTelegraphs(engine)

        // Kumpulkan objek terlihat lalu urutkan berdasarkan y (pseudo-3D)
        val margin = 160f
        fun visible(x: Float, y: Float) = x in (left - margin)..(right + margin) && y in (top - margin)..(bottom + margin * 2)
        val items = ArrayList<Drawable>(200)
        engine.decor.forEach { if (visible(it.x, it.y)) items += DecorItem(it) }
        engine.nodes.forEach { if (visible(it.x, it.y)) items += NodeItem(it) }
        engine.monsters.forEach { if (it.alive && visible(it.x, it.y)) items += MonsterItem(it) }
        engine.allies.forEach { if (it.alive && visible(it.x, it.y)) items += AllyItem(it) }
        val view = androidx.compose.ui.geometry.Rect(left - margin, top - margin, right + margin, bottom + margin * 3)
        if (engine.region.landmark == Landmark.LABYRINTH) Dungeon.walls.forEach { if (it.overlaps(view)) items += WallItem(it) }
        landmarkProps(engine, view, textMeasurer, s).forEach { items += PropItem(it) }
        if (engine.campNpc != null && visible(engine.campPos.x, engine.campPos.y)) items += CampNpcItem(engine.campPos)
        PlayerItem.sortY = engine.py
        PetItem.sortY = engine.petY
        if (!engine.dead) items += PlayerItem
        items += PetItem
        items.sortBy { it.sortY }

        // Zona aman kemah + tenda & api unggun
        if (engine.campNpc != null) {
            val h = engine.region.hub
            drawOval(Color(0x2266BB6A), topLeft = Offset(h.x - engine.safeRadius, h.y - engine.safeRadius * 0.55f), size = Size(engine.safeRadius * 2f, engine.safeRadius * 1.1f))
            drawOval(Color(0x9966BB6A), topLeft = Offset(h.x - engine.safeRadius, h.y - engine.safeRadius * 0.55f), size = Size(engine.safeRadius * 2f, engine.safeRadius * 1.1f),
                style = Stroke(5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(30f, 20f), engine.time * 30f)))
            val c = engine.campPos
            drawPath(Path().apply { moveTo(c.x - 230f, c.y - 20f); lineTo(c.x - 150f, c.y - 150f); lineTo(c.x - 70f, c.y - 20f); close() }, Color(0xFFB5895A))
            drawPath(Path().apply { moveTo(c.x - 150f, c.y - 150f); lineTo(c.x - 170f, c.y - 20f); lineTo(c.x - 130f, c.y - 20f); close() }, Color(0xFF5D4037))
            val f = 0.8f + sin(engine.time * 9f) * 0.2f
            drawCircle(Brush.radialGradient(listOf(Color(0xAAFFB74D), Color.Transparent), center = Offset(c.x + 120f, c.y - 10f), radius = 90f * f), radius = 90f * f, center = Offset(c.x + 120f, c.y - 10f))
            drawPath(Path().apply { moveTo(c.x + 100f, c.y); quadraticTo(c.x + 120f, c.y - 60f * f, c.x + 140f, c.y); close() }, Color(0xFFFF7043))
        }
        // Titik pencarian quest CARI: pilar cahaya emas berdenyut
        engine.activeFindSpots().forEach { (_, p) ->
            if (!visible(p.x, p.y)) return@forEach
            val g = 0.6f + sin(engine.time * 3f) * 0.3f
            drawRect(Brush.verticalGradient(listOf(Color(0x00FFD54F), Color(0xAAFFD54F)), startY = p.y - 500f, endY = p.y), topLeft = Offset(p.x - 26f * g, p.y - 500f), size = Size(52f * g, 500f))
            drawOval(Color(0xFFFFD54F).copy(alpha = 0.5f * g), topLeft = Offset(p.x - 60f, p.y - 20f), size = Size(120f, 40f), style = Stroke(4f))
            for (i in 0 until 6) { val a = engine.time * 2f + i * 1.047f; drawCircle(Color.White.copy(alpha = g), radius = 4f, center = Offset(p.x + cos(a) * 50f, p.y - 30f + sin(a) * 16f)) }
        }

        // Lingkaran target di tanah
        engine.target?.let { t ->
            drawOval(Color(0x88FF5252), topLeft = Offset(t.x - 40f, t.y - 12f), size = Size(80f, 24f), style = Stroke(width = 3f))
        }

        items.forEach { item ->
            when (item) {
                is DecorItem -> drawDecor(item.d, engine.time)
                is NodeItem -> drawNode(item.n, engine.time, engine.nearbyNode() === item.n)
                is MonsterItem -> when {
                    item.m.npc != null -> drawNpcFighter(item.m, accent)
                    item.m.sizeMul == 1f -> drawMonster(item.m)
                    else -> withTransform({ scale(item.m.sizeMul, item.m.sizeMul, pivot = Offset(item.m.x, item.m.y)) }) { drawMonster(item.m) }
                }
                is WallItem -> drawDungeonWall(item.r)
                is CampNpcItem -> {
                    val p = item.p
                    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(p.x - 26f, p.y - 7f), size = Size(52f, 14f))
                    drawAvatarAt(campLook(engine.campNpc?.key ?: ""), accent, p, PLAYER_HEIGHT,
                        AvatarPose(bob = sin(engine.time * 2.4f) * 1.1f, blink = engine.time % 4f > 3.85f, yaw = kotlin.math.atan2(engine.px - p.x, 160f), pitch = 0.35f), if (engine.px < p.x) -1f else 1f)
                    val b = sin(engine.time * 4f) * 5f
                    val my = p.y - PLAYER_HEIGHT - 30f + b
                    drawCircle(Color(0xFF4FC3F7), radius = 18f, center = Offset(p.x, my))
                    drawCircle(Color(0xFF3E2723), radius = 18f, center = Offset(p.x, my), style = Stroke(2.5f))
                    drawLine(Color(0xFF3E2723), Offset(p.x, my - 9f), Offset(p.x, my + 3f), strokeWidth = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawCircle(Color(0xFF3E2723), radius = 2.5f, center = Offset(p.x, my + 9f))
                }
                is PropItem -> item.p.draw(this)
                is AllyItem -> drawAlly(item.a, engine.time)
                PlayerItem -> com.aincrad.launcher.ui.components.asHero {
                    val mount = engine.character.mountDef
                    val dir = if (engine.facing < 0f) -1f else 1f
                    val pose = AvatarPose(
                        walkPhase = engine.walkPhase,
                        isWalking = engine.walking && mount == null,
                        run = if (engine.running) 1f else 0f,
                        bob = if (engine.walking) 0f else sin(engine.time * 2.6f) * 1.1f,
                        blink = (engine.time % 3.6f) > 3.45f,
                        swing = if (engine.attackAnim > 0f) 1f - engine.attackAnim else 0f,
                        combo = engine.comboStep,
                        stance = engine.stance,
                        mounted = mount != null,
                        hurt = engine.hurtAnim,
                        yaw = engine.yaw + (if (engine.spinAnim > 0f) (1f - engine.spinAnim) * 6.283f else 0f),
                        pitch = 0.35f,
                    )
                    if (mount == null) {
                        drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(engine.px - 28f, engine.py - 8f), size = Size(56f, 16f))
                        if (engine.sitting) {
                            // Duduk bersila di tanah: pose duduk, badan diturunkan, napas pelan + aura pemulihan
                            val breathe = sin(engine.time * 1.8f) * 1.2f
                            drawOval(Color(0x3369F0AE), topLeft = Offset(engine.px - 60f, engine.py - 18f), size = Size(120f, 36f))
                            drawAvatarAt(look, accent, Offset(engine.px, engine.py + PLAYER_HEIGHT * 0.22f), PLAYER_HEIGHT,
                                pose.copy(mounted = true, isWalking = false, swing = 0f, stance = 0f, bob = breathe, yaw = 0.35f), 1f)
                            for (i in 0 until 3) {
                                val k = (engine.time * 0.6f + i / 3f) % 1f
                                drawCircle((if (i % 2 == 0) Color(0xFF69F0AE) else Color(0xFF64B5F6)).copy(alpha = 1f - k), radius = 4f,
                                    center = Offset(engine.px + (i - 1) * 22f, engine.py - 20f - k * 90f))
                            }
                        } else drawAvatarAt(look, accent, Offset(engine.px, engine.py), PLAYER_HEIGHT, pose, engine.facing)
                    } else {
                        val saddle = engine.py - mount.kind.riderHeight()
                        val bounce = if (engine.walking) kotlin.math.abs(sin(engine.walkPhase)) * 4f else 0f
                        val alt = engine.flyAlt * FLY_HEIGHT
                        if (alt > 1f) {
                            // Bayangan di tanah mengecil saat terbang tinggi + jejak angin
                            val k = 1f - engine.flyAlt * 0.45f
                            drawOval(Color.Black.copy(alpha = 0.28f * k), topLeft = Offset(engine.px - 70f * k, engine.py - 14f * k), size = Size(140f * k, 28f * k))
                            if (engine.walking) for (i in 0 until 3) {
                                val off = ((engine.time * 3f + i / 3f) % 1f)
                                drawLine(Color.White.copy(alpha = 0.5f * (1f - off)), Offset(engine.px - sin(engine.yaw) * (60f + off * 120f) - 40f + i * 40f, engine.py - alt * 0.6f + cos(engine.yaw) * (60f + off * 120f)),
                                    Offset(engine.px - sin(engine.yaw) * (110f + off * 140f) - 40f + i * 40f, engine.py - alt * 0.6f + cos(engine.yaw) * (110f + off * 140f)), strokeWidth = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                        }
                        drawMountedAt(mount.kind, look, accent, Offset(engine.px, engine.py - alt), mount.kind.saddleHeight(), PLAYER_HEIGHT, engine.yaw, engine.walkPhase, engine.walking, engine.time, pose, flying = engine.flyAlt)
                    }
                }
                PetItem -> if (engine.character.petDef != null) drawPet(engine.petX, engine.petY, engine.time, engine.character.petDef!!, engine.character.petProgress?.stage ?: 1)
            }
        }

        // Label nama (di atas semua objek)
        engine.monsters.forEach { m ->
            if (!m.alive || !visible(m.x, m.y)) return@forEach
            if (m.mobaKind == 1 || m.mobaKind == 2) {
                // Prajurit: bar HP kecil saja
                val w = 46f
                drawRect(Color.Black.copy(alpha = 0.6f), topLeft = Offset(m.x - w / 2, m.y - 116f), size = Size(w, 6f))
                drawRect(Color(0xFFE53935), topLeft = Offset(m.x - w / 2, m.y - 116f), size = Size(w * m.hp / m.def.maxHp, 6f))
                return@forEach
            }
            val h = if (m.npc != null) PLAYER_HEIGHT + 10f else monsterHeight(m) * m.sizeMul
            val tag = when { m.npc != null -> "⚔ "; m.rank == 2 -> "☠ BOSS · "; m.rank == 1 -> "◆ MINI BOSS · "; m.elite -> "★ "; else -> "" }
            label(textMeasurer, "${tag}Lv.${m.def.level} ${m.def.name}", m.x, m.y - h - 26f, when {
                m.rank == 2 -> Color(0xFFFF5252); m.rank == 1 -> Color(0xFFFFAB40); m.elite -> Color(0xFFEA80FC)
                m.def.isBoss -> Color(0xFFFF8A80); else -> Color(0xFFFFE082)
            }, s)
            if (m.hp < m.def.maxHp || engine.targetId == m.id || m.rank > 0 || m.elite) {
                val w = 70f * m.sizeMul
                drawRect(Color.Black.copy(alpha = 0.6f), topLeft = Offset(m.x - w / 2, m.y - h - 14f), size = Size(w, 7f))
                drawRect(Color(0xFFE53935), topLeft = Offset(m.x - w / 2, m.y - h - 14f), size = Size(w * m.hp / m.def.maxHp, 7f))
            }
        }
        // Nama anggota party / pahlawan biru
        engine.allies.forEach { a ->
            if (!a.alive || !visible(a.x, a.y) || a.name.isEmpty() || a.mobaKind in 1..2) return@forEach
            val h = if (a.look != null) PLAYER_HEIGHT + 30f else mobaUnitHeight(a.mobaKind) + 30f
            label(textMeasurer, if (a.isCompanion) "♦ ${a.name}" else a.name, a.x, a.y - h - 14f, Color(0xFF81D4FA), s, small = true)
        }
        engine.nodes.forEach { n ->
            if (n.available && visible(n.x, n.y) && FieldEngine.dist(n.x, n.y, engine.px, engine.py) < 400f) {
                label(textMeasurer, n.type.label, n.x, n.y - 64f, Color(0xFFFFF59D), s)
            }
        }
        val nameY = engine.py - PLAYER_HEIGHT - 20f - (engine.character.mountDef?.kind?.riderHeight()?.minus(20f) ?: 0f) - engine.flyAlt * FLY_HEIGHT
        if (!engine.dead) label(textMeasurer, playerName, engine.px, nameY, Color.White, s)
        engine.campNpc?.let { g -> if (visible(engine.campPos.x, engine.campPos.y)) label(textMeasurer, "${g.name} · ${g.title}", engine.campPos.x, engine.campPos.y + 30f, Color(0xFF81D4FA), s) }
        engine.character.petDef?.let { pd ->
            val pp = engine.character.petProgress ?: com.aincrad.launcher.domain.model.PetProgress()
            label(textMeasurer, "${com.aincrad.launcher.domain.model.Pets.nameOf(pd, pp)} Lv${pp.level}", engine.petX, engine.petY - 60f, Color(pd.quality.color), s, small = true)
        }

        if (engine.region.landmark == Landmark.LABYRINTH && Dungeon.entrance.x in left - 600f..right + 600f && Dungeon.entrance.y in top - 600f..bottom + 600f) {
            label(textMeasurer, "⚔ DUNGEON · ${engine.region.name}", Dungeon.entrance.x + 120f, Dungeon.entrance.y - 360f, Color(0xFFFF8A80), s)
        }
        drawFog(engine, left, top, right, bottom) { a, b -> hash(a, b) }
        drawEffects(engine)
        drawAmbient(engine, left, top, right, bottom) { a, b -> hash(a, b) }
        drawClouds(engine.time, left, top, right, bottom)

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
            val layout = textMeasurer.measure(com.aincrad.launcher.ui.i18n.tr(f.text), style)
            val tl = Offset(f.x - layout.size.width / 2f, f.y)
            drawText(layout, color = Color.Black.copy(alpha = alpha * 0.6f), topLeft = tl + Offset(2f, 2f))
            drawText(layout, topLeft = tl)
        }
    }
    // Di dalam dungeon: gelap dengan cahaya obor di sekitar pemain
    if (engine.inDungeon) {
        val pc = Offset((engine.px - left) * s, (engine.py - 60f - top) * s)
        drawRect(Brush.radialGradient(listOf(Color(0x00000000), Color(0x66000010), Color(0xCC000010)), center = pc, radius = size.minDimension * 0.75f))
    }
    // Cahaya, color grading area, berkas cahaya & vignette (ruang layar)
    drawAtmosphere(engine)
}

// ---------------------------------------------------------------------------
// Tanah, jalan, kolam
// ---------------------------------------------------------------------------

private fun DrawScope.drawGround(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    // Tekstur bioma dasar area (seamless)
    val baseBiome = engine.region.base
    drawRect(groundTexture(baseBiome), topLeft = Offset(left, top), size = Size(right - left, bottom - top))
    val tint = groundTint(engine.region)
    // Warna bioma (hutan lebat, dataran tinggi, salju, pantai) — sama dengan minimap
    run {
        val cell = 500f
        var gx = (left / cell).toInt() - 2
        while (gx * cell < right + cell * 2) {
            var gy = (top / cell).toInt() - 2
            while (gy * cell < bottom + cell * 2) {
                val cx = gx * cell + cell / 2; val cy = gy * cell + cell / 2
                val b = engine.biomeAt(cx, cy)
                val tex = if (b == baseBiome) null else groundTexture(b)
                if (tex != null) {
                    // Tepi lembut: lingkar luar tipis lalu inti penuh
                    drawOval(tex, topLeft = Offset(cx - cell * 0.95f, cy - cell * 0.95f), size = Size(cell * 1.9f, cell * 1.9f), alpha = 0.45f)
                    drawOval(tex, topLeft = Offset(cx - cell * 0.82f, cy - cell * 0.82f), size = Size(cell * 1.64f, cell * 1.64f))
                }
                gy++
            }
            gx++
        }
    }
    // Lapisan noise rumput: petak besar (warna tanah) + petak kecil (tekstur)
    fun cells(cell: Float, block: (gx: Int, gy: Int, h: Int) -> Unit) {
        var gx = (left / cell).toInt() - 1
        while (gx * cell < right + cell) {
            var gy = (top / cell).toInt() - 1
            while (gy * cell < bottom + cell) {
                block(gx, gy, hash(gx, gy))
                gy++
            }
            gx++
        }
    }
    cells(260f) { gx, gy, h ->
        val cx = gx * 260f + (h % 100) / 100f * 260f
        val cy = gy * 260f + ((h / 100) % 100) / 100f * 260f
        val c = tint.patches[h % 4]
        drawOval(c, topLeft = Offset(cx - 150f, cy - 80f), size = Size(300f + (h % 90), 160f + (h % 50)))
    }
    cells(70f) { gx, gy, h ->
        val bx = gx * 70f + (h % 70)
        val by = gy * 70f + ((h / 70) % 70)
        val dark = tint.dark
        val light = tint.light
        if (h % 3 != 0) {
            drawLine(dark, Offset(bx, by), Offset(bx - 4f, by - 10f), strokeWidth = 2f, cap = StrokeCap.Round)
            drawLine(dark, Offset(bx + 4f, by), Offset(bx + 6f, by - 12f), strokeWidth = 2f, cap = StrokeCap.Round)
        }
        if (h % 5 == 0) drawLine(light, Offset(bx + 20f, by + 14f), Offset(bx + 18f, by + 4f), strokeWidth = 2f, cap = StrokeCap.Round)
        if (h % 17 == 0) drawOval(tint.speck, topLeft = Offset(bx - 18f, by - 6f), size = Size(36f, 12f))
    }

    if (engine.region.floor >= 3) drawBordersFloor3(engine, left, top, right, bottom) { a, b -> hash(a, b) }
    else if (engine.region.floor >= 2) drawBordersFloor2(engine, left, top, right, bottom) { a, b -> hash(a, b) } else drawBorders(engine, left, top, right, bottom)
    drawGroundFeatures(engine, left, top, right, bottom)

    // Jalan tanah: bayangan lembut, tepi, permukaan, garis roda, kerikil
    val join = androidx.compose.ui.graphics.StrokeJoin.Round
    engine.paths.forEach { p ->
        val path = Path().apply {
            moveTo(p.first().x, p.first().y)
            p.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, Color(0x22000000), style = Stroke(width = 150f, cap = StrokeCap.Round, join = join))
        drawPath(path, Color(0xFFA48A5C), style = Stroke(width = 124f, cap = StrokeCap.Round, join = join))
        drawPath(path, GroundTextures.path, style = Stroke(width = 108f, cap = StrokeCap.Round, join = join))
        drawPath(path, Color(0x22FFF3D6), style = Stroke(width = 50f, cap = StrokeCap.Round, join = join))
        drawPath(path, Color(0x33A48A5C), style = Stroke(width = 4f, cap = StrokeCap.Round, join = join, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(30f, 22f))))
        // Kerikil deterministik di sepanjang jalan
        p.zipWithNext().forEachIndexed { si, (a, b) ->
            val len = kotlin.math.hypot(b.x - a.x, b.y - a.y)
            var d = 0f
            var i = 0
            while (d < len) {
                val h = hash(si * 131 + i, p.size * 7)
                val t = d / len
                val px = a.x + (b.x - a.x) * t + ((h % 80) - 40)
                val py = a.y + (b.y - a.y) * t + (((h / 80) % 80) - 40)
                if (px in left - 50f..right + 50f && py in top - 50f..bottom + 50f) {
                    drawOval(Color(0xFF9E8A66), topLeft = Offset(px - 4f, py - 2.5f), size = Size(8f + h % 5, 5f))
                    drawOval(Color(0x66FFFFFF), topLeft = Offset(px - 3f, py - 2.5f), size = Size(3f, 1.6f))
                }
                d += 34f
                i++
            }
        }
    }

    drawLake(engine)
    if (engine.region.landmark == Landmark.RUINS) withTransform({ scale(2.4f, 2.4f, pivot = engine.region.hub) }) { drawRuins(engine, engine.region.hub) }
    if (engine.region.landmark == Landmark.LABYRINTH) drawDungeonFloor(left, top, right, bottom, engine.time, engine)
    if (engine.region.landmark == Landmark.LABYRINTH && Dungeon.floor == 2) drawFinalBossHall(engine)
    if (engine.region.landmark == Landmark.LABYRINTH && Dungeon.floor >= 3) drawRootThroneHall(engine)
    drawBossAltars(engine, left, top, right, bottom)
}

/** Lantai labirin terang (ubin batu biru-abu) kontras dengan dinding batu pasir hangat, plus detail. */
private fun DrawScope.drawDungeonFloor(left: Float, top: Float, right: Float, bottom: Float, time: Float, engine: FieldEngine) {
    val b = Dungeon.bounds
    if (b.right < left || b.left > right || b.bottom < top || b.top > bottom) return
    val f3 = Dungeon.floor >= 3
    val f2 = Dungeon.floor == 2
    drawRect(Color(0x33000000), topLeft = Offset(b.left - 60f, b.top - 40f), size = Size(b.width + 120f, b.height + 120f))
    drawRect(if (f3) Color(0xFF5E6E56) else if (f2) Color(0xFF8C5A4A) else Color(0xFFA9C3CC), topLeft = Offset(b.left, b.top), size = Size(b.width, b.height))
    // Ubin 100: pola papan catur halus + nat
    val tile = 100f
    var x = kotlin.math.max(b.left, (left / tile).toInt() * tile)
    while (x < kotlin.math.min(b.right, right + tile)) {
        var y = kotlin.math.max(b.top, (top / tile).toInt() * tile)
        while (y < kotlin.math.min(b.bottom, bottom + tile)) {
            val ix = (x / tile).toInt(); val iy = (y / tile).toInt()
            val h = hash(ix, iy)
            val base = if (f3) (if ((ix + iy) % 2 == 0) Color(0xFF6E7F66) else Color(0xFF627258)) else if (f2) (if ((ix + iy) % 2 == 0) Color(0xFF9C6A56) else Color(0xFF8A5A48)) else if ((ix + iy) % 2 == 0) Color(0xFFB7CFD6) else Color(0xFFA3BEC8)
            drawRect(if (h % 11 == 0) (if (f3) Color(0xFF4E5E44) else if (f2) Color(0xFF7A4A3A) else Color(0xFF94B1BC)) else base, topLeft = Offset(x + 2f, y + 2f), size = Size(tile - 4f, tile - 4f))
            if (h % 13 == 0) drawLine(Color(0x66566E78), Offset(x + 18f, y + 24f), Offset(x + 70f, y + 64f), strokeWidth = 2.5f) // retak
            if (h % 29 == 0) drawCircle(if (f3) Color(0x6666BB6A) else if (f2) Color(0x66FF7043) else Color(0x5581D4FA), radius = 22f, center = Offset(x + 50f, y + 50f)) // genangan / bara / spora
            if (f3 && h % 17 == 0) drawOval(Color(0x885E8A3A), topLeft = Offset(x + 10f, y + 60f), size = Size(70f, 26f)) // lumut
            y += tile
        }
        x += tile
    }
    // Karpet merah di lorong ruang boss + lantai ruang boss berpola
    val br = Dungeon.bossRoom
    drawRect(Color(0xFFD9C9A8), topLeft = br.topLeft, size = br.size)
    var bx = br.left
    while (bx < br.right) { drawLine(Color(0x33A08050), Offset(bx, br.top), Offset(bx, br.bottom), strokeWidth = 3f); bx += 140f }
    drawRect(Brush.verticalGradient(listOf(Color(0xFFC62828), Color(0xFF8E1B1B))), topLeft = Offset(Dungeon.bossAt.x - 130f, Dungeon.bossAt.y), size = Size(260f, br.bottom - Dungeon.bossAt.y + 560f))
    drawRect(Color(0xFFFFC94A), topLeft = Offset(Dungeon.bossAt.x - 130f, Dungeon.bossAt.y), size = Size(260f, br.bottom - Dungeon.bossAt.y + 560f), style = Stroke(6f))
    // Lingkaran sihir di ruang boss
    val c = Dungeon.bossAt
    val glow = 0.6f + sin(time * 1.5f) * 0.2f
    drawCircle(Color(0xFFB71C1C).copy(alpha = 0.45f * glow), radius = 380f, center = c, style = Stroke(10f))
    drawCircle(Color(0xFFFF5252).copy(alpha = 0.35f * glow), radius = 300f, center = c, style = Stroke(4f))
    for (i in 0 until 6) {
        val a = time * 0.3f + i * 1.047f
        drawCircle(Color(0xFFFF8A80).copy(alpha = 0.6f * glow), radius = 18f, center = Offset(c.x + cos(a) * 340f, c.y + sin(a) * 340f * 0.6f))
    }
    // Rune biru di lantai persimpangan
    Dungeon.pillars.forEachIndexed { i, p ->
        if (i % 3 != 0 || p.x < left - 200f || p.x > right + 200f || p.y < top - 200f || p.y > bottom + 200f) return@forEachIndexed
        val q = Offset(p.x + 300f * (if (i % 2 == 0) 1f else -1f) * 0.5f, p.y + 280f)
        if (Dungeon.blocked(q.x, q.y, 40f)) return@forEachIndexed
        val g = 0.5f + sin(time * 2f + i) * 0.3f
        drawCircle(Color(0xFF4FC3F7).copy(alpha = 0.35f * g), radius = 46f, center = q, style = Stroke(3f))
        drawPath(Path().apply { moveTo(q.x, q.y - 30f); lineTo(q.x + 26f, q.y + 16f); lineTo(q.x - 26f, q.y + 16f); close() }, Color(0xFF4FC3F7).copy(alpha = 0.3f * g), style = Stroke(3f))
    }
    // Dekorasi sel buntu: tulang, peti, tong, jamur kristal
    Dungeon.deadEnds.forEachIndexed { i, p ->
        if (p.x < left - 300f || p.x > right + 300f || p.y < top - 300f || p.y > bottom + 300f) return@forEachIndexed
        when (i % 4) {
            0 -> { // peti harta
                drawRect(Color(0xFF8D5A2B), topLeft = Offset(p.x - 40f, p.y - 30f), size = Size(80f, 50f))
                drawRect(Color(0xFFFFC94A), topLeft = Offset(p.x - 40f, p.y - 30f), size = Size(80f, 50f), style = Stroke(4f))
                drawRect(Color(0xFFFFC94A), topLeft = Offset(p.x - 6f, p.y - 14f), size = Size(12f, 14f))
            }
            1 -> { // tumpukan tulang
                listOf(-20f to 0f, 14f to 8f, 0f to -12f).forEach { (dx, dy) ->
                    drawLine(Color(0xFFF5F0E1), Offset(p.x + dx - 22f, p.y + dy), Offset(p.x + dx + 22f, p.y + dy + 6f), strokeWidth = 7f, cap = StrokeCap.Round)
                }
                drawCircle(Color(0xFFF5F0E1), radius = 14f, center = Offset(p.x - 30f, p.y - 20f))
                drawCircle(Color(0xFF3E2723), radius = 3.5f, center = Offset(p.x - 34f, p.y - 22f)); drawCircle(Color(0xFF3E2723), radius = 3.5f, center = Offset(p.x - 26f, p.y - 22f))
            }
            2 -> { // tong & peti kayu
                drawOval(Color(0xFF7B4F2C), topLeft = Offset(p.x - 30f, p.y - 50f), size = Size(60f, 70f))
                drawLine(Color(0xFF3E2723), Offset(p.x - 30f, p.y - 30f), Offset(p.x + 30f, p.y - 30f), strokeWidth = 4f)
                drawLine(Color(0xFF3E2723), Offset(p.x - 30f, p.y), Offset(p.x + 30f, p.y), strokeWidth = 4f)
                drawRect(Color(0xFFA1887F), topLeft = Offset(p.x + 34f, p.y - 30f), size = Size(50f, 46f))
                drawRect(Color(0xFF5D4037), topLeft = Offset(p.x + 34f, p.y - 30f), size = Size(50f, 46f), style = Stroke(3f))
            }
            else -> { // kristal bercahaya
                val g = 0.7f + sin(time * 2.5f + i) * 0.3f
                drawCircle(Brush.radialGradient(listOf(Color(0x8880DEEA), Color.Transparent), center = p, radius = 90f), radius = 90f, center = p)
                listOf(-18f to 50f, 0f to 70f, 20f to 44f).forEach { (dx, h) ->
                    drawPath(Path().apply { moveTo(p.x + dx - 10f, p.y); lineTo(p.x + dx, p.y - h * g); lineTo(p.x + dx + 10f, p.y); close() }, Color(0xFF80DEEA))
                }
            }
        }
    }
    // Gerbang timur: pilar + obor
    val e = Dungeon.entrance
    listOf(-330f, 330f).forEach { dy ->
        val px = e.x - 60f; val py = e.y + dy
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFF0E2C2), Color(0xFFB79A6A)), startX = px, endX = px + 120f), topLeft = Offset(px, py - 300f), size = Size(120f, 300f))
        drawRect(Color(0xFF6D5434), topLeft = Offset(px, py - 300f), size = Size(120f, 300f), style = Stroke(4f))
        val f = 0.8f + sin(time * 9f + dy) * 0.2f
        drawCircle(Brush.radialGradient(listOf(Color(0xCCFFB74D), Color.Transparent), center = Offset(px + 60f, py - 330f), radius = 90f * f), radius = 90f * f, center = Offset(px + 60f, py - 330f))
        drawCircle(Color(0xFFFFE082), radius = 14f * f, center = Offset(px + 60f, py - 330f))
    }
    drawDungeonPortal(engine, time)
}

/** Portal berputar di depan pintu labirin. Tertutup = berganti warna 4 kesulitan; terbuka = warna kesulitan terpilih. */
private fun DrawScope.drawDungeonPortal(engine: FieldEngine, time: Float) {
    val p = Dungeon.portal
    val diffs = DungeonDifficulty.entries
    val col = if (engine.dungeonOpen) engine.dungeonDiff.color else {
        val f = (time * 0.6f) % diffs.size
        val i = f.toInt()
        androidx.compose.ui.graphics.lerp(diffs[i].color, diffs[(i + 1) % diffs.size].color, f - i)
    }
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f), Color.Transparent), center = p, radius = 260f), radius = 260f, center = p)
    drawOval(col.copy(alpha = 0.35f), topLeft = Offset(p.x - 170f, p.y - 60f), size = Size(340f, 120f))
    for (k in 0 until 3) {
        val r = 150f - k * 34f
        rotate((time * (60f + k * 40f) * (if (k % 2 == 0) 1f else -1f)) % 360f, pivot = Offset(p.x, p.y - 150f)) {
            drawArc(col.copy(alpha = 0.9f - k * 0.2f), 0f, 250f, false, topLeft = Offset(p.x - r * 0.75f, p.y - 150f - r), size = Size(r * 1.5f, r * 2f), style = Stroke(10f - k * 2f, cap = StrokeCap.Round))
        }
    }
    drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), col.copy(alpha = 0.6f), Color.Transparent), center = Offset(p.x, p.y - 150f), radius = 110f), topLeft = Offset(p.x - 80f, p.y - 260f), size = Size(160f, 220f))
    // Penghalang pintu bila belum memilih kesulitan
    if (!engine.dungeonOpen) {
        val br = Dungeon.barrier
        drawRect(Brush.horizontalGradient(listOf(col.copy(alpha = 0.15f), col.copy(alpha = 0.55f), col.copy(alpha = 0.15f)), startX = br.left, endX = br.right), topLeft = Offset(br.left, br.top - 220f), size = Size(br.width, br.height + 220f))
    }
}

/** Dinding batu pasir hangat setinggi 220 (tampak depan + atas), dengan obor & lumut. */
private fun DrawScope.drawDungeonWall(r: androidx.compose.ui.geometry.Rect) {
    val hgt = 220f
    val f3 = Dungeon.floor >= 3
    val f2 = Dungeon.floor == 2
    drawRect(Color(0x55000000), topLeft = Offset(r.left, r.bottom - 10f), size = Size(r.width, 40f))
    // Sisi depan (Floor 2: basal merah gelap, Floor 3: batu hijau berlumut)
    drawRect(Brush.verticalGradient(if (f3) listOf(Color(0xFF6A7A5E), Color(0xFF2E3A26)) else if (f2) listOf(Color(0xFF9A4636), Color(0xFF4E1E16)) else listOf(Color(0xFFD9C08E), Color(0xFF9C7B4C)), startY = r.bottom - hgt, endY = r.bottom), topLeft = Offset(r.left, r.bottom - hgt), size = Size(r.width, hgt))
    // Garis bata
    var yy = r.bottom - hgt + 44f
    var row = 0
    while (yy < r.bottom) {
        drawLine(Color(0x665C4326), Offset(r.left, yy), Offset(r.right, yy), strokeWidth = 3f)
        var xx = r.left + (if (row % 2 == 0) 0f else 60f)
        while (xx < r.right) { drawLine(Color(0x555C4326), Offset(xx, yy - 44f), Offset(xx, yy), strokeWidth = 2f); xx += 120f }
        yy += 44f; row++
    }
    // Lumut di kaki dinding
    var mx = r.left + 30f
    while (mx < r.right - 30f) {
        val h = hash(mx.toInt(), r.bottom.toInt())
        if (h % 3 == 0) drawOval(Color(0xAA6E9B47), topLeft = Offset(mx - 30f, r.bottom - 26f), size = Size(60f + h % 30, 26f))
        mx += 90f
    }
    // Obor di dinding horizontal panjang
    if (r.width > 400f) {
        var tx = r.left + 300f
        while (tx < r.right - 150f) {
            val ty = r.bottom - hgt + 70f
            drawRect(Color(0xFF4E342E), topLeft = Offset(tx - 6f, ty), size = Size(12f, 40f))
            drawCircle(Brush.radialGradient(listOf(Color(0xCCFFB74D), Color.Transparent), center = Offset(tx, ty - 6f), radius = 70f), radius = 70f, center = Offset(tx, ty - 6f))
            drawCircle(Color(0xFFFFE082), radius = 10f, center = Offset(tx, ty - 4f))
            tx += 600f
        }
    }
    // Akar raksasa melilit dinding (Floor 3)
    if (f3) {
        var rx = r.left + 80f
        while (rx < r.right - 60f) {
            val h = hash(rx.toInt(), r.top.toInt())
            if (h % 2 == 0) {
                val root = Path().apply {
                    moveTo(rx, r.top - hgt)
                    cubicTo(rx + 30f, r.top - hgt + 60f, rx - 40f, r.bottom - hgt * 0.5f, rx + 10f + h % 40, r.bottom)
                }
                drawPath(root, Color(0xFF3E2A1A), style = Stroke(22f, cap = StrokeCap.Round))
                drawPath(root, Color(0xFF6D4C30), style = Stroke(10f, cap = StrokeCap.Round))
            }
            rx += 170f
        }
    }
    // Sisi atas (lebih terang) + bibir
    drawRect(if (f3) Color(0xFF7E8E6E) else if (f2) Color(0xFFB8604C) else Color(0xFFF2E3C0), topLeft = Offset(r.left, r.top - hgt), size = Size(r.width, r.height))
    drawRect(if (f3) Color(0xFF1E2A18) else if (f2) Color(0xFF3E1610) else Color(0xFF8A6A3E), topLeft = Offset(r.left, r.top - hgt), size = Size(r.width, r.height), style = Stroke(3f))
    drawRect(Color(0x55FFFFFF), topLeft = Offset(r.left, r.top - hgt), size = Size(r.width, 6f))
}

/** Pegunungan di utara + hutan lebat/tebing di batas lain. */
private fun DrawScope.drawBorders(engine: FieldEngine, left: Float, top: Float, right: Float, bottom: Float) {
    val w = engine.worldW
    val h = engine.worldH
    // Tanah di luar dunia
    drawRect(Color(0xFF2E5320), topLeft = Offset(-600f, h), size = Size(w + 1200f, 600f))
    drawRect(Color(0xFF2E5320), topLeft = Offset(-600f, -200f), size = Size(600f, h + 200f))
    drawRect(Color(0xFF2E5320), topLeft = Offset(w, -200f), size = Size(600f, h + 200f))
    // Pegunungan utara (bila terlihat)
    if (top < 150f) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF9FC9EE), Color(0xFFD7ECF8)), startY = -900f, endY = 0f), topLeft = Offset(-600f, -900f), size = Size(w + 1200f, 900f))
        // Lapisan jauh (kebiruan) lalu lapisan dekat
        listOf(Triple(0.55f, Color(0xFF7E9CB8), 220f), Triple(1f, Color(0xFF6D7F6A), 300f)).forEachIndexed { layer, (k, col, step) ->
            var x = -600f + layer * 90f
            var i = 0
            while (x < w + 600f) {
                val hh = hash(i, layer + 11)
                val peak = (260f + (hh % 260)) * k + 60f
                val baseY = 20f
                if (x + step > left - 300f && x - step < right + 300f) {
                    val tri = Path().apply {
                        moveTo(x - step, baseY); lineTo(x, baseY - peak); lineTo(x + step, baseY); close()
                    }
                    drawPath(tri, col)
                    // Sisi gelap (bayangan)
                    drawPath(Path().apply { moveTo(x, baseY - peak); lineTo(x + step, baseY); lineTo(x + step * 0.2f, baseY); close() }, Color(0x33000000))
                    // Puncak salju
                    val snow = peak * 0.28f
                    drawPath(Path().apply {
                        moveTo(x - step * snow / peak, baseY - peak + snow)
                        lineTo(x, baseY - peak)
                        lineTo(x + step * snow / peak, baseY - peak + snow)
                        lineTo(x + step * snow / peak * 0.4f, baseY - peak + snow * 0.75f)
                        lineTo(x, baseY - peak + snow * 1.1f)
                        lineTo(x - step * snow / peak * 0.5f, baseY - peak + snow * 0.8f)
                        close()
                    }, Color(0xFFF5F9FC))
                }
                x += step * 1.1f
                i++
            }
        }
        // Kaki gunung berbatu
        drawRect(Brush.verticalGradient(listOf(Color(0xFF55704A), Color(0x0079B043)), startY = 0f, endY = 120f), topLeft = Offset(-600f, 0f), size = Size(w + 1200f, 120f))
    }
    // Hutan lebat di tepi barat/timur/selatan
    fun pineRow(x0: Float, y0: Float, x1: Float, y1: Float, seed: Int) {
        val n = (kotlin.math.hypot(x1 - x0, y1 - y0) / 70f).toInt()
        for (i in 0..n) {
            val t = i / n.toFloat().coerceAtLeast(1f)
            val hh = hash(i, seed)
            val px = x0 + (x1 - x0) * t + (hh % 50) - 25f
            val py = y0 + (y1 - y0) * t + ((hh / 50) % 50) - 25f
            if (px !in left - 120f..right + 120f || py !in top - 60f..bottom + 260f) continue
            val k = 1f + (hh % 40) / 100f
            for (j in 0 until 3) {
                val wdt = (60f - j * 14f) * k
                val base = py - j * 38f * k
                drawPath(Path().apply { moveTo(px - wdt, base); lineTo(px + wdt, base); lineTo(px, base - 70f * k); close() }, if (j % 2 == 0) Color(0xFF1E4D2B) else Color(0xFF24603A))
            }
        }
    }
    pineRow(-40f, 60f, -40f, h, 3)
    pineRow(w + 40f, 60f, w + 40f, h, 5)
    pineRow(0f, h + 60f, w, h + 60f, 7)
}

/** Reruntuhan Kuno: lantai batu pecah, cincin pilar patah, kristal liar ungu. */
private fun DrawScope.drawRuins(engine: FieldEngine, c: Offset) {
    val t = engine.time
    drawOval(Color(0x55B8AFA0), topLeft = Offset(c.x - 230f, c.y - 130f), size = Size(460f, 260f))
    for (i in 0 until 14) {
        val a = i * 0.9f
        val px = c.x + kotlin.math.cos(a) * (40f + i * 11f)
        val py = c.y + kotlin.math.sin(a) * (24f + i * 6f)
        drawRect(Color(0xFFA39A8A), topLeft = Offset(px - 22f, py - 12f), size = Size(44f, 24f))
        drawRect(Color(0x33000000), topLeft = Offset(px - 22f, py + 8f), size = Size(44f, 4f))
    }
    for (i in 0 until 10) {
        val a = i * (2f * kotlin.math.PI.toFloat() / 10f)
        val px = c.x + kotlin.math.cos(a) * 190f
        val py = c.y + kotlin.math.sin(a) * 105f
        val h = if (i % 3 == 0) 130f else 40f + (i * 17 % 50)
        drawOval(Color(0x44000000), topLeft = Offset(px - 26f, py - 8f), size = Size(52f, 16f))
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFD8D0C0), Color(0xFF8F877A)), startX = px - 18f, endX = px + 18f), topLeft = Offset(px - 18f, py - h), size = Size(36f, h))
        drawOval(Color(0xFFE6DFD2), topLeft = Offset(px - 18f, py - h - 7f), size = Size(36f, 14f))
        drawRect(Color(0xFF6E8B4A), topLeft = Offset(px - 18f, py - h - 2f), size = Size(36f, 5f))
    }
    val glow = 0.8f + kotlin.math.sin(t * 2f) * 0.2f
    drawCircle(Brush.radialGradient(listOf(Color(0x889C6BFF), Color.Transparent), center = Offset(c.x, c.y - 30f), radius = 120f * glow), radius = 120f * glow, center = Offset(c.x, c.y - 30f))
    listOf(-22f to 60f, 0f to 85f, 20f to 55f, 36f to 40f).forEach { (dx, h) ->
        val x = c.x + dx
        val y = c.y
        drawPath(Path().apply { moveTo(x, y - h); lineTo(x + 10f, y - 10f); lineTo(x, y); lineTo(x - 10f, y - 10f); close() }, Brush.verticalGradient(listOf(Color(0xFFE9DDFF), Color(0xFF9C6BFF)), startY = y - h, endY = y))
    }
}

private fun DrawScope.drawLake(engine: FieldEngine) {
    val (c, r) = engine.pond ?: return
    val t = engine.time
    // Pasir tepi, rumput basah, air dangkal → dalam
    drawOval(Color(0xFF8DB255), topLeft = Offset(c.x - r.x - 34f, c.y - r.y - 24f), size = Size(r.x * 2 + 68f, r.y * 2 + 48f))
    drawOval(Color(0xFFE6D5A8), topLeft = Offset(c.x - r.x - 16f, c.y - r.y - 10f), size = Size(r.x * 2 + 32f, r.y * 2 + 20f))
    drawOval(
        Brush.radialGradient(listOf(Color(0xFF0B5D8F), Color(0xFF1E88C8), Color(0xFF67C3E8)), center = c, radius = r.x * 1.05f),
        topLeft = Offset(c.x - r.x, c.y - r.y), size = Size(r.x * 2, r.y * 2),
    )
    // Pantulan langit
    drawOval(Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color.Transparent), startY = c.y - r.y, endY = c.y), topLeft = Offset(c.x - r.x * 0.8f, c.y - r.y * 0.9f), size = Size(r.x * 1.6f, r.y * 0.8f))
    // Riak bergerak
    for (i in 0 until 4) {
        val p = ((t * 0.25f + i * 0.25f) % 1f)
        val rx = r.x * (0.15f + p * 0.5f)
        val ox = c.x + ((i * 97) % 200 - 100).toFloat()
        val oy = c.y + ((i * 53) % 120 - 60).toFloat()
        drawOval(Color.White.copy(alpha = 0.35f * (1f - p)), topLeft = Offset(ox - rx, oy - rx * 0.35f), size = Size(rx * 2, rx * 0.7f), style = Stroke(width = 2.5f))
    }
    // Kilau
    for (i in 0 until 10) {
        val a = (sin(t * 2f + i * 1.7f) + 1f) / 2f
        val sx = c.x + ((i * 131) % (r.x * 1.4f).toInt()) - r.x * 0.7f
        val sy = c.y + ((i * 71) % (r.y * 1.2f).toInt()) - r.y * 0.6f
        drawLine(Color.White.copy(alpha = a * 0.7f), Offset(sx - 6f, sy), Offset(sx + 6f, sy), strokeWidth = 2f)
    }
    // Teratai & alang-alang
    listOf(Offset(-180f, 60f), Offset(140f, -80f), Offset(220f, 90f), Offset(-60f, -120f)).forEachIndexed { i, o ->
        val lp = c + o
        drawCircle(Color(0xFF4CAF50), radius = 16f, center = lp)
        drawPath(Path().apply { moveTo(lp.x, lp.y); lineTo(lp.x + 16f, lp.y - 4f); lineTo(lp.x + 16f, lp.y + 4f); close() }, Color(0xFF0B5D8F))
        if (i % 2 == 0) drawCircle(Color(0xFFF8BBD0), radius = 5f, center = lp + Offset(-4f, -3f))
    }
    for (i in 0 until 14) {
        val ang = i / 14f * 6.283f
        val bx = c.x + kotlin.math.cos(ang) * (r.x + 6f)
        val by = c.y + kotlin.math.sin(ang) * (r.y + 4f)
        if (i % 3 == 0) {
            val sway = sin(t * 1.5f + i) * 3f
            drawLine(Color(0xFF558B2F), Offset(bx, by), Offset(bx + sway, by - 34f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawOval(Color(0xFF6D4C41), topLeft = Offset(bx + sway - 3f, by - 44f), size = Size(6f, 14f))
        }
    }
}

/** Bayangan awan yang melintas di tanah. */
private fun DrawScope.drawCloudShadows(time: Float, left: Float, top: Float, right: Float, bottom: Float) {
    for (i in 0 until 6) {
        val h = hash(i, 99)
        val spanX = right - left + 800f
        val spanY = bottom - top + 400f
        val x = left + ((h % 3600) + time * 18f) % spanX - 400f
        val y = top + ((h / 3600) % 4000) / 4000f * spanY - 200f
        if (x + 400f < left || x - 400f > right || y + 200f < top || y - 200f > bottom) continue
        drawOval(Color(0x14000000), topLeft = Offset(x - 260f, y - 90f), size = Size(520f, 180f))
        drawOval(Color(0x10000000), topLeft = Offset(x - 120f, y - 140f), size = Size(300f, 150f))
    }
}

/** Awan tipis di atas (paralaks), menambah kedalaman. */
private fun DrawScope.drawClouds(time: Float, left: Float, top: Float, right: Float, bottom: Float) {
    for (i in 0 until 5) {
        val h = hash(i, 313)
        val spanX = right - left + 900f
        val spanY = bottom - top + 300f
        val x = left + ((h % 3600) + time * 30f) % spanX - 450f
        val y = top + ((h / 3600) % 4000) / 4000f * spanY - 150f
        if (x + 300f < left || x - 300f > right || y + 150f < top || y - 150f > bottom) continue
        val a = 0.16f
        drawOval(Color.White.copy(alpha = a), topLeft = Offset(x - 170f, y - 40f), size = Size(340f, 90f))
        drawOval(Color.White.copy(alpha = a), topLeft = Offset(x - 90f, y - 90f), size = Size(200f, 120f))
        drawOval(Color.White.copy(alpha = a * 0.8f), topLeft = Offset(x + 20f, y - 70f), size = Size(170f, 100f))
    }
}

// ---------------------------------------------------------------------------
// Dekorasi
// ---------------------------------------------------------------------------

private fun DrawScope.drawDecor(d: Decor, time: Float) {
    val k = d.size
    when (d.type) {
        DecorType.TREE -> {
            castShadow(d.x, d.y, 170f * k, 38f * k, 0.25f)
            // Akar + batang bertekstur
            drawPath(Path().apply {
                moveTo(d.x - 22f * k, d.y + 2f * k); quadraticTo(d.x - 10f * k, d.y - 10f * k, d.x - 11f * k, d.y - 90f * k)
                lineTo(d.x + 11f * k, d.y - 90f * k); quadraticTo(d.x + 10f * k, d.y - 10f * k, d.x + 24f * k, d.y + 2f * k); close()
            }, Brush.horizontalGradient(listOf(Color(0xFF9C7A5B), Color(0xFF6D4C41), Color(0xFF4E342E)), startX = d.x - 20f * k, endX = d.x + 20f * k))
            drawLine(Color(0x553E2723), Offset(d.x - 3f * k, d.y - 20f * k), Offset(d.x - 2f * k, d.y - 70f * k), strokeWidth = 2f)
            drawLine(Color(0x553E2723), Offset(d.x + 5f * k, d.y - 34f * k), Offset(d.x + 4f * k, d.y - 80f * k), strokeWidth = 2f)
            val sway = sin(time * 0.8f + d.x * 0.01f) * 3f
            val greens = when (d.variant) {
                0 -> listOf(Color(0xFF1F5E2A), Color(0xFF2E7D32), Color(0xFF43A047), Color(0xFF7CC576))
                1 -> listOf(Color(0xFF2E5A16), Color(0xFF3F7A1F), Color(0xFF6A9E2E), Color(0xFF9CCC65))
                else -> listOf(Color(0xFF14481A), Color(0xFF256D2E), Color(0xFF3E9445), Color(0xFF8BD18B))
            }
            val cy = d.y - 150f * k
            // Kanopi berlapis: gelap (bawah/kanan) → terang (atas/kiri)
            drawCircle(greens[0], radius = 74f * k, center = Offset(d.x + 6f * k + sway, cy + 24f * k))
            drawCircle(greens[0], radius = 50f * k, center = Offset(d.x + 44f * k + sway, cy + 18f * k))
            drawCircle(greens[1], radius = 58f * k, center = Offset(d.x - 30f * k + sway, cy + 2f * k))
            drawCircle(greens[1], radius = 54f * k, center = Offset(d.x + 32f * k + sway, cy - 2f * k))
            drawCircle(greens[2], radius = 44f * k, center = Offset(d.x - 12f * k + sway, cy - 30f * k))
            drawCircle(greens[2], radius = 30f * k, center = Offset(d.x - 44f * k + sway, cy - 8f * k))
            drawCircle(greens[3].copy(alpha = 0.8f), radius = 22f * k, center = Offset(d.x - 22f * k + sway, cy - 44f * k))
            // Tekstur daun
            for (i in 0 until 7) {
                val a = i * 0.9f + d.variant
                drawCircle(greens[3].copy(alpha = 0.35f), radius = 6f * k, center = Offset(d.x + sway + kotlin.math.cos(a) * 46f * k, cy + kotlin.math.sin(a) * 30f * k - 8f * k))
            }
        }
        DecorType.PINE -> {
            castShadow(d.x, d.y, 110f * k, 26f * k, 0.24f)
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF795548), Color(0xFF4E342E)), startX = d.x - 8f * k, endX = d.x + 8f * k), topLeft = Offset(d.x - 8f * k, d.y - 40f * k), size = Size(16f * k, 42f * k))
            for (i in 0 until 4) {
                val w = (74f - i * 15f) * k
                val base = d.y - (32f + i * 36f) * k
                val tri = Path().apply { moveTo(d.x - w, base); lineTo(d.x + w, base); lineTo(d.x, base - 64f * k); close() }
                drawPath(tri, Brush.verticalGradient(listOf(Color(0xFF4CAF50), Color(0xFF1B5E20)), startY = base - 64f * k, endY = base))
                // Sisi terkena cahaya
                drawPath(Path().apply { moveTo(d.x - w, base); lineTo(d.x - w * 0.15f, base); lineTo(d.x, base - 64f * k); close() }, Color(0x22FFFFFF))
                // Tepi bergerigi
                drawLine(Color(0x551B5E20), Offset(d.x - w, base), Offset(d.x + w, base), strokeWidth = 3f)
            }
        }
        DecorType.ROCK -> {
            castShadow(d.x, d.y, 84f * k, 20f * k, 0.22f)
            val rock = Path().apply {
                moveTo(d.x - 36f * k, d.y)
                lineTo(d.x - 30f * k, d.y - 34f * k)
                lineTo(d.x - 8f * k, d.y - 52f * k)
                lineTo(d.x + 20f * k, d.y - 46f * k)
                lineTo(d.x + 36f * k, d.y - 20f * k)
                lineTo(d.x + 34f * k, d.y)
                close()
            }
            drawPath(rock, Brush.verticalGradient(listOf(Color(0xFFE3E3E3), Color(0xFFA6A6A6), Color(0xFF6E6E6E)), startY = d.y - 52f * k, endY = d.y))
            drawPath(Path().apply { moveTo(d.x - 8f * k, d.y - 52f * k); lineTo(d.x + 20f * k, d.y - 46f * k); lineTo(d.x + 36f * k, d.y - 20f * k); lineTo(d.x + 34f * k, d.y); lineTo(d.x + 4f * k, d.y); close() }, Color(0x33000000))
            drawLine(Color(0x55424242), Offset(d.x - 2f * k, d.y - 40f * k), Offset(d.x + 8f * k, d.y - 18f * k), strokeWidth = 2f)
            if (d.variant == 0) drawOval(Color(0x996B8E23), topLeft = Offset(d.x - 24f * k, d.y - 50f * k), size = Size(30f * k, 12f * k))
            drawPath(rock, Ink.copy(alpha = 0.5f), style = Stroke(width = 2f))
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
            // Bergoyang tertiup angin
            val sw = sin(time * 1.4f + d.x * 0.005f + d.y * 0.003f) * 4f * k
            drawLine(c, Offset(d.x - 6f * k, d.y), Offset(d.x - 10f * k + sw, d.y - 16f * k), strokeWidth = 3f)
            drawLine(c, Offset(d.x, d.y), Offset(d.x + 1f * k + sw, d.y - 20f * k), strokeWidth = 3f)
            drawLine(c, Offset(d.x + 6f * k, d.y), Offset(d.x + 11f * k + sw, d.y - 14f * k), strokeWidth = 3f)
        }
        else -> drawDecorF2(d, time)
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

internal fun monsterHeight(m: FieldMonster): Float = when (m.def.id) {
    "slime" -> 50f
    "boar" -> 60f
    "wolf" -> 66f
    "hornet" -> 80f
    "kobold" -> 96f
    "treant" -> 140f
    "chief" -> 170f
    "bull" -> 96f
    "toad" -> 70f
    "lizard" -> 62f
    "scorpion" -> 80f
    "taurus" -> 175f
    "taurus_king" -> 240f
    "nepenthes" -> 120f
    "wisp" -> 110f
    "spider" -> 90f
    "gargoyle" -> 150f
    "dark_elf" -> 150f
    "golem" -> 190f
    "nerius" -> 300f
    "moba_turret" -> 360f
    "moba_core" -> 330f
    "moba_minion", "moba_minion_r" -> 104f
    else -> 70f
}

/** Monster dengan animasi halus: berbalik bertahap, melompat saat bergerak, napas saat diam, terhentak saat kena. */
internal fun DrawScope.drawMonster(m: FieldMonster) {
    val f = m.face
    val sx = if (kotlin.math.abs(f) < 0.12f) 0.12f * (if (f < 0f) -1f else 1f) else f
    val hop = kotlin.math.abs(sin(m.animPhase * 1.2f)) * 5f * m.moving
    val breath = sin(m.animPhase * 0.9f) * 0.025f * (1f - m.moving)
    val hit = m.hitFlash
    val sqY = 1f + breath - hit * 0.12f + kotlin.math.abs(sin(m.animPhase * 1.2f)) * 0.04f * m.moving
    val sqX = 1f - breath * 0.6f + hit * 0.1f
    withTransform({
        translate(0f, -hop)
        rotate(hit * 9f * (if (f < 0f) 1f else -1f), pivot = Offset(m.x, m.y))
        scale(sx * sqX, sqY, pivot = Offset(m.x, m.y))
    }) { drawMonsterChibi(m, forceRight = true) }
}

@Suppress("unused")
private fun DrawScope.drawMonsterLegacy(m: FieldMonster) {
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

internal fun DrawScope.drawPet(x: Float, y: Float, time: Float, def: com.aincrad.launcher.domain.model.PetDef, stage: Int) {
    val k = 1f + (stage - 1) * 0.25f
    val kind = def.kind
    val flying = kind == com.aincrad.launcher.domain.model.PetKind.FAIRY || kind == com.aincrad.launcher.domain.model.PetKind.OWL ||
        kind == com.aincrad.launcher.domain.model.PetKind.PHOENIX || kind == com.aincrad.launcher.domain.model.PetKind.DRAGON
    val hover = if (flying) sin(time * 4f) * 5f else kotlin.math.abs(sin(time * 6f)) * -4f
    val cy = y - (if (flying) 34f else 16f) * k + hover
    val body = Color(def.element.color)
    val rim = Color(def.quality.color)
    drawOval(Color.Black.copy(alpha = 0.18f), topLeft = Offset(x - 14f * k, y - 5f), size = Size(28f * k, 10f))
    // Aura kualitas
    drawCircle(Brush.radialGradient(listOf(rim.copy(alpha = 0.35f), Color.Transparent), center = Offset(x, cy), radius = 34f * k), radius = 34f * k, center = Offset(x, cy))
    val wing = (sin(time * 14f) + 1f) / 2f
    when (kind) {
        com.aincrad.launcher.domain.model.PetKind.FOX, com.aincrad.launcher.domain.model.PetKind.WOLF -> {
            // Ekor & telinga
            drawOval(body, topLeft = Offset(x + 8f * k, cy - 4f * k + sin(time * 5f) * 3f), size = Size(22f * k, 10f * k))
            listOf(-1f, 1f).forEach { sx ->
                drawPath(Path().apply { moveTo(x + sx * 4f * k, cy - 10f * k); lineTo(x + sx * 13f * k, cy - 24f * k); lineTo(x + sx * 14f * k, cy - 8f * k); close() }, body)
            }
        }
        com.aincrad.launcher.domain.model.PetKind.PHOENIX, com.aincrad.launcher.domain.model.PetKind.DRAGON, com.aincrad.launcher.domain.model.PetKind.OWL -> {
            listOf(-1f, 1f).forEach { sx ->
                drawPath(Path().apply {
                    moveTo(x + sx * 8f * k, cy - 2f * k)
                    lineTo(x + sx * 30f * k, cy - (14f + wing * 10f) * k)
                    lineTo(x + sx * 22f * k, cy + 6f * k)
                    close()
                }, if (kind == com.aincrad.launcher.domain.model.PetKind.PHOENIX) Color(0xFFFF7043) else body.copy(alpha = 0.85f))
            }
            if (kind == com.aincrad.launcher.domain.model.PetKind.DRAGON) {
                listOf(-1f, 1f).forEach { sx -> drawLine(Color(0xFFFFF59D), Offset(x + sx * 5f * k, cy - 12f * k), Offset(x + sx * 9f * k, cy - 22f * k), 3f) }
            }
        }
        com.aincrad.launcher.domain.model.PetKind.SLIME -> Unit
        com.aincrad.launcher.domain.model.PetKind.FAIRY -> {
            drawOval(Color(0xCCFFFFFF), topLeft = Offset(x - 24f * k, cy - 14f - wing * 4f), size = Size(16f * k, 12f * k))
            drawOval(Color(0xCCFFFFFF), topLeft = Offset(x + 8f * k, cy - 14f - wing * 4f), size = Size(16f * k, 12f * k))
        }
    }
    if (kind == com.aincrad.launcher.domain.model.PetKind.SLIME) {
        drawOval(Brush.radialGradient(listOf(Color.White, body), center = Offset(x - 4f, cy - 4f), radius = 20f * k), topLeft = Offset(x - 16f * k, cy - 12f * k), size = Size(32f * k, 24f * k))
    } else {
        drawCircle(Brush.radialGradient(listOf(Color.White, body), center = Offset(x - 4f, cy - 4f), radius = 18f * k), radius = 15f * k, center = Offset(x, cy))
    }
    drawCircle(rim, radius = 15f * k, center = Offset(x, cy), style = Stroke(width = 2f))
    if (false) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFB2EBF2)), center = Offset(x - 4f, cy - 4f), radius = 18f), radius = 15f, center = Offset(x, cy))
    drawCircle(Ink, radius = 15f, center = Offset(x, cy), style = Stroke(width = 2f))
    drawCircle(Ink, radius = 2.5f, center = Offset(x - 5f, cy - 1f))
    drawCircle(Ink, radius = 2.5f, center = Offset(x + 5f, cy - 1f))
    drawCircle(Color(0x55FF6B6B), radius = 3f, center = Offset(x - 9f, cy + 4f))
    drawCircle(Color(0x55FF6B6B), radius = 3f, center = Offset(x + 9f, cy + 4f))
}

// ---------------------------------------------------------------------------
// Efek
// ---------------------------------------------------------------------------

/** Proyektil serangan jarak jauh: panah (lintasan melengkung), bola sihir berekor, cahaya suci, pisau lempar. */
private fun DrawScope.drawShots(engine: FieldEngine) {
    engine.shots.forEach { s ->
        if (s.target.alive) { s.ex = s.target.x; s.ey = s.target.y - 40f }
        val k = (s.t / s.dur).coerceIn(0f, 1f)
        val arc = if (s.kind == ShotKind.ARROW) sin(k * Math.PI.toFloat()) * 38f else sin(k * Math.PI.toFloat()) * 10f
        val x = s.x0 + (s.ex - s.x0) * k
        val y = s.y0 + (s.ey - s.y0) * k - arc
        // arah gerak (turunan lintasan) untuk memutar panah
        val k2 = (k + 0.04f).coerceAtMost(1f)
        val x2 = s.x0 + (s.ex - s.x0) * k2
        val y2 = s.y0 + (s.ey - s.y0) * k2 - (if (s.kind == ShotKind.ARROW) sin(k2 * Math.PI.toFloat()) * 38f else sin(k2 * Math.PI.toFloat()) * 10f)
        val ang = kotlin.math.atan2(y2 - y, x2 - x)
        val cs = kotlin.math.cos(ang); val sn = kotlin.math.sin(ang)
        val sc = if (s.big) 1.4f else 1f
        fun pt(u: Float, v: Float) = Offset(x + cs * u * sc - sn * v * sc, y + sn * u * sc + cs * v * sc)
        when (s.kind) {
            ShotKind.ARROW -> {
                // jejak angin tipis
                drawLine(s.col.copy(alpha = 0.35f), pt(-60f, 0f), pt(-22f, 0f), strokeWidth = 3f * sc, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(Color(0xFF6D4C41), pt(-26f, 0f), pt(16f, 0f), strokeWidth = 3.2f * sc, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    val a = pt(26f, 0f); val b = pt(14f, -5f); val c = pt(14f, 5f)
                    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
                }, Color(0xFFCFD8DC))
                listOf(-1f, 1f).forEach { sd ->
                    drawPath(androidx.compose.ui.graphics.Path().apply {
                        val a = pt(-26f, 0f); val b = pt(-32f, 6f * sd); val c = pt(-20f, 5f * sd); val d = pt(-16f, 0f)
                        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
                    }, s.col)
                }
            }
            ShotKind.ORB -> {
                for (i in 1..5) {
                    val kk = (k - i * 0.05f).coerceAtLeast(0f)
                    val tx = s.x0 + (s.ex - s.x0) * kk
                    val ty = s.y0 + (s.ey - s.y0) * kk - sin(kk * Math.PI.toFloat()) * 10f
                    drawCircle(s.col.copy(alpha = 0.35f - i * 0.06f), radius = (14f - i * 1.8f) * sc, center = Offset(tx, ty))
                }
                drawCircle(s.col.copy(alpha = 0.35f), radius = 22f * sc, center = Offset(x, y))
                drawCircle(s.col, radius = 12f * sc, center = Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.9f), radius = 5f * sc, center = Offset(x - 3f, y - 3f))
                val spin = engine.time * 9f
                for (i in 0 until 3) {
                    val aa = spin + i * 2.094f
                    drawCircle(Color.White.copy(alpha = 0.8f), radius = 2.4f, center = Offset(x + kotlin.math.cos(aa) * 17f * sc, y + kotlin.math.sin(aa) * 17f * sc))
                }
            }
            ShotKind.HOLY -> {
                drawLine(Color(0x66FFF59D), pt(-50f, 0f), pt(0f, 0f), strokeWidth = 10f * sc, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(Color(0x55FFF59D), radius = 20f * sc, center = Offset(x, y))
                drawCircle(Color(0xFFFFFDE7), radius = 9f * sc, center = Offset(x, y))
                drawLine(Color.White, Offset(x - 14f * sc, y), Offset(x + 14f * sc, y), strokeWidth = 2.5f)
                drawLine(Color.White, Offset(x, y - 14f * sc), Offset(x, y + 14f * sc), strokeWidth = 2.5f)
            }
            ShotKind.DAGGER -> {
                val spin = engine.time * 20f
                val c2 = kotlin.math.cos(spin); val s2 = kotlin.math.sin(spin)
                drawLine(Color(0xFFCFD8DC), Offset(x - c2 * 14f, y - s2 * 14f), Offset(x + c2 * 14f, y + s2 * 14f), strokeWidth = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(s.col.copy(alpha = 0.4f), radius = 16f, center = Offset(x, y))
            }
        }
    }
}

/** Indikator bidik skill (gaya MOBA): lingkar jangkauan di kaki pemain, garis arah, dan lingkar area di titik bidik. */
private fun DrawScope.drawAim(engine: FieldEngine) {
    val a = engine.aimPreview ?: return
    val skill = engine.aimSkill ?: return
    val c = Color(0xFF4FC3F7)
    drawCircle(c.copy(alpha = 0.10f), radius = AIM_RANGE, center = Offset(engine.px, engine.py))
    drawCircle(c.copy(alpha = 0.45f), radius = AIM_RANGE, center = Offset(engine.px, engine.py), style = Stroke(width = 3f))
    drawLine(c.copy(alpha = 0.7f), Offset(engine.px, engine.py - 20f), a, strokeWidth = 6f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    val r = engine.aimRadius(skill)
    val pulse = (sin(engine.time * 6f) + 1f) / 2f
    drawCircle(Color(0xFFFF7043).copy(alpha = 0.18f + pulse * 0.08f), radius = r, center = a)
    drawCircle(Color(0xFFFFAB91), radius = r, center = a, style = Stroke(width = 4f))
    drawCircle(Color.White, radius = 8f, center = a)
}

/** Ketinggian terbang (unit dunia) saat flyAlt = 1. */
const val FLY_HEIGHT = 120f

internal fun DrawScope.drawEffects(engine: FieldEngine) {
    drawShots(engine)
    drawAim(engine)
    engine.effects.forEach { e ->
        val p = (e.t / e.duration).coerceIn(0f, 1f)
        val a = 1f - p
        // Lapisan tambahan agar skill elemen lebih terlihat: kilat cahaya awal + bekas di tanah + serpihan
        val elemCol = when (e.type) {
            EffectType.FIRE -> Color(0xFFFF7043); EffectType.ICE -> Color(0xFF81D4FA); EffectType.EARTH -> Color(0xFFA1887F)
            EffectType.LIGHTNING -> Color(0xFFFFEB3B); EffectType.HOLY -> Color(0xFFFFF59D); EffectType.SHADOW -> Color(0xFFB388FF)
            EffectType.WIND -> Color(0xFF80CBC4); else -> null
        }
        if (elemCol != null) {
            val flash = (1f - p / 0.3f).coerceIn(0f, 1f)
            if (flash > 0f) {
                val fr = e.radius * (1.1f + (1f - flash) * 0.5f)
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = flash * 0.7f), elemCol.copy(alpha = flash * 0.45f), Color.Transparent), center = Offset(e.x, e.y), radius = fr), radius = fr, center = Offset(e.x, e.y))
            }
            val gr = e.radius * (0.6f + p * 0.6f)
            drawOval(elemCol.copy(alpha = a * 0.28f), topLeft = Offset(e.x - gr, e.y + 20f - gr * 0.3f), size = Size(gr * 2f, gr * 0.6f))
            drawOval(elemCol.copy(alpha = a * 0.8f), topLeft = Offset(e.x - gr, e.y + 20f - gr * 0.3f), size = Size(gr * 2f, gr * 0.6f), style = Stroke(width = 5f * a + 1f))
            for (i in 0 until 14) {
                val ang = i * 0.449f + e.x * 0.01f
                val dd = e.radius * (0.2f + p * 1.1f) * (0.6f + (i % 3) * 0.2f)
                drawCircle(if (i % 2 == 0) Color.White.copy(alpha = a) else elemCol.copy(alpha = a), radius = (6f - (i % 3) * 1.5f) * a + 1f,
                    center = Offset(e.x + cos(ang) * dd, e.y + sin(ang) * dd * 0.5f - p * 40f * ((i % 4) / 3f)))
            }
        }
        when (e.type) {
            EffectType.CLEAVE -> {
                // Sapuan lebar di depan pemain: 3 lapis busur bercahaya
                val deg = Math.toDegrees(e.angle.toDouble()).toFloat()
                val sweep = 140f * (0.4f + p * 0.6f)
                for (k in 0 until 3) {
                    val rr = e.radius * (0.55f + k * 0.18f)
                    drawArc(
                        (if (k == 1) Color.White else e.color).copy(alpha = a * (1f - k * 0.25f)), startAngle = deg - 70f, sweepAngle = sweep, useCenter = false,
                        topLeft = Offset(e.x - rr, e.y - rr * 0.6f), size = Size(rr * 2, rr * 1.2f),
                        style = Stroke(width = (14f - k * 4f) * a + 2f, cap = StrokeCap.Round),
                    )
                }
            }
            EffectType.SPARK -> {
                // Percikan benturan di titik kena
                for (i in 0 until 7) {
                    val ang = e.angle + (i - 3) * 0.45f
                    val r0 = e.radius * p * 0.4f
                    val r1 = e.radius * (0.5f + p)
                    drawLine(e.color.copy(alpha = a), Offset(e.x + cos(ang) * r0, e.y + sin(ang) * r0), Offset(e.x + cos(ang) * r1, e.y + sin(ang) * r1), strokeWidth = 3f * a + 1f, cap = StrokeCap.Round)
                }
                drawCircle(Color.White.copy(alpha = a * 0.8f), radius = e.radius * 0.35f * (1f - p), center = Offset(e.x, e.y))
            }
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
            EffectType.WIND -> {
                // Pusaran angin: tiga busur berputar melebar
                for (i in 0 until 3) {
                    val r = e.radius * (0.35f + p * 0.75f) - i * 14f
                    if (r <= 4f) continue
                    drawArc(
                        e.color.copy(alpha = a * (1f - i * 0.25f)), startAngle = p * 540f + i * 120f, sweepAngle = 200f, useCenter = false,
                        topLeft = Offset(e.x - r, e.y - r * 0.55f), size = Size(r * 2, r * 1.1f), style = Stroke(width = 6f * a + 2f, cap = StrokeCap.Round),
                    )
                }
                for (i in 0 until 6) {
                    val ang = p * 9f + i
                    drawLine(Color.White.copy(alpha = a * 0.7f), Offset(e.x + cos(ang) * e.radius * p, e.y + sin(ang) * e.radius * 0.5f * p), Offset(e.x + cos(ang + 0.5f) * e.radius * p, e.y + sin(ang + 0.5f) * e.radius * 0.5f * p), strokeWidth = 2f)
                }
            }
            EffectType.FIRE -> {
                val r = e.radius * (0.5f + p * 0.6f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF176).copy(alpha = a), Color(0xFFFF7043).copy(alpha = a * 0.8f), Color.Transparent), center = Offset(e.x, e.y), radius = r), radius = r, center = Offset(e.x, e.y))
                for (i in 0 until 12) {
                    val ang = i * 0.52f
                    val rise = p * (60f + (i % 4) * 22f)
                    val fx = e.x + cos(ang) * e.radius * 0.6f * (0.4f + (i % 3) * 0.3f)
                    val fy = e.y + sin(ang) * e.radius * 0.25f - rise
                    val fr = (16f - (i % 3) * 4f) * a + 3f
                    drawPath(Path().apply { moveTo(fx - fr, fy); quadraticTo(fx, fy - fr * 3f, fx + fr, fy); quadraticTo(fx, fy + fr * 0.8f, fx - fr, fy); close() },
                        if (i % 2 == 0) Color(0xFFFF7043).copy(alpha = a) else Color(0xFFFFCA28).copy(alpha = a))
                }
            }
            EffectType.ICE -> {
                val r = e.radius * (0.3f + p * 0.8f)
                drawOval(Color(0xFFB3E5FC).copy(alpha = a * 0.35f), topLeft = Offset(e.x - r, e.y - r * 0.45f), size = Size(r * 2, r * 0.9f))
                drawOval(Color.White.copy(alpha = a), topLeft = Offset(e.x - r, e.y - r * 0.45f), size = Size(r * 2, r * 0.9f), style = Stroke(width = 4f))
                for (i in 0 until 10) {
                    val ang = i * 0.628f
                    val cx = e.x + cos(ang) * r * 0.8f
                    val cy = e.y + sin(ang) * r * 0.36f
                    val h = 40f * (1f - p * 0.5f)
                    drawPath(Path().apply { moveTo(cx, cy - h); lineTo(cx + 9f, cy - h * 0.3f); lineTo(cx, cy); lineTo(cx - 9f, cy - h * 0.3f); close() },
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = a), Color(0xFF4FC3F7).copy(alpha = a)), startY = cy - h, endY = cy))
                }
            }
            EffectType.EARTH -> {
                val grow = (p * 3f).coerceAtMost(1f)
                drawOval(Color(0xFF6D4C41).copy(alpha = a * 0.5f), topLeft = Offset(e.x - e.radius, e.y - e.radius * 0.3f + 30f), size = Size(e.radius * 2, e.radius * 0.6f))
                for (i in 0 until 7) {
                    val dx = (i - 3) * e.radius * 0.28f
                    val h = (70f - kotlin.math.abs(i - 3) * 14f) * grow
                    val by = e.y + 34f - kotlin.math.abs(i - 3) * 4f
                    drawPath(Path().apply { moveTo(e.x + dx - 16f, by); lineTo(e.x + dx, by - h); lineTo(e.x + dx + 16f, by); close() },
                        Brush.verticalGradient(listOf(Color(0xFFBCAAA4).copy(alpha = a), Color(0xFF5D4037).copy(alpha = a)), startY = by - h, endY = by))
                }
                for (i in 0 until 8) drawCircle(Color(0xFF8D6E63).copy(alpha = a), radius = 5f, center = Offset(e.x + cos(i * 0.8f) * e.radius * p, e.y + 20f - p * 50f + sin(i * 1.3f) * 10f))
            }
            EffectType.LIGHTNING -> {
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color(0xFFFFEB3B).copy(alpha = a * 0.5f), Color.Transparent), center = Offset(e.x, e.y), radius = e.radius), radius = e.radius, center = Offset(e.x, e.y))
                for (b in 0 until 2) {
                    val path = Path().apply {
                        var x = e.x + (b * 30f - 15f)
                        var y = e.y - 420f
                        moveTo(x, y)
                        var k = 0
                        while (y < e.y) {
                            y += 50f
                            x += if ((k + b + (e.t * 20f).toInt()) % 2 == 0) 22f else -22f
                            lineTo(x, y.coerceAtMost(e.y))
                            k++
                        }
                    }
                    drawPath(path, Color(0xFFFFF59D).copy(alpha = a), style = Stroke(width = 8f, cap = StrokeCap.Round))
                    drawPath(path, Color.White.copy(alpha = a), style = Stroke(width = 3f, cap = StrokeCap.Round))
                }
            }
            EffectType.HOLY -> {
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFFFF59D).copy(alpha = a * 0.8f)), startY = e.y - 400f, endY = e.y), topLeft = Offset(e.x - 30f * a - 10f, e.y - 400f), size = Size(60f * a + 20f, 400f))
                for (i in 0 until 3) {
                    val r = e.radius * ((p + i * 0.33f) % 1f)
                    drawOval(Color(0xFFFFF59D).copy(alpha = a * 0.8f), topLeft = Offset(e.x - r, e.y - r * 0.35f + 30f), size = Size(r * 2, r * 0.7f), style = Stroke(width = 3f))
                }
            }
            EffectType.SHADOW -> {
                val r = e.radius * (0.4f + p * 0.7f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF311B92).copy(alpha = a * 0.6f), Color.Transparent), center = Offset(e.x, e.y), radius = r), radius = r, center = Offset(e.x, e.y))
                for (i in 0 until 10) {
                    val ang = p * 6f + i * 0.628f
                    val px = e.x + cos(ang) * r * 0.8f
                    val py = e.y + sin(ang) * r * 0.45f
                    rotate(Math.toDegrees(ang.toDouble()).toFloat(), pivot = Offset(px, py)) {
                        drawOval(if (i % 2 == 0) Color(0xFF1A0A2E).copy(alpha = a) else e.color.copy(alpha = a), topLeft = Offset(px - 14f, py - 6f), size = Size(28f, 12f))
                    }
                }
            }
            EffectType.DASH -> {
                val dx = cos(e.angle)
                val dy = sin(e.angle)
                for (i in 0 until 4) {
                    val off = (i + 1) * 26f
                    drawLine(e.color.copy(alpha = a * (0.8f - i * 0.18f)), Offset(e.x - dx * off - dy * (i - 1.5f) * 10f, e.y - dy * off + dx * (i - 1.5f) * 10f),
                        Offset(e.x - dx * (off + 40f) - dy * (i - 1.5f) * 10f, e.y - dy * (off + 40f) + dx * (i - 1.5f) * 10f), strokeWidth = 5f * a + 1f, cap = StrokeCap.Round)
                }
            }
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
    val layout = tm.measure(com.aincrad.launcher.ui.i18n.tr(text), style, constraints = Constraints(maxWidth = 600))
    val tl = Offset(x - layout.size.width / 2f, y - layout.size.height / 2f)
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = tl - Offset(6f, 1f), size = Size(layout.size.width + 12f, layout.size.height + 2f), cornerRadius = CornerRadius(8f))
    drawText(layout, topLeft = tl)
}

private fun hash(x: Int, y: Int): Int {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return (h xor (h ushr 16)) and 0x7fffffff
}

internal fun DrawScope.fieldLabel(tm: TextMeasurer, text: String, x: Float, y: Float, color: Color, scale: Float, small: Boolean = false) =
    label(tm, text, x, y, color, scale, small)

internal fun fieldHash(x: Int, y: Int) = hash(x, y)

/** Petarung NPC Colosseum: avatar penuh dengan animasi jalan & ayunan senjata. */
private fun DrawScope.drawNpcFighter(m: FieldMonster, accent: Color) {
    val look = m.npc ?: return
    val yaw = if (m.facingLeft) -(PI / 2).toFloat() else (PI / 2).toFloat()
    val pose = AvatarPose(
        walkPhase = m.walkPhase,
        isWalking = m.moving > 0.3f,
        bob = sin(m.animPhase) * 1.1f,
        swing = if (m.swing > 0f) 1f - m.swing else 0f,
        combo = m.id,
        stance = 1f,
        hurt = m.hitFlash,
        yaw = yaw,
        pitch = 0.35f,
    )
    drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(m.x - 28f, m.y - 8f), size = Size(56f, 16f))
    if (m.castT > 0f) drawCircle(Color(look.charClass.element.color).copy(alpha = 0.35f), radius = 70f, center = Offset(m.x, m.y - 60f))
    drawAvatarAt(look, Color(0xFFE53935), Offset(m.x, m.y), PLAYER_HEIGHT, pose, if (m.facingLeft) -1f else 1f)
}

/** Sekutu panggilan: Roh Api (bola api melayang), Golem Batu, Phoenix. */
private fun DrawScope.drawAlly(a: Ally, t: Float) {
    val x = a.x
    val y = a.y
    val flash = a.hitFlash
    // Unit arena biru (prajurit, menara, inti)
    if (a.mobaKind in 1..4) {
        drawMobaUnit(a.mobaKind, true, x, y, t, a.walkPhase + a.phase * 0.2f, a.swing, if (a.facingLeft) -1f else 1f, a.hp / a.maxHp.coerceAtLeast(1).toFloat())
        if (flash > 0f) drawCircle(Color.White.copy(alpha = flash * 0.35f), radius = 40f, center = Offset(x, y - 60f))
        val w = if (a.mobaKind >= 3) 120f else 46f
        val by = y - mobaUnitHeight(a.mobaKind) - (if (a.mobaKind >= 3) 0f else 12f)
        drawRect(Color(0xAA000000), topLeft = Offset(x - w / 2f, by), size = Size(w, if (a.mobaKind >= 3) 10f else 6f))
        drawRect(Color(0xFF42A5F5), topLeft = Offset(x - w / 2f, by), size = Size(w * a.hp / a.maxHp.coerceAtLeast(1), if (a.mobaKind >= 3) 10f else 6f))
        return
    }
    // Anggota party / pahlawan biru: avatar lengkap dengan animasi jalan & ayunan
    a.look?.let { look ->
        val pose = AvatarPose(
            walkPhase = a.walkPhase,
            isWalking = a.moving > 0.3f,
            bob = sin(a.phase * 0.3f) * 1.1f,
            swing = if (a.swing > 0f) 1f - a.swing else 0f,
            combo = a.id,
            stance = 1f,
            hurt = a.hitFlash,
            yaw = if (a.facingLeft) -(PI / 2).toFloat() else (PI / 2).toFloat(),
            pitch = 0.35f,
        )
        drawOval(Color(0x4429B6F6), topLeft = Offset(x - 34f, y - 10f), size = Size(68f, 20f))
        drawOval(Color(0xFF29B6F6), topLeft = Offset(x - 34f, y - 10f), size = Size(68f, 20f), style = Stroke(2f))
        drawAvatarAt(look, Color(0xFF29B6F6), Offset(x, y), PLAYER_HEIGHT, pose, if (a.facingLeft) -1f else 1f)
        val w = 60f
        val by = y - PLAYER_HEIGHT - 26f
        drawRect(Color(0xAA000000), topLeft = Offset(x - w / 2f, by), size = Size(w, 7f))
        drawRect(Color(0xFF66BB6A), topLeft = Offset(x - w / 2f, by), size = Size(w * a.hp / a.maxHp.coerceAtLeast(1), 7f))
        return
    }
    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(x - 26f, y - 7f), size = Size(52f, 14f))
    when (a.kind) {
        AllyKind.SPIRIT -> {
            val bob = sin(a.phase) * 8f
            val c = Offset(x, y - 70f + bob)
            drawCircle(Brush.radialGradient(listOf(Color(0xAAFFE0B2), Color(0x00FF6D00)), center = c, radius = 50f), radius = 50f, center = c)
            for (i in 0 until 4) {
                val f = sin(t * 9f + i) * 6f
                drawPath(Path().apply { moveTo(c.x - 18f + i * 12f, c.y + 6f); quadraticTo(c.x - 12f + i * 12f, c.y - 40f - f, c.x - 6f + i * 12f, c.y + 6f); close() }, if (i % 2 == 0) Color(0xFFFF6D00) else Color(0xFFFFB74D))
            }
            drawCircle(Color(0xFFFFE082), radius = 16f, center = c)
            drawCircle(Color(0xFF3E2723), radius = 3f, center = Offset(c.x - 5f, c.y - 2f))
            drawCircle(Color(0xFF3E2723), radius = 3f, center = Offset(c.x + 5f, c.y - 2f))
        }
        AllyKind.GOLEM -> {
            val sway = sin(a.phase * 0.5f) * 3f
            drawOval(Color(0xFF757575), topLeft = Offset(x - 34f, y - 40f), size = Size(26f, 40f))
            drawOval(Color(0xFF757575), topLeft = Offset(x + 8f, y - 40f), size = Size(26f, 40f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFA1A1A1), Color(0xFF616161)), startY = y - 140f, endY = y - 30f), topLeft = Offset(x - 46f, y - 140f + sway), size = Size(92f, 104f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f))
            drawOval(Color(0xFF8D8D8D), topLeft = Offset(x - 66f, y - 130f + sway), size = Size(30f, 70f))
            drawOval(Color(0xFF8D8D8D), topLeft = Offset(x + 36f, y - 130f + sway), size = Size(30f, 70f))
            drawRoundRect(Color(0xFF9E9E9E), topLeft = Offset(x - 28f, y - 186f + sway), size = Size(56f, 50f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f))
            val glow = 0.7f + sin(t * 3f) * 0.3f
            drawCircle(Color(0xFF4DD0E1).copy(alpha = glow), radius = 5f, center = Offset(x - 10f, y - 164f + sway))
            drawCircle(Color(0xFF4DD0E1).copy(alpha = glow), radius = 5f, center = Offset(x + 10f, y - 164f + sway))
            drawLine(Color(0x55000000), Offset(x - 20f, y - 110f + sway), Offset(x + 6f, y - 80f + sway), strokeWidth = 3f)
            drawCircle(Color(0x334DD0E1), radius = 22f, center = Offset(x, y - 100f + sway))
        }
        AllyKind.PHOENIX -> {
            val bob = sin(a.phase * 0.8f) * 10f
            val c = Offset(x, y - 120f + bob)
            val flap = sin(t * 10f) * 30f
            drawCircle(Brush.radialGradient(listOf(Color(0x88FFD54F), Color.Transparent), center = c, radius = 90f), radius = 90f, center = c)
            listOf(-1f, 1f).forEach { side ->
                drawPath(Path().apply {
                    moveTo(c.x, c.y)
                    quadraticTo(c.x + side * 60f, c.y - 50f - flap, c.x + side * 110f, c.y - 20f - flap)
                    quadraticTo(c.x + side * 70f, c.y + 10f, c.x, c.y + 10f)
                    close()
                }, Brush.linearGradient(listOf(Color(0xFFFFEB3B), Color(0xFFFF5722)), start = c, end = Offset(c.x + side * 110f, c.y - 20f)))
            }
            drawPath(Path().apply { moveTo(c.x - 10f, c.y + 10f); lineTo(c.x, c.y + 80f); lineTo(c.x + 10f, c.y + 10f); close() }, Color(0xFFFF7043))
            drawOval(Color(0xFFFF8F00), topLeft = Offset(c.x - 16f, c.y - 18f), size = Size(32f, 40f))
            drawCircle(Color(0xFFFFCA28), radius = 12f, center = Offset(c.x, c.y - 26f))
            drawPath(Path().apply { moveTo(c.x + 8f, c.y - 28f); lineTo(c.x + 22f, c.y - 24f); lineTo(c.x + 8f, c.y - 20f); close() }, Color(0xFF5D4037))
        }
        else -> drawCircle(a.kind.color, radius = 20f, center = Offset(x, y - 40f))
    }
    if (flash > 0f) drawCircle(Color.White.copy(alpha = flash * 0.5f), radius = 40f, center = Offset(x, y - 80f))
    // Bar HP & sisa waktu
    val w = 60f
    val by = y - (if (a.kind == AllyKind.GOLEM) 205f else 170f)
    drawRect(Color(0xAA000000), topLeft = Offset(x - w / 2f, by), size = Size(w, 7f))
    drawRect(Color(0xFF66BB6A), topLeft = Offset(x - w / 2f, by), size = Size(w * a.hp / a.maxHp.coerceAtLeast(1), 7f))
    drawRect(a.kind.color, topLeft = Offset(x - w / 2f, by + 8f), size = Size(w * (a.life / 25f).coerceIn(0f, 1f), 3f))
}


/** Penampilan NPC kemah (berbeda per kemah). */
private fun campLook(key: String): com.aincrad.launcher.domain.model.AvatarLook {
    val h = key.hashCode().let { if (it < 0) -it else it }
    return com.aincrad.launcher.domain.model.AvatarLook(
        com.aincrad.launcher.domain.model.Race.entries[h % com.aincrad.launcher.domain.model.Race.entries.size],
        com.aincrad.launcher.domain.model.CharClass.entries[(h / 7) % com.aincrad.launcher.domain.model.CharClass.entries.size],
        if (h % 2 == 0) com.aincrad.launcher.domain.model.Gender.MALE else com.aincrad.launcher.domain.model.Gender.FEMALE,
        hairColor = h % 8, outfitColor = (h / 3) % 8, skinTone = (h / 5) % 4,
        hairStyle = com.aincrad.launcher.domain.model.HairStyle.entries[(h / 11) % com.aincrad.launcher.domain.model.HairStyle.entries.size],
    )
}
