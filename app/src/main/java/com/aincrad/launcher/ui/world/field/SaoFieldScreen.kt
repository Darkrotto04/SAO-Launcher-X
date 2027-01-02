package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import com.aincrad.launcher.domain.model.Element
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlin.math.hypot
import kotlin.math.roundToInt

private val Panel = Color(0xB3101820)
private val PanelShape = RoundedCornerShape(8.dp)

/**
 * Field real-time "Verdant Plains" (Floor 1):
 * joystick kiri, tombol serang + skill + AUTO kanan bawah, minimap, quest tracker,
 * bar HP/MP/EXP, slot potion, gather herbal & bijih.
 */
@Composable
fun SaoFieldScreen(
    engine: FieldEngine,
    character: CharacterState,
    playerName: String,
    notice: String?,
    noticeId: Int,
    onOpenMap: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenPage: (Int) -> Unit = {},
    onPlaySound: (SaoSfx) -> Unit,
    onToggleMount: () -> Unit = {},
    onQuestGo: (com.aincrad.launcher.domain.model.QuestDef) -> Unit = {},
    onQuestReport: (com.aincrad.launcher.domain.model.QuestDef) -> Unit = {},
    onQuestAbandon: (com.aincrad.launcher.domain.model.QuestDef) -> Unit = {},
    areaLabel: String = "VERDANT PLAINS · F1",
    onArenaAgain: () -> Unit = {},
    onArenaExit: () -> Unit = {},
    quests: com.aincrad.launcher.ui.world.QuestActions = com.aincrad.launcher.ui.world.QuestActions(),
) {
    var campOpen by remember { mutableStateOf(false) }
    val colors = SaoTheme.colors
    val density = LocalDensity.current

    val camera = remember { FieldCamera() }
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    var frame by remember { mutableLongStateOf(0L) }
    var hudTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(engine) {
        var last = withFrameNanos { it }
        var hudAcc = 0f
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                engine.update(dt)
                frame = now
                hudAcc += dt
                if (hudAcc > 0.1f) {
                    hudAcc = 0f
                    hudTick++
                }
            }
        }
    }

    // Joystick tetap di kiri bawah (seragam dengan kota & rumah); sentuh di mana saja di sisi kiri untuk menggerakkan
    var joyActive by remember { mutableStateOf(false) }
    var joyKnob by remember { mutableStateOf(Offset.Zero) }
    val joyRadius = with(density) { 62.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Skala: pemain (120 unit) ≈ 78dp tinggi di layar
        camera.scale = with(density) { 78.dp.toPx() } / 120f

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // Cubit dua jari untuk zoom kamera
                    detectTransformGestures { _, _, zoom, _ ->
                        camera.zoom = (camera.zoom * zoom).coerceIn(FieldCamera.MIN_ZOOM, FieldCamera.MAX_ZOOM)
                        engine.chunkRadius = if (camera.zoom < 0.55f) 4 else 2
                    }
                },
        ) {
            frame // baca agar redraw tiap frame
            renderField(engine, camera, character.displayLook, colors.accent, playerName, textMeasurer)
        }

        // Area joystick (setengah kiri layar)
        Box(
            Modifier
                .fillMaxHeight()
                .width(maxWidth * 0.55f)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { _ ->
                            joyActive = true
                            joyKnob = Offset.Zero
                        },
                        onDrag = { change, drag ->
                            change.consume()
                            var k = joyKnob + drag
                            val len = hypot(k.x, k.y)
                            if (len > joyRadius) k = k * (joyRadius / len)
                            joyKnob = k
                            engine.joyX = k.x / joyRadius
                            engine.joyY = k.y / joyRadius
                        },
                        onDragEnd = {
                            joyActive = false
                            joyKnob = Offset.Zero
                            engine.joyX = 0f
                            engine.joyY = 0f
                        },
                        onDragCancel = {
                            joyActive = false
                            joyKnob = Offset.Zero
                            engine.joyX = 0f
                            engine.joyY = 0f
                        },
                    )
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(with(density) { 24.dp.toPx() } + joyRadius, size.height - with(density) { 30.dp.toPx() } - joyRadius)
                drawCircle(Color.Black.copy(alpha = 0.22f), radius = joyRadius, center = c)
                drawCircle(Color.White.copy(alpha = if (joyActive) 0.7f else 0.4f), radius = joyRadius, center = c, style = Stroke(width = 3f))
                drawCircle(Color.White.copy(alpha = if (joyActive) 0.8f else 0.5f), radius = joyRadius * 0.42f, center = c + joyKnob)
            }
        }

        // ---------------- HUD ----------------
        hudTick.let { _ ->
            // Kiri atas: area + minimap
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(10.dp),
            ) {
                // Status pemain (kiri atas)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .clip(PanelShape)
                        .background(Panel)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        com.aincrad.launcher.ui.world.OwnHead(38.dp, look = character.look) { SaoAvatarPortrait(character.displayLook, 38.dp, accent = colors.accent) }
                        Text(
                            "${character.level}",
                            style = SaoTypography.chip,
                            color = Color.White,
                            modifier = Modifier
                                .offset(y = 6.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .padding(horizontal = 5.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Bar(engine.hp / engine.maxHp.toFloat(), SaoPalette.HpGreen, "${engine.hp} / ${engine.maxHp}", 130.dp)
                        Spacer(Modifier.height(3.dp))
                        Bar(engine.mp / engine.maxMp.toFloat(), Color(0xFF42A5F5), "${engine.mp} / ${engine.maxMp}", 130.dp)
                        Spacer(Modifier.height(3.dp))
                        Bar(character.expFraction, Color(0xFFFFD54F), "EXP ${(character.expFraction * 100).roundToInt()}%", 130.dp, thin = true)
                    }
                }
                // Status party NPC: HP langsung, perlengkapan, sisa kontrak sewa
                val party = engine.allies.filter { it.isCompanion }
                if (party.isNotEmpty()) Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    party.forEach { a ->
                        val id = a.companionId ?: return@forEach
                        val g = character.gearOf(id)
                        val owned = id in character.ownedCompanions
                        Row(
                            Modifier.width(176.dp).clip(RoundedCornerShape(6.dp)).background(Panel).padding(horizontal = 5.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            a.look?.let { SaoAvatarPortrait(it, 24.dp, accent = if (a.alive) Color(0xFF66BB6A) else Color.Gray) }
                            Spacer(Modifier.width(5.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    a.name + "  ⚔${g[0]} 🛡${g[1]} ✦${g[2]}" + if (owned) "" else "  ⏳" + com.aincrad.launcher.ui.world.contractLeft(character.companionUntil[id] ?: 0L),
                                    style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.White, maxLines = 1,
                                )
                                if (a.alive) Bar(a.hp / a.maxHp.toFloat(), SaoPalette.HpGreen, "${a.hp}", 130.dp, thin = true)
                                else Text("Tumbang · bangkit ${kotlin.math.ceil(a.reviveT).toInt()} dtk", style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color(0xFFFF8A80))
                            }
                        }
                    }
                }
                Text(
                    engine.region.name.uppercase() + " · " + engine.zone.name + " · " + engine.zone.levels,
                    style = SaoTypography.itemCaption,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(Panel)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Minimap(engine, Modifier.size(124.dp), frame, character)
                // Buff berbatas waktu
                if (engine.buffs.isNotEmpty()) Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    engine.buffs.toList().forEach { b ->
                        Row(
                            Modifier.width(150.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xB3000000)).border(1.dp, b.color.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(b.color))
                            Spacer(Modifier.width(5.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b.name + (if (b.atk > 0f) " ATK+${(b.atk * 100).toInt()}%" else "") + (if (b.def > 0f) " DEF+${(b.def * 100).toInt()}%" else "") + (if (b.speed > 0f) " SPD+${(b.speed * 100).toInt()}%" else ""),
                                    style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color.White, maxLines = 1)
                                Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.2f))) {
                                    Box(Modifier.fillMaxWidth((b.left / b.total).coerceIn(0f, 1f)).height(2.dp).background(b.color))
                                }
                            }
                            Text("%.0fs".format(kotlin.math.ceil(b.left)), style = SaoTypography.chip.copy(fontSize = 10.sp), color = b.color, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                com.aincrad.launcher.ui.world.QuestTracker(
                    character,
                    onGo = { onPlaySound(SaoSfx.CLICK); onQuestGo(it) },
                    onReport = { onPlaySound(SaoSfx.CLICK); onQuestReport(it) },
                    onAbandon = { onPlaySound(SaoSfx.CLICK); onQuestAbandon(it) },
                )
                if (engine.navigating) {
                    Text(
                        "BERJALAN OTOMATIS… (gerakkan joystick untuk berhenti)",
                        style = SaoTypography.itemCaption.copy(fontSize = 9.sp),
                        color = Color(0xFFFFD54F),
                        modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(4.dp)).background(Panel).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // Tengah atas: target
            engine.target?.let { t ->
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp)
                        .widthIn(max = 220.dp)
                        .clip(PanelShape)
                        .background(Panel)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        "Lv.${t.def.level} ${t.def.name}" + if (t.isFinal) "  [BOSS LANTAI · FASE ${t.phase}/${t.maxPhase}]" else if (t.def.isBoss) "  [BOSS]" else "",
                        style = SaoTypography.chip,
                        color = if (t.def.isBoss) Color(0xFFFF8A80) else Color.White,
                    )
                    if (t.isFinal) {
                        // Bar HP berlapis ala SAO: tiap bar = satu fase (Asterion 3, Nerius 4)
                        val f = t.hp / t.def.maxHp.toFloat()
                        val n = t.maxPhase
                        val cols = if (n == 4) listOf(Color(0xFFD500F9), Color(0xFFFF1744), Color(0xFFFFB300), Color(0xFF76FF03)) else listOf(Color(0xFFFF1744), Color(0xFFFF6D00), Color(0xFFFFB300))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (i in 0 until n) {
                                val seg = ((f - (n - 1 - i) / n.toFloat()) * n).coerceIn(0f, 1f)
                                Bar(seg, cols[i], "", if (n == 4) 40.dp else 52.dp)
                            }
                        }
                        Text("${t.hp} / ${t.def.maxHp}", style = SaoTypography.itemCaption, color = Color.White)
                    } else Bar(t.hp / t.def.maxHp.toFloat(), Color(0xFFE53935), "${t.hp} / ${t.def.maxHp}", 160.dp)
                }
            }

            // Kanan atas: quest + tombol
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallButton(Icons.Filled.Person, "Status") {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenStatus()
                    }
                    SmallButton(Icons.Filled.Backpack, "Tas") {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenPage(1)
                    }
                    SmallButton(Icons.Filled.AutoAwesome, "Skill") {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenPage(4)
                    }
                    SmallButton(Icons.Filled.Pets, "Pet") {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenPage(2)
                    }
                    SmallButton(Icons.Filled.Speed, "Mount") {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenPage(3)
                    }
                    if (engine.arena != null) {
                        SmallButton(Icons.AutoMirrored.Filled.ExitToApp, "Keluar") {
                            onPlaySound(SaoSfx.CLICK)
                            onArenaExit()
                        }
                    } else {
                        SmallButton(Icons.Filled.Map, "Map") {
                            onPlaySound(SaoSfx.CLICK)
                            onOpenMap()
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // Kamera: zoom & tunggangan
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (character.ownedMounts.isNotEmpty()) {
                        SmallButton(Icons.Filled.Pets, if (character.mount != null) "Turun" else "Naik") {
                            onPlaySound(SaoSfx.CLICK)
                            onToggleMount()
                        }
                    }
                    SmallButton(Icons.Filled.ZoomOut, "Jauh") {
                        onPlaySound(SaoSfx.CLICK)
                        camera.zoom = FieldCamera.zoomOut(camera.zoom); engine.chunkRadius = if (camera.zoom < 0.55f) 4 else 2
                    }
                    SmallButton(Icons.Filled.ZoomIn, "Dekat") {
                        onPlaySound(SaoSfx.CLICK)
                        camera.zoom = FieldCamera.zoomIn(camera.zoom); engine.chunkRadius = if (camera.zoom < 0.55f) 4 else 2
                    }
                }
                Spacer(Modifier.height(6.dp))
                // Potion HP/MP mendatar + DUDUK (istirahat)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PotionSlot(Color(0xFFE91E63), engine.character.bag[BagItems.HP_POTION] ?: 0) { engine.usePotion(BagItems.HP_POTION) }
                    PotionSlot(Color(0xFF2196F3), engine.character.bag[BagItems.MP_POTION] ?: 0) { engine.usePotion(BagItems.MP_POTION) }
                    val sit = engine.sitting
                    SmallButton(Icons.Filled.Weekend, if (sit) "Bangun" else "Duduk") {
                        onPlaySound(SaoSfx.CLICK)
                        engine.toggleSit()
                    }
                }
            }

            // Banner masuk zona baru
            val zoneNow = engine.zone
            var zoneShown by remember { mutableStateOf<String?>(null) }
            var zoneBannerId by remember { mutableIntStateOf(0) }
            LaunchedEffect(zoneNow.id) {
                if (zoneShown != null && zoneShown != zoneNow.id) zoneBannerId++
                zoneShown = zoneNow.id
            }
            if (zoneBannerId > 0) {
                ZoneBanner(zoneNow, zoneBannerId, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 18.dp))
            }

            // NPC kemah (zona aman): tombol BICARA lalu panel quest
            val camp = engine.campNpc
            if (camp != null && engine.nearCampNpc && !campOpen) {
                Text(
                    "BICARA · ${camp.name}",
                    style = SaoTypography.chip,
                    color = Color.Black,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 110.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0xFFFFD54F))
                        .clickable { onPlaySound(SaoSfx.MENU_OPEN); campOpen = true; com.aincrad.launcher.ui.world.QuestHooks.talk?.invoke(camp.key) }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
            if (camp != null && campOpen) {
                if (!engine.nearCampNpc) campOpen = false
                Column(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(10.dp).width(420.dp).heightIn(max = 300.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color(0xF20B1424)).border(1.dp, Color(0xFF81D4FA), RoundedCornerShape(10.dp))
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(camp.name.uppercase(), style = SaoTypography.chip, color = Color.White)
                            Text("${camp.title} · Zona Aman", style = SaoTypography.itemCaption, color = Color(0xFF69F0AE))
                        }
                        Text("TUTUP", style = SaoTypography.chip, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x55FFFFFF)).clickable { onPlaySound(SaoSfx.CLICK); campOpen = false }.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    com.aincrad.launcher.ui.world.SideQuestContent(camp.key, character, quests)
                }
            }

            // Portal labirin: pilih tingkat kesulitan
            if (engine.nearDungeonPortal) {
                Column(
                    Modifier.align(Alignment.Center).width(320.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xE60B1220))
                        .border(1.dp, Color(0xFFFFD54F), RoundedCornerShape(12.dp)).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("PORTAL LABIRIN KOBOLD", style = SaoTypography.chip, color = Color(0xFFFFD54F))
                    Text("Pilih tingkat kesulitan", style = SaoTypography.itemCaption, color = Color.White)
                    Text("Pemain: ${engine.partySize} · stat boss × ${engine.partySize}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                    Spacer(Modifier.height(8.dp))
                    DungeonDifficulty.entries.forEach { d ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(8.dp))
                                .background(d.color.copy(alpha = 0.22f)).border(1.5.dp, d.color, RoundedCornerShape(8.dp))
                                .clickable { onPlaySound(SaoSfx.MENU_OPEN); engine.enterDungeon(d) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(d.color))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.label.uppercase(), style = SaoTypography.chip, color = Color.White)
                                Text(d.note, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f))
                            }
                        }
                    }
                    Text("Party online menyusul: nanti stat boss dikali jumlah anggota yang masuk.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center)
                }
            }

            // Notifikasi (quest selesai, drop, level up)
            if (notice != null) {
                NoticeBanner(notice, noticeId, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 70.dp))
            }

            // Kanan bawah: SERANG di sudut, skill tersusun melingkar seperti sarang lebah (cincin dalam & luar berselang)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 12.dp, bottom = 12.dp)
                    .size(250.dp),
            ) {
                val mainR = 43.dp
                /** Offset tombol berukuran [sz] di sudut [deg] (180 = kiri, 270 = atas) dengan jarak [r] dari pusat SERANG. */
                fun polar(r: Float, deg: Float, sz: Float): Modifier {
                    val a = Math.toRadians(deg.toDouble())
                    val x = -mainR.value + r * kotlin.math.cos(a).toFloat() + sz / 2f
                    val y = -mainR.value + r * kotlin.math.sin(a).toFloat() + sz / 2f
                    return Modifier.align(Alignment.BottomEnd).offset(x = x.dp, y = y.dp)
                }
                ActionButton(
                    glyph = SkillGlyph.CROSSED_SWORDS,
                    label = "SERANG",
                    size = 86.dp,
                    tint = colors.accent,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    repeatMs = 180L,
                    cooldown = { engine.attackCd to engine.profile.cooldown },
                ) { engine.pressAttack() }
                // Indikator kombo 4 langkah di atas tombol SERANG
                val comboUi by androidx.compose.runtime.produceState(-1, engine) {
                    while (true) { androidx.compose.runtime.withFrameNanos { }; value = if (engine.comboWindow > 0f) engine.comboStep else -1 }
                }
                if (comboUi >= 0) Row(
                    Modifier.align(Alignment.BottomEnd).offset(x = (-16).dp, y = (-92).dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (i in 0..3) Box(
                        Modifier.size(if (i == 3) 12.dp else 9.dp).clip(CircleShape)
                            .background(if (i <= comboUi) (if (i == 3) Color(0xFFFF7043) else Color(0xFFFFD54F)) else Color(0x66FFFFFF)),
                    )
                }
                // Cincin dalam (r 104): ULTI · cabang · PULIH
                val ringIn = 92f; val ringOut = 158f; val btn = 58f
                SkillButton(engine, FieldSkill.CLASS_SKILL, character.charClass.skillGlyph(), "ULTI", polar(ringIn, 180f, btn), onPlaySound)
                val br = character.branch
                SkillButton(
                    engine, FieldSkill.WHIRL,
                    br?.glyph() ?: SkillGlyph.SPIN,
                    br?.skillShort ?: "PUTAR",
                    polar(ringIn, 225f, btn), onPlaySound,
                    ring = br?.let { Color(it.color) } ?: Color(0xFF80DEEA),
                )
                SkillButton(engine, FieldSkill.FIRST_AID, SkillGlyph.HEAL, "PULIH", polar(ringIn, 270f, btn), onPlaySound)
                // Cincin luar (r 180), mengisi celah antar tombol dalam: gulungan 1-3 + DASH
                listOf(FieldSkill.SCROLL_1 to 202.5f, FieldSkill.SCROLL_2 to 247.5f, FieldSkill.SCROLL_3 to 180f, FieldSkill.SCROLL_4 to 225f).forEach { (fs, deg) ->
                    val sk = engine.scrollOf(fs)
                    if (sk == null) {
                        Box(
                            polar(ringOut, deg, 50f).size(50.dp).clip(CircleShape)
                                .background(Color(0x66000000)).border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .pressAction { onPlaySound(SaoSfx.CLICK); onOpenPage(4) },
                            contentAlignment = Alignment.Center,
                        ) { Text("+", style = SaoTypography.itemTitle, color = Color.White.copy(alpha = 0.7f)) }
                    } else SkillButton(
                        engine, fs,
                        sk.glyph(),
                        sk.label.substringBefore(' ').uppercase(),
                        polar(ringOut, deg, btn), onPlaySound,
                        ring = Color(sk.element.color),
                    )
                }
                Box(
                    polar(ringOut, 270f, 54f)
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xE62B3A4A), Color(0xE60E141B))))
                        .border(2.dp, if (engine.dashCd > 0f) Color.Gray else Color(0xFFFFD54F), CircleShape)
                        .pressAction { onPlaySound(SaoSfx.CLICK); engine.dash() },
                    contentAlignment = Alignment.Center,
                ) {
                    val dcd by androidx.compose.runtime.produceState(0f, engine) { while (true) { androidx.compose.runtime.withFrameNanos { }; value = engine.dashCd } }
                    GreyGlyph(SkillGlyph.DASH, dcd > 0f, Modifier.size(28.dp).offset(y = (-4).dp))
                    if (dcd > 0f) {
                        CooldownSweep((dcd / 1.1f).coerceIn(0f, 1f), Color(0xFFFFD54F))
                        CooldownNumber(dcd, 14.sp)
                    } else Text("DASH", style = SaoTypography.chip.copy(fontSize = 8.sp), color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
                }
            }
            // Kolom pil di kiri cluster: TERBANG · LARI · AUTO (rapi bertumpuk)
            Column(
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 270.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                if (engine.canFly) {
                    val fly by androidx.compose.runtime.produceState(Triple(false, 0f, 1f), engine) {
                        while (true) { androidx.compose.runtime.withFrameNanos { }; value = Triple(engine.flying, engine.flyStamina.coerceAtLeast(0f), engine.flyMax) }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (fly.first) "MENDARAT" else "TERBANG",
                            style = SaoTypography.chip,
                            color = if (fly.first) Color.Black else Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (fly.first) Color(0xFFB388FF) else Panel)
                                .border(1.dp, Color(0xFFB388FF), RoundedCornerShape(50))
                                .pressAction { onPlaySound(SaoSfx.CLICK); engine.toggleFly() }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                        Box(Modifier.padding(top = 3.dp).width(74.dp).height(5.dp).clip(RoundedCornerShape(50)).background(Color(0x88000000))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth((fly.second / fly.third.coerceAtLeast(1f)).coerceIn(0f, 1f)).background(if (fly.second < 6f) Color(0xFFFF8A80) else Color(0xFFB388FF)))
                        }
                    }
                }
                Text(
                    if (engine.running) "LARI ✓" else "LARI",
                    style = SaoTypography.chip,
                    color = if (engine.running) Color.Black else Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (engine.running) Color(0xFF80DEEA) else Panel)
                        .border(1.dp, Color(0xFF80DEEA), RoundedCornerShape(50))
                        .pressAction { onPlaySound(SaoSfx.CLICK); engine.toggleRun() }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
                Text(
                    "AUTO",
                    style = SaoTypography.chip,
                    color = if (engine.auto) Color.Black else Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (engine.auto) Color(0xFFFFD54F) else Panel)
                        .border(1.dp, Color(0xFFFFD54F), RoundedCornerShape(50))
                        .clickable {
                            onPlaySound(SaoSfx.CLICK)
                            engine.auto = !engine.auto
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            // Gather
            engine.nearbyNode()?.let { node ->
                if (engine.gathering == null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 120.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xE6FFF59D))
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                engine.startGather()
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Spa, contentDescription = null, tint = Color(0xFF33691E), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (node.type == NodeType.HERB) "PETIK ${node.type.label.uppercase()}" else "TAMBANG ${node.type.label.uppercase()}", style = SaoTypography.chip, color = Color(0xFF33691E))
                    }
                }
            }
            engine.gathering?.let { node ->
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 120.dp)
                        .clip(PanelShape)
                        .background(Panel)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(if (node.type == NodeType.HERB) "Memetik..." else "Menambang...", style = SaoTypography.chip, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Bar(engine.gatherProgress, Color(0xFF9CCC65), "", 160.dp, thin = true)
                }
            }

            // Gerbang: keterangan tujuan + progres pindah
            engine.gateNear?.let { g ->
                val lock = engine.gateLock(g.target)
                val reg = FieldRegions.of(g.target)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 120.dp)
                        .widthIn(max = 320.dp)
                        .clip(PanelShape)
                        .background(Color(0xE60D1B2A))
                        .border(1.dp, if (lock != null) Color(0xFFFF5252) else Color(0xFF4DD0E1), PanelShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("GATE → ${g.target.label.uppercase()}", style = SaoTypography.chip, color = if (lock != null) Color(0xFFFF8A80) else Color(0xFF80DEEA))
                    Text(
                        lock ?: when {
                            g.target.city -> "Kota · Safe Zone · berdiri di lingkaran untuk masuk"
                            reg != null -> "${reg.levels} · ${reg.mood}"
                            else -> ""
                        },
                        style = SaoTypography.itemCaption, color = Color.White, textAlign = TextAlign.Center,
                    )
                    if (lock == null) {
                        Spacer(Modifier.height(4.dp))
                        Bar(engine.gateCharge, Color(0xFF4DD0E1), "", 200.dp, thin = true)
                    }
                }
            }

            // Colosseum: info pertandingan & hasil
            engine.arena?.let { a ->
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = if (engine.target != null) 64.dp else 8.dp)
                        .clip(PanelShape)
                        .background(Color(0xCC2B1A10))
                        .border(1.dp, Color(0xFFFFB300), PanelShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val mb = engine.moba
                    if (mb != null) {
                        Text("${a.title} · ${"%d:%02d".format(mb.elapsed.toInt() / 60, mb.elapsed.toInt() % 60)}", style = SaoTypography.chip, color = Color(0xFFFFD54F))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("BIRU ${mb.blueKills}", style = SaoTypography.chip, color = Color(0xFF4FC3F7))
                            Text("  ⚔  ", style = SaoTypography.chip, color = Color.White)
                            Text("${mb.redKills} MERAH", style = SaoTypography.chip, color = Color(0xFFEF5350))
                        }
                        Text("Menara ${mb.turretsLeft(engine, true)}/9 vs ${mb.turretsLeft(engine, false)}/9" + if (mb.lordBuffT > 0f) " · Buff Lord ${mb.lordBuffT.toInt()}s" else "",
                            style = SaoTypography.itemCaption, color = Color.White)
                        if (mb.announceT > 0f) Text(mb.announce, style = SaoTypography.itemCaption, color = Color(0xFFFFF59D))
                    } else {
                        Text("COLOSSEUM · ${a.modeLabel}", style = SaoTypography.chip, color = Color(0xFFFFD54F))
                        val left = engine.monsters.count { it.alive }
                        Text("Lawan tersisa $left/${a.total} · ${"%d:%02d".format(a.elapsed.toInt() / 60, a.elapsed.toInt() % 60)}", style = SaoTypography.itemCaption, color = Color.White)
                    }
                }
                if (a.countdown > 0f) {
                    Text(
                        if (a.countdown > 0.5f) "${kotlin.math.ceil(a.countdown).toInt()}" else "FIGHT!",
                        style = SaoTypography.hudClock.copy(fontSize = 72.sp),
                        color = Color(0xFFFFD54F),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (a.result != 0) {
                    Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier.clip(PanelShape).background(Color(0xF00D1B2A)).border(2.dp, if (a.result > 0) Color(0xFFFFD54F) else Color(0xFFFF5252), PanelShape).padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(if (a.result > 0) "VICTORY" else "DEFEAT", style = SaoTypography.hudClock, color = if (a.result > 0) Color(0xFFFFD54F) else SaoPalette.CancelRed)
                            Text(a.title, style = SaoTypography.itemTitle, color = Color.White)
                            Text(
                                if (engine.moba != null) (if (a.result > 0) "Inti Merah hancur! Skor ${engine.moba?.blueKills} - ${engine.moba?.redKills}. Hadiah sudah masuk." else "Inti Biru hancur. Tidak ada penalti, coba lagi!")
                                else if (a.result > 0) "Waktu ${"%d:%02d".format(a.elapsed.toInt() / 60, a.elapsed.toInt() % 60)} · hadiah EXP, Gold & bonus juara sudah masuk."
                                else "Kamu tumbang. Tidak ada penalti di Colosseum, coba lagi!",
                                style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("TANDING LAGI", style = SaoTypography.chip, color = Color.Black,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFFFD54F)).clickable { onPlaySound(SaoSfx.MENU_OPEN); onArenaAgain() }.padding(horizontal = 16.dp, vertical = 8.dp))
                                Text("LOBBY", style = SaoTypography.chip, color = Color.White,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, Color.White, RoundedCornerShape(50)).clickable { onPlaySound(SaoSfx.CLICK); onArenaExit() }.padding(horizontal = 16.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
            }

            // Transisi pindah area: layar gelap memudar + nama area
            RegionTransition(engine)

            if (engine.dead && engine.moba != null && engine.arena?.result == 0) {
                Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TUMBANG", style = SaoTypography.hudClock, color = SaoPalette.CancelRed)
                        Text("Bangkit di markas dalam ${engine.respawnTimer.coerceAtLeast(0f).roundToInt()}...", style = SaoTypography.itemTitle, color = Color.White)
                    }
                }
            }
            if (engine.dead && engine.arena == null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("YOU DIED", style = SaoTypography.hudClock, color = SaoPalette.CancelRed)
                        Text("Bangkit di gerbang area dalam ${engine.respawnTimer.coerceAtLeast(0f).roundToInt()}...", style = SaoTypography.itemTitle, color = Color.White)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Komponen HUD
// ---------------------------------------------------------------------------

@Composable
private fun Bar(fraction: Float, color: Color, text: String, width: Dp, thin: Boolean = false) {
    Box(
        modifier = Modifier
            .width(width)
            .height(if (thin) 8.dp else 14.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.55f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f).compositeOver(color), color))),
        )
        if (text.isNotEmpty() && !thin) {
            Text(text, style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
    }
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}

