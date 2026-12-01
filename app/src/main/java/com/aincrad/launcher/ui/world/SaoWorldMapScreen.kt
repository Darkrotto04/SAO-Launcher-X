package com.aincrad.launcher.ui.world

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.QuestBook
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Lokasi di World Map Floor 1. Posisi dalam fraksi peta (x, y). */
enum class WorldArea(
    val label: String,
    val description: String,
    val levels: String,
    val icon: ImageVector,
    val mapX: Float,
    val mapY: Float,
    /** Titik muncul di field (unit dunia) atau null bila bukan field. */
    val spawn: Pair<Float, Float>? = null,
    /** Kota utama: berisi NPC quest, pandai besi, alkemis, pasar, kandang. */
    val city: Boolean = false,
    /** Tier equipment yang dijual pandai besi kota ini. */
    val tiers: IntRange = 1..1,
    /** Grade tunggangan yang dijual kandang kota ini. */
    val mountGrades: IntRange = 1..1,
) {
    TOWN("Kota Dawnhold", "Kota awal. Di dalamnya: Tetua (quest & hadiah), pandai besi, alkemis, pasar, kandang tunggangan, gerbang Colosseum.", "Kota · Safe Zone", Icons.Filled.Castle, 0.50f, 0.84f, city = true, tiers = 1..3, mountGrades = 1..2),
    PORT("Pelabuhan Marisa", "Kota pelabuhan. Equipment tier 2-4 sampai kualitas Myth. Kandang menjual Serigala Bayangan & Griffin.", "Kota · disarankan LV 10+", Icons.Filled.Anchor, 0.86f, 0.42f, city = true, tiers = 2..4, mountGrades = 1..4),
    FORTRESS("Benteng Ironcrest", "Kota benteng di barat. Equipment tier 4-6 termasuk kualitas God. Kandang menjual Naga.", "Kota · disarankan LV 25+", Icons.Filled.Castle, 0.14f, 0.50f, city = true, tiers = 4..6, mountGrades = 1..5),
    SYLVARIA("Desa Sylvaria", "Desa elf di dalam hutan raksasa, dijaga Pohon Dunia. Equipment tier 3-5 sampai Myth. Kandang menjual Griffin.", "Kota · disarankan LV 18+", Icons.Filled.Park, 0.54f, 0.26f, city = true, tiers = 3..5, mountGrades = 1..4),
    PLAINS("Verdant Plains", "Padang luas: Wild Boar, Blue Slime, herbal.", "LV 1-4", Icons.Filled.Grass, 0.48f, 0.62f, 15000f to 27800f),
    MINES("Copper Hills", "Bebatuan timur berisi bijih tembaga. Dijaga Kobold penambang.", "LV 6-12", Icons.Filled.Whatshot, 0.80f, 0.70f, 26500f to 26500f),
    RUINS("Reruntuhan Kuno", "Pilar runtuh dan kristal liar. Treant menjaga sisa peradaban lama.", "LV 5-9", Icons.Filled.AccountBalance, 0.30f, 0.64f, 4700f to 23800f),
    LAKE("Danau Cermin", "Danau tenang di timur padang. Kawanan Slime di tepi selatannya.", "LV 4-10", Icons.Filled.Water, 0.66f, 0.54f, 22500f to 22400f),
    HIVE("Sarang Tawon", "Tebing timur danau: koloni Giant Hornet & Ratu Tawon.", "LV 10-20", Icons.Filled.Whatshot, 0.78f, 0.50f, 26500f to 18500f),
    WOODS("Whisper Woods", "Hutan tengah: kawanan Dire Wolf & Alpha Serigala.", "LV 3-7", Icons.Filled.Forest, 0.40f, 0.42f, 13000f to 16500f),
    DUNGEON("Labirin Kobold", "Dungeon utama berdinding batu. Boss: Kobold Overlord di ruang utara.", "LV 30+", Icons.Filled.AccountBalance, 0.14f, 0.14f, 8500f to 5950f),
    LAIR("Kobold Lair", "Dataran Kobold. Dungeon Labirin Kobold di barat laut.", "LV 5-10", Icons.Filled.Whatshot, 0.26f, 0.20f, 12000f to 9500f),
    ARENA("Colosseum", "Duel giliran cepat melawan monster acak.", "All LV", Icons.Filled.SportsKabaddi, 0.30f, 0.80f),
    FLOOR2("Floor 2: Urbus", "Terbuka setelah Kobold Chieftain dikalahkan.", "LV 10+", Icons.Filled.Lock, 0.70f, 0.12f),
}

