package com.nuvio.tv.ui.screens.home

import androidx.compose.runtime.Immutable
import com.nuvio.tv.core.poster.PosterProvider
import com.nuvio.tv.core.tracking.TrackingMembershipRemovalConfirmation
import com.nuvio.tv.data.local.StartupAuthNotice
import com.nuvio.tv.domain.model.AnimatedBackdropMode
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContinueWatchingCardStyle
import com.nuvio.tv.domain.model.NextUpRowPosition
import com.nuvio.tv.domain.model.Collection
import com.nuvio.tv.domain.model.FocusedPosterTrailerPlaybackTarget
import com.nuvio.tv.domain.model.HomeImdbRatingsVisibility
import com.nuvio.tv.domain.model.HomeLayout
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.LibraryListTab
import com.nuvio.tv.domain.model.LibrarySourceMode
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.WatchProgress

enum class HomeTab {
    TV_SHOWS,
    MOVIES
}

@Immutable
data class HomeUiState(
    val catalogRows: List<CatalogRow> = emptyList(),
    val continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
    val upcomingItems: List<ContinueWatchingItem> = emptyList(),
    val separateNextUpRow: Boolean = false,
    val nextUpRowPosition: NextUpRowPosition = NextUpRowPosition.BELOW_CONTINUE_WATCHING,
    val isLoading: Boolean = true,
    val layoutPreferencesReady: Boolean = false,
    val error: String? = null,
    val selectedItemId: String? = null,
    val installedAddonsCount: Int = 0,
    val homeLayout: HomeLayout = HomeLayout.MODERN,
    val separateMoviesTvEnabled: Boolean = false,
    val selectedHomeTab: HomeTab = HomeTab.TV_SHOWS,
    val modernLandscapePostersEnabled: Boolean = false,
    val modernHeroFullScreenBackdropEnabled: Boolean = false,
    val heroInLandscapeEnabled: Boolean = false,
    val heroPrioritizeNewEpisodes: Boolean = true,
    val animatedBackgroundMode: AnimatedBackdropMode = AnimatedBackdropMode.KEN_BURNS,
    val homeImdbRatingsVisibility: HomeImdbRatingsVisibility = HomeImdbRatingsVisibility.SHOW_ALL,
    val posterProvider: PosterProvider = PosterProvider.POSTERS_PLUS,
    val postersPlusTextless: Boolean = false,
    val customPosterPattern: String = "",
    val rpdbApiKey: String = "",
    val heroItems: List<MetaPreview> = emptyList(),
    val trendingHeroItems: List<MetaPreview> = emptyList(),
    val heroCatalogKeys: List<String> = emptyList(),
    val heroSectionEnabled: Boolean = true,
    val modernHomePresentation: ModernHomePresentationState = ModernHomePresentationState(),
    val posterLabelsEnabled: Boolean = true,
    val catalogAddonNameEnabled: Boolean = true,
    val catalogTypeSuffixEnabled: Boolean = true,
    val classicFocusGradientEnabled: Boolean = false,
    val focusedPosterBackdropExpandEnabled: Boolean = false,
    val focusedPosterBackdropExpandDelaySeconds: Int = 3,
    val focusedPosterBackdropTrailerEnabled: Boolean = false,
    val focusedPosterBackdropTrailerMuted: Boolean = true,
    val focusedPosterBackdropTrailerPlaybackTarget: FocusedPosterTrailerPlaybackTarget =
        FocusedPosterTrailerPlaybackTarget.HERO_MEDIA,
    val posterCardWidthDp: Int = 126,
    val posterCardHeightDp: Int = 189,
    val posterCardCornerRadiusDp: Int = 12,
    val librarySourceMode: LibrarySourceMode = LibrarySourceMode.LOCAL,
    val libraryListTabs: List<LibraryListTab> = emptyList(),
    val posterLibraryMembership: Map<String, Boolean> = emptyMap(),
    val movieWatchedStatus: Map<String, Boolean> = emptyMap(),
    val posterLibraryPending: Set<String> = emptySet(),
    val movieWatchedPending: Set<String> = emptySet(),
    val showPosterListPicker: Boolean = false,
    val posterListPickerTitle: String? = null,
    val posterListPickerContentType: String? = null,
    val posterListPickerMembership: Map<String, Boolean> = emptyMap(),
    val posterListPickerPending: Boolean = false,
    val posterListPickerError: String? = null,
    val posterListPickerRemovalConfirmations: List<TrackingMembershipRemovalConfirmation> = emptyList(),
    val gridItems: List<GridItem> = emptyList(),
    val hideUnreleasedContent: Boolean = false,
    val showFullReleaseDate: Boolean = true,
    val blurUnwatchedEpisodes: Boolean = false,
    val useEpisodeThumbnailsInCw: Boolean = true,
    val continueWatchingEnabled: Boolean = true,
    val continueWatchingCardStyle: ContinueWatchingCardStyle = ContinueWatchingCardStyle.CARD,
    val heroEnrichmentEnabled: Boolean = false,
    val startupAuthNotice: StartupAuthNotice? = null,
    val homeRows: List<HomeRow> = emptyList()
)

