@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.nuvio.tv.retrotv.hindsight.HindsightClubUiState
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine
import com.nuvio.tv.retrotv.ui.crt.CrtStaticSnowOverlay
import com.nuvio.tv.retrotv.ui.stations.HindsightClubChannelView
import com.nuvio.tv.retrotv.weather.RetroDepartureLoungeShow
import com.nuvio.tv.retrotv.weather.RetroEclipseTop10Show
import com.nuvio.tv.retrotv.weather.RetroFinanceSnapshot
import com.nuvio.tv.retrotv.weather.RetroKnnBroadcast
import com.nuvio.tv.retrotv.weather.RetroLiveWeather
import com.nuvio.tv.retrotv.weather.RetroMarqueeBroadcast
import com.nuvio.tv.retrotv.weather.RetroReelzFeed
import com.nuvio.tv.retrotv.weather.RetroVacuumStatus
import com.nuvio.tv.retrotv.weather.RetroWarRoomTelemetry
import com.nuvio.tv.retrotv.weather.RetroWeeklyEvents
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural 1990s fake & utility broadcast channels (0 ms instant-lock, zero network).
 */
@Composable
fun FakeChannelView(
    channel: RetroChannel,
    allChannels: List<RetroChannel>,
    isHoliday: Boolean,
    deadYoutubeIds: Set<String>,
    liveWeather: RetroLiveWeather? = null,
    isWeatherHostSpeaking: Boolean = false,
    weeklyEvents: RetroWeeklyEvents? = null,
    financeSnapshot: RetroFinanceSnapshot? = null,
    knnNews: RetroKnnBroadcast? = null,
    marqueeShow: RetroMarqueeBroadcast? = null,
    eclipseTop10Show: RetroEclipseTop10Show? = null,
    departureLoungeShow: RetroDepartureLoungeShow? = null,
    reelzFeed: RetroReelzFeed? = null,
    retroVolume: Float = 0.85f,
    getNarrationPositionMs: () -> Long? = { null },
    vacuumStatus: RetroVacuumStatus? = null,
    vacuumCommandMessage: String? = null,
    onDispatchVacuumCommand: (String, String) -> Unit = { _, _ -> },
    warRoomTelemetry: RetroWarRoomTelemetry? = null,
    warRoomActionMessage: String? = null,
    onExecuteWarRoomAction: (String) -> Unit = {},
    hindsightState: HindsightClubUiState = HindsightClubUiState(),
    reducedMotion: Boolean = false,
    onHindsightEnterOrLeave: () -> Unit = {},
    onHindsightTogglePlayPause: () -> Unit = {},
    onHindsightNextTrack: () -> Unit = {},
    onHindsightCyclePlaylist: () -> Unit = {},
    onHindsightToggleLounge: () -> Unit = {},
    onHindsightToggleHaLights: () -> Unit = {},
    shouldGuideHoldFocus: Boolean = true,
    onSelectChannel: (RetroChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (channel.kind) {
            RetroChannelKind.SMPTE_BARS -> SmpteBarsScreen(channel)
            RetroChannelKind.WEATHER_SCAN -> LiveWeatherNetworkView(
                weather = liveWeather,
                isHostSpeaking = isWeatherHostSpeaking,
                isHoliday = isHoliday,
                getNarrationPositionMs = getNarrationPositionMs,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.KNN_NEWS -> KnnNewsChannelView(
                news = knnNews,
                isHostSpeaking = isWeatherHostSpeaking,
                getNarrationPositionMs = getNarrationPositionMs,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.MARQUEE_TV -> MarqueeChannelView(
                marquee = marqueeShow,
                isHostSpeaking = isWeatherHostSpeaking,
                getNarrationPositionMs = getNarrationPositionMs,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.ECLIPSE_TOP10 -> EclipseTop10ChannelView(
                show = eclipseTop10Show,
                volume = retroVolume,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.DEPARTURE_LOUNGE -> DepartureLoungeChannelView(
                show = departureLoungeShow,
                volume = retroVolume,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.REELZ_TV -> ReelzChannelView(
                feed = reelzFeed,
                volume = retroVolume,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.PREVUE_GUIDE -> KingsclearTvGuideView(
                allChannels = allChannels,
                deadYoutubeIds = deadYoutubeIds,
                onSelectChannel = onSelectChannel,
                shouldHoldFocus = shouldGuideHoldFocus,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.WEEKLY_EVENTS -> WeeklyEventsChannelView(
                events = weeklyEvents,
                isHostSpeaking = isWeatherHostSpeaking,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.FINANCE_90S -> FinanceChannelView(
                finance = financeSnapshot,
                isHostSpeaking = isWeatherHostSpeaking,
                getNarrationPositionMs = getNarrationPositionMs,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.ROBOT_VACUUM -> RobotVacuumChannelView(
                status = vacuumStatus,
                lastCommandMessage = vacuumCommandMessage,
                onDispatchCommand = onDispatchVacuumCommand,
                shouldHoldFocus = shouldGuideHoldFocus,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.ADSB_RADAR -> AdsbRadarChannelView(
                shouldHoldFocus = shouldGuideHoldFocus,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.PEGGY_AI -> PeggyAiChannelView(
                shouldHoldFocus = shouldGuideHoldFocus,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.FITNESS_90S -> Fitness90sChannelView(
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.HINDSIGHT_CLUB -> HindsightClubChannelView(
                state = hindsightState,
                reducedMotion = reducedMotion,
                shouldHoldFocus = shouldGuideHoldFocus,
                onEnterOrLeaveClub = onHindsightEnterOrLeave,
                onTogglePlayPause = onHindsightTogglePlayPause,
                onNextTrack = onHindsightNextTrack,
                onCyclePlaylist = onHindsightCyclePlaylist,
                onToggleLoungeMode = onHindsightToggleLounge,
                onToggleHaLighting = onHindsightToggleHaLights,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.HIDDEN_100 -> HiddenChannel100View(
                telemetry = warRoomTelemetry,
                lastActionMessage = warRoomActionMessage,
                onExecuteAction = onExecuteWarRoomAction,
                shouldHoldFocus = shouldGuideHoldFocus,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.EASTER_EGG -> EasterEggChannelView(
                channelNumber = channel.number,
                modifier = Modifier.fillMaxSize()
            )
            RetroChannelKind.STATIC_SNOW -> StaticSnowScreen(channel)
            RetroChannelKind.SCRAMBLED -> ScrambledCableScreen(channel)
            RetroChannelKind.VCR_BLUE -> VcrBlueScreen()
            RetroChannelKind.YOUTUBE,
            RetroChannelKind.HLS_LIVE -> Unit
        }
    }
}

// ---------------------------------------------------------------------------
// CH 01 — NTSC SMPTE Color Bars & Broadcast Sign-Off
// ---------------------------------------------------------------------------

private val SmpteTopColors = listOf(
    Color(0xFFC0C0C0), Color(0xFFC0C000), Color(0xFF00C0C0),
    Color(0xFF00C000), Color(0xFFC000C0), Color(0xFFC00000), Color(0xFF0000C0)
)

private val SmpteCastellatedColors = listOf(
    Color(0xFF0000C0), Color(0xFF131313), Color(0xFFC000C0),
    Color(0xFF131313), Color(0xFF00C0C0), Color(0xFF131313), Color(0xFFC0C0C0)
)

@Composable
private fun SmpteBarsScreen(channel: RetroChannel) {
    var clock by remember { mutableStateOf(formatClock24()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            clock = formatClock24()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val colW = w / 7f
            val topH = h * 0.67f
            val midH = h * 0.08f
            val bottomH = h - topH - midH

            SmpteTopColors.forEachIndexed { i, c ->
                drawRect(c, Offset(i * colW, 0f), Size(colW + 1f, topH))
            }
            SmpteCastellatedColors.forEachIndexed { i, c ->
                drawRect(c, Offset(i * colW, topH), Size(colW + 1f, midH))
            }
            val bottomY = topH + midH
            val segW = w / 5f
            val plugeW = segW / 3f
            drawRect(Color(0xFF090909), Offset(0f, bottomY), Size(plugeW, bottomH))
            drawRect(Color(0xFF131313), Offset(plugeW, bottomY), Size(plugeW, bottomH))
            drawRect(Color(0xFF1F1F1F), Offset(plugeW * 2f, bottomY), Size(plugeW, bottomH))
            drawRect(Color(0xFF00214C), Offset(segW, bottomY), Size(segW, bottomH))
            drawRect(Color(0xFFEBEBEB), Offset(segW * 2f, bottomY), Size(segW, bottomH))
            drawRect(Color(0xFF32006A), Offset(segW * 3f, bottomY), Size(segW, bottomH))
            val steps = 16
            val rampW = segW / steps
            for (i in 0 until steps) {
                val v = (i * 255 / (steps - 1)).coerceIn(0, 255)
                drawRect(Color(v, v, v), Offset(segW * 4f + i * rampW, bottomY), Size(rampW + 1f, bottomH))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .background(Color(0xE8000000), RoundedCornerShape(4.dp))
                .border(3.dp, Color(0xFF363636), RoundedCornerShape(4.dp))
                .padding(horizontal = 28.dp, vertical = 18.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NUVIO BROADCASTING SYSTEM",
                    color = Color(0xFFFFE000),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "CHANNEL ${channel.formattedNumber} • OFF-AIR TEST PATTERN",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = clock,
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    letterSpacing = 4.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "NTSC 525-LINE • 1 kHz AUDIO REFERENCE",
                    color = Color(0xFFB4B4B4),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// CH 02 — WeatherScan '94 (Local on the 8s)
// ---------------------------------------------------------------------------

@Composable
private fun WeatherScanScreen(isHoliday: Boolean) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf(formatClock12()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            clock = formatClock12()
        }
    }
    LaunchedEffect(isHoliday) {
        while (true) {
            delay(7000L)
            pageIndex = (pageIndex + 1) % (if (isHoliday) 3 else 2)
        }
    }

    val infinite = rememberInfiniteTransition(label = "weatherScan")
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarSweep"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF001455), Color(0xFF002EA8), Color(0xFF001455))
                )
            )
    ) {
        // Classic 90s gold beveled header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFFFFE57F), Color(0xFFCCA000))))
                .border(2.dp, Color(0xFF5C4200))
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isHoliday) "WINTER WEATHERSCAN '94" else "WEATHERSCAN '94",
                color = Color(0xFF141414),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                letterSpacing = 2.sp
            )
            Text(
                text = "LOCAL ON THE 8s  •  $clock",
                color = Color(0xFF1A1A1A),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Forecast data card
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .background(Color(0xCC000836), RoundedCornerShape(6.dp))
                    .border(2.dp, Color(0xFF6699FF), RoundedCornerShape(6.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                val (heading, lines) = when (pageIndex) {
                    0 -> if (isHoliday) {
                        "CURRENT CONDITIONS" to listOf(
                            "TEMP:      28°F  (-2°C)   LIGHT SNOW",
                            "WINDCHILL: 19°F           NW 11 MPH",
                            "HUMIDITY:  78%            DEWPT: 22°F",
                            "PRESSURE:  30.18 IN       STEADY",
                            "VISIBILITY: 2.5 MI        FLURRIES"
                        )
                    } else {
                        "CURRENT CONDITIONS" to listOf(
                            "TEMP:      68°F  (20°C)   PARTLY CLOUDY",
                            "FEELS LIKE: 67°F          SW 7 MPH",
                            "HUMIDITY:  54%            DEWPT: 51°F",
                            "PRESSURE:  30.06 IN       RISING",
                            "VISIBILITY: 10.0 MI       CLEAR"
                        )
                    }
                    1 -> "36-HOUR REGIONAL OUTLOOK" to listOf(
                        if (isHoliday) "TONIGHT:  SNOW SHOWERS  LOW 21°F" else "TONIGHT:  CLEAR SKIES   LOW 56°F",
                        if (isHoliday) "TOMORROW: BRISK & SUNNY HI  31°F" else "TOMORROW: WARM BREEZE   HI  74°F",
                        if (isHoliday) "TOM NITE: FROSTY CLEAR  LOW 18°F" else "TOM NITE: MILD EVENING  LOW 59°F",
                        "ADVISORY: COZY TV VIEWING ADVISED"
                    )
                    else -> "NORTH POLE & SLEIGH RADAR" to listOf(
                        "STATUS:   ALL REINDEER SYSTEMS GO",
                        "ALTITUDE: 32,000 FT • MACH 4.2",
                        "ROUTE:    COAST-TO-COAST CHIMNEY RUN",
                        "CH 04–08: 24/7 RETRO CHRISTMAS ON AIR",
                        "REMINDER: LEAVE COOKIES BY THE CRT"
                    )
                }

                Column {
                    Text(
                        text = heading,
                        color = Color(0xFFFFE000),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    lines.forEach { line ->
                        Text(
                            text = line,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "NUVIO CABLE WEATHER • PAGE ${pageIndex + 1} OF ${if (isHoliday) 3 else 2}",
                    color = Color(0xFF8AB4FF),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }

            // Animated Doppler Radar + Holiday Snowfall
            Box(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight()
                    .background(Color(0xFF00102A), RoundedCornerShape(6.dp))
                    .border(2.dp, Color(0xFF6699FF), RoundedCornerShape(6.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val radius = minOf(w, h) * 0.43f

                    val gridColor = Color(0x3888CCFF)
                    for (i in 1..4) {
                        drawCircle(gridColor, radius * i / 4f, Offset(cx, cy), style = Stroke(1.2f))
                    }
                    drawLine(gridColor, Offset(cx - radius, cy), Offset(cx + radius, cy), 1.2f)
                    drawLine(gridColor, Offset(cx, cy - radius), Offset(cx, cy + radius), 1.2f)

                    val blobs = listOf(
                        Triple(0.32f, 0.38f, 0.22f) to Color(0x9900CC44),
                        Triple(0.58f, 0.52f, 0.24f) to Color(0x99FFCC00),
                        Triple(0.50f, 0.34f, 0.14f) to Color(0xAAFF3300),
                        Triple(0.68f, 0.68f, 0.17f) to Color(0x9900CC44)
                    )
                    blobs.forEach { (pos, col) ->
                        drawCircle(
                            color = col,
                            radius = radius * pos.third,
                            center = Offset(
                                cx + (pos.first - 0.5f) * radius * 1.45f,
                                cy + (pos.second - 0.5f) * radius * 1.45f
                            )
                        )
                    }

                    val rad = sweepAngle * PI.toFloat() / 180f
                    val trail = Path().apply {
                        moveTo(cx, cy)
                        for (i in 0..20) {
                            val a = rad - (i / 20f) * (PI.toFloat() / 3.2f)
                            lineTo(cx + cos(a) * radius, cy + sin(a) * radius)
                        }
                        close()
                    }
                    drawPath(trail, Color(0x3800FF66))
                    drawLine(
                        color = Color(0xDD00FF66),
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(rad) * radius, cy + sin(rad) * radius),
                        strokeWidth = 3f
                    )

                    if (isHoliday) {
                        val rnd = Random(1994)
                        repeat(48) {
                            val fx = rnd.nextFloat() * w
                            val fy = (rnd.nextFloat() * h + sweepAngle * 1.8f) % h
                            drawCircle(Color.White.copy(alpha = 0.85f), 2.2f, Offset(fx, fy))
                        }
                    }
                }
                Text(
                    text = "DOPPLER 2000",
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }
        }

        // Classic scrolling yellow marquee ticker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(Color(0xFFFFD600))
                .border(2.dp, Color.Black),
            contentAlignment = Alignment.CenterStart
        ) {
            val ticker = if (isHoliday) {
                "*** WINTER WEATHERSCAN '94 ***  HEAVY NOSTALGIA MOVING IN FROM THE NORTH POLE  ***  " +
                    "TUNE CH 04–08 FOR 24/7 RETRO CHRISTMAS SPECIALS, VINTAGE TOY ADS & WPIX YULE LOG  ***  " +
                    "PRESS UP/DOWN TO SURF CHANNELS  ***   "
            } else {
                "*** LOCAL ON THE 8s ***  MILD 1994 TEMPERATURES ACROSS THE TRI-STATE AREA  ***  " +
                    "TUNE CH 03 FOR PREVUE TV GUIDE  •  CH 04–16 FOR CLASSIC 90s BROADCASTS  ***  " +
                    "PRESS LEFT ANYTIME FOR QUICK GUIDE  ***   "
            }
            Text(
                text = ticker,
                color = Color.Black,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(iterations = Int.MAX_VALUE, velocity = 58.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// CH 03 — Interactive 1990s Prevue TV Guide Channel
// ---------------------------------------------------------------------------

@Composable
private fun PrevueGuideScreen(
    allChannels: List<RetroChannel>,
    isHoliday: Boolean,
    deadYoutubeIds: Set<String>,
    onSelectChannel: (RetroChannel) -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var focusedChannel by remember(allChannels) {
        mutableStateOf(allChannels.firstOrNull { it.number >= 4 } ?: allChannels.firstOrNull())
    }
    val firstItemFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
        while (true) {
            delay(5000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1438))
    ) {
        // Top 36%: Classic Prevue Promo Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.36f)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF1A0E4A), Color(0xFF0E2A6E), Color(0xFF141840))
                    )
                )
                .border(2.dp, Color(0xFFFFD54F))
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFF9800), RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "PREVUE GUIDE",
                            color = Color.Black,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (isHoliday) "DECEMBER HOLIDAY LINEUP" else "CLASSIC 90s CABLE DIAL",
                        color = if (isHoliday) Color(0xFFFF6E6E) else Color(0xFF7CE7FF),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                val preview = focusedChannel
                if (preview != null) {
                    val slot = BroadcastClockEngine.resolveNow(preview, nowMs, deadYoutubeIds)
                    Text(
                        text = "CH ${preview.formattedNumber} ${preview.callSign} — ${preview.name}",
                        color = Color(0xFFFFE066),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ON AIR: ${slot?.clip?.title ?: preview.tagline}",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (slot?.nextClip != null) {
                        Text(
                            text = "UP NEXT: ${slot.nextClip.title}",
                            color = Color(0xFFB3C7FF),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatClock12(),
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp
                )
                Text(
                    text = "PRESS OK TO TUNE",
                    color = Color(0xFFFFD54F),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        }

        // Grid Column Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1E3A8A))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text("CH", color = Color(0xFFFFE066), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(54.dp))
            Text("STATION", color = Color(0xFFFFE066), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(110.dp))
            Text("NOW AIRING", color = Color(0xFFFFE066), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
        }

        // Bottom 64%: Scrollable Blue-Grid Channel Listings
        LazyColumn(
            modifier = Modifier
                .weight(0.64f)
                .fillMaxWidth()
                .background(Color(0xFF0A1D56)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(allChannels, key = { _, ch -> ch.id }) { idx, ch ->
                val slot = BroadcastClockEngine.resolveNow(ch, nowMs, deadYoutubeIds)
                val rowMod = if (idx == 0) {
                    Modifier.fillMaxWidth().focusRequester(firstItemFocus)
                } else {
                    Modifier.fillMaxWidth()
                }
                Card(
                    onClick = { onSelectChannel(ch) },
                    modifier = rowMod.onFocusChanged { if (it.isFocused) focusedChannel = ch },
                    colors = CardDefaults.colors(
                        containerColor = if (ch.isHoliday) Color(0xFF281842) else Color(0xFF102A71),
                        focusedContainerColor = Color(0xFF1E4AD4)
                    ),
                    border = CardDefaults.border(
                        focusedBorder = Border(
                            border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFFFFE066)),
                            shape = RoundedCornerShape(4.dp)
                        )
                    ),
                    shape = CardDefaults.shape(RoundedCornerShape(4.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ch.formattedNumber,
                            color = Color(0xFFFFE066),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            modifier = Modifier.width(46.dp)
                        )
                        Text(
                            text = ch.callSign,
                            color = Color(ch.accentHex),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.width(106.dp)
                        )
                        Text(
                            text = slot?.clip?.title ?: ch.tagline,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// CH 13 & CH 68 — UHF Dead Air Static Snow
// ---------------------------------------------------------------------------

@Composable
private fun StaticSnowScreen(channel: RetroChannel) {
    Box(modifier = Modifier.fillMaxSize()) {
        CrtStaticSnowOverlay(
            intensity = 1f,
            showVSyncRoll = true,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NO SIGNAL • UHF CH ${channel.formattedNumber}",
                style = TextStyle(
                    color = Color(0xFF39FF14).copy(alpha = 0.72f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    shadow = Shadow(Color.Black, Offset(3f, 3f), 0f)
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ADJUST ANTENNA OR CHANGE CHANNEL",
                style = TextStyle(
                    color = Color.White.copy(alpha = 0.60f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                )
            )
        }
    }
}

// ---------------------------------------------------------------------------
// CH 37 — Scrambled 1990s Premium Cable Gag
// ---------------------------------------------------------------------------

@Composable
private fun ScrambledCableScreen(channel: RetroChannel) {
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 33_000_000L) {
                    last = now
                    frame = (frame + 1) and 0x7FFFFFFF
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val bands = 42
            val bandH = h / bands
            val palette = listOf(
                Color(0xFFFF00AA), Color(0xFF00E5FF), Color(0xFFFFEA00),
                Color(0xFF76FF03), Color(0xFFFF3D00), Color(0xFF651FFF)
            )
            for (i in 0 until bands) {
                val shift = sin((i * 0.45f) + frame * 0.42f) * w * 0.35f
                val color = palette[(i + frame / 2) % palette.size].copy(alpha = 0.72f)
                drawRect(
                    color = color,
                    topLeft = Offset(shift - w * 0.25f, i * bandH),
                    size = Size(w * 1.5f, bandH + 1f)
                )
                // Inverted sync tear bars
                if ((i + frame) % 7 == 0) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.65f),
                        topLeft = Offset(0f, i * bandH),
                        size = Size(w, bandH * 0.55f)
                    )
                }
            }
        }

        CrtStaticSnowOverlay(
            intensity = 0.32f,
            showVSyncRoll = true,
            modifier = Modifier.fillMaxSize()
        )

        if ((frame / 14) % 2 == 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xD88B0000), RoundedCornerShape(4.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(4.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "CHANNEL ${channel.formattedNumber} SCRAMBLED",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                    Text(
                        text = "CALL 1-800-555-NUVO TO ORDER PREMIUM CABLE",
                        color = Color(0xFFFFEB3B),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// CH 99 — Classic Cobalt-Blue VCR VIDEO 1 Input
// ---------------------------------------------------------------------------

@Composable
private fun VcrBlueScreen() {
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            seconds++
        }
    }

    val hh = seconds / 3600
    val mm = (seconds % 3600) / 60
    val ss = seconds % 60
    val counter = String.format(Locale.US, "%d:%02d:%02d", hh, mm, ss)
    val shadow = Shadow(Color.Black, Offset(3f, 3f), 0f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF001FB8))
            .padding(36.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(
                text = "VIDEO 1",
                style = TextStyle(
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    shadow = shadow
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "SP",
                style = TextStyle(
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    shadow = shadow
                )
            )
        }

        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = if (seconds % 2 == 0) "PLAY  ▶" else "PLAY   ",
                style = TextStyle(
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    shadow = shadow
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = counter,
                style = TextStyle(
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    shadow = shadow
                )
            )
        }

        Text(
            text = "HI-FI STEREO  •  NO CASSETTE",
            style = TextStyle(
                color = Color.White.copy(alpha = 0.88f),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                shadow = shadow
            ),
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

private fun formatClock24(): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

private fun formatClock12(): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date())
