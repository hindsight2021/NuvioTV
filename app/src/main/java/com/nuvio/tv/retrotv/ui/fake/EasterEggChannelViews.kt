package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * CH 69–90: Surprise 1990s CRT Easter Egg Channels (0ms instant-lock, pure comedy & nostalgia!).
 */
@Composable
fun EasterEggChannelView(channelNumber: Int, modifier: Modifier = Modifier) {
    when (channelNumber) {
        69 -> Channel69NiceHotline(modifier)
        71 -> Area51AlienIntercept(modifier)
        74 -> CatTvLaserAquarium(modifier)
        77 -> BasementBingoAccess(modifier)
        81 -> Teletext1992Channel(modifier)
        85 -> BouncingDvdLogoChannel(modifier)
        88 -> FluxCapacitor88Channel(modifier)
        90 -> BlockbusterRewindErrorChannel(modifier)
        else -> BouncingDvdLogoChannel(modifier)
    }
}

// CH 69 — The "Nice" 1-900 Hotline Parody
@Composable
private fun Channel69NiceHotline(modifier: Modifier) {
    var idx by remember { mutableIntStateOf(0) }
    val jokes = remember {
        listOf(
            "CALL 1-900-555-NICE RIGHT NOW! ONLY \$9.99/MIN!",
            "HOT LOCAL OPERATORS ARE CURRENTLY... EATING COLD PIZZA!",
            "MUST BE 18+ OR HAVE WRITTEN PERMISSION FROM YOUR CAT.",
            "PRESS 1 FOR COMPLIMENTS • PRESS 2 FOR AGGRESSIVE SMALL TALK!",
            "NICE. VERY NICE. EXTREMELY NICE. THANK YOU FOR HOLDING.",
            "WARNING: MAY CAUSE EXCESSIVE GIGGLING & 1994 PHONE BILLS."
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3600L)
            idx = (idx + 1) % jokes.size
        }
    }
    Box(
        modifier = modifier.background(
            Brush.radialGradient(listOf(Color(0xFF4A0E4E), Color(0xFF1F0524), Color(0xFF0A020C)))
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Text(
                text = "★  CHANNEL 69 — THE 'NICE' NETWORK  ★",
                color = Color(0xFFFF80AB),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = 2.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x88000000))
                    .border(2.dp, Color(0xFFFF4081), RoundedCornerShape(12.dp))
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            ) {
                Text(
                    text = "1-900-NUVIO-69",
                    color = Color(0xFFFFD54F),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 36.sp,
                    letterSpacing = 3.sp
                )
            }
            Text(
                text = jokes[idx],
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "ENTERTAINMENT PURPOSES ONLY • OPERATORS STANDING BY SINCE 1994 • NO REFUNDS",
                color = Color(0x99F8BBD0),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
    }
}

