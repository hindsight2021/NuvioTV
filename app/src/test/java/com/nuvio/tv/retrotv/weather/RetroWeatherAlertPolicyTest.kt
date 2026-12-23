package com.nuvio.tv.retrotv.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroWeatherAlertPolicyTest {

    @Test
    fun classifyAlert_distinguishesStatementWatchWarningAndNone() {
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
            RetroWeatherAlertSeverity.WARNING,
            RetroWeatherAlertPolicy.classifyAlert("Snowfall Warning: 25 to 35 cm expected")
        )
    }

    @Test
    fun shouldBroadcast_repeatsOncePerHourAndImmediatelyOnUpgrade() {
        val t0 = 1_000_000L
        val statement = "Special Weather Statement in effect"
        val watch = "Winter Storm Watch in effect"
        val warning = "Snowfall Warning in effect"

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

        // Upgrade from WATCH -> WARNING fires immediately and triggers warning sound
        assertTrue(
            RetroWeatherAlertPolicy.shouldBroadcast(
                nowMs = t0 + 10 * 60_000L,
                severity = RetroWeatherAlertSeverity.WARNING,
                normalizedText = warning,
                lastShownAtMs = t0 + 5 * 60_000L,
                lastSeverity = RetroWeatherAlertSeverity.WATCH,
                lastText = watch
            )
        )
        assertFalse(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.STATEMENT))
        assertFalse(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.WATCH))
        assertTrue(RetroWeatherAlertPolicy.shouldPlayWarningSound(RetroWeatherAlertSeverity.WARNING))
    }
}
