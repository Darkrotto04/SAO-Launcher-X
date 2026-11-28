package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable
import kotlin.math.pow
import kotlin.math.roundToInt

/** 6 atribut dasar karakter. */
enum class StatType(val label: String, val short: String) {
    STR("Strength", "STR"),
    AGI("Agility", "AGI"),
    VIT("Vitality", "VIT"),
    INT("Intelligence", "INT"),
    DEX("Dexterity", "DEX"),
    LUK("Luck", "LUK"),
}

/** Slot equipment. */
enum class EquipSlot(val label: String) {
    HEAD("Head"),
    WEAPON("Weapon"),
    ARMOR("Armor"),
    SHIELD("Shield"),
    ACCESSORY("Accessory"),
    BOOTS("Boots"),
}

enum class Rarity(val label: String) { COMMON("Common"), RARE("Rare"), EPIC("Epic"), LEGENDARY("Legendary") }

@Immutable
data class ItemDef(
    val id: String,
    val name: String,
    val slot: EquipSlot,
    val rarity: Rarity,
    val requiredLevel: Int,
    val attack: Int = 0,
    val defense: Int = 0,
    val bonus: Map<StatType, Int> = emptyMap(),
    val description: String,
    /** Harga beli di Shop (Gold). 0 = tidak dijual dengan Gold. */
    val price: Long = 0,
    /** Harga premium (Diamond). 0 = bukan item premium. */
    val diamondPrice: Long = 0,
) {
    /** Harga jual ke NPC (Gold). */
    val sellPrice: Long get() = when {
        price > 0 -> price / 4
        diamondPrice > 0 -> diamondPrice * 50
        else -> when (rarity) {
            Rarity.COMMON -> 20
            Rarity.RARE -> 150
            Rarity.EPIC -> 900
            Rarity.LEGENDARY -> 5_000
        }
    }
}

