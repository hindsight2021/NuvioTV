package com.nuvio.tv.retrotv.ui

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nuvio.tv.R
import com.nuvio.tv.retrotv.model.RetroAspectMode
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroPlayerSlot
import com.nuvio.tv.retrotv.model.RetroStationOverlayMode
import com.nuvio.tv.retrotv.ui.crt.CrtStaticSnowOverlay
import com.nuvio.tv.retrotv.ui.crt.CrtTvFrame
import com.nuvio.tv.retrotv.ui.crt.PartialDescramblerOverlay
import com.nuvio.tv.retrotv.ui.fake.FakeChannelView
import com.nuvio.tv.retrotv.ui.overlay.RetroFakePpvGateOverlay
import com.nuvio.tv.retrotv.ui.overlay.RetroGuideSlideOverlay
import com.nuvio.tv.retrotv.ui.overlay.RetroPhosphorOsd
import com.nuvio.tv.retrotv.ui.overlay.RetroQuickBarOverlay
import com.nuvio.tv.retrotv.ui.stations.RetroStationOverlayHost
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen 1990s Retro CRT Television experience.
 *
 * Completely isolated from Nuvio's main PlayerScreen, Continue Watching, Trakt, and Simkl.
 * Releases 100% of decoders, AudioTracks, and coroutines on exit.
 */
