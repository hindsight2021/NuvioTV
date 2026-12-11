package com.nuvio.tv.retrotv.playback

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import com.nuvio.tv.data.local.PlayerSettingsDataStore
import com.nuvio.tv.data.trailer.TrailerPlaybackSource
import com.nuvio.tv.data.trailer.YoutubeChunkedDataSourceFactory
import com.nuvio.tv.retrotv.model.RetroPlayerSlot
import com.nuvio.tv.ui.screens.settings.MemoryBudget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dual-slot [ExoPlayer] pool dedicated exclusively to Retro TV.
 *
 * - Completely isolated from the main player, Continue Watching, Trakt, and Simkl.
 * - Uses [YoutubeChunkedDataSourceFactory] ONLY for adaptive separate video+audio streams;
 *   uses standard [DefaultHttpDataSource] for HLS (.m3u8) and progressive streams so HLS
 *   segments never receive invalid `&range=` query parameters (prevents HTTP 400 Source errors).
 * - Uses [SeekParameters.PREVIOUS_SYNC] and tight 300ms playback buffer for instant channel lock.
 * - [releaseAll] immediately frees both ExoPlayers and all MediaCodec handles on exit.
 */
@Singleton
@OptIn(UnstableApi::class)
class RetroTvPlayerPool @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerSettingsDataStore: PlayerSettingsDataStore
) {
    companion object {
        private const val TAG = "RetroTvPlayerPool"
        private const val LOW_RAM_BUFFER_BYTES = 24 * 1024 * 1024
        private const val STANDARD_BUFFER_BYTES = 32 * 1024 * 1024
        private const val ALLOCATION_SIZE = 65_536
        private const val HLS_USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 " +
                "(KHTML, like Gecko) Version/26.0 Safari/605.1.15"
    }

    private val lock = Any()
    private var playerA: ExoPlayer? = null
    private var playerB: ExoPlayer? = null

    @Volatile
    private var cachedForceNative: Boolean = false

    @Volatile
    private var forceNativeLoaded: Boolean = false

    @Volatile
    private var preloadSettingsJob: kotlinx.coroutines.Job? = null

    private val standardHttpFactory by lazy {
        DefaultHttpDataSource.Factory()
            .setUserAgent(HLS_USER_AGENT)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(12_000)
            .setAllowCrossProtocolRedirects(true)
    }

    val preferredMaxVideoHeight: Int
        get() = if (MemoryBudget.isLowRamTier) 480 else 720

    /**
     * Suspends until the performance-mode setting is read and cached. Safe to call from a
     * coroutine; the read is dispatched to IO. Cancellation is never swallowed.
     */
    suspend fun preloadSettings() {
        if (forceNativeLoaded) return
        val value = withContext(Dispatchers.IO) {
            playerSettingsDataStore.nuvioPerformanceModeEnabled.first()
        }
        cachedForceNative = value
        forceNativeLoaded = true
    }


    fun getPlayer(slot: RetroPlayerSlot): ExoPlayer {
        synchronized(lock) {
            val existing = when (slot) {
                RetroPlayerSlot.SLOT_A -> playerA
                RetroPlayerSlot.SLOT_B -> playerB
            }
            if (existing != null) return existing

            val created = buildPlayer()
            when (slot) {
                RetroPlayerSlot.SLOT_A -> playerA = created
                RetroPlayerSlot.SLOT_B -> playerB = created
            }
            return created
        }
    }

    fun peekPlayer(slot: RetroPlayerSlot): ExoPlayer? = synchronized(lock) {
        when (slot) {
            RetroPlayerSlot.SLOT_A -> playerA
            RetroPlayerSlot.SLOT_B -> playerB
        }
    }

    fun stopSlot(slot: RetroPlayerSlot) {
        synchronized(lock) {
            val player = when (slot) {
                RetroPlayerSlot.SLOT_A -> playerA
                RetroPlayerSlot.SLOT_B -> playerB
            } ?: return
            runCatching {
                player.playWhenReady = false
                player.stop()
                player.clearMediaItems()
            }.onFailure { Log.w(TAG, "Failed stopping $slot", it) }
        }
    }

    fun stopAll() {
        stopSlot(RetroPlayerSlot.SLOT_A)
        stopSlot(RetroPlayerSlot.SLOT_B)
    }

    fun releaseAll() {
        synchronized(lock) {
            listOf(playerA, playerB).forEach { player ->
                if (player != null) {
                    runCatching {
                        player.playWhenReady = false
                        player.stop()
                        player.clearMediaItems()
                        player.release()
                    }.onFailure { Log.w(TAG, "Failed releasing RetroTv ExoPlayer", it) }
                }
            }
            playerA = null
            playerB = null
            Log.d(TAG, "Released all RetroTv ExoPlayers")
        }
    }

    fun buildMediaSource(source: TrailerPlaybackSource): MediaSource {
        val audioUrl = source.audioUrl
        val isHls = source.videoUrl.contains(".m3u8", ignoreCase = true) ||
            source.videoUrl.contains("/hls_variant/", ignoreCase = true) ||
            source.videoUrl.contains("/hls_playlist/", ignoreCase = true)

        return if (!audioUrl.isNullOrBlank() && !isHls) {
            // Separate adaptive video + audio: use YouTube chunked range factory
            val chunkedFactory = DefaultMediaSourceFactory(YoutubeChunkedDataSourceFactory())
            val videoSource = chunkedFactory.createMediaSource(MediaItem.fromUri(Uri.parse(source.videoUrl)))
            val audioSource = chunkedFactory.createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
            MergingMediaSource(videoSource, audioSource)
        } else {
            // HLS manifests (.m3u8) or progressive streams: use standard HTTP factory
            // (never append &range= to HLS segments!)
            val factory = DefaultMediaSourceFactory(standardHttpFactory)
            factory.createMediaSource(MediaItem.fromUri(Uri.parse(source.videoUrl)))
        }
    }

    private fun buildPlayer(): ExoPlayer {
        val isLowRam = MemoryBudget.isLowRamTier
        val targetBytes = if (isLowRam) LOW_RAM_BUFFER_BYTES else STANDARD_BUFFER_BYTES
        val maxHeight = preferredMaxVideoHeight

        val loadControlBuilder = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 6_000,
                /* maxBufferMs = */ 20_000,
                /* bufferForPlaybackMs = */ 300,
                /* bufferForPlaybackAfterRebufferMs = */ 800
            )
            .setTargetBufferBytes(targetBytes)
            .setPrioritizeTimeOverSizeThresholds(false)

        if (cachedForceNative) {
            loadControlBuilder.setAllocator(
                DefaultAllocator(
                    /* trimOnReset = */ true,
                    /* individualAllocationSize = */ ALLOCATION_SIZE,
                    /* initialAllocationCount = */ 0,
                    /* forceNativeAllocation = */ true
                )
            )
        }

        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(maxHeight * 16 / 9, maxHeight)
                    .setForceLowestBitrate(false)
            )
        }

        return ExoPlayer.Builder(context)
            .setLoadControl(loadControlBuilder.build())
            .setTrackSelector(trackSelector)
            .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                setSeekParameters(SeekParameters.PREVIOUS_SYNC)
            }
    }
}
