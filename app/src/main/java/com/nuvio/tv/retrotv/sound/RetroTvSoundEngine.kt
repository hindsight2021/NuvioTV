package com.nuvio.tv.retrotv.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedurally synthesized 1990s CRT television audio engine.
 *
 * - Zero external audio assets: synthesizes authentic 16-bit mono PCM buffers in memory
 *   only when Retro TV is open, and releases every AudioTrack on exit.
 * - Non-blocking one-shot playback: rapid channel flips immediately interrupt the previous
 *   burst and fire a crisp tuner click + static burst with <15ms perceived latency.
 * - Includes procedural 90s WeatherScan smooth-jazz Rhodes chord loop for CH 02!
 */
class RetroTvSoundEngine {

    companion object {
        const val SAMPLE_RATE: Int = 22050
        private const val CHANNEL_MASK = AudioFormat.CHANNEL_OUT_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val BYTES_PER_SAMPLE = 2
        private const val STATIC_LOOP_MS = 2000
        private const val HUM_LOOP_MS = 1000
        private const val TONE_LOOP_MS = 1000
        private const val WEATHER_MUSIC_LOOP_MS = 8000
    }

    private val lock = Any()
    private val scheduler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "RetroTvSoundEngine").apply { isDaemon = true }
    }
    private val released = AtomicBoolean(false)

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var humEnabled: Boolean = false

    @Volatile
    private var masterGain: Float = 0.85f

    @Volatile
    private var weatherDucked: Boolean = false

    // Active one-shot track (interrupted immediately on rapid channel surfing)
    private var activeOneShotTrack: AudioTrack? = null
    private var oneShotCleanupFuture: ScheduledFuture<*>? = null

    // Continuous ambient/fake-channel tracks
    private var staticTrack: AudioTrack? = null
    private var toneTrack: AudioTrack? = null
    private var humTrack: AudioTrack? = null
    private var weatherTrack: AudioTrack? = null

    // Lazily cached PCM buffers
    private var clickBuffer: ShortArray? = null
    private var burstBuffer: ShortArray? = null
    private var powerOnBuffer: ShortArray? = null
    private var powerOffBuffer: ShortArray? = null
    private var staticLoopBuffer: ShortArray? = null
    private var toneLoopBuffer: ShortArray? = null
    private var humLoopBuffer: ShortArray? = null
    private var weatherLoopBuffer: ShortArray? = null

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            if (released.get()) return
            this.enabled = enabled
            if (!enabled) {
                stopOneShotLocked()
                stopContinuousStaticLocked()
                stopTestToneLocked()
                stopWeatherMusicLocked()
                stopHumLocked()
            } else if (humEnabled) {
                startHumLocked()
            }
        }
    }

    fun setCrtHumEnabled(enabled: Boolean) {
        synchronized(lock) {
            if (released.get()) return
            humEnabled = enabled
            if (enabled && this.enabled) {
                startHumLocked()
            } else {
                stopHumLocked()
            }
        }
    }

    /** Instant tactile click + short analog static burst when flipping channels. */
    fun playChannelFlip() {
        playOneShot(volume = 0.72f) {
            burstBuffer ?: synthesizeClickAndBurst().also { burstBuffer = it }
        }
    }

    fun playTunerClick() {
        playOneShot(volume = 0.75f) {
            clickBuffer ?: synthesizeTunerClick().also { clickBuffer = it }
        }
    }

    fun playPowerOn() {
        playOneShot(volume = 0.80f) {
            powerOnBuffer ?: synthesizePowerOn().also { powerOnBuffer = it }
        }
    }

    fun playPowerOff() {
        playOneShot(volume = 0.80f) {
            powerOffBuffer ?: synthesizePowerOff().also { powerOffBuffer = it }
        }
    }

    /** Authentic 1990s Environment Canada / EBS dual-tone (853 Hz + 960 Hz) weather alert attention tone. */
    fun playWeatherAlertTone() {
        playOneShot(volume = 0.78f) {
            synthesizeWeatherAlertTone()
        }
    }

    private fun synthesizeWeatherAlertTone(): ShortArray {
        val sampleRate = 22_050
        val totalSec = 2.45
        val count = (sampleRate * totalSec).toInt()
        val pcm = ShortArray(count)
        val pulses = listOf(0.0 to 0.55, 0.70 to 1.25, 1.40 to 2.35)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var active = false
            var env = 0.0
            for ((s, e) in pulses) {
                if (t in s..e) {
                    active = true
                    val fadeIn = ((t - s) / 0.015).coerceIn(0.0, 1.0)
                    val fadeOut = ((e - t) / 0.020).coerceIn(0.0, 1.0)
                    env = minOf(fadeIn, fadeOut)
                    break
                }
            }
            if (active) {
                val sig = 0.5 * kotlin.math.sin(2.0 * Math.PI * 853.0 * t) +
                    0.5 * kotlin.math.sin(2.0 * Math.PI * 960.0 * t)
                pcm[i] = (sig * env * 14_000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return pcm
    }

    fun startContinuousStatic(volume: Float = 0.24f) {
        runAsync {
            synchronized(lock) {
                if (released.get() || !enabled) return@runAsync
                stopTestToneLocked()
                stopWeatherMusicLocked()
                val clamped = volume.coerceIn(0f, 1f)
                staticTrack?.let {
                    applyVolume(it, clamped)
                    return@runAsync
                }
                val buffer = staticLoopBuffer ?: synthesizeStaticLoop().also { staticLoopBuffer = it }
                val track = createLoopingTrack(buffer) ?: return@runAsync
                applyVolume(track, clamped)
                staticTrack = track
                safePlay(track)
            }
        }
    }

    fun stopContinuousStatic() {
        synchronized(lock) { stopContinuousStaticLocked() }
    }

    fun startTestTone(volume: Float = 0.10f) {
        runAsync {
            synchronized(lock) {
                if (released.get() || !enabled) return@runAsync
                stopContinuousStaticLocked()
                stopWeatherMusicLocked()
                val clamped = volume.coerceIn(0f, 1f)
                toneTrack?.let {
                    applyVolume(it, clamped)
                    return@runAsync
                }
                val buffer = toneLoopBuffer ?: synthesizeTestToneLoop().also { toneLoopBuffer = it }
                val track = createLoopingTrack(buffer) ?: return@runAsync
                applyVolume(track, clamped)
                toneTrack = track
                safePlay(track)
            }
        }
    }

    fun stopTestTone() {
        synchronized(lock) { stopTestToneLocked() }
    }

    /** Soft 90s WeatherScan / Local-on-the-8s smooth electric-piano chord progression. */
    fun startWeatherMusic(volume: Float = 0.28f) {
        runAsync {
            synchronized(lock) {
                if (released.get() || !enabled) return@runAsync
                stopContinuousStaticLocked()
                stopTestToneLocked()
                val clamped = volume.coerceIn(0f, 1f)
                weatherTrack?.let {
                    applyVolume(it, clamped)
                    return@runAsync
                }
                val buffer = weatherLoopBuffer ?: synthesizeWeatherRhodesLoop().also { weatherLoopBuffer = it }
                val track = createLoopingTrack(buffer) ?: return@runAsync
                applyVolume(track, clamped)
                weatherTrack = track
                safePlay(track)
            }
        }
    }

    fun stopWeatherMusic() {
        synchronized(lock) { stopWeatherMusicLocked() }
    }

    fun stopAllChannelLoops() {
        synchronized(lock) {
            stopContinuousStaticLocked()
            stopTestToneLocked()
            stopWeatherMusicLocked()
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        synchronized(lock) {
            enabled = false
            humEnabled = false
            stopOneShotLocked()
            stopContinuousStaticLocked()
            stopTestToneLocked()
            stopWeatherMusicLocked()
            stopHumLocked()
            clickBuffer = null
            burstBuffer = null
            powerOnBuffer = null
            powerOffBuffer = null
            staticLoopBuffer = null
            toneLoopBuffer = null
            humLoopBuffer = null
            weatherLoopBuffer = null
        }
        runCatching { scheduler.shutdownNow() }
    }

    private fun runAsync(block: () -> Unit) {
        if (released.get()) return
        runCatching {
            scheduler.execute {
                if (!released.get()) {
                    runCatching(block)
                }
            }
        }
    }

    private fun playOneShot(volume: Float, bufferProvider: () -> ShortArray) {
        if (released.get() || !enabled) return
        runAsync {
            synchronized(lock) {
                if (released.get() || !enabled) return@runAsync
                stopOneShotLocked()
                val buffer = bufferProvider()
                if (buffer.isEmpty()) return@runAsync
                val track = createStaticTrack(buffer) ?: return@runAsync
                applyVolume(track, volume)
                activeOneShotTrack = track
                safePlay(track)
                val durationMs = (buffer.size * 1000L) / SAMPLE_RATE
                oneShotCleanupFuture = runCatching {
                    scheduler.schedule({
                        synchronized(lock) {
                            if (activeOneShotTrack === track) {
                                activeOneShotTrack = null
                                safeRelease(track)
                            }
                        }
                    }, durationMs + 50L, TimeUnit.MILLISECONDS)
                }.getOrNull()
            }
        }
    }

    private fun createStaticTrack(buffer: ShortArray): AudioTrack? = runCatching {
        val track = AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(ENCODING)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(CHANNEL_MASK)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(buffer.size * BYTES_PER_SAMPLE)
            .build()
        val written = track.write(buffer, 0, buffer.size)
        if (written <= 0) {
            safeRelease(track)
            null
        } else {
            track
        }
    }.getOrNull()

    private fun createLoopingTrack(buffer: ShortArray): AudioTrack? = runCatching {
        val track = createStaticTrack(buffer) ?: return null
        track.setLoopPoints(0, buffer.size, -1)
        track
    }.getOrNull()

    private fun safePlay(track: AudioTrack) {
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.play()
            }
        }
    }

    fun setMasterGain(gain: Float) {
        val clamped = gain.coerceIn(0f, 1f)
        synchronized(lock) {
            if (released.get()) return
            masterGain = clamped
            applyVolume(staticTrack, 0.24f)
            applyVolume(toneTrack, 0.10f)
            applyVolume(humTrack, 0.06f)
            applyVolume(weatherTrack, if (weatherDucked) 0.12f else 0.28f)
        }
    }

    fun setWeatherMusicDucked(ducked: Boolean) {
        synchronized(lock) {
            if (released.get()) return
            weatherDucked = ducked
            applyVolume(weatherTrack, if (ducked) 0.12f else 0.28f)
        }
    }

    private fun applyVolume(track: AudioTrack?, volume: Float) {
        if (track == null) return
        val scaled = (volume * masterGain).coerceIn(0f, 1f)
        runCatching { track.setVolume(scaled) }
    }

    private fun safeRelease(track: AudioTrack?) {
        if (track == null) return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
        }
        runCatching { track.flush() }
        runCatching { track.release() }
    }

    private fun stopOneShotLocked() {
        oneShotCleanupFuture?.cancel(false)
        oneShotCleanupFuture = null
        val t = activeOneShotTrack
        activeOneShotTrack = null
        safeRelease(t)
    }

    private fun stopContinuousStaticLocked() {
        val t = staticTrack
        staticTrack = null
        safeRelease(t)
    }

    private fun stopTestToneLocked() {
        val t = toneTrack
        toneTrack = null
        safeRelease(t)
    }

    private fun stopWeatherMusicLocked() {
        val t = weatherTrack
        weatherTrack = null
        safeRelease(t)
    }

    private fun stopHumLocked() {
        val t = humTrack
        humTrack = null
        safeRelease(t)
    }

    private fun startHumLocked() {
        if (humTrack != null) return
        val buffer = humLoopBuffer ?: synthesizeHumLoop().also { humLoopBuffer = it }
        val track = createLoopingTrack(buffer) ?: return
        applyVolume(track, 0.08f)
        humTrack = track
        safePlay(track)
    }

    // --- Procedural PCM Synthesis ---

    private fun synthesizeTunerClick(): ShortArray {
        val n = (SAMPLE_RATE * 28) / 1000
        val out = ShortArray(n)
        val rnd = Random(0x5EED)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val snap = exp(-t * 900.0) * (rnd.nextDouble() * 2.0 - 1.0)
            val thump = exp(-t * 130.0) * sin(2.0 * PI * 145.0 * t) * 0.55
            val tick = exp(-t * 2400.0) * sin(2.0 * PI * 3100.0 * t) * 0.35
            out[i] = toPcm16((snap * 0.7 + thump + tick) * 0.85)
        }
        return out
    }

    private fun synthesizeClickAndBurst(): ShortArray {
        val n = (SAMPLE_RATE * 210) / 1000
        val out = ShortArray(n)
        val rnd = Random(0x9057A71C.toInt())
        var lp = 0.0
        var hp = 0.0
        val clickSamples = (SAMPLE_RATE * 24) / 1000
        val releaseSamples = (SAMPLE_RATE * 55) / 1000
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val white = rnd.nextDouble() * 2.0 - 1.0
            hp = 0.90 * (hp + white - lp)
            lp += 0.20 * (white - lp)
            val noise = hp * 0.62 + lp * 0.38
            val buzz = sin(2.0 * PI * 60.0 * t) * 0.06
            val click = if (i < clickSamples) {
                (exp(-t * 850.0) * white * 0.75) + (exp(-t * 140.0) * sin(2.0 * PI * 150.0 * t) * 0.5)
            } else 0.0
            val env = when {
                i > n - releaseSamples -> (n - i).toDouble() / releaseSamples
                else -> 1.0
            }
            out[i] = toPcm16(((noise + buzz) * 0.42 * env) + click * 0.65)
        }
        return out
    }

    private fun synthesizePowerOn(): ShortArray {
        val n = (SAMPLE_RATE * 620) / 1000
        val out = ShortArray(n)
        val rnd = Random(0xC0FFEE)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val thumpEnv = exp(-t * 4.8)
            val thump = (sin(2.0 * PI * 60.0 * t) * 0.88 + sin(2.0 * PI * 120.0 * t) * 0.34) * thumpEnv * 0.72
            val whineFreq = 5800.0 + 2700.0 * min(1.0, t / 0.48)
            phase += 2.0 * PI * whineFreq / SAMPLE_RATE
            val whineEnv = when {
                t < 0.05 -> t / 0.05
                t < 0.42 -> 1.0
                else -> max(0.0, 1.0 - (t - 0.42) / 0.2)
            }
            val whine = sin(phase) * whineEnv * 0.08
            val crackle = if (rnd.nextDouble() < 0.0025) (rnd.nextDouble() * 2.0 - 1.0) * 0.16 else 0.0
            out[i] = toPcm16(thump + whine + crackle)
        }
        return out
    }

    private fun synthesizePowerOff(): ShortArray {
        val n = (SAMPLE_RATE * 280) / 1000
        val out = ShortArray(n)
        val rnd = Random(0xBADF00D)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = t / 0.28
            val freq = 1900.0 * exp(-3.2 * progress) + 110.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val sweep = sin(phase) * exp(-t * 6.5) * 0.55
            val pop = (rnd.nextDouble() * 2.0 - 1.0) * exp(-t * 42.0) * 0.50
            out[i] = toPcm16(sweep + pop)
        }
        return out
    }

    private fun synthesizeStaticLoop(): ShortArray {
        val n = (SAMPLE_RATE * STATIC_LOOP_MS) / 1000
        val out = ShortArray(n)
        val rnd = Random(0x1994)
        var lp = 0.0
        var hp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val white = rnd.nextDouble() * 2.0 - 1.0
            hp = 0.91 * (hp + white - lp)
            lp += 0.16 * (white - lp)
            val noise = (hp * 0.58 + lp * 0.42) * 0.52
            val hum = sin(2.0 * PI * 60.0 * t) * 0.04
            out[i] = toPcm16(noise + hum)
        }
        return out
    }

    private fun synthesizeTestToneLoop(): ShortArray {
        val n = (SAMPLE_RATE * TONE_LOOP_MS) / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            out[i] = toPcm16(sin(2.0 * PI * 1000.0 * t) * 0.35)
        }
        return out
    }

    private fun synthesizeHumLoop(): ShortArray {
        val n = (SAMPLE_RATE * HUM_LOOP_MS) / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val s = sin(2.0 * PI * 60.0 * t) * 0.65 + sin(2.0 * PI * 120.0 * t) * 0.25
            out[i] = toPcm16(s * 0.45)
        }
        return out
    }

    /**
     * Synthesizes a dreamy 8-second 90s Weather Channel Rhodes electric piano loop
     * (Fmaj7 -> Em7 -> Dm7 -> Cmaj9) with gentle tremolo for CH 02 WeatherScan 94.
     */
    private fun synthesizeWeatherRhodesLoop(): ShortArray {
        val n = (SAMPLE_RATE * WEATHER_MUSIC_LOOP_MS) / 1000
        val out = ShortArray(n)
        val chords = arrayOf(
            doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00), // Fmaj9
            doubleArrayOf(164.81, 196.00, 246.94, 293.66, 392.00), // Em7
            doubleArrayOf(146.83, 220.00, 261.63, 329.63, 349.23), // Dm9
            doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63)  // Cmaj9
        )
        val chordSamples = n / chords.size
        for (i in 0 until n) {
            val chordIdx = (i / chordSamples).coerceIn(0, chords.lastIndex)
            val localIdx = i % chordSamples
            val localT = localIdx.toDouble() / SAMPLE_RATE
            val totalT = i.toDouble() / SAMPLE_RATE
            val notes = chords[chordIdx]

            val attack = min(1.0, localT / 0.04)
            val decay = exp(-localT * 0.65)
            val tremolo = 0.85 + 0.15 * sin(2.0 * PI * 3.8 * totalT)
            val env = attack * decay * tremolo

            var sum = 0.0
            for (freq in notes) {
                // Electric piano tine: warm fundamental + soft 2nd harmonic
                sum += sin(2.0 * PI * freq * totalT) * 0.8 +
                    sin(2.0 * PI * freq * 2.0 * totalT) * 0.16 * exp(-localT * 3.0)
            }
            out[i] = toPcm16((sum / notes.size) * env * 0.45)
        }
        return out
    }

    private fun toPcm16(value: Double): Short {
        val clamped = value.coerceIn(-1.0, 1.0)
        return (clamped * Short.MAX_VALUE).toInt().toShort()
    }
}
