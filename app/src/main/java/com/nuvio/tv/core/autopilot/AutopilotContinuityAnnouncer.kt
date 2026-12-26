package com.nuvio.tv.core.autopilot

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.nuvio.tv.retrotv.RetroBridgeConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ContinuityShowItem(
    val show: String,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val overview: String? = null,
)

data class ContinuityAnnouncement(
    val script: String,
    val audioUrl: String,
    val voice: String,
    val durationMs: Int,
    val upNextLabel: String,
    val comingUpLabel: String? = null,
)

/**
 * BBC-style between-episodes AI continuity announcer for Autopilot mode.
 *
 * Uses the same RetroTV LAN bridge AI TTS pipeline (`/api/lan/retrotv/continuity/announce`,
 * powered by DeepSeek V3 + edge-tts British neural voices) with an automatic on-device
 * UK TextToSpeech fallback if the LAN bridge is unreachable.
 */
object AutopilotContinuityAnnouncer {
    private const val TAG = "AutopilotContinuity"
    private val rawCodeRegex = Regex("^S\\d{1,2}E\\d{1,3}$", RegexOption.IGNORE_CASE)

    fun formatShowLabel(item: ContinuityShowItem?): String? {
        if (item == null) return null
        val show = item.show.trim()
        if (show.isBlank()) return null
        val code = if (item.season != null && item.episode != null) {
            "S%02dE%02d".format(item.season, item.episode)
        } else {
            null
        }
        val cleanEpTitle = cleanEpisodeTitle(item.episodeTitle)
            ?.takeUnless { it.equals(show, ignoreCase = true) }
        return buildString {
            append(show)
            if (code != null) {
                append(" · ")
                append(code)
            }
            if (!cleanEpTitle.isNullOrBlank()) {
                append(" · ")
                append(cleanEpTitle)
            }
        }
    }

    fun cleanEpisodeTitle(raw: String?): String? {
        val t = raw?.trim().orEmpty()
        if (t.isBlank() || rawCodeRegex.matches(t)) return null
        return t
    }

    fun buildLocalFallbackScript(
        justWatched: ContinuityShowItem?,
        upNext: ContinuityShowItem?,
        comingUpAfter: ContinuityShowItem?,
    ): String {
        val watchedShow = justWatched?.show?.trim().orEmpty()
        val watchedTitle = cleanEpisodeTitle(justWatched?.episodeTitle)
        val nextShow = upNext?.show?.trim().orEmpty()
        val nextTitle = cleanEpisodeTitle(upNext?.episodeTitle)
        val afterShow = comingUpAfter?.show?.trim().orEmpty()
        val afterTitle = cleanEpisodeTitle(comingUpAfter?.episodeTitle)

        val parts = mutableListOf<String>()
        if (watchedShow.isNotBlank()) {
            if (!watchedTitle.isNullOrBlank() && !watchedTitle.equals(watchedShow, ignoreCase = true)) {
                parts.add("And that was $watchedShow, with $watchedTitle — a lovely bit of television.")
            } else {
                parts.add("And that was $watchedShow — always good company.")
            }
        } else {
            parts.add("And that brings that chapter to a close.")
        }

        if (nextShow.isNotBlank()) {
            if (!nextTitle.isNullOrBlank() && !nextTitle.equals(nextShow, ignoreCase = true)) {
                parts.add("Now on deck, it's $nextShow, with $nextTitle.")
            } else if (nextShow.equals(watchedShow, ignoreCase = true)) {
                parts.add("Staying right with $nextShow now for the next episode.")
            } else {
                parts.add("Now on deck, it's $nextShow — do stay tuned.")
            }
        }

        if (afterShow.isNotBlank()) {
            if (!afterTitle.isNullOrBlank() && !afterTitle.equals(afterShow, ignoreCase = true)) {
                parts.add("And coming up after that, $afterShow follows with $afterTitle.")
            } else {
                parts.add("And coming up after that, $afterShow is waiting in the wings.")
            }
        }

        return parts.joinToString(" ")
    }

    private fun ContinuityShowItem.toJson(): JSONObject = JSONObject().apply {
        put("show", show)
        season?.let { put("season", it) }
        episode?.let { put("episode", it) }
        cleanEpisodeTitle(episodeTitle)?.let { put("episode_title", it) }
        overview?.trim()?.takeIf { it.isNotBlank() }?.take(220)?.let { put("overview", it) }
    }

