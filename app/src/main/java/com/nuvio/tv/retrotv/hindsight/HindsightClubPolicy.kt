package com.nuvio.tv.retrotv.hindsight

/**
 * A read-only candidate playlist discovered from Mike's authorized Eclipse Music account.
 */
data class HindsightPlaylistCandidate(
    val id: String,
    val name: String,
    val description: String? = null,
    val trackCount: Int = 0,
    val creator: String? = null
)

/**
 * Truthful connection & ownership status of CH 45 HINDSIGHT AFTER HOURS.
 */
enum class HindsightConnectionState {
    CHECKING,
    READY_IDLE,
    PLAYING_OWNED,
    PLAYING_ELSEWHERE,
    OFFLINE,
    NO_PLAYLISTS
}

/**
 * Immutable UI state for CH 45 HINDSIGHT AFTER HOURS.
 */
data class HindsightClubUiState(
    val connectionState: HindsightConnectionState = HindsightConnectionState.CHECKING,
    val sessionOwned: Boolean = false,
    val statusMessage: String = "Checking Eclipse Music connection...",
    val selectedPlaylistId: String? = null,
    val selectedPlaylistName: String? = null,
    val availablePlaylists: List<HindsightPlaylistCandidate> = emptyList(),
    val nowPlayingTitle: String? = null,
    val nowPlayingArtist: String? = null,
    val nowPlayingArtworkUrl: String? = null,
    val nextUpTitle: String? = null,
    val bpm: Float = 126f,
    val clubPulse: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isLoungeMode: Boolean = false,
    val haLightsOptIn: Boolean = false
)

/**
 * Pure, side-effect-free policy functions governing CH 45 HINDSIGHT AFTER HOURS.
 * Never mutates, deletes, or creates playlists.
 */
object HindsightClubPolicy {

    private val CHRIS_EXCLUSION_MARKERS: List<String> = listOf(
        "chris music",
        "chris only",
        "chris's",
        "chris personal",
        "chris private",
        "chris account",
        "chris playlist",
        "chris mix"
    )

    private val MIKE_INCLUSION_MARKERS: List<String> = listOf(
        "mike",
        "hindsight",
        "shared",
        "boom",
        "club"
    )

    private val DAYPART_KEYWORDS: Map<String, List<String>> = mapOf(
        "pre_drinks" to listOf("pre-drinks", "vocal", "house", "dance", "pop", "hindsight", "club"),
        "divas_remixed" to listOf("diva", "remix", "pop", "dance", "queer", "cher", "madonna", "kylie", "whitney", "club"),
        "hindsight_club_hour" to listOf("hindsight", "boom", "club", "dance", "electro", "house", "remix", "party"),
        "deep_progressive" to listOf("deep", "progressive", "house", "trance", "melodic", "hindsight", "late"),
        "dirty_electro" to listOf("electro", "dirty", "underground", "tech", "club", "hindsight", "boom"),
        "sunday_morning_after" to listOf("chill", "lounge", "downtempo", "sunday", "smooth", "acoustic", "ambient"),
        "default" to listOf("hindsight", "boom", "club", "dance", "house", "electro", "remix")
    )

    /**
     * Keeps Mike's / Hindsight / shared playlists while excluding playlists explicitly
     * belonging to Chris's separate personal music account.
     */
    fun filterMikePlaylists(playlists: List<HindsightPlaylistCandidate>): List<HindsightPlaylistCandidate> {
        return playlists.filter { playlist ->
            val nameLower = playlist.name.lowercase()
            val creatorLower = playlist.creator?.lowercase().orEmpty()
            val isChrisExcluded = CHRIS_EXCLUSION_MARKERS.any { marker ->
                nameLower.contains(marker) || creatorLower.contains(marker)
            }
            if (isChrisExcluded) {
                MIKE_INCLUSION_MARKERS.any { marker ->
                    nameLower.contains(marker) || creatorLower.contains(marker)
                }
            } else {
                true
            }
        }
    }

    /**
     * Deterministically selects the best read-only existing playlist for the active Atlantic-time
     * daypart without ever mutating or creating playlists.
     */
    fun selectBestPlaylistForDaypart(
        playlists: List<HindsightPlaylistCandidate>,
        preferredGenres: List<String>,
        daypartId: String
    ): HindsightPlaylistCandidate? {
        val eligible = filterMikePlaylists(playlists).filter { it.trackCount > 0 }
        if (eligible.isEmpty()) return null

        val daypartKeywords = DAYPART_KEYWORDS[daypartId] ?: DAYPART_KEYWORDS.getValue("default")
        val normalizedGenres = preferredGenres.map { it.lowercase() }

        return eligible.map { playlist ->
            val haystack = buildString {
                append(playlist.name.lowercase())
                append(' ')
                append(playlist.description?.lowercase().orEmpty())
                append(' ')
                append(playlist.creator?.lowercase().orEmpty())
            }
            var score = 0
            for (keyword in daypartKeywords) {
                if (haystack.contains(keyword)) score += 10
            }
            for (genre in normalizedGenres) {
                if (genre.isNotBlank() && haystack.contains(genre)) score += 5
            }
            score += playlist.trackCount.coerceAtMost(50) / 10
            playlist to score
        }.sortedWith(
            compareByDescending<Pair<HindsightPlaylistCandidate, Int>> { it.second }
                .thenByDescending { it.first.trackCount }
                .thenBy { it.first.id }
        ).firstOrNull()?.first
    }

    /**
     * Prevents hijacking unrelated active Eclipse playback unless the viewer explicitly invokes
     * "Enter Club". Autoplay is strictly opt-in and never overrides external playback.
     */
    fun canStartPlayback(
        isCurrentlyPlayingExternal: Boolean,
        sessionOwned: Boolean,
        explicitUserAction: Boolean,
        autoplayOptIn: Boolean
    ): Boolean {
        if (explicitUserAction) return true
        if (isCurrentlyPlayingExternal && !sessionOwned) return false
        return autoplayOptIn && !isCurrentlyPlayingExternal
    }

    /**
     * Releases/stops Eclipse playback on channel leave ONLY when this Hindsight session owns it.
     */
    fun shouldStopOnChannelLeave(
        sessionOwned: Boolean,
        keepPlayingPolicy: Boolean = false
    ): Boolean = sessionOwned && !keepPlayingPolicy
}
