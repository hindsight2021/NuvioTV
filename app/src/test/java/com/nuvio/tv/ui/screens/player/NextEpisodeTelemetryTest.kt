package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class NextEpisodeTelemetryTest {

    private fun video(
        id: String = "v1",
        title: String = "Episode",
        released: String? = null,
        thumbnail: String? = null,
        streams: List<Stream> = emptyList(),
        season: Int? = null,
        episode: Int? = null,
        overview: String? = null
    ): Video = Video(
        id = id,
        title = title,
        released = released,
        thumbnail = thumbnail,
        streams = streams,
        season = season,
        episode = episode,
        overview = overview
    )

    private fun nextInfo(
        videoId: String = "tt123:2:5",
        season: Int = 2,
        episode: Int = 5,
        title: String = "The Next Chapter"
    ): NextEpisodeInfo = NextEpisodeInfo(
        videoId = videoId,
        season = season,
        episode = episode,
        title = title,
        thumbnail = null,
        overview = "Overview text",
        released = "2025-01-01",
        hasAired = true,
        unairedMessage = null,
    )

    @Test
    fun `extractStreamQualityTags detects 4K DV ATMOS from dot and underscore delimited filename`() {
        val tags = extractStreamQualityTags(
            name = "Torrentio",
            title = null,
            description = null,
            filename = "Show.S02E05.2160p_DV_Atmos.mkv"
        )
        assertEquals(listOf("4K", "DV", "ATMOS"), tags)
    }

    @Test
    fun `extractStreamQualityTags detects UHD, Dolby Vision, TrueHD, DTS-HD, and 5_1`() {
        assertEquals(
            listOf("4K", "DV", "TRUEHD"),
            extractStreamQualityTags("UHD", "Dolby Vision", "TrueHD 7.1", null)
        )
        assertEquals(
            listOf("1080p", "HDR10", "DTS-HD"),
            extractStreamQualityTags("1080p", "HDR10", "DTS-HD MA", null)
        )
        assertEquals(
            listOf("720p", "5.1"),
            extractStreamQualityTags(null, "720p DDP5.1", null, null)
        )
    }

    @Test
    fun `extractStreamQualityTags prioritizes HDR10+ over plain HDR10`() {
        val tags = extractStreamQualityTags(
            name = "4K",
            title = "Show.HDR10+.HDR.mkv",
            description = null,
            filename = null
        )
        assertEquals(listOf("4K", "HDR10+"), tags)
    }

    @Test
    fun `extractStreamQualityTags does not falsely match DV inside ordinary words`() {
        val tags = extractStreamQualityTags(
            name = "Adventure",
            title = "The Advisor S01E01",
            description = "Advanced preview",
            filename = "Adventure.Time.S01E01.mkv"
        )
        assertTrue("Expected no tags, got $tags", tags.isEmpty())
    }

    @Test
    fun `computeSeasonArc handles mid-season episode accurately`() {
        val videos = (1..6).map { ep -> video(id = "s2e$ep", season = 2, episode = ep) }
        val arc = computeSeasonArc(videos, currentSeason = 2, nextSeason = 2, nextEpisode = 4)
        assertNotNull(arc)
        assertEquals(6, arc!!.seasonTotalEpisodes)
        assertEquals(3, arc.remainingInSeason)
        assertFalse(arc.isSeasonFinale)
        assertFalse(arc.isNewSeasonPremiere)
    }

    @Test
    fun `computeSeasonArc detects season finale only when season has at least two episodes`() {
        val twoEpisodes = listOf(
            video(id = "s1e1", season = 1, episode = 1),
            video(id = "s1e2", season = 1, episode = 2)
        )
        val finaleArc = computeSeasonArc(twoEpisodes, currentSeason = 1, nextSeason = 1, nextEpisode = 2)
        assertNotNull(finaleArc)
        assertTrue(finaleArc!!.isSeasonFinale)
        assertEquals(1, finaleArc.remainingInSeason)

        val singleEpisode = listOf(video(id = "s1e1", season = 1, episode = 1))
        val singleArc = computeSeasonArc(singleEpisode, currentSeason = 1, nextSeason = 1, nextEpisode = 1)
        assertNotNull(singleArc)
        assertFalse(singleArc!!.isSeasonFinale)
    }

    @Test
    fun `computeSeasonArc detects new season premiere and deduplicates episodes`() {
        val videos = listOf(
            video(id = "s1e1", season = 1, episode = 1),
            video(id = "s2e1a", season = 2, episode = 1),
            video(id = "s2e1b", season = 2, episode = 1),
            video(id = "s2e2", season = 2, episode = 2)
        )
        val arc = computeSeasonArc(videos, currentSeason = 1, nextSeason = 2, nextEpisode = 1)
        assertNotNull(arc)
        assertEquals(2, arc!!.seasonTotalEpisodes)
        assertEquals(2, arc.remainingInSeason)
        assertTrue(arc.isNewSeasonPremiere)
        assertFalse(arc.isSeasonFinale)
    }

    @Test
    fun `computeSeasonArc returns null for empty season`() {
        assertNull(computeSeasonArc(emptyList(), currentSeason = 1, nextSeason = 1, nextEpisode = 2))
    }

    @Test
    fun `formatFinishTimeClock formats 24h and 12h UTC deterministically and guards invalid runtime`() {
        val utc = TimeZone.getTimeZone("UTC")
        val baseMillis = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JANUARY, 15, 22, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertNull(formatFinishTimeClock(baseMillis, null, is24Hour = true, timeZone = utc, locale = Locale.US))
        assertNull(formatFinishTimeClock(baseMillis, 0, is24Hour = true, timeZone = utc, locale = Locale.US))
        assertNull(formatFinishTimeClock(baseMillis, -15, is24Hour = true, timeZone = utc, locale = Locale.US))

        assertEquals(
            "23:18",
            formatFinishTimeClock(baseMillis, 48, is24Hour = true, timeZone = utc, locale = Locale.US)
        )
        assertEquals(
            "11:18 PM",
            formatFinishTimeClock(baseMillis, 48, is24Hour = false, timeZone = utc, locale = Locale.US)
        )
    }

    @Test
    fun `PostPlayMode AutoPlay preserves new telemetry and hold state and blocks completion while held`() {
        val initial = PostPlayMode.AutoPlay(
            nextEpisode = nextInfo(),
            sourceName = "Torrentio",
            countdownSec = 16,
            countdownTotalSec = 20,
            countdownPaused = true,
            streamQualityTags = listOf("4K", "DV", "ATMOS"),
            isEndCreditsPrompt = true
        )

        assertTrue(initial.blocksNaturalCompletion())
        assertTrue(
            PostPlayMode.AutoPlay(
                nextEpisode = nextInfo(),
                countdownPaused = true
            ).blocksNaturalCompletion()
        )

        val enriched = nextInfo(title = "Updated Title")
        val copied = initial.copyWithNextEpisode(enriched) as PostPlayMode.AutoPlay
        assertEquals("Updated Title", copied.nextEpisode.title)
        assertEquals(20, copied.countdownTotalSec)
        assertTrue(copied.countdownPaused)
        assertEquals(listOf("4K", "DV", "ATMOS"), copied.streamQualityTags)
        assertTrue(copied.isEndCreditsPrompt)
    }
}
