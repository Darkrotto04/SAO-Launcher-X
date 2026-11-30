package com.aincrad.launcher.data.settings

/** Gaya layar utama (bentuk ikon, latar, font, dll). Disimpan sebagai satu string "k=v;...". */
data class HomeStyle(
    /** 0 bulat, 1 heksagon, 2 squircle, 3 kotak. */
    val iconShape: Int = 0,
    val iconRing: Boolean = true,
    val showLabels: Boolean = true,
    /** 0 SAO (Rajdhani), 1 Sans, 2 Serif, 3 Mono, 4 Kursif. */
    val labelFont: Int = 0,
    val labelSize: Float = 11f,
    /** Ikon per baris (baris berikutnya -1 untuk pola sarang lebah). */
    val columns: Int = 4,
    /** Gelapkan latar 0..0.8. */
    val bgDim: Float = 0f,
    /** Gambar latar khusus (content uri), kosong = wallpaper sistem. */
    val customBg: String = "",
    /** Transparansi panel ikon 0..0.9. */
    val panelAlpha: Float = 0.32f,
    /** Rotasi layar utama: 0 otomatis (sensor), 1 ikuti kunci rotasi sistem, 2 potret. */
    val rotation: Int = 0,
) {
    fun encode(): String = listOf(
        "s=$iconShape", "r=$iconRing", "l=$showLabels", "f=$labelFont", "z=$labelSize",
        "c=$columns", "d=$bgDim", "p=$panelAlpha", "o=$rotation", "b=${customBg.replace(";", "%3B")}",
    ).joinToString(";")

    companion object {
        fun decode(raw: String?): HomeStyle {
            if (raw.isNullOrBlank()) return HomeStyle()
            val m = raw.split(";").mapNotNull { it.split("=", limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
            val d = HomeStyle()
            return HomeStyle(
                iconShape = m["s"]?.toIntOrNull() ?: d.iconShape,
                iconRing = m["r"]?.toBooleanStrictOrNull() ?: d.iconRing,
                showLabels = m["l"]?.toBooleanStrictOrNull() ?: d.showLabels,
                labelFont = m["f"]?.toIntOrNull() ?: d.labelFont,
                labelSize = m["z"]?.toFloatOrNull() ?: d.labelSize,
                columns = (m["c"]?.toIntOrNull() ?: d.columns).coerceIn(3, 6),
                bgDim = m["d"]?.toFloatOrNull() ?: d.bgDim,
                panelAlpha = m["p"]?.toFloatOrNull() ?: d.panelAlpha,
                rotation = m["o"]?.toIntOrNull() ?: d.rotation,
                customBg = m["b"]?.replace("%3B", ";").orEmpty(),
            )
        }
    }
}

/** Gesture & bola melayang di seluruh sistem (lewat layanan Aksesibilitas). */
data class GestureCfg(
    val ball: Boolean = true,
    val ballAlpha: Float = 0.55f,
    val ballSize: Int = 52,
    val edgeBack: Boolean = true,
    /** Sisi tepi untuk "kembali": 0 kanan, 1 kiri, 2 keduanya. */
    val backSide: Int = 0,
    val bottomRecents: Boolean = true,
    val ballX: Int = -1,
    val ballY: Int = 600,
) {
    fun encode(): String = "b=$ball;a=$ballAlpha;s=$ballSize;e=$edgeBack;k=$backSide;r=$bottomRecents;x=$ballX;y=$ballY"

    companion object {
        fun decode(raw: String?): GestureCfg {
            if (raw.isNullOrBlank()) return GestureCfg()
            val m = raw.split(";").mapNotNull { it.split("=", limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
            val d = GestureCfg()
            return GestureCfg(
                ball = m["b"]?.toBooleanStrictOrNull() ?: d.ball,
                ballAlpha = m["a"]?.toFloatOrNull() ?: d.ballAlpha,
                ballSize = m["s"]?.toIntOrNull() ?: d.ballSize,
                edgeBack = m["e"]?.toBooleanStrictOrNull() ?: d.edgeBack,
                backSide = m["k"]?.toIntOrNull() ?: d.backSide,
                bottomRecents = m["r"]?.toBooleanStrictOrNull() ?: d.bottomRecents,
                ballX = m["x"]?.toIntOrNull() ?: d.ballX,
                ballY = m["y"]?.toIntOrNull() ?: d.ballY,
            )
        }
    }
}