@Composable
private fun Minimap(engine: FieldEngine, modifier: Modifier, frame: Long, character: CharacterState) {
    // Ketuk: bergantian sekitar pemain (radius 5.000) ↔ seluruh dunia. Warna = bioma asli field.
    var full by remember { mutableStateOf(false) }
    val tm = rememberTextMeasurer(cacheSize = 32)
    Canvas(
        modifier
            .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 8.dp))
            .background(Color(0xCC33691E))
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 8.dp))
            .clickable { full = !full },
    ) {
        frame // redraw tiap frame agar posisi pemain di minimap ikut bergerak
        val view = if (full) kotlin.math.max(engine.worldW, engine.worldH) else 6_000f
        val k = size.width / view
        val ox = if (full) (engine.worldW - view) / 2f else (engine.px - view / 2).coerceIn(0f, (engine.worldW - view).coerceAtLeast(0f))
        val oy = if (full) (engine.worldH - view) / 2f else (engine.py - view / 2).coerceIn(0f, (engine.worldH - view).coerceAtLeast(0f))
        fun m(x: Float, y: Float) = Offset((x - ox) * k, (y - oy) * k)
        drawImage(
            engine.biomeMap,
            dstOffset = androidx.compose.ui.unit.IntOffset((-ox * k).toInt(), (-oy * k).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize((engine.worldW * k).toInt(), (engine.worldH * k).toInt()),
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
        )
        engine.paths.forEach { p ->
            val path = Path().apply {
                val f = m(p.first().x, p.first().y); moveTo(f.x, f.y)
                p.drop(1).forEach { val q = m(it.x, it.y); lineTo(q.x, q.y) }
            }
            drawPath(path, Color(0xFFD7C79A), style = Stroke(width = if (full) 2.5f else 4f))
        }
        if (engine.moba != null) {
            // PvP Arena: menara & inti (berlian warna tim), pahlawan & prajurit
            fun diamond(c: Offset, r: Float, col: Color) {
                drawPath(Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }, col)
                drawPath(Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }, Color.White, style = Stroke(1f))
            }
            engine.monsters.forEach { u ->
                if (!u.alive) return@forEach
                when (u.mobaKind) {
                    3 -> diamond(m(u.x, u.y), 4.5f, Color(0xFFEF5350))
                    4 -> diamond(m(u.x, u.y), 7f, Color(0xFFEF5350))
                    0 -> drawCircle(Color(0xFFFF1744), radius = 3.5f, center = m(u.x, u.y))
                    5 -> drawCircle(if (u.rank > 0) Color(0xFFB388FF) else Color(0xFF9CCC65), radius = if (u.rank > 0) 4f else 2.5f, center = m(u.x, u.y))
                    else -> drawCircle(Color(0xFFFF8A80), radius = 1.6f, center = m(u.x, u.y))
                }
            }
            engine.allies.forEach { u ->
                if (u.hp <= 0) return@forEach
                when (u.mobaKind) {
                    3 -> diamond(m(u.x, u.y), 4.5f, Color(0xFF29B6F6))
                    4 -> diamond(m(u.x, u.y), 7f, Color(0xFF29B6F6))
                    0 -> drawCircle(Color(0xFF4FC3F7), radius = 3.5f, center = m(u.x, u.y))
                    else -> drawCircle(Color(0xFF81D4FA), radius = 1.6f, center = m(u.x, u.y))
                }
            }
        } else if (!full) {
            engine.nodes.forEach { if (it.available) drawCircle(Color(0xFFFFF176), radius = 2f, center = m(it.x, it.y)) }
            engine.monsters.forEach {
                if (it.alive) drawCircle(if (it.def.isBoss) Color(0xFFFF1744) else Color(0xFFFF8A80), radius = if (it.def.isBoss) 5f else 2.2f, center = m(it.x, it.y))
            }
        }
        // Anggota party NPC (biru)
        if (engine.moba == null) engine.allies.forEach { if (it.alive && it.isCompanion) drawCircle(Color(0xFF4FC3F7), radius = 3f, center = m(it.x, it.y)) }
        // Penanda quest: area target (kuning) & gerbang kota asal untuk melapor (hijau)
        if (engine.arena == null) character.activeQuests.forEach { q ->
            if (q.ready) {
                engine.markerFor(com.aincrad.launcher.ui.world.questGiverCity(q.def, com.aincrad.launcher.ui.world.WorldArea.TOWN))?.let { p ->
                    drawCircle(Color(0xFF66BB6A), radius = 6f, center = m(p.x, p.y))
                    drawCircle(Color.White, radius = 6f, center = m(p.x, p.y), style = Stroke(1.5f))
                }
            } else {
                engine.markerFor(com.aincrad.launcher.ui.world.questTargetArea(q.def), q.def.targetId)?.let { p ->
                    drawCircle(Color(0x55FFD54F), radius = 11f, center = m(p.x, p.y))
                    drawCircle(Color(0xFFFFD54F), radius = 11f, center = m(p.x, p.y), style = Stroke(1.5f))
                }
            }
        }
        // Dungeon (kotak merah)
        if (engine.region.landmark == Landmark.LABYRINTH) run {
            val b = Dungeon.bounds
            val tl = m(b.left, b.top); val br = m(b.right, b.bottom)
            drawRect(Color(0x664A4552), topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y))
            drawRect(Color(0xFFEF5350), topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y), style = Stroke(1.5f))
        }
        val nameStyle = TextStyle(fontSize = (if (full) 7f else 8f).sp, color = Color.White, fontWeight = FontWeight.Bold,
            shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(1f, 1f), 2f))
        engine.region.fieldZones.forEach { z ->
            val c = m(z.center.x, z.center.y)
            if (c.x < -20f || c.y < -20f || c.x > size.width + 20f || c.y > size.height + 20f) return@forEach
            val lay = tm.measure(com.aincrad.launcher.ui.i18n.tr(z.name), nameStyle.copy(color = z.color))
            drawText(lay, topLeft = Offset((c.x - lay.size.width / 2f).coerceIn(0f, (size.width - lay.size.width).coerceAtLeast(0f)), (c.y - lay.size.height / 2f).coerceIn(0f, (size.height - lay.size.height).coerceAtLeast(0f))))
        }
        // Penanda mini boss (◆ oranye) & boss dungeon (☠ merah besar)
        engine.bosses.forEach { bs ->
            val c = m(bs.at.x, bs.at.y)
            if (c.x < 0f || c.y < 0f || c.x > size.width || c.y > size.height) return@forEach
            val r = if (bs.rank == 2) 6f else 4.2f
            val col = if (bs.rank == 2) Color(0xFFFF1744) else Color(0xFFFFAB40)
            drawPath(Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }, col)
            drawPath(Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }, Color.White, style = Stroke(1f))
        }
        // Gerbang: cyan = area, emas = kota, merah = terkunci (+ nama tujuan saat peta penuh)
        engine.gates.forEach { g ->
            val c = m(g.x, g.y)
            val col = when { engine.gateLock(g.target) != null -> Color(0xFFFF5252); g.target.city -> Color(0xFFFFD54F); else -> Color(0xFF4DD0E1) }
            drawCircle(col, radius = 5f, center = c)
            drawCircle(Color.White, radius = 5f, center = c, style = Stroke(1.2f))
            if (full) {
                val lay = tm.measure(com.aincrad.launcher.ui.i18n.tr(g.target.label), TextStyle(fontSize = 6.sp, color = col, fontWeight = FontWeight.Bold))
                drawText(lay, topLeft = Offset((c.x - lay.size.width / 2f).coerceIn(0f, (size.width - lay.size.width).coerceAtLeast(0f)), (c.y + 5f).coerceAtMost(size.height - lay.size.height)))
            }
        }
        if (engine.navigating) drawLine(Color(0xFFFFD54F), m(engine.px, engine.py), m(engine.navX, engine.navY), strokeWidth = 1.5f)
        // Altar save point (berlian cyan bercahaya)
        engine.altar?.let { a ->
            val c = m(a.x, a.y)
            drawCircle(Color(0x5580DEEA), radius = 9f, center = c)
            drawPath(Path().apply { moveTo(c.x, c.y - 7f); lineTo(c.x + 5f, c.y); lineTo(c.x, c.y + 7f); lineTo(c.x - 5f, c.y); close() }, Color(0xFF80DEEA))
            drawPath(Path().apply { moveTo(c.x, c.y - 7f); lineTo(c.x + 5f, c.y); lineTo(c.x, c.y + 7f); lineTo(c.x - 5f, c.y); close() }, Color.White, style = Stroke(1.2f))
        }
        // Medan arena
        if (engine.region.landmark == Landmark.ARENA) FieldRegions.arenaRocks.forEach { r ->
            val c = m(r.x, r.y)
            drawOval(if (r.hill) Color(0xFF9A7B52) else Color(0xFF6E6A63), topLeft = Offset(c.x - r.r * k, c.y - r.r * FieldRegions.ArenaRock.FLAT * k), size = Size(r.r * 2f * k, r.r * 2f * FieldRegions.ArenaRock.FLAT * k))
        }
        // Pemain: panah arah hadap + lingkaran (lebih besar agar mudah dilihat)
        run {
            val c = m(engine.px, engine.py)
            val ang = engine.yaw
            drawCircle(Color(0x6629B6F6), radius = 12f, center = c)
            drawCircle(Color.White, radius = 7.5f, center = c)
            drawCircle(Color(0xFF29B6F6), radius = 5.5f, center = c)
            val tip = Offset(c.x + kotlin.math.sin(ang) * 14f, c.y + kotlin.math.cos(ang) * 14f)
            val l = Offset(c.x + kotlin.math.sin(ang + 2.5f) * 7f, c.y + kotlin.math.cos(ang + 2.5f) * 7f)
            val r = Offset(c.x + kotlin.math.sin(ang - 2.5f) * 7f, c.y + kotlin.math.cos(ang - 2.5f) * 7f)
            drawPath(Path().apply { moveTo(tip.x, tip.y); lineTo(l.x, l.y); lineTo(r.x, r.y); close() }, Color.White)
        }
        // Nama zona saat ini (bawah minimap)
        run {
            val lay = tm.measure(com.aincrad.launcher.ui.i18n.tr(engine.zone.name), TextStyle(fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold))
            drawRect(Color(0x99000000), topLeft = Offset(0f, size.height - lay.size.height - 2f), size = Size(size.width, lay.size.height + 2f))
            drawText(lay, topLeft = Offset((size.width - lay.size.width) / 2f, size.height - lay.size.height - 1f))
        }
    }
}

