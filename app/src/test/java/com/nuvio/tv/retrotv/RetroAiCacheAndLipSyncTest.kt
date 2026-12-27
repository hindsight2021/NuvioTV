package com.nuvio.tv.retrotv

import com.nuvio.tv.retrotv.cache.RetroAiChannelCache
import com.nuvio.tv.retrotv.ui.fake.LipSyncMouthEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RetroAiCacheAndLipSyncTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `ai channel cache persists json atomically checks freshness and resolves cached audio with LRU cap`() = runTest {
        val cache = RetroAiChannelCache(tempFolder.newFolder("ai_cache"), registerGlobal = true)

        // JSON persistence round-trip
        val json = """{"live":true,"station_name":"KNN • KINGSCLEAR NEWS"}"""
        cache.writeJson("knn", json, nowMs = 10_000L)
        val readBack = cache.readJson("knn")
        assertNotNull(readBack)
        assertEquals(json, readBack!!.body)
        assertEquals(10_000L, readBack.savedAtMs)

        // Freshness check
        assertTrue(cache.isFresh(savedAtMs = 10_000L, ttlMs = 60_000L, nowMs = 50_000L))
        assertFalse(cache.isFresh(savedAtMs = 10_000L, ttlMs = 60_000L, nowMs = 80_000L))

        // Audio resolution: uncached returns original URL, cached >= 4KB returns local absolute file path
        val audioUrl = "http://192.168.1.31:8080/api/lan/retrotv/knn/narration.mp3?h=2026-12-27-H12"
        assertEquals(audioUrl, cache.resolvePlayableAudioSource(audioUrl))
        assertEquals(audioUrl, RetroAiChannelCache.resolvePlayableAudioSourceFast(audioUrl))

        val targetFile = cache.audioFileFor(audioUrl)
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(ByteArray(8192) { 0x42 })
        assertTrue(cache.isAudioCached(audioUrl))
        assertEquals(targetFile.absolutePath, cache.resolvePlayableAudioSource(audioUrl))
        assertEquals(targetFile.absolutePath, RetroAiChannelCache.resolvePlayableAudioSourceFast(audioUrl))

        // LRU eviction trims oldest audio files when over cap
        val secondUrl = "http://192.168.1.31:8080/api/lan/retrotv/weather/narration.mp3"
        val secondFile = cache.audioFileFor(secondUrl)
        secondFile.writeBytes(ByteArray(8192) { 0x43 })
        targetFile.setLastModified(1_000L)
        secondFile.setLastModified(9_000L)

        cache.enforceAudioLruCap(maxBytes = 10_000L)
        assertFalse("Oldest cached audio should be evicted by LRU", targetFile.exists())
        assertTrue("Newest cached audio should remain", secondFile.exists())
    }

    @Test
    fun `lip sync mouth engine closes lips on pauses opens crisply on speech and modulates articulation speed`() {
        val engine = LipSyncMouthEngine()
        // 20 fps: 10 frames silence (500ms intro jingle), 10 frames active open speech, 12 frames pause
        val frames = "0000000000" + "1242124221" + "000000000000"
        val choreo = "BBBBBBBBBB" + "NNEEENNENN" + "BBBBBBBBBBBB"

        // During intro silence (200ms -> index 4, consecutive zeros = 10)
        val introFrame = engine.step(
            isActivelySpeaking = true,
            lipSyncFrames = frames,
            lipSyncFps = 20,
            lipSyncChoreo = choreo,
            audioPositionMs = 200L,
            animTimeSec = 0.2f,
            dtSec = 0.05f
        )
        assertTrue("Mouth must recognize intro jingle silence", introFrame.isSilencePause)
        assertTrue("Speaking video should pause during long silence", introFrame.pauseSpeakingVideo)
        assertTrue("Speak blend must stay near 0 during silence", introFrame.speakBlend < 0.05f)

        // Advance into emphatic active speech (600ms -> index 12 -> '4' / 'E')
        var speechFrame = introFrame
        repeat(6) { i ->
            speechFrame = engine.step(
                isActivelySpeaking = true,
                lipSyncFrames = frames,
                lipSyncFps = 20,
                lipSyncChoreo = choreo,
                audioPositionMs = 560L + i * 25L,
                animTimeSec = 0.6f + i * 0.025f,
                dtSec = 0.025f
            )
        }
        assertFalse("Mouth must be active during speech", speechFrame.isSilencePause)
        assertFalse("Speaking video must run during active speech", speechFrame.pauseSpeakingVideo)
        assertTrue("Fast 45ms attack should open mouth quickly (>0.75)", speechFrame.speakBlend > 0.75f)
        assertTrue("Articulation speed should rise on active syllables (>0.95x)", speechFrame.articulationSpeed > 0.95f)
        assertTrue("Emphasis choreo 'E' should produce subtle nod (>0px, <=1.8px)", speechFrame.emphasisNodPx in 0.05f..1.8f)

        // Advance into post-sentence pause (1150ms -> index 23, consecutive zeros = 12)
        var pauseFrame = speechFrame
        repeat(10) { i ->
            pauseFrame = engine.step(
                isActivelySpeaking = true,
                lipSyncFrames = frames,
                lipSyncFps = 20,
                lipSyncChoreo = choreo,
                audioPositionMs = 1100L + i * 35L,
                animTimeSec = 1.2f + i * 0.035f,
                dtSec = 0.035f
            )
        }
        assertTrue("Post-sentence silence must trigger pause closure", pauseFrame.isSilencePause)
        assertTrue("Mouth blend should close smoothly below 0.20 during pause", pauseFrame.speakBlend < 0.20f)
    }

    @Test
    fun `lip sync fallback inserts natural breath pauses when envelope is empty`() {
        val engine = LipSyncMouthEngine()
        var sawActive = false
        var sawBreathPause = false

        // Simulate 3.5 seconds of speaking with empty lipSyncFrames
        for (step in 0 until 70) {
            val f = engine.step(
                isActivelySpeaking = true,
                lipSyncFrames = "",
                lipSyncFps = 20,
                lipSyncChoreo = "",
                audioPositionMs = null,
                animTimeSec = step * 0.05f,
                dtSec = 0.05f
            )
            if (!f.isSilencePause && f.speakBlend > 0.5f) sawActive = true
            if (f.isSilencePause && f.choreo == 'B') sawBreathPause = true
        }

        assertTrue("Fallback must articulate during active phrase", sawActive)
        assertTrue("Fallback must close mouth for natural breath pauses", sawBreathPause)
    }
}
