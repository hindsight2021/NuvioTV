package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.data.local.CachedNextUpItem
import com.nuvio.tv.domain.model.ContinueWatchingSortMode
import com.nuvio.tv.domain.model.isContinueWatchingNextUpDismissed
import com.nuvio.tv.ui.util.parseEpisodeReleaseDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

private val GENERIC_EPISODE_REGEX = Regex("""(?i)^(episode|ep\.?)\s*\d+\.?$""")
private val GENERIC_SXXEYY_REGEX = Regex("""(?i)^s\d+e\d+$""")
private val RELEASE_INFO_YEAR_REGEX = Regex("""\b((?:19|20)\d{2})\b""")

/**
 * Returns true when [title] is a generic episode placeholder such as "Episode 7", "Episode 07",
 * "Ep. 7", "S4E7", or is null/blank.
 */
internal fun isGenericEpisodeTitle(title: String?): Boolean {
    if (title.isNullOrBlank()) return true
    val trimmed = title.trim()
    if (GENERIC_EPISODE_REGEX.matches(trimmed)) return true
    if (GENERIC_SXXEYY_REGEX.matches(trimmed)) return true
    return false
}

private fun ContinueWatchingItem.releaseInfoText(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> releaseInfo
    is ContinueWatchingItem.NextUp -> info.releaseInfo
}

private fun ContinueWatchingItem.releasedText(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> null
    is ContinueWatchingItem.NextUp -> info.released
}

private fun extractItemImdbId(item: ContinueWatchingItem): String? {
    val contentId = item.contentId()
    if (contentId.startsWith("tt")) return contentId
    return extractImdbIdFromVideoId(item.videoId())
}

private fun extractAllItemImdbIds(item: ContinueWatchingItem): Set<String> = buildSet {
    val contentId = item.contentId()
    if (contentId.startsWith("tt")) add(contentId)
    extractImdbIdFromVideoId(item.videoId())?.let(::add)
}

private fun extractStartYear(releaseInfo: String?): Int? {
    if (releaseInfo.isNullOrBlank()) return null
    return RELEASE_INFO_YEAR_REGEX.find(releaseInfo)?.groupValues?.get(1)?.toIntOrNull()
}

private fun normalizeReleaseInfoForComparison(releaseInfo: String?): String? {
    val trimmed = releaseInfo?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return trimmed.replace('\u2013', '-').replace('\u2014', '-')
}

private fun areSameEpisodeAirDate(a: ContinueWatchingItem, b: ContinueWatchingItem): Boolean {
    val aDate = parseEpisodeReleaseDate(a.releasedText()) ?: return false
    val bDate = parseEpisodeReleaseDate(b.releasedText()) ?: return false
    return abs(ChronoUnit.DAYS.between(aDate, bDate)) <= 1L
}

private fun isSameShowDespiteDifferentImdbIds(
    a: ContinueWatchingItem,
    b: ContinueWatchingItem
): Boolean {
    val aReleaseInfo = a.releaseInfoText()
    val bReleaseInfo = b.releaseInfoText()
    val aYear = extractStartYear(aReleaseInfo)
    val bYear = extractStartYear(bReleaseInfo)

    // Differing known start years indicate distinct shows (remakes or separate regional editions).
    if (aYear != null && bYear != null && aYear != bYear) return false

    val sameEpisode = a.season() != null &&
        a.season() == b.season() &&
        a.episode() != null &&
        a.episode() == b.episode()

    if (aYear != null && bYear != null && aYear == bYear) {
        val normA = normalizeReleaseInfoForComparison(aReleaseInfo)
        val normB = normalizeReleaseInfoForComparison(bReleaseInfo)
        if (sameEpisode || normA == normB) {
            return true
        }
    }

    if (sameEpisode && areSameEpisodeAirDate(a, b)) return true

    if ((a is ContinueWatchingItem.InProgress || b is ContinueWatchingItem.InProgress) &&
        sameEpisode &&
        (aYear == null || bYear == null)
    ) {
        return true
    }

    return false
}

