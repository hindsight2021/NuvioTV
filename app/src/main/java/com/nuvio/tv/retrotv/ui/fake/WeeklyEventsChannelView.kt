package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.weather.RetroWeeklyEvents
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

private val EvBgTop = Color(0xFF141052)
private val EvBgMid = Color(0xFF1E227D)
private val EvBgBot = Color(0xFF0A0D38)
private val EvGold = Color(0xFFFFD54F)
private val EvMagenta = Color(0xFFE040FB)
private val EvCyan = Color(0xFF00E5FF)
private val EvGreen = Color(0xFF39FF14)

/**
 * CH 13: Vibrant 1990s Cable 13 Community Bulletin Board — Weekly & Weekend Local Events
 * with live Canadian TV Anchor Desk, VU meter, rotating date blocks, and classical/jazz interlude.
 */
@Composable
fun WeeklyEventsChannelView(
    events: RetroWeeklyEvents?,
    isHostSpeaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val data = events ?: remember { RetroWeeklyEvents.genericDefault() }
    var dayIdx by remember(data.days.size) { mutableIntStateOf(0) }
    var segIdx by remember(data.hostSegments.size) { mutableIntStateOf(0) }
    var tickerIdx by remember { mutableIntStateOf(0) }
    var vuTick by remember { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf("") }

    LaunchedEffect(data.days.size, data.tickerItems.size, data.hostSegments.size) {
        val fmt = SimpleDateFormat("EEE MMM d  h:mm a", Locale.US)
        var sec = 0
        while (true) {
            clock = fmt.format(Date()).uppercase(Locale.US)
            if (sec > 0 && sec % 8 == 0 && data.days.isNotEmpty()) {
                dayIdx = (dayIdx + 1) % data.days.size
            }
            if (sec > 0 && sec % 8 == 0 && data.hostSegments.isNotEmpty()) {
                segIdx = (segIdx + 1) % data.hostSegments.size
            }
            if (sec > 0 && sec % 5 == 0 && data.tickerItems.isNotEmpty()) {
                tickerIdx = (tickerIdx + 1) % data.tickerItems.size
            }
            delay(1000L)
            sec++
        }
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - last > 65_000_000L) {
                    last = now
                    vuTick++
                }
            }
        }
    }

    val activeDay = data.days.getOrNull(dayIdx) ?: data.days.firstOrNull()

    Column(
        modifier = modifier.background(Brush.verticalGradient(listOf(EvBgTop, EvBgMid, EvBgBot)))
    ) {
        // 1. Vibrant 1990s Cable 13 Beveled Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xFF4A148C), Color(0xFF1A237E), Color(0xFF006064))))
                .border(1.5.dp, EvGold)
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(EvGold, Color(0xFFFF9100))))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "CABLE 13",
                        color = Color(0xFF141052),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
                Column {
                    Text(
                        text = data.stationName,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = data.subtitle,
                        color = EvCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (data.live) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFD50000))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                        Text("LIVE", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 9.sp)
                    }
                }
                Text(
                    text = clock,
                    color = EvGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }
        }

        // 2. Date Progress Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xAA0A0D38))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            data.days.forEachIndexed { idx, d ->
                val active = idx == dayIdx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            when {
                                active -> Brush.horizontalGradient(listOf(EvGold, Color(0xFFFFA000)))
                                d.isWeekend -> Brush.horizontalGradient(listOf(Color(0xFF6A1B9A), Color(0xFF4A148C)))
                                else -> Brush.horizontalGradient(listOf(Color(0xFF1A237E), Color(0xFF0D47A1)))
                            }
                        )
                        .border(1.dp, if (active) Color.White else Color(0x6600E5FF), RoundedCornerShape(3.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = d.dayBanner.take(18),
                        color = if (active) Color(0xFF141052) else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // 3. Split Broadcast Stage: Left Vibrant Event Listings (68%) + Right Cable 13 Anchor Desk (32%)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Rotating Teletext Event Cards
            Column(
                modifier = Modifier
                    .weight(0.68f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (activeDay != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = activeDay.dayBanner,
                                color = EvGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                letterSpacing = 1.sp
                            )
                            if (activeDay.isWeekend) {
                                Text(
                                    text = "WEEKEND PICK",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(EvMagenta)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "PAGE ${dayIdx + 1}/${data.days.size}",
                            color = EvCyan,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }

                    activeDay.events.take(5).forEachIndexed { eIdx, ev ->
                        val catColor = when (eIdx % 4) {
                            0 -> EvCyan
                            1 -> EvMagenta
                            2 -> EvGold
                            else -> Color(0xFF69F0AE)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xDD10194E), Color(0xCC0C1440))
                                    )
                                )
                                .border(
                                    1.2.dp,
                                    if (ev.isWeekend) EvGold.copy(alpha = 0.75f) else catColor.copy(alpha = 0.65f),
                                    RoundedCornerShape(5.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = ev.title,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ev.free) {
                                        Text(
                                            text = "FREE",
                                            color = Color(0xFF041A08),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(EvGreen)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = ev.category.uppercase(Locale.US),
                                        color = Color(0xFF0A0D38),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 8.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(catColor)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                    Text(
                                        text = ev.location,
                                        color = Color(0xFFBAE6FD),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = ev.time,
                                    color = EvGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = ev.community.uppercase(Locale.US),
                                    color = EvCyan,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            // Right: Live Cable 13 Broadcast Anchor Desk + Community Stats
            Column(
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Featured Bulletin Summary Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF311B92), Color(0xFF1A104B))))
                        .border(1.5.dp, EvMagenta.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "THIS WEEK AT A GLANCE",
                        color = EvGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "${data.totalEvents} LOCAL EVENTS",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                    val freeCount = data.days.sumOf { d -> d.events.count { it.free } }
                    Text(
                        text = "$freeCount FREE ADMISSION PICKS",
                        color = EvGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    )
                }

                // Live Cable 13 Host Desk + VU Meter + Captions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xDD0B113B))
                        .border(1.5.dp, if (isHostSpeaking) EvGold else EvCyan.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.hostName.uppercase(Locale.US),
                                color = EvGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isHostSpeaking) "● ON AIR BULLETIN" else data.hostTitle.uppercase(Locale.US),
                                color = if (isHostSpeaking) EvGreen else EvCyan,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(22.dp)
                        ) {
                            for (b in 0 until 6) {
                                val level = if (isHostSpeaking) {
                                    0.25f + 0.75f * abs(sin((vuTick * 0.45f) + b * 1.1f))
                                } else {
                                    0.15f + 0.2f * abs(sin((vuTick * 0.14f) + b * 0.7f))
                                }
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .fillMaxHeight(level)
                                        .background(if (level > 0.75f) EvGold else EvGreen)
                                )
                            }
                        }
                    }

                    val caption = data.hostSegments.getOrNull(segIdx)
                        ?: "Stay tuned to Cable 13 for local events, concerts, and weekend happenings."
                    Text(
                        text = "“$caption”",
                        color = Color(0xFFEAF4FF),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4. Bottom Scrolling Ticker + Classical Music Credit
        val ticker = data.tickerItems.getOrNull(tickerIdx) ?: "CABLE 13 COMMUNITY EVENTS • ROTATING LOCAL LISTINGS"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(Color(0xFF060926))
                .border(1.dp, EvGold.copy(alpha = 0.8f))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "COMING UP",
                color = Color(0xFF141052),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(EvGold)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = ticker,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!data.musicTitle.isNullOrBlank()) {
                Text(
                    text = "♪ ${data.musicTitle}",
                    color = EvCyan,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x55311B92))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
