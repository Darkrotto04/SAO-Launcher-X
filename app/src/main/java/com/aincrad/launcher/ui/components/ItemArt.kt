package com.aincrad.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.ItemDef
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ilustrasi unik per item (digambar prosedural): bentuk dari jenis item (pedang, belati, rapier, staff,
 * busur, helm, tudung, mahkota, zirah, perisai, cincin, kalung, anting, sepatu…), warna dari material/nama,
 * ornamen dari kualitas, dan variasi kecil dari id item sehingga tiap item tampak berbeda.
 */
@Composable
fun ItemArt(item: ItemDef, modifier: Modifier = Modifier) {
    val spec = remember(item.id) { ArtSpec.of(item) }
    Canvas(modifier) {
        val k = size.minDimension / 100f
        withTransform({
            translate((size.width - 100f * k) / 2f, (size.height - 100f * k) / 2f)
            scale(k, k, pivot = Offset.Zero)
        }) { drawItemArt(spec) }
    }
}

enum class ArtKind {
    SWORD, BROADSWORD, RAPIER, DAGGER, KATANA, STAFF, ROD, BOW,
    HELM, HOOD, CIRCLET, CROWN, HAT,
    PLATE, LEATHER, CHAIN, ROBE, COAT,
    BUCKLER, KITE, TOWER,
    RING, AMULET, EARRING, BRACELET,
    BOOTS, GREAVES, WINGED_BOOTS,
}

class ArtSpec(
    val kind: ArtKind,
    val metal: Color,
    val accent: Color,
    val gem: Color,
    val ornament: Int,
    val seed: Int,
    val element: Color?,
) {
    fun v(i: Int, range: Float): Float = (((seed shr (i * 3)) and 15) / 15f - 0.5f) * range

    companion object {
        fun of(item: ItemDef): ArtSpec {
            val id = item.id.lowercase()
            val n = item.name.lowercase()
            fun has(vararg w: String) = w.any { it in id || it in n }
            val kind = when (item.slot) {
                EquipSlot.WEAPON -> when {
                    has("bow") -> ArtKind.BOW
                    has("rod", "wand", "scepter") -> ArtKind.ROD
                    has("staff") -> ArtKind.STAFF
                    has("dagger", "knife") -> ArtKind.DAGGER
                    has("rapier") -> ArtKind.RAPIER
                    has("knight", "great", "claymore") -> ArtKind.BROADSWORD
                    has("dusk", "katana", "edge") -> ArtKind.KATANA
                    else -> ArtKind.SWORD
                }
                EquipSlot.HEAD -> when {
                    has("hood") -> ArtKind.HOOD
                    has("circlet", "tiara") -> ArtKind.CIRCLET
                    has("crown") -> ArtKind.CROWN
                    has("hat") -> ArtKind.HAT
                    else -> ArtKind.HELM
                }
                EquipSlot.ARMOR -> when {
                    has("leather") -> ArtKind.LEATHER
                    has("chain") -> ArtKind.CHAIN
                    has("robe") -> ArtKind.ROBE
                    has("coat") -> ArtKind.COAT
                    else -> ArtKind.PLATE
                }
                EquipSlot.SHIELD -> when {
                    has("buckler") -> ArtKind.BUCKLER
                    has("aegis", "tower") -> ArtKind.TOWER
                    else -> ArtKind.KITE
                }
                EquipSlot.PAULDRON -> ArtKind.PLATE
                EquipSlot.GLOVES -> ArtKind.GREAVES
                EquipSlot.EARRING -> ArtKind.EARRING
                EquipSlot.RING, EquipSlot.RING2 -> ArtKind.RING
                EquipSlot.WINGS -> ArtKind.WINGED_BOOTS
                EquipSlot.ACCESSORY -> when {
                    has("pendant", "amulet", "necklace", "kalung") -> ArtKind.AMULET
                    has("earring", "anting") -> ArtKind.EARRING
                    has("bracelet", "gelang") -> ArtKind.BRACELET
                    else -> ArtKind.RING
                }
                EquipSlot.BOOTS -> when {
                    has("wind", "phoenix", "wing") -> ArtKind.WINGED_BOOTS
                    has("greave") -> ArtKind.GREAVES
                    else -> ArtKind.BOOTS
                }
            }
            val metal = when {
                has("crystal") -> Color(0xFF9BE7FF)
                has("dusk", "midnight", "shadow") -> Color(0xFF5B4B7A)
                has("lumina", "seraph", "celestial", "star", "holy") -> Color(0xFFFFF0B8)
                has("dragon", "phoenix", "ruby") -> Color(0xFFE0594A)
                has("adamant") -> Color(0xFF8E7CC3)
                has("mithril") -> Color(0xFFB9E3F5)
                has("steel", "knight", "aegis") -> Color(0xFFD7DEE4)
                has("silver") -> Color(0xFFE3E6EA)
                has("iron", "chain") -> Color(0xFFA2AAB3)
                has("bronze") -> Color(0xFFCD8B4A)
                has("oak", "leather", "hunter", "travel", "cloth") -> Color(0xFF9A6B43)
                has("sage", "mystic") -> Color(0xFF7CCFA6)
                has("storm", "wind") -> Color(0xFF7FD6C8)
                else -> Color(0xFFB8C0C8)
            }
            val element = when {
                has("crystal", "frost", "ice") -> Color(0xFF7DF9FF)
                has("flame", "fire", "ember", "phoenix", "ruby", "dragon") -> Color(0xFFFF7043)
                has("storm", "thunder") -> Color(0xFFFFEE58)
                has("dusk", "midnight", "shadow") -> Color(0xFFB388FF)
                has("lumina", "seraph", "celestial", "star", "holy") -> Color(0xFFFFF59D)
                has("wind") -> Color(0xFFA5D6A7)
                else -> null
            }
            val rare = item.rarity.ordinal
            val gem = element ?: item.rarity.color()
            val accent = when {
                rare >= 4 -> Color(0xFFFFD54F)
                rare >= 2 -> Color(0xFFE0C068)
                else -> lerp(metal, Color(0xFF6D4C41), 0.4f)
            }
            return ArtSpec(kind, metal, accent, gem, rare, item.id.hashCode(), element)
        }
    }
}