/** Katalog item. Mini game cukup memanggil CharacterRepository.grantItem(id). */
object ItemCatalog {
    val all: List<ItemDef> = listOf(
        // ---------------- Weapon ----------------
        ItemDef("iron_sword", "Iron Sword", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 8, description = "Pedang besi standar untuk petualang pemula.", price = 200),
        ItemDef("bronze_dagger", "Bronze Dagger", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 7, bonus = mapOf(StatType.AGI to 1), description = "Belati ringan.", price = 180),
        ItemDef("oak_staff", "Oak Staff", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 5, bonus = mapOf(StatType.INT to 2), description = "Tongkat kayu ek pemula.", price = 180),
        ItemDef("hunter_bow", "Hunter Bow", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 7, bonus = mapOf(StatType.DEX to 1), description = "Busur pemburu.", price = 190),
        ItemDef("steel_rapier", "Steel Rapier", EquipSlot.WEAPON, Rarity.RARE, 5, attack = 14, bonus = mapOf(StatType.AGI to 3), description = "Rapier ringan, serangan cepat.", price = 1_500),
        ItemDef("knight_blade", "Knight Blade", EquipSlot.WEAPON, Rarity.RARE, 6, attack = 16, bonus = mapOf(StatType.STR to 2), description = "Pedang panjang ksatria.", price = 1_800),
        ItemDef("sage_rod", "Sage Rod", EquipSlot.WEAPON, Rarity.RARE, 6, attack = 10, bonus = mapOf(StatType.INT to 5), description = "Tongkat bertatah permata biru.", price = 1_800),
        ItemDef("crystal_blade", "Crystal Blade", EquipSlot.WEAPON, Rarity.EPIC, 15, attack = 26, bonus = mapOf(StatType.STR to 4, StatType.DEX to 2), description = "Bilah kristal yang berkilau biru.", price = 12_000),
        ItemDef("storm_bow", "Storm Bow", EquipSlot.WEAPON, Rarity.EPIC, 14, attack = 24, bonus = mapOf(StatType.DEX to 5), description = "Anak panah sekencang badai.", price = 11_000),
        ItemDef("dusk_edge", "Dusk Edge", EquipSlot.WEAPON, Rarity.LEGENDARY, 30, attack = 45, bonus = mapOf(StatType.STR to 8, StatType.AGI to 4), description = "Pedang hitam dari lantai tertinggi.", diamondPrice = 980),
        ItemDef("lumina_staff", "Lumina Staff", EquipSlot.WEAPON, Rarity.LEGENDARY, 25, attack = 30, bonus = mapOf(StatType.INT to 12), description = "Tongkat cahaya para bijak.", diamondPrice = 880),
        // ---------------- Head ----------------
        ItemDef("cloth_hood", "Cloth Hood", EquipSlot.HEAD, Rarity.COMMON, 1, defense = 2, description = "Tudung kain sederhana.", price = 100),
        ItemDef("iron_helm", "Iron Helm", EquipSlot.HEAD, Rarity.RARE, 8, defense = 6, bonus = mapOf(StatType.VIT to 2), description = "Helm besi yang kokoh.", price = 1_400),
        ItemDef("mystic_circlet", "Mystic Circlet", EquipSlot.HEAD, Rarity.EPIC, 12, defense = 8, bonus = mapOf(StatType.INT to 4), description = "Mahkota tipis penyalur mana.", price = 8_000),
        ItemDef("dragon_crown", "Dragon Crown", EquipSlot.HEAD, Rarity.LEGENDARY, 25, defense = 18, bonus = mapOf(StatType.VIT to 6, StatType.LUK to 4), description = "Mahkota bersisik naga.", diamondPrice = 680),
        // ---------------- Armor ----------------
        ItemDef("leather_coat", "Leather Coat", EquipSlot.ARMOR, Rarity.COMMON, 1, defense = 5, description = "Mantel kulit ringan.", price = 250),
        ItemDef("chain_mail", "Chain Mail", EquipSlot.ARMOR, Rarity.RARE, 6, defense = 11, bonus = mapOf(StatType.VIT to 2), description = "Zirah rantai baja.", price = 2_000),
        ItemDef("midnight_coat", "Midnight Coat", EquipSlot.ARMOR, Rarity.EPIC, 12, defense = 16, bonus = mapOf(StatType.AGI to 3, StatType.VIT to 3), description = "Mantel panjang hitam, tahan tebasan.", price = 10_000),
        ItemDef("seraph_armor", "Seraph Armor", EquipSlot.ARMOR, Rarity.LEGENDARY, 25, defense = 30, bonus = mapOf(StatType.VIT to 8), description = "Zirah bersayap emas.", diamondPrice = 880),
        // ---------------- Shield ----------------
        ItemDef("bronze_buckler", "Bronze Buckler", EquipSlot.SHIELD, Rarity.COMMON, 1, defense = 4, description = "Perisai kecil perunggu.", price = 150),
        ItemDef("knight_shield", "Knight Shield", EquipSlot.SHIELD, Rarity.RARE, 10, defense = 11, bonus = mapOf(StatType.VIT to 3), description = "Perisai ksatria berlambang salib.", price = 2_500),
        ItemDef("aegis", "Aegis", EquipSlot.SHIELD, Rarity.LEGENDARY, 25, defense = 26, bonus = mapOf(StatType.VIT to 5, StatType.INT to 3), description = "Perisai legendaris penangkal sihir.", diamondPrice = 780),
        // ---------------- Accessory ----------------
        ItemDef("silver_ring", "Silver Ring", EquipSlot.ACCESSORY, Rarity.COMMON, 1, bonus = mapOf(StatType.LUK to 2), description = "Cincin perak pembawa keberuntungan.", price = 120),
        ItemDef("sage_pendant", "Sage Pendant", EquipSlot.ACCESSORY, Rarity.RARE, 6, bonus = mapOf(StatType.INT to 4, StatType.DEX to 1), description = "Liontin yang memperkuat konsentrasi.", price = 1_600),
        ItemDef("ruby_amulet", "Ruby Amulet", EquipSlot.ACCESSORY, Rarity.EPIC, 12, bonus = mapOf(StatType.STR to 4, StatType.LUK to 3), description = "Jimat merah membara.", price = 9_000),
        ItemDef("star_ring", "Ring of Stars", EquipSlot.ACCESSORY, Rarity.LEGENDARY, 20, bonus = mapOf(StatType.LUK to 10, StatType.AGI to 4), description = "Berkilau seperti langit malam.", diamondPrice = 580),
        // ---------------- Boots ----------------
        ItemDef("travel_boots", "Traveler's Boots", EquipSlot.BOOTS, Rarity.COMMON, 1, defense = 1, bonus = mapOf(StatType.AGI to 1), description = "Sepatu nyaman untuk perjalanan jauh.", price = 120),
        ItemDef("wind_greaves", "Wind Greaves", EquipSlot.BOOTS, Rarity.RARE, 9, defense = 4, bonus = mapOf(StatType.AGI to 4), description = "Langkah seringan angin.", price = 1_700),
        ItemDef("phoenix_boots", "Phoenix Boots", EquipSlot.BOOTS, Rarity.LEGENDARY, 20, defense = 10, bonus = mapOf(StatType.AGI to 8), description = "Jejak api yang tak pernah padam.", diamondPrice = 480),
    )

