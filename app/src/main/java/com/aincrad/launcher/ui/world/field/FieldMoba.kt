package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.Bestiary
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Expression
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.MonsterDef
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.element
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * PvP Arena (offline, lawan NPC): peta MOBA persegi 12.000 × 12.000 dengan 3 jalur (atas, tengah, bawah),
 * sungai diagonal, hutan bertebing, 3 menara per jalur per tim + inti kristal di markas, gelombang prajurit,
 * monster hutan, Lord & Kadal Purba. Tim biru = pemain + sekutu (Ally), tim merah = FieldMonster.
 * Mode 1v1, 3v3, 5v5. Menang = hancurkan Inti Merah.
 */

/** Geometri peta PvP Arena. */
object MobaMap {
    const val S = 12000f
    const val LANE_W = 340f
    val blueBase = Offset(1350f, S - 1350f)
    val redBase = Offset(S - 1350f, 1350f)
    val blueFountain = Offset(620f, S - 620f)
    val redFountain = Offset(S - 620f, 620f)
    val center = Offset(S / 2f, S / 2f)
    /** Lubang Lord (sungai atas) & Kadal Purba (sungai bawah). */
    val lordPit = Offset(S * 0.27f, S * 0.27f)
    val turtlePit = Offset(S * 0.73f, S * 0.73f)

    /** 3 jalur dari markas biru ke markas merah: 0 atas, 1 tengah, 2 bawah. */
    val lanes: List<List<Offset>> = listOf(
        listOf(blueBase, Offset(1350f, 1350f), redBase),
        listOf(blueBase, center, redBase),
        listOf(blueBase, Offset(S - 1350f, S - 1350f), redBase),
    )
    val laneNames = listOf("Jalur Atas", "Jalur Tengah", "Jalur Bawah")

    /** Kemah monster hutan (setengah biru lalu dicerminkan): (posisi, id monster, besar). */
    val campsBlue: List<Triple<Offset, String, Boolean>> = listOf(
        Triple(Offset(2900f, 6300f), "wolf", false),
        Triple(Offset(4300f, 7000f), "bull", true),
        Triple(Offset(5300f, 9000f), "lizard", true),
        Triple(Offset(7300f, 9300f), "kobold", false),
    )
    val camps: List<Offset> get() = campsBlue.map { it.first } + campsBlue.map { Offset(S - it.first.x, S - it.first.y) }


    /** Posisi menara (fraksi jalur dari markas sendiri): 0 menara markas, 1 dalam, 2 luar. */
    private val turretT = floatArrayOf(0.13f, 0.27f, 0.41f)

    private fun laneLen(l: Int): Float = lanes[l].zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

    /** Titik di jalur pada fraksi t (0 = markas biru, 1 = markas merah). */
    fun point(lane: Int, t: Float): Offset {
        val pts = lanes[lane]
        var d = laneLen(lane) * t.coerceIn(0f, 1f)
        for (i in 0 until pts.size - 1) {
            val a = pts[i]; val b = pts[i + 1]
            val len = hypot(b.x - a.x, b.y - a.y)
            if (d <= len) return Offset(a.x + (b.x - a.x) * d / len, a.y + (b.y - a.y) * d / len)
            d -= len
        }
        return pts.last()
    }

    fun turretPos(blue: Boolean, lane: Int, tier: Int): Offset = point(lane, if (blue) turretT[tier] else 1f - turretT[tier])

    /** Jarak ke jalur terdekat. */
    fun dLane(x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        lanes.forEach { pts ->
            for (i in 0 until pts.size - 1) best = min(best, segDist(x, y, pts[i], pts[i + 1]))
        }
        return best
    }

    private fun segDist(x: Float, y: Float, a: Offset, b: Offset): Float {
        val dx = b.x - a.x; val dy = b.y - a.y
        val l2 = dx * dx + dy * dy
        val t = if (l2 == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / l2).coerceIn(0f, 1f)
        return hypot(x - (a.x + dx * t), y - (a.y + dy * t))
    }

    fun onLane(x: Float, y: Float, pad: Float = 0f) = dLane(x, y) < LANE_W + pad
    fun inRiver(x: Float, y: Float) = abs(x - y) < 520f && x > 300f && x < S - 300f
    fun nearBase(x: Float, y: Float) = hypot(x - blueBase.x, y - blueBase.y) < 1500f || hypot(x - redBase.x, y - redBase.y) < 1500f

    /** Tebing hutan: elips (x, y, rx, ry), simetris titik terhadap pusat peta. */
    class Wall(val x: Float, val y: Float, val rx: Float, val ry: Float)

