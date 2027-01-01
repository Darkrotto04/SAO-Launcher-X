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
    PAULDRON("Pauldron"),
    GLOVES("Gloves"),
    EARRING("Earring"),
    RING("Ring"),

    /** Cincin kedua: tempat pakai saja, barangnya tetap bertipe [RING]. */
    RING2("Ring 2"),

    /** Sayap: terbuka di God Tier. */
    WINGS("Wings"),
}

/** Kualitas material. MYTH & GOD hanya muncul di tier tinggi. */
enum class Rarity(val label: String, val power: Float) {
    COMMON("Common", 1f),
    RARE("Rare", 1.25f),
    EPIC("Epic", 1.55f),
    LEGENDARY("Legendary", 1.9f),
    MYTH("Myth", 2.4f),
    GOD("God", 3.0f),
}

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
    /** Tier material (1-6). 0 = item klasik/unik. */
    val tier: Int = 0,
) {
    /** Harga jual ke NPC (Gold). */
    val sellPrice: Long get() = when {
        // perlengkapan awal selalu diberikan lagi bila tidak punya yang lain, jadi tidak boleh menghasilkan Gold
        id in ClassStarter.ids -> 0
        price > 0 -> price / 4
        diamondPrice > 0 -> diamondPrice * 50
        else -> when (rarity) {
            Rarity.COMMON -> 20
            Rarity.RARE -> 150
            Rarity.EPIC -> 900
            Rarity.LEGENDARY -> 5_000
            Rarity.MYTH -> 20_000
            Rarity.GOD -> 100_000
        }
    }
}

/** Katalog item. Mini game cukup memanggil CharacterRepository.grantItem(id). */
object ItemCatalog {
    /** Nilai tukar 1 Diamond. */
    const val DIAMOND_TO_GOLD = 1_000L

    private val classic: List<ItemDef> = listOf(
        // ---------------- Weapon ----------------
        ItemDef("iron_sword", "Kertabumi Sword", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 8, description = "Pedang besi standar untuk petualang pemula.", price = 200),
        ItemDef("bronze_dagger", "Tunjung Dagger", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 7, bonus = mapOf(StatType.AGI to 1), description = "Belati ringan.", price = 180),
        ItemDef("oak_staff", "Cendana Staff", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 5, bonus = mapOf(StatType.INT to 2), description = "Tongkat kayu ek pemula.", price = 180),
        ItemDef("hunter_bow", "Wanara Bow", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 7, bonus = mapOf(StatType.DEX to 1), description = "Busur pemburu.", price = 190),
        ItemDef("steel_rapier", "Jalak Rapier", EquipSlot.WEAPON, Rarity.RARE, 5, attack = 14, bonus = mapOf(StatType.AGI to 3), description = "Rapier ringan, serangan cepat.", price = 1_500),
        ItemDef("knight_blade", "Satriya Blade", EquipSlot.WEAPON, Rarity.RARE, 6, attack = 16, bonus = mapOf(StatType.STR to 2), description = "Pedang panjang ksatria.", price = 1_800),
        ItemDef("sage_rod", "Resi Rod", EquipSlot.WEAPON, Rarity.RARE, 6, attack = 10, bonus = mapOf(StatType.INT to 5), description = "Tongkat bertatah permata biru.", price = 1_800),
        ItemDef("crystal_blade", "Tejamaya Blade", EquipSlot.WEAPON, Rarity.EPIC, 15, attack = 26, bonus = mapOf(StatType.STR to 4, StatType.DEX to 2), description = "Bilah kristal yang berkilau biru.", price = 12_000),
        ItemDef("storm_bow", "Samirana Bow", EquipSlot.WEAPON, Rarity.EPIC, 14, attack = 24, bonus = mapOf(StatType.DEX to 5), description = "Anak panah sekencang badai.", price = 11_000),
        ItemDef("dusk_edge", "Sandyakala Edge", EquipSlot.WEAPON, Rarity.LEGENDARY, 30, attack = 45, bonus = mapOf(StatType.STR to 8, StatType.AGI to 4), description = "Pedang hitam dari lantai tertinggi.", diamondPrice = 980),
        ItemDef("lumina_staff", "Pramana Staff", EquipSlot.WEAPON, Rarity.LEGENDARY, 25, attack = 30, bonus = mapOf(StatType.INT to 12), description = "Tongkat cahaya para bijak.", diamondPrice = 880),
        // ---------------- Head ----------------
        ItemDef("cloth_hood", "Lurik Hood", EquipSlot.HEAD, Rarity.COMMON, 1, defense = 2, description = "Tudung kain sederhana.", price = 100),
        ItemDef("iron_helm", "Jagabaya Helm", EquipSlot.HEAD, Rarity.RARE, 8, defense = 6, bonus = mapOf(StatType.VIT to 2), description = "Helm besi yang kokoh.", price = 1_400),
        ItemDef("mystic_circlet", "Manikam Circlet", EquipSlot.HEAD, Rarity.EPIC, 12, defense = 8, bonus = mapOf(StatType.INT to 4), description = "Mahkota tipis penyalur mana.", price = 8_000),
        ItemDef("dragon_crown", "Taksaka Crown", EquipSlot.HEAD, Rarity.LEGENDARY, 25, defense = 18, bonus = mapOf(StatType.VIT to 6, StatType.LUK to 4), description = "Mahkota bersisik naga.", diamondPrice = 680),
        // ---------------- Armor ----------------
        ItemDef("leather_coat", "Sogan Leather Coat", EquipSlot.ARMOR, Rarity.COMMON, 1, defense = 5, description = "Mantel kulit ringan.", price = 250),
        ItemDef("chain_mail", "Waringin Chain Mail", EquipSlot.ARMOR, Rarity.RARE, 6, defense = 11, bonus = mapOf(StatType.VIT to 2), description = "Zirah rantai baja.", price = 2_000),
        ItemDef("midnight_coat", "Ratri Coat", EquipSlot.ARMOR, Rarity.EPIC, 12, defense = 16, bonus = mapOf(StatType.AGI to 3, StatType.VIT to 3), description = "Mantel panjang hitam, tahan tebasan.", price = 10_000),
        ItemDef("seraph_armor", "Sempati Armor", EquipSlot.ARMOR, Rarity.LEGENDARY, 25, defense = 30, bonus = mapOf(StatType.VIT to 8), description = "Zirah bersayap emas.", diamondPrice = 880),
        // ---------------- Perlengkapan awal khusus job ----------------
        ItemDef("wooden_mace", "Galih Mace", EquipSlot.WEAPON, Rarity.COMMON, 1, attack = 7, bonus = mapOf(StatType.VIT to 1), description = "Gada kayu sederhana untuk Cleric.", price = 150),
        ItemDef("novice_robe", "Cantrik Robe", EquipSlot.ARMOR, Rarity.COMMON, 1, defense = 3, bonus = mapOf(StatType.INT to 2), description = "Jubah kain penyihir pemula.", price = 140),
        ItemDef("apprentice_orb", "Mustika Orb", EquipSlot.SHIELD, Rarity.COMMON, 1, defense = 1, bonus = mapOf(StatType.INT to 2), description = "Orb kristal penguat mantra.", price = 150),
        ItemDef("novice_quiver", "Endong Quiver", EquipSlot.SHIELD, Rarity.COMMON, 1, defense = 1, bonus = mapOf(StatType.DEX to 2), description = "Tabung panah kulit.", price = 150),
        ItemDef("novice_pauldron", "Bahureksa Pauldron", EquipSlot.PAULDRON, Rarity.COMMON, 1, defense = 1, bonus = mapOf(StatType.VIT to 1), description = "Pelindung bahu sederhana.", price = 120),
        ItemDef("novice_gloves", "Tapak Gloves", EquipSlot.GLOVES, Rarity.COMMON, 1, defense = 1, bonus = mapOf(StatType.DEX to 1), description = "Sarung tangan kerja yang nyaman.", price = 120),
        // ---------------- Shield ----------------
        ItemDef("bronze_buckler", "Tameng Buckler", EquipSlot.SHIELD, Rarity.COMMON, 1, defense = 4, description = "Perisai kecil perunggu.", price = 150),
        ItemDef("knight_shield", "Bentengan Shield", EquipSlot.SHIELD, Rarity.RARE, 10, defense = 11, bonus = mapOf(StatType.VIT to 3), description = "Perisai ksatria berlambang salib.", price = 2_500),
        ItemDef("aegis", "Tawangalun Aegis", EquipSlot.SHIELD, Rarity.LEGENDARY, 25, defense = 26, bonus = mapOf(StatType.VIT to 5, StatType.INT to 3), description = "Perisai legendaris penangkal sihir.", diamondPrice = 780),
        // ---------------- Accessory ----------------
        ItemDef("silver_ring", "Salaka Ring", EquipSlot.ACCESSORY, Rarity.COMMON, 1, bonus = mapOf(StatType.LUK to 2), description = "Cincin perak pembawa keberuntungan.", price = 120),
        ItemDef("sage_pendant", "Wening Pendant", EquipSlot.ACCESSORY, Rarity.RARE, 6, bonus = mapOf(StatType.INT to 4, StatType.DEX to 1), description = "Liontin yang memperkuat konsentrasi.", price = 1_600),
        ItemDef("ruby_amulet", "Mirah Delima Amulet", EquipSlot.ACCESSORY, Rarity.EPIC, 12, bonus = mapOf(StatType.STR to 4, StatType.LUK to 3), description = "Jimat merah membara.", price = 9_000),
        ItemDef("star_ring", "Lintang Ring", EquipSlot.ACCESSORY, Rarity.LEGENDARY, 20, bonus = mapOf(StatType.LUK to 10, StatType.AGI to 4), description = "Berkilau seperti langit malam.", diamondPrice = 580),
        // ---------------- Boots ----------------
        ItemDef("travel_boots", "Lelana Boots", EquipSlot.BOOTS, Rarity.COMMON, 1, defense = 1, bonus = mapOf(StatType.AGI to 1), description = "Sepatu nyaman untuk perjalanan jauh.", price = 120),
        ItemDef("wind_greaves", "Maruta Greaves", EquipSlot.BOOTS, Rarity.RARE, 9, defense = 4, bonus = mapOf(StatType.AGI to 4), description = "Langkah seringan angin.", price = 1_700),
        ItemDef("phoenix_boots", "Jatayu Boots", EquipSlot.BOOTS, Rarity.LEGENDARY, 20, defense = 10, bonus = mapOf(StatType.AGI to 8), description = "Jejak api yang tak pernah padam.", diamondPrice = 480),
    )

