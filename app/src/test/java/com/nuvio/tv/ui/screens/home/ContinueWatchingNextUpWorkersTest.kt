package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.WatchProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class ContinueWatchingNextUpWorkersTest {

    private fun seed(contentId: String): WatchProgress = WatchProgress(
        contentId = contentId,
        contentType = "series",
        name = "",
        poster = null,
        backdrop = null,
        logo = null,
        videoId = "",
        season = 2,
        episode = 4,
        episodeTitle = null,
        position = 1L,
        duration = 1L,
        lastWatched = 1000L,
        progressPercent = 100f
    )

    private fun seeds(vararg ids: String): List<WatchProgress> = ids.map { seed(it) }

    @Test
    fun orderNextUpSeeds_placesAdvancedFirstThenCachedThenUncached() {
        val advanced = setOf("tmdb:32294")
        val cached = setOf("tmdb:100", "tmdb:200")
        val input = seeds("tmdb:300", "tmdb:100", "tmdb:32294", "tmdb:200", "tmdb:400")

        val ordered = orderNextUpSeedsForLookup(
            seedsCandidates = input,
            advancedSeedContentIds = advanced,
            maxUncachedLookups = 10,
            isCached = { it.contentId in cached }
        )

        assertEquals(
            listOf("tmdb:32294", "tmdb:100", "tmdb:200", "tmdb:300", "tmdb:400"),
            ordered.map { it.contentId }
        )
    }

    @Test
    fun orderNextUpSeeds_preservesRelativeOrderWithinEachTier() {
        val advanced = setOf("tmdb:1", "tmdb:2")
        val cached = setOf("tmdb:10", "tmdb:11")
        val input = seeds("tmdb:20", "tmdb:10", "tmdb:2", "tmdb:21", "tmdb:1", "tmdb:11")

        val ordered = orderNextUpSeedsForLookup(
            seedsCandidates = input,
            advancedSeedContentIds = advanced,
            maxUncachedLookups = 10,
            isCached = { it.contentId in cached }
        )

        assertEquals(
            listOf("tmdb:2", "tmdb:1", "tmdb:10", "tmdb:11", "tmdb:20", "tmdb:21"),
            ordered.map { it.contentId }
        )
    }

    @Test
    fun orderNextUpSeeds_deduplicatesContentIds() {
        val advanced = setOf("tmdb:5")
        val cached = setOf("tmdb:7")
        val input = seeds("tmdb:5", "tmdb:7", "tmdb:5", "tmdb:7", "tmdb:9")

        val ordered = orderNextUpSeedsForLookup(
            seedsCandidates = input,
            advancedSeedContentIds = advanced,
            maxUncachedLookups = 10,
            isCached = { it.contentId in cached }
        )

        assertEquals(
            listOf("tmdb:5", "tmdb:7", "tmdb:9"),
            ordered.map { it.contentId }
        )
    }

    @Test
    fun orderNextUpSeeds_enforcesMaxUncachedLookupsWithoutDroppingCached() {
        val advanced = setOf("tmdb:1")
        val cached = setOf("tmdb:10", "tmdb:11")
        // Tier 1 uncached: tmdb:1. Tier 3 uncached: tmdb:20, tmdb:21, tmdb:22.
        val input = seeds("tmdb:20", "tmdb:10", "tmdb:1", "tmdb:21", "tmdb:11", "tmdb:22")

        val ordered = orderNextUpSeedsForLookup(
            seedsCandidates = input,
            advancedSeedContentIds = advanced,
            maxUncachedLookups = 2,
            isCached = { it.contentId in cached }
        )

        // 2 uncached allowed: tmdb:1 (advanced) + tmdb:20 (first tier 3).
        // Cached seeds tmdb:10, tmdb:11 must remain.
        assertEquals(
            listOf("tmdb:1", "tmdb:10", "tmdb:11", "tmdb:20"),
            ordered.map { it.contentId }
        )
    }

    @Test
    fun runPriorityNextUpWorkers_startsSeedsInPriorityOrder_concurrency1() = runBlocking {
        val input = seeds("tmdb:1", "tmdb:2", "tmdb:3", "tmdb:4")
        val started = Collections.synchronizedList(mutableListOf<String>())

        val results = runPriorityNextUpWorkers(
            seeds = input,
            concurrency = 1,
            workerDispatcher = Dispatchers.Default,
            keyOf = { it.contentId },
            processSeed = { seed ->
                started.add(seed.contentId)
                seed
            },
            onPartialUpdate = { }
        )

        assertEquals(listOf("tmdb:1", "tmdb:2", "tmdb:3", "tmdb:4"), started.toList())
        assertEquals(listOf("tmdb:1", "tmdb:2", "tmdb:3", "tmdb:4"), results.map { it.contentId })
    }

    @Test
    fun runPriorityNextUpWorkers_firstSeedAlwaysStartsInLeadingBatch() = runBlocking {
        val input = seeds(*(1..40).map { "tmdb:$it" }.toTypedArray())
        val started = Collections.synchronizedList(mutableListOf<String>())

        val results = runPriorityNextUpWorkers(
            seeds = input,
            concurrency = 4,
            workerDispatcher = Dispatchers.Default,
            keyOf = { it.contentId },
            processSeed = { seed ->
                started.add(seed.contentId)
                delay(5L)
                seed
            },
            onPartialUpdate = { }
        )

        assertEquals(40, results.size)
        // With a 4-worker pool pulling sequentially from AtomicInteger(0), the very first
        // 4 seeds are always claimed before seed 5..40 can ever start.
        assertEquals(
            setOf("tmdb:1", "tmdb:2", "tmdb:3", "tmdb:4"),
            started.take(4).toSet()
        )
    }

    @Test
    fun runPriorityNextUpWorkers_slowPartialUpdateDoesNotBlockWorkers() = runBlocking {
        val input = seeds("tmdb:1", "tmdb:2", "tmdb:3", "tmdb:4", "tmdb:5", "tmdb:6")
        val partialUpdates = AtomicInteger(0)

        val start = System.currentTimeMillis()
        val results = runPriorityNextUpWorkers(
            seeds = input,
            concurrency = 4,
            workerDispatcher = Dispatchers.Default,
            partialPublishThrottleMs = 50L,
            keyOf = { it.contentId },
            processSeed = { seed ->
                delay(10L)
                seed
            },
            onPartialUpdate = {
                partialUpdates.incrementAndGet()
                delay(300L)
            }
        )
        val elapsed = System.currentTimeMillis() - start

        assertEquals(6, results.size)
        // Workers must not serialize behind 6 * 300ms = 1800ms of slow UI updates.
        assertTrue("Workers took too long: ${elapsed}ms", elapsed < 900L)
    }

    @Test
    fun runPriorityNextUpWorkers_skipsNullResultsAndPreservesNonNulls() = runBlocking {
        val input = seeds("tmdb:1", "tmdb:2", "tmdb:3")

        val results = runPriorityNextUpWorkers(
            seeds = input,
            concurrency = 2,
            workerDispatcher = Dispatchers.Default,
            keyOf = { it.contentId },
            processSeed = { seed ->
                if (seed.contentId == "tmdb:2") null else seed
            },
            onPartialUpdate = { }
        )

        assertEquals(setOf("tmdb:1", "tmdb:3"), results.map { it.contentId }.toSet())
    }
}
