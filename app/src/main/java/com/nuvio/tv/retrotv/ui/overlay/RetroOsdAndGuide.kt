@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.retrotv.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroStationOverlayMode
import com.nuvio.tv.retrotv.model.RetroTvSettings
import com.nuvio.tv.retrotv.model.ScheduledBroadcastSlot
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine
import com.nuvio.tv.retrotv.schedule.RetroScheduleEngine
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PhosphorGreen = Color(0xFF39FF14)
private val PhosphorGreenDim = Color(0xFF28B30F)
private val OsdBarFill = Color(0xD6080B08)
private val GuideNavy = Color(0xF20A1742)
private val GuideGold = Color(0xFFFFD54F)
private val CharcoalGlass = Color(0xEC101412)

private val OsdShadow = Shadow(color = Color.Black, offset = Offset(3f, 3f), blurRadius = 0f)

private val OsdTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    color = PhosphorGreen,
    shadow = OsdShadow
)

/**
 * Classic 1990s VCR / Sony Trinitron phosphor-green On-Screen Display (OSD).
 */
@Composable
fun RetroPhosphorOsd(
    channel: RetroChannel,
    slot: ScheduledBroadcastSlot?,
    numericBuffer: String,
    visible: Boolean,
    isTuning: Boolean,
    isHoliday: Boolean,
    volumeFraction: Float = 0.7f,
    isMuted: Boolean = false,
    showVolumeBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val clockStr = remember(nowMs / 1000L) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(nowMs))
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Top-right channel / call sign / stereo / clock
        AnimatedVisibility(
            visible = visible || numericBuffer.isNotEmpty() || isTuning,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(top = 26.dp, end = 34.dp)
            ) {
                if (numericBuffer.isNotEmpty()) {
                    Text(
                        text = "CH ${numericBuffer.padEnd(2, '-')}",
                        style = OsdTextStyle.copy(fontSize = 38.sp)
                    )
                } else {
                    Text(
                        text = "CH ${channel.formattedNumber}",
                        style = OsdTextStyle.copy(fontSize = 36.sp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channel.callSign,
                            style = OsdTextStyle.copy(fontSize = 18.sp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .border(1.5.dp, PhosphorGreen)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "STEREO",
                                style = OsdTextStyle.copy(fontSize = 11.sp, shadow = null)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = clockStr,
                        style = OsdTextStyle.copy(fontSize = 17.sp)
                    )
                }
            }
        }

        // Bottom-left classic broadcast chyron
        AnimatedVisibility(
            visible = visible || isTuning,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            BroadcastInfoBar(
                channel = channel,
                slot = slot,
                isTuning = isTuning,
                isHoliday = isHoliday
            )
        }

        // Classic 90s green phosphor VOLUME ||||||||---- bar
        AnimatedVisibility(
            visible = showVolumeBar,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 42.dp)
        ) {
            RetroVolumeOsdBar(
                volumeFraction = volumeFraction,
                isMuted = isMuted
            )
        }
    }
}

@Composable
private fun RetroVolumeOsdBar(
    volumeFraction: Float,
    isMuted: Boolean
) {
    val segments = 16
    val lit = if (isMuted) 0 else (volumeFraction.coerceIn(0f, 1f) * segments).toInt().coerceIn(0, segments)
    Row(
        modifier = Modifier
            .background(OsdBarFill, RoundedCornerShape(3.dp))
            .border(1.5.dp, PhosphorGreenDim, RoundedCornerShape(3.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isMuted) "RETRO MUTE" else "RETRO VOL",
            style = OsdTextStyle.copy(fontSize = 18.sp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until segments) {
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .height(18.dp)
                        .background(
                            if (i < lit) PhosphorGreen else PhosphorGreenDim.copy(alpha = 0.24f)
                        )
                )
            }
        }
        Text(
            text = if (isMuted) "--" else "${(volumeFraction * 100).toInt()}%",
            style = OsdTextStyle.copy(fontSize = 15.sp, color = Color.White, shadow = null)
        )
    }
}

