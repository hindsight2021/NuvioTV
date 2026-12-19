package com.nuvio.tv.ambient.art

import com.nuvio.tv.ambient.ArtArtwork
import com.nuvio.tv.ambient.ArtFrameCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Repository supplying 4K museum-grade artworks for Art Frame screensaver mode.
 *
 * Combines [ArtFrameCatalog] curated 4K pieces with live public-domain landscape
 * paintings from the Art Institute of Chicago Open Access IIIF API (3840px wide).
 */
@Singleton
class ArtFrameRepository @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val cache = ConcurrentHashMap<ArtFrameCategory, List<ArtArtwork>>()
    private val fetchMutex = Mutex()

    suspend fun getArtworksForCategory(category: ArtFrameCategory): List<ArtArtwork> {
        cache[category]?.let { return it }

        return fetchMutex.withLock {
            cache[category]?.let { return@withLock it }

            val curated = ArtFrameCatalog.forCategory(category)
            val fetched = if (category == ArtFrameCategory.RANDOM) {
                fetchRandomCategory()
            } else {
                fetchForQuery(queryFor(category), category)
            }

            val merged = mergeDeduplicated(curated, fetched)
            if (fetched.isNotEmpty()) {
                cache[category] = merged
            }
            merged
        }
    }

    private suspend fun fetchRandomCategory(): List<ArtArtwork> {
        val categories = ArtFrameCategory.entries.filter { it != ArtFrameCategory.RANDOM }
        val all = categories.flatMap { cat -> fetchForQuery(queryFor(cat), cat) }
        return all.shuffled(Random.Default)
    }

    private fun queryFor(category: ArtFrameCategory): String = when (category) {
        ArtFrameCategory.MODERN -> "impressionism modern landscape painting"
        ArtFrameCategory.CLASSICAL -> "classical oil landscape painting 18th 19th century"
        ArtFrameCategory.HISTORICAL -> "historical maritime landscape 19th century painting"
        ArtFrameCategory.HOLIDAY -> "winter snow village christmas fireplace hearth painting"
        ArtFrameCategory.RANDOM -> "landscape painting"
    }

    private suspend fun fetchForQuery(
        query: String,
        category: ArtFrameCategory
    ): List<ArtArtwork> = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.artic.edu/api/v1/artworks/search" +
                "?q=$encodedQuery" +
                "&query[term][is_public_domain]=true" +
                "&fields=id,title,artist_title,date_display,image_id,thumbnail" +
                "&limit=40"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "NuvioTV/1.0 (ArtFrame)")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body?.string() ?: return@withContext emptyList()
                parseArtworks(body, category)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseArtworks(json: String, category: ArtFrameCategory): List<ArtArtwork> {
        val result = mutableListOf<ArtArtwork>()
        try {
            val root = JSONObject(json)
            val data = root.optJSONArray("data") ?: return emptyList()

            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue

                val imageId = item.optString("image_id").trim()
                if (imageId.isBlank() || imageId.equals("null", ignoreCase = true)) continue

                val thumbnail = item.optJSONObject("thumbnail")
                val width = thumbnail?.optInt("width", 0) ?: 0
                val height = thumbnail?.optInt("height", 0) ?: 0
                if (width <= 0 || height <= 0) continue

                val aspectRatio = width.toFloat() / height.toFloat()
                if (aspectRatio < MIN_ASPECT_RATIO || aspectRatio > MAX_ASPECT_RATIO) continue

                val id = item.optLong("id", -1L)
                if (id <= 0L) continue

                val title = item.optString("title").trim().ifBlank { "Untitled" }
                val artist = item.optString("artist_title").trim().ifBlank { "Unknown Artist" }
                val year = item.optString("date_display").trim()

                val lowerTitle = title.lowercase()
                val isHearth = category == ArtFrameCategory.HOLIDAY && (
                    lowerTitle.contains("fireplace") ||
                        lowerTitle.contains("hearth") ||
                        lowerTitle.contains("christmas") ||
                        lowerTitle.contains("candle")
                    )

                result.add(
                    ArtArtwork(
                        id = "aic_$id",
                        title = title,
                        artist = artist,
                        year = year,
                        category = category,
                        imageUrl = "https://www.artic.edu/iiif/2/$imageId/full/3840,/0/default.jpg",
                        fallbackImageUrl = "https://www.artic.edu/iiif/2/$imageId/full/1686,/0/default.jpg",
                        museum = "Art Institute of Chicago",
                        isFireplaceHearth = isHearth
                    )
                )
            }
        } catch (_: Exception) {
            // Malformed payload; return what was parsed cleanly.
        }
        return result
    }

    private fun mergeDeduplicated(
        curated: List<ArtArtwork>,
        fetched: List<ArtArtwork>
    ): List<ArtArtwork> {
        val seen = HashSet<String>(curated.size + fetched.size)
        val merged = ArrayList<ArtArtwork>(curated.size + fetched.size)

        for (art in curated) {
            if (seen.add(art.id)) merged.add(art)
        }
        for (art in fetched) {
            if (seen.add(art.id)) merged.add(art)
        }
        return merged
    }

    private companion object {
        const val MIN_ASPECT_RATIO = 1.15f
        const val MAX_ASPECT_RATIO = 2.3f
    }
}
