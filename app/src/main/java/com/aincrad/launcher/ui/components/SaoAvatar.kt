package com.aincrad.launcher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import com.aincrad.launcher.domain.model.ArmorKind
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.HelmKind
import com.aincrad.launcher.domain.model.AvatarPalette
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Expression
import com.aincrad.launcher.domain.model.EyeStyle
import com.aincrad.launcher.domain.model.FaceShape
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.Race
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Rasio lebar : tinggi area gambar avatar. */
const val AVATAR_ASPECT = 0.8f

/** Titik telapak kaki (fraksi tinggi). */
const val AVATAR_FOOT = 0.97f

/** Pose animasi avatar. */
@Immutable
data class AvatarPose(
    val walkPhase: Float = 0f,
    val isWalking: Boolean = false,
    val bob: Float = 0f,
    val blink: Boolean = false,
    /** (lama) tidak dipakai. */
    val attack: Float = 0f,
    /** Progres ayunan serangan 0..1 (0 = tidak menyerang). */
    val swing: Float = 0f,
    val combo: Int = 0,
    /** Kuda-kuda tempur 0..1. */
    val stance: Float = 0f,
    /** Putaran badan bila [yaw] tidak diisi (0 = menghadap kamera). */
    val turn: Float = 0f,
    val mounted: Boolean = false,
    val hurt: Float = 0f,
    /** Sudut hadap 3D (radian): 0 = depan, π/2 = kanan, π = belakang. NaN = pakai [turn]. */
    val yaw: Float = Float.NaN,
    /** Kemiringan kamera (radian). */
    val pitch: Float = 0.2f,
    /** 0..1: berlari (badan condong ke depan, langkah lebih lebar). */
    val run: Float = 0f,
    /** Simpangan ujung rambut dari fisika pegas ([HairSpring]): x = ke samping, z = ke belakang (+). */
    val hairX: Float = 0f,
    val hairZ: Float = 0f,
)

/**
 * Fisika rambut sederhana (pegas teredam, integrasi semi-implisit): ujung rambut tertinggal saat
 * kepala berputar, terayun ke belakang saat berjalan/berlari, dan bergoyang pelan saat bernapas.
 */
class HairSpring {
    var x = 0f; private set
    var z = 0f; private set
    private var vx = 0f
    private var vz = 0f
    private var lastYaw = Float.NaN
    private var t = 0f

    fun step(dt0: Float, yaw: Float, moving: Boolean, run: Float) {
        val dt = dt0.coerceIn(0.001f, 0.05f)
        t += dt
        var dYaw = if (lastYaw.isNaN()) 0f else yaw - lastYaw
        while (dYaw > PI) dYaw -= (2 * PI).toFloat()
        while (dYaw < -PI) dYaw += (2 * PI).toFloat()
        lastYaw = yaw
        val turnRate = dYaw / dt
        val targetX = (-turnRate * 1.6f).coerceIn(-7f, 7f) + sin(t * 1.7f) * 0.35f
        val targetZ = (if (moving) 2.2f + run * 3.8f else 0f) + sin(t * 1.3f) * 0.25f
        val k = 70f; val c = 9f
        vx += (k * (targetX - x) - c * vx) * dt
        vz += (k * (targetZ - z) - c * vz) * dt
        x += vx * dt
        z += vz * dt
    }
}

private fun ease(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Fase ayunan: (windup, strike, recover) masing-masing 0..1. */
private fun swingPhases(p: Float): Triple<Float, Float, Float> = when {
    p <= 0f -> Triple(0f, 0f, 0f)
    p < 0.28f -> Triple(ease(p / 0.28f), 0f, 0f)
    p < 0.5f -> Triple(1f, ease((p - 0.28f) / 0.22f), 0f)
    else -> Triple(1f, 1f, ease((p - 0.5f) / 0.5f))
}

private val Outline = Color(0xD9281C1E)
private val OutlineSoft = Color(0x47281C1E)
/** Cahaya tepi hangat (rim light) untuk toon shading. */
private val RimLight = Color(0x8CFFD29A)

// ---------------------------------------------------------------------------
// Komposabel
// ---------------------------------------------------------------------------

/**
 * Avatar chibi 3D (tubuh dari bentuk 3D yang diputar & diberi cahaya).
 * [yaw] memutar karakter; [zoom] > 1 memperbesar ke arah kepala.
 */
@Composable
fun SaoAvatar(
    look: AvatarLook,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF4FC3F7),
    animated: Boolean = true,
    yaw: Float = 0.35f,
    zoom: Float = 1f,
) {
    if (!animated) {
        Canvas(modifier) { drawZoomed(look, accent, AvatarPose(yaw = yaw, pitch = 0.12f), zoom) }
        return
    }
    val t = rememberInfiniteTransition(label = "avatarIdle")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "breath")
    val blinkClock by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "blink")
    Canvas(modifier) {
        drawZoomed(look, accent, AvatarPose(bob = breath * 0.8f, blink = blinkClock > 0.95f, yaw = yaw, pitch = 0.12f), zoom)
    }
}

/** Pose pratinjau di layar Change Look. */
enum class StagePose(val label: String) { IDLE("Santai"), WALK("Jalan"), RUN("Lari"), GUARD("Siaga"), ATTACK("Serang") }

/**
 * Avatar panggung Change Look: animasi idle bernapas + kedip otomatis, dan transisi halus
 * (cross-fade bobot) antar pose Santai → Jalan → Lari → Siaga → Serang. [zoom] 1 = seluruh tubuh, ~2.6 = wajah.
 */
@Composable
fun SaoAvatarStage(look: AvatarLook, modifier: Modifier, accent: Color, yaw: Float, zoom: Float, pose: StagePose) {
    var time by remember { mutableFloatStateOf(0f) }
    val spring = remember { HairSpring() }
    val curYaw by androidx.compose.runtime.rememberUpdatedState(yaw)
    val curPose by androidx.compose.runtime.rememberUpdatedState(pose)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { n ->
                if (last != 0L) {
                    val dt = ((n - last) / 1e9f).coerceAtMost(0.1f)
                    time += dt
                    val p = curPose
                    spring.step(dt, curYaw, p == StagePose.WALK || p == StagePose.RUN, if (p == StagePose.RUN) 1f else 0f)
                }
                last = n
            }
        }
    }
    val walkW by animateFloatAsState(if (pose == StagePose.WALK || pose == StagePose.RUN) 1f else 0f, tween(350), label = "walkW")
    val runW by animateFloatAsState(if (pose == StagePose.RUN) 1f else 0f, tween(350), label = "runW")
    val guardW by animateFloatAsState(if (pose == StagePose.GUARD || pose == StagePose.ATTACK) 1f else 0f, tween(350), label = "guardW")
    Canvas(modifier) {
        val t = time
        val atk = pose == StagePose.ATTACK
        val cycle = t * 1.25f
        drawZoomed(
            look, accent,
            AvatarPose(
                walkPhase = t * (7.5f + runW * 5f),
                isWalking = walkW > 0.4f,
                bob = sin(t * 3.2f) * 0.9f * (1f - walkW),
                blink = (t % 3.7f) > 3.55f,
                swing = if (atk) cycle % 1f else 0f,
                combo = if (atk) cycle.toInt() % 4 else 0,
                stance = guardW,
                yaw = yaw,
                pitch = 0.12f,
                run = runW,
                hairX = spring.x,
                hairZ = spring.z,
            ),
            zoom,
        )
    }
}

private fun DrawScope.drawZoomed(look: AvatarLook, accent: Color, pose: AvatarPose, zoom: Float) {
    Gfx.ui = true
    try {
    if (zoom <= 1.01f) {
        drawAvatar(look, accent, size.width, size.height, pose)
        return
    }
    // Zoom ke kepala: titik fokus di sekitar kepala
    withTransform({ scale(zoom, zoom, pivot = Offset(size.width / 2f, size.height * 0.3f)) }) {
        drawAvatar(look, accent, size.width, size.height, pose)
    }
    } finally { Gfx.ui = false }
}

/** Potret kepala bulat untuk HUD. */
@Composable
fun SaoAvatarPortrait(look: AvatarLook, size: Dp, modifier: Modifier = Modifier, accent: Color = Color(0xFF4FC3F7)) {
    val fullHeight = size * 2.5f
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        SaoAvatar(
            look = look,
            accent = accent,
            animated = false,
            yaw = 0.25f,
            modifier = Modifier
                .requiredSize(width = fullHeight * AVATAR_ASPECT, height = fullHeight)
                .offset(y = fullHeight * 0.2f),
        )
    }
}

// ---------------------------------------------------------------------------
// Mesin 3D sederhana: elipsoid, kapsul, kerucut, tabung
// ---------------------------------------------------------------------------

private class V3(val x: Float, val y: Float, val z: Float)

private sealed class Part(val col: Color) {
    var depth = 0f
    var zBias = 0f
    var strong = false
    /** Helai rambut: tepi digaris tipis supaya tiap helai terlihat terpisah. */
    var strand = false
    /** Warna garis tepi khusus (rambut: warna rambut yang lebih gelap, bukan hitam). */
    var line: Color? = null
}

private class Ell(val c: V3, val r: V3, col: Color, val face: Boolean = false, val shell: Boolean = false, val shine: Boolean = false) : Part(col) {
    var q = Offset.Zero
    var rx = 0f
    var ry = 0f
}

private class Cap(val a: V3, val b: V3, val ra: Float, val rb: Float, col: Color, val metal: Boolean = false, val cone: Boolean = false) : Part(col) {
    var qa = Offset.Zero
    var qb = Offset.Zero
}

private class Tube(val y0: Float, val y1: Float, val r0: Float, val r1: Float, col: Color) : Part(col) {
    var qa = Offset.Zero
    var qb = Offset.Zero
}

/** Poligon datar (selaput sayap naga, bulu sayap griffin, sirip). */
private class Tri(val pts: List<V3>, col: Color, val tip: Color? = null) : Part(col) {
    var q: List<Offset> = emptyList()
}

private class Ring(val c: V3, val r: Float, col: Color) : Part(col) {
    var q = Offset.Zero
}

/**
 * Menggambar avatar di area (0,0)-(w,h). Satuan model: tinggi ±100, kaki di y=0.
 */
