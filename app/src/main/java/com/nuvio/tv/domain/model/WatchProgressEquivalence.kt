package com.nuvio.tv.domain.model

private val IMDB_ID_EXACT_REGEX = Regex("^tt\\d+$")

/**
 * Collects all non-blank, trimmed content IDs that are known to refer to the same title
 * (e.g. `"tt1583607"` and `"tmdb:32294"`).
 *
 * For [videoIds], only extracts an IMDb show prefix when the video ID uses the
 * Stremio composite format (`"<imdbId>:<season>:<episode>"`), avoiding misclassifying
 * episode-specific IMDb IDs as series-level siblings.
 */
fun collectKnownEquivalentContentIds(
    itemId: String,
    effectiveContentId: String,
    metaId: String? = null,
    metaImdbId: String? = null,
    videoIds: Iterable<String> = emptyList(),
    extraSiblingIds: Iterable<String> = emptySet(),
): Set<String> {
    val result = LinkedHashSet<String>()

    fun addIfValid(candidate: String?) {
        val trimmed = candidate?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            result.add(trimmed)
        }
    }

    addIfValid(itemId)
    addIfValid(effectiveContentId)
    addIfValid(metaId)
    addIfValid(metaImdbId)

    for (videoId in videoIds) {
        val trimmed = videoId.trim()
        if (':' !in trimmed) continue
        val prefix = trimmed.substringBefore(':')
        if (IMDB_ID_EXACT_REGEX.matches(prefix)) {
            result.add(prefix)
        }
    }

    for (sibling in extraSiblingIds) {
        val trimmed = sibling.trim()
        if (trimmed.isEmpty()) continue
        if (trimmed.startsWith("__")) continue
        if (trimmed.startsWith("trakt:")) continue
        result.add(trimmed)
    }

    return result
}

/**
 * Selects the preferred [WatchProgress] between two entries for the same episode or movie
 * across equivalent content IDs (e.g. TMDB vs IMDb).
 *
 * Precedence:
 * 1. A completed entry beats an unstarted/empty entry (neither completed nor in-progress).
 * 2. Otherwise, the more recently watched entry ([WatchProgress.lastWatched]) wins so newer
 *    completions or active rewatches take precedence.
 * 3. On equal timestamps, completed beats incomplete, then higher [WatchProgress.progressPercentage].
 */
fun pickPreferredWatchProgress(
    existing: WatchProgress,
    candidate: WatchProgress
): WatchProgress {
    val existingCompleted = existing.isCompleted()
    val candidateCompleted = candidate.isCompleted()
    val existingStarted = existingCompleted || existing.isInProgress()
    val candidateStarted = candidateCompleted || candidate.isInProgress()

    if (existingCompleted && !candidateStarted) return existing
    if (candidateCompleted && !existingStarted) return candidate

    if (candidate.lastWatched != existing.lastWatched) {
        return if (candidate.lastWatched > existing.lastWatched) candidate else existing
    }

    if (existingCompleted != candidateCompleted) {
        return if (candidateCompleted) candidate else existing
    }

    if (candidate.progressPercentage != existing.progressPercentage) {
        return if (candidate.progressPercentage > existing.progressPercentage) candidate else existing
    }

    return existing
}

/**
 * Merges episode [WatchProgress] entries across equivalent content IDs, keyed by `(season, episode)`.
 */
fun mergeEpisodeProgressEntries(
    entries: Iterable<WatchProgress>
): Map<Pair<Int, Int>, WatchProgress> {
    val merged = LinkedHashMap<Pair<Int, Int>, WatchProgress>()
    for (entry in entries) {
        val season = entry.season ?: continue
        val episode = entry.episode ?: continue
        val key = season to episode
        val existing = merged[key]
        merged[key] = if (existing == null) entry else pickPreferredWatchProgress(existing, entry)
    }
    return merged
}

/**
 * Merges multiple `(season, episode) -> WatchProgress` maps across equivalent content IDs.
 */
fun mergeEpisodeProgressMaps(
    maps: Iterable<Map<Pair<Int, Int>, WatchProgress>>
): Map<Pair<Int, Int>, WatchProgress> {
    val merged = LinkedHashMap<Pair<Int, Int>, WatchProgress>()
    for (map in maps) {
        for ((key, candidate) in map) {
            val existing = merged[key]
            merged[key] = if (existing == null) candidate else pickPreferredWatchProgress(existing, candidate)
        }
    }
    return merged
}
