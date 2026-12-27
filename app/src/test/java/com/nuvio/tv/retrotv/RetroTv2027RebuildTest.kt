package com.nuvio.tv.retrotv

import com.nuvio.tv.retrotv.hindsight.HindsightClubPolicy
import com.nuvio.tv.retrotv.hindsight.HindsightPlaylistCandidate
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.registry.RetroContentType
import com.nuvio.tv.retrotv.registry.RetroSourceAvailability
import com.nuvio.tv.retrotv.registry.RetroSourceRecord
import com.nuvio.tv.retrotv.registry.RetroSourceRegistry
import com.nuvio.tv.retrotv.schedule.RetroScheduleEngine
import com.nuvio.tv.retrotv.seeds.RetroChannelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RetroTv2027RebuildTest {

    private val atlanticTz: TimeZone = TimeZone.getTimeZone("America/Halifax")

    private fun atlanticMs(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(atlanticTz).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    @Test
    fun `classic dial matches exact 2027 target slots with zero duplicates and preserved stable IDs`() {
        val dial = RetroChannelCatalog.buildDial(RetroSeasonMode.CLASSIC)

        // Zero duplicate channel numbers and zero duplicate channel IDs
        assertEquals("Duplicate channel numbers detected", dial.size, dial.map { it.number }.distinct().size)
        assertEquals("Duplicate channel IDs detected", dial.size, dial.map { it.id }.distinct().size)

        // Exact Section 1.1 target slots
        val expected = mapOf(
            24 to ("SIT90" to "retro_best_90s_sitcoms"),
            25 to ("WARP" to "retro_timewarp"),
            26 to ("MIX90" to "retro_nostalgia_mix"),
            27 to ("KIDS8" to "retro_kids80"),
            28 to ("SHOP" to "retro_info"),
            29 to ("PAINT" to "retro_bobross"),
            30 to ("AFTER" to "retro_afterhours"),
            31 to ("MUPP" to "retro_muppets"),
            32 to ("AS97" to "retro_ytv"),
            33 to ("TOON9" to "retro_90s_toons"),
            34 to ("CANAD" to "retro_heritage"),
            35 to ("AI-TV" to "retro_ai_tv"),
            36 to ("VAULT" to "retro_commercials"),
            38 to ("BACK" to "retro_backlot"),
            39 to ("NIGHT" to "retro_midnight_society"),
            40 to ("MALL" to "retro_the_mall"),
            42 to ("SICK" to "retro_sick_day"),
            43 to ("SITCOMV" to "retro_sitcomverse"),
            45 to ("DJH" to "retro_hindsight_club"),
            46 to ("VRENT" to "retro_video_rental"),
            47 to ("BLOOP" to "retro_bloop"),
            48 to ("NFB" to "retro_nfb_vault"),
            93 to ("ZERO" to "retro_channel_zero"),
            94 to ("OTHER" to "retro_other_channel")
        )
        expected.forEach { (chNum, pair) ->
            val ch = dial.firstOrNull { it.number == chNum }
            assertNotNull("Missing CH $chNum (${pair.first})", ch)
            assertEquals("CH $chNum callSign mismatch", pair.first, ch!!.callSign)
            assertEquals("CH $chNum stable ID mismatch", pair.second, ch.id)
        }

        // CH 45 is native HINDSIGHT_CLUB
        assertEquals(RetroChannelKind.HINDSIGHT_CLUB, dial.first { it.number == 45 }.kind)

        // Excluded concepts strictly absent
        val forbiddenIds = setOf("retro_degrassi", "retro_reboot", "retro_insert_coin", "retro_retrostrange", "retro_future_99")
        assertTrue(dial.none { it.id in forbiddenIds })
        assertTrue(dial.none { it.name.contains("Insert Coin", ignoreCase = true) || it.name.contains("Future '99", ignoreCase = true) })

        // Preserved ordinary channels untouched
        assertEquals("DUCKT", dial.first { it.number == 9 }.callSign)
        assertEquals("TOONM", dial.first { it.number == 19 }.callSign)
        assertEquals("MEN24", dial.first { it.number == 37 }.callSign)
        assertEquals("HEART", dial.first { it.number == 41 }.callSign)
        assertEquals("CAN90", dial.first { it.number == 44 }.callSign)
        assertEquals("TOONS", dial.first { it.number == 62 }.callSign)
        assertEquals("MTV90", dial.first { it.number == 87 }.callSign)
        assertEquals("DISNY", dial.first { it.number == 92 }.callSign)
        assertEquals("VCR 1", dial.first { it.number == 98 }.callSign)
        assertEquals("BEAU", dial.first { it.number == 99 }.callSign)
        assertEquals(RetroChannelKind.HIDDEN_100, dial.first { it.number == 100 }.kind)
        assertEquals(108, dial.last().number)
        assertEquals("BOF-X", dial.first { it.number == 95 }.callSign)
        assertEquals("PPV-1", dial.first { it.number == 96 }.callSign)
        assertEquals("PPV-2", dial.first { it.number == 97 }.callSign)
        assertEquals("BRIT", dial.first { it.number == 101 }.callSign)
        assertEquals("VPOP", dial.first { it.number == 108 }.callSign)
    }

    @Test
    fun `classic dial has zero Christmas leaks while holiday dial preserves all archived Xmas pools`() {
        val classic = RetroChannelCatalog.buildDial(RetroSeasonMode.CLASSIC)
        assertTrue("No channel should be flagged isHoliday on Classic dial", classic.none { it.isHoliday })

        val leaks = mutableListOf<String>()
        classic.forEach { ch ->
            ch.clips.forEach { clip ->
                if (RetroSourceRegistry.isChristmasContent(clip.title)) {
                    leaks += "CH ${ch.formattedNumber} ${ch.callSign}: ${clip.youtubeId} — ${clip.title}"
                }
            }
        }
        assertTrue("Christmas content leaked into Classic dial:\n${leaks.joinToString("\n")}", leaks.isEmpty())

        // Ambiguous non-Christmas titles stay intact
        val disny = classic.first { it.number == 92 }
        assertTrue("Principal Takes A Holiday must NOT be falsely removed", disny.clips.any { it.youtubeId == "_nCpUpF5Xzk" })
        assertFalse("Disney Holiday Spectacular must be moved out of Classic DISNY", disny.clips.any { it.youtubeId == "p8r4zeCfb1Y" })

        // Sailor Moon removed from non-anime channels (CH 33 & CH 62), kept on CH 19 TOONM
        val toon9 = classic.first { it.number == 33 }
        val toons = classic.first { it.number == 62 }
        val toonm = classic.first { it.number == 19 }
        assertTrue(toon9.clips.none { it.title.contains("Sailor Moon", ignoreCase = true) })
        assertTrue(toons.clips.none { it.title.contains("Sailor Moon", ignoreCase = true) })
        assertTrue(toonm.clips.any { it.title.contains("Sailor Moon", ignoreCase = true) })

        // Holiday dial preserves all archived Xmas pools intact
        val holiday = RetroChannelCatalog.buildDial(RetroSeasonMode.HOLIDAY)
        assertTrue("Holiday dial should preserve >= 14 holiday channels", holiday.count { it.isHoliday } >= 14)
        val holidayIds = holiday.flatMap { it.clips }.map { it.youtubeId }.toSet()
        listOf("zWYndh3GmVM", "wmDH9x_YT-s", "wwyQCicSwFY", "wy2dkDgO7sY", "WFTnGCzlV4c", "50mhYBMHBfk", "PmlotNx0Vfo", "p8r4zeCfb1Y", "DTXRhN14rAk").forEach { xmasId ->
            assertTrue("Archived Xmas clip $xmasId must remain in Holiday Dial", xmasId in holidayIds)
        }
    }

    @Test
    fun `new 2027 archive channels meet 12-hour unique playable floor and core title requirements`() {
        val classic = RetroChannelCatalog.buildDial(RetroSeasonMode.CLASSIC)
        val registry = RetroSourceRegistry()
        classic.forEach { registry.registerChannelClips(it) }

        val floorChannels = listOf(25, 31, 32, 33, 38, 39, 40, 42, 43, 46, 47, 48)
        floorChannels.forEach { chNum ->
            val ch = classic.first { it.number == chNum }
            val audit = registry.auditChannel(
                ch.id,
                ch.callSign,
                ch.clips.map { "yt:${it.youtubeId}" }
            )
            assertFalse("CH $chNum (${ch.callSign}) must have zero seasonal leaks", audit.hasSeasonalLeak)
            assertTrue(
                "CH $chNum (${ch.callSign}) unique hours (${String.format("%.2f", audit.uniquePlayableHours)}h) below 12h launch floor",
                audit.uniquePlayableHours >= 12.0
            )
        }

        // Core nostalgia titles explicitly verified
        val as97 = classic.first { it.number == 32 }
        assertTrue("AS97 must include Animaniacs", as97.clips.any { it.title.contains("Animaniacs", ignoreCase = true) })
        assertTrue("AS97 must include Pinky and the Brain", as97.clips.any { it.title.contains("Pinky and the Brain", ignoreCase = true) })

        val night = classic.first { it.number == 39 }
        assertTrue("MIDNIGHT SOCIETY must include Goosebumps", night.clips.any { it.title.contains("Goosebumps", ignoreCase = true) })
        assertTrue("MIDNIGHT SOCIETY must include Are You Afraid of the Dark?", night.clips.any { it.title.contains("Are You Afraid", ignoreCase = true) })

        val nfb = classic.first { it.number == 48 }
        assertTrue("NFB VAULT must have >= 80 verified films (actual=${nfb.clips.size})", nfb.clips.size >= 80)
        assertTrue("NFB VAULT must include Blackfly", nfb.clips.any { it.youtubeId == "f389hIxZAOc" })
        assertTrue("NFB VAULT must include Special Delivery", nfb.clips.any { it.youtubeId == "IaFi3DCHjak" })
    }

    @Test
    fun `source registry deduplicates quarantines filters and persists via reflection-free JSON`() {
        val reg = RetroSourceRegistry()
        val r1 = RetroSourceRecord(
            canonicalId = "yt:f389hIxZAOc",
            provider = "youtube",
            contentType = RetroContentType.FULL_EPISODE,
            title = "BLACKFLY | Full Animated Film | NFB",
            durationSec = 313,
            sourceUrl = "https://www.youtube.com/watch?v=f389hIxZAOc",
            availability = RetroSourceAvailability.VERIFIED_PLAYABLE
        )
        val r1DupUrl = r1.copy(canonicalId = "yt:duplicate_alias")
        assertTrue(reg.register(r1))
        assertFalse("Duplicate normalized URL with different ID must be rejected", reg.register(r1DupUrl))

        assertTrue(reg.quarantine("yt:f389hIxZAOc", "http_404", 1000L))
        assertFalse(reg.isEligibleForSchedule(reg.get("yt:f389hIxZAOc")!!, allowSeasonal = false, familyMode = true))

        assertTrue(reg.markPlayable("yt:f389hIxZAOc", 2000L))
        assertTrue(reg.isEligibleForSchedule(reg.get("yt:f389hIxZAOc")!!, allowSeasonal = false, familyMode = true))

        assertTrue(reg.setManualDisabled("yt:f389hIxZAOc", true))
        assertFalse(reg.isEligibleForSchedule(reg.get("yt:f389hIxZAOc")!!, allowSeasonal = false, familyMode = true))

        // Reflection-free JSON round-trip
        val json = reg.serializeToJson()
        val restored = RetroSourceRegistry()
        restored.loadFromJson(json)
        assertTrue(restored.isDisabled("yt:f389hIxZAOc"))
        assertEquals(RetroSourceAvailability.VERIFIED_PLAYABLE, restored.get("yt:f389hIxZAOc")?.availability)
    }

    @Test
    fun `schedule engine resolves Atlantic dayparts identities and 7-day schedules deterministically`() {
        val noon = atlanticMs(2027, 1, 15, 12, 30)
        val evening = atlanticMs(2027, 1, 15, 22, 15)
        val sundayMorning = atlanticMs(2027, 1, 17, 10, 0)

        // TIMEWARP deterministic within day & simulated marker present
        val tw1 = RetroScheduleEngine.resolveTimewarpYear(noon)
        val tw2 = RetroScheduleEngine.resolveTimewarpYear(evening)
        assertEquals("TIMEWARP year must persist all day", tw1.year, tw2.year)
        assertTrue(tw1.year in 1990..2005)
        assertTrue(tw1.isSimulatedMarker.contains("SIMULATED"))
        assertEquals(1997, RetroScheduleEngine.resolveTimewarpYear(noon, overrideYear = 1997).year)

        // THE MALL store-by-hour routing
        assertEquals("food_court", RetroScheduleEngine.resolveMallStore(atlanticMs(2027, 1, 15, 10, 15)).id)
        assertEquals("toy_store", RetroScheduleEngine.resolveMallStore(noon).id)
        assertEquals("quiet_concourse", RetroScheduleEngine.resolveMallStore(evening).id)

        // MIDNIGHT SOCIETY daytime vs after-sunset campfire mode
        assertFalse(RetroScheduleEngine.resolveMidnightSocietyMood(noon).isAfterSunset)
        assertTrue(RetroScheduleEngine.resolveMidnightSocietyMood(evening).isAfterSunset)

        // HINDSIGHT AFTER HOURS Atlantic club dayparts
        assertEquals("hindsight_club_hour", RetroScheduleEngine.resolveHindsightDaypart(evening).id)
        assertEquals("sunday_morning_after", RetroScheduleEngine.resolveHindsightDaypart(sundayMorning).id)

        // CHANNEL ZERO persists all day & provides tomorrow hint
        val (czNoon, czTomorrow) = RetroScheduleEngine.resolveChannelZero(noon)
        val (czEvening, _) = RetroScheduleEngine.resolveChannelZero(evening)
        assertEquals(czNoon.id, czEvening.id)
        assertNotEquals(czNoon.id, czTomorrow.id)

        // 7-day schedule round-trip
        val nfb = RetroChannelCatalog.buildDial(RetroSeasonMode.CLASSIC).first { it.number == 48 }
        val schedule = RetroScheduleEngine.buildSevenDaySchedule(nfb.id, nfb.clips, noon)
        assertEquals(7, schedule.size)
        val serialized = RetroScheduleEngine.serializeSchedule(schedule)
        val deserialized = RetroScheduleEngine.deserializeSchedule(serialized)
        assertEquals(schedule, deserialized)
    }

    @Test
    fun `hindsight club policy respects Mike account isolation ownership and never hijacks external audio`() {
        val playlists = listOf(
            HindsightPlaylistCandidate("pl_chris", "Chris Music Favorites", "Chris personal", 45, "Chris"),
            HindsightPlaylistCandidate("pl_hindsight", "Hindsight's Hit List | 10 for Mike", "Club anthems & house", 32, "Mike"),
            HindsightPlaylistCandidate("pl_chill", "Sunday Chill Lounge", "Smooth downtempo", 24, "Mike")
        )

        val filtered = HindsightClubPolicy.filterMikePlaylists(playlists)
        assertEquals(2, filtered.size)
        assertTrue(filtered.none { it.id == "pl_chris" })

        val clubPick = HindsightClubPolicy.selectBestPlaylistForDaypart(
            playlists = playlists,
            preferredGenres = listOf("club", "house", "hindsight"),
            daypartId = "hindsight_club_hour"
        )
        assertEquals("pl_hindsight", clubPick?.id)

        val sundayPick = HindsightClubPolicy.selectBestPlaylistForDaypart(
            playlists = playlists,
            preferredGenres = listOf("chill", "lounge"),
            daypartId = "sunday_morning_after"
        )
        assertEquals("pl_chill", sundayPick?.id)

        // Never hijack external playback automatically
        assertFalse(HindsightClubPolicy.canStartPlayback(isCurrentlyPlayingExternal = true, sessionOwned = false, explicitUserAction = false, autoplayOptIn = true))
        // Explicit "Enter Club" always allowed
        assertTrue(HindsightClubPolicy.canStartPlayback(isCurrentlyPlayingExternal = true, sessionOwned = false, explicitUserAction = true, autoplayOptIn = false))
        // Stop on leave ONLY if owned by this Hindsight session
        assertFalse(HindsightClubPolicy.shouldStopOnChannelLeave(sessionOwned = false))
        assertTrue(HindsightClubPolicy.shouldStopOnChannelLeave(sessionOwned = true))
        assertFalse(HindsightClubPolicy.shouldStopOnChannelLeave(sessionOwned = true, keepPlayingPolicy = true))
    }
}
