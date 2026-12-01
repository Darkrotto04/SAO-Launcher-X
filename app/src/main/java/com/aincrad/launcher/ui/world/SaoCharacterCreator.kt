package com.aincrad.launcher.ui.world

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.aincrad.launcher.domain.model.EyeStyle
import com.aincrad.launcher.domain.model.Expression
import com.aincrad.launcher.domain.model.FaceShape
import com.aincrad.launcher.ui.components.displayName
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
import com.aincrad.launcher.ui.i18n.Text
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

private enum class CreatorTab(val label: String) { IDENTITY("Identitas"), FACE("Wajah"), HAIR("Rambut"), OUTFIT("Pakaian") }

/**
 * Character Creation dengan pratinjau 3D: geser untuk memutar, pilih zoom
 * kepala / seluruh tubuh. Ras, class & gender hanya bisa dipilih saat membuat
 * karakter baru; setelah itu hanya tampilan yang bisa diubah.
 */
@Composable
fun SaoCharacterCreator(
    initial: AvatarLook,
    playerName: String,
    isFirstTime: Boolean,
    onConfirm: (AvatarLook, String) -> Unit,
    onCancel: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    var look by remember(initial) { mutableStateOf(initial) }
    var name by remember { mutableStateOf(playerName) }
    var tab by remember { mutableStateOf(if (isFirstTime) CreatorTab.IDENTITY else CreatorTab.FACE) }
    var yaw by remember { mutableFloatStateOf(0.35f) }
    var headZoom by remember { mutableStateOf(false) }
    var autoRotate by remember { mutableStateOf(false) }
    val zoom by animateFloatAsState(if (headZoom) 2.3f else 1f, tween(350), label = "zoom")
    LaunchedEffect(autoRotate) {
        while (autoRotate) {
            withFrameNanos { }
            yaw += 0.02f
        }
    }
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
        // Kiri: pratinjau 3D
        Column(Modifier.width(260.dp).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isFirstTime) "BUAT KARAKTER" else "UBAH TAMPILAN", style = SaoTypography.chip, color = Color.White)
                    Text(playerName.uppercase(), style = SaoTypography.itemCaption, color = colors.accent)
                }
                if (!isFirstTime) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            .clickable { onPlaySound(SaoSfx.CLICK); onCancel() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Close, contentDescription = "Batal", tint = Color.White, modifier = Modifier.size(18.dp)) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(BoxShape)
                    .background(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.35f), Color(0xFF0B1424))))
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), BoxShape)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            autoRotate = false
                            yaw += drag.x / size.width * 6f
                        }
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Lantai panggung
                Canvas(Modifier.fillMaxSize()) {
                    drawOval(Color.White.copy(alpha = 0.08f), topLeft = Offset(size.width * 0.15f, size.height * 0.86f), size = Size(size.width * 0.7f, size.height * 0.1f))
                    drawOval(colors.accent.copy(alpha = 0.4f), topLeft = Offset(size.width * 0.15f, size.height * 0.86f), size = Size(size.width * 0.7f, size.height * 0.1f), style = Stroke(2f))
                }
                SaoAvatar(
                    look,
                    Modifier.fillMaxHeight(0.95f).aspectRatio(AVATAR_ASPECT, matchHeightConstraintsFirst = true),
                    accent = colors.accent,
                    yaw = yaw,
                    zoom = zoom,
                )
                Row(
                    Modifier.align(Alignment.TopCenter).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ViewChip("Seluruh tubuh", !headZoom) { onPlaySound(SaoSfx.CLICK); headZoom = false }
                    ViewChip("Kepala", headZoom) { onPlaySound(SaoSfx.CLICK); headZoom = true }
                }
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIcon(Icons.AutoMirrored.Filled.RotateLeft) { autoRotate = false; yaw -= 0.5f }
                    ViewChip(if (autoRotate) "Berputar" else "Putar 360°", autoRotate) { autoRotate = !autoRotate }
                    RoundIcon(Icons.AutoMirrored.Filled.RotateRight) { autoRotate = false; yaw += 0.5f }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${look.race.label} · ${look.charClass.label} · Skill: ${look.charClass.skillName}",
                style = SaoTypography.itemCaption,
                color = colors.accent,
                maxLines = 1,
            )
            if (isFirstTime) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(BoxShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, colors.accent.copy(alpha = 0.5f), BoxShape)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("NAMA", style = SaoTypography.itemCaption, color = colors.accent)
                    Spacer(Modifier.width(10.dp))
                    androidx.compose.foundation.text.BasicTextField(
                        value = name,
                        onValueChange = { name = it.take(16) },
                        singleLine = true,
                        textStyle = SaoTypography.chip.copy(color = Color.White),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(BoxShape)
                    .background(colors.accent)
                    .clickable { onPlaySound(SaoSfx.ALERT); onConfirm(look, name.trim().ifBlank { playerName }) },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (isFirstTime) "BUAT KARAKTER" else "SIMPAN TAMPILAN", style = SaoTypography.chip, color = colors.textOnAccent, textAlign = TextAlign.Center)
            }
        }

        Spacer(Modifier.width(14.dp))

        // Kanan: tab pilihan
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CreatorTab.entries.forEach { t ->
                    val sel = t == tab
                    Text(
                        t.label.uppercase(),
                        style = SaoTypography.chip,
                        color = if (sel) colors.textOnAccent else Color.White,
                        modifier = Modifier
                            .clip(ChipShape)
                            .background(if (sel) colors.accent else Color.White.copy(alpha = 0.08f))
                            .clickable { onPlaySound(SaoSfx.CLICK); tab = t }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                when (tab) {
                    CreatorTab.IDENTITY -> {
                        if (!isFirstTime) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Gender, ras & class terkunci. Untuk memilih ulang, buat karakter baru di layar login (slot karakter).",
                                style = SaoTypography.itemCaption,
                                color = Color(0xFFFFD54F),
                            )
                        }
                        Section("Gender")
                        ChipRow(Gender.entries, look.gender, { it.label }, isFirstTime) { g -> update { it.copy(gender = g) } }
                        Section("Ras")
                        ChipRow(Race.entries, look.race, { it.label }, isFirstTime) { r -> update { it.copy(race = r) } }
                        Text(look.race.description + "  ·  " + look.race.passive, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        BonusLine("Bonus ras", look.race.bonus)
                        Section("Class")
                        ChipRow(CharClass.entries, look.charClass, { it.label }, isFirstTime) { c -> update { it.copy(charClass = c) } }
                        Text(look.charClass.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        BonusLine("Bonus class", look.charClass.bonus)
                        Text("Skill: ${look.charClass.skillName} — ${look.charClass.skillDescription}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f))
                    }
                    CreatorTab.FACE -> {
                        Section("Bentuk kepala")
                        ChipRow(FaceShape.entries, look.faceShape, { it.label }) { v -> headZoom = true; update { it.copy(faceShape = v) } }
                        Section("Bentuk mata")
                        ChipRow(EyeStyle.entries, look.eyeStyle, { it.label }) { v -> headZoom = true; update { it.copy(eyeStyle = v) } }
                        Section("Warna mata")
                        ColorRow(AvatarPalette.eyes, look.eyeColor) { i -> headZoom = true; update { it.copy(eyeColor = i) } }
                        Section("Ekspresi")
                        ChipRow(Expression.entries, look.expression, { it.label }) { v -> headZoom = true; update { it.copy(expression = v) } }
                        Section("Warna kulit")
                        ColorRow(AvatarPalette.skin, look.skinTone) { i -> update { it.copy(skinTone = i) } }
                    }
                    CreatorTab.HAIR -> {
                        Section("Gaya rambut")
                        ChipRow(HairStyle.entries, look.hairStyle, { it.label }) { st -> update { it.copy(hairStyle = st) } }
                        Section("Warna rambut")
                        ColorRow(AvatarPalette.hair, look.hairColor) { i -> update { it.copy(hairColor = i) } }
                    }
                    CreatorTab.OUTFIT -> {
                        Section("Warna pakaian")
                        ColorRow(AvatarPalette.outfit, look.outfitColor) { i -> headZoom = false; update { it.copy(outfitColor = i) } }
                        Text("Bentuk pakaian mengikuti class. Equipment baru bisa dipasang dari Status.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ViewChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Text(
        label,
        style = SaoTypography.itemCaption,
        color = if (selected) colors.textOnAccent else Color.White,
        modifier = Modifier
            .clip(ChipShape)
            .background(if (selected) colors.accent else Color(0x99000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(0x99000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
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
    val text = bonus.entries.joinToString(" · ") { (stat, v) -> "${stat.displayName()} ${if (v > 0) "+" else ""}$v" }
    Text("$label: $text", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.85f))
}

@Composable
private fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, enabled: Boolean = true, onSelect: (T) -> Unit) {
    val colors = SaoTheme.colors
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(items) { item ->
            val isSel = item == selected
            val bg by animateColorAsState(if (isSel) colors.accent else Color.White.copy(alpha = 0.08f), tween(160), label = "chipBg")
            Box(
                modifier = Modifier
                    .clip(ChipShape)
                    .background(bg)
                    .border(1.dp, colors.accent.copy(alpha = if (isSel) 0f else if (enabled) 0.5f else 0.15f), ChipShape)
                    .clickable(enabled = enabled) { onSelect(item) }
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
