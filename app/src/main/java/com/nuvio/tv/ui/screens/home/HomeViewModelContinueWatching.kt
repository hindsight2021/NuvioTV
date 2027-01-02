package com.nuvio.tv.ui.screens.home

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.util.BROADCAST_AIR_BUFFER_HOURS
import com.nuvio.tv.core.util.POST_BROADCAST_AIR_BUFFER_HOURS
import com.nuvio.tv.core.util.isEpisodeReleaseAired
import com.nuvio.tv.core.util.parseEpisodeReleaseInstant
import com.nuvio.tv.core.util.reconcileEpisodeReleaseTimestamp
import com.nuvio.tv.data.local.SeriesAirStatus
import com.nuvio.tv.data.local.SeriesValidationInput
import com.nuvio.tv.core.util.selectEpisodeReleaseValue
import com.nuvio.tv.domain.model.ContinueWatchingSortMode
import com.nuvio.tv.domain.model.NextUpRowPosition
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.isContinueWatchingNextUpDismissed
import com.nuvio.tv.domain.model.nextUpEpisodeDismissKey
import com.nuvio.tv.domain.model.nextUpSeriesDeleteDismissKey
import com.nuvio.tv.domain.model.normalizeLanguageCode
import com.nuvio.tv.domain.model.countryToLanguageCode
import com.nuvio.tv.ui.util.parseEpisodeReleaseDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val CW_MAX_RECENT_PROGRESS_ITEMS = 300
private const val CW_MAX_NEXT_UP_LOOKUPS = 40
private const val CW_MAX_NEXT_UP_CONCURRENCY = 3
private const val CW_MAX_OLDER_SEED_CONCURRENCY = 2
private const val CW_MAX_ENRICHMENT_CONCURRENCY = 2
private const val CW_PROGRESS_DEBOUNCE_MS = 350L
private const val CW_META_ATTEMPT_TIMEOUT_MS = 2_500L
private const val CW_META_SEED_BUDGET_MS = 4_500L

private data class ProgressSnapshot(
    val items: List<WatchProgress>,
    val nextUpSeeds: List<WatchProgress>,
    val hasLoadedRemoteProgress: Boolean
)

private data class ContinueWatchingSettingsSnapshot(
    val items: List<WatchProgress>,
    val nextUpSeeds: List<WatchProgress>,
    val daysCap: Int,
    val dismissedNextUp: Set<String>,
    val showUnairedNextUp: Boolean,
    val nextUpFromFurthestEpisode: Boolean,
    val continueWatchingSortMode: ContinueWatchingSortMode,
    val separateNextUpRow: Boolean = false,
    val nextUpRowPosition: NextUpRowPosition = NextUpRowPosition.BELOW_CONTINUE_WATCHING,
    val watchedItemsVersion: Int,  // triggers re-evaluation when watched items change
    val hasLoadedRemoteProgress: Boolean,
    val watchedItems: List<com.nuvio.tv.domain.model.WatchedItem> = emptyList(),
    val libraryItemIds: Set<String> = emptySet(),
    val pornSafeMode: Boolean = false
)

private fun computeWatchedEpisodeSet(
    contentId: String,
    watchedItems: List<com.nuvio.tv.domain.model.WatchedItem>,
    progressItems: List<WatchProgress>,
    siblingsMap: Map<String, Set<String>>,
    providerWatchedEpisodes: Map<String, Set<Pair<Int, Int>>> = emptyMap()
): Set<Pair<Int, Int>> {
    val siblings = siblingsMap[contentId]
    val allIds = if (siblings != null && "__ambiguous__" !in siblings) {
        siblings + contentId
    } else {
        setOf(contentId)
    }
    val watchedSet = HashSet<Pair<Int, Int>>()
    for (id in allIds) {
        providerWatchedEpisodes[id]?.let(watchedSet::addAll)
    }
    for (item in watchedItems) {
        if (item.contentId in allIds && item.season != null && item.episode != null) {
            watchedSet.add(item.season to item.episode)
        }
    }
    for (p in progressItems) {
        if (p.contentId in allIds && p.season != null && p.episode != null && (p.isCompleted() || (p.progressPercent != null && p.progressPercent >= 80f))) {
            watchedSet.add(p.season to p.episode)
        }
    }
    return watchedSet
}

private fun computeWatchedEpisodeTimestamps(
    contentId: String,
    watchedItems: List<com.nuvio.tv.domain.model.WatchedItem>,
    progressItems: List<WatchProgress>,
    siblingsMap: Map<String, Set<String>>
): Map<Pair<Int, Int>, Long> {
    val siblings = siblingsMap[contentId]
    val allIds = if (siblings != null && "__ambiguous__" !in siblings) {
        siblings + contentId
    } else {
        setOf(contentId)
    }
    val timestamps = HashMap<Pair<Int, Int>, Long>()
    for (item in watchedItems) {
        if (item.contentId in allIds && item.season != null && item.episode != null) {
            val key = item.season to item.episode
            val existing = timestamps[key]
            if (existing == null || item.watchedAt > existing) {
                timestamps[key] = item.watchedAt
            }
        }
    }
    for (p in progressItems) {
        if (p.contentId in allIds && p.season != null && p.episode != null &&
            (p.isCompleted() || (p.progressPercent != null && p.progressPercent >= 80f))
        ) {
            val key = p.season to p.episode
            val existing = timestamps[key]
            if (existing == null || p.lastWatched > existing) {
                timestamps[key] = p.lastWatched
            }
        }
    }
    return timestamps
}

private fun computeWatchedEpisodeCount(
    contentId: String,
    seedProgress: WatchProgress?,
    watchedItems: List<com.nuvio.tv.domain.model.WatchedItem>,
    progressItems: List<WatchProgress>,
    siblingsMap: Map<String, Set<String>>
): Int {
    val watchedSet = computeWatchedEpisodeSet(contentId, watchedItems, progressItems, siblingsMap)
    if (watchedSet.isNotEmpty()) {
        return watchedSet.size
    }
    // If progress / watched item history was not loaded or is mocked in tests,
    // infer commitment from the seed coordinates if it is deep into the series.
    if (seedProgress != null && (seedProgress.season ?: 1) > 1) {
        return 2
    }
    return 1
}

private fun isSeriesInLibrary(
    contentId: String,
    libraryItemIds: Set<String>,
    siblingsMap: Map<String, Set<String>>
): Boolean {
    val allIds = (siblingsMap[contentId].orEmpty() + contentId)
    return allIds.any { it in libraryItemIds }
}

/**
 * Lightweight projection of [Meta] for CW pipeline caching.
 * Drops cast, crew, trailers, streams, release dates, and other heavy fields
 * that are never read by continue-watching or badge evaluation.
 */
internal data class CwMetaSummary(
    val id: String,
    val name: String,
    val poster: String?,
    val backdropUrl: String?,
    val logo: String?,
    val description: String?,
    val genres: List<String>,
    val releaseInfo: String?,
    val status: String? = null,
    val imdbRating: Float?,
    val language: String?,
    val country: String?,
    val videos: List<CwVideoSummary>
) {
    fun watchableEpisodes(): List<CwVideoSummary> {
        val candidates = videos.filter { it.season != null && it.episode != null && (it.season ?: 0) > 0 }
        fun isFutureRelease(raw: String?): Boolean =
            isEpisodeReleaseAired(raw, postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS) == false
        val unavailableSeasons = candidates.groupBy { it.season }
            .filter { (_, eps) ->
                val first = eps.minByOrNull { it.episode ?: Int.MAX_VALUE } ?: return@filter false
                if (first.available == false) return@filter true
                isFutureRelease(first.released)
            }.keys
        return candidates
            .filter { it.season !in unavailableSeasons }
            .filter { it.available != false && !isFutureRelease(it.released) }
    }

    /**
     * Returns the start-of-day (00:00 UTC) epochMs of the earliest upcoming season's
     * first episode release date minus 7 days, or null if no upcoming seasons are known.
     * Subtracts 7 days so revalidation triggers a week before the premiere,
     * allowing the countdown badge ("Airs in X days") to appear in CW.
     * Uses start-of-day so revalidation triggers right after midnight, not at
     * the exact broadcast time.
     */
    fun earliestUpcomingSeasonMs(): Long? {
        val today = java.time.LocalDate.now()
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000
        val candidates = videos.filter { (it.season ?: 0) > 0 }
        return candidates.groupBy { it.season }
            .mapNotNull { (_, eps) ->
                val first = eps.minByOrNull { it.episode ?: Int.MAX_VALUE } ?: return@mapNotNull null
                if (first.available == false) return@mapNotNull null
                val date = parseEpisodeReleaseDate(first.released)
                if (date == null) return@mapNotNull null
                if (date.isAfter(today)) {
                    val premiereMs = date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    // Trigger revalidation 7 days before premiere so countdown badge shows up
                    (premiereMs - sevenDaysMs).coerceAtLeast(System.currentTimeMillis())
                } else null
            }
            .minOrNull()
    }

    /**
     * Earliest not-yet-aired episode release instant (mid-season or new season).
     * Used as a revalidation deadline so currently-airing "caught up" series are
     * re-checked the day a new episode drops, instead of waiting the default 7-day TTL.
     */
    fun earliestUpcomingEpisodeMs(now: Instant = Instant.now()): Long? {
        return videos
            .asSequence()
            .filter { (it.season ?: 0) > 0 && it.available != false }
            .mapNotNull { video -> parseEpisodeReleaseInstant(video.released) }
            .filter { it.isAfter(now) }
            .minOrNull()
            ?.toEpochMilli()
    }

    /** Best revalidation deadline: next episode air time, else next-season window. */
    fun earliestRevalidationMs(now: Instant = Instant.now()): Long? =
        listOfNotNull(earliestUpcomingEpisodeMs(now), earliestUpcomingSeasonMs()).minOrNull()
}

internal data class CwVideoSummary(
    val id: String,
    val title: String?,
    val released: String?,
    val thumbnail: String?,
    val season: Int?,
    val episode: Int?,
    val overview: String?,
    val available: Boolean? = null
)

private fun com.nuvio.tv.data.local.CachedCwMetaEntry.toCwMetaSummary(): CwMetaSummary = CwMetaSummary(
    id = id,
    name = name,
    poster = poster,
    backdropUrl = backdropUrl,
    logo = logo,
    description = description,
    genres = genres,
    releaseInfo = releaseInfo,
    status = status,
    imdbRating = imdbRating,
    language = language,
    country = country,
    videos = videos.map { v ->
        CwVideoSummary(
            id = v.id,
            title = v.title,
            released = v.released,
            thumbnail = v.thumbnail,
            season = v.season,
            episode = v.episode,
            overview = v.overview,
            available = v.available
        )
    }
)

private fun CwMetaSummary.toCachedEntry(): com.nuvio.tv.data.local.CachedCwMetaEntry =
    com.nuvio.tv.data.local.CachedCwMetaEntry(
        id = id,
        name = name,
        poster = poster,
        backdropUrl = backdropUrl,
        logo = logo,
        description = description,
        genres = genres,
        releaseInfo = releaseInfo,
        status = status,
        imdbRating = imdbRating,
        language = language,
        country = country,
        videos = videos.map { v ->
            com.nuvio.tv.data.local.CachedCwVideoEntry(
                id = v.id,
                title = v.title,
                released = v.released,
                thumbnail = v.thumbnail,
                season = v.season,
                episode = v.episode,
                overview = v.overview,
                available = v.available
            )
        },
        savedAtMs = System.currentTimeMillis()
    )

private fun Meta.toCwSummary(): CwMetaSummary = CwMetaSummary(
    id = id,
    name = name,
    poster = poster,
    backdropUrl = backdropUrl,
    logo = logo,
    description = description,
    genres = genres,
    releaseInfo = releaseInfo,
    status = status,
    imdbRating = imdbRating,
    language = language,
    country = country,
    videos = videos.map { v ->
        CwVideoSummary(
            id = v.id,
            title = v.title,
            released = v.released,
            thumbnail = v.thumbnail,
            season = v.season,
            episode = v.episode,
            overview = v.overview,
            available = v.available
        )
    }
)

private data class NextUpTmdbData(
    val thumbnail: String?,
    val backdrop: String?,
    val poster: String?,
    val logo: String?,
    val name: String?,
    val episodeTitle: String?,
    val airDate: String?,
    val overview: String?,
    val showDescription: String?,
    val rating: Double?,
    val contentLanguage: String? = null
)

internal data class NextUpResolution(
    val season: Int,
    val episode: Int,
    val videoId: String,
    val episodeTitle: String?,
    val released: String?,
    val hasAired: Boolean,
    val airDateLabel: String?,
    val lastWatched: Long
)

private data class NextUpReleaseState(
    val sortTimestamp: Long,
    val releaseTimestamp: Long?,
    val isReleaseAlert: Boolean,
    val isNewSeasonRelease: Boolean
)

private class CwDebugSession {
    fun markPhase(value: String) = Unit
    fun logStart(
        snapshot: ContinueWatchingSettingsSnapshot,
        recentItemsCount: Int,
        recentSeedsCount: Int,
        cutoffMs: Long?
    ) = Unit
    fun recordInProgressCount(count: Int) = Unit
    fun recordNextUpBuildComplete(count: Int, elapsedMs: Long) = Unit
    fun recordLightweightRendered(count: Int, elapsedMs: Long) = Unit
    fun recordInitialRendered(count: Int, elapsedMs: Long) = Unit
    fun recordPartialRendered(count: Int, elapsedMs: Long) = Unit
    fun recordEnrichmentDelay(delayMs: Long) = Unit
    fun recordEnrichmentComplete(elapsedMs: Long, changed: Boolean) = Unit
    fun recordMetaCacheHit(progress: WatchProgress) = Unit
    fun recordMetaAttempt(
        progress: WatchProgress,
        type: String,
        candidateId: String,
        elapsedMs: Long,
        outcome: String
    ) = Unit
    fun recordMetaResolveFinished(
        progress: WatchProgress,
        elapsedMs: Long,
        success: Boolean,
        attempts: Int
    ) = Unit
    fun recordMetaTimeout() = Unit
    fun recordMetaError() = Unit
    fun recordTmdbIdLookup(progress: WatchProgress, candidateCount: Int, resolved: Boolean, elapsedMs: Long) = Unit
    fun recordTmdbIdCacheHit(progress: WatchProgress, resolved: Boolean) = Unit
    fun recordTmdbCall(kind: String, elapsedMs: Long, success: Boolean) = Unit
    fun recordNextUpAttempt(progress: WatchProgress) = Unit
    fun recordNextUpResult(progress: WatchProgress, reason: String, elapsedMs: Long, resolved: Boolean) = Unit
    fun recordNextUpCacheHit(progress: WatchProgress, resolved: Boolean, showUnairedNextUp: Boolean) = Unit
    fun logSummary(cancelled: Boolean = false) = Unit
}

