package com.aincrad.launcher.domain.model

/**
 * Batasan equipment per job. Senjata, tangan kedua (perisai/orb/tabung panah) dan zirah hanya bisa
 * dipakai job tertentu; helm, aksesori dan sepatu bebas untuk semua job.
 * Jenis ditebak dari id/nama item (item klasik, unik, dan gear bertingkat `g<tier>_<base>_*`).
 */
enum class WeaponKind { SWORD, AXE, MACE, DAGGER, WHIP, STAFF, BOW }
enum class OffhandKind { SHIELD, ORB, QUIVER }
enum class ArmorWeight { ROBE, LIGHT, MEDIUM, HEAVY }

private fun ItemDef.key() = (id + " " + name).lowercase()

fun ItemDef.weaponKind(): WeaponKind {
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
        OffhandKind.SHIELD -> setOf(CharClass.KNIGHT, CharClass.SWORDSMAN, CharClass.CLERIC)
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

fun ItemDef.usableBy(classes: Collection<CharClass>): Boolean = allowedClasses().let { a -> a.isEmpty() || classes.any { it in a } }

/** Teks job pemakai, mis. "Mage, Cleric" atau "Semua job". */
fun ItemDef.jobLabel(): String = allowedClasses().let { a -> if (a.isEmpty()) "Semua job" else CharClass.entries.filter { it in a }.joinToString(", ") { it.label } }

/** Job yang dihitung untuk equipment: job dasar + job gabungan Dark Knight. */
fun CharacterState.gearClasses(): Set<CharClass> = setOf(charClass) + (if (isSecretClass) hybrid else emptyList())

fun CharacterState.canUse(item: ItemDef): Boolean = item.usableBy(gearClasses())

/** Perlengkapan awal per job. */
object ClassStarter {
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
            CharClass.SWORDSMAN, CharClass.KNIGHT, CharClass.CLERIC -> "bronze_buckler"
            CharClass.MAGE -> "apprentice_orb"
            CharClass.ARCHER -> "novice_quiver"
            CharClass.ASSASSIN -> null
        },
        "silver_ring",
        "travel_boots",
    )
}
