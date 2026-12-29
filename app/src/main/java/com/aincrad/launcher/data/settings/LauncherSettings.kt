package com.aincrad.launcher.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aincrad.launcher.domain.model.AppCategoryDef
import com.aincrad.launcher.domain.model.DefaultGestureMap
import com.aincrad.launcher.domain.model.GestureAction
import com.aincrad.launcher.domain.model.HomeGesture
import com.aincrad.launcher.ui.theme.SaoThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.saoDataStore: DataStore<Preferences> by preferencesDataStore(name = "sao_settings")

data class SettingsSnapshot(
    val playerName: String = DEFAULT_PLAYER_NAME,
    val themeId: SaoThemeId = SaoThemeId.AINCRAD_CLASSIC,
    val sfxVolume: Float = 0.8f,
    val sfxMuted: Boolean = false,
    /** Panjang selalu [FAVORITE_SLOTS]; null = slot kosong. Isi = AppInfo.key. */
    val favoriteKeys: List<String?> = emptyList(),
    /** Kategori buatan pengguna, berurutan. */
    val customCategories: List<AppCategoryDef> = emptyList(),
    /** Nama baru untuk kategori bawaan (id → nama). */
    val categoryRenames: Map<String, String> = emptyMap(),
    /** Kategori manual per aplikasi (AppInfo.key → id kategori). */
    val appCategoryOverrides: Map<String, String> = emptyMap(),
    val gestures: Map<HomeGesture, GestureAction> = DefaultGestureMap,
    val hideNavBar: Boolean = false,
    val hideStatusBar: Boolean = false,
    /** Buka versi SAO saat menekan Telepon/Pesan/Kamera/Galeri/Browser/Musik bawaan. */
    val saoApps: Boolean = true,
    /** Shortcut aplikasi di layar utama (AppInfo.key), berurutan. */
    val homeShortcuts: List<String> = emptyList(),
    /** Menu samping di kanan layar (default kiri). */
    val sidebarRight: Boolean = false,
    /** Layar utama: 1 tombol Home + popup sarang lebah. false = dock biasa. */
    val honeycomb: Boolean = true,
    /** Skala ikon layar utama 0.8..1.3. */
    val iconScale: Float = 1f,
    /** Tampilkan teks petunjuk gesture di bawah. */
    val showHint: Boolean = true,
    val homeStyle: HomeStyle = HomeStyle(),
    val gesture: GestureCfg = GestureCfg(),
    val organizer: Organizer = Organizer(),
)

/** Jumlah slot Sword Skill minimum yang ditampilkan. */
const val FAVORITE_SLOTS = 6

/** Batas teknis slot Sword Skill (praktis tanpa batas). */
const val FAVORITE_MAX = 500
const val DEFAULT_PLAYER_NAME = "Player"
const val MAX_HOME_SHORTCUTS = 200

/** Pengaturan launcher yang persisten (DataStore Preferences). */
class LauncherSettings(context: Context) {

    private val store = context.applicationContext.saoDataStore
    /** Salinan transparansi menu untuk menu SAO melayang (service aksesibilitas, proses sama tapi tanpa DataStore). */
    private val uiPrefs = context.applicationContext.getSharedPreferences("sao_ui", Context.MODE_PRIVATE)

