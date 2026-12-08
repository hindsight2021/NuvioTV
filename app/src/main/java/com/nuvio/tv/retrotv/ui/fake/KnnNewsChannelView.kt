package com.nuvio.tv.retrotv.ui.fake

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.weather.RetroKnnBroadcast
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val KnnNavyTop = Color(0xFF0A1236)
private val KnnNavyBot = Color(0xFF04081A)
private val KnnCrimson = Color(0xFFC62828)
private val KnnGold = Color(0xFFFFD54F)

@Composable
fun KnnNewsChannelView(
    news: RetroKnnBroadcast?,
    isHostSpeaking: Boolean,
    modifier: Modifier = Modifier
) {
    var storyIdx by remember { mutableIntStateOf(0) }
    var segIdx by remember { mutableIntStateOf(0) }
    var vuTick by remember { mutableIntStateOf(0) }
    var clockText by remember { mutableStateOf("") }

    LaunchedEffect(news?.dateKey) {
        val fmt = SimpleDateFormat("EEE MMM d  •  h:mm:ss a", Locale.US)
        var secs = 0
        while (true) {
            clockText = fmt.format(Date())
            vuTick++
            if (secs > 0 && secs % 8 == 0) {
                val stories = news?.stories.orEmpty()
                if (stories.isNotEmpty()) storyIdx = (storyIdx + 1) % stories.size
                val segs = news?.hostSegments.orEmpty()
                if (segs.isNotEmpty()) segIdx = (segIdx + 1) % segs.size
            }
            delay(500L)
            secs++
        }
    }

    val stories = news?.stories.orEmpty()
    val activeStory = stories.getOrNull(storyIdx % stories.size.coerceAtLeast(1))
    val caption = news?.hostSegments?.getOrNull(segIdx % news.hostSegments.size.coerceAtLeast(1))
        ?: "Stand by — connecting to Kingsclear News Network satellite feed..."
    val ticker = news?.tickerItems?.joinToString("   ◆   ")
        ?: "KNN KINGSCLEAR NEWS NETWORK • LIVE LOCAL TELEMETRY & DAILY BRIEFING"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(KnnNavyTop, Color(0xFF101D52), KnnNavyBot)))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top 1990s Network Broadcast Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(KnnCrimson, Color(0xFF8E0000), Color(0xFF1A237E))))
                .border(1.5.dp, KnnGold)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(3.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "KNN",
                        color = KnnCrimson,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 18.sp
                    )
                }
                Column {
                    Text(
                        text = news?.stationName ?: "KNN • KINGSCLEAR NEWS NETWORK",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "${news?.seasonTheme ?: "Evening Edition"}  •  ${news?.tagline ?: "LOCAL DESK"}",
                        color = KnnGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (news?.live == true) "● LIVE NEWSROOM" else "● KNN ARCHIVE",
                    color = if (news?.live == true) Color(0xFF39FF14) else KnnGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
                Text(
                    text = clockText,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }
        }

        // Main Split: Spotlight Story (Left) + Rundown List (Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Featured Story + Live Anchor Teleprompter
            Column(
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF0E1A4A), RoundedCornerShape(4.dp))
                        .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                        .padding(12.dp)
                ) {
                    if (activeStory != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeStory.badge,
                                    color = Color(0xFF04081A),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .background(KnnGold, RoundedCornerShape(2.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = activeStory.category,
                                    color = Color(0xFF7DD3FC),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = activeStory.headline,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                lineHeight = 21.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeStory.summary,
                                color = Color(0xFFDBEAFE),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = "PREPARING TODAY'S KINGSCLEAR EDITION...",
                            color = KnnGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Live Anchor Desk Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isHostSpeaking) Color(0xFF3A0C1E) else Color(0xFF0A143A),
                            RoundedCornerShape(4.dp)
                        )
                        .border(
                            1.5.dp,
                            if (isHostSpeaking) Color(0xFFFF3D57) else Color(0xFF475569),
                            RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${(news?.hostName ?: "MALCOLM MACLEOD").uppercase()}  •  ${if (isHostSpeaking) "● ON AIR" else "NEWS DESK"}",
                            color = if (isHostSpeaking) Color(0xFF39FF14) else KnnGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                            repeat(6) { i ->
                                val h = if (isHostSpeaking) (5 + ((vuTick * 3 + i * 7) % 10)).dp else 3.dp
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(h)
                                        .background(if (isHostSpeaking) Color(0xFF39FF14) else Color(0xFF64748B))
                                )
                            }
                        }
                    }
                    Text(
                        text = "“$caption”",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right: Tonight's Rundown
            Column(
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
                    .background(Color(0xFF091130), RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF3B82F6), RoundedCornerShape(4.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "TONIGHT'S RUNDOWN",
                    color = KnnGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
                stories.forEachIndexed { idx, st ->
                    val isCur = idx == (storyIdx % stories.size.coerceAtLeast(1))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isCur) Color(0xFF1D4ED8) else Color(0xFF0E1842),
                                RoundedCornerShape(3.dp)
                            )
                            .border(
                                1.dp,
                                if (isCur) KnnGold else Color(0xFF1E3A8A),
                                RoundedCornerShape(3.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = st.category,
                            color = if (isCur) KnnGold else Color(0xFF7DD3FC),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = st.headline,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isCur) FontWeight.Black else FontWeight.SemiBold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (!news?.musicTitle.isNullOrBlank()) {
                    Text(
                        text = "♪ ${news?.musicTitle}",
                        color = Color(0xFF93C5FD),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom 1990s Breaking News Ticker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(KnnCrimson)
                .border(1.dp, KnnGold)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = " BREAKING ",
                color = Color(0xFF0A1236),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                modifier = Modifier
                    .padding(start = 6.dp, end = 8.dp)
                    .background(KnnGold, RoundedCornerShape(2.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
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