/**
 * Determines whether [a] and [b] refer to the same show/movie according to deduplication rules.
 */
internal fun areContinueWatchingDuplicates(
    a: ContinueWatchingItem,
    b: ContinueWatchingItem,
    siblingsMap: Map<String, Set<String>> = emptyMap()
): Boolean {
    val aId = a.contentId()
    val bId = b.contentId()

    // Rule 1: exact contentId match
    if (aId == bId) return true

    // Rule 2: sibling map match
    val aSiblings = siblingsMap[aId]
    if (aSiblings != null && bId in aSiblings) return true
    val bSiblings = siblingsMap[bId]
    if (bSiblings != null && aId in bSiblings) return true

    val aCanonical = resolveCanonicalClusterKey(aId, siblingsMap)
    val bCanonical = resolveCanonicalClusterKey(bId, siblingsMap)
    if (aCanonical != aId && aCanonical == bCanonical) return true

    // Rule 3: IMDb ID match (including episode/show IMDb IDs embedded in videoId)
    val aImdbIds = extractAllItemImdbIds(a)
    val bImdbIds = extractAllItemImdbIds(b)
    if (aImdbIds.any { it in bImdbIds }) return true

    // Rule 4: normalized series title match
    val aIsSeries = a.isSeries() || a is ContinueWatchingItem.NextUp || a.season() != null || a.episode() != null
    val bIsSeries = b.isSeries() || b is ContinueWatchingItem.NextUp || b.season() != null || b.episode() != null
    if (aIsSeries && bIsSeries) {
        val aTitle = normalizeShowTitleForGrouping(a.title())
        val bTitle = normalizeShowTitleForGrouping(b.title())
        if (aTitle.length < 2 || aTitle != bTitle) return false

        val aImdb = extractItemImdbId(a)
        val bImdb = extractItemImdbId(b)
        if (aImdb != null && bImdb != null && aImdb != bImdb) {
            return isSameShowDespiteDifferentImdbIds(a, b)
        }
        return true
    }

    return false
}

/**
 * Selects the preferred representative between two duplicates of the same show/movie.
 */
internal fun selectPreferredContinueWatchingDuplicate(
    a: ContinueWatchingItem,
    b: ContinueWatchingItem
): ContinueWatchingItem {
    val aInProgress = a is ContinueWatchingItem.InProgress
    val bInProgress = b is ContinueWatchingItem.InProgress

    // InProgress beats NextUp
    if (aInProgress != bInProgress) {
        return if (aInProgress) a else b
    }

    if (a is ContinueWatchingItem.InProgress && b is ContinueWatchingItem.InProgress) {
        return if (b.progress.lastWatched > a.progress.lastWatched) b else a
    }

    // Both are NextUp
    val nextA = (a as ContinueWatchingItem.NextUp).info
    val nextB = (b as ContinueWatchingItem.NextUp).info

    // 1. Release alert beats non-release alert
    if (nextA.isReleaseAlert != nextB.isReleaseAlert) {
        return if (nextA.isReleaseAlert) a else b
    }

    // 2. Higher season/episode
    val aSeason = nextA.season
    val bSeason = nextB.season
    if (aSeason != bSeason) return if (bSeason > aSeason) b else a

    val aEpisode = nextA.episode
    val bEpisode = nextB.episode
    if (aEpisode != bEpisode) return if (bEpisode > aEpisode) b else a

    // 3. Non-generic episode title beats generic placeholder ("Creepy Little Secret" vs "Episode 7")
    val aGeneric = isGenericEpisodeTitle(nextA.episodeTitle)
    val bGeneric = isGenericEpisodeTitle(nextB.episodeTitle)
    if (aGeneric != bGeneric) return if (aGeneric) b else a

    // 4. Higher sortTimestamp / releaseTimestamp / lastWatched
    val aSort = nextA.sortTimestamp.takeIf { it > 0 } ?: nextA.lastWatched
    val bSort = nextB.sortTimestamp.takeIf { it > 0 } ?: nextB.lastWatched
    if (aSort != bSort) return if (bSort > aSort) b else a

    // 5. Prefer IMDb ID contentId
    val aIsImdb = nextA.contentId.startsWith("tt")
    val bIsImdb = nextB.contentId.startsWith("tt")
    if (aIsImdb != bIsImdb) return if (aIsImdb) a else b

    return a
}

