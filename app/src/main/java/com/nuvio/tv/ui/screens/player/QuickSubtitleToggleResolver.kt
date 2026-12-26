package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Subtitle
import java.util.Locale

/**
 * Pure, deterministic resolution logic for the one-click player subtitle toggle.
 *
 * Defaults to English Forced (embedded or external addon), falling back to English
 * (embedded or external addon) and auto-upgrading to an external Forced subtitle when
 * addon subtitles finish loading if no embedded Forced track existed.
 */
object QuickSubtitleToggleResolver {

    private const val BOUNDARY_START = "(?<![a-z0-9])"
    private const val BOUNDARY_END = "(?![a-z0-9])"

    private val FORCED_PHRASES: List<Regex> = listOf(
        Regex("""$BOUNDARY_START(?:forced|forzados?)$BOUNDARY_END""", RegexOption.IGNORE_CASE),
        Regex("""${BOUNDARY_START}foreign[\s._-]+(?:only|parts?|dialogue|audio)$BOUNDARY_END""", RegexOption.IGNORE_CASE),
        Regex("""${BOUNDARY_START}non[\s._-]*english$BOUNDARY_END""", RegexOption.IGNORE_CASE),
        Regex("""${BOUNDARY_START}signs[\s._-]*(?:and|&)[\s._-]*songs$BOUNDARY_END""", RegexOption.IGNORE_CASE),
    )

    private val SDH_PHRASES: List<Regex> = listOf(
        Regex("""${BOUNDARY_START}sdh$BOUNDARY_END""", RegexOption.IGNORE_CASE),
        Regex("""${BOUNDARY_START}hearing[\s._-]*impaired$BOUNDARY_END""", RegexOption.IGNORE_CASE),
        Regex("""${BOUNDARY_START}closed[\s._-]*caption(?:s)?$BOUNDARY_END""", RegexOption.IGNORE_CASE),
        Regex("""\[cc\]|\(cc\)""", RegexOption.IGNORE_CASE),
        Regex("""$BOUNDARY_START(?:hi|cc)$BOUNDARY_END""", RegexOption.IGNORE_CASE),
    )

    private val ENGLISH_FALLBACK_REGEX =
        Regex("""$BOUNDARY_START(?:english|eng|en)$BOUNDARY_END""", RegexOption.IGNORE_CASE)

    fun isForcedSubtitleMetadata(vararg fields: String?): Boolean =
        fields.any { field ->
            !field.isNullOrBlank() && FORCED_PHRASES.any { it.containsMatchIn(field) }
        }

    fun isSdhSubtitleMetadata(vararg fields: String?): Boolean =
        fields.any { field ->
            !field.isNullOrBlank() && SDH_PHRASES.any { it.containsMatchIn(field) }
        }

    sealed interface QuickSubtitleResolution {
        data object Disable : QuickSubtitleResolution

        data class SelectInternal(
            val trackIndex: Int,
            val isForced: Boolean,
            val shouldUpgradeToAddonForced: Boolean,
        ) : QuickSubtitleResolution

        data class SelectAddon(
            val subtitle: Subtitle,
            val isForced: Boolean,
        ) : QuickSubtitleResolution

        data object FetchAddonSubtitles : QuickSubtitleResolution
    }