@Immutable
sealed class ContinueWatchingItem {
    @Immutable
    data class InProgress(
        val progress: WatchProgress,
        val episodeDescription: String? = null,
        val episodeThumbnail: String? = null,
        val episodeImdbRating: Float? = null,
        val episodeTmdbRating: Float? = null,
        val genres: List<String> = emptyList(),
        val releaseInfo: String? = null,
        val contentLanguage: String? = null
    ) : ContinueWatchingItem()

    @Immutable
    data class NextUp(val info: NextUpInfo) : ContinueWatchingItem()
}

fun ContinueWatchingItem.contentId(): String = when (this) {
    is ContinueWatchingItem.InProgress -> progress.contentId
    is ContinueWatchingItem.NextUp -> info.contentId
}

fun ContinueWatchingItem.contentType(): String = when (this) {
    is ContinueWatchingItem.InProgress -> progress.contentType
    is ContinueWatchingItem.NextUp -> info.contentType
}

fun ContinueWatchingItem.title(): String = when (this) {
    is ContinueWatchingItem.InProgress -> progress.name
    is ContinueWatchingItem.NextUp -> info.name
}

fun ContinueWatchingItem.season(): Int? = when (this) {
    is ContinueWatchingItem.InProgress -> progress.season
    is ContinueWatchingItem.NextUp -> info.season
}

fun ContinueWatchingItem.episode(): Int? = when (this) {
    is ContinueWatchingItem.InProgress -> progress.episode
    is ContinueWatchingItem.NextUp -> info.episode
}

fun ContinueWatchingItem.videoId(): String = when (this) {
    is ContinueWatchingItem.InProgress -> progress.videoId
    is ContinueWatchingItem.NextUp -> info.videoId
}

fun ContinueWatchingItem.thumbnail(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> episodeThumbnail ?: progress.poster
    is ContinueWatchingItem.NextUp -> info.thumbnail ?: info.poster
}

fun ContinueWatchingItem.addonBaseUrl(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> progress.addonBaseUrl
    is ContinueWatchingItem.NextUp -> null
}

fun ContinueWatchingItem.episodeTitle(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> progress.episodeTitle ?: progress.name
    is ContinueWatchingItem.NextUp -> info.episodeTitle ?: "${info.name} S${info.season}E${info.episode}"
}

fun ContinueWatchingItem.isSeries(): Boolean {
    val type = contentType()
    return type.equals("series", ignoreCase = true) ||
        type.equals("tv", ignoreCase = true) ||
        type.equals("anime", ignoreCase = true)
}

val HomeUiState.displayedContinueWatchingItems: List<ContinueWatchingItem>
    get() {
        if (!separateMoviesTvEnabled) return continueWatchingItems
        return when (selectedHomeTab) {
            HomeTab.TV_SHOWS -> continueWatchingItems.filter { it.isSeries() }
            HomeTab.MOVIES -> continueWatchingItems.filter { !it.isSeries() }
        }
    }

val HomeUiState.displayedUpcomingItems: List<ContinueWatchingItem>
    get() {
        if (!separateMoviesTvEnabled) return upcomingItems
        return when (selectedHomeTab) {
            HomeTab.TV_SHOWS -> upcomingItems.filter { it.isSeries() }
            HomeTab.MOVIES -> emptyList()
        }
    }

val HomeUiState.prioritizedHeroItems: List<MetaPreview>
    get() {
        if (!heroPrioritizeNewEpisodes) return heroItems

        val newEpisodeItems = displayedContinueWatchingItems.mapNotNull { cwItem ->
            when (cwItem) {
                is ContinueWatchingItem.NextUp -> {
                    val badge = when {
                        cwItem.info.isNewSeasonRelease || (cwItem.info.seedSeason != null && cwItem.info.season > 1 && cwItem.info.episode == 1) -> "SEASON PREMIERE"
                        cwItem.info.episodeTitle?.contains("finale", ignoreCase = true) == true ||
                            cwItem.info.episodeDescription?.contains("finale", ignoreCase = true) == true -> "SEASON FINALE"
                        cwItem.info.isReleaseAlert || cwItem.info.hasAired -> "NEW EPISODE"
                        else -> null
                    }
                    if (badge != null) {
                        MetaPreview(
                            id = cwItem.info.contentId,
                            type = if (cwItem.isSeries()) ContentType.SERIES else ContentType.MOVIE,
                            name = cwItem.info.name,
                            poster = cwItem.info.poster,
                            posterShape = PosterShape.POSTER,
                            background = cwItem.info.backdrop,
                            logo = cwItem.info.logo,
                            description = cwItem.info.episodeDescription ?: cwItem.info.episodeTitle,
                            releaseInfo = cwItem.info.releaseInfo,
                            imdbRating = cwItem.info.imdbRating,
                            genres = cwItem.info.genres,
                            badgeText = badge
                        )
                    } else null
                }
                else -> null
            }
        }

        if (newEpisodeItems.isEmpty()) return heroItems

        val newEpisodeIds = newEpisodeItems.map { it.id }.toSet()
        val remainingHero = heroItems.filterNot { it.id in newEpisodeIds }
        return newEpisodeItems + remainingHero
    }

