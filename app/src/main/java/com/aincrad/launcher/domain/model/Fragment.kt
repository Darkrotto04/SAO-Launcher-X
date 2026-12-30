package com.aincrad.launcher.domain.model

/**
 * Tujuh Fragment Aincrad, satu per lantai. Fragment adalah catatan prestasi karakter, bukan barang:
 * tidak ada di tas, tidak bisa dijual, dibuang, atau dipindah ke karakter/pemain lain. Didapat saat seluruh
 * quest utama lantai itu (yang berakhir dengan boss lantai) selesai. Ketujuhnya membuka misi final Floor 7.
 */
enum class Fragment(val floor: Int, val label: String, val boss: String, /** Jumlah quest utama yang harus selesai; 0 = lantainya belum dibuka. */ val quests: Int, val color: Long) {
    COURAGE(1, "Keberanian", "Kobold Overlord", 8, 0xFFFF6B4A),
    MIGHT(2, "Kekuatan", "Asterion, Raja Taurus", 14, 0xFFFFB02E),
    LIFE(3, "Kehidupan", "Nerius, Raja Treant", 20, 0xFF66D84A),
    TIDE(4, "Arus", "Thalassa, Ratu Pasang", 26, 0xFF35C8F0),
    MEMORY(5, "Ingatan", "Malvegar, Raja Abu", 32, 0xFFB7A79C),
    TIME(6, "Waktu", "Batara Kala, Penelan Waktu", 38, 0xFF9A7BFF),
    LIGHT(7, "Cahaya", "Penjaga Gerbang Dihyang", 0, 0xFFFFF0A8);

    fun ownedBy(c: CharacterState): Boolean = quests > 0 && c.questIndex >= quests

    companion object {
        fun owned(c: CharacterState): List<Fragment> = entries.filter { it.ownedBy(c) }
        fun complete(c: CharacterState): Boolean = entries.all { it.ownedBy(c) }
    }
}