fun DrawScope.drawAvatar(look: AvatarLook, accent: Color, w: Float, h: Float, pose: AvatarPose) {
    val yaw = if (pose.yaw.isNaN()) pose.turn else pose.yaw
    val pitch = pose.pitch
    val cy = cos(yaw)
    val sy = sin(yaw)
    val cp = cos(pitch)
    val sp = sin(pitch)
    val s = h / 100f
    val ox = w / 2f
    val oy = h * AVATAR_FOOT
    val walk = if (pose.isWalking) 1f else 0f
    val ph = pose.walkPhase
    val runK = pose.run * walk
    val sw = sin(ph) * walk * (1f + runK * 0.45f)
    // Condong 3D ke depan (sumbu z = arah hadap) saat jalan / lari, berputar di kaki
    val leanA = walk * 0.05f + runK * 0.2f
    val cl = cos(leanA); val sl = sin(leanA)
    val stance = pose.stance * (1f - walk)
    val bob = abs(cos(ph)) * 1.2f * walk + pose.bob * 0.6f - stance * 1.5f
    val female = look.gender == Gender.FEMALE
    val cls = look.charClass
    // Tingkat detail (pengaturan Grafik & Performa)
    val lod = Gfx.avatarLod()

    fun proj(p0: V3): Triple<Float, Float, Float> {
        val py0 = p0.y * cl - p0.z * sl
        val pz0 = p0.z * cl + p0.y * sl
        val vx = p0.x * cy + pz0 * sy
        val vz = -p0.x * sy + pz0 * cy
        val y2 = py0 * cp - vz * sp
        val z2 = py0 * sp + vz * cp
        return Triple(ox + vx * s, oy - y2 * s, z2)
    }

    val hair = Color(AvatarPalette.hair[look.hairColor])
    val baseCloth = Color(AvatarPalette.outfit[look.outfitColor])
    // Zirah yang dipakai menutupi baju dasar: warna badan & lengan ikut bahan zirah, logam ikut kelangkaan
    val armorKind = look.armor
    val aMetal = rarityMetal(look.armorTier)
    val aTrim = rarityTrim(look.armorTier)
    val cloth = when (armorKind) {
        ArmorKind.NONE -> baseCloth
        ArmorKind.LEATHER -> lerp(Color(0xFF7A4E2D), aMetal, 0.15f)
        ArmorKind.CHAIN -> lerp(Color(0xFF8E979F), aMetal, 0.25f)
        ArmorKind.COAT -> lerp(Color(0xFF23252E), aMetal, 0.3f)
        ArmorKind.PLATE -> lerp(Color(0xFF2E3138), aMetal, 0.2f)
    }
    val baseSkin = Color(AvatarPalette.skin[look.skinTone])
    val skin = if (look.race == Race.DEMON) lerp(baseSkin, Color(0xFFB39DDB), 0.25f) else baseSkin
    val dark = Color(0xFF2B2B33)
    val boot = if (look.bootsTier < 0) Color(0xFF6B4A33) else lerp(Color(0xFF4A3426), rarityMetal(look.bootsTier), 0.45f)
    val bootCuff = if (look.bootsTier < 0) lerp(boot, Color.Black, 0.2f) else rarityTrim(look.bootsTier)
    val steel = Color(0xFFD5DCE4)
    val gold = Color(0xFFD4A73C)
    val parts = ArrayList<Part>(64)
    fun ell(c: V3, r: V3, col: Color, face: Boolean = false, shell: Boolean = false, strong: Boolean = false) =
        Ell(c, r, col, face, shell).also { it.strong = strong; parts += it }
    fun cap(a: V3, b: V3, ra: Float, rb: Float, col: Color, metal: Boolean = false, zb: Float = 0f) =
        Cap(a, b, ra, rb, col, metal).also { it.zBias = zb; parts += it }
    fun cone(base: V3, tip: V3, rad: Float, col: Color, zb: Float = 0f) =
        Cap(base, tip, rad, 0.3f, col, cone = true).also { it.zBias = zb; parts += it }
    fun tube(y0: Float, y1: Float, r0: Float, r1: Float, col: Color) = Tube(y0, y1, r0, r1, col).also { parts += it }
    /** Titik di ujung segmen yang diayun (0 = ke bawah, + = ke depan). */
    fun swingTo(p: V3, len: Float, ang: Float, sideX: Float) = V3(p.x + sideX, p.y - cos(ang) * len, p.z + sin(ang) * len)

    // ---------- Sayap & ekor ----------
    if (look.race == Race.ANGEL || look.race == Race.DEMON) listOf(-1f, 1f).forEach { sd ->
        val c = if (look.race == Race.ANGEL) Color(0xFFF4F7FB) else Color(0xFF4A1F33)
        ell(V3(sd * 9f, 50f + bob, -7f), V3(4f, 9f, 2f), c).zBias = -4f
        ell(V3(sd * 15f, 54f + bob, -9f), V3(6f, 10f, 1.6f), c).zBias = -4f
    }
    if (look.race == Race.DEMON || look.race == Race.BEASTKIN) {
        val col = if (look.race == Race.DEMON) Color(0xFF3A1A2E) else Color(AvatarPalette.hair[look.hairColor])
        val t0 = V3(0f, 30f + bob, -7f)
        val t1 = V3(sw * 3f, 26f + bob, -15f)
        val t2 = V3(sw * 5f, 34f + bob, -21f)
        cap(t0, t1, 2f, 2.2f, col)
        cap(t1, t2, 2.2f, if (look.race == Race.BEASTKIN) 2.8f else 1f, col)
    }

    // ---------- Kaki ----------
    val hipY = 30f + bob * 0.3f - stance * 1.5f
    val lk = if (female) 0.88f else 1f
    if (!pose.mounted) listOf(-1f to sw, 1f to -sw).forEach { (sd, a) ->
        val hip = V3(sd * ((if (female) 4.2f else 4.5f) + stance * 1.5f), hipY, 0f)
        val lead = if (sd < 0) stance * 0.5f else -stance * 0.3f
        // Lutut sedikit ditekuk walau diam, jadi paha & betis tidak lurus satu batang
        val knee = swingTo(hip, 9f, a * 0.6f + lead + 0.1f, sd * (0.2f + stance * 1.2f))
        val an = swingTo(knee, 9f, a * 0.6f - max(0f, a) * 0.5f + lead * 0.5f - 0.12f, 0f)
        val ankle = V3(an.x, max(5f, an.y), an.z)
        val greave = cls == CharClass.KNIGHT || cls == CharClass.SWORDSMAN
        val shin = if (greave) steel else dark
        // Paha mengecil ke lutut, sendi lutut bulat, betis menggembung lalu mengecil ke pergelangan
        cap(hip, knee, 4.6f * lk, 3.3f * lk, dark, zb = -9f)
        ell(V3(knee.x, knee.y, knee.z + 0.6f), V3(3.9f * lk, 3.7f * lk, 3.9f * lk), if (greave) lerp(steel, gold, 0.25f) else lerp(dark, Color.White, 0.08f)).zBias = -8.5f
        val calf = V3(knee.x + (ankle.x - knee.x) * 0.38f, knee.y + (ankle.y - knee.y) * 0.38f, knee.z + (ankle.z - knee.z) * 0.38f - 0.4f)
        cap(knee, calf, 3.3f * lk, 3.9f * lk, shin, metal = greave, zb = -9f)
        cap(calf, ankle, 3.9f * lk, 2.9f * lk, shin, metal = greave, zb = -9f)
        ell(V3(ankle.x, ankle.y - 1f, ankle.z + 2f), V3(5f, 4.6f, 7.5f), boot)
        ell(V3(ankle.x, ankle.y + 2.5f, ankle.z + 0.5f), V3(5.2f, 3f, 5.2f), bootCuff)
    }

    // ---------- Badan & pakaian ----------
    val robe = cls == CharClass.MAGE || cls == CharClass.CLERIC
    val skirtCol = lerp(cloth, Color.Black, 0.1f)
    when {
        robe -> tube(4f + bob, 37f + bob, 13f, 8.4f, skirtCol)
        female -> tube(22f + bob, 37f + bob, 12.5f, 8.4f, skirtCol)
        else -> tube(26f + bob, 37f + bob, 11.5f, 8.4f, skirtCol)
    }
    tube(36f + bob, 50f + bob, if (female) 7.2f else 8.2f, if (female) 8.6f else 9.6f, cloth)
    if (female) ell(V3(0f, 45.5f + bob, 4.4f), V3(6.6f, 3.4f, 3.2f), lerp(cloth, Color.White, 0.04f))
    tube(49.5f + bob, 52f + bob, if (female) 8.8f else 9.6f, 5f, cloth)
    if (armorKind != ArmorKind.NONE) {
        val dk = lerp(cloth, Color.Black, 0.25f)
        when (armorKind) {
            ArmorKind.PLATE -> {
                // Pelat dada + punggung tengah, kerah leher, bahu (pauldron), rok pelat
                ell(V3(0f, 44f + bob, 4.6f), V3(if (female) 8f else 9f, 7.6f, 4.8f), aMetal, strong = true)
                cap(V3(0f, 50f + bob, 8.7f), V3(0f, 38.6f + bob, 8.5f), 0.7f, 0.7f, aTrim, metal = true)
                ell(V3(0f, 51.5f + bob, 0.5f), V3(6.5f, 2.2f, 6f), aMetal)
                listOf(-1f, 1f).forEach { sd ->
                    ell(V3(sd * (if (female) 9.6f else 10.8f), 49f + bob, 0f), V3(5.4f, 3.4f, 5.2f), aMetal, strong = true)
                    ell(V3(sd * (if (female) 10.2f else 11.4f), 47f + bob, 0f), V3(5f, 1.2f, 4.8f), aTrim)
                    ell(V3(sd * 4.6f, 32.5f + bob, 4.4f), V3(4.6f, 4.2f, 2.4f), aMetal)
                }
                if (look.armorTier >= 3) ell(V3(0f, 45f + bob, 9.2f), V3(1.5f, 1.5f, 0.8f), aTrim, strong = true)
            }
            ArmorKind.CHAIN -> {
                // Zirah rantai + tabard berwarna kelangkaan + bahu kecil
                ell(V3(0f, 42f + bob, 6f), V3(5.6f, 8.4f, 2.2f), lerp(aMetal, Color.Black, 0.35f))
                ell(V3(0f, 49.5f + bob, 6.8f), V3(4.6f, 1.2f, 1f), aTrim)
                listOf(-1f, 1f).forEach { sd -> ell(V3(sd * 10.4f, 48.6f + bob, 0f), V3(4.6f, 2.8f, 4.6f), lerp(cloth, Color.White, 0.15f)) }
            }
            ArmorKind.LEATHER -> {
                // Tali silang dengan gesper, bantalan bahu kulit, kerah
                cap(V3(-7f, 50f + bob, 6f), V3(7f, 37.5f + bob, 7f), 1.1f, 1.1f, dk)
                ell(V3(0f, 43.8f + bob, 8.6f), V3(1.5f, 1.5f, 0.8f), aTrim)
                ell(V3(0f, 51f + bob, 0.5f), V3(6.8f, 2f, 6.4f), dk)
                listOf(-1f, 1f).forEach { sd -> ell(V3(sd * 10.2f, 48.6f + bob, 0f), V3(4.4f, 2.6f, 4.4f), dk) }
            }
            ArmorKind.COAT -> {
                // Mantel panjang sampai lutut, kerah tinggi, garis depan & kancing
                tube(14f + bob, 37f + bob, if (female) 12.8f else 12.4f, 8.6f, cloth)
                ell(V3(0f, 51f + bob, -0.5f), V3(8f, 3.4f, 7.2f), dk, strong = true)
                cap(V3(0f, 49.5f + bob, 9.4f), V3(0f, 37f + bob, 8.6f), 0.5f, 0.5f, aTrim)
                listOf(46f, 42f).forEach { y -> ell(V3(1.6f, y + bob, 9.3f), V3(0.9f, 0.9f, 0.5f), aTrim) }
            }
            ArmorKind.NONE -> Unit
        }
    } else when (cls) {
        CharClass.KNIGHT -> ell(V3(0f, 44f + bob, 4.5f), V3(7.5f, 7f, 4f), steel)
        CharClass.SWORDSMAN -> ell(V3(0f, 45f + bob, 5f), V3(6f, 5.5f, 3f), lerp(steel, cloth, 0.2f))
        CharClass.ARCHER -> ell(V3(0f, 44f + bob, 4.5f), V3(7f, 6.5f, 3.6f), Color(0xFF8B5A3C))
        CharClass.ASSASSIN -> ell(V3(0f, 51f + bob, 1f), V3(7.5f, 2.6f, 7f), Color(0xFF30343C))
        else -> ell(V3(0f, 46f + bob, 5.5f), V3(3f, 5f, 2f), Color(0xFFE8C66A))
    }
    ell(V3(0f, 36f + bob, 0.2f), V3(if (female) 9.2f else 10.2f, 1.8f, 7.4f), Color(0xFF5A3B28))
    ell(V3(0f, 36f + bob, 7.3f), V3(1.8f, 1.6f, 0.8f), Color(0xFFE0B84A))

    // ---------- Lengan & senjata ----------
    val (wind, strike, recover) = swingPhases(pose.swing)
    val attacking = pose.swing > 0f
    // 4 gerakan kombo: 0 tebas turun, 1 tebas naik, 2 hantam dari atas kepala, 3 tebasan putar (finisher)
    val move = ((pose.combo % 4) + 4) % 4
    var angL = mix(-sw * 0.7f + 0.25f, 0.9f, stance)
    var angR = mix(sw * 0.7f, 0.45f, stance)
    if (attacking) {
        val up = when (move) { 0 -> 3.6f; 1 -> 0.2f; 2 -> 4.3f; else -> 1.7f }
        val down = when (move) { 0 -> 1.1f; 1 -> 2.6f; 2 -> 0.35f; else -> 1.55f }
        if (move == 2) angR = mix(angR, 3.4f, wind * (1f - recover)) // dua tangan terangkat
        if (move == 3) angR = mix(angR, -0.6f, wind * (1f - recover)) // tangan kiri terbuka untuk keseimbangan
        val a1 = mix(angL, up, wind)
        val a2 = mix(a1, down, strike)
        angL = mix(a2, angL, recover)
        if (cls == CharClass.ARCHER) angR = mix(angR, 1.5f, wind * (1f - recover))
    }
    var swordTip: V3? = null
    var swordHand: V3? = null
    var swordU: V3? = null
    // Swordsman memegang pedang besar dengan dua tangan (kecuali cabang dua pedang)
    val twoHanded = cls == CharClass.SWORDSMAN && !look.dualWield
    listOf(-1f to angL, 1f to angR).forEach { (sd, aa) ->
        val ak = if (female) 0.85f else 1f
        val sh = V3(sd * (if (female) 9f else 10f), 47f + bob, 0f)
        val grip = if (twoHanded && sd > 0f) swordHand?.let { h -> swordU?.let { u -> V3(h.x - u.x * 3.4f, h.y - u.y * 3.4f, h.z - u.z * 3.4f) } } else null
        val el: V3
        val hd: V3
        if (grip != null) {
            // Tangan kedua menggenggam gagang di bawah tangan utama: siku di antara bahu & gagang, sedikit menekuk ke luar
            hd = grip
            el = V3((sh.x + grip.x) / 2f + sd * 3f, (sh.y + grip.y) / 2f - 2.5f, (sh.z + grip.z) / 2f + 1.5f)
        } else {
            el = swingTo(sh, 8f, aa, sd * 1.8f)
            val ha = if (sd < 0) aa - 0.35f else aa + 0.35f
            hd = swingTo(el, 7.5f, ha, sd * 0.6f)
        }
        ell(V3(sh.x, sh.y + 0.5f, sh.z), V3(4f * ak, 3.8f * ak, 4f * ak), if (cls == CharClass.KNIGHT) steel else cloth)
        // Lengan atas mengecil ke siku, sendi siku bulat, lengan bawah menggembung lalu mengecil ke pergelangan
        cap(sh, el, 3.4f * ak, 2.5f * ak, cloth)
        ell(el, V3(2.85f * ak, 2.85f * ak, 2.85f * ak), if (cls == CharClass.KNIGHT) lerp(steel, gold, 0.25f) else lerp(cloth, Color.Black, 0.12f))
        val fore = if (robe) cloth else skin
        val fm = V3(el.x + (hd.x - el.x) * 0.35f, el.y + (hd.y - el.y) * 0.35f, el.z + (hd.z - el.z) * 0.35f)
        cap(el, fm, 2.5f * ak, 2.9f * ak, fore)
        cap(fm, hd, 2.9f * ak, 2.2f * ak, fore)
        ell(hd, V3(2.6f, 2.8f, 2.6f), Color(0xFF3A2C24))
        if (sd < 0) {
            val dx = hd.x - el.x
            val dy = hd.y - el.y
            val dz = hd.z - el.z
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
            val ux = dx / len
            val uy = dy / len
            val uz = dz / len
            swordHand = hd
            swordU = V3(ux, uy, uz)
            when (cls) {
                CharClass.SWORDSMAN, CharClass.KNIGHT -> {
                    // Swordsman dua tangan: pedang besar lebih panjang & lebar dengan gagang panjang
                    val big = twoHanded
                    val len = if (big) 36f else 30f
                    val tip = V3(hd.x + ux * len, hd.y + uy * len, hd.z + uz * len)
                    swordTip = tip
                    cap(hd, tip, if (big) 1.6f else 1.1f, 0.5f, Color(0xFFE6ECF2), metal = true)
                    cap(V3(hd.x - 3.5f, hd.y, hd.z), V3(hd.x + 3.5f, hd.y, hd.z), 0.9f, 0.9f, gold)
                    if (big) {
                        cap(hd, V3(hd.x - ux * 7f, hd.y - uy * 7f, hd.z - uz * 7f), 0.8f, 0.8f, Color(0xFF4E342E))
                        ell(V3(hd.x - ux * 7.6f, hd.y - uy * 7.6f, hd.z - uz * 7.6f), V3(1.2f, 1.2f, 1.2f), gold)
                    }
                }
                CharClass.MAGE, CharClass.CLERIC -> {
                    val top = V3(hd.x - ux * 22f, hd.y - uy * 22f + 4f, hd.z - uz * 22f)
                    val bot = V3(hd.x + ux * 14f, hd.y + uy * 14f, hd.z + uz * 14f)
                    cap(bot, top, 1f, 1f, if (cls == CharClass.MAGE) Color(0xFF6D4C41) else gold)
                    ell(top, V3(2.8f, 2.8f, 2.8f), if (cls == CharClass.MAGE) accent else Color(0xFFFFF59D), strong = true)
                }
                CharClass.ARCHER -> {
                    val a = V3(hd.x, hd.y + 13f, hd.z + 2f)
                    val m = V3(hd.x, hd.y, hd.z + 5f)
                    val b = V3(hd.x, hd.y - 13f, hd.z + 2f)
                    cap(a, m, 0.9f, 1.1f, Color(0xFFB8862B))
                    cap(m, b, 1.1f, 0.9f, Color(0xFFB8862B))
                }
                CharClass.ASSASSIN -> cap(hd, V3(hd.x + ux * 9f, hd.y + uy * 9f, hd.z + uz * 9f), 0.9f, 0.4f, Color(0xFFCFD8DC), metal = true)
            }
        } else {
            if (cls == CharClass.KNIGHT && look.shieldOn) ell(V3(hd.x + 1.5f, hd.y + 2f, hd.z + 3f), V3(6f, 7f, 1.3f), cloth, strong = true)
            if (cls == CharClass.SWORDSMAN && look.dualWield) {
                // Pedang kedua di tangan kanan (cabang dua pedang)
                val dx = hd.x - el.x; val dy = hd.y - el.y; val dz = hd.z - el.z
                val l2 = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
                val tip2 = V3(hd.x + dx / l2 * 26f, hd.y + dy / l2 * 26f, hd.z + dz / l2 * 26f)
                cap(hd, tip2, 1f, 0.45f, Color(0xFFE6ECF2), metal = true)
                cap(V3(hd.x - 2.8f, hd.y, hd.z), V3(hd.x + 2.8f, hd.y, hd.z), 0.8f, 0.8f, gold)
            }
            if (cls == CharClass.ASSASSIN) cap(hd, V3(hd.x, hd.y - 8f, hd.z + 3f), 0.9f, 0.4f, Color(0xFFCFD8DC), metal = true)
        }
    }

    // ---------- Kepala ----------
    val hy = 68f + bob
    val hr = when (look.faceShape) {
        FaceShape.ROUND -> V3(15.5f, 16f, 14.5f)
        FaceShape.OVAL -> V3(14.6f, 16.6f, 14.2f)
        FaceShape.SLIM -> V3(14f, 16.2f, 13.8f)
    }
    cap(V3(0f, 50f + bob, 0f), V3(0f, 55f + bob, 0f), 3.2f, 3.2f, lerp(skin, Color(0xFFA0522D), 0.2f))
    val head = ell(V3(0f, hy, 0f), hr, skin, face = true, strong = true)
    val chin0 = if (look.faceShape == FaceShape.SLIM) V3(8.5f, 9f, 9f) else V3(11f, 9f, 10f)
    // Wanita: dagu lebih kecil & runcing; pria: rahang lebih lebar
    val chin = if (female) V3(chin0.x * 0.86f, chin0.y * 0.92f, chin0.z * 0.95f) else V3(chin0.x * 1.05f, chin0.y, chin0.z)
    ell(V3(0f, hy - 6f, 3.5f), chin, skin).zBias = 0.01f
    listOf(-1f, 1f).forEach { sd ->
        if (look.race == Race.ELF || look.race == Race.DEMON) cone(V3(sd * 13.5f, hy - 1f, 0f), V3(sd * 24f, hy + 6f, -2f), 3f, skin)
        else ell(V3(sd * hr.x, hy - 2f, 0f), V3(2f, 3.2f, 2.6f), skin)
    }
    if (look.race == Race.DWARF && !female) ell(V3(0f, hy - 10f, 7f), V3(9f, 7f, 5f), hair)
    val style = look.hairStyle
    val shell = ell(V3(0f, hy + 3f, -2f), V3(hr.x + 1.7f, 16.5f, hr.z + 1.5f), hair, shell = true, strong = true)
    // Rambut berlapis: tudung (base cap) berkilau + poni + helai samping 2 ruas + helai belakang.
    // Ujung tiap helai digeser oleh fisika pegas (pose.hairX / hairZ), pangkal tetap menempel di kepala.
    // Tanpa simulasi pegas (avatar di kota/lapangan): ayunan prosedural dari langkah & napas
    val procedural = pose.hairX == 0f && pose.hairZ == 0f
    val hx = if (procedural) sin(ph * 0.5f) * 0.9f * walk + pose.bob * 0.15f else pose.hairX
    val hz = if (procedural) walk * (2.2f + runK * 3.8f) + abs(sin(ph)) * 0.8f * walk else pose.hairZ
    Ell(V3(0f, hy + 9f, 1.5f), V3(hr.x + 1.1f, 9.5f, hr.z + 1.1f), hair, shine = true).also { it.strong = true; parts += it }
    // Helai di permukaan kepala: dari ubun-ubun ke dahi, samping, dan belakang turun ke tengkuk.
    // Siluet jadi bergelombang (tidak bulat polos) dari sudut mana pun saat diputar.
    val shC = V3(0f, hy + 3f, -2f)
    val shR = V3(hr.x + 1.7f, 16.5f, hr.z + 1.5f)
    fun onShell(a: Float, e: Float, out: Float) =
        V3(sin(a) * cos(e) * shR.x * out, shC.y + sin(e) * shR.y * out, shC.z + cos(a) * cos(e) * shR.z * out)
    fun strand(a: V3, b: V3, ra: Float, rb: Float, zb: Float = 0f) =
        cap(a, b, ra, rb, hair, zb = zb).also { it.strand = true }
    fun strandTip(a: V3, b: V3, rad: Float, zb: Float = 0f) = cone(a, b, rad, hair, zb).also { it.strand = true }
    val spiky = style == HairStyle.SPIKY
    val lockR = when (style) { HairStyle.SHORT -> 2.7f; HairStyle.SPIKY -> 3.4f; else -> 3.1f } * (if (female) 0.92f else 1f)
    /** Variasi tetap per helai (0..1), supaya ukuran tiap helai beda tapi tidak berkedip antar frame. */
    fun vr(i: Int, salt: Int = 0): Float {
        val v = sin((i * 12.9898f + salt * 78.233f)) * 43758.547f
        return v - kotlin.math.floor(v)
    }
    // Lapisan bawah: 12 helai melingkar dari ubun-ubun; lapisan atas: 8 helai lebih pendek di sela-selanya.
    val crownN = 12
    for (i in 0 until crownN) {
        if (lod < 2 && i % 2 == 1) continue
        val a = (2 * PI * (i + 0.5) / crownN).toFloat()
        val ca = cos(a)
        val front = ca > 0.55f
        val back = ca < 0.2f
        val r = lockR * (0.8f + vr(i) * 0.45f)
        val top = onShell(a, 1.3f + (vr(i, 1) - 0.5f) * 0.12f, 0.98f)
        val mid = onShell(a, (if (front) 0.95f else 0.62f) + (vr(i, 2) - 0.5f) * 0.2f, 1.04f + vr(i, 3) * 0.04f)
        strand(top, mid, r, r * 0.95f, zb = 2.5f)
        if (front) {
            if (spiky) {
                // Ubun-ubun jabrik ke depan, tinggi-rendah berbeda
                val up = 3f + vr(i, 4) * 6f
                strandTip(mid, V3(mid.x * 1.15f, mid.y + up * 0.4f, mid.z + 7f + vr(i, 5) * 6f), r * 1.15f, zb = 2.5f)
            } else strandTip(mid, V3(mid.x * 1.1f, hy + 9f + vr(i, 4) * 3f, 12.6f), r * 0.95f, zb = 2.5f)
        } else {
            val tipOut = when (style) {
                HairStyle.SPIKY -> 1.2f + vr(i, 6) * 0.45f
                HairStyle.SHORT -> 1.03f + vr(i, 6) * 0.1f
                else -> 1.05f + vr(i, 6) * 0.1f
            }
            val endE = (if (back) -0.15f else 0.2f) + (vr(i, 7) - 0.5f) * (if (spiky) 0.35f else 0.25f)
            val tp = onShell(a, endE, tipOut)
            strandTip(mid, V3(tp.x + hx * 0.3f, tp.y - (if (spiky) 0f else 1f), tp.z - hz * 0.2f), r * (if (spiky) 1.15f else 0.95f))
        }
    }
    val hatTop = cls == CharClass.MAGE && look.helm == HelmKind.NONE
    if (!hatTop && lod >= 2) for (i in 0 until 8) {
        val a = (2 * PI * i / 8.0).toFloat() + 0.2f
        val r = lockR * (0.6f + vr(i, 9) * 0.35f)
        val top = onShell(a, 1.42f, 1.0f)
        val ln = 0.35f + vr(i, 10) * 0.45f
        val tp = onShell(a, 1.42f - ln, 1.06f + vr(i, 11) * (if (spiky) 0.35f else 0.06f))
        strandTip(top, tp, r, zb = 3f)
    }
    // Mage bertopi: helai pendek di puncak & duri besar disembunyikan (tertutup topi)
    val hatted = cls == CharClass.MAGE && look.helm == HelmKind.NONE && !look.mageHood
    // Rambut pelipis & belakang telinga: menutup celah kulit antara helai ubun-ubun dan telinga (dilihat dari samping)
    listOf(-1f, 1f).forEach { sd ->
        ell(V3(sd * (hr.x - 0.8f), hy + 7f, -1.5f), V3(3.3f, 7.5f, 8.5f), hair).zBias = 3f
        ell(V3(sd * (hr.x - 1.6f), hy + 3f, -7.5f), V3(3.6f, 8f, 6.5f), hair).zBias = 3f
    }
    // Jabrik: satu duri besar di ubun-ubun mencuat ke atas, serong ke samping
    if (spiky && !hatted) strandTip(onShell(-0.75f, 1.12f, 0.97f), V3(-17.5f + hx * 0.3f, hy + 28f, -1.5f - hz * 0.2f), 4.8f, zb = 2.5f)
    // Jabrik: duri di belakang mencuat ke belakang, besar-kecil & panjang-pendek berbeda
    if (spiky) for (i in 0 until 7) {
        val a = (PI * (0.62 + 0.76 * i / 6.0)).toFloat()
        val e0 = 0.15f + vr(i, 12) * 0.45f
        val base = onShell(a, e0, 0.95f)
        val tp = onShell(a, e0 - 0.25f - vr(i, 13) * 0.2f, 1.3f + vr(i, 14) * 0.5f)
        strandTip(base, V3(tp.x + hx * 0.4f, tp.y, tp.z - hz * 0.3f), 3.2f + vr(i, 15) * 2.4f)
    }
    // Poni: panjang beragam (tengah & sisi lebih panjang), kadang menyamping
    val bangN = 7
    val bangShape = floatArrayOf(2.5f, 0f, 1.5f, 3.5f, 0.5f, 0f, 2.8f)
    for (i in 0 until bangN) {
        val f = i / (bangN - 1f)
        val x = -10.5f + f * 21f
        val len = (5f + bangShape[i] + vr(i, 16) * 2.5f) * (if (style == HairStyle.SHORT) 0.8f else 1f) +
            (if (spiky) 1f else 0f)
        val lean = (if (style == HairStyle.SHORT) -2.2f else 0f) + (f - 0.5f) * 2.5f + (vr(i, 17) - 0.5f) * 2f
        val rad = (3.1f - kotlin.math.abs(f - 0.5f) * 0.8f) * (0.8f + vr(i, 18) * 0.4f)
        strandTip(V3(x, hy + 9f + vr(i, 19), 11.5f), V3(x * 1.08f + lean + hx * 0.15f, hy + 8f - len, 15.4f + hz * 0.08f), rad)
    }
    val sideLen = when (style) {
        HairStyle.LONG -> 30f; HairStyle.MEDIUM -> 22f; HairStyle.SHOULDER -> 16f
        HairStyle.TWIN_TAILS, HairStyle.PONYTAIL -> 12f; else -> 9f
    } +
        (if (female) 5f else -1.5f)
    listOf(-1f, 1f).forEach { sd ->
        val root = V3(sd * 13f, hy + 6f, 4f)
        val mid = V3(sd * 15.2f + hx * 0.35f, hy + 6f - sideLen * 0.5f, 5f + hz * 0.25f)
        val tipS = V3(sd * 14.6f + hx * 0.9f, hy + 6f - sideLen, 5.8f - hz * 0.4f)
        strand(root, mid, 3.4f, 3f)
        strandTip(mid, tipS, 3f)
        // Jambang: helai lancip turun di depan telinga
        val sbLen = if (female) 6f else 9f
        strandTip(V3(sd * 13.4f, hy + 4f, 6.8f), V3(sd * 12.8f + hx * 0.2f, hy - sbLen, 4.6f), if (female) 1.7f else 2.2f, zb = 1f)
    }
    /** Helai menjuntai bersegmen: titik-titik [pts], jari-jari mengecil dari [r0] ke ujung lancip. */
    fun lock(pts: List<V3>, r0: Float, zb: Float = 0f) {
        for (k in 0 until pts.size - 1) {
            val ra = r0 * (1f - 0.18f * k)
            if (k == pts.size - 2) strandTip(pts[k], pts[k + 1], ra, zb) else strand(pts[k], pts[k + 1], ra, ra * 0.85f, zb)
        }
    }
    val flowing = style == HairStyle.SHOULDER || style == HairStyle.MEDIUM || style == HairStyle.LONG
    // Panjang helai belakang: sebahu ≈ bahu, sedang ≈ punggung atas, panjang ≈ pinggang bawah
    val backLen = when (style) {
        HairStyle.SHOULDER -> 22f; HairStyle.MEDIUM -> 30f; HairStyle.LONG -> 46f
        HairStyle.SPIKY -> 0f; else -> 9f
    }
    // Helai belakang: lapisan yang menjuntai dari tengkuk, panjang tiap helai beda
    if (backLen > 0f) {
        val span = if (flowing) 3 else 2
        for (i in -span..span) {
            val x = i * (if (flowing) 4.2f else 4.6f)
            val len = backLen * (0.86f + vr(i + 40, 20) * 0.22f)
            val segs = if (len < 12f) 1 else if (len < 34f) 2 else 3
            val pts = ArrayList<V3>(segs + 1)
            for (k in 0..segs) {
                val t = k / segs.toFloat()
                // Menempel ke punggung (z mundur) dan sedikit mekar ke samping di ujung
                pts += V3(
                    x * (1f + t * 0.25f) + hx * t * (0.6f + kotlin.math.abs(i) * 0.1f),
                    hy + 4f - len * t,
                    -12f - t * (if (flowing) 2.5f else 1.5f) - hz * t * (len / 30f),
                )
            }
            if (segs == 1) strandTip(pts[0], pts[1], 4.2f, zb = -3f) else lock(pts, 4.6f, zb = -3f)
        }
    }
    // Helai di belakang telinga (menutup celah): ke arah belakang bahu, dan untuk rambut terurai juga ke depan bahu
    listOf(-1f, 1f).forEach { sd ->
        if (!flowing) {
            val l = if (spiky) 8f else 7f
            strandTip(V3(sd * 13.6f, hy + 3f, -5.5f), V3(sd * (14.2f + (if (spiky) 2f else 0f)) + hx * 0.3f, hy - l, -9f - hz * 0.2f), 2.8f)
            return@forEach
        }
        val drop = backLen * 0.85f
        // ke belakang bahu
        lock(listOf(
            V3(sd * 13.6f, hy + 2f, -6f),
            V3(sd * 14.8f + hx * 0.3f, hy - drop * 0.45f, -9f - hz * 0.3f),
            V3(sd * 13.8f + hx * 0.7f, hy - drop, -11f - hz * 0.6f),
        ), 3.4f)
        // ke depan bahu (sebahu: berhenti di atas bahu; sedang: ke depan bahu; panjang: sampai dada)
        val frontEnd = when (style) {
            HairStyle.SHOULDER -> V3(sd * 13.6f + hx * 0.4f, 47f + bob, 4.5f)
            HairStyle.MEDIUM -> V3(sd * 12.4f + hx * 0.5f, 41f + bob, 7.2f)
            else -> V3(sd * 9.8f + hx * 0.5f, 31f + bob, 9.6f)
        }
        lock(listOf(
            V3(sd * 14.2f, hy, -1.5f),
            V3(sd * 14.8f + hx * 0.3f, 55f + bob, 2.2f),
            frontEnd,
        ), 3.2f)
        if (style == HairStyle.LONG) {
            // helai kedua di depan dada, sedikit lebih pendek & ke dalam
            lock(listOf(
                V3(sd * 13.4f, hy + 1f, 1.5f),
                V3(sd * 13.6f + hx * 0.3f, 54f + bob, 4.6f),
                V3(sd * 8.2f + hx * 0.5f, 37f + bob, 9.4f),
            ), 2.8f)
        }
    }
    when (style) {
        HairStyle.PONYTAIL -> {
            val a = V3(0f, hy + 10f, -13f)
            val b = V3(sw * 2f + hx * 0.5f, hy - 5f, -22f - hz * 0.8f)
            val c = V3(sw * 3f + hx, hy - 20f, -20f - hz * 1.4f)
            ell(a, V3(3.4f, 3.4f, 3.4f), lerp(hair, Color.Black, 0.25f))
            cap(a, b, 4.5f, 3.4f, hair)
            cap(b, c, 3.4f, 1.6f, hair)
        }
        HairStyle.TWIN_TAILS -> listOf(-1f, 1f).forEach { sd ->
            val a = V3(sd * 14f, hy + 6f, -4f)
            val b = V3(sd * 20f + hx * 0.5f, hy - 10f, -6f - hz * 0.6f)
            val c = V3(sd * 18f + hx, hy - 24f, -4f - hz * 1.2f)
            cap(a, b, 4.5f, 3.6f, hair)
            cap(b, c, 3.6f, 1.6f, hair)
        }
        else -> Unit
    }
    when (look.race) {
        Race.DEMON -> listOf(-1f, 1f).forEach { sd -> cone(V3(sd * 6f, hy + 13f, 2f), V3(sd * 11f, hy + 24f, -3f), 2.4f, Color(0xFF2A2A2A)) }
        Race.BEASTKIN -> listOf(-1f, 1f).forEach { sd -> cone(V3(sd * 9f, hy + 13f, 0f), V3(sd * 13f, hy + 25f, -1f), 4.5f, hair) }
        Race.ANGEL -> parts += Ring(V3(0f, hy + 22f, 0f), 9f, Color(0xFFFFD54F))
        else -> Unit
    }
    // ---------- Pelindung kepala (menutupi rambut atas) ----------
    val hMetal = rarityMetal(look.helmTier)
    val hTrim = rarityTrim(look.helmTier)
    var hood: Ell? = null
    when (look.helm) {
        HelmKind.HELM -> {
            ell(V3(0f, hy + 9.5f, -0.5f), V3(hr.x + 2.4f, 10.5f, hr.z + 2.4f), hMetal, strong = true).zBias = 6f
            ell(V3(0f, hy + 2.5f, -0.5f), V3(hr.x + 2.8f, 1.6f, hr.z + 2.8f), hTrim).zBias = 6.5f
            cap(V3(0f, hy + 4f, hr.z + 2.2f), V3(0f, hy - 2f, hr.z + 2.6f), 1f, 0.8f, hMetal, metal = true, zb = 7f)
            if (look.helmTier >= 2) cone(V3(0f, hy + 19f, -1f), V3(0f, hy + 25f, -11f), 2.6f, hTrim, zb = 6.5f)
        }
        HelmKind.HOOD -> {
            // Ikat kepala kain (bandana): rambut tetap terlihat dengan warnanya sendiri, simpul & ekor kain di belakang
            val hc = lerp(Color(0xFF5D4632), hMetal, 0.25f)
            for (i in 0 until 18) {
                val a = (2 * PI * i / 18).toFloat()
                val p = V3(sin(a) * (hr.x + 1.4f), hy + 8f + cos(a) * 0.8f, cos(a) * (hr.z + 1.4f) - 0.8f)
                ell(p, V3(2.1f, 1.5f, 2.1f), hc).zBias = 4f
            }
            ell(V3(0f, hy + 8f, -hr.z - 2.6f), V3(2.4f, 2.2f, 2f), lerp(hc, Color.Black, 0.15f)).zBias = 4f
            cap(V3(0f, hy + 7f, -hr.z - 3f), V3(2.5f + hx * 0.4f, hy - 4f, -hr.z - 5f - hz * 0.5f), 1.4f, 1f, hc)
            cap(V3(0f, hy + 7f, -hr.z - 3f), V3(-2f + hx * 0.4f, hy - 2f, -hr.z - 5.5f - hz * 0.5f), 1.4f, 1f, hc)
            ell(V3(0f, hy + 8.2f, hr.z + 2.2f), V3(1.6f, 1.3f, 0.6f), hTrim).zBias = 5f
        }
        HelmKind.CIRCLET, HelmKind.CROWN -> {
            for (i in 0 until 16) {
                val a = (2 * PI * i / 16).toFloat()
                val p = V3(sin(a) * (hr.x + 1f), hy + 7f, cos(a) * (hr.z + 1f) - 0.5f)
                ell(p, V3(1.3f, 0.9f, 1.3f), hTrim).zBias = 4f
                if (look.helm == HelmKind.CROWN && cos(a) > -0.3f && i % 2 == 0)
                    cone(p, V3(p.x * 1.05f, p.y + 5.5f + (if (i == 0) 2f else 0f), p.z * 1.05f), 1.6f, hTrim, zb = 4f)
            }
            ell(V3(0f, hy + 7f, hr.z + 1.4f), V3(1.7f, 1.7f, 0.9f), hMetal, strong = true).zBias = 4.5f
        }
        HelmKind.NONE -> Unit
    }
    if (hatted) {
        // Topi penyihir duduk DI ATAS rambut: pinggiran di atas dahi, digambar setelah helai rambut
        ell(V3(0f, hy + 14.5f, -0.5f), V3(21f, 2.2f, 20f), lerp(cloth, Color.Black, 0.2f), strong = true).zBias = 9f
        ell(V3(0f, hy + 15.6f, -0.5f), V3(12.4f, 1.6f, 12f), lerp(cloth, gold, 0.35f)).zBias = 9.3f
        cone(V3(0f, hy + 15.5f, -0.5f), V3(4f + hx * 0.3f, hy + 36f, -7f - hz * 0.3f), 12f, cloth, zb = 9.5f)
    } else if (cls == CharClass.MAGE && look.helm == HelmKind.NONE) {
        // Jubah bertudung: tudung kain menutup belakang & atas kepala, wajah tetap terlihat
        val hc = lerp(cloth, Color.Black, 0.12f)
        hood = ell(V3(0f, hy + 5f, -2.5f), V3(hr.x + 3.6f, 17f, hr.z + 3.2f), hc, strong = true)
        ell(V3(0f, hy + 9.5f, -3.5f), V3(hr.x + 3.2f, 11.5f, hr.z + 1.8f), hc).zBias = 7f
        // tepi tudung di sekeliling wajah
        for (i in 0..12) {
            val a = (PI * (-0.55 + 1.1 * i / 12.0)).toFloat()
            val p = V3(sin(a) * (hr.x + 2.4f), hy + 3f + cos(a) * 10.5f, 8.2f + cos(a) * 1.2f)
            ell(p, V3(2f, 2f, 2f), lerp(cloth, gold, 0.3f)).zBias = 7.5f
        }
        // kain tudung jatuh ke bahu & punggung
        cap(V3(0f, hy - 4f, -9f), V3(0f, 46f + bob, -10f), 11f, 9f, hc)
        listOf(-1f, 1f).forEach { sd -> cap(V3(sd * 13f, hy - 2f, -2f), V3(sd * 12f, 49f + bob, -1f), 4f, 6f, hc, zb = 2f) }
    }

    // ---------- Proyeksi & urutan kedalaman ----------
    // Cangkang rambut = lapisan dasar: paling belakang saat menghadap kamera; saat membelakangi memakai kedalaman aslinya, jadi helai rambut tetap di atasnya
    // Semua bagian rambut memakai garis tepi warna rambut yang digelapkan (bukan hitam)
    val hairLine = lerp(hair, Color.Black, 0.42f).copy(alpha = 0.9f)
    parts.forEach { if (it.col == hair) it.line = hairLine }
    Gfx.flat = lod == 0
    renderParts(parts, s, cy, sy, cp, sp, ::proj, preSort = {
        if (cy >= 0f) shell.depth = -999f
        hood?.let { it.depth = if (cy >= 0f) -998f else it.depth + 20f }
    })

    // Jejak tebasan pedang
    val tip = swordTip
    val hand = swordHand
    if (tip != null && hand != null && attacking && strike > 0f && recover < 0.6f) {
        val (tx, ty, _) = proj(tip)
        val (hx2, hy2, _) = proj(hand)
        val r = hypot(tx - hx2, ty - hy2)
        val ang = Math.toDegrees(atan2((ty - hy2).toDouble(), (tx - hx2).toDouble())).toFloat()
        drawArc(
            Color(0xFFB4F0FF).copy(alpha = 0.75f * (1f - recover)),
            startAngle = ang - 120f * strike, sweepAngle = 120f * strike, useCenter = false,
            topLeft = Offset(hx2 - r, hy2 - r), size = Size(r * 2, r * 2),
            style = Stroke(width = 2.5f * s * (1f - recover), cap = StrokeCap.Round),
        )
    }

    if (cy > 0.05f) drawFace(look, head, yaw, s, pose, hr.x)
}

