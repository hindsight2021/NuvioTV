package com.nuvio.tv.retrotv.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.HlsManifest

/**
 * Represents a single HLS media segment window with playhead timing and slate metadata.
 */
data class HlsSegmentWindow(
    val uri: String,
    val startMs: Long,
    val durationMs: Long,
    val title: String? = null,
    val hasCueOutTag: Boolean = false,
    val hasDiscontinuity: Boolean = false
)

/**
 * Pure, R8-safe helpers for detecting Pluto TV unfilled holding slates
 * ("We'll be right back") synced strictly to the ExoPlayer playhead position.
 */
object PlutoCommercialInterceptor {

    /** Known Pluto TV static holding-slate clip IDs observed in live stitcher playlists. */
    private val KNOWN_SLATE_CLIP_IDS: Set<String> = setOf(
        "5ad9b648e738977e2c312131",
        "5db0ad45102b6d0009b2a173",
        "5dc1cb79647a960009184805",
        "5f12136385bccc00070142ed",
        "6042a39e86504b00072a6142"
    )

    /** Path/URI fragments indicating a Pluto TV unfilled holding slate or ad-pod filler. */
    private val SLATE_URI_FRAGMENTS: List<String> = listOf(
        "/pluto_tv_o_and_o/",
        "/o_and_o/",
        "/pluto_bumper",
        "/bumper/",
        "/creative/",
        "/promo/",
        "/slate",
        "will_be_right_back",
        "we_ll_be_right_back",
        "be_right_back",
        "wbrb",
        "ad_pod",
        "/adbreak/",
        "/filler/",
        "/interstitial/",
        "/dai/",
        "/ssai/",
        "stitcher-ad",
        "pluto-ad"
    )

    /** Title fragments (lowercased) that, combined with "pluto", indicate a slate. */
    private val SLATE_TITLE_FRAGMENTS: List<String> = listOf(
        "slate",
        "bumper",
        "right back",
        "commercial",
        "promo"
    )

    /**
     * Returns true when [url] belongs to a Pluto TV live HLS feed.
     */
    fun isPlutoStreamUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return lower.contains("jmp2.uk/plu-") ||
            lower.contains("pluto.tv") ||
            lower.contains("plutotv.net")
    }

    /**
     * Returns true when the playhead segment represents a Pluto TV unfilled holding slate
     * ("We'll be right back") rather than normal episode content.
     */
    fun isPlutoHoldingSlateSegment(
        uri: String,
        title: String? = null,
        hasCueOutTag: Boolean = false
    ): Boolean {
        if (hasCueOutTag) return true

        val lowerUri = uri.lowercase()

        for (id in KNOWN_SLATE_CLIP_IDS) {
            if (lowerUri.contains(id)) return true
        }

        for (fragment in SLATE_URI_FRAGMENTS) {
            if (lowerUri.contains(fragment)) return true
        }

        if (!title.isNullOrBlank()) {
            val lowerTitle = title.lowercase()
            if (lowerTitle.contains("pluto")) {
                for (fragment in SLATE_TITLE_FRAGMENTS) {
                    if (lowerTitle.contains(fragment)) return true
                }
            }
        }

        return false
    }

    /**
     * Finds the segment covering [playheadPositionMs] within [segments].
     * Uses a tight boundary tolerance so playhead-synced detection never fires early
     * while HLS buffers ahead.
     */
    fun resolvePlayheadSegment(
        segments: List<HlsSegmentWindow>,
        playheadPositionMs: Long
    ): HlsSegmentWindow? {
        if (segments.isEmpty() || playheadPositionMs < 0L) return null

        val toleranceMs = 150L
        for (segment in segments) {
            val start = segment.startMs
            val end = start + segment.durationMs
            if (playheadPositionMs >= start - toleranceMs && playheadPositionMs < end + toleranceMs) {
                return segment
            }
        }
        return null
    }

    /**
     * Extracts playhead segment windows from a Media3 [HlsManifest].
     */
    @OptIn(UnstableApi::class)
    fun extractSegmentWindowsFromManifest(manifest: Any?): List<HlsSegmentWindow> {
        if (manifest !is HlsManifest) return emptyList()

        val mediaPlaylist = manifest.mediaPlaylist
        val segments = mediaPlaylist.segments
        if (segments.isEmpty()) return emptyList()

        val playlistHasCueOut = mediaPlaylist.tags.any { tag ->
            tag.contains("EXT-X-CUE-OUT", ignoreCase = true) ||
                tag.contains("SCTE35-OUT", ignoreCase = true)
        }

        val result = ArrayList<HlsSegmentWindow>(segments.size)
        var prevDiscSeq = segments[0].relativeDiscontinuitySequence
        for (i in segments.indices) {
            val segment = segments[i]
            val startMs = segment.relativeStartTimeUs / 1000L
            val durationMs = segment.durationUs / 1000L
            val uri = segment.url
            val title = segment.title.takeIf { it.isNotBlank() }
            val discChanged = i > 0 && segment.relativeDiscontinuitySequence != prevDiscSeq
            prevDiscSeq = segment.relativeDiscontinuitySequence

            val segCueOut = segment.hasGapTag || (playlistHasCueOut && discChanged)
            result.add(
                HlsSegmentWindow(
                    uri = uri,
                    startMs = startMs,
                    durationMs = durationMs,
                    title = title,
                    hasCueOutTag = segCueOut,
                    hasDiscontinuity = discChanged || segment.hasGapTag
                )
            )
        }
        return result
    }
}

/**
 * Debounces slate detection ticks into a stable commercial-break state.
 * Requires [enterTicksRequired] consecutive slate ticks to enter a commercial break and
 * [exitTicksRequired] consecutive non-slate ticks to snap back to the live show immediately.
 */
class PlutoSlateDebounceTracker(
    private val enterTicksRequired: Int = 2,
    private val exitTicksRequired: Int = 1
) {
    private var inCommercialBreak: Boolean = false
    private var slateStreak: Int = 0
    private var nonSlateStreak: Int = 0

    val isInBreak: Boolean get() = inCommercialBreak

    fun onTick(isSlateNow: Boolean): Boolean {
        if (isSlateNow) {
            slateStreak++
            nonSlateStreak = 0
            if (!inCommercialBreak && slateStreak >= enterTicksRequired) {
                inCommercialBreak = true
            }
        } else {
            nonSlateStreak++
            slateStreak = 0
            if (inCommercialBreak && nonSlateStreak >= exitTicksRequired) {
                inCommercialBreak = false
            }
        }
        return inCommercialBreak
    }

    fun reset() {
        inCommercialBreak = false
        slateStreak = 0
        nonSlateStreak = 0
    }
}
