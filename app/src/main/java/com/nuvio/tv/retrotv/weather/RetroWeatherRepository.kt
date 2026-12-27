package com.nuvio.tv.retrotv.weather

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.nuvio.tv.retrotv.cache.RetroAiChannelCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    val ecccAlertLevel: String = "NONE",
    val ecccAlertTitle: String = "",
    val ecccAlertIssued: String = "",
    val explanation: String = "",
    val winterSummary: String = "",
    val aiSynopsis: String = ""
)

data class RetroMaritimesCityTemp(
    val city: String,
    val prov: String,
    val tempC: Double?,
    val condition: String,
    val conditionCode: String,
    val xPct: Float,
    val yPct: Float
)

data class RetroWeatherNewsItem(
    val title: String,
    val summary: String,
    val imageUrl: String = ""
)

data class RetroWeatherRundownTurn(
    val startMs: Long,
    val endMs: Long,
    val slide: String,
    val action: String,
    val badge: String,
    val text: String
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

enum class RetroWeatherAlertSeverity {
    NONE,
    STATEMENT,
    WATCH,
    YELLOW_WARNING,
    WARNING
}

object RetroWeatherAlertPolicy {
    const val HOURLY_REPEAT_INTERVAL_MS = 3_600_000L
    const val WATCH_REPEAT_INTERVAL_MS = 600_000L
    const val YELLOW_WARNING_REPEAT_INTERVAL_MS = 300_000L

    fun classifyAlert(rawText: String?, alertLevel: String? = null): RetroWeatherAlertSeverity {
        val text = rawText?.trim().orEmpty()
        val level = alertLevel?.trim().orEmpty()
        val isNoAlert = text.isBlank() ||
            text.equals("none", ignoreCase = true) ||
            text.contains("no active", ignoreCase = true) ||
            text.contains("no alerts", ignoreCase = true) ||
            text.contains("no watches or warnings", ignoreCase = true) ||
            text.equals("unavailable", ignoreCase = true) ||
            text.equals("unknown", ignoreCase = true)

        if (isNoAlert) {
            return when {
                level.equals("RED_WARNING", ignoreCase = true) ||
                    level.equals("EXTREME", ignoreCase = true) -> RetroWeatherAlertSeverity.WARNING
                level.equals("YELLOW_WARNING", ignoreCase = true) ||
                    level.equals("WARNING", ignoreCase = true) -> RetroWeatherAlertSeverity.YELLOW_WARNING
                level.equals("WATCH", ignoreCase = true) -> RetroWeatherAlertSeverity.WATCH
                else -> RetroWeatherAlertSeverity.NONE
            }
        }

        val lower = text.lowercase()
        val isRedExplicit =
            level.equals("RED_WARNING", ignoreCase = true) ||
                level.equals("EXTREME", ignoreCase = true) ||
                lower.contains("red warning") ||
                lower.contains("tornado warning") ||
                lower.contains("hurricane warning") ||
                lower.contains("tsunami warning")
        val isYellowExplicit =
            level.equals("YELLOW_WARNING", ignoreCase = true) ||
                lower.contains("yellow warning") ||
                lower.contains("orange warning")

        return when {
            isRedExplicit -> RetroWeatherAlertSeverity.WARNING
            isYellowExplicit -> RetroWeatherAlertSeverity.YELLOW_WARNING
            lower.contains("warning") -> RetroWeatherAlertSeverity.YELLOW_WARNING
            lower.contains("watch") ||
                level.equals("WATCH", ignoreCase = true) -> RetroWeatherAlertSeverity.WATCH
            else -> RetroWeatherAlertSeverity.STATEMENT
        }
    }

    fun shouldBroadcast(
        nowMs: Long,
        severity: RetroWeatherAlertSeverity,
        normalizedText: String,
        lastShownAtMs: Long,
        lastSeverity: RetroWeatherAlertSeverity,
        lastText: String?
    ): Boolean {
        if (severity == RetroWeatherAlertSeverity.NONE || normalizedText.isBlank()) return false
        if (severity == RetroWeatherAlertSeverity.WARNING) return true
        if (lastShownAtMs <= 0L) return true
        if (severity.ordinal > lastSeverity.ordinal) return true
        if (!normalizedText.equals(lastText, ignoreCase = true)) return true
        val repeatInterval = when (severity) {
            RetroWeatherAlertSeverity.YELLOW_WARNING -> YELLOW_WARNING_REPEAT_INTERVAL_MS
            RetroWeatherAlertSeverity.WATCH -> WATCH_REPEAT_INTERVAL_MS
            else -> HOURLY_REPEAT_INTERVAL_MS
        }
        return (nowMs - lastShownAtMs) >= repeatInterval
    }

    fun shouldPlayWarningSound(severity: RetroWeatherAlertSeverity): Boolean =
        severity == RetroWeatherAlertSeverity.WARNING

    fun bannerPrefix(severity: RetroWeatherAlertSeverity): String = when (severity) {
        RetroWeatherAlertSeverity.WARNING -> "ENVIRONMENT CANADA RED WARNING"
        RetroWeatherAlertSeverity.YELLOW_WARNING -> "ENVIRONMENT CANADA YELLOW WARNING"
        RetroWeatherAlertSeverity.WATCH -> "ENVIRONMENT CANADA STORM WATCH"
        RetroWeatherAlertSeverity.STATEMENT -> "SPECIAL WEATHER STATEMENT"
        RetroWeatherAlertSeverity.NONE -> ""
    }
}

data class RetroSnowfallOutlook(
    val snow24hCm: Double = 0.0,
    val snow48hCm: Double = 0.0,
    val snow72hCm: Double = 0.0,
    val peakHourSnowCm: Double = 0.0,
    val stormWatchLabel: String = "MONITORING",
    val source: String = "Open-Meteo + ECCC"
)

data class RetroLiveWeather(
    val updatedAtSec: Long = 0L,
    val live: Boolean = false,
    val stationName: String = "THE WEATHER NETWORK '94 • LOCAL FORECAST",
    val hostName: String = "Local Weather Desk",
    val hostTitle: String = "24-Hour Broadcast",
    val outdoor: RetroOutdoorWeather = RetroOutdoorWeather(),
    val indoor: RetroIndoorClimate = RetroIndoorClimate(),
    val weatherBrain: RetroWeatherBrain = RetroWeatherBrain(),
    val snowfallOutlook: RetroSnowfallOutlook = RetroSnowfallOutlook(),
    val maritimesTemps: List<RetroMaritimesCityTemp> = emptyList(),
    val weatherNews: List<RetroWeatherNewsItem> = emptyList(),
    val rundown: List<RetroWeatherRundownTurn> = emptyList(),
    val totalDurationMs: Long = 0L,
    val astronomy: RetroAstronomy = RetroAstronomy(),
    val dailyForecast: List<RetroForecastDay> = emptyList(),
    val tickerItems: List<String> = emptyList(),
    val hostSegments: List<String> = emptyList(),
    val radarFrederictonUrl: String? = null,
    val radarFrames: List<String> = emptyList(),
    val radarGuruUrls: List<String> = emptyList(),
    val lipSyncFrames: String = "",
    val lipSyncFps: Int = 15,
    val lipSyncChoreo: String = "",
    val narrationUrl: String? = null,
    val musicUrl: String? = null,
    val musicTitle: String? = null
)

data class RetroEventItem(
    val title: String,
    val date: String,
    val dayBanner: String,
    val time: String,
    val location: String,
    val community: String,
    val category: String,
    val free: Boolean,
    val family: Boolean,
    val isWeekend: Boolean
)

data class RetroEventDay(
    val date: String,
    val dayBanner: String,
    val isWeekend: Boolean,
    val events: List<RetroEventItem>
)

data class RetroWeeklyEvents(
    val live: Boolean = false,
    val stationName: String = "CABLE 13 COMMUNITY BULLETIN BOARD",
    val subtitle: String = "LOCAL WEEK & WEEKEND LISTINGS • 1990s TELETEXT",
    val totalEvents: Int = 6,
    val days: List<RetroEventDay> = genericDefaultDays(),
    val tickerItems: List<String> = listOf(
        "CABLE 13 COMMUNITY BULLETIN • LOCAL WEEK & WEEKEND LISTINGS",
        "SATURDAY 8:00 AM: FARMERS MARKET AT MARKET SQUARE [FREE]",
        "SUNDAY 1:30 PM: CLASSIC MATINEE AT CAPITOL THEATRE"
    ),
    val hostName: String = "Claire Arsenault",
    val hostTitle: String = "Community Events Host",
    val hostSegments: List<String> = listOf(
        "Welcome to the Cable 13 Community Bulletin Board! Watch this week's rotating local listings."
    ),
    val narrationUrl: String? = null,
    val musicUrl: String? = null,
    val musicTitle: String? = null
) {
    companion object {
        fun genericDefault(): RetroWeeklyEvents = RetroWeeklyEvents()

        private fun genericDefaultDays(): List<RetroEventDay> = listOf(
            RetroEventDay(
                date = "THIS WEEK",
                dayBanner = "TONIGHT • LOCAL BULLETIN",
                isWeekend = false,
                events = listOf(
                    RetroEventItem("Friday Night VHS New Releases", "TONIGHT", "TONIGHT", "7:00 PM", "Neighborhood Video Store", "Downtown", "Movies", false, true, false),
                    RetroEventItem("Community Trivia & Coffee Social", "TONIGHT", "TONIGHT", "7:30 PM", "Civic Centre Hall", "Local", "Community", true, true, false)
                )
            ),
            RetroEventDay(
                date = "SATURDAY",
                dayBanner = "THIS WEEKEND • SATURDAY",
                isWeekend = true,
                events = listOf(
                    RetroEventItem("Saturday Morning Farmers Market", "SAT", "THIS WEEKEND", "8:00 AM", "Market Square Pavilion", "Downtown", "Market", true, true, true),
                    RetroEventItem("Retro Arcade & Pinball Tournament", "SAT", "THIS WEEKEND", "2:00 PM", "Main Street Arcade", "Midtown", "Gaming", false, true, true)
                )
            ),
            RetroEventDay(
                date = "SUNDAY",
                dayBanner = "THIS WEEKEND • SUNDAY",
                isWeekend = true,
                events = listOf(
                    RetroEventItem("Sunday Afternoon Classic Matinee", "SUN", "THIS WEEKEND", "1:30 PM", "Capitol Theatre", "Downtown", "Shows", false, true, true),
                    RetroEventItem("Public Skating & Hot Chocolate", "SUN", "THIS WEEKEND", "4:00 PM", "Community Arena", "Parkside", "Sports", true, true, true)
                )
            )
        )
    }
}

data class RetroFinanceAccount(
    val name: String,
    val balance: Double,
    val bucket: String,
    val sharePct: Double
)

data class RetroFinancePoint(
    val label: String,
    val value: Double,
    val savingsYtd: Double
)

data class RetroFinanceSummary(
    val totalInvestments: Double = 124850.0,
    val totalCashSavings: Double = 18420.0,
    val totalAssets: Double = 143270.0,
    val netWorth: Double = 143270.0,
    val ytdIncome: Double = 84500.0,
    val ytdExpense: Double = 61200.0,
    val ytdSavings: Double = 23300.0,
    val savingsRatePct: Double = 27.6,
    val growthDelta: Double = 11420.0,
    val growthPct: Double = 10.1
)

data class RetroMarketQuote(
    val symbol: String,
    val name: String,
    val price: Double?,
    val changePct: Double,
    val unit: String
)

data class RetroCryptoDesk(
    val btcUsd: Double = 0.0,
    val btcCad: Double = 0.0,
    val btcChange24h: Double = 0.0,
    val ethUsd: Double = 0.0,
    val ethChange24h: Double = 0.0,
    val solUsd: Double = 0.0,
    val solChange24h: Double = 0.0
)

data class RetroMacroRates(
    val policyRatePct: Double? = null,
    val policyDate: String = "",
    val cpiInflationPct: Double? = null,
    val cpiDate: String = ""
)

data class RetroFinanceHeadline(
    val title: String,
    val summary: String
)

data class RetroFinanceRundownTurn(
    val startMs: Long,
    val endMs: Long,
    val slide: String,
    val badge: String,
    val text: String
)

data class RetroFinanceSnapshot(
    val live: Boolean = false,
    val stationName: String = "MONEY 20 • MICKEY MONEY FINANCIAL LIVE",
    val sourceLabel: String = "TSX • S&P 500 • CRYPTO • BOC • MONARCH",
    val currency: String = "CAD",
    val summary: RetroFinanceSummary = RetroFinanceSummary(),
    val markets: List<RetroMarketQuote> = emptyList(),
    val crypto: RetroCryptoDesk = RetroCryptoDesk(),
    val macro: RetroMacroRates = RetroMacroRates(),
    val newsHeadlines: List<RetroFinanceHeadline> = emptyList(),
    val rundown: List<RetroFinanceRundownTurn> = emptyList(),
    val totalDurationMs: Long = 0L,
    val accounts: List<RetroFinanceAccount> = listOf(
        RetroFinanceAccount("S&P 500 Index Fund", 58400.0, "INVEST", 40.8),
        RetroFinanceAccount("Blue Chip Growth RRSP", 39250.0, "INVEST", 27.4),
        RetroFinanceAccount("Tech & Media Equities", 27200.0, "INVEST", 19.0),
        RetroFinanceAccount("High-Interest Savings", 18420.0, "CASH", 12.8)
    ),
    val chartPoints: List<RetroFinancePoint> = listOf(
        RetroFinancePoint("MAY", 113430.0, 9800.0),
        RetroFinancePoint("JUN", 115200.0, 12100.0),
        RetroFinancePoint("JUL", 114650.0, 14200.0),
        RetroFinancePoint("AUG", 117900.0, 16500.0),
        RetroFinancePoint("SEP", 119400.0, 18400.0),
        RetroFinancePoint("OCT", 121800.0, 20100.0),
        RetroFinancePoint("NOV", 123100.0, 21900.0),
        RetroFinancePoint("DEC", 124850.0, 23300.0)
    ),
    val tickerItems: List<String> = listOf(
        "CFN '94 MARKET WIRE • DJIA 3,842.10 ▲ +1.2% • NASDAQ 768.45 ▲ +0.9% • S&P 500 462.80 ▲ +0.7%",
        "TECH MOVERS • MSFT ▲ +2.4% • IBM ▲ +1.1% • INTC ▲ +1.8% • SONY ▲ +0.9% • NINTENDO ▲ +1.5%",
        "SAVINGS BENCHMARK • 5-YR GIC 6.75% • SAVINGS RATE 27.6% • PORTFOLIO +10.1% YTD"
    ),
    val hostName: String = "Gordon Vance",
    val hostTitle: String = "Senior Markets Anchor",
    val hostSegments: List<String> = listOf(
        "Welcome to CFN '94, your 24-hour Cable Financial Network with live portfolio and market tracking."
    ),
    val lipSyncFrames: String = "",
    val lipSyncFps: Int = 15,
    val lipSyncChoreo: String = "",
    val narrationUrl: String? = null,
    val musicUrl: String? = null,
    val musicTitle: String? = null
) {
    companion object {
        fun genericDefault(): RetroFinanceSnapshot = RetroFinanceSnapshot()
    }
}

/**
 * Fetches live Home Assistant weather, indoor climate, Environment Canada forecast,
 * KCR Weather Brain ML outlook, live Doppler radar URLs, and Canadian meteorologist
 * narration audio from the local LAN Nuvio bridge (CT 111 at 192.168.1.31:8080).
 */
@Singleton
class RetroWeatherRepository @Inject constructor(
    private val aiCache: RetroAiChannelCache
) {

    companion object {
        private const val TAG = "RetroWeatherRepo"
        private val LAN_BRIDGE_BASE: String
            get() = com.nuvio.tv.retrotv.RetroBridgeConfig.baseUrl
        private const val CACHE_TTL_MS = 55_000L
        private const val KEY_WEATHER = "weather"
        private const val KEY_EVENTS = "events"
        private const val KEY_FINANCE = "finance"
    }

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cached: RetroLiveWeather? = null
    @Volatile
    private var cachedAtMs: Long = 0L

    @Volatile
    private var cachedEvents: RetroWeeklyEvents? = null
    @Volatile
    private var cachedEventsAtMs: Long = 0L

    @Volatile
    private var cachedFinance: RetroFinanceSnapshot? = null
    @Volatile
    private var cachedFinanceAtMs: Long = 0L

    fun peekCachedWeather(): RetroLiveWeather? = cached
    fun peekCachedEvents(): RetroWeeklyEvents? = cachedEvents
    fun peekCachedFinance(): RetroFinanceSnapshot? = cachedFinance

    fun hydrateFromDiskCache() {
        if (cached == null) {
            aiCache.readJson(KEY_WEATHER)?.let { entry ->
                runCatching { parsePayload(JSONObject(entry.body)) }.getOrNull()?.let { parsed ->
                    cached = parsed
                    cachedAtMs = entry.savedAtMs
                }
            }
        }
        if (cachedEvents == null) {
            aiCache.readJson(KEY_EVENTS)?.let { entry ->
                runCatching { parseEventsPayload(JSONObject(entry.body)) }.getOrNull()?.let { parsed ->
                    cachedEvents = parsed
                    cachedEventsAtMs = entry.savedAtMs
                }
            }
        }
        if (cachedFinance == null) {
            aiCache.readJson(KEY_FINANCE)?.let { entry ->
                runCatching { parseFinancePayload(JSONObject(entry.body)) }.getOrNull()?.let { parsed ->
                    cachedFinance = parsed
                    cachedFinanceAtMs = entry.savedAtMs
                }
            }
        }
    }

    private fun prefetchAudioUrls(vararg urls: String?) {
        val token = com.nuvio.tv.retrotv.RetroBridgeConfig.token
        urls.filterNotNull().filter { it.isNotBlank() }.distinct().forEach { url ->
            bgScope.launch {
                aiCache.prefetchAudio(url = url, client = client, authToken = token)
            }
        }
    }

    suspend fun fetchWeeklyEvents(force: Boolean = false, allowStale: Boolean = true): RetroWeeklyEvents = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedEvents == null) hydrateFromDiskCache()
        val hit = cachedEvents
        if (!force && hit != null) {
            val fresh = (now - cachedEventsAtMs) < CACHE_TTL_MS
            if (fresh) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchWeeklyEvents(force = true, allowStale = false) } }
                return@withContext hit
            }
        }
        val req = Request.Builder()
            .url("$LAN_BRIDGE_BASE/api/lan/retrotv/events")
            .header("Accept", "application/json")
            .apply { com.nuvio.tv.retrotv.RetroBridgeConfig.token.takeIf { it.isNotBlank() }?.let { header("X-Retro-Token", it) } }
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body.string()
                val parsed = parseEventsPayload(JSONObject(body))
                aiCache.writeJson(KEY_EVENTS, body)
                parsed
            }
        }.onFailure {
            Log.d(TAG, "LAN Events unavailable, using generic 90s community bulletin: ${it.message}")
        }.getOrNull()?.also { parsed ->
            cachedEvents = parsed
            cachedEventsAtMs = System.currentTimeMillis()
            prefetchAudioUrls(parsed.narrationUrl, parsed.musicUrl)
        } ?: hit?.copy(live = false) ?: RetroWeeklyEvents.genericDefault()
    }

    suspend fun fetchFinanceSnapshot(force: Boolean = false, allowStale: Boolean = true): RetroFinanceSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedFinance == null) hydrateFromDiskCache()
        val hit = cachedFinance
        if (!force && hit != null) {
            val fresh = (now - cachedFinanceAtMs) < CACHE_TTL_MS
            if (fresh) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchFinanceSnapshot(force = true, allowStale = false) } }
                return@withContext hit
            }
        }
        val req = Request.Builder()
            .url("$LAN_BRIDGE_BASE/api/lan/retrotv/finance")
            .header("Accept", "application/json")
            .apply { com.nuvio.tv.retrotv.RetroBridgeConfig.token.takeIf { it.isNotBlank() }?.let { header("X-Retro-Token", it) } }
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body.string()
                val parsed = parseFinancePayload(JSONObject(body))
                aiCache.writeJson(KEY_FINANCE, body)
                parsed
            }
        }.onFailure {
            Log.d(TAG, "LAN Finance unavailable, using generic 1994 market watch: ${it.message}")
        }.getOrNull()?.also { parsed ->
            cachedFinance = parsed
            cachedFinanceAtMs = System.currentTimeMillis()
            prefetchAudioUrls(parsed.narrationUrl, parsed.musicUrl)
        } ?: hit?.copy(live = false) ?: RetroFinanceSnapshot.genericDefault()
    }

    private fun parseEventsPayload(root: JSONObject): RetroWeeklyEvents {
        val daysArr = root.optJSONArray("days")
        val days = buildList {
            if (daysArr != null) {
                for (i in 0 until daysArr.length()) {
                    val dObj = daysArr.optJSONObject(i) ?: continue
                    val evArr = dObj.optJSONArray("events")
                    val events = buildList {
                        if (evArr != null) {
                            for (j in 0 until evArr.length()) {
                                val e = evArr.optJSONObject(j) ?: continue
                                add(
                                    RetroEventItem(
                                        title = e.optString("title", "Local Event"),
                                        date = e.optString("date", ""),
                                        dayBanner = e.optString("day_banner", ""),
                                        time = e.optString("time", "TBA"),
                                        location = e.optString("location", "Local Area"),
                                        community = e.optString("community", "Local"),
                                        category = e.optString("category", "Community"),
                                        free = e.optBoolean("free", false),
                                        family = e.optBoolean("family", false),
                                        isWeekend = e.optBoolean("is_weekend", false)
                                    )
                                )
                            }
                        }
                    }
                    if (events.isNotEmpty()) {
                        add(
                            RetroEventDay(
                                date = dObj.optString("date", ""),
                                dayBanner = dObj.optString("day_banner", "UPCOMING"),
                                isWeekend = dObj.optBoolean("is_weekend", false),
                                events = events
                            )
                        )
                    }
                }
            }
        }
        if (days.isEmpty()) return RetroWeeklyEvents.genericDefault()
        val host = root.optJSONObject("host")
        return RetroWeeklyEvents(
            live = root.optBoolean("live", false),
            stationName = root.optString("station_name", "COMMUNITY EVENTS BULLETIN"),
            subtitle = root.optString("subtitle", "THIS WEEK & WEEKEND"),
            totalEvents = root.optInt("total_events", days.sumOf { it.events.size }),
            days = days,
            tickerItems = root.optJSONArray("ticker_items").toStringList(),
            hostName = host?.optString("name", "Claire Arsenault") ?: "Claire Arsenault",
            hostTitle = host?.optString("title", "Community Events Host") ?: "Community Events Host",
            hostSegments = root.optJSONArray("host_segments").toStringList(),
            narrationUrl = resolveUrl(root.optString("narration_url")),
            musicUrl = resolveUrl(root.optString("music_url")),
            musicTitle = root.optString("music_title").takeIf { it.isNotBlank() }
        )
    }

    private fun parseFinancePayload(root: JSONObject): RetroFinanceSnapshot {
        val sObj = root.optJSONObject("summary") ?: return RetroFinanceSnapshot.genericDefault()
        val summary = RetroFinanceSummary(
            totalInvestments = sObj.optDouble("total_investments", 0.0),
            totalCashSavings = sObj.optDouble("total_cash_savings", 0.0),
            totalAssets = sObj.optDouble("total_assets", 0.0),
            netWorth = sObj.optDouble("net_worth", 0.0),
            ytdIncome = sObj.optDouble("ytd_income", 0.0),
            ytdExpense = sObj.optDouble("ytd_expense", 0.0),
            ytdSavings = sObj.optDouble("ytd_savings", 0.0),
            savingsRatePct = sObj.optDouble("savings_rate_pct", 0.0),
            growthDelta = sObj.optDouble("growth_delta", 0.0),
            growthPct = sObj.optDouble("growth_pct", 0.0)
        )
        val accArr = root.optJSONArray("accounts")
        val accounts = buildList {
            if (accArr != null) {
                for (i in 0 until accArr.length()) {
                    val a = accArr.optJSONObject(i) ?: continue
                    add(
                        RetroFinanceAccount(
                            name = a.optString("name", "Account"),
                            balance = a.optDouble("balance", 0.0),
                            bucket = a.optString("bucket", "INVEST"),
                            sharePct = a.optDouble("share_pct", 0.0)
                        )
                    )
                }
            }
        }
        val ptsArr = root.optJSONArray("chart_points")
        val pts = buildList {
            if (ptsArr != null) {
                for (i in 0 until ptsArr.length()) {
                    val p = ptsArr.optJSONObject(i) ?: continue
                    add(
                        RetroFinancePoint(
                            label = p.optString("label", ""),
                            value = p.optDouble("value", 0.0),
                            savingsYtd = p.optDouble("savings_ytd", 0.0)
                        )
                    )
                }
            }
        }
        val host = root.optJSONObject("host")
        val marketsArr = root.optJSONArray("markets")
        val markets = buildList {
            if (marketsArr != null) {
                for (i in 0 until marketsArr.length()) {
                    val m = marketsArr.optJSONObject(i) ?: continue
                    add(
                        RetroMarketQuote(
                            symbol = m.optString("symbol", ""),
                            name = m.optString("name", ""),
                            price = m.optDoubleOrNull("price"),
                            changePct = m.optDouble("change_pct", 0.0),
                            unit = m.optString("unit", "USD")
                        )
                    )
                }
            }
        }
        val cryptoObj = root.optJSONObject("crypto")
        val crypto = if (cryptoObj != null) {
            RetroCryptoDesk(
                btcUsd = cryptoObj.optDouble("btc_usd", 0.0),
                btcCad = cryptoObj.optDouble("btc_cad", 0.0),
                btcChange24h = cryptoObj.optDouble("btc_change_24h", 0.0),
                ethUsd = cryptoObj.optDouble("eth_usd", 0.0),
                ethChange24h = cryptoObj.optDouble("eth_change_24h", 0.0),
                solUsd = cryptoObj.optDouble("sol_usd", 0.0),
                solChange24h = cryptoObj.optDouble("sol_change_24h", 0.0)
            )
        } else RetroCryptoDesk()
        val macroObj = root.optJSONObject("macro")
        val macro = if (macroObj != null) {
            RetroMacroRates(
                policyRatePct = macroObj.optDoubleOrNull("policy_rate_pct"),
                policyDate = macroObj.optString("policy_date", ""),
                cpiInflationPct = macroObj.optDoubleOrNull("cpi_inflation_pct"),
                cpiDate = macroObj.optString("cpi_date", "")
            )
        } else RetroMacroRates()
        val hlArr = root.optJSONArray("news_headlines")
        val headlines = buildList {
            if (hlArr != null) {
                for (i in 0 until hlArr.length()) {
                    val h = hlArr.optJSONObject(i) ?: continue
                    add(RetroFinanceHeadline(h.optString("title", ""), h.optString("summary", "")))
                }
            }
        }
        val rdArr = root.optJSONArray("rundown")
        val rundown = buildList {
            if (rdArr != null) {
                for (i in 0 until rdArr.length()) {
                    val t = rdArr.optJSONObject(i) ?: continue
                    val s = t.optLong("start_ms", -1L)
                    val e = t.optLong("end_ms", -1L)
                    if (s < 0L || e <= s) continue
                    add(RetroFinanceRundownTurn(s, e, t.optString("slide", "markets"), t.optString("badge", "MARKETS"), t.optString("text", "")))
                }
            }
        }
        val lsObj = root.optJSONObject("lip_sync")
        val v2f = lsObj?.optString("v2_frames", "").orEmpty()
        val parsedLipFrames = v2f.ifEmpty { lsObj?.optString("frames", "").orEmpty() }
        val parsedLipFps = if (v2f.isNotEmpty()) lsObj?.optInt("v2_fps", 20)?.coerceIn(10, 30) ?: 20 else lsObj?.optInt("fps", 15)?.coerceIn(5, 30) ?: 15
        val parsedChoreo = lsObj?.optString("choreo", "").orEmpty()
        return RetroFinanceSnapshot(
            live = root.optBoolean("live", false),
            stationName = root.optString("station_name", "MONEY 20 • MICKEY MONEY FINANCIAL LIVE"),
            sourceLabel = root.optString("source_label", "TSX • S&P 500 • CRYPTO • BOC"),
            currency = root.optString("currency", "CAD"),
            summary = summary,
            markets = markets,
            crypto = crypto,
            macro = macro,
            newsHeadlines = headlines,
            rundown = rundown,
            totalDurationMs = root.optLong("total_duration_ms", rundown.lastOrNull()?.endMs ?: 0L),
            accounts = accounts,
            chartPoints = pts,
            tickerItems = root.optJSONArray("ticker_items").toStringList(),
            hostName = host?.optString("name", "Mickey Money") ?: "Mickey Money",
            hostTitle = host?.optString("title", "Markets & Crypto Host") ?: "Markets & Crypto Host",
            hostSegments = root.optJSONArray("host_segments").toStringList(),
            lipSyncFrames = parsedLipFrames,
            lipSyncFps = parsedLipFps,
            lipSyncChoreo = parsedChoreo,
            narrationUrl = resolveUrl(root.optString("narration_url")),
            musicUrl = resolveUrl(root.optString("music_url")),
            musicTitle = root.optString("music_title").takeIf { it.isNotBlank() }
        )
    }

    @Volatile
    private var cachedSnowfall: RetroSnowfallOutlook? = null
    @Volatile
    private var cachedSnowfallAtMs: Long = 0L

    @Volatile
    private var cachedEcccAlert: String? = null
    @Volatile
    private var cachedEcccAlertAtMs: Long = 0L

    suspend fun fetchLiveWeather(force: Boolean = false, allowStale: Boolean = true): RetroLiveWeather? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cached == null) hydrateFromDiskCache()
        val hit = cached
        if (!force && hit != null) {
            if ((now - cachedAtMs) < CACHE_TTL_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchLiveWeather(force = true, allowStale = false) } }
                return@withContext hit
            }
        }

        val req = Request.Builder()
            .url("$LAN_BRIDGE_BASE/api/lan/retrotv/weather")
            .header("Accept", "application/json")
            .apply { com.nuvio.tv.retrotv.RetroBridgeConfig.token.takeIf { it.isNotBlank() }?.let { header("X-Retro-Token", it) } }
            .build()

        val baseWeather = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val parsed = parsePayload(JSONObject(body))
                aiCache.writeJson(KEY_WEATHER, body)
                parsed
            }
        }.onFailure {
            Log.w(TAG, "LAN Weather Network fetch unavailable: ${it.message}")
        }.getOrNull() ?: hit?.copy(live = false) ?: RetroLiveWeather(
            updatedAtSec = now / 1000L,
            live = false
        )

        val snowfall = fetchOpenMeteoSnowfallOutlook(force = force)
        val ecccDirect = fetchDirectEcccFrederictonAlert(force = force)
        val existingSeverity = RetroWeatherAlertPolicy.classifyAlert(
            baseWeather.weatherBrain.ecccAlert,
            baseWeather.weatherBrain.alertLevel
        )
        val directSeverity = RetroWeatherAlertPolicy.classifyAlert(ecccDirect)
        val resolvedAlertText = when {
            directSeverity.ordinal > existingSeverity.ordinal && !ecccDirect.isNullOrBlank() -> ecccDirect
            existingSeverity == RetroWeatherAlertSeverity.NONE && !ecccDirect.isNullOrBlank() -> ecccDirect
            else -> baseWeather.weatherBrain.ecccAlert
        }
        val resolvedSeverity = RetroWeatherAlertPolicy.classifyAlert(
            resolvedAlertText,
            baseWeather.weatherBrain.ecccAlertLevel.takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }
                ?: baseWeather.weatherBrain.alertLevel
        )
        val watchLabel = when {
            resolvedSeverity == RetroWeatherAlertSeverity.WARNING -> "RED STORM WARNING"
            resolvedSeverity == RetroWeatherAlertSeverity.YELLOW_WARNING -> "YELLOW WARNING"
            resolvedSeverity == RetroWeatherAlertSeverity.WATCH -> "STORM WATCH"
            resolvedSeverity == RetroWeatherAlertSeverity.STATEMENT -> "SPECIAL STATEMENT"
            snowfall.snow72hCm >= 15.0 -> "HEAVY SNOW OUTLOOK"
            snowfall.snow72hCm >= 5.0 -> "ACCUMULATING SNOW"
            else -> "LOW SNOW RISK"
        }
        val enriched = baseWeather.copy(
            updatedAtSec = if (baseWeather.updatedAtSec > 0L) baseWeather.updatedAtSec else now / 1000L,
            live = baseWeather.live || directSeverity != RetroWeatherAlertSeverity.NONE || snowfall.snow72hCm > 0.0,
            weatherBrain = baseWeather.weatherBrain.copy(
                ecccAlert = resolvedAlertText,
                ecccAlertLevel = when (resolvedSeverity) {
                    RetroWeatherAlertSeverity.WARNING -> "RED_WARNING"
                    RetroWeatherAlertSeverity.YELLOW_WARNING -> "YELLOW_WARNING"
                    RetroWeatherAlertSeverity.WATCH -> "WATCH"
                    RetroWeatherAlertSeverity.STATEMENT -> "STATEMENT"
                    RetroWeatherAlertSeverity.NONE -> "NONE"
                },
                alertLevel = when (resolvedSeverity) {
                    RetroWeatherAlertSeverity.WARNING -> "RED_WARNING"
                    RetroWeatherAlertSeverity.YELLOW_WARNING -> "YELLOW_WARNING"
                    RetroWeatherAlertSeverity.WATCH -> "WATCH"
                    RetroWeatherAlertSeverity.STATEMENT -> "STATEMENT"
                    RetroWeatherAlertSeverity.NONE -> baseWeather.weatherBrain.alertLevel
                }
            ),
            snowfallOutlook = snowfall.copy(stormWatchLabel = watchLabel)
        )
        cached = enriched
        cachedAtMs = System.currentTimeMillis()
        prefetchAudioUrls(enriched.narrationUrl, enriched.musicUrl)
        enriched
    }

    private fun fetchOpenMeteoSnowfallOutlook(force: Boolean): RetroSnowfallOutlook {
        val now = System.currentTimeMillis()
        val hit = cachedSnowfall
        if (!force && hit != null && (now - cachedSnowfallAtMs) < 15 * 60_000L) {
            return hit
        }
        val url = "https://api.open-meteo.com/v1/forecast?latitude=45.9636&longitude=-66.6431&hourly=snowfall&forecast_days=3&timezone=America%2FMoncton"
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        val parsed = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string() ?: return@use null)
                val arr = root.optJSONObject("hourly")?.optJSONArray("snowfall") ?: return@use null
                var sum24 = 0.0
                var sum48 = 0.0
                var sum72 = 0.0
                var peak = 0.0
                val count = arr.length().coerceAtMost(72)
                for (i in 0 until count) {
                    val v = arr.optDouble(i, 0.0).coerceAtLeast(0.0)
                    if (v > peak) peak = v
                    if (i < 24) sum24 += v
                    if (i < 48) sum48 += v
                    sum72 += v
                }
                RetroSnowfallOutlook(
                    snow24hCm = sum24,
                    snow48hCm = sum48,
                    snow72hCm = sum72,
                    peakHourSnowCm = peak,
                    source = "Open-Meteo 72h Model"
                )
            }
        }.getOrNull()
        if (parsed != null) {
            cachedSnowfall = parsed
            cachedSnowfallAtMs = now
            return parsed
        }
        return hit ?: RetroSnowfallOutlook()
    }

    private fun fetchDirectEcccFrederictonAlert(force: Boolean): String? {
        val now = System.currentTimeMillis()
        if (!force && (now - cachedEcccAlertAtMs) < 60_000L) {
            return cachedEcccAlert
        }
        val req = Request.Builder()
            .url("https://weather.gc.ca/rss/battleboard/nb12_e.xml")
            .header("Accept", "application/atom+xml, application/xml, text/xml")
            .header("User-Agent", "NuvioTV/1.0")
            .build()
        val parsed = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val xml = resp.body?.string() ?: return@use null
                val entryRegex = Regex("<entry>(.*?)</entry>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                val titleRegex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                val summaryRegex = Regex("<summary[^>]*>(.*?)</summary>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                val matches = entryRegex.findAll(xml)
                    .mapNotNull { m ->
                        val block = m.groupValues[1]
                        val title = titleRegex.find(block)?.groupValues?.getOrNull(1)
                            ?.replace(Regex("<[^>]+>"), "")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                        if (title.isBlank() || title.contains("No watches or warnings in effect", ignoreCase = true)) {
                            return@mapNotNull null
                        }
                        val summary = summaryRegex.find(block)?.groupValues?.getOrNull(1)
                            ?.replace(Regex("<[^>]+>"), "")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                        if (summary.isNotBlank()) "$title — $summary" else title
                    }
                    .toList()
                // Prefer highest severity entry (Warning > Watch > Statement)
                matches.maxByOrNull { RetroWeatherAlertPolicy.classifyAlert(it).ordinal }
            }
        }.getOrNull()
        cachedEcccAlert = parsed
        cachedEcccAlertAtMs = now
        return parsed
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
                ecccAlertLevel = brainObj.optString("eccc_alert_level", "NONE"),
                ecccAlertTitle = brainObj.optString("eccc_alert_title", ""),
                ecccAlertIssued = brainObj.optString("eccc_alert_issued", ""),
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

        val maritimesArr = root.optJSONArray("maritimes_temps")
        val maritimes = buildList {
            if (maritimesArr != null) {
                for (i in 0 until maritimesArr.length()) {
                    val m = maritimesArr.optJSONObject(i) ?: continue
                    add(
                        RetroMaritimesCityTemp(
                            city = m.optString("city", ""),
                            prov = m.optString("prov", ""),
                            tempC = m.optDoubleOrNull("temp_c"),
                            condition = m.optString("condition", "Cloudy"),
                            conditionCode = m.optString("condition_code", "cloudy"),
                            xPct = m.optDouble("x_pct", 50.0).toFloat(),
                            yPct = m.optDouble("y_pct", 50.0).toFloat()
                        )
                    )
                }
            }
        }
        val wxNewsArr = root.optJSONArray("weather_news")
        val wxNews = buildList {
            if (wxNewsArr != null) {
                for (i in 0 until wxNewsArr.length()) {
                    val n = wxNewsArr.optJSONObject(i) ?: continue
                    add(RetroWeatherNewsItem(n.optString("title", ""), n.optString("summary", ""), resolveUrl(n.optString("image_url")).orEmpty()))
                }
            }
        }
        val rdArr = root.optJSONArray("rundown")
        val rundown = buildList {
            if (rdArr != null) {
                for (i in 0 until rdArr.length()) {
                    val t = rdArr.optJSONObject(i) ?: continue
                    val s = t.optLong("start_ms", -1L)
                    val e = t.optLong("end_ms", -1L)
                    if (s < 0L || e <= s) continue
                    add(
                        RetroWeatherRundownTurn(
                            startMs = s,
                            endMs = e,
                            slide = t.optString("slide", "current"),
                            action = t.optString("action", "present"),
                            badge = t.optString("badge", "WEATHER"),
                            text = t.optString("text", "")
                        )
                    )
                }
            }
        }

        val framesArr = radarObj?.optJSONArray("fredericton_frames")
        val radarFrames = buildList {
            if (framesArr != null) {
                for (i in 0 until framesArr.length()) {
                    resolveUrl(framesArr.optString(i))?.let { add(it) }
                }
            }
        }
        val lsObj = root.optJSONObject("lip_sync")
        val v2f = lsObj?.optString("v2_frames", "").orEmpty()
        val parsedLipFrames = v2f.ifEmpty { lsObj?.optString("frames", "").orEmpty() }
        val parsedLipFps = if (v2f.isNotEmpty()) lsObj?.optInt("v2_fps", 20)?.coerceIn(10, 30) ?: 20 else lsObj?.optInt("fps", 15)?.coerceIn(5, 30) ?: 15
        val parsedChoreo = lsObj?.optString("choreo", "").orEmpty()

        return RetroLiveWeather(
            updatedAtSec = root.optLong("updated_at", System.currentTimeMillis() / 1000L),
            live = root.optBoolean("live", false),
            stationName = root.optString("station_name", "THE WEATHER NETWORK • STORMY MCDANIELS"),
            hostName = host?.optString("name", "Stormy McDaniels") ?: "Stormy McDaniels",
            hostTitle = host?.optString("title", "Chief Scottish Meteorologist") ?: "Chief Scottish Meteorologist",
            outdoor = outdoor,
            indoor = indoor,
            weatherBrain = brain,
            maritimesTemps = maritimes,
            weatherNews = wxNews,
            rundown = rundown,
            totalDurationMs = root.optLong("total_duration_ms", rundown.lastOrNull()?.endMs ?: 0L),
            astronomy = astro,
            dailyForecast = daily,
            tickerItems = root.optJSONArray("ticker_items").toStringList(),
            hostSegments = root.optJSONArray("host_segments").toStringList(),
            radarFrederictonUrl = resolveUrl(radarObj?.optString("fredericton_gif")),
            radarFrames = radarFrames,
            radarGuruUrls = guruUrls,
            lipSyncFrames = parsedLipFrames,
            lipSyncFps = parsedLipFps,
            lipSyncChoreo = parsedChoreo,
            narrationUrl = resolveUrl(root.optString("narration_url")),
            musicUrl = resolveUrl(root.optString("music_url")),
            musicTitle = root.optString("music_title").takeIf { it.isNotBlank() }
        )
    }
}

