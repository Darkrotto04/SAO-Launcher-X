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
    IDENTITY("Identitas", Icons.Filled.Badge), FACE("Wajah", Icons.Filled.Face), HAIR("Rambut", Icons.Filled.ContentCut),
    OUTFIT("Pakaian", com.aincrad.launcher.ui.components.OutfitIcon), WEAPON("Senjata", Icons.Filled.Gavel),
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
 * Change Look / Buat Karakter, tata letak POTRET:
 *  - atas ±55%: panggung hutan (langit cerah, god rays, partikel cahaya, tunggul kayu) dengan avatar 3D;
 *    geser = putar 360°, cubit = zoom seluruh tubuh ↔ wajah, tombol preset pose & ekspresi;
 *  - bawah ±45%: panel kaca membulat dengan tab ikon dan grid pilihan bergambar.
 * Ras, class & gender hanya bisa dipilih saat membuat karakter baru.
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
    var tab by remember { mutableStateOf(if (isFirstTime) CreatorTab.IDENTITY else CreatorTab.FACE) }
    var yaw by remember { mutableFloatStateOf(0.35f) }
    var zoomTarget by remember { mutableFloatStateOf(1f) }
    var autoRotate by remember { mutableStateOf(false) }
    var pose by remember { mutableStateOf(StagePose.IDLE) }
    // Model 3D (dunia 3D) untuk identitas/senjata; chibi 2D untuk wajah/rambut/pakaian
    var show3d by remember { mutableStateOf(tab == CreatorTab.IDENTITY || tab == CreatorTab.WEAPON) }
    val zoom by animateFloatAsState(zoomTarget, tween(260), label = "zoom")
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
    fun focusFace() { zoomTarget = 2.5f }
    fun focusBody() { zoomTarget = 1f }

    Row(Modifier.fillMaxSize().background(Color(0xFF0B1424))) {
        // ================= Panggung (kiri 45%, landscape) =================
        Box(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        autoRotate = false
                        yaw += pan.x / size.width * 6f
                        zoomTarget = (zoomTarget * zoomChange).coerceIn(1f, 2.8f)
                    }
                },
        ) {
            ForestStage(Modifier.fillMaxSize())
            val chibi: @Composable () -> Unit = {
                SaoAvatarStage(
                    look,
                    Modifier.padding(bottom = 34.dp).fillMaxHeight(0.84f).aspectRatio(AVATAR_ASPECT, matchHeightConstraintsFirst = true),
                    accent = colors.accent,
                    yaw = yaw,
                    zoom = zoom,
                    pose = pose,
                )
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                if (show3d) {
                    Char3dModel(
                        look.charClass,
                        Modifier.padding(bottom = 40.dp, top = 56.dp).fillMaxHeight().fillMaxWidth(0.62f),
                        autoRotate = autoRotate,
                        glow = colors.accent,
                        own = when {
                            previewReady && look == initial -> "preview"
                            !isFirstTime && look == initial -> slotDir
                            else -> null
                        },
                        fallback = chibi,
                    )
                } else chibi()
            }
            // Judul & tutup
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0x66000000)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(if (isFirstTime) "BUAT KARAKTER" else "UBAH TAMPILAN", style = SaoTypography.chip, color = Color.White)
                    Text("${playerName.uppercase()} · ${look.race.label} · ${look.charClass.label}", style = SaoTypography.itemCaption, color = Color(0xFFFFE082), maxLines = 1)
                }
                if (!isFirstTime) {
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
                    "◈ PRATINJAU 3D",
                    style = SaoTypography.chip,
                    color = Color(0xFF0B1424),
                    modifier = Modifier.clip(ChipShape)
                        .background(Brush.horizontalGradient(listOf(colors.accent, Color(0xFFFFD54F))))
                        .clickable { onPlaySound(SaoSfx.MENU_OPEN); onPreview3D(look, name.trim()) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                if (show3d && look != initial) {
                    Text("Model 3D berubah setelah pratinjau", style = SaoTypography.itemCaption, color = Color.White,
                        modifier = Modifier.padding(top = 4.dp).clip(ChipShape).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            // Preset pose (kiri) & ekspresi (kanan)
            Column(Modifier.align(Alignment.CenterStart).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StagePose.entries.forEach { p -> StageChip(p.label, pose == p) { onPlaySound(SaoSfx.CLICK); pose = p } }
            }
            Column(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                Expression.entries.forEach { e -> StageChip(e.label, look.expression == e) { focusFace(); update { it.copy(expression = e) } } }
            }
            // Kontrol kamera bawah
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StageChip(if (show3d) "3D" else "CHIBI", show3d) { onPlaySound(SaoSfx.CLICK); show3d = !show3d }
                RoundIcon(Icons.AutoMirrored.Filled.RotateLeft) { autoRotate = false; yaw -= 0.5f }
                StageChip("Tubuh", zoomTarget < 1.5f) { onPlaySound(SaoSfx.CLICK); focusBody() }
                StageChip(if (autoRotate) "Berputar" else "360°", autoRotate) { autoRotate = !autoRotate }
                StageChip("Wajah", zoomTarget >= 1.5f) { onPlaySound(SaoSfx.CLICK); focusFace() }
                RoundIcon(Icons.AutoMirrored.Filled.RotateRight) { autoRotate = false; yaw += 0.5f }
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
                                onPlaySound(SaoSfx.CLICK); tab = t
                                if (t == CreatorTab.FACE || t == CreatorTab.HAIR) focusFace() else focusBody()
                                show3d = t == CreatorTab.IDENTITY || t == CreatorTab.WEAPON
                                pose = if (t == CreatorTab.WEAPON) StagePose.GUARD else StagePose.IDLE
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
                        PreviewGrid(Gender.entries, look.gender, { it.label }, { look.copy(gender = it) }, colors.accent, face = false, enabled = isFirstTime) { g -> update { it.copy(gender = g) } }
                        Section("Ras")
                        PreviewGrid(Race.entries, look.race, { it.label }, { look.copy(race = it) }, colors.accent, face = false, enabled = isFirstTime) { r -> update { it.copy(race = r) } }
                        Text(look.race.description + "  ·  " + look.race.passive, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        BonusLine("Bonus ras", look.race.bonus)
                        Section("Class")
                        PreviewGrid(CharClass.entries, look.charClass, { it.label }, { look.copy(charClass = it) }, colors.accent, face = false, enabled = isFirstTime) { c -> update { it.copy(charClass = c) } }
                        Text(look.charClass.description, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        BonusLine("Bonus class", look.charClass.bonus)
                        Text("Skill: ${look.charClass.skillName} — ${look.charClass.skillDescription}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f))
                    }
                    CreatorTab.FACE -> {
                        Section("Bentuk kepala")
                        PreviewGrid(FaceShape.entries, look.faceShape, { it.label }, { look.copy(faceShape = it) }, colors.accent, face = true) { v -> focusFace(); update { it.copy(faceShape = v) } }
                        Section("Bentuk mata")
                        PreviewGrid(EyeStyle.entries, look.eyeStyle, { it.label }, { look.copy(eyeStyle = it) }, colors.accent, face = true) { v -> focusFace(); update { it.copy(eyeStyle = v) } }
                        Section("Warna mata")
                        ColorRow(AvatarPalette.eyes, look.eyeColor) { i -> focusFace(); update { it.copy(eyeColor = i) } }
                        Section("Ekspresi")
                        PreviewGrid(Expression.entries, look.expression, { it.label }, { look.copy(expression = it) }, colors.accent, face = true) { v -> focusFace(); update { it.copy(expression = v) } }
                        Section("Warna kulit")
                        ColorRow(AvatarPalette.skin, look.skinTone) { i -> update { it.copy(skinTone = i) } }
                    }
                    CreatorTab.HAIR -> {
                        Section("Gaya rambut")
                        PreviewGrid(HairStyle.entries, look.hairStyle, { it.label }, { look.copy(hairStyle = it) }, colors.accent, face = true) { st -> focusFace(); update { it.copy(hairStyle = st) } }
                        Section("Warna rambut")
                        ColorRow(AvatarPalette.hair, look.hairColor) { i -> update { it.copy(hairColor = i) } }
                    }
                    CreatorTab.OUTFIT -> {
                        Section("Warna pakaian")
                        PreviewGrid(AvatarPalette.outfit.indices.toList(), look.outfitColor, { "Warna ${it + 1}" }, { look.copy(outfitColor = it) }, colors.accent, face = false) { i -> focusBody(); update { it.copy(outfitColor = i) } }
                        if (look.charClass == CharClass.MAGE) {
                            Section("Penutup kepala Mage")
                            PreviewGrid(listOf(false, true), look.mageHood, { if (it) "Jubah bertudung" else "Topi penyihir" }, { look.copy(mageHood = it) }, colors.accent, face = true) { v -> focusFace(); update { it.copy(mageHood = v) } }
                        }
                        Text("Bentuk pakaian mengikuti class. Equipment baru bisa dipasang dari Status.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp))
                    }
                    CreatorTab.WEAPON -> {
                        Section("Senjata class")
                        Row(
                            Modifier.fillMaxWidth().clip(CardShape).background(Color.White.copy(alpha = 0.07f)).border(1.dp, colors.accent.copy(alpha = 0.5f), CardShape).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SaoAvatar(look, Modifier.height(110.dp).aspectRatio(AVATAR_ASPECT), accent = colors.accent, animated = false, yaw = 0.6f)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(look.charClass.weaponName(), style = SaoTypography.chip, color = Color.White)
                                Text("${look.charClass.label} · Skill: ${look.charClass.skillName}", style = SaoTypography.itemCaption, color = colors.accent)
                                Text("Bentuk senjata mengikuti class. Senjata hasil drop/beli dipasang dari Status → Equipment.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.65f))
                            }
                        }
                        Section("Pose pratinjau")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(StagePose.GUARD, StagePose.ATTACK, StagePose.RUN).forEach { p -> StageChip(p.label, pose == p) { onPlaySound(SaoSfx.CLICK); pose = p } }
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

/** Grid pilihan bergambar: tiap kartu menampilkan pratinjau avatar (wajah atau seluruh tubuh). */
@Composable
private fun <T> PreviewGrid(
    items: List<T>, selected: T, label: (T) -> String, preview: (T) -> AvatarLook, accent: Color,
    face: Boolean, enabled: Boolean = true, onSelect: (T) -> Unit,
) {
    val cols = if (face) 4 else 3
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    val sel = item == selected
                    Column(
                        Modifier.weight(1f).clip(CardShape)
                            .background(if (sel) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                            .border(if (sel) 2.dp else 1.dp, if (sel) accent else Color.White.copy(alpha = 0.15f), CardShape)
                            .clickable(enabled = enabled || sel) { if (enabled) onSelect(item) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.fillMaxWidth().height(if (face) 64.dp else 96.dp).clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(listOf(Color(0x334FC3F7), Color(0x11000000)))), contentAlignment = Alignment.BottomCenter) {
                            SaoAvatar(
                                preview(item),
                                Modifier.fillMaxHeight(if (face) 1f else 0.98f).aspectRatio(AVATAR_ASPECT, matchHeightConstraintsFirst = true),
                                accent = accent, animated = false, yaw = 0.3f, zoom = if (face) 2.4f else 1f,
                            )
                        }
                        Text(label(item), style = SaoTypography.itemCaption, color = if (sel) accent else Color.White, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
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
