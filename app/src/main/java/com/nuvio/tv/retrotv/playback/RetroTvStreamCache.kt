package com.nuvio.tv.retrotv.playback

import com.nuvio.tv.data.trailer.InAppYouTubeExtractor
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Session-scoped YouTube stream resolution cache for Retro TV.
 *
 * - Deduplicates concurrent extractions for the same video ID.
 * - Caches valid resolved URLs for 3 hours (matching Nuvio's trailer cache TTL).
 * - Maintains a session dead-ID blacklist so deleted or blocked videos are automatically
 *   skipped without breaking channel surfing immersion.
 * - Respects [InAppYouTubeExtractor.isRateLimited] so rapid surfing never hammers YouTube.
 */
@Singleton
class RetroTvStreamCache @Inject constructor(
    private val youTubeExtractor: InAppYouTubeExtractor
) {
    private data class CachedSource(
        val source: TrailerPlaybackSource,
        val cachedAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CachedSource>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<TrailerPlaybackSource?>>()
    private val quarantine = ConcurrentHashMap<String, Long>()

    fun isRateLimited(): Boolean = youTubeExtractor.isRateLimited()

    fun peekCached(youtubeId: String, nowMs: Long = System.currentTimeMillis()): TrailerPlaybackSource? {
        val entry = cache[youtubeId] ?: return null
        if (nowMs - entry.cachedAtMs > TTL_MS) {
            cache.remove(youtubeId, entry)
            return null
        }
        return entry.source
    }

    /** Transiently quarantines a video for [QUARANTINE_MS]; it is not permanently dead. */
    fun markDead(youtubeId: String, nowMs: Long = System.currentTimeMillis()) {
        quarantine[youtubeId] = nowMs + QUARANTINE_MS
        cache.remove(youtubeId)
    }

    fun isDead(youtubeId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val expiry = quarantine[youtubeId] ?: return false
        if (expiry <= nowMs) {
            quarantine.remove(youtubeId, expiry)
            return false
        }
        return true
    }

    fun deadIdsSnapshot(nowMs: Long = System.currentTimeMillis()): Set<String> {
        quarantine.entries.removeIf { it.value <= nowMs }
        return quarantine.keys.toSet()
    }

    fun clearDeadList() {
        quarantine.clear()
    }

    /** Invalidates a single cached/quarantined entry without touching in-flight work. */
    fun invalidate(youtubeId: String) {
        cache.remove(youtubeId)
        quarantine.remove(youtubeId)
    }

    /** Clears cached sources and quarantine but leaves in-flight resolutions intact. */
    fun resetSession() {
        cache.clear()
        quarantine.clear()
    }

    suspend fun resolve(
        youtubeId: String,
        maxVideoHeight: Int = 720,
        nowMs: Long = System.currentTimeMillis()
    ): TrailerPlaybackSource? {
        if (youtubeId.isBlank() || isDead(youtubeId, nowMs)) return null

        peekCached(youtubeId, nowMs)?.let { return it }

        if (youTubeExtractor.isRateLimited()) return null

        val newDeferred = CompletableDeferred<TrailerPlaybackSource?>()
        val existing = inFlight.putIfAbsent(youtubeId, newDeferred)
        if (existing != null) {
            return existing.await()
        }

        try {
            val watchUrl = "https://www.youtube.com/watch?v=$youtubeId"
            val resolved = youTubeExtractor.extractPlaybackSource(
                youtubeUrl = watchUrl,
                maxVideoHeight = maxVideoHeight
            )
            if (resolved != null) {
                cache[youtubeId] = CachedSource(resolved, System.currentTimeMillis())
            } else if (!youTubeExtractor.isRateLimited()) {
                markDead(youtubeId)
            }
            newDeferred.complete(resolved)
            return resolved
        } catch (t: Throwable) {
            newDeferred.complete(null)
            throw t
        } finally {
            inFlight.remove(youtubeId, newDeferred)
        }
    }

    companion object {
        const val TTL_MS: Long = 3L * 60L * 60L * 1000L // 3 hours
        const val QUARANTINE_MS: Long = 30L * 1000L // 30 seconds
    }
}
