package com.nuvio.tv.retrotv.cache

import android.util.Log
import com.nuvio.tv.retrotv.weather.RetroExtraChannelsRepository
import com.nuvio.tv.retrotv.weather.RetroWeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Background startup pre-warmer for all RetroTV AI broadcast channels
 * (Weather, KNN News, Marquee, Eclipse Top 10, Departure Lounge, 4ReelZ, Events, Finance, Guide Ads).
 *
 * Runs asynchronously after Nuvio starts so:
 * 1) Persisted disk-cached JSON payloads hydrate into RAM in <10 ms for instant 0 ms tuning.
 * 2) CT 111's lazy hourly/daily AI generation & MP3 synthesis is triggered in the background
 *    BEFORE the user ever opens RetroTV, and narration/music MP3s are cached to local flash.
 * 3) Zero impact on Nuvio's cold-start splash or Home screen latency (starts after a 2s stagger).
 */
@Singleton
class RetroAiPrewarmer @Inject constructor(
    private val cache: RetroAiChannelCache,
    private val weatherRepository: RetroWeatherRepository,
    private val extraChannelsRepository: RetroExtraChannelsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)

    fun startOnAppLaunch() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            // Brief stagger so cold-start Home/Continue Watching gets full flash I/O priority first
            delay(STARTUP_HYDRATE_DELAY_MS)

            // Phase 1: Immediate (<10 ms) disk -> RAM hydration so even instant RetroTV launch has cached shows
            runCatching {
                weatherRepository.hydrateFromDiskCache()
                extraChannelsRepository.hydrateFromDiskCache()
            }

            // Defer network warm-up so Home screen & Continue Watching get 100% bandwidth first
            delay(STARTUP_NETWORK_DELAY_MS)

            while (isActive) {
                warmAllAiChannels()
                delay(PERIODIC_REFRESH_MS)
            }
        }
    }

    /**
     * Triggers bounded parallel refresh + MP3 audio caching across all AI broadcast channels.
     * Safe to invoke anytime (e.g., when entering RetroTV); never throws.
     */
    suspend fun warmAllAiChannels() = coroutineScope {
        val gate = Semaphore(MAX_CONCURRENT_WARMUPS)
        val jobs = listOf(
            // High-priority hero AI channels first (CH 04 default, CH 02 Weather, CH 03 KNN, CH 20 Finance)
            async { gate.withPermit { runCatching { extraChannelsRepository.fetchMarqueeShow(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { weatherRepository.fetchLiveWeather(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { extraChannelsRepository.fetchKnnNews(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { weatherRepository.fetchFinanceSnapshot(force = false, allowStale = false) } } },
            // Secondary AI channels (CH 05 Top 10, CH 06 Departure Lounge, CH 07 4ReelZ, CH 13 Events, CH 01 Guide Ads)
            async { gate.withPermit { runCatching { extraChannelsRepository.fetchEclipseTop10(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { extraChannelsRepository.fetchDepartureLounge(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { extraChannelsRepository.fetchReelzFeed(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { weatherRepository.fetchWeeklyEvents(force = false, allowStale = false) } } },
            async { gate.withPermit { runCatching { extraChannelsRepository.fetchGuideV2Ads(allowStale = false) } } }
        )
        runCatching { jobs.awaitAll() }
            .onSuccess { Log.d(TAG, "Background AI channel pre-warm pass complete (cache active=${RetroAiChannelCache.activeInstance != null})") }
    }

    private companion object {
        const val TAG = "RetroAiPrewarmer"
        const val STARTUP_HYDRATE_DELAY_MS = 2_500L
        const val STARTUP_NETWORK_DELAY_MS = 15_000L
        const val PERIODIC_REFRESH_MS = 20L * 60L * 1000L // 20 minutes
        const val MAX_CONCURRENT_WARMUPS = 2
    }
}