@Composable
private fun BroadcastInfoBar(
    channel: RetroChannel,
    slot: ScheduledBroadcastSlot?,
    isTuning: Boolean,
    isHoliday: Boolean
) {
    Column(
        modifier = Modifier
            .padding(start = 34.dp, bottom = 36.dp)
            .width(520.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(OsdBarFill)
            .border(1.5.dp, PhosphorGreenDim)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = channel.name.uppercase(Locale.US),
                style = OsdTextStyle.copy(fontSize = 19.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (channel.isHoliday) {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .border(1.dp, GuideGold)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (isHoliday) "HOLIDAY SPECIAL" else "HOLIDAY VAULT",
                        style = OsdTextStyle.copy(
                            fontSize = 10.sp,
                            color = GuideGold,
                            shadow = null
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (isTuning) {
            TuningBlinker()
        } else {
            val airingTitle = slot?.clip?.title ?: channel.tagline
            Text(
                text = airingTitle,
                style = OsdTextStyle.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (slot != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val typeLabel = slot.clip.contentType.name.replace('_', ' ')
                    Text(
                        text = "ERA: ${slot.clip.yearTag}  •  $typeLabel  •  ${channel.category.uppercase(Locale.US)}",
                        style = OsdTextStyle.copy(fontSize = 11.sp, color = PhosphorGreenDim, shadow = null)
                    )
                    val remMin = (slot.remainingMs / 60_000L).coerceAtLeast(1L)
                    Text(
                        text = "${remMin}m LEFT",
                        style = OsdTextStyle.copy(fontSize = 11.sp, color = PhosphorGreenDim, shadow = null)
                    )
                }

                Spacer(Modifier.height(6.dp))
                val totalMs = (slot.seekPositionMs + slot.remainingMs).coerceAtLeast(1L)
                val progress = (slot.seekPositionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(PhosphorGreenDim.copy(alpha = 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(PhosphorGreen)
                    )
                }
            }

            val nextTitle = slot?.nextClip?.title
            if (nextTitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "UP NEXT: $nextTitle",
                    style = OsdTextStyle.copy(fontSize = 12.sp, color = Color(0xFFB7F5AD), shadow = null),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TuningBlinker() {
    val transition = rememberInfiniteTransition(label = "tuningBlink")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(320),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tuningAlpha"
    )
    Text(
        text = "LOCKING BROADCAST SIGNAL...",
        style = OsdTextStyle.copy(fontSize = 15.sp, color = PhosphorGreen.copy(alpha = alpha))
    )
}

/**
 * Retro-styled bottom Quick Control Dock opened via OK / DPAD_CENTER.
 */
@Composable
fun RetroQuickBarOverlay(
    visible: Boolean,
    channel: RetroChannel,
    settings: RetroTvSettings,
    isHolidayActive: Boolean,
    mallZoneOverrideIndex: Int? = null,
    isActiveChannelPluto: Boolean = false,
    isShowingPlutoCommercialBreak: Boolean = false,
    onTogglePluto90sCommercials: () -> Unit = {},
    onExitPlutoCommercialBreak: () -> Unit = {},
    onOpenGuide: () -> Unit,
    onSkipClip: () -> Unit,
    onCycleCrtPreset: () -> Unit,
    onToggleAspect: () -> Unit,
    onCycleSeasonMode: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHum: () -> Unit,
    onRecallLastChannel: () -> Unit,
    onCycleTimewarpYear: () -> Unit = {},
    onToggleSickDayFamilyMode: () -> Unit = {},
    onCycleMallZone: () -> Unit = {},
    onCycleSitcomverseTheme: () -> Unit = {},
    onToggleSitcomverseDiscovery: () -> Unit = {},
    onCycleChannelZeroIdentity: () -> Unit = {},
    onToggleReducedMotion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val firstFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(visible) {
        if (visible) {
            delay(50L)
            runCatching { listState.scrollToItem(0) }
            runCatching { firstFocus.requestFocus() }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(150)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CharcoalGlass)
                .border(1.5.dp, PhosphorGreenDim)
                .padding(vertical = 14.dp)
        ) {
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    QuickBarChip(
                        label = "TV Guide",
                        badge = "LEFT",
                        focusRequester = firstFocus,
                        onClick = onOpenGuide
                    )
                }
                item {
                    QuickBarChip(
                        label = "Last CH",
                        badge = "RIGHT",
                        onClick = onRecallLastChannel
                    )
                }
                if (!channel.isFakeChannel) {
                    item {
                        QuickBarChip(
                            label = "Next Program",
                            onClick = onSkipClip
                        )
                    }
                }
                if (isActiveChannelPluto) {
                    if (isShowingPlutoCommercialBreak) {
                        item {
                            QuickBarChip(
                                label = "Return to Show",
                                badge = "LIVE",
                                onClick = onExitPlutoCommercialBreak
                            )
                        }
                    }
                    item {
                        QuickBarChip(
                            label = "90s Ad Breaks: ${if (settings.pluto90sCommercialsEnabled) "ON" else "OFF"}",
                            badge = "PLUTO",
                            onClick = onTogglePluto90sCommercials
                        )
                    }
                }
                when (channel.overlayMode) {
                    RetroStationOverlayMode.TIMEWARP -> item {
                        QuickBarChip(
                            label = "Year: ${settings.timewarpYearOverride?.toString() ?: "Auto Daily"}",
                            badge = "WARP",
                            onClick = onCycleTimewarpYear
                        )
                    }
                    RetroStationOverlayMode.THE_MALL -> item {
                        val zoneName = mallZoneOverrideIndex?.let {
                            RetroScheduleEngine.MALL_ZONES.getOrNull(it)?.name
                        } ?: "Auto Hour"
                        QuickBarChip(
                            label = "Store: $zoneName",
                            badge = "MALL",
                            onClick = onCycleMallZone
                        )
                    }
                    RetroStationOverlayMode.SICK_DAY -> item {
                        QuickBarChip(
                            label = "Family Mode: ${if (settings.sickDayFamilyMode) "ON" else "OFF"}",
                            badge = "SICK",
                            onClick = onToggleSickDayFamilyMode
                        )
                    }
                    RetroStationOverlayMode.SITCOMVERSE -> {
                        item {
                            QuickBarChip(
                                label = "Next Theme",
                                badge = "THEME",
                                onClick = onCycleSitcomverseTheme
                            )
                        }
                        item {
                            QuickBarChip(
                                label = if (settings.sitcomverseDiscoveryMode) "Mode: Discovery" else "Mode: Comfort",
                                onClick = onToggleSitcomverseDiscovery
                            )
                        }
                    }
                    RetroStationOverlayMode.CHANNEL_ZERO -> item {
                        QuickBarChip(
                            label = "Identity: ${settings.channelZeroIdentityOverride?.removePrefix("cz_") ?: "Daily Auto"}",
                            badge = "ZERO",
                            onClick = onCycleChannelZeroIdentity
                        )
                    }
                    else -> Unit
                }
                item {
                    QuickBarChip(
                        label = "Motion: ${if (settings.reducedMotion) "Reduced" else "Full"}",
                        onClick = onToggleReducedMotion
                    )
                }
                item {
                    QuickBarChip(
                        label = "TV: ${settings.crtPreset.displayName}",
                        onClick = onCycleCrtPreset
                    )
                }
                item {
                    QuickBarChip(
                        label = "Aspect: ${settings.aspectMode.displayName}",
                        onClick = onToggleAspect
                    )
                }
                item {
                    QuickBarChip(
                        label = "Lineup: ${settings.seasonMode.displayName}",
                        badge = if (isHolidayActive) "DEC" else "90s",
                        onClick = onCycleSeasonMode
                    )
                }
                item {
                    QuickBarChip(
                        label = "SFX: ${if (settings.soundEffectsEnabled) "ON" else "OFF"}",
                        onClick = onToggleSfx
                    )
                }
                item {
                    QuickBarChip(
                        label = "CRT Hum: ${if (settings.crtHumEnabled) "ON" else "OFF"}",
                        onClick = onToggleHum
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "UP/DN: Flip Channel  •  LEFT: Prevue Guide  •  RIGHT: TV Dials & Guide  •  0-9: Direct Tune  •  BACK: Power Off",
                style = OsdTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = PhosphorGreenDim,
                    shadow = null
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 28.dp)
            )
        }
    }
}

@Composable
private fun QuickBarChip(
    label: String,
    onClick: () -> Unit,
    badge: String? = null,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }
    val mod = Modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .onFocusChanged { focused = it.isFocused }
        .height(44.dp)

    Card(
        onClick = onClick,
        modifier = mod,
        shape = CardDefaults.shape(RoundedCornerShape(4.dp)),
        colors = CardDefaults.colors(
            containerColor = Color(0xFF141C16),
            focusedContainerColor = Color(0xFF1E3A24)
        ),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, PhosphorGreenDim.copy(alpha = 0.7f)), shape = RoundedCornerShape(4.dp)),
            focusedBorder = Border(BorderStroke(2.dp, PhosphorGreen), shape = RoundedCornerShape(4.dp))
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = OsdTextStyle.copy(
                    fontSize = 13.sp,
                    color = if (focused) Color.White else PhosphorGreen,
                    shadow = null
                ),
                maxLines = 1
            )
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .border(1.dp, if (focused) GuideGold else PhosphorGreenDim)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badge,
                        style = OsdTextStyle.copy(
                            fontSize = 10.sp,
                            color = if (focused) GuideGold else PhosphorGreenDim,
                            shadow = null
                        )
                    )
                }
            }
        }
    }
}

