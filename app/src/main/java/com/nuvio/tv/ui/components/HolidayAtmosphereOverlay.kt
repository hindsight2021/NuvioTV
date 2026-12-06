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
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Holiday theme seasonal mode.
 * - [OFF]: disabled by user.
 * - [HOLIDAY]: modern dark-cinema glowing top lights + gentle snowfall.
 * - [NEW_YEAR]: Dec 31 & Jan 1 Easter egg adding celebratory modern fireworks + champagne/ice lights.
 */
enum class HolidaySeasonMode {
    OFF,
    HOLIDAY,
    NEW_YEAR
}

/**
 * Pure date-based resolution for the Holiday Theme seasonal mode.
 * Automatically unlocks the New Year's Eve / New Year's Day fireworks Easter egg on Dec 31 & Jan 1.
 */
fun resolveHolidaySeasonMode(
    enabled: Boolean,
    date: LocalDate = LocalDate.now()
): HolidaySeasonMode {
    if (!enabled) return HolidaySeasonMode.OFF
    val month = date.monthValue
    val day = date.dayOfMonth
    return if ((month == 12 && day == 31) || (month == 1 && day == 1)) {
        HolidaySeasonMode.NEW_YEAR
    } else {
        HolidaySeasonMode.HOLIDAY
    }
}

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
    if (currentRoute == "now_playing") return false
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
    val flickerPhase: Float
)

internal data class FireworkBurst(
    val xNorm: Float,
    val yNorm: Float,
    val cycleSec: Float,
    val phaseOffsetSec: Float,
    val palettePrimary: Color,
    val paletteSecondary: Color,
    val sparks: List<FireworkSpark>
)

private const val SNOW_PARTICLE_COUNT = 48
private const val FIREWORK_BURST_COUNT = 5
private const val FIREWORK_SPARKS_PER_BURST = 28
private const val TOP_LIGHTS_BULB_COUNT = 26
private const val TOP_LIGHTS_SWOOPS = 5

private val HolidayLightsPalette = listOf(
    Color(0xFFFFD678), // warm champagne gold
    Color(0xFF66E8FF), // electric ice cyan
    Color(0xFFFF3B6B), // modern neon ruby
    Color(0xFF2CE59B), // aurora emerald
    Color(0xFFD8C7FF)  // glacial violet-white
)

private val NewYearLightsPalette = listOf(
    Color(0xFFFFD873), // champagne gold
    Color(0xFF5EEBFF), // electric cyan
    Color(0xFFEAF4FF), // starlight silver
    Color(0xFFFF4D8D), // neon rose-magenta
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
    val rnd = Random(20261231)
    List(FIREWORK_BURST_COUNT) { index ->
        val primary = NewYearLightsPalette[index % NewYearLightsPalette.size]
        val secondary = NewYearLightsPalette[(index + 2) % NewYearLightsPalette.size]
        val sparks = List(FIREWORK_SPARKS_PER_BURST) { sIdx ->
            val baseAngle = (sIdx.toFloat() / FIREWORK_SPARKS_PER_BURST) * (2f * PI.toFloat())
            FireworkSpark(
                angleRad = baseAngle + (rnd.nextFloat() - 0.5f) * 0.18f,
                speedRatio = 0.52f + rnd.nextFloat() * 0.48f,
                sizeDp = 1.1f + rnd.nextFloat() * 1.6f,
                flickerPhase = rnd.nextFloat() * (2f * PI.toFloat())
            )
        }
        val anchorX = when (index) {
            0 -> 0.18f
            1 -> 0.78f
            2 -> 0.48f
            3 -> 0.30f
            else -> 0.66f
        }
        FireworkBurst(
            xNorm = anchorX + (rnd.nextFloat() - 0.5f) * 0.06f,
            yNorm = 0.13f + rnd.nextFloat() * 0.22f,
            cycleSec = 4.0f + index * 0.45f,
            phaseOffsetSec = index * 1.15f,
            palettePrimary = primary,
            paletteSecondary = secondary,
            sparks = sparks
        )
    }
}

/**
 * Full-screen, non-interactive Holiday Theme atmosphere overlay.
 *
 * - Gentle multi-depth snowfall across non-playback menus.
 * - Sleek dark-cinema glowing string lights draped along the top edge of Home.
 * - New Year's Eve / Day celebratory modern fireworks Easter egg (Dec 31 & Jan 1).
 *
 * All particle arrays and paths are pre-allocated for smooth Shield TV performance
 * with zero per-frame garbage collection churn.
 */
@Composable
fun HolidayAtmosphereOverlay(
    enabled: Boolean,
    showTopLights: Boolean,
    seasonMode: HolidaySeasonMode,
    modifier: Modifier = Modifier
) {
    if (!enabled || seasonMode == HolidaySeasonMode.OFF) return

    var elapsedSeconds by remember { mutableFloatStateOf(0f) }
    val wirePath = remember { Path() }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    elapsedSeconds += dt.coerceIn(0f, 0.08f)
                }
                lastNanos = now
            }
        }
    }

    val isNewYear = seasonMode == HolidaySeasonMode.NEW_YEAR
    val lightsPalette = if (isNewYear) NewYearLightsPalette else HolidayLightsPalette

    Canvas(modifier = modifier.fillMaxSize()) {
        drawSnowfall(elapsedSeconds = elapsedSeconds, isNewYear = isNewYear)
        if (isNewYear) {
            drawNewYearFireworks(elapsedSeconds = elapsedSeconds)
        }
        if (showTopLights) {
            drawTopHolidayLights(
                elapsedSeconds = elapsedSeconds,
                palette = lightsPalette,
                wirePath = wirePath
            )
        }
    }
}

