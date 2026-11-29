package com.aincrad.launcher.ui.world

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.ui.components.AVATAR_ASPECT
import com.aincrad.launcher.ui.components.SaoAvatar
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private val ChipShape = RoundedCornerShape(50)
private val BoxShape = RoundedCornerShape(6.dp)

/**
 * Character Creation: pilih gender, ras, class, warna rambut/kulit/baju.
 * Dipakai saat login SAO World pertama kali, atau dari Character Status.
 */
@Composable
fun SaoCharacterCreator(
    initial: AvatarLook,
    playerName: String,
    isFirstTime: Boolean,
    onConfirm: (AvatarLook) -> Unit,
    onCancel: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    var look by remember(initial) { mutableStateOf(initial) }
    fun update(transform: (AvatarLook) -> AvatarLook) {
        onPlaySound(SaoSfx.CLICK)
        look = transform(look)
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(12.dp),
    ) {
        // Kiri: pratinjau + info + tombol
        Column(
            modifier = Modifier
                .width(250.dp)
                .fillMaxHeight(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isFirstTime) "CHARACTER CREATION" else "UBAH KARAKTER", style = SaoTypography.chip, color = Color.White)
                    Text(playerName.uppercase(), style = SaoTypography.itemCaption, color = colors.accent)
                }
                if (!isFirstTime) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                onCancel()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Batal", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(110.dp)
                        .clip(BoxShape)
                        .background(Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.25f), Color.Transparent)))
                        .border(1.dp, colors.accent.copy(alpha = 0.5f), BoxShape),
                    contentAlignment = Alignment.Center,
                ) {
                    SaoAvatar(look, Modifier.fillMaxHeight(0.96f).aspectRatio(AVATAR_ASPECT, matchHeightConstraintsFirst = true), accent = colors.accent)
                }
                Spacer(Modifier.width(8.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text("${look.race.label} · ${look.charClass.label}".uppercase(), style = SaoTypography.chip, color = colors.accent)
                    Spacer(Modifier.height(4.dp))
                    BonusLine("Ras", look.race.bonus)
                    Text(look.race.passive, style = SaoTypography.itemCaption, color = SaoPalette.HpGreen)
                    Spacer(Modifier.height(4.dp))
                    BonusLine("Class", look.charClass.bonus)
                    Spacer(Modifier.height(4.dp))
                    Text("SKILL: ${look.charClass.skillName}", style = SaoTypography.itemCaption, color = Color.White)
                    Text(look.charClass.skillDescription, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(BoxShape)
                    .background(colors.accent)
                    .clickable {
                        onPlaySound(SaoSfx.ALERT)
                        onConfirm(look)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (isFirstTime) "CREATE CHARACTER" else "SIMPAN",
                    style = SaoTypography.chip,
                    color = colors.textOnAccent,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        // Kanan: pilihan
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
        ) {
            Section("Gender")
            ChipRow(Gender.entries, look.gender, { it.label }) { g -> update { it.copy(gender = g) } }

            Section("Ras")
            ChipRow(Race.entries, look.race, { it.label }) { r -> update { it.copy(race = r) } }
            Text(look.race.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))

            Section("Class")
            ChipRow(CharClass.entries, look.charClass, { it.label }) { c -> update { it.copy(charClass = c) } }
            Text(look.charClass.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))

            Section("Gaya Rambut")
            ChipRow(HairStyle.entries, look.hairStyle, { it.label }) { st -> update { it.copy(hairStyle = st) } }

            Section("Warna Rambut")
            ColorRow(AvatarPalette.hair, look.hairColor) { i -> update { it.copy(hairColor = i) } }

            Section("Warna Kulit")
            ColorRow(AvatarPalette.skin, look.skinTone) { i -> update { it.copy(skinTone = i) } }

            Section("Warna Pakaian")
            ColorRow(AvatarPalette.outfit, look.outfitColor) { i -> update { it.copy(outfitColor = i) } }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Section(title: String) {
    val colors = SaoTheme.colors
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 12.dp)
                .background(colors.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(title.uppercase(), style = SaoTypography.sectionLabel, color = Color.White.copy(alpha = 0.7f))
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun BonusLine(label: String, bonus: Map<StatType, Int>) {
    val text = bonus.entries.joinToString("  ") { (stat, v) -> "${stat.short} ${if (v > 0) "+" else ""}$v" }
    Text("$label: $text", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.85f))
}

@Composable
private fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val colors = SaoTheme.colors
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(items) { item ->
            val isSel = item == selected
            val bg by animateColorAsState(if (isSel) colors.accent else Color.White.copy(alpha = 0.08f), tween(160), label = "chipBg")
            Box(
                modifier = Modifier
                    .clip(ChipShape)
                    .background(bg)
                    .border(1.dp, colors.accent.copy(alpha = if (isSel) 0f else 0.5f), ChipShape)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(label(item).uppercase(), style = SaoTypography.chip, color = if (isSel) colors.textOnAccent else Color.White)
            }
        }
    }
}

@Composable
private fun ColorRow(palette: List<Long>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = SaoTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        palette.forEachIndexed { i, argb ->
            val isSel = i == selected
            Box(
                modifier = Modifier
                    .size(if (isSel) 34.dp else 30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(if (isSel) 3.dp else 1.dp, if (isSel) colors.accent else Color.White.copy(alpha = 0.5f), CircleShape)
                    .clickable { onSelect(i) },
            )
        }
    }
}