/**
 * Streams royalty-free classical & smooth instrumental MP3 background music for
 * Weather (CH 02), Weekly Events (CH 13), and CFN '94 Finance (CH 20), with
 * automatic ducking whenever an AI broadcast anchor is speaking.
 */
class RetroBroadcastMusicAudio {
    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var generation: Int = 0
    @Volatile
    private var masterVolume: Float = 0.85f
    @Volatile
    private var ducked: Boolean = false
    @Volatile
    private var rawGainScale: Float = 0.65f
    @Volatile
    private var isRaw: Boolean = false

    private fun effectiveGain(): Float {
        val base = if (isRaw) {
            rawGainScale * (if (ducked) 0.375f else 1f)
        } else {
            if (ducked) 0.18f else 0.48f
        }
        return (masterVolume * base).coerceIn(0f, 1f)
    }

    fun start(
        url: String,
        volume: Float,
        onReady: () -> Unit = {},
        onError: () -> Unit = {}
    ) {
        val gen: Int
        synchronized(lock) {
            generation++
            gen = generation
            releaseLocked()
            masterVolume = volume.coerceIn(0f, 1f)
            rawGainScale = 0.65f
            isRaw = false
        }
        val mp: MediaPlayer
        try {
            mp = MediaPlayer()
        } catch (t: Throwable) {
            val current = synchronized(lock) { gen == generation }
            if (current) synchronized(lock) { if (gen == generation) onError() }
            return
        }
        val stale = synchronized(lock) {
            if (gen != generation) {
                true
            } else {
                mediaPlayer = mp
                false
            }
        }
        if (stale) {
            runCatching { mp.release() }
            return
        }
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.isLooping = true
            mp.setOnPreparedListener { player ->
                val proceed = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        val g = effectiveGain()
                        runCatching { player.setVolume(g, g) }
                        true
                    }
                }
                if (!proceed) {
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                val started = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        runCatching { player.start() }.isSuccess
                    }
                }
                if (!started) {
                    runCatching { player.release() }
                } else {
                    synchronized(lock) { if (gen == generation && mediaPlayer === player) onReady() }
                }
            }
            mp.setOnErrorListener { player, _, _ ->
                val current = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        mediaPlayer = null
                        true
                    }
                }
                runCatching { player.release() }
                if (current) synchronized(lock) { if (gen == generation) onError() }
                true
            }
            mp.setDataSource(RetroAiChannelCache.resolvePlayableAudioSourceFast(url))
            mp.prepareAsync()
        } catch (t: Throwable) {
            val current = synchronized(lock) {
                if (mediaPlayer === mp) mediaPlayer = null
                gen == generation
            }
            runCatching { mp.release() }
            if (current) synchronized(lock) { if (gen == generation) onError() }
        }
    }

    fun startRawResource(
        context: Context,
        resId: Int,
        volume: Float,
        gainScale: Float = 0.65f
    ) {
        val gen: Int
        synchronized(lock) {
            generation++
            gen = generation
            releaseLocked()
            masterVolume = volume.coerceIn(0f, 1f)
            rawGainScale = gainScale.coerceIn(0f, 1f)
            isRaw = true
        }
        val mp: MediaPlayer = try {
            MediaPlayer.create(context, resId) ?: return
        } catch (t: Throwable) {
            return
        }
        val stale = synchronized(lock) {
            if (gen != generation) {
                true
            } else {
                mediaPlayer = mp
                false
            }
        }
        if (stale) {
            runCatching { mp.release() }
            return
        }
        try {
            mp.isLooping = true
            val g = effectiveGain()
            mp.setVolume(g, g)
            val started = synchronized(lock) {
                if (gen != generation || mediaPlayer !== mp) {
                    false
                } else {
                    runCatching { mp.start() }.isSuccess
                }
            }
            if (!started) {
                synchronized(lock) {
                    if (mediaPlayer === mp) mediaPlayer = null
                }
                runCatching { mp.release() }
            }
        } catch (t: Throwable) {
            synchronized(lock) {
                if (mediaPlayer === mp) mediaPlayer = null
            }
            runCatching { mp.release() }
        }
    }

    fun setVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
        val g = effectiveGain()
        synchronized(lock) {
            runCatching { mediaPlayer?.setVolume(g, g) }
        }
    }

    fun setDucked(isDucked: Boolean) {
        ducked = isDucked
        val g = effectiveGain()
        synchronized(lock) {
            runCatching { mediaPlayer?.setVolume(g, g) }
        }
    }

    fun stop() {
        synchronized(lock) {
            generation++
            ducked = false
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            runCatching { if (old.isPlaying) old.stop() }
            runCatching { old.release() }
        }
    }
}

