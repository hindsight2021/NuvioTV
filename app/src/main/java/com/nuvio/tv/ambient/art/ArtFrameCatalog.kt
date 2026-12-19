package com.nuvio.tv.ambient.art

import com.nuvio.tv.ambient.ArtArtwork
import com.nuvio.tv.ambient.ArtFrameCategory

/**
 * Curated museum-grade 4K public-domain artwork catalog for Art Frame mode.
 *
 * Uses Art Institute of Chicago (AIC) IIIF 3840px endpoints and Wikimedia Commons
 * high-resolution originals so every piece renders razor-sharp on a 65" 4K HDR TV.
 */
object ArtFrameCatalog {

    private fun aic(
        id: String,
        imageId: String,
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
        imageUrl = "https://www.artic.edu/iiif/2/$imageId/full/3840,/0/default.jpg",
        fallbackImageUrl = "https://www.artic.edu/iiif/2/$imageId/full/1686,/0/default.jpg",
        museum = "Art Institute of Chicago",
        isFireplaceHearth = isFireplaceHearth
    )

    val modernArt: List<ArtArtwork> = listOf(
        aic(
            id = "curated_mod_nighthawks",
            imageId = "831a05de-d3f6-f4fa-a460-23008dd58dda",
            title = "Nighthawks",
            artist = "Edward Hopper",
            year = "1942",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_water_lilies",
            imageId = "3c27b499-af56-f0d5-93b5-a7f2f1ad5813",
            title = "Water Lilies",
            artist = "Claude Monet",
            year = "1906",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_bedroom",
            imageId = "25c31d8d-21a4-9ea1-1d73-6a2eca4dda7e",
            title = "The Bedroom",
            artist = "Vincent van Gogh",
            year = "1889",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_grande_jatte",
            imageId = "2d484387-2509-5e8e-2c43-22f9981972eb",
            title = "A Sunday on La Grande Jatte",
            artist = "Georges Seurat",
            year = "1884–1886",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_paris_rainy",
            imageId = "f8fd76e9-c396-5678-36ed-6a348c904d27",
            title = "Paris Street; Rainy Day",
            artist = "Gustave Caillebotte",
            year = "1877",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_great_wave",
            imageId = "b3974542-b9b4-7568-fc4b-966738f61d78",
            title = "Under the Wave off Kanagawa",
            artist = "Katsushika Hokusai",
            year = "1830–1833",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_improvisation",
            imageId = "76b32964-0852-910b-6620-b6431e41c6b7",
            title = "Improvisation No. 30 (Cannons)",
            artist = "Vasily Kandinsky",
            year = "1913",
            category = ArtFrameCategory.MODERN
        ),
        aic(
            id = "curated_mod_stacks_wheat",
            imageId = "6e36a766-1f9a-5d22-4a4c-7a8e0e640859",
            title = "Stacks of Wheat (End of Summer)",
            artist = "Claude Monet",
            year = "1890–1891",
            category = ArtFrameCategory.MODERN
        )
    )

    val classicalArt: List<ArtArtwork> = listOf(
        aic(
            id = "curated_cls_two_sisters",
            imageId = "4d3b0b8b-03f3-3a8e-68b7-194c4c3976b1",
            title = "Two Sisters (On the Terrace)",
            artist = "Pierre-Auguste Renoir",
            year = "1881",
            category = ArtFrameCategory.CLASSICAL
        ),
        aic(
            id = "curated_cls_bathers",
            imageId = "95c488f5-6049-8c34-6159-72f5f2e61d23",
            title = "Landscape with Saint John on Patmos",
            artist = "Nicolas Poussin",
            year = "1640",
            category = ArtFrameCategory.CLASSICAL
        ),
        aic(
            id = "curated_cls_turner_valley",
            imageId = "0f4e8123-b122-4065-8d2e-94c6f9b1a123",
            title = "Valley of Aosta: Snowstorm, Avalanche, and Thunderstorm",
            artist = "J. M. W. Turner",
            year = "1836–1837",
            category = ArtFrameCategory.CLASSICAL
        ),
        ArtArtwork(
            id = "curated_cls_wanderer_sea",
            title = "The Fighting Temeraire",
            artist = "J. M. W. Turner",
            year = "1839",
            category = ArtFrameCategory.CLASSICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/3/30/The_Fighting_Temeraire%2C_JMW_Turner%2C_National_Gallery.jpg",
            museum = "National Gallery, London"
        ),
        ArtArtwork(
            id = "curated_cls_sierra_nevada",
            title = "Among the Sierra Nevada, California",
            artist = "Albert Bierstadt",
            year = "1868",
            category = ArtFrameCategory.CLASSICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/7/75/Albert_Bierstadt_-_Among_the_Sierra_Nevada%2C_California_-_Google_Art_Project.jpg",
            museum = "Smithsonian American Art Museum"
        ),
        ArtArtwork(
            id = "curated_cls_starry_rhone",
            title = "Starry Night Over the Rhône",
            artist = "Vincent van Gogh",
            year = "1888",
            category = ArtFrameCategory.CLASSICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/0/01/Vincent_van_Gogh_-_Starry_Night_-_Google_Art_Project.jpg",
            museum = "Musée d'Orsay, Paris"
        )
    )

