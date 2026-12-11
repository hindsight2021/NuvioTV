package com.nuvio.tv.retrotv.schedule

import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReliabilityClockTest {

    private fun clip(id: String, durationSec: Int) = RetroClip(
        youtubeId = id,
        title = "Clip $id",
        durationSec = durationSec
    )

    private fun channel(
        id: String = "retro-test-channel",
        clips: List<RetroClip> = listOf(
            clip("a", 600),
            clip("b", 900),
            clip("c", 1200)
        )
    ) = RetroChannel(
        id = id,
        number = 4,
        callSign = "WRTRO",
        name = "Retro Test",
        tagline = "Testing the dial",
        category = "Test",
        accentHex = 0xFF00FF00L,
        kind = RetroChannelKind.YOUTUBE,
        clips = clips
    )

    private fun utcMs(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, month, day, hour, minute, 0)
        return cal.timeInMillis
    }

    @Test
    fun sameChannelAndTimeWithExclusionsReturnsSameClipIndexAndSeek() {
        val ch = channel()
        val nowMs = 1_700_000_000_000L
        val dead = setOf("b")

        val first = BroadcastClockEngine.resolveNow(ch, nowMs)
        val second = BroadcastClockEngine.resolveNow(ch, nowMs, dead)

        assertNotNull(first)
        assertNotNull(second)
        assertEquals(first!!.clip.youtubeId, second!!.clip.youtubeId)
        assertEquals(first.clipIndex, second.clipIndex)
        assertEquals(first.seekPositionMs, second.seekPositionMs)
        assertEquals(first.remainingMs, second.remainingMs)
        assertEquals(first.nextClip?.youtubeId, second.nextClip?.youtubeId)
    }

    @Test
    fun resolveNextAfterSkipsDeadAndWraps() {
        val ch = channel()
        val dead = setOf("b")

        val next = BroadcastClockEngine.resolveNextAfter(ch, 0, dead)
        assertNotNull(next)
        assertEquals("c", next!!.youtubeId)

        val wrapped = BroadcastClockEngine.resolveNextAfter(ch, 2, dead)
        assertNotNull(wrapped)
        assertEquals("a", wrapped!!.youtubeId)
    }

    @Test
    fun allDeadNextReturnsNull() {
        val ch = channel()
        val dead = setOf("a", "b", "c")

        assertNull(BroadcastClockEngine.resolveNextAfter(ch, 0, dead))
    }

    @Test
    fun emptyClipsResolveNowReturnsNull() {
        val ch = channel(clips = emptyList())
        assertNull(BroadcastClockEngine.resolveNow(ch, 1_700_000_000_000L))
    }

    @Test
    fun singleThreeHourClipYieldsExactFortyMinuteSeek() {
        val ch = channel(clips = listOf(clip("solo", 3 * 60 * 60)))
        val seedOffset = (ch.id.hashCode().toLong() and 0x7fffffffL) * 137L
        val nowMs = 40L * 60L * 1000L - seedOffset

        val slot = BroadcastClockEngine.resolveNow(ch, nowMs)
        assertNotNull(slot)
        assertEquals("solo", slot!!.clip.youtubeId)
        assertEquals(0, slot.clipIndex)
        assertEquals(40L * 60L * 1000L, slot.seekPositionMs)
    }

    @Test
    fun defaultAtlanticHolidayBoundaryNovember15() {
        val atlantic = TimeZone.getTimeZone("America/Halifax")

        val before = utcMs(2026, Calendar.NOVEMBER, 15, 3, 59)
        val at = utcMs(2026, Calendar.NOVEMBER, 15, 4, 0)

        assertFalse(BroadcastClockEngine.isHolidaySeason(before, atlantic))
        assertTrue(BroadcastClockEngine.isHolidaySeason(at, atlantic))
    }
}