/** Warna logam utama zirah per kelangkaan (0 Common … 5 God). */
private fun rarityMetal(t: Int): Color = when (t) {
    0 -> Color(0xFFB4BCC5); 1 -> Color(0xFF6F9BE0); 2 -> Color(0xFF9B6FE0)
    3 -> Color(0xFFE3B341); 4 -> Color(0xFFD84A55); else -> Color(0xFFF6F1DD)
}

/** Warna hiasan/list zirah per kelangkaan. */
private fun rarityTrim(t: Int): Color = when (t) {
    0 -> Color(0xFF7A828C); 1 -> Color(0xFFD9E4F5); 2 -> Color(0xFFE6C24A)
    3 -> Color(0xFFFFF0B0); 4 -> Color(0xFFFFC14A); else -> Color(0xFFFFD54F)
}

/** Proyeksi + urutan kedalaman + gambar semua bagian 3D. [filter] untuk menggambar sebagian (lapisan). */
private fun DrawScope.renderParts(
    parts: MutableList<Part>, s: Float, cy: Float, sy: Float, cp: Float, sp: Float,
    proj: (V3) -> Triple<Float, Float, Float>,
    preSort: () -> Unit = {},
    filter: ((Part) -> Boolean)? = null,
    projectOnly: Boolean = false,
) {
    parts.forEach { p ->
        when (p) {
            is Ell -> {
                val (x, y, z) = proj(p.c)
                p.q = Offset(x, y)
                p.rx = hypot(p.r.x * cy, p.r.z * sy) * s
                val rzv = hypot(p.r.x * sy, p.r.z * cy)
                p.ry = hypot(p.r.y * cp, rzv * sp) * s
                p.depth = z + p.zBias
            }
            is Cap -> {
                val a = proj(p.a)
                val b = proj(p.b)
                p.qa = Offset(a.first, a.second)
                p.qb = Offset(b.first, b.second)
                p.depth = (if (p.cone) a.third * 0.7f + b.third * 0.3f else (a.third + b.third) / 2f) + p.zBias
            }
            is Tube -> {
                val a = proj(V3(0f, p.y0, 0f))
                val b = proj(V3(0f, p.y1, 0f))
                p.qa = Offset(a.first, a.second)
                p.qb = Offset(b.first, b.second)
                p.depth = (a.third + b.third) / 2f
            }
            is Ring -> {
                val (x, y, z) = proj(p.c)
                p.q = Offset(x, y)
                p.depth = z + 30f
            }
            is Tri -> {
                val pr = p.pts.map { proj(it) }
                p.q = pr.map { Offset(it.first, it.second) }
                p.depth = pr.sumOf { it.third.toDouble() }.toFloat() / pr.size + p.zBias
            }
        }
    }
    preSort()
    parts.sortBy { it.depth }
    if (projectOnly) return

    val line = 0.5f * s
    val strongStroke = Stroke(width = line)
    val softStroke = Stroke(width = line * 0.8f)
    parts.forEach { p ->
        if (filter != null && !filter(p)) return@forEach
        val stroke = if (p.strong || p is Tube) strongStroke else softStroke
        val outline = p.line ?: if (p.strong) Outline else OutlineSoft
        when (p) {
            is Ell -> {
                if (Gfx.flat) {
                    val tl0 = Offset(p.q.x - p.rx, p.q.y - p.ry)
                    val sz0 = Size(p.rx * 2f, p.ry * 2f)
                    drawOval(p.col, topLeft = tl0, size = sz0)
                    drawOval(outline, topLeft = tl0, size = sz0, style = stroke)
                    return@forEach
                }
                // Toon / cel shading: 3 pita warna tegas (terang · dasar · bayangan hangat) dari cahaya kiri-atas
                val rr = max(p.rx, p.ry) * 1.15f
                val lit = lerp(p.col, Color(0xFFFFF4E0), if (p.shell) 0.07f else 0.3f)
                val shade = lerp(p.col, Color(0xFF5A2E3A), 0.32f)
                val brush = Brush.radialGradient(
                    0f to lit, 0.34f to lit, 0.36f to p.col, 0.74f to p.col, 0.77f to shade, 1f to shade,
                    center = Offset(p.q.x - p.rx * 0.38f, p.q.y - p.ry * 0.48f),
                    radius = rr.coerceAtLeast(0.01f),
                )
                val tl = Offset(p.q.x - p.rx, p.q.y - p.ry)
                val sz = Size(p.rx * 2f, p.ry * 2f)
                drawOval(brush, topLeft = tl, size = sz)
                // Rim light hangat di tepi kanan-bawah (siluet menyatu dengan cahaya lingkungan)
                if (p.rx > 2.5f * s) drawArc(RimLight, -40f, 110f, false, topLeft = Offset(tl.x + line * 0.6f, tl.y + line * 0.6f), size = Size(sz.width - line * 1.2f, sz.height - line * 1.2f), style = Stroke(width = line * 1.3f, cap = StrokeCap.Round))
                // Kilau rambut melingkar khas anime (anisotropic "angel ring")
                if (p.shine) {
                    val sh = Size(p.rx * 1.5f, p.ry * 1.05f)
                    drawArc(Color.White.copy(alpha = 0.38f), 200f, 125f, false, topLeft = Offset(p.q.x - sh.width / 2f, p.q.y - sh.height / 2f - p.ry * 0.12f), size = sh, style = Stroke(width = p.ry * 0.16f, cap = StrokeCap.Round))
                    drawArc(Color.White.copy(alpha = 0.55f), 225f, 45f, false, topLeft = Offset(p.q.x - sh.width / 2f, p.q.y - sh.height / 2f - p.ry * 0.12f), size = sh, style = Stroke(width = p.ry * 0.08f, cap = StrokeCap.Round))
                }
                drawOval(outline, topLeft = tl, size = sz, style = stroke)
            }
            is Cap -> {
                val ax = p.qa.x
                val ay = p.qa.y
                val bx = p.qb.x
                val by = p.qb.y
                val dx = bx - ax
                val dy = by - ay
                val len = hypot(dx, dy).coerceAtLeast(0.001f)
                val nx = -dy / len
                val ny = dx / len
                val ra = p.ra * s
                val rb = p.rb * s
                val ux = dx / len
                val uy = dy / len
                val path = if (p.strand) Path().apply {
                    // Helai rambut: bentuk daun meruncing, ujung membulat kecil (tanpa bulatan penuh di pangkal)
                    moveTo(ax + nx * ra, ay + ny * ra)
                    lineTo(bx + nx * rb, by + ny * rb)
                    if (p.cone) lineTo(bx, by) else quadraticTo(bx + ux * rb, by + uy * rb, bx - nx * rb, by - ny * rb)
                    lineTo(ax - nx * ra, ay - ny * ra)
                    quadraticTo(ax - ux * ra * 0.7f, ay - uy * ra * 0.7f, ax + nx * ra, ay + ny * ra)
                    close()
                } else Path().apply {
                    fillType = PathFillType.NonZero
                    moveTo(ax + nx * ra, ay + ny * ra)
                    lineTo(bx + nx * rb, by + ny * rb)
                    lineTo(bx - nx * rb, by - ny * rb)
                    lineTo(ax - nx * ra, ay - ny * ra)
                    close()
                    addOval(Rect(ax - ra, ay - ra, ax + ra, ay + ra))
                    if (!p.cone) addOval(Rect(bx - rb, by - rb, bx + rb, by + rb))
                }
                val lit = nx < 0f
                val c1 = lerp(p.col, Color.White, if (p.metal) 0.6f else 0.25f)
                val c3 = lerp(p.col, Color(0xFF2A1020), if (p.metal) 0.5f else 0.3f)
                val start = Offset(ax + nx * ra, ay + ny * ra)
                val end = Offset(ax - nx * ra, ay - ny * ra)
                if (Gfx.flat) {
                    drawPath(path, p.col)
                    if (p.cone) drawPath(Path().apply {
                        moveTo(ax + nx * ra, ay + ny * ra); lineTo(bx, by); lineTo(ax - nx * ra, ay - ny * ra)
                    }, outline, style = stroke)
                    return@forEach
                }
                val stops = if (lit) arrayOf(0f to c1, 0.3f to c1, 0.32f to p.col, 0.7f to p.col, 0.72f to c3, 1f to c3)
                else arrayOf(0f to c3, 0.28f to c3, 0.3f to p.col, 0.68f to p.col, 0.7f to c1, 1f to c1)
                val brush = if (start == end) Brush.linearGradient(listOf(p.col, p.col)) else Brush.linearGradient(*stops, start = start, end = end)
                drawPath(path, brush)
                if (p.strand && Gfx.avatarLod() >= 2) {
                    val sl = p.line?.copy(alpha = 0.55f) ?: OutlineSoft
                    drawLine(sl, Offset(ax + nx * ra, ay + ny * ra), Offset(bx + nx * rb, by + ny * rb), strokeWidth = line * 0.7f, cap = StrokeCap.Round)
                    drawLine(sl, Offset(ax - nx * ra, ay - ny * ra), Offset(bx - nx * rb, by - ny * rb), strokeWidth = line * 0.7f, cap = StrokeCap.Round)
                }
                // Rim light di sisi gelap
                if (!p.cone && ra > 1.2f * s) {
                    val sgn = if (lit) -1f else 1f
                    drawLine(RimLight, Offset(ax + sgn * nx * ra * 0.82f, ay + sgn * ny * ra * 0.82f), Offset(bx + sgn * nx * rb * 0.82f, by + sgn * ny * rb * 0.82f), strokeWidth = line * 1.1f, cap = StrokeCap.Round)
                }
                if (p.cone) drawPath(Path().apply {
                    moveTo(ax + nx * ra, ay + ny * ra); lineTo(bx, by); lineTo(ax - nx * ra, ay - ny * ra)
                }, outline, style = stroke)
            }
            is Tube -> {
                val k = sp * 0.9f + 0.12f
                val r0 = p.r0 * s
                val r1 = p.r1 * s
                val a = p.qa
                val b = p.qb
                val path = Path().apply {
                    moveTo(a.x - r0, a.y)
                    arcTo(Rect(a.x - r0, a.y - r0 * k, a.x + r0, a.y + r0 * k), 180f, -180f, false)
                    lineTo(b.x + r1, b.y)
                    arcTo(Rect(b.x - r1, b.y - r1 * k, b.x + r1, b.y + r1 * k), 0f, -180f, false)
                    close()
                }
                val tl0 = lerp(p.col, Color(0xFFFFF4E0), 0.26f); val td0 = lerp(p.col, Color(0xFF5A2E3A), 0.35f)
                val brush = Brush.horizontalGradient(
                    0f to tl0, 0.3f to tl0, 0.32f to p.col, 0.72f to p.col, 0.74f to td0, 0.92f to td0, 1f to lerp(td0, Color(0xFFFFC98A), 0.5f),
                    startX = minOf(a.x - r0, b.x - r1), endX = maxOf(a.x + r0, b.x + r1),
                )
                drawPath(path, brush)
                drawPath(path, Outline, style = stroke)
                val top = Rect(b.x - r1, b.y - r1 * k, b.x + r1, b.y + r1 * k)
                drawOval(lerp(p.col, Color.White, 0.12f), topLeft = top.topLeft, size = top.size)
                drawOval(Outline, topLeft = top.topLeft, size = top.size, style = stroke)
            }
            is Ring -> drawOval(
                p.col,
                topLeft = Offset(p.q.x - p.r * s, p.q.y - p.r * s * 0.3f),
                size = Size(p.r * s * 2f, p.r * s * 0.6f),
                style = Stroke(width = 1.2f * s),
            )
            is Tri -> if (p.q.size >= 3) {
                val path = Path().apply {
                    moveTo(p.q[0].x, p.q[0].y)
                    for (i in 1 until p.q.size) lineTo(p.q[i].x, p.q[i].y)
                    close()
                }
                val far = p.q.maxBy { (it - p.q[0]).getDistance() }
                val brush = if ((far - p.q[0]).getDistance() < 0.5f) Brush.linearGradient(listOf(p.col, p.col))
                else Brush.linearGradient(listOf(lerp(p.col, Color.White, 0.18f), p.col, p.tip ?: lerp(p.col, Color(0xFF2A1020), 0.3f)), start = p.q[0], end = far)
                drawPath(path, brush)
                drawPath(path, OutlineSoft, style = softStroke)
            }
        }
    }

}