@Composable
private fun ZoneBanner(zone: FieldZone, id: Int, modifier: Modifier) {
    var visible by remember(id) { mutableStateOf(true) }
    LaunchedEffect(id) {
        kotlinx.coroutines.delay(3000)
        visible = false
    }
    if (!visible) return
    Column(
        modifier.clip(PanelShape).background(Color(0xCC0D1B2A)).border(1.dp, zone.color, PanelShape).padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(zone.name.uppercase(), style = SaoTypography.chip.copy(fontSize = 16.sp), color = zone.color)
        Text(zone.levels + " · Mini boss: " + zone.miniBossName, style = SaoTypography.itemCaption, color = Color.White)
    }
}

@Composable
private fun NoticeBanner(text: String, id: Int, modifier: Modifier) {
    var visible by remember(id) { mutableStateOf(true) }
    LaunchedEffect(id) {
        kotlinx.coroutines.delay(3500)
        visible = false
    }
    if (!visible) return
    Text(
        text,
        style = SaoTypography.chip,
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = modifier
            .widthIn(max = 300.dp)
            .clip(PanelShape)
            .background(Color(0xE6006064))
            .border(1.dp, Color(0xFF80DEEA), PanelShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun SmallButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(PanelShape)
            .background(Panel)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, style = SaoTypography.itemCaption, color = Color.White)
    }
}

