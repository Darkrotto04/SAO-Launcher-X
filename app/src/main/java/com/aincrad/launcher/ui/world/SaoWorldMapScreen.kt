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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
    PLAINS("Verdant Plains", "Padang hijau berangin: babi hutan, slime, serigala padang. 3 mini boss.", "LV 1-6", Icons.Filled.Grass, 0.48f, 0.62f),
    MINES("Copper Hills", "Bukit tembaga: kobold penambang & serigala. Boss utama: Bronzefang.", "LV 8-16", Icons.Filled.Whatshot, 0.80f, 0.70f),
    RUINS("Reruntuhan Kuno", "Pilar runtuh & kristal liar. Boss utama: Eldroot, Treant Purba.", "LV 10-18", Icons.Filled.AccountBalance, 0.30f, 0.64f),
    LAKE("Danau Cermin", "Danau luas, dermaga & rawa bakau. Slime dan tawon tebing.", "LV 5-12", Icons.Filled.Water, 0.66f, 0.54f),
    HIVE("Sarang Tawon", "Tebing sarang tawon raksasa. Mini boss: Ratu Tawon.", "LV 16-26", Icons.Filled.Whatshot, 0.78f, 0.50f),
    WOODS("Whisper Woods", "Hutan lebat dengan Pohon Tua raksasa. Serigala, treant, babi besi.", "LV 12-22", Icons.Filled.Forest, 0.40f, 0.42f),
    DUNGEON("Labirin Kobold", "Dungeon berdinding batu. Boss utama: Kobold Overlord di ruang utara.", "LV 26-36", Icons.Filled.AccountBalance, 0.14f, 0.14f),
    LAIR("Kobold Lair", "Dataran kobold: kemah, kandang serigala & tebing salju.", "LV 20-30", Icons.Filled.Whatshot, 0.26f, 0.20f),
    ARENA("Colosseum", "Arena real-time: lawan boss, NPC petarung; PvP & party segera.", "All LV", Icons.Filled.SportsKabaddi, 0.30f, 0.80f),
    FLOOR2("Floor 2: Urbus", "Terbuka setelah Kobold Overlord dikalahkan.", "LV 30+", Icons.Filled.Lock, 0.70f, 0.12f),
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

/** Lantai Aincrad untuk tab peta besar (F1 aktif, F2-F7 menyusul). */
private data class FloorInfo(val n: Int, val name: String, val theme: String, val levels: String, val land: Color)

private val AINCRAD_FLOORS = listOf(
    FloorInfo(1, "Padang Awal", "4 kota, 8 area open world, 24 mini boss, 3 boss utama & Labirin Kobold.", "LV 1-36", Color(0xFF8BC34A)),
    FloorInfo(2, "Urbus", "Dataran meja batu dan banteng raksasa.", "LV 30-45", Color(0xFFD7CCC8)),
    FloorInfo(3, "Verdhollow", "Hutan pohon setinggi menara dan perkemahan elf.", "LV 40-55", Color(0xFF2E7D32)),
    FloorInfo(4, "Tidewater", "Kota kanal; perjalanan dengan gondola.", "LV 50-65", Color(0xFF4FC3F7)),
    FloorInfo(5, "Ashenreach", "Reruntuhan kota batu penuh relik kuno.", "LV 60-75", Color(0xFFBCAAA4)),
    FloorInfo(6, "Cogspire", "Kastel teka-teki dan mesin jam raksasa.", "LV 70-85", Color(0xFFB0BEC5)),
    FloorInfo(7, "Pesisir Mirage", "Pantai, kasino dan arena monster.", "LV 80-99", Color(0xFFFFE082)),
)