/** Fitur wajah ditempel ke permukaan kepala; terlihat bila menghadap kamera. */
private fun DrawScope.drawFace(look: AvatarLook, head: Ell, yaw: Float, s: Float, pose: AvatarPose, headR: Float) {
    val fz = cos(yaw)
    val sx = sin(yaw)
    val cx = head.q.x
    val cyy = head.q.y
    val ry = head.ry
    val r = headR * s
    fun fx(lx: Float) = cx + (lx * fz + sqrt(max(0f, 1f - lx * lx)) * sx) * r
    val iris = Color(AvatarPalette.eyes[look.eyeColor])
    val es = look.eyeStyle
    val expr = look.expression
    val hairD = lerp(Color(AvatarPalette.hair[look.hairColor]), Color.Black, 0.3f)
    val lineCol = Color(0xFF2A1A1E)
    listOf(-0.4f, 0.4f).forEach { lx ->
        val nz = sqrt(1f - lx * lx) * fz - lx * sx
        if (nz <= 0.05f) return@forEach
        val k = max(0.2f, nz)
        val ex = fx(lx)
        val ey = cyy + ry * 0.2f
        val fem = look.gender == Gender.FEMALE
        // Wanita: mata lebih besar & bulat; pria: lebih sipit & tegas
        val ew = ry * 0.23f * k * (if (fem) 1.06f else 0.96f)
        val eh = ry * (if (fem) 1.14f else 0.86f) * when (es) {
            EyeStyle.SHARP -> 0.22f
            EyeStyle.SLEEPY -> 0.17f
            EyeStyle.CAT -> 0.26f
            EyeStyle.ROUND -> 0.3f
        }
        val side = if (lx < 0f) -1f else 1f
        if (pose.blink) {
            drawLine(lineCol, Offset(ex - ew, ey), Offset(ex + ew, ey), strokeWidth = 0.7f * s, cap = StrokeCap.Round)
        } else {
            drawOval(Color.White, topLeft = Offset(ex - ew, ey - eh), size = Size(ew * 2, eh * 2))
            drawOval(
                Brush.verticalGradient(listOf(lerp(iris, Color.Black, 0.55f), iris, lerp(iris, Color.White, 0.45f)), startY = ey - eh, endY = ey + eh),
                topLeft = Offset(ex - ew * 0.82f, ey + eh * 0.1f - eh * 0.82f), size = Size(ew * 1.64f, eh * 1.64f),
            )
            val pw = if (es == EyeStyle.CAT) ew * 0.18f else ew * 0.4f
            drawOval(Color(0xFF121218), topLeft = Offset(ex - pw, ey + eh * 0.15f - eh * 0.45f), size = Size(pw * 2, eh * 0.9f))
            drawOval(Color.White, topLeft = Offset(ex - ew * 0.6f, ey - eh * 0.57f), size = Size(ew * 0.6f, eh * 0.44f))
            // Kilau kedua (spekular kecil) di bawah
            drawCircle(Color.White.copy(alpha = 0.85f), radius = ew * (if (fem) 0.16f else 0.11f), center = Offset(ex + ew * 0.35f, ey + eh * 0.45f))
            val tilt = when (es) {
                EyeStyle.SHARP, EyeStyle.CAT -> 0.35f
                EyeStyle.SLEEPY -> -0.15f
                EyeStyle.ROUND -> 0f
            }
            val lid = Path().apply {
                moveTo(ex - ew * 1.1f, ey - eh * 0.45f + tilt * eh * side)
                quadraticTo(ex, ey - eh * 1.25f, ex + ew * 1.1f, ey - eh * 0.45f - tilt * eh * side)
            }
            drawPath(lid, lineCol, style = Stroke(width = (if (fem) 1.45f else 1f) * s, cap = StrokeCap.Round))
            if (fem) {
                // Bulu mata lentik di sudut luar + garis bawah tipis
                drawLine(lineCol, Offset(ex + side * ew * 1.05f, ey - eh * 0.5f), Offset(ex + side * ew * 1.55f, ey - eh * 0.9f), strokeWidth = 0.55f * s, cap = StrokeCap.Round)
                drawLine(lineCol, Offset(ex + side * ew * 0.75f, ey - eh * 0.85f), Offset(ex + side * ew * 1.15f, ey - eh * 1.25f), strokeWidth = 0.45f * s, cap = StrokeCap.Round)
                drawLine(lineCol.copy(alpha = 0.45f), Offset(ex - ew * 0.6f, ey + eh * 0.92f), Offset(ex + side * ew * 0.9f, ey + eh * 0.8f), strokeWidth = 0.35f * s, cap = StrokeCap.Round)
            }
            if (es == EyeStyle.SLEEPY) drawLine(lineCol.copy(alpha = 0.5f), Offset(ex - ew, ey - eh * 0.2f), Offset(ex + ew, ey - eh * 0.2f), strokeWidth = 0.4f * s)
        }
        val bt = when (expr) {
            Expression.ANGRY -> 0.45f
            Expression.SAD -> -0.45f
            else -> 0f
        }
        val browY = ey - eh * (if (fem) 1.55f else 1.75f)
        val b0 = Offset(ex - ew, browY + (if (lx < 0f) -bt else bt) * eh)
        val b1 = Offset(ex + ew, browY + (if (lx < 0f) bt else -bt) * eh)
        if (fem) {
            // Alis tipis melengkung
            drawPath(Path().apply { moveTo(b0.x, b0.y); quadraticTo((b0.x + b1.x) / 2f, (b0.y + b1.y) / 2f - eh * 0.35f, b1.x, b1.y) }, hairD, style = Stroke(width = 0.5f * s, cap = StrokeCap.Round))
        } else {
            // Alis tebal & lurus
            drawLine(hairD, b0, b1, strokeWidth = 1.15f * s, cap = StrokeCap.Round)
        }
    }
    listOf(-0.55f, 0.55f).forEach { lx ->
        val nz = sqrt(1f - lx * lx) * fz - lx * sx
        if (nz > 0.1f) drawOval(Color(0x40FF7878), topLeft = Offset(fx(lx) - ry * 0.12f * nz, cyy + ry * 0.36f), size = Size(ry * 0.24f * nz, ry * 0.12f))
    }
    val mx = fx(0f)
    val my = cyy + ry * 0.55f
    val mw = ry * 0.09f * fz
    val femFace = look.gender == Gender.FEMALE
    val mouth = if (femFace) Color(0xFFC8466A) else Color(0xFF8A3A3A)
    // Bibir wanita: bibir bawah tipis berwarna lembut
    if (femFace && expr != Expression.GRIN) drawOval(Color(0x66E57A93), topLeft = Offset(mx - mw * 0.75f, my + ry * 0.012f), size = Size(mw * 1.5f, ry * 0.055f))
    when (expr) {
        Expression.GRIN -> drawPath(Path().apply { moveTo(mx - mw * 1.4f, my); quadraticTo(mx, my + ry * 0.14f, mx + mw * 1.4f, my); close() }, mouth)
        Expression.SAD -> drawPath(Path().apply { moveTo(mx - mw, my + ry * 0.03f); quadraticTo(mx, my - ry * 0.04f, mx + mw, my + ry * 0.03f) }, mouth, style = Stroke(width = 0.6f * s, cap = StrokeCap.Round))
        Expression.ANGRY, Expression.NEUTRAL -> drawLine(mouth, Offset(mx - mw, my), Offset(mx + mw, my), strokeWidth = 0.6f * s, cap = StrokeCap.Round)
        Expression.SMILE -> drawPath(Path().apply { moveTo(mx - mw, my); quadraticTo(mx, my + ry * 0.08f, mx + mw, my) }, mouth, style = Stroke(width = 0.6f * s, cap = StrokeCap.Round))
    }
}

