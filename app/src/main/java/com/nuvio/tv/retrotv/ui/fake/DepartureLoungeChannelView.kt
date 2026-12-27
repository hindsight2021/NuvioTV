package com.nuvio.tv.retrotv.ui.fake

import android.media.AudioAttributes
import android.media.MediaPlayer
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.weather.RetroDepartureLoungeShow
import com.nuvio.tv.retrotv.weather.RetroEllaRundownTurn
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LoungeEmerald = Color(0xFF10B981)
private val LoungeGold = Color(0xFFEAB308)
private val LoungeGoldSoft = Color(0xFFFEF08A)
private val LoungeNavy = Color(0xFF061529)

/**
 * CH 06: Departure Lounge with Ella Geeb-Tee 🌈
 * Autonomous 24/7 personalized travel television channel for Mike & Chris's
 * April 28 – May 15, 2027 Rome & Celebrity Ascent Mediterranean adventure.
 *
 * True 2-phase live travel network:
 *   1. ELLA STUDIO SEGMENT (~42s of Ella hosting live maps, countdowns, weather, FX & port tips
 *      with real audio-synced lip-sync!)
 *   2. FULL-SCREEN TRAVEL VIDEO FEATURE (auto-plays curated Rome, Celebrity Ascent, Santorini,
 *      Mykonos, Athens, Malta, food & LGBTQ+ travel videos via native ExoPlayer WITH SOUND,
 *      never repeating back-to-back, then seamlessly returns to Ella!)
 */
