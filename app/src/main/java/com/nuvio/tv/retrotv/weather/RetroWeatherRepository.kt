package com.nuvio.tv.retrotv.weather

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class RetroOutdoorWeather(
    val condition: String = "Light Snow",
    val tempC: Double = -1.5,
    val tempF: Double = 29.3,
    val feelsLikeC: Double = -5.0,
    val dewPointC: Double? = -4.6,
    val humidityPct: Int? = 78,
    val pressureHpa: Double? = 1028.0,
    val windKmh: Double = 9.0,
    val windDir: String = "NE",
    val windGustKmh: Double? = null,
    val visibilityKm: Double? = 16.1,
    val aqhi: Double? = 1.7,
    val highC: Double? = 1.0,
    val lowC: Double? = -6.0,
    val normalHighC: Double? = 0.0,
    val normalLowC: Double? = -10.0,
    val dailyRainMm: Double = 0.0,
    val weeklyRainMm: Double = 0.0,
    val drivewayTempC: Double? = null
)

data class RetroIndoorZone(
    val name: String,
    val mode: String,
    val tempC: Double,
    val targetC: Double?,
    val humidityPct: Int?
)

data class RetroIndoorClimate(
    val tempC: Double = 23.0,
    val humidityPct: Int = 32,
    val zones: List<RetroIndoorZone> = emptyList()
)

data class RetroWeatherBrain(
    val alertLevel: String = "NORMAL",
    val confidencePct: Int = 80,
    val storm1hPct: Int = 10,
    val storm24hPct: Int = 25,
    val storm48hPct: Int = 35,
    val rain24hPct: Int = 40,
    val lightning1hPct: Int = 0,
    val lightning60km: Int = 0,
    val ecccAlert: String = "No active Environment Canada alerts.",
    val explanation: String = "",
    val winterSummary: String = "",
    val aiSynopsis: String = ""
)

data class RetroForecastDay(
    val day: String,
    val condition: String,
    val conditionCode: String,
    val highC: Double?,
    val lowC: Double?,
    val popPct: Int
)

data class RetroAstronomy(
    val sunState: String = "below_horizon",
    val sunrise: String = "7:53 AM",
    val sunset: String = "4:44 PM",
    val moonPhase: String = "Waning Crescent"
)

data class RetroLiveWeather(
    val updatedAtSec: Long = 0L,
    val live: Boolean = false,
    val stationName: String = "THE WEATHER NETWORK • FREDERICTON, NB",
    val hostName: String = "Liam MacLeod",
    val hostTitle: String = "Chief Meteorologist",
    val outdoor: RetroOutdoorWeather = RetroOutdoorWeather(),
    val indoor: RetroIndoorClimate = RetroIndoorClimate(),
    val weatherBrain: RetroWeatherBrain = RetroWeatherBrain(),
    val astronomy: RetroAstronomy = RetroAstronomy(),
    val dailyForecast: List<RetroForecastDay> = emptyList(),
    val tickerItems: List<String> = emptyList(),
    val hostSegments: List<String> = emptyList(),
    val radarFrederictonUrl: String? = null,
    val radarGuruUrls: List<String> = emptyList(),
    val narrationUrl: String? = null
)

/**
 * Fetches live Home Assistant weather, indoor climate, Environment Canada forecast,
 * KCR Weather Brain ML outlook, live Doppler radar URLs, and Canadian meteorologist
 * narration audio from the local LAN Nuvio bridge (CT 111 at 192.168.1.31:8080).
 */
@Singleton
class RetroWeatherRepository @Inject constructor() {

