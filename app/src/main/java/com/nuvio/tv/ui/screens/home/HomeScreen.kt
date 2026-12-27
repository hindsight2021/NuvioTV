package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Divider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.domain.model.HomeLayout
import com.nuvio.tv.domain.model.LibraryListTab
import com.nuvio.tv.domain.model.localizedTitle
import com.nuvio.tv.domain.model.LibrarySourceMode
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.ErrorState
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.LocalStartupLoadingState
import com.nuvio.tv.ui.components.LocalStartupSplashEnabled
import com.nuvio.tv.ui.components.shouldShowHomeStartupLoader
import com.nuvio.tv.ui.components.HomeClockWithDate
import com.nuvio.tv.ui.components.HomeTopTabRow
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.watchlist.TraktSimklWatchlistDialog
import com.nuvio.tv.ui.components.playlist.QueueSubmenuDialog
import androidx.compose.foundation.layout.heightIn
import com.nuvio.tv.ui.components.PosterCardDefaults
import com.nuvio.tv.ui.components.PosterCardStyle
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.core.tracking.LOCAL_LIBRARY_LIST_KEY
import com.nuvio.tv.core.tracking.supportsMembershipFor
import com.nuvio.tv.data.local.StartupAuthNotice
import com.nuvio.tv.ui.components.posteroptions.TrackingRemovalConfirmationDialog
import com.nuvio.tv.ui.components.ThematicChannelDialog
import com.nuvio.tv.ui.components.ChicReviewDialog
import okhttp3.OkHttpClient
import com.nuvio.tv.core.ai.AiManager
import com.nuvio.tv.core.ai.AiTtsPlayer
import com.nuvio.tv.core.ai.ChicCriticReviewService
import com.nuvio.tv.core.ai.ThematicChannelGenerator
import com.nuvio.tv.core.playlist.PlaylistManager
import com.nuvio.tv.core.playlist.PlaylistItem
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class HomePosterOptionsTarget(
    val item: MetaPreview,
    val addonBaseUrl: String
)

