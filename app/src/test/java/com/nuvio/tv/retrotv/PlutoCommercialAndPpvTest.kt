package com.nuvio.tv.retrotv

import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.playback.HlsSegmentWindow
import com.nuvio.tv.retrotv.playback.PlutoCommercialInterceptor
import com.nuvio.tv.retrotv.playback.PlutoSlateDebounceTracker
import com.nuvio.tv.retrotv.registry.RetroSourceRegistry
import com.nuvio.tv.retrotv.seeds.RetroChannelCatalog
import com.nuvio.tv.retrotv.ui.RetroTvUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlutoCommercialAndPpvTest {

    @Test
    fun `pluto stream url detector matches jmp2 pluto and plutotv hosts only`() {
        assertTrue(PlutoCommercialInterceptor.isPlutoStreamUrl("https://jmp2.uk/plu-638e11951177840007fdd6b2.m3u8"))
        assertTrue(PlutoCommercialInterceptor.isPlutoStreamUrl("https://ipv4.pluto.tv/api/tn/video/playout/v2/stitch/hls/channel/123/master.m3u8"))
        assertTrue(PlutoCommercialInterceptor.isPlutoStreamUrl("https://siloh-ns1.plutotv.net/lilo/production/clip/abc/seg.ts"))
        assertFalse(PlutoCommercialInterceptor.isPlutoStreamUrl("https://live.retrostrange.com/hls/stream.m3u8"))
        assertFalse(PlutoCommercialInterceptor.isPlutoStreamUrl(null))
        assertFalse(PlutoCommercialInterceptor.isPlutoStreamUrl(""))
    }

    @Test
    fun `pluto holding slate detector distinguishes slates from real episodes`() {
        // Real episode segments MUST NOT trigger commercials
        assertFalse(
            PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                uri = "https://siloh-ns1.plutotv.net/lilo/production/StarTrek/clip/64a1234567890abcdef12345/720p/seg_00002.ts"
            )
        )
        assertFalse(
            PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                uri = "https://cfd-v4-service-channel-stitcher-use1-1.prd.pluto.tv/v2/stitch/hls/channel/5efbd39f/clip/62b999999999999999999999/seg_00014.ts",
                title = "Star Trek: The Next Generation"
            )
        )

        // Known Pluto holding slates & O&O bumpers MUST trigger commercials
        assertTrue(
            PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                uri = "https://siloh-ns1.plutotv.net/lilo/production/Pluto_TV_O_and_O/clip/5ad9b648e738977e2c312131/seg_00001.ts"
            )
        )
        assertTrue(
            PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                uri = "https://cdn.pluto.tv/creative/will_be_right_back_1080p/seg_00003.ts"
            )
        )
        assertTrue(
            PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                uri = "https://siloh-ns1.plutotv.net/lilo/production/generic/seg_00004.ts",
                title = "Pluto TV We'll Be Right Back Slate"
            )
        )
        assertTrue(
            PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                uri = "https://siloh-ns1.plutotv.net/lilo/production/generic/seg_00005.ts",
                hasCueOutTag = true
            )
        )
    }

    @Test
    fun `playhead segment resolver stays synced to playhead instead of buffer ahead`() {
        val windows = listOf(
            HlsSegmentWindow("https://plutotv.net/clip/episode_1/seg_1.ts", startMs = 0L, durationMs = 5_000L),
            HlsSegmentWindow("https://plutotv.net/clip/episode_1/seg_2.ts", startMs = 5_000L, durationMs = 5_000L),
            HlsSegmentWindow("https://plutotv.net/Pluto_TV_O_and_O/slate/seg_1.ts", startMs = 10_000L, durationMs = 5_000L, hasDiscontinuity = true),
            HlsSegmentWindow("https://plutotv.net/clip/episode_1/seg_3.ts", startMs = 15_000L, durationMs = 5_000L, hasDiscontinuity = true)
        )

        // At 6.2s playhead is still in episode_1/seg_2 even though slate is already buffered at 10s
        val atEpisode = PlutoCommercialInterceptor.resolvePlayheadSegment(windows, 6_200L)
        assertNotNull(atEpisode)
        assertFalse(PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(atEpisode!!.uri))

        // At 12.1s playhead enters the Pluto holding slate
        val atSlate = PlutoCommercialInterceptor.resolvePlayheadSegment(windows, 12_100L)
        assertNotNull(atSlate)
        assertTrue(PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(atSlate!!.uri))

        // At 16.0s playhead is back in episode_1/seg_3
        val backToShow = PlutoCommercialInterceptor.resolvePlayheadSegment(windows, 16_000L)
        assertNotNull(backToShow)
        assertFalse(PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(backToShow!!.uri))

        assertNull(PlutoCommercialInterceptor.resolvePlayheadSegment(windows, 99_000L))
    }

    @Test
    fun `debounce tracker requires 2 consecutive slate ticks to enter and 1 non-slate tick to exit`() {
        val tracker = PlutoSlateDebounceTracker(enterTicksRequired = 2, exitTicksRequired = 1)
        assertFalse(tracker.onTick(false))
        assertFalse("Single transient slate tick must not trigger break", tracker.onTick(true))
        assertTrue("Second consecutive slate tick enters break", tracker.onTick(true))
        assertTrue(tracker.onTick(true))
        assertFalse("First non-slate tick snaps back to live show immediately", tracker.onTick(false))
        tracker.reset()
        assertFalse(tracker.isInBreak)
    }

    @Test
    fun `fake PPV CH 95 to 97 and Pluto Digital Tier CH 101 to 108 are properly configured with zero Xmas leaks`() {
        val dial = RetroChannelCatalog.buildDial(RetroSeasonMode.CLASSIC)

        // Fake PPV CH 95, 96, 97
        val ppvChannels = listOf(95, 96, 97).map { num -> dial.first { it.number == num } }
        ppvChannels.forEach { ch ->
            assertTrue("CH ${ch.number} must be PPV", ch.isPpvChannel)
            assertNotNull("CH ${ch.number} must have ppvConfig", ch.ppvConfig)
            assertEquals(RetroChannelKind.YOUTUBE, ch.kind)
            assertTrue("CH ${ch.number} must have >= 15 verified clips (actual=${ch.clips.size})", ch.clips.size >= 15)
            ch.clips.forEach { clip ->
                assertEquals("Invalid YouTube ID on CH ${ch.number}: ${clip.youtubeId}", 11, clip.youtubeId.length)
                assertFalse("Christmas leak on CH ${ch.number}: ${clip.title}", RetroSourceRegistry.isChristmasContent(clip.title))
            }
        }

        // Session unlock behavior on RetroTvUiState
        val bofx = ppvChannels.first { it.number == 95 }
        val lockedState = RetroTvUiState(channels = dial, activeChannel = bofx)
        assertTrue("BOF-X should start PPV-locked", lockedState.isActiveChannelPpvLocked)
        val unlockedState = lockedState.copy(unlockedPpvChannelIds = setOf(bofx.id))
        assertFalse("BOF-X should unlock once ordered for session", unlockedState.isActiveChannelPpvLocked)

        // Pluto Digital Cable Tier CH 101–108
        for (chNum in 101..108) {
            val ch = dial.firstOrNull { it.number == chNum }
            assertNotNull("Missing Pluto Digital Tier CH $chNum", ch)
            assertEquals(RetroChannelKind.HLS_LIVE, ch!!.kind)
            assertFalse("Pluto CH $chNum should not be PPV locked", ch.isPpvChannel)
            val url = ch.clips.single().streamUrl
            assertTrue("CH $chNum must point to a verified Pluto HLS stream: $url", PlutoCommercialInterceptor.isPlutoStreamUrl(url))
            val plutoState = RetroTvUiState(channels = dial, activeChannel = ch)
            assertTrue("CH $chNum should report isActiveChannelPluto=true", plutoState.isActiveChannelPluto)
        }
    }
}
