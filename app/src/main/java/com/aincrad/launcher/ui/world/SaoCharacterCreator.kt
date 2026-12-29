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
import androidx.compose.foundation.layout.offset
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
import com.aincrad.launcher.ui.components.SaoAvatarStage
import com.aincrad.launcher.ui.components.StagePose
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.ui.graphics.Path
import kotlin.math.cos
import kotlin.math.sin
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private val ChipShape = RoundedCornerShape(50)
private val BoxShape = RoundedCornerShape(6.dp)
private val SideGlassShape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
private val CardShape = RoundedCornerShape(14.dp)

private enum class CreatorTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    IDENTITY("Identitas", Icons.Filled.Badge), LOOK("Tampilan 3D", Icons.Filled.Face), WEAPON("Senjata", Icons.Filled.Gavel),
}

/** Nama senjata bawaan class (bentuk senjata mengikuti class). */
private fun CharClass.weaponName(): String = when (this) {
    CharClass.SWORDSMAN -> "Pedang Panjang"
    CharClass.KNIGHT -> "Pedang & Perisai"
    CharClass.ASSASSIN -> "Belati Kembar"
    CharClass.MAGE -> "Tongkat Sihir"
    CharClass.ARCHER -> "Busur Panjang"
    CharClass.CLERIC -> "Gada Suci"
}

/**
 * Buat Karakter (landscape): model 3D di kiri, identitas dan senjata di kanan.
 * Wajah, rambut, dan pakaian diedit pada model 3D itu sendiri ([onPreview3D], godot/scripts/creator.gd);
 * karakter yang sudah ada langsung memakai editor 3D itu tanpa layar ini.
 */
