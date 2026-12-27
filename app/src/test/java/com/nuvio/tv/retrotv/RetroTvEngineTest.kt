package com.nuvio.tv.retrotv

import com.nuvio.tv.data.trailer.InAppYouTubeExtractor
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.playback.RetroTvStreamCache
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine
import com.nuvio.tv.retrotv.seeds.RetroChannelCatalog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RetroTvEngineTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMs(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis

    @Test
    fun `isHolidaySeason is active Nov 15 through Jan 5 and switches off Jan 6`() {
        assertFalse(BroadcastClockEngine.isHolidaySeason(utcMs(2026, 11, 14), utc))
        assertTrue(BroadcastClockEngine.isHolidaySeason(utcMs(2026, 11, 15), utc))
        assertTrue(BroadcastClockEngine.isHolidaySeason(utcMs(2026, 12, 5), utc))
        assertTrue(BroadcastClockEngine.isHolidaySeason(utcMs(2026, 12, 25), utc))
        assertTrue(BroadcastClockEngine.isHolidaySeason(utcMs(2027, 1, 5), utc))
        assertFalse(BroadcastClockEngine.isHolidaySeason(utcMs(2027, 1, 6), utc))
        assertFalse(BroadcastClockEngine.isHolidaySeason(utcMs(2026, 7, 4), utc))
    }

    @Test
    fun `isHolidayActive respects AUTO HOLIDAY and CLASSIC overrides`() {
        val decMs = utcMs(2026, 12, 20)
        val janMs = utcMs(2027, 1, 10)
        val julMs = utcMs(2026, 7, 4)

        assertTrue(BroadcastClockEngine.isHolidayActive(RetroSeasonMode.AUTO, decMs, utc))
        assertFalse(BroadcastClockEngine.isHolidayActive(RetroSeasonMode.AUTO, janMs, utc))
        assertTrue(BroadcastClockEngine.isHolidayActive(RetroSeasonMode.HOLIDAY, julMs, utc))
        assertFalse(BroadcastClockEngine.isHolidayActive(RetroSeasonMode.CLASSIC, decMs, utc))
    }

    @Test
    fun `buildDial in December mixes holiday channels with 25 plus classic 90s channels`() {
        val decMs = utcMs(2026, 12, 5)
        val dial = RetroChannelCatalog.buildDial(RetroSeasonMode.AUTO, decMs)

        assertTrue("Expected at least 55 channels on the December dial", dial.size >= 55)
        assertEquals(RetroChannelKind.PREVUE_GUIDE, dial.first { it.number == 1 }.kind)
        assertEquals(RetroChannelKind.WEATHER_SCAN, dial.first { it.number == 2 }.kind)
        assertEquals(RetroChannelKind.KNN_NEWS, dial.first { it.number == 3 }.kind)
        assertEquals("BEAU", dial.first { it.number == 99 }.callSign)
        assertEquals(RetroChannelKind.HIDDEN_100, dial.first { it.number == 100 }.kind)
        assertEquals(108, dial.last().number)
        assertEquals(RetroChannelKind.ROBOT_VACUUM, dial.first { it.number == 66 }.kind)

        assertEquals(RetroChannelKind.MARQUEE_TV, dial.first { it.number == 4 }.kind)
        assertEquals("WATCH", dial.first { it.number == 4 }.callSign)
        assertTrue(dial.first { it.number == 4 }.name.contains("Mazel Movieton", ignoreCase = true))
        assertFalse(dial.first { it.number == 4 }.isHoliday)
        assertEquals(RetroChannelKind.ECLIPSE_TOP10, dial.first { it.number == 5 }.kind)
        assertEquals("HITS5", dial.first { it.number == 5 }.callSign)
        assertFalse(dial.first { it.number == 5 }.isHoliday)
        assertEquals(RetroChannelKind.DEPARTURE_LOUNGE, dial.first { it.number == 6 }.kind)
        assertEquals("ELLA6", dial.first { it.number == 6 }.callSign)
        assertEquals(RetroChannelKind.REELZ_TV, dial.first { it.number == 7 }.kind)
        assertEquals("4REEL", dial.first { it.number == 7 }.callSign)
        assertTrue(dial.none { it.id == "retro_degrassi" || it.id == "retro_horror" })
        assertEquals("GAGS", dial.first { it.number == 12 }.callSign)
        assertEquals(RetroChannelKind.WEEKLY_EVENTS, dial.first { it.number == 13 }.kind)
        assertEquals("OLDTV", dial.first { it.number == 14 }.callSign)
        assertTrue(dial.first { it.number == 14 }.name.contains("Old Time", ignoreCase = true))
        val ch18 = dial.first { it.number == 18 }
        assertEquals("TREK", ch18.callSign)
        assertEquals(RetroChannelKind.HLS_LIVE, ch18.kind)
        assertFalse("Star Trek CH 18 should play live HLS video", ch18.isFakeChannel)
        val ch54 = dial.first { it.number == 54 }
        assertEquals("DS9", ch54.callSign)
        assertEquals(RetroChannelKind.HLS_LIVE, ch54.kind)
        val ch55 = dial.first { it.number == 55 }
        assertEquals("VOY", ch55.callSign)
        assertEquals(RetroChannelKind.HLS_LIVE, ch55.kind)
        assertEquals(RetroChannelKind.FINANCE_90S, dial.first { it.number == 20 }.kind)
        assertTrue(dial.first { it.number == 24 }.isHoliday)
        assertTrue(dial.first { it.number == 25 }.isHoliday)
        assertTrue(dial.first { it.number == 26 }.name.contains("Christmas Movies", ignoreCase = true))
        assertTrue(dial.first { it.number == 36 }.name.contains("Classic TV Christmas", ignoreCase = true))
        val ch37 = dial.first { it.number == 37 }
        assertEquals("MEN24", ch37.callSign)
        assertFalse("MEN24 CH 37 should play real video", ch37.isFakeChannel)
        assertEquals("SIT90", dial.first { it.number == 39 }.callSign)
        assertEquals("MIX90", dial.first { it.number == 40 }.callSign)
        assertTrue(dial.first { it.number == 45 }.name.contains("Muppet", ignoreCase = true))
        assertTrue(dial.first { it.number == 46 }.name.contains("YTV", ignoreCase = true))
        assertTrue(dial.first { it.number == 47 }.name.contains("90s Cartoons", ignoreCase = true))
        assertTrue(dial.first { it.number == 48 }.name.contains("Heritage", ignoreCase = true))
        assertEquals("DUCKT", dial.first { it.number == 9 }.callSign)
        assertEquals("DINOS", dial.first { it.number == 17 }.callSign)
        assertEquals("FAV90", dial.first { it.number == 22 }.callSign)
        assertEquals("HEART", dial.first { it.number == 41 }.callSign)
        assertEquals("CAN90", dial.first { it.number == 44 }.callSign)
        assertEquals("OPRAH", dial.first { it.number == 49 }.callSign)
        assertEquals("JUDGE", dial.first { it.number == 69 }.callSign)
        assertEquals(RetroChannelKind.HLS_LIVE, dial.first { it.number == 69 }.kind)
        assertEquals("PARDY", dial.first { it.number == 79 }.callSign)
        assertEquals("GAMES", dial.first { it.number == 80 }.callSign)
        assertEquals("FRESH", dial.first { it.number == 81 }.callSign)
        assertEquals("CHILL", dial.first { it.number == 82 }.callSign)
        assertEquals("BUFFY", dial.first { it.number == 88 }.callSign)
        assertTrue(dial.first { it.number == 50 }.name.contains("Gay News", ignoreCase = true))
        assertEquals("FRASR", dial.first { it.number == 51 }.callSign)
        assertEquals("SKIN", dial.first { it.number == 52 }.callSign)
        assertEquals("ODDSP", dial.first { it.number == 53 }.callSign)
        assertEquals("ER-TV", dial.first { it.number == 67 }.callSign)
        assertEquals("SANTA", dial.first { it.number == 28 }.callSign)
        assertEquals("MTV80", dial.first { it.number == 61 }.callSign)
        assertEquals(RetroChannelKind.HLS_LIVE, dial.first { it.number == 68 }.kind)
        assertEquals("HIST", dial.first { it.number == 74 }.callSign)
        assertEquals("NB-TV", dial.first { it.number == 77 }.callSign)
        assertEquals("BOYS", dial.first { it.number == 89 }.callSign)
        assertEquals(RetroChannelKind.HLS_LIVE, dial.first { it.number == 90 }.kind)
        assertEquals("DISCV", dial.first { it.number == 91 }.callSign)
        listOf(71, 74, 77, 81, 85, 88, 89, 91).forEach { chNum ->
            val egg = dial.first { it.number == chNum }
            assertEquals("CH $chNum should broadcast real video", RetroChannelKind.YOUTUBE, egg.kind)
            assertTrue("CH $chNum should have verified video clips", egg.clips.size >= 4)
        }
        assertTrue(dial.count { it.isHoliday } >= 14)

        val ytClips = dial.filter { it.kind == RetroChannelKind.YOUTUBE }.flatMap { it.clips }
        assertTrue("Expected rich verified catalog (>= 610 YouTube clips)", ytClips.size >= 610)
        val audioOnlyRegex = Regex("black\\s*screen|dark\\s*screen|screen\\s*off|audio\\s*only|blank\\s*screen|#live\\b", RegexOption.IGNORE_CASE)
        ytClips.forEach { clip ->
            assertEquals("Invalid YouTube ID: ${clip.youtubeId}", 11, clip.youtubeId.length)
            assertTrue("Clip duration must be positive: ${clip.title}", clip.durationSec > 0)
            assertFalse("Audio-only/black-screen clip not allowed: ${clip.title}", audioOnlyRegex.containsMatchIn(clip.title))
        }

        val hlsClips = dial.filter { it.kind == RetroChannelKind.HLS_LIVE }.flatMap { it.clips }
        assertTrue("Expected at least 9 live HLS channels (Star Trek, Sabrina, X-Files, MSW, RetroStrange, Degrassi, Cheers)", hlsClips.size >= 9)
        assertEquals(
            "CH 18 TREK, CH 54 DS9, and CH 55 VOY must use 3 strictly distinct Pluto TV feeds",
            3,
            setOf(
                ch18.clips.single().streamUrl,
                ch54.clips.single().streamUrl,
                ch55.clips.single().streamUrl
            ).size
        )
        assertTrue(ch18.clips.single().streamUrl!!.contains("5efbd39f8c4ce900075d7698"))
        assertTrue(ch54.clips.single().streamUrl!!.contains("65c69bbfd77d450008c7ffee"))
        assertTrue(ch55.clips.single().streamUrl!!.contains("634dacf51d90320007fcd5fa"))
        hlsClips.forEach { clip ->
            assertNotNull("HLS_LIVE clip must have streamUrl: ${clip.title}", clip.streamUrl)
            assertTrue("HLS_LIVE streamUrl must be m3u8: ${clip.streamUrl}", clip.streamUrl!!.contains(".m3u8"))
            assertTrue("Clip duration must be positive: ${clip.title}", clip.durationSec > 0)
        }
    }

    @Test
    fun `buildDial in January automatically switches to Classic 2027 dial with TIMEWARP on CH 25 and zero Christmas`() {
        val janMs = utcMs(2027, 1, 10)
        val dial = RetroChannelCatalog.buildDial(RetroSeasonMode.AUTO, janMs)

        val ch04 = dial.first { it.number == 4 }
        assertFalse(ch04.isHoliday)
        assertEquals(RetroChannelKind.MARQUEE_TV, ch04.kind)
        assertEquals("WATCH", ch04.callSign)
        assertTrue(ch04.name.contains("Mazel Movieton", ignoreCase = true))

        val ch05 = dial.first { it.number == 5 }
        assertEquals(RetroChannelKind.ECLIPSE_TOP10, ch05.kind)
        assertEquals("HITS5", ch05.callSign)
        assertEquals(RetroChannelKind.DEPARTURE_LOUNGE, dial.first { it.number == 6 }.kind)
        assertEquals(RetroChannelKind.REELZ_TV, dial.first { it.number == 7 }.kind)
        assertTrue(dial.none { it.id == "retro_degrassi" || it.id == "retro_horror" })

        val ch25 = dial.first { it.number == 25 }
        assertFalse(ch25.isHoliday)
        assertEquals("WARP", ch25.callSign)
        assertEquals("TIMEWARP", ch25.name)
    }

    @Test
    fun `resolveNow computes deterministic mid-broadcast seek and filters dead ids`() {
        val nowMs = utcMs(2026, 12, 5)
        val ch = RetroChannelCatalog.buildDial(RetroSeasonMode.AUTO, nowMs).first { it.number == 9 }

        val first = BroadcastClockEngine.resolveNow(ch, nowMs)
        assertNotNull(first)
        assertEquals(first!!.clip.durationSec * 1000L, first.seekPositionMs + first.remainingMs)
        assertNotNull(first.nextClip)

        val second = BroadcastClockEngine.resolveNow(ch, nowMs, deadYoutubeIds = setOf(first.clip.youtubeId))
        assertNotNull(second)
        assertEquals(first, second)

        // Graceful fallback if every clip is marked dead
        val allDead = ch.clips.map { it.youtubeId }.toSet()
        assertNotNull(BroadcastClockEngine.resolveNow(ch, nowMs, deadYoutubeIds = allDead))

        // Wrap-around on resolveNextAfter
        val wrapped = BroadcastClockEngine.resolveNextAfter(ch, ch.clips.lastIndex)
        assertEquals(ch.clips.first().youtubeId, wrapped?.youtubeId)
    }

    @Test
    fun `stream cache deduplicates caches within TTL marks dead ids and respects rate limit`() = runTest {
        val extractor = mockk<InAppYouTubeExtractor>()
        val cache = RetroTvStreamCache(extractor)
        val src = TrailerPlaybackSource(videoUrl = "https://cdn.example/v.mp4", audioUrl = "https://cdn.example/a.m4a")

        every { extractor.isRateLimited() } returns false
        coEvery { extractor.extractPlaybackSource("https://www.youtube.com/watch?v=abcdefghijk", 720) } returns src

        assertEquals(src, cache.resolve("abcdefghijk", 720))
        assertEquals(src, cache.resolve("abcdefghijk", 720))
        coVerify(exactly = 1) { extractor.extractPlaybackSource("https://www.youtube.com/watch?v=abcdefghijk", 720) }

        // Dead video is skipped on subsequent calls
        coEvery { extractor.extractPlaybackSource("https://www.youtube.com/watch?v=deadbeef123", 720) } returns null
        assertNull(cache.resolve("deadbeef123", 720))
        assertTrue(cache.isDead("deadbeef123"))
        assertNull(cache.resolve("deadbeef123", 720))
        coVerify(exactly = 1) { extractor.extractPlaybackSource("https://www.youtube.com/watch?v=deadbeef123", 720) }

        // Rate-limited video is NOT marked dead and succeeds once rate limit clears
        every { extractor.isRateLimited() } returns true
        assertNull(cache.resolve("ratelimit12", 720))
        assertFalse(cache.isDead("ratelimit12"))

        every { extractor.isRateLimited() } returns false
        coEvery { extractor.extractPlaybackSource("https://www.youtube.com/watch?v=ratelimit12", 720) } returns src
        assertEquals(src, cache.resolve("ratelimit12", 720))
        coVerify(exactly = 1) { extractor.extractPlaybackSource("https://www.youtube.com/watch?v=ratelimit12", 720) }
    }
}
