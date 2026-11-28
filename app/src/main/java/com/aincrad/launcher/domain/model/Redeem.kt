package com.aincrad.launcher.domain.model

import java.security.MessageDigest

enum class RedeemKind(val label: String) { DIAMOND("Diamond"), GOLD("Gold") }

data class RedeemCode(val sha256: String, val kind: RedeemKind, val amount: Long)

/**
 * Kode kupon. Hanya hash SHA-256 yang disimpan di APK (kode asli tidak tertulis di sini).
 * Catatan: ini game offline, jadi kode tetap bisa dibongkar oleh orang yang membedah APK.
 */
object RedeemCodes {
    private const val GM_HASH = "09b3c71cbbf85e6bb4d85de76e991f92e5d85491af1cff86bbb02cd2c29feb1f"

    val all = listOf(
        RedeemCode(GM_HASH, RedeemKind.DIAMOND, 1_000_000),
        RedeemCode(GM_HASH, RedeemKind.GOLD, 100_000_000),
    )

    fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun find(code: String, kind: RedeemKind): RedeemCode? {
        val hash = sha256(code.trim())
        return all.firstOrNull { it.sha256 == hash && it.kind == kind }
    }
}

/** Paket top-up Diamond (pembayaran asli belum tersedia). */
data class TopUpPack(val diamonds: Long, val bonus: Long, val priceLabel: String)

val TopUpPacks = listOf(
    TopUpPack(60, 0, "Rp 15.000"),
    TopUpPack(300, 30, "Rp 75.000"),
    TopUpPack(980, 120, "Rp 229.000"),
    TopUpPack(1_980, 300, "Rp 449.000"),
    TopUpPack(6_480, 1_200, "Rp 1.449.000"),
)

/** Format angka besar: 1.2K, 3.4M, 1.0B. */
fun formatAmount(value: Long): String = when {
    value >= 1_000_000_000 -> "%.1fB".format(value / 1_000_000_000.0)
    value >= 1_000_000 -> "%.1fM".format(value / 1_000_000.0)
    value >= 10_000 -> "%.1fK".format(value / 1_000.0)
    else -> "%,d".format(value)
}
