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
    /** Pemain melewati jalan keluar field menuju kota. */
    fun onExit(area: com.aincrad.launcher.ui.world.WorldArea) {}
}

/** Jalan keluar field: berjalan ke titik ini membawa ke kota tujuan. */
class FieldExit(val area: com.aincrad.launcher.ui.world.WorldArea, val x: Float, val y: Float, val entryX: Float, val entryY: Float)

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

/** rank: 0 biasa, 1 mini boss zona, 2 boss dungeon. sizeMul: skala gambar. */
class FieldMonster(val id: Int, val def: MonsterDef, val homeX: Float, val homeY: Float, val rank: Int = 0, val sizeMul: Float = 1f) {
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

    /** Dunia 30.000 × 30.000 (100× luas versi awal). Isi dimuat per-chunk di sekitar pemain. */
    val worldW = 3000f * SCALE
    val worldH = 3000f * SCALE
    val spawnX = 1500f * SCALE
    val spawnY = 2780f * SCALE

    /** Kota asal (gerbang yang boleh dimasuki dari field). Kota lain hanya lewat teleport. */
    var homeCity: com.aincrad.launcher.ui.world.WorldArea = com.aincrad.launcher.ui.world.WorldArea.TOWN
    /** Kota yang gerbangnya bisa dimasuki dari field (diisi ViewModel sesuai progres). */
    var openCities: Set<com.aincrad.launcher.ui.world.WorldArea> = emptySet()
    /** Pesan bila gerbang kota masih terkunci. */
    var lockedReason: (com.aincrad.launcher.ui.world.WorldArea) -> String = { "Gerbang ${it.label} terkunci" }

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

    /** Jalan keluar ke kota-kota tetangga (ujung jalan setapak). */
    val exits = listOf(
        FieldExit(com.aincrad.launcher.ui.world.WorldArea.TOWN, 15000f, 29750f, 15000f, 29400f),
        FieldExit(com.aincrad.launcher.ui.world.WorldArea.PORT, 29750f, 10800f, 29400f, 10900f),
        FieldExit(com.aincrad.launcher.ui.world.WorldArea.FORTRESS, 250f, 23300f, 600f, 23200f),
        FieldExit(com.aincrad.launcher.ui.world.WorldArea.SYLVARIA, 19000f, 650f, 18800f, 1000f),
    )

    /** Vektor joystick -1..1 (diisi layar). */
    var joyX = 0f
    var joyY = 0f

    val monsters = mutableListOf<FieldMonster>()
    val nodes = mutableListOf<GatherNode>()
    val decor = mutableListOf<Decor>()
    val floats = mutableListOf<FloatText>()
    val effects = mutableListOf<Effect>()
    val paths: List<List<Offset>>
    val pond = Offset(22500f, 19000f) to Offset(3800f, 2300f)

    private val rnd = Random(seed)
    private var nextId = 0

    init {
        paths = listOf(
            listOf(Offset(1500f, 3000f), Offset(1480f, 2500f), Offset(1350f, 2000f), Offset(1450f, 1500f), Offset(1300f, 1000f), Offset(900f, 650f), Offset(560f, 480f)),
            listOf(Offset(1450f, 1500f), Offset(1900f, 1350f), Offset(2400f, 1200f), Offset(2800f, 1100f), Offset(3000f, 1080f)),
            listOf(Offset(1350f, 2000f), Offset(800f, 2100f), Offset(300f, 2300f), Offset(0f, 2330f)),
            listOf(Offset(1300f, 1000f), Offset(1600f, 600f), Offset(1850f, 250f), Offset(1900f, 0f)),
            // Jalan cabang ke wilayah baru
            listOf(Offset(1480f, 2500f), Offset(2000f, 2600f), Offset(2550f, 2500f)),
            listOf(Offset(1350f, 2000f), Offset(900f, 2300f), Offset(470f, 2380f)),
            listOf(Offset(2400f, 1200f), Offset(2300f, 1500f), Offset(2250f, 1650f)),
        ).map { p -> p.map { Offset(it.x * SCALE, it.y * SCALE) } }
    }

    // ---------------- Generator dunia ----------------

    private fun nearPath(x: Float, y: Float, dist: Float): Boolean = paths.any { p ->
        p.zipWithNext().any { (a, b) -> distToSegment(x, y, a, b) < dist }
    }

