package com.nuvio.tv.core.music

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import com.nuvio.tv.ui.screens.player.SafeMediaSessionPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class DjTransitionCurveFrame(
    val outgoingVolume: Float,
    val incomingVolume: Float,
    val outgoingLowGain: Float,
    val outgoingMidGain: Float,
    val outgoingHighGain: Float,
    val incomingLowGain: Float,
    val incomingMidGain: Float,
    val incomingHighGain: Float,
    val crossfader: Float,
    val outgoingColorFilter: Float = 0f,
    val incomingColorFilter: Float = 0f,
    val outgoingEchoMix: Float = 0f,
    val incomingEchoMix: Float = 0f,
    val phaseLabel: String = "HARMONIC BLEND",
)

/**
 * Pro club transition curve engine: equal-power crossfade, crisp 12 dB/oct Bass Swap,
 * Sound Color FX (LPF/HPF) sweeps, and beat-synced Dub Echo tails.
 */
object DjTransitionCurve {
    fun evaluate(progress: Float, plan: EclipseDjTransitionPlan?): DjTransitionCurveFrame {
        val p = progress.coerceIn(0f, 1f)
        val style = plan?.transitionStyle?.uppercase().orEmpty()

        if (style == "ECHO_DROP") {
            return evaluateEchoDrop(p)
        }

        // Smooth equal-power crossfade (gentle S-curve avoids mid-transition energy spike)
        val easedP = smoothStep(0f, 1f, p)
        val angle = easedP * (PI.toFloat() / 2f)
        val outVol = cos(angle).coerceIn(0f, 1f)
        val inVol = sin(angle).coerceIn(0f, 1f)

        val bassSwap = plan?.bassSwap ?: true
        val swapAt = (plan?.bassSwapFraction ?: 0.52f).coerceIn(0.28f, 0.78f)
        val sweepMode = plan?.filterSweep?.lowercase() ?: "lowpass"

        val outLow: Float
        val inLow: Float
        if (bassSwap) {
            // Crisp 2-beat Bass Swap window (tighter than before so kicks never clash)
            val swapHalfWindow = 0.08f
            val swapT = smoothStep(swapAt - swapHalfWindow, swapAt + swapHalfWindow, p)
            outLow = lerp(1.0f, 0.06f, swapT)
            inLow = lerp(0.06f, 1.0f, swapT)
        } else {
            outLow = lerp(1.0f, 0.25f, p)
            inLow = lerp(0.30f, 1.0f, p)
        }

        val inMid = lerp(0.58f, 1.0f, smoothStep(0f, 0.55f, p))
        val inHigh = lerp(0.68f, 1.0f, smoothStep(0f, 0.48f, p))
        // Subtle incoming HPF breath-in during first 28% of transition
        val inColor = lerp(0.22f, 0f, smoothStep(0f, 0.28f, p))

        val outMid: Float
        val outHigh: Float
        val outColor: Float
        val outEcho: Float
        if (sweepMode == "highpass") {
            val sweepT = smoothStep(0.35f, 1.0f, p)
            outMid = lerp(1.0f, 0.58f, sweepT)
            outHigh = lerp(1.0f, 0.42f, sweepT)
            outColor = lerp(0f, 0.56f, sweepT)
            outEcho = lerp(0f, 0.34f, smoothStep(0.55f, 0.92f, p))
        } else {
            val sweepT = smoothStep(0.34f, 1.0f, p)
            outMid = lerp(1.0f, 0.48f, sweepT)
            outHigh = lerp(1.0f, 0.18f, sweepT)
            outColor = lerp(0f, -0.54f, smoothStep(0.45f, 1.0f, p))
            outEcho = lerp(0f, 0.26f, smoothStep(0.62f, 0.94f, p))
        }

        val phase = when {
            p < (swapAt - 0.10f) -> "PHRASE IN"
            p <= (swapAt + 0.10f) -> "BASS SWAP"
            p < 0.80f -> if (sweepMode == "highpass") "HPF SWEEP" else "LPF SWEEP"
            else -> "ECHO FEATHER"
        }

        return DjTransitionCurveFrame(
            outgoingVolume = outVol,
            incomingVolume = inVol,
            outgoingLowGain = outLow,
            outgoingMidGain = outMid,
            outgoingHighGain = outHigh,
            incomingLowGain = inLow,
            incomingMidGain = inMid,
            incomingHighGain = inHigh,
            crossfader = easedP,
            outgoingColorFilter = outColor,
            incomingColorFilter = inColor,
            outgoingEchoMix = outEcho,
            incomingEchoMix = 0f,
            phaseLabel = phase,
        )
    }

    private fun evaluateEchoDrop(p: Float): DjTransitionCurveFrame {
        val buildT = smoothStep(0f, 0.50f, p)
        val dropT = smoothStep(0.46f, 0.58f, p)
        val tailT = smoothStep(0.56f, 1.0f, p)

        val outVol = (lerp(1.0f, 0.72f, buildT) * lerp(1.0f, 0.28f, dropT) * lerp(1.0f, 0f, tailT)).coerceIn(0f, 1f)
        val inVol = lerp(0.10f, 1.0f, smoothStep(0.38f, 0.56f, p)).coerceIn(0f, 1f)

        val outLow = lerp(1.0f, 0.08f, buildT)
        val outMid = lerp(1.0f, 0.45f, tailT)
        val outHigh = lerp(1.0f, 0.32f, tailT)
        val outColor = lerp(0f, 0.68f, smoothStep(0.10f, 0.65f, p))
        val outEcho = lerp(0.05f, 0.56f, buildT) * lerp(1.0f, 0.35f, tailT)

        val inLow = lerp(0.15f, 1.0f, dropT)
        val inMid = lerp(0.60f, 1.0f, dropT)
        val inHigh = lerp(0.75f, 1.0f, dropT)

        val phase = when {
            p < 0.45f -> "ECHO BUILD"
            p < 0.62f -> "DROP CUT"
            else -> "ECHO TAIL"
        }

        return DjTransitionCurveFrame(
            outgoingVolume = outVol,
            incomingVolume = inVol,
            outgoingLowGain = outLow,
            outgoingMidGain = outMid,
            outgoingHighGain = outHigh,
            incomingLowGain = inLow,
            incomingMidGain = inMid,
            incomingHighGain = inHigh,
            crossfader = smoothStep(0.35f, 0.65f, p),
            outgoingColorFilter = outColor,
            incomingColorFilter = 0f,
            outgoingEchoMix = outEcho.coerceIn(0f, 0.62f),
            incomingEchoMix = 0f,
            phaseLabel = phase,
        )
    }

    private fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t.coerceIn(0f, 1f)

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Dedicated audio-only Media3/ExoPlayer engine for Eclipse Music & Connect speaker playback.
 *
 * Intentionally decoupled from the video `PlayerRuntimeController` so music playback never
 * pollutes Trakt/Simkl scrobbling, WatchProgress, or Continue Watching.
 */
@Singleton
class EclipseAudioPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eclipseMusicClient: EclipseMusicClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _telemetry = MutableStateFlow(EclipseAudioTelemetry())
    val telemetry: StateFlow<EclipseAudioTelemetry> = _telemetry.asStateFlow()

    private val _djTelemetry = MutableStateFlow(DjConsoleTelemetry())
    val djTelemetry: StateFlow<DjConsoleTelemetry> = _djTelemetry.asStateFlow()

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var tickerJob: Job? = null
    private var lyricsJob: Job? = null

    // Dual-deck Pro DJ Engine
    private var deckAPlayer: ExoPlayer? = null
    private var deckBPlayer: ExoPlayer? = null
    private val deckAProcessor = DjDeckAudioProcessor(DjDeckId.A)
    private val deckBProcessor = DjDeckAudioProcessor(DjDeckId.B)
    private var djTickerJob: Job? = null
    private var djAnalyzeJob: Job? = null
    private var djStandbyCueJob: Job? = null
    private var djRecoverJob: Job? = null
    private var djActiveDeck: DjDeckId = DjDeckId.A
    private var djDeckATrackIndex: Int = -1
    private var djDeckBTrackIndex: Int = -1
    private var djMixInProgress: Boolean = false
    private var djMixWaitingForIncomingReady: Boolean = false
    private var djMixWaitStartWallMs: Long = 0L
    private var djMixStartWallMs: Long = 0L
    private var djMixDurationMs: Long = 14_000L
    private var djMixTargetDeck: DjDeckId = DjDeckId.B
    private var djMixActivePlan: EclipseDjTransitionPlan? = null
    private var djMixOutStartSpeed: Float = 1.0f
    private var djMixOutEndSpeed: Float = 1.0f
    private var djMixInStartSpeed: Float = 1.0f
    private var djMixInEndSpeed: Float = 1.0f
    private var djLastMixCompletedWallMs: Long = 0L
    private var djMasterVolume: Float = 1.0f
    private var djPendingMixIndex: Int = -1
    private var djPendingMixManual: Boolean = false
    private var djPendingMixQueuedWallMs: Long = 0L
    private var djLiveFxEndWallMs: Long = 0L
    private var djMixStyle: DjMixStyle = DjMixStyle.AUTO
    private var djLightMode: DjLightMode = DjLightMode.LASER_SHOW
    private var djActiveLastPosMs: Long = -1L
    private var djActiveLastAdvanceWallMs: Long = 0L
    private val djFailedTrackIds = HashSet<String>()
    private val djRetriedTrackIds = HashSet<String>()

