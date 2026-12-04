package com.nuvio.tv.core.player

import com.nuvio.tv.core.playlist.PlaylistManager
import com.nuvio.tv.data.local.StreamAutoPlayMode
import com.nuvio.tv.data.local.StreamAutoPlaySource
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.screens.player.StartupErrorFailoverPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RandomAutoPlayStabilityTest {

    private val myTraktStream = Stream(
        name = "MyTrakt · Trakt",
        title = "MyTrakt · Trakt",
        description = "Remove from Trakt Watchlist",
        url = "https://mytrakt.elfhosted.com/playback/abc",
        ytId = null,
        infoHash = null,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = null,
        addonName = "MyTrakt Sync | ElfHosted",
        addonLogo = null
    )

    private val bingecatStream = Stream(
        name = "🐱 Bingecat",
        title = "🐱 Bingecat",
        description = "Ask Bingecat about this show",
        url = "https://bingecat.com/stremio/xyz",
        ytId = null,
        infoHash = null,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = null,
        addonName = "Bingecat AI Assistant",
        addonLogo = null
    )

    private val realVideoStream = Stream(
        name = "FHD TB Instant",
        title = "The Golden Girls S02E14",
        description = "1080p HEVC",
        url = "https://cdn.example/video1.mkv",
        ytId = null,
        infoHash = null,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = null,
        addonName = "AIOStreams",
        addonLogo = null
    )

    private val secondRealVideoStream = Stream(
        name = "HD TB Instant",
        title = "The Golden Girls S02E14",
        description = "720p H264",
        url = "https://cdn.example/video2.mkv",
        ytId = null,
        infoHash = null,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = null,
        addonName = "Torrentio PM",
        addonLogo = null
    )

    @After
    fun tearDown() {
        PlaylistManager.clear()
    }

    @Test
    fun selectAutoPlayStream_skipsMyTraktAndBingecatAndSelectsRealVideo() {
        val selected = StreamAutoPlaySelector.selectAutoPlayStream(
            streams = listOf(myTraktStream, bingecatStream, realVideoStream),
            mode = StreamAutoPlayMode.FIRST_STREAM,
            regexPattern = "",
            source = StreamAutoPlaySource.ALL_SOURCES,
            installedAddonNames = setOf("MyTrakt Sync | ElfHosted", "Bingecat AI Assistant", "AIOStreams"),
            selectedAddons = emptySet(),
            selectedPlugins = emptySet()
        )

        assertNotNull(selected)
        assertEquals("https://cdn.example/video1.mkv", selected!!.url)
        assertEquals("AIOStreams", selected.addonName)
    }

    @Test
    fun selectAutoPlayStream_returnsNullWhenOnlyUtilityStreamsExist() {
        val selected = StreamAutoPlaySelector.selectAutoPlayStream(
            streams = listOf(myTraktStream, bingecatStream),
            mode = StreamAutoPlayMode.FIRST_STREAM,
            regexPattern = "",
            source = StreamAutoPlaySource.ALL_SOURCES,
            installedAddonNames = setOf("MyTrakt Sync | ElfHosted", "Bingecat AI Assistant"),
            selectedAddons = emptySet(),
            selectedPlugins = emptySet()
        )

        assertNull(selected)
    }

    @Test
    fun startupFailover_neverSelectsUtilityPseudoStreams() {
        val next = StartupErrorFailoverPolicy.selectNextLiveCandidate(
            streams = listOf(realVideoStream, myTraktStream, bingecatStream, secondRealVideoStream),
            failedUrls = setOf(realVideoStream.url!!),
            failedHashes = emptySet(),
            currentUrl = realVideoStream.url!!,
            currentHash = null,
            currentName = realVideoStream.name
        )

        assertNotNull(next)
        assertEquals("https://cdn.example/video2.mkv", next!!.url)
    }

    @Test
    fun playlistManager_peekNextForSameShowAndTransitionFlagWorkReliably() {
        val ep1 = Video(id = "tt0088526:2:14", title = "The Actor", released = "1987-01-17", thumbnail = null, season = 2, episode = 14, overview = null)
        val ep2 = Video(id = "tt0088526:4:5", title = "Bang the Drum, Stanley", released = "1988-11-12", thumbnail = null, season = 4, episode = 5, overview = null)

        PlaylistManager.startChannel(
            contentId = "tt0088526",
            seriesTitle = "The Golden Girls",
            episodes = listOf(ep1, ep2),
            startEpisode = ep1,
            shuffle = true,
            preserveOrder = true,
            isRandomEpisode = true
        )

        val sameShowNext = PlaylistManager.peekNextForSameShow("tt0088526")
        assertNotNull(sameShowNext)
        assertEquals("tt0088526:4:5", sameShowNext!!.videoId)
        assertNull(PlaylistManager.peekNextForSameShow("tt0106004"))

        // Advancing to ep2 wraps cleanly back to ep1 in RANDOM_SHUFFLE
        val popped = PlaylistManager.popNext()
        assertEquals("tt0088526:4:5", popped?.videoId)
        val wrappedNext = PlaylistManager.peekNextForSameShow("tt0088526")
        assertEquals("tt0088526:2:14", wrappedNext?.videoId)

        // Transition guard flag is consumed exactly once
        PlaylistManager.markQueuedTransitionInProgress()
        assertTrue(PlaylistManager.consumeQueuedTransitionInProgress())
        assertFalse(PlaylistManager.consumeQueuedTransitionInProgress())
    }
}
