package com.nuvio.tv.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingEnrichmentCacheMetaTest {

    @Test
    fun `encode and decode round-trips meta summaries including nested videos`() {
        val nowMs = 1_700_000_000_000L
        val ttlMs = 6L * 60L * 60L * 1000L
        val original = linkedMapOf(
            "tt0121955" to CachedCwMetaEntry(
                id = "tt0121955",
                name = "South Park",
                poster = "https://example.com/poster.jpg",
                backdropUrl = "https://example.com/bg.jpg",
                logo = "https://example.com/logo.png",
                description = "Animated comedy",
                genres = listOf("Animation", "Comedy"),
                releaseInfo = "1997-",
                status = "Continuing",
                imdbRating = 8.7f,
                language = "en",
                country = "US",
                videos = listOf(
                    CachedCwVideoEntry(
                        id = "tt0121955:26:1",
                        title = "Cupid Ye",
                        released = "2023-02-08T20:00:00Z",
                        thumbnail = "https://example.com/thumb.jpg",
                        season = 26,
                        episode = 1,
                        overview = "Episode overview",
                        available = true
                    ),
                    CachedCwVideoEntry(
                        id = "tt0121955:26:2",
                        title = null,
                        released = null,
                        thumbnail = null,
                        season = 26,
                        episode = 2,
                        overview = null,
                        available = null
                    )
                ),
                savedAtMs = nowMs - 60_000L
            )
        )

        val json = encodeMetaSummariesJson(original)
        val decoded = decodeMetaSummariesJson(json, nowMs = nowMs, ttlMs = ttlMs)

        assertEquals(1, decoded.size)
        val entry = decoded["tt0121955"]!!
        assertEquals("tt0121955", entry.id)
        assertEquals("South Park", entry.name)
        assertEquals(listOf("Animation", "Comedy"), entry.genres)
        assertEquals(8.7f, entry.imdbRating!!, 0.001f)
        assertEquals(2, entry.videos.size)
        assertEquals("tt0121955:26:1", entry.videos[0].id)
        assertEquals(26, entry.videos[0].season)
        assertEquals(1, entry.videos[0].episode)
        assertEquals(true, entry.videos[0].available)
        assertNull(entry.videos[1].title)
        assertNull(entry.videos[1].available)
    }

    @Test
    fun `decode drops expired entries and skips malformed entries without failing`() {
        val nowMs = 1_700_000_000_000L
        val ttlMs = 3_600_000L
        val freshSavedAt = nowMs - 1_000L
        val expiredSavedAt = nowMs - ttlMs - 1_000L
        val raw = """
            {
              "fresh": {"id": "tt111", "name": "Fresh Show", "savedAtMs": $freshSavedAt, "videos": [{"id": "tt111:1:1", "season": 1, "episode": 1}]},
              "expired": {"id": "tt222", "name": "Old Show", "savedAtMs": $expiredSavedAt},
              "corrupt_non_object": "not an object",
              "corrupt_missing_id": {"name": "No Id", "savedAtMs": $freshSavedAt}
            }
        """.trimIndent()

        val decoded = decodeMetaSummariesJson(raw, nowMs = nowMs, ttlMs = ttlMs)

        assertEquals(1, decoded.size)
        assertTrue(decoded.containsKey("fresh"))
        assertFalse(decoded.containsKey("expired"))
        assertFalse(decoded.containsKey("corrupt_non_object"))
        assertFalse(decoded.containsKey("corrupt_missing_id"))
        assertEquals(1, decoded["fresh"]!!.videos.size)
    }

    @Test
    fun `decode returns empty map on invalid json`() {
        assertTrue(decodeMetaSummariesJson("{not valid json", nowMs = 1_000L, ttlMs = 1_000L).isEmpty())
        assertTrue(decodeMetaSummariesJson("[]", nowMs = 1_000L, ttlMs = 1_000L).isEmpty())
        assertTrue(decodeMetaSummariesJson("", nowMs = 1_000L, ttlMs = 1_000L).isEmpty())
    }
}
