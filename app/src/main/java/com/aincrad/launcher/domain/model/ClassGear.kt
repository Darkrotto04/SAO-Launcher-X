package com.aincrad.launcher.domain.model

/**
 * Batasan equipment per job. Senjata, tangan kedua (perisai/orb/tabung panah) dan zirah hanya bisa
 * dipakai job tertentu; helm, aksesori dan sepatu bebas untuk semua job.
 * Jenis ditebak dari id/nama item (item klasik, unik, dan gear bertingkat `g<tier>_<base>_*`).
 */
enum class WeaponKind { SWORD, AXE, MACE, DAGGER, WHIP, STAFF, BOW }
enum class OffhandKind { SHIELD, ORB, QUIVER }
enum class ArmorWeight { ROBE, LIGHT, MEDIUM, HEAVY }

/** Gear bertingkat ditebak dari id saja: nama dirinya ("Nagapuspa") bisa kebetulan memuat kata kunci jenis lain. */
private fun ItemDef.key() = (if (tier > 0) id else "$id $name").lowercase()

fun ItemDef.weaponKind(): WeaponKind {
    HiddenClass.ofItem(id)?.let { return when (it) { HiddenClass.CHRONO -> WeaponKind.BOW; HiddenClass.WEAVER -> WeaponKind.STAFF; HiddenClass.NIGHTFALL -> WeaponKind.DAGGER; else -> WeaponKind.SWORD } }
    val k = key()
    return when {
        listOf("bow", "busur", "crossbow").any { it in k } -> WeaponKind.BOW
        listOf("dagger", "belati", "knife", "pisau", "fang", "taring", "kunai").any { it in k } -> WeaponKind.DAGGER
        listOf("staff", "rod", "tongkat", "wand", "scepter").any { it in k } -> WeaponKind.STAFF
        listOf("axe", "kapak", "cleaver", "golok", "pick", "beliung").any { it in k } -> WeaponKind.AXE
        listOf("mace", "hammer", "palu", "gada", "flail").any { it in k } -> WeaponKind.MACE
        listOf("whip", "cambuk").any { it in k } -> WeaponKind.WHIP
        else -> WeaponKind.SWORD
    }
}

fun ItemDef.offhandKind(): OffhandKind {
    val k = key()
    return when {
        listOf("orb", "core", "inti", "tome", "grimoire", "buku").any { it in k } -> OffhandKind.ORB
        listOf("quiver", "tabung").any { it in k } -> OffhandKind.QUIVER
        else -> OffhandKind.SHIELD
    }
}

fun ItemDef.armorWeight(): ArmorWeight {
    val k = key()
    return when {
        listOf("robe", "jubah", "gown").any { it in k } -> ArmorWeight.ROBE
        listOf("leather", "kulit", "pelt", "vest", "coat", "cloak", "mantel").any { it in k } -> ArmorWeight.LIGHT
        listOf("chain", "rantai", "mail").any { it in k } -> ArmorWeight.MEDIUM
        id.startsWith("g") && id.contains("_armor_") -> when (tier) { 1 -> ArmorWeight.LIGHT; 2 -> ArmorWeight.MEDIUM; else -> ArmorWeight.HEAVY }
        else -> ArmorWeight.HEAVY
    }
}

/** Pedang besar: dipegang dua tangan, jadi tangan kiri tidak bisa memegang apa pun. */
fun ItemDef.twoHanded(): Boolean = HiddenClass.ofItem(id)?.twoHanded ?: isGreatsword()

private fun ItemDef.isGreatsword(): Boolean = slot == EquipSlot.WEAPON && weaponKind() == WeaponKind.SWORD &&
    listOf("greatsword", "claymore", "pedang besar").any { it in key() }

/** Pedang satu tangan bisa juga dipegang tangan kiri (pedang ganda Swordsman). */
fun ItemDef.offhandSword(): Boolean = HiddenClass.ofItem(id) == null && slot == EquipSlot.WEAPON && weaponKind() == WeaponKind.SWORD && !twoHanded()

/** Aturan isi kedua tangan. Tangan kiri = [EquipSlot.SHIELD]; pedang di sana memberi separuh ATK dan bonusnya. */
object Hands {
    enum class Block { NONE, TWO_HANDED, NOT_SWORDSMAN, NEED_SWORD, SAME }

    /** Boleh tidaknya [item] masuk tangan kiri selagi tangan kanan memegang [main]. */
    fun left(item: ItemDef, main: ItemDef?, classes: Collection<CharClass>): Block = when {
        main?.twoHanded() == true -> Block.TWO_HANDED
        item.slot == EquipSlot.SHIELD -> Block.NONE
        CharClass.SWORDSMAN !in classes || !item.offhandSword() -> Block.NOT_SWORDSMAN
        main?.offhandSword() != true -> Block.NEED_SWORD
        main.id == item.id -> Block.SAME
        else -> Block.NONE
    }

