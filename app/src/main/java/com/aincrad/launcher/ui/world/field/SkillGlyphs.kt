package com.aincrad.launcher.ui.world.field

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.aincrad.launcher.domain.model.CharClass

/** Ikon tombol aksi yang umum di game RPG mobile (digambar sendiri, tanpa aset luar). */
enum class SkillGlyph {
    CROSSED_SWORDS, SWORD, SHIELD, DAGGERS, FIRE, ARROW, HOLY, SPIN, HEAL,
    // Ikon khusus per nama skill
    WIND_BLADE, FIREBALL, SNOWFLAKE, STONE_SPIKE, LIGHTNING, HOLY_LANCE, DARK_ROSE,
    FLURRY, RAGE, AEGIS, TAUNT, VANISH, POISON, METEOR, SUMMON, DEADEYE, ARROW_RAIN, SANCTUARY, PALMS,
    SHIELD_BASH, HOLY_LIGHT, DASH,
}

/** Nama ikon (huruf kecil) untuk HUD 3D, sama dengan file godot/assets/icons/<nama>.png. */
fun com.aincrad.launcher.domain.model.ScrollSkill.glyphName(): String = glyph().name.lowercase()

/** Ikon untuk skill gulungan. */
fun com.aincrad.launcher.domain.model.ScrollSkill.glyph(): SkillGlyph = when (this) {
    com.aincrad.launcher.domain.model.ScrollSkill.GALE_BLADE -> SkillGlyph.WIND_BLADE
    com.aincrad.launcher.domain.model.ScrollSkill.FIREBALL -> SkillGlyph.FIREBALL
    com.aincrad.launcher.domain.model.ScrollSkill.FROST_NOVA -> SkillGlyph.SNOWFLAKE
    com.aincrad.launcher.domain.model.ScrollSkill.STONE_SPIKE -> SkillGlyph.STONE_SPIKE
    com.aincrad.launcher.domain.model.ScrollSkill.THUNDER_STRIKE -> SkillGlyph.LIGHTNING
    com.aincrad.launcher.domain.model.ScrollSkill.HOLY_LANCE -> SkillGlyph.HOLY_LANCE
    com.aincrad.launcher.domain.model.ScrollSkill.BLACK_ROSE -> SkillGlyph.DARK_ROSE
    else -> when (effect) {
        com.aincrad.launcher.domain.model.JobEffect.HEAL, com.aincrad.launcher.domain.model.JobEffect.GUARD -> SkillGlyph.HEAL
        com.aincrad.launcher.domain.model.JobEffect.DEF_UP, com.aincrad.launcher.domain.model.JobEffect.TAUNT_DEF -> SkillGlyph.AEGIS
        com.aincrad.launcher.domain.model.JobEffect.ATK_UP, com.aincrad.launcher.domain.model.JobEffect.BLESS -> SkillGlyph.RAGE
        com.aincrad.launcher.domain.model.JobEffect.DASH, com.aincrad.launcher.domain.model.JobEffect.DASH_STUN -> SkillGlyph.DASH
        com.aincrad.launcher.domain.model.JobEffect.POISON -> SkillGlyph.POISON
        com.aincrad.launcher.domain.model.JobEffect.STUN -> SkillGlyph.SHIELD_BASH
        com.aincrad.launcher.domain.model.JobEffect.SUMMON -> SkillGlyph.SUMMON
        else -> when (cls ?: path?.classes?.firstOrNull()) {
            com.aincrad.launcher.domain.model.CharClass.ARCHER -> if (radius > 0f) SkillGlyph.ARROW_RAIN else SkillGlyph.ARROW
            com.aincrad.launcher.domain.model.CharClass.ASSASSIN -> SkillGlyph.DAGGERS
            com.aincrad.launcher.domain.model.CharClass.SWORDSMAN -> if (radius > 0f) SkillGlyph.SPIN else SkillGlyph.SWORD
            else -> when (element) {
                com.aincrad.launcher.domain.model.Element.FIRE -> if (radius > 150f) SkillGlyph.METEOR else SkillGlyph.FIREBALL
                com.aincrad.launcher.domain.model.Element.ICE -> SkillGlyph.SNOWFLAKE
                com.aincrad.launcher.domain.model.Element.LIGHTNING -> SkillGlyph.LIGHTNING
                com.aincrad.launcher.domain.model.Element.EARTH -> SkillGlyph.STONE_SPIKE
                com.aincrad.launcher.domain.model.Element.HOLY -> SkillGlyph.HOLY_LIGHT
                com.aincrad.launcher.domain.model.Element.SHADOW -> SkillGlyph.DARK_ROSE
                com.aincrad.launcher.domain.model.Element.WIND -> SkillGlyph.WIND_BLADE
            }
        }
    }
}

