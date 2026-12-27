package com.nuvio.tv.retrotv.ui

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.nuvio.tv.R
import com.nuvio.tv.ambient.playback.AmbientPlayerPool
import com.nuvio.tv.core.music.EclipseAudioPlayer
import com.nuvio.tv.core.music.EclipseMusicClient
import com.nuvio.tv.core.player.TrailerPlayerPool
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import com.nuvio.tv.domain.repository.WatchProgressRepository
import com.nuvio.tv.retrotv.hindsight.HindsightClubPolicy
import com.nuvio.tv.retrotv.hindsight.HindsightClubUiState
import com.nuvio.tv.retrotv.hindsight.HindsightConnectionState
import com.nuvio.tv.retrotv.hindsight.HindsightPlaylistCandidate
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroPlayerSlot
import com.nuvio.tv.retrotv.model.RetroTvSettings
import com.nuvio.tv.retrotv.model.ScheduledBroadcastSlot
import com.nuvio.tv.retrotv.playback.PlutoCommercialInterceptor
import com.nuvio.tv.retrotv.playback.PlutoSlateDebounceTracker
import com.nuvio.tv.retrotv.playback.RetroTvPlayerPool
import com.nuvio.tv.retrotv.playback.RetroTvStreamCache
import com.nuvio.tv.retrotv.registry.RetroSourceRegistry
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine
import com.nuvio.tv.retrotv.schedule.RetroScheduleEngine
import com.nuvio.tv.retrotv.seeds.RetroChannelCatalog
import com.nuvio.tv.retrotv.settings.RetroTvSettingsDataStore
import com.nuvio.tv.retrotv.sound.RetroTvSoundEngine
import com.nuvio.tv.retrotv.weather.RetroBroadcastMusicAudio
import com.nuvio.tv.retrotv.weather.RetroExtraChannelsRepository
import com.nuvio.tv.retrotv.weather.RetroFinanceSnapshot
import com.nuvio.tv.retrotv.weather.RetroKnnBroadcast
import com.nuvio.tv.retrotv.weather.RetroLiveWeather
import com.nuvio.tv.retrotv.weather.RetroMarqueeBroadcast
import com.nuvio.tv.retrotv.weather.RetroVacuumStatus
import com.nuvio.tv.retrotv.weather.RetroWarRoomTelemetry
import com.nuvio.tv.retrotv.weather.RetroWeatherHostAudio
import com.nuvio.tv.retrotv.weather.RetroWeatherRepository
import com.nuvio.tv.retrotv.weather.RetroWeeklyEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.math.abs

/**
 * Lightweight session bridge allowing AmbientIdleController, NuvioControlServer (Web Remote),
 * and AiOperatorEngine to check if Retro TV is active or tune a Retro TV channel directly.
 */
object RetroTvSessionState {
    @Volatile
    var isActive: Boolean = false

    private val _pendingChannelRequest = MutableStateFlow<String?>(null)
    val pendingChannelRequest: StateFlow<String?> = _pendingChannelRequest.asStateFlow()

    fun requestTuneChannel(queryOrNumber: String) {
        _pendingChannelRequest.value = queryOrNumber
    }

    fun consumePendingChannelRequest(): String? {
        val current = _pendingChannelRequest.value ?: return null
        _pendingChannelRequest.value = null
        return current
    }
}

data class RetroTvUiState(
    val channels: List<RetroChannel>,
    val activeChannel: RetroChannel,
    val activeSlot: RetroPlayerSlot = RetroPlayerSlot.SLOT_A,
    val broadcastSlot: ScheduledBroadcastSlot? = null,
    val settings: RetroTvSettings = RetroTvSettings(),
    val isHolidayActive: Boolean = true,
    val staticIntensity: Float = 1f,
    val showVSyncRoll: Boolean = true,
    val isTuning: Boolean = true,
    val showOsd: Boolean = true,
    val showQuickBar: Boolean = false,
    val showGuideOverlay: Boolean = false,
    val numericBuffer: String = "",
    val deadYoutubeIds: Set<String> = emptySet(),
    val playersReady: Boolean = false,
    val retroVolume: Float = 0.85f,
    val isRetroMuted: Boolean = false,
    val liveWeather: RetroLiveWeather? = null,
    val isWeatherHostSpeaking: Boolean = false,
    val weeklyEvents: RetroWeeklyEvents? = null,
    val financeSnapshot: RetroFinanceSnapshot? = null,
    val knnNews: RetroKnnBroadcast? = null,
    val marqueeShow: RetroMarqueeBroadcast? = null,
    val eclipseTop10Show: com.nuvio.tv.retrotv.weather.RetroEclipseTop10Show? = null,
    val departureLoungeShow: com.nuvio.tv.retrotv.weather.RetroDepartureLoungeShow? = null,
    val reelzFeed: com.nuvio.tv.retrotv.weather.RetroReelzFeed? = null,
    val vacuumStatus: RetroVacuumStatus? = null,
    val vacuumCommandMessage: String? = null,
    val warRoomTelemetry: RetroWarRoomTelemetry? = null,
    val warRoomActionMessage: String? = null,
    val globalWeatherAlertText: String? = null,
    val globalWeatherAlertIsWarning: Boolean = false,
    val globalWeatherAlertSeverity: com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity =
        com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE,
    val hindsightState: HindsightClubUiState = HindsightClubUiState(),
    val watchAffinityCue: String? = null,
    val mallZoneOverrideIndex: Int? = null,
    val sitcomThemeOffset: Int = 0,
    val isShowingPlutoCommercialBreak: Boolean = false,
    val plutoCommercialTitle: String? = null,
    val unlockedPpvChannelIds: Set<String> = emptySet()
) {
    val isActiveChannelPpvLocked: Boolean
        get() = activeChannel.ppvConfig != null && activeChannel.id !in unlockedPpvChannelIds

    val isActiveChannelPluto: Boolean
        get() = activeChannel.kind == RetroChannelKind.HLS_LIVE &&
            activeChannel.clips.any { PlutoCommercialInterceptor.isPlutoStreamUrl(it.streamUrl) }
}

