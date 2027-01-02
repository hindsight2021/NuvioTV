package com.nuvio.tv.ui.components

import com.nuvio.tv.R
import com.nuvio.tv.core.sound.StartupSoundPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayAtmospherePolicyTest {

    @Test
    fun `resolveHolidaySeasonMode returns OFF when disabled even on New Years Eve`() {
        assertEquals(
            HolidaySeasonMode.OFF,
            resolveHolidaySeasonMode(enabled = false, date = LocalDate.of(2026, 12, 31))
        )
        assertEquals(
            HolidaySeasonMode.OFF,
            resolveHolidaySeasonMode(enabled = false, date = LocalDate.of(2026, 12, 26))
        )
        assertEquals(
            HolidaySeasonMode.OFF,
            resolveHolidaySeasonMode(enabled = false, date = LocalDate.of(2026, 12, 25))
        )
    }

    @Test
    fun `resolveHolidaySeasonMode transitions to NEW_YEAR_COUNTDOWN Dec 26 to Dec 30 and NEW_YEAR on Dec 31 and Jan 1`() {
        for (day in 26..30) {
            assertEquals(
                HolidaySeasonMode.NEW_YEAR_COUNTDOWN,
                resolveHolidaySeasonMode(enabled = true, date = LocalDate.of(2026, 12, day))
            )
        }
        assertEquals(
            HolidaySeasonMode.NEW_YEAR,
            resolveHolidaySeasonMode(enabled = true, date = LocalDate.of(2026, 12, 31))
        )
        assertEquals(
            HolidaySeasonMode.NEW_YEAR,
            resolveHolidaySeasonMode(enabled = true, date = LocalDate.of(2027, 1, 1))
        )
    }

    @Test
    fun `snow stops starting Dec 26 while fireworks intensity ramps smoothly toward New Year`() {
        assertTrue(shouldShowHolidaySnow(HolidaySeasonMode.HOLIDAY))
        assertFalse(shouldShowHolidaySnow(HolidaySeasonMode.NEW_YEAR_COUNTDOWN))
        assertFalse(shouldShowHolidaySnow(HolidaySeasonMode.NEW_YEAR))

        val dec25 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 25))
        val dec26 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 26))
        val dec27 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 27))
        val dec28 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 28))
        val dec29 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 29))
        val dec30 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 30))
        val dec31 = resolveNewYearFireworksIntensity(LocalDate.of(2026, 12, 31))
        val jan1 = resolveNewYearFireworksIntensity(LocalDate.of(2027, 1, 1))

        assertEquals(0f, dec25, 0.001f)
        assertTrue("Dec 26 should have subtle fireworks hints", dec26 in 0.15f..0.35f)
        assertTrue(dec26 < dec27 && dec27 < dec28 && dec28 < dec29 && dec29 < dec30 && dec30 < dec31)
        assertEquals(1.0f, dec31, 0.001f)
        assertEquals(1.0f, jan1, 0.001f)
    }

    @Test
    fun `New Year splash and intro sound activate from Dec 26 through Jan 1`() {
        assertEquals(
            R.raw.nuvio_startup,
            StartupSoundPlayer.resolveStartupSoundRes(false, LocalDate.of(2026, 12, 26))
        )
        assertEquals(
            R.raw.nuvio_startup_holiday,
            StartupSoundPlayer.resolveStartupSoundRes(true, LocalDate.of(2026, 12, 25))
        )
        assertEquals(
            R.raw.nuvio_startup_newyear,
            StartupSoundPlayer.resolveStartupSoundRes(true, LocalDate.of(2026, 12, 26))
        )
        assertEquals(
            R.raw.nuvio_startup_newyear,
            StartupSoundPlayer.resolveStartupSoundRes(true, LocalDate.of(2026, 12, 31))
        )
        assertEquals(
            R.raw.nuvio_startup_newyear,
            StartupSoundPlayer.resolveStartupSoundRes(true, LocalDate.of(2027, 1, 1))
        )
    }

    @Test
    fun `resolveHolidaySeasonMode returns HOLIDAY on regular winter days`() {
        assertEquals(
            HolidaySeasonMode.HOLIDAY,
            resolveHolidaySeasonMode(enabled = true, date = LocalDate.of(2026, 12, 4))
        )
        assertEquals(
            HolidaySeasonMode.HOLIDAY,
            resolveHolidaySeasonMode(enabled = true, date = LocalDate.of(2026, 12, 25))
        )
        assertEquals(
            HolidaySeasonMode.HOLIDAY,
            resolveHolidaySeasonMode(enabled = true, date = LocalDate.of(2027, 1, 2))
        )
    }

    @Test
    fun `shouldRenderHolidayAtmosphere strictly suppresses overlay during playback and ambient`() {
        assertFalse(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = true,
                currentRoute = "home",
                isAmbientActive = false,
                isTransparentPlayerBackdrop = false
            )
        )
        assertFalse(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = false,
                currentRoute = "player/movie/tmdb:123",
                isAmbientActive = false,
                isTransparentPlayerBackdrop = false
            )
        )
        assertFalse(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = false,
                currentRoute = "now_playing",
                isAmbientActive = false,
                isTransparentPlayerBackdrop = false
            )
        )
        assertFalse(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = false,
                currentRoute = "home",
                isAmbientActive = true,
                isTransparentPlayerBackdrop = false
            )
        )
        assertFalse(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = false,
                currentRoute = "home",
                isAmbientActive = false,
                isTransparentPlayerBackdrop = true
            )
        )
        assertTrue(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = false,
                currentRoute = "home",
                isAmbientActive = false,
                isTransparentPlayerBackdrop = false
            )
        )
        assertTrue(
            shouldRenderHolidayAtmosphere(
                enabled = true,
                isPlaybackActive = false,
                currentRoute = "discover",
                isAmbientActive = false,
                isTransparentPlayerBackdrop = false
            )
        )
    }

    @Test
    fun `shouldRenderHomeHolidayLights only activates on home route`() {
        assertTrue(shouldRenderHomeHolidayLights("home"))
        assertFalse(shouldRenderHomeHolidayLights("discover"))
        assertFalse(shouldRenderHomeHolidayLights("search"))
        assertFalse(shouldRenderHomeHolidayLights("player/movie/1"))
        assertFalse(shouldRenderHomeHolidayLights(null))
    }

    @Test
    fun `2027 post-holiday default disables holiday theme and plays original startup sound`() {
        assertFalse(com.nuvio.tv.data.local.ThemeDataStore.DEFAULT_HOLIDAY_THEME_ENABLED)
        assertEquals(
            HolidaySeasonMode.OFF,
            resolveHolidaySeasonMode(
                enabled = com.nuvio.tv.data.local.ThemeDataStore.DEFAULT_HOLIDAY_THEME_ENABLED,
                date = LocalDate.of(2027, 1, 1)
            )
        )
        assertEquals(
            R.raw.nuvio_startup,
            StartupSoundPlayer.resolveStartupSoundRes(
                holidayThemeEnabled = com.nuvio.tv.data.local.ThemeDataStore.DEFAULT_HOLIDAY_THEME_ENABLED,
                date = LocalDate.of(2027, 1, 1)
            )
        )
    }
}