    fun resolveQuickSubtitleToggle(
        subtitleTracks: List<TrackInfo>,
        addonSubtitles: List<Subtitle>,
        selectedSubtitleTrackIndex: Int,
        selectedAddonSubtitle: Subtitle?,
        targetLanguage: String = "en",
        addonSubtitlesLoading: Boolean = false,
        addonSubtitlesFetched: Boolean = false,
    ): QuickSubtitleResolution {
        // 1. Subtitles currently ON -> turn OFF in one click.
        if (selectedSubtitleTrackIndex >= 0 || selectedAddonSubtitle != null) {
            return QuickSubtitleResolution.Disable
        }

        // 2. Embedded forced track matching targetLanguage (default English).
        val embeddedForcedIndex = subtitleTracks.indexOfFirst { track ->
            isTrackForced(track) && trackMatchesLanguage(track, targetLanguage)
        }
        if (embeddedForcedIndex >= 0) {
            return QuickSubtitleResolution.SelectInternal(
                trackIndex = embeddedForcedIndex,
                isForced = true,
                shouldUpgradeToAddonForced = false,
            )
        }

        // 3. External/addon forced subtitle matching targetLanguage.
        val addonForced = findBestForcedAddonSubtitle(addonSubtitles, targetLanguage)
        if (addonForced != null) {
            return QuickSubtitleResolution.SelectAddon(
                subtitle = addonForced,
                isForced = true,
            )
        }

        // 4. Embedded regular track matching targetLanguage (preferring non-SDH first).
        // If external addon subtitles haven't finished loading yet, flag an automatic
        // upgrade to external Forced once they arrive.
        val embeddedTarget = subtitleTracks
            .withIndex()
            .filter { (_, track) -> !isTrackForced(track) && trackMatchesLanguage(track, targetLanguage) }
        if (embeddedTarget.isNotEmpty()) {
            val chosen = embeddedTarget.firstOrNull { (_, track) -> !isTrackSdh(track) }
                ?: embeddedTarget.first()
            return QuickSubtitleResolution.SelectInternal(
                trackIndex = chosen.index,
                isForced = false,
                shouldUpgradeToAddonForced = addonSubtitlesLoading || !addonSubtitlesFetched,
            )
        }

        // 5. External/addon regular subtitle matching targetLanguage (preferring non-SDH first).
        val addonTarget = addonSubtitles.filter { subtitleMatchesLanguage(it, targetLanguage) }
        if (addonTarget.isNotEmpty()) {
            val chosen = addonTarget.firstOrNull { !isAddonSdh(it) } ?: addonTarget.first()
            return QuickSubtitleResolution.SelectAddon(
                subtitle = chosen,
                isForced = false,
            )
        }

        // 6. Still loading or haven't fetched external addon subtitles yet -> fetch first.
        if (addonSubtitlesLoading || !addonSubtitlesFetched) {
            return QuickSubtitleResolution.FetchAddonSubtitles
        }

        // 7. Fallback to any forced embedded track, then first embedded track, then first addon subtitle.
        val anyForcedInternalIndex = subtitleTracks.indexOfFirst { isTrackForced(it) }
        if (anyForcedInternalIndex >= 0) {
            return QuickSubtitleResolution.SelectInternal(
                trackIndex = anyForcedInternalIndex,
                isForced = true,
                shouldUpgradeToAddonForced = false,
            )
        }
        if (subtitleTracks.isNotEmpty()) {
            return QuickSubtitleResolution.SelectInternal(
                trackIndex = 0,
                isForced = isTrackForced(subtitleTracks.first()),
                shouldUpgradeToAddonForced = false,
            )
        }
        if (addonSubtitles.isNotEmpty()) {
            val first = addonSubtitles.first()
            return QuickSubtitleResolution.SelectAddon(
                subtitle = first,
                isForced = isAddonForced(first),
            )
        }

        return QuickSubtitleResolution.FetchAddonSubtitles
    }

    /**
     * Finds the best forced external/addon subtitle for [targetLanguage], preferring non-SDH.
     */
    fun findBestForcedAddonSubtitle(
        addonSubtitles: List<Subtitle>,
        targetLanguage: String = "en",
    ): Subtitle? {
        val forced = addonSubtitles.filter { subtitle ->
            isAddonForced(subtitle) && subtitleMatchesLanguage(subtitle, targetLanguage)
        }
        if (forced.isEmpty()) return null
        return forced.firstOrNull { !isAddonSdh(it) } ?: forced.first()
    }

    fun isTrackForced(track: TrackInfo): Boolean =
        track.isForced || isForcedSubtitleMetadata(track.name, track.trackId, track.language)

    fun isAddonForced(subtitle: Subtitle): Boolean =
        isForcedSubtitleMetadata(subtitle.lang, subtitle.id, subtitle.url, subtitle.addonName)

    private fun isTrackSdh(track: TrackInfo): Boolean =
        isSdhSubtitleMetadata(track.name, track.trackId)

    private fun isAddonSdh(subtitle: Subtitle): Boolean =
        isSdhSubtitleMetadata(subtitle.lang, subtitle.id, subtitle.url, subtitle.addonName)

    private fun trackMatchesLanguage(track: TrackInfo, targetLanguage: String): Boolean {
        if (PlayerSubtitleUtils.matchesLanguageCode(track.language, targetLanguage)) return true
        val normalizedTarget = PlayerSubtitleUtils.normalizeLanguageCode(targetLanguage)
        val haystack = listOfNotNull(track.name, track.language, track.trackId)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        if (normalizedTarget == "en" && ENGLISH_FALLBACK_REGEX.containsMatchIn(haystack)) return true
        return false
    }

    private fun subtitleMatchesLanguage(subtitle: Subtitle, targetLanguage: String): Boolean {
        if (PlayerSubtitleUtils.matchesLanguageCode(subtitle.lang, targetLanguage)) return true
        val normalizedTarget = PlayerSubtitleUtils.normalizeLanguageCode(targetLanguage)
        val haystack = listOf(subtitle.lang, subtitle.id, subtitle.url, subtitle.addonName)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        if (normalizedTarget == "en" && ENGLISH_FALLBACK_REGEX.containsMatchIn(haystack)) return true
        return false
    }
}
