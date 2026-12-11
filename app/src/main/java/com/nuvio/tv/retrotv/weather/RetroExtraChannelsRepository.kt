package com.nuvio.tv.retrotv.weather

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class RetroKnnStory(
    val category: String,
    val headline: String,
    val summary: String,
    val badge: String,
    val accentHex: String,
    val anchor: String = "Graham MacAllister",
    val imageUrl: String = ""
)

data class RetroWarRoomTelemetry(
    val live: Boolean = false,
    val lightsOn: Int = 0,
    val lightsTotal: Int = 0,
    val gilbertState: String = "docked",
    val anneState: String = "docked",
    val gasRegular: String = "1.499",
    val deliveries: String = "All quiet",
    val activeMedia: List<String> = emptyList()
)

data class RetroKnnRundownTurn(
    val startMs: Long,
    val endMs: Long,
    val storyIndex: Int,
    val anchor: String,
    val text: String
)

data class RetroKnnBroadcast(
    val dateKey: String = "",
    val live: Boolean = false,
    val stationName: String = "KNN • KINGSCLEAR NEWS NETWORK",
    val seasonTheme: String = "1994 Evening Edition",
    val tagline: String = "LOCAL NEWS, WEATHER & COMMUNITY DESK",
    val hostName: String = "Malcolm MacLeod",
    val hostTitle: String = "KNN Evening Anchor",
    val stories: List<RetroKnnStory> = emptyList(),
    val hostSegments: List<String> = emptyList(),
    val tickerItems: List<String> = emptyList(),
    val narrationUrl: String = "",
    val musicUrl: String = "",
    val musicTitle: String = "",
    val rundown: List<RetroKnnRundownTurn> = emptyList(),
    val narrationRevision: String = "",
    val updatedAtSec: Long = 0
)

data class RetroRobotInfo(
    val id: String,
    val name: String,
    val floor: String,
    val state: String,
    val batteryPct: Int,
    val lastAreaM2: Double,
    val lastDurationMin: Double,
    val totalAreaM2: Int,
    val totalCleanings: Int,
    val filterPct: Int,
    val mainBrushPct: Int,
    val sideBrushPct: Int,
    val workMode: String,
    val mopAttached: Boolean,
    val mapUrl: String
)

data class RetroVacuumStatus(
    val live: Boolean = false,
    val stationName: String = "ROBO-TV • ROBOT VACUUM COMMAND",
    val robots: List<RetroRobotInfo> = emptyList(),
    val tickerItems: List<String> = emptyList()
)

data class RetroCherIntro(
    val hostName: String,
    val line: String,
    val audioUrl: String
)

@Singleton
class RetroExtraChannelsRepository @Inject constructor() {

    companion object {
        private const val TAG = "RetroExtraChannelsRepo"
        private val LAN_BRIDGE_BASE: String
            get() = com.nuvio.tv.retrotv.RetroBridgeConfig.baseUrl
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private fun resolveUrl(pathOrUrl: String): String {
        if (pathOrUrl.isBlank()) return ""
        return if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) {
            pathOrUrl
        } else {
            "$LAN_BRIDGE_BASE$pathOrUrl"
        }
    }

    private fun Request.Builder.lanToken(): Request.Builder =
        apply {
            com.nuvio.tv.retrotv.RetroBridgeConfig.token.takeIf { it.isNotBlank() }?.let {
                header("X-RetroTV-Token", it)
            }
        }