private val Ink = Color(0xFF1B1418)

private fun DrawScope.outlined(p: Path, fill: Brush, w: Float = 2.2f) {
    drawPath(p, fill)
    drawPath(p, Ink, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun shade(c: Color, k: Float) = if (k >= 0f) lerp(c, Color.White, k) else lerp(c, Color.Black, -k)

private fun DrawScope.gemAt(c: Offset, r: Float, col: Color) {
    drawCircle(Brush.radialGradient(listOf(shade(col, 0.6f), col, shade(col, -0.45f)), center = c - Offset(r * 0.3f, r * 0.3f), radius = r * 1.4f), r, c)
    drawCircle(Ink, r, c, style = Stroke(1.4f))
    drawCircle(Color.White.copy(alpha = 0.8f), r * 0.28f, c - Offset(r * 0.35f, r * 0.35f))
}

private fun DrawScope.aura(spec: ArtSpec) {
    if (spec.ornament < 2 && spec.element == null) return
    val col = spec.element ?: spec.gem
    val a = 0.18f + spec.ornament * 0.06f
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = a), Color.Transparent), center = Offset(50f, 50f), radius = 52f), 52f, Offset(50f, 50f))
    if (spec.ornament >= 4) for (i in 0 until 6) {
        val ang = i * PI.toFloat() / 3f + spec.seed % 7
        val p = Offset(50f + cos(ang) * 40f, 50f + sin(ang) * 40f)
        drawCircle(Color.White.copy(alpha = 0.7f), 1.6f, p)
        drawCircle(col.copy(alpha = 0.5f), 3.5f, p)
    }
}

fun DrawScope.drawItemArt(spec: ArtSpec) {
    aura(spec)
    when (spec.kind) {
        ArtKind.SWORD, ArtKind.BROADSWORD, ArtKind.RAPIER, ArtKind.DAGGER, ArtKind.KATANA -> blade(spec)
        ArtKind.STAFF, ArtKind.ROD -> staff(spec)
        ArtKind.BOW -> bow(spec)
        ArtKind.HELM, ArtKind.HOOD, ArtKind.CIRCLET, ArtKind.CROWN, ArtKind.HAT -> head(spec)
        ArtKind.PLATE, ArtKind.LEATHER, ArtKind.CHAIN, ArtKind.ROBE, ArtKind.COAT -> armor(spec)
        ArtKind.BUCKLER, ArtKind.KITE, ArtKind.TOWER -> shield(spec)
        ArtKind.RING, ArtKind.AMULET, ArtKind.EARRING, ArtKind.BRACELET -> jewel(spec)
        ArtKind.BOOTS, ArtKind.GREAVES, ArtKind.WINGED_BOOTS -> boots(spec)
    }
}

// ---------------------------------------------------------------- senjata

