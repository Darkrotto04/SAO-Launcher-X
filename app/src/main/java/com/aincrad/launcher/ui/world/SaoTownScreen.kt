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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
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
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.aincrad.launcher.ui.world.field.drawSaveAltar
import com.aincrad.launcher.ui.world.field.drawMount
import com.aincrad.launcher.ui.world.field.drawRiderLeg
import com.aincrad.launcher.ui.world.field.saddleHeight
import com.aincrad.launcher.ui.world.field.riderHeight
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Tata letak kota (unit dunia)
// ---------------------------------------------------------------------------

/** Ukuran kota aktif (berubah per kota). Inti kota lama 2400×1800 digeser ke tengah kota yang diperluas. */
private var TOWN_W = 2400f
private var TOWN_H = 1800f
private const val CORE_W = 2400f
private const val CORE_H = 1800f

/** Ukuran kota diperluas: 4× luas kota lama (Ironcrest 6×). */
private fun citySize(city: WorldArea): Pair<Float, Float> = when (city) {
    WorldArea.FORTRESS -> 5880f to 4400f
    WorldArea.ARCHOS -> ARCHOS_W to ARCHOS_H
    else -> 4800f to 3600f
}
/** Geser inti kota lama ke tengah kota baru (Archos dirancang utuh, tanpa geser). */
private fun cityOffset(city: WorldArea): Offset = if (city == WorldArea.ARCHOS) Offset.Zero else citySize(city).let { (w, h) -> Offset((w - CORE_W) / 2f, (h - CORE_H) / 2f) }

/** Archos Citadel (Floor 3): kota besar pertama, 7200 × 5600. */
private const val ARCHOS_W = 7200f
private const val ARCHOS_H = 5600f
/** Kanal cincin Alun-alun Agung: jari-jari luar & lebar air. */
private const val CANAL_RX = 900f
private const val CANAL_RY = 600f
private const val CANAL_W = 110f
/** Arena latihan (pagar kayu) di distrik selatan. */
private const val RING_RX = 520f
private const val RING_RY = 320f
/** Altar save point kota (koordinat kota diperluas). */
internal fun townAltarAt(city: WorldArea): Offset = com.aincrad.launcher.ui.world.field.FieldRegions.townAltar(city) + cityOffset(city)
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
    val style: BStyle = BStyle.TIMBER,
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

private enum class BStyle { TIMBER, STONE, TREEHOUSE }

private enum class TreeKind { OAK, PALM, PINE }

private enum class WallStyle { STONE, PALISADE, FORTRESS }

/** Properti dekorasi kota; [solid] = radius tabrakan (0 = bisa dilewati). */
private enum class PropKind(val solid: Float) {
    SHIP(0f), BOAT(0f), CRATES(34f), BARRELS(28f), STALL(46f), NETS(26f), ANCHOR(0f),
    DUMMY(22f), WEAPON_RACK(30f), ANVIL(30f), MINE(70f), TOWER(46f), BANNER(10f),
    MUSHROOM(0f), FLOWERS(0f), ROCK(26f), LOG(30f), MOONSTONE(18f), WELL(40f),
    /** Altar save point (cahaya naik). */
    SAVE_ALTAR(40f),
    FOUNTAIN(95f), QUEST_BOARD(34f), BENCH(38f), STATUE(40f), COLOSSEUM(430f), HEDGE(48f),
    /** Distrik modern: pot tanaman, halte, kios kecil, tiang bendera, papan iklan. */
    PLANTER(30f), KIOSK(46f), FLAGPOLE(14f), BILLBOARD(40f), CART(40f),
    /** Archos Citadel. */
    CELESTIAL(130f), SPIRE(70f), CASTLE(0f), WATERFALL(0f), AIRSHIP(90f), WIZARD_TOWER(120f), MANA_CRYSTAL(80f),
    FORGE(70f), PET_PEN(0f), GOLD_STATUE(40f), CATAPULT(50f), TENT(60f), CLOCK_TOWER(70f), COLONNADE(0f),
    LAUNCHPAD(0f), MAILBOX(18f), PALISADE_BACK(0f), PALISADE_FRONT(0f), TEMPLE_SPIRE(50f), DOME(0f),
}

private data class Prop(val kind: PropKind, val p: Offset, val flip: Boolean = false)

private class TownLayout(val city: WorldArea) {
    val theme = townTheme(city)
    /** Kota Awal (desain paket 3D): Menara Kristal, distrik kanal, Katedral & Monumen Kehidupan. */
    val starter = city == WorldArea.TOWN
    /** Pelabuhan Marisa: kota pantai, dermaga, kapal, pasar ikan, mercusuar. */
    val port = city == WorldArea.PORT
    /** Benteng Ironcrest: benteng berlapis, parit lava, Api Abadi, tambang & Sarang Naga. */
    val fortress = city == WorldArea.FORTRESS
    /** Desa Sylvaria: desa elf di hutan, Pohon Dunia, sungai, rumah pohon. */
    val sylvan = city == WorldArea.SYLVARIA
    /** Kota Urbus (Floor 2): kota batu pasir di dalam bukit meja, menara batu merah, kandang banteng. */
    val urbus = city == WorldArea.URBUS
    /** Archos Citadel (Floor 3): kota besar 5 distrik. */
    val archos = city == WorldArea.ARCHOS
    val landmark = starter || fortress || sylvan || urbus

    /** Archos: tebing teras utara, tangga, area padat (kastel), posisi NPC layanan, pusat arena latihan. */
    val cliffs = ArrayList<Rect>()
    val stairs = ArrayList<Rect>()
    val solidRects = ArrayList<Rect>()
    var terrace: Rect? = null; private set
    var ringCenter = Offset.Zero; private set
    val archosSpots = LinkedHashMap<NpcRole, Pair<Offset, String>>()

    /** Titik di kanal cincin Alun-alun Agung (bukan di jembatan). */
    fun inCanal(x: Float, y: Float): Boolean {
        if (!archos) return false
        val dx = x - plaza.x; val dy = y - plaza.y
        val e = (dx / CANAL_RX) * (dx / CANAL_RX) + (dy / CANAL_RY) * (dy / CANAL_RY)
        if (e > 1f) return false
        val ei = (dx / (CANAL_RX - CANAL_W)) * (dx / (CANAL_RX - CANAL_W)) + (dy / (CANAL_RY - CANAL_W)) * (dy / (CANAL_RY - CANAL_W))
        if (ei < 1f) return false
        return abs(dx) >= 125f && abs(dy) >= 85f
    }

    var plaza = Offset(1200f, 900f); private set
    var plazaR = 240f; private set
    var spawn = Offset(1200f, TOWN_H - 220f); private set
    var lighthouse = Offset(2230f, 1640f); private set
    var monument: Rect? = null; private set
    var tiles = true; private set
    var wallStyle = WallStyle.STONE; private set
    /** Sisi timur terbuka ke laut (tanpa tembok). */
    var openEast = false; private set

    val roads = ArrayList<Rect>()
    val rings = ArrayList<Pair<Offset, Float>>()
    val parks = ArrayList<Rect>()
    val water = ArrayList<Rect>()
    val sea = ArrayList<Rect>()
    val lava = ArrayList<Rect>()
    val sand = ArrayList<Rect>()
    val bridges = ArrayList<Rect>()
    /** Daratan di atas air yang bisa dipijak (pulau batu, dek). */
    val islands = ArrayList<Rect>()
    val props = ArrayList<Prop>()
    val trees = mutableListOf<Offset>()
    var treeKind = TreeKind.OAK; private set
    val palms = mutableListOf<Offset>()
    val lamps = mutableListOf<Offset>()
    val walkSpots = ArrayList<Offset>()
    val buildings: List<Building>
    val gates: List<Gate>
    val npcs: List<TownNpc>

    /** Jalan distrik (bertrotoar), titik penyeberangan, plaza kecil. */
    val avenues = ArrayList<Rect>()
    val crossings = ArrayList<Rect>()
    val miniPlazas = ArrayList<Offset>()

    /** Rumah walikota & papan quest & Colosseum dalam kota. */
    var mayorDoor = Offset.Zero; private set
    var boardAt = Offset.Zero; private set
    var plaza2 = Offset.Zero; private set
    var colosseumAt = Offset.Zero; private set

