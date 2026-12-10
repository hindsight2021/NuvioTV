package com.nuvio.tv.ui.screens.search

import com.nuvio.tv.core.tmdb.ChristmasMovieSort

sealed interface SearchEvent {
    data class QueryChanged(val query: String) : SearchEvent
    data object SubmitSearch : SearchEvent
    /** Moving from the text input to the results confirms the current search (see #2928 review). */
    data object RememberSearchFromTextInput : SearchEvent
    data object ClearRecentSearches : SearchEvent
    data class RemoveRecentSearch(val query: String) : SearchEvent

    data class LoadMoreCatalog(
        val catalogId: String,
        val addonId: String,
        val type: String
    ) : SearchEvent

    data class SelectDiscoverType(val type: String) : SearchEvent
    data class SelectDiscoverCatalog(val catalogKey: String) : SearchEvent
    data class SelectDiscoverGenre(val genre: String?) : SearchEvent
    data class SelectDiscoverChristmasSort(val sort: ChristmasMovieSort) : SearchEvent
    data object LoadNextDiscoverResults : SearchEvent

    data object Retry : SearchEvent

    data class QueryAi(val prompt: String) : SearchEvent
    data object ClearAiChat : SearchEvent
    data object SpeakAiResponse : SearchEvent
    data object StopAiTts : SearchEvent
}
