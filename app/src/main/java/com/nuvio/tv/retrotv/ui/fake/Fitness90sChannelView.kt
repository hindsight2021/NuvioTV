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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.RetroBridgeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
    val leaderBanner: String = "FEEL THE BURN, KINGSCLEAR!",
    val mikePoints: Int = 0,
    val chrisPoints: Int = 0,
    val mike: AthleteStats = AthleteStats("MIKE", 6420, 485, 42, 4.8, 9, 62, 48, 41.2),
    val chris: AthleteStats = AthleteStats("CHRIS", 7150, 520, 48, 5.4, 14, 59, 52, 43.0),
    val quotes: List<String> = listOf("FEEL THE BURN, KINGSCLEAR! STEP-TOUCH, GRAPEVINE, HYDRATE!")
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
            leaderBanner = j.optString("leader_banner", "FEEL THE BURN!"),
            mikePoints = j.optInt("mike_points", 0),
            chrisPoints = j.optInt("chris_points", 0),
            mike = parseAthlete(j.getJSONObject("mike")),
            chris = parseAthlete(j.getJSONObject("chris")),
            quotes = quotes.ifEmpty { listOf("FEEL THE BURN, KINGSCLEAR!") }
        )
    }.getOrDefault(FitnessSnapshot())
}

@Composable
fun Fitness90sChannelView(modifier: Modifier = Modifier) {
    var data by remember { mutableStateOf(FitnessSnapshot()) }
    var quoteIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            data = fetchFitnessSnapshot()
            delay(30_000L)
        }
    }

    LaunchedEffect(data.quotes.size) {
        while (true) {
            delay(7000L)
            if (data.quotes.isNotEmpty()) quoteIdx = (quoteIdx + 1) % data.quotes.size
        }
    }

    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF1A0336), NeonPurple, Color(0xFF0A0218))))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 90s Neon Jazzercise / BodyBreak Header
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
                    text = "BODYBREAK '94 • NEON AEROBICS & HEALTH RIVALRY",
                    color = Color.White,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
                Text(
                    text = data.leaderBanner,
                    color = NeonYellow,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
            Text(
                text = if (data.live) "● LIVE HA" else "● DEMO",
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

        // Bottom 90s Fitness Guru Motivational Ticker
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
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x44FFFFFF), RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFE9D5FF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text(value, color = valueColor, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 14.sp)
    }
}