private fun DrawScope.blade(s: ArtSpec) {
    val (len, w) = when (s.kind) {
        ArtKind.DAGGER -> 38f to 9f
        ArtKind.RAPIER -> 66f to 4.5f
        ArtKind.BROADSWORD -> 60f to 13f
        ArtKind.KATANA -> 64f to 7f
        else -> 58f + s.v(0, 6f) to 9f + s.v(1, 3f)
    }
    rotate(45f, Offset(50f, 50f)) {
        val tipY = 50f - len * 0.62f
        val baseY = tipY + len
        val cx = 50f
        // Bilah
        val curve = if (s.kind == ArtKind.KATANA) 7f else 0f
        val bladeP = Path().apply {
            moveTo(cx - w / 2f, baseY)
            quadraticTo(cx - w / 2f + curve, (baseY + tipY) / 2f, cx - w * 0.15f + curve, tipY + w)
            lineTo(cx + curve * 0.6f, tipY)
            lineTo(cx + w * 0.5f + curve, tipY + w * 1.2f)
            quadraticTo(cx + w / 2f + curve, (baseY + tipY) / 2f, cx + w / 2f, baseY)
            close()
        }
        outlined(bladeP, Brush.horizontalGradient(listOf(shade(s.metal, 0.55f), s.metal, shade(s.metal, -0.35f)), startX = cx - w / 2f, endX = cx + w / 2f))
        // Alur darah / ukiran
        if (s.kind != ArtKind.RAPIER) drawLine(shade(s.metal, -0.3f), Offset(cx + curve * 0.4f, baseY - 3f), Offset(cx + curve * 0.7f, tipY + w * 2f), strokeWidth = w * 0.18f, cap = StrokeCap.Round)
        if (s.element != null) drawLine(s.element.copy(alpha = 0.85f), Offset(cx - w * 0.2f, baseY - 6f), Offset(cx + curve * 0.5f, tipY + w * 2.5f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(cx - w * 0.38f, baseY - 2f), Offset(cx - w * 0.1f + curve, tipY + w * 1.4f), strokeWidth = 1.2f)
        // Pelindung tangan
        val gw = when (s.kind) { ArtKind.DAGGER -> 18f; ArtKind.RAPIER -> 16f; ArtKind.KATANA -> 10f; else -> 24f + s.ornament * 2f }
        if (s.kind == ArtKind.KATANA) {
            outlined(Path().apply { addOval(Rect(cx - gw / 2f, baseY - 3f, cx + gw / 2f, baseY + 4f)) }, Brush.linearGradient(listOf(shade(s.accent, 0.3f), s.accent)))
        } else {
            val guard = Path().apply {
                moveTo(cx - gw / 2f, baseY)
                if (s.ornament >= 3) { quadraticTo(cx - gw / 2f - 4f, baseY - 8f, cx - gw / 2f + 3f, baseY - 10f) } // sayap
                lineTo(cx - 3f, baseY - 2f); lineTo(cx + 3f, baseY - 2f)
                if (s.ornament >= 3) { lineTo(cx + gw / 2f - 3f, baseY - 10f); quadraticTo(cx + gw / 2f + 4f, baseY - 8f, cx + gw / 2f, baseY) }
                lineTo(cx + gw / 2f, baseY)
                lineTo(cx + gw / 2f - 2f, baseY + 4f); lineTo(cx - gw / 2f + 2f, baseY + 4f); close()
            }
            outlined(guard, Brush.verticalGradient(listOf(shade(s.accent, 0.35f), s.accent, shade(s.accent, -0.3f)), startY = baseY - 10f, endY = baseY + 4f))
            if (s.ornament >= 1) { drawCircle(shade(s.accent, -0.2f), 2.2f, Offset(cx - gw / 2f, baseY + 1.5f)); drawCircle(shade(s.accent, -0.2f), 2.2f, Offset(cx + gw / 2f, baseY + 1.5f)) }
            if (s.kind == ArtKind.RAPIER) drawArc(s.accent, 0f, 180f, false, topLeft = Offset(cx - 9f, baseY - 2f), size = Size(18f, 16f), style = Stroke(2.2f))
        }
        // Gagang berbalut
        val gripL = if (s.kind == ArtKind.DAGGER) 11f else if (s.kind == ArtKind.KATANA) 20f else 15f
        val grip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(cx - 3.2f, baseY + 4f, cx + 3.2f, baseY + 4f + gripL, CornerRadius(2f))) }
        val wrap = if (s.kind == ArtKind.KATANA) Color(0xFF263238) else Color(0xFF5D3A22)
        outlined(grip, Brush.horizontalGradient(listOf(shade(wrap, 0.3f), wrap, shade(wrap, -0.4f)), startX = cx - 3f, endX = cx + 3f), 1.6f)
        var y = baseY + 6f
        while (y < baseY + 3f + gripL) { drawLine(shade(wrap, -0.5f), Offset(cx - 3f, y), Offset(cx + 3f, y + 2f), strokeWidth = 1f); y += 3f }
        // Pomel
        if (s.ornament >= 2) gemAt(Offset(cx, baseY + 7f + gripL), 3.6f, s.gem)
        else drawCircle(shade(s.accent, -0.1f), 3.2f, Offset(cx, baseY + 7f + gripL))
        if (s.ornament >= 2 && s.kind != ArtKind.KATANA) gemAt(Offset(cx, baseY), 2.6f, s.gem)
    }
}

