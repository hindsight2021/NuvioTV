package com.nuvio.tv.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import com.nuvio.tv.core.util.BROADCAST_AIR_BUFFER_HOURS
import com.nuvio.tv.core.util.POST_BROADCAST_AIR_BUFFER_HOURS
import com.nuvio.tv.core.util.isEpisodeReleaseAired
import com.nuvio.tv.core.util.parseEpisodeReleaseInstant
import com.nuvio.tv.core.util.reconcileEpisodeReleaseTimestamp
import com.nuvio.tv.data.local.SeriesAirStatus
import com.nuvio.tv.data.local.computeDeadline
import com.nuvio.tv.data.local.WatchedSeriesStateHolder
import com.nuvio.tv.data.simkl.calendar.SimklCalendarRepository
import com.nuvio.tv.data.simkl.calendar.SimklTvCalendarItem
import com.nuvio.tv.data.simkl.calendar.SimklTvEpisode
import com.nuvio.tv.domain.model.ContinueWatchingSortMode
import com.nuvio.tv.domain.model.WatchProgress
import io.mockk.every
import io.mockk.mockk

/**
 * Regression tests for currently-airing series leaving Continue Watching on air day.
 *
 * Scenario (Nuvio Sync, not Trakt):
 * 1. User finishes all *aired* episodes of a mid-season show → fully-watched checkmark
 * 2. Next episode is still unaired → may stay on CW as countdown next-up
 * 3. Episode airs same day → old code dropped the series from CW (fully-watched + hasAired)
 * 4. Fix keeps the series and clears the stale checkmark
 */
class ContinueWatchingAiringRulesTest {

    // --- Core decision (the air-day bug) ---

    @Test
    fun `fully watched with unaired next-up stays on CW and keeps badge`() {
        assertEquals(
            FullyWatchedNextUpAction.KEEP_WITH_BADGE,
            fullyWatchedNextUpAction(nextUpHasAired = false),
        )
        assertFalse(shouldDropFullyWatchedNextUpFromContinueWatching(nextUpHasAired = false))
    }

    @Test
    fun `fully watched with aired next-up stays on CW and clears badge`() {
        // This is the user-reported path: checkmark + new episode air day.
        assertEquals(
            FullyWatchedNextUpAction.KEEP_AND_CLEAR_BADGE,
            fullyWatchedNextUpAction(nextUpHasAired = true),
        )
        assertFalse(
            "aired next-up must NOT drop fully-watched airing series from CW",
            shouldDropFullyWatchedNextUpFromContinueWatching(nextUpHasAired = true),
        )
    }

    @Test
    fun `fully watched with aired next-up without release alert drops from CW`() {
        assertEquals(
            FullyWatchedNextUpAction.DROP,
            fullyWatchedNextUpAction(nextUpHasAired = true, isReleaseAlert = false),
        )
        assertTrue(
            "aired next-up without release alert drops fully watched series from CW",
            shouldDropFullyWatchedNextUpFromContinueWatching(nextUpHasAired = true, isReleaseAlert = false),
        )
    }

    @Test
    fun `older ongoing item without release alert is not retained beyond cutoff`() {
        val nowMs = System.currentTimeMillis()
        val cutoffMs = nowMs - 30L * 24 * 3600_000L
        val oldWatchedMs = cutoffMs - 1000L
        val mockHolder = mockk<WatchedSeriesStateHolder>()
        every { mockHolder.isKnownOngoing(any()) } returns true
        assertFalse(
            shouldRetainBeyondCutoff(
                sortTimestamp = oldWatchedMs,
                isReleaseAlert = false,
                contentId = "tt0096697",
                cutoffMs = cutoffMs,
                stateHolder = mockHolder
            )
        )
    }

    @Test
    fun `legacy buggy rule would drop on air day — documents the regression`() {
        // 71e4fb6 / a58809 interaction: hasAired → drop.
        assertTrue(legacyShouldDropFullyWatchedNextUp(nextUpHasAired = true))
        assertFalse(legacyShouldDropFullyWatchedNextUp(nextUpHasAired = false))
        // Current rule must disagree with legacy on the air-day case.
        assertTrue(legacyShouldDropFullyWatchedNextUp(true))
        assertFalse(shouldDropFullyWatchedNextUpFromContinueWatching(true))
    }

