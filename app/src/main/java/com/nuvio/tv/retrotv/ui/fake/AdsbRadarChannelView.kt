package com.nuvio.tv.retrotv.ui.fake

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AtcBg = Color(0xFF020B08)
private val AtcGreen = Color(0xFF39FF14)
private val AtcAmber = Color(0xFFFFD54F)
private val AtcCyan = Color(0xFF00E5FF)
private val AtcLandFill = Color(0xFF0B2A1E)
private val AtcLandStroke = Color(0xFF22C55E)

private const val HOME_LAT = 45.9636
private const val HOME_LON = -66.6431
private val RADAR_RANGES_NM = listOf(60.0, 120.0, 200.0, 300.0)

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

private data class AirlineVisual(
    val name: String,
    val badge: String,
    val color: Color
)

private fun resolveAirlineVisual(callsign: String): AirlineVisual {
    val cs = callsign.trim().uppercase(Locale.US)
    return when {
        cs.startsWith("ACA") -> AirlineVisual("Air Canada", "AC", Color(0xFFD32F2F))
        cs.startsWith("JZA") -> AirlineVisual("Air Canada Jazz", "QK", Color(0xFFEF4444))
        cs.startsWith("ROU") -> AirlineVisual("Air Canada Rouge", "RV", Color(0xFFB71C1C))
        cs.startsWith("WJA") || cs.startsWith("WEN") -> AirlineVisual("WestJet", "WS", Color(0xFF00ACC1))
        cs.startsWith("POE") -> AirlineVisual("Porter Airlines", "PD", Color(0xFF3B82F6))
        cs.startsWith("PVL") -> AirlineVisual("PAL Airlines", "PB", Color(0xFF2563EB))
        cs.startsWith("FLE") -> AirlineVisual("Flair Airlines", "F8", Color(0xFF84CC16))
        cs.startsWith("TSC") -> AirlineVisual("Air Transat", "TS", Color(0xFF1D4ED8))
        cs.startsWith("CJT") -> AirlineVisual("Cargojet", "W8", Color(0xFFF59E0B))
        cs.startsWith("FDX") -> AirlineVisual("FedEx Express", "FX", Color(0xFF7C3AED))
        cs.startsWith("UPS") -> AirlineVisual("UPS Airlines", "5X", Color(0xFFD97706))
        cs.startsWith("DAL") -> AirlineVisual("Delta Air Lines", "DL", Color(0xFFDC2626))
        cs.startsWith("UAL") -> AirlineVisual("United Airlines", "UA", Color(0xFF0284C7))
        cs.startsWith("AAL") -> AirlineVisual("American Airlines", "AA", Color(0xFF64748B))
        cs.startsWith("BAW") -> AirlineVisual("British Airways", "BA", Color(0xFF1E3A8A))
        cs.startsWith("DLH") -> AirlineVisual("Lufthansa", "LH", Color(0xFFEAB308))
        cs.startsWith("AFR") -> AirlineVisual("Air France", "AF", Color(0xFF1D4ED8))
        cs.startsWith("KLM") -> AirlineVisual("KLM Royal Dutch", "KL", Color(0xFF0EA5E9))
        cs.startsWith("CFC") -> AirlineVisual("Royal Canadian Air Force", "RCAF", Color(0xFF10B981))
        else -> AirlineVisual("Private / Charter", cs.take(3).ifBlank { "FLT" }, Color(0xFF475569))
    }
}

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

private suspend fun fetchPlanespottersPhoto(hex: String): Pair<String, String> = withContext(Dispatchers.IO) {
    if (hex.isBlank()) return@withContext "" to ""
    runCatching {
        val conn = (URL("https://api.planespotters.net/pub/photos/hex/${hex.trim().lowercase()}").openConnection() as HttpURLConnection).apply {
            connectTimeout = 3500
            readTimeout = 4500
            setRequestProperty("User-Agent", "NuvioTV/1.0")
        }
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val first = json.optJSONArray("photos")?.optJSONObject(0) ?: return@runCatching "" to ""
        val url = first.optJSONObject("thumbnail_large")?.optString("src").orEmpty()
            .ifBlank { first.optJSONObject("thumbnail")?.optString("src").orEmpty() }
        val photog = first.optString("photographer", "")
        url to photog
    }.getOrDefault("" to "")
}

