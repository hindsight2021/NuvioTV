package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.R
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.data.local.AutoSkipSegmentType
import com.nuvio.tv.data.repository.SkipInterval
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.resolveContentLanguage
import com.nuvio.tv.domain.model.normalizeLanguageCode
import com.nuvio.tv.data.local.AudioLanguageOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun PlayerRuntimeController.fetchMetaDetails(id: String?, type: String?) {
    if (id.isNullOrBlank() || type.isNullOrBlank()) return

    metaFetchJob = scope.launch {
        when (
            val result = metaRepository.getMetaFromAllAddons(type = type, id = id)
                .first { it !is NetworkResult.Loading }
        ) {
            is NetworkResult.Success -> {
                applyMetaDetails(result.data)
            }
            is NetworkResult.Error -> {
            }
            NetworkResult.Loading -> {
            }
        }
    }

    scope.launch {
        enrichDescriptionFromTmdb(id, type)
    }
}

internal fun PlayerRuntimeController.initializeCloudPlaybackSequence() {
    val playbackContext = cloudPlaybackContext ?: return
    metaVideos = playbackContext.asVideos()
    val currentFile = playbackContext.currentFile ?: return
    currentVideoId = playbackContext.videoId(currentFile)
    currentSeason = 1
    currentEpisode = playbackContext.currentIndex + 1
    currentEpisodeTitle = currentFile.name
    _uiState.update {
        it.copy(
            currentVideoId = currentVideoId,
            currentSeason = currentSeason,
            currentEpisode = currentEpisode,
            currentEpisodeTitle = currentEpisodeTitle
        )
    }
    recomputeNextEpisode(resetVisibility = false)
}

internal fun PlayerRuntimeController.applyMetaDetails(meta: Meta) {
    metaVideos = meta.videos
    metaGenres = meta.genres
    metaCountry = meta.country
    // Fill in content language from meta if not provided via navigation args.
    if (contentLanguage == null) {
        contentLanguage = meta.resolveContentLanguage()
    }
    val description = resolveDescription(meta)

    recomputeNextEpisode(resetVisibility = false)
    _uiState.update { state ->
        val hasRichCast = state.castMembers.any { it.photo != null }
        val newCast = if (!hasRichCast && meta.castMembers.isNotEmpty()) meta.castMembers else state.castMembers
        state.copy(
            description = description ?: state.description,
            castMembers = newCast,
            isNextEpisodeMetadataResolved = true
        )
    }
}

internal fun PlayerRuntimeController.resolveDescription(meta: Meta): String? {
    val type = contentType
    if (type in listOf("series", "tv") && currentSeason != null && currentEpisode != null) {
        val episodeOverview = meta.videos.firstOrNull { video ->
            video.season == currentSeason && video.episode == currentEpisode
        }?.overview
        if (!episodeOverview.isNullOrBlank()) return episodeOverview
    }

    return meta.description
}

internal fun PlayerRuntimeController.updateEpisodeDescription() {
    val overview = metaVideos.firstOrNull { video ->
        video.season == currentSeason && video.episode == currentEpisode
    }?.overview

    // Always update description when switching episodes - clear stale description and trivia
    cancelPauseTriviaSlideshow()
    _uiState.update {
        it.copy(
            description = overview,
            pauseTriviaFacts = emptyList(),
            pauseTriviaSlides = emptyList(),
            pauseTriviaActiveIndex = 0,
            pauseTriviaIsGeneratingArt = false
        )
    }

    // Push episode metadata to the MediaSession so Google Home shows the new episode.
    updateMediaSessionMetadata()

    // Cloud library IDs belong to the provider, not TMDB.
    if (!contentType.equals("cloud", ignoreCase = true)) {
        scope.launch {
            enrichDescriptionFromTmdb(contentId, contentType)
        }
    }
}

