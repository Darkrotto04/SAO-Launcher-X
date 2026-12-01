package com.aincrad.launcher.keyboard

import android.content.Context

/** Setelan keyboard (SharedPreferences, lokal di HP). */
class KeyboardPrefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("sao_keyboard", Context.MODE_PRIVATE)
    var numberRow: Boolean
        get() = p.getBoolean("num_row", true)
        set(v) = p.edit().putBoolean("num_row", v).apply()
    var vibrate: Boolean
        get() = p.getBoolean("vibrate", true)
        set(v) = p.edit().putBoolean("vibrate", v).apply()
    var sound: Boolean
        get() = p.getBoolean("sound", false)
        set(v) = p.edit().putBoolean("sound", v).apply()
    var suggestions: Boolean
        get() = p.getBoolean("suggest", true)
        set(v) = p.edit().putBoolean("suggest", v).apply()
    var autoCap: Boolean
        get() = p.getBoolean("autocap", true)
        set(v) = p.edit().putBoolean("autocap", v).apply()
    var doubleSpacePeriod: Boolean
        get() = p.getBoolean("dsp", true)
        set(v) = p.edit().putBoolean("dsp", v).apply()
    var learn: Boolean
        get() = p.getBoolean("learn", true)
        set(v) = p.edit().putBoolean("learn", v).apply()
    var heightScale: Float
        get() = p.getFloat("height", 1f)
        set(v) = p.edit().putFloat("height", v).apply()
    var glow: Boolean
        get() = p.getBoolean("glow", true)
        set(v) = p.edit().putBoolean("glow", v).apply()
    /** Tema: 0 SAO (ikut launcher), 1 iPhone Terang, 2 iPhone Gelap, 3 Gboard Gelap, 4 Neon Cyber, 5 Sakura, 6 AMOLED, 7 Kayu Klasik. */
    var theme: Int
        get() = p.getInt("kb_theme", 0)
        set(v) = p.edit().putInt("kb_theme", v).apply()
    /** Font huruf: 0 SAO, 1 Sans (gaya iPhone), 2 Serif, 3 Mono, 4 Kursif. */
    var font: Int
        get() = p.getInt("kb_font", 0)
        set(v) = p.edit().putInt("kb_font", v).apply()
    var fontScale: Float
        get() = p.getFloat("kb_font_scale", 1f)
        set(v) = p.edit().putFloat("kb_font_scale", v).apply()
    var recentEmoji: String
        get() = p.getString("recent_emoji", "").orEmpty()
        set(v) = p.edit().putString("recent_emoji", v).apply()
}

/** Kamus saran kata: kata umum Indonesia + Inggris, ditambah kata yang sering kamu ketik (disimpan lokal). */
class WordBank(ctx: Context) {
    private val p = ctx.getSharedPreferences("sao_keyboard_words", Context.MODE_PRIVATE)
    private val learned = HashMap<String, Int>()

    init {
        p.all.forEach { (k, v) -> (v as? Int)?.let { learned[k] = it } }
    }

    fun learn(word: String) {
        val w = word.lowercase().trim()
        if (w.length < 2 || w.length > 24 || w.any { it.isDigit() }) return
        val n = (learned[w] ?: 0) + 1
        learned[w] = n
        p.edit().putInt(w, n).apply()
        if (learned.size > 3000) {
            // Buang kata paling jarang
            learned.entries.sortedBy { it.value }.take(500).forEach { learned.remove(it.key); p.edit().remove(it.key).apply() }
        }
    }

    fun clear() { learned.clear(); p.edit().clear().apply() }

