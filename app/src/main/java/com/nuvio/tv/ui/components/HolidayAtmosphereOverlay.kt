package com.nuvio.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Holiday theme seasonal mode.
 * - [OFF]: disabled by user.
 * - [HOLIDAY]: winter/Christmas dark-cinema glowing top lights + gentle snowfall.
 * - [NEW_YEAR_COUNTDOWN]: Dec 26–30 gradual transition — snow stops, champagne/ice lights appear,
 *   and subtle periodic fireworks ramp up each day toward New Year's Eve.
 * - [NEW_YEAR]: Dec 31 & Jan 1 full celebratory modern fireworks + champagne/ice lights (no snow).
 */
enum class HolidaySeasonMode {
    OFF,
    HOLIDAY,
    NEW_YEAR_COUNTDOWN,
    NEW_YEAR
}

/**
 * Pure date-based resolution for the seasonal theme mode.
 * - Dec 26–30: [HolidaySeasonMode.NEW_YEAR_COUNTDOWN] (snow stops; progressive fireworks hints).
 * - Dec 31 & Jan 1: [HolidaySeasonMode.NEW_YEAR] (full celebratory fireworks).
 * - Other winter dates: [HolidaySeasonMode.HOLIDAY].
 */
fun resolveHolidaySeasonMode(
    enabled: Boolean,
    date: LocalDate = LocalDate.now()
): HolidaySeasonMode {
    if (!enabled) return HolidaySeasonMode.OFF
    val month = date.monthValue
    val day = date.dayOfMonth
    return when {
        (month == 12 && day == 31) || (month == 1 && day == 1) -> HolidaySeasonMode.NEW_YEAR
        month == 12 && day in 26..30 -> HolidaySeasonMode.NEW_YEAR_COUNTDOWN
        else -> HolidaySeasonMode.HOLIDAY
    }
}

/**
 * Progressive New Year fireworks intensity in `[0f, 1f]` for the given date.
 * Starts as subtle periodic hints on Dec 26 and builds smoothly each day to 1.0 on Dec 31 / Jan 1.
 */
fun resolveNewYearFireworksIntensity(date: LocalDate = LocalDate.now()): Float {
    val month = date.monthValue
    val day = date.dayOfMonth
    return when {
        month == 12 && day == 26 -> 0.24f
        month == 12 && day == 27 -> 0.40f
        month == 12 && day == 28 -> 0.58f
        month == 12 && day == 29 -> 0.74f
        month == 12 && day == 30 -> 0.88f
        (month == 12 && day == 31) || (month == 1 && day == 1) -> 1.00f
        else -> 0f
    }
}

/** Snowfall stops starting Dec 26 as the theme transitions to New Year's. */
fun shouldShowHolidaySnow(seasonMode: HolidaySeasonMode): Boolean =
    seasonMode == HolidaySeasonMode.HOLIDAY

/** True during Dec 26–Jan 1 when the New Year splash artwork, live fireworks, and intro sound apply. */
fun isNewYearSplashPeriod(seasonMode: HolidaySeasonMode): Boolean =
    seasonMode == HolidaySeasonMode.NEW_YEAR_COUNTDOWN || seasonMode == HolidaySeasonMode.NEW_YEAR

/**
 * Guard ensuring holiday atmosphere never renders during active video/audio playback,
 * on player routes, in ambient screensaver mode, or over transparent player backdrops.
 */
fun shouldRenderHolidayAtmosphere(
    enabled: Boolean,
    isPlaybackActive: Boolean,
    currentRoute: String?,
    isAmbientActive: Boolean,
    isTransparentPlayerBackdrop: Boolean
): Boolean {
    if (!enabled) return false
    if (isPlaybackActive) return false
    if (isAmbientActive) return false
    if (isTransparentPlayerBackdrop) return false
    if (currentRoute?.startsWith("player/") == true) return false
    if (currentRoute == "now_playing" || currentRoute == "music_now_playing" || currentRoute == "music_dj_mixer") return false
    if (currentRoute == "live_tv" || currentRoute == "retro_tv") return false
    return true
}

/**
 * Top glowing holiday lights appear strictly along the top of the Home page.
 */
fun shouldRenderHomeHolidayLights(currentRoute: String?): Boolean =
    currentRoute == "home"