    /** Aksesori lama dibagi menurut bentuknya: cincin, anting, sisanya (kalung dan jimat) tetap ACCESSORY. */
    val all: List<ItemDef> = (classic + GearTiers.generate() + UniqueItems.all).map {
        if (it.slot != EquipSlot.ACCESSORY) it else when (it.iconKey()) {
            "eq_ring" -> it.copy(slot = EquipSlot.RING)
            "eq_earring" -> it.copy(slot = EquipSlot.EARRING)
            else -> it
        }
    }

    private val byId = all.associateBy { it.id }

    fun get(id: String): ItemDef? = byId[id]

    /** Equipment tier tertentu (untuk etalase NPC pandai besi). */
    fun tierItems(tier: Int): List<ItemDef> = all.filter { it.tier == tier }

    /**
     * Drop equipment acak sesuai level monster. Kualitas tinggi sangat langka;
     * GOD hanya bisa muncul bila tier-nya mendukung.
     */
    fun rollGearDrop(monsterLevel: Int, luck: Float, random: kotlin.random.Random): ItemDef? {
        val tier = GearTiers.forLevel(monsterLevel)
        val weights = mapOf(
            Rarity.COMMON to 60f, Rarity.RARE to 26f, Rarity.EPIC to 9f,
            Rarity.LEGENDARY to 3.5f + luck * 10f, Rarity.MYTH to 1.2f + luck * 4f, Rarity.GOD to 0.3f + luck,
        ).filterKeys { it in tier.qualities }
        var roll = random.nextFloat() * weights.values.sum()
        val quality = weights.entries.firstOrNull { roll -= it.value; roll <= 0f }?.key ?: Rarity.COMMON
        return all.filter { it.tier == tier.tier && it.rarity == quality }.randomOrNull(random)
    }

    /** Item awal yang dimiliki pemain baru. */
    val starterItems = listOf("iron_sword", "cloth_hood", "leather_coat", "bronze_buckler", "silver_ring", "travel_boots")

    val goldShop: List<ItemDef> get() = all.filter { it.tier == 0 }.filter { it.price > 0 }
    val premiumShop: List<ItemDef> get() = all.filter { it.tier == 0 }.filter { it.diamondPrice > 0 }
}


/** Tier material equipment. Setiap tier punya beberapa kualitas. */
@Immutable
data class GearTier(val tier: Int, val material: String, val level: Int, val qualities: List<Rarity>)

private data class GearBase(
    val key: String,
    val label: String,
    val slot: EquipSlot,
    val attack: Int,
    val defense: Int,
    val bonus: Map<StatType, Int>,
    val description: String,
)

/**
 * Nama diri perlengkapan bertingkat, mis. "Nagapuspa". Kata depan ditentukan tier dan kualitas (44 macam, masing-masing
 * dengan warna logam sendiri di godot/scripts/weapons.gd `NAMED`), kata belakang digeser per jenis barang,
 * jadi tidak ada dua barang dengan nama yang sama.
 */