private suspend fun PlayerRuntimeController.enrichDescriptionFromTmdb(id: String?, type: String?) {
    if (id.isNullOrBlank() || type.isNullOrBlank()) return
    val settings = tmdbSettingsDataStore.settings.first()
    if (!settings.enabled || !settings.useBasicInfo) return

    val tmdbId = runCatching { tmdbService.ensureTmdbId(id, type) }.getOrNull() ?: return
    val contentType = when (type.lowercase()) {
        "series", "tv" -> ContentType.SERIES
        else -> ContentType.MOVIE
    }
    val enrichment = runCatching {
        tmdbMetadataService.fetchEnrichment(
            tmdbId = tmdbId,
            contentType = contentType,
            language = settings.language
        )
    }.getOrNull() ?: return

    val isSeries = type.lowercase() in listOf("series", "tv")
    val season = currentSeason
    val episode = currentEpisode

    // For series, try to get episode-level overview, title, thumbnail, runtime, and rating from TMDB.
    val nextSeasonForTmdb = _uiState.value.nextEpisode?.season
    val seasonNumbersToFetch = buildList {
        if (season != null) add(season)
        if (nextSeasonForTmdb != null && nextSeasonForTmdb != season) add(nextSeasonForTmdb)
    }
    val seasonEpisodeEnrichments = if (isSeries && seasonNumbersToFetch.isNotEmpty()) {
        runCatching {
            tmdbMetadataService.fetchEpisodeEnrichment(
                tmdbId = tmdbId,
                seasonNumbers = seasonNumbersToFetch,
                language = settings.language
            )
        }.getOrNull().orEmpty()
    } else emptyMap()
    val episodeEnrichment = if (season != null && episode != null) {
        seasonEpisodeEnrichments[season to episode]
    } else null

    // Also enrich next episode card metadata (HD thumbnail, overview, runtime, rating) from the already-fetched TMDB season map.
    val currentNext = _uiState.value.nextEpisode
    if (isSeries && currentNext != null) {
        val nextEnrichment = seasonEpisodeEnrichments[currentNext.season to currentNext.episode]
        if (nextEnrichment != null) {
            val enrichedNext = currentNext.copy(
                title = if (settings.useBasicInfo && !nextEnrichment.title.isNullOrBlank()) nextEnrichment.title else currentNext.title,
                overview = if (settings.useBasicInfo && !nextEnrichment.overview.isNullOrBlank()) {
                    nextEnrichment.overview
                } else {
                    currentNext.overview
                },
                thumbnail = if (settings.useArtwork && !nextEnrichment.thumbnail.isNullOrBlank()) {
                    nextEnrichment.thumbnail
                } else {
                    currentNext.thumbnail ?: nextEnrichment.thumbnail
                },
                runtimeMinutes = currentNext.runtimeMinutes ?: nextEnrichment.runtimeMinutes,
                rating = currentNext.rating ?: nextEnrichment.rating
            )
            if (enrichedNext != currentNext) {
                applyRecomputedNextEpisode(enrichedNext, resetVisibility = false)
            }
        }
    }

    val tmdbDescription = episodeEnrichment?.overview ?: enrichment.description
    if (settings.useBasicInfo && !tmdbDescription.isNullOrBlank()) {
        _uiState.update { it.copy(description = tmdbDescription) }
    }

    // Enrich title from TMDB (localized).
    if (settings.useBasicInfo) {
        val tmdbTitle = enrichment.localizedTitle
        if (!tmdbTitle.isNullOrBlank()) {
            _uiState.update { it.copy(title = tmdbTitle) }
        }
    }

    // Enrich logo & backdrop gallery from TMDB for the pause slideshow.
    val enrichedBackdrops = buildList {
        episodeEnrichment?.thumbnail?.takeIf { it.isNotBlank() }?.let { add(it) }
        enrichment.backdrops.forEach { url ->
            if (url.isNotBlank() && url !in this) add(url)
        }
        enrichment.backdrop?.takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
    }
    if (enrichedBackdrops.isNotEmpty()) {
        _uiState.update { state ->
            val merged = (enrichedBackdrops + state.backdropGallery + listOfNotNull(state.backdrop))
                .filter { it.isNotBlank() }
                .distinct()
                .take(8)
            state.copy(
                backdrop = state.backdrop ?: merged.firstOrNull(),
                backdropGallery = merged
            )
        }
    }

    if (settings.useArtwork) {
        val tmdbLogo = enrichment.logo
        if (!tmdbLogo.isNullOrBlank()) {
            _uiState.update { it.copy(logo = tmdbLogo) }
        }
    }

    // Also enrich episode title from TMDB if available.
    if (settings.useBasicInfo) {
        val tmdbEpisodeTitle = episodeEnrichment?.title
        if (!tmdbEpisodeTitle.isNullOrBlank()) {
            _uiState.update { it.copy(currentEpisodeTitle = tmdbEpisodeTitle) }
        }
    }

    // Enrich cast from TMDB if addon didn't provide rich cast.
    if (settings.useBasicInfo && enrichment.castMembers.isNotEmpty()) {
        _uiState.update { state ->
            val hasRichCast = state.castMembers.any { it.photo != null }
            if (!hasRichCast) state.copy(castMembers = enrichment.castMembers)
            else state
        }
    }

    // Fill in content language from TMDB if still unknown, so "original
    // audio" can resolve correctly even when the addon meta lacks it.
    if (contentLanguage == null) {
        val tmdbLang = normalizeLanguageCode(enrichment.language)
        if (tmdbLang != null) {
            contentLanguage = tmdbLang
            val hasUserAudioSelection = persistedTrackPreference?.audio != null
            if (!hasUserAudioSelection) {
                val playerSettings = playerSettingsDataStore.playerSettings.first()
                if (playerSettings.preferredAudioLanguage == AudioLanguageOption.ORIGINAL) {
                    val resolved = resolvePreferredAudioLanguages(
                        preferredAudioLanguage = playerSettings.preferredAudioLanguage,
                        secondaryPreferredAudioLanguage = playerSettings.secondaryPreferredAudioLanguage,
                        deviceLanguages = resolveDeviceAudioLanguages(),
                        contentOriginalLanguage = tmdbLang
                    )
                    if (resolved.isNotEmpty()) {
                        _exoPlayer?.let { player ->
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setPreferredAudioLanguages(*resolved.toTypedArray())
                                .build()
                        }
                        if (isUsingMpvEngine()) {
                            mpvPreferredAudioLanguages = resolved
                            mpvView?.applyAudioLanguagePreferences(resolved)
                        }
                    }
                }
            }
        }
    }

    // Refresh MediaSession metadata with TMDB-enriched title / artwork.
    updateMediaSessionMetadata()
}