    /** Kosongkan tangan kiri bila isinya tidak cocok lagi dengan senjata utama. */
    fun fix(eq: Map<EquipSlot, String>, classes: Collection<CharClass>): Map<EquipSlot, String> {
        val l = ItemCatalog.get(eq[EquipSlot.SHIELD] ?: "") ?: return eq
        return if (left(l, ItemCatalog.get(eq[EquipSlot.WEAPON] ?: ""), classes) == Block.NONE) eq else eq - EquipSlot.SHIELD
    }
}

/** Gambar ikon menurut tipe barang; berkasnya `eq_*` dibuat oleh tools/equip_art.py. */
fun ItemDef.iconKey(): String {
    HiddenClass.ofItem(id)?.let { return "eq_sig_" + it.name.lowercase() }
    val k = key()
    fun has(vararg w: String) = w.any { it in k }
    return "eq_" + when (slot) {
        EquipSlot.WEAPON -> when (weaponKind()) {
            WeaponKind.SWORD -> when {
                has("rapier", "estoc", "needle", "jarum", "sting", "sengat") -> "rapier"
                has("greatsword", "claymore", "pedang besar") -> "greatsword"
                else -> "sword"
            }
            WeaponKind.AXE -> "axe"
            WeaponKind.MACE -> if (has("hammer", "palu")) "hammer" else "mace"
            WeaponKind.DAGGER -> "dagger"
            WeaponKind.WHIP -> "whip"
            WeaponKind.STAFF -> if (has("wand", "rod", "scepter")) "wand" else "staff"
            WeaponKind.BOW -> "bow"
        }
        EquipSlot.SHIELD -> when (offhandKind()) {
            OffhandKind.ORB -> if (has("tome", "grimoire", "buku")) "tome" else "orb"
            OffhandKind.QUIVER -> "quiver"
            OffhandKind.SHIELD -> if (has("buckler")) "buckler" else "shield"
        }
        EquipSlot.ARMOR -> when (armorWeight()) {
            ArmorWeight.ROBE -> "robe"
            ArmorWeight.LIGHT -> if (has("coat", "cloak", "mantel") && !has("leather", "kulit")) "coat" else "leather"
            ArmorWeight.MEDIUM -> "chain"
            ArmorWeight.HEAVY -> "plate"
        }
        EquipSlot.HEAD -> when {
            has("mask", "topeng") -> "mask"
            else -> when (helmKind()) {
                HelmKind.CROWN -> "crown"
                HelmKind.CIRCLET -> "circlet"
                HelmKind.HOOD -> "hood"
                else -> "helm"
            }
        }
        EquipSlot.BOOTS -> if (has("greaves", "iron", "besi", "obsidian", "steel", "baja", "blackreef") || (id.startsWith("g") && tier >= 2)) "greaves" else "boots"
        EquipSlot.PAULDRON -> "pauldron"
        EquipSlot.GLOVES -> "gauntlet"
        EquipSlot.EARRING -> "earring"
        EquipSlot.RING, EquipSlot.RING2 -> "ring"
        EquipSlot.WINGS -> "wing"
        EquipSlot.ACCESSORY -> when {
            has("earring", "anting") -> "earring"
            has("amulet", "pendant", "necklace", "kalung", "liontin") -> "necklace"
            has("belt", "sabuk") -> "belt"
            has("_key", "kunci") -> "key"
            has("wing", "sayap") -> "wing"
            has("charm") -> "charm"
            // sebelum "ring", karena "taring" memuat kata itu
            has("tusk", "fang", "taring", "horn", "tanduk", "claw", "cakar") -> "claw"
            has("ring", "cincin") -> "ring"
            else -> "charm"
        }
    }
}

private val CLOTH = setOf(CharClass.MAGE, CharClass.CLERIC)
private val LIGHT = setOf(CharClass.ASSASSIN, CharClass.ARCHER)

/** Helm, pelindung bahu, dan sarung tangan bertingkat dipakai semua job; nama dan gambarnya mengikuti job pemakai. */
private fun ItemDef.adapts() = tier > 0 && slot in setOf(EquipSlot.HEAD, EquipSlot.PAULDRON, EquipSlot.GLOVES)

fun ItemDef.nameFor(c: CharClass): String = if (!adapts()) name else name
    .replace("Helm", when (c) { CharClass.MAGE -> "Hat"; CharClass.CLERIC -> "Tiara"; CharClass.ASSASSIN -> "Hood"; CharClass.ARCHER -> "Bandana"; else -> "Helm" })
    .replace("Pauldron", if (c in CLOTH) "Mantle" else if (c in LIGHT) "Shoulder Guard" else "Pauldron")
    .replace("Gloves", if (c in CLOTH || c in LIGHT) "Gloves" else "Gauntlets")

fun ItemDef.iconFor(c: CharClass): String = when {
    slot == EquipSlot.HEAD && tier > 0 -> "eq_" + when (c) { CharClass.MAGE -> "hat"; CharClass.CLERIC -> "circlet"; CharClass.ASSASSIN -> "hood"; CharClass.ARCHER -> "bandana"; else -> "helm" }
    slot == EquipSlot.PAULDRON -> if (c in CLOTH || c in LIGHT) "eq_mantle" else "eq_pauldron"
    slot == EquipSlot.GLOVES -> if (c in CLOTH || c in LIGHT) "eq_gloves" else "eq_gauntlet"
    else -> iconKey()
}