/**
 * Gambar avatar di posisi dunia (kaki di [foot]) dengan tinggi [height].
 * [facing] -1..1 dipakai bila pose tidak membawa [AvatarPose.yaw].
 */
fun DrawScope.drawAvatarAt(look: AvatarLook, accent: Color, foot: Offset, height: Float, pose: AvatarPose, facing: Float) {
    val w = height * AVATAR_ASPECT
    val (wind, strike, recover) = swingPhases(pose.swing)
    val strikePeak = strike * (1f - recover)
    val yaw = if (!pose.yaw.isNaN()) pose.yaw else (if (facing < 0f) -1f else 1f) * (abs(pose.turn).coerceAtLeast(0.15f) + (1f - abs(facing)) * 0.8f)
    val dir = sin(yaw)
    val tilt = if (abs(dir) > 0.2f) dir else 0f
    val lean = ((if (pose.isWalking) 4f else 0f) + strikePeak * 8f - wind * (1f - strike) * 4f - pose.hurt * 9f) * tilt
    val lunge = (strikePeak * 0.08f - pose.hurt * 0.05f) * w * dir
    withTransform({
        translate(foot.x - w / 2f + lunge, foot.y - height * AVATAR_FOOT)
        rotate(lean, pivot = Offset(w / 2f, height * AVATAR_FOOT))
    }) {
        drawAvatar(look, accent, w, height, pose.copy(yaw = yaw))
    }
}

