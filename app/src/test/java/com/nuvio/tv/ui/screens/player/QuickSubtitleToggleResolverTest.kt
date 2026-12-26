package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickSubtitleToggleResolverTest {

    private fun track(
        index: Int,
        name: String,
        language: String? = "en",
        isForced: Boolean = false,
        trackId: String? = "t$index"
    ) = TrackInfo(
        index = index,
        name = name,
        language = language,
        trackId = trackId,
        isForced = isForced
    )

    private fun addonSub(
        id: String,
        lang: String = "eng",
        url: String = "https://subs.example.com/$id.srt",
        addonName: String = "SubDL"
    ) = Subtitle(
        id = id,
        url = url,
        lang = lang,
        addonName = addonName,
        addonLogo = null
    )

    @Test
    fun `toggles OFF immediately when internal or addon subtitle is active`() {
        val internalActive = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = listOf(track(0, "English", isForced = true)),
            addonSubtitles = emptyList(),
            selectedSubtitleTrackIndex = 0,
            selectedAddonSubtitle = null
        )
        assertEquals(QuickSubtitleToggleResolver.QuickSubtitleResolution.Disable, internalActive)

        val addonActive = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = emptyList(),
            addonSubtitles = listOf(addonSub("s1")),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = addonSub("s1")
        )
        assertEquals(QuickSubtitleToggleResolver.QuickSubtitleResolution.Disable, addonActive)
    }

    @Test
    fun `prefers embedded English Forced over regular English and addon English`() {
        val tracks = listOf(
            track(0, "English", language = "en", isForced = false),
            track(1, "English (Forced)", language = "en", isForced = true),
            track(2, "French (Forced)", language = "fr", isForced = true)
        )
        val result = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = tracks,
            addonSubtitles = listOf(addonSub("eng_forced_sub", lang = "eng")),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = null
        )
        assertEquals(
            QuickSubtitleToggleResolver.QuickSubtitleResolution.SelectInternal(
                trackIndex = 1,
                isForced = true,
                shouldUpgradeToAddonForced = false
            ),
            result
        )
    }

    @Test
    fun `detects English Forced embedded track even when language code is und`() {
        val tracks = listOf(
            track(0, "English", language = "en", isForced = false),
            track(1, "English Foreign Parts", language = "und", isForced = false)
        )
        val result = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = tracks,
            addonSubtitles = emptyList(),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = null
        )
        assertEquals(
            QuickSubtitleToggleResolver.QuickSubtitleResolution.SelectInternal(
                trackIndex = 1,
                isForced = true,
                shouldUpgradeToAddonForced = false
            ),
            result
        )
    }

    @Test
    fun `prefers external addon English Forced over regular embedded English`() {
        val tracks = listOf(
            track(0, "English", language = "en", isForced = false)
        )
        val forcedAddon = addonSub(
            id = "subdl_123_forced",
            lang = "eng",
            url = "https://subdl.example/Show.S01E01.eng_forced.srt",
            addonName = "SubDL"
        )
        val regularAddon = addonSub(id = "subdl_999", lang = "eng", addonName = "SubDL")
        val result = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = tracks,
            addonSubtitles = listOf(regularAddon, forcedAddon),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = null,
            addonSubtitlesFetched = true
        )
        assertEquals(
            QuickSubtitleToggleResolver.QuickSubtitleResolution.SelectAddon(
                subtitle = forcedAddon,
                isForced = true
            ),
            result
        )
    }

    @Test
    fun `falls back to non-SDH embedded English and requests addon forced upgrade if addons not fetched yet`() {
        val tracks = listOf(
            track(0, "English [SDH]", language = "en", isForced = false),
            track(1, "English", language = "en", isForced = false)
        )
        val result = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = tracks,
            addonSubtitles = emptyList(),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = null,
            addonSubtitlesLoading = true,
            addonSubtitlesFetched = false
        )
        assertEquals(
            QuickSubtitleToggleResolver.QuickSubtitleResolution.SelectInternal(
                trackIndex = 1,
                isForced = false,
                shouldUpgradeToAddonForced = true
            ),
            result
        )
    }

    @Test
    fun `falls back to regular English addon when no embedded English exists`() {
        val sdhAddon = addonSub(id = "en_sdh", lang = "eng")
        val cleanAddon = addonSub(id = "en_clean", lang = "eng")
        val result = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = listOf(track(0, "Spanish", language = "es")),
            addonSubtitles = listOf(sdhAddon, cleanAddon),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = null,
            addonSubtitlesFetched = true
        )
        assertEquals(
            QuickSubtitleToggleResolver.QuickSubtitleResolution.SelectAddon(
                subtitle = cleanAddon,
                isForced = false
            ),
            result
        )
    }

    @Test
    fun `requests addon subtitle fetch when no tracks are loaded yet`() {
        val result = QuickSubtitleToggleResolver.resolveQuickSubtitleToggle(
            subtitleTracks = emptyList(),
            addonSubtitles = emptyList(),
            selectedSubtitleTrackIndex = -1,
            selectedAddonSubtitle = null,
            addonSubtitlesLoading = false,
            addonSubtitlesFetched = false
        )
        assertEquals(QuickSubtitleToggleResolver.QuickSubtitleResolution.FetchAddonSubtitles, result)
    }

    @Test
    fun `findBestForcedAddonSubtitle matches forced, foreign parts, non-english and skips non-forced`() {
        val normal = addonSub(id = "os_1", lang = "eng")
        val forcedSdh = addonSub(id = "os_2_forced_sdh", lang = "eng")
        val forcedClean = addonSub(id = "os_3_foreign_parts", lang = "eng")
        val frenchForced = addonSub(id = "os_4_forced", lang = "fre")

        val found = QuickSubtitleToggleResolver.findBestForcedAddonSubtitle(
            addonSubtitles = listOf(normal, frenchForced, forcedSdh, forcedClean),
            targetLanguage = "en"
        )
        assertNotNull(found)
        assertEquals(forcedClean, found)

        assertNull(
            QuickSubtitleToggleResolver.findBestForcedAddonSubtitle(
                addonSubtitles = listOf(normal, frenchForced),
                targetLanguage = "en"
            )
        )
        assertTrue(QuickSubtitleToggleResolver.isForcedSubtitleMetadata("en-forced"))
        assertTrue(QuickSubtitleToggleResolver.isForcedSubtitleMetadata("Signs & Songs"))
        assertFalse(QuickSubtitleToggleResolver.isForcedSubtitleMetadata("English Full"))
    }
}
