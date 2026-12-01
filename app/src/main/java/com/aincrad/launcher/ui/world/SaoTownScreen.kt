package com.aincrad.launcher.ui.world

import com.aincrad.launcher.ui.components.drawMountedAt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.AvatarPose
import com.aincrad.launcher.ui.components.drawAvatarAt
import com.aincrad.launcher.ui.theme.Rajdhani
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.FieldCamera
import com.aincrad.launcher.ui.world.field.PLAYER_HEIGHT
import com.aincrad.launcher.ui.world.field.drawMount
import com.aincrad.launcher.ui.world.field.drawRiderLeg
import com.aincrad.launcher.ui.world.field.saddleHeight
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Tata letak kota (unit dunia)
// ---------------------------------------------------------------------------

private const val TOWN_W = 2400f
private const val TOWN_H = 1800f
private const val WALL = 90f
private const val PI_F = kotlin.math.PI.toFloat()

/** Bangunan: [base] = jejak di tanah; sisi depan = base.bottom. */
private data class Building(
    val name: String,
    val base: Rect,
    val wallH: Float,
    val roof: Color,
    val wall: Color,
    val sign: String? = null,
    val big: Boolean = false,
) {
    /** Area tabrakan: bagian depan bangunan. */
    val solid: Rect get() = Rect(base.left, base.bottom - min(base.height, 120f), base.right, base.bottom)
}

/** Penjual berada di dalam bangunan; papan di depan menandai toko. */
private val SHOP_SIGNS = mapOf("SMITH" to NpcRole.SMITH, "POTION" to NpcRole.ALCHEMIST, "MARKET" to NpcRole.MERCHANT)
private val SHOP_ROLES = setOf(NpcRole.SMITH, NpcRole.ALCHEMIST, NpcRole.MERCHANT)

private fun shopTabOf(role: NpcRole): ShopTab? = when (role) {
    NpcRole.SMITH -> ShopTab.EQUIPMENT
    NpcRole.ALCHEMIST -> ShopTab.ITEMS
    NpcRole.MERCHANT -> ShopTab.SELL
    else -> null
}

private data class TownNpc(val npc: CityNpc, val x: Float, val y: Float, val sign: String)

private enum class GateKind { FIELD, COLOSSEUM, MAP }

private data class Gate(val kind: GateKind, val label: String, val rect: Rect)

private class TownLayout(city: WorldArea) {
    val theme = townTheme(city)
    /** Kota Awal (desain paket 3D): Menara Kristal, distrik kanal, Katedral & Monumen Kehidupan. */
    val starter = city == WorldArea.TOWN
    /** Pelabuhan Marisa: dermaga & mercusuar di tenggara. */
    val port = city == WorldArea.PORT
    /** Benteng Ironcrest: Api Abadi & Sarang Naga. */
    val fortress = city == WorldArea.FORTRESS
    /** Desa Sylvaria: Pohon Dunia & hutan lebat. */
    val sylvan = city == WorldArea.SYLVARIA
    val harbor: Rect? = if (port) Rect(2000f, 1080f, TOWN_W - WALL, TOWN_H - WALL) else null
    val water = listOf(
        Rect(430f, 380f, 500f, 1380f),
        Rect(1900f, 380f, 1970f, 1380f),
        Rect(500f, 300f, 1900f, 360f),
    ) + (if (starter) listOf(Rect(90f, 1360f, 1060f, 1412f)) else emptyList()) + listOfNotNull(harbor)
    val bridges = listOf(Rect(410f, 830f, 520f, 970f), Rect(1880f, 830f, 1990f, 970f), Rect(1140f, 280f, 1260f, 380f)) +
        (if (starter) listOf(Rect(220f, 1344f, 320f, 1428f), Rect(560f, 1344f, 660f, 1428f), Rect(930f, 1344f, 1030f, 1428f)) else emptyList()) +
        (if (port) listOf(Rect(2000f, 1180f, 2220f, 1232f), Rect(2000f, 1420f, 2250f, 1472f)) else emptyList())
    /** Landmark alun-alun selain air mancur biasa. */
    val landmark = starter || fortress || sylvan
    val lighthouse = Offset(2230f, 1640f)
    val monument: Rect? = if (starter) Rect(1140f, 430f, 1260f, 470f) else null
    val plaza = Offset(1200f, 900f)
    val buildings: List<Building>
    val trees = mutableListOf<Offset>()
    val lamps = mutableListOf<Offset>()
    val gates = listOf(
        Gate(GateKind.FIELD, "Gerbang Selatan → Field", Rect(1110f, TOWN_H - WALL - 30f, 1290f, TOWN_H)),
        Gate(GateKind.COLOSSEUM, "Gerbang Timur → Colosseum", Rect(TOWN_W - WALL - 30f, 830f, TOWN_W, 970f)),
        Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 830f, WALL + 30f, 970f)),
    )
    val npcs: List<TownNpc>

    init {
        val r = theme.roofs
        buildings = listOf(
            Building(
                when { starter -> "Katedral"; fortress -> "Benteng Utama"; sylvan -> "Aula Elder"; port -> "Balai Pelabuhan"; else -> "Kastil" },
                Rect(980f, 110f, 1420f, 290f), 200f, r[if (starter) 1 else 0], theme.wall, big = true,
            ),
            Building("Balai Tetua", Rect(620f, 470f, 900f, 650f), 150f, r[1], theme.wall, "QUEST"),
            Building("Pandai Besi", Rect(620f, 1120f, 900f, 1290f), 130f, Color(0xFF5D4037), theme.wall, "SMITH"),
            Building("Toko Ramuan", Rect(1500f, 1120f, 1780f, 1290f), 130f, r[2], theme.wall, "POTION"),
            Building("Pasar & Bank", Rect(1500f, 470f, 1780f, 650f), 150f, r[0], theme.wall, "MARKET"),
            Building("Kandang", Rect(1560f, 1440f, 1820f, 1600f), 100f, Color(0xFF8D6E63), Color(0xFFD7B98E), "STABLE"),
            Building("Rumah", Rect(150f, 200f, 360f, 360f), 120f, r[2], theme.wall),
            Building("Rumah", Rect(150f, 1150f, 360f, 1310f), 120f, r[1], theme.wall),
            Building("Rumah", Rect(2040f, 200f, 2250f, 360f), 120f, r[1], theme.wall),
            Building("Rumah", Rect(2040f, 1150f, 2250f, 1310f), 120f, r[0], theme.wall),
            Building("Rumah", Rect(600f, 1440f, 820f, 1600f), 110f, r[0], theme.wall),
            Building("Gudang", Rect(150f, 1440f, 380f, 1600f), 110f, Color(0xFF6D4C41), theme.wall),
        ).filter { b -> harbor == null || !b.base.overlaps(harbor) } +
            (if (fortress) listOf(Building("Sarang Naga", Rect(1880f, 1440f, 2250f, 1620f), 150f, Color(0xFF8E1B1B), Color(0xFF6E6A66), "DRAGON")) else emptyList())
        val base = npcsFor(city).associateBy { it.role }
        fun n(role: NpcRole, x: Float, y: Float, sign: String) = TownNpc(base.getValue(role), x, y, sign)
        npcs = listOf(
            n(NpcRole.QUEST, 760f, 700f, "!"),
            n(NpcRole.SMITH, 760f, 1340f, "⚒"),
            n(NpcRole.ALCHEMIST, 1640f, 1340f, "✚"),
            n(NpcRole.MERCHANT, 1640f, 700f, "$"),
            n(NpcRole.STABLE, 1690f, 1650f, "♞"),
            n(NpcRole.GUARD, 1330f, 1580f, "⚔"),
            n(NpcRole.GUIDE, 1105f, 1095f, "i"),
            n(NpcRole.CLASS, 1295f, 1095f, "★"),
            n(NpcRole.TELEPORT, 1200f, 380f, "✦"),
        ) + npcsFor(city).filter { it.role == NpcRole.SIDE && com.aincrad.launcher.domain.model.SideQuests.giver(it.key)?.indoor != true }.mapIndexed { i, npc ->
            val spots = listOf(Offset(1000f, 745f), Offset(1400f, 1060f), Offset(1400f, 745f), Offset(1000f, 1060f))
            val p = spots.getOrElse(i) { Offset(1000f + i * 60f, 1060f) }
            TownNpc(npc, p.x, p.y, "!")
        }
        // Pohon sepanjang jalan utama & taman
        for (i in 0 until 6) {
            trees += Offset(1080f, 420f + i * 75f)
            trees += Offset(1320f, 420f + i * 75f)
        }
        for (i in 0 until 5) {
            trees += Offset(1080f, 1150f + i * 70f)
            trees += Offset(1320f, 1150f + i * 70f)
        }
        listOf(Offset(260f, 600f), Offset(300f, 760f), Offset(2140f, 620f), Offset(2120f, 1030f), Offset(260f, 1050f), Offset(1040f, 1620f), Offset(2000f, 1550f))
            .forEach { trees += it }
        listOf(Offset(950f, 760f), Offset(1450f, 760f), Offset(950f, 1040f), Offset(1450f, 1040f), Offset(1200f, 1480f), Offset(600f, 900f), Offset(1800f, 900f))
            .forEach { lamps += it }
        if (sylvan) {
            // Hutan lebat di dalam desa
            val rnd = kotlin.random.Random(7)
            repeat(60) {
                val p = Offset(WALL + 40f + rnd.nextFloat() * (TOWN_W - WALL * 2 - 80f), 340f + rnd.nextFloat() * (TOWN_H - 440f - WALL))
                val clear = hypot(p.x - plaza.x, p.y - plaza.y) > 300f && abs(p.x - 1200f) > 120f && abs(p.y - 900f) > 100f &&
                    buildings.none { it.base.inflate(60f).contains(p) } && water.none { it.inflate(30f).contains(p) }
                if (clear) trees += p
            }
        }
        if (starter) {
            // Deret lentera sepanjang jalan timur-barat (titik cahaya hangat)
            var lx = 200f
            while (lx < TOWN_W - 150f) {
                if (abs(lx - 1200f) > 300f && abs(lx - 465f) > 80f && abs(lx - 1935f) > 80f) {
                    lamps += Offset(lx, 818f)
                    lamps += Offset(lx, 984f)
                }
                lx += 200f
            }
            lamps += Offset(1100f, 1520f)
            lamps += Offset(1300f, 1520f)
        } else {
            lamps += Offset(1200f, 420f)
        }
    }

    fun blocked(x: Float, y: Float): Boolean {
        if (x < WALL || y < 300f || x > TOWN_W - WALL || y > TOWN_H - WALL) {
            return gates.none { it.rect.contains(Offset(x, y)) }
        }
        if (water.any { it.contains(Offset(x, y)) } && bridges.none { it.contains(Offset(x, y)) }) return true
        if (buildings.any { it.solid.inflate(16f).contains(Offset(x, y)) }) return true
        if (hypot(x - plaza.x, y - plaza.y) < (if (landmark) 125f else 70f)) return true // air mancur / landmark
        monument?.let { if (it.inflate(6f).contains(Offset(x, y))) return true }
        return false
    }
}

private data class TownTheme(val roofs: List<Color>, val wall: Color, val ground: Color, val road: Color, val grass: Color)

