package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.aincrad.launcher.ui.world.WORLD_LINKS
import com.aincrad.launcher.ui.world.WorldArea
import kotlin.math.abs
import kotlin.math.hypot

/** Landmark khas tiap area open world (digambar renderer). */
enum class Landmark { VERDANT, LAKE, MINES, RUINS, WOODS, HIVE, LAIR, LABYRINTH, ARENA, PASTURE, MESA, CANYON, MARSH, VALLEY, GORGE, MOBA, GLADE, FALLS, MOOR, FROST, HOLLOW, ELFWOOD }

/** Sub-zona di dalam area: satu jenis monster, tingkat kesulitan 0..1 dari rentang level area. */
class SubZone(val id: String, val name: String, val fx: Float, val fy: Float, val monsterId: String, val difficulty: Float, val color: Color)

/** Mini boss (rank 1) atau boss utama (rank 2) dengan drop unik. */
class BossSpec(val name: String, val baseId: String, val fx: Float, val fy: Float, val rank: Int, val uniqueDrop: String, val zoneId: String? = null)

/** Gerbang ke area/kota tetangga. (nx, ny) = arah keluar (normal tepi peta). */
class FieldGate(val target: WorldArea, val x: Float, val y: Float, val nx: Float, val ny: Float) {
    /** Titik muncul saat datang lewat gerbang ini (sedikit ke dalam peta). */
    val entryX get() = x - nx * 380f
    val entryY get() = y - ny * 380f
}

/**
 * Satu area open world (peta terpisah). Monster, mini boss, gerbang dan landmark hanya milik area ini.
 */
class FieldRegion(
    val area: WorldArea,
    val name: String,
    val w: Float,
    val h: Float,
    val minLv: Int,
    val maxLv: Int,
    /** Bioma dasar + bioma sekunder (noise) bila ada. */
    val base: FieldEngine.Biome,
    val secondary: FieldEngine.Biome?,
    val secondaryAmount: Float,
    val zones: List<SubZone>,
    val bosses: List<BossSpec>,
    val landmark: Landmark,
    val hubFx: Float = 0.5f,
    val hubFy: Float = 0.5f,
    /** Danau/kolam: pusat (fraksi) & jari-jari (unit dunia). */
    val pond: Pair<Offset, Offset>? = null,
    val gateOverride: Map<WorldArea, Offset> = emptyMap(),
    val mood: String = "",
    /** Warna atmosfer (color grading layar) area ini; transparan = cahaya siang biasa. */
    val grade: Color = Color.Transparent,
) {
    /** Lantai Aincrad area ini. */
    val floor: Int get() = area.floor
    val hub get() = Offset(w * hubFx, h * hubFy)
    /** Altar save point area ini (dekat alun-alun/landmark). */
    val altar get() = Offset((w * hubFx + 450f).coerceAtMost(w - 300f), (h * hubFy + 650f).coerceAtMost(h - 300f))
    val levels get() = "LV $minLv-$maxLv"
    fun levelAt(difficulty: Float) = (minLv + (maxLv - minLv) * difficulty).toInt()

    val pondWorld: Pair<Offset, Offset>? get() = pond?.let { (c, r) -> Offset(c.x * w, c.y * h) to r }

    /** Gerbang dihitung dari arah tetangga di World Map, ditempatkan di tepi peta. */
    val gates: List<FieldGate> by lazy {
        val out = ArrayList<FieldGate>()
        val neighbors = if (area == WorldArea.ARENA) emptyList() else WORLD_LINKS.mapNotNull { (a, b) -> when (area) { a -> b; b -> a; else -> null } }
            .filter { it != WorldArea.ARENA }
        val inset = 420f
        neighbors.forEach { t ->
            gateOverride[t]?.let { p ->
                val nx = if (p.x > w * 0.85f) 1f else if (p.x < w * 0.15f) -1f else 0f
                val ny = if (nx == 0f) (if (p.y < h / 2) -1f else 1f) else 0f
                out += FieldGate(t, p.x, p.y, nx, ny)
                return@forEach
            }
            var dx = t.mapX - area.mapX
            var dy = (t.mapY - area.mapY) * 0.75f
            val len = hypot(dx, dy).coerceAtLeast(0.001f)
            dx /= len; dy /= len
            val cx = w / 2; val cy = h / 2
            val tx = if (abs(dx) < 1e-4f) Float.MAX_VALUE else ((if (dx > 0) w - inset else inset) - cx) / dx
            val ty = if (abs(dy) < 1e-4f) Float.MAX_VALUE else ((if (dy > 0) h - inset else inset) - cy) / dy
            val tt = minOf(tx, ty)
            var gx = cx + dx * tt
            var gy = cy + dy * tt
            val vertical = tx < ty
            // Jaga jarak antar gerbang pada tepi yang sama
            repeat(4) {
                val clash = out.firstOrNull { hypot(it.x - gx, it.y - gy) < 1600f } ?: return@repeat
                if (vertical) gy = (gy + if (gy >= clash.y) 1600f else -1600f).coerceIn(inset + 300f, h - inset - 300f)
                else gx = (gx + if (gx >= clash.x) 1600f else -1600f).coerceIn(inset + 300f, w - inset - 300f)
            }
            out += if (vertical) FieldGate(t, gx, gy, if (dx > 0) 1f else -1f, 0f) else FieldGate(t, gx, gy, 0f, if (dy > 0) 1f else -1f)
        }
        out
    }

    fun gateTo(t: WorldArea) = gates.firstOrNull { it.target == t }

    /** Sub-zona sebagai [FieldZone] (dipakai HUD, minimap, banner zona). */
    val fieldZones: List<FieldZone> by lazy {
        zones.map { z ->
            val boss = bosses.firstOrNull { it.rank == 1 && it.zoneId == z.id }
            val lvA = levelAt((z.difficulty - 0.15f).coerceAtLeast(0f)); val lvB = levelAt((z.difficulty + 0.15f).coerceAtMost(1f))
            FieldZone(z.id, z.name, Offset(z.fx * w, z.fy * h), z.monsterId, "LV $lvA-$lvB", boss?.name ?: "-",
                boss?.let { Offset(it.fx * w, it.fy * h) } ?: Offset(z.fx * w, z.fy * h), z.color)
        }
    }

    fun zoneAt(x: Float, y: Float): FieldZone = fieldZones.minBy { (it.center.x - x) * (it.center.x - x) + (it.center.y - y) * (it.center.y - y) }

    /** Titik berburu untuk monster [monsterId] (pusat sub-zona yang cocok). */
    fun huntSpot(monsterId: String?): Offset =
        FieldRegions.findSpots[monsterId]?.takeIf { it.first == area }?.let { Offset(it.second.x * w, it.second.y * h) }
            ?: zones.firstOrNull { it.monsterId == monsterId }?.let { Offset(it.fx * w, it.fy * h) }
            ?: bosses.firstOrNull { it.baseId == monsterId }?.let { Offset(it.fx * w, it.fy * h + 400f) }
            ?: hub
}