/** Jalur antar lokasi. Perjalanan harus melewati tiap lokasi di antaranya. */
val WORLD_LINKS: List<Pair<WorldArea, WorldArea>> = listOf(
    WorldArea.TOWN to WorldArea.PLAINS, WorldArea.TOWN to WorldArea.ARENA,
    WorldArea.PLAINS to WorldArea.MINES, WorldArea.MINES to WorldArea.PORT, WorldArea.PLAINS to WorldArea.WOODS,
    WorldArea.WOODS to WorldArea.LAIR, WorldArea.WOODS to WorldArea.FORTRESS, WorldArea.LAIR to WorldArea.FLOOR2,
    WorldArea.PLAINS to WorldArea.RUINS, WorldArea.PLAINS to WorldArea.LAKE, WorldArea.LAKE to WorldArea.PORT,
    WorldArea.WOODS to WorldArea.SYLVARIA, WorldArea.SYLVARIA to WorldArea.LAIR,
    WorldArea.LAKE to WorldArea.HIVE, WorldArea.LAIR to WorldArea.DUNGEON,
)

/** Peluang dihadang monster per ruas jalan liar. */
const val AMBUSH_CHANCE = 0.22f

/** Ruas aman: jalan dalam kota ke Colosseum. */
fun isSafeLink(a: WorldArea, b: WorldArea): Boolean =
    (a == WorldArea.TOWN && b == WorldArea.ARENA) || (a == WorldArea.ARENA && b == WorldArea.TOWN)

/** Rute terpendek (BFS) dari [from] ke [to], termasuk kedua ujung. */
fun worldPath(from: WorldArea, to: WorldArea): List<WorldArea> {
    if (from == to) return listOf(from)
    val prev = HashMap<WorldArea, WorldArea>()
    val queue = ArrayDeque(listOf(from))
    val seen = hashSetOf(from)
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        if (cur == to) break
        WORLD_LINKS.forEach { (a, b) ->
            val next = when (cur) { a -> b; b -> a; else -> null }
            if (next != null && next !in seen && next != WorldArea.FLOOR2) {
                seen += next
                prev[next] = cur
                queue.addLast(next)
            }
        }
    }
    if (to !in prev) return listOf(from)
    val path = ArrayList<WorldArea>()
    var c: WorldArea? = to
    while (c != null) { path.add(0, c); c = prev[c] }
    return path
}