private fun townTheme(city: WorldArea) = when (city) {
    WorldArea.PORT -> TownTheme(listOf(Color(0xFF1565C0), Color(0xFF00838F), Color(0xFFEF6C00)), Color(0xFFF5EBDD), Color(0xFFE6D8B8), Color(0xFFD9C8A0), Color(0xFF8BC34A))
    WorldArea.FORTRESS -> TownTheme(listOf(Color(0xFF4E342E), Color(0xFF37474F), Color(0xFF8E1B1B)), Color(0xFFB0A89E), Color(0xFF9A9186), Color(0xFF857B70), Color(0xFF6E8B4A))
    WorldArea.SYLVARIA -> TownTheme(listOf(Color(0xFF4E7D3A), Color(0xFF6D4C41), Color(0xFF2E7D6B)), Color(0xFFEFE6D0), Color(0xFFC9D2A8), Color(0xFFB9B08A), Color(0xFF5E9E43))
    // Kota Awal: atap terakota & kobalt, plester krem, paving batu kapur (palet paket 3D)
    else -> TownTheme(listOf(Color(0xFFC8553D), Color(0xFF2F5D8C), Color(0xFFA8432F)), Color(0xFFEADBC3), Color(0xFFD8CCB6), Color(0xFFC9BBA0), Color(0xFF7DBE55))
}

/** Posisi kembali ke kota setelah keluar toko (per kota). */
private object TownReturn {
    private val m = HashMap<WorldArea, Offset>()
    fun put(c: WorldArea, p: Offset) { m[c] = p }
    fun take(c: WorldArea): Offset? = m.remove(c)
}

private class TownWalker {
    var x = 1200f
    var y = TOWN_H - 220f
    var facing = 1f
    var running = false
    /** Jalan otomatis ke gerbang lalu keluar kota (navigasi quest). */
    var autoGate = false
    var yaw = 0f
    var yawTarget = 0f
    var facingRight = true
    var walking = false
    var phase = 0f
    var time = 0f
    var joyX = 0f
    var joyY = 0f
    var target: Offset? = null
    var pendingNpc: TownNpc? = null
    var homeArmed = true
}

// ---------------------------------------------------------------------------
// Layar kota
// ---------------------------------------------------------------------------

/**
 * Kota yang bisa dijelajahi: jalan dengan joystick atau ketuk tujuan.
 * Ketuk NPC → karakter berjalan ke NPC → dialog. Gerbang membawa ke Field,
 * Colosseum, atau World Map. Minimap & peta kota lengkap tersedia.
 */
