package com.nuvio.tv.core.util

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem

/**
 * Centralized detection of adult/pornographic Stremio addons, catalogs, content types,
 * genres, metadata previews, watch progress entries and continue-watching items.
 *
 * All matching is case-insensitive and defensive against null/blank input.
 */
object PornSafeFilter {

    /** Generic id prefixes that are never considered adult-specific. */
    private val GENERIC_ID_PREFIXES: Set<String> = setOf(
        "tt",
        "tmdb:",
        "kitsu:",
        "mal:",
        "anilist:",
        "imdb:"
    )

    /** Exact content-type tokens that indicate adult content. */
    private val ADULT_CONTENT_TYPE_TOKENS: Set<String> = setOf(
        "porn", "xxx", "adult", "nsfw", "erotic", "erotica", "hentai", "jav",
        "18+", "r18", "porntube", "pornography", "sex", "cam", "cams",
        "livecam", "livecams", "adult-movie", "adult_movie", "adult movies",
        "pornstar", "pornstars", "onlyfans", "fansly"
    )

    /** Unambiguous substrings that indicate an adult content type. */
    private val ADULT_CONTENT_TYPE_SUBSTRINGS: List<String> = listOf(
        "porn", "xxx", "hentai", "nsfw", "erotic", "18+", "xvideos", "xhamster",
        "xnxx", "spankbang", "eporner", "redtube", "youporn", "brazzers",
        "chaturbate", "pornhub", "hqporner", "porntube"
    )

    /** Exact adult genre tokens. */
    private val ADULT_GENRE_TOKENS: Set<String> = setOf(
        "porn", "xxx", "adult", "nsfw", "erotic", "erotica", "hentai", "jav",
        "18+", "r18", "pornography", "pornstar", "pornstars", "onlyfans", "fansly",
        "adult movie", "adult movies", "adult-movie", "adult_movie"
    )

    /** Short/ambiguous words that must match on word boundaries. */
    private val ADULT_WORD_BOUNDARY_TOKENS: List<String> = listOf(
        "xxx", "jav", "18+", "r18", "nsfw", "adult", "erotic", "erotica",
        "pornography", "pornstar", "pornstars", "hentai", "hanime"
    )

    /** Unambiguous porn sites/brands matched as plain substrings. */
    private val ADULT_SUBSTRING_TOKENS: List<String> = listOf(
        "porn", "xvideos", "xhamster", "xnxx", "eporner", "spankbang", "hqporner",
        "pornhub", "redtube", "youporn", "tube8", "beeg", "txxx", "vporn",
        "thumbzilla", "brazzers", "bangbros", "naughtyamerica", "realitykings",
        "chaturbate", "stripchat", "bongacams", "livejasmin", "onlyfans", "fansly",
        "rule34", "nhentai", "tnaflix", "xtube", "fapello", "javhd", "javguru",
        "missav", "supjav", "theporndb", "porndb", "stashdb", "dirtyflix",
        "porntrex", "sxyprn", "motherless", "daftsex", "camwhores", "erome",
        "phncdn", "xhcdn", "xvideos-cdn", "xnxx-cdn",
        "gayplus", "gaytube", "cam4"
    )

    /** Known adult content-id prefixes. */
    private val ADULT_ID_PREFIXES: List<String> = listOf(
        "pornhub:", "xvideos:", "xhamster:", "xnxx:", "eporner:", "spankbang:",
        "hqporner:", "porntube:", "xxx:", "porn:", "adult:", "jav:", "hentai:",
        "hanime:", "tpdb:", "stash:", "cam4:"
    )

    /** Adult CDN/site domains used for URL detection. */
    private val ADULT_DOMAINS: List<String> = listOf(
        "pornhub.com", "xvideos.com", "xhamster.com", "xnxx.com", "eporner.com",
        "spankbang.com", "hqporner.com", "redtube.com", "youporn.com", "tube8.com",
        "beeg.com", "txxx.com", "vporn.com", "thumbzilla.com", "brazzers.com",
        "bangbros.com", "naughtyamerica.com", "realitykings.com", "chaturbate.com",
        "stripchat.com", "bongacams.com", "livejasmin.com", "onlyfans.com",
        "fansly.com", "rule34.xxx", "nhentai.net", "tnaflix.com", "xtube.com",
        "fapello.com", "javhd.com", "javguru.com", "missav.com", "supjav.com",
        "theporndb.net", "porndb.me", "stashdb.org", "dirtyflix.com", "porntrex.com",
        "sxyprn.com", "motherless.com", "daftsex.com", "camwhores.tv", "erome.com",
        "phncdn.com", "xhcdn.com", "xvideos-cdn.com", "xnxx-cdn.com",
        "gayplus.app", "gaytube.com", "cam4.com"
    )

