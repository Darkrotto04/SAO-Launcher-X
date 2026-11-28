package com.aincrad.launcher.core.audio

import androidx.annotation.RawRes
import com.aincrad.launcher.R

/**
 * Katalog efek suara Cardinal System.
 * File .wav dihasilkan oleh tools/generate_sao_sfx.py ke res/raw/.
 * Komponen UI hanya memancarkan [SaoSfx]; SoundManager (Fase 3) yang memutarnya.
 */
enum class SaoSfx(@RawRes val resId: Int, val defaultVolume: Float) {
    MENU_OPEN(R.raw.sao_menu_open, 0.9f),
    CLICK(R.raw.sao_click, 0.75f),
    PANEL_SLIDE(R.raw.sao_panel_slide, 0.6f),
    ALERT(R.raw.sao_alert, 0.9f),
}