internal data class SnowParticle(
    val xNorm: Float,
    val yOffsetNorm: Float,
    val radiusDp: Float,
    val speedNormPerSec: Float,
    val swayAmpDp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val alpha: Float,
    val isBokeh: Boolean
)

internal data class FireworkSpark(
    val angleRad: Float,
    val speedRatio: Float,
    val sizeDp: Float,
    val flickerPhase: Float,
    val hasSecondaryCrackle: Boolean
)

internal data class FireworkBurst(
    val xNorm: Float,
    val yNorm: Float,
    val baseCycleSec: Float,
    val phaseOffsetSec: Float,
    val isWillow: Boolean,
    val palettePrimary: Color,
    val paletteSecondary: Color,
    val sparks: List<FireworkSpark>
)

private const val SNOW_PARTICLE_COUNT = 44
private const val FIREWORK_BURST_COUNT = 6
private const val FIREWORK_SPARKS_PER_BURST = 30
private const val TOP_LIGHTS_BULB_COUNT = 26
private const val TOP_LIGHTS_SWOOPS = 5

// 24fps ambient pacing keeps Shield TV navigation & GPU headroom silky; splash runs full 60fps.
private const val AMBIENT_FRAME_INTERVAL_NANOS = 41_666_666L

private val HolidayLightsPalette = listOf(
    Color(0xFFFFD678), // warm champagne gold
    Color(0xFF66E8FF), // electric ice cyan
    Color(0xFFFF3B6B), // modern neon ruby
    Color(0xFF2CE59B), // aurora emerald
    Color(0xFFD8C7FF)  // glacial violet-white
)

private val NewYearLightsPalette = listOf(
    Color(0xFFFFD873), // champagne gold
    Color(0xFF5EEBFF), // electric ice cyan
    Color(0xFFEAF4FF), // starlight silver
    Color(0xFFFF6CA8), // champagne rose
    Color(0xFFB57BFF)  // aurora violet
)

private val SnowParticles: List<SnowParticle> = run {
    val rnd = Random(20261225)
    List(SNOW_PARTICLE_COUNT) {
        val isBokeh = rnd.nextFloat() < 0.20f
        SnowParticle(
            xNorm = rnd.nextFloat(),
            yOffsetNorm = rnd.nextFloat(),
            radiusDp = if (isBokeh) 2.4f + rnd.nextFloat() * 2.2f else 0.9f + rnd.nextFloat() * 1.4f,
            speedNormPerSec = if (isBokeh) 0.022f + rnd.nextFloat() * 0.028f else 0.014f + rnd.nextFloat() * 0.032f,
            swayAmpDp = 5f + rnd.nextFloat() * 14f,
            swayFreq = 0.12f + rnd.nextFloat() * 0.28f,
            swayPhase = rnd.nextFloat() * (2f * PI.toFloat()),
            alpha = if (isBokeh) 0.16f + rnd.nextFloat() * 0.16f else 0.24f + rnd.nextFloat() * 0.34f,
            isBokeh = isBokeh
        )
    }
}

private val FireworkBursts: List<FireworkBurst> = run {
    val rnd = Random(20270101)
    val anchors = listOf(
        0.17f to 0.20f,
        0.82f to 0.18f,
        0.31f to 0.14f,
        0.69f to 0.24f,
        0.50f to 0.13f,
        0.12f to 0.31f
    )
    List(FIREWORK_BURST_COUNT) { index ->
        val primary = NewYearLightsPalette[index % NewYearLightsPalette.size]
        val secondary = NewYearLightsPalette[(index + 2) % NewYearLightsPalette.size]
        val isWillow = index % 2 == 0
        val sparks = List(FIREWORK_SPARKS_PER_BURST) { sIdx ->
            val baseAngle = (sIdx.toFloat() / FIREWORK_SPARKS_PER_BURST) * (2f * PI.toFloat())
            FireworkSpark(
                angleRad = baseAngle + (rnd.nextFloat() - 0.5f) * 0.16f,
                speedRatio = if (isWillow) 0.45f + rnd.nextFloat() * 0.55f else 0.58f + rnd.nextFloat() * 0.42f,
                sizeDp = 1.15f + rnd.nextFloat() * 1.65f,
                flickerPhase = rnd.nextFloat() * (2f * PI.toFloat()),
                hasSecondaryCrackle = sIdx % 3 == 0
            )
        }
        val (ax, ay) = anchors[index]
        FireworkBurst(
            xNorm = ax,
            yNorm = ay,
            baseCycleSec = 3.9f + index * 0.48f,
            phaseOffsetSec = index * 0.92f,
            isWillow = isWillow,
            palettePrimary = primary,
            paletteSecondary = secondary,
            sparks = sparks
        )
    }
}

