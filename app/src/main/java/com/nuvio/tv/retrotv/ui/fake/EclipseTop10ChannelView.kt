package com.nuvio.tv.retrotv.ui.fake

import android.media.AudioAttributes
import android.media.MediaPlayer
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlin.math.abs
import kotlin.math.sin

private val MtvPink = Color(0xFFEC4899)
private val MtvCyan = Color(0xFF22D3EE)
private val MtvPurple = Color(0xFFA855F7)
private val MtvGold = Color(0xFFFACC15)

/**
 * CH 05: Eclipse Top 10 Countdown hosted by animated MTV VJs Jax & Zara.
 * Streams Mike's weekly "Hindsight's Hit List | 10 for Mike" playlist with dual-phase
 * broadcast-clock audio (VJ intro MP3 -> full real Eclipse track -> next rank, resuming cleanly).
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
    var eqTick by remember { mutableIntStateOf(0) }
    var clockText by remember { mutableStateOf("") }

    val activeItem = items.getOrNull(activeIdx)
    val playerHolder = remember { arrayOfNulls<MediaPlayer>(1) }

    // Clock & lightweight EQ pulse
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("h:mm:ss a", Locale.US)
        while (true) {
            clockText = fmt.format(Date())
            eqTick = (eqTick + 1) % 60
            val mp = playerHolder[0]
            if (mp != null) {
                playPosMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(playPosMs)
                isAudioPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
            }
            delay(180L)
        }
    }

    // Play active rank's VJ intro MP3 -> seamlessly chain to full real Eclipse track -> next rank!
    LaunchedEffect(show?.weekKey, activeIdx, phase) {
        val item = items.getOrNull(activeIdx) ?: return@LaunchedEffect
        val targetUrl = if (phase == "intro") item.introAudioUrl else item.trackStreamUrl
        if (targetUrl.isBlank()) {
            if (phase == "intro") phase = "track"
            return@LaunchedEffect
        }
        val seekMs = initialSeekMs
        initialSeekMs = 0L

        runCatching { playerHolder[0]?.stop() }
        runCatching { playerHolder[0]?.release() }
        playerHolder[0] = null
        isAudioPlaying = false
        playPosMs = 0L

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
            mp.setDataSource(targetUrl)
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

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0A041A))) {
        AnimatedStudioHostStage(
            host = activeHost,
            isActivelySpeaking = isSpeaking,
            pose = if (!isSpeaking) StudioHostPose.SMILE else StudioHostPose.NEUTRAL,
            vignetteBottomColor = Color(0xF0080316),
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top MTV Neon Countdown Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(MtvPink.copy(alpha = 0.92f), Color(0xE07C3AED), Color(0xCC0891B2))))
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
                    text = "${if (phase == "intro") "🎙️ ${if (activeHost == StudioHostId.ZARA) "VJ ZARA" else "VJ JAX"} LIVE" else "🎵 NOW SPINNING"}  •  $clockText",
                    color = Color(0xFFFEF08A),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }

            // Right Studio Countdown Monitor Wall
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth(0.53f)
                        .fillMaxHeight(0.88f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xE809061A))
                        .border(2.dp, MtvPink.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (activeItem != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Giant Rank Tile
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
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
                                        fontSize = 28.sp
                                    )
                                    Text(
                                        text = activeItem.movement,
                                        color = if (activeItem.rank == 1) Color(0xFF111827) else Color(0xFFFEF08A),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            if (activeItem.artworkUrl.isNotBlank()) {
                                AsyncImage(
                                    model = activeItem.artworkUrl,
                                    contentDescription = activeItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(78.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.5.dp, MtvCyan, RoundedCornerShape(8.dp))
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeItem.badge}  •  WEEK ${show?.weekKey.orEmpty()}",
                                    color = MtvCyan,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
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

                        // Hilarious Made-Up Chart Reason / VJ Commentary Box
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MtvPink.copy(alpha = 0.16f))
                                .border(1.dp, MtvPink.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (phase == "intro") "🎙️ ${activeTurn?.name ?: activeItem.vjName} ON THE MIC:" else "📈 WHY IT CHARTED THIS WEEK:",
                                color = MtvGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (phase == "intro") (activeTurn?.text ?: activeItem.reason) else activeItem.reason,
                                color = Color.White,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Beat-Reactive Neon EQ Visualizer + Rank Strip
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(32.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                for (i in 0 until 20) {
                                    val frac = if (isAudioPlaying) {
                                        (0.22f + 0.76f * abs(sin(eqTick * 0.45 + i * 0.65)).toFloat()).coerceIn(0.15f, 1f)
                                    } else 0.15f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(frac)
                                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                            .background(when (i % 3) { 0 -> MtvPink; 1 -> MtvCyan; else -> MtvPurple })
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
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
                                        Text(
                                            text = "#${it.rank}",
                                            color = Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "TUNING ECLIPSE TOP 10 • LOADING HINDSIGHT'S HIT LIST...",
                                color = MtvCyan,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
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
