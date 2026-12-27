package com.aincrad.launcher.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.FieldRegions

/** Mode lawan Colosseum. */
enum class ArenaMode(val label: String, val subtitle: String, val online: Boolean) {
    BOSS("Boss Monster", "Pilih atau acak boss Floor 1 & 2", false),
    NPC("NPC Petarung", "Duel petarung level sama / acak", false),
    PVP("PvP Arena", "Peta 3 jalur · 1v1 / 3v3 / 5v5 vs NPC", false),
    PARTY("Antar Party", "Party vs party online", true),
}

/** Pengaturan pertandingan. bossIndex -1 = acak (indeks ke [FieldRegions.allBosses]). */
data class ArenaConfig(
    val mode: ArenaMode = ArenaMode.BOSS,
    val bossIndex: Int = -1,
    val npcSameLevel: Boolean = true,
    val npcCount: Int = 1,
    /** Jumlah pemain per tim PvP Arena (1, 3, 5). */
    val pvpSize: Int = 3,
)

private val Gold = Color(0xFFFFD54F)
private val Sand = Color(0xFFE3C48A)
private val PanelBg = Color(0xCC1A120C)
private val Shape = RoundedCornerShape(8.dp)

/**
 * Lobby Colosseum: pilih mode (Boss, NPC, PvP, Party) dan lawan, lalu masuk arena real-time
 * (sistem tempur sama dengan open world, di dalam lingkaran arena seluas Colosseum Roma).
 */
