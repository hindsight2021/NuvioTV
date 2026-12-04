package com.nuvio.tv.core.tmdb

import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbDiscoverResponse
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import com.nuvio.tv.domain.model.TmdbSettings
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.time.LocalDate

class ChristmasMoviesCatalogServiceTest {

    private lateinit var api: TmdbApi
    private lateinit var settingsDataStore: TmdbSettingsDataStore
    private lateinit var service: ChristmasMoviesCatalogService

    private val fixedToday: LocalDate = LocalDate.of(2026, 12, 4)

    @Before
    fun setUp() {
        api = mockk()
        settingsDataStore = mockk()
        every { settingsDataStore.settings } returns MutableStateFlow(TmdbSettings(language = "en-US"))
        service = ChristmasMoviesCatalogService(
            tmdbApi = api,
            tmdbSettingsDataStore = settingsDataStore
        )
    }

    private fun result(
        id: Int,
        title: String = "Christmas Movie $id",
        posterPath: String? = "/poster$id.jpg",
        backdropPath: String? = "/backdrop$id.jpg",
        releaseDate: String? = "2026-11-20",
        voteCount: Int = 100,
        popularity: Double = 25.0,
        voteAverage: Double = 7.4
    ): TmdbDiscoverResult = TmdbDiscoverResult(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        voteCount = voteCount,
        popularity = popularity,
        voteAverage = voteAverage
    )

    private fun response(
        results: List<TmdbDiscoverResult>,
        page: Int = 1,
        totalPages: Int = 1
    ): Response<TmdbDiscoverResponse> = Response.success(
        TmdbDiscoverResponse(
            page = page,
            results = results,
            totalPages = totalPages,
            totalResults = results.size
        )
    )

