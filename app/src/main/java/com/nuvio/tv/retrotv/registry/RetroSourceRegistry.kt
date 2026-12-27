package com.nuvio.tv.retrotv.registry

import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Content classification for a retro broadcast source record.
 */
enum class RetroContentType {
    FULL_EPISODE,
    COMPILATION,
    CLIP,
    DOCUMENTARY,
    LIVE,
    METADATA_ONLY
}

/**
 * Truthful availability & verification state of a retro source record.
 */
enum class RetroSourceAvailability {
    VERIFIED_PLAYABLE,
    VERIFIED_LISTING,
    EXISTING_CATALOG,
    METADATA_ONLY,
    CANDIDATE,
    QUARANTINED
}

/**
 * Immutable record describing a single retro broadcast source in the local registry.
 */
data class RetroSourceRecord(
    val canonicalId: String,
    val provider: String,
    val contentType: RetroContentType,
    val title: String,
    val seriesTitle: String? = null,
    val episodeCode: String? = null,
    val eraYear: Int? = null,
    val durationSec: Int? = null,
    val region: String = "CA",
    val rightsStatus: String = "official_embed",
    val attribution: String = "",
    val sourceUrl: String = "",
    val playMode: String = "in_app_youtube",
    val themeTags: List<String> = emptyList(),
    val isSeasonal: Boolean = false,
    val isExplicit: Boolean = false,
    val discoveredAtMs: Long = 0L,
    val checkedAtMs: Long = 0L,
    val lastPlayableAtMs: Long = 0L,
    val availability: RetroSourceAvailability = RetroSourceAvailability.CANDIDATE,
    val failureReason: String? = null,
    val priority: Int = 0
)

/**
 * Audit summary for a channel's unique playable inventory.
 */
data class ChannelInventoryAudit(
    val channelId: String,
    val callSign: String,
    val totalItems: Int,
    val playableItems: Int,
    val uniquePlayableSec: Long,
    val quarantinedItems: Int,
    val metadataOnlyItems: Int,
    val hasSeasonalLeak: Boolean
) {
    val uniquePlayableHours: Double get() = uniquePlayableSec / 3600.0
}

/**
 * Thread-safe local source registry for Nuvio+ RetroTV.
 *
 * Uses [ConcurrentHashMap] for storage and reflection-free [JSONObject] serialization
 * so R8 full mode never breaks persistence.
 */
class RetroSourceRegistry {

    private val byCanonicalId = ConcurrentHashMap<String, RetroSourceRecord>()
    private val byNormalizedUrl = ConcurrentHashMap<String, String>()
    private val manuallyDisabled = ConcurrentHashMap.newKeySet<String>()
    private val sequence = AtomicLong(0L)

    fun register(record: RetroSourceRecord): Boolean {
        if (record.canonicalId.isBlank()) return false
        val normalizedUrl = normalizeUrl(record.sourceUrl)

        val existingByCanonical = byCanonicalId[record.canonicalId]
        if (existingByCanonical != null) {
            byCanonicalId[record.canonicalId] = record
            if (normalizedUrl.isNotEmpty()) {
                byNormalizedUrl[normalizedUrl] = record.canonicalId
            }
            return true
        }

        if (normalizedUrl.isNotEmpty()) {
            val existingCanonical = byNormalizedUrl[normalizedUrl]
            if (existingCanonical != null && existingCanonical != record.canonicalId) {
                return false
            }
        }

        byCanonicalId[record.canonicalId] = record
        if (normalizedUrl.isNotEmpty()) {
            byNormalizedUrl[normalizedUrl] = record.canonicalId
        }
        sequence.incrementAndGet()
        return true
    }

    fun registerAll(records: Iterable<RetroSourceRecord>): Int {
        var count = 0
        for (record in records) {
            if (register(record)) count++
        }
        return count
    }