    init {
        TOWN_W = CORE_W; TOWN_H = CORE_H
        spawn = Offset(1200f, CORE_H - 220f)
        val r = theme.roofs
        val bl = ArrayList<Building>()
        val gl = ArrayList<Gate>()
        var guard = Offset(1330f, 1580f)
        var guide = Offset(1105f, 1095f)
        var cls = Offset(1295f, 1095f)
        var teleport = Offset(1200f, 380f)
        var sideSpots = listOf(Offset(1000f, 745f), Offset(1400f, 1060f), Offset(1400f, 745f), Offset(1000f, 1060f))
        when (city) {
            WorldArea.PORT -> {
                // ---------------- Pelabuhan Marisa ----------------
                openEast = true
                plaza = Offset(890f, 1040f); plazaR = 200f
                spawn = Offset(890f, 1590f)
                sea += Rect(1800f, 300f, TOWN_W + 400f, TOWN_H + 200f)
                sea += Rect(1500f, TOWN_H - WALL, TOWN_W + 400f, TOWN_H + 200f)
                sand += Rect(1640f, 300f, 1800f, TOWN_H - WALL)
                islands += Rect(2110f, 370f, 2310f, 560f)
                lighthouse = Offset(2215f, 500f)
                bridges += Rect(1780f, 535f, 2180f, 600f)
                bridges += Rect(1780f, 990f, 2280f, 1060f)
                bridges += Rect(1780f, 1390f, 2140f, 1450f)
                roads += Rect(0f, 980f, 1800f, 1100f)
                roads += Rect(820f, 300f, 960f, TOWN_H)
                roads += Rect(1540f, 180f, 1660f, TOWN_H - WALL)
                parks += Rect(380f, 820f, 760f, 940f)
                parks += Rect(380f, 1140f, 760f, 1200f)
                bl += Building("Balai Pelabuhan", Rect(600f, 320f, 1180f, 500f), 200f, r[0], theme.wall, big = true)
                bl += Building("Balai Tetua", Rect(220f, 560f, 480f, 720f), 150f, r[1], theme.wall, "QUEST")
                bl += Building("Pasar Ikan & Bank", Rect(1200f, 640f, 1480f, 800f), 150f, r[2], theme.wall, "MARKET")
                bl += Building("Galangan Kapal", Rect(1180f, 1240f, 1460f, 1400f), 130f, Color(0xFF5D4037), theme.wall, "SMITH")
                bl += Building("Toko Ramuan", Rect(300f, 1240f, 560f, 1400f), 130f, r[1], theme.wall, "POTION")
                bl += Building("Kandang", Rect(300f, 1460f, 560f, 1600f), 100f, Color(0xFF8D6E63), Color(0xFFD7B98E), "STABLE")
                bl += Building("Rumah", Rect(130f, 190f, 340f, 350f), 120f, r[2], theme.wall)
                bl += Building("Rumah", Rect(1220f, 190f, 1440f, 350f), 120f, r[1], theme.wall)
                bl += Building("Rumah", Rect(1000f, 1460f, 1180f, 1600f), 110f, r[0], theme.wall)
                bl += Building("Gudang", Rect(1230f, 1480f, 1500f, 1640f), 110f, Color(0xFF6D4C41), Color(0xFFCBB89A))
                props += Prop(PropKind.SHIP, Offset(2020f, 800f))
                props += Prop(PropKind.SHIP, Offset(2060f, 1250f), flip = true)
                props += Prop(PropKind.BOAT, Offset(1900f, 690f))
                props += Prop(PropKind.BOAT, Offset(1930f, 1560f), flip = true)
                props += Prop(PropKind.BOAT, Offset(2230f, 1150f))
                props += Prop(PropKind.STALL, Offset(1040f, 900f))
                props += Prop(PropKind.STALL, Offset(1170f, 900f), flip = true)
                props += Prop(PropKind.STALL, Offset(1300f, 900f))
                props += Prop(PropKind.CRATES, Offset(1720f, 700f))
                props += Prop(PropKind.CRATES, Offset(1720f, 1180f))
                props += Prop(PropKind.CRATES, Offset(1600f, 1520f))
                props += Prop(PropKind.BARRELS, Offset(1720f, 1260f))
                props += Prop(PropKind.BARRELS, Offset(1720f, 880f))
                props += Prop(PropKind.NETS, Offset(1700f, 1600f))
                props += Prop(PropKind.NETS, Offset(1710f, 460f))
                props += Prop(PropKind.WELL, Offset(420f, 1060f))
                treeKind = TreeKind.PALM
                listOf(Offset(1700f, 400f), Offset(1720f, 1340f), Offset(1700f, 790f), Offset(1590f, 1660f), Offset(250f, 900f), Offset(700f, 1220f), Offset(260f, 1180f), Offset(1500f, 560f), Offset(1500f, 1180f), Offset(560f, 800f))
                    .forEach { trees += it }
                var lx = 160f
                while (lx < 1780f) { if (abs(lx - 890f) > 260f) { lamps += Offset(lx, 968f); lamps += Offset(lx, 1112f) }; lx += 240f }
                lamps += Offset(2170f, 1000f); lamps += Offset(2120f, 1400f)
                gl += Gate(GateKind.FIELD, "Gerbang Selatan → Field", Rect(820f, TOWN_H - WALL - 30f, 960f, TOWN_H))
                gl += Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 980f, WALL + 30f, 1100f))
                gl += Gate(GateKind.COLOSSEUM, "Gerbang Utara → Colosseum", Rect(1540f, 180f, 1660f, 330f))
                guard = Offset(1070f, 1650f)
                guide = Offset(780f, 1250f); cls = Offset(1000f, 1250f)
                teleport = Offset(890f, 590f)
                sideSpots = listOf(Offset(600f, 1050f), Offset(1250f, 1150f), Offset(640f, 700f), Offset(1560f, 1300f))
            }
            WorldArea.SYLVARIA -> {
                // ---------------- Desa Sylvaria ----------------
                tiles = false
                wallStyle = WallStyle.PALISADE
                plaza = Offset(1100f, 900f); plazaR = 250f
                spawn = Offset(1100f, 1600f)
                water += Rect(1600f, 300f, 1680f, TOWN_H - WALL)
                water += Rect(1600f, TOWN_H - WALL, 1680f, TOWN_H)
                bridges += Rect(1580f, 520f, 1700f, 600f)
                bridges += Rect(1580f, 860f, 1700f, 940f)
                bridges += Rect(1580f, 1200f, 1700f, 1280f)
                bridges += Rect(1580f, 1520f, 1700f, 1600f)
                rings += plaza to 340f
                roads += Rect(1040f, 1220f, 1160f, TOWN_H)
                roads += Rect(0f, 850f, 770f, 950f)
                roads += Rect(1430f, 860f, TOWN_W, 940f)
                roads += Rect(1040f, 300f, 1160f, 580f)
                roads += Rect(420f, 620f, 480f, 850f)
                roads += Rect(420f, 950f, 480f, 1160f)
                roads += Rect(1900f, 620f, 1960f, 860f)
                roads += Rect(1900f, 940f, 1960f, 1460f)
                bl += Building("Aula Elder", Rect(850f, 320f, 1350f, 500f), 190f, r[0], theme.wall, big = true)
                bl += Building("Balai Tetua", Rect(320f, 470f, 580f, 620f), 140f, r[2], theme.wall, "QUEST")
                bl += Building("Pasar & Bank", Rect(1800f, 470f, 2060f, 620f), 140f, r[1], theme.wall, "MARKET")
                bl += Building("Pandai Besi", Rect(320f, 1160f, 580f, 1300f), 130f, Color(0xFF5D4037), theme.wall, "SMITH")
                bl += Building("Toko Ramuan", Rect(1800f, 1160f, 2060f, 1300f), 130f, r[2], theme.wall, "POTION")
                bl += Building("Kandang", Rect(1800f, 1470f, 2060f, 1600f), 100f, Color(0xFF8D6E63), Color(0xFFD7B98E), "STABLE")
                bl += Building("Rumah", Rect(150f, 320f, 300f, 440f), 90f, r[1], theme.wall, style = BStyle.TREEHOUSE)
                bl += Building("Rumah", Rect(620f, 330f, 770f, 450f), 90f, r[2], theme.wall, style = BStyle.TREEHOUSE)
                bl += Building("Rumah", Rect(2080f, 320f, 2230f, 440f), 90f, r[0], theme.wall, style = BStyle.TREEHOUSE)
                bl += Building("Rumah", Rect(150f, 1460f, 300f, 1580f), 90f, r[0], theme.wall, style = BStyle.TREEHOUSE)
                bl += Building("Rumah", Rect(620f, 1460f, 770f, 1580f), 90f, r[1], theme.wall, style = BStyle.TREEHOUSE)
                bl += Building("Gudang", Rect(1300f, 1460f, 1500f, 1600f), 100f, Color(0xFF6D4C41), theme.wall)
                for (i in 0 until 6) {
                    val a = i * PI_F / 3f + PI_F / 6f
                    props += Prop(PropKind.MOONSTONE, plaza + Offset(cos(a) * 300f, sin(a) * 190f))
                }
                val rndM = kotlin.random.Random(11)
                repeat(26) {
                    val p = Offset(WALL + 60f + rndM.nextFloat() * (TOWN_W - WALL * 2 - 120f), 360f + rndM.nextFloat() * (TOWN_H - 480f - WALL))
                    props += Prop(if (it % 3 == 0) PropKind.FLOWERS else PropKind.MUSHROOM, p)
                }
                props += Prop(PropKind.LOG, Offset(760f, 1140f))
                props += Prop(PropKind.ROCK, Offset(1450f, 1080f))
                props += Prop(PropKind.ROCK, Offset(250f, 760f))
                val rnd = kotlin.random.Random(7)
                repeat(90) {
                    val p = Offset(WALL + 40f + rnd.nextFloat() * (TOWN_W - WALL * 2 - 80f), 340f + rnd.nextFloat() * (TOWN_H - 440f - WALL))
                    trees += p
                }
                gl += Gate(GateKind.FIELD, "Gerbang Selatan → Field", Rect(1040f, TOWN_H - WALL - 30f, 1160f, TOWN_H))
                gl += Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 850f, WALL + 30f, 950f))
                gl += Gate(GateKind.COLOSSEUM, "Gerbang Timur → Colosseum", Rect(TOWN_W - WALL - 30f, 860f, TOWN_W, 940f))
                guard = Offset(1230f, 1600f)
                guide = Offset(930f, 1200f); cls = Offset(1270f, 1200f)
                teleport = Offset(1100f, 580f)
                sideSpots = listOf(Offset(700f, 760f), Offset(1480f, 700f), Offset(760f, 1300f), Offset(1460f, 1180f))
            }
            WorldArea.FORTRESS -> {
                // ---------------- Benteng Ironcrest ----------------
                wallStyle = WallStyle.FORTRESS
                plaza = Offset(1200f, 1000f); plazaR = 240f
                spawn = Offset(1200f, 1600f)
                lava += Rect(560f, 600f, 1840f, 660f)
                lava += Rect(1880f, 600f, 1940f, 1400f)
                bridges += Rect(1130f, 580f, 1270f, 680f)
                bridges += Rect(1860f, 880f, 1960f, 990f)
                roads += Rect(1110f, 660f, 1290f, TOWN_H)
                roads += Rect(0f, 880f, TOWN_W, 990f)
                roads += Rect(560f, 540f, 1840f, 600f)
                parks += Rect(240f, 1100f, 640f, 1380f) // lapangan latihan (tanah)
                bl += Building("Benteng Utama", Rect(800f, 320f, 1600f, 540f), 220f, r[1], theme.wall, big = true, style = BStyle.STONE)
                bl += Building("Balai Tetua", Rect(250f, 680f, 520f, 840f), 150f, r[0], theme.wall, "QUEST", style = BStyle.STONE)
                bl += Building("Pandai Besi", Rect(1420f, 1100f, 1700f, 1270f), 140f, Color(0xFF3E2723), theme.wall, "SMITH", style = BStyle.STONE)
                bl += Building("Toko Ramuan", Rect(700f, 1100f, 960f, 1270f), 130f, r[2], theme.wall, "POTION", style = BStyle.STONE)
                bl += Building("Pasar & Bank", Rect(1990f, 1060f, 2250f, 1220f), 150f, r[0], theme.wall, "MARKET", style = BStyle.STONE)
                bl += Building("Kandang", Rect(1480f, 1460f, 1740f, 1600f), 100f, Color(0xFF5D4037), Color(0xFFB59B7A), "STABLE")
                bl += Building("Sarang Naga", Rect(1880f, 1440f, 2250f, 1620f), 150f, Color(0xFF8E1B1B), Color(0xFF6E6A66), "DRAGON", style = BStyle.STONE)
                bl += Building("Rumah", Rect(130f, 330f, 360f, 480f), 120f, r[1], theme.wall, style = BStyle.STONE)
                bl += Building("Rumah", Rect(250f, 1460f, 480f, 1600f), 110f, r[2], theme.wall, style = BStyle.STONE)
                bl += Building("Rumah", Rect(720f, 1460f, 950f, 1600f), 110f, r[0], theme.wall, style = BStyle.STONE)
                bl += Building("Gudang", Rect(1990f, 700f, 2240f, 840f), 110f, Color(0xFF4E342E), theme.wall, style = BStyle.STONE)
                props += Prop(PropKind.MINE, Offset(2120f, 520f))
                props += Prop(PropKind.CRATES, Offset(1990f, 600f))
                props += Prop(PropKind.TOWER, Offset(250f, 560f))
                props += Prop(PropKind.TOWER, Offset(2150f, 1360f))
                props += Prop(PropKind.DUMMY, Offset(330f, 1200f))
                props += Prop(PropKind.DUMMY, Offset(450f, 1230f))
                props += Prop(PropKind.DUMMY, Offset(570f, 1200f))
                props += Prop(PropKind.WEAPON_RACK, Offset(440f, 1350f))
                props += Prop(PropKind.ANVIL, Offset(1760f, 1180f))
                props += Prop(PropKind.ANVIL, Offset(1770f, 1290f))
                props += Prop(PropKind.BARRELS, Offset(1360f, 1300f))
                props += Prop(PropKind.BANNER, Offset(760f, 560f))
                props += Prop(PropKind.BANNER, Offset(1640f, 560f))
                props += Prop(PropKind.BANNER, Offset(1060f, 870f))
                props += Prop(PropKind.BANNER, Offset(1340f, 870f))
                props += Prop(PropKind.ROCK, Offset(640f, 1400f))
                treeKind = TreeKind.PINE
                listOf(Offset(560f, 420f), Offset(660f, 470f), Offset(1700f, 420f), Offset(1780f, 470f), Offset(160f, 1050f), Offset(2240f, 1320f), Offset(1020f, 1650f), Offset(1380f, 1650f))
                    .forEach { trees += it }
                listOf(Offset(1060f, 760f), Offset(1340f, 760f), Offset(980f, 1250f), Offset(1420f, 1400f), Offset(600f, 940f), Offset(1800f, 940f), Offset(700f, 560f), Offset(1700f, 560f))
                    .forEach { lamps += it }
                gl += Gate(GateKind.FIELD, "Gerbang Selatan → Field", Rect(1110f, TOWN_H - WALL - 30f, 1290f, TOWN_H))
                gl += Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 880f, WALL + 30f, 990f))
                gl += Gate(GateKind.COLOSSEUM, "Gerbang Timur → Colosseum", Rect(TOWN_W - WALL - 30f, 880f, TOWN_W, 990f))
                guard = Offset(1350f, 1580f)
                guide = Offset(1090f, 1290f); cls = Offset(1310f, 1290f)
                teleport = Offset(1200f, 570f)
                sideSpots = listOf(Offset(700f, 800f), Offset(1560f, 800f), Offset(860f, 1380f), Offset(1600f, 1380f))
            }
            WorldArea.URBUS -> {
                // ---------------- Kota Urbus (Floor 2) ----------------
                plaza = Offset(1200f, 960f); plazaR = 250f
                spawn = Offset(1200f, 1600f)
                rings += plaza to 330f
                roads += Rect(1120f, 300f, 1280f, TOWN_H)
                roads += Rect(0f, 900f, TOWN_W, 1020f)
                roads += Rect(400f, 790f, 480f, 900f)
                roads += Rect(1920f, 790f, 2000f, 900f)
                sand += Rect(WALL + 10f, 320f, 760f, 600f)
                sand += Rect(1640f, 320f, TOWN_W - WALL - 10f, 600f)
                sand += Rect(620f, 1100f, 1060f, 1360f)
                sand += Rect(1340f, 1100f, 1780f, 1360f)
                bl += Building("Balai Meja Batu", Rect(820f, 320f, 1580f, 560f), 240f, r[0], theme.wall, big = true, style = BStyle.STONE)
                bl += Building("Balai Tetua", Rect(260f, 620f, 540f, 790f), 150f, r[1], theme.wall, "QUEST", style = BStyle.STONE)
                bl += Building("Pasar & Bank", Rect(1860f, 620f, 2140f, 790f), 150f, r[2], theme.wall, "MARKET", style = BStyle.STONE)
                bl += Building("Pandai Besi", Rect(260f, 1120f, 540f, 1290f), 140f, Color(0xFF4E2A1A), theme.wall, "SMITH", style = BStyle.STONE)
                bl += Building("Toko Ramuan", Rect(1860f, 1120f, 2140f, 1290f), 130f, r[1], theme.wall, "POTION", style = BStyle.STONE)
                bl += Building("Kandang Banteng", Rect(1560f, 1440f, 1840f, 1600f), 110f, Color(0xFF8D5A3B), Color(0xFFE0C29A), "STABLE")
                bl += Building("Rumah", Rect(150f, 330f, 380f, 480f), 120f, r[2], theme.wall, style = BStyle.STONE)
                bl += Building("Rumah", Rect(2020f, 330f, 2250f, 480f), 120f, r[0], theme.wall, style = BStyle.STONE)
                bl += Building("Rumah", Rect(600f, 1440f, 820f, 1600f), 110f, r[0], theme.wall, style = BStyle.STONE)
                bl += Building("Gudang", Rect(150f, 1440f, 380f, 1600f), 110f, Color(0xFF6D4C41), theme.wall, style = BStyle.STONE)
                props += Prop(PropKind.STATUE, plaza)
                listOf(Offset(560f, 380f), Offset(720f, 850f), Offset(1700f, 400f), Offset(1840f, 540f), Offset(700f, 1300f), Offset(1700f, 1320f), Offset(2200f, 1000f), Offset(200f, 1060f))
                    .forEach { props += Prop(PropKind.ROCK, it) }
                props += Prop(PropKind.STALL, Offset(1000f, 1100f))
                props += Prop(PropKind.STALL, Offset(1400f, 1100f), flip = true)
                props += Prop(PropKind.STALL, Offset(1500f, 830f))
                props += Prop(PropKind.BARRELS, Offset(1800f, 1540f))
                props += Prop(PropKind.CRATES, Offset(1900f, 1500f))
                props += Prop(PropKind.CRATES, Offset(2160f, 830f))
                bl += Building("Kedai Petualang", Rect(600f, 620f, 900f, 790f), 150f, Color(0xFF6D3B1E), theme.wall, "TAVERN", style = BStyle.STONE)
                props += Prop(PropKind.BANNER, Offset(1620f, 580f))
                props += Prop(PropKind.WELL, Offset(860f, 1220f))
                props += Prop(PropKind.ANVIL, Offset(600f, 1240f))
                treeKind = TreeKind.PALM
                listOf(Offset(1060f, 660f), Offset(1340f, 660f), Offset(980f, 1300f), Offset(1420f, 1300f), Offset(260f, 960f), Offset(2140f, 960f), Offset(1040f, 1640f), Offset(1360f, 1640f), Offset(560f, 860f), Offset(1840f, 860f))
                    .forEach { trees += it }
                listOf(Offset(1060f, 780f), Offset(1340f, 780f), Offset(1060f, 1140f), Offset(1340f, 1140f), Offset(1200f, 1480f), Offset(620f, 960f), Offset(1780f, 960f)).forEach { lamps += it }
                gl += Gate(GateKind.FIELD, "Gerbang Selatan → Field", Rect(1120f, TOWN_H - WALL - 30f, 1280f, TOWN_H))
                gl += Gate(GateKind.COLOSSEUM, "Gerbang Timur → Colosseum", Rect(TOWN_W - WALL - 30f, 900f, TOWN_W, 1020f))
                gl += Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 900f, WALL + 30f, 1020f))
                guard = Offset(1350f, 1580f)
                guide = Offset(1050f, 1110f); cls = Offset(1350f, 1110f)
                teleport = Offset(1200f, 640f)
                sideSpots = listOf(Offset(700f, 820f), Offset(1700f, 820f), Offset(760f, 1400f), Offset(1500f, 1400f))
            }
            WorldArea.ARCHOS -> {
                buildArchos(bl, gl)
                sideSpots = listOf(Offset(3250f, 5140f), Offset(3250f, 5140f))
            }
            else -> {
                // ---------------- Kota Awal Dawnhold (desain asli) ----------------
                monument = Rect(1140f, 430f, 1260f, 470f)
                water += Rect(430f, 380f, 500f, 1380f)
                water += Rect(1900f, 380f, 1970f, 1380f)
                water += Rect(500f, 300f, 1900f, 360f)
                water += Rect(90f, 1360f, 1060f, 1412f)
                bridges += listOf(Rect(410f, 830f, 520f, 970f), Rect(1880f, 830f, 1990f, 970f), Rect(1140f, 280f, 1260f, 380f),
                    Rect(220f, 1344f, 320f, 1428f), Rect(560f, 1344f, 660f, 1428f), Rect(930f, 1344f, 1030f, 1428f))
                roads += Rect(1110f, 300f, 1290f, TOWN_H)
                roads += Rect(0f, 830f, TOWN_W, 970f)
                parks += listOf(Rect(560f, 700f, 1060f, 800f), Rect(1340f, 700f, 1840f, 800f), Rect(560f, 1000f, 1060f, 1100f), Rect(1340f, 1000f, 1840f, 1100f))
                bl += Building("Katedral", Rect(980f, 110f, 1420f, 290f), 200f, r[1], theme.wall, big = true)
                bl += Building("Balai Tetua", Rect(620f, 470f, 900f, 650f), 150f, r[1], theme.wall, "QUEST")
                bl += Building("Pandai Besi", Rect(620f, 1120f, 900f, 1290f), 130f, Color(0xFF5D4037), theme.wall, "SMITH")
                bl += Building("Toko Ramuan", Rect(1500f, 1120f, 1780f, 1290f), 130f, r[2], theme.wall, "POTION")
                bl += Building("Pasar & Bank", Rect(1500f, 470f, 1780f, 650f), 150f, r[0], theme.wall, "MARKET")
                bl += Building("Kandang", Rect(1560f, 1440f, 1820f, 1600f), 100f, Color(0xFF8D6E63), Color(0xFFD7B98E), "STABLE")
                bl += Building("Rumah", Rect(150f, 200f, 360f, 360f), 120f, r[2], theme.wall)
                bl += Building("Rumah", Rect(150f, 1150f, 360f, 1310f), 120f, r[1], theme.wall)
                bl += Building("Rumah", Rect(2040f, 200f, 2250f, 360f), 120f, r[1], theme.wall)
                bl += Building("Rumah", Rect(2040f, 1150f, 2250f, 1310f), 120f, r[0], theme.wall)
                bl += Building("Rumah", Rect(600f, 1440f, 820f, 1600f), 110f, r[0], theme.wall)
                bl += Building("Gudang", Rect(150f, 1440f, 380f, 1600f), 110f, Color(0xFF6D4C41), theme.wall)
                for (i in 0 until 6) { trees += Offset(1080f, 420f + i * 75f); trees += Offset(1320f, 420f + i * 75f) }
                for (i in 0 until 5) { trees += Offset(1080f, 1150f + i * 70f); trees += Offset(1320f, 1150f + i * 70f) }
                listOf(Offset(260f, 600f), Offset(300f, 760f), Offset(2140f, 620f), Offset(2120f, 1030f), Offset(260f, 1050f), Offset(1040f, 1620f), Offset(2000f, 1550f)).forEach { trees += it }
                listOf(Offset(950f, 760f), Offset(1450f, 760f), Offset(950f, 1040f), Offset(1450f, 1040f), Offset(1200f, 1480f), Offset(600f, 900f), Offset(1800f, 900f)).forEach { lamps += it }
                var lx = 200f
                while (lx < TOWN_W - 150f) {
                    if (abs(lx - 1200f) > 300f && abs(lx - 465f) > 80f && abs(lx - 1935f) > 80f) { lamps += Offset(lx, 818f); lamps += Offset(lx, 984f) }
                    lx += 200f
                }
                lamps += Offset(1100f, 1520f); lamps += Offset(1300f, 1520f)
                gl += Gate(GateKind.FIELD, "Gerbang Selatan → Field", Rect(1110f, TOWN_H - WALL - 30f, 1290f, TOWN_H))
                gl += Gate(GateKind.COLOSSEUM, "Gerbang Timur → Colosseum", Rect(TOWN_W - WALL - 30f, 830f, TOWN_W, 970f))
                gl += Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 830f, WALL + 30f, 970f))
            }
        }
        // ===== Perluas kota: geser inti lama ke tengah, lalu bangun distrik baru di sekelilingnya =====
        if (!archos) {
        val (nw, nh) = citySize(city)
        val off = cityOffset(city)
        fun tr(o: Offset) = o + off
        fun tr(rc: Rect) = rc.translate(off)
        fun trList(l: ArrayList<Rect>) { val c = l.map { tr(it) }; l.clear(); l.addAll(c) }
        // Jalan yang menyentuh tepi inti diteruskan sampai tepi kota baru
        val oldRoads = roads.toList(); roads.clear()
        oldRoads.forEach { rd ->
            val t = tr(rd)
            roads += Rect(if (rd.left <= 0f) 0f else t.left, if (rd.top <= 300f) 300f else t.top, if (rd.right >= CORE_W) nw else t.right, if (rd.bottom >= CORE_H - WALL) nh else t.bottom)
        }
        val oldWater = water.toList(); water.clear()
        oldWater.forEach { w0 -> val t = tr(w0); water += Rect(t.left, if (w0.top <= 300f) 300f else t.top, t.right, if (w0.bottom >= CORE_H - WALL) nh else t.bottom) }
        trList(parks); trList(sea); trList(lava); trList(sand); trList(bridges); trList(islands)
        if (port) { sea += Rect(off.x + 1800f, 300f, nw + 400f, nh + 200f); sand += Rect(off.x + 1640f, 300f, off.x + 1800f, nh - WALL) }
        val oldRings = rings.toList(); rings.clear(); oldRings.forEach { (c, rr) -> rings += tr(c) to rr }
        val oldProps = props.toList(); props.clear(); oldProps.forEach { props += it.copy(p = tr(it.p)) }
        val oldTrees = trees.toList(); trees.clear(); oldTrees.forEach { trees += tr(it) }
        val oldPalms = palms.toList(); palms.clear(); oldPalms.forEach { palms += tr(it) }
        val oldLamps = lamps.toList(); lamps.clear(); oldLamps.forEach { lamps += tr(it) }
        val oldBl = bl.toList(); bl.clear(); oldBl.forEach { bl += it.copy(base = tr(it.base)) }
        plaza = tr(plaza); spawn = tr(spawn); lighthouse = tr(lighthouse); monument = monument?.let { tr(it) }
        guard = tr(guard); guide = tr(guide); cls = tr(cls); teleport = tr(teleport); sideSpots = sideSpots.map { tr(it) }
        // Gerbang lama di tembok inti dipindah ke tembok luar; Colosseum pindah ke dalam kota
        val oldGates = gl.toList(); gl.clear()
        TOWN_W = nw; TOWN_H = nh
        oldGates.forEach { g ->
            val t = tr(g.rect)
            when (g.kind) {
                GateKind.FIELD -> { gl += Gate(g.kind, g.label, Rect(t.left, nh - WALL - 30f, t.right, nh)); roads += Rect(t.left, t.top - 40f, t.right, nh) }
                GateKind.MAP -> { gl += Gate(g.kind, g.label, Rect(0f, t.top, WALL + 30f, t.bottom)); roads += Rect(0f, t.top, t.right + 40f, t.bottom) }
                GateKind.COLOSSEUM -> Unit
            }
        }
        spawn = Offset(gl.first { it.kind == GateKind.FIELD }.rect.center.x, nh - 220f)
        buildDistricts(bl, gl, nw, nh, off)
        }
        props += Prop(PropKind.SAVE_ALTAR, townAltarAt(city))
        buildings = bl
        gates = gl
        // Pohon tidak boleh menutupi jalan, bangunan, air, atau alun-alun.
        if (!starter) trees.retainAll { p ->
            hypot(p.x - plaza.x, p.y - plaza.y) > plazaR + 60f &&
                buildings.none { it.base.inflate(70f).contains(p) || Rect(it.base.left, it.base.bottom - it.wallH - it.base.height, it.base.right, it.base.bottom).contains(p) } &&
                (water + sea + lava + bridges).none { it.inflate(40f).contains(p) } &&
                (starter || roads.none { it.inflate(30f).contains(p) }) &&
                gates.none { it.rect.inflate(80f).contains(p) } &&
                props.none { hypot(it.p.x - p.x, it.p.y - p.y) < 70f } &&
                rings.none { (c, rr) -> abs(hypot(p.x - c.x, (p.y - c.y) * 1.6f) - rr) < 80f }
        }
        val base = npcsFor(city).associateBy { it.role }
        fun n(role: NpcRole, p: Offset, sign: String) = TownNpc(base.getValue(role), p.x, p.y, sign)
        fun front(sign: String, dy: Float = 50f): Offset = buildings.first { it.sign == sign }.base.let { Offset(it.center.x, it.bottom + dy) }
        val sideNpcs = npcsFor(city).filter { it.role == NpcRole.SIDE && com.aincrad.launcher.domain.model.SideQuests.giver(it.key)?.indoor != true }.mapIndexed { i, npc ->
            val p = when {
                npc.key.startsWith("mayor") -> mayorDoor
                npc.key.startsWith("board") -> boardAt + Offset(0f, 46f)
                else -> sideSpots.getOrElse(i) { Offset(plaza2.x - 260f + i * 90f, plaza2.y + 230f) }
            }
            TownNpc(npc, p.x, p.y, if (npc.key.startsWith("board")) "📜" else "!")
        }
        npcs = if (archos) archosSpots.mapNotNull { (role, at) -> base[role]?.let { TownNpc(it, at.first.x, at.first.y, at.second) } } + sideNpcs else listOf(
            n(NpcRole.QUEST, front("QUEST"), "!"),
            n(NpcRole.SMITH, front("SMITH"), "⚒"),
            n(NpcRole.ALCHEMIST, front("POTION"), "✚"),
            n(NpcRole.MERCHANT, front("MARKET"), "$"),
            n(NpcRole.STABLE, front("STABLE").let { Offset(it.x, min(it.y, TOWN_H - WALL - 60f)) }, "♞"),
            n(NpcRole.GUARD, guard, "⚔"),
            n(NpcRole.GUIDE, guide, "i"),
            n(NpcRole.CLASS, cls, "★"),
            n(NpcRole.TELEPORT, teleport, "✦"),
        ) + (if (buildings.any { it.sign == "TAVERN" } && NpcRole.TAVERN in base) listOf(n(NpcRole.TAVERN, front("TAVERN"), "🍺")) else emptyList()) + sideNpcs
        // Titik jalan-jalan warga: di sepanjang jalan & sekitar alun-alun.
        val rw = kotlin.random.Random(city.ordinal * 13 + 3)
        roads.forEach { rd ->
            repeat(6) {
                walkSpots += Offset(
                    (rd.left + rw.nextFloat() * rd.width).coerceIn(WALL + 60f, TOWN_W - WALL - 60f),
                    (rd.top + rw.nextFloat() * rd.height).coerceIn(340f, TOWN_H - WALL - 60f),
                )
            }
        }
        repeat(if (archos) 16 else 10) { val a = rw.nextFloat() * 6.283f; walkSpots += plaza + if (archos) Offset(cos(a) * 520f, sin(a) * 330f) else Offset(cos(a) * (plazaR - 30f), sin(a) * (plazaR - 30f)) }
    }

    /**
     * Archos Citadel: Alun-alun Agung berkanal cincin & 4 jembatan, Distrik Utara (teras tebing:
     * Istana, Benteng Guild, Aula Juara, air terjun kerajaan), Barat (bank, rumah lelang, pasar, bengkel tempa,
     * alkemis), Timur (menara akademi, suaka kristal, Kuil Cahaya, taman pet), Selatan (gerbang agung,
     * arena latihan, papan buruan, pelabuhan & dermaga kapal udara).
     */
    private fun buildArchos(bl: ArrayList<Building>, gl: ArrayList<Gate>) {
        val W = ARCHOS_W
        val H = ARCHOS_H
        TOWN_W = W; TOWN_H = H
        val r = theme.roofs
        wallStyle = WallStyle.FORTRESS
        treeKind = TreeKind.OAK
        plaza = Offset(3600f, 2850f); plazaR = 760f
        plaza2 = plaza
        spawn = Offset(3600f, H - 220f)
        val blue = Color(0xFF2F5D9C)
        // ---------- Parit di luar tembok + jembatan gerbang ----------
        sea += Rect(-700f, 120f, 0f, H + 600f); sea += Rect(W, 120f, W + 700f, H + 600f); sea += Rect(-700f, H, W + 700f, H + 600f)
        bridges += Rect(3480f, H - 10f, 3720f, H + 600f)
        bridges += Rect(-700f, 2770f, 10f, 2930f)
        bridges += Rect(W - 10f, 2770f, W + 700f, 2930f)
        gl += Gate(GateKind.FIELD, "Gerbang Selatan Agung → Field", Rect(3480f, H - WALL - 30f, 3720f, H))
        gl += Gate(GateKind.MAP, "Gerbang Barat → World Map", Rect(0f, 2770f, WALL + 30f, 2930f))
        gl += Gate(GateKind.COLOSSEUM, "Gerbang Timur → Colosseum", Rect(W - WALL - 30f, 2770f, W, 2930f))
        colosseumAt = Offset(W - 200f, 2850f)
        // ---------- Jalan utama & jalan distrik ----------
        roads += Rect(3480f, 1880f, 3720f, 2280f)          // utara: tangga → kanal
        roads += Rect(3480f, 3430f, 3720f, H)              // selatan: kanal → gerbang agung
        roads += Rect(0f, 2770f, 2720f, 2930f)             // barat
        roads += Rect(4480f, 2770f, W, 2930f)              // timur
        roads += Rect(3480f, 1180f, 3720f, 1750f)          // halaman istana
        roads += Rect(WALL, 1880f, W - WALL, 1960f)        // kaki tebing
        roads += Rect(0f, 4300f, W, 4400f)                 // batas distrik selatan
        roads += Rect(1250f, 1960f, 1350f, 4300f)          // barat: lorong pasar
        roads += Rect(5450f, 1960f, 5550f, 4300f)          // timur: lorong akademi
        roads += Rect(800f, 1180f, 2860f, 1260f)           // teras utara barat
        roads += Rect(4340f, 1180f, 6400f, 1260f)          // teras utara timur
        avenues += Rect(3480f, 3430f, 3720f, H - WALL); avenues += Rect(WALL, 2770f, 2720f, 2930f); avenues += Rect(4480f, 2770f, W - WALL, 2930f)
        avenues += Rect(WALL, 4300f, 5600f, 4400f)
        // ---------- Distrik Utara: teras di atas tebing ----------
        terrace = Rect(WALL, 300f, W - WALL, 1750f)
        val stairX = listOf(1480f to 1660f, 3480f to 3720f, 5540f to 5720f)
        var cx0 = WALL
        stairX.forEach { (a, b) ->
            cliffs += Rect(cx0, 1750f, a, 1880f)
            stairs += Rect(a, 1740f, b, 1890f)
            cx0 = b
        }
        cliffs += Rect(cx0, 1750f, W - WALL, 1880f)
        // Istana Kerajaan
        props += Prop(PropKind.CASTLE, Offset(3600f, 1180f))
        solidRects += Rect(2860f, 600f, 4340f, 1170f)
        archosSpots[NpcRole.QUEST] = Offset(3600f, 1320f) to "!"
        // Kanal air terjun kerajaan: dari istana, jatuh di tebing, mengalir ke kanal cincin
        water += Rect(2980f, 1200f, 3100f, 1750f); water += Rect(4100f, 1200f, 4220f, 1750f)
        water += Rect(2980f, 1880f, 3100f, 2400f); water += Rect(4100f, 1880f, 4220f, 2400f)
        props += Prop(PropKind.WATERFALL, Offset(3040f, 1885f)); props += Prop(PropKind.WATERFALL, Offset(4160f, 1885f))
        // Benteng Guild & perlengkapan perang
        bl += Building("Benteng Guild", Rect(500f, 560f, 1700f, 980f), 260f, Color(0xFF5D4037), Color(0xFFCFC6B8), "GUILD", big = true, style = BStyle.STONE)
        props += Prop(PropKind.TOWER, Offset(420f, 990f)); props += Prop(PropKind.TOWER, Offset(1780f, 990f))
        props += Prop(PropKind.CATAPULT, Offset(640f, 1400f)); props += Prop(PropKind.CATAPULT, Offset(960f, 1470f), flip = true)
        props += Prop(PropKind.TENT, Offset(1420f, 1360f)); props += Prop(PropKind.TENT, Offset(1760f, 1440f), flip = true)
        props += Prop(PropKind.BANNER, Offset(760f, 1010f)); props += Prop(PropKind.BANNER, Offset(1440f, 1010f))
        props += Prop(PropKind.WEAPON_RACK, Offset(1180f, 1480f))
        archosSpots[NpcRole.GUILD] = Offset(1100f, 1220f) to "⚑"
        // Toko faksi Quartermaster Elara (tunggangan kerajaan)
        props += Prop(PropKind.TENT, Offset(2180f, 1330f))
        props += Prop(PropKind.STALL, Offset(2420f, 1360f), flip = true)
        archosSpots[NpcRole.STABLE] = Offset(2300f, 1470f) to "♞"
        // Aula Juara: deret tiang setengah lingkaran + patung emas
        props += Prop(PropKind.COLONNADE, Offset(5700f, 1000f))
        listOf(Offset(5330f, 1250f), Offset(5480f, 1080f), Offset(5700f, 1020f), Offset(5920f, 1080f), Offset(6070f, 1250f)).forEach { props += Prop(PropKind.GOLD_STATUE, it) }
        parks += Rect(5200f, 1300f, 6200f, 1600f)
        // Teras air terjun & landasan terbang
        props += Prop(PropKind.LAUNCHPAD, Offset(4750f, 1480f))
        listOf(Offset(2450f, 1600f), Offset(2700f, 1450f), Offset(4500f, 1600f), Offset(4900f, 1250f), Offset(2300f, 880f), Offset(4900f, 880f), Offset(6500f, 700f), Offset(6700f, 1300f), Offset(300f, 1500f), Offset(2100f, 650f))
            .forEach { trees += it }
        listOf(Offset(3400f, 1300f), Offset(3800f, 1300f), Offset(3400f, 1600f), Offset(3800f, 1600f)).forEach { lamps += it }
        parks += Rect(2350f, 1200f, 2850f, 1700f); parks += Rect(4350f, 1200f, 4850f, 1400f)
        // ---------- Alun-alun Agung ----------
        props += Prop(PropKind.CELESTIAL, plaza)
        props += Prop(PropKind.SPIRE, Offset(3990f, 2610f))
        archosSpots[NpcRole.TELEPORT] = Offset(3990f, 2740f) to "✦"
        boardAt = Offset(3200f, 2610f)
        props += Prop(PropKind.QUEST_BOARD, boardAt)
        archosSpots[NpcRole.TAVERN] = Offset(3320f, 2730f) to "⚔"
        props += Prop(PropKind.MAILBOX, Offset(3970f, 3070f))
        archosSpots[NpcRole.MAIL] = Offset(3880f, 3110f) to "✉"
        for (i in 0 until 8) {
            val a = i * PI_F / 4f + PI_F / 8f
            props += Prop(PropKind.BENCH, plaza + Offset(cos(a) * 470f, sin(a) * 300f), flip = cos(a) < 0f)
        }
        for (i in 0 until 16) {
            val a = i * PI_F / 8f
            if (abs(cos(a)) > 0.98f || abs(sin(a)) > 0.98f) continue
            lamps += plaza + Offset(cos(a) * 700f, sin(a) * 460f)
        }
        listOf(Offset(-180f, -470f), Offset(180f, -470f), Offset(-180f, 470f), Offset(180f, 470f)).forEach { props += Prop(PropKind.BANNER, plaza + it) }
        // ---------- Distrik Barat: Niaga & Kerajinan ----------
        bl += Building("Brankas & Bank", Rect(300f, 2050f, 1050f, 2420f), 230f, Color(0xFF455A64), Color(0xFFD7D0C4), "BANK", big = true, style = BStyle.STONE)
        props += Prop(PropKind.TOWER, Offset(230f, 2430f)); props += Prop(PropKind.TOWER, Offset(1120f, 2430f))
        props += Prop(PropKind.CART, Offset(1150f, 2560f))
        archosSpots[NpcRole.BANK] = Offset(675f, 2490f) to "◈"
        bl += Building("Rumah Lelang Agung", Rect(1500f, 2020f, 2500f, 2440f), 250f, Color(0xFFB8860B), Color(0xFFF2EDE2), "MARKET", big = true, style = BStyle.STONE)
        props += Prop(PropKind.DOME, Offset(2000f, 2441f))
        props += Prop(PropKind.CLOCK_TOWER, Offset(2620f, 2450f))
        for (row in 0 until 3) for (k in 0 until 5) props += Prop(PropKind.STALL, Offset(1560f + k * 230f, 3090f + row * 250f), flip = (k + row) % 2 == 1)
        props += Prop(PropKind.BILLBOARD, Offset(1480f, 3020f)); props += Prop(PropKind.CART, Offset(2580f, 3650f))
        repeat(6) { i -> walkSpots += Offset(1600f + i * 180f, 3200f + (i % 3) * 230f) }
        bl += Building("Bengkel Tempa Agung", Rect(300f, 3150f, 1000f, 3450f), 200f, Color(0xFF8E3B2E), Color(0xFFE3D9C8), "SMITH", big = true, style = BStyle.STONE)
        props += Prop(PropKind.FORGE, Offset(1110f, 3480f))
        props += Prop(PropKind.ANVIL, Offset(820f, 3570f)); props += Prop(PropKind.ANVIL, Offset(980f, 3600f))
        props += Prop(PropKind.BARRELS, Offset(420f, 3550f)); props += Prop(PropKind.WEAPON_RACK, Offset(560f, 3570f))
        bl += Building("Bengkel Alkemis & Penjahit", Rect(300f, 3780f, 1000f, 4060f), 180f, Color(0xFF6D4C41), theme.wall, "POTION", big = true)
        props += Prop(PropKind.FLOWERS, Offset(1080f, 3900f)); props += Prop(PropKind.FLOWERS, Offset(1140f, 4020f)); props += Prop(PropKind.FLOWERS, Offset(1040f, 4150f))
        props += Prop(PropKind.STALL, Offset(1120f, 3800f), flip = true)
        listOf(Rect(1500f, 3880f, 1800f, 4060f), Rect(1900f, 3880f, 2200f, 4060f), Rect(2300f, 3880f, 2620f, 4060f)).forEachIndexed { i, rc ->
            bl += Building("Rumah", rc, 130f + i * 10f, r[i % r.size], theme.wall)
        }
        archosSpots[NpcRole.SMITH] = Offset(650f, 3500f) to "⚒"
        archosSpots[NpcRole.ALCHEMIST] = Offset(650f, 4110f) to "✚"
        archosSpots[NpcRole.MERCHANT] = Offset(2000f, 2490f) to "$"
        // ---------- Distrik Timur: Arcane & Iman ----------
        props += Prop(PropKind.WIZARD_TOWER, Offset(4950f, 2480f))
        archosSpots[NpcRole.CLASS] = Offset(4950f, 2620f) to "★"
        bl += Building("Kuil Cahaya", Rect(6000f, 2000f, 6900f, 2400f), 280f, Color(0xFFE0B848), Color(0xFFF7F3EA), "TEMPLE", big = true, style = BStyle.STONE)
        props += Prop(PropKind.TEMPLE_SPIRE, Offset(5990f, 2410f)); props += Prop(PropKind.TEMPLE_SPIRE, Offset(6910f, 2410f))
        props += Prop(PropKind.FOUNTAIN, Offset(6450f, 2640f))
        archosSpots[NpcRole.TEMPLE] = Offset(6450f, 2480f) to "✚"
        water += Rect(5650f, 3150f, 6400f, 3700f)
        islands += Rect(5800f, 3260f, 6250f, 3600f)
        bridges += Rect(5540f, 3380f, 5820f, 3470f)
        props += Prop(PropKind.MANA_CRYSTAL, Offset(6025f, 3440f))
        bl += Building("Kandang Roh", Rect(4560f, 3330f, 4860f, 3500f), 120f, Color(0xFF8D6E63), Color(0xFFE8D8B8), "PET")
        props += Prop(PropKind.PET_PEN, Offset(4980f, 3760f))
        archosSpots[NpcRole.PET] = Offset(5060f, 3520f) to "♥"
        listOf(Rect(5650f, 3870f, 5950f, 4060f), Rect(6050f, 3870f, 6350f, 4060f), Rect(6450f, 3870f, 6780f, 4060f), Rect(4600f, 2000f, 4900f, 2180f)).forEachIndexed { i, rc ->
            bl += Building("Rumah", rc, 130f + i * 8f, if (i % 2 == 0) blue else r[0], theme.wall)
        }
        listOf(Offset(5300f, 2300f), Offset(5300f, 3000f), Offset(6600f, 3100f), Offset(5700f, 2400f), Offset(4700f, 3100f), Offset(6800f, 2700f)).forEach { trees += it }
        // ---------- Distrik Selatan: Gerbang & Pelabuhan ----------
        ringCenter = Offset(2000f, 4950f)
        props += Prop(PropKind.PALISADE_BACK, ringCenter - Offset(0f, RING_RY))
        props += Prop(PropKind.PALISADE_FRONT, ringCenter + Offset(0f, RING_RY))
        listOf(Offset(1800f, 4880f), Offset(1960f, 5010f), Offset(2150f, 4870f), Offset(2260f, 5060f), Offset(1840f, 5120f)).forEach { props += Prop(PropKind.DUMMY, it) }
        props += Prop(PropKind.WEAPON_RACK, Offset(2330f, 4790f))
        archosSpots[NpcRole.GUARD] = Offset(2600f, 4930f) to "⚔"
        props += Prop(PropKind.QUEST_BOARD, Offset(3160f, 5060f))
        props += Prop(PropKind.TOWER, Offset(3330f, 5430f)); props += Prop(PropKind.TOWER, Offset(3870f, 5430f))
        props += Prop(PropKind.BANNER, Offset(3420f, 5300f)); props += Prop(PropKind.BANNER, Offset(3780f, 5300f))
        // Pelabuhan & dermaga kapal udara
        water += Rect(5650f, 4650f, W, H)
        bridges += Rect(5900f, 4600f, 5990f, 5300f); bridges += Rect(6500f, 4600f, 6590f, 5250f)
        props += Prop(PropKind.SHIP, Offset(6260f, 5060f)); props += Prop(PropKind.SHIP, Offset(6860f, 5170f), flip = true)
        props += Prop(PropKind.BOAT, Offset(5780f, 5320f))
        listOf(Offset(5760f, 4560f), Offset(6120f, 4560f), Offset(6420f, 4580f)).forEachIndexed { i, o -> props += Prop(if (i % 2 == 0) PropKind.CRATES else PropKind.BARRELS, o) }
        props += Prop(PropKind.AIRSHIP, Offset(6350f, 4230f))
        archosSpots[NpcRole.AIRSHIP] = Offset(6200f, 4460f) to "✈"
        archosSpots[NpcRole.GUIDE] = Offset(5945f, 5260f) to "i"
        listOf(Rect(300f, 4500f, 600f, 4680f), Rect(750f, 4500f, 1050f, 4680f), Rect(300f, 4950f, 600f, 5130f), Rect(750f, 4950f, 1050f, 5130f),
            Rect(2700f, 4500f, 3000f, 4680f), Rect(3080f, 4500f, 3360f, 4680f), Rect(3850f, 4500f, 4150f, 4680f), Rect(4250f, 4500f, 4550f, 4680f),
            Rect(4650f, 4500f, 4950f, 4680f), Rect(3900f, 4950f, 4200f, 5130f), Rect(4350f, 4950f, 4650f, 5130f), Rect(4800f, 4950f, 5100f, 5130f))
            .forEachIndexed { i, rc -> bl += Building(if (i == 5) "Penginapan" else "Rumah", rc, 120f + (i % 3) * 15f, r[i % r.size], theme.wall) }
        listOf(Offset(1200f, 4500f), Offset(2600f, 5300f), Offset(4300f, 5350f), Offset(5200f, 4600f), Offset(150f, 5300f), Offset(1300f, 5350f)).forEach { trees += it }
        // ---------- Lampu sepanjang jalan besar & jembatan otomatis ----------
        roads.forEach { rd ->
            if (rd.width > rd.height && rd.width > 600f) { var x = rd.left + 220f; while (x < rd.right - 100f) { if (!inCanal(x, rd.top - 14f)) lamps += Offset(x, rd.top - 14f); x += 480f } }
            else if (rd.height > 600f) { var y = rd.top + 220f; while (y < rd.bottom - 100f) { lamps += Offset(rd.left - 14f, y); y += 480f } }
        }
        lamps.removeAll { l -> (water + sea).any { it.inflate(20f).contains(l) } || inCanal(l.x, l.y) || bl.any { it.base.inflate(30f).contains(l) } || cliffs.any { it.inflate(20f).contains(l) } }
        water.forEach { w0 ->
            roads.forEach { rd ->
                if (!rd.overlaps(w0)) return@forEach
                val i = rd.intersect(w0)
                if (bridges.none { it.contains(i.center) }) bridges += i.inflate(14f)
            }
        }
        roads.forEach { rd -> repeat(3) { walkSpots += Offset(rd.left + (it + 0.5f) / 3f * rd.width, rd.top + rd.height / 2f) } }
    }

    /**
     * Distrik baru di sekeliling inti kota: alun-alun besar (air mancur, papan quest, bangku),
     * balai walikota, Colosseum dalam kota, istana (Ironcrest), blok perumahan, taman & pasar.
     */
    private fun buildDistricts(bl: ArrayList<Building>, gl: ArrayList<Gate>, nw: Float, nh: Float, off: Offset) {
        pendingBuildings = bl
        val r = theme.roofs
        val style = when { fortress || urbus -> BStyle.STONE; sylvan -> BStyle.TREEHOUSE; else -> BStyle.TIMBER }
        val core = Rect(off.x - 60f, off.y + 230f, off.x + CORE_W + 60f, off.y + CORE_H + 20f)
        val reserved = ArrayList<Rect>()
        reserved += core
        val fieldGateX = gl.first { it.kind == GateKind.FIELD }.rect.center.x
        // --- Alun-alun besar di selatan (tempat pemain berkumpul) ---
        val southTop = off.y + CORE_H + 40f
        plaza2 = Offset(fieldGateX, southTop + (nh - WALL - southTop) * 0.45f)
        val pr = 330f
        rings += plaza2 to pr + 70f
        parks += Rect(plaza2.x - pr - 260f, plaza2.y - 60f, plaza2.x - pr - 40f, plaza2.y + 160f)
        parks += Rect(plaza2.x + pr + 40f, plaza2.y - 60f, plaza2.x + pr + 260f, plaza2.y + 160f)
        props += Prop(PropKind.FOUNTAIN, plaza2)
        boardAt = plaza2 + Offset(-pr + 40f, -pr * 0.45f)
        props += Prop(PropKind.QUEST_BOARD, boardAt)
        for (i in 0 until 8) {
            val a = i * PI_F / 4f + PI_F / 8f
            props += Prop(PropKind.BENCH, plaza2 + Offset(cos(a) * (pr - 30f), sin(a) * (pr - 30f) * 0.7f), flip = cos(a) < 0f)
            lamps += plaza2 + Offset(cos(a) * (pr + 40f), sin(a) * (pr + 40f) * 0.7f)
        }
        listOf(-1f, 1f).forEach { sx -> props += Prop(PropKind.STATUE, plaza2 + Offset(sx * (pr + 150f), -pr * 0.6f)) }
        roads += Rect(0f, plaza2.y - 70f, nw, plaza2.y + 70f)
        reserved += Rect(plaza2.x - pr - 280f, plaza2.y - pr - 60f, plaza2.x + pr + 280f, plaza2.y + pr + 40f)
        repeat(14) { i -> val a = i * 0.449f; walkSpots += plaza2 + Offset(cos(a) * (pr - 60f), sin(a) * (pr - 60f) * 0.7f) }
        // --- Balai walikota (utara) atau istana kerajaan (Ironcrest) ---
        val northMid = 300f + (off.y + 230f - 300f) / 2f
        if (fortress) {
            val pal = Rect(nw / 2f - 560f, 420f, nw / 2f + 560f, 820f)
            bl += Building("Istana Ironcrest", pal, 330f, Color(0xFF6A1B1B), Color(0xFFCFC6B8), "ROYAL", big = true, style = BStyle.STONE)
            parks += Rect(pal.left - 360f, pal.bottom + 60f, pal.left - 60f, pal.bottom + 380f)
            parks += Rect(pal.right + 60f, pal.bottom + 60f, pal.right + 360f, pal.bottom + 380f)
            roads += Rect(nw / 2f - 110f, pal.bottom, nw / 2f + 110f, off.y + 260f)
            for (k in 0 until 5) { lamps += Offset(nw / 2f - 160f, pal.bottom + 80f + k * 120f); lamps += Offset(nw / 2f + 160f, pal.bottom + 80f + k * 120f) }
            props += Prop(PropKind.BANNER, Offset(pal.left + 120f, pal.bottom + 30f)); props += Prop(PropKind.BANNER, Offset(pal.right - 120f, pal.bottom + 30f))
            props += Prop(PropKind.TOWER, Offset(pal.left - 90f, pal.bottom - 20f)); props += Prop(PropKind.TOWER, Offset(pal.right + 90f, pal.bottom - 20f))
            reserved += Rect(pal.left - 400f, pal.top - 120f, pal.right + 400f, pal.bottom + 420f)
            // Balai walikota di distrik barat
            val m = Rect(220f, off.y + 600f, 760f, off.y + 820f)
            bl += Building("Balai Walikota", m, 220f, r[0], theme.wall, "MAYOR", big = true, style = BStyle.STONE)
            mayorDoor = Offset(m.center.x, m.bottom + 60f)
            reserved += m.inflate(120f)
        } else {
            val m = Rect(nw / 2f - 330f, northMid - 150f, nw / 2f + 330f, northMid + 80f)
            bl += Building("Balai Walikota", m, 220f, r[0], theme.wall, "MAYOR", big = true, style = if (sylvan) BStyle.TIMBER else style)
            mayorDoor = Offset(m.center.x, m.bottom + 60f)
            roads += Rect(nw / 2f - 90f, m.bottom, nw / 2f + 90f, off.y + 260f)
            parks += Rect(m.left - 280f, m.top + 20f, m.left - 60f, m.bottom); parks += Rect(m.right + 60f, m.top + 20f, m.right + 280f, m.bottom)
            props += Prop(PropKind.BANNER, Offset(m.left + 60f, m.bottom + 30f)); props += Prop(PropKind.BANNER, Offset(m.right - 60f, m.bottom + 30f))
            reserved += Rect(m.left - 300f, m.top - 80f, m.right + 300f, m.bottom + 160f)
        }
        // --- Colosseum di dalam kota ---
        colosseumAt = when {
            port -> Offset(off.x * 0.5f + 60f, northMid + 40f)
            fortress -> Offset(off.x + CORE_W + (nw - WALL - off.x - CORE_W) / 2f, off.y + CORE_H * 0.55f)
            else -> Offset(off.x + CORE_W + (nw - WALL - off.x - CORE_W) / 2f, off.y + CORE_H * 0.55f)
        }
        props += Prop(PropKind.COLOSSEUM, colosseumAt)
        val door = Rect(colosseumAt.x - 80f, colosseumAt.y + 255f, colosseumAt.x + 80f, colosseumAt.y + 320f)
        gl += Gate(GateKind.COLOSSEUM, "Colosseum", door)
        roads += Rect(colosseumAt.x - 80f, door.bottom - 10f, colosseumAt.x + 80f, if (fortress || !port) colosseumAt.y + 520f else door.bottom + 200f)
        reserved += Rect(colosseumAt.x - 560f, colosseumAt.y - 420f, colosseumAt.x + 560f, colosseumAt.y + 560f)
        // --- Grid jalan distrik + isi blok ---
        val cellW = 560f; val cellH = 470f
        var gy = 340f
        var row = 0
        while (gy + cellH < nh - WALL - 40f) {
            roads += Rect(0f, gy + cellH - 50f, nw, gy + cellH + 30f).let { rd ->
                // jalan horizontal hanya di luar inti
                if (rd.top > core.top && rd.bottom < core.bottom) Rect(-1f, -1f, -1f, -1f) else rd
            }
            gy += cellH; row++
        }
        roads.removeAll { it.width <= 1f }
        // Potong jalan horizontal agar tidak melintasi inti kota (bila menyentuh)
        val cut = ArrayList<Rect>()
        roads.forEach { rd ->
            if (rd.overlaps(Rect(core.left + 80f, core.top + 80f, core.right - 80f, core.bottom - 80f)) && rd.width >= nw - 1f) {
                cut += Rect(rd.left, rd.top, core.left, rd.bottom); cut += Rect(core.right, rd.top, rd.right, rd.bottom)
            } else cut += rd
        }
        roads.clear(); roads.addAll(cut)
        var gx = WALL + 20f
        var col = 0
        while (gx + cellW < nw - WALL) {
            val vx = gx + cellW - 40f
            if (col % 2 == 1) {
                val v = Rect(vx, 300f, vx + 80f, nh)
                if (!v.overlaps(core)) roads += v else { roads += Rect(vx, 300f, vx + 80f, core.top); roads += Rect(vx, core.bottom, vx + 80f, nh) }
            }
            gx += cellW; col++
        }
        val rnd = kotlin.random.Random(city.ordinal * 101 + 9)
        val blockers = (water + sea + lava + sand + islands)
        val names = listOf("Rumah", "Rumah", "Rumah", "Rumah", "Penginapan", "Perpustakaan", "Bengkel", "Kapel", "Gudang")
        gy = 340f
        while (gy + cellH < nh - WALL - 20f) {
            gx = WALL + 20f
            while (gx + cellW < nw - WALL) {
                val cell = Rect(gx + 30f, gy + 20f, gx + cellW - 60f, gy + cellH - 70f)
                val ok = reserved.none { it.overlaps(cell) } && blockers.none { it.inflate(60f).overlaps(cell) } &&
                    roads.none { it.overlaps(cell.inflate(-10f)) } && gl.none { it.rect.inflate(140f).overlaps(cell) } &&
                    bl.none { it.base.inflate(60f).overlaps(cell) }
                if (ok) fillBlock(cell, rnd, style, r)
                gx += cellW
            }
            gy += cellH
        }
        // Trotoar & zebra cross pada jalan distrik
        avenues += roads.filter { !it.overlaps(core) && kotlin.math.min(it.width, it.height) >= 70f }
        val hs = avenues.filter { it.width > it.height }; val vs = avenues.filter { it.height >= it.width }
        hs.forEach { h -> vs.forEach { v -> if (h.overlaps(v)) crossings += h.intersect(v) } }
        // Pot tanaman & tiang bendera sepanjang trotoar
        avenues.forEach { rd ->
            if (rd.width > rd.height) { var x = rd.left + 120f; while (x < rd.right - 80f) { val pt = Offset(x, rd.bottom + 40f); if (bl.none { it.base.inflate(40f).contains(pt) } && (water + sea + lava).none { it.inflate(30f).contains(pt) } && gl.none { it.rect.inflate(60f).contains(pt) } && crossings.none { it.inflate(80f).contains(pt) }) props += Prop(PropKind.PLANTER, pt); x += 380f } }
        }
        // Lampu jalan di sepanjang jalan besar distrik
        roads.filter { !it.overlaps(core) }.forEach { rd ->
            if (rd.width > rd.height) { var x = rd.left + 200f; while (x < rd.right - 100f) { lamps += Offset(x, rd.top - 14f); x += 520f } }
            else { var y = rd.top + 200f; while (y < rd.bottom - 100f) { lamps += Offset(rd.left - 14f, y); y += 520f } }
        }
        // Jembatan otomatis di setiap persilangan jalan dengan sungai/kanal/lava
        (water + lava).forEach { w0 ->
            roads.forEach { rd ->
                if (!rd.overlaps(w0)) return@forEach
                val i = rd.intersect(w0)
                if (bridges.none { it.contains(i.center) }) bridges += i.inflate(14f)
            }
        }
        // Tempat jalan-jalan warga di distrik baru
        roads.forEach { rd -> if (!rd.overlaps(core)) repeat(2) { walkSpots += Offset(rd.left + rnd.nextFloat() * rd.width, rd.top + rnd.nextFloat() * rd.height) } }
    }

    /** Isi satu blok distrik: deret rumah, ruko bertanda, menara kantor, taman, pasar, atau pekarangan. */
    private fun fillBlock(cell: Rect, rnd: kotlin.random.Random, style: BStyle, r: List<Color>) {
        val bl = pendingBuildings
        val shopNames = listOf("KAFE", "TOKO ROTI", "BANK", "APOTEK", "BUTIK", "KEDAI TEH", "RESTORAN", "TOKO BUKU", "PENJAHIT", "TOKO MAINAN")
        val roll = rnd.nextInt(100)
        fun house(x0: Float, w: Float, h: Float, wallH: Float, name: String = "Rumah", sign: String? = null, big: Boolean = false, roof: Color = r[rnd.nextInt(r.size)]) {
            val b = Rect(x0, cell.top + 50f, x0 + w, cell.top + 50f + h)
            bl += Building(name, b, wallH, roof, theme.wall, sign, big = big, style = style)
        }
        when {
            roll < 34 -> { // deret 2 rumah + pekarangan
                val w = (cell.width - 50f) / 2f
                house(cell.left + 10f, w, 150f + rnd.nextInt(30), 115f + rnd.nextInt(35))
                house(cell.left + 30f + w, w, 150f + rnd.nextInt(30), 115f + rnd.nextInt(35))
                props += Prop(PropKind.FLOWERS, Offset(cell.left + 40f, cell.bottom - 20f))
                props += Prop(PropKind.PLANTER, Offset(cell.right - 40f, cell.bottom - 20f))
                trees += Offset(cell.center.x, cell.bottom - 10f)
            }
            roll < 54 -> { // ruko bertingkat dengan papan nama + kios & gerobak di depannya
                val w = cell.width - 40f
                val nm = shopNames[rnd.nextInt(shopNames.size)]
                house(cell.left + 20f, w * 0.62f, 170f, 190f + rnd.nextInt(40), "Ruko", nm, big = true)
                house(cell.left + 40f + w * 0.62f, w * 0.38f - 20f, 150f, 130f)
                props += Prop(PropKind.KIOSK, Offset(cell.left + 90f, cell.bottom - 40f))
                props += Prop(PropKind.BENCH, Offset(cell.left + 230f, cell.bottom - 30f))
                props += Prop(if (rnd.nextBoolean()) PropKind.CART else PropKind.CRATES, Offset(cell.right - 60f, cell.bottom - 30f), flip = rnd.nextBoolean())
                walkSpots += Offset(cell.center.x, cell.bottom - 20f)
            }
            roll < 64 -> { // menara kantor / balai serikat
                house(cell.center.x - 140f, 280f, 200f, 300f + rnd.nextInt(60), "Menara", if (rnd.nextBoolean()) "SERIKAT DAGANG" else "BALAI KOTA", big = true)
                props += Prop(PropKind.FLAGPOLE, Offset(cell.center.x - 190f, cell.bottom - 30f))
                props += Prop(PropKind.FLAGPOLE, Offset(cell.center.x + 190f, cell.bottom - 30f))
                props += Prop(PropKind.PLANTER, Offset(cell.center.x, cell.bottom - 20f))
            }
            roll < 78 -> { // taman berpagar semak + patung + bangku
                parks += Rect(cell.left, cell.top + 20f, cell.right, cell.bottom)
                props += Prop(PropKind.HEDGE, Offset(cell.left + 70f, cell.top + 60f)); props += Prop(PropKind.HEDGE, Offset(cell.right - 70f, cell.top + 60f))
                props += Prop(PropKind.STATUE, Offset(cell.center.x, cell.center.y))
                miniPlazas += cell.center
                props += Prop(PropKind.BENCH, Offset(cell.left + 90f, cell.bottom - 40f)); props += Prop(PropKind.BENCH, Offset(cell.right - 90f, cell.bottom - 40f), flip = true)
                repeat(3) { trees += Offset(cell.left + 50f + rnd.nextFloat() * (cell.width - 100f), cell.top + 70f + rnd.nextFloat() * 60f) }
                props += Prop(PropKind.FLOWERS, Offset(cell.center.x - 90f, cell.center.y + 70f)); props += Prop(PropKind.FLOWERS, Offset(cell.center.x + 90f, cell.center.y + 70f))
                walkSpots += cell.center + Offset(0f, 80f)
            }
            roll < 90 -> { // pasar: 2 baris lapak + gerobak + papan iklan
                for (row in 0..1) for (k in 0 until 3) props += Prop(PropKind.STALL, Offset(cell.left + 80f + k * 140f, cell.top + 120f + row * 150f), flip = (k + row) % 2 == 1)
                props += Prop(PropKind.CART, Offset(cell.right - 50f, cell.bottom - 30f))
                props += Prop(PropKind.BILLBOARD, Offset(cell.left + 40f, cell.top + 40f))
                walkSpots += cell.center; walkSpots += cell.center + Offset(-120f, 40f)
            }
            else -> { // pekarangan: 3 rumah kecil mengelilingi sumur
                val w = (cell.width - 60f) / 3f
                for (k in 0 until 3) house(cell.left + 15f + k * (w + 15f), w, 130f, 100f + rnd.nextInt(30))
                props += Prop(PropKind.WELL, Offset(cell.center.x, cell.bottom - 40f))
                props += Prop(PropKind.BARRELS, Offset(cell.right - 40f, cell.bottom - 20f))
            }
        }
    }

    /** Daftar bangunan yang sedang dibangun (diisi selama init). */
    private var pendingBuildings = ArrayList<Building>()

    fun blocked(x: Float, y: Float): Boolean {
        if (x < WALL || y < 300f || x > TOWN_W - WALL || y > TOWN_H - WALL) {
            return gates.none { it.rect.contains(Offset(x, y)) }
        }
        val o = Offset(x, y)
        if ((water.any { it.contains(o) } || sea.any { it.contains(o) } || lava.any { it.contains(o) }) &&
            bridges.none { it.contains(o) } && islands.none { it.contains(o) }
        ) return true
        if (buildings.any { it.solid.inflate(16f).contains(o) }) return true
        if (archos && (cliffs.any { it.contains(o) } || solidRects.any { it.contains(o) } || inCanal(x, y))) return true
        if (hypot(x - plaza.x, y - plaza.y) < (if (landmark) 125f else 70f)) return true // air mancur / landmark
        if (port && hypot(x - lighthouse.x, y - lighthouse.y) < 60f) return true
        monument?.let { if (it.inflate(6f).contains(o)) return true }
        if (props.any { it.kind.solid > 0f && hypot(it.p.x - x, (it.p.y - y) * 1.6f) < it.kind.solid }) return true
        return false
    }

    // ---- Rintangan kecil statis (batang pohon, palem, lampu) dalam grid spasial agar cepat ----
    private val obsCell = 240f
    private val obsGrid: HashMap<Long, MutableList<FloatArray>> by lazy {
        val g = HashMap<Long, MutableList<FloatArray>>()
        fun add(x: Float, y: Float, r: Float) {
            val k = ((x / obsCell).toInt().toLong() shl 32) or ((y / obsCell).toInt().toLong() and 0xffffffffL)
            g.getOrPut(k) { ArrayList() }.add(floatArrayOf(x, y, r))
        }
        trees.forEach { add(it.x, it.y, 26f) }
        palms.forEach { add(it.x, it.y, 20f) }
        lamps.forEach { add(it.x, it.y, 12f) }
        g
    }

    /** Batang pohon / palem / tiang lampu menghalangi di titik ini. */
    fun smallObstacle(x: Float, y: Float): Boolean {
        val cx = (x / obsCell).toInt(); val cy = (y / obsCell).toInt()
        for (dx in -1..1) for (dy in -1..1) {
            val k = ((cx + dx).toLong() shl 32) or ((cy + dy).toLong() and 0xffffffffL)
            obsGrid[k]?.forEach { o -> if (hypot(x - o[0], (y - o[1]) * 1.6f) < o[2]) return true }
        }
        return false
    }

    // ---- Pathfinding A* (jalan otomatis quest/laporan/ketuk tidak nyangkut tembok, lewat pintu & jembatan) ----
    private val cell = 56f
    private val gw = (TOWN_W / cell).toInt() + 1
    private val gh = (TOWN_H / cell).toInt() + 1
    private val freeGrid: BooleanArray by lazy {
        BooleanArray(gw * gh) { i ->
            val cx = (i % gw) * cell + cell / 2f; val cy = (i / gw) * cell + cell / 2f
            !blocked(cx, cy) && !blocked(cx - 14f, cy) && !blocked(cx + 14f, cy) && !smallObstacle(cx, cy)
        }
    }

    private fun nearestFree(x: Float, y: Float): Int? {
        val gx0 = (x / cell).toInt().coerceIn(0, gw - 1); val gy0 = (y / cell).toInt().coerceIn(0, gh - 1)
        for (r in 0..8) for (dy in -r..r) for (dx in -r..r) {
            if (kotlin.math.max(kotlin.math.abs(dx), kotlin.math.abs(dy)) != r) continue
            val gx = gx0 + dx; val gy = gy0 + dy
            if (gx in 0 until gw && gy in 0 until gh && freeGrid[gy * gw + gx]) return gy * gw + gx
        }
        return null
    }

    /** Rute titik-titik dari [from] ke [to]; kosong bila tidak ketemu (pakai garis lurus). */
    fun findPath(from: Offset, to: Offset): List<Offset> {
        val s0 = nearestFree(from.x, from.y) ?: return emptyList()
        val g0 = nearestFree(to.x, to.y) ?: return emptyList()
        if (s0 == g0) return listOf(to)
        val n = gw * gh
        val gScore = FloatArray(n) { Float.MAX_VALUE }
        val came = IntArray(n) { -1 }
        val closed = BooleanArray(n)
        val open = java.util.PriorityQueue<Pair<Float, Int>>(compareBy { it.first })
        fun h(i: Int) = hypot(((i % gw) - (g0 % gw)).toFloat(), ((i / gw) - (g0 / gw)).toFloat())
        gScore[s0] = 0f
        open.add(h(s0) to s0)
        var found = false
        var guard = 0
        while (open.isNotEmpty() && guard++ < 60000) {
            val cur = open.poll()!!.second
            if (cur == g0) { found = true; break }
            if (closed[cur]) continue
            closed[cur] = true
            val cx = cur % gw; val cy = cur / gw
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = cx + dx; val ny = cy + dy
                if (nx !in 0 until gw || ny !in 0 until gh) continue
                val ni = ny * gw + nx
                if (!freeGrid[ni] || closed[ni]) continue
                // Diagonal tidak boleh memotong sudut tembok
                if (dx != 0 && dy != 0 && (!freeGrid[cy * gw + nx] || !freeGrid[ny * gw + cx])) continue
                val ng = gScore[cur] + if (dx != 0 && dy != 0) 1.414f else 1f
                if (ng < gScore[ni]) { gScore[ni] = ng; came[ni] = cur; open.add((ng + h(ni)) to ni) }
            }
        }
        if (!found) return emptyList()
        val cells = ArrayList<Int>()
        var c = g0
        while (c != -1 && c != s0) { cells.add(c); c = came[c] }
        cells.reverse()
        val pts = cells.map { Offset((it % gw) * cell + cell / 2f, (it / gw) * cell + cell / 2f) }.toMutableList()
        pts.add(to)
        // Rapikan: lewati titik yang bisa dicapai lurus (garis pandang)
        val out = ArrayList<Offset>()
        var anchor = from
        var i = 0
        while (i < pts.size) {
            var j = pts.size - 1
            while (j > i && !clearLine(anchor, pts[j])) j--
            out.add(pts[j]); anchor = pts[j]; i = j + 1
        }
        return out
    }

    private fun clearLine(a: Offset, b: Offset): Boolean {
        val d = hypot(b.x - a.x, b.y - a.y)
        val steps = (d / 16f).toInt().coerceAtLeast(1)
        for (k in 1 until steps) {
            val t = k.toFloat() / steps
            if (blocked(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)) return false
        }
        return true
    }
}