internal fun PlayerRuntimeController.recomputeNextEpisode(resetVisibility: Boolean) {
    if (com.nuvio.tv.core.playlist.PlaylistManager.hasQueuedItem()) {
        val queued = com.nuvio.tv.core.playlist.PlaylistManager.peekNext()
        if (queued != null) {
            val resolvedVideoId = queued.videoId ?: if (queued.season != null && queued.episode != null) {
                "${queued.contentId}:${queued.season}:${queued.episode}"
            } else {
                queued.contentId
            }
            val titleText = if (queued.seriesTitle != null) "${queued.seriesTitle}: ${queued.title}" else queued.title
            val nextVideo = com.nuvio.tv.domain.model.Video(
                id = resolvedVideoId,
                title = titleText,
                released = null,
                thumbnail = queued.thumbnail,
                season = queued.season,
                episode = queued.episode,
                overview = null
            )
            nextEpisodeVideo = nextVideo
            val nextInfo = NextEpisodeInfo(
                videoId = resolvedVideoId,
                season = queued.season ?: 1,
                episode = queued.episode ?: 1,
                title = titleText,
                thumbnail = queued.thumbnail,
                overview = null,
                released = null,
                hasAired = true,
                unairedMessage = null,
                isOtherType = queued.mediaType !in listOf("series", "tv")
            )
            applyRecomputedNextEpisode(nextInfo, resetVisibility)
            return
        }
    }

    val normalizedType = contentType?.lowercase()
    if (normalizedType !in listOf("series", "tv", "other", "cloud")) {
        nextEpisodeVideo = null
        clearNextEpisodeAndCancelPostPlay()
        return
    }

    if (normalizedType == "other" || normalizedType == "cloud") {
        val currentId = currentVideoId
        val idx = if (currentId != null) metaVideos.indexOfFirst { it.id == currentId } else -1
        val resolvedNext = if (idx >= 0 && idx < metaVideos.size - 1) metaVideos[idx + 1] else null
        nextEpisodeVideo = resolvedNext
        if (resolvedNext == null) {
            clearNextEpisodeAndCancelPostPlay()
            return
        }
        val nextInfo = NextEpisodeInfo(
            videoId = resolvedNext.id,
            season = resolvedNext.season ?: 1,
            episode = resolvedNext.episode ?: (idx + 2),
            title = resolvedNext.title,
            thumbnail = resolvedNext.thumbnail,
            overview = resolvedNext.overview,
            released = resolvedNext.released,
            hasAired = true,
            unairedMessage = null,
            isOtherType = normalizedType == "other" || normalizedType == "cloud"
        )
        applyRecomputedNextEpisode(nextInfo, resetVisibility)
        return
    }

    val season = currentSeason
    val episode = currentEpisode
    if (season == null || episode == null) {
        nextEpisodeVideo = null
        clearNextEpisodeAndCancelPostPlay()
        return
    }

    val isChannelActive = com.nuvio.tv.core.playlist.PlaylistManager.isChannelActiveFor(contentId, currentVideoId)
    val playlistNextVideo = if (isChannelActive) {
        val q = com.nuvio.tv.core.playlist.PlaylistManager.queue.value
        val matchIdx = q.indexOfFirst {
            (currentVideoId != null && it.videoId != null && it.videoId == currentVideoId) ||
            (!contentId.isNullOrBlank() && it.contentId == contentId && it.season == season && it.episode == episode)
        }
        val nextItem = if (matchIdx >= 0 && matchIdx + 1 < q.size) {
            q[matchIdx + 1]
        } else if (matchIdx >= 0 && com.nuvio.tv.core.playlist.PlaylistManager.channelMode.value == com.nuvio.tv.core.playlist.ChannelMode.RANDOM_SHUFFLE && q.isNotEmpty()) {
            q.first()
        } else null

        if (nextItem != null) {
            metaVideos.firstOrNull { it.id == nextItem.videoId }
                ?: metaVideos.firstOrNull {
                    it.season == nextItem.season &&
                    it.episode == nextItem.episode &&
                    (contentId == null || nextItem.contentId == contentId)
                }
                ?: com.nuvio.tv.domain.model.Video(
                    id = nextItem.videoId ?: "${nextItem.contentId}:${nextItem.season}:${nextItem.episode}",
                    title = nextItem.title,
                    released = null,
                    thumbnail = nextItem.thumbnail,
                    season = nextItem.season,
                    episode = nextItem.episode,
                    overview = null
                )
        } else null
    } else null

    val resolvedNext = if (isChannelActive && playlistNextVideo != null) {
        playlistNextVideo
    } else {
        PlayerNextEpisodeRules.resolveNextEpisode(
            videos = metaVideos,
            currentSeason = season,
            currentEpisode = episode
        )
    }

    nextEpisodeVideo = resolvedNext
    if (resolvedNext == null) {
        clearNextEpisodeAndCancelPostPlay()
        return
    }

    val hasAired = PlayerNextEpisodeRules.hasEpisodeAired(resolvedNext.released)
    val resolvedSeason = resolvedNext.season ?: return
    val resolvedEpisode = resolvedNext.episode ?: return
    val seasonArc = computeSeasonArc(
        videos = metaVideos,
        currentSeason = season,
        nextSeason = resolvedSeason,
        nextEpisode = resolvedEpisode
    )
    val existingNext = _uiState.value.nextEpisode?.takeIf { it.videoId == resolvedNext.id }
    val nextInfo = NextEpisodeInfo(
        videoId = resolvedNext.id,
        season = resolvedSeason,
        episode = resolvedEpisode,
        title = resolvedNext.title.takeIf { it.isNotBlank() } ?: existingNext?.title.orEmpty(),
        thumbnail = resolvedNext.thumbnail ?: existingNext?.thumbnail,
        overview = resolvedNext.overview?.takeIf { it.isNotBlank() } ?: existingNext?.overview,
        released = resolvedNext.released,
        hasAired = hasAired,
        unairedMessage = if (hasAired) {
            null
        } else {
            context.getString(com.nuvio.tv.R.string.next_episode_not_aired_yet)
        },
        runtimeMinutes = resolvedNext.runtime ?: existingNext?.runtimeMinutes,
        rating = resolvedNext.rating ?: existingNext?.rating,
        seasonTotalEpisodes = seasonArc?.seasonTotalEpisodes,
        remainingInSeason = seasonArc?.remainingInSeason,
        isSeasonFinale = seasonArc?.isSeasonFinale == true,
        isNewSeasonPremiere = seasonArc?.isNewSeasonPremiere == true
    )
    applyRecomputedNextEpisode(nextInfo, resetVisibility)
}

