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
    /** Widget jam: tampil, gaya (0 digital, 1 analog, 2 minimal, 3 panel), skala, detik, tanggal, posisi (fraksi layar, -1 = bawaan). */
    val clockOn: Boolean = true,
    val clockStyle: Int = 3,
    val clockScale: Float = 1f,
    val clockSec: Boolean = true,
    val clockDate: Boolean = true,
    val clockX: Float = -1f,
    val clockY: Float = -1f,
    /** Lebar kartu widget (fraksi layar, 0 = otomatis). Kartu jam & cuaca dibentang rata kiri-kanan. */
    val clockW: Float = 0f,
    /** Kartu cuaca online di sebelah kanan jam. */
    val weatherOn: Boolean = true,
    /** Lokasi cuaca "nama|lat|lon"; kosong = otomatis (perkiraan dari IP). */
    val weatherPlace: String = "",
    /** Font & warna jam: font -1 = bawaan; warna 0 tema, 1 putih, 2 gelap, 3 aksen, 4 emas. */
    val clockFont: Int = -1,
    val clockColor: Int = 0,
    /** Widget cuaca terpisah: posisi (-1 = bawaan), skala, font, warna, gaya ikon (0 SAO, 1 berwarna, 2 garis, 3 emoji), bingkai kartu. */
    val weatherX: Float = -1f,
    val weatherY: Float = -1f,
    val weatherScale: Float = 1f,
    val weatherFont: Int = -1,
    val weatherColor: Int = 0,
    val weatherIcon: Int = 1,
    val weatherFrame: Boolean = false,
    /** Jam: format 12 jam, tampilkan AM/PM, warna menit & tanggal (-1 = sama dengan jam; lainnya indeks warna widget). */
    val clock12h: Boolean = false,
    val clockAmPm: Boolean = true,
    val clockMinColor: Int = -1,
    val clockDateColor: Int = -1,
    /** Ketuk jam: 0 buka alarm/jam, 1 pengaturan widget, 2 tidak ada. */
    val clockTap: Int = 0,
    /** Gaya cuaca: 0 SAO, 1 ringkas, 2 detail + per jam, 3 lebar (jam + cuaca). Isi: suhu tertinggi/terendah, kelembapan, angin. */
    val weatherStyle: Int = 0,
    val weatherHiLo: Boolean = true,
    val weatherHumid: Boolean = true,
    val weatherWind: Boolean = false,
    /** Widget kontrol cepat. */
    val controlOn: Boolean = false,
    val controlX: Float = -1f,
    val controlY: Float = -1f,
    val controlScale: Float = 1f,
    val controlItems: String = "torch,wifi,data,bt,ring,volume,location,battery",
    /** 0 bulat, 1 heksagon, 2 kotak. */
    val controlShape: Int = 0,
    val controlCols: Int = 4,
    val controlLabels: Boolean = true,
    val controlFrame: Boolean = true,
    /** Widget kalender bulan. */
    val calendarOn: Boolean = false,
    val calendarX: Float = -1f,
    val calendarY: Float = -1f,
    val calendarScale: Float = 1f,
    val calendarMonday: Boolean = true,
    val calendarFrame: Boolean = true,
    val calendarColor: Int = 0,
    /** Ukuran kotak widget (dp, 0 = otomatis) — ditarik dari tengah sisi kanan / bawah. */
    val clockBoxW: Float = 0f,
    val clockBoxH: Float = 0f,
    val weatherBoxW: Float = 0f,
    val weatherBoxH: Float = 0f,
    val controlBoxW: Float = 0f,
    val controlBoxH: Float = 0f,
    val calendarBoxW: Float = 0f,
    val calendarBoxH: Float = 0f,
) {
    fun encode(): String = listOf(
        "s=$iconShape", "r=$iconRing", "l=$showLabels", "f=$labelFont", "z=$labelSize",
        "c=$columns", "d=$bgDim", "p=$panelAlpha", "o=$rotation", "k=$clockOn", "kst=$clockStyle", "kz=$clockScale", "kc=$clockSec", "kd=$clockDate", "kx=$clockX", "ky=$clockY", "kw=$clockW", "w=$weatherOn", "wp=${weatherPlace.replace(";", "%3B")}", "kf=$clockFont", "kcol=$clockColor", "wx=$weatherX", "wy=$weatherY", "wz=$weatherScale", "wf=$weatherFont", "wcol=$weatherColor", "wi=$weatherIcon", "wfr=$weatherFrame", "k12=$clock12h", "kap=$clockAmPm", "kmc=$clockMinColor", "kdc=$clockDateColor", "ktp=$clockTap",
        "wst=$weatherStyle", "whl=$weatherHiLo", "whu=$weatherHumid", "wwi=$weatherWind",
        "co=$controlOn", "cx=$controlX", "cy=$controlY", "cz=$controlScale", "ci=$controlItems", "csh=$controlShape", "ccl=$controlCols", "clb=$controlLabels", "cfr=$controlFrame",
        "ca=$calendarOn", "cax=$calendarX", "cay=$calendarY", "caz=$calendarScale", "cam=$calendarMonday", "caf=$calendarFrame", "cac=$calendarColor", "kbw=$clockBoxW", "kbh=$clockBoxH", "wbw=$weatherBoxW", "wbh=$weatherBoxH",
        "cbw=$controlBoxW", "cbh=$controlBoxH", "abw=$calendarBoxW", "abh=$calendarBoxH", "b=${customBg.replace(";", "%3B")}",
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
                clockOn = m["k"]?.toBooleanStrictOrNull() ?: d.clockOn,
                clockStyle = m["kst"]?.toIntOrNull() ?: d.clockStyle,
                clockScale = m["kz"]?.toFloatOrNull() ?: d.clockScale,
                clockSec = m["kc"]?.toBooleanStrictOrNull() ?: d.clockSec,
                clockDate = m["kd"]?.toBooleanStrictOrNull() ?: d.clockDate,
                clockX = m["kx"]?.toFloatOrNull() ?: d.clockX,
                clockY = m["ky"]?.toFloatOrNull() ?: d.clockY,
                clockW = m["kw"]?.toFloatOrNull() ?: d.clockW,
                weatherOn = m["w"]?.toBooleanStrictOrNull() ?: d.weatherOn,
                weatherPlace = m["wp"]?.replace("%3B", ";").orEmpty(),
                clockFont = m["kf"]?.toIntOrNull() ?: d.clockFont,
                clockColor = m["kcol"]?.toIntOrNull() ?: d.clockColor,
                weatherX = m["wx"]?.toFloatOrNull() ?: d.weatherX,
                weatherY = m["wy"]?.toFloatOrNull() ?: d.weatherY,
                weatherScale = m["wz"]?.toFloatOrNull() ?: d.weatherScale,
                weatherFont = m["wf"]?.toIntOrNull() ?: d.weatherFont,
                weatherColor = m["wcol"]?.toIntOrNull() ?: d.weatherColor,
                weatherIcon = m["wi"]?.toIntOrNull() ?: d.weatherIcon,
                weatherFrame = m["wfr"]?.toBooleanStrictOrNull() ?: d.weatherFrame,
                clock12h = m["k12"]?.toBooleanStrictOrNull() ?: d.clock12h,
                clockAmPm = m["kap"]?.toBooleanStrictOrNull() ?: d.clockAmPm,
                clockMinColor = m["kmc"]?.toIntOrNull() ?: d.clockMinColor,
                clockDateColor = m["kdc"]?.toIntOrNull() ?: d.clockDateColor,
                clockTap = m["ktp"]?.toIntOrNull() ?: d.clockTap,
                weatherStyle = m["wst"]?.toIntOrNull() ?: d.weatherStyle,
                weatherHiLo = m["whl"]?.toBooleanStrictOrNull() ?: d.weatherHiLo,
                weatherHumid = m["whu"]?.toBooleanStrictOrNull() ?: d.weatherHumid,
                weatherWind = m["wwi"]?.toBooleanStrictOrNull() ?: d.weatherWind,
                controlOn = m["co"]?.toBooleanStrictOrNull() ?: d.controlOn,
                controlX = m["cx"]?.toFloatOrNull() ?: d.controlX,
                controlY = m["cy"]?.toFloatOrNull() ?: d.controlY,
                controlScale = m["cz"]?.toFloatOrNull() ?: d.controlScale,
                controlItems = m["ci"] ?: d.controlItems,
                controlShape = m["csh"]?.toIntOrNull() ?: d.controlShape,
                controlCols = (m["ccl"]?.toIntOrNull() ?: d.controlCols).coerceIn(3, 6),
                controlLabels = m["clb"]?.toBooleanStrictOrNull() ?: d.controlLabels,
                controlFrame = m["cfr"]?.toBooleanStrictOrNull() ?: d.controlFrame,
                calendarOn = m["ca"]?.toBooleanStrictOrNull() ?: d.calendarOn,
                calendarX = m["cax"]?.toFloatOrNull() ?: d.calendarX,
                calendarY = m["cay"]?.toFloatOrNull() ?: d.calendarY,
                calendarScale = m["caz"]?.toFloatOrNull() ?: d.calendarScale,
                calendarMonday = m["cam"]?.toBooleanStrictOrNull() ?: d.calendarMonday,
                calendarFrame = m["caf"]?.toBooleanStrictOrNull() ?: d.calendarFrame,
                calendarColor = m["cac"]?.toIntOrNull() ?: d.calendarColor,
                clockBoxW = m["kbw"]?.toFloatOrNull() ?: d.clockBoxW,
                clockBoxH = m["kbh"]?.toFloatOrNull() ?: d.clockBoxH,
                weatherBoxW = m["wbw"]?.toFloatOrNull() ?: d.weatherBoxW,
                weatherBoxH = m["wbh"]?.toFloatOrNull() ?: d.weatherBoxH,
                controlBoxW = m["cbw"]?.toFloatOrNull() ?: d.controlBoxW,
                controlBoxH = m["cbh"]?.toFloatOrNull() ?: d.controlBoxH,
                calendarBoxW = m["abw"]?.toFloatOrNull() ?: d.calendarBoxW,
                calendarBoxH = m["abh"]?.toFloatOrNull() ?: d.calendarBoxH,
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
    /** Pulau musik di atas layar (seperti Dynamic Island) di semua aplikasi. */
    val island: Boolean = true,
    val ballX: Int = -1,
    val ballY: Int = 600,
) {
    fun encode(): String = "b=$ball;a=$ballAlpha;s=$ballSize;e=$edgeBack;k=$backSide;r=$bottomRecents;i=$island;x=$ballX;y=$ballY"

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
                island = m["i"]?.toBooleanStrictOrNull() ?: d.island,
                ballX = m["x"]?.toIntOrNull() ?: d.ballX,
                ballY = m["y"]?.toIntOrNull() ?: d.ballY,
            )
        }
    }
}