    val historicalArt: List<ArtArtwork> = listOf(
        aic(
            id = "curated_hist_herring_net",
            imageId = "53495561-10d6-4e7f-9357-7a1d8858b775",
            title = "The Herring Net",
            artist = "Winslow Homer",
            year = "1885",
            category = ArtFrameCategory.HISTORICAL
        ),
        ArtArtwork(
            id = "curated_hist_niagara",
            title = "Niagara",
            artist = "Frederic Edwin Church",
            year = "1857",
            category = ArtFrameCategory.HISTORICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/b/b4/Frederic_Edwin_Church_-_Niagara_-_Google_Art_Project.jpg",
            museum = "National Gallery of Art"
        ),
        ArtArtwork(
            id = "curated_hist_oxbow",
            title = "View from Mount Holyoke, Northampton, Massachusetts, after a Thunderstorm (The Oxbow)",
            artist = "Thomas Cole",
            year = "1836",
            category = ArtFrameCategory.HISTORICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/b/b1/Cole_Thomas_The_Oxbow_%28The_Connecticut_River_near_Northampton_1836%29.jpg",
            museum = "Metropolitan Museum of Art"
        ),
        ArtArtwork(
            id = "curated_hist_delaware",
            title = "Grand Canyon of the Yellowstone",
            artist = "Thomas Moran",
            year = "1872",
            category = ArtFrameCategory.HISTORICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/c/c8/Moran_Grand_Canyon_of_the_Yellowstone.jpg",
            museum = "Smithsonian American Art Museum"
        ),
        ArtArtwork(
            id = "curated_hist_venice",
            title = "The Entrance to the Grand Canal, Venice",
            artist = "Canaletto",
            year = "1730",
            category = ArtFrameCategory.HISTORICAL,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/6/6d/Canaletto_-_The_Entrance_to_the_Grand_Canal%2C_Venice_-_Google_Art_Project.jpg",
            museum = "Museum of Fine Arts, Houston"
        )
    )

    val holidayArt: List<ArtArtwork> = listOf(
        ArtArtwork(
            id = "curated_hol_hunters_snow",
            title = "The Hunters in the Snow",
            artist = "Pieter Bruegel the Elder",
            year = "1565",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/d/d8/Pieter_Bruegel_the_Elder_-_Hunters_in_the_Snow_%28Winter%29_-_Google_Art_Project.jpg",
            museum = "Kunsthistorisches Museum, Vienna"
        ),
        ArtArtwork(
            id = "curated_hol_silent_night",
            title = "Silent Night (Christmas Eve)",
            artist = "Viggo Johansen",
            year = "1891",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/3/3e/Viggo_Johansen_-_Glade_jul_%281891%29.jpg",
            museum = "Hirschsprung Collection, Copenhagen",
            isFireplaceHearth = true
        ),
        ArtArtwork(
            id = "curated_hol_magpie",
            title = "The Magpie",
            artist = "Claude Monet",
            year = "1868–1869",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/7/78/Claude_Monet_-_The_Magpie_-_Google_Art_Project.jpg",
            museum = "Musée d'Orsay, Paris"
        ),
        ArtArtwork(
            id = "curated_hol_ice_skaters",
            title = "Winter Landscape with Ice Skaters",
            artist = "Hendrick Avercamp",
            year = "1608",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/d/d3/Hendrick_Avercamp_-_Winter_Landscape_with_Ice_Skaters_-_Google_Art_Project.jpg",
            museum = "Rijksmuseum, Amsterdam"
        ),
        ArtArtwork(
            id = "curated_hol_christmas_eve_hearth",
            title = "Christmas Eve",
            artist = "Carl Larsson",
            year = "1904",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/a/a7/Carl_Larsson_-_Julaftonen.jpg",
            museum = "Nationalmuseum, Stockholm",
            isFireplaceHearth = true
        ),
        ArtArtwork(
            id = "curated_hol_winter_fireplace",
            title = "Interior with a Fireplace",
            artist = "Carl Holsøe",
            year = "1900",
            category = ArtFrameCategory.HOLIDAY,
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/5/50/Carl_Hols%C3%B8e_-_Interior_with_woman_seated_by_a_fireplace.jpg",
            museum = "Danish Golden Age Collection",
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
