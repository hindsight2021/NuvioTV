package com.nuvio.tv.ambient.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.nuvio.tv.ambient.AmbientTimeBucket
import com.nuvio.tv.ambient.nb.NbSceneResult
import com.nuvio.tv.ambient.settings.AmbientSettings
import com.nuvio.tv.core.ha.HomeAssistantWeather
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Full-screen Animated New Brunswick Scene screensaver.
 *
 * Displays an AI-generated New Brunswick landscape tailored to live Home Assistant
 * weather & time of day, brought to life with slow Ken Burns motion and real-time
 * 60fps weather overlays (snow, wind-slanted rain, wind gusts, fog, lightning, stars).
 */
@Composable
fun AnimatedNbSceneScreen(
    scene: NbSceneResult?,
    isGenerating: Boolean,
    weather: HomeAssistantWeather,
    timeBucket: AmbientTimeBucket,
    settings: AmbientSettings,
    burnInOffsetX: Float,
    burnInOffsetY: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Slow breathing Ken Burns motion so the landscape feels alive and protects OLEDs.
    val infiniteTransition = rememberInfiniteTransition(label = "nbKenBurns")
    val kenBurnsScale by infiniteTransition.animateFloat(
        initialValue = 1.00f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nbScale"
    )
    val kenBurnsPan by infiniteTransition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 34_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nbPan"
    )

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // --- 1. AI-Generated NB Landscape or Procedural Atmospheric Fallback ---
        Crossfade(
            targetState = scene?.imageFile,
            animationSpec = tween(durationMillis = 1800),
            label = "nbSceneCrossfade"
        ) { imageFile ->
            if (imageFile != null && imageFile.exists()) {
                val request = remember(imageFile.absolutePath, imageFile.lastModified()) {
                    ImageRequest.Builder(context)
                        .data(imageFile)
                        .size(CoilSize(3840, 2160))
                        .crossfade(900)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = scene?.location?.name ?: "New Brunswick scene",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                            translationX = kenBurnsPan
                        }
                )
            } else {
                AtmosphericNbFallback(
                    timeBucket = timeBucket,
                    weather = weather,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // --- 2. Real-Time 60fps Home Assistant Weather Overlay ---
        LiveWeatherParticleOverlay(
            weather = weather,
            timeBucket = timeBucket,
            modifier = Modifier.fillMaxSize()
        )

        // --- 3. Subtle Generation / Status Pill ---
        AnimatedVisibility(
            visible = isGenerating && scene?.imageFile == null,
            enter = fadeIn(tween(400)),
            exit = fadeOut(tween(600)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(Color(0xA60E141C), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Generating live New Brunswick scene...",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // --- 4. Live NB Weather HUD & Landmark Caption ---
        if (settings.nbSceneShowWeatherHud) {
            NbWeatherHudOverlay(
                scene = scene,
                weather = weather,
                settings = settings,
                burnInOffsetX = burnInOffsetX,
                burnInOffsetY = burnInOffsetY
            )
        }
    }
}

// ============================================================================================
// REAL-TIME 60FPS WEATHER OVERLAY ENGINE
// ============================================================================================

private data class SnowflakeParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val speed: Float,
    val swayPhase: Float,
    val swayAmp: Float,
    val depth: Float
)

private data class RainStreakParticle(
    val x: Float,
    val y: Float,
    val length: Float,
    val speed: Float,
    val alpha: Float
)

private data class StarParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val twinkleSpeed: Float
)

private data class FogBankParticle(
    val x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val speed: Float,
    val alpha: Float
)

private data class WindGustParticle(
    val y: Float,
    val xOffset: Float,
    val length: Float,
    val speed: Float,
    val amp: Float,
    val alpha: Float
)

@Composable
private fun LiveWeatherParticleOverlay(
    weather: HomeAssistantWeather,
    timeBucket: AmbientTimeBucket,
    modifier: Modifier = Modifier
) {
    val condition = weather.condition.lowercase()
    val windKmh = weather.windSpeedKmh.toFloat().coerceIn(0f, 120f)

    val isSnow = condition.contains("snow") || condition.contains("sleet") || condition.contains("hail") || condition.contains("blizzard")
    val isStorm = condition.contains("storm") || condition.contains("thunder") || condition.contains("lightning")
    val isHeavyRain = condition.contains("pouring") || condition.contains("heavy") || isStorm
    val isRain = condition.contains("rain") || condition.contains("sleet") || isHeavyRain
    val isFog = condition.contains("fog") || condition.contains("mist")
    val isWindy = windKmh >= 18f || condition.contains("wind") || condition.contains("blizzard")
    val isNight = timeBucket == AmbientTimeBucket.LATE_NIGHT || timeBucket == AmbientTimeBucket.OVERNIGHT
    val isClearNight = isNight && !isSnow && !isRain && !isStorm && !isFog

    var timeSec by remember { mutableFloatStateOf(0f) }
    var lightningFlash by remember { mutableFloatStateOf(0f) }

    val snowflakes = remember(isSnow) {
        if (!isSnow) emptyList() else List(140) {
            val depth = Random.nextFloat()
            SnowflakeParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = 1.4f + depth * 3.8f,
                alpha = 0.30f + depth * 0.60f,
                speed = 0.045f + depth * 0.11f,
                swayPhase = Random.nextFloat() * (2f * PI.toFloat()),
                swayAmp = 0.008f + depth * 0.022f,
                depth = depth
            )
        }
    }

    val rainStreaks = remember(isRain, isHeavyRain) {
        if (!isRain) emptyList() else List(if (isHeavyRain) 200 else 130) {
            RainStreakParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                length = 0.035f + Random.nextFloat() * 0.055f,
                speed = 0.95f + Random.nextFloat() * 0.85f,
                alpha = 0.22f + Random.nextFloat() * 0.42f
            )
        }
    }

    val stars = remember(isClearNight) {
        if (!isClearNight) emptyList() else List(85) {
            StarParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat() * 0.55f,
                radius = 0.7f + Random.nextFloat() * 1.5f,
                phase = Random.nextFloat() * (2f * PI.toFloat()),
                twinkleSpeed = 0.6f + Random.nextFloat() * 1.6f
            )
        }
    }

    val fogBanks = remember(isFog) {
        if (!isFog) emptyList() else List(5) { i ->
            FogBankParticle(
                x = Random.nextFloat(),
                y = 0.32f + i * 0.13f,
                rx = 0.34f + Random.nextFloat() * 0.24f,
                ry = 0.09f + Random.nextFloat() * 0.06f,
                speed = 0.006f + Random.nextFloat() * 0.009f,
                alpha = 0.09f + Random.nextFloat() * 0.09f
            )
        }
    }

    val windGusts = remember(isWindy) {
        if (!isWindy) emptyList() else List(10) {
            WindGustParticle(
                y = 0.12f + Random.nextFloat() * 0.76f,
                xOffset = Random.nextFloat(),
                length = 0.16f + Random.nextFloat() * 0.20f,
                speed = 0.25f + Random.nextFloat() * 0.30f,
                amp = 8f + Random.nextFloat() * 14f,
                alpha = 0.06f + Random.nextFloat() * 0.08f
            )
        }
    }

    // 60fps animation clock
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    timeSec += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    // Occasional realistic lightning flash during thunderstorms
    LaunchedEffect(isStorm) {
        if (!isStorm) {
            lightningFlash = 0f
            return@LaunchedEffect
        }
        while (true) {
            delay(5_000L + Random.nextLong(10_000L))
            lightningFlash = 0.72f
            delay(65L)
            lightningFlash = 0.22f
            delay(55L)
            lightningFlash = 0.50f
            delay(80L)
            lightningFlash = 0f
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val windFactor = (windKmh / 40f).coerceIn(0.05f, 2.5f)

        // Subtle time-of-day atmospheric color grading wash
        drawTimeOfDayWash(timeBucket)

        // Twinkling stars on clear nights
        if (isClearNight) {
            for (star in stars) {
                val twinkle = 0.5f + 0.5f * sin(timeSec * star.twinkleSpeed + star.phase)
                drawCircle(
                    color = Color.White.copy(alpha = 0.20f + 0.65f * twinkle),
                    radius = star.radius,
                    center = Offset(star.x * w, star.y * h)
                )
            }
        }

        // Drifting Bay of Fundy fog banks
        if (isFog) {
            for (bank in fogBanks) {
                val cx = (((bank.x + timeSec * bank.speed) % 1.4f) - 0.2f) * w
                drawOval(
                    color = Color(0xFFDCE3EC).copy(alpha = bank.alpha),
                    topLeft = Offset(cx - bank.rx * w, bank.y * h - bank.ry * h),
                    size = Size(bank.rx * 2f * w, bank.ry * 2f * h)
                )
            }
        }

        // Wind gust ribbons when windy
        if (isWindy) {
            for (gust in windGusts) {
                val startX = (((gust.xOffset + timeSec * gust.speed * windFactor) % 1.4f) - 0.2f) * w
                val baseY = gust.y * h
                val len = gust.length * w
                val path = Path().apply {
                    moveTo(startX, baseY)
                    cubicTo(
                        startX + len * 0.33f, baseY - gust.amp,
                        startX + len * 0.66f, baseY + gust.amp,
                        startX + len, baseY
                    )
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = gust.alpha),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round)
                )
            }
        }

        // Multi-depth parallax snowflakes reacting to wind speed
        if (isSnow) {
            for (flake in snowflakes) {
                val yFrac = (flake.y + timeSec * flake.speed) % 1f
                val drift = timeSec * flake.speed * 0.65f * windFactor
                val sway = sin(timeSec * (1.2f + flake.depth) + flake.swayPhase) * flake.swayAmp
                val xFrac = ((flake.x + drift + sway) % 1f + 1f) % 1f
                drawCircle(
                    color = Color(0xFFF4F8FF).copy(alpha = flake.alpha),
                    radius = flake.radius,
                    center = Offset(xFrac * w, yFrac * h)
                )
            }
        }

        // Wind-slanted rain streaks + subtle lower mist
        if (isRain) {
            val slantX = (0.012f + windFactor * 0.025f) * w
            for (drop in rainStreaks) {
                val yFrac = (drop.y + timeSec * drop.speed) % 1f
                val xFrac = ((drop.x + timeSec * drop.speed * (0.12f * windFactor)) % 1f + 1f) % 1f
                val sx = xFrac * w
                val sy = yFrac * h
                val lenPx = drop.length * h
                drawLine(
                    color = Color(0xFFD0E4F7).copy(alpha = drop.alpha),
                    start = Offset(sx, sy),
                    end = Offset(sx + slantX * (drop.length * 14f), sy + lenPx),
                    strokeWidth = if (isHeavyRain) 1.8f else 1.2f,
                    cap = StrokeCap.Round
                )
            }
            // Soft wet mist at bottom of frame
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x1AC8DCF0)),
                    startY = h * 0.78f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.78f),
                size = Size(w, h * 0.22f)
            )
        }

        // Thunderstorm distant lightning flash
        if (lightningFlash > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE8F1FF).copy(alpha = lightningFlash * 0.55f),
                        Color(0xFF9AB8E8).copy(alpha = lightningFlash * 0.20f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.65f, h * 0.15f),
                    radius = w * 0.9f
                )
            )
        }
    }
}