    val walls: List<Wall> = run {
        val r = kotlin.random.Random(5577)
        val out = ArrayList<Wall>()
        var tries = 0
        while (out.size < 52 && tries < 4000) {
            tries++
            val x = 500f + r.nextFloat() * (S - 1000f)
            val y = 500f + r.nextFloat() * (S - 1000f)
            if (y <= x) continue // setengah biru, lalu dicerminkan
            val rx = 220f + r.nextFloat() * 260f
            val ry = 130f + r.nextFloat() * 150f
            if (dLane(x, y) < LANE_W + rx + 160f) continue
            if (abs(x - y) < 520f + rx + 120f) continue
            if (nearBase(x, y) || hypot(x - lordPit.x, y - lordPit.y) < 900f || hypot(x - turtlePit.x, y - turtlePit.y) < 900f) continue
            if (camps.any { c -> hypot(x - c.x, y - c.y) < rx + 420f }) continue
            if (out.any { w -> hypot(x - w.x, y - w.y) < rx + w.rx + 160f }) continue
            out += Wall(x, y, rx, ry)
            out += Wall(S - x, S - y, rx, ry)
        }
        out
    }

    fun blocked(x: Float, y: Float, pad: Float): Boolean {
        if (x < 120f + pad || y < 120f + pad || x > S - 120f - pad || y > S - 120f - pad) return true
        return walls.any { w ->
            val dx = (x - w.x) / (w.rx + pad); val dy = (y - w.y) / (w.ry + pad)
            dx * dx + dy * dy < 1f
        }
    }

    fun biome(x: Float, y: Float): FieldEngine.Biome = when {
        inRiver(x, y) && !onLane(x, y) -> FieldEngine.Biome.SHORE
        blocked(x, y, 0f) -> FieldEngine.Biome.HIGHLAND
        onLane(x, y) || nearBase(x, y) -> FieldEngine.Biome.MEADOW
        else -> FieldEngine.Biome.FOREST
    }
}

/** Status satu pertandingan PvP Arena. */
class MobaMatch(val size: Int) {
    var waveT = 6f
    var waves = 0
    var blueKills = 0
    var redKills = 0
    var elapsed = 0f
    /** Buff Lord untuk tim biru (detik). */
    var lordBuffT = 0f
    /** Pemain baru saja melukai pahlawan musuh (menara musuh membidik pemain). */
    var hitHeroT = 0f
    var announce: String = ""
    var announceT = 0f
    private var regenTick = 0f
    private var redHeroLanes = IntArray(0)

    fun respawnTime(level: Int) = 6f + level * 0.12f

    private fun say(e: FieldEngine, text: String, color: Color = Color(0xFFFFD54F)) {
        announce = text
        announceT = 3.5f
        e.floats += FloatText(text, e.px, e.py - 190f, color, true)
    }

    fun turretsLeft(e: FieldEngine, blue: Boolean): Int =
        if (blue) e.allies.count { it.mobaKind == 3 && it.hp > 0 } else e.monsters.count { it.mobaKind == 3 && it.alive }

    /** Inti terbuka bila semua menara salah satu jalur tim itu sudah hancur. */
    fun exposed(red: Boolean, @Suppress("UNUSED_PARAMETER") lane: Int = 0, e: FieldEngine? = null): Boolean {
        val eng = e ?: engineRef ?: return true
        return (0..2).any { l ->
            if (red) eng.monsters.none { it.mobaKind == 3 && it.lane == l && it.alive }
            else eng.allies.none { it.mobaKind == 3 && it.lane == l && it.hp > 0 }
        }
    }

    internal var engineRef: FieldEngine? = null

    /** Menara hanya bisa diserang bila menara di depannya (tier lebih luar) sudah hancur; inti bila terbuka. */
    fun canHit(e: FieldEngine, m: FieldMonster): Boolean = when (m.mobaKind) {
        3 -> m.tier == 2 || e.monsters.none { it.mobaKind == 3 && it.lane == m.lane && it.tier == m.tier + 1 && it.alive }
        4 -> exposed(true, 0, e)
        else -> true
    }

    private fun canHitBlue(e: FieldEngine, a: Ally): Boolean = when (a.mobaKind) {
        3 -> a.tier == 2 || e.allies.none { it.mobaKind == 3 && it.lane == a.lane && it.tier == a.tier + 1 && it.hp > 0 }
        4 -> exposed(false, 0, e)
        else -> true
    }

    // ---------------- Mulai ----------------

