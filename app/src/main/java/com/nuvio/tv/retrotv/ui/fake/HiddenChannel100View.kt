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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.weather.RetroWarRoomTelemetry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private enum class Ch100VisualMode(val label: String, val accent: Color) {
    STARSHIP_WARP("STARSHIP WARP", Color(0xFF00E5FF)),
    SYNTHWAVE_1984("1984 SYNTHWAVE", Color(0xFFFF2E97)),
    MATRIX_CORE("MATRIX MAINFRAME", Color(0xFF39FF14))
}

private data class WarRoomCmd(val id: String, val label: String, val accent: Color)

private val WAR_ROOM_CMDS = listOf(
    WarRoomCmd("theater_on", "🎬 THEATER LIGHTS", Color(0xFFFF4081)),
    WarRoomCmd("theater_off", "💡 HOUSE LIGHTS", Color(0xFFFFD54F)),
    WarRoomCmd("clean_gilbert", "🤖 LAUNCH GILBERT", Color(0xFF00E5FF)),
    WarRoomCmd("clean_anne", "🤖 LAUNCH ANNE", Color(0xFF39FF14)),
    WarRoomCmd("cycle_visual", "✨ HOLOGRAPH MODE", Color(0xFFC084FC))
)

/**
 * CH 100: OMEGA-100 KINGSCLEAR STARSHIP BRIDGE & HOLOGRAPHIC COMMAND DECK.
 *
 * - Real-time 60fps procedural Canvas engine with 3 switchable visual realms:
 *   1. STARSHIP WARP (3D starfield hyperspace + rotating holographic wireframe globe)
 *   2. 1984 SYNTHWAVE (retro outrun sunset + perspective neon laser horizon grid)
 *   3. MATRIX MAINFRAME (cascading emerald digital rain + holographic core)
 * - Live translucent Home Assistant telemetry HUD + Beauregard live ECG heartbeat monitor!
 * - Full D-pad Mission Deck executing real Home Assistant protocols right from the bridge.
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
    var visualModeIdx by remember { mutableIntStateOf(0) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    val focusRequester = remember { FocusRequester() }
    val mode = Ch100VisualMode.entries[visualModeIdx]

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) runCatching { focusRequester.requestFocus() }
    }

    // Silky 60fps procedural shader-style Canvas clock
    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                timeSec = (now - startNs) / 1_000_000_000f
            }
        }
    }

    fun executeSelected() {
        val cmd = WAR_ROOM_CMDS[selectedCmd]
        if (cmd.id == "cycle_visual") {
            visualModeIdx = (visualModeIdx + 1) % Ch100VisualMode.entries.size
        } else {
            onExecuteAction(cmd.id)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF03050C))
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
                        executeSelected()
                        true
                    }
                    else -> false
                }
            }
    ) {
        // FULL-BLEED 60FPS PROCEDURAL VISUALIZER BACKGROUND
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (mode) {
                Ch100VisualMode.STARSHIP_WARP -> drawStarshipWarpBackdrop(timeSec)
                Ch100VisualMode.SYNTHWAVE_1984 -> drawSynthwaveSunsetBackdrop(timeSec)
                Ch100VisualMode.MATRIX_CORE -> drawMatrixRainBackdrop(timeSec)
            }
        }

        // TRANSLUCENT GLASS STARSHIP HUD OVERLAY
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Holographic Bridge Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xBB050B18))
                    .border(1.5.dp, mode.accent, RoundedCornerShape(6.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CH 100 • OMEGA KINGSCLEAR STARSHIP BRIDGE [${mode.label}]",
                        color = mode.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "◄► SELECT PROTOCOL  •  [OK] EXECUTE / SWITCH REALM  •  CH+/- EXIT BRIDGE",
                        color = Color(0xFFFFD54F),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
                Text(
                    text = if (telemetry?.live == true) "● HA QUANTUM LINK" else "● HOLOGRAM ONLINE",
                    color = Color(0xFF39FF14),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }

            if (!lastActionMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xDD14532D))
                        .border(1.dp, Color(0xFF39FF14), RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "⚡ BRIDGE PROTOCOL EXECUTED: $lastActionMessage",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.5.sp
                    )
                }
            }

            // 2. Center Split: Left = Rotating 3D Wireframe Holo-Globe | Right = Live Telemetry & Beauregard ECG
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT: 3D Rotating Holographic Planet + Orbital Rings
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x66040914))
                        .border(1.5.dp, mode.accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawHoloWireframeGlobe(timeSec, mode.accent)
                    }
                    Text(
                        text = "SECTOR 01 • KINGSCLEAR, NB\n45.88°N  66.77°W  •  WARP 9.4",
                        color = mode.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }

                // RIGHT: Translucent Live Home Telemetry + Beauregard Heartbeat Monitor
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xAA050C1B))
                        .border(1.5.dp, mode.accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "LIVE SMART-HOME TELEMETRY",
                        color = mode.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    val t = telemetry
                    WarStatRow("ILLUMINATION GRID", "${t?.lightsOn ?: 0} / ${t?.lightsTotal ?: 0} ACTIVE", Color(0xFFFFD54F))
                    WarStatRow("GILBERT (MAIN FLR)", (t?.gilbertState ?: "DOCKED").uppercase(), Color(0xFF00E5FF))
                    WarStatRow("ANNE (UPSTAIRS)", (t?.anneState ?: "DOCKED").uppercase(), Color(0xFF39FF14))
                    WarStatRow("COSTCO FUEL INDEX", "$${t?.gasRegular ?: "1.499"} / L", Color(0xFFFACC15))
                    WarStatRow("POSTAL INTERCEPT", (t?.deliveries ?: "ALL QUIET").take(34), Color(0xFFC084FC))
                    WarStatRow("ACTIVE MEDIA", t?.activeMedia?.joinToString(", ")?.ifBlank { "OMEGA TV" } ?: "OMEGA TV", Color(0xFFFF4081))

                    Spacer(Modifier.weight(1f))

                    // Beauregard Live Good-Boy ECG Pulse Bar!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x661A0933))
                            .border(1.dp, Color(0xFFFFAB00), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🐾 BEAUREGARD: 100% GOOD BOY",
                            color = Color(0xFFFFD54F),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.5.sp
                        )
                        Canvas(modifier = Modifier.weight(1f).height(18.dp).padding(start = 8.dp)) {
                            val w = size.width
                            val midY = size.height / 2f
                            val p = Path()
                            val steps = 36
                            for (i in 0..steps) {
                                val frac = i.toFloat() / steps
                                val x = frac * w
                                val phase = ((frac * 3f - timeSec * 1.4f) % 1f + 1f) % 1f
                                val spike = when {
                                    phase in 0.44f..0.48f -> -size.height * 0.42f
                                    phase in 0.48f..0.52f -> size.height * 0.35f
                                    phase in 0.52f..0.56f -> -size.height * 0.14f
                                    else -> 0f
                                }
                                if (i == 0) p.moveTo(x, midY + spike) else p.lineTo(x, midY + spike)
                            }
                            drawPath(p, Color(0xFF39FF14), style = Stroke(2f, cap = StrokeCap.Round))
                        }
                    }
                }
            }

            // 3. Interactive Mission Deck
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WAR_ROOM_CMDS.forEachIndexed { idx, cmd ->
                    val focused = idx == selectedCmd
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (focused) cmd.accent else Color(0xBB071124))
                            .border(
                                width = if (focused) 2.dp else 1.dp,
                                color = if (focused) Color.White else cmd.accent.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(5.dp)
                            )
                            .clickable {
                                selectedCmd = idx
                                executeSelected()
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cmd.label,
                            color = if (focused) Color(0xFF050814) else cmd.accent,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // 4. Bottom Warp Ticker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(mode.accent.copy(alpha = 0.9f), RoundedCornerShape(3.dp))
                    .padding(vertical = 3.dp, horizontal = 8.dp)
            ) {
                Text(
                    text = "★ CH 100 OMEGA BRIDGE • KINGSCLEAR SECTOR 01 • PRESS [OK] ON HOLOGRAPH MODE TO SWITCH REALMS (STARSHIP WARP / 1984 SYNTHWAVE / MATRIX CORE) ★",
                    color = Color(0xFF050814),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
    }
}

@Composable
private fun WarStatRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 10.5.sp
        )
    }
}

private fun DrawScope.drawStarshipWarpBackdrop(timeSec: Float) {
    drawRect(Brush.radialGradient(listOf(Color(0xFF0B1530), Color(0xFF02040A))))
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = size.maxDimension * 0.72f
    for (i in 0 until 75) {
        val angle = (i * 137.508f) * (PI.toFloat() / 180f)
        val depth = ((i * 0.037f + timeSec * 0.42f) % 1f)
        val r0 = depth * depth * maxR
        val r1 = ((depth + 0.07f).coerceAtMost(1f)).let { it * it * maxR }
        val sx = cx + cos(angle) * r0
        val sy = cy + sin(angle) * r0
        val ex = cx + cos(angle) * r1
        val ey = cy + sin(angle) * r1
        val tint = if (i % 5 == 0) Color(0xFF00E5FF) else Color.White
        drawLine(
            color = tint.copy(alpha = (depth * 0.9f).coerceIn(0.05f, 0.9f)),
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = 1.2f + depth * 2.2f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSynthwaveSunsetBackdrop(timeSec: Float) {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.56f
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF14052E), Color(0xFF3B0A59), Color(0xFF090418))
        )
    )
    // Retro striped synthwave sun
    val sunR = minOf(w, h) * 0.24f
    val sunCenter = Offset(w * 0.5f, horizonY - sunR * 0.35f)
    drawCircle(
        brush = Brush.verticalGradient(listOf(Color(0xFFFFEA00), Color(0xFFFF2E97))),
        radius = sunR,
        center = sunCenter
    )
    for (s in 0..5) {
        val cutY = sunCenter.y + sunR * (0.10f + s * 0.14f)
        drawRect(Color(0xFF280744), Offset(sunCenter.x - sunR, cutY), Size(sunR * 2f, 4f + s * 1.5f))
    }
    // Scrolling perspective neon grid floor
    drawRect(Color(0xFF090318), Offset(0f, horizonY), Size(w, h - horizonY))
    drawLine(Color(0xFFFF2E97), Offset(0f, horizonY), Offset(w, horizonY), 2.5f)
    for (i in 1..10) {
        val frac = ((i / 10f) + (timeSec * 0.35f)) % 1f
        val y = horizonY + frac * frac * (h - horizonY)
        drawLine(Color(0xFFFF2E97).copy(alpha = 0.25f + frac * 0.5f), Offset(0f, y), Offset(w, y), 1.5f)
    }
    for (col in -7..7) {
        val topX = w * 0.5f + col * (w * 0.05f)
        val botX = w * 0.5f + col * (w * 0.22f)
        drawLine(Color(0xFF00F0FF).copy(alpha = 0.35f), Offset(topX, horizonY), Offset(botX, h), 1.3f)
    }
}

private fun DrawScope.drawMatrixRainBackdrop(timeSec: Float) {
    drawRect(Color(0xFF020A04))
    val cols = 34
    val colW = size.width / cols
    for (c in 0 until cols) {
        val speed = 0.35f + ((c * 19) % 7) * 0.08f
        val headFrac = ((c * 0.13f + timeSec * speed) % 1.3f) - 0.15f
        val x = c * colW + colW * 0.5f
        for (seg in 0..10) {
            val y = (headFrac - seg * 0.045f) * size.height
            if (y in 0f..size.height) {
                val alpha = (1f - seg / 11f).coerceIn(0.05f, 0.9f)
                val col = if (seg == 0) Color(0xFFDCFCE7) else Color(0xFF22C55E)
                drawRect(col.copy(alpha = alpha * 0.65f), Offset(x - 3f, y), Size(6f, 10f))
            }
        }
    }
}

private fun DrawScope.drawHoloWireframeGlobe(timeSec: Float, accent: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = minOf(size.width, size.height) * 0.38f

    drawCircle(accent.copy(alpha = 0.12f), r, Offset(cx, cy))
    drawCircle(accent.copy(alpha = 0.85f), r, Offset(cx, cy), style = Stroke(2.2f))

    // Latitude rings
    for (lat in listOf(-0.6f, -0.3f, 0f, 0.3f, 0.6f)) {
        val ry = cy + lat * r
        val halfW = kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0f)) * r
        drawOval(
            color = accent.copy(alpha = 0.38f),
            topLeft = Offset(cx - halfW, ry - r * 0.10f),
            size = Size(halfW * 2f, r * 0.20f),
            style = Stroke(1.3f)
        )
    }
    // Rotating longitude meridians
    for (m in 0 until 6) {
        val phase = ((m / 6f) + timeSec * 0.16f) % 1f
        val halfW = abs(cos(phase * PI.toFloat())) * r
        drawOval(
            color = accent.copy(alpha = 0.45f),
            topLeft = Offset(cx - halfW, cy - r),
            size = Size(halfW * 2f, r * 2f),
            style = Stroke(1.3f)
        )
    }
    // Tilted orbital satellite ring + orbiting beacon
    val orbitX = cx + cos(timeSec * 1.3f) * r * 1.24f
    val orbitY = cy + sin(timeSec * 1.3f) * r * 0.38f
    drawOval(
        color = Color(0xFFFFD54F).copy(alpha = 0.55f),
        topLeft = Offset(cx - r * 1.24f, cy - r * 0.38f),
        size = Size(r * 2.48f, r * 0.76f),
        style = Stroke(1.5f)
    )
    drawCircle(Color(0xFFFFD54F), 5.5f, Offset(orbitX, orbitY))
}