    companion object {
        private const val TAG = "RetroWeatherRepo"
        private const val LAN_BRIDGE_BASE = "http://192.168.1.31:8080"
        private const val CACHE_TTL_MS = 55_000L
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cached: RetroLiveWeather? = null

    @Volatile
    private var cachedAtMs: Long = 0L

    suspend fun fetchLiveWeather(force: Boolean = false): RetroLiveWeather? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val hit = cached
        if (!force && hit != null && (now - cachedAtMs) < CACHE_TTL_MS) {
            return@withContext hit
        }

        val req = Request.Builder()
            .url("$LAN_BRIDGE_BASE/api/lan/retrotv/weather")
            .header("Accept", "application/json")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                parsePayload(JSONObject(body))
            }
        }.onFailure {
            Log.w(TAG, "LAN Weather Network fetch unavailable: ${it.message}")
        }.getOrNull()?.also { parsed ->
            cached = parsed
            cachedAtMs = System.currentTimeMillis()
        } ?: hit
    }

    private fun resolveUrl(pathOrUrl: String?): String? {
        if (pathOrUrl.isNullOrBlank()) return null
        return if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) {
            pathOrUrl
        } else {
            "$LAN_BRIDGE_BASE$pathOrUrl"
        }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) runCatching { getDouble(key) }.getOrNull() else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) runCatching { getInt(key) }.getOrNull() else null

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i, "").trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }

    private fun parsePayload(root: JSONObject): RetroLiveWeather {
        val host = root.optJSONObject("host")
        val outObj = root.optJSONObject("outdoor")
        val inObj = root.optJSONObject("indoor")
        val brainObj = root.optJSONObject("weather_brain")
        val astroObj = root.optJSONObject("astronomy")
        val radarObj = root.optJSONObject("radar_urls")

        val outdoor = if (outObj != null) {
            RetroOutdoorWeather(
                condition = outObj.optString("condition", "Cloudy"),
                tempC = outObj.optDouble("temp_c", 0.0),
                tempF = outObj.optDouble("temp_f", 32.0),
                feelsLikeC = outObj.optDouble("feels_like_c", outObj.optDouble("temp_c", 0.0)),
                dewPointC = outObj.optDoubleOrNull("dew_point_c"),
                humidityPct = outObj.optIntOrNull("humidity_pct"),
                pressureHpa = outObj.optDoubleOrNull("pressure_hpa"),
                windKmh = outObj.optDouble("wind_kmh", 0.0),
                windDir = outObj.optString("wind_dir", "VAR"),
                windGustKmh = outObj.optDoubleOrNull("wind_gust_kmh"),
                visibilityKm = outObj.optDoubleOrNull("visibility_km"),
                aqhi = outObj.optDoubleOrNull("aqhi"),
                highC = outObj.optDoubleOrNull("high_c"),
                lowC = outObj.optDoubleOrNull("low_c"),
                normalHighC = outObj.optDoubleOrNull("normal_high_c"),
                normalLowC = outObj.optDoubleOrNull("normal_low_c"),
                dailyRainMm = outObj.optDouble("daily_rain_mm", 0.0),
                weeklyRainMm = outObj.optDouble("weekly_rain_mm", 0.0),
                drivewayTempC = outObj.optDoubleOrNull("driveway_temp_c")
            )
        } else {
            RetroOutdoorWeather()
        }

        val zonesArr = inObj?.optJSONArray("zones")
        val zones = buildList {
            if (zonesArr != null) {
                for (i in 0 until zonesArr.length()) {
                    val z = zonesArr.optJSONObject(i) ?: continue
                    val tc = z.optDoubleOrNull("temp_c") ?: continue
                    add(
                        RetroIndoorZone(
                            name = z.optString("name", "Room"),
                            mode = z.optString("mode", "AUTO"),
                            tempC = tc,
                            targetC = z.optDoubleOrNull("target_c"),
                            humidityPct = z.optIntOrNull("humidity_pct")
                        )
                    )
                }
            }
        }
        val indoor = RetroIndoorClimate(
            tempC = inObj?.optDouble("temp_c", 22.0) ?: 22.0,
            humidityPct = inObj?.optInt("humidity_pct", 35) ?: 35,
            zones = zones
        )

        val brain = if (brainObj != null) {
            RetroWeatherBrain(
                alertLevel = brainObj.optString("alert_level", "NORMAL"),
                confidencePct = brainObj.optInt("confidence_pct", 80),
                storm1hPct = brainObj.optInt("storm_1h_pct", 0),
                storm24hPct = brainObj.optInt("storm_24h_pct", 0),
                storm48hPct = brainObj.optInt("storm_48h_pct", 0),
                rain24hPct = brainObj.optInt("rain_24h_pct", 0),
                lightning1hPct = brainObj.optInt("lightning_1h_pct", 0),
                lightning60km = brainObj.optInt("lightning_60km", 0),
                ecccAlert = brainObj.optString("eccc_alert", "No active alerts."),
                explanation = brainObj.optString("explanation", ""),
                winterSummary = brainObj.optString("winter_summary", ""),
                aiSynopsis = brainObj.optString("ai_synopsis", "")
            )
        } else {
            RetroWeatherBrain()
        }

        val astro = if (astroObj != null) {
            RetroAstronomy(
                sunState = astroObj.optString("sun_state", "below_horizon"),
                sunrise = astroObj.optString("sunrise", "--:--"),
                sunset = astroObj.optString("sunset", "--:--"),
                moonPhase = astroObj.optString("moon_phase", "Waning Crescent")
            )
        } else {
            RetroAstronomy()
        }

        val dailyArr = root.optJSONArray("daily_forecast")
        val daily = buildList {
            if (dailyArr != null) {
                for (i in 0 until dailyArr.length()) {
                    val d = dailyArr.optJSONObject(i) ?: continue
                    add(
                        RetroForecastDay(
                            day = d.optString("day", "DAY"),
                            condition = d.optString("condition", "Cloudy"),
                            conditionCode = d.optString("condition_code", "cloudy"),
                            highC = d.optDoubleOrNull("high_c"),
                            lowC = d.optDoubleOrNull("low_c"),
                            popPct = d.optInt("pop_pct", 0)
                        )
                    )
                }
            }
        }

        val guruUrls = listOfNotNull(
            resolveUrl(radarObj?.optString("guru_t0")),
            resolveUrl(radarObj?.optString("guru_t1")),
            resolveUrl(radarObj?.optString("guru_t2"))
        )

        return RetroLiveWeather(
            updatedAtSec = root.optLong("updated_at", System.currentTimeMillis() / 1000L),
            live = root.optBoolean("live", false),
            stationName = root.optString("station_name", "THE WEATHER NETWORK • FREDERICTON, NB"),
            hostName = host?.optString("name", "Liam MacLeod") ?: "Liam MacLeod",
            hostTitle = host?.optString("title", "Chief Meteorologist") ?: "Chief Meteorologist",
            outdoor = outdoor,
            indoor = indoor,
            weatherBrain = brain,
            astronomy = astro,
            dailyForecast = daily,
            tickerItems = root.optJSONArray("ticker_items").toStringList(),
            hostSegments = root.optJSONArray("host_segments").toStringList(),
            radarFrederictonUrl = resolveUrl(radarObj?.optString("fredericton_gif")),
            radarGuruUrls = guruUrls,
            narrationUrl = resolveUrl(root.optString("narration_url"))
        )
    }
}

