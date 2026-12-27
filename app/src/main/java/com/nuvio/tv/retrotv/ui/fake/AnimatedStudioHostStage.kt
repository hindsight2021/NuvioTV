package com.nuvio.tv.retrotv.ui.fake

import android.graphics.Matrix
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.annotation.RawRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.nuvio.tv.R
import kotlin.math.abs
import kotlin.math.roundToInt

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

private data class HostVideoSet(
    @DrawableRes val poster: Int,
    @RawRes val speakingVideo: Int,
    @RawRes val idleVideo: Int
)

private fun videoSetFor(host: StudioHostId): HostVideoSet = when (host) {
    StudioHostId.GRAHAM -> HostVideoSet(
        poster = R.drawable.knn_anchor_graham_closed,
        speakingVideo = R.raw.host_graham_speaking,
        idleVideo = R.raw.host_graham_idle
    )
    StudioHostId.NADINE -> HostVideoSet(
        poster = R.drawable.knn_anchor_nadine_closed,
        speakingVideo = R.raw.host_nadine_speaking,
        idleVideo = R.raw.host_nadine_idle
    )
    StudioHostId.STORMY -> HostVideoSet(
        poster = R.drawable.retro_host_stormy_closed,
        speakingVideo = R.raw.host_stormy_speaking,
        idleVideo = R.raw.host_stormy_idle
    )
    StudioHostId.MICKEY -> HostVideoSet(
        poster = R.drawable.retro_host_mickey_closed,
        speakingVideo = R.raw.host_mickey_speaking,
        idleVideo = R.raw.host_mickey_idle
    )
    StudioHostId.MAZEL -> HostVideoSet(
        poster = R.drawable.retro_host_mazel_closed,
        speakingVideo = R.raw.host_mazel_speaking,
        idleVideo = R.raw.host_mazel_idle
    )
    StudioHostId.JAX -> HostVideoSet(
        poster = R.drawable.retro_host_jax_closed,
        speakingVideo = R.raw.host_jax_speaking,
        idleVideo = R.raw.host_jax_idle
    )
    StudioHostId.ZARA -> HostVideoSet(
        poster = R.drawable.retro_host_zara_closed,
        speakingVideo = R.raw.host_zara_speaking,
        idleVideo = R.raw.host_zara_idle
    )
    StudioHostId.ELLA -> HostVideoSet(
        poster = R.drawable.retro_host_ella_closed,
        speakingVideo = R.raw.host_ella_speaking,
        idleVideo = R.raw.host_ella_idle
    )
}

private fun applyCenterCropTransform(tv: TextureView, videoWidth: Int, videoHeight: Int) {
    val viewW = tv.width.toFloat()
    val viewH = tv.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoWidth <= 0 || videoHeight <= 0) return
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
    val viewAspect = viewW / viewH
    var scaleX = 1f
    var scaleY = 1f
    if (videoAspect > viewAspect) {
        scaleX = videoAspect / viewAspect
    } else {
        scaleY = viewAspect / videoAspect
    }
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    }
    tv.setTransform(matrix)
}

@OptIn(UnstableApi::class)
@Composable
private fun LoopingRawHostVideo(
    @RawRes rawResId: Int,
    playbackSpeed: Float = 1.0f,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
    onFirstFrame: () -> Unit = {}
) {
    val context = LocalContext.current
    val latestFirstFrame by rememberUpdatedState(onFirstFrame)
    val textureViewRef = remember { arrayOfNulls<TextureView>(1) }
    val videoSizeRef = remember { intArrayOf(1280, 720) }
    val lastAppliedSpeedRef = remember { floatArrayOf(1.0f) }

    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                latestFirstFrame()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoSizeRef[0] = videoSize.width
                    videoSizeRef[1] = videoSize.height
                    textureViewRef[0]?.let { applyCenterCropTransform(it, videoSize.width, videoSize.height) }
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            runCatching { player.clearVideoTextureView(textureViewRef[0]) }
            runCatching { player.stop() }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(player, rawResId) {
        runCatching {
            val uri = RawResourceDataSource.buildRawResourceUri(rawResId)
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = isPlaying
        }
    }

    // Apply quantized dynamic articulation speed + pause-on-silence smoothly without thrashing decoder
    LaunchedEffect(player, playbackSpeed, isPlaying) {
        runCatching {
            val quantized = ((playbackSpeed.coerceIn(0.65f, 1.30f) * 20f).roundToInt() / 20f)
            if (abs(quantized - lastAppliedSpeedRef[0]) >= 0.045f) {
                lastAppliedSpeedRef[0] = quantized
                player.setPlaybackParameters(PlaybackParameters(quantized))
            }
            if (player.playWhenReady != isPlaying) {
                player.playWhenReady = isPlaying
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                isOpaque = false
                textureViewRef[0] = this
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    applyCenterCropTransform(this, videoSizeRef[0], videoSizeRef[1])
                }
                player.setVideoTextureView(this)
            }
        },
        update = { tv ->
            textureViewRef[0] = tv
            applyCenterCropTransform(tv, videoSizeRef[0], videoSizeRef[1])
        },
        modifier = modifier
    )
}