    fun start(e: FieldEngine) {
        engineRef = e
        val rnd = e.rnd
        val lv = e.character.level
        val mh = e.maxHp.coerceAtLeast(100)
        val pd = e.character.defense
        val minion = MonsterDef("moba_minion", "Prajurit Merah", lv, (mh * 0.4f).roundToInt(), (pd * 0.5f + mh * 0.045f).roundToInt(), (pd * 0.3f).roundToInt(), lv * 3L, lv * 2L)
        val turret = MonsterDef("moba_turret", "Menara Merah", lv, mh * 7, (pd * 0.5f + mh * 0.11f).roundToInt(), (pd * 0.6f).roundToInt(), lv * 40L, lv * 30L, isBoss = true)
        val core = MonsterDef("moba_core", "Inti Merah", lv, mh * 12, 0, (pd * 0.6f).roundToInt(), 0L, 0L, isBoss = true)
        minionDef = minion
        // Menara & inti kedua tim
        for (l in 0..2) for (t in 0..2) {
            val rp = MobaMap.turretPos(false, l, t)
            e.monsters += FieldMonster(e.nextId++, turret.copy(name = "Menara Merah · ${MobaMap.laneNames[l]}"), rp.x, rp.y, sizeMul = 1f).also { it.mobaKind = 3; it.lane = l; it.tier = t }
            val bp = MobaMap.turretPos(true, l, t)
            e.allies += Ally(e.nextId++, AllyKind.TURRET, bp.x, bp.y, turret.maxHp, turret.attack, turret.defense).also {
                it.mobaKind = 3; it.lane = l; it.tier = t; it.life = Float.MAX_VALUE; it.name = "Menara Biru"; it.homeX = bp.x; it.homeY = bp.y
            }
        }
        e.monsters += FieldMonster(e.nextId++, core, MobaMap.redBase.x, MobaMap.redBase.y).also { it.mobaKind = 4 }
        e.allies += Ally(e.nextId++, AllyKind.CORE, MobaMap.blueBase.x, MobaMap.blueBase.y, core.maxHp, 0, core.defense).also {
            it.mobaKind = 4; it.life = Float.MAX_VALUE; it.name = "Inti Biru"
        }
        // Pahlawan: biru (size - 1, pemain mengisi satu slot), merah (size)
        val names = listOf("Raven", "Selene", "Garrick", "Mira", "Tobias", "Lyra", "Darius", "Elara", "Fenn", "Ishara", "Kael", "Nadia", "Bram", "Sora", "Veyla").shuffled(rnd)
        val laneOf = { i: Int -> if (size == 1) 1 else listOf(1, 0, 2, 0, 2)[i % 5] }
        redHeroLanes = IntArray(size) { laneOf(it) }
        for (i in 0 until size) {
            val cls = CharClass.entries.random(rnd)
            val look = randomLook(rnd, cls, angry = true)
            val def = e.npcDef("${names[i]} · ${cls.label}", lv, 0.85f).copy(exp = lv * 25L, col = lv * 15L)
            val ranged = cls == CharClass.ARCHER || cls == CharClass.MAGE || cls == CharClass.CLERIC
            val p = Offset(MobaMap.redFountain.x - 150f + i * 70f, MobaMap.redFountain.y + 120f)
            e.monsters += FieldMonster(e.nextId++, def, p.x, p.y, npc = look, ranged = ranged).also {
                it.mobaKind = 0; it.lane = laneOf(i); it.pathI = 1; it.skillTimer = 5f + i; it.facingLeft = true
            }
        }
        for (i in 0 until size - 1) {
            val cls = CharClass.entries.random(rnd)
            val look = randomLook(rnd, cls, angry = false)
            val def = e.npcDef(names[size + i], lv, 0.85f)
            val kind = when (cls) {
                CharClass.KNIGHT -> AllyKind.TANK; CharClass.CLERIC -> AllyKind.HEALER; CharClass.ARCHER -> AllyKind.RANGER
                CharClass.MAGE -> AllyKind.CASTER; else -> AllyKind.FIGHTER
            }
            val p = Offset(MobaMap.blueFountain.x + 150f + i * 70f, MobaMap.blueFountain.y - 120f)
            e.allies += Ally(e.nextId++, kind, p.x, p.y, def.maxHp, def.attack, def.defense).also {
                it.mobaKind = 0; it.look = look; it.name = "${names[size + i]} · ${cls.label}"; it.lane = listOf(0, 2, 1, 2)[i % 4]; it.pathI = 1
                it.life = Float.MAX_VALUE; it.homeX = MobaMap.blueFountain.x; it.homeY = MobaMap.blueFountain.y; it.skillT = 5f + i
            }
        }
        // Monster hutan, Lord & Kadal Purba
        MobaMap.campsBlue.forEach { (p, id, big) ->
            listOf(p, Offset(MobaMap.S - p.x, MobaMap.S - p.y)).forEach { cp -> spawnCamp(e, cp, id, big) }
        }
        val lordBase = Bestiary.find("taurus") ?: Bestiary.floor1.first()
        e.monsters += FieldMonster(e.nextId++, lordBase.copy(name = "Lord Tanduk", level = lv + 2, maxHp = mh * 6, attack = (pd * 0.5f + mh * 0.09f).roundToInt(), defense = pd, exp = lv * 60L, col = lv * 40L, isBoss = true),
            MobaMap.lordPit.x, MobaMap.lordPit.y, rank = 1, sizeMul = 1.6f).also { it.mobaKind = 5; it.tier = 1 }
        val turtleBase = Bestiary.find("lizard") ?: Bestiary.floor1.first()
        e.monsters += FieldMonster(e.nextId++, turtleBase.copy(name = "Kadal Purba", level = lv + 1, maxHp = mh * 4, attack = (pd * 0.5f + mh * 0.07f).roundToInt(), defense = pd, exp = lv * 45L, col = lv * 60L, isBoss = true),
            MobaMap.turtlePit.x, MobaMap.turtlePit.y, rank = 1, sizeMul = 1.6f).also { it.mobaKind = 5; it.tier = 2 }
    }

