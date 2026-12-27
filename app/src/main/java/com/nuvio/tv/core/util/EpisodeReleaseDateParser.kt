package com.nuvio.tv.core.util

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import kotlin.math.abs

private val ISO_DATE_PATTERN = Regex("(?<!\\d)\\d{4}-\\d{2}-\\d{2}(?!\\d)")

internal const val BROADCAST_AIR_BUFFER_HOURS = 0L
internal const val POST_BROADCAST_AIR_BUFFER_HOURS = 1L

/**
 * Converts timestamped episode releases into the viewer's local calendar date. Plain dates have
 * no timezone information and are preserved as supplied by the provider.
 */
internal fun parseEpisodeReleaseLocalDate(
    raw: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): LocalDate? {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null

    return runCatching { LocalDate.parse(value) }.getOrNull()
        ?: parseExplicitReleaseInstant(value)?.atZone(zoneId)?.toLocalDate()
        ?: runCatching { LocalDateTime.parse(value).toLocalDate() }.getOrNull()
        ?: parseEmbeddedReleaseDate(value)
}

/**
 * Returns whether a known release has been reached. Zoned timestamps use their exact instant,
 * while date-only values use UTC midnight. A local timestamp without a zone is interpreted in
 * the viewer's timezone.
 *
 * A post-broadcast buffer (default 1 hour) is applied so that episodes only evaluate as aired
 * after broadcast playback has ended and the streaming release is available.
 */
internal fun isEpisodeReleaseAired(
    raw: String?,
    clock: Clock = Clock.systemDefaultZone(),
    airBufferHours: Long = 0L,
    postAirBufferHours: Long = 0L
): Boolean? {
    val releaseInstant = parseEpisodeReleaseInstant(raw, clock.zone) ?: return null
    val availableInstant = if (postAirBufferHours > 0L) {
        releaseInstant.plus(Duration.ofHours(postAirBufferHours))
    } else {
        releaseInstant
    }
    return if (airBufferHours > 0L) {
        !availableInstant.isAfter(clock.instant().plus(Duration.ofHours(airBufferHours)))
    } else {
        !clock.instant().isBefore(availableInstant)
    }
}

internal fun parseEpisodeReleaseInstant(
    raw: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): Instant? {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val key = ReleaseInstantKey(value, zoneId)
    synchronized(releaseInstantCache) {
        releaseInstantCache[key]?.let { return it.instant }
    }
    val instant = parseExplicitReleaseInstant(value)
        ?: runCatching { LocalDateTime.parse(value).atZone(zoneId).toInstant() }.getOrNull()
        ?: runCatching { LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull()
        ?: parseEmbeddedReleaseDate(value)?.atStartOfDay(ZoneOffset.UTC)?.toInstant()
    synchronized(releaseInstantCache) {
        releaseInstantCache[key] = ParsedReleaseInstant(instant)
    }
    return instant
}

private const val RELEASE_INSTANT_CACHE_SIZE = 4096

private data class ReleaseInstantKey(val value: String, val zoneId: ZoneId)

private class ParsedReleaseInstant(val instant: Instant?)

private val releaseInstantCache = object : LinkedHashMap<ReleaseInstantKey, ParsedReleaseInstant>(256, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ReleaseInstantKey, ParsedReleaseInstant>?): Boolean =
        size > RELEASE_INSTANT_CACHE_SIZE
}

/**
 * Uses the add-on release timestamp unless the user explicitly opts into TMDB's date-only
 * broadcaster calendar dates.
 */
internal fun selectEpisodeReleaseValue(
    addonReleased: String?,
    tmdbAirDate: String?,
    useTmdbReleaseDates: Boolean
): String? {
    val addonValue = addonReleased?.trim()?.takeIf { it.isNotEmpty() }
    if (!useTmdbReleaseDates) return addonValue
    return tmdbAirDate?.trim()?.takeIf { it.isNotEmpty() } ?: addonValue
}

private fun parseExplicitReleaseInstant(value: String): Instant? =
    runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: runCatching { ZonedDateTime.parse(value).toInstant() }.getOrNull()

private fun parseEmbeddedReleaseDate(value: String): LocalDate? =
    ISO_DATE_PATTERN.find(value)?.value?.let { datePortion ->
        runCatching { LocalDate.parse(datePortion) }.getOrNull()
    }

private const val MAX_SIMKL_RECONCILE_DELTA_SECONDS = 48L * 3600L

/**
 * Reconciles an addon/Cinemeta episode release string with an authoritative Simkl calendar
 * air timestamp for the same (series, season, episode).
 *
 * Cinemeta/TVDB frequently stamps synthetic defaults (such as `T20:00:00.000Z`) on streaming
 * originals (e.g. Disney+ 3:00 AM ET drops), causing episodes that aired early in the morning
 * to evaluate as unaired all day. When Simkl provides an explicit air timestamp within 48 hours
 * of the addon release, Simkl wins whenever it carries a non-midnight time-of-day, or when the
 * addon value is itself a placeholder (bare date, midnight, or Cinemeta's synthetic 20:00 UTC).
 */
internal fun reconcileEpisodeReleaseTimestamp(
    addonReleased: String?,
    simklReleased: String?,
): String? {
    val addonTrimmed = addonReleased?.trim()?.takeIf { it.isNotEmpty() }
    val simklTrimmed = simklReleased?.trim()?.takeIf { it.isNotEmpty() }

    if (simklTrimmed == null) return addonTrimmed
    val simklInstant = parseEpisodeReleaseInstant(simklTrimmed) ?: return addonTrimmed
    if (addonTrimmed == null) return simklTrimmed
    val addonInstant = parseEpisodeReleaseInstant(addonTrimmed) ?: return simklTrimmed

    if (abs(Duration.between(addonInstant, simklInstant).seconds) > MAX_SIMKL_RECONCILE_DELTA_SECONDS) {
        return addonTrimmed
    }

    if (!isMidnightReleasePlaceholder(simklTrimmed)) return simklTrimmed
    return if (isAddonReleasePlaceholder(addonTrimmed, addonInstant)) simklTrimmed else addonTrimmed
}

private fun isMidnightReleasePlaceholder(value: String): Boolean {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return false

    try {
        LocalDate.parse(trimmed)
        return true
    } catch (_: DateTimeParseException) {
    }
    try {
        val odt = OffsetDateTime.parse(trimmed)
        return odt.hour == 0 && odt.minute == 0 && odt.second == 0
    } catch (_: DateTimeParseException) {
    }
    try {
        val zdt = ZonedDateTime.parse(trimmed)
        return zdt.hour == 0 && zdt.minute == 0 && zdt.second == 0
    } catch (_: DateTimeParseException) {
    }
    try {
        val ldt = LocalDateTime.parse(trimmed)
        return ldt.hour == 0 && ldt.minute == 0 && ldt.second == 0
    } catch (_: DateTimeParseException) {
    }
    return false
}

private fun isAddonReleasePlaceholder(addonTrimmed: String, addonInstant: Instant): Boolean {
    if (isMidnightReleasePlaceholder(addonTrimmed)) return true

    val isUtcMarker = addonTrimmed.endsWith("Z", ignoreCase = true) || addonTrimmed.endsWith("+00:00")
    if (isUtcMarker) {
        val utc = addonInstant.atOffset(ZoneOffset.UTC)
        if (utc.hour == 20 && utc.minute == 0 && utc.second == 0) return true
    }
    return false
}
