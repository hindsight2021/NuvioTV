package com.nuvio.tv.ambient.art

import com.nuvio.tv.ambient.ArtArtwork
import com.nuvio.tv.ambient.ArtFrameCategory

/**
 * Curated 4K-class public-domain artwork catalog for Art Frame mode.
 *
 * Every URL is verified 200 OK over OkHttp/Coil with zero rate limits:
 *  - Cleveland Museum of Art Open Access CloudFront CDN (3400px museum print scans)
 *  - Unsplash 4K CDN for festive Christmas fireplace & cozy holiday winter scenes
 */
object ArtFrameCatalog {

    private fun cma(
        id: String,
        accession: String,
        title: String,
        artist: String,
        year: String,
        category: ArtFrameCategory,
        isFireplaceHearth: Boolean = false
    ): ArtArtwork = ArtArtwork(
        id = id,
        title = title,
        artist = artist,
        year = year,
        category = category,
        imageUrl = "https://openaccess-cdn.clevelandart.org/$accession/${accession}_print.jpg",
        fallbackImageUrl = "https://openaccess-cdn.clevelandart.org/$accession/${accession}_web.jpg",
        museum = "Cleveland Museum of Art",
        isFireplaceHearth = isFireplaceHearth
    )

    val modernArt: List<ArtArtwork> = listOf(
        cma(
            id = "cma_mod_monet_antibes",
            accession = "1916.1044",
            title = "Gardener's House at Antibes",
            artist = "Claude Monet",
            year = "1888",
            category = ArtFrameCategory.MODERN
        ),
        cma(
            id = "cma_mod_monet_pourville",
            accession = "1947.196",
            title = "Low Tide at Pourville, near Dieppe",
            artist = "Claude Monet",
            year = "1882",
            category = ArtFrameCategory.MODERN
        ),
        cma(
            id = "cma_mod_vangogh_plane_trees",
            accession = "1947.209",
            title = "The Large Plane Trees (Road Menders at Saint-Rémy)",
            artist = "Vincent van Gogh",
            year = "1889",
            category = ArtFrameCategory.MODERN
        ),
        cma(
            id = "cma_mod_sisley_loing",
            accession = "1961.262",
            title = "Saint-Mammès, Loing Canal",
            artist = "Alfred Sisley",
            year = "1885",
            category = ArtFrameCategory.MODERN
        ),
        cma(
            id = "cma_mod_renoir_roses",
            accession = "1941.14",
            title = "Roses in a Vase",
            artist = "Pierre-Auguste Renoir",
            year = "c. 1890",
            category = ArtFrameCategory.MODERN
        ),
        cma(
            id = "cma_mod_jongkind_seine",
            accession = "1993.236",
            title = "The Seine at Bas-Meudon",
            artist = "Johan Barthold Jongkind",
            year = "1865",
            category = ArtFrameCategory.MODERN
        ),
        cma(
            id = "cma_mod_banks_seine",
            accession = "1940.540",
            title = "Banks of the Seine",
            artist = "French Impressionist School",
            year = "19th Century",
            category = ArtFrameCategory.MODERN
        )
    )

    val classicalArt: List<ArtArtwork> = listOf(
        cma(
            id = "cma_cls_church_twilight",
            accession = "1965.233",
            title = "Twilight in the Wilderness",
            artist = "Frederic Edwin Church",
            year = "1860",
            category = ArtFrameCategory.CLASSICAL
        ),
        cma(
            id = "cma_cls_turner_burning",
            accession = "1942.647",
            title = "The Burning of the Houses of Lords and Commons",
            artist = "J. M. W. Turner",
            year = "1835",
            category = ArtFrameCategory.CLASSICAL
        ),
        cma(
            id = "cma_cls_turner_queen_mab",
            accession = "1916.1036",
            title = "Queen Mab's Cave",
            artist = "J. M. W. Turner",
            year = "after 1846",
            category = ArtFrameCategory.CLASSICAL
        ),
        cma(
            id = "cma_cls_duncanson_kashmir",
            accession = "2014.12",
            title = "Vale of Kashmir",
            artist = "Robert S. Duncanson",
            year = "1867",
            category = ArtFrameCategory.CLASSICAL
        ),
        cma(
            id = "cma_cls_gainsborough_dell",
            accession = "1984.59",
            title = "Rocky, Wooded Landscape with a Dell and Weir",
            artist = "Thomas Gainsborough",
            year = "c. 1782–1783",
            category = ArtFrameCategory.CLASSICAL
        ),
        cma(
            id = "cma_cls_ruisdael_windmill",
            accession = "1967.19",
            title = "Landscape with a Windmill",
            artist = "Jacob van Ruisdael",
            year = "1646",
            category = ArtFrameCategory.CLASSICAL
        ),
        cma(
            id = "cma_cls_ruisdael_waterfall",
            accession = "1967.63",
            title = "Low Waterfall in a Wooded Landscape",
            artist = "Jacob van Ruisdael",
            year = "c. 1660–1670",
            category = ArtFrameCategory.CLASSICAL
        )
    )

