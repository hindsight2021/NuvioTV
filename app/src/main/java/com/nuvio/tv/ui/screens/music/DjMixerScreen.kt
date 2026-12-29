@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.music

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.core.music.DjConsoleTelemetry
import com.nuvio.tv.core.music.DjDeckId
import com.nuvio.tv.core.music.DjDeckSnapshot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Flagship Eclipse Club Booth Palette
private val ObsidianGlass = Color(0xBD080B14)
private val ObsidianDeep = Color(0xDC05070E)
private val OledRecessed = Color(0xE804060B)
private val TitaniumEdge = Color(0xFF283249)
private val DeckACyan = Color(0xFF00F0FF)
private val DeckBMagenta = Color(0xFFFF1E8E)
private val ClubViolet = Color(0xFF9B6BFF)
private val SolarGold = Color(0xFFFFC13B)
private val LedEmerald = Color(0xFF29FF87)
private val LedAmber = Color(0xFFFFB830)
private val LedCrimson = Color(0xFFFF385C)
private val InkPrimary = Color(0xFFF4F7FF)
private val InkMuted = Color(0xFF8E9BB8)

/**
 * Full-screen 10-foot Flagship Eclipse Pro AI DJ Club Booth for Android TV.
 *
 * Translucent brushed-titanium hardware console floating over a live 60fps
 * beat-reactive volumetric laser & moving-head lighting stage.
 */
@Composable
fun DjMixerScreen(
    onBack: () -> Unit,
    viewModel: EclipseMusicViewModel = hiltViewModel(),
) {
    val telemetry by viewModel.djTelemetry.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playPauseFocus = remember { FocusRequester() }
    val cancelBootFocus = remember { FocusRequester() }

    val isPreparing = telemetry.isPreparing || uiState.isDjBusy
    val displayError = uiState.error ?: telemetry.error

    BackHandler { onBack() }

    LaunchedEffect(telemetry.isActive, isPreparing) {
        runCatching {
            if (telemetry.isActive) {
                playPauseFocus.requestFocus()
            } else if (isPreparing || !displayError.isNullOrBlank()) {
                cancelBootFocus.requestFocus()
            } else {
                playPauseFocus.requestFocus()
            }
        }
    }

    val activeArtUrl = remember(telemetry.activeDeck, telemetry.deckA.track, telemetry.deckB.track) {
        val activeTrack = if (telemetry.activeDeck == DjDeckId.A) telemetry.deckA.track else telemetry.deckB.track
        activeTrack?.backdropUrl?.takeIf { it.isNotBlank() } ?: activeTrack?.displayArtUrl().orEmpty()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020308))
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (telemetry.isActive) viewModel.control("toggle")
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            if (telemetry.isActive) viewModel.control("play")
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            if (telemetry.isActive) viewModel.control("pause")
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_NEXT -> {
                            if (telemetry.isActive && !telemetry.isMixing) viewModel.triggerDjMixNow()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        // 1. Subtle Atmospheric Album-Art Stage Tint behind the laser rig
        if (activeArtUrl.isNotBlank()) {
            AsyncImage(
                model = activeArtUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.11f),
            )
        }

        // 2. Real 60fps Volumetric Moving-Head Spotlights & Scanning Club Lasers
        ClubLaserStage(
            telemetry = telemetry,
            modifier = Modifier.fillMaxSize(),
        )

        // 3. Translucent Hardware Console Layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ClubBoothHudBar(
                telemetry = telemetry,
                isPreparing = isPreparing,
                statusText = telemetry.bootStatus ?: uiState.djStatusMessage,
                errorMessage = displayError,
                onBack = onBack,
            )

            // Main dual-deck + center mixer stage
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProTurntableDeckUnit(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    deckId = DjDeckId.A,
                    snapshot = telemetry.deckA,
                    accent = DeckACyan,
                    isOnAir = telemetry.activeDeck == DjDeckId.A || telemetry.isMixing,
                    isPrimary = telemetry.activeDeck == DjDeckId.A,
                    isMixing = telemetry.isMixing,
                )

                ProClubMixerConsole(
                    modifier = Modifier
                        .width(296.dp)
                        .fillMaxHeight(),
                    telemetry = telemetry,
                )

                ProTurntableDeckUnit(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    deckId = DjDeckId.B,
                    snapshot = telemetry.deckB,
                    accent = DeckBMagenta,
                    isOnAir = telemetry.activeDeck == DjDeckId.B || telemetry.isMixing,
                    isPrimary = telemetry.activeDeck == DjDeckId.B,
                    isMixing = telemetry.isMixing,
                )
            }

            // Pro RGB Dual Beatgrid Waveform
            ProRgbWaveformConsole(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp),
                telemetry = telemetry,
            )

            // Performance Pads & Unobstructed Up Next Crate Bar
            ProBoothDock(
                telemetry = telemetry,
                isBusy = isPreparing,
                playPauseFocus = playPauseFocus,
                onMixNow = { viewModel.triggerDjMixNow() },
                onPlayPause = {
                    if (telemetry.isActive) {
                        viewModel.control("toggle")
                    } else if (!isPreparing) {
                        viewModel.startProDjSet(
                            prompt = telemetry.mood,
                            includeSurprises = uiState.includeDjSurprises,
                        )
                    }
                },
                onLiveFx = { viewModel.triggerLiveFxBurst() },
                onCycleStyle = { viewModel.cycleDjMixStyle() },
                onDropSurprise = { viewModel.injectDjWildcard() },
                onCycleLights = { viewModel.cycleDjLightMode() },
                onNewSet = {
                    viewModel.startProDjSet(
                        prompt = telemetry.mood,
                        includeSurprises = uiState.includeDjSurprises,
                    )
                },
                onStopBooth = {
                    viewModel.stopUmbraDj()
                    onBack()
                },
            )
        }

        // 4. Sleek Floating Boot / Error Overlay when spinning up before Deck A locks in
        if (!telemetry.isActive && (isPreparing || !displayError.isNullOrBlank())) {
            BoothBootOverlay(
                isPreparing = isPreparing,
                statusText = telemetry.bootStatus ?: uiState.djStatusMessage ?: "Locking harmonic crate & beatgrid…",
                errorMessage = displayError,
                focusRequester = cancelBootFocus,
                onCancel = {
                    viewModel.cancelUmbraDj()
                    onBack()
                },
                onRetry = {
                    viewModel.clearError()
                    viewModel.startProDjSet(
                        prompt = telemetry.mood,
                        includeSurprises = uiState.includeDjSurprises,
                    )
                },
            )
        }
    }
}