private data class TownTheme(val roofs: List<Color>, val wall: Color, val ground: Color, val road: Color, val grass: Color)

private fun townTheme(city: WorldArea) = when (city) {
    WorldArea.PORT -> TownTheme(listOf(Color(0xFF1565C0), Color(0xFF00838F), Color(0xFFEF6C00)), Color(0xFFF5EBDD), Color(0xFFE6D8B8), Color(0xFFD9C8A0), Color(0xFF8BC34A))
    WorldArea.FORTRESS -> TownTheme(listOf(Color(0xFF4E342E), Color(0xFF37474F), Color(0xFF8E1B1B)), Color(0xFFB0A89E), Color(0xFF9A9186), Color(0xFF857B70), Color(0xFF6E8B4A))
    WorldArea.SYLVARIA -> TownTheme(listOf(Color(0xFF4E7D3A), Color(0xFF6D4C41), Color(0xFF2E7D6B)), Color(0xFFEFE6D0), Color(0xFFC9D2A8), Color(0xFFB9B08A), Color(0xFF5E9E43))
    // Urbus: atap tanah liat merah, dinding batu pasir, paving bata hangat, rumput kering di luar
    WorldArea.URBUS -> TownTheme(listOf(Color(0xFFB4532A), Color(0xFF8D5A3B), Color(0xFF6B7D3A)), Color(0xFFEBD3B0), Color(0xFFDDB98C), Color(0xFFC9A27A), Color(0xFFB8A04E))
    // Archos: atap terakota, biru kerajaan & emas, dinding marmer krem, paving batu kapur terang
    WorldArea.ARCHOS -> TownTheme(listOf(Color(0xFFC0502E), Color(0xFF2F5D9C), Color(0xFFB8860B)), Color(0xFFF2EDE2), Color(0xFFDAD3C4), Color(0xFFC9BFAE), Color(0xFF7CB342))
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
    /** Rute A* menuju [target] (dihitung ulang bila target berubah). */
    var path: ArrayDeque<Offset> = ArrayDeque()
    var pathFor: Offset? = null
    var pendingNpc: TownNpc? = null
    var homeArmed = true
    /** Altar save point aktif lagi setelah menjauh. */
    var altarArmed = true
}

