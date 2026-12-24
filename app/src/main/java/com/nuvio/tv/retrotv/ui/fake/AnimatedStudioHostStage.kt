package com.nuvio.tv.retrotv.ui.fake

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.nuvio.tv.R
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

enum class StudioHostId {
    GRAHAM,
    NADINE,
    STORMY,
    MICKEY,
    MAZEL,
    JAX,
    ZARA,
    ELLA
}

enum class StudioHostPose {
    NEUTRAL,
    SMILE,
    POINT
}

private data class HostFrameSet(
    @DrawableRes val closed: Int,
    @DrawableRes val mid: Int,
    @DrawableRes val open: Int,
    @DrawableRes val oo: Int,
    @DrawableRes val ee: Int,
    @DrawableRes val blink: Int,
    @DrawableRes val smile: Int? = null,
    @DrawableRes val pointClosed: Int? = null,
    @DrawableRes val pointMid: Int? = null,
    @DrawableRes val pointOpen: Int? = null,
    @DrawableRes val pointBlink: Int? = null
)

private fun framesFor(host: StudioHostId): HostFrameSet = when (host) {
    StudioHostId.GRAHAM -> HostFrameSet(
        closed = R.drawable.knn_anchor_graham_closed,
        mid = R.drawable.knn_anchor_graham_mid,
        open = R.drawable.knn_anchor_graham_open,
        oo = R.drawable.knn_anchor_graham_oo,
        ee = R.drawable.knn_anchor_graham_ee,
        blink = R.drawable.knn_anchor_graham_blink,
        smile = R.drawable.knn_anchor_graham_smile
    )
    StudioHostId.NADINE -> HostFrameSet(
        closed = R.drawable.knn_anchor_nadine_closed,
        mid = R.drawable.knn_anchor_nadine_mid,
        open = R.drawable.knn_anchor_nadine_open,
        oo = R.drawable.knn_anchor_nadine_oo,
        ee = R.drawable.knn_anchor_nadine_ee,
        blink = R.drawable.knn_anchor_nadine_blink,
        smile = R.drawable.knn_anchor_nadine_smile
    )
    StudioHostId.STORMY -> HostFrameSet(
        closed = R.drawable.retro_host_stormy_closed,
        mid = R.drawable.retro_host_stormy_mid,
        open = R.drawable.retro_host_stormy_open,
        oo = R.drawable.retro_host_stormy_oo,
        ee = R.drawable.retro_host_stormy_ee,
        blink = R.drawable.retro_host_stormy_blink,
        pointClosed = R.drawable.retro_host_stormy_point_closed,
        pointMid = R.drawable.retro_host_stormy_point_mid,
        pointOpen = R.drawable.retro_host_stormy_point_open,
        pointBlink = R.drawable.retro_host_stormy_point_blink
    )
    StudioHostId.MICKEY -> HostFrameSet(
        closed = R.drawable.retro_host_mickey_closed,
        mid = R.drawable.retro_host_mickey_mid,
        open = R.drawable.retro_host_mickey_open,
        oo = R.drawable.retro_host_mickey_oo,
        ee = R.drawable.retro_host_mickey_ee,
        blink = R.drawable.retro_host_mickey_blink
    )
    StudioHostId.MAZEL -> HostFrameSet(
        closed = R.drawable.retro_host_mazel_closed,
        mid = R.drawable.retro_host_mazel_mid,
        open = R.drawable.retro_host_mazel_open,
        oo = R.drawable.retro_host_mazel_oo,
        ee = R.drawable.retro_host_mazel_ee,
        blink = R.drawable.retro_host_mazel_blink
    )
    StudioHostId.JAX -> HostFrameSet(
        closed = R.drawable.retro_host_jax_closed,
        mid = R.drawable.retro_host_jax_mid,
        open = R.drawable.retro_host_jax_open,
        oo = R.drawable.retro_host_jax_oo,
        ee = R.drawable.retro_host_jax_ee,
        blink = R.drawable.retro_host_jax_blink,
        smile = R.drawable.retro_host_jax_smile
    )
    StudioHostId.ZARA -> HostFrameSet(
        closed = R.drawable.retro_host_zara_closed,
        mid = R.drawable.retro_host_zara_mid,
        open = R.drawable.retro_host_zara_open,
        oo = R.drawable.retro_host_zara_oo,
        ee = R.drawable.retro_host_zara_ee,
        blink = R.drawable.retro_host_zara_blink,
        smile = R.drawable.retro_host_zara_smile
    )
    StudioHostId.ELLA -> HostFrameSet(
        closed = R.drawable.retro_host_ella_closed,
        mid = R.drawable.retro_host_ella_mid,
        open = R.drawable.retro_host_ella_open,
        oo = R.drawable.retro_host_ella_oo,
        ee = R.drawable.retro_host_ella_ee,
        blink = R.drawable.retro_host_ella_blink,
        smile = R.drawable.retro_host_ella_smile
    )
}

