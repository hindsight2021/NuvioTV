@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.ui.theme.NuvioMotion

import com.nuvio.tv.ui.theme.NuvioTheme

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.nuvio.tv.R
import com.nuvio.tv.core.player.NextEpisodePreWarmer
import com.nuvio.tv.core.player.PreWarmState
import com.nuvio.tv.ui.util.BlurTransformation
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import kotlin.math.abs

private val CinemaDeckObsidianTop = Color(0xF00B0E16)
private val CinemaDeckObsidianBottom = Color(0xF7121724)
private val CinemaDeckEmerald = Color(0xFF22C55E)
private val CinemaDeckAmber = Color(0xFFF5A524)
private val CinemaDeckGold = Color(0xFFF5C451)
private val CinemaDeckCyan = Color(0xFF38BDF8)
private val CinemaDeckSoftText = Color(0xFFD5DCE8)
private val CinemaDeckMutedText = Color(0xFF94A3B8)

@Composable
fun PostPlayOverlay(
    mode: PostPlayMode?,
    controlsVisible: Boolean,
    blurUnwatchedEpisodes: Boolean,
    nextEpisodeFocusRequester: FocusRequester,
    progressBarFocusRequester: FocusRequester?,
    leftFocusRequester: FocusRequester?,
    onPlayNext: () -> Unit,
    onContinueStillWatching: () -> Unit,
    onDismissStillWatching: () -> Unit,
    onDismissAutopilot: () -> Unit = {},
    onDismissAutoPlay: () -> Unit = {},
    onToggleCountdownHold: () -> Unit = {},
    onOpenEpisodes: () -> Unit = {},
    seriesTitle: String? = null,
    fallbackArtworkUrl: String? = null,
    modifier: Modifier = Modifier,
) {
    // Key focus acquisition on the overlay's identity, NOT on countdownSec ticks,
    // so D-pad focus stays locked on Hold / Stop / Reveal while the countdown runs.
    val modeIdentity = when (mode) {
        is PostPlayMode.AutoPlay -> "auto:${mode.nextEpisode.videoId}:${mode.isEndCreditsPrompt}"
        is PostPlayMode.StillWatching -> "still:${mode.nextEpisode.videoId}"
        is PostPlayMode.Autopilot -> "pilot:${mode.candidate.videoId}"
        is PostPlayMode.ContinuityAnnouncement -> "continuity:${mode.nextEpisode.videoId}"
        null -> null
    }

    LaunchedEffect(modeIdentity, controlsVisible) {
        if (modeIdentity != null && !controlsVisible) {
            kotlinx.coroutines.delay(140)
            runCatching { nextEpisodeFocusRequester.requestFocus() }
        }
    }

    val transition = updateTransition(targetState = mode, label = "PostPlayMode")

    transition.AnimatedVisibility(
        visible = { it != null },
        enter = slideInHorizontally(animationSpec = tween(280, easing = FastOutSlowInEasing), initialOffsetX = { it / 2 }) +
            fadeIn(animationSpec = tween(220)) +
            scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = FastOutSlowInEasing)),
        exit = slideOutHorizontally(animationSpec = tween(200), targetOffsetX = { it / 2 }) +
            fadeOut(animationSpec = tween(160)) +
            scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
        modifier = modifier,
    ) {
        when (val activeMode = mode) {
            is PostPlayMode.AutoPlay -> {
                AutoPlayCinemaDeck(
                    mode = activeMode,
                    blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                    seriesTitle = seriesTitle,
                    fallbackArtworkUrl = fallbackArtworkUrl,
                    primaryFocusRequester = nextEpisodeFocusRequester,
                    leftFocusRequester = leftFocusRequester,
                    downFocusRequester = progressBarFocusRequester,
                    onPlayNext = onPlayNext,
                    onToggleHold = onToggleCountdownHold,
                    onDismiss = onDismissAutoPlay,
                    onOpenEpisodes = onOpenEpisodes,
                )
            }
            is PostPlayMode.StillWatching -> {
                Box(
                    modifier = Modifier
                        .width(300.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xE3191919))
                        .border(
                            BorderStroke(NuvioTheme.spacing.hairline, Color.White.copy(alpha = 0.16f)),
                            RoundedCornerShape(12.dp)
                        )
                        .focusGroup()
                ) {
                    StillWatchingBody(
                        mode = activeMode,
                        blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                        primaryFocusRequester = nextEpisodeFocusRequester,
                        leftFocusRequester = leftFocusRequester,
                        downFocusRequester = progressBarFocusRequester,
                        onContinue = onContinueStillWatching,
                        onDismiss = onDismissStillWatching,
                    )
                }
            }
            is PostPlayMode.Autopilot -> {
                Box(
                    modifier = Modifier
                        .width(330.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xE3191919))
                        .border(
                            BorderStroke(NuvioTheme.spacing.hairline, Color.White.copy(alpha = 0.16f)),
                            RoundedCornerShape(12.dp)
                        )
                        .focusGroup()
                ) {
                    AutopilotBody(
                        mode = activeMode,
                        blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                        primaryFocusRequester = nextEpisodeFocusRequester,
                        leftFocusRequester = leftFocusRequester,
                        downFocusRequester = progressBarFocusRequester,
                        onDismiss = onDismissAutopilot,
                        onPlay = onPlayNext,
                    )
                }
            }
            is PostPlayMode.ContinuityAnnouncement -> {
                ContinuityAnnouncementCard(
                    mode = activeMode,
                    primaryFocusRequester = nextEpisodeFocusRequester,
                    downFocusRequester = progressBarFocusRequester,
                    onSkip = onPlayNext,
                )
            }
            null -> Unit
        }
    }
}

