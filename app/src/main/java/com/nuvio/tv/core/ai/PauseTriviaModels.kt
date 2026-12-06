package com.nuvio.tv.core.ai

import com.nuvio.tv.domain.model.MetaCastMember

/**
 * Categories used to classify a pause-screen trivia card.
 */
enum class TriviaCategory(val label: String) {
    DID_YOU_KNOW("Did You Know?"),
    FUN_FACT("Fun Fact"),
    HILARIOUS("Hilarious"),
    ACTOR_SPOTLIGHT("Actor Spotlight"),
    SERIOUSLY_GOOD("Seriously Good")
}

/**
 * A single trivia card shown during the paused slideshow experience.
 */
data class PauseTriviaFact(
    val category: TriviaCategory,
    val headline: String,
    val body: String,
    val subjectName: String? = null,
    val avatarUrl: String? = null
)

/**
 * A single widescreen slide displayed in the pause slideshow.
 * [model] can be a remote image URL [String] or a local cached [java.io.File].
 */
data class PauseSlideImage(
    val id: String,
    val model: Any,
    val isAiGenerated: Boolean = false,
    val caption: String? = null
)

/**
 * Metadata payload describing the paused movie or episode.
 */
data class PauseTriviaRequest(
    val contentKey: String,
    val title: String,
    val episodeTitle: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val year: String? = null,
    val contentType: String? = null,
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<MetaCastMember> = emptyList(),
    val backdropUrls: List<String> = emptyList()
)

/**
 * Combined trivia deck and widescreen slide gallery for a paused playback session.
 */
data class PauseTriviaDeck(
    val contentKey: String,
    val facts: List<PauseTriviaFact>,
    val slides: List<PauseSlideImage>,
    val isAiTrivia: Boolean = false,
    val isGeneratingArt: Boolean = false
)