/**
 * Full-screen, non-interactive seasonal atmosphere overlay.
 *
 * - Pre-Dec 26 ([HolidaySeasonMode.HOLIDAY]): gentle snowfall + dark-cinema holiday top lights.
 * - Dec 26–30 ([HolidaySeasonMode.NEW_YEAR_COUNTDOWN]): snow stops; champagne/cyan New Year lights
 *   with periodic fireworks that grow more frequent and pronounced each day.
 * - Dec 31–Jan 1 ([HolidaySeasonMode.NEW_YEAR]): full celebratory multi-style fireworks.
 * - Splash screen ([isSplashMode] = true): runs full 60fps with rich fireworks + water reflection glow.
 * - Menu overlay ([isSplashMode] = false): paces smoothly at 24fps with cached brushes to keep TV UI snappy.
 */
@Composable
fun HolidayAtmosphereOverlay(
    enabled: Boolean,
    showTopLights: Boolean,
    seasonMode: HolidaySeasonMode,
    fireworksIntensity: Float = if (seasonMode == HolidaySeasonMode.NEW_YEAR) 1f else 0f,
    isSplashMode: Boolean = false,
    lastInteractionUptimeMs: () -> Long = { 0L },
    modifier: Modifier = Modifier
) {
    if (!enabled || seasonMode == HolidaySeasonMode.OFF) return

    val effectiveFireworksIntensity = when {
        isSplashMode && isNewYearSplashPeriod(seasonMode) -> 1f
        seasonMode == HolidaySeasonMode.NEW_YEAR -> fireworksIntensity.coerceIn(0.85f, 1f)
        seasonMode == HolidaySeasonMode.NEW_YEAR_COUNTDOWN -> fireworksIntensity.coerceIn(0.20f, 0.95f)
        else -> 0f
    }
    val drawSnow = shouldShowHolidaySnow(seasonMode)
    val drawFireworks = effectiveFireworksIntensity > 0.01f
    if (!drawSnow && !drawFireworks && !showTopLights) return

    var elapsedSeconds by remember { mutableFloatStateOf(if (isSplashMode) 0.45f else 0f) }
    val wirePath = remember { Path() }
    val cachedVignette = remember { TopVignetteCache() }

    LaunchedEffect(isSplashMode) {
        var lastTickNanos = 0L
        while (true) {
            if (!isSplashMode) {
                val sinceInteraction = android.os.SystemClock.uptimeMillis() - lastInteractionUptimeMs()
                if (sinceInteraction in 0L until 1200L) {
                    delay((1200L - sinceInteraction).coerceIn(100L, 1200L))
                    lastTickNanos = 0L
                    continue
                }
            }
            delay(42L)
            withFrameNanos { now ->
                if (lastTickNanos == 0L) {
                    lastTickNanos = now
                } else {
                    val dt = (now - lastTickNanos) / 1_000_000_000f
                    elapsedSeconds += dt.coerceIn(0f, 0.10f)
                    lastTickNanos = now
                }
            }
        }
    }

    val isNewYearPalette = isNewYearSplashPeriod(seasonMode)
    val lightsPalette = if (isNewYearPalette) NewYearLightsPalette else HolidayLightsPalette

    Canvas(modifier = modifier.fillMaxSize()) {
        if (drawSnow) {
            drawSnowfall(elapsedSeconds = elapsedSeconds)
        }
        if (drawFireworks) {
            drawNewYearFireworks(
                elapsedSeconds = elapsedSeconds,
                intensity = effectiveFireworksIntensity,
                isSplashMode = isSplashMode
            )
        }
        if (showTopLights) {
            drawTopHolidayLights(
                elapsedSeconds = elapsedSeconds,
                palette = lightsPalette,
                wirePath = wirePath,
                vignetteCache = cachedVignette
            )
        }
    }
}