@Composable
private fun PotionSlot(color: Color, count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Panel)
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Favorite, contentDescription = null, tint = if (count > 0) color else Color.Gray, modifier = Modifier.size(26.dp))
        Text(
            "$count",
            style = SaoTypography.itemCaption,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 3.dp),
        )
    }
}

@Composable
private fun ActionButton(glyph: SkillGlyph, label: String, size: Dp, tint: Color, modifier: Modifier, repeatMs: Long = 0L, cooldown: (() -> Pair<Float, Float>)? = null, onClick: () -> Unit) {
    val cdPair by androidx.compose.runtime.produceState(0f to 1f, cooldown) {
        if (cooldown != null) while (true) { androidx.compose.runtime.withFrameNanos { }; value = cooldown() }
    }
    val cdFrac = if (cdPair.first > 0f) (cdPair.first / cdPair.second.coerceAtLeast(0.05f)).coerceIn(0f, 1f) else 0f
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xE63A2A1A), Color(0xE6140E08))))
            .border(3.dp, Brush.verticalGradient(listOf(Color(0xFFFFE082), tint)), CircleShape)
            .pressAction(repeatMs, onClick),
        contentAlignment = Alignment.Center,
    ) {
        GreyGlyph(glyph, cdFrac > 0f, Modifier.size(size * 0.56f).offset(y = (-6).dp))
        if (cdFrac > 0f) {
            CooldownSweep(cdFrac, tint)
            if (cdPair.first >= 0.3f) CooldownNumber(cdPair.first, 18.sp)
        }
        Text(
            label,
            style = SaoTypography.chip.copy(fontSize = 10.sp),
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 9.dp),
        )
    }
}