private fun DrawScope.staff(s: ArtSpec) {
    val wood = if (s.kind == ArtKind.ROD) shade(s.metal, -0.1f) else Color(0xFF8D6E4A)
    rotate(20f, Offset(50f, 50f)) {
        val shaft = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(47.5f, 30f, 52.5f, 96f, CornerRadius(2.5f))) }
        outlined(shaft, Brush.horizontalGradient(listOf(shade(wood, 0.3f), wood, shade(wood, -0.4f)), startX = 47f, endX = 53f), 1.6f)
        // Lilitan & cincin logam
        listOf(50f, 66f, 82f).forEach { y -> drawRect(s.accent, Offset(47f, y), Size(6f, 2.4f)); drawRect(Ink, Offset(47f, y), Size(6f, 2.4f), style = Stroke(0.8f)) }
        // Kepala: cakar memegang orb
        val orbC = Offset(50f, 19f)
        val prongs = 2 + s.ornament.coerceAtMost(3)
        for (i in 0 until prongs) {
            val t = if (prongs == 1) 0f else i / (prongs - 1f) - 0.5f
            val p = Path().apply { moveTo(50f + t * 4f, 31f); quadraticTo(50f + t * 26f, 22f, 50f + t * 14f, 8f + kotlin.math.abs(t) * 6f) }
            drawPath(p, Ink, style = Stroke(4.4f, cap = StrokeCap.Round))
            drawPath(p, s.accent, style = Stroke(2.6f, cap = StrokeCap.Round))
        }
        drawCircle(Brush.radialGradient(listOf(s.gem.copy(alpha = 0.5f), Color.Transparent), center = orbC, radius = 22f), 22f, orbC)
        gemAt(orbC, 8.5f + s.ornament * 0.4f, s.gem)
        if (s.kind == ArtKind.ROD) for (i in 0 until 4) {
            val a = i * PI.toFloat() / 2f + 0.5f
            drawLine(s.gem.copy(alpha = 0.8f), orbC + Offset(cos(a) * 11f, sin(a) * 11f), orbC + Offset(cos(a) * 16f, sin(a) * 16f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.bow(s: ArtSpec) {
    val wood = if (s.element != null) shade(s.metal, -0.15f) else Color(0xFF8D5A34)
    val limb = Path().apply { moveTo(30f, 10f); quadraticTo(78f + s.v(2, 6f), 50f, 30f, 90f) }
    drawPath(limb, Ink, style = Stroke(9f, cap = StrokeCap.Round))
    drawPath(limb, Brush.horizontalGradient(listOf(shade(wood, 0.35f), wood, shade(wood, -0.3f)), startX = 30f, endX = 70f), style = Stroke(6f, cap = StrokeCap.Round))
    drawLine(Color(0xFFEDE7DA), Offset(30f, 10f), Offset(30f, 90f), strokeWidth = 1.2f)
    // Pegangan
    drawRoundRect(Color(0xFF4E342E), Offset(50f, 42f), Size(6f, 16f), CornerRadius(2f))
    drawRoundRect(Ink, Offset(50f, 42f), Size(6f, 16f), CornerRadius(2f), style = Stroke(1.2f))
    // Ujung busur berhias
    listOf(Offset(30f, 10f), Offset(30f, 90f)).forEach { p ->
        if (s.ornament >= 2) gemAt(p, 3f, s.gem) else drawCircle(s.accent, 2.6f, p)
    }
    if (s.ornament >= 3) { // bilah sayap di lengan busur
        listOf(25f, 75f).forEach { y -> drawPath(Path().apply { moveTo(48f, y); lineTo(62f, y - 6f); lineTo(56f, y + 4f); close() }, s.accent) }
    }
    // Anak panah terpasang
    drawLine(Color(0xFF6D4C41), Offset(31f, 50f), Offset(88f, 50f), strokeWidth = 2f)
    drawPath(Path().apply { moveTo(94f, 50f); lineTo(86f, 46f); lineTo(86f, 54f); close() }, shade(s.metal, 0.2f))
    drawPath(Path().apply { moveTo(33f, 50f); lineTo(39f, 45f); lineTo(42f, 50f); lineTo(39f, 55f); close() }, s.element ?: Color(0xFFE57373))
}

// ---------------------------------------------------------------- kepala

private fun DrawScope.head(s: ArtSpec) {
    when (s.kind) {
        ArtKind.HOOD -> {
            val cloth = if (s.element != null) shade(s.element, -0.3f) else Color(0xFF6D5843)
            val hood = Path().apply { moveTo(50f, 12f); cubicTo(82f, 14f, 86f, 60f, 78f, 86f); lineTo(22f, 86f); cubicTo(14f, 60f, 18f, 14f, 50f, 12f); close() }
            outlined(hood, Brush.linearGradient(listOf(shade(cloth, 0.3f), cloth, shade(cloth, -0.35f)), start = Offset(20f, 10f), end = Offset(80f, 90f)))
            val face = Path().apply { moveTo(50f, 30f); cubicTo(68f, 32f, 70f, 64f, 62f, 80f); lineTo(38f, 80f); cubicTo(30f, 64f, 32f, 32f, 50f, 30f); close() }
            drawPath(face, Color(0xFF241A16))
            drawLine(s.accent, Offset(24f, 84f), Offset(76f, 84f), strokeWidth = 3f)
            if (s.ornament >= 1) gemAt(Offset(50f, 86f), 3f, s.gem)
        }
        ArtKind.CIRCLET -> {
            drawOval(Ink, Offset(16f, 40f), Size(68f, 34f), style = Stroke(9f))
            drawOval(Brush.horizontalGradient(listOf(shade(s.accent, 0.4f), s.accent, shade(s.accent, -0.3f))), Offset(16f, 40f), Size(68f, 34f), style = Stroke(6f))
            drawPath(Path().apply { moveTo(40f, 44f); lineTo(50f, 26f); lineTo(60f, 44f); close() }, s.accent)
            gemAt(Offset(50f, 40f), 6f, s.gem)
            if (s.ornament >= 2) { gemAt(Offset(28f, 46f), 3f, s.gem); gemAt(Offset(72f, 46f), 3f, s.gem) }
        }
        ArtKind.CROWN -> {
            val gold = Color(0xFFF2C14E)
            val crown = Path().apply {
                moveTo(18f, 76f); lineTo(18f, 40f); lineTo(32f, 56f); lineTo(42f, 28f); lineTo(50f, 50f); lineTo(58f, 28f); lineTo(68f, 56f); lineTo(82f, 40f); lineTo(82f, 76f); close()
            }
            outlined(crown, Brush.verticalGradient(listOf(shade(gold, 0.45f), gold, shade(gold, -0.35f)), startY = 28f, endY = 76f))
            drawRect(shade(s.metal, -0.2f), Offset(18f, 68f), Size(64f, 8f))
            listOf(30f, 50f, 70f).forEachIndexed { i, x -> gemAt(Offset(x, 72f), if (i == 1) 4.5f else 3f, if (i == 1) s.gem else Color(0xFF66BB6A)) }
            listOf(18f to 40f, 42f to 28f, 58f to 28f, 82f to 40f).forEach { (x, y) -> drawCircle(shade(gold, 0.5f), 3f, Offset(x, y)) }
        }
        ArtKind.HAT -> {
            val c = shade(s.metal, -0.3f)
            outlined(Path().apply { moveTo(12f, 74f); quadraticTo(50f, 60f, 88f, 74f); quadraticTo(50f, 86f, 12f, 74f); close() }, Brush.linearGradient(listOf(c, shade(c, -0.3f))))
            outlined(Path().apply { moveTo(32f, 70f); lineTo(60f, 10f); lineTo(70f, 70f); close() }, Brush.linearGradient(listOf(shade(c, 0.3f), c)))
            drawLine(s.accent, Offset(32f, 68f), Offset(70f, 68f), strokeWidth = 4f)
        }
        else -> { // helm baja
            val dome = Path().apply { moveTo(20f, 70f); cubicTo(18f, 20f, 82f, 20f, 80f, 70f); lineTo(74f, 86f); lineTo(26f, 86f); close() }
            outlined(dome, Brush.radialGradient(listOf(shade(s.metal, 0.6f), s.metal, shade(s.metal, -0.45f)), center = Offset(40f, 36f), radius = 60f))
            // Visor & celah mata
            drawRoundRect(shade(s.metal, -0.3f), Offset(26f, 50f), Size(48f, 14f), CornerRadius(4f))
            drawRect(Color(0xFF111111), Offset(30f, 54f), Size(17f, 4f)); drawRect(Color(0xFF111111), Offset(53f, 54f), Size(17f, 4f))
            drawLine(shade(s.metal, -0.4f), Offset(50f, 22f), Offset(50f, 86f), strokeWidth = 2f)
            // Paku keling
            for (i in 0..4) drawCircle(shade(s.metal, 0.4f), 1.4f, Offset(24f + i * 13f, 70f + (if (i % 2 == 0) 0f else 1f)))
            // Jambul / tanduk menurut kualitas
            if (s.ornament >= 2) {
                val plume = s.element ?: Color(0xFFC62828)
                outlined(Path().apply { moveTo(50f, 22f); cubicTo(60f, 4f, 84f, 6f, 90f, 18f); cubicTo(76f, 14f, 64f, 18f, 54f, 26f); close() }, Brush.linearGradient(listOf(shade(plume, 0.3f), plume)))
            }
            if (s.ornament >= 4) listOf(-1f, 1f).forEach { d ->
                outlined(Path().apply { moveTo(50f + d * 24f, 40f); quadraticTo(50f + d * 40f, 28f, 50f + d * 36f, 10f); quadraticTo(50f + d * 30f, 26f, 50f + d * 20f, 34f); close() }, Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFFBCAAA4))))
            }
            if (s.ornament >= 3) gemAt(Offset(50f, 42f), 3.6f, s.gem)
        }
    }
}

