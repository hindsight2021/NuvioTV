package com.nuvio.tv.retrotv.ui.fake

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.weather.RetroWarRoomTelemetry
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private data class WarRoomCmd(val id: String, val label: String, val accent: Color)

private val WAR_ROOM_CMDS = listOf(
    WarRoomCmd("theater_on", "🎬 THEATER LIGHTS", Color(0xFFFF4081)),
    WarRoomCmd("theater_off", "💡 HOUSE LIGHTS", Color(0xFFFFD54F)),
    WarRoomCmd("clean_gilbert", "🤖 DISPATCH GILBERT", Color(0xFF00E5FF)),
    WarRoomCmd("clean_anne", "🤖 DISPATCH ANNE", Color(0xFF39FF14))
)

/**
 * CH 100: THE KINGSCLEAR WAR ROOM — Live 1997 NORAD / Smart-Home CRT Command Terminal.
 * - Animated radar sweep + live Home Assistant telemetry (lights, Gilbert & Anne, Costco gas,
 *   deliveries, active media players).
 * - Interactive D-pad Mission Deck executing real Home Assistant actions right from the TV!
 */
@Composable
fun HiddenChannel100View(
    telemetry: RetroWarRoomTelemetry? = null,
    lastActionMessage: String? = null,
    onExecuteAction: (String) -> Unit = {},
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    var selectedCmd by remember { mutableIntStateOf(0) }
    var radarDeg by remember { mutableFloatStateOf(0f) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        while (true) {
            radarDeg = (radarDeg + 6f) % 360f
            delay(50L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF020B08), Color(0xFF041A12), Color(0xFF000805))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        selectedCmd = (selectedCmd + 1) % WAR_ROOM_CMDS.size
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        selectedCmd = (selectedCmd + WAR_ROOM_CMDS.size - 1) % WAR_ROOM_CMDS.size
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        onExecuteAction(WAR_ROOM_CMDS[selectedCmd].id)
                        true
                    }
                    else -> false
                }
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // NORAD War Room Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF06291D), RoundedCornerShape(4.dp))
                .border(1.5.dp, Color(0xFF39FF14), RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CH 100 • KINGSCLEAR HOME COMMAND MATRIX (CLASSIFIED)",
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
                Text(
                    text = "◄► SELECT PROTOCOL   •   [OK] EXECUTE LIVE HOME ASSISTANT COMMAND   •   CH+/- EXIT",
                    color = Color(0xFFFFD54F),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
            }
            Text(
                text = if (telemetry?.live == true) "● HA UPLINK ACTIVE" else "● STANDBY",
                color = if (telemetry?.live == true) Color(0xFF39FF14) else Color(0xFFFFD54F),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp
            )
        }

        if (!lastActionMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14532D), RoundedCornerShape(3.dp))
                    .border(1.dp, Color(0xFF39FF14), RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "► PROTOCOL EXECUTED: $lastActionMessage",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.5.sp
                )
            }
        }

        // Center: Animated NORAD Radar (Left) + Live Home Telemetry Grid (Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Animated CRT Radar Scope
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .background(Color(0xFF02120C), RoundedCornerShape(6.dp))
                    .border(1.5.dp, Color(0xFF16A34A), RoundedCornerShape(6.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = size.minDimension * 0.44f
                    for (ring in 1..4) {
                        drawCircle(
                            color = Color(0xFF16A34A).copy(alpha = 0.45f),
                            radius = maxR * (ring / 4f),
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.5f)
                        )
                    }
                    drawLine(Color(0xFF16A34A).copy(alpha = 0.35f), Offset(cx - maxR, cy), Offset(cx + maxR, cy), 1f)
                    drawLine(Color(0xFF16A34A).copy(alpha = 0.35f), Offset(cx, cy - maxR), Offset(cx, cy + maxR), 1f)
                    val rad = Math.toRadians(radarDeg.toDouble())
                    drawLine(
                        color = Color(0xFF39FF14),
                        start = Offset(cx, cy),
                        end = Offset(cx + (cos(rad) * maxR).toFloat(), cy + (sin(rad) * maxR).toFloat()),
                        strokeWidth = 3f
                    )
                    // Blips for Gilbert, Anne, Beauregard!
                    drawCircle(Color(0xFF00E5FF), 5f, Offset(cx + maxR * 0.35f, cy - maxR * 0.25f))
                    drawCircle(Color(0xFFFFD54F), 5f, Offset(cx - maxR * 0.42f, cy + maxR * 0.20f))
                    drawCircle(Color(0xFFFF4081), 5f, Offset(cx + maxR * 0.15f, cy + maxR * 0.52f))
                }
                Text(
                    text = "KINGSCLEAR SECTOR 01\n45.88°N  66.77°W",
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }

            // Live Home Assistant Telemetry Readout
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .background(Color(0xFF03140E), RoundedCornerShape(6.dp))
                    .border(1.5.dp, Color(0xFF16A34A), RoundedCornerShape(6.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LIVE SMART-HOME TELEMETRY",
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                val t = telemetry
                WarStatRow("ILLUMINATION GRID", "${t?.lightsOn ?: 0} / ${t?.lightsTotal ?: 0} LIGHTS ACTIVE", Color(0xFFFFD54F))
                WarStatRow("GILBERT (MAIN FLR)", (t?.gilbertState ?: "DOCKED").uppercase(), Color(0xFF00E5FF))
                WarStatRow("ANNE (UPSTAIRS)", (t?.anneState ?: "DOCKED").uppercase(), Color(0xFF39FF14))
                WarStatRow("COSTCO FUEL INDEX", "$${t?.gasRegular ?: "1.499"} / LITRE", Color(0xFFFACC15))
                WarStatRow("POSTAL INTERCEPT", (t?.deliveries ?: "ALL QUIET").take(38), Color(0xFFC084FC))
                WarStatRow("ACTIVE MEDIA", t?.activeMedia?.joinToString(", ")?.ifBlank { "RETRO TV" } ?: "RETRO TV", Color(0xFFFF4081))
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "★ BEAUREGARD STATUS: GOOD BOY (100% VERIFIED)",
                    color = Color(0xFFFFAB00),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }

        // Interactive D-Pad Mission Deck
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WAR_ROOM_CMDS.forEachIndexed { idx, cmd ->
                val isSel = idx == selectedCmd
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSel) cmd.accent else Color(0xFF07261B))
                        .border(2.dp, if (isSel) Color.White else cmd.accent, RoundedCornerShape(4.dp))
                        .clickable { onExecuteAction(cmd.id) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cmd.label,
                        color = if (isSel) Color(0xFF020B08) else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Bottom Matrix Ticker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF39FF14))
                .padding(vertical = 3.dp, horizontal = 8.dp)
        ) {
            Text(
                text = "★ CH 100 KINGSCLEAR WAR ROOM ★ LIVE HOME ASSISTANT COMMAND UPLINK ★ PRESS OK TO DISPATCH LIGHTS OR ROBOTS DIRECTLY FROM YOUR RETRO TV ★",
                color = Color(0xFF020B08),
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
private fun WarStatRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF062117), RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color(0xFF86EFAC), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Text(text = value, color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
    }
}