// CH 71 — Area 51 Alien Radio Intercept
@Composable
private fun Area51AlienIntercept(modifier: Modifier) {
    var tick by remember { mutableIntStateOf(0) }
    val messages = remember {
        listOf(
            "INTERCEPT #409 [ZETA RETICULI]: 'WE SCANNED EARTH. WHY DO THEY STILL PAY FOR CABLE?'",
            "INTERCEPT #410 [MOTHERSHIP]: 'DO NOT ABDUCT IN CANADA IN DECEMBER. PROBE FROZE SOLID.'",
            "INTERCEPT #411 [SECTOR 7G]: 'HUMANS PUT PINEAPPLE ON PIZZA. ABORT INVASION.'",
            "INTERCEPT #412 [AREA 51]: 'PLEASE RETURN OUR VHS COPY OF THE X-FILES SEASON 2.'",
            "INTERCEPT #413 [GALACTIC COUNCIL]: 'WAIT — WHO IS BOB ROSS? HE IS OUR NEW LEADER.'"
        )
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 50_000_000L) {
                    last = now
                    tick = (tick + 1) and 0x7FFFFFFF
                }
            }
        }
    }
    Column(
        modifier = modifier
            .background(Color(0xFF020F05))
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("TOP SECRET // AREA 51 INTERCEPT", color = Color(0xFF39FF14), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text("FREQ 1420.405 MHz", color = Color(0xFFFFD54F), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Canvas(modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp)) {
            val w = size.width
            val h = size.height
            val mid = h / 2f
            for (i in 0..8) {
                val x = w * i / 8f
                drawLine(Color(0x2439FF14), Offset(x, 0f), Offset(x, h), 1f)
            }
            drawLine(Color(0x4439FF14), Offset(0f, mid), Offset(w, mid), 1.5f)
            val path = Path()
            val steps = 90
            for (i in 0..steps) {
                val x = w * i / steps.toFloat()
                val phase = (i * 0.28f) + (tick * 0.25f)
                val amp = sin(phase) * h * 0.22f + sin(phase * 2.7f) * h * 0.11f
                val y = mid + amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, Color(0xFF39FF14), style = Stroke(3f, cap = StrokeCap.Round))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xAA04220B))
                .border(1.5.dp, Color(0xFF39FF14), RoundedCornerShape(6.dp))
                .padding(14.dp)
        ) {
            Text(
                text = messages[(tick / 80) % messages.size],
                color = Color(0xFFB9F6CA),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

// CH 74 — 24/7 Cat TV (Bouncing Red Laser Pointer + Pixel Fish Tank!)
@Composable
private fun CatTvLaserAquarium(modifier: Modifier) {
    var tick by remember { mutableIntStateOf(0) }
    var lx by remember { mutableFloatStateOf(0.5f) }
    var ly by remember { mutableFloatStateOf(0.5f) }
    var vx by remember { mutableFloatStateOf(0.011f) }
    var vy by remember { mutableFloatStateOf(0.0085f) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 28_000_000L) {
                    last = now
                    tick++
                    // Occasional playful cat-laser dart!
                    if (tick % 47 == 0) {
                        vx = if (tick % 2 == 0) 0.016f else -0.014f
                        vy = if (tick % 3 == 0) 0.013f else -0.012f
                    }
                    lx += vx
                    ly += vy
                    if (lx < 0.08f || lx > 0.92f) vx = -vx
                    if (ly < 0.12f || ly > 0.88f) vy = -vy
                }
            }
        }
    }

    Box(modifier = modifier.background(Brush.verticalGradient(listOf(Color(0xFF002B4D), Color(0xFF001A33), Color(0xFF000E1C))))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Rising bubbles
            for (b in 0..10) {
                val bx = w * ((b * 0.095f + 0.05f) % 1f)
                val by = h - (((tick * (2.2f + (b % 3))) + b * 73f) % h)
                drawCircle(Color(0x4480DEEA), 4f + (b % 4) * 2f, Offset(bx, by), style = Stroke(1.5f))
            }
            // 3 colorful swimming fish
            val fishColors = listOf(Color(0xFFFF9800), Color(0xFFFFEB3B), Color(0xFF00E5FF))
            for (f in 0 until 3) {
                val fx = (((tick * (2.4f + f * 0.9f)) + f * 260f) % (w + 120f)) - 60f
                val fy = h * (0.28f + f * 0.22f) + sin(tick * 0.08f + f * 2f) * 18f
                val c = fishColors[f]
                drawOval(c, topLeft = Offset(fx, fy), size = Size(44f, 22f))
                val tail = Path().apply {
                    moveTo(fx, fy + 11f)
                    lineTo(fx - 18f, fy)
                    lineTo(fx - 18f, fy + 22f)
                    close()
                }
                drawPath(tail, c)
                drawCircle(Color.Black, 3f, Offset(fx + 34f, fy + 8f))
            }
            // Glowing bouncing RED LASER DOT for cats!
            val dot = Offset(lx * w, ly * h)
            drawCircle(Color(0x55FF1744), 22f, dot)
            drawCircle(Color(0xFFFF1744), 9f, dot)
            drawCircle(Color.White, 3f, dot)
        }
        Text(
            text = "CH 74 • CAT TV 24/7  (DO NOT JUMP AT THE SCREEN)",
            color = Color(0xAA80DEEA),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
        )
    }
}

