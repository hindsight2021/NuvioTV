package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.weather.RetroLiveWeather
import com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy
import com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity
import com.nuvio.tv.retrotv.weather.RetroWeatherRundownTurn
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val TwnGold = Color(0xFFFFE047)
private val TwnCyan = Color(0xFF38BDF8)
private val TwnGreen = Color(0xFF39FF14)

private fun wxGlyph(code: String): String {
    val c = code.lowercase(Locale.US)
    return when {
        c.contains("snow") -> "❄️"
        c.contains("lightning") -> "⛈️"
        c.contains("rain") || c.contains("pour") -> "🌧️"
        c.contains("sun") || c.contains("clear") -> "☀️"
        c.contains("partly") -> "⛅"
        c.contains("wind") -> "💨"
        else -> "☁️"
    }
}

private fun windAngleDeg(dir: String): Float = when (dir.uppercase(Locale.US)) {
    "N" -> 180f; "NNE" -> 202f; "NE" -> 225f; "ENE" -> 247f
    "E" -> 270f; "ESE" -> 292f; "SE" -> 315f; "SSE" -> 337f
    "S" -> 0f; "SSW" -> 22f; "SW" -> 45f; "WSW" -> 67f
    "W" -> 90f; "WNW" -> 112f; "NW" -> 135f; "NNW" -> 157f
    else -> 135f
}

/**
 * CH 02: The Weather Network — Live Animated Show hosted by Stormy McDaniels (Scottish Presenter).
 * Features 5 pixel-locked painted studio frames (blink, lip-sync, pointing at the curved radar &
 * Maritimes temperature map wall), smooth studio slide transitions, live ECCC Doppler radar,
 * 24-72h snowfall totals, KCR Weather Brain, Canadian weather news, and continuous broadcast loop!
 */
