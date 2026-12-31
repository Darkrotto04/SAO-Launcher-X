package com.aincrad.launcher.ui.world.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.Bestiary
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.ClassBranch
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.SkillUnlock
import com.aincrad.launcher.domain.model.MonsterDef
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.Element
import com.aincrad.launcher.domain.model.ScrollSkill
import com.aincrad.launcher.domain.model.JobEffect
import com.aincrad.launcher.domain.model.ClassRanks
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

/** Jenis sekutu: summon Summoner, anggota party NPC (Kedai Medang), dan unit tim biru PvP Arena. */
enum class AllyKind(val label: String, val color: Color, val speed: Float, val reach: Float, val cd: Float, val taunt: Boolean, val hpMul: Float, val atkMul: Float) {
    SPIRIT("Roh Api", Color(0xFFFF8A50), 200f, 210f, 1.0f, false, 0.45f, 0.7f),
    GOLEM("Golem Batu", Color(0xFF9E9E9E), 140f, 85f, 1.5f, true, 1.6f, 0.6f),
    PHOENIX("Phoenix", Color(0xFFFFB300), 240f, 230f, 1.7f, false, 0.6f, 1.15f),
    // Anggota party / pahlawan arena (digambar sebagai avatar)
    TANK("Penjaga", Color(0xFF90CAF9), 200f, 80f, 1.1f, true, 1.35f, 0.65f),
    HEALER("Penyembuh", Color(0xFF69F0AE), 200f, 240f, 1.3f, false, 0.85f, 0.45f),
    RANGER("Pemanah", Color(0xFFFFD54F), 210f, 280f, 0.9f, false, 0.85f, 0.85f),
    CASTER("Penyihir", Color(0xFFCE93D8), 195f, 250f, 1.6f, false, 0.75f, 1.0f),
    FIGHTER("Petarung", Color(0xFFFF8A65), 215f, 78f, 0.8f, false, 1.0f, 0.9f),
    // Unit tim biru PvP Arena
    MINION("Prajurit", Color(0xFF4FC3F7), 150f, 70f, 1.2f, false, 1f, 1f),
    MINION_RANGED("Pemanah Prajurit", Color(0xFF4FC3F7), 150f, 220f, 1.5f, false, 1f, 1f),
    TURRET("Menara", Color(0xFF29B6F6), 0f, 720f, 1.3f, false, 1f, 1f),
    CORE("Inti Kristal", Color(0xFF29B6F6), 0f, 0f, 99f, false, 1f, 1f),
}

/** Sekutu di field: summon Summoner, anggota party NPC, dan unit tim biru PvP Arena. */
class Ally(val id: Int, val kind: AllyKind, var x: Float, var y: Float, val maxHp: Int, val atk: Int, val def: Int) {
    var hp = maxHp
    var life = 25f
    var cd = 0.5f
    var phase = 0f
    var facingLeft = false
    var hitFlash = 0f
    var tauntCd = 0f
    /** Penampilan avatar (anggota party / pahlawan arena); null = summon/unit biasa. */
    var look: com.aincrad.launcher.domain.model.AvatarLook? = null
    var name: String = ""
    /** Id anggota party Kedai (null = bukan anggota party). */
    var companionId: String? = null
    /** Tanda tingkat perlengkapan (spawn ulang bila berubah). */
    var gearSig = 0
    /** Level pemain saat stat dihitung (anggota party dihitung ulang saat naik level). */
    var lvl = 0
    /** Waktu bangkit kembali (anggota party / pahlawan arena yang tumbang). */
    var reviveT = 0f
    /** Unit PvP Arena: 0 pahlawan, 1 prajurit, 2 prajurit jarak jauh, 3 menara, 4 inti; -1 bukan unit arena. */
    var mobaKind = -1
    var lane = 0
    var pathI = 1
    var tier = 0
    var homeX = 0f
    var homeY = 0f
    var skillT = 6f
    var walkPhase = 0f
    var moving = 0f
    var swing = 0f
    var prevX = x
    var prevY = y
    val isCompanion get() = companionId != null
    val alive get() = hp > 0 && life > 0f
}

/** Aksi tertunda (pukulan beruntun, gelombang hujan panah, tick Sanctuary). */
private class Scheduled(var t: Float, val run: () -> Unit)

/** Profil serangan biasa per kelas/cabang: jeda, jarak, pengali damage, bonus crit, jarak jauh. */
/** Jarak bidik maksimum skill (unit dunia). */
const val AIM_RANGE = 420f

enum class ShotKind { ARROW, ORB, HOLY, DAGGER }

/** Proyektil terbang dari (x0, y0) ke [target] (mengikuti posisinya) selama [dur] detik. */
class Shot(val x0: Float, val y0: Float, val target: FieldMonster, val kind: ShotKind, val col: Color, val dur: Float, val big: Boolean = false) {
    var t = 0f
    /** Titik akhir terakhir yang diketahui (target bisa mati di tengah jalan). */
    var ex = target.x
    var ey = target.y - 40f
}

data class AttackProfile(val cooldown: Float, val range: Float, val mul: Float, val crit: Float, val ranged: Boolean)

/** Lawan Colosseum: monster/boss, atau NPC petarung (punya [look]). */
class ArenaFoe(val def: MonsterDef, val rank: Int = 0, val size: Float = 1f, val look: com.aincrad.launcher.domain.model.AvatarLook? = null, val ranged: Boolean = false)

/** Status satu pertandingan Colosseum. result: 0 berjalan, 1 menang, -1 kalah. */
class ArenaMatch(val title: String, val total: Int, val modeLabel: String) {
    var countdown = 3.5f
    var elapsed = 0f
    var result = 0
}

enum class DecorType { TREE, PINE, ROCK, BUSH, FLOWER, GRASS, BUTTE, DEAD_TREE, REED, CRYSTAL, HAYBALE, CACTUS, TALLGRASS, GIANT_TREE, GLOWSHROOM, MOONSTONE, ICE_SPIKE, WEB, FERN }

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
    /** Monster Elite (Floor 2+): lebih besar, kuat, selalu punya skill area. */
    val elite: Boolean = false,
    /** Monster biasa yang punya skill area sendiri (monster Floor 2). */
    val skilled: Boolean = false,
) {
    /** Jarak serang. */
    val reach: Float = when {
        npc != null && ranged -> 240f
        npc != null -> 75f
        rank == 2 -> 95f
        def.isBoss -> 85f
        def.id == "taurus" || def.id == "bull" -> 70f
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
    /** Racun: sisa detik, damage per detik, akumulator tick. */
    var poisonT = 0f
    var poisonDps = 0
    var poisonTick = 0f
    /** Lambat & pingsan (detik). */
    var slowT = 0f
    var stunT = 0f
    /** Sedang diprovokasi sekutu ini (Golem) selama [tauntT]. */
    var tauntAllyId: Int? = null
    var tauntT = 0f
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
    /** Unit PvP Arena: 0 pahlawan, 1 prajurit, 2 prajurit jarak jauh, 3 menara, 4 inti, 5 monster hutan; -1 bukan unit arena. */
    var mobaKind = -1
    var lane = 0
    var pathI = 1
    var tier = 0
    /** Fase boss lantai (Asterion): 1..3, dan lingkaran telegraf tambahan. */
    var phase = 1
    val extraCasts = ArrayList<Offset>()
    var extraR = 0f
    /** Dipanggil boss (hilang saat boss kalah / area berganti). */
    var summoned = false
    val alive get() = mode != MonsterMode.DEAD
    val special get() = rank > 0 || npc != null || elite || skilled
    /** Boss lantai raksasa: Asterion (3 fase) atau Nerius (4 fase). */
    val isFinal get() = rank == 2 && (def.id == "taurus_king" || def.id == "nerius")
    /** Jumlah fase boss lantai. */
    val maxPhase get() = if (def.id == "nerius") 4 else 3
}

class FloatText(val text: String, var x: Float, var y: Float, val color: Color, val big: Boolean) {
    var life = 1f
}

/** Pengali damage tiap langkah kombo (1-2-3-FINISHER). */
private val COMBO_MUL = floatArrayOf(1f, 1.1f, 1.3f, 1.9f)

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
    SCROLL_4("Skill 4", 5f, 0, SkillUnlock.CLASS),
    ;
    val scrollSlot: Int get() = when (this) { SCROLL_1 -> 0; SCROLL_2 -> 1; SCROLL_3 -> 2; SCROLL_4 -> 3; else -> -1 }
}

/** Buff berbatas waktu (ditampilkan dengan sisa detik). */
class TimedBuff(val name: String, val color: Color, val total: Float, val atk: Float = 0f, val def: Float = 0f, val speed: Float = 0f) {
    var left = total
}

/**
 * Logika game field real-time: gerak pemain, AI monster, combat, skill, gather, auto-hunt.
 * Tidak memakai state Compose; layar memicu redraw lewat frame clock.
 */
class FieldEngine(internal val events: FieldEvents, seed: Int = 1406) {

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
        internal set
    /** Pertandingan PvP Arena (MOBA 3 jalur) yang sedang berjalan. */
    var moba: MobaMatch? = null
        internal set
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
    /** Rantai kombo serangan biasa: 0 tebas, 1 tebas naik, 2 hantam atas, 3 FINISHER (putar). */
    var comboStep = 0
    /** Sisa waktu untuk menyambung kombo; lewat = kembali ke tebasan pertama. */
    var comboWindow = 0f
    /** 1..0: animasi putar finisher. */
    var spinAnim = 0f
    /** Guncangan layar 1..0. */
    var shake = 0f

    // ---------------- Terbang (griffin & naga) ----------------
    var flying = false
        private set
    /** 0 = di tanah, 1 = ketinggian penuh (animasi naik/turun). */
    var flyAlt = 0f
        private set
    var flyStamina = -1f
        private set
    /** Stamina terbang maksimal (detik): griffin 25, naga 40; tunggangan lain tidak bisa terbang. */
    val flyMax: Float get() = when (character.mountDef?.kind) {
        com.aincrad.launcher.domain.model.MountKind.GRIFFIN -> 25f
        com.aincrad.launcher.domain.model.MountKind.PEGASUS -> 30f
        com.aincrad.launcher.domain.model.MountKind.WYVERN -> 45f
        com.aincrad.launcher.domain.model.MountKind.DRAGON -> 40f
        else -> 0f
    }
    val canFly: Boolean get() = flyMax > 0f
    /** Alasan tidak boleh terbang di sini (null = boleh). */
    private fun flyBlockReason(): String? = when {
        arena != null || region.landmark == Landmark.ARENA || region.landmark == Landmark.MOBA -> "Tidak bisa terbang di Colosseum"
        region.landmark == Landmark.LABYRINTH -> "Langit-langit labirin terlalu rendah"
        dead -> "…"
        else -> null
    }

    fun toggleFly() {
        if (flying) { land(); return }
        if (!canFly) { floats += FloatText("Butuh tunggangan bersayap (griffin, pegasus, wyvern, naga)", px, py - 120f, Color(0xFFFFD54F), false); return }
        flyBlockReason()?.let { floats += FloatText(it, px, py - 120f, Color(0xFFFF8A80), false); return }
        if (flyStamina < 0f) flyStamina = flyMax
        if (flyStamina < 3f) { floats += FloatText("Stamina terbang belum pulih", px, py - 120f, Color(0xFFFF8A80), false); return }
        flying = true
        gathering = null
        targetId = null
        chase = false
        floats += FloatText("TERBANG!", px, py - 140f, Color(0xFF80DEEA), true)
        effects += Effect(EffectType.WIND, px, py - 10f, Color(0xFF80DEEA), 180f, 0.6f)
        effects += Effect(EffectType.RING, px, py, Color.White, 160f, 0.5f)
        // Monster yang mengejar kehilangan jejak
        monsters.forEach { if (it.mode == MonsterMode.CHASE && arena == null) it.mode = MonsterMode.RETURN }
    }

    private fun land(msg: String? = null) {
        if (!flying) return
        flying = false
        // Mendarat di titik bebas terdekat (bukan di air / dinding)
        if (blocked(px, py) || inPond(px, py, 20f)) {
            var found = false
            for (r in 1..40) {
                for (k in 0 until 16) {
                    val a = k * 0.3927f
                    val x = (px + kotlin.math.cos(a) * r * 40f).coerceIn(30f, worldW - 30f)
                    val y = (py + kotlin.math.sin(a) * r * 40f).coerceIn(60f, worldH - 20f)
                    if (!blocked(x, y) && !inPond(x, y, 24f)) { px = x; py = y; found = true; break }
                }
                if (found) break
            }
        }
        floats += FloatText(msg ?: "MENDARAT", px, py - 120f, Color(0xFFFFD54F), false)
        effects += Effect(EffectType.EARTH, px, py, Color(0xFFA1887F), 120f, 0.45f)
        shake = 0.5f
    }

    private fun updateFlight(dt: Float) {
        if (flying && (!canFly || flyBlockReason() != null)) land()
        if (flying) {
            flyAlt = min(1f, flyAlt + dt * 1.6f)
            flyStamina -= dt
            if (flyStamina <= 0f) { flyStamina = 0f; land("Stamina terbang habis") }
        } else {
            flyAlt = max(0f, flyAlt - dt * 2.2f)
            if (canFly) flyStamina = min(flyMax, (if (flyStamina < 0f) flyMax else flyStamina) + dt * 0.6f)
        }
    }
    /** Bonus damage skill yang disambung dari kombo (CHAIN). */
    private var chainTimer = 0f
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
    /** Proyektil serangan jarak jauh yang terbang ke target (panah, bola sihir, cahaya suci). */
    val shots = mutableListOf<Shot>()

    // ---------------- Bidikan skill (geser tombol skill, gaya MOBA) ----------------
    /** Titik bidik yang sedang ditampilkan (dunia) saat tombol skill digeser; null = tidak membidik. */
    var aimPreview: Offset? = null
        private set
    var aimSkill: FieldSkill? = null
        private set
    /** Titik bidik untuk satu kali cast (dipakai acquireTarget & skill area). */
    private var aimPoint: Offset? = null

    /** Arahkan bidikan: (nx, ny) = arah & jarak ternormalisasi (panjang 0..1) dari pemain. */
    fun aimAt(skill: FieldSkill, nx: Float, ny: Float) {
        aimSkill = skill
        aimPreview = Offset(px + nx * AIM_RANGE, py + ny * AIM_RANGE)
    }

    fun cancelAim() { aimPreview = null; aimSkill = null }

    /** Lepas tombol setelah membidik: cast skill ke titik bidik. */
    fun castAimed(skill: FieldSkill, nx: Float, ny: Float) {
        cancelAim()
        aimPoint = Offset(px + nx * AIM_RANGE, py + ny * AIM_RANGE)
        try { pressSkill(skill) } finally { aimPoint = null }
    }

