package com.nuvio.tv.ambient.nb

import android.content.Context
import android.util.Log
import com.nuvio.tv.ambient.context.AmbientTimeContext
import com.nuvio.tv.core.ai.AiManager
import com.nuvio.tv.core.ha.HomeAssistantWeather
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result of an on-the-fly AI New Brunswick scene generation or cache lookup.
 */
data class NbSceneResult(
    val imageFile: File?,
    val location: NbLocation,
    val weatherSummary: String,
    val generatedAtMs: Long,
    val errorMessage: String? = null
)

/**
 * Generates and caches live New Brunswick landscapes using Nuvio's existing [AiManager]
 * (automatically leveraging the user's configured Gemini, OpenAI, or Grok API key).
 */
@Singleton
class NbSceneRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeContext: AmbientTimeContext,
    private val aiManager: AiManager
) {
    private val cacheDir: File
        get() = File(context.cacheDir, CACHE_DIR_NAME).apply { if (!exists()) mkdirs() }

    fun hasConfiguredAiKey(): Boolean = aiManager.hasImageCapableKey(context)

    suspend fun getOrGenerateScene(
        weather: HomeAssistantWeather,
        locationIndex: Int,
        forceRegenerate: Boolean = false
    ): NbSceneResult = withContext(Dispatchers.IO) {
        val locations = NbScenePromptBuilder.locations
        val safeIndex = ((locationIndex % locations.size) + locations.size) % locations.size
        val location = locations[safeIndex]

        val timeBucket = timeContext.getCurrentTimeBucket()
        val season = timeContext.getCurrentSeason()
        val weatherBucket = weatherBucketKey(weather.condition)
        val weatherSummary = buildWeatherSummary(weather)

        val cacheKey = "${location.id}_${weatherBucket}_${timeBucket.name.lowercase()}_${season.name.lowercase()}"
        val cacheFile = File(cacheDir, "$cacheKey.png")

        if (!forceRegenerate && cacheFile.exists() && cacheFile.length() > 0L) {
            val ageMs = System.currentTimeMillis() - cacheFile.lastModified()
            if (ageMs in 0..CACHE_TTL_MS) {
                return@withContext NbSceneResult(
                    imageFile = cacheFile,
                    location = location,
                    weatherSummary = weatherSummary,
                    generatedAtMs = cacheFile.lastModified()
                )
            }
        }

        if (!aiManager.hasImageCapableKey(context)) {
            return@withContext NbSceneResult(
                imageFile = cacheFile.takeIf { it.exists() && it.length() > 0L },
                location = location,
                weatherSummary = weatherSummary,
                generatedAtMs = System.currentTimeMillis(),
                errorMessage = "Configure a Gemini, OpenAI, or Grok key in AI Settings to generate live NB scenes."
            )
        }

        val prompt = NbScenePromptBuilder.buildPrompt(location, weather, timeBucket, season)
        val result = aiManager.generateImage(context, prompt)

        return@withContext result.fold(
            onSuccess = { bytes ->
                if (bytes.isEmpty()) {
                    NbSceneResult(
                        imageFile = cacheFile.takeIf { it.exists() && it.length() > 0L },
                        location = location,
                        weatherSummary = weatherSummary,
                        generatedAtMs = System.currentTimeMillis(),
                        errorMessage = "AI image generator returned empty data."
                    )
                } else {
                    runCatching {
                        cacheFile.writeBytes(bytes)
                        pruneOldCacheFiles()
                    }.onFailure { Log.w(TAG, "Failed writing NB scene cache", it) }

                    NbSceneResult(
                        imageFile = cacheFile,
                        location = location,
                        weatherSummary = weatherSummary,
                        generatedAtMs = System.currentTimeMillis()
                    )
                }
            },
            onFailure = { error ->
                Log.w(TAG, "Failed to generate NB scene for ${location.id}: ${error.message}")
                NbSceneResult(
                    imageFile = cacheFile.takeIf { it.exists() && it.length() > 0L },
                    location = location,
                    weatherSummary = weatherSummary,
                    generatedAtMs = System.currentTimeMillis(),
                    errorMessage = error.message ?: "Unable to generate New Brunswick scene."
                )
            }
        )
    }

    private fun weatherBucketKey(rawCondition: String): String {
        val c = rawCondition.lowercase()
        return when {
            c.contains("snow") || c.contains("sleet") || c.contains("hail") -> "snow"
            c.contains("storm") || c.contains("thunder") -> "storm"
            c.contains("pouring") || c.contains("rain") -> "rain"
            c.contains("fog") || c.contains("mist") -> "fog"
            c.contains("wind") -> "windy"
            c.contains("cloud") -> "cloudy"
            else -> "clear"
        }
    }

    private fun buildWeatherSummary(weather: HomeAssistantWeather): String {
        val parts = mutableListOf<String>()
        if (weather.condition.isNotBlank()) parts += weather.condition
        if (weather.outdoorTemp.isNotBlank()) parts += weather.outdoorTemp
        if (weather.windSpeedKmh >= 1.0) parts += "${weather.windSpeedKmh.toInt()} km/h wind"
        return parts.joinToString(" • ").ifBlank { "Live New Brunswick Weather" }
    }

    private fun pruneOldCacheFiles() {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: return
        if (files.size <= MAX_CACHE_FILES) return
        files.sortedByDescending { it.lastModified() }
            .drop(MAX_CACHE_FILES)
            .forEach { it.delete() }
    }

    private companion object {
        const val TAG = "NbSceneRepository"
        const val CACHE_DIR_NAME = "nb_scenes"
        const val MAX_CACHE_FILES = 12
        val CACHE_TTL_MS = TimeUnit.HOURS.toMillis(2)
    }
}