/**
 * Slide-out 1990s Prevue Cable Guide overlay (opened via DPAD_LEFT while broadcast continues).
 */
@Composable
fun RetroGuideSlideOverlay(
    visible: Boolean,
    channels: List<RetroChannel>,
    currentChannelNumber: Int,
    isHolidayActive: Boolean,
    deadYoutubeIds: Set<String>,
    onSelectChannel: (RetroChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val currentFocus = remember { FocusRequester() }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(visible) {
        while (visible) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    LaunchedEffect(visible, currentChannelNumber) {
        if (visible) {
            val idx = channels.indexOfFirst { it.number == currentChannelNumber }.coerceAtLeast(0)
            runCatching { listState.scrollToItem(idx) }
            delay(60L)
            runCatching { currentFocus.requestFocus() }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(tween(220)) { -it } + fadeIn(tween(180)),
        exit = slideOutHorizontally(tween(200)) { -it } + fadeOut(tween(160)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(490.dp)
                .background(GuideNavy)
                .border(2.dp, GuideGold)
        ) {
            // Classic gold header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE0A800))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHolidayActive) "PREVUE GUIDE • HOLIDAY DIAL" else "PREVUE GUIDE • 90s CABLE",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
                Text(
                    text = "${channels.size} CH",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(channels, key = { _, ch -> ch.id }) { _, ch ->
                    val isCurrent = ch.number == currentChannelNumber
                    val slot = remember(ch.id, nowMs, deadYoutubeIds) {
                        BroadcastClockEngine.resolveNow(ch, nowMs, deadYoutubeIds)
                    }
                    val cardMod = Modifier
                        .fillMaxWidth()
                        .then(if (isCurrent) Modifier.focusRequester(currentFocus) else Modifier)

                    Card(
                        onClick = { onSelectChannel(ch) },
                        modifier = cardMod,
                        shape = CardDefaults.shape(RoundedCornerShape(4.dp)),
                        colors = CardDefaults.colors(
                            containerColor = when {
                                isCurrent -> Color(0xFF1D4ED8)
                                ch.isHoliday -> Color(0xFF2B1638)
                                else -> Color(0xFF102560)
                            },
                            focusedContainerColor = Color(0xFF2563EB)
                        ),
                        border = CardDefaults.border(
                            border = Border(
                                BorderStroke(1.dp, if (isCurrent) GuideGold else Color(0x4488BBFF)),
                                shape = RoundedCornerShape(4.dp)
                            ),
                            focusedBorder = Border(
                                BorderStroke(2.dp, GuideGold),
                                shape = RoundedCornerShape(4.dp)
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ch.formattedNumber,
                                color = GuideGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                modifier = Modifier.width(36.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .width(66.dp)
                                    .background(Color(ch.accentHex).copy(alpha = 0.28f), RoundedCornerShape(3.dp))
                                    .border(1.dp, Color(ch.accentHex), RoundedCornerShape(3.dp))
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ch.callSign,
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ch.name,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ch.isPpvChannel) {
                                        Box(
                                            modifier = Modifier
                                                .background(Color(0xFFD50000), RoundedCornerShape(3.dp))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "PPV 18+",
                                                color = Color.White,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = slot?.clip?.title ?: ch.tagline,
                                    color = Color(0xFFBFD7FF),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
