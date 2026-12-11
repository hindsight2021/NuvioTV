package com.nuvio.tv.retrotv.schedule

import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroClip
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.model.ScheduledBroadcastSlot
import java.util.Calendar
import java.util.TimeZone

/**
 * Deterministic 24/7 broadcast clock engine.
 *
 * Maps wall-clock time onto each channel's lineup so tuning into any channel drops you
 * mid-broadcast just like real 1990s television. Also manages automatic Nov 15 – Jan 5
 * holiday seasonal dial switching.
 */
object BroadcastClockEngine {

    private const val MIN_CLIP_DURATION_MS = 1000L
    private const val SEED_MULTIPLIER = 137L
    private const val SEED_MASK = 0x7FFFFFFFL

    /**
     * Returns true from November 15 through January 5 inclusive,
     * automatically switching back to normal classic TV on January 6.
     */
    fun isHolidaySeason(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getTimeZone("America/Moncton")
    ): Boolean {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        val month = calendar.get(Calendar.MONTH)
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)

        return when (month) {
            Calendar.NOVEMBER -> dayOfMonth >= 15
            Calendar.DECEMBER -> true
            Calendar.JANUARY -> dayOfMonth <= 5
            else -> false
        }
    }

    fun isHolidayActive(
        mode: RetroSeasonMode,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getTimeZone("America/Moncton")
    ): Boolean = when (mode) {
        RetroSeasonMode.AUTO -> isHolidaySeason(nowMs, timeZone)
        RetroSeasonMode.HOLIDAY -> true
        RetroSeasonMode.CLASSIC -> false
    }

    /**
     * Canonical clock: the timeline is built from the ORIGINAL clip list (never filtered by
     * availability) so dead clips never shift the schedule. Dead clips are still returned as the
     * now-playing slot; callers resolve availability separately. [clipIndex] is the ORIGINAL index.
     */
    fun resolveNow(
        channel: RetroChannel,
        nowMs: Long = System.currentTimeMillis(),
        @Suppress("UNUSED_PARAMETER") deadYoutubeIds: Set<String> = emptySet()
    ): ScheduledBroadcastSlot? {
        val clips = channel.clips
        if (clips.isEmpty()) return null

        val durations = clips.map { clipDurationMs(it) }
        val totalDurationMs = durations.sum()
        if (totalDurationMs <= 0L) return null

        val channelSeedOffsetMs =
            (channel.id.hashCode().toLong() and SEED_MASK) * SEED_MULTIPLIER
        val positionMs = Math.floorMod(nowMs + channelSeedOffsetMs, totalDurationMs)

        var accumulated = 0L
        for (index in clips.indices) {
            val duration = durations[index]
            val clipEnd = accumulated + duration
            if (positionMs < clipEnd) {
                val seekPositionMs = positionMs - accumulated
                val remainingMs = duration - seekPositionMs
                val nextIndex = (index + 1) % clips.size
                return ScheduledBroadcastSlot(
                    clip = clips[index],
                    clipIndex = index,
                    seekPositionMs = seekPositionMs,
                    remainingMs = remainingMs,
                    nextClip = clips[nextIndex]
                )
            }
            accumulated = clipEnd
        }

        val lastIndex = clips.lastIndex
        return ScheduledBroadcastSlot(
            clip = clips[lastIndex],
            clipIndex = lastIndex,
            seekPositionMs = 0L,
            remainingMs = durations[lastIndex],
            nextClip = clips[0]
        )
    }

    /**
     * Returns the first non-dead clip strictly after [currentClipIndex] (original index),
     * wrapping around. Returns null when every clip is dead.
     */
    fun resolveNextAfter(
        channel: RetroChannel,
        currentClipIndex: Int,
        deadYoutubeIds: Set<String> = emptySet()
    ): RetroClip? {
        val clips = channel.clips
        if (clips.isEmpty()) return null
        val size = clips.size
        val start = Math.floorMod(currentClipIndex, size)
        for (step in 1..size) {
            val candidate = clips[(start + step) % size]
            if (candidate.youtubeId !in deadYoutubeIds) return candidate
        }
        return null
    }

    private fun clipDurationMs(clip: RetroClip): Long =
        (clip.durationSec.toLong() * 1000L).coerceAtLeast(MIN_CLIP_DURATION_MS)
}
