package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

@Immutable
data class MonsterDef(
    val id: String,
    val name: String,
    val level: Int,
    val maxHp: Int,
    val attack: Int,
    val defense: Int,
    val exp: Long,
    val col: Long,
    val dropItemId: String? = null,
    val dropChance: Float = 0f,
    val isBoss: Boolean = false,
)

/** Monster lantai 1 (nama orisinal). */
object Bestiary {
    val floor1 = listOf(
        MonsterDef("boar", "Wild Boar", 1, 60, 10, 3, 20, 15),
        MonsterDef("slime", "Blue Slime", 2, 75, 12, 2, 28, 18),
        MonsterDef("wolf", "Dire Wolf", 3, 95, 15, 5, 40, 25, "travel_boots", 0.05f),
        MonsterDef("hornet", "Giant Hornet", 4, 110, 18, 6, 55, 30, "silver_ring", 0.06f),
        MonsterDef("kobold", "Kobold Scout", 5, 140, 21, 8, 70, 40, "steel_rapier", 0.10f),
        MonsterDef("treant", "Little Treant", 7, 200, 25, 11, 110, 60, "sage_pendant", 0.10f),
        MonsterDef("chief", "Kobold Chieftain", 9, 380, 32, 14, 260, 180, "iron_helm", 0.35f, isBoss = true),
    )

    /** Floor 2 (Medang): monster lebih kuat, agresif, dan punya skill area sendiri. */
    val floor2 = listOf(
        MonsterDef("bull", "Thunder Bull", 28, 800, 78, 28, 820, 420),
        MonsterDef("toad", "Mire Toad", 28, 700, 70, 22, 760, 380),
        MonsterDef("lizard", "Stone Lizard", 29, 880, 74, 36, 880, 440),
        MonsterDef("scorpion", "Red Scorpion", 30, 760, 88, 30, 920, 460),
        MonsterDef("taurus", "Taurus Warrior", 32, 1050, 95, 40, 1150, 600),
        MonsterDef("taurus_king", "Taurus King", 40, 3000, 130, 55, 3500, 2500, isBoss = true),
    )

    /** Monster Floor 3 (Wilwatikta): jauh lebih kuat dari Floor 2. */
    val floor3 = listOf(
        MonsterDef("nepenthes", "Nepenthes Raksasa", 48, 1500, 125, 48, 1900, 900),
        MonsterDef("wisp", "Roh Hutan", 49, 1250, 140, 40, 1950, 950),
        MonsterDef("spider", "Laba-laba Tebing", 50, 1450, 150, 50, 2100, 1000),
        MonsterDef("gargoyle", "Gargoyle Batu", 52, 1800, 145, 70, 2300, 1100),
        MonsterDef("dark_elf", "Peri Gelap", 54, 1700, 165, 60, 2500, 1250),
        MonsterDef("golem", "Golem Kristal", 56, 2300, 160, 85, 2700, 1350),
        MonsterDef("nerius", "Nerius, Raja Treant", 64, 6000, 210, 90, 8000, 6000, isBoss = true),
    )

    /** Monster Floor 4 (Sriwijaya). */
    val floor4 = listOf(
        MonsterDef("crab", "Kepiting Karang", 70, 3200, 215, 105, 3600, 1600),
        MonsterDef("jelly", "Ubur-ubur Arus", 71, 2700, 240, 75, 3700, 1700),
        MonsterDef("turtle", "Kura-kura Karang", 73, 4300, 215, 140, 4100, 1850),
        MonsterDef("sahagin", "Prajurit Sahagin", 75, 3600, 260, 105, 4500, 2050),
        MonsterDef("serpent", "Ular Laut", 78, 4200, 275, 115, 5000, 2300),
        MonsterDef("thalassa", "Thalassa, Ratu Pasang", 86, 11000, 330, 150, 15000, 11000, isBoss = true),
    )

    /** Monster Floor 6 (Tambora). */
    val floor6 = listOf(
        MonsterDef("komodo", "Komodo Bara", 120, 9300, 530, 220, 12000, 5600),
        MonsterDef("arwah", "Arwah Abu", 124, 8300, 580, 180, 13000, 6000),
        MonsterDef("banaspati", "Banaspati", 126, 8600, 600, 185, 13500, 6200),
        MonsterDef("magma", "Raksasa Lava", 136, 13000, 620, 300, 17000, 7700),
        MonsterDef("dwarapala", "Dwarapala", 142, 14500, 670, 350, 19000, 8500),
        MonsterDef("malvegar", "Malvegar, Raja Abu", 158, 33000, 820, 350, 63500, 47500, isBoss = true),
    )