@OptIn(kotlinx.coroutines.FlowPreview::class)
internal fun HomeViewModel.loadContinueWatchingPipeline() {
    val previousPipeline = cwPipelineJob
    previousPipeline?.cancel()
    cwPipelineJob = viewModelScope.launch(Dispatchers.IO) {
        previousPipeline?.join()
        combine(
            combine(
                watchProgressRepository.allProgress,
                watchProgressRepository.observeNextUpSeeds(),
                watchProgressRepository.observeRemoteProgressLoaded()
            ) { items, nextUpSeeds, hasLoaded ->
                ProgressSnapshot(items, nextUpSeeds, hasLoaded)
            },
            combine(
                traktSettingsDataStore.continueWatchingDaysCap,
                traktSettingsDataStore.dismissedNextUpKeys,
                layoutPreferenceDataStore.showUnairedNextUp,
                layoutPreferenceDataStore.nextUpFromFurthestEpisode,
                layoutPreferenceDataStore.continueWatchingSortMode,
                layoutPreferenceDataStore.separateNextUpRow,
                layoutPreferenceDataStore.nextUpRowPosition,
                layoutPreferenceDataStore.pornSafeMode
            ) { values ->
                values
            },
            watchProgressRepository.watchedItems,
            cwPipelineRefreshTrigger,
            com.nuvio.tv.core.recommendations.TvRecommendationManager.isPlaybackActive
        ) { progressSnapshot, settingsSnapshot, watchedItems, _, isPlaybackActive ->
            if (isPlaybackActive) {
                Log.d("ContinueWatching", "Playback is currently active; suppressing Continue Watching pipeline")
                return@combine null
            }
            val (items, nextUpSeeds, hasLoadedRemoteProgress) = progressSnapshot
            @Suppress("UNCHECKED_CAST")
            val daysCap = settingsSnapshot[0] as Int
            val dismissedNextUp = settingsSnapshot[1] as Set<String>
            val showUnairedNextUp = settingsSnapshot[2] as Boolean
            val nextUpFromFurthestEpisode = settingsSnapshot[3] as Boolean
            val continueWatchingSortMode = settingsSnapshot[4] as ContinueWatchingSortMode
            val separateNextUpRow = settingsSnapshot[5] as Boolean
            val nextUpRowPosition = settingsSnapshot[6] as NextUpRowPosition
            val pornSafeMode = settingsSnapshot[7] as Boolean
            ContinueWatchingSettingsSnapshot(
                items = items,
                nextUpSeeds = nextUpSeeds,
                daysCap = daysCap,
                dismissedNextUp = dismissedNextUp,
                showUnairedNextUp = showUnairedNextUp,
                nextUpFromFurthestEpisode = nextUpFromFurthestEpisode,
                continueWatchingSortMode = continueWatchingSortMode,
                separateNextUpRow = separateNextUpRow,
                nextUpRowPosition = nextUpRowPosition,
                watchedItemsVersion = watchedItems.size,
                hasLoadedRemoteProgress = hasLoadedRemoteProgress,
                watchedItems = watchedItems,
                libraryItemIds = emptySet(),
                pornSafeMode = pornSafeMode
            )
        }.let { flow ->
            var firstEmission = true
            flow.debounce { snapshot ->
                if (snapshot == null) {
                    0L
                } else if (firstEmission) {
                    firstEmission = false
                    0L
                } else {
                    CW_PROGRESS_DEBOUNCE_MS
                }
            }
        }.collectLatestCwSnapshot { snapshot ->
            if (snapshot == null) return@collectLatestCwSnapshot
            if (com.nuvio.tv.core.recommendations.TvRecommendationManager.isPlaybackActive.value) {
                Log.d("ContinueWatching", "Playback is currently active; aborting snapshot execution")
                return@collectLatestCwSnapshot
            }
            val debug = CwDebugSession()
            val effectiveSnapshot = snapshot.copy(libraryItemIds = cachedLibraryItemIds)
            val pipelineProfileId = profileManager.activeProfileId.value
            try {
                debug.markPhase("filter-snapshot")
                val cycleStartMs = SystemClock.elapsedRealtime()
                val useTrackingProvider = watchProgressRepository.hasActiveTrackingProgressProvider()
                val items = snapshot.items
                val nextUpSeeds = snapshot.nextUpSeeds
                invalidateDueContinueWatchingMetadata(nextUpSeeds.mapTo(mutableSetOf()) { it.contentId })
                val daysCap = snapshot.daysCap
                val dismissedNextUp = snapshot.dismissedNextUp
                val removedDismissals = cwLastDismissedNextUpKeys - dismissedNextUp
                cwLastDismissedNextUpKeys = dismissedNextUp
                if (removedDismissals.isNotEmpty()) {
                    val unblockedIds = removedDismissals.mapTo(mutableSetOf()) { key ->
                        when {
                            key.startsWith("episode|") -> key.removePrefix("episode|").substringBefore('|')
                            key.startsWith("deleted|") -> key.removePrefix("deleted|")
                            else -> key.substringBefore('|')
                        }
                    }
                    synchronized(cwNextUpResolutionCache) {
                        cwNextUpResolutionCache.keys.removeAll { cacheKey ->
                            val id = cacheKey.substringBefore('|')
                            id in unblockedIds || cwLastShowIdSiblings[id].orEmpty().any { it in unblockedIds }
                        }
                    }
                    cwNextUpNegativeCacheTimestamps.keys.removeAll { cacheKey ->
                        val id = cacheKey.substringBefore('|')
                        id in unblockedIds || cwLastShowIdSiblings[id].orEmpty().any { it in unblockedIds }
                    }
                }
                val activeProgressContentIds = items.mapTo(mutableSetOf()) { it.contentId }
                logNextUpDecision("dismissed-keys profile=$pipelineProfileId keys=${dismissedNextUp.joinToString()}")
                val showUnairedNextUp = snapshot.showUnairedNextUp
                val nextUpFromFurthestEpisode = snapshot.nextUpFromFurthestEpisode
                val continueWatchingSortMode = snapshot.continueWatchingSortMode
                val cutoffMs = watchProgressRepository.activeProviderContinueWatchingCutoffEpochMs(
                    daysCap = daysCap,
                    nowEpochMs = System.currentTimeMillis()
                )

                // Refresh show ID siblings early so seed grouping and metadata resolution have fresh mappings
                val initialSiblings = runCatching { watchProgressRepository.getShowIdSiblings() }.getOrDefault(emptyMap())
                val providerWatchedEpisodes = runCatching { watchProgressRepository.getWatchedShowEpisodes() }.getOrDefault(emptyMap())
                val allSeedRefs = (nextUpSeeds + items).map {
                    WatchProgressSeedRef(
                        contentId = it.contentId,
                        name = it.name,
                        videoId = it.videoId,
                        contentType = it.contentType
                    )
                }
                cwLastShowIdSiblings = buildShowIdSiblingsFromSeeds(allSeedRefs, initialSiblings)

                // Promote active rewatch seeds (e.g. rewatching S1E1 of an already fully-watched show)
                // BEFORE cutoff filtering and seed-advancement checks so they pass cutoffMs and sort to top.
                val currentFullyWatchedIds = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
                val effectiveNextUpSeeds = nextUpSeeds.map { seed ->
                    val seedSiblings = cwLastShowIdSiblings[seed.contentId]
                        ?.takeIf { "__ambiguous__" !in it }
                        .orEmpty() + seed.contentId
                    val isFullyWatched = seedSiblings.any { it in currentFullyWatchedIds }
                    resolveRewatchNextUpSeed(
                        currentSeed = seed,
                        watchedItems = snapshot.watchedItems,
                        progressItems = items,
                        siblingsMap = cwLastShowIdSiblings,
                        isFullyWatched = isFullyWatched,
                        nextUpFromFurthestEpisode = nextUpFromFurthestEpisode
                    ) ?: seed
                }

                // Load cached CW snapshots immediately from disk; warm Simkl episode air-time
                // index asynchronously in the background so cold HTTP never delays CW render.
                simklCalendarRepository?.let { repo ->
                    viewModelScope.launch(Dispatchers.IO) {
                        runCatching {
                            withTimeoutOrNull(3_000L) {
                                repo.ensureEpisodeAirTimesLoaded()
                            }
                        }
                    }
                }
                val (cachedNextUp, cachedInProgress) = coroutineScope {
                    val nextUpDeferred = async(Dispatchers.IO) {
                        runCatching { cwEnrichmentCache.getNextUpSnapshot() }.getOrDefault(emptyList())
                    }
                    val inProgressDeferred = async(Dispatchers.IO) {
                        runCatching { cwEnrichmentCache.getInProgressSnapshot() }.getOrDefault(emptyList())
                    }
                    nextUpDeferred.await() to inProgressDeferred.await()
                }

                val isPornSafe = snapshot.pornSafeMode
                val adultSourceIndex = if (isPornSafe) {
                    val addons = addonsCache.ifEmpty {
                        runCatching { addonRepository.getInstalledAddons().first() }.getOrDefault(emptyList())
                    }
                    com.nuvio.tv.core.util.PornSafeFilter.buildAdultSourceIndex(addons)
                } else {
                    com.nuvio.tv.core.util.PornSafeFilter.AdultSourceIndex.EMPTY
                }

                val recentItems = items
                    .asSequence()
                    .filter { progress -> cutoffMs == null || progress.lastWatched >= cutoffMs }
                    .filter { progress ->
                        !isPornSafe || !com.nuvio.tv.core.util.PornSafeFilter.isAdultWatchProgress(progress, adultSourceIndex)
                    }
                    .sortedByDescending { it.lastWatched }
                    .take(CW_MAX_RECENT_PROGRESS_ITEMS)
                    .toList()

                val recentNextUpSeeds = effectiveNextUpSeeds
                    .asSequence()
                    .filter { progress ->
                        !isPornSafe || !com.nuvio.tv.core.util.PornSafeFilter.isAdultWatchProgress(progress, adultSourceIndex)
                    }
                    .filter { progress ->
                        cutoffMs == null ||
                            progress.lastWatched >= cutoffMs ||
                            isKnownReleaseAlert(progress, cachedNextUp) ||
                            computePersistedNextAirBoost(
                                contentId = progress.contentId,
                                videoId = progress.videoId,
                                lastWatched = progress.lastWatched,
                                stateHolder = fullyWatchedSeriesIds,
                                siblings = cwLastShowIdSiblings[progress.contentId].orEmpty()
                            ) != null
                    }
                    .sortedByDescending { computeSeedEffectiveSortTimestamp(it, cachedNextUp) }
                    .take(CW_MAX_RECENT_PROGRESS_ITEMS)
                    .toList()
                // All series that still have at least one watched-episode seed.
                // Used to drop cached next-up items for series whose episodes
                // have been fully unmarked as watched.
                val activeSeedContentIds = effectiveNextUpSeeds
                    .mapTo(mutableSetOf()) { it.contentId }
                // Reset processed older seed IDs for this snapshot so cancelled runs don't permanently drop seeds
                cwProcessedOlderSeedContentIds.clear()
                // Evict in-memory next-up caches for series that lost all seeds
                // (e.g. user unmarked all episodes as watched).
                // Skip eviction when seeds haven't loaded yet to avoid wiping
                // valid cached items before Trakt responds.
                if (snapshot.hasLoadedRemoteProgress) {
                    synchronized(discoveredOlderNextUpItems) {
                        discoveredOlderNextUpItems.removeAll { it.info.contentId !in activeSeedContentIds }
                    }
                    synchronized(cwEnrichedNextUpOverlay) {
                        cwEnrichedNextUpOverlay.keys.removeAll { it !in activeSeedContentIds }
                    }
                }

                debug.logStart(
                    snapshot = snapshot,
                    recentItemsCount = recentItems.size,
                    recentSeedsCount = recentNextUpSeeds.size,
                    cutoffMs = cutoffMs
                )

                // Build enrichment lookup from cached snapshots (replaces old CwEnrichmentEntry)
                val cachedEnrichmentFromInProgress = cachedInProgress.associateBy { it.contentId }
                val cachedEnrichmentFromNextUp = cachedNextUp.associateBy { it.contentId }

                // Seed the in-memory enrichment overlay from disk cache on first cycle
                // so that fresh builds use enriched titles/thumbnails from the start.
                if (cwEnrichedNextUpOverlay.isEmpty() && cachedNextUp.isNotEmpty()) {
                    cachedNextUp.forEach { cached ->
                        cwEnrichedNextUpOverlay[cached.contentId] = NextUpInfo(
                            contentId = cached.contentId,
                            contentType = cached.contentType,
                            name = cached.name,
                            poster = cached.poster,
                            backdrop = cached.backdrop,
                            logo = cached.logo,
                            videoId = cached.videoId,
                            season = cached.season,
                            episode = cached.episode,
                            episodeTitle = cached.episodeTitle,
                            episodeDescription = cached.episodeDescription,
                            thumbnail = cached.thumbnail,
                            released = cached.released,
                            hasAired = cached.hasAired,
                            airDateLabel = cached.airDateLabel,
                            lastWatched = cached.lastWatched,
                            imdbRating = cached.imdbRating,
                            tmdbRating = cached.tmdbRating,
                            genres = cached.genres,
                            releaseInfo = cached.releaseInfo,
                            sortTimestamp = cached.sortTimestamp,
                            releaseTimestamp = cached.releaseTimestamp,
                            isReleaseAlert = cached.isReleaseAlert,
                            isNewSeasonRelease = cached.isNewSeasonRelease,
                            seedSeason = cached.seedSeason,
                            seedEpisode = cached.seedEpisode,
                            contentLanguage = cached.contentLanguage
                        )
                    }
                }
                val inProgressOnly = buildList {
                    val liveInProgress = deduplicateInProgress(
                        recentItems.filter { shouldTreatAsInProgressForContinueWatching(it) }
                    )
                    if (liveInProgress.isNotEmpty()) {
                        liveInProgress.forEach { progress ->
                            val cached = cachedEnrichmentFromInProgress[progress.contentId]
                            val displayProgress = if (cached != null && (cached.backdrop != null || cached.poster != null || cached.logo != null || cached.name.isNotBlank())) {
                                val sameEpisode = cached.season == progress.season && cached.episode == progress.episode
                                progress.copy(
                                    backdrop = cached.backdrop ?: progress.backdrop,
                                    poster = cached.poster ?: progress.poster,
                                    logo = cached.logo ?: progress.logo,
                                    name = cached.name.takeIf { it.isNotBlank() } ?: progress.name,
                                    episodeTitle = if (sameEpisode) (cached.episodeTitle ?: progress.episodeTitle) else progress.episodeTitle,
                                    videoId = if (sameEpisode) (cached.videoId.takeIf { it.isNotBlank() } ?: progress.videoId) else progress.videoId
                                )
                            } else {
                                progress
                            }
                            add(
                                ContinueWatchingItem.InProgress(
                                    progress = displayProgress,
                                    episodeThumbnail = cached?.episodeThumbnail,
                                    episodeDescription = cached?.episodeDescription,
                                    episodeImdbRating = cached?.episodeImdbRating,
                                    genres = cached?.genres ?: emptyList(),
                                    releaseInfo = cached?.releaseInfo,
                                    contentLanguage = cached?.contentLanguage
                                )
                            )
                        }
                    }
                    if (
                        shouldRestoreCachedInProgress(
                            hasLiveInProgress = liveInProgress.isNotEmpty(),
                            hasActiveTrackingProvider = useTrackingProvider,
                            hasCachedInProgress = cachedInProgress.isNotEmpty(),
                            hasProviderItems = items.isNotEmpty(),
                            hasLoadedRemoteProgress = snapshot.hasLoadedRemoteProgress
                        )
                    ) {
                        cachedInProgress.forEach { cached ->
                            add(
                                ContinueWatchingItem.InProgress(
                                    progress = WatchProgress(
                                        contentId = cached.contentId,
                                        contentType = cached.contentType,
                                        name = cached.name,
                                        poster = cached.poster,
                                        backdrop = cached.backdrop,
                                        logo = cached.logo,
                                        videoId = cached.videoId,
                                        season = cached.season,
                                        episode = cached.episode,
                                        episodeTitle = cached.episodeTitle,
                                        position = cached.position,
                                        duration = cached.duration,
                                        lastWatched = cached.lastWatched,
                                        progressPercent = cached.progressPercent
                                    ),
                                    episodeThumbnail = cached.episodeThumbnail,
                                    episodeDescription = cached.episodeDescription,
                                    episodeImdbRating = cached.episodeImdbRating,
                                    genres = cached.genres,
                                    releaseInfo = cached.releaseInfo
                                )
                            )
                        }
                    }
                }
                debug.recordInProgressCount(inProgressOnly.size)

                debug.markPhase("render-in-progress")
                // Render in-progress items + cached next-up immediately
                val currentSeedByContentId = effectiveNextUpSeeds
                    .filter { it.season != null && it.episode != null }
                    .associateBy({ it.contentId }, { (it.season!! to it.episode!!) })
                val advancedSeedContentIds = mutableSetOf<String>()
                val cachedNextUpItems = cachedNextUp.mapNotNull { cached ->
                    // Skip if this show is already in-progress (suppression)
                    if (inProgressOnly.any { it.progress.contentId == cached.contentId }) return@mapNotNull null
                    // Skip dismissed items
                    // Recalculate release alert flags from persisted timestamps (reconciled with
                    // authoritative Simkl air times when available) so badges appear accurately even
                    // when the cache held Cinemeta's synthetic T20:00:00Z placeholder or pre-air state.
                    val simklReleased = lookupSimklEpisodeRelease(cached.contentId, cached.season, cached.episode)
                    val effectiveReleased = reconcileEpisodeReleaseTimestamp(cached.released, simklReleased)
                    val effectiveReleaseTimestamp = if (effectiveReleased != cached.released && effectiveReleased != null) {
                        parseEpisodeReleaseInstant(effectiveReleased)?.toEpochMilli() ?: cached.releaseTimestamp
                    } else {
                        cached.releaseTimestamp
                    }
                    val (freshHasAired, freshIsReleaseAlert, freshIsNewSeasonRelease) = recalculateCachedReleaseBadge(
                        cached = cached,
                        simklReleased = simklReleased
                    )
                    val cachedHasActiveProgress = snapshot.items.any { areContentIdsSiblings(it.contentId, cached.contentId, cwLastShowIdSiblings) }
                    if (isContinueWatchingNextUpDismissed(cached.contentId, cached.season, cached.episode,
                            freshIsReleaseAlert, dismissedNextUp, cachedHasActiveProgress)) return@mapNotNull null
                    // Respect "show unaired" setting (use recalculated hasAired)
                    if (!freshHasAired && !showUnairedNextUp) return@mapNotNull null
                    // Drop if the series no longer has any watched-episode seeds
                    // (e.g. user unmarked all episodes as watched).
                    if (snapshot.hasLoadedRemoteProgress && cached.contentId !in activeSeedContentIds) return@mapNotNull null
                    // Skip fully-watched shows unless:
                    // - the cached item is an unaired upcoming episode (new season in 7-day window)
                    // - the series has an active seed (user is rewatching)
                    if (cached.contentId in fullyWatchedSeriesIds.fullyWatchedSeriesIds.value) {
                        if (freshHasAired && cached.contentId !in activeSeedContentIds) return@mapNotNull null
                    }
                    val currentSeed = currentSeedByContentId[cached.contentId]
                    if (currentSeed != null) {
                        val (curSeason, curEpisode) = currentSeed
                        val seedAdvanced = if (cached.seedSeason != null && cached.seedEpisode != null) {
                            curSeason > cached.seedSeason ||
                                (curSeason == cached.seedSeason && curEpisode > cached.seedEpisode)
                        } else {
                            curSeason > cached.season ||
                                (curSeason == cached.season && curEpisode >= cached.episode)
                        }
                        if (seedAdvanced) {
                            advancedSeedContentIds += cached.contentId
                            return@mapNotNull null
                        }
                    }
                    ContinueWatchingItem.NextUp(
                        info = NextUpInfo(
                            contentId = cached.contentId,
                            contentType = cached.contentType,
                            name = cached.name,
                            poster = cached.poster,
                            backdrop = cached.backdrop,
                            logo = cached.logo,
                            videoId = cached.videoId,
                            season = cached.season,
                            episode = cached.episode,
                            episodeTitle = cached.episodeTitle,
                            episodeDescription = cached.episodeDescription,
                            thumbnail = cached.thumbnail,
                            released = effectiveReleased,
                            hasAired = freshHasAired,
                            airDateLabel = if (freshHasAired) null else cached.airDateLabel,
                            lastWatched = cached.lastWatched,
                            imdbRating = cached.imdbRating,
                            tmdbRating = cached.tmdbRating,
                            genres = cached.genres,
                            releaseInfo = cached.releaseInfo,
                            sortTimestamp = if (freshIsReleaseAlert && effectiveReleaseTimestamp != null) effectiveReleaseTimestamp else cached.lastWatched,
                            releaseTimestamp = effectiveReleaseTimestamp,
                            isReleaseAlert = freshIsReleaseAlert,
                            isNewSeasonRelease = freshIsNewSeasonRelease,
                            seedSeason = cached.seedSeason,
                            seedEpisode = cached.seedEpisode,
                            contentLanguage = cached.contentLanguage
                        )
                    )
                }
                if (inProgressOnly.isNotEmpty() || cachedNextUpItems.isNotEmpty()) {
                    val rawInitialItems = applyContinueWatchingEnrichmentOverlay(
                        mergeContinueWatchingItems(
                            inProgressItems = inProgressOnly,
                            nextUpItems = cachedNextUpItems,
                            mode = continueWatchingSortMode,
                            siblingsMap = cwLastShowIdSiblings
                        )
                    )
                    val initialItems = if (isPornSafe) {
                        rawInitialItems.filterNot {
                            com.nuvio.tv.core.util.PornSafeFilter.isAdultContinueWatchingItem(it, adultSourceIndex)
                        }
                    } else {
                        rawInitialItems
                    }
                    val (mainItems, upcomingOnly) = splitUpcomingItems(initialItems, continueWatchingSortMode, snapshot.separateNextUpRow, cwLastShowIdSiblings)

                    _uiState.update { state ->
                        val currentTotal = state.continueWatchingItems.size + state.upcomingItems.size
                        val newTotal = mainItems.size + upcomingOnly.size
                        if (mainItems.isEmpty() && upcomingOnly.isEmpty() && currentTotal > 0) {
                            state
                        } else if (state.continueWatchingItems == mainItems && state.upcomingItems == upcomingOnly) {
                            state
                        } else if (!snapshot.hasLoadedRemoteProgress && currentTotal > 0 && newTotal < currentTotal) {
                            val newIds = (mainItems + upcomingOnly).map { it.contentId() }.toSet()
                            val missing = (state.continueWatchingItems + state.upcomingItems).filter { it.contentId() !in newIds }
                            val fullyWatched = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
                            val allMissingAreInvalid = missing.isNotEmpty() && missing.all {
                                it.contentId() in fullyWatched || watchProgressRepository.isDroppedShow(it.contentId())
                            }
                            if (allMissingAreInvalid) {
                                state.copy(continueWatchingItems = mainItems, upcomingItems = upcomingOnly)
                            } else {
                                state
                            }
                        } else {
                            state.copy(continueWatchingItems = mainItems, upcomingItems = upcomingOnly)
                        }
                    }
                    _initialCwResolved.value = true
                    debug.recordInitialRendered(
                        count = initialItems.size,
                        elapsedMs = SystemClock.elapsedRealtime() - cycleStartMs
                    )
                    // Persist in-progress snapshot early so force-close doesn't lose items.
                    if (inProgressOnly.isNotEmpty() && snapshot.hasLoadedRemoteProgress) {
                        launch(Dispatchers.IO) {
                            val brokenUrls = com.nuvio.tv.ui.components.brokenImageUrls
                            val ipSnap = inProgressOnly.map { item ->
                                com.nuvio.tv.data.local.CachedInProgressItem(
                                    contentId = item.progress.contentId, contentType = item.progress.contentType,
                                    name = item.progress.name, poster = item.progress.poster,
                                    backdrop = item.progress.backdrop, logo = item.progress.logo,
                                    videoId = item.progress.videoId, season = item.progress.season,
                                    episode = item.progress.episode, episodeTitle = item.progress.episodeTitle,
                                    position = item.progress.position, duration = item.progress.duration,
                                    lastWatched = item.progress.lastWatched, progressPercent = item.progress.progressPercent,
                                    episodeThumbnail = item.episodeThumbnail?.takeIf { it !in brokenUrls },
                                    episodeDescription = item.episodeDescription,
                                    episodeImdbRating = item.episodeImdbRating,
                                    genres = item.genres, releaseInfo = item.releaseInfo,
                                    contentLanguage = item.contentLanguage
                                )
                            }
                            runCatching {
                                if (profileManager.activeProfileId.value == pipelineProfileId) {
                                    cwEnrichmentCache.saveInProgressSnapshot(ipSnap)
                                }
                            }
                        }
                    }
                }

                debug.markPhase("build-next-up")
                val nextUpStartMs = SystemClock.elapsedRealtime()
                val publishedPartialNextUpCount = AtomicInteger(0)
                val lastPartialPublishElapsedMs = java.util.concurrent.atomic.AtomicLong(0L)
                val immediatePublishBudget = maxOf(4, advancedSeedContentIds.size)
                val partialPublishMutex = Mutex()
                val nextUpItems = buildLightweightNextUpItems(
                    allProgress = recentItems,
                    nextUpSeeds = recentNextUpSeeds,
                    inProgressItems = inProgressOnly,
                    dismissedNextUp = dismissedNextUp,
                    showUnairedNextUp = showUnairedNextUp,
                    nextUpFromFurthestEpisode = nextUpFromFurthestEpisode,
                    cachedNextUp = cachedNextUp,
                    watchedItems = snapshot.watchedItems,
                    providerWatchedEpisodes = providerWatchedEpisodes,
                    libraryItemIds = effectiveSnapshot.libraryItemIds,
                    activeProgressContentIds = activeProgressContentIds,
                    advancedSeedContentIds = advancedSeedContentIds,
                    debug = debug,
                    onPartialUpdate = { partialNextUpItems ->
                        partialPublishMutex.withLock {
                            val partialCount = partialNextUpItems.size
                            val nowElapsed = SystemClock.elapsedRealtime()
                            val hasVisibleCw = _uiState.value.continueWatchingItems.isNotEmpty() ||
                                _uiState.value.upcomingItems.isNotEmpty()
                            val isImmediateWindow = !hasVisibleCw || partialCount <= immediatePublishBudget
                            val throttleElapsed = (nowElapsed - lastPartialPublishElapsedMs.get()) >= 650L
                            if (partialCount > publishedPartialNextUpCount.get() && (isImmediateWindow || throttleElapsed)) {
                                publishedPartialNextUpCount.set(partialCount)
                                lastPartialPublishElapsedMs.set(nowElapsed)
                                val freshIds = partialNextUpItems.map { it.info.contentId }.toSet()
                                val cachedPartialNextUp = partialNextUpItems.map { nextUp ->
                                    val cached = cachedEnrichmentFromNextUp[nextUp.info.contentId]
                                    if (cached != null && cached.season == nextUp.info.season && cached.episode == nextUp.info.episode) {
                                        nextUp.copy(info = nextUp.info.copy(
                                            thumbnail = cached.thumbnail ?: nextUp.info.thumbnail,
                                            backdrop = cached.backdrop ?: nextUp.info.backdrop,
                                            poster = cached.poster ?: nextUp.info.poster,
                                            logo = cached.logo ?: nextUp.info.logo,
                                            name = cached.name.takeIf { it.isNotBlank() } ?: nextUp.info.name,
                                            contentLanguage = cached.contentLanguage ?: nextUp.info.contentLanguage
                                        ))
                                    } else nextUp
                                }
                                // Keep cached next-up items for series not yet processed
                                // by the fresh pipeline so they don't disappear mid-build.
                                val retainedCached = cachedNextUpItems.filter { cached ->
                                    cached.info.contentId !in freshIds &&
                                    freshIds.none { freshId -> areContentIdsSiblings(cached.info.contentId, freshId, cwLastShowIdSiblings) } &&
                                    cachedPartialNextUp.none { fresh -> areContinueWatchingDuplicates(cached, fresh, cwLastShowIdSiblings) }
                                }
                                val partialItems = applyContinueWatchingEnrichmentOverlay(
                                    mergeContinueWatchingItems(
                                        inProgressItems = inProgressOnly,
                                        nextUpItems = cachedPartialNextUp + retainedCached,
                                        mode = continueWatchingSortMode,
                                        siblingsMap = cwLastShowIdSiblings
                                    )
                                )
                                val (partialMain, partialUpcoming) = splitUpcomingItems(partialItems, continueWatchingSortMode, snapshot.separateNextUpRow, cwLastShowIdSiblings)
                                _uiState.update { state ->
                                    val currentTotal = state.continueWatchingItems.size + state.upcomingItems.size
                                    val newTotal = partialMain.size + partialUpcoming.size
                                    if (state.continueWatchingItems == partialMain && state.upcomingItems == partialUpcoming) {
                                        state
                                    } else if (!snapshot.hasLoadedRemoteProgress && currentTotal > 0 && newTotal < currentTotal) {
                                        val partialIds = (partialMain + partialUpcoming).map { it.contentId() }.toSet()
                                        val missing = (state.continueWatchingItems + state.upcomingItems).filter { it.contentId() !in partialIds }
                                        val fullyWatched = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
                                        val anyMissingInvalid = missing.isNotEmpty() && missing.any {
                                            it.contentId() in fullyWatched || watchProgressRepository.isDroppedShow(it.contentId())
                                        }
                                        if (anyMissingInvalid) {
                                            val validMissing = missing.filter { it.contentId() !in fullyWatched && !watchProgressRepository.isDroppedShow(it.contentId()) }
                                            val merged = deduplicateContinueWatchingItems(partialMain + partialUpcoming + validMissing, cwLastShowIdSiblings)
                                            val (finalMain, finalUpcoming) = splitUpcomingItems(merged, continueWatchingSortMode, snapshot.separateNextUpRow, cwLastShowIdSiblings)
                                            state.copy(continueWatchingItems = finalMain, upcomingItems = finalUpcoming)
                                        } else {
                                            state
                                        }
                                    } else {
                                        state.copy(continueWatchingItems = partialMain, upcomingItems = partialUpcoming)
                                    }
                                }
                                debug.recordPartialRendered(
                                    count = partialItems.size,
                                    elapsedMs = SystemClock.elapsedRealtime() - cycleStartMs
                                )
                            }
                        }
                    }
                )
                debug.recordNextUpBuildComplete(
                    count = nextUpItems.size,
                    elapsedMs = SystemClock.elapsedRealtime() - nextUpStartMs
                )

                // Badge evaluation is handled exclusively by publishBadgeUpdate below,
                // which uses getWatchedShowEpisodes() as the single source of truth.
                // No seed-based heuristics here.
                val allWatchedItems = watchProgressRepository.watchedItems.first()
                // --- Async badge evaluation ---
                // Resolve meta for all series with watched episodes and evaluate badges.
                // Uses getWatchedShowEpisodes() as the single source of truth.
                launch(Dispatchers.IO) {
                    val allWatchedEpisodes = watchProgressRepository.getWatchedShowEpisodes()

                    // Skip badge evaluation if watched episodes haven't changed since
                    // last cycle (e.g. position save triggered pipeline restart).
                    val currentKeys = allWatchedEpisodes.keys
                    if (currentKeys == cwLastBadgeEpisodeKeys) {
                        // Keys unchanged — just re-run publishBadgeUpdate with cached data
                        // in case in-memory badge episode cache was populated by a prior cycle.
                        publishBadgeUpdate(allWatchedEpisodes)
                        return@launch
                    }
                    cwLastBadgeEpisodeKeys = currentKeys.toSet()

                    val showIdSiblings = watchProgressRepository.getShowIdSiblings()
                    val allSeedRefs = (nextUpSeeds + items).map {
                        WatchProgressSeedRef(
                            contentId = it.contentId,
                            name = it.name,
                            videoId = it.videoId,
                            contentType = it.contentType
                        )
                    }
                    cwLastShowIdSiblings = buildShowIdSiblingsFromSeeds(allSeedRefs, showIdSiblings)

                    // Deduplicate IDs using Trakt's sibling mapping (IMDB ↔ TMDB from
                    // the same show). Resolve meta once per show, then cross-cache the
                    // result under all sibling IDs. When multiple TMDB shows share the
                    // same IMDB (e.g. Trakt season splits), they have separate Trakt
                    // entries with distinct sibling sets, so they won't collide.
                    val resolvableIds = allWatchedEpisodes.keys.filter { contentId ->
                        if (contentId.startsWith("trakt:")) return@filter false
                        val cacheKey = "series:$contentId"
                        synchronized(cwBadgeEpisodeCache) {
                            !cwBadgeEpisodeCache.containsKey(cacheKey) &&
                                !cwBadgeEpisodeCache.containsKey("tv:$contentId")
                        }
                    }
                    // Build groups from sibling map: cluster IDs that belong to the same show.
                    val visited = mutableSetOf<String>()
                    // IDs with ambiguous siblings (shared IMDB across multiple shows)
                    // must not be pulled into other groups via cross-caching.
                    val ambiguousIds = showIdSiblings.entries
                        .filter { "__ambiguous__" in it.value }
                        .map { it.key }
                        .toSet()
                    val idGroups = mutableListOf<List<String>>()
                    for (id in resolvableIds) {
                        if (id in visited) continue
                        val siblings = showIdSiblings[id]
                        val group = if (siblings != null && "__ambiguous__" !in siblings) {
                            val cluster = (siblings + id)
                                .filter { it in resolvableIds && !it.startsWith("trakt:") && it !in ambiguousIds }
                            if (cluster.isEmpty()) listOf(id)
                            else cluster.sortedBy { if (it.startsWith("tt")) 0 else 1 }
                        } else {
                            listOf(id)
                        }
                        visited.addAll(group)
                        idGroups.add(group)
                    }
                    val staleGroups = idGroups.filter { group ->
                        fullyWatchedSeriesIds.filterStaleIds(setOf(group.first())).isNotEmpty()
                    }
                    // Split into first-time (never validated) vs revalidation (expired deadline).
                    val freshlyEvaluatedBadgeIds = Collections.synchronizedSet(mutableSetOf<String>())
                    val (firstTimeGroups, revalidationGroups) = staleGroups.partition { group ->
                        !fullyWatchedSeriesIds.hasBeenValidated(group.first())
                    }

                    // First-time: resolve as fast as possible so badges appear quickly.
                    if (firstTimeGroups.isNotEmpty()) {
                        val metaSemaphore = Semaphore(2)
                        firstTimeGroups.map { group ->
                            async {
                                metaSemaphore.withPermit {
                                    resolveBadgeGroup(group)
                                    freshlyEvaluatedBadgeIds.addAll(group)
                                }
                            }
                        }.awaitAll()
                    }

                    // Revalidation: process gently to avoid CPU/memory spikes.
                    if (revalidationGroups.isNotEmpty()) {
                        for (group in revalidationGroups) {
                            resolveBadgeGroup(group)
                            freshlyEvaluatedBadgeIds.addAll(group)
                            kotlinx.coroutines.yield()
                        }
                    }

                    // Single badge evaluation after all meta is resolved.
                    publishBadgeUpdate(allWatchedEpisodes, freshlyEvaluatedBadgeIds)
                }

                // --- CW next-up injection ---
                // Discover next-up items for older seeds and inject release alerts into CW.
                // Hidden (dropped) shows are already filtered out by observeWatchedShowSeeds().
                val conclusivelyProcessedOlderContentIds = ConcurrentHashMap.newKeySet<String>()
                val resolvedOlderNextUpContentIds = ConcurrentHashMap.newKeySet<String>()
                if (true) {
                    val recentSeedContentIds = recentNextUpSeeds
                        .filter { isSeriesTypeCW(it.contentType) && it.season != null && it.episode != null }
                        .map { it.contentId }
                        .toSet()
                    val allSeedContentIds = effectiveNextUpSeeds
                        .filter { isSeriesTypeCW(it.contentType) && it.season != null && it.episode != null }
                        .map { it.contentId }
                        .toSet()
                    // Include seeds that were in the recent window but didn't fit
                    // into CW_MAX_NEXT_UP_LOOKUPS — they were never processed by
                    // buildLightweightNextUpItems and need async resolution.
                    val processedContentIds = synchronized(cwLastProcessedNextUpContentIds) {
                        cwLastProcessedNextUpContentIds.toSet()
                    }
                    val allProcessedClusterKeys = processedContentIds.flatMapTo(mutableSetOf()) { id ->
                        (cwLastShowIdSiblings[id].orEmpty() + id + resolveCanonicalClusterKey(id, cwLastShowIdSiblings))
                    }
                    val olderSeedContentIds = allSeedContentIds.filterNot { id ->
                        id in allProcessedClusterKeys || resolveCanonicalClusterKey(id, cwLastShowIdSiblings) in allProcessedClusterKeys
                    }
                    val candidateOlderSeedsFromNextUp = effectiveNextUpSeeds
                        .filter { it.contentId in olderSeedContentIds }
                        .filter { isSeriesTypeCW(it.contentType) && it.season != null && it.episode != null && it.season != 0 }
                        .filter { shouldUseAsCompletedSeed(it) }
                    val candidateOlderSeedsFromWatched = olderSeedContentIds
                        .filter { contentId -> candidateOlderSeedsFromNextUp.none { it.contentId == contentId } }
                        .mapNotNull { contentId ->
                            val latestEpisode = allWatchedItems
                                .filter { it.contentId == contentId && it.season != null && it.episode != null }
                                .maxWithOrNull(compareBy({ it.season }, { it.episode }))
                                ?: return@mapNotNull null
                            WatchProgress(
                                contentId = contentId,
                                contentType = "series",
                                name = latestEpisode.title,
                                poster = null, backdrop = null, logo = null,
                                videoId = contentId,
                                season = latestEpisode.season,
                                episode = latestEpisode.episode,
                                episodeTitle = null,
                                position = 1L, duration = 1L,
                                lastWatched = latestEpisode.watchedAt,
                                progressPercent = 100f
                            )
                        }
                    val allOlderCandidateSeeds = (candidateOlderSeedsFromNextUp + candidateOlderSeedsFromWatched)
                        .filterNot { seed ->
                            seed.contentId in allProcessedClusterKeys ||
                                resolveCanonicalClusterKey(seed.contentId, cwLastShowIdSiblings) in allProcessedClusterKeys
                        }
                        .groupBy { resolveCanonicalClusterKey(it.contentId, cwLastShowIdSiblings) }
                        .mapNotNull { (_, items) -> choosePreferredNextUpSeed(items, nextUpFromFurthestEpisode) }
                        .sortedByDescending { computeSeedEffectiveSortTimestamp(it, cachedNextUp) }

                    // Partition into:
                    // 1) seeds already having a positive in-memory next-up resolution (0 network calls)
                    // 2) seeds needing async network resolution
                    val (cachedPositiveOlderSeeds, remainingOlderSeeds) = allOlderCandidateSeeds.partition { seed ->
                        val canonical = resolveCanonicalClusterKey(seed.contentId, cwLastShowIdSiblings)
                        synchronized(cwNextUpResolutionCache) {
                            cwNextUpResolutionCache.entries.any { (k, v) ->
                                (k.startsWith("${seed.contentId}|") || k.startsWith("$canonical|")) && v != null
                            }
                        }
                    }

                    // Immediately materialize cached older next-up items so they are NEVER black-holed
                    for (seed in cachedPositiveOlderSeeds) {
                        val remappedSeed = watchProgressRepository.prepareNextUpSeed(seed)
                        val watchedEpisodes = computeWatchedEpisodeSet(seed.contentId, snapshot.watchedItems, snapshot.items, cwLastShowIdSiblings, providerWatchedEpisodes)
                        val watchedEpisodeTimestamps = computeWatchedEpisodeTimestamps(seed.contentId, snapshot.watchedItems, snapshot.items, cwLastShowIdSiblings)
                        val watchedCount = computeWatchedEpisodeCount(seed.contentId, seed, snapshot.watchedItems, snapshot.items, cwLastShowIdSiblings)
                        val inLibrary = isSeriesInLibrary(seed.contentId, effectiveSnapshot.libraryItemIds, cwLastShowIdSiblings)
                        val seedSiblingIds = (cwLastShowIdSiblings[seed.contentId].orEmpty() + seed.contentId)
                        val hasProgress = snapshot.items.any { it.contentId in seedSiblingIds }
                        val isFullyWatched = seedSiblingIds.any { it in fullyWatchedSeriesIds.fullyWatchedSeriesIds.value }
                        val isRewatch = isRewatchCandidateEpisode(
                            seedSeason = remappedSeed.season ?: -1,
                            seedEpisode = remappedSeed.episode ?: -1,
                            seedLastWatched = remappedSeed.lastWatched,
                            watchedEpisodes = watchedEpisodes,
                            watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                            isFullyWatched = isFullyWatched,
                            nextUpFromFurthestEpisode = nextUpFromFurthestEpisode
                        )
                        val item = buildNextUpItem(
                            progress = remappedSeed,
                            showUnairedNextUp = showUnairedNextUp,
                            watchedEpisodeCount = watchedCount,
                            isInLibraryOrWatchlist = inLibrary,
                            watchedEpisodes = watchedEpisodes,
                            watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                            allowRewatch = isRewatch,
                            watchedItems = snapshot.watchedItems,
                            allProgressItems = snapshot.items,
                            nextUpFromFurthestEpisode = nextUpFromFurthestEpisode,
                            hasActiveProgress = hasProgress
                        )
                        if (item != null) {
                            val resolvedIsRewatch = isRewatch || (
                                item.info.seedSeason != null && item.info.seedEpisode != null &&
                                    watchedEpisodes.any { (s, e) ->
                                        s > item.info.seedSeason || (s == item.info.seedSeason && e > item.info.seedEpisode)
                                    }
                                )
                            if (seed.contentId in fullyWatchedSeriesIds.fullyWatchedSeriesIds.value) {
                                val action = fullyWatchedNextUpAction(item.info.hasAired, item.info.isReleaseAlert, isRewatch = resolvedIsRewatch)
                                if (action == FullyWatchedNextUpAction.DROP) {
                                    conclusivelyProcessedOlderContentIds += seed.contentId
                                    continue
                                }
                                if (action == FullyWatchedNextUpAction.KEEP_AND_CLEAR_BADGE) {
                                    clearStaleFullyWatchedForAiredNextUp(
                                        contentId = seed.contentId,
                                        nextSeason = item.info.season,
                                        nextEpisode = item.info.episode
                                    )
                                }
                            }
                            conclusivelyProcessedOlderContentIds += seed.contentId
                            if (shouldRetainBeyondCutoff(item, cutoffMs, fullyWatchedSeriesIds)) {
                                resolvedOlderNextUpContentIds += seed.contentId
                            }
                            synchronized(discoveredOlderNextUpItems) {
                                discoveredOlderNextUpItems.removeAll { it.info.contentId == seed.contentId }
                                discoveredOlderNextUpItems.add(item)
                            }
                        }
                    }

                    // Immediately inject cached positive older items into UI state
                    val cachedOlderToInject = synchronized(discoveredOlderNextUpItems) {
                        discoveredOlderNextUpItems.filter { item ->
                            shouldRetainBeyondCutoff(item, cutoffMs, fullyWatchedSeriesIds)
                        }
                    }
                    if (cachedOlderToInject.isNotEmpty()) {
                        applyConclusiveOlderNextUpResults(
                            resolvedItems = cachedOlderToInject,
                            conclusivelyProcessedContentIds = conclusivelyProcessedOlderContentIds.toSet() +
                                cachedOlderToInject.map { it.info.contentId },
                            dismissedNextUpKeys = dismissedNextUp,
                            sortMode = continueWatchingSortMode,
                            pipelineProfileId = pipelineProfileId,
                            persistSnapshot = false,
                            activeProgressContentIds = activeProgressContentIds
                        )
                    }

                    val nowMs = System.currentTimeMillis()
                    val eligibleOlderSeeds = remainingOlderSeeds.filter { seed ->
                        (!fullyWatchedSeriesIds.isSeriesValidationFresh(seed.contentId) ||
                            seed.contentId in cwForcedNextUpRefreshIds) &&
                            seed.contentId !in cwProcessedOlderSeedContentIds
                    }
                    val uncachedSeeds = prioritizeCwDiscoverySeeds(
                        eligibleOlderSeeds, cwOlderSeedAttemptedAt.toMap()
                    ) { seed ->
                        computePersistedNextAirBoost(
                            contentId = seed.contentId, videoId = seed.videoId,
                            lastWatched = seed.lastWatched, stateHolder = fullyWatchedSeriesIds,
                            siblings = cwLastShowIdSiblings[seed.contentId].orEmpty(), nowMs = nowMs
                        )
                    }
                    if (uncachedSeeds.isNotEmpty()) {
                        launch(Dispatchers.IO) {
                            delay(250L) // Brief yield for initial UI rendering to settle before background scan
                            // Seed discoveredNextUpItems from discoveredOlderNextUpItems so cached older
                            // items are never dropped when applyConclusiveOlderNextUpResults reconciles!
                            val discoveredNextUpItems = synchronized(discoveredOlderNextUpItems) {
                                discoveredOlderNextUpItems.toMutableList()
                            }
                            val olderSemaphore = Semaphore(CW_MAX_OLDER_SEED_CONCURRENCY)
                            val olderMutationLock = Any()
                            val discoveriesSincePublish = AtomicInteger(0)
                            val lastOlderPublishElapsedMs = java.util.concurrent.atomic.AtomicLong(0L)
                            coroutineScope {
                                uncachedSeeds.map { seed ->
                                    async {
                                        olderSemaphore.withPermit {
                                            cwProcessedOlderSeedContentIds += seed.contentId
                                            // Re-check freshness — badge pipeline may have validated
                                            // this series while we were processing earlier seeds.
                                            if (fullyWatchedSeriesIds.isSeriesValidationFresh(seed.contentId) &&
                                                seed.contentId !in cwForcedNextUpRefreshIds) {
                                                return@withPermit
                                            }
                                            cwOlderSeedAttemptedAt[seed.contentId] = System.currentTimeMillis()
                                            val remappedSeed = watchProgressRepository.prepareNextUpSeed(seed)
                                            val watchedEpisodes = computeWatchedEpisodeSet(seed.contentId, snapshot.watchedItems, snapshot.items, cwLastShowIdSiblings, providerWatchedEpisodes)
                                            val watchedEpisodeTimestamps = computeWatchedEpisodeTimestamps(seed.contentId, snapshot.watchedItems, snapshot.items, cwLastShowIdSiblings)
                                            val watchedCount = computeWatchedEpisodeCount(seed.contentId, seed, snapshot.watchedItems, snapshot.items, cwLastShowIdSiblings)
                                            val inLibrary = isSeriesInLibrary(seed.contentId, effectiveSnapshot.libraryItemIds, cwLastShowIdSiblings)
                                            val seedSiblingIds = (cwLastShowIdSiblings[seed.contentId].orEmpty() + seed.contentId)
                                            val hasProgress = snapshot.items.any { it.contentId in seedSiblingIds }
                                            val isFullyWatched = seedSiblingIds.any { it in fullyWatchedSeriesIds.fullyWatchedSeriesIds.value }
                                            val isRewatch = isRewatchCandidateEpisode(
                                                seedSeason = remappedSeed.season ?: -1,
                                                seedEpisode = remappedSeed.episode ?: -1,
                                                seedLastWatched = remappedSeed.lastWatched,
                                                watchedEpisodes = watchedEpisodes,
                                                watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                                                isFullyWatched = isFullyWatched,
                                                nextUpFromFurthestEpisode = nextUpFromFurthestEpisode
                                            )
                                            val item = buildNextUpItem(
                                                progress = remappedSeed,
                                                showUnairedNextUp = showUnairedNextUp,
                                                watchedEpisodeCount = watchedCount,
                                                isInLibraryOrWatchlist = inLibrary,
                                                watchedEpisodes = watchedEpisodes,
                                                watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                                                allowRewatch = isRewatch,
                                                watchedItems = snapshot.watchedItems,
                                                allProgressItems = snapshot.items,
                                                nextUpFromFurthestEpisode = nextUpFromFurthestEpisode,
                                                hasActiveProgress = hasProgress
                                            ).also { resolved ->
                                                logSimklAsyncNextUpResolution(
                                                    seed = remappedSeed,
                                                    resolved = resolved,
                                                    watchedItems = allWatchedItems
                                                )
                                            }
                                            if (item != null) {
                                                val resolvedIsRewatch = isRewatch || (
                                                    item.info.seedSeason != null && item.info.seedEpisode != null &&
                                                        watchedEpisodes.any { (s, e) ->
                                                            s > item.info.seedSeason || (s == item.info.seedSeason && e > item.info.seedEpisode)
                                                        }
                                                    )
                                                if (seed.contentId in fullyWatchedSeriesIds.fullyWatchedSeriesIds.value) {
                                                    val action = fullyWatchedNextUpAction(item.info.hasAired, item.info.isReleaseAlert, isRewatch = resolvedIsRewatch)
                                                    if (action == FullyWatchedNextUpAction.DROP) {
                                                        cwForcedNextUpRefreshIds.remove(seed.contentId)
                                                        conclusivelyProcessedOlderContentIds += seed.contentId
                                                        return@withPermit
                                                    }
                                                    if (action == FullyWatchedNextUpAction.KEEP_AND_CLEAR_BADGE) {
                                                        clearStaleFullyWatchedForAiredNextUp(
                                                            contentId = seed.contentId,
                                                            nextSeason = item.info.season,
                                                            nextEpisode = item.info.episode
                                                        )
                                                    }
                                                }
                                                cwForcedNextUpRefreshIds.remove(seed.contentId)
                                                conclusivelyProcessedOlderContentIds += seed.contentId
                                                if (shouldRetainBeyondCutoff(item, cutoffMs, fullyWatchedSeriesIds)) {
                                                    resolvedOlderNextUpContentIds += seed.contentId
                                                }
                                                synchronized(discoveredOlderNextUpItems) {
                                                    discoveredOlderNextUpItems.removeAll { it.info.contentId == item.info.contentId }
                                                    discoveredOlderNextUpItems.add(item)
                                                }
                                                val partialToInject = synchronized(olderMutationLock) {
                                                    discoveredNextUpItems.removeAll { it.info.contentId == item.info.contentId }
                                                    discoveredNextUpItems.add(item)
                                                    discoveredNextUpItems.filter { resolvedItem ->
                                                        shouldRetainBeyondCutoff(resolvedItem, cutoffMs, fullyWatchedSeriesIds)
                                                    }
                                                }
                                                if (partialToInject.isNotEmpty()) {
                                                    val countSince = discoveriesSincePublish.incrementAndGet()
                                                    val nowElapsed = SystemClock.elapsedRealtime()
                                                    val shouldPublishNow = countSince >= 4 ||
                                                        (nowElapsed - lastOlderPublishElapsedMs.get()) >= 800L
                                                    if (shouldPublishNow) {
                                                        discoveriesSincePublish.set(0)
                                                        lastOlderPublishElapsedMs.set(nowElapsed)
                                                        applyConclusiveOlderNextUpResults(
                                                            resolvedItems = partialToInject,
                                                            conclusivelyProcessedContentIds =
                                                                conclusivelyProcessedOlderContentIds.toSet(),
                                                            dismissedNextUpKeys = dismissedNextUp,
                                                            sortMode = continueWatchingSortMode,
                                                            pipelineProfileId = pipelineProfileId,
                                                            persistSnapshot = false,
                                                            activeProgressContentIds = activeProgressContentIds
                                                        )
                                                    }
                                                }
                                            } else {
                                                val seedKey = buildNextUpSeedCacheKey(seed, showUnairedNextUp)
                                                synchronized(cwNextUpResolutionCache) {
                                                    cwNextUpResolutionCache[seedKey] = null
                                                    cwNextUpNegativeCacheTimestamps[seedKey] = SystemClock.elapsedRealtime()
                                                }
                                                val metaWasResolved = synchronized(cwMetaCache) {
                                                    cwMetaCache["${seed.contentType}:${seed.contentId}"]
                                                        ?: cwMetaCache["series:${seed.contentId}"]
                                                        ?: cwMetaCache["tv:${seed.contentId}"]
                                                } != null
                                                if (metaWasResolved) {
                                                    cwForcedNextUpRefreshIds.remove(seed.contentId)
                                                    conclusivelyProcessedOlderContentIds += seed.contentId
                                                    val hadDiscovered = synchronized(discoveredOlderNextUpItems) {
                                                        discoveredOlderNextUpItems.removeAll { it.info.contentId == seed.contentId }
                                                    }
                                                    val resolvedItemsToRetain = synchronized(olderMutationLock) {
                                                        discoveredNextUpItems.removeAll { it.info.contentId == seed.contentId }
                                                        if (hadDiscovered) {
                                                            discoveredNextUpItems.filter { resolvedItem ->
                                                                shouldRetainBeyondCutoff(resolvedItem, cutoffMs, fullyWatchedSeriesIds)
                                                            }
                                                        } else null
                                                    }
                                                    if (hadDiscovered && resolvedItemsToRetain != null) {
                                                        applyConclusiveOlderNextUpResults(
                                                            resolvedItems = resolvedItemsToRetain,
                                                            conclusivelyProcessedContentIds =
                                                                conclusivelyProcessedOlderContentIds.toSet(),
                                                            dismissedNextUpKeys = dismissedNextUp,
                                                            sortMode = continueWatchingSortMode,
                                                            pipelineProfileId = pipelineProfileId,
                                                            persistSnapshot = false,
                                                            activeProgressContentIds = activeProgressContentIds
                                                        )
                                                    }
                                                    val metaForSeed = synchronized(cwMetaCache) {
                                                        cwMetaCache["${seed.contentType}:${seed.contentId}"]
                                                            ?: cwMetaCache["series:${seed.contentId}"]
                                                            ?: cwMetaCache["tv:${seed.contentId}"]
                                                    }
                                                    val airStatus = resolveSeriesAirStatus(metaForSeed?.releaseInfo, metaForSeed?.status)
                                                    val nextAirMs = metaForSeed?.let { resolveNextAirTimestamp(it, seed) } ?: cwBadgeNextSeasonMs[seed.contentId]
                                                    fullyWatchedSeriesIds.updateWithValidation(
                                                        ids = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value,
                                                        validatedIds = setOf(seed.contentId),
                                                        seriesStates = mapOf(
                                                            seed.contentId to SeriesValidationInput(
                                                                status = airStatus,
                                                                nextAirTimestampMs = nextAirMs
                                                            )
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }.awaitAll()
                            }

                            // Re-run badge evaluation with episode caches populated
                            // by buildNextUpItem — picks up fully-watched series
                            // discovered during async inject and persists their
                            // deadlines so they're skipped on next launch.
                            val asyncWatchedEpisodes = watchProgressRepository.getWatchedShowEpisodes()
                            publishBadgeUpdate(asyncWatchedEpisodes, conclusivelyProcessedOlderContentIds)

                            if (conclusivelyProcessedOlderContentIds.isNotEmpty()) {
                                val itemsToInject = discoveredNextUpItems.filter { item ->
                                    shouldRetainBeyondCutoff(item, cutoffMs, fullyWatchedSeriesIds)
                                }
                                applyConclusiveOlderNextUpResults(
                                    resolvedItems = itemsToInject,
                                    conclusivelyProcessedContentIds =
                                        conclusivelyProcessedOlderContentIds.toSet(),
                                    dismissedNextUpKeys = dismissedNextUp,
                                    sortMode = continueWatchingSortMode,
                                    pipelineProfileId = pipelineProfileId,
                                    persistSnapshot = true,
                                    activeProgressContentIds = activeProgressContentIds
                                )
                            }
                            runCatching { cwEnrichmentCache.flushMetaSummaries() }
                        }
                    }
                }

                debug.markPhase("merge-lightweight")
                // Include previously discovered older next-up items so they survive collectLatest restarts.
                val persistedOlderItems = synchronized(discoveredOlderNextUpItems) {
                    discoveredOlderNextUpItems.toList()
                }
                // Preserve cached next-up items from disk until async inject re-verifies them.
                // Drop items whose series no longer has any watched-episode seeds (only if seeds have loaded)
                // or where the seed has advanced to/past this episode.
                val cachedOlderNextUp = cachedNextUp
                    .filter { !snapshot.hasLoadedRemoteProgress || it.contentId in activeSeedContentIds }
                    .mapNotNull { cached ->
                        val currentSeed = currentSeedByContentId[cached.contentId]
                        if (currentSeed != null) {
                            val (curSeason, curEpisode) = currentSeed
                            val seedAdvanced = cached.seedSeason != null && cached.seedEpisode != null &&
                                (curSeason > cached.seedSeason || (curSeason == cached.seedSeason && curEpisode > cached.seedEpisode))
                            val episodeAlreadyWatched = curSeason > cached.season || (curSeason == cached.season && curEpisode >= cached.episode)
                            if (seedAdvanced || episodeAlreadyWatched) return@mapNotNull null
                        }
                        val (freshHasAired, freshIsReleaseAlert, freshIsNewSeasonRelease) = recalculateCachedReleaseBadge(cached)
                        ContinueWatchingItem.NextUp(
                            info = NextUpInfo(
                                contentId = cached.contentId,
                                contentType = cached.contentType,
                                name = cached.name,
                                poster = cached.poster,
                                backdrop = cached.backdrop,
                                logo = cached.logo,
                                videoId = cached.videoId,
                                season = cached.season,
                                episode = cached.episode,
                                episodeTitle = cached.episodeTitle,
                                episodeDescription = cached.episodeDescription,
                                thumbnail = cached.thumbnail,
                                released = cached.released,
                                hasAired = freshHasAired,
                                airDateLabel = cached.airDateLabel,
                                lastWatched = cached.lastWatched,
                                imdbRating = cached.imdbRating,
                                tmdbRating = cached.tmdbRating,
                                genres = cached.genres,
                                releaseInfo = cached.releaseInfo,
                                sortTimestamp = if (freshIsReleaseAlert && cached.releaseTimestamp != null) cached.releaseTimestamp else cached.lastWatched,
                                releaseTimestamp = cached.releaseTimestamp,
                                isReleaseAlert = freshIsReleaseAlert,
                                isNewSeasonRelease = freshIsNewSeasonRelease,
                                seedSeason = cached.seedSeason,
                                seedEpisode = cached.seedEpisode,
                                contentLanguage = cached.contentLanguage
                            )
                        )
                    }
                val recentIds = nextUpItems.map { it.info.contentId }.toSet()
                val inProgressIds = inProgressOnly.map { it.progress.contentId }.toSet()
                // Exclude cached older items for series that the fresh pipeline evaluated
                // but didn't produce a next-up for (e.g. fully watched series).
                val rejectedByFreshPipeline = synchronized(cwLastProcessedNextUpContentIds) {
                    cwLastProcessedNextUpContentIds.toSet()
                } - recentIds
                val olderToInclude = (persistedOlderItems + cachedOlderNextUp)
                    .distinctBy { it.info.contentId }
                    .filter {
                        val isCachedFromDisk = cachedOlderNextUp.any { c -> c.info.contentId == it.info.contentId }
                        val isResolvedOlder = it.info.contentId in resolvedOlderNextUpContentIds
                        val isDiscoveredOlder = persistedOlderItems.any { p -> p.info.contentId == it.info.contentId }
                        val pass =
                            (!snapshot.hasLoadedRemoteProgress || it.info.contentId in activeSeedContentIds || isCachedFromDisk) &&
                            it.info.contentId !in recentIds &&
                            it.info.contentId !in inProgressIds &&
                            (
                                it.info.contentId !in conclusivelyProcessedOlderContentIds ||
                                    isResolvedOlder || isDiscoveredOlder
                            ) &&
                            // Reject items the fresh pipeline evaluated but produced no
                            // next-up for (e.g. fully watched series). Cached-from-disk
                            // items survive only until the fresh pipeline processes their
                            // seed — once rejected there, they are removed immediately.
                            // However, if the older pipeline positively resolved this show, never reject it!
                            (it.info.contentId !in rejectedByFreshPipeline || isResolvedOlder || isDiscoveredOlder) &&
                            // Respect "show unaired" setting for all items including cached.
                            (it.info.hasAired || showUnairedNextUp) &&
                            run {
                                val hasActiveProgress = snapshot.items.any { item -> areContentIdsSiblings(item.contentId, it.info.contentId, cwLastShowIdSiblings) }
                                !isContinueWatchingNextUpDismissed(it.info.contentId, it.info.season, it.info.episode,
                                    it.info.isReleaseAlert, dismissedNextUp, hasActiveProgress)
                            } &&
                            !watchProgressRepository.isDroppedShow(it.info.contentId)
                        pass
                    }
                val allNextUpItems = nextUpItems + olderToInclude
                val freshContentIds = allNextUpItems.map { it.info.contentId }.toSet()
                val retainedFromCache = cachedNextUpItems.filter { cached ->
                    val cid = cached.info.contentId
                    val isResolvedOlder = cid in resolvedOlderNextUpContentIds
                    val currentSeed = currentSeedByContentId[cid]
                    val episodeAlreadyWatched = currentSeed != null &&
                        (currentSeed.first > cached.info.season || (currentSeed.first == cached.info.season && currentSeed.second >= cached.info.episode))
                    val cachedHasActiveProgress = snapshot.items.any { item -> areContentIdsSiblings(item.contentId, cached.info.contentId, cwLastShowIdSiblings) }
                    !episodeAlreadyWatched &&
                        cid !in freshContentIds &&
                        freshContentIds.none { freshId -> areContentIdsSiblings(cid, freshId, cwLastShowIdSiblings) } &&
                        allNextUpItems.none { fresh -> areContinueWatchingDuplicates(cached, fresh, cwLastShowIdSiblings) } &&
                        (
                            cid !in conclusivelyProcessedOlderContentIds ||
                                isResolvedOlder
                        ) &&
                        (cid !in rejectedByFreshPipeline || isResolvedOlder) &&
                        !isContinueWatchingNextUpDismissed(cached.info.contentId, cached.info.season, cached.info.episode,
                            cached.info.isReleaseAlert, dismissedNextUp, cachedHasActiveProgress)
                }
                val finalNextUpItems = allNextUpItems + retainedFromCache
                val rawNormalItems = applyContinueWatchingEnrichmentOverlay(
                    mergeContinueWatchingItems(
                        inProgressItems = inProgressOnly,
                        nextUpItems = finalNextUpItems.map { nextUp ->
                            val cached = cachedEnrichmentFromNextUp[nextUp.info.contentId]
                            if (cached != null && cached.season == nextUp.info.season && cached.episode == nextUp.info.episode) {
                                nextUp.copy(info = nextUp.info.copy(
                                    thumbnail = cached.thumbnail ?: nextUp.info.thumbnail,
                                    backdrop = cached.backdrop ?: nextUp.info.backdrop,
                                    poster = cached.poster ?: nextUp.info.poster,
                                    logo = cached.logo ?: nextUp.info.logo,
                                    name = cached.name.takeIf { it.isNotBlank() } ?: nextUp.info.name,
                                    episodeDescription = cached.episodeDescription ?: nextUp.info.episodeDescription,
                                    imdbRating = cached.imdbRating ?: nextUp.info.imdbRating,
                                    genres = cached.genres.ifEmpty { nextUp.info.genres },
                                    releaseInfo = cached.releaseInfo ?: nextUp.info.releaseInfo,
                                    contentLanguage = cached.contentLanguage ?: nextUp.info.contentLanguage
                                ))
                            } else nextUp
                        },
                        mode = continueWatchingSortMode,
                        siblingsMap = cwLastShowIdSiblings
                    )
                )
                val normalItems = if (isPornSafe) {
                    rawNormalItems.filterNot {
                        com.nuvio.tv.core.util.PornSafeFilter.isAdultContinueWatchingItem(it, adultSourceIndex)
                    }
                } else {
                    rawNormalItems
                }
                val (normalMain, normalUpcoming) = splitUpcomingItems(normalItems, continueWatchingSortMode, snapshot.separateNextUpRow, cwLastShowIdSiblings)

                _uiState.update { state ->
                    // Don't overwrite cached CW with empty data while sources are still loading.
                    // Once remote progress is confirmed loaded (Nuvio Sync completed or Trakt
                    // responded), trust the empty result — items may have been deleted remotely.
                    val currentTotal = state.continueWatchingItems.size + state.upcomingItems.size
                    val newTotal = normalMain.size + normalUpcoming.size
                    val shouldProtectCache = normalMain.isEmpty() && normalUpcoming.isEmpty() &&
                        currentTotal > 0 &&
                        !snapshot.hasLoadedRemoteProgress
                    val shouldPreventShrink = !snapshot.hasLoadedRemoteProgress &&
                        currentTotal > 0 &&
                        newTotal < currentTotal
                    if (shouldProtectCache) {
                        state
                    } else if (shouldPreventShrink) {
                        val normalIds = (normalMain + normalUpcoming).map { it.contentId() }.toSet()
                        val fullyWatched = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
                        val evaluatedAndDroppedIds = rejectedByFreshPipeline + fullyWatched
                        val allStateItems = state.continueWatchingItems + state.upcomingItems
                        val missingFromState = allStateItems.filter { item ->
                            val cid = item.contentId()
                            val currentSeed = currentSeedByContentId[cid]
                            val itemSeason = item.season()
                            val itemEpisode = item.episode()
                            val episodeAlreadyWatched = currentSeed != null && itemSeason != null && itemEpisode != null &&
                                (currentSeed.first > itemSeason || (currentSeed.first == itemSeason && currentSeed.second >= itemEpisode))
                            cid !in normalIds &&
                                cid !in evaluatedAndDroppedIds &&
                                !episodeAlreadyWatched &&
                                !watchProgressRepository.isDroppedShow(cid)
                        }
                        val merged = deduplicateContinueWatchingItems(normalMain + normalUpcoming + missingFromState, cwLastShowIdSiblings)
                        val (finalMain, finalUpcoming) = splitUpcomingItems(merged, continueWatchingSortMode, snapshot.separateNextUpRow, cwLastShowIdSiblings)
                        state.copy(continueWatchingItems = finalMain, upcomingItems = finalUpcoming)
                    } else if (state.continueWatchingItems == normalMain && state.upcomingItems == normalUpcoming) {
                        state
                    } else {
                        state.copy(continueWatchingItems = normalMain, upcomingItems = normalUpcoming)
                    }
                }
                SimklContinueWatchingDisplayLogger.log(
                    buildSimklCwDisplayDiagnosticReport(
                        displayedItems = _uiState.value.continueWatchingItems + _uiState.value.upcomingItems,
                        liveProgress = items,
                        nextUpSeeds = nextUpSeeds,
                        watchedItems = allWatchedItems,
                        freshNextUpItems = nextUpItems,
                        olderResolvedNextUpItems = persistedOlderItems,
                        cachedNextUpItems = cachedNextUpItems,
                        preferFurthestEpisode = nextUpFromFurthestEpisode,
                        hasLoadedRemoteProgress = snapshot.hasLoadedRemoteProgress
                    )
                )
                debug.recordLightweightRendered(
                    count = normalItems.size,
                    elapsedMs = SystemClock.elapsedRealtime() - cycleStartMs
                )
                // Signal that the first CW cycle completed (items or confirmed empty).
                if (!_initialCwResolved.value) {
                    val hasRealData = normalItems.isNotEmpty() || !useTrackingProvider || items.isNotEmpty()
                    if (hasRealData) {
                        _initialCwResolved.value = true
                    }
                }

                // Save lightweight CW snapshot to disk immediately so cache stays fresh
                // even if enrichment is cancelled by collectLatest.
                launch(Dispatchers.IO) {
                    val currentItems = _uiState.value.continueWatchingItems + _uiState.value.upcomingItems
                    val brokenUrls = com.nuvio.tv.ui.components.brokenImageUrls
                    val nextUpSnap = currentItems.mapNotNull { item ->
                        val nu = item as? ContinueWatchingItem.NextUp ?: return@mapNotNull null
                        val info = nu.info
                        com.nuvio.tv.data.local.CachedNextUpItem(
                            contentId = info.contentId, contentType = info.contentType, name = info.name,
                            poster = info.poster, backdrop = info.backdrop, logo = info.logo,
                            videoId = info.videoId, season = info.season, episode = info.episode,
                            episodeTitle = info.episodeTitle, episodeDescription = info.episodeDescription,
                            thumbnail = info.thumbnail?.takeIf { it !in brokenUrls },
                            released = info.released, hasAired = info.hasAired, airDateLabel = info.airDateLabel,
                            lastWatched = info.lastWatched, imdbRating = info.imdbRating, tmdbRating = info.tmdbRating, genres = info.genres,
                            releaseInfo = info.releaseInfo, sortTimestamp = info.sortTimestamp,
                            releaseTimestamp = info.releaseTimestamp, isReleaseAlert = info.isReleaseAlert,
                            isNewSeasonRelease = info.isNewSeasonRelease, seedSeason = info.seedSeason,
                            seedEpisode = info.seedEpisode, contentLanguage = info.contentLanguage
                        )
                    }
                    val ipSnap = currentItems.mapNotNull { item ->
                        val ip = item as? ContinueWatchingItem.InProgress ?: return@mapNotNull null
                        val p = ip.progress
                        com.nuvio.tv.data.local.CachedInProgressItem(
                            contentId = p.contentId, contentType = p.contentType, name = p.name,
                            poster = p.poster, backdrop = p.backdrop, logo = p.logo,
                            videoId = p.videoId, season = p.season, episode = p.episode,
                            episodeTitle = p.episodeTitle, position = p.position, duration = p.duration,
                            lastWatched = p.lastWatched, progressPercent = p.progressPercent,
                            episodeThumbnail = ip.episodeThumbnail?.takeIf { it !in brokenUrls },
                            episodeDescription = ip.episodeDescription, episodeImdbRating = ip.episodeImdbRating,
                            genres = ip.genres, releaseInfo = ip.releaseInfo,
                            contentLanguage = ip.contentLanguage
                        )
                    }
                    if (profileManager.activeProfileId.value == pipelineProfileId) {
                        runCatching { cwEnrichmentCache.saveNextUpSnapshot(nextUpSnap, force = true) }
                        runCatching { cwEnrichmentCache.saveInProgressSnapshot(ipSnap, force = true) }
                        runCatching { cwEnrichmentCache.flushMetaSummaries() }
                    }
                }

                // Rich metadata only runs after the final lightweight CW list is visible.
                // If TMDB enrichment is enabled for CW, skip grace period to avoid
                // visible flash of addon data being replaced by TMDB data.
                debug.markPhase("enrichment-grace")
                val tmdbEnrichCw = currentTmdbSettings.enabled && currentTmdbSettings.enrichContinueWatching
                val enrichmentDelayMs = if (tmdbEnrichCw) 0L else remainingContinueWatchingEnrichmentGraceMs()
                debug.recordEnrichmentDelay(enrichmentDelayMs)
                if (enrichmentDelayMs > 0L) {
                    delay(enrichmentDelayMs)
                }

                debug.markPhase("enrich-visible-items")
                val enrichStartMs = SystemClock.elapsedRealtime()
                val changed = enrichVisibleContinueWatchingItems(
                    finalItems = normalItems,
                    debug = debug,
                    pipelineProfileId = pipelineProfileId
                )
                debug.recordEnrichmentComplete(
                    elapsedMs = SystemClock.elapsedRealtime() - enrichStartMs,
                    changed = changed
                )
                debug.markPhase("completed")
                debug.logSummary()
            } catch (cancelled: CancellationException) {
                debug.logSummary(cancelled = true)
                throw cancelled
            }
        }
    }
}

private fun deduplicateInProgress(items: List<WatchProgress>): List<WatchProgress> {
    val (series, nonSeries) = items.partition { isSeriesTypeCW(it.contentType) }
    val latestPerShow = series
        .sortedByDescending { it.lastWatched }
        .distinctBy { it.contentId }
    return (nonSeries + latestPerShow).sortedByDescending { it.lastWatched }
}

private fun shouldTreatAsInProgressForContinueWatching(progress: WatchProgress): Boolean {
    if (progress.isCompleted()) return false
    if (progress.isInProgress() && progress.progressPercentage >= 0.02f) return true

    val hasStartedPlayback = progress.position > 0L ||
        progress.progressPercent?.let { it > 0f } == true
    return hasStartedPlayback &&
        progress.source != WatchProgress.SOURCE_TRAKT_HISTORY &&
        progress.source != WatchProgress.SOURCE_TRAKT_SHOW_PROGRESS
}

private fun HomeViewModel.shouldUseAsCompletedSeed(progress: WatchProgress): Boolean {
    if (isMalformedNextUpSeedContentId(progress.contentId)) return false
    return watchProgressRepository.shouldUseAsNextUpSeed(progress, System.currentTimeMillis())
}

private fun HomeViewModel.shouldTreatAsActiveInProgressForNextUpSuppression(
    progress: WatchProgress,
    latestCompletedAt: Long?
): Boolean {
    if (!shouldTreatAsInProgressForContinueWatching(progress)) return false
    if (latestCompletedAt == null || latestCompletedAt == Long.MIN_VALUE) return true
    return progress.lastWatched >= latestCompletedAt
}

private fun logNextUpDecision(message: String) {
    Log.d("ContinueWatching", message)
}

private fun shouldTraceNextUpSeries(progress: WatchProgress): Boolean =
    progress.contentId == "tt0121955" ||
        progress.contentId.contains("0121955") ||
        progress.name.contains("South Park", ignoreCase = true)

private fun WatchProgress.toNextUpTraceString(): String {
    return buildString {
        append(name)
        append("(")
        append(contentId)
        append(") s=")
        append(season)
        append(" e=")
        append(episode)
        append(" src=")
        append(source)
        append(" last=")
        append(lastWatched)
        append(" pct=")
        append(progressPercent)
        append(" videoId=")
        append(videoId)
    }
}

private fun nextUpSeedSourceRank(progress: WatchProgress): Int {
    return when (progress.source) {
        WatchProgress.SOURCE_TRAKT_PLAYBACK -> 0
        WatchProgress.SOURCE_TRAKT_SHOW_PROGRESS -> 0
        WatchProgress.SOURCE_TRAKT_HISTORY -> 1
        WatchProgress.SOURCE_LOCAL -> 2
        else -> 4
    }
}

private fun isMalformedNextUpSeedContentId(contentId: String?): Boolean {
    val trimmed = contentId?.trim().orEmpty()
    if (trimmed.isEmpty()) return true
    return when (trimmed.lowercase(Locale.US)) {
        "tmdb", "imdb", "trakt", "tmdb:", "imdb:", "trakt:" -> true
        else -> false
    }
}

private fun choosePreferredNextUpSeed(items: List<WatchProgress>, nextUpFromFurthestEpisode: Boolean = true): WatchProgress? {
    if (items.isEmpty()) return null
    val bestRank = items.minOf(::nextUpSeedSourceRank)
    return items
        .asSequence()
        .filter { nextUpSeedSourceRank(it) == bestRank }
        .maxWithOrNull(
            if (nextUpFromFurthestEpisode) {
                compareBy<WatchProgress>(
                    { it.season ?: -1 },
                    { it.episode ?: -1 },
                    { it.lastWatched }
                )
            } else {
                compareBy<WatchProgress>(
                    { it.lastWatched },
                    { it.season ?: -1 },
                    { it.episode ?: -1 }
                )
            }
        )
}

private suspend fun HomeViewModel.resolveCurrentEpisodeDescription(
    progress: WatchProgress,
    meta: CwMetaSummary,
    video: CwVideoSummary?,
    debug: CwDebugSession? = null
): String? {
    if (isSeriesTypeCW(progress.contentType)) {
        if (video != null) {
            val season = video.season
            val episode = video.episode
            val episodeOverview = video.overview?.takeIf { it.isNotBlank() }
            if (episodeOverview != null) return episodeOverview
            if (season != null && episode != null && currentTmdbSettings.enabled) {
                val tmdbId = resolveTmdbIdForNextUp(progress, meta, debug)
                if (tmdbId != null) {
                    val tmdbStartedAtMs = SystemClock.elapsedRealtime()
                    val tmdbOverview = runCatching {
                        tmdbMetadataService.fetchEpisodeEnrichment(
                            tmdbId = tmdbId,
                            seasonNumbers = listOf(season),
                            language = currentTmdbSettings.language
                        )[season to episode]?.overview
                    }.getOrNull()
                    debug?.recordTmdbCall(
                        kind = "current-episode-description",
                        elapsedMs = SystemClock.elapsedRealtime() - tmdbStartedAtMs,
                        success = !tmdbOverview.isNullOrBlank()
                    )
                    if (!tmdbOverview.isNullOrBlank()) return tmdbOverview
                }
            }
        }
    }
    return meta.description?.takeIf { it.isNotBlank() }
}

private fun resolveVideoForProgress(progress: WatchProgress, meta: CwMetaSummary): CwVideoSummary? {
    if (!isSeriesTypeCW(progress.contentType)) return null
    val videos = meta.videos.filter { it.season != null && it.episode != null && it.season != 0 }
    if (videos.isEmpty()) return null

    progress.videoId.takeIf { it.isNotBlank() }?.let { videoId ->
        videos.firstOrNull { it.id == videoId }?.let { return it }
    }

    val season = progress.season
    val episode = progress.episode
    if (season != null && episode != null) {
        videos.firstOrNull { it.season == season && it.episode == episode }?.let { return it }

        // Fallback: if not found by season+episode (anime with absolute numbering
        // on Trakt vs multi-season on addon), try global index matching.
        val addonSeasons = videos.mapTo(mutableSetOf()) { it.season }
        if (season == 1 && addonSeasons.size > 1 && episode > 0) {
            val sorted = videos.sortedWith(
                compareBy<CwVideoSummary>({ it.season ?: Int.MAX_VALUE }, { it.episode ?: Int.MAX_VALUE })
            )
            val globalIndex = episode - 1
            if (globalIndex in sorted.indices) {
                return sorted[globalIndex]
            }
        }
    }

    return null
}

private fun HomeViewModel.isKnownReleaseAlert(
    progress: WatchProgress,
    cachedNextUp: List<com.nuvio.tv.data.local.CachedNextUpItem>
): Boolean {
    val canonicalId = resolveCanonicalClusterKey(progress.contentId, cwLastShowIdSiblings)
    val ids = if (canonicalId != progress.contentId) listOf(progress.contentId, canonicalId) else listOf(progress.contentId)
    val nowMs = System.currentTimeMillis()

    val cached = cachedNextUp.firstOrNull { it.contentId in ids }
    if (cached != null) {
        if (cached.isReleaseAlert) return true
        val simklReleased = lookupSimklEpisodeRelease(cached.contentId, cached.season, cached.episode)
        val (freshHasAired, freshIsReleaseAlert, _) = recalculateCachedReleaseBadge(cached, simklReleased)
        if (freshIsReleaseAlert && freshHasAired) return true
    }

    val persistedBoost = computePersistedNextAirBoost(
        contentId = progress.contentId,
        videoId = progress.videoId,
        lastWatched = progress.lastWatched,
        stateHolder = fullyWatchedSeriesIds,
        siblings = cwLastShowIdSiblings[progress.contentId].orEmpty(),
        nowMs = nowMs
    )
    if (persistedBoost != null) return true

    for (id in ids) {
        val badgeMs = cwBadgeNextSeasonMs[id]
        if (badgeMs != null && badgeMs <= nowMs &&
            nowMs - badgeMs <= 60L * 24 * 60 * 60 * 1000
        ) {
            return true
        }
    }

    val inResolutionCache = synchronized(cwNextUpResolutionCache) {
        cwNextUpResolutionCache.entries.any { (k, v) ->
            val matchesId = ids.any { k.startsWith("$it|") }
            if (matchesId && v != null) {
                val relMs = v.released?.let { parseEpisodeReleaseInstant(it)?.toEpochMilli() }
                if (relMs != null) {
                    v.hasAired && relMs <= nowMs && relMs > progress.lastWatched &&
                        (nowMs - relMs <= 60L * 24 * 60 * 60 * 1000)
                } else false
            } else false
        }
    }
    if (inResolutionCache) return true

    fun lookupMeta(id: String): CwMetaSummary? {
        val fromCache = synchronized(cwMetaCache) {
            cwMetaCache["${progress.contentType}:$id"]
                ?: cwMetaCache["series:$id"]
                ?: cwMetaCache["tv:$id"]
        }
        return fromCache
            ?: metaRepository.getCachedMeta(progress.contentType, id)?.toCwSummary()
            ?: metaRepository.getCachedMeta("series", id)?.toCwSummary()
            ?: metaRepository.getCachedMeta("tv", id)?.toCwSummary()
    }

    val cachedMeta = lookupMeta(progress.contentId)
        ?: if (canonicalId != progress.contentId) lookupMeta(canonicalId) else null

    if (cachedMeta != null) {
        val seedS = progress.season ?: 1
        val seedE = progress.episode ?: 1
        val hasAiredNewerEpisode = cachedMeta.videos.any { video ->
            val s = video.season ?: return@any false
            val e = video.episode ?: return@any false
            val isAfterSeed = s > seedS || (s == seedS && e > seedE)
            if (!isAfterSeed) return@any false
            val effectiveReleased = reconcileEpisodeReleaseTimestamp(
                video.released,
                lookupSimklEpisodeRelease(progress.contentId, s, e)
            )
            val relMs = effectiveReleased?.let { parseEpisodeReleaseInstant(it)?.toEpochMilli() }
            if (relMs == null) return@any false
            relMs <= nowMs && (nowMs - relMs in 0..(60L * 24 * 60 * 60 * 1000))
        }
        if (hasAiredNewerEpisode) return true
        if (isOngoingSeries(cachedMeta.releaseInfo, cachedMeta.status) &&
            nowMs - progress.lastWatched <= 365L * 24 * 60 * 60 * 1000
        ) {
            return true
        }
    }
    return false
}

private fun HomeViewModel.computeSeedEffectiveSortTimestamp(
    seed: WatchProgress,
    cachedNextUp: List<com.nuvio.tv.data.local.CachedNextUpItem>
): Long {
    var effective = seed.lastWatched

    // 1. Check cachedNextUp from disk for an active release alert or newer release
    val cached = cachedNextUp.firstOrNull { it.contentId == seed.contentId }
    if (cached != null) {
        val simklReleased = lookupSimklEpisodeRelease(cached.contentId, cached.season, cached.episode)
        val effectiveReleased = reconcileEpisodeReleaseTimestamp(cached.released, simklReleased)
        val fromCached = if (effectiveReleased != cached.released && effectiveReleased != null) {
            parseEpisodeReleaseInstant(effectiveReleased)?.toEpochMilli() ?: cached.releaseTimestamp
        } else {
            cached.releaseTimestamp
        }
        if (fromCached != null && fromCached > effective) {
            val (freshHasAired, freshIsReleaseAlert, _) = recalculateCachedReleaseBadge(cached, simklReleased)
            if (cached.isReleaseAlert || (freshIsReleaseAlert && freshHasAired)) {
                effective = fromCached
            }
        }
    }

    // 2. Check in-memory resolution cache
    val prefix = "${seed.contentId}|"
    val fromResolutionCache = synchronized(cwNextUpResolutionCache) {
        cwNextUpResolutionCache.entries
            .asSequence()
            .filter { it.key.startsWith(prefix) }
            .mapNotNull { entry ->
                val res = entry.value ?: return@mapNotNull null
                val releaseMs = res.released?.let { parseEpisodeReleaseInstant(it)?.toEpochMilli() }
                if (releaseMs != null && res.hasAired && releaseMs > seed.lastWatched) releaseMs else null
            }
            .maxOrNull()
    }
    if (fromResolutionCache != null && fromResolutionCache > effective) {
        effective = fromResolutionCache
    }

    // 3. Check badge next season / episode air time
    val fromNextSeason = cwBadgeNextSeasonMs[seed.contentId]
    if (fromNextSeason != null && fromNextSeason <= System.currentTimeMillis() && fromNextSeason > effective) {
        effective = fromNextSeason
    }

    // 4. Check persisted nextAirTimestampMs from WatchedSeriesStateHolder (Fix 1).
    // Breaks the cold-start Catch-22: caught-up ongoing shows with an aired next episode
    // are boosted into the top seeds using data already persisted on disk.
    val persistedBoost = computePersistedNextAirBoost(
        contentId = seed.contentId,
        videoId = seed.videoId,
        lastWatched = seed.lastWatched,
        stateHolder = fullyWatchedSeriesIds,
        siblings = cwLastShowIdSiblings[seed.contentId].orEmpty()
    )
    if (persistedBoost != null && persistedBoost > effective) {
        effective = persistedBoost
    }

    // 5. Check cached meta videos for recent aired episode after seed (including siblings)
    val seedSiblings = cwLastShowIdSiblings[seed.contentId].orEmpty()
    val seedImdbSibling = seedSiblings.firstOrNull { it.startsWith("tt") && it != "__ambiguous__" }
        ?: extractImdbIdFromVideoId(seed.videoId)

    val cachedMeta = synchronized(cwMetaCache) {
        cwMetaCache["${seed.contentType}:${seed.contentId}"]
            ?: cwMetaCache["series:${seed.contentId}"]
            ?: cwMetaCache["tv:${seed.contentId}"]
            ?: seedImdbSibling?.let { imdb ->
                cwMetaCache["${seed.contentType}:$imdb"]
                    ?: cwMetaCache["series:$imdb"]
                    ?: cwMetaCache["tv:$imdb"]
            }
    } ?: metaRepository.getCachedMeta(seed.contentType, seed.contentId)?.toCwSummary()
      ?: metaRepository.getCachedMeta("series", seed.contentId)?.toCwSummary()
      ?: metaRepository.getCachedMeta("tv", seed.contentId)?.toCwSummary()
      ?: seedImdbSibling?.let { imdb ->
          metaRepository.getCachedMeta(seed.contentType, imdb)?.toCwSummary()
              ?: metaRepository.getCachedMeta("series", imdb)?.toCwSummary()
              ?: metaRepository.getCachedMeta("tv", imdb)?.toCwSummary()
      }

    if (cachedMeta != null) {
        val seedS = seed.season ?: 1
        val seedE = seed.episode ?: 1
        val nowMs = System.currentTimeMillis()
        val fromMeta = cachedMeta.videos
            .asSequence()
            .filter { v ->
                val s = v.season ?: return@filter false
                val e = v.episode ?: return@filter false
                s > seedS || (s == seedS && e > seedE)
            }
            .mapNotNull { v ->
                val s = v.season
                val e = v.episode
                val effectiveReleased = reconcileEpisodeReleaseTimestamp(
                    v.released,
                    lookupSimklEpisodeRelease(seed.contentId, s, e, seedSiblings)
                )
                effectiveReleased?.let { parseEpisodeReleaseInstant(it)?.toEpochMilli() }
            }
            .filter { relMs ->
                (relMs + POST_BROADCAST_AIR_BUFFER_HOURS * 3600_000L) <= nowMs &&
                    relMs > seed.lastWatched &&
                    (nowMs - relMs in 0..(60L * 24 * 60 * 60 * 1000))
            }
            .maxOrNull()
        if (fromMeta != null && fromMeta > effective) {
            effective = fromMeta
        }
    }

    return effective
}

private suspend fun HomeViewModel.buildLightweightNextUpItems(
    allProgress: List<WatchProgress>,
    nextUpSeeds: List<WatchProgress>,
    inProgressItems: List<ContinueWatchingItem.InProgress>,
    dismissedNextUp: Set<String>,
    showUnairedNextUp: Boolean,
    nextUpFromFurthestEpisode: Boolean = true,
    cachedNextUp: List<com.nuvio.tv.data.local.CachedNextUpItem> = emptyList(),
    watchedItems: List<com.nuvio.tv.domain.model.WatchedItem> = emptyList(),
    providerWatchedEpisodes: Map<String, Set<Pair<Int, Int>>> = emptyMap(),
    libraryItemIds: Set<String> = emptySet(),
    activeProgressContentIds: Set<String> = allProgress.mapTo(mutableSetOf()) { it.contentId },
    advancedSeedContentIds: Set<String> = emptySet(),
    debug: CwDebugSession? = null,
    onPartialUpdate: suspend (List<ContinueWatchingItem.NextUp>) -> Unit = {}
): List<ContinueWatchingItem.NextUp> = withContext(Dispatchers.IO) {
    // Move seed filtering/grouping/sorting off the main thread.
    val (latestCompletedBySeries, inProgressIds) = withContext(Dispatchers.Default) {
        val latestCompletedByContent = allProgress
            .asSequence()
            .filter { isSeriesTypeCW(it.contentType) }
            .filter { it.contentId.isNotBlank() }
            .filter { shouldUseAsCompletedSeed(it) }
            .groupBy { it.contentId }
            .mapValues { (_, items) ->
                items.maxOfOrNull { it.lastWatched } ?: Long.MIN_VALUE
            }

        val ipIds = inProgressItems
            .map { it.progress }
            .filter { progress ->
                shouldTreatAsActiveInProgressForNextUpSuppression(
                    progress = progress,
                    latestCompletedAt = latestCompletedByContent[progress.contentId]
                )
            }
            .map { it.contentId }
            .toSet()

        val ipClusterKeys = ipIds.map { resolveCanonicalClusterKey(it, cwLastShowIdSiblings) }.toSet()

        val seedsCandidates = nextUpSeeds
            .filter { progress ->
                isSeriesTypeCW(progress.contentType) &&
                    progress.season != null &&
                    progress.episode != null &&
                    progress.season != 0 &&
                    shouldUseAsCompletedSeed(progress)
            }
            .groupBy { resolveCanonicalClusterKey(it.contentId, cwLastShowIdSiblings) }
            .mapNotNull { (_, items) ->
                if (items.any(::shouldTraceNextUpSeries)) {
                    val candidates = items
                        .sortedWith(
                            compareBy<WatchProgress> { nextUpSeedSourceRank(it) }
                                .thenByDescending { it.season ?: -1 }
                                .thenByDescending { it.episode ?: -1 }
                                .thenByDescending { it.lastWatched }
                        )
                        .joinToString(" || ") { it.toNextUpTraceString() }
                    logNextUpDecision("seed-group contentId=${items.first().contentId} candidates=$candidates")
                }
                val chosen = choosePreferredNextUpSeed(items, nextUpFromFurthestEpisode)
                if (chosen != null && shouldTraceNextUpSeries(chosen)) {
                    logNextUpDecision(
                        "seed-picked ${chosen.toNextUpTraceString()} rank=${nextUpSeedSourceRank(chosen)}"
                    )
                }
                chosen
            }
            .filter { it.contentId !in ipIds && resolveCanonicalClusterKey(it.contentId, cwLastShowIdSiblings) !in ipClusterKeys }
            .sortedByDescending { seed ->
                computeSeedEffectiveSortTimestamp(seed, cachedNextUp)
            }
            // Skip seeds validated as "no next-up" ONLY if the seed hasn't changed.
            // The cache key includes season+episode, so a changed seed (user watched
            // a new episode) produces a cache miss and is always processed.
            .filter { progress ->
                val cacheKey = buildNextUpSeedCacheKey(progress, showUnairedNextUp)
                val inCache = synchronized(cwNextUpResolutionCache) {
                    cwNextUpResolutionCache.containsKey(cacheKey)
                }
                if (!inCache) return@filter true // cache miss — seed changed or first time
                val cachedValue = synchronized(cwNextUpResolutionCache) {
                    cwNextUpResolutionCache[cacheKey]
                }
                if (cachedValue != null) return@filter true // positive hit — has next-up
                // Negative hit (no next-up) — skip only if negative cache TTL is fresh (<5 min)
                // AND the series is actively validated as fully watched.
                val hasAirBoost = computePersistedNextAirBoost(
                    contentId = progress.contentId,
                    videoId = progress.videoId,
                    lastWatched = progress.lastWatched,
                    stateHolder = fullyWatchedSeriesIds,
                    siblings = cwLastShowIdSiblings[progress.contentId].orEmpty()
                ) != null
                if (hasAirBoost) return@filter true
                val negativeCachedAt = synchronized(cwNextUpNegativeCacheTimestamps) {
                    cwNextUpNegativeCacheTimestamps[cacheKey]
                }
                val negativeFresh = negativeCachedAt != null &&
                    (SystemClock.elapsedRealtime() - negativeCachedAt < CW_META_NEGATIVE_CACHE_TTL_MS)
                !(negativeFresh && fullyWatchedSeriesIds.isSeriesValidationFresh(progress.contentId))
            }

        // Prioritize newly-advanced seeds first (so shows the user just finished an episode of
        // never sit behind cached older shows), then cached seeds (0 network), then remaining uncached.
        val seeds = orderNextUpSeedsForLookup(
            seedsCandidates = seedsCandidates,
            advancedSeedContentIds = advancedSeedContentIds,
            maxUncachedLookups = CW_MAX_NEXT_UP_LOOKUPS
        ) { seed ->
            val cacheKey = buildNextUpSeedCacheKey(seed, showUnairedNextUp)
            val hasResolution = synchronized(cwNextUpResolutionCache) {
                cwNextUpResolutionCache[cacheKey] != null
            }
            val hasMeta = synchronized(cwMetaCache) {
                cwMetaCache["${seed.contentType}:${seed.contentId}"] != null ||
                    cwMetaCache["series:${seed.contentId}"] != null ||
                    cwMetaCache["tv:${seed.contentId}"] != null
            }
            hasResolution || hasMeta
        }

        seeds to ipIds
    }

    logNextUpDecision(
        "seed candidates=${latestCompletedBySeries.joinToString { "${it.name}(${it.contentId}) s=${it.season} e=${it.episode}" }} " +
            "suppressedInProgress=${inProgressIds.joinToString()}"
    )

    if (latestCompletedBySeries.isEmpty()) {
        return@withContext emptyList()
    }

    val processedContentIds = Collections.synchronizedSet(mutableSetOf<String>())

    val builtItems = runPriorityNextUpWorkers(
        seeds = latestCompletedBySeries,
        concurrency = CW_MAX_NEXT_UP_CONCURRENCY,
        immediatePublishCount = maxOf(4, advancedSeedContentIds.size),
        keyOf = { it.contentId },
        processSeed = { progress ->
            processedContentIds.add(progress.contentId)
            // Remap seed from Trakt numbering to addon numbering (for anime).
            // Done here (after filters) so only ~5-10 seeds are remapped, not all 189.
            val remappedProgress = watchProgressRepository.prepareNextUpSeed(progress)
            val watchedEpisodes = computeWatchedEpisodeSet(remappedProgress.contentId, watchedItems, allProgress, cwLastShowIdSiblings, providerWatchedEpisodes)
            val watchedEpisodeTimestamps = computeWatchedEpisodeTimestamps(remappedProgress.contentId, watchedItems, allProgress, cwLastShowIdSiblings)
            val watchedCount = computeWatchedEpisodeCount(remappedProgress.contentId, remappedProgress, watchedItems, allProgress, cwLastShowIdSiblings)
            val inLibrary = isSeriesInLibrary(remappedProgress.contentId, libraryItemIds, cwLastShowIdSiblings)
            val remapSiblingIds = (cwLastShowIdSiblings[remappedProgress.contentId].orEmpty() + remappedProgress.contentId)
            val hasProgress = remapSiblingIds.any { it in activeProgressContentIds }
            val fullyWatched = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
            val isSeriesFullyWatched = remapSiblingIds.any { it in fullyWatched }
            val isRewatch = isRewatchCandidateEpisode(
                seedSeason = remappedProgress.season ?: -1,
                seedEpisode = remappedProgress.episode ?: -1,
                seedLastWatched = remappedProgress.lastWatched,
                watchedEpisodes = watchedEpisodes,
                watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                isFullyWatched = isSeriesFullyWatched,
                nextUpFromFurthestEpisode = nextUpFromFurthestEpisode
            )
            val nextUp = buildNextUpItem(
                progress = remappedProgress,
                showUnairedNextUp = showUnairedNextUp,
                watchedEpisodeCount = watchedCount,
                isInLibraryOrWatchlist = inLibrary,
                watchedEpisodes = watchedEpisodes,
                watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                allowRewatch = isRewatch,
                watchedItems = watchedItems,
                allProgressItems = allProgress,
                nextUpFromFurthestEpisode = nextUpFromFurthestEpisode,
                hasActiveProgress = hasProgress,
                debug = debug
            ) ?: run {
                // If meta was not available (network error, addon timeout),
                // remove from processedContentIds so this series is NOT
                // treated as "rejected". The cached CW snapshot will keep
                // it visible until the next successful meta resolution.
                val metaResolved = synchronized(cwMetaCache) {
                    cwMetaCache["${progress.contentType}:${progress.contentId}"]
                        ?: cwMetaCache["series:${progress.contentId}"]
                        ?: cwMetaCache["tv:${progress.contentId}"]
                } != null
                if (!metaResolved) {
                    processedContentIds.remove(progress.contentId)
                } else {
                    cwEnrichedNextUpOverlay.remove(progress.contentId)
                }
                logNextUpDecision("drop contentId=${progress.contentId} name=${progress.name} reason=buildNextUpItem-null metaResolved=$metaResolved")
                return@runPriorityNextUpWorkers null
            }
            val resolvedIsRewatch = isRewatch || (
                nextUp.info.seedSeason != null && nextUp.info.seedEpisode != null &&
                    watchedEpisodes.any { (s, e) ->
                        s > nextUp.info.seedSeason || (s == nextUp.info.seedSeason && e > nextUp.info.seedEpisode)
                    }
                )
            if (progress.contentId in fullyWatched) {
                when (fullyWatchedNextUpAction(nextUp.info.hasAired, nextUp.info.isReleaseAlert, isRewatch = resolvedIsRewatch)) {
                    FullyWatchedNextUpAction.DROP -> {
                        logNextUpDecision(
                            "drop contentId=${progress.contentId} name=${progress.name} " +
                                "reason=fully-watched-no-release-alert"
                        )
                        return@runPriorityNextUpWorkers null
                    }
                    FullyWatchedNextUpAction.KEEP_AND_CLEAR_BADGE -> {
                        clearStaleFullyWatchedForAiredNextUp(
                            contentId = progress.contentId,
                            nextSeason = nextUp.info.season,
                            nextEpisode = nextUp.info.episode
                        )
                        logNextUpDecision(
                            "keep contentId=${progress.contentId} name=${progress.name} " +
                                "reason=aired-next-up-cleared-fully-watched-badge " +
                                "next=${nextUp.info.season}x${nextUp.info.episode}"
                        )
                    }
                    FullyWatchedNextUpAction.KEEP_WITH_BADGE -> {
                        // Unaired countdown / new-season window: badge stays, item stays.
                    }
                }
            }
            nextUp
        },
        onPartialUpdate = onPartialUpdate
    )

    // Store which contentIds were evaluated so olderToInclude can skip fully-watched series.
    synchronized(cwLastProcessedNextUpContentIds) {
        cwLastProcessedNextUpContentIds.clear()
        cwLastProcessedNextUpContentIds.addAll(processedContentIds)
    }

    builtItems
}

private suspend fun HomeViewModel.enrichVisibleContinueWatchingItems(
    finalItems: List<ContinueWatchingItem>,
    debug: CwDebugSession? = null,
    pipelineProfileId: Int
): Boolean = coroutineScope {
    if (finalItems.isEmpty()) return@coroutineScope false

    val metaCache = cwMetaCache
    val enrichmentSemaphore = Semaphore(CW_MAX_ENRICHMENT_CONCURRENCY)
    val enrichedItems = finalItems
        .mapIndexed { index, item ->
            async(Dispatchers.IO) {
                enrichmentSemaphore.withPermit {
                    index to when (item) {
                        is ContinueWatchingItem.InProgress -> {
                            val overlay = cwEnrichedInProgressOverlay[item.progress.contentId]
                            if (overlay != null &&
                                overlay.progress.videoId == item.progress.videoId &&
                                overlay.progress.season == item.progress.season &&
                                overlay.progress.episode == item.progress.episode
                            ) {
                                overlay.copy(
                                    progress = overlay.progress.copy(
                                        position = item.progress.position,
                                        duration = item.progress.duration,
                                        lastWatched = item.progress.lastWatched,
                                        progressPercent = item.progress.progressPercent
                                    )
                                )
                            } else {
                                enrichInProgressItem(item, metaCache, debug)
                            }
                        }
                        is ContinueWatchingItem.NextUp -> {
                            val overlay = cwEnrichedNextUpOverlay[item.info.contentId]
                            if (overlay != null &&
                                overlay.season == item.info.season &&
                                overlay.episode == item.info.episode
                            ) {
                                val enrichedInfo = item.info.copy(
                                    name = overlay.name.takeIf { it.isNotBlank() } ?: item.info.name,
                                    episodeTitle = overlay.episodeTitle ?: item.info.episodeTitle,
                                    episodeDescription = overlay.episodeDescription ?: item.info.episodeDescription,
                                    thumbnail = overlay.thumbnail ?: item.info.thumbnail,
                                    poster = overlay.poster ?: item.info.poster,
                                    backdrop = overlay.backdrop ?: item.info.backdrop,
                                    logo = overlay.logo ?: item.info.logo,
                                    imdbRating = overlay.imdbRating ?: item.info.imdbRating,
                                    genres = overlay.genres.ifEmpty { item.info.genres },
                                    releaseInfo = overlay.releaseInfo ?: item.info.releaseInfo,
                                    contentLanguage = overlay.contentLanguage ?: item.info.contentLanguage
                                )
                                cwEnrichedNextUpOverlay[item.info.contentId] = enrichedInfo
                                item.copy(info = enrichedInfo)
                            } else {
                                enrichNextUpItem(item, metaCache, debug)
                            }
                        }
                    }
                }
            }
        }
        .awaitAll()
        .sortedBy { it.first }
        .map { it.second }

    // Re-sort if any sortTimestamp changed during enrichment (e.g. release alert
    // detected after TMDB provided a more accurate release date).
    val sortChanged = enrichedItems.zip(finalItems).any { (enriched, original) ->
        val enrichedTs = when (enriched) {
            is ContinueWatchingItem.InProgress -> enriched.progress.lastWatched
            is ContinueWatchingItem.NextUp -> enriched.info.sortTimestamp
        }
        val originalTs = when (original) {
            is ContinueWatchingItem.InProgress -> original.progress.lastWatched
            is ContinueWatchingItem.NextUp -> original.info.sortTimestamp
        }
        enrichedTs != originalTs
    }
    val sortedEnrichedItems = if (sortChanged) {
        sortContinueWatchingItems(enrichedItems, continueWatchingSortMode)
    } else {
        enrichedItems
    }

    if (sortedEnrichedItems == finalItems) return@coroutineScope false

    // Save enriched next-up info to in-memory overlay so the next CW cycle's
    // cached/partial/normal emissions use enriched data from the start,
    // preventing title/thumbnail flickering between addon and TMDB values.
    sortedEnrichedItems.forEach { item ->
        when (item) {
            is ContinueWatchingItem.NextUp -> {
                cwEnrichedNextUpOverlay[item.info.contentId] = item.info
            }
            is ContinueWatchingItem.InProgress -> {
                cwEnrichedInProgressOverlay[item.progress.contentId] = item
            }
        }
    }

    _uiState.update { state ->
        val rawMergedEnrichedItems = mergeConcurrentContinueWatchingEnrichment(
            currentItems = state.continueWatchingItems + state.upcomingItems,
            originalItems = finalItems,
            enrichedItems = enrichedItems
        )
        val mergedEnrichedItems = if (pornSafeModeEnabled) {
            val adultIndex = com.nuvio.tv.core.util.PornSafeFilter.buildAdultSourceIndex(addonsCache)
            rawMergedEnrichedItems.filterNot {
                com.nuvio.tv.core.util.PornSafeFilter.isAdultContinueWatchingItem(it, adultIndex)
            }
        } else {
            rawMergedEnrichedItems
        }
        val sortedMergedItems = sortContinueWatchingItems(
            mergedEnrichedItems,
            continueWatchingSortMode
        )
        val (enrichedMain, enrichedUpcoming) = splitUpcomingItems(
            sortedMergedItems,
            continueWatchingSortMode,
            separateNextUpRow,
            cwLastShowIdSiblings
        )
        if (state.continueWatchingItems == enrichedMain && state.upcomingItems == enrichedUpcoming) {
            state
        } else {
            state.copy(continueWatchingItems = enrichedMain, upcomingItems = enrichedUpcoming)
        }
    }
    persistLocalContinueWatchingMetadata(
        originalItems = finalItems,
        enrichedItems = sortedEnrichedItems,
        pipelineProfileId = pipelineProfileId
    )
    true
}

internal fun sortContinueWatchingItems(
    items: List<ContinueWatchingItem>,
    mode: ContinueWatchingSortMode
): List<ContinueWatchingItem> {
    return when (mode) {
        ContinueWatchingSortMode.DEFAULT, ContinueWatchingSortMode.SPLIT_UPCOMING -> items.sortedByDescending { item ->
            when (item) {
                is ContinueWatchingItem.InProgress -> item.progress.lastWatched
                is ContinueWatchingItem.NextUp -> item.info.sortTimestamp
            }
        }

        ContinueWatchingSortMode.STREAMING_STYLE -> {
            val (released, unreleased) = items.partition { item ->
                when (item) {
                    is ContinueWatchingItem.InProgress -> true // in-progress is always released
                    is ContinueWatchingItem.NextUp -> item.info.hasAired
                }
            }

            val sortedReleased = released.sortedByDescending { item ->
                when (item) {
                    is ContinueWatchingItem.InProgress -> item.progress.lastWatched
                    is ContinueWatchingItem.NextUp -> if (item.info.isReleaseAlert) item.info.sortTimestamp else item.info.lastWatched
                }
            }

            val sortedUnreleased = unreleased.sortedWith { a, b ->
                val dateA = parseEpisodeReleaseDate(
                    when (a) {
                        is ContinueWatchingItem.InProgress -> null
                        is ContinueWatchingItem.NextUp -> a.info.released
                    }
                )
                val dateB = parseEpisodeReleaseDate(
                    when (b) {
                        is ContinueWatchingItem.InProgress -> null
                        is ContinueWatchingItem.NextUp -> b.info.released
                    }
                )
                when {
                    dateA == null && dateB == null -> 0
                    dateA == null -> 1 // unknown dates go to the end
                    dateB == null -> -1
                    else -> dateA.compareTo(dateB) // ascending: soonest first
                }
            }

            sortedReleased + sortedUnreleased
        }
    }
}

internal fun mergeContinueWatchingItems(
    inProgressItems: List<ContinueWatchingItem.InProgress>,
    nextUpItems: List<ContinueWatchingItem.NextUp>,
    mode: ContinueWatchingSortMode = ContinueWatchingSortMode.DEFAULT,
    siblingsMap: Map<String, Set<String>> = emptyMap()
): List<ContinueWatchingItem> {
    val combined = inProgressItems + nextUpItems
    val deduplicated = deduplicateContinueWatchingItems(combined, siblingsMap)
    return sortContinueWatchingItems(deduplicated, mode)
}

/**
 * Splits items into (mainRow, upcomingRow) for [ContinueWatchingSortMode.SPLIT_UPCOMING].
 * Upcoming items are unaired NextUp episodes; everything else stays in the main row.
 * For other modes, all items go into mainRow and upcomingRow is empty.
 */
internal fun splitUpcomingItems(
    items: List<ContinueWatchingItem>,
    mode: ContinueWatchingSortMode,
    separateNextUpRow: Boolean = false,
    siblingsMap: Map<String, Set<String>> = emptyMap()
): Pair<List<ContinueWatchingItem>, List<ContinueWatchingItem>> {
    val dedupedItems = deduplicateContinueWatchingItems(items, siblingsMap)
    if (separateNextUpRow) {
        val (nextUpRowItems, mainRowItems) = dedupedItems.partition { item ->
            when (item) {
                is ContinueWatchingItem.NextUp -> item.info.isReleaseAlert || (mode == ContinueWatchingSortMode.SPLIT_UPCOMING && !item.info.hasAired)
                is ContinueWatchingItem.InProgress -> false
            }
        }
        val sortedNextUp = deduplicateContinueWatchingItems(nextUpRowItems, siblingsMap).sortedWith { a, b ->
            val infoA = (a as? ContinueWatchingItem.NextUp)?.info
            val infoB = (b as? ContinueWatchingItem.NextUp)?.info
            val timeA = infoA?.releaseTimestamp ?: parseEpisodeReleaseInstant(infoA?.released)?.toEpochMilli() ?: infoA?.lastWatched ?: 0L
            val timeB = infoB?.releaseTimestamp ?: parseEpisodeReleaseInstant(infoB?.released)?.toEpochMilli() ?: infoB?.lastWatched ?: 0L
            timeB.compareTo(timeA)
        }
        val sortedMain = deduplicateContinueWatchingItems(mainRowItems, siblingsMap)
        return sortedMain to sortedNextUp
    }

    if (mode != ContinueWatchingSortMode.SPLIT_UPCOMING) {
        return dedupedItems to emptyList()
    }
    val (upcoming, main) = dedupedItems.partition { item ->
        item is ContinueWatchingItem.NextUp && !item.info.hasAired
    }
    // Sort upcoming by release date ascending (soonest first)
    val sortedUpcoming = deduplicateContinueWatchingItems(upcoming, siblingsMap).sortedWith { a, b ->
        val dateA = parseEpisodeReleaseDate(
            (a as? ContinueWatchingItem.NextUp)?.info?.released
        )
        val dateB = parseEpisodeReleaseDate(
            (b as? ContinueWatchingItem.NextUp)?.info?.released
        )
        when {
            dateA == null && dateB == null -> 0
            dateA == null -> 1
            dateB == null -> -1
            else -> dateA.compareTo(dateB)
        }
    }
    return deduplicateContinueWatchingItems(main, siblingsMap) to sortedUpcoming
}

private suspend fun HomeViewModel.buildNextUpItem(
    progress: WatchProgress,
    showUnairedNextUp: Boolean,
    watchedEpisodeCount: Int = 2,
    isInLibraryOrWatchlist: Boolean = false,
    watchedEpisodes: Set<Pair<Int, Int>> = emptySet(),
    watchedEpisodeTimestamps: Map<Pair<Int, Int>, Long> = emptyMap(),
    allowRewatch: Boolean = false,
    watchedItems: List<com.nuvio.tv.domain.model.WatchedItem> = emptyList(),
    allProgressItems: List<WatchProgress> = emptyList(),
    nextUpFromFurthestEpisode: Boolean = true,
    hasActiveProgress: Boolean = true,
    debug: CwDebugSession? = null
): ContinueWatchingItem.NextUp? {
    debug?.recordNextUpAttempt(progress)
    if (shouldTraceNextUpSeries(progress)) {
        logNextUpDecision(
            "build-start ${progress.toNextUpTraceString()} showUnaired=$showUnairedNextUp allowRewatch=$allowRewatch"
        )
    }
    var effectiveProgress = progress
    var effectiveAllowRewatch = allowRewatch
    // Badge membership is not metadata freshness: an unwatched next episode
    // clears the badge, but must not turn every positive cache hit into a fetch.
    // Clock/deadline invalidation is owned by invalidateDueContinueWatchingMetadata.
    var nextUp = findNextUpEpisodeFromMetaSeed(
        progress = effectiveProgress,
        showUnairedNextUp = showUnairedNextUp,
        watchedEpisodes = watchedEpisodes,
        watchedEpisodeTimestamps = watchedEpisodeTimestamps,
        allowRewatch = effectiveAllowRewatch,
        hasActiveProgress = hasActiveProgress,
        debug = debug
    )
    if (nextUp == null) {
        // Populate badge episode cache from meta that was already resolved by
        // findNextUpEpisodeFromMetaSeed — avoids duplicate meta fetch in badge pipeline.
        val cachedMeta = synchronized(cwMetaCache) {
            cwMetaCache["${progress.contentType}:${progress.contentId}"]
                ?: cwMetaCache["series:${progress.contentId}"]
                ?: cwMetaCache["tv:${progress.contentId}"]
        }
        if (cachedMeta != null) {
            cwForcedNextUpRefreshIds.remove(progress.contentId)
            val episodes = cachedMeta.watchableEpisodes()
                .mapNotNull { v -> v.season?.let { s -> v.episode?.let { e -> s to e } } }
                .toSet()
            val cacheKey = "series:${progress.contentId}"
            synchronized(cwBadgeEpisodeCache) {
                if (!cwBadgeEpisodeCache.containsKey(cacheKey)) {
                    cwBadgeEpisodeCache[cacheKey] = episodes
                }
            }
            cachedMeta.earliestRevalidationMs()?.let { ms ->
                cwBadgeNextSeasonMs[progress.contentId] = ms
            }
            // Meta confirmed no unwatched episode exists after this furthest seed —
            // the series is caught up / fully watched. Check if the user is actively
            // rewatching an earlier episode more recently than this seed (even before
            // fullyWatchedSeriesIds has been persisted on a fresh install).
            if (!effectiveAllowRewatch) {
                val rewatchSeed = resolveRewatchNextUpSeed(
                    currentSeed = progress,
                    watchedItems = watchedItems,
                    progressItems = allProgressItems,
                    siblingsMap = cwLastShowIdSiblings,
                    isFullyWatched = true,
                    nextUpFromFurthestEpisode = nextUpFromFurthestEpisode
                )
                if (rewatchSeed != null) {
                    val rewatchNextUp = findNextUpEpisodeFromMetaSeed(
                        progress = rewatchSeed,
                        showUnairedNextUp = showUnairedNextUp,
                        watchedEpisodes = watchedEpisodes,
                        watchedEpisodeTimestamps = watchedEpisodeTimestamps,
                        allowRewatch = true,
                        hasActiveProgress = hasActiveProgress,
                        debug = debug
                    )
                    if (rewatchNextUp != null) {
                        effectiveProgress = rewatchSeed
                        effectiveAllowRewatch = true
                        nextUp = rewatchNextUp
                    }
                }
            }
        }
        if (nextUp == null) {
            // Only mark as fully watched if meta was actually resolved (i.e. we
            // confirmed there is no next episode). When meta is unavailable
            // (network error, addon timeout) we must NOT treat the series as
            // fully watched — that would incorrectly remove it from Continue
            // Watching. The cached CW snapshot will keep it visible until the
            // next successful meta resolution.
            if (cachedMeta != null) {
                val airStatus = resolveSeriesAirStatus(cachedMeta.releaseInfo, cachedMeta.status)
                val nextAirMs = resolveNextAirTimestamp(cachedMeta, progress) ?: cwBadgeNextSeasonMs[progress.contentId]
                fullyWatchedSeriesIds.updateWithValidation(
                    ids = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value + progress.contentId,
                    validatedIds = setOf(progress.contentId),
                    seriesStates = mapOf(
                        progress.contentId to SeriesValidationInput(
                            status = airStatus,
                            nextAirTimestampMs = nextAirMs
                        )
                    )
                )
            }
            cwEnrichedNextUpOverlay.remove(progress.contentId)
            return null
        }
    }
    val resolvedNextUp = nextUp
    val seedMeta = resolveMetaForProgress(effectiveProgress, cwMetaCache, debug)
    cwForcedNextUpRefreshIds.remove(effectiveProgress.contentId)
    if (seedMeta != null) {
        val episodes = seedMeta.watchableEpisodes()
            .mapNotNull { v -> v.season?.let { s -> v.episode?.let { e -> s to e } } }
            .toSet()
        val cacheKey = "series:${effectiveProgress.contentId}"
        synchronized(cwBadgeEpisodeCache) {
            if (!cwBadgeEpisodeCache.containsKey(cacheKey)) {
                cwBadgeEpisodeCache[cacheKey] = episodes
            }
        }
        seedMeta.earliestRevalidationMs()?.let { ms ->
            cwBadgeNextSeasonMs[effectiveProgress.contentId] = ms
        }
    }
    if (resolvedNextUp.hasAired && !effectiveAllowRewatch) {
        clearStaleFullyWatchedForAiredNextUp(
            contentId = effectiveProgress.contentId,
            nextSeason = resolvedNextUp.season,
            nextEpisode = resolvedNextUp.episode
        )
    }

    val name = effectiveProgress.name.trim().takeIf { it.isNotEmpty() }
        ?: seedMeta?.name
        ?: effectiveProgress.contentId
    val releaseState = resolveNextUpReleaseState(
        seedProgress = effectiveProgress,
        nextSeason = resolvedNextUp.season,
        nextReleased = resolvedNextUp.released,
        hasAired = resolvedNextUp.hasAired,
        watchedEpisodeCount = watchedEpisodeCount,
        isInLibraryOrWatchlist = isInLibraryOrWatchlist
    )
    val airStatus = resolveSeriesAirStatus(seedMeta?.releaseInfo, seedMeta?.status)
    if (airStatus != SeriesAirStatus.UNKNOWN) {
        fullyWatchedSeriesIds.recordSeriesAirState(
            contentId = effectiveProgress.contentId,
            status = airStatus,
            nextAirTimestampMs = releaseState.releaseTimestamp
        )
        val seedSiblings = cwLastShowIdSiblings[effectiveProgress.contentId].orEmpty()
        val seedImdb = seedSiblings.firstOrNull { it.startsWith("tt") && it != "__ambiguous__" }
            ?: extractImdbIdFromVideoId(effectiveProgress.videoId)
        if (seedImdb != null && seedImdb != effectiveProgress.contentId) {
            fullyWatchedSeriesIds.recordSeriesAirState(
                contentId = seedImdb,
                status = airStatus,
                nextAirTimestampMs = releaseState.releaseTimestamp
            )
        }
    }
    val nextUpVideo = seedMeta?.videos?.firstOrNull {
        it.season == resolvedNextUp.season && it.episode == resolvedNextUp.episode
    }
    val info = NextUpInfo(
        contentId = effectiveProgress.contentId,
        contentType = effectiveProgress.contentType,
        name = name,
        poster = effectiveProgress.poster.normalizeImageUrl() ?: seedMeta?.poster.normalizeImageUrl(),
        backdrop = effectiveProgress.backdrop.normalizeImageUrl() ?: seedMeta?.backdropUrl.normalizeImageUrl(),
        logo = effectiveProgress.logo.normalizeImageUrl() ?: seedMeta?.logo.normalizeImageUrl(),
        videoId = resolvedNextUp.videoId,
        season = resolvedNextUp.season,
        episode = resolvedNextUp.episode,
        episodeTitle = resolvedNextUp.episodeTitle ?: nextUpVideo?.title,
        episodeDescription = nextUpVideo?.overview,
        thumbnail = nextUpVideo?.thumbnail.normalizeImageUrl(),
        released = resolvedNextUp.released,
        hasAired = resolvedNextUp.hasAired,
        airDateLabel = resolvedNextUp.airDateLabel,
        lastWatched = resolvedNextUp.lastWatched,
        imdbRating = seedMeta?.imdbRating,
        genres = seedMeta?.genres ?: emptyList(),
        releaseInfo = seedMeta?.releaseInfo,
        sortTimestamp = releaseState.sortTimestamp,
        releaseTimestamp = releaseState.releaseTimestamp,
        isReleaseAlert = releaseState.isReleaseAlert,
        isNewSeasonRelease = releaseState.isNewSeasonRelease,
        seedSeason = effectiveProgress.season,
        seedEpisode = effectiveProgress.episode,
        contentLanguage = normalizeLanguageCode(seedMeta?.language) ?: countryToLanguageCode(seedMeta?.country),
        watchedEpisodeCount = watchedEpisodeCount,
        isInLibrary = isInLibraryOrWatchlist
    )
    logNextUpDecision(
        "built contentId=${effectiveProgress.contentId} name=${effectiveProgress.name} next=${resolvedNextUp.season}x${resolvedNextUp.episode} " +
            "videoId=${resolvedNextUp.videoId} lastWatched=${resolvedNextUp.lastWatched} rewatch=$effectiveAllowRewatch"
    )
    val imdbFromVideo = extractImdbIdFromVideoId(resolvedNextUp.videoId)
    if (imdbFromVideo != null && imdbFromVideo != effectiveProgress.contentId) {
        val current = cwLastShowIdSiblings
        if (imdbFromVideo !in (current[effectiveProgress.contentId] ?: emptySet())) {
            val updated = current.toMutableMap()
            val s1 = (updated[effectiveProgress.contentId] ?: emptySet()) + imdbFromVideo
            val s2 = (updated[imdbFromVideo] ?: emptySet()) + effectiveProgress.contentId
            updated[effectiveProgress.contentId] = s1
            updated[imdbFromVideo] = s2
            cwLastShowIdSiblings = updated
        }
    }
    cwEnrichedNextUpOverlay[effectiveProgress.contentId] = info
    return ContinueWatchingItem.NextUp(info)
}

private suspend fun HomeViewModel.enrichInProgressItem(
    item: ContinueWatchingItem.InProgress,
    metaCache: MutableMap<String, CwMetaSummary?>,
    debug: CwDebugSession? = null
): ContinueWatchingItem.InProgress = coroutineScope {
    val shouldEnrichTmdb = currentTmdbSettings.enabled && currentTmdbSettings.enrichContinueWatching

    // Start TMDB ID resolve early (cache hit = instant, cache miss = network)
    val tmdbIdDeferred = if (shouldEnrichTmdb) {
        async(Dispatchers.IO) {
            val cacheKey = "${item.progress.contentType}:${item.progress.contentId}"
            synchronized(cwTmdbIdCache) { cwTmdbIdCache[cacheKey] }
                ?: runCatching { tmdbService.ensureTmdbId(item.progress.contentId, item.progress.contentType) }.getOrNull()
        }
    } else null

    val meta = resolveMetaForProgress(item.progress, metaCache, debug)
    if (meta == null) {
        return@coroutineScope item
    }
    val video = resolveVideoForProgress(item.progress, meta)
    val genres = meta.genres.take(3)
    val releaseInfo = meta.releaseInfo?.takeIf { it.isNotBlank() }
    val tmdbData = if (shouldEnrichTmdb) {
        // Use early-resolved TMDB ID if available, otherwise fall back to full resolve
        val earlyTmdbId = tmdbIdDeferred?.await()
        if (earlyTmdbId != null) {
            // Cache the early result
            val cacheKey = "${item.progress.contentType}:${item.progress.contentId}"
            synchronized(cwTmdbIdCache) { cwTmdbIdCache[cacheKey] = earlyTmdbId }
        }
        resolveContinueWatchingTmdbData(
            progress = item.progress,
            meta = meta,
            season = item.progress.season ?: 1,
            episode = item.progress.episode ?: 1,
            debug = debug
        )
    } else null
    val imdbRating = tmdbData?.rating?.toFloat() ?: meta.imdbRating
    val settings = currentTmdbSettings
    item.copy(
        progress = item.progress.copy(
            videoId = if (item.progress.source != WatchProgress.SOURCE_LOCAL && video != null) {
                video.id.takeIf { it.isNotBlank() } ?: item.progress.videoId
            } else {
                item.progress.videoId
            },
            name = if (settings.useBasicInfo) tmdbData?.name ?: meta.name else meta.name,
            poster = item.progress.poster ?: meta.poster.normalizeImageUrl() ?: if (settings.useArtwork) tmdbData?.poster.normalizeImageUrl() else null,
            backdrop = if (settings.useArtwork) tmdbData?.backdrop.normalizeImageUrl() ?: meta.backdropUrl.normalizeImageUrl() ?: item.progress.backdrop else meta.backdropUrl.normalizeImageUrl() ?: item.progress.backdrop,
            logo = if (settings.useArtwork) tmdbData?.logo.normalizeImageUrl() ?: meta.logo.normalizeImageUrl() ?: item.progress.logo else meta.logo.normalizeImageUrl() ?: item.progress.logo,
            episodeTitle = if (settings.useEpisodes) tmdbData?.episodeTitle
                ?: video?.title?.takeIf { it.isNotBlank() }
                ?: item.progress.episodeTitle
            else video?.title?.takeIf { it.isNotBlank() } ?: item.progress.episodeTitle
        ),
        episodeDescription = if (settings.useEpisodes) tmdbData?.overview
            ?: video?.overview?.takeIf { it.isNotBlank() }
            ?: meta.description?.takeIf { it.isNotBlank() }
            ?: item.episodeDescription
        else video?.overview?.takeIf { it.isNotBlank() }
            ?: meta.description?.takeIf { it.isNotBlank() }
            ?: item.episodeDescription,
        episodeThumbnail = if (settings.useEpisodes) tmdbData?.thumbnail ?: video?.thumbnail.normalizeImageUrl() ?: item.episodeThumbnail else video?.thumbnail.normalizeImageUrl() ?: item.episodeThumbnail,
        episodeImdbRating = if (settings.useBasicInfo) imdbRating else meta.imdbRating,
        genres = genres,
        releaseInfo = releaseInfo,
        contentLanguage = tmdbData?.contentLanguage
            ?: normalizeLanguageCode(meta.language)
            ?: countryToLanguageCode(meta.country)
            ?: item.contentLanguage
    )
}

private suspend fun HomeViewModel.enrichNextUpItem(
    item: ContinueWatchingItem.NextUp,
    metaCache: MutableMap<String, CwMetaSummary?>,
    debug: CwDebugSession? = null
): ContinueWatchingItem.NextUp = coroutineScope {
    val progressSeed = item.info.toProgressSeed()
    val shouldEnrichTmdb = currentTmdbSettings.enabled && currentTmdbSettings.enrichContinueWatching

    // Start TMDB ID resolve early (cache hit = instant, cache miss = network)
    val tmdbIdDeferred = if (shouldEnrichTmdb) {
        async(Dispatchers.IO) {
            val cacheKey = "${progressSeed.contentType}:${progressSeed.contentId}"
            synchronized(cwTmdbIdCache) { cwTmdbIdCache[cacheKey] }
                ?: runCatching { tmdbService.ensureTmdbId(progressSeed.contentId, progressSeed.contentType) }.getOrNull()
        }
    } else null

    val meta = resolveMetaForProgress(progressSeed, metaCache, debug) ?: return@coroutineScope item
    // Enrichment decorates the selected episode; it must not undo dismissal-aware selection.
    val video = meta.videos.firstOrNull { it.season == item.info.season && it.episode == item.info.episode }

    val tmdbData = if (shouldEnrichTmdb) {
        val earlyTmdbId = tmdbIdDeferred?.await()
        if (earlyTmdbId != null) {
            val cacheKey = "${progressSeed.contentType}:${progressSeed.contentId}"
            synchronized(cwTmdbIdCache) { cwTmdbIdCache[cacheKey] = earlyTmdbId }
        }
        resolveContinueWatchingTmdbData(
            progress = progressSeed,
            meta = meta,
            season = video?.season ?: item.info.season,
            episode = video?.episode ?: item.info.episode,
            debug = debug
        )
    } else {
        null
    }
    val targetSeason = video?.season ?: item.info.season
    val targetEpisode = video?.episode ?: item.info.episode
    val simklReleased = lookupSimklEpisodeRelease(item.info.contentId, targetSeason, targetEpisode)
    val reconciledAddonReleased = reconcileEpisodeReleaseTimestamp(
        addonReleased = video?.released ?: item.info.released,
        simklReleased = simklReleased
    )
    val released = selectEpisodeReleaseValue(
        addonReleased = reconciledAddonReleased,
        tmdbAirDate = tmdbData?.airDate,
        useTmdbReleaseDates = currentTmdbSettings.useReleaseDates
    )
    val releaseDate = parseEpisodeReleaseDate(released)
    val todayLocal = LocalDate.now(ZoneId.systemDefault())
    val hasAired = hasEpisodeAired(released, fallback = item.info.hasAired)
    val releaseState = resolveNextUpReleaseState(
        seedProgress = progressSeed,
        nextSeason = video?.season ?: item.info.season,
        nextReleased = released,
        hasAired = hasAired,
        watchedEpisodeCount = item.info.watchedEpisodeCount,
        isInLibraryOrWatchlist = item.info.isInLibrary
    )

    val settings = currentTmdbSettings
    val enrichedInfo = item.info.copy(
        name = if (settings.useBasicInfo) tmdbData?.name ?: meta.name else meta.name,
        poster = item.info.poster ?: meta.poster.normalizeImageUrl() ?: if (settings.useArtwork) tmdbData?.poster else null,
        backdrop = if (settings.useArtwork) tmdbData?.backdrop ?: meta.backdropUrl.normalizeImageUrl() ?: item.info.backdrop else meta.backdropUrl.normalizeImageUrl() ?: item.info.backdrop,
        logo = if (settings.useArtwork) tmdbData?.logo ?: meta.logo.normalizeImageUrl() ?: item.info.logo else meta.logo.normalizeImageUrl() ?: item.info.logo,
        season = video?.season ?: item.info.season,
        episode = video?.episode ?: item.info.episode,
        videoId = video?.id?.takeIf { it.isNotBlank() } ?: item.info.videoId,
        episodeTitle = if (settings.useEpisodes) tmdbData?.episodeTitle
            ?: video?.title?.takeIf { it.isNotBlank() }
            ?: item.info.episodeTitle
        else video?.title?.takeIf { it.isNotBlank() } ?: item.info.episodeTitle,
        episodeDescription = if (settings.useEpisodes) tmdbData?.overview
            ?: video?.overview?.takeIf { it.isNotBlank() }
            ?: item.info.episodeDescription
        else video?.overview?.takeIf { it.isNotBlank() } ?: item.info.episodeDescription,
        thumbnail = if (settings.useEpisodes) tmdbData?.thumbnail ?: video?.thumbnail.normalizeImageUrl() ?: item.info.thumbnail else video?.thumbnail.normalizeImageUrl() ?: item.info.thumbnail,
        released = released,
        hasAired = hasAired,
        airDateLabel = if (hasAired || releaseDate == null) null else formatEpisodeAirDateLabel(releaseDate),
        imdbRating = meta.imdbRating ?: (if (settings.useBasicInfo) tmdbData?.rating?.toFloat()?.takeIf { it > 0f } else null) ?: item.info.imdbRating,
        tmdbRating = tmdbData?.rating?.toFloat()?.takeIf { it > 0f } ?: item.info.tmdbRating,
        genres = meta.genres.take(3).ifEmpty { item.info.genres },
        releaseInfo = meta.releaseInfo?.takeIf { it.isNotBlank() } ?: item.info.releaseInfo,
        sortTimestamp = releaseState.sortTimestamp,
        releaseTimestamp = releaseState.releaseTimestamp,
        isReleaseAlert = releaseState.isReleaseAlert,
        isNewSeasonRelease = releaseState.isNewSeasonRelease,
        contentLanguage = tmdbData?.contentLanguage
            ?: normalizeLanguageCode(meta.language)
            ?: countryToLanguageCode(meta.country)
            ?: item.info.contentLanguage
    )
    if (shouldTraceNextUpSeries(progressSeed)) {
        logNextUpDecision(
            "enrich-result contentId=${item.info.contentId} seed=${item.info.seedSeason}x${item.info.seedEpisode} " +
                "initial=${item.info.season}x${item.info.episode} final=${enrichedInfo.season}x${enrichedInfo.episode} " +
                "released=${enrichedInfo.released} hasAired=${enrichedInfo.hasAired} title=${enrichedInfo.episodeTitle}"
        )
    }
    item.copy(info = enrichedInfo)
}

private suspend fun HomeViewModel.findNextUpEpisodeFromMetaSeed(
    progress: WatchProgress,
    showUnairedNextUp: Boolean,
    watchedEpisodes: Set<Pair<Int, Int>> = emptySet(),
    watchedEpisodeTimestamps: Map<Pair<Int, Int>, Long> = emptyMap(),
    allowRewatch: Boolean = false,
    hasActiveProgress: Boolean = true,
    debug: CwDebugSession? = null
): NextUpResolution? {
    val startedAtMs = SystemClock.elapsedRealtime()
    val cacheKey = buildNextUpSeedCacheKey(progress, showUnairedNextUp, allowRewatch)
    val dismissedKeys = traktSettingsDataStore.dismissedNextUpKeys.first()
    synchronized(cwNextUpResolutionCache) {
        if (cwNextUpResolutionCache.containsKey(cacheKey)) {
            val cached = cwNextUpResolutionCache[cacheKey]
            if (cached != null) {
                val cachedAlreadyWatchedInCurrentPass = if (allowRewatch) {
                    val watchedAt = watchedEpisodeTimestamps[cached.season to cached.episode]
                    watchedAt != null && watchedAt >= progress.lastWatched
                } else {
                    watchedEpisodes.isNotEmpty() && (cached.season to cached.episode) in watchedEpisodes
                }
                if (cachedAlreadyWatchedInCurrentPass) {
                    cwNextUpResolutionCache.remove(cacheKey)
                } else {
                    debug?.recordNextUpCacheHit(
                        progress = progress,
                        resolved = true,
                        showUnairedNextUp = showUnairedNextUp
                    )
                    // Recompute hasAired from the release date (reconciled with Simkl air times)
                    // so a resolution cached while the episode was still unaired or carrying
                    // Cinemeta's synthetic T20:00:00Z timestamp updates immediately.
                    val simklReleased = lookupSimklEpisodeRelease(progress.contentId, cached.season, cached.episode)
                    val effectiveReleased = reconcileEpisodeReleaseTimestamp(cached.released, simklReleased)
                    val freshHasAired = hasEpisodeAired(effectiveReleased, fallback = cached.hasAired)
                    val releaseAlert = resolveNextUpReleaseState(progress, cached.season, effectiveReleased, freshHasAired).isReleaseAlert
                    if (!isContinueWatchingNextUpDismissed(progress.contentId, cached.season, cached.episode,
                            releaseAlert, dismissedKeys, hasActiveProgress)) {
                        if (freshHasAired == cached.hasAired && effectiveReleased == cached.released) return cached
                        val refreshed = cached.copy(
                            released = effectiveReleased,
                            hasAired = freshHasAired,
                            airDateLabel = if (freshHasAired) {
                                null
                            } else {
                                cached.airDateLabel
                                    ?: effectiveReleased?.let(::parseEpisodeReleaseDate)?.let(::formatEpisodeAirDateLabel)
                            }
                        )
                        cwNextUpResolutionCache[cacheKey] = refreshed
                        return refreshed
                    }
                    cwNextUpResolutionCache.remove(cacheKey)
                    cwNextUpNegativeCacheTimestamps.remove(cacheKey)
                }
            }
            // Negative cache entry — check TTL & air schedule
            val negativeCachedAt = cwNextUpNegativeCacheTimestamps[cacheKey]
            val shouldInvalidateNegative = run {
                val nextAir = fullyWatchedSeriesIds.getNextAirTimestamp(progress.contentId)
                val isStale = fullyWatchedSeriesIds.filterStaleIds(setOf(progress.contentId)).isNotEmpty()
                val hasPersistedBoost = computePersistedNextAirBoost(
                    contentId = progress.contentId,
                    videoId = progress.videoId,
                    lastWatched = progress.lastWatched,
                    stateHolder = fullyWatchedSeriesIds,
                    siblings = cwLastShowIdSiblings[progress.contentId].orEmpty()
                ) != null
                (nextAir != null && nextAir <= System.currentTimeMillis()) || isStale || hasPersistedBoost
            }
            if (!shouldInvalidateNegative && negativeCachedAt != null &&
                SystemClock.elapsedRealtime() - negativeCachedAt < CW_META_NEGATIVE_CACHE_TTL_MS
            ) {
                debug?.recordNextUpCacheHit(
                    progress = progress,
                    resolved = false,
                    showUnairedNextUp = showUnairedNextUp
                )
                return null
            }
            // TTL expired or new air date arrived — retry
            cwNextUpResolutionCache.remove(cacheKey)
            cwNextUpNegativeCacheTimestamps.remove(cacheKey)
        }
    }
    val contentId = progress.contentId
    val season = progress.season
    val episode = progress.episode
    if (season == null || episode == null || season == 0) {
        debug?.recordNextUpResult(
            progress = progress,
            reason = "missing-seed-season-episode",
            elapsedMs = SystemClock.elapsedRealtime() - startedAtMs,
            resolved = false
        )
        logNextUpDecision(
            "drop contentId=$contentId name=${progress.name} reason=missing-seed-season-episode " +
                "seed=${progress.season}x${progress.episode}"
        )
        synchronized(cwNextUpResolutionCache) {
            cwNextUpResolutionCache[cacheKey] = null
            cwNextUpNegativeCacheTimestamps[cacheKey] = SystemClock.elapsedRealtime()
        }
        return null
    }

    val meta = resolveMetaForProgress(progress, cwMetaCache, debug) ?: run {
        debug?.recordNextUpResult(
            progress = progress,
            reason = "no-meta-for-seed",
            elapsedMs = SystemClock.elapsedRealtime() - startedAtMs,
            resolved = false
        )
        logNextUpDecision("drop contentId=$contentId name=${progress.name} reason=no-meta-for-seed")
        synchronized(cwNextUpResolutionCache) {
            cwNextUpResolutionCache[cacheKey] = null
            cwNextUpNegativeCacheTimestamps[cacheKey] = SystemClock.elapsedRealtime()
        }
        return null
    }
    var currentMeta = meta
    var nextVideo = resolveNextUpVideoFromMeta(progress, currentMeta, showUnairedNextUp, dismissedKeys, watchedEpisodes, watchedEpisodeTimestamps, allowRewatch, hasActiveProgress)
    val currentAirStatus = resolveSeriesAirStatus(currentMeta.releaseInfo, currentMeta.status)
    val isConcludedSeriesWithEpisodes = currentMeta.videos.isNotEmpty() &&
        (currentAirStatus == SeriesAirStatus.ENDED || currentAirStatus == SeriesAirStatus.CANCELED)
    if (nextVideo == null && isSeriesTypeCW(progress.contentType) && !isConcludedSeriesWithEpisodes) {
        val supplemented = withTimeoutOrNull(4000L) {
            try {
                val lookupId = currentMeta.id.takeIf { it.startsWith("tt") }
                    ?: cwLastShowIdSiblings[progress.contentId]?.firstOrNull { it.startsWith("tt") && it != "__ambiguous__" }
                    ?: extractImdbIdFromVideoId(progress.videoId)
                    ?: progress.contentId

                val primary = (metaRepository.getMetaFromPrimaryAddon(
                    type = progress.contentType,
                    id = lookupId
                ).firstOrNull { it !is NetworkResult.Loading } as? NetworkResult.Success<Meta>)?.data
                    ?: (metaRepository.getMetaFromPrimaryAddon(
                        type = progress.contentType,
                        id = progress.contentId
                    ).firstOrNull { it !is NetworkResult.Loading } as? NetworkResult.Success<Meta>)?.data
                    ?: return@withTimeoutOrNull null

                val resolvedTmdbId = resolveTmdbIdForNextUp(progress, currentMeta, debug)
                val candidateIds = buildList {
                    add(progress.contentId)
                    if (progress.contentId.startsWith("tmdb:")) {
                        add(progress.contentId.substringAfter(':'))
                    }
                    resolvedTmdbId?.let { tmdbId ->
                        add("tmdb:$tmdbId")
                        add(tmdbId)
                    }
                    primary.imdbId?.takeIf { it.isNotBlank() }?.let { add(it) }
                    if (currentMeta.id.startsWith("tt")) {
                        add(currentMeta.id)
                    }
                }.distinct()

                val candidateAddons = candidateIds.flatMap { candidateId ->
                    metaRepository.getCandidateMetaAddons(
                        type = progress.contentType,
                        id = candidateId
                    ).map { (addon, candidateType) -> Triple(addon, candidateType, candidateId) }
                }.distinctBy { (addon, _, candidateId) -> "${addon.baseUrl}:$candidateId" }

                val others = coroutineScope {
                    candidateAddons
                        .sortedBy { it.first.baseUrl }
                        .map { (addon, candidateType, candidateId) ->
                            async {
                                withTimeoutOrNull(3000L) {
                                    try {
                                        val res = (metaRepository.getMeta(
                                            addonBaseUrl = addon.baseUrl,
                                            type = candidateType,
                                            id = candidateId
                                        ).firstOrNull { it !is NetworkResult.Loading } as? NetworkResult.Success<Meta>)?.data
                                        res?.let {
                                            com.nuvio.tv.domain.model.canonicalizeResolvedTmdbAlias(
                                                primary, it, candidateId, resolvedTmdbId
                                            )
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        null
                                    }
                                }
                            }
                        }
                        .awaitAll()
                        .filterNotNull()
                }

                applySimklAirTimes(
                    com.nuvio.tv.domain.model.MetaMerger.mergeAll(primary, others).toCwSummary(),
                    progress.contentId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }

        if (supplemented != null && supplemented.videos.size > currentMeta.videos.size) {
            currentMeta = supplemented
            synchronized(cwMetaCache) {
                cwMetaCache["${progress.contentType}:${progress.contentId}"] = supplemented
            }
            runCatching {
                val keys = buildList {
                    add(progress.contentId)
                    if (supplemented.id.isNotBlank()) add(supplemented.id)
                }.distinct()
                cwEnrichmentCache.putMetaSummary(keys, supplemented.toCachedEntry())
            }
            nextVideo = resolveNextUpVideoFromMeta(progress, currentMeta, showUnairedNextUp, dismissedKeys, watchedEpisodes, watchedEpisodeTimestamps, allowRewatch, hasActiveProgress)
        }
    }
    if (nextVideo == null &&
        isSeriesTypeCW(progress.contentType) &&
        !isConcludedSeriesWithEpisodes &&
        currentTmdbSettings.enabled
    ) {
        val tmdbId = resolveTmdbIdForNextUp(progress, currentMeta, debug)
        if (tmdbId != null) {
            val currentSeason = progress.season ?: 1
            val seasonsToFetch = listOf(currentSeason, currentSeason + 1)
                .filter { it > 0 }
                .distinct()
            val fetchedEpisodes = runCatching {
                tmdbMetadataService.fetchEpisodeEnrichment(
                    tmdbId = tmdbId,
                    seasonNumbers = seasonsToFetch,
                    language = currentTmdbSettings.language
                )
            }.getOrNull().orEmpty()

            if (fetchedEpisodes.isNotEmpty()) {
                val existingKeys = currentMeta.videos
                    .asSequence()
                    .mapNotNull { video ->
                        val s = video.season
                        val e = video.episode
                        if (s != null && e != null) s to e else null
                    }
                    .toHashSet()

                val newVideos = fetchedEpisodes.mapNotNull { (pair, ep) ->
                    val (s, e) = pair
                    if (s <= 0 || e <= 0 || !existingKeys.add(s to e)) return@mapNotNull null
                    val rawAirDate = ep.airDate?.trim()?.takeIf { it.isNotEmpty() }
                    // Filter out unannounced/unreleased future season episodes that have no air date
                    if (s > currentSeason && rawAirDate == null) return@mapNotNull null

                    CwVideoSummary(
                        id = "${currentMeta.id}:$s:$e",
                        title = ep.title?.takeIf { it.isNotBlank() } ?: "Episode $e",
                        released = rawAirDate,
                        thumbnail = ep.thumbnail,
                        season = s,
                        episode = e,
                        overview = ep.overview ?: "",
                        available = true
                    )
                }

                if (newVideos.isNotEmpty()) {
                    val updatedMeta = applySimklAirTimes(
                        currentMeta.copy(videos = currentMeta.videos + newVideos),
                        progress.contentId
                    )
                    currentMeta = updatedMeta
                    synchronized(cwMetaCache) {
                        cwMetaCache["${progress.contentType}:${progress.contentId}"] = updatedMeta
                    }
                    runCatching {
                        val keys = buildList {
                            add(progress.contentId)
                            if (updatedMeta.id.isNotBlank()) add(updatedMeta.id)
                        }.distinct()
                        cwEnrichmentCache.putMetaSummary(keys, updatedMeta.toCachedEntry())
                    }
                    nextVideo = resolveNextUpVideoFromMeta(progress, updatedMeta, showUnairedNextUp, dismissedKeys, watchedEpisodes, watchedEpisodeTimestamps, allowRewatch, hasActiveProgress)
                }
            }
        }
    }

    if (nextVideo == null) {
        debug?.recordNextUpResult(
            progress = progress,
            reason = "no-next-video-after-seed",
            elapsedMs = SystemClock.elapsedRealtime() - startedAtMs,
            resolved = false
        )
        synchronized(cwNextUpResolutionCache) {
            cwNextUpResolutionCache[cacheKey] = null
            cwNextUpNegativeCacheTimestamps[cacheKey] = SystemClock.elapsedRealtime()
        }
        return null
    }
    if (shouldTraceNextUpSeries(progress)) {
        logNextUpDecision(
            "next-video contentId=$contentId name=${progress.name} seed=${season}x${episode} src=${progress.source} " +
                "showUnaired=$showUnairedNextUp next=${nextVideo.season}x${nextVideo.episode} released=${nextVideo.released} title=${nextVideo.title}"
        )
    }

    val nextSeason = nextVideo.season ?: return null
    val nextEpisode = nextVideo.episode ?: return null
    val rawReleased = reconcileEpisodeReleaseTimestamp(
        addonReleased = nextVideo.released,
        simklReleased = lookupSimklEpisodeRelease(progress.contentId, nextSeason, nextEpisode)
    )
    val computedHasAired = hasEpisodeAired(rawReleased, fallback = true)
    val resolution = NextUpResolution(
        season = nextSeason,
        episode = nextEpisode,
        videoId = nextVideo.id.takeIf { it.isNotBlank() }
            ?: buildLightweightEpisodeVideoId(
                contentId,
                nextSeason,
                nextEpisode
            ),
        episodeTitle = nextVideo.title?.takeIf { it.isNotBlank() },
        released = rawReleased,
        hasAired = computedHasAired,
        airDateLabel = rawReleased?.let(::parseEpisodeReleaseDate)?.let { releaseDate ->
            if (computedHasAired) null
            else formatEpisodeAirDateLabel(releaseDate)
        },
        lastWatched = progress.lastWatched
    )
    debug?.recordNextUpResult(
        progress = progress,
        reason = "resolved",
        elapsedMs = SystemClock.elapsedRealtime() - startedAtMs,
        resolved = true
    )
    synchronized(cwNextUpResolutionCache) {
        cwNextUpResolutionCache[cacheKey] = resolution
    }
    return resolution
}

private fun resolveNextUpVideoFromMeta(
    progress: WatchProgress,
    meta: CwMetaSummary
): CwVideoSummary? = resolveNextUpVideoFromMeta(progress, meta, showUnairedNextUp = true)

internal fun isNextUpEpisodeUnaired(releaseDate: LocalDate?, today: LocalDate): Boolean {
    if (releaseDate == null) return false
    return releaseDate.isAfter(today)
}

internal fun isNextUpEpisodeEligible(
    releaseDate: LocalDate?,
    available: Boolean?,
    isSeasonRollover: Boolean,
    showUnairedNextUp: Boolean,
    today: LocalDate,
    hasAired: Boolean = false
): Boolean {
    if (available == false) return false
    if (hasAired) return true
    if (isSeasonRollover && releaseDate == null) return false
    if (releaseDate == null) return true
    if (!releaseDate.isAfter(today)) return true
    if (!showUnairedNextUp) return false
    if (!isSeasonRollover) return true
    val daysUntil = java.time.temporal.ChronoUnit.DAYS.between(today, releaseDate)
    return daysUntil <= 7
}

private fun resolveNextUpVideoFromMeta(
    progress: WatchProgress,
    meta: CwMetaSummary,
    showUnairedNextUp: Boolean,
    dismissedKeys: Set<String> = emptySet(),
    watchedEpisodes: Set<Pair<Int, Int>> = emptySet(),
    watchedEpisodeTimestamps: Map<Pair<Int, Int>, Long> = emptyMap(),
    allowRewatch: Boolean = false,
    hasActiveProgress: Boolean = true
): CwVideoSummary? {
    val episodes = meta.videos
        .filter { video ->
            val season = video.season
            val episode = video.episode
            season != null && episode != null && season != 0
        }
        .sortedWith(compareBy<CwVideoSummary>({ it.season ?: Int.MAX_VALUE }, { it.episode ?: Int.MAX_VALUE }))

    if (episodes.isEmpty()) return null

    val seedSeason = progress.season
    val seedEpisode = progress.episode
    if (seedSeason == null || seedEpisode == null) return null

    var watchedIndex = episodes.indexOfFirst { it.season == seedSeason && it.episode == seedEpisode }

    // Fallback: if the seed wasn't found by season+episode
    if (watchedIndex < 0) {
        val videoId = progress.videoId.takeIf { it.isNotBlank() }
        if (videoId != null) {
            watchedIndex = episodes.indexOfFirst { it.id == videoId }
        }
        if (watchedIndex < 0) {
            // Index-based fallback: treat the seed as the Nth episode overall
            val addonSeasons = episodes.mapTo(mutableSetOf()) { it.season }
            if (seedSeason == 1 && addonSeasons.size > 1 && seedEpisode > 0) {
                val globalIndex = seedEpisode - 1 // 0-based
                if (globalIndex in episodes.indices) {
                    watchedIndex = globalIndex
                    logNextUpDecision(
                        "remap-index contentId=${progress.contentId} seed=${seedSeason}x${seedEpisode} " +
                            "-> ${episodes[globalIndex].season}x${episodes[globalIndex].episode} (index=$globalIndex)"
                    )
                }
            }
        }
    }

    val todayLocal = LocalDate.now(ZoneId.systemDefault())
    val candidateVideos: List<CwVideoSummary>
    val watchedEpisodeSeason: Int?

    if (watchedIndex >= 0) {
        watchedEpisodeSeason = episodes[watchedIndex].season
        candidateVideos = episodes.drop(watchedIndex + 1)
    } else {
        // Fallback for partial episode lists (e.g. MyTrakt returning only upcoming episodes S4E5..S4E10
        // while the seed was S4E4). Look for episodes strictly greater than the seed.
        candidateVideos = episodes.filter { video ->
            val s = video.season ?: return@filter false
            val e = video.episode ?: return@filter false
            s > seedSeason || (s == seedSeason && e > seedEpisode)
        }
        watchedEpisodeSeason = seedSeason
    }

    if (watchedIndex < 0 && candidateVideos.isEmpty()) {
        logNextUpDecision(
            "drop contentId=${progress.contentId} name=${progress.name} reason=seed-not-found-in-meta seed=${seedSeason}x${seedEpisode}"
        )
        return null
    }

    val unwatchedCandidates = if (watchedEpisodes.isNotEmpty()) {
        if (allowRewatch) {
            candidateVideos.filter { video ->
                val s = video.season ?: return@filter false
                val e = video.episode ?: return@filter false
                val watchedAt = watchedEpisodeTimestamps[s to e]
                watchedAt == null || watchedAt < progress.lastWatched
            }
        } else {
            candidateVideos.filter { video ->
                val s = video.season ?: return@filter false
                val e = video.episode ?: return@filter false
                (s to e) !in watchedEpisodes
            }
        }
    } else {
        candidateVideos
    }

    var skippedByDismissal: Triple<CwVideoSummary, Boolean, Boolean>? = null
    val nextVideo = unwatchedCandidates.firstOrNull { video ->
        val aired = isEpisodeReleaseAired(
            video.released,
            airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
            postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
        ) == true
        val eligible = isNextUpEpisodeEligible(
            parseEpisodeReleaseDate(video.released), video.available,
            video.season != watchedEpisodeSeason, showUnairedNextUp, todayLocal,
            hasAired = aired
        )
        if (!eligible) return@firstOrNull false
        val isReleaseAlert = resolveNextUpReleaseState(
            progress,
            video.season ?: seedSeason,
            video.released,
            aired
        ).isReleaseAlert
        val dismissed = isContinueWatchingNextUpDismissed(
            progress.contentId,
            video.season,
            video.episode,
            isReleaseAlert,
            dismissedKeys,
            hasActiveProgress
        )
        if (dismissed && skippedByDismissal == null) {
            skippedByDismissal = Triple(video, isReleaseAlert, hasActiveProgress)
        }
        !dismissed
    }

    if (nextVideo == null) {
        val skipped = skippedByDismissal
        if (skipped != null) {
            val (video, isReleaseAlert, activeProgress) = skipped
            logNextUpDecision(
                "drop contentId=${progress.contentId} name=${progress.name} reason=dismissed-next-up " +
                    "seed=${seedSeason}x${seedEpisode} next=${video.season}x${video.episode} " +
                    "isReleaseAlert=$isReleaseAlert hasActiveProgress=$activeProgress"
            )
        } else {
            logNextUpDecision(
                "drop contentId=${progress.contentId} name=${progress.name} reason=no-next-video-after-seed seed=${seedSeason}x${seedEpisode} showUnaired=$showUnairedNextUp"
            )
        }
        return null
    }

    return nextVideo
}

private const val CW_META_NEGATIVE_CACHE_TTL_MS = 5 * 60_000L

private suspend fun HomeViewModel.resolveMetaForProgress(
    progress: WatchProgress,
    metaCache: MutableMap<String, CwMetaSummary?>,
    debug: CwDebugSession? = null
): CwMetaSummary? {
    val startedAtMs = SystemClock.elapsedRealtime()
    val cacheKey = "${progress.contentType}:${progress.contentId}"
    synchronized(metaCache) {
        if (metaCache.containsKey(cacheKey)) {
            val cached = metaCache[cacheKey]
            if (cached != null) {
                debug?.recordMetaCacheHit(progress)
                val reconciled = applySimklAirTimes(cached, progress.contentId)
                if (reconciled !== cached) {
                    metaCache[cacheKey] = reconciled
                }
                return reconciled
            }
            val negativeCachedAt = cwMetaNegativeCacheTimestamps[cacheKey]
            if (negativeCachedAt != null &&
                SystemClock.elapsedRealtime() - negativeCachedAt < CW_META_NEGATIVE_CACHE_TTL_MS
            ) {
                debug?.recordMetaCacheHit(progress)
                return null
            }
            metaCache.remove(cacheKey)
            cwMetaNegativeCacheTimestamps.remove(cacheKey)
        }
    }

    val siblings = cwLastShowIdSiblings[progress.contentId].orEmpty()
    val imdbSibling = if (progress.contentId.startsWith("tt")) null
        else siblings.firstOrNull { it.startsWith("tt") && it != "__ambiguous__" }
            ?: extractImdbIdFromVideoId(progress.videoId)
            ?: if (progress.contentId.startsWith("tmdb:")) {
            val numericId = progress.contentId.substringAfter(':').toIntOrNull()
            if (numericId != null) {
                val tmdbCacheKey = "imdb_for_${progress.contentId}"
                val cached = synchronized(cwTmdbIdCache) { cwTmdbIdCache[tmdbCacheKey] }
                if (cached != null) {
                    cached.takeIf { it.isNotEmpty() }
                } else {
                    val resolvedImdb = runCatching { tmdbService.tmdbToImdb(numericId, "tv") }.getOrNull()
                    synchronized(cwTmdbIdCache) {
                        cwTmdbIdCache[tmdbCacheKey] = resolvedImdb ?: ""
                    }
                    resolvedImdb
                }
            } else null
        } else null

    // Prefer IMDb (tt*) IDs first so Cinemeta and meta_summaries_v2 hit on the first attempt
    // instead of wasting round-trips on tmdb:* or bare numeric IDs.
    val idCandidates = buildList {
        imdbSibling?.let { add(it) }
        add(progress.contentId)
        synchronized(cwTmdbIdCache) {
            cwTmdbIdCache["${progress.contentType}:${progress.contentId}"]
        }?.let { tmdbId ->
            add("tmdb:$tmdbId")
        }
        for (sib in siblings) {
            if (sib != "__ambiguous__" && !sib.startsWith("trakt:") && !(progress.contentId.startsWith("tt") && sib.startsWith("tt"))) {
                add(sib)
            }
        }
    }.distinct()

    val typeCandidates = listOf(progress.contentType, "series", "tv").distinct()
    val useAllAddons = externalMetaPrefetchEnabled
    val resolved = run {
        var summary: CwMetaSummary? = null
        var attempts = 0
        // Fast path 1: check in-memory MetaRepository cache across all equivalent IDs
        // (including resolved IMDb sibling) before firing slow network requests.
        outer@ for (type in typeCandidates) {
            for (candidateId in idCandidates) {
                val cachedMeta = metaRepository.getCachedMeta(type = type, id = candidateId)
                if (cachedMeta != null) {
                    debug?.recordMetaCacheHit(progress)
                    summary = cachedMeta.toCwSummary()
                    break@outer
                }
            }
        }
        // Fast path 2: check persistent cross-reboot disk meta summary cache (6h TTL,
        // invalidated on due-airing refresh) so cold-start Next Up converges in milliseconds.
        if (summary == null && progress.contentId !in cwForcedNextUpRefreshIds) {
            val diskEntry = runCatching { cwEnrichmentCache.getMetaSummary(idCandidates) }.getOrNull()
            if (diskEntry != null) {
                debug?.recordMetaCacheHit(progress)
                summary = diskEntry.toCwMetaSummary()
            }
        }
        val resolvedFromNetwork = (summary == null)
        if (summary == null) primaryLoop@ for (type in typeCandidates) {
            for (candidateId in idCandidates) {
                val remainingBudgetMs = CW_META_SEED_BUDGET_MS - (SystemClock.elapsedRealtime() - startedAtMs)
                if (remainingBudgetMs <= 250L) break@primaryLoop
                attempts += 1
                val attemptStartedAtMs = SystemClock.elapsedRealtime()
                val result = withTimeoutOrNull(minOf(CW_META_ATTEMPT_TIMEOUT_MS, remainingBudgetMs)) {
                    if (useAllAddons) {
                        metaRepository.getMetaFromAllAddons(
                            type = type,
                            id = candidateId
                        ).first { it !is NetworkResult.Loading }
                    } else {
                        metaRepository.getMetaFromPrimaryAddon(
                            type = type,
                            id = candidateId
                        ).first { it !is NetworkResult.Loading }
                    }
                }
                val attemptElapsedMs = SystemClock.elapsedRealtime() - attemptStartedAtMs
                if (result == null) {
                    debug?.recordMetaTimeout()
                    debug?.recordMetaAttempt(
                        progress = progress,
                        type = type,
                        candidateId = candidateId,
                        elapsedMs = attemptElapsedMs,
                        outcome = "timeout"
                    )
                    continue
                }
                when (result) {
                    is NetworkResult.Success<*> -> {
                        debug?.recordMetaAttempt(
                            progress = progress,
                            type = type,
                            candidateId = candidateId,
                            elapsedMs = attemptElapsedMs,
                            outcome = "success"
                        )
                    }
                    is NetworkResult.Error -> {
                        debug?.recordMetaError()
                        debug?.recordMetaAttempt(
                            progress = progress,
                            type = type,
                            candidateId = candidateId,
                            elapsedMs = attemptElapsedMs,
                            outcome = "error:${result.code ?: "unknown"}"
                        )
                    }
                    NetworkResult.Loading -> Unit
                }
                summary = ((result as? NetworkResult.Success<*>)?.data as? Meta)?.toCwSummary()
                if (summary != null) break@primaryLoop
            }
        }
        // Fallback: if primary addon failed, try all addons within remaining seed budget.
        if (summary == null && !useAllAddons) {
            fallbackLoop@ for (type in typeCandidates) {
                for (candidateId in idCandidates) {
                    val remainingBudgetMs = CW_META_SEED_BUDGET_MS - (SystemClock.elapsedRealtime() - startedAtMs)
                    if (remainingBudgetMs <= 250L) break@fallbackLoop
                    attempts += 1
                    val fallbackResult = withTimeoutOrNull(minOf(CW_META_ATTEMPT_TIMEOUT_MS, remainingBudgetMs)) {
                        metaRepository.getMetaFromAllAddons(
                            type = type,
                            id = candidateId
                        ).first { it !is NetworkResult.Loading }
                    }
                    summary = ((fallbackResult as? NetworkResult.Success<*>)?.data as? Meta)?.toCwSummary()
                    if (summary != null) break@fallbackLoop
                }
            }
        }
        debug?.recordMetaResolveFinished(
            progress = progress,
            elapsedMs = SystemClock.elapsedRealtime() - startedAtMs,
            success = summary != null,
            attempts = attempts
        )
        val finalSummary = summary?.let { applySimklAirTimes(it, progress.contentId, siblings) }
        if (finalSummary != null && resolvedFromNetwork) {
            val persistKeys = buildList {
                add(progress.contentId)
                imdbSibling?.let { add(it) }
                addAll(siblings.filter { it != "__ambiguous__" })
            }.distinct()
            runCatching { cwEnrichmentCache.putMetaSummary(persistKeys, finalSummary.toCachedEntry()) }
        }
        finalSummary
    }

    synchronized(metaCache) {
        metaCache[cacheKey] = resolved
        if (resolved == null) {
            cwMetaNegativeCacheTimestamps[cacheKey] = SystemClock.elapsedRealtime()
        } else {
            metaCache["series:${progress.contentId}"] = resolved
            metaCache["tv:${progress.contentId}"] = resolved
            imdbSibling?.let { imdb ->
                metaCache["${progress.contentType}:$imdb"] = resolved
                metaCache["series:$imdb"] = resolved
                metaCache["tv:$imdb"] = resolved
                cwMetaNegativeCacheTimestamps.remove("${progress.contentType}:$imdb")
            }
            for (sib in siblings) {
                if (sib != "__ambiguous__") {
                    metaCache["${progress.contentType}:$sib"] = resolved
                    metaCache["series:$sib"] = resolved
                    metaCache["tv:$sib"] = resolved
                    cwMetaNegativeCacheTimestamps.remove("${progress.contentType}:$sib")
                }
            }
            cwMetaNegativeCacheTimestamps.remove(cacheKey)
        }
    }
    return resolved
}

/**
 * Resolves badge episodes for a group of sibling IDs (same show).
 * Resolves only the primary ID, then cross-caches under all siblings.
 */
private suspend fun HomeViewModel.resolveBadgeGroup(group: List<String>) {
    for (id in group) {
        val alreadyCached = synchronized(cwBadgeEpisodeCache) {
            cwBadgeEpisodeCache.containsKey("series:$id") ||
                cwBadgeEpisodeCache.containsKey("tv:$id")
        }
        if (!alreadyCached) {
            resolveBadgeEpisodes(id, "series")
        }
    }
}

/**
 * Lightweight badge-only resolve: fetches meta and extracts only aired (season, episode) pairs.
 * Does NOT populate cwMetaCache — keeps memory minimal for badge evaluation of many series.
 */
private suspend fun HomeViewModel.resolveBadgeEpisodes(
    contentId: String,
    contentType: String
): Set<Pair<Int, Int>>? {
    val cacheKey = "$contentType:$contentId"
    synchronized(cwBadgeEpisodeCache) {
        if (cwBadgeEpisodeCache.containsKey(cacheKey)) return cwBadgeEpisodeCache[cacheKey]
    }
    val existingSummary = synchronized(cwMetaCache) {
        cwMetaCache[cacheKey] ?: cwMetaCache["series:$contentId"] ?: cwMetaCache["tv:$contentId"]
    }?.let { applySimklAirTimes(it, contentId) }
    if (existingSummary != null) {
        val episodes = existingSummary.watchableEpisodes()
            .mapNotNull { v -> v.season?.let { s -> v.episode?.let { e -> s to e } } }
            .toSet()
        existingSummary.earliestRevalidationMs()?.let { ms ->
            cwBadgeNextSeasonMs[contentId] = ms
        }
        synchronized(cwBadgeEpisodeCache) { cwBadgeEpisodeCache[cacheKey] = episodes }
        return episodes
    }

    if (contentId.startsWith("trakt:")) {
        synchronized(cwBadgeEpisodeCache) { cwBadgeEpisodeCache[cacheKey] = null }
        return null
    }
    val idCandidates = buildList {
        add(contentId)
        if (contentId.startsWith("tmdb:")) add(contentId.substringAfter(':'))
    }.distinct()
    val typeCandidates = listOf(contentType, "series", "tv").distinct()
    val useAllAddons = externalMetaPrefetchEnabled

    for (type in typeCandidates) {
        for (candidateId in idCandidates) {
            val result = withTimeoutOrNull(2_500L) {
                if (useAllAddons) {
                    metaRepository.getMetaFromAllAddons(type = type, id = candidateId)
                        .first { it !is NetworkResult.Loading }
                } else {
                    metaRepository.getMetaFromPrimaryAddon(type = type, id = candidateId)
                        .first { it !is NetworkResult.Loading }
                }
            } ?: continue
            val meta = (result as? NetworkResult.Success<*>)?.data as? Meta ?: continue
            val summary = applySimklAirTimes(meta.toCwSummary(), contentId)
            val episodes = summary.watchableEpisodes()
                .mapNotNull { v -> v.season?.let { s -> v.episode?.let { e -> s to e } } }
                .toSet()
            summary.earliestRevalidationMs()?.let { ms ->
                cwBadgeNextSeasonMs[contentId] = ms
            }
            synchronized(cwMetaCache) {
                if (cwMetaCache[cacheKey] == null) {
                    cwMetaCache[cacheKey] = summary
                }
                val seriesKey = "series:$contentId"
                if (cwMetaCache[seriesKey] == null) {
                    cwMetaCache[seriesKey] = summary
                }
                val tvKey = "tv:$contentId"
                if (cwMetaCache[tvKey] == null) {
                    cwMetaCache[tvKey] = summary
                }
                cwLastShowIdSiblings[contentId]?.forEach { sibling ->
                    if (sibling != "__ambiguous__") {
                        val siblingSeriesKey = "series:$sibling"
                        if (cwMetaCache[siblingSeriesKey] == null) {
                            cwMetaCache[siblingSeriesKey] = summary
                        }
                        val siblingTvKey = "tv:$sibling"
                        if (cwMetaCache[siblingTvKey] == null) {
                            cwMetaCache[siblingTvKey] = summary
                        }
                    }
                }
            }
            synchronized(cwBadgeEpisodeCache) { cwBadgeEpisodeCache[cacheKey] = episodes }
            return episodes
        }
    }
    synchronized(cwBadgeEpisodeCache) { cwBadgeEpisodeCache[cacheKey] = null }
    return null
}

private fun buildLightweightEpisodeVideoId(
    contentId: String,
    season: Int,
    episode: Int
): String = "$contentId:$season:$episode"

private fun buildNextUpSeedCacheKey(
    progress: WatchProgress,
    showUnairedNextUp: Boolean,
    allowRewatch: Boolean = false
): String {
    return buildString {
        append(progress.contentId.trim())
        append("|")
        append(progress.season ?: -1)
        append("|")
        append(progress.episode ?: -1)
        append("|unaired=")
        append(showUnairedNextUp)
        if (allowRewatch) {
            append("|rewatch=true")
        }
    }
}

private fun HomeViewModel.persistLocalContinueWatchingMetadata(
    originalItems: List<ContinueWatchingItem>,
    enrichedItems: List<ContinueWatchingItem>,
    pipelineProfileId: Int
) {
    val localItems = enrichedItems.indices.mapNotNull { index ->
        val original = originalItems.getOrNull(index) as? ContinueWatchingItem.InProgress ?: return@mapNotNull null
        val enriched = enrichedItems.getOrNull(index) as? ContinueWatchingItem.InProgress ?: return@mapNotNull null
        enriched.progress.takeIf { it != original.progress }
    }

    // Use the full UI state for cache snapshots so async-injected items are included.
    val currentUiItems = _uiState.value.continueWatchingItems + _uiState.value.upcomingItems

    // Build next-up snapshot for cache
    val brokenUrls = com.nuvio.tv.ui.components.brokenImageUrls
    val nextUpSnapshot = currentUiItems.mapNotNull { item ->
        val nextUp = item as? ContinueWatchingItem.NextUp ?: return@mapNotNull null
        val info = nextUp.info
        com.nuvio.tv.data.local.CachedNextUpItem(
            contentId = info.contentId,
            contentType = info.contentType,
            name = info.name,
            poster = info.poster,
            backdrop = info.backdrop,
            logo = info.logo,
            videoId = info.videoId,
            season = info.season,
            episode = info.episode,
            episodeTitle = info.episodeTitle,
            episodeDescription = info.episodeDescription,
            thumbnail = info.thumbnail?.takeIf { it !in brokenUrls },
            released = info.released,
            hasAired = info.hasAired,
            airDateLabel = info.airDateLabel,
            lastWatched = info.lastWatched,
            imdbRating = info.imdbRating,
            tmdbRating = info.tmdbRating,
            genres = info.genres,
            releaseInfo = info.releaseInfo,
            sortTimestamp = info.sortTimestamp,
            releaseTimestamp = info.releaseTimestamp,
            isReleaseAlert = info.isReleaseAlert,
            isNewSeasonRelease = info.isNewSeasonRelease,
            seedSeason = info.seedSeason,
            seedEpisode = info.seedEpisode,
            contentLanguage = info.contentLanguage
        )
    }

    // Build in-progress snapshot for cache
    val inProgressSnapshot = currentUiItems.mapNotNull { item ->
        val ip = item as? ContinueWatchingItem.InProgress ?: return@mapNotNull null
        val p = ip.progress
        com.nuvio.tv.data.local.CachedInProgressItem(
            contentId = p.contentId,
            contentType = p.contentType,
            name = p.name,
            poster = p.poster,
            backdrop = p.backdrop,
            logo = p.logo,
            videoId = p.videoId,
            season = p.season,
            episode = p.episode,
            episodeTitle = p.episodeTitle,
            position = p.position,
            duration = p.duration,
            lastWatched = p.lastWatched,
            progressPercent = p.progressPercent,
            episodeThumbnail = ip.episodeThumbnail?.takeIf { it !in brokenUrls },
            episodeDescription = ip.episodeDescription,
            episodeImdbRating = ip.episodeImdbRating,
            genres = ip.genres,
            releaseInfo = ip.releaseInfo,
            contentLanguage = ip.contentLanguage
        )
    }

    viewModelScope.launch(Dispatchers.IO) {
        if (profileManager.activeProfileId.value != pipelineProfileId) return@launch
        if (nextUpSnapshot.isNotEmpty()) {
            runCatching { cwEnrichmentCache.saveNextUpSnapshot(nextUpSnapshot, force = true) }
        }
        if (inProgressSnapshot.isNotEmpty()) {
            runCatching { cwEnrichmentCache.saveInProgressSnapshot(inProgressSnapshot, force = true) }
        }
        val persistable = localItems.filter { it.hasRenderableMetadata() }
        if (persistable.isEmpty()) return@launch
        // Only persist metadata for entries still visible in CW. Between the start
        // of this pipeline cycle and now the user may have removed items — writing
        // them back would resurrect them on next launch.
        val visibleContentIds = (_uiState.value.continueWatchingItems + _uiState.value.upcomingItems).mapNotNullTo(mutableSetOf()) { item ->
            when (item) {
                is ContinueWatchingItem.InProgress -> item.progress.contentId
                is ContinueWatchingItem.NextUp -> item.info.contentId
            }
        }
        val stillVisible = persistable.filter { it.contentId in visibleContentIds }
        if (stillVisible.isEmpty()) return@launch
        runCatching {
            watchProgressRepository.saveProgressBatch(stillVisible, syncRemote = false)
        }
    }
}

private fun WatchProgress.hasRenderableMetadata(): Boolean {
    return name.isNotBlank() || poster != null || backdrop != null || logo != null || episodeTitle != null
}

private fun NextUpInfo.toProgressSeed(): WatchProgress {
    return WatchProgress(
        contentId = contentId,
        contentType = contentType,
        name = name,
        poster = poster,
        backdrop = backdrop,
        logo = logo,
        videoId = videoId,
        season = seedSeason ?: season,
        episode = seedEpisode ?: episode,
        episodeTitle = episodeTitle,
        position = 1L,
        duration = 1L,
        lastWatched = lastWatched
    )
}

/** Applies enriched overlay from the previous enrichment cycle to avoid
 *  flickering between addon meta and TMDB-enriched values during fresh builds. */
private suspend fun HomeViewModel.applyContinueWatchingEnrichmentOverlay(
    items: List<ContinueWatchingItem>
): List<ContinueWatchingItem> {
    if (cwEnrichedNextUpOverlay.isEmpty() && cwEnrichedInProgressOverlay.isEmpty()) return items
    return withContext(Dispatchers.Default) {
        var sortChanged = false
        val mapped = items.map { item ->
            when (item) {
                is ContinueWatchingItem.NextUp -> {
                    val overlay = cwEnrichedNextUpOverlay[item.info.contentId] ?: return@map item
                    if (overlay.season != item.info.season || overlay.episode != item.info.episode) {
                        cwEnrichedNextUpOverlay.remove(item.info.contentId)
                        return@map item
                    }
                    item.copy(info = item.info.copy(
                        name = overlay.name.takeIf { it.isNotBlank() } ?: item.info.name,
                        episodeTitle = overlay.episodeTitle ?: item.info.episodeTitle,
                        episodeDescription = overlay.episodeDescription ?: item.info.episodeDescription,
                        thumbnail = overlay.thumbnail ?: item.info.thumbnail,
                        poster = overlay.poster ?: item.info.poster,
                        backdrop = overlay.backdrop ?: item.info.backdrop,
                        logo = overlay.logo ?: item.info.logo,
                        imdbRating = overlay.imdbRating ?: item.info.imdbRating,
                        genres = overlay.genres.ifEmpty { item.info.genres },
                        releaseInfo = overlay.releaseInfo ?: item.info.releaseInfo,
                        contentLanguage = overlay.contentLanguage ?: item.info.contentLanguage
                    ))
                }
                is ContinueWatchingItem.InProgress -> {
                    val overlay = cwEnrichedInProgressOverlay[item.progress.contentId] ?: return@map item
                    if (overlay.progress.season != item.progress.season || overlay.progress.episode != item.progress.episode) return@map item
                    item.copy(
                        progress = item.progress.copy(
                            name = overlay.progress.name.takeIf { it.isNotBlank() } ?: item.progress.name,
                            poster = overlay.progress.poster ?: item.progress.poster,
                            backdrop = overlay.progress.backdrop ?: item.progress.backdrop,
                            logo = overlay.progress.logo ?: item.progress.logo,
                            episodeTitle = overlay.progress.episodeTitle ?: item.progress.episodeTitle
                        ),
                        episodeThumbnail = overlay.episodeThumbnail ?: item.episodeThumbnail,
                        episodeDescription = overlay.episodeDescription ?: item.episodeDescription,
                        episodeImdbRating = overlay.episodeImdbRating ?: item.episodeImdbRating,
                        genres = overlay.genres.ifEmpty { item.genres },
                        releaseInfo = overlay.releaseInfo ?: item.releaseInfo,
                        contentLanguage = overlay.contentLanguage ?: item.contentLanguage
                    )
                }
            }
        }
        if (sortChanged) sortContinueWatchingItems(mapped, continueWatchingSortMode) else mapped
    }
}

/**
 * Clears a stale "fully watched" checkmark after Continue Watching resolves an
 * aired next episode the user has not watched yet (typical mid-season drop day).
 *
 * Also injects that episode into the badge episode cache so a later
 * [publishBadgeUpdate] pass does not re-add the badge from a stale aired list.
 */
private fun HomeViewModel.clearStaleFullyWatchedForAiredNextUp(
    contentId: String,
    nextSeason: Int?,
    nextEpisode: Int?
) {
    val toRemove = buildSet {
        add(contentId)
        if (contentId.startsWith("tt")) {
            tmdbService.cachedTmdbId(contentId)?.let { tmdbId ->
                add("tmdb:$tmdbId")
            }
        }
    }
    val current = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
    if (toRemove.any { it in current }) {
        fullyWatchedSeriesIds.removeFullyWatched(toRemove)
    }
    synchronized(cwBadgeEpisodeCache) {
        listOf("series:$contentId", "tv:$contentId").forEach { key ->
            val existing = cwBadgeEpisodeCache[key] ?: return@forEach
            mergeAiredNextEpisodeIntoBadgeCache(existing, nextSeason, nextEpisode)?.let {
                cwBadgeEpisodeCache[key] = it
            }
        }
        // If only the tv: key was populated, mirror onto series: for publishBadgeUpdate.
        val seriesKey = "series:$contentId"
        if (!cwBadgeEpisodeCache.containsKey(seriesKey)) {
            val fromTv = cwBadgeEpisodeCache["tv:$contentId"]
            mergeAiredNextEpisodeIntoBadgeCache(fromTv, nextSeason, nextEpisode)?.let {
                cwBadgeEpisodeCache[seriesKey] = it
            }
        }
    }
}

private fun HomeViewModel.publishBadgeUpdate(
    allWatchedEpisodes: Map<String, Set<Pair<Int, Int>>>,
    freshlyEvaluatedBadgeIds: Set<String> = emptySet()
) {
    val validatedNotFullyWatched = mutableSetOf<String>()
    val updatedFullyWatched = allWatchedEpisodes.keys
        .filter { contentId ->
            val cacheKey = "series:$contentId"
            val airedEpisodes = synchronized(cwBadgeEpisodeCache) {
                cwBadgeEpisodeCache[cacheKey] ?: cwBadgeEpisodeCache["tv:$contentId"]
            } ?: return@filter false
            if (airedEpisodes.isEmpty()) return@filter false
            val siblingIds = (cwLastShowIdSiblings[contentId].orEmpty() + contentId)
            val watched = siblingIds.mapNotNull { allWatchedEpisodes[it] }
                .fold(emptySet<Pair<Int, Int>>()) { acc, set -> acc + set }
            if (watched.isEmpty()) return@filter false
            val allWatched = isFullyWatchedAgainstAiredList(airedEpisodes, watched)
            val fullyWatchedByCount = !allWatched &&
                watched.size >= airedEpisodes.size
            if (!allWatched && !fullyWatchedByCount && watched.isNotEmpty()) {
                validatedNotFullyWatched.add(contentId)
            }
            allWatched || fullyWatchedByCount
        }
        .toSet()
    // Expand IDs: for each fully-watched IMDB ID, also include the
    // "tmdb:<id>" variant so catalogs that use TMDB IDs get the badge too.
    // Additionally expand with anime-tracker siblings (mal:, kitsu:, anidb:, anilist:)
    // so catalogs using those IDs also show the badge.
    val siblingMap = cwLastShowIdSiblings
    val expandedFullyWatched = buildSet {
        addAll(updatedFullyWatched)
        for (contentId in updatedFullyWatched) {
            if (contentId.startsWith("tt")) {
                tmdbService.cachedTmdbId(contentId)?.let { tmdbId ->
                    add("tmdb:$tmdbId")
                }
            }
            siblingMap[contentId]?.forEach { siblingId ->
                if (siblingId != contentId && !siblingId.startsWith("__")) {
                    add(siblingId)
                }
            }
        }
    }
    val expandedNotFullyWatched = buildSet {
        addAll(validatedNotFullyWatched)
        for (contentId in validatedNotFullyWatched) {
            if (contentId.startsWith("tt")) {
                tmdbService.cachedTmdbId(contentId)?.let { tmdbId ->
                    add("tmdb:$tmdbId")
                }
            }
            siblingMap[contentId]?.forEach { siblingId ->
                if (siblingId != contentId && !siblingId.startsWith("__")) {
                    add(siblingId)
                }
            }
        }
    }
    val current = fullyWatchedSeriesIds.fullyWatchedSeriesIds.value
    val merged = (current - expandedNotFullyWatched) + expandedFullyWatched
    val allValidatedIds = if (freshlyEvaluatedBadgeIds.isNotEmpty()) {
        freshlyEvaluatedBadgeIds + expandedNotFullyWatched
    } else {
        expandedNotFullyWatched
    }
    val seriesStates = buildMap {
        for (contentId in expandedFullyWatched) {
            if (contentId in freshlyEvaluatedBadgeIds) {
                val cached = synchronized(cwMetaCache) {
                    cwMetaCache["series:$contentId"]
                        ?: cwMetaCache["tv:$contentId"]
                        ?: cwMetaCache.entries.firstOrNull { it.key.endsWith(":$contentId") }?.value
                }
                val airStatus = resolveSeriesAirStatus(cached?.releaseInfo, cached?.status)
                val nextAirMs = cwBadgeNextSeasonMs[contentId]
                put(contentId, SeriesValidationInput(status = airStatus, nextAirTimestampMs = nextAirMs))
            }
        }
    }
    fullyWatchedSeriesIds.updateWithValidation(merged, allValidatedIds, seriesStates)
}

/**
 * Determines whether an episode has actually aired by comparing the full release
 * instant when available. Date-only metadata becomes available on its local calendar day.
 */
private fun hasEpisodeAired(raw: String?, fallback: Boolean = true): Boolean {
    return isEpisodeReleaseAired(
        raw,
        airBufferHours = BROADCAST_AIR_BUFFER_HOURS,
        postAirBufferHours = POST_BROADCAST_AIR_BUFFER_HOURS
    ) ?: fallback
}

private suspend fun HomeViewModel.resolveContinueWatchingTmdbData(
    progress: WatchProgress,
    meta: CwMetaSummary,
    season: Int,
    episode: Int,
    debug: CwDebugSession? = null
): NextUpTmdbData? {
    if (!currentTmdbSettings.enabled) return null
    val tmdbId = resolveTmdbIdForNextUp(progress, meta, debug) ?: return null
    val language = currentTmdbSettings.language

    if (!isSeriesTypeCW(progress.contentType)) {
        val startedAtMs = SystemClock.elapsedRealtime()
        val mdbEnabled = currentMdbListSettings.enabled && currentMdbListSettings.apiKey.isNotBlank()
        val (movieMeta, mdbImdbRating) = coroutineScope {
            val movieDeferred = async {
                runCatching {
                    tmdbMetadataService.fetchEnrichment(
                        tmdbId = tmdbId,
                        contentType = ContentType.MOVIE,
                        language = language
                    )
                }.getOrNull()
            }
            val mdbDeferred = if (mdbEnabled) async {
                runCatching { mdbListRepository.getImdbRatingForItem(progress.contentId, progress.contentType) }.getOrNull()
            } else null
            movieDeferred.await() to mdbDeferred?.await()
        }
        debug?.recordTmdbCall(
            kind = "in-progress-movie-enrichment",
            elapsedMs = SystemClock.elapsedRealtime() - startedAtMs,
            success = movieMeta != null
        )
        return movieMeta?.let {
            NextUpTmdbData(
                thumbnail = null,
                backdrop = it.backdrop.normalizeImageUrl(),
                poster = it.poster.normalizeImageUrl(),
                logo = it.logo.normalizeImageUrl(),
                name = it.localizedTitle?.trim()?.takeIf { t -> t.isNotEmpty() },
                episodeTitle = null,
                airDate = null,
                overview = it.description?.trim()?.takeIf { t -> t.isNotEmpty() },
                showDescription = null,
                rating = mdbImdbRating ?: it.rating,
                contentLanguage = it.language
            )
        }
    }

    val episodeStartedAtMs = SystemClock.elapsedRealtime()
    val mdbEnabled = currentMdbListSettings.enabled && currentMdbListSettings.apiKey.isNotBlank()

    val (episodeMeta, showMeta, mdbImdbRating) = coroutineScope {
        val episodeDeferred = async {
            runCatching {
                tmdbMetadataService.fetchEpisodeEnrichment(
                    tmdbId = tmdbId,
                    seasonNumbers = listOf(season),
                    language = language
                )[season to episode]
            }.getOrNull()
        }
        val showDeferred = async {
            runCatching {
                tmdbMetadataService.fetchEnrichment(
                    tmdbId = tmdbId,
                    contentType = ContentType.SERIES,
                    language = language
                )
            }.getOrNull()
        }
        val mdbDeferred = if (mdbEnabled) async {
            runCatching { mdbListRepository.getImdbRatingForItem(progress.contentId, progress.contentType) }.getOrNull()
        } else null
        Triple(episodeDeferred.await(), showDeferred.await(), mdbDeferred?.await())
    }

    debug?.recordTmdbCall(
        kind = "next-up-episode-enrichment",
        elapsedMs = SystemClock.elapsedRealtime() - episodeStartedAtMs,
        success = episodeMeta != null
    )
    debug?.recordTmdbCall(
        kind = "next-up-show-enrichment",
        elapsedMs = SystemClock.elapsedRealtime() - episodeStartedAtMs,
        success = showMeta != null
    )
    val fallback = NextUpTmdbData(
        thumbnail = episodeMeta?.thumbnail.normalizeImageUrl(),
        backdrop = showMeta?.backdrop.normalizeImageUrl(),
        poster = showMeta?.poster.normalizeImageUrl(),
        logo = showMeta?.logo.normalizeImageUrl(),
        name = showMeta?.localizedTitle?.trim()?.takeIf { it.isNotEmpty() },
        episodeTitle = episodeMeta?.title?.trim()?.takeIf { it.isNotEmpty() },
        airDate = episodeMeta?.airDate?.trim()?.takeIf { it.isNotEmpty() },
        overview = episodeMeta?.overview?.trim()?.takeIf { it.isNotEmpty() },
        showDescription = showMeta?.description?.trim()?.takeIf { it.isNotEmpty() },
        rating = mdbImdbRating ?: showMeta?.rating,
        contentLanguage = showMeta?.language
    )

    return if (
        fallback.thumbnail == null &&
        fallback.backdrop == null &&
        fallback.poster == null &&
        fallback.airDate == null &&
        fallback.overview == null
    ) {
        null
    } else {
        fallback
    }
}

private suspend fun HomeViewModel.resolveTmdbIdForNextUp(
    progress: WatchProgress,
    meta: CwMetaSummary,
    debug: CwDebugSession? = null
): String? {
    val startedAtMs = SystemClock.elapsedRealtime()
    val cacheKey = "${progress.contentType}:${progress.contentId}"
    synchronized(cwTmdbIdCache) {
        if (cwTmdbIdCache.containsKey(cacheKey)) {
            val cached = cwTmdbIdCache[cacheKey]
            debug?.recordTmdbIdCacheHit(progress, resolved = cached != null)
            return cached
        }
    }
    val candidates = buildList {
        add(progress.contentId)
        add(meta.id)
        add(progress.videoId)
        if (progress.contentId.startsWith("trakt:")) add(progress.contentId.substringAfter(':'))
        if (meta.id.startsWith("trakt:")) add(meta.id.substringAfter(':'))
    }
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

    for (candidate in candidates) {
        tmdbService.ensureTmdbId(candidate, progress.contentType)?.let {
            synchronized(cwTmdbIdCache) {
                cwTmdbIdCache[cacheKey] = it
            }
            debug?.recordTmdbIdLookup(
                progress = progress,
                candidateCount = candidates.size,
                resolved = true,
                elapsedMs = SystemClock.elapsedRealtime() - startedAtMs
            )
            return it
        }
    }
    synchronized(cwTmdbIdCache) {
        cwTmdbIdCache[cacheKey] = null
    }
    debug?.recordTmdbIdLookup(
        progress = progress,
        candidateCount = candidates.size,
        resolved = false,
        elapsedMs = SystemClock.elapsedRealtime() - startedAtMs
    )
    return null
}

private fun shouldFetchNextUpTmdbFallback(
    item: ContinueWatchingItem.NextUp,
    meta: CwMetaSummary,
    video: CwVideoSummary?
): Boolean {
    val hasName = !(item.info.name.isBlank() && meta.name.isNullOrBlank())
    val hasPoster = item.info.poster != null || meta.poster.normalizeImageUrl() != null
    val hasBackdrop = item.info.backdrop != null || meta.backdropUrl.normalizeImageUrl() != null
    val hasLogo = item.info.logo != null || meta.logo.normalizeImageUrl() != null
    val hasEpisodeTitle = item.info.episodeTitle != null || video?.title?.takeIf { it.isNotBlank() } != null
    val hasEpisodeDescription = item.info.episodeDescription != null || video?.overview?.takeIf { it.isNotBlank() } != null
    val hasThumbnail = item.info.thumbnail != null || video?.thumbnail.normalizeImageUrl() != null
    val hasReleaseDate = item.info.released != null || video?.released?.trim()?.takeIf { it.isNotEmpty() } != null
    return !(hasName && hasPoster && hasBackdrop && hasLogo && hasEpisodeTitle && hasEpisodeDescription && hasThumbnail && hasReleaseDate)
}

private fun formatEpisodeAirDateLabel(releaseDate: LocalDate): String {
    val todayLocal = LocalDate.now(ZoneId.systemDefault())
    val locale = Locale.getDefault()
    val skeleton = if (releaseDate.year == todayLocal.year) "dMMM" else "dMMMy"
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    return DateTimeFormatter.ofPattern(pattern, locale).format(releaseDate)
}

private fun resolveNextUpReleaseState(
    seedProgress: WatchProgress,
    nextSeason: Int,
    nextReleased: String?,
    hasAired: Boolean,
    watchedEpisodeCount: Int = 2,
    isInLibraryOrWatchlist: Boolean = false
): NextUpReleaseState {
    val releaseTimestamp = parseEpisodeReleaseInstant(nextReleased)?.toEpochMilli()
    val isNewSeason = seedProgress.season != null && nextSeason != seedProgress.season
    val isReleaseAlert = computeNextUpReleaseAlert(
        hasAired = hasAired,
        releaseTimestamp = releaseTimestamp,
        lastWatched = seedProgress.lastWatched,
        isNewSeason = isNewSeason,
        watchedEpisodeCount = watchedEpisodeCount,
        isInLibraryOrWatchlist = isInLibraryOrWatchlist
    )

    return NextUpReleaseState(
        sortTimestamp = if (isReleaseAlert && releaseTimestamp != null) releaseTimestamp else seedProgress.lastWatched,
        releaseTimestamp = releaseTimestamp,
        isReleaseAlert = isReleaseAlert,
        isNewSeasonRelease = isReleaseAlert && isNewSeason
    )
}

internal fun HomeViewModel.lookupSimklEpisodeRelease(
    contentId: String,
    season: Int?,
    episode: Int?,
    siblings: Collection<String> = emptyList()
): String? {
    if (season == null || episode == null || season <= 0 || episode <= 0) return null
    val repo = simklCalendarRepository ?: return null
    val expandedSiblings = if (siblings.isEmpty()) cwLastShowIdSiblings[contentId].orEmpty() else siblings
    return repo.lookupCachedEpisodeAirTime(contentId, season, episode, expandedSiblings)
}

internal fun HomeViewModel.applySimklAirTimes(
    summary: CwMetaSummary,
    contentId: String,
    siblings: Collection<String> = emptyList()
): CwMetaSummary {
    val repo = simklCalendarRepository ?: return summary
    val baseSiblings = if (siblings.isEmpty()) cwLastShowIdSiblings[contentId].orEmpty() else siblings
    val expandedSiblings = if (summary.id.isNotBlank() && summary.id != contentId && summary.id !in baseSiblings) {
        baseSiblings + summary.id
    } else {
        baseSiblings
    }
    var changed = false
    val updatedVideos = summary.videos.map { video ->
        val s = video.season
        val e = video.episode
        if (s == null || e == null || s <= 0 || e <= 0) {
            video
        } else {
            val simklDate = repo.lookupCachedEpisodeAirTime(contentId, s, e, expandedSiblings)
            val reconciled = reconcileEpisodeReleaseTimestamp(video.released, simklDate)
            if (reconciled != video.released) {
                changed = true
                video.copy(released = reconciled)
            } else {
                video
            }
        }
    }
    return if (changed) summary.copy(videos = updatedVideos) else summary
}

/**
 * Recalculates release alert badge flags from persisted timestamps in a cached next-up item.
 * This ensures that badges are correct even when the cache was written before the
 * new season actually aired (the cached flags would be stale in that case) or when Simkl
 * provides a more accurate air timestamp than Cinemeta's synthetic placeholder.
 *
 * Returns a triple of (hasAired, isReleaseAlert, isNewSeasonRelease).
 */
internal fun recalculateCachedReleaseBadge(
    cached: com.nuvio.tv.data.local.CachedNextUpItem,
    simklReleased: String? = null
): Triple<Boolean, Boolean, Boolean> {
    val effectiveReleased = reconcileEpisodeReleaseTimestamp(cached.released, simklReleased)
    val releaseTimestamp = if (effectiveReleased != cached.released && effectiveReleased != null) {
        parseEpisodeReleaseInstant(effectiveReleased)?.toEpochMilli() ?: cached.releaseTimestamp
    } else {
        cached.releaseTimestamp
    }
    val nowMs = System.currentTimeMillis()
    // Recalculate hasAired: prefer hasEpisodeAired if released string is present; fallback to checking releaseTimestamp with broadcast buffer
    val hasAired = if (effectiveReleased != null) {
        hasEpisodeAired(effectiveReleased, fallback = cached.hasAired)
    } else if (releaseTimestamp != null) {
        nowMs >= releaseTimestamp
    } else {
        cached.hasAired
    }
    val isNewSeason = cached.seedSeason != null && cached.season != cached.seedSeason
    val isReleaseAlert = computeNextUpReleaseAlert(
        hasAired = hasAired,
        releaseTimestamp = releaseTimestamp,
        lastWatched = cached.lastWatched,
        isNewSeason = isNewSeason,
        watchedEpisodeCount = cached.watchedEpisodeCount,
        isInLibraryOrWatchlist = cached.isInLibrary,
        nowMs = nowMs
    )
    val isNewSeasonRelease = isReleaseAlert && isNewSeason
    return Triple(hasAired, isReleaseAlert, isNewSeasonRelease)
}

private fun String?.normalizeImageUrl(): String? = this
    ?.trim()
    ?.takeIf { it.isNotEmpty() }

internal fun nextUpDismissKey(
    contentId: String,
    season: Int?,
    episode: Int?
): String {
    return nextUpEpisodeDismissKey(contentId, season, episode)
}

internal fun HomeViewModel.removeContinueWatchingPipeline(
    contentId: String,
    season: Int? = null,
    episode: Int? = null,
    isNextUp: Boolean = false
) {
    val siblingIds = (cwLastShowIdSiblings[contentId].orEmpty() + contentId).distinct()
    _uiState.update { state ->
        state.copy(
            continueWatchingItems = state.continueWatchingItems.filterNot { item ->
                item.contentId() in siblingIds
            },
            upcomingItems = state.upcomingItems.filterNot { item ->
                item.contentId() in siblingIds
            }
        )
    }
    viewModelScope.launch {
        synchronized(cwNextUpResolutionCache) {
            cwNextUpResolutionCache.keys.removeAll { key ->
                val id = key.substringBefore('|')
                id in siblingIds
            }
        }
        cwNextUpNegativeCacheTimestamps.keys.removeAll { key ->
            val id = key.substringBefore('|')
            id in siblingIds
        }
        for (id in siblingIds) {
            cwEnrichedNextUpOverlay.remove(id)
            // Dismiss whole show across all siblings so next episodes don't keep popping up!
            traktSettingsDataStore.addDismissedNextUpKey(id)
            if (season != null && episode != null) {
                traktSettingsDataStore.addDismissedNextUpKey(nextUpEpisodeDismissKey(id, season, episode))
            }
        }
        // Only clear the targeted episode's progress when episode coordinates are known so
        // removing an in-progress card from Continue Watching does not wipe the series'
        // prior completed WatchProgress entries (which would suppress future release alerts).
        val targetSeason = if (season != null && episode != null) season else null
        val targetEpisode = if (season != null && episode != null) episode else null
        watchProgressRepository.removeProgress(
            contentId = contentId,
            season = targetSeason,
            episode = targetEpisode
        )
    }
}

internal fun HomeViewModel.deleteAllProgressPipeline(contentId: String) {
    val siblingIds = (cwLastShowIdSiblings[contentId].orEmpty() + contentId).distinct()
    _uiState.update { state ->
        state.copy(
            continueWatchingItems = state.continueWatchingItems.filterNot { item ->
                item.contentId() in siblingIds
            },
            upcomingItems = state.upcomingItems.filterNot { item ->
                item.contentId() in siblingIds
            }
        )
    }
    synchronized(cwNextUpResolutionCache) {
        cwNextUpResolutionCache.keys.removeAll { key ->
            val id = key.substringBefore('|')
            id in siblingIds
        }
    }
    cwNextUpNegativeCacheTimestamps.keys.removeAll { key ->
        val id = key.substringBefore('|')
        id in siblingIds
    }
    for (id in siblingIds) {
        cwEnrichedNextUpOverlay.remove(id)
    }
    viewModelScope.launch {
        for (id in siblingIds) {
            traktSettingsDataStore.addDismissedNextUpKey(id)
            traktSettingsDataStore.addDismissedNextUpKey(nextUpSeriesDeleteDismissKey(id))
        }
        watchProgressRepository.deleteAllProgressForSeries(contentId)
    }
}