    /**
     * Hydrates registry entries from a [RetroChannel]'s clip list without overwriting
     * already-quarantined or device-verified states.
     */
    fun registerChannelClips(channel: RetroChannel, nowMs: Long = System.currentTimeMillis()): Int {
        var added = 0
        for ((index, clip) in channel.clips.withIndex()) {
            val canonicalId = if (channel.kind == RetroChannelKind.HLS_LIVE) {
                "hls:${clip.youtubeId}"
            } else {
                "yt:${clip.youtubeId}"
            }
            val existing = byCanonicalId[canonicalId]
            if (existing != null) continue

            val url = clip.streamUrl ?: "https://www.youtube.com/watch?v=${clip.youtubeId}"
            val provider = if (channel.kind == RetroChannelKind.HLS_LIVE) "hls_live" else "youtube"
            val availability = when {
                channel.kind == RetroChannelKind.HLS_LIVE -> RetroSourceAvailability.EXISTING_CATALOG
                clip.attribution.isNotBlank() -> RetroSourceAvailability.VERIFIED_LISTING
                else -> RetroSourceAvailability.EXISTING_CATALOG
            }
            val record = RetroSourceRecord(
                canonicalId = canonicalId,
                provider = provider,
                contentType = if (channel.kind == RetroChannelKind.HLS_LIVE) RetroContentType.LIVE else clip.contentType,
                title = clip.title,
                eraYear = clip.eraYear,
                durationSec = clip.durationSec,
                region = "CA",
                rightsStatus = if (clip.attribution.isNotBlank()) "official_channel_embed" else "existing_catalog",
                attribution = clip.attribution,
                sourceUrl = url,
                playMode = if (channel.kind == RetroChannelKind.HLS_LIVE) "hls_player" else "in_app_youtube",
                themeTags = clip.themeTags,
                isSeasonal = channel.isHoliday || isChristmasContent(clip.title),
                isExplicit = !clip.familySafe,
                discoveredAtMs = nowMs,
                checkedAtMs = nowMs,
                availability = availability,
                priority = (100 - index).coerceAtLeast(1)
            )
            if (register(record)) added++
        }
        return added
    }

    fun get(canonicalId: String): RetroSourceRecord? = byCanonicalId[canonicalId]

    fun allRecords(): List<RetroSourceRecord> = byCanonicalId.values.toList()

    fun isDisabled(canonicalId: String): Boolean = manuallyDisabled.contains(canonicalId)

    fun quarantinedIds(): Set<String> =
        byCanonicalId.values
            .filter { it.availability == RetroSourceAvailability.QUARANTINED }
            .map { it.canonicalId }
            .toSet()

    fun quarantine(canonicalId: String, reason: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val existing = byCanonicalId[canonicalId] ?: return false
        byCanonicalId[canonicalId] = existing.copy(
            availability = RetroSourceAvailability.QUARANTINED,
            failureReason = reason,
            checkedAtMs = nowMs
        )
        return true
    }

    fun markPlayable(canonicalId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val existing = byCanonicalId[canonicalId] ?: return false
        byCanonicalId[canonicalId] = existing.copy(
            availability = RetroSourceAvailability.VERIFIED_PLAYABLE,
            lastPlayableAtMs = nowMs,
            checkedAtMs = nowMs,
            failureReason = null
        )
        return true
    }

    fun setManualDisabled(canonicalId: String, disabled: Boolean): Boolean {
        if (!byCanonicalId.containsKey(canonicalId)) return false
        if (disabled) {
            manuallyDisabled.add(canonicalId)
        } else {
            manuallyDisabled.remove(canonicalId)
        }
        return true
    }

