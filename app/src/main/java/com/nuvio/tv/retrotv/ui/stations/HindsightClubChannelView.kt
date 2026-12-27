@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.retrotv.ui.stations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.hindsight.HindsightClubUiState
import com.nuvio.tv.retrotv.hindsight.HindsightConnectionState
import com.nuvio.tv.retrotv.schedule.RetroScheduleEngine
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * CH 45 | DJH | HINDSIGHT AFTER HOURS
 *
 * Mike's bespoke 2005–2015 Fredericton virtual nightclub visual TV station, built on a
 * 1980s/1990s retro-futuristic analog cable aesthetic and powered by Mike's real Eclipse
 * Music player (read-only playlist discovery, explicit opt-in Enter Club session ownership).
 */
@Composable
fun HindsightClubChannelView(
    state: HindsightClubUiState,
    reducedMotion: Boolean = false,
    shouldHoldFocus: Boolean = true,
    onEnterOrLeaveClub: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onCyclePlaylist: () -> Unit,
    onToggleLoungeMode: () -> Unit,
    onToggleHaLighting: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val daypart = remember(nowMs / 60_000L) {
        RetroScheduleEngine.resolveHindsightDaypart(nowMs)
    }

    val primaryColor = Color(daypart.palettePrimaryHex)
    val accentColor = Color(daypart.paletteAccentHex)
    val cobaltAccent = Color(0xFF1D4ED8)
    val crimsonAccent = Color(0xFFE11D48)

    val enterFocus = remember { FocusRequester() }
    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) {
            delay(100L)
            runCatching { enterFocus.requestFocus() }
        }
    }

    val motionEnabled = !reducedMotion && !state.isLoungeMode
    val phase = if (motionEnabled) {
        val inf = rememberInfiniteTransition(label = "hindsightStage")
        val v by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "clubPhase"
        )
        v
    } else {
        0.7f
    }

    val effectivePulse = when {
        reducedMotion -> 0.25f
        state.isLoungeMode -> 0.30f
        state.isPlaying -> (0.45f + state.clubPulse.coerceIn(0f, 1f) * 0.55f)
        else -> (0.28f + abs(sin(phase)) * 0.22f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF06030D), primaryColor, Color(0xFF090412))
                )
            )
    ) {
        // 1. Native 60fps Virtual Nightclub Visual Stage Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.62f

            // Overhead LED matrix grid
            val ledCols = 24
            val ledRows = 4
            val ledW = w / ledCols
            val ledH = (h * 0.14f) / ledRows
            for (r in 0 until ledRows) {
                for (c in 0 until ledCols) {
                    val wave = sin(phase * 2f + c * 0.45f + r * 0.8f) * 0.5f + 0.5f
                    val alpha = (0.08f + wave * 0.26f * effectivePulse).coerceIn(0.05f, 0.45f)
                    val col = when ((c + r) % 3) {
                        0 -> accentColor
                        1 -> cobaltAccent
                        else -> crimsonAccent
                    }
                    drawRect(
                        color = col.copy(alpha = alpha),
                        topLeft = Offset(c * ledW + 3f, r * ledH + 3f),
                        size = Size((ledW - 6f).coerceAtLeast(2f), (ledH - 6f).coerceAtLeast(2f))
                    )
                }
            }

            // Sweeping volumetric club light beams from ceiling truss
            if (!state.isLoungeMode) {
                val beamOrigins = listOf(0.18f, 0.38f, 0.62f, 0.82f)
                beamOrigins.forEachIndexed { idx, ox ->
                    val sweep = sin(phase * (1.1f + idx * 0.18f) + idx * 1.4f) * (w * 0.22f)
                    val topX = w * ox
                    val botX = (topX + sweep).coerceIn(0f, w)
                    val spread = w * (0.07f + effectivePulse * 0.045f)
                    val beamColor = when (idx % 3) {
                        0 -> accentColor
                        1 -> cobaltAccent
                        else -> crimsonAccent
                    }
                    val path = Path().apply {
                        moveTo(topX - 8f, h * 0.06f)
                        lineTo(topX + 8f, h * 0.06f)
                        lineTo(botX + spread, horizonY + h * 0.18f)
                        lineTo(botX - spread, horizonY + h * 0.18f)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                beamColor.copy(alpha = 0.24f * effectivePulse),
                                beamColor.copy(alpha = 0.03f)
                            ),
                            startY = h * 0.06f,
                            endY = horizonY + h * 0.18f
                        )
                    )
                }
            }

            // Central retro-futuristic DJ Booth halo ring
            val center = Offset(w * 0.5f, horizonY - h * 0.12f)
            val baseRadius = minOf(w, h) * (0.17f + effectivePulse * 0.035f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.36f * effectivePulse), Color.Transparent),
                    center = center,
                    radius = baseRadius * 1.65f
                ),
                radius = baseRadius * 1.65f,
                center = center
            )

            // Perspective 1980s/1990s club floor laser grid
            val gridLineColor = accentColor.copy(alpha = 0.22f)
            for (i in 0..8) {
                val t = i / 8f
                val y = horizonY + t * t * (h - horizonY)
                drawLine(gridLineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.4f)
            }
            for (i in -6..6) {
                val topX = w * 0.5f + i * (w * 0.045f)
                val botX = w * 0.5f + i * (w * 0.16f)
                drawLine(gridLineColor, Offset(topX, horizonY), Offset(botX, h), strokeWidth = 1.3f)
            }

            // Dynamic reactive club equalizer bars along the DJ booth riser
            val barCount = 32
            val barSpanW = w * 0.68f
            val startX = (w - barSpanW) / 2f
            val barW = barSpanW / barCount
            for (i in 0 until barCount) {
                val norm = abs(sin(phase * 3f + i * 0.42f) * cos(phase * 1.4f - i * 0.21f))
                val barH = (12f + norm * h * 0.14f * effectivePulse).coerceAtLeast(8f)
                val barColor = if (i % 2 == 0) accentColor else cobaltAccent
                drawRect(
                    color = barColor.copy(alpha = 0.72f),
                    topLeft = Offset(startX + i * barW + 3f, horizonY - barH),
                    size = Size((barW - 6f).coerceAtLeast(3f), barH)
                )
            }

            // Subtle dancing crowd silhouettes along lower stage edge
            val crowdCount = 18
            for (i in 0 until crowdCount) {
                val cx = w * ((i + 0.5f) / crowdCount)
                val bounce = if (motionEnabled) abs(sin(phase * 3.5f + i * 0.9f)) * 10f * effectivePulse else 0f
                val baseY = horizonY + h * 0.11f - bounce
                drawCircle(Color(0xCC090412), radius = 14f, center = Offset(cx, baseY - 26f))
                drawOval(
                    color = Color(0xCC090412),
                    topLeft = Offset(cx - 22f, baseY - 14f),
                    size = Size(44f, 52f)
                )
            }
        }

        // 2. Foreground Broadcast Layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Station Branding + Daypart + Truthful Eclipse Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .background(accentColor, RoundedCornerShape(3.dp))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "CH 45 • DJH",
                                color = Color(0xFF0A0514),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = "FREDERICTON 2005–2015 ARCHIVE SPIRIT",
                            color = Color(0xFFCBD5E1),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "HINDSIGHT AFTER HOURS",
                        style = TextStyle(
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            letterSpacing = 2.sp,
                            shadow = Shadow(accentColor, Offset(2f, 2f), 8f)
                        )
                    )
                    Text(
                        text = "${daypart.title}  •  ${daypart.subtitle}  •  ${daypart.bpmRange}",
                        color = accentColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                // Truthful Eclipse Connection Pill
                val (badgeLabel, badgeColor) = when (state.connectionState) {
                    HindsightConnectionState.PLAYING_OWNED -> "ECLIPSE LIVE • CLUB SESSION" to Color(0xFF10B981)
                    HindsightConnectionState.READY_IDLE -> "ECLIPSE READY • PRESS ENTER CLUB" to Color(0xFF38BDF8)
                    HindsightConnectionState.PLAYING_ELSEWHERE -> "ECLIPSE ACTIVE ELSEWHERE" to Color(0xFFF59E0B)
                    HindsightConnectionState.OFFLINE -> "ECLIPSE OFFLINE • VISUAL STAGE" to Color(0xFFEF4444)
                    HindsightConnectionState.NO_PLAYLISTS -> "ECLIPSE CONNECTED • NO SETS" to Color(0xFFF59E0B)
                    HindsightConnectionState.CHECKING -> "CONNECTING ECLIPSE..." to Color(0xFF94A3B8)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xD80A0716))
                            .border(1.5.dp, badgeColor, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            color = badgeColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                    if (!state.selectedPlaylistName.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "SET: ${state.selectedPlaylistName}",
                            color = Color(0xFFE2E8F0),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Center-bottom Now Playing Booth + Remote Control Deck
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Now Playing Deck Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD60C071A))
                        .border(1.5.dp, accentColor.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Authorized Album Art (or metallic DJH vinyl emblem fallback)
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(primaryColor)
                            .border(1.5.dp, accentColor, RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!state.nowPlayingArtworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = state.nowPlayingArtworkUrl,
                                contentDescription = state.nowPlayingTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "DJH",
                                color = accentColor,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 24.sp
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isPlaying && state.sessionOwned) "ON THE DECKS NOW" else state.statusMessage.uppercase(),
                            color = accentColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = state.nowPlayingTitle ?: "Ready for ${daypart.title}",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.nowPlayingArtist
                                ?: if (state.connectionState == HindsightConnectionState.OFFLINE) {
                                    "Eclipse Music bridge offline — connect in Nuvio Settings to stream your sets"
                                } else {
                                    "Press ENTER CLUB below to start Mike's Eclipse set without disturbing other audio"
                                },
                            color = Color(0xFFCBD5E1),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(8.dp))
                        val progress = if (state.durationMs > 0L) {
                            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(Color(0x33FFFFFF), RoundedCornerShape(3.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .background(accentColor, RoundedCornerShape(3.dp))
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "UP NEXT: ${state.nextUpTitle ?: "Next track from Mike's Eclipse set"}",
                                color = Color(0xFF94A3B8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${state.bpm.toInt()} BPM  •  ${if (state.isLoungeMode) "LOUNGE" else "CLUB"}",
                                color = Color(0xFF7CE7FF),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Remote-Friendly D-pad Club Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HindsightActionChip(
                        label = if (state.sessionOwned) "LEAVE CLUB" else "ENTER CLUB",
                        accent = accentColor,
                        focusRequester = enterFocus,
                        onClick = onEnterOrLeaveClub
                    )
                    if (state.sessionOwned) {
                        HindsightActionChip(
                            label = if (state.isPlaying) "PAUSE" else "PLAY",
                            accent = Color(0xFF38BDF8),
                            onClick = onTogglePlayPause
                        )
                        HindsightActionChip(
                            label = "NEXT TRACK",
                            accent = Color(0xFF38BDF8),
                            onClick = onNextTrack
                        )
                    }
                    if (state.availablePlaylists.size > 1) {
                        HindsightActionChip(
                            label = "SWITCH SET (${state.availablePlaylists.size})",
                            accent = Color(0xFFA78BFA),
                            onClick = onCyclePlaylist
                        )
                    }
                    HindsightActionChip(
                        label = if (state.isLoungeMode) "CLUB VISUALS" else "LOUNGE MODE",
                        accent = Color(0xFF64DFDF),
                        onClick = onToggleLoungeMode
                    )
                    HindsightActionChip(
                        label = "HA LIGHTS: ${if (state.haLightsOptIn) "OPT-IN ON" else "OFF"}",
                        accent = if (state.haLightsOptIn) Color(0xFF10B981) else Color(0xFF94A3B8),
                        onClick = onToggleHaLighting
                    )
                }
            }
        }
    }
}

@Composable
private fun HindsightActionChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val mod = Modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .height(42.dp)

    Card(
        onClick = onClick,
        modifier = mod,
        shape = CardDefaults.shape(RoundedCornerShape(5.dp)),
        colors = CardDefaults.colors(
            containerColor = Color(0xCC120A24),
            focusedContainerColor = accent.copy(alpha = 0.28f)
        ),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, accent.copy(alpha = 0.65f)), shape = RoundedCornerShape(5.dp)),
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = RoundedCornerShape(5.dp))
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