private const val HOME_STABLE_GATE_TIMEOUT_MS = 5_000L

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onNavigateToDetail: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit = { item ->
        onNavigateToDetail(
            when (item) {
                is ContinueWatchingItem.InProgress -> item.progress.contentId
                is ContinueWatchingItem.NextUp -> item.info.contentId
            },
            when (item) {
                is ContinueWatchingItem.InProgress -> item.progress.contentType
                is ContinueWatchingItem.NextUp -> item.info.contentType
            },
            item.addonBaseUrl().orEmpty()
        )
    },
    onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit = onContinueWatchingClick,
    onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit = onContinueWatchingClick,
    onNavigateToCatalogSeeAll: (String, String, String) -> Unit = { _, _, _ -> },
    onNavigateToFolderDetail: (String, String) -> Unit = { _, _ -> },
    onPlaySeriesEpisode: ((id: String, type: String, addonBaseUrl: String?, season: Int, episode: Int) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Home was the only major screen without a lifecycle observer, so nothing ever told it to
    // look at its catalogs again.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // A release changes with time even when watch progress does not.
            while (true) {
                viewModel.refreshContinueWatchingForClock()
                kotlinx.coroutines.delay(60_000L)
            }
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshHomeCatalogsIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val modernPresentation by viewModel.modernHomePresentation.collectAsStateWithLifecycle()
    val initialCwResolved by viewModel.initialCwResolved.collectAsStateWithLifecycle()
    val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
    val effectiveAutoplayEnabled by viewModel.effectiveAutoplayEnabled.collectAsStateWithLifecycle(
        initialValue = false
    )
    val hasCatalogContent = uiState.catalogRows.any { it.items.isNotEmpty() }
    val hasCollectionContent = uiState.homeRows.any { it is HomeRow.CollectionRow }
    val hasHeroContent = uiState.heroItems.isNotEmpty()
    val modernPresentationReady =
        uiState.homeLayout != HomeLayout.MODERN ||
            modernPresentation.rows.list.isNotEmpty() ||
            (uiState.heroSectionEnabled && hasHeroContent && !hasCatalogContent && !hasCollectionContent)
    var showHomeContentWithAnimation by rememberSaveable { mutableStateOf(false) }
    var hasShownInitialHomeContent by rememberSaveable { mutableStateOf(false) }
    // Once we've shown stable home content, never go back to loading gate.
    var homeStableGateReleased by rememberSaveable { mutableStateOf(false) }
    // Track that catalog loading has started at least once (isLoading went true→false).
    var catalogLoadingStarted by rememberSaveable { mutableStateOf(false) }
    var posterOptionsTarget by remember { mutableStateOf<HomePosterOptionsTarget?>(null) }
    var posterQueueTarget by remember { mutableStateOf<MetaPreview?>(null) }

    LaunchedEffect(uiState.homeLayout) {
        if (uiState.homeLayout != HomeLayout.MODERN) {
            HeroBackdropState.update(null)
        }
    }

    // Notify ViewModel of locale changes after activity recreation
    LaunchedEffect(Unit) {
        viewModel.notifyLocaleChanged()
    }

    val movieWatchedStatus = uiState.movieWatchedStatus
    // Use a stable lambda whose identity NEVER changes. The lambda captures
    // movieWatchedStatus via rememberUpdatedState so it always reads the latest
    // value without forcing downstream recomposition from lambda identity change.
    val latestMovieWatchedStatus = androidx.compose.runtime.rememberUpdatedState(movieWatchedStatus)
    val isCatalogItemWatched: (MetaPreview) -> Boolean = remember {
        { item: MetaPreview -> latestMovieWatchedStatus.value[homeItemStatusKey(item.id, item.apiType)] == true }
    }
    val onCatalogItemLongPress: (MetaPreview, String) -> Unit = remember {
        { item, addonBaseUrl ->
            posterOptionsTarget = HomePosterOptionsTarget(item, addonBaseUrl)
            viewModel.refreshPosterLibraryStatus(item)
        }
    }

    val onNavigateToDetailStable = remember(onNavigateToDetail) { onNavigateToDetail }
    val onContinueWatchingClickStable = remember(onContinueWatchingClick) { onContinueWatchingClick }
    val onContinueWatchingStartFromBeginningStable = remember(onContinueWatchingStartFromBeginning) { onContinueWatchingStartFromBeginning }
    val onContinueWatchingPlayManuallyStable = remember(onContinueWatchingPlayManually) { onContinueWatchingPlayManually }
    val onNavigateToCatalogSeeAllStable = remember(onNavigateToCatalogSeeAll) { onNavigateToCatalogSeeAll }
    val onNavigateToFolderDetailStable = remember(onNavigateToFolderDetail) { onNavigateToFolderDetail }
    val onRemoveContinueWatchingStable = remember(viewModel) {
        { contentId: String, season: Int?, episode: Int?, isNextUp: Boolean ->
            viewModel.onEvent(HomeEvent.OnRemoveContinueWatching(contentId, season, episode, isNextUp))
        }
    }
    val onDeleteAllProgressStable = remember(viewModel) {
        { contentId: String ->
            viewModel.onEvent(HomeEvent.OnDeleteAllProgress(contentId))
        }
    }

    val context = LocalContext.current
    val homeCoroutineScope = rememberCoroutineScope()
    val chicCriticReviewService by remember {
        lazy(LazyThreadSafetyMode.NONE) {
            com.nuvio.tv.core.ai.ChicCriticReviewService(
                com.nuvio.tv.core.ai.AiManager(okhttp3.OkHttpClient())
            )
        }
    }
    var showChicReviewDialog by remember { mutableStateOf(false) }
    var chicReview by remember { mutableStateOf<com.nuvio.tv.core.ai.ChicCriticReview?>(null) }
    var isChicReviewLoading by remember { mutableStateOf(false) }
    var chicReviewError by remember { mutableStateOf<String?>(null) }
    var chicReviewTargetTitle by remember { mutableStateOf("") }
    var showThematicChannelDialog by remember { mutableStateOf(false) }

    val openChicReview: (String, String?, List<String>?, String?, Boolean, String?, Int?, Int?) -> Unit = { rTitle, rOverview, rGenre, rYear, isEp, epTitle, sNum, epNum ->
        chicReviewTargetTitle = if (isEp) "$rTitle: ${epTitle ?: "Episode $epNum"}" else rTitle
        showChicReviewDialog = true
        isChicReviewLoading = true
        chicReviewError = null
        chicReview = null
        homeCoroutineScope.launch {
            val res = chicCriticReviewService.generateReview(
                context = context,
                title = rTitle,
                overview = rOverview,
                genre = rGenre,
                year = rYear,
                isEpisode = isEp,
                episodeTitle = epTitle,
                seasonNumber = sNum,
                episodeNumber = epNum
            )
            isChicReviewLoading = false
            res.fold(
                onSuccess = { chicReview = it },
                onFailure = { chicReviewError = it.message ?: "Failed to generate chic review" }
            )
        }
    }
    val onCwPlayNext = remember(context) {
        { item: ContinueWatchingItem ->
            val playlistItem = PlaylistItem(
                contentId = item.contentId(),
                videoId = item.videoId(),
                title = item.episodeTitle() ?: item.title(),
                seriesTitle = if (item.isSeries()) item.title() else null,
                season = item.season(),
                episode = item.episode(),
                thumbnail = item.thumbnail(),
                mediaType = item.contentType()
            )
            PlaylistManager.playNext(playlistItem)
            Toast.makeText(context, "Added to Play Next", Toast.LENGTH_SHORT).show()
        }
    }
    val onCwAddToQueue = remember(context) {
        { item: ContinueWatchingItem ->
            val playlistItem = PlaylistItem(
                contentId = item.contentId(),
                videoId = item.videoId(),
                title = item.episodeTitle() ?: item.title(),
                seriesTitle = if (item.isSeries()) item.title() else null,
                season = item.season(),
                episode = item.episode(),
                thumbnail = item.thumbnail(),
                mediaType = item.contentType()
            )
            PlaylistManager.addToQueue(playlistItem)
            Toast.makeText(context, "Added to Playlist Queue", Toast.LENGTH_SHORT).show()
        }
    }
    val onCwPlayRandomEpisode = remember(viewModel, onPlaySeriesEpisode, onNavigateToDetailStable) {
        { item: ContinueWatchingItem ->
            viewModel.playRandomEpisode(
                contentId = item.contentId(),
                contentType = item.contentType(),
                title = item.title(),
                addonBaseUrl = item.addonBaseUrl()
            ) { id, type, addon, season, episode ->
                if (onPlaySeriesEpisode != null) {
                    onPlaySeriesEpisode(id, type, addon.orEmpty(), season, episode)
                } else {
                    onNavigateToDetailStable(id, type, addon.orEmpty())
                }
            }
        }
    }
    val onCwStartChannelShuffle = remember(viewModel, onPlaySeriesEpisode, onNavigateToDetailStable) {
        { item: ContinueWatchingItem ->
            viewModel.startChannel(
                contentId = item.contentId(),
                contentType = item.contentType(),
                title = item.title(),
                addonBaseUrl = item.addonBaseUrl(),
                shuffle = true
            ) { id, type, addon, season, episode ->
                if (onPlaySeriesEpisode != null) {
                    onPlaySeriesEpisode(id, type, addon.orEmpty(), season, episode)
                } else {
                    onNavigateToDetailStable(id, type, addon.orEmpty())
                }
            }
        }
    }
    val onCwStartChannelOrder = remember(viewModel, onPlaySeriesEpisode, onNavigateToDetailStable) {
        { item: ContinueWatchingItem ->
            viewModel.startChannel(
                contentId = item.contentId(),
                contentType = item.contentType(),
                title = item.title(),
                addonBaseUrl = item.addonBaseUrl(),
                shuffle = false
            ) { id, type, addon, season, episode ->
                if (onPlaySeriesEpisode != null) {
                    onPlaySeriesEpisode(id, type, addon.orEmpty(), season, episode)
                } else {
                    onNavigateToDetailStable(id, type, addon.orEmpty())
                }
            }
        }
    }
    val onCwChicReview = remember(context) {
        { item: ContinueWatchingItem ->
            val title = when (item) {
                is ContinueWatchingItem.InProgress -> item.progress.name
                is ContinueWatchingItem.NextUp -> item.info.name
            }
            val isEp = item.isSeries()
            val epTitle = item.episodeTitle()
            val sNum = item.season()
            val epNum = item.episode()
            openChicReview(
                title,
                null,
                null,
                null,
                isEp,
                epTitle,
                sNum,
                epNum
            )
        }
    }
    val onCwStartThematicChannel = remember {
        { _: ContinueWatchingItem ->
            showThematicChannelDialog = true
        }
    }

    val hasCachedCw = uiState.continueWatchingItems.isNotEmpty() || uiState.upcomingItems.isNotEmpty()

    LaunchedEffect(
        uiState.isLoading,
        hasCatalogContent,
        hasCollectionContent,
        hasHeroContent,
        hasCachedCw,
        initialCwResolved,
        modernPresentationReady
    ) {
        // Track that addons are known (even if isLoading flipped too fast to catch).
        if (uiState.installedAddonsCount > 0) {
            catalogLoadingStarted = true
        }
        // Wait until catalog loading has completed with content AND the CW
        // pipeline has completed its first emission, OR release immediately if CW is cached.
        if (!homeStableGateReleased) {
            if ((hasCachedCw && modernPresentationReady) ||
                (catalogLoadingStarted &&
                    !uiState.isLoading &&
                    initialCwResolved &&
                    modernPresentationReady &&
                    (hasCatalogContent || uiState.installedAddonsCount == 0))
            ) {
                Log.d("HomeGate", "RELEASE: cachedCw=$hasCachedCw catalogs=$hasCatalogContent cwResolved=$initialCwResolved cwItems=${uiState.continueWatchingItems.size} addons=${uiState.installedAddonsCount}")
                homeStableGateReleased = true
            }
        }
    }

    LaunchedEffect(Unit) {
        // Safety timeout — if catalogs and CW haven't loaded within this
        // window, show whatever is available.  Covers edge cases like
        // clean cache (addons loading from remote sync) and users with
        // no addons at all.
        delay(HOME_STABLE_GATE_TIMEOUT_MS)
        if (!homeStableGateReleased) {
            Log.d("HomeGate", "RELEASE timeout: isLoading=${uiState.isLoading} cwResolved=$initialCwResolved catalogs=$hasCatalogContent cwItems=${uiState.continueWatchingItems.size}")
            homeStableGateReleased = true
        }
    }

    val posterCardStyle = remember(
        uiState.posterCardWidthDp,
        uiState.posterCardCornerRadiusDp
    ) {
        val computedHeightDp = (uiState.posterCardWidthDp * 1.5f).roundToInt()
        PosterCardStyle(
            width = uiState.posterCardWidthDp.dp,
            height = computedHeightDp.dp,
            cornerRadius = uiState.posterCardCornerRadiusDp.dp,
            focusedBorderWidth = PosterCardDefaults.Style.focusedBorderWidth,
            focusedScale = PosterCardDefaults.Style.focusedScale
        )
    }

    val noAddonsError = stringResource(R.string.home_error_no_addons)
    val noCatalogAddonsError = stringResource(R.string.home_error_no_catalog_addons)
    val hasAnyContent = uiState.catalogRows.isNotEmpty() ||
        (uiState.continueWatchingEnabled && (uiState.continueWatchingItems.isNotEmpty() || uiState.upcomingItems.isNotEmpty())) ||
        uiState.heroItems.isNotEmpty() ||
        hasCollectionContent
    val showStartupLoader = when {
        !uiState.layoutPreferencesReady -> true
        uiState.isLoading && !hasAnyContent -> true
        uiState.error == noAddonsError && uiState.catalogRows.isEmpty() -> !homeStableGateReleased
        uiState.error == noCatalogAddonsError && uiState.catalogRows.isEmpty() && !hasCollectionContent && !hasHeroContent -> !homeStableGateReleased
        uiState.error != null && uiState.catalogRows.isEmpty() -> false
        !uiState.isLoading && !hasAnyContent -> !homeStableGateReleased
        hasAnyContent && homeStableGateReleased -> !modernPresentationReady
        else -> !homeStableGateReleased || !modernPresentationReady || !showHomeContentWithAnimation
    }

    // Reports the home screen as fully drawn once it leaves the loading state so startup timing is measurable and post-launch work can be deferred.
    ReportDrawnWhen { !showStartupLoader }

    val startupLoadingState = LocalStartupLoadingState.current
    val showHomeLoader = shouldShowHomeStartupLoader(
        loading = showStartupLoader,
        sharedSplashEnabled = LocalStartupSplashEnabled.current,
        startupComplete = startupLoadingState?.complete != false
    )
    LaunchedEffect(showStartupLoader, startupLoadingState) {
        if (!showStartupLoader) {
            startupLoadingState?.complete = true
        }
    }

    val topTabRowFocusRequester = remember { FocusRequester() }
    val heroFocusRequester = remember { FocusRequester() }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        when {
            !uiState.layoutPreferencesReady -> {
                Unit
            }

            uiState.isLoading && !hasAnyContent -> {
                Unit
            }

            uiState.error == noAddonsError && uiState.catalogRows.isEmpty() -> {
                if (!homeStableGateReleased) {
                    Unit
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.home_no_addons),
                            style = MaterialTheme.typography.bodyLarge,
                            color = NuvioTheme.colors.TextSecondary
                        )
                    }
                }
            }

            uiState.error == noCatalogAddonsError && uiState.catalogRows.isEmpty() && !hasCollectionContent && !hasHeroContent -> {
                if (!homeStableGateReleased) {
                    Unit
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.home_no_catalog_addons),
                            style = MaterialTheme.typography.bodyLarge,
                            color = NuvioTheme.colors.TextSecondary
                        )
                    }
                }
            }

            uiState.error != null && uiState.catalogRows.isEmpty() -> {
                ErrorState(
                    message = uiState.error ?: stringResource(R.string.error_generic),
                    onRetry = { viewModel.onEvent(HomeEvent.OnRetry) }
                )
            }

            !uiState.isLoading && !hasAnyContent -> {
                // Don't show "no catalogs" until the stable gate has released —
                // addons may still be loading from remote after a cache clear.
                if (!homeStableGateReleased) {
                    Unit
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.web_no_catalogs),
                            style = MaterialTheme.typography.bodyLarge,
                            color = NuvioTheme.colors.TextSecondary
                        )
                    }
                }
            }

            else -> {
                // On first launch, wait for stable content before revealing home.
                // Once released, never go back to loading (homeStableGateReleased is rememberSaveable).
                if (!homeStableGateReleased) {
                    Unit
                } else if (!modernPresentationReady) {
                    Unit
                } else {
                    // Flip showHomeContentWithAnimation on the next frame so
                    // AnimatedVisibility can run its enter transition.
                    LaunchedEffect(Unit) {
                        if (!showHomeContentWithAnimation) {
                            kotlinx.coroutines.yield()
                            showHomeContentWithAnimation = true
                        }
                    }
                    LaunchedEffect(showHomeContentWithAnimation) {
                        if (showHomeContentWithAnimation) {
                            hasShownInitialHomeContent = true
                        }
                    }
                    // Keep loading visible during the single-frame gap before animation starts.
                    if (!showHomeContentWithAnimation) {
                        Unit
                    }
                    AnimatedVisibility(
                        visible = showHomeContentWithAnimation,
                        enter = if (hasShownInitialHomeContent) {
                            EnterTransition.None
                        } else {
                            fadeIn(animationSpec = tween(320)) +
                                slideInVertically(
                                    initialOffsetY = { it / 24 },
                                    animationSpec = tween(320)
                                )
                        }
                    ) {
                        when (uiState.homeLayout) {
                            HomeLayout.CLASSIC -> ClassicHomeRoute(
                                viewModel = viewModel,
                                uiState = uiState,
                                posterCardStyle = posterCardStyle,
                                onNavigateToDetail = onNavigateToDetailStable,
                                onContinueWatchingClick = onContinueWatchingClickStable,
                                onContinueWatchingStartFromBeginning = onContinueWatchingStartFromBeginningStable,
                                onContinueWatchingPlayManually = onContinueWatchingPlayManuallyStable,
                                showContinueWatchingManualPlayOption = effectiveAutoplayEnabled,
                                onContinueWatchingPlayNext = onCwPlayNext,
                                onContinueWatchingAddToQueue = onCwAddToQueue,
                                onContinueWatchingPlayRandomEpisode = onCwPlayRandomEpisode,
                                onContinueWatchingStartChannelShuffle = onCwStartChannelShuffle,
                                onContinueWatchingStartChannelOrder = onCwStartChannelOrder,
                                onContinueWatchingChicReview = onCwChicReview,
                                onContinueWatchingStartThematicChannel = onCwStartThematicChannel,
                                onNavigateToCatalogSeeAll = onNavigateToCatalogSeeAllStable,
                                onNavigateToFolderDetail = onNavigateToFolderDetailStable,
                                isCatalogItemWatched = isCatalogItemWatched,
                                onCatalogItemLongPress = onCatalogItemLongPress
                            )

                            HomeLayout.GRID -> GridHomeRoute(
                                viewModel = viewModel,
                                uiState = uiState,
                                posterCardStyle = posterCardStyle,
                                onNavigateToDetail = onNavigateToDetailStable,
                                onContinueWatchingClick = onContinueWatchingClickStable,
                                onContinueWatchingStartFromBeginning = onContinueWatchingStartFromBeginningStable,
                                onContinueWatchingPlayManually = onContinueWatchingPlayManuallyStable,
                                showContinueWatchingManualPlayOption = effectiveAutoplayEnabled,
                                onContinueWatchingPlayNext = onCwPlayNext,
                                onContinueWatchingAddToQueue = onCwAddToQueue,
                                onContinueWatchingPlayRandomEpisode = onCwPlayRandomEpisode,
                                onContinueWatchingStartChannelShuffle = onCwStartChannelShuffle,
                                onContinueWatchingStartChannelOrder = onCwStartChannelOrder,
                                onContinueWatchingChicReview = onCwChicReview,
                                onContinueWatchingStartThematicChannel = onCwStartThematicChannel,
                                onNavigateToCatalogSeeAll = onNavigateToCatalogSeeAllStable,
                                onNavigateToFolderDetail = onNavigateToFolderDetailStable,
                                isCatalogItemWatched = isCatalogItemWatched,
                                onCatalogItemLongPress = onCatalogItemLongPress
                            )

                            HomeLayout.MODERN -> ModernHomeRoute(
                                viewModel = viewModel,
                                uiState = uiState,
                                topTabRowFocusRequester = topTabRowFocusRequester,
                                heroFocusRequester = heroFocusRequester,
                                onNavigateToDetail = onNavigateToDetailStable,
                                onContinueWatchingClick = onContinueWatchingClickStable,
                                onContinueWatchingStartFromBeginning = onContinueWatchingStartFromBeginningStable,
                                onContinueWatchingPlayManually = onContinueWatchingPlayManuallyStable,
                                showContinueWatchingManualPlayOption = effectiveAutoplayEnabled,
                                onContinueWatchingPlayNext = onCwPlayNext,
                                onContinueWatchingAddToQueue = onCwAddToQueue,
                                onContinueWatchingPlayRandomEpisode = onCwPlayRandomEpisode,
                                onContinueWatchingStartChannelShuffle = onCwStartChannelShuffle,
                                onContinueWatchingStartChannelOrder = onCwStartChannelOrder,
                                onContinueWatchingChicReview = onCwChicReview,
                                onContinueWatchingStartThematicChannel = onCwStartThematicChannel,
                                onNavigateToFolderDetail = onNavigateToFolderDetailStable,
                                isCatalogItemWatched = isCatalogItemWatched,
                                onCatalogItemLongPress = onCatalogItemLongPress
                            )
                        }
                    }
                }
            }
        }

        if (showHomeContentWithAnimation) {
            HomeClockWithDate(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 28.dp, end = 48.dp)
            )

            if (uiState.separateMoviesTvEnabled) {
                HomeTopTabRow(
                    selectedTab = uiState.selectedHomeTab,
                    onTabSelected = { tab ->
                        viewModel.onEvent(HomeEvent.SelectHomeTab(tab))
                    },
                    focusRequester = topTabRowFocusRequester,
                    downFocusRequester = LocalContentFocusRequester.current,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 28.dp)
                )
            }
        }

        if (showHomeLoader) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator()
            }
        }

        val startupAuthNotice = uiState.startupAuthNotice
        if (startupAuthNotice != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = NuvioTheme.spacing.xl)
                    .background(
                        color = Color(0xFF5A1C1C),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = when (startupAuthNotice) {
                        StartupAuthNotice.NUVIO -> stringResource(R.string.auth_notice_nuvio_logged_out)
                        StartupAuthNotice.TRAKT -> stringResource(R.string.auth_notice_trakt_logged_out)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextPrimary
                )
            }
        }
    }

    val selectedPoster = posterOptionsTarget
    if (selectedPoster != null) {
        val item = selectedPoster.item
        val statusKey = homeItemStatusKey(item.id, item.apiType)
        val isMovie = item.apiType.equals("movie", ignoreCase = true)
        val isSeries = item.apiType.equals("series", ignoreCase = true) ||
            item.apiType.equals("tv", ignoreCase = true) ||
            item.apiType.equals("anime", ignoreCase = true)
        HomePosterOptionsDialog(
            title = item.name,
            isInLibrary = uiState.posterLibraryMembership[statusKey] == true,
            isLibraryPending = statusKey in uiState.posterLibraryPending,
            showManageLists = uiState.librarySourceMode != LibrarySourceMode.LOCAL,
            isMovie = isMovie,
            isSeries = isSeries,
            isWatched = movieWatchedStatus[statusKey] == true,
            isWatchedPending = statusKey in uiState.movieWatchedPending,
            onDismiss = { posterOptionsTarget = null },
            onDetails = {
                onNavigateToDetail(item.id, item.apiType, selectedPoster.addonBaseUrl)
                posterOptionsTarget = null
            },
            onToggleLibrary = {
                if (uiState.librarySourceMode != LibrarySourceMode.LOCAL) {
                    viewModel.openPosterListPicker(item, selectedPoster.addonBaseUrl)
                } else {
                    viewModel.togglePosterLibrary(item, selectedPoster.addonBaseUrl)
                }
                posterOptionsTarget = null
            },
            onToggleWatched = {
                if (isMovie) {
                    viewModel.togglePosterMovieWatched(item)
                } else {
                    viewModel.togglePosterSeriesWatched(item)
                }
                posterOptionsTarget = null
            },
            onPlayRandomEpisode = {
                viewModel.playRandomEpisode(item, selectedPoster.addonBaseUrl) { id, type, addon, season, episode ->
                    if (onPlaySeriesEpisode != null) {
                        onPlaySeriesEpisode(id, type, addon.orEmpty(), season, episode)
                    } else {
                        onNavigateToDetail(id, type, addon.orEmpty())
                    }
                }
                posterOptionsTarget = null
            },
            onStartChannelShuffle = {
                viewModel.startChannel(item, selectedPoster.addonBaseUrl, shuffle = true) { id, type, addon, season, episode ->
                    if (onPlaySeriesEpisode != null) {
                        onPlaySeriesEpisode(id, type, addon.orEmpty(), season, episode)
                    } else {
                        onNavigateToDetail(id, type, addon.orEmpty())
                    }
                }
                posterOptionsTarget = null
            },
            onStartChannelOrder = {
                viewModel.startChannel(item, selectedPoster.addonBaseUrl, shuffle = false) { id, type, addon, season, episode ->
                    if (onPlaySeriesEpisode != null) {
                        onPlaySeriesEpisode(id, type, addon.orEmpty(), season, episode)
                    } else {
                        onNavigateToDetail(id, type, addon.orEmpty())
                    }
                }
                posterOptionsTarget = null
            },
            onChicReview = {
                openChicReview(
                    item.name,
                    item.description,
                    item.genres,
                    item.releaseInfo,
                    false,
                    null,
                    null,
                    null
                )
                posterOptionsTarget = null
            },
            onStartThematicChannel = {
                showThematicChannelDialog = true
                posterOptionsTarget = null
            }
        )
    }

    if (uiState.showPosterListPicker) {
        val localTab = LibraryListTab(
            key = LOCAL_LIBRARY_LIST_KEY,
            title = stringResource(R.string.trakt_library_source_nuvio),
            type = LibraryListTab.Type.WATCHLIST
        )
        val contentType = uiState.posterListPickerContentType.orEmpty()
        val destinationTabs = uiState.libraryListTabs.filter { tab ->
            tab.supportsMembershipFor(contentType)
        }
        HomeLibraryListPickerDialog(
            title = uiState.posterListPickerTitle ?: stringResource(R.string.detail_lists_fallback),
            tabs = listOf(localTab) + destinationTabs,
            membership = uiState.posterListPickerMembership,
            isPending = uiState.posterListPickerPending,
            error = uiState.posterListPickerError,
            onToggle = { key -> viewModel.togglePosterListPickerMembership(key) },
            onSave = { viewModel.savePosterListPickerMembership() },
            onDismiss = { viewModel.dismissPosterListPicker() }
        )
    }

    if (uiState.posterListPickerRemovalConfirmations.isNotEmpty()) {
        TrackingRemovalConfirmationDialog(
            itemTitle = uiState.posterListPickerTitle.orEmpty(),
            confirmations = uiState.posterListPickerRemovalConfirmations,
            isPending = uiState.posterListPickerPending,
            onConfirm = viewModel::confirmPosterListPickerRemoval,
            onDismiss = viewModel::cancelPosterListPickerRemoval
        )
    }

    ChicReviewDialog(
        visible = showChicReviewDialog,
        title = chicReviewTargetTitle,
        review = chicReview,
        isLoading = isChicReviewLoading,
        errorMessage = chicReviewError,
        onDismiss = { showChicReviewDialog = false }
    )

    if (showThematicChannelDialog) {
        val aiManager = remember { AiManager(OkHttpClient()) }
        val generator = remember { ThematicChannelGenerator(aiManager) }
        ThematicChannelDialog(
            visible = true,
            generator = generator,
            onStartChannel = { result ->
                showThematicChannelDialog = false
                val playlistItems = result.tracks.map { track ->
                    val resolvedContentId = track.contentId ?: track.title
                    PlaylistItem(
                        contentId = resolvedContentId,
                        videoId = if (track.type == "series" && track.season != null && track.episode != null) {
                            "$resolvedContentId:${track.season}:${track.episode}"
                        } else {
                            resolvedContentId
                        },
                        title = track.episodeTitle ?: track.title,
                        seriesTitle = track.title,
                        season = track.season,
                        episode = track.episode,
                        mediaType = track.type
                    )
                }
                PlaylistManager.startThematicChannel(playlistItems)
                val firstTrack = result.tracks.firstOrNull()
                if (firstTrack != null) {
                    val resolvedId = firstTrack.contentId ?: firstTrack.title
                    if (firstTrack.type == "series" && firstTrack.season != null && firstTrack.episode != null && onPlaySeriesEpisode != null) {
                        onPlaySeriesEpisode(resolvedId, firstTrack.type, null, firstTrack.season, firstTrack.episode)
                    } else {
                        onNavigateToDetail(resolvedId, firstTrack.type, "")
                    }
                }
            },
            onDismiss = { showThematicChannelDialog = false }
        )
    }
}