    fun isEligibleForSchedule(
        record: RetroSourceRecord,
        allowSeasonal: Boolean,
        familyMode: Boolean,
        requireDeviceVerified: Boolean = false
    ): Boolean {
        if (manuallyDisabled.contains(record.canonicalId)) return false
        val statusOk = if (requireDeviceVerified) {
            record.availability == RetroSourceAvailability.VERIFIED_PLAYABLE
        } else {
            record.availability == RetroSourceAvailability.VERIFIED_PLAYABLE ||
                record.availability == RetroSourceAvailability.VERIFIED_LISTING ||
                record.availability == RetroSourceAvailability.EXISTING_CATALOG
        }
        if (!statusOk) return false
        if (!allowSeasonal && (record.isSeasonal || isChristmasContent(record.title))) return false
        if (familyMode && record.isExplicit) return false
        return true
    }

    fun auditChannel(
        channelId: String,
        callSign: String,
        ids: Iterable<String>
    ): ChannelInventoryAudit {
        var total = 0
        var playable = 0
        var uniquePlayableSec = 0L
        var quarantined = 0
        var metadataOnly = 0
        var seasonalLeak = false
        val seen = HashSet<String>()

        for (id in ids) {
            if (!seen.add(id)) continue
            val record = byCanonicalId[id] ?: continue
            total++

            when (record.availability) {
                RetroSourceAvailability.VERIFIED_PLAYABLE,
                RetroSourceAvailability.VERIFIED_LISTING,
                RetroSourceAvailability.EXISTING_CATALOG -> {
                    if (!manuallyDisabled.contains(id)) {
                        playable++
                        uniquePlayableSec += (record.durationSec ?: 0).coerceAtLeast(0).toLong()
                    }
                }
                RetroSourceAvailability.QUARANTINED -> quarantined++
                RetroSourceAvailability.METADATA_ONLY -> metadataOnly++
                RetroSourceAvailability.CANDIDATE -> Unit
            }

            if (record.isSeasonal || isChristmasContent(record.title)) {
                seasonalLeak = true
            }
        }

        return ChannelInventoryAudit(
            channelId = channelId,
            callSign = callSign,
            totalItems = total,
            playableItems = playable,
            uniquePlayableSec = uniquePlayableSec,
            quarantinedItems = quarantined,
            metadataOnlyItems = metadataOnly,
            hasSeasonalLeak = seasonalLeak
        )
    }

    fun serializeToJson(): String {
        val root = JSONObject()
        root.put("version", 1)

        val recordsArray = JSONArray()
        for (record in byCanonicalId.values) {
            recordsArray.put(recordToJson(record))
        }
        root.put("records", recordsArray)

        val disabledArray = JSONArray()
        for (id in manuallyDisabled) {
            disabledArray.put(id)
        }
        root.put("manuallyDisabled", disabledArray)

        return root.toString()
    }

    fun loadFromJson(json: String) {
        byCanonicalId.clear()
        byNormalizedUrl.clear()
        manuallyDisabled.clear()

        val root = JSONObject(json)
        val recordsArray = root.optJSONArray("records") ?: JSONArray()
        for (i in 0 until recordsArray.length()) {
            val obj = recordsArray.optJSONObject(i) ?: continue
            val record = recordFromJson(obj)
            if (record.canonicalId.isNotBlank()) {
                byCanonicalId[record.canonicalId] = record
                val normalizedUrl = normalizeUrl(record.sourceUrl)
                if (normalizedUrl.isNotEmpty()) {
                    byNormalizedUrl[normalizedUrl] = record.canonicalId
                }
            }
        }

        val disabledArray = root.optJSONArray("manuallyDisabled") ?: JSONArray()
        for (i in 0 until disabledArray.length()) {
            val id = disabledArray.optString(i, "")
            if (id.isNotEmpty()) manuallyDisabled.add(id)
        }
    }

    private fun normalizeUrl(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.trimEnd('/').lowercase()
    }