@OptIn(UnstableApi::class)
@Composable
fun RetroTvScreen(
    initialChannelQuery: String? = null,
    onNavigateBack: () -> Unit,
    viewModel: RetroTvViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val rootFocusRequester = remember { FocusRequester() }
    val guideButtonFocusRequester = remember { FocusRequester() }
    val powerAnim = remember { Animatable(0f) }
    var isPoweringOff by remember { mutableStateOf(false) }
    var tvPanelFocused by remember { mutableStateOf(false) }

    // Internal Retro TV speaker volume ONLY (never modifies real TV, Shield TV, or Nuvio system volume!)
    var showVolumeBar by remember { mutableStateOf(false) }
    var volumeBarHideJob by remember { mutableStateOf<Job?>(null) }

    fun adjustRetroVol(delta: Float) {
        viewModel.adjustRetroVolume(delta)
        showVolumeBar = true
        volumeBarHideJob?.cancel()
        volumeBarHideJob = scope.launch {
            delay(2_400L)
            showVolumeBar = false
        }
    }

    fun toggleRetroMute() {
        viewModel.toggleRetroMute()
        showVolumeBar = true
        volumeBarHideJob?.cancel()
        volumeBarHideJob = scope.launch {
            delay(2_400L)
            showVolumeBar = false
        }
    }

    fun isSelfFocusedInteractiveChannel(kind: RetroChannelKind): Boolean =
        kind == RetroChannelKind.PREVUE_GUIDE ||
            kind == RetroChannelKind.ADSB_RADAR ||
            kind == RetroChannelKind.PEGGY_AI

    fun focusScreenRoot() {
        tvPanelFocused = false
        if (!isSelfFocusedInteractiveChannel(viewModel.uiState.value.activeChannel.kind)) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    var hasLaunchedOnce by remember { mutableStateOf(false) }
    // Start Retro TV session + CRT tube power-on bloom
    LaunchedEffect(Unit) {
        hasLaunchedOnce = true
        viewModel.onSessionStart(initialChannelQuery)
        powerAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
        if (viewModel.uiState.value.activeChannel.kind != RetroChannelKind.PREVUE_GUIDE) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Screen lifecycle: stop on ON_STOP, restart on ON_START preserving the selected channel.
    // initialChannelQuery is only honored on the very first launch; restarts resume the active channel.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.onSessionStop()
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    if (!viewModel.uiState.value.playersReady) {
                        val query = if (hasLaunchedOnce) viewModel.uiState.value.activeChannel.number.toString() else initialChannelQuery
                        hasLaunchedOnce = true
                        viewModel.onSessionStart(query)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Reclaim focus whenever overlays close
    LaunchedEffect(uiState.showQuickBar, uiState.showGuideOverlay, uiState.activeChannel.kind, uiState.isActiveChannelPpvLocked) {
        if (!uiState.showQuickBar &&
            !uiState.showGuideOverlay &&
            !tvPanelFocused &&
            !uiState.isActiveChannelPpvLocked &&
            !isSelfFocusedInteractiveChannel(uiState.activeChannel.kind)
        ) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Guaranteed full cleanup on exit (zero lingering decoders/RAM/audio)
    DisposableEffect(Unit) {
        onDispose {
            volumeBarHideJob?.cancel()
            viewModel.onSessionStop()
        }
    }

    fun triggerPowerOffAndExit() {
        if (isPoweringOff) return
        isPoweringOff = true
        viewModel.playPowerOffSound()
        scope.launch {
            powerAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
            viewModel.onSessionStop()
            onNavigateBack()
        }
    }

    BackHandler(enabled = true) {
        when {
            uiState.showGuideOverlay || uiState.showQuickBar -> {
                viewModel.dismissOverlays()
                focusScreenRoot()
            }
            tvPanelFocused -> focusScreenRoot()
            uiState.activeChannel.kind == RetroChannelKind.ADSB_RADAR ||
                uiState.activeChannel.kind == RetroChannelKind.PEGGY_AI -> {
                viewModel.toggleGuideOverlay()
            }
            else -> triggerPowerOffAndExit()
        }
    }

    val overlayOwnsDpad = uiState.showGuideOverlay || uiState.showQuickBar || tvPanelFocused
    val isPpvGateActive = uiState.isActiveChannelPpvLocked && !overlayOwnsDpad
    val isInteractivePrevueChannel =
        uiState.activeChannel.kind == RetroChannelKind.PREVUE_GUIDE && !overlayOwnsDpad
    val isInteractiveRobotChannel =
        (uiState.activeChannel.kind == RetroChannelKind.ROBOT_VACUUM ||
            uiState.activeChannel.kind == RetroChannelKind.HINDSIGHT_CLUB ||
            uiState.activeChannel.kind == RetroChannelKind.HIDDEN_100 ||
            uiState.activeChannel.kind == RetroChannelKind.ADSB_RADAR ||
            uiState.activeChannel.kind == RetroChannelKind.PEGGY_AI) && !overlayOwnsDpad

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown || isPoweringOff) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                // Hardware Channel +/- and Volume +/- buttons ALWAYS update the TV set & rotary dials!
                when (code) {
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                        viewModel.flipChannel(+1)
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                        viewModel.flipChannel(-1)
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        adjustRetroVol(+0.08f)
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        adjustRetroVol(-0.08f)
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE -> {
                        toggleRetroMute()
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                        tvPanelFocused = false
                        viewModel.toggleQuickBar()
                        return@onPreviewKeyEvent true
                    }
                }

                // Direct 0–9 numeric channel entry
                val digit = keyCodeToDigit(code)
                if (digit != null) {
                    viewModel.onDigitPressed(digit)
                    return@onPreviewKeyEvent true
                }

                // Commit a pending numeric buffer on center/enter before overlay/home actions
                if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
                    if (viewModel.uiState.value.numericBuffer.isNotEmpty()) {
                        viewModel.commitNumericBuffer()
                        return@onPreviewKeyEvent true
                    }
                }

                // When an overlay, the physical TV control panel, PPV gate, or an interactive channel is active
                if (overlayOwnsDpad || isPpvGateActive || isInteractivePrevueChannel || isInteractiveRobotChannel) {
                    if (uiState.showGuideOverlay && code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        viewModel.dismissOverlays()
                        focusScreenRoot()
                        return@onPreviewKeyEvent true
                    }
                    if (isPpvGateActive) {
                        if (code == KeyEvent.KEYCODE_DPAD_UP) {
                            viewModel.flipChannel(+1)
                            return@onPreviewKeyEvent true
                        }
                        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                            viewModel.flipChannel(-1)
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }
                    if (isInteractivePrevueChannel) {
                        if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                            viewModel.toggleGuideOverlay()
                            return@onPreviewKeyEvent true
                        }
                        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                            tvPanelFocused = true
                            runCatching { guideButtonFocusRequester.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                    }
                    // ADSB_RADAR and PEGGY_AI own all 4 D-pad arrows + OK; use CH+/- or BACK/MENU for guide.
                    val ownsFullDpad = uiState.activeChannel.kind == RetroChannelKind.ADSB_RADAR ||
                        uiState.activeChannel.kind == RetroChannelKind.PEGGY_AI
                    if (isInteractiveRobotChannel && !ownsFullDpad) {
                        if (code == KeyEvent.KEYCODE_DPAD_UP) {
                            viewModel.flipChannel(+1)
                            return@onPreviewKeyEvent true
                        }
                        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                            viewModel.flipChannel(-1)
                            return@onPreviewKeyEvent true
                        }
                    }
                    return@onPreviewKeyEvent false
                }

                // Primary 90s TV remote controls
                when (code) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        viewModel.flipChannel(+1)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        viewModel.flipChannel(-1)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        viewModel.toggleGuideOverlay()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        // Move focus naturally right onto the top-right Back to Guide button & TV rotary dials!
                        tvPanelFocused = true
                        runCatching { guideButtonFocusRequester.requestFocus() }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        viewModel.toggleQuickBar()
                        true
                    }
                    else -> false
                }
            }
    ) {
        CrtTvFrame(
            preset = uiState.settings.crtPreset,
            aspectMode = uiState.settings.aspectMode,
            powerProgress = powerAnim.value,
            isHoliday = uiState.isHolidayActive,
            channelFormatted = uiState.activeChannel.formattedNumber,
            channelNumber = uiState.activeChannel.number,
            volumeFraction = uiState.retroVolume,
            isMuted = uiState.isRetroMuted,
            guideFocusRequester = guideButtonFocusRequester,
            onOpenGuide = {
                tvPanelFocused = false
                viewModel.toggleGuideOverlay()
            },
            onChannelUp = { viewModel.flipChannel(+1) },
            onChannelDown = { viewModel.flipChannel(-1) },
            onVolumeUp = { adjustRetroVol(+0.08f) },
            onVolumeDown = { adjustRetroVol(-0.08f) },
            onExitPanelLeft = { focusScreenRoot() },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Dual-slot TextureView ExoPlayers stay mounted for zero-delay swaps even off fake channels
                if (uiState.playersReady) {
                    val visibleVideoSlot = if (uiState.isShowingPlutoCommercialBreak) {
                        uiState.activeSlot.other()
                    } else {
                        uiState.activeSlot
                    }
                    RetroSlotPlayerView(
                        player = viewModel.playerPool.peekPlayer(RetroPlayerSlot.SLOT_A),
                        visible = !uiState.activeChannel.isFakeChannel && visibleVideoSlot == RetroPlayerSlot.SLOT_A,
                        aspectMode = uiState.settings.aspectMode
                    )
                    RetroSlotPlayerView(
                        player = viewModel.playerPool.peekPlayer(RetroPlayerSlot.SLOT_B),
                        visible = !uiState.activeChannel.isFakeChannel && visibleVideoSlot == RetroPlayerSlot.SLOT_B,
                        aspectMode = uiState.settings.aspectMode
                    )
                }

                // Pluto TV 90s Commercial Break Interceptor status badge
                if (uiState.isShowingPlutoCommercialBreak && !uiState.activeChannel.isFakeChannel) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 18.dp, end = 22.dp)
                            .background(Color(0xD608121E), RoundedCornerShape(4.dp))
                            .border(1.5.dp, Color(0xFF39FF14), RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        androidx.compose.material3.Text(
                            text = "90s AD BREAK • PLUTO LIVE STANDING BY",
                            color = Color(0xFF39FF14),
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                            fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)
                        )
                    }
                }

                // Mostly-decoded 90s cable-box descrambler overlay for Skinemax or locked Fake PPV channels
                if (!uiState.activeChannel.isFakeChannel &&
                    (uiState.activeChannel.hasScrambledOverlay || uiState.isActiveChannelPpvLocked)
                ) {
                    PartialDescramblerOverlay(modifier = Modifier.fillMaxSize())
                }

                // 1995 Fundy Cable Fake PPV Order & 18+ Adult Content Disclaimer Gate (CH 95–97)
                val activePpv = uiState.activeChannel.ppvConfig
                if (!uiState.activeChannel.isFakeChannel && activePpv != null && uiState.isActiveChannelPpvLocked) {
                    RetroFakePpvGateOverlay(
                        channel = uiState.activeChannel,
                        ppv = activePpv,
                        onOrderAndDescramble = { viewModel.unlockActivePpvChannel() },
                        onCancelNextChannel = { viewModel.flipChannel(+1) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 2027 Station-Specific Original Broadcast Identity Overlays (TIMEWARP, AS97, BACKLOT,
                // MIDNIGHT SOCIETY, THE MALL, SICK DAY, SITCOMVERSE, VRENT, BLOOP, NFB, ZERO, OTHER)
                if (!uiState.activeChannel.isFakeChannel &&
                    uiState.activeChannel.overlayMode != RetroStationOverlayMode.NONE
                ) {
                    RetroStationOverlayHost(
                        channel = uiState.activeChannel,
                        slot = uiState.broadcastSlot,
                        settings = uiState.settings,
                        watchAffinityCue = uiState.watchAffinityCue,
                        mallZoneOverrideIndex = uiState.mallZoneOverrideIndex,
                        sitcomThemeOffset = uiState.sitcomThemeOffset,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Procedural fake & utility channels (SMPTE, Live Weather Network 94, Prevue, Hindsight Club, Snow, VCR)
                if (uiState.activeChannel.isFakeChannel) {
                    FakeChannelView(
                        channel = uiState.activeChannel,
                        allChannels = uiState.channels,
                        isHoliday = uiState.isHolidayActive,
                        deadYoutubeIds = uiState.deadYoutubeIds,
                        liveWeather = uiState.liveWeather,
                        isWeatherHostSpeaking = uiState.isWeatherHostSpeaking,
                        weeklyEvents = uiState.weeklyEvents,
                        financeSnapshot = uiState.financeSnapshot,
                        knnNews = uiState.knnNews,
                        marqueeShow = uiState.marqueeShow,
                        eclipseTop10Show = uiState.eclipseTop10Show,
                        departureLoungeShow = uiState.departureLoungeShow,
                        reelzFeed = uiState.reelzFeed,
                        retroVolume = if (uiState.isRetroMuted) 0f else uiState.retroVolume,
                        getNarrationPositionMs = viewModel::narrationPositionMs,
                        vacuumStatus = uiState.vacuumStatus,
                        vacuumCommandMessage = uiState.vacuumCommandMessage,
                        onDispatchVacuumCommand = viewModel::dispatchVacuumCommand,
                        warRoomTelemetry = uiState.warRoomTelemetry,
                        warRoomActionMessage = uiState.warRoomActionMessage,
                        onExecuteWarRoomAction = viewModel::executeWarRoomAction,
                        hindsightState = uiState.hindsightState,
                        reducedMotion = uiState.settings.reducedMotion,
                        onHindsightEnterOrLeave = viewModel::toggleHindsightClubSession,
                        onHindsightTogglePlayPause = viewModel::hindsightTogglePlayPause,
                        onHindsightNextTrack = viewModel::hindsightNextTrack,
                        onHindsightCyclePlaylist = viewModel::hindsightCyclePlaylist,
                        onHindsightToggleLounge = viewModel::toggleHindsightLoungeMode,
                        onHindsightToggleHaLights = viewModel::toggleHindsightHaLighting,
                        shouldGuideHoldFocus = !overlayOwnsDpad,
                        onSelectChannel = { ch ->
                            tvPanelFocused = false
                            viewModel.tuneToChannel(ch)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Global 1990s Environment Canada Alert Crawl:
                // RED WARNING = red banner + siren + persistent; YELLOW WARNING = yellow banner every 5m, no siren, then vanishes
                val alertBanner = uiState.globalWeatherAlertText
                if (!alertBanner.isNullOrBlank()) {
                    val severity = uiState.globalWeatherAlertSeverity
                    val isRedWarn = severity == com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WARNING || uiState.globalWeatherAlertIsWarning
                    val isYellowWarn = severity == com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.YELLOW_WARNING
                    val isWatch = severity == com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WATCH
                    val bgColor = when {
                        isRedWarn -> Color(0xFFB71C1C)
                        isYellowWarn -> Color(0xFFFACC15)
                        isWatch -> Color(0xFFE65100)
                        else -> Color(0xFF334155)
                    }
                    val fgColor = if (isYellowWarn) Color(0xFF111827) else Color.White
                    val borderColor = when {
                        isRedWarn -> Color(0xFFFFD54F)
                        isYellowWarn -> Color(0xFF854D0E)
                        isWatch -> Color(0xFFFFE082)
                        else -> Color(0xFF94A3B8)
                    }
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                    ) {
                        androidx.compose.material3.Text(
                            text = " ⚠ $alertBanner   ★   $alertBanner ",
                            color = fgColor,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                            fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp),
                            maxLines = 1,
                            modifier = Modifier
                                .background(bgColor)
                                .border(2.dp, borderColor)
                                .basicMarquee(iterations = Int.MAX_VALUE)
                        )
                    }
                }

                // Instant analog static snow & v-sync roll burst during channel switches
                CrtStaticSnowOverlay(
                    intensity = uiState.staticIntensity,
                    showVSyncRoll = uiState.showVSyncRoll,
                    modifier = Modifier.fillMaxSize()
                )

                // Authentic 1990s phosphor-green OSD + RETRO VOLUME bar
                RetroPhosphorOsd(
                    channel = uiState.activeChannel,
                    slot = uiState.broadcastSlot,
                    numericBuffer = uiState.numericBuffer,
                    visible = uiState.showOsd && !uiState.showGuideOverlay,
                    isTuning = uiState.isTuning,
                    isHoliday = uiState.isHolidayActive,
                    volumeFraction = uiState.retroVolume,
                    isMuted = uiState.isRetroMuted,
                    showVolumeBar = showVolumeBar,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Slide-out 90s Prevue TV Guide Overlay (DPAD_LEFT or Back to Guide button)
        RetroGuideSlideOverlay(
            visible = uiState.showGuideOverlay,
            channels = uiState.channels,
            currentChannelNumber = uiState.activeChannel.number,
            isHolidayActive = uiState.isHolidayActive,
            deadYoutubeIds = uiState.deadYoutubeIds,
            onSelectChannel = { ch ->
                tvPanelFocused = false
                viewModel.tuneToChannel(ch)
            },
            modifier = Modifier.align(Alignment.CenterStart)
        )

        // Bottom Retro Quick Control Bar (DPAD_CENTER / OK)
        RetroQuickBarOverlay(
            visible = uiState.showQuickBar,
            channel = uiState.activeChannel,
            settings = uiState.settings,
            isHolidayActive = uiState.isHolidayActive,
            mallZoneOverrideIndex = uiState.mallZoneOverrideIndex,
            isActiveChannelPluto = uiState.isActiveChannelPluto,
            isShowingPlutoCommercialBreak = uiState.isShowingPlutoCommercialBreak,
            onTogglePluto90sCommercials = { viewModel.togglePluto90sCommercials() },
            onExitPlutoCommercialBreak = { viewModel.exitPlutoCommercialBreakNow() },
            onOpenGuide = { viewModel.toggleGuideOverlay() },
            onSkipClip = { viewModel.skipCurrentClip() },
            onCycleCrtPreset = { viewModel.cycleCrtPreset() },
            onToggleAspect = { viewModel.toggleAspectMode() },
            onCycleSeasonMode = { viewModel.cycleSeasonMode() },
            onToggleSfx = { viewModel.toggleSoundEffects() },
            onToggleHum = { viewModel.toggleCrtHum() },
            onRecallLastChannel = { viewModel.recallLastChannel() },
            onCycleTimewarpYear = { viewModel.cycleTimewarpYear() },
            onToggleSickDayFamilyMode = { viewModel.toggleSickDayFamilyMode() },
            onCycleMallZone = { viewModel.cycleMallZone() },
            onCycleSitcomverseTheme = { viewModel.cycleSitcomverseTheme() },
            onToggleSitcomverseDiscovery = { viewModel.toggleSitcomverseDiscoveryMode() },
            onCycleChannelZeroIdentity = { viewModel.cycleChannelZeroIdentity() },
            onToggleReducedMotion = { viewModel.toggleReducedMotion() },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun RetroSlotPlayerView(
    player: androidx.media3.exoplayer.ExoPlayer?,
    visible: Boolean,
    aspectMode: RetroAspectMode
) {
    if (player == null) return
    val resizeMode = if (aspectMode == RetroAspectMode.CRT_4_3) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    } else {
        AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.retro_tv_player_view, null) as PlayerView).apply {
                this.player = player
                this.resizeMode = resizeMode
                this.useController = false
                this.keepScreenOn = true
            }
        },
        update = { view ->
            if (view.player !== player) {
                view.player = player
            }
            if (view.resizeMode != resizeMode) {
                view.resizeMode = resizeMode
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else 0f }
    )
}

private fun keyCodeToDigit(keyCode: Int): Int? = when (keyCode) {
    KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> 0
    KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> 1
    KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> 2
    KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> 3
    KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> 4
    KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> 5
    KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> 6
    KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> 7
    KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> 8
    KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> 9
    else -> null
}