private suspend fun fetchAdsbDetail(ac: AdsbAircraft): AdsbAircraftDetail = withContext(Dispatchers.IO) {
    val base = RetroBridgeConfig.baseUrl
    val backendDetail = runCatching {
        val qFlight = URLEncoder.encode(ac.flight, "UTF-8")
        val url = "$base/api/lan/retrotv/adsb/aircraft/${ac.hex}?flight=$qFlight&lat=${ac.lat}&lon=${ac.lon}&gs_kt=${ac.gsKt}"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 7000
        }
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        AdsbAircraftDetail(
            hex = json.optString("hex", ac.hex),
            flight = json.optString("flight", ac.flight),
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

    val airline = resolveAirlineVisual(ac.flight)
    val photoPair = if (backendDetail?.photoUrl.isNullOrBlank()) {
        fetchPlanespottersPhoto(ac.hex)
    } else {
        backendDetail!!.photoUrl to backendDetail.photographer
    }

    AdsbAircraftDetail(
        hex = backendDetail?.hex?.ifBlank { ac.hex } ?: ac.hex,
        flight = backendDetail?.flight?.ifBlank { ac.flight } ?: ac.flight,
        registration = backendDetail?.registration.orEmpty().ifBlank { "HEX ${ac.hex.uppercase()}" },
        model = backendDetail?.model.orEmpty().ifBlank { "Commercial / Maritime Traffic" },
        operator = backendDetail?.operator.orEmpty().ifBlank { airline.name },
        origin = backendDetail?.origin.orEmpty().ifBlank { "Maritimes Corridor" },
        destination = backendDetail?.destination.orEmpty().ifBlank { "En Route" },
        eta = backendDetail?.eta.orEmpty().ifBlank { "${ac.gsKt} KT GS" },
        passengers = backendDetail?.passengers ?: 0,
        funFact = backendDetail?.funFact.orEmpty().ifBlank {
            "Cruising at FL${(ac.altFt / 100).coerceAtLeast(0)} (${ac.altFt} ft), ${String.format(Locale.US, "%.1f", ac.distanceNm)} NM from Fredericton CYFC."
        },
        photoUrl = photoPair.first,
        photographer = photoPair.second
    )
}

// Simplified accurate Maritime Provinces coastline polygons (lat, lon)
private val NB_COASTLINE = listOf(
    47.99 to -66.68, 48.07 to -66.35, 47.76 to -65.65, 47.82 to -64.50,
    47.05 to -64.95, 46.23 to -64.52, 46.15 to -63.80, 45.85 to -64.35,
    45.55 to -64.95, 45.25 to -66.06, 45.05 to -67.05, 45.65 to -67.80,
    47.20 to -67.95, 47.45 to -68.95, 47.99 to -66.68
)

private val NS_COASTLINE = listOf(
    45.85 to -64.35, 45.90 to -63.40, 45.65 to -61.40, 46.95 to -60.50,
    45.95 to -59.80, 45.20 to -61.00, 44.65 to -63.57, 43.45 to -65.60,
    44.10 to -66.20, 44.75 to -65.70, 45.35 to -64.95, 45.85 to -64.35
)

private val PEI_COASTLINE = listOf(
    47.05 to -64.00, 46.45 to -62.00, 46.00 to -62.55, 46.24 to -63.13,
    46.50 to -64.35, 47.05 to -64.00
)

private val MARITIME_AIRPORTS = listOf(
    Triple("CYFC", 45.87, -66.53),
    Triple("CYSJ", 45.32, -65.89),
    Triple("CYQM", 46.11, -64.68),
    Triple("CYHZ", 44.88, -63.51),
    Triple("CYYG", 46.29, -63.12),
    Triple("CYSL", 47.16, -67.83)
)

/**
 * CH 83: CYFC FREDERICTON ATC — Live 1090 MHz ADS-B Radar Scope (Complete Overhaul).
 *
 * - Full D-pad control without accidental Guide triggers:
 *   UP/DOWN = select aircraft | LEFT/RIGHT = zoom range (60/120/200/300 NM)
 *   OK = open/refresh Aircraft Photo & Flight Dossier | BACK = close dossier or open Guide
 * - Crisp Maritime Provinces (NB / NS / PEI) coastline vector map with airport beacons.
 * - Real aircraft photography via Planespotters.net + Airline livery badges + rotated plane icons.
 * - Gentle atmospheric 1980s ATC synth-radar ambient audio bed.
 */
@Composable
fun AdsbRadarChannelView(
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    var live by remember { mutableStateOf(false) }
    var aircraft by remember { mutableStateOf<List<AdsbAircraft>>(emptyList()) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var rangeIdx by remember { mutableIntStateOf(1) } // default 120 NM
    var lockedDetail by remember { mutableStateOf<AdsbAircraftDetail?>(null) }
    var loadingDetail by remember { mutableStateOf(false) }
    var sweepDeg by remember { mutableFloatStateOf(0f) }
    var ambientMuted by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val rangeNm = RADAR_RANGES_NM[rangeIdx]

    // First Back press closes locked aircraft dossier; second Back bubbles to RetroTvScreen -> Guide!
    BackHandler(enabled = lockedDetail != null) {
        lockedDetail = null
    }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) {
            delay(80L)
            runCatching { focusRequester.requestFocus() }
        }
    }

    // Gentle synthesized retro ATC radar ambient synth pad + soft ping
    DisposableEffect(ambientMuted) {
        val job = if (!ambientMuted) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val sampleRate = 22050
                    val bufSamples = sampleRate / 5 // 200ms chunks
                    val buf = ShortArray(bufSamples)
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufSamples * 4)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    track.play()
                    var sampleIdx = 0L
                    try {
                        while (isActive) {
                            for (i in 0 until bufSamples) {
                                val t = sampleIdx.toDouble() / sampleRate.toDouble()
                                // Warm 1980s space-radar synth chord (D2 + A2 + F#3) + subtle 4s sonar ping
                                val pad = (sin(2.0 * PI * 73.42 * t) * 0.35 +
                                    sin(2.0 * PI * 110.0 * t) * 0.25 +
                                    sin(2.0 * PI * 185.0 * t) * 0.14) * (0.7 + 0.3 * sin(2.0 * PI * 0.15 * t))
                                val pingCycle = t % 4.0
                                val ping = if (pingCycle < 0.14) {
                                    val env = (1.0 - pingCycle / 0.14)
                                    sin(2.0 * PI * 1320.0 * t) * env * env * 0.45
                                } else 0.0
                                val v = ((pad + ping) * 1400.0).toInt().coerceIn(-32767, 32767)
                                buf[i] = v.toShort()
                                sampleIdx++
                            }
                            track.write(buf, 0, bufSamples)
                        }
                    } finally {
                        runCatching { track.stop(); track.release() }
                    }
                }
            }
        } else null
        onDispose { job?.cancel() }
    }

    // Poll live ADS-B traffic every 6 seconds
    LaunchedEffect(Unit) {
        while (true) {
            val (isLive, list) = fetchAdsbSnapshot()
            live = isLive
            aircraft = list
            if (list.isNotEmpty() && selectedIdx >= list.size) {
                selectedIdx = 0
            }
            delay(6000L)
        }
    }

    // Keep flight strip scrolled to selected aircraft
    LaunchedEffect(selectedIdx, aircraft.size) {
        if (aircraft.isNotEmpty() && selectedIdx in aircraft.indices) {
            runCatching { listState.animateScrollToItem(selectedIdx) }
        }
    }

    // Smooth 30fps phosphor radar sweep
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 33_000_000L) {
                    last = now
                    sweepDeg = (sweepDeg + 2.2f) % 360f
                }
            }
        }
    }

    val selected = aircraft.getOrNull(selectedIdx)

    fun inspectSelected() {
        selected?.let { ac ->
            loadingDetail = true
            scope.launch {
                lockedDetail = fetchAdsbDetail(ac)
                loadingDetail = false
            }
        }
    }

    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF010A07), AtcBg, Color(0xFF031710))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (aircraft.isNotEmpty()) {
                            selectedIdx = (selectedIdx - 1 + aircraft.size) % aircraft.size
                            if (lockedDetail != null) inspectSelected()
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (aircraft.isNotEmpty()) {
                            selectedIdx = (selectedIdx + 1) % aircraft.size
                            if (lockedDetail != null) inspectSelected()
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        rangeIdx = (rangeIdx - 1).coerceAtLeast(0)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        rangeIdx = (rangeIdx + 1).coerceAtMost(RADAR_RANGES_NM.lastIndex)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        inspectSelected()
                        true
                    }
                    else -> false
                }
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Top ATC Sector Header + Range Pill + Controls Guide
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xDD041C12), RoundedCornerShape(5.dp))
                .border(1.5.dp, AtcGreen, RoundedCornerShape(5.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (live) AtcGreen else AtcAmber))
                Column {
                    Text(
                        text = "CYFC • MARITIMES ATC RADAR SCOPE (1090 MHz ADS-B)",
                        color = AtcGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "▲▼ AIRCRAFT  •  ◄► ZOOM (${rangeNm.toInt()} NM)  •  OK = PHOTO & DOSSIER  •  BACK = GUIDE",
                        color = AtcAmber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0A3D28))
                        .border(1.dp, AtcCyan, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "RANGE: ${rangeNm.toInt()} NM  •  ${aircraft.size} TRACKS",
                        color = AtcCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // 2. Main Split Scope: Left 62% NB/Maritimes Radar Map | Right 38% Live Flight Strip + Dossier
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT: Crisp NB/NS/PEI Maritime Province Radar Scope
            Box(
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF02110C))
                    .border(2.dp, AtcGreen.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val maxR = minOf(w, h) * 0.46f

                    // Lat/Lon -> Screen projection centered on Fredericton CYFC
                    fun project(lat: Double, lon: Double): Offset {
                        val nmPerDegLat = 60.0
                        val nmPerDegLon = 60.0 * cos(Math.toRadians(HOME_LAT))
                        val dxNm = (lon - HOME_LON) * nmPerDegLon
                        val dyNm = (lat - HOME_LAT) * nmPerDegLat
                        val pxPerNm = maxR / rangeNm.toFloat()
                        return Offset(cx + (dxNm * pxPerNm).toFloat(), cy - (dyNm * pxPerNm).toFloat())
                    }

                    // Draw Maritime Province Coastlines (NB, NS, PEI) clearly!
                    listOf(NB_COASTLINE, NS_COASTLINE, PEI_COASTLINE).forEach { poly ->
                        val path = Path().apply {
                            poly.forEachIndexed { idx, (lat, lon) ->
                                val pt = project(lat, lon)
                                if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(path, AtcLandFill)
                        drawPath(path, AtcLandStroke.copy(alpha = 0.72f), style = Stroke(2.2f))
                    }

                    // Concentric ATC range rings & compass axes
                    for (ring in 1..4) {
                        drawCircle(
                            color = AtcGreen.copy(alpha = 0.25f),
                            radius = maxR * (ring / 4f),
                            center = Offset(cx, cy),
                            style = Stroke(1.3f)
                        )
                    }
                    drawLine(AtcGreen.copy(alpha = 0.18f), Offset(cx - maxR, cy), Offset(cx + maxR, cy), 1f)
                    drawLine(AtcGreen.copy(alpha = 0.18f), Offset(cx, cy - maxR), Offset(cx, cy + maxR), 1f)

                    // Glowing phosphor radar sweep wedge + beam
                    val sweepRad = Math.toRadians(sweepDeg.toDouble())
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.85f to Color.Transparent,
                            1f to AtcGreen.copy(alpha = 0.22f)
                        ),
                        startAngle = sweepDeg - 50f,
                        sweepAngle = 50f,
                        useCenter = true,
                        topLeft = Offset(cx - maxR, cy - maxR),
                        size = androidx.compose.ui.geometry.Size(maxR * 2f, maxR * 2f)
                    )
                    drawLine(
                        color = AtcGreen.copy(alpha = 0.85f),
                        start = Offset(cx, cy),
                        end = Offset(cx + (cos(sweepRad) * maxR).toFloat(), cy + (sin(sweepRad) * maxR).toFloat()),
                        strokeWidth = 2.5f
                    )

                    // Maritime Airport Beacons (CYFC, CYSJ, CYQM, CYHZ, CYYG, CYSL)
                    MARITIME_AIRPORTS.forEach { (code, lat, lon) ->
                        val pt = project(lat, lon)
                        if (pt.x in 8f..(w - 8f) && pt.y in 8f..(h - 8f)) {
                            val isHome = code == "CYFC"
                            drawCircle(
                                color = if (isHome) AtcAmber else AtcCyan.copy(alpha = 0.65f),
                                radius = if (isHome) 5.5f else 3.5f,
                                center = pt
                            )
                            if (isHome) {
                                drawCircle(AtcAmber.copy(alpha = 0.5f), 11f, pt, style = Stroke(1.5f))
                            }
                        }
                    }

                    // Live Aircraft Vector Silhouettes with Heading & Selection Reticle!
                    aircraft.forEachIndexed { idx, ac ->
                        if (ac.lat == 0.0 && ac.lon == 0.0) return@forEachIndexed
                        val pt = project(ac.lat, ac.lon)
                        if (pt.x !in 0f..w || pt.y !in 0f..h) return@forEachIndexed
                        val isSel = idx == selectedIdx
                        val airline = resolveAirlineVisual(ac.flight)
                        val iconColor = if (isSel) AtcAmber else airline.color

                        // Dashed heading vector line ahead of aircraft
                        val trackRad = Math.toRadians((ac.track - 90).toDouble())
                        val vecLen = if (isSel) 34f else 18f
                        drawLine(
                            color = iconColor.copy(alpha = if (isSel) 0.85f else 0.45f),
                            start = pt,
                            end = Offset(pt.x + (cos(trackRad) * vecLen).toFloat(), pt.y + (sin(trackRad) * vecLen).toFloat()),
                            strokeWidth = if (isSel) 2.2f else 1.3f,
                            cap = StrokeCap.Round
                        )

                        // Selection targeting reticle
                        if (isSel) {
                            drawCircle(AtcAmber, 16f, pt, style = Stroke(2.2f))
                            drawLine(AtcAmber, Offset(pt.x - 21f, pt.y), Offset(pt.x - 13f, pt.y), 2f)
                            drawLine(AtcAmber, Offset(pt.x + 13f, pt.y), Offset(pt.x + 21f, pt.y), 2f)
                            drawLine(AtcAmber, Offset(pt.x, pt.y - 21f), Offset(pt.x, pt.y - 13f), 2f)
                            drawLine(AtcAmber, Offset(pt.x, pt.y + 13f), Offset(pt.x, pt.y + 21f), 2f)
                        }

                        // Rotated airplane silhouette
                        drawAirplaneIcon(center = pt, headingDeg = ac.track.toFloat(), color = iconColor, scale = if (isSel) 1.35f else 0.95f)
                    }
                }

                // Province & Airport Legend Overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC02120B))
                        .border(1.dp, AtcLandStroke, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "NB • NS • PEI SECTOR  |  CYFC FREDERICTON CENTER",
                        color = AtcGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    )
                }

                if (selected != null) {
                    val airline = resolveAirlineVisual(selected.flight)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xDD041A12))
                            .border(1.dp, AtcAmber, RoundedCornerShape(5.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(airline.color)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = airline.badge,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "TARGET: ${selected.flight} (${airline.name})  •  ${selected.altFt} FT  •  ${selected.gsKt} KT  •  HDG ${selected.track}°",
                            color = AtcAmber,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // RIGHT: Aircraft Dossier Card (when OK pressed) + Scrollable Live Flight Strip
            Column(
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top: Aircraft Photo & Flight Dossier
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.48f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xDD031710))
                        .border(1.5.dp, if (lockedDetail != null) AtcAmber else AtcCyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(10.dp)
                ) {
                    val detail = lockedDetail
                    when {
                        loadingDetail -> {
                            Text(
                                text = "INTERROGATING TRANSPONDER & PLANESPOTTERS PHOTO...",
                                color = AtcAmber,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        detail != null -> {
                            val airline = resolveAirlineVisual(detail.flight)
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(airline.color)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(airline.badge, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                        }
                                        Text(
                                            text = "${detail.flight} • ${detail.operator}",
                                            color = AtcAmber,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = detail.registration,
                                        color = AtcCyan,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }

                                if (detail.photoUrl.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(RoundedCornerShape(4.dp))
                                            .border(1.dp, AtcGreen.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    ) {
                                        AsyncImage(
                                            model = detail.photoUrl,
                                            contentDescription = detail.model,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (detail.photographer.isNotBlank()) {
                                            Text(
                                                text = "📷 ${detail.photographer}",
                                                color = Color.White,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 8.5.sp,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .background(Color(0xAA000000))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "${detail.model}  •  ${detail.origin} → ${detail.destination}",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = detail.funFact,
                                    color = Color(0xFFA7F3D0),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        else -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "✈ SELECT FLIGHT & PRESS [OK]",
                                    color = AtcAmber,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Loads live Planespotters aircraft photo,\nairline livery, route & altitude dossier.",
                                    color = Color(0xFF94A3B8),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                // Bottom: Live ATC Flight Strip List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.52f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC02100B))
                        .border(1.dp, AtcGreen.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "LIVE MARITIMES FLIGHT STRIPS (${aircraft.size})",
                        color = AtcGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    if (aircraft.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (live) "CLEAR SKIES OVER FREDERICTON" else "SCANNING 1090 MHz RECEIVER...",
                                color = AtcAmber,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(aircraft) { idx, ac ->
                                val isSel = idx == selectedIdx
                                val airline = resolveAirlineVisual(ac.flight)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isSel) Color(0xFF14532D) else Color(0x5506291D))
                                        .border(
                                            width = if (isSel) 1.5.dp else 0.5.dp,
                                            color = if (isSel) AtcAmber else AtcGreen.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                        .clickable {
                                            selectedIdx = idx
                                            inspectSelected()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(airline.color)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(airline.badge, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 9.sp)
                                        }
                                        Column {
                                            Text(
                                                text = ac.flight,
                                                color = if (isSel) AtcAmber else Color.White,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = airline.name,
                                                color = Color(0xFF94A3B8),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 8.5.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "FL${(ac.altFt / 100).coerceAtLeast(0)} • ${ac.gsKt}KT",
                                            color = AtcCyan,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.0f NM", ac.distanceNm),
                                            color = AtcGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawAirplaneIcon(
    center: Offset,
    headingDeg: Float,
    color: Color,
    scale: Float
) {
    rotate(degrees = headingDeg, pivot = center) {
        val s = 8f * scale
        val planePath = Path().apply {
            // Fuselage nose -> tail
            moveTo(center.x, center.y - s * 1.4f)
            lineTo(center.x + s * 0.25f, center.y - s * 0.2f)
            // Right wing
            lineTo(center.x + s * 1.35f, center.y + s * 0.35f)
            lineTo(center.x + s * 1.35f, center.y + s * 0.65f)
            lineTo(center.x + s * 0.22f, center.y + s * 0.35f)
            // Right tail
            lineTo(center.x + s * 0.20f, center.y + s * 1.05f)
            lineTo(center.x + s * 0.65f, center.y + s * 1.30f)
            lineTo(center.x, center.y + s * 1.15f)
            // Left tail
            lineTo(center.x - s * 0.65f, center.y + s * 1.30f)
            lineTo(center.x - s * 0.20f, center.y + s * 1.05f)
            // Left wing
            lineTo(center.x - s * 0.22f, center.y + s * 0.35f)
            lineTo(center.x - s * 1.35f, center.y + s * 0.65f)
            lineTo(center.x - s * 1.35f, center.y + s * 0.35f)
            lineTo(center.x - s * 0.25f, center.y - s * 0.2f)
            close()
        }
        drawPath(planePath, color)
        drawPath(planePath, Color.White.copy(alpha = 0.8f), style = Stroke(1f))
    }
}
