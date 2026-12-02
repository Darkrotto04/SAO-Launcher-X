package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.Bestiary
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.SkillUnlock
import com.aincrad.launcher.domain.model.MonsterDef
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.Element
import com.aincrad.launcher.domain.model.ScrollSkill
import com.aincrad.launcher.domain.model.Pets
import com.aincrad.launcher.domain.model.element
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Callback dari engine ke ViewModel (persistensi EXP, item, quest). */
interface FieldEvents {
    fun onKill(monster: MonsterDef, dropItemId: String?)
    fun onGather(nodeType: String)
    /** @return true bila potion tersedia & terpakai. */
    fun onUsePotion(itemId: String): Boolean
    fun onDeath()
    /** Pemain melewati gerbang menuju kota atau area open world lain. */
    fun onExit(area: com.aincrad.launcher.ui.world.WorldArea) {}
    /** Pertandingan Colosseum selesai. */
    fun onArenaEnd(win: Boolean) {}
    /** Pemain menyentuh altar save point area ini. */
    fun onSavePoint(area: com.aincrad.launcher.ui.world.WorldArea) {}
}

/** Lawan Colosseum: monster/boss, atau NPC petarung (punya [look]). */
class ArenaFoe(val def: MonsterDef, val rank: Int = 0, val size: Float = 1f, val look: com.aincrad.launcher.domain.model.AvatarLook? = null, val ranged: Boolean = false)

/** Status satu pertandingan Colosseum. result: 0 berjalan, 1 menang, -1 kalah. */
class ArenaMatch(val title: String, val total: Int, val modeLabel: String) {
    var countdown = 3.5f
    var elapsed = 0f
    var result = 0
}

enum class DecorType { TREE, PINE, ROCK, BUSH, FLOWER, GRASS }

class Decor(val type: DecorType, val x: Float, val y: Float, val size: Float, val variant: Int)

enum class NodeType(val id: String, val label: String, val bagItem: String) {
    HERB("herb", "Herbal", BagItems.HERB),
    ORE("ore", "Bijih Tembaga", BagItems.COPPER_ORE),
}

class GatherNode(val id: Int, val type: NodeType, val x: Float, val y: Float) {
    var respawn = 0f
    val available get() = respawn <= 0f
}

enum class MonsterMode { IDLE, WANDER, CHASE, RETURN, DEAD }

/**
 * rank: 0 biasa, 1 mini boss, 2 boss utama. sizeMul: skala gambar.
 * [npc] terisi = petarung manusia (Colosseum), digambar sebagai avatar.
 */
class FieldMonster(
    val id: Int,
    val def: MonsterDef,
    val homeX: Float,
    val homeY: Float,
    val rank: Int = 0,
    val sizeMul: Float = 1f,
    val npc: com.aincrad.launcher.domain.model.AvatarLook? = null,
    val ranged: Boolean = false,
) {
    /** Jarak serang. */
    val reach: Float = when {
        npc != null && ranged -> 240f
        npc != null -> 75f
        rank == 2 -> 95f
        def.isBoss -> 85f
        else -> 55f
    }
    /** Ayunan serangan 0..1 (animasi NPC). */
    var swing = 0f
    var walkPhase = 0f
    /** Skill area (telegraf): sisa waktu cast, total, pusat & jari-jari. */
    var castT = 0f
    var castTotal = 1f
    var castX = 0f
    var castY = 0f
    var castR = 0f
    var skillTimer = 5f
    var enraged = false
    var x = homeX
    var y = homeY
    var hp = def.maxHp
    var mode = MonsterMode.IDLE
    var timer = 0f
    var targetX = homeX
    var targetY = homeY
    var attackCd = 0f
    var hitFlash = 0f
    var respawn = 0f
    var facingLeft = false
    var animPhase = Random.nextFloat() * 6f
    /** Arah hadap halus -1..1 (untuk animasi berbalik), gerak & napas. */
    var face = 1f
    var moving = 0f
    var prevX = homeX
    var prevY = homeY
    val alive get() = mode != MonsterMode.DEAD
    val special get() = rank > 0 || npc != null
}

class FloatText(val text: String, var x: Float, var y: Float, val color: Color, val big: Boolean) {
    var life = 1f
}

enum class EffectType { CLEAVE, SPARK, SLASH, RING, HEAL, BURST, LEVEL, WIND, FIRE, ICE, EARTH, LIGHTNING, HOLY, SHADOW, DASH }

class Effect(val type: EffectType, val x: Float, val y: Float, val color: Color, val radius: Float, val duration: Float, val angle: Float = 0f) {
    var t = 0f
}

/** Skill di bar kanan bawah. */
enum class FieldSkill(val label: String, val cooldown: Float, val mpCost: Int, val unlock: SkillUnlock) {
    CLASS_SKILL("Skill", 5f, 12, SkillUnlock.CLASS),
    WHIRL("Spin", 7f, 10, SkillUnlock.WHIRL),
    FIRST_AID("Heal", 15f, 15, SkillUnlock.FIRST_AID),
    /** Skill dari gulungan (3 slot); cooldown & MP mengikuti [ScrollSkill]. */
    SCROLL_1("Skill 1", 5f, 0, SkillUnlock.CLASS),
    SCROLL_2("Skill 2", 5f, 0, SkillUnlock.CLASS),
    SCROLL_3("Skill 3", 5f, 0, SkillUnlock.CLASS),
    ;
    val scrollSlot: Int get() = when (this) { SCROLL_1 -> 0; SCROLL_2 -> 1; SCROLL_3 -> 2; else -> -1 }
}

/** Buff berbatas waktu (ditampilkan dengan sisa detik). */
class TimedBuff(val name: String, val color: Color, val total: Float, val atk: Float = 0f, val def: Float = 0f, val speed: Float = 0f) {
    var left = total
}

/**
 * Logika game field real-time: gerak pemain, AI monster, combat, skill, gather, auto-hunt.
 * Tidak memakai state Compose; layar memicu redraw lewat frame clock.
 */
class FieldEngine(private val events: FieldEvents, seed: Int = 1406) {

    /** Area open world aktif. Tiap area adalah peta terpisah (lihat [FieldRegions]). */
    var region: FieldRegion = FieldRegions.all.first()
        private set
    /** Naik setiap kali pindah area (layar memakai ini untuk transisi). */
    var regionSerial = 0
        private set
    var worldW = region.w
        private set
    var worldH = region.h
        private set
    var spawnX = region.hub.x
        private set
    var spawnY = region.hub.y
        private set

    /** Alasan gerbang terkunci (null = boleh lewat). Diisi ViewModel sesuai progres kota & lantai. */
    var gateLock: (com.aincrad.launcher.ui.world.WorldArea) -> String? = { null }

    /** Gerbang area ini (cahaya berputar, label tujuan). */
    val gates: List<FieldGate> get() = region.gates
    /** Gerbang yang sedang dimasuki & progres pengisian (0..1). */
    var gateNear: FieldGate? = null
        private set
    var gateCharge = 0f
        private set

    /** Pertandingan Colosseum aktif (null = open world biasa). */
    var arena: ArenaMatch? = null
        private set
    private val arenaLocked get() = arena?.let { it.countdown > 0f || it.result != 0 } ?: false

    var character: CharacterState = CharacterState()
        set(value) {
            val oldMax = field.maxHp
            field = value
            maxHp = value.maxHp
            maxMp = value.maxMp
            if (oldMax != value.maxHp && hp > 0) hp = min(hp + (value.maxHp - oldMax).coerceAtLeast(0), maxHp)
        }

    // ---------------- Pemain ----------------
    var px = spawnX
    var py = spawnY
    var facingLeft = false
    var walking = false
    var walkPhase = 0f
    var maxHp = 150
    var maxMp = 60
    var hp = 150
    var mp = 60
    var attackAnim = 0f
    /** Arah hadap halus (-1 kiri .. 1 kanan) untuk animasi berbalik. */
    var facing = 1f
    /** Arah hadap 3D (radian): 0 = ke bawah layar/menghadap kamera, π/2 = kanan, π = ke atas. */
    var yaw = 0f
    private var yawTarget = 0f
    var combo = 0
    /** Kuda-kuda tempur 0..1 (naik saat ada musuh dekat). */
    var stance = 0f
    private var combatTimer = 0f
    var hurtAnim = 0f
    var dead = false
    var respawnTimer = 0f
    var auto = false
    var targetId: Int? = null
    var attackCd = 0f
    val skillCd = FloatArray(FieldSkill.entries.size)
    var gathering: GatherNode? = null
    var gatherProgress = 0f
    var regenTimer = 0f
    var time = 0f

    // Pet pengikut
    var petX = spawnX - 40f
    var petY = spawnY + 10f

    /** Mode lari: kecepatan x1.5. */
    var running = false
    /** Sisa waktu dash (detik) & arah dash. */
    var dashTime = 0f
    var dashCd = 0f
    private var dashDx = 0f
    private var dashDy = 1f
    /** Tujuan jalan otomatis quest (-1 = tidak ada). */
    var navX = -1f
    var navY = -1f
    private var navHunt = false
    val navigating: Boolean get() = navX >= 0f

    /** Jalan otomatis ke titik (bukan teleport). hunt = mulai AUTO berburu saat tiba. */
    fun navTo(x: Float, y: Float, hunt: Boolean) {
        navArea = null
        navX = x
        navY = y
        navHunt = hunt
        auto = false
        chase = false
        targetId = null
        gathering = null
    }