/**
 * Deduplicates Continue Watching items so that each logical show/movie appears at most once.
 * Uses hash indices for O(N) lookup across contentId, sibling map, canonical cluster key,
 * embedded IMDb IDs, and normalized series titles (preserving exact equivalence to pairwise
 * [areContinueWatchingDuplicates] without O(N^2) regex/normalization overhead).
 */
fun deduplicateContinueWatchingItems(
    items: List<ContinueWatchingItem>,
    siblingsMap: Map<String, Set<String>> = emptyMap()
): List<ContinueWatchingItem> {
    if (items.size <= 1) return items

    val result = ArrayList<ContinueWatchingItem>(items.size)
    val indexByContentId = HashMap<String, Int>(items.size * 2)
    val indexBySiblingTarget = HashMap<String, Int>(items.size * 2)
    val indexByCanonicalKey = HashMap<String, Int>(items.size)
    val indexByImdbId = HashMap<String, Int>(items.size * 2)
    val indicesByTitle = HashMap<String, MutableList<Int>>(items.size)

    fun indexItem(idx: Int, entry: ContinueWatchingItem) {
        val id = entry.contentId()
        indexByContentId.putIfAbsent(id, idx)
        siblingsMap[id]?.forEach { sib ->
            if (sib != "__ambiguous__") {
                indexBySiblingTarget.putIfAbsent(sib, idx)
            }
        }
        val canonical = resolveCanonicalClusterKey(id, siblingsMap)
        if (canonical != id) {
            indexByCanonicalKey.putIfAbsent(canonical, idx)
        }
        for (imdb in extractAllItemImdbIds(entry)) {
            indexByImdbId.putIfAbsent(imdb, idx)
        }
        val isSeries = entry.isSeries() || entry is ContinueWatchingItem.NextUp ||
            entry.season() != null || entry.episode() != null
        if (isSeries) {
            val normTitle = normalizeShowTitleForGrouping(entry.title())
            if (normTitle.length >= 2) {
                val bucket = indicesByTitle.getOrPut(normTitle) { ArrayList(2) }
                if (idx !in bucket) bucket.add(idx)
            }
        }
    }

    for (item in items) {
        val id = item.contentId()
        var duplicateIndex = Int.MAX_VALUE

        indexByContentId[id]?.let { if (it < duplicateIndex) duplicateIndex = it }
        indexBySiblingTarget[id]?.let { if (it < duplicateIndex) duplicateIndex = it }
        siblingsMap[id]?.forEach { sib ->
            indexByContentId[sib]?.let { if (it < duplicateIndex) duplicateIndex = it }
        }
        val canonical = resolveCanonicalClusterKey(id, siblingsMap)
        if (canonical != id) {
            indexByCanonicalKey[canonical]?.let { if (it < duplicateIndex) duplicateIndex = it }
        }
        for (imdb in extractAllItemImdbIds(item)) {
            indexByImdbId[imdb]?.let { if (it < duplicateIndex) duplicateIndex = it }
        }
        val isSeries = item.isSeries() || item is ContinueWatchingItem.NextUp ||
            item.season() != null || item.episode() != null
        if (isSeries) {
            val normTitle = normalizeShowTitleForGrouping(item.title())
            if (normTitle.length >= 2) {
                indicesByTitle[normTitle]?.forEach { candidateIdx ->
                    if (candidateIdx < duplicateIndex &&
                        areContinueWatchingDuplicates(result[candidateIdx], item, siblingsMap)
                    ) {
                        duplicateIndex = candidateIdx
                    }
                }
            }
        }

        if (duplicateIndex == Int.MAX_VALUE) {
            val newIdx = result.size
            result.add(item)
            indexItem(newIdx, item)
        } else {
            val existing = result[duplicateIndex]
            val preferred = selectPreferredContinueWatchingDuplicate(existing, item)
            result[duplicateIndex] = preferred
            indexItem(duplicateIndex, preferred)
            if (preferred !== item) {
                indexItem(duplicateIndex, item)
            }
        }
    }

    return result
}