    suspend fun fetchAnnouncement(
        justWatched: ContinuityShowItem?,
        upNext: ContinuityShowItem?,
        comingUpAfter: ContinuityShowItem?,
    ): ContinuityAnnouncement = withContext(Dispatchers.IO) {
        val upNextLabel = formatShowLabel(upNext) ?: "Next Episode"
        val comingUpLabel = formatShowLabel(comingUpAfter)
        val base = RetroBridgeConfig.baseUrl
        if (base.isNotBlank()) {
            val remote = runCatching {
                val url = URL("$base/api/lan/retrotv/continuity/announce")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4500
                    readTimeout = 13500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    RetroBridgeConfig.token.takeIf { it.isNotBlank() }?.let {
                        setRequestProperty("X-Retro-Token", it)
                    }
                }
                val payload = JSONObject().apply {
                    justWatched?.let { put("just_watched", it.toJson()) }
                    upNext?.let { put("up_next", it.toJson()) }
                    comingUpAfter?.let { put("coming_up_after", it.toJson()) }
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code from continuity endpoint")
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val resp = JSONObject(raw)
                val script = resp.optString("script").trim()
                val audioPath = resp.optString("audio_url").trim()
                val resolvedAudio = if (audioPath.isNotBlank()) RetroBridgeConfig.resolve(audioPath) else ""
                val voice = resp.optString("voice").ifBlank { "en-GB-SoniaNeural" }
                val durationMs = resp.optInt("duration_ms", 12_000).coerceIn(3_000, 22_000)
                if (script.isBlank()) {
                    throw IllegalStateException("Empty continuity script")
                }
                ContinuityAnnouncement(
                    script = script,
                    audioUrl = resolvedAudio,
                    voice = voice,
                    durationMs = durationMs,
                    upNextLabel = upNextLabel,
                    comingUpLabel = comingUpLabel,
                )
            }.onFailure { err ->
                Log.w(TAG, "RetroTV continuity bridge fetch failed, using local fallback: ${err.message}")
            }.getOrNull()

            if (remote != null) return@withContext remote
        }

        val fallbackScript = buildLocalFallbackScript(justWatched, upNext, comingUpAfter)
        ContinuityAnnouncement(
            script = fallbackScript,
            audioUrl = "",
            voice = "uk-tts",
            durationMs = 11_000,
            upNextLabel = upNextLabel,
            comingUpLabel = comingUpLabel,
        )
    }

    /**
     * Plays the BBC continuity MP3 (or falls back to Android UK TextToSpeech if no MP3 URL)
     * and suspends until playback finishes, [skipSignal] completes, or [hardTimeoutMs] elapses.
     */
    suspend fun playAndAwait(
        context: Context,
        announcement: ContinuityAnnouncement,
        skipSignal: CompletableDeferred<Unit>,
        hardTimeoutMs: Long = 22_000L,
    ) {
        if (skipSignal.isCompleted) return
        val maxWaitMs = (announcement.durationMs + 4_000L).coerceIn(8_000L, hardTimeoutMs)
        val playedMp3 = if (announcement.audioUrl.isNotBlank()) {
            playMp3AndAwait(announcement.audioUrl, skipSignal, maxWaitMs)
        } else {
            false
        }
        if (!playedMp3 && !skipSignal.isCompleted && announcement.script.isNotBlank()) {
            playAndroidUkTtsAndAwait(context.applicationContext, announcement.script, skipSignal, maxWaitMs)
        }
    }

    private suspend fun playMp3AndAwait(
        audioUrl: String,
        skipSignal: CompletableDeferred<Unit>,
        timeoutMs: Long,
    ): Boolean {
        val finished = CompletableDeferred<Boolean>()
        var mp: MediaPlayer? = null
        try {
            mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioUrl)
                setOnPreparedListener { player ->
                    if (skipSignal.isCompleted || finished.isCompleted) {
                        runCatching { player.stop(); player.release() }
                        finished.complete(true)
                    } else {
                        runCatching { player.start() }.onFailure {
                            finished.complete(false)
                        }
                    }
                }
                setOnCompletionListener {
                    finished.complete(true)
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Continuity MediaPlayer error what=$what extra=$extra")
                    finished.complete(false)
                    true
                }
                prepareAsync()
            }

            val result = withTimeoutOrNull(timeoutMs) {
                select<Boolean> {
                    finished.onAwait { it }
                    skipSignal.onAwait { true }
                }
            }
            return result == true
        } catch (t: Throwable) {
            Log.w(TAG, "Failed playing continuity MP3: ${t.message}")
            return false
        } finally {
            runCatching { mp?.stop() }
            runCatching { mp?.release() }
        }
    }

    private suspend fun playAndroidUkTtsAndAwait(
        appContext: Context,
        script: String,
        skipSignal: CompletableDeferred<Unit>,
        timeoutMs: Long,
    ) {
        val done = CompletableDeferred<Unit>()
        var tts: TextToSpeech? = null
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status != TextToSpeech.SUCCESS || skipSignal.isCompleted) {
                    done.complete(Unit)
                    return@TextToSpeech
                }
                val engine = tts ?: run {
                    done.complete(Unit)
                    return@TextToSpeech
                }
                val ukResult = engine.setLanguage(Locale.UK)
                if (ukResult == TextToSpeech.LANG_MISSING_DATA || ukResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                engine.setSpeechRate(0.96f)
                engine.setPitch(1.0f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        done.complete(Unit)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        done.complete(Unit)
                    }
                })
                val queued = runCatching {
                    engine.speak(script.take(400), TextToSpeech.QUEUE_FLUSH, null, "nuvio_continuity_${System.currentTimeMillis()}")
                }.getOrDefault(TextToSpeech.ERROR)
                if (queued != TextToSpeech.SUCCESS) {
                    done.complete(Unit)
                }
            }

            withTimeoutOrNull(timeoutMs) {
                select<Unit> {
                    done.onAwait { }
                    skipSignal.onAwait { }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Android UK TTS fallback failed: ${t.message}")
        } finally {
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
        }
    }
}
