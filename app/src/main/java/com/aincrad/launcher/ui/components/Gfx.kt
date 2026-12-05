package com.aincrad.launcher.ui.components

/**
 * Pengaturan grafik global (System → Grafik & Performa), dibaca langsung oleh renderer canvas.
 * quality: 0 = Hemat, 1 = Seimbang, 2 = Tinggi.
 */
object Gfx {
    @Volatile var quality: Int = 1
    @Volatile var fps: Int = 60

    /** true selama menggambar karakter pemain sendiri (detail penuh di mode Seimbang). */
    var hero: Boolean = false

    /** true selama menggambar avatar di layar UI (Change Look, potret, status): selalu detail penuh. */
    var ui: Boolean = false

    /** Dipakai renderParts: isian warna rata tanpa gradien & rim light (mode Hemat). */
    var flat: Boolean = false

    /** Detail avatar: 2 = penuh, 1 = rambut disederhanakan, 0 = disederhanakan + warna rata. */
    fun avatarLod(): Int = when {
        ui -> 2
        quality >= 2 -> 2
        quality == 1 -> if (hero) 2 else 1
        else -> 0
    }
}

inline fun <T> asHero(block: () -> T): T {
    Gfx.hero = true
    try { return block() } finally { Gfx.hero = false }
}
