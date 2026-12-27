package com.nuvio.tv.data.local

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.nuvio.tv.core.profile.ProfileManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class CachedNextUpItem(
    val contentId: String,
    val contentType: String,
    val name: String,
    val poster: String?,
    val backdrop: String?,
    val logo: String?,
    val videoId: String,
    val season: Int,
    val episode: Int,
    val episodeTitle: String?,
    val episodeDescription: String? = null,
    val thumbnail: String?,
    val released: String? = null,
    val hasAired: Boolean = true,
    val airDateLabel: String? = null,
    val lastWatched: Long,
    val imdbRating: Float? = null,
    val tmdbRating: Float? = null,
    val genres: List<String> = emptyList(),
    val releaseInfo: String? = null,
    val sortTimestamp: Long,
    val releaseTimestamp: Long? = null,
    val isReleaseAlert: Boolean = false,
    val isNewSeasonRelease: Boolean = false,
    val seedSeason: Int? = null,
    val seedEpisode: Int? = null,
    val contentLanguage: String? = null,
    val watchedEpisodeCount: Int = 2,
    val isInLibrary: Boolean = false
)

data class CachedInProgressItem(
    val contentId: String,
    val contentType: String,
    val name: String,
    val poster: String?,
    val backdrop: String?,
    val logo: String?,
    val videoId: String,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val position: Long,
    val duration: Long,
    val lastWatched: Long,
    val progressPercent: Float?,
    val episodeThumbnail: String? = null,
    val episodeDescription: String? = null,
    val episodeImdbRating: Float? = null,
    val genres: List<String> = emptyList(),
    val releaseInfo: String? = null,
    val contentLanguage: String? = null
)

data class CachedCwVideoEntry(
    val id: String,
    val title: String?,
    val released: String?,
    val thumbnail: String?,
    val season: Int?,
    val episode: Int?,
    val overview: String?,
    val available: Boolean? = null
)

data class CachedCwMetaEntry(
    val id: String,
    val name: String,
    val poster: String?,
    val backdropUrl: String?,
    val logo: String?,
    val description: String?,
    val genres: List<String> = emptyList(),
    val releaseInfo: String?,
    val status: String? = null,
    val imdbRating: Float?,
    val language: String?,
    val country: String?,
    val videos: List<CachedCwVideoEntry> = emptyList(),
    val savedAtMs: Long = 0L
)