object FieldRegions {
    private val W = 15000f
    private val H = 11000f
    private val G = Color(0xFF9CCC65)

    val all: List<FieldRegion> = listOf(
        FieldRegion(
            WorldArea.PLAINS, "Padang Verdant", W, H, 1, 6, FieldEngine.Biome.MEADOW, FieldEngine.Biome.FOREST, 0.16f,
            zones = listOf(
                SubZone("v_grass", "Padang Rumput", 0.45f, 0.66f, "boar", 0.05f, G),
                SubZone("v_pond", "Tepi Kolam", 0.72f, 0.42f, "slime", 0.45f, Color(0xFF4FC3F7)),
                SubZone("v_wind", "Bukit Angin", 0.24f, 0.30f, "wolf", 0.85f, Color(0xFFDCE775)),
            ),
            bosses = listOf(
                BossSpec("Raja Babi Hutan", "boar", 0.58f, 0.80f, 1, "u_boar_tusk", "v_grass"),
                BossSpec("Slime Raksasa", "slime", 0.80f, 0.55f, 1, "u_slime_core", "v_pond"),
                BossSpec("Serigala Padang", "wolf", 0.14f, 0.22f, 1, "u_gale_fang", "v_wind"),
            ),
            landmark = Landmark.VERDANT,
            pond = Offset(0.72f, 0.30f) to Offset(1100f, 700f),
            mood = "Padang hijau berangin dengan kincir tua dan kolam jernih.",
        ),
        FieldRegion(
            WorldArea.LAKE, "Danau Cermin", W, H, 5, 12, FieldEngine.Biome.MEADOW, FieldEngine.Biome.FOREST, 0.22f,
            zones = listOf(
                SubZone("l_beach", "Pantai Cermin", 0.22f, 0.84f, "slime", 0.05f, Color(0xFF80DEEA)),
                SubZone("l_mangrove", "Rawa Bakau", 0.80f, 0.80f, "slime", 0.5f, Color(0xFF4DB6AC)),
                SubZone("l_cliff", "Tebing Tawon", 0.84f, 0.22f, "hornet", 0.9f, Color(0xFFFFD54F)),
            ),
            bosses = listOf(
                BossSpec("Slime Kristal", "slime", 0.10f, 0.92f, 1, "u_mirror_veil", "l_beach"),
                BossSpec("Ratu Lumpur", "slime", 0.90f, 0.90f, 1, "u_mud_mail", "l_mangrove"),
                BossSpec("Penjaga Tebing", "hornet", 0.70f, 0.10f, 1, "u_tide_bow", "l_cliff"),
            ),
            landmark = Landmark.LAKE, hubFy = 0.88f,
            pond = Offset(0.45f, 0.48f) to Offset(3200f, 2000f),
            mood = "Danau luas sebening cermin, dermaga kayu dan rawa bakau.",
        ),
        FieldRegion(
            WorldArea.MINES, "Bukit Tembaga", W, H, 8, 16, FieldEngine.Biome.HIGHLAND, FieldEngine.Biome.MEADOW, 0.25f,
            zones = listOf(
                SubZone("m_slope", "Lereng Tembaga", 0.28f, 0.40f, "kobold", 0.05f, Color(0xFFFFB74D)),
                SubZone("m_gap", "Celah Serigala", 0.50f, 0.78f, "wolf", 0.45f, Color(0xFFBCAAA4)),
                SubZone("m_deep", "Tambang Dalam", 0.70f, 0.40f, "kobold", 0.8f, Color(0xFFFF8A65)),
            ),
            bosses = listOf(
                BossSpec("Mandor Kobold", "kobold", 0.18f, 0.20f, 1, "u_foreman_pick", "m_slope"),
                BossSpec("Serigala Tembaga", "wolf", 0.36f, 0.90f, 1, "u_copper_greaves", "m_gap"),
                BossSpec("Penambang Gila", "kobold", 0.62f, 0.20f, 1, "u_lantern_charm", "m_deep"),
                BossSpec("Bronzefang, Raja Tambang", "chief", 0.86f, 0.84f, 2, "u_bronzefang_crown"),
            ),
            landmark = Landmark.MINES, hubFx = 0.45f,
            mood = "Bukit berbatu kemerahan, rel tambang dan gua bijih tembaga.",
        ),
        FieldRegion(
            WorldArea.RUINS, "Reruntuhan Kuno", W, H, 10, 18, FieldEngine.Biome.HIGHLAND, FieldEngine.Biome.FOREST, 0.3f,
            zones = listOf(
                SubZone("r_pillar", "Halaman Pilar", 0.62f, 0.38f, "treant", 0.05f, Color(0xFFB39DDB)),
                SubZone("r_tomb", "Makam Sunyi", 0.55f, 0.80f, "wolf", 0.45f, Color(0xFF90A4AE)),
                SubZone("r_temple", "Kuil Runtuh", 0.32f, 0.62f, "treant", 0.8f, Color(0xFFCE93D8)),
            ),
            bosses = listOf(
                BossSpec("Treant Lumut", "treant", 0.70f, 0.20f, 1, "u_moss_shield", "r_pillar"),
                BossSpec("Serigala Hantu", "wolf", 0.66f, 0.90f, 1, "u_ghost_cloak", "r_tomb"),
                BossSpec("Golem Pilar", "treant", 0.30f, 0.84f, 1, "u_pillar_hammer", "r_temple"),
                BossSpec("Eldroot, Treant Purba", "treant", 0.13f, 0.42f, 2, "u_eldroot_staff"),
            ),
            landmark = Landmark.RUINS, hubFx = 0.42f, hubFy = 0.45f,
            mood = "Pilar runtuh, kristal liar ungu dan kuil peradaban lama.",
        ),
        FieldRegion(
            WorldArea.WOODS, "Hutan Bisikan", W, H, 12, 22, FieldEngine.Biome.FOREST, FieldEngine.Biome.MEADOW, 0.22f,
            zones = listOf(
                SubZone("w_wolf", "Rimba Serigala", 0.28f, 0.30f, "wolf", 0.15f, Color(0xFF66BB6A)),
                SubZone("w_treant", "Hutan Treant", 0.72f, 0.34f, "treant", 0.55f, Color(0xFF2E7D32)),
                SubZone("w_boar", "Lembah Babi Besi", 0.50f, 0.78f, "boar", 0.9f, Color(0xFFA1887F)),
            ),
            bosses = listOf(
                BossSpec("Alpha Serigala", "wolf", 0.18f, 0.45f, 1, "u_alpha_pelt", "w_wolf"),
                BossSpec("Treant Berbisik", "treant", 0.84f, 0.50f, 1, "u_whisper_bow", "w_treant"),
                BossSpec("Babi Taring Besi", "boar", 0.40f, 0.90f, 1, "u_ironhide_boots", "w_boar"),
            ),
            landmark = Landmark.WOODS,
            mood = "Hutan lebat yang berbisik, dengan Pohon Tua raksasa di tengahnya.",
        ),
        FieldRegion(
            WorldArea.HIVE, "Sarang Tawon", W, H, 16, 26, FieldEngine.Biome.HIGHLAND, FieldEngine.Biome.FOREST, 0.3f,
            zones = listOf(
                SubZone("h_honey", "Padang Madu", 0.30f, 0.62f, "hornet", 0.1f, Color(0xFFFFE082)),
                SubZone("h_wax", "Gua Lilin", 0.60f, 0.28f, "slime", 0.5f, Color(0xFFFFCC80)),
                SubZone("h_throne", "Takhta Ratu", 0.76f, 0.72f, "hornet", 0.9f, Color(0xFFFFB300)),
            ),
            bosses = listOf(
                BossSpec("Tawon Baja", "hornet", 0.18f, 0.80f, 1, "u_steel_wing", "h_honey"),
                BossSpec("Slime Madu", "slime", 0.48f, 0.14f, 1, "u_honey_helm", "h_wax"),
                BossSpec("Ratu Tawon", "hornet", 0.86f, 0.86f, 1, "u_queen_stinger", "h_throne"),
            ),
            landmark = Landmark.HIVE, hubFx = 0.45f,
            mood = "Tebing kuning penuh sarang tawon raksasa dan aliran madu.",
        ),
        FieldRegion(
            WorldArea.LAIR, "Dataran Kobold", W, H, 20, 30, FieldEngine.Biome.HIGHLAND, FieldEngine.Biome.MEADOW, 0.2f,
            zones = listOf(
                SubZone("k_camp", "Kamp Kobold", 0.45f, 0.58f, "kobold", 0.1f, Color(0xFFFF8A65)),
                SubZone("k_kennel", "Kandang Serigala", 0.72f, 0.80f, "wolf", 0.5f, Color(0xFFBCAAA4)),
                SubZone("k_snow", "Tebing Salju", 0.55f, 0.14f, "wolf", 0.9f, Color(0xFFE1F5FE)),
            ),
            bosses = listOf(
                BossSpec("Kapten Kobold", "kobold", 0.36f, 0.70f, 1, "u_captain_shield", "k_camp"),
                BossSpec("Pawang Serigala", "wolf", 0.92f, 0.80f, 1, "u_tamer_whip", "k_kennel"),
                BossSpec("Dukun Kobold", "kobold", 0.40f, 0.10f, 1, "u_shaman_mask", "k_snow"),
            ),
            landmark = Landmark.LAIR,
            gateOverride = mapOf(WorldArea.PASTURE to Offset(W * 0.78f, 420f)),
            mood = "Dataran tinggi kobold: kemah, api unggun dan tebing salju di utara. Tangga Aincrad naik ke Floor 2.",
        ),
        FieldRegion(
            WorldArea.DUNGEON, "Labirin Kobold", 10000f, 8000f, 26, 36, FieldEngine.Biome.HIGHLAND, null, 0f,
            zones = listOf(
                SubZone("d_outer", "Lorong Luar", 0.50f, 0.75f, "kobold", 0.2f, Color(0xFFEF9A9A)),
                SubZone("d_mid", "Lorong Tengah", 0.45f, 0.55f, "kobold", 0.55f, Color(0xFFEF5350)),
                SubZone("d_guard", "Ruang Penjaga", 0.50f, 0.38f, "kobold", 0.9f, Color(0xFFC62828)),
            ),
            bosses = listOf(
                BossSpec("Penjaga Labirin", "kobold", 0.30f, 0.75f, 1, "u_maze_key", "d_outer"),
                BossSpec("Sentinel Kobold", "kobold", 0.65f, 0.55f, 1, "u_sentinel_plate", "d_mid"),
                BossSpec("Penyihir Kobold", "kobold", 0.29f, 0.375f, 1, "u_hex_rod", "d_guard"),
                BossSpec("Kobold Overlord", "chief", 0.50f, 0.23125f, 2, "u_overlord_cleaver"),
            ),
            landmark = Landmark.LABYRINTH, hubFx = 0.9f, hubFy = 0.74375f,
            gateOverride = mapOf(WorldArea.LAIR to Offset(9580f, 5950f)),
            mood = "Labirin batu gelap. Kobold Overlord menunggu di ruang utara.",
        ),
        // ======================= FLOOR 2: URBUS =======================
        FieldRegion(
            WorldArea.PASTURE, "Padang Banteng", W, H, 30, 35, FieldEngine.Biome.STEPPE, FieldEngine.Biome.MEADOW, 0.2f,
            zones = listOf(
                SubZone("p_grass", "Padang Ilalang", 0.42f, 0.70f, "bull", 0.05f, Color(0xFFFFD54F)),
                SubZone("p_pond", "Kolam Ternak", 0.74f, 0.40f, "toad", 0.45f, Color(0xFF4DB6AC)),
                SubZone("p_horn", "Bukit Tanduk", 0.24f, 0.30f, "bull", 0.9f, Color(0xFFFFB74D)),
            ),
            bosses = listOf(
                BossSpec("Banteng Gemuruh", "bull", 0.56f, 0.84f, 1, "u_thunder_horn", "p_grass"),
                BossSpec("Katak Raja Kolam", "toad", 0.86f, 0.52f, 1, "u_toad_crown", "p_pond"),
                BossSpec("Tanduk Baja", "bull", 0.12f, 0.20f, 1, "u_steelhorn_axe", "p_horn"),
            ),
            landmark = Landmark.PASTURE, hubFx = 0.52f, hubFy = 0.52f,
            pond = Offset(0.74f, 0.28f) to Offset(1200f, 760f),
            gateOverride = mapOf(WorldArea.LAIR to Offset(W * 0.24f, H - 420f)),
            mood = "Padang ilalang emas berangin, peternakan tua dan Tangga Aincrad dari Floor 1.",
            grade = Color(0x18FFC86B),
        ),
        FieldRegion(
            WorldArea.MESA, "Dataran Meja Batu", W, H, 32, 38, FieldEngine.Biome.MESA, FieldEngine.Biome.STEPPE, 0.25f,
            zones = listOf(
                SubZone("ms_foot", "Kaki Tebing", 0.62f, 0.70f, "lizard", 0.05f, Color(0xFFFF8A65)),
                SubZone("ms_red", "Padang Batu Merah", 0.34f, 0.74f, "scorpion", 0.5f, Color(0xFFE57373)),
                SubZone("ms_top", "Puncak Meja", 0.36f, 0.30f, "lizard", 0.9f, Color(0xFFFFAB91)),
            ),
            bosses = listOf(
                BossSpec("Kadal Batu Purba", "lizard", 0.74f, 0.82f, 1, "u_stonescale_mail", "ms_foot"),
                BossSpec("Kalajengking Merah", "scorpion", 0.22f, 0.86f, 1, "u_red_stinger", "ms_red"),
                BossSpec("Penguasa Puncak", "lizard", 0.22f, 0.20f, 1, "u_summit_boots", "ms_top"),
                BossSpec("Gargantua, Kadal Mesa", "lizard", 0.84f, 0.22f, 2, "u_mesa_crown"),
            ),
            landmark = Landmark.MESA, hubFx = 0.55f, hubFy = 0.50f,
            mood = "Bukit meja merah menjulang, debu berputar dan sisik kadal berkilat di bawah matahari.",
            grade = Color(0x22FF8A3D),
        ),
        FieldRegion(
            WorldArea.CANYON, "Ngarai Angin", W, H, 35, 41, FieldEngine.Biome.MESA, FieldEngine.Biome.HIGHLAND, 0.3f,
            zones = listOf(
                SubZone("c_sand", "Pasir Berbisik", 0.30f, 0.70f, "scorpion", 0.1f, Color(0xFFFFCC80)),
                SubZone("c_path", "Jalur Prajurit", 0.70f, 0.66f, "taurus", 0.5f, Color(0xFFBCAAA4)),
                SubZone("c_deep", "Dasar Ngarai", 0.62f, 0.24f, "scorpion", 0.9f, Color(0xFFFF7043)),
            ),
            bosses = listOf(
                BossSpec("Kalajengking Pasir", "scorpion", 0.16f, 0.82f, 1, "u_sand_quiver", "c_sand"),
                BossSpec("Komandan Taurus", "taurus", 0.86f, 0.80f, 1, "u_taurus_hammer", "c_path"),
                BossSpec("Ratu Kalajengking", "scorpion", 0.78f, 0.12f, 1, "u_scorpion_whip", "c_deep"),
            ),
            landmark = Landmark.CANYON, hubFx = 0.46f, hubFy = 0.48f,
            mood = "Ngarai berangin: lengkung batu raksasa, dasar sungai kering dan jembatan tali.",
            grade = Color(0x1EFFA060),
        ),
        FieldRegion(
            WorldArea.MARSH, "Rawa Kabut", W, H, 37, 43, FieldEngine.Biome.MARSH, FieldEngine.Biome.FOREST, 0.2f,
            zones = listOf(
                SubZone("mr_edge", "Tepi Rawa", 0.26f, 0.76f, "toad", 0.1f, Color(0xFF80CBC4)),
                SubZone("mr_dead", "Bakau Mati", 0.76f, 0.74f, "lizard", 0.5f, Color(0xFF8D9E6B)),
                SubZone("mr_heart", "Jantung Kabut", 0.70f, 0.22f, "toad", 0.9f, Color(0xFF4DB6AC)),
            ),
            bosses = listOf(
                BossSpec("Katak Racun", "toad", 0.12f, 0.86f, 1, "u_venom_orb", "mr_edge"),
                BossSpec("Kadal Lumpur", "lizard", 0.88f, 0.86f, 1, "u_mudscale_vest", "mr_dead"),
                BossSpec("Hantu Kabut", "toad", 0.86f, 0.12f, 1, "u_mist_robe", "mr_heart"),
            ),
            landmark = Landmark.MARSH, hubFx = 0.44f, hubFy = 0.50f,
            pond = Offset(0.50f, 0.30f) to Offset(2600f, 1500f),
            mood = "Rawa gelap berkabut, titian kayu lapuk, pohon mati dan kunang-kunang.",
            grade = Color(0x2A3FA08C),
        ),
        FieldRegion(
            WorldArea.VALLEY, "Lembah Taran", W, H, 39, 45, FieldEngine.Biome.STEPPE, FieldEngine.Biome.FOREST, 0.25f,
            zones = listOf(
                SubZone("vl_farm", "Ladang Taran", 0.40f, 0.72f, "bull", 0.1f, Color(0xFFDCE775)),
                SubZone("vl_ruin", "Desa Runtuh", 0.72f, 0.46f, "taurus", 0.5f, Color(0xFFBCAAA4)),
                SubZone("vl_camp", "Kamp Taurus", 0.30f, 0.24f, "taurus", 0.9f, Color(0xFFFF8A65)),
            ),
            bosses = listOf(
                BossSpec("Banteng Hitam", "bull", 0.20f, 0.84f, 1, "u_blackhide_boots", "vl_farm"),
                BossSpec("Kepala Rampok Taurus", "taurus", 0.88f, 0.56f, 1, "u_taran_amulet", "vl_ruin"),
                BossSpec("Jenderal Taurus", "taurus", 0.16f, 0.14f, 1, "u_general_cleaver", "vl_camp"),
            ),
            landmark = Landmark.VALLEY, hubFx = 0.52f, hubFy = 0.54f,
            mood = "Lembah ladang gandum, kincir angin dan desa Taran yang diduduki pasukan taurus.",
            grade = Color(0x16FFE08A),
        ),
        FieldRegion(
            WorldArea.GORGE, "Jurang Kristal", W, H, 42, 48, FieldEngine.Biome.HIGHLAND, FieldEngine.Biome.MESA, 0.35f,
            zones = listOf(
                SubZone("g_crack", "Celah Kristal", 0.66f, 0.72f, "scorpion", 0.1f, Color(0xFFB388FF)),
                SubZone("g_fort", "Benteng Tanduk", 0.30f, 0.66f, "taurus", 0.5f, Color(0xFFBCAAA4)),
                SubZone("g_cave", "Gua Permata", 0.64f, 0.26f, "lizard", 0.9f, Color(0xFF80DEEA)),
            ),
            bosses = listOf(
                BossSpec("Kalajengking Kristal", "scorpion", 0.82f, 0.84f, 1, "u_crystal_earring", "g_crack"),
                BossSpec("Penjaga Benteng Taurus", "taurus", 0.16f, 0.80f, 1, "u_horn_shield", "g_fort"),
                BossSpec("Basilisk Permata", "lizard", 0.80f, 0.14f, 1, "u_gem_staff", "g_cave"),
                BossSpec("Nerakhan, Basilisk Kristal", "lizard", 0.14f, 0.26f, 2, "u_nerakhan_bow"),
            ),
            landmark = Landmark.GORGE, hubFx = 0.48f, hubFy = 0.48f,
            gateOverride = mapOf(WorldArea.GLADE to Offset(W * 0.34f, 420f)),
            mood = "Jurang batu ungu penuh kristal raksasa yang berdenyut cahaya, dijaga benteng taurus.",
            grade = Color(0x247A5CFF),
        ),
        FieldRegion(
            WorldArea.LABYRINTH2, "Labirin Taurus", 10000f, 8000f, 46, 52, FieldEngine.Biome.MESA, null, 0f,
            zones = listOf(
                SubZone("t_outer", "Lorong Luar", 0.50f, 0.75f, "taurus", 0.2f, Color(0xFFEF9A9A)),
                SubZone("t_mid", "Lorong Tengah", 0.45f, 0.55f, "taurus", 0.55f, Color(0xFFEF5350)),
                SubZone("t_guard", "Ruang Penjaga", 0.50f, 0.38f, "taurus", 0.9f, Color(0xFFC62828)),
            ),
            bosses = listOf(
                BossSpec("Penjaga Gerbang Taurus", "taurus", 0.30f, 0.75f, 1, "u_gatekeeper_helm", "t_outer"),
                BossSpec("Taurus Berzirah", "taurus", 0.65f, 0.55f, 1, "u_bull_plate", "t_mid"),
                BossSpec("Dukun Taurus", "taurus", 0.29f, 0.375f, 1, "u_taurus_tome", "t_guard"),
                BossSpec("Asterion, Raja Taurus", "taurus_king", 0.50f, 0.23125f, 2, "u_asterion_axe"),
            ),
            landmark = Landmark.LABYRINTH, hubFx = 0.9f, hubFy = 0.74375f,
            gateOverride = mapOf(WorldArea.GORGE to Offset(9580f, 5950f)),
            mood = "Labirin batu merah bergema derap kaki. Asterion menunggu di ruang utara.",
            grade = Color(0x22B0302A),
        ),
        // ======================= FLOOR 3: ARCHOS =======================
        FieldRegion(
            WorldArea.GLADE, "Rimba Menara", W, H, 50, 55, FieldEngine.Biome.FOREST, FieldEngine.Biome.MEADOW, 0.25f,
            zones = listOf(
                SubZone("gl_root", "Akar Raksasa", 0.40f, 0.72f, "nepenthes", 0.05f, Color(0xFF9CCC65)),
                SubZone("gl_glow", "Hutan Bercahaya", 0.74f, 0.42f, "wisp", 0.45f, Color(0xFF80DEEA)),
                SubZone("gl_crown", "Mahkota Rimba", 0.26f, 0.28f, "nepenthes", 0.9f, Color(0xFF66BB6A)),
            ),
            bosses = listOf(
                BossSpec("Nepenthes Ratu", "nepenthes", 0.18f, 0.84f, 1, "u_nectar_charm", "gl_root"),
                BossSpec("Roh Lentera Tua", "wisp", 0.88f, 0.54f, 1, "u_wisp_lantern", "gl_glow"),
                BossSpec("Penjaga Pohon Menara", "nepenthes", 0.12f, 0.16f, 1, "u_towerbark_mail", "gl_crown"),
            ),
            landmark = Landmark.GLADE, hubFx = 0.52f, hubFy = 0.52f,
            gateOverride = mapOf(WorldArea.GORGE to Offset(W * 0.30f, H - 420f)),
            mood = "Pohon setinggi menara menutup langit, berkas cahaya menembus kanopi dan Tangga Aincrad dari Floor 2.",
            grade = Color(0x1E6BCB77),
        ),
        FieldRegion(
            WorldArea.FALLS, "Tebing Air Terjun", W, H, 52, 58, FieldEngine.Biome.HIGHLAND, FieldEngine.Biome.FOREST, 0.3f,
            zones = listOf(
                SubZone("fl_pool", "Kolam Bawah", 0.34f, 0.72f, "spider", 0.1f, Color(0xFF4FC3F7)),
                SubZone("fl_ledge", "Teras Tebing", 0.70f, 0.66f, "gargoyle", 0.5f, Color(0xFFB0BEC5)),
                SubZone("fl_top", "Puncak Air Terjun", 0.62f, 0.24f, "spider", 0.9f, Color(0xFF81D4FA)),
            ),
            bosses = listOf(
                BossSpec("Pemburu Kolam", "spider", 0.16f, 0.84f, 1, "u_spray_boots", "fl_pool"),
                BossSpec("Ratu Jaring Tebing", "spider", 0.86f, 0.82f, 1, "u_cliffweb_bow", "fl_ledge"),
                BossSpec("Gargoyle Penjaga Air", "gargoyle", 0.80f, 0.12f, 1, "u_gargoyle_helm", "fl_top"),
            ),
            landmark = Landmark.FALLS, hubFx = 0.46f, hubFy = 0.50f,
            pond = Offset(0.46f, 0.30f) to Offset(1500f, 820f),
            mood = "Tebing bertingkat, air terjun raksasa bergemuruh, pelangi di kabut percikan.",
            grade = Color(0x1A5FB0E0),
        ),
        FieldRegion(
            WorldArea.MOOR, "Padang Bulan", W, H, 55, 61, FieldEngine.Biome.MEADOW, FieldEngine.Biome.HIGHLAND, 0.3f,
            zones = listOf(
                SubZone("mo_mist", "Padang Kabut", 0.62f, 0.72f, "wisp", 0.1f, Color(0xFFB3E5FC)),
                SubZone("mo_ring", "Lingkaran Batu", 0.34f, 0.64f, "dark_elf", 0.5f, Color(0xFFB39DDB)),
                SubZone("mo_crest", "Bukit Purnama", 0.40f, 0.26f, "wisp", 0.9f, Color(0xFFE1F5FE)),
            ),
            bosses = listOf(
                BossSpec("Roh Kabut Perak", "wisp", 0.78f, 0.84f, 1, "u_moonstone_ring", "mo_mist"),
                BossSpec("Pemanah Bulan Sabit", "dark_elf", 0.18f, 0.80f, 1, "u_lunar_dagger", "mo_ring"),
                BossSpec("Penenun Kabut", "wisp", 0.24f, 0.14f, 1, "u_moor_robe", "mo_crest"),
                BossSpec("Selenaria, Roh Bulan", "wisp", 0.82f, 0.20f, 2, "u_selenaria_staff"),
            ),
            landmark = Landmark.MOOR, hubFx = 0.54f, hubFy = 0.48f,
            mood = "Padang perak berkabut di bawah bulan abadi, lingkaran batu kuno dan bunga malam bercahaya.",
            grade = Color(0x30425A9A),
        ),
        FieldRegion(
            WorldArea.FROST, "Puncak Beku", W, H, 57, 63, FieldEngine.Biome.SNOW, FieldEngine.Biome.HIGHLAND, 0.3f,
            zones = listOf(
                SubZone("fr_slope", "Lereng Salju", 0.36f, 0.74f, "gargoyle", 0.1f, Color(0xFFE3F2FD)),
                SubZone("fr_ice", "Gua Es", 0.72f, 0.56f, "golem", 0.5f, Color(0xFF80DEEA)),
                SubZone("fr_peak", "Menara Es Runtuh", 0.40f, 0.24f, "golem", 0.9f, Color(0xFFB3E5FC)),
            ),
            bosses = listOf(
                BossSpec("Gargoyle Es", "gargoyle", 0.16f, 0.84f, 1, "u_frost_mace", "fr_slope"),
                BossSpec("Golem Gletser", "golem", 0.88f, 0.70f, 1, "u_glacier_shield", "fr_ice"),
                BossSpec("Jantung Kristal", "golem", 0.20f, 0.12f, 1, "u_crystal_core", "fr_peak"),
            ),
            landmark = Landmark.FROST, hubFx = 0.52f, hubFy = 0.52f,
            mood = "Puncak salju berangin, pilar es berkilau dan reruntuhan menara penyihir es.",
            grade = Color(0x22B8E0FF),
        ),
        FieldRegion(
            WorldArea.HOLLOW, "Lembah Laba-laba", W, H, 59, 65, FieldEngine.Biome.FOREST, FieldEngine.Biome.MARSH, 0.3f,
            zones = listOf(
                SubZone("ho_web", "Lorong Jaring", 0.64f, 0.72f, "spider", 0.1f, Color(0xFFCFD8DC)),
                SubZone("ho_shroom", "Kebun Jamur", 0.30f, 0.62f, "nepenthes", 0.5f, Color(0xFF80CBC4)),
                SubZone("ho_nest", "Sarang Induk", 0.62f, 0.24f, "spider", 0.9f, Color(0xFFB0BEC5)),
            ),
            bosses = listOf(
                BossSpec("Laba-laba Sutra Hitam", "spider", 0.84f, 0.84f, 1, "u_silk_cloak", "ho_web"),
                BossSpec("Nepenthes Jamur Busuk", "nepenthes", 0.14f, 0.78f, 1, "u_venom_whip", "ho_shroom"),
                BossSpec("Ratu Sarang Laba-laba", "spider", 0.84f, 0.12f, 1, "u_broodmother_eye", "ho_nest"),
            ),
            landmark = Landmark.HOLLOW, hubFx = 0.46f, hubFy = 0.46f,
            mood = "Lembah remang penuh jaring raksasa, jamur bercahaya biru dan kepompong menggantung.",
            grade = Color(0x34203838),
        ),
        FieldRegion(
            WorldArea.ELFWOOD, "Hutan Peri Gelap", W, H, 61, 67, FieldEngine.Biome.FOREST, FieldEngine.Biome.SNOW, 0.15f,
            zones = listOf(
                SubZone("ew_edge", "Tepi Hutan Ungu", 0.40f, 0.74f, "dark_elf", 0.1f, Color(0xFFCE93D8)),
                SubZone("ew_post", "Pos Penjaga", 0.74f, 0.50f, "golem", 0.5f, Color(0xFFB39DDB)),
                SubZone("ew_keep", "Benteng Bayangan", 0.36f, 0.26f, "dark_elf", 0.9f, Color(0xFF9575CD)),
            ),
            bosses = listOf(
                BossSpec("Ksatria Bayangan", "dark_elf", 0.14f, 0.86f, 1, "u_darkelf_sword", "ew_edge"),
                BossSpec("Pemanah Senyap", "dark_elf", 0.90f, 0.62f, 1, "u_shadow_quiver", "ew_post"),
                BossSpec("Golem Penjaga Gerbang", "golem", 0.16f, 0.14f, 1, "u_elfwood_boots", "ew_keep"),
                BossSpec("Komandan Kalvorn", "dark_elf", 0.80f, 0.18f, 2, "u_kalvorn_plate"),
            ),
            landmark = Landmark.ELFWOOD, hubFx = 0.52f, hubFy = 0.54f,
            mood = "Hutan ungu abadi, lentera peri gelap dan benteng bayangan di balik kabut.",
            grade = Color(0x2E6A3A9A),
        ),
        FieldRegion(
            WorldArea.LABYRINTH3, "Labirin Akar", 10000f, 8000f, 66, 72, FieldEngine.Biome.FOREST, null, 0f,
            zones = listOf(
                SubZone("r_outer", "Lorong Luar", 0.50f, 0.75f, "golem", 0.2f, Color(0xFFA5D6A7)),
                SubZone("r_mid", "Lorong Tengah", 0.45f, 0.55f, "dark_elf", 0.55f, Color(0xFF66BB6A)),
                SubZone("r_guard", "Ruang Penjaga", 0.50f, 0.38f, "golem", 0.9f, Color(0xFF2E7D32)),
            ),
            bosses = listOf(
                BossSpec("Penjaga Akar", "golem", 0.30f, 0.75f, 1, "u_root_helm", "r_outer"),
                BossSpec("Druid Peri Gelap", "dark_elf", 0.65f, 0.55f, 1, "u_druid_tome", "r_mid"),
                BossSpec("Golem Lumut Purba", "golem", 0.29f, 0.375f, 1, "u_moss_mail", "r_guard"),
                BossSpec("Nerius, Raja Treant", "nerius", 0.50f, 0.23125f, 2, "u_nerius_staff"),
            ),
            landmark = Landmark.LABYRINTH, hubFx = 0.9f, hubFy = 0.74375f,
            gateOverride = mapOf(WorldArea.ELFWOOD to Offset(9580f, 5950f)),
            mood = "Labirin batu berlumut dililit akar raksasa. Nerius menunggu di ruang utara.",
            grade = Color(0x262E6A2A),
        ),
    )

