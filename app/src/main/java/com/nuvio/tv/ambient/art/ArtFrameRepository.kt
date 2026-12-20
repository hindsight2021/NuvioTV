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
 * Repository supplying verified 4K-class museum artworks for Art Frame screensaver mode.
 *
 * Combines [ArtFrameCatalog] curated 3400px–3840px works with live CC0 landscape
 * paintings from the Cleveland Museum of Art Open Access API (CloudFront CDN, 3400px prints).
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
        ArtFrameCategory.MODERN -> "impressionist"
        ArtFrameCategory.CLASSICAL -> "landscape"
        ArtFrameCategory.HISTORICAL -> "sea"
        ArtFrameCategory.HOLIDAY -> "winter"
        ArtFrameCategory.RANDOM -> "landscape"
    }

    private suspend fun fetchForQuery(
        query: String,
        category: ArtFrameCategory
    ): List<ArtArtwork> = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "https://openaccess-api.clevelandart.org/api/artworks/" +
                "?has_image=1&cc0=1&type=Painting&limit=30&q=$encodedQuery"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body.string()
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
                val id = item.optLong("id", -1L)
                if (id <= 0L) continue

                val images = item.optJSONObject("images") ?: continue
                val printImg = images.optJSONObject("print")
                val webImg = images.optJSONObject("web")
                val primary = printImg ?: webImg ?: continue

                val imageUrl = primary.optString("url").trim()
                if (!imageUrl.startsWith("https://")) continue

                val width = primary.optInt("width", 0)
                val height = primary.optInt("height", 0)
                if (width < MIN_WIDTH_PX || height <= 0) continue

                val aspectRatio = width.toFloat() / height.toFloat()
                if (aspectRatio < MIN_ASPECT_RATIO || aspectRatio > MAX_ASPECT_RATIO) continue

                val fallbackUrl = webImg?.optString("url")?.trim()?.takeIf { it.startsWith("https://") && it != imageUrl }

                val title = item.optString("title").trim().replace("\r", "").replace("\n", " ").ifBlank { "Untitled" }
                val creators = item.optJSONArray("creators")
                val rawCreator = creators?.optJSONObject(0)?.optString("description").orEmpty()
                val artist = rawCreator.substringBefore("(").trim().ifBlank { "Unknown Artist" }
                val year = item.optString("creation_date").trim()

                val lowerTitle = title.lowercase()
                val isHearth = category == ArtFrameCategory.HOLIDAY && (
                    lowerTitle.contains("fireplace") ||
                        lowerTitle.contains("hearth") ||
                        lowerTitle.contains("christmas") ||
                        lowerTitle.contains("candle")
                    )

                result.add(
                    ArtArtwork(
                        id = "cma_$id",
                        title = title,
                        artist = artist,
                        year = year,
                        category = category,
                        imageUrl = imageUrl,
                        fallbackImageUrl = fallbackUrl,
                        museum = "Cleveland Museum of Art",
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
        const val MIN_WIDTH_PX = 1400
        const val MIN_ASPECT_RATIO = 1.15f
        const val MAX_ASPECT_RATIO = 2.2f
    }
}