/** Ikon untuk skill cabang job. */
fun com.aincrad.launcher.domain.model.ClassBranch.glyph(): SkillGlyph = when (this) {
    com.aincrad.launcher.domain.model.ClassBranch.BLADEMASTER -> SkillGlyph.FLURRY
    com.aincrad.launcher.domain.model.ClassBranch.BERSERKER -> SkillGlyph.RAGE
    com.aincrad.launcher.domain.model.ClassBranch.PALADIN -> SkillGlyph.AEGIS
    com.aincrad.launcher.domain.model.ClassBranch.GUARDIAN -> SkillGlyph.TAUNT
    com.aincrad.launcher.domain.model.ClassBranch.PHANTOM -> SkillGlyph.VANISH
    com.aincrad.launcher.domain.model.ClassBranch.VENOM -> SkillGlyph.POISON
    com.aincrad.launcher.domain.model.ClassBranch.ARCHMAGE -> SkillGlyph.METEOR
    com.aincrad.launcher.domain.model.ClassBranch.SUMMONER -> SkillGlyph.SUMMON
    com.aincrad.launcher.domain.model.ClassBranch.SNIPER -> SkillGlyph.DEADEYE
    com.aincrad.launcher.domain.model.ClassBranch.TEMPEST -> SkillGlyph.ARROW_RAIN
    com.aincrad.launcher.domain.model.ClassBranch.SAINT -> SkillGlyph.SANCTUARY
    com.aincrad.launcher.domain.model.ClassBranch.MONK -> SkillGlyph.PALMS
}

fun CharClass.skillGlyph(): SkillGlyph = when (this) {
    CharClass.SWORDSMAN -> SkillGlyph.SWORD
    CharClass.KNIGHT -> SkillGlyph.SHIELD_BASH
    CharClass.ASSASSIN -> SkillGlyph.DAGGERS
    CharClass.MAGE -> SkillGlyph.FIRE
    CharClass.ARCHER -> SkillGlyph.ARROW
    CharClass.CLERIC -> SkillGlyph.HOLY_LIGHT
}

private val Ink = Color(0xFF1B1F27)
private val Steel = Brush.linearGradient(listOf(Color.White, Color(0xFFB8C4CF)))
private val Gold = Color(0xFFFFC94A)

@Composable
fun SkillGlyphIcon(glyph: SkillGlyph, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawGlyph(glyph) }
}

