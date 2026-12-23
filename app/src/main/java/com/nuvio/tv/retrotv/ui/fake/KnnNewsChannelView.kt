package com.nuvio.tv.retrotv.ui.fake

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.nuvio.tv.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.weather.RetroKnnBroadcast
import com.nuvio.tv.retrotv.weather.RetroKnnRundownTurn
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val CbcCrimson = Color(0xFFB71C1C)
private val CbcCrimsonDark = Color(0xFF7F0000)
private val CbcObsidian = Color(0xFF070C18)
private val CbcStudioBlue = Color(0xFF0D1B36)
private val CbcGold = Color(0xFFFFD54F)
private val CbcSilver = Color(0xFFCBD5E1)
private val InkOutline = Color(0xFF0E1117)

/**
 * CH 03: Graphic-Novel Animated CBC Maritimes / KNN Evening News Broadcast.
 *
 * Features a cel-shaded graphic-novel CBC news anchor seated at the Studio A desk with
 * subtle, realistic limited animation (natural lip-sync visemes, periodic eye blinking,
 * gentle editorial head nod, and breathing), paired with an authentic upper-right
 * Over-The-Shoulder (OTS) real photojournalism display box rotating through the Top 5
 * stories of the hour.
 */
@Composable
fun KnnNewsChannelView(
    news: RetroKnnBroadcast?,
    isHostSpeaking: Boolean,
    modifier: Modifier = Modifier,
    getNarrationPositionMs: () -> Long? = { null }
) {
    val context = LocalContext.current
    val storyDurationSec = 16
    var storyIdx by remember { mutableIntStateOf(0) }
    var storyProgress by remember { mutableFloatStateOf(0f) }
    var clockText by remember { mutableStateOf("") }
    var measuredTurn by remember { mutableStateOf<RetroKnnRundownTurn?>(null) }
    var inIntroFanfare by remember { mutableStateOf(false) }
    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var isTtsSpeaking by remember { mutableStateOf(false) }
    var ttsWordPulseAtMs by remember { mutableStateOf(0L) }
    var ttsReady by remember { mutableStateOf(false) }

    val latestNews by rememberUpdatedState(news)
    val latestGetNarrationPositionMs by rememberUpdatedState(getNarrationPositionMs)

    val rundown = news?.rundown.orEmpty()
    val narrationRevision = news?.narrationRevision ?: ""
    val newsDateKey = news?.dateKey ?: ""
    val topStories = remember(news?.stories) {
        news?.stories.orEmpty().take(5)
    }

    // Local Canadian-English TTS fallback so the anchor actually speaks through all Top 5 stories
    // whenever the LAN bridge audio narration isn't active.
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val chosen = engine?.setLanguage(Locale.CANADA)
                if (chosen == TextToSpeech.LANG_MISSING_DATA || chosen == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine?.setLanguage(Locale.US)
                }
                engine?.setSpeechRate(0.96f)
                engine?.setPitch(0.94f)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isTtsSpeaking = true
                        ttsWordPulseAtMs = System.currentTimeMillis()
                    }
                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        ttsWordPulseAtMs = System.currentTimeMillis()
                    }
                    override fun onDone(utteranceId: String?) { isTtsSpeaking = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { isTtsSpeaking = false }
                })
                ttsReady = true
            }
        }
        engine
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
        }
    }

    LaunchedEffect(newsDateKey, narrationRevision) {
        storyIdx = 0
        measuredTurn = null
    }

    // Smooth 30fps studio animation clock for lip-sync, natural blinking & subtle nod
    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                animTimeSec = (now - startNs) / 1_000_000_000f
            }
        }
    }

    // Story rotation & rundown synchronization
    LaunchedEffect(newsDateKey, narrationRevision, rundown) {
        val fmt = SimpleDateFormat("EEE MMM d  •  h:mm:ss a", Locale.US)
        var ticks = 0
        while (true) {
            clockText = fmt.format(Date())
            val currentNews = latestNews
            val currentStories = currentNews?.stories.orEmpty().take(5)
            val currentRundown = currentNews?.rundown.orEmpty()
            val posMs = latestGetNarrationPositionMs()
            if (posMs != null && currentRundown.isNotEmpty()) {
                val firstStart = currentRundown.first().startMs
                inIntroFanfare = posMs < firstStart
                val turn = currentRundown.firstOrNull { posMs >= it.startMs && posMs < it.endMs }
                measuredTurn = turn
                if (turn != null && currentStories.isNotEmpty()) {
                    storyIdx = turn.storyIndex.coerceIn(0, currentStories.lastIndex)
                    val span = (turn.endMs - turn.startMs).coerceAtLeast(1L)
                    storyProgress = ((posMs - turn.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                }
            } else {
                inIntroFanfare = false
                measuredTurn = null
                val cycleTicks = storyDurationSec * 4
                storyProgress = ((ticks % cycleTicks).toFloat() / cycleTicks.toFloat()).coerceIn(0f, 1f)
                if (ticks > 0 && ticks % cycleTicks == 0 && currentStories.isNotEmpty()) {
                    storyIdx = (storyIdx + 1) % currentStories.size
                }
            }
            delay(250L)
            ticks++
        }
    }

    val safeStoryIdx = if (topStories.isEmpty()) 0 else storyIdx % topStories.size
    val activeStory = topStories.getOrNull(safeStoryIdx)
    val hasStudioNarration = !news?.narrationUrl.isNullOrBlank()
    val ttsActivelySpeakingWord = !hasStudioNarration && isTtsSpeaking && (System.currentTimeMillis() - ttsWordPulseAtMs) < 420L
    // NEVER move mouth during the CBC intro fanfare or when audio isn't actively playing!
    val anchorSpeaking = (isHostSpeaking && !inIntroFanfare) || ttsActivelySpeakingWord

    // Immediately silence local TTS if studio broadcast MP3 is available or starts playing (ZERO double-audio!)
    LaunchedEffect(hasStudioNarration, isHostSpeaking) {
        if (hasStudioNarration || isHostSpeaking) {
            runCatching { tts?.stop() }
            isTtsSpeaking = false
        }
    }

    // Offline-ONLY local TTS fallback when NO studio narration MP3 exists
    LaunchedEffect(safeStoryIdx, activeStory?.headline, ttsReady, hasStudioNarration, isHostSpeaking) {
        if (!ttsReady || hasStudioNarration || isHostSpeaking || activeStory == null) return@LaunchedEffect
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when (hour) {
            in 5..11 -> "Good morning."
            in 12..16 -> "Good afternoon."
            else -> "Good evening."
        }
        val periodWord = when (hour) {
            in 5..11 -> "this morning"
            in 12..16 -> "this afternoon"
            else -> "tonight"
        }
        val lead = when (safeStoryIdx) {
            0 -> "$greeting Here is our top story this hour."
            1 -> "Next in our top five stories."
            2 -> "Also making headlines $periodWord."
            3 -> "Turning now to our fourth story."
            else -> "And rounding out our top five stories this hour."
        }
        val spoken = "$lead ${activeStory.headline}. ${activeStory.summary.take(220)}"
        runCatching {
            tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "knn_story_$safeStoryIdx")
        }
    }

    val activeAnchorName = measuredTurn?.anchor?.takeIf { it.isNotBlank() }
        ?: activeStory?.anchor?.takeIf { it.isNotBlank() }
        ?: news?.hostName?.takeIf { it.isNotBlank() }
        ?: "GRAHAM MACALLISTER"
    val ticker = news?.tickerItems?.takeIf { it.isNotEmpty() }?.joinToString("   ◆   ")
        ?: topStories.joinToString("   ◆   ") { "${it.category}: ${it.headline}" }
            .ifBlank { "KNN KINGSCLEAR NEWS NETWORK • CBC MARITIMES EVENING EDITION" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CbcObsidian)
    ) {
        // 1. TOP CBC / KNN BROADCAST NETWORK BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(CbcCrimson, CbcCrimsonDark, Color(0xFF101C36))))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KnnCbcGemLogo(modifier = Modifier.size(30.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "KNN",
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            fontSize = 17.sp,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "THE NATIONAL • MARITIMES DESK",
                            color = CbcGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        text = "TOP ${topStories.size.coerceAtLeast(1)} STORIES OF THE HOUR  •  STUDIO A",
                        color = Color(0xFFE2E8F0),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .background(if (anchorSpeaking) Color(0xFFDC2626) else Color(0xFF1E293B), RoundedCornerShape(3.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (anchorSpeaking) "● ON AIR" else "● LIVE DESK",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.5.sp
                    )
                }
                Text(
                    text = clockText,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        // 2. MAIN TV STUDIO FRAME: Graphic-Novel CBC Anchor + Upper-Right OTS News Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Layer A: Prestige Painterly CBC Studio Anchor Portraits (Graham <-> Nadine smooth camera switch!)
            val isFemaleAnchor = activeAnchorName.contains("Nadine", ignoreCase = true) ||
                measuredTurn?.anchor?.contains("Nadine", ignoreCase = true) == true
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = isFemaleAnchor,
                    transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(320)) },
                    label = "cbcAnchorCameraCut",
                    modifier = Modifier.fillMaxSize()
                ) { female ->
                    Image(
                        painter = painterResource(if (female) R.drawable.knn_anchor_nadine else R.drawable.knn_anchor_graham),
                        contentDescription = if (female) "Nadine Arsenault" else "Graham MacAllister",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Precision speech-gated mouth overlay strictly locked to active voice (invisible during intro/pauses!)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (anchorSpeaking) {
                        val phraseGate = sin(animTimeSec * 2.6f) > -0.42f
                        if (phraseGate) {
                            val wave = abs(sin(animTimeSec * 12.5f) * 0.65f + sin(animTimeSec * 6.9f) * 0.35f)
                            if (wave > 0.14f) {
                                val mx = size.width * (if (isFemaleAnchor) 0.354f else 0.322f)
                                val my = size.height * (if (isFemaleAnchor) 0.328f else 0.344f)
                                val mw = size.width * (0.022f + wave * 0.008f)
                                val mh = size.height * (0.005f + wave * 0.015f)
                                drawOval(
                                    color = Color(0xD94A1018),
                                    topLeft = Offset(mx - mw / 2f, my - mh / 2f),
                                    size = Size(mw, mh)
                                )
                                if (wave > 0.42f) {
                                    drawRoundRect(
                                        color = Color(0xDDF8FAFC),
                                        topLeft = Offset(mx - mw * 0.34f, my - mh * 0.42f),
                                        size = Size(mw * 0.68f, mh * 0.30f),
                                        cornerRadius = CornerRadius(2f, 2f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Layer B: Authentic Upper-Right Over-The-Shoulder (OTS) Real News Display Box
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 16.dp)
                    .fillMaxWidth(0.45f)
                    .fillMaxHeight(0.56f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF091124))
                    .border(2.dp, CbcSilver.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            ) {
                AnimatedContent(
                    targetState = activeStory,
                    transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(300)) },
                    label = "otsStoryBox",
                    modifier = Modifier.fillMaxSize()
                ) { story ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (story != null && story.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = story.imageUrl,
                                contentDescription = story.headline,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // Crisp broadcast graphic fallback if story has no image
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF142850), Color(0xFF27496D), Color(0xFF0C1830))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                KnnCbcGemLogo(modifier = Modifier.size(64.dp))
                            }
                        }

                        // Subtle vignette for OTS text legibility
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x55000000), Color.Transparent, Color(0xE6050914))
                                    )
                                )
                        )

                        // OTS Top-Left Category + Story # Pill
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(CbcCrimson, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = story?.category?.uppercase(Locale.US) ?: "BREAKING",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(Color(0xCC0A0E1C), RoundedCornerShape(3.dp))
                                    .border(1.dp, CbcGold.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "STORY ${safeStoryIdx + 1} / ${topStories.size.coerceAtLeast(1)}",
                                    color = CbcGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp
                                )
                            }
                        }

                        // OTS Bottom Headline Plate
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Color(0xCC070D1C))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = story?.headline ?: "Connecting to CBC Maritimes Desk...",
                                color = Color.White,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Layer C: Authentic CBC Lower-Third Chyron (Headline + Summary + Top 5 Progress Dots)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Anchor Nameplate
                    Row(
                        modifier = Modifier
                            .background(CbcCrimson, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = activeAnchorName.uppercase(Locale.US),
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = "• CBC / KNN DESK",
                            color = CbcGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        )
                    }

                    // Top 5 Story Segment Indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 3.dp)
                    ) {
                        for (i in 0 until topStories.size.coerceAtLeast(1)) {
                            Box(
                                modifier = Modifier
                                    .width(if (i == safeStoryIdx) 22.dp else 10.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (i == safeStoryIdx) CbcGold else Color(0x55FFFFFF))
                            )
                        }
                    }
                }

                // Main Lower-Third Banner
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .background(Color(0xEB0A1226))
                        .border(1.5.dp, CbcCrimson, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = activeStory?.headline ?: "Standing by for Top 5 Stories of the Hour",
                        color = Color.White,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = activeStory?.summary ?: "Live newsroom feed from Fredericton and CBC National.",
                        color = Color(0xFFCBD5E1),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.5.sp,
                        lineHeight = 14.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(5.dp))
                    // Story progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color(0x33FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(storyProgress)
                                .fillMaxHeight()
                                .background(CbcGold)
                        )
                    }
                }
            }
        }

        // 3. BOTTOM CBC NEWS WIRE TICKER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(CbcCrimsonDark)
                .border(1.dp, CbcCrimson),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(CbcGold)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CBC WIRE",
                    color = Color(0xFF111827),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
            Text(
                text = "  $ticker   ◆   $ticker  ",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .basicMarquee(iterations = Int.MAX_VALUE)
            )
        }
    }
}