@Singleton
class ContinueWatchingEnrichmentCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileManager: ProfileManager
) {
    companion object {
        private const val TAG = "CwEnrichCache"
        private const val THROTTLE_MS = 1_000L
        private const val META_CACHE_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
        private const val META_CACHE_MAX_ENTRIES = 120
        private const val META_FLUSH_THROTTLE_MS = 2_000L
    }

    private val gson = Gson()
    private val mutex = Mutex()
    private val metaLock = Any()
    @Volatile private var lastNextUpWriteMs = 0L
    @Volatile private var lastInProgressWriteMs = 0L
    @Volatile private var lastNextUpHash = 0
    @Volatile private var lastInProgressHash = 0
    @Volatile private var lastMetaWriteMs = 0L

    @Volatile private var inMemoryNextUpSnapshot: List<CachedNextUpItem>? = null
    @Volatile private var inMemoryInProgressSnapshot: List<CachedInProgressItem>? = null
    @Volatile private var cachedProfileId: Int? = null
    @Volatile private var metaCacheProfileId: Int? = null
    private var inMemoryMetaSummaries: LinkedHashMap<String, CachedCwMetaEntry>? = null
    @Volatile private var metaSummariesDirty = false

    /** Incremented when cache is cleared; observers can collect to trigger refresh. */
    private val _cacheCleared = kotlinx.coroutines.flow.MutableStateFlow(0)
    val cacheCleared: kotlinx.coroutines.flow.StateFlow<Int> = _cacheCleared

    /** Incremented on every successful snapshot write; channel sync observes this. */
    private val _snapshotVersion = kotlinx.coroutines.flow.MutableStateFlow(0)
    val snapshotVersion: kotlinx.coroutines.flow.StateFlow<Int> = _snapshotVersion

    // --- Next Up snapshot cache ---

    private fun nextUpFile(profileId: Int = profileManager.activeProfileId.value): File {
        val dir = File(context.filesDir, "cw_enrichment")
        dir.mkdirs()
        return File(dir, "nextup_v2_${profileId}.json")
    }

    private fun legacyNextUpFile(profileId: Int = profileManager.activeProfileId.value): File =
        File(File(context.filesDir, "cw_enrichment"), "nextup_${profileId}.json")

    suspend fun getNextUpSnapshot(): List<CachedNextUpItem> = withContext(Dispatchers.IO) {
        val currentProfileId = profileManager.activeProfileId.value
        if (cachedProfileId == currentProfileId) {
            inMemoryNextUpSnapshot?.let { return@withContext it }
        }
        try {
            // Remove legacy pre-R8-keep snapshot file written by older releases.
            runCatching { legacyNextUpFile(currentProfileId).takeIf { it.exists() }?.delete() }
            val file = nextUpFile(currentProfileId)
            if (!file.exists()) return@withContext emptyList()
            val raw: List<CachedNextUpItem> = gson.fromJson(file.readText(), object : TypeToken<List<CachedNextUpItem>>() {}.type)
                ?: emptyList()
            @Suppress("SENSELESS_COMPARISON")
            val parsed = raw.filter {
                it != null &&
                    it.contentId != null &&
                    it.contentType != null &&
                    it.name != null &&
                    it.videoId != null &&
                    it.genres != null
            }
            cachedProfileId = currentProfileId
            inMemoryNextUpSnapshot = parsed
            parsed
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read next-up cache: ${e.message}")
            emptyList()
        }
    }

    /**
     * @param force bypass throttle and content-change check (use at end of pipeline or for clears)
     */
    suspend fun saveNextUpSnapshot(items: List<CachedNextUpItem>, force: Boolean = false) = withContext(Dispatchers.IO) {
        val contentHash = items.hashCode()
        if (!force) {
            if (contentHash == lastNextUpHash) return@withContext
            val now = System.currentTimeMillis()
            if (now - lastNextUpWriteMs < THROTTLE_MS) return@withContext
        }
        val currentProfileId = profileManager.activeProfileId.value
        cachedProfileId = currentProfileId
        inMemoryNextUpSnapshot = items
        mutex.withLock {
            try {
                val file = nextUpFile(currentProfileId)
                atomicWrite(file, gson.toJson(items))
                lastNextUpWriteMs = System.currentTimeMillis()
                lastNextUpHash = contentHash
                _snapshotVersion.value++
            } catch (e: Exception) {
                Log.w(TAG, "Failed to write next-up cache: ${e.message}")
            }
        }
    }

    // --- In-progress snapshot cache ---

    private fun inProgressFile(profileId: Int = profileManager.activeProfileId.value): File {
        val dir = File(context.filesDir, "cw_enrichment")
        dir.mkdirs()
        return File(dir, "inprogress_v2_${profileId}.json")
    }

    private fun legacyInProgressFile(profileId: Int = profileManager.activeProfileId.value): File =
        File(File(context.filesDir, "cw_enrichment"), "inprogress_${profileId}.json")

    suspend fun getInProgressSnapshot(): List<CachedInProgressItem> = withContext(Dispatchers.IO) {
        val currentProfileId = profileManager.activeProfileId.value
        if (cachedProfileId == currentProfileId) {
            inMemoryInProgressSnapshot?.let { return@withContext it }
        }
        try {
            // Remove legacy pre-R8-keep snapshot file written by older releases.
            runCatching { legacyInProgressFile(currentProfileId).takeIf { it.exists() }?.delete() }
            val file = inProgressFile(currentProfileId)
            if (!file.exists()) return@withContext emptyList()
            val raw: List<CachedInProgressItem> = gson.fromJson(file.readText(), object : TypeToken<List<CachedInProgressItem>>() {}.type)
                ?: emptyList()
            @Suppress("SENSELESS_COMPARISON")
            val parsed = raw.filter {
                it != null &&
                    it.contentId != null &&
                    it.contentType != null &&
                    it.name != null &&
                    it.videoId != null &&
                    it.genres != null
            }
            cachedProfileId = currentProfileId
            inMemoryInProgressSnapshot = parsed
            parsed
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read in-progress cache: ${e.message}")
            emptyList()
        }
    }

    /**
     * @param force bypass throttle and content-change check (use at end of pipeline or for clears)
     */
    suspend fun saveInProgressSnapshot(items: List<CachedInProgressItem>, force: Boolean = false) = withContext(Dispatchers.IO) {
        val contentHash = items.hashCode()
        if (!force) {
            if (contentHash == lastInProgressHash) return@withContext
            val now = System.currentTimeMillis()
            if (now - lastInProgressWriteMs < THROTTLE_MS) return@withContext
        }
        val currentProfileId = profileManager.activeProfileId.value
        cachedProfileId = currentProfileId
        inMemoryInProgressSnapshot = items
        mutex.withLock {
            try {
                val file = inProgressFile(currentProfileId)
                atomicWrite(file, gson.toJson(items))
                lastInProgressWriteMs = System.currentTimeMillis()
                lastInProgressHash = contentHash
                _snapshotVersion.value++
            } catch (e: Exception) {
                Log.w(TAG, "Failed to write in-progress cache: ${e.message}")
            }
        }
    }

    // --- Persistent series meta summary cache (survives close/reopen for instant Next Up) ---
    // Uses explicit JsonObject/JsonArray serialization (zero reflection / zero TypeToken)
    // so R8 full-mode shrinking can never break nested generic deserialization.

    private fun metaSummariesFile(profileId: Int = profileManager.activeProfileId.value): File {
        val dir = File(context.filesDir, "cw_enrichment")
        dir.mkdirs()
        return File(dir, "meta_summaries_v2_${profileId}.json")
    }

    private fun legacyMetaSummariesFile(profileId: Int = profileManager.activeProfileId.value): File =
        File(File(context.filesDir, "cw_enrichment"), "meta_summaries_${profileId}.json")

    private fun ensureMetaSummariesLoadedLocked(profileId: Int): LinkedHashMap<String, CachedCwMetaEntry> {
        val existing = inMemoryMetaSummaries
        if (existing != null && metaCacheProfileId == profileId) return existing
        val loaded = LinkedHashMap<String, CachedCwMetaEntry>()
        try {
            // Delete any incompatible legacy file written by plus.162.
            runCatching { legacyMetaSummariesFile(profileId).takeIf { it.exists() }?.delete() }
            val file = metaSummariesFile(profileId)
            if (file.exists()) {
                val decoded = decodeMetaSummariesJson(
                    raw = file.readText(),
                    nowMs = System.currentTimeMillis(),
                    ttlMs = META_CACHE_TTL_MS
                )
                loaded.putAll(decoded)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read meta summaries cache: ${e.message}")
        }
        inMemoryMetaSummaries = loaded
        metaCacheProfileId = profileId
        metaSummariesDirty = false
        return loaded
    }

    fun getMetaSummary(candidateIds: List<String>, nowMs: Long = System.currentTimeMillis()): CachedCwMetaEntry? {
        val profileId = profileManager.activeProfileId.value
        synchronized(metaLock) {
            val map = ensureMetaSummariesLoadedLocked(profileId)
            for (id in candidateIds) {
                val entry = map[id] ?: continue
                if ((nowMs - entry.savedAtMs) < META_CACHE_TTL_MS) {
                    return entry
                }
                map.remove(id)
                metaSummariesDirty = true
            }
            return null
        }
    }

    suspend fun putMetaSummary(keys: List<String>, entry: CachedCwMetaEntry) {
        if (keys.isEmpty()) return
        val profileId = profileManager.activeProfileId.value
        val stamped = if (entry.savedAtMs > 0L) entry else entry.copy(savedAtMs = System.currentTimeMillis())
        val shouldFlush: Boolean
        synchronized(metaLock) {
            val map = ensureMetaSummariesLoadedLocked(profileId)
            for (key in keys) {
                if (key.isNotBlank() && key != "__ambiguous__") {
                    map.remove(key)
                    map[key] = stamped
                }
            }
            while (map.size > META_CACHE_MAX_ENTRIES) {
                val eldestKey = map.entries.firstOrNull()?.key ?: break
                map.remove(eldestKey)
            }
            metaSummariesDirty = true
            shouldFlush = (System.currentTimeMillis() - lastMetaWriteMs) >= META_FLUSH_THROTTLE_MS
        }
        if (shouldFlush) {
            flushMetaSummaries()
        }
    }

    suspend fun flushMetaSummaries() = withContext(Dispatchers.IO) {
        val profileId = profileManager.activeProfileId.value
        val snapshot: Map<String, CachedCwMetaEntry> = synchronized(metaLock) {
            if (!metaSummariesDirty) return@withContext
            val map = inMemoryMetaSummaries ?: return@withContext
            if (metaCacheProfileId != profileId) return@withContext
            metaSummariesDirty = false
            LinkedHashMap(map)
        }
        mutex.withLock {
            try {
                atomicWrite(metaSummariesFile(profileId), encodeMetaSummariesJson(snapshot))
                lastMetaWriteMs = System.currentTimeMillis()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to write meta summaries cache: ${e.message}")
            }
        }
    }

    fun invalidateMetaSummaries(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val profileId = profileManager.activeProfileId.value
        synchronized(metaLock) {
            val map = ensureMetaSummariesLoadedLocked(profileId)
            var removed = false
            for (id in ids) {
                if (map.remove(id) != null) removed = true
            }
            if (removed) metaSummariesDirty = true
        }
    }

    /**
     * Deletes all CW enrichment cache files for the active profile.
     */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        inMemoryNextUpSnapshot = null
        inMemoryInProgressSnapshot = null
        cachedProfileId = null
        synchronized(metaLock) {
            inMemoryMetaSummaries = null
            metaCacheProfileId = null
            metaSummariesDirty = false
        }
        mutex.withLock {
            try {
                val pid = profileManager.activeProfileId.value
                nextUpFile(pid).delete()
                legacyNextUpFile(pid).delete()
                inProgressFile(pid).delete()
                legacyInProgressFile(pid).delete()
                metaSummariesFile(pid).delete()
                legacyMetaSummariesFile(pid).delete()
                lastNextUpHash = 0
                lastInProgressHash = 0
                lastMetaWriteMs = 0L
                Log.d(TAG, "Cleared CW enrichment cache for profile $pid")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear CW enrichment cache: ${e.message}")
            }
        }
        _cacheCleared.value++
    }

    private fun atomicWrite(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            // renameTo can fail on some filesystems; fall back to copy+delete
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

}

/**
 * Reflection-free JSON serializer for [CachedCwMetaEntry] maps.
 * Immune to R8 generic signature erasure and field obfuscation.
 */
internal fun encodeMetaSummariesJson(map: Map<String, CachedCwMetaEntry>): String {
    val root = JsonObject()
    for ((key, entry) in map) {
        val obj = JsonObject()
        obj.addProperty("id", entry.id)
        obj.addProperty("name", entry.name)
        entry.poster?.let { obj.addProperty("poster", it) }
        entry.backdropUrl?.let { obj.addProperty("backdropUrl", it) }
        entry.logo?.let { obj.addProperty("logo", it) }
        entry.description?.let { obj.addProperty("description", it) }
        if (entry.genres.isNotEmpty()) {
            val genresArr = JsonArray()
            entry.genres.forEach { genresArr.add(it) }
            obj.add("genres", genresArr)
        }
        entry.releaseInfo?.let { obj.addProperty("releaseInfo", it) }
        entry.status?.let { obj.addProperty("status", it) }
        entry.imdbRating?.let { if (it.isFinite()) obj.addProperty("imdbRating", it) }
        entry.language?.let { obj.addProperty("language", it) }
        entry.country?.let { obj.addProperty("country", it) }
        if (entry.videos.isNotEmpty()) {
            val videosArr = JsonArray()
            for (video in entry.videos) {
                val vObj = JsonObject()
                vObj.addProperty("id", video.id)
                video.title?.let { vObj.addProperty("title", it) }
                video.released?.let { vObj.addProperty("released", it) }
                video.thumbnail?.let { vObj.addProperty("thumbnail", it) }
                video.season?.let { vObj.addProperty("season", it) }
                video.episode?.let { vObj.addProperty("episode", it) }
                video.overview?.let { vObj.addProperty("overview", it) }
                video.available?.let { vObj.addProperty("available", it) }
                videosArr.add(vObj)
            }
            obj.add("videos", videosArr)
        }
        obj.addProperty("savedAtMs", entry.savedAtMs)
        root.add(key, obj)
    }
    return root.toString()
}

/**
 * Reflection-free JSON deserializer for [CachedCwMetaEntry] maps.
 * Drops expired entries and skips malformed entries without failing the whole cache.
 */
internal fun decodeMetaSummariesJson(
    raw: String,
    nowMs: Long,
    ttlMs: Long
): LinkedHashMap<String, CachedCwMetaEntry> {
    val result = LinkedHashMap<String, CachedCwMetaEntry>()
    val root = runCatching { JsonParser.parseString(raw) }
        .getOrNull()
        ?.takeIf { it.isJsonObject }
        ?.asJsonObject
        ?: return result

    for ((key, element) in root.entrySet()) {
        if (!element.isJsonObject) continue
        runCatching {
            val obj = element.asJsonObject
            val id = obj.optStringOrNull("id") ?: return@runCatching
            val savedAtMs = obj.optLongOrNull("savedAtMs") ?: 0L
            if (savedAtMs <= 0L || (nowMs - savedAtMs) >= ttlMs) return@runCatching

            val genres = buildList {
                val arr = obj.get("genres")?.takeIf { it.isJsonArray }?.asJsonArray
                if (arr != null) {
                    for (item in arr) {
                        if (item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                            val value = item.asString
                            if (value.isNotEmpty()) add(value)
                        }
                    }
                }
            }

            val videos = buildList {
                val arr = obj.get("videos")?.takeIf { it.isJsonArray }?.asJsonArray
                if (arr != null) {
                    for (item in arr) {
                        if (!item.isJsonObject) continue
                        val vObj = item.asJsonObject
                        val vId = vObj.optStringOrNull("id") ?: ""
                        add(
                            CachedCwVideoEntry(
                                id = vId,
                                title = vObj.optStringOrNull("title"),
                                released = vObj.optStringOrNull("released"),
                                thumbnail = vObj.optStringOrNull("thumbnail"),
                                season = vObj.optIntOrNull("season"),
                                episode = vObj.optIntOrNull("episode"),
                                overview = vObj.optStringOrNull("overview"),
                                available = vObj.optBooleanOrNull("available")
                            )
                        )
                    }
                }
            }

            result[key] = CachedCwMetaEntry(
                id = id,
                name = obj.optStringOrNull("name") ?: "",
                poster = obj.optStringOrNull("poster"),
                backdropUrl = obj.optStringOrNull("backdropUrl"),
                logo = obj.optStringOrNull("logo"),
                description = obj.optStringOrNull("description"),
                genres = genres,
                releaseInfo = obj.optStringOrNull("releaseInfo"),
                status = obj.optStringOrNull("status"),
                imdbRating = obj.optFloatOrNull("imdbRating"),
                language = obj.optStringOrNull("language"),
                country = obj.optStringOrNull("country"),
                videos = videos,
                savedAtMs = savedAtMs
            )
        }
    }
    return result
}

private fun JsonObject.optStringOrNull(key: String): String? {
    val el = get(key) ?: return null
    if (!el.isJsonPrimitive) return null
    return runCatching { el.asString }.getOrNull()
}

private fun JsonObject.optIntOrNull(key: String): Int? {
    val el = get(key) ?: return null
    if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
    return runCatching { el.asInt }.getOrNull()
}

private fun JsonObject.optLongOrNull(key: String): Long? {
    val el = get(key) ?: return null
    if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
    return runCatching { el.asLong }.getOrNull()
}

private fun JsonObject.optFloatOrNull(key: String): Float? {
    val el = get(key) ?: return null
    if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
    return runCatching { el.asFloat }.getOrNull()?.takeIf { it.isFinite() }
}

private fun JsonObject.optBooleanOrNull(key: String): Boolean? {
    val el = get(key) ?: return null
    if (!el.isJsonPrimitive || !el.asJsonPrimitive.isBoolean) return null
    return runCatching { el.asBoolean }.getOrNull()
}
