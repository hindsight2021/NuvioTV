package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

private val EvBgTop = Color(0xFF0A1D42)
private val EvBgMid = Color(0xFF0F2F61)
private val EvBgBot = Color(0xFF07132B)
private val EvGold = Color(0xFFFFD54F)
private val EvCyan = Color(0xFF4DD0E1)
private val EvGreen = Color(0xFF39FF14)

/**
 * CH 13: 1990s Cable Community Bulletin Board — Weekly & Weekend Local Events.
 * Pulls live from Home Assistant `WTFTOdo` when available; gracefully shows a
 * nostalgic generic 1990s community bulletin for public installations without HA.
 */
@Composable
fun WeeklyEventsChannelView(
    events: RetroWeeklyEvents?,
    modifier: Modifier = Modifier
) {
    val data = events ?: remember { RetroWeeklyEvents.genericDefault() }
    var dayIdx by remember(data.days.size) { mutableIntStateOf(0) }
    var tickerIdx by remember { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf("") }

    LaunchedEffect(data.days.size, data.tickerItems.size) {
        val fmt = SimpleDateFormat("EEE MMM d  h:mm a", Locale.US)
        var sec = 0
        while (true) {
            clock = fmt.format(Date()).uppercase(Locale.US)
            if (sec > 0 && sec % 8 == 0 && data.days.isNotEmpty()) {
                dayIdx = (dayIdx + 1) % data.days.size
            }
            if (sec > 0 && sec % 5 == 0 && data.tickerItems.isNotEmpty()) {
                tickerIdx = (tickerIdx + 1) % data.tickerItems.size
            }
            delay(1000L)
            sec++
        }
    }

    val activeDay = data.days.getOrNull(dayIdx) ?: data.days.firstOrNull()

    Column(
        modifier = modifier.background(Brush.verticalGradient(listOf(EvBgTop, EvBgMid, EvBgBot)))
    ) {
        // 1990s Cable Community Channel Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xFF15438A), Color(0xFF1E5BB8), Color(0xFF15438A))))
                .border(1.5.dp, EvGold)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(EvGold)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "CABLE 13 EVENTS",
                        color = Color(0xFF0A1D42),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (data.live) Color(0xFF1B5E20) else Color(0xFF37474F))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (data.live) EvGreen else EvGold))
                    Text(
                        text = if (data.live) "LIVE LOCAL" else "COMMUNITY",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
                Text(
                    text = data.subtitle,
                    color = Color(0xFFE3F2FD),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = clock,
                color = EvGold,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        // Date Ribbon Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xAA040D20))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            data.days.forEachIndexed { idx, d ->
                val active = idx == dayIdx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            when {
                                active -> EvGold
                                d.isWeekend -> Color(0x44FF7043)
                                else -> Color(0x28FFFFFF)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = d.dayBanner.take(18),
                        color = if (active) Color(0xFF0A1D42) else Color(0xFFE3F2FD),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Main Rotating Teletext Event Board
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeDay != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeDay.dayBanner,
                        color = EvGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "PAGE ${dayIdx + 1} OF ${data.days.size}",
                        color = EvCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                activeDay.events.take(5).forEach { ev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC061433))
                            .border(1.dp, if (ev.isWeekend) EvGold.copy(alpha = 0.65f) else Color(0x804FC3F7), RoundedCornerShape(5.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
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
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                            Text(
                                text = "${ev.location}  •  ${ev.category.uppercase(Locale.US)}",
                                color = Color(0xFF90CAF9),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.size(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = ev.time,
                                color = EvGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = ev.community.uppercase(Locale.US),
                                color = EvCyan,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // Bottom Scrolling Ticker
        val ticker = data.tickerItems.getOrNull(tickerIdx) ?: "CABLE 13 COMMUNITY EVENTS • ROTATING LOCAL LISTINGS"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(Color(0xFF040B1C))
                .border(1.dp, EvGold.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "COMING UP",
                color = Color(0xFF0A1D42),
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
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
