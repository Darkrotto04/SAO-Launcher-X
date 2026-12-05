package com.aincrad.launcher.ui.world

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.BattleAction
import com.aincrad.launcher.domain.model.BattleResult
import com.aincrad.launcher.domain.model.BattleState
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.ui.components.AvatarPose
import com.aincrad.launcher.ui.components.drawAvatarAt
import com.aincrad.launcher.ui.theme.Rajdhani
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.FieldMonster
import com.aincrad.launcher.ui.world.field.SkillGlyph
import com.aincrad.launcher.ui.world.field.SkillGlyphIcon
import com.aincrad.launcher.ui.world.field.drawMonster
import com.aincrad.launcher.ui.world.field.monsterHeight
import com.aincrad.launcher.ui.world.field.skillGlyph
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Colosseum: pertarungan giliran di dalam arena. Karakter dan monster terlihat
 * bertarung (maju menebas, terpental), penonton bersorak di tribun.
 */
@Composable
fun SaoArenaScreen(
    battle: BattleState,
    character: CharacterState,
    playerName: String,
    onAction: (BattleAction) -> Unit,
    onFinish: (Boolean) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    val textMeasurer = rememberTextMeasurer()
    val time by rememberInfiniteTransition(label = "arena").animateFloat(
        0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing), RepeatMode.Restart), label = "arenaT",
    )
    val pAtk = remember { Animatable(0f) }
    val mAtk = remember { Animatable(0f) }
    var lastMonsterHp by remember { mutableIntStateOf(battle.monsterHp) }
    var lastPlayerHp by remember { mutableIntStateOf(battle.playerHp) }
    var dmgOnMonster by remember { mutableIntStateOf(0) }
    var dmgOnPlayer by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    val monster = remember(battle.monster.id) { FieldMonster(0, battle.monster, 0f, 0f).apply { facingLeft = true } }

    var animating by remember { mutableStateOf(false) }
    LaunchedEffect(battle) {
        // Reset dulu: animasi sebelumnya bisa terpotong saat state berganti (mis. "Lawan Lagi").
        pAtk.snapTo(0f)
        mAtk.snapTo(0f)
        val mDelta = lastMonsterHp - battle.monsterHp
        val pDelta = lastPlayerHp - battle.playerHp
        lastMonsterHp = battle.monsterHp
        lastPlayerHp = battle.playerHp
        animating = true
        try {
            if (mDelta > 0) {
                dmgOnMonster = mDelta
                combo++
                pAtk.animateTo(1f, tween(520, easing = LinearEasing))
                pAtk.snapTo(0f)
            }
            if (pDelta > 0) {
                dmgOnPlayer = pDelta
                mAtk.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
                mAtk.snapTo(0f)
            }
        } finally {
            animating = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawColosseum(time)
            val w = size.width
            val h = size.height
            val floorY = h * 0.80f
            // Pemain: maju ke monster saat menyerang
            val pa = pAtk.value
            val dash = if (pa > 0f) sin(pa * PI.toFloat()) else 0f
            val playerX = w * 0.30f + dash * w * 0.24f
            val ma = mAtk.value
            val mDash = if (ma > 0f) sin(ma * PI.toFloat()) else 0f
            val monsterX = w * 0.70f - mDash * w * 0.22f
            val hurtPlayer = if (ma in 0.35f..0.75f) 1f - abs(ma - 0.55f) * 5f else 0f
            val avatarH = h * 0.46f

            // Monster
            monster.animPhase = time * (if (mDash > 0f) 10f else 4f)
            monster.hitFlash = if (pa in 0.3f..0.7f) 1f - abs(pa - 0.5f) * 5f else 0f
            monster.x = 0f
            monster.y = 0f
            val mh = monsterHeight(monster)
            val mk = (if (battle.monster.isBoss) h * 0.48f else h * 0.32f) / mh
            if (battle.monsterHp > 0 || battle.result != BattleResult.VICTORY) {
                withTransform({
                    translate(monsterX, floorY)
                    scale(mk, mk, pivot = Offset.Zero)
                }) { drawMonster(monster) }
            } else {
                // Monster lenyap jadi kristal
                for (i in 0 until 14) {
                    val a = i / 14f * 6.283f
                    val r = 40f + (time * 60f % 120f)
                    drawCircle(Color(0xFF80DEEA).copy(alpha = 0.7f), radius = 5f, center = Offset(monsterX + cos(a) * r, floorY - h * 0.15f + sin(a) * r * 0.6f))
                }
            }

            // Pemain
            drawOval(Color.Black.copy(alpha = 0.3f), topLeft = Offset(playerX - avatarH * 0.25f, floorY - avatarH * 0.05f), size = Size(avatarH * 0.5f, avatarH * 0.1f))
            val swing = if (pa > 0f) pa else 0f
            if (battle.result != BattleResult.DEFEAT) {
                drawAvatarAt(
                    character.look, colors.accent, Offset(playerX, floorY), avatarH,
                    AvatarPose(
                        walkPhase = time * 12f,
                        isWalking = pa in 0.01f..0.25f,
                        bob = sin(time * 3f) * 1.2f,
                        swing = swing,
                        combo = combo,
                        stance = 1f,
                        yaw = 1.15f,
                        pitch = 0.18f,
                        hurt = hurtPlayer.coerceAtLeast(0f),
                        blink = time % 3.6f > 3.45f,
                    ),
                    facing = 1f,
                )
            } else {
                withTransform({ rotate(-80f, Offset(playerX, floorY)) }) {
                    drawAvatarAt(character.displayLook, colors.accent, Offset(playerX, floorY), avatarH, AvatarPose(blink = true, turn = 0.6f), facing = 1f)
                }
            }

            // Efek tebasan di monster
            if (pa in 0.35f..0.85f) {
                val p = (pa - 0.35f) / 0.5f
                val r = h * 0.16f
                drawArc(
                    Color.White.copy(alpha = 1f - p), -60f + p * 40f, 150f, false,
                    topLeft = Offset(monsterX - r, floorY - h * 0.18f - r), size = Size(r * 2, r * 2),
                    style = Stroke(width = 10f * (1f - p) + 2f, cap = StrokeCap.Round),
                )
                for (i in 0 until 8) {
                    val a = i / 8f * 6.283f
                    drawLine(colors.accent.copy(alpha = 1f - p), Offset(monsterX + cos(a) * r * 0.3f * p, floorY - h * 0.18f + sin(a) * r * 0.3f * p), Offset(monsterX + cos(a) * r * (0.4f + p * 0.6f), floorY - h * 0.18f + sin(a) * r * (0.4f + p * 0.6f)), strokeWidth = 4f)
                }
                floatText(textMeasurer, "-$dmgOnMonster", monsterX, floorY - h * 0.42f - p * h * 0.08f, Color.White, 1f - p)
            }
            // Efek serangan monster ke pemain
            if (ma in 0.4f..0.9f) {
                val p = (ma - 0.4f) / 0.5f
                drawCircle(Brush.radialGradient(listOf(Color(0xCCFF5252).copy(alpha = 1f - p), Color.Transparent), center = Offset(playerX, floorY - avatarH * 0.5f), radius = h * 0.12f * (0.5f + p)), radius = h * 0.12f * (0.5f + p), center = Offset(playerX, floorY - avatarH * 0.5f))
                floatText(textMeasurer, "-$dmgOnPlayer", playerX, floorY - avatarH * 1.1f - p * h * 0.08f, Color(0xFFFF8A80), 1f - p)
            }

            // Nama di atas kepala
            label(textMeasurer, playerName, playerX, floorY - avatarH * 1.05f, Color.White)
            label(textMeasurer, "Lv.${battle.monster.level} ${battle.monster.name}", monsterX, floorY - mh * mk - h * 0.05f, if (battle.monster.isBoss) Color(0xFFFF8A80) else Color(0xFFFFE082))
        }

        // HUD atas: bar HP kiri (pemain) & kanan (monster)
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB3000000))
                    .padding(8.dp),
            ) {
                Text(playerName.uppercase() + "  LV ${character.level}", style = SaoTypography.chip, color = Color.White)
                ArenaBar(battle.playerHp / battle.playerMaxHp.toFloat(), SaoPalette.HpGreen, "HP ${battle.playerHp}/${battle.playerMaxHp}", 180.dp)
                Spacer(Modifier.height(3.dp))
                ArenaBar(battle.playerMp / battle.playerMaxMp.toFloat(), Color(0xFF42A5F5), "MP ${battle.playerMp}/${battle.playerMaxMp}", 180.dp)
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (battle.monster.isBoss) "FLOOR BOSS" else "COLOSSEUM · RONDE ${battle.turn}",
                style = SaoTypography.panelTitle,
                color = if (battle.monster.isBoss) Color(0xFFFF8A80) else Color(0xFFFFD54F),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB3000000))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            Column(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB3000000))
                    .padding(8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(battle.monster.name.uppercase() + "  LV ${battle.monster.level}", style = SaoTypography.chip, color = Color(0xFFFF8A80))
                ArenaBar(battle.monsterHp / battle.monster.maxHp.toFloat(), Color(0xFFE53935), "${battle.monsterHp}/${battle.monster.maxHp}", 180.dp)
            }
        }

        // Log kiri bawah
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(10.dp)
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x99000000))
                .padding(8.dp),
        ) {
            battle.log.takeLast(3).forEachIndexed { i, line ->
                Text("› $line", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f + 0.45f * (i + 1) / 3f), maxLines = 1)
            }
        }

        // Aksi kanan bawah
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(12.dp),
        ) {
            if (battle.result == BattleResult.ONGOING) {
                val busy = animating
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    ArenaButton(SkillGlyph.HEAL, "POTION ${battle.potions}", 56.dp, battle.potions > 0 && !busy) { onPlaySound(SaoSfx.CLICK); onAction(BattleAction.POTION) }
                    ArenaButton(character.charClass.skillGlyph(), "ULTI ${character.charClass.skillMpCost}MP", 62.dp, battle.playerMp >= character.charClass.skillMpCost && !busy) { onPlaySound(SaoSfx.CLICK); onAction(BattleAction.SWORD_SKILL) }
                    ArenaButton(SkillGlyph.CROSSED_SWORDS, "SERANG", 80.dp, !busy) { onPlaySound(SaoSfx.CLICK); onAction(BattleAction.ATTACK) }
                    ArenaButton(SkillGlyph.SPIN, "KABUR", 50.dp, !busy) { onPlaySound(SaoSfx.CLICK); onAction(BattleAction.FLEE) }
                }
            }
        }

        if (battle.result != BattleResult.ONGOING) {
            val (title, tint) = when (battle.result) {
                BattleResult.VICTORY -> "VICTORY" to SaoPalette.HpGreen
                BattleResult.DEFEAT -> "DEFEATED" to SaoPalette.CancelRed
                else -> "ESCAPED" to SaoPalette.HpYellow
            }
            Column(
                Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xD90B1424))
                    .border(2.dp, tint, RoundedCornerShape(12.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, style = SaoTypography.hudClock, color = tint)
                if (battle.result == BattleResult.VICTORY) {
                    Text("+${battle.monster.exp} EXP  ·  +${battle.monster.col} Gold", style = SaoTypography.chip, color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ResultButton("KEMBALI", colors.accent) { onPlaySound(SaoSfx.CLICK); onFinish(false) }
                    if (battle.result != BattleResult.DEFEAT && !battle.monster.isBoss) {
                        ResultButton("LAWAN LAGI", SaoPalette.HpGreen) { onPlaySound(SaoSfx.CLICK); onFinish(true) }
                    }
                }
            }
        }
    }
}

