package com.nuvio.tv.retrotv.playback

import com.nuvio.tv.retrotv.model.RetroClip
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.data.trailer.TrailerPlaybackSource

/**
 * Pure playback candidate selection policy for the Retro TV player.
 *
 * Produces a finite rotation through the original clip indices, starting at
 * [primaryIndex], visiting each distinct youtubeId at most once, skipping any
 * clip whose youtubeId is in [deadIds], and returning at most [limit] indices.
 */
internal object RetroPlaybackPolicy {

    fun directSource(kind: RetroChannelKind, clip: RetroClip): TrailerPlaybackSource? {
        return if (kind == RetroChannelKind.HLS_LIVE && !clip.streamUrl.isNullOrBlank()) {
            TrailerPlaybackSource(videoUrl = clip.streamUrl, audioUrl = null)
        } else {
            null
        }
    }

    fun candidateIndices(
        clips: List<RetroClip>,
        primaryIndex: Int,
        deadIds: Set<String>,
        limit: Int = 5
    ): List<Int> {
        if (clips.isEmpty() || limit <= 0) return emptyList()
        val size = clips.size
        val start = ((primaryIndex % size) + size) % size
        val seenIds = HashSet<String>()
        val result = ArrayList<Int>(minOf(limit, size))
        for (offset in 0 until size) {
            val index = (start + offset) % size
            val clip = clips[index]
            if (clip.youtubeId in deadIds) continue
            if (!seenIds.add(clip.youtubeId)) continue
            result.add(index)
            if (result.size >= limit) break
        }
        return result
    }
}
