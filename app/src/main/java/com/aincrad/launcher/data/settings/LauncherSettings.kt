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
    val favoriteKeys: List<String?> = List(FAVORITE_SLOTS) { null },
)

const val FAVORITE_SLOTS = 6
const val DEFAULT_PLAYER_NAME = "Player"

/** Pengaturan launcher yang persisten (DataStore Preferences). */
class LauncherSettings(context: Context) {

    private val store = context.applicationContext.saoDataStore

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
        if (slot !in 0 until FAVORITE_SLOTS) return
        store.edit { prefs ->
            val current = decodeFavorites(prefs[KEY_FAVORITES]).toMutableList()
            if (appKey != null) {
                // Satu aplikasi hanya boleh menempati satu slot.
                for (i in current.indices) if (current[i] == appKey) current[i] = null
            }
            current[slot] = appKey
            prefs[KEY_FAVORITES] = encodeFavorites(current)
        }
    }

    private fun decodeFavorites(raw: String?): List<String?> {
        val parts = raw?.split(SEPARATOR).orEmpty()
        return List(FAVORITE_SLOTS) { i -> parts.getOrNull(i)?.takeIf { it.isNotBlank() } }
    }

    private fun encodeFavorites(list: List<String?>): String =
        list.take(FAVORITE_SLOTS).joinToString(SEPARATOR) { it.orEmpty() }

    private companion object {
        const val SEPARATOR = "|"
        const val MAX_NAME_LENGTH = 16
        val KEY_PLAYER_NAME = stringPreferencesKey("player_name")
        val KEY_THEME = stringPreferencesKey("theme_id")
        val KEY_SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val KEY_SFX_MUTED = booleanPreferencesKey("sfx_muted")
        val KEY_FAVORITES = stringPreferencesKey("favorite_slots")
    }
}
