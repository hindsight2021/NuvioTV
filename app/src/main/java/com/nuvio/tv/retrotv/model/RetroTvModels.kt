package com.nuvio.tv.retrotv.model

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
    HIDDEN_100,
    EASTER_EGG,
    STATIC_SNOW,
    SCRAMBLED,
    VCR_BLUE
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
    val streamUrl: String? = null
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
    val clips: List<RetroClip> = emptyList()
) {
    val formattedNumber: String get() = number.toString().padStart(2, '0')
    val isFakeChannel: Boolean get() = kind != RetroChannelKind.YOUTUBE && kind != RetroChannelKind.HLS_LIVE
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
    val seasonMode: RetroSeasonMode = RetroSeasonMode.AUTO,
    val lastChannelNumber: Int = 4,
    val retroVolume: Float = 0.85f
)