    private var minionDef: MonsterDef? = null

    private fun spawnCamp(e: FieldEngine, p: Offset, id: String, big: Boolean) {
        val base = Bestiary.find(id) ?: return
        val mh = e.maxHp.coerceAtLeast(100)
        val pd = e.character.defense
        val lv = e.character.level
        val def = base.copy(level = lv, maxHp = (mh * (if (big) 1.6f else 0.55f)).roundToInt(), attack = (pd * 0.5f + mh * (if (big) 0.07f else 0.05f)).roundToInt(),
            defense = (pd * 0.4f).roundToInt(), exp = lv * (if (big) 12L else 5L), col = lv * (if (big) 10L else 4L), dropItemId = null, dropChance = 0f)
        repeat(if (big) 1 else 2) { k ->
            e.monsters += FieldMonster(e.nextId++, def, p.x + k * 90f, p.y + k * 50f, sizeMul = if (big) 1.35f else 1f).also { it.mobaKind = 5 }
        }
    }

    private fun randomLook(rnd: kotlin.random.Random, cls: CharClass, angry: Boolean) = AvatarLook(
        race = Race.entries.random(rnd),
        charClass = cls,
        gender = Gender.entries.random(rnd),
        hairColor = rnd.nextInt(AvatarPalette.hair.size),
        outfitColor = rnd.nextInt(AvatarPalette.outfit.size),
        skinTone = rnd.nextInt(AvatarPalette.skin.size),
        hairStyle = HairStyle.entries.random(rnd),
        eyeColor = rnd.nextInt(AvatarPalette.eyes.size),
        expression = if (angry) Expression.ANGRY else Expression.SMILE,
    )

    // ---------------- Tiap frame ----------------

    fun tick(e: FieldEngine, dt: Float) {
        engineRef = e
        val a = e.arena ?: return
        if (a.countdown > 0f || a.result != 0) return
        elapsed += dt
        hitHeroT = max(0f, hitHeroT - dt)
        lordBuffT = max(0f, lordBuffT - dt)
        announceT = max(0f, announceT - dt)
        // Gelombang prajurit tiap 30 detik
        waveT -= dt
        if (waveT <= 0f) {
            waveT = 30f
            waves++
            spawnWave(e)
            if (waves == 1) say(e, "Prajurit telah muncul!")
        }
        // Air mancur: pulihkan tim sendiri, lukai musuh
        regenTick += dt
        if (regenTick >= 0.5f) {
            regenTick = 0f
            if (!e.dead && dist(e.px, e.py, MobaMap.blueFountain) < 800f) {
                e.hp = min(e.maxHp, e.hp + max(1, e.maxHp / 25)); e.mp = min(e.maxMp, e.mp + max(1, e.maxMp / 20))
            }
            if (!e.dead && dist(e.px, e.py, MobaMap.redFountain) < 900f) {
                val m = e.monsters.firstOrNull { it.mobaKind == 4 }
                if (m != null) e.hitPlayer(max(1, e.maxHp / 10), m)
            }
            e.allies.forEach { u -> if (u.hp > 0 && u.mobaKind in 0..2 && dist(u.x, u.y, MobaMap.blueFountain) < 800f) u.hp = min(u.maxHp, u.hp + max(1, u.maxHp / 20)) }
            e.monsters.forEach { m -> if (m.alive && m.mobaKind in 0..2 && dist(m.x, m.y, MobaMap.redFountain) < 800f) m.hp = min(m.def.maxHp, m.hp + max(1, m.def.maxHp / 20)) }
            e.monsters.forEach { m ->
                if (m.alive && m.mobaKind in 0..2 && dist(m.x, m.y, MobaMap.blueFountain) < 900f) {
                    m.hp = max(0, m.hp - m.def.maxHp / 6)
                    if (m.hp == 0) { m.mode = MonsterMode.DEAD; onRedDown(e, m) }
                }
            }
        }
        // Bersihkan prajurit yang gugur
        e.monsters.removeAll { !it.alive && (it.mobaKind == 1 || it.mobaKind == 2) }
        e.allies.removeAll { it.hp <= 0 && (it.mobaKind == 1 || it.mobaKind == 2) }
        // Kalah: inti biru hancur
        val blueCore = e.allies.firstOrNull { it.mobaKind == 4 }
        if (blueCore != null && blueCore.hp <= 0 && a.result == 0) {
            a.result = -1
            e.auto = false
            e.floats += FloatText("DEFEAT", e.px, e.py - 170f, Color(0xFFFF5252), true)
            e.events.onArenaEnd(false)
        }
    }