    private fun recordToJson(record: RetroSourceRecord): JSONObject {
        val obj = JSONObject()
        obj.put("canonicalId", record.canonicalId)
        obj.put("provider", record.provider)
        obj.put("contentType", record.contentType.name)
        obj.put("title", record.title)
        record.seriesTitle?.let { obj.put("seriesTitle", it) }
        record.episodeCode?.let { obj.put("episodeCode", it) }
        record.eraYear?.let { obj.put("eraYear", it) }
        record.durationSec?.let { obj.put("durationSec", it) }
        obj.put("region", record.region)
        obj.put("rightsStatus", record.rightsStatus)
        obj.put("attribution", record.attribution)
        obj.put("sourceUrl", record.sourceUrl)
        obj.put("playMode", record.playMode)

        val tagsArray = JSONArray()
        for (tag in record.themeTags) tagsArray.put(tag)
        obj.put("themeTags", tagsArray)

        obj.put("isSeasonal", record.isSeasonal)
        obj.put("isExplicit", record.isExplicit)
        obj.put("discoveredAtMs", record.discoveredAtMs)
        obj.put("checkedAtMs", record.checkedAtMs)
        obj.put("lastPlayableAtMs", record.lastPlayableAtMs)
        obj.put("availability", record.availability.name)
        record.failureReason?.let { obj.put("failureReason", it) }
        obj.put("priority", record.priority)
        return obj
    }

    private fun recordFromJson(obj: JSONObject): RetroSourceRecord {
        val contentType = parseEnum(
            obj.optString("contentType", RetroContentType.METADATA_ONLY.name),
            RetroContentType.METADATA_ONLY
        )
        val availability = parseEnum(
            obj.optString("availability", RetroSourceAvailability.CANDIDATE.name),
            RetroSourceAvailability.CANDIDATE
        )
        val tags = mutableListOf<String>()
        val tagsArray = obj.optJSONArray("themeTags")
        if (tagsArray != null) {
            for (i in 0 until tagsArray.length()) {
                val tag = tagsArray.optString(i, "")
                if (tag.isNotEmpty()) tags.add(tag)
            }
        }
        return RetroSourceRecord(
            canonicalId = obj.optString("canonicalId", ""),
            provider = obj.optString("provider", ""),
            contentType = contentType,
            title = obj.optString("title", ""),
            seriesTitle = obj.optStringOrNull("seriesTitle"),
            episodeCode = obj.optStringOrNull("episodeCode"),
            eraYear = obj.optIntOrNull("eraYear"),
            durationSec = obj.optIntOrNull("durationSec"),
            region = obj.optString("region", "CA"),
            rightsStatus = obj.optString("rightsStatus", ""),
            attribution = obj.optString("attribution", ""),
            sourceUrl = obj.optString("sourceUrl", ""),
            playMode = obj.optString("playMode", ""),
            themeTags = tags,
            isSeasonal = obj.optBoolean("isSeasonal", false),
            isExplicit = obj.optBoolean("isExplicit", false),
            discoveredAtMs = obj.optLong("discoveredAtMs", 0L),
            checkedAtMs = obj.optLong("checkedAtMs", 0L),
            lastPlayableAtMs = obj.optLong("lastPlayableAtMs", 0L),
            availability = availability,
            failureReason = obj.optStringOrNull("failureReason"),
            priority = obj.optInt("priority", 0)
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key, "")

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key, 0)

    private inline fun <reified T : Enum<T>> parseEnum(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    companion object {
        private val DIRECT_XMAS_REGEX = Regex(
            """\b(christmas|xmas|x-mas|yuletide|santa\s+claus|secret\s+santa|rudolph|mistletoe|nutcracker|scrooge|jingle\s+bells|naughty\s+list|holiday\s+special|holiday\s+spectacular|holiday\s+edition|holiday\s+classic|holiday\s+cheer|emmet\s+otter)\b""",
            RegexOption.IGNORE_CASE
        )

        /**
         * Strict Christmas/seasonal detector that avoids false positives on non-Christmas
         * titles like "Principal Takes A Holiday", "Winter Mountain", or "Snowed In".
         */
        fun isChristmasContent(title: String): Boolean {
            if (title.isBlank()) return false
            return DIRECT_XMAS_REGEX.containsMatchIn(title)
        }
    }
}
