package com.aincrad.launcher.domain.model

/** Status karakter yang dinaikkan skill pasif: atribut tetap (STR, INT, ...) atau persen (ATK, DEF, HP, MP). */
enum class PassiveKind(val stat: StatType? = null) {
    STR(StatType.STR), AGI(StatType.AGI), VIT(StatType.VIT), INT(StatType.INT), DEX(StatType.DEX), LUK(StatType.LUK),
    ATK, DEF, HP, MP;

    /** Nilai per level untuk kelas ke-[col] (1..4): poin atribut, atau pecahan untuk persen. */
    fun perLevel(col: Int): Float = when {
        stat != null -> floatArrayOf(3f, 6f, 10f, 16f)[col - 1]
        this == HP || this == MP -> floatArrayOf(0.03f, 0.04f, 0.05f, 0.07f)[col - 1]
        else -> floatArrayOf(0.02f, 0.03f, 0.04f, 0.05f)[col - 1]
    }
}

/**
 * Satu simpul pohon skill. [col] = tingkat kelas 1..4, [row] = jalur: 0 dan 1 skill aktif, 2 dan 3 skill pasif.
 * Skill dasar class memakai id "BASIC".
 */
class SkillNode(
    val id: String, val cls: CharClass, val col: Int, val row: Int, val name: String,
    val skill: ScrollSkill? = null, val passive: PassiveKind? = null,
) {
    val basic: Boolean get() = id == SkillTree.BASIC
}

/**
 * Pohon skill tiap job. Poin mahir (proficiency) menaikkan skill sampai Lv [MAX]:
 * skill aktif makin kuat dan skill satu target mengenai 3 monster di Lv 3 dan 5 monster di Lv 4;
 * skill pasif menambah status bawaan karakter. Poin dihitung dari level, jadi karakter lama langsung mendapatkannya.
 */
object SkillTree {
    const val MAX = 4
    const val BASIC = "BASIC"
    private val DMG = floatArrayOf(1f, 1.2f, 1.4f, 1.65f)
    private val EFF = floatArrayOf(1f, 1.15f, 1.3f, 1.5f)
    private val AREA = floatArrayOf(1f, 1.08f, 1.2f, 1.35f)
    private val CD = floatArrayOf(1f, 0.95f, 0.9f, 0.85f)
    private val MP = floatArrayOf(1f, 1.1f, 1.2f, 1.3f)
    private val TARGETS = intArrayOf(1, 1, 3, 5)
    private val COL_LEVEL = intArrayOf(1, 20, 50, 80)

    private fun p(c: CharClass, row: Int, vararg list: Pair<String, PassiveKind>) =
        list.mapIndexed { i, (n, k) -> SkillNode("P_${c.name.take(2)}_$row${i + 1}", c, i + 1, row, n, passive = k) }

    private val passives: List<SkillNode> =
        p(CharClass.SWORDSMAN, 2, "Sword Mastery" to PassiveKind.ATK, "Battle Instinct" to PassiveKind.DEX, "Blade Aura" to PassiveKind.ATK, "Sword Saint Soul" to PassiveKind.STR) +
            p(CharClass.SWORDSMAN, 3, "Tempered Body" to PassiveKind.VIT, "Wind Step" to PassiveKind.AGI, "Firm Stance" to PassiveKind.DEF, "Undying Spirit" to PassiveKind.HP) +
            p(CharClass.KNIGHT, 2, "Shield Mastery" to PassiveKind.DEF, "Iron Skin" to PassiveKind.VIT, "Bulwark" to PassiveKind.DEF, "Living Fortress" to PassiveKind.HP) +
            p(CharClass.KNIGHT, 3, "Vitality" to PassiveKind.HP, "Heavy Arms" to PassiveKind.STR, "Holy Vow" to PassiveKind.ATK, "Royal Guard Soul" to PassiveKind.VIT) +
            p(CharClass.ASSASSIN, 2, "Dagger Mastery" to PassiveKind.ATK, "Deadly Eye" to PassiveKind.DEX, "Shadow Aura" to PassiveKind.ATK, "Reaper Soul" to PassiveKind.DEX) +
            p(CharClass.ASSASSIN, 3, "Light Feet" to PassiveKind.AGI, "Lucky Thief" to PassiveKind.LUK, "Night Veil" to PassiveKind.AGI, "Survivor" to PassiveKind.HP) +
            p(CharClass.MAGE, 2, "Magic Mastery" to PassiveKind.INT, "Arcane Focus" to PassiveKind.ATK, "Elemental Heart" to PassiveKind.INT, "Archmage Soul" to PassiveKind.ATK) +
            p(CharClass.MAGE, 3, "Mana Well" to PassiveKind.MP, "Mana Skin" to PassiveKind.DEF, "Deep Meditation" to PassiveKind.MP, "Astral Body" to PassiveKind.HP) +
            p(CharClass.ARCHER, 2, "Bow Mastery" to PassiveKind.ATK, "Eagle Eye" to PassiveKind.DEX, "Wind Reader" to PassiveKind.ATK, "Star Hunter Soul" to PassiveKind.DEX) +
            p(CharClass.ARCHER, 3, "Swift Legs" to PassiveKind.AGI, "Forest Luck" to PassiveKind.LUK, "Ranger Hide" to PassiveKind.DEF, "Wild Vigor" to PassiveKind.HP) +
            p(CharClass.CLERIC, 2, "Holy Mastery" to PassiveKind.INT, "Prayer Power" to PassiveKind.ATK, "Sacred Heart" to PassiveKind.INT, "Saint Soul" to PassiveKind.HP) +
            p(CharClass.CLERIC, 3, "Mana Grace" to PassiveKind.MP, "Divine Skin" to PassiveKind.DEF, "Blessed Life" to PassiveKind.VIT, "Angel Ward" to PassiveKind.DEF)