    private fun spawnWave(e: FieldEngine) {
        val md = minionDef ?: return
        val ranged = md.copy(id = "moba_minion_r", name = "Pemanah Merah", maxHp = (md.maxHp * 0.75f).roundToInt(), attack = (md.attack * 1.25f).roundToInt())
        val blueCount = e.allies.count { it.mobaKind == 1 || it.mobaKind == 2 }
        val redCount = e.monsters.count { (it.mobaKind == 1 || it.mobaKind == 2) && it.alive }
        val lanes = if (size == 1) listOf(1) else listOf(0, 1, 2)
        val buff = if (lordBuffT > 0f) 1.3f else 1f
        lanes.forEach { l ->
            for (k in 0 until 4) {
                val isR = k == 3
                val off = (k - 1.5f) * 70f
                if (redCount < MAX_MINIONS) {
                    val p = MobaMap.point(l, 0.93f)
                    e.monsters += FieldMonster(e.nextId++, if (isR) ranged else md, p.x + off, p.y + off * 0.5f).also { it.mobaKind = if (isR) 2 else 1; it.lane = l; it.pathI = 1; it.facingLeft = true }
                }
                if (blueCount < MAX_MINIONS) {
                    val p = MobaMap.point(l, 0.07f)
                    val def = if (isR) ranged else md
                    e.allies += Ally(e.nextId++, if (isR) AllyKind.MINION_RANGED else AllyKind.MINION, p.x + off, p.y - off * 0.5f, def.maxHp, (def.attack * buff).roundToInt(), def.defense).also {
                        it.mobaKind = if (isR) 2 else 1; it.lane = l; it.pathI = 1; it.life = Float.MAX_VALUE
                    }
                }
            }
        }
    }

    /** Jalur untuk tim: biru berjalan ke markas merah, merah sebaliknya. */
    private fun path(lane: Int, blue: Boolean): List<Offset> = if (blue) MobaMap.lanes[lane] else MobaMap.lanes[lane].reversed()

    private fun dist(x: Float, y: Float, p: Offset) = hypot(x - p.x, y - p.y)

    /** Arah jalan menyusuri jalur (dengan geser samping kecil agar tidak menumpuk). */
    private fun laneTarget(lane: Int, blue: Boolean, idx: Int, x: Float, y: Float, id: Int): Pair<Offset, Int> {
        val pts = path(lane, blue)
        var i = idx.coerceIn(1, pts.size - 1)
        if (dist(x, y, pts[i]) < 160f && i < pts.size - 1) i++
        val p = pts[i]
        val jitter = ((id % 5) - 2) * 40f
        return Offset(p.x + jitter, p.y - jitter) to i
    }

    // ---------------- AI tim merah (FieldMonster) ----------------

    fun updateRed(e: FieldEngine, m: FieldMonster, dt: Float) {
        val a = e.arena ?: return
        if (a.countdown > 0f || a.result != 0) return
        when (m.mobaKind) {
            3 -> redTurret(e, m)
            4 -> Unit
            5 -> neutral(e, m, dt)
            else -> redUnit(e, m, dt)
        }
    }

    private class Foe(val x: Float, val y: Float, val ally: Ally?, val player: Boolean, val prio: Int)

    /** Musuh tim merah di sekitar titik: pemain & unit biru. prio kecil = didahulukan. */
    private fun blueFoes(e: FieldEngine, x: Float, y: Float, r: Float, heroFirst: Boolean): List<Foe> {
        val out = ArrayList<Foe>()
        if (!e.dead && hypot(e.px - x, e.py - y) < r) out += Foe(e.px, e.py, null, true, if (heroFirst) 0 else 2)
        e.allies.forEach { u ->
            if (u.hp <= 0 || u.mobaKind < 0) return@forEach
            if (hypot(u.x - x, u.y - y) >= r) return@forEach
            if ((u.mobaKind == 3 || u.mobaKind == 4) && !canHitBlue(e, u)) return@forEach
            val p = when (u.mobaKind) { 0 -> if (heroFirst) 0 else 2; 1, 2 -> 1; else -> 3 }
            out += Foe(u.x, u.y, u, false, p)
        }
        return out
    }

    private fun pick(list: List<Foe>, x: Float, y: Float): Foe? = list.minWithOrNull(compareBy<Foe> { it.prio }.thenBy { hypot(it.x - x, it.y - y) })

    private fun hitBlue(e: FieldEngine, m: FieldMonster, f: Foe, mul: Float) {
        m.facingLeft = f.x < m.x
        m.swing = 1f
        if (f.player) {
            if (e.invulnT > 0f) return
            val dmg = (e.rollDamage((m.def.attack * mul).roundToInt(), e.character.defense)).coerceAtLeast(1)
            e.hitPlayer(dmg, m)
        } else f.ally?.let { u -> e.monsterHitAlly(m, u, mul) }
    }

    private fun redTurret(e: FieldEngine, m: FieldMonster) {
        if (m.attackCd > 0f) return
        val foes = blueFoes(e, m.x, m.y, 720f, heroFirst = false)
        val f = if (hitHeroT > 0f && foes.any { it.player }) foes.first { it.player } else pick(foes, m.x, m.y)
        if (f == null) return
        m.attackCd = 1.3f
        e.effects += Effect(EffectType.DASH, (m.x + f.x) / 2f, (m.y + f.y) / 2f - 160f, Color(0xFFFF5252), 70f, 0.3f, atan2(f.y - m.y, f.x - m.x))
        e.effects += Effect(EffectType.FIRE, f.x, f.y - 40f, Color(0xFFFF5252), 60f, 0.4f)
        hitBlue(e, m, f, 1f)
    }

