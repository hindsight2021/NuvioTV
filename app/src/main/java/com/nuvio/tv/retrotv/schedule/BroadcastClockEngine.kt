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
        timeZone: TimeZone = TimeZone.getDefault()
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
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean = when (mode) {
        RetroSeasonMode.AUTO -> isHolidaySeason(nowMs, timeZone)
        RetroSeasonMode.HOLIDAY -> true
        RetroSeasonMode.CLASSIC -> false
    }

    fun resolveNow(
        channel: RetroChannel,
        nowMs: Long = System.currentTimeMillis(),
        deadYoutubeIds: Set<String> = emptySet()
    ): ScheduledBroadcastSlot? {
        val playable = playableClips(channel, deadYoutubeIds)
        if (playable.isEmpty()) return null

        val durations = playable.map { clipDurationMs(it) }
        val totalDurationMs = durations.sum()
        if (totalDurationMs <= 0L) return null

        val channelSeedOffsetMs =
            (channel.id.hashCode().toLong() and SEED_MASK) * SEED_MULTIPLIER
        val positionMs = Math.floorMod(nowMs + channelSeedOffsetMs, totalDurationMs)

        var accumulated = 0L
        for (index in playable.indices) {
            val duration = durations[index]
            val clipEnd = accumulated + duration
            if (positionMs < clipEnd) {
                val seekPositionMs = positionMs - accumulated
                val remainingMs = duration - seekPositionMs
                val nextIndex = (index + 1) % playable.size
                return ScheduledBroadcastSlot(
                    clip = playable[index],
                    clipIndex = index,
                    seekPositionMs = seekPositionMs,
                    remainingMs = remainingMs,
                    nextClip = playable[nextIndex]
                )
            }
            accumulated = clipEnd
        }

        val lastIndex = playable.lastIndex
        return ScheduledBroadcastSlot(
            clip = playable[lastIndex],
            clipIndex = lastIndex,
            seekPositionMs = 0L,
            remainingMs = durations[lastIndex],
            nextClip = playable[0]
        )
    }

    fun resolveNextAfter(
        channel: RetroChannel,
        currentClipIndex: Int,
        deadYoutubeIds: Set<String> = emptySet()
    ): RetroClip? {
        val playable = playableClips(channel, deadYoutubeIds)
        if (playable.isEmpty()) return null
        val nextIndex = Math.floorMod(currentClipIndex + 1, playable.size)
        return playable[nextIndex]
    }

    private fun playableClips(
        channel: RetroChannel,
        deadYoutubeIds: Set<String>
    ): List<RetroClip> {
        if (channel.clips.isEmpty()) return emptyList()
        if (deadYoutubeIds.isEmpty()) return channel.clips
        val filtered = channel.clips.filter { it.youtubeId !in deadYoutubeIds }
        return filtered.ifEmpty { channel.clips }
    }

    private fun clipDurationMs(clip: RetroClip): Long =
        (clip.durationSec.toLong() * 1000L).coerceAtLeast(MIN_CLIP_DURATION_MS)
}