@Composable
fun SaoWorldMapScreen(
    character: CharacterState,
    playerName: String,
    location: WorldArea,
    /** Map dibuka dari field/kota: tampilkan tombol KEMBALI. */
    canReturn: Boolean,
    onGo: (WorldArea) -> Unit,
    onBack: () -> Unit,
    onOpenStatus: () -> Unit,
    onLogout: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(location) }
    var floorSel by remember { mutableIntStateOf(1) }
    val route = remember(location, selected) { com.aincrad.launcher.ui.world.field.FieldRegions.route(location, selected) }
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
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        ) {
            val w = maxWidth
            val h = maxHeight
            if (tab == 0) {
                Floor1Canvas(route, selected, pulse)
                WorldArea.entries.forEach { area ->
                    val locked = area == WorldArea.FLOOR2 || (area.city && !cityWalkable(character, area))
                    val sel = area == selected
                    val reg = com.aincrad.launcher.ui.world.field.FieldRegions.of(area)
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
                        Icon(if (locked) Icons.Filled.Lock else area.icon, contentDescription = area.label, tint = if (sel) colors.textOnAccent else if (locked) Color.Gray else Color.White, modifier = Modifier.size(22.dp))
                    }
                    // Lencana boss utama / jumlah mini boss
                    if (reg != null && area != WorldArea.ARENA) {
                        val main = reg.bosses.any { it.rank == 2 }
                        Text(
                            if (main) "☠" else "◆${reg.bosses.count { it.rank == 1 }}",
                            style = SaoTypography.itemCaption,
                            color = Color.White,
                            modifier = Modifier
                                .offset(x = w * area.mapX + 10.dp, y = h * area.mapY - 26.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (main) Color(0xFFD32F2F) else Color(0xFFEF6C00))
                                .padding(horizontal = 4.dp),
                        )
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
                    modifier = Modifier.offset(x = w * location.mapX - 22.dp, y = h * location.mapY - 74.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "KAMU",
                        style = SaoTypography.itemCaption,
                        color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFFD32F2F)).padding(horizontal = 4.dp),
                    )
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF0B1220)).border(2.dp, Color(0xFFFFD54F), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { SaoAvatarPortrait(character.look, 40.dp, accent = colors.accent) }
                    Canvas(Modifier.size(12.dp, 8.dp)) {
                        drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close() }, Color(0xFFFFD54F))
                    }
                }
            } else {
                AincradCanvas(floorSel, pulse) { n -> onPlaySound(SaoSfx.CLICK); floorSel = n }
            }
            // Tab
            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("WORLD MAP · FLOOR 1", "AINCRAD · F1-F7").forEachIndexed { i, label ->
                    Text(
                        label,
                        style = SaoTypography.chip,
                        color = if (tab == i) Color.Black else Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (tab == i) Color(0xFFFFD54F) else Color.Black.copy(alpha = 0.45f))
                            .clickable { onPlaySound(SaoSfx.CLICK); tab = i }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        // Panel info
        Column(
            modifier = Modifier
                .width(240.dp)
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
            Spacer(Modifier.height(6.dp))
            Text("Lokasi: ${location.label}", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            Spacer(Modifier.height(6.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (tab == 0) AreaInfo(selected, character, bossCleared, route) else FloorInfoPanel(AINCRAD_FLOORS[floorSel - 1], bossCleared)
            }
            Spacer(Modifier.height(6.dp))
            if (tab == 0) {
                val walkable = !selected.city || cityWalkable(character, selected)
                val locked = selected == WorldArea.FLOOR2 || !walkable
                val label = when {
                    selected == location -> if (canReturn) "KEMBALI" else "MASUK"
                    locked -> "TERKUNCI"
                    selected == WorldArea.ARENA -> "COLOSSEUM"
                    selected.city && cityVisited(character, selected) -> "TELEPORT"
                    else -> "JALAN KE SINI" + if (route.size > 1) " · ${route.size - 1} GATE" else ""
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (locked && selected != location) Color.White.copy(alpha = 0.12f) else colors.accent)
                        .clickable {
                            onPlaySound(if (locked) SaoSfx.CLICK else SaoSfx.MENU_OPEN)
                            if (selected == location && canReturn) onBack() else onGo(selected)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = SaoTypography.dialogTitle, color = if (locked && selected != location) Color.White.copy(alpha = 0.6f) else colors.textOnAccent)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (canReturn) MapSmallButton("Kembali", Icons.AutoMirrored.Filled.ArrowBack, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onBack()
                }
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

/** Rincian area terpilih: level, monster, mini boss, boss utama, gerbang, rute. */
@Composable
private fun AreaInfo(selected: WorldArea, character: CharacterState, bossCleared: Boolean, route: List<WorldArea>) {
    val colors = SaoTheme.colors
    val reg = com.aincrad.launcher.ui.world.field.FieldRegions.of(selected)?.takeIf { selected != WorldArea.ARENA }
    Text(selected.label.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
    Text(reg?.levels ?: selected.levels, style = SaoTypography.chip, color = colors.accent)
    Spacer(Modifier.height(4.dp))
    Text(
        when {
            selected == WorldArea.FLOOR2 && bossCleared -> "Floor 2 terbuka! Konten segera hadir di update berikutnya."
            reg != null -> reg.mood
            else -> selected.description
        },
        style = SaoTypography.itemCaption,
        color = Color.White.copy(alpha = 0.8f),
    )
    if (selected.city && !cityWalkable(character, selected)) {
        Text("Kunjungi ${cityPrev(selected)?.label} dulu untuk membuka gerbang kota ini.", style = SaoTypography.itemCaption, color = Color(0xFFFF8A80))
    }
    if (reg != null) {
        Spacer(Modifier.height(6.dp))
        val names = reg.zones.map { z -> com.aincrad.launcher.domain.model.Bestiary.floor1.firstOrNull { it.id == z.monsterId }?.name ?: z.monsterId }.distinct()
        InfoLine("Monster", names.joinToString(", "))
        InfoLine("Zona", reg.zones.joinToString(", ") { it.name })
        InfoLine("Mini boss", reg.bosses.filter { it.rank == 1 }.joinToString(", ") { it.name }, Color(0xFFFFAB40))
        reg.bosses.firstOrNull { it.rank == 2 }?.let { InfoLine("Boss utama", it.name, Color(0xFFFF5252)) }
        InfoLine("Gate", reg.gates.joinToString(", ") { it.target.label }, Color(0xFF80DEEA))
    }
    character.currentQuest?.let { q ->
        Spacer(Modifier.height(6.dp))
        Text("QUEST: ${q.title} (${character.questProgress}/${q.count})", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
    }
    if (route.size > 1) {
        Spacer(Modifier.height(6.dp))
        Text("RUTE: " + route.joinToString(" → ") { it.label }, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.85f))
        Text("Jalan kaki lewat gate open world (tanpa ambush).", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f))
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: Color = Color.White) {
    Row(Modifier.padding(vertical = 1.dp)) {
        Text("$label: ", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f))
        Text(value, style = SaoTypography.itemCaption, color = color)
    }
}

@Composable
private fun FloorInfoPanel(f: FloorInfo, bossCleared: Boolean) {
    Text("FLOOR ${f.n}", style = SaoTypography.chip, color = SaoTheme.colors.accent)
    Text(f.name.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
    Text(f.levels, style = SaoTypography.chip, color = Color(0xFFFFD54F))
    Spacer(Modifier.height(4.dp))
    Text(f.theme, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f))
    Spacer(Modifier.height(6.dp))
    Text(
        when {
            f.n == 1 -> "TERBUKA · kamu di sini. Buka tab FLOOR 1 untuk detail area."
            f.n == 2 && bossCleared -> "Gerbang terbuka · konten segera hadir."
            f.n == 2 -> "Terkunci · kalahkan Kobold Overlord di Labirin Kobold."
            else -> "Terkunci · kalahkan boss Floor ${f.n - 1}."
        },
        style = SaoTypography.itemCaption,
        color = if (f.n == 1) Color(0xFF69F0AE) else Color(0xFFFF8A80),
    )
}

/** Peta perkamen Floor 1: pulau melayang, wilayah, sungai, jalur gate & rute. */
@Composable
private fun Floor1Canvas(route: List<WorldArea>, selected: WorldArea, pulse: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val W = size.width
        val H = size.height
        drawRect(Brush.radialGradient(listOf(Color(0xFFEDE3CC), Color(0xFFCDBF9E), Color(0xFFA89878)), center = center, radius = size.maxDimension * 0.75f))
        var gx = 0f
        while (gx < W) { drawLine(Color(0x14000000), Offset(gx, 0f), Offset(gx, H), strokeWidth = 1f); gx += W / 24f }
        var gy = 0f
        while (gy < H) { drawLine(Color(0x14000000), Offset(0f, gy), Offset(W, gy), strokeWidth = 1f); gy += W / 24f }
        listOf(0.08f to 0.82f, 0.86f to 0.86f, 0.12f to 0.14f, 0.55f to 0.95f).forEach { (cx, cy) ->
            for (i in 0 until 4) drawCircle(Color.White.copy(alpha = 0.55f), radius = W * (0.05f + i * 0.012f), center = Offset(W * (cx + i * 0.035f), H * cy - i * 4f))
        }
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
        for (i in 0 until 9) {
            val x0 = W * (0.18f + i * 0.08f)
            val y0 = H * (0.86f - kotlin.math.abs(i - 4) * 0.012f)
            drawPath(Path().apply { moveTo(x0 - W * 0.03f, y0 - H * 0.04f); lineTo(x0, y0 + H * (0.05f + (i % 3) * 0.02f)); lineTo(x0 + W * 0.03f, y0 - H * 0.04f); close() }, Color(0xFF4A4642))
        }
        drawPath(top, Color(0xFFB9D27A))
        clipPath(top) {
            fun region(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, radius = W * r, center = Offset(W * x, H * y))
            region(0.50f, 0.70f, 0.20f, Color(0xFFC9DE8A))
            region(0.42f, 0.42f, 0.16f, Color(0xFF7FAE5A))
            region(0.26f, 0.20f, 0.14f, Color(0xFFC8826A))
            region(0.80f, 0.68f, 0.12f, Color(0xFFE2B86A))
            region(0.88f, 0.40f, 0.10f, Color(0xFFEFE0B0))
            region(0.14f, 0.50f, 0.11f, Color(0xFFA9A7B8))
            region(0.50f, 0.86f, 0.08f, Color(0xFFF1E6C8))
            region(0.54f, 0.26f, 0.09f, Color(0xFF5E8F45))
            region(0.30f, 0.64f, 0.07f, Color(0xFFB8AFA0))
            region(0.78f, 0.50f, 0.05f, Color(0xFFF5D06A))
            drawOval(Color(0xFF64B5F6), topLeft = Offset(W * 0.61f, H * 0.50f), size = Size(W * 0.10f, H * 0.09f))
            drawPath(Path().apply {
                moveTo(W * 0.62f, H * 0.08f); cubicTo(W * 0.58f, H * 0.3f, W * 0.66f, H * 0.45f, W * 0.60f, H * 0.62f)
                cubicTo(W * 0.56f, H * 0.72f, W * 0.62f, H * 0.82f, W * 0.66f, H * 0.95f)
            }, Color(0xFF64B5F6), style = Stroke(width = W * 0.008f))
            listOf(0.36f to 0.38f, 0.42f to 0.33f, 0.47f to 0.41f, 0.38f to 0.47f, 0.33f to 0.44f, 0.45f to 0.49f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.012f
                drawLine(Color(0xFF4E342E), Offset(px, py), Offset(px, py + r * 1.4f), strokeWidth = r * 0.4f)
                drawCircle(Color(0xFF2E5E2E), radius = r, center = Offset(px, py))
            }
            listOf(0.76f to 0.66f, 0.83f to 0.70f, 0.22f to 0.18f, 0.30f to 0.15f, 0.18f to 0.25f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.025f
                drawPath(Path().apply { moveTo(px - r, py + r * 0.6f); lineTo(px, py - r * 0.9f); lineTo(px + r, py + r * 0.6f); close() }, Color(0xFF6D4C41))
                drawPath(Path().apply { moveTo(px - r * 0.3f, py - r * 0.4f); lineTo(px, py - r * 0.9f); lineTo(px + r * 0.3f, py - r * 0.4f); close() }, Color.White)
            }
        }
        drawPath(top, Color(0xFF3E2723).copy(alpha = 0.55f), style = Stroke(width = 4f))
        val ix = W * 0.70f
        val iy = H * 0.10f
        drawOval(Color(0xFF4A4642), topLeft = Offset(ix - W * 0.07f, iy - H * 0.01f), size = Size(W * 0.14f, H * 0.09f))
        drawOval(Color(0xFFD7DCE6), topLeft = Offset(ix - W * 0.07f, iy - H * 0.05f), size = Size(W * 0.14f, H * 0.08f))
        val cc = Offset(W * 0.93f, H * 0.12f)
        val cr = W * 0.035f
        drawCircle(Color(0x553E2723), radius = cr, center = cc, style = Stroke(width = 2f))
        drawPath(Path().apply { moveTo(cc.x, cc.y - cr * 1.3f); lineTo(cc.x + cr * 0.25f, cc.y); lineTo(cc.x, cc.y + cr * 1.3f); lineTo(cc.x - cr * 0.25f, cc.y); close() }, Color(0xAA3E2723))
        drawPath(Path().apply { moveTo(cc.x - cr * 1.3f, cc.y); lineTo(cc.x, cc.y + cr * 0.25f); lineTo(cc.x + cr * 1.3f, cc.y); lineTo(cc.x, cc.y - cr * 0.25f); close() }, Color(0x773E2723))
        // Jalur gate antar area
        WORLD_LINKS.forEach { (a, b) ->
            drawLine(Color(0xFF5D4037).copy(alpha = 0.75f), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        for (i in 1 until route.size) {
            val a = route[i - 1]
            val b = route[i]
            drawLine(Color(0xFFFFD54F), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 7f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), phase = -pulse * 28f))
        }
        val sx = W * selected.mapX
        val sy = H * selected.mapY
        drawCircle(Color(0xFFE53935).copy(alpha = 1f - pulse), radius = 22f + pulse * 30f, center = Offset(sx, sy), style = Stroke(width = 4f))
    }
}

/** Aincrad: kastil melayang bertingkat F1 (bawah, terluas) sampai F7. Ketuk lantai untuk info. */
@Composable
private fun AincradCanvas(selected: Int, pulse: Float, onSelect: (Int) -> Unit) {
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val n = (1..7).minBy { kotlin.math.abs(size.height * floorY(it) - p.y) }
                    onSelect(n)
                }
            },
    ) {
        val W = size.width
        val H = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1634), Color(0xFF27477A), Color(0xFFF2B880))))
        for (i in 0 until 40) {
            val x = ((i * 97) % 100) / 100f * W
            val y = ((i * 53) % 45) / 100f * H
            drawCircle(Color.White.copy(alpha = 0.3f + ((i * 31) % 7) / 10f), radius = 1.6f, center = Offset(x, y))
        }
        listOf(0.12f to 0.80f, 0.85f to 0.70f, 0.30f to 0.93f, 0.70f to 0.95f).forEach { (cx, cy) ->
            for (k in 0 until 4) drawCircle(Color.White.copy(alpha = 0.35f), radius = W * (0.05f + k * 0.012f), center = Offset(W * (cx + k * 0.03f), H * cy))
        }
        // Tiang penghubung antar lantai
        for (n in 1..6) {
            val y0 = H * floorY(n)
            val y1 = H * floorY(n + 1)
            val r0 = W * floorR(n)
            listOf(-0.85f, -0.4f, 0.4f, 0.85f).forEach { k ->
                drawLine(Color(0xFF5D5A66), Offset(W / 2f + r0 * k * 0.85f, y0), Offset(W / 2f + W * floorR(n + 1) * k * 0.85f, y1), strokeWidth = 4f)
            }
        }
        for (n in 1..7) {
            val f = AINCRAD_FLOORS[n - 1]
            val cy = H * floorY(n)
            val rx = W * floorR(n)
            val ry = rx * 0.16f
            val open = n == 1
            // Sisi bawah (batu)
            drawOval(Color(0xFF3E3B44), topLeft = Offset(W / 2f - rx, cy - ry + ry * 0.7f), size = Size(rx * 2f, ry * 2f))
            drawOval(if (open) f.land else f.land.copy(alpha = 0.55f), topLeft = Offset(W / 2f - rx, cy - ry), size = Size(rx * 2f, ry * 2f))
            if (!open) drawOval(Color(0x66000000), topLeft = Offset(W / 2f - rx, cy - ry), size = Size(rx * 2f, ry * 2f))
            if (n == selected) {
                drawOval(Color(0xFFFFD54F).copy(alpha = 0.4f + pulse * 0.5f), topLeft = Offset(W / 2f - rx - 6f, cy - ry - 4f), size = Size(rx * 2f + 12f, ry * 2f + 8f), style = Stroke(4f))
            }
            val lay = tm.measure("F$n · ${f.name}" + if (open) "" else " 🔒", androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 11.sp))
            drawText(lay, topLeft = Offset(W / 2f + rx + 10f, cy - lay.size.height / 2f))
        }
        // Puncak menara
        val topY = H * floorY(7) - W * floorR(7) * 0.5f
        drawPath(Path().apply { moveTo(W / 2f - 14f, topY + 30f); lineTo(W / 2f, topY - 40f); lineTo(W / 2f + 14f, topY + 30f); close() }, Color(0xFF8E8AA0))
    }
}

private fun floorY(n: Int) = 0.88f - (n - 1) * 0.118f
private fun floorR(n: Int) = 0.34f - (n - 1) * 0.038f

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