    @Test
    fun `mid-season air day end-to-end pure flow`() {
        // Caught up through S1E5; badge cache only knows aired E1–E5.
        val airedBeforeDrop = setOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5)
        val watched = setOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5)
        assertTrue(isFullyWatchedAgainstAiredList(airedBeforeDrop, watched))

        // E6 airs. Next-up resolves as aired.
        val action = fullyWatchedNextUpAction(nextUpHasAired = true)
        assertEquals(FullyWatchedNextUpAction.KEEP_AND_CLEAR_BADGE, action)
        assertFalse(shouldDropFullyWatchedNextUpFromContinueWatching(true))

        // Badge cache absorbs E6 so publishBadgeUpdate does not re-checkmark.
        val airedAfter = mergeAiredNextEpisodeIntoBadgeCache(airedBeforeDrop, nextSeason = 1, nextEpisode = 6)!!
        assertEquals(
            setOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 1 to 6),
            airedAfter,
        )
        assertFalse(
            "after E6 is known as aired and unwatched, series is no longer fully watched",
            isFullyWatchedAgainstAiredList(airedAfter, watched),
        )
    }

    // --- Badge cache merge ---

    @Test
    fun `merge aired next episode into empty cache returns null`() {
        assertNull(mergeAiredNextEpisodeIntoBadgeCache(null, 1, 6))
    }

    @Test
    fun `merge with missing season or episode leaves set unchanged`() {
        val existing = setOf(1 to 1, 1 to 2)
        assertEquals(existing, mergeAiredNextEpisodeIntoBadgeCache(existing, null, 6))
        assertEquals(existing, mergeAiredNextEpisodeIntoBadgeCache(existing, 1, null))
    }

    @Test
    fun `merge is idempotent when episode already present`() {
        val existing = setOf(1 to 1, 1 to 6)
        assertEquals(existing, mergeAiredNextEpisodeIntoBadgeCache(existing, 1, 6))
    }

    // --- Mid-season revalidation deadline ---

    @Test
    fun `earliestUpcomingEpisodeMs uses next mid-season air time not only next season`() {
        val now = Instant.parse("2026-07-12T12:00:00Z")
        val zone = ZoneId.systemDefault()
        val tomorrow = LocalDate.of(2026, 7, 13)
        val nextSeasonPremiere = LocalDate.of(2026, 9, 1)

        val meta = CwMetaSummary(
            id = "tt-test",
            name = "Airing Show",
            poster = null,
            backdropUrl = null,
            logo = null,
            description = null,
            genres = emptyList(),
            releaseInfo = null,
            imdbRating = null,
            language = null,
            country = null,
            videos = listOf(
                episode(1, 1, "2026-06-01"),
                episode(1, 2, "2026-06-08"),
                episode(1, 3, tomorrow.toString()), // mid-season next
                episode(2, 1, nextSeasonPremiere.toString()),
            ),
        )

        val ms = meta.earliestUpcomingEpisodeMs(now)
        assertNotNull(ms)
        val expected = tomorrow.atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expected, ms)

        // Revalidation should prefer the nearer mid-season episode over S2 premiere window.
        val revalidate = meta.earliestRevalidationMs(now)
        assertEquals(ms, revalidate)
    }

    @Test
    fun `earliestUpcomingEpisodeMs returns null when fully finished with no future dates`() {
        val now = Instant.parse("2026-07-12T12:00:00Z")
        val meta = CwMetaSummary(
            id = "tt-done",
            name = "Finished Show",
            poster = null,
            backdropUrl = null,
            logo = null,
            description = null,
            genres = emptyList(),
            releaseInfo = null,
            imdbRating = null,
            language = null,
            country = null,
            videos = listOf(
                episode(1, 1, "2025-01-01"),
                episode(1, 2, "2025-01-08"),
            ),
        )
        assertNull(meta.earliestUpcomingEpisodeMs(now))
    }

    @Test
    fun `watchableEpisodes excludes future mid-season episodes so checkmark can apply`() {
        // Documents a58809 behavior: only aired eps count → caught-up checkmark possible.
        val tomorrow = LocalDate.now(ZoneId.systemDefault()).plusDays(1).toString()
        val yesterday = LocalDate.now(ZoneId.systemDefault()).minusDays(1).toString()
        val meta = CwMetaSummary(
            id = "tt-airing",
            name = "Airing",
            poster = null,
            backdropUrl = null,
            logo = null,
            description = null,
            genres = emptyList(),
            releaseInfo = null,
            imdbRating = null,
            language = null,
            country = null,
            videos = listOf(
                episode(1, 1, yesterday),
                episode(1, 2, yesterday),
                episode(1, 3, tomorrow),
            ),
        )
        val watchable = meta.watchableEpisodes().map { it.season to it.episode }
        assertEquals(listOf(1 to 1, 1 to 2), watchable)
        // User watched all watchable → fully watched badge eligible, which then
        // used to trigger the CW drop on air day (covered above).
        assertTrue(
            isFullyWatchedAgainstAiredList(
                airedEpisodes = watchable.mapNotNull { (s, e) ->
                    if (s != null && e != null) s to e else null
                }.toSet(),
                watchedEpisodes = setOf(1 to 1, 1 to 2),
            ),
        )
    }

    // --- Release alert tests ---

    @Test
    fun `episode released within window and after last watched returns true`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 10L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 30L * 24 * 60 * 60 * 1000

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `episode released within window and watched on air day returns true`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = releaseMs + 2L * 60 * 60 * 1000 // watched 2 hours after release

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `new season episode released within window returns true even if last watched after release`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 20L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 1L * 24 * 60 * 60 * 1000

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = true,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `episode released more than 60 days ago returns false`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 61L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 90L * 24 * 60 * 60 * 1000

        assertFalse(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `unaired episode returns false for release alert`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 1L * 24 * 60 * 60 * 1000

        assertFalse(
            computeNextUpReleaseAlert(
                hasAired = false,
                releaseTimestamp = releaseMs,
                lastWatched = nowMs - 10L * 24 * 60 * 60 * 1000,
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `null release timestamp returns false for release alert`() {
        val nowMs = 1759359600000L

        assertFalse(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = null,
                lastWatched = nowMs - 10L * 24 * 60 * 60 * 1000,
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `one-off episode watch not in library returns false even when newly aired`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 10L * 24 * 60 * 60 * 1000

        assertFalse(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                watchedEpisodeCount = 1,
                isInLibraryOrWatchlist = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `one-off episode watch in library returns true when newly aired`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 10L * 24 * 60 * 60 * 1000

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                watchedEpisodeCount = 1,
                isInLibraryOrWatchlist = true,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `actively watched show not in library returns true`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 10L * 24 * 60 * 60 * 1000

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                watchedEpisodeCount = 2,
                isInLibraryOrWatchlist = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `abandoned show not in library without new season returns false`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 90L * 24 * 60 * 60 * 1000

        assertFalse(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                watchedEpisodeCount = 3,
                isInLibraryOrWatchlist = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `abandoned show in library returns true`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 90L * 24 * 60 * 60 * 1000

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                watchedEpisodeCount = 3,
                isInLibraryOrWatchlist = true,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `new season premiere for show not watched in over 60 days returns true`() {
        val nowMs = 1759359600000L
        val releaseMs = nowMs - 5L * 24 * 60 * 60 * 1000
        val lastWatchedMs = nowMs - 90L * 24 * 60 * 60 * 1000

        assertTrue(
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = true,
                watchedEpisodeCount = 10,
                isInLibraryOrWatchlist = false,
                nowMs = nowMs
            )
        )
    }

    // --- isNextUpEpisodeEligible tests ---

    @Test
    fun `season rollover with null release date is never eligible`() {
        val today = LocalDate.of(2026, 10, 7)
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = null,
                available = true,
                isSeasonRollover = true,
                showUnairedNextUp = true,
                today = today
            )
        )
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = null,
                available = null,
                isSeasonRollover = true,
                showUnairedNextUp = false,
                today = today
            )
        )
    }

    @Test
    fun `mid-season episode with null release date is eligible if available not false`() {
        val today = LocalDate.of(2026, 10, 7)
        assertTrue(
            isNextUpEpisodeEligible(
                releaseDate = null,
                available = true,
                isSeasonRollover = false,
                showUnairedNextUp = false,
                today = today
            )
        )
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = null,
                available = false,
                isSeasonRollover = false,
                showUnairedNextUp = false,
                today = today
            )
        )
    }

    @Test
    fun `season rollover with future release date within 7 days is eligible only when showUnairedNextUp is true`() {
        val today = LocalDate.of(2026, 10, 7)
        val nearFuture = today.plusDays(5)
        assertTrue(
            isNextUpEpisodeEligible(
                releaseDate = nearFuture,
                available = true,
                isSeasonRollover = true,
                showUnairedNextUp = true,
                today = today
            )
        )
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = nearFuture,
                available = true,
                isSeasonRollover = true,
                showUnairedNextUp = false,
                today = today
            )
        )
    }

    @Test
    fun `season rollover with future release date beyond 7 days is not eligible even when showUnairedNextUp is true`() {
        val today = LocalDate.of(2026, 10, 7)
        val distantFuture = today.plusDays(14)
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = distantFuture,
                available = true,
                isSeasonRollover = true,
                showUnairedNextUp = true,
                today = today
            )
        )
    }

    @Test
    fun `season rollover with already aired episode is eligible`() {
        val today = LocalDate.of(2026, 10, 7)
        val past = today.minusDays(1)
        assertTrue(
            isNextUpEpisodeEligible(
                releaseDate = past,
                available = true,
                isSeasonRollover = true,
                showUnairedNextUp = false,
                today = today
            )
        )
        assertTrue(
            isNextUpEpisodeEligible(
                releaseDate = today,
                available = true,
                isSeasonRollover = true,
                showUnairedNextUp = false,
                today = today
            )
        )
    }

    @Test
    fun `available false is never eligible regardless of other parameters`() {
        val today = LocalDate.of(2026, 10, 7)
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = today.minusDays(1),
                available = false,
                isSeasonRollover = false,
                showUnairedNextUp = true,
                today = today
            )
        )
        assertFalse(
            isNextUpEpisodeEligible(
                releaseDate = today.minusDays(1),
                available = false,
                isSeasonRollover = true,
                showUnairedNextUp = true,
                today = today
            )
        )
    }

    // --- Specific regressions: South Park & Dragons' Den Canada ---

    @Test
    fun `South Park S29E3 does not air prematurely and airs at release instant`() {
        val s29e3Released = "2026-10-15T06:00:00.000Z"
        val releaseMs = parseEpisodeReleaseInstant(s29e3Released)!!.toEpochMilli()

        // 10:00 PM EDT on Oct 14 is 02:00:00Z on Oct 15 (4 hours before release timestamp)
        val beforeAirTime = Instant.parse("2026-10-15T02:00:00.000Z")
        val beforeClock = Clock.fixed(beforeAirTime, ZoneOffset.UTC)
        val hasAiredBefore = isEpisodeReleaseAired(s29e3Released, beforeClock, airBufferHours = BROADCAST_AIR_BUFFER_HOURS)
        assertEquals(false, hasAiredBefore)

        val alertBefore = computeNextUpReleaseAlert(
            hasAired = hasAiredBefore == true,
            releaseTimestamp = releaseMs,
            lastWatched = beforeAirTime.toEpochMilli() - 14L * 24 * 60 * 60 * 1000,
            isNewSeason = false,
            nowMs = beforeAirTime.toEpochMilli()
        )
        assertFalse("Must NOT trigger release alert before streaming release instant", alertBefore)

        // At release instant (06:00:00Z) or next morning (12:00:00Z)
        val afterAirTime = Instant.parse("2026-10-15T12:00:00.000Z")
        val afterClock = Clock.fixed(afterAirTime, ZoneOffset.UTC)
        val hasAiredAfter = isEpisodeReleaseAired(s29e3Released, afterClock, airBufferHours = BROADCAST_AIR_BUFFER_HOURS)
        assertEquals(true, hasAiredAfter)

        val alertAfter = computeNextUpReleaseAlert(
            hasAired = hasAiredAfter == true,
            releaseTimestamp = releaseMs,
            lastWatched = afterAirTime.toEpochMilli() - 14L * 24 * 60 * 60 * 1000,
            isNewSeason = false,
            nowMs = afterAirTime.toEpochMilli()
        )
        assertTrue("Must trigger release alert once aired", alertAfter)
    }

    @Test
    fun `isOngoingSeries returns true for continuing statuses case-insensitively`() {
        val ongoingStatuses = listOf(
            "Continuing",
            "continuing",
            "CONTINUING",
            "returning series",
            "Returning Series",
            "RETURNING SERIES",
            "in production",
            "In Production",
            "IN PRODUCTION",
            "planned",
            "Planned",
            "PLANNED"
        )
        for (status in ongoingStatuses) {
            assertTrue(
                "Expected ongoing for status='$status'",
                isOngoingSeries(releaseInfo = null, status = status)
            )
        }
    }

    @Test
    fun `isOngoingSeries returns false for ended or canceled status without trailing dash`() {
        val endedStatuses = listOf(
            "Ended",
            "ended",
            "ENDED",
            "Canceled",
            "canceled",
            "CANCELED"
        )
        for (status in endedStatuses) {
            assertFalse(
                "Expected not ongoing for status='$status'",
                isOngoingSeries(releaseInfo = null, status = status)
            )
        }
    }

    @Test
    fun `isOngoingSeries handles trailing hyphen en-dash and em-dash`() {
        assertTrue("Trailing ASCII hyphen", isOngoingSeries(releaseInfo = "2006-"))
        assertTrue("Trailing Unicode en-dash", isOngoingSeries(releaseInfo = "2006\u2013"))
        assertTrue("Trailing Unicode em-dash", isOngoingSeries(releaseInfo = "2006\u2014"))
        assertTrue("Continuing with trailing dash", isOngoingSeries(releaseInfo = "2006\u2013", status = "Continuing"))
        assertTrue("Trailing dash overrides ended status", isOngoingSeries(releaseInfo = "2006-", status = "Ended"))
    }

    @Test
    fun `isOngoingSeries returns false for closed range single year or null`() {
        assertFalse("Closed range hyphen", isOngoingSeries(releaseInfo = "2006-2024"))
        assertFalse("Closed range en-dash", isOngoingSeries(releaseInfo = "2006\u20132024"))
        assertFalse("Single year", isOngoingSeries(releaseInfo = "2020"))
        assertFalse("Null releaseInfo and status", isOngoingSeries(releaseInfo = null, status = null))
        assertFalse("Blank strings", isOngoingSeries(releaseInfo = "   ", status = "   "))
    }

    @Test
    fun `computeNextUpReleaseAlert never fires before release instant even if hasAired is true`() {
        val futureReleaseMs = 1792053600000L
        val beforeMs = futureReleaseMs - 4L * 60 * 60 * 1000
        assertFalse(
            "Must not alert before release instant even if hasAired passed as true",
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = futureReleaseMs,
                lastWatched = beforeMs - 10000L,
                isNewSeason = false,
                nowMs = beforeMs
            )
        )
    }

    @Test
    fun `Dragons Den Canada two episodes behind is eligible and raises release alert`() {
        val nowMs = Instant.parse("2026-10-15T12:00:00.000Z").toEpochMilli()
        // S21E2 watched 21 days ago
        val lastWatchedMs = nowMs - 21L * 24 * 60 * 60 * 1000
        // S21E3 released 14 days ago
        val s21e3Released = "2026-10-01T20:00:00.000Z"
        val s21e3Ms = parseEpisodeReleaseInstant(s21e3Released)!!.toEpochMilli()

        val isAlert = computeNextUpReleaseAlert(
            hasAired = true,
            releaseTimestamp = s21e3Ms,
            lastWatched = lastWatchedMs,
            isNewSeason = false,
            nowMs = nowMs
        )
        assertTrue("Dragons' Den Canada S21E3 must trigger a release alert", isAlert)

        // Effective sort timestamp should use release timestamp (Oct 1) which is newer than lastWatched (Sep 24)
        val sortTimestamp = if (isAlert) s21e3Ms else lastWatchedMs
        assertEquals(s21e3Ms, sortTimestamp)

        // With 14 days cutoff, sortTimestamp (Oct 1) is >= cutoffMs
        val cutoffMs = nowMs - 14L * 24 * 60 * 60 * 1000
        assertTrue("Sort timestamp must be >= cutoffMs", sortTimestamp >= cutoffMs)

        // isNextUpEpisodeEligible for S21E3
        val eligible = isNextUpEpisodeEligible(
            releaseDate = LocalDate.of(2026, 10, 1),
            available = true,
            isSeasonRollover = false,
            showUnairedNextUp = false,
            today = LocalDate.of(2026, 10, 15),
            hasAired = true
        )
        assertTrue("S21E3 must be eligible", eligible)
    }

    @Test
    fun `isEpisodeReleaseAired waits for playback to end and does not air before 1h buffer`() {
        val s2e5Released = "2026-10-15T20:00:00.000Z"

        // Broadcast start: 20:00:00Z -> not aired yet (playback in progress)
        val atBroadcastStart = Instant.parse("2026-10-15T20:00:00.000Z")
        val clockAtStart = Clock.fixed(atBroadcastStart, ZoneOffset.UTC)
        assertFalse(
            "Episode must not be considered aired at broadcast start",
            isEpisodeReleaseAired(s2e5Released, clockAtStart, postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS) == true
        )

        // 30 minutes in: 20:30:00Z -> still not aired
        val duringBroadcast = Instant.parse("2026-10-15T20:30:00.000Z")
        val clockDuring = Clock.fixed(duringBroadcast, ZoneOffset.UTC)
        assertFalse(
            "Episode must not be considered aired midway through broadcast",
            isEpisodeReleaseAired(s2e5Released, clockDuring, postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS) == true
        )

        // 1 hour after broadcast start: 21:00:00Z -> playback ends, streaming drops -> aired!
        val afterBroadcast = Instant.parse("2026-10-15T21:00:00.000Z")
        val clockAfter = Clock.fixed(afterBroadcast, ZoneOffset.UTC)
        assertTrue(
            "Episode must be considered aired once broadcast playback ends (after 1h buffer)",
            isEpisodeReleaseAired(s2e5Released, clockAfter, postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS) == true
        )
    }

    @Test
    fun `Dragons Den Canada S21E4 watched 13 days ago with 7 day cutoff triggers alert and qualifies for recent seeds`() {
        val nowMs = Instant.parse("2026-10-15T21:00:00.000Z").toEpochMilli()
        // S21E3 watched 13 days ago on Oct 2
        val lastWatchedMs = Instant.parse("2026-10-02T20:00:00.000Z").toEpochMilli()
        // S21E4 released 7 days ago on Oct 8
        val s21e4Released = "2026-10-08T20:00:00.000Z"
        val s21e4Ms = parseEpisodeReleaseInstant(s21e4Released)!!.toEpochMilli()

        val clockNow = Clock.fixed(Instant.ofEpochMilli(nowMs), ZoneOffset.UTC)
        val hasAired = isEpisodeReleaseAired(s21e4Released, clockNow, postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS) == true
        assertTrue("S21E4 must have aired", hasAired)

        val isAlert = computeNextUpReleaseAlert(
            hasAired = hasAired,
            releaseTimestamp = s21e4Ms,
            lastWatched = lastWatchedMs,
            isNewSeason = false,
            nowMs = nowMs
        )
        assertTrue("S21E4 must trigger release alert because releaseTimestamp > lastWatched within 60 days", isAlert)

        // Effective sort timestamp uses release timestamp (Oct 8)
        val sortTimestamp = if (isAlert) s21e4Ms else lastWatchedMs
        assertEquals(s21e4Ms, sortTimestamp)

        // 7 days cutoff (Oct 8 21:00)
        val cutoffMs = nowMs - 7L * 24 * 60 * 60 * 1000
        // S21E4 was released Oct 8 20:00, and isAlert is true
        assertTrue("isAlert must be true so item passes cutoff filter even if lastWatched was 13 days ago", isAlert)
    }

    private fun episode(season: Int, ep: Int, released: String?) = CwVideoSummary(
        id = "tt-test:$season:$ep",
        title = "E$ep",
        released = released,
        thumbnail = null,
        season = season,
        episode = ep,
        overview = null,
    )


    // ---------------------------------------------------------------------
    // extractImdbIdFromVideoId
    // ---------------------------------------------------------------------

    @Test
    fun `extractImdbIdFromVideoId extracts id from season-episode suffixed video id`() {
        assertEquals("tt28251824", extractImdbIdFromVideoId("tt28251824:4:4"))
    }

    @Test
    fun `extractImdbIdFromVideoId extracts id from bare imdb video id`() {
        assertEquals("tt1234567", extractImdbIdFromVideoId("tt1234567"))
    }

    @Test
    fun `extractImdbIdFromVideoId returns null for non-imdb ids`() {
        assertNull(extractImdbIdFromVideoId("tmdb:234613"))
        assertNull(extractImdbIdFromVideoId("trakt:123"))
    }

    @Test
    fun `extractImdbIdFromVideoId returns null for null or empty input`() {
        assertNull(extractImdbIdFromVideoId(null))
        assertNull(extractImdbIdFromVideoId(""))
    }

    // ---------------------------------------------------------------------
    // resolveCanonicalClusterKey
    // ---------------------------------------------------------------------

    @Test
    fun `resolveCanonicalClusterKey resolves via sibling mapping containing imdb id`() {
        val siblings = mapOf(
            "tmdb:234613" to setOf("tt28251824", "trakt:209213")
        )
        assertEquals(
            "tt28251824",
            resolveCanonicalClusterKey("tmdb:234613", siblings)
        )
    }

    @Test
    fun `resolveCanonicalClusterKey resolves when id itself maps to imdb id`() {
        val siblings = mapOf(
            "tt28251824" to setOf("tmdb:234613", "trakt:209213")
        )
        assertEquals(
            "tt28251824",
            resolveCanonicalClusterKey("tt28251824", siblings)
        )
    }

    @Test
    fun `resolveCanonicalClusterKey returns contentId unchanged when siblings empty or missing`() {
        assertEquals(
            "tmdb:234613",
            resolveCanonicalClusterKey("tmdb:234613", emptyMap())
        )
        assertEquals(
            "tmdb:234613",
            resolveCanonicalClusterKey(
                "tmdb:234613",
                mapOf("trakt:209213" to setOf("tt28251824"))
            )
        )
    }

    @Test
    fun `resolveCanonicalClusterKey returns contentId unchanged when ambiguous marker present`() {
        val siblings = mapOf(
            "tmdb:234613" to setOf("tt28251824", "trakt:209213", "__ambiguous__")
        )
        assertEquals(
            "tmdb:234613",
            resolveCanonicalClusterKey("tmdb:234613", siblings)
        )
    }

    // ---------------------------------------------------------------------
    // findNextEpisodeCandidateAfterSeed
    // ---------------------------------------------------------------------

    @Test
    fun `findNextEpisodeCandidateAfterSeed returns next episode in normal case`() {
        val episodes = listOf(
            4 to 1, 4 to 2, 4 to 3, 4 to 4, 4 to 5
        )
        assertEquals(
            4 to 5,
            findNextEpisodeCandidateAfterSeed(episodes, seedSeason = 4, seedEpisode = 4)
        )
    }

    @Test
    fun `findNextEpisodeCandidateAfterSeed returns first upcoming when seed not in partial list`() {
        // The Traitors Canada bug: only upcoming episodes are present.
        val episodes = listOf(
            4 to 5, 4 to 6, 4 to 7, 4 to 8
        )
        assertEquals(
            4 to 5,
            findNextEpisodeCandidateAfterSeed(episodes, seedSeason = 4, seedEpisode = 4)
        )
    }

    @Test
    fun `findNextEpisodeCandidateAfterSeed handles season rollover in partial list`() {
        val episodes = listOf(
            5 to 1, 5 to 2
        )
        assertEquals(
            5 to 1,
            findNextEpisodeCandidateAfterSeed(episodes, seedSeason = 4, seedEpisode = 10)
        )
    }

    @Test
    fun `findNextEpisodeCandidateAfterSeed returns null when seed is last available episode`() {
        val episodes = listOf(
            4 to 1, 4 to 2, 4 to 3, 4 to 4
        )
        assertNull(findNextEpisodeCandidateAfterSeed(episodes, seedSeason = 4, seedEpisode = 4))
    }

    @Test
    fun `findNextEpisodeCandidateAfterSeed returns null when seed is past all available episodes`() {
        val episodes = listOf(
            4 to 1, 4 to 2, 4 to 3
        )
        assertNull(findNextEpisodeCandidateAfterSeed(episodes, seedSeason = 4, seedEpisode = 4))
    }

    // ---------------------------------------------------------------------
    // Comprehensive Traitors Canada scenario test
    // ---------------------------------------------------------------------

    @Test
    fun `traitorsCanadaMultiIdSeedWithPartialMetadataAirsEpisode5AndSortsToFront`() {
        val nowMs = 1759359600000L
        val oneDayMs = 24L * 60 * 60 * 1000

        // 1. Sibling mapping tmdb:234613 and tt28251824 resolve to the canonical IMDb key
        val siblings = mapOf(
            "tmdb:234613" to setOf("tt28251824", "trakt:209213"),
            "tt28251824" to setOf("tmdb:234613", "trakt:209213")
        )
        val canonicalFromTmdb = resolveCanonicalClusterKey("tmdb:234613", siblings)
        val canonicalFromImdb = resolveCanonicalClusterKey("tt28251824", siblings)
        assertEquals("tt28251824", canonicalFromTmdb)
        assertEquals("tt28251824", canonicalFromImdb)
        assertEquals(canonicalFromTmdb, canonicalFromImdb)

        // 2. Given seed is S4E4 (watched under tmdb:234613), and MyTrakt metadata returns
        // only upcoming episodes [4 to 5, 4 to 6, 4 to 7], findNextEpisodeCandidateAfterSeed finds 4 to 5
        val partialEpisodes = listOf(4 to 5, 4 to 6, 4 to 7)
        val nextCandidate = findNextEpisodeCandidateAfterSeed(
            episodes = partialEpisodes,
            seedSeason = 4,
            seedEpisode = 4
        )
        assertEquals(4 to 5, nextCandidate)

        // 3. S4E5 released yesterday (nowMs - 1 day) and S4E4 was watched 3 days ago:
        val lastWatchedMs = nowMs - (3 * oneDayMs)
        val releaseTimestampMs = nowMs - (1 * oneDayMs)
        val shouldAlert = computeNextUpReleaseAlert(
            hasAired = true,
            releaseTimestamp = releaseTimestampMs,
            lastWatched = lastWatchedMs,
            isNewSeason = false,
            nowMs = nowMs
        )
        assertTrue("Expected release alert for S4E5", shouldAlert)

        // 4. Effective sort timestamp: with release alert, sort timestamp is the release timestamp
        val traitorsSortTs = if (shouldAlert && releaseTimestampMs > 0) releaseTimestampMs else lastWatchedMs
        // An older show watched 2 days ago without a new release
        val staleShowSortTs = nowMs - (2 * oneDayMs)

        assertTrue(
            "Traitors Canada released yesterday should sort ahead of a show watched 2 days ago",
            traitorsSortTs > staleShowSortTs
        )
    }


    // ---------------------------------------------------------------------
    // buildShowIdSiblingsFromSeeds
    // ---------------------------------------------------------------------

    @Test
    fun `buildShowIdSiblingsFromSeeds clusters distinct content IDs with same normalized show name`() {
        val seeds = listOf(
            WatchProgressSeedRef(contentId = "tmdb:234613", name = "The Traitors Canada", contentType = "series"),
            WatchProgressSeedRef(contentId = "tt28251824", name = "The Traitors Canada ", contentType = "tv"),
            WatchProgressSeedRef(contentId = "tt12345", name = "Another Show", contentType = "series")
        )
        val siblings = buildShowIdSiblingsFromSeeds(seeds)
        assertTrue(siblings["tmdb:234613"]?.contains("tt28251824") == true)
        assertTrue(siblings["tt28251824"]?.contains("tmdb:234613") == true)
        assertFalse(siblings["tmdb:234613"]?.contains("tt12345") == true)
    }

    @Test
    fun `buildShowIdSiblingsFromSeeds extracts IMDb ID from videoId when different from contentId`() {
        val seeds = listOf(
            WatchProgressSeedRef(
                contentId = "tmdb:234613",
                name = "The Traitors Canada",
                videoId = "tt28251824:4:4",
                contentType = "series"
            )
        )
        val siblings = buildShowIdSiblingsFromSeeds(seeds)
        assertTrue(siblings["tmdb:234613"]?.contains("tt28251824") == true)
        assertTrue(siblings["tt28251824"]?.contains("tmdb:234613") == true)
    }

    @Test
    fun `buildShowIdSiblingsFromSeeds preserves and extends existing siblings`() {
        val existing = mapOf("tmdb:100" to setOf("trakt:200"))
        val seeds = listOf(
            WatchProgressSeedRef(contentId = "tmdb:100", name = "My Show", contentType = "series"),
            WatchProgressSeedRef(contentId = "tt300", name = "My Show", contentType = "series")
        )
        val siblings = buildShowIdSiblingsFromSeeds(seeds, existing)
        assertEquals(setOf("trakt:200", "tt300"), siblings["tmdb:100"])
        assertEquals(setOf("tmdb:100"), siblings["tt300"])
    }

    @Test
    fun `buildShowIdSiblingsFromSeeds clusters show titles differing by leading article and season tag`() {
        val seeds = listOf(
            WatchProgressSeedRef(contentId = "tmdb:234613", name = "Traitors Canada", contentType = "series"),
            WatchProgressSeedRef(contentId = "tt28251824", name = "The Traitors Canada", contentType = "tv")
        )
        val siblings = buildShowIdSiblingsFromSeeds(seeds)
        assertTrue(siblings["tmdb:234613"]?.contains("tt28251824") == true)
        assertTrue(siblings["tt28251824"]?.contains("tmdb:234613") == true)
    }

    @Test
    fun `normalizeShowTitleForGrouping normalizes articles, season tags, and punctuation`() {
        assertEquals("traitors canada", normalizeShowTitleForGrouping("The Traitors Canada"))
        assertEquals("traitors canada", normalizeShowTitleForGrouping("Traitors Canada"))
        assertEquals("traitors canada", normalizeShowTitleForGrouping("The Traitors: Canada (CA)"))
        assertEquals("bear", normalizeShowTitleForGrouping("The Bear S5E8"))
        assertEquals("dragons den", normalizeShowTitleForGrouping("Dragons' Den"))
    }

    @Test
    fun `normalizeShowTitleForGrouping distinguishes international franchise editions`() {
        assertEquals("traitors us", normalizeShowTitleForGrouping("The Traitors (US)"))
        assertEquals("traitors uk", normalizeShowTitleForGrouping("The Traitors (UK)"))
        assertEquals("traitors uk", normalizeShowTitleForGrouping("The Traitors UK"))
        assertEquals("traitors", normalizeShowTitleForGrouping("The Traitors"))
        assertEquals("office us", normalizeShowTitleForGrouping("The Office (US)"))
        assertEquals("ghosts uk", normalizeShowTitleForGrouping("Ghosts (UK)"))
        assertEquals("traitors canada", normalizeShowTitleForGrouping("The Traitors: Canada (CA)"))
    }

    @Test
    fun `buildShowIdSiblingsFromSeeds never links distinct IMDb IDs`() {
        val imdbA = "tt15557874"
        val imdbB = "tt23743442"
        val seeds = listOf(
            WatchProgressSeedRef(contentId = imdbA, name = "The Traitors", contentType = "series"),
            WatchProgressSeedRef(contentId = imdbB, name = "The Traitors", contentType = "series")
        )
        val siblings = buildShowIdSiblingsFromSeeds(seeds)
        assertFalse(siblings[imdbA]?.contains(imdbB) == true)
        assertFalse(siblings[imdbB]?.contains(imdbA) == true)
    }

    @Test
    fun `resolveCanonicalClusterKey never remaps an authoritative IMDb ID to another IMDb ID`() {
        val authoritative = "tt15557874"
        val other = "tt23743442"
        val cluster = mapOf(
            authoritative to setOf(other),
            other to setOf(authoritative)
        )
        val resolved = resolveCanonicalClusterKey(authoritative, cluster)
        assertEquals(authoritative, resolved)
    }

    @Test
    fun `deduplicateContinueWatchingItems removes duplicate Traitors Canada and prefers rich episode title`() {
        val item1 = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tmdb:234613",
                contentType = "series",
                name = "Traitors Canada",
                poster = "poster1.jpg",
                backdrop = null,
                logo = null,
                videoId = "tt28251824:4:7",
                season = 4,
                episode = 7,
                episodeTitle = "Creepy Little Secret",
                thumbnail = null,
                lastWatched = 1793318618838L,
                sortTimestamp = 1793318618838L,
                isReleaseAlert = true
            )
        )
        val item2 = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28251824",
                contentType = "series",
                name = "The Traitors Canada",
                poster = "poster2.jpg",
                backdrop = null,
                logo = null,
                videoId = "tt28642270:4:7",
                season = 4,
                episode = 7,
                episodeTitle = "Episode 7",
                thumbnail = null,
                lastWatched = 1793145989430L,
                sortTimestamp = 1793145989430L,
                isReleaseAlert = true
            )
        )

        val siblings = mapOf(
            "tmdb:234613" to setOf("tt28251824"),
            "tt28251824" to setOf("tmdb:234613")
        )

        val deduplicated = deduplicateContinueWatchingItems(listOf(item1, item2), siblings)
        assertEquals(1, deduplicated.size)
        val survivor = deduplicated.first() as ContinueWatchingItem.NextUp
        assertEquals("tmdb:234613", survivor.info.contentId)
        assertEquals("Creepy Little Secret", survivor.info.episodeTitle)
    }

    @Test
    fun `deduplicateContinueWatchingItems suppresses next up when in progress exists for sibling id`() {
        val inProgress = ContinueWatchingItem.InProgress(
            progress = WatchProgress(
                contentId = "tmdb:234613",
                contentType = "series",
                name = "The Traitors Canada",
                poster = null,
                backdrop = null,
                logo = null,
                videoId = "tmdb:234613:4:6",
                season = 4,
                episode = 6,
                episodeTitle = null,
                lastWatched = 1793318618838L,
                position = 1000L,
                duration = 2000L
            )
        )
        val nextUp = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28251824",
                contentType = "series",
                name = "The Traitors Canada",
                season = 4,
                episode = 7,
                episodeTitle = "Episode 7",
                lastWatched = 1793145989430L,
                sortTimestamp = 1793145989430L,
                isReleaseAlert = true,
                poster = null, backdrop = null, logo = null, videoId = "tt28251824:4:7", thumbnail = null
            )
        )

        val siblings = mapOf(
            "tmdb:234613" to setOf("tt28251824"),
            "tt28251824" to setOf("tmdb:234613")
        )

        val deduplicated = deduplicateContinueWatchingItems(listOf(inProgress, nextUp), siblings)
        assertEquals(1, deduplicated.size)
        assertTrue(deduplicated.first() is ContinueWatchingItem.InProgress)
    }

    @Test
    fun `deduplicateContinueWatchingItems removes duplicate Traitors Canada across distinct IMDb IDs`() {
        val primary = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28251824",
                contentType = "series",
                name = "The Traitors Canada",
                poster = "poster1.jpg",
                backdrop = null,
                logo = null,
                videoId = "tt28251824:4:9",
                season = 4,
                episode = 9,
                episodeTitle = "For Better or Worse",
                thumbnail = null,
                released = "2026-11-16T22:00:00.000Z",
                releaseInfo = "2023–",
                lastWatched = 1794439530407L,
                sortTimestamp = 1794943200000L,
                isReleaseAlert = true
            )
        )
        val duplicateImdb = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28642270",
                contentType = "series",
                name = "The Traitors Canada",
                poster = "poster2.jpg",
                backdrop = null,
                logo = null,
                videoId = "tt28642270:4:9",
                season = 4,
                episode = 9,
                episodeTitle = "Episode 9",
                thumbnail = null,
                released = "2026-11-16T00:00:00.000Z",
                releaseInfo = "2023–",
                lastWatched = 1791373294805L,
                sortTimestamp = 1794873600000L,
                isReleaseAlert = true
            )
        )

        val deduplicated = deduplicateContinueWatchingItems(listOf(duplicateImdb, primary), emptyMap())
        assertEquals(1, deduplicated.size)
        val survivor = deduplicated.first() as ContinueWatchingItem.NextUp
        assertEquals("tt28251824", survivor.info.contentId)
        assertEquals("For Better or Worse", survivor.info.episodeTitle)
    }

    @Test
    fun `deduplicateContinueWatchingItems removes duplicate IMDb show at older episode when title and releaseInfo match`() {
        val active = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28251824",
                contentType = "series",
                name = "The Traitors Canada",
                poster = null,
                backdrop = null,
                logo = null,
                videoId = "tt28251824:4:9",
                season = 4,
                episode = 9,
                episodeTitle = "For Better or Worse",
                thumbnail = null,
                released = "2026-11-16T22:00:00.000Z",
                releaseInfo = "2023–",
                lastWatched = 1794439530407L,
                sortTimestamp = 1794943200000L,
                isReleaseAlert = true
            )
        )
        val staleDuplicate = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28642270",
                contentType = "series",
                name = "The Traitors Canada",
                poster = null,
                backdrop = null,
                logo = null,
                videoId = "tt28642270:4:4",
                season = 4,
                episode = 4,
                episodeTitle = "The Misfits",
                thumbnail = null,
                released = "2026-10-12T00:00:00.000Z",
                releaseInfo = "2023-",
                lastWatched = 1791373294805L,
                sortTimestamp = 1791373294805L,
                isReleaseAlert = false
            )
        )

        val deduplicated = deduplicateContinueWatchingItems(listOf(staleDuplicate, active), emptyMap())
        assertEquals(1, deduplicated.size)
        val survivor = deduplicated.first() as ContinueWatchingItem.NextUp
        assertEquals("tt28251824", survivor.info.contentId)
        assertEquals(9, survivor.info.episode)
    }

    @Test
    fun `deduplicateContinueWatchingItems keeps distinct shows with different start years or null metadata separate`() {
        val uk2022 = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt15557874",
                contentType = "series",
                name = "The Traitors",
                poster = null, backdrop = null, logo = null,
                videoId = "tt15557874:3:1",
                season = 3, episode = 1, episodeTitle = "Episode 1", thumbnail = null,
                releaseInfo = "2022–",
                lastWatched = 1700000000000L, sortTimestamp = 1700000000000L
            )
        )
        val us2023 = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt23743442",
                contentType = "series",
                name = "The Traitors",
                poster = null, backdrop = null, logo = null,
                videoId = "tt23743442:3:1",
                season = 3, episode = 1, episodeTitle = "Episode 1", thumbnail = null,
                releaseInfo = "2023–",
                lastWatched = 1700000001000L, sortTimestamp = 1700000001000L
            )
        )
        assertEquals(2, deduplicateContinueWatchingItems(listOf(uk2022, us2023), emptyMap()).size)

        val bareA = uk2022.copy(info = uk2022.info.copy(releaseInfo = null, released = null))
        val bareB = us2023.copy(info = us2023.info.copy(releaseInfo = null, released = null))
        assertEquals(2, deduplicateContinueWatchingItems(listOf(bareA, bareB), emptyMap()).size)
    }

    @Test
    fun `deduplicateContinueWatchingItems matches show IMDb contentId against videoId even when episode IMDb differs`() {
        val tmdbItem = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tmdb:234613",
                contentType = "series",
                name = "The Traitors Canada",
                poster = null, backdrop = null, logo = null,
                videoId = "tt28251824:4:9",
                season = 4, episode = 9, episodeTitle = "For Better or Worse", thumbnail = null,
                lastWatched = 1794439530407L, sortTimestamp = 1794943200000L
            )
        )
        val imdbWithEpisodeVideoId = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "tt28251824",
                contentType = "series",
                name = "The Traitors Canada",
                poster = null, backdrop = null, logo = null,
                videoId = "tt28642270:4:9",
                season = 4, episode = 9, episodeTitle = "Episode 9", thumbnail = null,
                lastWatched = 1791373294805L, sortTimestamp = 1791373294805L
            )
        )

        val deduplicated = deduplicateContinueWatchingItems(listOf(imdbWithEpisodeVideoId, tmdbItem), emptyMap())
        assertEquals(1, deduplicated.size)
        assertEquals("For Better or Worse", (deduplicated.first() as ContinueWatchingItem.NextUp).info.episodeTitle)
    }

    private fun mockWatchedSeriesStateHolder(ongoing: Set<String> = emptySet()): WatchedSeriesStateHolder {
        val mock = mockk<WatchedSeriesStateHolder>(relaxed = true)
        every { mock.isKnownOngoing(any()) } answers { firstArg<String>() in ongoing }
        return mock
    }

    @Test
    fun `Amazing Race S39E6 releasing tonight must NOT evaluate as aired before release`() {
        // Release: 2026-10-29T05:30:00Z (1:30 AM EDT, or 10:30 PM PDT Oct 28)
        val released = "2026-10-29T05:30:00.000Z"

        // Viewer: Oct 28, 2026 15:30:00 UTC (11:30 AM EDT / 8:30 AM PDT)
        // This is ~14 hours before release.
        val viewerClock = Clock.fixed(
            Instant.parse("2026-10-28T15:30:00Z"),
            ZoneId.of("America/New_York")
        )

        // With restored constants: BROADCAST_AIR_BUFFER_HOURS=0, POST_BROADCAST_AIR_BUFFER_HOURS=1
        val aired = isEpisodeReleaseAired(
            raw = released,
            clock = viewerClock,
            airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
            postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
        )
        assertFalse(
            "Amazing Race S39E6 must NOT evaluate as aired 14 hours before release",
            aired == true
        )

        // Also verify it becomes aired 1 hour AFTER release
        val afterReleaseClock = Clock.fixed(
            Instant.parse("2026-10-29T06:30:00Z"), // release + 1h
            ZoneId.of("America/New_York")
        )
        assertTrue(
            "Amazing Race S39E6 must be aired 1 hour after release",
            isEpisodeReleaseAired(
                raw = released,
                clock = afterReleaseClock,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )

        // Verify release alert does NOT fire yet
        val nowMs = Instant.parse("2026-10-28T15:30:00Z").toEpochMilli()
        val releaseMs = Instant.parse("2026-10-29T05:30:00Z").toEpochMilli()
        assertFalse(
            "Release alert must not trigger before episode airs",
            computeNextUpReleaseAlert(
                hasAired = false, // correctly false since isEpisodeReleaseAired returned false
                releaseTimestamp = releaseMs,
                lastWatched = nowMs - 7L * 24 * 3600_000L, // watched a week ago
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `Visionquest S1E5 aired today revalidates immediately and appears in CW`() {
        // Release: 2026-10-28T05:00:00Z (1:00 AM EDT)
        val released = "2026-10-28T05:00:00.000Z"
        val releaseMs = Instant.parse("2026-10-28T05:00:00Z").toEpochMilli()

        // Viewer: Oct 28, 2026 13:00:00 UTC (9:00 AM EDT) - 8 hours after release
        val nowMs = Instant.parse("2026-10-28T13:00:00Z").toEpochMilli()
        val viewerClock = Clock.fixed(
            Instant.parse("2026-10-28T13:00:00Z"),
            ZoneId.of("America/New_York")
        )

        // Step 1: Episode must be evaluated as aired (with constants, not 18h hack)
        assertTrue(
            "Visionquest S1E5 must be aired 8 hours after release",
            isEpisodeReleaseAired(
                raw = released,
                clock = viewerClock,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )

        // Step 2: Deadline computation - user caught up yesterday, series is ongoing
        // The pipeline resolved S1E5 as the next air date yesterday.
        val catchUpMs = nowMs - 24L * 3600_000L // caught up 24h ago
        val deadline = computeDeadline(
            status = SeriesAirStatus.ONGOING,
            nextAirTimestampMs = releaseMs, // next episode was known
            nowMs = catchUpMs // computed at catch-up time
        )
        // Deadline should be releaseMs - 1h = 2026-10-28T04:00:00Z
        val expectedDeadline = releaseMs - 1L * 3600_000L

        assertEquals(
            "Deadline must be 1 hour before release",
            expectedDeadline, deadline
        )
        assertTrue(
            "Deadline must have already passed (now > deadline)",
            nowMs > deadline
        )

        // Step 4: Release alert fires for the newly aired episode
        assertTrue(
            "Release alert must fire for Visionquest S1E5",
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = catchUpMs,
                isNewSeason = false,
                nowMs = nowMs
            )
        )
    }

    @Test
    fun `Baking Show S10E4 aired 3 days ago is never locked out by deadline`() {
        val releaseMs = Instant.parse("2026-10-25T20:00:00Z").toEpochMilli()
        val lastWatchedMs = releaseMs - 16L * 24 * 3600_000L // 16 days before release
        val nowMs = Instant.parse("2026-10-28T13:00:00Z").toEpochMilli() // 3 days after release

        // Step 1: Series is ongoing (year-only start date, "Returning Series")
        val status = resolveSeriesAirStatus("2017-", "Returning Series")
        assertEquals(SeriesAirStatus.ONGOING, status)

        // Step 2: At last-watched time, no next air date was known (weekly show,
        // next episode TBA). Deadline = lastValidated + 2h.
        val deadlineAtCatchUp = computeDeadline(
            status = SeriesAirStatus.ONGOING,
            nextAirTimestampMs = null, // no known next air date
            nowMs = lastWatchedMs
        )
        assertEquals(
            "Deadline must be lastWatched + 2h when no air date known",
            lastWatchedMs + 2L * 3600_000L, deadlineAtCatchUp
        )
        assertTrue(
            "Deadline must have expired long ago (now >> deadline)",
            nowMs > deadlineAtCatchUp
        )

        // Step 4: Release alert fires
        assertTrue(
            "Release alert must fire for Baking Show S10E4 (16-day-old seed)",
            computeNextUpReleaseAlert(
                hasAired = true,
                releaseTimestamp = releaseMs,
                lastWatched = lastWatchedMs,
                isNewSeason = false,
                nowMs = nowMs
            )
        )

        // Step 5: shouldRetainBeyondCutoff keeps it in CW (even though lastWatched
        // is way beyond the 90-day cutoff - it's a release alert)
        assertTrue(
            "Baking Show must be retained beyond cutoff as release alert",
            shouldRetainBeyondCutoff(
                sortTimestamp = releaseMs, // sortTimestamp promoted to releaseMs for alerts
                isReleaseAlert = true,
                contentId = "tt7332358",
                cutoffMs = nowMs - 90L * 24 * 3600_000L,
                stateHolder = mockWatchedSeriesStateHolder(ongoing = setOf("tt7332358"))
            )
        )
    }

    @Test
    fun `late-night PDT broadcast must not appear as aired during the day`() {
        // Release: 2026-10-29T06:00:00Z (11 PM PDT Oct 28)
        val released = "2026-10-29T06:00:00.000Z"

        // Viewer: Oct 28, 2026 14:00 PDT (21:00Z) - 9 hours before release
        val afternoonClock = Clock.fixed(
            Instant.parse("2026-10-28T21:00:00Z"),
            ZoneId.of("America/Los_Angeles")
        )
        assertFalse(
            "Must NOT be aired at 2 PM PDT (9h before release)",
            isEpisodeReleaseAired(
                raw = released,
                clock = afternoonClock,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )

        // Viewer: Oct 28, 2026 22:30 PDT (05:30Z Oct 29) - 30 min before release
        val preAirClock = Clock.fixed(
            Instant.parse("2026-10-29T05:30:00Z"),
            ZoneId.of("America/Los_Angeles")
        )
        assertFalse(
            "Must NOT be aired 30 min before release",
            isEpisodeReleaseAired(
                raw = released,
                clock = preAirClock,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )

        // Viewer: Oct 29, 2026 00:00 PDT (07:00Z) - 1 hour after release
        val postAirClock = Clock.fixed(
            Instant.parse("2026-10-29T07:00:00Z"),
            ZoneId.of("America/Los_Angeles")
        )
        assertTrue(
            "Must be aired 1 hour after release (post-broadcast buffer elapsed)",
            isEpisodeReleaseAired(
                raw = released,
                clock = postAirClock,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )

        // Verify date-only fallback for the same show:
        // Plain date strings start at UTC midnight (00:00:00Z)
        val dateOnly = "2026-10-29"
        val beforeUtcMidnight = Clock.fixed(
            Instant.parse("2026-10-28T23:59:59Z"),
            ZoneId.of("America/Los_Angeles")
        )
        assertFalse(
            "Date-only release must NOT be aired before UTC midnight",
            isEpisodeReleaseAired(
                raw = dateOnly,
                clock = beforeUtcMidnight,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )

        val postUtcMidnightClock = Clock.fixed(
            Instant.parse("2026-10-29T01:00:00Z"), // UTC midnight + 1h buffer
            ZoneId.of("America/Los_Angeles")
        )
        assertTrue(
            "Date-only release must be aired at UTC midnight + buffer",
            isEpisodeReleaseAired(
                raw = dateOnly,
                clock = postUtcMidnightClock,
                airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
                postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
            ) == true
        )
    }

    // --- Persisted nextAirTimestamp sort boost tests (Fix 1 & Fix 3) ---

    @Test
    fun `caught-up ongoing series with aired episode gets sort timestamp boosted`() {
        val stateHolder = mockk<WatchedSeriesStateHolder>()
        every { stateHolder.isKnownOngoing("tt23112594") } returns true
        every { stateHolder.getNextAirTimestamp("tt23112594") } returns 1730091600000L

        val lastWatched = 1729690000000L
        val nowMs = 1730134800000L

        val result = computePersistedNextAirBoost(
            contentId = "tt23112594",
            videoId = null,
            siblings = emptyList(),
            lastWatched = lastWatched,
            nowMs = nowMs,
            stateHolder = stateHolder
        )

        assertEquals(1730091600000L, result)
    }

    @Test
    fun `caught-up ended series does not get boosted even with past nextAirTimestamp`() {
        val stateHolder = mockk<WatchedSeriesStateHolder>()
        every { stateHolder.isKnownOngoing("tt1234") } returns false
        every { stateHolder.getNextAirTimestamp("tt1234") } returns 1730091600000L

        val result = computePersistedNextAirBoost(
            contentId = "tt1234",
            videoId = null,
            siblings = emptyList(),
            lastWatched = 1729690000000L,
            nowMs = 1730134800000L,
            stateHolder = stateHolder
        )

        assertNull(result)
    }

    @Test
    fun `ongoing series with future nextAirTimestamp does not get boosted prematurely`() {
        val stateHolder = mockk<WatchedSeriesStateHolder>()
        every { stateHolder.isKnownOngoing("tt5678") } returns true
        every { stateHolder.getNextAirTimestamp("tt5678") } returns 1730200000000L

        val result = computePersistedNextAirBoost(
            contentId = "tt5678",
            videoId = null,
            siblings = emptyList(),
            lastWatched = 1729690000000L,
            nowMs = 1730134800000L,
            stateHolder = stateHolder
        )

        assertNull(result)
    }

    @Test
    fun `ongoing series where nextAirTimestamp is older than lastWatched does not boost`() {
        val stateHolder = mockk<WatchedSeriesStateHolder>()
        every { stateHolder.isKnownOngoing("tt9999") } returns true
        every { stateHolder.getNextAirTimestamp("tt9999") } returns 1729600000000L

        val lastWatched = 1729690000000L

        val result = computePersistedNextAirBoost(
            contentId = "tt9999",
            videoId = null,
            siblings = emptyList(),
            lastWatched = lastWatched,
            nowMs = 1730134800000L,
            stateHolder = stateHolder
        )

        assertNull(result)
    }

    @Test
    fun `sibling fallback resolves nextAirTimestamp and ongoing status when primary contentId has no direct state`() {
        val stateHolder = mockk<WatchedSeriesStateHolder>()
        every { stateHolder.getNextAirTimestamp("tmdb:1001") } returns null
        every { stateHolder.getNextAirTimestamp("tt23112594") } returns 1730091600000L
        every { stateHolder.isKnownOngoing("tmdb:1001") } returns false
        every { stateHolder.isKnownOngoing("tt23112594") } returns true

        val result = computePersistedNextAirBoost(
            contentId = "tmdb:1001",
            videoId = "tt23112594:1:1",
            siblings = listOf("tt23112594"),
            lastWatched = 1729690000000L,
            nowMs = 1730134800000L,
            stateHolder = stateHolder
        )

        assertEquals(1730091600000L, result)
    }

    @Test
    fun `Percy Jackson S3E5 aired at 3am ET surfaces in Next Up and top of CW at 8am AST despite Cinemeta T20Z`() {
        // Real Simkl calendar entry for Percy Jackson S3E5: 3:00 AM EST (08:00 UTC)
        val simklItem = SimklTvCalendarItem(
            title = "Percy Jackson and the Olympians",
            date = "2026-12-04T03:00:00-05:00",
            ids = mapOf(
                "simkl_id" to kotlinx.serialization.json.JsonPrimitive(1833779),
                "imdb" to kotlinx.serialization.json.JsonPrimitive("tt12324366"),
                "tmdb" to kotlinx.serialization.json.JsonPrimitive("103540")
            ),
            episode = SimklTvEpisode(season = 3, episode = 5)
        )
        val airTimeIndex = SimklCalendarRepository.buildEpisodeAirTimeIndex(listOf(simklItem))

        // Lookup must resolve by IMDb ID, TMDB ID, or sibling
        val simklReleasedByImdb = SimklCalendarRepository.lookupEpisodeAirTime(airTimeIndex, "tt12324366", 3, 5)
        val simklReleasedByTmdb = SimklCalendarRepository.lookupEpisodeAirTime(airTimeIndex, "tmdb:103540", 3, 5)
        assertEquals("2026-12-04T03:00:00-05:00", simklReleasedByImdb)
        assertEquals("2026-12-04T03:00:00-05:00", simklReleasedByTmdb)

        // Cinemeta returns synthetic T20:00:00.000Z (4:00 PM AST)
        val cinemetaReleased = "2026-12-04T20:00:00.000Z"
        val effectiveReleased = reconcileEpisodeReleaseTimestamp(cinemetaReleased, simklReleasedByImdb)
        assertEquals("2026-12-04T03:00:00-05:00", effectiveReleased)

        // Check at 08:15 AM AST (12:15 UTC) on Dec 4, 2026
        val morningInstant = Instant.parse("2026-12-04T12:15:00Z")
        val morningClock = Clock.fixed(morningInstant, ZoneId.of("America/Halifax"))
        val nowMs = morningInstant.toEpochMilli()
        val lastWatchedMs = Instant.parse("2026-11-28T01:00:00Z").toEpochMilli() // watched S3E4 last week

        val hasAired = isEpisodeReleaseAired(
            raw = effectiveReleased,
            clock = morningClock,
            airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
            postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
        ) == true
        assertTrue("Percy Jackson S3E5 must evaluate as aired at 8:15 AM AST", hasAired)

        val releaseMs = parseEpisodeReleaseInstant(effectiveReleased)!!.toEpochMilli()
        val isReleaseAlert = computeNextUpReleaseAlert(
            hasAired = hasAired,
            releaseTimestamp = releaseMs,
            lastWatched = lastWatchedMs,
            isNewSeason = false,
            nowMs = nowMs
        )
        assertTrue("Percy Jackson S3E5 must trigger release alert at 8:15 AM AST", isReleaseAlert)

        // Verify sorting & separate Next Up row placement (not buried at the end behind 2019!)
        val percyItem = ContinueWatchingItem.NextUp(
            NextUpInfo(
                contentId = "tt12324366",
                contentType = "series",
                name = "Percy Jackson and the Olympians",
                poster = null,
                backdrop = null,
                logo = null,
                videoId = "tt12324366:3:5",
                season = 3,
                episode = 5,
                episodeTitle = "I Have a Dam Problem",
                thumbnail = null,
                released = effectiveReleased,
                hasAired = hasAired,
                lastWatched = lastWatchedMs,
                sortTimestamp = releaseMs,
                releaseTimestamp = releaseMs,
                isReleaseAlert = isReleaseAlert
            )
        )
        val oldShow2019 = ContinueWatchingItem.NextUp(
            NextUpInfo(
                contentId = "tt7772588",
                contentType = "series",
                name = "For All Mankind",
                poster = null,
                backdrop = null,
                logo = null,
                videoId = "tt7772588:2:1",
                season = 2,
                episode = 1,
                episodeTitle = "Every Little Thing",
                thumbnail = null,
                released = "2021-02-19T00:00:00Z",
                hasAired = true,
                lastWatched = Instant.parse("2019-12-20T00:00:00Z").toEpochMilli(),
                sortTimestamp = Instant.parse("2019-12-20T00:00:00Z").toEpochMilli(),
                releaseTimestamp = Instant.parse("2021-02-19T00:00:00Z").toEpochMilli(),
                isReleaseAlert = false
            )
        )

        val sortedStreaming = sortContinueWatchingItems(
            listOf(oldShow2019, percyItem),
            ContinueWatchingSortMode.STREAMING_STYLE
        )
        assertEquals("tt12324366", sortedStreaming.first().contentId())

        val (_, nextUpRow) = splitUpcomingItems(
            items = sortedStreaming,
            mode = ContinueWatchingSortMode.STREAMING_STYLE,
            separateNextUpRow = true
        )
        assertEquals(listOf("tt12324366"), nextUpRow.map { it.contentId() })

        // Verify revalidation deadline computed on Dec 3 already elapsed before 8:15 AM AST
        val deadline = computeDeadline(
            status = SeriesAirStatus.ONGOING,
            nextAirTimestampMs = releaseMs,
            nowMs = Instant.parse("2026-12-03T22:00:00Z").toEpochMilli()
        )
        assertTrue("Revalidation deadline (07:00Z) must have passed by 12:15Z", nowMs > deadline)
    }

    // --- Rewatch Continue Watching rules (e.g. re-watching Jann) ---

    @Test
    fun `fully watched active rewatch stays on CW with badge instead of dropping`() {
        assertEquals(
            FullyWatchedNextUpAction.KEEP_WITH_BADGE,
            fullyWatchedNextUpAction(nextUpHasAired = true, isReleaseAlert = false, isRewatch = true)
        )
        assertFalse(
            shouldDropFullyWatchedNextUpFromContinueWatching(
                nextUpHasAired = true,
                isReleaseAlert = false,
                isRewatch = true
            )
        )
    }

    @Test
    fun `resolveRewatchNextUpSeed promotes recent S1E1 over old finale S3E8 for fully watched series`() {
        val oldTs = Instant.parse("2025-02-01T20:00:00Z").toEpochMilli()
        val nowTs = Instant.parse("2027-01-01T22:00:00Z").toEpochMilli()
        val jannId = "tt8996210"
        val furthestSeed = WatchProgress(
            contentId = jannId,
            contentType = "series",
            name = "Jann",
            poster = null,
            backdrop = null,
            logo = null,
            videoId = "$jannId:3:8",
            season = 3,
            episode = 8,
            episodeTitle = null,
            position = 1L,
            duration = 1L,
            lastWatched = oldTs,
            progressPercent = 100f
        )
        val watched = listOf(
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 1, watchedAt = nowTs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 2, watchedAt = oldTs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 3, episode = 8, watchedAt = oldTs)
        )

        val promoted = resolveRewatchNextUpSeed(
            currentSeed = furthestSeed,
            watchedItems = watched,
            progressItems = emptyList(),
            siblingsMap = emptyMap(),
            isFullyWatched = true,
            nextUpFromFurthestEpisode = true
        )

        assertNotNull(promoted)
        assertEquals(1, promoted!!.season)
        assertEquals(1, promoted.episode)
        assertEquals(nowTs, promoted.lastWatched)
        assertEquals("$jannId:1:1", promoted.videoId)

        // When NOT fully watched and furthest mode is enabled, preserve normal furthest behavior.
        assertNull(
            resolveRewatchNextUpSeed(
                currentSeed = furthestSeed,
                watchedItems = watched,
                progressItems = emptyList(),
                siblingsMap = emptyMap(),
                isFullyWatched = false,
                nextUpFromFurthestEpisode = true
            )
        )

        // When most recently watched episode IS the finale S3E8, rewatch is finished -> null.
        val finishedWatched = watched + com.nuvio.tv.domain.model.WatchedItem(
            jannId, "series", "Jann", season = 3, episode = 8, watchedAt = nowTs + 60_000L
        )
        assertNull(
            resolveRewatchNextUpSeed(
                currentSeed = furthestSeed,
                watchedItems = finishedWatched,
                progressItems = emptyList(),
                siblingsMap = emptyMap(),
                isFullyWatched = true,
                nextUpFromFurthestEpisode = true
            )
        )
    }

    @Test
    fun `isRewatchCandidateEpisode detects active rewatch and stops at finale`() {
        val oldTs = Instant.parse("2025-02-01T20:00:00Z").toEpochMilli()
        val nowTs = Instant.parse("2027-01-01T22:00:00Z").toEpochMilli()
        val watchedEpisodes = setOf(1 to 1, 1 to 2, 1 to 3, 3 to 8)
        val timestamps = mapOf(
            (1 to 1) to nowTs,
            (1 to 2) to oldTs,
            (1 to 3) to oldTs,
            (3 to 8) to oldTs
        )

        assertTrue(
            isRewatchCandidateEpisode(
                seedSeason = 1,
                seedEpisode = 1,
                seedLastWatched = nowTs,
                watchedEpisodes = watchedEpisodes,
                watchedEpisodeTimestamps = timestamps,
                isFullyWatched = true,
                nextUpFromFurthestEpisode = true
            )
        )
        assertFalse(
            isRewatchCandidateEpisode(
                seedSeason = 3,
                seedEpisode = 8,
                seedLastWatched = nowTs,
                watchedEpisodes = watchedEpisodes,
                watchedEpisodeTimestamps = timestamps,
                isFullyWatched = true,
                nextUpFromFurthestEpisode = true
            )
        )
    }
}
