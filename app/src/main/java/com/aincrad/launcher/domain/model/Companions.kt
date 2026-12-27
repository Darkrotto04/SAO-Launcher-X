package com.aincrad.launcher.domain.model

/** Peran anggota party NPC. */
enum class CompanionRole(val label: String, val desc: String) {
    TANK("Penjaga", "Memprovokasi monster di sekitar dan menahan serangan."),
    HEALER("Penyembuh", "Memulihkan HP-mu dan anggota party yang terluka."),
    RANGER("Pemanah", "Menembak dari jauh, damage tunggal tinggi."),
    CASTER("Penyihir", "Sihir area, kuat melawan kerumunan."),
    FIGHTER("Petarung", "Petarung jarak dekat dengan serangan cepat."),
}

/** Petualang bayaran yang bisa direkrut di Kedai Petualang Kota Urbus (Floor 2). */
data class CompanionDef(
    val id: String,
    val name: String,
    val role: CompanionRole,
    val look: AvatarLook,
    val title: String,
)

object Companions {
    /** Maksimal anggota party NPC (party total = kamu + 3). */
    const val MAX = 3
    /** Level minimal untuk merekrut (Floor 2). */
    const val MIN_LEVEL = 30

    val all: List<CompanionDef> = listOf(
        CompanionDef("brann", "Brann", CompanionRole.TANK,
            AvatarLook(Race.DWARF, CharClass.KNIGHT, Gender.MALE, hairColor = 1, outfitColor = 1, skinTone = 1, hairStyle = HairStyle.SHORT), "Perisai Tua dari Ironcrest"),
        CompanionDef("hilde", "Hilde", CompanionRole.TANK,
            AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.FEMALE, hairColor = 5, outfitColor = 0, skinTone = 0, hairStyle = HairStyle.PONYTAIL), "Ksatria Pengembara"),
        CompanionDef("selene", "Selene", CompanionRole.HEALER,
            AvatarLook(Race.ANGEL, CharClass.CLERIC, Gender.FEMALE, hairColor = 0, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), "Pendeta Menara Kristal"),
        CompanionDef("tovin", "Tovin", CompanionRole.HEALER,
            AvatarLook(Race.ELF, CharClass.CLERIC, Gender.MALE, hairColor = 6, outfitColor = 4, skinTone = 0, hairStyle = HairStyle.MEDIUM), "Tabib Hutan Sylvaria"),
        CompanionDef("ryuu", "Ryuu", CompanionRole.RANGER,
            AvatarLook(Race.BEASTKIN, CharClass.ARCHER, Gender.MALE, hairColor = 2, outfitColor = 3, skinTone = 2, hairStyle = HairStyle.SPIKY), "Pemburu Padang Banteng"),
        CompanionDef("mira", "Mira", CompanionRole.RANGER,
            AvatarLook(Race.ELF, CharClass.ARCHER, Gender.FEMALE, hairColor = 3, outfitColor = 2, skinTone = 0, hairStyle = HairStyle.TWIN_TAILS), "Pemanah Angin Ngarai"),
        CompanionDef("asha", "Asha", CompanionRole.CASTER,
            AvatarLook(Race.HUMAN, CharClass.MAGE, Gender.FEMALE, hairColor = 7, outfitColor = 5, skinTone = 1, hairStyle = HairStyle.SHOULDER), "Penyihir Api Urbus"),
        CompanionDef("kael", "Kael", CompanionRole.FIGHTER,
            AvatarLook(Race.HUMAN, CharClass.SWORDSMAN, Gender.MALE, hairColor = 0, outfitColor = 6, skinTone = 0, hairStyle = HairStyle.SPIKY), "Pendekar Pedang Bayaran"),
    )

    fun get(id: String): CompanionDef? = all.firstOrNull { it.id == id }

    /** Biaya sewa sekali bayar, naik mengikuti level pemain. */
    fun fee(level: Int): Long = 3_000L + level * 150L
}
