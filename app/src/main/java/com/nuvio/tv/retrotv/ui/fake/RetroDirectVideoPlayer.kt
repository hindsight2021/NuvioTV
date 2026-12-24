package com.nuvio.tv.retrotv.ui.fake

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Lightweight, zero-leak native AndroidX Media3 ExoPlayer surface for RetroTV channels
 * (CH 04 Mazel silent movie trailers, CH 05 Eclipse Top 10 official music videos,
 * CH 06 Ella Geeb-Tee full-screen travel videos, CH 07 4ReelZ 24/7 viral Shorts).
 *
 * Completely eliminates Android WebView YouTube Error 153 ("Video player configuration error")
 * by streaming direct Range-capable MP4s proxied by CT 111.
 */
@OptIn(UnstableApi::class)
@Composable
fun RetroDirectVideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    volume: Float = 1f,
    loop: Boolean = false,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    onVideoReady: () -> Unit = {},
    onEnded: () -> Unit = {},
    onError: () -> Unit = {}
) {
    val context = LocalContext.current
    val latestOnReady by rememberUpdatedState(onVideoReady)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnError by rememberUpdatedState(onError)

    val player = remember(context) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(20_000)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                playWhenReady = true
                repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> latestOnReady()
                    Player.STATE_ENDED -> latestOnEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                latestOnError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            runCatching { player.stop() }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(player, muted, volume) {
        player.volume = if (muted) 0f else volume.coerceIn(0f, 1f)
    }

    LaunchedEffect(player, loop) {
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(player, url) {
        if (url.isBlank()) {
            runCatching { player.stop() }
            return@LaunchedEffect
        }
        runCatching {
            val builder = MediaItem.Builder().setUri(url)
            if (url.contains("/yt/stream/", ignoreCase = true) || url.contains(".m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            player.setMediaItem(builder.build())
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            latestOnError()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                useController = false
                setKeepContentOnPlayerReset(false)
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                this.resizeMode = resizeMode
                this.player = player
            }
        },
        update = { pv ->
            if (pv.player !== player) pv.player = player
            if (pv.resizeMode != resizeMode) pv.resizeMode = resizeMode
        },
        modifier = modifier
    )
}