private class TopVignetteCache {
    var heightPx: Float = -1f
    var brush: Brush? = null

    fun get(targetHeightPx: Float): Brush {
        val existing = brush
        if (existing != null && heightPx == targetHeightPx) return existing
        val created = Brush.verticalGradient(
            colors = listOf(
                Color(0x6B04060A),
                Color(0x2804060A),
                Color.Transparent
            ),
            startY = 0f,
            endY = targetHeightPx
        )
        heightPx = targetHeightPx
        brush = created
        return created
    }
}

private fun DrawScope.drawSnowfall(elapsedSeconds: Float) {
    val widthPx = size.width
    val heightPx = size.height
    if (widthPx <= 0f || heightPx <= 0f) return

    val flakeColor = Color(0xFFF2F8FF)

    for (i in SnowParticles.indices) {
        val p = SnowParticles[i]
        val fallNorm = (p.yOffsetNorm + elapsedSeconds * p.speedNormPerSec) % 1f
        val swayPx = sin(elapsedSeconds * p.swayFreq * 2f * PI.toFloat() + p.swayPhase) * p.swayAmpDp.dp.toPx()
        val x = ((p.xNorm * widthPx) + swayPx).coerceIn(-16f, widthPx + 16f)
        val y = fallNorm * heightPx
        val radiusPx = p.radiusDp.dp.toPx()
        val a = p.alpha.coerceIn(0.05f, 0.65f)

        if (p.isBokeh) {
            drawCircle(
                color = flakeColor.copy(alpha = a * 0.42f),
                radius = radiusPx * 2.1f,
                center = Offset(x, y)
            )
        }
        drawCircle(
            color = flakeColor.copy(alpha = a),
            radius = radiusPx,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawNewYearFireworks(
    elapsedSeconds: Float,
    intensity: Float,
    isSplashMode: Boolean
) {
    val widthPx = size.width
    val heightPx = size.height
    if (widthPx <= 0f || heightPx <= 0f) return

    // Scale active burst count, cycle pacing, size, and alpha smoothly by seasonal intensity.
    // On Dec 26 (0.24): 2 occasional distant hints every ~12-14s.
    // By Dec 31 / Jan 1 (1.0) & Splash: all 6 rich staggered bursts!
    val activeBurstCount = if (isSplashMode) {
        FIREWORK_BURST_COUNT
    } else {
        (1 + (intensity * (FIREWORK_BURST_COUNT - 1)).roundToInt()).coerceIn(1, FIREWORK_BURST_COUNT)
    }
    // At low intensity (0.24), stretch cycle duration so bursts appear periodically with calm pauses.
    val cycleStretch = if (isSplashMode) 0.92f else (1f + (1f - intensity) * 2.4f)
    val radiusScale = if (isSplashMode) 1.08f else (0.72f + 0.30f * intensity)
    val alphaScale = if (isSplashMode) 1.00f else (0.50f + 0.46f * intensity)
    val baseRadiusPx = minOf(widthPx, heightPx) * 0.165f * radiusScale
    val activeWindowFrac = if (isSplashMode) 0.90f else (0.42f + 0.48f * intensity)

    for (bIdx in 0 until activeBurstCount) {
        val burst = FireworkBursts[bIdx]
        val cycleSec = burst.baseCycleSec * cycleStretch
        val cycleProgress = ((elapsedSeconds + burst.phaseOffsetSec * cycleStretch) % cycleSec) / cycleSec
        if (cycleProgress > activeWindowFrac) continue

        // Normalize active portion into [0..1] for launch -> bloom -> spark decay
        val t = (cycleProgress / activeWindowFrac).coerceIn(0f, 1f)
        val cx = burst.xNorm * widthPx
        val cy = burst.yNorm * heightPx

        // Phase 1: Rising luminous comet launch streak (0.00..0.17)
        if (t < 0.17f) {
            val launchT = (t / 0.17f).coerceIn(0f, 1f)
            val eased = 1f - (1f - launchT).pow(2f)
            val startY = (cy + heightPx * 0.26f).coerceAtMost(heightPx * 0.72f)
            val headY = startY + (cy - startY) * eased
            val tailY = (headY + 34.dp.toPx() * (1f - launchT * 0.45f)).coerceAtMost(startY)

            drawLine(
                color = burst.palettePrimary.copy(alpha = 0.58f * alphaScale * (1f - launchT * 0.25f)),
                start = Offset(cx, tailY),
                end = Offset(cx, headY),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.88f * alphaScale),
                radius = 2.2.dp.toPx(),
                center = Offset(cx, headY)
            )
            continue
        }

        // Phase 2: Luminous apex bloom flash + subtle water reflection glow on Splash (0.17..0.28)
        if (t < 0.28f) {
            val flashT = ((t - 0.17f) / 0.11f).coerceIn(0f, 1f)
            val flashAlpha = (1f - flashT) * 0.62f * alphaScale
            drawCircle(
                color = burst.palettePrimary.copy(alpha = flashAlpha * 0.35f),
                radius = 18.dp.toPx() + 30.dp.toPx() * flashT,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = flashAlpha),
                radius = 4.5.dp.toPx() + 9.dp.toPx() * flashT,
                center = Offset(cx, cy)
            )
            if (isSplashMode) {
                val reflY = heightPx * (0.79f + (1f - burst.yNorm) * 0.08f)
                drawOval(
                    color = burst.palettePrimary.copy(alpha = flashAlpha * 0.22f),
                    topLeft = Offset(cx - 56.dp.toPx(), reflY - 7.dp.toPx()),
                    size = Size(112.dp.toPx(), 14.dp.toPx())
                )
            }
        }

        // Phase 3: Radial expanding sparks with willow droop, trails & secondary crackle stars (0.17..0.96)
        if (t >= 0.96f) continue
        val sparkT = ((t - 0.17f) / 0.79f).coerceIn(0f, 1f)
        val trailSpan = if (burst.isWillow) 0.10f else 0.065f
        val prevT = (sparkT - trailSpan).coerceAtLeast(0f)

        val easeCur = 1f - (1f - sparkT).pow(if (burst.isWillow) 2.6f else 2.2f)
        val easePrev = 1f - (1f - prevT).pow(if (burst.isWillow) 2.6f else 2.2f)
        val fade = if (sparkT < 0.48f) 1f else (1f - (sparkT - 0.48f) / 0.52f).coerceIn(0f, 1f)
        val gravityFactor = if (burst.isWillow) 46.dp.toPx() else 28.dp.toPx()
        val gravityCur = gravityFactor * sparkT * sparkT
        val gravityPrev = gravityFactor * prevT * prevT

        if (isSplashMode && sparkT < 0.65f) {
            val reflY = heightPx * (0.80f + (1f - burst.yNorm) * 0.08f)
            val reflW = (76.dp.toPx() + 64.dp.toPx() * easeCur)
            drawOval(
                color = burst.palettePrimary.copy(alpha = fade * 0.11f),
                topLeft = Offset(cx - reflW * 0.5f, reflY - 5.dp.toPx()),
                size = Size(reflW, 10.dp.toPx())
            )
        }

        val sparkStep = if (isSplashMode || intensity >= 0.60f) 1 else 2
        var s = 0
        while (s < burst.sparks.size) {
            val spark = burst.sparks[s]
            val twinkle = 0.56f + 0.44f * sin(elapsedSeconds * 17f + spark.flickerPhase)
            val alpha = (fade * twinkle * 0.90f * alphaScale).coerceIn(0f, 0.95f)
            if (alpha > 0.02f) {
                val distCur = baseRadiusPx * spark.speedRatio * easeCur
                val distPrev = baseRadiusPx * spark.speedRatio * easePrev
                val cosA = cos(spark.angleRad)
                val sinA = sin(spark.angleRad)

                val sx = cx + cosA * distCur
                val sy = cy + sinA * distCur + gravityCur
                val px = cx + cosA * distPrev
                val py = cy + sinA * distPrev + gravityPrev

                val color = if (s % 2 == 0) burst.palettePrimary else burst.paletteSecondary

                drawLine(
                    color = color.copy(alpha = alpha * 0.55f),
                    start = Offset(px, py),
                    end = Offset(sx, sy),
                    strokeWidth = (spark.sizeDp * 0.85f).dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = spark.sizeDp.dp.toPx(),
                    center = Offset(sx, sy)
                )
                if (sparkT < 0.55f) {
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.72f),
                        radius = (spark.sizeDp * 0.45f).dp.toPx(),
                        center = Offset(sx, sy)
                    )
                } else if (spark.hasSecondaryCrackle && (isSplashMode || intensity >= 0.70f)) {
                    // Subtle champagne crackle glints near the end of the burst
                    val crackleFlash = ((sin(elapsedSeconds * 28f + spark.flickerPhase * 3f) + 1f) * 0.5f).pow(3f)
                    if (crackleFlash > 0.45f) {
                        drawCircle(
                            color = Color(0xFFFFF4D6).copy(alpha = alpha * crackleFlash * 0.85f),
                            radius = (spark.sizeDp * 0.95f).dp.toPx(),
                            center = Offset(sx, sy)
                        )
                    }
                }
            }
            s += sparkStep
        }
    }
}