    private fun inPond(x: Float, y: Float, pad: Float = 0f): Boolean {
        val (c, r) = pond
        val dx = (x - c.x) / (r.x + pad)
        val dy = (y - c.y) / (r.y + pad)
        return dx * dx + dy * dy < 1f
    }

    // ---------------- Bioma & chunk (dunia 100× lebih luas) ----------------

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

    /** Bioma di titik dunia (dipakai tanah, dekorasi, monster & minimap agar selalu sama). */
    fun biomeAt(x: Float, y: Float): Biome {
        if (inPond(x, y, 600f) && !inPond(x, y, 0f)) return Biome.SHORE
        if (y < 5200f + vnoise(x, 0f, 4000f, 9) * 1600f) return Biome.SNOW
        if (hypot(x - 25500f, y - 25000f) < 3200f) return Biome.HIGHLAND
        if (hypot(x - 13000f, y - 16500f) < 3600f || hypot(x - 12000f, y - 9500f) < 3800f) return Biome.FOREST
        if (vnoise(x, y, 3800f, 2) > 0.68f) return Biome.HIGHLAND
        if (vnoise(x, y, 5200f, 1) > 0.57f) return Biome.FOREST
        return Biome.MEADOW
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

    /** Monster lebih kuat makin jauh dari Kota Dawnhold. */
    private fun scaled(def: MonsterDef, x: Float, y: Float): MonsterDef {
        val d = (hypot(x - 15000f, y - 29750f) / 30000f).coerceIn(0f, 1.2f)
        val bonus = (d * 40f).toInt()
        if (bonus <= 0) return def
        return def.copy(
            level = def.level + bonus,
            maxHp = (def.maxHp * (1f + bonus * 0.2f)).toInt(),
            attack = (def.attack * (1f + bonus * 0.1f)).toInt(),
            defense = (def.defense * (1f + bonus * 0.08f)).toInt(),
            exp = (def.exp * (1f + bonus * 0.3f)).toLong(),
            col = (def.col * (1f + bonus * 0.18f)).toLong(),
        )
    }

    /** Sarang tetap (area quest & boss), dalam koordinat dunia. */
    private val lairs: List<Triple<String, Int, Offset>> = buildList {
        // Sarang besar di titik area quest (jenis sesuai zonanya)
        com.aincrad.launcher.ui.world.WorldArea.entries.forEach { a ->
            val sp = a.spawn ?: return@forEach
            if (a == com.aincrad.launcher.ui.world.WorldArea.DUNGEON) return@forEach
            val z = FieldZones.at(sp.first, sp.second)
            add(Triple(z.monsterId, 6, Offset(sp.first + 700f, sp.second - 500f)))
        }
        // Penjaga dungeon
        Dungeon.guards.forEach { (p, n) -> add(Triple("kobold", n, p)) }
    }

    /** Mini boss zona + boss dungeon (posisi tetap, ditandai di minimap). */
    data class BossSpot(val name: String, val baseId: String, val at: Offset, val rank: Int, val zone: FieldZone)
    val bosses: List<BossSpot> = FieldZones.all.map { BossSpot(it.miniBossName, it.monsterId, it.bossAt, 1, it) } +
        BossSpot("Kobold Overlord", "chief", Dungeon.bossAt, 2, FieldZones.all.last())

    private fun bossDef(b: BossSpot): MonsterDef {
        val base = scaled(Bestiary.floor1.firstOrNull { it.id == b.baseId } ?: Bestiary.floor1.first(), b.at.x, b.at.y)
        return if (b.rank == 2) base.copy(name = b.name, level = base.level + 5, maxHp = base.maxHp * 4, attack = (base.attack * 1.6f).toInt(), defense = (base.defense * 1.4f).toInt(), exp = base.exp * 6, col = base.col * 6, isBoss = true, dropChance = 1f)
        else base.copy(name = b.name, level = base.level + 3, maxHp = base.maxHp * 3, attack = (base.attack * 1.4f).toInt(), defense = (base.defense * 1.25f).toInt(), exp = base.exp * 4, col = base.col * 4, isBoss = true,
            dropItemId = base.dropItemId, dropChance = if (base.dropItemId != null) 0.5f else 0f)
    }

    /** Zona tempat pemain berada. */
    val zone: FieldZone get() = FieldZones.at(px, py)

    private fun blocked(x: Float, y: Float, pad: Float = 18f) = Dungeon.blocked(x, y, pad)

    private fun generateChunk(cx: Int, cy: Int): Chunk {
        val r = Random(cx * 73856093 xor cy * 19349663 xor 1406)
        val x0 = cx * CHUNK; val y0 = cy * CHUNK
        val biome = biomeAt(x0 + CHUNK / 2, y0 + CHUNK / 2)
        val dec = ArrayList<Decor>(); val nds = ArrayList<GatherNode>(); val mons = ArrayList<FieldMonster>()
        fun ok(x: Float, y: Float, pathPad: Float) = x in 40f..(worldW - 40f) && y in 200f..(worldH - 40f) &&
            !nearPath(x, y, pathPad) && !inPond(x, y, 60f) && hypot(x - spawnX, y - spawnY) > 350f &&
            exits.none { hypot(it.x - x, it.y - y) < 300f } &&
            !(x > Dungeon.bounds.left - 250f && x < Dungeon.bounds.right + 250f && y > Dungeon.bounds.top - 250f && y < Dungeon.bounds.bottom + 250f)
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
        repeat(if (biome == Biome.HIGHLAND) 5 else 2) {
            val x = x0 + r.nextFloat() * CHUNK; val y = y0 + r.nextFloat() * CHUNK
            if (ok(x, y, 60f)) nds += GatherNode(nextId++, if (biome == Biome.HIGHLAND || biome == Biome.SNOW) NodeType.ORE else NodeType.HERB, x, y)
        }
        // Monster berkelompok: satu jenis per zona, 1-2 kawanan per chunk
        val zoneHere = FieldZones.at(x0 + CHUNK / 2, y0 + CHUNK / 2)
        val baseDef = Bestiary.floor1.firstOrNull { it.id == zoneHere.monsterId } ?: Bestiary.floor1.first()
        val gateDist = hypot(x0 + CHUNK / 2 - spawnX, y0 + CHUNK / 2 - spawnY)
        if (gateDist > 900f) repeat(1 + r.nextInt(2)) {
            val gx = x0 + 200f + r.nextFloat() * (CHUNK - 400f); val gy = y0 + 200f + r.nextFloat() * (CHUNK - 400f)
            if (inPond(gx, gy, 200f) || gy < 300f || Dungeon.bounds.inflate(300f).contains(Offset(gx, gy))) return@repeat
            repeat(3 + r.nextInt(3)) {
                val x = gx + r.nextFloat() * 360f - 180f; val y = gy + r.nextFloat() * 360f - 180f
                if (!inPond(x, y, 40f)) mons += FieldMonster(nextId++, scaled(baseDef, x, y), x, y)
            }
        }
        // Sarang tetap yang berada di chunk ini
        lairs.filter { (_, _, c) -> c.x >= x0 && c.x < x0 + CHUNK && c.y >= y0 && c.y < y0 + CHUNK }.forEach { (id, n, c) ->
            val def = Bestiary.floor1.firstOrNull { it.id == id } ?: return@forEach
            repeat(n) {
                val sp = if (n == 1) 0f else 260f
                mons += FieldMonster(nextId++, scaled(def, c.x, c.y), c.x + r.nextFloat() * sp * 2 - sp, c.y + r.nextFloat() * sp * 2 - sp)
            }
        }
        // Mini boss & boss dungeon di chunk ini
        bosses.filter { b -> b.at.x >= x0 && b.at.x < x0 + CHUNK && b.at.y >= y0 && b.at.y < y0 + CHUNK }.forEach { b ->
            mons += FieldMonster(nextId++, bossDef(b), b.at.x, b.at.y, rank = b.rank, sizeMul = if (b.rank == 2) 1.8f else 1.45f)
        }
        return Chunk(dec, nds, mons)
    }

    /** Peta bioma kecil untuk minimap & peta dunia (dihitung sekali). */
    val biomeMap: androidx.compose.ui.graphics.ImageBitmap by lazy {
        val n = 150
        val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
        for (j in 0 until n) for (i in 0 until n) {
            val x = (i + 0.5f) / n * worldW; val y = (j + 0.5f) / n * worldH
            val c = if (inPond(x, y)) 0xFF2E8BC9.toInt() else when (biomeAt(x, y)) {
                Biome.MEADOW -> 0xFF7CB342.toInt()
                Biome.FOREST -> 0xFF2E6B2A.toInt()
                Biome.HIGHLAND -> 0xFF9E9079.toInt()
                Biome.SNOW -> 0xFFE8F1F7.toInt()
                Biome.SHORE -> 0xFFE3D19D.toInt()
            }
            bmp.setPixel(i, j, c)
        }
        bmp.asImageBitmap()
    }

    /** Pindah ke titik masuk area (dari World Map). */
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

    /** Titik masuk field saat keluar dari kota [city]. */
    fun entryFor(city: com.aincrad.launcher.ui.world.WorldArea): Offset =
        exits.firstOrNull { it.area == city }?.let { Offset(it.entryX, it.entryY) } ?: Offset(spawnX, spawnY)

    /** Wilayah field terdekat dari posisi pemain (untuk label HUD). */
    fun areaNear(): com.aincrad.launcher.ui.world.WorldArea =
        com.aincrad.launcher.ui.world.WorldArea.entries
            .filter { !it.city && it.spawn != null }
            .minByOrNull { a -> val s = a.spawn!!; dist(s.first, s.second, px, py) } ?: com.aincrad.launcher.ui.world.WorldArea.PLAINS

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
        if (dead) return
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
        if (dead) return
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
                    Element.SHADOW -> addBuff(TimedBuff("Aura Mawar Hitam", Color(0xFFB388FF), 12f, atk = 0.3f))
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
        if (exitCd <= 0f) {
            exits.firstOrNull { dist(it.x, it.y, px, py) < 90f }?.let {
                exitCd = 3f
                joyX = 0f
                joyY = 0f
                if (it.area == homeCity || it.area in openCities) events.onExit(it.area)
                else floats += FloatText(lockedReason(it.area), px, py - 130f, Color(0xFFFF8A80), false)
            }
        }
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
            .filter { it.alive && !it.def.isBoss && dist(it.x, it.y, px, py) < 700f }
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
        monsters.forEach { m ->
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
            val dPlayer = dist(m.x, m.y, px, py)
            val aggroRange = if (m.def.isBoss) 320f else 200f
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
                    if (dead || leash > 650f) {
                        m.mode = MonsterMode.RETURN
                    } else {
                        val reach = if (m.def.isBoss) 85f else 55f
                        if (dPlayer > reach) {
                            stepToward(m, px, py, (if (m.def.isBoss) 95f else 115f) * dt)
                        } else if (m.attackCd <= 0f) {
                            m.attackCd = if (m.def.isBoss) 1.6f else 1.4f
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
            m.respawn = when (m.rank) { 2 -> 300f; 1 -> 120f; else -> if (m.def.isBoss) 60f else 10f }
            if (m.rank > 0) floats += FloatText(if (m.rank == 2) "DUNGEON CLEAR!" else "MINI BOSS KALAH!", m.x, m.y - 140f, Color(0xFFFFD54F), true)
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
        val dmg = (rollDamage(m.def.attack, character.defense) * (1f - buffDef)).roundToInt().coerceAtLeast(1)
        hp = max(0, hp - dmg)
        hurtAnim = 1f
        combatTimer = 3f
        floats += FloatText("-$dmg", px, py - 90f, Color(0xFFFF5252), false)
        gathering = null
        if (targetId == null) targetId = m.id
        if (hp <= 0) {
            dead = true
            respawnTimer = 4f
            auto = false
            events.onDeath()
        }
    }

    private fun respawn() {
        dead = false
        px = spawnX
        py = spawnY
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
            // Geser sepanjang dinding dungeon
            if (!blocked(nx, py)) ny = py else if (!blocked(px, ny)) nx = px else return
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
        val nx = m.x + (tx - m.x) / d * step
        val ny = m.y + (ty - m.y) / d * step
        if (!inPond(nx, ny, 10f) && (ghost || !blocked(nx, ny, 10f))) {
            m.facingLeft = tx < m.x
            m.x = nx
            m.y = ny
        }
        return false
    }

    companion object {
        const val GATHER_TIME = 2.2f
        /** Faktor skala dunia (10× panjang & lebar = 100× luas). */
        const val SCALE = 10f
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