/** Login kembali di kota: muncul di depan altar save point. */
internal fun requestAltarSpawn(city: WorldArea) {
    val a = townAltarAt(city)
    TownReturn.put(city, Offset(a.x, a.y + 80f))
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
    onSavePoint: () -> Unit = {},
    onOpenPage: (Int) -> Unit = {},
    onToggleMount: () -> Unit = {},
    /** Layanan NPC yang diminta dari dunia 3D: nama NpcRole atau "KEY:<kunci NPC>". */
    service: String? = null,
    onServiceShown: () -> Unit = {},
    /** Tidak null = datang dari dunia 3D: tombol kembali ke 3D tampil. */
    onBack3d: (() -> Unit)? = null,
) {
    val colors = SaoTheme.colors
    val density = LocalDensity.current
    val layout = remember(city) { TownLayout(city) }
    citySize(city).let { TOWN_W = it.first; TOWN_H = it.second }
    /** Titik di depan pintu toko (di luar dinding, bisa dilalui). */
    fun shopDoor(role: NpcRole): Offset? = layout.buildings.firstOrNull { b -> b.sign != null && SHOP_SIGNS[b.sign] == role }
        ?.let { Offset(it.base.center.x, it.base.bottom + 26f) }
    val walker = remember(city) {
        TownWalker().also { w ->
            w.x = layout.spawn.x; w.y = layout.spawn.y
            // Kembali dari toko: muncul di depan pintu toko tsb (bukan di gerbang)
            TownReturn.take(city)?.let { p -> w.x = p.x; w.y = p.y; w.yaw = 0f; w.yawTarget = 0f }
            val a = townAltarAt(city)
            w.altarArmed = hypot(a.x - w.x, a.y - w.y) > 160f
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    /** Buka toko & ingat pintunya agar saat keluar berdiri di depan toko itu. */
    val openShopAt: (ShopTab) -> Unit = { tab ->
        val role = when (tab) { ShopTab.EQUIPMENT -> NpcRole.SMITH; ShopTab.ITEMS -> NpcRole.ALCHEMIST; ShopTab.SELL -> NpcRole.MERCHANT; else -> null }
        val door = role?.let { shopDoor(it) } ?: Offset(walker.x, walker.y)
        TownReturn.put(city, Offset(door.x, door.y + 40f))
        onOpenShop(tab)
    }
    var runTick by remember { mutableIntStateOf(0) }
    val villagers = remember(city, com.aincrad.launcher.ui.components.Gfx.quality) { makeVillagers(city, layout) }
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

    // Layanan NPC dari dunia 3D: langsung berdiri di depan NPC itu dan buka dialog/tokonya
    LaunchedEffect(service, walker) {
        val sv = service ?: return@LaunchedEffect
        if (sv.startsWith("KEY:")) {
            val key = sv.removePrefix("KEY:")
            layout.npcs.firstOrNull { it.npc.key == key }?.let { n -> walker.x = n.x; walker.y = n.y + 50f }
            npcsFor(city).firstOrNull { it.key == key }?.let { active = it }
        } else {
            val role = NpcRole.entries.firstOrNull { it.name == sv } ?: NpcRole.QUEST
            val n = layout.npcs.firstOrNull { it.npc.role == role }
            if (n != null) { walker.x = n.x; walker.y = n.y + 50f }
            when (role) {
                NpcRole.SMITH -> openShopAt(ShopTab.EQUIPMENT)
                NpcRole.ALCHEMIST -> openShopAt(ShopTab.ITEMS)
                NpcRole.MERCHANT -> openShopAt(ShopTab.SELL)
                else -> active = n?.npc ?: npcsFor(city).firstOrNull { it.role == role }
            }
        }
        onServiceShown()
    }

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
                // Archos: City Sprint +25% di dalam kota besar
                val speed = 260f * (1f + (currentCharacter.mountDef?.speedBonus ?: 0f)) * (if (walker.running) 1.6f else 1f) * (if (layout.archos) 1.25f else 1f)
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
                    if (walker.pathFor != t) {
                        walker.pathFor = t
                        walker.path = ArrayDeque(layout.findPath(Offset(walker.x, walker.y), t))
                    }
                    // Titik rute berikutnya (lewati yang sudah dekat)
                    while (walker.path.size > 1 && hypot(walker.path.first().x - walker.x, walker.path.first().y - walker.y) < 18f) walker.path.removeFirst()
                    val wp = walker.path.firstOrNull() ?: t
                    val d = hypot(t.x - walker.x, t.y - walker.y)
                    if (d < 12f) {
                        walker.path.clear()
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
                        val dw = hypot(wp.x - walker.x, wp.y - walker.y).coerceAtLeast(0.001f)
                        dx = (wp.x - walker.x) / dw
                        dy = (wp.y - walker.y) / dw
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
                        val n = villagerSpot(rnd, layout)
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
                // Altar save point
                if (insideNow == null) {
                    val alt = townAltarAt(city)
                    val da = hypot(alt.x - walker.x, alt.y - walker.y)
                    if (da > 170f) walker.altarArmed = true
                    if (walker.altarArmed && da < 95f) {
                        walker.altarArmed = false
                        onPlaySound(SaoSfx.ALERT)
                        android.widget.Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Titik simpan: ${city.label}"), android.widget.Toast.LENGTH_SHORT).show()
                        onSavePoint()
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
                // Tabrakan: bangunan/air + batang pohon/lampu + NPC diam + warga berjalan (hanya bila mendekat, agar tidak terjebak)
                fun bumps(nx: Float, ny: Float): Boolean {
                    if (layout.blocked(nx, ny)) return true
                    if (layout.smallObstacle(nx, ny) && !layout.smallObstacle(walker.x, walker.y)) return true
                    fun near(ox: Float, oy: Float, r: Float): Boolean {
                        val dNew = hypot(nx - ox, (ny - oy) * 1.5f); val dOld = hypot(walker.x - ox, (walker.y - oy) * 1.5f)
                        return dNew < r && dNew < dOld
                    }
                    if (layout.npcs.any { near(it.x, it.y, 34f) }) return true
                    if (villagers.any { near(it.x, it.y, 30f) }) return true
                    return false
                }
                if (moving) {
                    val nx = walker.x + dx * speed * dt
                    val ny = walker.y + dy * speed * dt
                    if (!bumps(nx, ny)) {
                        walker.x = nx
                        walker.y = ny
                    } else {
                        // Belok mengitari rintangan (kolam, bangunan) saat jalan otomatis maupun manual
                        val base = kotlin.math.atan2(dy, dx)
                        val step = speed * dt
                        val ok = floatArrayOf(0.7f, -0.7f, 1.3f, -1.3f, 1.9f, -1.9f).firstOrNull { off ->
                            val tx = walker.x + kotlin.math.cos(base + off) * step
                            val ty = walker.y + kotlin.math.sin(base + off) * step
                            !bumps(tx, ty)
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

            // Kanan atas: menu sama seperti open world (Status, Tas, Skill, Pet, Mount, Map) + kamera & tunggangan
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(10.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(Icons.Filled.MonetizationOn, Color(0xFFFFD54F), formatAmount(character.col))
                Pill(Icons.Filled.Diamond, Color(0xFF80DEEA), formatAmount(character.diamond))
                TownMenuButton(Icons.Filled.Person, "Status") { onPlaySound(SaoSfx.CLICK); onOpenStatus() }
                TownMenuButton(Icons.Filled.Backpack, "Tas") { onPlaySound(SaoSfx.CLICK); onOpenPage(1) }
                TownMenuButton(Icons.Filled.AutoAwesome, "Skill") { onPlaySound(SaoSfx.CLICK); onOpenPage(4) }
                TownMenuButton(Icons.Filled.Pets, "Pet") { onPlaySound(SaoSfx.CLICK); onOpenPage(2) }
                TownMenuButton(Icons.Filled.Speed, "Mount") { onPlaySound(SaoSfx.CLICK); onOpenPage(3) }
                TownMenuButton(Icons.Filled.Public, "Map") { onPlaySound(SaoSfx.CLICK); onOpenMap() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (character.ownedMounts.isNotEmpty()) TownMenuButton(Icons.Filled.Pets, if (character.mount != null) "Turun" else "Naik") { onPlaySound(SaoSfx.CLICK); onToggleMount() }
                TownMenuButton(Icons.Filled.Map, "Peta Kota") { onPlaySound(SaoSfx.CLICK); fullMap = true }
                TownMenuButton(Icons.Filled.ZoomOut, "Jauh") { camera.zoom = FieldCamera.zoomOut(camera.zoom) }
                TownMenuButton(Icons.Filled.ZoomIn, "Dekat") { camera.zoom = FieldCamera.zoomIn(camera.zoom) }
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
            }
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

        // Datang dari dunia 3D: kembali ke posisi semula di 3D (dunia tidak dimuat ulang)
        if (onBack3d != null) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xCC1E88E5), Color(0xCC7E57C2))))
                    .clickable { onPlaySound(SaoSfx.MENU_OPEN); onBack3d() }
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text("↩  KEMBALI KE DUNIA 3D", style = SaoTypography.chip, color = Color.White)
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
                look = character.displayLook,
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
    val maxV = if (com.aincrad.launcher.ui.components.Gfx.quality == 0) 10 else if (layout.archos) 40 else 24
    while (out.size < maxV && tries < 400) {
        tries++
        val p = villagerSpot(rnd, layout)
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

private fun villagerSpot(rnd: kotlin.random.Random, layout: TownLayout): Offset {
    val base = layout.walkSpots.getOrElse(rnd.nextInt(maxOf(1, layout.walkSpots.size))) { layout.plaza }
    return base + Offset((rnd.nextFloat() - 0.5f) * 80f, (rnd.nextFloat() - 0.5f) * 60f)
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
        // Rumput di luar & tanah di dalam kota
        drawRect(t.grass, topLeft = Offset(left - 10f, top - 10f), size = Size(halfW * 2 + 20f, halfH * 2 + 20f))
        drawRect(t.ground, topLeft = Offset(WALL, 300f), size = Size(TOWN_W - WALL * 2, TOWN_H - 300f - WALL))
        if (layout.tiles) {
            // Ubin batu (cobblestone; di benteng lebih besar & gelap) dengan sorot cahaya
            val tile = if (layout.fortress) 64f else 46f
            val x0 = maxOf(WALL, left - tile); val x1 = minOf(TOWN_W - WALL, left + halfW * 2 + tile)
            val y0 = maxOf(300f, top - tile); val y1 = minOf(TOWN_H - WALL, top + halfH * 2 + tile)
            var yy = (y0 / tile).toInt() * tile
            var rowI = (y0 / tile).toInt()
            while (yy < y1) {
                var xx = (x0 / tile).toInt() * tile + (if (rowI % 2 == 0) 0f else tile / 2)
                while (xx < x1) {
                    val hh = ((xx * 31 + yy * 17).toInt() and 0x7)
                    if (layout.fortress) {
                        drawRect(lerp(t.ground, Color.Black, 0.06f + hh * 0.015f), topLeft = Offset(xx + 2f, yy + 2f), size = Size(tile - 4f, tile - 4f))
                        drawRect(Color(0x14FFFFFF), topLeft = Offset(xx + 4f, yy + 4f), size = Size(tile - 10f, 4f))
                    } else {
                        drawRoundRect(lerp(t.ground, Color.Black, 0.05f + hh * 0.01f), topLeft = Offset(xx + 2f, yy + 2f), size = Size(tile - 4f, tile - 5f), cornerRadius = CornerRadius(12f))
                        drawRoundRect(Color(0x1FFFFFFF), topLeft = Offset(xx + 5f, yy + 4f), size = Size(tile - 16f, 6f), cornerRadius = CornerRadius(3f))
                    }
                    xx += tile
                }
                yy += tile; rowI++
            }
        } else {
            // Lantai hutan: rumput lembut dengan bercak lumut & rumpun kecil
            val step = 70f
            var yy = (maxOf(300f, top) / step).toInt() * step
            while (yy < minOf(TOWN_H - WALL, top + halfH * 2 + step)) {
                var xx = (maxOf(WALL, left) / step).toInt() * step
                while (xx < minOf(TOWN_W - WALL, left + halfW * 2 + step)) {
                    val h = ((xx * 13 + yy * 7).toInt() and 0xF)
                    drawCircle(lerp(t.ground, if (h % 2 == 0) Color(0xFF3E6B2E) else Color(0xFFE8F5C8), 0.12f), radius = 26f + h, center = Offset(xx + h * 3f, yy + h * 2f))
                    if (h < 5) for (g in 0 until 3) drawLine(Color(0xFF4C7F35), Offset(xx + g * 6f, yy + 30f), Offset(xx + g * 6f - 3f, yy + 18f), strokeWidth = 2f)
                    xx += step
                }
                yy += step
            }
        }
        // Pasir pantai
        layout.sand.forEach { sd ->
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFE9D9AE), Color(0xFFF4E7C3), Color(0xFFE3CF9C)), startX = sd.left, endX = sd.right), topLeft = sd.topLeft, size = sd.size)
            var yy = sd.top + 20f
            while (yy < sd.bottom) { drawCircle(Color(0x22806040), radius = 3f, center = Offset(sd.left + ((yy * 7) % sd.width), yy)); yy += 37f }
        }
        // Jalan
        val road = if (layout.sylvan) Color(0xFFB59A72) else t.road
        // Trotoar batu terang di kedua sisi jalan distrik + plaza kecil berpaving
        layout.avenues.forEach { rd ->
            val sw = rd.inflate(28f)
            drawRect(Color(0xFFD9D2C3), topLeft = sw.topLeft, size = sw.size)
            drawRect(Color(0x33000000), topLeft = sw.topLeft, size = sw.size, style = Stroke(3f))
        }
        layout.miniPlazas.forEach { c ->
            drawCircle(Color(0xFFDCD3C0), radius = 150f, center = c)
            drawCircle(Color(0xFFB9AE98), radius = 150f, center = c, style = Stroke(6f))
            drawCircle(Color(0xFFC7BCA6), radius = 95f, center = c, style = Stroke(4f))
        }
        layout.roads.forEach { rd ->
            if (layout.sylvan) {
                drawRoundRect(road, topLeft = rd.topLeft, size = rd.size, cornerRadius = CornerRadius(40f))
                drawRoundRect(Color(0x22000000), topLeft = rd.topLeft, size = rd.size, cornerRadius = CornerRadius(40f), style = Stroke(4f))
            } else {
                drawRect(road, topLeft = rd.topLeft, size = rd.size)
                if (rd.height > rd.width) {
                    drawRect(Color(0x22000000), topLeft = Offset(rd.left, rd.top), size = Size(6f, rd.height))
                    drawRect(Color(0x22000000), topLeft = Offset(rd.right - 6f, rd.top), size = Size(6f, rd.height))
                } else {
                    drawRect(Color(0x22000000), topLeft = Offset(rd.left, rd.top), size = Size(rd.width, 6f))
                    drawRect(Color(0x22000000), topLeft = Offset(rd.left, rd.bottom - 6f), size = Size(rd.width, 6f))
                }
            }
        }
        layout.rings.forEach { (c, rr) ->
            val ry = rr / 1.6f
            drawOval(road, topLeft = Offset(c.x - rr - 55f, c.y - ry - 34f), size = Size((rr + 55f) * 2, (ry + 34f) * 2), style = Stroke(110f / 1.3f))
        }
        // Taman berumput / lapangan
        layout.parks.forEach {
            if (layout.fortress) {
                drawRect(Color(0xFF8C7A62), topLeft = it.topLeft, size = it.size)
                drawRect(Color(0xFF5D4E3C), topLeft = it.topLeft, size = it.size, style = Stroke(8f))
            } else {
                drawRoundRect(lerp(t.grass, Color.White, 0.1f), topLeft = it.topLeft, size = it.size, cornerRadius = CornerRadius(20f))
                val n = (it.width / 60f).toInt()
                for (i in 0 until n) drawCircle(listOf(Color(0xFFF48FB1), Color(0xFFFFF176), Color.White)[i % 3], radius = 6f, center = Offset(it.left + 30f + i * 60f, it.center.y + if (i % 2 == 0) -18f else 18f))
            }
        }
        // Archos: teras utara, tebing, tangga, lantai arena latihan
        if (layout.archos) drawArchosGround(layout, w.time, left, top, left + halfW * 2f, top + halfH * 2f)
        // Alun-alun & landmark lantai
        val pr = layout.plazaR
        if (!layout.sylvan && !layout.archos) {
            drawCircle(lerp(t.road, Color.White, 0.15f), radius = pr, center = layout.plaza)
            drawCircle(Color(0x22000000), radius = pr, center = layout.plaza, style = Stroke(width = 6f))
            drawCircle(Color(0x18000000), radius = pr * 0.7f, center = layout.plaza, style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 14f))))
        }
        if (layout.archos) {
            drawArchosPlaza(layout, w.time)
        } else if (layout.fortress) {
            drawCircle(Color(0xFF5E5A56), radius = 130f, center = layout.plaza)
            drawCircle(Brush.radialGradient(listOf(Color(0x66FF7A2A), Color.Transparent), center = layout.plaza, radius = 280f), radius = 280f, center = layout.plaza)
        } else if (layout.sylvan) {
            drawCircle(Color(0xFF6FAF4E), radius = 150f, center = layout.plaza)
            for (i in 0 until 8) {
                val a = i * PI_F / 4f
                drawLine(Color(0xFF5B4030), layout.plaza, layout.plaza + Offset(cos(a) * 170f, sin(a) * 90f), strokeWidth = 18f, cap = StrokeCap.Round)
            }
        } else if (layout.urbus) {
            // Mosaik matahari batu merah + patung banteng di tengah
            drawCircle(Color(0xFFC0703E), radius = 170f, center = layout.plaza)
            for (i in 0 until 12) {
                val a = i * PI_F / 6f + w.time * 0.05f
                drawLine(if (i % 2 == 0) Color(0xFFF0C090) else Color(0xFF8E3B2E), layout.plaza + Offset(cos(a) * 60f, sin(a) * 36f), layout.plaza + Offset(cos(a) * 165f, sin(a) * 100f), strokeWidth = 14f, cap = StrokeCap.Round)
            }
            drawCircle(Color(0xFFFFD54F), radius = 56f, center = layout.plaza)
            drawCircle(Brush.radialGradient(listOf(Color(0x55FFB74D), Color.Transparent), center = layout.plaza, radius = 300f), radius = 300f, center = layout.plaza)
        } else if (layout.starter) {
            val glow = 0.85f + sin(w.time * 1.6f) * 0.15f
            drawCircle(Brush.radialGradient(listOf(Color(0x557FE7FF), Color.Transparent), center = layout.plaza, radius = 300f * glow), radius = 300f * glow, center = layout.plaza)
            drawOval(Color(0xFFE8E4DC), topLeft = layout.plaza - Offset(135f, 70f), size = Size(270f, 140f))
            drawOval(Brush.radialGradient(listOf(Color(0xFF9FE9F5), Color(0xFF3FB6C8), Color(0xFF1E6F86)), center = layout.plaza, radius = 125f), topLeft = layout.plaza - Offset(122f, 60f), size = Size(244f, 120f))
            for (i in 0 until 3) {
                val p = ((w.time * 0.5f + i / 3f) % 1f)
                drawOval(Color.White.copy(alpha = 0.35f * (1f - p)), topLeft = layout.plaza - Offset(60f + p * 55f, 28f + p * 26f), size = Size(120f + p * 110f, 56f + p * 52f), style = Stroke(width = 3f))
            }
        } else {
            // Pelabuhan: kolam bundar dengan patung jangkar & kompas di lantai
            for (i in 0 until 8) {
                val a = i * PI_F / 4f
                drawLine(Color(0x33204060), layout.plaza, layout.plaza + Offset(cos(a) * pr * 0.95f, sin(a) * pr * 0.95f), strokeWidth = if (i % 2 == 0) 6f else 3f)
            }
            drawCircle(Color(0xFF9E9E9E), radius = 92f, center = layout.plaza)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF81D4FA), Color(0xFF0288D1)), center = layout.plaza, radius = 80f), radius = 78f, center = layout.plaza)
            for (i in 0 until 3) {
                val p = ((w.time * 0.6f + i / 3f) % 1f)
                drawCircle(Color.White.copy(alpha = 0.4f * (1f - p)), radius = 20f + p * 55f, center = layout.plaza, style = Stroke(width = 3f))
            }
        }
        // Laut (berombak), sungai/kanal, lava
        layout.sea.forEach { r ->
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0277BD), Color(0xFF01447A)), startX = r.left, endX = r.left + 700f), topLeft = r.topLeft, size = r.size)
            // Buih di tepi pantai
            var yy = r.top
            while (yy < r.bottom) {
                val wv = sin(w.time * 1.8f + yy * 0.02f) * 10f
                drawLine(Color.White.copy(alpha = 0.55f), Offset(r.left + 6f + wv, yy), Offset(r.left + 6f + wv, yy + 26f), strokeWidth = 8f, cap = StrokeCap.Round)
                yy += 40f
            }
            // Riak ombak
            var wy = maxOf(r.top, top) + 30f
            while (wy < minOf(r.bottom, top + halfH * 2)) {
                var wx = r.left + 80f + ((wy * 3) % 120f)
                while (wx < minOf(r.right, left + halfW * 2)) {
                    val ph = sin(w.time * 1.5f + wx * 0.01f + wy * 0.02f)
                    drawArc(Color.White.copy(alpha = 0.18f + ph * 0.08f), 200f, 140f, false, topLeft = Offset(wx + ph * 8f, wy), size = Size(60f, 18f), style = Stroke(3f))
                    wx += 170f
                }
                wy += 70f
            }
        }
        layout.water.forEach { r ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0277BD)), startY = r.top, endY = r.bottom), topLeft = r.topLeft, size = r.size)
            drawRect(Color(0x55FFFFFF), topLeft = Offset(r.left + 6f, r.top), size = Size(4f, r.height))
            val sh = (sin(w.time * 2f) + 1f) / 2f
            drawRect(Color.White.copy(alpha = 0.12f + sh * 0.1f), topLeft = Offset(r.left + r.width * 0.4f, r.top), size = Size(r.width * 0.15f, r.height))
            if (layout.sylvan) {
                // Batu tepi sungai
                var yy = r.top + 30f
                while (yy < r.bottom) { drawOval(Color(0xFF7D7A70), topLeft = Offset(r.left - 14f, yy), size = Size(22f, 14f)); drawOval(Color(0xFF7D7A70), topLeft = Offset(r.right - 8f, yy + 40f), size = Size(22f, 14f)); yy += 110f }
            }
        }
        layout.lava.forEach { r ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFB300), Color(0xFFFF5722), Color(0xFFB71C1C)), startY = r.top, endY = r.bottom), topLeft = r.topLeft, size = r.size)
            drawRect(Brush.radialGradient(listOf(Color(0x55FF6E40), Color.Transparent), center = r.center, radius = maxOf(r.width, r.height)), topLeft = r.topLeft - Offset(40f, 40f), size = Size(r.width + 80f, r.height + 80f))
            for (i in 0 until (maxOf(r.width, r.height) / 90f).toInt()) {
                val p = ((w.time * 0.7f + i * 0.37f) % 1f)
                val bx = if (r.width > r.height) r.left + i * 90f + 30f else r.center.x
                val by = if (r.width > r.height) r.center.y else r.top + i * 90f + 30f
                drawCircle(Color(0xFFFFF176).copy(alpha = 0.7f * (1f - p)), radius = 4f + p * 10f, center = Offset(bx, by), style = Stroke(2f))
            }
            drawRect(Color(0xFF3A2E28), topLeft = Offset(r.left - 6f, r.top - 6f), size = Size(r.width + 12f, r.height + 12f), style = Stroke(10f))
        }
        // Pulau batu
        layout.islands.forEach { il ->
            drawOval(Color(0xFF6D665C), topLeft = il.topLeft - Offset(10f, 0f), size = Size(il.width + 20f, il.height + 20f))
            drawOval(Color(0xFF8D857A), topLeft = il.topLeft, size = Size(il.width, il.height - 10f))
            drawOval(Color.White.copy(alpha = 0.3f + sin(w.time * 2f) * 0.1f), topLeft = il.topLeft - Offset(16f, -10f), size = Size(il.width + 32f, il.height + 6f), style = Stroke(4f))
        }
        // Jembatan / dermaga kayu
        // Marka tengah putus-putus & zebra cross di persimpangan jalan distrik
        layout.avenues.forEach { rd ->
            if (rd.width > rd.height) { var x = rd.left + 20f; while (x < rd.right) { if (layout.crossings.none { it.contains(Offset(x, rd.center.y)) }) drawRect(Color(0x99FFFFFF), topLeft = Offset(x, rd.center.y - 3f), size = Size(50f, 6f)); x += 110f } }
            else { var y = rd.top + 20f; while (y < rd.bottom) { if (layout.crossings.none { it.contains(Offset(rd.center.x, y)) }) drawRect(Color(0x99FFFFFF), topLeft = Offset(rd.center.x - 3f, y), size = Size(6f, 50f)); y += 110f } }
        }
        layout.crossings.forEach { c ->
            for (i in 0 until 6) {
                drawRect(Color(0xDDFFFFFF), topLeft = Offset(c.left + 6f + i * (c.width - 12f) / 6f, c.top - 34f), size = Size((c.width - 12f) / 12f, 26f))
                drawRect(Color(0xDDFFFFFF), topLeft = Offset(c.left + 6f + i * (c.width - 12f) / 6f, c.bottom + 8f), size = Size((c.width - 12f) / 12f, 26f))
            }
        }

        layout.bridges.forEach { b ->
            drawRect(Color(0xFF8D6E63), topLeft = b.topLeft, size = b.size)
            if (b.width > b.height * 1.5f) {
                var xx = b.left
                while (xx < b.right) { drawLine(Color(0xFF5D4037), Offset(xx, b.top), Offset(xx, b.bottom), strokeWidth = 3f); xx += 18f }
                if (layout.port) {
                    var px2 = b.left + 60f
                    while (px2 < b.right) { drawRect(Color(0xFF4E342E), topLeft = Offset(px2, b.bottom), size = Size(10f, 24f)); px2 += 140f }
                }
            } else {
                var yy = b.top
                while (yy < b.bottom) { drawLine(Color(0xFF5D4037), Offset(b.left, yy), Offset(b.right, yy), strokeWidth = 3f); yy += 18f }
            }
            drawRect(Color(0xFF4E342E), topLeft = b.topLeft, size = Size(b.width, 6f))
            drawRect(Color(0xFF4E342E), topLeft = Offset(b.left, b.bottom - 6f), size = Size(b.width, 6f))
        }
        // Tembok kota
        drawTownWalls(layout)
        layout.gates.forEach { g -> drawRect(road, topLeft = g.rect.topLeft, size = g.rect.size) }

        // Objek urut kedalaman
        // Hanya objek di sekitar layar yang diurutkan & digambar (kota besar: ribuan objek)
        val right = left + halfW * 2f
        val bottom = top + halfH * 2f
        fun inView(x: Float, y: Float, mx: Float = 260f, up: Float = 700f) =
            x > left - mx && x < right + mx && y > top - 160f && y < bottom + up
        val items = ArrayList<TownDrawable>(128)
        layout.buildings.forEach { b ->
            if (b.base.right > left - 320f && b.base.left < right + 320f && b.base.bottom > top - 160f && b.base.top < bottom + 950f) items += BItem(b)
        }
        layout.trees.forEach { if (inView(it.x, it.y)) items += TreeItem(it) }
        layout.lamps.forEach { if (inView(it.x, it.y)) items += LampItem(it) }
        layout.npcs.forEach { if (inView(it.x, it.y)) items += NpcItem(it) }
        items += PlayerItem(w.y)
        villagers.forEach { if (inView(it.x, it.y)) items += VillagerItem(it) }
        if (layout.starter) items += CrystalItem(layout.plaza)
        if (layout.fortress) items += FlameItem(layout.plaza)
        if (layout.sylvan) items += WorldTreeItem(layout.plaza)
        if (layout.port) items += LighthouseItem(layout.lighthouse)
        layout.monument?.let { items += MonumentItem(it) }
        layout.props.forEach { if (inView(it.p.x, it.p.y, 1000f, 1300f)) items += PropItem(it) }
        items.sortBy { it.sortY }
        w.target?.let { tg ->
            val pulse = (w.time * 2f) % 1f
            drawOval(accent.copy(alpha = 1f - pulse), topLeft = Offset(tg.x - 20f - pulse * 14f, tg.y - 8f - pulse * 5f), size = Size(40f + pulse * 28f, 16f + pulse * 10f), style = Stroke(width = 3f))
        }
        items.forEach { d ->
            when (d) {
                is BItem -> if (d.b.style == BStyle.TREEHOUSE) drawTreehouse(d.b, w.time) else drawBuilding(d.b, tm, s)
                is TreeItem -> when (layout.treeKind) {
                    TreeKind.PALM -> drawPalm(d.p, w.time)
                    TreeKind.PINE -> drawPine(d.p, w.time)
                    TreeKind.OAK -> drawTownTree(d.p, w.time)
                }
                is PropItem -> drawProp(d.pr, w.time)
                is LampItem -> drawLamp(d.p, w.time)
                is NpcItem -> if (d.n.npc.role in SHOP_ROLES) {
                    // Penjual di dalam: tampilkan pintu bercahaya saja
                    val pulse = (sin(w.time * 3f) + 1f) / 2f
                    drawOval(Color(0xFFFFE082).copy(alpha = 0.25f + pulse * 0.3f), topLeft = Offset(d.n.x - 40f, d.n.y - 16f), size = Size(80f, 32f))
                } else {
                    val n = d.n
                    val isBoard = n.npc.key.startsWith("board")
                    if (!isBoard) drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(n.x - 26f, n.y - 7f), size = Size(52f, 14f))
                    if (!isBoard) drawAvatarAt(
                        n.npc.look, accent, Offset(n.x, n.y), PLAYER_HEIGHT,
                        AvatarPose(bob = sin(w.time * 2.4f + n.x) * 1.1f, blink = (w.time + n.x * 0.01f) % 4f > 3.85f, yaw = kotlin.math.atan2(w.x - n.x, 160f), pitch = 0.35f),
                        facing = if (n.x > w.x) -1f else 1f,
                    )
                    val bounce = sin(w.time * 4f) * 5f
                    val quest = n.npc.role == NpcRole.QUEST
                    val markY = n.y - PLAYER_HEIGHT - 26f + bounce
                    // Warna tanda: emas = Main Story (Tetua), biru = Side Story, ungu = Special Story
                    val markColor = when {
                        quest && character.questReady -> Color(0xFF66BB6A)
                        n.npc.key == com.aincrad.launcher.domain.model.SideQuests.DARK_KNIGHT -> Color(0xFFB388FF)
                        n.npc.key.startsWith("mayor") || isBoard -> Color(0xFFFFB74D)
                        n.npc.role == NpcRole.SIDE -> Color(0xFF4FC3F7)
                        else -> Color(0xFFFFD54F)
                    }
                    drawCircle(markColor, radius = 18f, center = Offset(n.x, markY))
                    drawCircle(Color(0xFF3E2723), radius = 18f, center = Offset(n.x, markY), style = Stroke(width = 2.5f))
                    val mark = if (quest && character.questReady) "?" else n.sign
                    val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(mark), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = (16f / s).sp, color = Color(0xFF3E2723)))
                    drawText(l, topLeft = Offset(n.x - l.size.width / 2f, markY - l.size.height / 2f))
                    tag(tm, n.npc.name, n.npc.titleText, n.x, n.y + 6f, s)
                }
                is PlayerItem -> com.aincrad.launcher.ui.components.asHero { drawTownPlayer(w, character, playerName, accent, tm, s) }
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
        if (layout.sylvan) drawFireflies(left, top, halfW * 2, halfH * 2, w.time)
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
        run = if (w.running) 1f else 0f,
        bob = if (w.walking) 0f else sin(w.time * 2.6f) * 1.1f,
        blink = w.time % 3.6f > 3.45f,
        mounted = mount != null,
        yaw = w.yaw,
        pitch = 0.35f,
    )
    var headY = w.y - PLAYER_HEIGHT
    if (mount == null) {
        drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(w.x - 26f, w.y - 7f), size = Size(52f, 14f))
        drawAvatarAt(character.displayLook, accent, Offset(w.x, w.y), PLAYER_HEIGHT, pose, w.facing)
    } else {
        val saddle = w.y - mount.kind.riderHeight()
        val bounce = if (w.walking) abs(sin(w.phase)) * 4f else 0f
        drawMountedAt(mount.kind, character.displayLook, accent, Offset(w.x, w.y), mount.kind.saddleHeight(), PLAYER_HEIGHT, w.yaw, w.phase, w.walking, w.time, pose)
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
    val stone = b.style == BStyle.STONE
    val beam = if (stone) Color(0xFF3A3530) else Color(0xFF5D4037)
    if (stone) {
        // Dinding batu blok (benteng)
        var yy = wallTop + 10f
        var rr = 0
        while (yy < front - baseH) {
            drawLine(Color(0x33000000), Offset(r.left, yy), Offset(r.right, yy), strokeWidth = 2f)
            var xx = r.left + (if (rr % 2 == 0) 0f else 26f)
            while (xx < r.right) { drawLine(Color(0x26000000), Offset(xx, yy), Offset(xx, yy + 22f), strokeWidth = 2f); xx += 52f }
            yy += 22f; rr++
        }
        drawLine(beam, Offset(r.left, wallTop + 6f), Offset(r.right, wallTop + 6f), strokeWidth = 8f)
    } else {
        // Rangka kayu (gaya Tudor) dengan bayangan
        drawLine(beam, Offset(r.left, wallTop + 6f), Offset(r.right, wallTop + 6f), strokeWidth = 10f)
        drawLine(beam, Offset(r.left, wallTop + b.wallH * 0.44f), Offset(r.right, wallTop + b.wallH * 0.44f), strokeWidth = 7f)
        var px = r.left
        while (px <= r.right + 1f) {
            drawLine(Color(0x33000000), Offset(px + 4f, wallTop), Offset(px + 4f, front - baseH), strokeWidth = 6f)
            drawLine(beam, Offset(px, wallTop), Offset(px, front - baseH), strokeWidth = 6f)
            px += r.width / 4f
        }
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
        if (!stone) drawRect(Color(0xFF8D4F3A), topLeft = Offset(wx - 2f, wy + wh + 6f), size = Size(ww + 4f, 9f))
        if (!stone) for (f in 0 until 3) drawCircle(listOf(Color(0xFFE57373), Color(0xFFFFF176), Color(0xFFBA68C8))[f], radius = 4f, center = Offset(wx + ww * (0.2f + f * 0.3f), wy + wh + 4f))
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
            "TAVERN" -> "🍺 KEDAI"
            "DRAGON" -> "♦ SARANG NAGA"
            "MAYOR" -> "★ BALAI WALIKOTA"
            "ROYAL" -> "♛ ISTANA KERAJAAN"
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
    layout.sand.forEach { drawRect(Color(0xFFF1E2B8), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
    layout.roads.forEach { drawRect(Color(0xFFCBB68D), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
    layout.rings.forEach { (c, rr) -> drawOval(Color(0xFFCBB68D), topLeft = p(c.x - rr, c.y - rr / 1.6f), size = Size(rr * 2 * k, rr / 1.6f * 2 * k), style = Stroke(70f * k)) }
    if (layout.archos) {
        val c = p(layout.plaza.x, layout.plaza.y)
        drawOval(Color(0xFFE8DFC8), topLeft = c - Offset((CANAL_RX - CANAL_W) * k, (CANAL_RY - CANAL_W) * k), size = Size((CANAL_RX - CANAL_W) * 2f * k, (CANAL_RY - CANAL_W) * 2f * k))
        drawOval(Color(0xFF64B5F6), topLeft = c - Offset((CANAL_RX - CANAL_W / 2f) * k, (CANAL_RY - CANAL_W / 2f) * k), size = Size((CANAL_RX - CANAL_W / 2f) * 2f * k, (CANAL_RY - CANAL_W / 2f) * 2f * k), style = Stroke(CANAL_W * k))
        layout.terrace?.let { tr0 -> drawRect(Color(0x22FFFFFF), topLeft = p(tr0.left, tr0.top), size = Size(tr0.width * k, tr0.height * k)) }
        layout.cliffs.forEach { drawRect(Color(0xFF7D7468), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
        drawCircle(Color(0xFF80DEEA), radius = 120f * k, center = c)
    } else {
        drawCircle(Color(0xFFCBB68D), radius = layout.plazaR * k, center = p(layout.plaza.x, layout.plaza.y))
        drawCircle(Color(0xFF64B5F6), radius = (if (layout.starter) 120f else 80f) * k, center = p(layout.plaza.x, layout.plaza.y))
    }
    if (layout.starter) {
        val c = p(layout.plaza.x, layout.plaza.y)
        val d = maxOf(5f, 50f * k)
        drawPath(Path().apply { moveTo(c.x, c.y - d * 1.6f); lineTo(c.x + d, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d, c.y); close() }, Color(0xFF26C6DA))
        layout.monument?.let { m -> drawRect(Color(0xFF212121), topLeft = p(m.left, m.top), size = Size(m.width * k, m.height * k)) }
    }
    (layout.water + layout.sea).forEach { r0 ->
        val r = Rect(r0.left, r0.top, minOf(r0.right, TOWN_W), minOf(r0.bottom, TOWN_H))
        drawRect(Color(0xFF64B5F6), topLeft = p(r.left, r.top), size = Size(r.width * k, r.height * k))
    }
    layout.lava.forEach { drawRect(Color(0xFFFF7043), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
    layout.islands.forEach { drawOval(Color(0xFF8D857A), topLeft = p(it.left, it.top), size = Size(it.width * k, it.height * k)) }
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
            val l = tm.measure(com.aincrad.launcher.ui.i18n.tr(n.npc.titleText), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = Color(0xFF4E342E)))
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
    // Altar save point
    run {
        val a = townAltarAt(layout.city)
        val c = p(a.x, a.y)
        val d = if (labels) 10f else 6f
        drawCircle(Color(0x5580DEEA), radius = d * 1.4f, center = c)
        drawPath(Path().apply { moveTo(c.x, c.y - d); lineTo(c.x + d * 0.7f, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d * 0.7f, c.y); close() }, Color(0xFF26C6DA))
        drawPath(Path().apply { moveTo(c.x, c.y - d); lineTo(c.x + d * 0.7f, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d * 0.7f, c.y); close() }, Color.White, style = Stroke(1.2f))
        if (labels) {
            val l = tm.measure(com.aincrad.launcher.ui.i18n.tr("Save Point"), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFF00838F)))
            drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y + d + 1f))
        }
    }
    // Pemain: lingkaran besar + panah arah hadap
    val me = p(w.x, w.y)
    val pr = if (labels) 13f else 8f
    drawCircle(Color(0x66E53935), radius = pr * 1.6f, center = me)
    drawCircle(Color.White, radius = pr, center = me)
    drawCircle(Color(0xFFE53935), radius = pr * 0.72f, center = me)
    val tip = Offset(me.x + sin(w.yaw) * pr * 2f, me.y + cos(w.yaw) * pr * 2f)
    drawPath(Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(me.x + sin(w.yaw + 2.5f) * pr, me.y + cos(w.yaw + 2.5f) * pr)
        lineTo(me.x + sin(w.yaw - 2.5f) * pr, me.y + cos(w.yaw - 2.5f) * pr)
        close()
    }, Color.White)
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

private class PropItem(val pr: Prop) : TownDrawable { override val sortY get() = pr.p.y }

/** Tembok kota sesuai gaya: batu (kota biasa), benteng (lebih tebal & menara), pagar kayu (desa elf). */
private fun DrawScope.drawTownWalls(layout: TownLayout) {
    val t = layout.theme
    val east = !layout.openEast
    if (layout.wallStyle == WallStyle.PALISADE) {
        // Pagar kayu runcing + semak di kakinya
        fun stakes(x0: Float, y0: Float, x1: Float, y1: Float) {
            val len = hypot(x1 - x0, y1 - y0)
            var d = 0f
            while (d < len) {
                val f = d / len
                val x = x0 + (x1 - x0) * f
                val y = y0 + (y1 - y0) * f
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037)), startX = x - 10f, endX = x + 10f), topLeft = Offset(x - 10f, y - 70f), size = Size(20f, 70f))
                drawPath(Path().apply { moveTo(x - 10f, y - 70f); lineTo(x, y - 92f); lineTo(x + 10f, y - 70f); close() }, Color(0xFF6D4C41))
                d += 24f
            }
            drawLine(Color(0xFF4E342E), Offset(x0, y0 - 50f), Offset(x1, y1 - 50f), strokeWidth = 6f)
        }
        drawRect(Color(0xFF3F6B2E), topLeft = Offset(0f, 300f - WALL), size = Size(TOWN_W, WALL - 20f))
        drawRect(Color(0xFF3F6B2E), topLeft = Offset(0f, TOWN_H - WALL + 20f), size = Size(TOWN_W, WALL))
        drawRect(Color(0xFF3F6B2E), topLeft = Offset(0f, 300f - WALL), size = Size(WALL - 20f, TOWN_H))
        drawRect(Color(0xFF3F6B2E), topLeft = Offset(TOWN_W - WALL + 20f, 300f - WALL), size = Size(WALL, TOWN_H))
        stakes(40f, 290f, TOWN_W - 40f, 290f)
        stakes(40f, TOWN_H - 30f, TOWN_W - 40f, TOWN_H - 30f)
        stakes(45f, 300f, 45f, TOWN_H - 30f)
        stakes(TOWN_W - 45f, 300f, TOWN_W - 45f, TOWN_H - 30f)
        return
    }
    val fort = layout.wallStyle == WallStyle.FORTRESS
    val wallC = lerp(t.wall, Color.Gray, if (fort) 0.2f else 0.5f).let { if (fort) lerp(it, Color.Black, 0.25f) else it }
    drawRect(Brush.verticalGradient(listOf(lerp(wallC, Color.White, 0.25f), wallC), startY = 300f - WALL, endY = 300f), topLeft = Offset(0f, 300f - WALL), size = Size(TOWN_W, WALL))
    drawRect(Brush.verticalGradient(listOf(lerp(wallC, Color.White, 0.2f), lerp(wallC, Color.Black, 0.25f)), startY = TOWN_H - WALL, endY = TOWN_H), topLeft = Offset(0f, TOWN_H - WALL), size = Size(if (east) TOWN_W else (TOWN_W - CORE_W) / 2f + 1500f, WALL))
    drawRect(wallC, topLeft = Offset(0f, 300f - WALL), size = Size(WALL, TOWN_H - 300f + WALL))
    if (east) drawRect(wallC, topLeft = Offset(TOWN_W - WALL, 300f - WALL), size = Size(WALL, TOWN_H - 300f + WALL))
    val merlon = if (fort) 40f else 30f
    var bx = 0f
    while (bx < TOWN_W) {
        if (east || bx < 1500f) {
            drawRect(lerp(wallC, Color.White, 0.15f), topLeft = Offset(bx, TOWN_H - WALL - 22f), size = Size(merlon, 22f))
            drawRect(lerp(wallC, Color.Black, 0.3f), topLeft = Offset(bx + merlon, TOWN_H - WALL - 18f), size = Size(6f, 18f))
        }
        if (east || bx < 1800f) drawRect(lerp(wallC, Color.White, 0.15f), topLeft = Offset(bx, 300f - WALL - 22f), size = Size(merlon, 22f))
        bx += merlon * 2
    }
    var by = 300f
    while (by < TOWN_H - WALL) {
        drawLine(Color(0x22000000), Offset(0f, by), Offset(WALL, by), strokeWidth = 2f)
        if (east) drawLine(Color(0x22000000), Offset(TOWN_W - WALL, by), Offset(TOWN_W, by), strokeWidth = 2f)
        by += 30f
    }
    val towers = mutableListOf(Offset(0f, 210f), Offset(0f, TOWN_H - 140f))
    if (east) { towers += Offset(TOWN_W - 140f, 210f); towers += Offset(TOWN_W - 140f, TOWN_H - 140f) }
    if (fort) {
        var tx = 1100f
        while (tx < TOWN_W - 500f) { towers += Offset(tx, 210f); tx += 1100f }
        var ty = 900f
        while (ty < TOWN_H - 500f) { towers += Offset(0f, ty); towers += Offset(TOWN_W - 140f, ty); ty += 900f }
    }
    towers.forEach { o ->
        val ts = if (fort) 160f else 140f
        drawRect(Brush.horizontalGradient(listOf(lerp(wallC, Color.White, 0.1f), lerp(wallC, Color.Black, 0.3f)), startX = o.x, endX = o.x + ts), topLeft = o, size = Size(ts, ts))
        if (fort) {
            for (i in 0 until 4) drawRect(lerp(wallC, Color.White, 0.2f), topLeft = o + Offset(i * 42f, -24f), size = Size(28f, 26f))
            drawRect(Color(0xFF8E1B1B), topLeft = o + Offset(ts / 2f - 3f, -110f), size = Size(6f, 90f))
            drawPath(Path().apply { moveTo(o.x + ts / 2f + 3f, o.y - 110f); lineTo(o.x + ts / 2f + 60f, o.y - 95f); lineTo(o.x + ts / 2f + 3f, o.y - 75f); close() }, Color(0xFFB71C1C))
        } else {
            drawRect(lerp(t.roofs[0], Color.Black, 0.2f), topLeft = o + Offset(10f, -40f), size = Size(120f, 50f))
        }
    }
}

