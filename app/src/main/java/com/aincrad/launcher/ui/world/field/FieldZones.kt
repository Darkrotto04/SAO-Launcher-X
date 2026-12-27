package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color

/**
 * Sub-zona di dalam satu area open world (lihat [FieldRegions]): dihuni satu jenis monster
 * dan dijaga satu mini boss. Zona ditentukan oleh pusat terdekat.
 */
data class FieldZone(
    val id: String,
    val name: String,
    val center: Offset,
    val monsterId: String,
    val levels: String,
    val miniBossName: String,
    /** Posisi sarang mini boss (dunia). */
    val bossAt: Offset,
    val color: Color,
)

/** Tingkat kesulitan dungeon (dipilih di portal masuk). Warna portal mengikuti kesulitan. */
enum class DungeonDifficulty(val label: String, val color: Color, val hp: Float, val atk: Float, val reward: Float, val note: String) {
    EASY("Easy", Color(0xFF66BB6A), 0.7f, 0.75f, 0.7f, "Monster lebih lemah, hadiah ×0.7"),
    NORMAL("Normal", Color(0xFF42A5F5), 1f, 1f, 1f, "Standar"),
    HARD("Hard", Color(0xFFFF7043), 1.8f, 1.35f, 1.8f, "HP ×1.8, serangan ×1.35, hadiah ×1.8"),
    EXTREME("Extreme", Color(0xFFD500F9), 3.5f, 1.9f, 3.2f, "HP ×3.5, serangan ×1.9, hadiah ×3.2"),
}

/**
 * Dungeon labirin (Labirin Kobold di Floor 1, Labirin Taurus di Floor 2): labirin acak tetap (seed per lantai)
 * 10×10 sel, ruang boss 2 baris teratas, pintu masuk di dinding timur (baris 8) dijaga portal kesulitan.
 */
object Dungeon {
    val bounds = Rect(2000f, 1200f, 8000f, 6800f)
    internal const val T = 110f
    const val COLS = 10
    const val ROWS = 10
    const val CW = 600f
    const val CH = 560f
    internal const val ENTRY_ROW = 8

    fun cellCenter(c: Int, r: Int) = Offset(bounds.left + (c + 0.5f) * CW, bounds.top + (r + 0.5f) * CH)

    private val mazes = HashMap<Int, Maze>()
    private var maze: Maze = mazeOf(1)
    /** Lantai labirin yang sedang dimuat (menentukan bentuk labirin & warna batu). */
    var floor: Int = 1
        private set

    private fun mazeOf(f: Int) = mazes.getOrPut(f) { Maze(if (f == 1) 1406 else 1406 + f * 7717, if (f == 1) 77 else 77 + f * 31, extraLoops = if (f == 1) 14 else 9) }

    /** Ganti labirin aktif sesuai lantai area yang dimuat. */
    fun use(f: Int) { floor = f; maze = mazeOf(f) }

    /** Dinding (dunia), hasil generator labirin; segmen segaris digabung. */
    val walls: List<Rect> get() = maze.walls
    /** Sel buntu (untuk dekorasi & penjaga). */
    val deadEnds: List<Offset> get() = maze.deadEnds
    /** Persimpangan dinding (pilar). */
    val pillars: List<Offset> get() = maze.pillars
    /** Kelompok penjaga: (posisi, jumlah). */
    val guards: List<Pair<Offset, Int>> get() = maze.guards

    val entrance = Offset(8000f, bounds.top + (ENTRY_ROW + 0.5f) * CH)
    /** Portal kesulitan di luar pintu masuk. */
    val portal = Offset(8000f + 260f, bounds.top + (ENTRY_ROW + 0.5f) * CH)
    /** Penghalang pintu (tertutup sampai kesulitan dipilih di portal). */
    val barrier = Rect(8000f - T - 20f, bounds.top + ENTRY_ROW * CH + 40f, 8000f + 40f, bounds.top + (ENTRY_ROW + 1) * CH - 40f)
    val bossRoom = Rect(2000f + T, 1200f + T, 8000f - T, 1200f + 2 * CH - T / 2f)
    val bossAt = Offset(5000f, 1200f + CH)

    fun inside(x: Float, y: Float) = bounds.contains(Offset(x, y))
    fun blocked(x: Float, y: Float, pad: Float = 18f) = walls.any { x > it.left - pad && x < it.right + pad && y > it.top - pad && y < it.bottom + pad }
}

/** Satu labirin hasil generator (recursive backtracker + jalan pintas). */
internal class Maze(seed: Int, guardSeed: Int, extraLoops: Int) {
    private val COLS = Dungeon.COLS
    private val ROWS = Dungeon.ROWS
    private val CW = Dungeon.CW
    private val CH = Dungeon.CH
    private val T = Dungeon.T
    private val ENTRY_ROW = Dungeon.ENTRY_ROW
    private val bounds = Dungeon.bounds
    private fun cellCenter(c: Int, r: Int) = Dungeon.cellCenter(c, r)