@Composable
fun SaoTownScreen(
    city: WorldArea,
    character: CharacterState,
    playerName: String,
    onOpenShop: (ShopTab) -> Unit,
    onClaimQuest: () -> Unit,
    onGoArea: (WorldArea) -> Unit,
    onArena: () -> Unit,
    onBoss: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenStatus: () -> Unit,
    onBuyMount: (String) -> Unit,
    onSetMount: (String?) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onAdvanceClass: () -> Unit = {},
    onLeaveCity: () -> Unit = { onGoArea(WorldArea.PLAINS) },
    secret: SecretActions = SecretActions(),
    nav: QuestNav? = null,
    onNavDone: () -> Unit = {},
    quests: QuestActions = QuestActions(),
    pets: PetActions = PetActions(),
    onTeleport: (WorldArea) -> Unit = {},
) {
    val colors = SaoTheme.colors
    val density = LocalDensity.current
    val layout = remember(city) { TownLayout(city) }
    /** Titik di depan pintu toko (di luar dinding, bisa dilalui). */
    fun shopDoor(role: NpcRole): Offset? = layout.buildings.firstOrNull { b -> b.sign != null && SHOP_SIGNS[b.sign] == role }
        ?.let { Offset(it.base.center.x, it.base.bottom + 26f) }
    val walker = remember(city) {
        TownWalker().also { w ->
            // Kembali dari toko: muncul di depan pintu toko tsb (bukan di gerbang)
            TownReturn.take(city)?.let { p -> w.x = p.x; w.y = p.y; w.yaw = 0f; w.yawTarget = 0f }
        }
    }
    /** Buka toko & ingat pintunya agar saat keluar berdiri di depan toko itu. */
    val openShopAt: (ShopTab) -> Unit = { tab ->
        val role = when (tab) { ShopTab.EQUIPMENT -> NpcRole.SMITH; ShopTab.ITEMS -> NpcRole.ALCHEMIST; ShopTab.SELL -> NpcRole.MERCHANT; else -> null }
        val door = role?.let { shopDoor(it) } ?: Offset(walker.x, walker.y)
        TownReturn.put(city, Offset(door.x, door.y + 40f))
        onOpenShop(tab)
    }
    var runTick by remember { mutableIntStateOf(0) }
    val villagers = remember(city) { makeVillagers(city, layout) }
    /** Rumah yang bisa dimasuki (bukan toko). */
    val homes = remember(city) { layout.buildings.withIndex().filter { (_, b) -> b.sign == null }.map { it.index } }
    fun homeDoor(i: Int): Offset = layout.buildings[i].let { Offset(it.base.center.x, it.base.bottom + 26f) }
    var inside by remember { mutableStateOf<Int?>(null) }
    val insideNow by androidx.compose.runtime.rememberUpdatedState(inside)
    val currentCharacter by androidx.compose.runtime.rememberUpdatedState(character)
    val camera = remember { FieldCamera() }
    val tm = rememberTextMeasurer(cacheSize = 64)
    var frame by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf<CityNpc?>(null) }
    var fullMap by remember { mutableStateOf(false) }
    var gatePrompt by remember { mutableStateOf<Gate?>(null) }
    val leave by androidx.compose.runtime.rememberUpdatedState(onLeaveCity)

    // Navigasi quest otomatis: jalan ke gerbang atau ke NPC pemberi quest
    LaunchedEffect(nav, walker) {
        val gate = layout.gates.first { it.kind == GateKind.FIELD }.rect.center
        when (nav) {
            is QuestNav.Hunt -> { walker.target = gate; walker.autoGate = true }
            is QuestNav.Report -> if (nav.city == city) {
                val n = layout.npcs.firstOrNull { (nav.npcKey == "elder" && it.npc.role == NpcRole.QUEST) || it.npc.key == nav.npcKey }
                if (n != null) {
                    walker.target = Offset(n.x, n.y + 50f)
                    walker.pendingNpc = n
                }
                onNavDone()
            } else {
                walker.target = gate
                walker.autoGate = true
            }
            null -> Unit
        }
    }

    LaunchedEffect(walker) {
        var last = withFrameNanos { it }
        var acc = 0f
        var enterCd = 1.5f
        var armed = false
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                last = now
                walker.time += dt
                val speed = 260f * (1f + (currentCharacter.mountDef?.speedBonus ?: 0f)) * (if (walker.running) 1.6f else 1f)
                var dx = 0f
                var dy = 0f
                val joy = hypot(walker.joyX, walker.joyY)
                if (joy > 0.15f) {
                    walker.target = null
                    walker.pendingNpc = null
                    walker.autoGate = false
                    dx = walker.joyX / joy * min(1f, joy)
                    dy = walker.joyY / joy * min(1f, joy)
                } else walker.target?.let { t ->
                    val d = hypot(t.x - walker.x, t.y - walker.y)
                    if (d < 12f) {
                        walker.target = null
                        walker.pendingNpc?.let { n ->
                            walker.pendingNpc = null
                            walker.facingRight = n.x >= walker.x
                            walker.yawTarget = kotlin.math.atan2(n.x - walker.x, n.y - walker.y)
                            onPlaySound(SaoSfx.MENU_OPEN)
                            // Penjual ada di dalam toko: masuk ke interior
                            when (n.npc.role) {
                                NpcRole.SMITH -> openShopAt(ShopTab.EQUIPMENT)
                                NpcRole.ALCHEMIST -> openShopAt(ShopTab.ITEMS)
                                NpcRole.MERCHANT -> openShopAt(ShopTab.SELL)
                                else -> active = n.npc
                            }
                        }
                    } else {
                        dx = (t.x - walker.x) / d
                        dy = (t.y - walker.y) / d
                    }
                }
                // Berjalan ke pintu toko = otomatis masuk
                if (enterCd > 0f) enterCd -= dt
                val doorDist = SHOP_ROLES.mapNotNull { r -> shopDoor(r)?.let { hypot(it.x - walker.x, it.y - walker.y) } }.minOrNull() ?: Float.MAX_VALUE
                if (doorDist > 70f) armed = true
                if (armed && enterCd <= 0f && active == null) {
                    SHOP_ROLES.firstNotNullOfOrNull { r -> shopDoor(r)?.takeIf { hypot(it.x - walker.x, it.y - walker.y) < 34f }?.let { r } }?.let { r ->
                        enterCd = 1.5f
                        armed = false
                        walker.target = null
                        walker.pendingNpc = null
                        onPlaySound(SaoSfx.MENU_OPEN)
                        shopTabOf(r)?.let(openShopAt)
                    }
                }
                // Warga berjalan-jalan
                villagers.forEach { v ->
                    if (v.say != null) { v.sayT -= dt; if (v.sayT <= 0f) v.say = null }
                    if (v.wait > 0f || v.say != null) { v.wait -= dt; v.walking = false; return@forEach }
                    val vd = hypot(v.tx - v.x, v.ty - v.y)
                    if (vd < 8f) {
                        val rnd = kotlin.random.Random(System.nanoTime())
                        val n = villagerSpot(rnd)
                        if (!layout.blocked(n.x, n.y)) { v.tx = n.x; v.ty = n.y }
                        v.wait = 1f + rnd.nextFloat() * 4f
                        v.walking = false
                    } else {
                        val vx = v.x + (v.tx - v.x) / vd * 80f * dt
                        val vy = v.y + (v.ty - v.y) / vd * 80f * dt
                        if (layout.blocked(vx, vy)) { v.tx = v.x; v.ty = v.y } else { v.x = vx; v.y = vy }
                        var dyaw = kotlin.math.atan2(v.tx - v.x, v.ty - v.y) - v.yaw
                        while (dyaw > PI_F) dyaw -= 2 * PI_F
                        while (dyaw < -PI_F) dyaw += 2 * PI_F
                        v.yaw += dyaw * min(1f, dt * 8f)
                        v.phase += dt * 7f
                        v.walking = true
                    }
                }
                // Berjalan ke pintu rumah = masuk
                if (insideNow == null && active == null) {
                    val hd = homes.minByOrNull { hypot(homeDoor(it).x - walker.x, homeDoor(it).y - walker.y) }
                    if (hd != null) {
                        val dd = hypot(homeDoor(hd).x - walker.x, homeDoor(hd).y - walker.y)
                        if (dd > 70f) walker.homeArmed = true
                        if (walker.homeArmed && enterCd <= 0f && dd < 34f) {
                            walker.homeArmed = false
                            walker.target = null; walker.pendingNpc = null
                            onPlaySound(SaoSfx.MENU_OPEN)
                            inside = hd
                        }
                    }
                }
                val moving = (dx != 0f || dy != 0f) && insideNow == null
                if (moving) {
                    val nx = walker.x + dx * speed * dt
                    val ny = walker.y + dy * speed * dt
                    if (!layout.blocked(nx, ny)) {
                        walker.x = nx
                        walker.y = ny
                    } else {
                        // Belok mengitari rintangan (kolam, bangunan) saat jalan otomatis maupun manual
                        val base = kotlin.math.atan2(dy, dx)
                        val step = speed * dt
                        val ok = floatArrayOf(0.7f, -0.7f, 1.3f, -1.3f, 1.9f, -1.9f).firstOrNull { off ->
                            val tx = walker.x + kotlin.math.cos(base + off) * step
                            val ty = walker.y + kotlin.math.sin(base + off) * step
                            !layout.blocked(tx, ty)
                        }
                        if (ok != null) {
                            walker.x += kotlin.math.cos(base + ok) * step
                            walker.y += kotlin.math.sin(base + ok) * step
                        } else if (walker.target != null && !walker.autoGate) {
                            walker.target = null
                        }
                    }
                    if (abs(dx) > 0.05f) walker.facingRight = dx > 0f
                    walker.yawTarget = kotlin.math.atan2(dx, dy)
                    walker.phase += dt * 9f
                    // Gerbang
                    val g = layout.gates.firstOrNull { it.rect.inflate(10f).contains(Offset(walker.x, walker.y)) }
                    if (g != null && walker.autoGate && g.kind == GateKind.FIELD) {
                        walker.autoGate = false
                        walker.target = null
                        leave()
                    } else if (g != null && gatePrompt == null) {
                        gatePrompt = g
                        walker.target = null
                        walker.x = walker.x.coerceIn(WALL + 60f, TOWN_W - WALL - 60f)
                        walker.y = walker.y.coerceIn(340f, TOWN_H - WALL - 60f)
                    }
                }
                walker.walking = moving
                val want = if (walker.facingRight) 1f else -1f
                walker.facing += (want - walker.facing) * min(1f, dt * 14f)
                var dYaw = walker.yawTarget - walker.yaw
                while (dYaw > PI_F) dYaw -= 2 * PI_F
                while (dYaw < -PI_F) dYaw += 2 * PI_F
                walker.yaw += dYaw * min(1f, dt * 12f)
                frame = now
                acc += dt
                if (acc > 0.2f) { acc = 0f; hud++ }
            }
        }
    }

    var joyCenter by remember { mutableStateOf<Offset?>(null) }
    var joyKnob by remember { mutableStateOf(Offset.Zero) }
    val joyR = with(density) { 56.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        camera.scale = with(density) { 96.dp.toPx() } / PLAYER_HEIGHT
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(layout) {
                    detectTapGestures { p ->
                        // Ketuk = jalan ke titik / NPC
                        val s = camera.effectiveScale
                        val wx = camera.cx + (p.x - size.width / 2f) / s
                        val wy = camera.cy + (p.y - size.height / 2f) / s
                        // Ketuk bangunan toko = masuk ke dalam toko
                        val shopRole = layout.buildings.firstOrNull { b ->
                            b.sign in SHOP_SIGNS && Rect(b.base.left, b.base.bottom - b.wallH - b.base.height - 60f, b.base.right, b.base.bottom + 30f).contains(Offset(wx, wy))
                        }?.let { SHOP_SIGNS.getValue(it.sign!!) }
                        val npc = (if (shopRole != null) layout.npcs.firstOrNull { it.npc.role == shopRole } else null)
                            ?: layout.npcs.filter { it.npc.role !in SHOP_ROLES }.minByOrNull { hypot(it.x - wx, it.y - 70f - wy) }
                                ?.takeIf { hypot(it.x - wx, it.y - 70f - wy) < 90f }
                        val vil = villagers.minByOrNull { hypot(it.x - wx, it.y - 70f - wy) }?.takeIf { hypot(it.x - wx, it.y - 70f - wy) < 80f }
                        val home = homes.firstOrNull { i -> val b = layout.buildings[i]; Rect(b.base.left, b.base.bottom - b.wallH - b.base.height - 60f, b.base.right, b.base.bottom + 30f).contains(Offset(wx, wy)) }
                        if (vil != null && npc == null) {
                            onPlaySound(SaoSfx.CLICK)
                            vil.say = vil.lines[vil.lineI % vil.lines.size]; vil.lineI++
                            vil.sayT = 3.5f
                            vil.yaw = kotlin.math.atan2(walker.x - vil.x, walker.y - vil.y)
                        } else if (home != null && npc == null) {
                            onPlaySound(SaoSfx.CLICK)
                            walker.pendingNpc = null
                            walker.target = homeDoor(home)
                        } else if (npc != null) {
                            onPlaySound(SaoSfx.CLICK)
                            walker.pendingNpc = npc
                            // Toko: jalan ke depan pintu (di luar dinding), bukan ke posisi penjual di dalam
                            walker.target = shopDoor(npc.npc.role) ?: Offset(npc.x + (if (walker.x < npc.x) -70f else 70f), npc.y + 20f)
                        } else {
                            walker.pendingNpc = null
                            walker.target = Offset(wx, wy)
                            active = null
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        camera.zoom = (camera.zoom * zoom).coerceIn(FieldCamera.MIN_ZOOM, FieldCamera.MAX_ZOOM)
                    }
                },
        ) {
            frame
            renderTown(layout, walker, camera, character, playerName, colors.accent, tm, villagers)
        }

        // Joystick kiri
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxHeight(0.6f)
                .width(maxWidth * 0.32f)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { p -> joyCenter = p; joyKnob = Offset.Zero },
                        onDrag = { c, d ->
                            c.consume()
                            var k = joyKnob + d
                            val len = hypot(k.x, k.y)
                            if (len > joyR) k *= joyR / len
                            joyKnob = k
                            walker.joyX = k.x / joyR
                            walker.joyY = k.y / joyR
                        },
                        onDragEnd = { joyCenter = null; walker.joyX = 0f; walker.joyY = 0f },
                        onDragCancel = { joyCenter = null; walker.joyX = 0f; walker.joyY = 0f },
                    )
                },
        ) {
            val c = joyCenter
            Canvas(Modifier.fillMaxSize()) {
                val center = c ?: Offset(size.width * 0.45f, size.height * 0.62f)
                drawCircle(Color.White.copy(alpha = if (c != null) 0.14f else 0.06f), radius = joyR, center = center)
                drawCircle(Color.White.copy(alpha = if (c != null) 0.5f else 0.25f), radius = joyR, center = center, style = Stroke(width = 3f))
                drawCircle(Color.White.copy(alpha = if (c != null) 0.7f else 0.3f), radius = joyR * 0.42f, center = center + (if (c != null) joyKnob else Offset.Zero))
            }
        }

        hud.let { _ ->
            // Kiri atas: nama kota + minimap
            Column(Modifier.statusBarsPadding().padding(10.dp)) {
                Text(
                    city.label.uppercase(),
                    style = SaoTypography.itemCaption,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Canvas(
                    Modifier
                        .size(width = 140.dp, height = 105.dp)
                        .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 8.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 8.dp))
                        .clickable { onPlaySound(SaoSfx.CLICK); fullMap = true },
                ) {
                    frame // baca agar minimap ikut bergerak tiap frame
                    drawTownMap(layout, walker, tm, labels = false)
                }
                Spacer(Modifier.height(6.dp))
                QuestTracker(
                    character,
                    width = 180.dp,
                    onGo = { onPlaySound(SaoSfx.CLICK); quests.onGo(it) },
                    onReport = { onPlaySound(SaoSfx.CLICK); quests.onReport(it) },
                    onAbandon = { onPlaySound(SaoSfx.CLICK); quests.onAbandon(it) },
                )
            }

            // Kanan atas: tombol
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pill(Icons.Filled.MonetizationOn, Color(0xFFFFD54F), formatAmount(character.col))
                Pill(Icons.Filled.Diamond, Color(0xFF80DEEA), formatAmount(character.diamond))
                Text(
                    if (runTick >= 0 && walker.running) "LARI ✓" else "LARI",
                    style = SaoTypography.chip,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (walker.running) colors.accent else Color(0xB3000000))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable { onPlaySound(SaoSfx.CLICK); walker.running = !walker.running; runTick++ }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                TopIcon(Icons.Filled.ZoomOut) { camera.zoom = (camera.zoom - 0.2f).coerceIn(FieldCamera.MIN_ZOOM, FieldCamera.MAX_ZOOM) }
                TopIcon(Icons.Filled.ZoomIn) { camera.zoom = (camera.zoom + 0.2f).coerceIn(FieldCamera.MIN_ZOOM, FieldCamera.MAX_ZOOM) }
                TopIcon(Icons.Filled.Map) { onPlaySound(SaoSfx.CLICK); fullMap = true }
                TopIcon(Icons.Filled.Person) { onPlaySound(SaoSfx.CLICK); onOpenStatus() }
                TopIcon(Icons.Filled.Public) { onPlaySound(SaoSfx.CLICK); onOpenMap() }
            }

            // Tombol bicara bila dekat NPC
            val near = layout.npcs.minByOrNull { hypot(it.x - walker.x, it.y - walker.y) }?.takeIf { hypot(it.x - walker.x, it.y - walker.y) < 140f }
            if (near != null && active == null) {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(20.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE6FFD54F))
                        .clickable {
                            onPlaySound(SaoSfx.MENU_OPEN)
                            walker.facingRight = near.x >= walker.x
                            val tab = shopTabOf(near.npc.role)
                            if (tab != null) openShopAt(tab) else active = near.npc
                        }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = Color(0xFF3E2723), modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        (if (near.npc.role in SHOP_ROLES) "MASUK TOKO · " else "BICARA · ") + near.npc.name.uppercase(),
                        style = SaoTypography.chip, color = Color(0xFF3E2723),
                    )
                }
            } else if (active == null) {
                Text(
                    "Geser joystick atau ketuk tujuan · ketuk NPC untuk bicara",
                    style = SaoTypography.itemCaption,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x99000000))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        // Prompt gerbang
        gatePrompt?.let { g ->
            Column(
                Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xF20B1424))
                    .border(1.dp, Color(0xFF81D4FA), RoundedCornerShape(12.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(g.label.uppercase(), style = SaoTypography.chip, color = Color(0xFFFFF59D))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TownButton("PERGI", colors.accent) {
                        gatePrompt = null
                        onPlaySound(SaoSfx.MENU_OPEN)
                        when (g.kind) {
                            GateKind.FIELD -> onLeaveCity()
                            GateKind.COLOSSEUM -> onArena()
                            GateKind.MAP -> onOpenMap()
                        }
                    }
                    TownButton("TETAP DI KOTA", Color.Gray) { onPlaySound(SaoSfx.CLICK); gatePrompt = null }
                }
            }
        }

        // Peta kota lengkap
        if (fullMap) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xB3000000))
                    .pointerInput(Unit) { detectTapGestures { fullMap = false } },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxHeight(0.92f)
                        .aspectRatio(TOWN_W / TOWN_H)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, Color(0xFF8D6E63), RoundedCornerShape(12.dp))
                        .pointerInput(layout) {
                            detectTapGestures { p ->
                                // Ketuk di peta = jalan ke sana
                                val wx = p.x / size.width * TOWN_W
                                val wy = p.y / size.height * TOWN_H
                                val npc = layout.npcs.minByOrNull { hypot(it.x - wx, it.y - wy) }?.takeIf { hypot(it.x - wx, it.y - wy) < 120f }
                                if (npc != null) {
                                    walker.pendingNpc = npc
                                    walker.target = Offset(npc.x + (if (walker.x < npc.x) -70f else 70f), npc.y + 20f)
                                } else {
                                    walker.target = Offset(wx, wy)
                                }
                                onPlaySound(SaoSfx.CLICK)
                                fullMap = false
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        frame
                        drawTownMap(layout, walker, tm, labels = true)
                    }
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC5D4037))
                            .clickable { fullMap = false },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(18.dp)) }
                    Text(
                        "Ketuk lokasi untuk berjalan ke sana",
                        style = SaoTypography.itemCaption,
                        color = Color(0xFF3E2723),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp),
                    )
                }
            }
        }

        // Interior rumah
        inside?.let { hi ->
            val b = layout.buildings[hi]
            val residents = remember(city, hi) { houseResidents(city, hi, homes.indexOf(hi), homes.size, b) }
            val room = when { b.big -> RoomKind.ELDER; b.name == "Gudang" -> RoomKind.WAREHOUSE; else -> RoomKind.HOUSE }
            InteriorScene(
                kind = room,
                title = "${if (room == RoomKind.HOUSE) residents.firstOrNull()?.let { "Rumah " + it.name.substringAfterLast(' ') } ?: b.name else b.name} · ${city.label}",
                residents = residents,
                look = character.look,
                accent = colors.accent,
                playerName = playerName,
                seed = city.ordinal * 100 + hi,
                onTalk = { r -> if (r.quest) npcsFor(city).firstOrNull { it.key == r.key }?.let { onPlaySound(SaoSfx.MENU_OPEN); active = it } },
                onExit = {
                    onPlaySound(SaoSfx.CLICK)
                    active = null
                    val d = homeDoor(hi)
                    walker.x = d.x; walker.y = d.y + 40f; walker.yaw = 0f; walker.yawTarget = 0f
                    walker.homeArmed = false
                    inside = null
                },
                paused = active != null,
            )
        }

        // Dialog NPC
        AnimatedVisibility(
            visible = active != null,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(10.dp),
        ) {
            val npc = active
            if (npc != null) {
                NpcDialog(
                    npc = npc,
                    city = city,
                    character = character,
                    onClose = { onPlaySound(SaoSfx.CLICK); active = null },
                    onOpenShop = { tab -> onPlaySound(SaoSfx.CLICK); active = null; openShopAt(tab) },
                    onClaimQuest = { onPlaySound(SaoSfx.CLICK); onClaimQuest() },
                    onGoArea = { a -> onPlaySound(SaoSfx.MENU_OPEN); onGoArea(a) },
                    onArena = { onPlaySound(SaoSfx.MENU_OPEN); onArena() },
                    onBoss = { onPlaySound(SaoSfx.MENU_OPEN); onBoss() },
                    onOpenMap = { onPlaySound(SaoSfx.CLICK); onOpenMap() },
                    onBuyMount = { id -> onPlaySound(SaoSfx.CLICK); onBuyMount(id) },
                    onSetMount = { id -> onPlaySound(SaoSfx.CLICK); onSetMount(id) },
                    onAdvanceClass = { onPlaySound(SaoSfx.ALERT); onAdvanceClass() },
                    onLeaveCity = { onPlaySound(SaoSfx.MENU_OPEN); active = null; onLeaveCity() },
                    secret = secret,
                    playerName = playerName,
                    quests = quests,
                    pets = pets,
                    onTeleport = { a -> onPlaySound(SaoSfx.ALERT); active = null; onTeleport(a) },
                )
            }
        }
    }
}

