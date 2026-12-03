package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.aincrad.launcher.ui.world.WORLD_LINKS
import com.aincrad.launcher.ui.world.WorldArea
import kotlin.math.abs
import kotlin.math.hypot

/** Landmark khas tiap area open world (digambar renderer). */
enum class Landmark { VERDANT, LAKE, MINES, RUINS, WOODS, HIVE, LAIR, LABYRINTH, ARENA }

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
) {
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
            mood = "Dataran tinggi kobold: kemah, api unggun dan tebing salju di utara.",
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
                if (next in seen || next == WorldArea.FLOOR2 || next == WorldArea.ARENA) return@forEach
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

    /** Semua boss (mini & utama) di Floor 1 untuk pilihan Colosseum. */
    fun allBosses(): List<Pair<FieldRegion, BossSpec>> = all.flatMap { r -> r.bosses.map { r to it } }
}