private fun DrawScope.drawPalm(p: Offset, time: Float) {
    val sway = sin(time * 0.9f + p.x * 0.01f) * 5f
    drawOval(Color(0x44000000), topLeft = Offset(p.x - 30f, p.y - 10f), size = Size(90f, 22f))
    val trunk = Path().apply { moveTo(p.x - 9f, p.y); quadraticTo(p.x - 4f, p.y - 80f, p.x + 14f + sway, p.y - 170f); lineTo(p.x + 24f + sway, p.y - 168f); quadraticTo(p.x + 8f, p.y - 80f, p.x + 9f, p.y); close() }
    drawPath(trunk, Brush.horizontalGradient(listOf(Color(0xFFBCA27C), Color(0xFF7B5E3B)), startX = p.x - 9f, endX = p.x + 24f))
    for (i in 0 until 6) drawLine(Color(0x33000000), Offset(p.x - 6f + i * 3.5f, p.y - 25f - i * 25f), Offset(p.x + 8f + i * 3.5f, p.y - 22f - i * 25f), strokeWidth = 2f)
    val top = Offset(p.x + 19f + sway, p.y - 172f)
    for (i in 0 until 7) {
        val a = -PI_F + i * PI_F / 6f + sin(time + i) * 0.05f
        val tip = top + Offset(cos(a) * 95f, sin(a) * 40f + 45f)
        drawPath(Path().apply { moveTo(top.x, top.y); quadraticTo(top.x + cos(a) * 55f, top.y + sin(a) * 40f - 25f, tip.x, tip.y); quadraticTo(top.x + cos(a) * 45f, top.y + sin(a) * 30f, top.x, top.y + 6f); close() },
            if (i % 2 == 0) Color(0xFF2E7D32) else Color(0xFF43A047))
    }
    drawCircle(Color(0xFF6D4C41), radius = 7f, center = top + Offset(-6f, 8f))
    drawCircle(Color(0xFF5D4037), radius = 7f, center = top + Offset(6f, 10f))
}

private fun DrawScope.drawPine(p: Offset, time: Float) {
    drawOval(Color(0x44000000), topLeft = Offset(p.x - 34f, p.y - 10f), size = Size(90f, 22f))
    drawRect(Color(0xFF4E342E), topLeft = Offset(p.x - 7f, p.y - 40f), size = Size(14f, 42f))
    val sway = sin(time * 0.7f + p.x * 0.01f) * 2f
    for (i in 0 until 4) {
        val w = 70f - i * 14f
        val y = p.y - 30f - i * 38f
        drawPath(Path().apply { moveTo(p.x - w + sway * i * 0.3f, y); lineTo(p.x + sway * i, y - 70f); lineTo(p.x + w + sway * i * 0.3f, y); close() },
            Brush.horizontalGradient(listOf(Color(0xFF2E5D3A), Color(0xFF1B3D26)), startX = p.x - w, endX = p.x + w))
        drawLine(Color(0xCCEFF4F7), Offset(p.x - w * 0.7f, y - 6f), Offset(p.x - w * 0.2f, y - 30f), strokeWidth = 3f)
    }
}

/** Rumah pohon elf: batang tebal, rumah bulat di atas, tangga spiral ke pintu bawah. */
private fun DrawScope.drawTreehouse(b: Building, time: Float) {
    val r = b.base
    val cx = r.center.x
    val front = r.bottom
    drawOval(Color(0x44000000), topLeft = Offset(r.left - 10f, front - 20f), size = Size(r.width + 60f, 44f))
    // Akar & batang
    drawPath(Path().apply {
        moveTo(cx - 60f, front); quadraticTo(cx - 30f, front - 60f, cx - 34f, front - 190f)
        lineTo(cx + 34f, front - 190f); quadraticTo(cx + 30f, front - 60f, cx + 60f, front); close()
    }, Brush.horizontalGradient(listOf(Color(0xFFA1887F), Color(0xFF6D4C41), Color(0xFF3E2723)), startX = cx - 60f, endX = cx + 60f))
    // Pintu kecil di batang
    drawRoundRect(Color(0xFF3E2723), topLeft = Offset(cx - 18f, front - 62f), size = Size(36f, 60f), cornerRadius = CornerRadius(18f, 18f))
    drawCircle(Color(0xFFFFC94A), radius = 3.5f, center = Offset(cx + 10f, front - 32f))
    // Rumah bulat di atas
    val hy = front - 250f
    drawOval(Brush.verticalGradient(listOf(lerp(b.wall, Color.White, 0.15f), lerp(b.wall, Color.Black, 0.2f)), startY = hy - 60f, endY = hy + 60f), topLeft = Offset(cx - r.width / 2f, hy - 60f), size = Size(r.width, 120f))
    drawRect(Color(0xFF6D4C41), topLeft = Offset(cx - r.width / 2f - 10f, hy + 44f), size = Size(r.width + 20f, 12f))
    for (i in 0 until 2) {
        val wx = cx - r.width * 0.3f + i * r.width * 0.42f
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4), Color(0xFFFFB74D)), center = Offset(wx + 12f, hy), radius = 16f), radius = 15f, center = Offset(wx + 12f, hy))
        drawCircle(Color(0xFF5D4037), radius = 15f, center = Offset(wx + 12f, hy), style = Stroke(4f))
    }
    // Atap daun berbentuk kerucut
    drawPath(Path().apply { moveTo(cx - r.width / 2f - 26f, hy - 40f); quadraticTo(cx, hy - 200f, cx + r.width / 2f + 26f, hy - 40f); close() },
        Brush.verticalGradient(listOf(lerp(b.roof, Color.White, 0.15f), lerp(b.roof, Color.Black, 0.25f)), startY = hy - 160f, endY = hy - 40f))
    drawCircle(Color(0x66C5E1A5), radius = 30f, center = Offset(cx - 30f, hy - 110f))
    // Lentera gantung
    val f = 0.8f + sin(time * 4f + cx) * 0.2f
    drawLine(Color(0xFF4E342E), Offset(cx + r.width / 2f, hy + 50f), Offset(cx + r.width / 2f, hy + 80f), strokeWidth = 2f)
    drawCircle(Color(0x66FFE082), radius = 22f * f, center = Offset(cx + r.width / 2f, hy + 90f))
    drawCircle(Color(0xFFFFE082), radius = 7f, center = Offset(cx + r.width / 2f, hy + 90f))
    // Tangga spiral
    for (i in 0 until 7) {
        val a = i * 0.9f
        val sx = cx + cos(a) * 46f
        val sy = front - 30f - i * 28f
        drawRect(Color(0xFF8D6E63), topLeft = Offset(sx - 16f, sy), size = Size(32f, 7f))
    }
}

