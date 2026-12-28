package com.nuvio.tv.ui.screens.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.nuvio.tv.core.music.DjConsoleTelemetry
import com.nuvio.tv.core.music.DjDeckId
import com.nuvio.tv.core.music.DjLightMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

private val LaserCyan = Color(0xFF00F0FF)
private val LaserMagenta = Color(0xFFFF1E8E)
private val LaserViolet = Color(0xFF8B5CF6)
private val LaserEmerald = Color(0xFF00FF87)
private val LaserGold = Color(0xFFFFB800)
private val LaserWhiteHot = Color(0xFFFFFFFF)

private const val MOTE_COUNT = 48
private const val FIXTURE_COUNT = 6

private fun opticalEnvelope(current: Float, target: Float, dt: Float, attack: Float, decay: Float): Float {
    return if (target > current) {
        current + (target - current) * (1f - exp(-attack * dt))
    } else {
        current * exp(-decay * dt)
    }
}

private fun stageHash01(seed: Int): Float {
    var x = seed * 374761393 + 668265263
    x = (x xor (x shr 13)) * 1274126177
    x = x xor (x shr 16)
    return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

/**
 * Full-bleed 60fps volumetric club lighting & RGB scanning laser stage driven by real DSP
 * audio envelopes (kick pulse, sub-bass, snare transients, hi-hat shimmer, and 16-band spectrum).
 *
 * Uses pre-allocated [Path]s and primitive buffers so draw passes stay allocation-light on Android TV.
 */
@Composable
fun ClubLaserStage(
    telemetry: DjConsoleTelemetry,
    modifier: Modifier = Modifier,
) {
    val liveTelemetry by rememberUpdatedState(telemetry)

    var smoothKick by remember { mutableFloatStateOf(0.15f) }
    var smoothSub by remember { mutableFloatStateOf(0.12f) }
    var smoothSnare by remember { mutableFloatStateOf(0f) }
    var smoothHiHat by remember { mutableFloatStateOf(0f) }
    var scanTime by remember { mutableFloatStateOf(0f) }
    var shockwavePhase by remember { mutableFloatStateOf(1f) }

    val conePath = remember { Path() }
    val coreConePath = remember { Path() }
    val liquidSkyPath = remember { Path() }

    // Pre-allocated deterministic atmospheric haze motes: [x, y, phase, speed, radius, seed]
    val motes = remember {
        FloatArray(MOTE_COUNT * 6).also { arr ->
            for (i in 0 until MOTE_COUNT) {
                val o = i * 6
                arr[o] = stageHash01(i * 11 + 1)
                arr[o + 1] = 0.08f + stageHash01(i * 11 + 2) * 0.86f
                arr[o + 2] = stageHash01(i * 11 + 3) * (2f * PI.toFloat())
                arr[o + 3] = 0.14f + stageHash01(i * 11 + 4) * 0.36f
                arr[o + 4] = 1.2f + stageHash01(i * 11 + 5) * 2.5f
                arr[o + 5] = stageHash01(i * 11 + 6)
            }
        }
    }

    LaunchedEffect(Unit) {
        var lastMs = 0L
        var prevBeatNum = -1
        while (true) {
            withFrameMillis { frameMs ->
                val dt = if (lastMs == 0L) 0.016f else ((frameMs - lastMs) / 1000f).coerceIn(0.001f, 0.05f)
                lastMs = frameMs

                val t = liveTelemetry
                val bpmFactor = (t.masterBpm.coerceIn(70f, 185f) / 124f)
                val speedMult = if (t.isMixing) 1.35f else if (t.isPreparing) 1.15f else 1.0f
                scanTime += dt * bpmFactor * speedMult

                val isPlaying = t.deckA.isPlaying || t.deckB.isPlaying
                val bootPulse = if (t.isPreparing && !isPlaying) {
                    (0.32f + 0.25f * sin(scanTime * 3.8f)).coerceIn(0.1f, 0.65f)
                } else {
                    0f
                }

                val kickTarget = if (isPlaying) t.clubLightPulse.coerceIn(0f, 1f) else bootPulse
                val subTarget = if (isPlaying) t.subBassEnergy.coerceIn(0f, 1f) else bootPulse * 0.65f
                val snareTarget = if (isPlaying) t.snareTransient.coerceIn(0f, 1f) else 0f
                val hiHatTarget = if (isPlaying) t.hiHatShimmer.coerceIn(0f, 1f) else bootPulse * 0.35f

                smoothKick = opticalEnvelope(smoothKick, kickTarget, dt, attack = 32f, decay = 6.5f)
                smoothSub = opticalEnvelope(smoothSub, subTarget, dt, attack = 20f, decay = 4.2f)
                smoothSnare = opticalEnvelope(smoothSnare, snareTarget, dt, attack = 48f, decay = 13f)
                smoothHiHat = opticalEnvelope(smoothHiHat, hiHatTarget, dt, attack = 40f, decay = 14f)

                // Trigger subtle bass shockwave ring on Beat 1 or heavy kick transient
                if (isPlaying && ((t.beatNumber == 1 && prevBeatNum != 1) || (kickTarget > 0.86f && shockwavePhase > 0.65f))) {
                    shockwavePhase = 0f
                }
                prevBeatNum = t.beatNumber
                if (shockwavePhase < 1f) {
                    shockwavePhase = (shockwavePhase + dt * (1.25f * bpmFactor)).coerceAtMost(1f)
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val t = telemetry
        val lightMode = t.lightMode
        val isMixing = t.isMixing
        val activeDeck = t.activeDeck
        val phraseBar = t.phraseBar
        val beatNumber = t.beatNumber
        val spectrum = t.spectrumBands

        val primaryColor = if (activeDeck == DjDeckId.A) LaserCyan else LaserMagenta
        val secondaryColor = if (activeDeck == DjDeckId.A) LaserMagenta else LaserCyan
        val accentColor = when {
            isMixing && beatNumber % 2 == 1 -> LaserGold
            isMixing -> LaserEmerald
            phraseBar % 4 == 0 -> LaserViolet
            else -> secondaryColor
        }

        // ---- 1. Deep Obsidian Club Backdrop ----
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF020308),
                    Color(0xFF060914),
                    Color(0xFF0A0D1C),
                    Color(0xFF03040A),
                ),
            ),
            size = size,
        )

        // ---- 2. Sub-Bass Breathing Stage Depth Glow ----
        val modeIntensity = when (lightMode) {
            DjLightMode.LASER_SHOW -> 1.0f
            DjLightMode.CLUB_PULSE -> 0.88f
            DjLightMode.DEEP_HAZE -> 0.65f
        }
        val stageBreath = (0.38f + 0.62f * smoothSub) * modeIntensity
        val glowRadius = max(w, h) * (0.48f + 0.14f * smoothSub)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LaserCyan.copy(alpha = (0.20f * stageBreath * if (activeDeck == DjDeckId.A || isMixing) 1.25f else 0.65f).coerceIn(0f, 0.35f)),
                    LaserCyan.copy(alpha = 0.05f * stageBreath),
                    Color.Transparent,
                ),
                center = Offset(w * 0.18f, h * 0.56f),
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = Offset(w * 0.18f, h * 0.56f),
            blendMode = BlendMode.Plus,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LaserMagenta.copy(alpha = (0.20f * stageBreath * if (activeDeck == DjDeckId.B || isMixing) 1.25f else 0.65f).coerceIn(0f, 0.35f)),
                    LaserMagenta.copy(alpha = 0.05f * stageBreath),
                    Color.Transparent,
                ),
                center = Offset(w * 0.82f, h * 0.56f),
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = Offset(w * 0.82f, h * 0.56f),
            blendMode = BlendMode.Plus,
        )

        // Center sub-bass drop halo behind mixer console
        val centerAlpha = ((0.10f + 0.24f * smoothKick + if (isMixing) 0.08f else 0f) * modeIntensity).coerceIn(0f, 0.38f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (isMixing) LaserGold else LaserViolet).copy(alpha = centerAlpha),
                    Color.Transparent,
                ),
                center = Offset(w * 0.5f, h * 0.46f),
                radius = w * (0.26f + 0.10f * smoothKick),
            ),
            radius = w * (0.26f + 0.10f * smoothKick),
            center = Offset(w * 0.5f, h * 0.46f),
            blendMode = BlendMode.Plus,
        )

        // Subtle expanding kick pressure shockwave ring behind center mixer
        if (shockwavePhase < 0.98f && lightMode != DjLightMode.DEEP_HAZE) {
            val inv = 1f - shockwavePhase
            val ringR = w * (0.08f + shockwavePhase * 0.42f)
            drawCircle(
                color = primaryColor.copy(alpha = (inv * inv * 0.26f * (0.5f + smoothKick * 0.5f)).coerceIn(0f, 0.32f)),
                radius = ringR,
                center = Offset(w * 0.5f, h * 0.46f),
                style = Stroke(width = (3.5f + 5f * inv)),
                blendMode = BlendMode.Plus,
            )
        }

        // ---- 3. Overhead Industrial Lighting Truss & Fixtures ----
        val trussH = (h * 0.036f).coerceIn(18f, 34f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A0D16), Color(0xFF03040A)),
            ),
            topLeft = Offset.Zero,
            size = Size(w, trussH),
        )
        val braceSteps = 28
        val stepW = w / braceSteps
        for (i in 0 until braceSteps) {
            val x0 = i * stepW
            drawLine(
                color = Color(0xFF171C2B),
                start = Offset(x0, 0f),
                end = Offset(x0 + stepW * 0.5f, trussH),
                strokeWidth = 1.2f,
            )
            drawLine(
                color = Color(0xFF121624),
                start = Offset(x0 + stepW * 0.5f, trussH),
                end = Offset(x0 + stepW, 0f),
                strokeWidth = 1.2f,
            )
        }
        drawLine(
            color = Color(0xFF232B40),
            start = Offset(0f, trussH),
            end = Offset(w, trussH),
            strokeWidth = 1.8f,
        )

        val originY = trussH + 2f

        // ---- 4. Six Volumetric Moving-Head Spotlight Cones ----
        val coneLen = h * 1.12f
        val phraseOffset = phraseBar * 0.52f
        val fixtureSpacing = w / (FIXTURE_COUNT + 1).toFloat()

        for (i in 0 until FIXTURE_COUNT) {
            val fx = fixtureSpacing * (i + 1)
            val isLeftBank = i < 3
            val bankSign = if (isLeftBank) 1f else -1f

            // Draw fixture pod on truss
            drawRoundRect(
                color = Color(0xFF111624),
                topLeft = Offset(fx - 14f, trussH * 0.25f),
                size = Size(28f, trussH * 0.85f),
                cornerRadius = CornerRadius(4f, 4f),
            )

            // Smooth synchronized pan choreography + crisscross during mix
            val baseSweep = sin(scanTime * 0.72f + i * 0.88f + phraseOffset) * (0.36f + 0.16f * smoothKick)
            val mixCross = if (isMixing) {
                bankSign * (0.28f + 0.22f * sin(scanTime * 1.35f + i * 0.5f))
            } else {
                bankSign * 0.08f
            }
            val angle = (baseSweep + mixCross).coerceIn(-0.82f, 0.82f)
            val spreadW = w * (0.095f + 0.065f * smoothKick + if (isMixing) 0.025f else 0f)

            val endX = fx + sin(angle) * coneLen
            val endY = originY + cos(angle) * coneLen
            val perpX = cos(angle)
            val perpY = -sin(angle)
            val halfW = spreadW * 0.5f

            val fixtureColor = when {
                isMixing && (i == 2 || i == 3) -> LaserGold
                i % 3 == 0 -> primaryColor
                i % 3 == 1 -> accentColor
                else -> LaserViolet
            }

            val beatBoost = if ((beatNumber - 1) % 3 == i % 3) 1.28f else 0.85f
            val coneAlpha = ((0.09f + 0.17f * smoothKick + 0.05f * smoothSub) * beatBoost * modeIntensity)
                .coerceIn(0.03f, 0.34f)

            // Outer volumetric atmospheric cone
            conePath.reset()
            conePath.moveTo(fx - 5f, originY)
            conePath.lineTo(fx + 5f, originY)
            conePath.lineTo(endX + perpX * halfW, endY + perpY * halfW)
            conePath.lineTo(endX - perpX * halfW, endY - perpY * halfW)
            conePath.close()

            drawPath(
                path = conePath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        fixtureColor.copy(alpha = coneAlpha),
                        fixtureColor.copy(alpha = coneAlpha * 0.40f),
                        fixtureColor.copy(alpha = coneAlpha * 0.10f),
                        Color.Transparent,
                    ),
                    start = Offset(fx, originY),
                    end = Offset(endX, endY),
                ),
                blendMode = BlendMode.Plus,
            )

            // Crisp inner core beam
            val coreHalfW = halfW * 0.30f
            coreConePath.reset()
            coreConePath.moveTo(fx - 2f, originY)
            coreConePath.lineTo(fx + 2f, originY)
            coreConePath.lineTo(endX + perpX * coreHalfW, endY + perpY * coreHalfW)
            coreConePath.lineTo(endX - perpX * coreHalfW, endY - perpY * coreHalfW)
            coreConePath.close()

            drawPath(
                path = coreConePath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        LaserWhiteHot.copy(alpha = (coneAlpha * 1.15f).coerceIn(0f, 0.45f)),
                        fixtureColor.copy(alpha = (coneAlpha * 0.55f).coerceIn(0f, 0.28f)),
                        Color.Transparent,
                    ),
                    start = Offset(fx, originY),
                    end = Offset(endX, endY),
                ),
                blendMode = BlendMode.Plus,
            )

            // Optical lens glow at fixture aperture + snare strobe pop
            val lensR = 7f + 7f * smoothKick + 12f * smoothSnare
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LaserWhiteHot.copy(alpha = (0.45f + 0.45f * smoothKick + 0.35f * smoothSnare).coerceIn(0f, 0.95f)),
                        fixtureColor.copy(alpha = (0.35f + 0.30f * smoothKick).coerceIn(0f, 0.75f)),
                        Color.Transparent,
                    ),
                    center = Offset(fx, originY),
                    radius = lensR,
                ),
                radius = lensR,
                center = Offset(fx, originY),
                blendMode = BlendMode.Plus,
            )
        }

        // ---- 5. Three High-Powered Overhead RGB Club Laser Projectors ----
        val raysPerProjector = when (lightMode) {
            DjLightMode.LASER_SHOW -> if (isMixing) 7 else 5
            DjLightMode.CLUB_PULSE -> 3
            DjLightMode.DEEP_HAZE -> 0
        }
        val laserPower = when (lightMode) {
            DjLightMode.LASER_SHOW -> 1.0f
            DjLightMode.CLUB_PULSE -> 0.58f
            DjLightMode.DEEP_HAZE -> 0f
        }

        if (raysPerProjector > 0) {
            val projectorCount = 3
            val laserLen = max(w, h) * 1.28f
            for (p in 0 until projectorCount) {
                val px = when (p) {
                    0 -> w * 0.14f
                    1 -> w * 0.50f
                    else -> w * 0.86f
                }

                // Laser projector housing
                drawRoundRect(
                    color = Color(0xFF0D111D),
                    topLeft = Offset(px - 22f, trussH * 0.15f),
                    size = Size(44f, trussH * 0.95f),
                    cornerRadius = CornerRadius(5f, 5f),
                )

                val laserColor = when {
                    isMixing && p == 1 -> LaserGold
                    p == 0 -> LaserCyan
                    p == 1 -> if (beatNumber % 2 == 0) LaserEmerald else LaserViolet
                    else -> LaserMagenta
                }

                // Fan center aim & spread dynamically driven by beat + kick + scanTime
                val baseAim = when (p) {
                    0 -> 0.34f + sin(scanTime * 1.15f + phraseOffset) * 0.28f
                    1 -> sin(scanTime * 0.95f + phraseOffset * 0.7f) * 0.42f
                    else -> -0.34f - sin(scanTime * 1.15f + phraseOffset) * 0.28f
                }
                val fanSpread = (0.34f + 0.36f * smoothKick + if (isMixing) 0.16f else 0f)
                val halfRays = (raysPerProjector - 1) / 2f

                // Projector origin optical star flare
                val flareR = 14f + 16f * smoothKick + 14f * smoothSnare
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LaserWhiteHot.copy(alpha = (0.72f * laserPower).coerceIn(0f, 0.95f)),
                            laserColor.copy(alpha = (0.48f * laserPower).coerceIn(0f, 0.70f)),
                            Color.Transparent,
                        ),
                        center = Offset(px, originY),
                        radius = flareR,
                    ),
                    radius = flareR,
                    center = Offset(px, originY),
                    blendMode = BlendMode.Plus,
                )

                for (r in 0 until raysPerProjector) {
                    val normIdx = if (halfRays > 0f) (r - halfRays) / halfRays else 0f
                    val specIdx = ((p * 5 + r * 2) % max(1, spectrum.size))
                    val bandBoost = spectrum.getOrNull(specIdx) ?: smoothKick

                    // Subtle scanning micro-oscillation per ray for authentic galvo-mirror look
                    val galvoJitter = sin(scanTime * 3.4f + r * 1.7f + p * 2.1f) * 0.028f * (0.4f + smoothSnare)
                    val rayAngle = (baseAim + normIdx * fanSpread + galvoJitter).coerceIn(-1.18f, 1.18f)

                    val rx = px + sin(rayAngle) * laserLen
                    val ry = originY + cos(rayAngle) * laserLen

                    val rayAlpha = ((0.22f + 0.48f * smoothKick + 0.24f * bandBoost + 0.18f * smoothSnare) * laserPower)
                        .coerceIn(0.08f, 0.92f)

                    // Pass 1: Wide volumetric fog scatter halo
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                laserColor.copy(alpha = rayAlpha * 0.30f),
                                laserColor.copy(alpha = rayAlpha * 0.14f),
                                Color.Transparent,
                            ),
                            start = Offset(px, originY),
                            end = Offset(rx, ry),
                        ),
                        start = Offset(px, originY),
                        end = Offset(rx, ry),
                        strokeWidth = 18f + 10f * smoothKick,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus,
                    )

                    // Pass 2: Saturated mid laser beam
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                laserColor.copy(alpha = rayAlpha * 0.82f),
                                laserColor.copy(alpha = rayAlpha * 0.46f),
                                Color.Transparent,
                            ),
                            start = Offset(px, originY),
                            end = Offset(rx, ry),
                        ),
                        start = Offset(px, originY),
                        end = Offset(rx, ry),
                        strokeWidth = 4.6f + 2.4f * smoothKick,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus,
                    )

                    // Pass 3: Razor-sharp white-hot optical core filament
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                LaserWhiteHot.copy(alpha = (rayAlpha * 0.95f).coerceIn(0f, 0.95f)),
                                LaserWhiteHot.copy(alpha = rayAlpha * 0.40f),
                                Color.Transparent,
                            ),
                            start = Offset(px, originY),
                            end = Offset(rx, ry),
                        ),
                        start = Offset(px, originY),
                        end = Offset(rx, ry),
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus,
                    )
                }
            }

            // Sweeping "Liquid Sky" horizontal laser sheet during active transitions or peak drops
            if (lightMode == DjLightMode.LASER_SHOW && (isMixing || smoothKick > 0.62f)) {
                val sheetY = h * (0.24f + 0.14f * sin(scanTime * 1.45f))
                val tilt = h * 0.09f * cos(scanTime * 1.15f)
                val sheetAlpha = ((if (isMixing) 0.24f else 0.13f) * (0.5f + smoothKick * 0.5f)).coerceIn(0f, 0.30f)
                val sheetColor = if (isMixing) LaserGold else primaryColor

                liquidSkyPath.reset()
                liquidSkyPath.moveTo(0f, sheetY - tilt)
                liquidSkyPath.lineTo(w, sheetY + tilt)
                liquidSkyPath.lineTo(w, sheetY + tilt + 34f + 22f * smoothKick)
                liquidSkyPath.lineTo(0f, sheetY - tilt + 34f + 22f * smoothKick)
                liquidSkyPath.close()

                drawPath(
                    path = liquidSkyPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            sheetColor.copy(alpha = sheetAlpha),
                            Color.Transparent,
                        ),
                        startY = sheetY - abs(tilt),
                        endY = sheetY + abs(tilt) + 56f,
                    ),
                    blendMode = BlendMode.Plus,
                )
                drawLine(
                    color = LaserWhiteHot.copy(alpha = (sheetAlpha * 1.4f).coerceIn(0f, 0.52f)),
                    start = Offset(0f, sheetY - tilt),
                    end = Offset(w, sheetY + tilt),
                    strokeWidth = 1.6f,
                    blendMode = BlendMode.Plus,
                )
            }
        }

        // ---- 6. Atmospheric Floor Haze & Drifting Light-Caught Dust Motes ----
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    primaryColor.copy(alpha = (0.04f + 0.08f * smoothSub) * modeIntensity),
                    secondaryColor.copy(alpha = (0.05f + 0.09f * smoothKick) * modeIntensity),
                ),
                startY = h * 0.55f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.55f),
            size = Size(w, h * 0.45f),
            blendMode = BlendMode.Plus,
        )

        val shimmerBoost = 0.35f + 0.65f * smoothHiHat + 0.30f * smoothKick
        for (i in 0 until MOTE_COUNT) {
            val o = i * 6
            val baseX = motes[o]
            val baseY = motes[o + 1]
            val phase = motes[o + 2]
            val spd = motes[o + 3]
            val r = motes[o + 4]
            val seed = motes[o + 5]

            val mx = ((baseX + sin(scanTime * spd + phase) * 0.045f + scanTime * 0.004f * spd) % 1f).let {
                if (it < 0f) it + 1f else it
            } * w
            val my = ((baseY - scanTime * 0.014f * spd + cos(scanTime * spd * 0.8f + phase) * 0.02f) % 1f).let {
                if (it < 0f) it + 1f else it
            } * h

            val twinkle = (0.35f + 0.65f * (0.5f + 0.5f * sin(scanTime * (2.6f + seed * 4f) + phase)))
            val moteAlpha = (0.12f + 0.38f * twinkle * shimmerBoost * modeIntensity).coerceIn(0f, 0.72f)
            val moteColor = when {
                seed < 0.35f -> primaryColor
                seed < 0.68f -> accentColor
                else -> LaserWhiteHot
            }
            drawCircle(
                color = moteColor.copy(alpha = moteAlpha),
                radius = r * (0.85f + 0.45f * smoothHiHat),
                center = Offset(mx, my),
                blendMode = BlendMode.Plus,
            )
        }
    }
}
