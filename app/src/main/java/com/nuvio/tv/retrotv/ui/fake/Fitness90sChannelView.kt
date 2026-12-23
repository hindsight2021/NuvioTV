package com.nuvio.tv.retrotv.ui.fake

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.RetroBridgeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val NeonPink = Color(0xFFFF2E97)
private val NeonCyan = Color(0xFF00F0FF)
private val NeonYellow = Color(0xFFFFEA00)
private val NeonPurple = Color(0xFF2B064E)

data class AthleteStats(
    val name: String,
    val steps: Int,
    val activeKcal: Int,
    val exerciseMin: Int,
    val distanceKm: Double,
    val flights: Int,
    val restingHr: Int,
    val hrv: Int,
    val vo2Max: Double
)

data class FitnessSnapshot(
    val live: Boolean = false,
    val leaderBanner: String = "KEEP FIT AND HAVE FUN, KINGSCLEAR!",
    val mikePoints: Int = 0,
    val chrisPoints: Int = 0,
    val mike: AthleteStats = AthleteStats("MIKE", 6420, 485, 42, 4.8, 9, 62, 48, 41.2),
    val chris: AthleteStats = AthleteStats("CHRIS", 7150, 520, 48, 5.4, 14, 59, 52, 43.0),
    val quotes: List<String> = listOf("BODYBREAK WITH HAL JOHNSON & JOANNE McLEOD — KEEP FIT AND HAVE FUN!")
)

private suspend fun fetchFitnessSnapshot(): FitnessSnapshot = withContext(Dispatchers.IO) {
    val base = RetroBridgeConfig.baseUrl
    runCatching {
        val conn = (URL("$base/api/lan/retrotv/fitness").openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 5000
        }
        val j = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        fun parseAthlete(o: JSONObject) = AthleteStats(
            name = o.optString("name"),
            steps = o.optInt("steps"),
            activeKcal = o.optInt("active_kcal"),
            exerciseMin = o.optInt("exercise_min"),
            distanceKm = o.optDouble("distance_km"),
            flights = o.optInt("flights"),
            restingHr = o.optInt("resting_hr"),
            hrv = o.optInt("hrv"),
            vo2Max = o.optDouble("vo2_max")
        )
        val qArr = j.optJSONArray("motivational_quotes")
        val quotes = buildList {
            if (qArr != null) for (i in 0 until qArr.length()) add(qArr.getString(i))
        }
        FitnessSnapshot(
            live = j.optBoolean("live", false),
            leaderBanner = j.optString("leader_banner", "KEEP FIT AND HAVE FUN!"),
            mikePoints = j.optInt("mike_points", 0),
            chrisPoints = j.optInt("chris_points", 0),
            mike = parseAthlete(j.getJSONObject("mike")),
            chris = parseAthlete(j.getJSONObject("chris")),
            quotes = quotes.ifEmpty { listOf("KEEP FIT AND HAVE FUN, KINGSCLEAR!") }
        )
    }.getOrDefault(FitnessSnapshot())
}

/**
 * Plays an energetic 1988 Canadian TV BodyBreak synth-brass intro jingle (~4.5s)
 * before the 80s announcer delivers Chris & Mike's live health and fitness rundown!
 */
private suspend fun playBodyBreak80sThemeJingle() = withContext(Dispatchers.IO) {
    runCatching {
        val sampleRate = 22050
        // Upbeat 80s Canadian TV fitness fanfare notes (Hz, durationSec)
        val notes = listOf(
            523.25 to 0.16, 659.25 to 0.16, 783.99 to 0.22, 1046.50 to 0.32,
            0.0 to 0.08,
            880.00 to 0.16, 783.99 to 0.16, 659.25 to 0.22, 783.99 to 0.36,
            0.0 to 0.08,
            587.33 to 0.16, 739.99 to 0.16, 880.00 to 0.22, 1174.66 to 0.30,
            1046.50 to 0.16, 987.77 to 0.16, 1046.50 to 0.55
        )
        val totalSamples = notes.sumOf { (sampleRate * it.second).toInt() }
        val pcm = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, dur) in notes) {
            val count = (sampleRate * dur).toInt()
            for (i in 0 until count) {
                if (cursor >= totalSamples) break
                val t = i.toDouble() / sampleRate.toDouble()
                val env = when {
                    i < 300 -> i / 300.0
                    i > count - 600 -> ((count - i).coerceAtLeast(0)) / 600.0
                    else -> 1.0
                }
                val sample = if (freq > 0.0) {
                    // 80s FM brass-synth harmonic stack + octave bass punch
                    val lead = sin(2.0 * PI * freq * t) * 0.55 +
                        sin(2.0 * PI * freq * 2.0 * t) * 0.25 +
                        sin(2.0 * PI * freq * 3.0 * t) * 0.10
                    val bass = sin(2.0 * PI * (freq * 0.5) * t) * 0.28
                    ((lead + bass) * env * 6200.0).toInt().coerceIn(-32767, 32767)
                } else 0
                pcm[cursor++] = sample.toShort()
            }
        }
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
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        delay(((totalSamples.toLong() * 1000L) / sampleRate) + 150L)
        runCatching { track.stop(); track.release() }
    }
}