@Composable
private fun TownButton(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.25f))
            .border(1.dp, color, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SaoTypography.chip, color = Color.White) }
}

// ---------------------------------------------------------------------------
// Render dunia kota
// ---------------------------------------------------------------------------

private sealed interface TownDrawable { val sortY: Float }
private class BItem(val b: Building) : TownDrawable { override val sortY get() = b.base.bottom }
private class TreeItem(val p: Offset) : TownDrawable { override val sortY get() = p.y }
private class LampItem(val p: Offset) : TownDrawable { override val sortY get() = p.y }
private class NpcItem(val n: TownNpc) : TownDrawable { override val sortY get() = n.y }
private class PlayerItem(override val sortY: Float) : TownDrawable
private class VillagerItem(val v: Villager) : TownDrawable { override val sortY get() = v.y }

/** Warga yang berjalan-jalan di kota (ketuk untuk mengobrol). */
private class Villager(val name: String, val look: AvatarLook, var x: Float, var y: Float, val lines: List<String>) {
    var tx = x
    var ty = y
    var wait = 0f
    var yaw = 0f
    var phase = 0f
    var walking = false
    var say: String? = null
    var sayT = 0f
    var lineI = 0
}

private val VILLAGER_NAMES = listOf("Ana", "Bima", "Cira", "Dodi", "Eris", "Fira", "Galen", "Hira", "Ivan", "Juno", "Kara", "Lio", "Mina", "Nolan", "Oda", "Pia")
private val VILLAGER_LINES = listOf(
    listOf("Cuaca bagus untuk berburu hari ini!", "Katanya ada mini boss di tiap zona."),
    listOf("Roti Sela paling enak se-Aincrad.", "Sudah coba masuk ke rumah-rumah warga?"),
    listOf("Hati-hati di Labirin Kobold…", "Overlord-nya besar sekali!"),
    listOf("Aku sedang menabung untuk beli kuda.", "Kandang di dekat gerbang selatan."),
    listOf("Pandai besi baru dapat bijih Mithril!", "Pedang Kristal itu cantik ya."),
    listOf("Anak-anak suka main di air mancur.", "Hari ini pasar ramai."),
    listOf("Teleport ke kota lain ada di Aula Utama.", "Sylvaria indah saat malam."),
    listOf("Pernah lihat naga? Aku pernah… dalam mimpi.", "Benteng Ironcrest dijaga ketat."),
)

private fun makeVillagers(city: WorldArea, layout: TownLayout): List<Villager> {
    val rnd = kotlin.random.Random(city.ordinal * 31 + 5)
    val out = ArrayList<Villager>()
    var tries = 0
    while (out.size < 10 && tries < 200) {
        tries++
        val p = villagerSpot(rnd)
        if (layout.blocked(p.x, p.y)) continue
        val i = out.size
        val look = AvatarLook(
            Race.entries[rnd.nextInt(Race.entries.size)], CharClass.entries[rnd.nextInt(CharClass.entries.size)],
            if (rnd.nextBoolean()) Gender.MALE else Gender.FEMALE,
            hairColor = rnd.nextInt(8), outfitColor = rnd.nextInt(8), skinTone = rnd.nextInt(4),
            hairStyle = HairStyle.entries[rnd.nextInt(HairStyle.entries.size)],
        )
        out += Villager("Warga " + VILLAGER_NAMES[(i + city.ordinal * 3) % VILLAGER_NAMES.size], look, p.x, p.y, VILLAGER_LINES[(i + city.ordinal) % VILLAGER_LINES.size])
    }
    return out
}

private fun villagerSpot(rnd: kotlin.random.Random): Offset = when (rnd.nextInt(3)) {
    0 -> Offset(260f + rnd.nextFloat() * 1880f, 850f + rnd.nextFloat() * 100f)
    1 -> Offset(1130f + rnd.nextFloat() * 140f, 400f + rnd.nextFloat() * 1300f)
    else -> { val a = rnd.nextFloat() * 6.283f; Offset(1200f + kotlin.math.cos(a) * 200f, 900f + kotlin.math.sin(a) * 200f) }
}
private class CrystalItem(val p: Offset) : TownDrawable { override val sortY get() = p.y + 40f }
private class MonumentItem(val r: Rect) : TownDrawable { override val sortY get() = r.bottom }
private class FlameItem(val p: Offset) : TownDrawable { override val sortY get() = p.y + 40f }
private class WorldTreeItem(val p: Offset) : TownDrawable { override val sortY get() = p.y + 40f }
private class LighthouseItem(val p: Offset) : TownDrawable { override val sortY get() = p.y }