@Composable
fun SaoWorldMapScreen(
    character: CharacterState,
    playerName: String,
    location: WorldArea,
    onGo: (WorldArea) -> Unit,
    onTravelStep: (WorldArea) -> Unit,
    onAmbush: (WorldArea) -> Unit,
    onOpenStatus: () -> Unit,
    onLogout: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    var selected by remember { mutableStateOf(location) }
    var traveling by remember { mutableStateOf<List<WorldArea>?>(null) }
    var hopIndex by remember { mutableIntStateOf(1) }
    val hop = remember { Animatable(0f) }
    val route = remember(location, selected) { worldPath(location, selected) }
    LaunchedEffect(traveling) {
        val path = traveling ?: return@LaunchedEffect
        for (i in 1 until path.size) {
            hopIndex = i
            hop.snapTo(0f)
            hop.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            onTravelStep(path[i])
            onPlaySound(SaoSfx.CLICK)
            if (!isSafeLink(path[i - 1], path[i]) && Random.nextFloat() < AMBUSH_CHANCE) {
                onPlaySound(SaoSfx.ALERT)
                delay(300)
                traveling = null
                onAmbush(path[i])
                return@LaunchedEffect
            }
            delay(120)
        }
        traveling = null
        onGo(path.last())
    }
    val path = traveling
    val markerX: Float
    val markerY: Float
    if (path != null && hopIndex in 1 until path.size) {
        val a = path[hopIndex - 1]
        val b = path[hopIndex]
        markerX = a.mapX + (b.mapX - a.mapX) * hop.value
        markerY = a.mapY + (b.mapY - a.mapY) * hop.value
    } else {
        markerX = location.mapX
        markerY = location.mapY
    }
    val bossCleared = character.questIndex >= QuestBook.main.size
    val pulse by rememberInfiniteTransition(label = "mapPulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "mapPulseV",
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(10.dp),
    ) {
        // Peta
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        ) {
            val w = maxWidth
            val h = maxHeight
            Canvas(Modifier.fillMaxSize()) {
                val W = size.width
                val H = size.height
                // Perkamen + awan
                drawRect(Brush.radialGradient(listOf(Color(0xFFEDE3CC), Color(0xFFCDBF9E), Color(0xFFA89878)), center = center, radius = size.maxDimension * 0.75f))
                var gx = 0f
                while (gx < W) { drawLine(Color(0x14000000), Offset(gx, 0f), Offset(gx, H), strokeWidth = 1f); gx += W / 24f }
                var gy = 0f
                while (gy < H) { drawLine(Color(0x14000000), Offset(0f, gy), Offset(W, gy), strokeWidth = 1f); gy += W / 24f }
                listOf(0.08f to 0.82f, 0.86f to 0.86f, 0.12f to 0.14f, 0.55f to 0.95f).forEach { (cx, cy) ->
                    for (i in 0 until 4) drawCircle(Color.White.copy(alpha = 0.55f), radius = W * (0.05f + i * 0.012f), center = Offset(W * (cx + i * 0.035f), H * cy - i * 4f))
                }
                // Pulau melayang: sisi tebing di bawah
                fun island(dy: Float) = Path().apply {
                    moveTo(W * 0.10f, H * 0.30f + dy)
                    cubicTo(W * 0.16f, H * 0.06f + dy, W * 0.60f, H * 0.04f + dy, W * 0.86f, H * 0.18f + dy)
                    cubicTo(W * 0.97f, H * 0.30f + dy, W * 0.95f, H * 0.66f + dy, W * 0.82f, H * 0.78f + dy)
                    cubicTo(W * 0.60f, H * 0.86f + dy, W * 0.22f, H * 0.84f + dy, W * 0.09f, H * 0.66f + dy)
                    cubicTo(W * 0.03f, H * 0.52f + dy, W * 0.05f, H * 0.40f + dy, W * 0.10f, H * 0.30f + dy)
                    close()
                }
                val top = island(0f)
                val cliff = island(H * 0.10f)
                drawPath(cliff, Brush.verticalGradient(listOf(Color(0xFF6E6A66), Color(0xFF3E3B38)), startY = H * 0.2f, endY = H * 0.95f))
                // Stalaktit batu di bawah pulau
                for (i in 0 until 9) {
                    val x0 = W * (0.18f + i * 0.08f)
                    val y0 = H * (0.86f - kotlin.math.abs(i - 4) * 0.012f)
                    drawPath(Path().apply { moveTo(x0 - W * 0.03f, y0 - H * 0.04f); lineTo(x0, y0 + H * (0.05f + (i % 3) * 0.02f)); lineTo(x0 + W * 0.03f, y0 - H * 0.04f); close() }, Color(0xFF4A4642))
                }
                drawPath(top, Color(0xFFB9D27A))
                // Wilayah berwarna (dipotong bentuk pulau)
                clipPath(top) {
                    fun region(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, radius = W * r, center = Offset(W * x, H * y))
                    region(0.50f, 0.70f, 0.20f, Color(0xFFC9DE8A))   // padang
                    region(0.42f, 0.42f, 0.16f, Color(0xFF7FAE5A))   // hutan
                    region(0.26f, 0.20f, 0.14f, Color(0xFFC8826A))   // sarang kobold
                    region(0.80f, 0.68f, 0.12f, Color(0xFFE2B86A))   // perbukitan tembaga
                    region(0.88f, 0.40f, 0.10f, Color(0xFFEFE0B0))   // pantai pelabuhan
                    region(0.14f, 0.50f, 0.11f, Color(0xFFA9A7B8))   // benteng
                    region(0.50f, 0.86f, 0.08f, Color(0xFFF1E6C8))   // kota awal
                    region(0.54f, 0.26f, 0.09f, Color(0xFF5E8F45))   // hutan elf Sylvaria
                    region(0.30f, 0.64f, 0.07f, Color(0xFFB8AFA0))   // reruntuhan
                    drawOval(Color(0xFF64B5F6), topLeft = Offset(W * 0.61f, H * 0.50f), size = Size(W * 0.10f, H * 0.09f)) // danau
                    // Garis aliran sungai
                    drawPath(Path().apply {
                        moveTo(W * 0.62f, H * 0.08f); cubicTo(W * 0.58f, H * 0.3f, W * 0.66f, H * 0.45f, W * 0.60f, H * 0.62f)
                        cubicTo(W * 0.56f, H * 0.72f, W * 0.62f, H * 0.82f, W * 0.66f, H * 0.95f)
                    }, Color(0xFF64B5F6), style = Stroke(width = W * 0.008f))
                    // Hutan: simbol pohon
                    listOf(0.36f to 0.38f, 0.42f to 0.33f, 0.47f to 0.41f, 0.38f to 0.47f, 0.33f to 0.44f, 0.45f to 0.49f).forEach { (x, y) ->
                        val px = W * x; val py = H * y; val r = W * 0.012f
                        drawLine(Color(0xFF4E342E), Offset(px, py), Offset(px, py + r * 1.4f), strokeWidth = r * 0.4f)
                        drawCircle(Color(0xFF2E5E2E), radius = r, center = Offset(px, py))
                    }
                    // Gunung: perbukitan & sarang
                    listOf(0.76f to 0.66f, 0.83f to 0.70f, 0.22f to 0.18f, 0.30f to 0.15f, 0.18f to 0.25f).forEach { (x, y) ->
                        val px = W * x; val py = H * y; val r = W * 0.025f
                        drawPath(Path().apply { moveTo(px - r, py + r * 0.6f); lineTo(px, py - r * 0.9f); lineTo(px + r, py + r * 0.6f); close() }, Color(0xFF6D4C41))
                        drawPath(Path().apply { moveTo(px - r * 0.3f, py - r * 0.4f); lineTo(px, py - r * 0.9f); lineTo(px + r * 0.3f, py - r * 0.4f); close() }, Color.White)
                    }
                }
                drawPath(top, Color(0xFF3E2723).copy(alpha = 0.55f), style = Stroke(width = 4f))
                // Pulau kecil Floor 2 (melayang terpisah)
                val ix = W * 0.70f
                val iy = H * 0.10f
                drawOval(Color(0xFF4A4642), topLeft = Offset(ix - W * 0.07f, iy - H * 0.01f), size = Size(W * 0.14f, H * 0.09f))
                drawOval(Color(0xFFD7DCE6), topLeft = Offset(ix - W * 0.07f, iy - H * 0.05f), size = Size(W * 0.14f, H * 0.08f))
                // Kompas
                val cc = Offset(W * 0.93f, H * 0.12f)
                val cr = W * 0.035f
                drawCircle(Color(0x553E2723), radius = cr, center = cc, style = Stroke(width = 2f))
                drawPath(Path().apply { moveTo(cc.x, cc.y - cr * 1.3f); lineTo(cc.x + cr * 0.25f, cc.y); lineTo(cc.x, cc.y + cr * 1.3f); lineTo(cc.x - cr * 0.25f, cc.y); close() }, Color(0xAA3E2723))
                drawPath(Path().apply { moveTo(cc.x - cr * 1.3f, cc.y); lineTo(cc.x, cc.y + cr * 0.25f); lineTo(cc.x + cr * 1.3f, cc.y); lineTo(cc.x, cc.y - cr * 0.25f); close() }, Color(0x773E2723))
                // Jalur antar lokasi
                WORLD_LINKS.forEach { (a, b) ->
                    drawLine(
                        Color(0xFF5D4037).copy(alpha = 0.75f),
                        Offset(size.width * a.mapX, size.height * a.mapY),
                        Offset(size.width * b.mapX, size.height * b.mapY),
                        strokeWidth = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                    )
                }
                // Rute yang akan ditempuh
                val shown = traveling ?: route
                for (i in 1 until shown.size) {
                    val a = shown[i - 1]
                    val b = shown[i]
                    drawLine(
                        Color(0xFFFFD54F),
                        Offset(size.width * a.mapX, size.height * a.mapY),
                        Offset(size.width * b.mapX, size.height * b.mapY),
                        strokeWidth = 7f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), phase = -pulse * 28f),
                    )
                }
                // Penanda terpilih
                val sx = size.width * selected.mapX
                val sy = size.height * selected.mapY
                drawCircle(Color(0xFFE53935).copy(alpha = 1f - pulse), radius = 22f + pulse * 30f, center = Offset(sx, sy), style = Stroke(width = 4f))
            }
            WorldArea.entries.forEach { area ->
                val locked = area == WorldArea.FLOOR2
                val sel = area == selected
                Box(
                    modifier = Modifier
                        .offset(x = w * area.mapX - (if (area.city) 25.dp else 20.dp), y = h * area.mapY - (if (area.city) 25.dp else 20.dp))
                        .size(if (area.city) 50.dp else 40.dp)
                        .clip(CircleShape)
                        .background(if (sel) colors.accent else if (area.city) Color(0xCC5D4037) else Color(0xCC101820))
                        .border(if (area.city) 3.dp else 2.dp, if (locked) Color.Gray else if (area.city) Color(0xFFFFD54F) else Color.White, CircleShape)
                        .clickable {
                            onPlaySound(SaoSfx.CLICK)
                            selected = area
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(area.icon, contentDescription = area.label, tint = if (sel) colors.textOnAccent else Color.White, modifier = Modifier.size(22.dp))
                }
                Text(
                    area.label,
                    style = SaoTypography.itemCaption,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .offset(x = w * area.mapX - 50.dp, y = h * area.mapY + 22.dp)
                        .width(100.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 4.dp),
                )
            }
            // Posisi pemain
            Column(
                modifier = Modifier.offset(x = w * markerX - 22.dp, y = h * markerY - 74.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (traveling != null) "BERJALAN…" else "KAMU",
                    style = SaoTypography.itemCaption,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFD32F2F))
                        .padding(horizontal = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B1220))
                        .border(2.dp, Color(0xFFFFD54F), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    SaoAvatarPortrait(character.look, 40.dp, accent = colors.accent)
                }
                Canvas(Modifier.size(12.dp, 8.dp)) {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close() }, Color(0xFFFFD54F))
                }
            }
            Text(
                "WORLD MAP · AINCRAD F1",
                style = SaoTypography.panelTitle,
                color = Color.White,
                modifier = Modifier
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Spacer(Modifier.width(10.dp))

        // Panel info
        Column(
            modifier = Modifier
                .width(230.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xCC0B1220))
                .border(1.dp, colors.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SaoAvatarPortrait(character.look, 40.dp, accent = colors.accent)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(playerName.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
                    Text("LV ${character.level} · ${character.className}", style = SaoTypography.itemCaption, color = colors.accent)
                    Text("Gold ${formatAmount(character.col)} · 💎 ${formatAmount(character.diamond)}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Lokasi: ${location.label}", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            Spacer(Modifier.height(8.dp))
            Text(selected.label.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
            Text(selected.levels, style = SaoTypography.chip, color = colors.accent)
            Spacer(Modifier.height(4.dp))
            Text(
                if (selected == WorldArea.FLOOR2 && bossCleared) "Floor 2 terbuka! Konten segera hadir di update berikutnya." else selected.description,
                style = SaoTypography.itemCaption,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 3,
            )
            character.currentQuest?.let { q ->
                Spacer(Modifier.height(8.dp))
                Text("QUEST: ${q.title} (${character.questProgress}/${q.count})", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            }
            if (route.size > 1) {
                val wild = (1 until route.size).count { !isSafeLink(route[it - 1], route[it]) }
                val risk = ((1f - Math.pow((1f - AMBUSH_CHANCE).toDouble(), wild.toDouble())) * 100).toInt()
                Spacer(Modifier.height(8.dp))
                Text("RUTE: " + route.joinToString(" → ") { it.label }, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.85f))
                if (wild > 0) Text("Risiko dihadang monster: ±$risk%", style = SaoTypography.itemCaption, color = Color(0xFFFF8A65))
            }
            Spacer(Modifier.weight(1f))
            val locked = selected == WorldArea.FLOOR2
            val busy = traveling != null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (locked || busy) Color.White.copy(alpha = 0.12f) else colors.accent)
                    .clickable(enabled = !busy) {
                        onPlaySound(if (locked) SaoSfx.CLICK else SaoSfx.MENU_OPEN)
                        if (locked || route.size <= 1) onGo(selected) else traveling = route
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        locked -> "TERKUNCI"
                        busy -> "DALAM PERJALANAN"
                        route.size <= 1 -> "MASUK"
                        else -> "PERGI · ${route.size - 1} RUAS"
                    },
                    style = SaoTypography.dialogTitle,
                    color = if (locked || busy) Color.White.copy(alpha = 0.6f) else colors.textOnAccent,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapSmallButton("Status", Icons.Filled.Person, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onOpenStatus()
                }
                MapSmallButton("Logout", Icons.AutoMirrored.Filled.Logout, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onLogout()
                }
            }
        }
    }
}

@Composable
private fun MapSmallButton(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label.uppercase(), style = SaoTypography.chip, color = Color.White)
    }
}