@Composable
private fun SkillButton(
    engine: FieldEngine,
    skill: FieldSkill,
    glyph: SkillGlyph,
    label: String,
    modifier: Modifier,
    onPlaySound: (SaoSfx) -> Unit,
    ring: Color = Color(0xFF80DEEA),
) {
    // Dibaca tiap frame agar hitung mundur cooldown selalu tampil (gaya MOBA)
    val cd by androidx.compose.runtime.produceState(0f, engine, skill) {
        while (true) { androidx.compose.runtime.withFrameNanos { }; value = engine.skillCd[skill.ordinal] }
    }
    val total = engine.cooldownOf(skill).coerceAtLeast(0.1f)
    val fraction = if (cd > 0f) (cd / total).coerceIn(0f, 1f) else 0f
    val locked = !engine.skillUnlocked(skill)
    val cost = engine.costOf(skill)
    val noMp = engine.mp < cost
    // Kilatan saat skill siap lagi
    val flash = remember { androidx.compose.animation.core.Animatable(0f) }
    var wasCooling by remember { mutableStateOf(false) }
    LaunchedEffect(cd > 0f) {
        if (cd > 0f) wasCooling = true
        else if (wasCooling) { wasCooling = false; flash.snapTo(1f); flash.animateTo(0f, androidx.compose.animation.core.tween(450)) }
    }
    Box(
        modifier = modifier
            .size(58.dp)
            .graphicsLayer { val k = 1f + flash.value * 0.12f; scaleX = k; scaleY = k }
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xE62B3A4A), Color(0xE60E141B))))
            .border(2.dp, if (fraction > 0f || locked) Color(0xFF546E7A) else ring, CircleShape)
            .then(
                if (skill == FieldSkill.FIRST_AID) Modifier.pressAction {
                    if (engine.skillCd[skill.ordinal] <= 0f) onPlaySound(SaoSfx.CLICK)
                    engine.pressSkill(skill)
                } else Modifier.aimDrag(engine, skill, onPlaySound),
            ),
        contentAlignment = Alignment.Center,
    ) {
        GreyGlyph(glyph, fraction > 0f || locked, Modifier.size(32.dp).offset(y = (-4).dp))
        if (fraction <= 0f && !locked) Text(
            label,
            style = SaoTypography.chip.copy(fontSize = 8.sp),
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
        )
        if (locked) {
            Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                Text("LV ${skill.unlock.level}", style = SaoTypography.chip, color = Color(0xFFFFD54F))
            }
        } else if (fraction > 0f) {
            CooldownSweep(fraction, ring)
            CooldownNumber(cd, 20.sp)
        } else if (noMp) {
            Box(Modifier.fillMaxSize().background(Color(0x663949AB)), contentAlignment = Alignment.BottomCenter) {
                Text("MP", style = SaoTypography.chip.copy(fontSize = 9.sp), color = Color(0xFF90CAF9), modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        if (flash.value > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value * 0.5f)))
    }
}