// ---------------------------------------------------------------------------
// Tunggangan 3D (berputar 360° mengikuti arah gerak) + penunggang
// ---------------------------------------------------------------------------

private class MountSpec(
    val legLen: Float, val bodyR: Float, val bodyLen: Float, val bodyW: Float,
    val coat: Color, val belly: Color, val mane: Color, val hoof: Color,
    val neckUp: Float, val neckFwd: Float,
)

private fun specOf(kind: com.aincrad.launcher.domain.model.MountKind): MountSpec = when (kind) {
    com.aincrad.launcher.domain.model.MountKind.PONY -> MountSpec(24f, 12f, 22f, 10f, Color(0xFFB07A4E), Color(0xFFE2C4A0), Color(0xFF4E342E), Color(0xFF3E2C22), 20f, 14f)
    com.aincrad.launcher.domain.model.MountKind.HORSE -> MountSpec(31f, 14f, 28f, 11.5f, Color(0xFF5A3A2A), Color(0xFF7A5440), Color(0xFF1B1210), Color(0xFF2A2420), 26f, 17f)
    com.aincrad.launcher.domain.model.MountKind.WOLF -> MountSpec(22f, 12f, 24f, 10f, Color(0xFF3B4650), Color(0xFF7E8C96), Color(0xFF1E252B), Color(0xFF1E252B), 10f, 14f)
    // Griffin: badan singa (cokelat keemasan), dada & kepala elang putih, cakar elang kuning
    com.aincrad.launcher.domain.model.MountKind.GRIFFIN -> MountSpec(25f, 13f, 26f, 11f, Color(0xFFB9834A), Color(0xFFE6CFA4), Color(0xFFF7F3EA), Color(0xFF2A2018), 16f, 13f)
    // Naga Aincrad: sisik ungu-nila, perut krem bersisik, tanduk emas, sirip ungu muda
    com.aincrad.launcher.domain.model.MountKind.DRAGON -> MountSpec(18f, 12.5f, 32f, 10.5f, Color(0xFF5646A8), Color(0xFFE2C392), Color(0xFFB39DDB), Color(0xFFF3EEF9), 30f, 15f)
    // Pegasus: kuda putih bersayap, surai merah muda, kuku emas
    com.aincrad.launcher.domain.model.MountKind.PEGASUS -> MountSpec(30f, 13.5f, 27f, 11f, Color(0xFFF4F2EE), Color(0xFFFFFFFF), Color(0xFFF48FB1), Color(0xFFFFC94A), 26f, 17f)
    // Unicorn: kuda putih ramping, surai perak, tanduk emas
    com.aincrad.launcher.domain.model.MountKind.UNICORN -> MountSpec(31f, 13.5f, 27f, 11f, Color(0xFFF7F6F3), Color(0xFFFFFFFF), Color(0xFFDCE3EC), Color(0xFFFFC94A), 27f, 17f)
    // Wyvern: ramping, putih tulang, tanpa kaki depan (sayap = kaki depan), leher & ekor panjang
    com.aincrad.launcher.domain.model.MountKind.WYVERN -> MountSpec(15f, 7.5f, 33f, 6.2f, Color(0xFFE6E1D6), Color(0xFFC9BEA6), Color(0xFFD6D0C4), Color(0xFF8D8270), 30f, 19f)
}

/**
 * Tunggangan 3D + penunggang di [foot] (titik tanah). [yaw] = arah hadap (0 = ke kamera/bawah layar,
 * π = membelakangi/atas, ±π/2 = samping), sama seperti avatar. Tinggi pelana = [saddleHeight] piksel layar.
 */