    val walls: List<Rect>
    val deadEnds: List<Offset>
    val pillars: List<Offset>
    val guards: List<Pair<Offset, Int>>

    init {
        val rnd = kotlin.random.Random(seed)
        // wallE[c][r]: dinding di timur sel (c,r); wallS[c][r]: dinding di selatan sel (c,r)
        val wallE = Array(COLS) { BooleanArray(ROWS) { true } }
        val wallS = Array(COLS) { BooleanArray(ROWS) { true } }
        // Ruang boss (baris 0-1) terbuka penuh
        for (c in 0 until COLS) for (r in 0..1) { if (c < COLS - 1) wallE[c][r] = false; if (r == 0) wallS[c][r] = false }
        // Labirin baris 2..9: recursive backtracker
        val seen = Array(COLS) { BooleanArray(ROWS) }
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(COLS - 1 to ENTRY_ROW); seen[COLS - 1][ENTRY_ROW] = true
        while (stack.isNotEmpty()) {
            val (c, r) = stack.last()
            val nb = listOf(c + 1 to r, c - 1 to r, c to r + 1, c to r - 1).filter { (x, y) -> x in 0 until COLS && y in 2 until ROWS && !seen[x][y] }
            if (nb.isEmpty()) { stack.removeLast(); continue }
            val (x, y) = nb[rnd.nextInt(nb.size)]
            when {
                x == c + 1 -> wallE[c][r] = false
                x == c - 1 -> wallE[x][r] = false
                y == r + 1 -> wallS[c][r] = false
                else -> wallS[c][y] = false
            }
            seen[x][y] = true
            stack.addLast(x to y)
        }
        // Tambah jalan pintas (lingkaran) agar tidak terlalu linear
        repeat(extraLoops) {
            val c = rnd.nextInt(COLS - 1); val r = 2 + rnd.nextInt(ROWS - 2)
            if (rnd.nextBoolean()) wallE[c][r] = false else if (r < ROWS - 1) wallS[c][r] = false
        }
        // Gerbang ruang boss: hanya 2 sel tengah terbuka ke labirin
        for (c in 0 until COLS) wallS[c][1] = c !in 4..5

        val x0 = bounds.left; val y0 = bounds.top
        val raw = ArrayList<Rect>()
        // Luar
        raw += Rect(x0, y0, bounds.right, y0 + T)
        raw += Rect(x0, bounds.bottom - T, bounds.right, bounds.bottom)
        raw += Rect(x0, y0, x0 + T, bounds.bottom)
        raw += Rect(bounds.right - T, y0, bounds.right, y0 + ENTRY_ROW * CH + 40f)
        raw += Rect(bounds.right - T, y0 + (ENTRY_ROW + 1) * CH - 40f, bounds.right, bounds.bottom)
        // Dinding selatan (horizontal), gabung per baris
        for (r in 0 until ROWS - 1) {
            var c = 0
            while (c < COLS) {
                if (!wallS[c][r]) { c++; continue }
                val start = c
                while (c < COLS && wallS[c][r]) c++
                val y = y0 + (r + 1) * CH
                raw += Rect(x0 + start * CW - T / 2f, y - T / 2f, x0 + c * CW + T / 2f, y + T / 2f)
            }
        }
        // Dinding timur (vertikal), gabung per kolom
        for (c in 0 until COLS - 1) {
            var r = 0
            while (r < ROWS) {
                if (!wallE[c][r]) { r++; continue }
                val start = r
                while (r < ROWS && wallE[c][r]) r++
                val x = x0 + (c + 1) * CW
                raw += Rect(x - T / 2f, y0 + start * CH - T / 2f, x + T / 2f, y0 + r * CH + T / 2f)
            }
        }
        walls = raw
        deadEnds = buildList {
            for (c in 0 until COLS) for (r in 2 until ROWS) {
                var n = 0
                if (c == COLS - 1 || wallE[c][r]) n++
                if (c == 0 || wallE[c - 1][r]) n++
                if (r == ROWS - 1 || wallS[c][r]) n++
                if (wallS[c][r - 1]) n++
                if (n >= 3 && !(c == COLS - 1 && r == ENTRY_ROW)) add(cellCenter(c, r))
            }
        }
        pillars = buildList {
            for (c in 1 until COLS) for (r in 2 until ROWS) {
                val ok = wallE[c - 1][r - 1] || wallE[c - 1][r] || wallS[c - 1][r - 1] || wallS[c][r - 1]
                if (ok) add(Offset(x0 + c * CW, y0 + r * CH))
            }
        }
        // Penjaga: di sel buntu & sel acak (bukan sel masuk)
        val rg = kotlin.random.Random(guardSeed)
        val picks = (deadEnds.shuffled(rg).take(7) + List(6) { cellCenter(rg.nextInt(COLS - 1), 2 + rg.nextInt(ROWS - 3)) })
        guards = picks.mapIndexed { i, p -> p to (3 + i % 2) }
    }
}