private fun DrawScope.drawTimeOfDayWash(timeBucket: AmbientTimeBucket) {
    val tint = when (timeBucket) {
        AmbientTimeBucket.EARLY_MORNING -> Color(0x14FFB88C)
        AmbientTimeBucket.GOLDEN_HOUR -> Color(0x18FF9A3C)
        AmbientTimeBucket.EVENING -> Color(0x1A1E3560)
        AmbientTimeBucket.LATE_NIGHT, AmbientTimeBucket.OVERNIGHT -> Color(0x28081124)
        AmbientTimeBucket.DAY -> Color.Transparent
    }
    if (tint != Color.Transparent) {
        drawRect(color = tint)
    }
}

// ============================================================================================
// PROCEDURAL ATMOSPHERIC FALLBACK (SHOWN WHILE GENERATING OR WITHOUT AI KEY)
// ============================================================================================

@Composable
private fun AtmosphericNbFallback(
    timeBucket: AmbientTimeBucket,
    weather: HomeAssistantWeather,
    modifier: Modifier = Modifier
) {
    val skyColors = when (timeBucket) {
        AmbientTimeBucket.EARLY_MORNING -> listOf(Color(0xFF283A5E), Color(0xFF8C636F), Color(0xFFE3A87A))
        AmbientTimeBucket.DAY -> listOf(Color(0xFF244970), Color(0xFF5682A8), Color(0xFF9BBCD4))
        AmbientTimeBucket.GOLDEN_HOUR -> listOf(Color(0xFF273654), Color(0xFF9C5945), Color(0xFFDF9B55))
        AmbientTimeBucket.EVENING -> listOf(Color(0xFF0E1B36), Color(0xFF253C63), Color(0xFF546380))
        AmbientTimeBucket.LATE_NIGHT, AmbientTimeBucket.OVERNIGHT ->
            listOf(Color(0xFF050A14), Color(0xFF0E1C33), Color(0xFF1A2D4A))
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(brush = Brush.verticalGradient(colors = skyColors))

        // Distant Maritime rolling ridge silhouette
        val ridge1 = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.25f, h * 0.58f, w * 0.55f, h * 0.74f, w, h * 0.62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(ridge1, color = Color(0xFF0C1521).copy(alpha = 0.65f))

        // Foreground pine hills silhouette
        val ridge2 = Path().apply {
            moveTo(0f, h * 0.80f)
            cubicTo(w * 0.30f, h * 0.74f, w * 0.68f, h * 0.86f, w, h * 0.76f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(ridge2, color = Color(0xFF070D14).copy(alpha = 0.90f))
    }
}

// ============================================================================================
// LIVE NB WEATHER HUD
// ============================================================================================

@Composable
private fun NbWeatherHudOverlay(
    scene: NbSceneResult?,
    weather: HomeAssistantWeather,
    settings: AmbientSettings,
    burnInOffsetX: Float,
    burnInOffsetY: Float
) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000L)
        }
    }

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.75f),
        blurRadius = 6f
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset(x = burnInOffsetX.dp, y = burnInOffsetY.dp)
    ) {
        // Top-right: Compact Clock, Date & Live Home Assistant Weather
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 34.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (settings.showClock) {
                Text(
                    text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now),
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraLight,
                        shadow = textShadow
                    )
                )
            }
            if (settings.showDate) {
                Text(
                    text = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now),
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        shadow = textShadow
                    )
                )
            }
            if (weather.isAvailable) {
                Row(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .background(Color(0x590B1018), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (weather.conditionIcon.isNotBlank()) {
                        Text(text = weather.conditionIcon, fontSize = 12.sp)
                    }
                    if (weather.outdoorTemp.isNotBlank()) {
                        Text(
                            text = weather.outdoorTemp,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                shadow = textShadow
                            )
                        )
                    }
                    if (weather.condition.isNotBlank()) {
                        Text(
                            text = weather.condition,
                            style = TextStyle(
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                shadow = textShadow
                            )
                        )
                    }
                    if (weather.windSpeedKmh >= 1.0) {
                        Text(
                            text = "${weather.windSpeedKmh.toInt()} km/h",
                            style = TextStyle(
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 10.sp,
                                shadow = textShadow
                            )
                        )
                    }
                }
            }
        }

        // Bottom-left: Subtle New Brunswick Landmark Caption
        scene?.location?.let { loc ->
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 34.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = loc.name,
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow
                    )
                )
                Text(
                    text = loc.region,
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        shadow = textShadow
                    )
                )
                if (!scene.errorMessage.isNullOrBlank() && scene.imageFile == null) {
                    Text(
                        text = scene.errorMessage,
                        style = TextStyle(
                            color = Color(0xFFFFD580),
                            fontSize = 10.sp,
                            shadow = textShadow
                        )
                    )
                }
            }
        }
    }
}