/**
 * Interactive Cinema Deck for Up Next / AutoPlay / End-Credits transitions.
 *
 * Features Ken Burns hero artwork, live NextEpisodePreWarmer telemetry, wall-clock
 * finish time ("Ends HH:MM PM"), season arc badges, spoiler shield toggle, a smooth
 * 60fps glowing countdown bar, and a full D-pad Action Dock (Play Now, Hold/Resume,
 * Stop, Reveal/Episodes).
 */
@Composable
private fun AutoPlayCinemaDeck(
    mode: PostPlayMode.AutoPlay,
    blurUnwatchedEpisodes: Boolean,
    seriesTitle: String?,
    fallbackArtworkUrl: String?,
    primaryFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    onPlayNext: () -> Unit,
    onToggleHold: () -> Unit,
    onDismiss: () -> Unit,
    onOpenEpisodes: () -> Unit,
) {
    val context = LocalContext.current
    val nextEpisode = mode.nextEpisode
    val isPlayable = nextEpisode.hasAired
    val showHoldButton = isPlayable && (mode.countdownSec != null || mode.countdownPaused || mode.isEndCreditsPrompt)

    val holdFocusRequester = remember { FocusRequester() }
    val stopFocusRequester = remember { FocusRequester() }
    val utilityFocusRequester = remember { FocusRequester() }

    var spoilerRevealed by remember(nextEpisode.videoId) { mutableStateOf(false) }
    val isSpoilerBlurred = blurUnwatchedEpisodes && !spoilerRevealed

    val preWarmStatus by NextEpisodePreWarmer.status.collectAsState()
    val preWarmMatchesEpisode = preWarmStatus.targetKey == nextEpisode.videoId
    val isPreWarmReady = preWarmMatchesEpisode && preWarmStatus.state == PreWarmState.READY
    val isPreWarming = preWarmMatchesEpisode && preWarmStatus.state == PreWarmState.WARMING
    val preWarmPercent = if (isPreWarming && preWarmStatus.targetBytes > 0L) {
        ((preWarmStatus.cachedBytes * 100L) / preWarmStatus.targetBytes).toInt().coerceIn(1, 99)
    } else null

    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val finishTimeText = remember(nextEpisode.videoId, nextEpisode.runtimeMinutes, is24Hour) {
        formatFinishTimeClock(
            nowMillis = System.currentTimeMillis(),
            runtimeMinutes = nextEpisode.runtimeMinutes,
            is24Hour = is24Hour
        )
    }

    // Smooth 60fps countdown Animatable synced to remaining/total seconds; freezes cleanly on Hold.
    val countdownProgress = remember(nextEpisode.videoId, mode.isEndCreditsPrompt) {
        Animatable(1f)
    }
    LaunchedEffect(mode.countdownSec, mode.countdownTotalSec, mode.countdownPaused, mode.searching) {
        val remaining = mode.countdownSec
        val total = (mode.countdownTotalSec ?: remaining ?: 1).coerceAtLeast(1)
        if (mode.searching || remaining == null) {
            return@LaunchedEffect
        }
        if (mode.countdownPaused) {
            countdownProgress.stop()
            return@LaunchedEffect
        }
        val startFraction = (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val endFraction = ((remaining - 1).coerceAtLeast(0).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val stepSize = 1f / total.toFloat()
        if (abs(countdownProgress.value - startFraction) > stepSize * 1.35f) {
            countdownProgress.snapTo(startFraction)
        }
        countdownProgress.animateTo(
            targetValue = endFraction,
            animationSpec = tween(durationMillis = 980, easing = LinearEasing)
        )
    }

    // Subtle Ken Burns slow drift on the next episode hero still (pauses when held).
    val kenBurnsScale = remember(nextEpisode.videoId) { Animatable(1.0f) }
    LaunchedEffect(nextEpisode.videoId, mode.countdownPaused) {
        if (mode.countdownPaused) {
            kenBurnsScale.stop()
        } else {
            kenBurnsScale.animateTo(
                targetValue = 1.07f,
                animationSpec = tween(durationMillis = 14_000, easing = LinearEasing)
            )
        }
    }

    // Ambient rim shimmer + telemetry LED pulse + searching scanner sweep.
    val infiniteTransition = rememberInfiniteTransition(label = "CinemaDeckAmbient")
    val ledPulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "LedPulse"
    )
    val rimPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "RimPhase"
    )
    val searchSweep by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SearchSweep"
    )

    val themePrimary = NuvioTheme.colors.Primary
    val isUrgentCountdown = !mode.countdownPaused && (mode.countdownSec ?: 99) in 1..3
    val accentColor by animateColorAsState(
        targetValue = when {
            mode.countdownPaused -> CinemaDeckAmber
            nextEpisode.isSeasonFinale -> CinemaDeckGold
            isPreWarmReady -> CinemaDeckEmerald
            isUrgentCountdown -> themePrimary
            else -> themePrimary
        },
        animationSpec = tween(280),
        label = "DeckAccentColor"
    )

    val cardShape = RoundedCornerShape(12.dp)
    val artworkUrl = nextEpisode.thumbnail?.takeIf { it.isNotBlank() } ?: fallbackArtworkUrl
    val artworkRequest = remember(context, artworkUrl, isSpoilerBlurred) {
        ImageRequest.Builder(context)
            .data(artworkUrl)
            .crossfade(320)
            .apply {
                if (isSpoilerBlurred) transformations(BlurTransformation())
            }
            .build()
    }

    val episodeCode = if (nextEpisode.isOtherType) {
        stringResource(R.string.next_episode_up_next)
    } else {
        "S%02d · E%02d".format(nextEpisode.season, nextEpisode.episode)
    }
    val localizedTitle = nextEpisode.title
        .localizeEpisodeTitle(context)
        .ifBlank { episodeCode }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.55f + 0.25f * rimPhase),
            Color.White.copy(alpha = 0.22f),
            accentColor.copy(alpha = 0.25f + 0.30f * (1f - rimPhase)),
        ),
        start = Offset(0f, 0f),
        end = Offset(900f, 520f)
    )

    Box(
        modifier = Modifier
            .width(312.dp)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(CinemaDeckObsidianTop, CinemaDeckObsidianBottom)
                )
            )
            .drawBehind {
                // Soft ambient cinema glow radiating from top-right telemetry beacon
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (mode.countdownPaused) 0.16f else 0.13f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.14f),
                        radius = size.width * 0.62f
                    ),
                    radius = size.width * 0.62f,
                    center = Offset(size.width * 0.85f, size.height * 0.14f)
                )
            }
            .border(BorderStroke(1.dp, borderBrush), cardShape)
            .focusGroup()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1) COMPACT HERO ARTWORK STAGE (50% smaller Cinema Deck)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(Color(0xFF0A0D14))
            ) {
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkRequest,
                        contentDescription = stringResource(R.string.cd_next_episode_thumbnail),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = kenBurnsScale.value
                                scaleY = kenBurnsScale.value
                            }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.22f),
                                        Color(0xFF0D111C)
                                    )
                                )
                            )
                    )
                }

                // Top readability scrim for pills
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.68f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Seamless bottom cinema vignette melting hero into obsidian deck
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.55f to Color(0xCC0D111B),
                                    1.0f to Color(0xFA0E121D)
                                )
                            )
                        )
                )

                // Top Row: Episode Code / Season Finale / Rating on left, Live Telemetry Beacon on right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CinemaMicroPill(
                            text = episodeCode,
                            textColor = Color.White,
                            containerColor = Color(0xB80B0F19),
                            borderColor = Color.White.copy(alpha = 0.24f)
                        )
                        if (nextEpisode.isSeasonFinale) {
                            CinemaMicroPill(
                                text = stringResource(R.string.next_episode_season_finale),
                                textColor = CinemaDeckGold,
                                containerColor = Color(0xC81E1708),
                                borderColor = CinemaDeckGold.copy(alpha = 0.65f)
                            )
                        } else if (nextEpisode.isNewSeasonPremiere) {
                            CinemaMicroPill(
                                text = stringResource(R.string.next_episode_new_season),
                                textColor = CinemaDeckCyan,
                                containerColor = Color(0xC8081A26),
                                borderColor = CinemaDeckCyan.copy(alpha = 0.55f)
                            )
                        }
                        val rating = nextEpisode.rating
                        if (rating != null && rating > 0.0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xB80B0F19))
                                    .border(
                                        BorderStroke(0.7.dp, CinemaDeckGold.copy(alpha = 0.35f)),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = CinemaDeckGold,
                                    modifier = Modifier.size(8.dp)
                                )
                                Text(
                                    text = "%.1f".format(rating),
                                    color = Color.White,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Live Stream / Pre-Warm Telemetry Beacon
                    val beaconInfo = when {
                        mode.countdownPaused -> Triple(
                            CinemaDeckAmber,
                            stringResource(R.string.next_episode_hold).uppercase(),
                            false
                        )
                        mode.searching -> Triple(
                            themePrimary,
                            stringResource(R.string.next_episode_finding_source).uppercase(),
                            true
                        )
                        isPreWarmReady -> {
                            val qualitySuffix = mode.streamQualityTags.take(2).joinToString(" · ")
                            val label = if (qualitySuffix.isNotEmpty()) {
                                "${stringResource(R.string.next_episode_instant_ready)} · $qualitySuffix"
                            } else {
                                stringResource(R.string.next_episode_instant_ready)
                            }
                            Triple(CinemaDeckEmerald, label, true)
                        }
                        preWarmPercent != null -> Triple(
                            CinemaDeckCyan,
                            stringResource(R.string.next_episode_prebuffering, preWarmPercent),
                            true
                        )
                        mode.streamQualityTags.isNotEmpty() -> Triple(
                            CinemaDeckEmerald,
                            mode.streamQualityTags.joinToString(" · "),
                            false
                        )
                        !mode.sourceName.isNullOrBlank() -> Triple(
                            CinemaDeckEmerald,
                            stringResource(R.string.next_episode_stream_ready),
                            false
                        )
                        else -> null
                    }
                    if (beaconInfo != null) {
                        val (dotColor, label, showBolt) = beaconInfo
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xCC090D16))
                                .border(
                                    BorderStroke(0.75.dp, dotColor.copy(alpha = 0.55f)),
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(4.5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor.copy(alpha = ledPulse))
                            )
                            if (showBolt && isPreWarmReady) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = dotColor,
                                    modifier = Modifier.size(8.5.dp)
                                )
                            }
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Bottom-Left Hero Title + Wall-Clock Finish Time
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = seriesTitle?.takeIf { it.isNotBlank() }?.uppercase()
                                ?: stringResource(R.string.next_episode_up_next),
                            color = accentColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val runtime = nextEpisode.runtimeMinutes
                        if (runtime != null && runtime > 0 && finishTimeText != null) {
                            Text(
                                text = "•",
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 8.sp
                            )
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(8.5.dp)
                            )
                            Text(
                                text = "${runtime}m · ${stringResource(R.string.next_episode_ends_at, finishTimeText)}",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(1.dp))

                    Text(
                        text = localizedTitle,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2) COMPACT SYNOPSIS + TELEMETRY / SEASON PROGRESS STRIP
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                val overview = nextEpisode.overview?.trim()?.takeIf { it.isNotBlank() }
                if (isSpoilerBlurred) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(
                                BorderStroke(0.65.dp, Color.White.copy(alpha = 0.12f)),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = CinemaDeckMutedText,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = stringResource(R.string.next_episode_spoiler_shield),
                            color = CinemaDeckMutedText,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (overview != null) {
                    Text(
                        text = overview,
                        color = CinemaDeckSoftText,
                        fontSize = 9.5.sp,
                        lineHeight = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Status & Season Progress Telemetry Row
                val statusText = when {
                    !isPlayable && !nextEpisode.unairedMessage.isNullOrBlank() -> nextEpisode.unairedMessage
                    mode.countdownPaused -> stringResource(R.string.next_episode_holding_credits)
                    mode.searching -> stringResource(R.string.next_episode_finding_source)
                    !mode.sourceName.isNullOrBlank() && mode.countdownSec != null ->
                        stringResource(R.string.next_episode_playing_via, mode.sourceName, mode.countdownSec)
                    mode.isEndCreditsPrompt && mode.countdownSec != null ->
                        stringResource(R.string.end_credits_next_episode_pill, mode.countdownSec)
                    !mode.sourceName.isNullOrBlank() -> mode.sourceName
                    else -> null
                }
                val totalInSeason = nextEpisode.seasonTotalEpisodes
                val remainingInSeason = nextEpisode.remainingInSeason
                val showSeasonArc = !nextEpisode.isOtherType && totalInSeason != null && totalInSeason >= 2 && remainingInSeason != null

                if (statusText != null || showSeasonArc) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (statusText != null) {
                            Text(
                                text = statusText,
                                color = if (mode.countdownPaused) CinemaDeckAmber else CinemaDeckMutedText,
                                fontSize = 8.5.sp,
                                fontWeight = if (mode.countdownPaused) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        if (showSeasonArc) {
                            val watchedFraction = ((totalInSeason - remainingInSeason + 1).toFloat() / totalInSeason.toFloat())
                                .coerceIn(0.08f, 1f)
                            Row(
                                modifier = Modifier.padding(start = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.next_episode_remaining_in_season,
                                        remainingInSeason,
                                        nextEpisode.season
                                    ),
                                    color = CinemaDeckMutedText,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(watchedFraction)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3) COMPACT INTERACTIVE D-PAD ACTION DOCK
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Primary CTA: Play Now (with live integrated countdown liquid fill + seconds pill)
                if (isPlayable) {
                    CinemaPlayNowButton(
                        countdownSec = mode.countdownSec,
                        countdownProgress = if (mode.countdownSec != null) countdownProgress.value else 0f,
                        countdownPaused = mode.countdownPaused,
                        accentColor = accentColor,
                        onClick = onPlayNext,
                        focusRequester = primaryFocusRequester,
                        modifier = Modifier
                            .weight(1.4f)
                            .focusProperties {
                                leftFocusRequester?.let { left = it }
                                right = if (showHoldButton) holdFocusRequester else stopFocusRequester
                                downFocusRequester?.let { down = it }
                            }
                    )
                }

                // Secondary CTA: Hold / Resume Countdown
                if (showHoldButton) {
                    CinemaDeckActionButton(
                        icon = if (mode.countdownPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        label = stringResource(
                            if (mode.countdownPaused) R.string.next_episode_resume else R.string.next_episode_hold
                        ),
                        highlighted = mode.countdownPaused,
                        highlightColor = CinemaDeckAmber,
                        onClick = onToggleHold,
                        focusRequester = holdFocusRequester,
                        modifier = Modifier
                            .weight(0.95f)
                            .focusProperties {
                                left = primaryFocusRequester
                                right = stopFocusRequester
                                downFocusRequester?.let { down = it }
                            }
                    )
                }

                // Tertiary CTA: Stop / Dismiss
                CinemaDeckActionButton(
                    icon = Icons.Default.Close,
                    label = stringResource(R.string.next_episode_stop),
                    highlighted = false,
                    highlightColor = Color.White,
                    onClick = onDismiss,
                    focusRequester = if (isPlayable) stopFocusRequester else primaryFocusRequester,
                    modifier = Modifier
                        .weight(0.85f)
                        .focusProperties {
                            left = when {
                                showHoldButton -> holdFocusRequester
                                isPlayable -> primaryFocusRequester
                                leftFocusRequester != null -> leftFocusRequester
                                else -> FocusRequester.Default
                            }
                            right = utilityFocusRequester
                            downFocusRequester?.let { down = it }
                        }
                )

                // Utility Icon Button: Spoiler Reveal (if blur enabled) OR Episodes Picker
                CinemaDeckIconButton(
                    icon = when {
                        blurUnwatchedEpisodes && isSpoilerBlurred -> Icons.Default.Visibility
                        blurUnwatchedEpisodes -> Icons.Default.VisibilityOff
                        else -> Icons.AutoMirrored.Filled.List
                    },
                    contentDescription = when {
                        blurUnwatchedEpisodes && isSpoilerBlurred -> stringResource(R.string.next_episode_peek)
                        blurUnwatchedEpisodes -> stringResource(R.string.next_episode_hide_spoilers)
                        else -> stringResource(R.string.next_episode_episodes)
                    },
                    onClick = {
                        if (blurUnwatchedEpisodes) {
                            spoilerRevealed = !spoilerRevealed
                        } else {
                            onOpenEpisodes()
                        }
                    },
                    focusRequester = utilityFocusRequester,
                    modifier = Modifier.focusProperties {
                        left = if (isPlayable) stopFocusRequester else primaryFocusRequester
                        downFocusRequester?.let { down = it }
                    }
                )
            }

            // 4) FULL-WIDTH 60FPS LUMINOUS COUNTDOWN PROGRESS BAR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                when {
                    mode.searching -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val barWidth = size.width * 0.36f
                                    val startX = searchSweep * size.width
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                themePrimary,
                                                Color.White.copy(alpha = 0.9f),
                                                Color.Transparent
                                            ),
                                            startX = startX,
                                            endX = startX + barWidth
                                        )
                                    )
                                }
                        )
                    }
                    mode.countdownSec != null -> {
                        val barFraction = countdownProgress.value.coerceIn(0f, 1f)
                        val barColor = if (mode.countdownPaused) CinemaDeckAmber else accentColor
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barFraction)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            barColor.copy(alpha = 0.68f),
                                            barColor,
                                            Color.White.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                    }
                    else -> {
                        // Subtle resting accent hairline when card is open without an active timer
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            accentColor.copy(alpha = 0.45f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaMicroPill(
    text: String,
    textColor: Color,
    containerColor: Color,
    borderColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .border(BorderStroke(0.7.dp, borderColor), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CinemaPlayNowButton(
    countdownSec: Int?,
    countdownProgress: Float,
    countdownPaused: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(7.dp)
    val baseFill = if (isFocused) Color.White else Color(0xFF1F2738)
    val contentColor = if (isFocused) Color(0xFF0A0D14) else Color.White

    Card(
        onClick = onClick,
        shape = CardDefaults.shape(shape = shape),
        colors = CardDefaults.colors(
            containerColor = baseFill,
            focusedContainerColor = Color.White,
        ),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.55f)),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(1.5.dp, accentColor),
                shape = shape,
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1.03f),
        modifier = modifier
            .height(26.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle liquid countdown progress sweep inside the Play Now button itself
            if (countdownSec != null && countdownProgress > 0f) {
                val sweepColor = if (isFocused) {
                    (if (countdownPaused) CinemaDeckAmber else accentColor).copy(alpha = 0.22f)
                } else {
                    (if (countdownPaused) CinemaDeckAmber else accentColor).copy(alpha = 0.34f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(countdownProgress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(sweepColor)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.end_credits_next_episode_play_now),
                    color = contentColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                if (countdownSec != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isFocused) Color(0x200A0D14)
                                else Color.White.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 3.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${countdownSec}s",
                            color = contentColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaDeckActionButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    highlightColor: Color,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(7.dp)
    val container = when {
        isFocused -> Color.White
        highlighted -> highlightColor.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val contentColor = when {
        isFocused -> Color(0xFF0A0D14)
        highlighted -> highlightColor
        else -> Color.White.copy(alpha = 0.90f)
    }

    Card(
        onClick = onClick,
        shape = CardDefaults.shape(shape = shape),
        colors = CardDefaults.colors(
            containerColor = container,
            focusedContainerColor = Color.White,
        ),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(
                    0.9.dp,
                    if (highlighted) highlightColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f)
                ),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(1.5.dp, NuvioTheme.colors.Primary),
                shape = shape,
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1.03f),
        modifier = modifier
            .height(26.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CinemaDeckIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(7.dp)
    val contentColor = if (isFocused) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.85f)

    Card(
        onClick = onClick,
        shape = CardDefaults.shape(shape = shape),
        colors = CardDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            focusedContainerColor = Color.White,
        ),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.16f)),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(1.5.dp, NuvioTheme.colors.Primary),
                shape = shape,
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f),
        modifier = modifier
            .size(26.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun StillWatchingBody(
    mode: PostPlayMode.StillWatching,
    blurUnwatchedEpisodes: Boolean,
    primaryFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    val exitFocusRequester = remember { FocusRequester() }

    val nextEpisode = mode.nextEpisode
    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (nextEpisode.thumbnail != null) {
            NextEpisodeThumbnail(
                thumbnail = nextEpisode.thumbnail,
                contentDescription = stringResource(R.string.cd_next_episode_thumbnail),
                blurred = blurUnwatchedEpisodes,
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.still_watching_title),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(NuvioTheme.spacing.xxs))
            Text(
                text = nextEpisodeDisplayLabel(nextEpisode),
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
            )
            if (mode.countdownSec != null) {
                Spacer(modifier = Modifier.height(NuvioTheme.spacing.xxs))
                NextEpisodeStatusLine(
                    text = stringResource(R.string.still_watching_countdown, mode.countdownSec),
                )
            }
        }
        Row(
            modifier = Modifier.padding(start = NuvioTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PostPlayPillButton(
                icon = Icons.Default.PlayArrow,
                iconTint = Color.White,
                label = stringResource(R.string.still_watching_continue),
                textColor = Color.White,
                onClick = onContinue,
                focusRequester = primaryFocusRequester,
                modifier = Modifier.focusProperties {
                    right = exitFocusRequester
                    leftFocusRequester?.let { left = it }
                    downFocusRequester?.let { down = it }
                },
            )
            PostPlayPillButton(
                icon = Icons.Default.Close,
                iconTint = Color.White.copy(alpha = 0.65f),
                label = stringResource(R.string.still_watching_exit),
                textColor = Color.White.copy(alpha = 0.72f),
                onClick = onDismiss,
                focusRequester = exitFocusRequester,
                modifier = Modifier.focusProperties {
                    left = primaryFocusRequester
                    downFocusRequester?.let { down = it }
                },
            )
        }
    }
}

@Composable
private fun PostPlayPillButton(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    textColor: Color,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        shape = CardDefaults.shape(shape = CircleShape),
        colors = CardDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White.copy(alpha = 0.15f),
        ),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(NuvioTheme.spacing.hairline, Color.White.copy(alpha = 0.2f)),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = CircleShape,
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1f),
        modifier = modifier.focusRequester(focusRequester),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = textColor,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 3.dp),
            )
        }
    }
}