/**
 * Graphic-novel cel-shaded CBC news anchor seated in Studio A.
 *
 * Uses natural human proportions, crisp ink outlines, tailored charcoal blazer, white shirt,
 * CBC-crimson silk tie, lapel mic, silver-templed hair, and restrained broadcast animations:
 * - Natural lip-sync visemes when speaking
 * - Realistic 4.2-second eye blink cadence
 * - Subtle ±1.4° editorial head nod and chest breathing
 * - Brief downward glance at desk script on story transitions
 */
@Composable
private fun GraphicNovelCbcStudioCanvas(
    timeSec: Float,
    isSpeaking: Boolean,
    storyTransitioning: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Newsroom Studio Background (deep CBC slate-blue with architectural glass columns)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A142B), Color(0xFF122347), Color(0xFF080F20))
            )
        )
        // Subtle glowing vertical studio light pillars
        for (i in 0..6) {
            val px = w * (0.06f + i * 0.15f)
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x0038BDF8), Color(0x2238BDF8), Color(0x0038BDF8))
                ),
                topLeft = Offset(px, h * 0.05f),
                size = Size(w * 0.018f, h * 0.65f)
            )
        }
        // Subtle CBC crimson horizon accent band behind anchor
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color(0x55B71C1C), Color(0x22EF4444), Color(0x00000000))
            ),
            topLeft = Offset(0f, h * 0.56f),
            size = Size(w * 0.7f, h * 0.025f)
        )
        // Out-of-focus newsroom monitor glow blocks in background left
        drawRoundRect(
            color = Color(0x261E3A8A),
            topLeft = Offset(w * 0.03f, h * 0.14f),
            size = Size(w * 0.14f, h * 0.16f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = Color(0x220EA5E9),
            topLeft = Offset(w * 0.04f, h * 0.34f),
            size = Size(w * 0.11f, h * 0.12f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // 2. Anchor Placement (Left-Center 32% X, seated cleanly behind studio desk)
        val anchorX = w * 0.31f
        val deskTopY = h * 0.72f
        val breatheY = sin(timeSec * 1.4f) * (h * 0.004f)
        val nodDeg = if (isSpeaking) sin(timeSec * 2.2f) * 1.4f else sin(timeSec * 0.7f) * 0.5f
        val glanceDownY = if (storyTransitioning) h * 0.014f else 0f

        val headR = minOf(w, h) * 0.115f
        val headCx = anchorX
        val headCy = h * 0.33f + breatheY + glanceDownY
        val shoulderY = headCy + headR * 1.38f

        // --- TORSO & TAILORED CHARCOAL BLAZER ---
        val blazerPath = Path().apply {
            moveTo(anchorX - headR * 2.25f, deskTopY + h * 0.04f)
            quadraticTo(anchorX - headR * 2.15f, shoulderY + headR * 0.15f, anchorX - headR * 1.55f, shoulderY)
            lineTo(anchorX - headR * 0.48f, shoulderY - headR * 0.14f)
            lineTo(anchorX + headR * 0.48f, shoulderY - headR * 0.14f)
            lineTo(anchorX + headR * 1.55f, shoulderY)
            quadraticTo(anchorX + headR * 2.15f, shoulderY + headR * 0.15f, anchorX + headR * 2.25f, deskTopY + h * 0.04f)
            close()
        }
        drawPath(
            path = blazerPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1F2937), Color(0xFF111827)),
                start = Offset(anchorX - headR * 2f, shoulderY),
                end = Offset(anchorX + headR * 2f, deskTopY)
            )
        )
        drawPath(path = blazerPath, color = InkOutline, style = Stroke(width = 4f))

        // Cel-shaded shoulder rim highlight (graphic novel key light from upper-left)
        drawLine(
            color = Color(0x5593C5FD),
            start = Offset(anchorX - headR * 1.55f, shoulderY + 3f),
            end = Offset(anchorX - headR * 0.6f, shoulderY - headR * 0.10f),
            strokeWidth = 3.5f,
            cap = StrokeCap.Round
        )

        // Crisp White Dress Shirt V-Front
        val shirtPath = Path().apply {
            moveTo(anchorX - headR * 0.50f, shoulderY - headR * 0.12f)
            lineTo(anchorX, shoulderY + headR * 1.48f)
            lineTo(anchorX + headR * 0.50f, shoulderY - headR * 0.12f)
            close()
        }
        drawPath(shirtPath, Color(0xFFF8FAFC))
        drawPath(shirtPath, InkOutline, style = Stroke(2.8f))

        // CBC Crimson Silk Tie
        val tieKnotPath = Path().apply {
            moveTo(anchorX - headR * 0.16f, shoulderY - headR * 0.02f)
            lineTo(anchorX + headR * 0.16f, shoulderY - headR * 0.02f)
            lineTo(anchorX + headR * 0.10f, shoulderY + headR * 0.24f)
            lineTo(anchorX - headR * 0.10f, shoulderY + headR * 0.24f)
            close()
        }
        val tieBladePath = Path().apply {
            moveTo(anchorX - headR * 0.10f, shoulderY + headR * 0.24f)
            lineTo(anchorX + headR * 0.10f, shoulderY + headR * 0.24f)
            lineTo(anchorX + headR * 0.20f, shoulderY + headR * 1.38f)
            lineTo(anchorX, shoulderY + headR * 1.55f)
            lineTo(anchorX - headR * 0.20f, shoulderY + headR * 1.38f)
            close()
        }
        drawPath(tieBladePath, CbcCrimson)
        drawPath(tieBladePath, InkOutline, style = Stroke(2.5f))
        drawPath(tieKnotPath, Color(0xFFD32F2F))
        drawPath(tieKnotPath, InkOutline, style = Stroke(2.5f))

        // Suit Lapels (inked graphic novel V-notches)
        val leftLapel = Path().apply {
            moveTo(anchorX - headR * 0.52f, shoulderY - headR * 0.13f)
            lineTo(anchorX - headR * 0.88f, shoulderY + headR * 0.55f)
            lineTo(anchorX - headR * 0.62f, shoulderY + headR * 0.68f)
            lineTo(anchorX, shoulderY + headR * 1.50f)
            close()
        }
        val rightLapel = Path().apply {
            moveTo(anchorX + headR * 0.52f, shoulderY - headR * 0.13f)
            lineTo(anchorX + headR * 0.88f, shoulderY + headR * 0.55f)
            lineTo(anchorX + headR * 0.62f, shoulderY + headR * 0.68f)
            lineTo(anchorX, shoulderY + headR * 1.50f)
            close()
        }
        drawPath(leftLapel, Color(0xFF263244))
        drawPath(leftLapel, InkOutline, style = Stroke(3f))
        drawPath(rightLapel, Color(0xFF1A2233))
        drawPath(rightLapel, InkOutline, style = Stroke(3f))

        // Tiny Broadcast Lapel Mic Clip
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(anchorX - headR * 0.55f, shoulderY + headR * 0.80f),
            size = Size(headR * 0.14f, headR * 0.22f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawCircle(
            color = Color(0xFF94A3B8),
            radius = headR * 0.04f,
            center = Offset(anchorX - headR * 0.48f, shoulderY + headR * 0.83f)
        )

        // --- NECK & COLLAR SHADOW ---
        drawRoundRect(
            color = Color(0xFFE0B496),
            topLeft = Offset(anchorX - headR * 0.34f, headCy + headR * 0.72f),
            size = Size(headR * 0.68f, headR * 0.68f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        // Graphic-novel chin shadow on neck
        drawOval(
            color = Color(0x557C4A2D),
            topLeft = Offset(anchorX - headR * 0.34f, headCy + headR * 0.76f),
            size = Size(headR * 0.68f, headR * 0.30f)
        )

        // --- HEAD (with subtle editorial nod rotation) ---
        rotate(degrees = nodDeg, pivot = Offset(headCx, headCy + headR * 0.9f)) {
            // Ears
            drawOval(
                color = Color(0xFFE2B495),
                topLeft = Offset(headCx - headR * 0.98f, headCy - headR * 0.14f),
                size = Size(headR * 0.26f, headR * 0.44f)
            )
            drawOval(
                color = InkOutline,
                topLeft = Offset(headCx - headR * 0.98f, headCy - headR * 0.14f),
                size = Size(headR * 0.26f, headR * 0.44f),
                style = Stroke(2.8f)
            )
            drawOval(
                color = Color(0xFFD9A685),
                topLeft = Offset(headCx + headR * 0.72f, headCy - headR * 0.14f),
                size = Size(headR * 0.26f, headR * 0.44f)
            )
            drawOval(
                color = InkOutline,
                topLeft = Offset(headCx + headR * 0.72f, headCy - headR * 0.14f),
                size = Size(headR * 0.26f, headR * 0.44f),
                style = Stroke(2.8f)
            )

            // Sculpted Graphic-Novel Jawline & Face
            val facePath = Path().apply {
                moveTo(headCx - headR * 0.82f, headCy - headR * 0.35f)
                quadraticTo(headCx - headR * 0.84f, headCy + headR * 0.45f, headCx - headR * 0.46f, headCy + headR * 0.86f)
                quadraticTo(headCx, headCy + headR * 1.06f, headCx + headR * 0.46f, headCy + headR * 0.86f)
                quadraticTo(headCx + headR * 0.84f, headCy + headR * 0.45f, headCx + headR * 0.82f, headCy - headR * 0.35f)
                quadraticTo(headCx + headR * 0.78f, headCy - headR * 1.05f, headCx, headCy - headR * 1.05f)
                quadraticTo(headCx - headR * 0.78f, headCy - headR * 1.05f, headCx - headR * 0.82f, headCy - headR * 0.35f)
                close()
            }
            drawPath(
                path = facePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFF3CBB0), Color(0xFFE8B99B), Color(0xFFD6A080)),
                    startX = headCx - headR,
                    endX = headCx + headR
                )
            )
            drawPath(facePath, InkOutline, style = Stroke(3.6f))

            // Classic Silver-Templed CBC Anchor Hair (graphic novel cel-shaded)
            val hairPath = Path().apply {
                moveTo(headCx - headR * 0.85f, headCy - headR * 0.18f)
                quadraticTo(headCx - headR * 0.94f, headCy - headR * 0.92f, headCx - headR * 0.25f, headCy - headR * 1.12f)
                quadraticTo(headCx + headR * 0.55f, headCy - headR * 1.18f, headCx + headR * 0.88f, headCy - headR * 0.62f)
                quadraticTo(headCx + headR * 0.92f, headCy - headR * 0.28f, headCx + headR * 0.82f, headCy - headR * 0.16f)
                quadraticTo(headCx + headR * 0.62f, headCy - headR * 0.64f, headCx + headR * 0.12f, headCy - headR * 0.68f)
                quadraticTo(headCx - headR * 0.48f, headCy - headR * 0.72f, headCx - headR * 0.76f, headCy - headR * 0.24f)
                close()
            }
            drawPath(hairPath, Color(0xFF334155))
            drawPath(hairPath, InkOutline, style = Stroke(3.2f))
            // Distinguished silver temple streaks
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(headCx - headR * 0.80f, headCy - headR * 0.22f),
                end = Offset(headCx - headR * 0.72f, headCy - headR * 0.54f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(headCx + headR * 0.80f, headCy - headR * 0.22f),
                end = Offset(headCx + headR * 0.72f, headCy - headR * 0.52f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )

            // Eyebrows (expressive slight lift when speaking)
            val browLift = if (isSpeaking) sin(timeSec * 3.1f).coerceAtLeast(0f) * (headR * 0.05f) else 0f
            val browY = headCy - headR * 0.25f - browLift
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(headCx - headR * 0.52f, browY + 2f),
                end = Offset(headCx - headR * 0.16f, browY - 2f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(headCx + headR * 0.16f, browY - 2f),
                end = Offset(headCx + headR * 0.52f, browY + 2f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )

            // Eyes with natural ~4.2s blink cadence
            val blinkCycle = timeSec % 4.2f
            val isBlinking = blinkCycle > 4.04f
            val eyeY = headCy - headR * 0.07f
            val leftEyeX = headCx - headR * 0.34f
            val rightEyeX = headCx + headR * 0.34f

            if (isBlinking) {
                drawLine(InkOutline, Offset(leftEyeX - headR * 0.14f, eyeY), Offset(leftEyeX + headR * 0.14f, eyeY), 3.2f, StrokeCap.Round)
                drawLine(InkOutline, Offset(rightEyeX - headR * 0.14f, eyeY), Offset(rightEyeX + headR * 0.14f, eyeY), 3.2f, StrokeCap.Round)
            } else {
                listOf(leftEyeX, rightEyeX).forEach { ex ->
                    drawOval(
                        color = Color.White,
                        topLeft = Offset(ex - headR * 0.15f, eyeY - headR * 0.08f),
                        size = Size(headR * 0.30f, headR * 0.16f)
                    )
                    drawCircle(Color(0xFF1E3A5F), radius = headR * 0.065f, center = Offset(ex, eyeY))
                    drawCircle(InkOutline, radius = headR * 0.035f, center = Offset(ex, eyeY))
                    drawCircle(Color.White, radius = headR * 0.018f, center = Offset(ex - headR * 0.02f, eyeY - headR * 0.02f))
                    // Upper eyelid graphic-novel ink line
                    drawLine(InkOutline, Offset(ex - headR * 0.16f, eyeY - headR * 0.07f), Offset(ex + headR * 0.16f, eyeY - headR * 0.07f), 2.8f, StrokeCap.Round)
                }
            }

            // Graphic-Novel Nose Bridge & Shadow
            val nosePath = Path().apply {
                moveTo(headCx, headCy - headR * 0.06f)
                lineTo(headCx - headR * 0.06f, headCy + headR * 0.25f)
                lineTo(headCx + headR * 0.08f, headCy + headR * 0.27f)
            }
            drawPath(nosePath, Color(0xFF7C4A2D), style = Stroke(2.6f, cap = StrokeCap.Round))

            // Speech-synchronized Lip-Sync Mouth (closes cleanly on pauses, synced to TTS word cadence)
            val mouthY = headCy + headR * 0.54f
            val wordGate = if (isSpeaking) {
                // Natural speech phrase/pause cadence so mouth closes between sentences & breaths
                val phraseGate = sin(timeSec * 2.4f) > -0.45f
                if (phraseGate) 1f else 0.08f
            } else 0f
            val mouthOpen = if (isSpeaking && wordGate > 0.1f) {
                val wave = abs(sin(timeSec * 12.2f) * 0.62f + sin(timeSec * 6.8f) * 0.38f) * wordGate
                (wave * headR * 0.17f).coerceIn(0f, headR * 0.17f)
            } else {
                0f
            }
            val mouthHalfW = if (isSpeaking) {
                headR * (0.22f + 0.06f * sin(timeSec * 9.2f))
            } else {
                headR * 0.24f
            }

            if (mouthOpen > headR * 0.04f) {
                drawOval(
                    color = Color(0xFF450A0A),
                    topLeft = Offset(headCx - mouthHalfW, mouthY - mouthOpen * 0.45f),
                    size = Size(mouthHalfW * 2f, mouthOpen * 1.25f)
                )
                // Upper teeth hint
                drawRect(
                    color = Color(0xFFF8FAFC),
                    topLeft = Offset(headCx - mouthHalfW * 0.65f, mouthY - mouthOpen * 0.35f),
                    size = Size(mouthHalfW * 1.3f, mouthOpen * 0.32f)
                )
                drawOval(
                    color = InkOutline,
                    topLeft = Offset(headCx - mouthHalfW, mouthY - mouthOpen * 0.45f),
                    size = Size(mouthHalfW * 2f, mouthOpen * 1.25f),
                    style = Stroke(2.6f)
                )
            } else {
                // Composed neutral broadcast smile
                val smile = Path().apply {
                    moveTo(headCx - mouthHalfW, mouthY)
                    quadraticTo(headCx, mouthY + headR * 0.06f, headCx + mouthHalfW, mouthY)
                }
                drawPath(smile, Color(0xFF5C2C20), style = Stroke(3.2f, cap = StrokeCap.Round))
            }
        }

        // 3. Glossy CBC Studio News Desk in Foreground
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1E293B), Color(0xFF0F172A))
            ),
            topLeft = Offset(0f, deskTopY),
            size = Size(w, h - deskTopY)
        )
        // Glass desk rim highlight + CBC crimson trim
        drawLine(Color(0x8838BDF8), Offset(0f, deskTopY), Offset(w, deskTopY), 3f)
        drawLine(CbcCrimson, Offset(0f, deskTopY + 4f), Offset(w, deskTopY + 4f), 2.5f)
        // Script papers on desk
        drawRoundRect(
            color = Color(0xFFE2E8F0),
            topLeft = Offset(anchorX - headR * 0.9f, deskTopY + 10f),
            size = Size(headR * 1.4f, headR * 0.38f),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

@Composable
private fun KnnCbcGemLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.16f
        val d = minOf(w, h) * 0.29f
        drawCircle(Color.White, radius = r * 1.1f, center = Offset(cx, cy))
        drawCircle(CbcGold, radius = r * 0.85f, center = Offset(cx, cy - d))
        drawCircle(CbcGold, radius = r * 0.85f, center = Offset(cx, cy + d))
        drawCircle(CbcGold, radius = r * 0.85f, center = Offset(cx - d, cy))
        drawCircle(CbcGold, radius = r * 0.85f, center = Offset(cx + d, cy))
        val diag = d * 0.72f
        drawCircle(Color(0xFFFF8A65), radius = r * 0.65f, center = Offset(cx - diag, cy - diag))
        drawCircle(Color(0xFFFF8A65), radius = r * 0.65f, center = Offset(cx + diag, cy - diag))
        drawCircle(Color(0xFFFF8A65), radius = r * 0.65f, center = Offset(cx - diag, cy + diag))
        drawCircle(Color(0xFFFF8A65), radius = r * 0.65f, center = Offset(cx + diag, cy + diag))
    }
}