    @Test
    fun `RECENTLY_RELEASED queries TMDB with christmas keyword and filters future and missing artwork`() = runTest {
        val page1 = listOf(
            result(id = 1, releaseDate = "2026-12-02", posterPath = "/p1.jpg"),
            result(id = 2, releaseDate = "2026-12-25", posterPath = "/p2.jpg"), // future -> filtered
            result(id = 3, releaseDate = "2026-11-10", posterPath = null, backdropPath = null) // no art -> filtered
        )
        val page2 = listOf(
            result(id = 4, releaseDate = "2026-11-01", posterPath = "/p4.jpg")
        )

        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 1,
                sortBy = "primary_release_date.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 5,
                withGenres = null,
                withKeywords = "207317"
            )
        } returns response(page1, page = 1, totalPages = 4)

        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 2,
                sortBy = "primary_release_date.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 5,
                withGenres = null,
                withKeywords = "207317"
            )
        } returns response(page2, page = 2, totalPages = 4)

        val page = service.fetchPage(
            sort = ChristmasMovieSort.RECENTLY_RELEASED,
            page = 1,
            today = fixedToday,
            apiKeyOverride = "testkey"
        )

        assertEquals(listOf("tmdb:1", "tmdb:4"), page.items.map { it.id })
        assertTrue(page.hasMore)
        assertEquals(1, page.page)
    }

    @Test
    fun `MOST_POPULAR queries TMDB with popularity desc and min votes 20`() = runTest {
        val movies = (10..19).map { result(id = it, releaseDate = "1990-11-16") }
        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = any(),
                sortBy = "popularity.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 20,
                withGenres = null,
                withKeywords = "207317"
            )
        } returns response(movies, page = 1, totalPages = 1)

        val page = service.fetchPage(
            sort = ChristmasMovieSort.MOST_POPULAR,
            page = 1,
            today = fixedToday,
            apiKeyOverride = "testkey"
        )

        coVerify(exactly = 1) {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 1,
                sortBy = "popularity.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 20,
                withGenres = null,
                withKeywords = "207317"
            )
        }
        assertEquals(10, page.items.size)
        assertFalse(page.hasMore)
    }

    @Test
    fun `TOP_RATED without genre uses min votes 200`() = runTest {
        val classics = (20..29).map { result(id = it, releaseDate = "1946-12-20", voteAverage = 8.3) }
        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 1,
                sortBy = "vote_average.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 200,
                withGenres = null,
                withKeywords = "207317"
            )
        } returns response(classics, page = 1, totalPages = 1)

        val page = service.fetchPage(
            sort = ChristmasMovieSort.TOP_RATED,
            page = 1,
            today = fixedToday,
            apiKeyOverride = "testkey"
        )

        assertEquals(10, page.items.size)
        assertFalse(page.hasMore)
    }

    @Test
    fun `TOP_RATED with Comedy genre uses withGenres 35 min votes 50 and relaxes when too few results`() = runTest {
        val strict = listOf(result(id = 40), result(id = 41))
        val relaxed = listOf(
            result(id = 40),
            result(id = 42),
            result(id = 43),
            result(id = 44),
            result(id = 45),
            result(id = 46),
            result(id = 47),
            result(id = 48)
        )

        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 1,
                sortBy = "vote_average.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 50,
                withGenres = "35",
                withKeywords = "207317"
            )
        } returns response(strict, page = 1, totalPages = 1)

        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 1,
                sortBy = "vote_average.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 2,
                withGenres = "35",
                withKeywords = "207317"
            )
        } returns response(relaxed, page = 1, totalPages = 1)

        val page = service.fetchPage(
            sort = ChristmasMovieSort.TOP_RATED,
            genreName = "Comedy",
            page = 1,
            today = fixedToday,
            apiKeyOverride = "testkey"
        )

        assertEquals(9, page.items.size)
        coVerify(exactly = 1) {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 1,
                sortBy = "vote_average.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 2,
                withGenres = "35",
                withKeywords = "207317"
            )
        }
    }

    @Test
    fun `page 2 requests TMDB pages 3 and 4 and sets hasMore false when totalPages reached`() = runTest {
        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 3,
                sortBy = "popularity.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 20,
                withGenres = null,
                withKeywords = "207317"
            )
        } returns response(listOf(result(id = 50)), page = 3, totalPages = 4)

        coEvery {
            api.discoverMovies(
                apiKey = "testkey",
                language = "en-US",
                page = 4,
                sortBy = "popularity.desc",
                releaseDateLte = "2026-12-04",
                voteCountGte = 20,
                withGenres = null,
                withKeywords = "207317"
            )
        } returns response(listOf(result(id = 51)), page = 4, totalPages = 4)

        val page = service.fetchPage(
            sort = ChristmasMovieSort.MOST_POPULAR,
            page = 2,
            today = fixedToday,
            apiKeyOverride = "testkey"
        )

        assertEquals(listOf("tmdb:50", "tmdb:51"), page.items.map { it.id })
        assertFalse(page.hasMore)
        assertEquals(2, page.page)
    }

    @Test
    fun `mapAndFilterResults deduplicates and maps poster backdrop fallback and release year`() {
        val input = listOf(
            result(id = 60, posterPath = "/p60.jpg", backdropPath = "/b60.jpg", releaseDate = "2021-12-01"),
            result(id = 60, posterPath = "/p60-dup.jpg", backdropPath = "/b60-dup.jpg", releaseDate = "2021-12-01"),
            result(id = 61, posterPath = null, backdropPath = "/b61.jpg", releaseDate = "2019-12-25"),
            result(id = 62, posterPath = "/p62.jpg", backdropPath = null, releaseDate = null)
        )

        val mapped = service.mapAndFilterResults(input, fixedToday)

        assertEquals(3, mapped.size)
        assertEquals(listOf("tmdb:60", "tmdb:61", "tmdb:62"), mapped.map { it.id })

        val first = mapped[0]
        assertEquals("https://image.tmdb.org/t/p/w500/p60.jpg", first.poster)
        assertEquals("https://image.tmdb.org/t/p/w1280/b60.jpg", first.background)
        assertEquals("2021", first.releaseInfo)

        val second = mapped[1]
        assertEquals("https://image.tmdb.org/t/p/w780/b61.jpg", second.poster)
        assertEquals("https://image.tmdb.org/t/p/w1280/b61.jpg", second.background)
        assertEquals("2019", second.releaseInfo)

        val third = mapped[2]
        assertEquals("https://image.tmdb.org/t/p/w500/p62.jpg", third.poster)
        assertNull(third.background)
        assertNull(third.releaseInfo)
    }
}