@Composable
fun SaoCharacterCreator(
    initial: AvatarLook,
    playerName: String,
    isFirstTime: Boolean,
    onConfirm: (AvatarLook, String) -> Unit,
    onCancel: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onPreview3D: (AvatarLook, String) -> Unit = { _, _ -> },
    slotDir: String? = null,
    previewReady: Boolean = false,
) {
    val colors = SaoTheme.colors
    var look by remember(initial) { mutableStateOf(initial) }
    var name by remember { mutableStateOf(playerName) }
    var tab by remember { mutableStateOf(CreatorTab.IDENTITY) }
    var autoRotate by remember { mutableStateOf(false) }
    fun update(transform: (AvatarLook) -> AvatarLook) {
        onPlaySound(SaoSfx.CLICK)
        look = transform(look)
    }
    fun open3d() { onPlaySound(SaoSfx.MENU_OPEN); onPreview3D(look, name.trim()) }

    Row(Modifier.fillMaxSize().background(Color(0xFF0B1424))) {
        // ================= Panggung (kiri 45%, landscape) =================
        Box(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
        ) {
            ForestStage(Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                Char3dModel(
                    look.charClass,
                    Modifier.padding(bottom = 40.dp, top = 56.dp).fillMaxHeight().fillMaxWidth(0.9f),
                    autoRotate = autoRotate,
                    glow = colors.accent,
                    own = when {
                        previewReady && look == initial -> "preview"
                        !isFirstTime && look == initial -> slotDir
                        else -> null
                    },
                    fallback = {
                        SaoAvatar(look, Modifier.padding(bottom = 34.dp).fillMaxHeight(0.84f).aspectRatio(AVATAR_ASPECT, matchHeightConstraintsFirst = true), accent = colors.accent)
                    },
                )
            }
            // Judul & tutup
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0x66000000)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(if (isFirstTime) "BUAT KARAKTER" else "UBAH TAMPILAN", style = SaoTypography.chip, color = Color.White)
                    Text("${playerName.uppercase()} · ${look.race.label} · ${look.charClass.label}", style = SaoTypography.itemCaption, color = Color(0xFFFFE082), maxLines = 1)
                }
                run {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0x66000000))
                            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                            .clickable { onPlaySound(SaoSfx.CLICK); onCancel() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Close, contentDescription = "Batal", tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
            }
            // Pratinjau 3D: buka model 3D dengan tampilan yang sedang diedit
            Column(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 64.dp, end = 10.dp), horizontalAlignment = Alignment.End) {
                Text(
                    "◈ EDIT DI 3D",
                    style = SaoTypography.chip,
                    color = Color(0xFF0B1424),
                    modifier = Modifier.clip(ChipShape)
                        .background(Brush.horizontalGradient(listOf(colors.accent, Color(0xFFFFD54F))))
                        .clickable { open3d() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                if (look != initial) {
                    Text("Model 3D berubah setelah EDIT DI 3D", style = SaoTypography.itemCaption, color = Color.White,
                        modifier = Modifier.padding(top = 4.dp).clip(ChipShape).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)) {
                StageChip(if (autoRotate) "Berputar" else "360°", autoRotate) { autoRotate = !autoRotate }
            }
        }
        // ================= Panel kaca (kanan 55%) =================
        Column(
            Modifier
                .weight(0.55f)
                .fillMaxHeight()
                .clip(SideGlassShape)
                .background(Brush.verticalGradient(listOf(Color(0xD91B2A44), Color(0xF20B1424))))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.05f))), SideGlassShape)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            // Tab ikon
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CreatorTab.entries.forEach { t ->
                    val sel = t == tab
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (sel) colors.accent.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable {
                                if (t == CreatorTab.LOOK) open3d() else { onPlaySound(SaoSfx.CLICK); tab = t }
                            }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(t.icon, contentDescription = t.label, tint = if (sel) colors.accent else Color.White.copy(alpha = 0.75f), modifier = Modifier.size(22.dp))
                        Text(t.label, style = SaoTypography.itemCaption, color = if (sel) colors.accent else Color.White.copy(alpha = 0.75f), maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                when (tab) {
                    CreatorTab.IDENTITY -> {
                        if (isFirstTime) {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 4.dp).height(42.dp).clip(CardShape)
                                    .background(Color.White.copy(alpha = 0.08f)).border(1.dp, colors.accent.copy(alpha = 0.5f), CardShape)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("NAMA", style = SaoTypography.itemCaption, color = colors.accent)
                                Spacer(Modifier.width(10.dp))
                                androidx.compose.foundation.text.BasicTextField(
                                    value = name, onValueChange = { name = it.take(16) }, singleLine = true,
                                    textStyle = SaoTypography.chip.copy(color = Color.White),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent), modifier = Modifier.weight(1f),
                                )
                            }
                        } else Text(
                            "Gender, ras & class terkunci. Untuk memilih ulang, buat karakter baru di layar login (slot karakter).",
                            style = SaoTypography.itemCaption, color = Color(0xFFFFD54F), modifier = Modifier.padding(top = 4.dp),
                        )
                        Section("Gender")
                        ChipRow(Gender.entries, look.gender, { it.label }, enabled = isFirstTime) { g -> update { it.copy(gender = g) } }
                        Section("Ras")
                        ChipRow(Race.entries, look.race, { it.label }, enabled = isFirstTime) { r -> update { it.copy(race = r) } }
                        Text(look.race.description + "  ·  " + look.race.passive, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        BonusLine("Bonus ras", look.race.bonus)
                        Section("Class")
                        ClassGrid(look.charClass, colors.accent, enabled = isFirstTime) { c -> update { it.copy(charClass = c) } }
                        Text(look.charClass.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        BonusLine("Bonus class", look.charClass.bonus)
                        Text("Skill: ${look.charClass.skillName} — ${look.charClass.skillDescription}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f))
                    }
                    CreatorTab.LOOK -> Unit
                    CreatorTab.WEAPON -> {
                        Section("Senjata class")
                        Row(
                            Modifier.fillMaxWidth().clip(CardShape).background(Color.White.copy(alpha = 0.07f)).border(1.dp, colors.accent.copy(alpha = 0.5f), CardShape).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Char3dModel(look.charClass, Modifier.height(130.dp).width(110.dp), startAngle = 2, glow = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(look.charClass.weaponName(), style = SaoTypography.chip, color = Color.White)
                                Text("${look.charClass.label} · Skill: ${look.charClass.skillName}", style = SaoTypography.itemCaption, color = colors.accent)
                                Text("Bentuk senjata mengikuti class. Senjata hasil drop/beli dipasang dari Status → Equipment.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.65f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(colors.accent, Color(0xFFFFD54F))))
                    .clickable { onPlaySound(SaoSfx.ALERT); onConfirm(look, name.trim().ifBlank { playerName }) },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (isFirstTime) "BUAT KARAKTER" else "SIMPAN TAMPILAN", style = SaoTypography.chip, color = Color(0xFF0B1424), textAlign = TextAlign.Center)
            }
        }
    }
}

/** Latar panggung: langit cerah, kanopi pohon, god rays, danau & kastil jauh, rumput, tunggul kayu, partikel cahaya. */
@Composable
private fun ForestStage(modifier: Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) t += ((n - last) / 1e9f).coerceAtMost(0.1f); last = n }
    }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF7EC8F0), Color(0xFFBFE6F5), Color(0xFFF7F0D2)), endY = h * 0.72f))
        // Awan lembut
        listOf(0.18f to 0.16f, 0.62f to 0.1f, 0.85f to 0.24f).forEachIndexed { i, (fx, fy) ->
            val cx = (w * fx + t * 6f * (i + 1)) % (w + 200f) - 100f
            for (k in 0..3) drawCircle(Color.White.copy(alpha = 0.85f), radius = h * (0.05f + k % 2 * 0.02f), center = Offset(cx + k * h * 0.05f, h * fy + (k % 2) * h * 0.012f))
        }
        // Kastil jauh & bukit
        drawRect(Color(0xFFE8D8B0), topLeft = Offset(w * 0.04f, h * 0.48f), size = Size(w * 0.12f, h * 0.14f))
        drawRect(Color(0xFFDCC79A), topLeft = Offset(w * 0.08f, h * 0.42f), size = Size(w * 0.05f, h * 0.08f))
        drawOval(Color(0xFF8CC7A0), topLeft = Offset(-w * 0.2f, h * 0.55f), size = Size(w * 0.9f, h * 0.25f))
        drawOval(Color(0xFF9AD3A8), topLeft = Offset(w * 0.45f, h * 0.56f), size = Size(w * 0.8f, h * 0.22f))
        // Danau berkilau
        drawOval(Brush.verticalGradient(listOf(Color(0xFF5EC4E8), Color(0xFF3AA6D0)), startY = h * 0.64f, endY = h * 0.74f), topLeft = Offset(w * 0.3f, h * 0.64f), size = Size(w * 0.85f, h * 0.1f))
        for (i in 0 until 8) {
            val sx = w * 0.4f + ((i * 97 + t * 30f) % (w * 0.6f))
            drawLine(Color.White.copy(alpha = 0.6f), Offset(sx, h * 0.68f + (i % 3) * 6f), Offset(sx + 18f, h * 0.68f + (i % 3) * 6f), strokeWidth = 2f)
        }
        // Rumput
        drawRect(Brush.verticalGradient(listOf(Color(0xFF9BD67A), Color(0xFF5FA24B)), startY = h * 0.7f, endY = h), topLeft = Offset(0f, h * 0.7f), size = Size(w, h * 0.3f))
        // God rays dari kiri atas
        for (i in 0 until 5) {
            val a = 0.25f + i * 0.09f + sin(t * 0.4f + i) * 0.01f
            val x0 = w * (0.05f + i * 0.06f)
            val ray = Path().apply { moveTo(x0, 0f); lineTo(x0 + w * 0.08f, 0f); lineTo(x0 + w * a * 1.6f + w * 0.12f, h * 0.9f); lineTo(x0 + w * a * 1.6f - w * 0.02f, h * 0.9f); close() }
            drawPath(ray, Brush.verticalGradient(listOf(Color(0x66FFF8E1), Color(0x00FFF8E1))))
        }
        // Kanopi pohon di atas
        listOf(0.95f to 0.0f, 0.75f to -0.04f, 0.05f to -0.06f).forEach { (fx, fy) ->
            for (k in 0..4) drawCircle(Color(0xFF3E8E4A).copy(alpha = 0.92f), radius = h * 0.12f, center = Offset(w * fx + (k - 2) * h * 0.09f, h * fy + (k % 2) * h * 0.06f))
            for (k in 0..3) drawCircle(Color(0xFF5DB05F).copy(alpha = 0.8f), radius = h * 0.07f, center = Offset(w * fx + (k - 1.5f) * h * 0.08f, h * fy + h * 0.1f))
        }
        // Tunggul kayu (panggung)
        val cx = w / 2f; val top = h * 0.84f; val rw = w * 0.3f; val rh = h * 0.06f
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF8A5A2B), Color(0xFFC08A4E), Color(0xFF7A4E24)), startX = cx - rw, endX = cx + rw), topLeft = Offset(cx - rw, top), size = Size(rw * 2f, h * 0.12f))
        drawOval(Color(0x33000000), topLeft = Offset(cx - rw * 1.15f, top + h * 0.1f), size = Size(rw * 2.3f, rh * 1.2f))
        drawOval(Brush.radialGradient(listOf(Color(0xFFFFE9A8), Color(0xFFE8C46E), Color(0xFFC99A48)), center = Offset(cx, top), radius = rw), topLeft = Offset(cx - rw, top - rh), size = Size(rw * 2f, rh * 2f))
        for (k in 1..3) drawOval(Color(0x55A0702E), topLeft = Offset(cx - rw * k / 4f, top - rh * k / 4f), size = Size(rw * k / 2f, rh * k / 2f), style = Stroke(2f))
        drawOval(Color(0xFF7A4E24), topLeft = Offset(cx - rw, top - rh), size = Size(rw * 2f, rh * 2f), style = Stroke(3f))
        // Jamur kecil
        drawCircle(Color(0xFFE57373), radius = h * 0.018f, center = Offset(cx - rw * 1.1f, h * 0.9f))
        drawRect(Color(0xFFFFF3E0), topLeft = Offset(cx - rw * 1.1f - 3f, h * 0.9f), size = Size(6f, h * 0.02f))
        // Partikel cahaya melayang
        for (i in 0 until 22) {
            val px = (w * ((i * 0.137f) % 1f) + sin(t * 0.6f + i) * 20f)
            val py = h * (1f - ((t * 0.05f + i * 0.071f) % 1f))
            val a = 0.4f + 0.4f * sin(t * 2f + i)
            drawCircle(Color(0xFFFFF59D).copy(alpha = a.coerceIn(0f, 1f)), radius = 2.5f + (i % 3), center = Offset(px, py))
        }
    }
}

/** Chip transparan di atas panggung. */
@Composable
private fun StageChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, style = SaoTypography.itemCaption,
        color = if (selected) Color(0xFF0B1424) else Color.White,
        modifier = Modifier.clip(ChipShape)
            .background(if (selected) Color(0xFFFFD54F) else Color(0x80000000))
            .border(1.dp, Color.White.copy(alpha = if (selected) 0f else 0.4f), ChipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Pilihan class dengan potret model 3D-nya. */
@Composable
private fun ClassGrid(selected: CharClass, accent: Color, enabled: Boolean, onSelect: (CharClass) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CharClass.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    val sel = c == selected
                    val img = remember(c) { Char3dFrames.frame(ctx, c, 1) }
                    Column(
                        Modifier.weight(1f).clip(CardShape)
                            .background(if (sel) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                            .border(if (sel) 2.dp else 1.dp, if (sel) accent else Color.White.copy(alpha = 0.15f), CardShape)
                            .clickable(enabled = enabled) { onSelect(c) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (img != null) androidx.compose.foundation.Image(img, contentDescription = c.label, modifier = Modifier.height(110.dp))
                        Text(c.label, style = SaoTypography.itemCaption, color = if (sel) accent else Color.White, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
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
