package com.nuvio.tv.retrotv.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nuvio.tv.retrotv.model.RetroAspectMode
import com.nuvio.tv.retrotv.model.RetroCrtPreset
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.model.RetroTvSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.retroTvDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "retro_tv_settings"
)

@Singleton
class RetroTvSettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore: DataStore<Preferences> = context.retroTvDataStore

    val settings: Flow<RetroTvSettings> = dataStore.data.map { prefs ->
        val defaults = RetroTvSettings()
        RetroTvSettings(
            crtPreset = prefs[KEY_CRT_PRESET]
                ?.let { runCatching { RetroCrtPreset.valueOf(it) }.getOrNull() }
                ?: defaults.crtPreset,
            aspectMode = prefs[KEY_ASPECT_MODE]
                ?.let { runCatching { RetroAspectMode.valueOf(it) }.getOrNull() }
                ?: defaults.aspectMode,
            soundEffectsEnabled = prefs[KEY_SOUND_EFFECTS] ?: defaults.soundEffectsEnabled,
            crtHumEnabled = prefs[KEY_CRT_HUM] ?: defaults.crtHumEnabled,
            seasonMode = prefs[KEY_SEASON_MODE]
                ?.let { runCatching { RetroSeasonMode.valueOf(it) }.getOrNull() }
                ?: defaults.seasonMode,
            lastChannelNumber = prefs[KEY_LAST_CHANNEL] ?: defaults.lastChannelNumber,
            retroVolume = (prefs[KEY_RETRO_VOLUME] ?: defaults.retroVolume).coerceIn(0f, 1f)
        )
    }

    suspend fun setCrtPreset(value: RetroCrtPreset) {
        dataStore.edit { it[KEY_CRT_PRESET] = value.name }
    }

    suspend fun setAspectMode(value: RetroAspectMode) {
        dataStore.edit { it[KEY_ASPECT_MODE] = value.name }
    }

    suspend fun setSoundEffectsEnabled(value: Boolean) {
        dataStore.edit { it[KEY_SOUND_EFFECTS] = value }
    }

    suspend fun setCrtHumEnabled(value: Boolean) {
        dataStore.edit { it[KEY_CRT_HUM] = value }
    }

    suspend fun setSeasonMode(value: RetroSeasonMode) {
        dataStore.edit { it[KEY_SEASON_MODE] = value.name }
    }

    suspend fun setLastChannelNumber(value: Int) {
        dataStore.edit { it[KEY_LAST_CHANNEL] = value }
    }

    suspend fun setRetroVolume(value: Float) {
        dataStore.edit { it[KEY_RETRO_VOLUME] = value.coerceIn(0f, 1f) }
    }

    private companion object {
        val KEY_CRT_PRESET = stringPreferencesKey("crt_preset")
        val KEY_ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val KEY_SOUND_EFFECTS = booleanPreferencesKey("sound_effects_enabled")
        val KEY_CRT_HUM = booleanPreferencesKey("crt_hum_enabled")
        val KEY_SEASON_MODE = stringPreferencesKey("season_mode")
        val KEY_LAST_CHANNEL = intPreferencesKey("last_channel_number")
        val KEY_RETRO_VOLUME = floatPreferencesKey("retro_volume")
    }
}
