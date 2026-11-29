package com.aincrad.launcher.ui.world

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
    PLAINS("Verdant Plains", "Padang luas: Wild Boar, Blue Slime, herbal.", "LV 1-4", Icons.Filled.Grass, 0.48f, 0.62f, 1500f to 2780f),
    MINES("Copper Hills", "Bebatuan timur berisi bijih tembaga.", "LV 1-5", Icons.Filled.Whatshot, 0.80f, 0.70f, 2550f to 2500f),
    WOODS("Whisper Woods", "Hutan tengah: Dire Wolf & Giant Hornet.", "LV 3-7", Icons.Filled.Forest, 0.40f, 0.42f, 1300f to 1650f),
    LAIR("Kobold Lair", "Sarang Kobold dan Treant. Boss di barat laut.", "LV 5-10", Icons.Filled.Whatshot, 0.26f, 0.20f, 1200f to 950f),
    ARENA("Colosseum", "Duel giliran cepat melawan monster acak.", "All LV", Icons.Filled.SportsKabaddi, 0.30f, 0.80f),
    FLOOR2("Floor 2: Urbus", "Terbuka setelah Kobold Chieftain dikalahkan.", "LV 10+", Icons.Filled.Lock, 0.70f, 0.12f),
}

@Composable
fun SaoWorldMapScreen(
    character: CharacterState,
    playerName: String,
    onGo: (WorldArea) -> Unit,
    onOpenStatus: () -> Unit,
    onLogout: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    var selected by remember { mutableStateOf(WorldArea.PLAINS) }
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
                // Laut
                drawRect(Brush.radialGradient(listOf(Color(0xFF1E88E5), Color(0xFF0D47A1), Color(0xFF071B3A)), center = center, radius = size.maxDimension * 0.8f))
                // Pulau
                val island = Path().apply {
                    moveTo(size.width * 0.12f, size.height * 0.30f)
                    cubicTo(size.width * 0.18f, size.height * 0.02f, size.width * 0.62f, size.height * 0.0f, size.width * 0.85f, size.height * 0.14f)
                    cubicTo(size.width * 0.98f, size.height * 0.30f, size.width * 0.96f, size.height * 0.80f, size.width * 0.82f, size.height * 0.95f)
                    cubicTo(size.width * 0.60f, size.height * 1.02f, size.width * 0.20f, size.height * 0.98f, size.width * 0.10f, size.height * 0.78f)
                    cubicTo(size.width * 0.02f, size.height * 0.60f, size.width * 0.06f, size.height * 0.42f, size.width * 0.12f, size.height * 0.30f)
                    close()
                }
                drawPath(island, Color(0xFFE6D5A8))
                drawPath(island, Brush.verticalGradient(listOf(Color(0xFF2E7D32), Color(0xFF7CB342), Color(0xFF9CCC65))), alpha = 0.92f)
                drawPath(island, Color(0xFF3E2723).copy(alpha = 0.5f), style = Stroke(width = 4f))
                // Hutan & bukit
                listOf(0.36f to 0.40f, 0.44f to 0.36f, 0.32f to 0.46f, 0.22f to 0.22f, 0.30f to 0.16f).forEach { (x, y) ->
                    drawCircle(Color(0xFF1B5E20).copy(alpha = 0.6f), radius = size.minDimension * 0.06f, center = Offset(size.width * x, size.height * y))
                }
                listOf(0.78f to 0.66f, 0.84f to 0.72f).forEach { (x, y) ->
                    drawCircle(Color(0xFF8D6E63).copy(alpha = 0.7f), radius = size.minDimension * 0.05f, center = Offset(size.width * x, size.height * y))
                }
                // Jalur antar lokasi
                val links = listOf(
                    WorldArea.TOWN to WorldArea.PLAINS, WorldArea.TOWN to WorldArea.ARENA,
                    WorldArea.PLAINS to WorldArea.MINES, WorldArea.MINES to WorldArea.PORT, WorldArea.PLAINS to WorldArea.WOODS,
                    WorldArea.WOODS to WorldArea.LAIR, WorldArea.WOODS to WorldArea.FORTRESS, WorldArea.LAIR to WorldArea.FLOOR2,
                )
                links.forEach { (a, b) ->
                    drawLine(
                        Color(0xFFFFF8E1).copy(alpha = 0.85f),
                        Offset(size.width * a.mapX, size.height * a.mapY),
                        Offset(size.width * b.mapX, size.height * b.mapY),
                        strokeWidth = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                    )
                }
                // Penanda terpilih
                val sx = size.width * selected.mapX
                val sy = size.height * selected.mapY
                drawCircle(Color.White.copy(alpha = 1f - pulse), radius = 22f + pulse * 30f, center = Offset(sx, sy), style = Stroke(width = 4f))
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
            Text(
                "AINCRAD · FLOOR 1",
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
                    Text("LV ${character.level} · ${character.charClass.label}", style = SaoTypography.itemCaption, color = colors.accent)
                    Text("Gold ${formatAmount(character.col)} · 💎 ${formatAmount(character.diamond)}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(selected.label.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
            Text(selected.levels, style = SaoTypography.chip, color = colors.accent)
            Spacer(Modifier.height(4.dp))
            Text(
                if (selected == WorldArea.FLOOR2 && bossCleared) "Floor 2 terbuka! Konten segera hadir di update berikutnya." else selected.description,
                style = SaoTypography.itemCaption,
                color = Color.White.copy(alpha = 0.8f),
            )
            character.currentQuest?.let { q ->
                Spacer(Modifier.height(8.dp))
                Text("QUEST: ${q.title} (${character.questProgress}/${q.count})", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            }
            Spacer(Modifier.weight(1f))
            val locked = selected == WorldArea.FLOOR2
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (locked) Color.White.copy(alpha = 0.12f) else colors.accent)
                    .clickable {
                        onPlaySound(if (locked) SaoSfx.CLICK else SaoSfx.MENU_OPEN)
                        onGo(selected)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (locked) "TERKUNCI" else "PERGI", style = SaoTypography.dialogTitle, color = if (locked) Color.White.copy(alpha = 0.6f) else colors.textOnAccent)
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