    private fun JSONArray?.toStrings(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i, "").trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }

    private fun parseRundown(obj: JSONObject?): List<RetroKnnRundownTurn> {
        if (obj == null) return emptyList()
        val turnsArr = obj.optJSONArray("turns") ?: return emptyList()
        return buildList {
            for (i in 0 until turnsArr.length()) {
                val t = turnsArr.optJSONObject(i) ?: continue
                val start = t.optLong("start_ms", -1L)
                val end = t.optLong("end_ms", -1L)
                val storyIndex = t.optInt("story_index", -1)
                if (start < 0L || end <= start || storyIndex < -1) continue
                add(
                    RetroKnnRundownTurn(
                        startMs = start,
                        endMs = end,
                        storyIndex = storyIndex,
                        anchor = t.optString("anchor", ""),
                        text = t.optString("text", "")
                    )
                )
            }
        }
    }

    suspend fun fetchKnnNews(force: Boolean = false): RetroKnnBroadcast = withContext(Dispatchers.IO) {
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/knn" + if (force) "?force=true" else ""
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body.string()
                    val root = JSONObject(body)
                    val host = root.optJSONObject("host")
                    val storiesArr = root.optJSONArray("stories")
                    val stories = buildList {
                        if (storiesArr != null) {
                            for (i in 0 until storiesArr.length()) {
                                val s = storiesArr.optJSONObject(i) ?: continue
                                add(
                                    RetroKnnStory(
                                        category = s.optString("category", "NEWS"),
                                        headline = s.optString("headline", ""),
                                        summary = s.optString("summary", ""),
                                        badge = s.optString("badge", "LIVE"),
                                        accentHex = s.optString("accent", "#38bdf8"),
                                        anchor = s.optString("anchor", "Graham MacAllister"),
                                        imageUrl = resolveUrl(s.optString("image_url", ""))
                                    )
                                )
                            }
                        }
                    }
                    val rundown = parseRundown(root.optJSONObject("rundown"))
                    return@withContext RetroKnnBroadcast(
                        dateKey = root.optString("date_key", ""),
                        live = root.optBoolean("live", false),
                        stationName = root.optString("station_name", "KNN • KINGSCLEAR NEWS NETWORK"),
                        seasonTheme = root.optString("season_theme", "Evening Edition"),
                        tagline = root.optString("tagline", "LOCAL NEWS & TELEMETRY"),
                        hostName = host?.optString("name", "Malcolm MacLeod") ?: "Malcolm MacLeod",
                        hostTitle = host?.optString("title", "KNN Evening Anchor") ?: "KNN Evening Anchor",
                        stories = stories,
                        hostSegments = root.optJSONArray("host_segments").toStrings(),
                        tickerItems = root.optJSONArray("ticker_items").toStrings(),
                        narrationUrl = resolveUrl(root.optString("narration_url", "")),
                        musicUrl = resolveUrl(root.optString("music_url", "")),
                        musicTitle = root.optString("music_title", ""),
                        rundown = rundown,
                        narrationRevision = root.optString("narration_revision", ""),
                        updatedAtSec = root.optLong("updated_at", 0L)
                    )
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "LAN KNN bridge unavailable (using public 1994 news fallback): ${e.message}")
        }
        genericKnnFallback()
    }

    suspend fun fetchVacuumStatus(): RetroVacuumStatus = withContext(Dispatchers.IO) {
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/vacuums"
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = JSONObject(resp.body.string())
                    val arr = root.optJSONArray("robots")
                    val robots = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val r = arr.optJSONObject(i) ?: continue
                                add(
                                    RetroRobotInfo(
                                        id = r.optString("id", "bot$i"),
                                        name = r.optString("name", "Robot"),
                                        floor = r.optString("floor", "Main"),
                                        state = r.optString("state", "docked"),
                                        batteryPct = r.optInt("battery_pct", 100),
                                        lastAreaM2 = r.optDouble("last_area_m2", 0.0),
                                        lastDurationMin = r.optDouble("last_duration_min", 0.0),
                                        totalAreaM2 = r.optInt("total_area_m2", 0),
                                        totalCleanings = r.optInt("total_cleanings", 0),
                                        filterPct = r.optInt("filter_pct", 90),
                                        mainBrushPct = r.optInt("main_brush_pct", 90),
                                        sideBrushPct = r.optInt("side_brush_pct", 80),
                                        workMode = r.optString("work_mode", "Vacuum & Mop"),
                                        mopAttached = r.optBoolean("mop_attached", true),
                                        mapUrl = resolveUrl(r.optString("map_url", ""))
                                    )
                                )
                            }
                        }
                    }
                    return@withContext RetroVacuumStatus(
                        live = root.optBoolean("live", false),
                        stationName = root.optString("station_name", "ROBO-TV • ROBOT COMMAND"),
                        robots = robots,
                        tickerItems = root.optJSONArray("ticker_items").toStrings()
                    )
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "LAN Vacuum bridge unavailable (using demo fallback): ${e.message}")
        }
        genericVacuumFallback()
    }

    suspend fun sendVacuumCommand(robotId: String, action: String): String = withContext(Dispatchers.IO) {
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/vacuums/command"
        try {
            val payload = JSONObject().apply {
                put("robot", robotId)
                put("action", action)
            }.toString()
            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(JSON_MEDIA))
                .lanToken()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = JSONObject(resp.body.string())
                    return@withContext root.optString("message", "Command dispatched!")
                }
                return@withContext "Command failed (HTTP ${resp.code})"
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext "Demo mode — connect Home Assistant LAN bridge to dispatch!"
        }
    }

    suspend fun fetchWarRoom(): RetroWarRoomTelemetry = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$LAN_BRIDGE_BASE/api/lan/retrotv/warroom").get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = JSONObject(resp.body.string())
                    return@withContext RetroWarRoomTelemetry(
                        live = root.optBoolean("live", false),
                        lightsOn = root.optInt("lights_on", 0),
                        lightsTotal = root.optInt("lights_total", 0),
                        gilbertState = root.optString("gilbert_state", "docked"),
                        anneState = root.optString("anne_state", "docked"),
                        gasRegular = root.optString("gas_regular", "1.499"),
                        deliveries = root.optString("deliveries", "All quiet"),
                        activeMedia = root.optJSONArray("active_media").toStrings()
                    )
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        RetroWarRoomTelemetry()
    }

    suspend fun executeWarRoomAction(action: String): String = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("action", action).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder().url("$LAN_BRIDGE_BASE/api/lan/retrotv/warroom/action").post(body).lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    return@withContext JSONObject(resp.body.string()).optString("message", "Executed!")
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        "Demo mode — connect LAN bridge for live Home Assistant control!"
    }

    suspend fun fetchCherIntro(): RetroCherIntro? = withContext(Dispatchers.IO) {
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/cher/intro"
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = JSONObject(resp.body.string())
                    return@withContext RetroCherIntro(
                        hostName = root.optString("host_name", "Cher Superfan"),
                        line = root.optString("line", ""),
                        audioUrl = resolveUrl(root.optString("audio_url", ""))
                    )
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        null
    }

    private fun genericKnnFallback(): RetroKnnBroadcast = RetroKnnBroadcast(
        live = false,
        stationName = "KNN • CABLE NEWS NETWORK '94",
        seasonTheme = "Classic 1994 Evening Edition",
        tagline = "24-HOUR RETRO TELEVISION NEWS DESK",
        hostName = "Malcolm MacLeod",
        hostTitle = "KNN Evening Anchor",
        stories = listOf(
            RetroKnnStory("TOP STORY", "CD-ROM DRIVES SURGE IN HOME COMPUTERS", "Analysts say multimedia PCs with 4X drives will dominate living rooms by 1996.", "1994", "#38bdf8"),
            RetroKnnStory("AT THE PUMPS", "REGIONAL GAS PRICES STEADY FOR THE WEEKEND", "Motorists enjoying calm highway traffic ahead of tonight's primetime lineup.", "GAS", "#facc15"),
            RetroKnnStory("ENTERTAINMENT", "FRIDAY NIGHT VIDEO RENTALS HIT RECORD HIGH", "Be kind, please rewind — new releases flying off local video store shelves.", "VIDEO", "#c084fc")
        ),
        hostSegments = listOf(
            "Good evening, I'm Malcolm MacLeod with your 1994 Cable News Network evening edition.",
            "Connect your Home Assistant LAN bridge for live local gas prices, deliveries, calendars, and weather alerts!"
        ),
        tickerItems = listOf(
            "KNN CABLE NEWS '94 • CLASSIC RETRO BROADCAST",
            "TUNE TO CH 02 FOR WEATHER • CH 18/54/55 FOR STAR TREK 24/7"
        )
    )

    private fun genericVacuumFallback(): RetroVacuumStatus = RetroVacuumStatus(
        live = false,
        stationName = "ROBO-TV • HOME ROBOTICS COMMAND",
        robots = listOf(
            RetroRobotInfo("bot1", "Robo-Vac Alpha", "Main Floor", "docked", 100, 28.0, 35.0, 1240, 98, 88, 90, 76, "Vacuum & Mop", true, ""),
            RetroRobotInfo("bot2", "Robo-Vac Beta", "Upstairs", "docked", 100, 15.0, 24.0, 2100, 185, 80, 86, 70, "Vacuum & Mop", true, "")
        ),
        tickerItems = listOf("CONNECT HOME ASSISTANT LAN BRIDGE FOR LIVE ROBOT VACUUM MAPS & CONTROLS")
    )
}
