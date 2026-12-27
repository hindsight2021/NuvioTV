package com.nuvio.tv.core.util

import com.nuvio.tv.domain.model.TmdbSettings
import com.nuvio.tv.ui.screens.settings.TmdbSettingsUiState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeReleaseDateParserTest {
    private val eastern = ZoneId.of("America/Detroit")

    @Test
    fun `utc timestamp uses the viewers local episode date`() {
        assertEquals(
            LocalDate.of(2026, 7, 15),
            parseEpisodeReleaseLocalDate("2026-07-16T00:00:00.000Z", eastern)
        )
    }

    @Test
    fun `offset timestamp is converted to the viewers timezone`() {
        assertEquals(
            LocalDate.of(2026, 7, 15),
            parseEpisodeReleaseLocalDate("2026-07-16T01:00:00+02:00", eastern)
        )
    }

    @Test
    fun `plain date and invalid value are handled`() {
        assertEquals(LocalDate.of(2026, 7, 16), parseEpisodeReleaseLocalDate("2026-07-16", eastern))
        assertNull(parseEpisodeReleaseLocalDate("not-a-date", eastern))
    }

    @Test
    fun `addon timestamp wins when tmdb release dates are disabled`() {
        assertEquals(
            "2026-07-15T15:00:00Z",
            selectEpisodeReleaseValue(
                addonReleased = "2026-07-15T15:00:00Z",
                tmdbAirDate = "2026-07-16",
                useTmdbReleaseDates = false
            )
        )
    }

    @Test
    fun `tmdb date replaces compliant addon timestamp only when enabled`() {
        assertEquals(
            "2026-07-16",
            selectEpisodeReleaseValue(
                addonReleased = "2026-07-15T15:00:00Z",
                tmdbAirDate = "2026-07-16",
                useTmdbReleaseDates = true
            )
        )
    }

    @Test
    fun `release selection falls back without inventing metadata`() {
        assertEquals(
            "2026-07-15T15:00:00Z",
            selectEpisodeReleaseValue(
                addonReleased = "2026-07-15T15:00:00Z",
                tmdbAirDate = null,
                useTmdbReleaseDates = true
            )
        )
        assertNull(
            selectEpisodeReleaseValue(
                addonReleased = null,
                tmdbAirDate = "2026-07-16",
                useTmdbReleaseDates = false
            )
        )
    }

    @Test
    fun `tmdb release dates default to disabled`() {
        assertFalse(TmdbSettings().useReleaseDates)
        assertFalse(TmdbSettingsUiState().useReleaseDates)
    }

    @Test
    fun `zoned release stays unavailable until its exact instant`() {
        val before = Clock.fixed(Instant.parse("2026-07-15T14:59:59Z"), eastern)
        val exact = Clock.fixed(Instant.parse("2026-07-15T15:00:00Z"), eastern)

        assertFalse(isEpisodeReleaseAired("2026-07-15T15:00:00Z", before)!!)
        assertTrue(isEpisodeReleaseAired("2026-07-15T15:00:00Z", exact)!!)
    }

    @Test
    fun `date only release starts at utc midnight`() {
        val beforeMidnight = Clock.fixed(Instant.parse("2026-07-14T23:59:59Z"), eastern)
        val utcMidnight = Clock.fixed(Instant.parse("2026-07-15T00:00:00Z"), eastern)

        assertFalse(isEpisodeReleaseAired("2026-07-15", beforeMidnight)!!)
        assertTrue(isEpisodeReleaseAired("2026-07-15", utcMidnight)!!)
    }

    @Test
    fun `local timestamp uses viewer timezone without overriding tmdb`() {
        val before = Clock.fixed(Instant.parse("2026-07-15T18:59:59Z"), eastern)
        val exact = Clock.fixed(Instant.parse("2026-07-15T19:00:00Z"), eastern)

        assertFalse(isEpisodeReleaseAired("2026-07-15T15:00:00", before)!!)
        assertTrue(isEpisodeReleaseAired("2026-07-15T15:00:00", exact)!!)
    }

    @Test
    fun `invalid and missing release eligibility remain unknown`() {
        assertNull(isEpisodeReleaseAired(null))
        assertNull(isEpisodeReleaseAired("not-a-date"))
    }

    @Test
    fun `reconcile prefers simkl real air time over cinemeta synthetic 20Z`() {
        val addonReleased = "2026-12-04T20:00:00.000Z"
        val simklReleased = "2026-12-04T03:00:00-05:00"

        val reconciled = reconcileEpisodeReleaseTimestamp(addonReleased, simklReleased)

        assertEquals(simklReleased, reconciled)
        val morningClock = Clock.fixed(Instant.parse("2026-12-04T12:15:00Z"), ZoneId.of("America/Halifax"))
        assertTrue(
            isEpisodeReleaseAired(
                raw = reconciled,
                clock = morningClock,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )
    }

    @Test
    fun `reconcile prefers simkl broadcast time over addon`() {
        val addonReleased = "2026-12-04T04:30:00.000Z"
        val simklReleased = "2026-12-03T20:30:00-05:00"

        assertEquals(simklReleased, reconcileEpisodeReleaseTimestamp(addonReleased, simklReleased))
    }

    @Test
    fun `reconcile keeps real addon broadcast when simkl is midnight placeholder`() {
        val addonReleased = "2026-10-29T05:30:00.000Z"
        val simklReleased = "2026-10-29T00:00:00-04:00"

        assertEquals(addonReleased, reconcileEpisodeReleaseTimestamp(addonReleased, simklReleased))
    }

    @Test
    fun `reconcile replaces cinemeta synthetic 20Z and bare date with simkl midnight placeholder`() {
        val simklReleased = "2026-12-09T00:00:00-05:00"

        assertEquals(simklReleased, reconcileEpisodeReleaseTimestamp("2026-12-09T20:00:00.000Z", simklReleased))
        assertEquals(simklReleased, reconcileEpisodeReleaseTimestamp("2026-12-09", simklReleased))
    }

    @Test
    fun `reconcile keeps addon when simkl delta exceeds 48 hours`() {
        val addonReleased = "2026-12-04T20:00:00.000Z"
        val simklReleased = "2026-12-11T03:00:00-05:00"

        assertEquals(addonReleased, reconcileEpisodeReleaseTimestamp(addonReleased, simklReleased))
    }

    @Test
    fun `reconcile handles null and blank fallbacks`() {
        assertEquals("2026-12-04T20:00:00.000Z", reconcileEpisodeReleaseTimestamp("2026-12-04T20:00:00.000Z", null))
        assertEquals("2026-12-04T20:00:00.000Z", reconcileEpisodeReleaseTimestamp("2026-12-04T20:00:00.000Z", "  "))
        assertEquals("2026-12-04T03:00:00-05:00", reconcileEpisodeReleaseTimestamp(null, "2026-12-04T03:00:00-05:00"))
    }

    @Test
    fun `repeated parsing keeps results per value and timezone`() {
        val utc = ZoneId.of("UTC")
        val local = "2026-07-15T15:00:00"

        assertEquals(Instant.parse("2026-07-15T15:00:00Z"), parseEpisodeReleaseInstant(local, utc))
        assertEquals(Instant.parse("2026-07-15T19:00:00Z"), parseEpisodeReleaseInstant(local, eastern))
        assertEquals(Instant.parse("2026-07-15T15:00:00Z"), parseEpisodeReleaseInstant(local, utc))
        assertEquals(Instant.parse("2026-07-15T19:00:00Z"), parseEpisodeReleaseInstant(" $local ", eastern))
        assertNull(parseEpisodeReleaseInstant("not-a-date", utc))
        assertNull(parseEpisodeReleaseInstant("not-a-date", utc))
    }
}