internal fun reconcileConclusiveNextUpItems(
    currentItems: List<ContinueWatchingItem>,
    resolvedItems: List<ContinueWatchingItem.NextUp>,
    conclusivelyProcessedContentIds: Set<String>,
    dismissedNextUpKeys: Set<String>,
    siblingsMap: Map<String, Set<String>> = emptyMap(),
    activeProgressContentIds: Set<String> = emptySet()
): List<ContinueWatchingItem> {
    val resolvedByContentId = resolvedItems
        .distinctBy { item -> item.info.contentId }
        .associateBy { item -> item.info.contentId }
    val inProgressContentIds = currentItems.mapNotNullTo(mutableSetOf()) { item ->
        (item as? ContinueWatchingItem.InProgress)?.progress?.contentId
    }
    val retainedItems = currentItems.filterNot { item ->
        item is ContinueWatchingItem.NextUp &&
            item.info.contentId in conclusivelyProcessedContentIds
    }
    val acceptedResolvedItems = resolvedByContentId.values.filter { item ->
        val hasActiveProgress = item.info.contentId in activeProgressContentIds ||
            siblingsMap[item.info.contentId].orEmpty().any { it in activeProgressContentIds }
        item.info.contentId !in inProgressContentIds &&
            item.info.contentId in conclusivelyProcessedContentIds &&
            !isContinueWatchingNextUpDismissed(
                item.info.contentId,
                item.info.season,
                item.info.episode,
                item.info.isReleaseAlert,
                dismissedNextUpKeys,
                hasActiveProgress = hasActiveProgress
            )
    }
    val combined = retainedItems + acceptedResolvedItems
    return deduplicateContinueWatchingItems(combined, siblingsMap)
}

internal fun mergeConcurrentContinueWatchingEnrichment(
    currentItems: List<ContinueWatchingItem>,
    originalItems: List<ContinueWatchingItem>,
    enrichedItems: List<ContinueWatchingItem>
): List<ContinueWatchingItem> {
    val replacements = originalItems.zip(enrichedItems).associate { (original, enriched) ->
        original.reconciliationKey() to enriched
    }
    return currentItems.map { current ->
        replacements[current.reconciliationKey()] ?: current
    }
}