// CH 77 — Cable Access Basement Bingo (1993!)
@Composable
private fun BasementBingoAccess(modifier: Modifier) {
    val calls = remember {
        listOf(
            "B-4" to "B-4... BEFORE YOU FORGET TO REWIND YOUR VHS!",
            "I-24" to "I-24... TWO DOZEN DONUTS AT TIM HORTONS!",
            "N-42" to "N-42... THE ANSWER TO LIFE, THE UNIVERSE & CABLE TV!",
            "G-55" to "G-55... SPEED LIMIT ON THE TRANS-CANADA!",
            "O-69" to "O-69... NICE! (CHECK CHANNEL 69 LATER!)",
            "B-12" to "B-12... TWELVE DAYS OF RETRO CHRISTMAS!",
            "I-19" to "I-19... NINETEEN NINETY-FOUR CALLED, IT WANTS ITS VCR!"
        )
    }
    var callIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000L)
            callIdx = (callIdx + 1) % calls.size
        }
    }
    val (ball, quip) = calls[callIdx]

    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF2B1B0E), Color(0xFF1A0F07))))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "PUBLIC ACCESS CH 77 • ST. JUDE'S BASEMENT BINGO (1993)",
            color = Color(0xFFFFD54F),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.White, Color(0xFFFFECB3), Color(0xFFFFA000))))
                    .border(4.dp, Color(0xFFE65100), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ball,
                    color = Color(0xFF1A0F07),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 34.sp
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NOW CALLING:", color = Color(0xFFFFAB91), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(quip, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text("DABBERS READY! CALL 555-BINGO IF YOU WIN!", color = Color(0xFF81C784), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }

        Text(
            text = "TONIGHT'S JACKPOT: \$14.50 IN LOONIES + ONE HALF-EATEN FRUITCAKE",
            color = Color(0xFFFFD54F),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

// CH 81 — 1992 Teletext / Ceefax P888
@Composable
private fun Teletext1992Channel(modifier: Modifier) {
    var page by remember { mutableIntStateOf(0) }
    val pages = remember {
        listOf(
            "P888  1992 WORLD NEWS" to listOf(
                "• EXPERTS CONFIRM 'THE INTERNET' IS JUST A PASSING FAD",
                "• SUPER NINTENDO CARTRIDGES REACH RECORD \$79.99 PRICE",
                "• LOCAL MAN STILL HAS NOT FIGURED OUT HOW TO STOP VCR BLINKING 12:00",
                "• WEATHER: COLD OUTSIDE, COZY BY THE CRT TUBE"
            ),
            "P889  1992 HOROSCOPES" to listOf(
                "• ARIES: DO NOT RENT A TAPE WITHOUT CHECKING IF IT WAS REWOUND",
                "• LEO: YOUR LUCKY CHANNEL TODAY IS 45 (THE MUPPETS)",
                "• AQUARIUS: AVOID BUYING LASERDISC. WAIT FOR THIS 'DVD' THING.",
                "• PISCES: SOMEONE WILL ASK YOU TO PASS THE REMOTE IN 3 MINUTES."
            ),
            "P890  1992 LOTTO & SPORTS" to listOf(
                "• WINNING NUMBERS:  04  08  15  16  23  42   BONUS: 69",
                "• TORONTO BLUE JAYS WORLD SERIES CHAMPS!",
                "• CALL 1-900-TELETEXT FOR LIVE FAX-BACK SCORES!"
            )
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000L)
            page = (page + 1) % pages.size
        }
    }
    val (title, lines) = pages[page]
    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0000CC)).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color(0xFFFFFF00), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text("CEEFAX 1992", color = Color(0xFF00FFFF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 12.dp)) {
            lines.forEach { line ->
                Text(line, color = Color(0xFF00FF00), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("RED: NEWS", color = Color(0xFFFF3333), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text("GREEN: HOROSCOPE", color = Color(0xFF33FF33), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text("YELLOW: LOTTO", color = Color(0xFFFFFF33), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text("BLUE: INDEX", color = Color(0xFF3399FF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
        }
    }
}

// CH 85 — Iconic Bouncing DVD Logo (with live Corner Hit Counter!)
@Composable
private fun BouncingDvdLogoChannel(modifier: Modifier) {
    val palette = remember {
        listOf(Color(0xFF00E5FF), Color(0xFFFF4081), Color(0xFF76FF03), Color(0xFFFFD54F), Color(0xFFE040FB), Color(0xFFFF6D00))
    }
    var x by remember { mutableFloatStateOf(0.22f) }
    var y by remember { mutableFloatStateOf(0.31f) }
    var dx by remember { mutableFloatStateOf(0.0052f) }
    var dy by remember { mutableFloatStateOf(0.0068f) }
    var colorIdx by remember { mutableIntStateOf(0) }
    var cornerHits by remember { mutableIntStateOf(0) }
    var flashFrames by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 16_000_000L) {
                    last = now
                    var hitX = false
                    var hitY = false
                    x += dx
                    y += dy
                    if (x <= 0f) { x = 0f; dx = abs(dx); hitX = true }
                    if (x >= 0.78f) { x = 0.78f; dx = -abs(dx); hitX = true }
                    if (y <= 0f) { y = 0f; dy = abs(dy); hitY = true }
                    if (y >= 0.82f) { y = 0.82f; dy = -abs(dy); hitY = true }
                    if (hitX || hitY) {
                        colorIdx = (colorIdx + 1) % palette.size
                    }
                    if (hitX && hitY) {
                        cornerHits++
                        flashFrames = 24
                    }
                    if (flashFrames > 0) flashFrames--
                }
            }
        }
    }

    val logoColor = palette[colorIdx]
    Box(modifier = modifier.background(if (flashFrames > 0 && flashFrames % 4 < 2) Color(0xFF1A237E) else Color.Black)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val lw = w * 0.22f
            val lh = h * 0.18f
            val topLeft = Offset(x * w, y * h)
            drawRoundRect(
                color = logoColor.copy(alpha = 0.20f),
                topLeft = topLeft,
                size = Size(lw, lh),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = logoColor,
                topLeft = topLeft,
                size = Size(lw, lh),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 4f)
            )
            drawOval(
                color = logoColor,
                topLeft = Offset(topLeft.x + lw * 0.14f, topLeft.y + lh * 0.62f),
                size = Size(lw * 0.72f, lh * 0.22f)
            )
            drawOval(
                color = Color.Black,
                topLeft = Offset(topLeft.x + lw * 0.42f, topLeft.y + lh * 0.69f),
                size = Size(lw * 0.16f, lh * 0.08f)
            )
        }
        Text(
            text = if (flashFrames > 0) "★ CORNER HIT!! ★  (TOTAL: $cornerHits)" else "DVD VIDEO • WAITING FOR THE CORNER...  CORNER HITS: $cornerHits",
            color = if (flashFrames > 0) Color(0xFFFFD54F) else Color(0x66FFFFFF),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
        )
    }
}