private fun DrawScope.renderTown(
    layout: TownLayout,
    w: TownWalker,
    camera: FieldCamera,
    character: CharacterState,
    playerName: String,
    accent: Color,
    tm: TextMeasurer,
    villagers: List<Villager> = emptyList(),
) {
    val s = camera.effectiveScale
    val tx = w.x
    val ty = w.y - 60f
    if (camera.cx.isNaN()) { camera.cx = tx; camera.cy = ty }
    camera.cx += (tx - camera.cx) * 0.12f
    camera.cy += (ty - camera.cy) * 0.12f
    val halfW = size.width / s / 2f
    val halfH = size.height / s / 2f
    val left = camera.cx - halfW
    val top = camera.cy - halfH
    val t = layout.theme
    withTransform({
        scale(s, s, pivot = Offset.Zero)
        translate(-left, -top)
    }) {
        // Rumput di luar & dalam tembok
        drawRect(t.grass, topLeft = Offset(left - 10f, top - 10f), size = Size(halfW * 2 + 20f, halfH * 2 + 20f))
        drawRect(t.ground, topLeft = Offset(WALL, 300f), size = Size(TOWN_W - WALL * 2, TOWN_H - 300f - WALL))
        // Ubin batu bulat (cobblestone) dengan sorot cahaya
        run {
            val tile = 46f
            val x0 = maxOf(WALL, left - tile); val x1 = minOf(TOWN_W - WALL, left + halfW * 2 + tile)
            val y0 = maxOf(300f, top - tile); val y1 = minOf(TOWN_H - WALL, top + halfH * 2 + tile)
            var yy = (y0 / tile).toInt() * tile
            var rowI = (y0 / tile).toInt()
            while (yy < y1) {
                var xx = (x0 / tile).toInt() * tile + (if (rowI % 2 == 0) 0f else tile / 2)
                while (xx < x1) {
                    val hh = ((xx * 31 + yy * 17).toInt() and 0x7)
                    drawRoundRect(lerp(t.ground, Color.Black, 0.05f + hh * 0.01f), topLeft = Offset(xx + 2f, yy + 2f), size = Size(tile - 4f, tile - 5f), cornerRadius = CornerRadius(12f))
                    drawRoundRect(Color(0x1FFFFFFF), topLeft = Offset(xx + 5f, yy + 4f), size = Size(tile - 16f, 6f), cornerRadius = CornerRadius(3f))
                    xx += tile
                }
                yy += tile; rowI++
            }
        }
        // Jalan utama berbatu
        val road = t.road
        drawRect(road, topLeft = Offset(1110f, 300f), size = Size(180f, TOWN_H - 300f))
        drawRect(road, topLeft = Offset(0f, 830f), size = Size(TOWN_W, 140f))
        drawRect(Color(0x22000000), topLeft = Offset(1110f, 300f), size = Size(6f, TOWN_H - 300f))
        drawRect(Color(0x22000000), topLeft = Offset(1284f, 300f), size = Size(6f, TOWN_H - 300f))
        // Taman berumput di empat penjuru alun-alun
        listOf(Rect(560f, 700f, 1060f, 800f), Rect(1340f, 700f, 1840f, 800f), Rect(560f, 1000f, 1060f, 1100f), Rect(1340f, 1000f, 1840f, 1100f)).forEach {
            drawRoundRect(lerp(t.grass, Color.White, 0.1f), topLeft = it.topLeft, size = it.size, cornerRadius = CornerRadius(20f))
            for (i in 0 until 8) drawCircle(listOf(Color(0xFFF48FB1), Color(0xFFFFF176), Color.White)[i % 3], radius = 6f, center = Offset(it.left + 30f + i * 58f, it.center.y + if (i % 2 == 0) -18f else 18f))
        }
        // Alun-alun bundar + air mancur / kolam Menara Kristal
        drawCircle(lerp(t.road, Color.White, 0.15f), radius = 240f, center = layout.plaza)
        drawCircle(Color(0x22000000), radius = 240f, center = layout.plaza, style = Stroke(width = 6f))
        drawCircle(Color(0x18000000), radius = 170f, center = layout.plaza, style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 14f))))
        if (layout.fortress) {
            drawCircle(Color(0xFF5E5A56), radius = 130f, center = layout.plaza)
            drawCircle(Brush.radialGradient(listOf(Color(0x66FF7A2A), Color.Transparent), center = layout.plaza, radius = 280f), radius = 280f, center = layout.plaza)
        } else if (layout.sylvan) {
            drawCircle(Color(0xFF6FAF4E), radius = 140f, center = layout.plaza)
            for (i in 0 until 8) {
                val a = i * PI_F / 4f
                drawLine(Color(0xFF5B4030), layout.plaza, layout.plaza + Offset(cos(a) * 150f, sin(a) * 80f), strokeWidth = 18f, cap = StrokeCap.Round)
            }
        } else if (layout.starter) {
            // Cahaya kristal di lantai alun-alun
            val glow = 0.85f + sin(w.time * 1.6f) * 0.15f
            drawCircle(Brush.radialGradient(listOf(Color(0x557FE7FF), Color.Transparent), center = layout.plaza, radius = 300f * glow), radius = 300f * glow, center = layout.plaza)
            drawOval(Color(0xFFE8E4DC), topLeft = layout.plaza - Offset(135f, 70f), size = Size(270f, 140f))
            drawOval(Brush.radialGradient(listOf(Color(0xFF9FE9F5), Color(0xFF3FB6C8), Color(0xFF1E6F86)), center = layout.plaza, radius = 125f), topLeft = layout.plaza - Offset(122f, 60f), size = Size(244f, 120f))
            for (i in 0 until 3) {
                val p = ((w.time * 0.5f + i / 3f) % 1f)
                drawOval(Color.White.copy(alpha = 0.35f * (1f - p)), topLeft = layout.plaza - Offset(60f + p * 55f, 28f + p * 26f), size = Size(120f + p * 110f, 56f + p * 52f), style = Stroke(width = 3f))
            }
        } else {
            drawCircle(Color(0xFF9E9E9E), radius = 92f, center = layout.plaza)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF81D4FA), Color(0xFF0288D1)), center = layout.plaza, radius = 80f), radius = 78f, center = layout.plaza)
            for (i in 0 until 3) {
                val p = ((w.time * 0.6f + i / 3f) % 1f)
                drawCircle(Color.White.copy(alpha = 0.4f * (1f - p)), radius = 20f + p * 55f, center = layout.plaza, style = Stroke(width = 3f))
            }
            drawCircle(Color(0xFFBDBDBD), radius = 16f, center = layout.plaza - Offset(0f, 10f))
        }
        // Air kanal + jembatan
        layout.water.forEach { r ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0277BD)), startY = r.top, endY = r.bottom), topLeft = r.topLeft, size = r.size)
            drawRect(Color(0x55FFFFFF), topLeft = Offset(r.left + 6f, r.top), size = Size(4f, r.height))
            val sh = (sin(w.time * 2f) + 1f) / 2f
            drawRect(Color.White.copy(alpha = 0.12f + sh * 0.1f), topLeft = Offset(r.left + r.width * 0.4f, r.top), size = Size(r.width * 0.15f, r.height))
        }
        layout.bridges.forEach { b ->
            drawRect(Color(0xFF8D6E63), topLeft = b.topLeft, size = b.size)
            var yy = b.top
            while (yy < b.bottom) { drawLine(Color(0xFF5D4037), Offset(b.left, yy), Offset(b.right, yy), strokeWidth = 3f); yy += 18f }
            drawRect(Color(0xFF4E342E), topLeft = b.topLeft, size = Size(b.width, 6f))
            drawRect(Color(0xFF4E342E), topLeft = Offset(b.left, b.bottom - 6f), size = Size(b.width, 6f))
        }
        // Tembok kota + menara
        val wallC = lerp(t.wall, Color.Gray, 0.5f)
        drawRect(wallC, topLeft = Offset(0f, 300f - WALL), size = Size(TOWN_W, WALL))
        drawRect(wallC, topLeft = Offset(0f, TOWN_H - WALL), size = Size(TOWN_W, WALL))
        drawRect(wallC, topLeft = Offset(0f, 300f - WALL), size = Size(WALL, TOWN_H - 300f + WALL))
        drawRect(wallC, topLeft = Offset(TOWN_W - WALL, 300f - WALL), size = Size(WALL, TOWN_H - 300f + WALL))
        // Tembok 3D: sisi atas terang, muka depan bata, gerigi benteng
        drawRect(Brush.verticalGradient(listOf(lerp(wallC, Color.White, 0.25f), wallC), startY = 300f - WALL, endY = 300f), topLeft = Offset(0f, 300f - WALL), size = Size(TOWN_W, WALL))
        drawRect(Brush.verticalGradient(listOf(lerp(wallC, Color.White, 0.2f), lerp(wallC, Color.Black, 0.25f)), startY = TOWN_H - WALL, endY = TOWN_H), topLeft = Offset(0f, TOWN_H - WALL), size = Size(TOWN_W, WALL))
        var bx = 0f
        while (bx < TOWN_W) {
            drawRect(lerp(wallC, Color.White, 0.15f), topLeft = Offset(bx, TOWN_H - WALL - 22f), size = Size(30f, 22f))
            drawRect(lerp(wallC, Color.Black, 0.3f), topLeft = Offset(bx + 30f, TOWN_H - WALL - 18f), size = Size(6f, 18f))
            drawRect(lerp(wallC, Color.White, 0.15f), topLeft = Offset(bx, 300f - WALL - 22f), size = Size(30f, 22f))
            bx += 60f
        }
        var by = 300f
        while (by < TOWN_H - WALL) {
            drawLine(Color(0x22000000), Offset(0f, by), Offset(WALL, by), strokeWidth = 2f)
            drawLine(Color(0x22000000), Offset(TOWN_W - WALL, by), Offset(TOWN_W, by), strokeWidth = 2f)
            by += 30f
        }
        layout.gates.forEach { g -> drawRect(t.road, topLeft = g.rect.topLeft, size = g.rect.size) }
        listOf(Offset(0f, 210f), Offset(TOWN_W - 140f, 210f), Offset(0f, TOWN_H - 140f), Offset(TOWN_W - 140f, TOWN_H - 140f)).forEach { o ->
            drawRect(lerp(wallC, Color.Black, 0.15f), topLeft = o, size = Size(140f, 140f))
            drawRect(lerp(t.roofs[0], Color.Black, 0.2f), topLeft = o + Offset(10f, -40f), size = Size(120f, 50f))
        }

        // Objek urut kedalaman
        val items = ArrayList<TownDrawable>(64)
        layout.buildings.forEach { items += BItem(it) }
        layout.trees.forEach { items += TreeItem(it) }
        layout.lamps.forEach { items += LampItem(it) }
        layout.npcs.forEach { items += NpcItem(it) }
        items += PlayerItem(w.y)
        villagers.forEach { items += VillagerItem(it) }
        if (layout.starter) items += CrystalItem(layout.plaza)
        if (layout.fortress) items += FlameItem(layout.plaza)
        if (layout.sylvan) items += WorldTreeItem(layout.plaza)
        if (layout.port) items += LighthouseItem(layout.lighthouse)
        layout.monument?.let { items += MonumentItem(it) }
        items.sortBy { it.sortY }
        w.target?.let { tg ->
            val pulse = (w.time * 2f) % 1f
            drawOval(accent.copy(alpha = 1f - pulse), topLeft = Offset(tg.x - 20f - pulse * 14f, tg.y - 8f - pulse * 5f), size = Size(40f + pulse * 28f, 16f + pulse * 10f), style = Stroke(width = 3f))
        }
        items.forEach { d ->
            when (d) {
                is BItem -> drawBuilding(d.b, tm, s)
                is TreeItem -> drawTownTree(d.p, w.time)
                is LampItem -> drawLamp(d.p, w.time)
                is NpcItem -> if (d.n.npc.role in SHOP_ROLES) {
                    // Penjual di dalam: tampilkan pintu bercahaya saja
                    val pulse = (sin(w.time * 3f) + 1f) / 2f
                    drawOval(Color(0xFFFFE082).copy(alpha = 0.25f + pulse * 0.3f), topLeft = Offset(d.n.x - 40f, d.n.y - 16f), size = Size(80f, 32f))
                } else {
                    val n = d.n
                    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(n.x - 26f, n.y - 7f), size = Size(52f, 14f))
                    drawAvatarAt(
                        n.npc.look, accent, Offset(n.x, n.y), PLAYER_HEIGHT,
                        AvatarPose(bob = sin(w.time * 2.4f + n.x) * 1.1f, blink = (w.time + n.x * 0.01f) % 4f > 3.85f, yaw = kotlin.math.atan2(w.x - n.x, 160f), pitch = 0.35f),
                        facing = if (n.x > w.x) -1f else 1f,
                    )
                    val bounce = sin(w.time * 4f) * 5f
                    val quest = n.npc.role == NpcRole.QUEST
                    val markY = n.y - PLAYER_HEIGHT - 26f + bounce
                    drawCircle(if (quest && character.questReady) Color(0xFF66BB6A) else Color(0xFFFFD54F), radius = 18f, center = Offset(n.x, markY))
                    drawCircle(Color(0xFF3E2723), radius = 18f, center = Offset(n.x, markY), style = Stroke(width = 2.5f))
                    val mark = if (quest && character.questReady) "?" else n.sign
                    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(mark), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (16f / s).sp, color = Color(0xFF3E2723)))
                    drawText(l, topLeft = Offset(n.x - l.size.width / 2f, markY - l.size.height / 2f))
                    tag(tm, n.npc.name, n.npc.role.title, n.x, n.y + 6f, s)
                }
                is PlayerItem -> drawTownPlayer(w, character, playerName, accent, tm, s)
                is VillagerItem -> {
                    val v = d.v
                    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(v.x - 24f, v.y - 7f), size = Size(48f, 14f))
                    drawAvatarAt(v.look, accent, Offset(v.x, v.y), PLAYER_HEIGHT * 0.95f,
                        AvatarPose(walkPhase = v.phase, isWalking = v.walking, bob = if (v.walking) 0f else sin(w.time * 2.2f + v.x) * 1.1f, blink = (w.time + v.x * 0.01f) % 4f > 3.85f, yaw = v.yaw, pitch = 0.35f),
                        facing = if (sin(v.yaw) < 0f) -1f else 1f)
                    v.say?.let { text ->
                        val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(text), TextStyle(fontFamily = Rajdhani, fontSize = (11f / s).sp, color = Color(0xFF2B1D14)), constraints = androidx.compose.ui.unit.Constraints(maxWidth = (220f * s).toInt().coerceAtLeast(1)))
                        val bw = l.size.width + 20f; val bh = l.size.height + 12f
                        val by = v.y - PLAYER_HEIGHT - 50f - bh
                        drawRoundRect(Color(0xF2FFF8E1), topLeft = Offset(v.x - bw / 2f, by), size = Size(bw, bh), cornerRadius = CornerRadius(12f))
                        drawRoundRect(Color(0xFF5D4037), topLeft = Offset(v.x - bw / 2f, by), size = Size(bw, bh), cornerRadius = CornerRadius(12f), style = Stroke(2f))
                        drawText(l, topLeft = Offset(v.x - bw / 2f + 10f, by + 6f))
                    }
                }
                is CrystalItem -> drawCrystalTower(d.p, w.time)
                is MonumentItem -> drawMonument(d.r, w.time)
                is FlameItem -> drawEternalFlame(d.p, w.time)
                is WorldTreeItem -> drawWorldTree(d.p, w.time)
                is LighthouseItem -> drawLighthouse(d.p, w.time)
            }
        }
    }
    // Pencahayaan global: sinar matahari hangat dari kiri atas, bayangan sejuk di kanan bawah (semua kota)
    drawRect(Brush.linearGradient(listOf(Color(0x2EFFD180), Color.Transparent, Color(0x223F6FB5)), start = Offset(0f, 0f), end = Offset(size.width, size.height)))
    // Kabut kedalaman tipis di bagian atas layar (jauh)
    drawRect(Brush.verticalGradient(listOf(Color(0x33E3F2FD), Color.Transparent), startY = 0f, endY = size.height * 0.35f))
    // Vignette
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color(0x44000000)), center = center, radius = size.maxDimension * 0.75f))
}

private fun DrawScope.drawTownPlayer(w: TownWalker, character: CharacterState, playerName: String, accent: Color, tm: TextMeasurer, s: Float) {
    val mount = character.mountDef
    val dir = if (w.facing < 0f) -1f else 1f
    val pose = AvatarPose(
        walkPhase = w.phase,
        isWalking = w.walking && mount == null,
        bob = if (w.walking) 0f else sin(w.time * 2.6f) * 1.1f,
        blink = w.time % 3.6f > 3.45f,
        mounted = mount != null,
        yaw = w.yaw,
        pitch = 0.35f,
    )
    var headY = w.y - PLAYER_HEIGHT
    if (mount == null) {
        drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(w.x - 26f, w.y - 7f), size = Size(52f, 14f))
        drawAvatarAt(character.look, accent, Offset(w.x, w.y), PLAYER_HEIGHT, pose, w.facing)
    } else {
        val saddle = w.y - mount.kind.saddleHeight()
        val bounce = if (w.walking) abs(sin(w.phase)) * 4f else 0f
        drawMountedAt(mount.kind, character.look, accent, Offset(w.x, w.y), mount.kind.saddleHeight(), PLAYER_HEIGHT, w.yaw, w.phase, w.walking, w.time, pose)
        headY = saddle - PLAYER_HEIGHT * 0.47f
    }
    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(playerName), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (12f / s).sp, color = Color.White))
    val ty = headY - 30f
    drawRoundRect(Color(0x99000000), topLeft = Offset(w.x - l.size.width / 2f - 8f, ty), size = Size(l.size.width + 16f, l.size.height.toFloat()), cornerRadius = CornerRadius(10f))
    drawText(l, topLeft = Offset(w.x - l.size.width / 2f, ty))
}