internal suspend fun HomeViewModel.applyConclusiveOlderNextUpResults(
    resolvedItems: List<ContinueWatchingItem.NextUp>,
    conclusivelyProcessedContentIds: Set<String>,
    dismissedNextUpKeys: Set<String>,
    sortMode: ContinueWatchingSortMode,
    pipelineProfileId: Int,
    persistSnapshot: Boolean,
    activeProgressContentIds: Set<String> = emptySet()
) {
    if (profileManager.activeProfileId.value != pipelineProfileId) return
    if (resolvedItems.isEmpty() && conclusivelyProcessedContentIds.isEmpty()) return

    val acceptedResolvedItems = resolvedItems
        .distinctBy { item -> item.info.contentId }
        .filter { item ->
            val hasActiveProgress = item.info.contentId in activeProgressContentIds ||
                cwLastShowIdSiblings[item.info.contentId].orEmpty().any { it in activeProgressContentIds }
            item.info.contentId in conclusivelyProcessedContentIds &&
                !isContinueWatchingNextUpDismissed(
                    item.info.contentId,
                    item.info.season,
                    item.info.episode,
                    item.info.isReleaseAlert,
                    dismissedNextUpKeys,
                    hasActiveProgress = hasActiveProgress
                )
        }
    val reconciledContentIds = conclusivelyProcessedContentIds

    synchronized(discoveredOlderNextUpItems) {
        discoveredOlderNextUpItems.removeAll { item ->
            item.info.contentId in reconciledContentIds
        }
        discoveredOlderNextUpItems.addAll(acceptedResolvedItems)
    }
    reconciledContentIds.forEach(cwEnrichedNextUpOverlay::remove)

    _uiState.update { state ->
        val reconciled = reconcileConclusiveNextUpItems(
            currentItems = state.continueWatchingItems + state.upcomingItems,
            resolvedItems = acceptedResolvedItems,
            conclusivelyProcessedContentIds = conclusivelyProcessedContentIds,
            dismissedNextUpKeys = dismissedNextUpKeys,
            siblingsMap = cwLastShowIdSiblings,
            activeProgressContentIds = activeProgressContentIds
        )
        val sorted = sortContinueWatchingItems(reconciled, sortMode)
        val (main, upcoming) = splitUpcomingItems(sorted, sortMode, separateNextUpRow, cwLastShowIdSiblings)
        if (state.continueWatchingItems == main && state.upcomingItems == upcoming) {
            state
        } else {
            state.copy(continueWatchingItems = main, upcomingItems = upcoming)
        }
    }

    if (!persistSnapshot) return
    withContext(Dispatchers.IO) {
        if (profileManager.activeProfileId.value != pipelineProfileId) return@withContext
        val snapshot = (_uiState.value.continueWatchingItems + _uiState.value.upcomingItems)
            .toCachedNextUpSnapshot(com.nuvio.tv.ui.components.brokenImageUrls)
        runCatching {
            cwEnrichmentCache.saveNextUpSnapshot(snapshot, force = true)
        }
    }
}

internal fun List<ContinueWatchingItem>.toCachedNextUpSnapshot(
    brokenImageUrls: Set<String>
): List<CachedNextUpItem> = mapNotNull { item ->
    val info = (item as? ContinueWatchingItem.NextUp)?.info ?: return@mapNotNull null
    CachedNextUpItem(
        contentId = info.contentId,
        contentType = info.contentType,
        name = info.name,
        poster = info.poster,
        backdrop = info.backdrop,
        logo = info.logo,
        videoId = info.videoId,
        season = info.season,
        episode = info.episode,
        episodeTitle = info.episodeTitle,
        episodeDescription = info.episodeDescription,
        thumbnail = info.thumbnail?.takeIf { imageUrl -> imageUrl !in brokenImageUrls },
        released = info.released,
        hasAired = info.hasAired,
        airDateLabel = info.airDateLabel,
        lastWatched = info.lastWatched,
        imdbRating = info.imdbRating,
        genres = info.genres,
        releaseInfo = info.releaseInfo,
        sortTimestamp = info.sortTimestamp,
        releaseTimestamp = info.releaseTimestamp,
        isReleaseAlert = info.isReleaseAlert,
        isNewSeasonRelease = info.isNewSeasonRelease,
        seedSeason = info.seedSeason,
        seedEpisode = info.seedEpisode,
        contentLanguage = info.contentLanguage,
        watchedEpisodeCount = info.watchedEpisodeCount,
        isInLibrary = info.isInLibrary
    )
}

private fun ContinueWatchingItem.reconciliationKey(): String = when (this) {
    is ContinueWatchingItem.InProgress -> listOf(
        "progress",
        progress.contentId,
        progress.season,
        progress.episode,
        progress.videoId
    ).joinToString("|")

    is ContinueWatchingItem.NextUp -> listOf(
        "next",
        info.contentId,
        info.season,
        info.episode,
        info.seedSeason,
        info.seedEpisode
    ).joinToString("|")
}