@Composable
private fun ClassicHomeRoute(
    viewModel: HomeViewModel,
    uiState: HomeUiState,
    posterCardStyle: PosterCardStyle,
    onNavigateToDetail: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit,
    onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit,
    onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit,
    showContinueWatchingManualPlayOption: Boolean,
    onContinueWatchingPlayNext: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingAddToQueue: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingPlayRandomEpisode: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartChannelShuffle: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartChannelOrder: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingChicReview: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartThematicChannel: ((ContinueWatchingItem) -> Unit)? = null,
    onNavigateToCatalogSeeAll: (String, String, String) -> Unit,
    onNavigateToFolderDetail: (String, String) -> Unit = { _, _ -> },
    isCatalogItemWatched: (MetaPreview) -> Boolean,
    onCatalogItemLongPress: (MetaPreview, String) -> Unit
) {
    val focusState by viewModel.focusState.collectAsStateWithLifecycle()
    val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
    ClassicHomeContent(
        uiState = uiState,
        posterCardStyle = posterCardStyle,
        focusState = focusState,
        scrollToTopTrigger = scrollToTopTrigger,
        trailerPreviewUrls = viewModel.trailerPreviewUrls,
        trailerPreviewAudioUrls = viewModel.trailerPreviewAudioUrls,
        onNavigateToDetail = onNavigateToDetail,
        onContinueWatchingClick = onContinueWatchingClick,
        onContinueWatchingStartFromBeginning = onContinueWatchingStartFromBeginning,
        onContinueWatchingPlayManually = onContinueWatchingPlayManually,
        showContinueWatchingManualPlayOption = showContinueWatchingManualPlayOption,
        onContinueWatchingPlayNext = onContinueWatchingPlayNext,
        onContinueWatchingAddToQueue = onContinueWatchingAddToQueue,
        onContinueWatchingPlayRandomEpisode = onContinueWatchingPlayRandomEpisode,
        onContinueWatchingStartChannelShuffle = onContinueWatchingStartChannelShuffle,
        onContinueWatchingStartChannelOrder = onContinueWatchingStartChannelOrder,
        onContinueWatchingChicReview = onContinueWatchingChicReview,
        onContinueWatchingStartThematicChannel = onContinueWatchingStartThematicChannel,
        onNavigateToCatalogSeeAll = onNavigateToCatalogSeeAll,
        onNavigateToFolderDetail = onNavigateToFolderDetail,
        onRemoveContinueWatching = { contentId, season, episode, isNextUp ->
            viewModel.onEvent(HomeEvent.OnRemoveContinueWatching(contentId, season, episode, isNextUp))
        },
        onDeleteAllProgress = { contentId -> viewModel.onEvent(HomeEvent.OnDeleteAllProgress(contentId)) },
        isCatalogItemWatched = isCatalogItemWatched,
        onCatalogItemLongPress = onCatalogItemLongPress,
        onRequestTrailerPreview = { item ->
            viewModel.requestTrailerPreview(item)
        },
        onItemFocus = { item ->
            viewModel.onItemFocus(item)
        },
        onSaveFocusState = { vi, vo, rk, ikm, m, ri, ii ->
            viewModel.saveFocusState(vi, vo, rk, ikm, m, ri, ii)
            // Authoritative: this is the row that actually held focus when Home went away.
            viewModel.setLiveFocusedRowKey(rk)
        },
        onFocusedRowKeyChanged = remember(viewModel) {
            { key: String? -> viewModel.setLiveFocusedRowKey(key) }
        },
        onRequestLazyCatalogLoad = remember(viewModel) {
            { catalogKey: String -> viewModel.requestLazyCatalogLoad(catalogKey) }
        }
    )
}

