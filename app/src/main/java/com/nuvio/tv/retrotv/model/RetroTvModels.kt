package com.nuvio.tv.retrotv.model

import com.nuvio.tv.retrotv.registry.RetroContentType

enum class RetroChannelKind {
    YOUTUBE,
    HLS_LIVE,
    SMPTE_BARS,
    WEATHER_SCAN,
    KNN_NEWS,
    MARQUEE_TV,
    ECLIPSE_TOP10,
    DEPARTURE_LOUNGE,
    REELZ_TV,
    PREVUE_GUIDE,
    WEEKLY_EVENTS,
    FINANCE_90S,
    ROBOT_VACUUM,
    ADSB_RADAR,
    PEGGY_AI,
    FITNESS_90S,
    HINDSIGHT_CLUB,
    HIDDEN_100,
    EASTER_EGG,
    STATIC_SNOW,
    SCRAMBLED,
    VCR_BLUE
}

/**
 * Station-specific original animated broadcast identity overlays rendered over live
 * video playback (bugs, daypart lower-thirds, year markers, mall wayfinding, campfire
 * host cards, sitcom theme bumpers, and 4-channel comparison grids).
 */
enum class RetroStationOverlayMode {
    NONE,
    TIMEWARP,
    AFTERSCHOOL_97,
    TOON9_WARNER,
    BACKLOT,
    MIDNIGHT_SOCIETY,
    THE_MALL,
    SICK_DAY,
    SITCOMVERSE,
    VIDEO_RENTAL,
    BLOOP,
    NFB_VAULT,
    CHANNEL_ZERO,
    THE_OTHER_CHANNEL
}

enum class RetroSeasonMode(val displayName: String) {
    AUTO("Auto (Holiday Nov-Jan)"),
    HOLIDAY("Always Retro Christmas"),
    CLASSIC("Classic 90s Year-Round");

    fun next(): RetroSeasonMode = entries[(ordinal + 1) % entries.size]
}

enum class RetroCrtPreset(val displayName: String) {
    AUTHENTIC_90S("Authentic 90s CRT"),
    WOODGRAIN("90s Woodgrain Living Room"),
    SUBTLE("Subtle Scanlines"),
    OFF("Clean Digital");

    fun next(): RetroCrtPreset = entries[(ordinal + 1) % entries.size]
}

enum class RetroAspectMode(val displayName: String) {
    CRT_4_3("4:3 Classic CRT"),
    FULL_16_9("16:9 Fullscreen");

    fun toggle(): RetroAspectMode =
        if (this == CRT_4_3) FULL_16_9 else CRT_4_3
}

enum class RetroPlayerSlot {
    SLOT_A,
    SLOT_B;

    fun other(): RetroPlayerSlot = if (this == SLOT_A) SLOT_B else SLOT_A
}

data class RetroClip(
    val youtubeId: String,
    val title: String,
    val durationSec: Int,
    val yearTag: String = "90s",
    val streamUrl: String? = null,
    val contentType: RetroContentType = RetroContentType.CLIP,
    val attribution: String = "",
    val eraYear: Int? = null,
    val familySafe: Boolean = true,
    val themeTags: List<String> = emptyList()
)

data class RetroPpvConfig(
    val priceLabel: String,
    val ratingLabel: String,
    val eventTitle: String,
    val disclaimerLine: String
)

data class RetroChannel(
    val id: String,
    val number: Int,
    val callSign: String,
    val name: String,
    val tagline: String,
    val category: String,
    val accentHex: Long,
    val kind: RetroChannelKind,
    val isHoliday: Boolean = false,
    val hasScrambledOverlay: Boolean = false,
    val clips: List<RetroClip> = emptyList(),
    val overlayMode: RetroStationOverlayMode = RetroStationOverlayMode.NONE,
    val ppvConfig: RetroPpvConfig? = null
) {
    val formattedNumber: String get() = number.toString().padStart(2, '0')
    val isFakeChannel: Boolean get() = kind != RetroChannelKind.YOUTUBE && kind != RetroChannelKind.HLS_LIVE
    val isPpvChannel: Boolean get() = ppvConfig != null
}

data class ScheduledBroadcastSlot(
    val clip: RetroClip,
    val clipIndex: Int,
    val seekPositionMs: Long,
    val remainingMs: Long,
    val nextClip: RetroClip?
)

data class RetroTvSettings(
    val crtPreset: RetroCrtPreset = RetroCrtPreset.AUTHENTIC_90S,
    val aspectMode: RetroAspectMode = RetroAspectMode.CRT_4_3,
    val soundEffectsEnabled: Boolean = true,
    val crtHumEnabled: Boolean = false,
    val seasonMode: RetroSeasonMode = RetroSeasonMode.CLASSIC,
    val lastChannelNumber: Int = 4,
    val retroVolume: Float = 0.85f,
    val postXmas2027Migrated: Boolean = false,
    val timewarpYearOverride: Int? = null,
    val sickDayFamilyMode: Boolean = true,
    val sitcomverseDiscoveryMode: Boolean = false,
    val hindsightAutoplayOptIn: Boolean = false,
    val hindsightLoungeMode: Boolean = false,
    val hindsightHaLightingOptIn: Boolean = false,
    val reducedMotion: Boolean = false,
    val channelZeroIdentityOverride: String? = null,
    val nfbEveningLgbtqBlockEnabled: Boolean = true,
    val pluto90sCommercialsEnabled: Boolean = true
)