private fun DrawScope.drawProp(pr: Prop, time: Float) {
    val p = pr.p
    val fx = if (pr.flip) -1f else 1f
    when (pr.kind) {
        PropKind.SHIP -> {
            val bob = sin(time * 1.2f + p.x) * 4f
            val c = p + Offset(0f, bob)
            drawOval(Color(0x33002040), topLeft = Offset(c.x - 200f, c.y - 10f), size = Size(400f, 50f))
            val hull = Path().apply {
                moveTo(c.x - 190f * fx, c.y - 60f); lineTo(c.x + 210f * fx, c.y - 70f)
                quadraticTo(c.x + 170f * fx, c.y + 10f, c.x + 110f * fx, c.y + 14f)
                lineTo(c.x - 140f * fx, c.y + 14f); quadraticTo(c.x - 190f * fx, c.y - 10f, c.x - 190f * fx, c.y - 60f); close()
            }
            drawPath(hull, Brush.verticalGradient(listOf(Color(0xFF8D5A3B), Color(0xFF4E2E1C)), startY = c.y - 70f, endY = c.y + 14f))
            drawLine(Color(0xFFFFD54F), Offset(c.x - 180f * fx, c.y - 44f), Offset(c.x + 190f * fx, c.y - 52f), strokeWidth = 5f)
            for (i in 0 until 6) drawCircle(Color(0xFF2B1B12), radius = 6f, center = Offset(c.x + (-120f + i * 45f) * fx, c.y - 28f))
            listOf(-60f, 70f).forEachIndexed { k, mx ->
                val x = c.x + mx * fx
                val h = if (k == 0) 260f else 300f
                drawLine(Color(0xFF5D4037), Offset(x, c.y - 60f), Offset(x, c.y - 60f - h), strokeWidth = 8f)
                val sw = sin(time * 0.8f + k) * 6f
                drawPath(Path().apply {
                    moveTo(x - 70f, c.y - 80f - h * 0.85f); quadraticTo(x + sw, c.y - 60f - h * 0.95f, x + 70f, c.y - 80f - h * 0.85f)
                    lineTo(x + 64f, c.y - 90f - h * 0.35f); quadraticTo(x + sw + 10f, c.y - 70f - h * 0.3f, x - 64f, c.y - 90f - h * 0.35f); close()
                }, Brush.horizontalGradient(listOf(Color(0xFFFFFDF5), Color(0xFFE6DCC6)), startX = x - 70f, endX = x + 70f))
                drawPath(Path().apply { moveTo(x, c.y - 60f - h); lineTo(x + 40f * fx, c.y - 48f - h); lineTo(x, c.y - 36f - h); close() }, Color(0xFF1565C0))
            }
        }
        PropKind.BOAT -> {
            val bob = sin(time * 1.6f + p.x) * 3f
            val c = p + Offset(0f, bob)
            drawPath(Path().apply { moveTo(c.x - 60f, c.y - 20f); lineTo(c.x + 60f, c.y - 20f); quadraticTo(c.x + 50f, c.y + 8f, c.x, c.y + 10f); quadraticTo(c.x - 50f, c.y + 8f, c.x - 60f, c.y - 20f); close() }, Color(0xFF8D6E63))
            drawLine(Color(0xFF5D4037), Offset(c.x - 56f, c.y - 18f), Offset(c.x + 56f, c.y - 18f), strokeWidth = 4f)
            drawLine(Color(0xFFBCAAA4), Offset(c.x - 30f * fx, c.y - 16f), Offset(c.x + 70f * fx, c.y + 14f), strokeWidth = 3f)
        }
        PropKind.STALL -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 60f, p.y - 10f), size = Size(120f, 22f))
            drawRect(Color(0xFF8D6E63), topLeft = Offset(p.x - 52f, p.y - 46f), size = Size(104f, 42f))
            listOf(Color(0xFF90CAF9), Color(0xFFFFCC80), Color(0xFFEF9A9A)).forEachIndexed { i, cc -> drawOval(cc, topLeft = Offset(p.x - 44f + i * 30f, p.y - 58f), size = Size(26f, 14f)) }
            drawLine(Color(0xFF5D4037), Offset(p.x - 50f, p.y - 46f), Offset(p.x - 50f, p.y - 120f), strokeWidth = 5f)
            drawLine(Color(0xFF5D4037), Offset(p.x + 50f, p.y - 46f), Offset(p.x + 50f, p.y - 120f), strokeWidth = 5f)
            for (i in 0 until 5) drawRect(if (i % 2 == 0) Color(0xFFE53935) else Color(0xFFFFF8E1), topLeft = Offset(p.x - 60f + i * 24f, p.y - 132f), size = Size(24f, 26f))
            for (i in 0 until 5) drawArc(if (i % 2 == 0) Color(0xFFE53935) else Color(0xFFFFF8E1), 0f, 180f, true, topLeft = Offset(p.x - 60f + i * 24f, p.y - 118f), size = Size(24f, 16f))
        }
        PropKind.CRATES -> {
            fun crate(x: Float, y: Float, s: Float) {
                drawRect(Color(0xFFA1785A), topLeft = Offset(x - s / 2f, y - s), size = Size(s, s))
                drawRect(Color(0xFF6D4C41), topLeft = Offset(x - s / 2f, y - s), size = Size(s, s), style = Stroke(4f))
                drawLine(Color(0xFF6D4C41), Offset(x - s / 2f, y - s), Offset(x + s / 2f, y), strokeWidth = 4f)
            }
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 50f, p.y - 8f), size = Size(100f, 18f))
            crate(p.x - 22f, p.y, 44f); crate(p.x + 22f, p.y, 44f); crate(p.x, p.y - 44f, 40f)
        }
        PropKind.BARRELS -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 40f, p.y - 8f), size = Size(80f, 18f))
            listOf(-18f, 18f).forEach { dx ->
                drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF8D6E63), Color(0xFF4E342E)), startX = p.x + dx - 16f, endX = p.x + dx + 16f), topLeft = Offset(p.x + dx - 16f, p.y - 46f), size = Size(32f, 46f), cornerRadius = CornerRadius(10f))
                drawLine(Color(0xFF37474F), Offset(p.x + dx - 16f, p.y - 36f), Offset(p.x + dx + 16f, p.y - 36f), strokeWidth = 3f)
                drawLine(Color(0xFF37474F), Offset(p.x + dx - 16f, p.y - 10f), Offset(p.x + dx + 16f, p.y - 10f), strokeWidth = 3f)
            }
        }
        PropKind.NETS -> {
            drawLine(Color(0xFF5D4037), Offset(p.x - 40f, p.y), Offset(p.x - 40f, p.y - 90f), strokeWidth = 6f)
            drawLine(Color(0xFF5D4037), Offset(p.x + 40f, p.y), Offset(p.x + 40f, p.y - 90f), strokeWidth = 6f)
            drawLine(Color(0xFF5D4037), Offset(p.x - 44f, p.y - 88f), Offset(p.x + 44f, p.y - 88f), strokeWidth = 5f)
            for (i in 0 until 7) drawLine(Color(0x99CFD8DC), Offset(p.x - 36f + i * 12f, p.y - 86f), Offset(p.x - 30f + i * 10f, p.y - 30f), strokeWidth = 1.5f)
            for (j in 0 until 4) drawLine(Color(0x99CFD8DC), Offset(p.x - 36f, p.y - 76f + j * 13f), Offset(p.x + 36f, p.y - 72f + j * 13f), strokeWidth = 1.5f)
        }
        PropKind.ANCHOR -> Unit
        PropKind.DUMMY -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 22f, p.y - 6f), size = Size(44f, 12f))
            drawLine(Color(0xFF6D4C41), p, p - Offset(0f, 90f), strokeWidth = 8f)
            drawLine(Color(0xFF6D4C41), p - Offset(34f, 64f), p - Offset(-34f, 64f), strokeWidth = 7f)
            drawRoundRect(Color(0xFFD7B98E), topLeft = Offset(p.x - 18f, p.y - 80f), size = Size(36f, 46f), cornerRadius = CornerRadius(8f))
            drawCircle(Color(0xFFD7B98E), radius = 15f, center = p - Offset(0f, 100f))
            drawLine(Color(0xFFB71C1C), Offset(p.x - 10f, p.y - 62f), Offset(p.x + 10f, p.y - 50f), strokeWidth = 3f)
        }
        PropKind.WEAPON_RACK -> {
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 60f, p.y - 12f), size = Size(120f, 12f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 60f, p.y - 80f), size = Size(120f, 8f))
            for (i in 0 until 5) {
                val x = p.x - 48f + i * 24f
                drawLine(Color(0xFFCFD8DC), Offset(x, p.y - 12f), Offset(x, p.y - 110f), strokeWidth = 4f)
                if (i % 2 == 0) drawPath(Path().apply { moveTo(x - 7f, p.y - 110f); lineTo(x, p.y - 126f); lineTo(x + 7f, p.y - 110f); close() }, Color(0xFFCFD8DC))
                else drawCircle(Color(0xFF8D6E63), radius = 7f, center = Offset(x, p.y - 112f))
            }
        }
        PropKind.ANVIL -> {
            val f = 0.8f + sin(time * 8f + p.x) * 0.2f
            drawCircle(Brush.radialGradient(listOf(Color(0x66FF7A2A), Color.Transparent), center = p - Offset(0f, 30f), radius = 90f * f), radius = 90f * f, center = p - Offset(0f, 30f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 20f, p.y - 30f), size = Size(40f, 30f))
            drawPath(Path().apply { moveTo(p.x - 40f, p.y - 30f); lineTo(p.x + 46f, p.y - 30f); lineTo(p.x + 30f, p.y - 50f); lineTo(p.x - 30f, p.y - 50f); close() }, Color(0xFF37474F))
            drawRect(Color(0xFF546E7A), topLeft = Offset(p.x - 30f, p.y - 54f), size = Size(60f, 6f))
            for (i in 0 until 3) {
                val ph = (time * 2f + i * 0.33f) % 1f
                drawCircle(Color(0xFFFFD54F).copy(alpha = 1f - ph), radius = 3f, center = Offset(p.x + (i - 1) * 18f * ph, p.y - 56f - ph * 40f))
            }
        }
        PropKind.MINE -> {
            drawOval(Color(0x44000000), topLeft = Offset(p.x - 120f, p.y - 20f), size = Size(240f, 50f))
            drawPath(Path().apply { moveTo(p.x - 130f, p.y); quadraticTo(p.x - 120f, p.y - 190f, p.x, p.y - 210f); quadraticTo(p.x + 120f, p.y - 190f, p.x + 130f, p.y); close() },
                Brush.verticalGradient(listOf(Color(0xFF8D857A), Color(0xFF5D564E)), startY = p.y - 210f, endY = p.y))
            drawPath(Path().apply { moveTo(p.x - 60f, p.y); lineTo(p.x - 60f, p.y - 90f); quadraticTo(p.x, p.y - 130f, p.x + 60f, p.y - 90f); lineTo(p.x + 60f, p.y); close() }, Color(0xFF1A1512))
            drawLine(Color(0xFF6D4C41), Offset(p.x - 66f, p.y), Offset(p.x - 66f, p.y - 100f), strokeWidth = 12f)
            drawLine(Color(0xFF6D4C41), Offset(p.x + 66f, p.y), Offset(p.x + 66f, p.y - 100f), strokeWidth = 12f)
            drawLine(Color(0xFF6D4C41), Offset(p.x - 74f, p.y - 100f), Offset(p.x + 74f, p.y - 100f), strokeWidth = 12f)
            // Rel tambang
            drawLine(Color(0xFF8D6E63), Offset(p.x - 20f, p.y), Offset(p.x - 180f, p.y + 120f), strokeWidth = 4f)
            drawLine(Color(0xFF8D6E63), Offset(p.x + 20f, p.y), Offset(p.x - 140f, p.y + 120f), strokeWidth = 4f)
            for (i in 0 until 6) drawLine(Color(0xFF5D4037), Offset(p.x - 20f - i * 27f, p.y + i * 20f), Offset(p.x + 20f - i * 27f, p.y + i * 20f), strokeWidth = 5f)
            drawRoundRect(Color(0xFF546E7A), topLeft = Offset(p.x - 120f, p.y + 50f), size = Size(60f, 30f), cornerRadius = CornerRadius(4f))
            drawCircle(Color(0xFF7E57C2), radius = 7f, center = Offset(p.x - 100f, p.y + 46f))
            drawCircle(Color(0xFF26C6DA), radius = 6f, center = Offset(p.x - 82f, p.y + 48f))
            val f = 0.8f + sin(time * 5f) * 0.2f
            drawCircle(Color(0x66FFB74D), radius = 20f * f, center = Offset(p.x + 66f, p.y - 120f))
            drawCircle(Color(0xFFFFB74D), radius = 6f, center = Offset(p.x + 66f, p.y - 120f))
        }
        PropKind.TOWER -> {
            drawOval(Color(0x44000000), topLeft = Offset(p.x - 60f, p.y - 12f), size = Size(140f, 30f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF9E968A), Color(0xFF5E5850)), startX = p.x - 46f, endX = p.x + 46f), topLeft = Offset(p.x - 46f, p.y - 260f), size = Size(92f, 260f))
            for (i in 0 until 4) drawRect(Color(0xFFB0A89E), topLeft = Offset(p.x - 56f + i * 30f, p.y - 288f), size = Size(20f, 30f))
            drawRect(Color(0xFF8A8278), topLeft = Offset(p.x - 56f, p.y - 262f), size = Size(112f, 8f))
            drawRoundRect(Color(0xFF2B2622), topLeft = Offset(p.x - 8f, p.y - 200f), size = Size(16f, 34f), cornerRadius = CornerRadius(8f))
            drawRoundRect(Color(0xFF3E2723), topLeft = Offset(p.x - 18f, p.y - 54f), size = Size(36f, 54f), cornerRadius = CornerRadius(18f, 18f))
        }
        PropKind.BANNER -> {
            drawLine(Color(0xFF37474F), p, p - Offset(0f, 170f), strokeWidth = 6f)
            val sw = sin(time * 2f + p.x) * 6f
            drawPath(Path().apply { moveTo(p.x + 3f, p.y - 165f); lineTo(p.x + 58f + sw, p.y - 160f); lineTo(p.x + 54f + sw, p.y - 80f); lineTo(p.x + 30f + sw * 0.5f, p.y - 96f); lineTo(p.x + 3f, p.y - 80f); close() }, Color(0xFFB71C1C))
            drawCircle(Color(0xFFFFD54F), radius = 10f, center = Offset(p.x + 30f + sw * 0.5f, p.y - 128f))
        }
        PropKind.MUSHROOM -> {
            val f = 0.7f + sin(time * 2.5f + p.x) * 0.3f
            drawCircle(Color(0x334DD0E1).copy(alpha = 0.25f * f), radius = 34f, center = p - Offset(0f, 18f))
            drawRect(Color(0xFFF5F0E6), topLeft = Offset(p.x - 4f, p.y - 20f), size = Size(8f, 20f))
            drawArc(Brush.verticalGradient(listOf(Color(0xFF80DEEA), Color(0xFF26A69A)), startY = p.y - 36f, endY = p.y - 18f), 180f, 180f, true, topLeft = Offset(p.x - 16f, p.y - 36f), size = Size(32f, 30f))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = 2.5f, center = p - Offset(5f, 28f))
        }
        PropKind.FLOWERS -> {
            for (i in 0 until 5) {
                val o = Offset(p.x + (i - 2) * 12f, p.y - (i % 2) * 8f)
                drawLine(Color(0xFF558B2F), o, o - Offset(0f, 16f), strokeWidth = 2f)
                drawCircle(listOf(Color(0xFFF48FB1), Color(0xFFFFF176), Color(0xFFCE93D8))[i % 3], radius = 5f, center = o - Offset(0f, 18f))
            }
        }
        PropKind.ROCK -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 36f, p.y - 8f), size = Size(80f, 18f))
            drawPath(Path().apply { moveTo(p.x - 34f, p.y); lineTo(p.x - 24f, p.y - 34f); lineTo(p.x + 4f, p.y - 46f); lineTo(p.x + 32f, p.y - 26f); lineTo(p.x + 36f, p.y); close() },
                Brush.horizontalGradient(listOf(Color(0xFFA19B90), Color(0xFF6A645B)), startX = p.x - 34f, endX = p.x + 36f))
            drawLine(Color(0x55FFFFFF), Offset(p.x - 22f, p.y - 32f), Offset(p.x + 2f, p.y - 42f), strokeWidth = 3f)
        }
        PropKind.LOG -> {
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037)), startY = p.y - 30f, endY = p.y), topLeft = Offset(p.x - 70f, p.y - 30f), size = Size(140f, 30f), cornerRadius = CornerRadius(15f))
            drawOval(Color(0xFFD7B98E), topLeft = Offset(p.x + 56f, p.y - 30f), size = Size(20f, 30f))
            drawCircle(Color(0xFF7CB342), radius = 8f, center = Offset(p.x - 30f, p.y - 30f))
        }
        PropKind.MOONSTONE -> {
            val f = 0.6f + sin(time * 1.5f + p.x) * 0.4f
            drawCircle(Color(0x4480DEEA).copy(alpha = 0.3f * f), radius = 40f, center = p - Offset(0f, 40f))
            drawPath(Path().apply { moveTo(p.x - 16f, p.y); lineTo(p.x - 12f, p.y - 70f); lineTo(p.x, p.y - 84f); lineTo(p.x + 12f, p.y - 70f); lineTo(p.x + 16f, p.y); close() },
                Brush.horizontalGradient(listOf(Color(0xFFCFD8DC), Color(0xFF78909C)), startX = p.x - 16f, endX = p.x + 16f))
            drawLine(Color(0xFF80DEEA).copy(alpha = 0.5f + f * 0.5f), Offset(p.x - 4f, p.y - 60f), Offset(p.x + 4f, p.y - 30f), strokeWidth = 3f)
        }
        PropKind.SAVE_ALTAR -> drawSaveAltar(p, time, 0.6f)
        PropKind.FOUNTAIN -> {
            // Air mancur bertingkat di alun-alun
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 150f, p.y - 30f), size = Size(300f, 80f))
            drawOval(Color(0xFFB0A898), topLeft = Offset(p.x - 140f, p.y - 60f), size = Size(280f, 100f))
            drawOval(Brush.radialGradient(listOf(Color(0xFF81D4FA), Color(0xFF1E88E5)), center = Offset(p.x, p.y - 12f), radius = 130f), topLeft = Offset(p.x - 124f, p.y - 50f), size = Size(248f, 76f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFD7CCC8), Color(0xFF8D8377)), startX = p.x - 24f, endX = p.x + 24f), topLeft = Offset(p.x - 24f, p.y - 120f), size = Size(48f, 100f))
            drawOval(Color(0xFFC9BFB1), topLeft = Offset(p.x - 70f, p.y - 140f), size = Size(140f, 40f))
            drawOval(Color(0xFF64B5F6), topLeft = Offset(p.x - 60f, p.y - 136f), size = Size(120f, 28f))
            for (i in 0 until 8) {
                val a = i * 0.785f
                val k = (time * 1.6f + i * 0.13f) % 1f
                val sx = p.x + cos(a) * 50f * k; val sy = p.y - 140f - sin(k * PI_F) * 60f + k * 50f
                drawCircle(Color.White.copy(alpha = 0.8f * (1f - k)), radius = 6f, center = Offset(sx, sy + sin(a) * 10f))
            }
            drawLine(Color.White.copy(alpha = 0.8f), Offset(p.x, p.y - 140f), Offset(p.x, p.y - 200f - sin(time * 6f) * 6f), strokeWidth = 8f, cap = StrokeCap.Round)
        }
        PropKind.QUEST_BOARD -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 60f, p.y - 10f), size = Size(120f, 24f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 54f, p.y - 120f), size = Size(10f, 120f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x + 44f, p.y - 120f), size = Size(10f, 120f))
            drawRect(Brush.verticalGradient(listOf(Color(0xFFA1887F), Color(0xFF6D4C41)), startY = p.y - 140f, endY = p.y - 50f), topLeft = Offset(p.x - 64f, p.y - 140f), size = Size(128f, 90f))
            drawRect(Color(0xFF3E2723), topLeft = Offset(p.x - 64f, p.y - 140f), size = Size(128f, 90f), style = Stroke(4f))
            drawPath(Path().apply { moveTo(p.x - 74f, p.y - 140f); lineTo(p.x, p.y - 172f); lineTo(p.x + 74f, p.y - 140f); close() }, Color(0xFF8E1B1B))
            listOf(Offset(-44f, -128f), Offset(-6f, -132f), Offset(26f, -126f), Offset(-30f, -92f), Offset(10f, -94f)).forEachIndexed { i, o ->
                drawRect(if (i % 2 == 0) Color(0xFFFFF8E1) else Color(0xFFFFE0B2), topLeft = Offset(p.x + o.x, p.y + o.y), size = Size(30f, 30f))
                drawLine(Color(0x88000000), Offset(p.x + o.x + 5f, p.y + o.y + 10f), Offset(p.x + o.x + 25f, p.y + o.y + 10f), strokeWidth = 2f)
                drawCircle(Color(0xFFE53935), radius = 3f, center = Offset(p.x + o.x + 15f, p.y + o.y + 3f))
            }
        }
        PropKind.BENCH -> {
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 50f, p.y - 26f), size = Size(8f, 26f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x + 42f, p.y - 26f), size = Size(8f, 26f))
            drawRect(Color(0xFFA1673C), topLeft = Offset(p.x - 56f, p.y - 34f), size = Size(112f, 14f))
            drawRect(Color(0xFF8D5A2B), topLeft = Offset(p.x - 56f, p.y - 62f), size = Size(112f, 12f))
        }
        PropKind.STATUE -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 50f, p.y - 14f), size = Size(100f, 28f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFE0DCD2), Color(0xFF9E978A)), startX = p.x - 44f, endX = p.x + 44f), topLeft = Offset(p.x - 44f, p.y - 70f), size = Size(88f, 70f))
            drawCircle(Color(0xFFCFC8BA), radius = 18f, center = Offset(p.x, p.y - 150f))
            drawRect(Color(0xFFCFC8BA), topLeft = Offset(p.x - 20f, p.y - 134f), size = Size(40f, 64f))
            drawLine(Color(0xFFB8B0A2), Offset(p.x + 20f, p.y - 120f), Offset(p.x + 44f, p.y - 190f), strokeWidth = 7f, cap = StrokeCap.Round) // pedang terangkat
        }
        PropKind.HEDGE -> {
            drawRoundRect(Color(0xFF3E7A2E), topLeft = Offset(p.x - 64f, p.y - 46f), size = Size(128f, 46f), cornerRadius = CornerRadius(18f))
            for (i in 0 until 5) drawCircle(Color(0xFF5A9A41), radius = 16f, center = Offset(p.x - 48f + i * 24f, p.y - 40f))
        }
        PropKind.PLANTER -> {
            drawRect(Color(0xFF9E9588), topLeft = Offset(p.x - 28f, p.y - 30f), size = Size(56f, 30f))
            drawRect(Color(0xFF6D665C), topLeft = Offset(p.x - 28f, p.y - 30f), size = Size(56f, 30f), style = Stroke(3f))
            drawCircle(Color(0xFF4E8B3A), radius = 24f, center = Offset(p.x, p.y - 46f))
            drawCircle(Color(0xFF6FAF4E), radius = 14f, center = Offset(p.x - 8f, p.y - 54f))
            drawCircle(Color(0xFFE57373), radius = 5f, center = Offset(p.x + 10f, p.y - 50f)); drawCircle(Color(0xFFFFF176), radius = 5f, center = Offset(p.x - 12f, p.y - 40f))
        }
        PropKind.KIOSK -> {
            drawRect(Color(0xFFEFE6D2), topLeft = Offset(p.x - 44f, p.y - 70f), size = Size(88f, 70f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 44f, p.y - 70f), size = Size(88f, 70f), style = Stroke(3f))
            for (i in 0 until 6) drawRect(if (i % 2 == 0) Color(0xFFD32F2F) else Color.White, topLeft = Offset(p.x - 54f + i * 18f, p.y - 96f), size = Size(18f, 26f))
            drawRect(Color(0xFF4FC3F7), topLeft = Offset(p.x - 30f, p.y - 56f), size = Size(60f, 26f))
        }
        PropKind.FLAGPOLE -> {
            drawLine(Color(0xFF9E9E9E), Offset(p.x, p.y), Offset(p.x, p.y - 220f), strokeWidth = 6f)
            drawCircle(Color(0xFFFFC94A), radius = 7f, center = Offset(p.x, p.y - 222f))
            val w = sin(time * 3f + p.x) * 8f
            drawPath(Path().apply { moveTo(p.x, p.y - 214f); lineTo(p.x + 80f, p.y - 200f + w); lineTo(p.x, p.y - 160f); close() }, Color(0xFFC62828))
        }
        PropKind.BILLBOARD -> {
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 40f, p.y - 120f), size = Size(8f, 120f)); drawRect(Color(0xFF5D4037), topLeft = Offset(p.x + 32f, p.y - 120f), size = Size(8f, 120f))
            drawRect(Brush.linearGradient(listOf(Color(0xFF26C6DA), Color(0xFF7E57C2)), start = Offset(p.x - 70f, p.y - 200f), end = Offset(p.x + 70f, p.y - 110f)), topLeft = Offset(p.x - 70f, p.y - 200f), size = Size(140f, 90f))
            drawRect(Color(0xFF263238), topLeft = Offset(p.x - 70f, p.y - 200f), size = Size(140f, 90f), style = Stroke(4f))
            drawCircle(Color(0xFFFFF59D), radius = 16f, center = Offset(p.x - 38f, p.y - 156f))
            drawRect(Color.White, topLeft = Offset(p.x - 14f, p.y - 172f), size = Size(70f, 10f)); drawRect(Color(0xCCFFFFFF), topLeft = Offset(p.x - 14f, p.y - 152f), size = Size(50f, 8f))
        }
        PropKind.CART -> {
            val dir = if (pr.flip) -1f else 1f
            drawRect(Color(0xFF8D5A2B), topLeft = Offset(p.x - 50f, p.y - 54f), size = Size(100f, 34f))
            drawRect(Color(0xFF5D4037), topLeft = Offset(p.x - 50f, p.y - 54f), size = Size(100f, 34f), style = Stroke(3f))
            listOf(Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF7CB342), Color(0xFFFF7043)).forEachIndexed { i, c -> drawCircle(c, radius = 11f, center = Offset(p.x - 32f + i * 21f, p.y - 60f)) }
            drawCircle(Color(0xFF4E342E), radius = 16f, center = Offset(p.x - 30f, p.y - 14f), style = Stroke(5f))
            drawCircle(Color(0xFF4E342E), radius = 16f, center = Offset(p.x + 30f, p.y - 14f), style = Stroke(5f))
            drawLine(Color(0xFF5D4037), Offset(p.x + 50f * dir, p.y - 40f), Offset(p.x + 90f * dir, p.y - 20f), strokeWidth = 5f)
        }
        PropKind.COLOSSEUM -> {
            // Colosseum dalam kota: dinding elips berlengkung bertingkat, bendera, gerbang di selatan
            val rx = 440f; val ry = 270f; val hgt = 240f
            drawOval(Color(0x44000000), topLeft = Offset(p.x - rx - 20f, p.y - ry + 30f), size = Size((rx + 20f) * 2f, ry * 2f))
            // Atas: tribun & lantai arena terlihat
            drawOval(Color(0xFFCDB58A), topLeft = Offset(p.x - rx, p.y - ry - hgt), size = Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFFB09468), topLeft = Offset(p.x - rx * 0.86f, p.y - ry * 0.86f - hgt), size = Size(rx * 1.72f, ry * 1.72f))
            drawOval(Color(0xFF9C8058), topLeft = Offset(p.x - rx * 0.72f, p.y - ry * 0.72f - hgt), size = Size(rx * 1.44f, ry * 1.44f))
            drawOval(Color(0xFFE3C48A), topLeft = Offset(p.x - rx * 0.56f, p.y - ry * 0.56f - hgt), size = Size(rx * 1.12f, ry * 1.12f))
            // Sisi depan: setengah elips bawah sebagai dinding
            val front = Path().apply {
                moveTo(p.x - rx, p.y - hgt)
                arcTo(Rect(p.x - rx, p.y - ry - hgt, p.x + rx, p.y + ry - hgt), 180f, -180f, false)
                lineTo(p.x + rx, p.y)
                arcTo(Rect(p.x - rx, p.y - ry, p.x + rx, p.y + ry), 0f, 180f, false)
                close()
            }
            drawPath(front, Brush.verticalGradient(listOf(Color(0xFFE6D2A8), Color(0xFFB59968)), startY = p.y - hgt, endY = p.y + ry))
            drawPath(front, Color(0xFF6D5434), style = Stroke(4f))
            // Deretan lengkung 2 tingkat
            for (tier in 0..1) for (i in 0 until 14) {
                val a = PI_F * (i + 0.5f) / 14f
                val ax = p.x + cos(a) * rx * 0.97f
                val ay = p.y + sin(a) * ry * 0.97f - hgt * (0.35f + tier * 0.4f)
                drawRoundRect(Color(0xFF5D4630), topLeft = Offset(ax - 14f, ay - 40f), size = Size(28f, 46f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f))
            }
            // Gerbang utama
            drawRoundRect(Color(0xFF3E2C1C), topLeft = Offset(p.x - 70f, p.y + ry - 140f), size = Size(140f, 140f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(70f, 70f))
            drawRect(Color(0xFFFFC94A), topLeft = Offset(p.x - 80f, p.y + ry - 160f), size = Size(160f, 16f))
            listOf(-1f, 1f).forEach { sx ->
                val fxp = p.x + sx * rx * 0.7f
                drawLine(Color(0xFF5D4037), Offset(fxp, p.y - hgt - ry * 0.5f), Offset(fxp, p.y - hgt - ry * 0.5f - 120f), strokeWidth = 6f)
                val wave = sin(time * 3f + sx) * 8f
                drawPath(Path().apply { moveTo(fxp, p.y - hgt - ry * 0.5f - 120f); lineTo(fxp + sx * 70f, p.y - hgt - ry * 0.5f - 100f + wave); lineTo(fxp, p.y - hgt - ry * 0.5f - 80f); close() }, Color(0xFFC62828))
            }
        }
        PropKind.WELL -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 46f, p.y - 10f), size = Size(92f, 22f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFB0A898), Color(0xFF7D7568)), startX = p.x - 40f, endX = p.x + 40f), topLeft = Offset(p.x - 40f, p.y - 40f), size = Size(80f, 40f))
            drawOval(Color(0xFF1E4F6E), topLeft = Offset(p.x - 36f, p.y - 50f), size = Size(72f, 20f))
            drawLine(Color(0xFF5D4037), Offset(p.x - 38f, p.y - 40f), Offset(p.x - 38f, p.y - 110f), strokeWidth = 6f)
            drawLine(Color(0xFF5D4037), Offset(p.x + 38f, p.y - 40f), Offset(p.x + 38f, p.y - 110f), strokeWidth = 6f)
            drawPath(Path().apply { moveTo(p.x - 54f, p.y - 104f); lineTo(p.x, p.y - 140f); lineTo(p.x + 54f, p.y - 104f); close() }, Color(0xFF00838F))
        }
        else -> drawArchosProp(pr, time)
    }
}