/**
 * Tombol skill gaya MOBA: ketuk = cast ke target otomatis; tahan & geser = bidik arah/titik
 * (indikator tampil di dunia), lepas = cast ke titik bidik.
 */
@Composable
private fun Modifier.aimDrag(engine: FieldEngine, skill: FieldSkill, onPlaySound: (SaoSfx) -> Unit): Modifier {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val maxPx = with(density) { 90.dp.toPx() }
    val dead = with(density) { 14.dp.toPx() }
    val sound by rememberUpdatedState(onPlaySound)
    return this.pointerInput(skill, engine) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            var aiming = false
            var nx = 0f
            var ny = 0f
            try {
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) { ch.consume(); break }
                    val d = ch.position - down.position
                    val len = d.getDistance()
                    if (len > dead) aiming = true
                    if (aiming) {
                        val k = (len / maxPx).coerceAtMost(1f) / len.coerceAtLeast(0.001f)
                        nx = d.x * k; ny = d.y * k
                        engine.aimAt(skill, nx, ny)
                    }
                    ch.consume()
                }
            } finally {
                engine.cancelAim()
            }
            if (engine.skillCd[skill.ordinal] <= 0f) sound(SaoSfx.CLICK)
            if (aiming) engine.castAimed(skill, nx, ny) else engine.pressSkill(skill)
        }
    }
}

