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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    @DrawableRes val point: Int? = null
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
        point = R.drawable.retro_host_stormy_point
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
 * Pixel-locked 4-to-5-frame painterly TV studio host stage for Shield TV / Android TV.
 * - Randomized natural eye blinking (~3.2s - 4.9s interval, 135ms blink)
 * - Strictly speech-locked syllable lip-sync (mouth 100% closed during intro fanfares)
 * - Smooth smiling (Graham/Nadine) and radar/map pointing + studio step (Stormy McDaniels)
 */
@Composable
fun AnimatedStudioHostStage(
    host: StudioHostId,
    isActivelySpeaking: Boolean,
    pose: StudioHostPose = StudioHostPose.NEUTRAL,
    shiftXPx: Float = 0f,
    vignetteBottomColor: Color = Color(0xEB040918),
    modifier: Modifier = Modifier
) {
    val frames = remember(host) { framesFor(host) }
    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var isBlinking by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                animTimeSec = (now - startNs) / 1_000_000_000f
            }
        }
    }

    LaunchedEffect(host) {
        val rng = Random(host.ordinal * 997 + System.currentTimeMillis())
        while (true) {
            delay(3100L + rng.nextLong(1900L))
            isBlinking = true
            delay(135L)
            isBlinking = false
        }
    }

    val visemeIdx = if (isActivelySpeaking) {
        val phrasePause = sin(animTimeSec * 2.4f) < -0.68f
        if (phrasePause) 0 else {
            val syll = abs(sin(animTimeSec * 11.2f) * 0.65f + sin(animTimeSec * 6.3f) * 0.35f)
            when {
                syll > 0.62f -> 2
                syll > 0.24f -> 1
                else -> 0
            }
        }
    } else 0

    val activeRes = when {
        visemeIdx == 2 -> frames.open
        isBlinking && visemeIdx != 2 -> frames.blink
        visemeIdx == 1 -> frames.mid
        pose == StudioHostPose.POINT && frames.point != null -> frames.point
        pose == StudioHostPose.SMILE && frames.smile != null -> frames.smile
        else -> frames.closed
    }

    val animatedShift by animateFloatAsState(
        targetValue = shiftXPx,
        animationSpec = tween(durationMillis = 650),
        label = "hostStudioShift"
    )
    val scale = if (abs(animatedShift) > 1f) 1.04f else 1.0f

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(activeRes),
            contentDescription = host.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = animatedShift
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