private fun DrawScope.tag(tm: TextMeasurer, name: String, role: String, x: Float, y: Float, s: Float) {
    val a = tm.measure(com.aincrad.launcher.ui.i18n.tr(name), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (11f / s).sp, color = Color(0xFFFFF59D)))
    val b = tm.measure(com.aincrad.launcher.ui.i18n.tr(role), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = (9f / s).sp, color = Color.White))
    val tw = maxOf(a.size.width, b.size.width) + 16f
    drawRoundRect(Color(0xB3000000), topLeft = Offset(x - tw / 2f, y), size = Size(tw, (a.size.height + b.size.height).toFloat() + 4f), cornerRadius = CornerRadius(10f))
    drawText(a, topLeft = Offset(x - a.size.width / 2f, y + 1f))
    drawText(b, topLeft = Offset(x - b.size.width / 2f, y + a.size.height))
}

private fun DrawScope.drawBuilding(b: Building, tm: TextMeasurer, s: Float) {
    // Proyeksi miring 3D: depan + sisi kanan (lebih gelap) + atap dua bidang + bayangan jatuh
    val r = b.base
    val front = r.bottom
    val wallTop = front - b.wallH
    val side = minOf(70f, r.width * 0.22f)        // kedalaman sisi kanan (ke belakang-atas)
    val lift = side * 0.55f
    val dark = lerp(b.wall, Color.Black, 0.35f)
    // Bayangan jatuh (matahari dari kiri atas)
    drawPath(Path().apply {
        moveTo(r.left + 10f, front); lineTo(r.right + side, front - lift); lineTo(r.right + side + 70f, front - lift + 40f); lineTo(r.left + 80f, front + 42f); close()
    }, Brush.verticalGradient(listOf(Color(0x55000000), Color(0x00000000)), startY = front - lift, endY = front + 42f))
    // Sisi kanan dinding
    drawPath(Path().apply {
        moveTo(r.right, front); lineTo(r.right + side, front - lift); lineTo(r.right + side, wallTop - lift); lineTo(r.right, wallTop); close()
    }, Brush.horizontalGradient(listOf(dark, lerp(dark, Color.Black, 0.2f)), startX = r.right, endX = r.right + side))
    // Dinding depan: plester + fondasi batu
    drawRect(Brush.verticalGradient(listOf(lerp(b.wall, Color.White, 0.12f), b.wall, lerp(b.wall, Color.Black, 0.15f)), startY = wallTop, endY = front), topLeft = Offset(r.left, wallTop), size = Size(r.width, b.wallH))
    val baseH = b.wallH * 0.16f
    drawRect(Color(0xFF8A8278), topLeft = Offset(r.left - 4f, front - baseH), size = Size(r.width + 8f, baseH))
    var sx = r.left
    var row = 0
    while (sx < r.right) {
        drawRoundRect(Color(0xFF9E968A), topLeft = Offset(sx + 2f, front - baseH + 3f), size = Size(34f, baseH * 0.42f), cornerRadius = CornerRadius(4f))
        drawRoundRect(Color(0xFF948C80), topLeft = Offset(sx + 19f, front - baseH * 0.5f + 1f), size = Size(34f, baseH * 0.42f), cornerRadius = CornerRadius(4f))
        sx += 36f; row++
    }
    // Rangka kayu (gaya Tudor) dengan bayangan
    val beam = Color(0xFF5D4037)
    drawLine(beam, Offset(r.left, wallTop + 6f), Offset(r.right, wallTop + 6f), strokeWidth = 10f)
    drawLine(beam, Offset(r.left, wallTop + b.wallH * 0.44f), Offset(r.right, wallTop + b.wallH * 0.44f), strokeWidth = 7f)
    var px = r.left
    while (px <= r.right + 1f) {
        drawLine(Color(0x33000000), Offset(px + 4f, wallTop), Offset(px + 4f, front - baseH), strokeWidth = 6f)
        drawLine(beam, Offset(px, wallTop), Offset(px, front - baseH), strokeWidth = 6f)
        px += r.width / 4f
    }
    // Jendela 3D: kusen, kaca bercahaya, ambang
    for (i in 0 until 3) {
        if (i == 1 && !b.big) continue
        val ww = r.width * 0.15f; val wh = b.wallH * 0.22f
        val wx = r.left + r.width * (0.12f + i * 0.3f) + r.width * 0.005f
        val wy = wallTop + b.wallH * 0.13f
        drawRoundRect(Color(0x55000000), topLeft = Offset(wx + 4f, wy + 4f), size = Size(ww, wh), cornerRadius = CornerRadius(ww / 2f, ww / 2f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFFFC266)), startY = wy, endY = wy + wh), topLeft = Offset(wx, wy), size = Size(ww, wh), cornerRadius = CornerRadius(ww / 2f, ww / 2f))
        drawLine(beam, Offset(wx + ww / 2f, wy), Offset(wx + ww / 2f, wy + wh), strokeWidth = 3f)
        drawLine(beam, Offset(wx, wy + wh * 0.55f), Offset(wx + ww, wy + wh * 0.55f), strokeWidth = 3f)
        drawRoundRect(beam, topLeft = Offset(wx, wy), size = Size(ww, wh), cornerRadius = CornerRadius(ww / 2f, ww / 2f), style = Stroke(5f))
        drawRect(Color(0xFFBCAAA4), topLeft = Offset(wx - 6f, wy + wh), size = Size(ww + 12f, 6f))
        // Pot bunga
        drawRect(Color(0xFF8D4F3A), topLeft = Offset(wx - 2f, wy + wh + 6f), size = Size(ww + 4f, 9f))
        for (f in 0 until 3) drawCircle(listOf(Color(0xFFE57373), Color(0xFFFFF176), Color(0xFFBA68C8))[f], radius = 4f, center = Offset(wx + ww * (0.2f + f * 0.3f), wy + wh + 4f))
    }
    // Pintu berbingkai batu + anak tangga
    val dw = r.width * 0.2f
    val dh = b.wallH * 0.48f
    val dx = r.center.x - dw / 2f
    drawRoundRect(Color(0xFF9E968A), topLeft = Offset(dx - 8f, front - dh - 8f), size = Size(dw + 16f, dh + 8f), cornerRadius = CornerRadius(dw / 2f + 8f, dw / 2f + 8f))
    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF6D4C41), Color(0xFF3E2723)), startX = dx, endX = dx + dw), topLeft = Offset(dx, front - dh), size = Size(dw, dh), cornerRadius = CornerRadius(dw / 2f, dw / 2f))
    var pl = dx + dw / 4f
    while (pl < dx + dw) { drawLine(Color(0x33000000), Offset(pl, front - dh + 10f), Offset(pl, front), strokeWidth = 2f); pl += dw / 4f }
    drawCircle(Color(0xFFFFC94A), radius = 4.5f, center = Offset(dx + dw * 0.78f, front - dh * 0.45f))
    drawRect(Color(0xFFB0A898), topLeft = Offset(dx - 14f, front), size = Size(dw + 28f, 8f))
    drawRect(Color(0xFFC8C0B0), topLeft = Offset(dx - 8f, front + 8f), size = Size(dw + 16f, 7f))
    // Atap: bidang depan, bidang sisi (pelana), bubungan, lisplang
    val roofDepth = r.height * 0.9f + 40f
    val ridgeY = wallTop - roofDepth
    val ov = 20f
    val roofFront = Path().apply {
        moveTo(r.left - ov, wallTop + 8f); lineTo(r.right + ov, wallTop + 8f)
        lineTo(r.right - 6f, ridgeY); lineTo(r.left + 12f, ridgeY); close()
    }
    val roofSide = Path().apply {
        moveTo(r.right + ov, wallTop + 8f); lineTo(r.right + side + ov * 0.6f, wallTop - lift + 8f)
        lineTo(r.right + side - 6f, ridgeY - lift); lineTo(r.right - 6f, ridgeY); close()
    }
    // Bayangan di bawah lisplang
    drawRect(Color(0x44000000), topLeft = Offset(r.left, wallTop + 8f), size = Size(r.width, 12f))
    drawPath(roofSide, Brush.horizontalGradient(listOf(lerp(b.roof, Color.Black, 0.35f), lerp(b.roof, Color.Black, 0.5f)), startX = r.right, endX = r.right + side))
    drawPath(roofFront, Brush.verticalGradient(listOf(lerp(b.roof, Color.Black, 0.25f), b.roof, lerp(b.roof, Color.White, 0.2f)), startY = ridgeY, endY = wallTop + 8f))
    // Genteng: baris sisik
    var ry = ridgeY + 14f
    var k = 0
    while (ry < wallTop + 4f) {
        val f = (ry - ridgeY) / (wallTop + 8f - ridgeY)
        val lx = r.left + 12f - (ov + 12f) * f
        val rx = r.right - 6f + (ov + 6f) * f
        drawLine(Color(0x33000000), Offset(lx, ry), Offset(rx, ry), strokeWidth = 3f)
        var tx = lx + (if (k % 2 == 0) 0f else 14f)
        while (tx < rx) { drawArc(Color(0x22FFFFFF), 0f, 180f, false, topLeft = Offset(tx, ry - 8f), size = Size(28f, 14f), style = Stroke(2f)); tx += 28f }
        ry += 17f; k++
    }
    drawLine(lerp(b.roof, Color.Black, 0.45f), Offset(r.left + 12f, ridgeY), Offset(r.right + side - 6f, ridgeY - lift), strokeWidth = 7f, cap = StrokeCap.Round)
    drawPath(roofFront, Color(0x88261A1E), style = Stroke(width = 3f))
    drawLine(Color(0xFF4E342E), Offset(r.left - ov, wallTop + 8f), Offset(r.right + ov, wallTop + 8f), strokeWidth = 6f)
    // Cerobong + asap
    if (!b.big) {
        val cx0 = r.left + r.width * 0.72f
        val cTop = ridgeY + roofDepth * 0.25f - 46f
        drawRect(Color(0xFF8D6E63), topLeft = Offset(cx0, cTop), size = Size(26f, 50f))
        drawRect(lerp(Color(0xFF8D6E63), Color.Black, 0.3f), topLeft = Offset(cx0 + 26f, cTop + 4f), size = Size(8f, 46f))
        drawRect(Color(0xFF5D4037), topLeft = Offset(cx0 - 4f, cTop - 6f), size = Size(34f, 8f))
        val t0 = (System.nanoTime() / 1e9f)
        for (i in 0 until 3) {
            val p = (t0 * 0.3f + i / 3f) % 1f
            drawCircle(Color.White.copy(alpha = 0.35f * (1f - p)), radius = 8f + p * 14f, center = Offset(cx0 + 13f + p * 20f, cTop - 10f - p * 70f))
        }
    }
    if (b.big) {
        // Menara kembar 3D (silinder) dengan atap kerucut
        listOf(r.left + 20f, r.right - 80f).forEach { tx ->
            val tTop = ridgeY - 120f
            drawRect(Brush.horizontalGradient(listOf(lerp(b.wall, Color.White, 0.1f), lerp(b.wall, Color.Gray, 0.3f), lerp(b.wall, Color.Black, 0.35f)), startX = tx, endX = tx + 60f), topLeft = Offset(tx, tTop), size = Size(60f, roofDepth + 120f))
            for (i in 0 until 3) drawRoundRect(Color(0xFF3E2723), topLeft = Offset(tx + 24f, tTop + 30f + i * 50f), size = Size(12f, 24f), cornerRadius = CornerRadius(6f))
            drawPath(Path().apply { moveTo(tx - 12f, tTop); lineTo(tx + 30f, tTop - 100f); lineTo(tx + 72f, tTop); close() },
                Brush.horizontalGradient(listOf(lerp(b.roof, Color.White, 0.15f), b.roof, lerp(b.roof, Color.Black, 0.4f)), startX = tx - 12f, endX = tx + 72f))
            drawLine(Color(0xFF5D4037), Offset(tx + 30f, tTop - 100f), Offset(tx + 30f, tTop - 140f), strokeWidth = 3f)
            drawPath(Path().apply { moveTo(tx + 30f, tTop - 140f); lineTo(tx + 58f, tTop - 130f); lineTo(tx + 30f, tTop - 120f); close() }, Color(0xFFE53935))
        }
        if (b.name == "Katedral") {
            val rc = Offset(r.center.x, wallTop + b.wallH * 0.22f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE6A8), Color(0xFF8F7BFF), Color(0xFF3B2F8F)), center = rc, radius = 38f), radius = 36f, center = rc)
            for (i in 0 until 8) {
                val a = i * PI_F / 4f
                drawLine(Color(0xFF5D4037), rc, rc + Offset(cos(a) * 36f, sin(a) * 36f), strokeWidth = 3f)
            }
            drawCircle(Color(0xFF5D4037), radius = 36f, center = rc, style = Stroke(5f))
        }
    }
    // Papan nama
    b.sign?.let { raw ->
        val label = when (raw) {
            "SMITH" -> "⚒ PANDAI BESI"
            "POTION" -> "⚗ TOKO RAMUAN"
            "MARKET" -> "$ PASAR & BANK"
            "QUEST" -> "! BALAI TETUA"
            "STABLE" -> "♞ KANDANG"
            else -> raw
        }
        val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(label), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (10f / s).sp, color = Color(0xFFFFF8E1)))
        val sx = r.center.x - l.size.width / 2f - 10f
        val sy = wallTop - 12f
        drawRoundRect(Color(0xFF4E342E), topLeft = Offset(sx, sy - l.size.height), size = Size(l.size.width + 20f, l.size.height + 6f), cornerRadius = CornerRadius(6f))
        drawText(l, topLeft = Offset(sx + 10f, sy - l.size.height + 3f))
    }
}