// ---------------------------------------------------------------- zirah

private fun DrawScope.armor(s: ArtSpec) {
    val base = when (s.kind) {
        ArtKind.LEATHER -> Color(0xFF8D5A34)
        ArtKind.ROBE, ArtKind.COAT -> if (s.element != null) shade(s.element, -0.45f) else Color(0xFF3F4A6B)
        else -> s.metal
    }
    val body = Path().apply {
        moveTo(30f, 18f); lineTo(42f, 14f); quadraticTo(50f, 22f, 58f, 14f); lineTo(70f, 18f)
        lineTo(88f, 30f); lineTo(80f, 50f); lineTo(72f, 44f)
        lineTo(72f, if (s.kind == ArtKind.ROBE || s.kind == ArtKind.COAT) 94f else 82f)
        lineTo(28f, if (s.kind == ArtKind.ROBE || s.kind == ArtKind.COAT) 94f else 82f)
        lineTo(28f, 44f); lineTo(20f, 50f); lineTo(12f, 30f); close()
    }
    outlined(body, Brush.linearGradient(listOf(shade(base, 0.45f), base, shade(base, -0.4f)), start = Offset(20f, 14f), end = Offset(80f, 90f)))
    when (s.kind) {
        ArtKind.CHAIN -> {
            var y = 24f
            while (y < 80f) { var x = 30f + (if ((y / 5).toInt() % 2 == 0) 0f else 2.5f); while (x < 70f) { drawCircle(shade(base, -0.35f), 1.6f, Offset(x, y), style = Stroke(0.9f)); x += 5f }; y += 4f }
        }
        ArtKind.LEATHER -> {
            drawLine(Color(0xFF4E342E), Offset(30f, 20f), Offset(70f, 70f), strokeWidth = 4f)
            drawRect(Color(0xFF4E342E), Offset(28f, 62f), Size(44f, 6f))
            drawRect(Color(0xFFE0C068), Offset(46f, 61f), Size(8f, 8f), style = Stroke(1.6f))
            for (i in 0..4) drawCircle(Color(0xFF3E2723), 0.9f, Offset(40f + i * 5f, 30f + i * 3f))
        }
        ArtKind.ROBE, ArtKind.COAT -> {
            drawLine(s.accent, Offset(50f, 22f), Offset(50f, 94f), strokeWidth = 3f)
            drawLine(s.accent, Offset(28f, 92f), Offset(72f, 92f), strokeWidth = 3f)
            drawRect(shade(base, -0.3f), Offset(28f, 56f), Size(44f, 5f))
            if (s.ornament >= 1) gemAt(Offset(50f, 58f), 3.6f, s.gem)
            if (s.ornament >= 3) for (i in 0..2) drawCircle(s.accent, 1.6f, Offset(50f, 30f + i * 8f))
        }
        else -> { // plat baja: lempeng dada, garis otot, paldron
            drawPath(Path().apply { moveTo(34f, 26f); quadraticTo(50f, 46f, 66f, 26f) }, shade(base, -0.35f), style = Stroke(1.6f))
            drawLine(shade(base, -0.35f), Offset(50f, 30f), Offset(50f, 70f), strokeWidth = 1.4f)
            for (i in 0..2) drawLine(shade(base, -0.3f), Offset(30f, 64f + i * 6f), Offset(70f, 64f + i * 6f), strokeWidth = 1.4f)
            listOf(14f to 24f, 70f to 24f).forEach { (x, y) -> drawOval(Brush.radialGradient(listOf(shade(base, 0.5f), shade(base, -0.3f)), center = Offset(x + 8f, y + 4f), radius = 14f), Offset(x, y), Size(18f, 14f)) }
            if (s.ornament >= 2) gemAt(Offset(50f, 44f), 4.2f, s.gem)
            if (s.ornament >= 4) { // sayap emblem (seraph)
                listOf(-1f, 1f).forEach { d -> drawPath(Path().apply { moveTo(50f, 44f); quadraticTo(50f + d * 14f, 34f, 50f + d * 18f, 40f); quadraticTo(50f + d * 12f, 42f, 50f, 48f) }, Color(0xFFFFF8E1)) }
            }
        }
    }
}

