package com.nuvio.tv.ui.screens.player

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerStallWatchdogPolicyTest {

    private fun fullBufferStall(
        playheadMs: Long = 255_630L,
        isInitialLoad: Boolean = false,
        lastRebuildPositionMs: Long? = null,
        isInBackground: Boolean = false,
        stalledForMs: Long = PlayerRuntimeController.STALL_WATCHDOG_THRESHOLD_MS,
    ) = PlayerStallWatchdogPolicy.evaluate(
        PlayerStallWatchdogPolicy.Input(
            bufferedPositionMs = playheadMs + 26_110L,
            playheadMs = playheadMs,
            durationMs = 6_509_408L,
            stalledForMs = stalledForMs,
            isInBackground = isInBackground,
            isLoading = false,
            isInitialLoad = isInitialLoad,
            lastRebuildPositionMs = lastRebuildPositionMs,
        ),
    )

    @Test
    fun `rebuilds in place instead of skipping ahead when the buffer is full`() {
        assertEquals(PlayerStallWatchdogPolicy.Decision.RebuildPlayer(255_630L), fullBufferStall())
        assertEquals(
            PlayerStallWatchdogPolicy.Decision.RebuildPlayer(255_630L),
            fullBufferStall(isInitialLoad = true),
        )
    }

    @Test
    fun `full buffer waits for the threshold and for the foreground`() {
        assertEquals(PlayerStallWatchdogPolicy.Decision.KeepWaiting, fullBufferStall(stalledForMs = 14_999L))
        assertEquals(PlayerStallWatchdogPolicy.Decision.ResetTimer, fullBufferStall(isInBackground = true))
    }

    @Test
    fun `rebuilds once per position`() {
        assertEquals(
            PlayerStallWatchdogPolicy.Decision.SkipAlreadyRebuilt,
            fullBufferStall(lastRebuildPositionMs = 254_000L),
        )
        assertEquals(
            PlayerStallWatchdogPolicy.Decision.RebuildPlayer(255_630L),
            fullBufferStall(lastRebuildPositionMs = 60_000L),
        )
    }

    @Test
    fun `a slow initial load keeps waiting and never skips ahead`() {
        listOf(C.TIME_UNSET to 0L, 120_000L to 0L, 120_000L to 45_000L).forEach { (durationMs, bufferedMs) ->
            assertEquals(
                PlayerStallWatchdogPolicy.Decision.KeepWaiting,
                PlayerStallWatchdogPolicy.evaluate(
                    PlayerStallWatchdogPolicy.Input(
                        bufferedPositionMs = bufferedMs,
                        playheadMs = 0L,
                        durationMs = durationMs,
                        stalledForMs = 60_000L,
                        isInitialLoad = true,
                    ),
                ),
            )
        }
    }
}
