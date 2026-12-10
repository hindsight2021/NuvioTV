package com.nuvio.tv.core.tmdb

import android.util.Log
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sort options for the Christmas Movies Discovery section.
 */
enum class ChristmasMovieSort(
    val id: String,
    val tmdbSortBy: String,
    val minVoteCount: Int
) {
    RECENTLY_RELEASED("recently_released", "primary_release_date.desc", 5),
    MOST_POPULAR("most_popular", "popularity.desc", 20),
    TOP_RATED("top_rated", "vote_average.desc", 200);

    companion object {
        fun fromId(id: String?): ChristmasMovieSort =
            entries.firstOrNull { it.id == id } ?: RECENTLY_RELEASED
    }
}

data class ChristmasMoviesPage(
    val items: List<MetaPreview>,
    val hasMore: Boolean,
    val page: Int
)

/**
 * Fetches curated Christmas movies from TMDB Discover (keyword 207317 "christmas")
 * with support for Recently Released, Most Popular, and Top Rated sort modes plus
 * optional genre filtering and pagination.
 */
@Singleton
class ChristmasMoviesCatalogService @Inject constructor(
    private val tmdbApi: TmdbApi,
    private val tmdbSettingsDataStore: TmdbSettingsDataStore
) {

    suspend fun fetchPage(
        sort: ChristmasMovieSort,
        genreName: String? = null,
        page: Int = 1,
        today: LocalDate = LocalDate.now(),
        apiKeyOverride: String? = null
    ): ChristmasMoviesPage = withContext(Dispatchers.IO) {
        val apiKey = apiKeyOverride?.takeIf { it.isNotBlank() } ?: BuildConfig.TMDB_API_KEY
        if (apiKey.isBlank()) {
            return@withContext ChristmasMoviesPage(emptyList(), hasMore = false, page = page)
        }

        val language = resolveLanguage()
        val genreId = genreName?.let { GENRE_NAME_TO_ID[it] }
        val effectiveMinVotes = if (sort == ChristmasMovieSort.TOP_RATED && genreId != null) {
            50
        } else {
            sort.minVoteCount
        }

        val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val startTmdbPage = ((page.coerceAtLeast(1) - 1) * PAGES_PER_BATCH) + 1

        val collected = mutableListOf<MetaPreview>()
        val seenIds = mutableSetOf<String>()
        var hasMore = false

        try {
            for (offset in 0 until PAGES_PER_BATCH) {
                val tmdbPage = startTmdbPage + offset
                val response = tmdbApi.discoverMovies(
                    apiKey = apiKey,
                    language = language,
                    page = tmdbPage,
                    sortBy = sort.tmdbSortBy,
                    releaseDateLte = todayStr,
                    voteCountGte = effectiveMinVotes,
                    withGenres = genreId,
                    withKeywords = CHRISTMAS_KEYWORD_ID
                )
                val body = if (response.isSuccessful) response.body() else null
                if (body == null) {
                    if (offset == 0) hasMore = false
                    break
                }

                val totalPages = body.totalPages ?: tmdbPage
                hasMore = tmdbPage < totalPages

                val mapped = mapAndFilterResults(body.results.orEmpty(), today)
                for (item in mapped) {
                    if (seenIds.add(item.id)) {
                        collected += item
                    }
                }

                if (!hasMore) break
            }

            if (page == 1 && collected.size < MIN_ITEMS_BEFORE_RELAXED_FALLBACK && effectiveMinVotes > 5) {
                val relaxedResponse = tmdbApi.discoverMovies(
                    apiKey = apiKey,
                    language = language,
                    page = 1,
                    sortBy = sort.tmdbSortBy,
                    releaseDateLte = todayStr,
                    voteCountGte = RELAXED_MIN_VOTES,
                    withGenres = genreId,
                    withKeywords = CHRISTMAS_KEYWORD_ID
                )
                val relaxedBody = if (relaxedResponse.isSuccessful) relaxedResponse.body() else null
                if (relaxedBody != null) {
                    val mapped = mapAndFilterResults(relaxedBody.results.orEmpty(), today)
                    for (item in mapped) {
                        if (seenIds.add(item.id)) {
                            collected += item
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to fetch Christmas movies page=$page sort=${sort.id}", t)
            return@withContext ChristmasMoviesPage(collected, hasMore = false, page = page)
        }

        ChristmasMoviesPage(
            items = collected,
            hasMore = hasMore && collected.isNotEmpty(),
            page = page
        )
    }

    internal fun mapAndFilterResults(
        results: List<TmdbDiscoverResult>,
        today: LocalDate
    ): List<MetaPreview> {
        val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        return results
            .asSequence()
            .mapNotNull { result ->
                val releaseDate = result.releaseDate?.trim()?.takeIf { it.isNotEmpty() }
                if (releaseDate != null && releaseDate > todayStr) return@mapNotNull null

                val posterPath = result.posterPath?.trim()?.takeIf { it.isNotEmpty() }
                val backdropPath = result.backdropPath?.trim()?.takeIf { it.isNotEmpty() }
                if (posterPath == null && backdropPath == null) return@mapNotNull null

                val title = result.title?.trim()?.takeIf { it.isNotEmpty() }
                    ?: result.originalTitle?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null

                MetaPreview(
                    id = "tmdb:${result.id}",
                    type = ContentType.MOVIE,
                    rawType = "movie",
                    name = title,
                    poster = posterPath?.let { "$POSTER_BASE_URL$it" }
                        ?: backdropPath?.let { "$BACKDROP_POSTER_FALLBACK_URL$it" },
                    posterShape = PosterShape.POSTER,
                    background = backdropPath?.let { "$BACKDROP_BASE_URL$it" },
                    logo = null,
                    description = result.overview?.trim()?.takeIf { it.isNotEmpty() },
                    releaseInfo = releaseDate?.take(4),
                    released = releaseDate,
                    imdbRating = result.voteAverage?.toFloat()?.takeIf { it > 0f },
                    voteCount = result.voteCount,
                    genres = emptyList()
                )
            }
            .distinctBy { it.id }
            .toList()
    }

    private suspend fun resolveLanguage(): String {
        return runCatching {
            tmdbSettingsDataStore.settings.first().language.takeIf { it.isNotBlank() }
        }.getOrNull() ?: DEFAULT_LANGUAGE
    }

    companion object {
        private const val TAG = "ChristmasMoviesCatalog"
        private const val DEFAULT_LANGUAGE = "en-US"
        private const val MIN_ITEMS_BEFORE_RELAXED_FALLBACK = 8
        private const val RELAXED_MIN_VOTES = 2

        const val CATALOG_KEY = "nuvio_tmdb_christmas_movies"
        const val ADDON_ID = "nuvio_tmdb_seasonal"
        const val ADDON_NAME = "Nuvio • TMDB"
        const val CATALOG_ID = "christmas_movies"
        const val CATALOG_NAME = "Christmas Movies"
        const val CHRISTMAS_KEYWORD_ID = "207317"

        val GENRE_NAME_TO_ID: Map<String, String> = linkedMapOf(
            "Comedy" to "35",
            "Family" to "10751",
            "Romance" to "10749",
            "Animation" to "16",
            "Fantasy" to "14",
            "Drama" to "18",
            "Action" to "28",
            "Horror" to "27",
            "TV Movie" to "10770"
        )

        val AVAILABLE_GENRES: List<String> = GENRE_NAME_TO_ID.keys.toList()

        const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w500"
        const val BACKDROP_POSTER_FALLBACK_URL = "https://image.tmdb.org/t/p/w780"
        const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w1280"
        const val PAGES_PER_BATCH = 2
    }
}
