package com.nuvio.tv.ambient.nb

import com.nuvio.tv.ambient.AmbientSeason
import com.nuvio.tv.ambient.AmbientTimeBucket
import com.nuvio.tv.core.ha.HomeAssistantWeather

/**
 * Represents an iconic New Brunswick, Canada landmark for AI ambient scene generation.
 */
data class NbLocation(
    val id: String,
    val name: String,
    val region: String,
    val sceneDescription: String
)

/**
 * Builds photorealistic 4K 16:9 widescreen New Brunswick landscape prompts
 * driven by live Home Assistant weather, temperature, wind speed, time of day, and season.
 */
object NbScenePromptBuilder {

    val locations: List<NbLocation> = listOf(
        NbLocation(
            id = "hopewell_rocks",
            name = "Hopewell Rocks",
            region = "Bay of Fundy, New Brunswick",
            sceneDescription = "towering red sandstone sea stacks rising from the tidal flats of the Bay of Fundy, dramatic coastal rock formations and Maritime evergreens"
        ),
        NbLocation(
            id = "saint_john_river_valley",
            name = "Saint John River Valley",
            region = "Fredericton, New Brunswick",
            sceneDescription = "the wide Saint John River winding through rolling forested hills near Fredericton, tranquil riverside trees and distant skyline silhouette"
        ),
        NbLocation(
            id = "hartland_covered_bridge",
            name = "Hartland Covered Bridge",
            region = "Hartland, New Brunswick",
            sceneDescription = "the historic wooden Hartland Covered Bridge spanning the Saint John River, surrounded by Maritime evergreens and riverbanks"
        ),
        NbLocation(
            id = "cape_enrage_lighthouse",
            name = "Cape Enrage Lighthouse",
            region = "Chignecto Bay, New Brunswick",
            sceneDescription = "the weathered Cape Enrage Lighthouse perched on rugged coastal cliffs above the Bay of Fundy with waves breaking below"
        ),
        NbLocation(
            id = "fundy_national_park_cliffs",
            name = "Fundy National Park Cliffs",
            region = "Fundy National Park, New Brunswick",
            sceneDescription = "forested coastal headlands and rugged cliffs of Fundy National Park overlooking the misty Bay of Fundy"
        ),
        NbLocation(
            id = "miramichi_river_pines",
            name = "Miramichi River Pines",
            region = "Miramichi, New Brunswick",
            sceneDescription = "the serene Miramichi River flowing through tall eastern white pine forests and mossy wilderness shorelines"
        ),
        NbLocation(
            id = "kings_landing_heritage",
            name = "Kings Landing",
            region = "Saint John River, New Brunswick",
            sceneDescription = "a picturesque 19th-century New Brunswick heritage village with timber-framed cottages, split-rail fences, and riverside hills"
        ),
        NbLocation(
            id = "st_andrews_by_the_sea",
            name = "St. Andrews by-the-Sea",
            region = "Passamaquoddy Bay, New Brunswick",
            sceneDescription = "the charming coastal town of St. Andrews by-the-Sea with historic Maritime clapboard architecture and Passamaquoddy Bay harbor"
        ),
        NbLocation(
            id = "mount_carleton_overlook",
            name = "Mount Carleton Overlook",
            region = "Mount Carleton Provincial Park, NB",
            sceneDescription = "a panoramic wilderness vista from Mount Carleton looking across vast Appalachian spruce forests and glacial lakes"
        )
    )

    fun buildPrompt(
        location: NbLocation,
        weather: HomeAssistantWeather,
        timeBucket: AmbientTimeBucket,
        season: AmbientSeason
    ): String {
        val parts = mutableListOf<String>()

        parts += "Photorealistic 4K 16:9 widescreen cinematic landscape photograph of ${location.name}, " +
            "${location.region}: ${location.sceneDescription}."

        parts += seasonCue(season)
        parts += timeOfDayCue(timeBucket)
        parts += weatherCue(weather.condition)

        val tempC = parseTemperatureC(weather.outdoorTemp)
        if (tempC != null) {
            when {
                tempC <= -8.0 -> parts += "deep Maritime winter freeze with heavy frost, ice along the shoreline, and crisp snowdrifts"
                tempC <= 0.5 -> parts += "freezing winter temperatures with frosted branches and fresh snow dusting the ground"
                tempC >= 22.0 -> parts += "warm summer air with rich sunlit greens and vibrant sky"
            }
        }

        if (weather.windSpeedKmh >= 20.0) {
            parts += "strong Maritime winds bending pine branches and creating choppy wind-whipped ripples across the water"
        }

        if (timeBucket == AmbientTimeBucket.EVENING ||
            timeBucket == AmbientTimeBucket.LATE_NIGHT ||
            timeBucket == AmbientTimeBucket.OVERNIGHT
        ) {
            parts += "warm amber glowing lights from distant cabins or lighthouse windows punctuating the dark evening landscape"
        }

        parts += "ultra-detailed, natural cinematic lighting, high dynamic range, sharp focus, atmospheric depth, professional landscape photography."
        parts += "No text, no watermarks, no logos, no UI overlays, no frames, no borders."

        return parts.joinToString(" ")
    }

