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
        val migrated = prefs[KEY_POST_XMAS_2027_MIGRATED] ?: false
        val storedSeason = prefs[KEY_SEASON_MODE]
            ?.let { runCatching { RetroSeasonMode.valueOf(it) }.getOrNull() }
        // Explicit post-Christmas 2027 migration: if not yet migrated and stored season was
        // AUTO or unset, present CLASSIC immediately while keeping HOLIDAY/AUTO selectable.
        val resolvedSeason = when {
            !migrated && (storedSeason == null || storedSeason == RetroSeasonMode.AUTO) -> RetroSeasonMode.CLASSIC
            storedSeason != null -> storedSeason
            else -> defaults.seasonMode
        }
        val twYear = prefs[KEY_TIMEWARP_YEAR]?.takeIf { it in 1990..2005 }
        RetroTvSettings(
            crtPreset = prefs[KEY_CRT_PRESET]
                ?.let { runCatching { RetroCrtPreset.valueOf(it) }.getOrNull() }
                ?: defaults.crtPreset,
            aspectMode = prefs[KEY_ASPECT_MODE]
                ?.let { runCatching { RetroAspectMode.valueOf(it) }.getOrNull() }
                ?: defaults.aspectMode,
            soundEffectsEnabled = prefs[KEY_SOUND_EFFECTS] ?: defaults.soundEffectsEnabled,
            crtHumEnabled = prefs[KEY_CRT_HUM] ?: defaults.crtHumEnabled,
            seasonMode = resolvedSeason,
            lastChannelNumber = prefs[KEY_LAST_CHANNEL] ?: defaults.lastChannelNumber,
            retroVolume = (prefs[KEY_RETRO_VOLUME] ?: defaults.retroVolume).coerceIn(0f, 1f),
            postXmas2027Migrated = migrated,
            timewarpYearOverride = twYear,
            sickDayFamilyMode = prefs[KEY_SICK_DAY_FAMILY_MODE] ?: defaults.sickDayFamilyMode,
            sitcomverseDiscoveryMode = prefs[KEY_SITCOMVERSE_DISCOVERY] ?: defaults.sitcomverseDiscoveryMode,
            hindsightAutoplayOptIn = prefs[KEY_HINDSIGHT_AUTOPLAY] ?: defaults.hindsightAutoplayOptIn,
            hindsightLoungeMode = prefs[KEY_HINDSIGHT_LOUNGE] ?: defaults.hindsightLoungeMode,
            hindsightHaLightingOptIn = prefs[KEY_HINDSIGHT_HA_LIGHTING] ?: defaults.hindsightHaLightingOptIn,
            reducedMotion = prefs[KEY_REDUCED_MOTION] ?: defaults.reducedMotion,
            channelZeroIdentityOverride = prefs[KEY_CHANNEL_ZERO_OVERRIDE]?.takeIf { it.isNotBlank() },
            nfbEveningLgbtqBlockEnabled = prefs[KEY_NFB_EVENING_LGBTQ] ?: defaults.nfbEveningLgbtqBlockEnabled,
            pluto90sCommercialsEnabled = prefs[KEY_PLUTO_90S_COMMERCIALS] ?: defaults.pluto90sCommercialsEnabled
        )
    }

    /**
     * One-time persistent migration exiting the holiday auto-selection into the 2027 Classic Dial.
     * Leaves HOLIDAY and AUTO explicitly re-selectable by the user for future Christmas seasons.
     */
    suspend fun ensurePostXmas2027Migration() {
        dataStore.edit { prefs ->
            if (prefs[KEY_POST_XMAS_2027_MIGRATED] != true) {
                val stored = prefs[KEY_SEASON_MODE]
                if (stored == null || stored == RetroSeasonMode.AUTO.name) {
                    prefs[KEY_SEASON_MODE] = RetroSeasonMode.CLASSIC.name
                }
                prefs[KEY_POST_XMAS_2027_MIGRATED] = true
            }
        }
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
        dataStore.edit {
            it[KEY_SEASON_MODE] = value.name
            it[KEY_POST_XMAS_2027_MIGRATED] = true
        }
    }

    suspend fun setLastChannelNumber(value: Int) {
        dataStore.edit { it[KEY_LAST_CHANNEL] = value }
    }

    suspend fun setRetroVolume(value: Float) {
        dataStore.edit { it[KEY_RETRO_VOLUME] = value.coerceIn(0f, 1f) }
    }

    suspend fun setTimewarpYearOverride(year: Int?) {
        dataStore.edit {
            if (year == null || year !in 1990..2005) it.remove(KEY_TIMEWARP_YEAR)
            else it[KEY_TIMEWARP_YEAR] = year
        }
    }

    suspend fun setSickDayFamilyMode(enabled: Boolean) {
        dataStore.edit { it[KEY_SICK_DAY_FAMILY_MODE] = enabled }
    }

    suspend fun setSitcomverseDiscoveryMode(enabled: Boolean) {
        dataStore.edit { it[KEY_SITCOMVERSE_DISCOVERY] = enabled }
    }

    suspend fun setHindsightAutoplayOptIn(enabled: Boolean) {
        dataStore.edit { it[KEY_HINDSIGHT_AUTOPLAY] = enabled }
    }

    suspend fun setHindsightLoungeMode(enabled: Boolean) {
        dataStore.edit { it[KEY_HINDSIGHT_LOUNGE] = enabled }
    }

    suspend fun setHindsightHaLightingOptIn(enabled: Boolean) {
        dataStore.edit { it[KEY_HINDSIGHT_HA_LIGHTING] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        dataStore.edit { it[KEY_REDUCED_MOTION] = enabled }
    }

    suspend fun setChannelZeroIdentityOverride(identityId: String?) {
        dataStore.edit {
            if (identityId.isNullOrBlank()) it.remove(KEY_CHANNEL_ZERO_OVERRIDE)
            else it[KEY_CHANNEL_ZERO_OVERRIDE] = identityId
        }
    }

    suspend fun setNfbEveningLgbtqBlockEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NFB_EVENING_LGBTQ] = enabled }
    }

    suspend fun setPluto90sCommercialsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_PLUTO_90S_COMMERCIALS] = enabled }
    }

    private companion object {
        val KEY_CRT_PRESET = stringPreferencesKey("crt_preset")
        val KEY_ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val KEY_SOUND_EFFECTS = booleanPreferencesKey("sound_effects_enabled")
        val KEY_CRT_HUM = booleanPreferencesKey("crt_hum_enabled")
        val KEY_SEASON_MODE = stringPreferencesKey("season_mode")
        val KEY_LAST_CHANNEL = intPreferencesKey("last_channel_number")
        val KEY_RETRO_VOLUME = floatPreferencesKey("retro_volume")
        val KEY_POST_XMAS_2027_MIGRATED = booleanPreferencesKey("post_xmas_2027_migrated")
        val KEY_TIMEWARP_YEAR = intPreferencesKey("timewarp_year_override")
        val KEY_SICK_DAY_FAMILY_MODE = booleanPreferencesKey("sick_day_family_mode")
        val KEY_SITCOMVERSE_DISCOVERY = booleanPreferencesKey("sitcomverse_discovery_mode")
        val KEY_HINDSIGHT_AUTOPLAY = booleanPreferencesKey("hindsight_autoplay_opt_in")
        val KEY_HINDSIGHT_LOUNGE = booleanPreferencesKey("hindsight_lounge_mode")
        val KEY_HINDSIGHT_HA_LIGHTING = booleanPreferencesKey("hindsight_ha_lighting_opt_in")
        val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val KEY_CHANNEL_ZERO_OVERRIDE = stringPreferencesKey("channel_zero_identity_override")
        val KEY_NFB_EVENING_LGBTQ = booleanPreferencesKey("nfb_evening_lgbtq_block")
        val KEY_PLUTO_90S_COMMERCIALS = booleanPreferencesKey("pluto_90s_commercials_enabled")
    }
}
