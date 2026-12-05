package com.aincrad.launcher.data.settings

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pengaturan "Filter, Urutan & Visibilitas": sembunyikan aplikasi/kontak, urutan daftar,
 * folder kontak, urutan & visibilitas tombol menu utama, satuan suhu.
 */
data class Organizer(
    val hiddenApps: Set<String> = emptySet(),
    /** 0 A–Z, 1 Z–A, 2 menurut kategori, 3 terbaru dibuka dulu. */
    val appSort: Int = 0,
    val hiddenContacts: Set<Long> = emptySet(),
    /** 0 A–Z, 1 Z–A. */
    val contactSort: Int = 0,
    /** 0 semua, 1 hanya bernomor, 2 hanya yang punya foto. */
    val contactFilter: Int = 0,
    /** Nama folder kontak (berurutan). */
    val contactFolders: List<String> = emptyList(),
    /** id kontak → nama folder. */
    val contactFolderOf: Map<Long, String> = emptyMap(),
    /** Urutan tombol menu (nama SaoMenuCategory); kosong = bawaan. */
    val menuOrder: List<String> = emptyList(),
    val menuHidden: Set<String> = emptySet(),
    val fahrenheit: Boolean = false,
    /** Kepekatan latar menu/panel (0.3 = sangat transparan, 1 = sesuai tema). Juga dipakai menu SAO melayang. */
    val menuOpacity: Float = 0.62f,
    /** Kualitas grafik: 0 Hemat, 1 Seimbang, 2 Tinggi. */
    val gfxQuality: Int = 1,
    /** Batas FPS layar launcher/game: 30 atau 60. */
    val fpsCap: Int = 60,
) {
    fun encode(): String = JSONObject().apply {
        put("ha", JSONArray(hiddenApps.toList()))
        put("as", appSort)
        put("hc", JSONArray(hiddenContacts.toList()))
        put("cs", contactSort)
        put("cf", contactFilter)
        put("fo", JSONArray(contactFolders))
        put("fm", JSONObject().apply { contactFolderOf.forEach { (k, v) -> put(k.toString(), v) } })
        put("mo", JSONArray(menuOrder))
        put("mh", JSONArray(menuHidden.toList()))
        put("f", fahrenheit)
        put("mop", menuOpacity.toDouble())
        put("gq", gfxQuality)
        put("fps", fpsCap)
    }.toString()

    companion object {
        fun decode(raw: String?): Organizer {
            if (raw.isNullOrBlank()) return Organizer()
            return runCatching {
                val j = JSONObject(raw)
                fun strs(k: String) = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                Organizer(
                    hiddenApps = strs("ha").toSet(),
                    appSort = j.optInt("as"),
                    hiddenContacts = j.optJSONArray("hc")?.let { a -> (0 until a.length()).map { a.getLong(it) } }.orEmpty().toSet(),
                    contactSort = j.optInt("cs"),
                    contactFilter = j.optInt("cf"),
                    contactFolders = strs("fo"),
                    contactFolderOf = j.optJSONObject("fm")?.let { o -> o.keys().asSequence().mapNotNull { k -> k.toLongOrNull()?.let { it to o.getString(k) } }.toMap() }.orEmpty(),
                    menuOrder = strs("mo"),
                    menuHidden = strs("mh").toSet(),
                    fahrenheit = j.optBoolean("f"),
                    menuOpacity = j.optDouble("mop", 0.62).toFloat().coerceIn(0.3f, 1f),
                    gfxQuality = j.optInt("gq", 1).coerceIn(0, 2),
                    fpsCap = if (j.optInt("fps", 60) <= 30) 30 else 60,
                )
            }.getOrDefault(Organizer())
        }
    }
}