private fun PlayerRuntimeController.clearNextEpisodeAndCancelPostPlay() {
    val mode = _uiState.value.postPlayMode
    if (mode != null) {
        resetPostPlayOverlayState(clearEpisode = true)
        return
    }
    _uiState.update {
        it.copy(
            nextEpisode = null,
            postPlayDismissedForCurrentEpisode = false,
        )
    }
}

private fun PlayerRuntimeController.applyRecomputedNextEpisode(
    nextInfo: NextEpisodeInfo,
    resetVisibility: Boolean,
) {
    val previousState = _uiState.value
    val previousNextEpisode = previousState.nextEpisode
    val previousMode = previousState.postPlayMode
    if (previousMode is PostPlayMode.StillWatching &&
        previousNextEpisode != null &&
        previousNextEpisode.videoId != nextInfo.videoId
    ) {
        resetPostPlayOverlayState(clearEpisode = true)
        return
    }
    _uiState.update { state ->
        val sameEpisode = state.nextEpisode?.videoId == nextInfo.videoId
        val shouldResetVisibility = resetVisibility || !sameEpisode
        val updatedMode = if (shouldResetVisibility) {
            null
        } else {
            state.postPlayMode?.copyWithNextEpisode(nextInfo)
        }
        state.copy(
            nextEpisode = nextInfo,
            postPlayMode = updatedMode,
            postPlayDismissedForCurrentEpisode =
                if (shouldResetVisibility && !state.postPlayDismissedForCurrentEpisode) false
                else state.postPlayDismissedForCurrentEpisode,
        )
    }
}

