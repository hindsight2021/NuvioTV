package com.nuvio.tv.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.data.local.ContinueWatchingEnrichmentCache
import com.nuvio.tv.data.local.WatchedSeriesStateHolder
import com.nuvio.tv.domain.model.TmdbSettings
import com.nuvio.tv.domain.repository.MetaRepository
import com.nuvio.tv.domain.repository.WatchProgressRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.just
import io.mockk.Runs
import io.mockk.verify
import io.mockk.coEvery
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.flow
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.ContinueWatchingSortMode
import com.nuvio.tv.domain.model.NextUpRowPosition
import com.nuvio.tv.domain.model.nextUpEpisodeDismissKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeContinueWatchingRefreshTest {
    private lateinit var vm: HomeViewModel
    private val repo = mockk<MetaRepository>(relaxed = true)
    private lateinit var holder: WatchedSeriesStateHolder
    private val southPark = "tt0121955"
    private val scrubs = "tt40197357"
    private val now = 10_000_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val profiles = mockk<ProfileManager>(relaxed = true) {
            every { activeProfileReady } returns MutableStateFlow(false)
            every { activeProfileId } returns MutableStateFlow(1)
        }
        holder = spyk(WatchedSeriesStateHolder(mockk(relaxed = true), profiles))
        every { holder.filterStaleIds(any()) } answers { firstArg<Set<String>>() }
        every { holder.recordSeriesAirState(any(), any(), any(), any()) } just Runs
        every { holder.updateWithValidation(any(), any(), any(), any()) } just Runs
        every { holder.removeFullyWatched(any(), any()) } just Runs
        val cache = mockk<ContinueWatchingEnrichmentCache>(relaxed = true) {
            every { cacheCleared } returns MutableStateFlow(0)
        }
        val progress = mockk<WatchProgressRepository>(relaxed = true) {
            every { getAllEpisodeProgress(any()) } returns flowOf(emptyMap())
        }
        vm = HomeViewModel(
            appContext = mockk(relaxed = true), addonRepository = mockk(relaxed = true),
            startupSyncService = mockk(relaxed = true), catalogRepository = mockk(relaxed = true),
            watchProgressRepository = progress, libraryRepository = mockk(relaxed = true),
            metaRepository = repo, collectionsDataStore = mockk(relaxed = true),
            layoutPreferenceDataStore = mockk(relaxed = true), playerSettingsDataStore = mockk(relaxed = true),
            tmdbSettingsDataStore = mockk(relaxed = true), mdbListSettingsDataStore = mockk(relaxed = true),
            traktSettingsDataStore = mockk(relaxed = true), authSessionNoticeDataStore = mockk(relaxed = true),
            tmdbService = mockk(relaxed = true), tmdbMetadataService = mockk(relaxed = true),
            mdbListRepository = mockk(relaxed = true), trailerService = mockk(relaxed = true),
            watchedSeriesStateHolder = holder, cwEnrichmentCache = cache,
            profileManager = profiles, tvRecommendationManager = mockk(relaxed = true)
        )
        vm.currentTmdbSettings = TmdbSettings(enabled = false)
    }

    @After
    fun tearDown() {
        vm.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `expired metadata and negative results are evicted together without erasing visible cards`() {
        val visible = vm._uiState.value
        vm.cwMetadataCheckedAt[southPark] = now - 300_000L
        vm.cwMetadataCheckedAt[scrubs] = now - 1L
        vm.cwMetaCache["series:$southPark"] = summary(southPark)
        vm.cwMetaCache["series:$scrubs"] = summary(scrubs)
        vm.cwMetaCache["series:tmdb:9"] = summary("tmdb:9")
        vm.cwMetaNegativeCacheTimestamps["tv:$southPark"] = 1L
        vm.cwBadgeEpisodeCache["series:$southPark"] = setOf(29 to 3)
        vm.cwNextUpResolutionCache["$southPark|29|3|false"] = null
        vm.cwNextUpNegativeCacheTimestamps["$southPark|29|3|false"] = 1L
        vm.cwNextUpResolutionCache["$scrubs|2|5|false"] = null
        vm.invalidateDueContinueWatchingMetadata(setOf(southPark, scrubs), now)
        assertFalse(vm.cwMetaCache.containsKey("series:$southPark"))
        assertTrue(vm.cwMetaCache.containsKey("series:$scrubs"))
        assertTrue(vm.cwMetaCache.containsKey("series:tmdb:9"))
        assertTrue(vm.cwMetaNegativeCacheTimestamps.isEmpty())
        assertTrue(vm.cwBadgeEpisodeCache.isEmpty())
        assertFalse(vm.cwNextUpResolutionCache.containsKey("$southPark|29|3|false"))
        assertTrue(vm.cwNextUpResolutionCache.containsKey("$scrubs|2|5|false"))
        assertTrue(vm.cwNextUpNegativeCacheTimestamps.isEmpty())
        assertEquals(visible, vm._uiState.value)
        assertTrue(southPark in vm.cwForcedNextUpRefreshIds)
        verify(exactly = 1) { repo.clearCacheForId(southPark) }
        verify(exactly = 0) { repo.clearCacheForId(scrubs) }
    }

    @Test
    fun `fallback rechecks fresh badge metadata and exact tmdb ids`() {
        every { holder.filterStaleIds(any()) } returns emptySet()
        vm.cwMetadataCheckedAt["tmdb:9"] = now - 900_000L
        vm.cwMetaCache["series:tmdb:9"] = summary("tmdb:9")
        vm.cwMetaCache["series:tmdb:99"] = summary("tmdb:99")
        vm.invalidateDueContinueWatchingMetadata(setOf("tmdb:9"), now)
        assertFalse(vm.cwMetaCache.containsKey("series:tmdb:9"))
        assertTrue(vm.cwMetaCache.containsKey("series:tmdb:99"))
        assertTrue("tmdb:9" in vm.cwForcedNextUpRefreshIds)
    }

    @Test
    fun `ambiguous sibling cluster is never invalidated through another show`() {
        vm.cwLastShowIdSiblings = mapOf(southPark to setOf("__ambiguous__", scrubs))
        vm.cwMetadataCheckedAt[southPark] = now - 300_000L
        vm.cwMetadataCheckedAt[scrubs] = now
        vm.cwMetaCache["series:$scrubs"] = summary(scrubs)
        vm.invalidateDueContinueWatchingMetadata(setOf(southPark, scrubs), now)
        assertTrue(vm.cwMetaCache.containsKey("series:$scrubs"))
        verify(exactly = 0) { repo.clearCacheForId(scrubs) }
    }

    @Test
    fun `first observation and retry backoff preserve metadata`() {
        vm.cwMetaCache["series:$southPark"] = summary(southPark)
        vm.invalidateDueContinueWatchingMetadata(setOf(southPark), now)
        vm.invalidateDueContinueWatchingMetadata(setOf(southPark), now + 299_999L)
        assertTrue(vm.cwMetaCache.containsKey("series:$southPark"))
        verify(exactly = 0) { repo.clearCacheForId(any()) }
    }

    private fun summary(id: String) = CwMetaSummary(
        id = id, name = id, poster = null, backdropUrl = null, logo = null,
        description = null, genres = emptyList(), releaseInfo = null, imdbRating = null,
        language = null, country = null, videos = emptyList()
    )

    @Test
    fun `real pipeline publishes South Park and Scrubs while unrelated provider is stalled`() = runBlocking {
        val timestamp = System.currentTimeMillis()
        fun seed(id: String, name: String, season: Int, episode: Int) = WatchProgress(
            contentId = id, contentType = "series", name = name, poster = null,
            backdrop = null, logo = null, videoId = "$id:$season:$episode",
            season = season, episode = episode, episodeTitle = null,
            position = 1L, duration = 1L, lastWatched = timestamp - 86_400_000L, progressPercent = 100f
        )
        val seeds = listOf(seed(southPark, "South Park", 29, 3), seed(scrubs, "Scrubs", 2, 5),
            seed("tt999", "Slow provider", 1, 1))
        every { vm.watchProgressRepository.allProgress } returns MutableStateFlow(seeds.take(2))
        every { vm.watchProgressRepository.observeNextUpSeeds() } returns MutableStateFlow(seeds)
        every { vm.watchProgressRepository.observeRemoteProgressLoaded() } returns MutableStateFlow(true)
        every { vm.watchProgressRepository.watchedItems } returns MutableStateFlow(emptyList())
        every { vm.watchProgressRepository.activeProviderContinueWatchingCutoffEpochMs(any(), any()) } returns null
        every { vm.watchProgressRepository.shouldUseAsNextUpSeed(any(), any()) } returns true
        val releaseScrubs = CompletableDeferred<Unit>()
        coEvery { vm.watchProgressRepository.prepareNextUpSeed(any()) } coAnswers {
            val progress = firstArg<WatchProgress>()
            if (progress.contentId == scrubs) releaseScrubs.await()
            progress
        }
        coEvery { vm.watchProgressRepository.getWatchedShowEpisodes() } returns emptyMap()
        coEvery { vm.watchProgressRepository.getShowIdSiblings() } returns emptyMap()
        every { holder.fullyWatchedSeriesIds } returns MutableStateFlow(emptySet())
        every { vm.traktSettingsDataStore.continueWatchingDaysCap } returns MutableStateFlow(0)
        val dismissals = MutableStateFlow(setOf(southPark, scrubs))
        every { vm.traktSettingsDataStore.dismissedNextUpKeys } returns dismissals
        every { vm.layoutPreferenceDataStore.showUnairedNextUp } returns MutableStateFlow(false)
        every { vm.layoutPreferenceDataStore.nextUpFromFurthestEpisode } returns MutableStateFlow(true)
        every { vm.layoutPreferenceDataStore.continueWatchingSortMode } returns MutableStateFlow(ContinueWatchingSortMode.DEFAULT)
        every { vm.layoutPreferenceDataStore.separateNextUpRow } returns MutableStateFlow(false)
        every { vm.layoutPreferenceDataStore.nextUpRowPosition } returns MutableStateFlow(NextUpRowPosition.BELOW_CONTINUE_WATCHING)
        every { vm.layoutPreferenceDataStore.pornSafeMode } returns MutableStateFlow(false)
        coEvery { vm.cwEnrichmentCache.getNextUpSnapshot() } returns emptyList()
        coEvery { vm.cwEnrichmentCache.getInProgressSnapshot() } returns emptyList()
        every { repo.getMetaFromAllAddons(any(), "tt999", any()) } returns flow { awaitCancellation() }
        every { repo.getMetaFromPrimaryAddon(any(), "tt999") } returns flow { awaitCancellation() }
        seeds.take(2).forEach { progress ->
            vm.cwMetaCache["series:${progress.contentId}"] = summary(progress.contentId).copy(
                name = progress.name, releaseInfo = "2026-", videos = listOf(progress.episode!!, progress.episode + 1, progress.episode + 2).map { ep ->
                    CwVideoSummary("${progress.contentId}:${progress.season}:$ep", "Episode $ep",
                        java.time.Instant.ofEpochMilli(timestamp - 7_200_000L).toString(), null, progress.season, ep, null, true)
                }
            )
        }
        vm.loadContinueWatchingPipeline()
        withTimeout(6_000L) {
            while (vm.uiState.value.continueWatchingItems.none { it is ContinueWatchingItem.NextUp && it.info.contentId == southPark }) delay(20L)
        }
        releaseScrubs.complete(Unit)
        withTimeout(6_000L) {
            while (vm.uiState.value.continueWatchingItems.filterIsInstance<ContinueWatchingItem.NextUp>().size < 2) delay(20L)
        }
        val cards = vm.uiState.value.continueWatchingItems.filterIsInstance<ContinueWatchingItem.NextUp>()
        assertEquals(setOf(southPark to (29 to 4), scrubs to (2 to 6)),
            cards.map { it.info.contentId to (it.info.season to it.info.episode) }.toSet())
        assertTrue("the stalled provider must still be running", vm.cwPipelineJob?.isActive == true)
        verify(exactly = 0) { repo.clearCacheForId(southPark) }
        verify(exactly = 0) { repo.clearCacheForId(scrubs) }
        dismissals.value = setOf(nextUpEpisodeDismissKey(southPark, 29, 4), scrubs)
        withTimeout(6_000L) {
            while (vm.uiState.value.continueWatchingItems.none {
                it is ContinueWatchingItem.NextUp && it.info.contentId == southPark && it.info.episode == 5
            }) delay(20L)
        }
        assertFalse(vm.uiState.value.continueWatchingItems.any {
            it is ContinueWatchingItem.NextUp && it.info.contentId == southPark && it.info.episode == 4
        })
        vm.cwPipelineJob?.cancel()
        vm.cwPipelineJob?.join()
        Unit
    }

    @Test
    fun `clearing dismissal key immediately evicts negative cache and publishes newly aired episode`() = runBlocking {
        val timestamp = System.currentTimeMillis()
        val belowDeck = "tt2342499"
        val seed = WatchProgress(
            contentId = belowDeck,
            contentType = "series",
            name = "Below Deck",
            poster = null,
            backdrop = null,
            logo = null,
            videoId = "$belowDeck:13:6",
            season = 13,
            episode = 6,
            episodeTitle = null,
            position = 1L,
            duration = 1L,
            lastWatched = timestamp - 86_400_000L * 7,
            progressPercent = 100f
        )
        // Start with no WatchProgressPrefs entry and bare dismissal -> drops and negative-caches 13x6
        val progressFlow = MutableStateFlow<List<WatchProgress>>(emptyList())
        every { vm.watchProgressRepository.allProgress } returns progressFlow
        every { vm.watchProgressRepository.observeNextUpSeeds() } returns MutableStateFlow(listOf(seed))
        every { vm.watchProgressRepository.observeRemoteProgressLoaded() } returns MutableStateFlow(true)
        every { vm.watchProgressRepository.watchedItems } returns MutableStateFlow(emptyList())
        every { vm.watchProgressRepository.activeProviderContinueWatchingCutoffEpochMs(any(), any()) } returns null
        every { vm.watchProgressRepository.shouldUseAsNextUpSeed(any(), any()) } returns true
        coEvery { vm.watchProgressRepository.prepareNextUpSeed(any()) } answers { firstArg() }
        coEvery { vm.watchProgressRepository.getWatchedShowEpisodes() } returns emptyMap()
        coEvery { vm.watchProgressRepository.getShowIdSiblings() } returns emptyMap()
        every { holder.fullyWatchedSeriesIds } returns MutableStateFlow(emptySet())
        every { vm.traktSettingsDataStore.continueWatchingDaysCap } returns MutableStateFlow(0)
        val dismissals = MutableStateFlow(setOf(belowDeck, nextUpEpisodeDismissKey(belowDeck, 13, 6)))
        every { vm.traktSettingsDataStore.dismissedNextUpKeys } returns dismissals
        every { vm.layoutPreferenceDataStore.showUnairedNextUp } returns MutableStateFlow(false)
        every { vm.layoutPreferenceDataStore.nextUpFromFurthestEpisode } returns MutableStateFlow(true)
        every { vm.layoutPreferenceDataStore.continueWatchingSortMode } returns MutableStateFlow(ContinueWatchingSortMode.DEFAULT)
        every { vm.layoutPreferenceDataStore.separateNextUpRow } returns MutableStateFlow(false)
        every { vm.layoutPreferenceDataStore.nextUpRowPosition } returns MutableStateFlow(NextUpRowPosition.BELOW_CONTINUE_WATCHING)
        every { vm.layoutPreferenceDataStore.pornSafeMode } returns MutableStateFlow(false)
        coEvery { vm.cwEnrichmentCache.getNextUpSnapshot() } returns emptyList()
        coEvery { vm.cwEnrichmentCache.getInProgressSnapshot() } returns emptyList()
        vm.cwMetaCache["series:$belowDeck"] = summary(belowDeck).copy(
            name = "Below Deck",
            releaseInfo = "2013-",
            videos = listOf(
                CwVideoSummary("$belowDeck:13:6", "Over the Rainbeau", java.time.Instant.ofEpochMilli(timestamp - 86_400_000L * 7).toString(), null, 13, 6, null, true),
                CwVideoSummary("$belowDeck:13:7", "Who's the Boss?", java.time.Instant.ofEpochMilli(timestamp - 7_200_000L).toString(), null, 13, 7, null, true)
            )
        )
        vm.loadContinueWatchingPipeline()
        // Wait until first pass negative-caches tt2342499|13|6|unaired=false
        val expectedKey = "$belowDeck|13|6|unaired=false"
        withTimeout(6_000L) {
            while (!vm.cwNextUpNegativeCacheTimestamps.containsKey(expectedKey)) delay(20L)
        }
        assertFalse(vm.uiState.value.continueWatchingItems.any { it.contentId() == belowDeck })

        // Clearing the dismissal key must immediately evict the negative cache and publish S13E7
        dismissals.value = emptySet()
        withTimeout(6_000L) {
            while (vm.uiState.value.continueWatchingItems.none {
                it is ContinueWatchingItem.NextUp && it.info.contentId == belowDeck && it.info.season == 13 && it.info.episode == 7
            }) delay(20L)
        }
        vm.cwPipelineJob?.cancel()
        vm.cwPipelineJob?.join()
        Unit
    }

    @Test
    fun `rewatching fully watched series Jann surfaces next episode in Continue Watching and advances`() = runBlocking {
        val nowMs = System.currentTimeMillis()
        val oldMs = nowMs - 400L * 86_400_000L
        val jannId = "tt8996210"
        val furthestSeed = WatchProgress(
            contentId = jannId,
            contentType = "series",
            name = "Jann",
            poster = null,
            backdrop = null,
            logo = null,
            videoId = "$jannId:3:8",
            season = 3,
            episode = 8,
            episodeTitle = null,
            position = 1L,
            duration = 1L,
            lastWatched = oldMs,
            progressPercent = 100f
        )
        val initialWatched = listOf(
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 1, watchedAt = nowMs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 2, watchedAt = oldMs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 3, watchedAt = oldMs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 3, episode = 8, watchedAt = oldMs)
        )
        val watchedFlow = MutableStateFlow(initialWatched)
        every { vm.watchProgressRepository.allProgress } returns MutableStateFlow(emptyList())
        every { vm.watchProgressRepository.observeNextUpSeeds() } returns MutableStateFlow(listOf(furthestSeed))
        every { vm.watchProgressRepository.observeRemoteProgressLoaded() } returns MutableStateFlow(true)
        every { vm.watchProgressRepository.watchedItems } returns watchedFlow
        every { vm.watchProgressRepository.activeProviderContinueWatchingCutoffEpochMs(any(), any()) } returns (nowMs - 30L * 86_400_000L)
        every { vm.watchProgressRepository.shouldUseAsNextUpSeed(any(), any()) } returns true
        coEvery { vm.watchProgressRepository.prepareNextUpSeed(any()) } answers { firstArg() }
        coEvery { vm.watchProgressRepository.getWatchedShowEpisodes() } returns mapOf(
            jannId to setOf(1 to 1, 1 to 2, 1 to 3, 3 to 8)
        )
        coEvery { vm.watchProgressRepository.getShowIdSiblings() } returns emptyMap()
        every { holder.fullyWatchedSeriesIds } returns MutableStateFlow(setOf(jannId))
        every { vm.traktSettingsDataStore.continueWatchingDaysCap } returns MutableStateFlow(30)
        every { vm.traktSettingsDataStore.dismissedNextUpKeys } returns MutableStateFlow(emptySet())
        every { vm.layoutPreferenceDataStore.showUnairedNextUp } returns MutableStateFlow(false)
        every { vm.layoutPreferenceDataStore.nextUpFromFurthestEpisode } returns MutableStateFlow(true)
        every { vm.layoutPreferenceDataStore.continueWatchingSortMode } returns MutableStateFlow(ContinueWatchingSortMode.DEFAULT)
        every { vm.layoutPreferenceDataStore.separateNextUpRow } returns MutableStateFlow(false)
        every { vm.layoutPreferenceDataStore.nextUpRowPosition } returns MutableStateFlow(NextUpRowPosition.BELOW_CONTINUE_WATCHING)
        every { vm.layoutPreferenceDataStore.pornSafeMode } returns MutableStateFlow(false)
        coEvery { vm.cwEnrichmentCache.getNextUpSnapshot() } returns emptyList()
        coEvery { vm.cwEnrichmentCache.getInProgressSnapshot() } returns emptyList()

        vm.cwMetaCache["series:$jannId"] = summary(jannId).copy(
            name = "Jann",
            releaseInfo = "2019-2021",
            status = "Ended",
            videos = listOf(
                CwVideoSummary("$jannId:1:1", "The Big House", "2019-03-20T00:00:00Z", null, 1, 1, null, true),
                CwVideoSummary("$jannId:1:2", "Weeknd Warriors", "2019-03-27T00:00:00Z", null, 1, 2, null, true),
                CwVideoSummary("$jannId:1:3", "You've Been Served", "2019-04-03T00:00:00Z", null, 1, 3, null, true),
                CwVideoSummary("$jannId:3:8", "No Place Like Home", "2021-11-15T00:00:00Z", null, 3, 8, null, true)
            )
        )

        vm.loadContinueWatchingPipeline()
        withTimeout(6_000L) {
            while (vm.uiState.value.continueWatchingItems.none {
                it is ContinueWatchingItem.NextUp && it.info.contentId == jannId &&
                    it.info.season == 1 && it.info.episode == 2
            }) delay(20L)
        }

        // User finishes re-watching S1E2 -> Continue Watching must advance to S1E3.
        watchedFlow.value = listOf(
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 1, watchedAt = nowMs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 2, watchedAt = nowMs + 1_800_000L),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 1, episode = 3, watchedAt = oldMs),
            com.nuvio.tv.domain.model.WatchedItem(jannId, "series", "Jann", season = 3, episode = 8, watchedAt = oldMs)
        )
        withTimeout(6_000L) {
            while (vm.uiState.value.continueWatchingItems.none {
                it is ContinueWatchingItem.NextUp && it.info.contentId == jannId &&
                    it.info.season == 1 && it.info.episode == 3
            }) delay(20L)
        }

        vm.cwPipelineJob?.cancel()
        vm.cwPipelineJob?.join()
        Unit
    }
}