    private fun neutral(e: FieldEngine, m: FieldMonster, dt: Float) {
        val home = Offset(m.homeX, m.homeY)
        val dPlayer = hypot(e.px - m.x, e.py - m.y)
        val angry = m.hp < m.def.maxHp || dPlayer < 220f
        if (e.dead || !angry || dist(m.x, m.y, home) > 900f) {
            if (dist(m.x, m.y, home) > 20f) e.stepToward(m, home.x, home.y, 170f * dt, ghost = true)
            if (dist(m.x, m.y, home) < 60f) m.hp = min(m.def.maxHp, m.hp + (m.def.maxHp * dt * 0.3f).roundToInt() + 1)
            return
        }
        m.mode = MonsterMode.CHASE
        val reach = m.reach + 20f * m.sizeMul
        if (dPlayer > reach) e.stepToward(m, e.px, e.py, 125f * dt)
        else if (m.attackCd <= 0f) {
            m.attackCd = if (m.rank > 0) 1.6f else 1.4f
            hitBlue(e, m, Foe(e.px, e.py, null, true, 0), if (m.rank > 0) 1.3f else 1f)
        }
    }

    private fun redUnit(e: FieldEngine, m: FieldMonster, dt: Float) {
        val hero = m.mobaKind == 0
        // Skill pahlawan merah: lingkaran telegraf lalu meledak
        if (m.castT > 0f) {
            m.castT -= dt
            if (m.castT <= 0f) {
                val el = m.npc?.charClass?.element ?: com.aincrad.launcher.domain.model.Element.FIRE
                e.effects += Effect(EffectType.RING, m.castX, m.castY, Color(0xFFFF5252), m.castR, 0.4f)
                e.effects += Effect(EffectType.BURST, m.castX, m.castY - 30f, Color(el.color), m.castR * 0.6f, 0.5f)
                blueFoes(e, m.castX, m.castY, m.castR + 10f, true).forEach { f -> hitBlue(e, m, f, 2f) }
            }
            return
        }
        val hpF = m.hp / m.def.maxHp.toFloat()
        // Mundur ke markas saat HP rendah (timer > 0 = sedang mundur)
        if (hero) {
            if (hpF < 0.25f) m.timer = 1f
            if (m.timer > 0f) {
                if (hpF > 0.92f) m.timer = 0f
                else { walk(e, m, MobaMap.redFountain, dt, 1.15f); return }
            }
        }
        val aggro = if (hero) 650f else 450f
        val foes = blueFoes(e, m.x, m.y, aggro, heroFirst = hero && hpF > 0.5f)
        val f = pick(foes.filter { fo -> !hero || fo.ally?.mobaKind != 3 || minionsNear(e, fo.x, fo.y, true) }, m.x, m.y)
        if (f == null) {
            val (p, i) = laneTarget(m.lane, false, m.pathI, m.x, m.y, m.id)
            m.pathI = i
            // Pahlawan tidak menyelam ke menara biru tanpa prajurit sendiri
            if (hero && e.allies.any { u -> u.mobaKind == 3 && u.hp > 0 && dist(p.x, p.y, Offset(u.x, u.y)) < 760f } && !minionsNear(e, p.x, p.y, true)) {
                m.moving = 0f
                return
            }
            walk(e, m, p, dt, 1f)
            return
        }
        if (hero) {
            m.skillTimer -= dt
            if (m.skillTimer <= 0f && hypot(f.x - m.x, f.y - m.y) < 520f) {
                m.skillTimer = 7f
                m.castTotal = 0.85f; m.castT = 0.85f; m.castR = 170f; m.castX = f.x; m.castY = f.y
                m.facingLeft = f.x < m.x; m.swing = 1f
                e.floats += FloatText("AWAS! " + (m.npc?.charClass?.skillName ?: "Skill"), m.x, m.y - 190f, Color(0xFFFF8A80), false)
                return
            }
        }
        val reach = when {
            hero -> m.reach
            m.mobaKind == 2 -> 220f
            else -> 70f
        } + (if (f.ally?.mobaKind == 3 || f.ally?.mobaKind == 4) 70f else 0f)
        val d = hypot(f.x - m.x, f.y - m.y)
        if (d > reach) walk(e, m, Offset(f.x, f.y), dt, 1f)
        else if (m.attackCd <= 0f) {
            m.attackCd = if (hero) 1.15f else if (m.mobaKind == 2) 1.5f else 1.2f
            if (m.mobaKind == 2 || m.ranged) e.effects += Effect(EffectType.DASH, (m.x + f.x) / 2f, (m.y + f.y) / 2f - 50f, Color(0xFFFF8A80), 40f, 0.25f, atan2(f.y - m.y, f.x - m.x))
            hitBlue(e, m, f, 1f)
        }
    }