/**
 * Shared 60fps frame-locked lip-sync mouth state driver synced to MediaPlayer audio ms
 * with sub-frame nanosecond extrapolation.
 */
@Composable
private fun rememberLiveLipSyncFrame(
    key: Any,
    isActivelySpeaking: Boolean,
    audioPositionMs: Long?,
    getAudioPositionMs: (() -> Long?)?,
    lipSyncFrames: String,
    lipSyncFps: Int,
    lipSyncChoreo: String,
    enableV2Engine: Boolean
): LipSyncMouthFrame {
    val latestSpeaking by rememberUpdatedState(isActivelySpeaking)
    val latestDirectPos by rememberUpdatedState(audioPositionMs)
    val latestGetPos by rememberUpdatedState(getAudioPositionMs)
    val latestFrames by rememberUpdatedState(lipSyncFrames)
    val latestFps by rememberUpdatedState(lipSyncFps)
    val latestChoreo by rememberUpdatedState(lipSyncChoreo)
    val latestV2 by rememberUpdatedState(enableV2Engine)

    val engine = remember(key) { LipSyncMouthEngine() }
    var mouthFrame by remember(key) {
        mutableStateOf(
            LipSyncMouthFrame(
                speakBlend = 0f,
                articulationSpeed = 1.0f,
                pauseSpeakingVideo = true,
                isSilencePause = true,
                vocalEnergy = 0f,
                emphasisNodPx = 0f,
                choreo = 'N'
            )
        )
    }

    LaunchedEffect(key) {
        engine.reset()
        val startNs = System.nanoTime()
        var prevNs = startNs
        var lastRealPosMs = -1L
        var lastRealSampleNs = startNs
        while (true) {
            withFrameNanos { nowNs ->
                val dtSec = ((nowNs - prevNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                prevNs = nowNs
                val animTimeSec = (nowNs - startNs) / 1_000_000_000f

                val queriedPos = latestGetPos?.invoke() ?: latestDirectPos
                val interpolatedPosMs = if (queriedPos != null && queriedPos >= 0L) {
                    if (queriedPos != lastRealPosMs) {
                        lastRealPosMs = queriedPos
                        lastRealSampleNs = nowNs
                    }
                    val extraMs = ((nowNs - lastRealSampleNs) / 1_000_000L).coerceIn(0L, 120L)
                    queriedPos + extraMs
                } else {
                    null
                }

                mouthFrame = engine.step(
                    isActivelySpeaking = latestSpeaking,
                    lipSyncFrames = if (latestV2) latestFrames else "",
                    lipSyncFps = latestFps,
                    lipSyncChoreo = if (latestV2) latestChoreo else "",
                    audioPositionMs = interpolatedPosMs,
                    animTimeSec = animTimeSec,
                    dtSec = dtSec
                )
            }
        }
    }

    return mouthFrame
}

/**
 * V167 Broadcast Studio Host Video Stage — Locked-Off Tripod Camera + Real Speech-Synced Mouth Realism.
 *
 * Plays real 3D LivePortrait neural-animated 24fps H.264 idle & speaking performances bundled in
 * res/raw, now driven by [LipSyncMouthEngine] locked to the live TTS narration timestamp and
 * 20 FPS `lipSyncFrames` envelope: lips close naturally on breaths/pauses/jingles, open crisply on
 * syllable onset, and articulate at dynamic vocal cadence with subtle emphasis micro-kinematics.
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
    val videos = remember(host) { videoSetFor(host) }
    var idleReady by remember(host) { mutableStateOf(false) }
    var speakReady by remember(host) { mutableStateOf(false) }

    val mouthFrame = rememberLiveLipSyncFrame(
        key = host,
        isActivelySpeaking = isActivelySpeaking,
        audioPositionMs = audioPositionMs,
        getAudioPositionMs = getAudioPositionMs,
        lipSyncFrames = lipSyncFrames,
        lipSyncFps = lipSyncFps,
        lipSyncChoreo = lipSyncChoreo,
        enableV2Engine = enableV2Engine
    )

    val idleAlpha by animateFloatAsState(
        targetValue = if (idleReady) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "hostIdleAlpha"
    )
    val effectiveSpeakAlpha = if (speakReady) mouthFrame.speakBlend else 0f

    Box(modifier = modifier.fillMaxSize()) {
        // Locked-tripod broadcast studio layer with ultra-subtle vocal emphasis presence
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = mouthFrame.emphasisNodPx
                }
        ) {
            // Instant 0ms studio poster frame underneath — 100% locked camera
            Image(
                painter = painterResource(videos.poster),
                contentDescription = host.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Poised listening / idle 3D neural performance loop (naturally closed lips & blinking)
            LoopingRawHostVideo(
                rawResId = videos.idleVideo,
                playbackSpeed = 1.0f,
                isPlaying = true,
                onFirstFrame = { idleReady = true },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = idleAlpha }
            )

            // Speech-synced active articulating 3D neural performance loop
            LoopingRawHostVideo(
                rawResId = videos.speakingVideo,
                playbackSpeed = mouthFrame.articulationSpeed,
                isPlaying = !mouthFrame.pauseSpeakingVideo || !speakReady,
                onFirstFrame = { speakReady = true },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = effectiveSpeakAlpha }
            )
        }

        // Broadcast vignette for lower-third chyron legibility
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
 * V167 Real 3D-Animated Transparent Standing Stormy McDaniels at the Full-Screen Weather Wall!
 * Uses Stacked-Alpha H.264 MP4 hardware decoding via OpenGL ES 2.0 TextureView + [LipSyncMouthEngine]
 * so Stormy's lips close naturally on pauses/breaths and articulate dynamically with her forecast audio.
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
    var idleReady by remember { mutableStateOf(false) }
    var speakReady by remember { mutableStateOf(false) }

    val mouthFrame = rememberLiveLipSyncFrame(
        key = "standing_stormy",
        isActivelySpeaking = isActivelySpeaking,
        audioPositionMs = null,
        getAudioPositionMs = getAudioPositionMs,
        lipSyncFrames = lipSyncFrames,
        lipSyncFps = lipSyncFps,
        lipSyncChoreo = lipSyncChoreo,
        enableV2Engine = enableV2Engine
    )

    val hasAnyVideo = idleReady || speakReady
    val fallbackAlpha by animateFloatAsState(
        targetValue = if (hasAnyVideo) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "stormyFallbackAlpha"
    )
    val speakAlpha = if (speakReady) mouthFrame.speakBlend else 0f
    // Keep idle video visible underneath during crossfades so Stormy never turns semi-transparent
    val idleAlpha = if (idleReady) (1f - speakAlpha * 0.85f).coerceIn(0.15f, 1f) else 0f

    Box(modifier = modifier) {
        if (fallbackAlpha > 0.01f) {
            Image(
                painter = painterResource(R.drawable.retro_host_stormy_standing_closed),
                contentDescription = "Stormy McDaniels at Full-Screen Weather Map",
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = fallbackAlpha }
            )
        }

        // Poised breathing & smiling idle video (transparent stacked-alpha GPU render)
        StackedAlphaRawVideoView(
            rawResId = R.raw.host_stormy_standing_idle,
            playbackSpeed = 1.0f,
            isPlaying = true,
            onFirstFrame = { idleReady = true },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = idleAlpha }
        )

        // Speech-synced pointing & 3D talking weather wall video (transparent stacked-alpha GPU render)
        StackedAlphaRawVideoView(
            rawResId = R.raw.host_stormy_standing_speaking,
            playbackSpeed = mouthFrame.articulationSpeed,
            isPlaying = !mouthFrame.pauseSpeakingVideo || !speakReady,
            onFirstFrame = { speakReady = true },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = speakAlpha }
        )
    }
}
