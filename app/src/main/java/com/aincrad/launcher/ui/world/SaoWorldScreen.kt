package com.aincrad.launcher.ui.world

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.BattleAction
import com.aincrad.launcher.domain.model.BattleResult
import com.aincrad.launcher.domain.model.BattleState
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.MonsterDef
import com.aincrad.launcher.ui.world.field.SaoFieldScreen
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.components.hudBarPath
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.theme.hpColorFor

enum class WorldStage { LOGIN, LINKING, CREATE, HUB, BATTLE, FIELD }

@Immutable
data class WorldState(
    val stage: WorldStage = WorldStage.LOGIN,
    val battle: BattleState? = null,
    /** Pesan sekali tampil di hub (bonus login, hasil battle). */
    val banner: String? = null,
    /** true = dibuka dari Character Status hanya untuk ubah avatar (tutup setelah simpan). */
    val createOnly: Boolean = false,
    /** Notifikasi singkat di field (quest, drop, level up). */
    val notice: String? = null,
    val noticeId: Int = 0,
)

/** Level minimum untuk menantang Floor Boss. */
const val BOSS_MIN_LEVEL = 5

private val CardShape = RoundedCornerShape(6.dp)

/**
 * Jendela SAO World: layar penuh di atas launcher.
 * Login → animasi Link Start → Town of Beginnings (hub) → Battle.
 */
@Composable
fun SaoWorldScreen(
    state: WorldState,
    character: CharacterState,
    playerName: String,
    onLinkStart: () -> Unit,
    onLinked: () -> Unit,
    onHunt: () -> Unit,
    onBoss: () -> Unit,
    onBattleAction: (BattleAction) -> Unit,
    onBattleFinish: (huntAgain: Boolean) -> Unit,
    onOpenStatus: () -> Unit,
    onComingSoon: (String) -> Unit,
    onLogout: () -> Unit,
    onSaveAvatar: (AvatarLook) -> Unit,
    onCancelCreate: () -> Unit,
    onEnterField: () -> Unit,
    onExitField: () -> Unit,
    onFieldKill: (MonsterDef, String?) -> Unit,
    onFieldGather: (String) -> Unit,
    onFieldConsume: (String) -> Unit,
    onFieldDeath: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF0050A12), Color(0xF00B1626), Color(0xF0050A12)),
                ),
            )
            // Tangkap semua sentuhan agar tidak tembus ke layar utama.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        AnimatedContent(
            targetState = state.stage,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "worldStage",
        ) { stage ->
            when (stage) {
                WorldStage.LOGIN -> LoginStage(playerName, character, onLinkStart, onLogout, onPlaySound)
                WorldStage.LINKING -> LinkStartStage(onLinked, onPlaySound)
                WorldStage.CREATE -> SaoCharacterCreator(
                    initial = character.look,
                    playerName = playerName,
                    isFirstTime = !character.hasCreatedCharacter,
                    onConfirm = onSaveAvatar,
                    onCancel = onCancelCreate,
                    onPlaySound = onPlaySound,
                )
                WorldStage.HUB -> HubStage(state, character, playerName, onEnterField, onHunt, onBoss, onOpenStatus, onComingSoon, onLogout, onPlaySound)
                WorldStage.FIELD -> SaoFieldScreen(
                    character = character,
                    playerName = playerName,
                    notice = state.notice,
                    noticeId = state.noticeId,
                    onKill = onFieldKill,
                    onGather = onFieldGather,
                    onConsume = onFieldConsume,
                    onDeath = onFieldDeath,
                    onExit = onExitField,
                    onOpenStatus = onOpenStatus,
                    onPlaySound = onPlaySound,
                )
                WorldStage.BATTLE -> state.battle?.let { BattleStage(it, character.charClass.skillName, character.charClass.skillMpCost, onBattleAction, onBattleFinish, onPlaySound) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Login
// ---------------------------------------------------------------------------

@Composable
private fun LoginStage(
    playerName: String,
    character: CharacterState,
    onLinkStart: () -> Unit,
    onClose: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            CloseButton {
                onPlaySound(SaoSfx.CLICK)
                onClose()
            }
        }
        Spacer(Modifier.weight(1f))
        Text("SAO WORLD", style = SaoTypography.hudClock, color = colors.accent)
        Text("AINCRAD · FLOOR 1", style = SaoTypography.hudDate, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(36.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, colors.accent.copy(alpha = 0.5f), CardShape)
                .padding(18.dp),
        ) {
            Text("LOGIN", style = SaoTypography.sectionLabel, color = colors.accent)
            Spacer(Modifier.height(10.dp))
            LoginRow("ACCOUNT", playerName.uppercase())
            LoginRow("LEVEL", "LV ${character.level}")
            LoginRow("COL", "%,d".format(character.col))
            LoginRow("DAILY BONUS", if (character.dailyBonusClaimedToday) "Sudah diklaim" else "Tersedia saat login")
        }

        Spacer(Modifier.height(32.dp))
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.55f), colors.accent.copy(alpha = 0.1f))))
                .border(2.dp, colors.accent, CircleShape)
                .clickable {
                    onPlaySound(SaoSfx.MENU_OPEN)
                    onLinkStart()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("LINK\nSTART", style = SaoTypography.dialogTitle, color = Color.White, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1.2f))
        Text(
            "Nama akun mengikuti nama Player di panel Player.",
            style = SaoTypography.itemCaption,
            color = Color.White.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LoginRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.width(110.dp))
        Text(value, style = SaoTypography.itemTitle, color = Color.White)
    }
}