/**
 * Tombol responsif: aksi langsung saat jari menyentuh (bukan saat dilepas), tetap jalan walau joystick
 * sedang dipakai jari lain. [repeatMs] > 0 = ulangi selama ditahan.
 */
@Composable
private fun Modifier.pressAction(repeatMs: Long = 0L, onPress: () -> Unit): Modifier {
    val action by rememberUpdatedState(onPress)
    return this.pointerInput(repeatMs) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            action()
            if (repeatMs > 0L) {
                while (true) {
                    val ev = withTimeoutOrNull(repeatMs) { awaitPointerEvent() }
                    if (ev == null) {
                        action()
                    } else if (ev.changes.none { it.pressed }) {
                        break
                    }
                }
            } else {
                waitForUpOrCancellation()
            }
        }
    }
}

/** Layar gelap memudar + nama area saat pindah area lewat gerbang. */
@Composable
private fun RegionTransition(engine: FieldEngine) {
    val serial = engine.regionSerial
    val fade = remember { androidx.compose.animation.core.Animatable(0f) }
    var shownFor by remember { mutableIntStateOf(serial) }
    LaunchedEffect(serial) {
        if (serial == shownFor) return@LaunchedEffect
        shownFor = serial
        fade.snapTo(1f)
        kotlinx.coroutines.delay(250)
        fade.animateTo(0f, androidx.compose.animation.core.tween(900))
    }
    val r = engine.region
    var banner by remember { mutableIntStateOf(0) }
    LaunchedEffect(serial) { banner = serial; kotlinx.coroutines.delay(3200); banner = -1 }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black))
    if (banner == serial && r.landmark != Landmark.ARENA) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("FLOOR 1 · AINCRAD", style = SaoTypography.chip, color = Color.White.copy(alpha = 0.8f))
            Text(r.name.uppercase(), style = SaoTypography.hudClock.copy(fontSize = 34.sp, shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(2f, 2f), 6f)), color = Color.White)
            Text(r.levels + " · " + r.mood, style = SaoTypography.itemCaption.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(1f, 1f), 4f)), color = Color(0xFFFFE082), textAlign = TextAlign.Center)
        }
    }
}