// CH 88 — 88 MPH DeLorean Flux Capacitor Diagnostics
@Composable
private fun FluxCapacitor88Channel(modifier: Modifier) {
    var tick by remember { mutableIntStateOf(0) }
    var nowStr by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("MMM dd yyyy  hh:mm a", Locale.US)
        while (true) {
            nowStr = fmt.format(Date()).uppercase(Locale.US)
            tick = (tick + 1) and 0x7FFFFFFF
            delay(180L)
        }
    }
    Column(
        modifier = modifier.background(Color(0xFF0D0F12)).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("CH 88 • 88 MPH TIME CIRCUITS — 1.21 GIGAWATTS", color = Color(0xFFFFAB00), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 15.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TimeCircuitRow("DESTINATION TIME", "DEC 25 1994  08:00 AM", Color(0xFFFF3D00))
            TimeCircuitRow("PRESENT TIME", nowStr, Color(0xFF00E676))
            TimeCircuitRow("LAST TIME DEPARTED", "OCT 21 2015  04:29 PM", Color(0xFFFFD600))
        }
        Canvas(modifier = Modifier.size(110.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val pulse = 0.55f + 0.45f * abs(sin(tick * 0.45f))
            val glow = Color(0xFFFFE57F).copy(alpha = pulse)
            drawRoundRect(Color(0xFF263238), cornerRadius = CornerRadius(12f, 12f), style = Stroke(4f))
            drawLine(glow, Offset(size.width * 0.2f, size.height * 0.2f), c, 6f, cap = StrokeCap.Round)
            drawLine(glow, Offset(size.width * 0.8f, size.height * 0.2f), c, 6f, cap = StrokeCap.Round)
            drawLine(glow, c, Offset(size.width * 0.5f, size.height * 0.85f), 6f, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = pulse), 9f, c)
        }
        Text("ROADS? WHERE WE'RE GOING, WE DON'T NEED ROADS.", color = Color(0xFF90CAF9), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}

@Composable
private fun TimeCircuitRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF050607))
            .border(1.5.dp, Color(0xFF37474F), RoundedCornerShape(4.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFB0BEC5), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text(value, color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 1.5.sp)
    }
}

// CH 90 — Blockbuster "Be Kind, Please Rewind" Tracking Error
@Composable
private fun BlockbusterRewindErrorChannel(modifier: Modifier) {
    var cents by remember { mutableIntStateOf(4839250) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(350L)
            cents += 3
        }
    }
    val feeStr = String.format(Locale.US, "\$%,.2f", cents / 100.0)
    Column(
        modifier = modifier
            .background(Color(0xFF001CA8))
            .padding(28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("PLAY ▶  HI-FI STEREO", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 20.sp)
            Text("AUTO TRACKING...", color = Color(0xFFFFD54F), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xAA000E5C))
                .border(2.dp, Color(0xFFFFD54F), RoundedCornerShape(8.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("BE KIND, PLEASE REWIND!", color = Color(0xFFFFD54F), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 26.sp)
            Text("TAPE: 'JURASSIC PARK (1993)' — DUE BACK: APRIL 14, 1996", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("UNPAID LATE FEES: $feeStr", color = Color(0xFFFF5252), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SLP  02:14:09", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("CH 90 • VIDEO RENTAL ARCHIVE", color = Color(0xFF90CAF9), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}