/** Tribun Colosseum: dinding lengkung berlapis, penonton, panji, obor, lantai pasir. */
private fun DrawScope.drawColosseum(time: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2C3E63), Color(0xFFE59866), Color(0xFFF6D6A8)), endY = h * 0.35f))
    // Tribun bertingkat (busur)
    val stone = listOf(Color(0xFF8D7B68), Color(0xFFA48F79), Color(0xFFB8A48C))
    for (tier in 0 until 3) {
        val top = h * (0.10f + tier * 0.12f)
        val bottom = top + h * 0.13f
        drawRect(Brush.verticalGradient(listOf(stone[tier], Color(0xFF6E5E4E)), startY = top, endY = bottom), topLeft = Offset(0f, top), size = Size(w, bottom - top))
        // Lengkung pintu
        val archW = w / (10f + tier * 2f)
        var x = archW * 0.25f
        while (x < w) {
            val aTop = top + (bottom - top) * 0.25f
            drawRect(Color(0xFF3B2F25), topLeft = Offset(x, aTop + archW * 0.25f), size = Size(archW * 0.5f, bottom - aTop - archW * 0.25f))
            drawArc(Color(0xFF3B2F25), 180f, 180f, true, topLeft = Offset(x, aTop), size = Size(archW * 0.5f, archW * 0.5f))
            x += archW
        }
        // Penonton
        var cx = 0f
        var i = 0
        while (cx < w) {
            val hh = (i * 7919 + tier * 131) % 97
            val c = listOf(Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFFFFD54F), Color(0xFF81C784), Color(0xFFBA68C8), Color(0xFFFFFFFF))[hh % 6]
            val jump = if ((hh + (time * 4).toInt()) % 9 == 0) -6f else sin(time * 5f + i) * 1.5f
            val py = top - 4f + jump
            drawCircle(Color(0xFFFFCCBC), radius = 5f, center = Offset(cx, py - 9f))
            drawRect(c, topLeft = Offset(cx - 5f, py - 4f), size = Size(10f, 10f))
            cx += 13f + (hh % 5)
            i++
        }
        drawLine(Color(0xFF5D4A3A), Offset(0f, bottom), Offset(w, bottom), strokeWidth = 4f)
    }
    // Panji
    listOf(0.12f, 0.36f, 0.64f, 0.88f).forEachIndexed { i, fx ->
        val bx = w * fx
        val sway = sin(time * 2f + i) * 6f
        drawLine(Color(0xFF5D4037), Offset(bx, h * 0.02f), Offset(bx, h * 0.16f), strokeWidth = 4f)
        drawPath(Path().apply {
            moveTo(bx, h * 0.03f); lineTo(bx + 34f + sway, h * 0.04f); lineTo(bx + 30f + sway, h * 0.12f); lineTo(bx, h * 0.11f); close()
        }, if (i % 2 == 0) Color(0xFFC62828) else Color(0xFF1565C0))
    }
    // Dinding arena + lantai pasir elips
    val wallTop = h * 0.46f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7A6552), Color(0xFF4E3F32)), startY = wallTop, endY = h * 0.58f), topLeft = Offset(0f, wallTop), size = Size(w, h * 0.12f))
    drawOval(
        Brush.radialGradient(listOf(Color(0xFFF1DDB0), Color(0xFFD9BE88), Color(0xFFB89A66)), center = Offset(w / 2f, h * 0.82f), radius = w * 0.6f),
        topLeft = Offset(-w * 0.1f, h * 0.55f), size = Size(w * 1.2f, h * 0.6f),
    )
    drawOval(Color(0x22000000), topLeft = Offset(w * 0.2f, h * 0.68f), size = Size(w * 0.6f, h * 0.22f), style = Stroke(width = 3f))
    // Bekas goresan di pasir
    for (i in 0 until 12) {
        val sx = w * (0.1f + (i * 0.073f) % 0.8f)
        val sy = h * (0.64f + (i * 0.031f) % 0.3f)
        drawLine(Color(0x22704E2A), Offset(sx, sy), Offset(sx + 26f, sy + 4f), strokeWidth = 2f)
    }
    // Obor
    listOf(0.04f, 0.96f).forEach { fx ->
        val bx = w * fx
        val by = h * 0.62f
        drawLine(Color(0xFF4E342E), Offset(bx, by), Offset(bx, by - h * 0.18f), strokeWidth = 8f)
        val f = 1f + sin(time * 18f) * 0.15f
        drawCircle(Brush.radialGradient(listOf(Color(0x99FFB300), Color.Transparent), center = Offset(bx, by - h * 0.2f), radius = h * 0.12f * f), radius = h * 0.12f * f, center = Offset(bx, by - h * 0.2f))
        drawCircle(Color(0xFFFF7043), radius = h * 0.022f * f, center = Offset(bx, by - h * 0.2f))
        drawCircle(Color(0xFFFFF176), radius = h * 0.011f * f, center = Offset(bx, by - h * 0.205f))
    }
}