// ---------------------------------------------------------------------------
// Archos Citadel: tanah, alun-alun berkanal & landmark
// ---------------------------------------------------------------------------

/** Teras marmer distrik utara, tebing batu + pagar, tangga agung, lantai arena latihan, tepi dermaga. */
private fun DrawScope.drawArchosGround(layout: TownLayout, t: Float, left: Float, top: Float, right: Float, bottom: Float) {
    layout.terrace?.let { tr0 ->
        if (tr0.bottom > top && tr0.top < bottom) {
            drawRect(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x18FFF8E1)), startY = tr0.top, endY = tr0.bottom), topLeft = tr0.topLeft, size = tr0.size)
            val tile = 160f
            var y = maxOf(tr0.top, (top / tile).toInt() * tile)
            while (y < minOf(tr0.bottom, bottom + tile)) {
                drawLine(Color(0x22806A4A), Offset(maxOf(tr0.left, left), y), Offset(minOf(tr0.right, right), y), strokeWidth = 2f)
                y += tile
            }
        }
    }
    // Tebing batu bertingkat dengan lumut & pagar marmer di bibir atas
    layout.cliffs.forEach { c ->
        if (c.right < left || c.left > right || c.bottom < top || c.top > bottom) return@forEach
        drawRect(Brush.verticalGradient(listOf(Color(0xFFA39A8C), Color(0xFF6E665A), Color(0xFF4A443C)), startY = c.top, endY = c.bottom), topLeft = c.topLeft, size = c.size)
        var x = c.left
        var i = 0
        while (x < c.right) {
            drawLine(Color(0x33000000), Offset(x, c.top + 10f), Offset(x + 18f, c.bottom), strokeWidth = 3f)
            if (i % 3 == 0) drawOval(Color(0x88628A3E), topLeft = Offset(x - 20f, c.top + 30f + (i % 2) * 30f), size = Size(70f, 26f))
            x += 90f; i++
        }
        drawRect(Color(0x55000000), topLeft = Offset(c.left, c.bottom - 10f), size = Size(c.width, 30f))
        // Pagar marmer
        drawRect(Color(0xFFF2EDE2), topLeft = Offset(c.left, c.top - 26f), size = Size(c.width, 12f))
        var px = c.left + 20f
        while (px < c.right - 10f) { drawRect(Color(0xFFE0D8C8), topLeft = Offset(px - 5f, c.top - 16f), size = Size(10f, 16f)); px += 40f }
        drawRect(Color(0xFFF7F3EA), topLeft = Offset(c.left, c.top - 6f), size = Size(c.width, 8f))
    }
    // Tangga agung dari teras ke kota bawah
    layout.stairs.forEach { s0 ->
        if (s0.right < left || s0.left > right || s0.bottom < top || s0.top > bottom) return@forEach
        var y = s0.top
        var k = 0
        while (y < s0.bottom) {
            drawRect(if (k % 2 == 0) Color(0xFFEDE6D8) else Color(0xFFD5CCBA), topLeft = Offset(s0.left, y), size = Size(s0.width, 16f))
            drawLine(Color(0x33000000), Offset(s0.left, y + 15f), Offset(s0.right, y + 15f), strokeWidth = 2f)
            y += 16f; k++
        }
        listOf(s0.left - 14f, s0.right).forEach { bx ->
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFF7F3EA), Color(0xFFCFC6B6)), startX = bx, endX = bx + 14f), topLeft = Offset(bx, s0.top - 30f), size = Size(14f, s0.height + 30f))
            drawRect(Color(0xFFFFF8E1), topLeft = Offset(bx - 6f, s0.bottom - 14f), size = Size(26f, 26f))
        }
    }
    // Lantai pasir arena latihan
    val rc = layout.ringCenter
    if (rc != Offset.Zero && rc.x + RING_RX > left && rc.x - RING_RX < right && rc.y + RING_RY > top && rc.y - RING_RY < bottom) {
        drawOval(Color(0xFFD9BE8A), topLeft = Offset(rc.x - RING_RX, rc.y - RING_RY), size = Size(RING_RX * 2f, RING_RY * 2f))
        drawOval(Color(0x22806040), topLeft = Offset(rc.x - RING_RX * 0.7f, rc.y - RING_RY * 0.7f), size = Size(RING_RX * 1.4f, RING_RY * 1.4f), style = Stroke(6f))
        drawCircle(Color(0x55C62828), radius = 46f, center = Offset(rc.x - 260f, rc.y - 60f), style = Stroke(6f))
        drawCircle(Color(0x55C62828), radius = 22f, center = Offset(rc.x - 260f, rc.y - 60f), style = Stroke(5f))
    }
    // Tepi dermaga batu
    if (top < 4700f && bottom > 4600f) {
        drawRect(Color(0xFF9E968A), topLeft = Offset(5640f, 4620f), size = Size(TOWN_W - 5640f, 34f))
        drawRect(Color(0x55000000), topLeft = Offset(5640f, 4648f), size = Size(TOWN_W - 5640f, 8f))
    }
}

/** Alun-alun Agung: lantai mosaik bintang, kanal cincin bercahaya, 4 jembatan batu, aura pemulihan. */
private fun DrawScope.drawArchosPlaza(layout: TownLayout, t: Float) {
    val c = layout.plaza
    val irx = CANAL_RX - CANAL_W; val iry = CANAL_RY - CANAL_W
    // Lantai marmer + mosaik
    drawOval(Brush.radialGradient(listOf(Color(0xFFFFFBF2), Color(0xFFEDE5D4), Color(0xFFD6CCB8)), center = c, radius = irx), topLeft = c - Offset(irx, iry), size = Size(irx * 2f, iry * 2f))
    listOf(0.86f, 0.62f, 0.4f).forEachIndexed { i, f ->
        drawOval(if (i == 1) Color(0xFF2F5D9C).copy(alpha = 0.35f) else Color(0xFFC9A54A).copy(alpha = 0.55f), topLeft = c - Offset(irx * f, iry * f), size = Size(irx * 2f * f, iry * 2f * f), style = Stroke(if (i == 1) 10f else 7f))
    }
    for (i in 0 until 16) {
        val a = i * PI_F / 8f
        val r0 = if (i % 2 == 0) 0.18f else 0.42f
        drawLine(if (i % 2 == 0) Color(0x99C9A54A) else Color(0x662F5D9C), c + Offset(cos(a) * irx * r0, sin(a) * iry * r0), c + Offset(cos(a) * irx * 0.86f, sin(a) * iry * 0.86f), strokeWidth = if (i % 2 == 0) 8f else 5f)
    }
    // Aura pemulihan Air Mancur Celestial
    for (k in 0 until 3) {
        val ph = ((t * 0.35f + k / 3f) % 1f)
        drawOval(Color(0xFF80DEEA).copy(alpha = 0.35f * (1f - ph)), topLeft = c - Offset(180f + ph * 360f, 110f + ph * 220f), size = Size((180f + ph * 360f) * 2f, (110f + ph * 220f) * 2f), style = Stroke(5f))
    }
    // Kanal cincin
    val mrx = CANAL_RX - CANAL_W / 2f; val mry = CANAL_RY - CANAL_W / 2f
    drawOval(Color(0xFF8A8276), topLeft = c - Offset(CANAL_RX + 12f, CANAL_RY + 12f), size = Size((CANAL_RX + 12f) * 2f, (CANAL_RY + 12f) * 2f), style = Stroke(26f))
    drawOval(Brush.radialGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0288D1), Color(0xFF4FC3F7)), center = c, radius = CANAL_RX), topLeft = c - Offset(mrx, mry), size = Size(mrx * 2f, mry * 2f), style = Stroke(CANAL_W))
    val sh = (sin(t * 1.4f) + 1f) / 2f
    drawOval(Color.White.copy(alpha = 0.15f + sh * 0.15f), topLeft = c - Offset(mrx - 20f, mry - 20f), size = Size((mrx - 20f) * 2f, (mry - 20f) * 2f), style = Stroke(6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(60f, 90f), t * 40f)))
    drawOval(Color(0xFFB8AE9C), topLeft = c - Offset(irx, iry), size = Size(irx * 2f, iry * 2f), style = Stroke(14f))
    drawOval(Color(0xFFF7F3EA), topLeft = c - Offset(irx + 4f, iry + 4f), size = Size((irx + 4f) * 2f, (iry + 4f) * 2f), style = Stroke(4f))
    // Jembatan batu ke 4 arah
    fun bridge(r: Rect, horizontal: Boolean) {
        drawRect(Color(0x44000000), topLeft = Offset(r.left + 8f, r.top + 10f), size = r.size)
        drawRect(Brush.verticalGradient(listOf(Color(0xFFF2EDE2), Color(0xFFD8CFBF)), startY = r.top, endY = r.bottom), topLeft = r.topLeft, size = r.size)
        if (horizontal) {
            listOf(r.top - 4f, r.bottom - 10f).forEach { y ->
                drawRect(Color(0xFFFFFBF2), topLeft = Offset(r.left, y), size = Size(r.width, 14f))
                var x = r.left + 10f
                while (x < r.right) { drawRect(Color(0xFFCFC6B6), topLeft = Offset(x, y - 16f), size = Size(8f, 16f)); x += 26f }
            }
        } else {
            listOf(r.left - 4f, r.right - 10f).forEach { x ->
                drawRect(Color(0xFFFFFBF2), topLeft = Offset(x, r.top), size = Size(14f, r.height))
                drawRect(Color(0xFFE0D8C8), topLeft = Offset(x - 4f, r.top - 30f), size = Size(22f, 30f))
            }
            var y = r.top + 12f
            while (y < r.bottom) { drawLine(Color(0x22000000), Offset(r.left + 14f, y), Offset(r.right - 14f, y), strokeWidth = 2f); y += 22f }
        }
    }
    bridge(Rect(c.x - 125f, c.y - CANAL_RY - 20f, c.x + 125f, c.y - iry + 20f), false)
    bridge(Rect(c.x - 125f, c.y + iry - 20f, c.x + 125f, c.y + CANAL_RY + 20f), false)
    bridge(Rect(c.x - CANAL_RX - 20f, c.y - 85f, c.x - irx + 20f, c.y + 85f), true)
    bridge(Rect(c.x + irx - 20f, c.y - 85f, c.x + CANAL_RX + 20f, c.y + 85f), true)
}