@Composable
private fun ClubBoothHudBar(
    telemetry: DjConsoleTelemetry,
    isPreparing: Boolean,
    statusText: String?,
    errorMessage: String?,
    onBack: () -> Unit,
) {
    val activeAccent = when {
        telemetry.isMixing -> SolarGold
        telemetry.quantizePending -> ClubViolet
        telemetry.activeDeck == DjDeckId.A -> DeckACyan
        else -> DeckBMagenta
    }
    val modeBadgeText = when {
        isPreparing && !telemetry.isActive -> "SPINNING UP"
        telemetry.isMixing -> telemetry.mixPhaseLabel ?: "LIVE MIX"
        telemetry.quantizePending -> "BEAT LOCK"
        !telemetry.mixPhaseLabel.isNullOrBlank() -> telemetry.mixPhaseLabel.orEmpty()
        telemetry.isActive -> "PRO BEATMIX"
        else -> "STANDBY"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xD4111626), ObsidianGlass),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        DeckACyan.copy(alpha = 0.45f),
                        TitaniumEdge,
                        DeckBMagenta.copy(alpha = 0.45f),
                    ),
                ),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.colors(
                containerColor = Color(0xAA171E30),
                contentColor = InkPrimary,
                focusedContainerColor = DeckACyan,
                focusedContentColor = Color.Black,
            ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
            )
        }

        Column(modifier = Modifier.width(226.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "ECLIPSE // PRO DJ",
                    color = InkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(activeAccent.copy(alpha = 0.20f))
                        .border(1.dp, activeAccent.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = modeBadgeText,
                        color = activeAccent,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = when {
                    isPreparing && !statusText.isNullOrBlank() -> statusText
                    !telemetry.commentary.isNullOrBlank() -> telemetry.commentary.orEmpty()
                    else -> "Harmonic Beatlock • 12dB SVF Isolator • Dub Echo"
                },
                color = InkMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Recessed OLED Telemetry Ticker
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(OledRecessed)
                .border(
                    1.dp,
                    if (telemetry.isMixing) SolarGold.copy(alpha = 0.55f) else Color(0xFF1F283D),
                    RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = errorMessage?.takeIf { it.isNotBlank() }
                    ?: if (isPreparing && !telemetry.isActive) (statusText ?: "Spinning up Pro AI DJ…")
                    else telemetry.activeTransitionNote?.takeIf { it.isNotBlank() }
                    ?: "Harmonic Beatgrid Locked • Ready for Next Phrase",
                color = when {
                    !errorMessage.isNullOrBlank() -> LedCrimson
                    telemetry.isMixing -> SolarGold
                    telemetry.quantizePending -> ClubViolet
                    else -> InkPrimary
                },
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Master Phrase & BPM OLED Readout
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(OledRecessed)
                .border(1.dp, Color(0xFF232C42), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "BAR ${telemetry.phraseBar}/8",
                    color = InkMuted,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${"%.1f".format(telemetry.masterBpm)} BPM",
                    color = SolarGold,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                )
            }

            // 4-Beat Glowing LED Sequencer
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (beat in 1..4) {
                    val active = telemetry.beatNumber == beat && telemetry.isActive
                    val ledColor = when {
                        active && beat == 1 -> DeckBMagenta
                        active -> SolarGold
                        else -> Color(0xFF1A2030)
                    }
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        if (active) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(ledColor.copy(alpha = 0.72f), Color.Transparent),
                                    center = c,
                                    radius = size.minDimension * 0.78f,
                                ),
                                radius = size.minDimension * 0.78f,
                                center = c,
                            )
                        }
                        drawCircle(
                            color = ledColor,
                            radius = if (active) size.minDimension * 0.36f else size.minDimension * 0.28f,
                            center = c,
                        )
                        if (active) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.75f),
                                radius = size.minDimension * 0.14f,
                                center = Offset(c.x - 1f, c.y - 1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProTurntableDeckUnit(
    modifier: Modifier,
    deckId: DjDeckId,
    snapshot: DjDeckSnapshot,
    accent: Color,
    isOnAir: Boolean,
    isPrimary: Boolean,
    isMixing: Boolean,
) {
    val track = snapshot.track
    val isWildcard = track?.djMeta?.isWildcard == true
    val pitchPct = (snapshot.tempoRatio - 1.0f) * 100f
    val remainingMs = (snapshot.durationMs - snapshot.positionMs).coerceAtLeast(0L)
    val endingSoon = snapshot.isPlaying && snapshot.durationMs > 30_000L && remainingMs in 1L..30_000L
    val borderGlowAlpha = when {
        isMixing -> (0.55f + snapshot.beatPulse * 0.40f).coerceIn(0.4f, 0.95f)
        isPrimary -> (0.45f + snapshot.beatPulse * 0.35f).coerceIn(0.35f, 0.85f)
        else -> 0.22f
    }
    val statusLabel = when {
        snapshot.isPlaying && isMixing && !isPrimary -> "MIXING IN"
        snapshot.isPlaying && isMixing -> "MIXING OUT"
        snapshot.isPlaying && isPrimary -> "ON AIR"
        snapshot.isBuffering -> "LOCKING…"
        snapshot.isCued -> "CUED NEXT"
        else -> "STANDBY"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xC8101524), ObsidianGlass, ObsidianDeep),
                ),
            )
            .border(
                width = if (isOnAir) 1.5.dp else 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = borderGlowAlpha),
                        TitaniumEdge.copy(alpha = 0.75f),
                        accent.copy(alpha = borderGlowAlpha * 0.45f),
                    ),
                ),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Deck top faceplate header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isOnAir) accent else Color(0xFF283044)),
            )
            Text(
                text = "DECK ${deckId.name}",
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
            )
            if (isWildcard) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SolarGold.copy(alpha = 0.22f))
                        .border(1.dp, SolarGold, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "★ WILDCARD",
                        color = SolarGold,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isOnAir) accent.copy(alpha = 0.18f) else OledRecessed)
                    .border(
                        1.dp,
                        if (isOnAir) accent.copy(alpha = 0.85f) else TitaniumEdge,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = statusLabel,
                    color = if (isOnAir) accent else InkMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Flagship Machined CDJ-3000 / Technics Jog Vinyl Platter
        ProJogVinylPlatter(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .padding(2.dp),
            accent = accent,
            artUrl = track?.displayArtUrl()?.takeIf { it.isNotBlank() },
            isPlaying = snapshot.isPlaying,
            bpm = snapshot.bpm,
            beatPulse = snapshot.beatPulse,
            bassEnergy = snapshot.bassEnergy,
            beatPhase = snapshot.beatPhase,
            isMixing = isMixing,
        )

        Spacer(Modifier.height(6.dp))

        // Recessed OLED Telemetry Strip: BPM | PITCH+MT | KEY | REMAIN
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(OledRecessed)
                .border(1.dp, Color(0xFF1F283D), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OledDeckCell("BPM", "%.1f".format(snapshot.bpm), accent)
            OledDeckCell(
                label = "PITCH • MT",
                value = "%+.1f%%".format(pitchPct),
                color = if (abs(pitchPct) > 0.2f) LedEmerald else InkPrimary,
            )
            OledDeckCell("KEY", snapshot.musicalKey.ifBlank { "—" }, SolarGold)
            OledDeckCell(
                label = if (endingSoon) "REMAIN !" else "REMAIN",
                value = "-${formatDeckTime(remainingMs)}",
                color = if (endingSoon) LedAmber else InkMuted,
            )
        }

        Spacer(Modifier.height(6.dp))

        // Track Title + Artist + Thin Progress Bar
        Text(
            text = track?.title ?: "Standby Deck",
            color = InkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = track?.artist ?: "Waiting for harmonic crate…",
            color = InkMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(5.dp))

        val trackFrac = if (snapshot.durationMs > 0L) {
            (snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF161C2B)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(trackFrac)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(accent.copy(alpha = 0.7f), accent, Color.White),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun OledDeckCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = InkMuted,
            fontSize = 7.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
        Text(
            text = value,
            color = color,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun ProJogVinylPlatter(
    modifier: Modifier,
    accent: Color,
    artUrl: String?,
    isPlaying: Boolean,
    bpm: Float,
    beatPulse: Float,
    bassEnergy: Float,
    beatPhase: Float,
    isMixing: Boolean,
) {
    var angle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, bpm) {
        if (!isPlaying) return@LaunchedEffect
        var lastMs = 0L
        val degPerSec = (bpm / 120f).coerceIn(0.6f, 1.85f) * 124f
        while (true) {
            withFrameMillis { frameMs ->
                if (lastMs != 0L) {
                    val dt = ((frameMs - lastMs).coerceIn(0L, 100L)) / 1000f
                    angle = (angle + degPerSec * dt) % 360f
                }
                lastMs = frameMs
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val glowColor = if (isMixing) SolarGold else accent

            // 1. Outer ambient beat halo
            val haloAlpha = (0.12f + beatPulse * 0.34f + bassEnergy * 0.16f).coerceIn(0f, 0.55f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = haloAlpha),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.04f,
                ),
                radius = radius * 1.04f,
                center = center,
            )

            // 2. Machined 3D brushed-titanium outer platter housing
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF2B3448),
                        Color(0xFF556380),
                        Color(0xFF1A2030),
                        Color(0xFF475570),
                        Color(0xFF2B3448),
                    ),
                    center = center,
                ),
                radius = radius * 0.985f,
                center = center,
            )
            drawCircle(
                color = Color(0xFF07090F),
                radius = radius * 0.945f,
                center = center,
            )

            // 3. Pioneer CDJ-3000 360° Segmented Neon LED Jog Ring
            val ringRadius = radius * 0.955f
            drawCircle(
                color = glowColor.copy(alpha = if (isPlaying) (0.35f + beatPulse * 0.55f).coerceIn(0f, 0.95f) else 0.18f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 3.2f),
            )
            // Bright rotating Cue / Phase arc on the LED ring
            val cueAngle = (angle - 90f)
            drawArc(
                color = Color.White.copy(alpha = if (isPlaying) 0.92f else 0.40f),
                startAngle = cueAngle - 10f,
                sweepAngle = 20f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round),
            )

            // 4. Deep Glossy Black Vinyl Disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF141822), Color(0xFF06080D), Color(0xFF0E121B)),
                    center = center,
                    radius = radius * 0.91f,
                ),
                radius = radius * 0.91f,
                center = center,
            )

            // Rotating vinyl grooves + strobe pitch dots + dual opposing gloss reflections
            rotate(degrees = angle, pivot = center) {
                for (i in 1..15) {
                    val r = radius * (0.38f + 0.48f * i / 15f)
                    drawCircle(
                        color = when {
                            i % 5 == 0 -> Color(0xFF273145)
                            i % 2 == 0 -> Color(0xFF161B28)
                            else -> Color(0xFF0D1019)
                        },
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.1f),
                    )
                }

                // Dual opposing specular light wedges (realistic glossy vinyl under club lights)
                val sheenSize = Size(radius * 1.72f, radius * 1.72f)
                val sheenTopLeft = Offset(center.x - radius * 0.86f, center.y - radius * 0.86f)
                drawArc(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.11f), Color.Transparent),
                        center = center,
                        radius = radius * 0.88f,
                    ),
                    startAngle = -35f,
                    sweepAngle = 48f,
                    useCenter = true,
                    topLeft = sheenTopLeft,
                    size = sheenSize,
                )
                drawArc(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, accent.copy(alpha = 0.09f), Color.Transparent),
                        center = center,
                        radius = radius * 0.88f,
                    ),
                    startAngle = 145f,
                    sweepAngle = 48f,
                    useCenter = true,
                    topLeft = sheenTopLeft,
                    size = sheenSize,
                )

                // Illuminated Technics strobe dots around outer rim
                val dots = 32
                for (i in 0 until dots) {
                    val rad = (i.toFloat() / dots) * 2f * PI.toFloat()
                    val r = radius * 0.89f
                    val isMajor = i % 4 == 0
                    drawCircle(
                        color = if (isMajor) accent.copy(alpha = if (isPlaying) 0.92f else 0.42f) else Color(0xFF3E4A64),
                        radius = if (isMajor) 2.8f else 1.5f,
                        center = Offset(center.x + r * cos(rad), center.y + r * sin(rad)),
                    )
                }
            }

            // Static Beat-Phase Marker Pip at 12 o'clock on bezel
            drawCircle(
                color = if (beatPhase < 0.20f && isPlaying) Color.White else glowColor,
                radius = 3.5f,
                center = Offset(center.x, center.y - ringRadius),
            )

            // Inner glowing collar around center artwork label
            drawCircle(
                color = accent.copy(alpha = if (isPlaying) (0.72f + beatPulse * 0.28f).coerceIn(0f, 1f) else 0.35f),
                radius = radius * 0.415f,
                center = center,
                style = Stroke(width = 2.6f),
            )
        }

        // Rotating Circular Center Vinyl Label with Album Art + Brushed Metal Spindle
        Box(
            modifier = Modifier
                .fillMaxSize(0.40f)
                .graphicsLayer { rotationZ = angle }
                .clip(CircleShape)
                .background(Color(0xFF141926))
                .border(1.5.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (artUrl != null) {
                AsyncImage(
                    model = artUrl,
                    contentDescription = "Deck vinyl label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp),
                )
            }
            // Center spindle collar + metallic cap
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC06080E))
                    .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFDDE5F5), Color(0xFF5A6782)),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun ProClubMixerConsole(
    modifier: Modifier,
    telemetry: DjConsoleTelemetry,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xD4121828), Color(0xDC080B14), Color(0xE805070D)),
                ),
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3A4866),
                        TitaniumEdge,
                        if (telemetry.isMixing) SolarGold.copy(alpha = 0.75f) else Color(0xFF222A3D),
                    ),
                ),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Recessed Top OLED Spectrum & Status Display
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(OledRecessed)
                .border(
                    1.dp,
                    if (telemetry.isMixing) SolarGold.copy(alpha = 0.55f) else Color(0xFF1F283D),
                    RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "DJM-A9 PRO",
                    color = InkMuted,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                val statusChip = when {
                    telemetry.isMixing -> "${telemetry.mixPhaseLabel ?: "MIXING"} ${(telemetry.mixProgress * 100f).roundToInt()}%"
                    !telemetry.mixPhaseLabel.isNullOrBlank() -> telemetry.mixPhaseLabel.orEmpty()
                    else -> "STYLE: ${telemetry.mixStyle.label}"
                }
                Text(
                    text = statusChip,
                    color = if (telemetry.isMixing) SolarGold else DeckACyan,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Spacer(Modifier.height(4.dp))

            // Real-time 16-band Club Audio Spectrum Analyzer
            LiveSpectrumOledBar(
                bands = telemetry.spectrumBands,
                beatPulse = telemetry.clubLightPulse,
                isMixing = telemetry.isMixing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
            )
        }

        // Middle Hardware Strip: CH 1 EQ+CFX | Dual 16-Seg Peak-Hold LED VU | CH 2 EQ+CFX
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProChannelStripColumn(
                label = "CH 1",
                accent = DeckACyan,
                highGain = telemetry.deckA.highGain,
                midGain = telemetry.deckA.midGain,
                lowGain = telemetry.deckA.lowGain,
                colorFilter = telemetry.deckA.colorFilter,
            )

            ProDualLedVuMeter(
                levelA = telemetry.deckA.vuLevel,
                peakA = telemetry.deckA.peakHold,
                levelB = telemetry.deckB.vuLevel,
                peakB = telemetry.deckB.peakHold,
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight(0.92f),
            )

            ProChannelStripColumn(
                label = "CH 2",
                accent = DeckBMagenta,
                highGain = telemetry.deckB.highGain,
                midGain = telemetry.deckB.midGain,
                lowGain = telemetry.deckB.lowGain,
                colorFilter = telemetry.deckB.colorFilter,
            )
        }

        // Crossfader & Active Mix Indicator
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("A", color = DeckACyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Text(
                    text = if (telemetry.isMixing) "⚡ AUTO-CROSSFADE LOCK ⚡" else "MAGVEL PRO CROSSFADER",
                    color = if (telemetry.isMixing) SolarGold else InkMuted,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
                Text("B", color = DeckBMagenta, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }

            Spacer(Modifier.height(2.dp))

            ProCrossfaderCanvas(
                position = telemetry.crossfader,
                isMixing = telemetry.isMixing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
            )
        }
    }
}