object GearNames {
    /** kata depan → asal-usulnya */
    private val FIRST = listOf(
        "Watu" to "Dibentuk dari batu kali yang tak pernah retak.", "Tirta" to "Dibasuh tujuh mata air pegunungan.",
        "Jati" to "Sekokoh jati tua di tepi desa.", "Lembu" to "Sekuat lembu penarik batu candi.", "Macan" to "Menyimpan auman macan rimba.",
        "Wesi" to "Besi lipat para empu kampung.", "Kijang" to "Seringan lompatan kijang.", "Mega" to "Dingin seperti awan di puncak gunung.", "Surya" to "Hangat oleh cahaya matahari pagi.",
        "Gajah" to "Seberat langkah gajah perang.", "Samudra" to "Ditempa pelaut Nusantara di tengah laut.", "Candra" to "Bersinar pucat di bawah bulan purnama.", "Naga" to "Bersisik naga penjaga bumi.", "Agni" to "Baranya tidak pernah padam.",
        "Bayu" to "Bergerak secepat angin timur.", "Kencana" to "Berlapis emas istana.", "Bajra" to "Menyimpan satu sambaran petir.", "Garuda" to "Dihiasi bulu garuda emas.", "Kala" to "Ditempa pada malam tanpa bulan.", "Mahameru" to "Diambil dari puncak gunung para dewa.",
        "Kartika" to "Bertabur cahaya bintang.", "Kumala" to "Permatanya berdenyut seperti jantung.", "Prahara" to "Badai terkurung di dalamnya.", "Rajasa" to "Pusaka wangsa raja-raja Singhasari.", "Taksaka" to "Berbisa seperti raja ular.", "Nirwana" to "Cahayanya tidak berasal dari dunia ini.",
        "Brama" to "Ditempa di kawah Brama yang tak pernah tidur.",
        "Singa" to "Menyimpan keberanian singa barong.",
        "Wisnu" to "Diberkati pemelihara dunia.",
        "Gandiwa" to "Dibuat dari sisa busur pusaka Arjuna.",
        "Basuki" to "Dililit naga penyangga gunung.",
        "Antaboga" to "Bersisik naga purba di dasar bumi.",
        "Lintang" to "Dicor dari bintang yang jatuh di Laut Jawa.",
        "Guntur" to "Gemuruhnya terdengar sebelum bilahnya terlihat.",
        "Cakra" to "Berputar seperti cakra sang raja.",
        "Bathara" to "Hanya patuh kepada darah para dewa.",
        "Sudarsana" to "Tidak pernah meleset dari musuhnya.",
        "Pasopati" to "Pusaka yang sanggup membelah langit.",
        "Purwa" to "Dibuat sebelum matahari pertama terbit.",
        "Akasa" to "Terbuat dari langit yang dipadatkan.",
        "Triloka" to "Dikenal di tiga dunia.",
        "Jagat" to "Seluruh dunia bergetar saat ia diayun.",
        "Mahadewa" to "Hadiah Mahadewa bagi penakluk waktu.",
        "Hyang" to "Tidak dibuat oleh tangan siapa pun.",
    )
    private val LAST = listOf("sakti", "wijaya", "pati", "laksana", "puspa", "kusuma", "murti", "pralaya", "jaya", "wangsa", "netra", "sukma", "mulya", "raksa", "dipa", "loka", "nala", "mandala", "kerta", "braja")
    private val START = listOf(0, 2, 5, 9, 14, 20, 26, 32, 38)

    fun index(tier: Int, quality: Int): Int = START[tier - 1] + quality

    fun of(tier: Int, quality: Int, base: Int): String {
        val i = index(tier, quality)
        return FIRST[i].first + LAST[(base + i * 7) % LAST.size]
    }

    fun lore(tier: Int, quality: Int): String = FIRST[index(tier, quality)].second
}

object GearTiers {
    private val R = Rarity.entries
    val all = listOf(
        GearTier(1, "Bronze", 1, R.take(2)),
        GearTier(2, "Iron", 10, R.take(3)),
        GearTier(3, "Steel", 20, R.take(4)),
        GearTier(4, "Mithril", 35, R.take(5)),
        GearTier(5, "Adamant", 50, R),
        GearTier(6, "Celestial", 70, R),
        GearTier(7, "Dragonbone", 90, R),
        GearTier(8, "Meteorite", 115, R),
        GearTier(9, "Primordial", 145, R),
    )

    fun forLevel(level: Int): GearTier = all.last { it.level <= level.coerceAtLeast(1) }

    private val bases = listOf(
        GearBase("sword", "Sword", EquipSlot.WEAPON, 9, 0, mapOf(StatType.STR to 1), "Pedang satu tangan."),
        GearBase("greatsword", "Greatsword", EquipSlot.WEAPON, 14, 0, mapOf(StatType.STR to 2), "Pedang besar dua tangan; tangan kiri tidak bisa dipakai."),
        GearBase("dagger", "Dagger", EquipSlot.WEAPON, 8, 0, mapOf(StatType.AGI to 1, StatType.DEX to 1), "Belati cepat untuk assassin."),
        GearBase("staff", "Staff", EquipSlot.WEAPON, 6, 0, mapOf(StatType.INT to 2), "Tongkat penyalur sihir."),
        GearBase("bow", "Bow", EquipSlot.WEAPON, 8, 0, mapOf(StatType.DEX to 2), "Busur jarak jauh."),
        GearBase("axe", "Axe", EquipSlot.WEAPON, 10, 0, mapOf(StatType.STR to 2), "Kapak berat untuk Swordsman & Knight."),
        GearBase("mace", "Mace", EquipSlot.WEAPON, 8, 1, mapOf(StatType.VIT to 1, StatType.INT to 1), "Gada untuk Knight & Cleric."),
        GearBase("orb", "Orb", EquipSlot.SHIELD, 0, 2, mapOf(StatType.INT to 2), "Orb penguat sihir (Mage & Cleric)."),
        GearBase("quiver", "Quiver", EquipSlot.SHIELD, 0, 1, mapOf(StatType.DEX to 2), "Tabung panah (Archer)."),
        GearBase("robe", "Robe", EquipSlot.ARMOR, 0, 4, mapOf(StatType.INT to 2), "Jubah penyihir (Mage & Cleric)."),
        GearBase("vest", "Vest", EquipSlot.ARMOR, 0, 5, mapOf(StatType.AGI to 1, StatType.DEX to 1), "Zirah ringan (Assassin & Archer)."),
        GearBase("helm", "Helm", EquipSlot.HEAD, 0, 3, mapOf(StatType.VIT to 1), "Pelindung kepala."),
        GearBase("armor", "Armor", EquipSlot.ARMOR, 0, 6, mapOf(StatType.VIT to 1), "Zirah badan."),
        GearBase("shield", "Shield", EquipSlot.SHIELD, 0, 5, mapOf(StatType.VIT to 1), "Perisai penahan serangan."),
        GearBase("ring", "Ring", EquipSlot.ACCESSORY, 0, 0, mapOf(StatType.LUK to 2, StatType.INT to 1), "Cincin bertuah."),
        GearBase("amulet", "Amulet", EquipSlot.ACCESSORY, 0, 1, mapOf(StatType.VIT to 1, StatType.INT to 2), "Kalung pelindung jiwa."),
        GearBase("earring", "Earring", EquipSlot.ACCESSORY, 0, 0, mapOf(StatType.DEX to 2, StatType.LUK to 1), "Anting penajam indra."),
        GearBase("pauldron", "Pauldron", EquipSlot.PAULDRON, 0, 3, mapOf(StatType.VIT to 1), "Pelindung bahu."),
        GearBase("gloves", "Gloves", EquipSlot.GLOVES, 1, 2, mapOf(StatType.DEX to 1), "Pelindung tangan."),
        GearBase("boots", "Boots", EquipSlot.BOOTS, 0, 2, mapOf(StatType.AGI to 2), "Sepatu perjalanan."),
    )

    private val goldMult = mapOf(Rarity.COMMON to 1L, Rarity.RARE to 3L, Rarity.EPIC to 8L, Rarity.LEGENDARY to 20L)