    private fun navStep(dt: Float): Boolean {
        val d = dist(navX, navY, px, py)
        if (d < 45f) {
            navX = -1f
            if (navHunt) {
                auto = true
                floats += FloatText("Tiba! AUTO berburu", px, py - 120f, Color(0xFFFFD54F), false)
            }
            return false
        }
        val base = atan2(navY - py, navX - px)
        val step = playerSpeed() * dt
        for (off in floatArrayOf(0f, 0.6f, -0.6f, 1.2f, -1.2f, 1.8f, -1.8f)) {
            val a = base + off
            val nx = px + cos(a) * step
            val ny = py + sin(a) * step
            if (!inPond(nx, ny, 24f)) {
                moveBy(cos(a) * step, sin(a) * step)
                return true
            }
        }
        return false
    }

    /** Kejar target setelah menekan SERANG walau target di luar jangkauan. */
    private var chase = false
    private var exitCd = 2f
    private var petCd = 1f

    /** Vektor joystick -1..1 (diisi layar). */
    var joyX = 0f
    var joyY = 0f

    val monsters = mutableListOf<FieldMonster>()
    val nodes = mutableListOf<GatherNode>()
    val decor = mutableListOf<Decor>()
    val floats = mutableListOf<FloatText>()
    val effects = mutableListOf<Effect>()
    var paths: List<List<Offset>> = emptyList()
        private set
    /** Danau/kolam area ini (pusat, jari-jari) atau null. */
    val pond: Pair<Offset, Offset>? get() = region.pondWorld

    private val rnd = Random(seed)
    private var nextId = 0

    // ---------------- Generator area ----------------

    /** Jalan setapak: dari tiap gerbang berkelok ke pusat (alun-alun/landmark) area. */
    private fun buildPaths(r: FieldRegion): List<List<Offset>> {
        val hub = r.hub
        return r.gates.mapIndexed { i, g ->
            val mx = (g.x + hub.x) / 2f
            val my = (g.y + hub.y) / 2f
            val dx = hub.x - g.x
            val dy = hub.y - g.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val bend = ((i * 37 + r.area.ordinal * 11) % 9 - 4) * 140f
            listOf(
                Offset(g.x + g.nx * 200f, g.y + g.ny * 200f),
                Offset(g.x - g.nx * 500f, g.y - g.ny * 500f),
                Offset(mx - dy / len * bend, my + dx / len * bend),
                hub,
            )
        }
    }

    private fun nearPath(x: Float, y: Float, dist: Float): Boolean = paths.any { p ->
        p.zipWithNext().any { (a, b) -> distToSegment(x, y, a, b) < dist }
    }

    private fun inPond(x: Float, y: Float, pad: Float = 0f): Boolean {
        val (c, r) = pond ?: return false
        val dx = (x - c.x) / (r.x + pad)
        val dy = (y - c.y) / (r.y + pad)
        return dx * dx + dy * dy < 1f
    }

    /** Di dalam lantai arena Colosseum (elips). */
    private fun inArenaFloor(x: Float, y: Float, pad: Float = 0f): Boolean {
        val c = FieldRegions.arenaCenter
        val r = FieldRegions.arenaRadius
        val dx = (x - c.x) / (r.x - pad)
        val dy = (y - c.y) / (r.y - pad)
        return dx * dx + dy * dy < 1f
    }

    val inDungeon: Boolean get() = region.landmark == Landmark.LABYRINTH && Dungeon.inside(px, py)

    // ---------------- Bioma & chunk ----------------

    enum class Biome { MEADOW, FOREST, HIGHLAND, SNOW, SHORE }