    fun suggest(prefix: String, limit: Int = 3): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val lower = prefix.lowercase()
        val fromUser = learned.entries.filter { it.key.startsWith(lower) && it.key != lower }.sortedByDescending { it.value }.map { it.key }
        val fromBase = BASE_WORDS.filter { it.startsWith(lower) && it != lower }
        val out = (fromUser + fromBase).distinct().take(limit).toMutableList()
        // Koreksi typo sederhana: kata dengan jarak edit 1
        if (out.size < limit && lower.length >= 3) {
            (learned.keys + BASE_WORDS).asSequence().filter { kotlin.math.abs(it.length - lower.length) <= 1 && editDistance1(it, lower) }
                .filter { it !in out }.take(limit - out.size).forEach { out += it }
        }
        // Ikuti kapitalisasi yang diketik
        return out.map { w ->
            when {
                prefix.length > 1 && prefix.all { it.isUpperCase() } -> w.uppercase()
                prefix.first().isUpperCase() -> w.replaceFirstChar { it.uppercase() }
                else -> w
            }
        }
    }

    private fun editDistance1(a: String, b: String): Boolean {
        if (a == b) return false
        if (a.length == b.length) return a.indices.count { a[it] != b[it] } == 1
        val (s, l) = if (a.length < b.length) a to b else b to a
        var i = 0; var j = 0; var diff = 0
        while (i < s.length && j < l.length) {
            if (s[i] == l[j]) { i++; j++ } else { diff++; j++; if (diff > 1) return false }
        }
        return true
    }

    companion object {
        val BASE_WORDS: List<String> = (
            "yang dan di ke dari ini itu untuk dengan tidak ada akan juga saya kamu kami kita mereka dia sudah belum bisa harus " +
                "sedang lagi masih sangat lebih paling karena jika kalau tapi tetapi atau maka agar supaya sehingga ketika saat setelah sebelum " +
                "bagaimana kenapa mengapa apa siapa kapan dimana mana berapa terima kasih maaf tolong silakan selamat pagi siang sore malam " +
                "hari besok kemarin sekarang nanti tadi minggu bulan tahun jam menit waktu rumah kantor sekolah kampus jalan kota desa " +
                "makan minum tidur kerja belajar main pergi pulang datang lihat dengar bicara tulis baca beli bayar kirim terima " +
                "baik bagus besar kecil banyak sedikit baru lama cepat lambat mudah sulit senang sedih marah capek sehat sakit " +
                "teman keluarga ayah ibu kakak adik anak suami istri orang semua setiap beberapa lain sama beda benar salah " +
                "uang harga murah mahal gratis diskon promo pesan barang paket ongkir transfer rekening nomor alamat lokasi " +
                "insyaallah alhamdulillah assalamualaikum waalaikumsalam bismillah aamiin " +
                "oke ok siap mantap nggak gak enggak udah aja dong sih deh kok kan yuk ayo gimana gitu begitu begini " +
                "the and to of a in is it you that he was for on are with as i his they be at one have this from or had by " +
                "not but what all were we when your can said there use an each which she do how their if will up other about out " +
                "many then them these so some her would make like him into time has look two more write go see number no way could " +
                "people my than first water been call who oil its now find long down day did get come made may part thank thanks please " +
                "hello hi good morning night love know want need think today tomorrow yesterday work home meeting sorry okay great nice"
            ).split(" ").filter { it.isNotBlank() }.distinct()
    }
}

/** Kategori emoji (rentang Unicode). */
val EMOJI_CATEGORIES: List<Pair<String, List<String>>> = listOf(
    "😀" to ((0x1F600..0x1F64F) + (0x1F910..0x1F92F) + (0x1F970..0x1F97A)),
    "👍" to ((0x1F44A..0x1F450) + (0x1F466..0x1F487) + (0x1F64B..0x1F64F) + (0x1F918..0x1F91F)),
    "❤" to (listOf(0x2764, 0x1F9E1, 0x1F49B, 0x1F49A, 0x1F499, 0x1F49C, 0x1F5A4, 0x1F90D, 0x1F90E) + (0x1F493..0x1F49F)),
    "🐶" to ((0x1F400..0x1F43F) + (0x1F980..0x1F9AE)),
    "🍔" to ((0x1F345..0x1F37F) + (0x1F950..0x1F96F)),
    "⚽" to ((0x1F3C0..0x1F3CA) + (0x1F380..0x1F393) + (0x26BD..0x26BE)),
    "🚗" to ((0x1F680..0x1F6C5) + (0x1F3E0..0x1F3F0)),
    "💡" to ((0x1F4A1..0x1F4FF) + (0x1F50A..0x1F53D)),
    "🕌" to listOf(0x1F54C, 0x1F54B, 0x1F54D, 0x1F4FF, 0x262A, 0x1F319, 0x2B50, 0x1F31F, 0x2728, 0x1F64F, 0x1F932),
).map { (k, v) -> k to v.map { String(Character.toChars(it)) } }


