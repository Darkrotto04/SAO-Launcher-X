package com.aincrad.launcher.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.ui.components.ArtSpec
import com.aincrad.launcher.ui.components.AvatarPose
import com.aincrad.launcher.ui.components.drawAvatarAt
import com.aincrad.launcher.ui.components.drawItemArt
import com.aincrad.launcher.ui.theme.Rajdhani
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Jenis ruangan interior. */
enum class RoomKind { SMITH, ALCHEMIST, MERCHANT, HOUSE, ELDER, WAREHOUSE }

/** Penghuni ruangan. [quest] = NPC pemberi quest (dibuka lewat onTalk). */
data class Resident(
    val name: String,
    val title: String,
    val look: AvatarLook,
    val x: Float,
    val y: Float,
    val lines: List<String> = emptyList(),
    val keeper: Boolean = false,
    val quest: Boolean = false,
    val key: String = "",
)

private const val RW = 1400f
private const val RH = 920f
private const val WALL_H = 300f
private const val HUMAN = 190f

private class Furni(val r: Rect, val draw: DrawScope.(Float) -> Unit, val solid: Boolean = true)

/**
 * Ruangan bisa dijelajahi: dinding, lantai kayu, karpet, cahaya, perabot sesuai jenis (rak senjata & zirah,
 * rak ramuan, peti & gulungan, ranjang & perapian…), penghuni NPC, dan pintu keluar di bawah.
 * Ketuk lantai = berjalan; ketuk NPC = bicara; berjalan ke pintu = keluar.
 */