    val settings: Flow<SettingsSnapshot> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            SettingsSnapshot(
                playerName = prefs[KEY_PLAYER_NAME]?.takeIf { it.isNotBlank() } ?: DEFAULT_PLAYER_NAME,
                themeId = prefs[KEY_THEME]?.let { name -> SaoThemeId.entries.firstOrNull { it.name == name } }
                    ?: SaoThemeId.AINCRAD_CLASSIC,
                sfxVolume = (prefs[KEY_SFX_VOLUME] ?: 0.8f).coerceIn(0f, 1f),
                sfxMuted = prefs[KEY_SFX_MUTED] ?: false,
                favoriteKeys = decodeFavorites(prefs[KEY_FAVORITES]),
                customCategories = decodePairs(prefs[KEY_CUSTOM_CATS]).map { (id, name) -> AppCategoryDef(id, name, isCustom = true) },
                categoryRenames = decodePairs(prefs[KEY_CAT_RENAMES]).toMap(),
                appCategoryOverrides = decodePairs(prefs[KEY_APP_CATS]).toMap(),
                gestures = DefaultGestureMap + decodePairs(prefs[KEY_GESTURES]).mapNotNull { (g, a) ->
                    val gesture = HomeGesture.entries.firstOrNull { it.name == g } ?: return@mapNotNull null
                    val action = GestureAction.entries.firstOrNull { it.name == a } ?: return@mapNotNull null
                    gesture to action
                },
                hideNavBar = prefs[KEY_HIDE_NAV] ?: false,
                hideStatusBar = prefs[KEY_HIDE_STATUS] ?: false,
                saoApps = prefs[KEY_SAO_APPS] ?: true,
                homeShortcuts = prefs[KEY_HOME_SHORTCUTS]?.split(PAIR_SEP)?.filter { it.isNotBlank() }.orEmpty(),
                sidebarRight = prefs[KEY_SIDEBAR_RIGHT] ?: false,
                honeycomb = prefs[KEY_HONEYCOMB] ?: true,
                iconScale = prefs[KEY_ICON_SCALE] ?: 1f,
                showHint = prefs[KEY_SHOW_HINT] ?: true,
                homeStyle = HomeStyle.decode(prefs[KEY_HOME_STYLE]),
                gesture = GestureCfg.decode(prefs[KEY_GESTURE_CFG]),
                organizer = Organizer.decode(prefs[KEY_ORGANIZER]),
            )
        }

    suspend fun setPlayerName(name: String) {
        store.edit { it[KEY_PLAYER_NAME] = name.trim().take(MAX_NAME_LENGTH) }
    }

    suspend fun setTheme(themeId: SaoThemeId) {
        store.edit { it[KEY_THEME] = themeId.name }
    }

    suspend fun setSfxVolume(volume: Float) {
        store.edit { it[KEY_SFX_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSfxMuted(muted: Boolean) {
        store.edit { it[KEY_SFX_MUTED] = muted }
    }

    suspend fun setFavorite(slot: Int, appKey: String?) {
        if (slot !in 0 until FAVORITE_MAX) return
        store.edit { prefs ->
            val current = decodeFavorites(prefs[KEY_FAVORITES]).toMutableList()
            if (appKey != null) {
                // Satu aplikasi hanya boleh menempati satu slot.
                for (i in current.indices) if (current[i] == appKey) current[i] = null
            }
            while (current.size <= slot) current.add(null)
            current[slot] = appKey
            prefs[KEY_FAVORITES] = encodeFavorites(current)
        }
    }

    // ---------------- Kategori ----------------

    /** @return id kategori baru. */
    suspend fun addCategory(name: String): String {
        val id = "c_${System.currentTimeMillis()}"
        store.edit { prefs ->
            val list = decodePairs(prefs[KEY_CUSTOM_CATS]) + (id to cleanName(name))
            prefs[KEY_CUSTOM_CATS] = encodePairs(list)
        }
        return id
    }

    suspend fun renameCategory(id: String, name: String) {
        val clean = cleanName(name)
        store.edit { prefs ->
            val custom = decodePairs(prefs[KEY_CUSTOM_CATS])
            if (custom.any { it.first == id }) {
                prefs[KEY_CUSTOM_CATS] = encodePairs(custom.map { if (it.first == id) id to clean else it })
            } else {
                val renames = decodePairs(prefs[KEY_CAT_RENAMES]).toMap().toMutableMap()
                renames[id] = clean
                prefs[KEY_CAT_RENAMES] = encodePairs(renames.toList())
            }
        }
    }

    /** Hapus kategori buatan; aplikasi di dalamnya kembali ke kategori otomatis. */
    suspend fun deleteCategory(id: String) {
        store.edit { prefs ->
            prefs[KEY_CUSTOM_CATS] = encodePairs(decodePairs(prefs[KEY_CUSTOM_CATS]).filter { it.first != id })
            prefs[KEY_APP_CATS] = encodePairs(decodePairs(prefs[KEY_APP_CATS]).filter { it.second != id })
        }
    }

    /** categoryId null = kembali ke kategori otomatis. */
    suspend fun setAppCategory(appKey: String, categoryId: String?) {
        store.edit { prefs ->
            val map = decodePairs(prefs[KEY_APP_CATS]).toMap().toMutableMap()
            if (categoryId == null) map.remove(appKey) else map[appKey] = categoryId
            prefs[KEY_APP_CATS] = encodePairs(map.toList())
        }
    }

    // ---------------- Gesture & tampilan ----------------

    suspend fun setGesture(gesture: HomeGesture, action: GestureAction) {
        store.edit { prefs ->
            val map = decodePairs(prefs[KEY_GESTURES]).toMap().toMutableMap()
            map[gesture.name] = action.name
            prefs[KEY_GESTURES] = encodePairs(map.toList())
        }
    }

    suspend fun setHideNavBar(hide: Boolean) {
        store.edit { it[KEY_HIDE_NAV] = hide }
    }

    suspend fun setHideStatusBar(hide: Boolean) {
        store.edit { it[KEY_HIDE_STATUS] = hide }
    }

    suspend fun setSaoApps(on: Boolean) {
        store.edit { it[KEY_SAO_APPS] = on }
    }

    suspend fun setSidebarRight(on: Boolean) { store.edit { it[KEY_SIDEBAR_RIGHT] = on } }
    suspend fun setHoneycomb(on: Boolean) { store.edit { it[KEY_HONEYCOMB] = on } }
    suspend fun setIconScale(v: Float) { store.edit { it[KEY_ICON_SCALE] = v.coerceIn(0.8f, 1.3f) } }
    suspend fun setShowHint(on: Boolean) { store.edit { it[KEY_SHOW_HINT] = on } }
    suspend fun setHomeStyle(s: HomeStyle) { store.edit { it[KEY_HOME_STYLE] = s.encode() } }
    suspend fun setGestureCfg(g: GestureCfg) { store.edit { it[KEY_GESTURE_CFG] = g.encode() } }
    suspend fun updateOrganizer(f: (Organizer) -> Organizer) {
        store.edit {
            val o = f(Organizer.decode(it[KEY_ORGANIZER]))
            it[KEY_ORGANIZER] = o.encode()
            uiPrefs.edit().putFloat("menu_opacity", o.menuOpacity).apply()
        }
    }

    // ---------------- Shortcut layar utama ----------------

    /** Pindahkan shortcut ke posisi tertentu (drag & drop). */
    suspend fun reorderHomeShortcuts(visible: List<String>) {
        store.edit { prefs ->
            val list = prefs[KEY_HOME_SHORTCUTS]?.split(PAIR_SEP)?.filter { it.isNotBlank() }.orEmpty()
            // Pintasan yang aplikasinya sedang tidak tersedia tetap di tempatnya
            val next = visible.filter { it in list }.iterator()
            val moving = visible.toSet()
            prefs[KEY_HOME_SHORTCUTS] = list.map { if (it in moving && next.hasNext()) next.next() else it }.joinToString(PAIR_SEP)
        }
    }

    /** Geser posisi shortcut (delta -1 = ke kiri, +1 = ke kanan). */
    suspend fun moveHomeShortcut(appKey: String, delta: Int) {
        store.edit { prefs ->
            val list = prefs[KEY_HOME_SHORTCUTS]?.split(PAIR_SEP)?.filter { it.isNotBlank() }.orEmpty().toMutableList()
            val i = list.indexOf(appKey)
            val j = i + delta
            if (i >= 0 && j in list.indices) {
                list.removeAt(i); list.add(j, appKey)
                prefs[KEY_HOME_SHORTCUTS] = list.joinToString(PAIR_SEP)
            }
        }
    }

    /** @return false bila sudah penuh atau sudah ada. */
    suspend fun addHomeShortcut(appKey: String): Boolean {
        var ok = false
        store.edit { prefs ->
            val list = prefs[KEY_HOME_SHORTCUTS]?.split(PAIR_SEP)?.filter { it.isNotBlank() }.orEmpty()
            if (appKey !in list && list.size < MAX_HOME_SHORTCUTS) {
                prefs[KEY_HOME_SHORTCUTS] = (list + appKey).joinToString(PAIR_SEP)
                ok = true
            }
        }
        return ok
    }

    suspend fun removeHomeShortcut(appKey: String) {
        store.edit { prefs ->
            val list = prefs[KEY_HOME_SHORTCUTS]?.split(PAIR_SEP)?.filter { it.isNotBlank() }.orEmpty()
            prefs[KEY_HOME_SHORTCUTS] = (list - appKey).joinToString(PAIR_SEP)
        }
    }

    private fun cleanName(name: String): String =
        name.replace(PAIR_SEP, "").replace(KV_SEP, "").trim().take(MAX_CATEGORY_LENGTH).ifBlank { "Kategori" }

    private fun decodePairs(raw: String?): List<Pair<String, String>> =
        raw.orEmpty().split(PAIR_SEP).mapNotNull { part ->
            val idx = part.indexOf(KV_SEP)
            if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + KV_SEP.length)
        }

    private fun encodePairs(list: List<Pair<String, String>>): String =
        list.joinToString(PAIR_SEP) { "${it.first}$KV_SEP${it.second}" }

    private fun decodeFavorites(raw: String?): List<String?> {
        val parts = raw?.split(SEPARATOR).orEmpty()
        return parts.map { it.takeIf { p -> p.isNotBlank() } }.dropLastWhile { it == null }
    }

    private fun encodeFavorites(list: List<String?>): String =
        list.dropLastWhile { it == null }.take(FAVORITE_MAX).joinToString(SEPARATOR) { it.orEmpty() }

    private companion object {
        const val SEPARATOR = "|"
        const val MAX_NAME_LENGTH = 16
        const val MAX_CATEGORY_LENGTH = 14
        const val PAIR_SEP = "\u001E"
        const val KV_SEP = "\u001F"
        val KEY_CUSTOM_CATS = stringPreferencesKey("custom_categories")
        val KEY_CAT_RENAMES = stringPreferencesKey("category_renames")
        val KEY_APP_CATS = stringPreferencesKey("app_category_overrides")
        val KEY_GESTURES = stringPreferencesKey("gestures")
        val KEY_HIDE_NAV = booleanPreferencesKey("hide_nav_bar")
        val KEY_HIDE_STATUS = booleanPreferencesKey("hide_status_bar")
        val KEY_SAO_APPS = booleanPreferencesKey("sao_apps")
        val KEY_SIDEBAR_RIGHT = booleanPreferencesKey("sidebar_right")
        val KEY_HONEYCOMB = booleanPreferencesKey("home_honeycomb")
        val KEY_ICON_SCALE = androidx.datastore.preferences.core.floatPreferencesKey("icon_scale")
        val KEY_SHOW_HINT = booleanPreferencesKey("show_hint")
        val KEY_HOME_STYLE = stringPreferencesKey("home_style")
        val KEY_GESTURE_CFG = stringPreferencesKey("gesture_cfg")
        val KEY_ORGANIZER = stringPreferencesKey("organizer")
        val KEY_HOME_SHORTCUTS = stringPreferencesKey("home_shortcuts")
        val KEY_PLAYER_NAME = stringPreferencesKey("player_name")
        val KEY_THEME = stringPreferencesKey("theme_id")
        val KEY_SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val KEY_SFX_MUTED = booleanPreferencesKey("sfx_muted")
        val KEY_FAVORITES = stringPreferencesKey("favorite_slots")
    }
}