    internal fun parseTemperatureC(rawTemp: String): Double? {
        val cleaned = rawTemp.trim()
        if (cleaned.isBlank()) return null
        val isFahrenheit = cleaned.contains("F", ignoreCase = true)
        val numeric = cleaned
            .replace("°C", "", ignoreCase = true)
            .replace("°F", "", ignoreCase = true)
            .replace("°", "")
            .trim()
            .toDoubleOrNull() ?: return null
        return if (isFahrenheit) (numeric - 32.0) * 5.0 / 9.0 else numeric
    }

    private fun seasonCue(season: AmbientSeason): String = when (season) {
        AmbientSeason.SPRING -> "Maritime spring season with fresh budding trees, melting snow patches, and rushing streams."
        AmbientSeason.SUMMER -> "lush Maritime summer season with rich green coastal forests and vibrant foliage."
        AmbientSeason.AUTUMN -> "vibrant New Brunswick autumn season with brilliant crimson, amber, and golden maple foliage."
        AmbientSeason.WINTER -> "New Brunswick winter season with snow-blanketed evergreens, frosted hills, and crisp wintry atmosphere."
    }

    private fun timeOfDayCue(timeBucket: AmbientTimeBucket): String = when (timeBucket) {
        AmbientTimeBucket.EARLY_MORNING -> "early morning sunrise with soft rose-gold light breaking over the horizon and low valley mist."
        AmbientTimeBucket.DAY -> "midday natural daylight with crisp atmospheric clarity and balanced natural shadows."
        AmbientTimeBucket.GOLDEN_HOUR -> "late afternoon golden hour with warm low-angle sunlight and rich amber-gold sky."
        AmbientTimeBucket.EVENING -> "twilight blue hour with deep cobalt sky transitioning to faint sunset glow on the horizon."
        AmbientTimeBucket.LATE_NIGHT -> "late night under a deep indigo starry sky with soft silver moonlight."
        AmbientTimeBucket.OVERNIGHT -> "quiet overnight darkness under a crisp star-filled Maritime sky with faint moonlight reflections."
    }

    private fun weatherCue(rawCondition: String): String {
        val c = rawCondition.lowercase()
        return when {
            c.contains("blizzard") -> "heavy Maritime blizzard with swirling blowing snow, dramatic overcast sky, and deep snowdrifts."
            c.contains("snow") || c.contains("sleet") || c.contains("hail") ->
                "gentle snowfall with snow-dusted evergreens, soft wintry overcast sky, and tranquil winter atmosphere."
            c.contains("storm") || c.contains("thunder") || c.contains("lightning") ->
                "dramatic Atlantic thunderstorm with towering dark storm clouds, wet glistening surfaces, and moody distant storm light."
            c.contains("pouring") || c.contains("heavy rain") ->
                "heavy pouring rain with drenched reflective surfaces, dark brooding clouds, and misty horizon."
            c.contains("rain") ->
                "steady Maritime rain with glistening wet rocks and foliage, moody overcast sky, and soft mist."
            c.contains("fog") || c.contains("mist") ->
                "thick Bay of Fundy coastal fog rolling through the trees and water with dreamy diffused atmospheric light."
            c.contains("wind") ->
                "brisk windswept Atlantic weather with dynamic fast-moving clouds and wind-swept trees."
            c.contains("partly") ->
                "partly cloudy Maritime sky with dramatic shafts of light breaking through scattered clouds."
            c.contains("cloud") ->
                "soft overcast coastal sky with moody diffused natural light."
            else ->
                "crisp clear Maritime skies with clean unobstructed natural light and distant horizon clarity."
        }
    }
}
