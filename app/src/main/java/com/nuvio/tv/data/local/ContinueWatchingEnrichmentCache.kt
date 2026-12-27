package com.nuvio.tv.data.local

import android.content.Context
import android.util.Log
import com.google.gson.Gson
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

    private fun nextUpFile(): File {
        val profileId = profileManager.activeProfileId.value
        val dir = File(context.filesDir, "cw_enrichment")
        dir.mkdirs()
        return File(dir, "nextup_${profileId}.json")
    }

    suspend fun getNextUpSnapshot(): List<CachedNextUpItem> = withContext(Dispatchers.IO) {
        val currentProfileId = profileManager.activeProfileId.value
        if (cachedProfileId == currentProfileId) {
            inMemoryNextUpSnapshot?.let { return@withContext it }
        }
        try {
            val file = nextUpFile()
            if (!file.exists()) return@withContext emptyList()
            val parsed: List<CachedNextUpItem> = gson.fromJson(file.readText(), object : TypeToken<List<CachedNextUpItem>>() {}.type)
                ?: emptyList()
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
                val file = nextUpFile()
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

    private fun inProgressFile(): File {
        val profileId = profileManager.activeProfileId.value
        val dir = File(context.filesDir, "cw_enrichment")
        dir.mkdirs()
        return File(dir, "inprogress_${profileId}.json")
    }

    suspend fun getInProgressSnapshot(): List<CachedInProgressItem> = withContext(Dispatchers.IO) {
        val currentProfileId = profileManager.activeProfileId.value
        if (cachedProfileId == currentProfileId) {
            inMemoryInProgressSnapshot?.let { return@withContext it }
        }
        try {
            val file = inProgressFile()
            if (!file.exists()) return@withContext emptyList()
            val parsed: List<CachedInProgressItem> = gson.fromJson(file.readText(), object : TypeToken<List<CachedInProgressItem>>() {}.type)
                ?: emptyList()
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
                val file = inProgressFile()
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

    private fun metaSummariesFile(profileId: Int = profileManager.activeProfileId.value): File {
        val dir = File(context.filesDir, "cw_enrichment")
        dir.mkdirs()
        return File(dir, "meta_summaries_${profileId}.json")
    }

    private fun ensureMetaSummariesLoadedLocked(profileId: Int): LinkedHashMap<String, CachedCwMetaEntry> {
        val existing = inMemoryMetaSummaries
        if (existing != null && metaCacheProfileId == profileId) return existing
        val loaded = LinkedHashMap<String, CachedCwMetaEntry>()
        try {
            val file = metaSummariesFile(profileId)
            if (file.exists()) {
                val raw: Map<String, CachedCwMetaEntry>? = gson.fromJson(
                    file.readText(),
                    object : TypeToken<Map<String, CachedCwMetaEntry>>() {}.type
                )
                val now = System.currentTimeMillis()
                raw?.forEach { (k, v) ->
                    if (v != null && (now - v.savedAtMs) < META_CACHE_TTL_MS) {
                        loaded[k] = v
                    }
                }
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
                atomicWrite(metaSummariesFile(profileId), gson.toJson(snapshot))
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
                nextUpFile().delete()
                inProgressFile().delete()
                metaSummariesFile().delete()
                lastNextUpHash = 0
                lastInProgressHash = 0
                lastMetaWriteMs = 0L
                Log.d(TAG, "Cleared CW enrichment cache for profile ${profileManager.activeProfileId.value}")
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