/** Job yang boleh memakai item ini; kosong = semua job. */
fun ItemDef.allowedClasses(): Set<CharClass> = when (slot) {
    EquipSlot.WEAPON -> when (weaponKind()) {
        WeaponKind.SWORD -> setOf(CharClass.SWORDSMAN, CharClass.KNIGHT)
        WeaponKind.AXE -> setOf(CharClass.SWORDSMAN, CharClass.KNIGHT)
        WeaponKind.MACE -> setOf(CharClass.KNIGHT, CharClass.CLERIC)
        WeaponKind.DAGGER -> setOf(CharClass.ASSASSIN)
        WeaponKind.WHIP -> setOf(CharClass.ASSASSIN, CharClass.ARCHER)
        WeaponKind.STAFF -> setOf(CharClass.MAGE, CharClass.CLERIC)
        WeaponKind.BOW -> setOf(CharClass.ARCHER)
    }
    EquipSlot.SHIELD -> when (offhandKind()) {
        // Perisai hanya untuk Knight (cabang Guardian, atau sebelum memilih cabang)
        OffhandKind.SHIELD -> setOf(CharClass.KNIGHT)
        OffhandKind.ORB -> setOf(CharClass.MAGE, CharClass.CLERIC)
        OffhandKind.QUIVER -> setOf(CharClass.ARCHER)
    }
    EquipSlot.ARMOR -> when (armorWeight()) {
        ArmorWeight.ROBE -> setOf(CharClass.MAGE, CharClass.CLERIC)
        ArmorWeight.LIGHT -> setOf(CharClass.SWORDSMAN, CharClass.KNIGHT, CharClass.ASSASSIN, CharClass.ARCHER, CharClass.CLERIC)
        ArmorWeight.MEDIUM -> setOf(CharClass.SWORDSMAN, CharClass.KNIGHT, CharClass.ARCHER, CharClass.CLERIC)
        ArmorWeight.HEAVY -> setOf(CharClass.SWORDSMAN, CharClass.KNIGHT)
    }
    else -> emptySet()
}

/** [branch] = cabang job dasar (null = belum memilih). Perisai: Knight cabang Guardian / tanpa cabang saja. */
fun ItemDef.usableBy(classes: Collection<CharClass>, branch: ClassBranch? = null, hidden: HiddenClass? = null): Boolean {
    HiddenClass.ofItem(id)?.let { return it == hidden }
    // Hidden Class mengunci jenis zirah badan; senjata biasa tetap mengikuti kelas dasar
    if (hidden != null && slot == EquipSlot.ARMOR) return armorWeight() in hidden.armor
    val a = allowedClasses()
    if (a.isEmpty()) return true
    if (classes.none { it in a }) return false
    if (slot == EquipSlot.SHIELD && offhandKind() == OffhandKind.SHIELD && branch != null && branch.cls == CharClass.KNIGHT)
        return branch == ClassBranch.GUARDIAN
    return true
}

/** Teks job pemakai, mis. "Mage, Cleric" atau "Semua job". */
fun ItemDef.jobLabel(): String {
    HiddenClass.ofItem(id)?.let { return it.label }
    if (slot == EquipSlot.SHIELD && offhandKind() == OffhandKind.SHIELD) return "Knight (Guardian)"
    return allowedClasses().let { a -> if (a.isEmpty()) "Semua job" else CharClass.entries.filter { it in a }.joinToString(", ") { it.label } }
}

/** Job yang dihitung untuk equipment dan pohon skill. */
fun CharacterState.gearClasses(): Set<CharClass> = setOf(charClass)

fun CharacterState.canUse(item: ItemDef): Boolean = item.usableBy(gearClasses(), branch, hidden)

/** Perlengkapan awal per job. */
object ClassStarter {
    val ids: Set<String> by lazy { CharClass.entries.flatMap { items(it) }.toSet() }

    fun weapon(c: CharClass): String = when (c) {
        CharClass.SWORDSMAN, CharClass.KNIGHT -> "iron_sword"
        CharClass.ASSASSIN -> "bronze_dagger"
        CharClass.MAGE -> "oak_staff"
        CharClass.ARCHER -> "hunter_bow"
        CharClass.CLERIC -> "wooden_mace"
    }

    fun items(c: CharClass): List<String> = listOfNotNull(
        weapon(c),
        "cloth_hood",
        if (c == CharClass.MAGE || c == CharClass.CLERIC) "novice_robe" else "leather_coat",
        when (c) {
            CharClass.KNIGHT -> "bronze_buckler"
            CharClass.MAGE, CharClass.CLERIC -> "apprentice_orb"
            CharClass.ARCHER -> "novice_quiver"
            CharClass.SWORDSMAN, CharClass.ASSASSIN -> null
        },
        "novice_pauldron",
        "novice_gloves",
        "silver_ring",
        "travel_boots",
    )
}