    fun generate(): List<ItemDef> = all.flatMap { t ->
        val tierMult = 1f + (t.tier - 1) * 0.9f
        val bonusMult = 1f + (t.tier - 1) * 0.7f
        // tier 1-6: harga x4 tiap tier; di atasnya x2,2 supaya tetap terjangkau pemain LV 90+
        var basePrice = 150L * (1L shl (2 * (minOf(t.tier, 6) - 1)))
        repeat((t.tier - 6).coerceAtLeast(0)) { basePrice = basePrice * 22 / 10 }
        bases.flatMapIndexed { bi, b ->
            t.qualities.mapIndexed { qi, q ->
                val gold = goldMult[q]?.let { basePrice * it } ?: 0L
                val diamond = when (q) {
                    Rarity.MYTH -> 250L * t.tier
                    Rarity.GOD -> 1_200L * t.tier
                    else -> 0L
                }
                ItemDef(
                    id = "g${t.tier}_${b.key}_${q.name.lowercase()}",
                    name = "${q.label} ${GearNames.of(t.tier, qi, bi)} ${b.label}",
                    slot = b.slot,
                    rarity = q,
                    requiredLevel = t.level + qi * 2,
                    attack = (b.attack * tierMult * q.power).toInt(),
                    defense = (b.defense * tierMult * q.power).toInt(),
                    bonus = b.bonus.mapValues { (_, v) -> (v * bonusMult * q.power).toInt().coerceAtLeast(1) },
                    description = b.description + "\n" + GearNames.lore(t.tier, qi) + "\nMaterial ${t.material} (Tier ${t.tier}), kualitas ${q.label}.",
                    price = gold,
                    diamondPrice = diamond,
                    tier = t.tier,
                )
            }
        }
    }
}

enum class MountKind {
    PONY, HORSE, WOLF, GRIFFIN, DRAGON, PEGASUS, UNICORN, WYVERN;

    /** Bisa terbang di open world. */
    val flies: Boolean get() = this == GRIFFIN || this == DRAGON || this == PEGASUS || this == WYVERN
}

/** Tunggangan: menambah kecepatan gerak di field. Level tertinggi: Naga. */
@Immutable
data class MountDef(
    val id: String,
    val name: String,
    val kind: MountKind,
    val grade: Int,
    val requiredLevel: Int,
    val speedBonus: Float,
    val price: Long,
    val diamondPrice: Long,
    val description: String,
)

object Mounts {
    val all = listOf(
        MountDef("pony", "Kuda Poni", MountKind.PONY, 1, 1, 0.15f, 800, 0, "Tunggangan pemula yang jinak."),
        MountDef("warhorse", "Kuda Perang", MountKind.HORSE, 2, 5, 0.30f, 15_000, 0, "Kuda berzirah, tangguh di medan perang."),
        MountDef("shadowwolf", "Serigala Bayangan", MountKind.WOLF, 3, 12, 0.45f, 80_000, 0, "Serigala raksasa secepat angin malam."),
        MountDef("unicorn", "Unicorn Cahaya", MountKind.UNICORN, 3, 15, 0.52f, 120_000, 0, "Kuda putih bertanduk emas, cepat di darat."),
        MountDef("griffin", "Griffin Langit", MountKind.GRIFFIN, 4, 20, 0.60f, 0, 1_200, "Setengah elang, setengah singa."),
        MountDef("pegasus", "Pegasus Awan", MountKind.PEGASUS, 4, 22, 0.65f, 0, 1_800, "Kuda putih bersayap: bisa terbang."),
        MountDef("wyvern", "Wyvern Salju", MountKind.WYVERN, 5, 28, 0.78f, 0, 3_500, "Wyvern putih ramping: sayap jadi kaki depan, terbang jauh."),
        MountDef("dragon", "Naga Aincrad", MountKind.DRAGON, 5, 30, 0.85f, 0, 5_000, "Tunggangan tertinggi: naga bersayap."),
    ).distinctBy { it.id } // id wajib unik (dipakai sebagai key daftar)
        .sortedWith(compareBy({ it.grade }, { it.requiredLevel })) // dari tingkat terendah ke tertinggi
    private val byId = all.associateBy { it.id }
    fun get(id: String?): MountDef? = id?.let { byId[it] }
}

/** Buff aktif (ditampilkan di jendela status). */
@Immutable
data class BuffInfo(val name: String, val description: String, val color: Long)

/** Skill aktif di field; terbuka bertahap sesuai level. */
enum class SkillUnlock(val label: String, val level: Int, val description: String) {
    CLASS("Skill Class", 1, "Jurus khas class kamu."),
    FIRST_AID("Pulih", 1, "Pulihkan 25% HP."),
    WHIRL("Putar", 4, "Tebasan berputar mengenai musuh di sekitar."),
}

/** Model zirah dari id/nama item (item klasik, unik, dan gear bertingkat `g<tier>_armor_*`). */
fun ItemDef.armorKind(): ArmorKind {
    val k = (id + " " + name).lowercase()
    return when {
        listOf("coat", "cloak", "jubah", "mantel", "robe").any { it in k } -> ArmorKind.COAT
        listOf("leather", "kulit", "pelt", "vest").any { it in k } -> ArmorKind.LEATHER
        listOf("chain", "rantai").any { it in k } -> ArmorKind.CHAIN
        id.startsWith("g") && id.contains("_armor_") -> when (tier) { 1 -> ArmorKind.LEATHER; 2 -> ArmorKind.CHAIN; else -> ArmorKind.PLATE }
        else -> ArmorKind.PLATE
    }
}

fun ItemDef.helmKind(): HelmKind {
    val k = (id + " " + name).lowercase()
    return when {
        listOf("crown", "mahkota").any { it in k } -> HelmKind.CROWN
        listOf("circlet", "veil", "kerudung", "mask", "topeng", "tiara").any { it in k } -> HelmKind.CIRCLET
        listOf("hood", "tudung").any { it in k } -> HelmKind.HOOD
        else -> HelmKind.HELM
    }
}