@Composable
private fun GridHomeRoute(
    viewModel: HomeViewModel,
    uiState: HomeUiState,
    posterCardStyle: PosterCardStyle,
    onNavigateToDetail: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit,
    onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit,
    onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit,
    showContinueWatchingManualPlayOption: Boolean,
    onContinueWatchingPlayNext: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingAddToQueue: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingPlayRandomEpisode: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartChannelShuffle: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartChannelOrder: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingChicReview: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartThematicChannel: ((ContinueWatchingItem) -> Unit)? = null,
    onNavigateToCatalogSeeAll: (String, String, String) -> Unit,
    onNavigateToFolderDetail: (String, String) -> Unit = { _, _ -> },
    isCatalogItemWatched: (MetaPreview) -> Boolean,
    onCatalogItemLongPress: (MetaPreview, String) -> Unit
) {
    val gridFocusState by viewModel.gridFocusState.collectAsStateWithLifecycle()
    val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
    GridHomeContent(
        onFocusedRowKeyChanged = remember(viewModel) {
            { key: String? -> viewModel.setLiveFocusedRowKey(key) }
        },
        uiState = uiState,
        posterCardStyle = posterCardStyle,
        gridFocusState = gridFocusState,
        scrollToTopTrigger = scrollToTopTrigger,
        onNavigateToDetail = onNavigateToDetail,
        onContinueWatchingClick = onContinueWatchingClick,
        onContinueWatchingStartFromBeginning = onContinueWatchingStartFromBeginning,
        onContinueWatchingPlayManually = onContinueWatchingPlayManually,
        showContinueWatchingManualPlayOption = showContinueWatchingManualPlayOption,
        onContinueWatchingPlayNext = onContinueWatchingPlayNext,
        onContinueWatchingAddToQueue = onContinueWatchingAddToQueue,
        onContinueWatchingPlayRandomEpisode = onContinueWatchingPlayRandomEpisode,
        onContinueWatchingStartChannelShuffle = onContinueWatchingStartChannelShuffle,
        onContinueWatchingStartChannelOrder = onContinueWatchingStartChannelOrder,
        onContinueWatchingChicReview = onContinueWatchingChicReview,
        onContinueWatchingStartThematicChannel = onContinueWatchingStartThematicChannel,
        onNavigateToCatalogSeeAll = onNavigateToCatalogSeeAll,
        onNavigateToFolderDetail = onNavigateToFolderDetail,
        onRemoveContinueWatching = remember(viewModel) {
            { contentId, season, episode, isNextUp ->
                viewModel.onEvent(HomeEvent.OnRemoveContinueWatching(contentId, season, episode, isNextUp))
            }
        },
        onDeleteAllProgress = { contentId -> viewModel.onEvent(HomeEvent.OnDeleteAllProgress(contentId)) },
        isCatalogItemWatched = isCatalogItemWatched,
        onCatalogItemLongPress = onCatalogItemLongPress,
        onItemFocus = remember(viewModel) {
            { item ->
                viewModel.onItemFocus(item)
            }
        },
        onSaveGridFocusState = remember(viewModel) {
            { vi, vo, key ->
                viewModel.saveGridFocusState(vi, vo, focusedItemKey = key)
            }
        }
    )
}