/**
 * V2 Cinema-Grade 60 FPS Broadcast Host Stage (with automatic V1 compatibility):
 * - Samples server-extracted 20 Hz 5-viseme phonetic envelopes (`0=closed/MBP`, `1=mid`, `2=AA open`,
 *   `3=OO/W rounded`, `4=EE/smile-speech`) + synchronized 20 Hz Director Choreography (`N/E/G/S/P/B`).
 * - Smooth 38ms crossfading between visemes + 3-stage natural eyelid physics (half-blink -> full -> half).
 * - Multi-axis broadcast kinematics: diaphragm breathing, speech-linked emphasis nods, monitor glances,
 *   warm reaction smiles, and Studio Camera A/B push-in dolly!
 */
@Composable
fun AnimatedStudioHostStage(
    host: StudioHostId,
    isActivelySpeaking: Boolean,
    pose: StudioHostPose = StudioHostPose.NEUTRAL,
    shiftXPx: Float = 0f,
    vignetteBottomColor: Color = Color(0xEB040918),
    audioPositionMs: Long? = null,
    getAudioPositionMs: (() -> Long?)? = null,
    lipSyncFrames: String = "",
    lipSyncFps: Int = 20,
    lipSyncChoreo: String = "",
    enableV2Engine: Boolean = true,
    modifier: Modifier = Modifier
) {
    val frames = remember(host) { framesFor(host) }
    val latestGetPos by rememberUpdatedState(getAudioPositionMs)
    val latestDirectPos by rememberUpdatedState(audioPositionMs)
    val latestLipFrames by rememberUpdatedState(lipSyncFrames)
    val latestLipFps by rememberUpdatedState(lipSyncFps)
    val latestChoreo by rememberUpdatedState(lipSyncChoreo)
    val latestSpeaking by rememberUpdatedState(isActivelySpeaking)
    val latestV2 by rememberUpdatedState(enableV2Engine)

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var blinkAlpha by remember { mutableFloatStateOf(0f) }
    var liveViseme by remember { mutableIntStateOf(0) }
    var liveChoreo by remember { mutableStateOf('N') }

    // High-precision 60fps viseme + choreography sampler locked directly to MediaPlayer ms
    LaunchedEffect(host) {
        val startNs = System.nanoTime()
        var lastRealPosMs = -1L
        var lastRealSampleNs = startNs
        while (true) {
            withFrameNanos { nowNs ->
                animTimeSec = (nowNs - startNs) / 1_000_000_000f
                val env = latestLipFrames
                val chor = latestChoreo
                if (!latestSpeaking) {
                    liveViseme = 0
                    liveChoreo = 'B'
                } else {
                    val queriedPos = latestGetPos?.invoke() ?: latestDirectPos
                    if (env.isNotEmpty() && queriedPos != null && queriedPos >= 0L) {
                        if (queriedPos != lastRealPosMs) {
                            lastRealPosMs = queriedPos
                            lastRealSampleNs = nowNs
                        }
                        val extraMs = ((nowNs - lastRealSampleNs) / 1_000_000L).coerceIn(0L, 160L)
                        val exactMs = queriedPos + extraMs
                        val fps = latestLipFps.coerceIn(5, 30)
                        val idx = ((exactMs * fps) / 1000L).toInt()
                        val rawV = if (idx in env.indices) {
                            when (env[idx]) {
                                '4' -> if (latestV2) 4 else 2
                                '3' -> if (latestV2) 3 else 2
                                '2' -> 2
                                '1' -> 1
                                else -> 0
                            }
                        } else 0
                        liveViseme = rawV
                        liveChoreo = if (latestV2 && idx in chor.indices) chor[idx] else if (rawV >= 2) 'E' else 'N'
                    } else {
                        val t = animTimeSec
                        val breathPause = (t % 3.4f) > 2.85f
                        if (breathPause) {
                            liveViseme = 0
                            liveChoreo = 'B'
                        } else {
                            val wave = sin(t * 7.8f) * 0.6f + sin(t * 13.1f) * 0.4f
                            liveViseme = when {
                                wave > 0.55f -> 2
                                wave > 0.22f && latestV2 -> 4
                                wave > -0.10f -> 1
                                else -> 0
                            }
                            liveChoreo = if (wave > 0.55f) 'E' else 'N'
                        }
                    }
                }
            }
        }
    }

    // 3-Stage Natural Eyelid Physics Blink (half-blink -> full -> half -> open)
    LaunchedEffect(host) {
        val rng = Random(host.ordinal * 997 + System.currentTimeMillis())
        while (true) {
            delay(2900L + rng.nextLong(2200L))
            blinkAlpha = 0.55f
            delay(38L)
            blinkAlpha = 1f
            delay(85L)
            blinkAlpha = 0.55f
            delay(38L)
            blinkAlpha = 0f
        }
    }

    val usePointSet = pose == StudioHostPose.POINT && frames.pointClosed != null
    val baseRes = when {
        usePointSet -> frames.pointClosed ?: frames.closed
        (pose == StudioHostPose.SMILE || (enableV2Engine && liveChoreo == 'S')) &&
            liveViseme == 0 && blinkAlpha == 0f && frames.smile != null -> frames.smile
        else -> frames.closed
    }

    // Smooth spring-damped broadcast camera & body kinematics driven by Director Choreography!
    val targetShiftX = shiftXPx + if (enableV2Engine && liveChoreo == 'G') 10f else 0f
    val animatedShift by animateFloatAsState(
        targetValue = targetShiftX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "hostStudioShift"
    )
    val targetScale = when {
        !enableV2Engine -> if (abs(animatedShift) > 1f) 1.035f else 1.005f
        liveChoreo == 'P' -> 1.055f
        liveChoreo == 'E' -> 1.028f
        abs(animatedShift) > 1f -> 1.035f
        else -> 1.012f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 480),
        label = "hostCamDolly"
    )
    val targetNodY = if (enableV2Engine && liveChoreo == 'E') 3.8f else 0f
    val animatedNodY by animateFloatAsState(
        targetValue = targetNodY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "hostEmphasisNod"
    )
    val targetTilt = when {
        !enableV2Engine -> 0f
        liveChoreo == 'G' -> 0.65f
        liveChoreo == 'E' -> sin(animTimeSec * 3.1f) * 0.72f
        else -> sin(animTimeSec * 0.55f) * 0.28f
    }

    // Organic asymmetric diaphragm breathing + slow studio jib drift
    val breatheY = sin(animTimeSec * 1.48f) * 1.9f + sin(animTimeSec * 2.96f) * 0.4f
    val jibDriftX = if (enableV2Engine) sin(animTimeSec * 0.34f) * 3.2f else 0f
    val effBlink = if (liveViseme == 0) blinkAlpha else 0f

    // 38ms micro-crossfade alphas for smooth Pixar-like viseme transitions
    val midAlpha by animateFloatAsState(if (effBlink == 0f && liveViseme == 1) 1f else 0f, tween(38), label = "vMid")
    val openAlpha by animateFloatAsState(if (liveViseme == 2) 1f else 0f, tween(38), label = "vOpen")
    val ooAlpha by animateFloatAsState(if (enableV2Engine && !usePointSet && liveViseme == 3) 1f else 0f, tween(40), label = "vOo")
    val eeAlpha by animateFloatAsState(if (enableV2Engine && !usePointSet && liveViseme == 4) 1f else 0f, tween(40), label = "vEe")

    val stageModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            translationX = animatedShift + jibDriftX
            translationY = breatheY + animatedNodY
            scaleX = animatedScale
            scaleY = animatedScale
            rotationZ = targetTilt
            transformOrigin = TransformOrigin(0.32f, 0.78f)
        }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = stageModifier) {
            Image(
                painter = painterResource(baseRes),
                contentDescription = host.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (effBlink > 0.01f) {
                val bRes = if (usePointSet && frames.pointBlink != null) frames.pointBlink else frames.blink
                Image(
                    painter = painterResource(bRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = effBlink }
                )
            }
            if (midAlpha > 0.01f) {
                val mRes = if (usePointSet && frames.pointMid != null) frames.pointMid else frames.mid
                Image(
                    painter = painterResource(mRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = midAlpha }
                )
            }
            if (openAlpha > 0.01f) {
                val oRes = if (usePointSet && frames.pointOpen != null) frames.pointOpen else frames.open
                Image(
                    painter = painterResource(oRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = openAlpha }
                )
            }
            if (ooAlpha > 0.01f) {
                Image(
                    painter = painterResource(frames.oo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = ooAlpha }
                )
            }
            if (eeAlpha > 0.01f) {
                Image(
                    painter = painterResource(frames.ee),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = eeAlpha }
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x40040918),
                        0.32f to Color.Transparent,
                        0.68f to Color(0x28040918),
                        1f to vignetteBottomColor
                    )
                )
        )
    }
}