@Composable
fun InteriorScene(
    kind: RoomKind,
    title: String,
    residents: List<Resident>,
    look: AvatarLook,
    accent: Color,
    playerName: String,
    seed: Int,
    onTalk: (Resident) -> Unit,
    onExit: () -> Unit,
    paused: Boolean = false,
) {
    val tm = rememberTextMeasurer(64)
    val furni = remember(kind, seed) { furnitureFor(kind, seed) }
    var px by remember { mutableFloatStateOf(RW / 2f) }
    var py by remember { mutableFloatStateOf(RH - 90f) }
    var yaw by remember { mutableFloatStateOf(PI_F) }
    var walking by remember { mutableStateOf(false) }
    var phase by remember { mutableFloatStateOf(0f) }
    var target by remember { mutableStateOf<Offset?>(null) }
    var pending by remember { mutableStateOf<Resident?>(null) }
    var bubble by remember { mutableStateOf<Pair<Resident, String>?>(null) }
    var bubbleT by remember { mutableFloatStateOf(0f) }
    var lineIdx by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableLongStateOf(0L) }
    val talk by rememberUpdatedState(onTalk)
    val exit by rememberUpdatedState(onExit)
    val isPaused by rememberUpdatedState(paused)
    var scale by remember { mutableFloatStateOf(1f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Joystick analog (seperti di kota / open world); ketuk lantai tetap bisa
    val joy = remember { floatArrayOf(0f, 0f) }
    var joyKnob by remember { mutableStateOf(Offset.Zero) }
    var joyActive by remember { mutableStateOf(false) }

    fun blocked(x: Float, y: Float): Boolean {
        if (x < 90f || x > RW - 90f || y < WALL_H + 40f || y > RH - 30f) return !(y > RH - 60f && abs(x - RW / 2f) < 90f)
        if (furni.any { it.solid && it.r.inflate(14f).contains(Offset(x, y)) }) return true
        return residents.any { hypot(it.x - x, it.y - y) < 46f }
    }

    LaunchedEffect(kind, seed) {
        var last = withFrameNanos { it }
        var exitArmed = false
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                last = now
                time += dt
                if (bubble != null) { bubbleT -= dt; if (bubbleT <= 0f) bubble = null }
                var moving = false
                val jl = hypot(joy[0], joy[1])
                if (jl > 0.15f && !isPaused) {
                    target = null; pending = null
                    val sp = 480f * dt * jl.coerceAtMost(1f)
                    val dx = joy[0] / jl; val dy = joy[1] / jl
                    val nx = px + dx * sp; val ny = py + dy * sp
                    when {
                        !blocked(nx, ny) -> { px = nx; py = ny; moving = true }
                        !blocked(nx, py) -> { px = nx; moving = true }
                        !blocked(px, ny) -> { py = ny; moving = true }
                    }
                    var dyaw = atan2(dx, dy) - yaw
                    while (dyaw > PI_F) dyaw -= 2 * PI_F
                    while (dyaw < -PI_F) dyaw += 2 * PI_F
                    yaw += dyaw * min(1f, dt * 12f)
                }
                val t = target
                if (t != null && !isPaused && jl <= 0.15f) {
                    val d = hypot(t.x - px, t.y - py)
                    if (d < 10f) {
                        target = null
                        pending?.let { r ->
                            pending = null
                            yaw = atan2(r.x - px, r.y - py)
                            if (r.keeper || r.quest) talk(r)
                            else { bubble = r to r.lines.getOrElse(lineIdx % r.lines.size.coerceAtLeast(1)) { "…" }; bubbleT = 3.5f; lineIdx++ }
                        }
                    } else {
                        val sp = 480f * dt
                        val dx = (t.x - px) / d; val dy = (t.y - py) / d
                        val nx = px + dx * min(sp, d); val ny = py + dy * min(sp, d)
                        when {
                            !blocked(nx, ny) -> { px = nx; py = ny; moving = true }
                            !blocked(nx, py) -> { px = nx; moving = true }
                            !blocked(px, ny) -> { py = ny; moving = true }
                            else -> target = null
                        }
                        if (moving) {
                            var dyaw = atan2(dx, dy) - yaw
                            while (dyaw > PI_F) dyaw -= 2 * PI_F
                            while (dyaw < -PI_F) dyaw += 2 * PI_F
                            yaw += dyaw * min(1f, dt * 12f)
                        }
                    }
                }
                walking = moving
                if (moving) phase += dt * 12f
                // Pintu keluar
                if (py < RH - 140f) exitArmed = true
                if (exitArmed && py > RH - 60f && abs(px - RW / 2f) < 90f) { exitArmed = false; exit() }
                frame = now
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0D0907))) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(residents) {
                    detectTapGestures { p ->
                        val wx = (p.x - origin.x) / scale
                        val wy = (p.y - origin.y) / scale
                        val r = residents.minByOrNull { hypot(it.x - wx, it.y - HUMAN * 0.5f - wy) }?.takeIf { hypot(it.x - wx, it.y - HUMAN * 0.5f - wy) < 120f }
                        if (r != null) {
                            pending = r
                            // Berdiri di depan NPC (atau di depan meja penjual)
                            target = Offset(r.x + (if (px < r.x) -70f else 70f) * (if (r.keeper) 0f else 1f), r.y + (if (r.keeper) 150f else 30f)).let { o ->
                                Offset(o.x.coerceIn(110f, RW - 110f), o.y.coerceIn(WALL_H + 60f, RH - 40f))
                            }
                        } else {
                            pending = null
                            if (wy > RH - 70f && abs(wx - RW / 2f) < 110f) target = Offset(RW / 2f, RH - 20f)
                            else target = Offset(wx.coerceIn(100f, RW - 100f), wy.coerceIn(WALL_H + 50f, RH - 40f))
                        }
                    }
                },
        ) {
            frame
            scale = min(size.width / RW, size.height / (RH + 40f))
            origin = Offset((size.width - RW * scale) / 2f, (size.height - RH * scale) / 2f + 10f * scale)
            withTransform({ translate(origin.x, origin.y); scale(scale, scale, pivot = Offset.Zero) }) {
                drawRoomShell(kind, time)
                // Objek urut kedalaman
                val items = ArrayList<Pair<Float, () -> Unit>>()
                furni.forEach { f -> items += f.r.bottom to { f.draw(this, time) } }
                residents.forEach { r ->
                    items += r.y to {
                        drawOval(Color.Black.copy(alpha = 0.28f), Offset(r.x - 34f, r.y - 9f), Size(68f, 18f))
                        val face = atan2(px - r.x, (py - r.y).coerceAtLeast(60f))
                        drawAvatarAt(r.look, accent, Offset(r.x, r.y), HUMAN, AvatarPose(bob = sin(time * 2.2f + r.x) * 1.2f, blink = (time + r.x * 0.01f) % 4f > 3.85f, yaw = face, pitch = 0.3f), if (px < r.x) -1f else 1f)
                    }
                }
                items += py to {
                    drawOval(Color.Black.copy(alpha = 0.3f), Offset(px - 34f, py - 9f), Size(68f, 18f))
                    drawAvatarAt(look, accent, Offset(px, py), HUMAN, AvatarPose(walkPhase = phase, isWalking = walking, bob = if (walking) 0f else sin(time * 2.6f) * 1.1f, blink = time % 3.6f > 3.45f, yaw = yaw, pitch = 0.3f), if (sin(yaw) < 0f) -1f else 1f)
                }
                items.sortBy { it.first }
                target?.let { tg ->
                    val pulse = (time * 2f) % 1f
                    drawOval(accent.copy(alpha = 1f - pulse), Offset(tg.x - 22f - pulse * 14f, tg.y - 8f - pulse * 5f), Size(44f + pulse * 28f, 16f + pulse * 10f), style = Stroke(3f))
                }
                items.forEach { it.second() }
                // Nama & tanda
                residents.forEach { r ->
                    val label = if (r.keeper) "${r.name} · ${r.title}" else r.name
                    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(label), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (13f / scale).sp, color = Color.White))
                    val ly = r.y - HUMAN - 40f
                    drawRoundRect(Color(0xAA000000), Offset(r.x - l.size.width / 2f - 8f, ly), Size(l.size.width + 16f, l.size.height.toFloat()), CornerRadius(10f))
                    drawText(l, topLeft = Offset(r.x - l.size.width / 2f, ly))
                    if (r.quest || r.keeper) {
                        val b = sin(time * 4f) * 5f
                        drawCircle(Color(0xFFFFD54F), 16f, Offset(r.x, ly - 24f + b))
                        drawCircle(Color(0xFF3E2723), 16f, Offset(r.x, ly - 24f + b), style = Stroke(2.5f))
                        val m = tm.measure(com.aincrad.launcher.ui.i18n.tr(if (r.keeper) "$" else "!"), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (15f / scale).sp, color = Color(0xFF3E2723)))
                        drawText(m, topLeft = Offset(r.x - m.size.width / 2f, ly - 24f + b - m.size.height / 2f))
                    }
                }
                val pl = tm.measure(com.aincrad.launcher.ui.i18n.tr(playerName), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (12f / scale).sp, color = Color.White))
                drawRoundRect(Color(0x88000000), Offset(px - pl.size.width / 2f - 8f, py - HUMAN - 36f), Size(pl.size.width + 16f, pl.size.height.toFloat()), CornerRadius(10f))
                drawText(pl, topLeft = Offset(px - pl.size.width / 2f, py - HUMAN - 36f))
                // Gelembung bicara
                bubble?.let { (r, text) ->
                    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(text), TextStyle(fontFamily = Rajdhani, fontSize = (14f / scale).sp, color = Color(0xFF2B1D14)), constraints = androidx.compose.ui.unit.Constraints(maxWidth = (360f * scale).toInt().coerceAtLeast(1)))
                    val bw = l.size.width / 1f + 24f; val bh = l.size.height + 18f
                    val bx = (r.x - bw / 2f).coerceIn(10f, RW - bw - 10f); val by = r.y - HUMAN - 60f - bh
                    drawRoundRect(Color(0xF2FFF8E1), Offset(bx, by), Size(bw, bh), CornerRadius(14f))
                    drawRoundRect(Color(0xFF5D4037), Offset(bx, by), Size(bw, bh), CornerRadius(14f), style = Stroke(2f))
                    drawText(l, topLeft = Offset(bx + 12f, by + 9f))
                }
            }
            // Cahaya hangat & vignette
            drawRect(Brush.radialGradient(listOf(Color(0x22FFC870), Color.Transparent, Color(0x99000000)), center = Offset(size.width / 2f, size.height * 0.45f), radius = size.maxDimension * 0.7f))
        }
        // Joystick analog kiri bawah
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 20.dp, bottom = 34.dp)
                .size(120.dp)
                .pointerInput(Unit) {
                    val rad = size.width / 2f
                    val c = Offset(rad, rad)
                    fun set(p: Offset) {
                        var k = p - c
                        val len = k.getDistance()
                        if (len > rad) k = k * (rad / len)
                        joyKnob = k
                        joy[0] = k.x / rad; joy[1] = k.y / rad
                    }
                    fun clear() { joyKnob = Offset.Zero; joy[0] = 0f; joy[1] = 0f; joyActive = false }
                    detectDragGestures(
                        onDragStart = { p -> joyActive = true; set(p) },
                        onDragEnd = { clear() },
                        onDragCancel = { clear() },
                    ) { change, _ -> change.consume(); set(change.position) }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.width / 2f
                drawCircle(Color.Black.copy(alpha = 0.3f), radius = r, center = center)
                drawCircle(Color.White.copy(alpha = if (joyActive) 0.7f else 0.4f), radius = r, center = center, style = Stroke(3f))
                drawCircle(Color.White.copy(alpha = if (joyActive) 0.8f else 0.5f), radius = r * 0.4f, center = center + joyKnob)
            }
        }
        Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp)) {
            Text(title.uppercase(), style = SaoTypography.chip, color = Color(0xFFFFE082), modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xB3000000)).padding(horizontal = 12.dp, vertical = 6.dp))
        }
        Text(
            "KELUAR",
            style = SaoTypography.chip,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xCC5D4037))
                .border(1.dp, Color(0xFFFFE082), RoundedCornerShape(50))
                .clickable { exit() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Text(
            "Joystick atau ketuk lantai untuk berjalan · ketuk penghuni untuk bicara · jalan ke pintu bawah untuk keluar",
            style = SaoTypography.itemCaption,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(8.dp).widthIn(max = 520.dp)
                .clip(RoundedCornerShape(50)).background(Color(0x99000000)).padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

private const val PI_F = kotlin.math.PI.toFloat()

// ----------------------------------------------------------------------------- cangkang ruangan

private fun DrawScope.drawRoomShell(kind: RoomKind, time: Float) {
    val wallTop = when (kind) {
        RoomKind.SMITH -> Color(0xFF4A3428); RoomKind.ALCHEMIST -> Color(0xFF2F4A3E); RoomKind.MERCHANT -> Color(0xFF5A4030)
        RoomKind.ELDER -> Color(0xFF3E3150); RoomKind.WAREHOUSE -> Color(0xFF4A3B2C); RoomKind.HOUSE -> Color(0xFF6B5240)
    }
    // Lantai papan kayu dengan sambungan
    drawRect(Brush.verticalGradient(listOf(Color(0xFF6E4A30), Color(0xFF8A5E3C), Color(0xFF5A3A24)), startY = WALL_H, endY = RH), Offset(0f, WALL_H), Size(RW, RH - WALL_H))
    var y = WALL_H; var row = 0
    while (y < RH) {
        drawLine(Color(0x55000000), Offset(0f, y), Offset(RW, y), 2f)
        var x = (row % 3) * 90f
        while (x < RW) { drawLine(Color(0x33000000), Offset(x, y), Offset(x, y + 44f), 2f); x += 270f }
        y += 44f; row++
    }
    // Dinding belakang: panel kayu / batu + lis
    drawRect(Brush.verticalGradient(listOf(lerp(wallTop, Color.Black, 0.4f), wallTop), startY = 0f, endY = WALL_H), Offset.Zero, Size(RW, WALL_H))
    if (kind == RoomKind.SMITH || kind == RoomKind.WAREHOUSE) {
        var by = 10f; var r = 0
        while (by < WALL_H - 20f) { var bx = if (r % 2 == 0) 0f else 45f; while (bx < RW) { drawRect(Color(0x22000000), Offset(bx + 2f, by + 2f), Size(86f, 36f), style = Stroke(2f)); bx += 90f }; by += 40f; r++ }
    } else {
        var x = 0f
        while (x < RW) { drawLine(Color(0x33000000), Offset(x, 0f), Offset(x, WALL_H), 3f); x += 70f }
        drawRect(Color(0x33FFFFFF), Offset(0f, WALL_H * 0.62f), Size(RW, 6f))
    }
    drawRect(Color(0xFF3B2416), Offset(0f, WALL_H - 18f), Size(RW, 18f))
    // Balok langit-langit
    drawRect(Color(0xFF2A1A10), Offset.Zero, Size(RW, 22f))
    for (i in 0 until 6) drawRect(Color(0xFF3A2416), Offset(80f + i * 250f, 0f), Size(26f, 60f))
    // Dinding samping (perspektif)
    val side = Brush.horizontalGradient(listOf(Color(0xCC000000), Color(0x00000000)), startX = 0f, endX = 110f)
    drawPath(Path().apply { moveTo(0f, 0f); lineTo(90f, WALL_H); lineTo(90f, RH); lineTo(0f, RH); close() }, Color(0xFF2A1C14))
    drawPath(Path().apply { moveTo(0f, 0f); lineTo(90f, WALL_H); lineTo(90f, RH); lineTo(0f, RH); close() }, side)
    drawPath(Path().apply { moveTo(RW, 0f); lineTo(RW - 90f, WALL_H); lineTo(RW - 90f, RH); lineTo(RW, RH); close() }, Color(0xFF2A1C14))
    drawPath(Path().apply { moveTo(RW, 0f); lineTo(RW - 90f, WALL_H); lineTo(RW - 90f, RH); lineTo(RW, RH); close() }, Brush.horizontalGradient(listOf(Color(0x00000000), Color(0xCC000000)), startX = RW - 110f, endX = RW))
    // Jendela dengan sinar cahaya
    listOf(330f, RW - 330f).forEach { cx ->
        drawRoundRect(Color(0xFF2A1A10), Offset(cx - 70f, 50f), Size(140f, 150f), CornerRadius(70f, 70f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFBFE3FF), Color(0xFFFFE9B0))), Offset(cx - 60f, 60f), Size(120f, 132f), CornerRadius(60f, 60f))
        drawLine(Color(0xFF2A1A10), Offset(cx, 60f), Offset(cx, 192f), 6f)
        drawLine(Color(0xFF2A1A10), Offset(cx - 60f, 130f), Offset(cx + 60f, 130f), 6f)
        val glow = 0.85f + sin(time * 0.6f) * 0.1f
        drawPath(Path().apply { moveTo(cx - 60f, 120f); lineTo(cx + 60f, 120f); lineTo(cx + 170f, WALL_H + 260f); lineTo(cx - 10f, WALL_H + 260f); close() }, Brush.verticalGradient(listOf(Color(0x40FFE9B0).copy(alpha = 0.25f * glow), Color.Transparent), startY = 120f, endY = WALL_H + 260f))
    }
    // Karpet tengah bermotif
    val rug = when (kind) { RoomKind.ELDER -> Color(0xFF6A1B2A); RoomKind.ALCHEMIST -> Color(0xFF1F4E5A); else -> Color(0xFF8E2E2E) }
    val rr = Rect(RW / 2f - 300f, WALL_H + 170f, RW / 2f + 300f, RH - 120f)
    drawRoundRect(Color(0x44000000), rr.topLeft + Offset(6f, 8f), rr.size, CornerRadius(18f))
    drawRoundRect(rug, rr.topLeft, rr.size, CornerRadius(18f))
    drawRoundRect(Color(0xFFE0B860), rr.topLeft + Offset(18f, 14f), Size(rr.width - 36f, rr.height - 28f), CornerRadius(12f), style = Stroke(5f))
    drawOval(Color(0xFFE0B860).copy(alpha = 0.7f), Offset(rr.center.x - 120f, rr.center.y - 60f), Size(240f, 120f), style = Stroke(4f))
    drawOval(lerp(rug, Color(0xFFE0B860), 0.25f), Offset(rr.center.x - 60f, rr.center.y - 30f), Size(120f, 60f))
    // Pintu keluar (bawah tengah)
    drawRect(Brush.verticalGradient(listOf(Color(0x00FFE082), Color(0x66FFE082)), startY = RH - 80f, endY = RH), Offset(RW / 2f - 90f, RH - 80f), Size(180f, 80f))
    drawRoundRect(Color(0xFF5D3A22), Offset(RW / 2f - 70f, RH - 40f), Size(140f, 30f), CornerRadius(8f))
    drawRoundRect(Color(0xFF8D6E4A), Offset(RW / 2f - 60f, RH - 34f), Size(120f, 18f), CornerRadius(6f))
}

