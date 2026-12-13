package com.nuvio.tv.retrotv.ui.fake

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.RetroBridgeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AtcBg = Color(0xFF020B05)
private val AtcGreen = Color(0xFF39FF14)
private val AtcGreenDim = Color(0xFF14532D)
private val AtcAmber = Color(0xFFFFD54F)
private val AtcCyan = Color(0xFF00E5FF)

data class AdsbAircraft(
    val hex: String,
    val flight: String,
    val lat: Double,
    val lon: Double,
    val altFt: Int,
    val gsKt: Int,
    val track: Int,
    val squawk: String,
    val distanceNm: Double,
    val bearingDeg: Double
)

data class AdsbAircraftDetail(
    val hex: String,
    val flight: String,
    val registration: String,
    val model: String,
    val operator: String,
    val origin: String,
    val destination: String,
    val eta: String,
    val passengers: Int,
    val funFact: String,
    val photoUrl: String,
    val photographer: String
)

private suspend fun fetchAdsbSnapshot(): Pair<Boolean, List<AdsbAircraft>> = withContext(Dispatchers.IO) {
    val base = RetroBridgeConfig.baseUrl
    runCatching {
        val conn = (URL("$base/api/lan/retrotv/adsb").openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 5000
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        val live = json.optBoolean("live", false)
        val arr = json.optJSONArray("aircraft")
        val list = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        AdsbAircraft(
                            hex = o.optString("hex"),
                            flight = o.optString("flight").ifBlank { o.optString("hex").uppercase() },
                            lat = o.optDouble("lat", 0.0),
                            lon = o.optDouble("lon", 0.0),
                            altFt = o.optInt("alt_ft", 0),
                            gsKt = o.optInt("gs_kt", 0),
                            track = o.optInt("track", 0),
                            squawk = o.optString("squawk"),
                            distanceNm = o.optDouble("distance_nm", 0.0),
                            bearingDeg = o.optDouble("bearing_deg", 0.0)
                        )
                    )
                }
            }
        }
        live to list
    }.getOrDefault(false to emptyList())
}

private suspend fun fetchAdsbDetail(ac: AdsbAircraft): AdsbAircraftDetail? = withContext(Dispatchers.IO) {
    val base = RetroBridgeConfig.baseUrl
    runCatching {
        val qFlight = URLEncoder.encode(ac.flight, "UTF-8")
        val url = "$base/api/lan/retrotv/adsb/aircraft/${ac.hex}?flight=$qFlight&lat=${ac.lat}&lon=${ac.lon}&gs_kt=${ac.gsKt}"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 7000
        }
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        AdsbAircraftDetail(
            hex = json.optString("hex"),
            flight = json.optString("flight"),
            registration = json.optString("registration"),
            model = json.optString("model"),
            operator = json.optString("operator"),
            origin = json.optString("origin"),
            destination = json.optString("destination"),
            eta = json.optString("eta"),
            passengers = json.optInt("passengers", 0),
            funFact = json.optString("fun_fact"),
            photoUrl = json.optString("photo_url"),
            photographer = json.optString("photographer")
        )
    }.getOrNull()
}

