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
import com.aincrad.launcher.domain.model.AvatarLook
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
)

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

private fun DrawScope.drawZoomed(look: AvatarLook, accent: Color, pose: AvatarPose, zoom: Float) {
    if (zoom <= 1.01f) {
        drawAvatar(look, accent, size.width, size.height, pose)
        return
    }
    // Zoom ke kepala: titik fokus di sekitar kepala
    withTransform({ scale(zoom, zoom, pivot = Offset(size.width / 2f, size.height * 0.3f)) }) {
        drawAvatar(look, accent, size.width, size.height, pose)
    }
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
}

private class Ell(val c: V3, val r: V3, col: Color, val face: Boolean = false, val shell: Boolean = false) : Part(col) {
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
    val sw = sin(ph) * walk
    val stance = pose.stance * (1f - walk)
    val bob = abs(cos(ph)) * 1.2f * walk + pose.bob * 0.6f - stance * 1.5f
    val female = look.gender == Gender.FEMALE
    val cls = look.charClass

    fun proj(p: V3): Triple<Float, Float, Float> {
        val vx = p.x * cy + p.z * sy
        val vz = -p.x * sy + p.z * cy
        val y2 = p.y * cp - vz * sp
        val z2 = p.y * sp + vz * cp
        return Triple(ox + vx * s, oy - y2 * s, z2)
    }

    val hair = Color(AvatarPalette.hair[look.hairColor])
    val cloth = Color(AvatarPalette.outfit[look.outfitColor])
    val baseSkin = Color(AvatarPalette.skin[look.skinTone])
    val skin = if (look.race == Race.DEMON) lerp(baseSkin, Color(0xFFB39DDB), 0.25f) else baseSkin
    val dark = Color(0xFF2B2B33)
    val boot = Color(0xFF6B4A33)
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
    if (!pose.mounted) listOf(-1f to sw, 1f to -sw).forEach { (sd, a) ->
        val hip = V3(sd * (4.5f + stance * 1.5f), hipY, 0f)
        val lead = if (sd < 0) stance * 0.5f else -stance * 0.3f
        val knee = swingTo(hip, 9f, a * 0.6f + lead, sd * (0.2f + stance * 1.2f))
        val an = swingTo(knee, 9f, a * 0.6f - max(0f, a) * 0.5f + lead * 0.5f, 0f)
        val ankle = V3(an.x, max(5f, an.y), an.z)
        val greave = cls == CharClass.KNIGHT || cls == CharClass.SWORDSMAN
        cap(hip, knee, 4.6f, 4f, dark, zb = -9f)
        cap(knee, ankle, 4f, 3.6f, if (greave) steel else dark, metal = greave, zb = -9f)
        ell(V3(ankle.x, ankle.y - 1f, ankle.z + 2f), V3(5f, 4.6f, 7.5f), boot)
        ell(V3(ankle.x, ankle.y + 2.5f, ankle.z + 0.5f), V3(5.2f, 3f, 5.2f), lerp(boot, Color.Black, 0.2f))
    }

    // ---------- Badan & pakaian ----------
    val robe = cls == CharClass.MAGE || cls == CharClass.CLERIC
    val skirtCol = lerp(cloth, Color.Black, 0.1f)
    when {
        robe -> tube(4f + bob, 37f + bob, 13f, 8.4f, skirtCol)
        female -> tube(22f + bob, 37f + bob, 12.5f, 8.4f, skirtCol)
        else -> tube(26f + bob, 37f + bob, 11.5f, 8.4f, skirtCol)
    }
    tube(36f + bob, 50f + bob, 8.2f, if (female) 8.8f else 9.6f, cloth)
    tube(49.5f + bob, 52f + bob, if (female) 8.8f else 9.6f, 5f, cloth)
    when (cls) {
        CharClass.KNIGHT -> ell(V3(0f, 44f + bob, 4.5f), V3(7.5f, 7f, 4f), steel)
        CharClass.SWORDSMAN -> ell(V3(0f, 45f + bob, 5f), V3(6f, 5.5f, 3f), lerp(steel, cloth, 0.2f))
        CharClass.ARCHER -> ell(V3(0f, 44f + bob, 4.5f), V3(7f, 6.5f, 3.6f), Color(0xFF8B5A3C))
        CharClass.ASSASSIN -> ell(V3(0f, 51f + bob, 1f), V3(7.5f, 2.6f, 7f), Color(0xFF30343C))
        else -> ell(V3(0f, 46f + bob, 5.5f), V3(3f, 5f, 2f), Color(0xFFE8C66A))
    }
    ell(V3(0f, 36f + bob, 0.2f), V3(10.2f, 1.8f, 7.4f), Color(0xFF5A3B28))
    ell(V3(0f, 36f + bob, 7.3f), V3(1.8f, 1.6f, 0.8f), Color(0xFFE0B84A))

