package com.nuvio.tv.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchProgressEquivalenceTest {

    private fun progress(
        contentId: String,
        season: Int,
        episode: Int,
        position: Long = 0L,
        duration: Long = 1_000L,
        lastWatched: Long = 0L,
        videoId: String = ""
    ): WatchProgress = WatchProgress(
        contentId = contentId,
        contentType = "series",
        name = "Hot in Cleveland",
        poster = null,
        backdrop = null,
        logo = null,
        videoId = videoId,
        season = season,
        episode = episode,
        episodeTitle = null,
        position = position,
        duration = duration,
        lastWatched = lastWatched,
        progressPercent = null
    )

    @Test
    fun collectKnownEquivalentContentIds_collectsAllKnownFieldsAndCompositeVideoPrefix() {
        val ids = collectKnownEquivalentContentIds(
            itemId = "tt1583607",
            effectiveContentId = "tt1583607",
            metaId = "tt1583607",
            metaImdbId = "tt1583607",
            videoIds = listOf("tt1583607:1:1", "tt1583607:2:4"),
            extraSiblingIds = setOf("tmdb:32294")
        )

        assertEquals(setOf("tt1583607", "tmdb:32294"), ids)
    }

    @Test
    fun collectKnownEquivalentContentIds_extractsImdbPrefixFromCompositeVideoIdOnly() {
        val ids = collectKnownEquivalentContentIds(
            itemId = "tmdb:32294",
            effectiveContentId = "tmdb:32294",
            videoIds = listOf("tt1583607:2:4", "tt9999999")
        )

        assertTrue(ids.contains("tmdb:32294"))
        assertTrue(ids.contains("tt1583607"))
        assertFalse(
            "standalone episode IMDb ID without ':' must not be extracted as series ID",
            ids.contains("tt9999999")
        )
        assertFalse(ids.contains("tt1583607:2:4"))
    }

    @Test
    fun collectKnownEquivalentContentIds_ignoresSentinelsAndTraktButKeepsTmdb() {
        val ids = collectKnownEquivalentContentIds(
            itemId = "tt1583607",
            effectiveContentId = "tt1583607",
            extraSiblingIds = listOf("__ambiguous__", "trakt:12345", "tmdb:32294")
        )

        assertEquals(setOf("tt1583607", "tmdb:32294"), ids)
    }

    @Test
    fun mergeEpisodeProgressEntries_unifiesTmdbHistoryWithImdbHistory() {
        val tmdbEntries = (1..10).map { ep ->
            progress("tmdb:32294", season = 1, episode = ep, position = 1_000L, duration = 1_000L, lastWatched = 1_000L + ep)
        } + (1..4).map { ep ->
            progress("tmdb:32294", season = 2, episode = ep, position = 1_000L, duration = 1_000L, lastWatched = 2_000L + ep)
        }
        val imdbEntry = progress(
            contentId = "tt1583607",
            season = 2,
            episode = 5,
            position = 400L,
            duration = 1_000L,
            lastWatched = 3_000L
        )

        val merged = mergeEpisodeProgressEntries(tmdbEntries + imdbEntry)

        assertEquals(15, merged.size)
        for (ep in 1..10) {
            assertTrue(merged[1 to ep]?.isCompleted() == true)
        }
        for (ep in 1..4) {
            assertTrue(merged[2 to ep]?.isCompleted() == true)
        }
        val s2e5 = merged[2 to 5]
        assertNotNull(s2e5)
        assertTrue(s2e5!!.isInProgress())
        assertEquals("tt1583607", s2e5.contentId)
    }

    @Test
    fun mergeEpisodeProgressMaps_completedBeatsUnstartedEvenIfNewer() {
        val completed = progress(
            contentId = "tmdb:32294",
            season = 2,
            episode = 4,
            position = 1_000L,
            duration = 1_000L,
            lastWatched = 1_000L
        )
        val unstartedNewer = progress(
            contentId = "tt1583607",
            season = 2,
            episode = 4,
            position = 0L,
            duration = 1_000L,
            lastWatched = 9_999L
        )

        val merged = mergeEpisodeProgressMaps(
            listOf(
                mapOf((2 to 4) to unstartedNewer),
                mapOf((2 to 4) to completed)
            )
        )

        assertEquals(completed, merged[2 to 4])
    }

    @Test
    fun pickPreferredWatchProgress_newerActiveRewatchBeatsOlderCompleted() {
        val olderCompleted = progress(
            contentId = "tmdb:32294",
            season = 2,
            episode = 4,
            position = 1_000L,
            duration = 1_000L,
            lastWatched = 1_000L
        )
        val newerActive = progress(
            contentId = "tt1583607",
            season = 2,
            episode = 4,
            position = 300L,
            duration = 1_000L,
            lastWatched = 5_000L
        )

        val winner = pickPreferredWatchProgress(olderCompleted, newerActive)

        assertEquals(newerActive, winner)
    }

    @Test
    fun pickPreferredWatchProgress_newerCompletionBeatsOlderCompletion() {
        val olderCompletion = progress(
            contentId = "tmdb:32294",
            season = 2,
            episode = 4,
            position = 1_000L,
            duration = 1_000L,
            lastWatched = 1_000L
        )
        val newerCompletion = progress(
            contentId = "tt1583607",
            season = 2,
            episode = 4,
            position = 1_000L,
            duration = 1_000L,
            lastWatched = 8_000L
        )

        val winner = pickPreferredWatchProgress(olderCompletion, newerCompletion)

        assertEquals(newerCompletion, winner)
    }
}
