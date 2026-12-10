package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.ContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCatalogPrioritizationTest {

    private fun catalog(
        type: ContentType,
        id: String,
        name: String = id
    ): CatalogDescriptor = CatalogDescriptor(type = type, id = id, name = name)

    private fun addon(
        id: String,
        name: String = id,
        catalogs: List<CatalogDescriptor> = emptyList()
    ): Addon = Addon(
        id = id,
        name = name,
        version = "1.0",
        description = null,
        logo = null,
        baseUrl = "https://example.com",
        catalogs = catalogs,
        types = listOf(ContentType.MOVIE, ContentType.SERIES),
        resources = emptyList()
    )

    private fun key(addonId: String, type: String, catalogId: String): String =
        "${addonId}_${type}_${catalogId}"

    @Test
    fun `selectEagerAndLazyCatalogs prioritizes catalogOrder over raw addon order`() {
        val cinemetaCat = catalog(ContentType.SERIES, "top", "Popular")
        val myTraktCat = catalog(ContentType.SERIES, "watchlist_shows", "MyTrakt Watchlist")
        val simklCat = catalog(ContentType.SERIES, "simkl_watching", "Simkl Watching")

        val cinemeta = addon(id = "cinemeta", catalogs = listOf(cinemetaCat))
        val myTrakt = addon(id = "mytrakt", catalogs = listOf(myTraktCat))
        val simkl = addon(id = "simkl", catalogs = listOf(simklCat))

        // Raw addon installation order puts Cinemeta first.
        val catalogsToLoad = listOf(
            cinemeta to cinemetaCat,
            myTrakt to myTraktCat,
            simkl to simklCat
        )

        // catalogOrder places MyTrakt and Simkl ahead of Cinemeta.
        val catalogOrder = listOf(
            key("mytrakt", "series", "watchlist_shows"),
            key("simkl", "series", "simkl_watching"),
            key("cinemeta", "series", "top")
        )

        val (eager, lazy) = selectEagerAndLazyCatalogs(
            catalogsToLoad = catalogsToLoad,
            catalogOrder = catalogOrder,
            eagerCount = 2,
            isGridLayout = false,
            separateMoviesTvEnabled = false,
            selectedHomeTab = HomeTab.TV_SHOWS
        )

        assertEquals(
            listOf(
                key("mytrakt", "series", "watchlist_shows"),
                key("simkl", "series", "simkl_watching")
            ),
            eager.map { (a, c) -> key(a.id, c.apiType, c.id) }
        )
        assertEquals(
            listOf(key("cinemeta", "series", "top")),
            lazy.map { (a, c) -> key(a.id, c.apiType, c.id) }
        )
    }

    @Test
    fun `selectEagerAndLazyCatalogs prioritizes active HomeTab catalogs first when separateMoviesTvEnabled`() {
        val movieCat = catalog(ContentType.MOVIE, "movie_top", "Movie Top")
        val seriesCat = catalog(ContentType.SERIES, "series_top", "Series Top")

        val movieAddon = addon(id = "movies", catalogs = listOf(movieCat))
        val seriesAddon = addon(id = "series", catalogs = listOf(seriesCat))

        val catalogsToLoad = listOf(
            movieAddon to movieCat,
            seriesAddon to seriesCat
        )

        // Movie catalog appears earlier in catalogOrder, but TV_SHOWS tab is active.
        val catalogOrder = listOf(
            key("movies", "movie", "movie_top"),
            key("series", "series", "series_top")
        )

        val (eager, lazy) = selectEagerAndLazyCatalogs(
            catalogsToLoad = catalogsToLoad,
            catalogOrder = catalogOrder,
            eagerCount = 1,
            isGridLayout = false,
            separateMoviesTvEnabled = true,
            selectedHomeTab = HomeTab.TV_SHOWS
        )

        assertEquals(
            listOf(key("series", "series", "series_top")),
            eager.map { (a, c) -> key(a.id, c.apiType, c.id) }
        )
        assertEquals(
            listOf(key("movies", "movie", "movie_top")),
            lazy.map { (a, c) -> key(a.id, c.apiType, c.id) }
        )
    }

    @Test
    fun `selectEagerAndLazyCatalogs returns all catalogs as eager and none as lazy when isGridLayout`() {
        val c1 = catalog(ContentType.MOVIE, "m1")
        val c2 = catalog(ContentType.SERIES, "s1")
        val c3 = catalog(ContentType.MOVIE, "m2")
        val a = addon(id = "a", catalogs = listOf(c1, c2, c3))

        val catalogsToLoad = listOf(a to c1, a to c2, a to c3)
        val catalogOrder = listOf(
            key("a", "movie", "m1"),
            key("a", "series", "s1"),
            key("a", "movie", "m2")
        )

        val (eager, lazy) = selectEagerAndLazyCatalogs(
            catalogsToLoad = catalogsToLoad,
            catalogOrder = catalogOrder,
            eagerCount = 1,
            isGridLayout = true,
            separateMoviesTvEnabled = true,
            selectedHomeTab = HomeTab.MOVIES
        )

        assertEquals(3, eager.size)
        assertTrue(lazy.isEmpty())
    }

    @Test
    fun `selectPendingCatalogKeysForTab returns up to limit keys ordered by catalogOrder and filtered to selected tab`() {
        val m1 = key("movies", "movie", "m1")
        val s1 = key("series", "series", "s1")
        val m2 = key("movies", "movie", "m2")
        val s2 = key("series", "series", "s2")
        val s3 = key("series", "series", "s3")

        val catalogOrder = listOf(m1, s1, m2, s2, s3)
        val pendingKeys = setOf(m1, s2, m2, s1, s3)
        val apiTypes = mapOf(
            m1 to "movie",
            m2 to "movie",
            s1 to "series",
            s2 to "series",
            s3 to "series"
        )

        val result = selectPendingCatalogKeysForTab(
            catalogOrder = catalogOrder,
            pendingKeys = pendingKeys,
            catalogApiTypeByKey = apiTypes,
            separateMoviesTvEnabled = true,
            selectedHomeTab = HomeTab.TV_SHOWS,
            limit = 2
        )

        assertEquals(listOf(s1, s2), result)
    }
}