/** Warna & gaya keyboard (dipakai seluruh tombol). */
data class KbStyle(
    val panelBackground: androidx.compose.ui.graphics.Color,
    val panelBackgroundAlt: androidx.compose.ui.graphics.Color,
    val fieldBackground: androidx.compose.ui.graphics.Color,
    val textPrimary: androidx.compose.ui.graphics.Color,
    val textSecondary: androidx.compose.ui.graphics.Color,
    val separator: androidx.compose.ui.graphics.Color,
    val buttonIdle: androidx.compose.ui.graphics.Color,
    val buttonIdleIcon: androidx.compose.ui.graphics.Color,
    val accent: androidx.compose.ui.graphics.Color,
    val textOnAccent: androidx.compose.ui.graphics.Color,
    val font: androidx.compose.ui.text.font.FontFamily,
    val fontScale: Float,
    val radius: androidx.compose.ui.unit.Dp,
    /** Bayangan bawah tombol (gaya iPhone). */
    val keyShadow: Boolean = false,
)

val KbThemeNames = listOf("SAO (ikut tema)", "iPhone Terang", "iPhone Gelap", "Gboard Gelap", "Neon Cyber", "Sakura", "AMOLED", "Kayu Klasik")
val KbFontNames = listOf("SAO", "Sans (iPhone)", "Serif", "Mono", "Kursif")

val LocalKb = androidx.compose.runtime.staticCompositionLocalOf<KbStyle> { error("KbStyle belum disediakan") }

fun kbStyle(theme: Int, font: Int, scale: Float, sao: com.aincrad.launcher.ui.theme.SaoColorScheme): KbStyle {
    val C = { v: Long -> androidx.compose.ui.graphics.Color(v) }
    val ff = when (font) {
        1 -> androidx.compose.ui.text.font.FontFamily.SansSerif
        2 -> androidx.compose.ui.text.font.FontFamily.Serif
        3 -> androidx.compose.ui.text.font.FontFamily.Monospace
        4 -> androidx.compose.ui.text.font.FontFamily.Cursive
        else -> com.aincrad.launcher.ui.theme.Rajdhani
    }
    val dp = { v: Int -> androidx.compose.ui.unit.Dp(v.toFloat()) }
    return when (theme) {
        1 -> KbStyle(C(0xFFD1D4DB), C(0xFFCDD0D7), C(0xFFFFFFFF), C(0xFF000000), C(0xFF6B6F78), C(0x00000000), C(0xFFABB0BA), C(0xFF000000), C(0xFF007AFF), C(0xFFFFFFFF), ff, scale, dp(6), keyShadow = true)
        2 -> KbStyle(C(0xFF2B2B2D), C(0xFF262628), C(0xFF6B6B6E), C(0xFFFFFFFF), C(0xFFBDBDC2), C(0x00000000), C(0xFF464649), C(0xFFFFFFFF), C(0xFF0A84FF), C(0xFFFFFFFF), ff, scale, dp(6), keyShadow = true)
        3 -> KbStyle(C(0xFF202124), C(0xFF202124), C(0xFF3C4043), C(0xFFE8EAED), C(0xFF9AA0A6), C(0x00000000), C(0xFF5F6368), C(0xFFE8EAED), C(0xFF8AB4F8), C(0xFF202124), ff, scale, dp(8))
        4 -> KbStyle(C(0xFF07070F), C(0xFF0D0B1E), C(0xFF12122A), C(0xFF00E5FF), C(0xFFFF4FD8), C(0xFF00E5FF), C(0xFF1C1340), C(0xFFFF4FD8), C(0xFFFF4FD8), C(0xFF07070F), ff, scale, dp(8))
        5 -> KbStyle(C(0xFFFCE4EC), C(0xFFF8BBD0), C(0xFFFFFFFF), C(0xFF880E4F), C(0xFFC2185B), C(0x33C2185B), C(0xFFF48FB1), C(0xFF880E4F), C(0xFFEC407A), C(0xFFFFFFFF), ff, scale, dp(12))
        6 -> KbStyle(C(0xFF000000), C(0xFF000000), C(0xFF141414), C(0xFFFFFFFF), C(0xFF8A8A8A), C(0xFF222222), C(0xFF0A0A0A), C(0xFFFFFFFF), C(0xFF00E5FF), C(0xFF000000), ff, scale, dp(8))
        7 -> KbStyle(C(0xFF5D4037), C(0xFF4E342E), C(0xFFD7CCC8), C(0xFF3E2723), C(0xFF6D4C41), C(0x553E2723), C(0xFF8D6E63), C(0xFFFFF8E1), C(0xFFFFB300), C(0xFF3E2723), ff, scale, dp(6), keyShadow = true)
        else -> KbStyle(sao.panelBackground, sao.panelBackgroundAlt, sao.fieldBackground, sao.textPrimary, sao.textSecondary, sao.separator, sao.buttonIdle, sao.buttonIdleIcon, sao.accent, sao.textOnAccent, ff, scale, dp(8))
    }
}