@Composable
private fun NextEpisodeThumbnail(
    thumbnail: String?,
    contentDescription: String?,
    blurred: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageRequest = remember(context, thumbnail, blurred) {
        ImageRequest.Builder(context)
            .data(thumbnail)
            .crossfade(true)
            .apply {
                if (blurred) transformations(BlurTransformation())
            }
            .build()
    }
    Box(
        modifier = modifier
            .size(width = 72.dp, height = 42.dp)
            .clip(RoundedCornerShape(7.dp)),
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.32f)),
                    ),
                ),
        )
    }
}

@Composable
private fun NextEpisodeStatusLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.78f),
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun nextEpisodeDisplayLabel(nextEpisode: NextEpisodeInfo): String {
    if (nextEpisode.isOtherType) return nextEpisode.title
    val context = LocalContext.current
    val code = stringResource(
        R.string.season_episode_format,
        nextEpisode.season,
        nextEpisode.episode,
    )
    val localizedTitle = nextEpisode.title.localizeEpisodeTitle(context)
    return "$code • $localizedTitle"
}


@Composable
private fun AutopilotBody(
    mode: PostPlayMode.Autopilot,
    blurUnwatchedEpisodes: Boolean,
    primaryFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    onDismiss: () -> Unit,
    onPlay: () -> Unit
) {
    val candidate = mode.candidate
    val isAi = mode.autopilotMode == com.nuvio.tv.core.autopilot.AutopilotMode.AI_CURATED

    // Formatted episode code, e.g. "S01E02", when both season and episode are available.
    val code: String? = if (candidate.season != null && candidate.episode != null) {
        "S%02dE%02d".format(candidate.season, candidate.episode)
    } else {
        null
    }
    val displayTitle = if (code != null) "${candidate.title} • $code" else candidate.title

    val cancelFocusRequester = remember { FocusRequester() }

    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Top section: thumbnail + show info
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            NextEpisodeThumbnail(
                thumbnail = candidate.thumbnail ?: candidate.poster,
                contentDescription = stringResource(R.string.autopilot_badge),
                blurred = blurUnwatchedEpisodes
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                // Badges row: autopilot pill + mode pill.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF00B4D8).copy(alpha = 0.25f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "✈ " + stringResource(R.string.autopilot_badge).uppercase(),
                            color = Color(0xFF90E0EF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isAi) Color(0xFFFFD166).copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.12f)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isAi) {
                                "✨ " + stringResource(R.string.autopilot_ai_badge).uppercase()
                            } else {
                                stringResource(R.string.autopilot_default_badge).uppercase()
                            },
                            color = if (isAi) Color(0xFFFFD166) else Color.White.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = displayTitle,
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold
                )

                if (!candidate.episodeTitle.isNullOrBlank()) {
                    Text(
                        text = candidate.episodeTitle,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!mode.aiRationale.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "✨ " + mode.aiRationale,
                        color = Color(0xFFE0E1DD),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Status line: source search or countdown.
                val statusText = when {
                    mode.searching -> stringResource(R.string.next_episode_finding_source)
                    mode.countdownSec != null -> "Auto-playing in ${mode.countdownSec}s..."
                    else -> null
                }
                if (statusText != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    NextEpisodeStatusLine(text = statusText)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom action buttons row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PostPlayPillButton(
                icon = Icons.Default.PlayArrow,
                iconTint = Color.White,
                label = stringResource(R.string.autopilot_play_now),
                textColor = Color.White,
                onClick = onPlay,
                focusRequester = primaryFocusRequester,
                modifier = Modifier.focusProperties {
                    right = cancelFocusRequester
                    leftFocusRequester?.let { left = it }
                    downFocusRequester?.let { down = it }
                }
            )

            Spacer(modifier = Modifier.width(8.dp))

            PostPlayPillButton(
                icon = Icons.Default.Close,
                iconTint = Color.White.copy(alpha = 0.65f),
                label = stringResource(R.string.action_cancel),
                textColor = Color.White.copy(alpha = 0.72f),
                onClick = onDismiss,
                focusRequester = cancelFocusRequester,
                modifier = Modifier.focusProperties {
                    left = primaryFocusRequester
                    downFocusRequester?.let { down = it }
                }
            )
        }
    }
}

