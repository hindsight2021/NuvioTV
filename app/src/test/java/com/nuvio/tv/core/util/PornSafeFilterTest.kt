package com.nuvio.tv.core.util

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.AddonBehaviorHints
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.NextUpInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PornSafeFilterTest {

    private fun addon(
        id: String = "com.example.addon",
        name: String = "Example Addon",
        description: String? = null,
        baseUrl: String = "https://example.com",
        rawTypes: List<String> = listOf("movie"),
        types: List<ContentType> = listOf(ContentType.MOVIE),
        idPrefixes: List<String> = emptyList(),
        behaviorHints: AddonBehaviorHints? = null,
        catalogs: List<CatalogDescriptor> = emptyList()
    ): Addon = Addon(
        id = id,
        name = name,
        version = "1.0.0",
        description = description,
        logo = null,
        baseUrl = baseUrl,
        catalogs = catalogs,
        types = types,
        rawTypes = rawTypes,
        resources = emptyList(),
        idPrefixes = idPrefixes,
        behaviorHints = behaviorHints
    )

    private fun watchProgress(
        contentId: String = "tt1234567",
        contentType: String = "movie",
        name: String = "Some Movie",
        poster: String? = null,
        addonBaseUrl: String? = null
    ): WatchProgress = WatchProgress(
        contentId = contentId,
        contentType = contentType,
        name = name,
        poster = poster,
        backdrop = null,
        logo = null,
        videoId = contentId,
        season = null,
        episode = null,
        episodeTitle = null,
        position = 1000L,
        duration = 10000L,
        lastWatched = 1L,
        addonBaseUrl = addonBaseUrl
    )

    private fun metaPreview(
        id: String = "tt1234567",
        type: ContentType = ContentType.MOVIE,
        rawType: String = type.toApiString(),
        name: String = "Some Movie",
        poster: String? = null,
        genres: List<String> = emptyList()
    ): MetaPreview = MetaPreview(
        id = id,
        type = type,
        rawType = rawType,
        name = name,
        poster = poster,
        posterShape = PosterShape.POSTER,
        background = null,
        logo = null,
        description = null,
        releaseInfo = null,
        imdbRating = null,
        genres = genres
    )

    @Test
    fun `addon with adult behavior hint is detected as adult`() {
        val adultAddon = addon(behaviorHints = AddonBehaviorHints(adult = true))
        assertTrue(PornSafeFilter.isAdultAddon(adultAddon))
    }

    @Test
    fun `normal cinemeta addon is not detected as adult`() {
        val cinemeta = addon(
            id = "com.linvo.cinemeta",
            name = "Cinemeta",
            baseUrl = "https://v3-cinemeta.strem.io",
            rawTypes = listOf("movie", "series"),
            types = listOf(ContentType.MOVIE, ContentType.SERIES),
            idPrefixes = listOf("tt")
        )
        assertFalse(PornSafeFilter.isAdultAddon(cinemeta))
    }

    @Test
    fun `addon with porn xxx or adult rawTypes is detected as adult`() {
        assertTrue(PornSafeFilter.isAdultAddon(addon(rawTypes = listOf("porn"))))
        assertTrue(PornSafeFilter.isAdultAddon(addon(rawTypes = listOf("xxx"))))
        assertTrue(PornSafeFilter.isAdultAddon(addon(rawTypes = listOf("adult"))))
    }

    @Test
    fun `addon with adult name baseUrl or id is detected as adult`() {
        assertTrue(PornSafeFilter.isAdultAddon(addon(name = "PornTube")))
        assertTrue(PornSafeFilter.isAdultAddon(addon(baseUrl = "https://www.xvideos.com/manifest.json")))
        assertTrue(PornSafeFilter.isAdultAddon(addon(id = "com.pornhub.addon")))
    }

    @Test
    fun `young adult genre and description do not false positive`() {
        val yaAddon = addon(
            id = "com.example.ya",
            name = "Young Adult Movies",
            description = "Curated Young Adult dramas and teen adventures"
        )
        assertFalse(PornSafeFilter.isAdultAddon(yaAddon))
        assertFalse(PornSafeFilter.isAdultGenre("Young Adult"))
        assertFalse(PornSafeFilter.hasAdultGenre(listOf("Young Adult", "Drama")))

        val meta = metaPreview(
            id = "tt9999999",
            name = "Young Adult Adventure",
            genres = listOf("Young Adult", "Adventure")
        )
        assertFalse(PornSafeFilter.isAdultMetaPreview(meta))
    }

    @Test
    fun `isAdultContentType matches adult types and rejects normal types`() {
        for (adultType in listOf("porn", "xxx", "adult", "18+", "hentai", "NSFW")) {
            assertTrue("Expected $adultType to be adult", PornSafeFilter.isAdultContentType(adultType))
        }
        for (normalType in listOf("movie", "series", "tv", "anime", "channel", "other")) {
            assertFalse("Expected $normalType not to be adult", PornSafeFilter.isAdultContentType(normalType))
        }
    }

    @Test
    fun `isAdultCatalog catches adult catalog on normal addon`() {
        val normalAddon = addon(id = "com.example.mixed", name = "Mixed Catalogs")
        val pornTypeCatalog = CatalogDescriptor(
            type = ContentType.UNKNOWN,
            rawType = "porn",
            id = "cat1",
            name = "Trending"
        )
        val xxxNameCatalog = CatalogDescriptor(
            type = ContentType.MOVIE,
            rawType = "movie",
            id = "cat2",
            name = "XXX Movies"
        )
        val normalCatalog = CatalogDescriptor(
            type = ContentType.MOVIE,
            rawType = "movie",
            id = "top",
            name = "Popular Movies"
        )

        assertTrue(PornSafeFilter.isAdultCatalog(normalAddon, pornTypeCatalog))
        assertTrue(PornSafeFilter.isAdultCatalog(normalAddon, xxxNameCatalog))
        assertFalse(PornSafeFilter.isAdultCatalog(normalAddon, normalCatalog))
    }

    @Test
    fun `buildAdultSourceIndex extracts normalized baseUrls and non-generic idPrefixes`() {
        val adultAddon = addon(
            id = "com.porntube.addon",
            name = "PornTube",
            baseUrl = "https://PornTube.example.com/manifest.json",
            rawTypes = listOf("porn"),
            idPrefixes = listOf("tt", "tmdb:", "pt:", "porntube_")
        )
        val normalAddon = addon(
            id = "com.linvo.cinemeta",
            name = "Cinemeta",
            baseUrl = "https://v3-cinemeta.strem.io",
            idPrefixes = listOf("tt")
        )

        val index = PornSafeFilter.buildAdultSourceIndex(listOf(adultAddon, normalAddon))

        assertTrue("https://porntube.example.com" in index.adultBaseUrls)
        assertFalse("https://v3-cinemeta.strem.io" in index.adultBaseUrls)
        assertTrue("pt:" in index.adultIdPrefixes)
        assertTrue("porntube_" in index.adultIdPrefixes)
        assertFalse("tt" in index.adultIdPrefixes)
        assertFalse("tmdb:" in index.adultIdPrefixes)
    }

    @Test
    fun `isAdultWatchProgress catches adult entries and allows normal movies`() {
        val adultAddon = addon(
            id = "com.custom.adult",
            name = "Custom Adult",
            baseUrl = "https://custom-source.example.com/",
            behaviorHints = AddonBehaviorHints(adult = true),
            idPrefixes = listOf("ca:")
        )
        val index = PornSafeFilter.buildAdultSourceIndex(listOf(adultAddon))

        assertTrue(
            PornSafeFilter.isAdultWatchProgress(
                watchProgress(contentId = "abc", contentType = "porn"),
                index
            )
        )
        assertTrue(
            PornSafeFilter.isAdultWatchProgress(
                watchProgress(
                    contentId = "abc",
                    contentType = "movie",
                    addonBaseUrl = "https://custom-source.example.com/manifest.json"
                ),
                index
            )
        )
        assertTrue(
            PornSafeFilter.isAdultWatchProgress(
                watchProgress(contentId = "ca:9876", contentType = "movie"),
                index
            )
        )
        assertTrue(
            PornSafeFilter.isAdultWatchProgress(
                watchProgress(
                    contentId = "abc",
                    contentType = "movie",
                    poster = "https://ci.phncdn.com/pics/123.jpg"
                ),
                index
            )
        )
        assertFalse(
            PornSafeFilter.isAdultWatchProgress(
                watchProgress(
                    contentId = "tt1234567",
                    contentType = "movie",
                    name = "Inception",
                    poster = "https://image.tmdb.org/t/p/w500/poster.jpg"
                ),
                index
            )
        )
    }

    @Test
    fun `isAdultContinueWatchingItem catches InProgress and NextUp adult items`() {
        val adultInProgressByGenre = ContinueWatchingItem.InProgress(
            progress = watchProgress(contentId = "tt5555555", contentType = "movie"),
            episodeThumbnail = null,
            genres = listOf("Adult")
        )
        val adultInProgressByThumb = ContinueWatchingItem.InProgress(
            progress = watchProgress(contentId = "tt5555556", contentType = "movie"),
            episodeThumbnail = "https://ci.phncdn.com/thumbs/999.jpg",
            genres = emptyList()
        )
        val adultNextUp = ContinueWatchingItem.NextUp(
            info = NextUpInfo(
                contentId = "pornhub:888",
                contentType = "series",
                name = "Adult Series",
                poster = null,
                backdrop = null,
                logo = null,
                videoId = "pornhub:888:1:2",
                season = 1,
                episode = 2,
                episodeTitle = null,
                thumbnail = null,
                lastWatched = 1L,
                sortTimestamp = 1L,
                genres = emptyList()
            )
        )
        val normalInProgress = ContinueWatchingItem.InProgress(
            progress = watchProgress(contentId = "tt1234567", contentType = "movie", name = "Normal Movie"),
            episodeThumbnail = "https://image.tmdb.org/t/p/w500/thumb.jpg",
            genres = listOf("Action")
        )

        assertTrue(PornSafeFilter.isAdultContinueWatchingItem(adultInProgressByGenre))
        assertTrue(PornSafeFilter.isAdultContinueWatchingItem(adultInProgressByThumb))
        assertTrue(PornSafeFilter.isAdultContinueWatchingItem(adultNextUp))
        assertFalse(PornSafeFilter.isAdultContinueWatchingItem(normalInProgress))
    }

    @Test
    fun `isAdultMetaPreview catches adult previews and allows normal movies`() {
        assertTrue(
            PornSafeFilter.isAdultMetaPreview(
                metaPreview(id = "abc1", type = ContentType.UNKNOWN, rawType = "porn")
            )
        )
        assertTrue(
            PornSafeFilter.isAdultMetaPreview(
                metaPreview(id = "tt1234567", genres = listOf("Erotic"))
            )
        )
        assertTrue(
            PornSafeFilter.isAdultMetaPreview(
                metaPreview(id = "pornhub:12345")
            )
        )
        assertTrue(
            PornSafeFilter.isAdultMetaPreview(
                metaPreview(id = "abc2", poster = "https://ci.phncdn.com/pics/123.jpg")
            )
        )
        assertFalse(
            PornSafeFilter.isAdultMetaPreview(
                metaPreview(
                    id = "tt1234567",
                    name = "Normal Movie",
                    poster = "https://image.tmdb.org/t/p/w500/poster.jpg",
                    genres = listOf("Action", "Drama")
                )
            )
        )
    }

    @Test
    fun `gayplus addon and its catalogs and id prefixes are always classified as adult`() {
        val gayPlusCatalog = CatalogDescriptor(
            type = ContentType.UNKNOWN,
            rawType = "Gay",
            id = "new-r11b2",
            name = "New"
        )
        val gayPlus = addon(
            id = "gayplus.addon",
            name = "Gay+",
            baseUrl = "https://gayplus.app",
            rawTypes = listOf("Gay", "movie"),
            idPrefixes = listOf("xv:", "xh:", "gt:", "cam4:"),
            behaviorHints = AddonBehaviorHints(adult = true, configurable = false),
            catalogs = listOf(gayPlusCatalog)
        )

        assertTrue(PornSafeFilter.isAdultAddon(gayPlus))
        assertTrue(PornSafeFilter.isAdultCatalog(gayPlus, gayPlusCatalog))
        // Still detected even if behaviorHints were omitted.
        assertTrue(PornSafeFilter.isAdultAddon(gayPlus.copy(behaviorHints = null)))

        val index = PornSafeFilter.buildAdultSourceIndex(listOf(gayPlus))
        assertTrue(PornSafeFilter.isAdultContentId("xv:12345", null, index))
        assertTrue(PornSafeFilter.isAdultContentId("xh:98765", null, index))
        assertTrue(PornSafeFilter.isAdultContentId("gt:55555", null, index))
        assertTrue(PornSafeFilter.isAdultContentId("cam4:room1", null, index))
    }
}
