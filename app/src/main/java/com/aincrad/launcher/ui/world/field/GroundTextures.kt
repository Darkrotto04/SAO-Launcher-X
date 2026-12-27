package com.aincrad.launcher.ui.world.field

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tekstur tanah prosedural yang bisa diulang (seamless): rumput lebat, lantai hutan, tanah berbatu,
 * salju, pasir pantai, dan jalan batu. Dibuat sekali, dipakai sebagai ShaderBrush agar ringan.
 */
object GroundTextures {
    private const val N = 512

    private fun bmp(seed: Int, base: Int, block: (Canvas, Random, Paint) -> Unit): Brush {
        val b = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(base)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        block(c, Random(seed), p)
        return ShaderBrush(ImageShader(b.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }

    /** Gambar dengan pembungkus tepi agar tekstur menyambung saat diulang. */
    private inline fun wrap(x: Float, y: Float, r: Float, draw: (Float, Float) -> Unit) {
        for (dx in -1..1) for (dy in -1..1) {
            val xx = x + dx * N; val yy = y + dy * N
            if (xx + r < 0 || xx - r > N || yy + r < 0 || yy - r > N) continue
            draw(xx, yy)
        }
    }

    private fun blotches(c: Canvas, r: Random, p: Paint, colors: IntArray, count: Int, rMin: Float, rMax: Float) {
        repeat(count) {
            val x = r.nextFloat() * N; val y = r.nextFloat() * N
            val rad = rMin + r.nextFloat() * (rMax - rMin)
            val col = colors[r.nextInt(colors.size)]
            wrap(x, y, rad) { xx, yy ->
                p.shader = RadialGradient(xx, yy, rad, col, col and 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.drawCircle(xx, yy, rad, p)
            }
        }
        p.shader = null
    }

    private fun blades(c: Canvas, r: Random, p: Paint, colors: IntArray, count: Int, len: Float, width: Float) {
        p.strokeCap = Paint.Cap.ROUND
        p.style = Paint.Style.STROKE
        repeat(count) {
            val x = r.nextFloat() * N; val y = r.nextFloat() * N
            val a = -Math.PI.toFloat() / 2f + (r.nextFloat() - 0.5f) * 0.9f
            val l = len * (0.6f + r.nextFloat() * 0.8f)
            p.color = colors[r.nextInt(colors.size)]
            p.strokeWidth = width * (0.7f + r.nextFloat() * 0.6f)
            wrap(x, y, l) { xx, yy -> c.drawLine(xx, yy, xx + cos(a) * l, yy + sin(a) * l, p) }
        }
        p.style = Paint.Style.FILL
    }

    private fun dots(c: Canvas, r: Random, p: Paint, colors: IntArray, count: Int, rad: Float) {
        repeat(count) {
            val x = r.nextFloat() * N; val y = r.nextFloat() * N
            p.color = colors[r.nextInt(colors.size)]
            val rr = rad * (0.5f + r.nextFloat())
            wrap(x, y, rr) { xx, yy -> c.drawOval(xx - rr, yy - rr * 0.7f, xx + rr, yy + rr * 0.7f, p) }
        }
    }

    val meadow: Brush by lazy {
        bmp(11, 0xFF6FA83C.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x5590C24F, 0x553E7A22, 0x44B5D66A, 0x33558B2F), 40, 40f, 120f)
            blades(c, r, p, intArrayOf(0xFF4E8A2A.toInt(), 0xFF5E9E33.toInt(), 0xFF8BC34A.toInt(), 0xFF3B6E1E.toInt(), 0xFFA5D36A.toInt()), 2600, 14f, 2.2f)
            dots(c, r, p, intArrayOf(0xFFFFF59D.toInt(), 0xFFF8BBD0.toInt(), 0xFFFFFFFF.toInt()), 26, 3f)
        }
    }

    val forest: Brush by lazy {
        bmp(23, 0xFF3E6B26.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x663B2A1A, 0x55325A1C, 0x44607D3B, 0x55263F14), 50, 30f, 110f)
            dots(c, r, p, intArrayOf(0xFF6D4C41.toInt(), 0xFF8D6E63.toInt(), 0xFF9E7A3A.toInt()), 160, 4f) // daun kering
            blades(c, r, p, intArrayOf(0xFF2E5A1A.toInt(), 0xFF3F7A26.toInt(), 0xFF557F2E.toInt()), 1700, 12f, 2f)
        }
    }

    val highland: Brush by lazy {
        bmp(37, 0xFF9C9178.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x55B5AA8E, 0x557A705C, 0x44C9BFA3, 0x335E7A3A), 50, 30f, 110f)
            dots(c, r, p, intArrayOf(0xFF8A8270.toInt(), 0xFFB8AE96.toInt(), 0xFF6E675A.toInt(), 0xFFCFC6B0.toInt()), 260, 5f) // kerikil
            blades(c, r, p, intArrayOf(0xFF6E7F3A.toInt(), 0xFF8A9A4E.toInt()), 500, 10f, 1.8f)
        }
    }

    val snow: Brush by lazy {
        bmp(41, 0xFFE8F0F6.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x55FFFFFF, 0x44C9D8E6, 0x33B0C4D8), 50, 40f, 130f)
            dots(c, r, p, intArrayOf(0xFFFFFFFF.toInt(), 0xFFD6E4EE.toInt()), 300, 2.4f)
        }
    }

    val shore: Brush by lazy {
        bmp(53, 0xFFE3D1A0.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x55F2E4BE, 0x44C8B27E, 0x33FFFFFF), 50, 30f, 120f)
            dots(c, r, p, intArrayOf(0xFFCDB98A.toInt(), 0xFFF5E9C8.toInt(), 0xFFB39B6A.toInt()), 500, 1.8f)
            dots(c, r, p, intArrayOf(0xFFFFFFFF.toInt(), 0xFFF8BBD0.toInt()), 14, 4f) // kerang
        }
    }


    /** Padang ilalang emas (Floor 2). */
    val steppe: Brush by lazy {
        bmp(71, 0xFFB8A04E.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x55D8C27A, 0x448A7A34, 0x44E8D89A, 0x336E8B3A), 46, 40f, 120f)
            blades(c, r, p, intArrayOf(0xFFC9B060.toInt(), 0xFFA08A3C.toInt(), 0xFFE0CC86.toInt(), 0xFF8C7A32.toInt(), 0xFF9AA04A.toInt()), 2400, 16f, 2f)
            dots(c, r, p, intArrayOf(0xFFFFF3C4.toInt(), 0xFFF4B860.toInt()), 30, 2.5f)
        }
    }

    /** Tanah batu merah berdebu dengan retakan (mesa, Floor 2). */
    val mesa: Brush by lazy {
        bmp(83, 0xFFC0703E.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x55D98C55, 0x55A0522D, 0x44E8A878, 0x338C4A28), 55, 30f, 120f)
            dots(c, r, p, intArrayOf(0xFF9C5530.toInt(), 0xFFE0A070.toInt(), 0xFF7A3E22.toInt(), 0xFFF0C090.toInt()), 280, 4.5f)
            // Retakan tanah kering
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.6f
            p.color = 0x667A3A1E
            repeat(26) {
                var x = r.nextFloat() * N; var y = r.nextFloat() * N
                var a = r.nextFloat() * 6.283f
                repeat(5) {
                    val nx = x + cos(a) * 18f; val ny = y + sin(a) * 18f
                    wrap(x, y, 24f) { xx, yy -> c.drawLine(xx, yy, xx + (nx - x), yy + (ny - y), p) }
                    x = nx; y = ny; a += (r.nextFloat() - 0.5f) * 1.6f
                }
            }
            p.style = Paint.Style.FILL
            blades(c, r, p, intArrayOf(0xFF8A7A3A.toInt(), 0xFFA89148.toInt()), 160, 9f, 1.5f)
        }
    }

    /** Lumpur rawa gelap dengan genangan & lumut (Floor 2). */
    val marsh: Brush by lazy {
        bmp(97, 0xFF4A5E3A.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x66334428, 0x554E6A3A, 0x55303A24, 0x44607A44), 60, 30f, 120f)
            // Genangan air
            repeat(14) {
                val x = r.nextFloat() * N; val y = r.nextFloat() * N
                val w = 18f + r.nextFloat() * 30f; val h = w * 0.5f
                wrap(x, y, w) { xx, yy ->
                    p.color = 0xAA2E4A48.toInt(); c.drawOval(xx - w, yy - h, xx + w, yy + h, p)
                    p.color = 0x334FC3B0; c.drawOval(xx - w * 0.6f, yy - h * 0.7f, xx + w * 0.2f, yy - h * 0.1f, p)
                }
            }
            blades(c, r, p, intArrayOf(0xFF3E5A2A.toInt(), 0xFF5A7A3A.toInt(), 0xFF6E8B4A.toInt()), 1300, 13f, 2f)
            dots(c, r, p, intArrayOf(0xFF6D5A3E.toInt(), 0xFF8A9E5A.toInt()), 120, 3f)
        }
    }

    /** Jalan batu bulat (cobblestone) bercampur tanah. */
    val path: Brush by lazy {
        bmp(67, 0xFFB39A72.toInt()) { c, r, p ->
            blotches(c, r, p, intArrayOf(0x55C9B08A, 0x449A8060, 0x33E0CCA4), 30, 30f, 90f)
            val cell = 32f
            var y = 0f; var row = 0
            while (y < N) {
                var x = if (row % 2 == 0) 0f else cell / 2f
                while (x < N + cell) {
                    if (r.nextFloat() < 0.78f) {
                        val w = cell * (0.7f + r.nextFloat() * 0.25f); val h = cell * (0.6f + r.nextFloat() * 0.25f)
                        val shade = 0xB8 + r.nextInt(40)
                        p.color = (0xFF shl 24) or (shade shl 16) or ((shade - 14) shl 8) or (shade - 34)
                        val cx = x + r.nextFloat() * 4f; val cy = y + r.nextFloat() * 4f
                        wrap(cx, cy, cell) { xx, yy ->
                            p.color = (0x66 shl 24) or 0x3E2E1E
                            c.drawRoundRect(xx - w / 2f + 1.5f, yy - h / 2f + 2.5f, xx + w / 2f + 1.5f, yy + h / 2f + 2.5f, 8f, 8f, p)
                            p.color = (0xFF shl 24) or (shade shl 16) or ((shade - 14) shl 8) or (shade - 34)
                            c.drawRoundRect(xx - w / 2f, yy - h / 2f, xx + w / 2f, yy + h / 2f, 8f, 8f, p)
                            p.color = 0x33FFFFFF
                            c.drawRoundRect(xx - w / 2f + 3f, yy - h / 2f + 2f, xx + w / 2f - 6f, yy - h / 2f + 6f, 3f, 3f, p)
                        }
                    }
                    x += cell
                }
                y += cell * 0.85f; row++
            }
            blades(c, r, p, intArrayOf(0xFF6E8B3A.toInt(), 0xFF5E7A2E.toInt()), 260, 8f, 1.6f)
        }
    }
}
