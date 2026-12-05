package com.nuvio.tv.retrotv.ui

import android.view.KeyEvent
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nuvio.tv.R
import com.nuvio.tv.retrotv.model.RetroAspectMode
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroPlayerSlot
import com.nuvio.tv.retrotv.ui.crt.CrtStaticSnowOverlay
import com.nuvio.tv.retrotv.ui.crt.CrtTvFrame
import com.nuvio.tv.retrotv.ui.fake.FakeChannelView
import com.nuvio.tv.retrotv.ui.overlay.RetroGuideSlideOverlay
import com.nuvio.tv.retrotv.ui.overlay.RetroPhosphorOsd
import com.nuvio.tv.retrotv.ui.overlay.RetroQuickBarOverlay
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
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val rootFocusRequester = remember { FocusRequester() }
    val powerAnim = remember { Animatable(0f) }
    var isPoweringOff by remember { mutableStateOf(false) }

    // Start Retro TV session + CRT tube power-on bloom
    LaunchedEffect(Unit) {
        viewModel.onSessionStart(initialChannelQuery)
        powerAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
        runCatching { rootFocusRequester.requestFocus() }
    }

    // Reclaim focus whenever overlays close
    LaunchedEffect(uiState.showQuickBar, uiState.showGuideOverlay, uiState.activeChannel.kind) {
        if (!uiState.showQuickBar &&
            !uiState.showGuideOverlay &&
            uiState.activeChannel.kind != RetroChannelKind.PREVUE_GUIDE
        ) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Guaranteed full cleanup on exit (zero lingering decoders/RAM/audio)
    DisposableEffect(Unit) {
        onDispose {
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
            uiState.showGuideOverlay || uiState.showQuickBar -> viewModel.dismissOverlays()
            else -> triggerPowerOffAndExit()
        }
    }

    val overlayOwnsDpad = uiState.showGuideOverlay || uiState.showQuickBar
    val isInteractivePrevueChannel =
        uiState.activeChannel.kind == RetroChannelKind.PREVUE_GUIDE && !overlayOwnsDpad

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown || isPoweringOff) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                // Channel +/- hardware buttons ALWAYS flip channels, even inside Prevue or Guide!
                when (code) {
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                        viewModel.flipChannel(+1)
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                        viewModel.flipChannel(-1)
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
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

                // When an overlay or interactive CH 03 Prevue Guide is active, let Compose focus handle arrows/OK
                if (overlayOwnsDpad || isInteractivePrevueChannel) {
                    if (isInteractivePrevueChannel && code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        viewModel.recallLastChannel()
                        return@onPreviewKeyEvent true
                    }
                    if (uiState.showGuideOverlay && code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        viewModel.dismissOverlays()
                        return@onPreviewKeyEvent true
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
                        viewModel.recallLastChannel()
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
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Dual-slot TextureView ExoPlayers stay mounted for zero-delay swaps even off fake channels
                if (uiState.playersReady) {
                    RetroSlotPlayerView(
                        player = viewModel.playerPool.peekPlayer(RetroPlayerSlot.SLOT_A),
                        visible = !uiState.activeChannel.isFakeChannel && uiState.activeSlot == RetroPlayerSlot.SLOT_A,
                        aspectMode = uiState.settings.aspectMode
                    )
                    RetroSlotPlayerView(
                        player = viewModel.playerPool.peekPlayer(RetroPlayerSlot.SLOT_B),
                        visible = !uiState.activeChannel.isFakeChannel && uiState.activeSlot == RetroPlayerSlot.SLOT_B,
                        aspectMode = uiState.settings.aspectMode
                    )
                }

                // Procedural fake & utility channels (SMPTE, WeatherScan 94, Prevue, Snow, Scrambled, VCR)
                if (uiState.activeChannel.isFakeChannel) {
                    FakeChannelView(
                        channel = uiState.activeChannel,
                        allChannels = uiState.channels,
                        isHoliday = uiState.isHolidayActive,
                        deadYoutubeIds = uiState.deadYoutubeIds,
                        onSelectChannel = { ch -> viewModel.tuneToChannel(ch) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Instant analog static snow & v-sync roll burst during channel switches
                CrtStaticSnowOverlay(
                    intensity = uiState.staticIntensity,
                    showVSyncRoll = uiState.showVSyncRoll,
                    modifier = Modifier.fillMaxSize()
                )

                // Authentic 1990s phosphor-green OSD
                RetroPhosphorOsd(
                    channel = uiState.activeChannel,
                    slot = uiState.broadcastSlot,
                    numericBuffer = uiState.numericBuffer,
                    visible = uiState.showOsd && !uiState.showGuideOverlay,
                    isTuning = uiState.isTuning,
                    isHoliday = uiState.isHolidayActive,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Slide-out 90s Prevue TV Guide Overlay (DPAD_LEFT)
        RetroGuideSlideOverlay(
            visible = uiState.showGuideOverlay,
            channels = uiState.channels,
            currentChannelNumber = uiState.activeChannel.number,
            isHolidayActive = uiState.isHolidayActive,
            deadYoutubeIds = uiState.deadYoutubeIds,
            onSelectChannel = { ch -> viewModel.tuneToChannel(ch) },
            modifier = Modifier.align(Alignment.CenterStart)
        )

        // Bottom Retro Quick Control Bar (DPAD_CENTER / OK)
        RetroQuickBarOverlay(
            visible = uiState.showQuickBar,
            channel = uiState.activeChannel,
            settings = uiState.settings,
            isHolidayActive = uiState.isHolidayActive,
            onOpenGuide = { viewModel.toggleGuideOverlay() },
            onSkipClip = { viewModel.skipCurrentClip() },
            onCycleCrtPreset = { viewModel.cycleCrtPreset() },
            onToggleAspect = { viewModel.toggleAspectMode() },
            onCycleSeasonMode = { viewModel.cycleSeasonMode() },
            onToggleSfx = { viewModel.toggleSoundEffects() },
            onToggleHum = { viewModel.toggleCrtHum() },
            onRecallLastChannel = { viewModel.recallLastChannel() },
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