    private val byId = all.associateBy { it.id }

    fun get(id: String): ItemDef? = byId[id]

    /** Item awal yang dimiliki pemain baru. */
    val starterItems = listOf("iron_sword", "cloth_hood", "leather_coat", "bronze_buckler", "silver_ring", "travel_boots")

    val goldShop: List<ItemDef> get() = all.filter { it.price > 0 }
    val premiumShop: List<ItemDef> get() = all.filter { it.diamondPrice > 0 }
}

@Immutable
data class CharacterState(
    val name: String = "Player",
    val level: Int = 1,
    val exp: Long = 0,
    /** Gold (mata uang dalam game). */
    val col: Long = 0,
    /** Diamond (mata uang premium). */
    val diamond: Long = 0,
    val statPoints: Int = 0,
    val baseStats: Map<StatType, Int> = StatType.entries.associateWith { 5 },
    val equipped: Map<EquipSlot, String> = emptyMap(),
    val ownedItems: List<String> = ItemCatalog.starterItems,
    val dailyBonusClaimedToday: Boolean = false,
    val look: AvatarLook = AvatarLook(),
    /** false = pemain belum melewati Character Creation. */
    val hasCreatedCharacter: Boolean = false,
    /** Isi tas: id → jumlah (potion & material). */
    val bag: Map<String, Int> = BagItems.starter,
    val questIndex: Int = 0,
    val questProgress: Int = 0,
) {
    val currentQuest: QuestDef? get() = QuestBook.get(questIndex)

    val race: Race get() = look.race
    val charClass: CharClass get() = look.charClass

    val expToNext: Long get() = expForLevel(level)

    val expFraction: Float get() = (exp.toFloat() / expToNext.toFloat()).coerceIn(0f, 1f)

    val equippedItems: List<ItemDef> get() = equipped.values.mapNotNull { ItemCatalog.get(it) }

    /** Bonus dari equipment + ras + class (bisa negatif). */
    fun bonusOf(stat: StatType): Int =
        equippedItems.sumOf { it.bonus[stat] ?: 0 } + (race.bonus[stat] ?: 0) + (charClass.bonus[stat] ?: 0)

    fun totalOf(stat: StatType): Int = ((baseStats[stat] ?: 0) + bonusOf(stat)).coerceAtLeast(1)

    val attack: Int
        get() {
            val raw = totalOf(StatType.STR) * 2 + totalOf(StatType.DEX) + equippedItems.sumOf { it.attack }
            return if (race == Race.DEMON) (raw * 1.1f).toInt() else raw
        }

    val defense: Int
        get() {
            var raw = (totalOf(StatType.VIT) + totalOf(StatType.AGI) / 2 + equippedItems.sumOf { it.defense }).toFloat()
            if (race == Race.DWARF) raw *= 1.1f
            if (charClass == CharClass.KNIGHT) raw *= 1.15f
            return raw.toInt()
        }

    val maxHp: Int get() = 100 + (level - 1) * 20 + totalOf(StatType.VIT) * 10

    val maxMp: Int
        get() {
            var raw = (30 + (level - 1) * 5 + totalOf(StatType.INT) * 6).toFloat()
            if (race == Race.ELF) raw *= 1.15f
            if (charClass == CharClass.MAGE) raw *= 1.2f
            return raw.toInt()
        }

    fun ownedFor(slot: EquipSlot): List<ItemDef> = ownedItems.mapNotNull { ItemCatalog.get(it) }.filter { it.slot == slot }

    companion object {
        const val MAX_LEVEL = 100
        const val POINTS_PER_LEVEL = 3

        /** EXP yang dibutuhkan untuk naik dari [level] ke level berikutnya. */
        fun expForLevel(level: Int): Long = (100.0 * level.toDouble().pow(1.5)).roundToInt().toLong()
    }
}
