package com.nuvio.tv.retrotv.playback

import com.nuvio.tv.retrotv.model.RetroClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroPlaybackPolicyTest {

    private fun clip(id: String) = RetroClip(
        youtubeId = id,
        title = id,
        durationSec = 60
    )

    @Test
    fun emptyClipsReturnsEmpty() {
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = emptyList(),
            primaryIndex = 0,
            deadIds = emptySet()
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun allFailedIterationLengthFour() {
        val clips = listOf(clip("a"), clip("b"), clip("c"), clip("d"))
        val result = RetroPlaybackPolicy.candidateIndices(clips, 0, emptySet())
        assertEquals(listOf(0, 1, 2, 3), result)
        assertEquals(4, result.size)
        assertTrue(RetroPlaybackPolicy.candidateIndices(clips, 0, setOf("a", "b", "c", "d")).isEmpty())
    }

    @Test
    fun rotationStartsAtPrimaryAndWraps() {
        val clips = listOf(clip("a"), clip("b"), clip("c"), clip("d"))
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = clips,
            primaryIndex = 2,
            deadIds = emptySet()
        )
        assertEquals(listOf(2, 3, 0, 1), result)
    }

    @Test
    fun dedupByYoutubeId() {
        val clips = listOf(clip("a"), clip("a"), clip("b"), clip("a"))
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = clips,
            primaryIndex = 0,
            deadIds = emptySet()
        )
        assertEquals(listOf(0, 2), result)
    }

    @Test
    fun skipsDeadIds() {
        val clips = listOf(clip("a"), clip("b"), clip("c"), clip("d"))
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = clips,
            primaryIndex = 0,
            deadIds = setOf("b", "d")
        )
        assertEquals(listOf(0, 2), result)
    }

    @Test
    fun respectsLimit() {
        val clips = listOf(clip("a"), clip("b"), clip("c"), clip("d"), clip("e"))
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = clips,
            primaryIndex = 0,
            deadIds = emptySet(),
            limit = 3
        )
        assertEquals(listOf(0, 1, 2), result)
    }

    @Test
    fun negativePrimaryIndexWraps() {
        val clips = listOf(clip("a"), clip("b"), clip("c"), clip("d"))
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = clips,
            primaryIndex = -1,
            deadIds = emptySet()
        )
        assertEquals(listOf(3, 0, 1, 2), result)
    }

    @Test
    fun returnsOriginalIndices() {
        val clips = listOf(clip("a"), clip("b"), clip("c"), clip("d"))
        val result = RetroPlaybackPolicy.candidateIndices(
            clips = clips,
            primaryIndex = 1,
            deadIds = setOf("c")
        )
        assertEquals(listOf(1, 3, 0), result)
        result.forEach { assertTrue(it in clips.indices) }
    }
}