@Composable
private fun LiveSpectrumOledBar(
    bands: List<Float>,
    beatPulse: Float,
    isMixing: Boolean,
    modifier: Modifier,
) {
    Canvas(modifier = modifier) {
        val count = 16
        val gap = 2.5.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        for (i in 0 until count) {
            val raw = bands.getOrNull(i) ?: (0.08f + beatPulse * 0.14f)
            val frac = raw.coerceIn(0.06f, 1f)
            val barH = size.height * frac
            val x = i * (barW + gap)
            val col = when {
                isMixing && frac > 0.72f -> SolarGold
                i < 5 -> DeckACyan
                i < 11 -> ClubViolet
                else -> DeckBMagenta
            }
            drawRoundRect(
                color = col.copy(alpha = 0.88f),
                topLeft = Offset(x, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(2f, 2f),
            )
            // Bright peak cap
            drawRect(
                color = Color.White.copy(alpha = 0.75f),
                topLeft = Offset(x, (size.height - barH).coerceAtLeast(0f)),
                size = Size(barW, 1.5f),
            )
        }
    }
}

@Composable
private fun ProChannelStripColumn(
    label: String,
    accent: Color,
    highGain: Float,
    midGain: Float,
    lowGain: Float,
    colorFilter: Float,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
        )
        ProHardwareKnob(label = "HI", norm = ((highGain - 0.05f) / 1.35f).coerceIn(0f, 1f), accent = accent)
        ProHardwareKnob(label = "MID", norm = ((midGain - 0.05f) / 1.35f).coerceIn(0f, 1f), accent = accent)
        ProHardwareKnob(label = "LOW", norm = ((lowGain - 0.05f) / 1.35f).coerceIn(0f, 1f), accent = accent)
        ProColorFilterKnob(value = colorFilter)
    }
}

