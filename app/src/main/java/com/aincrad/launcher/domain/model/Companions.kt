package com.aincrad.launcher.domain.model

/** Peran anggota party NPC. */
enum class CompanionRole(val label: String, val desc: String) {
    TANK("Penjaga", "Memprovokasi monster di sekitar dan menahan serangan."),
    HEALER("Penyembuh", "Memulihkan HP-mu dan anggota party yang terluka."),
    RANGER("Pemanah", "Menembak dari jauh, damage tunggal tinggi."),
    CASTER("Penyihir", "Sihir area, kuat melawan kerumunan."),
    FIGHTER("Petarung", "Petarung jarak dekat dengan serangan cepat."),
}

/** Petualang bayaran yang bisa direkrut di Kedai Petualang Kota Kiskenda (Floor 2). */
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
            AvatarLook(Race.DWARF, CharClass.KNIGHT, Gender.MALE, hairColor = 1, outfitColor = 1, skinTone = 1, hairStyle = HairStyle.SHORT), "Perisai Tua dari Awangga"),
        CompanionDef("hilde", "Hilde", CompanionRole.TANK,
            AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.FEMALE, hairColor = 5, outfitColor = 0, skinTone = 0, hairStyle = HairStyle.PONYTAIL), "Ksatria Pengembara"),
        CompanionDef("selene", "Selene", CompanionRole.HEALER,
            AvatarLook(Race.ANGEL, CharClass.CLERIC, Gender.FEMALE, hairColor = 0, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), "Pendeta Menara Kristal"),
        CompanionDef("tovin", "Tovin", CompanionRole.HEALER,
            AvatarLook(Race.ELF, CharClass.CLERIC, Gender.MALE, hairColor = 6, outfitColor = 4, skinTone = 0, hairStyle = HairStyle.MEDIUM), "Tabib Hutan Pringgandani"),
        CompanionDef("ryuu", "Ryuu", CompanionRole.RANGER,
            AvatarLook(Race.BEASTKIN, CharClass.ARCHER, Gender.MALE, hairColor = 2, outfitColor = 3, skinTone = 2, hairStyle = HairStyle.SPIKY), "Pemburu Padang Banteng"),
        CompanionDef("mira", "Mira", CompanionRole.RANGER,
            AvatarLook(Race.ELF, CharClass.ARCHER, Gender.FEMALE, hairColor = 3, outfitColor = 2, skinTone = 0, hairStyle = HairStyle.TWIN_TAILS), "Pemanah Angin Ngarai"),
        CompanionDef("asha", "Asha", CompanionRole.CASTER,
            AvatarLook(Race.HUMAN, CharClass.MAGE, Gender.FEMALE, hairColor = 7, outfitColor = 5, skinTone = 1, hairStyle = HairStyle.SHOULDER), "Penyihir Api Kiskenda"),
        CompanionDef("kael", "Kael", CompanionRole.FIGHTER,
            AvatarLook(Race.HUMAN, CharClass.SWORDSMAN, Gender.MALE, hairColor = 0, outfitColor = 6, skinTone = 0, hairStyle = HairStyle.SPIKY), "Pendekar Pedang Bayaran"),
    )

    fun get(id: String): CompanionDef? = all.firstOrNull { it.id == id }

    /** Tarif sewa 1 jam, naik mengikuti level pemain. */
    fun fee(level: Int): Long = 3_000L + level * 150L

    /** Biaya sewa untuk [hours] jam (24 jam = tarif 12 jam). */
    fun rentFee(level: Int, hours: Int): Long = fee(level) * (if (hours >= 24) 12 else hours)

    /** Harga kontrak seumur hidup (pengawal tetap, tidak pernah habis). */
    fun buyPrice(level: Int): Long = fee(level) * 40

    /** Perlengkapan anggota party: 0 senjata, 1 zirah, 2 jimat. */
    val GEAR_SLOTS = listOf("Senjata", "Zirah", "Jimat")
    const val MAX_GEAR = 10

    /** Biaya menaikkan perlengkapan dari tingkat [lv] ke lv+1. */
    fun gearCost(lv: Int): Long = 2_000L * (lv + 1) * (lv + 1)

    /** Bonus dari perlengkapan: ATK, HP, DEF (pecahan, 0.08 = +8%). */
    fun gearBonus(g: List<Int>): Triple<Float, Float, Float> {
        val w = g.getOrElse(0) { 0 }; val a = g.getOrElse(1) { 0 }; val c = g.getOrElse(2) { 0 }
        return Triple(w * 0.08f + c * 0.05f, a * 0.08f + c * 0.05f, a * 0.06f)
    }
}