/** Ikon skill; abu-abu (tanpa warna) saat cooldown / terkunci. */
@Composable
internal fun GreyGlyph(glyph: SkillGlyph, grey: Boolean, modifier: Modifier) {
    Canvas(
        modifier
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen; alpha = if (grey) 0.75f else 1f },
    ) {
        drawGlyph(glyph)
        if (grey) drawRect(Color.Gray, blendMode = androidx.compose.ui.graphics.BlendMode.Saturation)
    }
}

/** Sapuan cooldown berputar searah jarum jam: area gelap menyusut + jarum terang di tepinya. */
@Composable
internal fun CooldownSweep(fraction: Float, ring: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val start = -90f + 360f * (1f - fraction)
        drawArc(Color(0x99000000), start, 360f * fraction, useCenter = true)
        drawArc(ring, -90f, 360f * (1f - fraction), useCenter = false, style = Stroke(3.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        val a = Math.toRadians(start.toDouble())
        val r = size.minDimension / 2f
        drawLine(Color.White.copy(alpha = 0.85f), center, Offset(center.x + kotlin.math.cos(a).toFloat() * r, center.y + kotlin.math.sin(a).toFloat() * r), strokeWidth = 2.dp.toPx())
    }
}

/** Angka hitung mundur cooldown. */
@Composable
internal fun CooldownNumber(cd: Float, size: androidx.compose.ui.unit.TextUnit) {
    Text(
        if (cd < 10f) "%.1f".format(cd) else "${cd.roundToInt()}",
        style = SaoTypography.itemTitle.copy(fontSize = size, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(1f, 1f), 4f)),
        color = Color.White,
    )
}
