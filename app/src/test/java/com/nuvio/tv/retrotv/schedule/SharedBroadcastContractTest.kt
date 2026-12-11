package com.nuvio.tv.retrotv.schedule

import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroClip
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SharedBroadcastContractTest {

    @Test
    fun sharedVectorsMatchRealEngine() {
        val fixture = findFixture()
        assertTrue("Fixture not found", fixture != null)
        val root = JSONObject(fixture!!.readText())
        val cases = root.getJSONArray("schedule_cases")
        assertTrue("No schedule cases", cases.length() > 0)

        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            val channelJson = case.getJSONObject("channel")
            val clipsJson = channelJson.getJSONArray("clips")
            val clips = ArrayList<RetroClip>()
            for (j in 0 until clipsJson.length()) {
                val c = clipsJson.getJSONObject(j)
                clips.add(
                    RetroClip(
                        youtubeId = c.getString("youtube_id"),
                        title = "",
                        durationSec = c.getInt("duration_sec")
                    )
                )
            }
            val channel = RetroChannel(
                id = channelJson.getString("id"),
                number = 1,
                callSign = "TEST",
                name = "Test",
                tagline = "",
                category = "Test",
                accentHex = 0L,
                kind = RetroChannelKind.YOUTUBE,
                clips = clips
            )
            val nowMs = case.getLong("now_ms")
            val deadIds = HashSet<String>()
            val deadJson = case.optJSONArray("dead_ids")
            if (deadJson != null) {
                for (k in 0 until deadJson.length()) deadIds.add(deadJson.getString(k))
            }

            val result = BroadcastClockEngine.resolveNow(channel, nowMs, deadIds)

            if (case.isNull("expected")) {
                assertNull("$name: expected null", result)
            } else {
                assertNotNull("$name: expected non-null", result)
                val exp = case.getJSONObject("expected")
                assertEquals("$name: clipIndex", exp.getInt("clip_index"), result!!.clipIndex)
                assertEquals("$name: youtubeId", exp.getString("youtube_id"), result.clip.youtubeId)
                assertEquals("$name: seekMs", exp.getLong("seek_ms"), result.seekPositionMs)
                assertEquals("$name: remainingMs", exp.getLong("remaining_ms"), result.remainingMs)
                assertEquals("$name: nextYoutubeId", exp.getString("next_youtube_id"), result.nextClip?.youtubeId)
            }
        }
    }

    private fun findFixture(): File? {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, "retrotv-contract/schedule-v1.json")
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        return null
    }
}