private fun DrawScope.drawSword(len: Float, angle: Float, bladeW: Float = 0.1f) {
    val s = size.minDimension
    val c = center
    rotate(angle, c) {
        val top = Offset(c.x, c.y - len * s * 0.5f)
        val guardY = c.y + len * s * 0.2f
        val blade = Path().apply {
            moveTo(top.x, top.y)
            lineTo(c.x + bladeW * s / 2, top.y + bladeW * s)
            lineTo(c.x + bladeW * s / 2, guardY)
            lineTo(c.x - bladeW * s / 2, guardY)
            lineTo(c.x - bladeW * s / 2, top.y + bladeW * s)
            close()
        }
        drawPath(blade, Steel)
        drawPath(blade, Ink, style = Stroke(width = s * 0.03f, join = StrokeJoin.Round))
        drawLine(Ink, Offset(c.x - s * 0.15f, guardY), Offset(c.x + s * 0.15f, guardY), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
        drawLine(Gold, Offset(c.x - s * 0.14f, guardY), Offset(c.x + s * 0.14f, guardY), strokeWidth = s * 0.055f, cap = StrokeCap.Round)
        drawLine(Color(0xFF7A4E2E), Offset(c.x, guardY + s * 0.03f), Offset(c.x, guardY + len * s * 0.26f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
        drawCircle(Gold, radius = s * 0.045f, center = Offset(c.x, guardY + len * s * 0.3f))
    }
}

fun DrawScope.drawGlyph(glyph: SkillGlyph) {
    val s = size.minDimension
    val c = center
    if (drawCustomGlyph(glyph)) return
    when (glyph) {
        SkillGlyph.CROSSED_SWORDS -> {
            drawSword(0.95f, -40f)
            drawSword(0.95f, 40f)
        }
        SkillGlyph.SWORD -> {
            drawSword(1f, 35f, 0.13f)
            // garis tebasan
            drawArc(Color(0xFF80DEEA), 200f, 110f, false, topLeft = Offset(c.x - s * 0.48f, c.y - s * 0.42f), size = androidx.compose.ui.geometry.Size(s * 0.9f, s * 0.9f), style = Stroke(width = s * 0.05f, cap = StrokeCap.Round))
        }
        SkillGlyph.SHIELD -> {
            val p = Path().apply {
                moveTo(c.x - s * 0.34f, c.y - s * 0.36f)
                quadraticTo(c.x, c.y - s * 0.46f, c.x + s * 0.34f, c.y - s * 0.36f)
                cubicTo(c.x + s * 0.36f, c.y + s * 0.1f, c.x + s * 0.18f, c.y + s * 0.34f, c.x, c.y + s * 0.46f)
                cubicTo(c.x - s * 0.18f, c.y + s * 0.34f, c.x - s * 0.36f, c.y + s * 0.1f, c.x - s * 0.34f, c.y - s * 0.36f)
                close()
            }
            drawPath(p, Brush.linearGradient(listOf(Color(0xFF64B5F6), Color(0xFF1E3A6B))))
            drawPath(p, Gold, style = Stroke(width = s * 0.06f, join = StrokeJoin.Round))
            drawLine(Gold, Offset(c.x, c.y - s * 0.26f), Offset(c.x, c.y + s * 0.3f), strokeWidth = s * 0.07f)
            drawLine(Gold, Offset(c.x - s * 0.2f, c.y - s * 0.06f), Offset(c.x + s * 0.2f, c.y - s * 0.06f), strokeWidth = s * 0.07f)
        }
        SkillGlyph.DAGGERS -> {
            drawSword(0.7f, -30f, 0.11f)
            drawSword(0.7f, 30f, 0.11f)
            drawLine(Color(0xFFCE93D8), Offset(c.x - s * 0.42f, c.y + s * 0.12f), Offset(c.x + s * 0.42f, c.y - s * 0.3f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
        }
        SkillGlyph.FIRE -> {
            val outer = Path().apply {
                moveTo(c.x, c.y - s * 0.46f)
                cubicTo(c.x + s * 0.1f, c.y - s * 0.2f, c.x + s * 0.4f, c.y - s * 0.1f, c.x + s * 0.32f, c.y + s * 0.2f)
                cubicTo(c.x + s * 0.26f, c.y + s * 0.44f, c.x - s * 0.26f, c.y + s * 0.44f, c.x - s * 0.32f, c.y + s * 0.2f)
                cubicTo(c.x - s * 0.38f, c.y - s * 0.02f, c.x - s * 0.2f, c.y - s * 0.1f, c.x - s * 0.16f, c.y - s * 0.26f)
                cubicTo(c.x - s * 0.06f, c.y - s * 0.14f, c.x - s * 0.02f, c.y - s * 0.3f, c.x, c.y - s * 0.46f)
                close()
            }
            drawPath(outer, Brush.verticalGradient(listOf(Color(0xFFFF7043), Color(0xFFD84315)), startY = c.y - s * 0.46f, endY = c.y + s * 0.4f))
            val inner = Path().apply {
                moveTo(c.x, c.y - s * 0.1f)
                cubicTo(c.x + s * 0.18f, c.y + s * 0.05f, c.x + s * 0.18f, c.y + s * 0.34f, c.x, c.y + s * 0.36f)
                cubicTo(c.x - s * 0.18f, c.y + s * 0.34f, c.x - s * 0.16f, c.y + s * 0.08f, c.x, c.y - s * 0.1f)
                close()
            }
            drawPath(inner, Color(0xFFFFE082))
        }
        SkillGlyph.ARROW -> rotate(45f, c) {
            drawLine(Color(0xFF8B5A3C), Offset(c.x, c.y + s * 0.4f), Offset(c.x, c.y - s * 0.28f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
            val head = Path().apply {
                moveTo(c.x, c.y - s * 0.46f); lineTo(c.x + s * 0.13f, c.y - s * 0.24f); lineTo(c.x - s * 0.13f, c.y - s * 0.24f); close()
            }
            drawPath(head, Steel)
            drawPath(head, Ink, style = Stroke(width = s * 0.03f))
            listOf(-1f, 1f).forEach { side ->
                drawLine(Color(0xFFE57373), Offset(c.x, c.y + s * 0.26f), Offset(c.x + side * s * 0.12f, c.y + s * 0.42f), strokeWidth = s * 0.06f, cap = StrokeCap.Round)
            }
        }
        SkillGlyph.HOLY -> {
            drawCircle(Brush.radialGradient(listOf(Color(0xAAFFF59D), Color.Transparent), center = c, radius = s * 0.5f), radius = s * 0.5f, center = c)
            val star = Path().apply {
                moveTo(c.x, c.y - s * 0.42f)
                quadraticTo(c.x + s * 0.06f, c.y - s * 0.06f, c.x + s * 0.42f, c.y)
                quadraticTo(c.x + s * 0.06f, c.y + s * 0.06f, c.x, c.y + s * 0.42f)
                quadraticTo(c.x - s * 0.06f, c.y + s * 0.06f, c.x - s * 0.42f, c.y)
                quadraticTo(c.x - s * 0.06f, c.y - s * 0.06f, c.x, c.y - s * 0.42f)
                close()
            }
            drawPath(star, Color(0xFFFFF8E1))
            drawPath(star, Gold, style = Stroke(width = s * 0.04f))
        }
        SkillGlyph.SPIN -> {
            drawSword(0.8f, 45f, 0.1f)
            val st = Stroke(width = s * 0.07f, cap = StrokeCap.Round)
            drawArc(Color(0xFF80DEEA), 200f, 120f, false, topLeft = Offset(c.x - s * 0.44f, c.y - s * 0.44f), size = androidx.compose.ui.geometry.Size(s * 0.88f, s * 0.88f), style = st)
            drawArc(Color(0xFF80DEEA), 20f, 120f, false, topLeft = Offset(c.x - s * 0.44f, c.y - s * 0.44f), size = androidx.compose.ui.geometry.Size(s * 0.88f, s * 0.88f), style = st)
        }
        SkillGlyph.HEAL -> {
            val p = Path().apply {
                moveTo(c.x, c.y + s * 0.38f)
                cubicTo(c.x - s * 0.5f, c.y + s * 0.02f, c.x - s * 0.3f, c.y - s * 0.44f, c.x, c.y - s * 0.16f)
                cubicTo(c.x + s * 0.3f, c.y - s * 0.44f, c.x + s * 0.5f, c.y + s * 0.02f, c.x, c.y + s * 0.38f)
                close()
            }
            drawPath(p, Brush.verticalGradient(listOf(Color(0xFF81C784), Color(0xFF2E7D32)), startY = c.y - s * 0.4f, endY = c.y + s * 0.4f))
            drawLine(Color.White, Offset(c.x, c.y - s * 0.12f), Offset(c.x, c.y + s * 0.16f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(c.x - s * 0.14f, c.y + s * 0.02f), Offset(c.x + s * 0.14f, c.y + s * 0.02f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
        }
        else -> {}
    }
}
