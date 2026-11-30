package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color

/**
 * Zona field: tiap zona dihuni satu jenis monster (berkelompok) dan dijaga satu mini boss.
 * Zona ditentukan oleh pusat terdekat (Voronoi), sehingga seluruh dunia terbagi habis.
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

object FieldZones {
    val all = listOf(
        FieldZone("verdant", "Padang Verdant", Offset(15000f, 25000f), "boar", "LV 1-6", "Raja Babi Hutan", Offset(13200f, 23200f), Color(0xFF9CCC65)),
        FieldZone("marsh", "Rawa Biru", Offset(22000f, 24500f), "slime", "LV 4-10", "Slime Raksasa", Offset(23400f, 26200f), Color(0xFF4FC3F7)),
        FieldZone("ruins", "Reruntuhan Kuno", Offset(5500f, 24500f), "treant", "LV 10-18", "Treant Purba", Offset(5200f, 26200f), Color(0xFFB39DDB)),
        FieldZone("hills", "Bukit Tembaga", Offset(27500f, 27500f), "kobold", "LV 6-12", "Mandor Kobold", Offset(27800f, 26000f), Color(0xFFFFB74D)),
        FieldZone("woods", "Hutan Bisikan", Offset(9500f, 16500f), "wolf", "LV 12-22", "Alpha Serigala", Offset(8200f, 15200f), Color(0xFF66BB6A)),
        FieldZone("lake", "Danau Cermin", Offset(24000f, 17500f), "hornet", "LV 10-20", "Ratu Tawon", Offset(26800f, 15600f), Color(0xFF26C6DA)),
        FieldZone("lair", "Dataran Kobold", Offset(14000f, 9000f), "kobold", "LV 20-30", "Kapten Kobold", Offset(14600f, 8200f), Color(0xFFFF8A65)),
        FieldZone("frost", "Tebing Salju", Offset(25000f, 5000f), "wolf", "LV 28-38", "Serigala Es", Offset(26000f, 3800f), Color(0xFFE1F5FE)),
        FieldZone("dungeon", "Labirin Kobold", Offset(5000f, 4000f), "kobold", "DUNGEON · LV 30+", "Penjaga Labirin", Offset(4400f, 3000f), Color(0xFFEF5350)),
    )

    fun at(x: Float, y: Float): FieldZone =
        if (Dungeon.inside(x, y)) all.last() else all.dropLast(1).minBy { (it.center.x - x) * (it.center.x - x) + (it.center.y - y) * (it.center.y - y) }
}

/** Dungeon utama (Labirin Kobold) di barat laut: berdinding, berlorong, ruang boss di utara. */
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
