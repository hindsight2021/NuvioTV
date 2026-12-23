package com.nuvio.tv.retrotv.ui.fake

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.weather.RetroLiveWeather
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val TwnNavyTop = Color(0xFF00247D)
private val TwnNavyMid = Color(0xFF0047B3)
private val TwnNavyBottom = Color(0xFF00164F)
private val TwnCardBg = Color(0xCC031446)
private val TwnBorder = Color(0xFF38BDF8)
private val TwnGold = Color(0xFFFFD54F)
private val TwnCyan = Color(0xFF00E5FF)
private val TwnGreen = Color(0xFF39FF14)

/**
 * CH 02: Authentic 1990s Canadian "The Weather Network" (TWN '94) Live Broadcast.
 * Powered in real time by Home Assistant (AcuRite Atlas backyard station, Environment Canada
 * Fredericton forecast, KCR Weather Brain ML storm risk, Indoor multi-zone climate, live
 * Environment Canada Doppler radar GIF, and Canadian meteorologist voicecast).
 */
@Composable
fun LiveWeatherNetworkView(
    weather: RetroLiveWeather?,
    isHostSpeaking: Boolean,
    isHoliday: Boolean,
    modifier: Modifier = Modifier
) {
    val data = weather ?: remember { RetroLiveWeather() }
    var slideIndex by remember { mutableIntStateOf(0) }
    var segmentIndex by remember { mutableIntStateOf(0) }
    var tickerIndex by remember { mutableIntStateOf(0) }
    var radarSweepDeg by remember { mutableFloatStateOf(0f) }
    var vuTick by remember { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf("") }
    var radarLoadFailed by remember { mutableStateOf(false) }
    // Reset radar failure state whenever the radar URL changes so a recovered feed re-renders.
    val radarUrlKey = data.radarFrederictonUrl
    LaunchedEffect(radarUrlKey) {
        radarLoadFailed = false
    }

    // Rotate 5 clean 1997 Pelmorex TWN broadcast slides every 11 seconds (starting on HUGE Radar & Current!)
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("EEE MMM d  h:mm:ss a", Locale.US)
        var seconds = 0
        while (true) {
            clock = fmt.format(Date()).uppercase(Locale.US)
            if (seconds > 0 && seconds % 11 == 0) {
                slideIndex = (slideIndex + 1) % 5
            }
            if (seconds > 0 && seconds % 9 == 0 && data.hostSegments.isNotEmpty()) {
                segmentIndex = (segmentIndex + 1) % data.hostSegments.size
            }
            if (seconds > 0 && seconds % 6 == 0 && data.tickerItems.isNotEmpty()) {
                tickerIndex = (tickerIndex + 1) % data.tickerItems.size
            }
            delay(1000L)
            seconds++
        }
    }

    // Smooth radar sweep & host audio VU animation (~20fps)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 50_000_000L) {
                    last = now
                    radarSweepDeg = (radarSweepDeg + 3.2f) % 360f
                    vuTick = (vuTick + 1) and 0x7FFFFFFF
                }
            }
        }
    }

    Column(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(Color(0xFF001D66), Color(0xFF003B99), Color(0xFF001440)))
        )
    ) {
        // 1. Authentic 1997 Pelmorex Canadian "The Weather Network" Broadcast Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF002673), Color(0xFF0047B3), Color(0xFF002673))
                    )
                )
                .border(1.5.dp, TwnGold)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Custom 1997 Pelmorex TWN Sun/Cloud Globe Vector Logo
                Canvas(modifier = Modifier.size(34.dp)) {
                    val w = size.width
                    val h = size.height
                    // Deep blue broadcast disc
                    drawCircle(Color(0xFF001A57), radius = w * 0.48f, center = Offset(w * 0.5f, h * 0.5f))
                    drawCircle(TwnGold, radius = w * 0.48f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(2.5f))
                    // Golden sun behind cloud
                    drawCircle(Color(0xFFFFD54F), radius = w * 0.22f, center = Offset(w * 0.62f, h * 0.36f))
                    // Crisp white 90s weather cloud
                    drawCircle(Color.White, radius = w * 0.17f, center = Offset(w * 0.36f, h * 0.56f))
                    drawCircle(Color.White, radius = w * 0.20f, center = Offset(w * 0.54f, h * 0.54f))
                    drawCircle(Color.White, radius = w * 0.15f, center = Offset(w * 0.70f, h * 0.58f))
                    drawRect(Color.White, topLeft = Offset(w * 0.34f, h * 0.56f), size = Size(w * 0.38f, h * 0.16f))
                }

                Column {
                    Text(
                        text = "THE WEATHER NETWORK",
                        color = TwnGold,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = if (data.live) {
                            if (isHoliday) "FREDERICTON & KINGSCLEAR, NB • WINTER EDITION" else "FREDERICTON & KINGSCLEAR, NB • LOCAL ON THE 8s"
                        } else {
                            "CANADIAN LOCAL FORECAST • 24/7 CABLE"
                        },
                        color = Color(0xFFBAE6FD),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live ON AIR indicator
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (data.live) Color(0xFFB71C1C) else Color(0xFF37474F))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (vuTick % 16 < 10) Color(0xFFFF5252) else Color(0x55FF5252))
                    )
                    Text(
                        text = if (data.live) "LIVE" else "STANDBY",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }

                Text(
                    text = clock,
                    color = TwnGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }
        }

        // 1B. PRIMARY FOCUS: Active Environment Canada nb12 Statement / Watch / Warning Callout
        val ecccSeverity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.classifyAlert(
            data.weatherBrain.ecccAlert,
            data.weatherBrain.alertLevel
        )
        if (ecccSeverity != com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE) {
            val alertBg = when (ecccSeverity) {
                com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WARNING -> listOf(Color(0xFF7F1D1D), Color(0xFFDC2626), Color(0xFF991B1B))
                com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WATCH -> listOf(Color(0xFF9A3412), Color(0xFFEA580C), Color(0xFF9A3412))
                else -> listOf(Color(0xFF78350F), Color(0xFFD97706), Color(0xFF92400E))
            }
            val alertTag = com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.bannerPrefix(ecccSeverity)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(alertBg))
                    .border(1.5.dp, TwnGold)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TwnGold)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = alertTag,
                        color = Color(0xFF111827),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
                Text(
                    text = data.weatherBrain.ecccAlert,
                    color = Color.White,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Slide Indicator Bar (5 Full-Screen 1997 Broadcast Segments)
        val slideTitles = listOf("DOPPLER RADAR", "CURRENT CONDITIONS", "5-DAY FORECAST", "24-72H SNOW & STORM", "INDOOR CLIMATE")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xCC000E33))
                .padding(horizontal = 14.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            slideTitles.forEachIndexed { idx, label ->
                val active = idx == slideIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (active) TwnGold else Color(0x28FFFFFF))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) Color(0xFF001447) else Color(0xFFB3D1FF),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "PELMOREX '97",
                color = TwnCyan,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }

        // 3. Main Broadcast Studio Area: FULL-SCREEN HUGE RADAR on Slide 0, or Clean Data + Host on Slides 1-4
        if (slideIndex == 0) {
            // HUGE 75%-SCREEN LIVE FREDERICTON DOPPLER RADAR SLIDE!
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(3f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF000C24))
                        .border(2.dp, TwnGold, RoundedCornerShape(6.dp))
                ) {
                    val radarUrl = data.radarFrederictonUrl
                    if (!radarUrl.isNullOrBlank() && !radarLoadFailed) {
                        AsyncImage(
                            model = radarUrl,
                            contentDescription = "Fredericton Live Doppler Radar",
                            contentScale = ContentScale.Crop,
                            onError = { radarLoadFailed = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Crisp 1997 CRT Doppler Range Rings & Sweep Overlay
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val cy = h / 2f
                        val r = minOf(w, h) * 0.45f
                        val gridAlpha = if (!radarUrl.isNullOrBlank() && !radarLoadFailed) 0.28f else 0.48f
                        val gridColor = TwnGreen.copy(alpha = gridAlpha)
                        for (i in 1..4) {
                            drawCircle(gridColor, r * i / 4f, Offset(cx, cy), style = Stroke(1.5f))
                        }
                        drawLine(gridColor, Offset(cx - r, cy), Offset(cx + r, cy), 1.5f)
                        drawLine(gridColor, Offset(cx, cy - r), Offset(cx, cy + r), 1.5f)

                        val rad = radarSweepDeg * (PI / 180.0)
                        drawLine(
                            color = TwnGreen.copy(alpha = 0.75f),
                            start = Offset(cx, cy),
                            end = Offset(cx + (cos(rad) * r).toFloat(), cy + (sin(rad) * r).toFloat()),
                            strokeWidth = 2.5f
                        )
                        drawCircle(TwnGold, 4.5f, Offset(cx, cy))
                    }

                    // Top-Left Radar Badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xDD001233))
                            .border(1.dp, TwnGreen, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ENVIRONMENT CANADA DOPPLER • FREDERICTON (CASCM)",
                            color = TwnGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }

                    // Bottom-Left Precipitation Intensity Legend
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xDD001233))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PRECIP:", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                        listOf(
                            Color(0xFF38BDF8) to "LIGHT",
                            Color(0xFF22C55E) to "MOD",
                            Color(0xFFFACC15) to "HEAVY",
                            Color(0xFFEF4444) to "STORM"
                        ).forEach { (col, lbl) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.size(8.dp).background(col))
                                Text(lbl, color = Color(0xFFE2E8F0), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                            }
                        }
                    }
                }

                // Right 25% Live Conditions Summary Strip beside Radar
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(TwnCardBg)
                        .border(1.5.dp, TwnBorder, RoundedCornerShape(6.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("RIGHT NOW", color = TwnCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        Text(
                            text = "${data.outdoor.tempC?.let { "%.0f".format(it) } ?: "--"}°C",
                            color = TwnGold,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 44.sp
                        )
                        Text(
                            text = data.outdoor.condition.uppercase(Locale.US),
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 2
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("FEELS: ${data.outdoor.feelsLikeC?.let { "%.0f°C".format(it) } ?: "--"}", color = Color(0xFFE0F2FE), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("WIND: ${data.outdoor.windKmh?.let { "%.0f km/h".format(it) } ?: "--"} ${data.outdoor.windDir}", color = Color(0xFFE0F2FE), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("HUMIDITY: ${data.outdoor.humidityPct ?: "--"}%", color = Color(0xFFE0F2FE), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("PRESSURE: ${data.outdoor.pressureHpa?.let { "${it.toInt()} hPa" } ?: "--"}", color = TwnGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Text(
                        text = data.hostSegments.getOrElse(segmentIndex) { data.hostName }.take(95),
                        color = Color(0xFFBAE6FD),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            // Slides 1..4: Clean 1997 TWN Data Layout + Host Desk
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT PANEL: Rotating Live Data Slides (66%)
                Box(
                    modifier = Modifier
                        .weight(1.9f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(TwnCardBg)
                        .border(1.5.dp, TwnBorder, RoundedCornerShape(6.dp))
                        .padding(14.dp)
                ) {
                    when (slideIndex) {
                        1 -> CurrentConditionsSlide(data = data)
                        2 -> FiveDayForecastSlide(data = data)
                        3 -> WeatherBrainSlide(data = data)
                        else -> IndoorClimateSlide(data = data)
                    }
                }

                // RIGHT PANEL: Live Environment Canada Radar + Canadian Host Desk (34%)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top: LIVE DOPPLER RADAR
                    Box(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF000D24))
                            .border(1.5.dp, TwnBorder, RoundedCornerShape(6.dp))
                    ) {
                        val radarUrl = data.radarFrederictonUrl
                        if (!radarUrl.isNullOrBlank() && !radarLoadFailed) {
                            AsyncImage(
                                model = radarUrl,
                                contentDescription = "Fredericton Live Radar",
                                contentScale = ContentScale.Crop,
                                onError = { radarLoadFailed = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Subtle retro CRT radar grid + sweep line overlay (full fallback if offline!)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val cx = w / 2f
                            val cy = h / 2f
                            val r = minOf(w, h) * 0.44f
                            val gridAlpha = if (!radarUrl.isNullOrBlank() && !radarLoadFailed) 0.24f else 0.42f
                            val gridColor = TwnGreen.copy(alpha = gridAlpha)
                            for (i in 1..3) {
                                drawCircle(gridColor, r * i / 3f, Offset(cx, cy), style = Stroke(1f))
                            }
                            drawLine(gridColor, Offset(cx - r, cy), Offset(cx + r, cy), 1f)
                            drawLine(gridColor, Offset(cx, cy - r), Offset(cx, cy + r), 1f)

                            val rad = radarSweepDeg * (PI / 180.0)
                            drawLine(
                                color = TwnGreen.copy(alpha = 0.65f),
                                start = Offset(cx, cy),
                                end = Offset(cx + (cos(rad) * r).toFloat(), cy + (sin(rad) * r).toFloat()),
                                strokeWidth = 2f
                            )
                            drawCircle(Color(0xFFFFD54F), 3.5f, Offset(cx, cy))
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xBB001233))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "LIVE DOPPLER • FREDERICTON",
                                color = TwnGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                    }

                    // Bottom: LIVE 1990s METEOROLOGIST STUDIO INSET + TELEPROMPTER
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF0A1D4D), Color(0xFF050E26)))
                        )
                        .border(1.5.dp, if (isHostSpeaking) TwnGold else TwnBorder, RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Retro Anchor Avatar Badge
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFF103783))
                                    .border(1.dp, TwnGold, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    // Studio anchor head & 90s blazer/tie silhouette
                                    drawCircle(Color(0xFFF3C6A5), radius = w * 0.21f, center = Offset(w * 0.5f, h * 0.34f))
                                    drawRect(Color(0xFF1A237E), topLeft = Offset(w * 0.16f, h * 0.58f), size = Size(w * 0.68f, h * 0.42f))
                                    drawRect(Color(0xFFE53935), topLeft = Offset(w * 0.46f, h * 0.60f), size = Size(w * 0.08f, h * 0.36f))
                                }
                            }
                            Column {
                                Text(
                                    text = data.hostName.uppercase(Locale.US),
                                    color = TwnGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = if (isHostSpeaking) "● LIVE VOICECAST" else data.hostTitle.uppercase(Locale.US),
                                    color = if (isHostSpeaking) TwnGreen else Color(0xFF90CAF9),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                )
                            }
                        }

                        // Animated Broadcast Audio VU Meter
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(22.dp)
                        ) {
                            for (b in 0 until 6) {
                                val level = if (isHostSpeaking) {
                                    0.25f + 0.75f * abs(sin((vuTick * 0.42f) + b * 1.15f))
                                } else {
                                    0.15f + 0.2f * abs(sin((vuTick * 0.12f) + b * 0.7f))
                                }
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight(level)
                                        .background(if (level > 0.75f) TwnGold else TwnGreen)
                                )
                            }
                        }
                    }

                    val caption = data.hostSegments.getOrNull(segmentIndex)
                        ?: "Live Weather Network forecast from Fredericton, New Brunswick."
                    Text(
                        text = "“$caption”",
                        color = Color(0xFFEAF4FF),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        }

        // 4. Bottom 1990s Scrolling Weather Ticker Bar
        val tickerText = data.tickerItems.getOrNull(tickerIndex)
            ?: "THE WEATHER NETWORK • FREDERICTON, NB • LIVE HOME ASSISTANT METEOROLOGY"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(Color(0xFF000A24))
                .border(1.dp, TwnGold.copy(alpha = 0.75f))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TWN BULLETINS",
                color = Color(0xFF001447),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(TwnGold)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = tickerText,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!data.musicTitle.isNullOrBlank()) {
                Text(
                    text = "♪ ${data.musicTitle}",
                    color = TwnCyan,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x55003B8E))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CurrentConditionsSlide(data: RetroLiveWeather) {
    val o = data.outdoor
    val a = data.astronomy
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "BACKYARD & FREDERICTON LIVE",
                    color = TwnGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = String.format(Locale.US, "%.1f°C", o.tempC),
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 40.sp
                    )
                    Text(
                        text = String.format(Locale.US, "(%.0f°F)", o.tempF),
                        color = TwnCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = o.condition.uppercase(Locale.US),
                    color = TwnGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
                Text(
                    text = String.format(Locale.US, "FEELS LIKE %.0f°C", o.feelsLikeC),
                    color = Color(0xFFB3E5FC),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                if (o.highC != null && o.lowC != null) {
                    Text(
                        text = "HI ${o.highC.toInt()}° / LO ${o.lowC.toInt()}°C",
                        color = Color(0xFFDCE775),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Telemetry 2-column grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                StatLine("WIND", "${o.windDir} ${o.windKmh.toInt()} km/h")
                StatLine("HUMIDITY", "${o.humidityPct ?: "--"}%")
                StatLine("PRESSURE", o.pressureHpa?.let { "${it.toInt()} hPa" } ?: "--")
                StatLine("DEW POINT", o.dewPointC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--")
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                StatLine("VISIBILITY", o.visibilityKm?.let { String.format(Locale.US, "%.1f km", it) } ?: "--")
                StatLine("AIR AQHI", o.aqhi?.let { String.format(Locale.US, "%.1f (LOW)", it) } ?: "LOW")
                StatLine("WEEK RAIN", String.format(Locale.US, "%.1f mm", o.weeklyRainMm))
                StatLine("DRIVEWAY", o.drivewayTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--")
            }
        }

        // Astronomy strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x550038A8))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("SUNRISE ${a.sunrise}", color = TwnGold, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("SUNSET ${a.sunset}", color = Color(0xFFFFAB91), fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("MOON: ${a.moonPhase.uppercase(Locale.US)}", color = Color(0xFFCFD8DC), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
    }
}

@Composable
private fun FiveDayForecastSlide(data: RetroLiveWeather) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = "ENVIRONMENT CANADA • 5-DAY FORECAST",
            color = TwnGold,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            letterSpacing = 1.sp
        )

        val days = data.dailyForecast.take(5)
        if (days.isEmpty()) {
            Text(
                text = "Updating Environment Canada Fredericton outlook...",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEach { d ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0x66002E7A))
                            .border(1.dp, Color(0x6680B3FF), RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = d.day.take(3),
                            color = TwnGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                        Text(
                            text = conditionGlyph(d.conditionCode),
                            fontSize = 22.sp
                        )
                        Text(
                            text = d.condition,
                            color = Color(0xFFE3F2FD),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = d.highC?.let { "HI ${it.toInt()}°" } ?: "HI --",
                            color = Color(0xFFFFCC80),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = d.lowC?.let { "LO ${it.toInt()}°" } ?: "LO --",
                            color = TwnCyan,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "POP ${d.popPct}%",
                            color = Color(0xFF90CAF9),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        val normHi = data.outdoor.normalHighC?.toInt() ?: 0
        val normLo = data.outdoor.normalLowC?.toInt() ?: -10
        Text(
            text = "FREDERICTON ALMANAC: SEASONAL NORMAL HIGH ${normHi}°C / NORMAL LOW ${normLo}°C",
            color = Color(0xFFB3D1FF),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun WeatherBrainSlide(data: RetroLiveWeather) {
    val b = data.weatherBrain
    val snow = data.snowfallOutlook
    val severity = com.nuvio.tv.retrotv.weather.RetroWeatherAlertPolicy.classifyAlert(b.ecccAlert, b.alertLevel)
    val badgeBg = when (severity) {
        com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WARNING -> Color(0xFFB71C1C)
        com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WATCH -> Color(0xFFE65100)
        com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.STATEMENT -> Color(0xFFF9A825)
        com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE -> Color(0xFF1B5E20)
    }
    val badgeFg = if (severity == com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.STATEMENT) Color(0xFF111827) else Color.White

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "24–72 HR SNOWFALL & STORM WATCH",
                color = TwnGold,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = snow.stormWatchLabel,
                    color = badgeFg,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }

        // 24h / 48h / 72h Snowfall Accumulation Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple("NEXT 24 HRS", snow.snow24hCm, 20.0),
                Triple("48 HR TOTAL", snow.snow48hCm, 30.0),
                Triple("72 HR TOTAL", snow.snow72hCm, 40.0)
            ).forEach { (label, cm, scaleMax) ->
                val fill = (cm / scaleMax).toFloat().coerceIn(0.06f, 1f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0x66002E7A))
                        .border(1.dp, TwnCyan.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = label,
                        color = Color(0xFFBAE6FD),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                    Text(
                        text = String.format(Locale.US, "❄ %.1f cm", cm),
                        color = if (cm >= 10.0) TwnGold else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0x44FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fill)
                                .fillMaxHeight()
                                .background(if (cm >= 15.0) Color(0xFFFF5252) else TwnCyan)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            RiskBarRow("STORM RISK 24H", b.storm24hPct)
            RiskBarRow("STORM RISK 48H", b.storm48hPct)
            RiskBarRow("PRECIP CHANCE 24H", b.rain24hPct)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(if (severity != com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE) badgeBg.copy(alpha = 0.35f) else Color(0x55003087))
                .border(1.dp, if (severity != com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.NONE) badgeBg else TwnBorder, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "ECCC BULLETIN: ${b.ecccAlert}",
                color = if (severity == com.nuvio.tv.retrotv.weather.RetroWeatherAlertSeverity.WARNING) Color(0xFFFFCDD2) else TwnGold,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (b.winterSummary.isNotBlank()) {
                Text(
                    text = "OUTLOOK: ${b.winterSummary}",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun IndoorClimateSlide(data: RetroLiveWeather) {
    val indoor = data.indoor
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "iHOME INDOOR CLIMATE MONITOR",
                color = TwnGold,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            Text(
                text = String.format(Locale.US, "AVG %.1f°C • %d%% RH", indoor.tempC, indoor.humidityPct),
                color = TwnGreen,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            indoor.zones.take(4).forEach { z ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0x66002E7A))
                        .border(1.dp, Color(0x5580B3FF), RoundedCornerShape(5.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = z.name.uppercase(Locale.US),
                            color = TwnGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        val sub = buildString {
                            append("MODE: ${z.mode}")
                            if (z.targetC != null) append(" • SET ${z.targetC.toInt()}°C")
                            if (z.humidityPct != null) append(" • ${z.humidityPct}% RH")
                        }
                        Text(
                            text = sub,
                            color = Color(0xFFB3D1FF),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f°C", z.tempC),
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp
                    )
                }
            }
        }

        Text(
            text = "LIVE HOME ASSISTANT TELEMETRY • HEAT PUMPS & ENVIRONMENTAL SENSORS",
            color = Color(0xFF90CAF9),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFF90CAF9), fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun RiskBarRow(label: String, pct: Int) {
    val clamped = pct.coerceIn(0, 100)
    val barColor = when {
        clamped >= 70 -> Color(0xFFFF5252)
        clamped >= 40 -> Color(0xFFFFD54F)
        else -> TwnGreen
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFFE3F2FD),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            modifier = Modifier.width(120.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((clamped / 100f).coerceAtLeast(0.03f))
                    .background(barColor)
            )
        }
        Text(
            text = "$clamped%",
            color = barColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            modifier = Modifier.width(34.dp)
        )
    }
}

private fun conditionGlyph(code: String): String = when {
    code.contains("snow") -> "❄️"
    code.contains("lightning") -> "⛈️"
    code.contains("rain") || code.contains("pour") -> "🌧️"
    code.contains("sun") || code.contains("clear") -> "☀️"
    code.contains("partly") -> "⛅"
    code.contains("wind") -> "💨"
    else -> "☁️"
}
