package com.nuvio.tv.ui.screens.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.music.DjConsoleTelemetry
import com.nuvio.tv.core.music.EclipseAlbumDetail
import com.nuvio.tv.core.music.EclipseArtistDetail
import com.nuvio.tv.core.music.EclipseAudioMix
import com.nuvio.tv.core.music.EclipseAudioPlayer
import com.nuvio.tv.core.music.EclipseAudioTelemetry
import com.nuvio.tv.core.music.EclipseMusicClient
import com.nuvio.tv.core.music.EclipsePlaylistDetail
import com.nuvio.tv.core.music.EclipsePlaylistSummary
import com.nuvio.tv.core.music.EclipseSearchResponse
import com.nuvio.tv.core.music.EclipseTrack
import com.nuvio.tv.data.local.EclipseSettings
import com.nuvio.tv.data.local.EclipseSettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/**
 * UI state for the Eclipse Music browse, inline collection detail, and Now Playing TV experience.
 */
data class EclipseMusicUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val playlists: List<EclipsePlaylistSummary> = emptyList(),
    val dailyMixes: List<EclipseAudioMix> = emptyList(),
    val searchQuery: String = "",
    val searchResults: EclipseSearchResponse? = null,
    val isSearching: Boolean = false,
    val selectedPlaylist: EclipsePlaylistDetail? = null,
    val selectedAlbum: EclipseAlbumDetail? = null,
    val selectedArtist: EclipseArtistDetail? = null,
    val isLoadingDetail: Boolean = false,
    val isResolvingQueue: Boolean = false,
    val djBannerMessage: String? = null,
    val djStatusMessage: String? = null,
    val isDjBusy: Boolean = false,
    val includeDjSurprises: Boolean = true,
    val lastVoiceStatus: String? = null,
)

/**
 * ViewModel backing [EclipseMusicScreen] and [NowPlayingScreen].
 */