@Composable
fun Fitness90sChannelView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var data by remember { mutableStateOf(FitnessSnapshot()) }
    var quoteIdx by remember { mutableIntStateOf(0) }
    var announcerSpeaking by remember { mutableStateOf(false) }
    var themePlaying by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var hasAnnounced by remember { mutableStateOf(false) }
    var gridScroll by remember { mutableFloatStateOf(0f) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = engine?.setLanguage(Locale.CANADA)
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine?.setLanguage(Locale.US)
                }
                engine?.setSpeechRate(1.06f)
                engine?.setPitch(1.08f)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { announcerSpeaking = true }
                    override fun onDone(utteranceId: String?) { announcerSpeaking = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { announcerSpeaking = false }
                })
                ttsReady = true
            }
        }
        engine
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { tts?.stop(); tts?.shutdown() }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            data = fetchFitnessSnapshot()
            delay(30_000L)
        }
    }

    // Play the 80s BodyBreak theme jingle, then have our 80s announcer give Chris & Mike's live rundown!
    LaunchedEffect(ttsReady, data.live) {
        if (!ttsReady || hasAnnounced) return@LaunchedEffect
        hasAnnounced = true
        themePlaying = true
        playBodyBreak80sThemeJingle()
        themePlaying = false

        val chris = data.chris
        val mike = data.mike
        val leader = if (chris.steps >= mike.steps) chris else mike
        val challenger = if (leader == chris) mike else chris
        val gap = (leader.steps - challenger.steps).coerceAtLeast(0)
        val script = "Welcome to Body Break, with Hal Johnson and Joanne McLeod! " +
            "Let's check in on Chris and Mike's health and fitness rundown in Kingsclear! " +
            "Right now, ${leader.name} is leading the charge with ${leader.steps} steps, ${leader.activeKcal} active calories burned, and ${leader.exerciseMin} exercise minutes! " +
            "${challenger.name} is hot on the heels with ${challenger.steps} steps and ${challenger.activeKcal} calories — just $gap steps behind! " +
            "Chris has a resting heart rate of ${chris.restingHr} and Mike is clocking ${mike.restingHr}. " +
            "Until next time, Chris and Mike: Keep Fit, and Have Fun!"
        runCatching {
            tts?.speak(script, TextToSpeech.QUEUE_FLUSH, null, "bodybreak_rundown")
        }
    }

    LaunchedEffect(Unit) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                gridScroll = ((now - startNs) / 1_000_000_000f) % 10f
            }
        }
    }

    LaunchedEffect(data.quotes.size) {
        while (true) {
            delay(7000L)
            if (data.quotes.isNotEmpty()) quoteIdx = (quoteIdx + 1) % data.quotes.size
        }
    }

    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF1A0336), NeonPurple, Color(0xFF0A0218))))
    ) {
        // Subtle animated 1988 neon synthwave horizon grid behind cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val step = 36f
            val offset = (gridScroll * 24f) % step
            var y = offset
            while (y < h) {
                drawLine(NeonPink.copy(alpha = 0.08f), Offset(0f, y), Offset(w, y), 1f)
                y += step
            }
            var x = 0f
            while (x < w) {
                drawLine(NeonCyan.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, h), 1f)
                x += step * 1.5f
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 80s BodyBreak with Hal Johnson & Joanne McLeod Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(NeonPink, Color(0xFF7B1FA2), NeonCyan)), RoundedCornerShape(6.dp))
                    .border(2.dp, NeonYellow, RoundedCornerShape(6.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "BODYBREAK '88 • WITH HAL JOHNSON & JOANNE McLEOD",
                        color = Color.White,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                    Text(
                        text = when {
                            themePlaying -> "♪ PLAYING BODYBREAK '88 SYNTH THEME... GET READY CHRIS & MIKE! ♪"
                            announcerSpeaking -> "🎙 ANNOUNCER LIVE: CHRIS & MIKE HEALTH RUNDOWN ON AIR!"
                            else -> data.leaderBanner
                        },
                        color = NeonYellow,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
                Text(
                    text = if (data.live) "● LIVE HA" else "● 80s STUDIO",
                    color = Color(0xFF090418),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .background(NeonYellow, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Head-to-Head Athlete Cards (MIKE in Electric Cyan vs CHRIS in Hot Neon Pink)
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AthleteCard(
                    athlete = data.mike,
                    points = data.mikePoints,
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                AthleteCard(
                    athlete = data.chris,
                    points = data.chrisPoints,
                    accent = NeonPink,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // Bottom 80s BodyBreak Motivational Ticker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC090418), RoundedCornerShape(4.dp))
                    .border(1.5.dp, NeonYellow, RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "★ ${data.quotes.getOrElse(quoteIdx) { "KEEP FIT AND HAVE FUN!" }} ★",
                    color = NeonYellow,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun AthleteCard(
    athlete: AthleteStats,
    points: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC120526))
            .border(2.dp, accent, RoundedCornerShape(8.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = athlete.name,
                color = accent,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                fontSize = 26.sp
            )
            Text(
                text = "$points PTS",
                color = Color.Black,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                modifier = Modifier
                    .background(NeonYellow, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FitStatRow("STEPS TODAY", "${athlete.steps}", accent)
            FitStatRow("ACTIVE ENERGY", "${athlete.activeKcal} kcal", accent)
            FitStatRow("EXERCISE", "${athlete.exerciseMin} min", accent)
            FitStatRow("DISTANCE", "${athlete.distanceKm} km", accent)
            FitStatRow("FLIGHTS CLIMBED", "${athlete.flights}", accent)
            FitStatRow("RESTING HR / HRV", "${athlete.restingHr} bpm • ${athlete.hrv} ms", Color(0xFFE2E8F0))
            FitStatRow("VO2 MAX", "${athlete.vo2Max}", NeonYellow)
        }

        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun FitStatRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFFCBD5E1),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 12.sp
        )
    }
}