    /** Precompiled word-boundary regexes for ambiguous adult tokens. */
    private val ADULT_WORD_REGEXES: List<Regex> = ADULT_WORD_BOUNDARY_TOKENS.map { token ->
        Regex("(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])", RegexOption.IGNORE_CASE)
    }

    /** Precompiled regex used to strip the benign phrase "young adult". */
    private val YOUNG_ADULT_REGEX: Regex =
        Regex("(?<![a-z0-9])young\\s+adult(?![a-z0-9])", RegexOption.IGNORE_CASE)

    /**
     * Index of adult sources derived from the installed addon list.
     *
     * @property adultBaseUrls normalized base URLs of adult addons.
     * @property adultIdPrefixes non-generic id prefixes declared by adult addons.
     */
    data class AdultSourceIndex(
        val adultBaseUrls: Set<String> = emptySet(),
        val adultIdPrefixes: Set<String> = emptySet()
    ) {
        companion object {
            /** Empty index used as a default when no addon context is available. */
            val EMPTY = AdultSourceIndex()
        }
    }

    /**
     * Builds an [AdultSourceIndex] from the provided addons.
     *
     * Only addons for which [isAdultAddon] returns true contribute entries.
     */
    fun buildAdultSourceIndex(addons: List<Addon>): AdultSourceIndex {
        val baseUrls = mutableSetOf<String>()
        val idPrefixes = mutableSetOf<String>()

        for (addon in addons) {
            if (!isAdultAddon(addon)) continue

            normalizeBaseUrl(addon.baseUrl)?.let { baseUrls.add(it) }

            addon.idPrefixes
                .mapNotNull { normalizeIdPrefix(it) }
                .filterNot { it in GENERIC_ID_PREFIXES }
                .forEach { idPrefixes.add(it) }

            addon.resources
                .flatMap { it.idPrefixes.orEmpty() }
                .mapNotNull { normalizeIdPrefix(it) }
                .filterNot { it in GENERIC_ID_PREFIXES }
                .forEach { idPrefixes.add(it) }
        }

        return AdultSourceIndex(
            adultBaseUrls = baseUrls,
            adultIdPrefixes = idPrefixes
        )
    }

    /**
     * Returns true when [type] denotes an adult content type.
     *
     * Normal types such as movie, series, tv, channel, anime or other never match.
     */
    fun isAdultContentType(type: String?): Boolean {
        val normalized = type?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        if (normalized in ADULT_CONTENT_TYPE_TOKENS) return true
        return ADULT_CONTENT_TYPE_SUBSTRINGS.any { normalized.contains(it) }
    }

    /**
     * Returns true when [genre] is an adult genre.
     *
     * The benign phrase "young adult" is explicitly excluded.
     */
    fun isAdultGenre(genre: String?): Boolean {
        val normalized = genre?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        if (normalized == "young adult") return false
        if (normalized in ADULT_GENRE_TOKENS) return true
        return isAdultText(normalized)
    }

    /** Returns true when any genre in [genres] is an adult genre. */
    fun hasAdultGenre(genres: List<String>): Boolean = genres.any { isAdultGenre(it) }

    /**
     * Returns true when [text] contains adult-related tokens.
     *
     * Short/ambiguous tokens are matched on word boundaries; unambiguous porn
     * sites/brands are matched as substrings. The phrase "young adult" is stripped
     * before matching to avoid false positives.
     */
    fun isAdultText(text: String?): Boolean {
        val raw = text?.trim()?.lowercase().orEmpty()
        if (raw.isEmpty()) return false

        val sanitized = YOUNG_ADULT_REGEX.replace(raw, " ")

        if (ADULT_SUBSTRING_TOKENS.any { sanitized.contains(it) }) return true
        if (ADULT_WORD_REGEXES.any { it.containsMatchIn(sanitized) }) return true
        return false
    }

    /**
     * Returns true when [url] points to an adult site or CDN, or contains adult text.
     */
    fun isAdultUrl(url: String?): Boolean {
        val normalized = url?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        if (isAdultText(normalized)) return true
        return ADULT_DOMAINS.any { normalized.contains(it) }
    }

    private fun isAdultCatalogDescriptor(catalog: CatalogDescriptor): Boolean {
        if (isAdultContentType(catalog.apiType)) return true
        if (isAdultContentType(catalog.rawType)) return true
        if (isAdultText(catalog.id)) return true
        if (isAdultText(catalog.name)) return true
        return false
    }

