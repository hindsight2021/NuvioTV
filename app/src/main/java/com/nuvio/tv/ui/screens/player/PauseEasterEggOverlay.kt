package com.nuvio.tv.ui.screens.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Playful, non-disruptive pause-screen easter egg animations.
 *
 * Purely decorative: never receives focus, never consumes clicks/D-pad input,
 * and stays confined to the lower strip or upper sky strip so it never covers
 * the trivia card or blocks resume.
 */
enum class PauseEasterEggType {
    BOSTON_TERRIER_BUTTERFLY,
    GOT_MINI_DRAGON,
    PRIDE_DISCO_PARADE,
    BOSTON_TERRIER_SNORE_NAP,
    HISTORICAL_MOON_LANDING,
    HISTORICAL_CAESAR_MARCH,
    GOT_KING_BOSTON,
    HISTORICAL_DA_VINCI_GLIDER
}

/**
 * Timing constants for the pause easter egg scheduler.
 *
 * The pause slideshow appears at the 1-minute mark, so an initial delay of 4 minutes
 * lands the first easter egg at the 5-minute pause mark. Subsequent eggs fire every 5 minutes.
 */
internal object PauseEasterEggTiming {
    const val PAUSE_EASTER_EGG_INITIAL_DELAY_MS = 4 * 60_000L
    const val PAUSE_EASTER_EGG_INTERVAL_MS = 5 * 60_000L
    const val PAUSE_EASTER_EGG_DURATION_MS = 12_000
}

/**
 * Pure scheduling logic for choosing which easter egg plays next.
 */
object PauseEasterEggScheduler {

    /**
     * Returns the easter egg type for [occurrenceIndex].
     *
     * - Occurrence 0 always returns [PauseEasterEggType.BOSTON_TERRIER_BUTTERFLY].
     * - Later occurrences pick randomly from entries not in the last 3 of [recentHistory].
     */
    fun nextEvent(
        occurrenceIndex: Int,
        recentHistory: List<PauseEasterEggType>,
        random: Random = Random.Default
    ): PauseEasterEggType {
        if (occurrenceIndex == 0) {
            return PauseEasterEggType.BOSTON_TERRIER_BUTTERFLY
        }
        val recent = recentHistory.takeLast(3).toSet()
        val candidates = PauseEasterEggType.entries.filterNot { it in recent }
        val pool = if (candidates.isEmpty()) PauseEasterEggType.entries else candidates
        return pool[random.nextInt(pool.size)]
    }
}

@Composable
fun PauseEasterEggOverlay(
    visible: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible || !enabled) {
        return
    }

    var activeEvent by remember { mutableStateOf<PauseEasterEggType?>(null) }
    val history = remember { mutableListOf<PauseEasterEggType>() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible, enabled) {
        if (!visible || !enabled) return@LaunchedEffect

        // First occurrence at the 5-minute total pause mark (1m slideshow + 4m wait).
        delay(PauseEasterEggTiming.PAUSE_EASTER_EGG_INITIAL_DELAY_MS)
        var occurrence = 0

        while (true) {
            val next = PauseEasterEggScheduler.nextEvent(occurrence, history)
            history.add(next)
            activeEvent = next
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = PauseEasterEggTiming.PAUSE_EASTER_EGG_DURATION_MS,
                    easing = LinearEasing
                )
            )
            activeEvent = null
            occurrence++

            delay(
                (PauseEasterEggTiming.PAUSE_EASTER_EGG_INTERVAL_MS -
                    PauseEasterEggTiming.PAUSE_EASTER_EGG_DURATION_MS).coerceAtLeast(1_000L)
            )
        }
    }

    val event = activeEvent ?: return
    val p = progress.value

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (event) {
                PauseEasterEggType.BOSTON_TERRIER_BUTTERFLY -> drawBostonTerrierButterfly(p)
                PauseEasterEggType.GOT_MINI_DRAGON -> drawMiniDragon(p)
                PauseEasterEggType.PRIDE_DISCO_PARADE -> drawPrideDiscoParade(p)
                PauseEasterEggType.BOSTON_TERRIER_SNORE_NAP -> drawBostonTerrierSnoreNap(p)
                PauseEasterEggType.HISTORICAL_MOON_LANDING -> drawMoonLanding(p)
                PauseEasterEggType.HISTORICAL_CAESAR_MARCH -> drawCaesarMarch(p)
                PauseEasterEggType.GOT_KING_BOSTON -> drawKingBoston(p)
                PauseEasterEggType.HISTORICAL_DA_VINCI_GLIDER -> drawDaVinciGlider(p)
            }
        }

        val captionAlpha = captionAlphaFor(p)
        if (captionAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(captionAlignmentFor(event))
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.45f * captionAlpha),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = captionFor(event),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = captionAlpha)
                )
            }
        }
    }
}