@Immutable
/** Kapasitas tas: perlengkapan yang tidak dipakai + tumpukan barang masing-masing memakai 1 slot. */
object BagRules {
    const val BASE = 60
    const val STEP = 20
    /** Harga tiap tingkat (+20 slot), berurutan. */
    val COSTS = longArrayOf(
        20_000, 50_000, 100_000, 200_000, 350_000, 500_000, 750_000, 1_000_000,
        1_500_000, 2_000_000, 3_000_000, 4_000_000, 5_000_000, 7_500_000, 10_000_000,
    )
    val MAX_UP = COSTS.size
    const val FULL = "Tas penuh. Jual, buang, atau perluas tas dulu."
    fun cap(up: Int) = BASE + up.coerceIn(0, MAX_UP) * STEP
    /** Harga perluasan berikutnya (Gold); 0 = sudah maksimal. */
    fun cost(up: Int): Long = COSTS.getOrElse(up) { 0L }
}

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
    /** Progres quest utama Floor 1-3 yang sedang berjalan ([questIndex] < [QuestBook.LINE]). */
    val lineProgress: Int = 0,
    /** Kemajuan quest utama Floor 4, 5, dan 6 (jalur bercabang). */
    val tracks: Map<Int, TrackState> = emptyMap(),
    /** Simpanan lama yang sudah masuk Tambora sebelum lantai ditukar tetap boleh masuk. */
    val oldF6: Boolean = false,
    val ownedMounts: Set<String> = emptySet(),
    /** Tunggangan aktif (null = jalan kaki). */
    val mount: String? = null,
    /** Tingkat kelas 1..4 (naik kelas di NPC Guru Kelas). */
    val classRank: Int = 1,
    /** Cabang job tersimpan (nama [ClassBranch]); kosong = belum memilih. */
    val classBranchRaw: String = "",
    /** Gulungan skill yang sudah dipelajari (nama [ScrollSkill]). */
    val learnedScrolls: Set<String> = emptySet(),
    /** Skill kedua yang dipasang di tombol SKILL 2. */
    val secondSkill: String? = null,
    /** Progres Secret Job Black Knight (lihat [SecretClass]). */
    val secretStage: Int = 0,
    /** Kelas gabungan (hybrid) setelah bangkit sebagai Black Knight, termasuk kelas dasar. */
    val hybrid: List<CharClass> = emptyList(),
    /** Save lama dengan 3 kelas: boleh memilih ulang kelas kedua satu kali, gratis. */
    val hybridRepick: Boolean = false,
    /** Quest sampingan aktif: id → progres. */
    val sideQuests: Map<String, Int> = emptyMap(),
    /** Quest sampingan yang sudah selesai & dilaporkan. */
    val sideDone: Set<String> = emptySet(),
    /** Pet yang dimiliki: id → progres. */
    val pets: Map<String, PetProgress> = mapOf("pixie" to PetProgress()),
    /** Pet aktif yang ikut bertarung. */
    val activePet: String? = "pixie",
    /** Equipment pet yang dimiliki. */
    val petGearOwned: Set<String> = emptySet(),
    /** Kota yang sudah pernah dimasuki (nama WorldArea). Kota awal selalu terbuka. */
    val visitedCities: Set<String> = emptySet(),
    /** Save point terakhir (nama WorldArea kota/area field); login kembali muncul di altarnya. */
    val savePoint: String = "",
    /** Berapa kali tas diperluas (lihat [BagRules]). */
    val bagUp: Int = 0,
    /** Slot perlengkapan yang tampilannya disembunyikan (mis. helm), statusnya tetap berlaku. */
    val hiddenGear: Set<EquipSlot> = emptySet(),
    /** Bagian zirah 3D yang disembunyikan di luar slot perlengkapan (PAULDRON, GLOVES, CAPE). */
    val hiddenParts: Set<String> = emptySet(),
    /** Status dunia 3D (JSON milik Godot: penginapan, villa, barang titipan). */
    val w3dState: String = "",
    /** Equipment terpasang: id pet → id gear (maks 1 per slot). */
    val petGearEquip: Map<String, List<String>> = emptyMap(),
    /** Skill terpasang: id pet → id skill per slot ("" = kosong). */
    val petSkillEquip: Map<String, List<String>> = emptyMap(),
    /** Anggota party NPC yang disewa di Kedai Medang (id CompanionDef, maks 3). */
    val companions: List<String> = emptyList(),
    /** Kontrak sewa anggota party: id -> habis (epoch ms). */
    val companionUntil: Map<String, Long> = emptyMap(),
    /** Pengawal yang dibeli (kontrak tetap, tidak pernah habis). */
    val ownedCompanions: Set<String> = emptySet(),
    /** Tingkat perlengkapan anggota party: id -> [senjata, zirah, jimat]. */
    val companionGear: Map<String, List<Int>> = emptyMap(),
    /** Berkat Kerajaan Wilwatikta aktif sampai (epoch ms) & hari klaim terakhir (epoch day). */
    val royalUntil: Long = 0L,
    val royalDay: Long = -1L,
    /** Berkat Kuil Cahaya aktif sampai (epoch ms). */
    val templeUntil: Long = 0L,
    /** Hari terakhir surat harian Kurir Pip diambil (epoch day). */
    val mailDay: Long = -1L,
    /** Level skill di pohon skill: id simpul -> level (lihat [SkillTree]). */
    val skillTree: Map<String, Int> = emptyMap(),
    /** Tingkat Space Ring yang dipakai (0 = belum punya), id barang di dalamnya, dan tempat simpan utama. */
    val ringTier: Int = 0,
    val ringIds: Set<String> = emptySet(),
    val storeInRing: Boolean = false,
    /** Level enhance perlengkapan: id barang -> 1..10 (lihat [Forge]). */
    val enhance: Map<String, Int> = emptyMap(),
    val work: WorkState = WorkState(),
) {
    fun plusOf(id: String): Int = enhance[id] ?: 0
    /** Anggota party yang kontraknya masih berlaku (dibeli, atau sewa belum habis). */
    fun activeCompanions(now: Long = System.currentTimeMillis()): List<String> =
        companions.filter { it in ownedCompanions || (companionUntil[it] ?: Long.MAX_VALUE) > now }

    fun gearOf(id: String): List<Int> = companionGear[id] ?: listOf(0, 0, 0)

    /** Pengali EXP dari berkat kota yang masih aktif. */
    fun blessingExpMul(now: Long = System.currentTimeMillis()): Float =
        1f + (if (royalUntil > now) 0.05f else 0f) + (if (templeUntil > now) 0.10f else 0f)

    val petDef: PetDef? get() = Pets.get(activePet)?.takeIf { it.id in pets }
    val petProgress: PetProgress? get() = activePet?.let { pets[it] }
    fun petGearOf(petId: String?): List<PetGear> = petGearEquip[petId].orEmpty().mapNotNull { PetGears.get(it) }
    /** Serangan pet total (dasar + equipment). */
    fun petSkillsOf(def: PetDef, p: PetProgress): List<String> = PetSkills.equipped(def.kind, p.level, petSkillEquip[def.id])

    fun petAttackOf(def: PetDef, p: PetProgress): Int = Pets.attackOf(def, p) + petGearOf(def.id).sumOf { it.attack }
    /** Buff atribut pet total (dasar + equipment). */
    fun petBuffOf(def: PetDef, p: PetProgress): Int = Pets.buffOf(def, p) + petGearOf(def.id).sumOf { it.buff }

    /** Semua quest berjalan (utama + sampingan), maksimal [SideQuests.MAX_ACTIVE]. */
    val activeQuests: List<ActiveQuest>
        get() = buildList {
            addAll(mainQuests)
            sideQuests.forEach { (id, p) -> SideQuests.get(id)?.let { add(ActiveQuest(it, p, main = false)) } }
        }

    val isSecretClass: Boolean get() = secretStage >= SecretClass.STAGE_AWAKENED && hybrid.isNotEmpty()

    /** Nama kelas sesuai tingkat, mis. Knight → Paladin; Secret Job → Black Knight - Hybrid A + B. */
    val className: String
        get() = if (isSecretClass) "Black Knight - $hybridLabel" else rankName

    /** "Hybrid Archmage + Knight": kelas dasar dengan nama rank terakhirnya, kelas kedua pada rank yang sama. */
    val hybridLabel: String get() = "Hybrid " + hybrid.joinToString(" + ") { if (it == charClass) rankName else ClassRanks.name(it, classRank) }

    /** Nama kelas pendek untuk HUD: Black Knight setelah bangkit, selain itu nama rank. */
    val jobName: String get() = if (isSecretClass) "Black Knight" else rankName

    /** Cabang yang dipilih untuk kelas ini (boleh dipilih sebelum rank 2). */
    val chosenBranch: ClassBranch? get() = ClassBranch.get(classBranchRaw)?.takeIf { it.cls == charClass }

    /** Cabang aktif: hanya berlaku mulai rank 2. Data lama tanpa pilihan = cabang pertama. */
    val branch: ClassBranch? get() = if (classRank >= 2) chosenBranch ?: ClassBranch.of(charClass).first() else null

    /** Nama rank sesuai cabang, mis. Knight → Paladin / Guardian. */
    val rankName: String get() = branch?.names?.getOrNull(classRank - 2) ?: ClassRanks.name(charClass, classRank)

    fun hasBranch(b: ClassBranch) = branch == b

    val secondSkillDef: ScrollSkill? get() = scrollSlots.firstOrNull()
    /** 4 slot skill gulungan (null = kosong). Disimpan "A,B,C,D" di [secondSkill]. */
    val scrollSlots: List<ScrollSkill?> get() = skillSlots.take(4)

    /** Semua slot skill dunia 3D: [SKILL_GROUPS] kelompok berisi 4 slot; kelompok pertama = [scrollSlots]. */
    val skillSlots: List<ScrollSkill?> get() {
        val ids = secondSkill.orEmpty().split(",")
        return List(SKILL_SLOTS) { i -> ScrollSkill.get(ids.getOrNull(i))?.takeIf { if (it.isJob) it.jobUsable(this) else it.name in learnedScrolls } }
    }

    /** Skill job class ini (semua rank; yang terkunci tetap terdaftar). */
    val jobSkills: List<ScrollSkill> get() = ScrollSkill.entries.filter { (it.cls == charClass || (isSecretClass && it.cls != null && it.cls in hybrid)) && (it.branch == null || it.branch == (chosenBranch ?: branch)) }

    /** Skill dasar class yang berkembang tiap rank (mis. "Sonic Slash III"). */
    val basicSkillName: String get() = charClass.skillName + listOf("", " II", " III", " IV").getOrElse(classRank - 1) { "" }

    private fun hasClass(c: CharClass) = charClass == c || (isSecretClass && c in hybrid)

    val mountDef: MountDef? get() = Mounts.get(mount)

    /** Kapasitas tas: 60 slot, ditambah 20 slot tiap perluasan (lihat [BagRules]). */
    val bagCapacity: Int get() = BagRules.cap(bagUp)

    /** Slot terpakai: perlengkapan yang tidak dipakai + tumpukan barang. */
    val bagUsed: Int get() = storedIds.count { it !in ringIds }

    /** Semua barang yang memakan tempat (perlengkapan yang tidak dipakai + tumpukan barang). */
    private val storedIds: List<String> get() = equipped.values.toSet().let { worn -> ownedItems.distinct().filter { it !in worn } } + bag.filter { it.value > 0 }.keys

    val ringCapacity: Int get() = SpaceRings.cap(ringTier, bagUp)
    val ringUsed: Int get() = if (ringTier <= 0) 0 else storedIds.count { it in ringIds }

    /** Cukup tempat untuk hadiah ini? Tumpukan yang sudah ada tidak memakan slot baru. */
    fun roomFor(items: Collection<String>, goods: Collection<String>): Boolean {
        val need = items.distinct().count { it !in ownedItems } + goods.distinct().count { (bag[it] ?: 0) <= 0 }
        return need == 0 || need <= (bagCapacity - bagUsed).coerceAtLeast(0) + (ringCapacity - ringUsed).coerceAtLeast(0)
    }

    /** Tab tas yang terbuka (24 slot per tab). */
    val bagTabs: Int get() = (bagCapacity + 23) / 24

    /** Slot buff yang bisa aktif bersamaan. */
    val buffSlots: Int get() = (2 + level / 10).coerceAtMost(8)

    val questReady: Boolean get() = mainQuests.any { it.ready }

    fun skillUnlocked(skill: SkillUnlock): Boolean = level >= skill.level

    /** Buff aktif: pasif ras/class, tunggangan, berkah harian. */
    val buffs: List<BuffInfo>
        get() = buildList {
            add(BuffInfo(race.label, race.passive, 0xFF81C784))
            if (isSecretClass) add(BuffInfo("Black Knight", "$hybridLabel · semua atribut +${SecretClass.STAT_BONUS}, ATK/DEF +10%, duel +${(SecretClass.duel(level) * 100).toInt()}%, butuh EXP 2x lebih banyak untuk naik level", 0xFFB388FF))
            add(BuffInfo(rankName, if (classRank > 1) ClassRanks.perk(charClass, classRank) else charClass.description, 0xFF64B5F6))
            branch?.let { b -> add(BuffInfo("${b.role.label} · ${b.names.first()}", b.passive, b.color)) }
            mountDef?.let { add(BuffInfo(it.name, "Kecepatan +${(it.speedBonus * 100).toInt()}%", 0xFFFFB74D)) }
            petDef?.let { d -> val p = petProgress ?: PetProgress(); add(BuffInfo("Pet: ${Pets.nameOf(d, p)}", "${d.buffStat.name} +${petBuffOf(d, p)} · ATK pet ${petAttackOf(d, p)}", d.quality.color)) }
            if (dailyBonusClaimedToday) add(BuffInfo("Berkah Harian", "Bonus login hari ini sudah diklaim", 0xFFFFF176))
        }.take(buffSlots)

    val currentQuest: QuestDef? get() = currentMain?.def
    val questProgress: Int get() = currentMain?.progress ?: 0

    private val currentMain: ActiveQuest? get() = mainQuests.let { l -> l.firstOrNull { it.ready } ?: l.firstOrNull() }

    /** Semua quest utama yang berjalan. Setelah Floor 3 bisa dua sekaligus: Floor 4 dan Floor 5. */
    val mainQuests: List<ActiveQuest>
        get() = if (questIndex < QuestBook.LINE) listOfNotNull(QuestBook.get(questIndex)?.let { ActiveQuest(it, lineProgress, main = true) })
        else QuestBook.openTracks(questIndex, tracks, oldF6).mapNotNull { f ->
            val t = tracks[f] ?: TrackState()
            QuestBook.track(f).getOrNull(t.done)?.let { ActiveQuest(it, t.progress, main = true) }
        }

    /** Seluruh quest utama lantai [n] sudah selesai? */
    fun floorDone(n: Int): Boolean = when (n) {
        1 -> questIndex >= 8
        2 -> questIndex >= 14
        3 -> questIndex >= QuestBook.LINE
        4, 5, 6 -> (tracks[n]?.done ?: 0) >= QuestBook.track(n).size
        else -> false
    }

    /** Floor 6 (kota yang hilang) terbuka setelah Floor 4 dan Floor 5 selesai. */
    val floor6Open: Boolean get() = questIndex >= QuestBook.LINE && (oldF6 || (floorDone(4) && floorDone(5)))

    /** Kunci Lantai yang sudah didapat dari pemimpin kerajaan (misi terbuka setelah Floor 6 selesai). */
    val floorKeys: Set<Int> get() = (1..KEYS_NEEDED).filter { "key_$it" in sideDone }.toSet()

    val race: Race get() = look.race
    val charClass: CharClass get() = look.charClass

    val expToNext: Long get() = expForLevel(level) * expMul

    /** Black Knight butuh EXP 2x lipat untuk naik level. */
    val expMul: Int get() = if (isSecretClass) SecretClass.EXP_MUL else 1

    val expFraction: Float get() = if (level >= MAX_LEVEL) 1f else (exp.toFloat() / expToNext.toFloat()).coerceIn(0f, 1f)

    /** Tingkat level di atas LV 100: Ascended, Mythic, God Tier (LV 200). */
    /** God Tier (job puncak) baru terbuka setelah semua misi utama Floor 7 selesai; sebelum itu LV 200 tetap Mythic. */
    val godTierUnlocked: Boolean get() = Fragment.complete(this) && LevelTier.F7_MAIN_DONE in 1..questIndex

    val levelTier: LevelTier get() = LevelTier.of(level).let { if (it == LevelTier.GOD && !godTierUnlocked) LevelTier.MYTHIC else it }

    /** Teks EXP untuk bar di level maksimal. */
    val expLabel: String get() = when {
        level < MAX_LEVEL -> "$exp / $expToNext"
        godTierUnlocked -> "MAX · GOD TIER"
        else -> "MAX · God Tier: selesaikan misi utama F7"
    }

    /** Jumlah nilai semua perlengkapan yang dipakai; pedang di tangan kiri dihitung separuh. */
    private fun gearSum(f: (ItemDef) -> Int): Int = equipped.entries.sumOf { (s, id) ->
        val i = ItemCatalog.get(id)?.plus(plusOf(id))
        if (i == null) 0 else if (s == EquipSlot.SHIELD && i.slot == EquipSlot.WEAPON) f(i) / 2 else f(i)
    }

    val equippedItems: List<ItemDef> get() = equipped.values.mapNotNull { ItemCatalog.get(it) }

    /** Tampilan avatar untuk digambar: baju dasar + zirah/helm/sepatu yang sedang dipakai. */
    val displayLook: AvatarLook get() {
        val armor = ItemCatalog.get(equipped[EquipSlot.ARMOR] ?: "")
        val helm = ItemCatalog.get(equipped[EquipSlot.HEAD] ?: "")
        val boots = ItemCatalog.get(equipped[EquipSlot.BOOTS] ?: "")
        return look.copy(
            armor = armor?.armorKind() ?: ArmorKind.NONE,
            armorTier = armor?.rarity?.ordinal ?: 0,
            helm = if (EquipSlot.HEAD in hiddenGear) HelmKind.NONE else helm?.helmKind() ?: HelmKind.NONE,
            helmTier = helm?.rarity?.ordinal ?: 0,
            bootsTier = boots?.rarity?.ordinal ?: -1,
            dualWield = ItemCatalog.get(equipped[EquipSlot.SHIELD] ?: "")?.slot == EquipSlot.WEAPON,
            shieldOn = EquipSlot.SHIELD !in hiddenGear && ItemCatalog.get(equipped[EquipSlot.SHIELD] ?: "")?.let { it.slot == EquipSlot.SHIELD && it.offhandKind() == OffhandKind.SHIELD } == true,
        )
    }

    /** Akun Game Master: semua statistik ×[GM_POWER]. */
    val isGm: Boolean get() = name.trim().equals(GM_NAME, ignoreCase = true)
    val gmMul: Int get() = if (isGm) GM_POWER else 1

    /** Bonus dari equipment + ras + class (bisa negatif); untuk akun GM termasuk tambahan GM. */
    fun bonusOf(stat: StatType): Int = rawBonusOf(stat) + (gmMul - 1) * rawTotalOf(stat)

    private fun rawBonusOf(stat: StatType): Int =
        gearSum { it.bonus[stat] ?: 0 } + (race.bonus[stat] ?: 0) + (charClass.bonus[stat] ?: 0) + ClassRanks.statBonus(classRank) + passive(PassiveKind.valueOf(stat.name)).toInt() +
            (if (isSecretClass) hybrid.filter { it != charClass }.sumOf { it.bonus[stat] ?: 0 } + SecretClass.STAT_BONUS else 0) +
            (petDef?.takeIf { it.buffStat == stat }?.let { d -> petBuffOf(d, petProgress ?: PetProgress()) } ?: 0)

    /** Bonus skill pasif dari pohon skill. */
    fun passive(k: PassiveKind): Float = SkillTree.bonus(this, k)

    /** Nilai atribut sebelum pengali GM (dasar rumus ATK/DEF/HP/MP agar tidak terkali dua kali). */
    fun rawTotalOf(stat: StatType): Int = ((baseStats[stat] ?: 0) + rawBonusOf(stat)).coerceAtLeast(1)

    fun totalOf(stat: StatType): Int = rawTotalOf(stat) * gmMul

    val attack: Int
        get() {
            val raw = rawTotalOf(StatType.STR) * 2 + rawTotalOf(StatType.DEX) + gearSum { it.attack }
            val boosted = raw * ClassRanks.powerMultiplier(classRank) * (if (isSecretClass) SecretClass.POWER else 1f) * levelTier.power * (1f + passive(PassiveKind.ATK))
            return (if (race == Race.DEMON) (boosted * 1.1f).toInt() else boosted.toInt()) * gmMul
        }

    /** Dunia 3D: pengali linier ATK/DEF/HP. ATK = (dasar tanpa perlengkapan + Σ kontribusi item) × pengali. */
    val atkMul: Float
        get() = ClassRanks.powerMultiplier(classRank) * (if (isSecretClass) SecretClass.POWER else 1f) * levelTier.power * (if (race == Race.DEMON) 1.1f else 1f) * (1f + passive(PassiveKind.ATK)) * gmMul
    /** Serangan sihir per poin INT: Mage 2, Cleric 1, kelas lain 0 (Black Knight ikut kelas gabungannya). */
    val magicPerInt: Int get() = if (hasClass(CharClass.MAGE)) 2 else if (hasClass(CharClass.CLERIC)) 1 else 0

    /** Serangan di dunia 3D: ATK ditambah serangan sihir dari INT. */
    val attack3d: Int get() = attack + (rawTotalOf(StatType.INT) * magicPerInt * atkMul).toInt()

    /** Pengali MP maksimal. */
    val mpMul: Float get() = (if (race == Race.ELF) 1.15f else 1f) * (if (hasClass(CharClass.MAGE)) 1.2f else 1f) * levelTier.power * (1f + passive(PassiveKind.MP)) * gmMul

    val defMul: Float
        get() = (if (race == Race.DWARF) 1.1f else 1f) * (if (hasClass(CharClass.KNIGHT)) 1.15f else 1f) * (if (branch == ClassBranch.GUARDIAN) 1.2f else 1f) *
            ClassRanks.powerMultiplier(classRank) * (if (isSecretClass) SecretClass.POWER else 1f) * levelTier.power * (1f + passive(PassiveKind.DEF)) * gmMul
    val hpMul: Float get() = levelTier.power * (1f + passive(PassiveKind.HP)) * gmMul

    val defense: Int
        get() {
            var raw = (rawTotalOf(StatType.VIT) + rawTotalOf(StatType.AGI) / 2 + gearSum { it.defense }).toFloat()
            if (race == Race.DWARF) raw *= 1.1f
            if (hasClass(CharClass.KNIGHT)) raw *= 1.15f
            if (branch == ClassBranch.GUARDIAN) raw *= 1.2f
            raw *= ClassRanks.powerMultiplier(classRank) * (if (isSecretClass) SecretClass.POWER else 1f) * levelTier.power * (1f + passive(PassiveKind.DEF))
            return raw.toInt() * gmMul
        }

    val maxHp: Int get() = ((100 + levelGrowth(level) * 20 + rawTotalOf(StatType.VIT) * 10) * levelTier.power * (1f + passive(PassiveKind.HP))).toInt() * gmMul

    /** Pengali kekuatan skill dari level: LV 150 ×1,5, LV 200 ×2. */
    val skillPower: Float get() = when {
        level >= 200 -> 2f
        level >= 150 -> 1.5f
        else -> 1f
    }

    val maxMp: Int
        get() {
            var raw = (30 + levelGrowth(level) * 5 + rawTotalOf(StatType.INT) * 6).toFloat()
            if (race == Race.ELF) raw *= 1.15f
            if (hasClass(CharClass.MAGE)) raw *= 1.2f
            return (raw * levelTier.power * (1f + passive(PassiveKind.MP))).toInt() * gmMul
        }

    fun ownedFor(slot: EquipSlot): List<ItemDef> = ownedItems.mapNotNull { ItemCatalog.get(it) }.filter { it.slot == slot }

    companion object {
        const val MAX_LEVEL = 200
        const val SKILL_GROUPS = 6
        const val SKILL_SLOTS = SKILL_GROUPS * 4
        /** Nama akun Game Master dan pengali statistiknya. */
        const val GM_NAME = "Darkrotto"
        const val GM_POWER = 3
        const val POINTS_PER_LEVEL = 3

        /** Gold untuk membagi ulang semua poin atribut. */
        fun resetCost(level: Int): Long = level * 200L

        /** Mulai LV 100 (tier Ascended) setiap kenaikan level memberi 2× lipat (HP, MP, stat point). */
        const val DOUBLE_GROWTH_LEVEL = 100

        /** Jumlah "kenaikan level" untuk rumus HP/MP: level di atas 100 dihitung 2×. */
        fun levelGrowth(level: Int): Int =
            (level.coerceAtMost(DOUBLE_GROWTH_LEVEL) - 1) + 2 * (level - DOUBLE_GROWTH_LEVEL).coerceAtLeast(0)

        /** Jumlah Kunci Lantai untuk membuka Floor 7. */
        const val KEYS_NEEDED = 6

        /** Stat point saat naik ke [newLevel]. */
        fun pointsFor(newLevel: Int): Int = if (newLevel > DOUBLE_GROWTH_LEVEL) POINTS_PER_LEVEL * 2 else POINTS_PER_LEVEL

        /** Total stat point dari naik level sampai [level]. */
        fun pointsUpTo(level: Int): Int = (2..level).sumOf { pointsFor(it) }

        /**
         * EXP yang dibutuhkan untuk naik dari [level] ke level berikutnya.
         * Di atas LV 100 kurvanya makin curam (LV 199 ≈ 3,5× rumus dasar).
         */
        fun expForLevel(level: Int): Long {
            val base = 100.0 * level.toDouble().pow(1.5)
            val steep = if (level >= 100) 1.0 + (level - 99) / 40.0 else 1.0
            return (base * steep).roundToInt().toLong()
        }
    }
}