/**
 * Sleek BBC-style ON AIR continuity card shown between episodes while Autopilot
 * announces what was just watched, what's on deck, and what's coming up after.
 */
@Composable
private fun ContinuityAnnouncementCard(
    mode: PostPlayMode.ContinuityAnnouncement,
    primaryFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester?,
    onSkip: () -> Unit,
) {
    val cardShape = RoundedCornerShape(12.dp)
    val infiniteTransition = rememberInfiniteTransition(label = "ContinuityAirPulse")
    val airPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OnAirDot"
    )
    val barWave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BarWave"
    )

    Box(
        modifier = Modifier
            .width(328.dp)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(CinemaDeckObsidianTop, CinemaDeckObsidianBottom)
                )
            )
            .border(BorderStroke(1.dp, CinemaDeckCyan.copy(alpha = 0.55f)), cardShape)
            .focusGroup()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = airPulse))
                    )
                    Text(
                        text = "ON AIR · AUTOPILOT CONTINUITY",
                        color = CinemaDeckCyan,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        maxLines = 1
                    )
                }

                // Subtle live broadcast voice equalizer bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(10.dp)
                ) {
                    val heights = listOf(
                        (4f + 6f * barWave).dp,
                        (10f - 5f * barWave).dp,
                        (5f + 5f * (1f - barWave)).dp,
                        (3f + 7f * barWave).dp
                    )
                    heights.forEach { h ->
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(if (mode.loading) 3.dp else h)
                                .clip(CircleShape)
                                .background(CinemaDeckCyan.copy(alpha = 0.85f))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = mode.script,
                color = Color.White,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Normal
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "ON DECK · ${mode.upNextLabel}",
                        color = CinemaDeckGold,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!mode.comingUpLabel.isNullOrBlank()) {
                        Text(
                            text = "LATER · ${mode.comingUpLabel}",
                            color = CinemaDeckMutedText,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                PostPlayPillButton(
                    icon = Icons.Default.PlayArrow,
                    iconTint = Color.White,
                    label = "Skip",
                    textColor = Color.White,
                    onClick = onSkip,
                    focusRequester = primaryFocusRequester,
                    modifier = Modifier.focusProperties {
                        downFocusRequester?.let { down = it }
                    }
                )
            }
        }
    }
}