private fun DrawScope.drawTopHolidayLights(
    elapsedSeconds: Float,
    palette: List<Color>,
    wirePath: Path,
    vignetteCache: TopVignetteCache
) {
    val widthPx = size.width
    if (widthPx <= 0f) return

    val topHeightPx = 48.dp.toPx()
    val anchorYPx = 5.dp.toPx()
    val droopPx = 15.dp.toPx()

    // Cached dark obsidian top vignette (zero per-frame Brush allocation)
    drawRect(
        brush = vignetteCache.get(topHeightPx),
        size = Size(widthPx, topHeightPx)
    )

    // True hanging catenary swoops across the top edge
    wirePath.reset()
    val steps = 60
    for (i in 0..steps) {
        val frac = i.toFloat() / steps
        val x = widthPx * frac
        val y = anchorYPx + abs(sin(frac * TOP_LIGHTS_SWOOPS * PI.toFloat())) * droopPx
        if (i == 0) wirePath.moveTo(x, y) else wirePath.lineTo(x, y)
    }
    drawPath(
        path = wirePath,
        color = Color(0xCC242B36),
        style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
    )

    val socketRadius = 1.9.dp.toPx()
    val stemDropPx = 3.2.dp.toPx()
    val outerHaloPx = 15.dp.toPx()
    val midHaloPx = 8.5.dp.toPx()
    val innerHaloPx = 4.2.dp.toPx()
    val corePx = 2.1.dp.toPx()
    val specularPx = 0.95.dp.toPx()

    for (i in 0 until TOP_LIGHTS_BULB_COUNT) {
        val frac = (i + 0.5f) / TOP_LIGHTS_BULB_COUNT
        val x = widthPx * frac
        val wireY = anchorYPx + abs(sin(frac * TOP_LIGHTS_SWOOPS * PI.toFloat())) * droopPx
        val bulbY = wireY + stemDropPx

        // Traveling neon shimmer wave + gentle independent breathing
        val wave = 0.5f + 0.5f * sin(elapsedSeconds * 1.45f - i * 0.42f)
        val breathe = 0.5f + 0.5f * sin(elapsedSeconds * 2.1f + i * 1.15f)
        val intensity = (0.48f + 0.34f * wave + 0.18f * breathe).coerceIn(0.35f, 1f)

        val bulbColor = palette[i % palette.size]

        drawLine(
            color = Color(0xCC1E242E),
            start = Offset(x, wireY),
            end = Offset(x, bulbY - corePx * 0.5f),
            strokeWidth = 1.2.dp.toPx()
        )
        drawCircle(
            color = Color(0xFF1A2029),
            radius = socketRadius,
            center = Offset(x, wireY + 0.8.dp.toPx())
        )
        drawCircle(
            color = bulbColor.copy(alpha = 0.08f * intensity),
            radius = outerHaloPx * (0.92f + 0.14f * intensity),
            center = Offset(x, bulbY)
        )
        drawCircle(
            color = bulbColor.copy(alpha = 0.18f * intensity),
            radius = midHaloPx,
            center = Offset(x, bulbY)
        )
        drawCircle(
            color = bulbColor.copy(alpha = 0.42f * intensity),
            radius = innerHaloPx,
            center = Offset(x, bulbY)
        )
        drawCircle(
            color = bulbColor.copy(alpha = 0.95f * intensity),
            radius = corePx,
            center = Offset(x, bulbY)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f * intensity),
            radius = specularPx,
            center = Offset(x, bulbY)
        )
    }
}