@HiltViewModel
@OptIn(UnstableApi::class)
class RetroTvViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    val playerPool: RetroTvPlayerPool,
    private val streamCache: RetroTvStreamCache,
    private val settingsDataStore: RetroTvSettingsDataStore,
    private val weatherRepository: RetroWeatherRepository,
    private val extraChannelsRepository: RetroExtraChannelsRepository,
    private val trailerPlayerPool: TrailerPlayerPool,
    private val ambientPlayerPool: AmbientPlayerPool,
    private val eclipseAudioPlayer: EclipseAudioPlayer,
    private val eclipseMusicClient: EclipseMusicClient,
    private val watchProgressRepository: WatchProgressRepository,
    private val retroAiPrewarmer: com.nuvio.tv.retrotv.cache.RetroAiPrewarmer
) : ViewModel() {

    private companion object {
        const val TAG = "RetroTvViewModel"
        const val DEFAULT_CHANNEL_NUMBER = 4
        const val OSD_AUTO_HIDE_MS = 3_600L
        const val NUMERIC_COMMIT_MS = 1_200L
        const val YOUTUBE_DEBOUNCE_MS = 75L
        const val PREWARM_HIT_STATIC_MS = 95L
        const val FAKE_STATIC_MS = 75L
        const val STANDBY_PREWARM_DELAY_MS = 180L
        const val MAX_FALLBACK_CLIPS = 5
        const val READY_TIMEOUT_MS = 4_500L
        const val DRIFT_TOLERANCE_MS = 6_000L
        const val UNAVAILABLE_RETRY_MS = 8_000L
        const val NUMERIC_MAX_DIGITS = 3
        const val MAX_UNAVAILABLE_AUTO_RETRIES = 3
        const val KNN_REFRESH_MS = 300_000L
        const val GLOBAL_ALERT_MAX_AGE_SEC = 120L
    }

    private val initialDial = RetroChannelCatalog.buildDial(com.nuvio.tv.retrotv.model.RetroSeasonMode.CLASSIC)
    private val initialHoliday = false
    private val initialFallbackChannel =
        initialDial.firstOrNull { it.number == DEFAULT_CHANNEL_NUMBER } ?: initialDial.first()

    val sourceRegistry: RetroSourceRegistry = RetroSourceRegistry()
    private var hindsightMonitorJob: Job? = null
    private var hindsightTelemetryJob: Job? = null
    private var hindsightOwnsEclipsePlayback: Boolean = false

    private val _uiState = MutableStateFlow(
        RetroTvUiState(
            channels = initialDial,
            activeChannel = initialFallbackChannel,
            isHolidayActive = initialHoliday
        )
    )
    val uiState: StateFlow<RetroTvUiState> = _uiState.asStateFlow()

    private var soundEngine: RetroTvSoundEngine? = null
    private var weatherHostAudio: RetroWeatherHostAudio? = null
    private var broadcastMusicAudio: RetroBroadcastMusicAudio? = null
    private var sessionStarted = false

    private var tuneJob: Job? = null
    private var osdHideJob: Job? = null
    private var numericCommitJob: Job? = null
    private var standbyPrewarmJob: Job? = null
    private var neighborPrefetchJob: Job? = null
    private var remoteRequestJob: Job? = null
    private var weatherLiveJob: Job? = null
    private var knnMetadataJob: Job? = null
    private var globalAlertJob: Job? = null

    private var lastSurfDirection: Int = 1
    private var previousChannelNumber: Int? = null
    private var activePlaybackListener: Pair<ExoPlayer, Player.Listener>? = null
    private var sessionGeneration: Int = 0
    private var unavailableRetryJob: Job? = null
    private var unavailableAutoRetryCount: Int = 0
    private var initJob: Job? = null

    // Standby pre-warm tracking
    private var standbyChannelId: String? = null
    private var standbyBroadcastSlot: ScheduledBroadcastSlot? = null
    private var standbySlot: RetroPlayerSlot? = null
    private var standbyReady: Boolean = false

    // Pluto TV holding-slate -> preloaded 90s commercials interceptor state
    private var plutoCommercialMonitorJob: Job? = null
    private var plutoCommercialPreloadJob: Job? = null
    private var plutoCommercialSlot: RetroPlayerSlot? = null
    private var plutoCommercialReady: Boolean = false
    private var plutoCommercialClipTitle: String? = null
    private var plutoCommercialClipDurationMs: Long = 0L
    private var plutoCommercialRotationIndex: Int = 0
    private var plutoCommercialOffsetMs: Long = 120_000L
    private var plutoCommercialSuppressedUntilNonSlate: Boolean = false
    private val plutoSlateTracker = PlutoSlateDebounceTracker(enterTicksRequired = 2, exitTicksRequired = 1)

    fun onSessionStart(initialChannelQuery: String? = null) {
        if (sessionStarted) return
        sessionStarted = true
        sessionGeneration++
        val generation = sessionGeneration
        RetroTvSessionState.isActive = true

        // Reset volatile UI/cache state on (re)start so a stop/start cycle never shows stale data.
        unavailableRetryJob?.cancel()
        unavailableRetryJob = null
        unavailableAutoRetryCount = 0
        streamCache.resetSession()
        clearStandbyTracking()
        stopPlutoCommercialInterceptor()
        _uiState.update {
            it.copy(
                isTuning = true,
                staticIntensity = 1f,
                showVSyncRoll = true,
                broadcastSlot = null,
                numericBuffer = "",
                deadYoutubeIds = streamCache.deadIdsSnapshot(),
                isShowingPlutoCommercialBreak = false,
                plutoCommercialTitle = null,
                unlockedPpvChannelIds = emptySet()
            )
        }

        runCatching { trailerPlayerPool.yield() }
        runCatching { ambientPlayerPool.yield() }
        runCatching { eclipseAudioPlayer.pauseForVideo() }

        initJob?.cancel()
        initJob = viewModelScope.launch {
            runCatching { settingsDataStore.ensurePostXmas2027Migration() }
            val settings = try {
                settingsDataStore.settings.first()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                RetroTvSettings()
            }
            if (generation != sessionGeneration || !sessionStarted) return@launch
            // Preload performance-mode setting BEFORE creating players so the allocator is correct.
            try {
                playerPool.preloadSettings()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // ignore preload failure
            }
            if (generation != sessionGeneration || !sessionStarted) return@launch
            val isHoliday = BroadcastClockEngine.isHolidayActive(settings.seasonMode)
            val dial = RetroChannelCatalog.buildDial(settings.seasonMode)
            dial.forEach { sourceRegistry.registerChannelClips(it) }
            // Quiet read-only household watch-history affinity cue for BACKLOT & SITCOMVERSE
            val affinityCue = computeReadOnlyWatchAffinityCue()

            withContext(Dispatchers.Main) {
                playerPool.getPlayer(RetroPlayerSlot.SLOT_A)
                playerPool.getPlayer(RetroPlayerSlot.SLOT_B)
            }

            soundEngine = RetroTvSoundEngine().apply {
                setMasterGain(settings.retroVolume)
                setEnabled(settings.soundEffectsEnabled)
                setCrtHumEnabled(settings.crtHumEnabled)
                playPowerOn()
            }
            weatherHostAudio = RetroWeatherHostAudio()
            broadcastMusicAudio = RetroBroadcastMusicAudio()

            val pending = RetroTvSessionState.consumePendingChannelRequest()
            val query = initialChannelQuery?.takeIf { it.isNotBlank() } ?: pending
            val startChannel = query?.let { findInDial(dial, it) }
                ?: dial.firstOrNull { it.number == settings.lastChannelNumber }
                ?: dial.firstOrNull { it.number == DEFAULT_CHANNEL_NUMBER }
                ?: dial.first()

            // Hydrate all persisted AI channel payloads from disk into RAM immediately (<10 ms)
            // so tuning to CH 02–07, 13, 20 plays instantly even on a cold app boot!
            withContext(Dispatchers.IO) {
                runCatching { weatherRepository.hydrateFromDiskCache() }
                runCatching { extraChannelsRepository.hydrateFromDiskCache() }
            }
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { retroAiPrewarmer.warmAllAiChannels() }
            }

            _uiState.update {
                it.copy(
                    channels = dial,
                    activeChannel = startChannel,
                    settings = settings,
                    isHolidayActive = isHoliday,
                    retroVolume = settings.retroVolume,
                    isRetroMuted = settings.retroVolume <= 0.001f,
                    playersReady = true,
                    liveWeather = weatherRepository.peekCachedWeather() ?: it.liveWeather,
                    weeklyEvents = weatherRepository.peekCachedEvents() ?: it.weeklyEvents,
                    financeSnapshot = weatherRepository.peekCachedFinance() ?: it.financeSnapshot,
                    knnNews = extraChannelsRepository.peekCachedKnn() ?: it.knnNews,
                    marqueeShow = extraChannelsRepository.peekCachedMarquee() ?: it.marqueeShow,
                    eclipseTop10Show = extraChannelsRepository.peekCachedEclipseTop10() ?: it.eclipseTop10Show,
                    departureLoungeShow = extraChannelsRepository.peekCachedDepartureLounge() ?: it.departureLoungeShow,
                    reelzFeed = extraChannelsRepository.peekCachedReelz() ?: it.reelzFeed,
                    watchAffinityCue = affinityCue,
                    hindsightState = it.hindsightState.copy(
                        isLoungeMode = settings.hindsightLoungeMode,
                        haLightsOptIn = settings.hindsightHaLightingOptIn
                    )
                )
            }

            remoteRequestJob?.cancel()
            remoteRequestJob = viewModelScope.launch {
                RetroTvSessionState.pendingChannelRequest.collect { req ->
                    if (!req.isNullOrBlank()) {
                        RetroTvSessionState.consumePendingChannelRequest()
                        findInDial(_uiState.value.channels, req)?.let { target ->
                            tuneToChannel(target)
                        }
                    }
                }
            }

            tuneToChannel(startChannel, immediate = true, skipFlipSound = true)
            startGlobalWeatherAlertWatcher()
        }
    }

    fun onSessionStop() {
        if (!sessionStarted) return
        sessionStarted = false
        sessionGeneration++
        initJob?.cancel()
        initJob = null
        globalAlertJob?.cancel()
        globalAlertJob = null
        unavailableRetryJob?.cancel()
        unavailableRetryJob = null
        cancelAllJobs()
        releaseHindsightSessionIfOwned()
        detachActiveListener()
        clearStandbyTracking()
        stopPlutoCommercialInterceptor()
        weatherHostAudio?.stop()
        weatherHostAudio = null
        broadcastMusicAudio?.stop()
        broadcastMusicAudio = null
        soundEngine?.release()
        soundEngine = null
        runCatching { playerPool.releaseAll() }
        _uiState.update {
            it.copy(
                playersReady = false,
                globalWeatherAlertText = null,
                globalWeatherAlertIsWarning = false,
                isShowingPlutoCommercialBreak = false,
                plutoCommercialTitle = null,
                unlockedPpvChannelIds = emptySet()
            )
        }
        RetroTvSessionState.isActive = false
        runCatching { trailerPlayerPool.reclaim() }
        runCatching { ambientPlayerPool.reclaim() }
    }

    override fun onCleared() {
        onSessionStop()
        super.onCleared()
    }

    // ---------------------------------------------------------------------
    // Channel Surfing & Controls
    // ---------------------------------------------------------------------

    fun flipChannel(delta: Int) {
        if (delta == 0) return
        lastSurfDirection = if (delta >= 0) 1 else -1

        val state = _uiState.value
        val dial = state.channels
        if (dial.isEmpty()) return

        val currentIdx = dial.indexOfFirst { it.id == state.activeChannel.id }.coerceAtLeast(0)
        val nextIdx = Math.floorMod(currentIdx + delta, dial.size)
        val nextCh = dial[nextIdx]

        tuneToChannel(nextCh, immediate = false)
    }

    fun tuneToChannel(
        channel: RetroChannel,
        immediate: Boolean = false,
        skipFlipSound: Boolean = false,
        automaticRetry: Boolean = false
    ) {
        val state = _uiState.value
        if (channel.id == state.activeChannel.id && !immediate) {
            dismissOverlays()
            showOsdBriefly()
            return
        }

        // Explicit (non-automatic) tune cancels any pending unavailable retry and resets the
        // bounded auto-retry counter so the user always gets a fresh retry budget.
        if (!automaticRetry) {
            unavailableRetryJob?.cancel()
            unavailableRetryJob = null
            unavailableAutoRetryCount = 0
        }

        if (!immediate && channel.number != state.activeChannel.number) {
            previousChannelNumber = state.activeChannel.number
        }

        soundEngine?.stopAllChannelLoops()
        stopWeatherBroadcast()
        stopPlutoCommercialInterceptor()
        if (channel.kind != RetroChannelKind.HINDSIGHT_CLUB) {
            releaseHindsightSessionIfOwned()
        }
        if (!skipFlipSound) {
            soundEngine?.playChannelFlip()
        }

        _uiState.update {
            it.copy(
                activeChannel = channel,
                broadcastSlot = if (channel.isFakeChannel) null else it.broadcastSlot,
                staticIntensity = 1f,
                showVSyncRoll = true,
                isTuning = !channel.isFakeChannel,
                showOsd = true,
                showQuickBar = false,
                showGuideOverlay = false,
                numericBuffer = "",
                isShowingPlutoCommercialBreak = false,
                plutoCommercialTitle = null
            )
        }
        resetOsdTimer()

        tuneJob?.cancel()
        standbyPrewarmJob?.cancel()
        tuneJob = viewModelScope.launch {
            performTune(channel, immediate = immediate)
        }
    }

    fun recallLastChannel() {
        val prevNum = previousChannelNumber ?: return
        val target = _uiState.value.channels.firstOrNull { it.number == prevNum } ?: return
        tuneToChannel(target)
    }

    fun onDigitPressed(digit: Int) {
        if (digit !in 0..9) return
        soundEngine?.playTunerClick()
        val next = (_uiState.value.numericBuffer + digit).take(NUMERIC_MAX_DIGITS)
        _uiState.update { it.copy(numericBuffer = next, showOsd = true) }
        resetOsdTimer()

        numericCommitJob?.cancel()
        // Never commit early on 2 digits: channels can be 3 digits (e.g. 100).
        // Only auto-commit once the buffer is full (3 digits) or after the idle timeout.
        numericCommitJob = viewModelScope.launch {
            if (next.length >= NUMERIC_MAX_DIGITS) {
                delay(240L)
            } else {
                delay(NUMERIC_COMMIT_MS)
            }
            commitNumericBuffer()
        }
    }

    fun commitNumericBuffer() {
        val buf = _uiState.value.numericBuffer
        _uiState.update { it.copy(numericBuffer = "") }
        val num = buf.toIntOrNull() ?: return
        val target = _uiState.value.channels.firstOrNull { it.number == num }
            ?: _uiState.value.channels.minByOrNull { abs(it.number - num) }
            ?: return
        tuneToChannel(target)
    }

    fun skipCurrentClip() {
        val ch = _uiState.value.activeChannel
        if (ch.isFakeChannel || ch.clips.isEmpty()) return

        soundEngine?.playChannelFlip()
        _uiState.update {
            it.copy(
                staticIntensity = 1f,
                showVSyncRoll = true,
                isTuning = true,
                showOsd = true,
                showQuickBar = false
            )
        }
        resetOsdTimer()

        tuneJob?.cancel()
        tuneJob = viewModelScope.launch {
            // Stable skip index: use the ORIGINAL clipIndex of the currently playing slot so
            // dead-clip availability never shifts the timeline.
            val currentIdx = _uiState.value.broadcastSlot?.clipIndex ?: 0
            val nextClip = BroadcastClockEngine.resolveNextAfter(
                ch, currentIdx, streamCache.deadIdsSnapshot()
            )
            if (nextClip == null) {
                // All clips dead / no next clip: end tuning state and schedule bounded retry
                // instead of leaving the UI stuck in a perpetual tuning state.
                _uiState.update {
                    it.copy(
                        staticIntensity = 0.85f,
                        showVSyncRoll = true,
                        isTuning = false,
                        deadYoutubeIds = streamCache.deadIdsSnapshot()
                    )
                }
                soundEngine?.startContinuousStatic(0.18f)
                scheduleUnavailableRetry(ch)
                return@launch
            }
            val nextIndex = ch.clips.indexOfFirst { it.youtubeId == nextClip.youtubeId }.coerceAtLeast(0)
            val afterNext = BroadcastClockEngine.resolveNextAfter(
                ch, nextIndex, streamCache.deadIdsSnapshot()
            )
            val forcedSlot = ScheduledBroadcastSlot(
                clip = nextClip,
                clipIndex = nextIndex,
                seekPositionMs = 0L,
                remainingMs = nextClip.durationSec * 1000L,
                nextClip = afterNext
            )
            // HLS direct skip: use the stream URL directly without YouTube resolution.
            val directSource = com.nuvio.tv.retrotv.playback.RetroPlaybackPolicy.directSource(ch.kind, nextClip)
            if (directSource != null) {
                loadAndRevealOnActiveSlot(
                    ch,
                    forcedSlot,
                    directSource
                )
                return@launch
            }
            val source = try {
                streamCache.resolve(nextClip.youtubeId, playerPool.preferredMaxVideoHeight)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (source != null) {
                loadAndRevealOnActiveSlot(ch, forcedSlot, source)
            } else {
                performTune(ch, immediate = true)
            }
        }
    }

    // ---------------------------------------------------------------------
    // Overlays & Settings Toggles
    // ---------------------------------------------------------------------

    fun toggleQuickBar() {
        soundEngine?.playTunerClick()
        _uiState.update {
            val next = !it.showQuickBar
            it.copy(
                showQuickBar = next,
                showGuideOverlay = if (next) false else it.showGuideOverlay,
                showOsd = true
            )
        }
        resetOsdTimer()
    }

    fun toggleGuideOverlay() {
        soundEngine?.playTunerClick()
        _uiState.update {
            val next = !it.showGuideOverlay
            it.copy(
                showGuideOverlay = next,
                showQuickBar = if (next) false else it.showQuickBar,
                showOsd = !next
            )
        }
    }

    fun dismissOverlays() {
        _uiState.update { it.copy(showQuickBar = false, showGuideOverlay = false) }
    }

    fun showOsdBriefly() {
        _uiState.update { it.copy(showOsd = true) }
        resetOsdTimer()
    }

    fun cycleCrtPreset() {
        soundEngine?.playTunerClick()
        val next = _uiState.value.settings.crtPreset.next()
        _uiState.update { it.copy(settings = it.settings.copy(crtPreset = next)) }
        viewModelScope.launch { settingsDataStore.setCrtPreset(next) }
    }

    fun toggleAspectMode() {
        soundEngine?.playTunerClick()
        val next = _uiState.value.settings.aspectMode.toggle()
        _uiState.update { it.copy(settings = it.settings.copy(aspectMode = next)) }
        viewModelScope.launch { settingsDataStore.setAspectMode(next) }
    }

    fun cycleSeasonMode() {
        soundEngine?.playChannelFlip()
        val nextMode = _uiState.value.settings.seasonMode.next()
        val isHoliday = BroadcastClockEngine.isHolidayActive(nextMode)
        val dial = RetroChannelCatalog.buildDial(nextMode)
        val target = dial.firstOrNull { it.number == DEFAULT_CHANNEL_NUMBER } ?: dial.first()

        clearStandbyTracking()
        _uiState.update {
            it.copy(
                settings = it.settings.copy(seasonMode = nextMode),
                isHolidayActive = isHoliday,
                channels = dial
            )
        }
        viewModelScope.launch { settingsDataStore.setSeasonMode(nextMode) }
        tuneToChannel(target, immediate = true, skipFlipSound = true)
    }

    fun toggleSoundEffects() {
        val next = !_uiState.value.settings.soundEffectsEnabled
        _uiState.update { it.copy(settings = it.settings.copy(soundEffectsEnabled = next)) }
        soundEngine?.setEnabled(next)
        if (next) soundEngine?.playTunerClick()
        viewModelScope.launch { settingsDataStore.setSoundEffectsEnabled(next) }
    }

    fun toggleCrtHum() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.settings.crtHumEnabled
        _uiState.update { it.copy(settings = it.settings.copy(crtHumEnabled = next)) }
        soundEngine?.setCrtHumEnabled(next)
        viewModelScope.launch { settingsDataStore.setCrtHumEnabled(next) }
    }

    fun playPowerOffSound() {
        stopWeatherBroadcast()
        soundEngine?.stopAllChannelLoops()
        soundEngine?.playPowerOff()
    }

    /** Adjusts ONLY Retro TV's internal speaker volume — never touches TV/system/Nuvio volume! */
    fun adjustRetroVolume(delta: Float) {
        val current = _uiState.value
        val base = if (current.isRetroMuted) 0f else current.retroVolume
        val next = (base + delta).coerceIn(0f, 1f)
        val muted = next <= 0.001f
        _uiState.update {
            it.copy(
                retroVolume = next,
                isRetroMuted = muted,
                settings = it.settings.copy(retroVolume = next)
            )
        }
        applyEffectiveRetroVolume(if (muted) 0f else next)
        viewModelScope.launch { settingsDataStore.setRetroVolume(next) }
    }

    fun toggleRetroMute() {
        val current = _uiState.value
        val nextMuted = !current.isRetroMuted
        _uiState.update { it.copy(isRetroMuted = nextMuted) }
        applyEffectiveRetroVolume(if (nextMuted) 0f else current.retroVolume)
    }

    private fun effectiveRetroVolume(): Float {
        val s = _uiState.value
        return if (s.isRetroMuted) 0f else s.retroVolume.coerceIn(0f, 1f)
    }

    private fun applyEffectiveRetroVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        soundEngine?.setMasterGain(v)
        weatherHostAudio?.setVolume(v)
        broadcastMusicAudio?.setVolume(v)
        val state = _uiState.value
        val activeSlot = state.activeSlot
        val inBreak = state.isShowingPlutoCommercialBreak
        val ppvLocked = state.isActiveChannelPpvLocked
        val commercialSlot = plutoCommercialSlot
        viewModelScope.launch(Dispatchers.Main) {
            playerPool.peekPlayer(activeSlot)?.let { p ->
                runCatching { p.volume = if (ppvLocked || inBreak) 0f else v }
            }
            if (inBreak && commercialSlot != null) {
                playerPool.peekPlayer(commercialSlot)?.let { p ->
                    runCatching { p.volume = v }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // 1995 Fake PPV Session Unlock & Pluto TV 90s Commercial Interceptor
    // ---------------------------------------------------------------------

    fun unlockActivePpvChannel() {
        val ch = _uiState.value.activeChannel
        if (ch.ppvConfig == null) return
        soundEngine?.playChannelFlip()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    unlockedPpvChannelIds = it.unlockedPpvChannelIds + ch.id,
                    staticIntensity = 0.72f,
                    showVSyncRoll = true,
                    showOsd = true
                )
            }
            applyEffectiveRetroVolume(effectiveRetroVolume())
            resetOsdTimer()
            delay(180L)
            _uiState.update { it.copy(staticIntensity = 0f, showVSyncRoll = false) }
        }
    }

    fun togglePluto90sCommercials() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.settings.pluto90sCommercialsEnabled
        _uiState.update { it.copy(settings = it.settings.copy(pluto90sCommercialsEnabled = next)) }
        viewModelScope.launch { settingsDataStore.setPluto90sCommercialsEnabled(next) }
        val active = _uiState.value.activeChannel
        if (next && isPlutoChannel(active)) {
            startPlutoCommercialInterceptor(active)
        } else {
            exitPlutoCommercialBreakNow(suppressUntilNextShow = false)
            stopPlutoCommercialInterceptor()
            scheduleStandbyPreWarm(active)
        }
    }

    fun exitPlutoCommercialBreakNow(suppressUntilNextShow: Boolean = true) {
        if (suppressUntilNextShow) {
            plutoCommercialSuppressedUntilNonSlate = true
        }
        if (!_uiState.value.isShowingPlutoCommercialBreak) return
        soundEngine?.playTunerClick()
        val activeSlot = _uiState.value.activeSlot
        val commSlot = plutoCommercialSlot
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isShowingPlutoCommercialBreak = false,
                    staticIntensity = 0.45f,
                    showQuickBar = false
                )
            }
            withContext(Dispatchers.Main) {
                if (commSlot != null) {
                    playerPool.peekPlayer(commSlot)?.let { cp ->
                        runCatching {
                            cp.volume = 0f
                            cp.playWhenReady = false
                        }
                    }
                }
                playerPool.peekPlayer(activeSlot)?.let { pp ->
                    runCatching { pp.volume = effectiveRetroVolume() }
                }
            }
            delay(110L)
            _uiState.update { it.copy(staticIntensity = 0f) }
        }
    }

    private fun isPlutoChannel(channel: RetroChannel): Boolean =
        channel.kind == RetroChannelKind.HLS_LIVE &&
            channel.clips.any { PlutoCommercialInterceptor.isPlutoStreamUrl(it.streamUrl) }

    private fun stopPlutoCommercialInterceptor() {
        plutoCommercialMonitorJob?.cancel()
        plutoCommercialMonitorJob = null
        plutoCommercialPreloadJob?.cancel()
        plutoCommercialPreloadJob = null
        plutoSlateTracker.reset()
        plutoCommercialReady = false
        plutoCommercialSlot = null
        plutoCommercialClipTitle = null
        plutoCommercialSuppressedUntilNonSlate = false
    }

    private fun startPlutoCommercialInterceptor(channel: RetroChannel) {
        stopPlutoCommercialInterceptor()
        if (!isPlutoChannel(channel) || !_uiState.value.settings.pluto90sCommercialsEnabled) return

        val generation = sessionGeneration
        val standby = _uiState.value.activeSlot.other()
        plutoCommercialSlot = standby

        // 1) Silently pre-buffer a 90s commercial compilation onto the standby ExoPlayer slot
        plutoCommercialPreloadJob = viewModelScope.launch {
            val pool = RetroChannelCatalog.commercialsVaultClips
            if (pool.isEmpty()) return@launch
            val startIdx = Math.floorMod(plutoCommercialRotationIndex, pool.size)
            var chosenClip: com.nuvio.tv.retrotv.model.RetroClip? = null
            var chosenSource: TrailerPlaybackSource? = null
            for (attempt in 0 until minOf(4, pool.size)) {
                val cand = pool[(startIdx + attempt) % pool.size]
                if (streamCache.isDead(cand.youtubeId)) continue
                val src = try {
                    streamCache.resolve(cand.youtubeId, playerPool.preferredMaxVideoHeight)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (src != null) {
                    chosenClip = cand
                    chosenSource = src
                    plutoCommercialRotationIndex = (startIdx + attempt) % pool.size
                    break
                }
            }
            val clip = chosenClip ?: return@launch
            val source = chosenSource ?: return@launch
            if (!isActive || generation != sessionGeneration || _uiState.value.activeChannel.id != channel.id) return@launch

            val clipDurMs = (clip.durationSec * 1000L).coerceAtLeast(180_000L)
            plutoCommercialClipDurationMs = clipDurMs
            plutoCommercialClipTitle = clip.title
            val safeSeekMs = plutoCommercialOffsetMs.coerceIn(0L, (clipDurMs - 120_000L).coerceAtLeast(0L))

            val readyDeferred = CompletableDeferred<Boolean>()
            val prepListener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) readyDeferred.complete(true)
                }
                override fun onPlayerError(error: PlaybackException) {
                    Log.w(TAG, "Pluto 90s commercial preload error (${clip.youtubeId}): ${error.message}")
                    streamCache.markDead(clip.youtubeId)
                    readyDeferred.complete(false)
                }
            }
            val ready = try {
                withContext(Dispatchers.Main) {
                    val cp = playerPool.getPlayer(standby)
                    cp.addListener(prepListener)
                    cp.stop()
                    cp.clearMediaItems()
                    cp.volume = 0f
                    cp.setMediaSource(playerPool.buildMediaSource(source), safeSeekMs)
                    cp.prepare()
                    cp.playWhenReady = false
                }
                withTimeoutOrNull(9_000L) { readyDeferred.await() } == true
            } finally {
                withContext(NonCancellable + Dispatchers.Main) {
                    playerPool.peekPlayer(standby)?.let { cp ->
                        runCatching { cp.removeListener(prepListener) }
                    }
                }
            }
            if (ready && isActive && generation == sessionGeneration && _uiState.value.activeChannel.id == channel.id) {
                plutoCommercialReady = true
                Log.d(TAG, "Pluto 90s commercial reel READY on $standby: ${clip.title} @ ${safeSeekMs / 1000}s")
            }
        }

        // 2) Poll playhead-synced HLS manifest segments every 600ms to catch Pluto holding slates
        plutoCommercialMonitorJob = viewModelScope.launch {
            while (isActive && generation == sessionGeneration && _uiState.value.activeChannel.id == channel.id) {
                delay(600L)
                if (!_uiState.value.settings.pluto90sCommercialsEnabled) break

                val activeSlot = _uiState.value.activeSlot
                val sample = withContext(Dispatchers.Main) {
                    val pp = playerPool.peekPlayer(activeSlot) ?: return@withContext null
                    pp.currentManifest to pp.currentPosition
                } ?: continue

                val (manifest, playheadMs) = sample
                val windows = PlutoCommercialInterceptor.extractSegmentWindowsFromManifest(manifest)
                val seg = PlutoCommercialInterceptor.resolvePlayheadSegment(windows, playheadMs)
                val isSlateNow = seg != null && PlutoCommercialInterceptor.isPlutoHoldingSlateSegment(
                    uri = seg.uri,
                    title = seg.title,
                    hasCueOutTag = seg.hasCueOutTag
                )
                if (!isSlateNow) {
                    plutoCommercialSuppressedUntilNonSlate = false
                }
                val inBreak = plutoSlateTracker.onTick(isSlateNow)

                if (inBreak && !_uiState.value.isShowingPlutoCommercialBreak &&
                    !plutoCommercialSuppressedUntilNonSlate && plutoCommercialReady
                ) {
                    // Swap instantaneously to preloaded 90s commercials while Pluto stays live & muted
                    val commSlot = plutoCommercialSlot ?: continue
                    soundEngine?.playTunerClick()
                    _uiState.update {
                        it.copy(
                            isShowingPlutoCommercialBreak = true,
                            plutoCommercialTitle = plutoCommercialClipTitle,
                            staticIntensity = 0.52f
                        )
                    }
                    withContext(Dispatchers.Main) {
                        playerPool.peekPlayer(activeSlot)?.let { pp -> runCatching { pp.volume = 0f } }
                        playerPool.peekPlayer(commSlot)?.let { cp ->
                            runCatching {
                                cp.volume = effectiveRetroVolume()
                                cp.playWhenReady = true
                            }
                        }
                    }
                    delay(110L)
                    _uiState.update { it.copy(staticIntensity = 0f) }
                } else if (!inBreak && _uiState.value.isShowingPlutoCommercialBreak) {
                    // Pluto show resumed! Snap back immediately and advance 90s ad reel for next break
                    val commSlot = plutoCommercialSlot
                    soundEngine?.playTunerClick()
                    _uiState.update {
                        it.copy(
                            isShowingPlutoCommercialBreak = false,
                            staticIntensity = 0.48f
                        )
                    }
                    withContext(Dispatchers.Main) {
                        if (commSlot != null) {
                            playerPool.peekPlayer(commSlot)?.let { cp ->
                                runCatching {
                                    cp.volume = 0f
                                    cp.playWhenReady = false
                                    val nextPos = cp.currentPosition + 90_000L
                                    if (plutoCommercialClipDurationMs > 180_000L && nextPos < plutoCommercialClipDurationMs - 60_000L) {
                                        cp.seekTo(nextPos)
                                        plutoCommercialOffsetMs = nextPos
                                    } else {
                                        plutoCommercialRotationIndex++
                                        plutoCommercialOffsetMs = 60_000L
                                        cp.seekTo(60_000L)
                                    }
                                }
                            }
                        }
                        playerPool.peekPlayer(activeSlot)?.let { pp ->
                            runCatching { pp.volume = effectiveRetroVolume() }
                        }
                    }
                    delay(110L)
                    _uiState.update { it.copy(staticIntensity = 0f) }
                }
            }
        }
    }

    fun narrationPositionMs(): Long? = weatherHostAudio?.currentPositionMs()

    private fun stopWeatherBroadcast() {
        weatherLiveJob?.cancel()
        weatherLiveJob = null
        knnMetadataJob?.cancel()
        knnMetadataJob = null
        weatherHostAudio?.stop()
        broadcastMusicAudio?.stop()
        soundEngine?.setWeatherMusicDucked(false)
        _uiState.update { it.copy(isWeatherHostSpeaking = false) }
    }

    private fun startChannelMusicOrFallback(musicUrl: String?) {
        if (!musicUrl.isNullOrBlank()) {
            soundEngine?.stopAllChannelLoops()
            broadcastMusicAudio?.start(
                url = musicUrl,
                volume = effectiveRetroVolume(),
                onError = {
                    soundEngine?.startWeatherMusic(0.22f)
                }
            )
        } else {
            broadcastMusicAudio?.stop()
            soundEngine?.startWeatherMusic(0.22f)
        }
    }

    private fun startAnchorNarration(
        narrationUrl: String?,
        loop: Boolean = false,
        broadcastClockResume: Boolean = false
    ) {
        if (narrationUrl.isNullOrBlank()) return
        weatherHostAudio?.start(
            url = narrationUrl,
            volume = effectiveRetroVolume(),
            loop = loop,
            broadcastClockResume = broadcastClockResume,
            onSpeakingChanged = { speaking ->
                broadcastMusicAudio?.setDucked(speaking)
                soundEngine?.setWeatherMusicDucked(speaking)
                _uiState.update { it.copy(isWeatherHostSpeaking = speaking) }
                if (speaking && _uiState.value.activeChannel.kind == RetroChannelKind.KNN_NEWS && knnMetadataJob == null) {
                    val generation = sessionGeneration
                    knnMetadataJob = viewModelScope.launch {
                        try {
                            val fresh = extraChannelsRepository.fetchKnnNews(force = false)
                            if (sessionStarted && generation == sessionGeneration && _uiState.value.activeChannel.kind == RetroChannelKind.KNN_NEWS) {
                                _uiState.update { it.copy(knnNews = fresh) }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // ignore
                        }
                    }
                }
            }
        )
    }

    private fun startGlobalWeatherAlertWatcher() {
        globalAlertJob?.cancel()
        globalAlertJob = viewModelScope.launch {
            var lastAlertText: String? = null
            var lastSeverity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE
            var lastShownAtMs = 0L
            while (coroutineContextActive()) {
                try {
                    val w = weatherRepository.fetchLiveWeather(force = false)
                    val raw = w?.weatherBrain?.ecccAlert.orEmpty().trim()
                    val severity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.classifyAlert(
                        rawText = raw,
                        alertLevel = w?.weatherBrain?.ecccAlertLevel?.takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }
                            ?: w?.weatherBrain?.alertLevel
                    )
                    val nowMs = System.currentTimeMillis()
                    if (severity != com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE) {
                        val shouldFire = com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.shouldBroadcast(
                            nowMs = nowMs,
                            severity = severity,
                            normalizedText = raw,
                            lastShownAtMs = lastShownAtMs,
                            lastSeverity = lastSeverity,
                            lastText = lastAlertText
                        )
                        if (shouldFire) {
                            val isUpgradeOrNew = severity.ordinal > lastSeverity.ordinal || !raw.equals(lastAlertText, ignoreCase = true)
                            lastAlertText = raw
                            lastSeverity = severity
                            lastShownAtMs = nowMs
                            val isRedWarning = severity == com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WARNING
                            if (isUpgradeOrNew && com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.shouldPlayWarningSound(severity)) {
                                soundEngine?.playWeatherAlertTone()
                            }
                            val prefix = com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.bannerPrefix(severity)
                            _uiState.update {
                                it.copy(
                                    globalWeatherAlertText = "$prefix: $raw",
                                    globalWeatherAlertIsWarning = isRedWarning,
                                    globalWeatherAlertSeverity = severity
                                )
                            }
                            // Only RED WARNING stays pinned continuously on every channel until ECCC removes it!
                            // YELLOW WARNING appears once every 5 mins (~28s), WATCH every 10 mins (~26s), STATEMENT hourly (~24s), then vanishes.
                            if (!isRedWarning) {
                                val displayMs = when (severity) {
                                    com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.YELLOW_WARNING -> 28_000L
                                    com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WATCH -> 26_000L
                                    else -> 24_000L
                                }
                                delay(displayMs)
                                _uiState.update {
                                    it.copy(
                                        globalWeatherAlertText = null,
                                        globalWeatherAlertIsWarning = false,
                                        globalWeatherAlertSeverity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE
                                    )
                                }
                            }
                        }
                    } else {
                        lastAlertText = null
                        lastSeverity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE
                        lastShownAtMs = 0L
                        _uiState.update {
                            if (it.globalWeatherAlertText != null) {
                                it.copy(
                                    globalWeatherAlertText = null,
                                    globalWeatherAlertIsWarning = false,
                                    globalWeatherAlertSeverity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE
                                )
                            } else it
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // ignore transient fetch failures
                }
                // Poll every 60s so upgrades (Statement -> Watch -> Warning) and Watch 10-min refreshes fire promptly.
                delay(60_000L)
            }
        }
    }

    private fun startWeatherBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            val live = weatherRepository.fetchLiveWeather(force = false, allowStale = true)
            if (live != null) {
                _uiState.update { it.copy(liveWeather = live) }
                startChannelMusicOrFallback(live.musicUrl)
                if (coroutineContextActive()) {
                    // Stormy McDaniels runs continuously on broadcast clock: tuning away & back resumes mid-show!
                    startAnchorNarration(live.narrationUrl, loop = true, broadcastClockResume = true)
                }
            } else {
                soundEngine?.startWeatherMusic(0.22f)
            }
            while (coroutineContextActive()) {
                delay(180_000L)
                val fresh = weatherRepository.fetchLiveWeather(force = false, allowStale = false)
                if (fresh != null) {
                    _uiState.update { it.copy(liveWeather = fresh) }
                }
            }
        }
    }

    private fun startEventsBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            var firstPass = true
            while (coroutineContextActive()) {
                val ev = weatherRepository.fetchWeeklyEvents(force = !firstPass, allowStale = firstPass)
                _uiState.update { it.copy(weeklyEvents = ev) }
                if (firstPass) {
                    startChannelMusicOrFallback(ev.musicUrl)
                }
                if (!coroutineContextActive()) break
                startAnchorNarration(ev.narrationUrl)
                firstPass = false
                delay(62_000L)
            }
        }
    }

    private fun startFinanceBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            val fin = weatherRepository.fetchFinanceSnapshot(force = false, allowStale = true)
            _uiState.update { it.copy(financeSnapshot = fin) }
            startChannelMusicOrFallback(fin.musicUrl)
            if (coroutineContextActive()) {
                startAnchorNarration(fin.narrationUrl, loop = true, broadcastClockResume = false)
            }
            while (coroutineContextActive()) {
                delay(180_000L)
                val fresh = weatherRepository.fetchFinanceSnapshot(force = false, allowStale = false)
                _uiState.update { it.copy(financeSnapshot = fresh) }
            }
        }
    }

    private fun startMarqueeBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            val mq = extraChannelsRepository.fetchMarqueeShow(force = false, allowStale = true)
            _uiState.update { it.copy(marqueeShow = mq) }
            startChannelMusicOrFallback(mq.musicUrl)
            if (coroutineContextActive()) {
                startAnchorNarration(mq.narrationUrl, loop = true, broadcastClockResume = false)
            }
        }
    }

    private fun startEclipseTop10Broadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            val show = extraChannelsRepository.fetchEclipseTop10(force = false, allowStale = true)
            _uiState.update { it.copy(eclipseTop10Show = show) }
        }
    }

    private fun startDepartureLoungeBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            val show = extraChannelsRepository.fetchDepartureLounge(force = false, allowStale = true)
            _uiState.update { it.copy(departureLoungeShow = show) }
        }
    }

    private fun startReelzBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            val feed = extraChannelsRepository.fetchReelzFeed(force = false, allowStale = true)
            _uiState.update { it.copy(reelzFeed = feed) }
        }
    }

    private fun startKnnBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            var firstPass = true
            while (coroutineContextActive()) {
                val knn = extraChannelsRepository.fetchKnnNews(force = false, allowStale = firstPass)
                _uiState.update { it.copy(knnNews = knn) }
                if (firstPass) {
                    startChannelMusicOrFallback(knn.musicUrl)
                }
                if (!coroutineContextActive()) break
                if (!_uiState.value.isWeatherHostSpeaking) {
                    startAnchorNarration(knn.narrationUrl, loop = true, broadcastClockResume = false)
                }
                firstPass = false
                delay(KNN_REFRESH_MS)
            }
        }
    }

    private fun startWarRoomBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            while (coroutineContextActive()) {
                val tel = extraChannelsRepository.fetchWarRoom()
                _uiState.update { it.copy(warRoomTelemetry = tel) }
                delay(10_000L)
            }
        }
    }

    fun executeWarRoomAction(action: String) {
        soundEngine?.playTunerClick()
        viewModelScope.launch {
            val msg = extraChannelsRepository.executeWarRoomAction(action)
            _uiState.update { it.copy(warRoomActionMessage = msg) }
            delay(1_200L)
            val refreshed = extraChannelsRepository.fetchWarRoom()
            _uiState.update { it.copy(warRoomTelemetry = refreshed) }
            delay(4_500L)
            _uiState.update { it.copy(warRoomActionMessage = null) }
        }
    }

    private fun startVacuumBroadcast() {
        stopWeatherBroadcast()
        weatherLiveJob = viewModelScope.launch {
            while (coroutineContextActive()) {
                val vac = extraChannelsRepository.fetchVacuumStatus()
                _uiState.update { it.copy(vacuumStatus = vac) }
                delay(12_000L)
            }
        }
    }

    fun dispatchVacuumCommand(robotId: String, action: String) {
        soundEngine?.playTunerClick()
        viewModelScope.launch {
            val msg = extraChannelsRepository.sendVacuumCommand(robotId, action)
            _uiState.update { it.copy(vacuumCommandMessage = msg) }
            delay(1_200L)
            val refreshed = extraChannelsRepository.fetchVacuumStatus()
            _uiState.update { it.copy(vacuumStatus = refreshed) }
            delay(4_500L)
            _uiState.update { it.copy(vacuumCommandMessage = null) }
        }
    }

    private fun triggerCherHostIntroIfNeeded(channel: RetroChannel) {
        if (channel.id != "retro_cher_tv") return
        viewModelScope.launch {
            val intro = extraChannelsRepository.fetchCherIntro() ?: return@launch
            if (_uiState.value.activeChannel.id != "retro_cher_tv" || intro.audioUrl.isBlank()) return@launch
            weatherHostAudio?.start(
                url = intro.audioUrl,
                volume = effectiveRetroVolume(),
                onSpeakingChanged = { speaking ->
                    val targetVol = if (speaking) effectiveRetroVolume() * 0.22f else effectiveRetroVolume()
                    playerPool.peekPlayer(_uiState.value.activeSlot)?.volume = targetVol
                }
            )
        }
    }

    // ---------------------------------------------------------------------
    // Core Dual-Slot Instant Tuning Engine
    // ---------------------------------------------------------------------

    private suspend fun performTune(channel: RetroChannel, immediate: Boolean) {
        if (channel.isFakeChannel) {
            withContext(Dispatchers.Main) {
                detachActiveListener()
                playerPool.stopAll()
            }
            clearStandbyTracking()
            delay(FAKE_STATIC_MS)
            _uiState.update {
                it.copy(
                    staticIntensity = 0f,
                    showVSyncRoll = false,
                    isTuning = false,
                    broadcastSlot = null
                )
            }
            when (channel.kind) {
                RetroChannelKind.STATIC_SNOW,
                RetroChannelKind.SCRAMBLED -> soundEngine?.startContinuousStatic()
                RetroChannelKind.SMPTE_BARS -> soundEngine?.startTestTone()
                RetroChannelKind.PREVUE_GUIDE -> {
                    broadcastMusicAudio?.startRawResource(
                        context = appContext,
                        resId = R.raw.retro_tv_guide_theme,
                        volume = effectiveRetroVolume()
                    )
                }
                RetroChannelKind.WEATHER_SCAN -> startWeatherBroadcast()
                RetroChannelKind.KNN_NEWS -> startKnnBroadcast()
                RetroChannelKind.MARQUEE_TV -> startMarqueeBroadcast()
                RetroChannelKind.ECLIPSE_TOP10 -> startEclipseTop10Broadcast()
                RetroChannelKind.DEPARTURE_LOUNGE -> startDepartureLoungeBroadcast()
                RetroChannelKind.REELZ_TV -> startReelzBroadcast()
                RetroChannelKind.WEEKLY_EVENTS -> startEventsBroadcast()
                RetroChannelKind.FINANCE_90S -> startFinanceBroadcast()
                RetroChannelKind.ROBOT_VACUUM -> startVacuumBroadcast()
                RetroChannelKind.HINDSIGHT_CLUB -> startHindsightClubMonitor()
                RetroChannelKind.HIDDEN_100 -> startWarRoomBroadcast()
                RetroChannelKind.EASTER_EGG -> {
                    if (channel.number == 71 || channel.number == 90) {
                        soundEngine?.startContinuousStatic(0.10f)
                    }
                }
                else -> Unit
            }
            persistLastChannel(channel.number)
            scheduleStandbyPreWarm(channel)
            scheduleNeighborUrlPrefetch(channel)
            return
        }

        // Ultra-short debounce (75ms) so rapid flipping stays snappy without spamming YouTube
        if (!immediate) {
            delay(YOUTUBE_DEBOUNCE_MS)
        }

        // FAST PATH: Pre-warmed Standby ExoPlayer is ALREADY buffered & ready!
        val prewarmSlot = standbySlot
        val prewarmBroadcast = standbyBroadcastSlot
        val scheduled = BroadcastClockEngine.resolveNow(channel, System.currentTimeMillis())
        if (standbyChannelId == channel.id && standbyReady && prewarmSlot != null && prewarmBroadcast != null && playerPool.peekPlayer(prewarmSlot)?.playbackState == Player.STATE_READY && (channel.kind == RetroChannelKind.HLS_LIVE || scheduled?.clip?.youtubeId == prewarmBroadcast.clip.youtubeId)) {
            Log.d(TAG, "INSTANT PRE-WARM HIT for CH ${channel.formattedNumber} (${channel.callSign}) on $prewarmSlot")
            delay(PREWARM_HIT_STATIC_MS)

            val promotedBroadcast = BroadcastClockEngine.resolveNow(
                channel, System.currentTimeMillis(), streamCache.deadIdsSnapshot()
            ) ?: prewarmBroadcast
            if (channel.kind != RetroChannelKind.HLS_LIVE &&
                promotedBroadcast.clip.youtubeId != prewarmBroadcast.clip.youtubeId
            ) {
                clearStandbyTracking()
                performTune(channel, immediate = true)
                return
            }

            val oldSlot = _uiState.value.activeSlot
            val isPpvLocked = channel.ppvConfig != null && channel.id !in _uiState.value.unlockedPpvChannelIds
            withContext(Dispatchers.Main) {
                val standbyPlayer = playerPool.getPlayer(prewarmSlot)
                if (channel.kind != RetroChannelKind.HLS_LIVE) {
                    // Exact seek: no 35m modulo. Seek to the true broadcast position.
                    val exactTarget = promotedBroadcast.seekPositionMs.coerceAtLeast(0L)
                    if (abs(standbyPlayer.currentPosition - exactTarget) > DRIFT_TOLERANCE_MS) {
                        standbyPlayer.seekTo(exactTarget)
                    }
                } else {
                    standbyPlayer.seekToDefaultPosition()
                }
                standbyPlayer.volume = if (isPpvLocked) 0f else effectiveRetroVolume()
                standbyPlayer.playWhenReady = true
                attachActiveListener(standbyPlayer, channel, promotedBroadcast)
                if (oldSlot != prewarmSlot) {
                    playerPool.stopSlot(oldSlot)
                }
            }

            clearStandbyTracking()
            _uiState.update {
                it.copy(
                    activeSlot = prewarmSlot,
                    broadcastSlot = promotedBroadcast,
                    staticIntensity = 0f,
                    showVSyncRoll = false,
                    isTuning = false,
                    deadYoutubeIds = streamCache.deadIdsSnapshot()
                )
            }
            persistLastChannel(channel.number)
            if (isPlutoChannel(channel) && _uiState.value.settings.pluto90sCommercialsEnabled) {
                startPlutoCommercialInterceptor(channel)
            } else {
                scheduleStandbyPreWarm(channel)
            }
            scheduleNeighborUrlPrefetch(channel)
            return
        }

        // Start prefetching neighbor URLs in parallel right away so subsequent flips are instant!
        scheduleNeighborUrlPrefetch(channel)

        // COLD / URL-CACHE-HIT PATH
        val nowMs = System.currentTimeMillis()
        val resolvedPair = resolvePlayableClipForChannel(channel, nowMs)
        if (resolvedPair == null) {
            _uiState.update {
                it.copy(
                    staticIntensity = 0.85f,
                    showVSyncRoll = true,
                    isTuning = false,
                    deadYoutubeIds = streamCache.deadIdsSnapshot()
                )
            }
            soundEngine?.startContinuousStatic(0.18f)
            scheduleUnavailableRetry(channel)
            return
        }

        val (slot, source) = resolvedPair
        loadAndRevealOnActiveSlot(channel, slot, source)
        persistLastChannel(channel.number)
        if (isPlutoChannel(channel) && _uiState.value.settings.pluto90sCommercialsEnabled) {
            startPlutoCommercialInterceptor(channel)
        } else {
            scheduleStandbyPreWarm(channel)
        }
    }

    private suspend fun resolvePlayableClipForChannel(
        channel: RetroChannel,
        nowMs: Long
    ): Pair<ScheduledBroadcastSlot, TrailerPlaybackSource>? {
        val primary = BroadcastClockEngine.resolveNow(channel, nowMs, streamCache.deadIdsSnapshot())
            ?: return null

        val deadIds = streamCache.deadIdsSnapshot()
        val candidateIndices = buildPlayableCandidateIndices(channel.clips, primary.clipIndex, deadIds).let { indices ->
            if (channel.id == "retro_sick_day" && _uiState.value.settings.sickDayFamilyMode) {
                val safe = indices.filter { channel.clips[it].familySafe }
                safe.ifEmpty { indices }
            } else {
                indices
            }
        }

        for (idx in candidateIndices) {
            val clip = channel.clips[idx]
            val vid = clip.youtubeId
            if (channel.kind == RetroChannelKind.HLS_LIVE && !clip.streamUrl.isNullOrBlank()) {
                val slot = if (idx == primary.clipIndex) {
                    primary
                } else {
                    val nextClip = BroadcastClockEngine.resolveNextAfter(channel, idx, deadIds)
                    ScheduledBroadcastSlot(
                        clip = clip,
                        clipIndex = idx,
                        seekPositionMs = 0L,
                        remainingMs = clip.durationSec * 1000L,
                        nextClip = nextClip
                    )
                }
                return slot to TrailerPlaybackSource(
                    videoUrl = clip.streamUrl!!,
                    audioUrl = null
                )
            }
            val source = try {
                streamCache.resolve(vid, playerPool.preferredMaxVideoHeight)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (source != null) {
                val slot = if (idx == primary.clipIndex) {
                    primary
                } else {
                    val nextClip = BroadcastClockEngine.resolveNextAfter(channel, idx, deadIds)
                    ScheduledBroadcastSlot(
                        clip = clip,
                        clipIndex = idx,
                        seekPositionMs = 0L,
                        remainingMs = clip.durationSec * 1000L,
                        nextClip = nextClip
                    )
                }
                return slot to source
            }
            if (streamCache.isRateLimited()) return null
        }
        return null
    }

    internal fun buildPlayableCandidateIndices(
        clips: List<com.nuvio.tv.retrotv.model.RetroClip>,
        primaryClipIndex: Int,
        deadIds: Set<String>
    ): List<Int> = com.nuvio.tv.retrotv.playback.RetroPlaybackPolicy.candidateIndices(
        clips = clips,
        primaryIndex = primaryClipIndex,
        deadIds = deadIds,
        limit = MAX_FALLBACK_CLIPS
    )

    private suspend fun loadAndRevealOnActiveSlot(
        channel: RetroChannel,
        slot: ScheduledBroadcastSlot,
        source: TrailerPlaybackSource,
        retryDepth: Int = 0
    ) {
        val targetSlot = _uiState.value.activeSlot
        val otherSlot = targetSlot.other()
        val readyDeferred = CompletableDeferred<Boolean>()
        // Exact seek: no 35m modulo. Seek to the true broadcast position.
        val targetSeekMs = slot.seekPositionMs.coerceAtLeast(0L)

        val tempListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    readyDeferred.complete(true)
                }
            }

            override fun onRenderedFirstFrame() {
                readyDeferred.complete(true)
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "Error loading ${slot.clip.youtubeId}: ${error.message}")
                streamCache.markDead(slot.clip.youtubeId)
                readyDeferred.complete(false)
            }
        }

        val ready: Boolean? = try {
            withContext(Dispatchers.Main) {
                detachActiveListener()
                playerPool.stopSlot(otherSlot)
                clearStandbyTracking()
                val player = playerPool.getPlayer(targetSlot)
                player.addListener(tempListener)
                player.stop()
                player.clearMediaItems()
                player.volume = 0f
                val mediaSource = playerPool.buildMediaSource(source)
                if (channel.kind == RetroChannelKind.HLS_LIVE) {
                    player.setMediaSource(mediaSource)
                } else {
                    player.setMediaSource(mediaSource, targetSeekMs)
                }
                player.prepare()
                player.playWhenReady = true
            }
            withTimeoutOrNull(READY_TIMEOUT_MS) { readyDeferred.await() }
        } finally {
            // CRITICAL: Always remove tempListener even on coroutine cancellation!
            withContext(NonCancellable + Dispatchers.Main) {
                playerPool.peekPlayer(targetSlot)?.let { p ->
                    runCatching { p.removeListener(tempListener) }
                }
            }
        }

        if (!coroutineContextActive()) return

        if (ready == true) {
            val isPpvLocked = channel.ppvConfig != null && channel.id !in _uiState.value.unlockedPpvChannelIds
            withContext(Dispatchers.Main) {
                val player = playerPool.getPlayer(targetSlot)
                player.volume = if (isPpvLocked) 0f else effectiveRetroVolume()
                attachActiveListener(player, channel, slot)
            }
            _uiState.update {
                it.copy(
                    broadcastSlot = slot,
                    staticIntensity = 0f,
                    showVSyncRoll = false,
                    isTuning = false,
                    deadYoutubeIds = streamCache.deadIdsSnapshot()
                )
            }
            val canonicalId = if (channel.kind == RetroChannelKind.HLS_LIVE) "hls:${slot.clip.youtubeId}" else "yt:${slot.clip.youtubeId}"
            sourceRegistry.markPlayable(canonicalId)
            return
        }

        // Auto-recover to next clip on this channel silently (up to 3 retries)
        if (retryDepth < 3) {
            if (ready == null) {
                streamCache.markDead(slot.clip.youtubeId)
                val canonicalId = if (channel.kind == RetroChannelKind.HLS_LIVE) "hls:${slot.clip.youtubeId}" else "yt:${slot.clip.youtubeId}"
                sourceRegistry.quarantine(canonicalId, "player_timeout_or_error")
            }
            _uiState.update { it.copy(deadYoutubeIds = streamCache.deadIdsSnapshot()) }
            val fallback = resolvePlayableClipForChannel(channel, System.currentTimeMillis())
            if (fallback != null && fallback.first.clip.youtubeId != slot.clip.youtubeId) {
                loadAndRevealOnActiveSlot(channel, fallback.first, fallback.second, retryDepth + 1)
                return
            }
        }

        // All fallbacks failed: show unavailable UI and schedule a bounded auto retry.
        _uiState.update {
            it.copy(
                broadcastSlot = slot,
                staticIntensity = 0.85f,
                showVSyncRoll = true,
                isTuning = false,
                deadYoutubeIds = streamCache.deadIdsSnapshot()
            )
        }
        soundEngine?.startContinuousStatic(0.18f)
        scheduleUnavailableRetry(channel)
    }

    private fun scheduleUnavailableRetry(channel: RetroChannel) {
        unavailableRetryJob?.cancel()
        if (unavailableAutoRetryCount >= MAX_UNAVAILABLE_AUTO_RETRIES) {
            Log.d(TAG, "Unavailable auto-retry budget exhausted for CH ${channel.formattedNumber}")
            return
        }
        unavailableAutoRetryCount++
        val generation = sessionGeneration
        unavailableRetryJob = viewModelScope.launch {
            delay(UNAVAILABLE_RETRY_MS * unavailableAutoRetryCount)
            if (generation != sessionGeneration || !sessionStarted) return@launch
            if (_uiState.value.activeChannel.id != channel.id) return@launch
            tuneToChannel(channel, immediate = true, skipFlipSound = true, automaticRetry = true)
        }
    }

    /**
     * Rapidly pre-buffers the next YouTube channel in your surfing direction into the Standby
     * ExoPlayer slot so the next channel flip snaps in instantaneously (~95ms static flash)!
     */
    private fun scheduleStandbyPreWarm(currentChannel: RetroChannel) {
        standbyPrewarmJob?.cancel()
        standbyPrewarmJob = viewModelScope.launch {
            delay(STANDBY_PREWARM_DELAY_MS)
            val dial = _uiState.value.channels
            if (dial.isEmpty() || streamCache.isRateLimited()) return@launch

            val idx = dial.indexOfFirst { it.id == currentChannel.id }
            if (idx < 0) return@launch

            var nextYtChannel: RetroChannel? = null
            for (step in 1 until dial.size) {
                val cand = dial[Math.floorMod(idx + step * lastSurfDirection, dial.size)]
                if (!cand.isFakeChannel && cand.id != currentChannel.id) {
                    nextYtChannel = cand
                    break
                }
            }
            if (nextYtChannel == null) return@launch

            val nowMs = System.currentTimeMillis()
            val slot = BroadcastClockEngine.resolveNow(
                nextYtChannel, nowMs, streamCache.deadIdsSnapshot()
            ) ?: return@launch

            val source = if (nextYtChannel.kind == RetroChannelKind.HLS_LIVE && !slot.clip.streamUrl.isNullOrBlank()) {
                TrailerPlaybackSource(videoUrl = slot.clip.streamUrl!!, audioUrl = null)
            } else {
                try {
                    streamCache.resolve(slot.clip.youtubeId, playerPool.preferredMaxVideoHeight)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@launch
                }
            } ?: return@launch

            val targetStandby = _uiState.value.activeSlot.other()
            standbyChannelId = nextYtChannel.id
            standbyBroadcastSlot = slot
            standbySlot = targetStandby
            standbyReady = false

            val readySignal = CompletableDeferred<Boolean>()
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) readySignal.complete(true)
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.w(TAG, "Standby pre-warm error on CH ${nextYtChannel.formattedNumber}: ${error.message}")
                    streamCache.markDead(slot.clip.youtubeId)
                    readySignal.complete(false)
                }
            }

            val ok = try {
                withContext(Dispatchers.Main) {
                    val player = playerPool.getPlayer(targetStandby)
                    player.addListener(listener)
                    player.stop()
                    player.clearMediaItems()
                    player.volume = 0f
                    val ms = playerPool.buildMediaSource(source)
                    if (nextYtChannel.kind == RetroChannelKind.HLS_LIVE) {
                        player.setMediaSource(ms)
                    } else {
                        // Exact seek: no 35m modulo.
                        player.setMediaSource(ms, slot.seekPositionMs.coerceAtLeast(0L))
                    }
                    player.prepare()
                    player.playWhenReady = false
                }
                withTimeoutOrNull(8_000L) { readySignal.await() } == true
            } finally {
                withContext(NonCancellable + Dispatchers.Main) {
                    playerPool.peekPlayer(targetStandby)?.let { p ->
                        runCatching { p.removeListener(listener) }
                    }
                }
            }

            // Prewarm is only valid if the player is STATE_READY AND still matches the tracked
            // media/current clip. Otherwise clear tracking so a stale prewarm is never used.
            val stillMatches = ok &&
                standbyChannelId == nextYtChannel.id &&
                standbySlot == targetStandby &&
                standbyBroadcastSlot?.clip?.youtubeId == slot.clip.youtubeId
            if (isActive && stillMatches) {
                standbyReady = true
                Log.d(TAG, "Standby pre-warm READY for CH ${nextYtChannel.formattedNumber}")
            } else {
                if (standbyChannelId == nextYtChannel.id && standbySlot == targetStandby) {
                    clearStandbyTracking()
                }
                Log.d(TAG, "Standby pre-warm FAILED for CH ${nextYtChannel.formattedNumber}")
            }
        }
    }

    /**
     * Background Wave Prefetcher: silently resolves YouTube stream URLs for the nearest 6
     * channels (+1, -1, +2, -2, +3, -3) with concurrency 3 so channel flipping skips the 1.5–2s
     * InnerTube extraction step completely! Zero ExoPlayers/decoders touched.
     */
    private fun scheduleNeighborUrlPrefetch(currentChannel: RetroChannel) {
        neighborPrefetchJob?.cancel()
        neighborPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val dial = _uiState.value.channels
            if (dial.isEmpty() || streamCache.isRateLimited()) return@launch
            val idx = dial.indexOfFirst { it.id == currentChannel.id }
            if (idx < 0) return@launch

            val offsets = listOf(
                lastSurfDirection,
                -lastSurfDirection,
                lastSurfDirection * 2,
                -lastSurfDirection * 2,
                lastSurfDirection * 3,
                -lastSurfDirection * 3
            )
            val targets = offsets.map { off ->
                dial[Math.floorMod(idx + off, dial.size)]
            }.filter { it.kind == RetroChannelKind.YOUTUBE && it.id != currentChannel.id }
                .distinctBy { it.id }

            val gate = Semaphore(3)
            val nowMs = System.currentTimeMillis()
            coroutineScope {
                targets.map { ch ->
                    async {
                        if (!isActive || streamCache.isRateLimited()) return@async
                        val slot = BroadcastClockEngine.resolveNow(ch, nowMs, streamCache.deadIdsSnapshot())
                            ?: return@async
                        if (streamCache.peekCached(slot.clip.youtubeId) != null) return@async
                        gate.withPermit {
                            if (isActive && !streamCache.isRateLimited()) {
                                try {
                                    streamCache.resolve(slot.clip.youtubeId, playerPool.preferredMaxVideoHeight)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    // ignore prefetch failure
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun coroutineContextActive(): Boolean = kotlin.coroutines.coroutineContext.isActive

    private fun attachActiveListener(
        player: ExoPlayer,
        channel: RetroChannel,
        slot: ScheduledBroadcastSlot
    ) {
        detachActiveListener()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    Log.d(TAG, "Clip ended on CH ${channel.formattedNumber}, advancing broadcast...")
                    skipCurrentClip()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "Runtime playback error on CH ${channel.formattedNumber}: ${error.message}")
                streamCache.markDead(slot.clip.youtubeId)
                _uiState.update { it.copy(deadYoutubeIds = streamCache.deadIdsSnapshot()) }
                skipCurrentClip()
            }
        }
        player.addListener(listener)
        activePlaybackListener = player to listener
    }

    private fun detachActiveListener() {
        activePlaybackListener?.let { (player, listener) ->
            runCatching { player.removeListener(listener) }
        }
        activePlaybackListener = null
    }

    private fun clearStandbyTracking() {
        standbyChannelId = null
        standbyBroadcastSlot = null
        standbySlot = null
        standbyReady = false
    }

    private fun resetOsdTimer() {
        osdHideJob?.cancel()
        osdHideJob = viewModelScope.launch {
            delay(OSD_AUTO_HIDE_MS)
            _uiState.update { state ->
                if (!state.showQuickBar && state.numericBuffer.isEmpty() && !state.isTuning) {
                    state.copy(showOsd = false)
                } else {
                    state
                }
            }
        }
    }

    private fun persistLastChannel(channelNumber: Int) {
        _uiState.update { it.copy(settings = it.settings.copy(lastChannelNumber = channelNumber)) }
        viewModelScope.launch { settingsDataStore.setLastChannelNumber(channelNumber) }
    }

    private fun findInDial(dial: List<RetroChannel>, query: String): RetroChannel? {
        val q = query.trim().lowercase()
        val num = q.removePrefix("ch").removePrefix("channel").trim().toIntOrNull()
        if (num != null) {
            dial.firstOrNull { it.number == num }?.let { return it }
        }
        return dial.firstOrNull { ch ->
            ch.id.equals(q, ignoreCase = true) ||
                ch.callSign.equals(q, ignoreCase = true) ||
                ch.name.lowercase().contains(q) ||
                ch.category.lowercase().contains(q)
        }
    }

    // ---------------------------------------------------------------------
    // CH 45 | HINDSIGHT AFTER HOURS — Real Eclipse Music Session Control
    // ---------------------------------------------------------------------

    private fun startHindsightClubMonitor() {
        hindsightMonitorJob?.cancel()
        hindsightTelemetryJob?.cancel()

        // Observe live EclipseAudioPlayer telemetry + dual-deck DJ telemetry truthfully
        hindsightTelemetryJob = viewModelScope.launch {
            while (isActive) {
                val dj = eclipseAudioPlayer.djTelemetry.value
                val audio = eclipseAudioPlayer.telemetry.value
                val activeTrack = if (dj.isActive) {
                    if (dj.activeDeck == com.nuvio.tv.core.music.DjDeckId.A) dj.deckA.track else dj.deckB.track
                } else {
                    audio.currentTrack
                }
                val isPlayingNow = if (dj.isActive) (dj.deckA.isPlaying || dj.deckB.isPlaying) else audio.isPlaying
                val posMs = if (dj.isActive) {
                    if (dj.activeDeck == com.nuvio.tv.core.music.DjDeckId.A) dj.deckA.positionMs else dj.deckB.positionMs
                } else {
                    audio.positionMs
                }
                val durMs = if (dj.isActive) {
                    if (dj.activeDeck == com.nuvio.tv.core.music.DjDeckId.A) dj.deckA.durationMs else dj.deckB.durationMs
                } else {
                    audio.durationMs
                }
                val nextTitle = if (dj.isActive) {
                    dj.nextTrack?.let { "${it.title} — ${it.artist}" }
                } else {
                    audio.queue.getOrNull(audio.currentIndex + 1)?.let { "${it.title} — ${it.artist}" }
                }

                _uiState.update { state ->
                    val hs = state.hindsightState
                    val connState = when {
                        hindsightOwnsEclipsePlayback && isPlayingNow -> HindsightConnectionState.PLAYING_OWNED
                        !hindsightOwnsEclipsePlayback && isPlayingNow -> HindsightConnectionState.PLAYING_ELSEWHERE
                        else -> hs.connectionState
                    }
                    state.copy(
                        hindsightState = hs.copy(
                            connectionState = connState,
                            sessionOwned = hindsightOwnsEclipsePlayback,
                            nowPlayingTitle = if (hindsightOwnsEclipsePlayback || isPlayingNow) activeTrack?.title else hs.nowPlayingTitle,
                            nowPlayingArtist = if (hindsightOwnsEclipsePlayback || isPlayingNow) activeTrack?.artist else hs.nowPlayingArtist,
                            nowPlayingArtworkUrl = if (hindsightOwnsEclipsePlayback || isPlayingNow) activeTrack?.displayArtUrl()?.takeIf { it.isNotBlank() } else hs.nowPlayingArtworkUrl,
                            nextUpTitle = nextTitle ?: hs.nextUpTitle,
                            bpm = if (dj.isActive) dj.masterBpm else activeTrack?.resolvedBpm() ?: hs.bpm,
                            clubPulse = if (dj.isActive) dj.clubLightPulse else if (isPlayingNow) 0.62f else 0.15f,
                            positionMs = posMs,
                            durationMs = durMs,
                            isPlaying = isPlayingNow
                        )
                    )
                }
                delay(450L)
            }
        }

        // Read-only discovery of Mike's existing Eclipse playlists (never mutates/creates playlists!)
        hindsightMonitorJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    hindsightState = it.hindsightState.copy(
                        connectionState = HindsightConnectionState.CHECKING,
                        statusMessage = "Connecting to Mike's Eclipse Music..."
                    )
                )
            }
            val health = eclipseMusicClient.health().getOrNull()
            if (health == null || !health.eclipseAuthenticated) {
                _uiState.update {
                    it.copy(
                        hindsightState = it.hindsightState.copy(
                            connectionState = HindsightConnectionState.OFFLINE,
                            statusMessage = "Eclipse Music offline — visual nightclub stage active"
                        )
                    )
                }
                return@launch
            }

            val home = eclipseMusicClient.fetchHome().getOrNull()
            val rawPlaylists = home?.playlists.orEmpty().map { pl ->
                HindsightPlaylistCandidate(
                    id = pl.id,
                    name = pl.name,
                    description = pl.description,
                    trackCount = pl.trackCount.coerceAtLeast(pl.tracks.size),
                    creator = pl.creator
                )
            }
            val mikePlaylists = HindsightClubPolicy.filterMikePlaylists(rawPlaylists)
            val daypart = RetroScheduleEngine.resolveHindsightDaypart(System.currentTimeMillis())
            val best = HindsightClubPolicy.selectBestPlaylistForDaypart(
                playlists = mikePlaylists,
                preferredGenres = daypart.preferredGenres,
                daypartId = daypart.id
            )

            val externalPlaying = !hindsightOwnsEclipsePlayback &&
                (eclipseAudioPlayer.telemetry.value.isPlaying || eclipseAudioPlayer.djTelemetry.value.isActive)

            _uiState.update { state ->
                val conn = when {
                    hindsightOwnsEclipsePlayback -> HindsightConnectionState.PLAYING_OWNED
                    externalPlaying -> HindsightConnectionState.PLAYING_ELSEWHERE
                    best == null -> HindsightConnectionState.NO_PLAYLISTS
                    else -> HindsightConnectionState.READY_IDLE
                }
                val msg = when (conn) {
                    HindsightConnectionState.PLAYING_ELSEWHERE -> "Eclipse active elsewhere — press Enter Club to take over"
                    HindsightConnectionState.NO_PLAYLISTS -> "Eclipse connected — no saved sets found"
                    HindsightConnectionState.READY_IDLE -> "Ready: ${best?.name ?: daypart.title} — Press Enter Club"
                    else -> state.hindsightState.statusMessage
                }
                state.copy(
                    hindsightState = state.hindsightState.copy(
                        connectionState = conn,
                        statusMessage = msg,
                        availablePlaylists = mikePlaylists,
                        selectedPlaylistId = best?.id,
                        selectedPlaylistName = best?.name
                    )
                )
            }

            // Respect strict opt-in autoplay policy (never hijacks unrelated external playback)
            val autoplayOptIn = _uiState.value.settings.hindsightAutoplayOptIn
            if (best != null && HindsightClubPolicy.canStartPlayback(
                    isCurrentlyPlayingExternal = externalPlaying,
                    sessionOwned = hindsightOwnsEclipsePlayback,
                    explicitUserAction = false,
                    autoplayOptIn = autoplayOptIn
                )
            ) {
                startHindsightPlaylist(best.id, best.name)
            }
        }
    }

    fun toggleHindsightClubSession() {
        soundEngine?.playTunerClick()
        if (hindsightOwnsEclipsePlayback) {
            releaseHindsightSessionIfOwned()
            return
        }
        val hs = _uiState.value.hindsightState
        val targetId = hs.selectedPlaylistId ?: hs.availablePlaylists.firstOrNull()?.id
        val targetName = hs.selectedPlaylistName ?: hs.availablePlaylists.firstOrNull()?.name ?: "Hindsight Set"
        if (targetId == null) {
            startHindsightClubMonitor()
            return
        }
        viewModelScope.launch {
            startHindsightPlaylist(targetId, targetName)
        }
    }

    private suspend fun startHindsightPlaylist(playlistId: String, playlistName: String) {
        _uiState.update {
            it.copy(
                hindsightState = it.hindsightState.copy(
                    statusMessage = "Cueing $playlistName on Eclipse decks..."
                )
            )
        }
        val detail = eclipseMusicClient.fetchPlaylist(playlistId).getOrNull()
        val rawTracks = detail?.tracks.orEmpty()
        if (rawTracks.isEmpty()) {
            _uiState.update {
                it.copy(
                    hindsightState = it.hindsightState.copy(
                        connectionState = HindsightConnectionState.NO_PLAYLISTS,
                        statusMessage = "Playlist '$playlistName' returned no tracks"
                    )
                )
            }
            return
        }
        val playable = if (rawTracks.any { it.streamUrl.isNotBlank() }) {
            rawTracks.filter { it.streamUrl.isNotBlank() }
        } else {
            eclipseMusicClient.resolveQueue(rawTracks.take(25), includeLyrics = false)
                .getOrNull()
                .orEmpty()
                .filter { it.streamUrl.isNotBlank() }
        }
        if (playable.isEmpty()) {
            _uiState.update {
                it.copy(
                    hindsightState = it.hindsightState.copy(
                        connectionState = HindsightConnectionState.OFFLINE,
                        statusMessage = "Eclipse could not resolve playable tracks right now"
                    )
                )
            }
            return
        }

        hindsightOwnsEclipsePlayback = true
        val daypart = RetroScheduleEngine.resolveHindsightDaypart(System.currentTimeMillis())
        runCatching {
            eclipseAudioPlayer.startDjMixSet(
                tracks = playable,
                djSessionId = "hindsight_ch45_${daypart.id}",
                commentary = daypart.subtitle,
                mood = daypart.title
            )
        }.onFailure {
            eclipseAudioPlayer.playQueue(
                tracks = playable,
                startIndex = 0,
                autoplay = true,
                source = "hindsight_ch45"
            )
        }
        _uiState.update {
            it.copy(
                hindsightState = it.hindsightState.copy(
                    connectionState = HindsightConnectionState.PLAYING_OWNED,
                    sessionOwned = true,
                    selectedPlaylistId = playlistId,
                    selectedPlaylistName = playlistName,
                    statusMessage = "LIVE ON THE DECKS • $playlistName",
                    isPlaying = true
                )
            )
        }
    }

    fun hindsightTogglePlayPause() {
        if (!hindsightOwnsEclipsePlayback) return
        soundEngine?.playTunerClick()
        viewModelScope.launch {
            eclipseAudioPlayer.control("toggle_play_pause")
        }
    }

    fun hindsightNextTrack() {
        if (!hindsightOwnsEclipsePlayback) return
        soundEngine?.playTunerClick()
        viewModelScope.launch {
            eclipseAudioPlayer.control("next")
        }
    }

    fun hindsightCyclePlaylist() {
        val list = _uiState.value.hindsightState.availablePlaylists
        if (list.size <= 1) return
        soundEngine?.playTunerClick()
        val currentIdx = list.indexOfFirst { it.id == _uiState.value.hindsightState.selectedPlaylistId }.coerceAtLeast(0)
        val next = list[(currentIdx + 1) % list.size]
        _uiState.update {
            it.copy(
                hindsightState = it.hindsightState.copy(
                    selectedPlaylistId = next.id,
                    selectedPlaylistName = next.name,
                    statusMessage = "Selected set: ${next.name}"
                )
            )
        }
        if (hindsightOwnsEclipsePlayback) {
            viewModelScope.launch { startHindsightPlaylist(next.id, next.name) }
        }
    }

    fun toggleHindsightLoungeMode() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.hindsightState.isLoungeMode
        _uiState.update {
            it.copy(
                settings = it.settings.copy(hindsightLoungeMode = next),
                hindsightState = it.hindsightState.copy(isLoungeMode = next)
            )
        }
        viewModelScope.launch { settingsDataStore.setHindsightLoungeMode(next) }
    }

    fun toggleHindsightHaLighting() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.hindsightState.haLightsOptIn
        _uiState.update {
            it.copy(
                settings = it.settings.copy(hindsightHaLightingOptIn = next),
                hindsightState = it.hindsightState.copy(
                    haLightsOptIn = next,
                    statusMessage = if (next) "HA Club Lighting opt-in enabled (manual scene sync)" else "HA Club Lighting OFF"
                )
            )
        }
        viewModelScope.launch { settingsDataStore.setHindsightHaLightingOptIn(next) }
    }

    private fun releaseHindsightSessionIfOwned() {
        hindsightMonitorJob?.cancel()
        hindsightMonitorJob = null
        hindsightTelemetryJob?.cancel()
        hindsightTelemetryJob = null
        if (HindsightClubPolicy.shouldStopOnChannelLeave(hindsightOwnsEclipsePlayback)) {
            hindsightOwnsEclipsePlayback = false
            viewModelScope.launch {
                runCatching { eclipseAudioPlayer.control("stop") }
            }
            _uiState.update {
                it.copy(
                    hindsightState = it.hindsightState.copy(
                        sessionOwned = false,
                        isPlaying = false,
                        connectionState = HindsightConnectionState.READY_IDLE,
                        statusMessage = "Left club session — press Enter Club to resume"
                    )
                )
            }
        }
    }

    // ---------------------------------------------------------------------
    // 2027 Per-Station Quick Controls & Read-Only Watch Affinity
    // ---------------------------------------------------------------------

    private suspend fun computeReadOnlyWatchAffinityCue(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val recent = watchProgressRepository.allProgress.first().take(30)
            val favoredShows = listOf(
                "Friends", "Frasier", "Golden Girls", "Will & Grace",
                "The Nanny", "The Middle", "Sabrina", "Schitt's Creek", "Roseanne"
            )
            val matched = recent.firstNotNullOfOrNull { progress ->
                val name = progress.name
                favoredShows.firstOrNull { show -> name.contains(show, ignoreCase = true) }
            }
            matched?.let { "Curated for fans of $it" }
        }.getOrNull()
    }

    fun cycleTimewarpYear() {
        soundEngine?.playTunerClick()
        val current = _uiState.value.settings.timewarpYearOverride
        val next = when {
            current == null -> 1992
            current >= 2005 -> null
            else -> current + 1
        }
        _uiState.update { it.copy(settings = it.settings.copy(timewarpYearOverride = next)) }
        viewModelScope.launch { settingsDataStore.setTimewarpYearOverride(next) }
    }

    fun toggleSickDayFamilyMode() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.settings.sickDayFamilyMode
        _uiState.update { it.copy(settings = it.settings.copy(sickDayFamilyMode = next)) }
        viewModelScope.launch { settingsDataStore.setSickDayFamilyMode(next) }
    }

    fun cycleMallZone() {
        soundEngine?.playTunerClick()
        val cur = _uiState.value.mallZoneOverrideIndex
        val next = when {
            cur == null -> 0
            cur >= RetroScheduleEngine.MALL_ZONES.lastIndex -> null
            else -> cur + 1
        }
        _uiState.update { it.copy(mallZoneOverrideIndex = next) }
    }

    fun cycleSitcomverseTheme() {
        soundEngine?.playTunerClick()
        _uiState.update { it.copy(sitcomThemeOffset = (it.sitcomThemeOffset + 1) % RetroScheduleEngine.SITCOMVERSE_THEMES.size) }
    }

    fun toggleSitcomverseDiscoveryMode() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.settings.sitcomverseDiscoveryMode
        _uiState.update { it.copy(settings = it.settings.copy(sitcomverseDiscoveryMode = next)) }
        viewModelScope.launch { settingsDataStore.setSitcomverseDiscoveryMode(next) }
    }

    fun cycleChannelZeroIdentity() {
        soundEngine?.playTunerClick()
        val ids = RetroScheduleEngine.CHANNEL_ZERO_IDENTITIES.map { it.id }
        val cur = _uiState.value.settings.channelZeroIdentityOverride
        val next = when {
            cur == null -> ids.first()
            else -> {
                val idx = ids.indexOf(cur)
                if (idx < 0 || idx >= ids.lastIndex) null else ids[idx + 1]
            }
        }
        _uiState.update { it.copy(settings = it.settings.copy(channelZeroIdentityOverride = next)) }
        viewModelScope.launch { settingsDataStore.setChannelZeroIdentityOverride(next) }
    }

    fun toggleReducedMotion() {
        soundEngine?.playTunerClick()
        val next = !_uiState.value.settings.reducedMotion
        _uiState.update { it.copy(settings = it.settings.copy(reducedMotion = next)) }
        viewModelScope.launch { settingsDataStore.setReducedMotion(next) }
    }

    private fun cancelAllJobs() {
        initJob?.cancel()
        hindsightMonitorJob?.cancel()
        hindsightTelemetryJob?.cancel()
        knnMetadataJob?.cancel()
        tuneJob?.cancel()
        osdHideJob?.cancel()
        numericCommitJob?.cancel()
        standbyPrewarmJob?.cancel()
        neighborPrefetchJob?.cancel()
        remoteRequestJob?.cancel()
        weatherLiveJob?.cancel()
        unavailableRetryJob?.cancel()
        globalAlertJob?.cancel()
        stopPlutoCommercialInterceptor()
    }
}
