package com.nuvio.tv.retrotv.weather

import android.util.Log
import com.nuvio.tv.retrotv.cache.RetroAiChannelCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    val mood: String = "neutral",
    val text: String
)

data class RetroBtcTicker(
    val usd: Double = 0.0,
    val cad: Double = 0.0,
    val change24h: Double = 0.0,
    val label: String = ""
)

data class RetroKnnBroadcast(
    val dateKey: String = "",
    val live: Boolean = false,
    val stationName: String = "KNN • KINGSCLEAR NEWS NETWORK",
    val seasonTheme: String = "CBC Maritimes • Hourly Edition",
    val tagline: String = "LOCAL NEWS, WORLD, TECH & ECONOMY DESK",
    val hostName: String = "Graham MacAllister",
    val hostTitle: String = "KNN Evening Anchor",
    val btcTicker: RetroBtcTicker? = null,
    val stories: List<RetroKnnStory> = emptyList(),
    val hostSegments: List<String> = emptyList(),
    val tickerItems: List<String> = emptyList(),
    val narrationUrl: String = "",
    val musicUrl: String = "",
    val musicTitle: String = "",
    val rundown: List<RetroKnnRundownTurn> = emptyList(),
    val totalDurationMs: Long = 0L,
    val narrationRevision: String = "",
    val lipSyncFrames: String = "",
    val lipSyncFps: Int = 15,
    val lipSyncChoreo: String = "",
    val updatedAtSec: Long = 0
)

data class RetroMarqueeItem(
    val id: String,
    val title: String,
    val mediaType: String,
    val rating: Double,
    val stars: String,
    val posterUrl: String,
    val releaseDate: String,
    val episodeCode: String = "",
    val episodeTitle: String = "",
    val overview: String = "",
    val isTracked: Boolean = false,
    val isRewatch: Boolean = false,
    val trailerStreamUrl: String = ""
)

data class RetroMarqueeCalEntry(
    val dayTag: String,
    val date: String,
    val title: String,
    val kind: String,
    val episodeCode: String,
    val episodeTitle: String,
    val rating: Double,
    val posterUrl: String,
    val isTracked: Boolean
)

data class RetroMarqueeRundownTurn(
    val startMs: Long,
    val endMs: Long,
    val slide: String,
    val featuredIndex: Int,
    val badge: String,
    val text: String
)