@Composable
fun DepartureLoungeChannelView(
    show: RetroDepartureLoungeShow?,
    volume: Float = 0.85f,
    modifier: Modifier = Modifier
) {
    val latestShow by rememberUpdatedState(show)
    val videos = show?.videos.orEmpty()

    var clockText by remember { mutableStateOf("") }
    var phase by remember(show?.dayKey) { mutableStateOf("studio") } // "studio" | "video"
    var videoIdx by remember(show?.dayKey) { mutableIntStateOf(0) }
    var studioResumePosMs by remember(show?.dayKey) { mutableLongStateOf(0L) }
    var playPosMs by remember { mutableLongStateOf(0L) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var activeTurn by remember { mutableStateOf<RetroEllaRundownTurn?>(null) }
    var inJingle by remember { mutableStateOf(false) }

    val playerHolder = remember { arrayOfNulls<MediaPlayer>(1) }

    // Clock & active Ella segment poll
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("EEE MMM d • h:mm:ss a", Locale.US)
        while (true) {
            clockText = fmt.format(Date())
            val mp = playerHolder[0]
            if (phase == "studio" && mp != null) {
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(playPosMs)
                playPosMs = pos
                isAudioPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
                val rd = latestShow?.rundown.orEmpty()
                if (rd.isNotEmpty()) {
                    val found = rd.firstOrNull { pos >= it.startMs && pos < it.endMs }
                    activeTurn = found
                    inJingle = found?.id == "intro_jingle"
                }
            }
            delay(120L)
        }
    }

    // Studio Phase: play Ella's daily broadcast audio for ~42s (2–3 turns), then cut to a real travel video!
    LaunchedEffect(show?.dayKey, show?.audioUrl, phase) {
        if (phase != "studio") {
            runCatching {
                studioResumePosMs = playerHolder[0]?.currentPosition?.toLong() ?: studioResumePosMs
                playerHolder[0]?.stop()
                playerHolder[0]?.release()
            }
            playerHolder[0] = null
            isAudioPlaying = false
            return@LaunchedEffect
        }
        val audioUrl = show?.audioUrl.orEmpty()
        if (audioUrl.isBlank()) return@LaunchedEffect

        runCatching { playerHolder[0]?.stop() }
        runCatching { playerHolder[0]?.release() }
        playerHolder[0] = null
        isAudioPlaying = false

        val mp = MediaPlayer()
        playerHolder[0] = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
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
                val seekTo = if (studioResumePosMs > 2000L && dur > 8000 && studioResumePosMs < dur - 5000L) {
                    studioResumePosMs
                } else 0L
                if (seekTo > 0L) runCatching { player.seekTo(seekTo.toInt()) }
                runCatching { player.start() }
                isAudioPlaying = true
            }
            mp.setOnCompletionListener {
                if (playerHolder[0] === mp) {
                    studioResumePosMs = 0L
                    if (videos.isNotEmpty()) {
                        phase = "video"
                    } else {
                        runCatching { mp.seekTo(0); mp.start() }
                    }
                }
            }
            mp.setDataSource(com.nuvio.tv.retrotv.cache.RetroAiChannelCache.resolvePlayableAudioSourceFast(audioUrl))
            mp.prepareAsync()
        } catch (_: Throwable) {
            if (videos.isNotEmpty()) phase = "video"
        }

        // After ~42 seconds of Ella hosting, seamlessly cut to a full-screen Mediterranean travel video feature!
        if (videos.isNotEmpty()) {
            delay(42_000L)
            if (phase == "studio") {
                studioResumePosMs = runCatching { playerHolder[0]?.currentPosition?.toLong() }.getOrNull() ?: studioResumePosMs
                phase = "video"
            }
        }
    }

    // Video Phase safety timer: return cleanly to Ella after 95 seconds max (or earlier when clip ends!)
    LaunchedEffect(phase, videoIdx) {
        if (phase != "video") return@LaunchedEffect
        delay(95_000L)
        if (phase == "video") {
            if (videos.isNotEmpty()) videoIdx = (videoIdx + 1) % videos.size
            phase = "studio"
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

    val activeVideo = if (videos.isNotEmpty()) videos[videoIdx % videos.size] else null
    val isSpeaking = phase == "studio" && isAudioPlaying && !inJingle && (activeTurn != null || show?.rundown.isNullOrEmpty())
    val spot = show?.spotlight
    val caption = activeTurn?.text ?: "Departure Lounge with Ella Geeb-Tee: Going places, fabulously!"
    val ticker = show?.ticker?.takeIf { it.isNotEmpty() }?.joinToString("   ✦   ")
        ?: "DEPARTURE LOUNGE WITH ELLA GEEB-TEE: GOING PLACES, FABULOUSLY 🌈"

    Box(modifier = modifier.fillMaxSize().background(LoungeNavy)) {
        if (phase == "video" && activeVideo != null && activeVideo.streamUrl.isNotBlank()) {
            // FULL-SCREEN CURATED TRAVEL VIDEO FEATURE (native ExoPlayer WITH SOUND!)
            RetroDirectVideoPlayer(
                url = activeVideo.streamUrl,
                muted = false,
                volume = volume,
                loop = false,
                onEnded = {
                    if (videos.isNotEmpty()) videoIdx = (videoIdx + 1) % videos.size
                    phase = "studio"
                },
                onError = {
                    if (videos.isNotEmpty()) videoIdx = (videoIdx + 1) % videos.size
                    phase = "studio"
                },
                modifier = Modifier.fillMaxSize()
            )

            // Chic Top-Left Feature Bug
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xD8061529))
                    .border(1.5.dp, LoungeGold, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🌈 TRAVEL FEATURE", color = LoungeGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                Text(
                    text = "${activeVideo.category}  •  ${activeVideo.title}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom-Right Countdown & Up-Next Bug
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC064E3B))
                    .border(1.5.dp, LoungeGold, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ROME IN ${show?.daysToDeparture ?: 0}D", color = LoungeGoldSoft, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                Text("•  UP NEXT: ELLA GEEB-TEE", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }

            // Bottom Ticker stays visible
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color(0xE6041022))
                    .border(1.dp, LoungeGold),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.fillMaxHeight().background(LoungeEmerald).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("ELLA 🌈", color = Color(0xFF041022), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
                Text(
                    text = "  $ticker   ✦   $ticker  ",
                    color = LoungeGoldSoft,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        } else {
            // STUDIO PHASE: Full-bleed luxury Santorini Departure Lounge w/ real lip-synced Ella Geeb-Tee!
            AnimatedStudioHostStage(
                host = StudioHostId.ELLA,
                isActivelySpeaking = isSpeaking,
                pose = if (!isSpeaking) StudioHostPose.SMILE else StudioHostPose.NEUTRAL,
                vignetteBottomColor = Color(0xEE051224),
                audioPositionMs = playPosMs,
                getAudioPositionMs = { runCatching { playerHolder[0]?.currentPosition?.toLong() }.getOrNull() },
                lipSyncFrames = show?.lipSyncFrames.orEmpty(),
                lipSyncFps = show?.lipSyncFps ?: 15,
                lipSyncChoreo = show?.lipSyncChoreo.orEmpty(),
                modifier = Modifier.fillMaxSize()
            )

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0xEE064E3B), Color(0xE00F172A), Color(0xDD78350F))))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .background(LoungeGold, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("🌈 CH 06", color = Color(0xFF111827), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        Text(
                            text = "DEPARTURE LOUNGE W/ ELLA GEEB-TEE  •  GOING PLACES, FABULOUSLY",
                            color = LoungeGoldSoft,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = clockText,
                        color = LoungeGoldSoft,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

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
                            .fillMaxHeight(0.88f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xE807162D))
                            .border(2.dp, LoungeGold.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("TO ROME", "${show?.daysToDeparture ?: 0}d", LoungeEmerald),
                                Triple("ASCENT SAIL", "${show?.daysToEmbark ?: 0}d", LoungeGold),
                                Triple("CHECK-IN", "MAR 19", Color(0xFFF472B6)),
                                Triple("EUR → CAD", "$${String.format(Locale.US, "%.2f", show?.eurToCad ?: 1.54)}", Color(0xFF38BDF8))
                            ).forEach { (label, value, col) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0x18FFFFFF))
                                        .border(1.dp, col.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(label, color = Color(0xFFCBD5E1), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                                    Text(value, color = col, fontWeight = FontWeight.Black, fontSize = 15.sp)
                                }
                            }
                        }

                        val medStops = show?.itinerary.orEmpty().filter { it.lon > 5.0 && it.lat < 45.0 && it.kind != "flight" }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF041D37))
                                .border(1.dp, LoungeGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "CELEBRITY ASCENT • RES #6159046 • STATEROOM 3102 (DECK 3)",
                                color = LoungeGoldSoft,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                            Canvas(modifier = Modifier.fillMaxSize().padding(top = 16.dp)) {
                                if (medStops.size >= 2) {
                                    val pts = medStops.map { s ->
                                        val x = ((s.lon - 10.0) / 19.0).toFloat().coerceIn(0.05f, 0.95f) * size.width
                                        val y = (1f - ((s.lat - 34.5) / 10.2).toFloat().coerceIn(0.08f, 0.92f)) * size.height
                                        Offset(x, y)
                                    }
                                    for (i in 0 until pts.lastIndex) {
                                        drawLine(
                                            color = LoungeEmerald,
                                            start = pts[i],
                                            end = pts[i + 1],
                                            strokeWidth = 3.5f,
                                            cap = StrokeCap.Round,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                                        )
                                    }
                                    pts.forEachIndexed { idx, pt ->
                                        val st = medStops[idx]
                                        val isHot = spot != null && st.place.contains(spot.place.substringBefore(" "), ignoreCase = true)
                                        drawCircle(
                                            color = if (isHot) LoungeGold else if (st.mooring == "tender") Color(0xFFF472B6) else Color(0xFF34D399),
                                            radius = if (isHot) 9f else 5.5f,
                                            center = pt
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LoungeEmerald.copy(alpha = 0.14f))
                                .border(1.dp, LoungeEmerald.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${activeTurn?.badge ?: "PORT SPOTLIGHT"}  •  ${activeTurn?.title ?: spot?.place.orEmpty()}",
                                color = LoungeGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (activeTurn?.id) {
                                    "bookings" -> "Celebrity Ascent Res #6159046 • Stateroom 3102 (Oceanview Deck 3) • Best Western Plus Hotel Universo (Rome Termini) • Check Air Canada seats & May 15 return timing."
                                    "queer_guide" -> spot?.lgbtq.orEmpty().ifBlank { "Malta ranks #1 in Europe for LGBTQ+ equality; Rome & Mykonos offer world-class queer heritage & golden-hour photo spots." }
                                    else -> spot?.highlight.orEmpty().ifBlank { "April 28 – May 15, 2027: Rome, Naples, Crete, Mykonos, Ephesus, Santorini, Athens & Malta!" }
                                },
                                color = Color(0xFFF1F5F9),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeVideo != null) {
                                Text(
                                    text = "🎬 UP NEXT VIDEO: ${activeVideo.title}",
                                    color = LoungeGoldSoft,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            show?.weather.orEmpty().take(5).forEach { w ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0x18FFFFFF))
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(w.city, color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("${w.tempC.toInt()}°C", color = LoungeGoldSoft, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                    Box(
                        modifier = Modifier
                            .background(LoungeGold, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ELLA GEEB-TEE  •  ${activeTurn?.badge ?: "DEPARTURE LOUNGE"}",
                            color = Color(0xFF111827),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                            .background(Color(0xEB051326))
                            .border(1.5.dp, LoungeGold, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "“$caption”",
                            color = LoungeGoldSoft,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(Color(0xFF041022))
                        .border(1.dp, LoungeGold),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.fillMaxHeight().background(LoungeEmerald).padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("ELLA 🌈", color = Color(0xFF041022), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    }
                    Text(
                        text = "  $ticker   ✦   $ticker  ",
                        color = LoungeGoldSoft,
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
}