@Composable
private fun ProHardwareKnob(
    label: String,
    norm: Float,
    accent: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            // Recessed LED ring track
            drawArc(
                color = Color(0xFF1A2133),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(2f, 2f),
                size = Size(size.width - 4f, size.height - 4f),
                style = Stroke(width = 2.5f, cap = StrokeCap.Round),
            )
            // Illuminated LED arc
            drawArc(
                color = accent,
                startAngle = 135f,
                sweepAngle = 270f * norm,
                useCenter = false,
                topLeft = Offset(2f, 2f),
                size = Size(size.width - 4f, size.height - 4f),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round),
            )
            // 3D knurled dark-chrome knob body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF3E4860), Color(0xFF191F2E), Color(0xFF0E121C)),
                    center = Offset(c.x - r * 0.2f, c.y - r * 0.2f),
                    radius = r * 0.85f,
                ),
                radius = r * 0.68f,
                center = c,
            )
            // Crisp white pointer line
            val pointerDeg = -135f + norm * 270f
            val rad = ((pointerDeg - 90f) * PI / 180.0).toFloat()
            drawLine(
                color = Color.White,
                start = Offset(c.x + r * 0.16f * cos(rad), c.y + r * 0.16f * sin(rad)),
                end = Offset(c.x + r * 0.62f * cos(rad), c.y + r * 0.62f * sin(rad)),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round,
            )
        }
        Text(
            text = label,
            color = InkMuted,
            fontSize = 7.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ProColorFilterKnob(value: Float) {
    val clamped = value.coerceIn(-1f, 1f)
    val cfxColor = when {
        clamped < -0.05f -> DeckACyan
        clamped > 0.05f -> SolarGold
        else -> ClubViolet
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(32.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            drawArc(
                color = Color(0xFF1A2133),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(2f, 2f),
                size = Size(size.width - 4f, size.height - 4f),
                style = Stroke(width = 2.8f, cap = StrokeCap.Round),
            )
            // Bidirectional arc from 12 o'clock (-90 deg)
            if (abs(clamped) > 0.02f) {
                drawArc(
                    color = cfxColor,
                    startAngle = -90f,
                    sweepAngle = clamped * 135f,
                    useCenter = false,
                    topLeft = Offset(2f, 2f),
                    size = Size(size.width - 4f, size.height - 4f),
                    style = Stroke(width = 3.0f, cap = StrokeCap.Round),
                )
            }
            // Larger brushed silver-chrome CFX knob cap (Pioneer DJM signature!)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF566585), Color(0xFF232B3D), Color(0xFF111622)),
                    center = Offset(c.x - r * 0.18f, c.y - r * 0.18f),
                    radius = r * 0.85f,
                ),
                radius = r * 0.70f,
                center = c,
            )
            val rad = ((clamped * 135f - 90f) * PI / 180.0).toFloat()
            drawLine(
                color = cfxColor,
                start = Offset(c.x + r * 0.14f * cos(rad), c.y + r * 0.14f * sin(rad)),
                end = Offset(c.x + r * 0.64f * cos(rad), c.y + r * 0.64f * sin(rad)),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round,
            )
        }
        Text(
            text = when {
                clamped < -0.08f -> "LPF"
                clamped > 0.08f -> "HPF"
                else -> "CFX"
            },
            color = if (abs(clamped) > 0.08f) cfxColor else InkMuted,
            fontSize = 7.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun ProDualLedVuMeter(
    levelA: Float,
    peakA: Float,
    levelB: Float,
    peakB: Float,
    modifier: Modifier,
) {
    Canvas(modifier = modifier) {
        val segments = 16
        val gap = 2.2.dp.toPx()
        val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(2f)
        val colGap = 8.dp.toPx()
        val colW = ((size.width - colGap) / 2f).coerceAtLeast(8f)

        // Subtle recessed VU trough
        drawRoundRect(
            color = OledRecessed,
            topLeft = Offset(-3f, -3f),
            size = Size(size.width + 6f, size.height + 6f),
            cornerRadius = CornerRadius(6f, 6f),
        )

        fun drawVuColumn(xStart: Float, level: Float, peak: Float) {
            val activeCount = (level.coerceIn(0f, 1f) * segments * 1.18f).roundToInt().coerceIn(0, segments)
            val peakIdx = ((peak.coerceIn(0f, 1f) * segments * 1.18f).roundToInt() - 1).coerceIn(-1, segments - 1)
            for (s in 0 until segments) {
                val y = size.height - (s + 1) * (segH + gap) + gap
                val on = s < activeCount
                val isPeakLed = s == peakIdx && peak > 0.06f
                val segColor = when {
                    s >= 13 -> LedCrimson
                    s >= 10 -> LedAmber
                    else -> LedEmerald
                }
                if (on || isPeakLed) {
                    // Subtle LED bloom
                    drawRoundRect(
                        color = segColor.copy(alpha = 0.28f),
                        topLeft = Offset(xStart - 2f, y - 1f),
                        size = Size(colW + 4f, segH + 2f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
                drawRoundRect(
                    color = when {
                        isPeakLed -> Color.White
                        on -> segColor
                        else -> Color(0xFF161C2B)
                    },
                    topLeft = Offset(xStart, y),
                    size = Size(colW, segH),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }
        }

        drawVuColumn(0f, levelA, peakA)
        drawVuColumn(colW + colGap, levelB, peakB)
    }
}

@Composable
private fun ProCrossfaderCanvas(
    position: Float,
    isMixing: Boolean,
    modifier: Modifier,
) {
    val p = position.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val padX = 16.dp.toPx()
        val usableW = (size.width - padX * 2f).coerceAtLeast(10f)

        // Graduated faceplate ticks
        for (i in 0..10) {
            val x = padX + usableW * (i / 10f)
            val isCenter = i == 5
            val tickH = if (isCenter) 13.dp.toPx() else if (i % 2 == 0) 9.dp.toPx() else 5.dp.toPx()
            drawLine(
                color = if (isCenter) SolarGold.copy(alpha = 0.75f) else TitaniumEdge,
                start = Offset(x, midY - tickH),
                end = Offset(x, midY + tickH),
                strokeWidth = if (isCenter) 2f else 1.2f,
            )
        }

        // Recessed glowing fader rail slot
        drawRoundRect(
            color = Color(0xFF04060B),
            topLeft = Offset(padX, midY - 3.5.dp.toPx()),
            size = Size(usableW, 7.dp.toPx()),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(DeckACyan.copy(alpha = 0.65f), Color(0xFF1F273B), DeckBMagenta.copy(alpha = 0.65f)),
                startX = padX,
                endX = padX + usableW,
            ),
            topLeft = Offset(padX + 1f, midY - 1.5.dp.toPx()),
            size = Size((usableW - 2f).coerceAtLeast(2f), 3.dp.toPx()),
            cornerRadius = CornerRadius(2f, 2f),
        )

        // Machined metallic T-bar crossfader cap
        val capX = padX + usableW * p
        val capW = 26.dp.toPx()
        val capH = 26.dp.toPx()
        val capTop = midY - capH / 2f
        val capLeft = capX - capW / 2f

        if (isMixing) {
            drawRoundRect(
                color = SolarGold.copy(alpha = 0.30f),
                topLeft = Offset(capLeft - 3f, capTop - 3f),
                size = Size(capW + 6f, capH + 6f),
                cornerRadius = CornerRadius(7f, 7f),
            )
        }
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF6B7B9C), Color(0xFF333D54), Color(0xFF1A202E), Color(0xFF2B3448)),
                startY = capTop,
                endY = capTop + capH,
            ),
            topLeft = Offset(capLeft, capTop),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(5f, 5f),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.25f),
            topLeft = Offset(capLeft, capTop),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(5f, 5f),
            style = Stroke(width = 1f),
        )
        // Center indicator strip on fader cap
        drawLine(
            color = if (isMixing) SolarGold else Color.White,
            start = Offset(capX, capTop + 3.dp.toPx()),
            end = Offset(capX, capTop + capH - 3.dp.toPx()),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ProRgbWaveformConsole(
    modifier: Modifier,
    telemetry: DjConsoleTelemetry,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(OledRecessed)
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        DeckACyan.copy(alpha = 0.55f),
                        if (telemetry.isMixing) SolarGold else TitaniumEdge,
                        DeckBMagenta.copy(alpha = 0.55f),
                    ),
                ),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "A  ${telemetry.deckA.track?.title ?: "Standby"}",
                color = DeckACyan,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = when {
                    telemetry.isMixing -> "⚡ ${telemetry.mixPhaseLabel ?: "HARMONIC BEATLOCK"} • ${(telemetry.mixProgress * 100f).roundToInt()}% ⚡"
                    telemetry.quantizePending -> "◎ QUANTIZING TO NEXT BEAT ◎"
                    else -> "RGB BEATGRID PHASE WAVEFORMS"
                },
                color = when {
                    telemetry.isMixing -> SolarGold
                    telemetry.quantizePending -> ClubViolet
                    else -> InkMuted
                },
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
            )
            Text(
                text = "${telemetry.deckB.track?.title ?: "Standby"}  B",
                color = DeckBMagenta,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
        }

        Spacer(Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            // Subtle 4-beat vertical bar grid lines
            val barCols = 16
            for (b in 1 until barCols) {
                val gx = w * (b / barCols.toFloat())
                val isPhrase = b % 4 == 0
                drawLine(
                    color = if (isPhrase) Color(0xFF28334D) else Color(0xFF141A29),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = if (isPhrase) 1.4f else 0.8f,
                )
            }

            // Center divider
            drawLine(color = TitaniumEdge, start = Offset(0f, midY), end = Offset(w, midY), strokeWidth = 1f)

            drawRgbWaveformLane(
                bars = telemetry.deckA.waveform,
                liveBars = telemetry.deckA.liveWaveform,
                progress = if (telemetry.deckA.durationMs > 0L) {
                    (telemetry.deckA.positionMs.toFloat() / telemetry.deckA.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f,
                lowColor = DeckACyan,
                midColor = ClubViolet,
                top = 1f,
                height = midY - 3f,
                width = w,
                upward = true,
            )

            drawRgbWaveformLane(
                bars = telemetry.deckB.waveform,
                liveBars = telemetry.deckB.liveWaveform,
                progress = if (telemetry.deckB.durationMs > 0L) {
                    (telemetry.deckB.positionMs.toFloat() / telemetry.deckB.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f,
                lowColor = DeckBMagenta,
                midColor = SolarGold,
                top = midY + 2f,
                height = midY - 3f,
                width = w,
                upward = false,
            )
        }
    }
}

private fun DrawScope.drawRgbWaveformLane(
    bars: List<Float>,
    liveBars: List<Float>,
    progress: Float,
    lowColor: Color,
    midColor: Color,
    top: Float,
    height: Float,
    width: Float,
    upward: Boolean,
) {
    val count = if (bars.isNotEmpty()) bars.size else 64
    val step = width / count.toFloat()
    val barW = (step * 0.72f).coerceAtLeast(2f)

    // Mix-out cue zone shading
    drawRect(
        color = SolarGold.copy(alpha = 0.08f),
        topLeft = Offset(width * 0.84f, top),
        size = Size(width * 0.16f, height),
    )

    for (i in 0 until count) {
        val normPos = i.toFloat() / count.toFloat()
        val amp = (if (bars.isNotEmpty()) bars[i] else 0.30f).coerceIn(0.08f, 1f)
        val liveBoost = if (liveBars.isNotEmpty()) liveBars[i % liveBars.size] * 0.24f else 0f
        val totalAmp = (amp + liveBoost).coerceIn(0.10f, 1f)
        val barH = height * totalAmp
        val played = normPos <= progress
        val x = i * step
        val alphaScale = if (played) 0.96f else 0.36f

        // Rekordbox-style 3-band RGB layering: bass body -> mid core -> white-hot transient tip
        val yBody = if (upward) (top + height - barH) else top
        drawRoundRect(
            color = lowColor.copy(alpha = alphaScale),
            topLeft = Offset(x, yBody),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(1.5f, 1.5f),
        )
        val midH = barH * 0.56f
        val yMid = if (upward) (top + height - midH) else top
        drawRoundRect(
            color = midColor.copy(alpha = alphaScale * 0.85f),
            topLeft = Offset(x, yMid),
            size = Size(barW, midH),
            cornerRadius = CornerRadius(1.5f, 1.5f),
        )
        if (totalAmp > 0.65f && played) {
            val tipY = if (upward) yBody else (top + barH - 2.5f)
            drawRect(
                color = Color.White.copy(alpha = 0.82f),
                topLeft = Offset(x, tipY),
                size = Size(barW, 2.2f),
            )
        }
    }

    // Glowing Laser Playhead Needle
    val needleX = width * progress
    drawLine(
        color = lowColor.copy(alpha = 0.45f),
        start = Offset(needleX, top),
        end = Offset(needleX, top + height),
        strokeWidth = 6f,
    )
    drawLine(
        color = Color.White,
        start = Offset(needleX, top),
        end = Offset(needleX, top + height),
        strokeWidth = 2f,
    )
}

@Composable
private fun ProBoothDock(
    telemetry: DjConsoleTelemetry,
    isBusy: Boolean,
    playPauseFocus: FocusRequester,
    onMixNow: () -> Unit,
    onPlayPause: () -> Unit,
    onLiveFx: () -> Unit,
    onCycleStyle: () -> Unit,
    onDropSurprise: () -> Unit,
    onCycleLights: () -> Unit,
    onNewSet: () -> Unit,
    onStopBooth: () -> Unit,
) {
    val activePlaying = if (telemetry.activeDeck == DjDeckId.A) telemetry.deckA.isPlaying else telemetry.deckB.isPlaying
    val upcoming = remember(telemetry.queue, telemetry.currentIndex) {
        if (telemetry.currentIndex >= 0) {
            telemetry.queue.drop(telemetry.currentIndex + 1).take(4)
        } else {
            telemetry.queue.take(4)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianGlass)
            .border(1.dp, TitaniumEdge, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PerformancePadButton(
            label = if (activePlaying) "PAUSE" else "PLAY",
            icon = if (activePlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            accent = DeckACyan,
            filled = true,
            modifier = Modifier.focusRequester(playPauseFocus),
            onClick = onPlayPause,
        )

        PerformancePadButton(
            label = when {
                telemetry.isMixing -> "MIXING"
                telemetry.quantizePending -> "LOCKING"
                else -> "MIX NOW"
            },
            icon = Icons.Default.CompareArrows,
            accent = SolarGold,
            filled = telemetry.nextTrack != null && !telemetry.isMixing,
            enabled = telemetry.nextTrack != null && !telemetry.isMixing && !telemetry.quantizePending,
            onClick = onMixNow,
        )

        PerformancePadButton(
            label = "ECHO FX",
            icon = Icons.Default.Bolt,
            accent = ClubViolet,
            enabled = telemetry.isActive && !telemetry.isMixing,
            onClick = onLiveFx,
        )

        PerformancePadButton(
            label = telemetry.mixStyle.label,
            icon = Icons.Default.Tune,
            accent = DeckACyan,
            onClick = onCycleStyle,
        )

        PerformancePadButton(
            label = "SURPRISE",
            icon = Icons.Default.Casino,
            accent = SolarGold,
            enabled = !isBusy,
            onClick = onDropSurprise,
        )

        PerformancePadButton(
            label = telemetry.lightMode.label,
            icon = Icons.Default.Flare,
            accent = DeckBMagenta,
            onClick = onCycleLights,
        )

        PerformancePadButton(
            label = "NEW SET",
            icon = Icons.Default.AutoAwesome,
            accent = InkPrimary,
            enabled = !isBusy,
            onClick = onNewSet,
        )

        PerformancePadButton(
            label = "STOP",
            icon = Icons.Default.Stop,
            accent = LedCrimson,
            onClick = onStopBooth,
        )

        // Unobstructed Up Next Crate Strip with Thumbnails, BPM & Key
        if (upcoming.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 6.dp, end = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(upcoming, key = { idx, t -> "${t.id}_$idx" }) { _, tr ->
                    val isWild = tr.djMeta?.isWildcard == true
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isWild) SolarGold.copy(alpha = 0.14f) else OledRecessed)
                            .border(
                                1.dp,
                                if (isWild) SolarGold.copy(alpha = 0.8f) else Color(0xFF222B40),
                                RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF141926)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val art = tr.displayArtUrl()
                            if (art.isNotBlank()) {
                                AsyncImage(
                                    model = art,
                                    contentDescription = tr.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = if (isWild) SolarGold else InkMuted,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                        Column {
                            Text(
                                text = (if (isWild) "★ " else "") + tr.title,
                                color = if (isWild) SolarGold else InkPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${tr.resolvedBpm().roundToInt()} BPM • ${tr.resolvedKey()}",
                                color = InkMuted,
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerformancePadButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
        colors = ButtonDefaults.colors(
            containerColor = if (filled) accent else Color(0xD0151C2C),
            contentColor = if (filled) Color.Black else accent,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
            disabledContainerColor = Color(0x66121726),
            disabledContentColor = InkMuted.copy(alpha = 0.5f),
        ),
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun BoothBootOverlay(
    isPreparing: Boolean,
    statusText: String,
    errorMessage: String?,
    focusRequester: FocusRequester,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x8A03050B)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(500.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xEC111728), Color(0xF2080B14)),
                    ),
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(DeckACyan, ClubViolet, DeckBMagenta),
                    ),
                    shape = RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                tint = if (isPreparing) DeckACyan else LedCrimson,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = if (isPreparing) "IGNITING ECLIPSE DJ BOOTH" else "DJ BOOTH OFFLINE",
                color = InkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = if (isPreparing) statusText else (errorMessage ?: "Could not load tracks for DJ set."),
                color = if (isPreparing) DeckACyan else LedCrimson,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isPreparing) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.focusRequester(focusRequester),
                        colors = ButtonDefaults.colors(
                            containerColor = DeckACyan,
                            contentColor = Color.Black,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black,
                        ),
                    ) {
                        Text("Retry Fast Start", fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = onCancel,
                    modifier = if (isPreparing) Modifier.focusRequester(focusRequester) else Modifier,
                    colors = ButtonDefaults.colors(
                        containerColor = Color(0xFF1C2336),
                        contentColor = if (isPreparing) LedCrimson else InkPrimary,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black,
                    ),
                ) {
                    Text(if (isPreparing) "Cancel Startup" else "Back", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatDeckTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