    /** Arena Colosseum: elips seluas arena Colosseum Roma (±83 × 48 m). */
    /** Titik pencarian quest CARI: id → (area, posisi relatif 0..1). */
    val findSpots: Map<String, Pair<WorldArea, Offset>> = mapOf(
        "find_plains" to (WorldArea.PLAINS to Offset(0.28f, 0.32f)),
        "find_lake" to (WorldArea.LAKE to Offset(0.62f, 0.7f)),
        "find_woods" to (WorldArea.WOODS to Offset(0.7f, 0.3f)),
        "find_mines" to (WorldArea.MINES to Offset(0.25f, 0.7f)),
        "find_ruins" to (WorldArea.RUINS to Offset(0.7f, 0.66f)),
        "find_hive" to (WorldArea.HIVE to Offset(0.66f, 0.28f)),
        "find_lair" to (WorldArea.LAIR to Offset(0.3f, 0.3f)),
    )

    val arena = FieldRegion(
        WorldArea.ARENA, "Colosseum", 9000f, 6600f, 1, 99, FieldEngine.Biome.SHORE, null, 0f,
        zones = listOf(SubZone("arena", "Arena Colosseum", 0.5f, 0.5f, "boar", 0f, Color(0xFFFFCC80))),
        bosses = emptyList(),
        landmark = Landmark.ARENA,
        mood = "Pasir arena dikelilingi tribun penonton.",
    )
    /** PvP Arena: peta MOBA 3 jalur (lihat [MobaMap]). */
    val moba = FieldRegion(
        WorldArea.ARENA, "Lembah Tiga Jalur", MobaMap.S, MobaMap.S, 1, 99, FieldEngine.Biome.MEADOW, null, 0f,
        zones = listOf(SubZone("moba", "Lembah Tiga Jalur", 0.5f, 0.5f, "wolf", 0f, Color(0xFF80DEEA))),
        bosses = emptyList(),
        landmark = Landmark.MOBA,
        hubFx = 0.06f, hubFy = 0.94f,
        mood = "Tiga jalur, sungai diagonal, hutan bertebing. Hancurkan Inti Merah!",
    )