    private fun h01(ix: Int, iy: Int, seed: Int): Float {
        var h = ix * 374761393 + iy * 668265263 + seed * 982451653
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFFFF) / 16777215f
    }

    /** Value noise halus 0..1. */
    private fun vnoise(x: Float, y: Float, cell: Float, seed: Int): Float {
        val fx = x / cell; val fy = y / cell
        val ix = kotlin.math.floor(fx).toInt(); val iy = kotlin.math.floor(fy).toInt()
        val tx = fx - ix; val ty = fy - iy
        val sx = tx * tx * (3 - 2 * tx); val sy = ty * ty * (3 - 2 * ty)
        val a = h01(ix, iy, seed) + (h01(ix + 1, iy, seed) - h01(ix, iy, seed)) * sx
        val b = h01(ix, iy + 1, seed) + (h01(ix + 1, iy + 1, seed) - h01(ix, iy + 1, seed)) * sx
        return a + (b - a) * sy
    }

    /** Bioma di titik area (dipakai tanah, dekorasi, monster & minimap agar selalu sama). */
    fun biomeAt(x: Float, y: Float): Biome {
        val r = region
        if (r.landmark == Landmark.ARENA) return Biome.SHORE
        if (inPond(x, y, 520f) && !inPond(x, y, 0f)) return Biome.SHORE
        val seed = 3 + r.area.ordinal * 7
        if (r.landmark == Landmark.LAIR && y < r.h * 0.22f + vnoise(x, 0f, 3000f, seed) * 900f) return Biome.SNOW
        val sec = r.secondary
        if (sec != null && vnoise(x, y, 3400f, seed) > 0.86f - r.secondaryAmount) return sec
        if (r.base != Biome.HIGHLAND && vnoise(x, y, 2600f, seed + 1) > 0.8f) return Biome.HIGHLAND
        return r.base
    }

    private class Chunk(val decor: List<Decor>, val nodes: List<GatherNode>, val monsters: List<FieldMonster>)
    private val chunks = HashMap<Long, Chunk>()
    private var lastChunkKey = Long.MIN_VALUE
    private fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) or (cy.toLong() and 0xffffffffL)

    /** Muat chunk di sekitar pemain, lepas yang jauh. Murah: hanya bekerja saat pindah chunk. */
    private fun updateChunks(force: Boolean = false) {
        val cx = (px / CHUNK).toInt()
        val cy = (py / CHUNK).toInt()
        val k = key(cx, cy)
        if (!force && k == lastChunkKey) return
        lastChunkKey = k
        for (dx in -2..2) for (dy in -2..2) {
            val x = cx + dx; val y = cy + dy
            if (x < 0 || y < 0 || x * CHUNK >= worldW || y * CHUNK >= worldH) continue
            val kk = key(x, y)
            if (kk !in chunks) {
                val c = generateChunk(x, y)
                chunks[kk] = c
                decor += c.decor; nodes += c.nodes; monsters += c.monsters
            }
        }
        val far = chunks.keys.filter { kk -> val x = (kk shr 32).toInt(); val y = kk.toInt(); kotlin.math.abs(x - cx) > 3 || kotlin.math.abs(y - cy) > 3 }
        far.forEach { kk ->
            val c = chunks.remove(kk) ?: return@forEach
            decor.removeAll(c.decor.toSet())
            nodes.removeAll(c.nodes.toSet())
            val gone = c.monsters.filter { it.mode != MonsterMode.CHASE }.toSet()
            monsters.removeAll(gone)
            if (targetId != null && gone.any { it.id == targetId }) targetId = null
        }
    }

    /** Skala monster ke level tertentu (stat naik per level di atas level dasarnya). */
    private fun scaledTo(def: MonsterDef, level: Int): MonsterDef {
        val bonus = level - def.level
        if (bonus <= 0) return def.copy(level = level.coerceAtLeast(1))
        return def.copy(
            level = level,
            maxHp = (def.maxHp * (1f + bonus * 0.2f)).toInt(),
            attack = (def.attack * (1f + bonus * 0.1f)).toInt(),
            defense = (def.defense * (1f + bonus * 0.08f)).toInt(),
            exp = (def.exp * (1f + bonus * 0.3f)).toLong(),
            col = (def.col * (1f + bonus * 0.18f)).toLong(),
        )
    }

    private fun subAt(x: Float, y: Float): SubZone = region.zones.minBy { (it.fx * worldW - x).let { d -> d * d } + (it.fy * worldH - y).let { d -> d * d } }

    /** Mini boss (rank 1) & boss utama (rank 2) area ini (posisi tetap, ditandai di minimap). */
    data class BossSpot(val name: String, val baseId: String, val at: Offset, val rank: Int, val level: Int, val drop: String)
    var bosses: List<BossSpot> = emptyList()
        private set

    private fun bossesOf(r: FieldRegion): List<BossSpot> = r.bosses.map { b ->
        val diff = r.zones.firstOrNull { it.id == b.zoneId }?.difficulty ?: 1f
        val lv = if (b.rank == 2) r.maxLv + 4 else r.levelAt(diff) + 3
        BossSpot(b.name, b.baseId, Offset(b.fx * r.w, b.fy * r.h), b.rank, lv, b.uniqueDrop)
    }

    /** Statistik boss dari level & rank. Drop unik kadang-kadang (mini 15%, utama 35%). */
    fun bossDef(baseId: String, name: String, level: Int, rank: Int, drop: String?): MonsterDef {
        val base = scaledTo(Bestiary.floor1.firstOrNull { it.id == baseId } ?: Bestiary.floor1.first(), level)
        return if (rank == 2) base.copy(name = name, maxHp = base.maxHp * 7, attack = (base.attack * 1.8f).toInt(), defense = (base.defense * 1.5f).toInt(),
            exp = base.exp * 15, col = base.col * 15, isBoss = true, dropItemId = drop, dropChance = if (drop != null) 0.35f else 0f)
        else base.copy(name = name, maxHp = (base.maxHp * 3.2f).toInt(), attack = (base.attack * 1.4f).toInt(), defense = (base.defense * 1.25f).toInt(),
            exp = base.exp * 5, col = base.col * 5, isBoss = true, dropItemId = drop, dropChance = if (drop != null) 0.15f else 0f)
    }

    /** Petarung NPC (Colosseum) setara level [level]. */
    fun npcDef(name: String, level: Int, tough: Float = 1f): MonsterDef {
        val base = scaledTo(Bestiary.floor1.first { it.id == "kobold" }, level)
        return base.copy(id = "npc", name = name, maxHp = (base.maxHp * 2.2f * tough).toInt(), attack = (base.attack * 1.25f * tough).toInt(),
            defense = (base.defense * 1.2f).toInt(), exp = base.exp * 3, col = base.col * 3, dropItemId = null, dropChance = 0f)
    }

    /** Sub-zona tempat pemain berada. */
    val zone: FieldZone get() = region.zoneAt(px, py)

    private fun blocked(x: Float, y: Float, pad: Float = 18f): Boolean = when (region.landmark) {
        Landmark.LABYRINTH -> Dungeon.blocked(x, y, pad)
        Landmark.ARENA -> !inArenaFloor(x, y, pad) || FieldRegions.arenaRocks.any { r ->
            val dx = (x - r.x) / (r.r + pad)
            val dy = (y - r.y) / (r.r * FieldRegions.ArenaRock.FLAT + pad)
            dx * dx + dy * dy < 1f
        }
        else -> false
    }

    /** Titik landmark (dijaga bebas dekorasi). */
    private fun nearLandmark(x: Float, y: Float): Boolean {
        val r = region
        if (hypot(x - r.hub.x, y - r.hub.y) < 900f) return true
        if (bosses.any { hypot(x - it.at.x, y - it.at.y) < (if (it.rank == 2) 700f else 260f) }) return true
        if (r.landmark == Landmark.LABYRINTH && x > Dungeon.bounds.left - 250f && x < Dungeon.bounds.right + 250f && y > Dungeon.bounds.top - 250f && y < Dungeon.bounds.bottom + 250f) return true
        return false
    }

    private fun generateChunk(cx: Int, cy: Int): Chunk {
        val reg = region
        val r = Random(cx * 73856093 xor cy * 19349663 xor (1406 + reg.area.ordinal * 7919))
        val x0 = cx * CHUNK; val y0 = cy * CHUNK
        val dec = ArrayList<Decor>(); val nds = ArrayList<GatherNode>(); val mons = ArrayList<FieldMonster>()
        if (reg.landmark == Landmark.ARENA) return Chunk(dec, nds, mons)
        val biome = biomeAt(x0 + CHUNK / 2, y0 + CHUNK / 2)
        fun ok(x: Float, y: Float, pathPad: Float) = x in 40f..(worldW - 40f) && y in 200f..(worldH - 40f) &&
            !nearPath(x, y, pathPad) && !inPond(x, y, 60f) &&
            gates.none { hypot(it.x - x, it.y - y) < 420f } && !nearLandmark(x, y)
        fun place(type: DecorType, n: Int, pad: Float, size: Float = 0.8f) = repeat(n) {
            val x = x0 + r.nextFloat() * CHUNK; val y = y0 + r.nextFloat() * CHUNK
            if (ok(x, y, pad)) dec += Decor(type, x, y, size + r.nextFloat() * 0.5f, r.nextInt(4))
        }
        when (biome) {
            Biome.FOREST -> { place(DecorType.TREE, 45, 90f, 0.9f); place(DecorType.PINE, 30, 90f, 0.9f); place(DecorType.BUSH, 15, 70f); place(DecorType.GRASS, 30, 10f, 0.7f) }
            Biome.MEADOW -> { place(DecorType.TREE, 10, 90f); place(DecorType.BUSH, 10, 70f); place(DecorType.ROCK, 4, 70f); place(DecorType.FLOWER, 35, 10f, 0.7f); place(DecorType.GRASS, 45, 10f, 0.7f) }
            Biome.HIGHLAND -> { place(DecorType.ROCK, 34, 80f, 0.9f); place(DecorType.PINE, 8, 90f); place(DecorType.GRASS, 15, 10f, 0.6f) }
            Biome.SNOW -> { place(DecorType.PINE, 34, 90f, 1f); place(DecorType.ROCK, 10, 80f) }
            Biome.SHORE -> { place(DecorType.BUSH, 6, 60f); place(DecorType.FLOWER, 12, 10f, 0.7f); place(DecorType.GRASS, 20, 10f, 0.7f) }
        }
        // Bahan kumpul
        val oreLand = biome == Biome.HIGHLAND || biome == Biome.SNOW || reg.landmark == Landmark.MINES
        repeat(if (oreLand) 5 else 2) {
            val x = x0 + r.nextFloat() * CHUNK; val y = y0 + r.nextFloat() * CHUNK
            if (ok(x, y, 60f) && !blocked(x, y, 40f)) nds += GatherNode(nextId++, if (oreLand) NodeType.ORE else NodeType.HERB, x, y)
        }
        // Kawanan monster: jenis & level mengikuti sub-zona terdekat
        val sub = subAt(x0 + CHUNK / 2, y0 + CHUNK / 2)
        val baseDef = Bestiary.floor1.firstOrNull { it.id == sub.monsterId } ?: Bestiary.floor1.first()
        val entryDist = hypot(x0 + CHUNK / 2 - spawnX, y0 + CHUNK / 2 - spawnY)
        if (entryDist > 900f && reg.landmark != Landmark.LABYRINTH) repeat(1 + r.nextInt(2)) {
            val gx = x0 + 200f + r.nextFloat() * (CHUNK - 400f); val gy = y0 + 200f + r.nextFloat() * (CHUNK - 400f)
            if (inPond(gx, gy, 200f) || gy < 300f || gates.any { hypot(it.x - gx, it.y - gy) < 700f }) return@repeat
            val lv = reg.levelAt(subAt(gx, gy).difficulty)
            repeat(3 + r.nextInt(3)) {
                val x = gx + r.nextFloat() * 360f - 180f; val y = gy + r.nextFloat() * 360f - 180f
                if (!inPond(x, y, 40f)) mons += FieldMonster(nextId++, scaledTo(baseDef, lv + r.nextInt(3) - 1), x, y)
            }
        }
        // Kamp tetap di pusat tiap sub-zona & penjaga dungeon
        val camps = buildList {
            reg.zones.forEach { z -> add(Triple(z.monsterId, 6, Offset(z.fx * worldW, z.fy * worldH) to reg.levelAt(z.difficulty))) }
            if (reg.landmark == Landmark.LABYRINTH) Dungeon.guards.forEach { (p, n) -> add(Triple("kobold", n, p to reg.levelAt(subAt(p.x, p.y).difficulty))) }
        }
        camps.filter { (_, _, cl) -> val c = cl.first; c.x >= x0 && c.x < x0 + CHUNK && c.y >= y0 && c.y < y0 + CHUNK }.forEach { (id, n, cl) ->
            val (c, lv) = cl
            val def = Bestiary.floor1.firstOrNull { it.id == id } ?: return@forEach
            repeat(n) {
                var x = c.x + r.nextFloat() * 520f - 260f
                var y = c.y + r.nextFloat() * 520f - 260f
                if (blocked(x, y, 30f) || inPond(x, y, 40f)) { x = c.x; y = c.y }
                mons += FieldMonster(nextId++, scaledTo(def, lv + r.nextInt(3) - 1), x, y)
            }
        }
        // Mini boss & boss utama di chunk ini
        bosses.filter { b -> b.at.x >= x0 && b.at.x < x0 + CHUNK && b.at.y >= y0 && b.at.y < y0 + CHUNK }.forEach { b ->
            mons += FieldMonster(nextId++, bossDef(b.baseId, b.name, b.level, b.rank, b.drop), b.at.x, b.at.y, rank = b.rank, sizeMul = if (b.rank == 2) 1.9f else 1.45f)
        }
        return Chunk(dec, nds, mons)
    }

    private val biomeMaps = HashMap<com.aincrad.launcher.ui.world.WorldArea, androidx.compose.ui.graphics.ImageBitmap>()

    /** Peta bioma kecil area aktif untuk minimap & peta (dihitung sekali per area). */
    val biomeMap: androidx.compose.ui.graphics.ImageBitmap
        get() = biomeMaps.getOrPut(region.area) {
            val nw = 160
            val nh = (160 * worldH / worldW).toInt().coerceAtLeast(1)
            val bmp = android.graphics.Bitmap.createBitmap(nw, nh, android.graphics.Bitmap.Config.ARGB_8888)
            for (j in 0 until nh) for (i in 0 until nw) {
                val x = (i + 0.5f) / nw * worldW; val y = (j + 0.5f) / nh * worldH
                val c = when {
                    region.landmark == Landmark.ARENA -> if (inArenaFloor(x, y)) 0xFFE3C48A.toInt() else 0xFF8D7B68.toInt()
                    inPond(x, y) -> 0xFF2E8BC9.toInt()
                    region.landmark == Landmark.LABYRINTH && Dungeon.inside(x, y) -> 0xFF4A4552.toInt()
                    else -> when (biomeAt(x, y)) {
                        Biome.MEADOW -> 0xFF7CB342.toInt()
                        Biome.FOREST -> 0xFF2E6B2A.toInt()
                        Biome.HIGHLAND -> 0xFF9E9079.toInt()
                        Biome.SNOW -> 0xFFE8F1F7.toInt()
                        Biome.SHORE -> 0xFFE3D19D.toInt()
                    }
                }
                bmp.setPixel(i, j, c)
            }
            bmp.asImageBitmap()
        }

    /**
     * Masuk area [r]. Pemain muncul di gerbang yang menuju [from] (area/kota asal),
     * atau gerbang pertama bila tidak ada.
     */
    fun loadRegion(r: FieldRegion, from: com.aincrad.launcher.ui.world.WorldArea?) {
        region = r
        worldW = r.w
        worldH = r.h
        chunks.clear(); decor.clear(); nodes.clear(); monsters.clear(); floats.clear(); effects.clear()
        lastChunkKey = Long.MIN_VALUE
        paths = buildPaths(r)
        bosses = bossesOf(r)
        arena = null
        gateNear = null
        gateCharge = 0f
        val g = from?.let { r.gateTo(it) } ?: r.gates.firstOrNull()
        val p = if (r.landmark == Landmark.ARENA) Offset(FieldRegions.arenaCenter.x - 1400f, FieldRegions.arenaCenter.y)
            else g?.let { Offset(it.entryX, it.entryY) } ?: r.hub
        spawnX = p.x
        spawnY = p.y
        dead = false
        regionSerial++
        teleport(p.x, p.y)
        altarArmed = altar?.let { dist(it.x, it.y, px, py) > 320f } ?: false
        navArea?.let { navToArea(it, navAreaHunt, navMonster) }
    }

    /** Altar save point area aktif (null di arena). */
    val altar: Offset? get() = if (region.landmark == Landmark.ARENA) null else region.altar
    private var altarArmed = true

    /** Login kembali: muncul tepat di depan altar save point area [r]. */
    fun loadAtAltar(r: FieldRegion) {
        navArea = null
        loadRegion(r, null)
        val a = r.altar
        spawnX = a.x
        spawnY = a.y + 160f
        teleport(spawnX, spawnY)
        altarArmed = false
    }

    private fun updateAltar() {
        val a = altar ?: return
        val d = dist(a.x, a.y, px, py)
        if (d > 320f) altarArmed = true
        if (altarArmed && d < 130f && !dead) {
            altarArmed = false
            effects += Effect(EffectType.HOLY, a.x, a.y - 80f, Color(0xFF80DEEA), 160f, 0.9f)
            floats += FloatText("TITIK SIMPAN", a.x, a.y - 260f, Color(0xFF80DEEA), true)
            events.onSavePoint(region.area)
        }
    }

    /** Pindah ke titik dalam area aktif. */
    fun teleport(x: Float, y: Float) {
        px = x.coerceIn(30f, worldW - 30f)
        py = y.coerceIn(60f, worldH - 20f)
        petX = px - 40f
        petY = py + 10f
        targetId = null
        gathering = null
        auto = false
        joyX = 0f
        joyY = 0f
        exitCd = 2f
        chase = false
        updateChunks(force = true)
    }

    // ---------------- Navigasi lintas area ----------------

    /** Tujuan akhir navigasi lintas area (null = tidak ada). */
    var navArea: com.aincrad.launcher.ui.world.WorldArea? = null
        private set
    private var navAreaHunt = false
    private var navMonster: String? = null

    /**
     * Jalan otomatis ke area/kota [area]: bila di area lain, berjalan ke gerbang berikutnya di rute,
     * lalu lanjut otomatis setelah pindah area. [monsterId] = sub-zona tujuan berburu.
     */
    fun navToArea(area: com.aincrad.launcher.ui.world.WorldArea, hunt: Boolean, monsterId: String? = null) {
        if (area == region.area) {
            val p = region.huntSpot(monsterId)
            navTo(p.x, p.y, hunt)
            return
        }
        val route = FieldRegions.route(region.area, area)
        val next = route.getOrNull(1)
        val g = next?.let { region.gateTo(it) }
        if (g == null) {
            floats += FloatText("Tidak ada jalan ke ${area.label}", px, py - 120f, Color(0xFFFF8A80), false)
            return
        }
        navTo(g.x - g.nx * 30f, g.y - g.ny * 30f, false)
        navArea = area
        navAreaHunt = hunt
        navMonster = monsterId
    }

    /** Hentikan semua navigasi otomatis. */
    fun stopNav() {
        navArea = null
        navX = -1f
    }

    /** Titik penanda tujuan di minimap: lokasi di area ini, atau gerbang ke arah [area]. */
    fun markerFor(area: com.aincrad.launcher.ui.world.WorldArea, monsterId: String? = null): Offset? {
        if (area == region.area) return region.huntSpot(monsterId)
        val next = FieldRegions.route(region.area, area).getOrNull(1) ?: return null
        return region.gateTo(next)?.let { Offset(it.x, it.y) }
    }

    /** Titik masuk saat keluar dari kota [city] ke area ini. */
    fun entryFor(city: com.aincrad.launcher.ui.world.WorldArea): Offset =
        region.gateTo(city)?.let { Offset(it.entryX, it.entryY) } ?: Offset(spawnX, spawnY)

    /** Area field aktif (label HUD). */
    fun areaNear(): com.aincrad.launcher.ui.world.WorldArea = region.area

    // ---------------- Colosseum ----------------

    /** Mulai pertandingan Colosseum melawan [foes] (hitung mundur 3 detik). */
    fun startArena(title: String, modeLabel: String, foes: List<ArenaFoe>) {
        navArea = null
        loadRegion(FieldRegions.arena, null)
        arena = ArenaMatch(title, foes.size, modeLabel)
        hp = maxHp
        mp = maxMp
        dead = false
        buffs.clear()
        for (i in skillCd.indices) skillCd[i] = 0f
        val c = FieldRegions.arenaCenter
        teleport(c.x - 1400f, c.y)
        yawTarget = (Math.PI / 2).toFloat()
        facingLeft = false
        foes.forEachIndexed { i, f ->
            val y = c.y + (i - (foes.size - 1) / 2f) * 360f
            monsters += FieldMonster(nextId++, f.def, c.x + 1300f, y, rank = f.rank, sizeMul = f.size, npc = f.look, ranged = f.ranged).also {
                it.facingLeft = true
                it.face = -1f
                it.skillTimer = 4f + i
            }
        }
    }

    /** Keluar dari pertandingan (menyerah / selesai). */
    fun leaveArena() {
        arena = null
        monsters.clear()
        effects.clear()
        // Colosseum tanpa penalti: pulih penuh
        dead = false
        hp = maxHp
        mp = maxMp
        targetId = null
        auto = false
    }

    fun toggleRun() {
        running = !running
        floats += FloatText(if (running) "LARI" else "JALAN", px, py - 120f, Color(0xFFFFD54F), false)
    }

    /** Dash cepat ke arah joystick / hadap. */
    fun dash() {
        if (dead || dashCd > 0f) return
        val jl = hypot(joyX, joyY)
        if (jl > 0.15f) {
            dashDx = joyX / jl
            dashDy = joyY / jl
        } else {
            dashDx = sin(yaw)
            dashDy = cos(yaw)
        }
        dashTime = 0.22f
        dashCd = 1.1f
        gathering = null
        effects += Effect(EffectType.DASH, px, py - 40f, Color(0xFF80DEEA), 60f, 0.35f, atan2(dashDy, dashDx))
    }

    fun scrollOf(skill: FieldSkill) = if (skill.scrollSlot >= 0) character.scrollSlots[skill.scrollSlot] else null

    fun cooldownOf(skill: FieldSkill): Float =
        if (skill.scrollSlot >= 0) scrollOf(skill)?.cooldown ?: 5f else skill.cooldown

    /** Buff aktif berbatas waktu. */
    val buffs = mutableListOf<TimedBuff>()
    fun addBuff(b: TimedBuff) {
        buffs.removeAll { it.name == b.name }
        buffs += b
        floats += FloatText(b.name, px, py - 150f, b.color, false)
    }
    private val buffAtk get() = 1f + buffs.sumOf { it.atk.toDouble() }.toFloat()
    private val buffDef get() = buffs.sumOf { it.def.toDouble() }.toFloat().coerceAtMost(0.7f)
    val buffSpeed get() = 1f + buffs.sumOf { it.speed.toDouble() }.toFloat()

    private fun elementFx(el: Element, x: Float, y: Float, radius: Float, angle: Float = 0f) {
        val type = when (el) {
            Element.WIND -> EffectType.WIND
            Element.FIRE -> EffectType.FIRE
            Element.ICE -> EffectType.ICE
            Element.EARTH -> EffectType.EARTH
            Element.LIGHTNING -> EffectType.LIGHTNING
            Element.HOLY -> EffectType.HOLY
            Element.SHADOW -> EffectType.SHADOW
        }
        effects += Effect(type, x, y, Color(el.color), radius, if (el == Element.LIGHTNING) 0.45f else 0.7f, angle)
    }

    private fun castScroll(def: ScrollSkill): Boolean {
        val center: Offset
        val targets: List<FieldMonster>
        if (def.selfCentered) {
            center = Offset(px, py)
            targets = monsters.filter { it.alive && dist(it.x, it.y, px, py) < def.radius }
            if (targets.isEmpty() && def != ScrollSkill.BLACK_ROSE) {
                floats += FloatText("Tidak ada musuh dekat", px, py - 110f, Color.White, false)
                return false
            }
        } else {
            val t = acquireTarget(360f) ?: run {
                floats += FloatText("Tidak ada target", px, py - 110f, Color.White, false)
                return false
            }
            faceToward(t.x, t.y)
            facingLeft = t.x < px
            center = Offset(t.x, t.y)
            targets = if (def.radius > 0f) monsters.filter { it.alive && dist(it.x, it.y, t.x, t.y) < def.radius } else listOf(t)
        }
        floats += FloatText(def.label, px, py - 130f, Color(def.element.color), false)
        elementFx(def.element, center.x, center.y - 30f, if (def.radius > 0f) def.radius else 80f, atan2(center.y - py, center.x - px))
        val power = character.attack + character.totalOf(StatType.INT) * 2
        targets.forEach { m ->
            val dmg = (rollDamage(power, m.def.defense) * def.multiplier).roundToInt()
            damageMonster(m, dmg, false)
            if (def.element == Element.ICE) m.attackCd = max(m.attackCd, 2f)
            if (def.element == Element.EARTH) m.attackCd = max(m.attackCd, 1f)
            aggro(m)
        }
        if (def == ScrollSkill.HOLY_LANCE) {
            val heal = (maxHp * 0.10f).roundToInt()
            hp = min(maxHp, hp + heal)
            floats += FloatText("+$heal", px, py - 110f, Color(0xFF69F0AE), true)
        }
        return true
    }

    // ---------------- Input ----------------

    fun pressAttack() {
        if (dead || arenaLocked) return
        gathering = null
        val target = acquireTarget(attackRange() + 420f)
        if (target == null) {
            // Tetap ayunkan senjata agar tombol terasa responsif
            if (attackCd <= 0f) {
                attackCd = 0.4f
                attackAnim = 1f
                combo++
                effects += Effect(EffectType.SLASH, px + sin(yaw) * 50f, py - 40f + cos(yaw) * 30f, Color.White, 46f, 0.22f, atan2(cos(yaw), sin(yaw)))
            }
            return
        }
        targetId = target.id
        chase = true
        tryAttack(target)
    }

    fun pressSkill(skill: FieldSkill) {
        if (dead || arenaLocked) return
        val i = skill.ordinal
        if (skillCd[i] > 0f) return
        if (!skillUnlocked(skill)) {
            floats += FloatText("Terbuka di LV ${skill.unlock.level}", px, py - 110f, Color(0xFFFFD54F), false)
            return
        }
        val scroll = if (skill.scrollSlot >= 0) scrollOf(skill) ?: run {
            floats += FloatText("Slot kosong: atur di menu Skill", px, py - 110f, Color(0xFFFFD54F), false)
            return
        } else null
        val cost = when {
            skill == FieldSkill.CLASS_SKILL -> character.charClass.skillMpCost
            scroll != null -> scroll.mpCost
            else -> skill.mpCost
        }
        if (mp < cost) {
            floats += FloatText("MP kurang", px, py - 110f, Color(0xFF64B5F6), false)
            return
        }
        when (skill) {
            FieldSkill.CLASS_SKILL -> {
                val target = acquireTarget(attackRange() + 120f)
                if (target == null && character.charClass != CharClass.CLERIC) return
                castClassSkill(target)
            }
            FieldSkill.SCROLL_1, FieldSkill.SCROLL_2, FieldSkill.SCROLL_3 -> {
                if (scroll == null || !castScroll(scroll)) return
                // Buff elemen dari gulungan
                when (scroll.element) {
                    Element.WIND -> addBuff(TimedBuff("Angin Kencang", Color(0xFF80CBC4), 8f, speed = 0.25f))
                    Element.EARTH -> addBuff(TimedBuff("Kulit Batu", Color(0xFFA1887F), 10f, def = 0.25f))
                    Element.HOLY -> addBuff(TimedBuff("Perisai Cahaya", Color(0xFFFFF59D), 8f, def = 0.2f))
                    Element.FIRE -> addBuff(TimedBuff("Semangat Api", Color(0xFFFF7043), 8f, atk = 0.15f))
                    Element.LIGHTNING -> addBuff(TimedBuff("Refleks Petir", Color(0xFFFFEB3B), 6f, speed = 0.15f, atk = 0.1f))
                    Element.SHADOW -> addBuff(TimedBuff("Aura Dark Knight", Color(0xFFB388FF), 12f, atk = 0.3f))
                    Element.ICE -> addBuff(TimedBuff("Zirah Es", Color(0xFF81D4FA), 8f, def = 0.15f))
                }
            }
            FieldSkill.WHIRL -> {
                addBuff(TimedBuff("Amarah", Color(0xFFFFB74D), 6f, atk = 0.15f))
                effects += Effect(EffectType.RING, px, py - 20f, Color(0xFFFFD54F), 150f, 0.45f)
                effects += Effect(EffectType.WIND, px, py - 20f, Color(0xFF80CBC4), 150f, 0.5f)
                monsters.filter { it.alive && dist(it.x, it.y, px, py) < 150f }.forEach {
                    damageMonster(it, (rollDamage(character.attack, it.def.defense) * 1.5f).roundToInt(), false)
                    aggro(it)
                }
            }
            FieldSkill.FIRST_AID -> {
                val heal = (maxHp * 0.25f).roundToInt()
                hp = min(maxHp, hp + heal)
                effects += Effect(EffectType.HEAL, px, py - 40f, Color(0xFF69F0AE), 70f, 0.8f)
                floats += FloatText("+$heal", px, py - 120f, Color(0xFF69F0AE), true)
            }
        }
        mp -= cost
        skillCd[i] = cooldownOf(skill)
        attackAnim = 1f
        combo++
        combatTimer = 3f
    }

    fun usePotion(itemId: String) {
        if (dead) return
        val isHp = itemId == BagItems.HP_POTION
        if (isHp && hp >= maxHp) return
        if (!isHp && mp >= maxMp) return
        if (!events.onUsePotion(itemId)) {
            floats += FloatText("Potion habis", px, py - 110f, Color.White, false)
            return
        }
        val ratio = if (isHp && character.race == Race.ANGEL) 0.55f else 0.4f
        if (isHp) {
            val heal = (maxHp * ratio).roundToInt()
            hp = min(maxHp, hp + heal)
            floats += FloatText("+$heal", px, py - 120f, Color(0xFF69F0AE), true)
        } else {
            val gain = (maxMp * 0.5f).roundToInt()
            mp = min(maxMp, mp + gain)
            floats += FloatText("+$gain MP", px, py - 120f, Color(0xFF64B5F6), true)
        }
        effects += Effect(EffectType.HEAL, px, py - 40f, if (isHp) Color(0xFFFF8A80) else Color(0xFF82B1FF), 60f, 0.6f)
    }

    /** Node gather terdekat yang bisa dikerjakan (untuk tombol Gather). */
    fun nearbyNode(): GatherNode? = nodes.filter { it.available && dist(it.x, it.y, px, py) < 80f }.minByOrNull { dist(it.x, it.y, px, py) }

    fun startGather() {
        if (dead) return
        val node = nearbyNode() ?: return
        gathering = node
        gatherProgress = 0f
    }

    val target: FieldMonster? get() = targetId?.let { id -> monsters.firstOrNull { it.id == id && it.alive } }

    // ---------------- Update ----------------

    fun update(dt: Float) {
        time += dt
        floats.forEach { it.life -= dt; it.y -= 60f * dt }
        floats.removeAll { it.life <= 0f }
        effects.forEach { it.t += dt }
        effects.removeAll { it.t >= it.duration }
        attackAnim = max(0f, attackAnim - dt * ATTACK_RATE)
        hurtAnim = max(0f, hurtAnim - dt * 3f)
        combatTimer = max(0f, combatTimer - dt)
        val wantStance = if (combatTimer > 0f || (target != null && !walking)) 1f else 0f
        stance += (wantStance - stance) * min(1f, dt * 6f)
        val wantFacing = if (facingLeft) -1f else 1f
        facing += (wantFacing - facing) * min(1f, dt * 14f)
        var dYaw = yawTarget - yaw
        while (dYaw > Math.PI) dYaw -= (2 * Math.PI).toFloat()
        while (dYaw < -Math.PI) dYaw += (2 * Math.PI).toFloat()
        yaw += dYaw * min(1f, dt * 12f)
        for (i in skillCd.indices) skillCd[i] = max(0f, skillCd[i] - dt)
        buffs.forEach { it.left -= dt }
        buffs.removeAll { it.left <= 0f }
        attackCd = max(0f, attackCd - dt)
        dashCd = max(0f, dashCd - dt)
        exitCd = max(0f, exitCd - dt)
        arena?.let { a ->
            if (a.countdown > 0f) {
                val before = a.countdown
                a.countdown -= dt
                if (kotlin.math.ceil(before) != kotlin.math.ceil(a.countdown) && a.countdown > 0.5f) {
                    floats += FloatText("${kotlin.math.ceil(a.countdown).toInt()}", px, py - 170f, Color(0xFFFFD54F), true)
                }
                if (a.countdown <= 0f) {
                    floats += FloatText("FIGHT!", px, py - 170f, Color(0xFFFF5252), true)
                    monsters.forEach { if (it.alive) it.mode = MonsterMode.CHASE }
                }
            } else if (a.result == 0) {
                a.elapsed += dt
                if (monsters.none { it.alive }) {
                    a.result = 1
                    auto = false
                    floats += FloatText("VICTORY!", px, py - 170f, Color(0xFFFFD54F), true)
                    events.onArenaEnd(true)
                }
            }
        }

        if (dead) {
            respawnTimer -= dt
            if (respawnTimer <= 0f) respawn()
            updateMonsters(dt)
            return
        }

        // Regenerasi pelan di luar combat
        regenTimer += dt
        if (regenTimer > 2f) {
            regenTimer = 0f
            val inCombat = monsters.any { it.mode == MonsterMode.CHASE }
            if (!inCombat) {
                hp = min(maxHp, hp + max(1, maxHp / 40))
                mp = min(maxMp, mp + max(1, maxMp / 30))
            } else {
                mp = min(maxMp, mp + 1)
            }
        }

        // Gerak manual
        val joyLen = hypot(joyX, joyY)
        var moved = false
        if (dashTime > 0f) {
            dashTime -= dt
            val sp = playerSpeed() * 3.4f
            moveBy(dashDx * sp * dt, dashDy * sp * dt)
            if ((time * 30f).toInt() % 2 == 0) effects += Effect(EffectType.DASH, px, py - 40f, Color(0xFF80DEEA), 40f, 0.25f, atan2(dashDy, dashDx))
            moved = true
        } else if (joyLen > 0.15f) {
            gathering = null
            chase = false
            navX = -1f
            navArea = null
            val speed = playerSpeed() * min(1f, joyLen)
            moveBy(joyX / joyLen * speed * dt, joyY / joyLen * speed * dt)
            moved = true
        } else if (navigating) {
            moved = navStep(dt)
        } else if (auto) {
            moved = autoStep(dt)
        } else {
            target?.let { t ->
                val d = dist(t.x, t.y, px, py)
                if (d <= attackRange()) {
                    if (attackCd <= 0f) tryAttack(t)
                } else if (chase && d < 900f) {
                    val speed = playerSpeed()
                    moveBy((t.x - px) / d * speed * dt, (t.y - py) / d * speed * dt)
                    moved = true
                } else {
                    chase = false
                }
            }
        }
        updateGates(dt)
        updateAltar()
        walking = moved
        updateChunks()
        if (moved) walkPhase += dt * 9f * (playerSpeed() / 230f).coerceIn(0.8f, 1.6f)

        // Gathering
        gathering?.let { node ->
            if (!node.available || dist(node.x, node.y, px, py) > 90f) {
                gathering = null
            } else {
                gatherProgress += dt / GATHER_TIME
                if (gatherProgress >= 1f) {
                    node.respawn = 25f
                    gathering = null
                    floats += FloatText("+1 ${node.type.label}", px, py - 120f, Color(0xFFFFF176), true)
                    effects += Effect(EffectType.BURST, node.x, node.y - 20f, Color(0xFFFFF176), 50f, 0.5f)
                    events.onGather(node.type.id)
                }
            }
        }
        nodes.forEach { if (it.respawn > 0f) it.respawn -= dt }

        updateMonsters(dt)

        // Pet mengikuti
        val pTargetX = px + (if (facingLeft) 46f else -46f)
        val pTargetY = py - 10f
        petX += (pTargetX - petX) * min(1f, dt * 4f)
        petY += (pTargetY - petY) * min(1f, dt * 4f)

        // Pet ikut bertarung
        petCd = max(0f, petCd - dt)
        val pd = character.petDef
        if (pd != null && !dead && petCd <= 0f) {
            val t = target?.takeIf { dist(it.x, it.y, px, py) < 380f }
                ?: monsters.filter { it.alive && it.mode == MonsterMode.CHASE && dist(it.x, it.y, px, py) < 320f }.minByOrNull { dist(it.x, it.y, px, py) }
            if (t != null) {
                petCd = 1.6f
                val atk = character.petAttackOf(pd, character.petProgress ?: com.aincrad.launcher.domain.model.PetProgress())
                val dmg = max(1, (atk * (0.85f + rnd.nextFloat() * 0.3f) - t.def.defense * 0.3f).roundToInt())
                elementFx(pd.element, t.x, t.y - 30f, 45f)
                damageMonster(t, dmg, false)
            }
        }
    }

    private fun autoStep(dt: Float): Boolean {
        // Pakai potion otomatis
        if (hp < maxHp * 0.35f && (character.bag[BagItems.HP_POTION] ?: 0) > 0) usePotion(BagItems.HP_POTION)
        if (hp < maxHp * 0.5f && skillCd[FieldSkill.FIRST_AID.ordinal] <= 0f && mp >= FieldSkill.FIRST_AID.mpCost) pressSkill(FieldSkill.FIRST_AID)

        val t = target ?: monsters
            .filter { it.alive && (arena != null || !it.def.isBoss) && dist(it.x, it.y, px, py) < (if (arena != null) 9999f else 700f) }
            .minByOrNull { dist(it.x, it.y, px, py) }
            ?.also { targetId = it.id }
            ?: return false
        val d = dist(t.x, t.y, px, py)
        return if (d > attackRange() * 0.9f) {
            val speed = playerSpeed()
            moveBy((t.x - px) / d * speed * dt, (t.y - py) / d * speed * dt)
            true
        } else {
            facingLeft = t.x < px
            if (skillCd[FieldSkill.CLASS_SKILL.ordinal] <= 0f && mp >= character.charClass.skillMpCost) {
                pressSkill(FieldSkill.CLASS_SKILL)
            } else if (attackCd <= 0f) {
                tryAttack(t)
            }
            false
        }
    }

    private fun updateMonsters(dt: Float) {
        val arenaWait = arena?.let { it.countdown > 0f } ?: false
        monsters.forEach { m ->
            m.swing = max(0f, m.swing - dt * ATTACK_RATE)
            m.hitFlash = max(0f, m.hitFlash - dt * 4f)
            m.attackCd = max(0f, m.attackCd - dt)
            m.animPhase += dt * (if (m.mode == MonsterMode.CHASE) 9f else 4f)
            // Animasi halus: berbalik bertahap, deteksi gerak
            val wantFace = if (m.facingLeft) -1f else 1f
            m.face += (wantFace - m.face) * min(1f, dt * 9f)
            val mv = if (dt > 0f) hypot(m.x - m.prevX, m.y - m.prevY) / dt else 0f
            m.moving += ((if (mv > 5f) 1f else 0f) - m.moving) * min(1f, dt * 8f)
            m.prevX = m.x; m.prevY = m.y
            if (m.mode == MonsterMode.DEAD) {
                m.respawn -= dt
                if (m.respawn <= 0f) {
                    m.hp = m.def.maxHp
                    m.x = m.homeX
                    m.y = m.homeY
                    m.mode = MonsterMode.IDLE
                }
                return@forEach
            }
            if (arenaWait) return@forEach
            if (m.moving > 0.3f) m.walkPhase += dt * 9f
            val dPlayer = dist(m.x, m.y, px, py)
            val aggroRange = if (arena != null) 99999f else if (m.def.isBoss) 320f else 200f
            // Skill area boss / NPC: telegraf lingkaran merah, menghindar dengan DASH
            if (m.castT > 0f) {
                m.castT -= dt
                if (m.castT <= 0f) resolveCast(m)
                return@forEach
            }
            when (m.mode) {
                MonsterMode.IDLE -> {
                    m.timer -= dt
                    if (!dead && dPlayer < aggroRange && m.def.level >= 3) m.mode = MonsterMode.CHASE
                    else if (m.timer <= 0f) {
                        m.mode = MonsterMode.WANDER
                        m.targetX = (m.homeX + rnd.nextFloat() * 240f - 120f).coerceIn(40f, worldW - 40f)
                        m.targetY = (m.homeY + rnd.nextFloat() * 240f - 120f).coerceIn(40f, worldH - 40f)
                        m.timer = 2f + rnd.nextFloat() * 3f
                    }
                }
                MonsterMode.WANDER -> {
                    if (!dead && dPlayer < aggroRange && m.def.level >= 3) {
                        m.mode = MonsterMode.CHASE
                    } else if (stepToward(m, m.targetX, m.targetY, 45f * dt)) {
                        m.mode = MonsterMode.IDLE
                        m.timer = 1.5f + rnd.nextFloat() * 2.5f
                    }
                }
                MonsterMode.CHASE -> {
                    val leash = dist(m.x, m.y, m.homeX, m.homeY)
                    val maxLeash = if (arena != null) 99999f else if (m.rank == 2) 1100f else if (m.rank == 1) 850f else 650f
                    if (dead || leash > maxLeash) {
                        if (arena == null) m.mode = MonsterMode.RETURN
                    } else {
                        if (m.rank == 2 && !m.enraged && m.hp < m.def.maxHp / 2) {
                            m.enraged = true
                            floats += FloatText("${m.def.name} MENGAMUK!", m.x, m.y - 220f, Color(0xFFFF1744), true)
                            effects += Effect(EffectType.RING, m.x, m.y - 30f, Color(0xFFFF1744), 260f, 0.7f)
                        }
                        if (m.special) {
                            m.skillTimer -= dt
                            if (m.skillTimer <= 0f && dPlayer < 620f) {
                                startCast(m)
                                return@forEach
                            }
                        }
                        val spd = (if (m.npc != null) 150f else if (m.def.isBoss) 95f else 115f) * (if (m.enraged) 1.3f else 1f)
                        if (dPlayer > m.reach) {
                            stepToward(m, px, py, spd * dt)
                        } else if (m.attackCd <= 0f) {
                            m.attackCd = (if (m.npc != null) 1.15f else if (m.def.isBoss) 1.6f else 1.4f) * (if (m.enraged) 0.65f else 1f)
                            m.facingLeft = px < m.x
                            monsterAttack(m)
                        }
                    }
                }
                MonsterMode.RETURN -> {
                    m.hp = min(m.def.maxHp, m.hp + (m.def.maxHp * dt * 0.5f).toInt() + 1)
                    if (stepToward(m, m.homeX, m.homeY, 160f * dt, ghost = true)) m.mode = MonsterMode.IDLE
                }
                MonsterMode.DEAD -> Unit
            }
        }
    }

    /** Mulai skill area: lingkaran telegraf di posisi pemain. */
    private fun startCast(m: FieldMonster) {
        m.castTotal = when { m.rank == 2 -> if (m.enraged) 1.0f else 1.3f; m.npc != null -> 0.9f; else -> 1.1f }
        m.castT = m.castTotal
        m.castR = when { m.rank == 2 -> 280f; m.npc != null -> 160f; else -> 180f }
        m.castX = px
        m.castY = py
        m.skillTimer = (when { m.rank == 2 -> 7f; m.npc != null -> 6.5f; else -> 9f }) * (if (m.enraged) 0.6f else 1f)
        m.facingLeft = px < m.x
        m.swing = 1f
        floats += FloatText("AWAS! " + when { m.rank == 2 -> "Hantaman Bumi"; m.npc != null -> m.npc.charClass.skillName; else -> "Serangan Area" },
            m.x, m.y - monsterLabelY(m), Color(0xFFFF8A80), false)
    }

    private fun monsterLabelY(m: FieldMonster) = if (m.npc != null) 190f else 150f * m.sizeMul

    /** Akhir cast: kena bila pemain masih di dalam lingkaran. */
    private fun resolveCast(m: FieldMonster) {
        val el = m.npc?.charClass?.element ?: if (m.rank == 2) Element.EARTH else Element.FIRE
        elementFx(el, m.castX, m.castY - 20f, m.castR, 0f)
        effects += Effect(EffectType.RING, m.castX, m.castY, Color(0xFFFF5252), m.castR, 0.4f)
        if (dead) return
        if (dist(px, py, m.castX, m.castY) < m.castR + 10f) {
            val mul = when { m.rank == 2 -> 2.4f; m.npc != null -> 2.0f; else -> 1.8f }
            val dmg = (rollDamage((m.def.attack * mul).roundToInt(), character.defense) * (1f - buffDef)).roundToInt().coerceAtLeast(1)
            hitPlayer(dmg, m)
        } else {
            floats += FloatText("MENGHINDAR!", px, py - 130f, Color(0xFF80DEEA), false)
        }
    }

    // ---------------- Gerbang ----------------

    /** Berdiri di lingkaran gerbang ±1 detik untuk pindah (bisa batal dengan menjauh). */
    private fun updateGates(dt: Float) {
        if (arena != null) return
        val g = gates.firstOrNull { dist(it.x, it.y, px, py) < 140f }
        if (g == null || exitCd > 0f || dead) {
            gateNear = g
            gateCharge = max(0f, gateCharge - dt * 3f)
            return
        }
        if (g !== gateNear) gateCharge = 0f
        gateNear = g
        val lock = gateLock(g.target)
        if (lock != null) {
            if (gateCharge == 0f) floats += FloatText(lock, px, py - 140f, Color(0xFFFF8A80), false)
            gateCharge = 0.001f
            return
        }
        gateCharge += dt / GATE_TIME
        if (gateCharge >= 1f) {
            gateCharge = 0f
            exitCd = 3f
            joyX = 0f
            joyY = 0f
            effects += Effect(EffectType.HOLY, g.x, g.y - 60f, Color(0xFF80DEEA), 160f, 0.8f)
            events.onExit(g.target)
        }
    }

    // ---------------- Combat ----------------

    fun attackRange(): Float = when (character.charClass) {
        CharClass.ARCHER -> 280f
        CharClass.MAGE -> 240f
        CharClass.CLERIC -> 120f
        else -> 75f
    }

    val mounted: Boolean get() = character.mountDef != null

    private fun faceToward(x: Float, y: Float) {
        if (x != px || y != py) yawTarget = atan2(x - px, y - py)
    }

    fun skillUnlocked(skill: FieldSkill): Boolean = character.skillUnlocked(skill.unlock)

    private fun playerSpeed(): Float = (210f + character.totalOf(StatType.AGI) * 2f) * (1f + (character.mountDef?.speedBonus ?: 0f)) * (if (running) 1.5f else 1f) * buffSpeed

    private fun acquireTarget(range: Float): FieldMonster? {
        target?.let { if (dist(it.x, it.y, px, py) <= range) return it }
        return monsters.filter { it.alive && dist(it.x, it.y, px, py) <= range }.minByOrNull { dist(it.x, it.y, px, py) }
    }

    private fun tryAttack(t: FieldMonster) {
        if (arenaLocked) return
        val d = dist(t.x, t.y, px, py)
        facingLeft = t.x < px
        if (d > attackRange()) {
            targetId = t.id
            return
        }
        if (attackCd > 0f) return
        attackCd = 0.65f
        attackAnim = 1f
        combo++
        combatTimer = 3f
        val critChance = 0.05f + character.totalOf(StatType.DEX) * 0.01f + when (character.charClass) {
            CharClass.ASSASSIN -> 0.10f
            CharClass.ARCHER -> 0.05f
            else -> 0f
        }
        faceToward(t.x, t.y)
        val crit = rnd.nextFloat() < critChance
        val dmg = rollDamage(character.attack, t.def.defense) * (if (crit) 2 else 1)
        val angle = atan2(t.y - py, t.x - px)
        val slashCol = Color(character.charClass.element.color)
        effects += Effect(EffectType.SLASH, t.x, t.y - 30f, Color.White, 46f, 0.22f, angle)
        effects += Effect(EffectType.SPARK, t.x, t.y - 40f, slashCol, 34f, 0.3f, angle)
        damageMonster(t, dmg, crit)
        aggro(t)
        // Serangan menyapu: ikut mengenai monster lain di dalam busur depan (jarak dekat) atau tembus (busur/sihir)
        val ranged = character.charClass == CharClass.ARCHER || character.charClass == CharClass.MAGE
        val reach = if (ranged) attackRange() else attackRange() + 40f
        val extra = monsters.filter { m ->
            m !== t && m.alive && dist(m.x, m.y, px, py) < reach && run {
                var da = atan2(m.y - py, m.x - px) - angle
                while (da > Math.PI.toFloat()) da -= (2 * Math.PI).toFloat()
                while (da < -Math.PI.toFloat()) da += (2 * Math.PI).toFloat()
                kotlin.math.abs(da) < (if (ranged) 0.25f else 1.1f)
            }
        }.sortedBy { dist(it.x, it.y, px, py) }.take(if (ranged) 2 else 4)
        if (extra.isNotEmpty() || combo % 3 == 0) {
            effects += Effect(EffectType.CLEAVE, px, py - 40f, slashCol, reach, 0.28f, angle)
        }
        extra.forEach { m ->
            val c2 = rnd.nextFloat() < critChance
            damageMonster(m, ((rollDamage(character.attack, m.def.defense) * (if (c2) 2 else 1)) * 0.65f).roundToInt().coerceAtLeast(1), c2)
            effects += Effect(EffectType.SPARK, m.x, m.y - 40f, slashCol, 28f, 0.3f, atan2(m.y - py, m.x - px))
            aggro(m)
        }
        if (extra.size >= 2) floats += FloatText("MULTI x${extra.size + 1}", px, py - 150f, Color(0xFFFFD54F), true)
    }

    private fun castClassSkill(t: FieldMonster?) {
        val cls = character.charClass
        val color = when (cls) {
            CharClass.MAGE -> Color(0xFFFF7043)
            CharClass.CLERIC -> Color(0xFFFFF59D)
            CharClass.ASSASSIN -> Color(0xFFB388FF)
            CharClass.ARCHER -> Color(0xFF80DEEA)
            CharClass.KNIGHT -> Color(0xFF90CAF9)
            CharClass.SWORDSMAN -> Color(0xFF4FC3F7)
        }
        floats += FloatText(cls.skillName, px, py - 130f, color, false)
        when (cls) {
            CharClass.KNIGHT -> addBuff(TimedBuff("Benteng Ksatria", Color(0xFF90CAF9), 8f, def = 0.3f))
            CharClass.CLERIC -> addBuff(TimedBuff("Berkat Suci", Color(0xFFFFF59D), 10f, def = 0.15f, atk = 0.1f))
            CharClass.ASSASSIN -> addBuff(TimedBuff("Langkah Bayangan", Color(0xFFB388FF), 5f, speed = 0.3f))
            else -> Unit
        }
        if (cls == CharClass.CLERIC) {
            val heal = (maxHp * 0.35f).roundToInt()
            hp = min(maxHp, hp + heal)
            effects += Effect(EffectType.HEAL, px, py - 40f, color, 90f, 0.9f)
            elementFx(Element.HOLY, px, py - 40f, 110f)
            floats += FloatText("+$heal", px, py - 110f, Color(0xFF69F0AE), true)
            t?.let { damageMonster(it, max(1, character.totalOf(StatType.INT) * 2), false); aggro(it) }
            return
        }
        t ?: return
        facingLeft = t.x < px
        faceToward(t.x, t.y)
        val base = rollDamage(character.attack, t.def.defense)
        val dmg = when (cls) {
            CharClass.SWORDSMAN -> (base * 2.4f).roundToInt()
            CharClass.KNIGHT -> (base * 1.8f).roundToInt()
            CharClass.ASSASSIN -> (base * 2.6f).roundToInt()
            CharClass.MAGE -> max(1, (character.totalOf(StatType.INT) * 4 * (0.9f + rnd.nextFloat() * 0.2f) - t.def.defense * 0.25f).roundToInt())
            CharClass.ARCHER -> (rollDamage(character.attack, 0) * 2.2f).roundToInt()
            CharClass.CLERIC -> 0
        }
        effects += Effect(EffectType.BURST, t.x, t.y - 30f, color, 70f, 0.5f)
        elementFx(cls.element, t.x, t.y - 30f, 90f, atan2(t.y - py, t.x - px))
        if (cls == CharClass.SWORDSMAN || cls == CharClass.ASSASSIN) {
            effects += Effect(EffectType.SLASH, t.x, t.y - 30f, color, 70f, 0.3f, atan2(t.y - py, t.x - px))
        }
        damageMonster(t, dmg, cls == CharClass.ASSASSIN)
        // Ledakan skill ke monster di sekitar target
        val splash = when (cls) { CharClass.MAGE -> 150f; CharClass.KNIGHT -> 130f; CharClass.SWORDSMAN -> 120f; CharClass.ARCHER -> 90f; else -> 80f }
        effects += Effect(EffectType.RING, t.x, t.y - 20f, color, splash, 0.45f)
        monsters.filter { it !== t && it.alive && dist(it.x, it.y, t.x, t.y) < splash }.take(6).forEach { m ->
            damageMonster(m, (dmg * 0.6f).roundToInt().coerceAtLeast(1), false)
            effects += Effect(EffectType.SPARK, m.x, m.y - 40f, color, 30f, 0.35f, atan2(m.y - t.y, m.x - t.x))
            if (cls == CharClass.KNIGHT) m.attackCd = 2f
            aggro(m)
        }
        if (cls == CharClass.KNIGHT) t.attackCd = 2.5f
        aggro(t)
    }

    private fun aggro(m: FieldMonster) {
        if (m.alive) m.mode = MonsterMode.CHASE
        targetId = m.id
    }

    private fun damageMonster(m: FieldMonster, rawDmg: Int, crit: Boolean) {
        if (!m.alive) return
        val dmg = (rawDmg * buffAtk).roundToInt().coerceAtLeast(1)
        m.hp = max(0, m.hp - dmg)
        m.hitFlash = 1f
        floats += FloatText(if (crit) "$dmg!" else "$dmg", m.x + rnd.nextFloat() * 20f - 10f, m.y - 70f, if (crit) Color(0xFFFFAB00) else Color.White, crit)
        if (m.hp <= 0) {
            m.mode = MonsterMode.DEAD
            m.respawn = if (arena != null) 1e9f else when (m.rank) { 2 -> 300f; 1 -> 120f; else -> if (m.def.isBoss) 60f else 10f }
            m.castT = 0f
            if (m.rank > 0 && arena == null) floats += FloatText(if (m.rank == 2) "BOSS UTAMA KALAH!" else "MINI BOSS KALAH!", m.x, m.y - 140f, Color(0xFFFFD54F), true)
            if (m.npc != null) floats += FloatText("${m.def.name} TUMBANG!", m.x, m.y - 160f, Color(0xFFFFD54F), true)
            if (targetId == m.id) targetId = null
            val luck = character.totalOf(StatType.LUK) * 0.005f
            val drop = m.def.dropItemId?.takeIf { rnd.nextFloat() < m.def.dropChance + luck }
                ?: if (rnd.nextFloat() < GEAR_DROP_CHANCE + luck) ItemCatalog.rollGearDrop(m.def.level, luck, rnd)?.id else null
            floats += FloatText("+${m.def.exp} EXP", m.x, m.y - 100f, Color(0xFFB2FF59), false)
            effects += Effect(EffectType.BURST, m.x, m.y - 20f, Color(0xFFFFFFFF), 60f, 0.4f)
            events.onKill(m.def, drop)
        }
    }

    private fun monsterAttack(m: FieldMonster) {
        val dodgeBonus = if (character.race == Race.BEASTKIN) 0.06f else 0f
        if (rnd.nextFloat() < 0.03f + dodgeBonus + character.totalOf(StatType.AGI) * 0.01f) {
            floats += FloatText("MISS", px, py - 90f, Color(0xFFB0BEC5), false)
            return
        }
        m.swing = 1f
        if (m.npc != null) {
            val ang = atan2(py - m.y, px - m.x)
            if (m.ranged) effects += Effect(EffectType.DASH, (m.x + px) / 2f, (m.y + py) / 2f - 50f, Color(m.npc.charClass.element.color), 50f, 0.25f, ang)
            effects += Effect(EffectType.SLASH, px, py - 40f, Color(m.npc.charClass.element.color), 42f, 0.22f, ang)
        }
        val dmg = (rollDamage(m.def.attack, character.defense) * (1f - buffDef)).roundToInt().coerceAtLeast(1)
        hitPlayer(dmg, m)
    }

    private fun hitPlayer(dmg: Int, m: FieldMonster) {
        hp = max(0, hp - dmg)
        hurtAnim = 1f
        combatTimer = 3f
        floats += FloatText("-$dmg", px, py - 90f, Color(0xFFFF5252), dmg > maxHp / 6)
        gathering = null
        if (targetId == null) targetId = m.id
        if (hp <= 0) {
            dead = true
            auto = false
            navX = -1f
            navArea = null
            val a = arena
            if (a != null) {
                respawnTimer = 1e9f
                if (a.result == 0) {
                    a.result = -1
                    floats += FloatText("DEFEAT", px, py - 170f, Color(0xFFFF5252), true)
                    events.onArenaEnd(false)
                }
            } else {
                respawnTimer = 4f
                events.onDeath()
            }
        }
    }

    private fun respawn() {
        dead = false
        px = spawnX
        py = spawnY
        petX = px - 40f
        petY = py + 10f
        updateChunks(force = true)
        hp = maxHp
        mp = maxMp
        targetId = null
        monsters.filter { it.mode == MonsterMode.CHASE }.forEach { it.mode = MonsterMode.RETURN }
    }

    private fun rollDamage(attack: Int, defense: Int): Int {
        val v = 0.85f + rnd.nextFloat() * 0.3f
        return max(1, (attack * v - defense * 0.5f).roundToInt())
    }

    // ---------------- Util ----------------

    private fun moveBy(dx: Float, dy: Float) {
        var nx = (px + dx).coerceIn(30f, worldW - 30f)
        var ny = (py + dy).coerceIn(60f, worldH - 20f)
        if (inPond(nx, ny, 20f)) {
            // Geser sepanjang tepi kolam
            if (!inPond(nx, py, 20f)) ny = py else if (!inPond(px, ny, 20f)) nx = px else return
        }
        if (blocked(nx, ny)) {
            // Geser sepanjang dinding dungeon / batu arena
            if (!blocked(nx, py)) ny = py else if (!blocked(px, ny)) nx = px else {
                val len = kotlin.math.hypot(dx, dy)
                val base = atan2(dy, dx)
                val ok = floatArrayOf(0.7f, -0.7f, 1.3f, -1.3f).firstOrNull { off -> !blocked(px + kotlin.math.cos(base + off) * len, py + kotlin.math.sin(base + off) * len) } ?: return
                nx = px + kotlin.math.cos(base + ok) * len
                ny = py + kotlin.math.sin(base + ok) * len
            }
        }
        if (dx != 0f) facingLeft = dx < 0f
        if (dx != 0f || dy != 0f) yawTarget = atan2(dx, dy)
        px = nx
        py = ny
    }

    /** @return true bila sampai tujuan. */
    private fun stepToward(m: FieldMonster, tx: Float, ty: Float, step: Float, ghost: Boolean = false): Boolean {
        val d = dist(m.x, m.y, tx, ty)
        if (d <= step || d < 4f) {
            m.x = tx
            m.y = ty
            return true
        }
        val base = atan2(ty - m.y, tx - m.x)
        // Lurus dulu; bila terhalang (batu, dinding, kolam) coba belok agar tidak macet
        for (off in floatArrayOf(0f, 0.7f, -0.7f, 1.3f, -1.3f, 1.9f, -1.9f)) {
            val nx = m.x + kotlin.math.cos(base + off) * step
            val ny = m.y + kotlin.math.sin(base + off) * step
            if (!inPond(nx, ny, 10f) && (ghost || !blocked(nx, ny, 10f))) {
                m.facingLeft = tx < m.x
                m.x = nx
                m.y = ny
                return false
            }
            if (ghost) break
        }
        return false
    }

    companion object {
        const val GATHER_TIME = 2.2f
        /** Lama berdiri di gerbang sebelum pindah area (detik). */
        const val GATE_TIME = 1.1f
        const val CHUNK = 1500f
        /** Kecepatan animasi serangan (1/detik): 1 ayunan ≈ 0,42 dtk. */
        const val ATTACK_RATE = 2.4f
        const val GEAR_DROP_CHANCE = 0.06f

        fun dist(x1: Float, y1: Float, x2: Float, y2: Float) = hypot(x1 - x2, y1 - y2)

        fun distToSegment(x: Float, y: Float, a: Offset, b: Offset): Float {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len2 = dx * dx + dy * dy
            if (len2 == 0f) return hypot(x - a.x, y - a.y)
            val t = (((x - a.x) * dx + (y - a.y) * dy) / len2).coerceIn(0f, 1f)
            return hypot(x - (a.x + t * dx), y - (a.y + t * dy))
        }

        @Suppress("unused")
        private fun angleOf(x: Float, y: Float) = atan2(y, x).let { cos(it) to sin(it) }
    }
}