    /** Jari-jari lingkaran bidik untuk skill (area gulungan, atau lingkaran target). */
    fun aimRadius(skill: FieldSkill): Float {
        val sc = if (skill.scrollSlot >= 0) scrollOf(skill) else null
        return sc?.radius?.takeIf { it > 0f } ?: 110f
    }
    var paths: List<List<Offset>> = emptyList()
        private set
    /** Danau/kolam area ini (pusat, jari-jari) atau null. */
    val pond: Pair<Offset, Offset>? get() = region.pondWorld

    internal val rnd = Random(seed)
    internal var nextId = 0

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

    enum class Biome { MEADOW, FOREST, HIGHLAND, SNOW, SHORE, STEPPE, MESA, MARSH }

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
        if (r.landmark == Landmark.MOBA) return MobaMap.biome(x, y)
        if (inPond(x, y, 520f) && !inPond(x, y, 0f)) return if (r.base == Biome.MARSH) Biome.MARSH else Biome.SHORE
        val seed = 3 + r.area.ordinal * 7
        if (r.landmark == Landmark.LAIR && y < r.h * 0.22f + vnoise(x, 0f, 3000f, seed) * 900f) return Biome.SNOW
        val sec = r.secondary
        if (sec != null && vnoise(x, y, 3400f, seed) > 0.86f - r.secondaryAmount) return sec
        // Petak berbatu: Floor 2 memakai batu merah (mesa), rawa tidak punya petak berbatu
        val rocky = if (r.floor >= 2) Biome.MESA else Biome.HIGHLAND
        if (r.base != rocky && r.base != Biome.HIGHLAND && r.base != Biome.MARSH && vnoise(x, y, 2600f, seed + 1) > 0.8f) return rocky
        return r.base
    }

    private class Chunk(val decor: List<Decor>, val nodes: List<GatherNode>, val monsters: List<FieldMonster>)
    private val chunks = HashMap<Long, Chunk>()
    private var lastChunkKey = Long.MIN_VALUE
    private fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) or (cy.toLong() and 0xffffffffL)

    // ---------------- Duduk istirahat ----------------
    /** Duduk: HP & MP pulih cepat; berdiri = pulih pelan. Batal saat bergerak, menyerang, atau terkena serangan. */
    var sitting = false
        private set
    fun toggleSit() {
        if (sitting) { sitting = false; return }
        when {
            dead -> return
            flying -> { floats += FloatText("Mendarat dulu", px, py - 120f, Color(0xFFFFD54F), false); return }
            mounted -> { floats += FloatText("Turun dari tunggangan dulu", px, py - 120f, Color(0xFFFFD54F), false); return }
        }
        sitting = true
        stopNav(); targetId = null; chase = false; gathering = null
        floats += FloatText("ISTIRAHAT", px, py - 130f, Color(0xFF69F0AE), false)
    }

    // ---------------- Kemah NPC (zona aman) & titik pencarian quest CARI ----------------
    /** NPC pemberi quest di kemah area ini (null bila tidak ada). */
    val campNpc: com.aincrad.launcher.domain.model.QuestGiver?
        get() = com.aincrad.launcher.domain.model.SideQuests.givers.firstOrNull { it.key.startsWith("camp_") && it.city == region.area.name }
    val campPos: Offset get() = Offset(region.hub.x - 260f, region.hub.y + 140f)
    /** Radius zona aman di sekitar kemah: monster tidak mengejar ke sini. */
    val safeRadius: Float get() = if (campNpc != null) 700f else 0f
    val inSafeZone: Boolean get() = safeRadius > 0f && hypot(px - region.hub.x, py - region.hub.y) < safeRadius
    val nearCampNpc: Boolean get() = campNpc != null && !dead && hypot(px - campPos.x, py - campPos.y) < 190f
    private val foundSpots = HashSet<String>()

    /** Titik pencarian aktif di area ini: quest CARI yang sedang berjalan & belum ditemukan. */
    fun activeFindSpots(): List<Pair<String, Offset>> = character.activeQuests
        .filter { it.def.type == com.aincrad.launcher.domain.model.QuestType.FIND && !it.ready }
        .mapNotNull { q -> FieldRegions.findSpots[q.def.targetId]?.takeIf { it.first == region.area }?.let { q.def.targetId to Offset(it.second.x * worldW, it.second.y * worldH) } }

    private fun updateFindSpots() {
        activeFindSpots().forEach { (id, p) ->
            if (id !in foundSpots && hypot(px - p.x, py - p.y) < 110f) {
                foundSpots += id
                floats += FloatText("Ditemukan!", p.x, p.y - 120f, Color(0xFFFFD54F), true)
                effects += Effect(EffectType.BURST, p.x, p.y - 30f, Color(0xFFFFD54F), 140f, 0.6f)
                com.aincrad.launcher.ui.world.QuestHooks.find?.invoke(id)
            }
        }
    }

    // ---------------- Dungeon: portal kesulitan ----------------
    var dungeonDiff = DungeonDifficulty.NORMAL
        private set
    /** Pintu labirin terbuka (kesulitan sudah dipilih untuk kunjungan ini). */
    var dungeonOpen = false
        private set
    /** Jumlah pemain yang ikut masuk (party online menyusul; sekarang solo = 1). Stat boss × jumlah ini. */
    var partySize = 1
    val nearDungeonPortal: Boolean
        get() = region.landmark == Landmark.LABYRINTH && !dungeonOpen && !dead && hypot(px - Dungeon.portal.x, py - Dungeon.portal.y) < 230f

    /** Pilih kesulitan di portal: monster labirin dibuat ulang lalu pemain diteleport ke dalam. */
    fun enterDungeon(d: DungeonDifficulty) {
        dungeonDiff = d
        dungeonOpen = true
        reloadDungeonChunks()
        effects += Effect(EffectType.RING, px, py - 20f, d.color, 220f, 0.6f)
        px = Dungeon.entrance.x - 420f
        py = Dungeon.entrance.y
        effects += Effect(EffectType.BURST, px, py - 40f, d.color, 200f, 0.7f)
        floats += FloatText("LABIRIN · ${d.label.uppercase()}", px, py - 160f, d.color, true)
        shake = 0.6f
    }

    private fun reloadDungeonChunks() {
        val db = Dungeon.bounds
        chunks.keys.filter { kk ->
            val x = (kk shr 32).toInt(); val y = kk.toInt()
            x * CHUNK < db.right && (x + 1) * CHUNK > db.left && y * CHUNK < db.bottom && (y + 1) * CHUNK > db.top
        }.forEach { kk ->
            val c = chunks.remove(kk) ?: return@forEach
            decor.removeAll(c.decor.toSet()); nodes.removeAll(c.nodes.toSet()); monsters.removeAll(c.monsters.toSet())
        }
        targetId = null
        updateChunks(force = true)
    }

    /** Skala monster di dalam labirin sesuai kesulitan; boss juga × jumlah pemain. */
    private fun dz(def: MonsterDef, x: Float, y: Float, boss: Boolean): MonsterDef {
        if (region.landmark != Landmark.LABYRINTH || !Dungeon.inside(x, y)) return def
        val d = dungeonDiff
        val n = if (boss) partySize.coerceAtLeast(1) else 1
        return def.copy(
            maxHp = (def.maxHp * d.hp * n).toInt().coerceAtLeast(1),
            attack = (def.attack * d.atk * n).toInt().coerceAtLeast(1),
            exp = (def.exp * d.reward).toLong().coerceAtLeast(1L),
            col = (def.col * d.reward).toLong().coerceAtLeast(1L),
        )
    }

    /** Muat chunk di sekitar pemain, lepas yang jauh. Murah: hanya bekerja saat pindah chunk. */
    /** Radius chunk yang dimuat (lebih besar saat kamera zoom jauh). */
    var chunkRadius = 2
        set(v) { if (field != v) { field = v; lastChunkKey = Long.MIN_VALUE } }

    private fun updateChunks(force: Boolean = false) {
        val cx = (px / CHUNK).toInt()
        val cy = (py / CHUNK).toInt()
        val k = key(cx, cy)
        if (!force && k == lastChunkKey) return
        lastChunkKey = k
        val rr = chunkRadius
        for (dx in -rr..rr) for (dy in -rr..rr) {
            val x = cx + dx; val y = cy + dy
            if (x < 0 || y < 0 || x * CHUNK >= worldW || y * CHUNK >= worldH) continue
            val kk = key(x, y)
            if (kk !in chunks) {
                val c = generateChunk(x, y)
                chunks[kk] = c
                decor += c.decor; nodes += c.nodes; monsters += c.monsters
            }
        }
        val far = chunks.keys.filter { kk -> val x = (kk shr 32).toInt(); val y = kk.toInt(); kotlin.math.abs(x - cx) > rr + 1 || kotlin.math.abs(y - cy) > rr + 1 }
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
        val s = scaledRaw(def, level)
        // Monster Floor 2/3: lebih tebal, lebih keras memukul, hadiah lebih besar (Floor 3 paling keras)
        val f3 = (Bestiary.floor3 + Bestiary.floor4 + Bestiary.floor5 + Bestiary.floor6).any { it.id == def.id }
        if (!f3 && Bestiary.floor2.none { it.id == def.id }) return s
        val hp = if (f3) HARD3_HP else HARD_HP
        val atk = if (f3) HARD3_ATK else HARD_ATK
        val df = if (f3) HARD3_DEF else HARD_DEF
        val rw = if (f3) HARD3_REWARD else HARD_REWARD
        return s.copy(maxHp = (s.maxHp * hp).toInt(), attack = (s.attack * atk).toInt(), defense = (s.defense * df).toInt(),
            exp = (s.exp * rw).toLong(), col = (s.col * rw).toLong())
    }

    private fun scaledRaw(def: MonsterDef, level: Int): MonsterDef {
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

    /** Monster biasa di area: Floor 2 punya skill area & peluang Elite. */
    private fun spawnMob(r: Random, def: MonsterDef, x: Float, y: Float): FieldMonster {
        val f3 = Bestiary.floor3.any { it.id == def.id }
        val hard = region.floor >= 2 && (f3 || Bestiary.floor2.any { it.id == def.id })
        if (hard && r.nextFloat() < (if (f3) ELITE_CHANCE3 else ELITE_CHANCE)) {
            val e = def.copy(name = "Elite ${def.name}", maxHp = (def.maxHp * 2.2f).toInt(), attack = (def.attack * 1.3f).toInt(),
                defense = (def.defense * 1.15f).toInt(), exp = def.exp * 3, col = def.col * 3)
            return FieldMonster(nextId++, e, x, y, sizeMul = 1.22f, elite = true).also { it.skillTimer = 3f + r.nextFloat() * 4f }
        }
        return FieldMonster(nextId++, def, x, y, skilled = hard).also { if (hard) it.skillTimer = (if (f3) 3f else 4f) + r.nextFloat() * (if (f3) 6f else 8f) }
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
        val base = scaledTo(Bestiary.find(baseId) ?: Bestiary.floor1.first(), level)
        return if (rank == 2) base.copy(name = name, maxHp = base.maxHp * 16, attack = (base.attack * 1.8f).toInt(), defense = (base.defense * 1.5f).toInt(),
            exp = base.exp * 15, col = base.col * 15, isBoss = true, dropItemId = drop, dropChance = if (drop != null) 0.35f else 0f)
        else base.copy(name = name, maxHp = base.maxHp * 6, attack = (base.attack * 1.4f).toInt(), defense = (base.defense * 1.25f).toInt(),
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
        Landmark.MOBA -> MobaMap.blocked(x, y, pad)
        Landmark.LABYRINTH -> Dungeon.blocked(x, y, pad) || (!dungeonOpen && x > Dungeon.barrier.left - pad && x < Dungeon.barrier.right + pad && y > Dungeon.barrier.top - pad && y < Dungeon.barrier.bottom + pad)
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
        if (reg.landmark == Landmark.MOBA) {
            // Arena PvP: semak & pohon hanya di hutan (di luar jalur, sungai & tebing), rumput di jalur
            repeat(70) {
                val x = x0 + r.nextFloat() * CHUNK; val y = y0 + r.nextFloat() * CHUNK
                when {
                    MobaMap.blocked(x, y, 60f) -> Unit
                    MobaMap.onLane(x, y, 120f) || MobaMap.inRiver(x, y) -> if (r.nextFloat() < 0.35f) dec += Decor(DecorType.GRASS, x, y, 0.7f + r.nextFloat() * 0.4f, r.nextInt(4))
                    MobaMap.nearBase(x, y) -> Unit
                    else -> dec += Decor(if (r.nextFloat() < 0.12f) DecorType.TREE else if (r.nextFloat() < 0.4f) DecorType.BUSH else if (r.nextFloat() < 0.5f) DecorType.FLOWER else DecorType.GRASS, x, y, 0.8f + r.nextFloat() * 0.5f, r.nextInt(4))
                }
            }
            return Chunk(dec, nds, mons)
        }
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
            Biome.STEPPE -> {
                place(DecorType.TALLGRASS, 70, 12f, 0.8f); place(DecorType.BUSH, 6, 70f); place(DecorType.ROCK, 4, 70f); place(DecorType.TREE, 3, 90f, 0.8f)
                place(DecorType.FLOWER, 10, 10f, 0.6f)
                if (reg.landmark == Landmark.PASTURE || reg.landmark == Landmark.VALLEY) place(DecorType.HAYBALE, 3, 80f, 0.9f)
            }
            Biome.MESA -> {
                place(DecorType.BUTTE, 2, 160f, 0.9f); place(DecorType.ROCK, 18, 80f, 0.9f); place(DecorType.CACTUS, 9, 60f, 0.8f)
                place(DecorType.DEAD_TREE, 3, 80f, 0.8f); place(DecorType.TALLGRASS, 12, 12f, 0.6f)
                if (reg.landmark == Landmark.GORGE) place(DecorType.CRYSTAL, 7, 80f, 0.9f)
            }
            Biome.MARSH -> {
                place(DecorType.DEAD_TREE, 14, 90f, 0.9f); place(DecorType.REED, 45, 12f, 0.8f); place(DecorType.BUSH, 6, 70f); place(DecorType.TREE, 4, 90f, 0.9f)
            }
        }
        if (reg.landmark == Landmark.GORGE && biome == Biome.HIGHLAND) place(DecorType.CRYSTAL, 6, 80f, 0.9f)
        // Floor 3: pohon menara, jamur bercahaya, batu bulan, paku es, jaring raksasa, pakis
        when (reg.landmark) {
            Landmark.GLADE -> { place(DecorType.GIANT_TREE, 3, 200f, 1f); place(DecorType.FERN, 22, 12f, 0.8f); place(DecorType.GLOWSHROOM, 4, 30f, 0.8f) }
            Landmark.FALLS -> { place(DecorType.FERN, 10, 12f, 0.8f); place(DecorType.GIANT_TREE, 1, 200f, 0.8f) }
            Landmark.MOOR -> { place(DecorType.MOONSTONE, 3, 90f, 0.9f); place(DecorType.GLOWSHROOM, 3, 30f, 0.7f) }
            Landmark.FROST -> { place(DecorType.ICE_SPIKE, 9, 70f, 0.9f) }
            Landmark.HOLLOW -> { place(DecorType.WEB, 5, 60f, 1f); place(DecorType.GLOWSHROOM, 14, 30f, 0.9f); place(DecorType.GIANT_TREE, 1, 200f, 0.9f) }
            Landmark.ELFWOOD -> { place(DecorType.GIANT_TREE, 2, 200f, 0.9f); place(DecorType.GLOWSHROOM, 7, 30f, 0.8f); place(DecorType.FERN, 8, 12f, 0.7f) }
            else -> Unit
        }
        // Bahan kumpul
        val oreLand = biome == Biome.HIGHLAND || biome == Biome.SNOW || biome == Biome.MESA || reg.landmark == Landmark.MINES
        repeat(if (oreLand) 5 else 2) {
            val x = x0 + r.nextFloat() * CHUNK; val y = y0 + r.nextFloat() * CHUNK
            if (ok(x, y, 60f) && !blocked(x, y, 40f)) nds += GatherNode(nextId++, if (oreLand) NodeType.ORE else NodeType.HERB, x, y)
        }
        // Kawanan monster: jenis & level mengikuti sub-zona terdekat
        val sub = subAt(x0 + CHUNK / 2, y0 + CHUNK / 2)
        val baseDef = Bestiary.find(sub.monsterId) ?: Bestiary.floor1.first()
        val entryDist = hypot(x0 + CHUNK / 2 - spawnX, y0 + CHUNK / 2 - spawnY)
        if (entryDist > 900f && reg.landmark != Landmark.LABYRINTH) repeat(1 + r.nextInt(2)) {
            val gx = x0 + 200f + r.nextFloat() * (CHUNK - 400f); val gy = y0 + 200f + r.nextFloat() * (CHUNK - 400f)
            if (inPond(gx, gy, 200f) || gy < 300f || gates.any { hypot(it.x - gx, it.y - gy) < 700f }) return@repeat
            val lv = reg.levelAt(subAt(gx, gy).difficulty)
            repeat(3 + r.nextInt(3)) {
                val x = gx + r.nextFloat() * 360f - 180f; val y = gy + r.nextFloat() * 360f - 180f
                if (!inPond(x, y, 40f)) mons += spawnMob(r, scaledTo(baseDef, lv + r.nextInt(3) - 1), x, y)
            }
        }
        // Kamp tetap di pusat tiap sub-zona & penjaga dungeon
        val camps = buildList {
            reg.zones.forEach { z -> add(Triple(z.monsterId, 6, Offset(z.fx * worldW, z.fy * worldH) to reg.levelAt(z.difficulty))) }
            if (reg.landmark == Landmark.LABYRINTH) Dungeon.guards.forEach { (p, n) -> val z = subAt(p.x, p.y); add(Triple(z.monsterId, n, p to reg.levelAt(z.difficulty))) }
        }
        camps.filter { (_, _, cl) -> val c = cl.first; c.x >= x0 && c.x < x0 + CHUNK && c.y >= y0 && c.y < y0 + CHUNK }.forEach { (id, n, cl) ->
            val (c, lv) = cl
            val def = Bestiary.find(id) ?: return@forEach
            repeat(n) {
                var x = c.x + r.nextFloat() * 520f - 260f
                var y = c.y + r.nextFloat() * 520f - 260f
                if (blocked(x, y, 30f) || inPond(x, y, 40f)) { x = c.x; y = c.y }
                mons += spawnMob(r, dz(scaledTo(def, lv + r.nextInt(3) - 1), x, y, false), x, y)
            }
        }
        // Mini boss & boss utama di chunk ini
        bosses.filter { b -> b.at.x >= x0 && b.at.x < x0 + CHUNK && b.at.y >= y0 && b.at.y < y0 + CHUNK }.forEach { b ->
            val bd = bossDef(b.baseId, b.name, b.level, b.rank, b.drop).let { d ->
                // Nerius: boss lantai Floor 3 lebih tebal & keras dari Asterion
                if (b.rank == 2 && b.baseId == "nerius") d.copy(maxHp = (d.maxHp * 1.5f).toInt(), attack = (d.attack * 1.2f).toInt(), defense = (d.defense * 1.15f).toInt()) else d
            }
            mons += FieldMonster(nextId++, dz(bd, b.at.x, b.at.y, true), b.at.x, b.at.y, rank = b.rank,
                sizeMul = if (b.rank == 2 && b.baseId == "nerius") FINAL_SIZE3 else if (b.rank == 2 && b.baseId == "taurus_king") FINAL_SIZE else if (b.rank == 2) 1.9f else 1.45f)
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
                    region.landmark == Landmark.LABYRINTH && Dungeon.inside(x, y) -> if (Dungeon.blocked(x, y, 0f)) 0xFFC9A66B.toInt() else 0xFFB7CFD6.toInt()
                    else -> when (biomeAt(x, y)) {
                        Biome.MEADOW -> 0xFF7CB342.toInt()
                        Biome.FOREST -> 0xFF2E6B2A.toInt()
                        Biome.HIGHLAND -> 0xFF9E9079.toInt()
                        Biome.SNOW -> 0xFFE8F1F7.toInt()
                        Biome.SHORE -> 0xFFE3D19D.toInt()
                        Biome.STEPPE -> 0xFFC9B45A.toInt()
                        Biome.MESA -> 0xFFC2713E.toInt()
                        Biome.MARSH -> 0xFF4E6B47.toInt()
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
        if (r.landmark == Landmark.LABYRINTH) Dungeon.use(r.floor)
        region = r
        worldW = r.w
        worldH = r.h
        if (flying && (r.landmark == Landmark.LABYRINTH || r.landmark == Landmark.ARENA)) { flying = false; flyAlt = 0f }
        dungeonOpen = false
        foundSpots.clear()
        chunks.clear(); decor.clear(); nodes.clear(); monsters.clear(); floats.clear(); effects.clear()
        allies.clear(); scheduled.clear(); sanctuary = null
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
    val altar: Offset? get() = if (region.landmark == Landmark.ARENA || region.landmark == Landmark.MOBA) null else region.altar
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
        internal set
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
        moba = null
        allies.clear()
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

    fun cooldownOf(skill: FieldSkill): Float = when {
        skill.scrollSlot >= 0 -> scrollOf(skill)?.cooldown ?: 5f
        skill == FieldSkill.WHIRL && branch != null -> branch!!.skillCooldown * (if (character.classRank >= 3) 0.75f else 1f)
        else -> skill.cooldown
    }

    /** Buff aktif berbatas waktu. */
    val buffs = mutableListOf<TimedBuff>()
    fun addBuff(b: TimedBuff) {
        buffs.removeAll { it.name == b.name }
        buffs += b
        floats += FloatText(b.name, px, py - 150f, b.color, false)
    }
    private var blessCheck = 0f

    /** Berkat kota Wilwatikta (tersimpan di karakter) jadi buff field selama masih aktif. */
    private fun syncBlessings() {
        val now = System.currentTimeMillis()
        val royal = (character.royalUntil - now) / 1000f
        if (royal > 0f && buffs.none { it.name == BLESS_ROYAL }) addBuff(TimedBuff(BLESS_ROYAL, Color(0xFFFFD54F), royal, atk = 0.05f, def = 0.05f))
        val temple = (character.templeUntil - now) / 1000f
        if (temple > 0f && buffs.none { it.name == BLESS_TEMPLE }) addBuff(TimedBuff(BLESS_TEMPLE, Color(0xFFFFF8E1), temple, def = 0.10f))
    }

    internal val buffAtk get() = 1f + buffs.sumOf { it.atk.toDouble() }.toFloat()
    private val buffDef get() = (buffs.sumOf { it.def.toDouble() }.toFloat() +
        (if (character.hasBranch(ClassBranch.SUMMONER)) allies.count { it.alive } * 0.05f else 0f)).coerceAtMost(0.7f)

    // ---------------- Sekutu, status & cabang job ----------------

    /** Sekutu aktif (summon). */
    val allies = mutableListOf<Ally>()
    private val scheduled = mutableListOf<Scheduled>()
    /** Kebal (Vanish Strike). */
    var invulnT = 0f
        private set
    /** Lingkaran Sanctuary aktif (pusat) & sisa waktu. */
    var sanctuary: Offset? = null
        private set
    var sanctuaryT = 0f
        private set
    private var bloodRageT = 0f
    private var hitCount = 0
    private var allyRegen = 0f

    private fun later(delay: Float, run: () -> Unit) { scheduled += Scheduled(delay, run) }

    /** Cabang aktif (null sebelum rank 2). */
    val branch: ClassBranch? get() = character.branch

    /** Profil serangan biasa sesuai kelas & cabang (ritme, jarak, damage berbeda per kelas). */
    val profile: AttackProfile
        get() {
            val b = branch
            return when (character.charClass) {
                CharClass.SWORDSMAN -> AttackProfile(if (b == ClassBranch.BLADEMASTER) 0.42f else 0.55f, 78f, 1f, 0f, false)
                CharClass.KNIGHT -> AttackProfile(0.8f, 82f, 1.25f, 0f, false)
                CharClass.ASSASSIN -> AttackProfile(0.4f, 72f, 0.8f, if (b == ClassBranch.PHANTOM) 0.2f else 0.1f, false)
                CharClass.MAGE -> AttackProfile(0.9f, 240f, 1.1f, 0f, true)
                CharClass.ARCHER -> AttackProfile(0.6f, if (b == ClassBranch.SNIPER) 360f else 280f, 1f, if (b == ClassBranch.SNIPER) 0.1f else 0.05f, true)
                CharClass.CLERIC -> if (b == ClassBranch.MONK) AttackProfile(0.45f, 78f, 0.85f, 0.03f, false) else AttackProfile(0.7f, 130f, 0.9f, 0f, true)
            }
        }

    /** Kekuatan dasar serangan: Mage & Cleric ikut memakai INT. */
    private fun basePower(): Int = character.attack + when (character.charClass) {
        CharClass.MAGE -> character.totalOf(StatType.INT) * 2
        CharClass.CLERIC -> character.totalOf(StatType.INT)
        else -> 0
    }

    /** Pengali skill: rank kelas, Archmage +20%. */
    private fun skillMul(): Float = character.skillPower * (1f + 0.15f * (character.classRank - 1)) * (if (character.hasBranch(ClassBranch.ARCHMAGE)) 1.2f else 1f)

    private fun healMul(): Float = when {
        character.hasBranch(ClassBranch.SAINT) -> 1.3f
        character.hasBranch(ClassBranch.PALADIN) -> 1.2f
        else -> 1f
    }

    /** Pulihkan HP pemain (dengan bonus penyembuh) dan tampilkan angka. */
    private fun healPlayer(amount: Int, big: Boolean = false) {
        if (amount <= 0 || dead) return
        val h = (amount * healMul()).roundToInt()
        hp = min(maxHp, hp + h)
        if (big || h >= maxHp / 20) floats += FloatText("+$h", px, py - 120f, Color(0xFF69F0AE), big)
    }

    private fun healAllies(frac: Float) {
        allies.filter { it.alive }.forEach { a ->
            a.hp = min(a.maxHp, a.hp + (a.maxHp * frac * healMul()).roundToInt())
            effects += Effect(EffectType.HEAL, a.x, a.y - 30f, Color(0xFF69F0AE), 50f, 0.6f)
        }
    }

    private fun poison(m: FieldMonster, seconds: Float, dps: Int) {
        if (!m.alive) return
        m.poisonT = max(m.poisonT, seconds)
        m.poisonDps = max(m.poisonDps, dps.coerceAtLeast(1))
    }

    private fun stun(m: FieldMonster, seconds: Float) {
        if (!m.alive || m.rank == 2) return
        m.stunT = max(m.stunT, seconds)
        m.castT = 0f
        floats += FloatText("PINGSAN", m.x, m.y - 110f, Color(0xFFFFEB3B), false)
    }

    /** Panggil sekutu Summoner sesuai rank (2: Roh Api, 3: + Golem, 4: + Phoenix). */
    private fun summonAllies() {
        allies.removeAll { it.companionId == null && it.mobaKind < 0 }
        val rank = character.classRank
        val kinds = buildList { add(AllyKind.SPIRIT); if (rank >= 3) add(AllyKind.GOLEM); if (rank >= 4) add(AllyKind.PHOENIX) }
        val power = basePower() * (if (rank >= 3) 1.2f else 1f)
        kinds.forEachIndexed { i, k ->
            val a = i * 2.1f
            val ax = px + kotlin.math.cos(a) * 110f
            val ay = py + kotlin.math.sin(a) * 60f
            allies += Ally(nextId++, k, ax, ay, (maxHp * k.hpMul).roundToInt().coerceAtLeast(50), (power * k.atkMul).roundToInt().coerceAtLeast(5), (character.defense * 0.8f).roundToInt())
            effects += Effect(EffectType.HOLY, ax, ay - 40f, k.color, 90f, 0.8f)
            effects += Effect(EffectType.RING, ax, ay, k.color, 120f, 0.6f)
        }
        floats += FloatText("SUMMON: " + kinds.joinToString(" + ") { it.label }, px, py - 160f, Color(0xFFCE93D8), true)
    }

    /**
     * Anggota party NPC (disewa di Kedai Medang) mengikuti pemain di field biasa.
     * Tidak ikut ke Colosseum / PvP Arena. Stat dihitung ulang saat pemain naik level.
     */
    private fun syncCompanions() {
        val want = if (arena == null && moba == null && region.landmark != Landmark.ARENA && region.landmark != Landmark.MOBA) character.activeCompanions() else emptyList()
        fun sig(id: String?) = id?.let { character.gearOf(it).fold(0) { acc, v -> acc * 16 + v } } ?: 0
        val have = allies.filter { it.isCompanion }
        if (have.size == want.size && have.all { a -> a.companionId in want && a.lvl == character.level && a.gearSig == sig(a.companionId) }) return
        allies.removeAll { it.isCompanion && (it.companionId !in want || it.lvl != character.level || it.gearSig != sig(it.companionId)) }
        want.forEachIndexed { i, id ->
            if (allies.any { it.companionId == id }) return@forEachIndexed
            val def = com.aincrad.launcher.domain.model.Companions.get(id) ?: return@forEachIndexed
            val kind = when (def.role) {
                com.aincrad.launcher.domain.model.CompanionRole.TANK -> AllyKind.TANK
                com.aincrad.launcher.domain.model.CompanionRole.HEALER -> AllyKind.HEALER
                com.aincrad.launcher.domain.model.CompanionRole.RANGER -> AllyKind.RANGER
                com.aincrad.launcher.domain.model.CompanionRole.CASTER -> AllyKind.CASTER
                com.aincrad.launcher.domain.model.CompanionRole.FIGHTER -> AllyKind.FIGHTER
            }
            val ax = px - 140f + i * 140f
            val ay = py + 90f
            val (gAtk, gHp, gDef) = com.aincrad.launcher.domain.model.Companions.gearBonus(character.gearOf(id))
            allies += Ally(nextId++, kind, ax, ay, (maxHp * kind.hpMul * (1f + gHp)).roundToInt().coerceAtLeast(80),
                (basePower() * kind.atkMul * 0.9f * (1f + gAtk)).roundToInt().coerceAtLeast(5),
                (character.defense * (if (kind == AllyKind.TANK) 1.3f else 0.85f) * (1f + gDef)).roundToInt()).also { a ->
                a.look = def.look; a.name = def.name; a.companionId = id; a.lvl = character.level; a.life = Float.MAX_VALUE; a.gearSig = sig(id)
            }
        }
    }

    private fun updateAllies(dt: Float) {
        if (allies.isEmpty()) return
        val it = allies.iterator()
        var idx = 0
        while (it.hasNext()) {
            val a = it.next()
            a.cd = max(0f, a.cd - dt)
            a.hitFlash = max(0f, a.hitFlash - dt * 4f)
            a.swing = max(0f, a.swing - dt * 3f)
            a.phase += dt * 6f
            val mv = if (dt > 0f) hypot(a.x - a.prevX, a.y - a.prevY) / dt else 0f
            a.moving += ((if (mv > 5f) 1f else 0f) - a.moving) * min(1f, dt * 8f)
            if (a.moving > 0.3f) a.walkPhase += dt * 9f
            a.prevX = a.x; a.prevY = a.y
            // Unit tim biru PvP Arena dikendalikan AI arena
            if (a.mobaKind >= 0) {
                moba?.updateBlue(this, a, dt)
                continue
            }
            // Anggota party: tumbang lalu bangkit lagi di dekat pemain
            if (a.isCompanion) {
                if (a.hp <= 0) {
                    if (a.reviveT <= 0f) {
                        a.reviveT = COMPANION_REVIVE
                        effects += Effect(EffectType.BURST, a.x, a.y - 30f, a.kind.color, 60f, 0.5f)
                        floats += FloatText("${a.name} tumbang!", a.x, a.y - 150f, Color(0xFFFF8A80), false)
                    }
                    a.reviveT -= dt
                    if (a.reviveT <= 0f && !dead) {
                        a.hp = a.maxHp / 2
                        a.x = px - 90f; a.y = py + 70f
                        effects += Effect(EffectType.HOLY, a.x, a.y - 40f, Color(0xFF69F0AE), 90f, 0.7f)
                        floats += FloatText("${a.name} bangkit", a.x, a.y - 150f, Color(0xFF69F0AE), false)
                    }
                    idx++
                    continue
                }
                if (dead) { idx++; continue }
                companionAct(a, idx, dt)
                idx++
                continue
            }
            a.life -= dt
            if (!a.alive || dead) {
                effects += Effect(EffectType.BURST, a.x, a.y - 30f, a.kind.color, 60f, 0.5f)
                it.remove()
                continue
            }
            // Target: target pemain bila dekat, kalau tidak musuh terdekat pemain
            val tgt = target?.takeIf { t -> dist(t.x, t.y, a.x, a.y) < 700f }
                ?: monsters.filter { m -> m.alive && dist(m.x, m.y, px, py) < 520f }.minByOrNull { m -> dist(m.x, m.y, a.x, a.y) }
            if (tgt == null) {
                followPlayer(a, idx, dt)
            } else {
                val d = dist(a.x, a.y, tgt.x, tgt.y)
                a.facingLeft = tgt.x < a.x
                if (d > a.kind.reach) {
                    val st = min(d - a.kind.reach + 5f, a.kind.speed * dt)
                    a.x += (tgt.x - a.x) / d * st; a.y += (tgt.y - a.y) / d * st
                } else if (a.cd <= 0f) {
                    a.cd = a.kind.cd
                    val ang = atan2(tgt.y - a.y, tgt.x - a.x)
                    val dmg = (rollDamage(a.atk, tgt.def.defense) / buffAtk).roundToInt().coerceAtLeast(1)
                    when (a.kind) {
                        AllyKind.SPIRIT -> {
                            effects += Effect(EffectType.DASH, (a.x + tgt.x) / 2f, (a.y + tgt.y) / 2f - 40f, a.kind.color, 40f, 0.25f, ang)
                            effects += Effect(EffectType.FIRE, tgt.x, tgt.y - 30f, a.kind.color, 50f, 0.5f)
                            damageMonster(tgt, dmg, false, a.kind.color)
                            poison(tgt, 2f, dmg / 6)
                        }
                        AllyKind.PHOENIX -> {
                            effects += Effect(EffectType.FIRE, tgt.x, tgt.y - 30f, a.kind.color, 150f, 0.7f)
                            monsters.filter { m -> m.alive && dist(m.x, m.y, tgt.x, tgt.y) < 150f }.take(6).forEach { m ->
                                damageMonster(m, if (m === tgt) dmg else (dmg * 0.6f).roundToInt().coerceAtLeast(1), false, a.kind.color)
                            }
                        }
                        else -> {
                            effects += Effect(EffectType.EARTH, tgt.x, tgt.y - 20f, a.kind.color, 70f, 0.5f)
                            damageMonster(tgt, dmg, false, a.kind.color)
                        }
                    }
                    if (tgt.mode != MonsterMode.CHASE && tgt.alive) { tgt.mode = MonsterMode.CHASE }
                }
            }
            // Golem men-taunt musuh di sekitarnya (peran tank)
            if (a.kind.taunt) tauntAround(a, dt)
            idx++
        }
    }

    private fun followPlayer(a: Ally, idx: Int, dt: Float) {
        val ang = idx * 2.1f + time * 0.3f
        val fx = px + cos(ang) * 130f
        val fy = py + sin(ang) * 70f
        val d = dist(a.x, a.y, fx, fy)
        if (d > 900f) { a.x = fx; a.y = fy; return }
        if (d > 20f) { val st = min(d, a.kind.speed * (if (d > 300f) 1.8f else 1.3f) * dt); a.x += (fx - a.x) / d * st; a.y += (fy - a.y) / d * st; a.facingLeft = fx < a.x }
    }

    private fun tauntAround(a: Ally, dt: Float) {
        a.tauntCd -= dt
        if (a.tauntCd > 0f) return
        a.tauntCd = if (a.isCompanion) 4f else 3f
        monsters.filter { m -> m.alive && m.rank < 2 && dist(m.x, m.y, a.x, a.y) < 300f }.forEach { m ->
            m.tauntAllyId = a.id
            m.tauntT = 3.5f
            if (m.mode != MonsterMode.CHASE) m.mode = MonsterMode.CHASE
        }
        effects += Effect(EffectType.RING, a.x, a.y - 10f, Color(0xFF90CAF9), 300f, 0.5f)
    }

    /** AI anggota party: tank memprovokasi, penyembuh memulihkan, pemanah & penyihir menyerang dari jauh. */
    private fun companionAct(a: Ally, idx: Int, dt: Float) {
        // Penyembuh: pulihkan pemain / anggota lain yang terluka
        if (a.kind == AllyKind.HEALER && a.cd <= 0f) {
            val hurt = allies.filter { o -> o.alive && o.isCompanion && o.hp < o.maxHp * 0.6f }.minByOrNull { o -> o.hp / o.maxHp.toFloat() }
            if (hp < maxHp * 0.7f && dist(a.x, a.y, px, py) < 520f) {
                a.cd = 2.2f; a.swing = 1f
                val h = (a.atk * 2.6f).roundToInt().coerceAtLeast(maxHp / 15)
                hp = min(maxHp, hp + h)
                floats += FloatText("+$h", px, py - 120f, Color(0xFF69F0AE), false)
                effects += Effect(EffectType.HEAL, px, py - 30f, Color(0xFF69F0AE), 70f, 0.7f)
                effects += Effect(EffectType.HOLY, a.x, a.y - 60f, Color(0xFF69F0AE), 50f, 0.5f)
                return
            }
            if (hurt != null && dist(a.x, a.y, hurt.x, hurt.y) < 520f) {
                a.cd = 2.2f; a.swing = 1f
                hurt.hp = min(hurt.maxHp, hurt.hp + (a.atk * 2.2f).roundToInt().coerceAtLeast(hurt.maxHp / 12))
                effects += Effect(EffectType.HEAL, hurt.x, hurt.y - 30f, Color(0xFF69F0AE), 60f, 0.6f)
                return
            }
        }
        if (a.kind == AllyKind.TANK) tauntAround(a, dt)
        val tgt = target?.takeIf { t -> t.alive && dist(t.x, t.y, a.x, a.y) < 750f }
            ?: monsters.filter { m -> m.alive && (m.mode == MonsterMode.CHASE || dist(m.x, m.y, px, py) < 420f) && dist(m.x, m.y, px, py) < 650f }
                .minByOrNull { m -> dist(m.x, m.y, a.x, a.y) }
        if (tgt == null || dist(a.x, a.y, px, py) > 1100f) { followPlayer(a, idx, dt); return }
        val d = dist(a.x, a.y, tgt.x, tgt.y)
        a.facingLeft = tgt.x < a.x
        val reach = a.kind.reach + (if (a.kind.reach < 100f) 20f * tgt.sizeMul else 0f)
        if (d > reach) {
            val st = min(d - reach + 5f, a.kind.speed * dt)
            a.x += (tgt.x - a.x) / d * st; a.y += (tgt.y - a.y) / d * st
            return
        }
        if (a.cd > 0f) return
        a.cd = a.kind.cd
        a.swing = 1f
        val ang = atan2(tgt.y - a.y, tgt.x - a.x)
        val dmg = (rollDamage(a.atk, tgt.def.defense) / buffAtk).roundToInt().coerceAtLeast(1)
        when (a.kind) {
            AllyKind.RANGER -> {
                shots += Shot(a.x, a.y - 70f, tgt, ShotKind.ARROW, a.kind.color, (d / 900f).coerceIn(0.15f, 0.45f))
                later((d / 900f).coerceIn(0.15f, 0.45f)) { damageMonster(tgt, dmg, false, a.kind.color) }
            }
            AllyKind.CASTER -> {
                effects += Effect(EffectType.FIRE, tgt.x, tgt.y - 30f, a.kind.color, 140f, 0.6f)
                monsters.filter { m -> m.alive && dist(m.x, m.y, tgt.x, tgt.y) < 150f }.take(6).forEach { m ->
                    damageMonster(m, if (m === tgt) dmg else (dmg * 0.6f).roundToInt().coerceAtLeast(1), false, a.kind.color)
                }
            }
            AllyKind.HEALER -> {
                effects += Effect(EffectType.HOLY, tgt.x, tgt.y - 40f, a.kind.color, 60f, 0.5f)
                damageMonster(tgt, dmg, false, a.kind.color)
            }
            else -> {
                effects += Effect(EffectType.SLASH, tgt.x, tgt.y - 30f, a.kind.color, 70f, 0.3f, ang)
                damageMonster(tgt, dmg, false, a.kind.color)
            }
        }
        if (tgt.mode != MonsterMode.CHASE && tgt.alive) tgt.mode = MonsterMode.CHASE
    }

    /** Monster menyerang sekutu (target taunt). */
    internal fun monsterHitAlly(m: FieldMonster, a: Ally, mul: Float = 1f) {
        m.swing = 1f
        if (a.kind == AllyKind.CORE && moba?.exposed(false, a.lane) == false) return
        val dmg = (rollDamage(m.def.attack, a.def) * mul).roundToInt().coerceAtLeast(1)
        a.hp = max(0, a.hp - dmg)
        a.hitFlash = 1f
        floats += FloatText("-$dmg", a.x, a.y - 80f, Color(0xFFFFAB91), false)
    }

    /** Biaya MP skill (skill cabang memakai MP cabang). */
    fun costOf(skill: FieldSkill): Int = when {
        skill == FieldSkill.CLASS_SKILL -> character.charClass.skillMpCost
        skill == FieldSkill.WHIRL && branch != null -> branch!!.skillMp
        skill.scrollSlot >= 0 -> scrollOf(skill)?.mpCost ?: 0
        else -> skill.mpCost
    }

    /** Skill cabang job (tombol kedua). false = batal (tanpa target). */
    private fun castBranchSkill(b: ClassBranch): Boolean {
        val r3 = character.classRank >= 3
        val power = basePower()
        val mul = skillMul() * (if (r3) 1.25f else 1f)
        val col = Color(b.color)
        fun needTarget(range: Float): FieldMonster? = acquireTarget(range) ?: run {
            floats += FloatText("Tidak ada target", px, py - 110f, Color.White, false); null
        }
        when (b) {
            ClassBranch.BLADEMASTER -> {
                val t = needTarget(profile.range + 160f) ?: return false
                faceToward(t.x, t.y); facingLeft = t.x < px
                val hits = if (r3) 10 else 8
                for (i in 0 until hits) later(i * 0.09f) {
                    if (!t.alive) return@later
                    val ang = atan2(t.y - py, t.x - px) + (if (i % 2 == 0) 0.6f else -0.6f)
                    effects += Effect(EffectType.SLASH, t.x, t.y - 30f, col, 55f, 0.2f, ang)
                    attackAnim = 1f
                    val c = rnd.nextFloat() < 0.2f
                    damageMonster(t, (rollDamage(power, t.def.defense) * 0.6f * mul * (if (c) 2f else 1f)).roundToInt().coerceAtLeast(1), c)
                }
                addBuff(TimedBuff("Tempest", col, 5f, speed = 0.2f))
                aggro(t)
            }
            ClassBranch.BERSERKER -> {
                bloodRageT = 8f
                addBuff(TimedBuff("Blood Rage", col, 8f, atk = if (r3) 0.45f else 0.35f))
                effects += Effect(EffectType.RING, px, py - 20f, col, 170f, 0.6f)
                effects += Effect(EffectType.FIRE, px, py - 30f, col, 170f, 0.6f)
                monsters.filter { it.alive && dist(it.x, it.y, px, py) < 170f }.forEach {
                    damageMonster(it, (rollDamage(power, it.def.defense) * 1.5f * mul).roundToInt(), false); aggro(it)
                }
            }
            ClassBranch.PALADIN -> {
                healPlayer((maxHp * (if (r3) 0.35f else 0.25f)).roundToInt(), big = true)
                healAllies(0.25f)
                addBuff(TimedBuff("Holy Aegis", col, 6f, def = 0.4f))
                effects += Effect(EffectType.HOLY, px, py - 50f, col, 140f, 0.9f)
                effects += Effect(EffectType.HEAL, px, py - 40f, Color(0xFF69F0AE), 100f, 0.9f)
            }
            ClassBranch.GUARDIAN -> {
                val near = monsters.filter { it.alive && dist(it.x, it.y, px, py) < (if (r3) 560f else 450f) }
                near.forEach { m -> m.tauntAllyId = null; m.tauntT = 0f; m.mode = MonsterMode.CHASE }
                near.sortedBy { dist(it.x, it.y, px, py) }.take(3).forEach { stun(it, 1f) }
                addBuff(TimedBuff("Provoke", col, 6f, def = 0.5f))
                effects += Effect(EffectType.RING, px, py - 10f, col, if (r3) 560f else 450f, 0.7f)
                effects += Effect(EffectType.EARTH, px, py - 20f, col, 160f, 0.6f)
                floats += FloatText("TAUNT x${near.size}", px, py - 170f, col, true)
            }
            ClassBranch.PHANTOM -> {
                val t = needTarget(420f) ?: return false
                val dx = t.x - px; val dy = t.y - py
                val d = hypot(dx, dy).coerceAtLeast(1f)
                effects += Effect(EffectType.SHADOW, px, py - 40f, col, 80f, 0.5f)
                moveTo(t.x + dx / d * 70f, t.y + dy / d * 40f)
                faceToward(t.x, t.y); facingLeft = t.x < px
                invulnT = 1.5f
                effects += Effect(EffectType.SHADOW, t.x, t.y - 40f, col, 100f, 0.6f)
                effects += Effect(EffectType.SLASH, t.x, t.y - 30f, col, 80f, 0.3f, atan2(-dy, -dx))
                damageMonster(t, (rollDamage(power, t.def.defense) * 3.2f * mul).roundToInt(), true)
                aggro(t)
            }
            ClassBranch.VENOM -> {
                val rad = if (r3) 240f else 200f
                val near = monsters.filter { it.alive && dist(it.x, it.y, px, py) < rad }
                effects += Effect(EffectType.SHADOW, px, py - 20f, col, rad, 0.9f)
                effects += Effect(EffectType.RING, px, py - 10f, col, rad, 0.6f)
                near.forEach { m ->
                    poison(m, 6f, (rollDamage(power, m.def.defense) * 0.35f * mul).roundToInt())
                    m.slowT = max(m.slowT, 6f)
                    aggro(m)
                }
                if (near.isEmpty()) floats += FloatText("Awan racun menyebar", px, py - 110f, col, false)
            }
            ClassBranch.ARCHMAGE -> {
                val t = needTarget(420f) ?: return false
                val cx = t.x; val cy = t.y
                val rad = if (r3) 270f else 230f
                effects += Effect(EffectType.RING, cx, cy, Color(0xFFFF5252), rad, 0.6f)
                later(0.5f) {
                    effects += Effect(EffectType.FIRE, cx, cy - 40f, col, rad, 0.9f)
                    effects += Effect(EffectType.BURST, cx, cy - 30f, Color(0xFFFFE082), rad * 0.6f, 0.5f)
                    monsters.filter { it.alive && dist(it.x, it.y, cx, cy) < rad }.forEach { m ->
                        val dmg = (rollDamage(power, (m.def.defense * 0.5f).roundToInt()) * 3.5f * mul).roundToInt()
                        damageMonster(m, dmg, false)
                        poison(m, 3f, dmg / 10)
                        aggro(m)
                    }
                }
            }
            ClassBranch.SUMMONER -> summonAllies()
            ClassBranch.SNIPER -> {
                val t = needTarget(profile.range + 200f) ?: return false
                val ang = atan2(t.y - py, t.x - px)
                faceToward(t.x, t.y); facingLeft = t.x < px
                val len = 800f
                for (k in 1..6) effects += Effect(EffectType.DASH, px + kotlin.math.cos(ang) * len * k / 7f, py - 40f + kotlin.math.sin(ang) * len * k / 7f, col, 60f, 0.35f, ang)
                monsters.filter { m ->
                    if (!m.alive) return@filter false
                    val vx = m.x - px; val vy = m.y - py
                    val along = vx * kotlin.math.cos(ang) + vy * kotlin.math.sin(ang)
                    val side = kotlin.math.abs(-vx * kotlin.math.sin(ang) + vy * kotlin.math.cos(ang))
                    along in 0f..len && side < 60f
                }.forEach { m ->
                    effects += Effect(EffectType.SPARK, m.x, m.y - 40f, col, 40f, 0.3f, ang)
                    damageMonster(m, (rollDamage(power, 0) * 4f * mul).roundToInt(), true)
                    aggro(m)
                }
            }
            ClassBranch.TEMPEST -> {
                val t = acquireTarget(profile.range + 160f)
                val cx = t?.x ?: (px + sin(yaw) * 260f)
                val cy = t?.y ?: (py + cos(yaw) * 160f)
                val rad = if (r3) 260f else 220f
                effects += Effect(EffectType.RING, cx, cy, col, rad, 2.2f)
                for (w in 0 until 5) later(w * 0.4f) {
                    for (k in 0 until 8) {
                        val a = rnd.nextFloat() * 6.283f; val rr = rnd.nextFloat() * rad
                        effects += Effect(EffectType.DASH, cx + kotlin.math.cos(a) * rr, cy + kotlin.math.sin(a) * rr * 0.5f - 40f, col, 26f, 0.25f, 1.57f)
                    }
                    monsters.filter { it.alive && dist(it.x, it.y, cx, cy) < rad }.forEach { m ->
                        damageMonster(m, (rollDamage(power, m.def.defense) * 0.8f * mul).roundToInt().coerceAtLeast(1), false)
                        aggro(m)
                    }
                }
            }
            ClassBranch.SAINT -> {
                sanctuary = Offset(px, py)
                sanctuaryT = if (r3) 8f else 6f
                effects += Effect(EffectType.HOLY, px, py - 40f, col, 230f, 1f)
            }
            ClassBranch.MONK -> {
                val t = needTarget(profile.range + 140f) ?: return false
                faceToward(t.x, t.y); facingLeft = t.x < px
                val hits = 6
                for (i in 0 until hits) later(i * 0.12f) {
                    if (!t.alive) return@later
                    attackAnim = 1f
                    effects += Effect(EffectType.BURST, t.x + rnd.nextFloat() * 30f - 15f, t.y - 40f, col, 36f, 0.25f)
                    damageMonster(t, (rollDamage(power, t.def.defense) * 0.8f * mul).roundToInt().coerceAtLeast(1), false)
                    healPlayer((maxHp * 0.01f).roundToInt().coerceAtLeast(1))
                    if (i == hits - 1) { stun(t, if (r3) 2f else 1.5f); effects += Effect(EffectType.HOLY, t.x, t.y - 40f, col, 90f, 0.6f) }
                }
                aggro(t)
            }
        }
        floats += FloatText(b.skillName, px, py - 140f, col, true)
        return true
    }

    /** Geser pemain langsung (Vanish Strike), tetap menghormati rintangan. */
    private fun moveTo(x: Float, y: Float) {
        val nx = x.coerceIn(30f, worldW - 30f)
        val ny = y.coerceIn(60f, worldH - 20f)
        if (!blocked(nx, ny) && !inPond(nx, ny, 20f)) { px = nx; py = ny }
    }

    /** Status, sekutu, aksi tertunda & pasif cabang (dipanggil tiap frame). */
    private fun updateClassSystems(dt: Float) {
        invulnT = max(0f, invulnT - dt)
        bloodRageT = max(0f, bloodRageT - dt)
        if (scheduled.isNotEmpty()) {
            val due = ArrayList<Scheduled>()
            scheduled.forEach { it.t -= dt; if (it.t <= 0f) due += it }
            scheduled.removeAll(due)
            due.forEach { it.run() }
        }
        updateAllies(dt)
        // Sanctuary: pulih 5% HP/dtk untuk pemain & sekutu, musuh di dalam melambat
        sanctuary?.let { c ->
            sanctuaryT -= dt
            allyRegen += dt
            if (allyRegen >= 1f) {
                allyRegen = 0f
                if (dist(px, py, c.x, c.y) < 240f) healPlayer((maxHp * 0.05f).roundToInt().coerceAtLeast(1))
                allies.filter { dist(it.x, it.y, c.x, c.y) < 240f }.forEach { it.hp = min(it.maxHp, it.hp + (it.maxHp * 0.05f).roundToInt()) }
                monsters.filter { it.alive && dist(it.x, it.y, c.x, c.y) < 240f }.forEach { it.slowT = max(it.slowT, 1.2f) }
            }
            if (sanctuaryT <= 0f) sanctuary = null
        }
    }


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
        // Black Knight: Dark Requiem berubah sesuai gabungan kelas (skill kombo)
        val dk = def == ScrollSkill.BLACK_ROSE && character.isSecretClass
        val hyb = if (dk) character.hybrid.toSet() else emptySet()
        val radius = when {
            !dk -> def.radius
            CharClass.ARCHER in hyb -> 400f
            CharClass.MAGE in hyb -> def.radius * 1.5f
            else -> def.radius
        }
        // Skill job pendukung (buff/heal tanpa damage)
        if (def.isJob && def.multiplier <= 0f) {
            floats += FloatText(def.label, px, py - 130f, Color(def.element.color), false)
            effects += Effect(EffectType.SHADOW, px, py - 30f, Color(def.element.color), 120f, 0.6f)
            jobEffect(def, emptyList(), 0)
            return true
        }
        if (def.selfCentered) {
            center = Offset(px, py)
            targets = monsters.filter { it.alive && dist(it.x, it.y, px, py) < radius }
            if (targets.isEmpty() && def != ScrollSkill.BLACK_ROSE) {
                floats += FloatText("Tidak ada musuh dekat", px, py - 110f, Color.White, false)
                return false
            }
        } else if (aimPoint != null && def.radius > 0f) {
            // Skill area dibidik: meledak di titik bidik walau belum ada musuh di sana
            val a = aimPoint!!
            faceToward(a.x, a.y); facingLeft = a.x < px
            center = a
            targets = monsters.filter { it.alive && dist(it.x, it.y, a.x, a.y) < def.radius }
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
        elementFx(def.element, center.x, center.y - 30f, if (radius > 0f) radius else 80f, atan2(center.y - py, center.x - px))
        val power = character.attack + character.totalOf(StatType.INT) * 2
        val allCrit = dk && CharClass.ASSASSIN in hyb
        if ((def.effect == JobEffect.DASH || def.effect == JobEffect.DASH_STUN)) {
            // menerjang ke depan target
            val d = dist(center.x, center.y, px, py).coerceAtLeast(1f)
            val stop = (d - 70f).coerceAtLeast(0f)
            px += (center.x - px) / d * stop; py += (center.y - py) / d * stop
            effects += Effect(EffectType.SLASH, px, py - 40f, Color(def.element.color), 90f, 0.3f, atan2(center.y - py, center.x - px))
        }
        var dealt = 0
        targets.forEach { m ->
            val dmg = (rollDamage(power, m.def.defense) * def.multiplier * skillMul() * (if (allCrit) 2f else 1f)).roundToInt()
            dealt += dmg
            damageMonster(m, dmg, allCrit)
            if (dk && CharClass.MAGE in hyb) poison(m, 3f, dmg / 8)
            if (def.element == Element.ICE) m.attackCd = max(m.attackCd, 2f)
            if (def.element == Element.EARTH) m.attackCd = max(m.attackCd, 1f)
            aggro(m)
        }
        if (def == ScrollSkill.HOLY_LANCE) healPlayer((maxHp * 0.10f).roundToInt(), big = true)
        if (def.isJob || def.effect != JobEffect.NONE) jobEffect(def, targets, dealt)
        if (dk) {
            floats += FloatText("KOMBO: " + character.hybrid.joinToString(" + ") { it.label }, px, py - 170f, Color(0xFFB388FF), true)
            if (CharClass.SWORDSMAN in hyb) later(0.4f) {
                effects += Effect(EffectType.SHADOW, px, py - 30f, Color(0xFFB388FF), radius, 0.6f)
                monsters.filter { it.alive && dist(it.x, it.y, px, py) < radius }.forEach { m ->
                    damageMonster(m, (rollDamage(power, m.def.defense) * def.multiplier * 0.6f).roundToInt().coerceAtLeast(1), false)
                }
            }
            if (CharClass.KNIGHT in hyb) addBuff(TimedBuff("Zirah Kegelapan", Color(0xFF7E57C2), 6f, def = 0.3f))
            if (CharClass.CLERIC in hyb) healPlayer((maxHp * 0.2f).roundToInt(), big = true)
        }
        return true
    }

    /** Efek tambahan skill job (setelah damage). */
    private fun jobEffect(def: ScrollSkill, targets: List<FieldMonster>, dealt: Int) {
        val v = def.effectValue
        val col = Color(def.element.color)
        when (def.effect) {
            JobEffect.NONE, JobEffect.DASH, JobEffect.SUMMON -> Unit
            JobEffect.STUN, JobEffect.DASH_STUN -> targets.forEach { stun(it, v) }
            JobEffect.POISON -> targets.forEach { poison(it, 5f, (rollDamage(character.attack, it.def.defense) * def.multiplier / 6f).roundToInt().coerceAtLeast(1)) }
            JobEffect.SLOW -> targets.forEach { it.slowT = max(it.slowT, v) }
            JobEffect.LIFESTEAL -> if (dealt > 0) healPlayer((dealt * v).roundToInt().coerceAtLeast(1), big = false)
            JobEffect.HEAL -> healPlayer((maxHp * v).roundToInt(), big = true)
            JobEffect.ATK_UP -> addBuff(TimedBuff(def.label, col, 12f, atk = v))
            JobEffect.DEF_UP -> addBuff(TimedBuff(def.label, col, 12f, def = v))
            JobEffect.BLESS -> addBuff(TimedBuff(def.label, col, 12f, atk = v, def = v))
            JobEffect.GUARD -> {
                addBuff(TimedBuff(def.label, col, 12f, def = v))
                healPlayer((maxHp * (if (def.cls == CharClass.CLERIC) 0.6f else 0.2f)).roundToInt(), big = true)
            }
            JobEffect.TAUNT_DEF -> {
                targets.forEach { aggro(it) }
                addBuff(TimedBuff(def.label, col, 10f, def = v))
            }
        }
    }

    // ---------------- Input ----------------

    fun pressAttack() {
        if (dead || arenaLocked) return
        sitting = false
        if (flying) { floats += FloatText("Mendarat dulu untuk bertarung", px, py - 120f, Color(0xFFFFD54F), false); return }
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
        sitting = false
        if (flying && skill != FieldSkill.FIRST_AID) { floats += FloatText("Mendarat dulu untuk bertarung", px, py - 120f, Color(0xFFFFD54F), false); return }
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
        val cost = costOf(skill)
        if (mp < cost) {
            floats += FloatText("MP kurang", px, py - 110f, Color(0xFF64B5F6), false)
            return
        }
        if (skill != FieldSkill.FIRST_AID) startChainIfCombo()
        when (skill) {
            FieldSkill.CLASS_SKILL -> {
                val target = acquireTarget(attackRange() + 120f)
                if (target == null && character.charClass != CharClass.CLERIC) return
                castClassSkill(target)
            }
            FieldSkill.SCROLL_1, FieldSkill.SCROLL_2, FieldSkill.SCROLL_3, FieldSkill.SCROLL_4 -> {
                if (scroll == null || !castScroll(scroll)) return
                // Buff elemen dari gulungan
                when (scroll.element) {
                    Element.WIND -> addBuff(TimedBuff("Angin Kencang", Color(0xFF80CBC4), 8f, speed = 0.25f))
                    Element.EARTH -> addBuff(TimedBuff("Kulit Batu", Color(0xFFA1887F), 10f, def = 0.25f))
                    Element.HOLY -> addBuff(TimedBuff("Perisai Cahaya", Color(0xFFFFF59D), 8f, def = 0.2f))
                    Element.FIRE -> addBuff(TimedBuff("Semangat Api", Color(0xFFFF7043), 8f, atk = 0.15f))
                    Element.LIGHTNING -> addBuff(TimedBuff("Refleks Petir", Color(0xFFFFEB3B), 6f, speed = 0.15f, atk = 0.1f))
                    Element.SHADOW -> addBuff(TimedBuff("Aura Black Knight", Color(0xFFB388FF), 12f, atk = 0.3f))
                    Element.ICE -> addBuff(TimedBuff("Zirah Es", Color(0xFF81D4FA), 8f, def = 0.15f))
                }
            }
            FieldSkill.WHIRL -> if (branch != null) {
                if (!castBranchSkill(branch!!)) return
            } else {
                addBuff(TimedBuff("Amarah", Color(0xFFFFB74D), 6f, atk = 0.15f))
                effects += Effect(EffectType.RING, px, py - 20f, Color(0xFFFFD54F), 150f, 0.45f)
                effects += Effect(EffectType.WIND, px, py - 20f, Color(0xFF80CBC4), 150f, 0.5f)
                monsters.filter { it.alive && dist(it.x, it.y, px, py) < 150f }.forEach {
                    damageMonster(it, (rollDamage(character.attack, it.def.defense) * 1.5f).roundToInt(), false)
                    aggro(it)
                }
            }
            FieldSkill.FIRST_AID -> {
                effects += Effect(EffectType.HEAL, px, py - 40f, Color(0xFF69F0AE), 70f, 0.8f)
                healPlayer((maxHp * 0.25f).roundToInt(), big = true)
                healAllies(0.15f)
            }
        }
        mp -= cost
        skillCd[i] = cooldownOf(skill)
        attackAnim = 1f
        combo++
        combatTimer = 3f
        comboWindow = 0f
        if (skill != FieldSkill.FIRST_AID) shake = max(shake, if (skill == FieldSkill.CLASS_SKILL || skill == FieldSkill.WHIRL) 0.7f else 0.5f)
    }

    /** Dipanggil sebelum skill: bila kombo sedang jalan (≥2 pukulan), skill jadi CHAIN +30%. */
    private fun startChainIfCombo() {
        if (comboWindow > 0f && comboStep >= 1) {
            chainTimer = 0.9f
            floats += FloatText("CHAIN +30%", px, py - 150f, Color(0xFF80DEEA), true)
            effects += Effect(EffectType.RING, px, py - 20f, Color(0xFF80DEEA), 90f, 0.3f)
        }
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
        shots.forEach { it.t += dt }
        shots.removeAll { it.t >= it.dur }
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
        blessCheck -= dt
        if (blessCheck <= 0f) { blessCheck = 1f; syncBlessings() }
        attackCd = max(0f, attackCd - dt)
        comboWindow = max(0f, comboWindow - dt)
        spinAnim = max(0f, spinAnim - dt * 3.2f)
        shake = max(0f, shake - dt * 3f)
        updateFlight(dt)
        updateFindSpots()
        // Keluar dari labirin: pintu menutup lagi (pilih kesulitan ulang saat masuk)
        if (dungeonOpen && region.landmark == Landmark.LABYRINTH && px > Dungeon.bounds.right + 320f) {
            dungeonOpen = false
            floats += FloatText("Portal labirin tertutup", px, py - 130f, Color(0xFFFFD54F), false)
        }
        chainTimer = max(0f, chainTimer - dt)
        dashCd = max(0f, dashCd - dt)
        exitCd = max(0f, exitCd - dt)
        updateClassSystems(dt)
        syncCompanions()
        moba?.tick(this, dt)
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
                if (moba == null && monsters.none { it.alive }) {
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
            val mpMul = if (character.hasBranch(ClassBranch.ARCHMAGE)) 1.5f else 1f
            if (sitting) {
                // Duduk: pulih 8% HP & MP tiap 2 detik
                val dh = max(1, (maxHp * 0.08f).roundToInt()); val dm = max(1, (maxMp * 0.08f * mpMul).roundToInt())
                if (hp < maxHp) floats += FloatText("+$dh", px - 20f, py - 110f, Color(0xFF69F0AE), false)
                if (mp < maxMp) floats += FloatText("+$dm", px + 24f, py - 100f, Color(0xFF64B5F6), false)
                hp = min(maxHp, hp + dh)
                mp = min(maxMp, mp + dm)
                effects += Effect(EffectType.HEAL, px, py - 30f, Color(0xFF69F0AE), 60f, 0.8f)
            } else if (!inCombat) {
                // Berdiri: pulih pelan
                hp = min(maxHp, hp + max(1, maxHp / 90))
                mp = min(maxMp, mp + max(1, (maxMp / 70 * mpMul).roundToInt()))
            } else {
                mp = min(maxMp, mp + max(1, (1 * mpMul).roundToInt()))
            }
            // Saint: regenerasi 1%/dtk (2 dtk per tick) untuk diri & sekutu
            if (character.hasBranch(ClassBranch.SAINT) && !dead) {
                hp = min(maxHp, hp + max(1, maxHp / 50))
                allies.forEach { it.hp = min(it.maxHp, it.hp + max(1, it.maxHp / 50)) }
            }
        }

        // Gerak manual (membatalkan duduk)
        val joyLen = hypot(joyX, joyY)
        if (sitting && (joyLen > 0.15f || dashTime > 0f || hurtAnim > 0.9f || mounted)) sitting = false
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
            .filter { it.alive && it.mobaKind != 4 && moba?.canHit(this, it) != false && (arena != null || !it.def.isBoss) && dist(it.x, it.y, px, py) < (if (moba != null) 900f else if (arena != null) 9999f else 700f) }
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

    /** Monster yang dipanggil saat loop update berjalan; masuk ke [monsters] setelah loop (hindari ConcurrentModificationException). */
    private val spawnQueue = ArrayList<FieldMonster>()

    private fun updateMonsters(dt: Float) {
        updateMonstersLoop(dt)
        if (spawnQueue.isNotEmpty()) { monsters += spawnQueue; spawnQueue.clear() }
    }

    private fun updateMonstersLoop(dt: Float) {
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
            // Status: racun, lambat, pingsan, taunt sekutu
            if (m.poisonT > 0f) {
                m.poisonT -= dt
                m.poisonTick += dt
                if (m.poisonTick >= 0.5f) {
                    m.poisonTick = 0f
                    damageMonster(m, (m.poisonDps / 2 / buffAtk).roundToInt().coerceAtLeast(1), false, Color(0xFF9CCC65))
                    if (!m.alive) return@forEach
                }
                if (m.poisonT <= 0f) m.poisonDps = 0
            }
            m.slowT = max(0f, m.slowT - dt)
            if (m.tauntT > 0f) m.tauntT -= dt else m.tauntAllyId = null
            if (m.stunT > 0f) {
                m.stunT -= dt
                return@forEach
            }
            moba?.let { mb -> mb.updateRed(this, m, dt); return@forEach }
            if (m.isFinal) updateFinalBoss(m)
            val dPlayer = dist(m.x, m.y, px, py)
            val hard = region.floor >= 2
            val aggroRange = if (arena != null) 99999f else if (flying || inSafeZone) -1f else if (m.def.isBoss) (if (hard) 380f else 320f) else if (hard) 280f else 200f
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
                    if (dead || leash > maxLeash || (flying && arena == null) || inSafeZone) {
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
                        val spd = (if (m.npc != null) 150f else if (m.def.isBoss) 95f else 115f) * (if (m.enraged) 1.3f else 1f) * (if (m.slowT > 0f) 0.55f else 1f) * (if (hard) 1.15f else 1f)
                        // Diprovokasi Golem: kejar & serang sekutu itu
                        val ally = m.tauntAllyId?.let { id -> allies.firstOrNull { it.id == id && it.alive } }
                        if (ally != null) {
                            val da = dist(m.x, m.y, ally.x, ally.y)
                            if (da > m.reach) stepToward(m, ally.x, ally.y, spd * dt)
                            else if (m.attackCd <= 0f) {
                                m.attackCd = if (m.def.isBoss) 1.6f else 1.4f
                                m.facingLeft = ally.x < m.x
                                monsterHitAlly(m, ally)
                            }
                            return@forEach
                        }
                        // Anggota party / summon yang lebih dekat ikut jadi sasaran
                        val near = allies.filter { a -> a.alive }.minByOrNull { a -> dist(m.x, m.y, a.x, a.y) }
                        if (near != null && m.rank < 2) {
                            val da = dist(m.x, m.y, near.x, near.y)
                            if (da < 320f && da < dPlayer - 50f) {
                                if (da > m.reach) stepToward(m, near.x, near.y, spd * dt)
                                else if (m.attackCd <= 0f) {
                                    m.attackCd = if (m.def.isBoss) 1.6f else 1.4f
                                    m.facingLeft = near.x < m.x
                                    monsterHitAlly(m, near)
                                }
                                return@forEach
                            }
                        }
                        if (dPlayer > m.reach) {
                            stepToward(m, px, py, spd * dt)
                        } else if (m.attackCd <= 0f) {
                            m.attackCd = (if (m.npc != null) 1.15f else if (m.def.isBoss) 1.6f else 1.4f) * (if (m.enraged) 0.65f else 1f) * (if (hard) 0.85f else 1f)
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
    /** Skill area khas tiap monster Floor 2: (nama, waktu cast, radius, berpusat di monster). */
    private class MobSkill(val name: String, val cast: Float, val radius: Float, val self: Boolean, val mul: Float, val el: Element)
    private fun mobSkill(m: FieldMonster): MobSkill? = when (m.def.id) {
        "bull" -> MobSkill("Seruduk Gemuruh", 0.9f, 170f, false, 1.7f, Element.EARTH)
        "toad" -> MobSkill("Ludah Asam", 1.0f, 150f, false, 1.6f, Element.SHADOW)
        "lizard" -> MobSkill("Hantaman Ekor", 0.8f, 210f, true, 1.6f, Element.EARTH)
        "scorpion" -> MobSkill("Sengat Racun", 0.85f, 130f, false, 2.0f, Element.FIRE)
        "taurus" -> MobSkill("Gempa Kapak", 1.1f, 230f, false, 1.8f, Element.EARTH)
        "taurus_king" -> MobSkill("Kapak Kembar Asterion", 1.1f, 320f, false, 2.6f, Element.LIGHTNING)
        "nepenthes" -> MobSkill("Semburan Getah", 0.85f, 170f, false, 1.9f, Element.SHADOW)
        "wisp" -> MobSkill("Ledakan Roh", 0.9f, 210f, true, 1.9f, Element.HOLY)
        "spider" -> MobSkill("Jaring Racun", 0.75f, 180f, false, 2.0f, Element.SHADOW)
        "gargoyle" -> MobSkill("Hantaman Batu", 0.95f, 240f, false, 2.1f, Element.EARTH)
        "dark_elf" -> MobSkill("Tebasan Bulan Hitam", 0.7f, 200f, false, 2.2f, Element.SHADOW)
        "golem" -> MobSkill("Getaran Kristal", 1.1f, 270f, true, 2.2f, Element.ICE)
        "nerius" -> MobSkill("Akar Penjerat", 1.0f, 340f, false, 2.9f, Element.EARTH)
        else -> null
    }

    private fun startCast(m: FieldMonster) {
        val sk = mobSkill(m)
        m.castTotal = when { m.rank == 2 -> if (m.enraged) 1.0f else 1.3f; m.npc != null -> 0.9f; sk != null -> sk.cast; else -> 1.1f }
        m.castT = m.castTotal
        m.castR = when { m.rank == 2 -> sk?.radius?.coerceAtLeast(280f) ?: 280f; m.npc != null -> 160f; sk != null -> sk.radius * (if (m.elite) 1.2f else 1f); else -> 180f }
        val self = sk?.self == true && m.rank != 2
        m.castX = if (self) m.x else px
        m.castY = if (self) m.y else py
        m.skillTimer = (when { m.rank == 2 -> 7f; m.npc != null -> 6.5f; m.elite -> 7.5f; m.skilled -> 10f + rnd.nextFloat() * 4f; else -> 9f }) * (if (m.enraged) 0.6f else 1f)
        m.facingLeft = px < m.x
        m.swing = 1f
        if (m.isFinal) finalPattern(m)
        floats += FloatText("AWAS! " + when { m.isFinal -> finalSkillName(m); m.npc != null -> m.npc.charClass.skillName; sk != null -> sk.name; m.rank == 2 -> "Hantaman Bumi"; else -> "Serangan Area" },
            m.x, m.y - monsterLabelY(m), Color(0xFFFF8A80), false)
    }

    // ---------------- Boss lantai raksasa (Asterion) ----------------

    private fun finalSkillName(m: FieldMonster) = if (m.def.id == "nerius") when (m.phase) {
        1 -> "Akar Penjerat"; 2 -> "Lingkar Duri"; 3 -> "Hujan Spora Busuk"; else -> "Murka Hutan Purba"
    } else when (m.phase) { 1 -> "Kapak Kembar Asterion"; 2 -> "Badai Kapak"; else -> "Gempa Labirin" }

    /** Pola serangan sesuai fase: 1 satu lingkaran besar, 2 + cincin 4 lingkaran, 3 hujan 5 lingkaran + gelombang kejut. */
    private fun finalPattern(m: FieldMonster) {
        m.extraCasts.clear()
        if (m.def.id == "nerius") { neriusPattern(m); return }
        when (m.phase) {
            1 -> Unit
            2 -> {
                m.extraR = 170f
                for (i in 0 until 4) { val a = i * 1.5708f + time; m.extraCasts += Offset(m.x + cos(a) * 380f, m.y + sin(a) * 200f) }
            }
            else -> {
                m.extraR = 190f
                for (i in 0 until 5) m.extraCasts += Offset(px + (rnd.nextFloat() - 0.5f) * 760f, py + (rnd.nextFloat() - 0.5f) * 420f)
                m.castX = m.x; m.castY = m.y; m.castR = 470f
            }
        }
        m.skillTimer *= when (m.phase) { 1 -> 1f; 2 -> 0.8f; else -> 0.6f }
    }

    /**
     * Pola Nerius (4 fase): 1 akar di bawah pemain + 2 akar samping, 2 cincin 6 duri,
     * 3 hujan 6 spora + ledakan diri, 4 garis akar menuju pemain + cincin 8 duri + ledakan diri besar.
     */
    private fun neriusPattern(m: FieldMonster) {
        when (m.phase) {
            1 -> {
                m.extraR = 160f
                val a0 = atan2(py - m.y, px - m.x)
                listOf(-0.9f, 0.9f).forEach { d -> m.extraCasts += Offset(px + cos(a0 + 1.5708f) * 300f * d, py + sin(a0 + 1.5708f) * 170f * d) }
            }
            2 -> {
                m.extraR = 180f
                for (i in 0 until 6) { val a = i * 1.0472f + time * 0.7f; m.extraCasts += Offset(m.x + cos(a) * 460f, m.y + sin(a) * 250f) }
            }
            3 -> {
                m.extraR = 190f
                for (i in 0 until 6) m.extraCasts += Offset(px + (rnd.nextFloat() - 0.5f) * 900f, py + (rnd.nextFloat() - 0.5f) * 500f)
                m.castX = m.x; m.castY = m.y; m.castR = 500f
            }
            else -> {
                m.extraR = 170f
                val dx = px - m.x; val dy = py - m.y
                val len = hypot(dx, dy).coerceAtLeast(1f)
                for (i in 1..5) m.extraCasts += Offset(m.x + dx / len * (i * 260f), m.y + dy / len * (i * 260f) * 0.7f)
                for (i in 0 until 8) { val a = i * 0.7854f; m.extraCasts += Offset(m.x + cos(a) * 640f, m.y + sin(a) * 340f) }
                m.castX = m.x; m.castY = m.y; m.castR = 560f
            }
        }
        m.skillTimer *= when (m.phase) { 1 -> 0.95f; 2 -> 0.8f; 3 -> 0.65f; else -> 0.5f }
    }

    /** Pergantian fase boss lantai: amukan, panggil pengawal, guncangan layar. */
    private fun updateFinalBoss(m: FieldMonster) {
        if (m.def.id == "nerius") { updateNerius(m); return }
        val f = m.hp / m.def.maxHp.toFloat()
        val want = if (f > 0.66f) 1 else if (f > 0.33f) 2 else 3
        if (want <= m.phase) return
        m.phase = want
        m.enraged = true
        shake = 1.2f
        m.skillTimer = 1.5f
        effects += Effect(EffectType.RING, m.x, m.y - 20f, Color(0xFFFF1744), 700f, 1f)
        effects += Effect(EffectType.BURST, m.x, m.y - 200f, Color(0xFFFFEA00), 300f, 0.9f)
        floats += FloatText(if (want == 2) "FASE 2 · AMUKAN RAJA" else "FASE 3 · GEMPA LABIRIN", m.x, m.y - 520f, Color(0xFFFF1744), true)
        val guard = Bestiary.find("taurus") ?: return
        val n = if (want == 2) 2 else 3
        for (i in 0 until n) {
            val a = i * 6.283f / n + 0.4f
            val gx = m.x + cos(a) * 420f; val gy = m.y + sin(a) * 240f
            val def = scaledTo(guard, m.def.level - 4).let { g -> g.copy(name = "Pengawal Asterion", maxHp = (g.maxHp * 2f).toInt(), attack = (g.attack * 1.2f).toInt()) }
            spawnQueue += FieldMonster(nextId++, def, gx, gy, sizeMul = 1.25f, elite = true).also { g -> g.summoned = true; g.mode = MonsterMode.CHASE; g.skillTimer = 3f + i }
            effects += Effect(EffectType.EARTH, gx, gy - 20f, Color(0xFFFF7043), 160f, 0.8f)
        }
    }

    /** Fase Nerius: 75% / 50% / 25%. Fase 2 panggil peri gelap, fase 3-4 golem; fase 4 memulihkan 4% HP sekali. */
    private fun updateNerius(m: FieldMonster) {
        val f = m.hp / m.def.maxHp.toFloat()
        val want = if (f > 0.75f) 1 else if (f > 0.5f) 2 else if (f > 0.25f) 3 else 4
        if (want <= m.phase) return
        m.phase = want
        m.enraged = true
        shake = 1.4f
        m.skillTimer = 1.3f
        effects += Effect(EffectType.RING, m.x, m.y - 20f, Color(0xFF76FF03), 800f, 1.1f)
        effects += Effect(EffectType.EARTH, m.x, m.y - 40f, Color(0xFF8D6E63), 520f, 1f)
        effects += Effect(EffectType.BURST, m.x, m.y - 260f, Color(0xFFD500F9), 340f, 0.9f)
        floats += FloatText(when (want) { 2 -> "FASE 2 · LINGKAR DURI"; 3 -> "FASE 3 · SPORA BUSUK"; else -> "FASE 4 · MURKA HUTAN PURBA" }, m.x, m.y - 620f, Color(0xFF76FF03), true)
        if (want == 4) {
            val heal = (m.def.maxHp * 0.04f).toInt()
            m.hp = min(m.def.maxHp, m.hp + heal)
            floats += FloatText("+$heal", m.x, m.y - 540f, Color(0xFF76FF03), true)
        }
        val guard = Bestiary.find(if (want == 2) "dark_elf" else "golem") ?: return
        val n = when (want) { 2 -> 2; 3 -> 2; else -> 3 }
        for (i in 0 until n) {
            val a = i * 6.283f / n + 0.6f
            val gx = m.x + cos(a) * 480f; val gy = m.y + sin(a) * 270f
            val def = scaledTo(guard, m.def.level - 6).let { g -> g.copy(name = if (want == 2) "Pengawal Nerius" else "Golem Akar", maxHp = (g.maxHp * 2.2f).toInt(), attack = (g.attack * 1.2f).toInt()) }
            spawnQueue += FieldMonster(nextId++, def, gx, gy, sizeMul = 1.3f, elite = true).also { g -> g.summoned = true; g.mode = MonsterMode.CHASE; g.skillTimer = 2.5f + i }
            effects += Effect(EffectType.EARTH, gx, gy - 20f, Color(0xFF9CCC65), 170f, 0.8f)
        }
    }

    private fun monsterLabelY(m: FieldMonster) = if (m.npc != null) 190f else 150f * m.sizeMul

    /** Akhir cast: kena bila pemain masih di dalam lingkaran. */
    private fun resolveCast(m: FieldMonster) {
        val sk = mobSkill(m)
        val el = m.npc?.charClass?.element ?: sk?.el ?: if (m.rank == 2) Element.EARTH else Element.FIRE
        elementFx(el, m.castX, m.castY - 20f, m.castR, 0f)
        effects += Effect(EffectType.RING, m.castX, m.castY, Color(0xFFFF5252), m.castR, 0.4f)
        m.extraCasts.forEach { c ->
            elementFx(el, c.x, c.y - 20f, m.extraR, 0f)
            effects += Effect(EffectType.RING, c.x, c.y, Color(0xFFFF5252), m.extraR, 0.4f)
        }
        if (m.extraCasts.isNotEmpty()) shake = max(shake, 0.6f)
        val inExtra = m.extraCasts.any { c -> dist(px, py, c.x, c.y) < m.extraR + 10f }
        allies.filter { a -> a.alive && (dist(a.x, a.y, m.castX, m.castY) < m.castR || m.extraCasts.any { c -> dist(a.x, a.y, c.x, c.y) < m.extraR }) }.forEach { a -> monsterHitAlly(m, a, 1.6f) }
        m.extraCasts.clear()
        if (dead) return
        if (invulnT <= 0f && (dist(px, py, m.castX, m.castY) < m.castR + 10f || inExtra)) {
            val mul = when { m.rank == 2 -> maxOf(2.4f, sk?.mul ?: 0f); m.npc != null -> 2.0f; sk != null -> sk.mul * (if (m.elite) 1.15f else 1f); else -> 1.8f }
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

    fun attackRange(): Float = profile.range

    val mounted: Boolean get() = character.mountDef != null

    private fun faceToward(x: Float, y: Float) {
        if (x != px || y != py) yawTarget = atan2(x - px, y - py)
    }

    fun skillUnlocked(skill: FieldSkill): Boolean = character.skillUnlocked(skill.unlock)

    private fun playerSpeed(): Float = (210f + character.totalOf(StatType.AGI) * 2f) * (1f + (character.mountDef?.speedBonus ?: 0f)) * (if (running) 1.5f else 1f) * buffSpeed * (if (flying) 1.6f else 1f)

    private fun acquireTarget(range: Float): FieldMonster? {
        // Skill dibidik: pilih musuh terdekat dari titik bidik
        aimPoint?.let { a ->
            faceToward(a.x, a.y); facingLeft = a.x < px
            monsters.filter { it.alive && dist(it.x, it.y, a.x, a.y) < 240f }.minByOrNull { dist(it.x, it.y, a.x, a.y) }?.let { return it }
        }
        target?.let { if (dist(it.x, it.y, px, py) <= range) return it }
        return monsters.filter { it.alive && dist(it.x, it.y, px, py) <= range }.minByOrNull { dist(it.x, it.y, px, py) }
    }

    private fun tryAttack(t: FieldMonster) {
        if (arenaLocked) return
        val prof = profile
        val d = dist(t.x, t.y, px, py)
        facingLeft = t.x < px
        if (d > prof.range) {
            targetId = t.id
            return
        }
        if (attackCd > 0f) return
        comboStep = if (comboWindow > 0f) (comboStep + 1) % 4 else 0
        comboWindow = prof.cooldown + 0.75f
        val finisher = comboStep == 3
        attackCd = prof.cooldown * (if (finisher) 1.35f else 1f)
        attackAnim = 1f
        if (finisher && !prof.ranged) spinAnim = 1f
        combo++
        hitCount++
        combatTimer = 3f
        val b = branch
        val critChance = 0.05f + character.totalOf(StatType.DEX) * 0.01f + prof.crit
        val critMul = if (b == ClassBranch.PHANTOM) 2.5f else 2f
        faceToward(t.x, t.y)
        // Pengali: Berserker makin kuat saat HP rendah, Sniper 1.5x ke musuh HP penuh
        var mul = prof.mul * COMBO_MUL[comboStep]
        if (b == ClassBranch.BERSERKER) mul *= 1f + 0.25f * (1f - hp.toFloat() / maxHp.coerceAtLeast(1))
        if (b == ClassBranch.SNIPER && t.hp >= t.def.maxHp) mul *= 1.5f
        val power = basePower()
        val crit = rnd.nextFloat() < critChance
        val dmg = (rollDamage(power, t.def.defense) * mul * (if (crit) critMul else 1f)).roundToInt().coerceAtLeast(1)
        val angle = atan2(t.y - py, t.x - px)
        val slashCol = Color(character.charClass.element.color)
        if (prof.ranged) {
            // Proyektil sungguhan: panah / bola sihir / cahaya suci terbang ke target, kena saat sampai
            val travel = fire(t, slashCol, big = finisher)
            val impact = if (character.charClass == CharClass.MAGE) EffectType.FIRE else if (character.charClass == CharClass.CLERIC) EffectType.HOLY else EffectType.SPARK
            later(travel) {
                effects += Effect(impact, t.x, t.y - 40f, slashCol, if (finisher) 60f else 40f, 0.3f, angle)
                if (t.alive) { damageMonster(t, dmg, crit); onPlayerHit(t, dmg) }
            }
        } else {
            effects += Effect(EffectType.SLASH, t.x, t.y - 30f, Color.White, 46f, 0.22f, angle)
            effects += Effect(EffectType.SPARK, t.x, t.y - 40f, slashCol, 34f, 0.3f, angle)
            damageMonster(t, dmg, crit)
            onPlayerHit(t, dmg)
        }
        aggro(t)
        if (comboStep == 2) {
            // Hantaman atas: guncangan kecil di bawah target
            effects += Effect(EffectType.EARTH, t.x, t.y - 10f, slashCol, 70f, 0.35f)
        }
        if (finisher) comboFinisher(t, power, angle, slashCol, prof.ranged)
        // Blademaster: tiap pukulan ke-4 menebas dua kali
        if (b == ClassBranch.BLADEMASTER && hitCount % 4 == 0 && t.alive) {
            later(0.12f) { if (t.alive) { effects += Effect(EffectType.SLASH, t.x, t.y - 30f, slashCol, 60f, 0.22f, angle + 1f); damageMonster(t, dmg, crit) } }
        }
        // Tempest: 3 panah ke 3 musuh berbeda
        if (b == ClassBranch.TEMPEST) {
            monsters.filter { it !== t && it.alive && dist(it.x, it.y, px, py) < prof.range + 40f }.sortedBy { dist(it.x, it.y, px, py) }.take(2).forEach { m ->
                val tt = fire(m, slashCol)
                val d3 = (rollDamage(power, m.def.defense) * 0.8f).roundToInt().coerceAtLeast(1)
                later(tt) { if (m.alive) damageMonster(m, d3, false) }
                aggro(m)
            }
            return
        }
        // Serangan menyapu: ikut mengenai monster lain di dalam busur depan (jarak dekat) atau tembus (jarak jauh)
        val ranged = prof.ranged
        val reach = if (ranged) prof.range else prof.range + 40f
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
            val d2 = ((rollDamage(power, m.def.defense) * mul * (if (c2) critMul else 1f)) * 0.65f).roundToInt().coerceAtLeast(1)
            damageMonster(m, d2, c2)
            if (b == ClassBranch.VENOM) poison(m, 3f, (d2 * 0.15f).roundToInt())
            effects += Effect(EffectType.SPARK, m.x, m.y - 40f, slashCol, 28f, 0.3f, atan2(m.y - py, m.x - px))
            aggro(m)
        }
        if (extra.size >= 2) floats += FloatText("MULTI x${extra.size + 1}", px, py - 150f, Color(0xFFFFD54F), true)
    }

    /** Lepaskan proyektil sesuai class ke [m]; mengembalikan lama terbangnya (detik). */
    private fun fire(m: FieldMonster, col: Color, big: Boolean = false): Float {
        val kind = when (character.charClass) {
            CharClass.ARCHER -> ShotKind.ARROW
            CharClass.MAGE -> ShotKind.ORB
            CharClass.CLERIC -> ShotKind.HOLY
            else -> ShotKind.DAGGER
        }
        val d = dist(px, py, m.x, m.y)
        val dur = (d / (if (kind == ShotKind.ARROW) 1400f else 900f)).coerceIn(0.08f, 0.4f)
        shots += Shot(px + (if (facingLeft) -18f else 18f), py - 62f, m, kind, col, dur, big)
        return dur
    }

    /** Pukulan ke-4 kombo: tebasan putar / tembakan tiga arah, kena semua musuh sekitar + dorong mundur. */
    private fun comboFinisher(t: FieldMonster, power: Int, angle: Float, col: Color, ranged: Boolean) {
        val name = when (character.charClass) {
            CharClass.SWORDSMAN -> "CYCLONE SLASH"
            CharClass.KNIGHT -> "SHIELD CRUSH"
            CharClass.ASSASSIN -> "SHADOW DANCE"
            CharClass.MAGE -> "ARCANE BURST"
            CharClass.ARCHER -> "TRIPLE SHOT"
            CharClass.CLERIC -> "HOLY SMITE"
        }
        floats += FloatText("COMBO x4 · $name", px, py - 165f, Color(0xFFFFD54F), true)
        shake = 0.8f
        val radius = if (ranged) 160f else 170f
        val cx = if (ranged) t.x else px
        val cy = if (ranged) t.y else py
        effects += Effect(EffectType.RING, cx, cy - 20f, col, radius, 0.45f)
        effects += Effect(EffectType.CLEAVE, cx, cy - 40f, Color.White, radius, 0.35f, angle)
        effects += Effect(if (character.charClass == CharClass.MAGE) EffectType.FIRE else if (character.charClass == CharClass.CLERIC) EffectType.HOLY else EffectType.WIND, cx, cy - 30f, col, radius * 0.8f, 0.5f)
        monsters.filter { it !== t && it.alive && dist(it.x, it.y, cx, cy) < radius }.forEach { m ->
            damageMonster(m, (rollDamage(power, m.def.defense) * 1.2f).roundToInt().coerceAtLeast(1), false)
            aggro(m)
        }
        // Dorong mundur
        monsters.filter { it.alive && !it.def.isBoss && dist(it.x, it.y, cx, cy) < radius + 30f }.forEach { m ->
            val d = dist(m.x, m.y, cx, cy).coerceAtLeast(1f)
            val nx = m.x + (m.x - cx) / d * 55f
            val ny = m.y + (m.y - cy) / d * 55f
            if (!blocked(nx, ny)) { m.x = nx; m.y = ny }
        }
    }

    /** Efek pasif saat pukulan biasa mengenai: racun, serap HP, heal Paladin/Monk. */
    private fun onPlayerHit(t: FieldMonster, dmg: Int) {
        when (branch) {
            ClassBranch.VENOM -> poison(t, 3f, (dmg * 0.2f).roundToInt())
            ClassBranch.BERSERKER -> healPlayer((dmg * (if (bloodRageT > 0f) 0.12f else 0.05f)).roundToInt())
            ClassBranch.MONK -> healPlayer((maxHp * 0.015f).roundToInt().coerceAtLeast(1))
            ClassBranch.PALADIN -> if (hitCount % 5 == 0) {
                healPlayer((maxHp * 0.04f).roundToInt(), big = true)
                effects += Effect(EffectType.HEAL, px, py - 40f, Color(0xFFFFF59D), 60f, 0.5f)
            }
            else -> Unit
        }
        // Black Knight: Soul Drain 6%
        if (character.isSecretClass) healPlayer((dmg * 0.06f).roundToInt())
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
            effects += Effect(EffectType.HEAL, px, py - 40f, color, 90f, 0.9f)
            elementFx(Element.HOLY, px, py - 40f, 110f)
            healPlayer((maxHp * 0.35f * (1f + 0.1f * (character.classRank - 1))).roundToInt(), big = true)
            healAllies(0.3f)
            t?.let { damageMonster(it, max(1, character.totalOf(StatType.INT) * 2), false); aggro(it) }
            return
        }
        t ?: return
        facingLeft = t.x < px
        faceToward(t.x, t.y)
        val base = (rollDamage(character.attack, t.def.defense) * skillMul() * ClassRanks.basicMul(character.classRank)).roundToInt()
        val dmg = when (cls) {
            CharClass.SWORDSMAN -> (base * 2.4f).roundToInt()
            CharClass.KNIGHT -> (base * 1.8f).roundToInt()
            CharClass.ASSASSIN -> (base * 2.6f).roundToInt()
            CharClass.MAGE -> max(1, ((character.totalOf(StatType.INT) * 4 * (0.9f + rnd.nextFloat() * 0.2f) - t.def.defense * 0.25f) * skillMul() * ClassRanks.basicMul(character.classRank)).roundToInt())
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
        val splash = when (cls) { CharClass.MAGE -> 150f; CharClass.KNIGHT -> 130f; CharClass.SWORDSMAN -> 120f; CharClass.ARCHER -> 90f; else -> 80f } *
            (if (character.classRank >= 4) 1.4f else 1f)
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

    internal fun damageMonster(m: FieldMonster, rawDmg: Int, crit: Boolean, tint: Color? = null) {
        if (!m.alive) return
        moba?.let { mb -> if (!mb.canHit(this, m)) { floats += FloatText("TERLINDUNGI", m.x, m.y - 90f, Color(0xFF90CAF9), false); return } }
        val dmg = (rawDmg * buffAtk * (if (chainTimer > 0f) 1.3f else 1f)).roundToInt().coerceAtLeast(1)
        m.hp = max(0, m.hp - dmg)
        m.hitFlash = 1f
        floats += FloatText(if (crit) "$dmg!" else "$dmg", m.x + rnd.nextFloat() * 20f - 10f, m.y - 70f, tint ?: if (crit) Color(0xFFFFAB00) else Color.White, crit)
        if (m.hp <= 0) {
            m.mode = MonsterMode.DEAD
            m.respawn = if (arena != null) 1e9f else when (m.rank) { 2 -> 300f; 1 -> 120f; else -> if (m.def.isBoss) 60f else 10f }
            m.castT = 0f
            if (m.rank > 0 && arena == null) floats += FloatText(if (m.rank == 2) "BOSS UTAMA KALAH!" else "MINI BOSS KALAH!", m.x, m.y - 140f, Color(0xFFFFD54F), true)
            if (m.elite) floats += FloatText("ELITE TUMBANG!", m.x, m.y - 140f, Color(0xFFE040FB), true)
            if (m.npc != null) floats += FloatText("${m.def.name} TUMBANG!", m.x, m.y - 160f, Color(0xFFFFD54F), true)
            if (targetId == m.id) targetId = null
            moba?.onRedDown(this, m)
            if (m.isFinal) monsters.filter { it.summoned && it.alive }.forEach { it.hp = 0; it.mode = MonsterMode.DEAD; it.respawn = 1e9f }
            val luck = character.totalOf(StatType.LUK) * 0.005f
            val drop = m.def.dropItemId?.takeIf { rnd.nextFloat() < m.def.dropChance + luck }
                ?: if (rnd.nextFloat() < GEAR_DROP_CHANCE * (if (m.elite) 3f else 1f) + luck) ItemCatalog.rollGearDrop(m.def.level, luck, rnd)?.id else null
            floats += FloatText("+${m.def.exp} EXP", m.x, m.y - 100f, Color(0xFFB2FF59), false)
            effects += Effect(EffectType.BURST, m.x, m.y - 20f, Color(0xFFFFFFFF), 60f, 0.4f)
            events.onKill(m.def, drop)
        }
    }

    private fun monsterAttack(m: FieldMonster) {
        if (invulnT > 0f) {
            floats += FloatText("MISS", px, py - 90f, Color(0xFFB388FF), false)
            return
        }
        if (character.hasBranch(ClassBranch.GUARDIAN) && rnd.nextFloat() < 0.15f) {
            m.swing = 1f
            floats += FloatText("BLOCK", px, py - 90f, Color(0xFF90CAF9), true)
            effects += Effect(EffectType.RING, px, py - 40f, Color(0xFF90CAF9), 60f, 0.3f)
            return
        }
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

    internal fun hitPlayer(dmg: Int, m: FieldMonster) {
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
            val mb = moba
            if (mb != null) {
                respawnTimer = mb.respawnTime(character.level)
                mb.redKills++
                floats += FloatText("TUMBANG! Bangkit di markas…", px, py - 170f, Color(0xFFFF5252), true)
            } else if (a != null) {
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
        val mb = moba
        px = if (mb != null) MobaMap.blueFountain.x else spawnX
        py = if (mb != null) MobaMap.blueFountain.y else spawnY
        allies.filter { it.isCompanion }.forEachIndexed { i, a -> a.x = px - 120f + i * 120f; a.y = py + 80f; if (a.hp <= 0) { a.hp = a.maxHp / 2; a.reviveT = 0f } }
        petX = px - 40f
        petY = py + 10f
        updateChunks(force = true)
        hp = maxHp
        mp = maxMp
        targetId = null
        monsters.filter { it.mode == MonsterMode.CHASE }.forEach { it.mode = MonsterMode.RETURN }
    }

    internal fun rollDamage(attack: Int, defense: Int): Int {
        val v = 0.85f + rnd.nextFloat() * 0.3f
        return max(1, (attack * v - defense * 0.5f).roundToInt())
    }

    // ---------------- Util ----------------

    /** Rintangan badan: batang pohon, batu, monster, NPC kemah. Hanya menghalangi bila langkah mendekat (tidak terjebak). */
    private fun bodyBlocked(ox: Float, oy: Float, nx: Float, ny: Float): Boolean {
        fun near(cx: Float, cy: Float, r: Float): Boolean {
            if (kotlin.math.abs(nx - cx) > r + 40f || kotlin.math.abs(ny - cy) > r + 40f) return false
            val dNew = hypot(nx - cx, (ny - cy) * 1.7f)
            return dNew < r && dNew < hypot(ox - cx, (oy - cy) * 1.7f)
        }
        for (d in decor) {
            val r = when (d.type) {
                DecorType.TREE -> 26f * d.size; DecorType.PINE -> 20f * d.size; DecorType.ROCK -> 36f * d.size
                DecorType.BUTTE -> 200f * d.size; DecorType.DEAD_TREE -> 18f * d.size; DecorType.CRYSTAL -> 30f * d.size
                DecorType.HAYBALE -> 34f * d.size; DecorType.CACTUS -> 16f * d.size
                DecorType.GIANT_TREE -> 80f * d.size; DecorType.MOONSTONE -> 32f * d.size; DecorType.ICE_SPIKE -> 26f * d.size
                else -> 0f
            }
            if (r > 0f && near(d.x, d.y, r + 12f)) return true
        }
        if (arena == null) for (m in monsters) if (m.alive && near(m.x, m.y, 30f * m.sizeMul + (if (m.def.isBoss) 20f else 0f))) return true
        if (campNpc != null && near(campPos.x, campPos.y, 34f)) return true
        return false
    }

    private fun moveBy(dx: Float, dy: Float) {
        var nx = (px + dx).coerceIn(30f, worldW - 30f)
        var ny = (py + dy).coerceIn(60f, worldH - 20f)
        if (flying) {
            if (dx != 0f) facingLeft = dx < 0f
            if (dx != 0f || dy != 0f) yawTarget = atan2(dx, dy)
            px = nx; py = ny
            return
        }
        if (inPond(nx, ny, 20f)) {
            // Geser sepanjang tepi kolam
            if (!inPond(nx, py, 20f)) ny = py else if (!inPond(px, ny, 20f)) nx = px else return
        }
        if (blocked(nx, ny) || bodyBlocked(px, py, nx, ny)) {
            // Geser sepanjang dinding / mengitari pohon, batu & monster
            fun free(x: Float, y: Float) = !blocked(x, y) && !bodyBlocked(px, py, x, y)
            if (free(nx, py) && nx != px) ny = py else if (free(px, ny) && ny != py) nx = px else {
                val len = kotlin.math.hypot(dx, dy)
                val base = atan2(dy, dx)
                val ok = floatArrayOf(0.7f, -0.7f, 1.3f, -1.3f, 1.9f, -1.9f).firstOrNull { off -> free(px + kotlin.math.cos(base + off) * len, py + kotlin.math.sin(base + off) * len) } ?: return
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
    internal fun stepToward(m: FieldMonster, tx: Float, ty: Float, step: Float, ghost: Boolean = false): Boolean {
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
        /** Detik sampai anggota party yang tumbang bangkit lagi. */
        const val COMPANION_REVIVE = 20f
        /** Skala gambar boss lantai raksasa (Asterion). */
        const val FINAL_SIZE = 3.1f
        const val BLESS_ROYAL = "Berkat Kerajaan"
        const val BLESS_TEMPLE = "Berkat Cahaya"
        /** Ukuran Nerius (boss lantai Floor 3). */
        const val FINAL_SIZE3 = 3.6f
        const val ELITE_CHANCE3 = 0.14f
        const val HARD3_HP = 1.45f
        const val HARD3_ATK = 1.3f
        const val HARD3_DEF = 1.2f
        const val HARD3_REWARD = 1.45f
        /** Peluang monster Elite di Floor 2. */
        const val ELITE_CHANCE = 0.1f
        /** Pengali stat monster Floor 2. */
        const val HARD_HP = 1.2f
        const val HARD_ATK = 1.15f
        const val HARD_DEF = 1.1f
        const val HARD_REWARD = 1.2f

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