data class RetroMarqueeBroadcast(
    val dateKey: String = "",
    val live: Boolean = false,
    val stationName: String = "THE MARQUEE • WHAT TO WATCH W/ MAZEL MOVIETON",
    val tagline: String = "DAILY TV & MOVIE SHOW",
    val hostName: String = "Mazel Movieton",
    val tonightTv: List<RetroMarqueeItem> = emptyList(),
    val newMovies: List<RetroMarqueeItem> = emptyList(),
    val topPicks: List<RetroMarqueeItem> = emptyList(),
    val calendar: List<RetroMarqueeCalEntry> = emptyList(),
    val rundown: List<RetroMarqueeRundownTurn> = emptyList(),
    val totalDurationMs: Long = 0L,
    val hostSegments: List<String> = emptyList(),
    val tickerItems: List<String> = emptyList(),
    val lipSyncFrames: String = "",
    val lipSyncFps: Int = 15,
    val lipSyncChoreo: String = "",
    val narrationUrl: String = "",
    val musicUrl: String = "",
    val musicTitle: String = ""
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

data class RetroGuideV2Ad(
    val id: String,
    val badge: String,
    val channelNum: Int?,
    val headline: String,
    val subline: String,
    val footer: String,
    val artKey: String,
    val artUrl: String,
    val bgTopHex: String,
    val bgBottomHex: String,
    val accentHex: String,
    val tag: String
)

data class RetroGuideV2Payload(
    val ticker: String = "",
    val announcerAudioUrl: String = "",
    val ads: List<RetroGuideV2Ad> = emptyList()
)

data class RetroCherIntro(
    val hostName: String,
    val line: String,
    val audioUrl: String
)

data class RetroEclipseIntroTurn(
    val speaker: String,
    val name: String,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class RetroEclipseTop10Item(
    val rank: Int,
    val movement: String,
    val badge: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "",
    val releaseYear: String = "",
    val artistBio: String = "",
    val artworkUrl: String,
    val musicVideoStreamUrl: String = "",
    val reason: String,
    val vjHost: String,
    val vjName: String,
    val introAudioUrl: String,
    val introDurationMs: Long,
    val introTurns: List<RetroEclipseIntroTurn>,
    val lipSyncFrames: String = "",
    val lipSyncFps: Int = 15,
    val lipSyncChoreo: String = "",
    val trackStreamUrl: String,
    val trackDurationMs: Long
)

data class RetroEclipseTop10Show(
    val weekKey: String = "",
    val playlistName: String = "Hindsight's Hit List | 10 for Mike",
    val liveRank: Int = 10,
    val livePhase: String = "intro",
    val liveOffsetMs: Long = 0L,
    val items: List<RetroEclipseTop10Item> = emptyList(),
    val ticker: List<String> = emptyList()
)

data class RetroEllaRundownTurn(
    val id: String,
    val badge: String,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class RetroEllaStop(
    val date: String,
    val dayLabel: String,
    val place: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val kind: String,
    val mooring: String,
    val arrival: String,
    val departure: String,
    val allAboard: String,
    val highlight: String,
    val coffee: String,
    val lgbtq: String,
    val tip: String,
    val phrase: String
)

data class RetroEllaWeather(
    val city: String,
    val tempC: Double,
    val condition: String
)

data class RetroEllaVideo(
    val youtubeId: String,
    val title: String,
    val category: String,
    val streamUrl: String
)

data class RetroDepartureLoungeShow(
    val dayKey: String = "",
    val tagline: String = "Departure Lounge with Ella Geeb-Tee: Going places, fabulously.",
    val daysToDeparture: Int = 0,
    val daysToEmbark: Int = 0,
    val eurToCad: Double = 1.54,
    val spotlight: RetroEllaStop? = null,
    val itinerary: List<RetroEllaStop> = emptyList(),
    val weather: List<RetroEllaWeather> = emptyList(),
    val videos: List<RetroEllaVideo> = emptyList(),
    val audioUrl: String = "",
    val rundown: List<RetroEllaRundownTurn> = emptyList(),
    val lipSyncFrames: String = "",
    val lipSyncFps: Int = 15,
    val lipSyncChoreo: String = "",
    val ticker: List<String> = emptyList()
)

data class RetroReelzClip(
    val youtubeId: String,
    val title: String,
    val creator: String,
    val category: String,
    val durationSec: Int,
    val tags: String,
    val streamUrl: String = ""
)

data class RetroReelzFeed(
    val updatedAt: String = "",
    val startIndex: Int = 0,
    val reels: List<RetroReelzClip> = emptyList()
)

@Singleton
class RetroExtraChannelsRepository private constructor(
    private val aiCacheOverride: RetroAiChannelCache?,
    @Suppress("UNUSED_PARAMETER") marker: Int
) {
    @Inject
    constructor(aiCache: RetroAiChannelCache) : this(aiCacheOverride = aiCache, marker = 0)

    constructor() : this(aiCacheOverride = null, marker = 0)

    private val aiCache: RetroAiChannelCache?
        get() = aiCacheOverride ?: RetroAiChannelCache.activeInstance

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "RetroExtraChannelsRepo"
        private val LAN_BRIDGE_BASE: String
            get() = com.nuvio.tv.retrotv.RetroBridgeConfig.baseUrl
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private const val TTL_KNN_MS = 180_000L
        private const val TTL_SHOW_MS = 600_000L
        private const val KEY_KNN = "knn"
        private const val KEY_MARQUEE = "marquee"
        private const val KEY_TOP10 = "eclipse_top10"
        private const val KEY_LOUNGE = "departure_lounge"
        private const val KEY_REELZ = "reelz"
        private const val KEY_GUIDE_ADS = "guide_ads"
    }

    @Volatile private var cachedKnn: RetroKnnBroadcast? = null
    @Volatile private var cachedKnnAtMs: Long = 0L
    @Volatile private var cachedMarquee: RetroMarqueeBroadcast? = null
    @Volatile private var cachedMarqueeAtMs: Long = 0L
    @Volatile private var cachedTop10: RetroEclipseTop10Show? = null
    @Volatile private var cachedTop10AtMs: Long = 0L
    @Volatile private var cachedLounge: RetroDepartureLoungeShow? = null
    @Volatile private var cachedLoungeAtMs: Long = 0L
    @Volatile private var cachedReelz: RetroReelzFeed? = null
    @Volatile private var cachedReelzAtMs: Long = 0L
    @Volatile private var cachedGuideAds: RetroGuideV2Payload? = null
    @Volatile private var cachedGuideAdsAtMs: Long = 0L

    fun peekCachedKnn(): RetroKnnBroadcast? = cachedKnn
    fun peekCachedMarquee(): RetroMarqueeBroadcast? = cachedMarquee
    fun peekCachedEclipseTop10(): RetroEclipseTop10Show? = cachedTop10
    fun peekCachedDepartureLounge(): RetroDepartureLoungeShow? = cachedLounge
    fun peekCachedReelz(): RetroReelzFeed? = cachedReelz
    fun peekCachedGuideAds(): RetroGuideV2Payload? = cachedGuideAds

    fun hydrateFromDiskCache() {
        val c = aiCache ?: return
        if (cachedKnn == null) {
            c.readJson(KEY_KNN)?.let { e ->
                runCatching { parseKnnPayload(JSONObject(e.body), includeCbcFallback = false) }.getOrNull()?.let {
                    cachedKnn = it
                    cachedKnnAtMs = e.savedAtMs
                }
            }
        }
        if (cachedMarquee == null) {
            c.readJson(KEY_MARQUEE)?.let { e ->
                runCatching { parseMarqueePayload(JSONObject(e.body)) }.getOrNull()?.let {
                    cachedMarquee = it
                    cachedMarqueeAtMs = e.savedAtMs
                }
            }
        }
        if (cachedTop10 == null) {
            c.readJson(KEY_TOP10)?.let { e ->
                runCatching { parseEclipseTop10Payload(JSONObject(e.body)) }.getOrNull()?.let {
                    cachedTop10 = it
                    cachedTop10AtMs = e.savedAtMs
                }
            }
        }
        if (cachedLounge == null) {
            c.readJson(KEY_LOUNGE)?.let { e ->
                runCatching { parseDepartureLoungePayload(JSONObject(e.body)) }.getOrNull()?.let {
                    cachedLounge = it
                    cachedLoungeAtMs = e.savedAtMs
                }
            }
        }
        if (cachedReelz == null) {
            c.readJson(KEY_REELZ)?.let { e ->
                runCatching { parseReelzPayload(JSONObject(e.body)) }.getOrNull()?.let {
                    cachedReelz = it
                    cachedReelzAtMs = e.savedAtMs
                }
            }
        }
        if (cachedGuideAds == null) {
            c.readJson(KEY_GUIDE_ADS)?.let { e ->
                runCatching { parseGuideAdsPayload(JSONObject(e.body)) }.getOrNull()?.let {
                    cachedGuideAds = it
                    cachedGuideAdsAtMs = e.savedAtMs
                }
            }
        }
    }

    private fun prefetchAudioUrls(vararg urls: String?) {
        val c = aiCache ?: return
        val token = com.nuvio.tv.retrotv.RetroBridgeConfig.token
        urls.filterNotNull().filter { it.isNotBlank() }.distinct().forEach { url ->
            bgScope.launch {
                c.prefetchAudio(url = url, client = client, authToken = token)
            }
        }
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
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

    private fun parseRundown(root: JSONObject): List<RetroKnnRundownTurn> {
        val turnsArr = root.optJSONArray("rundown")
            ?: root.optJSONObject("rundown")?.optJSONArray("turns")
            ?: return emptyList()
        return buildList {
            for (i in 0 until turnsArr.length()) {
                val t = turnsArr.optJSONObject(i) ?: continue
                val start = t.optLong("start_ms", -1L)
                val end = t.optLong("end_ms", -1L)
                val storyIndex = t.optInt("story_index", 0)
                if (start < 0L || end <= start) continue
                add(
                    RetroKnnRundownTurn(
                        startMs = start,
                        endMs = end,
                        storyIndex = storyIndex,
                        anchor = t.optString("anchor", ""),
                        mood = t.optString("mood", "neutral"),
                        text = t.optString("text", "")
                    )
                )
            }
        }
    }

    private fun parseKnnPayload(root: JSONObject, includeCbcFallback: Boolean = true): RetroKnnBroadcast {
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
        val mergedStories = if (stories.size >= 5 || !includeCbcFallback) {
            stories
        } else {
            val cbcExtras = fetchLiveCbcRssStories()
            val existingHeadlines = stories.map { it.headline.lowercase() }.toSet()
            (stories + cbcExtras.filterNot { it.headline.lowercase() in existingHeadlines }).take(8)
        }
        val rundown = parseRundown(root)
        val btcObj = root.optJSONObject("btc_ticker")
        val btcTicker = btcObj?.takeIf { it.optDouble("usd", 0.0) > 0.0 }?.let {
            RetroBtcTicker(
                usd = it.optDouble("usd", 0.0),
                cad = it.optDouble("cad", 0.0),
                change24h = it.optDouble("change_24h", 0.0),
                label = it.optString("label", "")
            )
        }
        return RetroKnnBroadcast(
            dateKey = root.optString("date_key", ""),
            live = root.optBoolean("live", false) || mergedStories.isNotEmpty(),
            stationName = root.optString("station_name", "KNN • KINGSCLEAR NEWS NETWORK"),
            seasonTheme = root.optString("season_theme", "Hourly Edition"),
            tagline = root.optString("tagline", "LOCAL NEWS, WORLD, TECH & ECONOMY"),
            hostName = host?.optString("name", "Graham MacAllister") ?: "Graham MacAllister",
            hostTitle = host?.optString("title", "KNN Evening Anchor") ?: "KNN Evening Anchor",
            btcTicker = btcTicker,
            stories = mergedStories,
            hostSegments = root.optJSONArray("host_segments").toStrings(),
            tickerItems = root.optJSONArray("ticker_items").toStrings().ifEmpty {
                mergedStories.map { "${it.category}: ${it.headline}" }
            },
            narrationUrl = resolveUrl(root.optString("narration_url", "")),
            musicUrl = resolveUrl(root.optString("music_url", "")),
            musicTitle = root.optString("music_title", ""),
            rundown = rundown,
            totalDurationMs = root.optLong("total_duration_ms", rundown.lastOrNull()?.endMs ?: 0L),
            narrationRevision = root.optString("narration_revision", ""),
            lipSyncFrames = root.optJSONObject("lip_sync")?.let { it.optString("v2_frames", "").ifEmpty { it.optString("frames", "") } }.orEmpty(),
            lipSyncFps = root.optJSONObject("lip_sync")?.let { if (it.optString("v2_frames", "").isNotEmpty()) it.optInt("v2_fps", 20) else it.optInt("fps", 15) }?.coerceIn(5, 30) ?: 15,
            lipSyncChoreo = root.optJSONObject("lip_sync")?.optString("choreo", "").orEmpty(),
            updatedAtSec = root.optLong("updated_at", System.currentTimeMillis() / 1000L)
        )
    }

    suspend fun fetchKnnNews(force: Boolean = false, allowStale: Boolean = true): RetroKnnBroadcast = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedKnn == null) hydrateFromDiskCache()
        val hit = cachedKnn
        if (!force && hit != null) {
            if ((now - cachedKnnAtMs) < TTL_KNN_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchKnnNews(force = false, allowStale = false) } }
                return@withContext hit
            }
        }
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/knn" + if (force) "?force=true" else ""
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body.string()
                    val parsed = parseKnnPayload(JSONObject(body))
                    aiCache?.writeJson(KEY_KNN, body)
                    cachedKnn = parsed
                    cachedKnnAtMs = System.currentTimeMillis()
                    prefetchAudioUrls(parsed.narrationUrl, parsed.musicUrl)
                    return@withContext parsed
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "LAN KNN bridge unavailable (trying cached / CBC RSS): ${e.message}")
        }
        if (hit != null) return@withContext hit
        val liveCbc = fetchLiveCbcRssStories()
        if (liveCbc.isNotEmpty()) {
            return@withContext RetroKnnBroadcast(
                live = true,
                stationName = "KNN • CBC MARITIMES DESK",
                seasonTheme = "CBC News • Top Stories of the Hour",
                tagline = "NEW BRUNSWICK & NATIONAL EVENING DESK",
                hostName = "Graham MacAllister",
                hostTitle = "Senior Evening Anchor",
                stories = liveCbc,
                tickerItems = liveCbc.map { "${it.category}: ${it.headline}" },
                updatedAtSec = System.currentTimeMillis() / 1000L
            )
        }
        genericKnnFallback()
    }

    private fun fetchLiveCbcRssStories(): List<RetroKnnStory> {
        val feeds = listOf(
            "NEW BRUNSWICK" to "https://www.cbc.ca/webfeed/rss/rss-canada-newbrunswick",
            "CANADA" to "https://www.cbc.ca/webfeed/rss/rss-topstories"
        )
        val out = mutableListOf<RetroKnnStory>()
        val seen = mutableSetOf<String>()
        val itemRegex = Regex("<item>(.*?)</item>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val titleRegex = Regex("<title><!\\[CDATA\\[(.*?)]]></title>|<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val descRegex = Regex("<description><!\\[CDATA\\[(.*?)]]></description>|<description>(.*?)</description>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val imgRegex = Regex("src=['\"](https?://[^'\"]+)['\"]", RegexOption.IGNORE_CASE)

        for ((category, feedUrl) in feeds) {
            if (out.size >= 7) break
            runCatching {
                val req = Request.Builder()
                    .url(feedUrl)
                    .header("User-Agent", "NuvioTV/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val xml = resp.body?.string().orEmpty()
                    for (match in itemRegex.findAll(xml)) {
                        if (out.size >= 7) break
                        val block = match.groupValues[1]
                        val tMatch = titleRegex.find(block)
                        val headline = (tMatch?.groupValues?.get(1)?.ifBlank { tMatch.groupValues[2] }.orEmpty())
                            .replace("&amp;", "&")
                            .replace("&quot;", "\"")
                            .replace("&#39;", "'")
                            .trim()
                        if (headline.isBlank() || !seen.add(headline.lowercase())) continue
                        val dMatch = descRegex.find(block)
                        val rawDesc = dMatch?.groupValues?.get(1)?.ifBlank { dMatch.groupValues[2] }.orEmpty()
                        val imgUrl = imgRegex.find(rawDesc)?.groupValues?.get(1).orEmpty()
                        val cleanSummary = rawDesc
                            .replace(Regex("<[^>]+>"), " ")
                            .replace("&amp;", "&")
                            .replace("&quot;", "\"")
                            .replace("&#39;", "'")
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        out.add(
                            RetroKnnStory(
                                category = category,
                                headline = headline,
                                summary = cleanSummary.ifBlank { headline },
                                badge = if (category == "NEW BRUNSWICK") "NB LIVE" else "TOP STORY",
                                accentHex = if (category == "NEW BRUNSWICK") "#EF4444" else "#38BDF8",
                                anchor = "Graham MacAllister",
                                imageUrl = imgUrl
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    private fun parseMarqueePayload(root: JSONObject): RetroMarqueeBroadcast {
        fun parseItems(arr: JSONArray?): List<RetroMarqueeItem> = buildList {
            if (arr == null) return@buildList
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    RetroMarqueeItem(
                        id = o.optString("id", "m_$i"),
                        title = o.optString("title", ""),
                        mediaType = o.optString("media_type", "tv"),
                        rating = o.optDouble("rating", 7.5),
                        stars = o.optString("stars", "★★★★☆"),
                        posterUrl = resolveUrl(o.optString("poster_url", "")),
                        releaseDate = o.optString("release_date", ""),
                        episodeCode = o.optString("episode_code", ""),
                        episodeTitle = o.optString("episode_title", ""),
                        overview = o.optString("overview", ""),
                        isTracked = o.optBoolean("is_tracked", false),
                        isRewatch = o.optBoolean("is_rewatch", false),
                        trailerStreamUrl = resolveUrl(o.optString("trailer_stream_url", ""))
                    )
                )
            }
        }
        val calArr = root.optJSONArray("calendar")
        val calendar = buildList {
            if (calArr != null) {
                for (i in 0 until calArr.length()) {
                    val c = calArr.optJSONObject(i) ?: continue
                    add(
                        RetroMarqueeCalEntry(
                            dayTag = c.optString("day_tag", "THIS WEEK"),
                            date = c.optString("date", ""),
                            title = c.optString("title", ""),
                            kind = c.optString("kind", "TV"),
                            episodeCode = c.optString("episode_code", "NEW"),
                            episodeTitle = c.optString("episode_title", ""),
                            rating = c.optDouble("rating", 7.5),
                            posterUrl = resolveUrl(c.optString("poster_url", "")),
                            isTracked = c.optBoolean("is_tracked", false)
                        )
                    )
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
                        RetroMarqueeRundownTurn(
                            startMs = s,
                            endMs = e,
                            slide = t.optString("slide", "tonight"),
                            featuredIndex = t.optInt("featured_index", 0),
                            badge = t.optString("badge", "THE MARQUEE"),
                            text = t.optString("text", "")
                        )
                    )
                }
            }
        }
        return RetroMarqueeBroadcast(
            dateKey = root.optString("date_key", ""),
            live = root.optBoolean("live", false),
            stationName = root.optString("station_name", "THE MARQUEE • WHAT TO WATCH W/ MAZEL MOVIETON"),
            tagline = root.optString("tagline", "DAILY TV & MOVIE SHOW"),
            hostName = root.optJSONObject("host")?.optString("name", "Mazel Movieton") ?: "Mazel Movieton",
            tonightTv = parseItems(root.optJSONArray("tonight_tv")),
            newMovies = parseItems(root.optJSONArray("new_movies")),
            topPicks = parseItems(root.optJSONArray("top_picks")),
            calendar = calendar,
            rundown = rundown,
            totalDurationMs = root.optLong("total_duration_ms", rundown.lastOrNull()?.endMs ?: 0L),
            hostSegments = root.optJSONArray("host_segments").toStrings(),
            tickerItems = root.optJSONArray("ticker_items").toStrings(),
            lipSyncFrames = root.optJSONObject("lip_sync")?.let { it.optString("v2_frames", "").ifEmpty { it.optString("frames", "") } }.orEmpty(),
            lipSyncFps = root.optJSONObject("lip_sync")?.let { if (it.optString("v2_frames", "").isNotEmpty()) it.optInt("v2_fps", 20) else it.optInt("fps", 15) }?.coerceIn(5, 30) ?: 15,
            lipSyncChoreo = root.optJSONObject("lip_sync")?.optString("choreo", "").orEmpty(),
            narrationUrl = resolveUrl(root.optString("narration_url", "")),
            musicUrl = resolveUrl(root.optString("music_url", "")),
            musicTitle = root.optString("music_title", "")
        )
    }

    suspend fun fetchMarqueeShow(force: Boolean = false, allowStale: Boolean = true): RetroMarqueeBroadcast = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedMarquee == null) hydrateFromDiskCache()
        val hit = cachedMarquee
        if (!force && hit != null) {
            if ((now - cachedMarqueeAtMs) < TTL_SHOW_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchMarqueeShow(force = false, allowStale = false) } }
                return@withContext hit
            }
        }
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/marquee" + if (force) "?force=true" else ""
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body.string()
                    val parsed = parseMarqueePayload(JSONObject(body))
                    aiCache?.writeJson(KEY_MARQUEE, body)
                    cachedMarquee = parsed
                    cachedMarqueeAtMs = System.currentTimeMillis()
                    prefetchAudioUrls(parsed.narrationUrl, parsed.musicUrl)
                    return@withContext parsed
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "LAN Marquee unavailable: ${e.message}")
        }
        hit ?: RetroMarqueeBroadcast()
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

    private fun parseEclipseTop10Payload(root: JSONObject): RetroEclipseTop10Show {
        val itemsArr = root.optJSONArray("items")
        val items = buildList {
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val o = itemsArr.optJSONObject(i) ?: continue
                    val turnsArr = o.optJSONArray("intro_turns")
                    val turns = buildList {
                        if (turnsArr != null) {
                            for (j in 0 until turnsArr.length()) {
                                val t = turnsArr.optJSONObject(j) ?: continue
                                add(
                                    RetroEclipseIntroTurn(
                                        speaker = t.optString("speaker", "jax"),
                                        name = t.optString("name", "VJ Jax"),
                                        text = t.optString("text", ""),
                                        startMs = t.optLong("start_ms", 0L),
                                        endMs = t.optLong("end_ms", 9000L)
                                    )
                                )
                            }
                        }
                    }
                    val ls = o.optJSONObject("lip_sync")
                    add(
                        RetroEclipseTop10Item(
                            rank = o.optInt("rank", 10 - i),
                            movement = o.optString("movement", "▲ +1"),
                            badge = o.optString("badge", "HIT LIST"),
                            title = o.optString("title", "Untitled"),
                            artist = o.optString("artist", "Unknown"),
                            album = o.optString("album", ""),
                            genre = o.optString("genre", ""),
                            releaseYear = o.optString("release_year", ""),
                            artistBio = o.optString("artist_bio", ""),
                            artworkUrl = o.optString("artwork_url", ""),
                            musicVideoStreamUrl = resolveUrl(o.optString("music_video_stream_url", "")),
                            reason = o.optString("reason", ""),
                            vjHost = o.optString("vj_host", "jax"),
                            vjName = o.optString("vj_name", "VJ Jax"),
                            introAudioUrl = resolveUrl(o.optString("intro_audio_url", "")),
                            introDurationMs = o.optLong("intro_duration_ms", 18000L),
                            introTurns = turns,
                            lipSyncFrames = ls?.let { it.optString("v2_frames", "").ifEmpty { it.optString("frames", "") } }.orEmpty(),
                            lipSyncFps = ls?.let { if (it.optString("v2_frames", "").isNotEmpty()) it.optInt("v2_fps", 20) else it.optInt("fps", 15) }?.coerceIn(5, 30) ?: 15,
                            lipSyncChoreo = ls?.optString("choreo", "").orEmpty(),
                            trackStreamUrl = resolveUrl(o.optString("track_stream_url", "")),
                            trackDurationMs = o.optLong("track_duration_ms", 220000L)
                        )
                    )
                }
            }
        }
        return RetroEclipseTop10Show(
            weekKey = root.optString("week_key", ""),
            playlistName = root.optString("playlist_name", "Hindsight's Hit List | 10 for Mike"),
            liveRank = root.optInt("live_rank", 10),
            livePhase = root.optString("live_phase", "intro"),
            liveOffsetMs = root.optLong("live_offset_ms", 0L),
            items = items,
            ticker = root.optJSONArray("ticker").toStrings()
        )
    }

    suspend fun fetchEclipseTop10(force: Boolean = false, allowStale: Boolean = true): RetroEclipseTop10Show? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedTop10 == null) hydrateFromDiskCache()
        val hit = cachedTop10
        if (!force && hit != null) {
            if ((now - cachedTop10AtMs) < TTL_SHOW_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchEclipseTop10(force = false, allowStale = false) } }
                return@withContext hit
            }
        }
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/eclipse-top10" + if (force) "?force=true" else ""
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext hit
                val body = resp.body.string()
                val parsed = parseEclipseTop10Payload(JSONObject(body))
                aiCache?.writeJson(KEY_TOP10, body)
                cachedTop10 = parsed
                cachedTop10AtMs = System.currentTimeMillis()
                val activeIntro = parsed.items.firstOrNull { it.rank == parsed.liveRank }?.introAudioUrl
                    ?: parsed.items.firstOrNull()?.introAudioUrl
                prefetchAudioUrls(activeIntro)
                return@withContext parsed
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Eclipse Top 10 fetch failed: ${e.message}")
            hit
        }
    }

    private fun parseDepartureLoungePayload(root: JSONObject): RetroDepartureLoungeShow {
        fun parseStop(o: JSONObject?): RetroEllaStop? {
            if (o == null) return null
            return RetroEllaStop(
                date = o.optString("date", ""),
                dayLabel = o.optString("day_label", ""),
                place = o.optString("place", ""),
                country = o.optString("country", ""),
                lat = o.optDouble("lat", 41.9),
                lon = o.optDouble("lon", 12.5),
                kind = o.optString("kind", "cruise"),
                mooring = o.optString("mooring", "dock"),
                arrival = o.optString("arrival", ""),
                departure = o.optString("departure", ""),
                allAboard = o.optString("all_aboard", ""),
                highlight = o.optString("highlight", ""),
                coffee = o.optString("coffee", ""),
                lgbtq = o.optString("lgbtq", ""),
                tip = o.optString("tip", ""),
                phrase = o.optString("phrase", "")
            )
        }
        val cd = root.optJSONObject("countdowns")
        val fx = root.optJSONObject("fx")
        val itinArr = root.optJSONArray("itinerary")
        val itin = buildList {
            if (itinArr != null) {
                for (i in 0 until itinArr.length()) {
                    parseStop(itinArr.optJSONObject(i))?.let { add(it) }
                }
            }
        }
        val wxArr = root.optJSONArray("weather")
        val wx = buildList {
            if (wxArr != null) {
                for (i in 0 until wxArr.length()) {
                    val w = wxArr.optJSONObject(i) ?: continue
                    add(RetroEllaWeather(w.optString("city", ""), w.optDouble("temp_c", 20.0), w.optString("condition", "Clear")))
                }
            }
        }
        val rdArr = root.optJSONArray("rundown")
        val rd = buildList {
            if (rdArr != null) {
                for (i in 0 until rdArr.length()) {
                    val t = rdArr.optJSONObject(i) ?: continue
                    add(
                        RetroEllaRundownTurn(
                            id = t.optString("id", ""),
                            badge = t.optString("badge", "DEPARTURE LOUNGE"),
                            title = t.optString("title", ""),
                            startMs = t.optLong("start_ms", 0L),
                            endMs = t.optLong("end_ms", 15000L),
                            text = t.optString("text", "")
                        )
                    )
                }
            }
        }
        val vidArr = root.optJSONArray("videos")
        val videos = buildList {
            if (vidArr != null) {
                for (i in 0 until vidArr.length()) {
                    val v = vidArr.optJSONObject(i) ?: continue
                    val yid = v.optString("youtube_id", "").trim()
                    val su = resolveUrl(v.optString("stream_url", ""))
                    if (yid.length == 11 && su.isNotBlank()) {
                        add(
                            RetroEllaVideo(
                                youtubeId = yid,
                                title = v.optString("title", "Mediterranean Travel Feature"),
                                category = v.optString("category", "DESTINATION"),
                                streamUrl = su
                            )
                        )
                    }
                }
            }
        }
        val lsObj = root.optJSONObject("lip_sync")
        return RetroDepartureLoungeShow(
            dayKey = root.optString("day_key", ""),
            tagline = root.optString("tagline", "Departure Lounge with Ella Geeb-Tee: Going places, fabulously."),
            daysToDeparture = cd?.optInt("days_to_departure", 0) ?: 0,
            daysToEmbark = cd?.optInt("days_to_embark", 0) ?: 0,
            eurToCad = fx?.optDouble("eur_to_cad", 1.54) ?: 1.54,
            spotlight = parseStop(cd?.optJSONObject("spotlight")),
            itinerary = itin,
            weather = wx,
            videos = videos,
            audioUrl = resolveUrl(root.optString("audio_url", "")),
            rundown = rd,
            lipSyncFrames = lsObj?.let { it.optString("v2_frames", "").ifEmpty { it.optString("frames", "") } }.orEmpty(),
            lipSyncFps = lsObj?.let { if (it.optString("v2_frames", "").isNotEmpty()) it.optInt("v2_fps", 20) else it.optInt("fps", 15) }?.coerceIn(5, 30) ?: 15,
            lipSyncChoreo = lsObj?.optString("choreo", "").orEmpty(),
            ticker = root.optJSONArray("ticker").toStrings()
        )
    }

    suspend fun fetchDepartureLounge(force: Boolean = false, allowStale: Boolean = true): RetroDepartureLoungeShow? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedLounge == null) hydrateFromDiskCache()
        val hit = cachedLounge
        if (!force && hit != null) {
            if ((now - cachedLoungeAtMs) < TTL_SHOW_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchDepartureLounge(force = false, allowStale = false) } }
                return@withContext hit
            }
        }
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/departure-lounge" + if (force) "?force=true" else ""
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext hit
                val body = resp.body.string()
                val parsed = parseDepartureLoungePayload(JSONObject(body))
                aiCache?.writeJson(KEY_LOUNGE, body)
                cachedLounge = parsed
                cachedLoungeAtMs = System.currentTimeMillis()
                prefetchAudioUrls(parsed.audioUrl)
                return@withContext parsed
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Departure Lounge fetch failed: ${e.message}")
            hit
        }
    }

    private fun parseReelzPayload(root: JSONObject): RetroReelzFeed {
        val arr = root.optJSONArray("reels")
        val reels = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    val yid = r.optString("youtube_id", "").trim()
                    if (yid.length == 11) {
                        add(
                            RetroReelzClip(
                                youtubeId = yid,
                                title = r.optString("title", "4ReelZ Viral Clip"),
                                creator = r.optString("creator", "4ReelZ"),
                                category = r.optString("category", "VIRAL NOW"),
                                durationSec = r.optInt("duration_sec", 42),
                                tags = r.optString("tags", "#4ReelZ"),
                                streamUrl = resolveUrl(r.optString("stream_url", "/api/lan/retrotv/yt/stream/$yid"))
                            )
                        )
                    }
                }
            }
        }
        return RetroReelzFeed(
            updatedAt = root.optString("updated_at", ""),
            startIndex = root.optInt("start_index", 0),
            reels = reels
        )
    }

    suspend fun fetchReelzFeed(force: Boolean = false, allowStale: Boolean = true): RetroReelzFeed? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedReelz == null) hydrateFromDiskCache()
        val hit = cachedReelz
        if (!force && hit != null) {
            if ((now - cachedReelzAtMs) < TTL_SHOW_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchReelzFeed(force = false, allowStale = false) } }
                return@withContext hit
            }
        }
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/reelz" + if (force) "?force=true" else ""
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext hit
                val body = resp.body.string()
                val parsed = parseReelzPayload(JSONObject(body))
                aiCache?.writeJson(KEY_REELZ, body)
                cachedReelz = parsed
                cachedReelzAtMs = System.currentTimeMillis()
                return@withContext parsed
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "4ReelZ fetch failed: ${e.message}")
            hit
        }
    }

    private fun parseGuideAdsPayload(root: JSONObject): RetroGuideV2Payload {
        val arr = root.optJSONArray("ads")
        val ads = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RetroGuideV2Ad(
                            id = o.optString("id", "ad_$i"),
                            badge = o.optString("badge", "KINGSCLEAR"),
                            channelNum = if (o.isNull("channel_num")) null else o.optInt("channel_num"),
                            headline = o.optString("headline", ""),
                            subline = o.optString("subline", ""),
                            footer = o.optString("footer", ""),
                            artKey = o.optString("art_key", ""),
                            artUrl = resolveUrl(o.optString("art_url", "")),
                            bgTopHex = o.optString("bg_top", "#0C2D94"),
                            bgBottomHex = o.optString("bg_bottom", "#061242"),
                            accentHex = o.optString("accent", "#FFE047"),
                            tag = o.optString("tag", "LOCAL 95 AD")
                        )
                    )
                }
            }
        }
        return RetroGuideV2Payload(
            ticker = root.optString("ticker", ""),
            announcerAudioUrl = resolveUrl(root.optString("announcer_audio_url", "")),
            ads = ads
        )
    }

    suspend fun fetchGuideV2Ads(allowStale: Boolean = true): RetroGuideV2Payload? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedGuideAds == null) hydrateFromDiskCache()
        val hit = cachedGuideAds
        if (hit != null) {
            if ((now - cachedGuideAdsAtMs) < TTL_SHOW_MS) return@withContext hit
            if (allowStale) {
                bgScope.launch { runCatching { fetchGuideV2Ads(allowStale = false) } }
                return@withContext hit
            }
        }
        val url = "$LAN_BRIDGE_BASE/api/lan/retrotv/guide/ads"
        try {
            val req = Request.Builder().url(url).get().lanToken().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext hit
                val body = resp.body.string()
                val parsed = parseGuideAdsPayload(JSONObject(body))
                aiCache?.writeJson(KEY_GUIDE_ADS, body)
                cachedGuideAds = parsed
                cachedGuideAdsAtMs = System.currentTimeMillis()
                return@withContext parsed
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Guide V2 ads fetch skipped: ${e.message}")
            hit
        }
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