@Composable
private fun ModernHomeRoute(
    viewModel: HomeViewModel,
    uiState: HomeUiState,
    topTabRowFocusRequester: FocusRequester? = null,
    heroFocusRequester: FocusRequester? = null,
    onNavigateToDetail: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit,
    onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit,
    onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit,
    showContinueWatchingManualPlayOption: Boolean,
    onContinueWatchingPlayNext: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingAddToQueue: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingPlayRandomEpisode: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartChannelShuffle: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartChannelOrder: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingChicReview: ((ContinueWatchingItem) -> Unit)? = null,
    onContinueWatchingStartThematicChannel: ((ContinueWatchingItem) -> Unit)? = null,
    onNavigateToFolderDetail: (String, String) -> Unit = { _, _ -> },
    isCatalogItemWatched: (MetaPreview) -> Boolean,
    onCatalogItemLongPress: (MetaPreview, String) -> Unit
) {
    val focusState by viewModel.focusState.collectAsStateWithLifecycle()
    val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
    val modernPresentation by viewModel.modernHomePresentation.collectAsStateWithLifecycle()
    val enrichingItemId by viewModel.enrichingItemId.collectAsStateWithLifecycle()
    val lastEnrichedPreview by viewModel.lastEnrichedPreview.collectAsStateWithLifecycle()
    val enrichedPreviews by viewModel.enrichedPreviews.collectAsStateWithLifecycle()
    val failedEnrichmentIds by viewModel.failedEnrichmentIds.collectAsStateWithLifecycle()
    val requestTrailerPreview = remember(viewModel) {
        { itemId: String, title: String, releaseInfo: String?, apiType: String ->
            viewModel.requestTrailerPreview(itemId, title, releaseInfo, apiType)
        }
    }
    val loadMoreCatalog = remember(viewModel) {
        { catalogId: String, addonId: String, type: String ->
            viewModel.onEvent(HomeEvent.OnLoadMoreCatalog(catalogId, addonId, type))
        }
    }
    val removeContinueWatching = remember(viewModel) {
        { contentId: String, season: Int?, episode: Int?, isNextUp: Boolean ->
            viewModel.onEvent(HomeEvent.OnRemoveContinueWatching(contentId, season, episode, isNextUp))
        }
    }
    val deleteAllProgress = remember(viewModel) {
        { contentId: String ->
            viewModel.onEvent(HomeEvent.OnDeleteAllProgress(contentId))
        }
    }
    val saveModernFocusState = remember(viewModel) {
        { vi: Int, vo: Int, rk: String?, ikm: Map<String, String>, m: Map<String, Int>, ri: Int, ii: Int ->
            viewModel.saveFocusState(vi, vo, rk, ikm, m, ri, ii)
            // Authoritative: this is the row that actually held focus when Home went away.
            viewModel.setLiveFocusedRowKey(rk)
        }
    }
    val preloadAdjacentItem = remember(viewModel) {
        { item: MetaPreview ->
            viewModel.preloadAdjacentItem(item)
        }
    }
    ModernHomeContent(
        uiState = uiState,
        modernPresentation = modernPresentation,
        focusState = focusState,
        scrollToTopTrigger = scrollToTopTrigger,
        topTabRowFocusRequester = topTabRowFocusRequester,
        heroFocusRequester = heroFocusRequester,
        enrichingItemId = enrichingItemId,
        lastEnrichedPreview = lastEnrichedPreview,
        enrichedPreviews = enrichedPreviews,
        failedEnrichmentIds = failedEnrichmentIds,
        trailerPreviewUrls = viewModel.trailerPreviewUrls,
        trailerPreviewAudioUrls = viewModel.trailerPreviewAudioUrls,
        onNavigateToDetail = onNavigateToDetail,
        onContinueWatchingClick = onContinueWatchingClick,
        onContinueWatchingStartFromBeginning = onContinueWatchingStartFromBeginning,
        onContinueWatchingPlayManually = onContinueWatchingPlayManually,
        showContinueWatchingManualPlayOption = showContinueWatchingManualPlayOption,
        onContinueWatchingPlayNext = onContinueWatchingPlayNext,
        onContinueWatchingAddToQueue = onContinueWatchingAddToQueue,
        onContinueWatchingPlayRandomEpisode = onContinueWatchingPlayRandomEpisode,
        onContinueWatchingStartChannelShuffle = onContinueWatchingStartChannelShuffle,
        onContinueWatchingStartChannelOrder = onContinueWatchingStartChannelOrder,
        onContinueWatchingChicReview = onContinueWatchingChicReview,
        onContinueWatchingStartThematicChannel = onContinueWatchingStartThematicChannel,
        onRequestTrailerPreview = requestTrailerPreview,
        onLoadMoreCatalog = loadMoreCatalog,
        onRemoveContinueWatching = removeContinueWatching,
        onDeleteAllProgress = deleteAllProgress,
        isCatalogItemWatched = isCatalogItemWatched,
        onCatalogItemLongPress = onCatalogItemLongPress,
        onNavigateToFolderDetail = onNavigateToFolderDetail,
        onItemFocus = remember(viewModel) {
            { item -> viewModel.onItemFocus(item) }
        },
        onPreloadAdjacentItem = preloadAdjacentItem,
        onSaveFocusState = saveModernFocusState,
        onFocusedRowKeyChanged = remember(viewModel) {
            { key: String? -> viewModel.setLiveFocusedRowKey(key) }
        },
        onRequestLazyCatalogLoad = remember(viewModel) {
            { catalogKey: String -> viewModel.requestLazyCatalogLoad(catalogKey) }
        }
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomePosterOptionsDialog(
    title: String,
    isInLibrary: Boolean,
    isLibraryPending: Boolean,
    showManageLists: Boolean,
    isMovie: Boolean,
    isSeries: Boolean = false,
    isWatched: Boolean,
    isWatchedPending: Boolean,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onWatchlistClick: (() -> Unit)? = null,
    onQueueClick: (() -> Unit)? = null,
    onToggleLibrary: () -> Unit,
    onToggleWatched: () -> Unit,
    onPlayRandomEpisode: (() -> Unit)? = null,
    onStartChannelShuffle: (() -> Unit)? = null,
    onStartChannelOrder: (() -> Unit)? = null,
    onChicReview: (() -> Unit)? = null,
    onStartThematicChannel: (() -> Unit)? = null
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = title,
        subtitle = stringResource(R.string.home_poster_dialog_subtitle),
        width = 440.dp,
        contentSpacing = 6.dp
    ) {
            Button(
                onClick = onDetails,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp)
                    .focusRequester(primaryFocusRequester),
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.cw_action_go_to_details),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (onWatchlistClick != null) {
                Button(
                    onClick = onWatchlistClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp),
                    colors = ButtonDefaults.colors(
                        containerColor = NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Text(
                        text = "Watchlist (Trakt / Simkl)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (onQueueClick != null) {
                Button(
                    onClick = onQueueClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp),
                    colors = ButtonDefaults.colors(
                        containerColor = NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Text(
                        text = "Queue...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Button(
                onClick = onToggleLibrary,
                enabled = !isLibraryPending,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp),
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                )
            ) {
                Text(
                    text = if (showManageLists) {
                        stringResource(R.string.library_manage_lists)
                    } else {
                        if (isInLibrary) {
                            stringResource(R.string.hero_remove_from_library)
                        } else {
                            stringResource(R.string.hero_add_to_library)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (isMovie || isSeries) {
                Button(
                    onClick = onToggleWatched,
                    enabled = !isWatchedPending,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp),
                    colors = ButtonDefaults.colors(
                        containerColor = NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Text(
                        text = if (isWatched) {
                            stringResource(R.string.hero_mark_unwatched)
                        } else {
                            stringResource(R.string.hero_mark_watched)
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (isSeries && onPlayRandomEpisode != null) {
                Button(
                    onClick = onPlayRandomEpisode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp),
                    colors = ButtonDefaults.colors(
                        containerColor = NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Text(
                        text = "🎲 Play Random Episode",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomeLibraryListPickerDialog(
    title: String,
    tabs: List<LibraryListTab>,
    membership: Map<String, Boolean>,
    isPending: Boolean,
    error: String?,
    onToggle: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = title,
        subtitle = stringResource(R.string.detail_lists_subtitle),
        width = 500.dp
    ) {
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFFFB6B6)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tabs, key = { it.key }) { tab ->
                val selected = membership[tab.key] == true
                val titleText = if (selected) "\u2713 ${tab.localizedTitle()}" else tab.localizedTitle()
                Button(
                    onClick = { onToggle(tab.key) },
                    enabled = !isPending,
                    modifier = if (tab.key == tabs.firstOrNull()?.key) {
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(primaryFocusRequester)
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    colors = ButtonDefaults.colors(
                        containerColor = if (selected) NuvioTheme.colors.FocusBackground else NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Text(
                        text = titleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Divider(color = NuvioTheme.colors.Border, thickness = NuvioTheme.spacing.hairline)

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Button(
                onClick = onSave,
                enabled = !isPending,
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                )
            ) {
                Text(if (isPending) stringResource(R.string.action_saving) else stringResource(R.string.action_save))
            }
        }
    }
}
