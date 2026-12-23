package com.nuvio.tv.retrotv.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroWeatherAlertPolicyTest {

    @Test
    fun classifyAlert_distinguishesStatementWatchYellowAndRedWarningAndNone() {
        assertEquals(
            RetroWeatherAlertSeverity.NONE,
            RetroWeatherAlertPolicy.classifyAlert("No active Environment Canada alerts.")
        )
        assertEquals(
            RetroWeatherAlertSeverity.STATEMENT,
            RetroWeatherAlertPolicy.classifyAlert("Special Weather Statement in effect for Fredericton")
        )
        assertEquals(
            RetroWeatherAlertSeverity.WATCH,
            RetroWeatherAlertPolicy.classifyAlert("Winter Storm Watch in effect for Southern York County")
        )
        assertEquals(
            RetroWeatherAlertSeverity.YELLOW_WARNING,
            RetroWeatherAlertPolicy.classifyAlert("Yellow Warning - Snowfall: 25 to 35 cm expected")
        )
        assertEquals(
            RetroWeatherAlertSeverity.YELLOW_WARNING,
            RetroWeatherAlertPolicy.classifyAlert("Snowfall Warning: 25 to 35 cm expected")
        )
        assertEquals(
            RetroWeatherAlertSeverity.WARNING,
            RetroWeatherAlertPolicy.classifyAlert("Red Warning - Severe Thunderstorm", "RED_WARNING")
        )
        assertEquals(
            RetroWeatherAlertSeverity.WARNING,
            RetroWeatherAlertPolicy.classifyAlert("Tornado Warning in effect for Fredericton")
        )
    }

    @Test
    fun shouldBroadcast_respectsTieredIntervalsAndRedOnlySiren() {
        val t0 = 1_000_000L
        val statement = "Special Weather Statement in effect"
        val watch = "Winter Storm Watch in effect"
        val yellowWarning = "Yellow Warning - Rainfall in effect"
        val redWarning = "Red Warning - Tornado in effect"

        // First sighting fires immediately
        assertTrue(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0,
                severity = RetroWeatherAlertSeverity.STATEMENT,
                normalizedText = statement,
                lastShownAtMs = 0L,
                lastSeverity = RetroWeatherAlertSeverity.NONE,
                lastText = null
            )
        )

        // Same statement 30 minutes later does NOT refire
        assertFalse(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + 30 * 60_000L,
                severity = RetroWeatherAlertSeverity.STATEMENT,
                normalizedText = statement,
                lastShownAtMs = t0,
                lastSeverity = RetroWeatherAlertSeverity.STATEMENT,
                lastText = statement
            )
        )

        // Same statement 60 minutes later DOES refire (once per hour)
        assertTrue(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + RetroWeatherAlertPolicy.HOURLY_REPEAT_INTERVAL_MS,
                severity = RetroWeatherAlertSeverity.STATEMENT,
                normalizedText = statement,
                lastShownAtMs = t0,
                lastSeverity = RetroWeatherAlertSeverity.STATEMENT,
                lastText = statement
            )
        )

        // Yellow warning does NOT refire after 2 minutes, DOES refire at 5 minutes, and NEVER sounds siren
        assertFalse(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + 2 * 60_000L,
                severity = RetroWeatherAlertSeverity.YELLOW_WARNING,
                normalizedText = yellowWarning,
                lastShownAtMs = t0,
                lastSeverity = RetroWeatherAlertSeverity.YELLOW_WARNING,
                lastText = yellowWarning
            )
        )
        assertTrue(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + RetroWeatherAlertPolicy.YELLOW_WARNING_REPEAT_INTERVAL_MS,
                severity = RetroWeatherAlertSeverity.YELLOW_WARNING,
                normalizedText = yellowWarning,
                lastShownAtMs = t0,
                lastSeverity = RetroWeatherAlertSeverity.YELLOW_WARNING,
                lastText = yellowWarning
            )
        )

        // Upgrade from STATEMENT -> WATCH fires immediately even 5 minutes later
        assertTrue(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + 5 * 60_000L,
                severity = RetroWeatherAlertSeverity.WATCH,
                normalizedText = watch,
                lastShownAtMs = t0,
                lastSeverity = RetroWeatherAlertSeverity.STATEMENT,
                lastText = statement
            )
        )

        // Upgrade from WATCH -> RED WARNING fires immediately and triggers warning siren
        assertTrue(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + 10 * 60_000L,
                severity = RetroWeatherAlertSeverity.WARNING,
                normalizedText = redWarning,
                lastShownAtMs = t0 + 5 * 60_000L,
                lastSeverity = RetroWeatherAlertSeverity.WATCH,
                lastText = watch
            )
        )
        assertFalse(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.STATEMENT))
        assertFalse(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.WATCH))
        assertFalse(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.YELLOW_WARNING))
        assertTrue(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.WARNING))
    }
}
