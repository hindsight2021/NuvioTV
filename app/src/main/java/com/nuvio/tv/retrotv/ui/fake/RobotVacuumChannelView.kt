package com.nuvio.tv.retrotv.ui.fake

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import com.nuvio.tv.retrotv.weather.RetroRobotInfo
import com.nuvio.tv.retrotv.weather.RetroVacuumStatus

private val CHEEKY_IDLE_BANTER = listOf(
    "☕ UNION BREAKROOM: Gilbert & Anne are currently docked, sipping 24V espresso, and quietly judging the dust bunnies under the sofa.",
    "💬 GILBERT: 'I swept the entire main floor and didn't get a single tip.'  •  ANNE: 'Try living upstairs with the mystery socks, Gilbert.'",
    "🐾 BEAUREGARD RADAR: Boston Terrier proximity alert! Both bots have engaged Stealth-Dock Mode until the zoomies pass.",
    "🧹 CRUMB THREAT LEVEL: MODERATE — Kitchen island looks suspicious. Press OK to interrupt their union break!",
    "💬 ANNE: 'Do you think Chris & Mike know we gossip about their Netflix queue while charging?'  •  GILBERT: 'Shhh, CH 66 is LIVE!'",
    "📊 PRO TIP: Check filter & brush health below — a happy robot never eats a charging cable (mostly)."
)

@Composable
fun RobotVacuumChannelView(
    status: RetroVacuumStatus?,
    lastCommandMessage: String?,
    onDispatchCommand: (robotId: String, action: String) -> Unit,
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    val robots = status?.robots.orEmpty()
    // 4 interactive buttons: 0=Gilbert Clean, 1=Gilbert Dock, 2=Anne Clean, 3=Anne Dock
    var selectedBtn by remember { mutableIntStateOf(0) }
    var banterIdx by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(8_500L)
            banterIdx = (banterIdx + 1) % CHEEKY_IDLE_BANTER.size
        }
    }

    val anyActive = robots.any {
        val st = it.state.lowercase()
        st.contains("clean") || st.contains("return") || st.contains("mop") || st.contains("spot")
    }
    val totalAreaM2 = robots.sumOf { it.totalAreaM2 }
    val totalMissions = robots.sumOf { it.totalCleanings }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF041C2C), Color(0xFF082D42), Color(0xFF020F1A))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        selectedBtn = (selectedBtn + 1) % 4
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        selectedBtn = (selectedBtn + 3) % 4
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        val rIdx = selectedBtn / 2
                        val action = if (selectedBtn % 2 == 0) "start" else "return_to_base"
                        robots.getOrNull(rIdx)?.let { onDispatchCommand(it.id, action) }
                        true
                    }
                    else -> false
                }
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A3D5C), RoundedCornerShape(4.dp))
                .border(1.5.dp, Color(0xFF00E5FF), RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = status?.stationName ?: "ROBO-TV • GILBERT & ANNE COMMAND",
                    color = Color(0xFF00E5FF),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
                Text(
                    text = "◄► SELECT MISSION   •   OK = DISPATCH TO HOME ASSISTANT   •   CH+/- = SURF",
                    color = Color(0xFFFFD54F),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
            Text(
                text = if (status?.live == true) "● HA TELEMETRY LIVE" else "● DEMO MODE",
                color = if (status?.live == true) Color(0xFF39FF14) else Color(0xFFFFD54F),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp
            )
        }

        if (!lastCommandMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14532D), RoundedCornerShape(3.dp))
                    .border(1.dp, Color(0xFF39FF14), RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "★ MISSION DISPATCH: $lastCommandMessage",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.5.sp
                )
            }
        } else if (!anyActive) {
            // Cheeky & useful Off-Duty Lounge banner whenever both robots are docked!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC1E1B4B), RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFFFFD54F), RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CHEEKY_IDLE_BANTER[banterIdx],
                    color = Color(0xFFFFF9C4),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "  ★ LIFETIME: ${totalAreaM2}m² • $totalMissions RUNS",
                    color = Color(0xFF00E5FF),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.5.sp
                )
            }
        }

        // Two Robot Command Cards (Gilbert & Anne)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            robots.take(2).forEachIndexed { idx, bot ->
                RobotCommandCard(
                    bot = bot,
                    cleanSelected = selectedBtn == idx * 2,
                    dockSelected = selectedBtn == idx * 2 + 1,
                    onClean = { onDispatchCommand(bot.id, "start") },
                    onDock = { onDispatchCommand(bot.id, "return_to_base") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Bottom Ticker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF00E5FF))
                .padding(vertical = 3.dp, horizontal = 8.dp)
        ) {
            Text(
                text = status?.tickerItems?.joinToString("   ★   ")
                    ?: "GILBERT OF AVONCLEAN & ANNE OF CLEAN GABLES • STANDING BY",
                color = Color(0xFF041C2C),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
        }
    }
}

@Composable
private fun RobotCommandCard(
    bot: RetroRobotInfo,
    cleanSelected: Boolean,
    dockSelected: Boolean,
    onClean: () -> Unit,
    onDock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stateColor = when (bot.state.lowercase()) {
        "cleaning" -> Color(0xFF39FF14)
        "returning" -> Color(0xFFFFD54F)
        "error" -> Color(0xFFFF5252)
        else -> Color(0xFF38BDF8)
    }

    Column(
        modifier = modifier
            .background(Color(0xFF072236), RoundedCornerShape(6.dp))
            .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bot.name.uppercase(),
                    color = Color(0xFFFFD54F),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${bot.floor.uppercase()}  •  ${bot.workMode.uppercase()}",
                    color = Color(0xFF7DD3FC),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
            }
            Text(
                text = "${bot.state.uppercase()} · ${bot.batteryPct}%",
                color = Color(0xFF041C2C),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 9.5.sp,
                modifier = Modifier
                    .background(stateColor, RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Live Floorplan Map
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF03111D))
                .border(1.dp, Color(0xFF1E4E6E), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (bot.mapUrl.isNotBlank()) {
                AsyncImage(
                    model = bot.mapUrl,
                    contentDescription = "${bot.name} Live Map",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "LIVE FLOORPLAN RADAR\n(${bot.floor.uppercase()})",
                    color = Color(0xFF38BDF8),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        // Telemetry Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LAST: ${bot.lastAreaM2}m² (${bot.lastDurationMin.toInt()}m)",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp
            )
            Text(
                text = "LIFETIME: ${bot.totalCleanings} runs · ${bot.totalAreaM2}m²",
                color = Color(0xFF93C5FD),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp
            )
        }
        Text(
            text = "FILTER ${bot.filterPct}%  •  MAIN BRUSH ${bot.mainBrushPct}%  •  SIDE ${bot.sideBrushPct}%",
            color = Color(0xFF6EE7B7),
            fontFamily = FontFamily.Monospace,
            fontSize = 8.5.sp
        )

        // Dispatch Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (cleanSelected) Color(0xFF39FF14) else Color(0xFF14532D))
                    .border(2.dp, if (cleanSelected) Color.White else Color(0xFF39FF14), RoundedCornerShape(4.dp))
                    .clickable(onClick = onClean)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "▶ CLEAN NOW",
                    color = if (cleanSelected) Color(0xFF041C2C) else Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (dockSelected) Color(0xFFFFD54F) else Color(0xFF1E3A5F))
                    .border(2.dp, if (dockSelected) Color.White else Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                    .clickable(onClick = onDock)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⌂ DOCK",
                    color = if (dockSelected) Color(0xFF041C2C) else Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }
    }
}