    /**
     * Returns true when [addon] is an adult addon.
     */
    fun isAdultAddon(addon: Addon): Boolean {
        if (addon.behaviorHints?.adult == true) return true
        if (addon.rawTypes.any { isAdultContentType(it) }) return true
        if (isAdultText(addon.id)) return true
        if (isAdultText(addon.name)) return true
        if (isAdultText(addon.displayName)) return true
        if (isAdultText(addon.baseUrl)) return true
        if (isAdultText(addon.description)) return true
        if (addon.catalogs.isNotEmpty() && addon.catalogs.all { isAdultCatalogDescriptor(it) }) {
            return true
        }
        return false
    }

    /**
     * Returns true when [catalog] of [addon] is an adult catalog.
     */
    fun isAdultCatalog(addon: Addon, catalog: CatalogDescriptor): Boolean {
        if (isAdultAddon(addon)) return true
        return isAdultCatalogDescriptor(catalog)
    }

    /**
     * Returns true when the given content/video identifiers refer to adult content.
     */
    fun isAdultContentId(
        contentId: String?,
        videoId: String?,
        index: AdultSourceIndex = AdultSourceIndex.EMPTY
    ): Boolean {
        val ids = listOfNotNull(contentId, videoId)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (ids.isEmpty()) return false

        for (id in ids) {
            if (index.adultIdPrefixes.any { id.startsWith(it) }) return true
            if (ADULT_ID_PREFIXES.any { id.startsWith(it) }) return true
            if (isAdultUrl(id)) return true
        }
        return false
    }

    /**
     * Returns true when [item] is an adult metadata preview.
     */
    fun isAdultMetaPreview(
        item: MetaPreview,
        index: AdultSourceIndex = AdultSourceIndex.EMPTY
    ): Boolean {
        if (isAdultContentType(item.rawType)) return true
        if (hasAdultGenre(item.genres)) return true
        if (isAdultContentId(item.id, null, index)) return true
        if (isAdultUrl(item.poster)) return true
        if (isAdultUrl(item.background)) return true
        return false
    }

    /**
     * Returns true when [progress] refers to adult content.
     */
    fun isAdultWatchProgress(
        progress: WatchProgress,
        index: AdultSourceIndex = AdultSourceIndex.EMPTY
    ): Boolean {
        if (isAdultContentType(progress.contentType)) return true

        val normalizedBaseUrl = normalizeBaseUrl(progress.addonBaseUrl)
        if (normalizedBaseUrl != null && normalizedBaseUrl in index.adultBaseUrls) return true
        if (isAdultUrl(progress.addonBaseUrl)) return true

        if (isAdultContentId(progress.contentId, progress.videoId, index)) return true
        if (isAdultUrl(progress.poster)) return true
        if (isAdultUrl(progress.backdrop)) return true
        if (isAdultUrl(progress.trackingSourceUrl)) return true
        return false
    }

    /**
     * Returns true when [item] is an adult continue-watching entry.
     */
    fun isAdultContinueWatchingItem(
        item: ContinueWatchingItem,
        index: AdultSourceIndex = AdultSourceIndex.EMPTY
    ): Boolean {
        return when (item) {
            is ContinueWatchingItem.InProgress -> {
                if (isAdultWatchProgress(item.progress, index)) return true
                if (hasAdultGenre(item.genres)) return true
                if (isAdultUrl(item.episodeThumbnail)) return true
                false
            }

            is ContinueWatchingItem.NextUp -> {
                val info = item.info
                if (isAdultContentType(info.contentType)) return true
                if (isAdultContentId(info.contentId, info.videoId, index)) return true
                if (hasAdultGenre(info.genres)) return true
                if (isAdultUrl(info.thumbnail)) return true
                if (isAdultUrl(info.poster)) return true
                if (isAdultUrl(info.backdrop)) return true
                false
            }
        }
    }

    /**
     * Normalizes a base URL by trimming, lowercasing and stripping a trailing
     * `/manifest.json` and any trailing slashes.
     */
    private fun normalizeBaseUrl(url: String?): String? {
        val trimmed = url?.trim()?.lowercase().orEmpty()
        if (trimmed.isEmpty()) return null

        var normalized = trimmed
        if (normalized.endsWith("/manifest.json")) {
            normalized = normalized.removeSuffix("/manifest.json")
        }
        normalized = normalized.trimEnd('/')
        return normalized.ifEmpty { null }
    }

    /**
     * Normalizes an id prefix by trimming and lowercasing.
     */
    private fun normalizeIdPrefix(prefix: String?): String? {
        val normalized = prefix?.trim()?.lowercase().orEmpty()
        return normalized.ifEmpty { null }
    }
}