/** Menara Kristal (landmark Kota Awal): alas marmer bertingkat, batang meruncing, kristal melayang + serpihan mengorbit. */
private fun DrawScope.drawCrystalTower(c: Offset, time: Float) {
    val marble = Color(0xFFE8E4DC)
    val marbleDark = Color(0xFFB9B2A6)
    val gold = Color(0xFFD9B65C)
    // Alas bertingkat
    drawRect(Brush.horizontalGradient(listOf(marble, marbleDark), startX = c.x - 80f, endX = c.x + 80f), topLeft = Offset(c.x - 80f, c.y - 40f), size = Size(160f, 58f))
    drawOval(Color.White, topLeft = Offset(c.x - 80f, c.y - 60f), size = Size(160f, 40f))
    drawRect(Brush.horizontalGradient(listOf(marble, marbleDark), startX = c.x - 58f, endX = c.x + 58f), topLeft = Offset(c.x - 58f, c.y - 92f), size = Size(116f, 52f))
    drawOval(Color(0xFFF7F4EE), topLeft = Offset(c.x - 58f, c.y - 108f), size = Size(116f, 30f))
    // Batang meruncing
    val shaft = Path().apply {
        moveTo(c.x - 36f, c.y - 94f); lineTo(c.x + 36f, c.y - 94f)
        lineTo(c.x + 22f, c.y - 400f); lineTo(c.x - 22f, c.y - 400f); close()
    }
    drawPath(shaft, Brush.horizontalGradient(listOf(Color.White, marble, marbleDark), startX = c.x - 36f, endX = c.x + 36f))
    listOf(170f, 290f).forEach { y -> drawRect(gold, topLeft = Offset(c.x - 34f + y * 0.04f, c.y - y - 5f), size = Size(68f - y * 0.08f, 10f)) }
    // Mahkota + taring kecil
    drawOval(gold, topLeft = Offset(c.x - 36f, c.y - 410f), size = Size(72f, 20f))
    for (i in -2..2) {
        val sx = c.x + i * 14f
        drawPath(Path().apply { moveTo(sx - 5f, c.y - 404f); lineTo(sx, c.y - 432f - (2 - abs(i)) * 8f); lineTo(sx + 5f, c.y - 404f); close() }, marble)
    }
    // Kristal melayang
    val cy = c.y - 505f + sin(time * 1.5f) * 9f
    val glow = 0.85f + sin(time * 2.2f) * 0.15f
    drawCircle(Brush.radialGradient(listOf(Color(0x887FE7FF), Color(0x337FE7FF), Color.Transparent), center = Offset(c.x, cy), radius = 230f * glow), radius = 230f * glow, center = Offset(c.x, cy))
    // Sinar ke langit
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x337FE7FF)), startY = cy - 420f, endY = cy), topLeft = Offset(c.x - 14f, cy - 420f), size = Size(28f, 420f))
    fun gem(x: Float, y: Float, w: Float, up: Float, down: Float, a: Float) {
        drawPath(Path().apply { moveTo(x, y - up); lineTo(x + w, y); lineTo(x, y + down); lineTo(x - w, y); close() },
            Brush.verticalGradient(listOf(Color(0xFFE6FBFF), Color(0xFF7FE7FF), Color(0xFF3A8FD9)), startY = y - up, endY = y + down), alpha = a)
        drawPath(Path().apply { moveTo(x, y - up); lineTo(x + w, y); lineTo(x, y + down); close() }, Color(0x553A5FD9), alpha = a)
        drawLine(Color.White.copy(alpha = 0.8f * a), Offset(x - w * 0.5f, y - up * 0.45f), Offset(x - w * 0.15f, y - up * 0.85f), strokeWidth = 3f)
    }
    for (i in 0 until 6) {
        val ang = time * 0.6f + i * PI_F / 3f
        if (sin(ang) < 0f) gem(c.x + cos(ang) * 125f, cy + 40f + sin(ang) * 32f, 12f, 30f, 16f, 0.7f)
    }
    gem(c.x, cy, 46f, 118f, 58f, 1f)
    for (i in 0 until 6) {
        val ang = time * 0.6f + i * PI_F / 3f
        if (sin(ang) >= 0f) gem(c.x + cos(ang) * 125f, cy + 40f + sin(ang) * 32f, 12f, 30f, 16f, 1f)
    }
}

/** Api Abadi Ironcrest: obelisk besi dengan api di puncak. */
private fun DrawScope.drawEternalFlame(c: Offset, time: Float) {
    drawRect(Brush.horizontalGradient(listOf(Color(0xFF8A847C), Color(0xFF4A4642)), startX = c.x - 90f, endX = c.x + 90f), topLeft = Offset(c.x - 90f, c.y - 50f), size = Size(180f, 70f))
    drawOval(Color(0xFF9E978D), topLeft = Offset(c.x - 90f, c.y - 70f), size = Size(180f, 40f))
    drawPath(Path().apply { moveTo(c.x - 40f, c.y - 60f); lineTo(c.x + 40f, c.y - 60f); lineTo(c.x + 18f, c.y - 330f); lineTo(c.x - 18f, c.y - 330f); close() },
        Brush.horizontalGradient(listOf(Color(0xFF6E6A66), Color(0xFF2E2B28)), startX = c.x - 40f, endX = c.x + 40f))
    drawOval(Color(0xFF3A3632), topLeft = Offset(c.x - 50f, c.y - 350f), size = Size(100f, 34f))
    val f = 0.85f + sin(time * 9f) * 0.15f
    drawCircle(Brush.radialGradient(listOf(Color(0x99FF7A2A), Color.Transparent), center = Offset(c.x, c.y - 400f), radius = 220f * f), radius = 220f * f, center = Offset(c.x, c.y - 400f))
    for (i in 0 until 5) {
        val ph = time * 3f + i * 1.3f
        val h = 90f + sin(ph) * 20f + i * 10f
        val x = c.x + (i - 2) * 12f + sin(ph * 1.7f) * 6f
        drawPath(Path().apply { moveTo(x - 24f, c.y - 340f); quadraticTo(x - 14f, c.y - 340f - h * 0.6f, x, c.y - 340f - h); quadraticTo(x + 14f, c.y - 340f - h * 0.6f, x + 24f, c.y - 340f); close() },
            Brush.verticalGradient(listOf(Color(0xFFFFF176), Color(0xFFFF7A2A), Color(0xCCB71C1C)), startY = c.y - 340f - h, endY = c.y - 340f))
    }
}

/** Pohon Dunia Sylvaria: batang raksasa, tajuk berlapis, kunang-kunang. */
private fun DrawScope.drawWorldTree(c: Offset, time: Float) {
    drawOval(Color(0x44000000), topLeft = Offset(c.x - 170f, c.y - 30f), size = Size(340f, 70f))
    drawPath(Path().apply {
        moveTo(c.x - 90f, c.y + 20f); quadraticTo(c.x - 40f, c.y - 120f, c.x - 50f, c.y - 330f)
        lineTo(c.x + 50f, c.y - 330f); quadraticTo(c.x + 40f, c.y - 120f, c.x + 90f, c.y + 20f); close()
    }, Brush.horizontalGradient(listOf(Color(0xFF8D6E63), Color(0xFF4E342E)), startX = c.x - 90f, endX = c.x + 90f))
    val sway = sin(time * 0.6f) * 4f
    listOf(Triple(-150f, -380f, 140f), Triple(150f, -390f, 140f), Triple(0f, -470f, 170f), Triple(-80f, -540f, 120f), Triple(90f, -545f, 120f), Triple(0f, -620f, 110f)).forEachIndexed { i, (dx, dy, r) ->
        drawCircle(if (i % 2 == 0) Color(0xFF2E7D32) else Color(0xFF388E3C), radius = r, center = Offset(c.x + dx + sway, c.y + dy))
        drawCircle(Color(0xFF66BB6A).copy(alpha = 0.6f), radius = r * 0.45f, center = Offset(c.x + dx - r * 0.3f + sway, c.y + dy - r * 0.3f))
    }
    for (i in 0 until 14) {
        val a = time * 0.4f + i * 0.9f
        val p = Offset(c.x + cos(a) * (120f + i * 9f), c.y - 300f + sin(a * 1.3f) * 160f)
        val b = (sin(time * 3f + i) + 1f) / 2f
        drawCircle(Color(0xFFDFFF8F).copy(alpha = 0.3f + b * 0.6f), radius = 5f + b * 3f, center = p)
    }
}

