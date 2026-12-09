package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ProgressBarSkin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.wavuDataStore by preferencesDataStore(name = "wavu_preferences")

data class WavuSettings(
    val skin: ProgressBarSkin = ProgressBarSkin.SAKURA_RUN,
    val dynamicAlbumAccent: Boolean = true,
    val animeDaylightStage: Boolean = true,
    val darkMode: Boolean = false,
    val recentTrackIds: List<Long> = emptyList(),
)

class WavuPreferencesRepository(private val context: Context) {

    private object Keys {
        val SKIN = stringPreferencesKey("progress_skin")
        val DYNAMIC_ACCENT = booleanPreferencesKey("dynamic_album_accent")
        val ANIME_DAYLIGHT = booleanPreferencesKey("anime_daylight_stage")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val RECENT_IDS = stringPreferencesKey("recent_track_ids")
    }

    val settings: Flow<WavuSettings> = context.wavuDataStore.data.map { prefs ->
        val recentIds = prefs[Keys.RECENT_IDS]
            ?.split(',')
            ?.mapNotNull { it.toLongOrNull() }
            ?: emptyList()
        WavuSettings(
            skin = ProgressBarSkin.fromId(prefs[Keys.SKIN]),
            dynamicAlbumAccent = prefs[Keys.DYNAMIC_ACCENT] ?: true,
            animeDaylightStage = prefs[Keys.ANIME_DAYLIGHT] ?: true,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            recentTrackIds = recentIds,
        )
    }

    suspend fun setSkin(skin: ProgressBarSkin) {
        context.wavuDataStore.edit { it[Keys.SKIN] = skin.id }
    }

    suspend fun setDynamicAccent(enabled: Boolean) {
        context.wavuDataStore.edit { it[Keys.DYNAMIC_ACCENT] = enabled }
    }

    suspend fun setAnimeDaylightStage(enabled: Boolean) {
        context.wavuDataStore.edit { it[Keys.ANIME_DAYLIGHT] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.wavuDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun recordRecentTrack(trackId: Long) {
        context.wavuDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_IDS]
                ?.split(',')
                ?.mapNotNull { it.toLongOrNull() }
                ?.filter { it != trackId }
                ?: emptyList()
            val updated = (listOf(trackId) + current).take(12)
            prefs[Keys.RECENT_IDS] = updated.joinToString(",")
        }
    }
}
