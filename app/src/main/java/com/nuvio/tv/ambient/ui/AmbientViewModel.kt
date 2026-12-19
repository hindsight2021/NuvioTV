package com.nuvio.tv.ambient.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.ambient.AmbientCandidate
import com.nuvio.tv.ambient.AmbientChannel
import com.nuvio.tv.ambient.AmbientScreensaverMode
import com.nuvio.tv.ambient.AmbientTimeBucket
import com.nuvio.tv.ambient.AmbientUiState
import com.nuvio.tv.ambient.ArtArtwork
import com.nuvio.tv.ambient.ArtFrameBezelStyle
import com.nuvio.tv.ambient.ArtFrameCategory
import com.nuvio.tv.ambient.ArtFrameMatStyle
import com.nuvio.tv.ambient.art.ArtFrameRepository
import com.nuvio.tv.ambient.context.AmbientTimeContext
import com.nuvio.tv.ambient.coordinator.AmbientCoordinator
import com.nuvio.tv.ambient.nb.NbScenePromptBuilder
import com.nuvio.tv.ambient.nb.NbSceneRepository
import com.nuvio.tv.ambient.nb.NbSceneResult
import com.nuvio.tv.ambient.settings.AmbientSettings
import com.nuvio.tv.ambient.settings.AmbientSettingsDataStore
import com.nuvio.tv.core.ha.HomeAssistantWeather
import com.nuvio.tv.core.ha.HomeAssistantWeatherService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ViewModel backing the Nuvio TV Ambient Screensaver UI across all 3 modes:
 *  - 4K Video Ambient
 *  - Art Frame (4K HDR museum art in realistic gallery frame)
 *  - Animated NB Scene (AI-generated New Brunswick landscape + live HA weather overlays)
 */