internal fun PlayerRuntimeController.resetPostPlayOverlayState(clearEpisode: Boolean = false) {
    nextEpisodeAutoPlayJob?.cancel()
    nextEpisodeAutoPlayJob = null
    nextEpisodeAutoPlaySkipWait?.cancel()
    nextEpisodeAutoPlaySkipWait = null
    nextEpisodeCountdownPaused.value = false
    nextEpisodePlayImmediatelyOnResolve = false
    stillWatchingPromptJob?.cancel()
    stillWatchingPromptJob = null
    _uiState.update { state ->
        state.copy(
            nextEpisode = if (clearEpisode) null else state.nextEpisode,
            postPlayMode = null,
            postPlayDismissedForCurrentEpisode = false,
            endCreditsNextEpisodeHeld = false,
            nextEpisodeStreamTelemetry = if (clearEpisode) null else state.nextEpisodeStreamTelemetry,
        )
    }
    if (clearEpisode) {
        nextEpisodeVideo = null
        preResolveNextEpisodeJob?.cancel()
        preResolveNextEpisodeJob = null
        preResolvedNextStream = null
        preResolvedNextVideoId = null
        preWarmJob?.cancel()
        preWarmJob = null
        preWarmedTargetKey = null
        com.nuvio.tv.core.player.NextEpisodePreWarmer.resetStatus()
    }
}