    private val trees: Map<CharClass, List<SkillNode>> = CharClass.entries.associateWith { c ->
        val act = ScrollSkill.entries.filter { it.cls == c && it.branch == null }
        buildList {
            add(SkillNode(BASIC, c, 1, 0, c.skillName))
            act.filter { it.rank == 1 }.take(1).forEach { add(SkillNode(it.name, c, 1, 1, it.label, skill = it)) }
            for (r in 2..4) act.filter { it.rank == r }.take(2).forEachIndexed { i, s -> add(SkillNode(s.name, c, r, i, s.label, skill = s)) }
            addAll(passives.filter { it.cls == c })
        }
    }

    fun of(c: CharClass): List<SkillNode> = trees.getValue(c)

    /** Jalur kelima: skill khas cabang job (Class 2-4). */
    private val branches: Map<ClassBranch, List<SkillNode>> = ClassBranch.entries.associateWith { b ->
        ScrollSkill.entries.filter { it.branch == b }.map { SkillNode(it.name, b.cls, it.rank, 4, it.label, skill = it) }
    }

    fun of(b: ClassBranch): List<SkillNode> = branches.getValue(b)

    /** Empat skill Hidden Class, satu baris di tab sendiri. */
    private val hiddens: Map<HiddenClass, List<SkillNode>> = HiddenClass.entries.associateWith { h ->
        h.skills.mapIndexed { i, s -> SkillNode(s.name, h.pair.first(), i + 1, 0, s.label, skill = s) }
    }

    fun of(h: HiddenClass): List<SkillNode> = hiddens.getValue(h)

    private val byId: Map<String, SkillNode> = (trees.values.flatten() + branches.values.flatten() + hiddens.values.flatten()).filter { !it.basic }.associateBy { it.id }

    /** Simpul menurut id; gulungan skill yang dipelajari juga bisa dinaikkan (di luar pohon, tanpa syarat jalur). */
    fun node(id: String, c: CharacterState): SkillNode? = when {
        id == BASIC -> of(c.charClass).first { it.basic }
        else -> byId[id] ?: ScrollSkill.get(id)?.takeIf { !it.isJob }?.let { SkillNode(it.name, c.charClass, 1, 0, it.label, skill = it) }
    }

    fun parent(n: SkillNode): SkillNode? = if (n.col <= 1 || n.skill?.hidden != null) null else n.skill?.branch?.let { b -> of(b).firstOrNull { it.col == n.col - 1 } } ?: of(n.cls).firstOrNull { it.col == n.col - 1 && it.row == n.row }

    private fun scroll(n: SkillNode) = n.skill != null && !n.skill.isJob

    /** Poin untuk naik ke level [lv]: skill kelas 3 dan 4 dua kali lipat. */
    fun cost(n: SkillNode, lv: Int): Int = (if (n.passive != null) lv else lv - 1).coerceAtLeast(0) * (if (n.col >= 3) 2 else 1)

    fun levelNeeded(n: SkillNode, lv: Int): Int = (if (scroll(n) || n.skill?.hidden != null) n.skill!!.level else COL_LEVEL[n.col - 1]) + (lv - 1) * 6

    /** Total poin yang pernah didapat: 1 per level sampai LV 100, 2 per level di atasnya, dan 5 tiap naik kelas. */
    fun earned(level: Int, rank: Int): Int =
        (level.coerceAtMost(100) - 1) + (level - 100).coerceAtLeast(0) * 2 + (rank - 1).coerceAtLeast(0) * 5

    /** Poin di skill kelas yang sudah tidak dimiliki (Hidden Class atau cabang lain) tidak dihitung, jadi kembali sendiri. */
    fun spent(c: CharacterState): Int = c.skillTree.entries.sumOf { (id, lv) -> node(id, c)?.takeIf { (it.basic || scroll(it) || (if (it.skill?.hidden != null) it.skill.hidden == c.hidden else it.cls in c.gearClasses())) && (it.skill?.branch == null || it.skill.branch == c.branch) }?.let { n -> (1..lv).sumOf { cost(n, it) } } ?: 0 }

    /** Hidden Class menambah empat skill: seluruh poin mahir x1,5. */
    fun pointMul(c: CharacterState): Float = if (c.hidden != null) HiddenClass.POINT_MUL else 1f