private fun captionAlphaFor(p: Float): Float = when {
    p < 0.10f -> p / 0.10f
    p > 0.85f -> ((1f - p) / 0.15f).coerceIn(0f, 1f)
    else -> 1f
}

private fun captionFor(type: PauseEasterEggType): String = when (type) {
    PauseEasterEggType.BOSTON_TERRIER_BUTTERFLY -> "*snort* ZOOMIES!"
    PauseEasterEggType.GOT_MINI_DRAGON -> "Dracarys... still paused"
    PauseEasterEggType.PRIDE_DISCO_PARADE -> "Pause Mode: Fabulous"
    PauseEasterEggType.BOSTON_TERRIER_SNORE_NAP -> "Boston Terrier power nap"
    PauseEasterEggType.HISTORICAL_MOON_LANDING -> "1969: One small pause for mankind"
    PauseEasterEggType.HISTORICAL_CAESAR_MARCH -> "44 BC: Et tu, Pause Button?"
    PauseEasterEggType.GOT_KING_BOSTON -> "Winter is coming... after snacks"
    PauseEasterEggType.HISTORICAL_DA_VINCI_GLIDER -> "1488: Da Vinci still buffering"
}

private fun captionAlignmentFor(type: PauseEasterEggType): Alignment = when (type) {
    PauseEasterEggType.GOT_MINI_DRAGON,
    PauseEasterEggType.PRIDE_DISCO_PARADE,
    PauseEasterEggType.HISTORICAL_DA_VINCI_GLIDER -> Alignment.TopCenter

    else -> Alignment.BottomCenter
}

private val TuxedoBlack = Color(0xFF1A1A1A)
private val TuxedoWhite = Color(0xFFF5F5F5)
private val RainbowColors = listOf(
    Color(0xFFE40303),
    Color(0xFFFF8C00),
    Color(0xFFFFED00),
    Color(0xFF008026),
    Color(0xFF004DFF),
    Color(0xFF750787)
)