// ---------------------------------------------------------------- perisai

private fun DrawScope.shield(s: ArtSpec) {
    when (s.kind) {
        ArtKind.BUCKLER -> {
            drawCircle(Brush.radialGradient(listOf(shade(s.metal, 0.5f), s.metal, shade(s.metal, -0.45f)), center = Offset(42f, 42f), radius = 50f), 38f, Offset(50f, 50f))
            drawCircle(Ink, 38f, Offset(50f, 50f), style = Stroke(2.2f))
            drawCircle(shade(s.metal, -0.3f), 30f, Offset(50f, 50f), style = Stroke(2f))
            for (i in 0 until 8) { val a = i * PI.toFloat() / 4f; drawCircle(shade(s.metal, 0.4f), 1.8f, Offset(50f + cos(a) * 34f, 50f + sin(a) * 34f)) }
            drawCircle(Brush.radialGradient(listOf(Color.White, s.accent, shade(s.accent, -0.4f)), center = Offset(46f, 46f), radius = 14f), 10f, Offset(50f, 50f))
            drawCircle(Ink, 10f, Offset(50f, 50f), style = Stroke(1.6f))
        }
        else -> {
            val tower = s.kind == ArtKind.TOWER
            val p = Path().apply {
                if (tower) { moveTo(18f, 10f); lineTo(82f, 10f); lineTo(82f, 64f); quadraticTo(80f, 84f, 50f, 94f); quadraticTo(20f, 84f, 18f, 64f); close() }
                else { moveTo(20f, 12f); quadraticTo(50f, 6f, 80f, 12f); lineTo(80f, 46f); quadraticTo(76f, 78f, 50f, 94f); quadraticTo(24f, 78f, 20f, 46f); close() }
            }
            val face = if (tower) Color(0xFF1E3A6E) else if (s.ornament >= 2) Color(0xFF8E1B1B) else Color(0xFF2E5A8C)
            outlined(p, Brush.linearGradient(listOf(shade(face, 0.3f), face, shade(face, -0.4f)), start = Offset(20f, 10f), end = Offset(80f, 94f)))
            // Bingkai logam
            drawPath(p, s.metal, style = Stroke(4.5f))
            drawPath(p, Ink, style = Stroke(1.2f))
            // Lambang: salib, matahari, atau naga menurut seed
            when ((s.seed and 3)) {
                0 -> { drawRect(s.accent, Offset(46f, 22f), Size(8f, 56f)); drawRect(s.accent, Offset(30f, 38f), Size(40f, 8f)) }
                1 -> { for (i in 0 until 12) { val a = i * PI.toFloat() / 6f; drawLine(s.accent, Offset(50f, 48f), Offset(50f + cos(a) * 20f, 48f + sin(a) * 20f), strokeWidth = 2.6f) }; drawCircle(s.accent, 9f, Offset(50f, 48f)) }
                2 -> drawPath(Path().apply { moveTo(50f, 22f); lineTo(64f, 46f); lineTo(50f, 76f); lineTo(36f, 46f); close() }, s.accent)
                else -> { drawCircle(s.accent, 14f, Offset(50f, 46f), style = Stroke(4f)); drawLine(s.accent, Offset(50f, 26f), Offset(50f, 74f), strokeWidth = 4f) }
            }
            if (s.ornament >= 2) gemAt(Offset(50f, 46f), 5f, s.gem)
            if (tower && s.ornament >= 3) listOf(-1f, 1f).forEach { d -> drawPath(Path().apply { moveTo(50f + d * 30f, 12f); quadraticTo(50f + d * 44f, 4f, 50f + d * 40f, 28f); close() }, Color(0xFFFFF8E1)) }
        }
    }
}