/**
 * Plays the live Canadian meteorologist MP3 narration over the WeatherScan jazz loop,
 * respecting Retro TV's internal volume independently from Shield TV / TV system volume.
 */
class RetroWeatherHostAudio {
    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var currentVolume: Float = 0.85f

    fun start(
        url: String,
        volume: Float,
        onSpeakingChanged: (Boolean) -> Unit
    ) {
        stop()
        currentVolume = volume.coerceIn(0f, 1f)
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { player ->
                    val v = currentVolume
                    player.setVolume(v, v)
                    onSpeakingChanged(true)
                    player.start()
                }
                setOnCompletionListener {
                    onSpeakingChanged(false)
                }
                setOnErrorListener { _, _, _ ->
                    onSpeakingChanged(false)
                    true
                }
                prepareAsync()
            }
            synchronized(lock) {
                mediaPlayer = mp
            }
        }.onFailure {
            onSpeakingChanged(false)
        }
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        currentVolume = v
        synchronized(lock) {
            runCatching { mediaPlayer?.setVolume(v, v) }
        }
    }

    fun stop() {
        val old = synchronized(lock) {
            val p = mediaPlayer
            mediaPlayer = null
            p
        }
        if (old != null) {
            runCatching {
                if (old.isPlaying) old.stop()
            }
            runCatching { old.release() }
        }
    }
}
