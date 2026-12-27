package com.nuvio.tv.retrotv.ui.fake

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.Visualizer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.weather.RetroEclipseTop10Show
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val MtvPink = Color(0xFFEC4899)
private val MtvCyan = Color(0xFF22D3EE)
private val MtvPurple = Color(0xFFA855F7)
private val MtvGold = Color(0xFFFACC15)

/**
 * CH 05: Eclipse Top 10 Countdown hosted by standing edgy MTV VJs Jax & Zara!
 * - Real audio-synced lip-sync during dual-VJ intros (real artist/song facts + hilarious chart reasons)
 * - During song playback ("track" phase):
 *   1) Plays the OFFICIAL MUSIC VIDEO full-screen (muted, synced over your lossless Eclipse audio!)
 *   2) Layers & falls back to a sound-sensitive rotating neon prism + spinning holographic vinyl
 *      visualizer driven by real Android Audio Visualizer FFT bands!
 */
@Composable
fun EclipseTop10ChannelView(
    show: RetroEclipseTop10Show?,
    volume: Float,
    modifier: Modifier = Modifier
) {
    val items = show?.items.orEmpty()
    var activeIdx by remember(show?.weekKey) {
        val idx = items.indexOfFirst { it.rank == (show?.liveRank ?: 10) }.coerceAtLeast(0)
        mutableIntStateOf(idx)
    }
    var phase by remember(show?.weekKey) {
        mutableStateOf(if (show?.livePhase == "track") "track" else "intro")
    }
    var initialSeekMs by remember(show?.weekKey) {
        mutableLongStateOf(show?.liveOffsetMs ?: 0L)
    }
    var playPosMs by remember { mutableLongStateOf(0L) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var mvReady by remember { mutableStateOf(false) }
    var mvFailed by remember { mutableStateOf(false) }
    var clockText by remember { mutableStateOf("") }
    var animTimeSec by remember { mutableFloatStateOf(0f) }

    // 32 real FFT frequency bands (0f..1f) + bass energy pulse for sound-sensitive rotating visuals!
    val fftBands = remember { FloatArray(32) { 0.2f } }
    var bassPulse by remember { mutableFloatStateOf(0.25f) }
    var hasLiveVisualizer by remember { mutableStateOf(false) }

    val activeItem = items.getOrNull(activeIdx)
    val playerHolder = remember { arrayOfNulls<MediaPlayer>(1) }
    val preloadedTrackHolder = remember { arrayOfNulls<MediaPlayer>(1) }
    var preloadedTrackReadyForRank by remember { mutableIntStateOf(-1) }
    var preloadedTrackRank by remember { mutableIntStateOf(-1) }
    val vizHolder = remember { arrayOfNulls<Visualizer>(1) }

    fun releasePreloadedTrack() {
        runCatching { preloadedTrackHolder[0]?.stop() }
        runCatching { preloadedTrackHolder[0]?.release() }
        preloadedTrackHolder[0] = null
        preloadedTrackReadyForRank = -1
        preloadedTrackRank = -1
    }

    fun releaseVisualizer() {
        runCatching { vizHolder[0]?.enabled = false }
        runCatching { vizHolder[0]?.release() }
        vizHolder[0] = null
        hasLiveVisualizer = false
    }

    fun attachVisualizer(audioSessionId: Int) {
        releaseVisualizer()
        if (audioSessionId <= 0) return
        runCatching {
            val viz = Visualizer(audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0].coerceAtLeast(128)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, sr: Int) = Unit
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, sr: Int) {
                            if (fft == null || fft.size < 64) return
                            var bassSum = 0f
                            for (i in 0 until 32) {
                                val r = fft[2 * i].toFloat()
                                val im = fft[2 * i + 1].toFloat()
                                val mag = (hypot(r, im) / 96f).coerceIn(0.05f, 1f)
                                fftBands[i] = fftBands[i] * 0.55f + mag * 0.45f
                                if (i in 1..6) bassSum += fftBands[i]
                            }
                            bassPulse = (bassSum / 6f).coerceIn(0.1f, 1f)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
            vizHolder[0] = viz
            hasLiveVisualizer = true
        }
    }

    // 60fps smooth visual rotation clock + rhythmic FFT fallback if system audio visualizer is restricted
    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                val t = (now - startNs) / 1_000_000_000f
                animTimeSec = t
                if (!hasLiveVisualizer && isAudioPlaying) {
                    val beat = (0.5f + 0.5f * sin(t * 8.2f)).let { it * it }
                    bassPulse = 0.25f + beat * 0.72f
                    for (i in 0 until 32) {
                        val wave = abs(sin(t * (4.2f + (i % 5) * 0.9f) + i * 0.48f))
                        fftBands[i] = (0.16f + wave * 0.55f + beat * 0.28f).coerceIn(0.1f, 1f)
                    }
                }
            }
        }
    }

    // Clock & MediaPlayer position poll
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("h:mm:ss a", Locale.US)
        while (true) {
            clockText = fmt.format(Date())
            val mp = playerHolder[0]
            if (mp != null) {
                playPosMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(playPosMs)
                isAudioPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
            }
            delay(100L)
        }
    }

    // PRELOAD the active rank's lossless Eclipse track silently while VJ Jax & Zara speak (~20s runway!)
    // so the EXACT millisecond they say "Spin it!", the music drops in 0.0 seconds with ZERO silence!
    LaunchedEffect(show?.weekKey, activeIdx, phase) {
        val item = items.getOrNull(activeIdx) ?: return@LaunchedEffect
        if (phase != "intro" || item.trackStreamUrl.isBlank()) return@LaunchedEffect
        if (preloadedTrackRank == item.rank && preloadedTrackHolder[0] != null) return@LaunchedEffect

        releasePreloadedTrack()
        preloadedTrackRank = item.rank
        val preloadMp = MediaPlayer()
        preloadedTrackHolder[0] = preloadMp
        try {
            preloadMp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            preloadMp.setOnPreparedListener { p ->
                if (preloadedTrackHolder[0] === p) {
                    preloadedTrackReadyForRank = item.rank
                } else {
                    runCatching { p.release() }
                }
            }
            preloadMp.setOnErrorListener { p, _, _ ->
                if (preloadedTrackHolder[0] === p) {
                    releasePreloadedTrack()
                }
                true
            }
            preloadMp.setDataSource(com.nuvio.tv.retrotv.cache.RetroAiChannelCache.resolvePlayableAudioSourceFast(item.trackStreamUrl))
            preloadMp.prepareAsync()
        } catch (_: Throwable) {
            releasePreloadedTrack()
        }
    }

    // Play active rank's VJ intro MP3 -> INSTANT handoff to preloaded Eclipse track -> next rank!
    LaunchedEffect(show?.weekKey, activeIdx, phase) {
        val item = items.getOrNull(activeIdx) ?: return@LaunchedEffect
        mvReady = false
        mvFailed = false
        val targetUrl = if (phase == "intro") item.introAudioUrl else item.trackStreamUrl
        if (targetUrl.isBlank()) {
            if (phase == "intro") phase = "track"
            return@LaunchedEffect
        }
        val resolvedTargetSource = com.nuvio.tv.retrotv.cache.RetroAiChannelCache.resolvePlayableAudioSourceFast(targetUrl)
        val seekMs = initialSeekMs
        initialSeekMs = 0L

        releaseVisualizer()
        runCatching { playerHolder[0]?.stop() }
        runCatching { playerHolder[0]?.release() }
        playerHolder[0] = null
        isAudioPlaying = false
        playPosMs = 0L

        // FAST PATH: If track was already preloaded during VJ intro, promote it & hit start() IMMEDIATELY!
        if (phase == "track" && preloadedTrackRank == item.rank && preloadedTrackHolder[0] != null) {
            val readyMp = preloadedTrackHolder[0]!!
            val alreadyPrepared = (preloadedTrackReadyForRank == item.rank)
            preloadedTrackHolder[0] = null
            preloadedTrackReadyForRank = -1
            preloadedTrackRank = -1
            playerHolder[0] = readyMp
            readyMp.setOnCompletionListener {
                if (playerHolder[0] === readyMp && items.isNotEmpty()) {
                    activeIdx = (activeIdx + 1) % items.size
                    phase = "intro"
                }
            }
            readyMp.setOnErrorListener { _, _, _ ->
                if (playerHolder[0] === readyMp && items.isNotEmpty()) {
                    activeIdx = (activeIdx + 1) % items.size
                    phase = "intro"
                }
                true
            }
            val startTrackNow: (MediaPlayer) -> Unit = { player ->
                if (playerHolder[0] === player) {
                    val v = volume.coerceIn(0f, 1f)
                    runCatching { player.setVolume(v, v) }
                    val dur = runCatching { player.duration }.getOrDefault(0)
                    if (seekMs > 1200L && dur > 5000 && seekMs < dur - 2000L) {
                        runCatching { player.seekTo(seekMs.toInt()) }
                    }
                    runCatching { player.start() }
                    isAudioPlaying = true
                    attachVisualizer(runCatching { player.audioSessionId }.getOrDefault(0))
                } else {
                    runCatching { player.release() }
                }
            }
            if (alreadyPrepared) {
                startTrackNow(readyMp)
            } else {
                readyMp.setOnPreparedListener { p -> startTrackNow(p) }
            }
            return@LaunchedEffect
        }

        val mp = MediaPlayer()
        playerHolder[0] = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(if (phase == "intro") AudioAttributes.CONTENT_TYPE_SPEECH else AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setOnPreparedListener { player ->
                if (playerHolder[0] !== player) {
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                val v = volume.coerceIn(0f, 1f)
                runCatching { player.setVolume(v, v) }
                val dur = runCatching { player.duration }.getOrDefault(0)
                if (seekMs > 1200L && dur > 5000 && seekMs < dur - 2000L) {
                    runCatching { player.seekTo(seekMs.toInt()) }
                }
                runCatching { player.start() }
                isAudioPlaying = true
                if (phase == "track") {
                    attachVisualizer(runCatching { player.audioSessionId }.getOrDefault(0))
                }
            }
            mp.setOnCompletionListener {
                if (playerHolder[0] === mp) {
                    if (phase == "intro") {
                        phase = "track"
                    } else if (items.isNotEmpty()) {
                        activeIdx = (activeIdx + 1) % items.size
                        phase = "intro"
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (playerHolder[0] === mp) {
                    if (phase == "intro") {
                        phase = "track"
                    } else if (items.isNotEmpty()) {
                        activeIdx = (activeIdx + 1) % items.size
                        phase = "intro"
                    }
                }
                true
            }
            mp.setDataSource(resolvedTargetSource)
            mp.prepareAsync()
        } catch (_: Throwable) {
            if (phase == "intro") phase = "track"
        }
    }

    LaunchedEffect(volume) {
        val v = volume.coerceIn(0f, 1f)
        runCatching { playerHolder[0]?.setVolume(v, v) }
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseVisualizer()
            releasePreloadedTrack()
            runCatching { playerHolder[0]?.stop() }
            runCatching { playerHolder[0]?.release() }
            playerHolder[0] = null
        }
    }

    val activeTurn = if (phase == "intro" && activeItem != null) {
        activeItem.introTurns.firstOrNull { playPosMs in it.startMs..(it.endMs + 300L) }
            ?: activeItem.introTurns.firstOrNull()
    } else null
    val activeHost = if ((activeTurn?.speaker ?: activeItem?.vjHost) == "zara") StudioHostId.ZARA else StudioHostId.JAX
    val isSpeaking = phase == "intro" && isAudioPlaying && playPosMs > 900L
    val hasMusicVideo = phase == "track" && !mvFailed && !activeItem?.musicVideoStreamUrl.isNullOrBlank()

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF070314))) {
        if (phase == "intro") {
            // Standing Edgy Modern MTV VJs Jax & Zara with millisecond-accurate lip-sync!
            AnimatedStudioHostStage(
                host = activeHost,
                isActivelySpeaking = isSpeaking,
                pose = if (!isSpeaking) StudioHostPose.SMILE else StudioHostPose.NEUTRAL,
                vignetteBottomColor = Color(0xF0080316),
                audioPositionMs = playPosMs,
                getAudioPositionMs = { runCatching { playerHolder[0]?.currentPosition?.toLong() }.getOrNull() },
                lipSyncFrames = activeItem?.lipSyncFrames.orEmpty(),
                lipSyncFps = activeItem?.lipSyncFps ?: 15,
                lipSyncChoreo = activeItem?.lipSyncChoreo.orEmpty(),
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // TRACK PHASE: Sound-Sensitive Rotating Neon Visualizer + Official Music Video full-screen!
            Box(modifier = Modifier.fillMaxSize()) {
                // Layer 1: Full-screen Sound-Sensitive Rotating Prism, Lasers & Spinning Vinyl Stage
                SoundReactiveRotatingStage(
                    animTimeSec = animTimeSec,
                    bassPulse = bassPulse,
                    fftBands = fftBands,
                    artworkUrl = activeItem?.artworkUrl.orEmpty(),
                    rank = activeItem?.rank ?: 10,
                    modifier = Modifier.fillMaxSize()
                )

                // Layer 2: Official Music Video playing full-screen (muted, driven by Eclipse lossless audio!)
                if (hasMusicVideo && activeItem != null) {
                    RetroDirectVideoPlayer(
                        url = activeItem.musicVideoStreamUrl,
                        muted = true,
                        loop = true,
                        onVideoReady = { mvReady = true },
                        onError = { mvFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle neon club vignette & top/bottom framing over the video
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0x88070314),
                                    0.18f to Color.Transparent,
                                    0.72f to Color.Transparent,
                                    1f to Color(0xE8070314)
                                )
                            )
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top MTV Neon Countdown Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(MtvPink.copy(alpha = 0.90f), Color(0xDC7C3AED), Color(0xCC0891B2))))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⚡ CH 05  •  ECLIPSE TOP 10  •  ${show?.playlistName?.uppercase(Locale.US) ?: "HINDSIGHT'S HIT LIST"}",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        phase == "intro" -> "🎙️ ${if (activeHost == StudioHostId.ZARA) "VJ ZARA" else "VJ JAX"} LIVE  •  $clockText"
                        hasMusicVideo && mvReady -> "🎬 OFFICIAL VIDEO + ECLIPSE HI-RES  •  $clockText"
                        else -> "🎵 LIVE VISUALIZER + ECLIPSE HI-RES  •  $clockText"
                    },
                    color = Color(0xFFFEF08A),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.5.sp
                )
            }

            if (phase == "intro") {
                // INTRO PHASE: Right Studio Countdown Monitor Wall (shows Artist Bio + Hilarious Reason!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxWidth(0.54f)
                            .fillMaxHeight(0.89f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xE809061A))
                            .border(2.dp, MtvPink.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (activeItem != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(70.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (activeItem.rank == 1) Brush.linearGradient(listOf(MtvGold, Color(0xFFF97316)))
                                            else Brush.linearGradient(listOf(MtvPink, MtvPurple))
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "#${activeItem.rank}",
                                            color = if (activeItem.rank == 1) Color(0xFF111827) else Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 27.sp
                                        )
                                        Text(
                                            text = activeItem.movement,
                                            color = if (activeItem.rank == 1) Color(0xFF111827) else Color(0xFFFEF08A),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }
                                if (activeItem.artworkUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = activeItem.artworkUrl,
                                        contentDescription = activeItem.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.5.dp, MtvCyan, RoundedCornerShape(8.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val metaTag = listOfNotNull(
                                        activeItem.genre.takeIf { it.isNotBlank() },
                                        activeItem.releaseYear.takeIf { it.isNotBlank() },
                                        activeItem.album.takeIf { it.isNotBlank() }?.take(22)
                                    ).joinToString(" • ").ifBlank { "${activeItem.badge} • WEEK ${show?.weekKey.orEmpty()}" }
                                    Text(
                                        text = metaTag.uppercase(Locale.US),
                                        color = MtvCyan,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeItem.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 19.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeItem.artist,
                                        color = Color(0xFFF9A8D4),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (activeItem.artistBio.isNotBlank()) {
                                Text(
                                    text = "🎧 ${activeItem.artistBio}",
                                    color = Color(0xFFBAE6FD),
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MtvPink.copy(alpha = 0.16f))
                                    .border(1.dp, MtvPink.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "🎙️ ${activeTurn?.name ?: activeItem.vjName} LIVE ON THE MIC:",
                                    color = MtvGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = activeTurn?.text ?: activeItem.reason,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.5.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Countdown Rank Strip
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                items.forEachIndexed { idx, it ->
                                    val isCur = idx == activeIdx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isCur) MtvPink else Color(0x24FFFFFF))
                                            .border(1.dp, if (isCur) MtvGold else Color(0x33FFFFFF), RoundedCornerShape(4.dp))
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("#${it.rank}", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("TUNING ECLIPSE TOP 10...", color = MtvCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // TRACK PHASE: Open Full-Screen Video / Rotating Visualizer w/ Sleek MTV Lower-Third Bug!
                Spacer(Modifier.weight(1f))
                if (activeItem != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xCC09061A))
                                .border(1.5.dp, MtvPink.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.linearGradient(listOf(MtvPink, MtvPurple))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("#${activeItem.rank}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                            }
                            if (activeItem.artworkUrl.isNotBlank()) {
                                AsyncImage(
                                    model = activeItem.artworkUrl,
                                    contentDescription = activeItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                                )
                            }
                            Column {
                                Text(
                                    text = activeItem.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeItem.artist}${if (activeItem.releaseYear.isNotBlank()) "  •  ${activeItem.releaseYear}" else ""}${if (activeItem.genre.isNotBlank()) "  •  ${activeItem.genre}" else ""}",
                                    color = MtvCyan,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        // Live Beat-Reactive Mini Spectrum Bars on Bottom-Right
                        Row(
                            modifier = Modifier
                                .size(width = 160.dp, height = 42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xB809061A))
                                .border(1.dp, MtvCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            for (i in 0 until 16) {
                                val frac = fftBands[(i * 2) % 32].coerceIn(0.12f, 1f)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(frac)
                                        .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                        .background(when (i % 3) { 0 -> MtvPink; 1 -> MtvCyan; else -> MtvGold })
                                )
                            }
                        }
                    }
                }
            }

            // Bottom MTV Countdown Ticker
            val ticker = show?.ticker?.takeIf { it.isNotEmpty() }?.joinToString("   ★   ")
                ?: "ECLIPSE TOP 10 • HINDSIGHT'S HIT LIST | 10 FOR MIKE • HOSTED BY VJ JAX & VJ ZARA"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color(0xFF140726))
                    .border(1.dp, MtvPink),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.fillMaxHeight().background(MtvPink).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("TOP 10", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
                Text(
                    text = "  $ticker   ★   $ticker  ",
                    color = Color(0xFFF5D0FE),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
    }
}

/**
 * Full-screen Sound-Sensitive Rotating Neon Visualizer:
 * Rotating club laser beams, concentric pulsing prism halos, 32-band radial FFT spectrum ring,
 * and a spinning holographic vinyl album disc in the center!
 */
@Composable
private fun SoundReactiveRotatingStage(
    animTimeSec: Float,
    bassPulse: Float,
    fftBands: FloatArray,
    artworkUrl: String,
    rank: Int,
    modifier: Modifier = Modifier
) {
    val hueShift = (animTimeSec * 22f) % 360f
    val c1 = Color.hsv(hueShift, 0.85f, 0.95f)
    val c2 = Color.hsv((hueShift + 120f) % 360f, 0.88f, 0.98f)
    val c3 = Color.hsv((hueShift + 240f) % 360f, 0.82f, 0.95f)

    Box(modifier = modifier.background(Color(0xFF060212)), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.46f
            val minDim = size.minDimension

            // 1. Dynamic Bass-Reactive Ambient Glow
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(c1.copy(alpha = 0.28f + bassPulse * 0.25f), c3.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = minDim * (0.45f + bassPulse * 0.16f)
                ),
                radius = minDim * 0.65f,
                center = Offset(cx, cy)
            )

            // 2. Rotating Sweeping Concert Laser Beams
            rotate(degrees = animTimeSec * 18f, pivot = Offset(cx, cy)) {
                for (b in 0 until 8) {
                    val ang = (b * 45.0) * PI / 180.0
                    val len = size.width * 0.72f
                    val ex = cx + (cos(ang) * len).toFloat()
                    val ey = cy + (sin(ang) * len).toFloat()
                    drawLine(
                        color = (if (b % 2 == 0) c1 else c2).copy(alpha = 0.16f + bassPulse * 0.18f),
                        start = Offset(cx, cy),
                        end = Offset(ex, ey),
                        strokeWidth = 3f + bassPulse * 5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 3. Counter-Rotating Geometric Neon Rings
            val baseR = minDim * (0.24f + bassPulse * 0.04f)
            rotate(degrees = -animTimeSec * 28f, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = c2.copy(alpha = 0.55f),
                    radius = baseR * 1.18f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3.5f)
                )
                drawCircle(
                    color = c1.copy(alpha = 0.40f),
                    radius = baseR * 1.48f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
            }

            // 4. 32-Band Sound-Sensitive Radial Spectrum Halo (rotates gently with the beat!)
            val ringR = minDim * 0.23f
            val rotRad = animTimeSec * 0.35f
            for (i in 0 until 32) {
                val angle = rotRad + (i.toFloat() / 32f) * (2f * PI.toFloat())
                val energy = fftBands[i].coerceIn(0.1f, 1f)
                val barLen = minDim * (0.04f + energy * 0.18f)
                val sx = cx + cos(angle) * ringR
                val sy = cy + sin(angle) * ringR
                val ex = cx + cos(angle) * (ringR + barLen)
                val ey = cy + sin(angle) * (ringR + barLen)
                val col = when (i % 3) { 0 -> c1; 1 -> c2; else -> c3 }
                drawLine(
                    color = col.copy(alpha = 0.88f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 8f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 5. Spinning Holographic Album Art Vinyl Disc at Center!
        val discScale = 1f + bassPulse * 0.09f
        Box(
            modifier = Modifier
                .size(168.dp)
                .graphicsLayer {
                    rotationZ = (animTimeSec * 36f) % 360f
                    scaleX = discScale
                    scaleY = discScale
                }
                .clip(CircleShape)
                .background(Color(0xFF111827))
                .border(4.dp, Brush.sweepGradient(listOf(MtvPink, MtvCyan, MtvGold, MtvPurple, MtvPink)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (artworkUrl.isNotBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = "Spinning Album Art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Text("#$rank", color = MtvGold, fontWeight = FontWeight.Black, fontSize = 44.sp)
            }
            // Classic vinyl center spindle hole
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF060212))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            )
        }
    }
}
