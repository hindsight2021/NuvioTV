package com.nuvio.tv.retrotv.cache

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Immutable cached JSON payload with its persistence timestamp.
 */
data class CachedJsonPayload(
    val body: String,
    val savedAtMs: Long
)

/**
 * Persistent disk cache for RetroTV AI channel JSON payloads and MP3 audio tracks.
 *
 * Uses plain UTF-8 files + atomic temp-file rename (zero Gson/reflection) so R8 full mode
 * never breaks cache reads/writes across app restarts.
 */
@Singleton
class RetroAiChannelCache private constructor(
    private val rootDir: File
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.cacheDir, ROOT_DIR_NAME))

    internal constructor(testCacheRootDir: File, registerGlobal: Boolean = false) : this(testCacheRootDir) {
        if (registerGlobal) activeInstance = this
    }

    private val jsonDir: File = File(rootDir, JSON_DIR_NAME)
    private val audioDir: File = File(rootDir, AUDIO_DIR_NAME)
    private val downloadLocks = ConcurrentHashMap<String, Mutex>()
    private val evictionMutex = Mutex()

    init {
        runCatching {
            jsonDir.mkdirs()
            audioDir.mkdirs()
        }
        activeInstance = this
    }

    // ---------------------------------------------------------------------
    // JSON payload cache (instant cold-start hydration)
    // ---------------------------------------------------------------------

    fun readJson(channelKey: String): CachedJsonPayload? {
        return try {
            val key = sanitizeKey(channelKey)
            val bodyFile = File(jsonDir, "$key.json")
            val metaFile = File(jsonDir, "$key.meta")
            if (!bodyFile.isFile || !metaFile.isFile) return null
            val body = bodyFile.readText(Charsets.UTF_8)
            if (body.isBlank()) return null
            val savedAtMs = metaFile.readText(Charsets.UTF_8).trim().toLongOrNull() ?: return null
            CachedJsonPayload(body = body, savedAtMs = savedAtMs)
        } catch (t: Throwable) {
            runCatching { Log.w(TAG, "readJson failed for key=$channelKey", t) }
            null
        }
    }

    fun writeJson(
        channelKey: String,
        body: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (body.isBlank()) return
        try {
            val key = sanitizeKey(channelKey)
            jsonDir.mkdirs()
            atomicWriteText(File(jsonDir, "$key.json"), body)
            atomicWriteText(File(jsonDir, "$key.meta"), nowMs.toString())
        } catch (t: Throwable) {
            runCatching { Log.w(TAG, "writeJson failed for key=$channelKey", t) }
        }
    }

    fun isFresh(
        savedAtMs: Long,
        ttlMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (ttlMs <= 0L) return false
        val age = nowMs - savedAtMs
        return age in 0..ttlMs
    }

    // ---------------------------------------------------------------------
    // Local MP3 narration & music cache (instant MediaPlayer start)
    // ---------------------------------------------------------------------

    fun resolvePlayableAudioSource(url: String): String {
        if (url.isBlank()) return url
        return try {
            val file = audioFileFor(url)
            if (file.isFile && file.length() >= MIN_AUDIO_BYTES) {
                runCatching { file.setLastModified(System.currentTimeMillis()) }
                file.absolutePath
            } else {
                url
            }
        } catch (_: Throwable) {
            url
        }
    }

    fun isAudioCached(url: String): Boolean {
        if (url.isBlank()) return false
        return try {
            val file = audioFileFor(url)
            file.isFile && file.length() >= MIN_AUDIO_BYTES
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun prefetchAudio(
        url: String,
        client: OkHttpClient,
        authToken: String = ""
    ) = withContext(Dispatchers.IO) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) return@withContext
        if (isAudioCached(url)) return@withContext

        val lock = downloadLocks.computeIfAbsent(url) { Mutex() }
        try {
            lock.withLock {
                if (isAudioCached(url)) return@withLock

                val target = audioFileFor(url)
                audioDir.mkdirs()
                val tmp = File(audioDir, "${target.name}.${System.nanoTime()}.tmp")

                try {
                    val reqBuilder = Request.Builder().url(url).get()
                    if (authToken.isNotBlank()) {
                        reqBuilder.header("X-RetroTV-Token", authToken)
                        reqBuilder.header("X-Retro-Token", authToken)
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        if (!resp.isSuccessful) return@withLock
                        val body = resp.body ?: return@withLock
                        var written = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(tmp).use { output ->
                                val buf = ByteArray(IO_BUFFER_BYTES)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n <= 0) break
                                    output.write(buf, 0, n)
                                    written += n
                                }
                                output.flush()
                            }
                        }
                        if (written < MIN_AUDIO_BYTES) {
                            tmp.delete()
                            return@withLock
                        }
                        if (target.exists()) target.delete()
                        if (!tmp.renameTo(target)) {
                            tmp.copyTo(target, overwrite = true)
                            tmp.delete()
                        }
                    }
                } catch (_: Throwable) {
                    tmp.delete()
                    return@withLock
                }

                enforceAudioLruCap()
            }
        } finally {
            downloadLocks.remove(url, lock)
        }
    }

    internal fun audioFileFor(url: String): File = File(audioDir, "${sha256Hex(url)}.mp3")

    private fun atomicWriteText(target: File, text: String) {
        val tmp = File(target.parentFile, "${target.name}.${System.nanoTime()}.tmp")
        try {
            tmp.writeText(text, Charsets.UTF_8)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    internal suspend fun enforceAudioLruCap(maxBytes: Long = MAX_AUDIO_DIR_BYTES) {
        evictionMutex.withLock {
            try {
                val files = audioDir.listFiles()?.filter { it.isFile && it.name.endsWith(".mp3") } ?: return@withLock
                var total = files.sumOf { it.length() }
                if (total <= maxBytes) return@withLock
                val sorted = files.sortedBy { it.lastModified() }
                for (file in sorted) {
                    if (total <= maxBytes) break
                    val len = file.length()
                    if (file.delete()) total -= len
                }
            } catch (_: Throwable) {
            }
        }
    }

    companion object {
        private const val TAG = "RetroAiChannelCache"
        private const val ROOT_DIR_NAME = "retrotv_ai_cache"
        private const val JSON_DIR_NAME = "json"
        private const val AUDIO_DIR_NAME = "audio"
        internal const val MIN_AUDIO_BYTES = 4096L
        private const val MAX_AUDIO_DIR_BYTES = 60L * 1024L * 1024L
        private const val IO_BUFFER_BYTES = 16 * 1024

        @Volatile
        var activeInstance: RetroAiChannelCache? = null

        fun resolvePlayableAudioSourceFast(url: String): String {
            if (url.isBlank()) return url
            return activeInstance?.resolvePlayableAudioSource(url) ?: url
        }

        fun sanitizeKey(key: String): String {
            if (key.isEmpty()) return "_"
            val sb = StringBuilder(key.length)
            for (c in key) {
                val safe = (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') ||
                    c == '.' || c == '_' || c == '-'
                sb.append(if (safe) c else '_')
            }
            val s = sb.toString()
            return if (s.length > 128) s.substring(0, 128) else s
        }

        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            val sb = StringBuilder(bytes.size * 2)
            for (b in bytes) {
                val v = b.toInt() and 0xFF
                sb.append(HEX_CHARS[v ushr 4])
                sb.append(HEX_CHARS[v and 0x0F])
            }
            return sb.toString()
        }

        private val HEX_CHARS = "0123456789abcdef".toCharArray()
    }
}