fun DrawScope.drawMountedAt(
    kind: com.aincrad.launcher.domain.model.MountKind,
    look: AvatarLook?,
    accent: Color,
    foot: Offset,
    saddleHeight: Float,
    playerHeight: Float,
    yaw: Float,
    phase: Float,
    moving: Boolean,
    time: Float,
    pose: AvatarPose = AvatarPose(),
    /** 0..1: sedang terbang (kaki dilipat, hanya sayap yang mengepak). */
    flying: Float = 0f,
) {
    val sp0 = specOf(kind)
    val pitch = 0.35f
    val cy = cos(yaw); val sy = sin(yaw); val cp = cos(pitch); val sp = sin(pitch)
    val saddleY = sp0.legLen + sp0.bodyR * 2f + 3f
    val s = saddleHeight / (saddleY * cp)
    val flyer = kind.flies
    val fly = flying.coerceIn(0f, 1f)
    val run = if (moving && fly < 0.5f) 1f else 0f
    val hover = if (flyer) sin(time * (2.2f + fly * 2f)) * (1.6f + fly * 2.4f) else 0f
    val bob = abs(sin(phase)) * 1.8f * run + sin(time * 1.6f) * 0.4f * (1f - run) + hover
    fun proj(p: V3): Triple<Float, Float, Float> {
        val vx = p.x * cy + p.z * sy
        val vz = -p.x * sy + p.z * cy
        val y2 = p.y * cp - vz * sp
        val z2 = p.y * sp + vz * cp
        return Triple(foot.x + vx * s, foot.y - y2 * s, z2)
    }
    val parts = ArrayList<Part>(48)
    fun ell(c: V3, r: V3, col: Color, strong: Boolean = false) = Ell(c, r, col).also { it.strong = strong; parts += it }
    fun cap(a: V3, b: V3, ra: Float, rb: Float, col: Color, metal: Boolean = false) = Cap(a, b, ra, rb, col, metal).also { parts += it }
    fun cone(base: V3, tip: V3, rad: Float, col: Color) = Cap(base, tip, rad, 0.3f, col, cone = true).also { parts += it }
    fun swing(p: V3, len: Float, ang: Float) = V3(p.x, p.y - cos(ang) * len, p.z + sin(ang) * len)

    val L = sp0.legLen; val R = sp0.bodyR; val BL = sp0.bodyLen; val W = sp0.bodyW
    val by = L + R + bob
    // Bayangan
    val (shx, shy, _) = proj(V3(0f, 0f, 0f))
    drawOval(Color.Black.copy(alpha = 0.22f), topLeft = Offset(shx - (W + 10f) * s * 1.4f, shy - 6f * s), size = Size((W + 10f) * s * 2.8f, 12f * s))

    // ---------- Kaki (gaya langkah diagonal) ----------
    val gait = if (moving && fly < 0.5f) 1f else 0f
    val isGriffin = kind == com.aincrad.launcher.domain.model.MountKind.GRIFFIN
    val isWyvern = kind == com.aincrad.launcher.domain.model.MountKind.WYVERN
    val isDragon = kind == com.aincrad.launcher.domain.model.MountKind.DRAGON || isWyvern
    val isPegasus = kind == com.aincrad.launcher.domain.model.MountKind.PEGASUS
    // Kaki burung (depan griffin): paha berbulu, tarsus kuning bersisik, 3 jari depan + 1 belakang bercakar
    fun talonLeg(hip: V3, a: Float, lift: Float) {
        val talon = Color(0xFFE8B83A)
        val claw = sp0.hoof
        ell(V3(hip.x, hip.y - L * 0.18f, hip.z), V3(4.6f, L * 0.3f, 4.8f), sp0.mane)
        val knee = V3(hip.x, hip.y - L * 0.42f, hip.z + 1.5f + sin(a) * L * 0.25f)
        val ankle = V3(hip.x, max(4f, 4f + lift * 5f), hip.z + 3f + sin(a) * L * 0.42f)
        cap(knee, ankle, 2.8f, 2.2f, talon)
        for (k in -1..1) {
            val toe = V3(ankle.x + k * 2.8f, max(1.2f, ankle.y - 3f), ankle.z + 6.5f)
            cap(ankle, toe, 1.3f, 1f, talon)
            cone(toe, V3(toe.x + k * 0.4f, max(0.3f, toe.y - 2.2f), toe.z + 3.4f), 1.2f, claw)
        }
        val back = V3(ankle.x, max(1.2f, ankle.y - 3f), ankle.z - 3.2f)
        cap(ankle, back, 1.1f, 0.9f, talon)
        cone(back, V3(back.x, max(0.3f, back.y - 1.4f), back.z - 2f), 0.9f, claw)
    }
    // Kaki binatang buas digitigrade (singa / naga): paha berotot, lutut ke depan, tumit ke belakang, telapak/cakar
    fun beastLeg(hip: V3, a: Float, lift: Float, scale: Float, front: Boolean) {
        val len = L * scale
        val thick = if (isWyvern) 3.4f else if (isDragon) 6.8f else 4.4f
        ell(V3(hip.x, hip.y - len * 0.16f, hip.z), V3(thick * 1.35f, len * 0.32f, thick * (if (front) 1.3f else 1.75f)), sp0.coat, strong = true)
        val swingZ = sin(a) * len * 0.45f
        val knee = V3(hip.x, hip.y - len * 0.42f, hip.z + (if (front) -len * 0.05f else len * 0.16f) + swingZ * 0.5f)
        val hock = V3(hip.x, hip.y - len * 0.74f + lift * 3f, hip.z + (if (front) len * 0.02f else -len * 0.14f) + swingZ * 0.8f)
        val paw = V3(hip.x, 2.8f + lift * 4f, hip.z + len * 0.04f + swingZ)
        cap(knee, hock, thick * 1.05f, thick * 0.75f, sp0.coat)
        cap(hock, paw, thick * 0.75f, thick * 0.65f, lerp(sp0.coat, Color.Black, 0.1f))
        if (isDragon) {
            ell(V3(paw.x, paw.y, paw.z + 1.2f), V3(thick * 0.95f, 2.2f, thick * 1.25f), sp0.coat)
            for (k in 0..3) { val kx = (k - 1.5f) * 1.9f; cone(V3(paw.x + kx, paw.y + 0.6f, paw.z + 3.4f), V3(paw.x + kx * 1.2f, max(0.3f, paw.y - 2.2f), paw.z + 8f), 1.4f, sp0.hoof) }
        } else {
            ell(V3(paw.x, paw.y, paw.z + 1.4f), V3(thick * 1.05f, 2.4f, thick * 1.35f), sp0.coat)
            for (k in -1..1) ell(V3(paw.x + k * 1.6f, paw.y - 0.3f, paw.z + 4f), V3(1.1f, 1.1f, 1.2f), lerp(sp0.coat, Color.Black, 0.15f))
        }
    }
    listOf(Triple(-1f, 1f, 0f), Triple(1f, 1f, PI.toFloat()), Triple(-1f, -1f, PI.toFloat()), Triple(1f, -1f, 0f)).forEach { (sx, sz, off) ->
        val a = sin(phase + off) * 0.55f * gait
        val hip = V3(sx * W * 0.55f, L + R * 0.5f + bob, sz * BL * 0.62f)
        val lift = max(0f, -cos(phase + off)) * 0.7f * gait
        when {
            isWyvern && sz > 0 -> {
                // Wyvern: tangan depan pendek bercakar menggantung di dada (tidak menapak)
                val sh = V3(hip.x * 0.8f, by - R * 0.15f, BL * 0.72f)
                val el = V3(hip.x * 0.9f, sh.y - 5f + sin(time * 2f + sx) * 0.6f, sh.z + 3.5f)
                val hand = V3(hip.x * 0.85f, el.y - 3.5f, el.z + 3f)
                cap(sh, el, 1.9f, 1.5f, sp0.coat)
                cap(el, hand, 1.5f, 1.2f, lerp(sp0.coat, Color.Black, 0.1f))
                for (k in -1..1) cone(hand, V3(hand.x + k * 0.9f, hand.y - 1.6f, hand.z + 1.4f), 0.55f, sp0.hoof)
            }
            fly > 0.05f -> {
                // Terbang: kaki dilipat & diam (depan ditekuk ke depan-atas, belakang terjulur ke belakang)
                val upA = if (sz > 0) 1.25f else -0.7f
                val loA = if (sz > 0) -0.9f else -1.5f
                val knee = swing(hip, L * 0.45f, upA * fly)
                val foot = swing(knee, L * 0.42f, loA * fly + (1f - fly) * 0.1f)
                val thick = if (isDragon) 5.4f else 4f
                val col = if (isGriffin && sz > 0) sp0.mane else sp0.coat
                cap(hip, knee, thick + 1f, thick, col)
                cap(knee, foot, thick * 0.85f, thick * 0.6f, if (isGriffin && sz > 0) Color(0xFFE8B83A) else lerp(sp0.coat, Color.Black, 0.1f))
                if (isGriffin || isDragon) for (k in -1..1) cone(foot, V3(foot.x + k * 1.6f, foot.y - 1.5f, foot.z + (if (sz > 0) 3f else -3f)), 0.9f, sp0.hoof)
                else ell(foot, V3(thick * 0.8f, 2.2f, thick), sp0.hoof)
            }
            isGriffin && sz > 0 -> talonLeg(hip, a, lift)
            isGriffin || isDragon -> beastLeg(hip, a, lift, 1f, front = sz > 0)
            else -> {
                val knee = swing(hip, L * 0.5f, a)
                val hoofP = swing(knee, L * 0.5f + R * 0.5f - bob, a - lift * sz)
                val hoof = V3(hoofP.x, max(2.5f, hoofP.y), hoofP.z)
                val thick = 3.6f
                cap(hip, knee, thick + 1.2f, thick, sp0.coat)
                cap(knee, hoof, thick, thick * 0.75f, lerp(sp0.coat, Color.Black, 0.08f))
                ell(V3(hoof.x, hoof.y, hoof.z + 1f), V3(thick * 0.95f, 2.4f, thick * 1.2f), sp0.hoof)
            }
        }
    }

    // ---------- Badan ----------
    ell(V3(0f, by, 0f), V3(W, R, BL * 0.75f), sp0.coat, strong = true)
    ell(V3(0f, by + 1f, BL * 0.55f), V3(W * 0.95f, R * 1.02f, BL * 0.38f), sp0.coat) // dada
    ell(V3(0f, by + 1f, -BL * 0.55f), V3(W * 1.02f, R * 0.98f, BL * 0.36f), sp0.coat) // pantat
    ell(V3(0f, by - R * 0.45f, 0f), V3(W * 0.8f, R * 0.55f, BL * 0.6f), sp0.belly)
    if (isGriffin) {
        // Dada & bahu berbulu putih (separuh elang)
        ell(V3(0f, by + 1.5f, BL * 0.58f), V3(W * 1.05f, R * 1.08f, BL * 0.36f), sp0.mane, strong = true)
        for (i in 0..3) ell(V3(0f, by - R * 0.3f - i * 1.6f, BL * 0.72f - i * 0.8f), V3(W * (0.8f - i * 0.12f), 1.6f, 2.2f), lerp(sp0.mane, Color(0xFFCFC6B4), 0.25f))
    }
    if (isDragon) {
        // Pelat perut bersisik
        for (i in 0..5) {
            val z = BL * 0.75f - i * BL * 0.28f
            ell(V3(0f, by - R * 0.78f, z), V3(W * 0.55f, 1.4f, BL * 0.12f), lerp(sp0.belly, Color(0xFF8D6E4A), 0.15f))
        }
    }

    // ---------- Leher & kepala ----------
    val neckBase = V3(0f, by + R * 0.55f, BL * 0.62f)
    val headPos = V3(0f, by + R * 0.4f + sp0.neckUp, BL * 0.62f + sp0.neckFwd)
    if (isDragon) {
        // Leher naga panjang melengkung S (3 ruas) dengan pelat perut krem di depan
        val m1 = V3(0f, neckBase.y + (headPos.y - neckBase.y) * 0.35f, neckBase.z + (headPos.z - neckBase.z) * 0.45f + 1.5f)
        val m2 = V3(0f, neckBase.y + (headPos.y - neckBase.y) * 0.7f, neckBase.z + (headPos.z - neckBase.z) * 0.62f - 1f)
        cap(neckBase, m1, R * 0.62f, R * 0.5f, sp0.coat)
        cap(m1, m2, R * 0.5f, R * 0.42f, sp0.coat)
        cap(m2, headPos, R * 0.42f, R * 0.36f, sp0.coat)
        listOf(neckBase to m1, m1 to m2, m2 to headPos).forEachIndexed { i, (a, b) ->
            for (k in 0..1) {
                val t = 0.3f + k * 0.4f
                ell(V3(0f, a.y + (b.y - a.y) * t - R * (0.38f - i * 0.05f), a.z + (b.z - a.z) * t + R * (0.28f - i * 0.04f)), V3(R * (0.34f - i * 0.04f), R * 0.16f, R * 0.22f), sp0.belly)
            }
        }
    } else cap(neckBase, headPos, R * 0.62f, R * 0.42f, if (isGriffin) sp0.mane else sp0.coat)
    val look2 = if (moving) 0f else sin(time * 0.7f) * 1.5f
    when (kind) {
        com.aincrad.launcher.domain.model.MountKind.WOLF -> {
            ell(headPos, V3(6f, 5.6f, 7f), sp0.coat, strong = true)
            ell(V3(0f, headPos.y - 1.5f, headPos.z + 7f), V3(3f, 2.6f, 5f), sp0.belly)
            ell(V3(0f, headPos.y - 0.5f, headPos.z + 11.5f), V3(1.4f, 1.2f, 1f), Color(0xFF111111))
            listOf(-1f, 1f).forEach { sx ->
                cone(V3(sx * 3.4f, headPos.y + 4f, headPos.z - 1f), V3(sx * 4.4f, headPos.y + 11f, headPos.z - 2f), 2.4f, sp0.coat)
                ell(V3(sx * 3.2f, headPos.y + 1.4f, headPos.z + 4.8f), V3(1.2f, 0.9f, 0.6f), Color(0xFF7DF9FF))
            }
        }
        com.aincrad.launcher.domain.model.MountKind.GRIFFIN -> {
            // Kepala elang: putih, jambul, paruh kuning bengkok, alis tegas, mata kuning
            ell(V3(0f, headPos.y - 2.5f, headPos.z - 2.5f), V3(6.4f, 5.4f, 5f), sp0.mane) // bulu leher (ruff)
            ell(headPos, V3(5.2f, 5.6f, 6.2f), sp0.mane, strong = true)
            val beakBase = V3(0f, headPos.y + 0.2f, headPos.z + 5f)
            val beakMid = V3(0f, headPos.y + 0.8f, headPos.z + 9f)
            cap(beakBase, beakMid, 2.6f, 1.9f, Color(0xFFF2B630))
            cone(beakMid, V3(0f, headPos.y - 3f, headPos.z + 11f), 1.9f, Color(0xFFE09A1E))
            ell(V3(0f, headPos.y - 1.6f, headPos.z + 7.6f), V3(1.6f, 1f, 2.4f), Color(0xFFD08A18)) // rahang bawah
            listOf(-1f, 1f).forEach { sx ->
                ell(V3(sx * 3.3f, headPos.y + 1.4f, headPos.z + 3.4f), V3(1.3f, 1.3f, 0.7f), Color(0xFFFFC107))
                ell(V3(sx * 3.55f, headPos.y + 1.4f, headPos.z + 3.8f), V3(0.6f, 0.7f, 0.4f), Color(0xFF1A1000))
                cap(V3(sx * 1.2f, headPos.y + 3f, headPos.z + 4.6f), V3(sx * 4f, headPos.y + 3.2f, headPos.z + 2.6f), 0.9f, 0.6f, Color(0xFFBDB6A8)) // alis
                // Jambul bulu ke belakang
                cone(V3(sx * 2f, headPos.y + 4f, headPos.z - 2f), V3(sx * 3.4f, headPos.y + 8f, headPos.z - 9f), 1.7f, sp0.mane)
                cone(V3(sx * 1f, headPos.y + 3f, headPos.z - 3f), V3(sx * 1.6f, headPos.y + 5f, headPos.z - 10f), 1.4f, Color(0xFFE3DCCD))
            }
        }
        com.aincrad.launcher.domain.model.MountKind.DRAGON, com.aincrad.launcher.domain.model.MountKind.WYVERN -> {
            // Kepala naga garang: tengkorak pipih, moncong panjang, alis tajam menukik, mata kuning celah, gigi, tanduk melengkung ke belakang
            ell(headPos, V3(5.4f, 4.6f, 6.4f), sp0.coat, strong = true)
            ell(V3(0f, headPos.y - 0.8f, headPos.z + 7.5f), V3(3.6f, 2.8f, 5.8f), sp0.coat) // moncong
            ell(V3(0f, headPos.y - 3.2f, headPos.z + 6.5f), V3(3.2f, 1.2f, 5.2f), sp0.belly) // rahang bawah
            for (k in 0..3) listOf(-1f, 1f).forEach { sx ->
                cone(V3(sx * 2.4f, headPos.y - 2.2f, headPos.z + 4f + k * 2.4f), V3(sx * 2.5f, headPos.y - 3.6f, headPos.z + 4.4f + k * 2.4f), 0.55f, Color(0xFFFFFDF5)) // gigi
            }
            listOf(-1f, 1f).forEach { sx ->
                // Tanduk 2 ruas melengkung ke belakang
                val h0 = V3(sx * 3f, headPos.y + 3.2f, headPos.z - 2f)
                val h1 = V3(sx * 4.2f, headPos.y + 6.5f, headPos.z - 7f)
                cap(h0, h1, 1.8f, 1.3f, Color(0xFFD4B483))
                cone(h1, V3(sx * 4.6f, headPos.y + 6f, headPos.z - 14f), 1.3f, Color(0xFFB8925A))
                cone(V3(sx * 4.6f, headPos.y + 0.5f, headPos.z - 2.5f), V3(sx * 8f, headPos.y + 1.5f, headPos.z - 6f), 1.2f, sp0.mane) // sirip pipi
                // Alis menukik (garang) di atas mata
                cap(V3(sx * 1.2f, headPos.y + 2.8f, headPos.z + 4.8f), V3(sx * 4.4f, headPos.y + 3.8f, headPos.z + 2f), 1.1f, 0.8f, lerp(sp0.coat, Color.Black, 0.35f))
                ell(V3(sx * 3.4f, headPos.y + 1.5f, headPos.z + 3.8f), V3(1.3f, 0.8f, 0.6f), Color(0xFFFFC107))
                ell(V3(sx * 3.55f, headPos.y + 1.5f, headPos.z + 4.2f), V3(0.3f, 0.75f, 0.3f), Color(0xFF1A0A00)) // pupil celah
                ell(V3(sx * 1.3f, headPos.y + 0.6f, headPos.z + 12.6f), V3(0.6f, 0.45f, 0.4f), Color(0xFF1A1030)) // lubang hidung
            }
            // Duri punggung & leher ungu muda
            for (i in 0..6) {
                val z = BL * 0.75f - i * BL * 0.28f
                cone(V3(0f, by + R * 0.9f, z), V3(0f, by + R * 0.9f + 6f - i * 0.5f, z - 3f), 2f, sp0.mane)
            }
            for (i in 0..2) {
                val t = 0.25f + i * 0.28f
                val p = V3(0f, neckBase.y + (headPos.y - neckBase.y) * t + R * 0.45f, neckBase.z + (headPos.z - neckBase.z) * t - R * 0.3f)
                cone(p, V3(0f, p.y + 4f, p.z - 3.5f), 1.6f, sp0.mane)
            }
        }
        else -> { // kuda / poni
            ell(headPos, V3(5f, 6.2f, 7f), sp0.coat, strong = true)
            ell(V3(0f, headPos.y - 3.5f, headPos.z + 8f + look2 * 0.2f), V3(3.6f, 4f, 5.5f), lerp(sp0.coat, Color.Black, 0.18f))
            listOf(-1f, 1f).forEach { sx ->
                cone(V3(sx * 2.4f, headPos.y + 5f, headPos.z - 2f), V3(sx * 2.8f, headPos.y + 10.5f, headPos.z - 1.5f), 1.6f, sp0.coat)
                ell(V3(sx * 4.3f, headPos.y + 1f, headPos.z + 2.6f), V3(0.8f, 1.2f, 1.1f), Color(0xFF120C0A))
                ell(V3(sx * 1.6f, headPos.y - 5f, headPos.z + 13f), V3(0.6f, 0.6f, 0.4f), Color(0xFF120C0A))
            }
            // Surai di sepanjang leher
            for (i in 0..5) {
                val t = i / 5f
                val p = V3(0f, neckBase.y + (headPos.y - neckBase.y) * t + R * 0.45f, neckBase.z + (headPos.z - neckBase.z) * t - 2.5f)
                ell(p, V3(1.6f, 3.4f, 2.6f), sp0.mane)
            }
            ell(V3(0f, headPos.y + 5.5f, headPos.z + 1f), V3(1.8f, 2.6f, 3f), sp0.mane)
            if (kind == com.aincrad.launcher.domain.model.MountKind.UNICORN) { // tanduk emas spiral
                cone(V3(0f, headPos.y + 6f, headPos.z + 3f), V3(0f, headPos.y + 18f, headPos.z + 9f), 1.6f, Color(0xFFFFC94A))
                ell(V3(0f, headPos.y + 18f, headPos.z + 9f), V3(0.8f, 0.8f, 0.8f), Color(0xFFFFF8E1))
            }
            if (kind == com.aincrad.launcher.domain.model.MountKind.HORSE) { // barding tempur
                ell(V3(0f, headPos.y + 1.8f, headPos.z + 4f), V3(5.4f, 3f, 5f), Color(0xFFB0BEC5))
                ell(V3(0f, by + 2f, BL * 0.62f), V3(W * 1.05f, R * 0.8f, 5f), lerp(accent, Color.Black, 0.25f))
            }
        }
    }

    // ---------- Ekor ----------
    val swish = sin(time * 3f + phase * 0.5f) * 2.5f
    val t0 = V3(0f, by + R * 0.5f, -BL * 0.85f)
    when (kind) {
        com.aincrad.launcher.domain.model.MountKind.WOLF -> { cap(t0, V3(swish, by - 2f, -BL * 1.25f), 3.4f, 4.6f, sp0.coat); ell(V3(swish, by - 4f, -BL * 1.35f), V3(3.6f, 3.6f, 5f), sp0.belly) }
        com.aincrad.launcher.domain.model.MountKind.DRAGON, com.aincrad.launcher.domain.model.MountKind.WYVERN -> {
            // Ekor panjang meruncing + sirip ujung berbentuk daun
            val t1 = V3(swish * 0.5f, by - 3f, -BL * 1.25f)
            val t2 = V3(swish * 1.4f, by - 8f, -BL * 1.7f)
            val t3 = V3(swish * 2.2f, by - 10f, -BL * 2.1f)
            cap(t0, t1, 6f, 4.2f, sp0.coat); cap(t1, t2, 4.2f, 2.6f, sp0.coat); cap(t2, t3, 2.6f, 1.2f, sp0.coat)
            parts += Tri(listOf(t3, V3(t3.x + 4f, t3.y + 3f, t3.z - 5f), V3(t3.x, t3.y + 1f, t3.z - 9f), V3(t3.x - 4f, t3.y + 3f, t3.z - 5f)), sp0.mane, Color(0xFFE1BEE7))
        }
        com.aincrad.launcher.domain.model.MountKind.GRIFFIN -> {
            // Ekor singa dengan jumbai di ujung
            val t1 = V3(swish * 0.6f, by - 6f, -BL * 1.2f)
            cap(t0, t1, 1.8f, 1.4f, sp0.coat)
            cap(t1, V3(swish, by - 4f, -BL * 1.45f), 1.4f, 1.2f, sp0.coat)
            ell(V3(swish, by - 4f, -BL * 1.52f), V3(2.6f, 3f, 3.2f), Color(0xFF5D4037))
        }
        else -> { cap(t0, V3(swish * 0.6f, by - 6f, -BL * 1.05f), 2.6f, 3.4f, sp0.mane); cap(V3(swish * 0.6f, by - 6f, -BL * 1.05f), V3(swish, by - 18f, -BL * 1.1f), 3.4f, 1.8f, sp0.mane) }
    }

    // ---------- Sayap: naga = selaput kelelawar bertulang jari; griffin = bulu elang berlapis ----------
    if (flyer) {
        val flap = sin(time * (if (fly > 0.05f) 6f else if (moving) 7f else 2.4f)) * (if (fly > 0.05f) 1.1f else if (moving) 0.9f else 0.35f)
        listOf(-1f, 1f).forEach { sx ->
            val root = V3(sx * W * 0.6f, by + R * 0.75f, BL * 0.3f)
            val rootBack = V3(sx * W * 0.55f, by + R * 0.6f, -BL * 0.3f)
            if (isDragon) {
                val span = 58f
                val wrist = V3(sx * (W + span * 0.45f), root.y + 12f + flap * 12f, BL * 0.25f)
                val f0 = V3(sx * (W + span), wrist.y + 4f + flap * 8f, BL * 0.05f)
                val f1 = V3(sx * (W + span * 0.92f), wrist.y - 6f + flap * 6f, -BL * 0.35f)
                val f2 = V3(sx * (W + span * 0.62f), wrist.y - 12f + flap * 3f, -BL * 0.62f)
                val memb = Color(0xFF7E57C2)
                val membTip = Color(0xFFB39DDB)
                parts += Tri(listOf(root, wrist, rootBack), memb, membTip)
                parts += Tri(listOf(wrist, f2, rootBack), memb, membTip)
                parts += Tri(listOf(wrist, f1, f2), memb, membTip)
                parts += Tri(listOf(wrist, f0, f1), memb, membTip)
                cap(root, wrist, 2.8f, 2.2f, sp0.coat)
                cap(wrist, f0, 1.6f, 0.8f, sp0.coat)
                cap(wrist, f1, 1.4f, 0.7f, sp0.coat)
                cap(wrist, f2, 1.3f, 0.6f, sp0.coat)
                cone(wrist, V3(wrist.x, wrist.y + 4f, wrist.z + 3f), 1.2f, sp0.hoof) // cakar sayap
            } else {
                val span = 52f
                val elbow = V3(sx * (W + span * 0.4f), root.y + 9f + flap * 10f, BL * 0.2f)
                val wrist = V3(sx * (W + span * 0.85f), elbow.y + 4f + flap * 10f, BL * 0.05f)
                // Bulu penutup (krem) dekat badan
                parts += Tri(listOf(root, elbow, V3(elbow.x * 0.9f, elbow.y - 6f, -BL * 0.2f), rootBack), if (isPegasus) Color.White else Color(0xFFE6D3B5), if (isPegasus) Color(0xFFDDE6EE) else Color(0xFFC9A877))
                // Bulu primer & sekunder: helai panjang cokelat dengan ujung gelap
                for (i in 0..7) {
                    val t = i / 7f
                    val baseA = V3(lerpF(root.x, wrist.x, t), lerpF(root.y, wrist.y, t), lerpF(root.z, wrist.z, t))
                    val baseB = V3(lerpF(root.x, wrist.x, t + 0.12f), lerpF(root.y, wrist.y, t + 0.12f), lerpF(root.z, wrist.z, t + 0.12f))
                    val len = 16f + t * 22f
                    val tip = V3(baseA.x + sx * t * 8f, baseA.y - 6f - t * 4f + flap * 4f * t, baseA.z - len)
                    parts += Tri(listOf(baseA, baseB, tip), if (isPegasus) (if (i % 2 == 0) Color(0xFFFFFFFF) else Color(0xFFEEF2F6)) else if (i % 2 == 0) Color(0xFF9C7448) else Color(0xFF85603A), if (isPegasus) Color(0xFFC5D3E0) else Color(0xFF3E2A1A))
                }
                cap(root, elbow, 2.6f, 2.2f, if (isPegasus) Color.White else Color(0xFFD9C3A0))
                cap(elbow, wrist, 2.2f, 1.4f, if (isPegasus) Color.White else Color(0xFFD9C3A0))
            }
        }
    }

    // ---------- Pelana & pijakan (naga: di pangkal leher) ----------
    // Naga & wyvern: duduk di pangkal leher (pertemuan leher & bahu), bukan dekat kepala
    val neckT = 0.06f
    val seatY = if (isDragon) neckBase.y + (headPos.y - neckBase.y) * neckT + R * 0.5f else by + R
    val seatZ = if (isDragon) neckBase.z + (headPos.z - neckBase.z) * neckT else 0f
    val seatW = if (isDragon) W * 0.9f else W
    val sadK = if (isDragon) 0.6f else 1f
    ell(V3(0f, seatY - 1f, seatZ), V3(seatW + 1.5f, 2.2f, 11f * sadK), lerp(accent, Color.Black, 0.35f)) // selimut
    ell(V3(0f, seatY + 1f, seatZ - 1f), V3(seatW * 0.75f, 2.4f, 7.5f * sadK), Color(0xFF5D3A22), strong = true)
    ell(V3(0f, seatY + 3f, seatZ + 5f * sadK), V3(2.4f * sadK, 2.4f * sadK, 2f * sadK), Color(0xFF4A2C18))

    // ---------- Kaki penunggang ----------
    val riding = look != null
    // Kaki penunggang ikut ukuran pemain (bukan ukuran tunggangan) agar tidak tampak raksasa
    val legK = 1f / sizeMulOf(kind)
    if (riding) listOf(-1f, 1f).forEach { sx ->
        val hip = V3(sx * 4.5f * legK, seatY + 5f * legK, seatZ + 1f * legK)
        val knee = V3(sx * (seatW + 3f * legK), seatY - 2f * legK, seatZ + 5f * legK)
        val ankle = V3(sx * (seatW + 3.5f * legK), seatY - 13f * legK, seatZ + 2f * legK)
        cap(hip, knee, 3.8f * legK, 3.4f * legK, Color(0xFF2B2B33))
        cap(knee, ankle, 3.4f * legK, 3f * legK, Color(0xFF2B2B33))
        ell(V3(ankle.x, ankle.y - 1f * legK, ankle.z + 2f * legK), V3(3.6f * legK, 3.2f * legK, 5f * legK), Color(0xFF6B4A33))
    }

    // Lapisan: bagian belakang tunggangan → penunggang → bagian depan
    Gfx.flat = Gfx.quality == 0 && !Gfx.ui
    renderParts(parts, s, cy, sy, cp, sp, ::proj, projectOnly = true)
    val (sx0, sy0, sz0) = proj(V3(0f, seatY + 2f, seatZ))
    val cut = sz0
    renderParts(parts, s, cy, sy, cp, sp, ::proj, filter = { it.depth <= cut })
    if (look != null) {
        drawAvatarAt(look, accent, Offset(sx0, sy0 + playerHeight * 0.30f), playerHeight, pose.copy(yaw = yaw, mounted = true, isWalking = false), if (sy < 0f) -1f else 1f)
    }
    Gfx.flat = Gfx.quality == 0 && !Gfx.ui
    renderParts(parts, s, cy, sy, cp, sp, ::proj, filter = { it.depth > cut })
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)

private fun sizeMulOf(k: com.aincrad.launcher.domain.model.MountKind): Float = when (k) {
    com.aincrad.launcher.domain.model.MountKind.GRIFFIN -> 1.5f
    com.aincrad.launcher.domain.model.MountKind.DRAGON -> 1.9f
    com.aincrad.launcher.domain.model.MountKind.PEGASUS -> 1.2f
    com.aincrad.launcher.domain.model.MountKind.WYVERN -> 1.05f
    else -> 1f
}