    private fun walk(e: FieldEngine, m: FieldMonster, p: Offset, dt: Float, mul: Float) {
        val spd = (if (m.mobaKind == 0) 165f else 135f) * mul * (if (m.slowT > 0f) 0.55f else 1f)
        e.stepToward(m, p.x, p.y, spd * dt)
    }

    /** Ada prajurit tim (merah: [red]) di dekat titik ini (untuk menyerang menara). */
    private fun minionsNear(e: FieldEngine, x: Float, y: Float, red: Boolean): Boolean =
        if (red) e.monsters.any { it.alive && (it.mobaKind == 1 || it.mobaKind == 2) && hypot(it.x - x, it.y - y) < 600f }
        else e.allies.any { it.hp > 0 && (it.mobaKind == 1 || it.mobaKind == 2) && hypot(it.x - x, it.y - y) < 600f }

    // ---------------- AI tim biru (Ally) ----------------

    fun updateBlue(e: FieldEngine, u: Ally, dt: Float) {
        val a = e.arena ?: return
        if (a.countdown > 0f || a.result != 0) return
        if (u.hp <= 0) {
            if (u.mobaKind == 0) {
                if (u.reviveT <= 0f) {
                    u.reviveT = respawnTime(e.character.level)
                    redKills++
                    e.effects += Effect(EffectType.BURST, u.x, u.y - 30f, u.kind.color, 60f, 0.5f)
                    say(e, "${u.name.substringBefore(" ·")} tumbang!", Color(0xFFFF8A80))
                }
                u.reviveT -= dt
                if (u.reviveT <= 0f) { u.hp = u.maxHp; u.x = u.homeX; u.y = u.homeY; u.pathI = 1 }
            }
            return
        }
        when (u.mobaKind) {
            3 -> blueTurret(e, u)
            4 -> Unit
            else -> blueUnit(e, u, dt)
        }
    }

    private fun redFoes(e: FieldEngine, x: Float, y: Float, r: Float, heroFirst: Boolean): List<FieldMonster> =
        e.monsters.filter { m -> m.alive && m.mobaKind in 0..4 && hypot(m.x - x, m.y - y) < r && canHit(e, m) }
            .sortedWith(compareBy<FieldMonster> { m -> when (m.mobaKind) { 0 -> if (heroFirst) 0 else 2; 1, 2 -> 1; else -> 3 } }.thenBy { m -> hypot(m.x - x, m.y - y) })

    private fun hitRed(e: FieldEngine, u: Ally, m: FieldMonster, mul: Float) {
        u.facingLeft = m.x < u.x
        u.swing = 1f
        val buff = if (lordBuffT > 0f) 1.3f else 1f
        val dmg = (e.rollDamage((u.atk * mul * buff).roundToInt(), m.def.defense) / e.buffAtk).roundToInt().coerceAtLeast(1)
        e.damageMonster(m, dmg, false, u.kind.color)
    }

    private fun blueTurret(e: FieldEngine, u: Ally) {
        if (u.cd > 0f) return
        val m = redFoes(e, u.x, u.y, 720f, heroFirst = false).firstOrNull() ?: return
        u.cd = 1.3f
        e.effects += Effect(EffectType.DASH, (u.x + m.x) / 2f, (u.y + m.y) / 2f - 160f, Color(0xFF4FC3F7), 70f, 0.3f, atan2(m.y - u.y, m.x - u.x))
        e.effects += Effect(EffectType.HOLY, m.x, m.y - 40f, Color(0xFF4FC3F7), 60f, 0.4f)
        hitRed(e, u, m, 1f)
    }

