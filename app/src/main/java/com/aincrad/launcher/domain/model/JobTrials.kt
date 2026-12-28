package com.aincrad.launcher.domain.model

/**
 * Ujian naik job: tiap class punya satu Master (NPC level tinggi) di kota Floor 1.
 * Naik ke rank 2/3/4 hanya bisa setelah ujian rank itu selesai, walau level sudah cukup.
 * Ujian = 2 quest Special berantai: (a) buru monster, (b) kalahkan penjaga ujian (boss).
 */
data class JobMaster(val cls: CharClass, val key: String, val name: String, val city: String, val level: Int, val title: String)

object JobTrials {
    val masters = listOf(
        JobMaster(CharClass.SWORDSMAN, "master_swordsman", "Pendekar Pedang Garran", "TOWN", 140, "Master Swordsman"),
        JobMaster(CharClass.CLERIC, "master_cleric", "Imam Agung Maera", "TOWN", 135, "Master Cleric"),
        JobMaster(CharClass.ASSASSIN, "master_assassin", "Bayangan Nyx", "PORT", 138, "Master Assassin"),
        JobMaster(CharClass.ARCHER, "master_archer", "Pemanah Elf Lyrien", "SYLVARIA", 142, "Master Archer"),
        JobMaster(CharClass.MAGE, "master_mage", "Penyihir Agung Selwyn", "SYLVARIA", 150, "Master Mage"),
        JobMaster(CharClass.KNIGHT, "master_knight", "Komandan Ksatria Helmar", "FORTRESS", 145, "Master Knight"),
    )

    fun master(cls: CharClass): JobMaster = masters.first { it.cls == cls }
    fun masterByKey(key: String): JobMaster? = masters.firstOrNull { it.key == key }

    /** id quest terakhir ujian rank [rank] untuk class [cls]; selesai = boleh naik ke rank itu. */
    fun finalId(cls: CharClass, rank: Int) = "jt_${cls.name.lowercase()}_${rank}b"

    fun passed(c: CharacterState, rank: Int): Boolean = finalId(c.charClass, rank) in c.sideDone

    /** Monster buruan per class & rank (id Bestiary). */
    private fun hunt(cls: CharClass, rank: Int): Pair<String, Int> = when (rank) {
        2 -> when (cls) {
            CharClass.SWORDSMAN -> "kobold" to 20
            CharClass.KNIGHT -> "treant" to 15
            CharClass.ASSASSIN -> "wolf" to 25
            CharClass.MAGE -> "treant" to 15
            CharClass.ARCHER -> "hornet" to 25
            CharClass.CLERIC -> "slime" to 30
        }
        3 -> when (cls) {
            CharClass.SWORDSMAN -> "taurus" to 25
            CharClass.KNIGHT -> "lizard" to 25
            CharClass.ASSASSIN -> "scorpion" to 25
            CharClass.MAGE -> "toad" to 30
            CharClass.ARCHER -> "bull" to 25
            CharClass.CLERIC -> "lizard" to 25
        }
        else -> when (cls) {
            CharClass.SWORDSMAN -> "gargoyle" to 30
            CharClass.KNIGHT -> "golem" to 25
            CharClass.ASSASSIN -> "dark_elf" to 30
            CharClass.MAGE -> "wisp" to 35
            CharClass.ARCHER -> "spider" to 30
            CharClass.CLERIC -> "nepenthes" to 30
        }
    }

    /** Penjaga ujian (boss) per rank. */
    private fun guardian(rank: Int): String = when (rank) { 2 -> "chief"; 3 -> "taurus_king"; else -> "nerius" }
    private fun guardianName(rank: Int): String = when (rank) { 2 -> "Kobold Overlord di Labirin Kobold"; 3 -> "Taurus King di Labirin Floor 2"; else -> "Nerius, Raja Treant, di Labirin Floor 3" }

    val quests: List<QuestDef> = masters.flatMap { m ->
        (2..ClassRanks.MAX_RANK).flatMap { rank ->
            val lv = ClassRanks.requirements[rank]?.first ?: 1
            val (mob, n) = hunt(m.cls, rank)
            val mobName = Bestiary.find(mob)?.name ?: mob
            val idA = "jt_${m.cls.name.lowercase()}_${rank}a"
            val exp = 400L * lv
            val gold = 300L * lv
            listOf(
                QuestDef(
                    idA, "Ujian ${m.cls.label} Rank $rank: Latihan",
                    "${m.name}: \"Tunjukkan tekniknya. Kalahkan $n $mobName dengan caramu sendiri.\"",
                    QuestType.KILL, mob, n, exp, gold, giver = m.key, minLevel = lv, category = QuestCategory.SPECIAL,
                    requires = if (rank > 2) finalId(m.cls, rank - 1) else null,
                ),
                QuestDef(
                    finalId(m.cls, rank), "Ujian ${m.cls.label} Rank $rank: Penjaga",
                    "${m.name}: \"Ujian terakhir. Tumbangkan ${guardianName(rank)}. Kembali padaku setelahnya untuk naik job.\"",
                    QuestType.KILL, guardian(rank), 1, exp * 2, gold * 2, giver = m.key, minLevel = lv, category = QuestCategory.SPECIAL,
                    requires = idA,
                ),
            )
        }
    }
}