// ----------------------------------------------------------------------------- perabot

private fun furnitureFor(kind: RoomKind, seed: Int): List<Furni> {
    val f = ArrayList<Furni>()
    val rnd = kotlin.random.Random(seed)
    fun wallShelf(x: Float, w: Float, rows: Int, content: DrawScope.(Float, Float, Float, Int) -> Unit) {
        f += Furni(Rect(x, WALL_H - 10f, x + w, WALL_H + 50f), { t ->
            val top = WALL_H - 250f
            drawRect(Color(0xFF3B2416), Offset(x - 8f, top - 10f), Size(w + 16f, 300f))
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6E4A30), Color(0xFF4A2E1C)), startY = top, endY = WALL_H + 40f), Offset(x, top), Size(w, 290f))
            for (r in 0 until rows) {
                val sy = top + 20f + (r + 1) * (250f / rows) - 14f
                content(x + 10f, sy, w - 20f, r)
                drawRect(Color(0xFF8A5E3C), Offset(x, sy), Size(w, 12f))
                drawRect(Color(0x66000000), Offset(x, sy + 12f), Size(w, 4f))
            }
        })
    }
    fun counter(r: Rect, top: Color = Color(0xFF9A6A44)) {
        f += Furni(r, { _ ->
            drawRect(Color(0x55000000), Offset(r.left + 8f, r.bottom - 6f), Size(r.width, 16f))
            drawRect(Brush.verticalGradient(listOf(Color(0xFF7A4E30), Color(0xFF4A2E1C)), startY = r.top, endY = r.bottom), Offset(r.left, r.top - 60f), Size(r.width, r.height + 60f))
            drawRect(Brush.verticalGradient(listOf(lerp(top, Color.White, 0.2f), top), startY = r.top - 90f, endY = r.top - 60f), Offset(r.left - 8f, r.top - 90f), Size(r.width + 16f, 32f))
            var x = r.left + 30f
            while (x < r.right - 20f) { drawRect(Color(0x33000000), Offset(x, r.top - 50f), Size(4f, r.height + 46f)); x += 80f }
        })
    }
    fun lampStand(x: Float, y: Float) {
        f += Furni(Rect(x - 18f, y - 14f, x + 18f, y + 4f), { t ->
            drawRect(Color(0xFF2B1D14), Offset(x - 4f, y - 150f), Size(8f, 150f))
            val fl = 0.85f + sin(t * 9f + x) * 0.15f
            drawCircle(Brush.radialGradient(listOf(Color(0x88FFC870), Color.Transparent), center = Offset(x, y - 160f), radius = 140f * fl), 140f * fl, Offset(x, y - 160f))
            drawCircle(Color(0xFFFFE082), 12f * fl, Offset(x, y - 160f))
            drawRect(Color(0xFF3E2723), Offset(x - 16f, y - 6f), Size(32f, 8f))
        })
    }
    fun barrel(x: Float, y: Float, top: Color? = null) {
        f += Furni(Rect(x - 36f, y - 24f, x + 36f, y + 4f), { _ ->
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF8A5A34), Color(0xFFB07A4E), Color(0xFF5A3A22)), startX = x - 36f, endX = x + 36f), Offset(x - 36f, y - 96f), Size(72f, 100f), CornerRadius(18f))
            listOf(-80f, -20f).forEach { dy -> drawRect(Color(0xFF3E3E3E), Offset(x - 37f, y + dy), Size(74f, 6f)) }
            drawOval(Color(0xFF6E4A30), Offset(x - 34f, y - 104f), Size(68f, 20f))
            if (top != null) for (i in 0 until 4) { drawLine(Color(0xFFCFD8DC), Offset(x - 20f + i * 13f, y - 96f), Offset(x - 26f + i * 15f, y - 170f), 5f); drawLine(Color(0xFF8D6E63), Offset(x - 30f + i * 15f, y - 110f), Offset(x - 22f + i * 15f, y - 110f), 4f) }
        })
    }
    fun crate(x: Float, y: Float, w: Float = 90f) {
        f += Furni(Rect(x - w / 2f, y - 30f, x + w / 2f, y + 4f), { _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFB8875A), Color(0xFF7A5434)), startY = y - w, endY = y), Offset(x - w / 2f, y - w), Size(w, w))
            drawRect(Color(0xFF5A3A22), Offset(x - w / 2f, y - w), Size(w, w), style = Stroke(5f))
            drawLine(Color(0xFF5A3A22), Offset(x - w / 2f, y - w), Offset(x + w / 2f, y), 5f)
            drawRect(Color(0xFFCFA56E), Offset(x - w / 2f, y - w - 14f), Size(w, 14f))
        })
    }
    fun plant(x: Float, y: Float) {
        f += Furni(Rect(x - 26f, y - 16f, x + 26f, y + 4f), { t ->
            drawRoundRect(Color(0xFF8D4E2A), Offset(x - 24f, y - 46f), Size(48f, 48f), CornerRadius(8f))
            for (i in 0 until 7) {
                val a = -1.6f + (i - 3) * 0.35f + sin(t + i) * 0.04f
                drawLine(Color(0xFF3E7D3A), Offset(x, y - 46f), Offset(x + kotlin.math.cos(a) * 60f, y - 46f + kotlin.math.sin(a) * 70f), 10f, cap = StrokeCap.Round)
            }
        })
    }

    when (kind) {
        RoomKind.SMITH -> {
            // Rak senjata dinding: pedang, kapak, tombak, staff & busur asli dari katalog
            val weapons = ItemCatalog.all.filter { it.slot == com.aincrad.launcher.domain.model.EquipSlot.WEAPON }.shuffled(rnd).take(10).map { ArtSpec.of(it) }
            f += Furni(Rect(140f, WALL_H - 6f, 620f, WALL_H + 30f), { _ ->
                drawRect(Color(0xFF3B2416), Offset(140f, 40f), Size(480f, 230f))
                drawRect(Color(0xFF5A3A24), Offset(150f, 50f), Size(460f, 210f))
                weapons.take(5).forEachIndexed { i, sp -> withTransform({ translate(160f + i * 90f, 60f); scale(0.9f, 0.9f, pivot = Offset.Zero) }) { drawItemArt(sp) } }
                weapons.drop(5).forEachIndexed { i, sp -> withTransform({ translate(160f + i * 90f, 160f); scale(0.9f, 0.9f, pivot = Offset.Zero) }) { drawItemArt(sp) } }
            }, solid = false)
            // Perisai & helm di dinding kanan
            val shields = ItemCatalog.all.filter { it.slot == com.aincrad.launcher.domain.model.EquipSlot.SHIELD || it.slot == com.aincrad.launcher.domain.model.EquipSlot.HEAD }.shuffled(rnd).take(4).map { ArtSpec.of(it) }
            f += Furni(Rect(800f, WALL_H - 6f, 1260f, WALL_H + 30f), { _ ->
                shields.forEachIndexed { i, sp -> withTransform({ translate(820f + i * 108f, 70f); scale(1f, 1f, pivot = Offset.Zero) }) { drawItemArt(sp) } }
                // Gulungan sihir & buku
                for (i in 0 until 6) { drawRoundRect(Color(0xFFF3E5C0), Offset(830f + i * 70f, 200f), Size(52f, 26f), CornerRadius(12f)); drawLine(Color(0xFFC62828), Offset(856f + i * 70f, 200f), Offset(856f + i * 70f, 226f), 4f) }
            }, solid = false)
            // Patung zirah (armor stand)
            listOf(260f, 1150f).forEachIndexed { i, x ->
                val y = WALL_H + 150f
                val armor = ItemCatalog.all.filter { it.slot == com.aincrad.launcher.domain.model.EquipSlot.ARMOR }.shuffled(rnd).first().let { ArtSpec.of(it) }
                f += Furni(Rect(x - 40f, y - 20f, x + 40f, y + 6f), { _ ->
                    drawOval(Color(0x44000000), Offset(x - 50f, y - 10f), Size(100f, 20f))
                    drawRect(Color(0xFF3E2723), Offset(x - 5f, y - 200f), Size(10f, 200f))
                    drawRect(Color(0xFF3E2723), Offset(x - 40f, y - 8f), Size(80f, 10f))
                    withTransform({ translate(x - 75f, y - 260f); scale(1.5f, 1.5f, pivot = Offset.Zero) }) { drawItemArt(armor) }
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFCFD8DC), Color(0xFF607D8B)), center = Offset(x - 6f, y - 266f), radius = 30f), 26f, Offset(x, y - 260f))
                })
            }
            // Landasan tempa & tungku
            f += Furni(Rect(1020f, WALL_H + 300f, 1180f, WALL_H + 340f), { t ->
                val cx = 1100f; val y = WALL_H + 340f
                drawRect(Color(0xFF263238), Offset(cx - 30f, y - 70f), Size(60f, 70f))
                drawPath(Path().apply { moveTo(cx - 80f, y - 70f); lineTo(cx + 90f, y - 70f); lineTo(cx + 60f, y - 100f); lineTo(cx - 60f, y - 100f); close() }, Brush.verticalGradient(listOf(Color(0xFF90A4AE), Color(0xFF455A64)), startY = y - 100f, endY = y - 70f))
                drawLine(Color(0xFF6D4C41), Offset(cx + 20f, y - 110f), Offset(cx + 70f, y - 150f), 8f, cap = StrokeCap.Round)
                drawRect(Color(0xFF37474F), Offset(cx + 56f, y - 166f), Size(34f, 22f))
            })
            f += Furni(Rect(1180f, WALL_H + 40f, 1300f, WALL_H + 150f), { t ->
                val x = 1240f; val y = WALL_H + 150f
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF5D5D5D), Color(0xFF2E2E2E)), startY = y - 260f, endY = y), Offset(x - 70f, y - 260f), Size(140f, 260f), CornerRadius(20f))
                val fl = 0.8f + sin(t * 10f) * 0.2f
                drawRoundRect(Color(0xFF1A0E08), Offset(x - 45f, y - 110f), Size(90f, 80f), CornerRadius(30f, 30f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF59D), Color(0xFFFF7043), Color(0x00FF3D00)), center = Offset(x, y - 60f), radius = 90f * fl), 90f * fl, Offset(x, y - 60f))
                for (i in 0 until 4) { val p = (t * 0.8f + i * 0.25f) % 1f; drawCircle(Color(0xFFFFAB40).copy(alpha = 1f - p), 3f, Offset(x - 20f + i * 12f, y - 110f - p * 120f)) }
            })
            counter(Rect(520f, WALL_H + 110f, 900f, WALL_H + 160f))
            barrel(420f, WALL_H + 420f, Color.Gray)
            lampStand(150f, RH - 120f); lampStand(RW - 150f, RH - 120f)
        }
        RoomKind.ALCHEMIST -> {
            val colors = listOf(Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFDD835), Color(0xFF8E24AA), Color(0xFF00ACC1))
            listOf(120f, 1000f).forEach { sx ->
                wallShelf(sx, 290f, 4) { x, y, w, r ->
                    var bx = x + 6f; var i = r
                    while (bx < x + w - 30f) {
                        val c = colors[(i + r * 2) % colors.size]
                        val h = 40f + (i % 3) * 10f
                        drawRoundRect(Brush.horizontalGradient(listOf(lerp(c, Color.White, 0.5f), c, lerp(c, Color.Black, 0.4f)), startX = bx, endX = bx + 28f), Offset(bx, y - h), Size(28f, h), CornerRadius(10f))
                        drawRect(Color(0xFF8D6E63), Offset(bx + 9f, y - h - 10f), Size(10f, 10f))
                        drawRect(Color.White.copy(alpha = 0.5f), Offset(bx + 5f, y - h + 6f), Size(4f, h - 14f))
                        bx += 38f; i++
                    }
                }
            }
            // Herbal gantung
            f += Furni(Rect(450f, WALL_H - 4f, 950f, WALL_H + 2f), { t ->
                for (i in 0 until 8) { val x = 470f + i * 62f; val sw = sin(t * 1.2f + i) * 4f; drawLine(Color(0xFF6D4C41), Offset(x, 22f), Offset(x + sw, 110f), 2f); drawOval(Color(0xFF558B2F), Offset(x - 16f + sw, 100f), Size(32f, 56f)); drawOval(Color(0xFF7CB342), Offset(x - 8f + sw, 108f), Size(16f, 36f)) }
            }, solid = false)
            counter(Rect(500f, WALL_H + 110f, 900f, WALL_H + 160f), Color(0xFF7E8F6A))
            // Kuali bergelembung
            f += Furni(Rect(1080f, WALL_H + 380f, 1240f, WALL_H + 430f), { t ->
                val cx = 1160f; val y = WALL_H + 430f
                drawCircle(Brush.radialGradient(listOf(Color(0x8876FF03), Color.Transparent), center = Offset(cx, y - 100f), radius = 140f), 140f, Offset(cx, y - 100f))
                drawOval(Color(0xFF212121), Offset(cx - 90f, y - 130f), Size(180f, 130f))
                drawOval(Color(0xFF76FF03), Offset(cx - 76f, y - 132f), Size(152f, 34f))
                for (i in 0 until 5) { val p = (t * 0.7f + i * 0.2f) % 1f; drawCircle(Color(0xAAB2FF59).copy(alpha = 1f - p), 8f + i * 2f, Offset(cx - 40f + i * 20f, y - 120f - p * 110f)) }
                drawRect(Color(0xFF3E2723), Offset(cx - 70f, y - 10f), Size(140f, 12f))
            })
            // Bola kristal & buku
            f += Furni(Rect(200f, WALL_H + 380f, 360f, WALL_H + 420f), { t ->
                val x = 280f; val y = WALL_H + 420f
                drawRect(Color(0xFF5D3A22), Offset(x - 70f, y - 70f), Size(140f, 70f))
                drawRect(Color(0xFF8A5E3C), Offset(x - 80f, y - 80f), Size(160f, 14f))
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFB388FF), Color(0xFF4A148C)), center = Offset(x - 8f, y - 120f), radius = 40f), 32f, Offset(x, y - 112f))
                drawCircle(Color(0xFFB388FF).copy(alpha = 0.3f + sin(t * 2f) * 0.15f), 50f, Offset(x, y - 112f))
                drawRect(Color(0xFF1565C0), Offset(x + 30f, y - 104f), Size(36f, 24f)); drawRect(Color(0xFFC62828), Offset(x + 34f, y - 118f), Size(30f, 14f))
            })
            plant(160f, RH - 130f); lampStand(RW - 150f, RH - 120f)
        }
        RoomKind.MERCHANT -> {
            wallShelf(120f, 330f, 3) { x, y, w, r ->
                var bx = x + 6f
                while (bx < x + w - 40f) { drawRoundRect(Color(0xFFF3E5C0), Offset(bx, y - 30f), Size(46f, 26f), CornerRadius(12f)); drawLine(Color(0xFFC62828), Offset(bx + 23f, y - 30f), Offset(bx + 23f, y - 4f), 4f); bx += 54f }
            }
            // Brankas bank
            f += Furni(Rect(1060f, WALL_H + 40f, 1260f, WALL_H + 110f), { _ ->
                val x = 1160f; val y = WALL_H + 110f
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF78909C), Color(0xFF37474F)), startY = y - 260f, endY = y), Offset(x - 100f, y - 260f), Size(200f, 260f), CornerRadius(12f))
                drawCircle(Color(0xFFB0BEC5), 46f, Offset(x, y - 140f)); drawCircle(Color(0xFF263238), 46f, Offset(x, y - 140f), style = Stroke(6f))
                for (i in 0 until 6) { val a = i * PI_F / 3f; drawLine(Color(0xFF263238), Offset(x, y - 140f), Offset(x + kotlin.math.cos(a) * 40f, y - 140f + kotlin.math.sin(a) * 40f), 5f) }
            })
            counter(Rect(500f, WALL_H + 110f, 900f, WALL_H + 160f), Color(0xFFB08A5C))
            // Timbangan & tumpukan koin di meja
            f += Furni(Rect(560f, WALL_H + 50f, 620f, WALL_H + 60f), { _ ->
                drawLine(Color(0xFFD4A73C), Offset(590f, WALL_H - 10f), Offset(590f, WALL_H + 40f), 5f)
                drawLine(Color(0xFFD4A73C), Offset(550f, WALL_H - 6f), Offset(630f, WALL_H - 6f), 4f)
                listOf(550f, 630f).forEach { drawOval(Color(0xFFD4A73C), Offset(it - 18f, WALL_H + 6f), Size(36f, 10f)) }
                for (i in 0 until 5) drawOval(Color(0xFFFFD54F), Offset(800f, WALL_H + 34f - i * 7f), Size(40f, 12f))
            }, solid = false)
            crate(260f, WALL_H + 430f); crate(360f, WALL_H + 450f, 70f); crate(1180f, WALL_H + 440f)
            barrel(1060f, WALL_H + 470f)
            // Panji
            f += Furni(Rect(700f, WALL_H - 6f, 701f, WALL_H - 5f), { _ ->
                listOf(80f, 1260f).forEach { bx -> drawRect(Color(0xFF1E3A6B), Offset(bx, 30f), Size(60f, 200f)); drawPath(Path().apply { moveTo(bx, 230f); lineTo(bx + 30f, 250f); lineTo(bx + 60f, 230f); close() }, Color(0xFF1E3A6B)); drawCircle(Color(0xFFFFD54F), 16f, Offset(bx + 30f, 110f)) }
            }, solid = false)
            lampStand(150f, RH - 120f)
        }
        RoomKind.ELDER -> {
            wallShelf(130f, 300f, 4) { x, y, w, r -> var bx = x; var i = 0; while (bx < x + w - 14f) { val h = 46f + (i * 7 % 14); drawRect(listOf(Color(0xFF8E2424), Color(0xFF1E4E8C), Color(0xFF2E7D32), Color(0xFF6D4C41))[(i + r) % 4], Offset(bx, y - h), Size(18f, h)); bx += 21f; i++ } }
            wallShelf(RW - 430f, 300f, 4) { x, y, w, r -> var bx = x; var i = 0; while (bx < x + w - 14f) { val h = 46f + (i * 5 % 14); drawRect(listOf(Color(0xFF4A148C), Color(0xFF8E2424), Color(0xFF795548))[(i + r) % 3], Offset(bx, y - h), Size(18f, h)); bx += 21f; i++ } }
            f += Furni(Rect(560f, WALL_H + 70f, 840f, WALL_H + 140f), { t ->
                drawRect(Brush.verticalGradient(listOf(Color(0xFF6D4C41), Color(0xFF3E2723)), startY = WALL_H + 40f, endY = WALL_H + 140f), Offset(560f, WALL_H + 40f), Size(280f, 100f))
                drawRect(Color(0xFF8A5E3C), Offset(550f, WALL_H + 30f), Size(300f, 18f))
                drawRoundRect(Color(0xFFF3E5C0), Offset(600f, WALL_H + 10f), Size(80f, 22f), CornerRadius(4f))
                val fl = 0.85f + sin(t * 8f) * 0.15f
                drawCircle(Brush.radialGradient(listOf(Color(0x88FFC870), Color.Transparent), center = Offset(780f, WALL_H - 20f), radius = 90f * fl), 90f * fl, Offset(780f, WALL_H - 20f))
                drawRect(Color(0xFFFFF8E1), Offset(774f, WALL_H - 10f), Size(12f, 36f)); drawCircle(Color(0xFFFFE082), 7f * fl, Offset(780f, WALL_H - 18f))
            })
            lampStand(150f, RH - 120f); lampStand(RW - 150f, RH - 120f); plant(260f, WALL_H + 140f); plant(RW - 260f, WALL_H + 140f)
        }
        RoomKind.WAREHOUSE -> {
            repeat(7) { crate(160f + rnd.nextFloat() * 1080f, WALL_H + 120f + rnd.nextFloat() * 380f, 70f + rnd.nextFloat() * 40f) }
            repeat(4) { barrel(180f + rnd.nextFloat() * 1040f, WALL_H + 150f + rnd.nextFloat() * 360f) }
            lampStand(RW / 2f, WALL_H + 60f)
        }
        RoomKind.HOUSE -> {
            // Ranjang
            val bedX = if (rnd.nextBoolean()) 230f else RW - 330f
            val blanket = listOf(Color(0xFFB0485A), Color(0xFF3F6E9A), Color(0xFF5E8C4A), Color(0xFF8E6BB0))[rnd.nextInt(4)]
            f += Furni(Rect(bedX - 10f, WALL_H + 20f, bedX + 210f, WALL_H + 300f), { _ ->
                val x = bedX; val y = WALL_H + 20f
                drawRect(Color(0xFF5D3A22), Offset(x - 14f, y - 120f), Size(228f, 130f))
                drawRect(Color(0xFF7A4E30), Offset(x - 4f, y - 110f), Size(208f, 110f))
                drawRoundRect(Color(0xFFF5F0E6), Offset(x, y), Size(200f, 60f), CornerRadius(14f))
                drawRoundRect(Brush.verticalGradient(listOf(lerp(blanket, Color.White, 0.2f), blanket, lerp(blanket, Color.Black, 0.3f)), startY = y + 50f, endY = y + 280f), Offset(x - 6f, y + 50f), Size(212f, 230f), CornerRadius(16f))
                var yy = y + 80f; while (yy < y + 270f) { drawLine(lerp(blanket, Color.White, 0.3f), Offset(x, yy), Offset(x + 200f, yy), 3f); yy += 40f }
                drawRect(Color(0xFF5D3A22), Offset(x - 14f, y + 270f), Size(228f, 30f))
            })
            // Meja makan + kursi + lilin
            val tx = if (bedX < RW / 2f) RW - 380f else 380f
            f += Furni(Rect(tx - 120f, WALL_H + 260f, tx + 120f, WALL_H + 320f), { t ->
                val y = WALL_H + 320f
                drawRect(Color(0xFF4A2E1C), Offset(tx - 100f, y - 60f), Size(14f, 60f)); drawRect(Color(0xFF4A2E1C), Offset(tx + 86f, y - 60f), Size(14f, 60f))
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFB07A4E), Color(0xFF7A4E30)), startY = y - 110f, endY = y - 50f), Offset(tx - 120f, y - 110f), Size(240f, 60f), CornerRadius(10f))
                drawOval(Color(0xFFEDE7DA), Offset(tx - 60f, y - 100f), Size(50f, 18f)); drawOval(Color(0xFFD84315), Offset(tx - 50f, y - 98f), Size(30f, 10f))
                val fl = 0.85f + sin(t * 8f + tx) * 0.15f
                drawCircle(Brush.radialGradient(listOf(Color(0x99FFC870), Color.Transparent), center = Offset(tx + 40f, y - 150f), radius = 120f * fl), 120f * fl, Offset(tx + 40f, y - 150f))
                drawRect(Color(0xFFFFF8E1), Offset(tx + 34f, y - 140f), Size(12f, 40f)); drawCircle(Color(0xFFFFE082), 7f * fl, Offset(tx + 40f, y - 146f))
            })
            listOf(-1f, 1f).forEach { d -> f += Furni(Rect(tx + d * 150f - 28f, WALL_H + 280f, tx + d * 150f + 28f, WALL_H + 310f), { _ ->
                val x = tx + d * 150f; val y = WALL_H + 310f
                drawRect(Color(0xFF6D4C41), Offset(x - 28f, y - 110f), Size(56f, 12f)); drawRect(Color(0xFF8A5E3C), Offset(x - 28f, y - 60f), Size(56f, 14f))
                drawRect(Color(0xFF4A2E1C), Offset(x - 26f, y - 50f), Size(8f, 50f)); drawRect(Color(0xFF4A2E1C), Offset(x + 18f, y - 50f), Size(8f, 50f))
            }) }
            // Perapian di dinding
            f += Furni(Rect(RW / 2f - 110f, WALL_H - 8f, RW / 2f + 110f, WALL_H + 40f), { t ->
                val x = RW / 2f; val y = WALL_H + 40f
                drawRect(Brush.verticalGradient(listOf(Color(0xFF8D8A86), Color(0xFF5E5A56)), startY = y - 230f, endY = y), Offset(x - 110f, y - 230f), Size(220f, 230f))
                drawRect(Color(0xFF6E6A66), Offset(x - 124f, y - 240f), Size(248f, 20f))
                drawRoundRect(Color(0xFF1A0E08), Offset(x - 70f, y - 120f), Size(140f, 120f), CornerRadius(40f, 40f))
                val fl = 0.8f + sin(t * 9f) * 0.2f
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF59D), Color(0xFFFF7043), Color(0x00FF3D00)), center = Offset(x, y - 40f), radius = 80f * fl), 80f * fl, Offset(x, y - 40f))
                drawCircle(Brush.radialGradient(listOf(Color(0x55FFAB40), Color.Transparent), center = Offset(x, y), radius = 360f), 360f, Offset(x, y))
                for (i in 0 until 3) drawRoundRect(Color(0xFF5D3A22), Offset(x - 54f + i * 34f, y - 22f), Size(40f, 16f), CornerRadius(6f))
                // Lukisan di atas perapian
                drawRect(Color(0xFFB08A3C), Offset(x - 70f, 30f), Size(140f, 90f)); drawRect(Brush.verticalGradient(listOf(Color(0xFF6FA8DC), Color(0xFF7CB342))), Offset(x - 60f, 40f), Size(120f, 70f))
            })
            // Rak buku / lemari
            wallShelf(if (bedX < RW / 2f) RW - 330f else 120f, 220f, 3) { x, y, w, r -> var bx = x; var i = 0; while (bx < x + w - 14f) { val h = 40f + (i * 7 % 16); drawRect(listOf(Color(0xFF8E2424), Color(0xFF1E4E8C), Color(0xFF2E7D32), Color(0xFFB08A3C))[(i + r) % 4], Offset(bx, y - h), Size(17f, h)); bx += 20f; i++ } }
            plant(if (bedX < RW / 2f) RW - 150f else 150f, RH - 130f)
            // Peti harta
            f += Furni(Rect(bedX + 60f, WALL_H + 330f, bedX + 160f, WALL_H + 360f), { _ ->
                val x = bedX + 110f; val y = WALL_H + 360f
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF8A5A34), Color(0xFF5A3A22)), startY = y - 70f, endY = y), Offset(x - 50f, y - 70f), Size(100f, 70f), CornerRadius(10f))
                drawRect(Color(0xFFD4A73C), Offset(x - 50f, y - 44f), Size(100f, 6f)); drawRect(Color(0xFFD4A73C), Offset(x - 8f, y - 50f), Size(16f, 18f))
            })
        }
    }
    return f
}