    /** Monster Floor 5 (Daha). */
    val floor5 = listOf(
        MonsterDef("wayang", "Prajurit Wayang", 75, 3600, 240, 115, 4200, 1900),
        MonsterDef("garuda", "Garuda Tembaga", 80, 4100, 275, 115, 5000, 2200),
        MonsterDef("lontar", "Kitab Lontar", 86, 3900, 320, 110, 5900, 2600),
        MonsterDef("pasir", "Golem Jam Pasir", 93, 6500, 320, 190, 7300, 3200),
        MonsterDef("buto", "Buto Roda", 100, 7400, 370, 190, 8800, 3800),
        MonsterDef("kala", "Batara Kala, Penelan Waktu", 118, 19000, 490, 245, 32500, 24000, isBoss = true),
    )

    val all: List<MonsterDef> get() = floor1 + floor2 + floor3 + floor4 + floor5 + floor6

    /** Cari definisi monster dari id di Floor 1 maupun Floor 2. */
    fun find(id: String): MonsterDef? = floor1.firstOrNull { it.id == id } ?: floor2.firstOrNull { it.id == id } ?: floor3.firstOrNull { it.id == id } ?: floor4.firstOrNull { it.id == id } ?: floor5.firstOrNull { it.id == id } ?: floor6.firstOrNull { it.id == id }

    /** Monster acak yang sesuai level pemain (tanpa boss). */
    fun randomFor(level: Int, random: Random = Random): MonsterDef {
        val pool = floor1.filter { !it.isBoss && it.level <= level + 2 }
        return pool.random(random)
    }

    val boss: MonsterDef get() = floor1.first { it.isBoss }
}

enum class BattleAction { ATTACK, SWORD_SKILL, POTION, FLEE }

enum class BattleResult { ONGOING, VICTORY, DEFEAT, FLED }

@Immutable
data class BattleState(
    val monster: MonsterDef,
    val monsterHp: Int,
    val playerHp: Int,
    val playerMaxHp: Int,
    val playerMp: Int,
    val playerMaxMp: Int,
    val potions: Int = 3,
    val log: List<String> = emptyList(),
    val result: BattleResult = BattleResult.ONGOING,
    val droppedItemId: String? = null,
    val turn: Int = 1,
)

/** Pertarungan giliran sederhana. Fungsi murni: state lama → state baru. */
object BattleEngine {
    fun start(character: CharacterState, monster: MonsterDef): BattleState = BattleState(
        monster = monster,
        monsterHp = monster.maxHp,
        playerHp = character.maxHp,
        playerMaxHp = character.maxHp,
        playerMp = character.maxMp,
        playerMaxMp = character.maxMp,
        log = listOf("${monster.name} (LV ${monster.level}) muncul!"),
    )