    // ---------- Lengan & senjata ----------
    val (wind, strike, recover) = swingPhases(pose.swing)
    val attacking = pose.swing > 0f
    val odd = pose.combo % 2 == 1
    var angL = mix(-sw * 0.7f + 0.25f, 0.9f, stance)
    var angR = mix(sw * 0.7f, 0.45f, stance)
    if (attacking) {
        val up = if (odd) 0.2f else 3.6f
        val down = if (odd) 2.6f else 1.1f
        val a1 = mix(angL, up, wind)
        val a2 = mix(a1, down, strike)
        angL = mix(a2, angL, recover)
        if (cls == CharClass.ARCHER) angR = mix(angR, 1.5f, wind * (1f - recover))
    }
    var swordTip: V3? = null
    var swordHand: V3? = null
    listOf(-1f to angL, 1f to angR).forEach { (sd, aa) ->
        val sh = V3(sd * 10f, 47f + bob, 0f)
        val el = swingTo(sh, 8f, aa, sd * 1.8f)
        val ha = if (sd < 0) aa - 0.35f else aa + 0.1f
        val hd = swingTo(el, 7.5f, ha, sd * 0.6f)
        ell(V3(sh.x, sh.y + 0.5f, sh.z), V3(4f, 3.8f, 4f), if (cls == CharClass.KNIGHT) steel else cloth)
        cap(sh, el, 3.4f, 3f, cloth)
        cap(el, hd, 3f, 2.8f, if (robe) cloth else skin)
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
            when (cls) {
                CharClass.SWORDSMAN, CharClass.KNIGHT -> {
                    val tip = V3(hd.x + ux * 30f, hd.y + uy * 30f, hd.z + uz * 30f)
                    swordTip = tip
                    cap(hd, tip, 1.1f, 0.5f, Color(0xFFE6ECF2), metal = true)
                    cap(V3(hd.x - 3f, hd.y, hd.z), V3(hd.x + 3f, hd.y, hd.z), 0.9f, 0.9f, gold)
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
            if (cls == CharClass.KNIGHT) ell(V3(hd.x + 1.5f, hd.y + 2f, hd.z + 3f), V3(6f, 7f, 1.3f), cloth, strong = true)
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
    val chin = if (look.faceShape == FaceShape.SLIM) V3(8.5f, 9f, 9f) else V3(11f, 9f, 10f)
    ell(V3(0f, hy - 6f, 3.5f), chin, skin).zBias = 0.01f
    listOf(-1f, 1f).forEach { sd ->
        if (look.race == Race.ELF || look.race == Race.DEMON) cone(V3(sd * 13.5f, hy - 1f, 0f), V3(sd * 24f, hy + 6f, -2f), 3f, skin)
        else ell(V3(sd * hr.x, hy - 2f, 0f), V3(2f, 3.2f, 2.6f), skin)
    }
    if (look.race == Race.DWARF && !female) ell(V3(0f, hy - 10f, 7f), V3(9f, 7f, 5f), hair)
    val style = look.hairStyle
    val shell = ell(V3(0f, hy + 3f, -2f), V3(hr.x + 1.7f, 16.5f, hr.z + 1.5f), hair, shell = true, strong = true)
    if (style == HairStyle.SPIKY) for (i in 0 until 7) {
        val a = (PI * (0.15 + 0.7 * i / 6.0)).toFloat()
        val bx = -cos(a) * 11f
        val bz = -sin(a) * 6f - 2f
        cone(V3(bx, hy + 12f, bz), V3(bx * 1.5f, hy + 22f, bz * 1.6f - 4f), 5f, hair)
    }
    ell(V3(0f, hy + 9f, 1.5f), V3(hr.x + 1.1f, 9.5f, hr.z + 1.1f), hair, strong = true)
    for (i in 0 until 5) {
        val x = -9f + i * 4.5f
        cone(V3(x, hy + 8f, 12f), V3(x * 1.1f + (if (style == HairStyle.SHORT) -2.5f else 0f), hy + 2.5f - (i % 2) * 2f, 15.2f), 3.6f, hair)
    }
    listOf(-1f, 1f).forEach { sd -> cone(V3(sd * 13f, hy + 6f, 4f), V3(sd * 15.5f, hy - (if (style == HairStyle.LONG) 16f else 8f), 6f), 4f, hair) }
    when (style) {
        HairStyle.LONG -> cap(V3(0f, hy + 2f, -10f), V3(0f, hy - 26f, -9f), 13f, 10f, hair)
        HairStyle.PONYTAIL -> {
            cap(V3(0f, hy + 10f, -13f), V3(sw * 2f, hy - 6f, -22f), 4.5f, 3f, hair)
            cap(V3(sw * 2f, hy - 6f, -22f), V3(sw * 3f, hy - 20f, -19f), 3f, 1.5f, hair)
        }
        HairStyle.TWIN_TAILS -> listOf(-1f, 1f).forEach { sd ->
            cap(V3(sd * 14f, hy + 6f, -4f), V3(sd * 20f, hy - 10f, -6f), 4.5f, 3.5f, hair)
            cap(V3(sd * 20f, hy - 10f, -6f), V3(sd * 18f, hy - 24f, -4f), 3.5f, 1.6f, hair)
        }
        else -> Unit
    }
    when (look.race) {
        Race.DEMON -> listOf(-1f, 1f).forEach { sd -> cone(V3(sd * 6f, hy + 13f, 2f), V3(sd * 11f, hy + 24f, -3f), 2.4f, Color(0xFF2A2A2A)) }
        Race.BEASTKIN -> listOf(-1f, 1f).forEach { sd -> cone(V3(sd * 9f, hy + 13f, 0f), V3(sd * 13f, hy + 25f, -1f), 4.5f, hair) }
        Race.ANGEL -> parts += Ring(V3(0f, hy + 22f, 0f), 9f, Color(0xFFFFD54F))
        else -> Unit
    }
    if (cls == CharClass.MAGE) {
        ell(V3(0f, hy + 12f, 0f), V3(22f, 2.5f, 21f), lerp(cloth, Color.Black, 0.2f), strong = true)
        cone(V3(0f, hy + 13f, 0f), V3(4f, hy + 34f, -6f), 10f, cloth)
    }

    // ---------- Proyeksi & urutan kedalaman ----------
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
        }
    }
    // Cangkang rambut: di belakang saat wajah menghadap kamera, di depan saat membelakangi
    shell.depth = if (cy >= 0f) -999f else 999f
    parts.sortBy { it.depth }

    val line = 0.5f * s
    val strongStroke = Stroke(width = line)
    val softStroke = Stroke(width = line * 0.8f)
    parts.forEach { p ->
        val stroke = if (p.strong || p is Tube) strongStroke else softStroke
        val outline = if (p.strong) Outline else OutlineSoft
        when (p) {
            is Ell -> {
                val rr = max(p.rx, p.ry) * 1.15f
                val brush = Brush.radialGradient(
                    0f to lerp(p.col, Color.White, 0.28f),
                    0.42f to p.col,
                    0.78f to lerp(p.col, Color(0xFF3A2030), 0.25f),
                    1f to lerp(p.col, Color(0xFF200A18), 0.45f),
                    center = Offset(p.q.x - p.rx * 0.35f, p.q.y - p.ry * 0.45f),
                    radius = rr.coerceAtLeast(0.01f),
                )
                val tl = Offset(p.q.x - p.rx, p.q.y - p.ry)
                val sz = Size(p.rx * 2f, p.ry * 2f)
                drawOval(brush, topLeft = tl, size = sz)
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
                val path = Path().apply {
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
                val brush = if (start == end) Brush.linearGradient(listOf(p.col, p.col)) else Brush.linearGradient(
                    colors = if (lit) listOf(c1, p.col, c3) else listOf(c3, p.col, c1),
                    start = start,
                    end = end,
                )
                drawPath(path, brush)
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
                val brush = Brush.horizontalGradient(
                    listOf(lerp(p.col, Color.White, 0.22f), p.col, lerp(p.col, Color(0xFF2A1020), 0.35f)),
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
        }
    }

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
        val ew = ry * 0.23f * k
        val eh = ry * when (es) {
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
            val tilt = when (es) {
                EyeStyle.SHARP, EyeStyle.CAT -> 0.35f
                EyeStyle.SLEEPY -> -0.15f
                EyeStyle.ROUND -> 0f
            }
            val lid = Path().apply {
                moveTo(ex - ew * 1.1f, ey - eh * 0.45f + tilt * eh * side)
                quadraticTo(ex, ey - eh * 1.25f, ex + ew * 1.1f, ey - eh * 0.45f - tilt * eh * side)
            }
            drawPath(lid, lineCol, style = Stroke(width = 1.1f * s, cap = StrokeCap.Round))
            if (look.gender == Gender.FEMALE) drawLine(lineCol, Offset(ex + side * ew * 1.05f, ey - eh * 0.5f), Offset(ex + side * ew * 1.5f, ey - eh * 0.85f), strokeWidth = 0.5f * s, cap = StrokeCap.Round)
            if (es == EyeStyle.SLEEPY) drawLine(lineCol.copy(alpha = 0.5f), Offset(ex - ew, ey - eh * 0.2f), Offset(ex + ew, ey - eh * 0.2f), strokeWidth = 0.4f * s)
        }
        val bt = when (expr) {
            Expression.ANGRY -> 0.45f
            Expression.SAD -> -0.45f
            else -> 0f
        }
        val browY = ey - eh * 1.65f
        drawLine(
            hairD,
            Offset(ex - ew, browY + (if (lx < 0f) -bt else bt) * eh),
            Offset(ex + ew, browY + (if (lx < 0f) bt else -bt) * eh),
            strokeWidth = 0.7f * s, cap = StrokeCap.Round,
        )
    }
    listOf(-0.55f, 0.55f).forEach { lx ->
        val nz = sqrt(1f - lx * lx) * fz - lx * sx
        if (nz > 0.1f) drawOval(Color(0x40FF7878), topLeft = Offset(fx(lx) - ry * 0.12f * nz, cyy + ry * 0.36f), size = Size(ry * 0.24f * nz, ry * 0.12f))
    }
    val mx = fx(0f)
    val my = cyy + ry * 0.55f
    val mw = ry * 0.09f * fz
    val mouth = Color(0xFF8A3A3A)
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