    /** Pusat & jari-jari lantai arena. */
    val arenaCenter = Offset(4500f, 3300f)
    val arenaRadius = Offset(3200f, 1850f)

    /**
     * Medan arena: bukit/batu besar & batu kecil (padat, jadi tempat berlindung).
     * Jejak tabrakan elips: lebar r, tinggi r × [ArenaRock.FLAT].
     */
    class ArenaRock(val x: Float, val y: Float, val r: Float, val hill: Boolean, val seed: Int) {
        companion object { const val FLAT = 0.55f }
    }

    val arenaRocks: List<ArenaRock> by lazy {
        val c = arenaCenter
        val rr = arenaRadius
        val rnd = kotlin.random.Random(2026)
        val out = ArrayList<ArenaRock>()
        // Titik muncul pemain & lawan dijaga kosong
        val keep = listOf(Offset(c.x - 1400f, c.y), Offset(c.x + 1300f, c.y - 360f), Offset(c.x + 1300f, c.y), Offset(c.x + 1300f, c.y + 360f), c)
        fun tryAdd(r: Float, hill: Boolean) {
            repeat(40) {
                val a = rnd.nextFloat() * 6.2832f
                val d = 0.25f + rnd.nextFloat() * 0.62f
                val x = c.x + kotlin.math.cos(a) * rr.x * d
                val y = c.y + kotlin.math.sin(a) * rr.y * d
                val ex = (x - c.x) / (rr.x - r - 120f)
                val ey = (y - c.y) / (rr.y - r * ArenaRock.FLAT - 120f)
                if (ex * ex + ey * ey > 1f) return@repeat
                if (keep.any { hypot(it.x - x, it.y - y) < r + 420f }) return@repeat
                if (out.any { hypot(it.x - x, (it.y - y) / ArenaRock.FLAT) < it.r + r + 260f }) return@repeat
                out += ArenaRock(x, y, r, hill, rnd.nextInt(1000))
                return
            }
        }
        repeat(4) { tryAdd(300f + rnd.nextFloat() * 120f, hill = true) }
        repeat(5) { tryAdd(150f + rnd.nextFloat() * 70f, hill = false) }
        repeat(14) { tryAdd(55f + rnd.nextFloat() * 40f, hill = false) }
        out
    }