/** Tingkat level setelah LV 100. [power] mengalikan ATK, DEF, HP dan MP. */
enum class LevelTier(val label: String, val minLevel: Int, val power: Float, val color: Long) {
    NORMAL("", 1, 1f, 0xFFFFFFFF),
    ASCENDED("Ascended", 100, 1.05f, 0xFF80DEEA),
    MYTHIC("Mythic", 150, 1.12f, 0xFFCE93D8),
    GOD("God Tier", 200, 1.25f, 0xFFFFD54F);

    companion object {
        /** Jumlah misi utama sampai akhir Floor 7. 0 = Floor 7 belum dibuat, God Tier belum bisa terbuka. */
        const val F7_MAIN_DONE = 0

        fun of(level: Int): LevelTier = entries.last { level >= it.minLevel }
    }
}

/** Nilai satu poin atribut untuk karakter ini, dipakai saat membandingkan perlengkapan dan Optimize. */
fun CharacterState.statWeight(stat: StatType): Double = when (stat) {
    StatType.STR -> 4.0
    StatType.VIT -> 4.0
    StatType.DEX -> 3.0
    StatType.AGI -> 2.0
    StatType.INT -> 0.5 + 2.0 * magicPerInt
    StatType.LUK -> 1.0
}

/** Skor kekuatan item untuk [c]: ATK dan DEF x2, bonus atribut sesuai gunanya bagi kelas itu. */
fun ItemDef.scoreFor(c: CharacterState): Int = plus(c.plusOf(id)).rawScore(c)

