package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.core.autopilot.AutopilotCandidate
import com.nuvio.tv.core.autopilot.AutopilotContinuityAnnouncer
import com.nuvio.tv.core.autopilot.ContinuityAnnouncement
import com.nuvio.tv.core.autopilot.ContinuityShowItem
import com.nuvio.tv.core.playlist.PlaylistItem
import com.nuvio.tv.core.playlist.PlaylistManager
import com.nuvio.tv.domain.model.Video
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

internal fun PlayerRuntimeController.buildJustWatchedContinuityItem(): ContinuityShowItem {
    val state = _uiState.value
    val show = state.contentName?.takeIf { it.isNotBlank() }
        ?: state.title.takeIf { it.isNotBlank() }
        ?: title
    return ContinuityShowItem(
        show = show,
        season = currentSeason,
        episode = currentEpisode,
        episodeTitle = currentEpisodeTitle,
        overview = state.description,
    )
}

internal fun PlaylistItem.toContinuityShowItem(): ContinuityShowItem = ContinuityShowItem(
    show = seriesTitle?.takeIf { it.isNotBlank() } ?: title,
    season = season,
    episode = episode,
    episodeTitle = if (!seriesTitle.isNullOrBlank()) title else null,
    overview = null,
)

internal fun AutopilotCandidate.toContinuityShowItem(): ContinuityShowItem = ContinuityShowItem(
    show = title,
    season = season,
    episode = episode,
    episodeTitle = episodeTitle,
    overview = episodeDescription,
)

internal fun PlayerRuntimeController.resolveComingUpAfterForSameShow(nextVideo: Video): ContinuityShowItem? {
    val queuedAfter = PlaylistManager.peekAfterNext()
    if (queuedAfter != null) {
        return queuedAfter.toContinuityShowItem()
    }
    val episodesList = _uiState.value.episodes
    if (episodesList.isNotEmpty()) {
        val idx = episodesList.indexOfFirst {
            it.id == nextVideo.id ||
                (it.season == nextVideo.season && it.episode == nextVideo.episode)
        }
        val after = if (idx >= 0) episodesList.getOrNull(idx + 1) else null
        if (after != null) {
            val show = _uiState.value.contentName?.takeIf { it.isNotBlank() }
                ?: _uiState.value.title.takeIf { it.isNotBlank() }
                ?: title
            return ContinuityShowItem(
                show = show,
                season = after.season,
                episode = after.episode,
                episodeTitle = after.title,
                overview = after.overview,
            )
        }
    }
    return null
}

private fun continuityKey(
    justWatched: ContinuityShowItem?,
    upNext: ContinuityShowItem?,
    comingUpAfter: ContinuityShowItem?,
): String = listOf(justWatched, upNext, comingUpAfter).joinToString("|") {
    "${it?.show.orEmpty()}:${it?.season}:${it?.episode}:${it?.episodeTitle.orEmpty()}"
}

/**
 * Starts pre-synthesizing the BBC continuity MP3 on CT 111 during the countdown so
 * there is zero waiting when the episode ends. Strictly no-op unless Autopilot is ON.
 */
internal fun PlayerRuntimeController.prefetchContinuityAnnouncementIfAutopilot(
    upNext: ContinuityShowItem,
    comingUpAfter: ContinuityShowItem?,
) {
    if (!autopilotEnabledSetting) return
    val justWatched = buildJustWatchedContinuityItem()
    val key = continuityKey(justWatched, upNext, comingUpAfter)
    if (continuityPrefetchKey == key && continuityPrefetchDeferred != null) return

    continuityPrefetchKey = key
    val deferred = CompletableDeferred<ContinuityAnnouncement?>()
    continuityPrefetchDeferred = deferred

    scope.launch(Dispatchers.IO) {
        val fetched = runCatching {
            AutopilotContinuityAnnouncer.fetchAnnouncement(justWatched, upNext, comingUpAfter)
        }.getOrNull()
        deferred.complete(fetched)
    }
}

internal fun PlayerRuntimeController.pausePlayerForContinuityInterlude() {
    runCatching { _exoPlayer?.playWhenReady = false }
    runCatching { mpvView?.setPaused(true) }
}

/**
 * Plays the BBC-style AI continuity announcement between episodes, ONLY when Autopilot is enabled.
 * Pressing OK/Skip completes [continuitySkipSignal] immediately so the next episode loads right away.
 */
internal suspend fun PlayerRuntimeController.runAutopilotContinuityInterlude(
    nextInfo: NextEpisodeInfo,
    upNext: ContinuityShowItem,
    comingUpAfter: ContinuityShowItem?,
) {
    if (!autopilotEnabledSetting) return

    val justWatched = buildJustWatchedContinuityItem()
    val key = continuityKey(justWatched, upNext, comingUpAfter)
    val skipSignal = CompletableDeferred<Unit>()
    continuitySkipSignal?.complete(Unit)
    continuitySkipSignal = skipSignal

    pausePlayerForContinuityInterlude()

    val upNextLabel = AutopilotContinuityAnnouncer.formatShowLabel(upNext) ?: nextInfo.title
    val comingUpLabel = AutopilotContinuityAnnouncer.formatShowLabel(comingUpAfter)

    _uiState.update {
        it.copy(
            postPlayMode = PostPlayMode.ContinuityAnnouncement(
                nextEpisode = nextInfo,
                script = "Standing by for continuity...",
                upNextLabel = upNextLabel,
                comingUpLabel = comingUpLabel,
                loading = true,
            ),
            playbackEnded = false,
        )
    }

    try {
        val cachedDeferred = if (continuityPrefetchKey == key) continuityPrefetchDeferred else null
        val announcement = (if (cachedDeferred != null) {
            withTimeoutOrNull(14_000L) { cachedDeferred.await() }
        } else {
            null
        }) ?: AutopilotContinuityAnnouncer.fetchAnnouncement(justWatched, upNext, comingUpAfter)

        if (skipSignal.isCompleted || !autopilotEnabledSetting) return

        _uiState.update {
            it.copy(
                postPlayMode = PostPlayMode.ContinuityAnnouncement(
                    nextEpisode = nextInfo,
                    script = announcement.script,
                    upNextLabel = announcement.upNextLabel,
                    comingUpLabel = announcement.comingUpLabel,
                    voice = announcement.voice,
                    loading = false,
                ),
            )
        }

        AutopilotContinuityAnnouncer.playAndAwait(
            context = context,
            announcement = announcement,
            skipSignal = skipSignal,
        )
    } finally {
        if (continuitySkipSignal === skipSignal) {
            continuitySkipSignal = null
        }
        continuityPrefetchKey = null
        continuityPrefetchDeferred = null
        _uiState.update { state ->
            if (state.postPlayMode is PostPlayMode.ContinuityAnnouncement) {
                state.copy(postPlayMode = null)
            } else {
                state
            }
        }
    }
}

internal fun PlayerRuntimeController.skipContinuityAnnouncement() {
    continuitySkipSignal?.complete(Unit)
}

internal fun PlayerRuntimeController.cancelContinuityAnnouncement() {
    continuitySkipSignal?.complete(Unit)
    continuitySkipSignal = null
    continuityTransitionJob?.cancel()
    continuityTransitionJob = null
    continuityPrefetchKey = null
    continuityPrefetchDeferred = null
}