/** Landmark & properti khas Archos Citadel. */
private fun DrawScope.drawArchosProp(pr: Prop, time: Float) {
    val p = pr.p
    val fx = if (pr.flip) -1f else 1f
    when (pr.kind) {
        PropKind.CELESTIAL -> {
            // Air Mancur Celestial: kolam bintang 8 sudut bertingkat, semburan & kilau naik
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 230f, p.y - 40f), size = Size(460f, 110f))
            fun star(r: Float, ry: Float): Path = Path().apply {
                for (i in 0 until 16) {
                    val a = i * PI_F / 8f
                    val rr = if (i % 2 == 0) 1f else 0.78f
                    val pt = Offset(p.x + cos(a) * r * rr, p.y - 20f + sin(a) * ry * rr)
                    if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
                close()
            }
            drawPath(star(230f, 120f), Color(0xFFB8AE9C))
            drawPath(star(214f, 108f), Color(0xFFF7F3EA))
            drawPath(star(196f, 98f), Brush.radialGradient(listOf(Color(0xFFB3E5FC), Color(0xFF29B6F6), Color(0xFF0277BD)), center = Offset(p.x, p.y - 20f), radius = 200f))
            // Tingkat tengah & puncak
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFF7F3EA), Color(0xFFC9BFAE)), startX = p.x - 26f, endX = p.x + 26f), topLeft = Offset(p.x - 26f, p.y - 160f), size = Size(52f, 140f))
            drawOval(Color(0xFFE8DFC8), topLeft = Offset(p.x - 100f, p.y - 120f), size = Size(200f, 50f))
            drawOval(Color(0xFF4FC3F7), topLeft = Offset(p.x - 88f, p.y - 116f), size = Size(176f, 38f))
            drawOval(Color(0xFFE8DFC8), topLeft = Offset(p.x - 56f, p.y - 180f), size = Size(112f, 30f))
            drawOval(Color(0xFF81D4FA), topLeft = Offset(p.x - 46f, p.y - 177f), size = Size(92f, 22f))
            // Bintang emas berputar di puncak
            val sc = Offset(p.x, p.y - 230f + sin(time * 1.5f) * 8f)
            drawCircle(Brush.radialGradient(listOf(Color(0xAAFFF59D), Color.Transparent), center = sc, radius = 90f), radius = 90f, center = sc)
            rotate(time * 30f, pivot = sc) {
                drawPath(Path().apply {
                    for (i in 0 until 10) { val a = i * PI_F / 5f - PI_F / 2f; val rr = if (i % 2 == 0) 34f else 14f; val pt = Offset(sc.x + cos(a) * rr, sc.y + sin(a) * rr); if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
                    close()
                }, Brush.radialGradient(listOf(Color.White, Color(0xFFFFD54F)), center = sc, radius = 34f))
            }
            // Semburan air melengkung
            for (i in 0 until 8) {
                val a = i * PI_F / 4f
                val tip = Offset(p.x + cos(a) * 150f, p.y - 20f + sin(a) * 78f)
                val path = Path().apply { moveTo(p.x + cos(a) * 30f, p.y - 175f); quadraticTo(p.x + cos(a) * 110f, p.y - 230f, tip.x, tip.y - 10f) }
                drawPath(path, Color.White.copy(alpha = 0.55f + sin(time * 4f + i) * 0.2f), style = Stroke(5f, cap = StrokeCap.Round))
            }
            for (k in 0 until 10) {
                val ph = ((time * 0.4f + k / 10f) % 1f)
                val a = k * 0.63f + time * 0.3f
                drawCircle(Color(0xFFE0F7FA).copy(alpha = 1f - ph), radius = 4f, center = Offset(p.x + cos(a) * 160f * (1f - ph * 0.4f), p.y - 40f + sin(a) * 80f - ph * 220f))
            }
        }
        PropKind.SPIRE -> drawCrystalTower(p, time)
        PropKind.CASTLE -> drawRoyalCastle(p, time)
        PropKind.WATERFALL -> {
            val h = 135f
            val w = 110f
            drawRect(Brush.horizontalGradient(listOf(Color(0xDDB3E5FC), Color(0xFFE1F5FE), Color(0xDD4FC3F7)), startX = p.x - w / 2f, endX = p.x + w / 2f), topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h))
            var yy = p.y - h + ((time * 240f) % 40f)
            while (yy < p.y) { drawLine(Color.White.copy(alpha = 0.7f), Offset(p.x - 26f, yy), Offset(p.x - 26f, yy + 20f), strokeWidth = 4f); drawLine(Color.White.copy(alpha = 0.5f), Offset(p.x + 18f, yy + 14f), Offset(p.x + 18f, yy + 32f), strokeWidth = 3f); yy += 40f }
            for (k in 0 until 4) {
                val ph = ((time * 0.9f + k / 4f) % 1f)
                drawOval(Color.White.copy(alpha = 0.55f * (1f - ph)), topLeft = Offset(p.x - w * (0.6f + ph * 0.7f), p.y - 14f - ph * 18f), size = Size(w * (1.2f + ph * 1.4f), 40f + ph * 24f))
            }
        }
        PropKind.AIRSHIP -> {
            // Menara tambat kayu + kapal udara melayang
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 150f, p.y - 20f), size = Size(300f, 50f))
            listOf(-110f, 110f).forEach { dx -> drawLine(Color(0xFF6D4C41), Offset(p.x + dx, p.y), Offset(p.x + dx * 0.6f, p.y - 260f), strokeWidth = 14f) }
            for (k in 0 until 4) drawLine(Color(0xFF5D4037), Offset(p.x - 110f + k * 8f, p.y - k * 65f), Offset(p.x + 110f - k * 8f, p.y - (k + 1) * 65f), strokeWidth = 6f)
            drawRect(Color(0xFF8D6E63), topLeft = Offset(p.x - 120f, p.y - 280f), size = Size(240f, 26f))
            drawRect(Color(0xFF4E342E), topLeft = Offset(p.x - 120f, p.y - 258f), size = Size(240f, 6f))
            val bob = sin(time * 0.8f) * 14f
            val sc = Offset(p.x + 40f, p.y - 520f + bob)
            drawLine(Color(0xFF795548), Offset(p.x + 100f, p.y - 280f), Offset(sc.x + 60f, sc.y + 120f), strokeWidth = 3f)
            drawOval(Brush.verticalGradient(listOf(Color(0xFFF5E6C8), Color(0xFFC9A877), Color(0xFF8D6E4A)), startY = sc.y - 110f, endY = sc.y + 110f), topLeft = Offset(sc.x - 260f, sc.y - 110f), size = Size(520f, 220f))
            for (k in 1 until 6) drawArc(Color(0x55795548), 270f - 40f, 80f, false, topLeft = Offset(sc.x - 260f + k * 40f, sc.y - 110f), size = Size(520f - k * 80f, 220f), style = Stroke(3f))
            drawPath(Path().apply { moveTo(sc.x - 260f, sc.y); lineTo(sc.x - 340f, sc.y - 70f); lineTo(sc.x - 330f, sc.y + 60f); close() }, Color(0xFFC62828))
            val g = Offset(sc.x, sc.y + 160f)
            drawLine(Color(0xFF5D4037), Offset(sc.x - 120f, sc.y + 90f), Offset(g.x - 110f, g.y - 20f), strokeWidth = 3f)
            drawLine(Color(0xFF5D4037), Offset(sc.x + 120f, sc.y + 90f), Offset(g.x + 110f, g.y - 20f), strokeWidth = 3f)
            val hull = Path().apply { moveTo(g.x - 150f, g.y - 24f); lineTo(g.x + 170f, g.y - 30f); quadraticTo(g.x + 130f, g.y + 30f, g.x + 80f, g.y + 32f); lineTo(g.x - 110f, g.y + 32f); quadraticTo(g.x - 150f, g.y + 10f, g.x - 150f, g.y - 24f); close() }
            drawPath(hull, Brush.verticalGradient(listOf(Color(0xFF8D5A3B), Color(0xFF4E2E1C)), startY = g.y - 30f, endY = g.y + 32f))
            drawLine(Color(0xFFFFD54F), Offset(g.x - 140f, g.y - 12f), Offset(g.x + 150f, g.y - 18f), strokeWidth = 4f)
            val spin = time * 14f
            listOf(-160f, 180f).forEach { dx ->
                val pc = Offset(g.x + dx, g.y - 6f)
                for (k in 0 until 3) { val a = spin + k * 2.094f; drawLine(Color(0xFFBCAAA4), pc, Offset(pc.x + cos(a) * 6f, pc.y + sin(a) * 34f), strokeWidth = 5f) }
            }
        }
        PropKind.WIZARD_TOWER -> drawArcaneTower(p, time)
        PropKind.MANA_CRYSTAL -> {
            // Suaka kristal: kolam mana bercahaya, kristal raksasa melayang, kristal kecil mengorbit
            drawOval(Brush.radialGradient(listOf(Color(0xFF80DEEA), Color(0xFF26C6DA), Color(0xFF006064)), center = p, radius = 150f), topLeft = Offset(p.x - 150f, p.y - 60f), size = Size(300f, 120f))
            drawOval(Color(0xFFE0F7FA), topLeft = Offset(p.x - 150f, p.y - 60f), size = Size(300f, 120f), style = Stroke(6f))
            for (k in 0 until 3) {
                val ph = ((time * 0.5f + k / 3f) % 1f)
                drawOval(Color.White.copy(alpha = 0.4f * (1f - ph)), topLeft = Offset(p.x - 40f - ph * 100f, p.y - 16f - ph * 40f), size = Size(80f + ph * 200f, 32f + ph * 80f), style = Stroke(3f))
            }
            val cy = p.y - 300f + sin(time * 1.2f) * 16f
            drawCircle(Brush.radialGradient(listOf(Color(0x8880DEEA), Color.Transparent), center = Offset(p.x, cy), radius = 220f), radius = 220f, center = Offset(p.x, cy))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x4480DEEA)), startY = cy, endY = p.y), topLeft = Offset(p.x - 30f, cy), size = Size(60f, p.y - cy))
            fun gem(x: Float, y: Float, w: Float, up: Float, down: Float) {
                drawPath(Path().apply { moveTo(x, y - up); lineTo(x + w, y); lineTo(x, y + down); lineTo(x - w, y); close() },
                    Brush.verticalGradient(listOf(Color(0xFFE6FBFF), Color(0xFF7FE7FF), Color(0xFF1E88E5)), startY = y - up, endY = y + down))
                drawPath(Path().apply { moveTo(x, y - up); lineTo(x + w, y); lineTo(x, y + down); close() }, Color(0x441E3A8A))
            }
            for (i in 0 until 7) {
                val a = time * 0.7f + i * 0.9f
                if (sin(a) < 0f) gem(p.x + cos(a) * 150f, cy + 50f + sin(a) * 40f, 12f, 34f, 18f)
            }
            gem(p.x, cy, 56f, 150f, 74f)
            for (i in 0 until 7) {
                val a = time * 0.7f + i * 0.9f
                if (sin(a) >= 0f) gem(p.x + cos(a) * 150f, cy + 50f + sin(a) * 40f, 12f, 34f, 18f)
            }
            listOf(-220f, 220f).forEach { dx -> drawCircle(Color(0xFFCE93D8), radius = 46f, center = Offset(p.x + dx, p.y - 60f)); drawLine(Color(0xFF6D4C41), Offset(p.x + dx, p.y - 20f), Offset(p.x + dx, p.y + 20f), strokeWidth = 10f) }
        }
        PropKind.FORGE -> {
            // Tungku tempa: batu dengan mulut lava, cerobong berasap, percikan bunga api
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 90f, p.y - 16f), size = Size(180f, 36f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF9E968A), Color(0xFF5E574E)), startX = p.x - 80f, endX = p.x + 80f), topLeft = Offset(p.x - 80f, p.y - 150f), size = Size(160f, 150f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF8A8278), Color(0xFF4E4840)), startX = p.x - 30f, endX = p.x + 30f), topLeft = Offset(p.x - 30f, p.y - 330f), size = Size(60f, 190f))
            val f = 0.8f + sin(time * 7f) * 0.2f
            drawCircle(Brush.radialGradient(listOf(Color(0xCCFF9800), Color.Transparent), center = Offset(p.x, p.y - 60f), radius = 140f * f), radius = 140f * f, center = Offset(p.x, p.y - 60f))
            drawArc(Color(0xFF2A1A10), 180f, 180f, true, topLeft = Offset(p.x - 50f, p.y - 120f), size = Size(100f, 90f))
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFEB3B), Color(0xFFFF5722)), startY = p.y - 80f, endY = p.y - 30f), topLeft = Offset(p.x - 46f, p.y - 76f), size = Size(92f, 46f))
            for (k in 0 until 4) {
                val ph = ((time * 0.3f + k / 4f) % 1f)
                drawCircle(Color(0xFF9E9E9E).copy(alpha = 0.5f * (1f - ph)), radius = 22f + ph * 40f, center = Offset(p.x + sin(time + k) * 20f + ph * 40f, p.y - 340f - ph * 200f))
            }
            for (k in 0 until 8) {
                val ph = ((time * 1.2f + k / 8f) % 1f)
                drawCircle(Color(0xFFFFD54F).copy(alpha = 1f - ph), radius = 3f, center = Offset(p.x + (k - 4) * 12f * ph * 2f, p.y - 70f - ph * 90f))
            }
        }
        PropKind.PET_PEN -> {
            // Taman pet & roh: pagar kayu elips, telur roh warna-warni, makhluk kecil melompat
            val rx = 300f; val ry = 150f
            drawOval(Color(0xFF8BC34A), topLeft = Offset(p.x - rx, p.y - ry), size = Size(rx * 2f, ry * 2f))
            drawOval(Color(0x2233691E), topLeft = Offset(p.x - rx * 0.8f, p.y - ry * 0.7f), size = Size(rx * 1.6f, ry * 1.4f))
            listOf(Color(0xFF80DEEA), Color(0xFFF48FB1), Color(0xFFFFF176), Color(0xFFB39DDB)).forEachIndexed { i, col ->
                val e = Offset(p.x - 180f + i * 110f, p.y - 40f + (i % 2) * 50f)
                drawOval(Color(0x33000000), topLeft = Offset(e.x - 22f, e.y - 6f), size = Size(44f, 14f))
                drawOval(Brush.radialGradient(listOf(Color.White, col), center = Offset(e.x - 6f, e.y - 30f), radius = 36f), topLeft = Offset(e.x - 18f, e.y - 50f), size = Size(36f, 50f))
                drawCircle(Color.White.copy(alpha = 0.3f + sin(time * 2f + i) * 0.2f), radius = 26f, center = Offset(e.x, e.y - 26f))
            }
            for (i in 0 until 4) {
                val a = time * 0.6f + i * 1.57f
                val cx = p.x + cos(a) * rx * 0.6f; val hop = kotlin.math.abs(sin(time * 4f + i)) * 18f
                val cy = p.y + sin(a) * ry * 0.5f - hop
                val col = listOf(Color(0xFFFF8A65), Color(0xFFFFFFFF), Color(0xFF80DEEA), Color(0xFFCE93D8))[i]
                drawOval(Color(0x33000000), topLeft = Offset(cx - 16f, cy + hop - 4f), size = Size(32f, 10f))
                drawOval(col, topLeft = Offset(cx - 18f, cy - 26f), size = Size(36f, 28f))
                drawCircle(col, radius = 12f, center = Offset(cx + 14f * (if (cos(a) > 0) 1f else -1f), cy - 30f))
                drawCircle(Color(0xFF212121), radius = 2.5f, center = Offset(cx + 18f * (if (cos(a) > 0) 1f else -1f), cy - 32f))
                if (i == 3) { drawOval(Color(0x88E1BEE7), topLeft = Offset(cx - 30f, cy - 40f), size = Size(24f, 16f)); drawOval(Color(0x88E1BEE7), topLeft = Offset(cx + 6f, cy - 40f), size = Size(24f, 16f)) }
            }
            // Pagar
            for (i in 0 until 28) {
                val a = i * PI_F * 2f / 28f
                if (sin(a) > 0.9f) continue
                val fp = Offset(p.x + cos(a) * rx, p.y + sin(a) * ry)
                drawRect(Color(0xFF8D6E63), topLeft = Offset(fp.x - 5f, fp.y - 44f), size = Size(10f, 44f))
            }
            drawOval(Color(0xFF6D4C41), topLeft = Offset(p.x - rx, p.y - ry - 30f), size = Size(rx * 2f, ry * 2f), style = Stroke(5f))
        }
        PropKind.GOLD_STATUE -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 50f, p.y - 10f), size = Size(100f, 24f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFF7F3EA), Color(0xFFC9BFAE)), startX = p.x - 44f, endX = p.x + 44f), topLeft = Offset(p.x - 44f, p.y - 70f), size = Size(88f, 70f))
            drawRect(Color(0xFFFFFBF2), topLeft = Offset(p.x - 50f, p.y - 80f), size = Size(100f, 14f))
            val gold = Brush.horizontalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFE0B848), Color(0xFF8D6A1E)), startX = p.x - 30f, endX = p.x + 30f)
            drawRect(gold, topLeft = Offset(p.x - 20f, p.y - 170f), size = Size(40f, 90f))
            drawCircle(gold, radius = 18f, center = Offset(p.x, p.y - 188f))
            drawPath(Path().apply { moveTo(p.x - 22f, p.y - 160f); lineTo(p.x - 40f, p.y - 90f); lineTo(p.x - 18f, p.y - 100f); close() }, Color(0xFFC9A54A))
            drawLine(Color(0xFFE0B848), Offset(p.x + 18f, p.y - 150f), Offset(p.x + 44f, p.y - 210f), strokeWidth = 10f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFF8E1), Offset(p.x + 44f, p.y - 210f), Offset(p.x + 62f, p.y - 300f), strokeWidth = 8f, cap = StrokeCap.Round)
            val g = (sin(time * 2f + p.x) + 1f) / 2f
            drawCircle(Color.White.copy(alpha = g * 0.8f), radius = 6f, center = Offset(p.x + 62f, p.y - 300f))
        }
        PropKind.CATAPULT -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 80f, p.y - 12f), size = Size(160f, 28f))
            drawRect(Color(0xFF6D4C41), topLeft = Offset(p.x - 70f, p.y - 30f), size = Size(140f, 20f))
            listOf(-50f, 50f).forEach { dx -> drawCircle(Color(0xFF4E342E), radius = 18f, center = Offset(p.x + dx, p.y - 8f)) }
            drawLine(Color(0xFF5D4037), Offset(p.x - 20f, p.y - 30f), Offset(p.x, p.y - 100f), strokeWidth = 10f)
            drawLine(Color(0xFF5D4037), Offset(p.x + 20f, p.y - 30f), Offset(p.x, p.y - 100f), strokeWidth = 10f)
            drawLine(Color(0xFF8D6E63), Offset(p.x - 60f * fx, p.y - 40f), Offset(p.x + 80f * fx, p.y - 150f), strokeWidth = 9f, cap = StrokeCap.Round)
            drawArc(Color(0xFF3E2723), 0f, 180f, true, topLeft = Offset(p.x + 70f * fx - 18f, p.y - 170f), size = Size(36f, 28f))
        }
        PropKind.TENT -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 110f, p.y - 14f), size = Size(220f, 32f))
            val col = if (pr.flip) Color(0xFFC62828) else Color(0xFF2F5D9C)
            val tent = Path().apply { moveTo(p.x - 100f, p.y); lineTo(p.x, p.y - 140f); lineTo(p.x + 100f, p.y); close() }
            drawPath(tent, Brush.horizontalGradient(listOf(lerp(col, Color.White, 0.3f), col, lerp(col, Color.Black, 0.35f)), startX = p.x - 100f, endX = p.x + 100f))
            drawPath(Path().apply { moveTo(p.x - 24f, p.y); lineTo(p.x, p.y - 70f); lineTo(p.x + 24f, p.y); close() }, lerp(col, Color.Black, 0.5f))
            drawLine(Color(0xFFFFD54F), Offset(p.x - 100f, p.y), Offset(p.x + 100f, p.y), strokeWidth = 4f)
            drawLine(Color(0xFF5D4037), Offset(p.x, p.y - 140f), Offset(p.x, p.y - 190f), strokeWidth = 4f)
            val wave = sin(time * 3f + p.x) * 6f
            drawPath(Path().apply { moveTo(p.x, p.y - 190f); lineTo(p.x + 40f, p.y - 182f + wave); lineTo(p.x, p.y - 172f); close() }, Color(0xFFFFD54F))
        }
        PropKind.CLOCK_TOWER -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 70f, p.y - 14f), size = Size(140f, 30f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFF2EDE2), Color(0xFFBDB3A2)), startX = p.x - 55f, endX = p.x + 55f), topLeft = Offset(p.x - 55f, p.y - 520f), size = Size(110f, 520f))
            for (k in 1 until 5) drawRect(Color(0x22000000), topLeft = Offset(p.x - 55f, p.y - k * 110f), size = Size(110f, 6f))
            drawPath(Path().apply { moveTo(p.x - 70f, p.y - 520f); lineTo(p.x, p.y - 680f); lineTo(p.x + 70f, p.y - 520f); close() }, Color(0xFFB8860B))
            val cc = Offset(p.x, p.y - 450f)
            drawCircle(Color(0xFFFFFBF2), radius = 40f, center = cc)
            drawCircle(Color(0xFFB8860B), radius = 40f, center = cc, style = Stroke(5f))
            val hr = time * 0.05f; val mn = time * 0.6f
            drawLine(Color(0xFF3E2723), cc, Offset(cc.x + sin(hr) * 22f, cc.y - cos(hr) * 22f), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(Color(0xFF3E2723), cc, Offset(cc.x + sin(mn) * 32f, cc.y - cos(mn) * 32f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawRect(Color(0xFF3E2723), topLeft = Offset(p.x - 20f, p.y - 330f), size = Size(40f, 70f))
        }
        PropKind.COLONNADE -> {
            // Aula Juara: setengah lingkaran tiang putih beratap (bagian belakang)
            val rx = 520f; val ry = 230f
            val cols = 11
            for (i in 0 until cols) {
                val a = PI_F + i * PI_F / (cols - 1)
                val cp = Offset(p.x + cos(a) * rx, p.y + 220f + sin(a) * ry)
                drawRect(Brush.horizontalGradient(listOf(Color(0xFFFFFBF2), Color(0xFFCFC6B6)), startX = cp.x - 18f, endX = cp.x + 18f), topLeft = Offset(cp.x - 18f, cp.y - 240f), size = Size(36f, 240f))
                drawRect(Color(0xFFE8DFC8), topLeft = Offset(cp.x - 26f, cp.y - 14f), size = Size(52f, 14f))
                drawRect(Color(0xFFE8DFC8), topLeft = Offset(cp.x - 26f, cp.y - 252f), size = Size(52f, 14f))
            }
            drawArc(Color(0xFFF7F3EA), 180f, 180f, false, topLeft = Offset(p.x - rx - 30f, p.y + 220f - ry - 270f), size = Size((rx + 30f) * 2f, ry * 2f), style = Stroke(34f))
            drawArc(Color(0xFFC9A54A), 180f, 180f, false, topLeft = Offset(p.x - rx - 30f, p.y + 220f - ry - 290f), size = Size((rx + 30f) * 2f, ry * 2f), style = Stroke(8f))
            // Papan peringkat (monumen)
            drawRect(Color(0xFF2F5D9C), topLeft = Offset(p.x - 90f, p.y - 120f), size = Size(180f, 110f))
            drawRect(Color(0xFFFFD54F), topLeft = Offset(p.x - 90f, p.y - 120f), size = Size(180f, 110f), style = Stroke(5f))
            for (k in 0 until 4) drawRect(Color(0xCCFFF8E1), topLeft = Offset(p.x - 70f, p.y - 100f + k * 22f), size = Size(140f - k * 20f, 8f))
        }
        PropKind.LAUNCHPAD -> {
            // Landasan terbang: platform bundar, cincin rune berputar, garis angin naik
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 210f, p.y - 70f), size = Size(420f, 150f))
            drawOval(Color(0xFFB8AE9C), topLeft = Offset(p.x - 200f, p.y - 80f), size = Size(400f, 150f))
            drawOval(Color(0xFFF2EDE2), topLeft = Offset(p.x - 190f, p.y - 90f), size = Size(380f, 140f))
            val g = 0.6f + sin(time * 2f) * 0.3f
            rotate(time * 25f, pivot = Offset(p.x, p.y - 20f)) {
                drawOval(Color(0xFF80DEEA).copy(alpha = g), topLeft = Offset(p.x - 150f, p.y - 70f), size = Size(300f, 100f), style = Stroke(6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(40f, 20f))))
            }
            for (k in 0 until 6) {
                val ph = ((time * 0.6f + k / 6f) % 1f)
                val x = p.x - 120f + k * 48f
                drawLine(Color.White.copy(alpha = 0.5f * (1f - ph)), Offset(x, p.y - 30f - ph * 260f), Offset(x + 6f, p.y - 90f - ph * 260f), strokeWidth = 3f)
            }
        }
        PropKind.MAILBOX -> {
            drawLine(Color(0xFF4E342E), p, Offset(p.x, p.y - 60f), strokeWidth = 8f)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE53935), Color(0xFF8E1B1B)), startY = p.y - 120f, endY = p.y - 60f), topLeft = Offset(p.x - 30f, p.y - 120f), size = Size(60f, 64f), cornerRadius = CornerRadius(16f))
            drawRect(Color(0xFF3E2723), topLeft = Offset(p.x - 18f, p.y - 100f), size = Size(36f, 6f))
            drawRect(Color(0xFFFFD54F), topLeft = Offset(p.x + 30f, p.y - 118f), size = Size(6f, 30f))
        }
        PropKind.PALISADE_BACK, PropKind.PALISADE_FRONT -> {
            val back = pr.kind == PropKind.PALISADE_BACK
            val c = if (back) p + Offset(0f, RING_RY) else p - Offset(0f, RING_RY)
            val n = 40
            for (i in 0 until n) {
                val a = i * PI_F * 2f / n
                val s = sin(a)
                if (back && s > 0f || !back && s <= 0f) continue
                if (cos(a) > 0.93f) continue // pintu masuk timur
                val sp = Offset(c.x + cos(a) * RING_RX, c.y + s * RING_RY)
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037)), startX = sp.x - 11f, endX = sp.x + 11f), topLeft = Offset(sp.x - 11f, sp.y - 90f), size = Size(22f, 90f))
                drawPath(Path().apply { moveTo(sp.x - 11f, sp.y - 90f); lineTo(sp.x, sp.y - 112f); lineTo(sp.x + 11f, sp.y - 90f); close() }, Color(0xFF6D4C41))
                drawLine(Color(0xFF4E342E), Offset(sp.x - 16f, sp.y - 60f), Offset(sp.x + 16f, sp.y - 60f), strokeWidth = 4f)
            }
        }
        PropKind.TEMPLE_SPIRE -> {
            drawOval(Color(0x33000000), topLeft = Offset(p.x - 60f, p.y - 14f), size = Size(120f, 30f))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFFFFBF2), Color(0xFFCFC6B6)), startX = p.x - 45f, endX = p.x + 45f), topLeft = Offset(p.x - 45f, p.y - 480f), size = Size(90f, 480f))
            for (k in 0 until 3) {
                val wy = p.y - 140f - k * 110f
                drawArc(Color(0xFF2F5D9C), 180f, 180f, true, topLeft = Offset(p.x - 16f, wy - 20f), size = Size(32f, 30f))
                drawRect(Color(0xFF2F5D9C), topLeft = Offset(p.x - 16f, wy - 5f), size = Size(32f, 40f))
                drawRect(Color(0x66FFF59D), topLeft = Offset(p.x - 10f, wy), size = Size(20f, 30f))
            }
            drawPath(Path().apply { moveTo(p.x - 60f, p.y - 480f); lineTo(p.x, p.y - 700f); lineTo(p.x + 60f, p.y - 480f); close() }, Brush.horizontalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFE0B848), Color(0xFF8D6A1E)), startX = p.x - 60f, endX = p.x + 60f))
            val g = 0.6f + sin(time * 2f + p.x) * 0.3f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF59D).copy(alpha = g), Color.Transparent), center = Offset(p.x, p.y - 720f), radius = 60f), radius = 60f, center = Offset(p.x, p.y - 720f))
            drawCircle(Color(0xFFFFF8E1), radius = 12f, center = Offset(p.x, p.y - 720f))
        }
        PropKind.DOME -> {
            // Kubah emas Rumah Lelang (di atas atap) + lentera
            val base = Offset(p.x, p.y - 330f)
            drawRect(Color(0xFFE8DFC8), topLeft = Offset(base.x - 150f, base.y - 30f), size = Size(300f, 40f))
            for (k in 0 until 7) drawRect(Color(0xFF2F5D9C), topLeft = Offset(base.x - 130f + k * 40f, base.y - 22f), size = Size(16f, 24f))
            drawArc(Brush.radialGradient(listOf(Color(0xFFFFF3C4), Color(0xFFE0B848), Color(0xFF8D6A1E)), center = Offset(base.x - 50f, base.y - 120f), radius = 220f), 180f, 180f, true,
                topLeft = Offset(base.x - 150f, base.y - 180f), size = Size(300f, 300f))
            for (k in 1 until 4) drawArc(Color(0x558D6A1E), 270f - k * 14f, k * 28f, false, topLeft = Offset(base.x - 150f, base.y - 180f), size = Size(300f, 300f), style = Stroke(3f))
            drawRect(Color(0xFFF7F3EA), topLeft = Offset(base.x - 20f, base.y - 210f), size = Size(40f, 40f))
            drawPath(Path().apply { moveTo(base.x - 26f, base.y - 210f); lineTo(base.x, base.y - 250f); lineTo(base.x + 26f, base.y - 210f); close() }, Color(0xFFE0B848))
        }
        else -> Unit
    }
}

/** Istana Kerajaan Archos: menara tengah berpuncak emas, dua sayap, menara sudut, panji biru, gerbang. */
private fun DrawScope.drawRoyalCastle(p: Offset, t: Float) {
    val marble = Color(0xFFF2EDE2)
    val shade = Color(0xFFC9BFAE)
    fun gold(y0: Float, y1: Float) = Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFE0B848), Color(0xFF9C7420)), startY = y0, endY = y1)
    fun tower(x: Float, baseY: Float, w: Float, h: Float, roofH: Float) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, marble, shade), startX = x - w / 2f, endX = x + w / 2f), topLeft = Offset(x - w / 2f, baseY - h), size = Size(w, h))
        for (k in 1 until (h / 90f).toInt()) drawRect(Color(0x18000000), topLeft = Offset(x - w / 2f, baseY - k * 90f), size = Size(w, 4f))
        val roof = Path().apply { moveTo(x - w * 0.62f, baseY - h); lineTo(x, baseY - h - roofH); lineTo(x + w * 0.62f, baseY - h); close() }
        drawPath(roof, Brush.horizontalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFE0B848), Color(0xFF8D6A1E)), startX = x - w * 0.62f, endX = x + w * 0.62f))
        drawPath(roof, Color(0x553E2723), style = Stroke(2.5f))
        drawLine(Color(0xFF8D6A1E), Offset(x, baseY - h - roofH), Offset(x, baseY - h - roofH - 50f), strokeWidth = 4f)
        val wave = sin(t * 2.5f + x * 0.01f) * 8f
        drawPath(Path().apply { moveTo(x, baseY - h - roofH - 50f); lineTo(x + 50f, baseY - h - roofH - 42f + wave); lineTo(x, baseY - h - roofH - 30f); close() }, Color(0xFF2F5D9C))
        for (k in 0 until 2) {
            val wy = baseY - h * (0.35f + k * 0.3f)
            drawArc(Color(0xFF1E3A5C), 180f, 180f, true, topLeft = Offset(x - 12f, wy - 16f), size = Size(24f, 24f))
            drawRect(Color(0xFF1E3A5C), topLeft = Offset(x - 12f, wy - 4f), size = Size(24f, 30f))
            drawRect(Color(0x55FFE082), topLeft = Offset(x - 8f, wy), size = Size(16f, 22f))
        }
    }
    // Bayangan
    drawOval(Color(0x33000000), topLeft = Offset(p.x - 800f, p.y - 60f), size = Size(1700f, 140f))
    // Sayap kiri & kanan
    listOf(-1f, 1f).forEach { s ->
        val wx = p.x + s * 470f
        drawRect(Brush.verticalGradient(listOf(marble, shade), startY = p.y - 360f, endY = p.y), topLeft = Offset(wx - 260f, p.y - 360f), size = Size(520f, 360f))
        drawPath(Path().apply { moveTo(wx - 290f, p.y - 360f); lineTo(wx, p.y - 500f); lineTo(wx + 290f, p.y - 360f); close() }, gold(p.y - 500f, p.y - 360f))
        for (k in 0 until 5) {
            val wxk = wx - 200f + k * 100f
            drawArc(Color(0xFF1E3A5C), 180f, 180f, true, topLeft = Offset(wxk - 18f, p.y - 260f), size = Size(36f, 36f))
            drawRect(Color(0xFF1E3A5C), topLeft = Offset(wxk - 18f, p.y - 242f), size = Size(36f, 60f))
            drawRect(Color(0x55FFE082), topLeft = Offset(wxk - 12f, p.y - 236f), size = Size(24f, 48f))
        }
        // Panji biru
        drawRect(Color(0xFF2F5D9C), topLeft = Offset(wx - 30f, p.y - 340f), size = Size(60f, 160f))
        drawPath(Path().apply { moveTo(wx - 30f, p.y - 180f); lineTo(wx, p.y - 150f); lineTo(wx + 30f, p.y - 180f); close() }, Color(0xFF2F5D9C))
        drawCircle(Color(0xFFFFD54F), radius = 14f, center = Offset(wx, p.y - 280f))
        tower(p.x + s * 730f, p.y, 140f, 520f, 200f)
        tower(p.x + s * 230f, p.y - 120f, 120f, 560f, 210f)
    }
    // Keep tengah
    drawRect(Brush.horizontalGradient(listOf(Color.White, marble, shade), startX = p.x - 220f, endX = p.x + 220f), topLeft = Offset(p.x - 220f, p.y - 620f), size = Size(440f, 620f))
    drawPath(Path().apply { moveTo(p.x - 250f, p.y - 620f); lineTo(p.x, p.y - 860f); lineTo(p.x + 250f, p.y - 620f); close() }, gold(p.y - 860f, p.y - 620f))
    tower(p.x, p.y - 620f, 150f, 260f, 260f)
    // Jendela mawar & gerbang
    drawCircle(Color(0xFF2F5D9C), radius = 56f, center = Offset(p.x, p.y - 470f))
    for (k in 0 until 8) { val a = k * PI_F / 4f; drawLine(Color(0xFFFFE082), Offset(p.x, p.y - 470f), Offset(p.x + cos(a) * 52f, p.y - 470f + sin(a) * 52f), strokeWidth = 3f) }
    drawCircle(Color(0xFFE0B848), radius = 56f, center = Offset(p.x, p.y - 470f), style = Stroke(6f))
    drawArc(Color(0xFF3E2723), 180f, 180f, true, topLeft = Offset(p.x - 90f, p.y - 300f), size = Size(180f, 160f))
    drawRect(Color(0xFF3E2723), topLeft = Offset(p.x - 90f, p.y - 220f), size = Size(180f, 220f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF8D5A3B), Color(0xFF5D3A24)), startY = p.y - 210f, endY = p.y), topLeft = Offset(p.x - 76f, p.y - 210f), size = Size(152f, 210f))
    drawLine(Color(0xFFFFD54F), Offset(p.x, p.y - 210f), Offset(p.x, p.y), strokeWidth = 4f)
    drawRect(Color(0xFFE8DFC8), topLeft = Offset(p.x - 160f, p.y - 20f), size = Size(320f, 24f))
}

/** Menara Akademi Arcane: menara spiral ungu bertingkat, kristal mengorbit, observatorium berkubah, lingkar rune. */
private fun DrawScope.drawArcaneTower(p: Offset, t: Float) {
    // Lingkar rune di dasar
    val g = 0.5f + sin(t * 1.5f) * 0.3f
    drawOval(Color(0xFFB388FF).copy(alpha = 0.5f * g), topLeft = Offset(p.x - 260f, p.y - 60f), size = Size(520f, 140f), style = Stroke(6f))
    drawOval(Color(0x33000000), topLeft = Offset(p.x - 200f, p.y - 30f), size = Size(400f, 80f))
    // Observatorium di kanan
    val ob = Offset(p.x + 230f, p.y)
    drawRect(Brush.horizontalGradient(listOf(Color(0xFFF2EDE2), Color(0xFFBDB3A2)), startX = ob.x - 110f, endX = ob.x + 110f), topLeft = Offset(ob.x - 110f, ob.y - 170f), size = Size(220f, 170f))
    drawArc(Brush.radialGradient(listOf(Color(0xFF90A4AE), Color(0xFF455A64)), center = Offset(ob.x - 30f, ob.y - 220f), radius = 160f), 180f, 180f, true, topLeft = Offset(ob.x - 120f, ob.y - 290f), size = Size(240f, 240f))
    drawLine(Color(0xFF37474F), Offset(ob.x + 10f, ob.y - 250f), Offset(ob.x + 100f, ob.y - 330f), strokeWidth = 18f, cap = StrokeCap.Round)
    drawRect(Color(0xFF263238), topLeft = Offset(ob.x - 14f, ob.y - 290f), size = Size(28f, 70f))
    // Menara spiral meruncing
    val segs = 5
    for (k in 0 until segs) {
        val w0 = 150f - k * 18f
        val y0 = p.y - k * 150f
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFF2EDE2), Color(0xFFD8CFBF), Color(0xFF9E9482)), startX = p.x - w0, endX = p.x + w0), topLeft = Offset(p.x - w0, y0 - 150f), size = Size(w0 * 2f, 150f))
        // Pita spiral ungu
        drawPath(Path().apply {
            moveTo(p.x - w0, y0 - 30f); lineTo(p.x + w0, y0 - 110f); lineTo(p.x + w0, y0 - 80f); lineTo(p.x - w0, y0); close()
        }, Color(0xFF7E57C2).copy(alpha = 0.85f))
        drawArc(Color(0xFF311B92), 180f, 180f, true, topLeft = Offset(p.x - 18f, y0 - 120f), size = Size(36f, 34f))
        drawRect(Color(0xFF311B92), topLeft = Offset(p.x - 18f, y0 - 103f), size = Size(36f, 44f))
        drawRect(Color(0xFFB388FF).copy(alpha = g), topLeft = Offset(p.x - 12f, y0 - 98f), size = Size(24f, 36f))
        drawRect(Color(0xFFE8DFC8), topLeft = Offset(p.x - w0 - 14f, y0 - 156f), size = Size(w0 * 2f + 28f, 14f))
    }
    val topY = p.y - segs * 150f
    drawPath(Path().apply { moveTo(p.x - 90f, topY); lineTo(p.x, topY - 260f); lineTo(p.x + 90f, topY); close() }, Brush.horizontalGradient(listOf(Color(0xFFB39DDB), Color(0xFF5E35B1), Color(0xFF311B92)), startX = p.x - 90f, endX = p.x + 90f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE1BEE7), Color.Transparent), center = Offset(p.x, topY - 280f), radius = 60f), radius = 60f, center = Offset(p.x, topY - 280f))
    // Kristal mengorbit + cincin emas
    val oc = Offset(p.x, topY - 120f)
    drawOval(Color(0xFFFFD54F).copy(alpha = 0.7f), topLeft = Offset(oc.x - 220f, oc.y - 50f), size = Size(440f, 100f), style = Stroke(4f))
    for (i in 0 until 5) {
        val a = t * 0.8f + i * 1.257f
        val cp = Offset(oc.x + cos(a) * 220f, oc.y + sin(a) * 50f)
        drawPath(Path().apply { moveTo(cp.x, cp.y - 30f); lineTo(cp.x + 12f, cp.y); lineTo(cp.x, cp.y + 16f); lineTo(cp.x - 12f, cp.y); close() },
            Brush.verticalGradient(listOf(Color(0xFFE6FBFF), Color(0xFF7FE7FF)), startY = cp.y - 30f, endY = cp.y + 16f))
    }
}

/** Kunang-kunang di desa elf (di atas semua objek). */
private fun DrawScope.drawFireflies(left: Float, top: Float, w: Float, h: Float, time: Float) {
    for (i in 0 until 40) {
        val bx = ((i * 977f) % TOWN_W)
        val byy = 320f + ((i * 613f) % (TOWN_H - 420f))
        val p = Offset(bx + sin(time * 0.5f + i) * 60f, byy + cos(time * 0.4f + i * 1.3f) * 40f)
        if (p.x < left - 20f || p.x > left + w + 20f || p.y < top - 20f || p.y > top + h + 20f) continue
        val b = (sin(time * 3f + i * 2.1f) + 1f) / 2f
        drawCircle(Color(0xFFDFFF8F).copy(alpha = 0.15f + b * 0.3f), radius = 12f, center = p)
        drawCircle(Color(0xFFF4FF81).copy(alpha = 0.4f + b * 0.6f), radius = 3.5f, center = p)
    }
}


/** Tombol menu kecil (ikon + label), sama gaya dengan open world. */
@Composable
private fun TownMenuButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xB3000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, style = SaoTypography.itemCaption, color = Color.White)
    }
}
