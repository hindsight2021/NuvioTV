package com.nuvio.tv.retrotv.playback

import com.nuvio.tv.data.trailer.InAppYouTubeExtractor
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class RetroTvStreamCacheTest {

    private fun newSource(url: String = "https://example.com/video.mp4"): TrailerPlaybackSource =
        TrailerPlaybackSource(videoUrl = url, audioUrl = null)

    private fun newExtractor(): InAppYouTubeExtractor {
        val extractor = mockk<InAppYouTubeExtractor>()
        every { extractor.isRateLimited() } returns false
        return extractor
    }

    @Test
    fun concurrentResolveDeduplicatesExtraction() = runBlocking {
        val extractor = newExtractor()
        val gate = CompletableDeferred<Unit>()
        val callCount = AtomicInteger(0)
        val src = newSource()

        coEvery { extractor.extractPlaybackSource(any(), any()) } coAnswers {
            callCount.incrementAndGet()
            gate.await()
            src
        }

        val cache = RetroTvStreamCache(extractor)

        val results = coroutineScope {
            val first = async { cache.resolve("vid1") }
            val second = async { cache.resolve("vid1") }
            val third = async { cache.resolve("vid1") }

            // Give the coroutines a chance to enter resolve and register in-flight.
            kotlinx.coroutines.delay(100)
            gate.complete(Unit)

            listOf(
                withTimeout(5_000) { first.await() },
                withTimeout(5_000) { second.await() },
                withTimeout(5_000) { third.await() }
            )
        }

        assertEquals(1, callCount.get())
        results.forEach { assertSame(src, it) }
    }

    @Test
    fun ownerCancellationDoesNotMarkDeadAndWaitersComplete() = runBlocking {
        val extractor = newExtractor()
        val gate = CompletableDeferred<Unit>()
        val src = newSource()

        coEvery { extractor.extractPlaybackSource(any(), any()) } coAnswers {
            gate.await()
            src
        }

        val cache = RetroTvStreamCache(extractor)

        coroutineScope {
            val owner = async { cache.resolve("vid2") }
            kotlinx.coroutines.delay(100)

            val waiter = async { cache.resolve("vid2") }
            kotlinx.coroutines.delay(100)

            owner.cancel()
            gate.complete(Unit)

            val waiterResult = withTimeout(5_000) { waiter.await() }
            assertNull(waiterResult)
        }

        assertFalse(cache.isDead("vid2"))
    }

    @Test
    fun markDeadExpiresAfterQuarantine() {
        val extractor = newExtractor()
        val cache = RetroTvStreamCache(extractor)

        cache.markDead("a", 1000L)

        assertTrue(cache.isDead("a", 30_999L))
        assertFalse(cache.isDead("a", 31_000L))
    }

    @Test
    fun invalidateCausesSecondExtraction() = runBlocking {
        val extractor = newExtractor()
        val callCount = AtomicInteger(0)
        val src1 = newSource("https://example.com/video1.mp4")
        val src2 = newSource("https://example.com/video2.mp4")

        coEvery { extractor.extractPlaybackSource(any(), any()) } coAnswers {
            val n = callCount.incrementAndGet()
            if (n == 1) src1 else src2
        }

        val cache = RetroTvStreamCache(extractor)

        val first = cache.resolve("vid3")
        assertSame(src1, first)
        assertEquals(1, callCount.get())

        cache.invalidate("vid3")

        val second = cache.resolve("vid3")
        assertSame(src2, second)
        assertEquals(2, callCount.get())
    }

    @Test
    fun ttlExpiryUsesRealClock() = runBlocking {
        val extractor = newExtractor()
        val src = newSource()
        coEvery { extractor.extractPlaybackSource(any(), any()) } returns src

        val cache = RetroTvStreamCache(extractor)

        val beforeResolve = System.currentTimeMillis()
        val resolved = cache.resolve("vid4")
        assertSame(src, resolved)

        val capturedNow = System.currentTimeMillis()
        assertTrue(capturedNow >= beforeResolve)

        // Valid at current real time.
        val validNow = System.currentTimeMillis()
        assertNotNull(cache.peekCached("vid4", validNow))

        // Expired well past TTL.
        val expiredNow = capturedNow + RetroTvStreamCache.TTL_MS + 10_000L
        assertNull(cache.peekCached("vid4", expiredNow))
    }

    @Test
    fun resetSessionClearsCacheAndDeadList() = runBlocking {
        val extractor = newExtractor()
        val src = newSource()
        coEvery { extractor.extractPlaybackSource(any(), any()) } returns src

        val cache = RetroTvStreamCache(extractor)

        cache.resolve("vid5")
        cache.markDead("vid6", System.currentTimeMillis())

        assertNotNull(cache.peekCached("vid5"))
        assertTrue(cache.isDead("vid6"))

        cache.resetSession()

        assertNull(cache.peekCached("vid5"))
        assertFalse(cache.isDead("vid6"))
    }
}