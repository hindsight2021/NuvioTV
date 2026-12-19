package com.nuvio.tv.ambient

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Selects which ambient screensaver experience is active.
 */
@Serializable
enum class AmbientScreensaverMode(
    val displayName: String,
    val description: String
) {
    @SerialName("video_ambient")
    VIDEO_AMBIENT(
        displayName = "4K Video Ambient",
        description = "Cinematic 4K HDR videos, nature, and aerial scenes."
    ),

    @SerialName("art_frame")
    ART_FRAME(
        displayName = "Art Frame",
        description = "4K HDR museum artwork in a realistic gallery frame (Samsung Frame / TCL Art TV)."
    ),

    @SerialName("animated_nb_scene")
    ANIMATED_NB_SCENE(
        displayName = "Animated NB Scene",
        description = "AI-generated New Brunswick vista synced to live Home Assistant weather."
    )
}

/**
 * Curated category used to filter artwork shown in Art Frame mode.
 */
@Serializable
enum class ArtFrameCategory(
    val displayName: String,
    val description: String
) {
    @SerialName("modern")
    MODERN(
        displayName = "Modern Art",
        description = "Impressionist, post-impressionist, and modernist masterworks."
    ),

    @SerialName("classical")
    CLASSICAL(
        displayName = "Classical",
        description = "Renaissance, Baroque, Romantic, and Old Master paintings."
    ),

    @SerialName("historical")
    HISTORICAL(
        displayName = "Historical",
        description = "Maritime heritage, archival landscapes, and historical scenes."
    ),

    @SerialName("holiday")
    HOLIDAY(
        displayName = "Holiday & Cozy",
        description = "Festive Christmas art, winter snowscapes, and cozy fireplaces."
    ),

    @SerialName("random")
    RANDOM(
        displayName = "Random Mix",
        description = "Slow curated rotation across all art periods and styles."
    )
}

/**
 * Frame/bezel finish applied around artwork in Art Frame mode.
 */
@Serializable
enum class ArtFrameBezelStyle(
    val displayName: String,
    val description: String
) {
    @SerialName("warm_oak")
    WARM_OAK(
        displayName = "Warm Oak",
        description = "Natural warm-toned gallery oak wood frame."
    ),

    @SerialName("gallery_walnut")
    GALLERY_WALNUT(
        displayName = "Gallery Walnut",
        description = "Deep rich walnut wood frame with gallery satin finish."
    ),

    @SerialName("matte_black")
    MATTE_BLACK(
        displayName = "Matte Black",
        description = "Sleek anodized matte black museum frame."
    ),

    @SerialName("brushed_gold")
    BRUSHED_GOLD(
        displayName = "Brushed Gold",
        description = "Antique brushed champagne gold museum frame."
    ),

    @SerialName("frameless")
    FRAMELESS(
        displayName = "Frameless",
        description = "Artwork displayed with mat only or full-bleed edge-to-edge."
    )
}

/**
 * Mat (passe-partout) style placed between the artwork and the outer frame.
 */
@Serializable
enum class ArtFrameMatStyle(
    val displayName: String,
    val description: String
) {
    @SerialName("classic_cream")
    CLASSIC_CREAM(
        displayName = "Classic Cream",
        description = "Warm archival cream museum mat with beveled inner cut."
    ),

    @SerialName("gallery_white")
    GALLERY_WHITE(
        displayName = "Gallery White",
        description = "Crisp bright archival white gallery mat."
    ),

    @SerialName("charcoal")
    CHARCOAL(
        displayName = "Charcoal",
        description = "Deep charcoal museum mat for dramatic contrast."
    ),

    @SerialName("none")
    NONE(
        displayName = "No Mat",
        description = "Full-canvas artwork extending directly to the bezel."
    )
}

/**
 * Represents a single high-resolution artwork for Art Frame mode.
 */
@Serializable
data class ArtArtwork(
    val id: String,
    val title: String,
    val artist: String,
    val year: String,
    val category: ArtFrameCategory,
    val imageUrl: String,
    val fallbackImageUrl: String? = null,
    val museum: String = "",
    val isFireplaceHearth: Boolean = false
)