internal fun PlayerRuntimeController.evaluatePostPlayOverlayVisibility(positionMs: Long, durationMs: Long) {
    if (_playbackTimeline.value.isLive) return
    if (!hasRenderedFirstFrame) return
    // Short debrid/error clips must never arm next-episode auto-play (see #2819).
    // Prefer the largest known duration; the per-poll value can drop transiently.
    val effectiveDurationEarly = maxOf(durationMs, lastKnownDuration)
    if (isShortPlaceholderDuration(effectiveDurationEarly)) return
    // Act only after this stream has reported a position away from its end.
    if (!endDetectionArmed) {
        if (!PlayerNextEpisodeRules.isAwayFromEnd(
                positionMs = positionMs,
                durationMs = effectiveDurationEarly,
                skipIntervals = skipIntervals,
                thresholdMode = nextEpisodeThresholdModeSetting,
                thresholdPercent = nextEpisodeThresholdPercentSetting,
                thresholdMinutesBeforeEnd = nextEpisodeThresholdMinutesBeforeEndSetting
            )
        ) return
        endDetectionArmed = true
    }
    if (!_uiState.value.error.isNullOrBlank()) return

    val state = _uiState.value
    if (state.nextEpisode == null || nextEpisodeVideo == null || state.nextEpisode.hasAired == false) {
        val remainingMsNoNext = effectiveDurationEarly - positionMs
        if (speculativePreWarmEnabledSetting && remainingMsNoNext in 1..90_000L) {
            preWarmQueuedOrAutopilotIfNeeded()
        }
        if (autopilotEnabledSetting) {
            val effectiveDuration = effectiveDurationEarly
            val shouldShow = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
                positionMs = positionMs,
                durationMs = effectiveDuration,
                skipIntervals = skipIntervals,
                thresholdMode = nextEpisodeThresholdModeSetting,
                thresholdPercent = nextEpisodeThresholdPercentSetting,
                thresholdMinutesBeforeEnd = nextEpisodeThresholdMinutesBeforeEndSetting
            )
            if (shouldShow) {
                checkAndTriggerAutopilotIfNeeded()
            }
        } else if (state.postPlayMode != null) {
            _uiState.update { it.copy(postPlayMode = null) }
        }
        return
    }

    // Pre-resolve next episode stream in background when approaching the end (within 90s)
    val effectiveDuration = effectiveDurationEarly
    val remainingMs = effectiveDuration - positionMs
    if (state.nextEpisode.hasAired && remainingMs in 1..90_000L) {
        preResolveNextEpisodeStreamIfNeeded(nextEpisodeVideo!!)
    }

    if (state.postPlayMode != null || state.postPlayDismissedForCurrentEpisode) return

    val shouldShow = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
        positionMs = positionMs,
        durationMs = effectiveDuration,
        skipIntervals = skipIntervals,
        thresholdMode = nextEpisodeThresholdModeSetting,
        thresholdPercent = nextEpisodeThresholdPercentSetting,
        thresholdMinutesBeforeEnd = nextEpisodeThresholdMinutesBeforeEndSetting
    )

    if (!shouldShow) return

    if (_uiState.value.postPlayDismissedForCurrentEpisode) return

    val shouldEnterStillWatching = shouldEnterStillWatchingPrompt(
        stillWatchingEnabled = stillWatchingEnabledSetting,
        autoPlayNextEpisodeEnabled = streamAutoPlayNextEpisodeEnabledSetting,
        nextEpisodeHasAired = state.nextEpisode.hasAired,
        consecutiveAutoPlayCount = consecutiveAutoPlayCount,
        threshold = stillWatchingEpisodeThresholdSetting,
    )

    if (shouldEnterStillWatching) {
        enterStillWatchingPromptMode()
    } else {
        _uiState.update {
            val telemetry = it.nextEpisodeStreamTelemetry
            it.copy(
                postPlayMode = PostPlayMode.AutoPlay(
                    nextEpisode = state.nextEpisode,
                    sourceName = telemetry?.sourceName,
                    streamQualityTags = telemetry?.qualityTags.orEmpty(),
                )
            )
        }
        if (state.nextEpisode.hasAired && streamAutoPlayNextEpisodeEnabledSetting) {
            playNextEpisode()
        }
    }
}

internal fun PlayerRuntimeController.showStreamSourceIndicator(stream: Stream) {
    val chosenSource = (stream.name?.takeIf { it.isNotBlank() } ?: stream.addonName).trim()
    if (chosenSource.isBlank()) return

    hideStreamSourceIndicatorJob?.cancel()
    _uiState.update {
        it.copy(
            showStreamSourceIndicator = true,
            streamSourceIndicatorText = "Source: $chosenSource"
        )
    }
    hideStreamSourceIndicatorJob = scope.launch {
        delay(2200)
        _uiState.update { it.copy(showStreamSourceIndicator = false) }
    }
}

