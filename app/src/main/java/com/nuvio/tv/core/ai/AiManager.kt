package com.nuvio.tv.core.ai

import android.content.Context
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiManager @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val aiHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val imageHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun query(
        context: Context,
        prompt: String,
        history: List<AiChatMessage> = emptyList()
    ): Result<AiResponse> = withContext(Dispatchers.IO) {
        val prefs = AiPreferences(context)
        val provider = prefs.activeProvider
        val apiKey = prefs.getApiKey(provider)
        val model = prefs.getModel(provider)

        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Please configure an API key for ${provider.displayName} in Settings -> AI Assistant")
            )
        }

        val systemPrompt = buildSystemPrompt(prefs.customPersona)

        try {
            val rawJson = when (provider) {
                AiProvider.GEMINI -> callGemini(prefs, apiKey, model, systemPrompt, prompt, history)
                AiProvider.OPENAI -> callOpenAiCompatible(
                    url = "https://api.openai.com/v1/chat/completions",
                    apiKey = apiKey,
                    model = model,
                    systemPrompt = systemPrompt,
                    prompt = prompt,
                    history = history
                )
                AiProvider.ANTHROPIC -> callAnthropic(apiKey, model, systemPrompt, prompt, history)
                AiProvider.GROK -> callOpenAiCompatible(
                    url = "https://api.x.ai/v1/chat/completions",
                    apiKey = apiKey,
                    model = model,
                    systemPrompt = systemPrompt,
                    prompt = prompt,
                    history = history
                )
                AiProvider.OPENROUTER -> callOpenAiCompatible(
                    url = "https://openrouter.ai/api/v1/chat/completions",
                    apiKey = apiKey,
                    model = model,
                    systemPrompt = systemPrompt,
                    prompt = prompt,
                    history = history,
                    extraHeaders = mapOf(
                        "HTTP-Referer" to "https://nuvio.tv",
                        "X-Title" to "Nuvio+ TV"
                    )
                )
            }

            val parsed = parseAiResponse(rawJson)
            Result.success(parsed)
        } catch (e: Exception) {
            Log.e(TAG, "AI query failed for provider $provider: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun queryRaw(
        context: Context,
        systemPrompt: String,
        prompt: String,
        expectJson: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val prefs = AiPreferences(context)
        val provider = prefs.activeProvider
        val apiKey = prefs.getApiKey(provider)
        val model = prefs.getModel(provider)

        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Please configure an API key for ${provider.displayName} in Settings -> AI Assistant")
            )
        }

        try {
            val raw = when (provider) {
                AiProvider.GEMINI -> callGemini(prefs, apiKey, model, systemPrompt, prompt, emptyList())
                AiProvider.OPENAI -> callOpenAiCompatible(
                    url = "https://api.openai.com/v1/chat/completions",
                    apiKey = apiKey,
                    model = model,
                    systemPrompt = systemPrompt,
                    prompt = prompt,
                    history = emptyList()
                )
                AiProvider.ANTHROPIC -> callAnthropic(apiKey, model, systemPrompt, prompt, emptyList())
                AiProvider.GROK -> callOpenAiCompatible(
                    url = "https://api.x.ai/v1/chat/completions",
                    apiKey = apiKey,
                    model = model,
                    systemPrompt = systemPrompt,
                    prompt = prompt,
                    history = emptyList()
                )
                AiProvider.OPENROUTER -> callOpenAiCompatible(
                    url = "https://openrouter.ai/api/v1/chat/completions",
                    apiKey = apiKey,
                    model = model,
                    systemPrompt = systemPrompt,
                    prompt = prompt,
                    history = emptyList(),
                    extraHeaders = mapOf(
                        "HTTP-Referer" to "https://nuvio.tv",
                        "X-Title" to "Nuvio+ TV"
                    )
                )
            }
            Result.success(raw)
        } catch (e: Exception) {
            Log.e(TAG, "AI raw query failed for provider $provider: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun hasImageCapableKey(context: Context): Boolean {
        val prefs = AiPreferences(context)
        return listOf(AiProvider.GEMINI, AiProvider.OPENAI, AiProvider.GROK)
            .any { prefs.getApiKey(it).isNotBlank() }
    }

    /**
     * Generates a 16:9 cinematic image as raw image bytes using the configured AI provider,
     * falling back across any other configured image-capable provider keys (Gemini, OpenAI, Grok).
     */
    suspend fun generateImage(
        context: Context,
        prompt: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val prefs = AiPreferences(context)
        val imageProviders = listOf(AiProvider.GEMINI, AiProvider.OPENAI, AiProvider.GROK)
        val attempts = buildList {
            if (prefs.activeProvider in imageProviders) {
                prefs.getApiKey(prefs.activeProvider).takeIf { it.isNotBlank() }?.let {
                    add(prefs.activeProvider to it)
                }
            }
            for (provider in imageProviders) {
                if (none { it.first == provider }) {
                    prefs.getApiKey(provider).takeIf { it.isNotBlank() }?.let {
                        add(provider to it)
                    }
                }
            }
        }

        if (attempts.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No image-capable AI provider configured.")
            )
        }

        var lastError: Throwable? = null
        for ((provider, apiKey) in attempts) {
            val result = when (provider) {
                AiProvider.GEMINI -> generateImageWithGemini(prompt, apiKey)
                AiProvider.OPENAI -> generateImageWithOpenAi(prompt, apiKey)
                AiProvider.GROK -> generateImageWithGrok(prompt, apiKey)
                else -> Result.failure(IllegalStateException("Provider $provider does not support image generation"))
            }
            result.onSuccess { bytes ->
                if (bytes.isNotEmpty()) {
                    return@withContext Result.success(bytes)
                }
            }
            lastError = result.exceptionOrNull() ?: lastError
            Log.w(TAG, "AI image generation failed via $provider: ${lastError?.message}")
        }

        Result.failure(lastError ?: IllegalStateException("AI image generation failed"))
    }

    private fun generateImageWithGemini(prompt: String, apiKey: String): Result<ByteArray> {
        val geminiModels = listOf(
            "gemini-2.5-flash-image",
            "gemini-2.0-flash-exp-image-generation"
        )
        var lastError: Throwable? = null
        for (model in geminiModels) {
            val attempt = runCatching { executeGeminiImageContent(prompt, apiKey, model) }
            attempt.getOrNull()?.let { return Result.success(it) }
            lastError = attempt.exceptionOrNull() ?: lastError
        }

        val imagenModels = listOf(
            "imagen-3.0-generate-002",
            "imagen-4.0-fast-generate-001"
        )
        for (model in imagenModels) {
            val attempt = runCatching { executeImagenPredict(prompt, apiKey, model) }
            attempt.getOrNull()?.let { return Result.success(it) }
            lastError = attempt.exceptionOrNull() ?: lastError
        }

        return Result.failure(lastError ?: IllegalStateException("Gemini image generation failed"))
    }

    private fun executeGeminiImageContent(prompt: String, apiKey: String, model: String): ByteArray {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put("text", "Generate a 16:9 widescreen cinematic film still with no text or watermarks: $prompt")
                        )
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
                }
            )
        }
        val request = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val jsonResp = executeImageJson(request)
        val candidates = jsonResp.optJSONArray("candidates")
            ?: throw IllegalStateException("Gemini image response missing candidates")
        for (i in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(i)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: continue
            for (j in 0 until parts.length()) {
                val part = parts.optJSONObject(j) ?: continue
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                val data = inline?.optString("data").orEmpty()
                if (data.isNotBlank()) {
                    return Base64.decode(data, Base64.DEFAULT)
                }
            }
        }
        throw IllegalStateException("Gemini $model returned no inline image data")
    }

    private fun executeImagenPredict(prompt: String, apiKey: String, model: String): ByteArray {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:predict?key=$apiKey"
        val body = JSONObject().apply {
            put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
            put(
                "parameters",
                JSONObject().apply {
                    put("sampleCount", 1)
                    put("aspectRatio", "16:9")
                }
            )
        }
        val request = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val jsonResp = executeImageJson(request)
        val predictions = jsonResp.optJSONArray("predictions")
            ?: throw IllegalStateException("Imagen response missing predictions")
        val encoded = predictions.optJSONObject(0)?.optString("bytesBase64Encoded").orEmpty()
        if (encoded.isBlank()) throw IllegalStateException("Imagen $model returned empty bytes")
        return Base64.decode(encoded, Base64.DEFAULT)
    }

    private fun generateImageWithOpenAi(prompt: String, apiKey: String): Result<ByteArray> {
        val primary = runCatching {
            executeOpenAiStyleImage(
                url = "https://api.openai.com/v1/images/generations",
                apiKey = apiKey,
                model = "gpt-image-1",
                prompt = prompt,
                size = "1536x1024",
                responseFormat = null
            )
        }
        primary.getOrNull()?.let { return Result.success(it) }

        val fallback = runCatching {
            executeOpenAiStyleImage(
                url = "https://api.openai.com/v1/images/generations",
                apiKey = apiKey,
                model = "dall-e-3",
                prompt = prompt,
                size = "1792x1024",
                responseFormat = "b64_json"
            )
        }
        return fallback.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(primary.exceptionOrNull() ?: it) }
        )
    }

    private fun generateImageWithGrok(prompt: String, apiKey: String): Result<ByteArray> = runCatching {
        executeOpenAiStyleImage(
            url = "https://api.x.ai/v1/images/generations",
            apiKey = apiKey,
            model = "grok-2-image",
            prompt = prompt,
            size = null,
            responseFormat = "b64_json"
        )
    }

    private fun executeOpenAiStyleImage(
        url: String,
        apiKey: String,
        model: String,
        prompt: String,
        size: String?,
        responseFormat: String?
    ): ByteArray {
        val body = JSONObject().apply {
            put("model", model)
            put("prompt", prompt)
            put("n", 1)
            if (size != null) put("size", size)
            if (responseFormat != null) put("response_format", responseFormat)
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val jsonResp = executeImageJson(request)
        val first = jsonResp.optJSONArray("data")?.optJSONObject(0)
            ?: throw IllegalStateException("Image response missing data")
        val b64 = first.optString("b64_json").orEmpty()
        if (b64.isNotBlank()) return Base64.decode(b64, Base64.DEFAULT)

        val imageUrl = first.optString("url").orEmpty()
        if (imageUrl.isNotBlank()) {
            val downloadReq = Request.Builder().url(imageUrl).get().build()
            imageHttpClient.newCall(downloadReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Image download failed (${resp.code})")
                }
                return resp.body?.bytes() ?: throw IllegalStateException("Empty image download body")
            }
        }
        throw IllegalStateException("Image response contained neither b64_json nor url")
    }

    private fun executeImageJson(request: Request): JSONObject {
        imageHttpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Image API error (${response.code}): $responseBody")
            }
            return JSONObject(responseBody)
        }
    }

    private fun callGemini(
        prefs: AiPreferences,
        apiKey: String,
        initialModel: String,
        systemPrompt: String,
        prompt: String,
        history: List<AiChatMessage>
    ): String {
        val candidateModels = linkedSetOf(
            initialModel,
            "gemini-3.6-flash",
            "gemini-2.5-flash",
            "gemini-1.5-flash",
            "gemini-1.5-pro"
        )
        var lastException: Exception? = null

        for (curModel in candidateModels) {
            try {
                val result = executeGeminiCall(apiKey, curModel, systemPrompt, prompt, history)
                if (curModel != initialModel) {
                    prefs.setModel(AiProvider.GEMINI, curModel)
                }
                return result
            } catch (e: Exception) {
                lastException = e
                val errorMsg = e.message.orEmpty()
                if (errorMsg.contains("404") || errorMsg.contains("no longer available") || errorMsg.contains("NOT_FOUND")) {
                    val suggestedModel = Regex("""models/([a-zA-Z0-9.\-_]+)""").findAll(errorMsg)
                        .map { it.groupValues[1] }
                        .firstOrNull { it != curModel }
                    if (suggestedModel != null && !candidateModels.contains(suggestedModel)) {
                        try {
                            val result = executeGeminiCall(apiKey, suggestedModel, systemPrompt, prompt, history)
                            prefs.setModel(AiProvider.GEMINI, suggestedModel)
                            return result
                        } catch (inner: Exception) {
                            lastException = inner
                        }
                    }
                } else {
                    // For auth or quota errors, rethrow immediately
                    throw e
                }
            }
        }
        throw lastException ?: IllegalStateException("Gemini API call failed")
    }

    private fun executeGeminiCall(
        apiKey: String,
        model: String,
        systemPrompt: String,
        prompt: String,
        history: List<AiChatMessage>
    ): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val root = JSONObject()
        root.put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))

        val contents = JSONArray()
        for (msg in history) {
            val geminiRole = if (msg.role == "assistant") "model" else "user"
            contents.put(JSONObject().apply {
                put("role", geminiRole)
                put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
            })
        }
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        })
        root.put("contents", contents)

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("temperature", 0.7)
        }
        root.put("generationConfig", generationConfig)

        val request = Request.Builder()
            .url(url)
            .post(root.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = aiHttpClient.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException("Gemini API error (${response.code}): $responseBody")
        }

        val jsonResp = JSONObject(responseBody)
        val candidates = jsonResp.optJSONArray("candidates")
            ?: throw IllegalStateException("No candidates returned from Gemini")
        val candidate = candidates.getJSONObject(0)
        val text = candidate.getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        return text
    }

    private fun callOpenAiCompatible(
        url: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        prompt: String,
        history: List<AiChatMessage>,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val root = JSONObject()
        root.put("model", model)

        val messages = JSONArray()
        messages.put(JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
        })
        for (msg in history) {
            messages.put(JSONObject().apply {
                put("role", msg.role)
                put("content", msg.content)
            })
        }
        messages.put(JSONObject().apply {
            put("role", "user")
            put("content", prompt)
        })
        root.put("messages", messages)

        // Request JSON object output format if supported
        root.put("response_format", JSONObject().put("type", "json_object"))

        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(root.toString().toRequestBody(JSON_MEDIA_TYPE))

        for ((k, v) in extraHeaders) {
            reqBuilder.header(k, v)
        }

        val response = aiHttpClient.newCall(reqBuilder.build()).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException("API error (${response.code}): $responseBody")
        }

        val jsonResp = JSONObject(responseBody)
        val choices = jsonResp.optJSONArray("choices")
            ?: throw IllegalStateException("No choices returned from AI API")
        val text = choices.getJSONObject(0).getJSONObject("message").getString("content")
        return text
    }

    private fun callAnthropic(
        apiKey: String,
        model: String,
        systemPrompt: String,
        prompt: String,
        history: List<AiChatMessage>
    ): String {
        val url = "https://api.anthropic.com/v1/messages"

        val root = JSONObject()
        root.put("model", model)
        root.put("system", systemPrompt)
        root.put("max_tokens", 1024)

        val messages = JSONArray()
        for (msg in history) {
            if (msg.role != "system") {
                messages.put(JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                })
            }
        }
        messages.put(JSONObject().apply {
            put("role", "user")
            put("content", "$prompt\n\nRemember to respond ONLY with valid JSON matching the specified schema.")
        })
        root.put("messages", messages)

        val request = Request.Builder()
            .url(url)
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(root.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = aiHttpClient.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException("Anthropic API error (${response.code}): $responseBody")
        }

        val jsonResp = JSONObject(responseBody)
        val contentArray = jsonResp.optJSONArray("content")
            ?: throw IllegalStateException("No content returned from Anthropic")
        val text = contentArray.getJSONObject(0).getString("text")
        return text
    }

    private fun parseAiResponse(raw: String): AiResponse {
        var clean = raw.trim()
        if (clean.startsWith("```json")) {
            clean = clean.removePrefix("```json").substringBeforeLast("```").trim()
        } else if (clean.startsWith("```")) {
            clean = clean.removePrefix("```").substringBeforeLast("```").trim()
        }

        val firstBrace = clean.indexOf('{')
        val lastBrace = clean.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace > firstBrace) {
            clean = clean.substring(firstBrace, lastBrace + 1).trim()
        }

        return try {
            json.decodeFromString<AiResponse>(clean)
        } catch (e: Exception) {
            // Robust JSON extraction fallback using org.json
            val obj = JSONObject(clean)
            val spoken = obj.optString("spokenResponse", obj.optString("spoken_response", "Here are your recommendations."))
            val catalog = obj.optString("catalogTitle", obj.optString("catalog_title", "AI Recommendations"))
            val questions = mutableListOf<String>()
            val qArr = obj.optJSONArray("suggestedQuestions") ?: obj.optJSONArray("suggested_questions")
            if (qArr != null) {
                for (i in 0 until qArr.length()) {
                    questions.add(qArr.getString(i))
                }
            }
            val recs = mutableListOf<AiRecommendationItem>()
            val rArr = obj.optJSONArray("recommendations")
            if (rArr != null) {
                for (i in 0 until rArr.length()) {
                    val item = rArr.getJSONObject(i)
                    recs.add(
                        AiRecommendationItem(
                            title = item.getString("title"),
                            year = item.optInt("year").takeIf { it > 0 },
                            type = item.optString("type", "movie"),
                            rationale = item.optString("rationale").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            AiResponse(
                spokenResponse = spoken,
                catalogTitle = catalog,
                suggestedQuestions = questions,
                recommendations = recs
            )
        }
    }

    private fun buildSystemPrompt(persona: String): String {
        return """
$persona

You are powering the TV search and recommendation system for Nuvio+.
When the user asks for recommendations, speaks conversationally, or searches for content:
1. Formulate a short, engaging spoken response (1-2 sentences) that answers them directly and conversationally as if talking to them in their living room.
2. Formulate a creative, thematic catalog title (e.g. "90s Cyberpunk Thrillers", "Twisty Psychological Mysteries", "Adrenaline Heist Nights").
3. Provide 2-3 short suggested follow-up questions to continue refining their taste.
4. Curate 4 to 8 exact real movies or TV shows matching their request.

You MUST respond ONLY with a valid JSON object strictly matching this schema:
{
  "spokenResponse": "Brief conversational reply to speak aloud to the user.",
  "catalogTitle": "Creative Thematic Catalog Title",
  "suggestedQuestions": ["Follow up question 1?", "Follow up question 2?"],
  "recommendations": [
    {
      "title": "Exact Title of Movie or Series",
      "year": 1999,
      "type": "movie",
      "rationale": "Why this fits their mood in one sentence."
    }
  ]
}
Do not output any markdown surrounding text other than the JSON object itself.
        """.trimIndent()
    }

    companion object {
        private const val TAG = "AiManager"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