private fun DrawScope.floatText(tm: androidx.compose.ui.text.TextMeasurer, text: String, x: Float, y: Float, color: Color, alpha: Float) {
    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(text), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = color.copy(alpha = alpha.coerceIn(0f, 1f))))
    drawText(l, color = Color.Black.copy(alpha = alpha.coerceIn(0f, 1f) * 0.6f), topLeft = Offset(x - l.size.width / 2f + 2f, y + 2f))
    drawText(l, topLeft = Offset(x - l.size.width / 2f, y))
}

private fun DrawScope.label(tm: androidx.compose.ui.text.TextMeasurer, text: String, x: Float, y: Float, color: Color) {
    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(text), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = color, textAlign = TextAlign.Center))
    drawRoundRect(Color(0x88000000), topLeft = Offset(x - l.size.width / 2f - 8f, y - 2f), size = Size(l.size.width + 16f, l.size.height + 4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f))
    drawText(l, topLeft = Offset(x - l.size.width / 2f, y))
}

@Composable
private fun ArenaBar(fraction: Float, color: Color, text: String, width: Dp) {
    Box(
        Modifier
            .width(width)
            .height(14.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.6f)),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(Brush.verticalGradient(listOf(color.copy(alpha = 0.7f), color))))
        Text(text, style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun ArenaButton(glyph: SkillGlyph, label: String, size: Dp, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xE63A2A1A), Color(0xE6140E08))))
                .border(2.dp, if (enabled) Color(0xFFFFD54F) else Color.Gray, CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            SkillGlyphIcon(glyph, Modifier.size(size * 0.55f))
            if (!enabled) Box(Modifier.fillMaxSize().background(Color(0x88000000)))
        }
        Text(label, style = SaoTypography.chip.copy(fontSize = 10.sp), color = Color.White)
    }
}

@Composable
private fun ResultButton(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.25f))
            .border(1.dp, color, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SaoTypography.chip, color = Color.White) }
}
