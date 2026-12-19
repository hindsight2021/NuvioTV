package com.nuvio.tv.ambient.nb

import com.nuvio.tv.ambient.AmbientSeason
import com.nuvio.tv.ambient.AmbientTimeBucket
import com.nuvio.tv.core.ha.HomeAssistantWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NbScenePromptBuilderTest {

    @Test
    fun buildPromptIncorporatesSnowWindNightAndLocation() {
        val location = NbScenePromptBuilder.locations.first()
        val weather = HomeAssistantWeather(
            condition = "Snow",
            outdoorTemp = "-10.0°C",
            windSpeedKmh = 32.0,
            isAvailable = true
        )

        val prompt = NbScenePromptBuilder.buildPrompt(
            location = location,
            weather = weather,
            timeBucket = AmbientTimeBucket.LATE_NIGHT,
            season = AmbientSeason.WINTER
        )

        assertTrue(prompt.contains("Hopewell Rocks"))
        assertTrue(prompt.contains("snow", ignoreCase = true))
        assertTrue(prompt.contains("wind", ignoreCase = true))
        assertTrue(prompt.contains("frost", ignoreCase = true))
        assertTrue(prompt.contains("glowing", ignoreCase = true))
        assertTrue(prompt.contains("No text", ignoreCase = true))
    }

    @Test
    fun parseTemperatureCHandlesCelsiusAndFahrenheit() {
        val c = NbScenePromptBuilder.parseTemperatureC("-5.5°C")
        assertNotNull(c)
        assertEquals(-5.5, c!!, 0.01)

        val f = NbScenePromptBuilder.parseTemperatureC("32°F")
        assertNotNull(f)
        assertEquals(0.0, f!!, 0.01)
    }
}