// ---------------------------------------------------------------------------
// Link Start (animasi terowongan cincin)
// ---------------------------------------------------------------------------

@Composable
private fun LinkStartStage(onLinked: () -> Unit, onPlaySound: (SaoSfx) -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2200, easing = LinearEasing))
        onPlaySound(SaoSfx.ALERT)
        onLinked()
    }
    val ringColors = listOf(
        Color(0xFFFF5252), Color(0xFFFFAB40), Color(0xFFFFEB3B), Color(0xFF69F0AE),
        Color(0xFF40C4FF), Color(0xFF7C4DFF), Color(0xFFFF4081),
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val maxR = size.maxDimension * 0.9f
            for (i in 0 until 14) {
                val phase = ((p * 3f + i / 14f) % 1f)
                val r = maxR * phase * phase
                drawCircle(
                    color = ringColors[i % ringColors.size],
                    radius = r,
                    center = center,
                    alpha = (1f - phase) * 0.9f,
                    style = Stroke(width = 3f + 18f * phase),
                )
            }
            // Kilatan putih di akhir
            if (p > 0.85f) {
                drawRect(Color.White, alpha = ((p - 0.85f) / 0.15f).coerceIn(0f, 1f))
            }
        }
        val textAlpha by animateFloatAsState(if (progress.value < 0.8f) 1f else 0f, tween(200), label = "linkText")
        Text(
            "LINK START",
            style = SaoTypography.hudClock,
            color = Color.White.copy(alpha = textAlpha),
        )
    }
}

// ---------------------------------------------------------------------------
// Hub: Town of Beginnings
// ---------------------------------------------------------------------------