// ---------------------------------------------------------------- perhiasan

private fun DrawScope.jewel(s: ArtSpec) {
    val band = if (s.ornament >= 3 || s.metal == Color(0xFFFFF0B8)) Color(0xFFF2C14E) else s.metal
    val bandBrush = Brush.linearGradient(listOf(shade(band, 0.55f), band, shade(band, -0.4f)), start = Offset(20f, 30f), end = Offset(80f, 90f))
    when (s.kind) {
        ArtKind.AMULET -> {
            val chain = Path().apply { moveTo(16f, 8f); quadraticTo(50f, 70f, 84f, 8f) }
            drawPath(chain, Ink, style = Stroke(3.6f))
            drawPath(chain, band, style = Stroke(2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 1.5f))))
            val pend = Path().apply { moveTo(50f, 44f); lineTo(66f, 62f); lineTo(50f, 92f); lineTo(34f, 62f); close() }
            outlined(pend, bandBrush)
            gemAt(Offset(50f, 66f), 9f, s.gem)
            if (s.ornament >= 2) listOf(-1f, 1f).forEach { d -> drawCircle(s.gem, 2.4f, Offset(50f + d * 12f, 58f)) }
        }
        ArtKind.EARRING -> {
            listOf(34f, 66f).forEach { x ->
                drawArc(band, 180f, 220f, false, topLeft = Offset(x - 8f, 16f), size = Size(16f, 18f), style = Stroke(3f))
                drawLine(band, Offset(x, 34f), Offset(x, 48f), strokeWidth = 2f)
                val drop = Path().apply { moveTo(x, 46f); cubicTo(x + 12f, 62f, x + 8f, 80f, x, 80f); cubicTo(x - 8f, 80f, x - 12f, 62f, x, 46f); close() }
                outlined(drop, Brush.radialGradient(listOf(shade(s.gem, 0.6f), s.gem, shade(s.gem, -0.4f)), center = Offset(x - 3f, 60f), radius = 22f))
            }
        }
        ArtKind.BRACELET -> {
            drawOval(Ink, Offset(14f, 30f), Size(72f, 44f), style = Stroke(13f))
            drawOval(bandBrush, Offset(14f, 30f), Size(72f, 44f), style = Stroke(10f))
            for (i in 0 until 5) gemAt(Offset(26f + i * 12f, 72f - kotlin.math.abs(i - 2) * 3f), 3f, s.gem)
        }
        else -> { // cincin
            drawOval(Ink, Offset(22f, 40f), Size(56f, 44f), style = Stroke(12f))
            drawOval(bandBrush, Offset(22f, 40f), Size(56f, 44f), style = Stroke(8.5f))
            drawArc(Color.White.copy(alpha = 0.7f), 200f, 60f, false, topLeft = Offset(24f, 42f), size = Size(52f, 40f), style = Stroke(1.6f))
            // Dudukan permata
            outlined(Path().apply { moveTo(36f, 42f); lineTo(64f, 42f); lineTo(58f, 32f); lineTo(42f, 32f); close() }, bandBrush, 1.6f)
            val gemR = 10f + s.ornament * 0.8f
            val gemP = Path().apply { moveTo(50f, 30f - gemR * 1.1f); lineTo(50f + gemR, 30f - gemR * 0.3f); lineTo(50f + gemR * 0.6f, 32f); lineTo(50f - gemR * 0.6f, 32f); lineTo(50f - gemR, 30f - gemR * 0.3f); close() }
            outlined(gemP, Brush.linearGradient(listOf(shade(s.gem, 0.6f), s.gem, shade(s.gem, -0.45f)), start = Offset(40f, 14f), end = Offset(60f, 34f)), 1.6f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(50f - gemR * 0.5f, 30f - gemR * 0.5f), Offset(50f, 30f - gemR * 0.9f), strokeWidth = 1.2f)
            if (s.ornament >= 4) for (i in 0 until 4) { val a = -PI.toFloat() / 2f + (i - 1.5f) * 0.6f; drawLine(s.gem.copy(alpha = 0.7f), Offset(50f + cos(a) * (gemR + 4f), 22f + sin(a) * (gemR + 4f)), Offset(50f + cos(a) * (gemR + 10f), 22f + sin(a) * (gemR + 10f)), strokeWidth = 1.4f) }
        }
    }
}