/**
 * Plays the live Canadian meteorologist MP3 narration over the WeatherScan jazz loop,
 * respecting Retro TV's internal volume independently from Shield TV / TV system volume.
 */
class RetroWeatherHostAudio {
    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var generation: Int = 0
    @Volatile
    private var currentVolume: Float = 0.85f

    fun start(
        url: String,
        volume: Float,
        loop: Boolean = false,
        broadcastClockResume: Boolean = false,
        onSpeakingChanged: (Boolean) -> Unit
    ) {
        startInternal(url, volume, loop, broadcastClockResume, retryCount = 0, onSpeakingChanged = onSpeakingChanged)
    }

    private fun startInternal(
        url: String,
        volume: Float,
        loop: Boolean,
        broadcastClockResume: Boolean,
        retryCount: Int,
        onSpeakingChanged: (Boolean) -> Unit
    ) {
        val gen: Int
        synchronized(lock) {
            generation++
            gen = generation
            releaseLocked()
            currentVolume = volume.coerceIn(0f, 1f)
        }
        val mp: MediaPlayer
        try {
            mp = MediaPlayer()
        } catch (t: Throwable) {
            val current = synchronized(lock) { gen == generation }
            if (current) synchronized(lock) { if (gen == generation) onSpeakingChanged(false) }
            return
        }
        val stale = synchronized(lock) {
            if (gen != generation) {
                true
            } else {
                mediaPlayer = mp
                false
            }
        }
        if (stale) {
            runCatching { mp.release() }
            return
        }
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.isLooping = loop
            mp.setOnPreparedListener { player ->
                val proceed = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        val v = currentVolume
                        runCatching { player.setVolume(v, v) }
                        if (broadcastClockResume) {
                            val dur = runCatching { player.duration }.getOrDefault(0)
                            if (dur > 5000) {
                                val targetMs = (System.currentTimeMillis() % dur.toLong()).toInt().coerceIn(0, dur - 1000)
                                runCatching { player.seekTo(targetMs) }
                            }
                        }
                        true
                    }
                }
                if (!proceed) {
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                val started = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        runCatching { player.start() }.isSuccess
                    }
                }
                if (!started) {
                    runCatching { player.release() }
                } else {
                    synchronized(lock) { if (gen == generation && mediaPlayer === player) onSpeakingChanged(true) }
                }
            }
            mp.setOnCompletionListener { player ->
                val current = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        mediaPlayer = null
                        true
                    }
                }
                runCatching { player.release() }
                if (current) synchronized(lock) { if (gen == generation) onSpeakingChanged(false) }
            }
            mp.setOnErrorListener { player, _, _ ->
                val current = synchronized(lock) {
                    if (gen != generation || mediaPlayer !== player) {
                        false
                    } else {
                        mediaPlayer = null
                        true
                    }
                }
                runCatching { player.release() }
                if (current) {
                    if (retryCount < 3) {
                        // Backend hourly MP3 may still be finishing synthesis; auto-retry gracefully!
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            val stillSame = synchronized(lock) { gen == generation }
                            if (stillSame) {
                                startInternal(
                                    url = url,
                                    volume = currentVolume,
                                    loop = loop,
                                    broadcastClockResume = broadcastClockResume,
                                    retryCount = retryCount + 1,
                                    onSpeakingChanged = onSpeakingChanged
                                )
                            }
                        }, 3500L)
                    } else {
                        synchronized(lock) { if (gen == generation) onSpeakingChanged(false) }
                    }
                }
                true
            }
            mp.setDataSource(RetroAiChannelCache.resolvePlayableAudioSourceFast(url))
            mp.prepareAsync()
        } catch (t: Throwable) {
            val current = synchronized(lock) {
                if (mediaPlayer === mp) mediaPlayer = null
                gen == generation
            }
            runCatching { mp.release() }
            if (current) synchronized(lock) { if (gen == generation) onSpeakingChanged(false) }
        }
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        currentVolume = v
        synchronized(lock) {
            runCatching { mediaPlayer?.setVolume(v, v) }
        }
    }

    fun currentPositionMs(): Long? = synchronized(lock) {
        runCatching {
            mediaPlayer?.takeIf { it.isPlaying }?.currentPosition?.toLong()
        }.getOrNull()
    }

    fun stop() {
        synchronized(lock) {
            generation++
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            runCatching { if (old.isPlaying) old.stop() }
            runCatching { old.release() }
        }
    }
}
