package com.nuvio.tv.ui.screens.player

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.tv.R
import com.nuvio.tv.core.sound.AudioFeedbackManager
import com.nuvio.tv.core.sound.PlaybackSoundAction
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executor

class PlaybackStabilityFixesTest {

    private companion object {
        const val MB = 1024L * 1024L
        const val MIN_BUFFER_BYTES = 32 * 1024 * 1024
        const val MAX_BUFFER_BYTES = 96 * 1024 * 1024
    }

    @Test
    fun `computeStockLoadControlTargetBufferBytes returns min for zero heap`() {
        assertEquals(MIN_BUFFER_BYTES, computeStockLoadControlTargetBufferBytes(0L))
    }

    @Test
    fun `computeStockLoadControlTargetBufferBytes returns min for negative heap`() {
        assertEquals(MIN_BUFFER_BYTES, computeStockLoadControlTargetBufferBytes(-1L))
        assertEquals(MIN_BUFFER_BYTES, computeStockLoadControlTargetBufferBytes(-512L * MB))
    }

    @Test
    fun `computeStockLoadControlTargetBufferBytes clamps 128MB heap to min`() {
        assertEquals(MIN_BUFFER_BYTES, computeStockLoadControlTargetBufferBytes(128L * MB))
    }

    @Test
    fun `computeStockLoadControlTargetBufferBytes returns 25 percent for 256MB heap`() {
        assertEquals(64 * 1024 * 1024, computeStockLoadControlTargetBufferBytes(256L * MB))
    }

    @Test
    fun `computeStockLoadControlTargetBufferBytes clamps 512MB heap to max`() {
        assertEquals(MAX_BUFFER_BYTES, computeStockLoadControlTargetBufferBytes(512L * MB))
    }

    @Test
    fun `computeStockLoadControlTargetBufferBytes clamps 1024MB heap to max`() {
        assertEquals(MAX_BUFFER_BYTES, computeStockLoadControlTargetBufferBytes(1024L * MB))
    }

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private val queuedRunnables = mutableListOf<Runnable>()
    private val soundInvocations = mutableListOf<Pair<Int, Float>>()

    @Before
    fun setUp() {
        context = mockk(relaxed = true)
        prefs = mockk(relaxed = true)

        every { context.getSharedPreferences(any(), any()) } returns prefs
        every { prefs.getBoolean(AudioFeedbackManager.PREF_PLAYBACK_SOUNDS_ENABLED, any()) } returns true
        every { prefs.getBoolean(AudioFeedbackManager.PREF_REMOTE_CLICK_ENABLED, any()) } returns true

        queuedRunnables.clear()
        soundInvocations.clear()

        AudioFeedbackManager.executorOverrideForTesting = Executor { runnable ->
            queuedRunnables.add(runnable)
        }
        AudioFeedbackManager.soundPlayerOverrideForTesting = { rawRes, volume ->
            soundInvocations.add(rawRes to volume)
        }
    }

    @After
    fun tearDown() {
        AudioFeedbackManager.executorOverrideForTesting = null
        AudioFeedbackManager.soundPlayerOverrideForTesting = null
        queuedRunnables.clear()
        soundInvocations.clear()
    }

    @Test
    fun `playPlaybackAction returns immediately without invoking sound player`() {
        AudioFeedbackManager.playPlaybackAction(context, PlaybackSoundAction.STOP)

        assertEquals(0, soundInvocations.size)
        assertEquals(1, queuedRunnables.size)
    }

    @Test
    fun `running queued runnable invokes sound player once with stop sound`() {
        AudioFeedbackManager.playPlaybackAction(context, PlaybackSoundAction.STOP)

        assertEquals(0, soundInvocations.size)
        assertEquals(1, queuedRunnables.size)

        queuedRunnables.removeAt(0).run()

        assertEquals(1, soundInvocations.size)
        assertEquals(R.raw.sound_playback_stop, soundInvocations[0].first)
        assertTrue(soundInvocations[0].second > 0f)
    }
}