@HiltViewModel
class AmbientViewModel @Inject constructor(
    val coordinator: AmbientCoordinator,
    val settingsDataStore: AmbientSettingsDataStore,
    private val artFrameRepository: ArtFrameRepository,
    private val nbSceneRepository: NbSceneRepository,
    private val timeContext: AmbientTimeContext
) : ViewModel() {

    val uiState: StateFlow<AmbientUiState> = coordinator.uiState

    val settings: StateFlow<AmbientSettings> = settingsDataStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AmbientSettings()
        )

    val weatherState: StateFlow<HomeAssistantWeather> = HomeAssistantWeatherService.weatherState

    private val _burnInOffsetDpX = MutableStateFlow(0f)
    val burnInOffsetDpX: StateFlow<Float> = _burnInOffsetDpX.asStateFlow()

    private val _burnInOffsetDpY = MutableStateFlow(0f)
    val burnInOffsetDpY: StateFlow<Float> = _burnInOffsetDpY.asStateFlow()

    // --- Art Frame state ---
    private val _currentArtwork = MutableStateFlow<ArtArtwork?>(null)
    val currentArtwork: StateFlow<ArtArtwork?> = _currentArtwork.asStateFlow()

    private val _nextArtwork = MutableStateFlow<ArtArtwork?>(null)
    val nextArtwork: StateFlow<ArtArtwork?> = _nextArtwork.asStateFlow()

    private var artQueue: List<ArtArtwork> = emptyList()
    private var artIndex: Int = 0
    private var artRotationJob: Job? = null

    // --- Animated NB Scene state ---
    private val _nbScene = MutableStateFlow<NbSceneResult?>(null)
    val nbScene: StateFlow<NbSceneResult?> = _nbScene.asStateFlow()

    private val _isGeneratingNbScene = MutableStateFlow(false)
    val isGeneratingNbScene: StateFlow<Boolean> = _isGeneratingNbScene.asStateFlow()

    private val _currentTimeBucket = MutableStateFlow(timeContext.getCurrentTimeBucket())
    val currentTimeBucket: StateFlow<AmbientTimeBucket> = _currentTimeBucket.asStateFlow()

    private var nbLocationIndex: Int = 0
    private var nbSceneJob: Job? = null

    private var burnInJob: Job? = null
    private var dimmingJob: Job? = null
    private var overlayTemporaryHideJob: Job? = null
    private var lastCandidate: AmbientCandidate? = null

    init {
        observeAmbientActive()
        observeCandidateChanges()
        observeArtCategoryChanges()
    }

    private fun observeAmbientActive() {
        viewModelScope.launch {
            uiState
                .map { it.isAmbientActive to it.screensaverMode }
                .distinctUntilChanged()
                .collect { (active, mode) ->
                    if (active) {
                        startBurnInLoop()
                        startDimmingLoop()
                        when (mode) {
                            AmbientScreensaverMode.ART_FRAME -> {
                                stopNbSceneLoop()
                                startArtFrameLoop(settings.value.artFrameCategory)
                            }
                            AmbientScreensaverMode.ANIMATED_NB_SCENE -> {
                                stopArtFrameLoop()
                                startNbSceneLoop()
                            }
                            AmbientScreensaverMode.VIDEO_AMBIENT -> {
                                stopArtFrameLoop()
                                stopNbSceneLoop()
                            }
                        }
                    } else {
                        stopBurnInLoop()
                        stopDimmingLoop()
                        stopArtFrameLoop()
                        stopNbSceneLoop()
                        _burnInOffsetDpX.value = 0f
                        _burnInOffsetDpY.value = 0f
                        coordinator.updateDimPercent(0)
                    }
                }
        }
    }

    private fun observeArtCategoryChanges() {
        viewModelScope.launch {
            settings
                .map { it.artFrameCategory to it.artFrameRotationMinutes }
                .distinctUntilChanged()
                .collect { (category, _) ->
                    val state = uiState.value
                    if (state.isAmbientActive && state.screensaverMode == AmbientScreensaverMode.ART_FRAME) {
                        startArtFrameLoop(category)
                    }
                }
        }
    }

    private fun observeCandidateChanges() {
        viewModelScope.launch {
            uiState.collect { state ->
                val candidate = state.currentCandidate
                if (candidate != lastCandidate) {
                    lastCandidate = candidate
                    if (candidate != null && state.isAmbientActive) {
                        if (!state.isChannelPickerOpen && !state.isQuickActionsOpen) {
                            showOverlayTemporarily()
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Art Frame Rotation Loop
    // ---------------------------------------------------------------------

    private fun startArtFrameLoop(category: ArtFrameCategory) {
        stopArtFrameLoop()
        artRotationJob = viewModelScope.launch {
            val loaded = artFrameRepository.getArtworksForCategory(category)
            if (loaded.isEmpty()) return@launch
            artQueue = loaded
            artIndex = 0
            publishCurrentArtwork()
            showOverlayTemporarily(10_000L)

            while (isActive) {
                val intervalMinutes = settings.value.artFrameRotationMinutes.coerceAtLeast(1)
                delay(intervalMinutes * MILLIS_PER_MINUTE)
                advanceArt(1)
            }
        }
    }

    private fun stopArtFrameLoop() {
        artRotationJob?.cancel()
        artRotationJob = null
    }

    private fun advanceArt(delta: Int) {
        if (artQueue.isEmpty()) return
        artIndex = ((artIndex + delta) % artQueue.size + artQueue.size) % artQueue.size
        publishCurrentArtwork()
        showOverlayTemporarily(9_000L)
    }

    private fun publishCurrentArtwork() {
        if (artQueue.isEmpty()) return
        _currentArtwork.value = artQueue[artIndex]
        _nextArtwork.value = artQueue[(artIndex + 1) % artQueue.size]
    }

    // ---------------------------------------------------------------------
    // Animated NB Scene Generation Loop
    // ---------------------------------------------------------------------

    private fun startNbSceneLoop() {
        stopNbSceneLoop()
        nbSceneJob = viewModelScope.launch {
            while (isActive) {
                _currentTimeBucket.value = timeContext.getCurrentTimeBucket()
                HomeAssistantWeatherService.refresh()
                generateNbSceneInternal(forceRegenerate = false)

                val refreshMinutes = settings.value.nbSceneRefreshMinutes.coerceAtLeast(5)
                val weatherRefreshTicks = (refreshMinutes / 10).coerceAtLeast(1)
                val stepMs = (refreshMinutes * MILLIS_PER_MINUTE) / weatherRefreshTicks

                repeat(weatherRefreshTicks) { tick ->
                    delay(stepMs)
                    _currentTimeBucket.value = timeContext.getCurrentTimeBucket()
                    HomeAssistantWeatherService.refresh()
                    if (tick == weatherRefreshTicks - 1) {
                        nbLocationIndex = (nbLocationIndex + 1) % NbScenePromptBuilder.locations.size
                    }
                }
            }
        }
    }

    private fun stopNbSceneLoop() {
        nbSceneJob?.cancel()
        nbSceneJob = null
        _isGeneratingNbScene.value = false
    }

    private suspend fun generateNbSceneInternal(forceRegenerate: Boolean) {
        _isGeneratingNbScene.value = true
        try {
            val result = nbSceneRepository.getOrGenerateScene(
                weather = HomeAssistantWeatherService.weatherState.value,
                locationIndex = nbLocationIndex,
                forceRegenerate = forceRegenerate
            )
            _nbScene.value = result
        } finally {
            _isGeneratingNbScene.value = false
        }
    }

    fun selectNbLocation(index: Int, forceRegenerate: Boolean = false) {
        val count = NbScenePromptBuilder.locations.size
        nbLocationIndex = ((index % count) + count) % count
        viewModelScope.launch {
            _currentTimeBucket.value = timeContext.getCurrentTimeBucket()
            HomeAssistantWeatherService.refresh()
            generateNbSceneInternal(forceRegenerate = forceRegenerate)
        }
    }

    // ---------------------------------------------------------------------
    // Burn-in & Dimming
    // ---------------------------------------------------------------------

    private fun startBurnInLoop() {
        if (burnInJob?.isActive == true) return
        burnInJob = viewModelScope.launch {
            while (isActive) {
                delay(BURN_IN_INTERVAL_MS)
                _burnInOffsetDpX.value = randomOffset()
                _burnInOffsetDpY.value = randomOffset()
                val nextPos = ((uiState.value.overlayPositionIndex + 1) % 4)
                coordinator.updateOverlayPosition(nextPos)
            }
        }
    }

    private fun stopBurnInLoop() {
        burnInJob?.cancel()
        burnInJob = null
    }

    private fun startDimmingLoop() {
        if (dimmingJob?.isActive == true) return
        dimmingJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            while (isActive) {
                val elapsedMinutes = (System.currentTimeMillis() - startTime) / MILLIS_PER_MINUTE
                val dimPercent = if (settings.value.dimAfterExtendedIdle) {
                    when {
                        elapsedMinutes >= 120 -> 30
                        elapsedMinutes >= 60 -> 15
                        else -> 0
                    }
                } else {
                    0
                }
                coordinator.updateDimPercent(dimPercent)
                delay(DIM_TICK_INTERVAL_MS)
            }
        }
    }

    private fun stopDimmingLoop() {
        dimmingJob?.cancel()
        dimmingJob = null
    }

    private fun randomOffset(): Float = (Math.random() * 16.0 - 8.0).toFloat()

    // ---------------------------------------------------------------------
    // Delegated & Mode-Aware Actions
    // ---------------------------------------------------------------------

    fun startAmbient(channel: AmbientChannel? = null) = coordinator.startAmbient(channel)

    fun stopAmbient() = coordinator.stopAmbient()

    fun skipNext() {
        when (uiState.value.screensaverMode) {
            AmbientScreensaverMode.VIDEO_AMBIENT -> coordinator.skipNext()
            AmbientScreensaverMode.ART_FRAME -> advanceArt(1)
            AmbientScreensaverMode.ANIMATED_NB_SCENE -> selectNbLocation(nbLocationIndex + 1)
        }
    }

    fun previous() {
        when (uiState.value.screensaverMode) {
            AmbientScreensaverMode.VIDEO_AMBIENT -> coordinator.previous()
            AmbientScreensaverMode.ART_FRAME -> advanceArt(-1)
            AmbientScreensaverMode.ANIMATED_NB_SCENE -> selectNbLocation(nbLocationIndex - 1)
        }
    }

    fun likeCurrent() = coordinator.likeCurrent()

    fun dislikeCurrent() = coordinator.dislikeCurrent()

    fun selectChannel(channel: AmbientChannel) = coordinator.setChannel(channel)

    fun selectScreensaverMode(mode: AmbientScreensaverMode) = coordinator.setScreensaverMode(mode)

    fun selectArtCategory(category: ArtFrameCategory) {
        viewModelScope.launch { settingsDataStore.setArtFrameCategory(category) }
    }

    fun selectArtBezel(style: ArtFrameBezelStyle) {
        viewModelScope.launch { settingsDataStore.setArtFrameBezelStyle(style) }
    }

    fun selectArtMat(style: ArtFrameMatStyle) {
        viewModelScope.launch { settingsDataStore.setArtFrameMatStyle(style) }
    }

    fun toggleChannelPicker() = coordinator.toggleChannelPicker()

    fun closeChannelPicker() = coordinator.closeChannelPicker()

    fun toggleQuickActions() = coordinator.toggleQuickActions()

    fun closeQuickActions() = coordinator.closeQuickActions()

    fun showOverlayTemporarily(durationMs: Long = DEFAULT_OVERLAY_DURATION_MS) {
        coordinator.setOverlayVisible(true)
        overlayTemporaryHideJob?.cancel()
        overlayTemporaryHideJob = viewModelScope.launch {
            delay(durationMs)
            val state = uiState.value
            if (!state.isChannelPickerOpen && !state.isQuickActionsOpen) {
                coordinator.setOverlayVisible(false)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        burnInJob?.cancel()
        dimmingJob?.cancel()
        overlayTemporaryHideJob?.cancel()
        artRotationJob?.cancel()
        nbSceneJob?.cancel()
    }

    private companion object {
        const val BURN_IN_INTERVAL_MS = 180_000L
        const val DIM_TICK_INTERVAL_MS = 30_000L
        const val MILLIS_PER_MINUTE = 60_000L
        const val DEFAULT_OVERLAY_DURATION_MS = 8_000L
    }
}