private fun DrawScope.drawBostonTerrierButterfly(p: Float) {
    val stripY = size.height - 28.dp.toPx()
    val startX = -60.dp.toPx()
    val endX = size.width + 60.dp.toPx()
    val x = startX + (endX - startX) * p
    val bounce = sin(p * 24f * PI.toFloat()) * 4.dp.toPx()

    // Dust puffs behind the dog.
    for (i in 0..2) {
        val puffX = x - (18 + i * 10).dp.toPx()
        val puffAlpha = ((1f - p).coerceIn(0f, 1f) * 0.45f).coerceAtLeast(0.12f)
        drawCircle(
            color = Color.White.copy(alpha = puffAlpha),
            radius = (2.5f + i).dp.toPx(),
            center = Offset(puffX, stripY + 6.dp.toPx())
        )
    }

    // Butterfly fluttering ahead of the dog.
    val butterflyX = x + 36.dp.toPx()
    val butterflyY = stripY - 22.dp.toPx() + sin(p * 30f * PI.toFloat()) * 6.dp.toPx()
    drawButterfly(Offset(butterflyX, butterflyY), p)

    // Boston Terrier body.
    val bodyCenter = Offset(x, stripY - 8.dp.toPx() + bounce)
    drawOval(
        color = TuxedoBlack,
        topLeft = Offset(bodyCenter.x - 14.dp.toPx(), bodyCenter.y - 8.dp.toPx()),
        size = Size(28.dp.toPx(), 16.dp.toPx())
    )
    // White tuxedo chest.
    drawOval(
        color = TuxedoWhite,
        topLeft = Offset(bodyCenter.x - 4.dp.toPx(), bodyCenter.y - 4.dp.toPx()),
        size = Size(12.dp.toPx(), 10.dp.toPx())
    )
    // Head.
    val headCenter = Offset(bodyCenter.x + 12.dp.toPx(), bodyCenter.y - 6.dp.toPx())
    drawCircle(color = TuxedoBlack, radius = 8.dp.toPx(), center = headCenter)
    // White muzzle.
    drawCircle(
        color = TuxedoWhite,
        radius = 4.dp.toPx(),
        center = Offset(headCenter.x + 3.dp.toPx(), headCenter.y + 2.dp.toPx())
    )
    // Perky pointed bat ears.
    val earPath = Path().apply {
        moveTo(headCenter.x - 4.dp.toPx(), headCenter.y - 6.dp.toPx())
        lineTo(headCenter.x - 2.dp.toPx(), headCenter.y - 16.dp.toPx())
        lineTo(headCenter.x + 2.dp.toPx(), headCenter.y - 6.dp.toPx())
        close()
    }
    drawPath(earPath, TuxedoBlack)
    val earPath2 = Path().apply {
        moveTo(headCenter.x + 2.dp.toPx(), headCenter.y - 6.dp.toPx())
        lineTo(headCenter.x + 6.dp.toPx(), headCenter.y - 15.dp.toPx())
        lineTo(headCenter.x + 8.dp.toPx(), headCenter.y - 5.dp.toPx())
        close()
    }
    drawPath(earPath2, TuxedoBlack)
    // Eye.
    drawCircle(
        color = Color.White,
        radius = 1.5.dp.toPx(),
        center = Offset(headCenter.x + 2.dp.toPx(), headCenter.y - 1.dp.toPx())
    )
    // Wiggly stub tail.
    val tailWiggle = sin(p * 40f * PI.toFloat()) * 3.dp.toPx()
    drawLine(
        color = TuxedoBlack,
        start = Offset(bodyCenter.x - 14.dp.toPx(), bodyCenter.y - 2.dp.toPx()),
        end = Offset(bodyCenter.x - 20.dp.toPx(), bodyCenter.y - 8.dp.toPx() + tailWiggle),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Running legs.
    val legPhase = sin(p * 40f * PI.toFloat())
    drawLine(
        color = TuxedoBlack,
        start = Offset(bodyCenter.x - 6.dp.toPx(), bodyCenter.y + 6.dp.toPx()),
        end = Offset(bodyCenter.x - 6.dp.toPx() + legPhase * 4.dp.toPx(), bodyCenter.y + 14.dp.toPx()),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = TuxedoBlack,
        start = Offset(bodyCenter.x + 6.dp.toPx(), bodyCenter.y + 6.dp.toPx()),
        end = Offset(bodyCenter.x + 6.dp.toPx() - legPhase * 4.dp.toPx(), bodyCenter.y + 14.dp.toPx()),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawButterfly(center: Offset, p: Float) {
    val flap = sin(p * 60f * PI.toFloat()) * 0.55f + 0.45f
    val wingColor = RainbowColors[(p * 6f).toInt() % RainbowColors.size]
    drawOval(
        color = wingColor,
        topLeft = Offset(center.x - 8.dp.toPx() * flap, center.y - 5.dp.toPx()),
        size = Size(7.dp.toPx() * flap, 10.dp.toPx())
    )
    drawOval(
        color = wingColor,
        topLeft = Offset(center.x + 1.dp.toPx(), center.y - 5.dp.toPx()),
        size = Size(7.dp.toPx() * flap, 10.dp.toPx())
    )
    drawLine(
        color = TuxedoBlack,
        start = Offset(center.x, center.y - 4.dp.toPx()),
        end = Offset(center.x, center.y + 4.dp.toPx()),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawMiniDragon(p: Float) {
    val x = size.width * (0.05f + 0.9f * p)
    val y = 46.dp.toPx() + sin(p * PI * 4f).toFloat() * 8.dp.toPx()
    val flap = sin(p * PI * 14f).toFloat()
    val wingSpan = 16.dp.toPx()
    val bodyR = 5.dp.toPx()

    drawPath(Path().apply {
        moveTo(x, y)
        lineTo(x - wingSpan, y - wingSpan * (0.6f + 0.4f * flap))
        lineTo(x - wingSpan * 0.4f, y - wingSpan * 0.2f)
        close()
    }, TuxedoBlack)
    drawPath(Path().apply {
        moveTo(x, y)
        lineTo(x + wingSpan, y - wingSpan * (0.6f + 0.4f * flap))
        lineTo(x + wingSpan * 0.4f, y - wingSpan * 0.2f)
        close()
    }, TuxedoBlack)
    drawOval(TuxedoBlack, topLeft = Offset(x - bodyR, y - bodyR * 0.7f), size = Size(bodyR * 2f, bodyR * 1.4f))
    drawCircle(TuxedoBlack, radius = bodyR * 0.7f, center = Offset(x + bodyR * 1.2f, y - bodyR * 0.3f))
    drawCircle(Color(0xFFFFD54F), radius = bodyR * 0.18f, center = Offset(x + bodyR * 1.5f, y - bodyR * 0.45f))

    val puff = (p * 6f) % 1f
    val fx = x + bodyR * 2.2f + puff * 12.dp.toPx()
    val fy = y - bodyR * 0.2f - puff * 4.dp.toPx()
    val fr = 3.5.dp.toPx() * (1f - puff * 0.55f)
    val flameColor = if (puff < 0.5f) Color(0xFFFF8A65) else Color(0xFFFF80AB)
    drawCircle(flameColor.copy(alpha = 1f - puff * 0.7f), radius = fr, center = Offset(fx, fy))
    drawCircle(flameColor.copy(alpha = (1f - puff) * 0.6f), radius = fr * 0.6f, center = Offset(fx + fr * 0.4f, fy - fr * 0.5f))
}

private fun DrawScope.drawPrideDiscoParade(p: Float) {
    val y = 48.dp.toPx()
    val trailLen = size.width * 0.32f
    val headX = size.width * (0.12f + 0.76f * p)
    val stripeH = 3.dp.toPx()
    RainbowColors.forEachIndexed { i, color ->
        val offsetY = y + (i - 2.5f) * stripeH
        val shimmer = 0.55f + 0.45f * sin(p * PI * 8f + i * 0.9f).toFloat()
        drawLine(
            color = color.copy(alpha = shimmer),
            start = Offset(headX - trailLen, offsetY),
            end = Offset(headX, offsetY),
            strokeWidth = stripeH * 0.9f,
            cap = StrokeCap.Round
        )
    }

    val ballR = 8.dp.toPx()
    val ballCenter = Offset(headX + ballR * 1.4f, y)
    drawCircle(Color(0xFFB0BEC5), radius = ballR, center = ballCenter)
    drawCircle(Color(0xFFECEFF1), radius = ballR * 0.75f, center = ballCenter)
    val facets = 6
    repeat(facets) { i ->
        val angle = p * 360f + i * (360f / facets)
        val rad = angle * PI.toFloat() / 180f
        val fx = ballCenter.x + cos(rad) * ballR * 0.55f
        val fy = ballCenter.y + sin(rad) * ballR * 0.55f
        val sparkle = 0.4f + 0.6f * sin(p * PI * 10f + i).toFloat().coerceAtLeast(0f)
        drawCircle(Color.White.copy(alpha = sparkle), radius = ballR * 0.16f, center = Offset(fx, fy))
    }
    drawLine(
        color = Color(0xFF90A4AE),
        start = Offset(ballCenter.x, ballCenter.y - ballR),
        end = Offset(ballCenter.x, ballCenter.y - ballR * 2.1f),
        strokeWidth = 1.5.dp.toPx()
    )
}

private fun DrawScope.drawBostonTerrierSnoreNap(p: Float) {
    val baseY = size.height - 26.dp.toPx()
    val bodyR = 9.dp.toPx()
    val sprintIn = p < 0.35f
    val nap = p in 0.35f..0.72f
    val x = when {
        sprintIn -> size.width * (0.05f + 0.45f * (p / 0.35f))
        nap -> size.width * 0.50f
        else -> size.width * (0.50f + 0.52f * ((p - 0.72f) / 0.28f))
    }
    val bob = if (!nap) sin(p * PI * 20f).toFloat() * 2.dp.toPx() else 0f
    val cy = baseY - bodyR + bob

    drawCircle(TuxedoBlack, radius = bodyR, center = Offset(x, cy))
    drawCircle(TuxedoWhite, radius = bodyR * 0.55f, center = Offset(x, cy + bodyR * 0.15f))
    val headX = if (nap) x - bodyR * 0.7f else x + bodyR * 0.9f
    drawCircle(TuxedoBlack, radius = bodyR * 0.55f, center = Offset(headX, cy - bodyR * 0.35f))
    drawCircle(TuxedoWhite, radius = bodyR * 0.28f, center = Offset(headX + bodyR * 0.15f, cy - bodyR * 0.25f))
    drawCircle(TuxedoBlack, radius = bodyR * 0.12f, center = Offset(headX + bodyR * 0.25f, cy - bodyR * 0.35f))
    drawCircle(TuxedoBlack, radius = bodyR * 0.22f, center = Offset(headX - bodyR * 0.35f, cy - bodyR * 0.75f))
    drawCircle(TuxedoBlack, radius = bodyR * 0.22f, center = Offset(headX + bodyR * 0.35f, cy - bodyR * 0.75f))

    if (nap) {
        val napP = (p - 0.35f) / 0.37f
        repeat(3) { i ->
            val bubbleP = ((napP * 2f + i * 0.33f) % 1f)
            val bx = x + bodyR * 0.6f + bubbleP * 14.dp.toPx()
            val by = cy - bodyR * 1.2f - bubbleP * 18.dp.toPx()
            val br = 2.dp.toPx() + bubbleP * 3.dp.toPx()
            drawCircle(
                color = Color.White.copy(alpha = (1f - bubbleP) * 0.75f),
                radius = br,
                center = Offset(bx, by)
            )
        }
    }
}

private fun DrawScope.drawMoonLanding(p: Float) {
    val baseY = size.height - 26.dp.toPx()
    val x = size.width * (0.08f + 0.84f * p)
    val hop = abs(sin(p * PI * 7f).toFloat()) * 14.dp.toPx()
    val cy = baseY - hop
    val suitR = 6.dp.toPx()

    // Backpack + spacesuit body.
    drawRoundRect(
        color = Color(0xFFCFD8DC),
        topLeft = Offset(x - suitR * 1.4f, cy - suitR * 1.5f),
        size = Size(suitR * 0.7f, suitR * 1.6f),
        cornerRadius = CornerRadius(suitR * 0.25f)
    )
    drawRoundRect(
        color = TuxedoWhite,
        topLeft = Offset(x - suitR, cy - suitR * 1.6f),
        size = Size(suitR * 2f, suitR * 2.2f),
        cornerRadius = CornerRadius(suitR * 0.5f)
    )
    // Helmet + golden visor.
    drawCircle(TuxedoWhite, radius = suitR * 0.85f, center = Offset(x, cy - suitR * 2.2f))
    drawOval(
        color = Color(0xFFFFB300),
        topLeft = Offset(x - suitR * 0.55f, cy - suitR * 2.45f),
        size = Size(suitR * 1.1f, suitR * 0.75f)
    )
    // Legs.
    drawLine(TuxedoWhite, Offset(x - suitR * 0.4f, cy + suitR * 0.6f), Offset(x - suitR * 0.6f, cy + suitR * 1.3f), suitR * 0.5f, StrokeCap.Round)
    drawLine(TuxedoWhite, Offset(x + suitR * 0.4f, cy + suitR * 0.6f), Offset(x + suitR * 0.6f, cy + suitR * 1.3f), suitR * 0.5f, StrokeCap.Round)
    // Tiny 6-stripe rainbow flag.
    val flagX = x + suitR * 1.1f
    val flagY = cy - suitR * 1.8f
    drawLine(TuxedoWhite, Offset(flagX, flagY), Offset(flagX, flagY + suitR * 1.6f), 1.5.dp.toPx())
    val stripeH = 1.6.dp.toPx()
    val wave = sin(p * PI * 10f).toFloat() * 1.5.dp.toPx()
    RainbowColors.forEachIndexed { i, color ->
        drawLine(
            color = color,
            start = Offset(flagX, flagY + i * stripeH),
            end = Offset(flagX + suitR * 1.4f, flagY + i * stripeH + wave),
            strokeWidth = stripeH * 0.9f
        )
    }
}

private fun DrawScope.drawCaesarMarch(p: Float) {
    val baseY = size.height - 26.dp.toPx()
    val x = size.width * (0.08f + 0.84f * p)
    val step = sin(p * PI * 16f).toFloat()
    val bob = step * 1.5.dp.toPx()
    val cy = baseY - bob
    val bodyR = 6.dp.toPx()

    drawRoundRect(
        color = TuxedoWhite,
        topLeft = Offset(x - bodyR, cy - bodyR * 1.8f),
        size = Size(bodyR * 2f, bodyR * 2.4f),
        cornerRadius = CornerRadius(bodyR * 0.5f)
    )
    drawLine(
        color = Color(0xFFB71C1C),
        start = Offset(x - bodyR * 0.8f, cy - bodyR * 1.6f),
        end = Offset(x + bodyR * 0.8f, cy + bodyR * 0.4f),
        strokeWidth = bodyR * 0.45f,
        cap = StrokeCap.Round
    )
    drawCircle(Color(0xFFF5CBA7), radius = bodyR * 0.7f, center = Offset(x, cy - bodyR * 2.3f))
    val wreathR = bodyR * 0.85f
    val wreathCenter = Offset(x, cy - bodyR * 2.5f)
    repeat(5) { i ->
        val angle = (-PI * 0.8f + i * PI * 0.4f).toFloat()
        val lx = wreathCenter.x + cos(angle) * wreathR
        val ly = wreathCenter.y + sin(angle) * wreathR
        drawCircle(Color(0xFFFFD700), radius = bodyR * 0.18f, center = Offset(lx, ly))
    }
    drawLine(Color(0xFFF5CBA7), Offset(x - bodyR * 0.4f, cy + bodyR * 0.6f), Offset(x - bodyR * 0.5f + step * 2.dp.toPx(), cy + bodyR * 1.4f), bodyR * 0.4f, StrokeCap.Round)
    drawLine(Color(0xFFF5CBA7), Offset(x + bodyR * 0.4f, cy + bodyR * 0.6f), Offset(x + bodyR * 0.5f - step * 2.dp.toPx(), cy + bodyR * 1.4f), bodyR * 0.4f, StrokeCap.Round)
    val scrollX = x + bodyR * 1.3f
    val scrollY = cy - bodyR * 0.8f
    drawRoundRect(
        color = Color(0xFFFFF8E1),
        topLeft = Offset(scrollX, scrollY),
        size = Size(bodyR * 1.4f, bodyR * 0.7f),
        cornerRadius = CornerRadius(bodyR * 0.2f)
    )
    drawLine(Color(0xFFD7CCC8), Offset(scrollX, scrollY + bodyR * 0.35f), Offset(scrollX + bodyR * 1.4f, scrollY + bodyR * 0.35f), 1.dp.toPx())
}

private fun DrawScope.drawKingBoston(p: Float) {
    val baseY = size.height - 26.dp.toPx()
    val x = size.width * (0.08f + 0.84f * p)
    val strut = sin(p * PI * 14f).toFloat()
    val bob = strut * 2.dp.toPx()
    val cy = baseY - bob
    val bodyR = 9.dp.toPx()

    val capeWave = sin(p * PI * 10f).toFloat() * 3.dp.toPx()
    drawPath(Path().apply {
        moveTo(x - bodyR * 0.5f, cy - bodyR * 0.8f)
        lineTo(x - bodyR * 2.2f, cy + bodyR * 0.4f + capeWave)
        lineTo(x - bodyR * 1.8f, cy + bodyR * 1.2f + capeWave)
        lineTo(x - bodyR * 0.3f, cy + bodyR * 0.6f)
        close()
    }, Color(0xFFC62828))
    drawCircle(TuxedoBlack, radius = bodyR, center = Offset(x, cy))
    drawCircle(TuxedoWhite, radius = bodyR * 0.55f, center = Offset(x, cy + bodyR * 0.15f))
    val headX = x + bodyR * 0.85f
    val headY = cy - bodyR * 0.4f
    drawCircle(TuxedoBlack, radius = bodyR * 0.55f, center = Offset(headX, headY))
    drawCircle(TuxedoWhite, radius = bodyR * 0.28f, center = Offset(headX + bodyR * 0.15f, headY + bodyR * 0.1f))
    drawCircle(TuxedoBlack, radius = bodyR * 0.12f, center = Offset(headX + bodyR * 0.25f, headY))
    drawCircle(TuxedoBlack, radius = bodyR * 0.22f, center = Offset(headX - bodyR * 0.35f, headY - bodyR * 0.4f))
    drawCircle(TuxedoBlack, radius = bodyR * 0.22f, center = Offset(headX + bodyR * 0.35f, headY - bodyR * 0.4f))

    val crownBase = headY - bodyR * 0.75f
    val crownW = bodyR * 1.1f
    drawPath(Path().apply {
        moveTo(headX - crownW * 0.5f, crownBase)
        lineTo(headX - crownW * 0.5f, crownBase - bodyR * 0.5f)
        lineTo(headX - crownW * 0.25f, crownBase - bodyR * 0.2f)
        lineTo(headX, crownBase - bodyR * 0.65f)
        lineTo(headX + crownW * 0.25f, crownBase - bodyR * 0.2f)
        lineTo(headX + crownW * 0.5f, crownBase - bodyR * 0.5f)
        lineTo(headX + crownW * 0.5f, crownBase)
        close()
    }, Color(0xFFFFD54F))
}

private fun DrawScope.drawDaVinciGlider(p: Float) {
    val x = size.width * (0.06f + 0.88f * p)
    val y = 48.dp.toPx() + sin(p * PI * 3f).toFloat() * 7.dp.toPx()
    val flap = sin(p * PI * 12f).toFloat() * 7.dp.toPx()
    val wood = Color(0xFF8D6E63)
    val wingW = 18.dp.toPx()

    val wingColor = RainbowColors[(p * 6f).toInt() % RainbowColors.size].copy(alpha = 0.55f)
    drawPath(Path().apply {
        moveTo(x, y)
        lineTo(x - wingW, y - 10.dp.toPx() + flap)
        lineTo(x - wingW * 0.5f, y + 3.dp.toPx())
        close()
    }, wingColor)
    drawPath(Path().apply {
        moveTo(x, y)
        lineTo(x + wingW, y - 10.dp.toPx() + flap)
        lineTo(x + wingW * 0.5f, y + 3.dp.toPx())
        close()
    }, wingColor)
    drawLine(wood, Offset(x - 10.dp.toPx(), y + 2.dp.toPx()), Offset(x + 12.dp.toPx(), y + 2.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
    drawLine(wood, Offset(x, y), Offset(x - wingW, y - 10.dp.toPx() + flap), 1.5.dp.toPx(), StrokeCap.Round)
    drawLine(wood, Offset(x, y), Offset(x + wingW, y - 10.dp.toPx() + flap), 1.5.dp.toPx(), StrokeCap.Round)
}