@Composable
fun SaoColosseumScreen(
    character: CharacterState,
    city: WorldArea,
    initial: ArenaConfig,
    onStart: (ArenaConfig) -> Unit,
    onBack: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    var mode by remember { mutableStateOf(initial.mode) }
    var bossIndex by remember { mutableIntStateOf(initial.bossIndex) }
    var sameLevel by remember { mutableStateOf(initial.npcSameLevel) }
    var count by remember { mutableIntStateOf(initial.npcCount) }
    var pvpSize by remember { mutableIntStateOf(initial.pvpSize) }
    val bosses = remember { FieldRegions.allBosses() }

    Row(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2B1A10), Color(0xFF120B06))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(10.dp),
    ) {
        // Kiri: mode
        Column(Modifier.width(200.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("COLOSSEUM", style = SaoTypography.panelTitle, color = Gold)
            Text("Gerbang ${city.label}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
            ArenaMode.entries.forEach { m ->
                val icon: ImageVector = when (m) {
                    ArenaMode.BOSS -> Icons.Filled.Whatshot
                    ArenaMode.NPC -> Icons.Filled.Person
                    ArenaMode.PVP -> Icons.Filled.SportsKabaddi
                    ArenaMode.PARTY -> Icons.Filled.Groups
                }
                val sel = m == mode
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(Shape)
                        .background(if (sel) Gold.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                        .border(if (sel) 2.dp else 1.dp, if (sel) Gold else Color.White.copy(alpha = 0.2f), Shape)
                        .clickable { onPlaySound(SaoSfx.CLICK); mode = m }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, tint = if (m.online) Color.Gray else Gold, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.label.uppercase(), style = SaoTypography.chip, color = Color.White)
                        Text(m.subtitle, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), maxLines = 1)
                    }
                    if (m.online) Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        // Tengah: pilihan lawan
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(Shape)
                .background(PanelBg)
                .border(1.dp, Gold.copy(alpha = 0.4f), Shape)
                .padding(10.dp),
        ) {
            when (mode) {
                ArenaMode.BOSS -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("PILIH BOSS", style = SaoTypography.chip, color = Gold, modifier = Modifier.weight(1f))
                        Chip("ACAK", bossIndex == -1) { onPlaySound(SaoSfx.CLICK); bossIndex = -1 }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(bosses.indices.toList()) { i ->
                            val (reg, b) = bosses[i]
                            val sel = i == bossIndex
                            val lv = if (b.rank == 2) reg.maxLv + 4 else reg.levelAt(reg.zones.firstOrNull { it.id == b.zoneId }?.difficulty ?: 1f) + 3
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) Gold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (sel) Gold else Color.Transparent, RoundedCornerShape(6.dp))
                                    .clickable { onPlaySound(SaoSfx.CLICK); bossIndex = i }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(if (b.rank == 2) "☠" else "◆", style = SaoTypography.chip, color = if (b.rank == 2) Color(0xFFFF5252) else Color(0xFFFFAB40))
                                Spacer(Modifier.width(6.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(b.name, style = SaoTypography.itemTitle, color = Color.White, maxLines = 1)
                                    Text(reg.name + " · " + (if (b.rank == 2) "Boss Utama" else "Mini Boss") + " · Drop: " + (ItemCatalog.get(b.uniqueDrop)?.name ?: "-"),
                                        style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), maxLines = 1)
                                }
                                Text("LV $lv", style = SaoTypography.chip, color = if (lv > character.level + 5) Color(0xFFFF8A80) else Gold)
                            }
                        }
                    }
                }
                ArenaMode.NPC -> {
                    Text("LEVEL LAWAN", style = SaoTypography.chip, color = Gold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("SAMA · LV ${character.level}", sameLevel) { onPlaySound(SaoSfx.CLICK); sameLevel = true }
                        Chip("ACAK · LV ${(character.level - 3).coerceAtLeast(1)}-${character.level + 5}", !sameLevel) { onPlaySound(SaoSfx.CLICK); sameLevel = false }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("JUMLAH LAWAN", style = SaoTypography.chip, color = Gold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..3).forEach { n -> Chip("1 vs $n", count == n) { onPlaySound(SaoSfx.CLICK); count = n } }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Petarung NPC memakai kelas acak (Swordsman, Knight, Assassin, Mage, Archer, Cleric) lengkap dengan " +
                            "serangan jarak dekat/jauh dan skill area. Lingkaran merah di tanah = skill akan meledak: DASH keluar lingkaran untuk menghindar.",
                        style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f),
                    )
                }
                ArenaMode.PVP -> {
                    Text("UKURAN TIM", style = SaoTypography.chip, color = Gold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 5).forEach { n -> Chip("$n vs $n", pvpSize == n) { onPlaySound(SaoSfx.CLICK); pvpSize = n } }
                    }
                    Spacer(Modifier.height(10.dp))
                    MobaMiniMap(Modifier.fillMaxWidth().height(110.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Lembah Tiga Jalur: markas biru (kamu) di kiri bawah, markas merah di kanan atas. 3 jalur (atas, tengah, bawah) dengan " +
                            "3 menara per jalur, sungai diagonal, hutan bertebing, Lord Tanduk & Kadal Purba. Prajurit muncul tiap 30 detik. " +
                            "Hancurkan menara berurutan lalu Inti Merah untuk menang. Tumbang = bangkit lagi di markas. " +
                            if (pvpSize == 1) "1v1: hanya jalur tengah." else "Tim biru diisi pahlawan NPC.",
                        style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f),
                    )
                    Text("Multiplayer online menyusul setelah akun online tersedia.", style = SaoTypography.itemCaption, color = Color(0xFF80DEEA))
                }
                ArenaMode.PARTY -> {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(42.dp))
                        Text("SEGERA HADIR", style = SaoTypography.panelTitle, color = Color.White)
                        Text(
                            if (mode == ArenaMode.PVP) "Duel antar pemain butuh akun online. Akan dibuka bersama fitur Party online (undang lewat kode)."
                            else "Pertarungan party vs party (maks 4 orang per party) dibuka setelah Party online tersedia.",
                            style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        // Kanan: arena & tombol
        Column(
            Modifier
                .width(220.dp)
                .fillMaxHeight()
                .clip(Shape)
                .background(PanelBg)
                .border(1.dp, Gold.copy(alpha = 0.4f), Shape)
                .padding(10.dp),
        ) {
            ColosseumEmblem(Modifier.fillMaxWidth().height(90.dp))
            Spacer(Modifier.height(6.dp))
            Text("ARENA · 83 × 48 m", style = SaoTypography.chip, color = Gold)
            Text(
                "Lantai pasir elips setara Colosseum Roma, dikelilingi tribun penonton. Sistem tempur sama dengan open world: joystick, serang, skill, dash, potion.",
                style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(6.dp))
            Text("• HP & MP penuh saat mulai\n• Kalah tanpa penalti\n• Menang: EXP, Gold + bonus juara\n• Boss: peluang drop item unik",
                style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f))
            Spacer(Modifier.weight(1f))
            val canStart = !mode.online
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(Shape)
                    .background(if (canStart) Gold else Color.White.copy(alpha = 0.12f))
                    .clickable(enabled = canStart) {
                        onPlaySound(SaoSfx.MENU_OPEN)
                        onStart(ArenaConfig(mode, bossIndex, sameLevel, count, pvpSize))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (canStart) "MASUK ARENA" else "TERKUNCI", style = SaoTypography.dialogTitle, color = if (canStart) Color.Black else Color.White.copy(alpha = 0.5f))
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(Shape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable { onPlaySound(SaoSfx.CLICK); onBack() },
                contentAlignment = Alignment.Center,
            ) {
                Text("KEMBALI KE KOTA", style = SaoTypography.chip, color = Color.White)
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = SaoTypography.chip,
        color = if (selected) Color.Black else Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Gold else Color.White.copy(alpha = 0.08f))
            .border(1.dp, Gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Peta mini PvP Arena: 3 jalur, sungai, markas biru & merah. */
@Composable
private fun MobaMiniMap(modifier: Modifier) {
    Canvas(modifier) {
        val side = minOf(size.width, size.height)
        val ox = (size.width - side) / 2f
        val k = side / com.aincrad.launcher.ui.world.field.MobaMap.S
        fun p(o: Offset) = Offset(ox + o.x * k, o.y * k)
        drawRect(Color(0xFF2E5E2E), topLeft = Offset(ox, 0f), size = Size(side, side))
        drawLine(Color(0xFF4FB3D9), Offset(ox, 0f), Offset(ox + side, side), strokeWidth = side * 0.08f)
        com.aincrad.launcher.ui.world.field.MobaMap.lanes.forEach { pts ->
            for (i in 0 until pts.size - 1) drawLine(Color(0xFFC9B892), p(pts[i]), p(pts[i + 1]), strokeWidth = side * 0.05f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        drawCircle(Color(0xFF29B6F6), radius = side * 0.08f, center = p(com.aincrad.launcher.ui.world.field.MobaMap.blueBase))
        drawCircle(Color(0xFFEF5350), radius = side * 0.08f, center = p(com.aincrad.launcher.ui.world.field.MobaMap.redBase))
        for (l in 0..2) for (t in 0..2) {
            drawCircle(Color(0xFF81D4FA), radius = side * 0.018f, center = p(com.aincrad.launcher.ui.world.field.MobaMap.turretPos(true, l, t)))
            drawCircle(Color(0xFFFF8A80), radius = side * 0.018f, center = p(com.aincrad.launcher.ui.world.field.MobaMap.turretPos(false, l, t)))
        }
    }
}

/** Gambar mini Colosseum (tampak atas miring). */
@Composable
private fun ColosseumEmblem(modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height * 0.55f)
        val rx = size.width * 0.46f
        val ry = size.height * 0.40f
        for (i in 5 downTo 0) {
            val k = 0.55f + i * 0.09f
            drawOval(if (i % 2 == 0) Color(0xFFB9A58C) else Color(0xFF9C8770), topLeft = Offset(c.x - rx * k, c.y - ry * k), size = Size(rx * k * 2f, ry * k * 2f))
        }
        drawOval(Sand, topLeft = Offset(c.x - rx * 0.5f, c.y - ry * 0.5f), size = Size(rx, ry))
        drawOval(Color(0xFF6D5D50), topLeft = Offset(c.x - rx * 0.5f, c.y - ry * 0.5f), size = Size(rx, ry), style = Stroke(3f))
        for (j in 0 until 24) {
            val a = j / 24f * 6.283f
            drawCircle(if (j % 3 == 0) Color(0xFFE53935) else Color(0xFF1E88E5), radius = 2.5f,
                center = Offset(c.x + kotlin.math.cos(a) * rx * 0.85f, c.y + kotlin.math.sin(a) * ry * 0.85f))
        }
    }
}