/** Mercusuar Pelabuhan Marisa di pulau batu kecil. */
private fun DrawScope.drawLighthouse(p: Offset, time: Float) {
    drawOval(Color(0xFF7B7266), topLeft = Offset(p.x - 70f, p.y - 30f), size = Size(140f, 60f))
    drawPath(Path().apply { moveTo(p.x - 36f, p.y - 10f); lineTo(p.x + 36f, p.y - 10f); lineTo(p.x + 22f, p.y - 300f); lineTo(p.x - 22f, p.y - 300f); close() }, Color.White)
    for (i in 0 until 3) drawRect(Color(0xFFC62828), topLeft = Offset(p.x - 33f + i * 4f, p.y - 70f - i * 90f), size = Size(66f - i * 8f, 34f))
    drawRect(Color(0xFF263238), topLeft = Offset(p.x - 28f, p.y - 350f), size = Size(56f, 50f))
    drawRect(Color(0xFFFFF59D), topLeft = Offset(p.x - 20f, p.y - 344f), size = Size(40f, 38f))
    drawPath(Path().apply { moveTo(p.x - 34f, p.y - 350f); lineTo(p.x, p.y - 390f); lineTo(p.x + 34f, p.y - 350f); close() }, Color(0xFFC62828))
    val a = time * 1.4f
    val dx = cos(a) * 420f
    drawPath(Path().apply { moveTo(p.x, p.y - 325f); lineTo(p.x + dx, p.y - 380f); lineTo(p.x + dx, p.y - 270f); close() },
        Brush.horizontalGradient(listOf(Color(0x66FFF59D), Color.Transparent), startX = p.x, endX = p.x + dx))
}

/** Monumen Kehidupan: batu hitam berisi nama pemain; nama yang dicoret bercahaya merah. */
private fun DrawScope.drawMonument(r: Rect, time: Float) {
    drawRect(Color(0x33000000), topLeft = Offset(r.left + 10f, r.bottom - 8f), size = Size(r.width, 16f))
    drawRect(Color(0xFFE8E4DC), topLeft = Offset(r.left - 10f, r.bottom - 18f), size = Size(r.width + 20f, 18f))
    val top = r.bottom - 120f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2D34), Color(0xFF15171C)), startY = top, endY = r.bottom - 18f), topLeft = Offset(r.left, top), size = Size(r.width, 102f))
    for (row in 0 until 7) {
        for (col in 0 until 4) {
            val x = r.left + 10f + col * 26f
            val y = top + 12f + row * 13f
            val struck = ((row * 7 + col * 3) % 5) == 0
            drawLine(Color(0xFF9AA0A8).copy(alpha = 0.55f), Offset(x, y), Offset(x + 18f, y), strokeWidth = 2f)
            if (struck) drawLine(Color(0xFFFF3B3B).copy(alpha = 0.6f + sin(time * 3f + row) * 0.3f), Offset(x - 2f, y), Offset(x + 20f, y), strokeWidth = 3f)
        }
    }
    drawRect(Color(0x55FFFFFF), topLeft = Offset(r.left, top), size = Size(r.width, 3f))
}

private fun DrawScope.drawTownTree(p: Offset, time: Float) {
    val sway = sin(time * 0.8f + p.x * 0.01f) * 2.5f
    drawOval(Brush.radialGradient(listOf(Color(0x55000000), Color.Transparent), center = Offset(p.x + 20f, p.y), radius = 70f), topLeft = Offset(p.x - 40f, p.y - 14f), size = Size(120f, 30f))
    drawRect(Brush.horizontalGradient(listOf(Color(0xFFA1887F), Color(0xFF6D4C41), Color(0xFF3E2723)), startX = p.x - 9f, endX = p.x + 9f), topLeft = Offset(p.x - 9f, p.y - 78f), size = Size(18f, 80f))
    // Kanopi berlapis dengan cahaya dari kiri atas
    listOf(Triple(Offset(10f, -96f), 40f, 0f), Triple(Offset(-18f, -108f), 36f, 0.1f), Triple(Offset(14f, -128f), 34f, 0.2f), Triple(Offset(-8f, -140f), 30f, 0.3f)).forEach { (o, rad, l) ->
        val c = Offset(p.x + o.x + sway, p.y + o.y)
        drawCircle(Brush.radialGradient(listOf(lerp(Color(0xFF8BC34A), Color.White, l * 0.4f), Color(0xFF43A047), Color(0xFF1B5E20)), center = c - Offset(rad * 0.4f, rad * 0.4f), radius = rad * 1.4f), radius = rad, center = c)
    }
    drawCircle(Color.White.copy(alpha = 0.18f), radius = 10f, center = Offset(p.x - 22f + sway, p.y - 150f))
}

private fun DrawScope.drawLamp(p: Offset, time: Float) {
    drawLine(Color(0xFF37474F), p, p - Offset(0f, 110f), strokeWidth = 7f, cap = StrokeCap.Round)
    val f = 0.85f + sin(time * 6f + p.x) * 0.15f
    drawCircle(Color(0x44FFE082), radius = 36f * f, center = p - Offset(0f, 118f))
    drawCircle(Color(0xFFFFE082), radius = 10f, center = p - Offset(0f, 118f))
}

/** Peta kota gaya perkamen (dipakai minimap & peta penuh). */
private fun DrawScope.drawTownMap(layout: TownLayout, w: TownWalker, tm: TextMeasurer, labels: Boolean) {
    val k = minOf(size.width / TOWN_W, size.height / TOWN_H)
    val ox = (size.width - TOWN_W * k) / 2f
    val oy = (size.height - TOWN_H * k) / 2f
    fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
    drawRect(Brush.radialGradient(listOf(Color(0xFFF3E5C0), Color(0xFFD9C394)), center = center, radius = size.maxDimension))
    drawRect(Color(0xFFB8A27A), topLeft = p(0f, 300f - WALL), size = Size(TOWN_W * k, (TOWN_H - 300f + WALL) * k), style = Stroke(width = WALL * k))
    drawRect(Color(0xFFCBB68D), topLeft = p(1110f, 300f), size = Size(180f * k, (TOWN_H - 300f) * k))
    drawRect(Color(0xFFCBB68D), topLeft = p(0f, 830f), size = Size(TOWN_W * k, 140f * k))
    drawCircle(Color(0xFFCBB68D), radius = 240f * k, center = p(layout.plaza.x, layout.plaza.y))
    drawCircle(Color(0xFF64B5F6), radius = (if (layout.starter) 120f else 80f) * k, center = p(layout.plaza.x, layout.plaza.y))
    if (layout.starter) {
        val c = p(layout.plaza.x, layout.plaza.y)
        val d = maxOf(5f, 50f * k)
        drawPath(Path().apply { moveTo(c.x, c.y - d * 1.6f); lineTo(c.x + d, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d, c.y); close() }, Color(0xFF26C6DA))
        layout.monument?.let { m -> drawRect(Color(0xFF212121), topLeft = p(m.left, m.top), size = Size(m.width * k, m.height * k)) }
    }
    layout.water.forEach { drawRect(Color(0xFF64B5F6), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
    layout.bridges.forEach { drawRect(Color(0xFF8D6E63), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
    layout.trees.forEach { drawCircle(Color(0xFF558B2F), radius = maxOf(2f, 26f * k), center = p(it.x, it.y - 30f)) }
    layout.buildings.forEach { b ->
        drawRect(Color(0xFF5D4037), topLeft = p(b.base.left, b.base.top), size = Size(b.base.width * k, b.base.height * k))
        drawRect(Color(0xFF3E2723), topLeft = p(b.base.left, b.base.top), size = Size(b.base.width * k, b.base.height * k), style = Stroke(width = 1.5f))
        if (labels) {
            val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(b.name), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF3E2723)))
            val c = p(b.base.center.x, b.base.bottom)
            drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y + 2f))
        }
    }
    layout.npcs.forEach { n ->
        val c = p(n.x, n.y)
        val r = if (labels) 9f else 4f
        drawRoundRect(Color(0xFFFFD54F), topLeft = c - Offset(r, r), size = Size(r * 2, r * 2), cornerRadius = CornerRadius(3f))
        drawRoundRect(Color(0xFF3E2723), topLeft = c - Offset(r, r), size = Size(r * 2, r * 2), cornerRadius = CornerRadius(3f), style = Stroke(1.5f))
        if (labels) {
            val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(n.npc.role.title), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = Color(0xFF4E342E)))
            drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y + r + 1f))
        }
    }
    layout.gates.forEach { g ->
        val c = p(g.rect.center.x, g.rect.center.y)
        drawCircle(Color(0xFF7E57C2), radius = if (labels) 10f else 4f, center = c)
        if (labels) {
            val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(g.label), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFF6A1B9A)))
            val tx = (c.x - l.size.width / 2f).coerceIn(4f, size.width - l.size.width - 4f)
            val tyy = (c.y - 24f).coerceIn(4f, size.height - 20f)
            drawText(l, topLeft = Offset(tx, tyy))
        }
    }
    val me = p(w.x, w.y)
    drawCircle(Color.White, radius = if (labels) 9f else 5f, center = me)
    drawCircle(Color(0xFFE53935), radius = if (labels) 6f else 3.5f, center = me)
    w.target?.let { t -> drawLine(Color(0xFF43A047), me, p(t.x, t.y), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))) }
}


/** Penghuni rumah: warga biasa + pemberi quest yang tinggal di dalam. */
private fun houseResidents(city: WorldArea, buildingIdx: Int, homeIdx: Int, homeCount: Int, b: Building): List<Resident> {
    val rnd = kotlin.random.Random(city.ordinal * 97 + buildingIdx)
    val out = ArrayList<Resident>()
    fun look(seed: Int) = AvatarLook(
        Race.entries[seed % Race.entries.size], CharClass.entries[(seed / 3) % CharClass.entries.size],
        if (seed % 2 == 0) Gender.FEMALE else Gender.MALE,
        hairColor = seed % 8, outfitColor = (seed * 3) % 8, skinTone = seed % 4,
        hairStyle = HairStyle.entries[seed % HairStyle.entries.size],
    )
    // Pemberi quest dalam ruangan (dibagi rata ke rumah-rumah)
    val indoor = com.aincrad.launcher.domain.model.SideQuests.givers.filter { it.city == city.name && it.indoor }
    indoor.forEachIndexed { j, g ->
        if (homeCount > 0 && j % homeCount == homeIdx) {
            val npc = npcsFor(city).firstOrNull { it.key == g.key }
            out += Resident(g.name, g.title, npc?.look ?: look(g.name.length + j), 520f + out.size * 360f, 560f, quest = true, key = g.key)
        }
    }
    val (name, lines) = when {
        b.big -> "Juru Tulis Pel" to listOf("Selamat datang di ${b.name}.", "Kristal Teleport ada di depan aula ini.", "Catatan sejarah Aincrad tersimpan di rak-rak ini.")
        b.name == "Gudang" -> "Penjaga Gudang Bo" to listOf("Jangan ambil apa pun tanpa izin!", "Peti-peti ini untuk festival panen.", "Ada tikus? Ah, cuma bayangan.")
        else -> listOf("Bu Rani", "Pak Tomo", "Kakek Jun", "Mbak Lusi", "Mas Dimas", "Nona Elin")[rnd.nextInt(6)] to listOf(
            listOf("Selamat datang di rumah kami!", "Duduklah dekat perapian, hangat lho.", "Hati-hati kalau keluar kota malam-malam."),
            listOf("Anakku ingin jadi pendekar sepertimu.", "Roti di meja itu masih hangat.", "Sudah mampir ke toko ramuan?"),
            listOf("Dulu aku juga petualang… sampai lututku kena panah.", "Lukisan itu pemandangan Floor 1.", "Dengar-dengar ada boss di Labirin Kobold."),
        )[rnd.nextInt(3)]
    }
    out += Resident(name, if (b.big) "Juru Tulis" else "Warga", look(buildingIdx * 7 + city.ordinal + 3), if (out.isEmpty()) 700f else 760f, 640f + rnd.nextFloat() * 60f, lines)
    if (b.sign == null && b.name != "Gudang" && rnd.nextBoolean()) {
        out += Resident("Si Kecil " + listOf("Pipo", "Lala", "Riri", "Tino")[rnd.nextInt(4)], "Anak", look(buildingIdx * 13 + 1), 560f, 780f, listOf("Kakak petualang ya? Keren!", "Aku mau ikut berburu slime!", "Jangan bilang ibu aku main pedang kayu."))
    }
    return out
}