    private fun blueUnit(e: FieldEngine, u: Ally, dt: Float) {
        val hero = u.mobaKind == 0
        val hpF = u.hp / u.maxHp.toFloat()
        if (hero) {
            if (hpF < 0.25f) u.tauntCd = 1f
            if (u.tauntCd > 0f) {
                if (hpF > 0.92f) u.tauntCd = 0f else { walkAlly(u, MobaMap.blueFountain, dt, 1.15f); return }
            }
            // Penyembuh: pulihkan pemain / sekutu pahlawan
            if (u.kind == AllyKind.HEALER && u.cd <= 0f) {
                if (!e.dead && e.hp < e.maxHp * 0.65f && hypot(e.px - u.x, e.py - u.y) < 500f) {
                    u.cd = 2.4f; u.swing = 1f
                    val h = (u.atk * 2.4f).roundToInt().coerceAtLeast(e.maxHp / 15)
                    e.hp = min(e.maxHp, e.hp + h)
                    e.floats += FloatText("+$h", e.px, e.py - 120f, Color(0xFF69F0AE), false)
                    e.effects += Effect(EffectType.HEAL, e.px, e.py - 30f, Color(0xFF69F0AE), 70f, 0.6f)
                    return
                }
            }
        }
        val aggro = if (hero) 650f else 450f
        val foes = redFoes(e, u.x, u.y, aggro, heroFirst = hero && hpF > 0.5f)
            .filter { m -> !hero || m.mobaKind != 3 || minionsNear(e, m.x, m.y, false) }
        val m = foes.firstOrNull()
        if (m == null) {
            val (p, i) = laneTarget(u.lane, true, u.pathI, u.x, u.y, u.id)
            u.pathI = i
            if (hero && e.monsters.any { t -> t.mobaKind == 3 && t.alive && dist(p.x, p.y, Offset(t.x, t.y)) < 760f } && !minionsNear(e, p.x, p.y, false)) return
            walkAlly(u, p, dt, 1f)
            return
        }
        if (hero) {
            u.skillT -= dt
            if (u.skillT <= 0f && hypot(m.x - u.x, m.y - u.y) < 520f) {
                u.skillT = 7f
                u.swing = 1f
                val c = u.look?.charClass?.element?.color?.let { Color(it) } ?: u.kind.color
                e.effects += Effect(EffectType.RING, m.x, m.y, c, 170f, 0.45f)
                e.effects += Effect(EffectType.BURST, m.x, m.y - 30f, c, 120f, 0.5f)
                redFoes(e, m.x, m.y, 180f, true).take(6).forEach { t -> hitRed(e, u, t, 1.8f) }
                return
            }
        }
        val reach = (if (hero) u.kind.reach else if (u.mobaKind == 2) 220f else 70f) + (if (m.mobaKind == 3 || m.mobaKind == 4) 70f else 20f * m.sizeMul)
        val d = hypot(m.x - u.x, m.y - u.y)
        if (d > reach) walkAlly(u, Offset(m.x, m.y), dt, 1f)
        else if (u.cd <= 0f) {
            u.cd = if (hero) u.kind.cd.coerceAtLeast(0.9f) else if (u.mobaKind == 2) 1.5f else 1.2f
            if (u.kind.reach > 150f || u.mobaKind == 2) e.effects += Effect(EffectType.DASH, (u.x + m.x) / 2f, (u.y + m.y) / 2f - 50f, u.kind.color, 40f, 0.25f, atan2(m.y - u.y, m.x - u.x))
            hitRed(e, u, m, 1f)
        }
    }

    private fun walkAlly(u: Ally, p: Offset, dt: Float, mul: Float) {
        val d = hypot(p.x - u.x, p.y - u.y)
        if (d < 5f) return
        val spd = (if (u.mobaKind == 0) 165f else 135f) * mul
        val st = min(d, spd * dt)
        val nx = u.x + (p.x - u.x) / d * st
        val ny = u.y + (p.y - u.y) / d * st
        if (!MobaMap.blocked(nx, ny, 18f)) { u.x = nx; u.y = ny }
        else if (!MobaMap.blocked(nx, u.y, 18f)) u.x = nx
        else if (!MobaMap.blocked(u.x, ny, 18f)) u.y = ny
        u.facingLeft = p.x < u.x
    }

    // ---------------- Unit merah tumbang ----------------

    fun onRedDown(e: FieldEngine, m: FieldMonster) {
        when (m.mobaKind) {
            0 -> {
                blueKills++
                m.respawn = respawnTime(m.def.level)
                m.timer = 0f; m.pathI = 1; m.castT = 0f
                say(e, "Musuh tumbang: ${m.def.name.substringBefore(" ·")}!")
            }
            3 -> {
                m.respawn = 1e9f
                say(e, "Menara musuh hancur! (${MobaMap.laneNames[m.lane]})")
            }
            4 -> {
                m.respawn = 1e9f
                val a = e.arena ?: return
                if (a.result == 0) {
                    a.result = 1
                    e.auto = false
                    e.floats += FloatText("VICTORY!", e.px, e.py - 170f, Color(0xFFFFD54F), true)
                    e.events.onArenaEnd(true)
                }
            }
            5 -> {
                m.respawn = if (m.rank > 0) 90f else 45f
                when (m.tier) {
                    1 -> { lordBuffT = 90f; say(e, "Lord Tanduk kalah! Tim biru +30% serangan 90 detik.", Color(0xFFB388FF)) }
                    2 -> { say(e, "Kadal Purba kalah! Gold tambahan untukmu.", Color(0xFFFFD54F)) }
                }
            }
            else -> m.respawn = 1e9f
        }
    }

    companion object {
        const val MAX_MINIONS = 40
    }
}

/** Mulai PvP Arena (lawan NPC). [size] = jumlah pemain per tim (1, 3, atau 5). */
fun FieldEngine.startMoba(size: Int) {
    navArea = null
    loadRegion(FieldRegions.moba, null)
    val n = size.coerceIn(1, 5)
    arena = ArenaMatch("PvP Arena · $n vs $n", n, "PVP")
    hp = maxHp
    mp = maxMp
    dead = false
    buffs.clear()
    for (i in skillCd.indices) skillCd[i] = 0f
    teleport(MobaMap.blueFountain.x + 200f, MobaMap.blueFountain.y - 200f)
    val mb = MobaMatch(n)
    moba = mb
    mb.start(this)
}