private fun ItemDef.rawScore(c: CharacterState): Int = (attack * 2 + defense * 2 + bonus.entries.sumOf { (st, v) -> c.statWeight(st) * v }).roundToInt()

/** Item terbaik per slot yang sudah dimiliki dan levelnya cukup. */
fun CharacterState.bestLoadout(): Map<EquipSlot, ItemDef> {
    val best = EquipSlot.entries.mapNotNull { slot ->
        ownedFor(slot).filter { it.requiredLevel <= level && canUse(it) }.maxByOrNull { it.scoreFor(this) }?.let { slot to it }
    }.toMap()
    // kedua tangan dinilai bersama: pedang besar sendirian, atau senjata satu tangan + tangan kiri
    val rings = ownedFor(EquipSlot.RING).filter { it.requiredLevel <= level && canUse(it) }.sortedByDescending { it.scoreFor(this) }.take(2)
    val ringSet = listOf(EquipSlot.RING, EquipSlot.RING2).zip(rings).toMap()
    val arms = ownedFor(EquipSlot.WEAPON).filter { it.requiredLevel <= level && canUse(it) }
    val left = best[EquipSlot.SHIELD]
    val pair = arms.map { w ->
        val sword = arms.filter { Hands.left(it, w, gearClasses()) == Hands.Block.NONE }.maxByOrNull { it.scoreFor(this) }
        val l = when {
            w.twoHanded() -> null
            sword != null && sword.scoreFor(this) / 2 > (left?.scoreFor(this) ?: -1) -> sword
            else -> left
        }
        Triple(w, l, w.scoreFor(this) + (l?.let { if (it.slot == EquipSlot.WEAPON) it.scoreFor(this) / 2 else it.scoreFor(this) } ?: 0))
    }.maxByOrNull { it.third } ?: return best + ringSet
    return best - EquipSlot.SHIELD + (EquipSlot.WEAPON to pair.first) + listOfNotNull(pair.second?.let { EquipSlot.SHIELD to it }) + ringSet
}