    private fun ensurePlayerOnMain(): ExoPlayer {
        player?.let { return it }
        val created = ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        created.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncPlayerSnapshot(fetchLyricsIfNeeded = true)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncPlayerSnapshot(fetchLyricsIfNeeded = false)
                if (isPlaying) startTicker() else stopTicker()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && created.repeatMode == Player.REPEAT_MODE_OFF) {
                    stopTicker()
                }
                syncPlayerSnapshot(fetchLyricsIfNeeded = false)
            }

            override fun onPlayerError(error: PlaybackException) {
                _telemetry.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        error = error.message ?: "Audio playback error",
                    )
                }
            }
        })

        mediaSession = MediaSession.Builder(context, SafeMediaSessionPlayer(created))
            .setId("eclipse_music_session")
            .build()
        player = created
        return created
    }

    suspend fun playQueue(
        tracks: List<EclipseTrack>,
        startIndex: Int = 0,
        autoplay: Boolean = true,
        source: String = "eclipse",
        djSessionId: String? = null,
    ) = withContext(Dispatchers.Main.immediate) {
        stopDjMixInternal(resetTelemetry = true)
        val playable = tracks.filter { it.streamUrl.isNotBlank() }
        if (playable.isEmpty()) return@withContext

        val safeIndex = startIndex.coerceIn(0, playable.lastIndex)
        val exo = ensurePlayerOnMain()
        val mediaItems = playable.map { it.toMediaItem() }

        _telemetry.update { state ->
            state.copy(
                isActive = true,
                isPlaying = autoplay,
                isBuffering = true,
                currentIndex = safeIndex,
                currentTrack = playable[safeIndex],
                positionMs = 0L,
                durationMs = playable[safeIndex].durationSec * 1000L,
                source = source,
                queueSize = playable.size,
                queue = playable,
                djSessionId = djSessionId ?: state.djSessionId,
                error = null,
            )
        }

        exo.setMediaItems(mediaItems, safeIndex, 0L)
        exo.prepare()
        exo.playWhenReady = autoplay
        if (autoplay) startTicker()
        fetchLyricsForTrack(safeIndex, playable[safeIndex])
    }

    suspend fun queueTracks(
        tracks: List<EclipseTrack>,
        mode: String = "append",
    ) = withContext(Dispatchers.Main.immediate) {
        val playable = tracks.filter { it.streamUrl.isNotBlank() }
        if (playable.isEmpty()) return@withContext

        val normalizedMode = mode.trim().lowercase()
        val currentQueue = _telemetry.value.queue
        if (normalizedMode == "replace" || !_telemetry.value.isActive || currentQueue.isEmpty()) {
            playQueue(playable, startIndex = 0, autoplay = true)
            return@withContext
        }

        val exo = ensurePlayerOnMain()
        val mediaItems = playable.map { it.toMediaItem() }
        val updatedQueue = currentQueue.toMutableList()
        val insertIndex = if (normalizedMode == "play_next") {
            (_telemetry.value.currentIndex + 1).coerceIn(0, updatedQueue.size)
        } else {
            updatedQueue.size
        }
        updatedQueue.addAll(insertIndex, playable)
        exo.addMediaItems(insertIndex, mediaItems)

        _telemetry.update { state ->
            state.copy(
                queue = updatedQueue,
                queueSize = updatedQueue.size,
            )
        }
    }

    suspend fun control(action: String, value: Any? = null): Boolean = withContext(Dispatchers.Main.immediate) {
        if (_djTelemetry.value.isActive) {
            return@withContext controlDj(action, value)
        }
        val exo = player ?: return@withContext false
        val normalized = action.trim().lowercase()
        when (normalized) {
            "play" -> {
                exo.playWhenReady = true
                exo.play()
                startTicker()
            }
            "pause" -> {
                exo.pause()
            }
            "toggle", "play_pause", "toggle_play_pause" -> {
                if (exo.isPlaying) exo.pause() else {
                    exo.playWhenReady = true
                    exo.play()
                    startTicker()
                }
            }
            "stop" -> {
                stopInternal(exo)
                return@withContext true
            }
            "next", "skip_next" -> {
                if (exo.hasNextMediaItem()) {
                    exo.seekToNextMediaItem()
                } else if (exo.mediaItemCount > 0 && exo.repeatMode == Player.REPEAT_MODE_ALL) {
                    exo.seekTo(0, 0L)
                }
            }
            "previous", "prev", "skip_prev" -> {
                if (exo.currentPosition > 3_000L) {
                    exo.seekTo(0L)
                } else if (exo.hasPreviousMediaItem()) {
                    exo.seekToPreviousMediaItem()
                } else {
                    exo.seekTo(0L)
                }
            }
            "seek_ms", "seek" -> {
                val posMs = (value as? Number)?.toLong()?.coerceAtLeast(0L) ?: return@withContext false
                exo.seekTo(posMs)
            }
            "volume" -> {
                val vol = (value as? Number)?.toInt()?.coerceIn(0, 100) ?: return@withContext false
                exo.volume = vol / 100f
                _telemetry.update { it.copy(volume = vol) }
                return@withContext true
            }
            "shuffle" -> {
                val enabled = (value as? Boolean) ?: !exo.shuffleModeEnabled
                exo.shuffleModeEnabled = enabled
            }
            "repeat" -> {
                val mode = when (value) {
                    is String -> EclipseRepeatMode.fromWire(value)
                    else -> when (EclipseRepeatMode.fromWire(_telemetry.value.repeat)) {
                        EclipseRepeatMode.OFF -> EclipseRepeatMode.ALL
                        EclipseRepeatMode.ALL -> EclipseRepeatMode.ONE
                        EclipseRepeatMode.ONE -> EclipseRepeatMode.OFF
                    }
                }
                exo.repeatMode = when (mode) {
                    EclipseRepeatMode.OFF -> Player.REPEAT_MODE_OFF
                    EclipseRepeatMode.ONE -> Player.REPEAT_MODE_ONE
                    EclipseRepeatMode.ALL -> Player.REPEAT_MODE_ALL
                }
            }
            else -> return@withContext false
        }
        syncPlayerSnapshot(fetchLyricsIfNeeded = false)
        true
    }

    suspend fun jumpTo(index: Int) = withContext(Dispatchers.Main.immediate) {
        val exo = player ?: return@withContext
        val queue = _telemetry.value.queue
        if (index !in queue.indices) return@withContext
        exo.seekTo(index, 0L)
        exo.playWhenReady = true
        exo.play()
        startTicker()
        syncPlayerSnapshot(fetchLyricsIfNeeded = true)
    }

    suspend fun removeAt(index: Int) = withContext(Dispatchers.Main.immediate) {
        val exo = player ?: return@withContext
        val queue = _telemetry.value.queue
        if (index !in queue.indices) return@withContext
        val updated = queue.toMutableList().apply { removeAt(index) }
        exo.removeMediaItem(index)
        if (updated.isEmpty()) {
            stopInternal(exo)
            return@withContext
        }
        val currentIdx = exo.currentMediaItemIndex.coerceIn(0, updated.lastIndex)
        _telemetry.update { state ->
            state.copy(
                queue = updated,
                queueSize = updated.size,
                currentIndex = currentIdx,
                currentTrack = updated.getOrNull(currentIdx),
            )
        }
    }

    fun pauseForVideo() {
        scope.launch {
            if (_djTelemetry.value.isActive) {
                deckAPlayer?.pause()
                deckBPlayer?.pause()
                syncDjSnapshots()
            }
            val exo = player ?: return@launch
            if (exo.isPlaying) {
                exo.pause()
                syncPlayerSnapshot(fetchLyricsIfNeeded = false)
            }
        }
    }

    private fun stopInternal(exo: ExoPlayer) {
        stopTicker()
        lyricsJob?.cancel()
        exo.stop()
        exo.clearMediaItems()
        _telemetry.value = EclipseAudioTelemetry(volume = (exo.volume * 100f).roundToInt())
    }

    private fun syncPlayerSnapshot(fetchLyricsIfNeeded: Boolean) {
        val exo = player ?: return
        val state = _telemetry.value
        if (!state.isActive) return
        val queue = state.queue
        val idx = exo.currentMediaItemIndex.takeIf { it in queue.indices } ?: state.currentIndex
        val track = queue.getOrNull(idx)
        val durationMs = exo.duration.takeIf { it > 0L }
            ?: track?.durationSec?.takeIf { it > 0 }?.times(1000L)
            ?: 0L
        val repeatWire = when (exo.repeatMode) {
            Player.REPEAT_MODE_ONE -> EclipseRepeatMode.ONE.wireValue
            Player.REPEAT_MODE_ALL -> EclipseRepeatMode.ALL.wireValue
            else -> EclipseRepeatMode.OFF.wireValue
        }
        _telemetry.update { current ->
            current.copy(
                isPlaying = exo.isPlaying,
                isBuffering = exo.playbackState == Player.STATE_BUFFERING,
                currentIndex = idx,
                currentTrack = track,
                positionMs = exo.currentPosition.coerceAtLeast(0L),
                durationMs = durationMs,
                shuffle = exo.shuffleModeEnabled,
                repeat = repeatWire,
                volume = (exo.volume * 100f).roundToInt(),
                queueSize = queue.size,
            )
        }
        if (fetchLyricsIfNeeded && track != null) {
            fetchLyricsForTrack(idx, track)
        }
    }

    private fun fetchLyricsForTrack(index: Int, track: EclipseTrack) {
        if (!track.lyricsLrc.isNullOrBlank()) return
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            val lyrics = eclipseMusicClient.getLyrics(
                title = track.title,
                artist = track.artist,
                album = track.album.takeIf { it.isNotBlank() },
                durationSec = track.durationSec,
            )
            if (!lyrics.isNullOrBlank()) {
                _telemetry.update { state ->
                    val current = state.queue.getOrNull(index) ?: return@update state
                    if (current.id != track.id) return@update state
                    val updatedTrack = current.copy(lyricsLrc = lyrics)
                    val updatedQueue = state.queue.toMutableList().apply { set(index, updatedTrack) }
                    state.copy(
                        queue = updatedQueue,
                        currentTrack = if (state.currentIndex == index) updatedTrack else state.currentTrack,
                    )
                }
            }
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                syncPlayerSnapshot(fetchLyricsIfNeeded = false)
                delay(500L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    // -------------------------------------------------------------------------
    // Dual-Deck Pro AI DJ Engine
    // -------------------------------------------------------------------------

    suspend fun startDjMixSet(
        tracks: List<EclipseTrack>,
        djSessionId: String? = null,
        commentary: String? = null,
        mood: String? = null,
    ) = withContext(Dispatchers.Main.immediate) {
        val rawPlayable = deduplicateDjTracks(tracks.filter { it.streamUrl.isNotBlank() })
        if (rawPlayable.isEmpty()) return@withContext

        val playable = DjHarmonicPlanner.orderAndPlanSet(
            tracks = rawPlayable,
            preferredStyle = djMixStyle,
            preserveFirst = true,
        )

        // Tear down standard single-deck queue cleanly before activating dual DJ decks
        player?.let {
            stopTicker()
            lyricsJob?.cancel()
            it.stop()
            it.clearMediaItems()
        }
        stopDjMixInternal(resetTelemetry = false)

        // Prepare & start Deck A EXCLUSIVELY first so it gets 100% LAN bandwidth & decoder priority!
        val deckA = ensureDjDeckPlayer(DjDeckId.A)

        djActiveDeck = DjDeckId.A
        djDeckATrackIndex = 0
        djDeckBTrackIndex = -1
        djMixInProgress = false
        djMixWaitingForIncomingReady = false
        djPendingMixIndex = -1
        djMixActivePlan = null
        djLastMixCompletedWallMs = 0L
        djLiveFxEndWallMs = 0L
        djActiveLastPosMs = -1L
        djActiveLastAdvanceWallMs = System.currentTimeMillis()
        djFailedTrackIds.clear()
        djRetriedTrackIds.clear()

        val first = playable[0]
        val second = playable.getOrNull(1)
        val firstCuePlan = first.djMeta?.transitionPlan

        _djTelemetry.value = DjConsoleTelemetry(
            isActive = true,
            isPreparing = false,
            bootStatus = null,
            isMixing = false,
            quantizePending = false,
            activeDeck = DjDeckId.A,
            deckA = buildInitialDeckSnapshot(DjDeckId.A, first, isPlaying = true),
            deckB = buildInitialDeckSnapshot(DjDeckId.B, second, isPlaying = false, isCued = second != null),
            crossfader = 0f,
            mixPhaseLabel = null,
            djSessionId = djSessionId,
            commentary = commentary ?: "Pro AI DJ engaged — harmonic beatmatching & bass swap active",
            mood = mood,
            activeTransitionNote = firstCuePlan?.djNote,
            masterBpm = first.resolvedBpm(),
            beatNumber = 1,
            phraseBar = 1,
            beatPhase = 0f,
            clubLightPulse = 0.6f,
            mixStyle = djMixStyle,
            lightMode = djLightMode,
            queue = playable,
            currentIndex = 0,
            nextTrack = second,
            error = null,
        )

        prepareDjDeck(
            deckId = DjDeckId.A,
            track = first,
            trackIndex = 0,
            cueMs = 0L,
            volume = djMasterVolume,
            autoPlay = true,
        )

        // Sync standard telemetry so bottom mini-bar and NowPlaying remain accurate
        syncStandardTelemetryFromDj(first, playable, 0, djSessionId)
        deckA.playWhenReady = true
        deckA.play()
        Log.d("EclipseAudioPlayer", "startDjMixSet started with ${playable.size} tracks; deckA=${first.title}, deckB=${second?.title}")
        startDjTicker()

        // Cue Deck B as soon as Deck A reaches READY (or after 1.5s max) so Deck B is pre-buffered well before mix-out!
        djStandbyCueJob?.cancel()
        djStandbyCueJob = scope.launch {
            var waited = 0L
            while (isActive && _djTelemetry.value.isActive && waited < 1_500L) {
                if (deckA.playbackState == Player.STATE_READY) break
                delay(150L)
                waited += 150L
            }
            if (!isActive || !_djTelemetry.value.isActive) return@launch
            val curState = _djTelemetry.value
            val nextIdx = findNextPlayableIndex(curState.queue, curState.currentIndex)
            val nextTr = curState.queue.getOrNull(nextIdx)
            if (nextTr != null && !djMixInProgress && djDeckBTrackIndex < 0 && djActiveDeck == DjDeckId.A) {
                val cueMs = safeIncomingCueMs(curState.queue.getOrNull(curState.currentIndex)?.djMeta?.transitionPlan, nextTr)
                prepareDjDeck(
                    deckId = DjDeckId.B,
                    track = nextTr,
                    trackIndex = nextIdx,
                    cueMs = cueMs,
                    volume = 0f,
                    autoPlay = false,
                )
            }
            delay(1_200L)
            if (isActive && _djTelemetry.value.isActive) {
                scheduleUpcomingWaveformAnalysis(startIdx = 0)
            }
        }
    }

    private fun safeIncomingCueMs(plan: EclipseDjTransitionPlan?, incoming: EclipseTrack): Long {
        if (incoming.djMeta?.analyzed != true) return 0L
        val raw = plan?.incomingCueMs ?: incoming.djMeta.mixInMs
        return raw.takeIf { it in 2_000L..25_000L } ?: 0L
    }

    private fun deduplicateDjTracks(tracks: List<EclipseTrack>): List<EclipseTrack> {
        val seenIds = HashSet<String>()
        val seenKeys = HashSet<String>()
        val out = ArrayList<EclipseTrack>(tracks.size)
        for (t in tracks) {
            val idKey = t.id.trim()
            val normTitle = t.title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")
            val normArtist = t.artist.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")
            val pairKey = "$normTitle|$normArtist"
            if (idKey.isNotBlank() && idKey in seenIds) continue
            if (normTitle.isNotBlank() && pairKey in seenKeys) continue
            if (idKey.isNotBlank()) seenIds.add(idKey)
            if (normTitle.isNotBlank()) seenKeys.add(pairKey)
            out.add(t)
        }
        return out
    }

    private fun findNextPlayableIndex(queue: List<EclipseTrack>, afterIdx: Int): Int {
        for (i in (afterIdx + 1) until queue.size) {
            val t = queue[i]
            if (t.streamUrl.isNotBlank() && (t.id.isBlank() || t.id !in djFailedTrackIds)) {
                return i
            }
        }
        return -1
    }

    fun setDjBootState(
        isPreparing: Boolean,
        statusMessage: String? = null,
        error: String? = null,
        mood: String? = null,
    ) {
        _djTelemetry.update { current ->
            current.copy(
                isPreparing = isPreparing,
                bootStatus = statusMessage,
                mood = mood ?: current.mood,
                error = error ?: if (isPreparing) null else current.error,
                mixStyle = djMixStyle,
                lightMode = djLightMode,
            )
        }
    }

    /**
     * Merges background-resolved tracks (or upgraded AI curation) into the active DJ queue
     * without interrupting the playing deck or corrupting an already-cued standby deck.
     */
    suspend fun patchDjQueueTracks(
        resolvedTracks: List<EclipseTrack>,
        replaceUpcoming: Boolean = false,
        commentary: String? = null,
        djSessionId: String? = null,
    ) = withContext(Dispatchers.Main.immediate) {
        val valid = deduplicateDjTracks(resolvedTracks.filter { it.streamUrl.isNotBlank() })
        if (valid.isEmpty()) return@withContext
        val state = _djTelemetry.value
        if (!state.isActive) return@withContext

        val currentIdx = state.currentIndex.coerceIn(0, state.queue.lastIndex.coerceAtLeast(0))
        val standbyDeck = if (djActiveDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A
        val standbyIdx = if (standbyDeck == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex
        val pinNext = !replaceUpcoming && standbyIdx == currentIdx + 1 && standbyIdx in state.queue.indices

        val updatedQueue: MutableList<EclipseTrack>
        if (replaceUpcoming && !djMixInProgress) {
            // Keep currently playing track at currentIdx, upgrade tracks currentIdx+1..N with fresh AI crate!
            val currentTrack = state.queue.getOrNull(currentIdx)
            val prefix = state.queue.subList(0, (currentIdx + 1).coerceAtMost(state.queue.size))
            val curId = currentTrack?.id.orEmpty()
            val curTitle = currentTrack?.title?.trim()?.lowercase().orEmpty()
            val filteredNew = valid.filter { tr ->
                (tr.id.isBlank() || tr.id != curId) &&
                    tr.title.trim().lowercase() != curTitle
            }
            if (filteredNew.isEmpty()) return@withContext
            val plannedTail = DjHarmonicPlanner.orderAndPlanSet(
                tracks = listOfNotNull(currentTrack) + filteredNew,
                preferredStyle = djMixStyle,
                preserveFirst = true,
            )
            updatedQueue = ArrayList<EclipseTrack>(prefix.size + filteredNew.size).apply {
                addAll(prefix.dropLast(if (currentTrack != null) 1 else 0))
                addAll(plannedTail)
            }
        } else {
            val existingIds = state.queue.map { it.id }.toHashSet()
            val existingPairs = state.queue.map { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }.toHashSet()
            val working = state.queue.toMutableList()
            var addedAny = false
            for (incoming in valid) {
                val existingIdx = working.indexOfFirst { it.id == incoming.id && incoming.id.isNotBlank() }
                val pair = "${incoming.title.trim().lowercase()}|${incoming.artist.trim().lowercase()}"
                if (existingIdx >= 0) {
                    val prev = working[existingIdx]
                    if (prev.streamUrl.isBlank()) {
                        working[existingIdx] = prev.copy(
                            streamUrl = incoming.streamUrl,
                            artworkUrl = incoming.artworkUrl.ifBlank { prev.artworkUrl },
                            backdropUrl = incoming.backdropUrl.ifBlank { prev.backdropUrl },
                            durationSec = incoming.durationSec.takeIf { it > 0 } ?: prev.durationSec,
                        )
                        addedAny = true
                    }
                } else if ((incoming.id.isBlank() || incoming.id !in existingIds) && pair !in existingPairs) {
                    working.add(incoming)
                    if (incoming.id.isNotBlank()) existingIds.add(incoming.id)
                    existingPairs.add(pair)
                    addedAny = true
                }
            }
            if (!addedAny) return@withContext

            // Pin currentIdx (and currentIdx+1 if already cued on standby deck!) so loaded Deck B index NEVER drifts!
            val pinEnd = (if (pinNext) currentIdx + 1 else currentIdx).coerceAtMost(working.lastIndex)
            val lockedPrefix = working.subList(0, pinEnd)
            val sortableTail = DjHarmonicPlanner.orderAndPlanSet(
                tracks = working.subList(pinEnd, working.size),
                preferredStyle = djMixStyle,
                preserveFirst = true,
            )
            updatedQueue = ArrayList<EclipseTrack>(working.size).apply {
                addAll(lockedPrefix)
                addAll(sortableTail)
            }
        }

        val nextIdx = findNextPlayableIndex(updatedQueue, currentIdx)
        val nextTrack = updatedQueue.getOrNull(nextIdx)
        val currentTrack = updatedQueue.getOrNull(currentIdx)

        _djTelemetry.update {
            it.copy(
                queue = updatedQueue,
                nextTrack = nextTrack,
                djSessionId = djSessionId ?: it.djSessionId,
                commentary = commentary ?: it.commentary,
                activeTransitionNote = currentTrack?.djMeta?.transitionPlan?.djNote ?: it.activeTransitionNote,
            )
        }
        _telemetry.update {
            it.copy(
                queue = updatedQueue,
                queueSize = updatedQueue.size,
                djSessionId = djSessionId ?: it.djSessionId,
            )
        }

        // Cue standby deck if empty OR if we replaced the upcoming crate with upgraded AI tracks
        if (!djMixInProgress && nextTrack != null && (standbyIdx < 0 || replaceUpcoming)) {
            val cueMs = safeIncomingCueMs(currentTrack?.djMeta?.transitionPlan, nextTrack)
            prepareDjDeck(
                deckId = standbyDeck,
                track = nextTrack,
                trackIndex = nextIdx,
                cueMs = cueMs,
                volume = 0f,
                autoPlay = false,
            )
        }
    }

    fun cycleDjMixStyle() {
        val all = DjMixStyle.entries
        djMixStyle = all[(all.indexOf(djMixStyle) + 1) % all.size]
        val state = _djTelemetry.value
        val updatedQueue = if (state.isActive && state.currentIndex in state.queue.indices) {
            val idx = state.currentIndex
            val cur = state.queue[idx]
            val next = state.queue.getOrNull(idx + 1)
            if (next != null) {
                val replanned = DjHarmonicPlanner.buildTransitionPlan(cur, next, djMixStyle)
                val updatedCur = cur.copy(djMeta = (cur.djMeta ?: EclipseDjTrackMeta()).copy(transitionPlan = replanned))
                state.queue.toMutableList().apply { set(idx, updatedCur) }
            } else {
                state.queue
            }
        } else {
            state.queue
        }
        val activeNote = updatedQueue.getOrNull(state.currentIndex)?.djMeta?.transitionPlan?.djNote
        _djTelemetry.update {
            it.copy(
                mixStyle = djMixStyle,
                queue = updatedQueue,
                activeTransitionNote = activeNote ?: it.activeTransitionNote,
                commentary = "Mix Style: ${djMixStyle.label}",
            )
        }
    }

    fun cycleDjLightMode() {
        val all = DjLightMode.entries
        djLightMode = all[(all.indexOf(djLightMode) + 1) % all.size]
        _djTelemetry.update { it.copy(lightMode = djLightMode) }
    }

    fun triggerLiveFxBurst() {
        if (!_djTelemetry.value.isActive || djMixInProgress) return
        djLiveFxEndWallMs = System.currentTimeMillis() + 2_400L
        _djTelemetry.update { it.copy(mixPhaseLabel = "DUB ECHO FX") }
    }

    suspend fun triggerDjMixNow(): Boolean = withContext(Dispatchers.Main.immediate) {
        val state = _djTelemetry.value
        if (!state.isActive || djMixInProgress) return@withContext false
        val incomingIdx = findNextPlayableIndex(state.queue, state.currentIndex)
        if (incomingIdx < 0) return@withContext false
        val activePlayer = getDeckPlayer(djActiveDeck)
        if (activePlayer?.isPlaying == true) {
            // Pre-warm standby deck immediately if not yet prepared so beat-locked launch has ZERO buffering delay!
            val standbyDeck = if (djActiveDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A
            val standbyPlayer = ensureDjDeckPlayer(standbyDeck)
            val standbyIdx = if (standbyDeck == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex
            if (standbyIdx != incomingIdx || standbyPlayer.playbackState == Player.STATE_IDLE || standbyPlayer.playerError != null) {
                val nextTr = state.queue[incomingIdx]
                val cueMs = safeIncomingCueMs(state.queue.getOrNull(state.currentIndex)?.djMeta?.transitionPlan, nextTr)
                prepareDjDeck(standbyDeck, nextTr, incomingIdx, cueMs, volume = 0f, autoPlay = false)
            }
            // Quantize to the next beat boundary (snappy < 550ms) so kicks align cleanly!
            djPendingMixIndex = incomingIdx
            djPendingMixManual = true
            djPendingMixQueuedWallMs = System.currentTimeMillis()
            _djTelemetry.update {
                it.copy(
                    quantizePending = true,
                    mixPhaseLabel = "BEAT LOCK…",
                )
            }
        } else {
            beginMixTransition(outgoingDeck = djActiveDeck, incomingTrackIndex = incomingIdx, manualTrigger = true)
        }
        true
    }

    suspend fun injectDjSurprises(
        surprises: List<EclipseTrack>,
        commentary: String? = null,
    ) = withContext(Dispatchers.Main.immediate) {
        val valid = surprises.filter { it.streamUrl.isNotBlank() }
        if (valid.isEmpty()) return@withContext
        val state = _djTelemetry.value
        if (!state.isActive) {
            startDjMixSet(valid, djSessionId = state.djSessionId, commentary = commentary, mood = "wildcard")
            return@withContext
        }
        val insertAt = (state.currentIndex + 1).coerceIn(0, state.queue.size)
        val updated = state.queue.toMutableList().apply { addAll(insertAt, valid) }
        val currentTrack = updated.getOrNull(state.currentIndex)
        val nextTrack = updated.getOrNull(insertAt)?.let { tr ->
            val meta = tr.djMeta ?: EclipseDjTrackMeta(isWildcard = true)
            tr.copy(
                djMeta = meta.copy(
                    isWildcard = true,
                    waveform = meta.waveform.ifEmpty {
                        DjHarmonicPlanner.synthesizeContourWaveform("${tr.id}|${tr.title}", meta.energy)
                    },
                ),
            )
        }
        if (nextTrack != null) {
            updated[insertAt] = nextTrack
        }
        if (currentTrack != null && nextTrack != null) {
            val plan = DjHarmonicPlanner.buildTransitionPlan(currentTrack, nextTrack, djMixStyle)
            updated[state.currentIndex] = currentTrack.copy(
                djMeta = (currentTrack.djMeta ?: EclipseDjTrackMeta()).copy(transitionPlan = plan),
            )
        }
        val standbyDeck = if (djActiveDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A

        _djTelemetry.update {
            it.copy(
                queue = updated,
                nextTrack = nextTrack,
                activeTransitionNote = updated.getOrNull(state.currentIndex)?.djMeta?.transitionPlan?.djNote
                    ?: it.activeTransitionNote,
                commentary = commentary ?: "Wildcard surprise crate pick dropped onto Deck ${standbyDeck.name}!",
            )
        }
        if (!djMixInProgress && nextTrack != null) {
            val outTrack = updated.getOrNull(state.currentIndex)
            val cueMs = outTrack?.djMeta?.transitionPlan?.incomingCueMs ?: nextTrack.djMeta?.mixInMs ?: 8_000L
            prepareDjDeck(
                deckId = standbyDeck,
                track = nextTrack,
                trackIndex = insertAt,
                cueMs = cueMs,
                volume = 0f,
                autoPlay = false,
            )
        }
        scheduleUpcomingWaveformAnalysis(startIdx = state.currentIndex)
    }

    suspend fun stopDjMix() = withContext(Dispatchers.Main.immediate) {
        stopDjMixInternal(resetTelemetry = true)
        _telemetry.value = EclipseAudioTelemetry(volume = (djMasterVolume * 100f).roundToInt())
    }

    private fun controlDj(action: String, value: Any?): Boolean {
        val activePlayer = getDeckPlayer(djActiveDeck) ?: return false
        val standbyPlayer = getDeckPlayer(if (djActiveDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A)
        when (action.trim().lowercase()) {
            "play" -> {
                activePlayer.playWhenReady = true
                activePlayer.play()
                if (djMixInProgress) standbyPlayer?.play()
                startDjTicker()
            }
            "pause" -> {
                activePlayer.pause()
                standbyPlayer?.pause()
            }
            "toggle", "play_pause", "toggle_play_pause" -> {
                if (activePlayer.isPlaying) {
                    activePlayer.pause()
                    standbyPlayer?.pause()
                } else {
                    activePlayer.playWhenReady = true
                    activePlayer.play()
                    if (djMixInProgress) standbyPlayer?.play()
                    startDjTicker()
                }
            }
            "stop" -> {
                stopDjMixInternal(resetTelemetry = true)
                _telemetry.value = EclipseAudioTelemetry(volume = (djMasterVolume * 100f).roundToInt())
                return true
            }
            "next", "skip_next" -> {
                scope.launch { triggerDjMixNow() }
            }
            "seek_ms", "seek" -> {
                val posMs = (value as? Number)?.toLong()?.coerceAtLeast(0L) ?: return false
                activePlayer.seekTo(posMs)
            }
            "volume" -> {
                val vol = (value as? Number)?.toInt()?.coerceIn(0, 100) ?: return false
                djMasterVolume = vol / 100f
                if (!djMixInProgress) {
                    activePlayer.volume = djMasterVolume
                }
                _telemetry.update { it.copy(volume = vol) }
                return true
            }
            else -> return false
        }
        syncDjSnapshots()
        return true
    }

    @OptIn(UnstableApi::class)
    private fun ensureDjDeckPlayer(deckId: DjDeckId): ExoPlayer {
        val existing = if (deckId == DjDeckId.A) deckAPlayer else deckBPlayer
        if (existing != null) return existing

        val processor = if (deckId == DjDeckId.A) deckAProcessor else deckBProcessor
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(processor))
                    .build()
            }
        }
        // Ultra-low-latency audio buffer thresholds for instant DJ deck launch & cueing
        val fastLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 8_000,
                /* maxBufferMs = */ 25_000,
                /* bufferForPlaybackMs = */ 250,
                /* bufferForPlaybackAfterRebufferMs = */ 600,
            )
            .build()

        val created = ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(fastLoadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        created.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!_djTelemetry.value.isActive) return
                if (playbackState == Player.STATE_ENDED && deckId == djActiveDeck) {
                    if (djMixInProgress) {
                        val inPlayer = getDeckPlayer(djMixTargetDeck)
                        if (inPlayer?.isPlaying == true || inPlayer?.playbackState == Player.STATE_READY) {
                            completeMixTransition()
                        } else {
                            // Incoming deck wasn't ready yet when outgoing ended — force-play incoming cleanly
                            val targetIdx = if (djMixTargetDeck == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex
                            val fallbackIdx = if (targetIdx in _djTelemetry.value.queue.indices) targetIdx
                            else findNextPlayableIndex(_djTelemetry.value.queue, _djTelemetry.value.currentIndex)
                            if (fallbackIdx >= 0) {
                                hardAdvanceToTrack(fallbackIdx, preferredDeck = djMixTargetDeck)
                            }
                        }
                    } else {
                        val nextIdx = findNextPlayableIndex(_djTelemetry.value.queue, _djTelemetry.value.currentIndex)
                        if (nextIdx >= 0) {
                            hardAdvanceToTrack(nextIdx, preferredDeck = if (deckId == DjDeckId.A) DjDeckId.B else DjDeckId.A)
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("EclipseAudioPlayer", "DJ Deck ${deckId.name} playback error: ${error.errorCodeName} ${error.message}", error)
                if (_djTelemetry.value.isActive) {
                    handleDeckPlaybackError(deckId, error.message ?: error.errorCodeName)
                }
            }
        })

        if (deckId == DjDeckId.A) deckAPlayer = created else deckBPlayer = created
        return created
    }

    /**
     * Bulletproof recovery for BOTH active AND standby/incoming deck failures:
     * 1) Retries once via fresh bridge URL resolution at cueMs=0L (fixes expired URLs & Range-seek stalls).
     * 2) If retry fails, marks track unplayable and automatically skips to the next healthy track without ever stalling!
     */
    private fun handleDeckPlaybackError(deckId: DjDeckId, reason: String) {
        val state = _djTelemetry.value
        if (!state.isActive) return
        val failedIdx = if (deckId == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex
        val failedTrack = state.queue.getOrNull(failedIdx)
        val trackKey = failedTrack?.id?.takeIf { it.isNotBlank() } ?: "idx_$failedIdx"

        // Attempt 1 automatic self-heal re-resolve at cue=0L before skipping
        if (failedTrack != null && trackKey !in djRetriedTrackIds) {
            djRetriedTrackIds.add(trackKey)
            Log.w("EclipseAudioPlayer", "Self-healing Deck ${deckId.name} track '${failedTrack.title}' ($reason) — re-resolving at 0ms")
            djRecoverJob?.cancel()
            djRecoverJob = scope.launch {
                val refreshed = runCatching {
                    eclipseMusicClient.resolveQueue(listOf(failedTrack.copy(streamUrl = "")), includeLyrics = false)
                        .getOrNull()?.firstOrNull()?.takeIf { it.streamUrl.isNotBlank() }
                }.getOrNull()
                if (!isActive || !_djTelemetry.value.isActive) return@launch
                val retryTrack = if (refreshed != null) {
                    failedTrack.copy(streamUrl = refreshed.streamUrl)
                } else {
                    failedTrack
                }
                if (refreshed != null && failedIdx in _djTelemetry.value.queue.indices) {
                    _djTelemetry.update { st ->
                        val q = st.queue.toMutableList()
                        if (failedIdx in q.indices && q[failedIdx].id == failedTrack.id) {
                            q[failedIdx] = retryTrack
                        }
                        st.copy(queue = q)
                    }
                }
                val isCurrentlyPlayingTarget = deckId == djActiveDeck || (djMixInProgress && deckId == djMixTargetDeck)
                prepareDjDeck(
                    deckId = deckId,
                    track = retryTrack,
                    trackIndex = failedIdx,
                    cueMs = 0L,
                    volume = if (deckId == djActiveDeck && !djMixInProgress) djMasterVolume else 0f,
                    autoPlay = isCurrentlyPlayingTarget,
                )
                if (djMixInProgress && deckId == djMixTargetDeck) {
                    djMixWaitingForIncomingReady = true
                    djMixWaitStartWallMs = System.currentTimeMillis()
                }
            }
            return
        }

        // Already retried — mark unplayable and cleanly advance/skip!
        djFailedTrackIds.add(trackKey)
        Log.w("EclipseAudioPlayer", "Skipping unplayable track '${failedTrack?.title}' on Deck ${deckId.name} ($reason)")
        val searchFrom = maxOf(failedIdx, state.currentIndex)
        val nextIdx = findNextPlayableIndex(state.queue, searchFrom)

        if (deckId == djActiveDeck) {
            if (nextIdx >= 0) {
                hardAdvanceToTrack(nextIdx, preferredDeck = if (deckId == DjDeckId.A) DjDeckId.B else DjDeckId.A)
            } else {
                _djTelemetry.update { it.copy(error = "No more playable tracks in set ($reason)") }
            }
        } else {
            // Standby or incoming deck failed! Keep active deck playing smoothly and swap in the next healthy track!
            val nextTrack = state.queue.getOrNull(nextIdx)
            if (nextTrack != null) {
                prepareDjDeck(
                    deckId = deckId,
                    track = nextTrack,
                    trackIndex = nextIdx,
                    cueMs = 0L,
                    volume = 0f,
                    autoPlay = djMixInProgress && deckId == djMixTargetDeck,
                )
                _djTelemetry.update { it.copy(nextTrack = nextTrack) }
                if (djMixInProgress && deckId == djMixTargetDeck) {
                    djMixWaitingForIncomingReady = true
                    djMixWaitStartWallMs = System.currentTimeMillis()
                    getDeckPlayer(djActiveDeck)?.volume = djMasterVolume
                    getDeckProcessor(djActiveDeck).resetEq()
                    _djTelemetry.update {
                        it.copy(
                            mixProgress = 0f,
                            mixPhaseLabel = "SKIPPED BAD TRACK • CUEING…",
                        )
                    }
                }
            } else {
                // No healthy upcoming tracks left — abort mix cleanly so active deck finishes uninterrupted
                if (djMixInProgress && deckId == djMixTargetDeck) {
                    djMixInProgress = false
                    djMixWaitingForIncomingReady = false
                    getDeckPlayer(djActiveDeck)?.volume = djMasterVolume
                    getDeckProcessor(djActiveDeck).resetEq()
                }
                if (deckId == DjDeckId.A) djDeckATrackIndex = -1 else djDeckBTrackIndex = -1
                _djTelemetry.update {
                    it.copy(
                        isMixing = false,
                        quantizePending = false,
                        nextTrack = null,
                        mixPhaseLabel = null,
                    )
                }
            }
        }
    }

    /**
     * Cleanly switches playback straight to [targetIndex] on [preferredDeck] when the outgoing track
     * already ended or errored, resetting mixer state so the booth NEVER stalls.
     */
    private fun hardAdvanceToTrack(targetIndex: Int, preferredDeck: DjDeckId) {
        val state = _djTelemetry.value
        val track = state.queue.getOrNull(targetIndex) ?: return
        val otherDeck = if (preferredDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A

        getDeckPlayer(otherDeck)?.let {
            it.pause()
            it.volume = 0f
            it.playbackParameters = PlaybackParameters.DEFAULT
        }
        getDeckProcessor(otherDeck).resetEq()

        val targetPlayer = ensureDjDeckPlayer(preferredDeck)
        val assignedIdx = if (preferredDeck == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex
        if (assignedIdx != targetIndex || targetPlayer.playbackState == Player.STATE_IDLE || targetPlayer.playbackState == Player.STATE_ENDED || targetPlayer.playerError != null) {
            prepareDjDeck(
                deckId = preferredDeck,
                track = track,
                trackIndex = targetIndex,
                cueMs = 0L,
                volume = djMasterVolume,
                autoPlay = true,
            )
        } else {
            getDeckProcessor(preferredDeck).resetEq()
            targetPlayer.playbackParameters = PlaybackParameters.DEFAULT
            targetPlayer.volume = djMasterVolume
            targetPlayer.playWhenReady = true
            targetPlayer.play()
        }

        djActiveDeck = preferredDeck
        djMixInProgress = false
        djMixWaitingForIncomingReady = false
        djPendingMixIndex = -1
        djActiveLastPosMs = -1L
        djActiveLastAdvanceWallMs = System.currentTimeMillis()

        val afterIdx = findNextPlayableIndex(state.queue, targetIndex)
        val afterTrack = state.queue.getOrNull(afterIdx)

        _djTelemetry.update {
            it.copy(
                isMixing = false,
                quantizePending = false,
                activeDeck = preferredDeck,
                crossfader = if (preferredDeck == DjDeckId.A) 0f else 1f,
                mixProgress = 0f,
                mixPhaseLabel = null,
                currentIndex = targetIndex,
                nextTrack = afterTrack,
                masterBpm = track.resolvedBpm(),
                activeTransitionNote = track.djMeta?.transitionPlan?.djNote ?: it.activeTransitionNote,
                error = null,
            )
        }
        syncStandardTelemetryFromDj(track, state.queue, targetIndex, state.djSessionId)

        if (afterTrack != null) {
            val cueMs = safeIncomingCueMs(track.djMeta?.transitionPlan, afterTrack)
            prepareDjDeck(
                deckId = otherDeck,
                track = afterTrack,
                trackIndex = afterIdx,
                cueMs = cueMs,
                volume = 0f,
                autoPlay = false,
            )
        } else {
            if (otherDeck == DjDeckId.A) djDeckATrackIndex = -1 else djDeckBTrackIndex = -1
        }
        scheduleUpcomingWaveformAnalysis(startIdx = targetIndex)
    }

    private fun prepareDjDeck(
        deckId: DjDeckId,
        track: EclipseTrack,
        trackIndex: Int,
        cueMs: Long,
        volume: Float,
        autoPlay: Boolean,
    ) {
        val exo = ensureDjDeckPlayer(deckId)
        val proc = getDeckProcessor(deckId)
        proc.resetEq()
        if (deckId == DjDeckId.A) djDeckATrackIndex = trackIndex else djDeckBTrackIndex = trackIndex

        val safeCue = cueMs.coerceIn(0L, ((track.durationSec - 15).coerceAtLeast(0)) * 1000L)
        exo.volume = volume.coerceIn(0f, 1f)
        exo.playbackParameters = PlaybackParameters.DEFAULT
        exo.setMediaItem(track.toMediaItem(), safeCue)
        exo.prepare()
        exo.playWhenReady = autoPlay
        if (autoPlay) exo.play() else exo.pause()
    }

    private fun beginMixTransition(
        outgoingDeck: DjDeckId,
        incomingTrackIndex: Int,
        manualTrigger: Boolean,
    ) {
        val state = _djTelemetry.value
        val queue = state.queue
        val inTrack = queue.getOrNull(incomingTrackIndex) ?: return
        val outTrack = queue.getOrNull(state.currentIndex)
        val targetDeck = if (outgoingDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A
        val inPlayer = ensureDjDeckPlayer(targetDeck)
        val outPlayer = getDeckPlayer(outgoingDeck)

        djPendingMixIndex = -1
        djLiveFxEndWallMs = 0L

        val basePlan = outTrack?.djMeta?.transitionPlan
            ?: outTrack?.let { DjHarmonicPlanner.buildTransitionPlan(it, inTrack, djMixStyle) }
        val plan = if (djMixStyle != DjMixStyle.AUTO && outTrack != null) {
            DjHarmonicPlanner.buildTransitionPlan(outTrack, inTrack, djMixStyle)
        } else {
            basePlan
        }

        val currentAssignedIdx = if (targetDeck == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex
        val needsPrepare = currentAssignedIdx != incomingTrackIndex ||
            inPlayer.playbackState == Player.STATE_IDLE ||
            inPlayer.playbackState == Player.STATE_ENDED ||
            inPlayer.playerError != null
        if (needsPrepare) {
            val cueMs = safeIncomingCueMs(plan, inTrack)
            prepareDjDeck(
                deckId = targetDeck,
                track = inTrack,
                trackIndex = incomingTrackIndex,
                cueMs = cueMs,
                volume = 0f,
                autoPlay = false,
            )
        }

        val outMeterBpm = getDeckProcessor(outgoingDeck).snapshot().estimatedBpm
        val baseOutBpm = if (outTrack?.djMeta?.analyzed == true) {
            outTrack.resolvedBpm()
        } else if (outMeterBpm in 75f..178f) {
            outMeterBpm
        } else {
            outTrack?.resolvedBpm() ?: 122f
        }
        val outBpm = baseOutBpm * (outPlayer?.playbackParameters?.speed ?: 1f)
        val tempoMatch = DjHarmonicPlanner.computeTempoMatch(outBpm, inTrack.resolvedBpm(), djMixStyle)
        val tempoRatio = (plan?.targetTempoRatio ?: tempoMatch.targetTempoRatio).coerceIn(0.92f, 1.08f)
        val style = (plan?.transitionStyle ?: tempoMatch.transitionStyle).uppercase()

        // Configure tempo sync & optional dual-deck TEMPO_RAMP
        djMixOutStartSpeed = outPlayer?.playbackParameters?.speed ?: 1.0f
        djMixInStartSpeed = tempoRatio
        if (style == "TEMPO_RAMP") {
            val targetOutSpeed = (tempoMatch.effectiveIncomingBpm / baseOutBpm).coerceIn(0.92f, 1.08f)
            djMixOutEndSpeed = targetOutSpeed
            djMixInEndSpeed = 1.0f
        } else {
            djMixOutEndSpeed = djMixOutStartSpeed
            djMixInEndSpeed = tempoRatio
        }

        // Beat-synced 3/4-beat (dotted eighth) Dub Echo delay time
        val beatMs = (60_000f / outBpm.coerceIn(65f, 190f))
        val echoDelay = (beatMs * 0.75f).coerceIn(180f, 750f)
        getDeckProcessor(outgoingDeck).apply {
            echoDelayMs = echoDelay
            echoFeedback = if (style == "ECHO_DROP") 0.62f else 0.48f
        }

        inPlayer.playbackParameters = PlaybackParameters(djMixInStartSpeed, 1.0f)
        inPlayer.volume = 0f
        getDeckProcessor(targetDeck).apply {
            lowGain = if (plan?.bassSwap != false) 0.06f else 0.30f
            midGain = 0.58f
            highGain = 0.68f
            colorFilter = if (style == "ECHO_DROP") 0f else 0.22f
            echoMix = 0f
        }
        inPlayer.playWhenReady = true
        inPlayer.play()

        djMixInProgress = true
        val alreadyReady = inPlayer.playbackState == Player.STATE_READY && inPlayer.isPlaying
        djMixWaitingForIncomingReady = !alreadyReady
        djMixWaitStartWallMs = System.currentTimeMillis()
        djMixStartWallMs = System.currentTimeMillis()
        val beatsForFade = when {
            style == "ECHO_DROP" -> 8
            manualTrigger -> 16
            else -> tempoMatch.beats
        }
        val beatQuantizedDuration = DjHarmonicPlanner.beatAlignedFadeMs(
            bpm = outBpm,
            beats = beatsForFade,
            minMs = if (style == "ECHO_DROP") 4_000L else 7_500L,
            maxMs = if (manualTrigger) 12_000L else 18_000L,
        )
        djMixDurationMs = plan?.fadeMs?.takeIf { !manualTrigger && style != "ECHO_DROP" }?.coerceIn(7_500L, 18_000L)
            ?: beatQuantizedDuration

        djMixTargetDeck = targetDeck
        djMixActivePlan = plan ?: EclipseDjTransitionPlan(
            fadeMs = djMixDurationMs,
            outgoingBpm = outBpm,
            incomingBpm = inTrack.resolvedBpm(),
            targetTempoRatio = tempoRatio,
            bassSwap = tempoMatch.bassSwap,
            bassSwapFraction = tempoMatch.bassSwapFraction,
            filterSweep = tempoMatch.filterSweep,
            transitionStyle = style,
            djNote = "$beatsForFade-Beat $style • ${outBpm.roundToInt()}→${inTrack.resolvedBpm().roundToInt()} BPM",
        )

        if (outPlayer?.isPlaying != true && outPlayer != null && outPlayer.playbackState == Player.STATE_READY) {
            outPlayer.play()
        }
        startDjTicker()
        _djTelemetry.update {
            it.copy(
                isMixing = true,
                quantizePending = false,
                mixProgress = 0f,
                mixPhaseLabel = if (djMixWaitingForIncomingReady) "BUFFERING DECK ${targetDeck.name}…" else if (style == "ECHO_DROP") "ECHO BUILD" else "PHRASE IN",
                activeTransitionNote = djMixActivePlan?.djNote,
                commentary = inTrack.djMeta?.djWhy ?: it.commentary,
            )
        }
    }

    private fun completeMixTransition() {
        if (!djMixInProgress) return
        val incomingDeck = djMixTargetDeck
        val outgoingDeck = if (incomingDeck == DjDeckId.A) DjDeckId.B else DjDeckId.A
        val incomingIdx = if (incomingDeck == DjDeckId.A) djDeckATrackIndex else djDeckBTrackIndex

        getDeckPlayer(outgoingDeck)?.let { outP ->
            outP.pause()
            outP.volume = 0f
            outP.playbackParameters = PlaybackParameters.DEFAULT
        }
        getDeckProcessor(outgoingDeck).resetEq()

        getDeckPlayer(incomingDeck)?.let { inP ->
            inP.volume = djMasterVolume
        }
        getDeckProcessor(incomingDeck).resetEq()

        djActiveDeck = incomingDeck
        djMixInProgress = false
        djMixWaitingForIncomingReady = false
        djPendingMixIndex = -1
        djLastMixCompletedWallMs = System.currentTimeMillis()
        djActiveLastPosMs = -1L
        djActiveLastAdvanceWallMs = System.currentTimeMillis()

        val state = _djTelemetry.value
        val currentTrack = state.queue.getOrNull(incomingIdx)
        val afterIdx = findNextPlayableIndex(state.queue, incomingIdx)
        val afterTrack = state.queue.getOrNull(afterIdx)

        _djTelemetry.update {
            it.copy(
                isMixing = false,
                quantizePending = false,
                activeDeck = incomingDeck,
                crossfader = if (incomingDeck == DjDeckId.A) 0f else 1f,
                mixProgress = 0f,
                mixPhaseLabel = null,
                currentIndex = incomingIdx,
                nextTrack = afterTrack,
                masterBpm = currentTrack?.resolvedBpm() ?: it.masterBpm,
                activeTransitionNote = currentTrack?.djMeta?.transitionPlan?.djNote ?: it.activeTransitionNote,
            )
        }
        if (currentTrack != null) {
            syncStandardTelemetryFromDj(currentTrack, state.queue, incomingIdx, state.djSessionId)
        }
        if (afterTrack != null) {
            val cueMs = safeIncomingCueMs(currentTrack?.djMeta?.transitionPlan, afterTrack)
            prepareDjDeck(
                deckId = outgoingDeck,
                track = afterTrack,
                trackIndex = afterIdx,
                cueMs = cueMs,
                volume = 0f,
                autoPlay = false,
            )
        } else {
            if (outgoingDeck == DjDeckId.A) djDeckATrackIndex = -1 else djDeckBTrackIndex = -1
        }
        scheduleUpcomingWaveformAnalysis(startIdx = incomingIdx)
    }

    private fun startDjTicker() {
        if (djTickerJob?.isActive == true) return
        djTickerJob = scope.launch {
            while (isActive && _djTelemetry.value.isActive) {
                tickDjEngine()
                delay(20L)
            }
        }
    }

    private fun tickDjEngine() {
        val state = _djTelemetry.value
        if (!state.isActive) return
        val activePlayer = getDeckPlayer(djActiveDeck) ?: return
        val nowMs = System.currentTimeMillis()

        if (djMixInProgress) {
            val incomingPlayer = getDeckPlayer(djMixTargetDeck)

            // Wait for incoming deck to actually stream live audio BEFORE fading out the active deck!
            if (djMixWaitingForIncomingReady) {
                val incomingReady = incomingPlayer != null &&
                    incomingPlayer.playbackState == Player.STATE_READY &&
                    incomingPlayer.isPlaying
                val waitElapsed = nowMs - djMixWaitStartWallMs
                if (incomingReady) {
                    djMixWaitingForIncomingReady = false
                    djMixStartWallMs = nowMs
                } else if (incomingPlayer == null || incomingPlayer.playbackState == Player.STATE_IDLE || incomingPlayer.playerError != null || waitElapsed > 5_500L) {
                    // Incoming track stalled or failed — keep active deck playing and skip bad track cleanly!
                    handleDeckPlaybackError(djMixTargetDeck, "Incoming deck stalled after ${waitElapsed}ms")
                    syncDjSnapshots()
                    return
                } else {
                    // Keep outgoing deck loud & clean while incoming buffers
                    activePlayer.volume = djMasterVolume
                    incomingPlayer.volume = 0f
                    syncDjSnapshots()
                    return
                }
            }

            val elapsed = (nowMs - djMixStartWallMs).coerceAtLeast(0L)
            val progress = (elapsed.toFloat() / djMixDurationMs.toFloat()).coerceIn(0f, 1f)
            val outProc = getDeckProcessor(djActiveDeck)
            val inProc = getDeckProcessor(djMixTargetDeck)
            val curve = DjTransitionCurve.evaluate(progress, djMixActivePlan)

            activePlayer.volume = curve.outgoingVolume * djMasterVolume
            incomingPlayer?.volume = curve.incomingVolume * djMasterVolume
            outProc.lowGain = curve.outgoingLowGain
            outProc.midGain = curve.outgoingMidGain
            outProc.highGain = curve.outgoingHighGain
            outProc.colorFilter = curve.outgoingColorFilter
            outProc.echoMix = curve.outgoingEchoMix

            inProc.lowGain = curve.incomingLowGain
            inProc.midGain = curve.incomingMidGain
            inProc.highGain = curve.incomingHighGain
            inProc.colorFilter = curve.incomingColorFilter
            inProc.echoMix = curve.incomingEchoMix

            // Smooth dual-deck TEMPO_RAMP interpolation when BPM delta is 6%..12%
            if (abs(djMixOutEndSpeed - djMixOutStartSpeed) > 0.003f || abs(djMixInEndSpeed - djMixInStartSpeed) > 0.003f) {
                val outSpeed = (djMixOutStartSpeed + (djMixOutEndSpeed - djMixOutStartSpeed) * progress).coerceIn(0.92f, 1.08f)
                val inSpeed = (djMixInStartSpeed + (djMixInEndSpeed - djMixInStartSpeed) * progress).coerceIn(0.92f, 1.08f)
                activePlayer.playbackParameters = PlaybackParameters(outSpeed, 1.0f)
                incomingPlayer?.playbackParameters = PlaybackParameters(inSpeed, 1.0f)
            }

            val visualCrossfader = if (djMixTargetDeck == DjDeckId.B) curve.crossfader else (1f - curve.crossfader)
            _djTelemetry.update {
                it.copy(
                    isMixing = true,
                    crossfader = visualCrossfader,
                    mixProgress = progress,
                    mixPhaseLabel = curve.phaseLabel,
                )
            }

            if (progress >= 1.0f || incomingPlayer?.playbackState == Player.STATE_ENDED) {
                completeMixTransition()
            }
        } else {
            // Active-deck stall watchdog: if playWhenReady==true but active deck is stuck IDLE or frozen > 8s, self-heal!
            val curPos = activePlayer.currentPosition.coerceAtLeast(0L)
            if (activePlayer.playWhenReady) {
                if (activePlayer.isPlaying && curPos != djActiveLastPosMs) {
                    djActiveLastPosMs = curPos
                    djActiveLastAdvanceWallMs = nowMs
                } else if (djActiveLastAdvanceWallMs == 0L) {
                    djActiveLastAdvanceWallMs = nowMs
                } else if (activePlayer.playbackState == Player.STATE_IDLE || (nowMs - djActiveLastAdvanceWallMs) > 8_000L) {
                    djActiveLastAdvanceWallMs = nowMs
                    handleDeckPlaybackError(djActiveDeck, "Active deck stalled (state=${activePlayer.playbackState})")
                    syncDjSnapshots()
                    return
                }
            } else {
                djActiveLastAdvanceWallMs = nowMs
            }

            // Momentary Live Dub-Echo + HPF FX burst if user pressed FX pad
            val activeProc = getDeckProcessor(djActiveDeck)
            if (djLiveFxEndWallMs > 0L) {
                val remaining = djLiveFxEndWallMs - nowMs
                if (remaining > 0L) {
                    val t = 1f - (remaining.toFloat() / 2_400f).coerceIn(0f, 1f)
                    val env = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                    val beatMs = (60_000f / state.masterBpm.coerceIn(65f, 190f))
                    activeProc.echoDelayMs = (beatMs * 0.75f).coerceIn(180f, 750f)
                    activeProc.echoFeedback = 0.58f
                    activeProc.echoMix = env * 0.52f
                    activeProc.colorFilter = env * 0.44f
                } else {
                    djLiveFxEndWallMs = 0L
                    activeProc.colorFilter = 0f
                    activeProc.echoMix = 0f
                    _djTelemetry.update { it.copy(mixPhaseLabel = null) }
                }
            }

            // Gradually relax incoming track pitch back to 1.0x after completing a transition
            val sinceMix = nowMs - djLastMixCompletedWallMs
            val currentRatio = activePlayer.playbackParameters.speed
            if (abs(currentRatio - 1.0f) > 0.002f && sinceMix > 500L) {
                val relaxT = ((sinceMix - 500L) / 8_000f).coerceIn(0f, 1f)
                val nextSpeed = currentRatio + (1.0f - currentRatio) * relaxT * 0.14f
                activePlayer.playbackParameters = PlaybackParameters(
                    if (relaxT >= 0.98f) 1.0f else nextSpeed,
                    1.0f,
                )
            }

            // Quantized beat-locked launch if a transition is pending
            if (djPendingMixIndex in state.queue.indices) {
                val bpm = state.masterBpm.coerceIn(65f, 190f)
                val beatMs = (60_000.0 / bpm.toDouble()).coerceAtLeast(280.0)
                val posMs = activePlayer.currentPosition.coerceAtLeast(0L)
                val beatFrac = ((posMs.toDouble() % beatMs) / beatMs).toFloat()
                val beatIdx = ((posMs.toDouble() / beatMs).toInt() % 4) + 1
                val waitMs = nowMs - djPendingMixQueuedWallMs
                val maxWait = if (djPendingMixManual) 620L else 2_200L
                val onBeatWindow = beatFrac < 0.14f || beatFrac > 0.90f
                val readyToFire = if (djPendingMixManual) {
                    (onBeatWindow && waitMs >= 40L) || waitMs >= maxWait
                } else {
                    (beatIdx == 1 && onBeatWindow) || waitMs >= maxWait
                }
                if (readyToFire) {
                    val idxToFire = djPendingMixIndex
                    val wasManual = djPendingMixManual
                    beginMixTransition(djActiveDeck, idxToFire, manualTrigger = wasManual)
                }
            } else if (activePlayer.isPlaying) {
                // Auto-trigger beat-quantized transition relative to REAL ExoPlayer track duration!
                val posMs = activePlayer.currentPosition.coerceAtLeast(0L)
                val durMs = activePlayer.duration.takeIf { it > 0L }
                    ?: (state.queue.getOrNull(state.currentIndex)?.durationSec?.times(1000L) ?: 0L)
                val nextIdx = findNextPlayableIndex(state.queue, state.currentIndex)
                if (nextIdx >= 0 && durMs > 28_000L) {
                    val outTrack = state.queue.getOrNull(state.currentIndex)
                    val fadeMs = (outTrack?.djMeta?.transitionPlan?.fadeMs ?: 14_000L).coerceIn(8_000L, 18_000L)
                    val analyzedOutMs = outTrack?.djMeta?.takeIf { it.analyzed }?.mixOutMs
                        ?.takeIf { it in (durMs - 45_000L)..(durMs - fadeMs - 2_000L) }
                    val desiredStart = analyzedOutMs ?: (durMs - fadeMs - 3_500L)
                    val triggerAtMs = desiredStart.coerceIn(18_000L, (durMs - 12_000L).coerceAtLeast(18_000L))
                    if (posMs >= triggerAtMs) {
                        djPendingMixIndex = nextIdx
                        djPendingMixManual = false
                        djPendingMixQueuedWallMs = nowMs
                        _djTelemetry.update {
                            it.copy(
                                quantizePending = true,
                                mixPhaseLabel = "SYNC DOWNBEAT…",
                            )
                        }
                    }
                }
            }
        }

        syncDjSnapshots()
    }

    private fun syncDjSnapshots() {
        val state = _djTelemetry.value
        if (!state.isActive) return
        val trackA = state.queue.getOrNull(djDeckATrackIndex)
            ?: if (djActiveDeck == DjDeckId.B && !djMixInProgress) state.queue.getOrNull(state.currentIndex + 1) else null
        val trackB = state.queue.getOrNull(djDeckBTrackIndex)
            ?: if (djActiveDeck == DjDeckId.A && !djMixInProgress) state.queue.getOrNull(state.currentIndex + 1) else null
        val snapA = captureDeckSnapshot(DjDeckId.A, trackA)
        val snapB = captureDeckSnapshot(DjDeckId.B, trackB)
        val activeSnap = if (djActiveDeck == DjDeckId.A) snapA else snapB

        val masterBpm = activeSnap.bpm.coerceIn(60f, 195f)
        val beatMs = (60_000.0 / masterBpm.toDouble()).coerceAtLeast(250.0)
        val posDouble = activeSnap.positionMs.toDouble()
        val totalBeats = (posDouble / beatMs).toInt()
        val beatNum = (totalBeats % 4) + 1
        val phraseBar = ((totalBeats / 4) % 8) + 1
        val beatPhase = ((posDouble % beatMs) / beatMs).toFloat().coerceIn(0f, 1f)

        // Blend live audio energies from both decks during active transitions so club lasers react to the full mix!
        val playingAny = snapA.isPlaying || snapB.isPlaying
        val subBass = if (djMixInProgress) maxOf(snapA.subBassEnergy, snapB.subBassEnergy) else activeSnap.subBassEnergy
        val snare = if (djMixInProgress) maxOf(snapA.snareTransient, snapB.snareTransient) else activeSnap.snareTransient
        val hiHat = if (djMixInProgress) maxOf(snapA.hiHatShimmer, snapB.hiHatShimmer) else activeSnap.hiHatShimmer
        val audioKick = if (djMixInProgress) maxOf(snapA.beatPulse, snapB.beatPulse) else activeSnap.beatPulse
        val gridPulse = (1.0f - beatPhase).let { it * it * it }
        val combinedPulse = (audioKick * 0.72f + gridPulse * 0.28f).coerceIn(0f, 1f)

        val mergedSpectrum = if (djMixInProgress && snapA.spectrumBands.size == snapB.spectrumBands.size && snapA.spectrumBands.isNotEmpty()) {
            List(snapA.spectrumBands.size) { i ->
                maxOf(snapA.spectrumBands[i], snapB.spectrumBands[i])
            }
        } else {
            activeSnap.spectrumBands
        }

        _djTelemetry.update {
            it.copy(
                deckA = snapA,
                deckB = snapB,
                masterBpm = masterBpm,
                beatNumber = beatNum,
                phraseBar = phraseBar,
                beatPhase = beatPhase,
                clubLightPulse = if (playingAny) combinedPulse else 0.08f,
                subBassEnergy = if (playingAny) subBass else 0f,
                snareTransient = if (playingAny) snare else 0f,
                hiHatShimmer = if (playingAny) hiHat else 0f,
                spectrumBands = mergedSpectrum,
            )
        }
        val activeTrack = state.queue.getOrNull(state.currentIndex)
        if (activeTrack != null) {
            _telemetry.update {
                it.copy(
                    isActive = true,
                    isPlaying = activeSnap.isPlaying,
                    isBuffering = activeSnap.isBuffering,
                    currentIndex = state.currentIndex,
                    currentTrack = activeTrack,
                    positionMs = activeSnap.positionMs,
                    durationMs = activeSnap.durationMs,
                    source = "eclipse_dj",
                    queueSize = state.queue.size,
                    queue = state.queue,
                    djSessionId = state.djSessionId,
                )
            }
        }
    }

    private fun captureDeckSnapshot(deckId: DjDeckId, track: EclipseTrack?): DjDeckSnapshot {
        val p = getDeckPlayer(deckId)
        val proc = getDeckProcessor(deckId)
        val meter = proc.snapshot()
        val durationMs = p?.duration?.takeIf { it > 0L }
            ?: track?.durationSec?.takeIf { it > 0 }?.times(1000L)
            ?: 0L
        val posMs = p?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val baseBpm = when {
            track?.djMeta?.analyzed == true -> track.resolvedBpm()
            meter.estimatedBpm in 75f..178f -> meter.estimatedBpm
            else -> track?.resolvedBpm() ?: 122f
        }
        val bpm = baseBpm * (p?.playbackParameters?.speed ?: 1f)
        val beatMs = (60_000.0 / bpm.coerceIn(60f, 195f).toDouble()).coerceAtLeast(250.0)
        val phase = ((posMs.toDouble() % beatMs) / beatMs).toFloat().coerceIn(0f, 1f)
        return DjDeckSnapshot(
            deck = deckId,
            track = track,
            isPlaying = p?.isPlaying == true,
            isBuffering = p?.playbackState == Player.STATE_BUFFERING,
            isCued = track != null && p?.isPlaying != true,
            positionMs = posMs,
            durationMs = durationMs,
            bpm = bpm,
            musicalKey = track?.resolvedKey() ?: "8A",
            tempoRatio = p?.playbackParameters?.speed ?: 1f,
            lowGain = proc.lowGain,
            midGain = proc.midGain,
            highGain = proc.highGain,
            colorFilter = proc.colorFilter,
            echoMix = proc.echoMix,
            volume = p?.volume ?: 0f,
            vuLevel = meter.vuLevel,
            peakHold = meter.peakHold,
            subBassEnergy = meter.subBassEnergy,
            bassEnergy = meter.bassEnergy,
            midEnergy = meter.midEnergy,
            highEnergy = meter.highEnergy,
            snareTransient = meter.snareTransient,
            hiHatShimmer = meter.hiHatShimmer,
            beatPhase = phase,
            beatPulse = meter.beatPulse,
            waveform = track?.resolvedWaveform().orEmpty(),
            liveWaveform = meter.liveWaveform,
            spectrumBands = meter.spectrumBands,
        )
    }

    private fun buildInitialDeckSnapshot(
        deckId: DjDeckId,
        track: EclipseTrack?,
        isPlaying: Boolean,
        isCued: Boolean = false,
    ): DjDeckSnapshot = DjDeckSnapshot(
        deck = deckId,
        track = track,
        isPlaying = isPlaying,
        isCued = isCued,
        durationMs = track?.durationSec?.times(1000L) ?: 0L,
        bpm = track?.resolvedBpm() ?: 122f,
        musicalKey = track?.resolvedKey() ?: "8A",
        waveform = track?.resolvedWaveform().orEmpty(),
    )

    private fun scheduleUpcomingWaveformAnalysis(startIdx: Int) {
        djAnalyzeJob?.cancel()
        djAnalyzeJob = scope.launch {
            val snapshotQueue = _djTelemetry.value.queue
            for (idx in startIdx..(startIdx + 2)) {
                val track = snapshotQueue.getOrNull(idx) ?: continue
                if (track.djMeta?.analyzed == true) continue
                val res = eclipseMusicClient.analyzeTrackAudio(track) ?: continue
                if (!res.ok) continue
                _djTelemetry.update { state ->
                    val existing = state.queue.getOrNull(idx) ?: return@update state
                    if (existing.id != track.id) return@update state
                    val mergedMeta = (existing.djMeta ?: EclipseDjTrackMeta()).copy(
                        bpm = res.bpm,
                        musicalKey = res.musicalKey,
                        energy = res.energy,
                        waveform = res.waveform.ifEmpty { existing.resolvedWaveform() },
                        mixInMs = res.mixInMs,
                        mixOutMs = res.mixOutMs,
                        analyzed = res.analyzed,
                    )
                    val updatedTrack = existing.copy(djMeta = mergedMeta)
                    val updatedQueue = state.queue.toMutableList().apply { set(idx, updatedTrack) }
                    // Recompute transition plans adjacent to this newly analyzed track
                    updatedQueue.getOrNull(idx + 1)?.let { nextTr ->
                        val newPlan = DjHarmonicPlanner.buildTransitionPlan(updatedTrack, nextTr, djMixStyle)
                        updatedQueue[idx] = updatedTrack.copy(
                            djMeta = mergedMeta.copy(transitionPlan = newPlan),
                        )
                    }
                    if (idx > 0) {
                        updatedQueue.getOrNull(idx - 1)?.let { prevTr ->
                            val prevPlan = DjHarmonicPlanner.buildTransitionPlan(prevTr, updatedQueue[idx], djMixStyle)
                            updatedQueue[idx - 1] = prevTr.copy(
                                djMeta = (prevTr.djMeta ?: EclipseDjTrackMeta()).copy(transitionPlan = prevPlan),
                            )
                        }
                    }
                    state.copy(
                        queue = updatedQueue,
                        nextTrack = if (state.currentIndex + 1 == idx) updatedQueue[idx] else state.nextTrack,
                        activeTransitionNote = updatedQueue.getOrNull(state.currentIndex)?.djMeta?.transitionPlan?.djNote
                            ?: state.activeTransitionNote,
                    )
                }
            }
        }
    }

    private fun syncStandardTelemetryFromDj(
        current: EclipseTrack,
        queue: List<EclipseTrack>,
        idx: Int,
        djSessionId: String?,
    ) {
        _telemetry.update {
            it.copy(
                isActive = true,
                isPlaying = true,
                isBuffering = false,
                currentIndex = idx,
                currentTrack = current,
                positionMs = 0L,
                durationMs = current.durationSec * 1000L,
                source = "eclipse_dj",
                queueSize = queue.size,
                queue = queue,
                djSessionId = djSessionId,
                error = null,
            )
        }
    }

    private fun stopDjMixInternal(resetTelemetry: Boolean) {
        djTickerJob?.cancel()
        djTickerJob = null
        djAnalyzeJob?.cancel()
        djAnalyzeJob = null
        djStandbyCueJob?.cancel()
        djStandbyCueJob = null
        djRecoverJob?.cancel()
        djRecoverJob = null
        djMixInProgress = false
        djMixWaitingForIncomingReady = false
        djPendingMixIndex = -1
        djLiveFxEndWallMs = 0L
        djActiveLastPosMs = -1L
        djActiveLastAdvanceWallMs = 0L
        djFailedTrackIds.clear()
        djRetriedTrackIds.clear()
        djActiveDeck = DjDeckId.A
        djDeckATrackIndex = -1
        djDeckBTrackIndex = -1
        deckAPlayer?.let {
            it.stop()
            it.clearMediaItems()
            it.playbackParameters = PlaybackParameters.DEFAULT
        }
        deckBPlayer?.let {
            it.stop()
            it.clearMediaItems()
            it.playbackParameters = PlaybackParameters.DEFAULT
        }
        deckAProcessor.resetEq()
        deckBProcessor.resetEq()
        if (resetTelemetry) {
            _djTelemetry.value = DjConsoleTelemetry(
                mixStyle = djMixStyle,
                lightMode = djLightMode,
            )
        }
    }

    private fun getDeckPlayer(deckId: DjDeckId): ExoPlayer? =
        if (deckId == DjDeckId.A) deckAPlayer else deckBPlayer

    private fun getDeckProcessor(deckId: DjDeckId): DjDeckAudioProcessor =
        if (deckId == DjDeckId.A) deckAProcessor else deckBProcessor

    private fun EclipseTrack.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album.takeIf { it.isNotBlank() })
            .apply {
                displayArtUrl().takeIf { it.isNotBlank() }?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(streamUrl)
            .setMediaMetadata(metadata)
            .build()
    }
}