@Composable
fun LiveWeatherNetworkView(
    weather: RetroLiveWeather?,
    isHostSpeaking: Boolean,
    isHoliday: Boolean,
    getNarrationPositionMs: () -> Long? = { null },
    modifier: Modifier = Modifier
) {
    val data = weather ?: remember { RetroLiveWeather() }
    val latestWeather by rememberUpdatedState(data)
    val latestPos by rememberUpdatedState(getNarrationPositionMs)

    var clock by remember { mutableStateOf("") }
    var activeTurn by remember { mutableStateOf<RetroWeatherRundownTurn?>(null) }
    var inIntro by remember { mutableStateOf(false) }
    var fallbackIdx by remember { mutableIntStateOf(0) }
    var radarFrameIdx by remember { mutableIntStateOf(0) }

    val slides = listOf("current", "radar", "map", "forecast", "news", "indoor")

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("EEE MMM d  •  h:mm:ss a", Locale.US)
        var ticks = 0
        while (true) {
            clock = fmt.format(Date()).uppercase(Locale.US)
            if (ticks % 4 == 0) {
                radarFrameIdx = (radarFrameIdx + 1) % 4
            }
            val rd = latestWeather.rundown
            val posMs = latestPos()
            if (posMs != null && rd.isNotEmpty()) {
                inIntro = posMs < rd.first().startMs
                activeTurn = rd.firstOrNull { posMs >= it.startMs && posMs < it.endMs }
            } else {
                inIntro = false
                activeTurn = null
                if (ticks > 0 && ticks % 40 == 0) {
                    fallbackIdx = (fallbackIdx + 1) % slides.size
                }
            }
            delay(250L)
            ticks++
        }
    }

    val isActivelySpeaking = isHostSpeaking && !inIntro && (activeTurn != null || data.rundown.isEmpty())
    val rawSlide = activeTurn?.slide?.lowercase(Locale.US) ?: slides[fallbackIdx]
    val activeSlide = when (rawSlide) {
        "radar", "map", "forecast", "news", "indoor" -> rawSlide
        else -> "current"
    }
    val isPointing = activeTurn?.action == "point_radar" || activeTurn?.action == "point_map" ||
        activeSlide == "radar" || activeSlide == "map"

    val radarLoopUrls = remember(data.radarFrames, data.radarFrederictonUrl, data.radarGuruUrls) {
        when {
            data.radarFrames.isNotEmpty() -> data.radarFrames
            data.radarGuruUrls.isNotEmpty() -> data.radarGuruUrls
            !data.radarFrederictonUrl.isNullOrBlank() -> listOf(data.radarFrederictonUrl)
            else -> emptyList()
        }
    }
    val activeRadarUrl = radarLoopUrls.getOrNull(radarFrameIdx % radarLoopUrls.size.coerceAtLeast(1))
        ?: data.radarFrederictonUrl

    val o = data.outdoor
    val brain = data.weatherBrain
    val sf = data.snowfallOutlook
    val severity = RetroWeatherAlertPolicy.classifyAlert(brain.ecccAlert, brain.ecccAlertLevel.ifBlank { brain.alertLevel })
    val hasAlert = severity != RetroWeatherAlertSeverity.NONE

    val caption = activeTurn?.text
        ?: if (inIntro) "ATMOSPHERE 24 • THE WEATHER NETWORK LIVE W/ STORMY MCDANIELS..."
        else data.hostSegments.firstOrNull() ?: "Stormy McDaniels tracking live Atlantic radar & Fredericton sensors..."
    val ticker = data.tickerItems.takeIf { it.isNotEmpty() }?.joinToString("   ◆   ")
        ?: "THE WEATHER NETWORK • STORMY MCDANIELS LIVE • FREDERICTON, NB"

    val isFullScreenMapMode = activeSlide == "radar" || activeSlide == "map"

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF021638))) {
        if (isFullScreenMapMode) {
            // LAYER 1: FULL-SCREEN LIVE DOPPLER RADAR OR MARITIMES LIVE TEMPERATURE MAP
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF001433))) {
                if (activeSlide == "radar") {
                    if (!activeRadarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = activeRadarUrl,
                            contentDescription = "Full-Screen Fredericton Live Doppler Radar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Subtle left-side scrim so Stormy pops crisply against bright radar tiles
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color(0x7802102C),
                                    0.38f to Color(0x1402102C),
                                    1f to Color(0x1802102C)
                                )
                            )
                    )
                    // Storm cell tracking vector arrow positioned cleanly to the RIGHT of Stormy's pointing hand!
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 150.dp, bottom = 36.dp)
                            .size(92.dp)
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(Color(0x2A38BDF8), radius = size.minDimension * 0.44f, center = Offset(cx, cy))
                        drawCircle(TwnGold, radius = size.minDimension * 0.44f, center = Offset(cx, cy), style = Stroke(3f))
                        rotate(windAngleDeg(o.windDir), pivot = Offset(cx, cy)) {
                            val arrow = Path().apply {
                                moveTo(cx, cy - 28f)
                                lineTo(cx + 15f, cy - 3f)
                                lineTo(cx + 6f, cy - 3f)
                                lineTo(cx + 6f, cy + 28f)
                                lineTo(cx - 6f, cy + 28f)
                                lineTo(cx - 6f, cy - 3f)
                                lineTo(cx - 15f, cy - 3f)
                                close()
                            }
                            drawPath(arrow, TwnGold)
                        }
                    }
                    // Compact radar telemetry legend pill above the lower-third chyron on the right
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 114.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xDE02102E))
                            .border(1.5.dp, TwnCyan, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "📡 DOPPLER LOOP ${(radarFrameIdx % radarLoopUrls.size.coerceAtLeast(1)) + 1}/${radarLoopUrls.size.coerceAtLeast(1)}  •  CELLS → ${o.windDir} ${o.windKmh.roundToInt()} KM/H  •  24H STORM: ${brain.storm24hPct}%  •  72H SNOW: ${String.format(Locale.US, "%.1f", sf.snow72hCm)} cm",
                            color = TwnGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.5.sp
                        )
                    }
                } else {
                    // FULL-SCREEN MARITIMES LIVE TEMPERATURE MAP shifted right so Stormy points straight at NB/PE/NS!
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.radialGradient(listOf(Color(0xFF0C4A6E), Color(0xFF03224A), Color(0xFF021638))))
                    ) {
                        val bw = maxWidth
                        val bh = maxHeight
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            // Subtle broadcast lat/lon grid
                            for (i in 1..7) {
                                drawLine(Color(0x1E7DD3FC), Offset(w * i / 8f, 0f), Offset(w * i / 8f, h), strokeWidth = 1f)
                            }
                            for (j in 1..5) {
                                drawLine(Color(0x1E7DD3FC), Offset(0f, h * j / 6f), Offset(w, h * j / 6f), strokeWidth = 1f)
                            }
                            val nb = Path().apply {
                                moveTo(w * 0.36f, h * 0.22f); lineTo(w * 0.64f, h * 0.17f)
                                lineTo(w * 0.72f, h * 0.44f); lineTo(w * 0.64f, h * 0.76f)
                                lineTo(w * 0.44f, h * 0.70f); close()
                            }
                            val pe = Path().apply {
                                moveTo(w * 0.75f, h * 0.36f); lineTo(w * 0.93f, h * 0.34f)
                                lineTo(w * 0.95f, h * 0.46f); lineTo(w * 0.77f, h * 0.48f); close()
                            }
                            val ns = Path().apply {
                                moveTo(w * 0.69f, h * 0.54f); lineTo(w * 0.96f, h * 0.60f)
                                lineTo(w * 0.88f, h * 0.86f); lineTo(w * 0.64f, h * 0.78f); close()
                            }
                            drawPath(nb, Color(0x88166534))
                            drawPath(nb, TwnCyan.copy(alpha = 0.75f), style = Stroke(2.5f))
                            drawPath(pe, Color(0x8815803D))
                            drawPath(pe, TwnCyan.copy(alpha = 0.75f), style = Stroke(2.2f))
                            drawPath(ns, Color(0x88166534))
                            drawPath(ns, TwnCyan.copy(alpha = 0.75f), style = Stroke(2.5f))
                        }
                        val cities = data.maritimesTemps.ifEmpty {
                            listOf(com.nuvio.tv.retrotv.weather.RetroMaritimesCityTemp("Fredericton", "NB", o.tempC, o.condition, "cloudy", 32f, 55f))
                        }
                        cities.forEach { c ->
                            val isHome = c.city.equals("Fredericton", ignoreCase = true)
                            val shiftedX = (34f + c.xPct * 0.62f) / 100f
                            val shiftedY = (17f + c.yPct * 0.62f) / 100f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .offset(x = bw * shiftedX - 52.dp, y = bh * shiftedY - 26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isHome) Color(0xF0B91C1C) else Color(0xE8021638))
                                    .border(1.5.dp, if (isHome) TwnGold else TwnCyan, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(c.city.uppercase(Locale.US), color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                Text(
                                    "${wxGlyph(c.conditionCode)} ${c.tempC?.let { "${it.roundToInt()}°C" } ?: "--"}",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }

            // LAYER 2: STANDING CHROMA-KEY STORMY MCDANIELS IN FRONT OF THE FULL-SCREEN MAP, POINTING RIGHT AT IT!
            StandingStormyChromaOverlay(
                isActivelySpeaking = isActivelySpeaking,
                getAudioPositionMs = getNarrationPositionMs,
                lipSyncFrames = data.lipSyncFrames,
                lipSyncFps = data.lipSyncFps,
                lipSyncChoreo = data.lipSyncChoreo,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 78.dp)
                    .offset(x = (-10).dp)
                    .fillMaxHeight(0.84f)
            )

            // Soft bottom gradient for lower-third chyron crispness
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x3602102C),
                            0.22f to Color.Transparent,
                            0.74f to Color.Transparent,
                            1f to Color(0xEE02102C)
                        )
                    )
            )
        } else {
            // Classic Studio Desk Mode (LIVE / 5-DAY / NEWS / HOME)
            AnimatedStudioHostStage(
                host = StudioHostId.STORMY,
                isActivelySpeaking = isActivelySpeaking,
                pose = StudioHostPose.NEUTRAL,
                shiftXPx = 0f,
                vignetteBottomColor = Color(0xEC02102C),
                getAudioPositionMs = getNarrationPositionMs,
                lipSyncFrames = data.lipSyncFrames,
                lipSyncFps = data.lipSyncFps,
                lipSyncChoreo = data.lipSyncChoreo,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Weather Network Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xF00047AB), Color(0xE00066CC), Color(0xCC021638))))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .background(TwnGold, RoundedCornerShape(3.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "THE WEATHER NETWORK",
                            color = Color(0xFF002266),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }
                    Text(
                        text = "STORMY MCDANIELS  •  FREDERICTON, NB",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isPointing) "● AT RADAR WALL" else if (isActivelySpeaking) "● ON AIR" else "● LIVE",
                        color = if (isActivelySpeaking) TwnGreen else TwnCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    Text(
                        text = clock,
                        color = TwnGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Primary Focus ECCC Statement / Watch / Warning Callout
            if (hasAlert) {
                val bg = when (severity) {
                    RetroWeatherAlertSeverity.WARNING -> Color(0xFFDC2626)
                    RetroWeatherAlertSeverity.YELLOW_WARNING -> Color(0xFFFACC15)
                    RetroWeatherAlertSeverity.WATCH -> Color(0xFFEA580C)
                    else -> Color(0xFF334155)
                }
                val txtColor = if (severity == RetroWeatherAlertSeverity.YELLOW_WARNING) Color(0xFF111827) else Color.White
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (severity == RetroWeatherAlertSeverity.YELLOW_WARNING) Color(0xFF713F12) else Color(0xFFFEF08A),
                                RoundedCornerShape(3.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = when (severity) {
                                RetroWeatherAlertSeverity.WARNING -> "🚨 RED WARNING"
                                RetroWeatherAlertSeverity.YELLOW_WARNING -> "⚠️ YELLOW WARNING"
                                RetroWeatherAlertSeverity.WATCH -> "⚠️ WATCH"
                                else -> "❄️ STATEMENT"
                            },
                            color = if (severity == RetroWeatherAlertSeverity.YELLOW_WARNING) Color(0xFFFEF08A) else Color(0xFF111827),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.5.sp
                        )
                    }
                    Text(
                        text = buildString {
                            append(brain.ecccAlertTitle.ifBlank { brain.ecccAlert })
                            if (brain.ecccAlertIssued.isNotBlank()) append("  (Issued ${brain.ecccAlertIssued})")
                        },
                        color = txtColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Middle Stage: Compact Floating Tabs Pill over Full-Screen Map, OR Right-Side Studio Wall for Desk Slides
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (isFullScreenMapMode) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xE000143C))
                            .border(1.5.dp, TwnCyan, RoundedCornerShape(6.dp))
                    ) {
                        listOf("current" to "LIVE", "radar" to "RADAR", "map" to "MAP", "forecast" to "5-DAY", "news" to "NEWS", "indoor" to "HOME").forEach { (key, lbl) ->
                            val sel = activeSlide == key
                            Box(
                                modifier = Modifier
                                    .background(if (sel) TwnGold else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) Color(0xFF001B4D) else Color(0xFFBAE6FD),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }
                } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth(0.54f)
                        .fillMaxHeight(0.86f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xE6031844))
                        .border(2.dp, TwnGold.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                ) {
                    // Board Tabs
                    Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF00143C))) {
                        listOf("current" to "LIVE", "radar" to "RADAR", "map" to "MAP", "forecast" to "5-DAY", "news" to "NEWS", "indoor" to "HOME").forEach { (key, lbl) ->
                            val sel = activeSlide == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (sel) TwnGold else Color.Transparent)
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) Color(0xFF001B4D) else Color(0xFFBAE6FD),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeSlide) {
                            "radar" -> {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("📡 LIVE ECCC DOPPLER RADAR", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    Text("CELLS → ${o.windDir} ${o.windKmh.roundToInt()} KM/H", color = TwnGreen, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF001433))
                                        .border(1.5.dp, TwnCyan, RoundedCornerShape(6.dp))
                                ) {
                                    if (!activeRadarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = activeRadarUrl,
                                            contentDescription = "Fredericton Live Doppler Radar Loop",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .background(Color(0xD0021638), RoundedCornerShape(4.dp))
                                            .border(1.dp, TwnCyan, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "DOPPLER LOOP ${(radarFrameIdx % radarLoopUrls.size.coerceAtLeast(1)) + 1}/${radarLoopUrls.size.coerceAtLeast(1)}",
                                            color = TwnGold,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp
                                        )
                                    }
                                    // Storm cell tracking vector arrow
                                    Canvas(modifier = Modifier.align(Alignment.Center).size(72.dp)) {
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        drawCircle(Color(0x2838BDF8), radius = size.minDimension * 0.42f, center = Offset(cx, cy))
                                        drawCircle(TwnGold, radius = size.minDimension * 0.42f, center = Offset(cx, cy), style = Stroke(2.5f))
                                        rotate(windAngleDeg(o.windDir), pivot = Offset(cx, cy)) {
                                            val arrow = Path().apply {
                                                moveTo(cx, cy - 22f)
                                                lineTo(cx + 12f, cy - 2f)
                                                lineTo(cx + 5f, cy - 2f)
                                                lineTo(cx + 5f, cy + 22f)
                                                lineTo(cx - 5f, cy + 22f)
                                                lineTo(cx - 5f, cy - 2f)
                                                lineTo(cx - 12f, cy - 2f)
                                                close()
                                            }
                                            drawPath(arrow, TwnGold)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "KCR STORM 1H: ${brain.storm1hPct}%  •  24H: ${brain.storm24hPct}%  •  72H SNOW: ${String.format(Locale.US, "%.1f", sf.snow72hCm)} cm",
                                            color = TwnGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }

                            "map" -> {
                                Text("🗺️ MARITIMES LIVE TEMPERATURE MAP", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Brush.radialGradient(listOf(Color(0xFF0C4A6E), Color(0xFF021638))))
                                        .border(1.5.dp, TwnCyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                ) {
                                    val bw = maxWidth
                                    val bh = maxHeight
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val h = size.height
                                        val nb = Path().apply {
                                            moveTo(w * 0.12f, h * 0.24f); lineTo(w * 0.48f, h * 0.18f)
                                            lineTo(w * 0.58f, h * 0.42f); lineTo(w * 0.48f, h * 0.78f)
                                            lineTo(w * 0.22f, h * 0.72f); close()
                                        }
                                        val pe = Path().apply {
                                            moveTo(w * 0.62f, h * 0.38f); lineTo(w * 0.86f, h * 0.36f)
                                            lineTo(w * 0.88f, h * 0.48f); lineTo(w * 0.64f, h * 0.50f); close()
                                        }
                                        val ns = Path().apply {
                                            moveTo(w * 0.56f, h * 0.56f); lineTo(w * 0.92f, h * 0.62f)
                                            lineTo(w * 0.82f, h * 0.92f); lineTo(w * 0.50f, h * 0.82f); close()
                                        }
                                        drawPath(nb, Color(0x77166534))
                                        drawPath(nb, TwnCyan.copy(alpha = 0.6f), style = Stroke(2f))
                                        drawPath(pe, Color(0x7715803D))
                                        drawPath(pe, TwnCyan.copy(alpha = 0.6f), style = Stroke(1.8f))
                                        drawPath(ns, Color(0x77166534))
                                        drawPath(ns, TwnCyan.copy(alpha = 0.6f), style = Stroke(2f))
                                    }
                                    val cities = data.maritimesTemps.ifEmpty {
                                        listOf(com.nuvio.tv.retrotv.weather.RetroMaritimesCityTemp("Fredericton", "NB", o.tempC, o.condition, "cloudy", 32f, 55f))
                                    }
                                    cities.forEach { c ->
                                        val isHome = c.city.equals("Fredericton", ignoreCase = true)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .offset(x = bw * (c.xPct / 100f) - 40.dp, y = bh * (c.yPct / 100f) - 22.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(if (isHome) Color(0xEEB91C1C) else Color(0xE0021638))
                                                .border(1.dp, if (isHome) TwnGold else TwnCyan, RoundedCornerShape(5.dp))
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(c.city.uppercase(Locale.US), color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 8.5.sp)
                                            Text(
                                                "${wxGlyph(c.conditionCode)} ${c.tempC?.let { "${it.roundToInt()}°C" } ?: "--"}",
                                                color = Color.White,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            "forecast" -> {
                                Text("📅 5-DAY ENVIRONMENT CANADA FORECAST", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    data.dailyForecast.take(5).forEach { d ->
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x55000000))
                                                .padding(vertical = 10.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(d.day.take(3), color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                            Text(wxGlyph(d.conditionCode), fontSize = 22.sp)
                                            Text(d.highC?.let { "${it.roundToInt()}°" } ?: "--", color = Color(0xFFFFCC80), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                            Text(d.lowC?.let { "${it.roundToInt()}°" } ?: "--", color = TwnCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("${d.popPct}%", color = Color(0xFF93C5FD), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }

                            "news" -> {
                                Text("📰 CANADIAN WEATHER & STORM NEWS", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                data.weatherNews.take(3).forEach { item ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0x55000000))
                                            .border(1.dp, TwnCyan.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
                                            .padding(8.dp)
                                    ) {
                                        Text(item.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(2.dp))
                                        Text(item.summary, color = Color(0xFFBAE6FD), fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            "indoor" -> {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("🏠 KINGSCLEAR INDOOR CLIMATE", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    Text("${String.format(Locale.US, "%.1f", data.indoor.tempC)}°C • ${data.indoor.humidityPct}% RH", color = TwnGreen, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                                data.indoor.zones.take(4).forEach { z ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0x55000000))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(z.name.uppercase(Locale.US), color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                            Text(z.mode, color = Color(0xFF93C5FD), fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                                        }
                                        Text("${String.format(Locale.US, "%.1f", z.tempC)}°C", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                    }
                                }
                            }

                            else -> {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("ACURITE ATLAS • KINGSCLEAR", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                        Text(
                                            "${String.format(Locale.US, "%.1f", o.tempC)}°C",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 36.sp
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(wxGlyph("cloudy"), fontSize = 22.sp)
                                        Text(o.condition.uppercase(Locale.US), color = TwnGold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                        Text("FEELS LIKE ${o.feelsLikeC.roundToInt()}°C", color = Color(0xFFBAE6FD), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WeatherMiniStat("WIND", "${o.windDir} ${o.windKmh.roundToInt()} km/h", Modifier.weight(1f))
                                    WeatherMiniStat("HUMIDITY", "${o.humidityPct ?: "--"}%", Modifier.weight(1f))
                                    WeatherMiniStat("STORM 24H", "${brain.storm24hPct}%", Modifier.weight(1f))
                                }
                                Spacer(Modifier.weight(1f))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WeatherMiniStat("24H SNOW", "${String.format(Locale.US, "%.1f", sf.snow24hCm)} cm", Modifier.weight(1f))
                                    WeatherMiniStat("48H SNOW", "${String.format(Locale.US, "%.1f", sf.snow48hCm)} cm", Modifier.weight(1f))
                                    WeatherMiniStat("72H SNOW", "${String.format(Locale.US, "%.1f", sf.snow72hCm)} cm", Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                }
            }

            // Stormy McDaniels Lower-Third Chyron
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFF0047AB), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "STORMY MCDANIELS  •  ${activeTurn?.badge ?: "WEATHER STUDIO"}",
                        color = TwnGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .background(Color(0xEB02102E))
                        .border(1.5.dp, TwnCyan, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "“$caption”",
                        color = Color(0xFFE0F2FE),
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom Weather Network Ticker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color(0xFF003087))
                    .border(1.dp, TwnGold),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(TwnGold)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("TWN", color = Color(0xFF001B4D), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                }
                Text(
                    text = "  $ticker   ◆   $ticker  ",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
    }
}

@Composable
private fun WeatherMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0x55000000))
            .border(1.dp, TwnCyan.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Color(0xFF93C5FD), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
        Text(value, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 13.sp)
    }
}