// ---------------------------------------------------------------- sepatu

private fun DrawScope.boots(s: ArtSpec) {
    val leather = when (s.kind) {
        ArtKind.GREAVES -> s.metal
        ArtKind.WINGED_BOOTS -> if (s.element != null) shade(s.element, -0.35f) else Color(0xFF6D4C41)
        else -> Color(0xFF7B5034)
    }
    val boot = Path().apply {
        moveTo(34f, 10f); lineTo(60f, 10f); lineTo(60f, 58f)
        quadraticTo(62f, 66f, 82f, 70f); quadraticTo(92f, 74f, 90f, 86f); lineTo(30f, 86f); lineTo(30f, 60f); close()
    }
    outlined(boot, Brush.linearGradient(listOf(shade(leather, 0.4f), leather, shade(leather, -0.4f)), start = Offset(30f, 10f), end = Offset(90f, 86f)))
    drawRect(shade(leather, -0.55f), Offset(28f, 84f), Size(64f, 6f))
    drawRect(Ink, Offset(28f, 84f), Size(64f, 6f), style = Stroke(1.4f))
    // Lipatan atas & tali
    drawRect(shade(leather, 0.2f), Offset(32f, 10f), Size(30f, 9f))
    drawRect(Ink, Offset(32f, 10f), Size(30f, 9f), style = Stroke(1.4f))
    if (s.kind == ArtKind.GREAVES) {
        for (i in 0..3) drawLine(shade(leather, -0.35f), Offset(30f, 26f + i * 10f), Offset(60f, 26f + i * 10f), strokeWidth = 1.6f)
        drawOval(shade(leather, 0.4f), Offset(34f, 40f), Size(18f, 12f))
    } else for (i in 0..3) drawLine(Color(0xFFE0C068), Offset(40f, 26f + i * 8f), Offset(54f, 30f + i * 8f), strokeWidth = 1.4f)
    drawRect(s.accent, Offset(30f, 58f), Size(32f, 4f))
    if (s.kind == ArtKind.WINGED_BOOTS) {
        val wing = Path().apply { moveTo(34f, 30f); cubicTo(10f, 20f, 4f, 6f, 10f, 2f); cubicTo(16f, 14f, 22f, 16f, 24f, 14f); cubicTo(18f, 22f, 26f, 26f, 34f, 24f); close() }
        outlined(wing, Brush.linearGradient(listOf(Color.White, s.element ?: Color(0xFFFFE082))), 1.4f)
    }
    if (s.ornament >= 2) gemAt(Offset(46f, 60f), 3f, s.gem)
}
