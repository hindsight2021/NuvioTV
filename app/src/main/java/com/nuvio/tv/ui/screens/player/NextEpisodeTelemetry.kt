package com.nuvio.tv.ui.screens.player

import androidx.compose.runtime.Immutable
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.Video
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Telemetry describing the stream selected or pre-resolved for the next episode.
 */
@Immutable
data class NextEpisodeStreamTelemetry(
    val sourceName: String?,
    val qualityTags: List<String>
)

/**
 * Describes where the next episode sits inside its season arc.
 */
@Immutable
data class NextEpisodeSeasonArc(
    val remainingInSeason: Int,
    val seasonTotalEpisodes: Int,
    val isSeasonFinale: Boolean,
    val isNewSeasonPremiere: Boolean
)

private const val TOKEN_START = "(?<![A-Za-z0-9])"
private const val TOKEN_END = "(?![A-Za-z0-9])"

private val RESOLUTION_4K_REGEX = Regex("""(?i)$TOKEN_START(?:2160p|4k|uhd)$TOKEN_END""")
private val RESOLUTION_1080P_REGEX = Regex("""(?i)$TOKEN_START(?:1080p|1080i|fhd)$TOKEN_END""")
private val RESOLUTION_720P_REGEX = Regex("""(?i)${TOKEN_START}720p$TOKEN_END""")

private val HDR_DV_REGEX = Regex("""(?i)$TOKEN_START(?:dolby[\s._-]*vision|dovi|dv)$TOKEN_END""")
private val HDR10_PLUS_REGEX = Regex("""(?i)$TOKEN_START(?:hdr10\+|hdr10[\s._-]*plus)$TOKEN_END""")
private val HDR10_REGEX = Regex("""(?i)$TOKEN_START(?:hdr10|hdr)$TOKEN_END""")

private val AUDIO_ATMOS_REGEX = Regex("""(?i)${TOKEN_START}atmos$TOKEN_END""")
private val AUDIO_TRUEHD_REGEX = Regex("""(?i)$TOKEN_START(?:true[\s._-]*hd)$TOKEN_END""")
private val AUDIO_DTS_HD_REGEX = Regex("""(?i)$TOKEN_START(?:dts[\s._-]*hd)$TOKEN_END""")
private val AUDIO_DTS_REGEX = Regex("""(?i)${TOKEN_START}dts$TOKEN_END""")
private val AUDIO_5_1_REGEX = Regex("""(?i)$TOKEN_START(?:5\.1|ddp5\.1|dd5\.1)$TOKEN_END""")

/**
 * Extracts up to three concise cinema quality tags (resolution, HDR, audio) from stream metadata.
 */
fun extractStreamQualityTags(
    name: String?,
    title: String?,
    description: String?,
    filename: String?
): List<String> {
    val combined = listOfNotNull(name, title, description, filename)
        .filter { it.isNotBlank() }
        .joinToString(separator = " ")

    if (combined.isEmpty()) return emptyList()

    val tags = ArrayList<String>(3)

    when {
        RESOLUTION_4K_REGEX.containsMatchIn(combined) -> tags.add("4K")
        RESOLUTION_1080P_REGEX.containsMatchIn(combined) -> tags.add("1080p")
        RESOLUTION_720P_REGEX.containsMatchIn(combined) -> tags.add("720p")
    }

    when {
        HDR_DV_REGEX.containsMatchIn(combined) -> tags.add("DV")
        HDR10_PLUS_REGEX.containsMatchIn(combined) -> tags.add("HDR10+")
        HDR10_REGEX.containsMatchIn(combined) -> tags.add("HDR10")
    }

    when {
        AUDIO_ATMOS_REGEX.containsMatchIn(combined) -> tags.add("ATMOS")
        AUDIO_TRUEHD_REGEX.containsMatchIn(combined) -> tags.add("TRUEHD")
        AUDIO_DTS_HD_REGEX.containsMatchIn(combined) -> tags.add("DTS-HD")
        AUDIO_DTS_REGEX.containsMatchIn(combined) -> tags.add("DTS")
        AUDIO_5_1_REGEX.containsMatchIn(combined) -> tags.add("5.1")
    }

    return tags.take(3)
}

fun extractStreamTelemetry(stream: Stream?): NextEpisodeStreamTelemetry? {
    if (stream == null) return null
    val source = (stream.name?.takeIf { it.isNotBlank() } ?: stream.addonName)
        .lineSequence()
        .firstOrNull { it.isNotBlank() }
        ?.trim()
        ?.takeIf { it.isNotBlank() }
    val tags = extractStreamQualityTags(
        name = stream.name,
        title = stream.title,
        description = stream.description,
        filename = stream.behaviorHints?.filename
    )
    if (source == null && tags.isEmpty()) return null
    return NextEpisodeStreamTelemetry(sourceName = source, qualityTags = tags)
}

/**
 * Computes where [nextSeason]/[nextEpisode] sits in its season arc.
 */
fun computeSeasonArc(
    videos: List<Video>,
    currentSeason: Int?,
    nextSeason: Int,
    nextEpisode: Int
): NextEpisodeSeasonArc? {
    val episodeNumbers = videos
        .asSequence()
        .filter { it.season == nextSeason }
        .mapNotNull { it.episode }
        .filter { it > 0 }
        .distinct()
        .sorted()
        .toList()

    if (episodeNumbers.isEmpty()) return null

    val seasonTotalEpisodes = episodeNumbers.size
    val remainingInSeason = episodeNumbers.count { it >= nextEpisode }.coerceAtLeast(1)
    val maxEpisode = episodeNumbers.last()
    val isSeasonFinale = seasonTotalEpisodes >= 2 && nextEpisode == maxEpisode
    val effectiveCurrentSeason = currentSeason ?: nextSeason
    val isNewSeasonPremiere = nextSeason > effectiveCurrentSeason && nextEpisode == 1

    return NextEpisodeSeasonArc(
        remainingInSeason = remainingInSeason,
        seasonTotalEpisodes = seasonTotalEpisodes,
        isSeasonFinale = isSeasonFinale,
        isNewSeasonPremiere = isNewSeasonPremiere
    )
}

/**
 * Formats the wall-clock time at which the next episode would finish if started now.
 */
fun formatFinishTimeClock(
    nowMillis: Long,
    runtimeMinutes: Int?,
    is24Hour: Boolean,
    timeZone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
): String? {
    if (runtimeMinutes == null || runtimeMinutes <= 0) return null

    val finishMillis = nowMillis + runtimeMinutes * 60_000L
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    val formatter = SimpleDateFormat(pattern, locale).apply {
        this.timeZone = timeZone
    }
    return formatter.format(Date(finishMillis))
}