val HomeUiState.landscapeHeroItems: List<MetaPreview>
    get() {
        val continueWatchingIds = displayedContinueWatchingItems.map { it.contentId() }.toSet()
        val continueWatchingTitles = displayedContinueWatchingItems
            .mapNotNull { it.title().takeIf { t -> t.isNotBlank() } }
            .map { normalizeHeroTitle(it) }
            .filter { it.length >= 3 }
            .toSet()

        val candidates = if (trendingHeroItems.isNotEmpty()) trendingHeroItems else heroItems
        val filtered = candidates.filterNot { heroItem ->
            heroItem.id in continueWatchingIds ||
                (heroItem.imdbId?.takeIf { it.isNotBlank() }?.let { it in continueWatchingIds } == true) ||
                (normalizeHeroTitle(heroItem.name).takeIf { it.length >= 3 } in continueWatchingTitles)
        }
        return if (filtered.isNotEmpty()) filtered else candidates
    }

private val HERO_TITLE_NON_ALNUM_REGEX = Regex("[^a-z0-9]")

private fun normalizeHeroTitle(title: String): String {
    return title.lowercase(java.util.Locale.ROOT).replace(HERO_TITLE_NON_ALNUM_REGEX, "")
}

@Immutable
data class NextUpInfo(
    val contentId: String,
    val contentType: String,
    val name: String,
    val poster: String?,
    val backdrop: String?,
    val logo: String?,
    val videoId: String,
    val season: Int,
    val episode: Int,
    val episodeTitle: String?,
    val episodeDescription: String? = null,
    val thumbnail: String?,
    val released: String? = null,
    val hasAired: Boolean = true,
    val airDateLabel: String? = null,
    val lastWatched: Long,
    val imdbRating: Float? = null,
    val tmdbRating: Float? = null,
    val genres: List<String> = emptyList(),
    val releaseInfo: String? = null,
    val sortTimestamp: Long,
    val releaseTimestamp: Long? = null,
    val isReleaseAlert: Boolean = false,
    val isNewSeasonRelease: Boolean = false,
    val seedSeason: Int? = null,
    val seedEpisode: Int? = null,
    val contentLanguage: String? = null,
    val watchedEpisodeCount: Int = 2,
    val isInLibrary: Boolean = false
)

@Immutable
sealed class HomeRow {
    @Immutable
    data class Catalog(val row: CatalogRow) : HomeRow()

    @Immutable
    data class CollectionRow(val collection: Collection) : HomeRow()

    /**
     * Placeholder for a catalog row whose data hasn't been fetched yet.
     * Rendered as a shimmer/skeleton row until the user scrolls near it
     * and the actual catalog data is loaded on demand.
     */
    @Immutable
    data class PlaceholderCatalog(
        val catalogKey: String,
        val stableCatalogKey: String,
        val addonId: String,
        val addonName: String,
        val addonBaseUrl: String,
        val catalogId: String,
        val catalogName: String,
        val apiType: String,
        val displayTitle: String
    ) : HomeRow()
}

@Immutable
sealed class GridItem {
    @Immutable
    data class Hero(val items: List<MetaPreview>) : GridItem()
    @Immutable
    data class SectionDivider(
        val catalogName: String,
        val catalogId: String,
        val addonBaseUrl: String,
        val addonId: String,
        val type: String
    ) : GridItem()
    @Immutable
    data class Content(
        val item: MetaPreview,
        val addonBaseUrl: String,
        val catalogId: String,
        val catalogName: String,
        /** Row this card belongs to, so the grid can report which row holds focus. */
        val addonId: String = ""
    ) : GridItem()
    @Immutable
    data class SeeAll(
        val catalogId: String,
        val addonId: String,
        val addonBaseUrl: String,
        val type: String
    ) : GridItem()
    @Immutable
    data class CollectionHeader(
        val collectionId: String,
        val title: String
    ) : GridItem()
    @Immutable
    data class CollectionFolder(
        val collectionId: String,
        val collectionTitle: String,
        val focusGlowEnabled: Boolean,
        val folder: com.nuvio.tv.domain.model.CollectionFolder
    ) : GridItem()
}

sealed class HomeEvent {
    data class OnItemClick(val itemId: String, val itemType: String) : HomeEvent()
    data class SelectHomeTab(val tab: HomeTab) : HomeEvent()
    data class OnLoadMoreCatalog(val catalogId: String, val addonId: String, val type: String) : HomeEvent()
    data class OnDeleteAllProgress(val contentId: String) : HomeEvent()
    data class OnRemoveContinueWatching(
        val contentId: String,
        val season: Int? = null,
        val episode: Int? = null,
        val isNextUp: Boolean = false
    ) : HomeEvent()
    data object OnRetry : HomeEvent()
}

fun homeItemStatusKey(itemId: String, itemType: String): String {
    return "${itemType.lowercase()}|$itemId"
}
