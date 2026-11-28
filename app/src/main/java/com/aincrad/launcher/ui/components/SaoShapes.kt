package com.aincrad.launcher.ui.components

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path

/** Plat nama HUD: sisi kanan miring (trapesium). */
val SlantedPlateShape = GenericShape { size, _ ->
    val slant = size.height * 0.55f
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

/** Plat kecil miring di kedua sisi (indikator level). */
val SkewedTagShape = GenericShape { size, _ ->
    val slant = size.height * 0.45f
    moveTo(slant, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

/**
 * Path bar HUD: sisi kiri tegak, sisi kanan miring tajam.
 * [slantRatio] = lebar kemiringan relatif terhadap tinggi bar.
 */
fun hudBarPath(size: Size, slantRatio: Float = 0.9f): Path {
    val slant = size.height * slantRatio
    return Path().apply {
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width - slant, size.height)
        lineTo(0f, size.height)
        close()
    }
}