@Composable
fun AdsbRadarChannelView(
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    var live by remember { mutableStateOf(false) }
    var aircraft by remember { mutableStateOf<List<AdsbAircraft>>(emptyList()) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var lockedDetail by remember { mutableStateOf<AdsbAircraftDetail?>(null) }
    var loadingDetail by remember { mutableStateOf(false) }
    var sweepDeg by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    // Poll live SkyAware radar every 8 seconds
    LaunchedEffect(Unit) {
        while (true) {
            val (isLive, list) = fetchAdsbSnapshot()
            live = isLive
            aircraft = list
            if (selectedIdx >= list.size) selectedIdx = 0
            delay(8000L)
        }
    }

    // Smooth 20fps ATC radar sweep
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 50_000_000L) {
                    last = now
                    sweepDeg = (sweepDeg + 2.6f) % 360f
                }
            }
        }
    }

    val selected = aircraft.getOrNull(selectedIdx)

    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF010803), AtcBg, Color(0xFF031409))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (aircraft.isNotEmpty()) {
                            selectedIdx = (selectedIdx - 1 + aircraft.size) % aircraft.size
                            lockedDetail = null
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (aircraft.isNotEmpty()) {
                            selectedIdx = (selectedIdx + 1) % aircraft.size
                            lockedDetail = null
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        selected?.let { ac ->
                            loadingDetail = true
                            scope.launch {
                                lockedDetail = fetchAdsbDetail(ac)
                                loadingDetail = false
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xCC041C0B), RoundedCornerShape(4.dp))
                .border(1.5.dp, AtcGreen, RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (live) AtcGreen else AtcAmber))
                Text(
                    text = "CYFC • FREDERICTON ATC RADAR SCOPE (1090 MHz ADS-B)",
                    color = AtcGreen,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }
            Text(
                text = "TARGETS: ${aircraft.size}  •  UP/DN SELECT  •  OK INSPECT",
                color = AtcAmber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }

        // Main Split: Left 58% Phosphor Radar Scope + Right 42% Aircraft List & Dossier
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT: Retro Phosphor ATC Radar Scope
            Box(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF010A04))
                    .border(2.dp, AtcGreen.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = minOf(size.width, size.height) * 0.45f
                    val rangeNm = 120f

                    // Concentric range rings (30 / 60 / 90 / 120 NM)
                    for (i in 1..4) {
                        drawCircle(
                            color = AtcGreen.copy(alpha = 0.25f),
                            radius = maxR * i / 4f,
                            center = Offset(cx, cy),
                            style = Stroke(1.2f)
                        )
                    }
                    // Crosshairs
                    drawLine(AtcGreen.copy(alpha = 0.22f), Offset(cx - maxR, cy), Offset(cx + maxR, cy), 1f)
                    drawLine(AtcGreen.copy(alpha = 0.22f), Offset(cx, cy - maxR), Offset(cx, cy + maxR), 1f)

                    // Rotating sweep beam
                    val sweepRad = (sweepDeg - 90f) * (PI / 180.0)
                    drawLine(
                        color = AtcGreen.copy(alpha = 0.85f),
                        start = Offset(cx, cy),
                        end = Offset(cx + (cos(sweepRad) * maxR).toFloat(), cy + (sin(sweepRad) * maxR).toFloat()),
                        strokeWidth = 2.5f
                    )
                    // CYFC center dot
                    drawCircle(AtcAmber, 4.5f, Offset(cx, cy))

                    // Plot live aircraft blips + heading vectors
                    aircraft.forEachIndexed { idx, ac ->
                        val frac = (ac.distanceNm.toFloat() / rangeNm).coerceIn(0.03f, 0.96f)
                        val brgRad = (ac.bearingDeg - 90.0) * (PI / 180.0)
                        val px = cx + (cos(brgRad) * maxR * frac).toFloat()
                        val py = cy + (sin(brgRad) * maxR * frac).toFloat()
                        val isSel = idx == selectedIdx
                        val col = if (isSel) AtcAmber else AtcGreen

                        // Heading vector
                        val trkRad = (ac.track - 90.0) * (PI / 180.0)
                        drawLine(
                            color = col,
                            start = Offset(px, py),
                            end = Offset(px + (cos(trkRad) * 18f).toFloat(), py + (sin(trkRad) * 18f).toFloat()),
                            strokeWidth = if (isSel) 2.5f else 1.5f
                        )
                        drawCircle(col, if (isSel) 6f else 4f, Offset(px, py))
                        if (isSel) {
                            drawCircle(AtcAmber, 12f, Offset(px, py), style = Stroke(1.8f))
                        }
                    }
                }

                // Corner Range Legend
                Text(
                    text = "RNG 120 NM • CYFC",
                    color = AtcGreen.copy(alpha = 0.8f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                )
                if (selected != null) {
                    Text(
                        text = "LOCKED: ${selected.flight}  FL${selected.altFt / 100}  ${selected.gsKt}KT  HDG ${selected.track}°",
                        color = AtcAmber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .background(Color(0xCC010A04), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // RIGHT: Aircraft Dossier Card (when OK pressed) OR Live Flight Strip Board
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xDD031409))
                    .border(1.5.dp, AtcGreen.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (loadingDetail) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("INTERROGATING TRANSPONDER...", color = AtcAmber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else if (lockedDetail != null) {
                    val d = lockedDetail!!
                    Text("AIRCRAFT DOSSIER • ${d.flight}", color = AtcAmber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    if (d.photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = d.photoUrl,
                            contentDescription = d.model,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(135.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.5.dp, AtcGreen, RoundedCornerShape(6.dp))
                        )
                    }
                    Text("${d.model} (${d.registration})", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("OPERATOR: ${d.operator}", color = AtcCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("ROUTE: ${d.origin} → ${d.destination}", color = AtcGreen, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 2)
                    Text("ETA: ${d.eta}  •  PAX CAP: ${if (d.passengers > 0) "~${d.passengers}" else "N/A"}", color = AtcAmber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(d.funFact, color = Color(0xFFD1FAE5), fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 3)
                    Spacer(Modifier.weight(1f))
                    Text("PRESS UP/DOWN TO RETURN TO SCOPE LIST", color = AtcGreen.copy(alpha = 0.7f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                } else {
                    Text("ACTIVE FLIGHT STRIPS (PRESS OK FOR PHOTO & ROUTE)", color = AtcCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    if (aircraft.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (live) "CLEAR SKIES OVER CYFC" else "CONNECTING TO 192.168.1.27 SKYAWARE...",
                                color = AtcGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        aircraft.take(9).forEachIndexed { idx, ac ->
                            val isSel = idx == selectedIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSel) AtcGreenDim else Color(0x44000000), RoundedCornerShape(4.dp))
                                    .border(1.dp, if (isSel) AtcAmber else AtcGreen.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isSel) "▶ ${ac.flight}" else ac.flight,
                                    color = if (isSel) AtcAmber else AtcGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "${ac.altFt}ft • ${ac.gsKt}kt • ${ac.distanceNm}nm",
                                    color = Color(0xFFD1FAE5),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