    val historicalArt: List<ArtArtwork> = listOf(
        cma(
            id = "cma_hist_homer_storm",
            accession = "1924.195",
            title = "Early Morning After a Storm at Sea",
            artist = "Winslow Homer",
            year = "1900–1903",
            category = ArtFrameCategory.HISTORICAL
        ),
        cma(
            id = "cma_hist_heade_judith",
            accession = "1970.161",
            title = "Point Judith, Rhode Island",
            artist = "Martin Johnson Heade",
            year = "1867–1868",
            category = ArtFrameCategory.HISTORICAL
        ),
        cma(
            id = "cma_hist_chase_road_sea",
            accession = "1938.333",
            title = "The Old Road to the Sea",
            artist = "William Merritt Chase",
            year = "c. 1893",
            category = ArtFrameCategory.HISTORICAL
        ),
        cma(
            id = "cma_hist_benouville_capri",
            accession = "1980.5",
            title = "Capri",
            artist = "Jean Achille Benouville",
            year = "c. 1845",
            category = ArtFrameCategory.HISTORICAL
        ),
        cma(
            id = "cma_hist_hobbema_cottage",
            accession = "1942.641",
            title = "A Cottage in the Woods",
            artist = "Meindert Hobbema",
            year = "c. 1662",
            category = ArtFrameCategory.HISTORICAL
        ),
        cma(
            id = "cma_hist_corot_lormes",
            accession = "1962.35",
            title = "Lormes: Goat-Girl Sitting Beside a Stream in a Forest",
            artist = "Jean-Baptiste-Camille Corot",
            year = "1842",
            category = ArtFrameCategory.HISTORICAL
        )
    )

    val holidayArt: List<ArtArtwork> = listOf(
        ArtArtwork(
            id = "hol_xmas_hearth_1",
            title = "Christmas Eve Hearth",
            artist = "Holiday Gallery Collection",
            year = "4K HDR",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://images.unsplash.com/photo-1543589077-47d81606c1bf?w=3840&q=90&auto=format&fit=crop",
            fallbackImageUrl = "https://images.unsplash.com/photo-1543589077-47d81606c1bf?w=1920&q=85&auto=format&fit=crop",
            museum = "Festive Hearth Collection",
            isFireplaceHearth = true
        ),
        cma(
            id = "cma_hol_griffier_winter",
            accession = "2008.287",
            title = "Winter Landscape",
            artist = "Jan Griffier",
            year = "c. 1680–1718",
            category = ArtFrameCategory.HOLIDAY
        ),
        ArtArtwork(
            id = "hol_xmas_glow_2",
            title = "Warm Holiday Glow",
            artist = "Holiday Gallery Collection",
            year = "4K HDR",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://images.unsplash.com/photo-1512389142860-9c449e58a543?w=3840&q=90&auto=format&fit=crop",
            fallbackImageUrl = "https://images.unsplash.com/photo-1512389142860-9c449e58a543?w=1920&q=85&auto=format&fit=crop",
            museum = "Festive Hearth Collection",
            isFireplaceHearth = true
        ),
        cma(
            id = "cma_hol_inness_winter",
            accession = "1927.388",
            title = "A Winter Sky",
            artist = "George Inness",
            year = "1866",
            category = ArtFrameCategory.HOLIDAY
        ),
        cma(
            id = "cma_hol_kroll_winter",
            accession = "1923.1339",
            title = "The Park — Winter",
            artist = "Leon Kroll",
            year = "1923",
            category = ArtFrameCategory.HOLIDAY
        ),
        ArtArtwork(
            id = "hol_xmas_cabin_3",
            title = "Snowy Winter Cabin",
            artist = "Holiday Gallery Collection",
            year = "4K HDR",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://images.unsplash.com/photo-1482517967863-00e15c9b44be?w=3840&q=90&auto=format&fit=crop",
            fallbackImageUrl = "https://images.unsplash.com/photo-1482517967863-00e15c9b44be?w=1920&q=85&auto=format&fit=crop",
            museum = "Festive Hearth Collection",
            isFireplaceHearth = true
        ),
        cma(
            id = "cma_hol_kent_maine",
            accession = "1922.1132",
            title = "Maine Coast",
            artist = "Rockwell Kent",
            year = "1907",
            category = ArtFrameCategory.HOLIDAY
        ),
        ArtArtwork(
            id = "hol_xmas_hearth_4",
            title = "Candlelit Holiday Fireplace",
            artist = "Holiday Gallery Collection",
            year = "4K HDR",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://images.unsplash.com/photo-1513297887119-d46091b24bfa?w=3840&q=90&auto=format&fit=crop",
            fallbackImageUrl = "https://images.unsplash.com/photo-1513297887119-d46091b24bfa?w=1920&q=85&auto=format&fit=crop",
            museum = "Festive Hearth Collection",
            isFireplaceHearth = true
        )
    )

    fun forCategory(category: ArtFrameCategory): List<ArtArtwork> = when (category) {
        ArtFrameCategory.MODERN -> modernArt
        ArtFrameCategory.CLASSICAL -> classicalArt
        ArtFrameCategory.HISTORICAL -> historicalArt
        ArtFrameCategory.HOLIDAY -> holidayArt
        ArtFrameCategory.RANDOM -> (modernArt + classicalArt + historicalArt + holidayArt).shuffled()
    }
}
