package com.nuvio.tv.retrotv.ui.fake

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.mutableLongStateOf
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
        blink = R.drawable.knn_anchor_graham_blink,
        smile = R.drawable.knn_anchor_graham_smile
    )
    StudioHostId.NADINE -> HostFrameSet(
        closed = R.drawable.knn_anchor_nadine_closed,
        mid = R.drawable.knn_anchor_nadine_mid,
        open = R.drawable.knn_anchor_nadine_open,
        blink = R.drawable.knn_anchor_nadine_blink,
        smile = R.drawable.knn_anchor_nadine_smile
    )
    StudioHostId.STORMY -> HostFrameSet(
        closed = R.drawable.retro_host_stormy_closed,
        mid = R.drawable.retro_host_stormy_mid,
        open = R.drawable.retro_host_stormy_open,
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
        blink = R.drawable.retro_host_mickey_blink
    )
    StudioHostId.MAZEL -> HostFrameSet(
        closed = R.drawable.retro_host_mazel_closed,
        mid = R.drawable.retro_host_mazel_mid,
        open = R.drawable.retro_host_mazel_open,
        blink = R.drawable.retro_host_mazel_blink
    )
    StudioHostId.JAX -> HostFrameSet(
        closed = R.drawable.retro_host_jax_closed,
        mid = R.drawable.retro_host_jax_mid,
        open = R.drawable.retro_host_jax_open,
        blink = R.drawable.retro_host_jax_blink,
        smile = R.drawable.retro_host_jax_smile
    )
    StudioHostId.ZARA -> HostFrameSet(
        closed = R.drawable.retro_host_zara_closed,
        mid = R.drawable.retro_host_zara_mid,
        open = R.drawable.retro_host_zara_open,
        blink = R.drawable.retro_host_zara_blink,
        smile = R.drawable.retro_host_zara_smile
    )
    StudioHostId.ELLA -> HostFrameSet(
        closed = R.drawable.retro_host_ella_closed,
        mid = R.drawable.retro_host_ella_mid,
        open = R.drawable.retro_host_ella_open,
        blink = R.drawable.retro_host_ella_blink,
        smile = R.drawable.retro_host_ella_smile
    )
}

/**
 * Pixel-locked TV studio host stage with REAL audio-amplitude lip-sync!
 * - Samples the server-extracted 15 Hz RMS speech envelope (`lipSyncFrames`) locked to
 *   actual `MediaPlayer` millisecond position so mouths move strictly with real syllables
 *   and close cleanly on every breath, comma, pause, and intro theme!
 * - Supports full pointing-while-speaking frames (`pointClosed/Mid/Open/Blink`) for Stormy
 *   so she stays pointing directly at the live radar & Maritimes map while talking!
 * - Natural randomized eye blinking (~3.2s–5.0s) and subtle breathing posture motion.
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
    lipSyncFps: Int = 15,
    modifier: Modifier = Modifier
) {
    val frames = remember(host) { framesFor(host) }
    val latestGetPos by rememberUpdatedState(getAudioPositionMs)
    val latestDirectPos by rememberUpdatedState(audioPositionMs)
    val latestLipFrames by rememberUpdatedState(lipSyncFrames)
    val latestLipFps by rememberUpdatedState(lipSyncFps)
    val latestSpeaking by rememberUpdatedState(isActivelySpeaking)

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var isBlinking by remember { mutableStateOf(false) }
    var liveViseme by remember { mutableIntStateOf(0) }

    // High-precision 30fps+ lip-sync sampler locked directly to MediaPlayer's real millisecond position!
    LaunchedEffect(host) {
        val startNs = System.nanoTime()
        var lastRealPosMs = -1L
        var lastRealSampleNs = startNs
        while (true) {
            withFrameNanos { nowNs ->
                animTimeSec = (nowNs - startNs) / 1_000_000_000f
                val env = latestLipFrames
                val speaking = latestSpeaking
                if (!speaking) {
                    liveViseme = 0
                } else {
                    val queriedPos = latestGetPos?.invoke() ?: latestDirectPos
                    if (env.isNotEmpty() && queriedPos != null && queriedPos >= 0L) {
                        // Smoothly interpolate between MediaPlayer polls while staying strictly locked
                        if (queriedPos != lastRealPosMs) {
                            lastRealPosMs = queriedPos
                            lastRealSampleNs = nowNs
                        }
                        val extraMs = ((nowNs - lastRealSampleNs) / 1_000_000L).coerceIn(0L, 180L)
                        val exactMs = queriedPos + extraMs
                        val fps = latestLipFps.coerceIn(5, 30)
                        val idx = ((exactMs * fps) / 1000L).toInt()
                        liveViseme = if (idx in env.indices) {
                            when (env[idx]) {
                                '2' -> 2
                                '1' -> 1
                                else -> 0
                            }
                        } else {
                            0
                        }
                    } else {
                        // Gentle syllable-paced fallback ONLY if envelope hasn't loaded yet
                        val t = animTimeSec
                        val breathPause = (t % 3.4f) > 2.85f
                        liveViseme = if (breathPause) 0 else {
                            val wave = sin(t * 7.8f) * 0.6f + sin(t * 13.1f) * 0.4f
                            when {
                                wave > 0.48f -> 2
                                wave > -0.10f -> 1
                                else -> 0
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(host) {
        val rng = Random(host.ordinal * 997 + System.currentTimeMillis())
        while (true) {
            delay(3200L + rng.nextLong(2100L))
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    val usePointSet = pose == StudioHostPose.POINT && frames.pointClosed != null
    val activeRes = if (usePointSet) {
        // Stormy STAYS IN HER POINTING POSE while speaking with real lip-sync & blinks!
        when {
            isBlinking && liveViseme == 0 && frames.pointBlink != null -> frames.pointBlink
            liveViseme == 2 && frames.pointOpen != null -> frames.pointOpen
            liveViseme == 1 && frames.pointMid != null -> frames.pointMid
            else -> frames.pointClosed!!
        }
    } else {
        when {
            isBlinking && liveViseme == 0 -> frames.blink
            liveViseme == 2 -> frames.open
            liveViseme == 1 -> frames.mid
            pose == StudioHostPose.SMILE && frames.smile != null -> frames.smile
            else -> frames.closed
        }
    }

    val animatedShift by animateFloatAsState(
        targetValue = shiftXPx,
        animationSpec = tween(durationMillis = 650),
        label = "hostStudioShift"
    )
    val scale = if (abs(animatedShift) > 1f) 1.035f else 1.005f
    val breatheY = sin(animTimeSec * 1.45f) * 1.8f

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(activeRes),
            contentDescription = host.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = animatedShift
                    translationY = breatheY
                    scaleX = scale
                    scaleY = scale
                }
        )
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
 * Transparent chroma-keyed standing full-length Stormy McDaniels cutout
 * composited IN FRONT of the full-screen live Doppler radar & Maritimes temperature map!
 * Uses the exact same 15 Hz server-locked `lipSyncFrames` sampler + natural blinking + gentle presenter sway.
 */