    fun act(state: BattleState, character: CharacterState, action: BattleAction, random: Random = Random): BattleState {
        if (state.result != BattleResult.ONGOING) return state
        val log = state.log.toMutableList()
        var s = state
        var stunned = false

        when (action) {
            BattleAction.ATTACK -> {
                val crit = random.nextFloat() < critChance(character)
                val dmg = damage(character.attack, state.monster.defense, random) * (if (crit) 2 else 1)
                s = s.copy(monsterHp = max(0, s.monsterHp - dmg))
                log += if (crit) "CRITICAL! Kamu menebas $dmg damage." else "Kamu menyerang: $dmg damage."
            }
            BattleAction.SWORD_SKILL -> {
                val cls = character.charClass
                if (s.playerMp < cls.skillMpCost) {
                    log += "MP tidak cukup untuk ${cls.skillName}."
                    return s.copy(log = log.takeLast(MAX_LOG))
                }
                s = s.copy(playerMp = s.playerMp - cls.skillMpCost)
                val def = state.monster.defense
                val base = damage(character.attack, def, random)
                when (cls) {
                    CharClass.SWORDSMAN -> {
                        val dmg = (base * 2.4f).roundToInt()
                        s = s.copy(monsterHp = max(0, s.monsterHp - dmg))
                        log += "${cls.skillName}! $dmg damage."
                    }
                    CharClass.KNIGHT -> {
                        val dmg = (base * 1.8f).roundToInt()
                        s = s.copy(monsterHp = max(0, s.monsterHp - dmg))
                        stunned = true
                        log += "${cls.skillName}! $dmg damage, musuh pingsan."
                    }
                    CharClass.ASSASSIN -> {
                        val dmg = (base * 2.6f).roundToInt()
                        s = s.copy(monsterHp = max(0, s.monsterHp - dmg))
                        log += "${cls.skillName}! CRITICAL $dmg damage."
                    }
                    CharClass.MAGE -> {
                        val dmg = max(1, (character.totalOf(StatType.INT) * 4 * (0.9f + random.nextFloat() * 0.2f) - def * 0.25f).roundToInt())
                        s = s.copy(monsterHp = max(0, s.monsterHp - dmg))
                        log += "${cls.skillName}! $dmg damage sihir."
                    }
                    CharClass.ARCHER -> {
                        val dmg = (damage(character.attack, 0, random) * 2.2f).roundToInt()
                        s = s.copy(monsterHp = max(0, s.monsterHp - dmg))
                        log += "${cls.skillName}! $dmg damage menembus armor."
                    }
                    CharClass.CLERIC -> {
                        val heal = (s.playerMaxHp * 0.35f).roundToInt()
                        val dmg = max(1, character.totalOf(StatType.INT) * 2)
                        s = s.copy(
                            playerHp = minOf(s.playerMaxHp, s.playerHp + heal),
                            monsterHp = max(0, s.monsterHp - dmg),
                        )
                        log += "${cls.skillName}! +$heal HP, $dmg damage."
                    }
                }
            }
            BattleAction.POTION -> {
                if (s.potions <= 0) {
                    log += "Potion habis."
                    return s.copy(log = log.takeLast(MAX_LOG))
                }
                val ratio = if (character.race == Race.ANGEL) 0.55f else 0.4f
                val heal = (s.playerMaxHp * ratio).roundToInt()
                s = s.copy(playerHp = minOf(s.playerMaxHp, s.playerHp + heal), potions = s.potions - 1)
                log += "Minum potion: +$heal HP."
            }
            BattleAction.FLEE -> {
                val chance = 0.5f + character.totalOf(StatType.AGI) * 0.02f
                if (random.nextFloat() < chance) {
                    log += "Berhasil kabur."
                    return s.copy(result = BattleResult.FLED, log = log.takeLast(MAX_LOG))
                }
                log += "Gagal kabur!"
            }
        }

        if (s.monsterHp <= 0) {
            val drop = state.monster.dropItemId?.takeIf { random.nextFloat() < state.monster.dropChance + character.totalOf(StatType.LUK) * 0.005f }
            log += "${state.monster.name} dikalahkan! +${state.monster.exp} EXP, +${state.monster.col} Gold."
            if (drop != null) log += "Item drop: ${ItemCatalog.get(drop)?.name ?: drop}!"
            return s.copy(result = BattleResult.VICTORY, droppedItemId = drop, log = log.takeLast(MAX_LOG))
        }

        // Giliran monster
        val dodge = random.nextFloat() < dodgeChance(character)
        if (stunned) {
            log += "${state.monster.name} pingsan dan tidak bisa menyerang."
        } else if (dodge) {
            log += "Kamu menghindari serangan ${state.monster.name}."
        } else {
            val dmg = damage(state.monster.attack, character.defense, random)
            s = s.copy(playerHp = max(0, s.playerHp - dmg))
            log += "${state.monster.name} menyerang: $dmg damage."
        }
        // Regenerasi MP kecil tiap giliran
        s = s.copy(playerMp = minOf(s.playerMaxMp, s.playerMp + 2), turn = s.turn + 1)

        if (s.playerHp <= 0) {
            log += "HP habis... Kamu kembali ke Town of Beginnings."
            return s.copy(result = BattleResult.DEFEAT, log = log.takeLast(MAX_LOG))
        }
        return s.copy(log = log.takeLast(MAX_LOG))
    }

    private fun damage(attack: Int, defense: Int, random: Random): Int {
        val variance = 0.85f + random.nextFloat() * 0.3f
        return max(1, (attack * variance - defense * 0.5f).roundToInt())
    }

    private fun critChance(c: CharacterState): Float {
        val classBonus = when (c.charClass) {
            CharClass.ASSASSIN -> 0.10f
            CharClass.ARCHER -> 0.05f
            else -> 0f
        }
        return (0.05f + classBonus + c.totalOf(StatType.DEX) * 0.01f).coerceAtMost(0.5f)
    }

    private fun dodgeChance(c: CharacterState): Float {
        val raceBonus = if (c.race == Race.BEASTKIN) 0.06f else 0f
        return (0.03f + raceBonus + c.totalOf(StatType.AGI) * 0.01f).coerceAtMost(0.4f)
    }

    private const val MAX_LOG = 6
}