@Composable
private fun HubStage(
    state: WorldState,
    character: CharacterState,
    playerName: String,
    onEnterField: () -> Unit,
    onHunt: () -> Unit,
    onBoss: () -> Unit,
    onOpenStatus: () -> Unit,
    onComingSoon: (String) -> Unit,
    onLogout: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TOWN OF BEGINNINGS", style = SaoTypography.panelTitle, color = Color.White)
                Text("FLOOR 1 · SAFE ZONE", style = SaoTypography.itemCaption, color = colors.accent)
            }
            CloseButton {
                onPlaySound(SaoSfx.CLICK)
                onLogout()
            }
        }
        Spacer(Modifier.height(14.dp))

        // Kartu pemain
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, colors.accent.copy(alpha = 0.4f), CardShape)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SaoAvatarPortrait(character.look, 48.dp, accent = colors.accent)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(playerName.uppercase(), style = SaoTypography.itemTitle, color = Color.White)
                    Text("${character.race.label} · ${character.charClass.label}".uppercase(), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                }
                Text("LV ${character.level}", style = SaoTypography.itemTitle, color = colors.accent)
            }
            Spacer(Modifier.height(6.dp))
            WorldBar("EXP", character.expFraction, "${character.exp} / ${character.expToNext}", colors.accent)
            Spacer(Modifier.height(6.dp))
            Row {
                Text("HP ${character.maxHp}", style = SaoTypography.itemCaption, color = SaoPalette.HpGreen, modifier = Modifier.weight(1f))
                Text("ATK ${character.attack}", style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.weight(1f))
                Text("DEF ${character.defense}", style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.weight(1f))
                Text("COL %,d".format(character.col), style = SaoTypography.itemCaption, color = SaoPalette.HpYellow)
            }
            if (character.statPoints > 0) {
                Spacer(Modifier.height(6.dp))
                Text("${character.statPoints} stat points belum dibagi → buka STATUS", style = SaoTypography.itemCaption, color = colors.accent)
            }
        }

        state.banner?.let { banner ->
            Spacer(Modifier.height(10.dp))
            Text(
                banner,
                style = SaoTypography.itemCaption,
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(colors.accent.copy(alpha = 0.22f))
                    .padding(10.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        // Tombol utama: masuk field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(CardShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF558B2F), Color(0xFF33691E))))
                .border(1.dp, Color(0xFFAED581), CardShape)
                .clickable {
                    onPlaySound(SaoSfx.MENU_OPEN)
                    onEnterField()
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Flag, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("KE FIELD: VERDANT PLAINS", style = SaoTypography.chip, color = Color.White)
                Text(
                    character.currentQuest?.let { "Quest: ${it.title} (${character.questProgress}/${it.count})" } ?: "Jelajah bebas, gather, auto-hunt",
                    style = SaoTypography.itemCaption,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val bossUnlocked = character.level >= BOSS_MIN_LEVEL
        val tiles = listOf(
            HubTile("Arena", "Duel giliran cepat", Icons.Filled.Whatshot, true) { onHunt() },
            HubTile("Floor Boss", if (bossUnlocked) "Tantang penguasa lantai" else "Butuh LV $BOSS_MIN_LEVEL", Icons.Filled.LocalFireDepartment, bossUnlocked) { onBoss() },
            HubTile("Status", "Stat & equipment", Icons.Filled.Person, true) { onOpenStatus() },
            HubTile("Quest", "Segera hadir", Icons.Filled.Flag, true) { onComingSoon("Quest Board") },
            HubTile("Shop", "Segera hadir", Icons.Filled.Storefront, true) { onComingSoon("Item Shop") },
            HubTile("Logout", "Kembali ke launcher", Icons.AutoMirrored.Filled.Logout, true) { onLogout() },
        )
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    HubTileView(tile, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        tile.onClick()
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private data class HubTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun HubTileView(tile: HubTile, modifier: Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Column(
        modifier = modifier
            .aspectRatio(1.4f)
            .clip(CardShape)
            .background(if (tile.enabled) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.03f))
            .border(1.dp, colors.accent.copy(alpha = if (tile.enabled) 0.6f else 0.2f), CardShape)
            .clickable(enabled = tile.enabled, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tile.icon, contentDescription = null, tint = if (tile.enabled) colors.accent else Color.Gray, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Text(tile.title.uppercase(), style = SaoTypography.chip, color = if (tile.enabled) Color.White else Color.Gray)
        Text(tile.subtitle, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f), maxLines = 1)
    }
}

// ---------------------------------------------------------------------------
// Battle
// ---------------------------------------------------------------------------

@Composable
private fun BattleStage(
    battle: BattleState,
    skillName: String,
    skillCost: Int,
    onAction: (BattleAction) -> Unit,
    onFinish: (Boolean) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    val monster = battle.monster
    val shake = remember { Animatable(0f) }
    LaunchedEffect(battle.monsterHp) {
        if (battle.monsterHp < monster.maxHp) {
            shake.snapTo(1f)
            shake.animateTo(0f, tween(250, easing = FastOutSlowInEasing))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
    ) {
        Text(if (monster.isBoss) "FLOOR BOSS" else "ENCOUNTER", style = SaoTypography.sectionLabel, color = if (monster.isBoss) SaoPalette.CancelRed else colors.accent)
        Spacer(Modifier.height(8.dp))

        // Monster
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, (if (monster.isBoss) SaoPalette.CancelRed else colors.accent).copy(alpha = 0.6f), CardShape)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(monster.name.uppercase(), style = SaoTypography.panelTitle, color = Color.White, modifier = Modifier.weight(1f))
                Text("LV ${monster.level}", style = SaoTypography.chip, color = SaoPalette.CancelRed)
            }
            Spacer(Modifier.height(10.dp))
            MonsterSilhouette(isBoss = monster.isBoss, shake = shake.value)
            Spacer(Modifier.height(10.dp))
            WorldBar("HP", battle.monsterHp / monster.maxHp.toFloat(), "${battle.monsterHp} / ${monster.maxHp}", SaoPalette.CancelRed)
        }

        Spacer(Modifier.height(12.dp))
        // Pemain
        WorldBar("HP", battle.playerHp / battle.playerMaxHp.toFloat(), "${battle.playerHp} / ${battle.playerMaxHp}", hpColorFor((battle.playerHp * 100f / battle.playerMaxHp).toInt()))
        Spacer(Modifier.height(6.dp))
        WorldBar("MP", battle.playerMp / battle.playerMaxMp.toFloat(), "${battle.playerMp} / ${battle.playerMaxMp}", colors.mpBar)

        Spacer(Modifier.height(12.dp))
        // Log
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(CardShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(10.dp),
        ) {
            battle.log.forEachIndexed { i, line ->
                Text(
                    "› $line",
                    style = SaoTypography.itemCaption,
                    color = Color.White.copy(alpha = 0.45f + 0.55f * (i + 1) / battle.log.size),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        if (battle.result == BattleResult.ONGOING) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Attack", Icons.Filled.Whatshot, colors.accent, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onAction(BattleAction.ATTACK)
                }
                ActionButton(
                    "$skillName ${skillCost}MP",
                    Icons.Filled.AutoAwesome,
                    if (battle.playerMp >= skillCost) Color(0xFFB388FF) else Color.Gray,
                    Modifier.weight(1f),
                ) {
                    onPlaySound(SaoSfx.CLICK)
                    onAction(BattleAction.SWORD_SKILL)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Potion x${battle.potions}", Icons.Filled.Favorite, if (battle.potions > 0) SaoPalette.HpGreen else Color.Gray, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onAction(BattleAction.POTION)
                }
                ActionButton("Flee", Icons.AutoMirrored.Filled.DirectionsRun, SaoPalette.HpYellow, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onAction(BattleAction.FLEE)
                }
            }
        } else {
            val (title, tint) = when (battle.result) {
                BattleResult.VICTORY -> "VICTORY" to SaoPalette.HpGreen
                BattleResult.DEFEAT -> "DEFEATED" to SaoPalette.CancelRed
                else -> "ESCAPED" to SaoPalette.HpYellow
            }
            Text(title, style = SaoTypography.hudClock, color = tint, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Kembali ke Kota", Icons.Filled.Flag, colors.accent, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onFinish(false)
                }
                if (battle.result != BattleResult.DEFEAT && !monster.isBoss) {
                    ActionButton("Hunt Lagi", Icons.Filled.Whatshot, SaoPalette.HpGreen, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        onFinish(true)
                    }
                }
            }
        }
    }
}

/** Siluet monster orisinal sederhana. */
@Composable
private fun MonsterSilhouette(isBoss: Boolean, shake: Float) {
    val body = if (isBoss) Color(0xFF8E2424) else Color(0xFF3E5566)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(if (isBoss) 120.dp else 90.dp),
    ) {
        val dx = shake * 14f * (if ((shake * 10).toInt() % 2 == 0) 1 else -1)
        val cx = size.width / 2f + dx
        val h = size.height
        drawOval(body, topLeft = Offset(cx - h * 0.7f, h * 0.25f), size = Size(h * 1.4f, h * 0.7f))
        drawCircle(body, radius = h * 0.28f, center = Offset(cx + h * 0.55f, h * 0.42f))
        drawCircle(Color(0xFFFF5252), radius = h * 0.05f, center = Offset(cx + h * 0.62f, h * 0.36f))
        if (isBoss) {
            drawLine(Color(0xFFFFD54F), Offset(cx - h * 0.2f, h * 0.2f), Offset(cx - h * 0.45f, h * 0.02f), strokeWidth = 6f)
            drawLine(Color(0xFFFFD54F), Offset(cx + h * 0.2f, h * 0.2f), Offset(cx + h * 0.45f, h * 0.02f), strokeWidth = 6f)
        }
        if (shake > 0f) drawCircle(Color.White, radius = h * 0.6f * shake, center = Offset(cx, h * 0.55f), alpha = 0.25f * shake)
    }
}

@Composable
private fun ActionButton(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(CardShape)
            .background(tint.copy(alpha = 0.18f))
            .border(1.dp, tint, CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun WorldBar(label: String, fraction: Float, text: String, color: Color) {
    Column {
        Row {
            Text(label, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
            Text(text, style = SaoTypography.itemCaption, color = Color.White)
        }
        Spacer(Modifier.height(2.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(9.dp),
        ) {
            val path = hudBarPath(size, slantRatio = 1.2f)
            drawPath(path, Color.Black.copy(alpha = 0.5f))
            drawRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
            drawPath(path, Color.White.copy(alpha = 0.5f), style = Stroke(1.dp.toPx()))
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(20.dp))
    }
}
