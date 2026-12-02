package com.aincrad.launcher.domain.model

/** Peran di party (dipakai UI dan, nanti, party online). */
enum class PartyRole(val label: String, val color: Long) {
    TANK("Tank", 0xFF90CAF9),
    SUPPORT("Support", 0xFF69F0AE),
    DPS("DPS", 0xFFFF8A65),
    SUMMONER("Summoner", 0xFFB388FF),
}

/**
 * Cabang job: dipilih saat naik ke rank 2 (Guru Kelas). Tiap kelas punya 2 cabang dengan
 * nama rank, peran party, pasif, dan skill cabang (tombol kedua di field) yang menguat di rank 3 & 4.
 *
 * [names] = nama rank 2, 3, 4.
 */
enum class ClassBranch(
    val cls: CharClass,
    val names: List<String>,
    val role: PartyRole,
    val summary: String,
    val passive: String,
    val skillName: String,
    val skillShort: String,
    val skillDescription: String,
    val skillCooldown: Float,
    val skillMp: Int,
    val color: Long,
) {
    // ---------------- Swordsman ----------------
    BLADEMASTER(
        CharClass.SWORDSMAN, listOf("Blademaster", "Sword Saint", "Dual Blade Legend"), PartyRole.DPS,
        "Ahli kombo cepat: serangan beruntun tanpa jeda.",
        "Kecepatan serang +25%. Tiap pukulan ke-4 menebas dua kali.",
        "Tempest Flurry", "FLURRY", "8 tebasan beruntun ke target (0.6x tiap tebasan) + kecepatan +20% 5 dtk.", 9f, 18, 0xFF4FC3F7,
    ),
    BERSERKER(
        CharClass.SWORDSMAN, listOf("Berserker", "Warlord", "Bloodlord"), PartyRole.DPS,
        "Petarung nekat: makin terluka makin kuat.",
        "ATK naik sampai +25% saat HP rendah. Menyerap 5% damage sebagai HP.",
        "Blood Rage", "RAGE", "Raungan: ATK +35% & serap HP 12% selama 8 dtk, musuh sekitar terkena 1.5x.", 16f, 15, 0xFFE53935,
    ),

    // ---------------- Knight ----------------
    PALADIN(
        CharClass.KNIGHT, listOf("Paladin", "Crusader", "Divine Paladin"), PartyRole.SUPPORT,
        "Ksatria suci: bertahan sambil menyembuhkan diri, pet, summon & party.",
        "Tiap 5 pukulan memulihkan 4% HP. Penyembuhan +20%.",
        "Holy Aegis", "AEGIS", "Pulihkan 25% HP (juga pet & sekutu), perisai cahaya: damage diterima -40% 6 dtk.", 18f, 20, 0xFFFFF59D,
    ),
    GUARDIAN(
        CharClass.KNIGHT, listOf("Guardian", "Bulwark", "Aegis Lord"), PartyRole.TANK,
        "Tembok hidup: menarik semua musuh dan menahan serangan.",
        "DEF +20%. Peluang 15% memblokir serangan (0 damage).",
        "Provoke", "TAUNT", "Semua musuh dalam 450 mengincarmu (taunt), DEF +50% 6 dtk, musuh terdekat pingsan 1 dtk.", 12f, 12, 0xFF90CAF9,
    ),

    // ---------------- Assassin ----------------
    PHANTOM(
        CharClass.ASSASSIN, listOf("Shadow Stalker", "Phantom Blade", "Nightlord"), PartyRole.DPS,
        "Pembunuh senyap: kritikal mematikan dari bayangan.",
        "Crit +10%. Damage kritikal 2.5x (bukan 2x).",
        "Vanish Strike", "VANISH", "Menghilang ke belakang target, pasti kritikal 3.2x, kebal 1.5 dtk.", 10f, 16, 0xFFB388FF,
    ),
    VENOM(
        CharClass.ASSASSIN, listOf("Venom Blade", "Toxic Reaper", "Plague Lord"), PartyRole.DPS,
        "Ahli racun: luka kecil yang terus menggerogoti.",
        "Tiap serangan meracuni 3 dtk (damage per detik, bertumpuk dengan skill).",
        "Toxic Cloud", "RACUN", "Awan racun di sekitar: semua musuh dalam 200 teracuni 6 dtk dan melambat.", 12f, 18, 0xFF9CCC65,
    ),

    // ---------------- Mage ----------------
    ARCHMAGE(
        CharClass.MAGE, listOf("Sorcerer", "Archmage", "Arcane Sage"), PartyRole.DPS,
        "Penyihir elemen: ledakan area paling besar.",
        "Damage skill +20%. Pemulihan MP +50%.",
        "Meteor", "METEOR", "Meteor jatuh di target: 3.5x ke semua musuh dalam 230, membakar.", 14f, 30, 0xFFFF7043,
    ),
    SUMMONER(
        CharClass.MAGE, listOf("Summoner", "Spirit Caller", "Eidolon Master"), PartyRole.SUMMONER,
        "Pemanggil roh: bertarung bersama pasukan panggilan.",
        "Summon lebih kuat (+INT). Summon aktif menambah DEF-mu 5% tiap summon.",
        "Summon", "SUMMON", "Panggil sekutu 25 dtk: Roh Api (rank 2), + Golem Batu yang men-taunt (rank 3), + Phoenix (rank 4).", 20f, 28, 0xFFCE93D8,
    ),

    // ---------------- Archer ----------------
    SNIPER(
        CharClass.ARCHER, listOf("Ranger", "Sniper", "Sky Hunter"), PartyRole.DPS,
        "Penembak jitu: jarak terjauh, satu tembakan mematikan.",
        "Jarak serang +80. Crit +5%. Tembakan pertama ke musuh HP penuh 1.5x.",
        "Deadeye", "DEADEYE", "Tembakan bidik 4x menembus semua musuh dalam satu garis.", 10f, 18, 0xFF80DEEA,
    ),
    TEMPEST(
        CharClass.ARCHER, listOf("Trickshot", "Storm Archer", "Tempest Lord"), PartyRole.DPS,
        "Pemanah badai: hujan panah ke banyak musuh.",
        "Serangan biasa menembak 3 panah ke 3 musuh berbeda.",
        "Arrow Rain", "HUJAN", "Hujan panah 2 dtk di area target (radius 220), 5 gelombang.", 13f, 22, 0xFFFFEB3B,
    ),

    // ---------------- Cleric ----------------
    SAINT(
        CharClass.CLERIC, listOf("Priest", "Bishop", "Saint"), PartyRole.SUPPORT,
        "Penyembuh: menjaga diri, pet, summon & party tetap hidup.",
        "Penyembuhan +30%. Regenerasi HP 1% per detik untuk diri & sekutu.",
        "Sanctuary", "SANCTUARY", "Lingkaran suci 6 dtk: pulih 5% HP/dtk untuk kamu & sekutu, musuh di dalam melambat.", 18f, 24, 0xFFFFF59D,
    ),
    MONK(
        CharClass.CLERIC, listOf("Monk", "Battle Priest", "Templar"), PartyRole.DPS,
        "Biksu petarung: tinju suci jarak dekat yang menyembuhkan.",
        "Serangan jarak dekat & cepat. Tiap pukulan memulihkan 1.5% HP.",
        "Hundred Palms", "PALMS", "6 pukulan cahaya beruntun (0.8x), pukulan terakhir membuat pingsan 1.5 dtk.", 9f, 16, 0xFFFFCC80,
    ),
    ;

    val key: String get() = name

    companion object {
        fun of(cls: CharClass): List<ClassBranch> = entries.filter { it.cls == cls }
        fun get(name: String?): ClassBranch? = entries.firstOrNull { it.name == name }

        /** Biaya ganti cabang setelah memilih (pilihan pertama gratis). */
        const val CHANGE_COST = 50_000L
    }
}