@HiltViewModel
class EclipseMusicViewModel @Inject constructor(
    private val musicClient: EclipseMusicClient,
    private val audioPlayer: EclipseAudioPlayer,
    settingsDataStore: EclipseSettingsDataStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EclipseMusicUiState())
    val uiState: StateFlow<EclipseMusicUiState> = _uiState.asStateFlow()

    val settings: StateFlow<EclipseSettings> = settingsDataStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = EclipseSettings(),
    )

    val audioTelemetry: StateFlow<EclipseAudioTelemetry> = audioPlayer.telemetry
    val djTelemetry: StateFlow<DjConsoleTelemetry> = audioPlayer.djTelemetry

    private var djJob: Job? = null
    private var djBackgroundResolveJob: Job? = null

    init {
        viewModelScope.launch {
            settingsDataStore.settings.collect { current ->
                if (current.enabled && current.mcpBearerToken.isNotBlank() &&
                    _uiState.value.playlists.isEmpty() && _uiState.value.dailyMixes.isEmpty() &&
                    !_uiState.value.isLoading
                ) {
                    refreshHome()
                }
            }
        }
    }

    fun refreshHome() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            musicClient.fetchHome().fold(
                onSuccess = { home ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            playlists = home.playlists,
                            dailyMixes = home.dailyMixes,
                            error = home.error,
                        )
                    }
                },
                onFailure = { t ->
                    _uiState.update {
                        it.copy(isLoading = false, error = t.message ?: "Failed to load Eclipse home")
                    }
                },
            )
        }
    }

    fun search(query: String) {
        val trimmed = query.trim()
        _uiState.update { it.copy(searchQuery = query) }
        if (trimmed.isEmpty()) {
            clearSearch()
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearching = true,
                    selectedPlaylist = null,
                    selectedAlbum = null,
                    selectedArtist = null,
                    error = null,
                )
            }
            musicClient.search(trimmed, source = "auto", limit = 20).fold(
                onSuccess = { resp ->
                    _uiState.update {
                        it.copy(isSearching = false, searchResults = resp, error = resp.error)
                    }
                },
                onFailure = { t ->
                    _uiState.update {
                        it.copy(isSearching = false, error = t.message ?: "Music search failed")
                    }
                },
            )
        }
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "", searchResults = null, isSearching = false) }
    }

    fun openPlaylist(playlistId: String) {
        if (playlistId.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetail = true,
                    selectedPlaylist = null,
                    selectedAlbum = null,
                    selectedArtist = null,
                    error = null,
                )
            }
            musicClient.fetchPlaylist(playlistId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isLoadingDetail = false, selectedPlaylist = detail) }
                },
                onFailure = { t ->
                    _uiState.update {
                        it.copy(isLoadingDetail = false, error = t.message ?: "Failed to load playlist")
                    }
                },
            )
        }
    }

    fun openAlbum(albumId: String) {
        if (albumId.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetail = true,
                    selectedPlaylist = null,
                    selectedAlbum = null,
                    selectedArtist = null,
                    error = null,
                )
            }
            musicClient.fetchAlbum(albumId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isLoadingDetail = false, selectedAlbum = detail) }
                },
                onFailure = { t ->
                    _uiState.update {
                        it.copy(isLoadingDetail = false, error = t.message ?: "Failed to load album")
                    }
                },
            )
        }
    }

    fun openArtist(artistId: String) {
        if (artistId.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetail = true,
                    selectedPlaylist = null,
                    selectedAlbum = null,
                    selectedArtist = null,
                    error = null,
                )
            }
            musicClient.fetchArtist(artistId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(isLoadingDetail = false, selectedArtist = detail) }
                },
                onFailure = { t ->
                    _uiState.update {
                        it.copy(isLoadingDetail = false, error = t.message ?: "Failed to load artist")
                    }
                },
            )
        }
    }

    fun closeDetail() {
        _uiState.update {
            it.copy(
                selectedPlaylist = null,
                selectedAlbum = null,
                selectedArtist = null,
                isLoadingDetail = false,
            )
        }
    }

    fun playMix(mix: EclipseAudioMix, mixIndex: Int, onStarted: (() -> Unit)? = null) {
        if (mix.tracks.isNotEmpty()) {
            playTracks(mix.tracks, startIndex = 0, source = "eclipse_mix", onStarted = onStarted)
            return
        }
        playRadio(kind = "daily_mix", query = mix.displayTitle(), mixIndex = mixIndex, onStarted = onStarted)
    }

    fun playTracks(
        tracks: List<EclipseTrack>,
        startIndex: Int = 0,
        source: String = "eclipse",
        djSessionId: String? = null,
        onStarted: (() -> Unit)? = null,
    ) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingQueue = true, error = null) }
            val playable = if (tracks.any { it.streamUrl.isBlank() }) {
                musicClient.resolveQueue(tracks).getOrElse { tracks }
            } else {
                tracks
            }
            val ready = playable.filter { it.streamUrl.isNotBlank() }
            if (ready.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isResolvingQueue = false,
                        error = "No playable audio stream returned for selected tracks.",
                    )
                }
                return@launch
            }
            val safeIndex = startIndex.coerceIn(0, ready.lastIndex)
            audioPlayer.playQueue(
                tracks = ready,
                startIndex = safeIndex,
                autoplay = true,
                source = source,
                djSessionId = djSessionId,
            )
            _uiState.update { it.copy(isResolvingQueue = false) }
            onStarted?.invoke()
        }
    }

    fun queueNext(tracks: List<EclipseTrack>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            val playable = if (tracks.any { it.streamUrl.isBlank() }) {
                musicClient.resolveQueue(tracks).getOrElse { tracks }
            } else {
                tracks
            }
            val ready = playable.filter { it.streamUrl.isNotBlank() }
            if (ready.isNotEmpty()) {
                audioPlayer.queueTracks(ready, mode = "play_next")
            }
        }
    }

    fun startUmbraDj(prompt: String? = null, onStarted: (() -> Unit)? = null) {
        djJob?.cancel()
        djJob = viewModelScope.launch {
            _uiState.update { it.copy(isDjBusy = true, error = null) }
            try {
                musicClient.startUmbraDj(prompt = prompt?.takeIf { it.isNotBlank() }, fresh = true).fold(
                    onSuccess = { result ->
                        val tracks = result.tracks.filter { it.streamUrl.isNotBlank() }
                        _uiState.update {
                            it.copy(
                                isDjBusy = false,
                                djBannerMessage = result.message ?: "Umbra AI DJ is on air",
                            )
                        }
                        if (tracks.isNotEmpty()) {
                            audioPlayer.playQueue(
                                tracks = tracks,
                                startIndex = 0,
                                autoplay = true,
                                source = "umbra_dj",
                                djSessionId = result.sessionId,
                            )
                            onStarted?.invoke()
                        } else {
                            _uiState.update { it.copy(error = "Umbra DJ did not return any playable tracks.") }
                        }
                    },
                    onFailure = { t ->
                        if (t is CancellationException) throw t
                        _uiState.update {
                            it.copy(isDjBusy = false, error = t.message ?: "Umbra DJ failed to start")
                        }
                    },
                )
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isDjBusy = false) }
            }
        }
    }

    fun cancelUmbraDj() {
        djJob?.cancel()
        djJob = null
        djBackgroundResolveJob?.cancel()
        djBackgroundResolveJob = null
        audioPlayer.setDjBootState(isPreparing = false, statusMessage = null, error = null)
        _uiState.update { it.copy(isDjBusy = false, djStatusMessage = null) }
    }

    fun toggleDjSurprises() {
        _uiState.update { it.copy(includeDjSurprises = !it.includeDjSurprises) }
    }

    fun cycleDjMixStyle() {
        audioPlayer.cycleDjMixStyle()
    }

    fun cycleDjLightMode() {
        audioPlayer.cycleDjLightMode()
    }

    fun triggerLiveFxBurst() {
        audioPlayer.triggerLiveFxBurst()
    }

    private fun simplifyTopicSearchQuery(prompt: String): String {
        val stopWords = setOf(
            "a", "an", "the", "of", "for", "with", "to", "in", "on", "me", "my", "some",
            "play", "make", "create", "build", "generate", "start", "give", "put",
            "music", "songs", "song", "tracks", "track", "mix", "playlist", "dj", "umbra", "vibe", "vibes", "set",
        )
        val tokens = prompt.lowercase()
            .replace(Regex("[^a-z0-9'\\s-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
        return tokens.take(4).joinToString(" ").trim()
    }

    private fun isGenreOrVibePrompt(prompt: String): Boolean {
        val lower = prompt.lowercase()
        val genreTokens = setOf(
            "trance", "psytrance", "house", "techno", "edm", "dnb", "dubstep", "synthwave",
            "retrowave", "hip", "hop", "rap", "r&b", "rnb", "jazz", "rock", "pop", "metal",
            "punk", "indie", "country", "reggae", "latin", "afrobeats", "disco", "funk",
            "soul", "lofi", "lo-fi", "ambient", "chill", "club", "dance", "electronic",
            "progressive", "uplifting", "melodic", "minimal", "deep", "workout", "gym",
            "party", "study", "focus", "sleep", "70s", "80s", "90s", "2000s", "throwback",
            "classic", "oldies", "hits", "drum", "bass", "classical", "acoustic", "blues",
            "garage", "grime", "jungle", "hardstyle", "electro", "vaporwave", "phonk",
        )
        val words = lower.replace(Regex("[^a-z0-9&-]+"), " ").split(Regex("\\s+"))
        return words.any { it in genreTokens }
    }

    private fun rankTracksForPrompt(
        tracks: List<EclipseTrack>,
        prompt: String,
        preferGenreMatch: Boolean,
    ): List<EclipseTrack> {
        if (tracks.isEmpty()) return emptyList()
        val normPrompt = simplifyTopicSearchQuery(prompt).ifBlank { prompt.trim().lowercase() }
        val keywords = normPrompt.split(" ").filter { it.length >= 2 }.toSet()

        // Deduplicate by normalized (title, artist) so identical songs never repeat back-to-back
        val seenPairs = HashSet<String>()
        val deduped = tracks.filter { tr ->
            val key = "${tr.title.trim().lowercase()}|${tr.artist.trim().lowercase()}"
            seenPairs.add(key)
        }
        if (!preferGenreMatch) return deduped

        return deduped.sortedByDescending { tr ->
            var score = 0
            val genre = tr.enrichment?.genre?.lowercase().orEmpty()
            val title = tr.title.trim().lowercase()
            val album = tr.album.trim().lowercase()

            // Strong boost if track genre metadata matches the requested genre/vibe!
            if (genre.isNotBlank() && keywords.any { kw -> genre.contains(kw) }) {
                score += 100
            }
            // Boost if electronic/dance genre matches electronic sub-genre queries
            val electronicSubgenres = setOf("trance", "house", "techno", "edm", "dnb", "dubstep", "psytrance", "progressive", "uplifting", "synthwave")
            if (keywords.any { it in electronicSubgenres } && (genre.contains("electronic") || genre.contains("dance") || genre.contains("trance") || genre.contains("house") || genre.contains("techno"))) {
                score += 60
            }
            // Penalize tracks whose title is literally just the genre name when their genre contradicts it
            // (e.g. Metro Boomin "Trance" Hip-Hop when user asked for Trance music!)
            if (title == normPrompt && genre.isNotBlank() && keywords.none { kw -> genre.contains(kw) } &&
                !(keywords.any { it in electronicSubgenres } && (genre.contains("electronic") || genre.contains("dance")))
            ) {
                score -= 120
            }
            if (album.isNotBlank() && keywords.any { kw -> album.contains(kw) }) {
                score += 20
            }
            score
        }
    }

    private suspend fun searchTracksForTopic(prompt: String): Pair<List<EclipseTrack>, String?> {
        val isGenre = isGenreOrVibePrompt(prompt)
        val simplified = simplifyTopicSearchQuery(prompt)
        val queries = linkedSetOf(prompt.trim()).apply {
            if (simplified.isNotBlank()) add(simplified)
        }.take(2)
        val keywords = (simplified.ifBlank { prompt.trim().lowercase() })
            .split(" ")
            .filter { it.length >= 2 }

        var lastError: String? = null
        for (query in queries) {
            if (query.isBlank()) continue
            val searchResult = runWithStageTimeout(6_000L) {
                musicClient.search(query = query, source = "auto", limit = 20)
            }
            searchResult.fold(
                onSuccess = { searchResp ->
                    var candidateTracks: List<EclipseTrack> = emptyList()

                    // For genre/vibe prompts (e.g. "trance", "deep house"), prefer curated genre playlists FIRST
                    // instead of literal song titles named "Trance" (which often belong to a completely different genre!).
                    if (isGenre && searchResp.playlists.isNotEmpty()) {
                        val bestPlaylist = searchResp.playlists.maxByOrNull { pl ->
                            val hay = "${pl.name} ${pl.description.orEmpty()}".lowercase()
                            keywords.count { kw -> hay.contains(kw) } * 10 + (pl.trackCount.coerceAtMost(50) / 10)
                        }
                        if (bestPlaylist != null) {
                            val plTracks = runWithStageTimeout(5_000L) {
                                musicClient.fetchPlaylist(bestPlaylist.id)
                            }.getOrNull()?.tracks.orEmpty()
                            if (plTracks.isNotEmpty()) {
                                // Rotate/shuffle slightly so clicking "New Set" gives a fresh opening in the same genre!
                                candidateTracks = rankTracksForPrompt(plTracks, prompt, preferGenreMatch = true)
                                    .let { list -> if (list.size > 4) list.shuffled() else list }
                            }
                        }
                    }

                    if (candidateTracks.isEmpty()) {
                        candidateTracks = rankTracksForPrompt(searchResp.tracks, prompt, preferGenreMatch = isGenre)
                    }

                    if (candidateTracks.isEmpty()) {
                        val topPlaylist = searchResp.playlists.firstOrNull()
                        val topArtist = searchResp.artists.firstOrNull()
                        val topAlbum = searchResp.albums.firstOrNull()
                        candidateTracks = when {
                            topPlaylist != null -> runWithStageTimeout(5_000L) { musicClient.fetchPlaylist(topPlaylist.id) }.getOrNull()?.tracks.orEmpty()
                            topArtist != null -> runWithStageTimeout(5_000L) { musicClient.fetchArtist(topArtist.artistId.ifBlank { topArtist.id }) }.getOrNull()?.topSongs.orEmpty()
                            topAlbum != null -> runWithStageTimeout(5_000L) { musicClient.fetchAlbum(topAlbum.albumId.ifBlank { topAlbum.id }) }.getOrNull()?.tracks.orEmpty()
                            else -> emptyList()
                        }
                    }
                    if (candidateTracks.isNotEmpty()) {
                        return candidateTracks to null
                    }
                },
                onFailure = { t ->
                    if (t is CancellationException) throw t
                    if (lastError.isNullOrBlank()) lastError = t.message
                },
            )
        }
        return emptyList<EclipseTrack>() to lastError
    }

    private suspend fun fallbackFromLibraryForTopic(prompt: String?): List<EclipseTrack> {
        val state = _uiState.value
        val hasPrompt = !prompt.isNullOrBlank()
        val keywords = prompt?.let { simplifyTopicSearchQuery(it) }
            ?.split(" ")
            ?.filter { it.length >= 3 }
            .orEmpty()

        // 1. Prefer a matching Daily Mix with tracks already loaded.
        // CRITICAL: When a specific prompt/genre was requested, NEVER silently substitute an unrelated Daily Mix!
        val mixesWithTracks = state.dailyMixes.filter { it.tracks.isNotEmpty() }
        val matchedMix = if (keywords.isNotEmpty()) {
            mixesWithTracks.firstOrNull { mix ->
                val hay = "${mix.displayTitle()} ${mix.description.orEmpty()}".lowercase()
                keywords.any { kw -> hay.contains(kw) }
            }
        } else null
        val chosenMix = matchedMix ?: if (!hasPrompt) mixesWithTracks.firstOrNull() else null
        chosenMix?.let { mix ->
            if (mix.tracks.isNotEmpty()) return mix.tracks
        }

        // 2. Try matching user Playlist (only fall back to first playlist if NO prompt was specified!)
        val matchedPlaylist = if (keywords.isNotEmpty()) {
            state.playlists.firstOrNull { pl ->
                val hay = "${pl.name} ${pl.description.orEmpty()}".lowercase()
                keywords.any { kw -> hay.contains(kw) }
            }
        } else null
        val chosenPlaylist = matchedPlaylist ?: if (!hasPrompt) state.playlists.firstOrNull() else null
        chosenPlaylist?.let { pl ->
            val detail = runWithStageTimeout(4_500L) { musicClient.fetchPlaylist(pl.id) }.getOrNull()
            if (detail != null && detail.tracks.isNotEmpty()) {
                return detail.tracks
            }
        }
        return emptyList()
    }

    private suspend fun <T> runWithStageTimeout(
        timeoutMs: Long,
        block: suspend () -> Result<T>,
    ): Result<T> = try {
        withTimeout(timeoutMs) { block() }
    } catch (e: TimeoutCancellationException) {
        Result.failure(java.net.SocketTimeoutException("Request timed out after ${timeoutMs / 1000}s"))
    }

    private fun mergeResolvedTrackMetadata(
        originals: List<EclipseTrack>,
        resolved: List<EclipseTrack>,
    ): List<EclipseTrack> {
        val resolvedById = resolved.filter { it.id.isNotBlank() }.associateBy { it.id }
        return originals.mapIndexed { index, original ->
            val match = resolvedById[original.id] ?: resolved.getOrNull(index)
            if (match == null) {
                original
            } else {
                original.copy(
                    streamUrl = match.streamUrl.ifBlank { original.streamUrl },
                    artworkUrl = match.artworkUrl.ifBlank { original.artworkUrl },
                    backdropUrl = match.backdropUrl.ifBlank { original.backdropUrl },
                    durationSec = match.durationSec.takeIf { it > 0 } ?: original.durationSec,
                    lyricsLrc = match.lyricsLrc ?: original.lyricsLrc,
                )
            }
        }.filter { it.streamUrl.isNotBlank() }
    }

    private suspend fun resolvePlayableDjTracks(rawTracks: List<EclipseTrack>): List<EclipseTrack> {
        if (rawTracks.isEmpty()) return emptyList()
        val subset = rawTracks.take(12)
        val resolved = if (subset.any { it.streamUrl.isBlank() }) {
            runWithStageTimeout(10_000L) {
                musicClient.resolveQueue(subset, includeLyrics = false)
            }.getOrElse {
                val quickBatch = subset.take(3)
                runWithStageTimeout(8_000L) {
                    musicClient.resolveQueue(quickBatch, includeLyrics = false)
                }.getOrElse { subset }
            }
        } else {
            subset
        }
        return mergeResolvedTrackMetadata(subset, resolved)
    }

    /**
     * Progressive fast-start resolver: resolves ONLY the opening 3 tracks (Deck A + Deck B + cue)
     * so audio starts in ~1-3s, returning any remaining tracks to hydrate asynchronously in background.
     */
    private suspend fun resolveFastStartDjTracks(
        rawTracks: List<EclipseTrack>,
    ): Pair<List<EclipseTrack>, List<EclipseTrack>> {
        if (rawTracks.isEmpty()) return emptyList<EclipseTrack>() to emptyList()
        val capped = rawTracks.take(14)
        val alreadyPlayable = capped.filter { it.streamUrl.isNotBlank() }
        if (alreadyPlayable.size >= 3 || capped.none { it.streamUrl.isBlank() }) {
            val needResolve = capped.filter { it.streamUrl.isBlank() }
            return alreadyPlayable to needResolve
        }

        val initialSlice = capped.take(3)
        val tailSlice = capped.drop(3)
        val resolvedHead = if (initialSlice.any { it.streamUrl.isBlank() }) {
            runWithStageTimeout(9_000L) {
                musicClient.resolveQueue(initialSlice, includeLyrics = false)
            }.getOrElse { initialSlice }
        } else {
            initialSlice
        }
        val playableHead = mergeResolvedTrackMetadata(initialSlice, resolvedHead)
        return playableHead to tailSlice
    }

    private fun hydrateRemainingDjTracksInBackground(remaining: List<EclipseTrack>) {
        if (remaining.isEmpty()) return
        djBackgroundResolveJob?.cancel()
        djBackgroundResolveJob = viewModelScope.launch {
            for (chunk in remaining.chunked(4)) {
                val resolvedChunk = if (chunk.any { it.streamUrl.isBlank() }) {
                    runWithStageTimeout(12_000L) {
                        musicClient.resolveQueue(chunk, includeLyrics = false)
                    }.getOrElse { emptyList() }
                } else {
                    chunk
                }
                val playable = mergeResolvedTrackMetadata(chunk, resolvedChunk)
                if (playable.isNotEmpty()) {
                    audioPlayer.patchDjQueueTracks(playable)
                }
            }
        }
    }

    private fun updateDjBootStatus(message: String) {
        _uiState.update { it.copy(djStatusMessage = message) }
        audioPlayer.setDjBootState(isPreparing = true, statusMessage = message)
    }

    fun startProDjSet(
        playlistId: String? = null,
        tracks: List<EclipseTrack>? = null,
        prompt: String? = null,
        includeSurprises: Boolean = _uiState.value.includeDjSurprises,
        fallbackTracks: List<EclipseTrack>? = null,
        onStarted: (() -> Unit)? = null,
    ) {
        val cleanPrompt = prompt?.trim()?.takeIf { it.isNotBlank() }
        djJob?.cancel()
        djBackgroundResolveJob?.cancel()
        djJob = viewModelScope.launch {
            val initialMsg = if (cleanPrompt != null) {
                "Spinning up Pro DJ for \"$cleanPrompt\"…"
            } else {
                "Locking harmonic crate & beatgrid…"
            }
            _uiState.update {
                it.copy(
                    isDjBusy = true,
                    djStatusMessage = initialMsg,
                    error = null,
                )
            }
            audioPlayer.setDjBootState(isPreparing = true, statusMessage = initialMsg, error = null, mood = cleanPrompt)
            try {
                var bannerMessage: String? = null
                var commentary: String? = null
                var mood: String? = cleanPrompt
                var sessionId: String? = null
                var lastFailure: String? = null
                var playable: List<EclipseTrack> = emptyList()
                var backgroundTail: List<EclipseTrack> = emptyList()

                val hasLocalSeed = !tracks.isNullOrEmpty() || !fallbackTracks.isNullOrEmpty()

                // Speculative parallel fast-start:
                // Give Pro AI DJ curator a tight cancellable priority window (2.5s if local seeds exist,
                // 4.5s otherwise) while running genre-aware playlist search / radio in parallel so Deck A plays
                // in ~3-5s with 100% genre fidelity — AND if AI curation finishes a few seconds later, we
                // seamlessly upgrade Tracks 2..N in the background without interrupting Song 1!
                coroutineScope {
                    val proDjTimeoutMs = if (hasLocalSeed) 2_500L else 4_500L
                    val fastSearchDeferred = if (cleanPrompt != null && !hasLocalSeed) {
                        async {
                            try {
                                searchTracksForTopic(cleanPrompt)
                            } catch (t: CancellationException) {
                                throw t
                            } catch (t: Throwable) {
                                emptyList<EclipseTrack>() to t.message
                            }
                        }
                    } else null
                    val fastRadioDeferred = if (!hasLocalSeed) {
                        async {
                            try {
                                val res = runWithStageTimeout(4_000L) {
                                    musicClient.playRadio(
                                        kind = if (cleanPrompt == null) "daily_mix" else "mix",
                                        query = cleanPrompt ?: "",
                                        mixIndex = 0,
                                    )
                                }
                                res.fold(
                                    onSuccess = { it to null },
                                    onFailure = { t ->
                                        if (t is CancellationException) throw t
                                        emptyList<EclipseTrack>() to t.message
                                    },
                                )
                            } catch (t: CancellationException) {
                                throw t
                            } catch (t: Throwable) {
                                emptyList<EclipseTrack>() to t.message
                            }
                        }
                    } else null

                    // Tier 1: Pro AI DJ server curation (aborts OkHttp socket immediately at timeout).
                    runWithStageTimeout(proDjTimeoutMs) {
                        musicClient.startProDjSet(
                            playlistId = playlistId,
                            tracks = tracks,
                            prompt = cleanPrompt,
                            includeSurprises = includeSurprises,
                            surpriseCount = if (includeSurprises) 2 else 0,
                        )
                    }.fold(
                        onSuccess = { result ->
                            bannerMessage = result.commentary ?: result.message ?: "Pro AI DJ Beatmix Active"
                            commentary = result.commentary ?: result.message
                            mood = result.mood ?: cleanPrompt
                            sessionId = result.sessionId
                            if (result.tracks.isNotEmpty()) {
                                updateDjBootStatus("Cueing Deck A…")
                                val (head, tail) = resolveFastStartDjTracks(result.tracks)
                                playable = head
                                backgroundTail = tail
                            }
                        },
                        onFailure = { t ->
                            if (t is CancellationException) throw t
                            lastFailure = t.message
                        },
                    )

                    if (playable.isNotEmpty()) {
                        fastSearchDeferred?.cancel()
                        fastRadioDeferred?.cancel()
                    } else if (fastSearchDeferred != null) {
                        // Fast-path win: prefer curated genre playlists / ranked topic tracks!
                        val (searchedRaw, searchErr) = fastSearchDeferred.await()
                        if (searchedRaw.isNotEmpty()) {
                            fastRadioDeferred?.cancel()
                            updateDjBootStatus("Locking \"$cleanPrompt\" onto Deck A…")
                            val (head, tail) = resolveFastStartDjTracks(searchedRaw)
                            playable = head
                            backgroundTail = tail
                            if (playable.isNotEmpty()) {
                                bannerMessage = "Pro DJ • $cleanPrompt"
                                commentary = "Live dual-deck harmonic beatmix spun for \"$cleanPrompt\""
                                mood = cleanPrompt
                            }
                        } else {
                            if (lastFailure.isNullOrBlank() && !searchErr.isNullOrBlank()) {
                                lastFailure = searchErr
                            }
                            val (radioTracks, radioErr) = fastRadioDeferred?.await() ?: (emptyList<EclipseTrack>() to null)
                            if (radioTracks.isNotEmpty()) {
                                updateDjBootStatus("Locking \"$cleanPrompt\" radio onto Deck A…")
                                val (head, tail) = resolveFastStartDjTracks(radioTracks)
                                playable = head
                                backgroundTail = tail
                                if (playable.isNotEmpty()) {
                                    bannerMessage = "Pro DJ Radio • $cleanPrompt"
                                    commentary = "Live dual-deck harmonic mix tuned to \"$cleanPrompt\""
                                    mood = cleanPrompt
                                }
                            } else if (lastFailure.isNullOrBlank() && !radioErr.isNullOrBlank()) {
                                lastFailure = radioErr
                            }
                        }
                    } else if (fastRadioDeferred != null) {
                        val (radioTracks, radioErr) = fastRadioDeferred.await()
                        if (radioTracks.isNotEmpty()) {
                            updateDjBootStatus("Locking Eclipse Radio onto Deck A…")
                            val (head, tail) = resolveFastStartDjTracks(radioTracks)
                            playable = head
                            backgroundTail = tail
                            if (playable.isNotEmpty()) {
                                bannerMessage = bannerMessage ?: "AI DJ Radio Beatmix Active"
                                commentary = commentary ?: "Dual-deck harmonic beatmix engaged from Eclipse Radio"
                            }
                        } else if (lastFailure.isNullOrBlank() && !radioErr.isNullOrBlank()) {
                            lastFailure = radioErr
                        }
                    }
                }

                // Tier 2: Seed tracks / fallback playlist tracks / active playback queue (instant local harmonic sort!).
                if (playable.isEmpty()) {
                    val seed = tracks?.takeIf { it.isNotEmpty() }
                        ?: fallbackTracks?.takeIf { it.isNotEmpty() }
                        ?: if (cleanPrompt == null) {
                            audioTelemetry.value.queue.takeIf { it.isNotEmpty() }
                                ?: djTelemetry.value.queue
                        } else {
                            emptyList()
                        }
                    if (seed.isNotEmpty()) {
                        updateDjBootStatus("Fast-cueing your tracks onto Deck A…")
                        val (head, tail) = resolveFastStartDjTracks(seed)
                        playable = head
                        backgroundTail = tail
                        if (playable.isNotEmpty()) {
                            bannerMessage = bannerMessage ?: "Pro AI DJ Beatmix Active"
                            commentary = commentary ?: "Dual-deck harmonic beatmix engaged from your crate"
                        }
                    }
                }

                // Tier 3: Classic Umbra AI DJ endpoint (tight 5s cancellable cap).
                if (playable.isEmpty()) {
                    updateDjBootStatus(
                        if (cleanPrompt != null) "Switching to Umbra DJ for \"$cleanPrompt\"…"
                        else "Pulling fresh Umbra DJ crate…",
                    )
                    runWithStageTimeout(5_000L) {
                        musicClient.startUmbraDj(
                            prompt = cleanPrompt,
                            fresh = true,
                        )
                    }.fold(
                        onSuccess = { result ->
                            val (head, tail) = resolveFastStartDjTracks(result.tracks)
                            playable = head
                            backgroundTail = tail
                            if (playable.isNotEmpty()) {
                                bannerMessage = result.commentary ?: result.message ?: "Umbra AI DJ is on air"
                                commentary = result.commentary ?: result.message
                                mood = result.mood
                                sessionId = result.sessionId
                            }
                        },
                        onFailure = { t ->
                            if (t is CancellationException) throw t
                            if (lastFailure.isNullOrBlank()) lastFailure = t.message
                        },
                    )
                }

                // Tier 4: AI Playlist Generator for custom topics (tight 5s cancellable cap).
                if (playable.isEmpty() && cleanPrompt != null) {
                    updateDjBootStatus("Generating instant AI set for \"$cleanPrompt\"…")
                    runWithStageTimeout(5_000L) {
                        musicClient.generatePlaylist(
                            prompt = cleanPrompt,
                            count = 15,
                            save = false,
                        )
                    }.fold(
                        onSuccess = { generated ->
                            val (head, tail) = resolveFastStartDjTracks(generated)
                            playable = head
                            backgroundTail = tail
                            if (playable.isNotEmpty()) {
                                bannerMessage = "AI DJ Beatmix • $cleanPrompt"
                                commentary = "Dual-deck beatmix generated for \"$cleanPrompt\""
                                mood = cleanPrompt
                            }
                        },
                        onFailure = { t ->
                            if (t is CancellationException) throw t
                            if (lastFailure.isNullOrBlank()) lastFailure = t.message
                        },
                    )
                }

                // Tier 5: Eclipse Radio mix fallback for prompted starts (tight 4s cancellable cap).
                if (playable.isEmpty() && cleanPrompt != null) {
                    updateDjBootStatus("Loading Eclipse Radio beatmix…")
                    runWithStageTimeout(4_000L) {
                        musicClient.playRadio(
                            kind = "mix",
                            query = cleanPrompt,
                            mixIndex = 0,
                        )
                    }.fold(
                        onSuccess = { radioTracks ->
                            val (head, tail) = resolveFastStartDjTracks(radioTracks)
                            playable = head
                            backgroundTail = tail
                            if (playable.isNotEmpty()) {
                                bannerMessage = bannerMessage ?: "AI DJ Radio Beatmix Active"
                                commentary = commentary ?: "Dual-deck beatmix engaged from Eclipse Radio"
                            }
                        },
                        onFailure = { t ->
                            if (t is CancellationException) throw t
                            if (lastFailure.isNullOrBlank()) lastFailure = t.message
                        },
                    )
                }

                // Tier 6: Local Eclipse library Daily Mixes / Playlists safety net.
                if (playable.isEmpty()) {
                    updateDjBootStatus("Engaging beatmix from your Eclipse library…")
                    val libRaw = fallbackFromLibraryForTopic(cleanPrompt)
                    if (libRaw.isNotEmpty()) {
                        val (head, tail) = resolveFastStartDjTracks(libRaw)
                        playable = head
                        backgroundTail = tail
                        if (playable.isNotEmpty()) {
                            bannerMessage = if (cleanPrompt != null) "AI DJ Library Mix • $cleanPrompt" else "Eclipse Library Beatmix"
                            commentary = "Dual-deck beatmix engaged from your Eclipse library"
                            mood = cleanPrompt
                        }
                    }
                }

                if (playable.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            isDjBusy = false,
                            djStatusMessage = null,
                            djBannerMessage = bannerMessage ?: "Pro AI DJ Beatmix Active",
                            error = null,
                        )
                    }
                    audioPlayer.startDjMixSet(
                        tracks = playable,
                        djSessionId = sessionId,
                        commentary = commentary,
                        mood = mood,
                    )
                    hydrateRemainingDjTracksInBackground(backgroundTail)
                    onStarted?.invoke()
                } else {
                    val errText = lastFailure?.takeIf { m -> m.isNotBlank() }
                        ?: "Pro AI DJ returned no playable tracks."
                    audioPlayer.setDjBootState(isPreparing = false, statusMessage = null, error = errText)
                    _uiState.update {
                        it.copy(
                            isDjBusy = false,
                            djStatusMessage = null,
                            error = errText,
                        )
                    }
                }
            } catch (t: CancellationException) {
                audioPlayer.setDjBootState(isPreparing = false, statusMessage = null, error = null)
                _uiState.update { it.copy(isDjBusy = false, djStatusMessage = null) }
                throw t
            } catch (t: Throwable) {
                val errText = t.message ?: "Pro AI DJ set failed"
                audioPlayer.setDjBootState(isPreparing = false, statusMessage = null, error = errText)
                _uiState.update {
                    it.copy(isDjBusy = false, djStatusMessage = null, error = errText)
                }
            }
        }
    }

    fun triggerDjMixNow() {
        viewModelScope.launch {
            audioPlayer.triggerDjMixNow()
        }
    }

    fun injectDjWildcard(prompt: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDjBusy = true, error = null) }
            try {
                val currentSeed = djTelemetry.value.queue.take(5).ifEmpty {
                    audioTelemetry.value.queue.take(5)
                }
                val existingIds = djTelemetry.value.queue.map { it.id }.toSet()
                var picks: List<EclipseTrack> = emptyList()
                var commentary: String? = null
                var lastFailure: String? = null

                val effectivePrompt = prompt?.trim()?.takeIf { it.isNotBlank() }
                    ?: djTelemetry.value.mood?.trim()?.takeIf { it.isNotBlank() }?.let { activeMood ->
                        "Pick an unexpected crate-digger $activeMood wildcard track not in this list with infectious energy"
                    }
                    ?: "Pick an unexpected crate-digger wildcard track not in this list with infectious energy"

                musicClient.startProDjSet(
                    tracks = currentSeed.ifEmpty { null },
                    prompt = effectivePrompt,
                    includeSurprises = true,
                    surpriseCount = 1,
                ).fold(
                    onSuccess = { result ->
                        val resolved = resolvePlayableDjTracks(result.tracks)
                        commentary = result.commentary
                        picks = resolved.filter { it.djMeta?.isWildcard == true && it.id !in existingIds }
                            .ifEmpty { resolved.filter { it.id !in existingIds }.take(1) }
                    },
                    onFailure = { t ->
                        if (t is CancellationException) throw t
                        lastFailure = t.message
                    },
                )

                if (picks.isEmpty()) {
                    musicClient.startUmbraDj(
                        prompt = prompt ?: "Unexpected crate-digger wildcard track",
                        fresh = true,
                    ).onSuccess { result ->
                        val resolved = resolvePlayableDjTracks(result.tracks)
                        commentary = commentary ?: result.commentary ?: result.message
                        picks = resolved.filter { it.id !in existingIds }.take(1)
                    }
                }

                _uiState.update {
                    it.copy(
                        isDjBusy = false,
                        error = if (picks.isEmpty()) (lastFailure ?: "Could not fetch wildcard surprise") else null,
                    )
                }
                if (picks.isNotEmpty()) {
                    audioPlayer.injectDjSurprises(picks, commentary)
                }
            } catch (t: CancellationException) {
                _uiState.update { it.copy(isDjBusy = false) }
                throw t
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(isDjBusy = false, error = t.message ?: "Could not fetch wildcard surprise")
                }
            }
        }
    }

    fun nextUmbraDj() {
        djJob?.cancel()
        djJob = viewModelScope.launch {
            val sessionId = audioTelemetry.value.djSessionId
            _uiState.update { it.copy(isDjBusy = true, error = null) }
            try {
                musicClient.nextUmbraDj(sessionId = sessionId).fold(
                    onSuccess = { result ->
                        val tracks = result.tracks.filter { it.streamUrl.isNotBlank() }
                        _uiState.update { it.copy(isDjBusy = false) }
                        if (tracks.isNotEmpty()) {
                            audioPlayer.playQueue(
                                tracks = tracks,
                                startIndex = 0,
                                autoplay = true,
                                source = "umbra_dj",
                                djSessionId = result.sessionId ?: sessionId,
                            )
                        }
                    },
                    onFailure = { t ->
                        if (t is CancellationException) throw t
                        _uiState.update {
                            it.copy(isDjBusy = false, error = t.message ?: "Umbra DJ next segment failed")
                        }
                    },
                )
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isDjBusy = false) }
            }
        }
    }

    fun stopUmbraDj() {
        djJob?.cancel()
        djJob = null
        djBackgroundResolveJob?.cancel()
        djBackgroundResolveJob = null
        viewModelScope.launch {
            val sessionId = audioTelemetry.value.djSessionId ?: djTelemetry.value.djSessionId
            musicClient.stopUmbraDj(sessionId = sessionId)
            audioPlayer.stopDjMix()
            audioPlayer.control("stop")
            _uiState.update { it.copy(isDjBusy = false, djStatusMessage = null, djBannerMessage = null) }
        }
    }

    fun generateAiMix(prompt: String, onStarted: (() -> Unit)? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        djJob?.cancel()
        djJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDjBusy = true,
                    djStatusMessage = "Generating AI Mix for \"$trimmed\"…",
                    error = null,
                )
            }
            try {
                var playable: List<EclipseTrack> = emptyList()
                var lastFailure: String? = null

                // Tier 1: Eclipse AI Playlist Generator
                musicClient.generatePlaylist(prompt = trimmed, count = 20, save = true).fold(
                    onSuccess = { tracks ->
                        playable = resolvePlayableDjTracks(tracks)
                    },
                    onFailure = { t ->
                        if (t is CancellationException) throw t
                        lastFailure = t.message
                    },
                )

                // Tier 2: Umbra AI DJ fallback when AI playlist generator fails upstream
                if (playable.isEmpty()) {
                    _uiState.update { it.copy(djStatusMessage = "Asking Umbra AI DJ for \"$trimmed\"…") }
                    musicClient.startUmbraDj(prompt = trimmed, fresh = true).fold(
                        onSuccess = { res ->
                            playable = resolvePlayableDjTracks(res.tracks)
                        },
                        onFailure = { t ->
                            if (t is CancellationException) throw t
                            if (lastFailure.isNullOrBlank()) lastFailure = t.message
                        },
                    )
                }

                // Tier 3: Instant Eclipse Search fallback (full phrase + simplified keywords)
                if (playable.isEmpty()) {
                    _uiState.update { it.copy(djStatusMessage = "Matching Eclipse tracks for \"$trimmed\"…") }
                    val (searchedRaw, searchErr) = searchTracksForTopic(trimmed)
                    if (searchedRaw.isNotEmpty()) {
                        playable = resolvePlayableDjTracks(searchedRaw)
                    } else if (lastFailure.isNullOrBlank() && !searchErr.isNullOrBlank()) {
                        lastFailure = searchErr
                    }
                }

                // Tier 4: Eclipse Radio + local library fallback
                if (playable.isEmpty()) {
                    musicClient.playRadio(kind = "mix", query = trimmed, mixIndex = 0).onSuccess { radioTracks ->
                        playable = resolvePlayableDjTracks(radioTracks)
                    }
                }
                if (playable.isEmpty()) {
                    val libRaw = fallbackFromLibraryForTopic(trimmed)
                    if (libRaw.isNotEmpty()) playable = resolvePlayableDjTracks(libRaw)
                }

                if (playable.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            isDjBusy = false,
                            djStatusMessage = null,
                            djBannerMessage = "AI Mix • $trimmed",
                            error = null,
                        )
                    }
                    audioPlayer.playQueue(
                        tracks = playable,
                        startIndex = 0,
                        autoplay = true,
                        source = "eclipse_ai_mix",
                    )
                    onStarted?.invoke()
                } else {
                    _uiState.update {
                        it.copy(
                            isDjBusy = false,
                            djStatusMessage = null,
                            error = lastFailure?.takeIf { m -> m.isNotBlank() }
                                ?: "AI Mix returned no playable tracks",
                        )
                    }
                }
            } catch (t: CancellationException) {
                _uiState.update { it.copy(isDjBusy = false, djStatusMessage = null) }
                throw t
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isDjBusy = false,
                        djStatusMessage = null,
                        error = t.message ?: "AI Mix generation failed",
                    )
                }
            }
        }
    }

    fun playRadio(
        kind: String,
        query: String = "",
        mixIndex: Int = 0,
        onStarted: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingQueue = true, error = null) }
            musicClient.playRadio(kind = kind, query = query, mixIndex = mixIndex).fold(
                onSuccess = { tracks ->
                    _uiState.update { it.copy(isResolvingQueue = false) }
                    val ready = tracks.filter { it.streamUrl.isNotBlank() }
                    if (ready.isNotEmpty()) {
                        audioPlayer.playQueue(
                            tracks = ready,
                            startIndex = 0,
                            autoplay = true,
                            source = "eclipse_radio",
                        )
                        onStarted?.invoke()
                    } else {
                        _uiState.update { it.copy(error = "Radio mix returned no playable tracks") }
                    }
                },
                onFailure = { t ->
                    _uiState.update {
                        it.copy(isResolvingQueue = false, error = t.message ?: "Radio start failed")
                    }
                },
            )
        }
    }

    /**
     * Parses spoken Shield TV remote commands into playback control, Umbra DJ, AI Mix, or instant Search & Play.
     */
    fun handleVoiceCommand(
        spokenText: String,
        onOpenNowPlaying: () -> Unit,
        onOpenDjMixer: (() -> Unit)? = null,
    ) {
        val raw = spokenText.trim()
        if (raw.isEmpty()) return
        val lower = raw.lowercase()
        _uiState.update { it.copy(lastVoiceStatus = "Heard: \"$raw\"") }

        when {
            lower in setOf("pause", "pause music") -> control("pause")
            lower in setOf("play", "resume", "resume music", "unpause") -> control("play")
            lower in setOf("next", "next track", "next song", "skip") -> control("next")
            lower in setOf("mix now", "beatmix", "transition", "transition now", "crossfade") -> triggerDjMixNow()
            lower.contains("surprise") || lower.contains("wildcard") -> injectDjWildcard(raw)
            lower in setOf("previous", "prev", "previous track", "previous song", "go back") -> control("previous")
            lower in setOf("stop", "stop music", "stop dj", "close player") -> {
                if (audioTelemetry.value.djSessionId != null || djTelemetry.value.isActive) stopUmbraDj() else control("stop")
            }
            lower.startsWith("dj mix") || lower.startsWith("pro dj") || lower.contains("beatmix") -> {
                val prompt = raw.replace(Regex("^(?:pro\\s*dj(?:\\s+mix)?|dj\\s*mix)\\s*", RegexOption.IGNORE_CASE), "").trim()
                startProDjSet(
                    prompt = prompt.ifBlank { null },
                    includeSurprises = true,
                    onStarted = onOpenDjMixer ?: onOpenNowPlaying,
                )
            }
            lower.startsWith("umbra") || lower.startsWith("dj ") || lower == "dj" -> {
                val prompt = raw.replace(Regex("^(?:umbra(?:\\s+ai)?(?:\\s+dj)?|dj)\\s*", RegexOption.IGNORE_CASE), "").trim()
                startProDjSet(
                    prompt = prompt.ifBlank { null },
                    includeSurprises = _uiState.value.includeDjSurprises,
                    onStarted = onOpenDjMixer ?: onOpenNowPlaying,
                )
            }
            lower.startsWith("mix ") || lower.startsWith("ai mix ") || lower.startsWith("make a playlist ") -> {
                val prompt = raw.replace(Regex("^(?:ai\\s+mix|mix|make\\s+a\\s+playlist(?:\\s+of)?)\\s*", RegexOption.IGNORE_CASE), "").trim()
                if (prompt.isNotBlank()) generateAiMix(prompt, onStarted = onOpenNowPlaying) else search(raw)
            }
            lower.startsWith("play ") -> {
                val query = raw.substring(5).trim()
                if (query.isEmpty()) return
                viewModelScope.launch {
                    _uiState.update { it.copy(isSearching = true, searchQuery = query, error = null) }
                    musicClient.search(query, source = "auto", limit = 15).fold(
                        onSuccess = { resp ->
                            _uiState.update { it.copy(isSearching = false, searchResults = resp, error = resp.error) }
                            if (resp.tracks.isNotEmpty()) {
                                playTracks(resp.tracks, startIndex = 0, source = "eclipse_voice", onStarted = onOpenNowPlaying)
                            }
                        },
                        onFailure = { t ->
                            _uiState.update { it.copy(isSearching = false, error = t.message ?: "Voice search failed") }
                        },
                    )
                }
            }
            else -> search(raw)
        }
    }

    fun control(action: String, value: Any? = null) {
        viewModelScope.launch {
            audioPlayer.control(action, value)
        }
    }

    fun jumpTo(index: Int) {
        viewModelScope.launch {
            audioPlayer.jumpTo(index)
        }
    }

    fun removeAt(index: Int) {
        viewModelScope.launch {
            audioPlayer.removeAt(index)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
