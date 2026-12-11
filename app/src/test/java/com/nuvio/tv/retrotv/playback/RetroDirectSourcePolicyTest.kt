package com.nuvio.tv.retrotv.playback

import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RetroDirectSourcePolicyTest {

    @Test
    fun `HLS clip with stream url returns direct source`() {
        val clip = RetroClip(youtubeId = "live-id", title = "Live", durationSec = 3600, streamUrl = "https://example.com/live.m3u8")

        val result = RetroPlaybackPolicy.directSource(RetroChannelKind.HLS_LIVE, clip)

        assertEquals(
            TrailerPlaybackSource(videoUrl = "https://example.com/live.m3u8", audioUrl = null),
            result
        )
    }

    @Test
    fun `YOUTUBE clip with stream url returns null`() {
        val clip = RetroClip(youtubeId = "live-id", title = "Live", durationSec = 3600, streamUrl = "https://example.com/live.m3u8")

        val result = RetroPlaybackPolicy.directSource(RetroChannelKind.YOUTUBE, clip)

        assertNull(result)
    }

    @Test
    fun `HLS clip missing stream url returns null`() {
        val clip = RetroClip(youtubeId = "live-id", title = "Live", durationSec = 3600, streamUrl = null)

        val result = RetroPlaybackPolicy.directSource(RetroChannelKind.HLS_LIVE, clip)

        assertNull(result)
    }
}