private fun DrawScope.drawSnowfall(elapsedSeconds: Float, isNewYear: Boolean) {
    val widthPx = size.width
    val heightPx = size.height
    if (widthPx <= 0f || heightPx <= 0f) return

    val alphaScale = if (isNewYear) 0.72f else 1f
    val flakeColor = if (isNewYear) Color(0xFFEAF4FF) else Color(0xFFF2F8FF)

    for (i in SnowParticles.indices) {
        val p = SnowParticles[i]
        val fallNorm = (p.yOffsetNorm + elapsedSeconds * p.speedNormPerSec) % 1f
        val swayPx = sin(elapsedSeconds * p.swayFreq * 2f * PI.toFloat() + p.swayPhase) * p.swayAmpDp.dp.toPx()
        val x = ((p.xNorm * widthPx) + swayPx).coerceIn(-16f, widthPx + 16f)
        val y = fallNorm * heightPx
        val radiusPx = p.radiusDp.dp.toPx()
        val a = (p.alpha * alphaScale).coerceIn(0.05f, 0.65f)

        if (p.isBokeh) {
            drawCircle(
                color = flakeColor.copy(alpha = a * 0.42f),
                radius = radiusPx * 2.1f,
                center = Offset(x, y)
            )
            drawCircle(
                color = flakeColor.copy(alpha = a),
                radius = radiusPx,
                center = Offset(x, y)
            )
        } else {
            drawCircle(
                color = flakeColor.copy(alpha = a),
                radius = radiusPx,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawNewYearFireworks(elapsedSeconds: Float) {
    val widthPx = size.width
    val heightPx = size.height
    if (widthPx <= 0f || heightPx <= 0f) return

    val baseRadiusPx = minOf(widthPx, heightPx) * 0.16f

    for (bIdx in FireworkBursts.indices) {
        val burst = FireworkBursts[bIdx]
        val t = ((elapsedSeconds + burst.phaseOffsetSec) % burst.cycleSec) / burst.cycleSec
        val cx = burst.xNorm * widthPx
        val cy = burst.yNorm * heightPx

        // Phase 1: Rising luminous comet launch streak (0.00..0.18)
        if (t < 0.18f) {
            val launchT = (t / 0.18f).coerceIn(0f, 1f)
            val eased = 1f - (1f - launchT).pow(2f)
            val startY = (cy + heightPx * 0.28f).coerceAtMost(heightPx * 0.85f)
            val headY = startY + (cy - startY) * eased
            val tailY = (headY + 34.dp.toPx() * (1f - launchT * 0.5f)).coerceAtMost(startY)

            drawLine(
                color = burst.palettePrimary.copy(alpha = 0.55f * (1f - launchT * 0.3f)),
                start = Offset(cx, tailY),
                end = Offset(cx, headY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 2.2.dp.toPx(),
                center = Offset(cx, headY)
            )
            continue
        }

        // Phase 2: Brief luminous apex bloom flash (0.18..0.25)
        if (t < 0.25f) {
            val flashT = ((t - 0.18f) / 0.07f).coerceIn(0f, 1f)
            val flashAlpha = (1f - flashT) * 0.55f
            drawCircle(
                color = burst.palettePrimary.copy(alpha = flashAlpha * 0.45f),
                radius = (12.dp.toPx() + 20.dp.toPx() * flashT),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = flashAlpha),
                radius = (4.dp.toPx() + 8.dp.toPx() * flashT),
                center = Offset(cx, cy)
            )
        }

        // Phase 3: Radial expanding sparks with glowing trails + gravity droop (0.18..0.88)
        if (t >= 0.88f) continue
        val sparkT = ((t - 0.18f) / 0.70f).coerceIn(0f, 1f)
        val prevT = (sparkT - 0.06f).coerceAtLeast(0f)

        val easeCur = 1f - (1f - sparkT).pow(2.3f)
        val easePrev = 1f - (1f - prevT).pow(2.3f)
        val fade = if (sparkT < 0.50f) 1f else (1f - (sparkT - 0.50f) / 0.50f).coerceIn(0f, 1f)
        val gravityCur = 32.dp.toPx() * sparkT * sparkT
        val gravityPrev = 32.dp.toPx() * prevT * prevT

        for (s in burst.sparks.indices) {
            val spark = burst.sparks[s]
            val twinkle = 0.58f + 0.42f * sin(elapsedSeconds * 16f + spark.flickerPhase)
            val alpha = (fade * twinkle * 0.88f).coerceIn(0f, 0.92f)
            if (alpha <= 0.02f) continue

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
                    color = Color.White.copy(alpha = alpha * 0.7f),
                    radius = (spark.sizeDp * 0.45f).dp.toPx(),
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

private fun DrawScope.drawTopHolidayLights(
    elapsedSeconds: Float,
    palette: List<Color>,
    wirePath: Path
) {
    val widthPx = size.width
    if (widthPx <= 0f) return

    val topHeightPx = 48.dp.toPx()
    val anchorYPx = 5.dp.toPx()
    val droopPx = 15.dp.toPx()

    // Subtle dark obsidian top vignette so micro-LED lights blend cleanly into Nuvio's dark cinema header
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0x6B04060A),
                Color(0x2804060A),
                Color.Transparent
            ),
            startY = 0f,
            endY = topHeightPx
        ),
        size = Size(widthPx, topHeightPx)
    )

    // True hanging catenary swoops across the top edge (droops downward cleanly between anchors)
    wirePath.reset()
    val steps = 90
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

        // Sleek matte socket + hairline drop stem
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

        // Zero-allocation multi-layer cinema bloom halo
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
        // Vivid LED core + hot white filament center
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