    /** Altar save point di tiap kota (unit kota, lihat SaoTownScreen). */
    fun townAltar(city: WorldArea): Offset = when (city) {
        WorldArea.PORT -> Offset(700f, 1500f)
        WorldArea.URBUS -> Offset(980f, 1480f)
        WorldArea.ARCHOS -> Offset(3150f, 3650f)
        WorldArea.SYLVARIA -> Offset(900f, 1480f)
        WorldArea.FORTRESS -> Offset(1010f, 1480f)
        else -> Offset(990f, 1490f)
    }

    fun of(area: WorldArea): FieldRegion? = if (area == WorldArea.ARENA) arena else all.firstOrNull { it.area == area }
    fun isField(area: WorldArea) = all.any { it.area == area }

    /** Area field yang terhubung langsung dengan [city]. */
    fun cityNeighbors(city: WorldArea): List<WorldArea> =
        WORLD_LINKS.mapNotNull { (a, b) -> when (city) { a -> b; b -> a; else -> null } }.filter { isField(it) }

    /**
     * Rute jalan kaki (BFS) dari area [from] ke [to] lewat gerbang open world.
     * Simpul di tengah rute harus area field (tidak menembus kota). Termasuk kedua ujung.
     */
    fun route(from: WorldArea, to: WorldArea): List<WorldArea> {
        if (from == to) return listOf(from)
        val prev = HashMap<WorldArea, WorldArea>()
        val queue = ArrayDeque(listOf(from))
        val seen = hashSetOf(from)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == to) break
            if (cur != from && !isField(cur)) continue
            WORLD_LINKS.forEach { (a, b) ->
                val next = when (cur) { a -> b; b -> a; else -> null } ?: return@forEach
                if (next in seen || next == WorldArea.ARENA) return@forEach
                if (next != to && !isField(next)) return@forEach
                seen += next
                prev[next] = cur
                queue.addLast(next)
            }
        }
        if (to !in prev) return listOf(from)
        val path = ArrayList<WorldArea>()
        var c: WorldArea? = to
        while (c != null) { path.add(0, c); c = prev[c] }
        return path
    }

    /** Semua boss (mini & utama) Floor 1 & 2 untuk pilihan Colosseum. */
    fun allBosses(): List<Pair<FieldRegion, BossSpec>> = all.flatMap { r -> r.bosses.map { r to it } }
}
