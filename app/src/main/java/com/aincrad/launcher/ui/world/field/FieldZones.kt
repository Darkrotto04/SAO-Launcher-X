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

/** Dungeon Labirin Kobold (area DUNGEON): berdinding, berlorong, ruang boss di utara. */
object Dungeon {
    val bounds = Rect(2000f, 1200f, 8000f, 6800f)
    private const val T = 120f
    /** Dinding (dunia). Pintu masuk di dinding timur y 5400..6500. */
    val walls = listOf(
        Rect(2000f, 1200f, 8000f, 1200f + T), // utara
        Rect(2000f, 6800f - T, 8000f, 6800f), // selatan
        Rect(2000f, 1200f, 2000f + T, 6800f), // barat
        Rect(8000f - T, 1200f, 8000f, 5400f), // timur atas
        Rect(8000f - T, 6500f, 8000f, 6800f), // timur bawah
        Rect(3200f, 5200f, 8000f - T, 5200f + T), // lorong 1 (celah barat)
        Rect(2000f + T, 3600f, 6800f, 3600f + T), // lorong 2 (celah timur)
        Rect(2000f + T, 2400f, 4400f, 2400f + T), // gerbang ruang boss (celah tengah)
        Rect(5600f, 2400f, 8000f - T, 2400f + T),
    )
    val entrance = Offset(8000f, 5950f)
    val bossRoom = Rect(2120f, 1320f, 7880f, 2400f)
    val bossAt = Offset(5000f, 1850f)

    fun inside(x: Float, y: Float) = bounds.contains(Offset(x, y))
    fun blocked(x: Float, y: Float, pad: Float = 18f) = walls.any { x > it.left - pad && x < it.right + pad && y > it.top - pad && y < it.bottom + pad }

    /** Kelompok penjaga: (posisi, jumlah). */
    val guards = listOf(
        Offset(5600f, 6000f) to 4, Offset(3400f, 6100f) to 3,
        Offset(2800f, 4400f) to 3, Offset(5000f, 4500f) to 4, Offset(7000f, 4300f) to 3,
        Offset(3200f, 3000f) to 3, Offset(6800f, 3000f) to 4,
    )
}
