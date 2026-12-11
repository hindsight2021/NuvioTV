package com.nuvio.tv.retrotv.ui.fake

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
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

private val CbcCrimson = Color(0xFFB71C1C)
private val CbcCrimsonDark = Color(0xFF7F0000)
private val CbcObsidian = Color(0xFF0A0E1C)
private val CbcSlate = Color(0xFF141B30)
private val CbcGold = Color(0xFFFFD54F)

/**
 * CH 03: Authentic 1997 CBC Maritimes / KNN Evening News Broadcast.
 * - Custom 1997 CBC-Gem-style vector KNN logo.
 * - Full-bleed live CBC photojournalism imagery behind each story with broadcast gradient scrim.
 * - Readable 18-second story pacing with live progress bar (never rushes past stories!).
 * - Dual-anchor lower-third chyron (Graham MacAllister & Nadine Arsenault) + animated VU meter.
 */
@Composable
fun KnnNewsChannelView(
    news: RetroKnnBroadcast?,
    isHostSpeaking: Boolean,
    modifier: Modifier = Modifier,
    getNarrationPositionMs: () -> Long? = { null }
) {
    val storyDurationSec = 18
    var storyIdx by remember { mutableIntStateOf(0) }
    var storyProgress by remember { mutableFloatStateOf(0f) }
    var vuTick by remember { mutableIntStateOf(0) }
    var clockText by remember { mutableStateOf("") }
    var measuredTurn by remember { mutableStateOf<RetroKnnRundownTurn?>(null) }
    var measuredPositionMs by remember { mutableStateOf<Long?>(null) }

    val latestNews by rememberUpdatedState(news)
    val latestGetNarrationPositionMs by rememberUpdatedState(getNarrationPositionMs)

    val rundown = news?.rundown.orEmpty()
    val narrationRevision = news?.narrationRevision ?: ""
    val newsDateKey = news?.dateKey ?: ""

    // Reset story index when the news date or narration revision changes so a shrinking
    // payload can never leave us pointing past the end of the rundown.
    LaunchedEffect(newsDateKey, narrationRevision) {
        storyIdx = 0
        measuredTurn = null
        measuredPositionMs = null
    }

    LaunchedEffect(newsDateKey, narrationRevision, rundown) {
        val fmt = SimpleDateFormat("EEE MMM d  •  h:mm:ss a", Locale.US)
        var halfSecs = 0
        while (true) {
            clockText = fmt.format(Date())
            vuTick++
            val currentNews = latestNews
            val currentRundown = currentNews?.rundown.orEmpty()
            val posMs = latestGetNarrationPositionMs()
            if (posMs != null && currentRundown.isNotEmpty()) {
                val turn = currentRundown.firstOrNull { posMs >= it.startMs && posMs < it.endMs }

                measuredTurn = turn
                measuredPositionMs = posMs
                if (turn != null) {
                    val idx = turn.storyIndex
                    if (idx in currentNews?.stories.orEmpty().indices) storyIdx = idx
                    val span = (turn.endMs - turn.startMs).coerceAtLeast(1L)
                    storyProgress = ((posMs - turn.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                }
            } else {
                measuredTurn = null
                measuredPositionMs = null
                val stories = currentNews?.stories.orEmpty()
                val cycleTicks = storyDurationSec * 4
                storyProgress = ((halfSecs % cycleTicks).toFloat() / cycleTicks.toFloat()).coerceIn(0f, 1f)
                if (halfSecs > 0 && halfSecs % cycleTicks == 0 && stories.isNotEmpty()) {
                    storyIdx = (storyIdx + 1) % stories.size
                }
            }
            delay(250L)
            halfSecs++
        }
    }

    val stories = news?.stories.orEmpty()
    val safeStoryIdx = if (stories.isEmpty()) 0 else storyIdx % stories.size
    val activeStory = stories.getOrNull(safeStoryIdx)
    val activeTurn = measuredTurn
    val isSlideshow = activeTurn == null
    val activeAnchor = activeTurn?.anchor?.takeIf { it.isNotBlank() }
        ?: "KNN STUDIO A"
    val caption = activeTurn?.text?.takeIf { it.isNotBlank() }
        ?: if (isSlideshow) "SLIDESHOW"
        else news?.hostSegments?.getOrNull(safeStoryIdx % news.hostSegments.size.coerceAtLeast(1))
        ?: "Live from Studio A in Kingsclear — connecting to CBC Maritimes satellite desk..."
    val ticker = news?.tickerItems?.joinToString("   ◆   ")
        ?: "KNN KINGSCLEAR NEWS NETWORK • CBC MARITIMES EVENING EDITION"
    val newsBadge = when {
        news == null -> "OFFLINE"
        !news.live -> "DEMO"
        (System.currentTimeMillis() / 1000L - news.updatedAtSec) <= 300L -> "LIVE"
        else -> "DAILY EDITION"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CbcObsidian)
    ) {
        // -----------------------------------------------------------------
        // TOP 1997 CBC MARITIMES NETWORK HEADER BAR
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(CbcCrimson, CbcCrimsonDark, Color(0xFF1A1F38))))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KnnCbcGemLogo(modifier = Modifier.size(34.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "KNN",
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            fontSize = 18.sp,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "KINGSCLEAR NEWS NETWORK",
                            color = CbcGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "${news?.seasonTheme ?: "CBC Maritimes • Evening Edition"}  •  STUDIO A",
                        color = Color(0xFFE2E8F0),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .background(if (isHostSpeaking) Color(0xFFEF4444) else Color(0xFF1E293B), RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (isHostSpeaking && measuredTurn != null && news?.live == true) "● ON AIR" else "● $newsBadge",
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
                if (!news?.musicTitle.isNullOrBlank()) {
                    Text(
                        text = "♪ ${news?.musicTitle}",
                        color = Color(0xFF93C5FD),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // -----------------------------------------------------------------
        // MAIN BROADCAST STUDIO MONITOR (Full-Bleed Photo + Chyron + Rundown)
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left 68%: Broadcast Studio Photo Monitor + Authentic 1997 Lower-Third Chyron
            Box(
                modifier = Modifier
                    .weight(0.68f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF15224A), Color(0xFF0A1026))))
                    .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(4.dp))
            ) {
                if (activeStory != null && activeStory.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = activeStory.imageUrl,
                        contentDescription = activeStory.headline,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Broadcast gradient scrim so chyron & headline are razor-sharp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x55000000),
                                    Color(0x33000000),
                                    Color(0xDD0A0E1C),
                                    Color(0xF50A0E1C)
                                )
                            )
                        )
                )

                // Top-left live story badge
                if (activeStory != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeStory.badge,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .background(CbcCrimson, RoundedCornerShape(2.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        Text(
                            text = activeStory.category,
                            color = CbcGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .background(Color(0xCC0A0E1C), RoundedCornerShape(2.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Bottom Broadcast Lower-Third Chyron (Headline + Summary + Anchor)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activeStory != null) {
                        Text(
                            text = activeStory.headline,
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            lineHeight = 24.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeStory.summary,
                            color = Color(0xFFE2E8F0),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSlideshow) {
                        Text(
                            text = "SLIDESHOW",
                            color = CbcGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .background(Color(0xCC0A0E1C), RoundedCornerShape(2.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // Story Pacing Progress Bar (18s per story)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color(0xFF1E293B))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(storyProgress)
                                .fillMaxHeight()
                                .background(CbcGold)
                        )
                    }

                    // Live Co-Anchor Chyron Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xE6141B30), RoundedCornerShape(3.dp))
                            .border(1.dp, if (isHostSpeaking) CbcCrimson else Color(0xFF334155), RoundedCornerShape(3.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeAnchor.uppercase()}  •  KNN MARITIMES DESK",
                                color = CbcGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "“$caption”",
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                            repeat(6) { i ->
                                val h = if (isHostSpeaking) (5 + ((vuTick * 3 + i * 7) % 11)).dp else 3.dp
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(h)
                                        .background(if (isHostSpeaking) Color(0xFF39FF14) else Color(0xFF475569))
                                )
                            }
                        }
                    }
                }
            }

            // Right 32%: Tonight's Rundown Sidebar
            Column(
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxHeight()
                    .background(CbcSlate, RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(4.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "EVENING RUNDOWN (${safeStoryIdx + 1}/${stories.size.coerceAtLeast(1)})",
                    color = CbcGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.5.sp
                )
                stories.forEachIndexed { idx, st ->
                    val isCur = idx == safeStoryIdx
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isCur) CbcCrimson else Color(0xFF0E1426), RoundedCornerShape(3.dp))
                            .border(1.dp, if (isCur) CbcGold else Color(0xFF1E293B), RoundedCornerShape(3.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${st.badge} • ${st.anchor.substringBefore(" ").uppercase()}",
                            color = if (isCur) CbcGold else Color(0xFF93C5FD),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = st.headline,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isCur) FontWeight.Black else FontWeight.Medium,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // -----------------------------------------------------------------
        // BOTTOM 1997 CBC BREAKING NEWS CRAWL
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CbcCrimson)
                .border(1.dp, CbcGold)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = " CBC / KNN ",
                color = CbcObsidian,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.5.sp,
                modifier = Modifier
                    .padding(start = 8.dp, end = 8.dp)
                    .background(CbcGold, RoundedCornerShape(2.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
            Text(
                text = ticker,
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

/** Iconic 1997 Canadian Gem-style geometric broadcast emblem for KNN. */
@Composable
private fun KnnCbcGemLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.16f
        // Center gem
        drawCircle(color = Color.White, radius = r * 1.15f, center = Offset(cx, cy))
        // 4 cardinal petals + 4 diagonal petals (classic Canadian broadcast gem!)
        val dist = r * 2.25f
        val angles = listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0)
        angles.forEachIndexed { idx, deg ->
            val rad = Math.toRadians(deg)
            val px = cx + (kotlin.math.cos(rad) * dist).toFloat()
            val py = cy + (kotlin.math.sin(rad) * dist).toFloat()
            drawCircle(
                color = if (idx % 2 == 0) Color(0xFFFFD54F) else Color(0xFFFFFFFF).copy(alpha = 0.85f),
                radius = if (idx % 2 == 0) r * 0.9f else r * 0.65f,
                center = Offset(px, py)
            )
        }
    }
}