    fun earned(c: CharacterState): Int = (earned(c.level, c.classRank) * pointMul(c)).toInt()

    fun points(c: CharacterState): Int = (earned(c) - spent(c)).coerceAtLeast(0)

    fun resetCost(level: Int): Long = level * 300L

    /** Skill sudah terbuka (kelas cocok dan tingkat kelas tercapai)? */
    fun open(c: CharacterState, n: SkillNode): Boolean = when {
        scroll(n) -> n.id in c.learnedScrolls
        n.basic -> n.cls == c.charClass
        n.skill?.hidden != null -> n.skill.jobUsable(c)
        else -> n.cls in c.gearClasses() && c.classRank >= n.col && (n.skill?.branch == null || n.skill.branch == c.branch)
    }

    /** Level sekarang: skill aktif yang terbuka mulai Lv 1, pasif mulai Lv 0. */
    fun levelOf(c: CharacterState, n: SkillNode): Int =
        if (!open(c, n)) 0 else (c.skillTree[n.id] ?: if (n.passive == null) 1 else 0).coerceIn(if (n.passive == null) 1 else 0, MAX)

    fun levelOf(c: CharacterState, sk: ScrollSkill): Int = node(sk.name, c)?.let { levelOf(c, it) }?.coerceAtLeast(1) ?: 1

    enum class Block { NONE, MAX, RANK, LEVEL, PARENT, POINTS, SCROLL }

    /** Kenapa simpul belum bisa dinaikkan. */
    fun block(c: CharacterState, n: SkillNode): Block {
        val next = levelOf(c, n) + 1
        val pr = parent(n)
        return when {
            !open(c, n) -> if (scroll(n)) Block.SCROLL else Block.RANK
            next > MAX -> Block.MAX
            c.level < levelNeeded(n, next) -> Block.LEVEL
            pr != null && open(c, pr) && levelOf(c, pr) < 2 -> Block.PARENT
            points(c) < cost(n, next) -> Block.POINTS
            else -> Block.NONE
        }
    }

    /** Angka skill aktif pada satu level. [effect] sudah termasuk pengali level; [targets] 0 = semua musuh di area. */
    class Power(val mul: Float, val radius: Float, val cooldown: Float, val mp: Int, val effect: Float, val targets: Int)

    fun power(s: ScrollSkill, lv: Int): Power {
        val i = lv.coerceIn(1, MAX) - 1
        val ev = if (s.effect == JobEffect.POISON) 0.3f else s.effectValue
        return Power(
            s.multiplier * DMG[i], s.radius * AREA[i], s.cooldown * CD[i], (s.mpCost * MP[i]).toInt(), ev * EFF[i],
            if (s.multiplier > 0f && s.radius <= 0f) TARGETS[i] else 0,
        )
    }

    fun damageMul(lv: Int): Float = DMG[lv.coerceIn(1, MAX) - 1]
    fun areaMul(lv: Int): Float = AREA[lv.coerceIn(1, MAX) - 1]
    fun targets(lv: Int): Int = TARGETS[lv.coerceIn(1, MAX) - 1]

    /** Jumlah bonus pasif [k] dari semua simpul yang sudah dinaikkan. */
    fun bonus(c: CharacterState, k: PassiveKind): Float =
        if (c.skillTree.isEmpty()) 0f else c.gearClasses().sumOf { cl ->
            of(cl).filter { it.passive == k }.sumOf { (levelOf(c, it) * k.perLevel(it.col)).toDouble() }
        }.toFloat()

    fun decode(raw: String?): Map<String, Int> = raw.orEmpty().split("|").mapNotNull { part ->
        val i = part.lastIndexOf('=')
        if (i <= 0) null else part.substring(i + 1).toIntOrNull()?.let { part.substring(0, i) to it.coerceIn(0, MAX) }
    }.toMap()

    fun encode(m: Map<String, Int>): String = m.entries.joinToString("|") { "${it.key}=${it.value}" }
}

/**
 * Space Ring: tas kedua untuk LV 100 ke atas. Kapasitasnya kelipatan tas biasa menurut tingkat cincin.
 * Barang tidak berpindah pemilik; yang disimpan hanya tempatnya, sehingga quest, potion, dan jual beli tetap bekerja.
 */
object SpaceRings {
    const val MIN_LEVEL = 100
    /** Cincin tingkat [tier] = tas biasa × [mult]. */
    class Def(val tier: Int, val goodId: String, val mult: Int)

    val all = listOf(Def(1, "space_ring_1", 2), Def(2, "space_ring_2", 3), Def(3, "space_ring_3", 4), Def(4, "space_ring_4", 5))
    fun get(tier: Int): Def? = all.firstOrNull { it.tier == tier }
    fun byGood(id: String): Def? = all.firstOrNull { it.goodId == id }
    fun cap(tier: Int, bagUp: Int): Int = (get(tier)?.mult ?: 0) * BagRules.cap(bagUp)
}