internal fun PlayerRuntimeController.updateActiveSkipInterval(positionMs: Long) {
    if (skipIntervals.isEmpty()) {
        if (_uiState.value.activeSkipInterval != null) {
            _uiState.update { it.copy(activeSkipInterval = null, skipIntervalDismissed = false) }
        }
        return
    }

    // Don't evaluate skip intervals until player settings are loaded from DataStore.
    // Without this, autoSkipSegmentTypes is empty on first iterations, causing the
    // skip button to appear instead of auto-skipping.
    if (!playerSettingsInitialized) return

    val active = nextActiveSkipInterval(skipIntervals, positionMs)
    val currentActive = _uiState.value.activeSkipInterval

    if (active != null) {
        val targetsPostCredits = active.followingPostCreditsScene(skipIntervals, currentPlaybackDurationMs()) != null
        if (currentActive != active || targetsPostCredits != _uiState.value.activeSkipTargetsPostCredits) {
            lastActiveSkipType = active.type
            _uiState.update { it.copy(
                activeSkipInterval = active,
                activeSkipTargetsPostCredits = targetsPostCredits,
                skipIntervalDismissed = false
            ) }
        }
        val segmentType = AutoSkipSegmentType.fromSkipIntervalType(active.type)
        val activeKey = active.autoSkipKey()
        if (
            segmentType != null &&
            segmentType in autoSkipSegmentTypes &&
            activeKey !in autoSkippedIntervalKeys
        ) {
            autoSkippedIntervalKeys.add(activeKey)
            skipInterval(active)
        }
    } else if (currentActive != null) {
        _uiState.update { it.copy(activeSkipInterval = null, skipIntervalDismissed = false) }
    }
}

private fun SkipInterval.autoSkipKey(): String =
    "$provider:$type:$startTime:$endTime"

internal fun PlayerRuntimeController.tryShowParentalGuide() {
    val state = _uiState.value
    if (!state.parentalGuideHasShown && state.parentalWarnings.isNotEmpty() && !playbackStartedForParentalGuide) {
        playbackStartedForParentalGuide = true
        _uiState.update { it.copy(showParentalGuide = true, parentalGuideHasShown = true) }
    }
}

internal fun PlayerRuntimeController.fetchParentalGuide(id: String?, type: String?, season: Int?, episode: Int?) {
    if (!parentalGuideEnabled) return
    if (id.isNullOrBlank()) return

    val imdbId = id.split(":").firstOrNull()?.takeIf { it.startsWith("tt") }
        ?: type?.let { metaRepository.getCachedMeta(it, id)?.imdbId }?.takeIf { it.startsWith("tt") }
        ?: return

    scope.launch {
        val guide = parentalGuideRepository.getParentalGuide(imdbId) ?: return@launch

        val labels = mapOf(
            "nudity" to context.getString(R.string.parental_nudity),
            "violence" to context.getString(R.string.parental_violence),
            "profanity" to context.getString(R.string.parental_profanity),
            "alcohol" to context.getString(R.string.parental_alcohol),
            "frightening" to context.getString(R.string.parental_frightening)
        )
        val severityOrder = mapOf(
            "severe" to 0, "moderate" to 1, "mild" to 2
        )

        val entries = listOfNotNull(
            guide.nudity?.let { "nudity" to it },
            guide.violence?.let { "violence" to it },
            guide.profanity?.let { "profanity" to it },
            guide.alcohol?.let { "alcohol" to it },
            guide.frightening?.let { "frightening" to it }
        )

        val warnings = entries
            .sortedBy { severityOrder[it.second.lowercase()] ?: 3 }
            .map {
                val localizedSeverity = when (it.second.lowercase()) {
                    "severe" -> context.getString(R.string.parental_severity_severe)
                    "moderate" -> context.getString(R.string.parental_severity_moderate)
                    "mild" -> context.getString(R.string.parental_severity_mild)
                    else -> it.second
                }
                ParentalWarning(label = labels[it.first] ?: it.first, severity = localizedSeverity)
            }
            .take(5)

        _uiState.update {
            it.copy(
                parentalWarnings = warnings,
                showParentalGuide = false,
                parentalGuideHasShown = false
            )
        }

        if (_uiState.value.isPlaying) {
            tryShowParentalGuide()
        }
    }
}
