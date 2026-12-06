package com.nuvio.tv.ui.components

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
            resolveHolidaySeasonMode(enabled = false, date = LocalDate.of(2026, 12, 25))
        )
    }

    @Test
    fun `resolveHolidaySeasonMode activates NEW_YEAR fireworks easter egg on Dec 31 and Jan 1`() {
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
}