/**
 * V2 Transparent chroma-keyed standing full-length Stormy McDaniels cutout
 * composited IN FRONT of the full-screen live Doppler radar & Maritimes temperature map!
 * Uses all 6 standing PNGs (closed/mid/open/oo/ee/blink) + 3-stage eyelid physics +
 * speech-driven emphasis gesturing sway!
 */
@Composable
fun StandingStormyChromaOverlay(
    isActivelySpeaking: Boolean,
    getAudioPositionMs: (() -> Long?)? = null,
    lipSyncFrames: String = "",
    lipSyncFps: Int = 20,
    lipSyncChoreo: String = "",
    enableV2Engine: Boolean = true,
    modifier: Modifier = Modifier
) {
    val latestGetPos by rememberUpdatedState(getAudioPositionMs)
    val latestLipFrames by rememberUpdatedState(lipSyncFrames)
    val latestLipFps by rememberUpdatedState(lipSyncFps)
    val latestChoreo by rememberUpdatedState(lipSyncChoreo)
    val latestSpeaking by rememberUpdatedState(isActivelySpeaking)
    val latestV2 by rememberUpdatedState(enableV2Engine)

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var blinkAlpha by remember { mutableFloatStateOf(0f) }
    var liveViseme by remember { mutableIntStateOf(0) }
    var liveChoreo by remember { mutableStateOf('N') }

    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        var lastRealPosMs = -1L
        var lastRealSampleNs = startNs
        while (true) {
            withFrameNanos { nowNs ->
                animTimeSec = (nowNs - startNs) / 1_000_000_000f
                val env = latestLipFrames
                val chor = latestChoreo
                if (!latestSpeaking) {
                    liveViseme = 0
                    liveChoreo = 'B'
                } else {
                    val queriedPos = latestGetPos?.invoke()
                    if (env.isNotEmpty() && queriedPos != null && queriedPos >= 0L) {
                        if (queriedPos != lastRealPosMs) {
                            lastRealPosMs = queriedPos
                            lastRealSampleNs = nowNs
                        }
                        val extraMs = ((nowNs - lastRealSampleNs) / 1_000_000L).coerceIn(0L, 160L)
                        val exactMs = queriedPos + extraMs
                        val fps = latestLipFps.coerceIn(5, 30)
                        val idx = ((exactMs * fps) / 1000L).toInt()
                        val rawV = if (idx in env.indices) {
                            when (env[idx]) {
                                '4' -> if (latestV2) 4 else 2
                                '3' -> if (latestV2) 3 else 2
                                '2' -> 2
                                '1' -> 1
                                else -> 0
                            }
                        } else 0
                        liveViseme = rawV
                        liveChoreo = if (latestV2 && idx in chor.indices) chor[idx] else if (rawV >= 2) 'E' else 'N'
                    } else {
                        val t = animTimeSec
                        val breathPause = (t % 3.4f) > 2.85f
                        if (breathPause) {
                            liveViseme = 0
                            liveChoreo = 'B'
                        } else {
                            val wave = sin(t * 7.8f) * 0.6f + sin(t * 13.1f) * 0.4f
                            liveViseme = when {
                                wave > 0.55f -> 2
                                wave > 0.22f && latestV2 -> 4
                                wave > -0.10f -> 1
                                else -> 0
                            }
                            liveChoreo = if (wave > 0.55f) 'E' else 'N'
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val rng = Random(31337 + System.currentTimeMillis())
        while (true) {
            delay(3000L + rng.nextLong(2200L))
            blinkAlpha = 0.55f
            delay(38L)
            blinkAlpha = 1f
            delay(85L)
            blinkAlpha = 0.55f
            delay(38L)
            blinkAlpha = 0f
        }
    }

    val emphBoost = if (enableV2Engine && (liveChoreo == 'E' || liveChoreo == 'P')) 1.45f else 1.0f
    val swayX = sin(animTimeSec * 0.72f) * (if (isActivelySpeaking) 8.0f * emphBoost else 3.0f) +
        (if (enableV2Engine && liveChoreo == 'G') 7.5f else 0f)
    val breatheY = sin(animTimeSec * 1.48f) * 2.2f + (if (enableV2Engine && liveChoreo == 'E') 2.8f else 0f)
    val tiltDeg = sin(animTimeSec * 0.65f) * if (isActivelySpeaking) 0.85f * emphBoost else 0.25f

    val effBlink = if (liveViseme == 0) blinkAlpha else 0f
    val midAlpha by animateFloatAsState(if (effBlink == 0f && liveViseme == 1) 1f else 0f, tween(38), label = "stMid")
    val openAlpha by animateFloatAsState(if (liveViseme == 2) 1f else 0f, tween(38), label = "stOpen")
    val ooAlpha by animateFloatAsState(if (enableV2Engine && liveViseme == 3) 1f else 0f, tween(40), label = "stOo")
    val eeAlpha by animateFloatAsState(if (enableV2Engine && liveViseme == 4) 1f else 0f, tween(40), label = "stEe")

    Box(
        modifier = modifier.graphicsLayer {
            translationX = swayX
            translationY = breatheY
            rotationZ = tiltDeg
            transformOrigin = TransformOrigin(0.28f, 1.0f)
        }
    ) {
        Image(
            painter = painterResource(R.drawable.retro_host_stormy_standing_closed),
            contentDescription = "Stormy McDaniels at Full-Screen Weather Map",
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomStart,
            modifier = Modifier.fillMaxSize()
        )
        if (effBlink > 0.01f) {
            Image(
                painter = painterResource(R.drawable.retro_host_stormy_standing_blink),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = effBlink }
            )
        }
        if (midAlpha > 0.01f) {
            Image(
                painter = painterResource(R.drawable.retro_host_stormy_standing_mid),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = midAlpha }
            )
        }
        if (openAlpha > 0.01f) {
            Image(
                painter = painterResource(R.drawable.retro_host_stormy_standing_open),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = openAlpha }
            )
        }
        if (ooAlpha > 0.01f) {
            Image(
                painter = painterResource(R.drawable.retro_host_stormy_standing_oo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = ooAlpha }
            )
        }
        if (eeAlpha > 0.01f) {
            Image(
                painter = painterResource(R.drawable.retro_host_stormy_standing_ee),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = eeAlpha }
            )
        }
    }
}
