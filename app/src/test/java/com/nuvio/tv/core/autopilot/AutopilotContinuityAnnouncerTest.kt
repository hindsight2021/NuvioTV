package com.nuvio.tv.core.autopilot

import com.nuvio.tv.core.playlist.PlaylistItem
import com.nuvio.tv.core.playlist.PlaylistManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutopilotContinuityAnnouncerTest {

    @After
    fun tearDown() {
        PlaylistManager.clear()
    }

    @Test
    fun `formatShowLabel omits raw episode code titles and formats cleanly`() {
        val rawItem = ContinuityShowItem(
            show = "Malcolm in the Middle",
            season = 3,
            episode = 7,
            episodeTitle = "S03E07"
        )
        assertEquals(
            "Malcolm in the Middle · S03E07",
            AutopilotContinuityAnnouncer.formatShowLabel(rawItem)
        )

        val titledItem = ContinuityShowItem(
            show = "Modern Family",
            season = 7,
            episode = 9,
            episodeTitle = "White Christmas"
        )
        assertEquals(
            "Modern Family · S07E09 · White Christmas",
            AutopilotContinuityAnnouncer.formatShowLabel(titledItem)
        )
    }

    @Test
    fun `local BBC fallback mentions watched, on deck, and coming up after`() {
        val script = AutopilotContinuityAnnouncer.buildLocalFallbackScript(
            justWatched = ContinuityShowItem("Friends", 2, 9, "The One with Phoebe's Dad"),
            upNext = ContinuityShowItem("Malcolm in the Middle", 3, 7, "Christmas"),
            comingUpAfter = ContinuityShowItem("Modern Family", 7, 9, "White Christmas")
        )
        assertTrue(script.contains("Friends"))
        assertTrue(script.contains("Malcolm in the Middle"))
        assertTrue(script.contains("Modern Family"))
        assertTrue(script.contains("White Christmas"))
    }

    @Test
    fun `PlaylistManager peekAfterNext returns second queued show without mutating queue`() {
        PlaylistManager.clear()
        val ep1 = PlaylistItem(contentId = "tt0212671", videoId = "tt0212671:3:7", title = "Christmas", seriesTitle = "Malcolm in the Middle", season = 3, episode = 7)
        val ep2 = PlaylistItem(contentId = "tt1442437", videoId = "tt1442437:7:9", title = "White Christmas", seriesTitle = "Modern Family", season = 7, episode = 9)
        PlaylistManager.addToQueue(ep1)
        assertNull(PlaylistManager.peekAfterNext())

        PlaylistManager.addToQueue(ep2)
        assertEquals(ep1, PlaylistManager.peekNext())
        assertEquals(ep2, PlaylistManager.peekAfterNext())
        assertEquals(2, PlaylistManager.queue.value.size)
    }
}