@Composable
fun StandingStormyChromaOverlay(
    isActivelySpeaking: Boolean,
    getAudioPositionMs: (() -> Long?)? = null,
    lipSyncFrames: String = "",
    lipSyncFps: Int = 15,
    modifier: Modifier = Modifier
) {
    val latestGetPos by rememberUpdatedState(getAudioPositionMs)
    val latestLipFrames by rememberUpdatedState(lipSyncFrames)
    val latestLipFps by rememberUpdatedState(lipSyncFps)
    val latestSpeaking by rememberUpdatedState(isActivelySpeaking)

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var isBlinking by remember { mutableStateOf(false) }
    var liveViseme by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        var lastRealPosMs = -1L
        var lastRealSampleNs = startNs
        while (true) {
            withFrameNanos { nowNs ->
                animTimeSec = (nowNs - startNs) / 1_000_000_000f
                val env = latestLipFrames
                if (!latestSpeaking) {
                    liveViseme = 0
                } else {
                    val queriedPos = latestGetPos?.invoke()
                    if (env.isNotEmpty() && queriedPos != null && queriedPos >= 0L) {
                        if (queriedPos != lastRealPosMs) {
                            lastRealPosMs = queriedPos
                            lastRealSampleNs = nowNs
                        }
                        val extraMs = ((nowNs - lastRealSampleNs) / 1_000_000L).coerceIn(0L, 180L)
                        val exactMs = queriedPos + extraMs
                        val fps = latestLipFps.coerceIn(5, 30)
                        val idx = ((exactMs * fps) / 1000L).toInt()
                        liveViseme = if (idx in env.indices) {
                            when (env[idx]) {
                                '2' -> 2
                                '1' -> 1
                                else -> 0
                            }
                        } else 0
                    } else {
                        val t = animTimeSec
                        val breathPause = (t % 3.4f) > 2.85f
                        liveViseme = if (breathPause) 0 else {
                            val wave = sin(t * 7.8f) * 0.6f + sin(t * 13.1f) * 0.4f
                            when {
                                wave > 0.48f -> 2
                                wave > -0.10f -> 1
                                else -> 0
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val rng = Random(31337 + System.currentTimeMillis())
        while (true) {
            delay(3100L + rng.nextLong(2200L))
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    val activeRes = when {
        isBlinking && liveViseme == 0 -> R.drawable.retro_host_stormy_standing_blink
        liveViseme == 2 -> R.drawable.retro_host_stormy_standing_open
        liveViseme == 1 -> R.drawable.retro_host_stormy_standing_mid
        else -> R.drawable.retro_host_stormy_standing_closed
    }

    // Subtle live TV meteorologist body sway, breath & gesturing tilt
    val swayX = sin(animTimeSec * 0.72f) * if (isActivelySpeaking) 7.5f else 3.0f
    val breatheY = sin(animTimeSec * 1.45f) * 2.2f
    val tiltDeg = sin(animTimeSec * 0.65f) * if (isActivelySpeaking) 0.65f else 0.25f

    Image(
        painter = painterResource(activeRes),
        contentDescription = "Stormy McDaniels at Full-Screen Weather Map",
        contentScale = ContentScale.Fit,
        alignment = Alignment.BottomStart,
        modifier = modifier.graphicsLayer {
            translationX = swayX
            translationY = breatheY
            rotationZ = tiltDeg
            transformOrigin = TransformOrigin(0.28f, 1.0f)
        }
    )
}
